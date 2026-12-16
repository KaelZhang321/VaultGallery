package com.vaultgallery.app.ai

import com.vaultgallery.app.data.MediaType
import com.vaultgallery.app.data.MediaVisualFingerprintEntity
import com.vaultgallery.app.data.VaultMediaEntity
import com.vaultgallery.app.ui.UnifiedLibraryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerceptualHashAndAiTest {

    @Test
    fun `dHash serialization and Hamming distance roundtrip accurately`() {
        val gradA = IntArray(72) { idx -> (idx % 9) * 28 }
        val gradB = IntArray(72) { idx -> (idx % 9) * 28 + 2 } // Tiny brightness shift
        val inverted = IntArray(72) { idx -> (8 - (idx % 9)) * 28 }

        val hA = PerceptualHashEngine.computeDHash64FromGray9x8(gradA)
        val hB = PerceptualHashEngine.computeDHash64FromGray9x8(gradB)
        val hInv = PerceptualHashEngine.computeDHash64FromGray9x8(inverted)

        assertEquals(0, PerceptualHashEngine.hammingDistance(hA, hB))
        assertTrue(PerceptualHashEngine.hammingDistance(hA, hInv) >= 56)

        val blob = PerceptualHashEngine.serializeHashes(longArrayOf(hA, hInv))
        assertEquals(16, blob.size)
        val restored = PerceptualHashEngine.deserializeHashes(blob)
        assertEquals(2, restored.size)
        assertEquals(hA, restored[0])
        assertEquals(hInv, restored[1])
    }

    @Test
    fun `video clustering groups same content at different resolutions and keeps best quality`() {
        val hashes = longArrayOf(0x1122334455667788L, 0x2233445566778899L, 0x33445566778899AAL)
        val slightlyDifferent = longArrayOf(0x1122334455667789L, 0x2233445566778898L, 0x33445566778899ABL)
        val unrelated = longArrayOf(-1L, 0L, 0x5555555555555555L)

        val hdVault = VaultMediaEntity(
            id = "hd1",
            originalName = "clip_1080p.mp4",
            mimeType = "video/mp4",
            mediaType = MediaType.VIDEO,
            sizeBytes = 80_000_000L,
            durationMs = 60_000L,
            width = 1920,
            height = 1080,
            createdAt = 1L,
            importedAt = 1L,
            sha256 = "aaa",
        )
        val sdVault = VaultMediaEntity(
            id = "sd1",
            originalName = "clip_720p.mp4",
            mimeType = "video/mp4",
            mediaType = MediaType.VIDEO,
            sizeBytes = 25_000_000L,
            durationMs = 60_500L,
            width = 1280,
            height = 720,
            createdAt = 2L,
            importedAt = 2L,
            sha256 = "bbb",
        )
        val otherVault = VaultMediaEntity(
            id = "other",
            originalName = "different.mp4",
            mimeType = "video/mp4",
            mediaType = MediaType.VIDEO,
            sizeBytes = 40_000_000L,
            durationMs = 60_000L,
            width = 1920,
            height = 1080,
            createdAt = 3L,
            importedAt = 3L,
            sha256 = "ccc",
        )

        val items = listOf(
            UnifiedLibraryItem("vault:sd1", sdVault.originalName, MediaType.VIDEO, sdVault.sizeBytes, sdVault.durationMs, 2L, false, true, "加密保险箱", vaultEntity = sdVault),
            UnifiedLibraryItem("vault:hd1", hdVault.originalName, MediaType.VIDEO, hdVault.sizeBytes, hdVault.durationMs, 1L, false, true, "加密保险箱", vaultEntity = hdVault),
            UnifiedLibraryItem("vault:other", otherVault.originalName, MediaType.VIDEO, otherVault.sizeBytes, otherVault.durationMs, 3L, false, true, "加密保险箱", vaultEntity = otherVault),
        )
        val fps = mapOf(
            "vault:hd1" to MediaVisualFingerprintEntity("vault:hd1", 60_000L, 1920, 1080, hdVault.sizeBytes, PerceptualHashEngine.serializeHashes(hashes)),
            "vault:sd1" to MediaVisualFingerprintEntity("vault:sd1", 60_500L, 1280, 720, sdVault.sizeBytes, PerceptualHashEngine.serializeHashes(slightlyDifferent)),
            "vault:other" to MediaVisualFingerprintEntity("vault:other", 60_000L, 1920, 1080, otherVault.sizeBytes, PerceptualHashEngine.serializeHashes(unrelated)),
        )

        val groups = PerceptualHashEngine.clusterByFingerprints(items, fps, DedupSensitivity.STANDARD)
        assertEquals(1, groups.size)
        val group = groups.first()
        assertEquals(2, group.candidates.size)
        assertTrue(group.candidates.first().isRecommendedKeep)
        assertEquals("vault:hd1", group.candidates.first().item.key)
        assertEquals(25_000_000L, group.reclaimableBytes)
    }

    @Test
    fun `SQ8 quantization preserves cosine similarity accurately`() {
        val rawA = LocalVisualAiEngine.l2Normalize(FloatArray(64) { if (it < 16) 1.0f else 0.05f })
        val rawB = LocalVisualAiEngine.l2Normalize(FloatArray(64) { if (it < 16) 0.95f else 0.08f })
        val rawC = LocalVisualAiEngine.l2Normalize(FloatArray(64) { if (it >= 48) 1.0f else 0.02f })

        val (qA, sA) = LocalVisualAiEngine.quantizeSq8(rawA)
        val (qB, sB) = LocalVisualAiEngine.quantizeSq8(rawB)
        val (qC, sC) = LocalVisualAiEngine.quantizeSq8(rawC)

        val simAB = LocalVisualAiEngine.cosineSimilarity(
            LocalVisualAiEngine.dequantizeSq8(qA, sA),
            LocalVisualAiEngine.dequantizeSq8(qB, sB),
        )
        val simAC = LocalVisualAiEngine.cosineSimilarity(
            LocalVisualAiEngine.dequantizeSq8(qA, sA),
            LocalVisualAiEngine.dequantizeSq8(qC, sC),
        )

        assertTrue("Expected similar vectors > 0.95, got $simAB", simAB > 0.95f)
        assertTrue("Expected dissimilar vectors < 0.25, got $simAC", simAC < 0.25f)
    }
}
