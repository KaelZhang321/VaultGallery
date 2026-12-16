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
    // V2.2 / V3.0 fields: custom cover versioning, 30-day encrypted trash, offline AI index version
    val thumbVersion: Int = 0,
    val trashedAt: Long = 0L,
    val aiIndexedVersion: Int = 0,
)

@Entity(
    tableName = "media_bookmarks",
    indices = [Index(value = ["mediaId"])],
)
data class MediaBookmarkEntity(
    @PrimaryKey
    val id: String,
    val mediaId: String,
    val positionMs: Long,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "media_visual_fingerprints",
)
data class MediaVisualFingerprintEntity(
    @PrimaryKey
    val mediaKey: String,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val sizeBytes: Long = 0L,
    val hashesBlob: ByteArray,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MediaVisualFingerprintEntity) return false
        return mediaKey == other.mediaKey &&
            durationMs == other.durationMs &&
            width == other.width &&
            height == other.height &&
            sizeBytes == other.sizeBytes &&
            hashesBlob.contentEquals(other.hashesBlob) &&
            updatedAt == other.updatedAt
    }

    override fun hashCode(): Int {
        var result = mediaKey.hashCode()
        result = 31 * result + durationMs.hashCode()
        result = 31 * result + hashesBlob.contentHashCode()
        return result
    }
}

@Entity(
    tableName = "media_ai_embeddings",
    indices = [Index(value = ["mediaKey"])],
)
data class MediaAiEmbeddingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mediaKey: String,
    val timestampMs: Long,
    val vectorSq8: ByteArray,
    val scale: Float = 1f,
    val modelVersion: Int = 1,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MediaAiEmbeddingEntity) return false
        return id == other.id &&
            mediaKey == other.mediaKey &&
            timestampMs == other.timestampMs &&
            vectorSq8.contentEquals(other.vectorSq8) &&
            scale == other.scale &&
            modelVersion == other.modelVersion
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + mediaKey.hashCode()
        result = 31 * result + vectorSq8.contentHashCode()
        return result
    }
}

object AiTagStatus {
    const val SUGGESTED = 0
    const val ACCEPTED = 1
    const val DISMISSED = 2
}

@Entity(
    tableName = "media_ai_tags",
    primaryKeys = ["mediaKey", "tag"],
    indices = [Index(value = ["mediaKey"]), Index(value = ["status"])],
)
data class MediaAiTagEntity(
    val mediaKey: String,
    val tag: String,
    val confidence: Float,
    val status: Int = AiTagStatus.SUGGESTED,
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
    val thumbVersion: Int = 0,
    val trashedAt: Long = 0L,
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
            thumbVersion = thumbVersion,
            trashedAt = trashedAt,
            aiIndexedVersion = existingLocal?.aiIndexedVersion ?: 0,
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
                thumbVersion = entity.thumbVersion,
                trashedAt = entity.trashedAt,
            )
        }
    }
}
