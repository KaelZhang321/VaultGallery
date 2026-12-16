package com.vaultgallery.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.vaultgallery.app.media.LocalVideoThumbnail
import com.vaultgallery.app.media.VaultEncryptedImage
import com.vaultgallery.app.ui.UnifiedVideoItem
import com.vaultgallery.app.ui.theme.ObsidianBackdrop
import com.vaultgallery.app.ui.theme.RoseDanger
import com.vaultgallery.app.ui.theme.VaultTheme
import java.io.File

/**
 * Distinct TikTok-profile-inspired Favorites Poster Wall (Tab 3):
 * - Atmospheric hero header with the latest liked video backdrop + dual Sequential/Random Play CTAs
 * - 3-column vertical 3:4 poster wall: tap any poster to jump directly into Tab 2 TikTok Feed at that video!
 * - Long-press any poster to open in full Pro Cinema Player or unlike.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FavoritesScreen(
    favorites: List<UnifiedVideoItem>,
    isLoaded: Boolean = true,
    imageLoader: ImageLoader,
    thumbFileFor: (String) -> File,
    onOpenSettings: () -> Unit,
    onPosterClickOpenInFeed: (UnifiedVideoItem) -> Unit,
    onOpenInCinemaPlayer: (UnifiedVideoItem) -> Unit,
    onToggleFavorite: (UnifiedVideoItem) -> Unit,
    onSetFavorite: (UnifiedVideoItem, Boolean) -> Unit = { item, _ -> onToggleFavorite(item) },
    onPlayAllInFeed: (shuffle: Boolean) -> Unit,
    onGoToFeed: () -> Unit,
    onLockClick: () -> Unit,
) {
    val colors = VaultTheme.colors
    var actionTarget by remember { mutableStateOf<UnifiedVideoItem?>(null) }
    val totalBytes = remember(favorites) { favorites.sumOf { it.sizeBytes } }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    ObsidianBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = colors.textPrimary,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 84.dp),
                )
            },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = colors.textPrimary,
                        actionIconContentColor = colors.textPrimary,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("我喜欢的", fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "进入设置",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                Text(
                                    text = if (!isLoaded) {
                                        "正在加载收藏..."
                                    } else {
                                        "${favorites.size} 个心动收藏 · 点击封面即刻沉浸连播"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = onLockClick) {
                            Icon(Icons.Default.Lock, contentDescription = "立即锁定")
                        }
                    },
                )
            },
        ) { innerPadding ->
            if (favorites.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .background(RoseDanger.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.FavoriteBorder,
                                contentDescription = null,
                                tint = RoseDanger,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "还没有心动收藏",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "在「沉浸刷」中双击画面或点击 ❤️，喜欢的视频就会在这里排成海报墙。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(onClick = onGoToFeed, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("去沉浸刷逛逛", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(
                        start = 6.dp,
                        end = 6.dp,
                        top = innerPadding.calculateTopPadding() + 4.dp,
                        bottom = 128.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    // Atmospheric Hero Banner (scrolls away cleanly with the poster wall)
                    item(key = "favorites_hero", span = { GridItemSpan(3) }) {
                        FavoritesHeroBanner(
                            leadVideo = favorites.first(),
                            count = favorites.size,
                            totalBytes = totalBytes,
                            imageLoader = imageLoader,
                            thumbFileFor = thumbFileFor,
                            onSequentialPlay = { onPlayAllInFeed(false) },
                            onRandomPlay = { onPlayAllInFeed(true) },
                        )
                    }

                    // 3-Column 3:4 Vertical TikTok-Style Poster Wall
                    items(favorites, key = { it.key }) { item ->
                        FavoritePosterTile(
                            item = item,
                            imageLoader = imageLoader,
                            thumbFileFor = thumbFileFor,
                            modifier = Modifier.combinedClickable(
                                onClick = { onPosterClickOpenInFeed(item) },
                                onLongClick = { actionTarget = item },
                            ),
                        )
                    }
                }
            }
        }
    }

    val target = actionTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = {
                Text(
                    text = target.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            actionTarget = null
                            onOpenInCinemaPlayer(target)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("在完整影院播放器中打开")
                    }
                    OutlinedButton(
                        onClick = {
                            val removed = target
                            actionTarget = null
                            onSetFavorite(removed, false)
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "已取消喜欢「${removed.title.take(18)}」",
                                    actionLabel = "撤销",
                                    duration = SnackbarDuration.Short,
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    onSetFavorite(removed, true)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.HeartBroken, contentDescription = null, tint = colors.danger, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("取消喜欢", color = colors.danger)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { actionTarget = null }) { Text("关闭") }
            },
        )
    }
}

@Composable
private fun FavoritesHeroBanner(
    leadVideo: UnifiedVideoItem,
    count: Int,
    totalBytes: Long,
    imageLoader: ImageLoader,
    thumbFileFor: (String) -> File,
    onSequentialPlay: () -> Unit,
    onRandomPlay: () -> Unit,
) {
    val colors = VaultTheme.colors
    val context = LocalContext.current
    var ambientGlowColor by remember(leadVideo.key) { mutableStateOf(RoseDanger) }
    val animatedGlow by animateColorAsState(targetValue = ambientGlowColor, label = "heroAmbientGlow")

    val coverRequest: ImageRequest? = remember(leadVideo.key, leadVideo.vaultEntity?.thumbVersion) {
        val vault = leadVideo.vaultEntity
        val seal = leadVideo.sealFile
        val data: Any? = when {
            vault != null -> {
                val tf = thumbFileFor(vault.id)
                if (tf.exists()) {
                    VaultEncryptedImage(
                        file = tf,
                        mimeType = "image/jpeg",
                        versionKey = vault.thumbVersion.toLong() * 31L + tf.lastModified(),
                    )
                } else null
            }
            seal != null -> LocalVideoThumbnail(file = seal.file, lastModified = seal.lastModified)
            else -> null
        }
        data?.let {
            ImageRequest.Builder(context)
                .data(it)
                .allowHardware(false)
                .build()
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, animatedGlow.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .height(140.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (coverRequest != null) {
                AsyncImage(
                    model = coverRequest,
                    imageLoader = imageLoader,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onSuccess = { state ->
                        val bmp = (state.result.drawable as? BitmapDrawable)?.bitmap
                        if (bmp != null && !bmp.isRecycled) {
                            ambientGlowColor = extractMutedAmbientColor(bmp)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Moody cinema scrim tinted subtly with RAM-extracted ambient cover hue
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                animatedGlow.copy(alpha = 0.30f),
                                Color(0xE80D1018),
                            )
                        )
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(RoseDanger.copy(alpha = 0.24f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = RoseDanger, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "心动合集 · $count 部视频",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "总大小 ${formatFileSize(totalBytes)} · 长按任意海报可进影院或取消喜欢",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onSequentialPlay,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseDanger, contentColor = Color.White),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("顺序连播", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onRandomPlay,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Shuffle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("随机连播", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoritePosterTile(
    item: UnifiedVideoItem,
    imageLoader: ImageLoader,
    thumbFileFor: (String) -> File,
    modifier: Modifier = Modifier,
) {
    val colors = VaultTheme.colors
    val model: Any? = remember(item.key) {
        val vault = item.vaultEntity
        val seal = item.sealFile
        when {
            vault != null -> {
                val tf = thumbFileFor(vault.id)
                if (tf.exists()) VaultEncryptedImage(tf, "image/jpeg") else null
            }
            seal != null -> LocalVideoThumbnail(file = seal.file, lastModified = seal.lastModified)
            else -> null
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(10.dp))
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
        // Bottom gradient scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)))
                ),
        )
        // Top-right encrypted badge
        if (item.isEncryptedVault) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .padding(3.dp),
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
            }
        }
        // Bottom-left play icon + duration/size
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = if (item.durationMs > 0L) formatDuration(item.durationMs) else formatFileSize(item.sizeBytes),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

/**
 * Extracts a soft, cinema-grade muted ambient accent color directly from an in-memory Bitmap
 * (saturation clamped <= 35%, value clamped <= 55%) with zero disk writes.
 */
