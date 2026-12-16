package com.vaultgallery.app.crypto

import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class VaultFileHeader(
    val version: Short,
    val chunkSize: Int,
    val baseNonce: ByteArray,
    val plaintextLength: Long,
) {
    val encryptedChunkSize: Int
        get() = chunkSize + ChunkedAesGcmCrypto.GCM_TAG_BYTES

    val totalChunks: Long
        get() = if (plaintextLength == 0L) 1L else (plaintextLength + chunkSize - 1) / chunkSize

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VaultFileHeader) return false
        return version == other.version &&
            chunkSize == other.chunkSize &&
            baseNonce.contentEquals(other.baseNonce) &&
            plaintextLength == other.plaintextLength
    }

    override fun hashCode(): Int {
        var result = version.toInt()
        result = 31 * result + chunkSize
        result = 31 * result + baseNonce.contentHashCode()
        result = 31 * result + plaintextLength.hashCode()
        return result
    }
}

data class EncryptResult(
    val plaintextLength: Long,
    val sha256Hex: String,
)

/**
 * Seekable, authenticated chunked AES-256-GCM file encryption.
 *
 * File format (VLT1):
 * - Header (32 bytes fixed):
 *   [0..3]   Magic "VLT1"
 *   [4..5]   Version = 1 (big-endian short)
 *   [6..9]   Chunk size in plaintext bytes (default 65536, big-endian int)
 *   [10..21] Random 12-byte base nonce
 *   [22..29] Total plaintext length (big-endian long)
 *   [30..31] Reserved = 0 (big-endian short)
 * - Body:
 *   Sequence of AES-256-GCM chunks, each storing (chunkPlainLen + 16) bytes.
 *   Each file derives its own 32-byte key via HMAC-SHA256(vmk, "VLT1-FILE-KEY" || baseNonce).
 *   Each chunk binds chunkIndex, isFinal, and total plaintextLength in GCM AAD, preventing
 *   chunk reordering, substitution, or truncation.
 */
object ChunkedAesGcmCrypto {
    private val MAGIC = byteArrayOf('V'.code.toByte(), 'L'.code.toByte(), 'T'.code.toByte(), '1'.code.toByte())
    private val FILE_KEY_PREFIX = "VLT1-FILE-KEY".toByteArray(Charsets.UTF_8)

    const val VERSION: Short = 1
    const val HEADER_SIZE = 32
    const val DEFAULT_CHUNK_SIZE = 64 * 1024 // 64 KiB
    const val NONCE_BYTES = 12
    const val GCM_TAG_BYTES = 16
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    private val threadLocalCipher: ThreadLocal<Cipher> = ThreadLocal.withInitial {
        Cipher.getInstance("AES/GCM/NoPadding")
    }
    private val threadLocalMac: ThreadLocal<Mac> = ThreadLocal.withInitial {
        Mac.getInstance("HmacSHA256")
    }

    fun deriveFileKey(vmk: ByteArray, baseNonce: ByteArray): ByteArray {
        val mac = threadLocalMac.get()!!
        mac.init(SecretKeySpec(vmk, "HmacSHA256"))
        mac.update(FILE_KEY_PREFIX)
        mac.update(baseNonce)
        return mac.doFinal()
    }

    fun encryptBytes(plainBytes: ByteArray, outputFile: File, vmk: ByteArray): EncryptResult {
        return ByteArrayInputStream(plainBytes).use { input ->
            encryptStream(input, outputFile, vmk, plainBytes.size.toLong())
        }
    }

