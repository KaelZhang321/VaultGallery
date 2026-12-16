package com.vaultgallery.app.media

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultFileHeader
import com.vaultgallery.app.crypto.VaultSession
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import javax.crypto.spec.SecretKeySpec

/**
 * Zero-plaintext, O(1)-seekable Media3 DataSource backed by ChunkedAesGcmCrypto (.vlt).
 * Keeps a small in-RAM 8-chunk (512 KiB) LRU cache with guaranteed zeroing on eviction/close,
 * eliminating redundant AES-256-GCM decryptions when ExoPlayer reads interleaved audio/video tracks
 * or performs short seeks, while never writing plaintext to disk.
 */
@UnstableApi
class VaultEncryptedDataSource(
    private val session: VaultSession,
) : BaseDataSource(/* isNetwork = */ false) {

    private var uri: Uri? = null
    private var raf: RandomAccessFile? = null
    private var fileLength: Long = 0L
    private var header: VaultFileHeader? = null
    private var fileKey: ByteArray? = null
    private var keySpec: SecretKeySpec? = null
    private var cipherReadBuf: ByteArray? = null
    private var currentPosition: Long = 0L
    private var bytesRemaining: Long = 0L
    private var opened: Boolean = false

    private val chunkCache = object : LinkedHashMap<Long, ByteArray>(CHUNK_CACHE_CAPACITY + 2, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ByteArray>?): Boolean {
            if (size > CHUNK_CACHE_CAPACITY) {
                eldest?.value?.fill(0)
                return true
            }
            return false
        }
    }

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)

        val filePath = dataSpec.uri.path
            ?: throw IOException("Invalid encrypted media URI: ${dataSpec.uri}")
        val file = File(filePath)
        if (!file.exists()) {
            throw IOException("Encrypted media file not found: $filePath")
        }

        try {
            val accessFile = RandomAccessFile(file, "r")
            raf = accessFile
            fileLength = accessFile.length()

            val parsedHeader = ChunkedAesGcmCrypto.readHeader(accessFile)
            header = parsedHeader

            val derivedKey = session.withVmk { vmk ->
                ChunkedAesGcmCrypto.deriveFileKey(vmk, parsedHeader.baseNonce)
            }
            fileKey = derivedKey
            keySpec = SecretKeySpec(derivedKey, "AES")
            cipherReadBuf = ByteArray(parsedHeader.encryptedChunkSize)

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

            clearChunkCache()
            opened = true
            transferStarted(dataSpec)
            return bytesRemaining
        } catch (e: IOException) {
            close()
            throw e
        } catch (e: Exception) {
            close()
            throw IOException("Failed to open encrypted media: ${e.message}", e)
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val accessFile = raf ?: throw IOException("DataSource not open")
        val hdr = header ?: throw IOException("Header not loaded")
        val spec = keySpec ?: throw IOException("File key not initialized")

        val chunkIndex = currentPosition / hdr.chunkSize
        val inChunkOffset = (currentPosition % hdr.chunkSize).toInt()

        val plainChunk = chunkCache[chunkIndex] ?: run {
            val decrypted = try {
                ChunkedAesGcmCrypto.decryptChunkWithKeySpec(
                    raf = accessFile,
                    fileLength = fileLength,
                    header = hdr,
                    keySpec = spec,
                    chunkIndex = chunkIndex,
                    reusableCipherBuf = cipherReadBuf,
                )
            } catch (e: Exception) {
                throw IOException("Authenticated decryption failed at chunk $chunkIndex", e)
            }
            chunkCache[chunkIndex] = decrypted
            decrypted
        }

        val availableInChunk = plainChunk.size - inChunkOffset
        if (availableInChunk <= 0) {
            return C.RESULT_END_OF_INPUT
        }

        val toCopy = minOf(length.toLong(), bytesRemaining, availableInChunk.toLong()).toInt()
        System.arraycopy(plainChunk, inChunkOffset, buffer, offset, toCopy)
        currentPosition += toCopy
        bytesRemaining -= toCopy
        bytesTransferred(toCopy)
        return toCopy
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        try {
            raf?.close()
        } catch (_: IOException) {
            // ignore close error
        } finally {
            raf = null
            fileLength = 0L
            header = null
            fileKey?.fill(0)
            fileKey = null
            keySpec = null
            cipherReadBuf = null
            clearChunkCache()
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }

    private fun clearChunkCache() {
        chunkCache.values.forEach { it.fill(0) }
        chunkCache.clear()
    }

    class Factory(private val session: VaultSession) : DataSource.Factory {
        override fun createDataSource(): DataSource = VaultEncryptedDataSource(session)
    }

    companion object {
        private const val CHUNK_CACHE_CAPACITY = 8
    }
}
