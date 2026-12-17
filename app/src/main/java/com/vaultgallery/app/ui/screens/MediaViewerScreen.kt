package com.vaultgallery.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.vaultgallery.app.AppContainer
import com.vaultgallery.app.data.MediaBookmarkEntity
import com.vaultgallery.app.data.MediaType
import com.vaultgallery.app.data.SealMediaFile
import com.vaultgallery.app.data.SubtitleBgPreset
import com.vaultgallery.app.data.SubtitleColorPreset
import com.vaultgallery.app.data.SubtitleSizePreset
import com.vaultgallery.app.data.SyncStatus
import com.vaultgallery.app.data.VaultMediaEntity
import com.vaultgallery.app.data.VaultSettingsState
import com.vaultgallery.app.media.VaultEncryptedImage
import com.vaultgallery.app.ui.player.QueueEntry
import com.vaultgallery.app.ui.player.VaultGestureVideoPlayer
import com.vaultgallery.app.ui.player.VideoPlaybackSource
import com.vaultgallery.app.ui.theme.RoseDanger
import com.vaultgallery.app.ui.theme.SkyAccent
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaViewerScreen(
    item: VaultMediaEntity?,
    playlist: List<VaultMediaEntity>,
    encryptedMediaFile: File?,
    encryptedThumbFile: File?,
    settings: VaultSettingsState,
    container: AppContainer,
    initialSeekOverrideMs: Long = -1L,
    bookmarks: List<MediaBookmarkEntity> = emptyList(),
    onAddBookmark: ((positionMs: Long, label: String) -> Unit)? = null,
    onDeleteBookmark: ((String) -> Unit)? = null,
    onSetCoverFrame: ((VaultMediaEntity, Long) -> Unit)? = null,
    onFindSimilar: ((VaultMediaEntity) -> Unit)? = null,
    onNavigateToItem: (String) -> Unit,
    onBack: () -> Unit,
    onPanicLock: () -> Unit,
    onToggleFavorite: (VaultMediaEntity) -> Unit,
    onSavePosition: (id: String, posMs: Long, durMs: Long) -> Unit,
    onCaptureEncryptedFrame: (VaultMediaEntity, Long) -> Unit,
    onDownloadCloud: (VaultMediaEntity, (Float) -> Unit, (Boolean) -> Unit) -> Unit,
    onExport: (VaultMediaEntity) -> Unit,
    onDeleteLocalOnly: (VaultMediaEntity) -> Unit,
    onDeleteCompletely: (VaultMediaEntity) -> Unit,
    onUpdateSubtitleSize: (SubtitleSizePreset) -> Unit = {},
    onUpdateSubtitleColor: (SubtitleColorPreset) -> Unit = {},
    onUpdateSubtitleBg: (SubtitleBgPreset) -> Unit = {},
    onUpdateSubtitleOutline: (Boolean) -> Unit = {},
    onDismissGestureHint: () -> Unit = {},
) {
    var showInfoDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var localReadyTick by remember { mutableIntStateOf(0) }

    val fileExistsLocally = remember(item?.id, item?.syncStatus, localReadyTick) {
        encryptedMediaFile?.exists() == true
    }

    val currentIndex = remember(item?.id, playlist) {
        if (item == null) -1 else playlist.indexOfFirst { it.id == item.id }
    }
    val hasPrev = currentIndex > 0
    val hasNext = currentIndex >= 0 && currentIndex < playlist.lastIndex

    // For videos: use full-screen VaultGestureVideoPlayer (supports local encrypted OR instant cloud HTTP Range streaming!)
    if (item != null && item.mediaType == MediaType.VIDEO && (fileExistsLocally || item.driveMediaFileId != null)) {
        val source = remember(item.id, fileExistsLocally, item.driveMediaFileId) {
            if (fileExistsLocally && encryptedMediaFile != null) {
                VideoPlaybackSource.LocalEncrypted(item.id, encryptedMediaFile)
            } else {
                VideoPlaybackSource.CloudEncryptedStream(item.id, item.driveMediaFileId!!)
            }
        }

        val queueEntries = remember(playlist, item.id) {
            playlist.map { entry ->
                QueueEntry(
                    id = entry.id,
                    title = entry.originalName,
                    durationMs = entry.durationMs,
                    isCurrent = entry.id == item.id,
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            VaultGestureVideoPlayer(
                title = item.originalName,
                source = source,
                container = container,
                settings = settings,
                initialPositionMs = if (initialSeekOverrideMs >= 0L) initialSeekOverrideMs else item.lastPositionMs,
                hasPrevious = hasPrev,
                hasNext = hasNext,
                queueEntries = queueEntries,
                onSelectQueueIndex = { idx ->
                    playlist.getOrNull(idx)?.let { onNavigateToItem(it.id) }
                },
                onPrevious = {
                    if (hasPrev) onNavigateToItem(playlist[currentIndex - 1].id)
                },
                onNext = {
                    if (hasNext) onNavigateToItem(playlist[currentIndex + 1].id)
                },
                onBack = onBack,
                onPanicLock = onPanicLock,
                onSavePosition = { pos, dur -> onSavePosition(item.id, pos, dur) },
                onCaptureFrame = if (fileExistsLocally) {
                    { posMs -> onCaptureEncryptedFrame(item, posMs) }
                } else null,
                bookmarks = bookmarks,
                onAddBookmark = onAddBookmark,
                onDeleteBookmark = onDeleteBookmark,
                onSetCoverFrame = if (fileExistsLocally && onSetCoverFrame != null) {
                    { posMs -> onSetCoverFrame(item, posMs) }
                } else null,
                onFindSimilar = if (onFindSimilar != null) {
                    { onFindSimilar(item) }
                } else null,
                onUpdateSubtitleSize = onUpdateSubtitleSize,
                onUpdateSubtitleColor = onUpdateSubtitleColor,
                onUpdateSubtitleBg = onUpdateSubtitleBg,
                onUpdateSubtitleOutline = onUpdateSubtitleOutline,
                onDismissGestureHint = onDismissGestureHint,
                isFavorite = item.isFavorite,
                onToggleFavorite = { onToggleFavorite(item) },
                extraTopActions = {
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多操作", tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            if (!fileExistsLocally && item.driveMediaFileId != null) {
                                DropdownMenuItem(
                                    text = { Text("完整下载到本地离线保存") },
                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        isDownloading = true
                                        onDownloadCloud(item, { downloadProgress = it }) { ok ->
                                            isDownloading = false
                                            if (ok) localReadyTick++
                                        }
                                    },
                                )
                            }
                            if (fileExistsLocally) {
                                DropdownMenuItem(
                                    text = { Text("导出到系统相册") },
                                    leadingIcon = { Icon(Icons.Default.IosShare, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onExport(item)
                                    },
                                )
                            }
                            if (fileExistsLocally && item.driveMediaFileId != null) {
                                DropdownMenuItem(
                                    text = { Text("仅删本地释放空间") },
                                    leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onDeleteLocalOnly(item)
                                        localReadyTick++
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("文件详情") },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showInfoDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("彻底删除", color = RoseDanger) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = RoseDanger) },
                                onClick = {
                                    showOverflowMenu = false
                                    showDeleteDialog = true
                                },
                            )
                        }
                    }
                },
            )

            if (isDownloading) {
                LinearProgressIndicator(
                    progress = { downloadProgress },
                    color = SkyAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                )
            }
        }
    } else {
        // Photo viewer or unavailable cloud item
        Scaffold(
            containerColor = Color.Black,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = item?.originalName ?: "媒体查看",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = Color.White,
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Black.copy(alpha = 0.72f),
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White,
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                    actions = {
                        if (item != null) {
                            if (fileExistsLocally) {
                                IconButton(onClick = { onExport(item) }) {
                                    Icon(Icons.Default.IosShare, contentDescription = "导出到系统相册")
                                }
                            }
                            if (fileExistsLocally && item.driveMediaFileId != null) {
                                IconButton(onClick = {
                                    onDeleteLocalOnly(item)
                                    localReadyTick++
                                }) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = "仅删本地释放空间")
                                }
                            }
                            IconButton(onClick = { showInfoDialog = true }) {
                                Icon(Icons.Default.Info, contentDescription = "详情")
                            }
                            IconButton(onClick = { showDeleteDialog = true }) {
                                Icon(Icons.Default.Delete, contentDescription = "彻底删除", tint = RoseDanger)
                            }
                        }
                    },
                )
            },
            bottomBar = {
                if (item != null) {
                    ViewerBottomFavoriteBar(
                        isFavorite = item.isFavorite,
                        onToggleFavorite = { onToggleFavorite(item) },
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                if (item == null || encryptedMediaFile == null) {
                    Text("未找到该媒体项", color = Color.White)
                } else if (!fileExistsLocally) {
                    CloudOnlyPlaceholder(
                        item = item,
                        thumbFile = encryptedThumbFile,
                        imageLoader = container.imageLoader,
                        isDownloading = isDownloading || item.syncStatus == SyncStatus.DOWNLOADING,
                        progress = downloadProgress,
                        onDownloadClick = {
                            isDownloading = true
                            downloadProgress = 0f
                            onDownloadCloud(
                                item,
                                { p -> downloadProgress = p },
                                { ok ->
                                    isDownloading = false
                                    if (ok) localReadyTick++
                                },
                            )
                        },
                    )
                } else {
                    ZoomableEncryptedPhoto(
                        file = encryptedMediaFile,
                        mimeType = item.mimeType,
                        imageLoader = container.imageLoader,
                    )
                }
            }
        }
    }

    if (showInfoDialog && item != null) {
        val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("加密文件详情") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("名称：${item.originalName}")
                    Text("类型：${item.mimeType}")
                    Text("大小：${formatFileSize(item.sizeBytes)}")
                    if (item.width > 0 && item.height > 0) {
                        Text("分辨率：${item.width} × ${item.height}")
                    }
                    if (item.mediaType == MediaType.VIDEO && item.durationMs > 0) {
                        Text("时长：${formatDuration(item.durationMs)}")
                    }
                    if (item.lastPositionMs > 0) {
                        Text("续播进度：${formatDuration(item.lastPositionMs)}")
                    }
                    Text("导入时间：${formatter.format(Date(item.importedAt))}")
                    Text("同步状态：${item.syncStatus.name}")
                    Text("SHA-256：${item.sha256.take(16)}...")
                    if (!item.lastError.isNullOrBlank()) {
                        Text("最近错误：${item.lastError}", color = RoseDanger)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("关闭") }
            },
        )
    }

    if (showDeleteDialog && item != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("彻底删除此文件？") },
            text = { Text("将同时删除本地密文文件及云端备份（若有），此操作不可恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteCompletely(item)
                        onBack()
                    }
                ) {
                    Text("确认删除", color = RoseDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            },
        )
    }
}

