package com.vaultgallery.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.media.VideoCompressPreset
import com.vaultgallery.app.ui.UnifiedLibraryItem
import com.vaultgallery.app.ui.VaultViewModel
import com.vaultgallery.app.ui.theme.VaultTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoToolboxSheet(
    item: UnifiedLibraryItem,
    viewModel: VaultViewModel,
    initialStartMs: Long = 0L,
    initialEndMs: Long = -1L,
    onDismiss: () -> Unit,
) {
    val colors = VaultTheme.colors
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val totalDurMs = item.durationMs.coerceAtLeast(1_000L)
    var activeTab by remember { mutableIntStateOf(0) } // 0=Trim, 1=Compress, 2=Audio
    var trimRange by remember(item.key, initialStartMs, initialEndMs) {
        val startFrac = (initialStartMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 0.95f)
        val endFrac = if (initialEndMs > initialStartMs) {
            (initialEndMs.toFloat() / totalDurMs.toFloat()).coerceIn(startFrac + 0.02f, 1f)
        } else 1f
        mutableStateOf(startFrac..endFrac)
    }
    var selectedPreset by remember { mutableStateOf(VideoCompressPreset.BALANCED_1080_H265) }
    var trashOriginalAfterCompress by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        sheetState = sheetState,
        containerColor = colors.cardSurface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "FFmpeg 本地视频工作台（离线零明文）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${item.title} · ${formatFileSize(item.sizeBytes)} · ${formatDuration(item.durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { if (!isProcessing) activeTab = 0 },
                    leadingIcon = { Icon(Icons.Rounded.ContentCut, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("无损裁剪", fontSize = 12.sp) },
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { if (!isProcessing) activeTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.Compress, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("瘦身压制", fontSize = 12.sp) },
                )
                FilterChip(
                    selected = activeTab == 2,
                    onClick = { if (!isProcessing) activeTab = 2 },
                    leadingIcon = { Icon(Icons.Rounded.Audiotrack, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("提取音频", fontSize = 12.sp) },
                )
            }

            when (activeTab) {
                0 -> {
                    val startMs = (trimRange.start * totalDurMs).toLong()
                    val endMs = (trimRange.endInclusive * totalDurMs).toLong().coerceAtLeast(startMs + 500L)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.cardInnerSurface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("起点 ${formatDuration(startMs)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
                                Text("片段时长 ${formatDuration(endMs - startMs)}", fontSize = 12.sp, color = colors.textSecondary)
                                Text("终点 ${formatDuration(endMs)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
                            }
                            RangeSlider(
                                value = trimRange,
                                onValueChange = { if (!isProcessing) trimRange = it },
                                valueRange = 0f..1f,
                                enabled = !isProcessing && item.durationMs > 1_000L,
                            )
                            Text(
                                text = "采用 FFmpeg `-c copy` 关键帧无损流拷贝，画质零损失、秒级完成并直接加密另存为新视频。",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    Button(
                        enabled = !isProcessing && item.durationMs > 1_000L,
                        onClick = {
                            isProcessing = true
                            errorText = null
                            progress = 0f
                            statusText = "准备无损裁剪..."
                            scope.launch {
                                val res = viewModel.runFfmpegTrimToVault(
                                    item = item,
                                    startMs = startMs,
                                    endMs = endMs,
                                ) { p, msg ->
                                    progress = p
                                    statusText = msg
                                }
                                isProcessing = false
                                res.onSuccess { onDismiss() }
                                    .onFailure { errorText = it.localizedMessage ?: "裁剪失败" }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.ContentCut, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("无损裁剪并加密另存", fontWeight = FontWeight.SemiBold)
                    }
                }

                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoCompressPreset.entries.forEach { preset ->
                            val selected = selectedPreset == preset
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) colors.accent.copy(alpha = 0.14f) else colors.cardInnerSurface,
                                border = BorderStroke(1.dp, if (selected) colors.accent else colors.cardBorder),
                                onClick = { if (!isProcessing) selectedPreset = preset },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = preset.label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) colors.accent else colors.textPrimary,
                                    )
                                    Text(
                                        text = preset.detail,
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                        if (item.vaultEntity != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Checkbox(
                                    checked = trashOriginalAfterCompress,
                                    onCheckedChange = { if (!isProcessing) trashOriginalAfterCompress = it },
                                )
                                Text(
                                    text = "压制成功并加密入库后，将原大视频移入私密回收站（30天内可恢复）",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                        Button(
                            enabled = !isProcessing,
                            onClick = {
                                isProcessing = true
                                errorText = null
                                progress = 0f
                                statusText = "准备瘦身压制..."
                                scope.launch {
                                    val res = viewModel.runFfmpegCompressToVault(
                                        item = item,
                                        preset = selectedPreset,
                                        moveOriginalToTrash = trashOriginalAfterCompress,
                                    ) { p, msg ->
                                        progress = p
                                        statusText = msg
                                    }
                                    isProcessing = false
                                    res.onSuccess { onDismiss() }
                                        .onFailure { errorText = it.localizedMessage ?: "压制失败" }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Compress, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("开始瘦身压制并加密入库", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                2 -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.cardInnerSurface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "提取当前视频的 192 kbps 高清 M4A 音频流并保存到本地隐藏目录，适合播客、音乐现场与演讲音频收藏。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                    Button(
                        enabled = !isProcessing,
                        onClick = {
                            isProcessing = true
                            errorText = null
                            progress = 0f
                            statusText = "正在提取 M4A 音频..."
                            scope.launch {
                                val res = viewModel.runFfmpegExtractAudio(item = item) { p, msg ->
                                    progress = p
                                    statusText = msg
                                }
                                isProcessing = false
                                res.onSuccess { onDismiss() }
                                    .onFailure { errorText = it.localizedMessage ?: "音频提取失败" }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Audiotrack, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("一键提取 M4A 音频", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (isProcessing) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = colors.accent,
                    )
                    Text(statusText, fontSize = 11.sp, color = colors.accent)
                }
            }

            if (errorText != null) {
                Text(errorText!!, fontSize = 12.sp, color = colors.danger)
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
