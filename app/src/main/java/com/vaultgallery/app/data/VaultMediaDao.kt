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
    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 ORDER BY importedAt DESC")
    fun observeActiveMedia(): Flow<List<VaultMediaEntity>>

    @Query("SELECT * FROM vault_media WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<VaultMediaEntity?>

    @Query("SELECT * FROM vault_media WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): VaultMediaEntity?

    @Query("SELECT * FROM vault_media WHERE sha256 = :sha256 AND isDeleted = 0 LIMIT 1")
    suspend fun getBySha256(sha256: String): VaultMediaEntity?

    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 ORDER BY importedAt DESC")
    suspend fun getAllActive(): List<VaultMediaEntity>

    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 AND syncStatus = 'SYNCED' AND driveMediaFileId IS NOT NULL")
    suspend fun getSyncedLocalItems(): List<VaultMediaEntity>

    @Query("SELECT * FROM vault_media WHERE isDeleted = 0 AND syncStatus IN ('LOCAL_ONLY', 'ERROR')")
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

    @Query("UPDATE vault_media SET isDeleted = 1 WHERE id = :id")
    suspend fun markDeleted(id: String)

    @Query("DELETE FROM vault_media WHERE id = :id")
    suspend fun hardDelete(id: String)
}
