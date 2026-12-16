package com.vaultgallery.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.cloud.RecoveryPackVerifyResult
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.data.SyncStatus
import com.vaultgallery.app.ui.VaultViewModel
import com.vaultgallery.app.ui.theme.DestructiveConfirmDialog
import com.vaultgallery.app.ui.theme.SecurityNoticeBanner
import com.vaultgallery.app.ui.theme.VaultTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRecoveryScreen(
    viewModel: VaultViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val allMedia by viewModel.allMedia.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val breakdown by viewModel.storageBreakdown.collectAsState()
    val lastReport by viewModel.lastBackupReport.collectAsState()
    val isVerifying by viewModel.isVerifyingBackup.collectAsState()
    val activityLog by viewModel.backupActivityLog.collectAsState()
    val vaultMode by viewModel.vaultMode.collectAsState()

    var showFreeSpaceDialog by remember { mutableStateOf(false) }
    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var packVerifyResult by remember { mutableStateOf<RecoveryPackVerifyResult?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageBreakdown()
    }

    val createRecoveryPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val bytes = pendingExportBytes
        pendingExportBytes = null
        if (uri != null && bytes != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                }
            }
        }
    }

    val openRecoveryPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()?.let { raw ->
                viewModel.verifyRecoveryPack(raw) { res ->
                    packVerifyResult = res
                }
            }
        }
    }

    val totalCount = allMedia.size
    val verifiedCount = remember(allMedia, settings.verifiedDriveFileIds) {
        allMedia.count { !it.driveMediaFileId.isNullOrBlank() && it.driveMediaFileId in settings.verifiedDriveFileIds }
    }
    val uploadedUnverifiedCount = remember(allMedia, settings.verifiedDriveFileIds) {
        allMedia.count {
            (it.syncStatus == SyncStatus.SYNCED || it.syncStatus == SyncStatus.CLOUD_ONLY) &&
                !it.driveMediaFileId.isNullOrBlank() &&
                it.driveMediaFileId !in settings.verifiedDriveFileIds
        }
    }
    val pendingUploadCount = remember(allMedia) {
        allMedia.count { it.syncStatus == SyncStatus.LOCAL_ONLY || it.syncStatus == SyncStatus.UPLOADING }
    }
    val errorCount = remember(allMedia) {
        allMedia.count { it.syncStatus == SyncStatus.ERROR }
    }

    val formatTime: (Long) -> String = remember {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val fn: (Long) -> String = { ts -> if (ts <= 0L) "尚未执行" else sdf.format(Date(ts)) }
        fn
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("备份与恢复中心", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "云端完整性校验、安全空间释放与离线恢复包",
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
            if (vaultMode == VaultMode.DECOY) {
                item {
                    SecurityNoticeBanner(
                        text = "当前处于伪装空间，云端备份与恢复包功能仅在主保险箱模式下可用。",
                        isWarning = true,
                    )
                }
            }

            // 1. Google Drive Sync & Verification Overview
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (settings.driveConnected) VaultTheme.colors.success.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (settings.driveConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = if (settings.driveConnected) VaultTheme.colors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (settings.driveConnected) "Google Drive 隐藏备份区已连接" else "尚未连接 Google Drive",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "上次同步：${formatTime(settings.lastSyncTimestamp)} · 上次校验：${formatTime(settings.lastBackupVerifiedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Real verified ratio bar
                        if (totalCount > 0) {
                            val ratio = (verifiedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "已验证云端备份：$verifiedCount / $totalCount 个文件",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = VaultTheme.colors.success,
                                    )
                                    Text(
                                        text = "${(ratio * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = VaultTheme.colors.success,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                )
                            }
                        }

                        // Strict 4-state status breakdown (never merges uploaded-unverified with verified)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BackupStatPill(
                                label = "已验证",
                                count = verifiedCount,
                                color = VaultTheme.colors.success,
                                modifier = Modifier.weight(1f),
                            )
                            BackupStatPill(
                                label = "待校验",
                                count = uploadedUnverifiedCount,
                                color = VaultTheme.colors.warning,
                                modifier = Modifier.weight(1f),
                            )
                            BackupStatPill(
                                label = "待上传",
                                count = pendingUploadCount,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            BackupStatPill(
                                label = "异常",
                                count = errorCount,
                                color = VaultTheme.colors.danger,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        if (syncState.isSyncing || isVerifying) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(
                                    text = syncState.statusText.ifBlank { "正在与 Google Drive 通信..." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        // Report result callout if user ran verification in this session
                        lastReport?.let { report ->
                            if (report.errorMessage != null) {
                                SecurityNoticeBanner(
                                    text = "校验失败：${report.errorMessage}",
                                    isWarning = true,
                                )
                            } else if (report.allHealthy) {
                                SecurityNoticeBanner(
                                    text = "完整性校验通过：主密钥头、加密索引及 ${report.verifiedCount} 个远端密文对象均核验正常。",
                                    isWarning = false,
                                )
                            } else {
                                SecurityNoticeBanner(
                                    text = buildString {
                                        append("校验发现异常：")
                                        if (!report.keyHeaderPresent) append("云端主密钥头缺失；")
                                        if (!report.manifestPresent) append("云端加密索引缺失；")
                                        if (report.missingIds.isNotEmpty()) append("${report.missingIds.size} 个媒体在云端缺失或为空。")
                                        append("建议立即重新同步后再执行空间释放。")
                                    },
                                    isWarning = true,
                                )
                            }
                        }

                        // Primary actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { viewModel.syncNow() },
                                enabled = vaultMode == VaultMode.REAL && !syncState.isSyncing && !isVerifying,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.CloudSync, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (settings.driveConnected) "立即同步" else "连接 Drive", fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = { viewModel.verifyCloudBackup() },
                                enabled = vaultMode == VaultMode.REAL && settings.driveConnected && !syncState.isSyncing && !isVerifying,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("完整性检查", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // 2. Safe Verified-Only Local Space Reclamation
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "安全释放本地空间",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "仅清理「已通过完整性校验」的本地密文副本，清理后文件转为仅云端可用，仍支持点播流播。未校验文件将被强制跳过保护。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "可安全释放：${breakdown.verifiedReclaimableCount} 项（${formatFileSize(breakdown.verifiedReclaimableBytes)}）",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (breakdown.verifiedReclaimableCount > 0) VaultTheme.colors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (breakdown.unverifiedSyncedCount > 0) {
                                Text(
                                    text = "${breakdown.unverifiedSyncedCount} 项待校验（已保护）",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultTheme.colors.warning,
                                )
                            }
                        }
                        Button(
                            onClick = { showFreeSpaceDialog = true },
                            enabled = vaultMode == VaultMode.REAL && breakdown.verifiedReclaimableCount > 0,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ),
                        ) {
                            Text(
                                if (breakdown.verifiedReclaimableCount > 0) {
                                    "释放已验证副本（${formatFileSize(breakdown.verifiedReclaimableBytes)}）"
                                } else {
                                    "请先执行「完整性检查」"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // 3. Offline Encrypted Recovery Pack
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Shield, null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "加密恢复包（离线凭证）",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        SecurityNoticeBanner(
                            text = "恢复包仅包含 PBKDF2 主密钥信封与 AES-256-GCM 加密媒体索引，不包含原视频文件。新设备恢复时仍需输入主密码解锁。",
                            isWarning = false,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    viewModel.exportRecoveryPack { res ->
                                        res.onSuccess { bytes ->
                                            pendingExportBytes = bytes
                                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                            createRecoveryPackLauncher.launch("vaultgallery_recovery_$stamp.vgrpack.json")
                                        }
                                    }
                                },
                                enabled = vaultMode == VaultMode.REAL,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.FileDownload, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("导出恢复包", fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = { openRecoveryPackLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("验证恢复包", fontSize = 13.sp)
                            }
                        }

                        packVerifyResult?.let { res ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (res.valid) {
                                    VaultTheme.colors.success.copy(alpha = 0.12f)
                                } else {
                                    VaultTheme.colors.danger.copy(alpha = 0.12f)
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (res.valid) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (res.valid) VaultTheme.colors.success else VaultTheme.colors.danger,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column {
                                        Text(
                                            text = res.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        if (res.valid && res.createdAt > 0L) {
                                            Text(
                                                text = "导出时间：${formatTime(res.createdAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Recent Sync & Verification Activity
            if (activityLog.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "最近同步与校验记录",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            activityLog.forEach { entry ->
                                Text(
                                    text = "• $entry",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showFreeSpaceDialog) {
        DestructiveConfirmDialog(
            title = "释放已验证的本地加密副本？",
            message = buildString {
                append("即将删除 ${breakdown.verifiedReclaimableCount} 个已通过云端完整性校验的本地密文副本，预计释放 ${formatFileSize(breakdown.verifiedReclaimableBytes)}。\n\n")
                append("• 最近校验时间：${formatTime(settings.lastBackupVerifiedAt)}\n")
                append("• 释放后仍保留加密缩略图，可随时云端流播或重新下载到本地\n")
                if (breakdown.unverifiedSyncedCount > 0) {
                    append("• ${breakdown.unverifiedSyncedCount} 个尚未校验的文件将被自动跳过，不会被删除")
                }
            },
            confirmLabel = "安全释放空间",
            onConfirm = {
                showFreeSpaceDialog = false
                viewModel.freeVerifiedSyncedLocalSpace()
            },
            onDismiss = { showFreeSpaceDialog = false },
        )
    }
}

@Composable
private fun BackupStatPill(
    label: String,
    count: Int,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.22f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
