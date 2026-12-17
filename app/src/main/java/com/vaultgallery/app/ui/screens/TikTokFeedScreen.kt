package com.vaultgallery.app.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.MediaSession
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.vaultgallery.app.AppContainer
import com.vaultgallery.app.R
import com.vaultgallery.app.data.SealMediaFile
import com.vaultgallery.app.data.SealScanResult
import com.vaultgallery.app.data.VaultSettingsState
import com.vaultgallery.app.media.LocalVideoThumbnail
import com.vaultgallery.app.media.VaultEncryptedDataSource
import com.vaultgallery.app.media.VaultEncryptedImage
import com.vaultgallery.app.media.VaultEncryptedMediaDataSource
import com.vaultgallery.app.media.VaultExoPlayerFactory
import com.vaultgallery.app.media.VaultRemoteRangeDataSource
import com.vaultgallery.app.media.VideoSpritePreviewManager
import com.vaultgallery.app.ui.FeedSourceFilter
import com.vaultgallery.app.ui.UnifiedVideoItem
import com.vaultgallery.app.ui.player.VideoPlaybackSource
import com.vaultgallery.app.ui.theme.RoseDanger
import com.vaultgallery.app.ui.theme.SkyAccent
import com.vaultgallery.app.ui.theme.VaultTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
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
@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TikTokFeedScreen(
    videos: List<UnifiedVideoItem>,
    sourceFilter: FeedSourceFilter,
    customFeedLabel: String? = null,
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
    onClearCustomFeed: () -> Unit = {},
    onImmersiveHiddenChange: (Boolean) -> Unit,
    onSelectSourceFilter: (FeedSourceFilter) -> Unit,
    onToggleShuffleMode: (Boolean) -> Unit,
    onToggleAutoScrollNext: (Boolean) -> Unit,
    onToggleFillScreen: (Boolean) -> Unit,
    onToggleFavorite: (UnifiedVideoItem) -> Unit,
    onSetFavorite: (UnifiedVideoItem, Boolean) -> Unit = { item, fav ->
        if (item.isFavorite != fav) onToggleFavorite(item)
    },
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

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val mediaAudioAttrs = VaultExoPlayerFactory.mediaAudioAttributes

    // Single reusable low-latency ExoPlayer instance across the entire TikTok feed (250ms start buffer, warm codec reuse!)
    val sharedPlayer = remember(context) {
        VaultExoPlayerFactory.createPlayer(
            context = context,
            isCloudStream = false,
        )
    }

    // Attach Media3 MediaSession so Android 15 audio routing, Bluetooth, and AudioFocus behave identically to Cinema player
    DisposableEffect(sharedPlayer) {
        val mediaSession = runCatching {
            MediaSession.Builder(context, sharedPlayer)
                .setId("vault_feed_${System.identityHashCode(sharedPlayer)}")
                .build()
        }.getOrNull()
        onDispose {
            runCatching { mediaSession?.release() }
        }
    }

    // Reusable DataSource & Extractors factories (CBR seeking enabled so unindexed/fragmented streams are seekable!)
    val extractorsFactory = remember { VaultExoPlayerFactory.createExtractorsFactory() }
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

    // Shared playback telemetry state (positionMsState is passed as a lambda provider so 200ms ticks
    // ONLY recompose the tiny bottom progress bar, NOT the entire VerticalPager!)
    var loadedVideoKey by remember { mutableStateOf<String?>(null) }
    var renderedKey by remember { mutableStateOf<String?>(null) }
    var currentVideoSize by remember { mutableStateOf(VideoSize.UNKNOWN) }
    var isBuffering by remember { mutableStateOf(false) }
    var isPausedByUser by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    val positionMsState = remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isCurrentSeekable by remember { mutableStateOf(true) }
    var hasAudioTrack by remember { mutableStateOf(true) }
    var isScrubbingActive by remember { mutableStateOf(false) }
    var lastSeekAtMs by remember { mutableLongStateOf(0L) }
    var onVideoEndedCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    val latestAutoScroll by rememberUpdatedState(autoScrollNext)
    val latestOnVideoEnded by rememberUpdatedState(onVideoEndedCallback)
    val latestIsMuted by rememberUpdatedState(isMuted)

    // Lifecycle pause/resume + player release + headphone unplug guard
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(sharedPlayer, context, lifecycleOwner) {
        fun syncPlayerDurationAndSeekable() {
            val d = sharedPlayer.duration
            if (d != C.TIME_UNSET && d > 0L) {
                durationMs = d
            }
            isCurrentSeekable = sharedPlayer.isCurrentMediaItemSeekable || durationMs > 0L
        }

        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                renderedKey = loadedVideoKey
                isBuffering = false
                syncPlayerDurationAndSeekable()
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    currentVideoSize = videoSize
                }
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                syncPlayerDurationAndSeekable()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncPlayerDurationAndSeekable()
            }

            override fun onTracksChanged(tracks: Tracks) {
                val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                hasAudioTrack = audioGroups.isNotEmpty()
                if (audioGroups.isNotEmpty() && audioGroups.none { it.isSelected }) {
                    Log.w("TikTokFeed", "Audio track present but not selected; codecs may be unsupported")
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                syncPlayerDurationAndSeekable()
                if (playbackState == Player.STATE_READY) {
                    // Re-assert volume once AudioTrack is ready (guards against stale AudioSink after switch)
                    val targetVol = if (latestIsMuted) 0f else 1f
                    if (sharedPlayer.volume != targetVol) {
                        sharedPlayer.volume = targetVol
                    }
                }
                if (playbackState == Player.STATE_ENDED && latestAutoScroll) {
                    latestOnVideoEnded?.invoke()
                }
            }

            override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                if (playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                    Log.w("TikTokFeed", "Playback suppressed reason=$playbackSuppressionReason")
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
                        // Re-bind audio attributes & volume so focus is cleanly re-acquired after returning from Cinema player
                        sharedPlayer.setAudioAttributes(mediaAudioAttrs, /* handleAudioFocus = */ true)
                        sharedPlayer.volume = if (latestIsMuted) 0f else 1f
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

    // Smooth 200ms progress polling while screen is resumed (writes to isolated state holder to prevent pager recomposition!)
    LaunchedEffect(sharedPlayer, isResumed, loadedVideoKey) {
        while (isResumed) {
            val now = android.os.SystemClock.elapsedRealtime()
            if (!isScrubbingActive && now - lastSeekAtMs > 350L) {
                val cur = sharedPlayer.currentPosition
                if (cur >= 0L) positionMsState.longValue = cur
            }
            val dur = sharedPlayer.duration
            if (dur != C.TIME_UNSET && dur > 0L) {
                if (durationMs != dur) durationMs = dur
                val seekable = sharedPlayer.isCurrentMediaItemSeekable || dur > 0L
                if (isCurrentSeekable != seekable) isCurrentSeekable = seekable
            }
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

                // Prepare as soon as currentPage changes (fires mid-snap, ~150-250ms earlier than settledPage!)
                // while anti-flash alpha stays strictly gated on onRenderedFirstFrame for the active key.
                val activeRealIndex = Math.floorMod(pagerState.currentPage, count)
                val activeKey = orderedKeys[activeRealIndex]
                val activeItem = liveByKey[activeKey]

                // Pre-warm adjacent (+1 / -1) cover thumbnails into Coil RAM cache for instant swipe visuals
                LaunchedEffect(activeRealIndex, orderedKeys) {
                    if (count <= 1) return@LaunchedEffect
                    val neighborIndices = listOf(
                        Math.floorMod(activeRealIndex + 1, count),
                        Math.floorMod(activeRealIndex - 1, count),
                    ).distinct()
                    neighborIndices.forEach { idx ->
                        val neighbor = liveByKey[orderedKeys[idx]] ?: return@forEach
                        val model = buildFeedThumbModel(neighbor, container) ?: return@forEach
                        container.imageLoader.enqueue(
                            ImageRequest.Builder(context)
                                .data(model)
                                .build()
                        )
                    }
                }

                LaunchedEffect(activeKey, isResumed) {
                    val target = activeItem ?: return@LaunchedEffect
                    if (loadedVideoKey == target.key) {
                        if (isResumed && !isPausedByUser) {
                            sharedPlayer.setAudioAttributes(mediaAudioAttrs, /* handleAudioFocus = */ true)
                            sharedPlayer.volume = if (latestIsMuted) 0f else 1f
                            sharedPlayer.play()
                        }
                        return@LaunchedEffect
                    }

                    val source = resolvePlaybackSource(target, container)
                    loadedVideoKey = target.key
                    renderedKey = null
                    currentVideoSize = VideoSize.UNKNOWN
                    playbackError = null
                    isPausedByUser = false
                    hasAudioTrack = true
                    isCurrentSeekable = true
                    isScrubbingActive = false
                    positionMsState.longValue = 0L
                    durationMs = target.durationMs

                    if (source == null) {
                        sharedPlayer.stop()
                        sharedPlayer.clearMediaItems()
                        playbackError = "视频文件不存在或未同步"
                        return@LaunchedEffect
                    }

                    val mediaSource = when (source) {
                        is VideoPlaybackSource.LocalEncrypted ->
                            ProgressiveMediaSource.Factory(localEncFactory, extractorsFactory)
                                .createMediaSource(MediaItem.fromUri(Uri.fromFile(source.file)))
                        is VideoPlaybackSource.CloudEncryptedStream ->
                            ProgressiveMediaSource.Factory(cloudEncFactory, extractorsFactory)
                                .createMediaSource(
                                    MediaItem.fromUri(
                                        VaultRemoteRangeDataSource.buildCloudUri(source.mediaId, source.driveFileId)
                                    )
                                )
                        is VideoPlaybackSource.LocalPlainFile ->
                            ProgressiveMediaSource.Factory(plainFactory, extractorsFactory)
                                .createMediaSource(MediaItem.fromUri(Uri.fromFile(source.file)))
                    }

                    isBuffering = true
                    // Directly swap MediaSource without stop()/clearMediaItems() so Media3 reuses the warm
                    // hardware decoder across consecutive same-codec videos (cuts switch latency significantly!)
                    sharedPlayer.setAudioAttributes(mediaAudioAttrs, /* handleAudioFocus = */ true)
                    sharedPlayer.volume = if (latestIsMuted) 0f else 1f
                    sharedPlayer.setMediaSource(mediaSource, /* resetPosition = */ true)
                    sharedPlayer.prepare()
                    sharedPlayer.setPlaybackSpeed(baseSpeed)
                    sharedPlayer.playWhenReady = isResumed

                    // Fallback duration probe when container metadata hasn't been cached yet
                    if (target.durationMs <= 0L) {
                        val probedMs = probeFallbackDurationMs(source, container)
                        if (probedMs > 0L && loadedVideoKey == target.key && durationMs <= 0L) {
                            durationMs = probedMs
                        }
                    }
                }

                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize(),
                ) { virtualPage ->
                    val realIndex = Math.floorMod(virtualPage, count)
                    val itemKey = orderedKeys[realIndex]
                    val item = liveByKey[itemKey] ?: return@VerticalPager
                    val isActivePage = pagerState.currentPage == virtualPage
                    val isFrameReadyForThisPage = isActivePage &&
                        renderedKey == item.key &&
                        currentVideoSize.width > 0 &&
                        currentVideoSize.height > 0

                    TikTokVideoPage(
                        item = item,
                        indexLabel = "${realIndex + 1}/$count",
                        sourceFilterLabel = customFeedLabel?.take(6) ?: sourceFilter.label,
                        isActivePage = isActivePage,
                        isFrameReady = isFrameReadyForThisPage,
                        sharedPlayer = sharedPlayer,
                        isPausedByUser = isActivePage && isPausedByUser,
                        isBuffering = isActivePage && isBuffering && !isFrameReadyForThisPage,
                        playbackError = if (isActivePage) playbackError else null,
                        positionProvider = { if (isActivePage) positionMsState.longValue else 0L },
                        durationMs = if (isActivePage && durationMs > 0L) durationMs else item.durationMs,
                        isSeekable = if (isActivePage) isCurrentSeekable else true,
                        hasAudioTrack = if (isActivePage) hasAudioTrack else true,
                        isMuted = isMuted,
                        shuffleMode = shuffleMode,
                        fillScreen = fillScreen,
                        oneHandedMode = settings.feedOneHandedMode,
                        isImmersiveHidden = isImmersiveHidden,
                        baseSpeed = baseSpeed,
                        longPressSpeed = settings.longPressSpeed,
                        container = container,
                        onSetFillScreen = onToggleFillScreen,
                        onToggleImmersive = { onImmersiveHiddenChange(!isImmersiveHidden) },
                        onTogglePause = {
                            if (sharedPlayer.isPlaying) {
                                sharedPlayer.pause()
                                isPausedByUser = true
                            } else {
                                sharedPlayer.setAudioAttributes(mediaAudioAttrs, /* handleAudioFocus = */ true)
                                sharedPlayer.volume = if (latestIsMuted) 0f else 1f
                                sharedPlayer.play()
                                isPausedByUser = false
                            }
                        },
                        onScrubbingChange = { active ->
                            isScrubbingActive = active
                        },
                        onSeekTo = { targetMs ->
                            val safeDur = if (durationMs > 0L) durationMs else item.durationMs
                            val clamped = if (safeDur > 0L) targetMs.coerceIn(0L, safeDur) else targetMs.coerceAtLeast(0L)
                            lastSeekAtMs = android.os.SystemClock.elapsedRealtime()
                            positionMsState.longValue = clamped
                            sharedPlayer.seekTo(clamped)
                        },
                        onTempSpeedChange = { speed ->
                            sharedPlayer.setPlaybackSpeed(speed)
                        },
                        onToggleMute = {
                            val nextMuted = !isMuted
                            isMuted = nextMuted
                            sharedPlayer.volume = if (nextMuted) 0f else 1f
                            if (!nextMuted && audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                                runCatching {
                                    audioManager.adjustStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        AudioManager.ADJUST_RAISE,
                                        AudioManager.FLAG_SHOW_UI,
                                    )
                                }
                            }
                        },
                        onToggleFavorite = { onToggleFavorite(item) },
                        onEnsureFavorite = { onSetFavorite(item, true) },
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

                if (!customFeedLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SkyAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "当前定刷：$customFeedLabel（${videos.size} 条）",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = {
                                    onClearCustomFeed()
                                    showTuneSheet = false
                                },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("退出定刷", fontSize = 11.sp)
                            }
                        }
                    }
                }

                Text("片源范围", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FeedSourceFilter.entries.forEach { option ->
                        if (isDecoyMode && option == FeedSourceFilter.SEAL) return@forEach
                        FilterChip(
                            selected = customFeedLabel.isNullOrBlank() && sourceFilter == option,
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
    positionProvider: () -> Long,
    durationMs: Long,
    isSeekable: Boolean,
    hasAudioTrack: Boolean,
    isMuted: Boolean,
    shuffleMode: Boolean,
    fillScreen: Boolean,
    oneHandedMode: Boolean,
    isImmersiveHidden: Boolean,
    baseSpeed: Float,
    longPressSpeed: Float,
    container: AppContainer,
    onSetFillScreen: (Boolean) -> Unit,
    onToggleImmersive: () -> Unit,
    onTogglePause: () -> Unit,
    onScrubbingChange: (Boolean) -> Unit,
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
    var heartBurstSeq by remember(item.key) { mutableLongStateOf(0L) }
    val heartBursts = remember(item.key) { mutableStateListOf<DoubleTapHeartBurst>() }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragSliderFraction by remember { mutableFloatStateOf(0f) }
    var spriteFrames by remember(item.key) { mutableStateOf<List<Bitmap>>(emptyList()) }

    val latestIsActivePage by rememberUpdatedState(isActivePage)
    val latestLongPressSpeed by rememberUpdatedState(longPressSpeed)
    val latestBaseSpeed by rememberUpdatedState(baseSpeed)
    val latestOnToggleImmersive by rememberUpdatedState(onToggleImmersive)
    val latestOnEnsureFavorite by rememberUpdatedState(onEnsureFavorite)
    val latestOnTempSpeedChange by rememberUpdatedState(onTempSpeedChange)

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(fillScreen) {
                awaitEachGesture {
                    var accZoom = 1f
                    var switched = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2 && !switched) {
                            val z = event.calculateZoom()
                            if (z != 1f) {
                                accZoom *= z
                                if (accZoom > 1.22f && !fillScreen) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetFillScreen(true)
                                    switched = true
                                } else if (accZoom < 0.80f && fillScreen) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetFillScreen(false)
                                    switched = true
                                }
                            }
                        }
                        if (pressed == 0) break
                    }
                }
            },
    ) {
        // Layer 1: Cover thumbnail with matching ContentScale so first-frame crossfade has ZERO jump or flash!
        val thumbModel: Any? = remember(item.key, item.vaultEntity?.thumbVersion) {
            buildFeedThumbModel(item, container)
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

        // Layer 3: Fullscreen gesture canvas (single tap toggles immersive clean screen, double tap ❤️ at tap position, long press 2x)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(item.key) {
                    detectTapGestures(
                        onTap = {
                            latestOnToggleImmersive()
                        },
                        onDoubleTap = { tapOffset ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            heartBurstSeq += 1L
                            if (heartBursts.size >= 8) {
                                heartBursts.removeAt(0)
                            }
                            heartBursts.add(
                                DoubleTapHeartBurst(
                                    id = heartBurstSeq,
                                    offset = tapOffset,
                                    rotationDeg = Random.nextFloat() * 32f - 16f,
                                )
                            )
                            latestOnEnsureFavorite()
                        },
                        onLongPress = {
                            if (latestIsActivePage) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isFastForwarding = true
                                latestOnTempSpeedChange(latestLongPressSpeed)
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (isFastForwarding) {
                                isFastForwarding = false
                                latestOnTempSpeedChange(latestBaseSpeed)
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

        // Double-tap animated heart bursts right at tap coordinates (supports rapid multi-taps)
        heartBursts.forEach { burst ->
            key(burst.id) {
                DoubleTapHeartBurstOverlay(
                    burst = burst,
                    onFinished = { heartBursts.removeAll { it.id == burst.id } },
                )
            }
        }

        // Right-side unified TikTok Action Rail (hidden when immersive clean screen OR scrubbing slider)
        AnimatedVisibility(
            visible = !isImmersiveHidden && !isDraggingSlider,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 10.dp, bottom = if (oneHandedMode) 96.dp else 124.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (oneHandedMode) 9.dp else 12.dp),
            ) {
                val favBounce = remember { Animatable(1f) }
                LaunchedEffect(item.isFavorite) {
                    if (item.isFavorite) {
                        favBounce.snapTo(0.8f)
                        favBounce.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        )
                    }
                }
                TikTokActionButton(
                    icon = if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    label = if (item.isFavorite) "已喜欢" else "喜欢",
                    tint = if (item.isFavorite) RoseDanger else Color.White,
                    highlightBg = item.isFavorite,
                    iconScale = favBounce.value,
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
                        label = "加密入库",
                        tint = SkyAccent,
                        onClick = onImportSeal,
                    )
                } else if (item.isEncryptedVault) {
                    TikTokActionButton(
                        icon = Icons.Default.CheckCircle,
                        label = "已在影库",
                        tint = Color(0xFF55C99A),
                        onClick = {},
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

        // Bottom-left metadata + play/pause + rock-solid TikTok scrub bar (fixed layout so drag NEVER jumps!)
        AnimatedVisibility(
            visible = !isImmersiveHidden || isDraggingSlider,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = 82.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Keep metadata space stable with alpha fade so scrub bar NEVER shifts position or width during drag
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 60.dp)
                        .alpha(if (isDraggingSlider) 0f else 1f),
                ) {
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
                        if (isFrameReady && !hasAudioTrack) {
                            Text(
                                text = "无音轨",
                                color = RoseDanger.copy(alpha = 0.9f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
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

                    Spacer(modifier = Modifier.height(2.dp))
                }

                TikTokPlaybackBar(
                    isActivePage = isActivePage,
                    isPausedByUser = isPausedByUser,
                    isSeekable = isSeekable,
                    isDraggingSlider = isDraggingSlider,
                    dragSliderFraction = dragSliderFraction,
                    positionProvider = positionProvider,
                    durationMs = durationMs,
                    onTogglePause = onTogglePause,
                    onDragStart = { frac ->
                        isDraggingSlider = true
                        dragSliderFraction = frac
                        onScrubbingChange(true)
                    },
                    onDragUpdate = { frac ->
                        dragSliderFraction = frac
                    },
                    onDragEnd = { frac ->
                        val targetMs = computeSeekTargetMs(frac, durationMs)
                        isDraggingSlider = false
                        onScrubbingChange(false)
                        if (durationMs > 0L) {
                            onSeekTo(targetMs)
                        }
                    },
                    onDragCancel = {
                        isDraggingSlider = false
                        onScrubbingChange(false)
                    },
                )
            }
        }
    }
}

/**
 * Isolated bottom playback bar composable so 200ms position ticks ONLY recompose this tiny row
 * instead of recomposing the entire TikTokVideoPage & VerticalPager.
 */
@Composable
private fun TikTokPlaybackBar(
    isActivePage: Boolean,
    isPausedByUser: Boolean,
    isSeekable: Boolean,
    isDraggingSlider: Boolean,
    dragSliderFraction: Float,
    positionProvider: () -> Long,
    durationMs: Long,
    onTogglePause: () -> Unit,
    onDragStart: (Float) -> Unit,
    onDragUpdate: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    onDragCancel: () -> Unit,
) {
    val positionMs = positionProvider()
    val effectiveDuration = durationMs.coerceAtLeast(1L)
    val canScrub = isActivePage && durationMs > 0L && isSeekable
    val sliderValue = if (isDraggingSlider) {
        dragSliderFraction
    } else {
        if (durationMs > 0L) (positionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f) else 0f
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Dedicated Pause / Play button (single tap anywhere else toggles immersive clean screen!)
        Box(
            modifier = Modifier
                .size(32.dp)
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
        Spacer(modifier = Modifier.width(8.dp))
        TikTokScrubBar(
            fraction = sliderValue,
            enabled = canScrub,
            isDragging = isDraggingSlider,
            onDragStart = onDragStart,
            onDragUpdate = onDragUpdate,
            onDragEnd = onDragEnd,
            onDragCancel = onDragCancel,
            modifier = Modifier
                .weight(1f)
                .height(40.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        val shownPos = if (isDraggingSlider) computeSeekTargetMs(dragSliderFraction, durationMs) else positionMs
        Text(
            text = "${formatDuration(shownPos)} / ${formatDuration(durationMs)}",
            color = Color.White.copy(alpha = 0.82f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun buildFeedThumbModel(item: UnifiedVideoItem, container: AppContainer): Any? {
    val vault = item.vaultEntity
    val seal = item.sealFile
    return when {
        vault != null -> {
            val tf = container.repository.getEncryptedThumbFile(vault.id)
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

internal fun computeSeekTargetMs(fraction: Float, durationMs: Long): Long {
    if (durationMs <= 0L) return 0L
    return (fraction.coerceIn(0f, 1f) * durationMs.toDouble()).toLong().coerceIn(0L, durationMs)
}

private suspend fun probeFallbackDurationMs(
    source: VideoPlaybackSource,
    container: AppContainer,
): Long = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    var encDs: VaultEncryptedMediaDataSource? = null
    try {
        when (source) {
            is VideoPlaybackSource.LocalPlainFile -> retriever.setDataSource(source.file.absolutePath)
            is VideoPlaybackSource.LocalEncrypted -> {
                encDs = VaultEncryptedMediaDataSource(source.file, container.session)
                retriever.setDataSource(encDs)
            }
            is VideoPlaybackSource.CloudEncryptedStream -> return@withContext 0L
        }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Throwable) {
        0L
    } finally {
        runCatching { retriever.release() }
        runCatching { encDs?.close() }
    }
}

/**
 * Dedicated full-height (40dp touch target) TikTok-style scrub bar.
 * Consumes horizontal drag and tap gestures cleanly inside a `VerticalPager` without
 * layout jumps or cancellation stuck states.
 */
@Composable
private fun TikTokScrubBar(
    fraction: Float,
    enabled: Boolean,
    isDragging: Boolean,
    onDragStart: (Float) -> Unit,
    onDragUpdate: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var widthPx by remember { mutableIntStateOf(1) }
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragUpdate by rememberUpdatedState(onDragUpdate)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    fun xToFraction(x: Float): Float = (x / widthPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (!latestEnabled) return@detectTapGestures
                    val target = xToFraction(offset.x)
                    latestOnDragEnd(target)
                }
            }
            .pointerInput(Unit) {
                var dragStarted = false
                var currentFrac = 0f
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        if (!latestEnabled) {
                            dragStarted = false
                            return@detectHorizontalDragGestures
                        }
                        dragStarted = true
                        currentFrac = xToFraction(startOffset.x)
                        latestOnDragStart(currentFrac)
                    },
                    onHorizontalDrag = { change, _ ->
                        if (!dragStarted) return@detectHorizontalDragGestures
                        change.consume()
                        currentFrac = xToFraction(change.position.x)
                        latestOnDragUpdate(currentFrac)
                    },
                    onDragEnd = {
                        if (!dragStarted) return@detectHorizontalDragGestures
                        dragStarted = false
                        latestOnDragEnd(currentFrac)
                    },
                    onDragCancel = {
                        if (dragStarted) {
                            dragStarted = false
                            latestOnDragCancel()
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
        ) {
            val centerY = size.height / 2f
            val trackHeight = if (isDragging) 5.dp.toPx() else 3.dp.toPx()
            val clamped = fraction.coerceIn(0f, 1f)
            val activeX = size.width * clamped

            drawLine(
                color = Color.White.copy(alpha = if (enabled) 0.28f else 0.14f),
                start = Offset(0f, centerY),
                end = Offset(size.width, centerY),
                strokeWidth = trackHeight,
                cap = StrokeCap.Round,
            )
            if (activeX > 0f) {
                drawLine(
                    color = if (enabled) SkyAccent else Color.White.copy(alpha = 0.5f),
                    start = Offset(0f, centerY),
                    end = Offset(activeX, centerY),
                    strokeWidth = trackHeight,
                    cap = StrokeCap.Round,
                )
            }
            if (enabled) {
                drawCircle(
                    color = Color.White,
                    radius = if (isDragging) 7.5.dp.toPx() else 4.5.dp.toPx(),
                    center = Offset(activeX, centerY),
                )
            }
        }
    }
}

@Composable
private fun TikTokActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    highlightBg: Boolean = false,
    iconScale: Float = 1f,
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
                modifier = Modifier
                    .size(23.dp)
                    .scale(iconScale),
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

private data class DoubleTapHeartBurst(
    val id: Long,
    val offset: Offset,
    val rotationDeg: Float,
)

@Composable
private fun DoubleTapHeartBurstOverlay(
    burst: DoubleTapHeartBurst,
    onFinished: () -> Unit,
) {
    val scale = remember(burst.id) { Animatable(0.35f) }
    val alpha = remember(burst.id) { Animatable(1f) }
    val floatUpPx = remember(burst.id) { Animatable(0f) }
    val heartSizeDp = 96.dp
    val density = androidx.compose.ui.platform.LocalDensity.current
    val halfHeartPx = with(density) { (heartSizeDp / 2).toPx() }
    val risePx = with(density) { 54.dp.toPx() }

    LaunchedEffect(burst.id) {
        launch {
            scale.animateTo(
                targetValue = 1.18f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
            scale.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 120),
            )
        }
        delay(260L)
        launch {
            floatUpPx.animateTo(
                targetValue = -risePx,
                animationSpec = tween(durationMillis = 420),
            )
        }
        alpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 420),
        )
        onFinished()
    }

    Icon(
        imageVector = Icons.Default.Favorite,
        contentDescription = null,
        tint = RoseDanger,
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (burst.offset.x - halfHeartPx).roundToInt(),
                    y = (burst.offset.y - halfHeartPx + floatUpPx.value).roundToInt(),
                )
            }
            .size(heartSizeDp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = burst.rotationDeg
                this.alpha = alpha.value
            },
    )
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
