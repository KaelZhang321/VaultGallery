package com.vaultgallery.app.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException

class ChunkedAesGcmCryptoTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val random = SecureRandom()

    private fun randomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

    @Test
    fun envelopeKeyHeader_createUnlockWrongPasswordAndRotate() {
        val originalPwd = "MyStrongVaultPass!2026".toCharArray()
        val (header, vmk) = VaultKeyHeader.createNew(originalPwd, iterations = 10_000)

        val unwrapped = VaultKeyHeader.unwrapVmk(header, "MyStrongVaultPass!2026".toCharArray())
        assertNotNull(unwrapped)
        assertArrayEquals(vmk, unwrapped)

        val wrong = VaultKeyHeader.unwrapVmk(header, "WrongPassword".toCharArray())
        assertNull(wrong)

        // Rotate password without changing VMK
        val rotatedHeader = VaultKeyHeader.wrapVmk(vmk, "NewMasterPass#99".toCharArray(), iterations = 10_000)
        assertNull(VaultKeyHeader.unwrapVmk(rotatedHeader, "MyStrongVaultPass!2026".toCharArray()))
        val unwrappedNew = VaultKeyHeader.unwrapVmk(rotatedHeader, "NewMasterPass#99".toCharArray())
        assertArrayEquals(vmk, unwrappedNew)
    }

    @Test
    fun chunkedEncryptDecrypt_emptySmallBoundaryAndMultiChunk() {
        val vmk = randomBytes(32)
        val sizes = listOf(0, 17, 65536, 65536 * 2, 65536 * 3 + 12345)

        for (size in sizes) {
            val plain = randomBytes(size)
            val encryptedFile = File(tempFolder.root, "sample_$size.vlt")
            val result = ChunkedAesGcmCrypto.encryptStream(
                input = ByteArrayInputStream(plain),
                outputFile = encryptedFile,
                vmk = vmk,
            )

            assertEquals(size.toLong(), result.plaintextLength)
            val expectedSha = MessageDigest.getInstance("SHA-256")
                .digest(plain)
                .joinToString("") { "%02x".format(it) }
            assertEquals(expectedSha, result.sha256Hex)

            val decrypted = ChunkedAesGcmCrypto.decryptToBytes(encryptedFile, vmk)
            assertArrayEquals("Mismatch for size=$size", plain, decrypted)
        }
    }

    @Test
    fun chunkedRandomAccessSeek_readsOutOfOrderChunksAccurately() {
        val vmk = randomBytes(32)
        val chunkSize = 4096
        val plain = randomBytes(chunkSize * 5 + 777)
        val encryptedFile = File(tempFolder.root, "seekable.vlt")

        ChunkedAesGcmCrypto.encryptStream(
            input = ByteArrayInputStream(plain),
            outputFile = encryptedFile,
            vmk = vmk,
            chunkSize = chunkSize,
        )

        RandomAccessFile(encryptedFile, "r").use { raf ->
            val header = ChunkedAesGcmCrypto.readHeader(raf)
            assertEquals(6L, header.totalChunks)
            val fileKey = ChunkedAesGcmCrypto.deriveFileKey(vmk, header.baseNonce)

            // Read chunk 5 (final), chunk 2, chunk 0 out of order
            val chunk5 = ChunkedAesGcmCrypto.decryptChunk(raf, header, fileKey, 5)
            assertArrayEquals(plain.copyOfRange(chunkSize * 5, plain.size), chunk5)

            val chunk2 = ChunkedAesGcmCrypto.decryptChunk(raf, header, fileKey, 2)
            assertArrayEquals(plain.copyOfRange(chunkSize * 2, chunkSize * 3), chunk2)

            val chunk0 = ChunkedAesGcmCrypto.decryptChunk(raf, header, fileKey, 0)
            assertArrayEquals(plain.copyOfRange(0, chunkSize), chunk0)
        }
    }

    @Test
    fun tamperDetection_bitFlipAndChunkSwapAndWrongKeyFailAuthentication() {
        val vmk = randomBytes(32)
        val wrongVmk = randomBytes(32)
        val chunkSize = 4096
        val plain = randomBytes(chunkSize * 3 + 100)
        val encryptedFile = File(tempFolder.root, "tamper.vlt")

        ChunkedAesGcmCrypto.encryptStream(
            input = ByteArrayInputStream(plain),
            outputFile = encryptedFile,
            vmk = vmk,
            chunkSize = chunkSize,
        )

        // Wrong VMK must fail authentication
        assertThrows(AEADBadTagException::class.java) {
            ChunkedAesGcmCrypto.decryptToBytes(encryptedFile, wrongVmk)
        }

        // Flip 1 bit in chunk 1 ciphertext
        val bitFlippedFile = File(tempFolder.root, "bitflip.vlt")
        encryptedFile.copyTo(bitFlippedFile, overwrite = true)
        RandomAccessFile(bitFlippedFile, "rw").use { raf ->
            val targetPos = ChunkedAesGcmCrypto.HEADER_SIZE + (chunkSize + ChunkedAesGcmCrypto.GCM_TAG_BYTES) + 20L
            raf.seek(targetPos)
            val originalByte = raf.read()
            raf.seek(targetPos)
            raf.write(originalByte xor 0x01)
        }
        assertThrows(AEADBadTagException::class.java) {
            ChunkedAesGcmCrypto.decryptToBytes(bitFlippedFile, vmk)
        }

        // Swap chunk 0 and chunk 1 (AAD binds chunkIndex, so this must fail)
        val swappedFile = File(tempFolder.root, "swapped.vlt")
        encryptedFile.copyTo(swappedFile, overwrite = true)
        val encChunkLen = chunkSize + ChunkedAesGcmCrypto.GCM_TAG_BYTES
        RandomAccessFile(swappedFile, "rw").use { raf ->
            val c0 = ByteArray(encChunkLen)
            val c1 = ByteArray(encChunkLen)
            raf.seek(ChunkedAesGcmCrypto.HEADER_SIZE.toLong())
            raf.readFully(c0)
            raf.readFully(c1)
            raf.seek(ChunkedAesGcmCrypto.HEADER_SIZE.toLong())
            raf.write(c1)
            raf.write(c0)
        }
        assertThrows(AEADBadTagException::class.java) {
            ChunkedAesGcmCrypto.decryptToBytes(swappedFile, vmk)
        }
    }
}
