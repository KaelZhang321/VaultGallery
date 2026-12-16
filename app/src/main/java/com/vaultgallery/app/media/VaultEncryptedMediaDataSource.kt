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
import javax.crypto.spec.SecretKeySpec

/**
 * Android [MediaDataSource] backed directly by VLT1 chunked AES-256-GCM files,
 * enabling in-memory encrypted video frame capture (screenshots, cover picker, AI indexing)
 * via [MediaMetadataRetriever] without writing any plaintext video or image file to flash storage.
 */
class VaultEncryptedMediaDataSource(
    encryptedFile: File,
    session: VaultSession,
) : MediaDataSource() {

    private val raf = RandomAccessFile(encryptedFile, "r")
    private val fileLength = raf.length()
    private val header = ChunkedAesGcmCrypto.readHeader(raf)
    private val fileKey = session.withVmk { vmk ->
        ChunkedAesGcmCrypto.deriveFileKey(vmk, header.baseNonce)
    }
    private val keySpec = SecretKeySpec(fileKey, "AES")
    private val cipherReadBuf = ByteArray(header.encryptedChunkSize)

    private val chunkCache = object : LinkedHashMap<Long, ByteArray>(CHUNK_CACHE_CAPACITY + 2, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ByteArray>?): Boolean {
            if (size > CHUNK_CACHE_CAPACITY) {
                eldest?.value?.fill(0)
                return true
            }
            return false
        }
    }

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

            val plainChunk = chunkCache[chunkIndex] ?: run {
                val decrypted = ChunkedAesGcmCrypto.decryptChunkWithKeySpec(
                    raf = raf,
                    fileLength = fileLength,
                    header = header,
                    keySpec = keySpec,
                    chunkIndex = chunkIndex,
                    reusableCipherBuf = cipherReadBuf,
                )
                chunkCache[chunkIndex] = decrypted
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
        chunkCache.values.forEach { it.fill(0) }
        chunkCache.clear()
    }

    companion object {
        private const val CHUNK_CACHE_CAPACITY = 4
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
