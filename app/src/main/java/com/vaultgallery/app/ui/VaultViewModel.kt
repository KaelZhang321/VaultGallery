package com.vaultgallery.app.ui

import android.app.PendingIntent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vaultgallery.app.AppContainer
import com.vaultgallery.app.ai.AiIndexProgressState
import com.vaultgallery.app.ai.AiModelPackState
import com.vaultgallery.app.ai.AiSemanticSearchHit
import com.vaultgallery.app.ai.DedupSensitivity
import com.vaultgallery.app.ai.LocalAiIndexWorker
import com.vaultgallery.app.ai.PerceptualHashEngine
import com.vaultgallery.app.ai.SimilarMediaGroup
import com.vaultgallery.app.cloud.BackupVerificationReport
import com.vaultgallery.app.cloud.DriveAuthResult
import com.vaultgallery.app.cloud.RecoveryPackVerifyResult
import com.vaultgallery.app.cloud.SyncProgressState
import com.vaultgallery.app.cloud.VaultSyncManager
import com.vaultgallery.app.cloud.WebDavConfig
import com.vaultgallery.app.cloud.WebDavSyncState
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.data.AiTagStatus
import com.vaultgallery.app.data.BatchTagMode
import com.vaultgallery.app.data.GalleryLayoutMode
import com.vaultgallery.app.data.LocalMediaMetaEntity
import com.vaultgallery.app.data.LocalPlaybackProgress
import com.vaultgallery.app.data.MediaAiTagEntity
import com.vaultgallery.app.data.MediaBookmarkEntity
import com.vaultgallery.app.data.MediaOrganizeUtils
import com.vaultgallery.app.data.MediaType
import com.vaultgallery.app.data.SealMediaFile
import com.vaultgallery.app.data.SealScanResult
import com.vaultgallery.app.data.SealTmpJunkSummary
import com.vaultgallery.app.data.SubtitleBgPreset
import com.vaultgallery.app.data.SubtitleColorPreset
import com.vaultgallery.app.data.SubtitleSizePreset
import com.vaultgallery.app.data.SyncStatus
import com.vaultgallery.app.data.ThemeMode
import com.vaultgallery.app.data.UnlockMethod
import com.vaultgallery.app.data.VaultFolderEntity
import com.vaultgallery.app.data.VaultMediaEntity
import com.vaultgallery.app.data.VaultSettingsState
import com.vaultgallery.app.download.DownloadQualityPreset
import com.vaultgallery.app.download.DownloadTaskState
import com.vaultgallery.app.download.DownloadTaskStatus
import com.vaultgallery.app.download.VideoPreviewInfo
import com.vaultgallery.app.download.WebViewCookieExtractor
import com.vaultgallery.app.media.VaultFfmpegTool
import com.vaultgallery.app.media.VideoCompressPreset
import com.vaultgallery.app.media.VideoFrameCapturer
import com.vaultgallery.app.transfer.LanTransferState
import com.vaultgallery.app.ui.screens.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class VaultGateState {
    NEEDS_SETUP,
    LOCKED,
    UNLOCKED,
}

enum class MediaFilter(val label: String) {
    ALL("全部"),
    VIDEO("视频"),
    PHOTO("照片"),
    SEAL_ONLY("Seal"),
    VAULT_ONLY("保险箱"),
    FAVORITE("喜欢"),
    UNFINISHED("未看完"),
    CLOUD_ONLY("仅云端"),
}

enum class MediaSortOrder(val label: String) {
    IMPORTED_DESC("最新导入"),
    DURATION_DESC("时长最长"),
    SIZE_DESC("体积最大"),
    NAME_ASC("名称 A-Z"),
}

enum class DurationFilter(val label: String) {
    ALL("不限时长"),
    UNDER_1M("< 1 分钟"),
    MIN_1_TO_10("1 - 10 分钟"),
    MIN_10_TO_30("10 - 30 分钟"),
    OVER_30M("30 分钟+"),
}

data class StorageBreakdownState(
    val isComputing: Boolean = true,
    val localEncryptedBytes: Long = 0L,
    val localEncryptedCount: Int = 0,
    val cloudOnlyBytes: Long = 0L,
    val cloudOnlyCount: Int = 0,
    val pendingPlaintextBytes: Long = 0L,
    val pendingPlaintextCount: Int = 0,
    val remoteCacheBytes: Long = 0L,
    val tmpJunkBytes: Long = 0L,
    val tmpJunkCount: Int = 0,
    val trashedBytes: Long = 0L,
    val trashedCount: Int = 0,
    val verifiedReclaimableBytes: Long = 0L,
    val verifiedReclaimableCount: Int = 0,
    val unverifiedSyncedCount: Int = 0,
) {
    val totalManagedBytes: Long
        get() = localEncryptedBytes + pendingPlaintextBytes + remoteCacheBytes + tmpJunkBytes
}

data class TaskCenterSummary(
    val activeCount: Int = 0,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
) {
    val hasAttention: Boolean get() = activeCount > 0 || pendingCount > 0 || failedCount > 0
}

enum class FeedSourceFilter(val label: String) {
    ALL("全部"),
    SEAL("Seal"),
    VAULT("保险箱"),
    FAVORITES("喜欢"),
    UNFINISHED("未看完"),
}

data class UnifiedLibraryItem(
    val key: String,
    val title: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val durationMs: Long,
    val timestamp: Long,
    val isFavorite: Boolean,
    val isEncryptedVault: Boolean,
    val sourceLabel: String,
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val vaultEntity: VaultMediaEntity? = null,
    val sealFile: SealMediaFile? = null,
)

data class UnifiedVideoItem(
    val key: String,
    val title: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val lastModified: Long,
    val isFavorite: Boolean,
    val isEncryptedVault: Boolean,
    val sourceLabel: String,
    val vaultEntity: VaultMediaEntity? = null,
    val sealFile: SealMediaFile? = null,
)

enum class DriveAuthAction {
    CONNECT_AND_SYNC,
    RESTORE_LOOKUP,
    VERIFY_BACKUP,
}

data class ImportProgress(
    val isImporting: Boolean = false,
    val current: Int = 0,
    val total: Int = 0,
)