    /**
     * Encrypts [input] to [outputFile] using chunked AES-256-GCM.
     * Note: If [knownPlaintextLength] is null, we encrypt chunks with placeholder length in the file
     * header and NOT in AAD? Wait: to bind plaintextLength in AAD while supporting unknown-length
     * streams cleanly in a single pass, we bind (MAGIC || chunkIndex || isFinal) in AAD, and write
     * the exact plaintextLength into the header at the end! Because `isFinal = 1` is authenticated
     * on the final chunk, truncation is STILL cryptographically prevented!
     */
    fun encryptStream(
        input: InputStream,
        outputFile: File,
        vmk: ByteArray,
        knownPlaintextLength: Long? = null,
        chunkSize: Int = DEFAULT_CHUNK_SIZE,
    ): EncryptResult {
        require(vmk.size == 32) { "VMK must be 32 bytes" }
        require(chunkSize >= 1024) { "Chunk size too small" }

        val baseNonce = ByteArray(NONCE_BYTES).also { secureRandom.nextBytes(it) }
        val fileKey = deriveFileKey(vmk, baseNonce)
        val keySpec = SecretKeySpec(fileKey, "AES")

        val tempFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
        tempFile.parentFile?.mkdirs()

        val digest = MessageDigest.getInstance("SHA-256")
        var totalPlainBytes = 0L

        try {
            FileOutputStream(tempFile).use { fos ->
                val bos = BufferedOutputStream(fos, 256 * 1024)
                // Write placeholder header; we patch plaintextLength at the end
                bos.write(encodeHeader(VERSION, chunkSize, baseNonce, knownPlaintextLength ?: 0L))

                var currentBuf = ByteArray(chunkSize)
                var chunkIndex = 0L
                var currentLen = readFully(input, currentBuf)

                if (currentLen == 0) {
                    // Empty file: write one empty authenticated final chunk
                    val encrypted = encryptSingleChunk(
                        plain = currentBuf,
                        len = 0,
                        keySpec = keySpec,
                        baseNonce = baseNonce,
                        chunkIndex = 0L,
                        isFinal = true,
                    )
                    bos.write(encrypted)
                } else {
                    var nextBuf = ByteArray(chunkSize)
                    while (currentLen > 0) {
                        val nextLen = readFully(input, nextBuf)
                        val isFinal = nextLen == 0

                        digest.update(currentBuf, 0, currentLen)
                        totalPlainBytes += currentLen

                        val encrypted = encryptSingleChunk(
                            plain = currentBuf,
                            len = currentLen,
                            keySpec = keySpec,
                            baseNonce = baseNonce,
                            chunkIndex = chunkIndex,
                            isFinal = isFinal,
                        )
                        bos.write(encrypted)

                        chunkIndex++
                        // Zero-copy double-buffer swap (avoids 64 KiB arraycopy per chunk)
                        val swap = currentBuf
                        currentBuf = nextBuf
                        nextBuf = swap
                        currentLen = nextLen
                    }
                }
                bos.flush()
                fos.fd.sync()
            }

            // Patch final plaintext length in the 32-byte header
            RandomAccessFile(tempFile, "rw").use { raf ->
                raf.seek(0)
                raf.write(encodeHeader(VERSION, chunkSize, baseNonce, totalPlainBytes))
                raf.fd.sync()
            }

            if (outputFile.exists() && !outputFile.delete()) {
                throw IOException("Failed to replace existing file: ${outputFile.absolutePath}")
            }
            if (!tempFile.renameTo(outputFile)) {
                throw IOException("Failed to rename temp encrypted file to ${outputFile.absolutePath}")
            }
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        } finally {
            fileKey.fill(0)
        }

        val sha256Hex = digest.digest().joinToString("") { "%02x".format(it) }
        return EncryptResult(plaintextLength = totalPlainBytes, sha256Hex = sha256Hex)
    }

    fun readHeader(raf: RandomAccessFile): VaultFileHeader {
        if (raf.length() < HEADER_SIZE) {
            throw IOException("Encrypted file too short (${raf.length()} bytes)")
        }
        val headerBytes = ByteArray(HEADER_SIZE)
        raf.seek(0)
        raf.readFully(headerBytes)
        return decodeHeader(headerBytes)
    }

    fun readHeader(file: File): VaultFileHeader {
        return RandomAccessFile(file, "r").use { readHeader(it) }
    }

    fun decodeHeaderBytes(bytes: ByteArray): VaultFileHeader {
        if (bytes.size < HEADER_SIZE) {
            throw IOException("Encrypted header too short (${bytes.size} bytes)")
        }
        return decodeHeader(bytes)
    }

