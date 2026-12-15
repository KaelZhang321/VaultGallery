package com.vaultgallery.app.media

import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.security.SecureRandom

class EncryptedChunkCacheTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val random = SecureRandom()

    @Test
    fun rangeOffsetAndRawChunkDecrypt_matchesFullEncryptedFile() {
        val vmk = ByteArray(32).also { random.nextBytes(it) }
        val chunkSize = 4096
        val plain = ByteArray(chunkSize * 4 + 321).also { random.nextBytes(it) }
        val encFile = File(tempFolder.root, "cloud_sample.vlt")

        ChunkedAesGcmCrypto.encryptStream(
            input = ByteArrayInputStream(plain),
            outputFile = encFile,
            vmk = vmk,
            chunkSize = chunkSize,
        )

        val allEncBytes = encFile.readBytes()
        val header = ChunkedAesGcmCrypto.decodeHeaderBytes(
            allEncBytes.copyOfRange(0, ChunkedAesGcmCrypto.HEADER_SIZE)
        )
        assertEquals(allEncBytes.size.toLong(), ChunkedAesGcmCrypto.totalEncryptedFileSize(header))

        val fileKey = ChunkedAesGcmCrypto.deriveFileKey(vmk, header.baseNonce)

        // Simulate HTTP Range fetch for chunks 2..4 (including final non-aligned chunk)
        val rangeStart = ChunkedAesGcmCrypto.encryptedChunkFileOffset(header, 2).toInt()
        val lastOffset = ChunkedAesGcmCrypto.encryptedChunkFileOffset(header, 4).toInt()
        val lastLen = ChunkedAesGcmCrypto.expectedEncryptedChunkLength(header, 4)
        val rangeSlice = allEncBytes.copyOfRange(rangeStart, lastOffset + lastLen)

        var cursor = 0
        for (idx in 2L..4L) {
            val len = ChunkedAesGcmCrypto.expectedEncryptedChunkLength(header, idx)
            val chunkCipher = rangeSlice.copyOfRange(cursor, cursor + len)
            cursor += len
            val decrypted = ChunkedAesGcmCrypto.decryptRawChunkBytes(chunkCipher, header, fileKey, idx)
            val expectedStart = (idx * chunkSize).toInt()
            val expectedEnd = minOf(expectedStart + chunkSize, plain.size)
            assertArrayEquals(plain.copyOfRange(expectedStart, expectedEnd), decrypted)
        }
    }

    @Test
    fun lruCache_evictsOldestChunksWhenBudgetExceeded() {
        val cacheDir = File(tempFolder.root, "remote_cache")
        val cache = EncryptedChunkCache(cacheDir, maxCacheBytes = 2500L)

        val headerBytes = ByteArray(32) { 1 }
        cache.putHeader("vid1", headerBytes)

        cache.putChunk("vid1", 0, ByteArray(1000) { 10 })
        Thread.sleep(15)
        cache.putChunk("vid1", 1, ByteArray(1000) { 20 })
        Thread.sleep(15)
        // Touch chunk 0 so chunk 1 becomes least recently used
        assertNotNull(cache.getChunk("vid1", 0))
        Thread.sleep(15)
        // Inserting chunk 2 pushes total > 2500 -> should evict chunk 1, keep header & chunk 0 & chunk 2
        cache.putChunk("vid1", 2, ByteArray(1000) { 30 })

        assertNotNull(cache.getHeader("vid1"))
        assertNull(cache.getChunk("vid1", 1))
        assertNotNull(cache.getChunk("vid1", 0))
        assertNotNull(cache.getChunk("vid1", 2))
        assertTrue(cache.getTotalSizeBytes() <= 2500L)

        cache.clearAll()
        assertEquals(0L, cache.getTotalSizeBytes())
    }
}
