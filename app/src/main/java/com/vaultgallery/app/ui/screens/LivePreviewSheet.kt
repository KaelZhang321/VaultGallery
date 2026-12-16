package com.vaultgallery.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.AppContainer
import com.vaultgallery.app.media.VideoSpritePreviewManager
import com.vaultgallery.app.ui.UnifiedLibraryItem
import com.vaultgallery.app.ui.theme.VaultTheme
import kotlinx.coroutines.delay

/**
 * Zero-plaintext Silent Dynamic Preview Sheet:
 * cycles sampled frames directly in RAM (encrypted sprite cache or local file)
 * so users can inspect video contents without launching full-screen playback or waking audio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LivePreviewSheet(
    item: UnifiedLibraryItem,
    container: AppContainer,
    onPlayNow: () -> Unit,
    onEditCover: (() -> Unit)?,
    onFindSimilar: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VaultTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var frames by remember(item.key) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember(item.key) { mutableStateOf(true) }
    var frameIndex by remember(item.key) { mutableIntStateOf(0) }

    LaunchedEffect(item.key) {
        isLoading = true
        val vault = item.vaultEntity
        val seal = item.sealFile
        frames = when {
            vault != null -> {
                val enc = container.repository.getEncryptedMediaFile(vault.id)
                if (enc.exists()) {
                    VideoSpritePreviewManager.loadOrGenerateForEncryptedVideo(
                        encryptedVideoFile = enc,
                        spriteFile = container.repository.getEncryptedSpriteFile(vault.id),
                        session = container.session,
                    )
                } else emptyList()
            }
            seal != null && seal.file.exists() -> {
                VideoSpritePreviewManager.generateForPlainVideo(seal.file)
            }
            else -> emptyList()
        }
        isLoading = false
    }

    LaunchedEffect(frames) {
        if (frames.size > 1) {
            while (true) {
                delay(450L)
                frameIndex = (frameIndex + 1) % frames.size
            }
        }
    }

    DisposableEffect(item.key) {
        onDispose {
            frames.forEach { if (!it.isRecycled) it.recycle() }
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
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                val curBmp = frames.getOrNull(frameIndex)
                when {
                    isLoading -> CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                    curBmp != null && !curBmp.isRecycled -> {
                        Image(
                            bitmap = curBmp.asImageBitmap(),
                            contentDescription = "静默动态预览",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.62f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp),
                        ) {
                            Text(
                                text = "静默预览 ${frameIndex + 1}/${frames.size}",
                                color = Color.White,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (frameIndex + 1).toFloat() / frames.size.coerceAtLeast(1).toFloat() },
                            color = colors.accent,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(),
                        )
                    }
                    else -> {
                        Text(
                            text = "仅云端或无本地帧可预览，请直接点击播放",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onPlayNow()
                    },
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("立即播放", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                if (onEditCover != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onEditCover()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 10.dp),
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("换封面", fontSize = 12.sp)
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onFindSimilar()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("找相似", fontSize = 12.sp)
                }
            }
        }
    }
}
