package com.vaultgallery.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.download.DownloadTaskState
import com.vaultgallery.app.download.DownloadTaskStatus
import com.vaultgallery.app.ui.VaultViewModel
import com.vaultgallery.app.ui.theme.VaultTheme
import java.io.File

private enum class TaskFilterTab(val label: String) {
    ALL("全部"),
    ACTIVE("进行中"),
    PENDING("待处理"),
    FAILED("失败"),
    DONE("已完成"),
}

private enum class UnifiedTaskBucket {
    FAILED,
    PENDING,
    ACTIVE,
    DONE,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskCenterScreen(
    viewModel: VaultViewModel,
    onBack: () -> Unit,
    onOpenBackupCenter: () -> Unit,
    onOpenDownloadTab: () -> Unit,
) {
    val downloadTasks by viewModel.downloadTasks.collectAsState()
    val importProgress by viewModel.importProgress.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val isScanningSeal by viewModel.isScanningSeal.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val sealResult by viewModel.sealScanResult.collectAsState()

    var selectedTab by remember { mutableStateOf(TaskFilterTab.ALL) }
    val pendingPlaintextFiles = remember(sealResult) {
        sealResult?.items.orEmpty().filter { !it.alreadyInVault }
    }
    val pendingAutoEncryptFiles = remember(settings.pendingAutoEncryptPaths) {
        settings.pendingAutoEncryptPaths.map { File(it) }.filter { it.isFile }
    }

    // Classify download tasks by v2.1 priority buckets
    val classifiedDownloads = remember(downloadTasks) {
        downloadTasks.map { task ->
            val bucket = when {
                task.status == DownloadTaskStatus.FAILED -> UnifiedTaskBucket.FAILED
                task.status == DownloadTaskStatus.COMPLETED && task.autoEncrypt && !task.encryptedIntoVault ->
                    UnifiedTaskBucket.PENDING
                task.status.isActive -> UnifiedTaskBucket.ACTIVE
                else -> UnifiedTaskBucket.DONE
            }
            task to bucket
        }.sortedWith(
            compareBy<Pair<DownloadTaskState, UnifiedTaskBucket>> { it.second.ordinal }
                .thenByDescending { it.first.createdAt }
        )
    }

    val activeCount = classifiedDownloads.count { it.second == UnifiedTaskBucket.ACTIVE } +
        (if (importProgress.isImporting) 1 else 0) +
        (if (syncState.isSyncing) 1 else 0) +
        (if (isScanningSeal) 1 else 0)
    val pendingCount = classifiedDownloads.count { it.second == UnifiedTaskBucket.PENDING } +
        (if (pendingAutoEncryptFiles.isNotEmpty()) 1 else 0) +
        (if (pendingPlaintextFiles.isNotEmpty()) 1 else 0)
    val failedCount = classifiedDownloads.count { it.second == UnifiedTaskBucket.FAILED } +
        (if (!syncState.lastError.isNullOrBlank()) 1 else 0)
    val doneCount = classifiedDownloads.count { it.second == UnifiedTaskBucket.DONE }

    val visibleDownloads = remember(classifiedDownloads, selectedTab) {
        when (selectedTab) {
            TaskFilterTab.ALL -> classifiedDownloads
            TaskFilterTab.ACTIVE -> classifiedDownloads.filter { it.second == UnifiedTaskBucket.ACTIVE }
            TaskFilterTab.PENDING -> classifiedDownloads.filter { it.second == UnifiedTaskBucket.PENDING }
            TaskFilterTab.FAILED -> classifiedDownloads.filter { it.second == UnifiedTaskBucket.FAILED }
            TaskFilterTab.DONE -> classifiedDownloads.filter { it.second == UnifiedTaskBucket.DONE }
        }
    }

    val showSyncError = !syncState.lastError.isNullOrBlank() &&
        (selectedTab == TaskFilterTab.ALL || selectedTab == TaskFilterTab.FAILED)
    val showSyncActive = syncState.isSyncing &&
        (selectedTab == TaskFilterTab.ALL || selectedTab == TaskFilterTab.ACTIVE)
    val showImportActive = importProgress.isImporting &&
        (selectedTab == TaskFilterTab.ALL || selectedTab == TaskFilterTab.ACTIVE)
    val showScanActive = isScanningSeal &&
        (selectedTab == TaskFilterTab.ALL || selectedTab == TaskFilterTab.ACTIVE)
    val showPendingEncryptCard = (pendingPlaintextFiles.isNotEmpty() || pendingAutoEncryptFiles.isNotEmpty()) &&
        (selectedTab == TaskFilterTab.ALL || selectedTab == TaskFilterTab.PENDING)

    val hasAnyVisible = showSyncError || showSyncActive || showImportActive ||
        showScanActive || showPendingEncryptCard || visibleDownloads.isNotEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "任务中心",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "下载、加密入库、云同步与扫描统一队列",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (doneCount > 0) {
                        TextButton(onClick = { viewModel.clearFinishedDownloads() }) {
                            Text("清除已完成", fontSize = 13.sp)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Filter chips row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(TaskFilterTab.entries) { tab ->
                    val count = when (tab) {
                        TaskFilterTab.ALL -> activeCount + pendingCount + failedCount + doneCount
                        TaskFilterTab.ACTIVE -> activeCount
                        TaskFilterTab.PENDING -> pendingCount
                        TaskFilterTab.FAILED -> failedCount
                        TaskFilterTab.DONE -> doneCount
                    }
                    val label = if (count > 0) "${tab.label} · $count" else tab.label
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(label, fontSize = 13.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }

            if (!hasAnyVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = VaultTheme.colors.success.copy(alpha = 0.7f),
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = when (selectedTab) {
                                TaskFilterTab.FAILED -> "当前没有失败任务"
                                TaskFilterTab.PENDING -> "没有待加密或待处理的媒体"
                                TaskFilterTab.ACTIVE -> "当前没有正在执行的后台任务"
                                TaskFilterTab.DONE -> "暂无已完成的任务记录"
                                TaskFilterTab.ALL -> "任务队列清爽，一切就绪"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "视频下载、批量导入、加密入库与 Google Drive 同步都会在这里实时汇总。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // 1. Failed cloud sync banner (highest priority)
                    if (showSyncError) {
                        item(key = "sync_error") {
                            SystemTaskCard(
                                icon = Icons.Rounded.ErrorOutline,
                                accentColor = VaultTheme.colors.danger,
                                badgeLabel = "云同步异常",
                                title = "Google Drive 同步未完成",
                                subtitle = humanizeError(syncState.lastError.orEmpty()),
                                technicalDetail = syncState.lastError,
                                actionLabel = "重试同步",
                                onAction = { viewModel.syncNow() },
                                secondaryActionLabel = "备份中心",
                                onSecondaryAction = onOpenBackupCenter,
                            )
                        }
                    }

                    // 2. Pending local plaintext encryption card
                    if (showPendingEncryptCard) {
                        item(key = "pending_encrypt") {
                            val totalPlaintext = pendingPlaintextFiles.size
                            val totalBytes = pendingPlaintextFiles.sumOf { it.sizeBytes }
                            SystemTaskCard(
                                icon = Icons.Rounded.Lock,
                                accentColor = VaultTheme.colors.warning,
                                badgeLabel = "待加密入库",
                                title = if (totalPlaintext > 0) {
                                    "$totalPlaintext 个外部明文媒体等待加密入库"
                                } else {
                                    "${pendingAutoEncryptFiles.size} 个后台下载文件待加密"
                                },
                                subtitle = if (totalPlaintext > 0) {
                                    "占用 ${formatFileSize(totalBytes)}，加密移入保险箱后将隔离系统相册与文件管理器"
                                } else {
                                    "已解锁保险箱，可立即完成本地加密入库"
                                },
                                actionLabel = "全部加密入库",
                                onAction = {
                                    if (pendingPlaintextFiles.isNotEmpty()) {
                                        viewModel.importSealFilesToVault(
                                            items = pendingPlaintextFiles,
                                            deleteOriginals = settings.deleteSealOriginalAfterImport,
                                        )
                                    }
                                },
                            )
                        }
                    }

                    // 3. Active system operations (Sync / Import / Directory scan)
                    if (showSyncActive) {
                        item(key = "sync_active") {
                            val progress = if (syncState.totalSteps > 0) {
                                syncState.completedSteps.toFloat() / syncState.totalSteps.toFloat()
                            } else null
                            SystemTaskCard(
                                icon = Icons.Rounded.CloudSync,
                                accentColor = MaterialTheme.colorScheme.primary,
                                badgeLabel = "云端同步中",
                                title = syncState.statusText.ifBlank { "正在与 Google Drive 同步密文..." },
                                subtitle = if (syncState.totalSteps > 0) {
                                    "进度 ${syncState.completedSteps} / ${syncState.totalSteps}"
                                } else {
                                    "正在校验云端加密索引与对象列表"
                                },
                                progress = progress,
                                indeterminate = progress == null,
                            )
                        }
                    }

                    if (showImportActive) {
                        item(key = "import_active") {
                            val progress = if (importProgress.total > 0) {
                                importProgress.current.toFloat() / importProgress.total.toFloat()
                            } else null
                            SystemTaskCard(
                                icon = Icons.Rounded.FolderCopy,
                                accentColor = MaterialTheme.colorScheme.primary,
                                badgeLabel = "加密入库中",
                                title = "正在流式加密导入媒体（${importProgress.current}/${importProgress.total}）",
                                subtitle = "采用本地分块 AES-256-GCM 加密与 SHA-256 去重",
                                progress = progress,
                                indeterminate = progress == null,
                            )
                        }
                    }

                    if (showScanActive) {
                        item(key = "scan_active") {
                            SystemTaskCard(
                                icon = Icons.Rounded.Search,
                                accentColor = MaterialTheme.colorScheme.primary,
                                badgeLabel = "目录扫描中",
                                title = "正在扫描本地下载目录",
                                subtitle = settings.sealDirectoryPath,
                                indeterminate = true,
                            )
                        }
                    }

                    // 4. Download tasks list
                    items(visibleDownloads, key = { it.first.id }) { (task, _) ->
                        TaskCenterDownloadCard(
                            task = task,
                            onCancel = { viewModel.cancelDownload(task.id) },
                            onRetry = { viewModel.retryDownload(task.id) },
                            onDeleteRecord = { viewModel.removeDownload(task.id) },
                            onOpenDownload = onOpenDownloadTab,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemTaskCard(
    icon: ImageVector,
    accentColor: Color,
    badgeLabel: String,
    title: String,
    subtitle: String,
    progress: Float? = null,
    indeterminate: Boolean = false,
    technicalDetail: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    var showTech by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.14f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(icon, null, tint = accentColor, modifier = Modifier.size(14.dp))
                        Text(
                            text = badgeLabel,
                            color = accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (indeterminate) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accentColor,
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = accentColor,
                )
            } else if (indeterminate) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = accentColor,
                )
            }

            if (!technicalDetail.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showTech = !showTech }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showTech) "收起技术详情" else "查看技术详情",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        imageVector = if (showTech) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                AnimatedVisibility(visible = showTech) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = technicalDetail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            TextButton(
                                onClick = { clipboard.setText(AnnotatedString(technicalDetail)) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("复制日志", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            if (actionLabel != null || secondaryActionLabel != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (actionLabel != null && onAction != null) {
                        Button(
                            onClick = onAction,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        ) {
                            Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        OutlinedButton(
                            onClick = onSecondaryAction,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(secondaryActionLabel, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskCenterDownloadCard(
    task: DownloadTaskState,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDeleteRecord: () -> Unit,
    onOpenDownload: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var showErrorDetails by remember { mutableStateOf(false) }

    val (statusLabel, statusIcon, accentColor) = when {
        task.status == DownloadTaskStatus.FAILED -> Triple(
            "失败",
            Icons.Rounded.ErrorOutline,
            VaultTheme.colors.danger,
        )
        task.status == DownloadTaskStatus.CANCELED -> Triple(
            "已取消",
            Icons.Rounded.Close,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        task.status == DownloadTaskStatus.COMPLETED && task.encryptedIntoVault -> Triple(
            "已加密入库",
            Icons.Rounded.Lock,
            VaultTheme.colors.success,
        )
        task.status == DownloadTaskStatus.COMPLETED && task.autoEncrypt && !task.encryptedIntoVault -> Triple(
            "等待解锁后加密",
            Icons.Rounded.Schedule,
            VaultTheme.colors.warning,
        )
        task.status == DownloadTaskStatus.COMPLETED -> Triple(
            "已下载（明文目录）",
            Icons.Rounded.CheckCircle,
            VaultTheme.colors.success,
        )
        task.status == DownloadTaskStatus.IMPORTING -> Triple(
            "加密入库中",
            Icons.Rounded.Lock,
            MaterialTheme.colorScheme.primary,
        )
        task.status == DownloadTaskStatus.MERGING -> Triple(
            "合并音视频",
            Icons.Rounded.Download,
            MaterialTheme.colorScheme.primary,
        )
        task.status == DownloadTaskStatus.DOWNLOADING -> Triple(
            if (task.progress > 0f) "下载中 ${(task.progress * 100).toInt()}%" else "下载中",
            Icons.Rounded.Download,
            MaterialTheme.colorScheme.primary,
        )
        else -> Triple(
            task.status.label,
            Icons.Rounded.Schedule,
            MaterialTheme.colorScheme.primary,
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (task.status == DownloadTaskStatus.FAILED) {
                VaultTheme.colors.danger.copy(alpha = 0.3f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.14f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(statusIcon, null, tint = accentColor, modifier = Modifier.size(13.dp))
                        Text(
                            text = statusLabel,
                            color = accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Text(
                    text = task.quality.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                if (task.status.isActive) {
                    TextButton(
                        onClick = onCancel,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text("取消下载", color = VaultTheme.colors.danger, fontSize = 12.sp)
                    }
                } else {
                    if (task.status == DownloadTaskStatus.FAILED || task.status == DownloadTaskStatus.CANCELED) {
                        IconButton(onClick = onRetry, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "重试下载",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    IconButton(onClick = onDeleteRecord, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "删除任务记录",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Text(
                text = task.title.ifBlank { task.url },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (task.status.isActive) {
                if (task.progress > 0f && task.status == DownloadTaskStatus.DOWNLOADING) {
                    LinearProgressIndicator(
                        progress = { task.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }
                val etaText = if (task.etaSeconds > 0L) " · 预计剩余 ${task.etaSeconds}s" else ""
                Text(
                    text = (task.statusLine.ifBlank { task.status.label }) + etaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (task.status == DownloadTaskStatus.FAILED && !task.errorMessage.isNullOrBlank()) {
                Text(
                    text = humanizeError(task.errorMessage),
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTheme.colors.danger,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showErrorDetails = !showErrorDetails }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showErrorDetails) "收起技术详情" else "查看技术详情",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        imageVector = if (showErrorDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                AnimatedVisibility(visible = showErrorDetails) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = task.errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = { clipboard.setText(AnnotatedString(task.errorMessage)) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("复制错误详情", fontSize = 11.sp)
                                }
                                TextButton(
                                    onClick = onOpenDownload,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text("检查 Cookie / 内核", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Maps common yt-dlp / network / Drive error strings into plain, actionable Chinese copy
 * while keeping raw stderr tucked inside the expandable technical details box.
 */
internal fun humanizeError(raw: String): String {
    val lower = raw.lowercase()
    return when {
        "login" in lower || "sign in" in lower || "cookies" in lower || "403" in lower || "401" in lower ->
            "站点要求登录验证：请前往下载页使用内置浏览器登录并提取 Cookie 后重试"
        "unsupported url" in lower ->
            "当前内核暂不支持该链接格式：可尝试在下载页更新/恢复内置 yt-dlp 内核"
        "timeout" in lower || "timed out" in lower || "unable to resolve" in lower || "network" in lower ->
            "网络连接超时或无法访问站点：请检查网络或代理设置后重试"
        "http error 404" in lower || "not found" in lower || "unavailable" in lower ->
            "目标视频已被删除、设为私密或链接已失效"
        "space" in lower || "enospc" in lower ->
            "设备可用存储空间不足：请前往「安全与存储中心」清理缓存或安全释放空间"
        else -> raw.lineSequence().firstOrNull()?.take(110) ?: "任务执行失败，请展开技术详情查看原因"
    }
}