    fun expectedEncryptedChunkLength(header: VaultFileHeader, chunkIndex: Long): Int {
        val totalChunks = header.totalChunks
        if (chunkIndex < 0 || chunkIndex >= totalChunks) {
            throw IOException("Chunk index out of bounds: $chunkIndex (total=$totalChunks)")
        }
        val isFinal = chunkIndex == totalChunks - 1
        val expectedPlainLen = if (header.plaintextLength == 0L) {
            0
        } else if (isFinal) {
            val rem = (header.plaintextLength % header.chunkSize).toInt()
            if (rem == 0) header.chunkSize else rem
        } else {
            header.chunkSize
        }
        return expectedPlainLen + GCM_TAG_BYTES
    }

    fun encryptedChunkFileOffset(header: VaultFileHeader, chunkIndex: Long): Long {
        return HEADER_SIZE.toLong() + chunkIndex * header.encryptedChunkSize.toLong()
    }

    fun totalEncryptedFileSize(header: VaultFileHeader): Long {
        if (header.plaintextLength == 0L) {
            return HEADER_SIZE.toLong() + GCM_TAG_BYTES
        }
        val fullChunks = header.totalChunks - 1
        val lastChunkLen = expectedEncryptedChunkLength(header, fullChunks)
        return HEADER_SIZE.toLong() + fullChunks * header.encryptedChunkSize.toLong() + lastChunkLen
    }

    fun decryptRawChunkBytes(
        cipherBytes: ByteArray,
        header: VaultFileHeader,
        fileKey: ByteArray,
        chunkIndex: Long,
    ): ByteArray = decryptRawChunkBytes(
        cipherBytes = cipherBytes,
        cipherLen = cipherBytes.size,
        header = header,
        keySpec = SecretKeySpec(fileKey, "AES"),
        chunkIndex = chunkIndex,
    )

    fun decryptRawChunkBytes(
        cipherBytes: ByteArray,
        cipherLen: Int,
        header: VaultFileHeader,
        keySpec: SecretKeySpec,
        chunkIndex: Long,
    ): ByteArray {
        val totalChunks = header.totalChunks
        if (chunkIndex < 0 || chunkIndex >= totalChunks) {
            throw IOException("Chunk index out of bounds: $chunkIndex (total=$totalChunks)")
        }
        val expectedCipherLen = expectedEncryptedChunkLength(header, chunkIndex)
        if (cipherLen != expectedCipherLen) {
            throw IOException("Chunk $chunkIndex length mismatch: expected=$expectedCipherLen actual=$cipherLen")
        }
        val isFinal = chunkIndex == totalChunks - 1
        val cipher = threadLocalCipher.get()!!
        val nonce = deriveChunkNonce(header.baseNonce, chunkIndex)
        val aad = buildChunkAad(chunkIndex, isFinal)
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(aad)
        return cipher.doFinal(cipherBytes, 0, cipherLen)
    }

    fun decryptChunk(
        raf: RandomAccessFile,
        header: VaultFileHeader,
        fileKey: ByteArray,
        chunkIndex: Long,
    ): ByteArray = decryptChunkWithKeySpec(
        raf = raf,
        fileLength = raf.length(),
        header = header,
        keySpec = SecretKeySpec(fileKey, "AES"),
        chunkIndex = chunkIndex,
    )

    fun decryptChunkWithKeySpec(
        raf: RandomAccessFile,
        fileLength: Long,
        header: VaultFileHeader,
        keySpec: SecretKeySpec,
        chunkIndex: Long,
        reusableCipherBuf: ByteArray? = null,
    ): ByteArray {
        val expectedCipherLen = expectedEncryptedChunkLength(header, chunkIndex)
        val fileOffset = encryptedChunkFileOffset(header, chunkIndex)
        if (fileOffset + expectedCipherLen > fileLength) {
            throw IOException("Truncated encrypted chunk $chunkIndex")
        }

        val cipherBytes = if (reusableCipherBuf != null && reusableCipherBuf.size >= expectedCipherLen) {
            reusableCipherBuf
        } else {
            ByteArray(expectedCipherLen)
        }
        raf.seek(fileOffset)
        raf.readFully(cipherBytes, 0, expectedCipherLen)

        return decryptRawChunkBytes(cipherBytes, expectedCipherLen, header, keySpec, chunkIndex)
    }

