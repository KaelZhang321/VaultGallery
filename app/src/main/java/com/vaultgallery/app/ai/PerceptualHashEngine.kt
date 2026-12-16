package com.vaultgallery.app.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultSession
import com.vaultgallery.app.data.MediaType
import com.vaultgallery.app.data.MediaVisualFingerprintDao
import com.vaultgallery.app.data.MediaVisualFingerprintEntity
import com.vaultgallery.app.media.VaultEncryptedMediaDataSource
import com.vaultgallery.app.ui.UnifiedLibraryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs

enum class DedupSensitivity(
    val label: String,
    val maxAvgHamming: Double,
    val maxPhotoHamming: Int,
) {
    STRICT("严格（极高相似）", maxAvgHamming = 5.0, maxPhotoHamming = 4),
    STANDARD("标准（推荐）", maxAvgHamming = 8.0, maxPhotoHamming = 6),
    RELAXED("宽松（含裁剪/水印）", maxAvgHamming = 11.0, maxPhotoHamming = 9),
}

data class SimilarMediaCandidate(
    val item: UnifiedLibraryItem,
    val width: Int,
    val height: Int,
    val isRecommendedKeep: Boolean,
    val recommendationReason: String,
)

data class SimilarMediaGroup(
    val groupId: String,
    val mediaType: MediaType,
    val averageDistance: Double,
    val candidates: List<SimilarMediaCandidate>,
) {
    val reclaimableBytes: Long
        get() = candidates.filter { !it.isRecommendedKeep }.sumOf { it.item.sizeBytes }
}

/**
 * 100% offline, zero-plaintext Perceptual Hash (64-bit dHash) deduplication engine.
 * Samples 5 center-cropped frames per video (15%, 35%, 55%, 75%, 88%) directly in RAM
 * to detect different resolutions, bitrates, re-encodes, and letterboxed copies of the same media.
 */
object PerceptualHashEngine {

    private val VIDEO_SAMPLE_FRACTIONS = doubleArrayOf(0.15, 0.35, 0.55, 0.75, 0.88)

    /**
     * Computes a 64-bit Difference Hash (dHash) over an 80% center crop to resist
     * black letterbox/pillarbox bars and corner watermarks.
     */
    fun computeDHash64(bitmap: Bitmap): Long {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 2 || h <= 2) return 0L

        // 80% center crop
        val cropX = (w * 0.10f).toInt().coerceAtLeast(0)
        val cropY = (h * 0.10f).toInt().coerceAtLeast(0)
        val cropW = (w * 0.80f).toInt().coerceAtLeast(9)
        val cropH = (h * 0.80f).toInt().coerceAtLeast(8)

        val gridW = 9
        val gridH = 8
        val gray = IntArray(gridW * gridH)

        for (gy in 0 until gridH) {
            val py = (cropY + (gy + 0.5f) * cropH / gridH).toInt().coerceIn(0, h - 1)
            for (gx in 0 until gridW) {
                val px = (cropX + (gx + 0.5f) * cropW / gridW).toInt().coerceIn(0, w - 1)
                val pixel = bitmap.getPixel(px, py)
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                gray[gy * gridW + gx] = (r * 299 + g * 587 + b * 114) / 1000
            }
        }