/**
 * Full-screen viewer/player for media located inside Seal's hidden download folder (`/Download/.Seal`),
 * sharing the exact same V1.1 gesture video player and offering 1-tap encrypted import into Vault.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SealMediaViewerScreen(
    item: SealMediaFile?,
    playlist: List<SealMediaFile>,
    settings: VaultSettingsState,
    container: AppContainer,
    initialPositionMs: Long = 0L,
    onSavePosition: (path: String, positionMs: Long, durationMs: Long) -> Unit = { _, _, _ -> },
    onSelectIndex: (Int) -> Unit,
    onBack: () -> Unit,
    onPanicLock: () -> Unit,
    onToggleFavorite: (SealMediaFile) -> Unit = {},
    onImportToVault: (SealMediaFile, deleteOriginal: Boolean) -> Unit,
    onCaptureToVault: (SealMediaFile, Long) -> Unit,
    onDeleteSealFile: (SealMediaFile) -> Unit,
    onUpdateSubtitleSize: (SubtitleSizePreset) -> Unit = {},
    onUpdateSubtitleColor: (SubtitleColorPreset) -> Unit = {},
    onUpdateSubtitleBg: (SubtitleBgPreset) -> Unit = {},
    onUpdateSubtitleOutline: (Boolean) -> Unit = {},
    onDismissGestureHint: () -> Unit = {},
) {
    var showImportDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val currentIndex = remember(item?.path, playlist) {
        if (item == null) -1 else playlist.indexOfFirst { it.path == item.path }
    }
    val hasPrev = currentIndex > 0
    val hasNext = currentIndex >= 0 && currentIndex < playlist.lastIndex

    if (item == null) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text("文件不存在或已被移除", color = Color.White)
        }
        return
    }

    if (item.mediaType == MediaType.VIDEO) {
        val sealQueue = remember(playlist, item.path) {
            playlist.map { entry ->
                QueueEntry(
                    id = entry.path,
                    title = entry.name,
                    durationMs = entry.durationMs,
                    isCurrent = entry.path == item.path,
                )
            }
        }
        VaultGestureVideoPlayer(
            title = item.name,
            source = VideoPlaybackSource.LocalPlainFile(item.file),
            container = container,
            settings = settings,
            initialPositionMs = initialPositionMs,
            hasPrevious = hasPrev,
            hasNext = hasNext,
            queueEntries = sealQueue,
            onSelectQueueIndex = onSelectIndex,
            onPrevious = { if (hasPrev) onSelectIndex(currentIndex - 1) },
            onNext = { if (hasNext) onSelectIndex(currentIndex + 1) },
            onBack = onBack,
            onPanicLock = onPanicLock,
            onSavePosition = { posMs, durMs -> onSavePosition(item.path, posMs, durMs) },
            onCaptureFrame = { posMs -> onCaptureToVault(item, posMs) },
            onUpdateSubtitleSize = onUpdateSubtitleSize,
            onUpdateSubtitleColor = onUpdateSubtitleColor,
            onUpdateSubtitleBg = onUpdateSubtitleBg,
            onUpdateSubtitleOutline = onUpdateSubtitleOutline,
            onDismissGestureHint = onDismissGestureHint,
            isFavorite = item.isFavorite,
            onToggleFavorite = { onToggleFavorite(item) },
            extraTopActions = {
                IconButton(onClick = { showImportDialog = true }) {
                    Icon(Icons.Default.EnhancedEncryption, contentDescription = "加密移入保险箱", tint = SkyAccent)
                }
                IconButton(onClick = { showDeleteDialog = true }) {
                    Icon(Icons.Default.Delete, contentDescription = "删除文件", tint = RoseDanger)
                }
            },
        )
    } else {
        Scaffold(
            containerColor = Color.Black,
            topBar = {
                TopAppBar(
                    title = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Black.copy(alpha = 0.72f),
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White,
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                    actions = {
                        IconButton(onClick = { showImportDialog = true }) {
                            Icon(Icons.Default.EnhancedEncryption, contentDescription = "加密移入保险箱", tint = SkyAccent)
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "删除", tint = RoseDanger)
                        }
                    },
                )
            },
            bottomBar = {
                ViewerBottomFavoriteBar(
                    isFavorite = item.isFavorite,
                    onToggleFavorite = { onToggleFavorite(item) },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = item.file,
                    imageLoader = container.imageLoader,
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("加密移入隐私保险箱") },
            text = { Text("将「${item.name}」使用 AES-256-GCM 加密导入保险箱，并可在导入后删除 .Seal 目录中的明文原文件。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showImportDialog = false
                        onImportToVault(item, true)
                        onBack()
                    }
                ) {
                    Text("加密并删除原文件", color = SkyAccent)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showImportDialog = false
                        onImportToVault(item, false)
                    }
                ) {
                    Text("仅加密保留原文件")
                }
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("删除 Seal 隐藏目录文件？") },
            text = { Text("将永久删除磁盘文件：${item.path}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteSealFile(item)
                        onBack()
                    }
                ) {
                    Text("确认删除", color = RoseDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun CloudOnlyPlaceholder(
    item: VaultMediaEntity,
    thumbFile: File?,
    imageLoader: ImageLoader,
    isDownloading: Boolean,
    progress: Float,
    onDownloadClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
    ) {
        if (thumbFile != null && thumbFile.exists()) {
            AsyncImage(
                model = VaultEncryptedImage(file = thumbFile),
                imageLoader = imageLoader,
                contentDescription = item.originalName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
        Text(
            text = "此照片目前仅存储在 Google Drive 隐藏目录",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "文件大小：${formatFileSize(item.sizeBytes)}",
            color = Color.LightGray,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(modifier = Modifier.height(20.dp))
        if (isDownloading) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(0.7f),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text("正在下载密文 ${(progress * 100).toInt()}%...", color = Color.LightGray)
        } else {
            Button(onClick = onDownloadClick) {
                Icon(Icons.Default.CloudDownload, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("下载密文并查看")
            }
        }
    }
}

@Composable
private fun ZoomableEncryptedPhoto(
    file: File,
    mimeType: String,
    imageLoader: ImageLoader,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(file) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    scale = newScale
                    offset = if (newScale > 1f) {
                        offset + pan
                    } else {
                        Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = VaultEncryptedImage(file = file, mimeType = mimeType),
            imageLoader = imageLoader,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
        )
    }
}

@Composable
private fun ViewerBottomFavoriteBar(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.72f))
            .navigationBarsPadding()
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (isFavorite) RoseDanger.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.12f),
            border = BorderStroke(
                1.dp,
                if (isFavorite) RoseDanger.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.18f),
            ),
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleFavorite()
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) "已喜欢" else "喜欢",
                    tint = if (isFavorite) RoseDanger else Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = if (isFavorite) "已喜欢" else "喜欢",
                    color = if (isFavorite) RoseDanger else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.2f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}
