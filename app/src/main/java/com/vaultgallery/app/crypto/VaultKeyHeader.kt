package com.vaultgallery.app.crypto

import kotlinx.serialization.Serializable
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class VaultKeyHeader(
    val version: Int = 1,
    val kdf: String = KDF_ALGORITHM,
    val iterations: Int = DEFAULT_ITERATIONS,
    val saltBase64: String,
    val wrappedVmkIvBase64: String,
    val wrappedVmkCiphertextBase64: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        const val DEFAULT_ITERATIONS = 210_000
        private const val SALT_BYTES = 32
        private const val KEY_BYTES = 32
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private val WRAP_AAD = "VLT1-VMK-WRAP".toByteArray(Charsets.UTF_8)
        private val secureRandom = SecureRandom()

        fun createNew(
            masterPassword: CharArray,
            iterations: Int = DEFAULT_ITERATIONS,
        ): Pair<VaultKeyHeader, ByteArray> {
            val vmk = ByteArray(KEY_BYTES).also { secureRandom.nextBytes(it) }
            val header = wrapVmk(vmk, masterPassword, iterations)
            return header to vmk
        }

        fun wrapVmk(
            vmk: ByteArray,
            masterPassword: CharArray,
            iterations: Int = DEFAULT_ITERATIONS,
        ): VaultKeyHeader {
            require(vmk.size == KEY_BYTES) { "VMK must be 32 bytes" }
            val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
            val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
            val kek = deriveKek(masterPassword, salt, iterations)
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(kek, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.updateAAD(WRAP_AAD)
                val wrapped = cipher.doFinal(vmk)
                return VaultKeyHeader(
                    version = 1,
                    kdf = KDF_ALGORITHM,
                    iterations = iterations,
                    saltBase64 = Base64.getEncoder().encodeToString(salt),
                    wrappedVmkIvBase64 = Base64.getEncoder().encodeToString(iv),
                    wrappedVmkCiphertextBase64 = Base64.getEncoder().encodeToString(wrapped),
                )
            } finally {
                kek.fill(0)
            }
        }

        fun unwrapVmk(header: VaultKeyHeader, masterPassword: CharArray): ByteArray? {
            val salt = Base64.getDecoder().decode(header.saltBase64)
            val iv = Base64.getDecoder().decode(header.wrappedVmkIvBase64)
            val ciphertext = Base64.getDecoder().decode(header.wrappedVmkCiphertextBase64)
            val kek = deriveKek(masterPassword, salt, header.iterations)
            return try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(kek, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.updateAAD(WRAP_AAD)
                val vmk = cipher.doFinal(ciphertext)
                if (vmk.size == KEY_BYTES) vmk else null
            } catch (_: Exception) {
                null
            } finally {
                kek.fill(0)
            }
        }

        private fun deriveKek(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
            val spec = PBEKeySpec(password, salt, iterations, KEY_BYTES * 8)
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            return try {
                factory.generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }
    }
}