        var hash = 0L
        var bit = 0
        for (gy in 0 until gridH) {
            val rowOffset = gy * gridW
            for (gx in 0 until 8) {
                if (gray[rowOffset + gx] > gray[rowOffset + gx + 1]) {
                    hash = hash or (1L shl bit)
                }
                bit++
            }
        }
        return hash
    }

    /**
     * Pure JVM-testable helper: computes 64-bit dHash directly from a 9x8 luminance matrix.
     */
    fun computeDHash64FromGray9x8(gray9x8: IntArray): Long {
        require(gray9x8.size == 72) { "Expected 9x8 = 72 luminance values" }
        var hash = 0L
        var bit = 0
        for (gy in 0 until 8) {
            val rowOffset = gy * 9
            for (gx in 0 until 8) {
                if (gray9x8[rowOffset + gx] > gray9x8[rowOffset + gx + 1]) {
                    hash = hash or (1L shl bit)
                }
                bit++
            }
        }
        return hash
    }

    fun hammingDistance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    fun serializeHashes(hashes: LongArray): ByteArray {
        val buf = ByteBuffer.allocate(hashes.size * 8)
        hashes.forEach { buf.putLong(it) }
        return buf.array()
    }

    fun deserializeHashes(blob: ByteArray): LongArray {
        val count = blob.size / 8
        if (count <= 0) return LongArray(0)
        val buf = ByteBuffer.wrap(blob)
        return LongArray(count) { buf.long }
    }

    /**
     * Compares two multi-frame video fingerprints and returns average Hamming distance
     * across matched frames, or Double.MAX_VALUE if durations are incompatible.
     */
    fun compareVideoFingerprints(
        hashesA: LongArray,
        durationMsA: Long,
        hashesB: LongArray,
        durationMsB: Long,
    ): Double {
        if (hashesA.isEmpty() || hashesB.isEmpty()) return Double.MAX_VALUE
        if (durationMsA > 0L && durationMsB > 0L) {
            val maxDur = maxOf(durationMsA, durationMsB)
            val diff = abs(durationMsA - durationMsB)
            if (diff > 8_000L && diff.toDouble() / maxDur.toDouble() > 0.14) {
                return Double.MAX_VALUE
            }
        }
        val n = minOf(hashesA.size, hashesB.size)
        var total = 0
        for (i in 0 until n) {
            // Allow +/- 1 frame shift to tolerate minor intro/outro trims
            var best = hammingDistance(hashesA[i], hashesB[i])
            if (i > 0) best = minOf(best, hammingDistance(hashesA[i], hashesB[i - 1]))
            if (i + 1 < hashesB.size) best = minOf(best, hammingDistance(hashesA[i], hashesB[i + 1]))
            total += best
        }
        return total.toDouble() / n.toDouble()
    }

    /**
     * Computes or loads cached visual fingerprints for all local items, then clusters similar media.
     */
    suspend fun scanAndClusterDuplicates(
        items: List<UnifiedLibraryItem>,
        dao: MediaVisualFingerprintDao,
        session: VaultSession,
        encryptedFileFor: (String) -> File,
        sensitivity: DedupSensitivity = DedupSensitivity.STANDARD,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<SimilarMediaGroup> = withContext(Dispatchers.IO) {
        val existingMap = dao.getAll().associateBy { it.mediaKey }.toMutableMap()
        val activeKeys = items.map { it.key }.toSet()

        // Compute fingerprints incrementally for items missing or changed
        val total = items.size
        items.forEachIndexed { idx, item ->
            onProgress(idx + 1, total)
            val cached = existingMap[item.key]
            if (cached != null && cached.sizeBytes == item.sizeBytes && cached.hashesBlob.isNotEmpty()) {
                return@forEachIndexed
            }
            val computed = computeFingerprintForItem(item, session, encryptedFileFor)
            if (computed != null) {
                dao.upsert(computed)
                existingMap[item.key] = computed
            }
        }

        val activeFps = existingMap.filterKeys { it in activeKeys }
        clusterByFingerprints(items, activeFps, sensitivity)
    }

    fun clusterByFingerprints(
        items: List<UnifiedLibraryItem>,
        fingerprints: Map<String, MediaVisualFingerprintEntity>,
        sensitivity: DedupSensitivity,
    ): List<SimilarMediaGroup> {
        val itemByKey = items.associateBy { it.key }
        val keys = items.map { it.key }.filter { fingerprints[it]?.hashesBlob?.isNotEmpty() == true }
        val decoded = keys.associateWith { deserializeHashes(fingerprints[it]!!.hashesBlob) }
        val n = keys.size
        if (n < 2) return emptyList()

        // Disjoint Set Union for clustering
        val parent = IntArray(n) { it }
        fun find(x: Int): Int {
            var cur = x
            while (parent[cur] != cur) {
                parent[cur] = parent[parent[cur]]
                cur = parent[cur]
            }
            return cur
        }
        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        val edgeDistSum = HashMap<Int, Double>()
        val edgeCount = HashMap<Int, Int>()

        for (i in 0 until n) {
            val kA = keys[i]
            val itemA = itemByKey[kA] ?: continue
            val fpA = fingerprints[kA] ?: continue
            val hA = decoded[kA] ?: continue

            for (j in i + 1 until n) {
                val kB = keys[j]
                val itemB = itemByKey[kB] ?: continue
                if (itemA.mediaType != itemB.mediaType) continue
                val fpB = fingerprints[kB] ?: continue
                val hB = decoded[kB] ?: continue

                val dist = if (itemA.mediaType == MediaType.VIDEO) {
                    compareVideoFingerprints(hA, fpA.durationMs, hB, fpB.durationMs)
                } else {
                    hammingDistance(hA.first(), hB.first()).toDouble()
                }
                val threshold = if (itemA.mediaType == MediaType.VIDEO) {
                    sensitivity.maxAvgHamming
                } else {
                    sensitivity.maxPhotoHamming.toDouble()
                }
                if (dist <= threshold) {
                    union(i, j)
                    val root = find(i)
                    edgeDistSum[root] = (edgeDistSum[root] ?: 0.0) + dist
                    edgeCount[root] = (edgeCount[root] ?: 0) + 1
                }
            }
        }

        val groupsByRoot = HashMap<Int, MutableList<Int>>()
        for (i in 0 until n) {
            groupsByRoot.getOrPut(find(i)) { ArrayList() }.add(i)
        }

        return groupsByRoot.values
            .filter { it.size >= 2 }
            .mapNotNull { indices ->
                val groupItems = indices.mapNotNull { idx ->
                    val key = keys[idx]
                    val item = itemByKey[key] ?: return@mapNotNull null
                    val fp = fingerprints[key]
                    item to fp
                }
                if (groupItems.size < 2) return@mapNotNull null

                // Rank best copy to keep: Encrypted Vault > Higher Pixels > Larger Size > Longer Duration > Favorite
                val sorted = groupItems.sortedWith(
                    compareByDescending<Pair<UnifiedLibraryItem, MediaVisualFingerprintEntity?>> { it.first.isEncryptedVault }
                        .thenByDescending {
                            val w = it.second?.width ?: it.first.vaultEntity?.width ?: 0
                            val h = it.second?.height ?: it.first.vaultEntity?.height ?: 0
                            w.toLong() * h.toLong()
                        }
                        .thenByDescending { it.first.sizeBytes }
                        .thenByDescending { it.first.durationMs }
                        .thenByDescending { it.first.isFavorite }
                )

                val root = find(indices.first())
                val avgDist = (edgeDistSum[root] ?: 0.0) / (edgeCount[root] ?: 1).coerceAtLeast(1)

                val candidates = sorted.mapIndexed { rank, (item, fp) ->
                    val w = fp?.width?.takeIf { it > 0 } ?: item.vaultEntity?.width ?: item.sealFile?.width ?: 0
                    val h = fp?.height?.takeIf { it > 0 } ?: item.vaultEntity?.height ?: item.sealFile?.height ?: 0
                    val reason = if (rank == 0) {
                        buildList {
                            if (item.isEncryptedVault) add("已加密入库")
                            if (w > 0 && h > 0) add("${minOf(w, h)}p")
                            add("综合画质最佳")
                        }.joinToString(" · ")
                    } else {
                        "相似副本（建议移入回收站）"
                    }
                    SimilarMediaCandidate(
                        item = item,
                        width = w,
                        height = h,
                        isRecommendedKeep = rank == 0,
                        recommendationReason = reason,
                    )
                }

                SimilarMediaGroup(
                    groupId = sorted.first().first.key,
                    mediaType = sorted.first().first.mediaType,
                    averageDistance = avgDist,
                    candidates = candidates,
                )
            }
            .sortedByDescending { it.reclaimableBytes }
    }

    private fun computeFingerprintForItem(
        item: UnifiedLibraryItem,
        session: VaultSession,
        encryptedFileFor: (String) -> File,
    ): MediaVisualFingerprintEntity? {
        val vault = item.vaultEntity
        val seal = item.sealFile
        return when {
            vault != null -> {
                val encFile = encryptedFileFor(vault.id)
                if (!encFile.exists()) return null
                if (vault.mediaType == MediaType.VIDEO) {
                    val retriever = MediaMetadataRetriever()
                    val ds = VaultEncryptedMediaDataSource(encFile, session)
                    try {
                        retriever.setDataSource(ds)
                        extractVideoFingerprint(retriever, item.key, vault.durationMs, vault.width, vault.height, vault.sizeBytes)
                    } catch (_: Exception) {
                        null
                    } finally {
                        runCatching { retriever.release() }
                        runCatching { ds.close() }
                    }
                } else {
                    runCatching {
                        val plainBytes = session.withVmk { vmk ->
                            ChunkedAesGcmCrypto.decryptToBytes(encFile, vmk)
                        }
                        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                        val bmp = BitmapFactory.decodeByteArray(plainBytes, 0, plainBytes.size, opts)
                            ?: return null
                        try {
                            val h = computeDHash64(bmp)
                            MediaVisualFingerprintEntity(
                                mediaKey = item.key,
                                durationMs = 0L,
                                width = vault.width,
                                height = vault.height,
                                sizeBytes = vault.sizeBytes,
                                hashesBlob = serializeHashes(longArrayOf(h)),
                            )
                        } finally {
                            bmp.recycle()
                        }
                    }.getOrNull()
                }
            }
            seal != null && seal.file.exists() -> {
                if (seal.mediaType == MediaType.VIDEO) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(seal.file.absolutePath)
                        extractVideoFingerprint(retriever, item.key, item.durationMs, seal.width, seal.height, seal.sizeBytes)
                    } catch (_: Exception) {
                        null
                    } finally {
                        runCatching { retriever.release() }
                    }
                } else {
                    runCatching {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                        val bmp = BitmapFactory.decodeFile(seal.file.absolutePath, opts) ?: return null
                        try {
                            val h = computeDHash64(bmp)
                            MediaVisualFingerprintEntity(
                                mediaKey = item.key,
                                durationMs = 0L,
                                width = seal.width,
                                height = seal.height,
                                sizeBytes = seal.sizeBytes,
                                hashesBlob = serializeHashes(longArrayOf(h)),
                            )
                        } finally {
                            bmp.recycle()
                        }
                    }.getOrNull()
                }
            }
            else -> null
        }
    }

    private fun extractVideoFingerprint(
        retriever: MediaMetadataRetriever,
        mediaKey: String,
        fallbackDurationMs: Long,
        fallbackW: Int,
        fallbackH: Int,
        sizeBytes: Long,
    ): MediaVisualFingerprintEntity? {
        val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()
            ?.takeIf { it > 0L } ?: fallbackDurationMs
        val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull() ?: fallbackW
        val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull() ?: fallbackH

        val hashes = ArrayList<Long>(VIDEO_SAMPLE_FRACTIONS.size)
        for (fraction in VIDEO_SAMPLE_FRACTIONS) {
            val tsUs = if (dur > 0L) (dur * fraction).toLong() * 1000L else -1L
            val frame = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(tsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 160, 160)
                } else {
                    retriever.getFrameAtTime(tsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
            } catch (_: Exception) {
                null
            }
            if (frame != null) {
                try {
                    hashes.add(computeDHash64(frame))
                } finally {
                    frame.recycle()
                }
            }
            if (dur <= 0L) break
        }
        if (hashes.isEmpty()) return null
        return MediaVisualFingerprintEntity(
            mediaKey = mediaKey,
            durationMs = dur,
            width = w,
            height = h,
            sizeBytes = sizeBytes,
            hashesBlob = serializeHashes(hashes.toLongArray()),
        )
    }
}
