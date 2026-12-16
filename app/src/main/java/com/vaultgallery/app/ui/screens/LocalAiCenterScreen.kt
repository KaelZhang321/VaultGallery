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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
                                onClick = { viewModel.startLocalAiIndexing(ignoreChargingConstraint = true) },
                                enabled = !progress.isIndexing && totalCount > 0,
                                modifier = Modifier.weight(1.4f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (progress.isIndexing) "正在分析..." else "立即增量索引", fontSize = 13.sp)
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
                                "✨ 智能场景合集（点击直达搜索）",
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
                                        modifier = Modifier.clickable { onOpenSearchWithTag(tag) },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(Icons.Rounded.Search, null, tint = colors.accent, modifier = Modifier.size(14.dp))
                                            Text("$tag · $count", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Suggested Smart Tags Queue (User retains full control: Accept or Dismiss)
            item {
                Text(
                    text = "待确认的 AI 建议标签（${suggestedTags.size}）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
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
                items(suggestedTags.take(40), key = { "${it.mediaKey}:${it.tag}" }) { tagEntity ->
                    val mediaTitle = itemByKey[tagEntity.mediaKey]?.title ?: tagEntity.mediaKey
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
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
}
