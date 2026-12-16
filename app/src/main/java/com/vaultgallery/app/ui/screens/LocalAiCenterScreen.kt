package com.vaultgallery.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.vaultgallery.app.ai.AiModelPackStatus
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.ui.VaultViewModel
import com.vaultgallery.app.ui.theme.DestructiveConfirmDialog
import com.vaultgallery.app.ui.theme.SecurityNoticeBanner
import com.vaultgallery.app.ui.theme.VaultTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LocalAiCenterScreen(
    viewModel: VaultViewModel,
    onBack: () -> Unit,
    onOpenSearchWithTag: (String) -> Unit,
    onOpenTagInFeed: (String) -> Unit = {},
) {
    val allItems by viewModel.allUnifiedLibraryItems.collectAsState()
    val indexedCount by viewModel.aiIndexedCount.collectAsState()
    val progress by viewModel.aiIndexProgress.collectAsState()
    val modelState by viewModel.aiModelPackState.collectAsState()
    val suggestedTags by viewModel.aiSuggestedTags.collectAsState()
    val activeTags by viewModel.aiActiveTags.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val vaultMode by viewModel.vaultMode.collectAsState()
    val colors = VaultTheme.colors

    var showClearConfirm by remember { mutableStateOf(false) }
    var showUninstallModelConfirm by remember { mutableStateOf(false) }
    var customTagDraft by remember { mutableStateOf("") }
    var multiSelectTagsMode by remember { mutableStateOf(false) }
    var selectedTagKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var minConfidenceFilter by remember { mutableFloatStateOf(0f) }

    val filteredSuggestedTags = remember(suggestedTags, minConfidenceFilter) {
        if (minConfidenceFilter <= 0f) suggestedTags
        else suggestedTags.filter { it.confidence >= minConfidenceFilter }
    }
    val suggestedTagGroups = remember(filteredSuggestedTags) {
        filteredSuggestedTags.groupBy { it.tag }
            .entries
            .sortedByDescending { it.value.size }
            .take(8)
    }
    val displayedSuggestedTags = remember(filteredSuggestedTags) { filteredSuggestedTags.take(40) }
    val selectedTagEntities = remember(filteredSuggestedTags, selectedTagKeys) {
        filteredSuggestedTags.filter { "${it.mediaKey}:${it.tag}" in selectedTagKeys }
    }

    val itemByKey = remember(allItems) { allItems.associateBy { it.key } }
    val totalCount = allItems.size
    val smartCollections = remember(activeTags) {
        activeTags.groupBy { it.tag }
            .entries
            .map { it.key to it.value.size }
            .sortedByDescending { it.second }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("本地 AI 智能中心", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "100% 离线视觉特征引擎 · 语义搜片 · 智能标签",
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
                        text = "当前处于伪装空间，本地 AI 索引与智能标签仅在主保险箱模式下可用，严格隔离隐私数据。",
                        isWarning = true,
                    )
                }
                return@LazyColumn
            }

            // 1. Privacy & Engine Status Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.28f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = colors.accent, modifier = Modifier.size(24.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "离线视觉特征与语义引擎",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = modelState.versionLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.success,
                                )
                            }
                            Icon(Icons.Rounded.Shield, null, tint = colors.success, modifier = Modifier.size(20.dp))
                        }

                        SecurityNoticeBanner(
                            text = "所有关键帧抽取、SQ8 向量编码与标签分析均在手机内存离线完成，绝不向任何第三方 AI 服务器上传画面、缩略图或文件名。",
                            isWarning = false,
                        )

                        // Index progress
                        val ratio = if (totalCount > 0) (indexedCount.toFloat() / totalCount).coerceIn(0f, 1f) else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "离线向量索引覆盖：$indexedCount / $totalCount 项",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${(ratio * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent,
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    if (progress.isIndexing && progress.total > 0) {
                                        (progress.current.toFloat() / progress.total).coerceIn(0f, 1f)
                                    } else ratio
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = colors.accent,
                            )
                            if (progress.statusText.isNotBlank()) {
                                Text(
                                    text = progress.statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (progress.pausedReason != null) colors.warning else colors.textSecondary,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("后台建索引电量保护", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("开启后仅在充电状态自动跑后台索引（手动点击不受限）", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                            Switch(
                                checked = settings.aiIndexOnlyCharging,
                                onCheckedChange = { viewModel.setAiIndexOnlyCharging(it) },
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    viewModel.startLocalAiIndexing(
                                        ignoreChargingConstraint = true,
                                        forceRebuildForUpgrade = modelState.status == AiModelPackStatus.READY,
                                    )
                                },
                                enabled = !progress.isIndexing && totalCount > 0,
                                modifier = Modifier.weight(1.4f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    when {
                                        progress.isIndexing -> "正在分析..."
                                        modelState.status == AiModelPackStatus.READY -> "升级/重建深度索引"
                                        else -> "立即增量索引"
                                    },
                                    fontSize = 13.sp,
                                )
                            }
                            OutlinedButton(
                                onClick = { showClearConfirm = true },
                                enabled = !progress.isIndexing && indexedCount > 0,
                                modifier = Modifier.weight(0.9f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("清空索引", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // 1.5 On-Demand SigLIP 2 Multilingual Neural Model Pack Card (Zero APK Bloat)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (modelState.status == AiModelPackStatus.READY) colors.success.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (modelState.status == AiModelPackStatus.READY) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.CloudDownload
                                },
                                contentDescription = null,
                                tint = if (modelState.status == AiModelPackStatus.READY) colors.success else colors.accent,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SigLIP 2 多语言深度视觉模型包（按需下载）",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "支持任意中英文自然语言搜片（如“白色猫咪/舞台吉他”）· 约 ${formatFileSize(modelState.totalBytes)} · SHA-256 校验",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                        }

                        if (modelState.status != AiModelPackStatus.READY) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = settings.aiModelMirror != "HUGGINGFACE",
                                    onClick = { viewModel.setAiModelMirror("HF_MIRROR") },
                                    label = { Text("国内镜像 (hf-mirror)", fontSize = 11.sp) },
                                )
                                FilterChip(
                                    selected = settings.aiModelMirror == "HUGGINGFACE",
                                    onClick = { viewModel.setAiModelMirror("HUGGINGFACE") },
                                    label = { Text("HuggingFace 官方", fontSize = 11.sp) },
                                )
                            }
                        }

                        if (modelState.status == AiModelPackStatus.DOWNLOADING) {
                            LinearProgressIndicator(
                                progress = { modelState.progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = colors.accent,
                            )
                            Text(
                                text = "${modelState.versionLabel} (${formatFileSize(modelState.downloadedBytes)} / ${formatFileSize(modelState.totalBytes)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                            )
                            OutlinedButton(
                                onClick = { viewModel.cancelAiModelDownload() },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("暂停/取消下载（支持断点续传）", fontSize = 12.sp)
                            }
                        } else if (modelState.status == AiModelPackStatus.READY) {
                            Text(
                                text = "✓ 已完成 SHA-256 完整性校验 · 占用 ${formatFileSize(modelState.downloadedBytes)} · 全程离线推理",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.success,
                            )
                            OutlinedButton(
                                onClick = { showUninstallModelConfirm = true },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = colors.danger, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("卸载模型包释放空间", color = colors.danger, fontSize = 12.sp)
                            }
                        } else {
                            if (!modelState.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = "上次下载异常：${modelState.errorMessage}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.danger,
                                )
                            }
                            Button(
                                onClick = { viewModel.downloadAiModelPack() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (modelState.downloadedBytes > 0L) "继续下载 SigLIP 2 模型包" else "一键下载 SigLIP 2 深度模型包",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // 1.8 User Custom Smart Tag Dictionary Card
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
                        Text(
                            "自定义 AI 关注标签词典",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "添加您关心的主题词（如“演唱会/海边/猫/二次元/滑雪”），深度索引时将自动匹配并生成候选标签。",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = customTagDraft,
                                onValueChange = { customTagDraft = it },
                                placeholder = { Text("输入中/英文标签词...", fontSize = 13.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (customTagDraft.isNotBlank()) {
                                        viewModel.addCustomAiTag(customTagDraft)
                                        customTagDraft = ""
                                    }
                                },
                                enabled = customTagDraft.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Text("添加", fontSize = 12.sp)
                            }
                        }
                        if (settings.customAiTags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                settings.customAiTags.forEach { ct ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = colors.cardInnerSurface,
                                        border = BorderStroke(1.dp, colors.cardBorder),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text("#$ct", fontSize = 12.sp)
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "删除自定义标签",
                                                modifier = Modifier
                                                    .size(15.dp)
                                                    .clickable { viewModel.removeCustomAiTag(ct) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Smart Auto-Collections
            if (smartCollections.isNotEmpty()) {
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
                            Text(
                                "✨ 智能场景合集（点名称搜片 · 点播放进沉浸刷）",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                smartCollections.forEach { (tag, count) ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.accent.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.3f)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.clickable { onOpenSearchWithTag(tag) },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(Icons.Rounded.Search, null, tint = colors.accent, modifier = Modifier.size(14.dp))
                                                Text("$tag · $count", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = colors.accent.copy(alpha = 0.22f),
                                                modifier = Modifier.clickable { onOpenTagInFeed(tag) },
                                            ) {
                                                Icon(
                                                    Icons.Rounded.PlayArrow,
                                                    contentDescription = "沉浸刷 #$tag",
                                                    tint = colors.accent,
                                                    modifier = Modifier.padding(3.dp).size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Suggested Smart Tags Queue (User retains full control: Single or Batch Accept/Dismiss)
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (minConfidenceFilter > 0f) {
                                "待确认的 AI 建议标签（${filteredSuggestedTags.size}/${suggestedTags.size}）"
                            } else {
                                "待确认的 AI 建议标签（${suggestedTags.size}）"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        if (suggestedTags.isNotEmpty() && multiSelectTagsMode) {
                            TextButton(
                                onClick = {
                                    multiSelectTagsMode = false
                                    selectedTagKeys = emptySet()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text("完成", fontSize = 12.sp)
                            }
                        }
                    }

                    if (suggestedTags.isNotEmpty()) {
                        // Confidence threshold filter pills
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(0f to "全部", 0.65f to "≥65%", 0.80f to "≥80% 高置信").forEach { (th, label) ->
                                FilterChip(
                                    selected = minConfidenceFilter == th,
                                    onClick = {
                                        minConfidenceFilter = th
                                        selectedTagKeys = emptySet()
                                    },
                                    label = { Text(label, fontSize = 11.sp) },
                                )
                            }
                        }

                        // Per-tag group quick-accept chips
                        if (suggestedTagGroups.size > 1 && !multiSelectTagsMode) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                suggestedTagGroups.forEach { (tagName, groupList) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = colors.success.copy(alpha = 0.10f),
                                        border = BorderStroke(1.dp, colors.success.copy(alpha = 0.30f)),
                                        modifier = Modifier.clickable { viewModel.acceptAiTagsBatch(groupList) },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(Icons.Rounded.DoneAll, null, tint = colors.success, modifier = Modifier.size(13.dp))
                                            Text("采纳全部 #$tagName (${groupList.size})", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }

                        if (!multiSelectTagsMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = { viewModel.acceptAiTagsBatch(filteredSuggestedTags) },
                                    enabled = filteredSuggestedTags.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1.2f),
                                ) {
                                    Icon(Icons.Rounded.DoneAll, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("全部同意（${filteredSuggestedTags.size}）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        multiSelectTagsMode = true
                                        selectedTagKeys = emptySet()
                                    },
                                    enabled = filteredSuggestedTags.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(0.8f),
                                ) {
                                    Icon(Icons.Rounded.Checklist, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("批量勾选", fontSize = 12.sp)
                                }
                            }
                        } else {
                            val allDisplayedSelected = displayedSuggestedTags.isNotEmpty() &&
                                displayedSuggestedTags.all { "${it.mediaKey}:${it.tag}" in selectedTagKeys }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        selectedTagKeys = if (allDisplayedSelected) {
                                            emptySet()
                                        } else {
                                            displayedSuggestedTags.map { "${it.mediaKey}:${it.tag}" }.toSet()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Text(if (allDisplayedSelected) "取消全选" else "全选当前", fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        viewModel.acceptAiTagsBatch(selectedTagEntities)
                                        selectedTagKeys = emptySet()
                                        multiSelectTagsMode = false
                                    },
                                    enabled = selectedTagEntities.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.DoneAll, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("同意已选（${selectedTagEntities.size}）", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.dismissAiTagsBatch(selectedTagEntities)
                                        selectedTagKeys = emptySet()
                                        multiSelectTagsMode = false
                                    },
                                    enabled = selectedTagEntities.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Text("忽略", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            if (suggestedTags.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Text(
                            text = if (indexedCount == 0) {
                                "点击上方「立即增量索引」，本地 AI 将自动分析视频画面并生成候选标签与语义帧索引。"
                            } else {
                                "暂无待审核的新建议标签。可在「全局搜索」直接输入“海边 / 夜景 / 夕阳 / 霓虹 / 竖屏 / 4K”体验离线语义搜片！"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(displayedSuggestedTags, key = { "${it.mediaKey}:${it.tag}" }) { tagEntity ->
                    val tagKey = "${tagEntity.mediaKey}:${tagEntity.tag}"
                    val isSelected = tagKey in selectedTagKeys
                    val mediaTitle = itemByKey[tagEntity.mediaKey]?.title ?: tagEntity.mediaKey
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (multiSelectTagsMode) {
                                    Modifier.clickable {
                                        selectedTagKeys = if (isSelected) selectedTagKeys - tagKey else selectedTagKeys + tagKey
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (multiSelectTagsMode && isSelected) colors.accent else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (multiSelectTagsMode) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selectedTagKeys = if (checked) selectedTagKeys + tagKey else selectedTagKeys - tagKey
                                    },
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = mediaTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "✨ 建议标签：#${tagEntity.tag}（置信度 ${(tagEntity.confidence * 100).roundToInt()}%）",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent,
                                )
                            }
                            if (!multiSelectTagsMode) {
                                IconButton(onClick = { viewModel.acceptAiTag(tagEntity) }) {
                                    Icon(Icons.Rounded.Check, contentDescription = "采纳标签", tint = colors.success)
                                }
                                IconButton(onClick = { viewModel.dismissAiTag(tagEntity) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "忽略标签", tint = colors.textSecondary)
                                }
                            }
                        }
                    }
                }
                if (filteredSuggestedTags.size > displayedSuggestedTags.size) {
                    item {
                        Text(
                            text = "还有 ${filteredSuggestedTags.size - displayedSuggestedTags.size} 条待确认建议，点击上方「全部同意」可一次性采纳全部 ${filteredSuggestedTags.size} 条。",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showClearConfirm) {
        DestructiveConfirmDialog(
            title = "清空本地 AI 向量与建议标签？",
            message = "将清除已生成的 $indexedCount 项离线帧向量与待确认标签。\n\n不会影响任何视频文件或您已手动采纳的正式 #标签，可随时重新索引。",
            confirmLabel = "确认清空",
            onConfirm = {
                showClearConfirm = false
                viewModel.clearAiIndex()
            },
            onDismiss = { showClearConfirm = false },
        )
    }

    if (showUninstallModelConfirm) {
        DestructiveConfirmDialog(
            title = "卸载 SigLIP 2 模型包？",
            message = "将删除本地离线模型文件并释放约 ${formatFileSize(modelState.downloadedBytes)} 存储空间。\n\n卸载后仍可继续使用内置轻量视觉特征引擎，随时可重新下载。",
            confirmLabel = "确认卸载",
            onConfirm = {
                showUninstallModelConfirm = false
                viewModel.removeAiModelPack()
            },
            onDismiss = { showUninstallModelConfirm = false },
        )
    }
}
