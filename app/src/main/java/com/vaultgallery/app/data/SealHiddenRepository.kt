package com.vaultgallery.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SealMediaFile(
    val path: String,
    val name: String,
    val mediaType: MediaType,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val lastModified: Long,
    val alreadyInVault: Boolean,
    val sourceBucket: String = ".Seal",
    val isFavorite: Boolean = false,
) {
    val file: File get() = File(path)
}

data class SealScanResult(
    val directoryPath: String,
    val directoryExists: Boolean,
    val hasPermission: Boolean,
    val items: List<SealMediaFile>,
    val detectedAlternatePaths: List<String> = emptyList(),
    val scannedDirectories: List<String> = emptyList(),
)

data class SealTmpJunkSummary(
    val fileCount: Int = 0,
    val totalBytes: Long = 0L,
)

/**
 * Discovers and reads media saved by Seal (including Seal-Douyin) across its private hidden
 * directory (`Download/.Seal`), standard download directory (`Download/Seal`), and completed
 * videos inside `Download/Seal/tmp`.
 */
class SealHiddenRepository(private val context: Context) {

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    suspend fun scanDirectory(
        directoryPath: String,
        existingVaultItems: List<VaultMediaEntity>,
        includeSealTmp: Boolean = true,
        favoriteSealPaths: Set<String> = emptySet(),
    ): SealScanResult = withContext(Dispatchers.IO) {
        val hasPerm = hasAllFilesAccess()
        val internalDownloadsDir = getInternalPrivateDownloadDir()
        val externalRoots = buildScanRoots(directoryPath)
        val existingExternalRoots = if (hasPerm) externalRoots.filter { it.exists() && it.isDirectory } else emptyList()
        val existingRoots = buildList {
            if (internalDownloadsDir.exists() && internalDownloadsDir.isDirectory) add(internalDownloadsDir)
            addAll(existingExternalRoots)
        }
        val alternates = detectExistingCandidateDirectories(
            excludePaths = existingExternalRoots.map { it.absolutePath }.toSet() + directoryPath,
        )

        if (existingRoots.isEmpty()) {
            return@withContext SealScanResult(
                directoryPath = directoryPath,
                directoryExists = false,
                hasPermission = hasPerm,
                items = emptyList(),
                detectedAlternatePaths = alternates,
                scannedDirectories = emptyList(),
            )
        }

        val vaultSignatureSet = existingVaultItems.map { it.originalName to it.sizeBytes }.toSet()
        val seenCanonicalPaths = HashSet<String>()
        val discovered = ArrayList<Pair<File, String>>()

        for (rootDir in existingRoots) {
            rootDir.walkTopDown()
                .onEnter { dir ->
                    if (dir == rootDir) true
                    else if (dir.name.equals("tmp", ignoreCase = true)) includeSealTmp
                    else true
                }
                .forEach { file ->
                    if (!file.isFile) return@forEach
                    val inTmpDir = isInsideTmpDirectory(file, rootDir)
                    val size = file.length()
                    if (!isValidSealMediaFile(file.name, size, inTmpDir)) return@forEach

                    val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                    if (!seenCanonicalPaths.add(canonical)) return@forEach

                    val bucket = resolveBucketLabel(file, rootDir, inTmpDir)
                    discovered.add(file to bucket)
                }
        }

        discovered.sortByDescending { (file, _) -> file.lastModified() }

        // Fast non-blocking scan: skip MediaMetadataRetriever loop so 70+ large videos load in <50ms.
        // Thumbnails are decoded lazily by Coil (LocalVideoThumbnail) and duration is read on playback.
        val items = discovered.map { (file, bucket) ->
            val ext = file.extension.lowercase()
            val isVideo = ext in VIDEO_EXTENSIONS
            val mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO
            val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: if (isVideo) "video/mp4" else "image/jpeg"
            val size = file.length()

            SealMediaFile(
                path = file.absolutePath,
                name = file.name,
                mediaType = mediaType,
                mimeType = mimeType,
                sizeBytes = size,
                durationMs = 0L,
                width = 0,
                height = 0,
                lastModified = file.lastModified(),
                alreadyInVault = (file.name to size) in vaultSignatureSet,
                sourceBucket = bucket,
                isFavorite = file.absolutePath in favoriteSealPaths,
            )
        }

        SealScanResult(
            directoryPath = directoryPath,
            directoryExists = true,
            hasPermission = hasPerm,
            items = items,
            detectedAlternatePaths = alternates,
            scannedDirectories = existingRoots.map { it.absolutePath },
        )
    }

