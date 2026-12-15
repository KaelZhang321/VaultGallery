package com.vaultgallery.app.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.vaultgallery.app.AppContainer
import com.vaultgallery.app.R
import com.vaultgallery.app.data.SealMediaFile
import com.vaultgallery.app.data.SealScanResult
import com.vaultgallery.app.data.VaultSettingsState
import com.vaultgallery.app.media.LocalVideoThumbnail
import com.vaultgallery.app.media.VaultEncryptedDataSource
import com.vaultgallery.app.media.VaultEncryptedImage
import com.vaultgallery.app.media.VaultRemoteRangeDataSource
import com.vaultgallery.app.media.VideoSpritePreviewManager
import com.vaultgallery.app.ui.FeedSourceFilter
import com.vaultgallery.app.ui.UnifiedVideoItem
import com.vaultgallery.app.ui.player.VideoPlaybackSource
import com.vaultgallery.app.ui.theme.RoseDanger
import com.vaultgallery.app.ui.theme.SkyAccent
import com.vaultgallery.app.ui.theme.VaultTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

/**
 * Zero-flash TikTok-style fullscreen vertical swipe video feed (Tab 2).
 *
 * Performance & anti-flash architecture:
 * - Single shared reusable `ExoPlayer` hoisted at screen level (never recreated on swipe)
 * - Uses `TextureView` (RenderNode-composited, zero SurfaceView hole-punch black flash)
 * - Cover thumbnail stays visible underneath while `TextureView` fades in (`alpha 0 -> 1`, 110ms)
 *   strictly after `Player.Listener.onRenderedFirstFrame()` fires for the active video
 * - No redundant top menu: all controls live cleanly in the right-side rail + Tune BottomSheet
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TikTokFeedScreen(
    videos: List<UnifiedVideoItem>,
    sourceFilter: FeedSourceFilter,
    startVideoKey: String?,
    shuffleMode: Boolean,
    autoScrollNext: Boolean,
    fillScreen: Boolean,
    isImmersiveHidden: Boolean,
    settings: VaultSettingsState,
    sealScanResult: SealScanResult?,
    isScanningSeal: Boolean,
    isDecoyMode: Boolean,
    container: AppContainer,
    onConsumeStartKey: () -> Unit,
    onImmersiveHiddenChange: (Boolean) -> Unit,
    onSelectSourceFilter: (FeedSourceFilter) -> Unit,
    onToggleShuffleMode: (Boolean) -> Unit,
    onToggleAutoScrollNext: (Boolean) -> Unit,
    onToggleFillScreen: (Boolean) -> Unit,
    onToggleFavorite: (UnifiedVideoItem) -> Unit,
    onImportSealToVault: (SealMediaFile) -> Unit,
    onOpenFullPlayer: (UnifiedVideoItem) -> Unit,
    onRequestAllFilesPermission: () -> Unit,
    onRefreshSeal: () -> Unit,
    onLockClick: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var shuffleSeed by remember { mutableIntStateOf(Random.nextInt()) }
    var isMuted by remember { mutableStateOf(false) }
    var baseSpeed by remember { mutableFloatStateOf(1.0f) }
    var showTuneSheet by remember { mutableStateOf(false) }

    // Live metadata lookup so tapping ❤️ never recreates pager/player
    val liveByKey = remember(videos) { videos.associateBy { it.key } }
    val rawKeys = remember(videos) { videos.map { it.key } }
    val orderedKeys = remember(rawKeys, shuffleMode, shuffleSeed) {
        if (shuffleMode && rawKeys.size > 1) {
            rawKeys.shuffled(Random(shuffleSeed))
        } else {
            rawKeys
        }
    }

    // Single reusable ExoPlayer instance across the entire TikTok feed (zero teardown lag!)
    val sharedPlayer = remember(context) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)
        val audioAttrs = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(audioAttrs, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    // Reusable DataSource factories (no per-swipe allocations)
    val localEncFactory = remember(container) { VaultEncryptedDataSource.Factory(container.session) }
    val cloudEncFactory = remember(container) {
        VaultRemoteRangeDataSource.Factory(
            session = container.session,
            authManager = container.driveAuthManager,
            driveClient = container.driveClient,
            chunkCache = container.encryptedChunkCache,
        )
    }
    val plainFactory = remember(context) { DefaultDataSource.Factory(context) }

    // Shared playback telemetry state
    var loadedVideoKey by remember { mutableStateOf<String?>(null) }
    var renderedKey by remember { mutableStateOf<String?>(null) }
    var currentVideoSize by remember { mutableStateOf(VideoSize.UNKNOWN) }
    var isBuffering by remember { mutableStateOf(false) }
    var isPausedByUser by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var onVideoEndedCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    val latestAutoScroll by rememberUpdatedState(autoScrollNext)
    val latestOnVideoEnded by rememberUpdatedState(onVideoEndedCallback)

    // Lifecycle pause/resume + player release + headphone unplug guard
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(sharedPlayer, context, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                renderedKey = loadedVideoKey
                isBuffering = false
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    currentVideoSize = videoSize
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (sharedPlayer.duration > 0L) durationMs = sharedPlayer.duration
                if (playbackState == Player.STATE_ENDED && latestAutoScroll) {
                    latestOnVideoEnded?.invoke()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = error.localizedMessage ?: "视频解码失败"
            }
        }

        val noisyReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                    sharedPlayer.pause()
                    isPausedByUser = true
                }
            }
        }
        runCatching {
            context.registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    if (!isPausedByUser && loadedVideoKey != null) {
                        sharedPlayer.play()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                    sharedPlayer.pause()
                }
                else -> Unit
            }
        }

        sharedPlayer.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            runCatching { context.unregisterReceiver(noisyReceiver) }
            sharedPlayer.removeListener(listener)
            sharedPlayer.clearVideoSurface()
            sharedPlayer.release()
        }
    }

    // Keep mute, repeatMode, and base speed synchronized cleanly
    LaunchedEffect(sharedPlayer, isMuted) {
        sharedPlayer.volume = if (isMuted) 0f else 1f
    }
    LaunchedEffect(sharedPlayer, autoScrollNext) {
        sharedPlayer.repeatMode = if (autoScrollNext) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
    }
    LaunchedEffect(sharedPlayer, baseSpeed) {
        sharedPlayer.setPlaybackSpeed(baseSpeed)
    }

    // Auto-refresh Seal folder if not scanned yet in real mode
    LaunchedEffect(isDecoyMode, sealScanResult) {
        if (!isDecoyMode && sealScanResult == null) {
            onRefreshSeal()
        }
    }

    // Smooth 200ms progress polling while screen is resumed
    LaunchedEffect(sharedPlayer, isResumed, loadedVideoKey) {
        while (isResumed) {
            positionMs = sharedPlayer.currentPosition.coerceAtLeast(0L)
            if (sharedPlayer.duration > 0L) durationMs = sharedPlayer.duration
            delay(200L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (orderedKeys.isEmpty()) {
            FeedEmptyState(
                sourceFilter = sourceFilter,
                sealScanResult = sealScanResult,
                isScanningSeal = isScanningSeal,
                isDecoyMode = isDecoyMode,
                onRequestPermission = onRequestAllFilesPermission,
                onRefreshSeal = onRefreshSeal,
                onSwitchToAll = { onSelectSourceFilter(FeedSourceFilter.ALL) },
            )
        } else {
            val count = orderedKeys.size
            val virtualPageCount = if (count <= 1) count else count * 10_000
            val startIndex = remember(orderedKeys, startVideoKey) {
                if (startVideoKey != null) orderedKeys.indexOf(startVideoKey).coerceAtLeast(0) else 0
            }
            val initialVirtualPage = remember(count, startIndex) {
                if (count <= 1) 0 else count * 5_000 + startIndex
            }

            LaunchedEffect(startVideoKey) {
                if (startVideoKey != null) onConsumeStartKey()
            }

            key(sourceFilter, shuffleMode, shuffleSeed, count, startVideoKey) {
                val pagerState = rememberPagerState(
                    initialPage = initialVirtualPage,
                    pageCount = { virtualPageCount },
                )

                // Wire auto-scroll-to-next callback
                DisposableEffect(pagerState, count) {
                    onVideoEndedCallback = {
                        if (count > 1 && pagerState.currentPage + 1 < virtualPageCount) {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        } else {
                            sharedPlayer.seekTo(0L)
                            sharedPlayer.play()
                        }
                    }
                    onDispose { onVideoEndedCallback = null }
                }

                // Switch media item on the SINGLE shared ExoPlayer cleanly whenever settled page changes
                val activeRealIndex = Math.floorMod(pagerState.settledPage, count)
                val activeKey = orderedKeys[activeRealIndex]
                val activeItem = liveByKey[activeKey]

                LaunchedEffect(activeKey, isResumed) {
                    val target = activeItem ?: return@LaunchedEffect
                    if (loadedVideoKey == target.key) {
                        if (isResumed && !isPausedByUser) sharedPlayer.play()
                        return@LaunchedEffect
                    }

                    val source = resolvePlaybackSource(target, container)
                    loadedVideoKey = target.key
                    renderedKey = null
                    currentVideoSize = VideoSize.UNKNOWN
                    playbackError = null
                    isPausedByUser = false
                    positionMs = 0L
                    durationMs = target.durationMs

                    if (source == null) {
                        sharedPlayer.stop()
                        playbackError = "视频文件不存在或未同步"
                        return@LaunchedEffect
                    }

                    val mediaSource = when (source) {
                        is VideoPlaybackSource.LocalEncrypted ->
                            ProgressiveMediaSource.Factory(localEncFactory)
                                .createMediaSource(MediaItem.fromUri(Uri.fromFile(source.file)))
                        is VideoPlaybackSource.CloudEncryptedStream ->
                            ProgressiveMediaSource.Factory(cloudEncFactory)
                                .createMediaSource(
                                    MediaItem.fromUri(
                                        VaultRemoteRangeDataSource.buildCloudUri(source.mediaId, source.driveFileId)
                                    )
                                )
                        is VideoPlaybackSource.LocalPlainFile ->
                            ProgressiveMediaSource.Factory(plainFactory)
                                .createMediaSource(MediaItem.fromUri(Uri.fromFile(source.file)))
                    }

                    isBuffering = true
                    sharedPlayer.setMediaSource(mediaSource, /* resetPosition = */ true)
                    sharedPlayer.prepare()
                    sharedPlayer.setPlaybackSpeed(baseSpeed)
                    sharedPlayer.playWhenReady = isResumed
                }

                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize(),
                ) { virtualPage ->
                    val realIndex = Math.floorMod(virtualPage, count)
                    val itemKey = orderedKeys[realIndex]
                    val item = liveByKey[itemKey] ?: return@VerticalPager
                    val isActivePage = pagerState.settledPage == virtualPage
                    val isFrameReadyForThisPage = isActivePage &&
                        renderedKey == item.key &&
                        currentVideoSize.width > 0 &&
                        currentVideoSize.height > 0

                    TikTokVideoPage(
                        item = item,
                        indexLabel = "${realIndex + 1}/$count",
                        sourceFilterLabel = sourceFilter.label,
                        isActivePage = isActivePage,
                        isFrameReady = isFrameReadyForThisPage,
                        sharedPlayer = sharedPlayer,
                        isPausedByUser = isActivePage && isPausedByUser,
                        isBuffering = isActivePage && isBuffering && !isFrameReadyForThisPage,
                        playbackError = if (isActivePage) playbackError else null,
                        positionMs = if (isActivePage) positionMs else 0L,
                        durationMs = if (isActivePage && durationMs > 0L) durationMs else item.durationMs,
                        isMuted = isMuted,
                        shuffleMode = shuffleMode,
                        fillScreen = fillScreen,
                        isImmersiveHidden = isImmersiveHidden,
                        baseSpeed = baseSpeed,
                        longPressSpeed = settings.longPressSpeed,
                        container = container,
                        onToggleImmersive = { onImmersiveHiddenChange(!isImmersiveHidden) },
                        onTogglePause = {
                            if (sharedPlayer.isPlaying) {
                                sharedPlayer.pause()
                                isPausedByUser = true
                            } else {
                                sharedPlayer.play()
                                isPausedByUser = false
                            }
                        },
                        onSeekTo = { targetMs ->
                            sharedPlayer.seekTo(targetMs)
                            positionMs = targetMs
                        },
                        onTempSpeedChange = { speed ->
                            sharedPlayer.setPlaybackSpeed(speed)
                        },
                        onToggleMute = { isMuted = !isMuted },
                        onToggleFavorite = { onToggleFavorite(item) },
                        onEnsureFavorite = { if (!item.isFavorite) onToggleFavorite(item) },
                        onToggleShuffle = {
                            val next = !shuffleMode
                            if (next) shuffleSeed = Random.nextInt()
                            onToggleShuffleMode(next)
                        },
                        onOpenTuneSheet = { showTuneSheet = true },
                        onImportSeal = { item.sealFile?.let(onImportSealToVault) },
                        onOpenFullPlayer = { onOpenFullPlayer(item) },
                        onLockClick = onLockClick,
                    )
                }
            }
        }
    }

    // Unified TikTok Tune & Source BottomSheet (replaces redundant top bar!)
    if (showTuneSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val colors = VaultTheme.colors
        ModalBottomSheet(
            onDismissRequest = { showTuneSheet = false },
            sheetState = sheetState,
            containerColor = colors.cardSurface,
            contentColor = colors.textPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "沉浸刷片源与播放设置",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )

                Text("片源范围", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FeedSourceFilter.entries.forEach { option ->
                        if (isDecoyMode && option == FeedSourceFilter.SEAL) return@forEach
                        FilterChip(
                            selected = sourceFilter == option,
                            onClick = { onSelectSourceFilter(option) },
                            label = { Text(option.label, fontSize = 12.sp) },
                        )
                    }
                }

                HorizontalDivider(color = colors.cardBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = !shuffleMode,
                        onClick = { onToggleShuffleMode(false) },
                        leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("顺序循环", fontSize = 12.sp) },
                    )
                    FilterChip(
                        selected = shuffleMode,
                        onClick = {
                            shuffleSeed = Random.nextInt()
                            onToggleShuffleMode(true)
                        },
                        leadingIcon = { Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("随机循环", fontSize = 12.sp) },
                    )
                    if (shuffleMode) {
                        OutlinedButton(
                            onClick = { shuffleSeed = Random.nextInt() },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("重洗顺序", fontSize = 12.sp)
                        }
                    }
                }

                // Speed selector
                Text("常驻倍速", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                        FilterChip(
                            selected = abs(baseSpeed - spd) < 0.05f,
                            onClick = { baseSpeed = spd },
                            label = { Text("${spd}x", fontSize = 12.sp) },
                        )
                    }
                }

                HorizontalDivider(color = colors.cardBorder)

                // Auto-scroll next toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("播完自动下划下一条", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                        Text("关闭时单条视频循环重播，开启后播完自动切换下一条", fontSize = 11.sp, color = colors.textSecondary)
                    }
                    Switch(checked = autoScrollNext, onCheckedChange = onToggleAutoScrollNext)
                }

                // Fill screen vs Fit toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.AspectRatio, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("全屏裁切铺满画面", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                        Text("开启后消除黑边（竖屏短视频推荐），关闭则完整显示画面", fontSize = 11.sp, color = colors.textSecondary)
                    }
                    Switch(checked = fillScreen, onCheckedChange = onToggleFillScreen)
                }

                // Pure mode button
                OutlinedButton(
                    onClick = {
                        onImmersiveHiddenChange(!isImmersiveHidden)
                        showTuneSheet = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = if (isImmersiveHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isImmersiveHidden) "显示按钮与底栏" else "清屏纯享（也可单击画面随时切换）")
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TikTokVideoPage(
    item: UnifiedVideoItem,
    indexLabel: String,
    sourceFilterLabel: String,
    isActivePage: Boolean,
    isFrameReady: Boolean,
    sharedPlayer: ExoPlayer,
    isPausedByUser: Boolean,
    isBuffering: Boolean,
    playbackError: String?,
    positionMs: Long,
    durationMs: Long,
    isMuted: Boolean,
    shuffleMode: Boolean,
    fillScreen: Boolean,
    isImmersiveHidden: Boolean,
    baseSpeed: Float,
    longPressSpeed: Float,
    container: AppContainer,
    onToggleImmersive: () -> Unit,
    onTogglePause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onTempSpeedChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEnsureFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onOpenTuneSheet: () -> Unit,
    onImportSeal: () -> Unit,
    onOpenFullPlayer: () -> Unit,
    onLockClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var isFastForwarding by remember(item.key) { mutableStateOf(false) }
    var showDoubleTapHeart by remember { mutableStateOf(false) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragSliderFraction by remember { mutableFloatStateOf(0f) }
    var spriteFrames by remember(item.key) { mutableStateOf<List<Bitmap>>(emptyList()) }

    // Lazily generate scrub preview sprite frames ONLY when the user actually starts scrubbing
    LaunchedEffect(isActivePage, isDraggingSlider, item.key) {
        if (isActivePage && isDraggingSlider && spriteFrames.isEmpty()) {
            val vault = item.vaultEntity
            val seal = item.sealFile
            spriteFrames = when {
                vault != null -> {
                    val mediaFile = container.repository.getEncryptedMediaFile(vault.id)
                    if (mediaFile.exists()) {
                        val spriteFile = container.repository.getEncryptedSpriteFile(vault.id)
                        VideoSpritePreviewManager.loadOrGenerateForEncryptedVideo(
                            encryptedVideoFile = mediaFile,
                            spriteFile = spriteFile,
                            session = container.session,
                        )
                    } else emptyList()
                }
                seal != null && seal.file.exists() -> {
                    VideoSpritePreviewManager.generateForPlainVideo(seal.file)
                }
                else -> emptyList()
            }
        }
    }

    DisposableEffect(item.key) {
        onDispose {
            spriteFrames.forEach { runCatching { it.recycle() } }
            spriteFrames = emptyList()
        }
    }

    val videoAlpha by animateFloatAsState(
        targetValue = if (isFrameReady) 1f else 0f,
        animationSpec = tween(durationMillis = 110),
        label = "videoRevealAlpha",
    )

    LaunchedEffect(showDoubleTapHeart) {
        if (showDoubleTapHeart) {
            delay(650L)
            showDoubleTapHeart = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Layer 1: Cover thumbnail with matching ContentScale so first-frame crossfade has ZERO jump or flash!
        val thumbModel: Any? = remember(item.key) {
            val vault = item.vaultEntity
            val seal = item.sealFile
            when {
                vault != null -> {
                    val tf = container.repository.getEncryptedThumbFile(vault.id)
                    if (tf.exists()) VaultEncryptedImage(tf, "image/jpeg") else null
                }
                seal != null -> LocalVideoThumbnail(file = seal.file, lastModified = seal.lastModified)
                else -> null
            }
        }
        if (thumbModel != null) {
            AsyncImage(
                model = thumbModel,
                imageLoader = container.imageLoader,
                contentDescription = item.title,
                contentScale = if (fillScreen) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Layer 2: Media3 TextureView PlayerView (native AspectRatioFrameLayout, ZERO stretch & ZERO SurfaceView flash!)
        if (isActivePage) {
            var boundPlayerView by remember { mutableStateOf<PlayerView?>(null) }

            DisposableEffect(sharedPlayer, boundPlayerView) {
                val pv = boundPlayerView
                if (pv != null) {
                    pv.player = sharedPlayer
                }
                onDispose {
                    if (pv != null) {
                        pv.player = null
                    }
                }
            }

            AndroidView(
                factory = { ctx ->
                    val pv = LayoutInflater.from(ctx)
                        .inflate(R.layout.tiktok_texture_player_view, null, false) as PlayerView
                    pv.useController = false
                    pv.resizeMode = if (fillScreen) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    pv.setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    pv.player = sharedPlayer
                    boundPlayerView = pv
                    pv
                },
                update = { pv ->
                    val targetResize = if (fillScreen) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    if (pv.resizeMode != targetResize) {
                        pv.resizeMode = targetResize
                    }
                    if (pv.player !== sharedPlayer) {
                        pv.player = sharedPlayer
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(videoAlpha),
            )
        }

        // Layer 3: Fullscreen gesture canvas (single tap toggles immersive clean screen, double tap ❤️, long press 2x)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(item.key, isActivePage, longPressSpeed, baseSpeed) {
                    detectTapGestures(
                        onTap = {
                            onToggleImmersive()
                        },
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showDoubleTapHeart = true
                            onEnsureFavorite()
                        },
                        onLongPress = {
                            if (isActivePage) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isFastForwarding = true
                                onTempSpeedChange(longPressSpeed)
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (isFastForwarding) {
                                isFastForwarding = false
                                onTempSpeedChange(baseSpeed)
                            }
                        },
                    )
                },
        )

        // Subtle bottom scrim (fades out cleanly in immersive hidden mode)
        AnimatedVisibility(
            visible = !isImmersiveHidden,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                        )
                    ),
            )
        }

        // Center pause indicator (clickable to resume immediately!)
        AnimatedVisibility(
            visible = isPausedByUser && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.50f), CircleShape)
                    .clickable(onClick = onTogglePause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "点击继续播放",
                    tint = Color.White.copy(alpha = 0.94f),
                    modifier = Modifier.size(44.dp),
                )
            }
        }

        // Buffering spinner (only when genuinely waiting and not paused)
        if (isBuffering && !isPausedByUser && playbackError == null) {
            CircularProgressIndicator(
                color = SkyAccent,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .size(36.dp)
                    .align(Alignment.Center),
            )
        }

        // Drag-to-seek centered preview frame + timestamp HUD (TikTok-style)
        if (isDraggingSlider) {
            val effectiveDur = durationMs.coerceAtLeast(1L)
            val targetMs = (dragSliderFraction * effectiveDur).toLong()
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.align(Alignment.Center),
            ) {
                if (spriteFrames.isNotEmpty()) {
                    val frameIdx = (dragSliderFraction * spriteFrames.lastIndex)
                        .toInt()
                        .coerceIn(0, spriteFrames.lastIndex)
                    val frameBitmap = spriteFrames[frameIdx]
                    if (!frameBitmap.isRecycled) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black,
                            border = BorderStroke(1.5.dp, SkyAccent.copy(alpha = 0.75f)),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .width(172.dp)
                                .aspectRatio(16f / 9f),
                        ) {
                            Image(
                                bitmap = frameBitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.76f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                ) {
                    Text(
                        text = "${formatDuration(targetMs)}  /  ${formatDuration(durationMs)}",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            }
        }

        // Playback error card
        if (playbackError != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, RoseDanger.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("无法播放该视频", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(playbackError, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                }
            }
        }

        // Long-press 2x speed pill
        AnimatedVisibility(
            visible = isFastForwarding,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 18.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = SkyAccent.copy(alpha = 0.92f),
                contentColor = Color.White,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${longPressSpeed}x 快进播放中", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Double-tap animated heart burst
        val heartScale by animateFloatAsState(
            targetValue = if (showDoubleTapHeart) 1.15f else 0.2f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "heartScale",
        )
        AnimatedVisibility(
            visible = showDoubleTapHeart,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = RoseDanger,
                modifier = Modifier
                    .size(96.dp)
                    .scale(heartScale),
            )
        }

        // Right-side unified TikTok Action Rail (hidden when immersive clean screen OR scrubbing slider)
        AnimatedVisibility(
            visible = !isImmersiveHidden && !isDraggingSlider,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 10.dp, bottom = 112.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TikTokActionButton(
                    icon = if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    label = if (item.isFavorite) "已喜欢" else "喜欢",
                    tint = if (item.isFavorite) RoseDanger else Color.White,
                    highlightBg = item.isFavorite,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleFavorite()
                    },
                )

                TikTokActionButton(
                    icon = if (shuffleMode) Icons.Default.Shuffle else Icons.Default.Repeat,
                    label = if (shuffleMode) "随机" else "顺序",
                    tint = if (shuffleMode) SkyAccent else Color.White,
                    highlightBg = shuffleMode,
                    onClick = onToggleShuffle,
                )

                // Consolidated Source / Mode / Pure-Screen / Speed sheet trigger
                TikTokActionButton(
                    icon = Icons.Default.Tune,
                    label = sourceFilterLabel,
                    tint = Color.White,
                    onClick = onOpenTuneSheet,
                )

                TikTokActionButton(
                    icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    label = if (isMuted) "静音" else "声音",
                    tint = if (isMuted) RoseDanger else Color.White,
                    onClick = onToggleMute,
                )

                if (item.sealFile != null && !item.sealFile.alreadyInVault) {
                    TikTokActionButton(
                        icon = Icons.Default.EnhancedEncryption,
                        label = "入库",
                        tint = SkyAccent,
                        onClick = onImportSeal,
                    )
                }

                TikTokActionButton(
                    icon = Icons.Default.Fullscreen,
                    label = "影院",
                    tint = Color.White,
                    onClick = onOpenFullPlayer,
                )

                TikTokActionButton(
                    icon = Icons.Default.Lock,
                    label = "锁定",
                    tint = Color.White.copy(alpha = 0.85f),
                    onClick = onLockClick,
                )
            }
        }

        // Bottom-left metadata + play/pause + seek slider (hidden when immersive clean screen)
        AnimatedVisibility(
            visible = !isImmersiveHidden || isDraggingSlider,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 12.dp, end = if (isDraggingSlider) 14.dp else 72.dp, bottom = 84.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (!isDraggingSlider) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (item.isEncryptedVault) SkyAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(
                                1.dp,
                                if (item.isEncryptedVault) SkyAccent.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.22f),
                            ),
                        ) {
                            Text(
                                text = item.sourceLabel,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = "${formatFileSize(item.sizeBytes)} · $indexLabel",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                        )
                        if (abs(baseSpeed - 1.0f) >= 0.05f) {
                            Text(
                                text = "${baseSpeed}x",
                                color = SkyAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(3.dp))
                }

                val effectiveDuration = durationMs.coerceAtLeast(1L)
                val sliderValue = if (isDraggingSlider) {
                    dragSliderFraction
                } else {
                    (positionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Dedicated Pause / Play button (single tap anywhere else toggles immersive clean screen!)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(onClick = onTogglePause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPausedByUser) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (isPausedByUser) "播放" else "暂停",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Slider(
                        value = sliderValue,
                        onValueChange = { frac ->
                            isDraggingSlider = true
                            dragSliderFraction = frac
                        },
                        onValueChangeFinished = {
                            val targetMs = (dragSliderFraction * effectiveDuration).toLong()
                            onSeekTo(targetMs)
                            isDraggingSlider = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = SkyAccent,
                            activeTrackColor = SkyAccent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.26f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val shownPos = if (isDraggingSlider) (dragSliderFraction * effectiveDuration).toLong() else positionMs
                    Text(
                        text = "${formatDuration(shownPos)} / ${formatDuration(durationMs)}",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

private fun resolvePlaybackSource(item: UnifiedVideoItem, container: AppContainer): VideoPlaybackSource? {
    val vault = item.vaultEntity
    val seal = item.sealFile
    return when {
        vault != null -> {
            val localFile = container.repository.getEncryptedMediaFile(vault.id)
            when {
                localFile.exists() -> VideoPlaybackSource.LocalEncrypted(vault.id, localFile)
                vault.driveMediaFileId != null -> VideoPlaybackSource.CloudEncryptedStream(vault.id, vault.driveMediaFileId)
                else -> null
            }
        }
        seal != null && seal.file.exists() -> VideoPlaybackSource.LocalPlainFile(seal.file)
        else -> null
    }
}

@Composable
private fun TikTokActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    highlightBg: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(
                    color = if (highlightBg) tint.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.42f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(23.dp),
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun FeedEmptyState(
    sourceFilter: FeedSourceFilter,
    sealScanResult: SealScanResult?,
    isScanningSeal: Boolean,
    isDecoyMode: Boolean,
    onRequestPermission: () -> Unit,
    onRefreshSeal: () -> Unit,
    onSwitchToAll: () -> Unit,
) {
    val colors = VaultTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                isScanningSeal -> {
                    CircularProgressIndicator(color = SkyAccent)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("正在加载视频流...", color = Color.White, style = MaterialTheme.typography.titleMedium)
                }

                !isDecoyMode && sealScanResult?.hasPermission == false &&
                    (sourceFilter == FeedSourceFilter.ALL || sourceFilter == FeedSourceFilter.SEAL) -> {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = SkyAccent,
                        modifier = Modifier.size(52.dp),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "需要「所有文件访问权限」以加载 Seal 视频",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "授权后即可在这里上下滑动刷看全部视频，或在「下载」标签直接下载新视频。",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(onClick = onRequestPermission, shape = RoundedCornerShape(14.dp)) {
                        Text("前往授权")
                    }
                }

                sourceFilter == FeedSourceFilter.FAVORITES -> {
                    Icon(
                        imageVector = Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = RoseDanger,
                        modifier = Modifier.size(52.dp),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("还没有标记喜欢的视频", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "在沉浸刷中双击画面或点击右侧 ❤️ 按钮，即可把喜欢的视频加入这里循环连播。",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onSwitchToAll, shape = RoundedCornerShape(14.dp)) {
                        Text("去刷全部视频")
                    }
                }

                else -> {
                    Icon(
                        imageVector = Icons.Default.VideoLibrary,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(52.dp),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("当前片源暂无视频", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "可点击下方刷新重新扫描，或在「下载」标签粘贴链接下载视频。",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onRefreshSeal, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("重新扫描")
                    }
                }
            }
        }
    }
}
