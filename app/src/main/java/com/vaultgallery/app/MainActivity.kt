package com.vaultgallery.app

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vaultgallery.app.ai.AiSemanticSearchHit
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.data.MediaOrganizeUtils
import com.vaultgallery.app.data.ThemeMode
import com.vaultgallery.app.data.UnlockMethod
import com.vaultgallery.app.data.VaultMediaEntity
import com.vaultgallery.app.download.DownloadQualityPreset
import com.vaultgallery.app.download.UrlExtractor
import com.vaultgallery.app.security.AppIconDisguiseManager
import com.vaultgallery.app.security.PanicLockSensorMonitor
import com.vaultgallery.app.ui.DriveAuthAction
import com.vaultgallery.app.ui.FeedSourceFilter
import com.vaultgallery.app.ui.UnifiedLibraryItem
import com.vaultgallery.app.ui.VaultGateState
import com.vaultgallery.app.ui.VaultUiEvent
import com.vaultgallery.app.ui.VaultViewModel
import com.vaultgallery.app.ui.screens.BackupRecoveryScreen
import com.vaultgallery.app.ui.screens.CookieWebViewScreen
import com.vaultgallery.app.ui.screens.CoverPickerSheet
import com.vaultgallery.app.ui.screens.DownloadScreen
import com.vaultgallery.app.ui.screens.DuplicateCleanerScreen
import com.vaultgallery.app.ui.screens.FavoritesScreen
import com.vaultgallery.app.ui.screens.GlobalSearchScreen
import com.vaultgallery.app.ui.screens.LanTransferScreen
import com.vaultgallery.app.ui.screens.LivePreviewSheet
import com.vaultgallery.app.ui.screens.LocalAiCenterScreen
import com.vaultgallery.app.ui.screens.LockScreen
import com.vaultgallery.app.ui.screens.MediaViewerScreen
import com.vaultgallery.app.ui.screens.PrivacyStorageScreen
import com.vaultgallery.app.ui.screens.SealMediaViewerScreen
import com.vaultgallery.app.ui.screens.SettingsScreen
import com.vaultgallery.app.ui.screens.SetupRestoreScreen
import com.vaultgallery.app.ui.screens.TaskCenterScreen
import com.vaultgallery.app.ui.screens.TikTokFeedScreen
import com.vaultgallery.app.ui.screens.TrashScreen
import com.vaultgallery.app.ui.screens.VaultGridScreen
import com.vaultgallery.app.ui.screens.VideoToolboxSheet
import com.vaultgallery.app.ui.theme.AdaptiveNavRail
import com.vaultgallery.app.ui.theme.DockDestination
import com.vaultgallery.app.ui.theme.FloatingGlassDock
import com.vaultgallery.app.ui.theme.VaultGalleryTheme
import com.vaultgallery.app.ui.theme.VaultTheme
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val vaultApp: VaultGalleryApp
        get() = application as VaultGalleryApp

    private val viewModel: VaultViewModel by viewModels {
        VaultViewModel.Factory(vaultApp.container)
    }

    private lateinit var panicSensorMonitor: PanicLockSensorMonitor
    private var pendingDriveAuthAction: DriveAuthAction = DriveAuthAction.CONNECT_AND_SYNC

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(50)
    ) { uris ->
        vaultApp.suppressAutoLock.set(false)
        if (uris.isNotEmpty()) {
            viewModel.importMediaUris(uris)
        }
    }

    private val driveConsentLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        vaultApp.suppressAutoLock.set(false)
        val parsed = vaultApp.container.driveAuthManager.parseAuthorizationIntent(result.data)
        viewModel.onDriveConsentResult(parsed, pendingDriveAuthAction)
    }

    private val deleteOriginalsLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        vaultApp.suppressAutoLock.set(false)
        if (result.resultCode == RESULT_OK) {
            Toast.makeText(this, "已从系统相册删除原文件", Toast.LENGTH_SHORT).show()
        }
    }

    private val allFilesPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        vaultApp.suppressAutoLock.set(false)
        viewModel.refreshSealFolder()
    }

    private val legacyStoragePermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        vaultApp.suppressAutoLock.set(false)
        viewModel.refreshSealFolder()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        enableEdgeToEdge()

        panicSensorMonitor = PanicLockSensorMonitor(this) {
            runOnUiThread {
                viewModel.lockVault()
            }
        }

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(useDarkTheme) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !useDarkTheme
                controller.isAppearanceLightNavigationBars = !useDarkTheme
            }

            VaultGalleryTheme(
                themeMode = settings.themeMode,
                oledPureBlack = settings.oledPureBlack,
            ) {
                val gateState by viewModel.gateState.collectAsStateWithLifecycle()
                val vaultMode by viewModel.vaultMode.collectAsStateWithLifecycle()
                val unifiedContinueWatching by viewModel.unifiedContinueWatching.collectAsStateWithLifecycle()
                val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                val filteredMedia by viewModel.filteredMedia.collectAsStateWithLifecycle()
                val folders by viewModel.folders.collectAsStateWithLifecycle()
                val selectedFolderId by viewModel.selectedFolderId.collectAsStateWithLifecycle()
                val filter by viewModel.filter.collectAsStateWithLifecycle()
                val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
                val durationFilter by viewModel.durationFilter.collectAsStateWithLifecycle()
                val taskCenterSummary by viewModel.taskCenterSummary.collectAsStateWithLifecycle()
                val libraryInitialized by viewModel.libraryInitialized.collectAsStateWithLifecycle()
                val reclaimableLocalBytes by viewModel.reclaimableLocalBytes.collectAsStateWithLifecycle()
                val remoteCacheBytes by viewModel.remoteCacheBytes.collectAsStateWithLifecycle()
                val importProgress by viewModel.importProgress.collectAsStateWithLifecycle()
                val syncState by viewModel.syncState.collectAsStateWithLifecycle()
                val biometricEnabled by viewModel.biometricEnabled.collectAsStateWithLifecycle()
                val decoyConfigured by viewModel.decoyConfigured.collectAsStateWithLifecycle()
                val isBusyAuth by viewModel.isBusyAuth.collectAsStateWithLifecycle()
                val authError by viewModel.authError.collectAsStateWithLifecycle()
                val cloudRestoreState by viewModel.restoreState.collectAsStateWithLifecycle()
                val sealScanResult by viewModel.sealScanResult.collectAsStateWithLifecycle()
                val isScanningSeal by viewModel.isScanningSeal.collectAsStateWithLifecycle()
                val allUnifiedLibraryItems by viewModel.allUnifiedLibraryItems.collectAsStateWithLifecycle()
                val filteredLibraryItems by viewModel.filteredLibraryItems.collectAsStateWithLifecycle()
                val localPlaybackProgress by viewModel.localPlaybackProgress.collectAsStateWithLifecycle()
                val feedVideos by viewModel.feedVideos.collectAsStateWithLifecycle()
                val feedSourceFilter by viewModel.feedSourceFilter.collectAsStateWithLifecycle()
                val customFeedLabel by viewModel.customFeedLabel.collectAsStateWithLifecycle()
                val pendingFeedStartKey by viewModel.pendingFeedStartKey.collectAsStateWithLifecycle()
                val favoriteVideos by viewModel.favoriteVideos.collectAsStateWithLifecycle()
                val downloadTasks by viewModel.downloadTasks.collectAsStateWithLifecycle()
                val ytDlpVersion by viewModel.ytDlpVersion.collectAsStateWithLifecycle()
                val isUpdatingYtDlp by viewModel.isUpdatingYtDlp.collectAsStateWithLifecycle()
                val videoPreview by viewModel.videoPreview.collectAsStateWithLifecycle()
                val isFetchingPreview by viewModel.isFetchingPreview.collectAsStateWithLifecycle()
                val previewError by viewModel.previewError.collectAsStateWithLifecycle()
                val sealTmpJunkSummary by viewModel.sealTmpJunkSummary.collectAsStateWithLifecycle()

                val isDecoyMode = vaultMode == VaultMode.DECOY
                val snackbarHostState = remember { SnackbarHostState() }
                val coroutineScope = rememberCoroutineScope()
                var pendingDeleteUris by remember { mutableStateOf<List<Uri>?>(null) }
                var currentDisguise by remember {
                    mutableStateOf(AppIconDisguiseManager.getCurrentPreset(this@MainActivity))
                }

                // Bind Panic Lock accelerometer sensor cleanly to foreground lifecycle
                val lifecycleOwner = LocalLifecycleOwner.current
                var isResumed by remember { mutableStateOf(true) }
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> isResumed = true
                            Lifecycle.Event.ON_PAUSE -> {
                                isResumed = false
                                panicSensorMonitor.stop()
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        panicSensorMonitor.stop()
                    }
                }

                LaunchedEffect(isResumed, gateState, settings.panicShakeEnabled, settings.panicFlipFaceDownEnabled) {
                    panicSensorMonitor.update(
                        active = isResumed && gateState == VaultGateState.UNLOCKED,
                        shake = settings.panicShakeEnabled,
                        flipFaceDown = settings.panicFlipFaceDownEnabled,
                    )
                }

                // Apply or clear FLAG_SECURE dynamically
                LaunchedEffect(settings.flagSecureEnabled) {
                    if (settings.flagSecureEnabled) {
                        window.setFlags(
                            WindowManager.LayoutParams.FLAG_SECURE,
                            WindowManager.LayoutParams.FLAG_SECURE,
                        )
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }

                // Collect one-shot UI events
                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is VaultUiEvent.ShowMessage -> {
                                snackbarHostState.showSnackbar(event.text)
                            }
                            is VaultUiEvent.LaunchDriveConsent -> {
                                pendingDriveAuthAction = event.action
                                vaultApp.suppressAutoLock.set(true)
                                val req = IntentSenderRequest.Builder(event.pendingIntent).build()
                                driveConsentLauncher.launch(req)
                            }
                            is VaultUiEvent.AskDeleteOriginalUris -> {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    pendingDeleteUris = event.uris
                                }
                            }
                        }
                    }
                }

                when (gateState) {
                    VaultGateState.NEEDS_SETUP -> {
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentColor = VaultTheme.colors.textPrimary,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                        ) { pad ->
                            Box(modifier = Modifier.fillMaxSize().padding(pad)) {
                                SetupRestoreScreen(
                                    isBusy = isBusyAuth,
                                    authError = authError,
                                    restoreState = cloudRestoreState,
                                    onCreateVault = { viewModel.createNewVault(it) },
                                    onCheckCloudBackup = {
                                        viewModel.startDriveAuth(DriveAuthAction.RESTORE_LOOKUP)
                                    },
                                    onConfirmCloudRestore = { viewModel.confirmCloudRestore(it) },
                                    onClearError = { viewModel.clearAuthError() },
                                )
                            }
                        }
                    }

                    VaultGateState.LOCKED -> {
                        var forcePasswordTrigger by remember { mutableIntStateOf(0) }
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentColor = VaultTheme.colors.textPrimary,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                        ) { pad ->
                            Box(modifier = Modifier.fillMaxSize().padding(pad)) {
                                LockScreen(
                                    isBusy = isBusyAuth,
                                    authError = authError,
                                    biometricEnabled = biometricEnabled,
                                    lastUnlockMethod = settings.lastUnlockMethod,
                                    settingsLoaded = settingsLoaded,
                                    forcePasswordTrigger = forcePasswordTrigger,
                                    onUnlockWithPassword = { viewModel.unlockWithPassword(it) },
                                    onTriggerBiometric = {
                                        promptBiometricUnlock(
                                            onFallbackToPassword = { forcePasswordTrigger++ },
                                            onError = { msg ->
                                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                            },
                                        )
                                    },
                                    onClearError = { viewModel.clearAuthError() },
                                )
                            }
                        }
                    }

                    VaultGateState.UNLOCKED -> {
                        val navController = rememberNavController()
                        val navBackStackEntry by navController.currentBackStackEntryAsState()
                        val currentRoute = navBackStackEntry?.destination?.route
                        val isTopLevelTab = currentRoute in setOf("grid", "feed", "favorites", "download")
                        var feedImmersiveHidden by remember { mutableStateOf(false) }

                        LaunchedEffect(currentRoute) {
                            if (currentRoute != "feed") {
                                feedImmersiveHidden = false
                            }
                        }

                        // Keep status & nav bar icons crisp over the fullscreen black TikTok feed and media viewers
                        LaunchedEffect(useDarkTheme, currentRoute) {
                            val controller = WindowCompat.getInsetsController(window, window.decorView)
                            val isDarkFullscreenRoute = currentRoute == "feed" ||
                                currentRoute?.startsWith("viewer/") == true ||
                                currentRoute?.startsWith("seal_viewer/") == true
                            val darkBars = useDarkTheme || isDarkFullscreenRoute
                            controller.isAppearanceLightStatusBars = !darkBars
                            controller.isAppearanceLightNavigationBars = !darkBars
                        }

                        val favoriteCount = favoriteVideos.size
                        val activeDownloadCount = remember(downloadTasks) {
                            downloadTasks.count { it.status.isActive }
                        }
                        val dockDestinations = remember(favoriteCount, activeDownloadCount) {
                            listOf(
                                DockDestination(
                                    route = "grid",
                                    label = "影库",
                                    icon = Icons.Default.VideoLibrary,
                                ),
                                DockDestination(
                                    route = "feed",
                                    label = "沉浸刷",
                                    icon = Icons.Default.PlayCircle,
                                ),
                                DockDestination(
                                    route = "favorites",
                                    label = "喜欢",
                                    icon = Icons.Default.Favorite,
                                    badgeCount = favoriteCount,
                                ),
                                DockDestination(
                                    route = "download",
                                    label = "下载",
                                    icon = Icons.Default.Download,
                                    badgeCount = activeDownloadCount,
                                ),
                            )
                        }

                        fun navigateToTopTab(route: String) {
                            navController.navigate(route) {
                                popUpTo("grid") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }

                        fun openSettingsPage() {
                            navController.navigate("settings") {
                                launchSingleTop = true
                            }
                        }

                        fun openCookieLoginPage(initialUrl: String = "https://x.com/i/flow/login") {
                            val encoded = Uri.encode(initialUrl)
                            navController.navigate("cookie_login?url=$encoded") {
                                launchSingleTop = true
                            }
                        }

                        fun openTaskCenterPage() {
                            navController.navigate("tasks") {
                                launchSingleTop = true
                            }
                        }

                        fun openSearchPage(initialQuery: String = "") {
                            val encoded = Uri.encode(initialQuery)
                            navController.navigate("search?q=$encoded") {
                                launchSingleTop = true
                            }
                        }

                        fun openPrivacyStoragePage() {
                            navController.navigate("privacy_storage") {
                                launchSingleTop = true
                            }
                        }

                        fun openBackupRecoveryPage() {
                            navController.navigate("backup_recovery") {
                                launchSingleTop = true
                            }
                        }

                        fun openTrashPage() {
                            navController.navigate("trash") {
                                launchSingleTop = true
                            }
                        }

                        fun openDuplicatesPage() {
                            navController.navigate("duplicates") {
                                launchSingleTop = true
                            }
                        }

                        fun openLocalAiPage() {
                            navController.navigate("local_ai") {
                                launchSingleTop = true
                            }
                        }

                        fun openLanTransferPage() {
                            navController.navigate("lan_transfer") {
                                launchSingleTop = true
                            }
                        }

                        var coverPickerTarget by remember { mutableStateOf<VaultMediaEntity?>(null) }
                        var livePreviewTarget by remember { mutableStateOf<UnifiedLibraryItem?>(null) }
                        var toolboxTarget by remember { mutableStateOf<UnifiedLibraryItem?>(null) }
                        var similarHitsDialog by remember { mutableStateOf<List<AiSemanticSearchHit>?>(null) }
                        var clipboardSniffedUrl by remember { mutableStateOf<String?>(null) }
                        var lastDismissedClipUrl by remember { mutableStateOf<String?>(null) }

                        // Silent clipboard video-link sniffer (strictly disabled in Decoy mode; waits 260ms for Android 12+ focus)
                        LaunchedEffect(isResumed, isDecoyMode) {
                            if (!isResumed || isDecoyMode) return@LaunchedEffect
                            kotlinx.coroutines.delay(260L)
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@LaunchedEffect
                            val clipText = runCatching {
                                cm.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString()
                            }.getOrNull().orEmpty()
                            val candidate = UrlExtractor.extractFirstUrl(clipText)
                            if (candidate != null &&
                                !UrlExtractor.isRootDomainOnly(candidate) &&
                                MediaOrganizeUtils.detectSourcePlatformTag(candidate) != null &&
                                candidate != lastDismissedClipUrl &&
                                downloadTasks.none { it.url == candidate && it.status.isActive }
                            ) {
                                clipboardSniffedUrl = candidate
                            }
                        }

                        fun launchFindSimilar(mediaKey: String) {
                            viewModel.findSimilarMedia(mediaKey) { hits ->
                                if (hits.isEmpty()) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("暂未找到相似画面（可先前往「本地 AI 智能中心」完成离线索引）")
                                    }
                                } else {
                                    similarHitsDialog = hits
                                }
                            }
                        }

                        val screenWidthDp = LocalConfiguration.current.screenWidthDp
                        val useNavRail = screenWidthDp >= 600

                        fun openVaultOrSealInProPlayer(
                            vault: com.vaultgallery.app.data.VaultMediaEntity?,
                            seal: com.vaultgallery.app.data.SealMediaFile?,
                        ) {
                            when {
                                vault != null -> navController.navigate("viewer/${vault.id}")
                                seal != null -> {
                                    val idx = sealScanResult?.items?.indexOfFirst { it.path == seal.path } ?: -1
                                    if (idx >= 0) {
                                        navController.navigate("seal_viewer/$idx")
                                    }
                                }
                            }
                        }

                        val showNavChrome = isTopLevelTab && !(currentRoute == "feed" && feedImmersiveHidden)
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (useNavRail && showNavChrome) {
                                AdaptiveNavRail(
                                    destinations = dockDestinations,
                                    currentRoute = currentRoute,
                                    onNavigate = { route -> navigateToTopTab(route) },
                                )
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                Scaffold(
                                    containerColor = Color.Transparent,
                                    contentColor = VaultTheme.colors.textPrimary,
                                    snackbarHost = {
                                        SnackbarHost(
                                            hostState = snackbarHostState,
                                            modifier = Modifier.padding(bottom = if (isTopLevelTab && !useNavRail) 76.dp else 0.dp),
                                        )
                                    },
                                ) { _ ->
                                    NavHost(
                                        navController = navController,
                                        startDestination = "grid",
                                        enterTransition = { fadeIn(animationSpec = tween(180)) },
                                        exitTransition = { fadeOut(animationSpec = tween(160)) },
                                        popEnterTransition = { fadeIn(animationSpec = tween(160)) },
                                        popExitTransition = { fadeOut(animationSpec = tween(160)) },
                                    ) {
                                        composable("grid") {
                                            VaultGridScreen(
                                                items = filteredLibraryItems,
                                                allUnifiedItems = allUnifiedLibraryItems,
                                                continueWatchingItems = unifiedContinueWatching,
                                                searchQuery = searchQuery,
                                                folders = folders,
                                                selectedFolderId = selectedFolderId,
                                                filter = filter,
                                                sortOrder = sortOrder,
                                                durationFilter = durationFilter,
                                                layoutMode = settings.layoutMode,
                                                swipeActionsEnabled = settings.swipeActionsEnabled,
                                                livePreviewEnabled = settings.livePreviewEnabled,
                                                reclaimableLocalBytes = reclaimableLocalBytes,
                                                importProgress = importProgress,
                                                syncState = syncState,
                                                activeDownloadCount = activeDownloadCount,
                                                taskSummary = taskCenterSummary,
                                                driveConnected = settings.driveConnected,
                                                isDecoyMode = isDecoyMode,
                                                sealScanResult = sealScanResult,
                                                isScanningSeal = isScanningSeal,
                                                sealDirectoryPath = settings.sealDirectoryPath,
                                                sealBannerDismissedCount = settings.sealBannerDismissedCount,
                                                defaultDeleteSealAfterImport = settings.deleteSealOriginalAfterImport,
                                                imageLoader = vaultApp.container.imageLoader,
                                                thumbFileFor = { id ->
                                                    vaultApp.container.repository.getEncryptedThumbFile(id)
                                                },
                                                onOpenSettings = { openSettingsPage() },
                                                onOpenDownloads = { navigateToTopTab("download") },
                                                onOpenSearch = { openSearchPage() },
                                                onOpenTaskCenter = { openTaskCenterPage() },
                                                onOpenBackupCenter = { openBackupRecoveryPage() },
                                                onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                                onSelectFolder = { viewModel.selectFolder(it) },
                                                onCreateFolder = { viewModel.createFolder(it) },
                                                onDeleteFolder = { viewModel.deleteFolder(it) },
                                                onFilterChange = { viewModel.setFilter(it) },
                                                onSortChange = { viewModel.setSortOrder(it) },
                                                onDurationFilterChange = { viewModel.setDurationFilter(it) },
                                            onCycleLayoutMode = { viewModel.cycleLayoutMode() },
                                            onSetLayoutMode = { viewModel.setLayoutMode(it) },
                                            onEditCover = { entity -> coverPickerTarget = entity },
                                            onLivePreview = { item -> livePreviewTarget = item },
                                            onFindSimilar = { item -> launchFindSimilar(item.key) },
                                            onImportClick = { launchPhotoPicker() },
                                            onRefreshSeal = { viewModel.refreshSealFolder() },
                                            onDismissSealBanner = { count -> viewModel.dismissSealBanner(count) },
                                            onRequestAllFilesPermission = { requestAllFilesPermission() },
                                            onChangeSealPath = { viewModel.updateSealDirectoryPath(it) },
                                            onImportSealItems = { items, deleteOrig ->
                                                viewModel.importSealFilesToVault(items, deleteOrig)
                                            },
                                            onSyncClick = { viewModel.syncNow() },
                                            onFreeSpaceClick = { viewModel.freeAllSyncedLocalSpace() },
                                            onItemClick = { unified ->
                                                openVaultOrSealInProPlayer(unified.vaultEntity, unified.sealFile)
                                            },
                                            onRestartPlayback = { item ->
                                                viewModel.resetUnifiedPlaybackPosition(item)
                                                openVaultOrSealInProPlayer(item.vaultEntity, item.sealFile)
                                            },
                                            onToggleSingleFavorite = { viewModel.toggleUnifiedLibraryFavorite(it) },
                                            onBatchFavorite = { items, fav ->
                                                viewModel.setUnifiedFavoriteBatch(items, fav)
                                            },
                                            onBatchMoveFolder = { items, fId ->
                                                viewModel.moveItemsToFolder(items, fId)
                                            },
                                            onBatchUpdateTags = { items, tags ->
                                                viewModel.updateTagsBatch(items, tags)
                                            },
                                            onBatchModifyTags = { items, rawTags, mode ->
                                                viewModel.batchModifyTags(items, rawTags, mode)
                                            },
                                            onBatchCleanFilenames = { items ->
                                                viewModel.batchCleanFilenames(items)
                                            },
                                            onLaunchFilteredFeed = { label, keys ->
                                                viewModel.openScopedKeysInFeed(label, keys)
                                                navigateToTopTab("feed")
                                            },
                                            onOpenVideoToolbox = { item -> toolboxTarget = item },
                                            onBatchExport = { viewModel.exportMedia(it) },
                                            onBatchDelete = { viewModel.deleteUnifiedItems(it) },
                                            onBatchTrash = { list, perm -> viewModel.moveUnifiedItemsToTrash(list, perm) },
                                            onRenameItem = { item, newName -> viewModel.renameUnifiedItem(item, newName) },
                                            onLockClick = { viewModel.lockVault() },
                                        )
                                    }

                                    composable("feed") {
                                        TikTokFeedScreen(
                                            videos = feedVideos,
                                            sourceFilter = feedSourceFilter,
                                            customFeedLabel = customFeedLabel,
                                            startVideoKey = pendingFeedStartKey,
                                            shuffleMode = settings.feedShuffleMode,
                                            autoScrollNext = settings.feedAutoScrollNext,
                                            fillScreen = settings.feedFillScreen,
                                            isImmersiveHidden = feedImmersiveHidden,
                                            settings = settings,
                                            sealScanResult = sealScanResult,
                                            isScanningSeal = isScanningSeal,
                                            isDecoyMode = isDecoyMode,
                                            container = vaultApp.container,
                                            onConsumeStartKey = { viewModel.consumePendingFeedStartKey() },
                                            onClearCustomFeed = { viewModel.clearCustomFeed() },
                                            onImmersiveHiddenChange = { feedImmersiveHidden = it },
                                            onSelectSourceFilter = { viewModel.setFeedSourceFilter(it) },
                                            onToggleShuffleMode = { viewModel.setFeedShuffleMode(it) },
                                            onToggleAutoScrollNext = { viewModel.setFeedAutoScrollNext(it) },
                                            onToggleFillScreen = { viewModel.setFeedFillScreen(it) },
                                            onToggleFavorite = { viewModel.toggleUnifiedFavorite(it) },
                                            onSetFavorite = { item, fav -> viewModel.setUnifiedFavorite(item, fav) },
                                            onImportSealToVault = { sealFile ->
                                                viewModel.importSealFilesToVault(
                                                    items = listOf(sealFile),
                                                    deleteOriginals = settings.deleteSealOriginalAfterImport,
                                                )
                                            },
                                            onOpenFullPlayer = { video ->
                                                openVaultOrSealInProPlayer(video.vaultEntity, video.sealFile)
                                            },
                                            onRequestAllFilesPermission = { requestAllFilesPermission() },
                                            onRefreshSeal = { viewModel.refreshSealFolder() },
                                            onLockClick = { viewModel.lockVault() },
                                        )
                                    }

                                    composable("favorites") {
                                        FavoritesScreen(
                                            favorites = favoriteVideos,
                                            isLoaded = libraryInitialized,
                                            imageLoader = vaultApp.container.imageLoader,
                                            thumbFileFor = { id ->
                                                vaultApp.container.repository.getEncryptedThumbFile(id)
                                            },
                                            onOpenSettings = { openSettingsPage() },
                                            onPosterClickOpenInFeed = { video ->
                                                viewModel.openInFeed(
                                                    source = FeedSourceFilter.FAVORITES,
                                                    startVideoKey = video.key,
                                                    shuffle = false,
                                                )
                                                navigateToTopTab("feed")
                                            },
                                            onOpenInCinemaPlayer = { video ->
                                                openVaultOrSealInProPlayer(video.vaultEntity, video.sealFile)
                                            },
                                            onToggleFavorite = { viewModel.toggleUnifiedFavorite(it) },
                                            onSetFavorite = { item, fav -> viewModel.setUnifiedFavorite(item, fav) },
                                            onPlayAllInFeed = { shuffle ->
                                                viewModel.openFavoritesInFeed(shuffle = shuffle)
                                                navigateToTopTab("feed")
                                            },
                                            onGoToFeed = { navigateToTopTab("feed") },
                                            onLockClick = { viewModel.lockVault() },
                                        )
                                    }

                                    composable("download") {
                                        DownloadScreen(
                                            tasks = downloadTasks,
                                            settings = settings,
                                            ytDlpVersion = ytDlpVersion,
                                            isUpdatingYtDlp = isUpdatingYtDlp,
                                            videoPreview = videoPreview,
                                            isFetchingPreview = isFetchingPreview,
                                            previewError = previewError,
                                            isDecoyMode = isDecoyMode,
                                            imageLoader = vaultApp.container.imageLoader,
                                            onOpenSettings = { openSettingsPage() },
                                            onOpenCookieLogin = { openCookieLoginPage() },
                                            onOpenCookieLoginForSite = { loginUrl -> openCookieLoginPage(loginUrl) },
                                            onOpenTaskCenter = { openTaskCenterPage() },
                                            onRefreshVersion = { viewModel.refreshYtDlpVersion() },
                                            onUpdateYtDlp = { viewModel.updateYtDlpKernel() },
                                            onRestoreBundledYtDlp = { viewModel.restoreBundledYtDlpKernel() },
                                            onImportCookiesFile = { viewModel.importCookiesFileContent(it) },
                                            onFetchPreview = { viewModel.fetchVideoPreview(it) },
                                            onClearPreview = { viewModel.clearVideoPreview() },
                                            onEnqueueDownload = { text, quality, autoEnc, fmtId, title ->
                                                viewModel.enqueueDownload(text, quality, autoEnc, fmtId, title)
                                            },
                                            onCancelTask = { viewModel.cancelDownload(it) },
                                            onRetryTask = { viewModel.retryDownload(it) },
                                            onRemoveTask = { viewModel.removeDownload(it) },
                                            onClearFinished = { viewModel.clearFinishedDownloads() },
                                            onPlayDownloadedFile = { filePath ->
                                                if (filePath.startsWith("vault:")) {
                                                    navController.navigate("viewer/${filePath.removePrefix("vault:")}")
                                                } else {
                                                    val idx = sealScanResult?.items?.indexOfFirst { it.path == filePath } ?: -1
                                                    if (idx >= 0) {
                                                        navController.navigate("seal_viewer/$idx")
                                                    } else {
                                                        viewModel.refreshSealFolder()
                                                        navigateToTopTab("grid")
                                                    }
                                                }
                                            },
                                            onToggleAria2c = { viewModel.setDownloadUseAria2c(it) },
                                            onToggleQuickDownloadAutoStart = { viewModel.setQuickDownloadAutoStart(it) },
                                            onToggleDownloadSubtitles = { viewModel.setDownloadSubtitlesEnabled(it) },
                                            onSaveAdvancedConfig = { cookies, proxy, ua, args ->
                                                viewModel.saveDownloadAdvancedSettings(cookies, proxy, ua, args)
                                            },
                                            onClearCookies = { viewModel.clearDownloadCookies() },
                                            onLockClick = { viewModel.lockVault() },
                                        )
                                    }

                                    composable(
                                        route = "cookie_login?url={url}",
                                        arguments = listOf(
                                            navArgument("url") {
                                                type = NavType.StringType
                                                defaultValue = "https://x.com/i/flow/login"
                                            }
                                        ),
                                    ) { backStackEntry ->
                                        val initUrl = backStackEntry.arguments?.getString("url")
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "https://x.com/i/flow/login"
                                        CookieWebViewScreen(
                                            initialUrl = initUrl,
                                            existingCookiesText = settings.downloadCookiesText,
                                            onCookiesSaved = { cookies, ua, count, domains ->
                                                viewModel.saveExtractedCookies(cookies, ua, count, domains)
                                                navController.popBackStack()
                                            },
                                            onBack = { navController.popBackStack() },
                                        )
                                    }

                                    composable(
                                        route = "viewer/{mediaId}?seekMs={seekMs}",
                                        arguments = listOf(
                                            navArgument("mediaId") { type = NavType.StringType },
                                            navArgument("seekMs") {
                                                type = NavType.LongType
                                                defaultValue = -1L
                                            },
                                        ),
                                    ) { backStackEntry ->
                                        val mediaId = backStackEntry.arguments?.getString("mediaId").orEmpty()
                                        val seekMs = backStackEntry.arguments?.getLong("seekMs") ?: -1L
                                        val itemFlow = remember(mediaId) {
                                            vaultApp.container.repository.observeById(mediaId)
                                        }
                                        val item by itemFlow.collectAsStateWithLifecycle(initialValue = null)
                                        val bookmarksFlow = remember(mediaId) {
                                            viewModel.observeBookmarks(mediaId)
                                        }
                                        val bookmarks by bookmarksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                                        val mediaFile = remember(mediaId) {
                                            vaultApp.container.repository.getEncryptedMediaFile(mediaId)
                                        }
                                        val thumbFile = remember(mediaId) {
                                            vaultApp.container.repository.getEncryptedThumbFile(mediaId)
                                        }

                                        MediaViewerScreen(
                                            item = item,
                                            playlist = filteredMedia,
                                            encryptedMediaFile = mediaFile,
                                            encryptedThumbFile = thumbFile,
                                            settings = settings,
                                            container = vaultApp.container,
                                            initialSeekOverrideMs = seekMs,
                                            bookmarks = bookmarks,
                                            onAddBookmark = { pos, label -> viewModel.addBookmark(mediaId, pos, label) },
                                            onDeleteBookmark = { bmId -> viewModel.deleteBookmark(bmId) },
                                            onSetCoverFrame = { mediaItem, posMs ->
                                                viewModel.setCustomCoverFromFrame(mediaItem.id, posMs)
                                            },
                                            onFindSimilar = { mediaItem ->
                                                launchFindSimilar("vault:${mediaItem.id}")
                                            },
                                            onNavigateToItem = { targetId ->
                                                navController.navigate("viewer/$targetId") {
                                                    popUpTo("viewer/$mediaId?seekMs={seekMs}") { inclusive = true }
                                                }
                                            },
                                            onBack = { navController.popBackStack() },
                                            onPanicLock = { viewModel.lockVault() },
                                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                                            onSavePosition = { id, pos, dur ->
                                                viewModel.savePlaybackPosition(id, pos, dur)
                                            },
                                            onCaptureEncryptedFrame = { mediaItem, posMs ->
                                                viewModel.captureEncryptedVideoFrame(mediaItem, posMs)
                                            },
                                            onDownloadCloud = { mediaItem, onProg, onDone ->
                                                viewModel.downloadCloudItem(mediaItem, onProg, onDone)
                                            },
                                            onExport = { viewModel.exportMedia(listOf(it)) },
                                            onDeleteLocalOnly = { viewModel.deleteLocalCopyOnly(it) },
                                            onDeleteCompletely = { viewModel.deleteItemsCompletely(listOf(it)) },
                                            onUpdateSubtitleSize = { viewModel.setSubtitleSize(it) },
                                            onUpdateSubtitleColor = { viewModel.setSubtitleColor(it) },
                                            onUpdateSubtitleBg = { viewModel.setSubtitleBg(it) },
                                            onUpdateSubtitleOutline = { viewModel.setSubtitleOutlineEnabled(it) },
                                            onDismissGestureHint = { viewModel.markGestureHintSeen() },
                                        )
                                    }

                                    composable(
                                        route = "seal_viewer/{index}?seekMs={seekMs}",
                                        arguments = listOf(
                                            navArgument("index") { type = NavType.IntType },
                                            navArgument("seekMs") {
                                                type = NavType.LongType
                                                defaultValue = -1L
                                            },
                                        ),
                                    ) { backStackEntry ->
                                        val idx = backStackEntry.arguments?.getInt("index") ?: 0
                                        val seekMs = backStackEntry.arguments?.getLong("seekMs") ?: -1L
                                        val list = sealScanResult?.items.orEmpty()
                                        val currentItem = list.getOrNull(idx)
                                        val effectiveInitPos = if (seekMs >= 0L) {
                                            seekMs
                                        } else {
                                            currentItem?.let { localPlaybackProgress[it.path]?.positionMs } ?: 0L
                                        }

                                        SealMediaViewerScreen(
                                            item = currentItem,
                                            playlist = list,
                                            settings = settings,
                                            container = vaultApp.container,
                                            initialPositionMs = effectiveInitPos,
                                            onSavePosition = { path, posMs, durMs ->
                                                viewModel.saveSealPlaybackPosition(path, posMs, durMs)
                                            },
                                            onSelectIndex = { targetIdx ->
                                                navController.navigate("seal_viewer/$targetIdx") {
                                                    popUpTo("seal_viewer/$idx?seekMs={seekMs}") { inclusive = true }
                                                }
                                            },
                                            onBack = { navController.popBackStack() },
                                            onPanicLock = { viewModel.lockVault() },
                                            onToggleFavorite = { viewModel.toggleSealFavorite(it) },
                                            onImportToVault = { sealItem, deleteOrig ->
                                                viewModel.importSealFilesToVault(listOf(sealItem), deleteOrig)
                                            },
                                            onCaptureToVault = { sealItem, posMs ->
                                                viewModel.captureSealVideoFrameToVault(sealItem, posMs)
                                            },
                                            onDeleteSealFile = { sealItem ->
                                                viewModel.deleteSealFiles(listOf(sealItem))
                                            },
                                            onUpdateSubtitleSize = { viewModel.setSubtitleSize(it) },
                                            onUpdateSubtitleColor = { viewModel.setSubtitleColor(it) },
                                            onUpdateSubtitleBg = { viewModel.setSubtitleBg(it) },
                                            onUpdateSubtitleOutline = { viewModel.setSubtitleOutlineEnabled(it) },
                                            onDismissGestureHint = { viewModel.markGestureHintSeen() },
                                        )
                                    }

                                    composable("settings") {
                                        SettingsScreen(
                                            settings = settings,
                                            syncState = syncState,
                                            remoteCacheBytes = remoteCacheBytes,
                                            sealTmpJunkSummary = sealTmpJunkSummary,
                                            biometricEnabled = biometricEnabled,
                                            biometricHardwareAvailable = isStrongBiometricAvailable(),
                                            isDecoyMode = isDecoyMode,
                                            decoyConfigured = decoyConfigured,
                                            currentDisguise = currentDisguise,
                                            onSetThemeMode = { viewModel.setThemeMode(it) },
                                            onToggleOledPureBlack = { viewModel.setOledPureBlack(it) },
                                            onToggleSwipeActions = { viewModel.setSwipeActionsEnabled(it) },
                                            onToggleLivePreview = { viewModel.setLivePreviewEnabled(it) },
                                            onToggleFeedOneHanded = { viewModel.setFeedOneHandedMode(it) },
                                            onRefreshCacheSize = {
                                                viewModel.refreshRemoteCacheSize()
                                                viewModel.refreshSealTmpJunk()
                                            },
                                            onConnectOrSyncDrive = { viewModel.syncNow() },
                                            onToggleAutoBackup = { viewModel.setAutoBackupEnabled(it) },
                                            onToggleWifiOnly = { viewModel.setWifiOnlyBackup(it) },
                                            onSetDoubleTapSeekSec = { viewModel.setDoubleTapSeekSeconds(it) },
                                            onSetLongPressSpeed = { viewModel.setLongPressSpeed(it) },
                                            onToggleAutoRotateVideo = { viewModel.setAutoRotateVideo(it) },
                                            onToggleGestureBrightness = { viewModel.setGestureBrightnessEnabled(it) },
                                            onToggleGestureVolume = { viewModel.setGestureVolumeEnabled(it) },
                                            onToggleGestureSeek = { viewModel.setGestureSeekEnabled(it) },
                                            onToggleGestureLongPress = { viewModel.setGestureLongPressEnabled(it) },
                                            onSetSubtitleSize = { viewModel.setSubtitleSize(it) },
                                            onSetSubtitleColor = { viewModel.setSubtitleColor(it) },
                                            onSetSubtitleBg = { viewModel.setSubtitleBg(it) },
                                            onToggleSubtitleOutline = { viewModel.setSubtitleOutlineEnabled(it) },
                                            onSetRemoteCacheLimitMb = { viewModel.setRemoteCacheLimitMb(it) },
                                            onClearRemoteCache = { viewModel.clearRemoteCache() },
                                            onOpenCookieLogin = { openCookieLoginPage() },
                                            onClearDownloadCookies = { viewModel.clearDownloadCookies() },
                                            onToggleDownloadCookiesEnabled = { viewModel.setDownloadCookiesEnabled(it) },
                                            onToggleDownloadForceIpv4 = { viewModel.setDownloadForceIpv4(it) },
                                            onSetDownloadConcurrentFragments = { viewModel.setDownloadConcurrentFragments(it) },
                                            onToggleDownloadUseArchive = { viewModel.setDownloadUseArchive(it) },
                                            onCleanSealTmpJunk = { viewModel.cleanSealTmpJunk() },
                                            onToggleIncludeSealTmp = { viewModel.setIncludeSealTmp(it) },
                                            onToggleDeleteSealAfterImport = {
                                                viewModel.setDeleteSealOriginalAfterImport(it)
                                            },
                                            onRequestAllFilesPermission = { requestAllFilesPermission() },
                                            onToggleBiometric = { enable ->
                                                if (enable) {
                                                    promptBiometricEnroll(
                                                        onDone = { msg ->
                                                            coroutineScope.launch {
                                                                snackbarHostState.showSnackbar(msg)
                                                            }
                                                        }
                                                    )
                                                } else {
                                                    viewModel.disableBiometric()
                                                    coroutineScope.launch {
                                                        snackbarHostState.showSnackbar("已关闭生物识别解锁")
                                                    }
                                                }
                                            },
                                            onToggleAutoLock = { viewModel.setAutoLockOnBackground(it) },
                                            onSetBackgroundLockGraceMinutes = { viewModel.setBackgroundLockGraceMinutes(it) },
                                            onToggleFlagSecure = { viewModel.setFlagSecureEnabled(it) },
                                            onTogglePanicShake = { viewModel.setPanicShakeEnabled(it) },
                                            onTogglePanicFlip = { viewModel.setPanicFlipFaceDownEnabled(it) },
                                            onApplyDisguise = { preset ->
                                                AppIconDisguiseManager.applyPreset(this@MainActivity, preset)
                                                currentDisguise = preset
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("桌面图标已切换为「${preset.displayName}」，数秒后生效")
                                                }
                                            },
                                            onConfigureDecoyPassword = { decoyPwd, cb ->
                                                viewModel.configureDecoyPassword(decoyPwd) { ok, msg ->
                                                    cb(ok, msg)
                                                    if (ok) {
                                                        coroutineScope.launch {
                                                            snackbarHostState.showSnackbar(msg)
                                                        }
                                                    }
                                                }
                                            },
                                            onDisableDecoyVault = { viewModel.disableDecoyVault() },
                                            onChangePassword = { cur, next, cb ->
                                                viewModel.changeMasterPassword(cur, next) { ok, msg ->
                                                    cb(ok, msg)
                                                    if (ok) {
                                                        coroutineScope.launch {
                                                            snackbarHostState.showSnackbar(msg)
                                                        }
                                                    }
                                                }
                                            },
                                            onOpenPrivacyStorage = { openPrivacyStoragePage() },
                                            onOpenBackupRecovery = { openBackupRecoveryPage() },
                                            onOpenTaskCenter = { openTaskCenterPage() },
                                            onOpenTrash = { openTrashPage() },
                                            onOpenDuplicates = { openDuplicatesPage() },
                                            onOpenLocalAi = { openLocalAiPage() },
                                            onOpenLanTransfer = { openLanTransferPage() },
                                            onBack = { navController.popBackStack() },
                                            onLockClick = { viewModel.lockVault() },
                                        )
                                    }

                                    composable("tasks") {
                                        TaskCenterScreen(
                                            viewModel = viewModel,
                                            onBack = { navController.popBackStack() },
                                            onOpenBackupCenter = { openBackupRecoveryPage() },
                                            onOpenDownloadTab = {
                                                navController.popBackStack()
                                                navigateToTopTab("download")
                                            },
                                        )
                                    }

                                    composable(
                                        route = "search?q={q}",
                                        arguments = listOf(
                                            navArgument("q") {
                                                type = NavType.StringType
                                                defaultValue = ""
                                            }
                                        ),
                                    ) { backStackEntry ->
                                        val initialQ = backStackEntry.arguments?.getString("q").orEmpty()
                                        GlobalSearchScreen(
                                            viewModel = viewModel,
                                            initialQuery = initialQ,
                                            onBack = { navController.popBackStack() },
                                            onOpenVaultMedia = { mediaId, seekMs ->
                                                if (seekMs > 0L) {
                                                    navController.navigate("viewer/$mediaId?seekMs=$seekMs")
                                                } else {
                                                    navController.navigate("viewer/$mediaId")
                                                }
                                            },
                                            onOpenSealMedia = { path, seekMs ->
                                                val idx = sealScanResult?.items?.indexOfFirst { it.path == path } ?: -1
                                                if (idx >= 0) {
                                                    if (seekMs > 0L) {
                                                        navController.navigate("seal_viewer/$idx?seekMs=$seekMs")
                                                    } else {
                                                        navController.navigate("seal_viewer/$idx")
                                                    }
                                                }
                                            },
                                            onSelectFolderAndReturn = { folderId ->
                                                viewModel.selectFolder(folderId)
                                                navController.popBackStack()
                                            },
                                            onOpenAiCenter = { openLocalAiPage() },
                                            onPlayKeysInFeed = { label, keys ->
                                                viewModel.openScopedKeysInFeed(label, keys)
                                                navController.popBackStack()
                                                navigateToTopTab("feed")
                                            },
                                        )
                                    }

                                    composable("privacy_storage") {
                                        PrivacyStorageScreen(
                                            viewModel = viewModel,
                                            onBack = { navController.popBackStack() },
                                            onOpenBackupCenter = { openBackupRecoveryPage() },
                                            onOpenTrash = { openTrashPage() },
                                            onOpenDuplicates = { openDuplicatesPage() },
                                        )
                                    }

                                    composable("backup_recovery") {
                                        BackupRecoveryScreen(
                                            viewModel = viewModel,
                                            onBack = { navController.popBackStack() },
                                        )
                                    }

                                    composable("trash") {
                                        TrashScreen(
                                            viewModel = viewModel,
                                            imageLoader = vaultApp.container.imageLoader,
                                            thumbFileFor = { id ->
                                                vaultApp.container.repository.getEncryptedThumbFile(id)
                                            },
                                            onBack = { navController.popBackStack() },
                                        )
                                    }

                                    composable("duplicates") {
                                        DuplicateCleanerScreen(
                                            viewModel = viewModel,
                                            imageLoader = vaultApp.container.imageLoader,
                                            thumbFileFor = { id ->
                                                vaultApp.container.repository.getEncryptedThumbFile(id)
                                            },
                                            onBack = { navController.popBackStack() },
                                            onOpenItem = { item ->
                                                openVaultOrSealInProPlayer(item.vaultEntity, item.sealFile)
                                            },
                                        )
                                    }

                                    composable("local_ai") {
                                        LocalAiCenterScreen(
                                            viewModel = viewModel,
                                            onBack = { navController.popBackStack() },
                                            onOpenSearchWithTag = { tag ->
                                                openSearchPage(tag)
                                            },
                                            onOpenTagInFeed = { tag ->
                                                if (viewModel.openTagInFeed(tag)) {
                                                    navController.popBackStack()
                                                    navigateToTopTab("feed")
                                                }
                                            },
                                        )
                                    }

                                    composable("lan_transfer") {
                                        LanTransferScreen(
                                            viewModel = viewModel,
                                            onBack = { navController.popBackStack() },
                                        )
                                    }
                                }
                            }

                            val pickerTarget = coverPickerTarget
                            if (pickerTarget != null) {
                                CoverPickerSheet(
                                    item = pickerTarget,
                                    repository = vaultApp.container.repository,
                                    session = vaultApp.container.session,
                                    onApplyFrame = { posMs ->
                                        viewModel.setCustomCoverFromFrame(pickerTarget.id, posMs)
                                    },
                                    onApplyGalleryUri = { uri ->
                                        viewModel.setCustomCoverFromUri(pickerTarget.id, uri)
                                    },
                                    onResetAutoCover = {
                                        viewModel.resetAutoCover(pickerTarget.id)
                                    },
                                    onDismiss = { coverPickerTarget = null },
                                )
                            }

                            val previewTarget = livePreviewTarget
                            if (previewTarget != null) {
                                LivePreviewSheet(
                                    item = previewTarget,
                                    container = vaultApp.container,
                                    onPlayNow = {
                                        openVaultOrSealInProPlayer(previewTarget.vaultEntity, previewTarget.sealFile)
                                    },
                                    onEditCover = previewTarget.vaultEntity?.let { ent ->
                                        { coverPickerTarget = ent }
                                    },
                                    onFindSimilar = { launchFindSimilar(previewTarget.key) },
                                    onDismiss = { livePreviewTarget = null },
                                )
                            }

                            val tbTarget = toolboxTarget
                            if (tbTarget != null) {
                                VideoToolboxSheet(
                                    item = tbTarget,
                                    viewModel = viewModel,
                                    onDismiss = { toolboxTarget = null },
                                )
                            }

                            val sniffedUrl = clipboardSniffedUrl
                            androidx.compose.animation.AnimatedVisibility(
                                visible = sniffedUrl != null && isTopLevelTab && currentRoute != "download",
                                enter = fadeIn(tween(180)),
                                exit = fadeOut(tween(150)),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                if (sniffedUrl != null) {
                                    val platform = MediaOrganizeUtils.detectSourcePlatformTag(sniffedUrl) ?: "视频"
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = VaultTheme.colors.cardSurface,
                                        shadowElevation = 8.dp,
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            VaultTheme.colors.accent.copy(alpha = 0.55f),
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "检测到剪贴板 $platform 视频链接",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = VaultTheme.colors.textPrimary,
                                                )
                                                Text(
                                                    text = sniffedUrl,
                                                    fontSize = 10.sp,
                                                    color = VaultTheme.colors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    lastDismissedClipUrl = sniffedUrl
                                                    clipboardSniffedUrl = null
                                                    viewModel.enqueueDownload(
                                                        rawText = sniffedUrl,
                                                        quality = DownloadQualityPreset.fromKey(settings.downloadQuality),
                                                        autoEncrypt = settings.downloadAutoEncrypt,
                                                    )
                                                    navigateToTopTab("download")
                                                },
                                            ) {
                                                Text("一键下载", fontWeight = FontWeight.Bold, color = VaultTheme.colors.accent, fontSize = 12.sp)
                                            }
                                            TextButton(
                                                onClick = {
                                                    lastDismissedClipUrl = sniffedUrl
                                                    clipboardSniffedUrl = null
                                                },
                                            ) {
                                                Text("忽略", fontSize = 12.sp, color = VaultTheme.colors.textSecondary)
                                            }
                                        }
                                    }
                                }
                            }

                            val simHits = similarHitsDialog
                            if (simHits != null) {
                                val itemMap = remember(allUnifiedLibraryItems) {
                                    allUnifiedLibraryItems.associateBy { it.key }
                                }
                                val videoHitKeys = remember(simHits, itemMap) {
                                    simHits.mapNotNull { hit ->
                                        val t = itemMap[hit.mediaKey]
                                        if (t != null && t.mediaType == com.vaultgallery.app.data.MediaType.VIDEO) t.key else null
                                    }
                                }
                                AlertDialog(
                                    onDismissRequest = { similarHitsDialog = null },
                                    title = { Text("✨ 视觉相似画面（${simHits.size}）") },
                                    text = {
                                        LazyColumn(
                                            modifier = Modifier.heightIn(max = 320.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            items(simHits, key = { it.mediaKey }) { hit ->
                                                val target = itemMap[hit.mediaKey] ?: return@items
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = VaultTheme.colors.cardInnerSurface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            similarHitsDialog = null
                                                            if (target.vaultEntity != null) {
                                                                navController.navigate("viewer/${target.vaultEntity.id}?seekMs=${hit.bestTimestampMs}")
                                                            } else {
                                                                openVaultOrSealInProPlayer(target.vaultEntity, target.sealFile)
                                                            }
                                                        },
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp)) {
                                                        Text(
                                                            text = target.title,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = hit.matchedReason,
                                                            fontSize = 11.sp,
                                                            color = VaultTheme.colors.accent,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        if (videoHitKeys.isNotEmpty()) {
                                            TextButton(
                                                onClick = {
                                                    similarHitsDialog = null
                                                    viewModel.openSimilarKeysInFeed(videoHitKeys)
                                                    navigateToTopTab("feed")
                                                }
                                            ) {
                                                Text("沉浸刷连播", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { similarHitsDialog = null }) { Text("关闭") }
                                    },
                                )
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = !useNavRail && showNavChrome,
                                enter = fadeIn(tween(150)),
                                exit = fadeOut(tween(150)),
                                modifier = Modifier.align(Alignment.BottomCenter),
                            ) {
                                FloatingGlassDock(
                                    destinations = dockDestinations,
                                    currentRoute = currentRoute,
                                    forceDarkSurface = currentRoute == "feed",
                                    onNavigate = { route -> navigateToTopTab(route) },
                                )
                            }
                            }
                        }
                    }
                }

                // Offer to remove imported originals from system gallery
                val urisToDelete = pendingDeleteUris
                if (urisToDelete != null) {
                    AlertDialog(
                        onDismissRequest = { pendingDeleteUris = null },
                        title = { Text("删除系统相册中的原文件？") },
                        text = {
                            Text("已安全加密导入 ${urisToDelete.size} 个文件到保险箱。是否现在请求系统删除原图/原视频？")
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    pendingDeleteUris = null
                                    requestSystemDeleteOriginals(urisToDelete)
                                }
                            ) {
                                Text("删除原文件")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingDeleteUris = null }) {
                                Text("保留原文件")
                            }
                        },
                    )
                }
            }
        }
    }

    private fun launchPhotoPicker() {
        vaultApp.suppressAutoLock.set(true)
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    private fun requestAllFilesPermission() {
        vaultApp.suppressAutoLock.set(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName"),
            )
            runCatching {
                allFilesPermissionLauncher.launch(intent)
            }.onFailure {
                val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                allFilesPermissionLauncher.launch(fallback)
            }
        } else {
            legacyStoragePermLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun requestSystemDeleteOriginals(uris: List<Uri>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val mediaStoreUris = uris.filter { it.authority == MediaStore.AUTHORITY }
        if (mediaStoreUris.isEmpty()) {
            Toast.makeText(
                this,
                "当前系统选择器未授予原文件删除句柄，请手动在系统相册中删除原文件",
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        runCatching {
            val pendingIntent = MediaStore.createDeleteRequest(contentResolver, mediaStoreUris)
            vaultApp.suppressAutoLock.set(true)
            deleteOriginalsLauncher.launch(
                IntentSenderRequest.Builder(pendingIntent.intentSender).build()
            )
        }.onFailure {
            vaultApp.suppressAutoLock.set(false)
            Toast.makeText(
                this,
                "无法自动发起删除请求，请手动在系统相册中清理原文件",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun isStrongBiometricAvailable(): Boolean {
        return BiometricManager.from(this)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun promptBiometricEnroll(onDone: (String) -> Unit) {
        val cipher = runCatching {
            vaultApp.container.keyManager.createBiometricEncryptCipher()
        }.getOrElse {
            onDone("初始化硬件密钥失败: ${it.localizedMessage}")
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authedCipher = result.cryptoObject?.cipher
                    if (authedCipher != null) {
                        runCatching {
                            vaultApp.container.keyManager.saveBiometricWrappedVmk(authedCipher)
                            viewModel.refreshBiometricStatus()
                            viewModel.recordLastUnlockMethod(UnlockMethod.BIOMETRIC)
                            onDone("已开启生物识别快捷解锁")
                        }.onFailure {
                            onDone("保存生物识别密钥失败: ${it.localizedMessage}")
                        }
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        onDone(errString.toString())
                    }
                }
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("开启生物识别解锁")
            .setSubtitle("验证指纹或面容以绑定硬件加密密钥")
            .setNegativeButtonText("取消")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    }

    private fun promptBiometricUnlock(
        onFallbackToPassword: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        val cipher = vaultApp.container.keyManager.createBiometricDecryptCipher()
        if (cipher == null) {
            viewModel.refreshBiometricStatus()
            onFallbackToPassword()
            onError("生物识别密钥已失效，请使用主密码解锁后重新开启")
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authedCipher = result.cryptoObject?.cipher
                    val ok = authedCipher != null &&
                        vaultApp.container.keyManager.unlockWithBiometricCipher(authedCipher)
                    if (ok) {
                        viewModel.recordLastUnlockMethod(UnlockMethod.BIOMETRIC)
                    } else {
                        onError("生物识别解密失败，请使用主密码")
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                        onFallbackToPassword()
                    } else if (errorCode != BiometricPrompt.ERROR_USER_CANCELED) {
                        onError(errString.toString())
                    }
                }
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("解锁 VaultGallery")
            .setSubtitle("验证指纹或面容以解开保险箱密钥")
            .setNegativeButtonText("改用主密码")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    }
}
