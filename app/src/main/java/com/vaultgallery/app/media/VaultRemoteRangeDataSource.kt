package com.vaultgallery.app.media

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import com.vaultgallery.app.cloud.DriveHttpException
import com.vaultgallery.app.cloud.GoogleDriveAuthManager
import com.vaultgallery.app.cloud.GoogleDriveClient
import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultFileHeader
import com.vaultgallery.app.crypto.VaultSession
import kotlinx.coroutines.runBlocking
import java.io.IOException

/**
 * Zero-plaintext, O(1)-seekable Media3 DataSource that streams CLOUD_ONLY encrypted videos
 * directly from Google Drive `appDataFolder` via HTTP Range requests, caching only raw
 * encrypted VLT1 chunks in [EncryptedChunkCache].
 *
 * URI format: `vault-cloud://<mediaId>/<driveFileId>`
 */
@UnstableApi
class VaultRemoteRangeDataSource(
    private val session: VaultSession,
    private val authManager: GoogleDriveAuthManager,
    private val driveClient: GoogleDriveClient,
    private val chunkCache: EncryptedChunkCache,
) : BaseDataSource(/* isNetwork = */ true) {

    private var uri: Uri? = null
    private var mediaId: String? = null
    private var driveFileId: String? = null
    private var header: VaultFileHeader? = null
    private var fileKey: ByteArray? = null
    private var currentPosition: Long = 0L
    private var bytesRemaining: Long = 0L
    private var opened: Boolean = false

    private var cachedAccessToken: String? = null
    private var ramChunkIndex: Long = -1L
    private var ramChunkPlain: ByteArray? = null

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)

        val parsedMediaId = dataSpec.uri.host
            ?: throw IOException("Missing mediaId in vault-cloud URI: ${dataSpec.uri}")
        val parsedDriveId = dataSpec.uri.path?.trimStart('/')
            ?.takeIf { it.isNotBlank() }
            ?: throw IOException("Missing driveFileId in vault-cloud URI: ${dataSpec.uri}")

        mediaId = parsedMediaId
        driveFileId = parsedDriveId

        try {
            val headerBytes = chunkCache.getHeader(parsedMediaId) ?: run {
                val fetched = downloadRangeWithRetry(
                    fileId = parsedDriveId,
                    startByte = 0L,
                    endByteInclusive = (ChunkedAesGcmCrypto.HEADER_SIZE - 1).toLong(),
                )
                chunkCache.putHeader(parsedMediaId, fetched)
                fetched
            }

            val parsedHeader = ChunkedAesGcmCrypto.decodeHeaderBytes(headerBytes)
            header = parsedHeader

            val derivedKey = session.withVmk { vmk ->
                ChunkedAesGcmCrypto.deriveFileKey(vmk, parsedHeader.baseNonce)
            }
            fileKey = derivedKey

            if (dataSpec.position > parsedHeader.plaintextLength) {
                throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
            }

            currentPosition = dataSpec.position
            val available = parsedHeader.plaintextLength - currentPosition
            bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                minOf(dataSpec.length, available)
            } else {
                available
            }

            ramChunkIndex = -1L
            ramChunkPlain = null
            opened = true
            transferStarted(dataSpec)
            return bytesRemaining
        } catch (e: IOException) {
            close()
            throw e
        } catch (e: Exception) {
            close()
            throw IOException("Failed to open cloud encrypted stream: ${e.message}", e)
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val mId = mediaId ?: throw IOException("Remote DataSource not open")
        val dId = driveFileId ?: throw IOException("Remote DataSource not open")
        val hdr = header ?: throw IOException("Header not loaded")
        val key = fileKey ?: throw IOException("File key not initialized")

        val chunkIndex = currentPosition / hdr.chunkSize
        val inChunkOffset = (currentPosition % hdr.chunkSize).toInt()

        val plainChunk = if (chunkIndex == ramChunkIndex && ramChunkPlain != null) {
            ramChunkPlain!!
        } else {
            val encryptedChunk = chunkCache.getChunk(mId, chunkIndex) ?: fetchBatchAndCache(
                mediaId = mId,
                driveFileId = dId,
                header = hdr,
                startChunk = chunkIndex,
            )
            val decrypted = try {
                ChunkedAesGcmCrypto.decryptRawChunkBytes(encryptedChunk, hdr, key, chunkIndex)
            } catch (e: Exception) {
                // Evict potentially corrupt cached chunk so next retry re-fetches
                chunkCache.removeMedia(mId)
                throw IOException("Cloud chunk $chunkIndex authentication failed", e)
            }
            ramChunkPlain?.fill(0)
            ramChunkPlain = decrypted
            ramChunkIndex = chunkIndex
            decrypted
        }

        val availableInChunk = plainChunk.size - inChunkOffset
        if (availableInChunk <= 0) return C.RESULT_END_OF_INPUT

        val toCopy = minOf(length.toLong(), bytesRemaining, availableInChunk.toLong()).toInt()
        System.arraycopy(plainChunk, inChunkOffset, buffer, offset, toCopy)
        currentPosition += toCopy
        bytesRemaining -= toCopy
        bytesTransferred(toCopy)
        return toCopy
    }

    /**
     * Fetches up to [BATCH_CHUNK_COUNT] consecutive encrypted VLT1 chunks (256 KiB) in one
     * HTTP Range request to minimize round-trips during playback, caches every raw encrypted
     * chunk in [chunkCache], and returns the encrypted bytes of [startChunk].
     */
    private fun fetchBatchAndCache(
        mediaId: String,
        driveFileId: String,
        header: VaultFileHeader,
        startChunk: Long,
    ): ByteArray {
        val lastChunk = minOf(startChunk + BATCH_CHUNK_COUNT - 1, header.totalChunks - 1)
        val rangeStart = ChunkedAesGcmCrypto.encryptedChunkFileOffset(header, startChunk)
        val lastChunkOffset = ChunkedAesGcmCrypto.encryptedChunkFileOffset(header, lastChunk)
        val lastChunkLen = ChunkedAesGcmCrypto.expectedEncryptedChunkLength(header, lastChunk)
        val rangeEndInclusive = lastChunkOffset + lastChunkLen - 1

        val batchBytes = downloadRangeWithRetry(driveFileId, rangeStart, rangeEndInclusive)

        var cursor = 0
        var targetChunkBytes: ByteArray? = null
        for (idx in startChunk..lastChunk) {
            val chunkLen = ChunkedAesGcmCrypto.expectedEncryptedChunkLength(header, idx)
            if (cursor + chunkLen > batchBytes.size) {
                throw IOException("Incomplete HTTP range payload for chunk $idx")
            }
            val slice = batchBytes.copyOfRange(cursor, cursor + chunkLen)
            chunkCache.putChunk(mediaId, idx, slice)
            if (idx == startChunk) {
                targetChunkBytes = slice
            }
            cursor += chunkLen
        }
        return targetChunkBytes ?: throw IOException("Missing start chunk $startChunk")
    }

    private fun downloadRangeWithRetry(
        fileId: String,
        startByte: Long,
        endByteInclusive: Long,
    ): ByteArray {
        var token = cachedAccessToken ?: fetchFreshToken()
        return try {
            driveClient.downloadRangeBlocking(token, fileId, startByte, endByteInclusive)
        } catch (e: DriveHttpException) {
            if (e.code == 401) {
                token = fetchFreshToken()
                driveClient.downloadRangeBlocking(token, fileId, startByte, endByteInclusive)
            } else {
                throw e
            }
        }
    }

    private fun fetchFreshToken(): String {
        val fresh = runBlocking { authManager.getAccessTokenSilently() }
            ?: throw IOException("Google Drive 授权已失效，请在设置中重新连接")
        cachedAccessToken = fresh
        return fresh
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        mediaId = null
        driveFileId = null
        header = null
        fileKey?.fill(0)
        fileKey = null
        ramChunkPlain?.fill(0)
        ramChunkPlain = null
        ramChunkIndex = -1L
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    class Factory(
        private val session: VaultSession,
        private val authManager: GoogleDriveAuthManager,
        private val driveClient: GoogleDriveClient,
        private val chunkCache: EncryptedChunkCache,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            VaultRemoteRangeDataSource(session, authManager, driveClient, chunkCache)
    }

    companion object {
        private const val BATCH_CHUNK_COUNT = 4L // ~256 KiB per HTTP Range request

        fun buildCloudUri(mediaId: String, driveFileId: String): Uri {
            return Uri.parse("vault-cloud://$mediaId/$driveFileId")
        }
    }
}
