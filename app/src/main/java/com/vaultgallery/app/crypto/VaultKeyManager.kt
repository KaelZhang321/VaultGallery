package com.vaultgallery.app.crypto

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
private data class BiometricWrappedVmk(
    val ivBase64: String,
    val ciphertextBase64: String,
)

class VaultKeyManager(
    context: Context,
    val session: VaultSession,
) {
    private val realVaultDir = File(context.filesDir, "vault").apply { mkdirs() }
    private val decoyVaultDir = File(context.filesDir, "vault_decoy").apply { mkdirs() }

    private val keyHeaderFile = File(realVaultDir, KEY_HEADER_FILE_NAME)
    private val decoyKeyHeaderFile = File(decoyVaultDir, DECOY_KEY_HEADER_FILE_NAME)
    private val biometricBlobFile = File(realVaultDir, BIOMETRIC_BLOB_FILE_NAME)

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    init {
        ensureNoMedia(realVaultDir)
        ensureNoMedia(decoyVaultDir)
    }

    private fun ensureNoMedia(dir: File) {
        val noMedia = File(dir, ".nomedia")
        if (!noMedia.exists()) {
            runCatching { noMedia.createNewFile() }
        }
    }

    fun getVaultDir(): File = realVaultDir

    private fun activeVaultDir(): File = if (session.isDecoyMode) decoyVaultDir else realVaultDir

    fun getMediaDir(): File = File(activeVaultDir(), "media").apply { mkdirs() }
    fun getThumbsDir(): File = File(activeVaultDir(), "thumbs").apply { mkdirs() }
    fun getSpritesDir(): File = File(activeVaultDir(), "sprites").apply { mkdirs() }
    fun getKeyHeaderFile(): File = keyHeaderFile

    fun isVaultInitialized(): Boolean = keyHeaderFile.exists()

    fun isDecoyConfigured(): Boolean = decoyKeyHeaderFile.exists()

    fun readKeyHeaderOrNull(): VaultKeyHeader? {
        if (!keyHeaderFile.exists()) return null
        return runCatching {
            json.decodeFromString<VaultKeyHeader>(keyHeaderFile.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun readDecoyHeaderOrNull(): VaultKeyHeader? {
        if (!decoyKeyHeaderFile.exists()) return null
        return runCatching {
            json.decodeFromString<VaultKeyHeader>(decoyKeyHeaderFile.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun readKeyHeaderJsonOrNull(): String? {
        if (!keyHeaderFile.exists()) return null
        return keyHeaderFile.readText(Charsets.UTF_8)
    }

    suspend fun createNewVault(masterPassword: CharArray) = withContext(Dispatchers.Default) {
        val (header, vmk) = VaultKeyHeader.createNew(masterPassword)
        try {
            saveKeyHeader(keyHeaderFile, header)
            session.unlock(vmk, VaultMode.REAL)
        } finally {
            vmk.fill(0)
        }
    }

    /**
     * Attempts to unlock the real vault first; if that fails and a decoy vault is configured,
     * checks the decoy password and seamlessly enters [VaultMode.DECOY] with an isolated VMK.
     */
    suspend fun unlockWithPassword(masterPassword: CharArray): VaultMode = withContext(Dispatchers.Default) {
        val realHeader = readKeyHeaderOrNull() ?: return@withContext VaultMode.LOCKED
        val realVmk = VaultKeyHeader.unwrapVmk(realHeader, masterPassword)
        if (realVmk != null) {
            try {
                session.unlock(realVmk, VaultMode.REAL)
                return@withContext VaultMode.REAL
            } finally {
                realVmk.fill(0)
            }
        }

        val decoyHeader = readDecoyHeaderOrNull()
        if (decoyHeader != null) {
            val decoyVmk = VaultKeyHeader.unwrapVmk(decoyHeader, masterPassword)
            if (decoyVmk != null) {
                try {
                    session.unlock(decoyVmk, VaultMode.DECOY)
                    return@withContext VaultMode.DECOY
                } finally {
                    decoyVmk.fill(0)
                }
            }
        }

        VaultMode.LOCKED
    }

    /**
     * Configures or rotates the isolated Decoy Vault password.
     * Returns an error message if invalid (e.g. matches the real password), or null on success.
     */
    suspend fun configureDecoyPassword(decoyPassword: CharArray): String? = withContext(Dispatchers.Default) {
        if (decoyPassword.size < 4) return@withContext "伪装密码至少需要 4 位字符"
        val realHeader = readKeyHeaderOrNull() ?: return@withContext "真实保险箱尚未初始化"

        // Ensure decoy password does NOT match the real master password
        val collidesWithReal = VaultKeyHeader.unwrapVmk(realHeader, decoyPassword)
        if (collidesWithReal != null) {
            collidesWithReal.fill(0)
            return@withContext "伪装密码不能与真实主密码相同"
        }

        val (header, decoyVmk) = VaultKeyHeader.createNew(decoyPassword)
        try {
            decoyVaultDir.mkdirs()
            ensureNoMedia(decoyVaultDir)
            saveKeyHeader(decoyKeyHeaderFile, header)
            null
        } finally {
            decoyVmk.fill(0)
        }
    }

    suspend fun disableDecoyVault() = withContext(Dispatchers.IO) {
        decoyVaultDir.deleteRecursively()
        decoyVaultDir.mkdirs()
        ensureNoMedia(decoyVaultDir)
    }

    suspend fun restoreFromCloudHeader(headerJson: String, masterPassword: CharArray): Boolean =
        withContext(Dispatchers.Default) {
            val header = runCatching { json.decodeFromString<VaultKeyHeader>(headerJson) }
                .getOrNull() ?: return@withContext false
            val vmk = VaultKeyHeader.unwrapVmk(header, masterPassword) ?: return@withContext false
            try {
                saveKeyHeader(keyHeaderFile, header)
                session.unlock(vmk, VaultMode.REAL)
                true
            } finally {
                vmk.fill(0)
            }
        }

    suspend fun changeMasterPassword(currentPassword: CharArray, newPassword: CharArray): Boolean =
        withContext(Dispatchers.Default) {
            val header = readKeyHeaderOrNull() ?: return@withContext false
            val vmk = VaultKeyHeader.unwrapVmk(header, currentPassword) ?: return@withContext false
            try {
                val newHeader = VaultKeyHeader.wrapVmk(vmk, newPassword)
                saveKeyHeader(keyHeaderFile, newHeader)
                session.unlock(vmk, VaultMode.REAL)
                true
            } finally {
                vmk.fill(0)
            }
        }

    fun isBiometricEnabled(): Boolean = biometricBlobFile.exists() && getBiometricSecretKey() != null

    fun createBiometricEncryptCipher(): Cipher {
        val secretKey = generateOrReplaceBiometricKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        return cipher
    }

    fun saveBiometricWrappedVmk(authenticatedCipher: Cipher) {
        if (session.isDecoyMode) return
        session.withVmk { vmk ->
            val ciphertext = authenticatedCipher.doFinal(vmk)
            val blob = BiometricWrappedVmk(
                ivBase64 = Base64.getEncoder().encodeToString(authenticatedCipher.iv),
                ciphertextBase64 = Base64.getEncoder().encodeToString(ciphertext),
            )
            biometricBlobFile.writeText(json.encodeToString(blob), Charsets.UTF_8)
        }
    }

    fun createBiometricDecryptCipher(): Cipher? {
        if (!biometricBlobFile.exists()) return null
        val blob = runCatching {
            json.decodeFromString<BiometricWrappedVmk>(biometricBlobFile.readText(Charsets.UTF_8))
        }.getOrNull() ?: return null

        val secretKey = getBiometricSecretKey() ?: return null
        return try {
            val iv = Base64.getDecoder().decode(blob.ivBase64)
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            disableBiometric()
            null
        } catch (_: Exception) {
            null
        }
    }

    fun unlockWithBiometricCipher(authenticatedCipher: Cipher): Boolean {
        if (!biometricBlobFile.exists()) return false
        val blob = runCatching {
            json.decodeFromString<BiometricWrappedVmk>(biometricBlobFile.readText(Charsets.UTF_8))
        }.getOrNull() ?: return false

        val ciphertext = Base64.getDecoder().decode(blob.ciphertextBase64)
        val vmk = runCatching { authenticatedCipher.doFinal(ciphertext) }.getOrNull() ?: return false
        return try {
            if (vmk.size == 32) {
                session.unlock(vmk, VaultMode.REAL)
                true
            } else {
                false
            }
        } finally {
            vmk.fill(0)
        }
    }

    fun disableBiometric() {
        biometricBlobFile.delete()
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(BIOMETRIC_KEY_ALIAS)) {
                ks.deleteEntry(BIOMETRIC_KEY_ALIAS)
            }
        }
    }

    private fun saveKeyHeader(targetFile: File, header: VaultKeyHeader) {
        val tmp = File(targetFile.parentFile, "${targetFile.name}.tmp")
        tmp.writeText(json.encodeToString(header), Charsets.UTF_8)
        if (targetFile.exists()) targetFile.delete()
        tmp.renameTo(targetFile)
    }

    private fun getBiometricSecretKey(): SecretKey? {
        return runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            ks.getKey(BIOMETRIC_KEY_ALIAS, null) as? SecretKey
        }.getOrNull()
    }

    private fun generateOrReplaceBiometricKey(): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            BIOMETRIC_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }

        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
    }

    companion object {
        const val KEY_HEADER_FILE_NAME = "vault_key_header.json"
        private const val DECOY_KEY_HEADER_FILE_NAME = "decoy_key_header.json"
        private const val BIOMETRIC_BLOB_FILE_NAME = "biometric_vmk.json"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val BIOMETRIC_KEY_ALIAS = "vaultgallery_biometric_vmk_v1"
    }
}
