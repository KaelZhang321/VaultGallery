package com.vaultgallery.app.media

import android.graphics.Bitmap
import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

/**
 * Android [MediaDataSource] backed directly by VLT1 chunked AES-256-GCM files,
 * enabling in-memory encrypted video frame capture (screenshots) via [MediaMetadataRetriever]
 * without writing any plaintext video or image file to flash storage.
 */
class VaultEncryptedMediaDataSource(
    encryptedFile: File,
    session: VaultSession,
) : MediaDataSource() {

    private val raf = RandomAccessFile(encryptedFile, "r")
    private val header = ChunkedAesGcmCrypto.readHeader(raf)
    private val fileKey = session.withVmk { vmk ->
        ChunkedAesGcmCrypto.deriveFileKey(vmk, header.baseNonce)
    }

    private var cachedChunkIndex = -1L
    private var cachedChunkData: ByteArray? = null

    override fun getSize(): Long = header.plaintextLength

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (size <= 0) return 0
        if (position < 0 || position >= header.plaintextLength) return -1

        val remainingInFile = header.plaintextLength - position
        val toReadTotal = minOf(size.toLong(), remainingInFile).toInt()
        var copied = 0
        var pos = position

        while (copied < toReadTotal) {
            val chunkIndex = pos / header.chunkSize
            val inChunkOffset = (pos % header.chunkSize).toInt()

            val plainChunk = if (chunkIndex == cachedChunkIndex && cachedChunkData != null) {
                cachedChunkData!!
            } else {
                val decrypted = ChunkedAesGcmCrypto.decryptChunk(raf, header, fileKey, chunkIndex)
                cachedChunkData?.fill(0)
                cachedChunkData = decrypted
                cachedChunkIndex = chunkIndex
                decrypted
            }

            val available = plainChunk.size - inChunkOffset
            if (available <= 0) break
            val step = minOf(toReadTotal - copied, available)
            System.arraycopy(plainChunk, inChunkOffset, buffer, offset + copied, step)
            copied += step
            pos += step
        }

        return if (copied == 0) -1 else copied
    }

    override fun close() {
        runCatching { raf.close() }
        fileKey.fill(0)
        cachedChunkData?.fill(0)
        cachedChunkData = null
    }
}

object VideoFrameCapturer {
    suspend fun captureFromEncryptedFile(
        encryptedFile: File,
        positionMs: Long,
        session: VaultSession,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val dataSource = VaultEncryptedMediaDataSource(encryptedFile, session)
        try {
            retriever.setDataSource(dataSource)
            retriever.getFrameAtTime(
                (positionMs.coerceAtLeast(0L)) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { dataSource.close() }
        }
    }

    suspend fun captureFromPlainFile(
        file: File,
        positionMs: Long,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.getFrameAtTime(
                (positionMs.coerceAtLeast(0L)) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
