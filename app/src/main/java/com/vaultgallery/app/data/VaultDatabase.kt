package com.vaultgallery.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class VaultConverters {
    @TypeConverter
    fun fromMediaType(value: MediaType): String = value.name

    @TypeConverter
    fun toMediaType(value: String): MediaType = MediaType.valueOf(value)

    @TypeConverter
    fun fromSyncStatus(value: SyncStatus): String = value.name

    @TypeConverter
    fun toSyncStatus(value: String): SyncStatus = SyncStatus.valueOf(value)
}

@Database(
    entities = [
        VaultMediaEntity::class,
        VaultFolderEntity::class,
        DownloadTaskEntity::class,
        LocalMediaMetaEntity::class,
        MediaBookmarkEntity::class,
        MediaVisualFingerprintEntity::class,
        MediaAiEmbeddingEntity::class,
        MediaAiTagEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
@TypeConverters(VaultConverters::class)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun vaultMediaDao(): VaultMediaDao
    abstract fun vaultFolderDao(): VaultFolderDao
    abstract fun downloadTaskDao(): DownloadTaskDao
    abstract fun localMediaMetaDao(): LocalMediaMetaDao
    abstract fun mediaBookmarkDao(): MediaBookmarkDao
    abstract fun mediaVisualFingerprintDao(): MediaVisualFingerprintDao
    abstract fun mediaAiEmbeddingDao(): MediaAiEmbeddingDao
    abstract fun mediaAiTagDao(): MediaAiTagDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vault_folders` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_folders_createdAt` ON `vault_folders` (`createdAt`)")
                db.execSQL("ALTER TABLE `vault_media` ADD COLUMN `lastPositionMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `vault_media` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `vault_media` ADD COLUMN `folderId` TEXT")
                db.execSQL("ALTER TABLE `vault_media` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `vault_media` ADD COLUMN `driveSpriteFileId` TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_media_folderId` ON `vault_media` (`folderId`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `vault_media` ADD COLUMN `lastPlayedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `download_tasks` (
                        `id` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `qualityKey` TEXT NOT NULL,
                        `formatId` TEXT NOT NULL,
                        `autoEncrypt` INTEGER NOT NULL,
                        `statusName` TEXT NOT NULL,
                        `progress` REAL NOT NULL,
                        `statusLine` TEXT NOT NULL,
                        `outputFilePath` TEXT,
                        `encryptedIntoVault` INTEGER NOT NULL,
                        `errorMessage` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_tasks_createdAt` ON `download_tasks` (`createdAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_media_meta` (
                        `path` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `lastModified` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        PRIMARY KEY(`path`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `vault_media` ADD COLUMN `thumbVersion` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `vault_media` ADD COLUMN `trashedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `vault_media` ADD COLUMN `aiIndexedVersion` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_bookmarks` (
                        `id` TEXT NOT NULL,
                        `mediaId` TEXT NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_bookmarks_mediaId` ON `media_bookmarks` (`mediaId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_visual_fingerprints` (
                        `mediaKey` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `hashesBlob` BLOB NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_ai_embeddings` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mediaKey` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        `vectorSq8` BLOB NOT NULL,
                        `scale` REAL NOT NULL,
                        `modelVersion` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_ai_embeddings_mediaKey` ON `media_ai_embeddings` (`mediaKey`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_ai_tags` (
                        `mediaKey` TEXT NOT NULL,
                        `tag` TEXT NOT NULL,
                        `confidence` REAL NOT NULL,
                        `status` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaKey`, `tag`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_ai_tags_mediaKey` ON `media_ai_tags` (`mediaKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_ai_tags_status` ON `media_ai_tags` (`status`)")
            }
        }

        fun build(context: Context, dbName: String = "vault_gallery.db"): VaultDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                VaultDatabase::class.java,
                dbName,
            )
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
