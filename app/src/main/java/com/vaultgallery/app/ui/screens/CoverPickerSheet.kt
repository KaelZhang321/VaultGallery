package com.vaultgallery.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.data.VaultMediaEntity
import com.vaultgallery.app.data.VaultMediaRepository
import com.vaultgallery.app.media.VideoFrameCapturer
import com.vaultgallery.app.crypto.VaultSession
import com.vaultgallery.app.ui.theme.VaultTheme

/**
 * Zero-plaintext Visual Cover Frame Scrubber Sheet:
 * extracts 10 filmstrip frames directly in RAM from `.vlt`, supports ±0.5s fine-tuning,
 * slider scrubbing, picking a custom photo from gallery, or resetting to smart non-black cover.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverPickerSheet(
    item: VaultMediaEntity,
    repository: VaultMediaRepository,
    session: VaultSession,
    onApplyFrame: (positionMs: Long) -> Unit,
    onApplyGalleryUri: (Uri) -> Unit,
    onResetAutoCover: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VaultTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var filmstrip by remember(item.id) { mutableStateOf<List<Pair<Long, Bitmap>>>(emptyList()) }
    var isLoadingStrip by remember(item.id) { mutableStateOf(true) }
    var selectedPosMs by remember(item.id) {
        mutableLongStateOf((item.durationMs * 0.22).toLong().coerceAtLeast(0L))
    }
    var previewBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onApplyGalleryUri(uri)
            onDismiss()
        }
    }

    LaunchedEffect(item.id) {
        isLoadingStrip = true
        val frames = repository.extractCoverFilmstrip(item.id, count = 10)
        filmstrip = frames
        if (frames.isNotEmpty()) {
            selectedPosMs = frames[frames.size / 3].first
        }
        isLoadingStrip = false
    }

    LaunchedEffect(item.id, selectedPosMs) {
        val encFile = repository.getEncryptedMediaFile(item.id)
        if (encFile.exists()) {
            val fresh = VideoFrameCapturer.captureFromEncryptedFile(encFile, selectedPosMs, session)
            val old = previewBitmap
            previewBitmap = fresh
            if (old != null && old !== fresh && !old.isRecycled) {
                old.recycle()
            }
        }
    }

    DisposableEffect(item.id) {
        onDispose {
            filmstrip.forEach { (_, bmp) -> if (!bmp.isRecycled) bmp.recycle() }
            previewBitmap?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSurface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("调整视频加密封面", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "全程内存解密取帧，零明文落盘 · 当前 ${formatDuration(selectedPosMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                }
                TextButton(onClick = {
                    onResetAutoCover()
                    onDismiss()
                }) {
                    Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("智能优选", fontSize = 12.sp)
                }
            }

            // Large live frame preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = previewBitmap
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "封面预览",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                }
            }

            // Filmstrip selector
            if (isLoadingStrip) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("正在生成胶片候选帧...", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
            } else if (filmstrip.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(filmstrip) { _, (ts, bmp) ->
                        val isChosen = kotlin.math.abs(ts - selectedPosMs) < 1_500L
                        Box(
                            modifier = Modifier
                                .width(72.dp)
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = if (isChosen) 2.dp else 1.dp,
                                    color = if (isChosen) colors.accent else colors.cardBorder,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .clickable { selectedPosMs = ts },
                        ) {
                            if (!bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }

            // Fine-tune scrub slider + ±0.5s buttons
            if (item.durationMs > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardInnerSurface,
                        modifier = Modifier.clickable {
                            selectedPosMs = (selectedPosMs - 500L).coerceAtLeast(0L)
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.FastRewind, null, modifier = Modifier.size(14.dp))
                            Text("-0.5s", fontSize = 11.sp)
                        }
                    }
                    Slider(
                        value = (selectedPosMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac ->
                            selectedPosMs = (frac * item.durationMs).toLong()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardInnerSurface,
                        modifier = Modifier.clickable {
                            selectedPosMs = (selectedPosMs + 500L).coerceAtMost(item.durationMs)
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("+0.5s", fontSize = 11.sp)
                            Icon(Icons.Rounded.FastForward, null, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            // Action buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 11.dp),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("选图作封面", fontSize = 12.sp)
                }
                Button(
                    onClick = {
                        onApplyFrame(selectedPosMs)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 11.dp),
                ) {
                    Text("设为加密封面", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
