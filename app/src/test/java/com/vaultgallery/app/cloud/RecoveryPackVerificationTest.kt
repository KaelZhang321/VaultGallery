package com.vaultgallery.app.cloud

import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultKeyHeader
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class RecoveryPackVerificationTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun validKeyHeaderJson(): String = json.encodeToString(
        VaultKeyHeader(
            version = 1,
            iterations = 210_000,
            saltBase64 = "c2FsdDEyMzQ1Njc4OTA=",
            wrappedVmkIvBase64 = "aXYxMjM0NTY3ODkw",
            wrappedVmkCiphertextBase64 = "Y2lwaGVydGV4dDEyMzQ1Njc4OTA=",
        )
    )

    private fun validEncryptedManifestBase64(): String {
        val dummyBytes = ByteArray(ChunkedAesGcmCrypto.HEADER_SIZE + 32) { it.toByte() }
        return Base64.getEncoder().encodeToString(dummyBytes)
    }

    @Test
    fun `valid recovery pack passes verification`() {
        val headerJson = validKeyHeaderJson()
        val manifestB64 = validEncryptedManifestBase64()
        val checksum = VaultSyncManager.computeRecoveryChecksum(headerJson, manifestB64)
        val envelope = RecoveryPackEnvelope(
            createdAt = 1_700_000_000_000L,
            itemCount = 42,
            folderCount = 3,
            keyHeaderJson = headerJson,
            encryptedManifestBase64 = manifestB64,
            sha256Checksum = checksum,
        )

        val result = VaultSyncManager.verifyRecoveryPackBytes(json.encodeToString(envelope).toByteArray())
        assertTrue(result.valid)
        assertEquals(42, result.itemCount)
        assertEquals(3, result.folderCount)
        assertEquals(1_700_000_000_000L, result.createdAt)
    }

    @Test
    fun `tampered recovery pack fails checksum verification`() {
        val headerJson = validKeyHeaderJson()
        val manifestB64 = validEncryptedManifestBase64()
        val envelope = RecoveryPackEnvelope(
            createdAt = 1_700_000_000_000L,
            itemCount = 10,
            folderCount = 1,
            keyHeaderJson = headerJson,
            encryptedManifestBase64 = manifestB64,
            sha256Checksum = "0000deadbeef",
        )

        val result = VaultSyncManager.verifyRecoveryPackBytes(json.encodeToString(envelope).toByteArray())
        assertFalse(result.valid)
        assertTrue(result.message.contains("校验和"))
    }

    @Test
    fun `recovery pack with blank key header fields fails verification`() {
        val badHeader = json.encodeToString(
            VaultKeyHeader(
                saltBase64 = "",
                wrappedVmkIvBase64 = "",
                wrappedVmkCiphertextBase64 = "",
            )
        )
        val manifestB64 = validEncryptedManifestBase64()
        val checksum = VaultSyncManager.computeRecoveryChecksum(badHeader, manifestB64)
        val envelope = RecoveryPackEnvelope(
            createdAt = 1_700_000_000_000L,
            itemCount = 5,
            folderCount = 0,
            keyHeaderJson = badHeader,
            encryptedManifestBase64 = manifestB64,
            sha256Checksum = checksum,
        )

        val result = VaultSyncManager.verifyRecoveryPackBytes(json.encodeToString(envelope).toByteArray())
        assertFalse(result.valid)
        assertTrue(result.message.contains("主密钥信封"))
    }

    @Test
    fun `malformed json fails gracefully`() {
        val result = VaultSyncManager.verifyRecoveryPackBytes("not valid json".toByteArray())
        assertFalse(result.valid)
    }
}
