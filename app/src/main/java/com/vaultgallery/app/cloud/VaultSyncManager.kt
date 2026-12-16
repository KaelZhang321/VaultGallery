package com.vaultgallery.app.cloud

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultKeyHeader
import com.vaultgallery.app.crypto.VaultKeyManager
import com.vaultgallery.app.data.CloudFolderItem
import com.vaultgallery.app.data.CloudManifest
import com.vaultgallery.app.data.CloudManifestItem
import com.vaultgallery.app.data.SyncStatus
import com.vaultgallery.app.data.VaultFolderDao
import com.vaultgallery.app.data.VaultMediaDao
import com.vaultgallery.app.data.VaultMediaEntity
import com.vaultgallery.app.data.VaultMediaRepository
import com.vaultgallery.app.data.VaultPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.Base64

data class SyncProgressState(
    val isSyncing: Boolean = false,
    val statusText: String = "",
    val completedSteps: Int = 0,
    val totalSteps: Int = 0,
    val lastError: String? = null,
)

data class SyncSummary(
    val uploadedCount: Int = 0,
    val restoredCount: Int = 0,
    val deletedRemoteCount: Int = 0,
    val failedCount: Int = 0,
    val errorMessage: String? = null,
)

data class BackupVerificationReport(
    val verifiedAt: Long = 0L,
    val totalCloudTracked: Int = 0,
    val verifiedCount: Int = 0,
    val missingIds: List<String> = emptyList(),
    val pendingUploadCount: Int = 0,
    val errorCount: Int = 0,
    val keyHeaderPresent: Boolean = false,
    val manifestPresent: Boolean = false,
    val errorMessage: String? = null,
) {
    val allHealthy: Boolean
        get() = errorMessage == null && keyHeaderPresent && manifestPresent && missingIds.isEmpty()
}

@Serializable
data class RecoveryPackEnvelope(
    val formatVersion: Int = 1,
    val appId: String = "com.vaultgallery.app",
    val createdAt: Long = System.currentTimeMillis(),
    val itemCount: Int = 0,
    val folderCount: Int = 0,
    val keyHeaderJson: String,
    val encryptedManifestBase64: String,
    val sha256Checksum: String,
)

data class RecoveryPackVerifyResult(
    val valid: Boolean,
    val createdAt: Long = 0L,
    val itemCount: Int = 0,
    val folderCount: Int = 0,
    val message: String,
)