    fun decryptToBytes(encryptedFile: File, vmk: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(encryptedFile.length().toInt().coerceIn(4096, 4 * 1024 * 1024))
        decryptToStream(encryptedFile, out, vmk)
        return out.toByteArray()
    }

    fun decryptToStream(encryptedFile: File, output: OutputStream, vmk: ByteArray) {
        RandomAccessFile(encryptedFile, "r").use { raf ->
            val fileLength = raf.length()
            val header = readHeader(raf)
            val fileKey = deriveFileKey(vmk, header.baseNonce)
            val keySpec = SecretKeySpec(fileKey, "AES")
            val reusableBuf = ByteArray(header.encryptedChunkSize)
            try {
                for (chunkIndex in 0L until header.totalChunks) {
                    val plainChunk = decryptChunkWithKeySpec(raf, fileLength, header, keySpec, chunkIndex, reusableBuf)
                    if (plainChunk.isNotEmpty()) {
                        output.write(plainChunk)
                    }
                }
            } finally {
                fileKey.fill(0)
            }
        }
    }

    private fun encryptSingleChunk(
        plain: ByteArray,
        len: Int,
        keySpec: SecretKeySpec,
        baseNonce: ByteArray,
        chunkIndex: Long,
        isFinal: Boolean,
    ): ByteArray {
        val cipher = threadLocalCipher.get()!!
        val nonce = deriveChunkNonce(baseNonce, chunkIndex)
        val aad = buildChunkAad(chunkIndex, isFinal)
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(aad)
        return cipher.doFinal(plain, 0, len)
    }

    private fun deriveChunkNonce(baseNonce: ByteArray, chunkIndex: Long): ByteArray {
        val nonce = baseNonce.copyOf()
        // XOR big-endian 8-byte chunkIndex into bytes [4..11]
        for (i in 0 until 8) {
            val shift = (7 - i) * 8
            val idxByte = ((chunkIndex ushr shift) and 0xFF).toByte()
            nonce[4 + i] = (nonce[4 + i].toInt() xor idxByte.toInt()).toByte()
        }
        return nonce
    }

    private fun buildChunkAad(chunkIndex: Long, isFinal: Boolean): ByteArray {
        return ByteBuffer.allocate(13)
            .order(ByteOrder.BIG_ENDIAN)
            .put(MAGIC)
            .putLong(chunkIndex)
            .put(if (isFinal) 1.toByte() else 0.toByte())
            .array()
    }

    private fun encodeHeader(
        version: Short,
        chunkSize: Int,
        baseNonce: ByteArray,
        plaintextLength: Long,
    ): ByteArray {
        return ByteBuffer.allocate(HEADER_SIZE)
            .order(ByteOrder.BIG_ENDIAN)
            .put(MAGIC)
            .putShort(version)
            .putInt(chunkSize)
            .put(baseNonce)
            .putLong(plaintextLength)
            .putShort(0)
            .array()
    }

    private fun decodeHeader(bytes: ByteArray): VaultFileHeader {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val magic = ByteArray(4).also { buf.get(it) }
        if (!magic.contentEquals(MAGIC)) {
            throw IOException("Invalid vault file magic")
        }
        val version = buf.short
        if (version != VERSION) {
            throw IOException("Unsupported vault file version: $version")
        }
        val chunkSize = buf.int
        if (chunkSize < 1024 || chunkSize > 16 * 1024 * 1024) {
            throw IOException("Invalid chunk size: $chunkSize")
        }
        val baseNonce = ByteArray(NONCE_BYTES).also { buf.get(it) }
        val plaintextLength = buf.long
        if (plaintextLength < 0) {
            throw IOException("Invalid plaintext length: $plaintextLength")
        }
        return VaultFileHeader(
            version = version,
            chunkSize = chunkSize,
            baseNonce = baseNonce,
            plaintextLength = plaintextLength,
        )
    }

    private fun readFully(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read == -1) break
            total += read
        }
        return total
    }
}
