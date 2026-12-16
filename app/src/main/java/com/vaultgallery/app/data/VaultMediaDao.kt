package com.vaultgallery.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadTaskDao {
    @Query("SELECT * FROM download_tasks ORDER BY createdAt DESC LIMIT 120")
    suspend fun getAll(): List<DownloadTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: DownloadTaskEntity)

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM download_tasks WHERE statusName IN ('COMPLETED', 'FAILED', 'CANCELED')")
    suspend fun clearFinished()
}

@Dao
interface LocalMediaMetaDao {
    @Query("SELECT * FROM local_media_meta")
    suspend fun getAll(): List<LocalMediaMetaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(meta: LocalMediaMetaEntity)

    @Query("DELETE FROM local_media_meta WHERE path = :path")
    suspend fun deleteByPath(path: String)
}

@Dao
interface VaultFolderDao {
    @Query("SELECT * FROM vault_folders ORDER BY createdAt ASC")
    fun observeFolders(): Flow<List<VaultFolderEntity>>

    @Query("SELECT * FROM vault_folders ORDER BY createdAt ASC")
    suspend fun getAllFolders(): List<VaultFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: VaultFolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(folders: List<VaultFolderEntity>)

    @Query("DELETE FROM vault_folders WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface VaultMediaDao {
    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 AND trashedAt = 0 ORDER BY importedAt DESC")
    fun observeActiveMedia(): Flow<List<VaultMediaEntity>>

    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 AND trashedAt > 0 ORDER BY trashedAt DESC")
    fun observeTrashedMedia(): Flow<List<VaultMediaEntity>>

    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 AND trashedAt > 0 ORDER BY trashedAt DESC")
    suspend fun getTrashedMedia(): List<VaultMediaEntity>

    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 AND trashedAt > 0 AND trashedAt < :cutoffMs")
    suspend fun getExpiredTrashed(cutoffMs: Long): List<VaultMediaEntity>

    @Query("SELECT * FROM vault_media WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<VaultMediaEntity?>

    @Query("SELECT * FROM vault_media WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): VaultMediaEntity?

    @Query("SELECT * FROM vault_media WHERE sha256 = :sha256 AND isDeleted = 0 AND trashedAt = 0 LIMIT 1")
    suspend fun getBySha256(sha256: String): VaultMediaEntity?

    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 AND trashedAt = 0 ORDER BY importedAt DESC")
    suspend fun getAllActive(): List<VaultMediaEntity>

    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 ORDER BY importedAt DESC")
    suspend fun getAllNonDeletedIncludingTrashed(): List<VaultMediaEntity>

    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 AND trashedAt = 0 AND syncStatus = 'SYNCED' AND driveMediaFileId IS NOT NULL")
    suspend fun getSyncedLocalItems(): List<VaultMediaEntity>

    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 AND trashedAt = 0 AND syncStatus IN ('LOCAL_ONLY', 'ERROR')")
    suspend fun getPendingUpload(): List<VaultMediaEntity>

    @Query("SELECT * FROM vault_media WHERE isDeleted = 1")
    suspend fun getDeletedTombstones(): List<VaultMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: VaultMediaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<VaultMediaEntity>)

    @Query(
        """
        UPDATE vault_media
        SET syncStatus = :status,
            driveMediaFileId = COALESCE(:driveMediaFileId, driveMediaFileId),
            driveThumbFileId = COALESCE(:driveThumbFileId, driveThumbFileId),
            driveSpriteFileId = COALESCE(:driveSpriteFileId, driveSpriteFileId),
            lastError = :error
        WHERE id = :id
        """
    )
    suspend fun updateSyncState(
        id: String,
        status: SyncStatus,
        driveMediaFileId: String? = null,
        driveThumbFileId: String? = null,
        driveSpriteFileId: String? = null,
        error: String? = null,
    )

    @Query("UPDATE vault_media SET lastPositionMs = :positionMs, lastPlayedAt = :playedAt WHERE id = :id")
    suspend fun updateLastPosition(id: String, positionMs: Long, playedAt: Long)

    @Query("UPDATE vault_media SET isFavorite = :favorite WHERE id = :id")
    suspend fun updateFavorite(id: String, favorite: Boolean)

    @Query("UPDATE vault_media SET folderId = :folderId WHERE id = :id")
    suspend fun updateFolder(id: String, folderId: String?)

    @Query("UPDATE vault_media SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromMedia(folderId: String)

    @Query("UPDATE vault_media SET tags = :tags WHERE id = :id")
    suspend fun updateTags(id: String, tags: String)

    @Query("UPDATE vault_media SET originalName = :newName WHERE id = :id")
    suspend fun updateOriginalName(id: String, newName: String)

    @Query("UPDATE vault_media SET thumbVersion = thumbVersion + 1 WHERE id = :id")
    suspend fun incrementThumbVersion(id: String)

    @Query("UPDATE vault_media SET trashedAt = :trashedAt WHERE id = :id")
    suspend fun updateTrashedAt(id: String, trashedAt: Long)

    @Query("UPDATE vault_media SET aiIndexedVersion = :version WHERE id = :id")
    suspend fun updateAiIndexedVersion(id: String, version: Int)

    @Query("UPDATE vault_media SET isDeleted = 1 WHERE id = :id")
    suspend fun markDeleted(id: String)

    @Query("DELETE FROM vault_media WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface MediaBookmarkDao {
    @Query("SELECT * FROM media_bookmarks WHERE mediaId = :mediaId ORDER BY positionMs ASC")
    fun observeByMediaId(mediaId: String): Flow<List<MediaBookmarkEntity>>

    @Query("SELECT * FROM media_bookmarks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MediaBookmarkEntity>>

    @Query("SELECT * FROM media_bookmarks WHERE label LIKE '%' || :query || '%' ORDER BY createdAt DESC LIMIT 50")
    suspend fun searchByLabel(query: String): List<MediaBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: MediaBookmarkEntity)

    @Query("DELETE FROM media_bookmarks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM media_bookmarks WHERE mediaId = :mediaId")
    suspend fun deleteByMediaId(mediaId: String)
}

@Dao
interface MediaVisualFingerprintDao {
    @Query("SELECT * FROM media_visual_fingerprints")
    suspend fun getAll(): List<MediaVisualFingerprintEntity>

    @Query("SELECT * FROM media_visual_fingerprints WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getByKey(mediaKey: String): MediaVisualFingerprintEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MediaVisualFingerprintEntity)

    @Query("DELETE FROM media_visual_fingerprints WHERE mediaKey = :mediaKey")
    suspend fun deleteByKey(mediaKey: String)

    @Query("DELETE FROM media_visual_fingerprints")
    suspend fun clearAll()
}

@Dao
interface MediaAiEmbeddingDao {
    @Query("SELECT * FROM media_ai_embeddings")
    suspend fun getAll(): List<MediaAiEmbeddingEntity>

    @Query("SELECT * FROM media_ai_embeddings WHERE mediaKey = :mediaKey ORDER BY timestampMs ASC")
    suspend fun getByMediaKey(mediaKey: String): List<MediaAiEmbeddingEntity>

    @Query("SELECT COUNT(DISTINCT mediaKey) FROM media_ai_embeddings")
    fun observeIndexedMediaCount(): Flow<Int>

    @Query("SELECT DISTINCT mediaKey FROM media_ai_embeddings")
    suspend fun getIndexedMediaKeys(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MediaAiEmbeddingEntity>)

    @Query("DELETE FROM media_ai_embeddings WHERE mediaKey = :mediaKey")
    suspend fun deleteByMediaKey(mediaKey: String)

    @Query("DELETE FROM media_ai_embeddings")
    suspend fun clearAll()
}

@Dao
interface MediaAiTagDao {
    @Query("SELECT * FROM media_ai_tags WHERE status != 2 ORDER BY confidence DESC")
    fun observeActiveTags(): Flow<List<MediaAiTagEntity>>

    @Query("SELECT * FROM media_ai_tags WHERE status = 0 ORDER BY confidence DESC")
    fun observeSuggestedTags(): Flow<List<MediaAiTagEntity>>

    @Query("SELECT * FROM media_ai_tags WHERE mediaKey = :mediaKey ORDER BY confidence DESC")
    suspend fun getByMediaKey(mediaKey: String): List<MediaAiTagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreAll(items: List<MediaAiTagEntity>)

    @Query("UPDATE media_ai_tags SET status = :status WHERE mediaKey = :mediaKey AND tag = :tag")
    suspend fun updateStatus(mediaKey: String, tag: String, status: Int)

    @Query("UPDATE media_ai_tags SET status = :status WHERE mediaKey = :mediaKey AND tag IN (:tags)")
    suspend fun updateStatusForMedia(mediaKey: String, tags: List<String>, status: Int)

    @Query("DELETE FROM media_ai_tags WHERE mediaKey = :mediaKey")
    suspend fun deleteByMediaKey(mediaKey: String)

    @Query("DELETE FROM media_ai_tags")
    suspend fun clearAll()
}
