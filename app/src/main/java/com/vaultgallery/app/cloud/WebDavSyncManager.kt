package com.vaultgallery.app.cloud

import com.vaultgallery.app.crypto.VaultKeyManager
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.data.VaultMediaDao
import com.vaultgallery.app.data.VaultMediaRepository
import com.vaultgallery.app.data.VaultPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class WebDavSyncState(
    val isSyncing: Boolean = false,
    val statusText: String = "",
    val progress: Float = 0f,
    val lastSummary: String? = null,
    val lastError: String? = null,
)

/**
 * Zero-knowledge incremental encrypted backup to any WebDAV / NAS server (Synology, fnOS, Alist, Jianguoyun).
 * Uploads ONLY AES-256-GCM encrypted `.vlt` media, `.thm` thumbs, and `vault_key_header.json`.
 */
class WebDavSyncManager(
    private val client: WebDavClient,
    private val preferences: VaultPreferences,
    private val keyManager: VaultKeyManager,
    private val dao: VaultMediaDao,
    private val repository: VaultMediaRepository,
) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow(WebDavSyncState())
    val state: StateFlow<WebDavSyncState> = _state.asStateFlow()

    suspend fun loadConfig(): WebDavConfig {
        val st = preferences.snapshot()
        return WebDavConfig(
            serverUrl = st.webdavServerUrl,
            username = st.webdavUsername,
            password = WebDavCryptoStore.decryptSecret(st.webdavEncryptedPassword),
            remoteFolder = st.webdavRemoteFolder.ifBlank { "VaultGallery" },
        )
    }

    suspend fun saveConfig(
        serverUrl: String,
        username: String,
        plainPassword: String,
        remoteFolder: String,
    ) {
        val encryptedPwd = if (plainPassword.isNotEmpty()) {
            WebDavCryptoStore.encryptSecret(plainPassword)
        } else {
            preferences.snapshot().webdavEncryptedPassword
        }
        preferences.saveWebDavConfig(
            serverUrl = serverUrl.trim(),
            username = username.trim(),
            encryptedPassword = encryptedPwd,
            remoteFolder = remoteFolder.trim().ifBlank { "VaultGallery" },
        )
    }

    suspend fun clearConfig() {
        preferences.clearWebDavConfig()
        _state.value = WebDavSyncState()
    }

    suspend fun testConnection(configOverride: WebDavConfig? = null): Result<String> {
        val cfg = configOverride ?: loadConfig()
        return client.testConnection(cfg)
    }

    /**
     * Incrementally backs up all encrypted `.vlt` media & `.thm` thumbnails + key header to WebDAV/NAS.
     * Skips remote files whose name and byte size already match.
     */
    suspend fun syncIncrementalBackup(): Result<String> = withContext(Dispatchers.IO) {
        if (!keyManager.session.isUnlocked.value || keyManager.session.vaultMode.value != VaultMode.REAL) {
            return@withContext Result.failure(IllegalStateException("仅在真库解锁状态下可执行 WebDAV 备份"))
        }
        if (mutex.isLocked) {
            return@withContext Result.failure(IllegalStateException("WebDAV 备份正在进行中"))
        }
        mutex.withLock {
            runCatching {
                val cfg = loadConfig()
                if (!cfg.isConfigured) throw IllegalStateException("请先配置 WebDAV / NAS 服务器地址")

                _state.value = WebDavSyncState(isSyncing = true, statusText = "正在连接 WebDAV 目录...", progress = 0.05f)
                client.ensureDirectory(cfg, "")
                client.ensureDirectory(cfg, "media")
                client.ensureDirectory(cfg, "thumbs")

                // 1. Upload vault_key_header.json so the backup is self-contained for disaster recovery
                val headerFile = keyManager.getKeyHeaderFile()
                if (headerFile.isFile) {
                    client.uploadFile(cfg, "vault_key_header.json", headerFile)
                }

                // 2. Inspect existing remote files to achieve fast incremental skip
                _state.value = WebDavSyncState(isSyncing = true, statusText = "正在比对云端密文清单...", progress = 0.12f)
                val remoteMedia = client.listDirectory(cfg, "media")
                val remoteThumbs = client.listDirectory(cfg, "thumbs")

                val localItems = dao.getAllActive()
                val total = localItems.size.coerceAtLeast(1)
                var uploadedMedia = 0
                var skippedMedia = 0
                var uploadedThumbs = 0

                localItems.forEachIndexed { idx, entity ->
                    val frac = 0.15f + (idx.toFloat() / total.toFloat()) * 0.80f
                    val mediaFile = repository.getEncryptedMediaFile(entity.id)
                    if (mediaFile.isFile) {
                        val remoteName = "${entity.id}.vlt"
                        val existing = remoteMedia[remoteName]
                        if (existing != null && existing.sizeBytes == mediaFile.length()) {
                            skippedMedia++
                        } else {
                            _state.value = WebDavSyncState(
                                isSyncing = true,
                                statusText = "加密上传 (${idx + 1}/$total)：${entity.originalName.take(18)}",
                                progress = frac,
                            )
                            client.uploadFile(cfg, "media/$remoteName", mediaFile)
                            uploadedMedia++
                        }
                    }

                    val thumbFile = repository.getEncryptedThumbFile(entity.id)
                    if (thumbFile.isFile) {
                        val thumbName = "${entity.id}.thm"
                        val existingThumb = remoteThumbs[thumbName]
                        if (existingThumb == null || existingThumb.sizeBytes != thumbFile.length()) {
                            client.uploadFile(cfg, "thumbs/$thumbName", thumbFile)
                            uploadedThumbs++
                        }
                    }
                }

                preferences.setWebDavLastSyncAt(System.currentTimeMillis())
                val summary = "WebDAV 加密同步完成：新增上传 $uploadedMedia 个密文、$uploadedThumbs 张封面，跳过已同步 $skippedMedia 个"
                _state.value = WebDavSyncState(
                    isSyncing = false,
                    statusText = "已完成",
                    progress = 1f,
                    lastSummary = summary,
                )
                summary
            }.onFailure { err ->
                _state.value = WebDavSyncState(
                    isSyncing = false,
                    lastError = err.localizedMessage ?: "WebDAV 同步失败",
                )
            }
        }
    }
}