    fun getInternalPrivateDownloadDir(): File {
        val dir = File(context.filesDir, "private_downloads")
        if (!dir.exists()) dir.mkdirs()
        val nomedia = File(dir, ".nomedia")
        if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        return dir
    }

    fun resolvePreferredDownloadDir(configuredSealPath: String): File {
        if (hasAllFilesAccess()) {
            val target = File(configuredSealPath.trim().ifBlank { VaultSettingsState.defaultSealHiddenPath() })
            if (target.exists() || target.mkdirs()) {
                val nomedia = File(target, ".nomedia")
                if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
                return target
            }
        }
        return getInternalPrivateDownloadDir()
    }

    suspend fun deleteFile(file: File): Boolean = withContext(Dispatchers.IO) {
        runCatching { file.delete() }.getOrDefault(false)
    }

    suspend fun renameFile(file: File, newName: String): File? = withContext(Dispatchers.IO) {
        val parent = file.parentFile ?: return@withContext null
        val sanitized = newName.trim().replace('/', '_').replace('\\', '_')
        if (sanitized.isEmpty()) return@withContext null
        val ext = file.extension
        val finalName = if (ext.isNotEmpty() && !sanitized.endsWith(".$ext", ignoreCase = true)) {
            "$sanitized.$ext"
        } else {
            sanitized
        }
        val target = File(parent, finalName)
        if (target.exists()) return@withContext null
        if (runCatching { file.renameTo(target) }.getOrDefault(false)) target else null
    }