private fun extractMutedAmbientColor(bitmap: Bitmap): Color {
    if (bitmap.isRecycled) return RoseDanger
    val needsCopy = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE
    val safeBitmap = if (needsCopy) {
        runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return RoseDanger
    } else {
        bitmap
    }
    return try {
        val w = safeBitmap.width
        val h = safeBitmap.height
        if (w <= 4 || h <= 4) return RoseDanger
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0
        val stepX = (w / 12).coerceAtLeast(1)
        val stepY = (h / 12).coerceAtLeast(1)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = safeBitmap.getPixel(x, y)
                rSum += (px shr 16) and 0xFF
                gSum += (px shr 8) and 0xFF
                bSum += px and 0xFF
                count++
                x += stepX
            }
            y += stepY
        }
        if (count == 0) return RoseDanger
        val hsv = FloatArray(3)
        AndroidColor.RGBToHSV((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt(), hsv)
        hsv[1] = hsv[1].coerceIn(0.18f, 0.35f)
        hsv[2] = hsv[2].coerceIn(0.28f, 0.52f)
        Color(AndroidColor.HSVToColor(hsv))
    } catch (_: Throwable) {
        RoseDanger
    } finally {
        if (safeBitmap !== bitmap && !safeBitmap.isRecycled) {
            safeBitmap.recycle()
        }
    }
}
