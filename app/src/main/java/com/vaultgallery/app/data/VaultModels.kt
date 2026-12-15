package com.vaultgallery.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class MediaType {
    PHOTO,
    VIDEO,
}

enum class SyncStatus {
    LOCAL_ONLY,
    UPLOADING,
    SYNCED,
    CLOUD_ONLY,
    DOWNLOADING,
    ERROR,
}

@Entity(
    tableName = "download_tasks",
    indices = [Index(value = ["createdAt"])],
)
data class DownloadTaskEntity(
    @PrimaryKey
    val id: String,
    val url: String,
    val title: String = "",
    val qualityKey: String = "BEST",
    val formatId: String = "",
    val autoEncrypt: Boolean = false,
    val statusName: String = "QUEUED",
    val progress: Float = 0f,
    val statusLine: String = "",
    val outputFilePath: String? = null,
    val encryptedIntoVault: Boolean = false,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "local_media_meta",
)
data class LocalMediaMetaEntity(
    @PrimaryKey
    val path: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
)

@Entity(
    tableName = "vault_folders",
    indices = [Index(value = ["createdAt"])],
)
data class VaultFolderEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "vault_media",
    indices = [
        Index(value = ["sha256"]),
        Index(value = ["importedAt"]),
        Index(value = ["folderId"]),
    ],
)
data class VaultMediaEntity(
    @PrimaryKey
    val id: String,
    val originalName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val createdAt: Long,
    val importedAt: Long,
    val sha256: String,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val driveMediaFileId: String? = null,
    val driveThumbFileId: String? = null,
    val isDeleted: Boolean = false,
    val lastError: String? = null,
    // V1.1 & V1.2 video-first fields
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val isFavorite: Boolean = false,
    val folderId: String? = null,
    val tags: String = "",
    val driveSpriteFileId: String? = null,
)

@Serializable
data class CloudFolderItem(
    val id: String,
    val name: String,
    val createdAt: Long = 0L,
) {
    fun toEntity(): VaultFolderEntity = VaultFolderEntity(id = id, name = name, createdAt = createdAt)

    companion object {
        fun fromEntity(entity: VaultFolderEntity): CloudFolderItem =
            CloudFolderItem(id = entity.id, name = entity.name, createdAt = entity.createdAt)
    }
}

@Serializable
data class CloudManifest(
    val version: Int = 2,
    val updatedAt: Long = System.currentTimeMillis(),
    val folders: List<CloudFolderItem> = emptyList(),
    val items: List<CloudManifestItem> = emptyList(),
)

@Serializable
data class CloudManifestItem(
    val id: String,
    val originalName: String,
    val mimeType: String,
    val mediaType: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val createdAt: Long,
    val importedAt: Long,
    val sha256: String,
    val driveMediaFileId: String,
    val driveThumbFileId: String? = null,
    val isFavorite: Boolean = false,
    val folderId: String? = null,
    val tags: String = "",
    val driveSpriteFileId: String? = null,
) {
    fun toEntity(localFileExists: Boolean, existingLocal: VaultMediaEntity? = null): VaultMediaEntity {
        return VaultMediaEntity(
            id = id,
            originalName = originalName,
            mimeType = mimeType,
            mediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.PHOTO),
            sizeBytes = sizeBytes,
            durationMs = durationMs,
            width = width,
            height = height,
            createdAt = createdAt,
            importedAt = importedAt,
            sha256 = sha256,
            syncStatus = if (localFileExists) SyncStatus.SYNCED else SyncStatus.CLOUD_ONLY,
            driveMediaFileId = driveMediaFileId,
            driveThumbFileId = driveThumbFileId,
            isDeleted = false,
            lastError = null,
            lastPositionMs = existingLocal?.lastPositionMs ?: 0L,
            lastPlayedAt = existingLocal?.lastPlayedAt ?: 0L,
            isFavorite = isFavorite,
            folderId = folderId,
            tags = tags,
            driveSpriteFileId = driveSpriteFileId,
        )
    }

    companion object {
        fun fromEntity(entity: VaultMediaEntity): CloudManifestItem? {
            val remoteId = entity.driveMediaFileId ?: return null
            return CloudManifestItem(
                id = entity.id,
                originalName = entity.originalName,
                mimeType = entity.mimeType,
                mediaType = entity.mediaType.name,
                sizeBytes = entity.sizeBytes,
                durationMs = entity.durationMs,
                width = entity.width,
                height = entity.height,
                createdAt = entity.createdAt,
                importedAt = entity.importedAt,
                sha256 = entity.sha256,
                driveMediaFileId = remoteId,
                driveThumbFileId = entity.driveThumbFileId,
                isFavorite = entity.isFavorite,
                folderId = entity.folderId,
                tags = entity.tags,
                driveSpriteFileId = entity.driveSpriteFileId,
            )
        }
    }
}
