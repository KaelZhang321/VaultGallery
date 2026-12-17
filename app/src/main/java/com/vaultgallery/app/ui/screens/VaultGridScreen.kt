package com.vaultgallery.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ViewComfy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.vaultgallery.app.cloud.SyncProgressState
import com.vaultgallery.app.data.BatchTagMode
import com.vaultgallery.app.data.GalleryLayoutMode
import com.vaultgallery.app.data.MediaOrganizeUtils
import com.vaultgallery.app.data.MediaType
import com.vaultgallery.app.data.SealMediaFile
import com.vaultgallery.app.data.SealScanResult
import com.vaultgallery.app.data.SyncStatus
import com.vaultgallery.app.data.VaultFolderEntity
import com.vaultgallery.app.data.VaultMediaEntity
import com.vaultgallery.app.media.LocalVideoThumbnail
import com.vaultgallery.app.media.VaultEncryptedImage
import com.vaultgallery.app.ui.DurationFilter
import com.vaultgallery.app.ui.ImportProgress
import com.vaultgallery.app.ui.MediaFilter
import com.vaultgallery.app.ui.MediaSortOrder
import com.vaultgallery.app.ui.TaskCenterSummary
import com.vaultgallery.app.ui.UnifiedLibraryItem
import com.vaultgallery.app.ui.theme.DestructiveConfirmDialog
import com.vaultgallery.app.ui.theme.MediaStatusChip
import com.vaultgallery.app.ui.theme.MediaStatusKind
import com.vaultgallery.app.ui.theme.ObsidianBackdrop
import com.vaultgallery.app.ui.theme.TaskStatusButton
import com.vaultgallery.app.ui.theme.VaultTheme
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun VaultGridScreen(
    items: List<UnifiedLibraryItem>,
    allUnifiedItems: List<UnifiedLibraryItem>,
    continueWatchingItems: List<UnifiedLibraryItem>,
    searchQuery: String,
    folders: List<VaultFolderEntity>,
    selectedFolderId: String?,
    filter: MediaFilter,
    sortOrder: MediaSortOrder,
    durationFilter: DurationFilter = DurationFilter.ALL,
    layoutMode: GalleryLayoutMode,
    swipeActionsEnabled: Boolean = true,
    livePreviewEnabled: Boolean = true,
    reclaimableLocalBytes: Long,
    importProgress: ImportProgress,
    syncState: SyncProgressState,
    activeDownloadCount: Int,
    taskSummary: TaskCenterSummary = TaskCenterSummary(),
    driveConnected: Boolean,
    isDecoyMode: Boolean,
    sealScanResult: SealScanResult?,
    isScanningSeal: Boolean,
    sealDirectoryPath: String,
    sealBannerDismissedCount: Int,
    defaultDeleteSealAfterImport: Boolean,
    imageLoader: ImageLoader,
    thumbFileFor: (String) -> File,
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSearch: () -> Unit = {},
    onOpenTaskCenter: () -> Unit = {},
    onOpenBackupCenter: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (VaultFolderEntity) -> Unit,
    onFilterChange: (MediaFilter) -> Unit,
    onSortChange: (MediaSortOrder) -> Unit,
    onDurationFilterChange: (DurationFilter) -> Unit = {},
    onCycleLayoutMode: () -> Unit,
    onSetLayoutMode: (GalleryLayoutMode) -> Unit = { onCycleLayoutMode() },
    onEditCover: (VaultMediaEntity) -> Unit = {},
    onLivePreview: (UnifiedLibraryItem) -> Unit = {},
    onFindSimilar: (UnifiedLibraryItem) -> Unit = {},
    onImportClick: () -> Unit,
    onRefreshSeal: () -> Unit,
    onDismissSealBanner: (Int) -> Unit,
    onRequestAllFilesPermission: () -> Unit,
    onChangeSealPath: (String) -> Unit,
    onImportSealItems: (List<SealMediaFile>, deleteOriginals: Boolean) -> Unit,
    onSyncClick: () -> Unit,
    onFreeSpaceClick: () -> Unit,
    onItemClick: (UnifiedLibraryItem) -> Unit,
    onRestartPlayback: (UnifiedLibraryItem) -> Unit,
    onToggleSingleFavorite: (UnifiedLibraryItem) -> Unit,
    onBatchFavorite: (List<UnifiedLibraryItem>, Boolean) -> Unit,
    onBatchMoveFolder: (List<VaultMediaEntity>, String?) -> Unit,
    onBatchUpdateTags: (List<VaultMediaEntity>, String) -> Unit = { _, _ -> },
    onBatchModifyTags: (List<VaultMediaEntity>, String, BatchTagMode) -> Unit = { list, raw, _ -> onBatchUpdateTags(list, raw) },
    onBatchCleanFilenames: (List<UnifiedLibraryItem>) -> Unit = {},
    onLaunchFilteredFeed: (label: String, videoKeys: List<String>) -> Unit = { _, _ -> },
    onOpenVideoToolbox: (UnifiedLibraryItem) -> Unit = {},
    onBatchExport: (List<VaultMediaEntity>) -> Unit,
    onBatchDelete: (List<UnifiedLibraryItem>) -> Unit,
    onBatchTrash: (List<UnifiedLibraryItem>, permanentVaultDelete: Boolean) -> Unit = { list, _ -> onBatchDelete(list) },
    onRenameItem: (UnifiedLibraryItem, String) -> Unit = { _, _ -> },
    onLockClick: () -> Unit,
) {
    var selectedKeys by remember { mutableStateOf(setOf<String>()) }
    var showSearchBar by remember { mutableStateOf(searchQuery.isNotEmpty()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showExportConfirm by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var folderToDelete by remember { mutableStateOf<VaultFolderEntity?>(null) }
    var showMoveFolderDialog by remember { mutableStateOf(false) }
    var showFreeSpaceDialog by remember { mutableStateOf(false) }
    var showSealPathDialog by remember { mutableStateOf(false) }
    var showTransferSheet by remember { mutableStateOf(false) }
    var showTagsDialog by remember { mutableStateOf(false) }
    var showCleanNamesDialog by remember { mutableStateOf(false) }
    var sealPendingImport by remember { mutableStateOf<List<SealMediaFile>?>(null) }
    var itemPendingRename by remember { mutableStateOf<UnifiedLibraryItem?>(null) }
    var itemPendingSingleTrash by remember { mutableStateOf<UnifiedLibraryItem?>(null) }
    var isScrollingDown by remember { mutableStateOf(false) }
    var scrollAccumY by remember { mutableFloatStateOf(0f) }
    var showFabQuickMenu by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    val fabNestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < -1f) {
                    scrollAccumY = (scrollAccumY + dy).coerceAtLeast(-80f)
                    if (scrollAccumY < -28f) {
                        isScrollingDown = true
                        showFabQuickMenu = false
                    }
                } else if (dy > 1f) {
                    scrollAccumY = (scrollAccumY + dy).coerceAtMost(80f)
                    if (scrollAccumY > 18f) {
                        isScrollingDown = false
                    }
                }
                return Offset.Zero
            }
        }
    }

    val pinchZoomModifier = Modifier.pointerInput(layoutMode) {
        awaitEachGesture {
            var accumulatedZoom = 1f
            var triggered = false
            while (true) {
                val event = awaitPointerEvent()
                val pressed = event.changes.count { it.pressed }
                if (pressed >= 2 && !triggered) {
                    val zoomChange = event.calculateZoom()
                    if (zoomChange != 1f) {
                        accumulatedZoom *= zoomChange
                        val modes = GalleryLayoutMode.entries
                        val curIdx = modes.indexOf(layoutMode)
                        if (accumulatedZoom > 1.25f && curIdx > 0) {
                            // Spread fingers -> larger cards (fewer columns)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetLayoutMode(modes[curIdx - 1])
                            triggered = true
                        } else if (accumulatedZoom < 0.78f && curIdx < modes.lastIndex) {
                            // Pinch fingers -> denser grid (more columns)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetLayoutMode(modes[curIdx + 1])
                            triggered = true
                        }
                    }
                }
                if (pressed == 0) break
            }
        }
    }

    val inSelectionMode = selectedKeys.isNotEmpty()
    val selectedItems = remember(items, selectedKeys) {
        items.filter { it.key in selectedKeys }
    }
    val selectedVaultItems = remember(selectedItems) { selectedItems.mapNotNull { it.vaultEntity } }
    val selectedSealItems = remember(selectedItems) { selectedItems.mapNotNull { it.sealFile } }
    val unimportedSealItems = remember(allUnifiedItems) {
        allUnifiedItems.mapNotNull { it.sealFile }
    }

    val effectiveDriveConnected = driveConnected && !isDecoyMode
    val videoCount = remember(allUnifiedItems) { allUnifiedItems.count { it.mediaType == MediaType.VIDEO } }
    val isAnyTransferActive = (!isDecoyMode && (syncState.isSyncing || activeDownloadCount > 0)) || importProgress.isImporting
    val showSealBanner = !isDecoyMode &&
        unimportedSealItems.isNotEmpty() &&
        !showSearchBar &&
        unimportedSealItems.size != sealBannerDismissedCount
    val showContinueWatchingHeader = continueWatchingItems.isNotEmpty() &&
        !showSearchBar &&
        selectedFolderId == null &&
        filter == MediaFilter.ALL

    val colors = VaultTheme.colors

    ObsidianBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = colors.textPrimary,
            topBar = {
                if (inSelectionMode) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = colors.selectionTopBarSurface,
                            titleContentColor = colors.textPrimary,
                            navigationIconContentColor = colors.textPrimary,
                            actionIconContentColor = colors.textPrimary,
                        ),
                        title = { Text("已选 ${selectedItems.size} 项", fontWeight = FontWeight.SemiBold) },
                        navigationIcon = {
                            IconButton(onClick = { selectedKeys = emptySet() }) {
                                Icon(Icons.Default.Close, contentDescription = "取消选择")
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    val targetFav = selectedItems.any { !it.isFavorite }
                                    onBatchFavorite(selectedItems, targetFav)
                                    selectedKeys = emptySet()
                                }
                            ) {
                                Icon(Icons.Default.Favorite, contentDescription = "喜欢", tint = colors.danger)
                            }
                            if (selectedItems.size == 1) {
                                val single = selectedItems.first()
                                IconButton(
                                    onClick = { itemPendingRename = single }
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "重命名")
                                }
                                if (livePreviewEnabled && single.mediaType == MediaType.VIDEO) {
                                    IconButton(
                                        onClick = {
                                            selectedKeys = emptySet()
                                            onLivePreview(single)
                                        }
                                    ) {
                                        Icon(Icons.Default.PlayCircleOutline, contentDescription = "静默动态预览", tint = colors.success)
                                    }
                                }
                                if (single.vaultEntity != null && single.mediaType == MediaType.VIDEO) {
                                    IconButton(
                                        onClick = {
                                            selectedKeys = emptySet()
                                            onEditCover(single.vaultEntity)
                                        }
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = "调整封面", tint = colors.accent)
                                    }
                                }
                                if (single.mediaType == MediaType.VIDEO) {
                                    IconButton(
                                        onClick = {
                                            selectedKeys = emptySet()
                                            onOpenVideoToolbox(single)
                                        }
                                    ) {
                                        Icon(Icons.Default.ContentCut, contentDescription = "FFmpeg 剪辑/瘦身/提音频", tint = colors.accent)
                                    }
                                }
                                if (!isDecoyMode) {
                                    IconButton(
                                        onClick = {
                                            selectedKeys = emptySet()
                                            onFindSimilar(single)
                                        }
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = "查找相似画面", tint = colors.info)
                                    }
                                }
                            }
                            if (selectedItems.size > 1) {
                                IconButton(onClick = { showCleanNamesDialog = true }) {
                                    Icon(Icons.Default.CleaningServices, contentDescription = "批量清洗文件名", tint = colors.info)
                                }
                            }
                            if (selectedSealItems.isNotEmpty()) {
                                IconButton(onClick = { sealPendingImport = selectedSealItems }) {
                                    Icon(Icons.Default.EnhancedEncryption, contentDescription = "加密入库", tint = colors.accent)
                                }
                            }
                            if (selectedVaultItems.isNotEmpty()) {
                                IconButton(onClick = { showTagsDialog = true }) {
                                    Icon(Icons.AutoMirrored.Filled.Label, contentDescription = "编辑标签")
                                }
                                IconButton(onClick = { showMoveFolderDialog = true }) {
                                    Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = "移入文件夹")
                                }
                                IconButton(
                                    onClick = { showExportConfirm = true }
                                ) {
                                    Icon(Icons.Default.IosShare, contentDescription = "导出到系统相册")
                                }
                            }
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Default.Delete, contentDescription = "删除", tint = colors.danger)
                            }
                        },
                    )
                } else {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = colors.textPrimary,
                            navigationIconContentColor = colors.textPrimary,
                            actionIconContentColor = colors.textPrimary,
                        ),
                        title = {
                            // Top-left brand title -> tap to open Settings & Privacy Center
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenSettings)
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("隐私影库", fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "进入设置",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    AnimatedVisibility(visible = !isScrollingDown) {
                                        Text(
                                            text = "共 $videoCount 个视频 · 点此进设置",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            IconButton(onClick = onOpenSearch) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "全局搜索",
                                    tint = colors.textPrimary,
                                )
                            }
                            IconButton(onClick = onCycleLayoutMode) {
                                val layoutIcon = when (layoutMode) {
                                    GalleryLayoutMode.VIDEO_LIST -> Icons.AutoMirrored.Filled.ViewList
                                    GalleryLayoutMode.GRID_2 -> Icons.Default.GridView
                                    GalleryLayoutMode.GRID_3 -> Icons.Default.ViewComfy
                                    GalleryLayoutMode.GRID_4 -> Icons.Default.ViewComfy
                                }
                                Icon(layoutIcon, contentDescription = "切换视图模式", tint = colors.accent)
                            }
                            IconButton(onClick = { showSortSheet = true }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "排序与时长筛选",
                                    tint = if (durationFilter != DurationFilter.ALL) colors.accent else colors.textPrimary,
                                )
                            }
                            if (!isDecoyMode || importProgress.isImporting) {
                                TaskStatusButton(
                                    activeCount = taskSummary.activeCount,
                                    failedCount = taskSummary.failedCount,
                                    pendingCount = taskSummary.pendingCount,
                                    onClick = onOpenTaskCenter,
                                )
                            }
                            IconButton(onClick = onLockClick) {
                                Icon(Icons.Default.Lock, contentDescription = "立即锁定")
                            }
                        },
                    )
                }
            },
            floatingActionButton = {
                if (!inSelectionMode) {
                    val fabAlpha by animateFloatAsState(
                        targetValue = if (isScrollingDown && !showFabQuickMenu) 0.28f else 0.92f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
                        label = "fabAlpha",
                    )
                    val fabScale by animateFloatAsState(
                        targetValue = if (isScrollingDown && !showFabQuickMenu) 0.78f else 1f,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                        label = "fabScale",
                    )

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 84.dp),
                    ) {
                        AnimatedVisibility(
                            visible = showFabQuickMenu,
                            enter = fadeIn(),
                            exit = fadeOut(),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = colors.cardSurface,
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier.clickable {
                                        showFabQuickMenu = false
                                        onImportClick()
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                                        Text("从相册加密导入", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                                if (!isDecoyMode) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = colors.cardSurface,
                                        border = BorderStroke(1.dp, colors.info.copy(alpha = 0.35f)),
                                        shadowElevation = 4.dp,
                                        modifier = Modifier.clickable {
                                            showFabQuickMenu = false
                                            onOpenDownloads()
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(Icons.Default.Download, null, tint = colors.info, modifier = Modifier.size(16.dp))
                                            Text("粘贴链接下载", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = colors.cardSurface,
                                        border = BorderStroke(1.dp, colors.cardBorder),
                                        shadowElevation = 4.dp,
                                        modifier = Modifier.clickable {
                                            showFabQuickMenu = false
                                            onRefreshSeal()
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(Icons.Default.Refresh, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                                            Text("扫描本地目录", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }

                        // Compact 48dp touch-target glass import button (shrinks & fades to 0.28 on scroll down)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .combinedClickable(
                                    onClick = {
                                        if (showFabQuickMenu) {
                                            showFabQuickMenu = false
                                        } else {
                                            onImportClick()
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showFabQuickMenu = !showFabQuickMenu
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                shadowElevation = if (isScrollingDown) 0.dp else 5.dp,
                                modifier = Modifier
                                    .size(46.dp)
                                    .scale(fabScale)
                                    .alpha(fabAlpha),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (showFabQuickMenu) Icons.Default.Close else Icons.Default.Add,
                                        contentDescription = "导入媒体（长按展开快捷菜单）",
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .nestedScroll(fabNestedScrollConnection)
            ) {
                // Expandable Instant Search Field
                if (showSearchBar) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("搜索保险箱与已扫描视频...", fontSize = 14.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "清空", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }

                // Seal Permission or Dismissible Batch Encrypt Strip (Real mode only)
                if (!isDecoyMode && sealScanResult?.hasPermission == false) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.accent.copy(alpha = 0.14f),
                        contentColor = colors.textPrimary,
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 3.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "授予文件访问权限以扫描 Seal 隐藏目录",
                                fontSize = 12.sp,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = onRequestAllFilesPermission,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("去授权", fontSize = 12.sp)
                            }
                        }
                    }
                } else if (showSealBanner) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.cardSurface,
                        contentColor = colors.textPrimary,
                        border = BorderStroke(1.dp, colors.info.copy(alpha = 0.32f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 3.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "已加载 ${unimportedSealItems.size} 个本地/Seal 视频",
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { sealPendingImport = unimportedSealItems },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(Icons.Default.EnhancedEncryption, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("全部入库", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            IconButton(
                                onClick = { showSealPathDialog = true },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "修改目录", modifier = Modifier.size(15.dp), tint = colors.textSecondary)
                            }
                            IconButton(
                                onClick = { onDismissSealBanner(unimportedSealItems.size) },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "关闭提示", modifier = Modifier.size(15.dp), tint = colors.textSecondary)
                            }
                        }
                    }
                }

                // Folders horizontal bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = selectedFolderId == null,
                        onClick = { onSelectFolder(null) },
                        leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("全部目录", fontSize = 12.sp) },
                    )
                    val filteredVideoKeys = remember(items) {
                        items.filter { it.mediaType == MediaType.VIDEO }.map { it.key }
                    }
                    val hasScopedFilter = selectedFolderId != null ||
                        filter != MediaFilter.ALL ||
                        searchQuery.isNotBlank() ||
                        durationFilter != DurationFilter.ALL
                    if (hasScopedFilter && filteredVideoKeys.isNotEmpty()) {
                        val scopeLabel = when {
                            searchQuery.isNotBlank() -> "搜索：${searchQuery.trim().take(10)}"
                            selectedFolderId != null -> folders.firstOrNull { it.id == selectedFolderId }?.name ?: "文件夹"
                            filter != MediaFilter.ALL -> filter.label
                            else -> durationFilter.label
                        }
                        AssistChip(
                            onClick = { onLaunchFilteredFeed(scopeLabel, filteredVideoKeys) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.PlayCircleOutline,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = {
                                Text(
                                    "沉浸刷当前（${filteredVideoKeys.size}）",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.accent,
                                )
                            },
                        )
                    }
                    folders.forEach { folder ->
                        Box(
                            modifier = Modifier.combinedClickable(
                                onClick = { onSelectFolder(folder.id) },
                                onLongClick = { folderToDelete = folder },
                            )
                        ) {
                            FilterChip(
                                selected = selectedFolderId == folder.id,
                                onClick = { onSelectFolder(folder.id) },
                                leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text(folder.name, fontSize = 12.sp) },
                            )
                        }
                    }
                    AssistChip(
                        onClick = { showNewFolderDialog = true },
                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("新建", fontSize = 12.sp) },
                    )
                }

                // Filter row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MediaFilter.entries.forEach { option ->
                        if (isDecoyMode && (option == MediaFilter.CLOUD_ONLY || option == MediaFilter.SEAL_ONLY)) return@forEach
                        FilterChip(
                            selected = filter == option,
                            onClick = { onFilterChange(option) },
                            label = { Text(option.label, fontSize = 12.sp) },
                        )
                    }
                    if (durationFilter != DurationFilter.ALL) {
                        FilterChip(
                            selected = true,
                            onClick = { onDurationFilterChange(DurationFilter.ALL) },
                            label = { Text("${durationFilter.label} ×", fontSize = 12.sp) },
                        )
                    }
                }

                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.VideoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                tint = colors.textSecondary.copy(alpha = 0.55f),
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "当前影库为空",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isDecoyMode) {
                                    "点击右下角「导入」添加本地照片与视频"
                                } else {
                                    "点击右下角「导入」，或前往「下载」标签粘贴链接下载视频"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                } else if (layoutMode == GalleryLayoutMode.VIDEO_LIST) {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 156.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .then(pinchZoomModifier),
                    ) {
                        // Continue Watching scrolls away smoothly as user scrolls up!
                        if (showContinueWatchingHeader) {
                            item(key = "header_continue_watching") {
                                UnifiedContinueWatchingSection(
                                    items = continueWatchingItems,
                                    thumbFileFor = thumbFileFor,
                                    imageLoader = imageLoader,
                                    onContinueClick = onItemClick,
                                    onRestartClick = onRestartPlayback,
                                )
                            }
                        }

                        items(items, key = { it.key }) { item ->
                            val isSelected = item.key in selectedKeys
                            val clickMod = Modifier.combinedClickable(
                                onClick = {
                                    if (inSelectionMode) {
                                        selectedKeys = if (isSelected) selectedKeys - item.key else selectedKeys + item.key
                                    } else {
                                        onItemClick(item)
                                    }
                                },
                                onLongClick = {
                                    selectedKeys = if (isSelected) selectedKeys - item.key else selectedKeys + item.key
                                },
                            )
                            val vault = item.vaultEntity
                            val seal = item.sealFile

                            val cardContent: @Composable () -> Unit = {
                                if (vault != null) {
                                    VaultVideoListCard(
                                        item = vault,
                                        isSelected = isSelected,
                                        isDecoyMode = isDecoyMode,
                                        thumbFile = thumbFileFor(vault.id),
                                        imageLoader = imageLoader,
                                        onToggleFavorite = { onToggleSingleFavorite(item) },
                                        modifier = clickMod,
                                    )
                                } else if (seal != null) {
                                    SealUnifiedListCard(
                                        item = seal,
                                        lastPositionMs = item.lastPositionMs,
                                        durationMs = item.durationMs,
                                        isSelected = isSelected,
                                        imageLoader = imageLoader,
                                        onToggleFavorite = { onToggleSingleFavorite(item) },
                                        onQuickImport = { sealPendingImport = listOf(seal) },
                                        modifier = clickMod,
                                    )
                                }
                            }

                            if (swipeActionsEnabled && !inSelectionMode) {
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        when (value) {
                                            SwipeToDismissBoxValue.StartToEnd -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleSingleFavorite(item)
                                                false // Snap back cleanly after toggling favorite
                                            }
                                            SwipeToDismissBoxValue.EndToStart -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (seal != null) {
                                                    sealPendingImport = listOf(seal)
                                                } else {
                                                    itemPendingSingleTrash = item
                                                }
                                                false // Never silently delete; prompt or import
                                            }
                                            SwipeToDismissBoxValue.Settled -> false
                                        }
                                    },
                                )
                                SwipeToDismissBox(
                                    state = dismissState,
                                    backgroundContent = {
                                        val isFavSwipe = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd
                                        val bgColor = when {
                                            isFavSwipe -> colors.danger.copy(alpha = 0.16f)
                                            seal != null -> colors.accent.copy(alpha = 0.16f)
                                            else -> colors.warning.copy(alpha = 0.16f)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(bgColor)
                                                .padding(horizontal = 20.dp),
                                            contentAlignment = if (isFavSwipe) Alignment.CenterStart else Alignment.CenterEnd,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                if (isFavSwipe) {
                                                    Icon(Icons.Default.Favorite, null, tint = colors.danger)
                                                    Text(if (item.isFavorite) "取消喜欢" else "喜欢", color = colors.danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                } else if (seal != null) {
                                                    Text("加密入库", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                    Icon(Icons.Default.EnhancedEncryption, null, tint = colors.accent)
                                                } else {
                                                    Text("移入回收站", color = colors.warning, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                    Icon(Icons.Default.Delete, null, tint = colors.warning)
                                                }
                                            }
                                        }
                                    },
                                    content = { cardContent() },
                                )
                            } else {
                                cardContent()
                            }
                        }
                    }
                } else {
                    val columns = when (layoutMode) {
                        GalleryLayoutMode.GRID_2 -> GridCells.Fixed(2)
                        GalleryLayoutMode.GRID_3 -> GridCells.Fixed(3)
                        GalleryLayoutMode.GRID_4 -> GridCells.Fixed(4)
                        else -> GridCells.Fixed(3)
                    }
                    val cardAspect = when (layoutMode) {
                        GalleryLayoutMode.GRID_2 -> 1.45f
                        GalleryLayoutMode.GRID_4 -> 0.85f
                        else -> 1.0f
                    }

                    LazyVerticalGrid(
                        columns = columns,
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 156.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (layoutMode == GalleryLayoutMode.GRID_4) 4.dp else 8.dp),
                        verticalArrangement = Arrangement.spacedBy(if (layoutMode == GalleryLayoutMode.GRID_4) 4.dp else 8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .then(pinchZoomModifier),
                    ) {
                        // Continue Watching spans full grid width and scrolls out cleanly on scroll up!
                        if (showContinueWatchingHeader) {
                            item(
                                key = "header_continue_watching_grid",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                UnifiedContinueWatchingSection(
                                    items = continueWatchingItems,
                                    thumbFileFor = thumbFileFor,
                                    imageLoader = imageLoader,
                                    onContinueClick = onItemClick,
                                    onRestartClick = onRestartPlayback,
                                )
                            }
                        }

                        items(items, key = { it.key }) { item ->
                            val isSelected = item.key in selectedKeys
                            val clickMod = Modifier.combinedClickable(
                                onClick = {
                                    if (inSelectionMode) {
                                        selectedKeys = if (isSelected) selectedKeys - item.key else selectedKeys + item.key
                                    } else {
                                        onItemClick(item)
                                    }
                                },
                                onLongClick = {
                                    selectedKeys = if (isSelected) selectedKeys - item.key else selectedKeys + item.key
                                },
                            )
                            val vault = item.vaultEntity
                            val seal = item.sealFile
                            if (vault != null) {
                                VaultMediaTile(
                                    item = vault,
                                    isSelected = isSelected,
                                    isDecoyMode = isDecoyMode,
                                    aspectRatio = cardAspect,
                                    showTitleOverlay = layoutMode == GalleryLayoutMode.GRID_2,
                                    thumbFile = thumbFileFor(vault.id),
                                    imageLoader = imageLoader,
                                    modifier = clickMod,
                                )
                            } else if (seal != null) {
                                SealUnifiedTile(
                                    item = seal,
                                    isSelected = isSelected,
                                    aspectRatio = cardAspect,
                                    showTitleOverlay = layoutMode == GalleryLayoutMode.GRID_2,
                                    imageLoader = imageLoader,
                                    modifier = clickMod,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Transfer & Cloud Sync Detail BottomSheet (replaces dedicated full-width progress row!)
    if (showTransferSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTransferSheet = false },
            sheetState = sheetState,
            containerColor = colors.cardSurface,
            contentColor = colors.textPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "同步与传输中心",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )

                if (importProgress.isImporting) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "端到端加密导入中 (${importProgress.current}/${importProgress.total})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                        )
                        LinearProgressIndicator(
                            progress = {
                                if (importProgress.total > 0) {
                                    importProgress.current.toFloat() / importProgress.total.toFloat()
                                } else 0f
                            },
                            color = colors.accent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    HorizontalDivider(color = colors.cardBorder)
                }

                if (!isDecoyMode) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Google Drive 隐藏云备份",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = when {
                                syncState.isSyncing -> syncState.statusText.ifBlank { "正在同步云端..." }
                                !syncState.lastError.isNullOrBlank() -> "上次同步错误：${syncState.lastError}"
                                effectiveDriveConnected -> "已连接（appDataFolder 端到端加密）"
                                else -> "未连接 Google Drive"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!syncState.lastError.isNullOrBlank()) colors.danger else colors.textSecondary,
                        )
                        if (syncState.isSyncing) {
                            LinearProgressIndicator(color = colors.accent, modifier = Modifier.fillMaxWidth())
                        }
                        Button(
                            onClick = {
                                onSyncClick()
                                showTransferSheet = false
                            },
                            enabled = !syncState.isSyncing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (effectiveDriveConnected) "立即同步云端" else "授权连接 Google Drive")
                        }
                    }

                    if (activeDownloadCount > 0) {
                        HorizontalDivider(color = colors.cardBorder)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "当前有 $activeDownloadCount 个视频正在后台下载",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = {
                                    showTransferSheet = false
                                    onOpenDownloads()
                                },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("查看下载", fontSize = 12.sp)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showSortSheet) {
        val sortSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            sheetState = sortSheetState,
            containerColor = colors.cardSurface,
            contentColor = colors.textPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "排序与时长筛选",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("排序方式", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MediaSortOrder.entries.forEach { order ->
                            FilterChip(
                                selected = order == sortOrder,
                                onClick = { onSortChange(order) },
                                label = { Text(order.label, fontSize = 12.sp) },
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("视频时长", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DurationFilter.entries.forEach { dur ->
                            FilterChip(
                                selected = dur == durationFilter,
                                onClick = { onDurationFilterChange(dur) },
                                label = { Text(dur.label, fontSize = 12.sp) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!isDecoyMode) {
                        OutlinedButton(
                            onClick = {
                                showSortSheet = false
                                onRefreshSeal()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("刷新目录", fontSize = 12.sp)
                        }
                    }
                    Button(
                        onClick = { showSortSheet = false },
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("完成")
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        var wipeImmediately by remember { mutableStateOf(false) }
        val totalSelectedBytes = remember(selectedItems) { selectedItems.sumOf { it.sizeBytes } }
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    if (wipeImmediately || selectedVaultItems.isEmpty()) "彻底删除选中的 ${selectedItems.size} 项？"
                    else "移入 30 天加密回收站（${selectedItems.size} 项）？",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = buildString {
                            append("共占用 ${formatFileSize(totalSelectedBytes)}。\n")
                            if (selectedVaultItems.isNotEmpty()) {
                                append(
                                    if (wipeImmediately) "• 将立即永久删除 ${selectedVaultItems.size} 个加密保险箱文件（不可恢复）\n"
                                    else "• ${selectedVaultItems.size} 个加密文件将移入加密回收站保留 30 天，可随时无损还原\n"
                                )
                            }
                            if (selectedItems.size > 1) {
                                IconButton(onClick = { showCleanNamesDialog = true }) {
                                    Icon(Icons.Default.CleaningServices, contentDescription = "批量清洗文件名", tint = colors.info)
                                }
                            }
                            if (selectedSealItems.isNotEmpty()) {
                                append("• ${selectedSealItems.size} 个本地目录明文文件将从磁盘移除")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    if (selectedVaultItems.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { wipeImmediately = !wipeImmediately },
                        ) {
                            Checkbox(checked = wipeImmediately, onCheckedChange = { wipeImmediately = it })
                            Text("跳过回收站，立即彻底销毁", fontSize = 12.sp, color = colors.danger)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onBatchTrash(selectedItems, wipeImmediately)
                        selectedKeys = emptySet()
                    }
                ) {
                    Text(
                        if (wipeImmediately || selectedVaultItems.isEmpty()) "彻底删除" else "移入回收站",
                        color = if (wipeImmediately || selectedVaultItems.isEmpty()) colors.danger else colors.warning,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }

    val singleTrash = itemPendingSingleTrash
    if (singleTrash != null) {
        DestructiveConfirmDialog(
            title = "移入加密回收站？",
            message = "「${singleTrash.title}」（${formatFileSize(singleTrash.sizeBytes)}）将移入加密回收站。\n\n保留 30 天内可随时在「安全与存储中心 → 加密回收站」无损还原。",
            confirmLabel = "移入回收站",
            onConfirm = {
                itemPendingSingleTrash = null
                onBatchTrash(listOf(singleTrash), false)
            },
            onDismiss = { itemPendingSingleTrash = null },
        )
    }

    if (showExportConfirm) {
        val totalExportBytes = remember(selectedVaultItems) { selectedVaultItems.sumOf { it.sizeBytes } }
        DestructiveConfirmDialog(
            title = "明文导出 ${selectedVaultItems.size} 项到系统相册？",
            message = "即将解密导出 ${selectedVaultItems.size} 个文件（${formatFileSize(totalExportBytes)}）到系统相册 Movies/Pictures/VaultGallery 目录。\n\n导出后的文件为明文，其他应用与系统相册将可以直接访问，保险箱内原密文保持不变。",
            confirmLabel = "确认明文导出",
            onConfirm = {
                showExportConfirm = false
                onBatchExport(selectedVaultItems)
                selectedKeys = emptySet()
            },
            onDismiss = { showExportConfirm = false },
        )
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("新建加密文件夹") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("文件夹名称") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (folderName.isNotBlank()) {
                            onCreateFolder(folderName)
                            showNewFolderDialog = false
                        }
                    }
                ) {
                    Text("创建")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("取消") }
            },
        )
    }

    if (folderToDelete != null) {
        val target = folderToDelete!!
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = { Text("删除文件夹「${target.name}」？") },
            text = { Text("文件夹内的视频/照片不会被删除，将自动移回全部目录。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFolder(target)
                        folderToDelete = null
                    }
                ) {
                    Text("删除文件夹", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { folderToDelete = null }) { Text("取消") }
            },
        )
    }

    if (showMoveFolderDialog) {
        AlertDialog(
            onDismissRequest = { showMoveFolderDialog = false },
            title = { Text("移动到文件夹") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onBatchMoveFolder(selectedVaultItems, null)
                            selectedKeys = emptySet()
                            showMoveFolderDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("根目录（不分组）")
                    }
                    folders.forEach { folder ->
                        TextButton(
                            onClick = {
                                onBatchMoveFolder(selectedVaultItems, folder.id)
                                selectedKeys = emptySet()
                                showMoveFolderDialog = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(folder.name)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMoveFolderDialog = false }) { Text("取消") }
            },
        )
    }

    if (showFreeSpaceDialog) {
        AlertDialog(
            onDismissRequest = { showFreeSpaceDialog = false },
            title = { Text("一键释放本地空间") },
            text = {
                Text(
                    "检测到已安全备份至 Google Drive 的本地加密文件共占用 ${formatFileSize(reclaimableLocalBytes)}。\n" +
                        "清理后将保留缩略图，视频点击即可通过 HTTP Range 云端秒开流播。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showFreeSpaceDialog = false
                        onFreeSpaceClick()
                    }
                ) {
                    Text("立即释放", color = colors.warning)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFreeSpaceDialog = false }) { Text("取消") }
            },
        )
    }

    if (showSealPathDialog) {
        var editedPath by remember(sealDirectoryPath) { mutableStateOf(sealDirectoryPath) }
        AlertDialog(
            onDismissRequest = { showSealPathDialog = false },
            title = { Text("设置 Seal 扫描目录路径") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editedPath,
                        onValueChange = { editedPath = it },
                        label = { Text("本地目录绝对路径") },
                        singleLine = true,
                    )
                    Text(
                        text = "默认会自动联动扫描 Download/.Seal、Download/Seal 与 Seal/tmp",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editedPath.isNotBlank()) {
                            onChangeSealPath(editedPath.trim())
                            showSealPathDialog = false
                        }
                    }
                ) {
                    Text("确定并扫描")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSealPathDialog = false }) { Text("取消") }
            },
        )
    }

    val pendingSeal = sealPendingImport
    if (pendingSeal != null) {
        var deleteOriginals by remember(defaultDeleteSealAfterImport) { mutableStateOf(defaultDeleteSealAfterImport) }
        AlertDialog(
            onDismissRequest = { sealPendingImport = null },
            title = { Text("加密移入隐私保险箱") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("将把选中的 ${pendingSeal.size} 个 Seal 文件使用 AES-256-GCM 加密导入保险箱，并按 SHA-256 自动去重。")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(checked = deleteOriginals, onCheckedChange = { deleteOriginals = it })
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("导入成功后删除 Seal 目录中的明文原文件", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val list = pendingSeal
                        sealPendingImport = null
                        selectedKeys = emptySet()
                        onImportSealItems(list, deleteOriginals)
                    }
                ) {
                    Text("开始加密入库", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { sealPendingImport = null }) { Text("取消") }
            },
        )
    }

    val renameTarget = itemPendingRename
    if (renameTarget != null) {
        var nameDraft by remember(renameTarget.key) { mutableStateOf(renameTarget.title) }
        AlertDialog(
            onDismissRequest = { itemPendingRename = null },
            title = { Text("重命名文件") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("新名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (nameDraft.isNotBlank()) {
                            onRenameItem(renameTarget, nameDraft.trim())
                            itemPendingRename = null
                            selectedKeys = emptySet()
                        }
                    }
                ) {
                    Text("确定", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemPendingRename = null }) { Text("取消") }
            },
        )
    }

    if (showTagsDialog && selectedVaultItems.isNotEmpty()) {
        val isSingle = selectedVaultItems.size == 1
        var tagMode by remember(selectedVaultItems) {
            mutableStateOf(if (isSingle) BatchTagMode.REPLACE else BatchTagMode.ADD)
        }
        val initialTags = remember(selectedVaultItems, tagMode) {
            if (isSingle && tagMode == BatchTagMode.REPLACE) selectedVaultItems.first().tags else ""
        }
        var tagsDraft by remember(initialTags, tagMode) { mutableStateOf(initialTags) }
        AlertDialog(
            onDismissRequest = { showTagsDialog = false },
            title = { Text("批量整理标签（${selectedVaultItems.size} 项）") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BatchTagMode.entries.forEach { mode ->
                            FilterChip(
                                selected = tagMode == mode,
                                onClick = { tagMode = mode },
                                label = { Text(mode.label, fontSize = 11.sp) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = tagsDraft,
                        onValueChange = { tagsDraft = it },
                        label = { Text("标签（逗号或空格分隔，如：旅行, 4K, 收藏）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = when (tagMode) {
                            BatchTagMode.ADD -> "保留每项原有标签，并批量追加输入的新标签。"
                            BatchTagMode.REMOVE -> "仅从所选项中移除输入的指定标签，不影响其它标签。"
                            BatchTagMode.REPLACE -> "用当前输入完全替换所选项的标签（留空即清空）。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onBatchModifyTags(selectedVaultItems, tagsDraft, tagMode)
                        showTagsDialog = false
                        selectedKeys = emptySet()
                    }
                ) {
                    Text("应用", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTagsDialog = false }) { Text("取消") }
            },
        )
    }

    if (showCleanNamesDialog && selectedItems.isNotEmpty()) {
        val previewPairs = remember(selectedItems) {
            selectedItems.mapNotNull { item ->
                val cleaned = MediaOrganizeUtils.cleanVideoTitle(item.title)
                if (cleaned != item.title && cleaned.isNotBlank()) item.title to cleaned else null
            }
        }
        AlertDialog(
            onDismissRequest = { showCleanNamesDialog = false },
            title = { Text("批量清洗文件名（${previewPairs.size}/${selectedItems.size} 项可优化）") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "自动去除 yt-dlp 尾部 [视频ID]、编码后缀及多余下划线：",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    if (previewPairs.isEmpty()) {
                        Text(
                            text = "所选视频名称已经很规范，无需清洗。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.success,
                        )
                    } else {
                        previewPairs.take(5).forEach { (oldName, newName) ->
                            Text(
                                text = "• ${oldName.take(26)} → ${newName.take(26)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (previewPairs.size > 5) {
                            Text(
                                text = "…及其他 ${previewPairs.size - 5} 项",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = previewPairs.isNotEmpty(),
                    onClick = {
                        onBatchCleanFilenames(selectedItems)
                        showCleanNamesDialog = false
                        selectedKeys = emptySet()
                    }
                ) {
                    Text("确认清洗", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCleanNamesDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun UnifiedContinueWatchingSection(
    items: List<UnifiedLibraryItem>,
    thumbFileFor: (String) -> File,
    imageLoader: ImageLoader,
    onContinueClick: (UnifiedLibraryItem) -> Unit,
    onRestartClick: (UnifiedLibraryItem) -> Unit,
) {
    val colors = VaultTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "继续观看",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${items.size} 个未看完",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(items, key = { "cw_${it.key}" }) { cwItem ->
                ContinueWatchingCard(
                    item = cwItem,
                    thumbFileFor = thumbFileFor,
                    imageLoader = imageLoader,
                    onContinueClick = { onContinueClick(cwItem) },
                    onRestartClick = { onRestartClick(cwItem) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueWatchingCard(
    item: UnifiedLibraryItem,
    thumbFileFor: (String) -> File,
    imageLoader: ImageLoader,
    onContinueClick: () -> Unit,
    onRestartClick: () -> Unit,
) {
    val colors = VaultTheme.colors
    var showMenu by remember { mutableStateOf(false) }
    val isCloudOnly = item.vaultEntity?.syncStatus == SyncStatus.CLOUD_ONLY
    val progress = if (item.durationMs > 0L) {
        (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0.03f, 0.99f)
    } else 0f
    val remainingMs = (item.durationMs - item.lastPositionMs).coerceAtLeast(0L)

    Box {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.cardSurface,
            contentColor = colors.textPrimary,
            shadowElevation = if (colors.isDark) 0.dp else 2.dp,
            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
            modifier = Modifier
                .width(236.dp)
                .combinedClickable(
                    onClick = onContinueClick,
                    onLongClick = { showMenu = true },
                ),
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(colors.thumbnailPlaceholder),
                ) {
                    val model: Any? = remember(item.key, item.vaultEntity?.thumbVersion) {
                        val vault = item.vaultEntity
                        val seal = item.sealFile
                        when {
                            vault != null -> {
                                val tf = thumbFileFor(vault.id)
                                if (tf.exists()) {
                                    VaultEncryptedImage(
                                        file = tf,
                                        versionKey = vault.thumbVersion.toLong() * 31L + tf.lastModified(),
                                    )
                                } else null
                            }
                            seal != null -> LocalVideoThumbnail(file = seal.file, lastModified = seal.lastModified)
                            else -> null
                        }
                    }
                    if (model != null) {
                        AsyncImage(
                            model = model,
                            imageLoader = imageLoader,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (isCloudOnly) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.68f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp),
                        ) {
                            Text(
                                text = "云端播放",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
                        )
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.buttonPrimary.copy(alpha = 0.92f),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("继续播放", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    text = if (item.durationMs > 0L) {
                        "${formatDuration(item.lastPositionMs)} / ${formatDuration(item.durationMs)}"
                    } else {
                        "已看至 ${formatDuration(item.lastPositionMs)}"
                    },
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 8.dp, bottom = 7.dp),
                )
                if (remainingMs > 0L) {
                    Text(
                        text = "剩余 ${formatDuration(remainingMs)}",
                        color = Color(0xFFD1D7E3),
                        fontSize = 10.sp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 8.dp, bottom = 7.dp),
                    )
                }
                if (progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = colors.accent,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(4.dp),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.title,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                    IconButton(
                        onClick = onRestartClick,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            Icons.Default.Replay,
                            contentDescription = "重置进度从头播放",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
        ) {
            DropdownMenuItem(
                text = { Text("继续播放") },
                onClick = {
                    showMenu = false
                    onContinueClick()
                },
            )
            DropdownMenuItem(
                text = { Text("从头播放") },
                onClick = {
                    showMenu = false
                    onRestartClick()
                },
            )
        }
    }
}

/**
 * Video-first horizontal 16:9 cinema card displaying full filename, resolution, size, duration,
 * watch progress, sync badge, and quick favorite toggle.
 */
@Composable
private fun VaultVideoListCard(
    item: VaultMediaEntity,
    isSelected: Boolean,
    isDecoyMode: Boolean,
    thumbFile: File,
    imageLoader: ImageLoader,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VaultTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) colors.accent.copy(alpha = 0.16f) else colors.cardSurface,
        contentColor = colors.textPrimary,
        shadowElevation = if (colors.isDark) 0.dp else 1.5.dp,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) colors.accent else colors.cardBorder,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left 16:9 thumbnail box
            val thumbModel = remember(item.id, item.thumbVersion) {
                if (thumbFile.exists()) {
                    VaultEncryptedImage(
                        file = thumbFile,
                        versionKey = item.thumbVersion.toLong() * 31L + thumbFile.lastModified(),
                    )
                } else null
            }
            Box(
                modifier = Modifier
                    .width(136.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.thumbnailPlaceholder),
            ) {
                if (thumbModel != null) {
                    AsyncImage(
                        model = thumbModel,
                        imageLoader = imageLoader,
                        contentDescription = item.originalName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (item.mediaType == MediaType.VIDEO) Icons.Default.PlayArrow else Icons.Default.CloudDownload,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                // Subtle bottom scrim
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))
                        )
                )

                if (item.mediaType == MediaType.VIDEO) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 5.dp)
                            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                        Text(formatDuration(item.durationMs), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }

                if (item.mediaType == MediaType.VIDEO && item.durationMs > 0L && item.lastPositionMs > 2_000L) {
                    val fraction = (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0.03f, 1f)
                    LinearProgressIndicator(
                        progress = { fraction },
                        color = colors.accent,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp),
                    )
                }

                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "已选中",
                        tint = colors.accent,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .size(20.dp)
                            .background(Color.Black.copy(alpha = 0.65f), CircleShape),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Right metadata column
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.originalName,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = formatFileSize(item.sizeBytes),
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                    )
                    if (item.width > 0 && item.height > 0) {
                        Text(
                            text = "${item.width}×${item.height}",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!isDecoyMode) {
                        val (syncLabel, syncColor) = when (item.syncStatus) {
                            SyncStatus.SYNCED -> "已备份" to colors.synced
                            SyncStatus.CLOUD_ONLY -> "云端秒播" to colors.accent
                            SyncStatus.UPLOADING -> "上传中" to colors.accent
                            SyncStatus.DOWNLOADING -> "下载中" to colors.warning
                            SyncStatus.ERROR -> "同步失败" to colors.danger
                            SyncStatus.LOCAL_ONLY -> "仅本地" to colors.textSecondary
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = syncColor.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = syncLabel,
                                color = syncColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (item.mediaType == MediaType.VIDEO && item.lastPositionMs > 2_000L) {
                        Text(
                            text = "已看至 ${formatDuration(item.lastPositionMs)}",
                            color = colors.accent,
                            fontSize = 10.sp,
                        )
                    }
                    if (item.tags.isNotBlank()) {
                        val firstTag = item.tags.split(",", "，", " ").firstOrNull { it.isNotBlank() }
                        if (!firstTag.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = colors.info.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    text = "#$firstTag",
                                    color = colors.info,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
            }

            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "收藏",
                    tint = if (item.isFavorite) colors.danger else colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun VaultMediaTile(
    item: VaultMediaEntity,
    isSelected: Boolean,
    isDecoyMode: Boolean,
    aspectRatio: Float,
    showTitleOverlay: Boolean,
    thumbFile: File,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
) {
    val colors = VaultTheme.colors
    val thumbModel = remember(item.id, item.thumbVersion) {
        if (thumbFile.exists()) {
            VaultEncryptedImage(
                file = thumbFile,
                versionKey = item.thumbVersion.toLong() * 31L + thumbFile.lastModified(),
            )
        } else null
    }
    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.thumbnailPlaceholder)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) colors.accent else colors.cardBorder,
                shape = RoundedCornerShape(14.dp),
            )
    ) {
        if (thumbModel != null) {
            AsyncImage(
                model = thumbModel,
                imageLoader = imageLoader,
                contentDescription = item.originalName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (item.mediaType == MediaType.VIDEO) Icons.Default.PlayArrow else Icons.Default.CloudDownload,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(32.dp),
                )
            }
        }

        // Smooth bottom cinema scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (showTitleOverlay) 54.dp else 36.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
                )
        )

        // Favorite heart badge (top-left if not selected)
        if (!isSelected && item.isFavorite) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = "已收藏",
                tint = colors.danger,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
                    .size(16.dp),
            )
        }

        // Sync status badge (top-right)
        if (!isDecoyMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.58f), CircleShape)
                    .padding(4.dp)
            ) {
                val (icon, tint) = when (item.syncStatus) {
                    SyncStatus.SYNCED -> Icons.Default.CloudDone to colors.synced
                    SyncStatus.LOCAL_ONLY -> Icons.Default.CloudOff to Color.LightGray
                    SyncStatus.UPLOADING -> Icons.Default.CloudUpload to colors.accent
                    SyncStatus.CLOUD_ONLY -> Icons.Default.CloudDownload to colors.accent
                    SyncStatus.DOWNLOADING -> Icons.Default.CloudDownload to colors.warning
                    SyncStatus.ERROR -> Icons.Default.ErrorOutline to colors.danger
                }
                Icon(
                    imageVector = icon,
                    contentDescription = item.syncStatus.name,
                    tint = tint,
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        if (showTitleOverlay) {
            Text(
                text = item.originalName,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 7.dp, end = 58.dp, bottom = 8.dp),
            )
        } else if (item.sizeBytes >= 1024 * 1024) {
            Text(
                text = formatFileSize(item.sizeBytes),
                color = Color.White,
                fontSize = 9.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 7.dp),
            )
        }

        if (item.mediaType == MediaType.VIDEO) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 7.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text(formatDuration(item.durationMs), color = Color.White, fontSize = 10.sp)
            }
        }

        // Resume watch progress bar (bottom edge)
        if (item.mediaType == MediaType.VIDEO && item.durationMs > 0L && item.lastPositionMs > 2_000L) {
            val fraction = (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0.03f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                color = colors.accent,
                trackColor = Color.White.copy(alpha = 0.2f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp),
            )
        }

        if (isSelected) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "已选中",
                tint = colors.accent,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape),
            )
        }
    }
}

fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSec = durationMs / 1000
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

@Composable
private fun SealUnifiedListCard(
    item: SealMediaFile,
    lastPositionMs: Long,
    durationMs: Long,
    isSelected: Boolean,
    imageLoader: ImageLoader,
    onToggleFavorite: () -> Unit,
    onQuickImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VaultTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) colors.accent.copy(alpha = 0.16f) else colors.cardSurface,
        contentColor = colors.textPrimary,
        shadowElevation = if (colors.isDark) 0.dp else 1.5.dp,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) colors.accent else colors.cardBorder,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(136.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.thumbnailPlaceholder),
            ) {
                val model: Any = if (item.mediaType == MediaType.VIDEO) {
                    LocalVideoThumbnail(file = item.file, lastModified = item.lastModified)
                } else {
                    item.file
                }
                AsyncImage(
                    model = model,
                    imageLoader = imageLoader,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))
                        ),
                )
                if (item.mediaType == MediaType.VIDEO) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 5.dp)
                            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                        Text(
                            text = if (durationMs > 0L) formatDuration(durationMs) else "视频",
                            color = Color.White,
                            fontSize = 10.sp,
                        )
                    }
                }
                if (item.mediaType == MediaType.VIDEO && durationMs > 0L && lastPositionMs > 2_000L) {
                    val fraction = (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0.03f, 1f)
                    LinearProgressIndicator(
                        progress = { fraction },
                        color = colors.accent,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp),
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "已选中",
                        tint = colors.accent,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .size(20.dp)
                            .background(Color.Black.copy(alpha = 0.65f), CircleShape),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MediaStatusChip(kind = MediaStatusKind.PENDING_ENCRYPT)
                    Text(formatFileSize(item.sizeBytes), color = colors.textSecondary, fontSize = 11.sp)
                }
            }

            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "喜欢",
                    tint = if (item.isFavorite) colors.danger else colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onQuickImport) {
                Icon(
                    imageVector = Icons.Default.EnhancedEncryption,
                    contentDescription = "加密入库",
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun SealUnifiedTile(
    item: SealMediaFile,
    isSelected: Boolean,
    aspectRatio: Float,
    showTitleOverlay: Boolean,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
) {
    val colors = VaultTheme.colors
    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.thumbnailPlaceholder)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) colors.accent else colors.cardBorder,
                shape = RoundedCornerShape(14.dp),
            ),
    ) {
        val model: Any = if (item.mediaType == MediaType.VIDEO) {
            LocalVideoThumbnail(file = item.file, lastModified = item.lastModified)
        } else {
            item.file
        }
        AsyncImage(
            model = model,
            imageLoader = imageLoader,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (showTitleOverlay) 54.dp else 36.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
                ),
        )
        if (!isSelected && item.isFavorite) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = "喜欢",
                tint = colors.danger,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
                    .size(16.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.60f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
        ) {
            Text(
                text = item.sourceBucket,
                color = colors.info,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
        if (showTitleOverlay) {
            Text(
                text = item.name,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 7.dp, end = 54.dp, bottom = 8.dp),
            )
        } else {
            Text(
                text = formatFileSize(item.sizeBytes),
                color = Color.White,
                fontSize = 9.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 7.dp),
            )
        }
        if (item.mediaType == MediaType.VIDEO) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 7.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = if (item.durationMs > 0L) formatDuration(item.durationMs) else "视频",
                    color = Color.White,
                    fontSize = 10.sp,
                )
            }
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "已选中",
                tint = colors.accent,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape),
            )
        }
    }
}