data class CloudRestoreUiState(
    val isChecking: Boolean = false,
    val cloudHeaderJson: String? = null,
    val pendingAccessToken: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

sealed interface VaultUiEvent {
    data class ShowMessage(val text: String) : VaultUiEvent
    data class LaunchDriveConsent(val pendingIntent: PendingIntent, val action: DriveAuthAction) : VaultUiEvent
    data class AskDeleteOriginalUris(val uris: List<Uri>) : VaultUiEvent
}

@OptIn(FlowPreview::class)
class VaultViewModel(val container: AppContainer) : ViewModel() {

    private val _isInitialized = MutableStateFlow(container.keyManager.isVaultInitialized())
    val gateState: StateFlow<VaultGateState> = combine(
        _isInitialized,
        container.session.isUnlocked,
    ) { initialized, unlocked ->
        when {
            !initialized -> VaultGateState.NEEDS_SETUP
            unlocked -> VaultGateState.UNLOCKED
            else -> VaultGateState.LOCKED
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        if (container.keyManager.isVaultInitialized()) VaultGateState.LOCKED else VaultGateState.NEEDS_SETUP,
    )

    val allMedia: StateFlow<List<VaultMediaEntity>> = container.repository.observeActiveMedia()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trashedMedia: StateFlow<List<VaultMediaEntity>> = container.repository.observeTrashedMedia()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allBookmarks: StateFlow<List<MediaBookmarkEntity>> = container.repository.observeAllBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<VaultFolderEntity>> = container.repository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Perceptual Hash Deduplication state (strictly isolated in Decoy mode)
    private val _dedupSensitivity = MutableStateFlow(DedupSensitivity.STANDARD)
    val dedupSensitivity: StateFlow<DedupSensitivity> = _dedupSensitivity.asStateFlow()

    private val _duplicateGroups = MutableStateFlow<List<SimilarMediaGroup>>(emptyList())
    val duplicateGroups: StateFlow<List<SimilarMediaGroup>> = _duplicateGroups.asStateFlow()

    private val _isScanningDuplicates = MutableStateFlow(false)
    val isScanningDuplicates: StateFlow<Boolean> = _isScanningDuplicates.asStateFlow()

    private val _dedupProgress = MutableStateFlow(0 to 0)
    val dedupProgress: StateFlow<Pair<Int, Int>> = _dedupProgress.asStateFlow()

    // Offline Local AI state (strictly isolated in Decoy mode)
    val aiIndexProgress: StateFlow<AiIndexProgressState> = container.localAiEngine.indexProgress
    val aiModelPackState: StateFlow<AiModelPackState> = container.localAiEngine.modelPackState
    val webDavSyncState: StateFlow<WebDavSyncState> = container.webDavSyncManager.state
    val lanTransferState: StateFlow<LanTransferState> = container.lanTransferServer.state

    val aiIndexedCount: StateFlow<Int> = container.database.mediaAiEmbeddingDao()
        .observeIndexedMediaCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val aiSuggestedTags: StateFlow<List<MediaAiTagEntity>> = container.database.mediaAiTagDao()
        .observeSuggestedTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val aiActiveTags: StateFlow<List<MediaAiTagEntity>> = container.database.mediaAiTagDao()
        .observeActiveTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _filter = MutableStateFlow(MediaFilter.ALL)
    val filter: StateFlow<MediaFilter> = _filter.asStateFlow()

    private val _sortOrder = MutableStateFlow(MediaSortOrder.IMPORTED_DESC)
    val sortOrder: StateFlow<MediaSortOrder> = _sortOrder.asStateFlow()

    private val _durationFilter = MutableStateFlow(DurationFilter.ALL)
    val durationFilter: StateFlow<DurationFilter> = _durationFilter.asStateFlow()

    private val _selectedFolderId = MutableStateFlow<String?>(null)
    val selectedFolderId: StateFlow<String?> = _selectedFolderId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val continueWatchingItems: StateFlow<List<VaultMediaEntity>> = allMedia.combine(_searchQuery) { list, _ ->
        list.filter { it.mediaType == MediaType.VIDEO && it.lastPositionMs > 2_000L }
            .sortedByDescending { if (it.lastPlayedAt > 0L) it.lastPlayedAt else it.importedAt }
            .take(5)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredMedia: StateFlow<List<VaultMediaEntity>> = combine(
        allMedia,
        _filter,
        _sortOrder,
        _selectedFolderId,
        _searchQuery,
    ) { list, f, sort, folderId, query ->
        val folderFiltered = if (folderId == null) list else list.filter { it.folderId == folderId }
        val trimmedQuery = query.trim()
        val queryFiltered = if (trimmedQuery.isEmpty()) {
            folderFiltered
        } else {
            folderFiltered.filter {
                it.originalName.contains(trimmedQuery, ignoreCase = true) ||
                    it.tags.contains(trimmedQuery, ignoreCase = true)
            }
        }
        val categoryFiltered = when (f) {
            MediaFilter.ALL -> queryFiltered
            MediaFilter.VIDEO -> queryFiltered.filter { it.mediaType == MediaType.VIDEO }
            MediaFilter.PHOTO -> queryFiltered.filter { it.mediaType == MediaType.PHOTO }
            MediaFilter.SEAL_ONLY -> emptyList()
            MediaFilter.VAULT_ONLY -> queryFiltered
            MediaFilter.FAVORITE -> queryFiltered.filter { it.isFavorite }
            MediaFilter.UNFINISHED -> queryFiltered.filter {
                it.mediaType == MediaType.VIDEO && it.lastPositionMs > 2_000L
            }
            MediaFilter.CLOUD_ONLY -> queryFiltered.filter { it.syncStatus == SyncStatus.CLOUD_ONLY }
        }
        when (sort) {
            MediaSortOrder.IMPORTED_DESC -> categoryFiltered.sortedByDescending { it.importedAt }
            MediaSortOrder.DURATION_DESC -> categoryFiltered.sortedByDescending { it.durationMs }
            MediaSortOrder.SIZE_DESC -> categoryFiltered.sortedByDescending { it.sizeBytes }
            MediaSortOrder.NAME_ASC -> categoryFiltered.sortedBy { it.originalName.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val settings: StateFlow<VaultSettingsState> = container.preferences.settingsFlow
        .onEach { _settingsLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, VaultSettingsState())

    val localPlaybackProgress: StateFlow<Map<String, LocalPlaybackProgress>> =
        container.preferences.localPlaybackProgressFlow
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val syncState: StateFlow<SyncProgressState> = container.syncManager.syncState

    val vaultMode: StateFlow<VaultMode> = container.session.vaultMode

    // Built-in Seal/yt-dlp Downloader state (isolated in Decoy mode)
    val downloadTasks: StateFlow<List<DownloadTaskState>> = combine(
        container.downloadManager.tasks,
        vaultMode,
    ) { list, mode ->
        if (mode == VaultMode.DECOY) emptyList() else list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ytDlpVersion: StateFlow<String?> = container.downloadManager.ytDlpVersion
    val isUpdatingYtDlp: StateFlow<Boolean> = container.downloadManager.isUpdatingEngine

    private val _videoPreview = MutableStateFlow<VideoPreviewInfo?>(null)
    val videoPreview: StateFlow<VideoPreviewInfo?> = _videoPreview.asStateFlow()

    private val _isFetchingPreview = MutableStateFlow(false)
    val isFetchingPreview: StateFlow<Boolean> = _isFetchingPreview.asStateFlow()

    private val _previewError = MutableStateFlow<String?>(null)
    val previewError: StateFlow<String?> = _previewError.asStateFlow()

    private val _sealTmpJunkSummary = MutableStateFlow(SealTmpJunkSummary())
    val sealTmpJunkSummary: StateFlow<SealTmpJunkSummary> = _sealTmpJunkSummary.asStateFlow()

    private val _localMediaMetaMap = MutableStateFlow<Map<String, LocalMediaMetaEntity>>(emptyMap())
    private var metadataIndexJob: Job? = null
    private val pendingPositionSaveJobs = mutableMapOf<String, Job>()

    private val _biometricEnabled = MutableStateFlow(container.keyManager.isBiometricEnabled())
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _decoyConfigured = MutableStateFlow(container.keyManager.isDecoyConfigured())
    val decoyConfigured: StateFlow<Boolean> = _decoyConfigured.asStateFlow()

    private val _importProgress = MutableStateFlow(ImportProgress())
    val importProgress: StateFlow<ImportProgress> = _importProgress.asStateFlow()

    private val _isBusyAuth = MutableStateFlow(false)
    val isBusyAuth: StateFlow<Boolean> = _isBusyAuth.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _restoreState = MutableStateFlow(CloudRestoreUiState())
    val restoreState: StateFlow<CloudRestoreUiState> = _restoreState.asStateFlow()

    private val _reclaimableLocalBytes = MutableStateFlow(0L)
    val reclaimableLocalBytes: StateFlow<Long> = _reclaimableLocalBytes.asStateFlow()

    private val _remoteCacheBytes = MutableStateFlow(0L)
    val remoteCacheBytes: StateFlow<Long> = _remoteCacheBytes.asStateFlow()

    private val _storageBreakdown = MutableStateFlow(StorageBreakdownState(isComputing = true))
    val storageBreakdown: StateFlow<StorageBreakdownState> = _storageBreakdown.asStateFlow()

    private val _lastBackupReport = MutableStateFlow<BackupVerificationReport?>(null)
    val lastBackupReport: StateFlow<BackupVerificationReport?> = _lastBackupReport.asStateFlow()

    private val _isVerifyingBackup = MutableStateFlow(false)
    val isVerifyingBackup: StateFlow<Boolean> = _isVerifyingBackup.asStateFlow()

    private val _backupActivityLog = MutableStateFlow<List<String>>(emptyList())
    val backupActivityLog: StateFlow<List<String>> = _backupActivityLog.asStateFlow()

    private val _libraryInitialized = MutableStateFlow(false)
    val libraryInitialized: StateFlow<Boolean> = _libraryInitialized.asStateFlow()

    // Seal hidden folder scanner state (enriched asynchronously with cached duration/resolution)
    private val _rawSealScanResult = MutableStateFlow<SealScanResult?>(null)
    val sealScanResult: StateFlow<SealScanResult?> = combine(
        _rawSealScanResult,
        settings,
        vaultMode,
        _localMediaMetaMap,
    ) { raw, st, mode, metaMap ->
        if (mode == VaultMode.DECOY) return@combine null
        raw?.copy(
            items = raw.items.map { item ->
                val cached = metaMap[item.path]
                val validCache = cached != null && cached.sizeBytes == item.sizeBytes && cached.lastModified == item.lastModified
                item.copy(
                    isFavorite = item.path in st.favoriteSealPaths,
                    durationMs = if (validCache && cached!!.durationMs > 0L) cached.durationMs else item.durationMs,
                    width = if (validCache && cached!!.width > 0) cached.width else item.width,
                    height = if (validCache && cached!!.height > 0) cached.height else item.height,
                )
            }
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _isScanningSeal = MutableStateFlow(false)
    val isScanningSeal: StateFlow<Boolean> = _isScanningSeal.asStateFlow()

    // Unified Library (Tab 1) + TikTok Feed (Tab 2) + Unified Favorites (Tab 3)
    private val _feedSourceFilter = MutableStateFlow(FeedSourceFilter.ALL)
    val feedSourceFilter: StateFlow<FeedSourceFilter> = _feedSourceFilter.asStateFlow()

    private val _pendingFeedStartKey = MutableStateFlow<String?>(null)
    val pendingFeedStartKey: StateFlow<String?> = _pendingFeedStartKey.asStateFlow()

    private val _customFeedKeys = MutableStateFlow<List<String>?>(null)
    private val _customFeedLabel = MutableStateFlow<String?>(null)
    val customFeedLabel: StateFlow<String?> = _customFeedLabel.asStateFlow()

    val allUnifiedLibraryItems: StateFlow<List<UnifiedLibraryItem>> = combine(
        allMedia,
        sealScanResult,
        localPlaybackProgress,
        vaultMode,
    ) { vaultList, sealRes, localProgress, mode ->
        val vaultItems = vaultList.map { entity ->
            UnifiedLibraryItem(
                key = "vault:${entity.id}",
                title = entity.originalName,
                mediaType = entity.mediaType,
                sizeBytes = entity.sizeBytes,
                durationMs = entity.durationMs,
                timestamp = entity.importedAt,
                isFavorite = entity.isFavorite,
                isEncryptedVault = true,
                sourceLabel = if (entity.syncStatus == SyncStatus.CLOUD_ONLY) "云端流播" else "加密保险箱",
                lastPositionMs = entity.lastPositionMs,
                lastPlayedAt = entity.lastPlayedAt,
                vaultEntity = entity,
            )
        }

        val sealItems = if (mode == VaultMode.DECOY) {
            emptyList()
        } else {
            // Exclude Seal files already imported into Vault so unified library & feed never show duplicates
            sealRes?.items.orEmpty()
                .filter { !it.alreadyInVault }
                .map { sf ->
                    val prog = localProgress[sf.path]
                    UnifiedLibraryItem(
                        key = "seal:${sf.path}",
                        title = sf.name,
                        mediaType = sf.mediaType,
                        sizeBytes = sf.sizeBytes,
                        durationMs = if (sf.durationMs > 0L) sf.durationMs else (prog?.durationMs ?: 0L),
                        timestamp = sf.lastModified,
                        isFavorite = sf.isFavorite,
                        isEncryptedVault = false,
                        sourceLabel = sf.sourceBucket,
                        lastPositionMs = prog?.positionMs ?: 0L,
                        lastPlayedAt = prog?.lastPlayedAt ?: 0L,
                        sealFile = sf,
                    )
                }
        }

        (vaultItems + sealItems).sortedByDescending { it.timestamp }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unifiedContinueWatching: StateFlow<List<UnifiedLibraryItem>> = allUnifiedLibraryItems
        .combine(_searchQuery) { list, _ ->
            list.filter { it.mediaType == MediaType.VIDEO && it.lastPositionMs > 2_000L }
                .sortedByDescending { if (it.lastPlayedAt > 0L) it.lastPlayedAt else it.timestamp }
                .take(6)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredLibraryItems: StateFlow<List<UnifiedLibraryItem>> = combine(
        combine(
            allUnifiedLibraryItems,
            _filter,
            _sortOrder,
            _selectedFolderId,
            _searchQuery,
        ) { list, f, sort, folderId, query ->
            val folderFiltered = if (folderId == null) {
                list
            } else {
                list.filter { it.vaultEntity?.folderId == folderId }
            }
            val trimmedQuery = query.trim()
            val queryFiltered = if (trimmedQuery.isEmpty()) {
                folderFiltered
            } else {
                folderFiltered.filter { item ->
                    item.title.contains(trimmedQuery, ignoreCase = true) ||
                        item.sourceLabel.contains(trimmedQuery, ignoreCase = true) ||
                        (item.vaultEntity?.tags?.contains(trimmedQuery, ignoreCase = true) == true)
                }
            }
            val categoryFiltered = when (f) {
                MediaFilter.ALL -> queryFiltered
                MediaFilter.VIDEO -> queryFiltered.filter { it.mediaType == MediaType.VIDEO }
                MediaFilter.PHOTO -> queryFiltered.filter { it.mediaType == MediaType.PHOTO }
                MediaFilter.SEAL_ONLY -> queryFiltered.filter { !it.isEncryptedVault }
                MediaFilter.VAULT_ONLY -> queryFiltered.filter { it.isEncryptedVault }
                MediaFilter.FAVORITE -> queryFiltered.filter { it.isFavorite }
                MediaFilter.UNFINISHED -> queryFiltered.filter {
                    it.mediaType == MediaType.VIDEO && it.lastPositionMs > 2_000L
                }
                MediaFilter.CLOUD_ONLY -> queryFiltered.filter { it.vaultEntity?.syncStatus == SyncStatus.CLOUD_ONLY }
            }
            Triple(categoryFiltered, sort, Unit)
        },
        _durationFilter,
    ) { (categoryFiltered, sort, _), durFilter ->
        val durationFiltered = when (durFilter) {
            DurationFilter.ALL -> categoryFiltered
            DurationFilter.UNDER_1M -> categoryFiltered.filter { it.mediaType == MediaType.VIDEO && it.durationMs in 1L..59_999L }
            DurationFilter.MIN_1_TO_10 -> categoryFiltered.filter { it.mediaType == MediaType.VIDEO && it.durationMs in 60_000L..599_999L }
            DurationFilter.MIN_10_TO_30 -> categoryFiltered.filter { it.mediaType == MediaType.VIDEO && it.durationMs in 600_000L..1_799_999L }
            DurationFilter.OVER_30M -> categoryFiltered.filter { it.mediaType == MediaType.VIDEO && it.durationMs >= 1_800_000L }
        }
        when (sort) {
            MediaSortOrder.IMPORTED_DESC -> durationFiltered.sortedByDescending { it.timestamp }
            MediaSortOrder.DURATION_DESC -> durationFiltered.sortedByDescending { it.durationMs }
            MediaSortOrder.SIZE_DESC -> durationFiltered.sortedByDescending { it.sizeBytes }
            MediaSortOrder.NAME_ASC -> durationFiltered.sortedBy { it.title.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val taskCenterSummary: StateFlow<TaskCenterSummary> = combine(
        downloadTasks,
        importProgress,
        syncState,
        _isScanningSeal,
        settings,
    ) { dlTasks, imp, sync, scanning, st ->
        val activeDl = dlTasks.count { it.status.isActive }
        val failedDl = dlTasks.count { it.status == DownloadTaskStatus.FAILED }
        val pendingEncryptCount = dlTasks.count {
            it.status == DownloadTaskStatus.COMPLETED && it.autoEncrypt && !it.encryptedIntoVault
        } + st.pendingAutoEncryptPaths.size
        val activeOps = activeDl +
            (if (imp.isImporting) 1 else 0) +
            (if (sync.isSyncing) 1 else 0) +
            (if (scanning) 1 else 0)
        val failedOps = failedDl + (if (!sync.lastError.isNullOrBlank()) 1 else 0)
        TaskCenterSummary(
            activeCount = activeOps,
            pendingCount = pendingEncryptCount,
            failedCount = failedOps,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskCenterSummary())

    // Derived directly from allUnifiedLibraryItems so Tab 1 video count === Tab 2 feed video count!
    val allUnifiedVideos: StateFlow<List<UnifiedVideoItem>> = combine(
        allUnifiedLibraryItems,
        vaultMode,
    ) { items, _ ->
        items.filter { it.mediaType == MediaType.VIDEO }.map { item ->
            UnifiedVideoItem(
                key = item.key,
                title = item.title,
                sizeBytes = item.sizeBytes,
                durationMs = item.durationMs,
                lastModified = item.timestamp,
                isFavorite = item.isFavorite,
                isEncryptedVault = item.isEncryptedVault,
                sourceLabel = item.sourceLabel,
                vaultEntity = item.vaultEntity,
                sealFile = item.sealFile,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val feedVideos: StateFlow<List<UnifiedVideoItem>> = combine(
        allUnifiedVideos,
        _feedSourceFilter,
        vaultMode,
        _customFeedKeys,
    ) { allVids, sourceFilter, mode, customKeys ->
        if (!customKeys.isNullOrEmpty() && mode == VaultMode.REAL) {
            val map = allVids.associateBy { it.key }
            val matched = customKeys.mapNotNull { map[it] }
            if (matched.isNotEmpty()) return@combine matched
        }
        val effectiveFilter = if (mode == VaultMode.DECOY && sourceFilter == FeedSourceFilter.SEAL) {
            FeedSourceFilter.ALL
        } else {
            sourceFilter
        }
        when (effectiveFilter) {
            FeedSourceFilter.ALL -> allVids
            FeedSourceFilter.SEAL -> allVids.filter { !it.isEncryptedVault }
            FeedSourceFilter.VAULT -> allVids.filter { it.isEncryptedVault }
            FeedSourceFilter.FAVORITES -> allVids.filter { it.isFavorite }
            FeedSourceFilter.UNFINISHED -> {
                val progressMap = localPlaybackProgress.value
                allVids.filter { vid ->
                    val pos = vid.vaultEntity?.lastPositionMs ?: progressMap[vid.sealFile?.path]?.positionMs ?: 0L
                    val dur = vid.durationMs
                    pos > 2_000L && (dur <= 0L || pos < (dur * 0.95).toLong())
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteVideos: StateFlow<List<UnifiedVideoItem>> = allUnifiedVideos.combine(vaultMode) { vids, _ ->
        vids.filter { it.isFavorite }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _events = MutableSharedFlow<VaultUiEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    init {
        // Keep encrypted LRU cache budget synchronized only when the cache limit preference actually changes
        viewModelScope.launch {
            settings
                .map { it.remoteCacheLimitMb }
                .distinctUntilChanged()
                .collect { limitMb ->
                    container.encryptedChunkCache.maxCacheBytes = limitMb.toLong() * 1024L * 1024L
                }
        }
        // Recompute real storage & reclaimable stats with debounce and scoped dependencies
        // so unrelated preference toggles (theme, layout, speed) never trigger disk directory walks
        viewModelScope.launch {
            combine(
                allMedia,
                sealScanResult,
                settings.map { it.verifiedDriveFileIds }.distinctUntilChanged(),
                _sealTmpJunkSummary,
            ) { media, seal, verifiedIds, junk ->
                _libraryInitialized.value = true
                Quad(media.size, seal?.items?.size ?: -1, verifiedIds.size, junk.totalBytes)
            }
                .debounce(350L)
                .collect {
                    if (gateState.value == VaultGateState.UNLOCKED) {
                        refreshStorageBreakdown()
                    }
                }
        }
        // Load cached local video duration/resolution metadata immediately on IO thread
        viewModelScope.launch(Dispatchers.IO) {
            val cached = runCatching { container.database.localMediaMetaDao().getAll() }.getOrDefault(emptyList())
            _localMediaMetaMap.value = cached.associateBy { it.path }
        }
        // Auto-scan Seal directories & auto-import any background-downloaded files immediately upon real vault unlock
        viewModelScope.launch {
            combine(gateState, vaultMode) { gate, mode -> gate to mode }
                .distinctUntilChanged()
                .collect { (gate, mode) ->
                    if (gate == VaultGateState.UNLOCKED && mode == VaultMode.REAL) {
                        launch(Dispatchers.IO) { container.repository.purgeExpiredTrash(30) }
                        drainPendingBackgroundDownloadsIntoVault()
                        refreshSealFolder()
                        refreshSealTmpJunk()
                        refreshRemoteCacheSize()
                        LocalAiIndexWorker.enqueueIfAllowed(container.appContext, settings.value.aiIndexOnlyCharging)
                    } else if (gate == VaultGateState.UNLOCKED && mode == VaultMode.DECOY) {
                        launch(Dispatchers.IO) { container.repository.purgeExpiredTrash(30) }
                        metadataIndexJob?.cancel()
                        _rawSealScanResult.value = null
                        _sealTmpJunkSummary.value = SealTmpJunkSummary()
                        _duplicateGroups.value = emptyList()
                    } else {
                        metadataIndexJob?.cancel()
                        _rawSealScanResult.value = null
                        _sealTmpJunkSummary.value = SealTmpJunkSummary()
                        _duplicateGroups.value = emptyList()
                    }
                }
        }
        // Automatically refresh unified library whenever any built-in Seal download completes
        viewModelScope.launch {
            container.downloadManager.completionEvents.collect { evt ->
                if (vaultMode.value == VaultMode.REAL) {
                    refreshSealFolder()
                    val msg = if (evt.encryptedIntoVault) {
                        "下载完成并已加密入库：${evt.title.take(26)}"
                    } else {
                        "下载完成，已加入影库：${evt.title.take(26)}"
                    }
                    _events.emit(VaultUiEvent.ShowMessage(msg))
                }
            }
        }
    }

    fun setFilter(newFilter: MediaFilter) {
        _filter.value = newFilter
    }

    fun setSortOrder(order: MediaSortOrder) {
        _sortOrder.value = order
    }

    fun setDurationFilter(duration: DurationFilter) {
        _durationFilter.value = duration
    }

    fun selectFolder(folderId: String?) {
        _selectedFolderId.value = folderId
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun addRecentSearch(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch { container.preferences.addRecentSearchQuery(query) }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch { container.preferences.removeRecentSearchQuery(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { container.preferences.clearRecentSearchQueries() }
    }

    fun setUnifiedFavorite(item: UnifiedVideoItem, favorite: Boolean) {
        viewModelScope.launch {
            val vault = item.vaultEntity
            val seal = item.sealFile
            when {
                vault != null -> container.repository.setFavorite(listOf(vault.id), favorite)
                seal != null -> {
                    val isFavNow = seal.path in settings.value.favoriteSealPaths
                    if (favorite != isFavNow) {
                        container.preferences.toggleFavoriteSealPath(seal.path)
                    }
                }
            }
        }
    }

    fun refreshStorageBreakdown() {
        viewModelScope.launch(Dispatchers.IO) {
            val media = allMedia.value
            val st = settings.value
            val sealItems = sealScanResult.value?.items.orEmpty().filter { !it.alreadyInVault }
            val junk = _sealTmpJunkSummary.value

            val localEncBytes = container.repository.computeLocalEncryptedMediaBytes()
            val localEncCount = media.count { it.syncStatus != SyncStatus.CLOUD_ONLY }
            val cloudOnlyItems = media.filter { it.syncStatus == SyncStatus.CLOUD_ONLY }
            val cloudOnlyBytes = cloudOnlyItems.sumOf { it.sizeBytes }
            val pendingPlaintextBytes = sealItems.sumOf { it.sizeBytes }
            val cacheBytes = container.encryptedChunkCache.getTotalSizeBytes()
            val trashedBytes = container.repository.computeTrashedLocalBytes()
            val trashedCount = trashedMedia.value.size
            val (verifiedCount, verifiedBytes) = container.repository
                .estimateVerifiedReclaimableLocalStats(st.verifiedDriveFileIds)
            val syncedLocalAll = media.count {
                it.syncStatus == SyncStatus.SYNCED && !it.driveMediaFileId.isNullOrBlank()
            }
            val unverifiedSynced = (syncedLocalAll - verifiedCount).coerceAtLeast(0)

            _reclaimableLocalBytes.value = container.repository.estimateReclaimableLocalBytes()
            _remoteCacheBytes.value = cacheBytes
            _storageBreakdown.value = StorageBreakdownState(
                isComputing = false,
                localEncryptedBytes = localEncBytes,
                localEncryptedCount = localEncCount,
                cloudOnlyBytes = cloudOnlyBytes,
                cloudOnlyCount = cloudOnlyItems.size,
                pendingPlaintextBytes = pendingPlaintextBytes,
                pendingPlaintextCount = sealItems.size,
                remoteCacheBytes = cacheBytes,
                tmpJunkBytes = junk.totalBytes,
                tmpJunkCount = junk.fileCount,
                trashedBytes = trashedBytes,
                trashedCount = trashedCount,
                verifiedReclaimableBytes = verifiedBytes,
                verifiedReclaimableCount = verifiedCount,
                unverifiedSyncedCount = unverifiedSynced,
            )
        }
    }

    fun safeClearCaches() {
        viewModelScope.launch {
            val hasActiveDownloads = downloadTasks.value.any { it.status.isActive }
            var freedBytes = 0L
            withContext(Dispatchers.IO) {
                freedBytes += container.encryptedChunkCache.getTotalSizeBytes()
                container.encryptedChunkCache.clearAll()
            }
            if (!hasActiveDownloads && vaultMode.value == VaultMode.REAL) {
                val cleaned = container.sealRepository.cleanTmpJunk(settings.value.sealDirectoryPath)
                freedBytes += cleaned.totalBytes
                _sealTmpJunkSummary.value = container.sealRepository.scanTmpJunk(settings.value.sealDirectoryPath)
            }
            refreshStorageBreakdown()
            val suffix = if (hasActiveDownloads) "（进行中的下载临时文件已保护跳过）" else ""
            _events.emit(VaultUiEvent.ShowMessage("已安全清理 ${formatFileSize(freedBytes)} 缓存$suffix"))
        }
    }

    fun resetPlaybackPosition(id: String) {
        pendingPositionSaveJobs.remove("vault:$id")?.cancel()
        viewModelScope.launch {
            container.repository.savePlaybackPosition(id, 0L, 0L)
        }
    }

    fun resetUnifiedPlaybackPosition(item: UnifiedLibraryItem) {
        val vault = item.vaultEntity
        val seal = item.sealFile
        when {
            vault != null -> pendingPositionSaveJobs.remove("vault:${vault.id}")?.cancel()
            seal != null -> pendingPositionSaveJobs.remove("seal:${seal.path}")?.cancel()
        }
        viewModelScope.launch {
            when {
                vault != null -> container.repository.savePlaybackPosition(vault.id, 0L, 0L)
                seal != null -> container.preferences.saveLocalPlaybackProgress(seal.path, 0L, 0L)
            }
        }
    }

    fun saveSealPlaybackPosition(path: String, positionMs: Long, durationMs: Long) {
        val jobKey = "seal:$path"
        pendingPositionSaveJobs.remove(jobKey)?.cancel()
        pendingPositionSaveJobs[jobKey] = viewModelScope.launch {
            kotlinx.coroutines.delay(220L)
            container.preferences.saveLocalPlaybackProgress(path, positionMs, durationMs)
            pendingPositionSaveJobs.remove(jobKey)
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun refreshBiometricStatus() {
        _biometricEnabled.value = container.keyManager.isBiometricEnabled()
    }

    fun refreshRemoteCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            _remoteCacheBytes.value = container.encryptedChunkCache.getTotalSizeBytes()
        }
    }

    fun clearRemoteCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.encryptedChunkCache.clearAll()
            }
            refreshRemoteCacheSize()
            _events.emit(VaultUiEvent.ShowMessage("已清空云端密文流播缓存"))
        }
    }

    fun createNewVault(password: String) {
        if (password.length < 6) {
            _authError.value = "主密码至少需要 6 位字符"
            return
        }
        viewModelScope.launch {
            _isBusyAuth.value = true
            _authError.value = null
            val chars = password.toCharArray()
            try {
                container.keyManager.createNewVault(chars)
                _isInitialized.value = true
                _events.emit(VaultUiEvent.ShowMessage("保险箱已创建并解锁"))
            } catch (e: Exception) {
                _authError.value = e.localizedMessage ?: "创建保险箱失败"
            } finally {
                chars.fill('\u0000')
                _isBusyAuth.value = false
            }
        }
    }

    fun unlockWithPassword(password: String) {
        if (password.isEmpty()) {
            _authError.value = "请输入主密码"
            return
        }
        viewModelScope.launch {
            _isBusyAuth.value = true
            _authError.value = null
            val chars = password.toCharArray()
            try {
                val mode = container.keyManager.unlockWithPassword(chars)
                if (mode == VaultMode.LOCKED) {
                    _authError.value = "密码不正确"
                } else {
                    if (mode == VaultMode.REAL) {
                        container.preferences.setLastUnlockMethod(UnlockMethod.PASSWORD)
                    }
                    refreshBiometricStatus()
                    _decoyConfigured.value = container.keyManager.isDecoyConfigured()
                }
            } finally {
                chars.fill('\u0000')
                _isBusyAuth.value = false
            }
        }
    }

    fun configureDecoyPassword(decoyPwd: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val chars = decoyPwd.toCharArray()
            try {
                val err = container.keyManager.configureDecoyPassword(chars)
                if (err == null) {
                    _decoyConfigured.value = true
                    onResult(true, "伪装密码已启用（锁屏输入此密码将进入独立伪装保险箱）")
                } else {
                    onResult(false, err)
                }
            } finally {
                chars.fill('\u0000')
            }
        }
    }

    fun disableDecoyVault() {
        viewModelScope.launch {
            container.repository.clearDecoyDatabase()
            container.keyManager.disableDecoyVault()
            _decoyConfigured.value = false
            _events.emit(VaultUiEvent.ShowMessage("已关闭并清空伪装保险箱"))
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { container.preferences.setThemeMode(mode) }
    }

    fun cycleLayoutMode() {
        viewModelScope.launch {
            val entries = GalleryLayoutMode.entries
            val current = settings.value.layoutMode
            val next = entries[(entries.indexOf(current) + 1) % entries.size]
            container.preferences.setLayoutMode(next)
        }
    }

    fun setPanicShakeEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setPanicShakeEnabled(enabled) }
    }

    fun setPanicFlipFaceDownEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setPanicFlipFaceDownEnabled(enabled) }
    }

    fun lockVault() {
        container.lockVaultAndClearMemory()
    }

    // --- Folder & Organization Actions ---

    fun createFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            runCatching { container.repository.createFolder(name) }
                .onSuccess {
                    _events.emit(VaultUiEvent.ShowMessage("已创建文件夹「${it.name}」"))
                }
                .onFailure {
                    _events.emit(VaultUiEvent.ShowMessage(it.localizedMessage ?: "创建失败"))
                }
        }
    }

    fun deleteFolder(folder: VaultFolderEntity) {
        viewModelScope.launch {
            if (_selectedFolderId.value == folder.id) {
                _selectedFolderId.value = null
            }
            container.repository.deleteFolder(folder.id)
            _events.emit(VaultUiEvent.ShowMessage("已删除文件夹「${folder.name}」（文件已移回根目录）"))
        }
    }

    fun moveItemsToFolder(items: List<VaultMediaEntity>, folderId: String?) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            container.repository.moveToFolder(items.map { it.id }, folderId)
            _events.emit(VaultUiEvent.ShowMessage("已移动 ${items.size} 项"))
        }
    }

    fun toggleFavorite(item: VaultMediaEntity) {
        viewModelScope.launch {
            container.repository.setFavorite(listOf(item.id), !item.isFavorite)
        }
    }

    fun setFavoriteBatch(items: List<VaultMediaEntity>, favorite: Boolean) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            container.repository.setFavorite(items.map { it.id }, favorite)
            _events.emit(VaultUiEvent.ShowMessage(if (favorite) "已收藏 ${items.size} 项" else "已取消收藏"))
        }
    }

    fun updateTagsBatch(items: List<VaultMediaEntity>, tags: String) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            items.forEach { container.repository.updateTags(it.id, tags) }
            _events.emit(VaultUiEvent.ShowMessage("已更新 ${items.size} 项标签"))
            container.syncManager.enqueueAutoBackupIfEnabled()
        }
    }

    fun savePlaybackPosition(id: String, positionMs: Long, durationMs: Long) {
        val jobKey = "vault:$id"
        pendingPositionSaveJobs.remove(jobKey)?.cancel()
        pendingPositionSaveJobs[jobKey] = viewModelScope.launch {
            kotlinx.coroutines.delay(220L)
            container.repository.savePlaybackPosition(id, positionMs, durationMs)
            pendingPositionSaveJobs.remove(jobKey)
        }
    }

    fun captureEncryptedVideoFrame(item: VaultMediaEntity, positionMs: Long) {
        viewModelScope.launch {
            val file = container.repository.getEncryptedMediaFile(item.id)
            if (!file.exists()) {
                _events.emit(VaultUiEvent.ShowMessage("仅支持对本地已下载密文视频截帧"))
                return@launch
            }
            val bitmap = VideoFrameCapturer.captureFromEncryptedFile(file, positionMs, container.session)
            if (bitmap == null) {
                _events.emit(VaultUiEvent.ShowMessage("截帧失败"))
                return@launch
            }
            try {
                container.repository.saveEncryptedFrameCapture(bitmap, item.originalName, item.folderId)
                _events.emit(VaultUiEvent.ShowMessage("已隐私截帧并加密存入保险箱"))
                container.syncManager.enqueueAutoBackupIfEnabled()
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun captureSealVideoFrameToVault(sealItem: SealMediaFile, positionMs: Long) {
        viewModelScope.launch {
            val bitmap = VideoFrameCapturer.captureFromPlainFile(sealItem.file, positionMs)
            if (bitmap == null) {
                _events.emit(VaultUiEvent.ShowMessage("截帧失败"))
                return@launch
            }
            try {
                container.repository.saveEncryptedFrameCapture(bitmap, sealItem.name)
                _events.emit(VaultUiEvent.ShowMessage("已截帧并加密存入保险箱"))
                container.syncManager.enqueueAutoBackupIfEnabled()
            } finally {
                bitmap.recycle()
            }
        }
    }

    // --- Import / Export / Space Management ---

    fun importMediaUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _importProgress.value = ImportProgress(isImporting = true, current = 0, total = uris.size)
            val summary = container.repository.importUris(
                uris = uris,
                targetFolderId = _selectedFolderId.value,
            ) { cur, tot ->
                _importProgress.value = ImportProgress(isImporting = true, current = cur, total = tot)
            }
            _importProgress.value = ImportProgress(isImporting = false)

            val parts = buildList {
                if (summary.importedCount > 0) add("已加密导入 ${summary.importedCount} 项")
                if (summary.duplicateCount > 0) add("跳过重复 ${summary.duplicateCount} 项")
                if (summary.failedCount > 0) add("失败 ${summary.failedCount} 项")
            }
            if (parts.isNotEmpty()) {
                _events.emit(VaultUiEvent.ShowMessage(parts.joinToString("，")))
            }
            if (summary.importedSourceUris.isNotEmpty()) {
                _events.emit(VaultUiEvent.AskDeleteOriginalUris(summary.importedSourceUris))
                container.syncManager.enqueueAutoBackupIfEnabled()
            }
        }
    }

    fun exportMedia(items: List<VaultMediaEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            var ok = 0
            items.forEach { item ->
                if (container.repository.exportToSystemGallery(item)) ok++
            }
            _events.emit(VaultUiEvent.ShowMessage("已解密导出 $ok/${items.size} 项到系统相册"))
        }
    }

    fun deleteLocalCopyOnly(item: VaultMediaEntity) {
        viewModelScope.launch {
            val ok = container.repository.deleteLocalCopyOnly(item)
            if (ok) {
                _events.emit(VaultUiEvent.ShowMessage("已清理本地密文，视频仍可云端秒开流播"))
            } else {
                _events.emit(VaultUiEvent.ShowMessage("该文件尚未备份到云端，无法仅删本地"))
            }
        }
    }

    fun freeAllSyncedLocalSpace() {
        viewModelScope.launch {
            val summary = container.repository.freeAllSyncedLocalCopies()
            _reclaimableLocalBytes.value = container.repository.estimateReclaimableLocalBytes()
            if (summary.freedCount > 0) {
                _events.emit(
                    VaultUiEvent.ShowMessage(
                        "已释放 ${formatFileSize(summary.freedBytes)} 本地空间（${summary.freedCount} 项转为仅云端流播）"
                    )
                )
            } else {
                _events.emit(VaultUiEvent.ShowMessage("没有可释放的已备份本地文件"))
            }
        }
    }

    fun deleteItemsCompletely(items: List<VaultMediaEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            items.forEach {
                container.encryptedChunkCache.removeMedia(it.id)
                container.repository.deleteCompletely(it)
            }
            refreshRemoteCacheSize()
            _events.emit(VaultUiEvent.ShowMessage("已删除 ${items.size} 项"))
            container.syncManager.enqueueAutoBackupIfEnabled()
        }
    }

    // --- Seal Hidden Folder Operations ---

    private fun drainPendingBackgroundDownloadsIntoVault() {
        viewModelScope.launch {
            val pendingPaths = container.preferences.drainPendingAutoEncryptPaths()
            if (pendingPaths.isEmpty()) return@launch
            val existingFiles = pendingPaths.map { java.io.File(it) }.filter { it.isFile }
            if (existingFiles.isEmpty()) return@launch
            val summary = container.repository.importLocalFiles(
                files = existingFiles,
                deleteOriginals = true,
                targetFolderId = null,
            )
            if (summary.importedCount > 0) {
                container.syncManager.enqueueAutoBackupIfEnabled()
                _events.emit(VaultUiEvent.ShowMessage("已自动加密导入 ${summary.importedCount} 个后台下载视频到影库"))
            }
            refreshSealFolder()
        }
    }

    fun refreshSealFolder() {
        if (vaultMode.value == VaultMode.DECOY) {
            _rawSealScanResult.value = null
            return
        }
        viewModelScope.launch {
            _isScanningSeal.value = true
            val st = settings.value
            val result = container.sealRepository.scanDirectory(
                directoryPath = st.sealDirectoryPath,
                existingVaultItems = allMedia.value,
                includeSealTmp = st.includeSealTmp,
                favoriteSealPaths = st.favoriteSealPaths,
            )
            _rawSealScanResult.value = result
            _isScanningSeal.value = false
            startBackgroundMetadataIndexing(result.items)
        }
    }

    private fun startBackgroundMetadataIndexing(items: List<SealMediaFile>) {
        metadataIndexJob?.cancel()
        val videoItems = items.filter { it.mediaType == MediaType.VIDEO }
        if (videoItems.isEmpty()) return
        metadataIndexJob = viewModelScope.launch(Dispatchers.IO) {
            val dao = container.database.localMediaMetaDao()
            val existing = _localMediaMetaMap.value
            val pending = videoItems.filter { sf ->
                val c = existing[sf.path]
                c == null || c.sizeBytes != sf.sizeBytes || c.lastModified != sf.lastModified || c.durationMs <= 0L
            }
            if (pending.isEmpty()) return@launch
            val batch = HashMap<String, LocalMediaMetaEntity>()
            pending.forEachIndexed { idx, sf ->
                val (dur, w, h) = container.sealRepository.probeVideoMetadata(sf.file)
                if (dur > 0L || w > 0) {
                    val entity = LocalMediaMetaEntity(
                        path = sf.path,
                        sizeBytes = sf.sizeBytes,
                        lastModified = sf.lastModified,
                        durationMs = dur,
                        width = w,
                        height = h,
                    )
                    runCatching { dao.upsert(entity) }
                    batch[sf.path] = entity
                }
                // Flush to UI every 5 probed videos so durations pop in smoothly without thrashing recomposition
                if (batch.size >= 5 || idx == pending.lastIndex) {
                    if (batch.isNotEmpty()) {
                        val snapshot = HashMap(batch)
                        batch.clear()
                        _localMediaMetaMap.update { it + snapshot }
                    }
                }
            }
        }
    }

    fun refreshSealTmpJunk() {
        if (vaultMode.value == VaultMode.DECOY) return
        viewModelScope.launch {
            _sealTmpJunkSummary.value = container.sealRepository.scanTmpJunk(settings.value.sealDirectoryPath)
        }
    }

    fun cleanSealTmpJunk() {
        if (vaultMode.value == VaultMode.DECOY) return
        viewModelScope.launch {
            val cleaned = container.sealRepository.cleanTmpJunk(settings.value.sealDirectoryPath)
            _sealTmpJunkSummary.value = container.sealRepository.scanTmpJunk(settings.value.sealDirectoryPath)
            if (cleaned.fileCount > 0) {
                _events.emit(
                    VaultUiEvent.ShowMessage("已清理 ${cleaned.fileCount} 个下载临时残片，释放 ${formatFileSize(cleaned.totalBytes)}")
                )
            } else {
                _events.emit(VaultUiEvent.ShowMessage("未发现需要清理的下载残片"))
            }
        }
    }

    fun updateSealDirectoryPath(newPath: String) {
        if (newPath.isBlank()) return
        viewModelScope.launch {
            container.preferences.setSealDirectoryPath(newPath)
            _isScanningSeal.value = true
            val st = settings.value
            val result = container.sealRepository.scanDirectory(
                directoryPath = newPath.trim(),
                existingVaultItems = allMedia.value,
                includeSealTmp = st.includeSealTmp,
                favoriteSealPaths = st.favoriteSealPaths,
            )
            _rawSealScanResult.value = result
            _isScanningSeal.value = false
        }
    }

    fun setIncludeSealTmp(include: Boolean) {
        viewModelScope.launch {
            container.preferences.setIncludeSealTmp(include)
            _isScanningSeal.value = true
            val st = settings.value
            val result = container.sealRepository.scanDirectory(
                directoryPath = st.sealDirectoryPath,
                existingVaultItems = allMedia.value,
                includeSealTmp = include,
                favoriteSealPaths = st.favoriteSealPaths,
            )
            _rawSealScanResult.value = result
            _isScanningSeal.value = false
        }
    }

    fun toggleSealFavorite(item: SealMediaFile) {
        viewModelScope.launch {
            container.preferences.toggleFavoriteSealPath(item.path)
        }
    }

    fun toggleUnifiedFavorite(item: UnifiedVideoItem) {
        val vault = item.vaultEntity
        val seal = item.sealFile
        when {
            vault != null -> toggleFavorite(vault)
            seal != null -> toggleSealFavorite(seal)
        }
    }

    fun toggleUnifiedLibraryFavorite(item: UnifiedLibraryItem) {
        val vault = item.vaultEntity
        val seal = item.sealFile
        when {
            vault != null -> toggleFavorite(vault)
            seal != null -> toggleSealFavorite(seal)
        }
    }

    fun setUnifiedFavoriteBatch(items: List<UnifiedLibraryItem>, favorite: Boolean) {
        if (items.isEmpty()) return
        val vaultItems = items.mapNotNull { it.vaultEntity }
        val sealItems = items.mapNotNull { it.sealFile }
        viewModelScope.launch {
            if (vaultItems.isNotEmpty()) {
                container.repository.setFavorite(vaultItems.map { it.id }, favorite)
            }
            if (sealItems.isNotEmpty()) {
                if (favorite) {
                    sealItems.forEach { sf ->
                        if (!sf.isFavorite) container.preferences.toggleFavoriteSealPath(sf.path)
                    }
                } else {
                    container.preferences.removeFavoriteSealPaths(sealItems.map { it.path })
                }
            }
            _events.emit(VaultUiEvent.ShowMessage(if (favorite) "已喜欢 ${items.size} 项" else "已取消喜欢"))
        }
    }

    fun deleteUnifiedItems(items: List<UnifiedLibraryItem>) {
        if (items.isEmpty()) return
        val vaultItems = items.mapNotNull { it.vaultEntity }
        val sealItems = items.mapNotNull { it.sealFile }
        if (vaultItems.isNotEmpty()) deleteItemsCompletely(vaultItems)
        if (sealItems.isNotEmpty()) deleteSealFiles(sealItems)
    }

    fun renameUnifiedItem(item: UnifiedLibraryItem, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            val vault = item.vaultEntity
            val seal = item.sealFile
            when {
                vault != null -> {
                    container.repository.renameItem(vault.id, cleaned)
                    _events.emit(VaultUiEvent.ShowMessage("已重命名为「$cleaned」"))
                    container.syncManager.enqueueAutoBackupIfEnabled()
                }
                seal != null -> {
                    val renamed = container.sealRepository.renameFile(seal.file, cleaned)
                    if (renamed != null) {
                        // Migrate favorite and resume-playback metadata seamlessly to the new path
                        if (seal.isFavorite) {
                            container.preferences.removeFavoriteSealPaths(listOf(seal.path))
                            container.preferences.toggleFavoriteSealPath(renamed.absolutePath)
                        }
                        val prevProg = localPlaybackProgress.value[seal.path]
                        if (prevProg != null) {
                            container.preferences.removeLocalPlaybackProgress(listOf(seal.path))
                            container.preferences.saveLocalPlaybackProgress(
                                renamed.absolutePath,
                                prevProg.positionMs,
                                prevProg.durationMs,
                            )
                        }
                        refreshSealFolder()
                        _events.emit(VaultUiEvent.ShowMessage("已重命名为「${renamed.name}」"))
                    } else {
                        _events.emit(VaultUiEvent.ShowMessage("重命名失败（可能存在同名文件或无写入权限）"))
                    }
                }
            }
        }
    }

    fun batchModifyTags(items: List<VaultMediaEntity>, rawTags: String, mode: BatchTagMode) {
        if (items.isEmpty()) return
        if (mode != BatchTagMode.REPLACE && MediaOrganizeUtils.parseTagList(rawTags).isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            items.forEach { entity ->
                val updated = MediaOrganizeUtils.applyTagOperation(entity.tags, rawTags, mode)
                container.repository.updateTags(entity.id, updated)
            }
            val msg = when (mode) {
                BatchTagMode.ADD -> "已为 ${items.size} 项追加标签"
                BatchTagMode.REMOVE -> "已从 ${items.size} 项移除指定标签"
                BatchTagMode.REPLACE -> "已更新 ${items.size} 项标签"
            }
            _events.emit(VaultUiEvent.ShowMessage(msg))
            container.syncManager.enqueueAutoBackupIfEnabled()
        }
    }

    fun batchCleanFilenames(items: List<UnifiedLibraryItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            var vaultRenamed = 0
            var sealRenamed = 0
            items.forEach { item ->
                val cleaned = MediaOrganizeUtils.cleanVideoTitle(item.title)
                if (cleaned.isBlank() || cleaned == item.title) return@forEach
                val vault = item.vaultEntity
                val seal = item.sealFile
                when {
                    vault != null -> {
                        container.repository.renameItem(vault.id, cleaned)
                        vaultRenamed++
                    }
                    seal != null -> {
                        val renamed = container.sealRepository.renameFile(seal.file, cleaned)
                        if (renamed != null) {
                            if (seal.isFavorite) {
                                container.preferences.removeFavoriteSealPaths(listOf(seal.path))
                                container.preferences.toggleFavoriteSealPath(renamed.absolutePath)
                            }
                            val prevProg = localPlaybackProgress.value[seal.path]
                            if (prevProg != null) {
                                container.preferences.removeLocalPlaybackProgress(listOf(seal.path))
                                container.preferences.saveLocalPlaybackProgress(
                                    renamed.absolutePath,
                                    prevProg.positionMs,
                                    prevProg.durationMs,
                                )
                            }
                            sealRenamed++
                        }
                    }
                }
            }
            val total = vaultRenamed + sealRenamed
            if (sealRenamed > 0) refreshSealFolder()
            if (vaultRenamed > 0) container.syncManager.enqueueAutoBackupIfEnabled()
            val msg = if (total > 0) {
                "已清洗重命名 $total 项文件名"
            } else {
                "所选文件名已很规范，无需清洗"
            }
            _events.emit(VaultUiEvent.ShowMessage(msg))
        }
    }

    fun setFeedSourceFilter(source: FeedSourceFilter) {
        _customFeedKeys.value = null
        _customFeedLabel.value = null
        _feedSourceFilter.value = source
    }

    fun clearCustomFeed() {
        _customFeedKeys.value = null
        _customFeedLabel.value = null
    }

    fun openScopedKeysInFeed(label: String, keys: List<String>) {
        if (keys.isEmpty()) return
        _customFeedLabel.value = label
        _customFeedKeys.value = keys
        _pendingFeedStartKey.value = keys.first()
    }

    fun openSimilarKeysInFeed(keys: List<String>) {
        openScopedKeysInFeed("相似画面连播", keys)
    }

    fun openTagInFeed(tag: String): Boolean {
        val normalized = tag.trim().removePrefix("#").lowercase()
        if (normalized.isEmpty()) return false
        val aiMatchedKeys = aiActiveTags.value
            .filter { it.tag.equals(normalized, ignoreCase = true) }
            .map { it.mediaKey }
            .toSet()
        val matchedVideoKeys = allUnifiedVideos.value
            .filter { vid ->
                vid.key in aiMatchedKeys ||
                    vid.vaultEntity?.tags?.let { raw ->
                        MediaOrganizeUtils.parseTagList(raw).any { it.equals(normalized, ignoreCase = true) }
                    } == true
            }
            .map { it.key }
        if (matchedVideoKeys.isEmpty()) {
            viewModelScope.launch {
                _events.emit(VaultUiEvent.ShowMessage("标签 #$tag 下暂无可播放的视频"))
            }
            return false
        }
        openScopedKeysInFeed("#$tag", matchedVideoKeys)
        return true
    }

    fun setFeedShuffleMode(shuffle: Boolean) {
        viewModelScope.launch {
            container.preferences.setFeedShuffleMode(shuffle)
        }
    }

    fun setFeedAutoScrollNext(enabled: Boolean) {
        viewModelScope.launch {
            container.preferences.setFeedAutoScrollNext(enabled)
        }
    }

    fun setFeedFillScreen(fill: Boolean) {
        viewModelScope.launch {
            container.preferences.setFeedFillScreen(fill)
        }
    }

    fun dismissSealBanner(currentCount: Int) {
        viewModelScope.launch {
            container.preferences.setSealBannerDismissedCount(currentCount)
        }
    }

    fun openInFeed(
        source: FeedSourceFilter,
        startVideoKey: String? = null,
        shuffle: Boolean? = null,
    ) {
        _feedSourceFilter.value = source
        _pendingFeedStartKey.value = startVideoKey
        if (shuffle != null) {
            setFeedShuffleMode(shuffle)
        }
    }

    fun consumePendingFeedStartKey() {
        _pendingFeedStartKey.value = null
    }

    fun openFavoritesInFeed(shuffle: Boolean = false) {
        openInFeed(source = FeedSourceFilter.FAVORITES, startVideoKey = null, shuffle = shuffle)
    }

    fun setDownloadSubtitlesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferences.setDownloadSubtitlesEnabled(enabled)
        }
    }

    // --- Built-in FFmpeg Video Toolbox (Lossless Trim / H.265 Compress / Extract M4A) ---

    suspend fun runFfmpegTrimToVault(
        item: UnifiedLibraryItem,
        startMs: Long,
        endMs: Long,
        onProgress: (Float, String) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val (srcFile, isEncrypted) = resolveLocalFileForToolbox(item)
            ?: return@withContext Result.failure(IllegalStateException("仅支持本地视频（云端视频请先下载本地副本）"))
        val baseStem = item.title.substringBeforeLast('.')
        val targetName = "${baseStem}_片段.mp4"
        val res = VaultFfmpegTool.trimLossless(
            context = container.appContext,
            sourceFile = srcFile,
            isEncrypted = isEncrypted,
            session = container.session,
            startMs = startMs,
            endMs = endMs,
            targetFileName = targetName,
            onProgress = onProgress,
        )
        res.fold(
            onSuccess = { out ->
                try {
                    onProgress(0.92f, "正在加密新片段入库...")
                    val summary = container.repository.importLocalFiles(
                        files = listOf(out.outputFile),
                        deleteOriginals = true,
                        targetFolderId = item.vaultEntity?.folderId,
                    )
                    if (summary.importedCount > 0) {
                        container.syncManager.enqueueAutoBackupIfEnabled()
                        _events.emit(VaultUiEvent.ShowMessage("无损裁剪完成并已加密入库（${formatFileSize(out.outputBytes)}）"))
                        Result.success(Unit)
                    } else {
                        Result.failure(IllegalStateException("裁剪后的文件加密入库失败"))
                    }
                } finally {
                    VaultFfmpegTool.cleanupResultWorkspace(out.outputFile)
                }
            },
            onFailure = { Result.failure(it) },
        )
    }

    suspend fun runFfmpegCompressToVault(
        item: UnifiedLibraryItem,
        preset: VideoCompressPreset,
        moveOriginalToTrash: Boolean,
        onProgress: (Float, String) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val (srcFile, isEncrypted) = resolveLocalFileForToolbox(item)
            ?: return@withContext Result.failure(IllegalStateException("仅支持本地视频（云端视频请先下载本地副本）"))
        val baseStem = item.title.substringBeforeLast('.')
        val targetName = "${baseStem}_瘦身.mp4"
        val res = VaultFfmpegTool.compressVideo(
            context = container.appContext,
            sourceFile = srcFile,
            isEncrypted = isEncrypted,
            session = container.session,
            totalDurationMs = item.durationMs,
            preset = preset,
            targetFileName = targetName,
            onProgress = onProgress,
        )
        res.fold(
            onSuccess = { out ->
                try {
                    onProgress(0.94f, "正在加密瘦身版本入库...")
                    val summary = container.repository.importLocalFiles(
                        files = listOf(out.outputFile),
                        deleteOriginals = true,
                        targetFolderId = item.vaultEntity?.folderId,
                    )
                    if (summary.importedCount > 0) {
                        if (moveOriginalToTrash && item.vaultEntity != null) {
                            container.repository.moveToTrash(listOf(item.vaultEntity))
                        }
                        container.syncManager.enqueueAutoBackupIfEnabled()
                        val savedPct = if (out.originalBytes > 0L) {
                            (((out.originalBytes - out.outputBytes).toDouble() / out.originalBytes) * 100.0).toInt()
                        } else 0
                        val msg = "瘦身完成：${formatFileSize(out.originalBytes)} → ${formatFileSize(out.outputBytes)}" +
                            if (savedPct > 0) "（节省 $savedPct%）" else ""
                        _events.emit(VaultUiEvent.ShowMessage(msg))
                        Result.success(Unit)
                    } else {
                        Result.failure(IllegalStateException("瘦身视频加密入库失败"))
                    }
                } finally {
                    VaultFfmpegTool.cleanupResultWorkspace(out.outputFile)
                }
            },
            onFailure = { Result.failure(it) },
        )
    }

    suspend fun runFfmpegExtractAudio(
        item: UnifiedLibraryItem,
        onProgress: (Float, String) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val (srcFile, isEncrypted) = resolveLocalFileForToolbox(item)
            ?: return@withContext Result.failure(IllegalStateException("仅支持本地视频"))
        val baseStem = item.title.substringBeforeLast('.')
        val targetName = "${baseStem}_音频.m4a"
        val res = VaultFfmpegTool.extractAudioM4a(
            context = container.appContext,
            sourceFile = srcFile,
            isEncrypted = isEncrypted,
            session = container.session,
            totalDurationMs = item.durationMs,
            targetFileName = targetName,
            onProgress = onProgress,
        )
        res.fold(
            onSuccess = { out ->
                try {
                    val destDir = container.sealRepository.resolvePreferredDownloadDir(settings.value.sealDirectoryPath)
                    val destFile = java.io.File(destDir, out.outputFile.name)
                    out.outputFile.copyTo(destFile, overwrite = true)
                    _events.emit(VaultUiEvent.ShowMessage("已提取高清音频（${formatFileSize(destFile.length())}）至隐藏目录"))
                    Result.success(Unit)
                } finally {
                    VaultFfmpegTool.cleanupResultWorkspace(out.outputFile)
                }
            },
            onFailure = { Result.failure(it) },
        )
    }

    private fun resolveLocalFileForToolbox(item: UnifiedLibraryItem): Pair<java.io.File, Boolean>? {
        val vault = item.vaultEntity
        val seal = item.sealFile
        return when {
            vault != null -> {
                val enc = container.repository.getEncryptedMediaFile(vault.id)
                if (enc.isFile) enc to true else null
            }
            seal != null && seal.file.isFile -> seal.file to false
            else -> null
        }
    }

    // --- Built-in Seal/yt-dlp Downloader Actions ---

    fun enqueueDownload(
        rawText: String,
        quality: DownloadQualityPreset,
        autoEncrypt: Boolean,
        explicitFormatId: String = "",
        previewTitle: String = "",
    ) {
        if (vaultMode.value == VaultMode.DECOY) return
        val count = container.downloadManager.enqueueFromText(
            rawText = rawText,
            quality = quality,
            autoEncrypt = autoEncrypt,
            explicitFormatId = explicitFormatId,
            previewTitle = previewTitle,
        )
        viewModelScope.launch {
            if (count > 0) {
                _videoPreview.value = null
                _previewError.value = null
                container.preferences.setDownloadQuality(quality.key)
                container.preferences.setDownloadAutoEncrypt(autoEncrypt)
                _events.emit(VaultUiEvent.ShowMessage("已开始下载 $count 个视频任务"))
            } else {
                _events.emit(VaultUiEvent.ShowMessage("未识别到有效的 http/https 视频链接"))
            }
        }
    }

    fun fetchVideoPreview(rawText: String) {
        if (vaultMode.value == VaultMode.DECOY || rawText.isBlank()) return
        viewModelScope.launch {
            _isFetchingPreview.value = true
            _previewError.value = null
            container.downloadManager.fetchVideoPreview(rawText)
                .onSuccess { info ->
                    _videoPreview.value = info
                }
                .onFailure { err ->
                    _videoPreview.value = null
                    _previewError.value = err.localizedMessage?.take(180) ?: "解析链接失败（可能需要登录 Cookie 或更新内核）"
                }
            _isFetchingPreview.value = false
        }
    }

    fun clearVideoPreview() {
        _videoPreview.value = null
        _previewError.value = null
    }

    fun cancelDownload(taskId: String) = container.downloadManager.cancelTask(taskId)
    fun retryDownload(taskId: String) = container.downloadManager.retryTask(taskId)
    fun removeDownload(taskId: String) = container.downloadManager.removeTask(taskId)
    fun clearFinishedDownloads() = container.downloadManager.clearFinishedTasks()

    fun refreshYtDlpVersion() = container.downloadManager.refreshVersionAsync()

    fun updateYtDlpKernel() {
        viewModelScope.launch {
            container.downloadManager.updateYtDlp()
                .onSuccess { msg -> _events.emit(VaultUiEvent.ShowMessage(msg)) }
                .onFailure { err -> _events.emit(VaultUiEvent.ShowMessage("更新失败：${err.localizedMessage ?: "网络异常"}")) }
        }
    }

    fun restoreBundledYtDlpKernel() {
        viewModelScope.launch {
            container.downloadManager.restoreBundledYtDlp()
                .onSuccess { msg -> _events.emit(VaultUiEvent.ShowMessage(msg)) }
                .onFailure { err -> _events.emit(VaultUiEvent.ShowMessage("恢复内核失败：${err.localizedMessage ?: "未知错误"}")) }
        }
    }

    fun importCookiesFileContent(rawContent: String) {
        viewModelScope.launch {
            val existing = settings.value.downloadCookiesText
            WebViewCookieExtractor.mergeNetscapeCookieTexts(existing, rawContent)
                .onSuccess { summary ->
                    container.preferences.setDownloadCookiesText(summary.netscapeContent)
                    container.preferences.setDownloadCookiesEnabled(true)
                    val sitePreview = summary.domains.take(3).joinToString(", ")
                    _events.emit(
                        VaultUiEvent.ShowMessage(
                            "已导入并合并 ${summary.cookieCount} 条 Cookie" +
                                if (sitePreview.isNotBlank()) "（$sitePreview）" else ""
                        )
                    )
                }
                .onFailure { err ->
                    _events.emit(VaultUiEvent.ShowMessage("导入失败：${err.localizedMessage ?: "请确认是 Netscape 格式的 cookies.txt"}"))
                }
        }
    }

    fun setDownloadQuality(quality: DownloadQualityPreset) {
        viewModelScope.launch { container.preferences.setDownloadQuality(quality.key) }
    }

    fun setDownloadAutoEncrypt(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setDownloadAutoEncrypt(enabled) }
    }

    fun setDownloadUseAria2c(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setDownloadUseAria2c(enabled) }
    }

    fun setQuickDownloadAutoStart(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setQuickDownloadAutoStart(enabled) }
    }

    fun setDownloadCookiesEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setDownloadCookiesEnabled(enabled) }
    }

    fun setDownloadForceIpv4(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setDownloadForceIpv4(enabled) }
    }

    fun setDownloadConcurrentFragments(count: Int) {
        viewModelScope.launch { container.preferences.setDownloadConcurrentFragments(count) }
    }

    fun setDownloadUseArchive(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setDownloadUseArchive(enabled) }
    }

    fun saveExtractedCookies(
        netscapeCookies: String,
        userAgent: String,
        count: Int,
        domains: List<String>,
    ) {
        viewModelScope.launch {
            container.preferences.setDownloadCookiesText(netscapeCookies)
            container.preferences.setDownloadCookiesEnabled(true)
            if (userAgent.isNotBlank()) {
                container.preferences.setDownloadUserAgent(userAgent)
            }
            val msg = if (count > 0) {
                "已提取 $count 条登录 Cookie（${domains.take(3).joinToString(", ")}）"
            } else {
                "未提取到登录 Cookie，请确认已在网页内完成登录"
            }
            _events.emit(VaultUiEvent.ShowMessage(msg))
        }
    }

    fun clearDownloadCookies() {
        viewModelScope.launch {
            WebViewCookieExtractor.clearWebViewCookies(container.appContext)
            container.preferences.setDownloadCookiesText("")
            _events.emit(VaultUiEvent.ShowMessage("已清空内置浏览器登录缓存与 Cookie"))
        }
    }

    fun saveDownloadAdvancedSettings(
        cookiesText: String,
        proxyUrl: String,
        userAgent: String,
        customArgs: String,
    ) {
        viewModelScope.launch {
            container.preferences.setDownloadCookiesText(cookiesText)
            container.preferences.setDownloadProxyUrl(proxyUrl)
            container.preferences.setDownloadUserAgent(userAgent)
            container.preferences.setDownloadCustomArgs(customArgs)
            _events.emit(VaultUiEvent.ShowMessage("已保存 Seal 下载网络与高级配置"))
        }
    }

    fun importSealFilesToVault(items: List<SealMediaFile>, deleteOriginals: Boolean) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            _importProgress.value = ImportProgress(isImporting = true, current = 0, total = items.size)
            val summary = container.repository.importLocalFiles(
                files = items.map { it.file },
                deleteOriginals = deleteOriginals,
                targetFolderId = _selectedFolderId.value,
            ) { cur, tot ->
                _importProgress.value = ImportProgress(isImporting = true, current = cur, total = tot)
            }
            _importProgress.value = ImportProgress(isImporting = false)

            val parts = buildList {
                if (summary.importedCount > 0) add("已加密导入 ${summary.importedCount} 项")
                if (summary.duplicateCount > 0) add("跳过重复 ${summary.duplicateCount} 项")
                if (summary.deletedOriginalFilesCount > 0) add("已清理 .Seal 原文件 ${summary.deletedOriginalFilesCount} 项")
                if (summary.failedCount > 0) add("失败 ${summary.failedCount} 项")
            }
            if (parts.isNotEmpty()) {
                _events.emit(VaultUiEvent.ShowMessage(parts.joinToString("，")))
            }
            refreshSealFolder()
            if (summary.importedCount > 0) {
                container.syncManager.enqueueAutoBackupIfEnabled()
            }
        }
    }

    fun deleteSealFiles(items: List<SealMediaFile>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            var count = 0
            items.forEach {
                if (container.sealRepository.deleteFile(it.file)) count++
            }
            container.preferences.removeFavoriteSealPaths(items.map { it.path })
            container.preferences.removeLocalPlaybackProgress(items.map { it.path })
            _events.emit(VaultUiEvent.ShowMessage("已从 Seal 隐藏目录删除 $count 项"))
            refreshSealFolder()
        }
    }

    // --- Google Drive Cloud Sync & Restore ---

    fun startDriveAuth(action: DriveAuthAction) {
        viewModelScope.launch {
            if (action == DriveAuthAction.RESTORE_LOOKUP) {
                _restoreState.value = CloudRestoreUiState(isChecking = true, statusMessage = "正在连接 Google Drive...")
            }
            when (val result = container.driveAuthManager.requestAuthorization()) {
                is DriveAuthResult.Authorized -> handleDriveAuthorized(result.accessToken, action)
                is DriveAuthResult.NeedsResolution -> {
                    _events.emit(VaultUiEvent.LaunchDriveConsent(result.pendingIntent, action))
                }
                is DriveAuthResult.Failed -> {
                    if (action == DriveAuthAction.RESTORE_LOOKUP) {
                        _restoreState.value = CloudRestoreUiState(errorMessage = result.message)
                    } else {
                        _events.emit(VaultUiEvent.ShowMessage(result.message))
                    }
                }
            }
        }
    }

    fun onDriveConsentResult(result: DriveAuthResult, action: DriveAuthAction) {
        viewModelScope.launch {
            when (result) {
                is DriveAuthResult.Authorized -> handleDriveAuthorized(result.accessToken, action)
                is DriveAuthResult.Failed -> {
                    if (action == DriveAuthAction.RESTORE_LOOKUP) {
                        _restoreState.value = CloudRestoreUiState(errorMessage = result.message)
                    } else {
                        _events.emit(VaultUiEvent.ShowMessage(result.message))
                    }
                }
                is DriveAuthResult.NeedsResolution -> Unit
            }
        }
    }

    private suspend fun handleDriveAuthorized(accessToken: String, action: DriveAuthAction) {
        when (action) {
            DriveAuthAction.CONNECT_AND_SYNC -> {
                container.preferences.setDriveConnected(true)
                val summary = container.syncManager.syncNow(explicitAccessToken = accessToken)
                if (summary.errorMessage != null) {
                    appendBackupActivity("云端同步失败：${summary.errorMessage}")
                    _events.emit(VaultUiEvent.ShowMessage("同步失败: ${summary.errorMessage}"))
                } else {
                    val text = "同步完成：上传 ${summary.uploadedCount}，拉取 ${summary.restoredCount}，清理 ${summary.deletedRemoteCount}"
                    appendBackupActivity(text)
                    _events.emit(VaultUiEvent.ShowMessage(text))
                }
                refreshStorageBreakdown()
            }
            DriveAuthAction.VERIFY_BACKUP -> {
                _isVerifyingBackup.value = true
                try {
                    val report = container.syncManager.verifyCloudBackupIntegrity(explicitAccessToken = accessToken)
                    _lastBackupReport.value = report
                    if (report.errorMessage != null) {
                        appendBackupActivity("完整性校验失败：${report.errorMessage}")
                        _events.emit(VaultUiEvent.ShowMessage("校验失败：${report.errorMessage}"))
                    } else if (report.allHealthy) {
                        val msg = "云端完整性校验通过：${report.verifiedCount}/${report.totalCloudTracked} 个文件已确认存在"
                        appendBackupActivity(msg)
                        _events.emit(VaultUiEvent.ShowMessage(msg))
                    } else {
                        val msg = "校验完成：已验证 ${report.verifiedCount} 个，发现 ${report.missingIds.size} 个云端缺失项"
                        appendBackupActivity(msg)
                        _events.emit(VaultUiEvent.ShowMessage(msg))
                    }
                    refreshStorageBreakdown()
                } finally {
                    _isVerifyingBackup.value = false
                }
            }
            DriveAuthAction.RESTORE_LOOKUP -> {
                _restoreState.value = CloudRestoreUiState(
                    isChecking = true,
                    statusMessage = "正在检索云端隐藏备份目录...",
                )
                runCatching {
                    container.syncManager.fetchCloudKeyHeaderJson(accessToken)
                }.onSuccess { headerJson ->
                    if (headerJson != null) {
                        _restoreState.value = CloudRestoreUiState(
                            isChecking = false,
                            cloudHeaderJson = headerJson,
                            pendingAccessToken = accessToken,
                            statusMessage = "已检测到云端加密保险箱，请输入原主密码解密恢复",
                        )
                    } else {
                        _restoreState.value = CloudRestoreUiState(
                            isChecking = false,
                            errorMessage = "当前 Google 账号的 appDataFolder 中未找到保险箱备份",
                        )
                    }
                }.onFailure { err ->
                    _restoreState.value = CloudRestoreUiState(
                        isChecking = false,
                        errorMessage = err.localizedMessage ?: "检索云端备份失败",
                    )
                }
            }
        }
    }

    fun confirmCloudRestore(masterPassword: String) {
        val st = _restoreState.value
        val headerJson = st.cloudHeaderJson ?: return
        if (masterPassword.isEmpty()) {
            _restoreState.value = st.copy(errorMessage = "请输入主密码")
            return
        }
        viewModelScope.launch {
            _isBusyAuth.value = true
            _restoreState.value = st.copy(errorMessage = null)
            val chars = masterPassword.toCharArray()
            try {
                val ok = container.keyManager.restoreFromCloudHeader(headerJson, chars)
                if (!ok) {
                    _restoreState.value = _restoreState.value.copy(errorMessage = "主密码不正确，无法解开云端密钥")
                } else {
                    container.preferences.setDriveConnected(true)
                    _isInitialized.value = true
                    _restoreState.value = CloudRestoreUiState()
                    _events.emit(VaultUiEvent.ShowMessage("验证成功，正在拉取云端索引..."))
                    container.syncManager.syncNow(explicitAccessToken = st.pendingAccessToken)
                }
            } finally {
                chars.fill('\u0000')
                _isBusyAuth.value = false
            }
        }
    }

    fun syncNow() {
        startDriveAuth(DriveAuthAction.CONNECT_AND_SYNC)
    }

    fun verifyCloudBackup() {
        if (!settings.value.driveConnected) {
            viewModelScope.launch {
                _events.emit(VaultUiEvent.ShowMessage("请先连接 Google Drive 后再执行完整性检查"))
            }
            return
        }
        startDriveAuth(DriveAuthAction.VERIFY_BACKUP)
    }

    /**
     * Safely reclaims local encrypted copies ONLY for files whose Drive IDs passed
     * the latest cloud integrity check. Blocks unverified items to prevent data loss.
     */
    fun freeVerifiedSyncedLocalSpace() {
        viewModelScope.launch {
            val verifiedIds = settings.value.verifiedDriveFileIds
            if (verifiedIds.isEmpty()) {
                _events.emit(VaultUiEvent.ShowMessage("尚无已通过校验的云端副本，请先执行「完整性检查」后再释放空间"))
                return@launch
            }
            val summary = container.repository.freeVerifiedSyncedLocalCopies(verifiedIds)
            refreshStorageBreakdown()
            if (summary.freedCount > 0) {
                val msg = "已安全释放 ${formatFileSize(summary.freedBytes)}（${summary.freedCount} 个已校验文件转为仅云端流播）"
                appendBackupActivity(msg)
                _events.emit(VaultUiEvent.ShowMessage(msg))
            } else {
                _events.emit(VaultUiEvent.ShowMessage("没有可安全释放的已校验本地副本"))
            }
        }
    }

    fun exportRecoveryPack(onResult: (Result<ByteArray>) -> Unit) {
        viewModelScope.launch {
            val result = container.syncManager.buildEncryptedRecoveryPackBytes()
            result.onSuccess {
                appendBackupActivity("已导出加密恢复包（${formatFileSize(it.size.toLong())}）")
            }.onFailure { err ->
                _events.emit(VaultUiEvent.ShowMessage("导出恢复包失败：${err.localizedMessage ?: "未知错误"}"))
            }
            onResult(result)
        }
    }

    fun verifyRecoveryPack(rawBytes: ByteArray, onResult: (RecoveryPackVerifyResult) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = VaultSyncManager.verifyRecoveryPackBytes(rawBytes)
            withContext(Dispatchers.Main) {
                appendBackupActivity(if (res.valid) "恢复包验证通过（${res.itemCount} 条索引）" else "恢复包验证失败：${res.message}")
                onResult(res)
            }
        }
    }

    private fun appendBackupActivity(entry: String) {
        val stamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        _backupActivityLog.update { prev ->
            (listOf("$stamp · $entry") + prev).take(12)
        }
    }

    fun downloadCloudItem(item: VaultMediaEntity, onProgress: (Float) -> Unit, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = container.syncManager.downloadCloudMedia(item, onProgress = onProgress)
            if (!ok) {
                _events.emit(VaultUiEvent.ShowMessage("下载失败，请检查网络连接或重新连接 Google Drive"))
            } else {
                _events.emit(VaultUiEvent.ShowMessage("已完整下载到本地加密区"))
            }
            onDone(ok)
        }
    }

    // --- Settings ---

    fun changeMasterPassword(currentPwd: String, newPwd: String, onResult: (Boolean, String) -> Unit) {
        if (newPwd.length < 6) {
            onResult(false, "新密码至少需要 6 位字符")
            return
        }
        viewModelScope.launch {
            val curChars = currentPwd.toCharArray()
            val newChars = newPwd.toCharArray()
            try {
                val ok = container.keyManager.changeMasterPassword(curChars, newChars)
                if (ok) {
                    if (settings.value.driveConnected) {
                        container.syncManager.uploadUpdatedKeyHeader()
                    }
                    onResult(true, "主密码已更新（无需重加密文件）")
                } else {
                    onResult(false, "当前主密码错误")
                }
            } finally {
                curChars.fill('\u0000')
                newChars.fill('\u0000')
            }
        }
    }

    fun recordLastUnlockMethod(method: UnlockMethod) {
        viewModelScope.launch {
            container.preferences.setLastUnlockMethod(method)
        }
    }

    fun disableBiometric() {
        container.keyManager.disableBiometric()
        refreshBiometricStatus()
        recordLastUnlockMethod(UnlockMethod.PASSWORD)
    }

    fun setAutoLockOnBackground(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setAutoLockOnBackground(enabled) }
    }

    fun setBackgroundLockGraceMinutes(minutes: Int) {
        viewModelScope.launch { container.preferences.setBackgroundLockGraceMinutes(minutes) }
    }

    fun setFlagSecureEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setFlagSecureEnabled(enabled) }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setAutoBackupEnabled(enabled) }
    }

    fun setWifiOnlyBackup(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setWifiOnlyBackup(enabled) }
    }

    fun setDoubleTapSeekSeconds(seconds: Int) {
        viewModelScope.launch { container.preferences.setDoubleTapSeekSeconds(seconds) }
    }

    fun setLongPressSpeed(speed: Float) {
        viewModelScope.launch { container.preferences.setLongPressSpeed(speed) }
    }

    fun setAutoRotateVideo(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setAutoRotateVideo(enabled) }
    }

    fun setGestureBrightnessEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setGestureBrightnessEnabled(enabled) }
    }

    fun setGestureVolumeEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setGestureVolumeEnabled(enabled) }
    }

    fun setGestureSeekEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setGestureSeekEnabled(enabled) }
    }

    fun setGestureLongPressEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setGestureLongPressEnabled(enabled) }
    }

    fun markGestureHintSeen() {
        viewModelScope.launch { container.preferences.markGestureHintSeen() }
    }

    fun setSubtitleSize(preset: SubtitleSizePreset) {
        viewModelScope.launch { container.preferences.setSubtitleSize(preset) }
    }

    fun setSubtitleColor(preset: SubtitleColorPreset) {
        viewModelScope.launch { container.preferences.setSubtitleColor(preset) }
    }

    fun setSubtitleBg(preset: SubtitleBgPreset) {
        viewModelScope.launch { container.preferences.setSubtitleBg(preset) }
    }

    fun setSubtitleOutlineEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setSubtitleOutlineEnabled(enabled) }
    }

    fun setRemoteCacheLimitMb(limitMb: Int) {
        viewModelScope.launch { container.preferences.setRemoteCacheLimitMb(limitMb) }
    }

    fun setDeleteSealOriginalAfterImport(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setDeleteSealOriginalAfterImport(enabled) }
    }

    // --- V2.2 / V2.3 / V3.0 Preferences ---

    fun setLayoutMode(mode: GalleryLayoutMode) {
        viewModelScope.launch { container.preferences.setLayoutMode(mode) }
    }

    fun setOledPureBlack(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setOledPureBlack(enabled) }
    }

    fun setSwipeActionsEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setSwipeActionsEnabled(enabled) }
    }

    fun setLivePreviewEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setLivePreviewEnabled(enabled) }
    }

    fun setFeedOneHandedMode(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setFeedOneHandedMode(enabled) }
    }

    fun setAiIndexOnlyCharging(enabled: Boolean) {
        viewModelScope.launch { container.preferences.setAiIndexOnlyCharging(enabled) }
    }

    // --- Encrypted 30-Day Recycle Bin ---

    fun moveUnifiedItemsToTrash(items: List<UnifiedLibraryItem>, permanentVaultDelete: Boolean = false) {
        if (items.isEmpty()) return
        val vaultItems = items.mapNotNull { it.vaultEntity }
        val sealItems = items.mapNotNull { it.sealFile }
        viewModelScope.launch {
            if (vaultItems.isNotEmpty()) {
                if (permanentVaultDelete) {
                    vaultItems.forEach {
                        container.encryptedChunkCache.removeMedia(it.id)
                        container.repository.deleteCompletely(it)
                    }
                    _events.emit(VaultUiEvent.ShowMessage("已彻底删除 ${vaultItems.size} 项加密媒体"))
                } else {
                    container.repository.moveToTrash(vaultItems)
                    _events.emit(VaultUiEvent.ShowMessage("已移入加密回收站 ${vaultItems.size} 项（保留 30 天可随时还原）"))
                }
                container.syncManager.enqueueAutoBackupIfEnabled()
            }
            if (sealItems.isNotEmpty()) {
                deleteSealFiles(sealItems)
            }
            refreshStorageBreakdown()
        }
    }

    fun restoreTrashedItems(items: List<VaultMediaEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val count = container.repository.restoreFromTrash(items)
            refreshStorageBreakdown()
            _events.emit(VaultUiEvent.ShowMessage("已从回收站恢复 $count 项到影库"))
            container.syncManager.enqueueAutoBackupIfEnabled()
        }
    }

    fun deleteTrashedPermanently(items: List<VaultMediaEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            items.forEach {
                container.encryptedChunkCache.removeMedia(it.id)
                container.repository.deleteCompletely(it)
            }
            refreshStorageBreakdown()
            _events.emit(VaultUiEvent.ShowMessage("已彻底销毁 ${items.size} 项"))
            container.syncManager.enqueueAutoBackupIfEnabled()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val count = container.repository.emptyTrash()
            refreshStorageBreakdown()
            _events.emit(VaultUiEvent.ShowMessage("已清空回收站（彻底销毁 $count 项）"))
            container.syncManager.enqueueAutoBackupIfEnabled()
        }
    }

    // --- Custom Cover & Bookmarks ---

    fun setCustomCoverFromFrame(mediaId: String, positionMs: Long) {
        viewModelScope.launch {
            val ok = container.repository.setCustomCoverFromFrame(mediaId, positionMs)
            if (ok) {
                container.imageLoader.memoryCache?.clear()
                _events.emit(VaultUiEvent.ShowMessage("已将当前画面设为加密封面"))
                container.syncManager.enqueueAutoBackupIfEnabled()
            } else {
                _events.emit(VaultUiEvent.ShowMessage("封面设置失败（请确认视频已下载到本地）"))
            }
        }
    }

    fun setCustomCoverFromUri(mediaId: String, uri: Uri) {
        viewModelScope.launch {
            val ok = container.repository.setCustomCoverFromUri(mediaId, uri)
            if (ok) {
                container.imageLoader.memoryCache?.clear()
                _events.emit(VaultUiEvent.ShowMessage("已更新自定义加密封面"))
                container.syncManager.enqueueAutoBackupIfEnabled()
            } else {
                _events.emit(VaultUiEvent.ShowMessage("读取所选图片失败"))
            }
        }
    }

    fun resetAutoCover(mediaId: String) {
        viewModelScope.launch {
            val ok = container.repository.resetAutoCover(mediaId)
            if (ok) {
                container.imageLoader.memoryCache?.clear()
                _events.emit(VaultUiEvent.ShowMessage("已恢复智能优选封面"))
            } else {
                _events.emit(VaultUiEvent.ShowMessage("恢复封面失败"))
            }
        }
    }

    fun observeBookmarks(mediaId: String) = container.repository.observeBookmarks(mediaId)

    fun addBookmark(mediaId: String, positionMs: Long, label: String = "") {
        viewModelScope.launch {
            container.repository.addBookmark(mediaId, positionMs, label)
            val txt = if (label.isNotBlank()) "「$label」" else ""
            _events.emit(VaultUiEvent.ShowMessage("已添加精彩书签$txt"))
        }
    }

    fun deleteBookmark(bookmarkId: String) {
        viewModelScope.launch {
            container.repository.deleteBookmark(bookmarkId)
        }
    }

    // --- Perceptual Hash Similar Media Deduplication ---

    fun setDedupSensitivity(sensitivity: DedupSensitivity) {
        _dedupSensitivity.value = sensitivity
        if (_duplicateGroups.value.isNotEmpty() || !_isScanningDuplicates.value) {
            scanDuplicates()
        }
    }

    fun scanDuplicates() {
        if (vaultMode.value == VaultMode.DECOY || _isScanningDuplicates.value) return
        viewModelScope.launch {
            _isScanningDuplicates.value = true
            _dedupProgress.value = 0 to allUnifiedLibraryItems.value.size
            try {
                val groups = PerceptualHashEngine.scanAndClusterDuplicates(
                    items = allUnifiedLibraryItems.value,
                    dao = container.database.mediaVisualFingerprintDao(),
                    session = container.session,
                    encryptedFileFor = { id -> container.repository.getEncryptedMediaFile(id) },
                    sensitivity = _dedupSensitivity.value,
                ) { done, total ->
                    _dedupProgress.value = done to total
                }
                _duplicateGroups.value = groups
            } finally {
                _isScanningDuplicates.value = false
            }
        }
    }

    // --- Offline Local AI Indexing, SigLIP 2 Model Pack, Smart Tags & Visual Semantic Search ---

    fun setAiModelMirror(mirror: String) {
        viewModelScope.launch { container.preferences.setAiModelMirror(mirror) }
    }

    fun addCustomAiTag(tag: String) {
        viewModelScope.launch {
            container.preferences.addCustomAiTag(tag)
            _events.emit(VaultUiEvent.ShowMessage("已添加自定义智能标签「${tag.trim().removePrefix("#")}」"))
        }
    }

    fun removeCustomAiTag(tag: String) {
        viewModelScope.launch { container.preferences.removeCustomAiTag(tag) }
    }

    fun downloadAiModelPack() {
        if (vaultMode.value == VaultMode.DECOY) return
        viewModelScope.launch {
            val res = container.localAiEngine.downloadNeuralModelPack(settings.value.aiModelMirror)
            res.onSuccess {
                _events.emit(VaultUiEvent.ShowMessage("SigLIP 2 多语言模型包下载并校验通过！点击「升级深度索引」即可生效"))
            }.onFailure { err ->
                if (err !is kotlinx.coroutines.CancellationException) {
                    _events.emit(VaultUiEvent.ShowMessage("模型下载失败：${err.localizedMessage ?: "请检查网络或切换镜像源"}"))
                }
            }
        }
    }

    fun cancelAiModelDownload() {
        container.localAiEngine.cancelNeuralModelDownload()
    }

    fun removeAiModelPack() {
        viewModelScope.launch {
            container.localAiEngine.removeModelPack()
            _events.emit(VaultUiEvent.ShowMessage("已卸载 SigLIP 2 模型包并释放空间"))
        }
    }

    fun startLocalAiIndexing(
        ignoreChargingConstraint: Boolean = false,
        forceRebuildForUpgrade: Boolean = false,
    ) {
        if (vaultMode.value == VaultMode.DECOY) return
        viewModelScope.launch {
            val added = container.localAiEngine.indexMediaLibrary(
                items = allUnifiedLibraryItems.value,
                session = container.session,
                encryptedFileFor = { id -> container.repository.getEncryptedMediaFile(id) },
                customTags = settings.value.customAiTags,
                respectBatteryGuard = !ignoreChargingConstraint,
                requireCharging = !ignoreChargingConstraint && settings.value.aiIndexOnlyCharging,
                forceRebuildForUpgrade = forceRebuildForUpgrade,
            )
            if (added > 0) {
                _events.emit(VaultUiEvent.ShowMessage("本地 AI 已完成 $added 项离线视觉特征与智能标签分析"))
            }
        }
    }

    fun acceptAiTag(tagEntity: MediaAiTagEntity) {
        viewModelScope.launch {
            container.database.mediaAiTagDao().updateStatus(tagEntity.mediaKey, tagEntity.tag, AiTagStatus.ACCEPTED)
            if (tagEntity.mediaKey.startsWith("vault:")) {
                val mediaId = tagEntity.mediaKey.removePrefix("vault:")
                val entity = container.repository.getById(mediaId)
                if (entity != null) {
                    val existing = entity.tags.split(",", "，", " ").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
                    existing.add(tagEntity.tag)
                    container.repository.updateTags(mediaId, existing.joinToString(", "))
                }
            }
            _events.emit(VaultUiEvent.ShowMessage("已采纳标签 #${tagEntity.tag}"))
        }
    }

    fun acceptAiTagsBatch(tagEntities: List<MediaAiTagEntity>) {
        if (tagEntities.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dao = container.database.mediaAiTagDao()
            val grouped = tagEntities.groupBy { it.mediaKey }
            grouped.forEach { (mediaKey, list) ->
                val tagNames = list.map { it.tag }.distinct()
                tagNames.chunked(500).forEach { chunk ->
                    dao.updateStatusForMedia(mediaKey, chunk, AiTagStatus.ACCEPTED)
                }
                if (mediaKey.startsWith("vault:")) {
                    val mediaId = mediaKey.removePrefix("vault:")
                    val entity = container.repository.getById(mediaId)
                    if (entity != null) {
                        val existing = entity.tags.split(",", "，", " ")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .toMutableSet()
                        existing.addAll(tagNames)
                        container.repository.updateTags(mediaId, existing.joinToString(", "))
                    }
                }
            }
            _events.emit(VaultUiEvent.ShowMessage("已批量采纳 ${tagEntities.size} 条 AI 建议标签"))
        }
    }

    fun dismissAiTag(tagEntity: MediaAiTagEntity) {
        viewModelScope.launch {
            container.database.mediaAiTagDao().updateStatus(tagEntity.mediaKey, tagEntity.tag, AiTagStatus.DISMISSED)
        }
    }

    fun dismissAiTagsBatch(tagEntities: List<MediaAiTagEntity>) {
        if (tagEntities.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dao = container.database.mediaAiTagDao()
            tagEntities.groupBy { it.mediaKey }.forEach { (mediaKey, list) ->
                list.map { it.tag }.distinct().chunked(500).forEach { chunk ->
                    dao.updateStatusForMedia(mediaKey, chunk, AiTagStatus.DISMISSED)
                }
            }
            _events.emit(VaultUiEvent.ShowMessage("已批量忽略 ${tagEntities.size} 条建议标签"))
        }
    }

    fun clearAiIndex() {
        viewModelScope.launch {
            container.localAiEngine.clearAllAiIndex()
            _events.emit(VaultUiEvent.ShowMessage("已清空本地 AI 索引与建议标签"))
        }
    }

    fun findSimilarMedia(mediaKey: String, onResult: (List<AiSemanticSearchHit>) -> Unit) {
        if (vaultMode.value == VaultMode.DECOY) {
            onResult(emptyList())
            return
        }
        viewModelScope.launch {
            val hits = container.localAiEngine.findSimilarMedia(mediaKey)
            onResult(hits)
        }
    }

    fun searchSemanticFrames(query: String, onResult: (List<AiSemanticSearchHit>) -> Unit) {
        if (vaultMode.value == VaultMode.DECOY || query.isBlank()) {
            onResult(emptyList())
            return
        }
        viewModelScope.launch {
            val hits = container.localAiEngine.searchSemanticFrames(query, allUnifiedLibraryItems.value)
            onResult(hits)
        }
    }

    // --- WebDAV / NAS Zero-Knowledge Encrypted Backup ---

    fun saveAndTestWebDav(
        serverUrl: String,
        username: String,
        plainPassword: String,
        remoteFolder: String,
    ) {
        if (vaultMode.value == VaultMode.DECOY) return
        viewModelScope.launch {
            container.webDavSyncManager.saveConfig(serverUrl, username, plainPassword, remoteFolder)
            val res = container.webDavSyncManager.testConnection()
            res.onSuccess { msg ->
                _events.emit(VaultUiEvent.ShowMessage(msg))
            }.onFailure { err ->
                _events.emit(VaultUiEvent.ShowMessage("WebDAV 测试失败：${err.localizedMessage ?: "请检查地址与账号"}"))
            }
        }
    }

    fun syncWebDavNow() {
        if (vaultMode.value == VaultMode.DECOY) return
        viewModelScope.launch {
            val res = container.webDavSyncManager.syncIncrementalBackup()
            res.onSuccess { msg ->
                _events.emit(VaultUiEvent.ShowMessage(msg))
            }.onFailure { err ->
                _events.emit(VaultUiEvent.ShowMessage("WebDAV 备份失败：${err.localizedMessage ?: "网络异常"}"))
            }
        }
    }

    fun clearWebDavConfig() {
        viewModelScope.launch {
            container.webDavSyncManager.clearConfig()
            _events.emit(VaultUiEvent.ShowMessage("已清除 WebDAV / NAS 配置与加密凭证"))
        }
    }

    // --- LAN Wi-Fi Wireless Transfer Server (One-Time 6-Digit PIN) ---

    fun startLanTransferServer() {
        if (vaultMode.value == VaultMode.DECOY) return
        val res = container.lanTransferServer.start()
        res.onFailure { err ->
            viewModelScope.launch {
                _events.emit(VaultUiEvent.ShowMessage(err.localizedMessage ?: "启动局域网互传失败"))
            }
        }
    }

    fun stopLanTransferServer() {
        container.lanTransferServer.stop()
    }

    fun setLanAllowBrowseDownload(allow: Boolean) {
        container.lanTransferServer.setAllowBrowseDownload(allow)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VaultViewModel(container) as T
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
