package com.vaultgallery.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.data.SyncStatus
import com.vaultgallery.app.ui.VaultViewModel
import com.vaultgallery.app.ui.theme.DestructiveConfirmDialog
import com.vaultgallery.app.ui.theme.SecurityNoticeBanner
import com.vaultgallery.app.ui.theme.VaultTheme

private data class PrivacyRiskItem(
    val severity: Int, // 0 = high, 1 = medium
    val title: String,
    val detail: String,
    val actionLabel: String,
    val isWarning: Boolean,
    val onAction: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyStorageScreen(
    viewModel: VaultViewModel,
    onBack: () -> Unit,
    onOpenBackupCenter: () -> Unit,
    onOpenTrash: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {},
) {
    val breakdown by viewModel.storageBreakdown.collectAsState()
    val allMedia by viewModel.allMedia.collectAsState()
    val sealResult by viewModel.sealScanResult.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val vaultMode by viewModel.vaultMode.collectAsState()
    val lastReport by viewModel.lastBackupReport.collectAsState()

    var showClearCacheConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageBreakdown()
        viewModel.refreshSealTmpJunk()
    }

    val pendingPlaintextFiles = remember(sealResult) {
        sealResult?.items.orEmpty().filter { !it.alreadyInVault }
    }
    val errorMediaCount = remember(allMedia) {
        allMedia.count { it.syncStatus == SyncStatus.ERROR }
    }
    val sevenDaysMs = 7L * 24L * 3600L * 1000L
    val isBackupStale = settings.driveConnected && (
        settings.lastBackupVerifiedAt <= 0L ||
            (System.currentTimeMillis() - settings.lastBackupVerifiedAt) > sevenDaysMs
        )

    val riskItems = buildList {
        if (vaultMode == VaultMode.REAL && pendingPlaintextFiles.isNotEmpty()) {
            add(
                PrivacyRiskItem(
                    severity = 0,
                    title = "${pendingPlaintextFiles.size} 个明文媒体等待加密入库",
                    detail = "当前仍位于外部下载目录（${formatFileSize(breakdown.pendingPlaintextBytes)}），可能被文件管理器访问。",
                    actionLabel = "立即加密入库",
                    isWarning = true,
                    onAction = {
                        viewModel.importSealFilesToVault(
                            items = pendingPlaintextFiles,
                            deleteOriginals = settings.deleteSealOriginalAfterImport,
                        )
                    },
                )
            )
        }
        if (errorMediaCount > 0 || (lastReport != null && !lastReport!!.allHealthy)) {
            val missingCount = lastReport?.missingIds?.size ?: 0
            add(
                PrivacyRiskItem(
                    severity = 0,
                    title = "云端备份存在异常项目",
                    detail = buildString {
                        if (errorMediaCount > 0) append("$errorMediaCount 个文件同步出错")
                        if (errorMediaCount > 0 && missingCount > 0) append("，")
                        if (missingCount > 0) append("$missingCount 个云端对象校验缺失")
                    }.ifBlank { "建议立即重新检查云端备份完整性。" },
                    actionLabel = "查看备份中心",
                    isWarning = true,
                    onAction = onOpenBackupCenter,
                )
            )
        }
        if (vaultMode == VaultMode.REAL && isBackupStale) {
            add(
                PrivacyRiskItem(
                    severity = 1,
                    title = if (settings.lastBackupVerifiedAt <= 0L) "云端备份尚未执行过完整性校验" else "距离上次备份校验已超过 7 天",
                    detail = "在释放本地空间或更换设备前，建议先验证云端密文对象与索引完整性。",
                    actionLabel = "前往校验",
                    isWarning = true,
                    onAction = onOpenBackupCenter,
                )
            )
        }
        if (breakdown.remoteCacheBytes > 256L * 1024L * 1024L || breakdown.tmpJunkCount > 0) {
            add(
                PrivacyRiskItem(
                    severity = 1,
                    title = "可清理缓存与下载残片",
                    detail = "云端流播缓存 ${formatFileSize(breakdown.remoteCacheBytes)}，临时残片 ${formatFileSize(breakdown.tmpJunkBytes)}（${breakdown.tmpJunkCount} 个）。",
                    actionLabel = "安全清理",
                    isWarning = false,
                    onAction = { showClearCacheConfirm = true },
                )
            )
        }
    }.sortedBy { it.severity }

    val colorEncrypted = MaterialTheme.colorScheme.primary
    val colorPlaintext = VaultTheme.colors.warning
    val colorCache = Color(0xFF4BA3E3)
    val colorJunk = VaultTheme.colors.danger

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("安全与存储中心", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "本地密文占用、明文风险与缓存体检",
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
                    IconButton(onClick = {
                        viewModel.refreshStorageBreakdown()
                        viewModel.refreshSealTmpJunk()
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新统计")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Vault Status Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, VaultTheme.colors.success.copy(alpha = 0.28f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VaultTheme.colors.success.copy(alpha = 0.14f),
                                modifier = Modifier.size(42.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = VaultTheme.colors.success,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (vaultMode == VaultMode.DECOY) "保险箱已解锁（伪装空间）" else "保险箱已解锁 · 加密运行中",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (breakdown.isComputing) {
                                        "正在统计真实磁盘占用..."
                                    } else {
                                        "本地托管总计 ${formatFileSize(breakdown.totalManagedBytes)} · 密文 ${breakdown.localEncryptedCount} 项"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.lockVault() },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("锁定", fontSize = 12.sp)
                            }
                        }

                        if (!settings.flagSecureEnabled) {
                            SecurityNoticeBanner(
                                text = "当前已关闭防截屏保护（FLAG_SECURE），建议在设置 → 安全与隐私中重新开启。",
                                isWarning = true,
                            )
                        }
                    }
                }
            }

            // 2. Segmented Storage Breakdown Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "本地存储构成",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (breakdown.isComputing) "正在统计..." else formatFileSize(breakdown.totalManagedBytes),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        // Segmented distribution bar (only renders proportional segments when real total > 0)
                        val total = breakdown.totalManagedBytes.coerceAtLeast(1L)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            if (!breakdown.isComputing && breakdown.totalManagedBytes > 0L) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    val wEnc = (breakdown.localEncryptedBytes.toFloat() / total).coerceIn(0f, 1f)
                                    val wPlain = (breakdown.pendingPlaintextBytes.toFloat() / total).coerceIn(0f, 1f)
                                    val wCache = (breakdown.remoteCacheBytes.toFloat() / total).coerceIn(0f, 1f)
                                    val wJunk = (breakdown.tmpJunkBytes.toFloat() / total).coerceIn(0f, 1f)
                                    if (wEnc > 0.005f) {
                                        Box(Modifier.weight(wEnc).fillMaxHeight().background(colorEncrypted))
                                    }
                                    if (wPlain > 0.005f) {
                                        Box(Modifier.weight(wPlain).fillMaxHeight().background(colorPlaintext))
                                    }
                                    if (wCache > 0.005f) {
                                        Box(Modifier.weight(wCache).fillMaxHeight().background(colorCache))
                                    }
                                    if (wJunk > 0.005f) {
                                        Box(Modifier.weight(wJunk).fillMaxHeight().background(colorJunk))
                                    }
                                }
                            }
                        }

                        StorageRowItem(
                            dotColor = colorEncrypted,
                            label = "本地加密媒体",
                            detail = "${breakdown.localEncryptedCount} 项 · 应用私有密文区",
                            value = if (breakdown.isComputing) "统计中..." else formatFileSize(breakdown.localEncryptedBytes),
                        )
                        StorageRowItem(
                            dotColor = VaultTheme.colors.success,
                            label = "仅云端可用（不占本地）",
                            detail = "${breakdown.cloudOnlyCount} 项 · 支持按需流播",
                            value = if (breakdown.isComputing) "统计中..." else formatFileSize(breakdown.cloudOnlyBytes),
                        )
                        StorageRowItem(
                            dotColor = colorPlaintext,
                            label = "待加密明文媒体",
                            detail = "${breakdown.pendingPlaintextCount} 项 · 外部下载目录",
                            value = if (breakdown.isComputing) "统计中..." else formatFileSize(breakdown.pendingPlaintextBytes),
                        )
                        StorageRowItem(
                            dotColor = colorCache,
                            label = "云端密文流播缓存",
                            detail = "LRU 自动淘汰上限 ${settings.remoteCacheLimitMb} MB",
                            value = if (breakdown.isComputing) "统计中..." else formatFileSize(breakdown.remoteCacheBytes),
                        )
                        StorageRowItem(
                            dotColor = colorJunk,
                            label = "下载临时残片",
                            detail = "${breakdown.tmpJunkCount} 个残片（清理时自动跳过进行中任务）",
                            value = if (breakdown.isComputing) "统计中..." else formatFileSize(breakdown.tmpJunkBytes),
                        )
                        StorageRowItem(
                            dotColor = MaterialTheme.colorScheme.outline,
                            label = "30 天加密回收站",
                            detail = "${breakdown.trashedCount} 项暂存密文（可还原或清空）",
                            value = if (breakdown.isComputing) "统计中..." else formatFileSize(breakdown.trashedBytes),
                        )
                    }
                }
            }

            // 3. Risk / Attention Items (Sorted by severity)
            item {
                Text(
                    "需要关注",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            if (riskItems.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, VaultTheme.colors.success.copy(alpha = 0.25f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = VaultTheme.colors.success,
                            )
                            Column {
                                Text("隐私与存储状态健康", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "无待加密明文滞留，无同步异常，缓存占用正常。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                items(riskItems.size) { index ->
                    val risk = riskItems[index]
                    val accent = if (risk.isWarning) VaultTheme.colors.warning else MaterialTheme.colorScheme.primary
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (risk.isWarning) Icons.Rounded.WarningAmber else Icons.Rounded.CleaningServices,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = risk.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = risk.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = risk.onAction,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                            ) {
                                Text(risk.actionLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // 4. Quick Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenTrash,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 12.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (breakdown.trashedCount > 0) "回收站 (${breakdown.trashedCount})" else "加密回收站",
                                fontSize = 13.sp,
                            )
                        }
                        if (vaultMode == VaultMode.REAL) {
                            OutlinedButton(
                                onClick = onOpenDuplicates,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(vertical = 12.dp),
                            ) {
                                Icon(Icons.Rounded.Compare, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("相似去重", fontSize = 13.sp)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenBackupCenter,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 12.dp),
                        ) {
                            Icon(Icons.Rounded.CloudDone, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("备份与恢复", fontSize = 13.sp)
                        }
                        Button(
                            onClick = { showClearCacheConfirm = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 12.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("安全清理缓存", fontSize = 13.sp)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showClearCacheConfirm) {
        val clearableTotal = breakdown.remoteCacheBytes + breakdown.tmpJunkBytes
        DestructiveConfirmDialog(
            title = "安全清理缓存与残片？",
            message = "将清理云端密文流播缓存与已停止任务的下载残片，预计释放 ${formatFileSize(clearableTotal)}。\n\n• 不会删除任何已加密入库的媒体文件\n• 正在进行的下载临时文件将自动跳过保护",
            confirmLabel = "确认清理",
            onConfirm = {
                showClearCacheConfirm = false
                viewModel.safeClearCaches()
            },
            onDismiss = { showClearCacheConfirm = false },
        )
    }
}

@Composable
private fun StorageRowItem(
    dotColor: Color,
    label: String,
    detail: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
