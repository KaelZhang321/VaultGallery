package com.vaultgallery.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import java.util.Locale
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.vaultgallery.app.ai.DedupSensitivity
import com.vaultgallery.app.ai.SimilarMediaCandidate
import com.vaultgallery.app.ai.SimilarMediaGroup
import com.vaultgallery.app.media.LocalVideoThumbnail
import com.vaultgallery.app.media.VaultEncryptedImage
import com.vaultgallery.app.ui.UnifiedLibraryItem
import com.vaultgallery.app.ui.VaultViewModel
import com.vaultgallery.app.ui.theme.DestructiveConfirmDialog
import com.vaultgallery.app.ui.theme.SecurityNoticeBanner
import com.vaultgallery.app.ui.theme.VaultTheme
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateCleanerScreen(
    viewModel: VaultViewModel,
    imageLoader: ImageLoader,
    thumbFileFor: (String) -> File,
    onBack: () -> Unit,
    onOpenItem: (UnifiedLibraryItem) -> Unit,
) {
    val groups by viewModel.duplicateGroups.collectAsState()
    val isScanning by viewModel.isScanningDuplicates.collectAsState()
    val progress by viewModel.dedupProgress.collectAsState()
    val sensitivity by viewModel.dedupSensitivity.collectAsState()
    val colors = VaultTheme.colors

    // Default selection: pre-select non-recommended copies so user can review & adjust safely
    var selectedForClean by remember(groups) {
        mutableStateOf(
            groups.flatMap { g -> g.candidates.filter { !it.isRecommendedKeep }.map { it.item.key } }.toSet()
        )
    }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var groupPendingCompare by remember { mutableStateOf<SimilarMediaGroup?>(null) }

    LaunchedEffect(Unit) {
        if (groups.isEmpty() && !isScanning) {
            viewModel.scanDuplicates()
        }
    }

    val selectedItems = remember(groups, selectedForClean) {
        groups.flatMap { it.candidates }.map { it.item }.filter { it.key in selectedForClean }.distinctBy { it.key }
    }
    val selectedBytes = remember(selectedItems) { selectedItems.sumOf { it.sizeBytes } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("智能相似去重", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "5 帧感知哈希（dHash）识别同片不同分辨率与裁剪副本",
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
                    IconButton(onClick = { viewModel.scanDuplicates() }, enabled = !isScanning) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "重新扫描")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            if (selectedItems.isNotEmpty() && !isScanning) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "已选 ${selectedItems.size} 项冗余副本",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "预计释放 ${formatFileSize(selectedBytes)}（加密项先入 30 天回收站）",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                        Button(
                            onClick = { showConfirmDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.warning),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("清理选中", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(DedupSensitivity.entries) { mode ->
                    FilterChip(
                        selected = sensitivity == mode,
                        onClick = { viewModel.setDedupSensitivity(mode) },
                        label = { Text(mode.label, fontSize = 12.sp) },
                    )
                }
            }

            if (isScanning) {
                val (done, total) = progress
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            Icons.Rounded.Compare,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "正在离线提取视觉指纹 ($done / $total)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LinearProgressIndicator(
                            progress = { if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f },
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                        Text(
                            text = "全程在内存中完成抽帧与 64-bit dHash 计算，零明文写入磁盘",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            } else if (groups.isEmpty()) {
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
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = colors.success,
                            modifier = Modifier.size(48.dp),
                        )
                        Text("未发现相似或重复媒体", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "当前敏感度（${sensitivity.label}）下影库非常整洁。如需检测裁剪或加水印版本，可切换「宽松」档位重新扫描。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecurityNoticeBanner(
                                text = "已发现 ${groups.size} 组相似媒体。系统优先推荐保留「已加密、分辨率更高、码率更佳」的版本，绝不自动删除，请核对后清理。",
                                isWarning = false,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        selectedForClean = groups
                                            .flatMap { g -> g.candidates.filter { !it.isRecommendedKeep }.map { it.item.key } }
                                            .toSet()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("全选建议清理项", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { selectedForClean = emptySet() },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("取消全部勾选", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    items(groups, key = { it.groupId }) { group ->
                        DuplicateGroupCard(
                            group = group,
                            selectedKeys = selectedForClean,
                            imageLoader = imageLoader,
                            thumbFileFor = thumbFileFor,
                            onToggleSelect = { key ->
                                selectedForClean = if (key in selectedForClean) {
                                    selectedForClean - key
                                } else {
                                    selectedForClean + key
                                }
                            },
                            onPreviewItem = onOpenItem,
                            onSideBySideCompare = { groupPendingCompare = group },
                        )
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        DestructiveConfirmDialog(
            title = "清理选中的 ${selectedItems.size} 项相似副本？",
            message = "预计释放 ${formatFileSize(selectedBytes)} 空间。\n\n• 加密保险箱文件将先移入「30 天加密回收站」，随时可无损还原\n• 未加密本地下载目录文件将从磁盘移除",
            confirmLabel = "确认清理",
            onConfirm = {
                showConfirmDialog = false
                viewModel.moveUnifiedItemsToTrash(selectedItems, permanentVaultDelete = false)
                selectedForClean = emptySet()
                viewModel.scanDuplicates()
            },
            onDismiss = { showConfirmDialog = false },
        )
    }

    val compareGroup = groupPendingCompare
    if (compareGroup != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { groupPendingCompare = null },
            sheetState = sheetState,
            containerColor = colors.cardSurface,
            contentColor = colors.textPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("并排画质与参数对比", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "平均汉明距离 ${String.format(Locale.US, "%.1f", compareGroup.averageDistance)} · 点击封面可进入播放器核验画面",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    compareGroup.candidates.take(2).forEach { cand ->
                        val item = cand.item
                        val model: Any? = remember(item.key, item.vaultEntity?.thumbVersion) {
                            val v = item.vaultEntity
                            val s = item.sealFile
                            when {
                                v != null -> {
                                    val tf = thumbFileFor(v.id)
                                    if (tf.exists()) VaultEncryptedImage(tf, versionKey = v.thumbVersion.toLong() * 31L + tf.lastModified()) else null
                                }
                                s != null -> LocalVideoThumbnail(s.file, s.lastModified)
                                else -> null
                            }
                        }
                        val isMarkedClean = item.key in selectedForClean
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.cardInnerSurface,
                            border = BorderStroke(
                                1.5.dp,
                                if (cand.isRecommendedKeep) colors.success else colors.cardBorder,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.thumbnailPlaceholder)
                                        .clickable {
                                            groupPendingCompare = null
                                            onOpenItem(item)
                                        },
                                ) {
                                    if (model != null) {
                                        AsyncImage(
                                            model = model,
                                            imageLoader = imageLoader,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Text(
                                    text = if (cand.isRecommendedKeep) "★ 推荐保留" else "相似副本",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (cand.isRecommendedKeep) colors.success else colors.warning,
                                )
                                Text(
                                    text = item.title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        if (cand.width > 0 && cand.height > 0) append("${cand.width}×${cand.height}\n")
                                        append("体积：${formatFileSize(item.sizeBytes)}\n")
                                        val mbps = estimateBitrateMbps(item.sizeBytes, item.durationMs)
                                        if (mbps != null) append("码率：${String.format(Locale.US, "%.1f", mbps)} Mbps\n")
                                        append("来源：${if (item.isEncryptedVault) "加密保险箱" else "本地明文"}")
                                    },
                                    fontSize = 11.sp,
                                    color = colors.textSecondary,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedForClean = if (isMarkedClean) {
                                                selectedForClean - item.key
                                            } else {
                                                selectedForClean + item.key
                                            }
                                        },
                                ) {
                                    Checkbox(
                                        checked = isMarkedClean,
                                        onCheckedChange = {
                                            selectedForClean = if (isMarkedClean) {
                                                selectedForClean - item.key
                                            } else {
                                                selectedForClean + item.key
                                            }
                                        },
                                    )
                                    Text(if (isMarkedClean) "勾选清理" else "保留此版", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun DuplicateGroupCard(
    group: SimilarMediaGroup,
    selectedKeys: Set<String>,
    imageLoader: ImageLoader,
    thumbFileFor: (String) -> File,
    onToggleSelect: (String) -> Unit,
    onPreviewItem: (UnifiedLibraryItem) -> Unit,
    onSideBySideCompare: () -> Unit = {},
) {
    val colors = VaultTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "相似组（${group.candidates.size} 个版本）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "可省 ${formatFileSize(group.reclaimableBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.warning,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(
                        onClick = onSideBySideCompare,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text("并排对比", fontSize = 12.sp)
                    }
                }
            }

            group.candidates.forEach { candidate ->
                DuplicateCandidateRow(
                    candidate = candidate,
                    checked = candidate.item.key in selectedKeys,
                    imageLoader = imageLoader,
                    thumbFileFor = thumbFileFor,
                    onToggle = { onToggleSelect(candidate.item.key) },
                    onPreview = { onPreviewItem(candidate.item) },
                )
            }
        }
    }
}

@Composable
private fun DuplicateCandidateRow(
    candidate: SimilarMediaCandidate,
    checked: Boolean,
    imageLoader: ImageLoader,
    thumbFileFor: (String) -> File,
    onToggle: () -> Unit,
    onPreview: () -> Unit,
) {
    val colors = VaultTheme.colors
    val item = candidate.item
    val model: Any? = remember(item.key, item.vaultEntity?.thumbVersion) {
        val v = item.vaultEntity
        val s = item.sealFile
        when {
            v != null -> {
                val tf = thumbFileFor(v.id)
                if (tf.exists()) VaultEncryptedImage(tf, versionKey = v.thumbVersion.toLong() * 31L + tf.lastModified()) else null
            }
            s != null -> LocalVideoThumbnail(s.file, s.lastModified)
            else -> null
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (candidate.isRecommendedKeep) {
            colors.success.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            1.dp,
            if (candidate.isRecommendedKeep) colors.success.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onPreview)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.thumbnailPlaceholder),
            ) {
                if (model != null) {
                    AsyncImage(
                        model = model,
                        imageLoader = imageLoader,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val specs = buildList {
                    if (candidate.width > 0 && candidate.height > 0) add("${candidate.width}×${candidate.height}")
                    val mbps = estimateBitrateMbps(item.sizeBytes, item.durationMs)
                    if (mbps != null) add("${String.format(Locale.US, "%.1f", mbps)} Mbps")
                    if (item.durationMs > 0L) add(formatDuration(item.durationMs))
                    add(formatFileSize(item.sizeBytes))
                }.joinToString(" · ")
                Text(specs, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Text(
                    text = if (candidate.isRecommendedKeep) "★ 推荐保留 · ${candidate.recommendationReason}" else candidate.recommendationReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (candidate.isRecommendedKeep) colors.success else colors.warning,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
        }
    }
}

private fun estimateBitrateMbps(sizeBytes: Long, durationMs: Long): Float? {
    if (sizeBytes <= 0L || durationMs < 1_000L) return null
    val bits = sizeBytes.toDouble() * 8.0
    val seconds = durationMs.toDouble() / 1000.0
    return (bits / seconds / 1_000_000.0).toFloat()
}