class VaultSyncManager(
    private val context: Context,
    private val authManager: GoogleDriveAuthManager,
    private val driveClient: GoogleDriveClient,
    private val keyManager: VaultKeyManager,
    private val dao: VaultMediaDao,
    private val folderDao: VaultFolderDao,
    private val repository: VaultMediaRepository,
    private val preferences: VaultPreferences,
) {
    private val syncMutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _syncState = MutableStateFlow(SyncProgressState())
    val syncState: StateFlow<SyncProgressState> = _syncState.asStateFlow()

    /**
     * Checks Google Drive `appDataFolder` for an existing `vault_key_header.json`.
     * Used on fresh installs to restore an existing encrypted vault onto a new device.
     */
    suspend fun fetchCloudKeyHeaderJson(accessToken: String): String? = withContext(Dispatchers.IO) {
        val headerFile = driveClient.findFileByName(accessToken, VaultKeyManager.KEY_HEADER_FILE_NAME)
            ?: return@withContext null
        driveClient.downloadToBytes(accessToken, headerFile.id).toString(Charsets.UTF_8)
    }

    suspend fun uploadUpdatedKeyHeader(explicitAccessToken: String? = null): Boolean =
        withContext(Dispatchers.IO) {
            val token = explicitAccessToken ?: authManager.getAccessTokenSilently() ?: return@withContext false
            val headerJson = keyManager.readKeyHeaderJsonOrNull() ?: return@withContext false
            runCatching {
                val existing = driveClient.findFileByName(token, VaultKeyManager.KEY_HEADER_FILE_NAME)
                driveClient.uploadSimpleFile(
                    accessToken = token,
                    name = VaultKeyManager.KEY_HEADER_FILE_NAME,
                    content = headerJson.toByteArray(Charsets.UTF_8),
                    mimeType = "application/json",
                    existingFileId = existing?.id,
                )
                true
            }.getOrDefault(false)
        }

    /**
     * Runs a full bi-directional sync with Google Drive `appDataFolder`:
     * 1. Ensures key header exists in cloud.
     * 2. Pulls remote encrypted manifest and merges cloud-only items + thumbnails.
     * 3. Deletes remotely any locally deleted tombstones.
     * 4. Uploads pending encrypted thumbnails & media files (resumable upload).
     * 5. Uploads updated encrypted manifest.
     */
    suspend fun syncNow(explicitAccessToken: String? = null): SyncSummary = withContext(Dispatchers.IO) {
        if (!keyManager.session.isUnlocked.value || keyManager.session.isDecoyMode) {
            return@withContext SyncSummary(errorMessage = "当前模式未启用云端同步")
        }

        syncMutex.withLock {
            _syncState.value = SyncProgressState(isSyncing = true, statusText = "正在连接 Google Drive...")
            try {
                val token = explicitAccessToken ?: authManager.getAccessTokenSilently()
                if (token.isNullOrBlank()) {
                    val msg = "需要重新授权 Google Drive"
                    _syncState.value = SyncProgressState(isSyncing = false, lastError = msg)
                    return@withLock SyncSummary(errorMessage = msg)
                }

                preferences.setDriveConnected(true)

                // 1. Ensure vault_key_header.json exists on Drive
                val headerJson = keyManager.readKeyHeaderJsonOrNull()
                    ?: return@withLock SyncSummary(errorMessage = "本地密钥头不存在")
                val remoteHeader = driveClient.findFileByName(token, VaultKeyManager.KEY_HEADER_FILE_NAME)
                if (remoteHeader == null) {
                    _syncState.value = SyncProgressState(isSyncing = true, statusText = "上传密钥头...")
                    driveClient.uploadSimpleFile(
                        accessToken = token,
                        name = VaultKeyManager.KEY_HEADER_FILE_NAME,
                        content = headerJson.toByteArray(Charsets.UTF_8),
                        mimeType = "application/json",
                    )
                }

                // 2. Pull remote manifest and merge missing items
                var restoredCount = 0
                val remoteManifestFile = driveClient.findFileByName(token, MANIFEST_FILE_NAME)
                if (remoteManifestFile != null) {
                    _syncState.value = SyncProgressState(isSyncing = true, statusText = "拉取云端加密索引...")
                    val tmpManifest = File(keyManager.getVaultDir(), "$MANIFEST_FILE_NAME.pull")
                    try {
                        driveClient.downloadToFile(token, remoteManifestFile.id, tmpManifest)
                        val manifestPlain = keyManager.session.withVmk { vmk ->
                            ChunkedAesGcmCrypto.decryptToBytes(tmpManifest, vmk)
                        }
                        val remoteManifest = json.decodeFromString<CloudManifest>(
                            manifestPlain.toString(Charsets.UTF_8)
                        )
                        // Merge folders from cloud manifest
                        val localFolderIds = folderDao.getAllFolders().map { it.id }.toSet()
                        val newRemoteFolders = remoteManifest.folders
                            .filter { it.id !in localFolderIds }
                            .map { it.toEntity() }
                        if (newRemoteFolders.isNotEmpty()) {
                            folderDao.upsertAll(newRemoteFolders)
                        }

                        for (remoteItem in remoteManifest.items) {
                            val local = dao.getById(remoteItem.id)
                            if (local == null) {
                                val localFileExists = repository.getEncryptedMediaFile(remoteItem.id).exists()
                                dao.upsert(remoteItem.toEntity(localFileExists))
                                restoredCount++
                            }
                            // Ensure thumbnail is downloaded for grid preview
                            val thumbFile = repository.getEncryptedThumbFile(remoteItem.id)
                            if (!thumbFile.exists() && !remoteItem.driveThumbFileId.isNullOrBlank()) {
                                runCatching {
                                    driveClient.downloadToFile(token, remoteItem.driveThumbFileId, thumbFile)
                                }
                            }
                        }
                    } finally {
                        tmpManifest.delete()
                    }
                }

                // 3. Push deletions (tombstones)
                var deletedRemoteCount = 0
                val tombstones = dao.getDeletedTombstones()
                for (tomb in tombstones) {
                    _syncState.value = SyncProgressState(isSyncing = true, statusText = "同步删除云端文件...")
                    runCatching {
                        tomb.driveMediaFileId?.let { driveClient.deleteFile(token, it) }
                        tomb.driveThumbFileId?.let { driveClient.deleteFile(token, it) }
                        dao.hardDelete(tomb.id)
                        deletedRemoteCount++
                    }
                }

                // 4. Upload pending local files
                val pending = dao.getPendingUpload()
                var uploadedCount = 0
                var failedCount = 0

                pending.forEachIndexed { index, item ->
                    _syncState.value = SyncProgressState(
                        isSyncing = true,
                        statusText = "正在备份 (${index + 1}/${pending.size}): ${item.originalName}",
                        completedSteps = index,
                        totalSteps = pending.size,
                    )
                    val encryptedMedia = repository.getEncryptedMediaFile(item.id)
                    if (!encryptedMedia.exists()) {
                        dao.updateSyncState(item.id, SyncStatus.ERROR, error = "本地密文文件缺失")
                        failedCount++
                        return@forEachIndexed
                    }

                    dao.updateSyncState(item.id, SyncStatus.UPLOADING, error = null)
                    runCatching {
                        var thumbDriveId = item.driveThumbFileId
                        val encryptedThumb = repository.getEncryptedThumbFile(item.id)
                        if (thumbDriveId == null && encryptedThumb.exists()) {
                            val uploadedThumb = driveClient.uploadSimpleFile(
                                accessToken = token,
                                name = "${item.id}.thm",
                                content = encryptedThumb.readBytes(),
                            )
                            thumbDriveId = uploadedThumb.id
                        }

                        val uploadedMedia = driveClient.uploadResumableFile(
                            accessToken = token,
                            name = "${item.id}.vlt",
                            file = encryptedMedia,
                            existingFileId = item.driveMediaFileId,
                        ) { uploadedBytes, totalBytes ->
                            val pct = if (totalBytes > 0) (uploadedBytes * 100 / totalBytes).toInt() else 0
                            _syncState.value = SyncProgressState(
                                isSyncing = true,
                                statusText = "正在上传 (${index + 1}/${pending.size}) $pct%: ${item.originalName}",
                                completedSteps = index,
                                totalSteps = pending.size,
                            )
                        }

                        dao.updateSyncState(
                            id = item.id,
                            status = SyncStatus.SYNCED,
                            driveMediaFileId = uploadedMedia.id,
                            driveThumbFileId = thumbDriveId,
                            error = null,
                        )
                        uploadedCount++
                    }.onFailure { err ->
                        dao.updateSyncState(
                            id = item.id,
                            status = SyncStatus.ERROR,
                            error = err.localizedMessage ?: "上传失败",
                        )
                        failedCount++
                    }
                }

                // 5. Encrypt and upload updated manifest (v3 with folders, trash state & cover version)
                _syncState.value = SyncProgressState(isSyncing = true, statusText = "更新云端加密索引...")
                val manifestItems = dao.getAllNonDeletedIncludingTrashed().mapNotNull { CloudManifestItem.fromEntity(it) }
                val manifestFolders = folderDao.getAllFolders().map { CloudFolderItem.fromEntity(it) }
                val newManifest = CloudManifest(
                    version = 3,
                    updatedAt = System.currentTimeMillis(),
                    folders = manifestFolders,
                    items = manifestItems,
                )
                val manifestJsonBytes = json.encodeToString(newManifest).toByteArray(Charsets.UTF_8)
                val encryptedManifestFile = File(keyManager.getVaultDir(), "$MANIFEST_FILE_NAME.push")
                try {
                    keyManager.session.withVmk { vmk ->
                        ChunkedAesGcmCrypto.encryptBytes(manifestJsonBytes, encryptedManifestFile, vmk)
                    }
                    driveClient.uploadSimpleFile(
                        accessToken = token,
                        name = MANIFEST_FILE_NAME,
                        content = encryptedManifestFile.readBytes(),
                        existingFileId = remoteManifestFile?.id,
                    )
                } finally {
                    encryptedManifestFile.delete()
                }

                preferences.setLastSyncTimestamp(System.currentTimeMillis())
                _syncState.value = SyncProgressState(
                    isSyncing = false,
                    statusText = "同步完成",
                    completedSteps = pending.size,
                    totalSteps = pending.size,
                    lastError = null,
                )
                SyncSummary(
                    uploadedCount = uploadedCount,
                    restoredCount = restoredCount,
                    deletedRemoteCount = deletedRemoteCount,
                    failedCount = failedCount,
                )
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "同步失败"
                _syncState.value = SyncProgressState(isSyncing = false, lastError = msg)
                SyncSummary(errorMessage = msg)
            }
        }
    }

    /**
     * Downloads an on-demand cloud-only encrypted media file to local encrypted storage.
     */
    suspend fun downloadCloudMedia(
        item: VaultMediaEntity,
        explicitAccessToken: String? = null,
        onProgress: (Float) -> Unit = {},
    ): Boolean = withContext(Dispatchers.IO) {
        val fileId = item.driveMediaFileId ?: return@withContext false
        val token = explicitAccessToken ?: authManager.getAccessTokenSilently() ?: return@withContext false
        val destFile = repository.getEncryptedMediaFile(item.id)

        dao.updateSyncState(item.id, SyncStatus.DOWNLOADING, error = null)
        return@withContext try {
            driveClient.downloadToFile(token, fileId, destFile) { downloaded, total ->
                if (total > 0) {
                    onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                }
            }
            dao.updateSyncState(item.id, SyncStatus.SYNCED, error = null)
            true
        } catch (e: Exception) {
            dao.updateSyncState(item.id, SyncStatus.CLOUD_ONLY, error = e.localizedMessage)
            false
        }
    }

    /**
     * Performs a real integrity audit against live Google Drive `appDataFolder` objects:
     * verifies `vault_key_header.json`, `vault_manifest.vlt`, and every uploaded item's remote presence & non-zero size.
     */
    suspend fun verifyCloudBackupIntegrity(
        explicitAccessToken: String? = null,
    ): BackupVerificationReport = withContext(Dispatchers.IO) {
        if (!keyManager.session.isUnlocked.value || keyManager.session.isDecoyMode) {
            return@withContext BackupVerificationReport(errorMessage = "当前模式未启用云端校验")
        }
        val token = explicitAccessToken ?: authManager.getAccessTokenSilently()
            ?: return@withContext BackupVerificationReport(errorMessage = "需要重新授权 Google Drive 后再执行校验")

        try {
            _syncState.value = SyncProgressState(isSyncing = true, statusText = "正在校验云端备份对象完整性...")
            val remoteFiles = driveClient.listFiles(token)
            val remoteById = remoteFiles.associateBy { it.id }
            val remoteNames = remoteFiles.map { it.name }.toSet()

            val keyHeaderOk = VaultKeyManager.KEY_HEADER_FILE_NAME in remoteNames
            val manifestOk = MANIFEST_FILE_NAME in remoteNames

            val activeItems = dao.getAllActive()
            val cloudTracked = activeItems.filter { !it.driveMediaFileId.isNullOrBlank() }
            val pendingUpload = activeItems.count { it.syncStatus == SyncStatus.LOCAL_ONLY || it.syncStatus == SyncStatus.UPLOADING }
            val errorCount = activeItems.count { it.syncStatus == SyncStatus.ERROR }

            val verifiedDriveIds = LinkedHashSet<String>()
            val missingItemIds = ArrayList<String>()
            for (item in cloudTracked) {
                val fid = item.driveMediaFileId ?: continue
                val remote = remoteById[fid]
                val remoteSize = remote?.size?.toLongOrNull() ?: 0L
                if (remote != null && (remoteSize > 0L || item.sizeBytes == 0L)) {
                    verifiedDriveIds.add(fid)
                } else {
                    missingItemIds.add(item.id)
                }
            }

            val now = System.currentTimeMillis()
            preferences.saveBackupVerificationSnapshot(verifiedAt = now, verifiedIds = verifiedDriveIds)
            _syncState.value = SyncProgressState(
                isSyncing = false,
                statusText = if (missingItemIds.isEmpty() && keyHeaderOk && manifestOk) {
                    "校验通过（${verifiedDriveIds.size}/${cloudTracked.size}）"
                } else {
                    "发现 ${missingItemIds.size} 项云端对象异常"
                },
            )
            BackupVerificationReport(
                verifiedAt = now,
                totalCloudTracked = cloudTracked.size,
                verifiedCount = verifiedDriveIds.size,
                missingIds = missingItemIds,
                pendingUploadCount = pendingUpload,
                errorCount = errorCount,
                keyHeaderPresent = keyHeaderOk,
                manifestPresent = manifestOk,
            )
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "云端完整性检查失败"
            _syncState.value = SyncProgressState(isSyncing = false, lastError = msg)
            BackupVerificationReport(errorMessage = msg)
        }
    }

    /**
     * Generates a self-verifying encrypted recovery pack containing the PBKDF2 key envelope
     * and AES-256-GCM encrypted media index (does NOT contain raw video binaries; requires master password).
     */
    suspend fun buildEncryptedRecoveryPackBytes(): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            if (!keyManager.session.isUnlocked.value || keyManager.session.isDecoyMode) {
                throw IllegalStateException("仅真实保险箱解锁状态可导出加密恢复包")
            }
            val keyHeaderJson = keyManager.readKeyHeaderJsonOrNull()
                ?: throw IllegalStateException("本地主密钥头缺失")
            val folders = folderDao.getAllFolders().map(CloudFolderItem::fromEntity)
            val activeItems = dao.getAllActive().mapNotNull(CloudManifestItem::fromEntity)
            val manifest = CloudManifest(
                version = 2,
                updatedAt = System.currentTimeMillis(),
                folders = folders,
                items = activeItems,
            )
            val manifestPlain = json.encodeToString(manifest).toByteArray(Charsets.UTF_8)
            val tmpEnc = File(context.cacheDir, "recovery_manifest_${System.currentTimeMillis()}.vlt")
            val encBytes = try {
                keyManager.session.withVmk { vmk ->
                    ChunkedAesGcmCrypto.encryptBytes(manifestPlain, tmpEnc, vmk)
                }
                tmpEnc.readBytes()
            } finally {
                tmpEnc.delete()
            }
            val manifestB64 = Base64.getEncoder().encodeToString(encBytes)
            val checksum = computeRecoveryChecksum(keyHeaderJson, manifestB64)
            val envelope = RecoveryPackEnvelope(
                createdAt = System.currentTimeMillis(),
                itemCount = activeItems.size,
                folderCount = folders.size,
                keyHeaderJson = keyHeaderJson,
                encryptedManifestBase64 = manifestB64,
                sha256Checksum = checksum,
            )
            json.encodeToString(envelope).toByteArray(Charsets.UTF_8)
        }
    }

    suspend fun enqueueAutoBackupIfEnabled() {
        if (keyManager.session.isDecoyMode) return
        val settings = preferences.snapshot()
        if (!settings.driveConnected || !settings.autoBackupEnabled) return

        val networkType = if (settings.wifiOnlyBackup) {
            NetworkType.UNMETERED
        } else {
            NetworkType.CONNECTED
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .build()

        val request = OneTimeWorkRequestBuilder<CloudBackupWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_BACKUP_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    companion object {
        const val MANIFEST_FILE_NAME = "vault_manifest.vlt"
        private const val UNIQUE_BACKUP_WORK_NAME = "vault_cloud_backup"
        private val verifyJson = Json { ignoreUnknownKeys = true }

        internal fun computeRecoveryChecksum(keyHeaderJson: String, encryptedManifestBase64: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(keyHeaderJson.toByteArray(Charsets.UTF_8))
            md.update(0)
            md.update(encryptedManifestBase64.toByteArray(Charsets.UTF_8))
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        fun verifyRecoveryPackBytes(rawBytes: ByteArray): RecoveryPackVerifyResult {
            return runCatching {
                val env = verifyJson.decodeFromString<RecoveryPackEnvelope>(rawBytes.toString(Charsets.UTF_8))
                val expected = computeRecoveryChecksum(env.keyHeaderJson, env.encryptedManifestBase64)
                if (!expected.equals(env.sha256Checksum, ignoreCase = true)) {
                    return RecoveryPackVerifyResult(
                        valid = false,
                        message = "校验失败：恢复包 SHA-256 校验和不匹配，文件可能已损坏或被篡改",
                    )
                }
                // Validate PBKDF2 key envelope structure
                val parsedHeader = verifyJson.decodeFromString<VaultKeyHeader>(env.keyHeaderJson)
                if (parsedHeader.wrappedVmkCiphertextBase64.isBlank() ||
                    parsedHeader.wrappedVmkIvBase64.isBlank() ||
                    parsedHeader.saltBase64.isBlank()
                ) {
                    return RecoveryPackVerifyResult(
                        valid = false,
                        message = "校验失败：主密钥信封字段不完整",
                    )
                }
                val manifestBytes = Base64.getDecoder().decode(env.encryptedManifestBase64)
                if (manifestBytes.size < ChunkedAesGcmCrypto.HEADER_SIZE) {
                    return RecoveryPackVerifyResult(
                        valid = false,
                        message = "校验失败：加密索引段长度异常",
                    )
                }
                RecoveryPackVerifyResult(
                    valid = true,
                    createdAt = env.createdAt,
                    itemCount = env.itemCount,
                    folderCount = env.folderCount,
                    message = "恢复包完整有效（包含主密钥信封与 ${env.itemCount} 条云端索引、${env.folderCount} 个文件夹）",
                )
            }.getOrElse { err ->
                RecoveryPackVerifyResult(
                    valid = false,
                    message = "无法解析恢复包：${err.localizedMessage ?: "格式无效"}",
                )
            }
        }
    }
}
