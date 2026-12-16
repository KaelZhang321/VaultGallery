package com.vaultgallery.app.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultKeyManager
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.media.VaultEncryptedMediaDataSource
import com.vaultgallery.app.media.VideoFrameCapturer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.UUID

data class ImportSummary(
    val importedCount: Int,
    val duplicateCount: Int,
    val failedCount: Int,
    val importedSourceUris: List<Uri> = emptyList(),
    val deletedOriginalFilesCount: Int = 0,
    val importedMediaIds: List<String> = emptyList(),
)

data class FreeSpaceSummary(
    val freedCount: Int,
    val freedBytes: Long,
)

@OptIn(ExperimentalCoroutinesApi::class)
class VaultMediaRepository(
    private val context: Context,
    private val realDb: VaultDatabase,
    private val decoyDbProvider: () -> VaultDatabase,
    private val keyManager: VaultKeyManager,
) {
    private val decoyDb: VaultDatabase
        get() = decoyDbProvider()

    private val dao: VaultMediaDao
        get() = if (keyManager.session.isDecoyMode) decoyDb.vaultMediaDao() else realDb.vaultMediaDao()

    private val folderDao: VaultFolderDao
        get() = if (keyManager.session.isDecoyMode) decoyDb.vaultFolderDao() else realDb.vaultFolderDao()

    private val bookmarkDao: MediaBookmarkDao
        get() = if (keyManager.session.isDecoyMode) decoyDb.mediaBookmarkDao() else realDb.mediaBookmarkDao()

    fun observeActiveMedia(): Flow<List<VaultMediaEntity>> =
        keyManager.session.vaultMode.flatMapLatest { mode ->
            when (mode) {
                VaultMode.REAL -> realDb.vaultMediaDao().observeActiveMedia()
                VaultMode.DECOY -> decoyDb.vaultMediaDao().observeActiveMedia()
                VaultMode.LOCKED -> flowOf(emptyList())
            }
        }

    fun observeTrashedMedia(): Flow<List<VaultMediaEntity>> =
        keyManager.session.vaultMode.flatMapLatest { mode ->
            when (mode) {
                VaultMode.REAL -> realDb.vaultMediaDao().observeTrashedMedia()
                VaultMode.DECOY -> decoyDb.vaultMediaDao().observeTrashedMedia()
                VaultMode.LOCKED -> flowOf(emptyList())
            }
        }

    fun observeBookmarks(mediaId: String): Flow<List<MediaBookmarkEntity>> =
        keyManager.session.vaultMode.flatMapLatest { mode ->
            when (mode) {
                VaultMode.REAL -> realDb.mediaBookmarkDao().observeByMediaId(mediaId)
                VaultMode.DECOY -> decoyDb.mediaBookmarkDao().observeByMediaId(mediaId)
                VaultMode.LOCKED -> flowOf(emptyList())
            }
        }

    fun observeAllBookmarks(): Flow<List<MediaBookmarkEntity>> =
        keyManager.session.vaultMode.flatMapLatest { mode ->
            when (mode) {
                VaultMode.REAL -> realDb.mediaBookmarkDao().observeAll()
                VaultMode.DECOY -> decoyDb.mediaBookmarkDao().observeAll()
                VaultMode.LOCKED -> flowOf(emptyList())
            }
        }

    suspend fun addBookmark(mediaId: String, positionMs: Long, label: String): MediaBookmarkEntity =
        withContext(Dispatchers.IO) {
            val bm = MediaBookmarkEntity(
                id = UUID.randomUUID().toString(),
                mediaId = mediaId,
                positionMs = positionMs.coerceAtLeast(0L),
                label = label.trim(),
                createdAt = System.currentTimeMillis(),
            )
            bookmarkDao.upsert(bm)
            bm
        }

    suspend fun deleteBookmark(id: String) = withContext(Dispatchers.IO) {
        bookmarkDao.deleteById(id)
    }

    suspend fun searchBookmarks(query: String): List<MediaBookmarkEntity> = withContext(Dispatchers.IO) {
        if (query.isBlank()) emptyList() else bookmarkDao.searchByLabel(query.trim())
    }

    fun observeFolders(): Flow<List<VaultFolderEntity>> =
        keyManager.session.vaultMode.flatMapLatest { mode ->
            when (mode) {
                VaultMode.REAL -> realDb.vaultFolderDao().observeFolders()
                VaultMode.DECOY -> decoyDb.vaultFolderDao().observeFolders()
                VaultMode.LOCKED -> flowOf(emptyList())
            }
        }

    fun observeById(id: String): Flow<VaultMediaEntity?> =
        keyManager.session.vaultMode.flatMapLatest { mode ->
            when (mode) {
                VaultMode.REAL -> realDb.vaultMediaDao().observeById(id)
                VaultMode.DECOY -> decoyDb.vaultMediaDao().observeById(id)
                VaultMode.LOCKED -> flowOf(null)
            }
        }

    suspend fun getById(id: String): VaultMediaEntity? = dao.getById(id)

    suspend fun getAllActiveForLan(): List<VaultMediaEntity> = withContext(Dispatchers.IO) {
        if (keyManager.session.isDecoyMode) emptyList() else realDb.vaultMediaDao().getAllActive()
    }

    fun getEncryptedMediaFile(id: String): File = File(keyManager.getMediaDir(), "$id.vlt")

    fun getEncryptedThumbFile(id: String): File = File(keyManager.getThumbsDir(), "$id.thm")

    fun getEncryptedSpriteFile(id: String): File = File(keyManager.getSpritesDir(), "$id.spr")

    fun getEncryptedSubtitleFile(id: String): File = File(keyManager.getSpritesDir(), "$id.sub")

    suspend fun saveEncryptedSubtitle(id: String, plainSubtitleFile: File): Boolean = withContext(Dispatchers.IO) {
        if (!plainSubtitleFile.isFile || plainSubtitleFile.length() == 0L) return@withContext false
        runCatching {
            val subBytes = plainSubtitleFile.readBytes()
            val outFile = getEncryptedSubtitleFile(id)
            keyManager.session.withVmk { vmk ->
                ChunkedAesGcmCrypto.encryptBytes(subBytes, outFile, vmk)
            }
            subBytes.fill(0)
            true
        }.getOrDefault(false)
    }

    suspend fun loadDecryptedSubtitleBytes(id: String): ByteArray? = withContext(Dispatchers.IO) {
        val file = getEncryptedSubtitleFile(id)
        if (!file.isFile) return@withContext null
        runCatching {
            keyManager.session.withVmk { vmk ->
                ChunkedAesGcmCrypto.decryptToBytes(file, vmk)
            }
        }.getOrNull()
    }

    suspend fun clearDecoyDatabase() = withContext(Dispatchers.IO) {
        decoyDb.clearAllTables()
    }

    suspend fun createFolder(name: String): VaultFolderEntity = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "文件夹名称不能为空" }
        val folder = VaultFolderEntity(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            createdAt = System.currentTimeMillis(),
        )
        folderDao.upsert(folder)
        folder
    }

    suspend fun deleteFolder(folderId: String) = withContext(Dispatchers.IO) {
        dao.clearFolderFromMedia(folderId)
        folderDao.deleteById(folderId)
    }

    suspend fun setFavorite(ids: List<String>, favorite: Boolean) = withContext(Dispatchers.IO) {
        ids.forEach { dao.updateFavorite(it, favorite) }
    }

    suspend fun moveToFolder(ids: List<String>, folderId: String?) = withContext(Dispatchers.IO) {
        ids.forEach { dao.updateFolder(it, folderId) }
    }

    suspend fun updateTags(id: String, tags: String) = withContext(Dispatchers.IO) {
        dao.updateTags(id, tags.trim())
    }

    suspend fun renameItem(id: String, newName: String) = withContext(Dispatchers.IO) {
        val cleaned = newName.trim().replace('/', '_').replace('\\', '_')
        if (cleaned.isNotEmpty()) {
            dao.updateOriginalName(id, cleaned)
        }
    }

    suspend fun savePlaybackPosition(id: String, positionMs: Long, durationMs: Long) =
        withContext(Dispatchers.IO) {
            val normalized = if (durationMs > 0L && (durationMs - positionMs) < 3_000L) {
                0L
            } else {
                positionMs.coerceAtLeast(0L)
            }
            dao.updateLastPosition(id, normalized, System.currentTimeMillis())
        }

    suspend fun importUris(
        uris: List<Uri>,
        targetFolderId: String? = null,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> },
    ): ImportSummary = withContext(Dispatchers.IO) {
        var imported = 0
        var duplicates = 0
        var failed = 0
        val importedSourceUris = mutableListOf<Uri>()

        uris.forEachIndexed { index, uri ->
            onProgress(index + 1, uris.size)
            runCatching {
                val result = importSingleUri(uri, targetFolderId)
                if (result == SingleImportResult.IMPORTED) {
                    imported++
                    importedSourceUris.add(uri)
                } else {
                    duplicates++
                }
            }.onFailure {
                failed++
            }
        }

        ImportSummary(
            importedCount = imported,
            duplicateCount = duplicates,
            failedCount = failed,
            importedSourceUris = importedSourceUris,
        )
    }

    /**
     * Imports local filesystem files directly (e.g. from Seal's hidden `/Download/.Seal` directory)
     * using streaming AES-256-GCM encryption with SHA-256 deduplication.
     */
    suspend fun importLocalFiles(
        files: List<File>,
        deleteOriginals: Boolean = false,
        targetFolderId: String? = null,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> },
    ): ImportSummary = withContext(Dispatchers.IO) {
        var imported = 0
        var duplicates = 0
        var failed = 0
        var deletedOriginals = 0
        val importedIds = ArrayList<String>()

        files.forEachIndexed { index, file ->
            onProgress(index + 1, files.size)
            runCatching {
                val (result, mediaId) = importSingleLocalFile(file, targetFolderId)
                importedIds.add(mediaId)
                if (result == SingleImportResult.IMPORTED) {
                    imported++
                    if (deleteOriginals && file.delete()) {
                        deletedOriginals++
                    }
                } else {
                    duplicates++
                    if (deleteOriginals && file.delete()) {
                        deletedOriginals++
                    }
                }
            }.onFailure {
                failed++
            }
        }

        ImportSummary(
            importedCount = imported,
            duplicateCount = duplicates,
            failedCount = failed,
            deletedOriginalFilesCount = deletedOriginals,
            importedMediaIds = importedIds,
        )
    }

    /**
     * Saves an in-memory captured video frame directly as an encrypted vault photo
     * without writing any plaintext image to external storage.
     */
    suspend fun saveEncryptedFrameCapture(
        bitmap: Bitmap,
        sourceName: String,
        folderId: String? = null,
    ): VaultMediaEntity = withContext(Dispatchers.IO) {
        val fullJpeg = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            out.toByteArray()
        }
        val thumbJpeg = compressThumbnail(bitmap)
        val id = UUID.randomUUID().toString()
        val destMedia = getEncryptedMediaFile(id)
        val destThumb = getEncryptedThumbFile(id)

        val encResult = keyManager.session.withVmk { vmk ->
            val res = ChunkedAesGcmCrypto.encryptBytes(fullJpeg, destMedia, vmk)
            ChunkedAesGcmCrypto.encryptBytes(thumbJpeg, destThumb, vmk)
            res
        }

        val now = System.currentTimeMillis()
        val baseName = sourceName.substringBeforeLast('.').take(40)
        val entity = VaultMediaEntity(
            id = id,
            originalName = "${baseName}_frame_$now.jpg",
            mimeType = "image/jpeg",
            mediaType = MediaType.PHOTO,
            sizeBytes = encResult.plaintextLength,
            width = bitmap.width,
            height = bitmap.height,
            createdAt = now,
            importedAt = now,
            sha256 = encResult.sha256Hex,
            syncStatus = SyncStatus.LOCAL_ONLY,
            folderId = folderId,
        )
        dao.upsert(entity)
        entity
    }

    private enum class SingleImportResult { IMPORTED, DUPLICATE }

    private suspend fun importSingleUri(uri: Uri, targetFolderId: String?): SingleImportResult {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        val mediaType = if (mimeType.startsWith("video/")) MediaType.VIDEO else MediaType.PHOTO
        val displayName = queryDisplayName(uri) ?: generateFallbackName(mediaType)
        val id = UUID.randomUUID().toString()
        val destMediaFile = getEncryptedMediaFile(id)
        val destThumbFile = getEncryptedThumbFile(id)

        val encryptResult = keyManager.session.withVmk { vmk ->
            resolver.openInputStream(uri)?.use { input ->
                ChunkedAesGcmCrypto.encryptStream(input, destMediaFile, vmk)
            } ?: throw IOException("Unable to open input URI: $uri")
        }

        val existing = dao.getBySha256(encryptResult.sha256Hex)
        if (existing != null) {
            destMediaFile.delete()
            return SingleImportResult.DUPLICATE
        }

        val meta = extractMetaAndThumbnail(uri, mediaType)
        if (meta.thumbnailJpeg != null) {
            keyManager.session.withVmk { vmk ->
                ChunkedAesGcmCrypto.encryptBytes(meta.thumbnailJpeg, destThumbFile, vmk)
            }
        }

        val now = System.currentTimeMillis()
        val entity = VaultMediaEntity(
            id = id,
            originalName = displayName,
            mimeType = mimeType,
            mediaType = mediaType,
            sizeBytes = encryptResult.plaintextLength,
            durationMs = meta.durationMs,
            width = meta.width,
            height = meta.height,
            createdAt = now,
            importedAt = now,
            sha256 = encryptResult.sha256Hex,
            syncStatus = SyncStatus.LOCAL_ONLY,
            folderId = targetFolderId,
        )
        dao.upsert(entity)
        return SingleImportResult.IMPORTED
    }

    private suspend fun importSingleLocalFile(file: File, targetFolderId: String?): Pair<SingleImportResult, String> {
        if (!file.exists() || !file.isFile) throw IOException("File not found: ${file.absolutePath}")
        val ext = file.extension.lowercase()
        val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: if (ext in SealHiddenRepository.VIDEO_EXTENSIONS) "video/mp4" else "image/jpeg"
        val mediaType = if (mimeType.startsWith("video/") || ext in SealHiddenRepository.VIDEO_EXTENSIONS) {
            MediaType.VIDEO
        } else {
            MediaType.PHOTO
        }

        val id = UUID.randomUUID().toString()
        val destMediaFile = getEncryptedMediaFile(id)
        val destThumbFile = getEncryptedThumbFile(id)

        val encryptResult = keyManager.session.withVmk { vmk ->
            BufferedInputStream(FileInputStream(file), 256 * 1024).use { input ->
                ChunkedAesGcmCrypto.encryptStream(input, destMediaFile, vmk, knownPlaintextLength = file.length())
            }
        }

        val existing = dao.getBySha256(encryptResult.sha256Hex)
        if (existing != null) {
            destMediaFile.delete()
            return SingleImportResult.DUPLICATE to existing.id
        }

        val meta = extractLocalFileMetaAndThumbnail(file, mediaType)
        if (meta.thumbnailJpeg != null) {
            keyManager.session.withVmk { vmk ->
                ChunkedAesGcmCrypto.encryptBytes(meta.thumbnailJpeg, destThumbFile, vmk)
            }
        }

        val now = System.currentTimeMillis()
        val entity = VaultMediaEntity(
            id = id,
            originalName = file.name,
            mimeType = mimeType,
            mediaType = mediaType,
            sizeBytes = encryptResult.plaintextLength,
            durationMs = meta.durationMs,
            width = meta.width,
            height = meta.height,
            createdAt = file.lastModified().takeIf { it > 0L } ?: now,
            importedAt = now,
            sha256 = encryptResult.sha256Hex,
            syncStatus = SyncStatus.LOCAL_ONLY,
            folderId = targetFolderId,
        )
        dao.upsert(entity)
        return SingleImportResult.IMPORTED to id
    }

    suspend fun exportToSystemGallery(item: VaultMediaEntity): Boolean = withContext(Dispatchers.IO) {
        val encryptedFile = getEncryptedMediaFile(item.id)
        if (!encryptedFile.exists()) return@withContext false

        val resolver = context.contentResolver
        val collection = if (item.mediaType == MediaType.VIDEO) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, item.originalName)
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val relDir = if (item.mediaType == MediaType.VIDEO) {
                    "${Environment.DIRECTORY_MOVIES}/VaultGallery"
                } else {
                    "${Environment.DIRECTORY_PICTURES}/VaultGallery"
                }
                put(MediaStore.MediaColumns.RELATIVE_PATH, relDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val targetUri = resolver.insert(collection, values) ?: return@withContext false
        return@withContext try {
            keyManager.session.withVmk { vmk ->
                resolver.openOutputStream(targetUri)?.use { out ->
                    ChunkedAesGcmCrypto.decryptToStream(encryptedFile, out, vmk)
                } ?: throw IOException("Failed to open MediaStore output stream")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(targetUri, doneValues, null, null)
            }
            true
        } catch (_: Exception) {
            resolver.delete(targetUri, null, null)
            false
        }
    }

    suspend fun deleteLocalCopyOnly(item: VaultMediaEntity): Boolean = withContext(Dispatchers.IO) {
        if (item.driveMediaFileId == null) return@withContext false
        getEncryptedMediaFile(item.id).delete()
        dao.updateSyncState(
            id = item.id,
            status = SyncStatus.CLOUD_ONLY,
            error = null,
        )
        true
    }

    suspend fun freeAllSyncedLocalCopies(): FreeSpaceSummary = withContext(Dispatchers.IO) {
        val synced = dao.getSyncedLocalItems()
        var freedCount = 0
        var freedBytes = 0L
        for (item in synced) {
            val file = getEncryptedMediaFile(item.id)
            if (file.exists()) {
                val len = file.length()
                if (file.delete()) {
                    dao.updateSyncState(item.id, SyncStatus.CLOUD_ONLY, error = null)
                    freedCount++
                    freedBytes += len
                }
            }
        }
        FreeSpaceSummary(freedCount = freedCount, freedBytes = freedBytes)
    }

    /**
     * Only frees local encrypted copies whose Drive file ID has been explicitly verified
     * during the latest cloud integrity check. Unverified files are untouched.
     */
    suspend fun freeVerifiedSyncedLocalCopies(verifiedDriveFileIds: Set<String>): FreeSpaceSummary =
        withContext(Dispatchers.IO) {
            if (verifiedDriveFileIds.isEmpty()) return@withContext FreeSpaceSummary(0, 0L)
            val synced = dao.getSyncedLocalItems()
            var freedCount = 0
            var freedBytes = 0L
            for (item in synced) {
                val fid = item.driveMediaFileId ?: continue
                if (fid !in verifiedDriveFileIds) continue
                val file = getEncryptedMediaFile(item.id)
                if (file.exists()) {
                    val len = file.length()
                    if (file.delete()) {
                        dao.updateSyncState(item.id, SyncStatus.CLOUD_ONLY, error = null)
                        freedCount++
                        freedBytes += len
                    }
                }
            }
            FreeSpaceSummary(freedCount = freedCount, freedBytes = freedBytes)
        }

    suspend fun estimateVerifiedReclaimableLocalStats(verifiedDriveFileIds: Set<String>): Pair<Int, Long> =
        withContext(Dispatchers.IO) {
            if (verifiedDriveFileIds.isEmpty()) return@withContext 0 to 0L
            var count = 0
            var bytes = 0L
            for (item in dao.getSyncedLocalItems()) {
                val fid = item.driveMediaFileId ?: continue
                if (fid !in verifiedDriveFileIds) continue
                val file = getEncryptedMediaFile(item.id)
                if (file.exists()) {
                    count++
                    bytes += file.length()
                }
            }
            count to bytes
        }

    suspend fun computeLocalEncryptedMediaBytes(): Long = withContext(Dispatchers.IO) {
        keyManager.getMediaDir().listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
    }

    suspend fun estimateReclaimableLocalBytes(): Long = withContext(Dispatchers.IO) {
        dao.getSyncedLocalItems().sumOf { item ->
            val file = getEncryptedMediaFile(item.id)
            if (file.exists()) file.length() else 0L
        }
    }

    suspend fun moveToTrash(items: List<VaultMediaEntity>): Int = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        items.forEach { item ->
            dao.updateTrashedAt(item.id, now)
        }
        items.size
    }

    suspend fun restoreFromTrash(items: List<VaultMediaEntity>): Int = withContext(Dispatchers.IO) {
        items.forEach { item ->
            dao.updateTrashedAt(item.id, 0L)
        }
        items.size
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val trashed = dao.getTrashedMedia()
        trashed.forEach { deleteCompletely(it) }
        trashed.size
    }

    suspend fun purgeExpiredTrash(retentionDays: Int = 30): Int = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - retentionDays.toLong() * 24L * 3600L * 1000L
        val expired = dao.getExpiredTrashed(cutoff)
        expired.forEach { deleteCompletely(it) }
        expired.size
    }

    suspend fun computeTrashedLocalBytes(): Long = withContext(Dispatchers.IO) {
        dao.getTrashedMedia().sumOf { item ->
            val f = getEncryptedMediaFile(item.id)
            if (f.exists()) f.length() else 0L
        }
    }

    suspend fun setCustomCoverFromBitmap(mediaId: String, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val thumbBytes = compressThumbnail(bitmap)
            val destThumb = getEncryptedThumbFile(mediaId)
            keyManager.session.withVmk { vmk ->
                ChunkedAesGcmCrypto.encryptBytes(thumbBytes, destThumb, vmk)
            }
            dao.incrementThumbVersion(mediaId)
            true
        }.getOrDefault(false)
    }

    suspend fun setCustomCoverFromFrame(mediaId: String, positionMs: Long): Boolean = withContext(Dispatchers.IO) {
        val encFile = getEncryptedMediaFile(mediaId)
        if (!encFile.exists()) return@withContext false
        val bmp = VideoFrameCapturer.captureFromEncryptedFile(encFile, positionMs, keyManager.session)
            ?: return@withContext false
        try {
            setCustomCoverFromBitmap(mediaId, bmp)
        } finally {
            bmp.recycle()
        }
    }

    suspend fun setCustomCoverFromUri(mediaId: String, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val meta = extractPhotoMetaFromUri(uri)
        val thumbBytes = meta.thumbnailJpeg ?: return@withContext false
        runCatching {
            val destThumb = getEncryptedThumbFile(mediaId)
            keyManager.session.withVmk { vmk ->
                ChunkedAesGcmCrypto.encryptBytes(thumbBytes, destThumb, vmk)
            }
            dao.incrementThumbVersion(mediaId)
            true
        }.getOrDefault(false)
    }

    suspend fun resetAutoCover(mediaId: String): Boolean = withContext(Dispatchers.IO) {
        val encFile = getEncryptedMediaFile(mediaId)
        if (!encFile.exists()) return@withContext false
        val retriever = MediaMetadataRetriever()
        val ds = VaultEncryptedMediaDataSource(encFile, keyManager.session)
        try {
            retriever.setDataSource(ds)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val best = pickSmartNonBlackFrame(retriever, duration) ?: return@withContext false
            try {
                setCustomCoverFromBitmap(mediaId, best)
            } finally {
                best.recycle()
            }
        } catch (_: Exception) {
            false
        } finally {
            runCatching { retriever.release() }
            runCatching { ds.close() }
        }
    }

    /**
     * Extracts up to [count] small preview frames directly from an encrypted `.vlt` video in RAM
     * for the Cover Frame Scrubber Sheet (zero plaintext files written).
     */
    suspend fun extractCoverFilmstrip(mediaId: String, count: Int = 10): List<Pair<Long, Bitmap>> =
        withContext(Dispatchers.IO) {
            val encFile = getEncryptedMediaFile(mediaId)
            if (!encFile.exists()) return@withContext emptyList()
            val retriever = MediaMetadataRetriever()
            val ds = VaultEncryptedMediaDataSource(encFile, keyManager.session)
            val result = ArrayList<Pair<Long, Bitmap>>()
            try {
                retriever.setDataSource(ds)
                val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val safeCount = count.coerceIn(4, 16)
                for (i in 0 until safeCount) {
                    val fraction = (i + 0.5f) / safeCount.toFloat()
                    val posMs = if (dur > 0L) (dur * fraction).toLong() else 0L
                    val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(
                            posMs * 1000L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            240,
                            240,
                        )
                    } else {
                        retriever.getFrameAtTime(posMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }
                    if (frame != null) {
                        result.add(posMs to frame)
                    }
                    if (dur <= 0L) break
                }
            } catch (_: Exception) {
                // Return whatever frames succeeded
            } finally {
                runCatching { retriever.release() }
                runCatching { ds.close() }
            }
            result
        }

    suspend fun deleteCompletely(item: VaultMediaEntity) = withContext(Dispatchers.IO) {
        getEncryptedMediaFile(item.id).delete()
        getEncryptedThumbFile(item.id).delete()
        getEncryptedSpriteFile(item.id).delete()
        bookmarkDao.deleteByMediaId(item.id)
        if (!keyManager.session.isDecoyMode && (item.driveMediaFileId != null || item.driveThumbFileId != null)) {
            dao.markDeleted(item.id)
        } else {
            dao.hardDelete(item.id)
        }
    }

    private data class MediaMeta(
        val width: Int = 0,
        val height: Int = 0,
        val durationMs: Long = 0L,
        val thumbnailJpeg: ByteArray? = null,
    )

    private fun extractMetaAndThumbnail(uri: Uri, mediaType: MediaType): MediaMeta {
        return when (mediaType) {
            MediaType.VIDEO -> extractVideoMeta { it.setDataSource(context, uri) }
            MediaType.PHOTO -> extractPhotoMetaFromUri(uri)
        }
    }

    private fun extractLocalFileMetaAndThumbnail(file: File, mediaType: MediaType): MediaMeta {
        return when (mediaType) {
            MediaType.VIDEO -> extractVideoMeta { it.setDataSource(file.absolutePath) }
            MediaType.PHOTO -> extractPhotoMetaFromFile(file)
        }
    }

    private fun extractVideoMeta(configure: (MediaMetadataRetriever) -> Unit): MediaMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            configure(retriever)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val frame = pickSmartNonBlackFrame(retriever, duration)
            val thumbBytes = frame?.let { bmp ->
                try {
                    compressThumbnail(bmp)
                } finally {
                    bmp.recycle()
                }
            }
            MediaMeta(width = width, height = height, durationMs = duration, thumbnailJpeg = thumbBytes)
        } catch (_: Exception) {
            MediaMeta()
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Samples candidate timestamps (10%, 22%, 38%) and chooses the sharpest non-black,
     * non-overexposed frame so imported/downloaded videos avoid ugly black intro covers.
     */
    private fun pickSmartNonBlackFrame(retriever: MediaMetadataRetriever, durationMs: Long): Bitmap? {
        val candidateUs = if (durationMs > 3_000L) {
            listOf(
                (durationMs * 0.10).toLong() * 1000L,
                (durationMs * 0.22).toLong() * 1000L,
                (durationMs * 0.38).toLong() * 1000L,
            )
        } else {
            listOf(-1L)
        }
        var bestFrame: Bitmap? = null
        var bestScore = Double.NEGATIVE_INFINITY
        for (tsUs in candidateUs) {
            val bmp = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        tsUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        THUMB_MAX_DIM,
                        THUMB_MAX_DIM,
                    )
                } else {
                    retriever.getFrameAtTime(tsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
            } catch (_: Exception) {
                null
            } ?: continue

            val score = scoreCoverFrameQuality(bmp)
            if (score > bestScore) {
                bestFrame?.recycle()
                bestFrame = bmp
                bestScore = score
            } else {
                bmp.recycle()
            }
        }
        return bestFrame
    }

    private fun scoreCoverFrameQuality(bitmap: Bitmap): Double {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 2 || h <= 2) return -1000.0
        val stepX = (w / 24).coerceAtLeast(1)
        val stepY = (h / 24).coerceAtLeast(1)
        var sumLuma = 0.0
        var sumEdge = 0.0
        var count = 0
        var prevLuma = 0.0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val luma = 0.299 * r + 0.587 * g + 0.114 * b
                sumLuma += luma
                if (count > 0) sumEdge += kotlin.math.abs(luma - prevLuma)
                prevLuma = luma
                count++
                x += stepX
            }
            y += stepY
        }
        if (count == 0) return -1000.0
        val avgLuma = sumLuma / count
        val avgEdge = sumEdge / count
        val exposurePenalty = when {
            avgLuma < 18.0 -> -200.0 // Reject black intro frames
            avgLuma > 240.0 -> -180.0 // Reject pure white flash frames
            avgLuma < 35.0 -> -40.0
            else -> 0.0
        }
        return avgEdge + exposurePenalty
    }

    private fun extractPhotoMetaFromUri(uri: Uri): MediaMeta {
        val resolver = context.contentResolver
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            val origW = boundsOpts.outWidth.coerceAtLeast(0)
            val origH = boundsOpts.outHeight.coerceAtLeast(0)

            val sampleSize = calculateInSampleSize(origW, origH, THUMB_MAX_DIM, THUMB_MAX_DIM)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
            val thumbBytes = bitmap?.let { bmp ->
                try {
                    compressThumbnail(bmp)
                } finally {
                    bmp.recycle()
                }
            }
            MediaMeta(width = origW, height = origH, durationMs = 0L, thumbnailJpeg = thumbBytes)
        } catch (_: Exception) {
            MediaMeta()
        }
    }

    private fun extractPhotoMetaFromFile(file: File): MediaMeta {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            val origW = boundsOpts.outWidth.coerceAtLeast(0)
            val origH = boundsOpts.outHeight.coerceAtLeast(0)

            val sampleSize = calculateInSampleSize(origW, origH, THUMB_MAX_DIM, THUMB_MAX_DIM)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            val thumbBytes = bitmap?.let { bmp ->
                try {
                    compressThumbnail(bmp)
                } finally {
                    bmp.recycle()
                }
            }
            MediaMeta(width = origW, height = origH, durationMs = 0L, thumbnailJpeg = thumbBytes)
        } catch (_: Exception) {
            MediaMeta()
        }
    }

    private fun compressThumbnail(bitmap: Bitmap): ByteArray {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        val scaled = if (maxSide > THUMB_MAX_DIM && maxSide > 0) {
            val scale = THUMB_MAX_DIM.toFloat() / maxSide
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            bitmap
        }
        return try {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            out.toByteArray()
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun generateFallbackName(type: MediaType): String {
        val ts = System.currentTimeMillis()
        return if (type == MediaType.VIDEO) "VID_$ts.mp4" else "IMG_$ts.jpg"
    }

    companion object {
        private const val THUMB_MAX_DIM = 480
    }
}
