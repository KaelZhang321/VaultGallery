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

/**
 * Zero-plaintext, O(1)-seekable Media3 DataSource backed by ChunkedAesGcmCrypto (.vlt).
 * Decrypts only the single 64 KiB chunk covering the current playback position in RAM,
 * enabling smooth scrubbing on multi-GB encrypted videos without writing plaintext to disk.
 */
@UnstableApi
class VaultEncryptedDataSource(
    private val session: VaultSession,
) : BaseDataSource(/* isNetwork = */ false) {

    private var uri: Uri? = null
    private var raf: RandomAccessFile? = null
    private var header: VaultFileHeader? = null
    private var fileKey: ByteArray? = null
    private var currentPosition: Long = 0L
    private var bytesRemaining: Long = 0L
    private var opened: Boolean = false

    private var cachedChunkIndex: Long = -1L
    private var cachedChunkData: ByteArray? = null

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

            val parsedHeader = ChunkedAesGcmCrypto.readHeader(accessFile)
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

            cachedChunkIndex = -1L
            cachedChunkData = null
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
        val key = fileKey ?: throw IOException("File key not initialized")

        val chunkIndex = currentPosition / hdr.chunkSize
        val inChunkOffset = (currentPosition % hdr.chunkSize).toInt()

        val plainChunk = if (chunkIndex == cachedChunkIndex && cachedChunkData != null) {
            cachedChunkData!!
        } else {
            val decrypted = try {
                ChunkedAesGcmCrypto.decryptChunk(accessFile, hdr, key, chunkIndex)
            } catch (e: Exception) {
                throw IOException("Authenticated decryption failed at chunk $chunkIndex", e)
            }
            cachedChunkData?.fill(0)
            cachedChunkData = decrypted
            cachedChunkIndex = chunkIndex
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
            header = null
            fileKey?.fill(0)
            fileKey = null
            cachedChunkData?.fill(0)
            cachedChunkData = null
            cachedChunkIndex = -1L
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }

    class Factory(private val session: VaultSession) : DataSource.Factory {
        override fun createDataSource(): DataSource = VaultEncryptedDataSource(session)
    }
}