    suspend fun probeVideoMetadata(file: File): Triple<Long, Int, Int> = withContext(Dispatchers.IO) {
        if (!file.isFile) return@withContext Triple(0L, 0, 0)
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            Triple(dur, w, h)
        } catch (_: Throwable) {
            Triple(0L, 0, 0)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Scans `Seal/tmp` and `.Seal/tmp` strictly for incomplete/junk yt-dlp fragments
     * (`.part`, `.ytdl`, `.tmp`, `.part-Frag*`, `-audio-` split tracks, `< 100 KB` stubs).
     * Never touches valid completed videos.
     */
    suspend fun scanTmpJunk(directoryPath: String): SealTmpJunkSummary = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess()) return@withContext SealTmpJunkSummary()
        val junkFiles = collectTmpJunkFiles(directoryPath)
        SealTmpJunkSummary(
            fileCount = junkFiles.size,
            totalBytes = junkFiles.sumOf { it.length() },
        )
    }

    suspend fun cleanTmpJunk(directoryPath: String): SealTmpJunkSummary = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess()) return@withContext SealTmpJunkSummary()
        val junkFiles = collectTmpJunkFiles(directoryPath)
        var deletedCount = 0
        var freedBytes = 0L
        junkFiles.forEach { file ->
            val len = file.length()
            if (runCatching { file.delete() }.getOrDefault(false)) {
                deletedCount++
                freedBytes += len
            }
        }
        SealTmpJunkSummary(fileCount = deletedCount, totalBytes = freedBytes)
    }

    private fun collectTmpJunkFiles(directoryPath: String): List<File> {
        val roots = buildScanRoots(directoryPath)
        val seen = HashSet<String>()
        val result = ArrayList<File>()
        for (root in roots) {
            val tmpDir = File(root, "tmp")
            if (!tmpDir.exists() || !tmpDir.isDirectory) continue
            tmpDir.walkTopDown().forEach { file ->
                if (!file.isFile) return@forEach
                val lower = file.name.lowercase()
                if (lower == ".nomedia") return@forEach
                val isJunk = isJunkTmpFragment(file.name, file.length())
                if (!isJunk) return@forEach
                val key = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                if (seen.add(key)) result.add(file)
            }
        }
        return result
    }

    private fun buildScanRoots(directoryPath: String): List<File> {
        val primary = File(directoryPath.trim())
        val normalized = primary.absolutePath.trimEnd('/')
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val hiddenSeal = File(downloads, ".Seal")
        val regularSeal = File(downloads, "Seal")

        val isDefaultSealSelection = normalized.equals(hiddenSeal.absolutePath, ignoreCase = true) ||
            normalized.equals(regularSeal.absolutePath, ignoreCase = true) ||
            normalized.endsWith("/Download/.Seal", ignoreCase = true) ||
            normalized.endsWith("/Download/Seal", ignoreCase = true)

        val candidates = if (isDefaultSealSelection) {
            listOf(primary, hiddenSeal, regularSeal)
        } else {
            listOf(primary)
        }

        val unique = LinkedHashMap<String, File>()
        for (dir in candidates) {
            val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            unique.putIfAbsent(key, dir)
        }
        return unique.values.toList()
    }

    private fun isInsideTmpDirectory(file: File, rootDir: File): Boolean {
        var cur = file.parentFile
        while (cur != null && cur != rootDir) {
            if (cur.name.equals("tmp", ignoreCase = true)) return true
            cur = cur.parentFile
        }
        return rootDir.name.equals("tmp", ignoreCase = true)
    }

    private fun resolveBucketLabel(file: File, rootDir: File, inTmpDir: Boolean): String {
        if (rootDir.name == "private_downloads") return "内置下载"
        val rootName = rootDir.name.ifBlank { "Seal" }
        return if (inTmpDir && !rootName.equals("tmp", ignoreCase = true)) {
            "$rootName/tmp"
        } else {
            rootName
        }
    }

    private fun detectExistingCandidateDirectories(excludePaths: Set<String>): List<String> {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val candidates = listOf(
            File(downloads, ".Seal"),
            File(downloads, "Seal"),
            File(Environment.getExternalStorageDirectory(), "Movies/.Seal"),
            File(Environment.getExternalStorageDirectory(), "Movies/Seal"),
        )
        return candidates
            .map { it.absolutePath }
            .filter { it !in excludePaths && File(it).isDirectory }
    }

    companion object {
        const val MIN_TMP_VALID_FILE_BYTES: Long = 100L * 1024L

        val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "webm", "mov", "avi", "flv", "m4v", "3gp", "ts", "mts", "wmv",
        )
        val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif",
        )

        fun isJunkTmpFragment(name: String, sizeBytes: Long): Boolean {
            val lower = name.lowercase()
            if (lower == ".nomedia") return false
            if (lower.endsWith(".part") ||
                lower.endsWith(".ytdl") ||
                lower.endsWith(".tmp") ||
                lower.contains(".part-frag") ||
                lower.contains("-audio-")
            ) {
                return true
            }
            return sizeBytes < MIN_TMP_VALID_FILE_BYTES
        }

        /**
         * Pure file filter helper (unit-testable): accepts complete video/image media files and
         * excludes `.nomedia`, yt-dlp fragments (`.part`, `.ytdl`, `.part-Frag*`), split audio-only
         * tracks (`-audio-`), and tiny temp stubs (< 100 KB inside `tmp/`).
         */
        fun isValidSealMediaFile(name: String, sizeBytes: Long, inTmpDir: Boolean): Boolean {
            if (sizeBytes <= 0L) return false
            if (name.isBlank()) return false
            val lower = name.lowercase()
            if (lower == ".nomedia" ||
                lower.startsWith("._") ||
                lower.endsWith(".part") ||
                lower.endsWith(".ytdl") ||
                lower.endsWith(".tmp") ||
                lower.contains(".part-frag") ||
                lower.contains("-audio-")
            ) {
                return false
            }
            val dotIdx = lower.lastIndexOf('.')
            if (dotIdx <= 0 || dotIdx == lower.lastIndex) return false
            val ext = lower.substring(dotIdx + 1)
            if (ext !in VIDEO_EXTENSIONS && ext !in IMAGE_EXTENSIONS) return false
            if (inTmpDir && sizeBytes < MIN_TMP_VALID_FILE_BYTES) return false
            return true
        }
    }
}
