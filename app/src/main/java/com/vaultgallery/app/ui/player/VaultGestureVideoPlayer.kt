package com.vaultgallery.app.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenLockRotation
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.MediaSession
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.vaultgallery.app.AppContainer
import com.vaultgallery.app.R
import com.vaultgallery.app.VaultGalleryApp
import com.vaultgallery.app.data.MediaBookmarkEntity
import com.vaultgallery.app.data.SubtitleBgPreset
import com.vaultgallery.app.data.SubtitleColorPreset
import com.vaultgallery.app.data.SubtitleSizePreset
import com.vaultgallery.app.data.VaultSettingsState
import com.vaultgallery.app.data.VideoPlaybackPref
import com.vaultgallery.app.media.VaultEncryptedDataSource
import com.vaultgallery.app.media.VaultExoPlayerFactory
import com.vaultgallery.app.media.VaultRemoteRangeDataSource
import com.vaultgallery.app.media.VideoSpritePreviewManager
import com.vaultgallery.app.ui.screens.formatDuration
import com.vaultgallery.app.ui.theme.GlassBorder
import com.vaultgallery.app.ui.theme.IndigoGlow
import com.vaultgallery.app.ui.theme.InfoCyan
import com.vaultgallery.app.ui.theme.RoseDanger
import com.vaultgallery.app.ui.theme.SkyAccent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs

sealed interface VideoPlaybackSource {
    data class LocalEncrypted(val mediaId: String, val file: File) : VideoPlaybackSource
    data class CloudEncryptedStream(val mediaId: String, val driveFileId: String) : VideoPlaybackSource
    data class LocalPlainFile(val file: File) : VideoPlaybackSource
}

data class QueueEntry(
    val id: String,
    val title: String,
    val durationMs: Long,
    val isCurrent: Boolean,
)

enum class RepeatPolicy(val label: String) {
    REPEAT_ONE("单曲循环"),
    PLAY_NEXT("顺序连播"),
    STOP_AT_END("播完暂停"),
}

enum class DecoderMode(val label: String) {
    AUTO("自动"),
    HARDWARE_ONLY("硬解优先"),
    EXTENSION_PREFER("扩展/软解兜底"),
}

enum class SleepTimerPreset(val label: String, val minutes: Int) {
    OFF("关闭", 0),
    MIN_15("15分钟", 15),
    MIN_30("30分钟", 30),
    MIN_60("60分钟", 60),
    END_OF_VIDEO("播完本片", -1),
}

private enum class ActiveSheet {
    NONE,
    SPEED,
    SUBTITLE,
    AUDIO,
    MORE,
    QUEUE,
    BOOKMARKS,
}

private enum class ActiveGestureMode {
    NONE,
    HORIZONTAL_SEEK,
    VERTICAL_BRIGHTNESS,
    VERTICAL_VOLUME,
    LONG_PRESS_SPEED,
    PINCH_ZOOM,
}

private enum class TapZone { LEFT, CENTER, RIGHT }

private val SPEED_STEPS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)

@OptIn(UnstableApi::class)
@Composable
@kotlin.OptIn(ExperimentalMaterial3Api::class)
fun VaultGestureVideoPlayer(
    title: String,
    source: VideoPlaybackSource,
    container: AppContainer,
    settings: VaultSettingsState,
    initialPositionMs: Long = 0L,
    hasPrevious: Boolean = false,
    hasNext: Boolean = false,
    queueEntries: List<QueueEntry> = emptyList(),
    onSelectQueueIndex: (Int) -> Unit = {},
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onBack: () -> Unit,
    onPanicLock: () -> Unit,
    onSavePosition: (positionMs: Long, durationMs: Long) -> Unit = { _, _ -> },
    onCaptureFrame: ((positionMs: Long) -> Unit)? = null,
    bookmarks: List<MediaBookmarkEntity> = emptyList(),
    onAddBookmark: ((positionMs: Long, label: String) -> Unit)? = null,
    onDeleteBookmark: ((String) -> Unit)? = null,
    onSetCoverFrame: ((positionMs: Long) -> Unit)? = null,
    onFindSimilar: (() -> Unit)? = null,
    onUpdateSubtitleSize: (SubtitleSizePreset) -> Unit = {},
    onUpdateSubtitleColor: (SubtitleColorPreset) -> Unit = {},
    onUpdateSubtitleBg: (SubtitleBgPreset) -> Unit = {},
    onUpdateSubtitleOutline: (Boolean) -> Unit = {},
    onDismissGestureHint: () -> Unit = {},
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    extraTopActions: @Composable RowScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val vaultApp = context.applicationContext as? VaultGalleryApp
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    // Recompute PiP state on configuration changes
    val configuration = LocalConfiguration.current
    val isInPipMode = remember(configuration, activity) {
        activity?.isInPictureInPictureMode == true
    }

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    // Decoder mode, external subtitle, subtitle offset, audio loudness boost, and sleep timer states
    var decoderMode by remember { mutableStateOf(DecoderMode.AUTO) }
    var externalSubtitleUri by remember(source) { mutableStateOf<Uri?>(null) }
    var subtitleOffsetMs by remember(source) { mutableLongStateOf(0L) }
    var audioBoostPercent by remember { mutableIntStateOf(100) } // 100..200%
    var sleepTimerPreset by remember { mutableStateOf(SleepTimerPreset.OFF) }
    var sleepRemainingSec by remember { mutableIntStateOf(0) }
    var pendingReloadPosMs by remember(source) { mutableLongStateOf(initialPositionMs) }
    // A-B Loop state (reset when switching videos)
    var loopStartMs by remember(source) { mutableLongStateOf(-1L) }
    var loopEndMs by remember(source) { mutableLongStateOf(-1L) }
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var bookmarkDraftPosMs by remember { mutableLongStateOf(0L) }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        (context.applicationContext as? VaultGalleryApp)?.suppressAutoLock?.set(false)
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            externalSubtitleUri = uri
        }
    }

    // Build ExoPlayer with shared low-latency LoadControl, async MediaCodec queueing & decoder fallback
    val player = remember(source, decoderMode) {
        val factory = when (source) {
            is VideoPlaybackSource.LocalEncrypted -> VaultEncryptedDataSource.Factory(container.session)
            is VideoPlaybackSource.CloudEncryptedStream -> VaultRemoteRangeDataSource.Factory(
                session = container.session,
                authManager = container.driveAuthManager,
                driveClient = container.driveClient,
                chunkCache = container.encryptedChunkCache,
            )
            is VideoPlaybackSource.LocalPlainFile -> DefaultDataSource.Factory(context)
        }
        val extMode = when (decoderMode) {
            DecoderMode.AUTO -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            DecoderMode.HARDWARE_ONLY -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
            DecoderMode.EXTENSION_PREFER -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        }
        VaultExoPlayerFactory.createPlayer(
            context = context,
            extensionMode = extMode,
            isCloudStream = source is VideoPlaybackSource.CloudEncryptedStream,
            mediaSourceFactory = ProgressiveMediaSource.Factory(
                factory,
                VaultExoPlayerFactory.createExtractorsFactory(),
            ),
        )
    }

    // Attach Media3 MediaSession for Bluetooth / wired headphone hardware media controls
    DisposableEffect(player) {
        val mediaSession = runCatching {
            MediaSession.Builder(context, player)
                .setId("vault_player_${System.identityHashCode(player)}")
                .build()
        }.getOrNull()
        onDispose {
            runCatching { mediaSession?.release() }
        }
    }

    // Audio Loudness Booster (100% -> 200%, safely released on dispose)
    DisposableEffect(player, audioBoostPercent) {
        val enhancer = if (audioBoostPercent > 100 && player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            runCatching {
                LoudnessEnhancer(player.audioSessionId).apply {
                    val gainMb = ((audioBoostPercent - 100) * 15).coerceIn(0, 1500)
                    setTargetGain(gainMb)
                    enabled = true
                }
            }.getOrNull()
        } else null
        onDispose {
            runCatching {
                enhancer?.enabled = false
                enhancer?.release()
            }
        }
    }

    // Encrypted RAM-only sprite preview frames for timeline scrubbing (lazily loaded on scrub)
    var spriteFrames by remember(source) { mutableStateOf<List<Bitmap>>(emptyList()) }

    DisposableEffect(source) {
        onDispose {
            spriteFrames.forEach { runCatching { it.recycle() } }
            spriteFrames = emptyList()
        }
    }

    // Extra safety: explicitly pause on ACTION_AUDIO_BECOMING_NOISY (headphone unplug)
    DisposableEffect(context, player) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                    player.pause()
                }
            }
        }
        context.registerReceiver(receiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // Per-video stable key for remembering orientation, aspect ratio & speed
    val videoPrefKey = remember(source) {
        when (source) {
            is VideoPlaybackSource.LocalEncrypted -> "vault:${source.mediaId}"
            is VideoPlaybackSource.CloudEncryptedStream -> "vault:${source.mediaId}"
            is VideoPlaybackSource.LocalPlainFile -> "seal:${source.file.absolutePath}"
        }
    }

    // Player reactive state
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var isEnded by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(initialPositionMs) }
    var bufferedPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var videoFormat by remember(source) { mutableStateOf<Format?>(null) }
    var audioFormat by remember(source) { mutableStateOf<Format?>(null) }
    var currentTracks by remember(source) { mutableStateOf(Tracks.EMPTY) }

    // UI & control state
    var controlsVisible by remember { mutableStateOf(true) }
    var isGestureLocked by remember { mutableStateOf(false) }
    var showUnlockButton by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    var showCodecDialog by remember { mutableStateOf(false) }
    var normalSpeed by remember(source) { mutableFloatStateOf(1.0f) }
    var isLongPressSpeedActive by remember { mutableStateOf(false) }
    var resizeMode by remember(source) { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var repeatPolicy by remember { mutableStateOf(RepeatPolicy.REPEAT_ONE) }
    var isLandscapeForced by remember(source) { mutableStateOf(false) }
    var hasSavedPrefForVideo by remember(source) { mutableStateOf(false) }
    var resumeBannerText by remember { mutableStateOf<String?>(null) }

    // Pinch zoom & pan
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var zoomOffset by remember { mutableStateOf(Offset.Zero) }

    // Gesture HUD state
    var brightnessLevel by remember { mutableFloatStateOf(-1f) }
    var showBrightnessHud by remember { mutableStateOf(false) }
    var volumeLevel by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat()
        )
    }
    var showVolumeHud by remember { mutableStateOf(false) }
    var seekHudTargetMs by remember { mutableLongStateOf(-1L) }
    var seekHudDeltaMs by remember { mutableLongStateOf(0L) }
    var doubleTapDeltaSec by remember { mutableIntStateOf(0) }
    var doubleTapSide by remember { mutableStateOf<TapZone?>(null) }
    var isScrubbingSlider by remember { mutableStateOf(false) }
    var sliderPositionMs by remember { mutableLongStateOf(0L) }
    var boundPlayerView by remember { mutableStateOf<PlayerView?>(null) }
    var isExiting by remember { mutableStateOf(false) }
    var positionSavedOnExit by remember(source) { mutableStateOf(false) }

    // Lazily load/generate scrub preview sprite frames ONLY when user actually starts scrubbing
    // (avoids competing with ExoPlayer hardware decode on open & prevents teardown stalls on quick exit)
    val isScrubbingOrSeeking = isScrubbingSlider || seekHudTargetMs >= 0L
    LaunchedEffect(source, isScrubbingOrSeeking) {
        if (!isScrubbingOrSeeking || spriteFrames.isNotEmpty() || isExiting) return@LaunchedEffect
        spriteFrames = when (source) {
            is VideoPlaybackSource.LocalEncrypted -> {
                val spriteFile = container.repository.getEncryptedSpriteFile(source.mediaId)
                VideoSpritePreviewManager.loadOrGenerateForEncryptedVideo(
                    encryptedVideoFile = source.file,
                    spriteFile = spriteFile,
                    session = container.session,
                )
            }
            is VideoPlaybackSource.LocalPlainFile -> {
                VideoSpritePreviewManager.generateForPlainVideo(source.file)
            }
            is VideoPlaybackSource.CloudEncryptedStream -> emptyList()
        }
    }

    val latestOnNext by rememberUpdatedState(onNext)
    val latestHasNext by rememberUpdatedState(hasNext)
    val latestRepeatPolicy by rememberUpdatedState(repeatPolicy)
    val latestOnSavePosition by rememberUpdatedState(onSavePosition)
    val latestOnBack by rememberUpdatedState(onBack)
    val latestSettings by rememberUpdatedState(settings)

    fun exitPlayer() {
        if (isExiting) return
        isExiting = true
        val finalPos = player.currentPosition.coerceAtLeast(0L)
        val finalDur = player.duration.coerceAtLeast(0L)
        positionSavedOnExit = true
        // Stop playback asynchronously immediately so MediaCodec & DataSource release in the background
        // during the NavHost fade transition instead of blocking the main thread inside onDispose.
        player.playWhenReady = false
        player.volume = 0f
        player.pause()
        player.stop()
        // Restore system bars & window state upfront so returning to the library grid doesn't stutter/jump.
        activity?.let { act ->
            if (brightnessLevel >= 0f) {
                val attrs = act.window.attributes
                if (attrs.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                    attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    act.window.attributes = attrs
                }
            }
            if (act.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            WindowCompat.getInsetsController(act.window, act.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
        latestOnSavePosition(finalPos, finalDur)
        latestOnBack()
    }

    fun persistCurrentPlaybackPref(
        landscape: Boolean = isLandscapeForced,
        resize: Int = resizeMode,
        speed: Float = normalSpeed,
    ) {
        hasSavedPrefForVideo = true
        coroutineScope.launch {
            container.preferences.saveVideoPlaybackPref(
                videoKey = videoPrefKey,
                pref = VideoPlaybackPref(
                    isLandscape = landscape,
                    resizeMode = resize,
                    speed = speed,
                ),
            )
        }
    }

    // Press Back in Landscape -> exit Landscape to Portrait first; in Portrait -> graceful smooth exit
    BackHandler(enabled = !isInPipMode) {
        if (isLandscapeForced) {
            isLandscapeForced = false
            if (activity?.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            persistCurrentPlaybackPref(landscape = false)
        } else {
            exitPlayer()
        }
    }

    // Restore per-video orientation/resize/speed, defaulting strictly to Portrait
    LaunchedEffect(source, activity) {
        val saved = container.preferences.getVideoPlaybackPref(videoPrefKey)
        if (saved != null) {
            hasSavedPrefForVideo = true
            isLandscapeForced = saved.isLandscape
            resizeMode = saved.resizeMode
            normalSpeed = saved.speed
            player.setPlaybackSpeed(saved.speed)
            val targetOrientation = if (saved.isLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            if (activity != null && activity.requestedOrientation != targetOrientation) {
                activity.requestedOrientation = targetOrientation
            }
        } else {
            hasSavedPrefForVideo = false
            isLandscapeForced = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            normalSpeed = 1.0f
            player.setPlaybackSpeed(1.0f)
            if (activity != null && activity.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
    }

    // Load media item (with optional external subtitle & time-offset sync) & resume position
    LaunchedEffect(player, source, externalSubtitleUri, subtitleOffsetMs) {
        val uri = when (source) {
            is VideoPlaybackSource.LocalEncrypted -> Uri.fromFile(source.file)
            is VideoPlaybackSource.CloudEncryptedStream ->
                VaultRemoteRangeDataSource.buildCloudUri(source.mediaId, source.driveFileId)
            is VideoPlaybackSource.LocalPlainFile -> Uri.fromFile(source.file)
        }
        val videoFactory: DataSource.Factory = when (source) {
            is VideoPlaybackSource.LocalEncrypted -> VaultEncryptedDataSource.Factory(container.session)
            is VideoPlaybackSource.CloudEncryptedStream -> VaultRemoteRangeDataSource.Factory(
                session = container.session,
                authManager = container.driveAuthManager,
                driveClient = container.driveClient,
                chunkCache = container.encryptedChunkCache,
            )
            is VideoPlaybackSource.LocalPlainFile -> DefaultDataSource.Factory(context)
        }
        val resumeTargetMs = if (player.currentPosition > 2_000L) player.currentPosition else pendingReloadPosMs
        playbackError = null
        isEnded = false
        val extSub = externalSubtitleUri
        val autoSidecarSub: Pair<Uri, DataSource.Factory>? = if (extSub == null) {
            when (source) {
                is VideoPlaybackSource.LocalEncrypted -> {
                    val subBytes = container.repository.loadDecryptedSubtitleBytes(source.mediaId)
                    if (subBytes != null && subBytes.isNotEmpty()) {
                        val syntheticUri = Uri.parse("vault-sub://${source.mediaId}.srt")
                        syntheticUri to DataSource.Factory { ByteArrayDataSource(subBytes) }
                    } else null
                }
                is VideoPlaybackSource.CloudEncryptedStream -> {
                    val subBytes = container.repository.loadDecryptedSubtitleBytes(source.mediaId)
                    if (subBytes != null && subBytes.isNotEmpty()) {
                        val syntheticUri = Uri.parse("vault-sub://${source.mediaId}.srt")
                        syntheticUri to DataSource.Factory { ByteArrayDataSource(subBytes) }
                    } else null
                }
                is VideoPlaybackSource.LocalPlainFile -> {
                    val parent = source.file.parentFile
                    val stem = source.file.nameWithoutExtension
                    val sibling = parent?.listFiles()?.firstOrNull { f ->
                        f.isFile && f.name.startsWith(stem) &&
                            (f.extension.equals("srt", true) || f.extension.equals("vtt", true))
                    }
                    sibling?.let { Uri.fromFile(it) to DefaultDataSource.Factory(context) }
                }
            }
        } else null

        if (extSub != null) {
            val mime = guessSubtitleMimeType(extSub.toString())
            val effectiveSubUri = if (subtitleOffsetMs != 0L) {
                buildShiftedSubtitleTempUri(context, extSub, subtitleOffsetMs, mime) ?: extSub
            } else extSub
            val subConfig = MediaItem.SubtitleConfiguration.Builder(effectiveSubUri)
                .setMimeType(mime)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .setLabel(if (subtitleOffsetMs == 0L) "外挂字幕" else "外挂字幕 (${if (subtitleOffsetMs > 0) "+" else ""}${subtitleOffsetMs}ms)")
                .build()
            val mediaItem = MediaItem.Builder()
                .setUri(uri)
                .setSubtitleConfigurations(listOf(subConfig))
                .build()
            val routingFactory = SubtitleRoutingDataSourceFactory(
                videoFactory = videoFactory,
                subtitleFactory = DefaultDataSource.Factory(context),
                subtitleUri = effectiveSubUri,
            )
            val extractorsFactory = VaultExoPlayerFactory.createExtractorsFactory()
            val mergedSource = DefaultMediaSourceFactory(routingFactory, extractorsFactory).createMediaSource(mediaItem)
            player.setMediaSource(mergedSource)
        } else if (autoSidecarSub != null) {
            val (subUri, subFactory) = autoSidecarSub
            val mime = guessSubtitleMimeType(subUri.toString())
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mime)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .setLabel("自动匹配双语字幕")
                .build()
            val mediaItem = MediaItem.Builder()
                .setUri(uri)
                .setSubtitleConfigurations(listOf(subConfig))
                .build()
            val routingFactory = SubtitleRoutingDataSourceFactory(
                videoFactory = videoFactory,
                subtitleFactory = subFactory,
                subtitleUri = subUri,
            )
            val extractorsFactory = VaultExoPlayerFactory.createExtractorsFactory()
            val mergedSource = DefaultMediaSourceFactory(routingFactory, extractorsFactory).createMediaSource(mediaItem)
            player.setMediaSource(mergedSource)
        } else {
            player.setMediaItem(MediaItem.fromUri(uri))
        }
        player.prepare()
        if (resumeTargetMs > 2_000L) {
            player.seekTo(resumeTargetMs)
            if (resumeTargetMs == initialPositionMs && extSub == null) {
                resumeBannerText = "已续播至 ${formatDuration(resumeTargetMs)}"
            }
        }
        player.playWhenReady = true
    }

    LaunchedEffect(resumeBannerText) {
        if (resumeBannerText != null) {
            delay(4_000)
            resumeBannerText = null
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepTimerPreset, player) {
        if (sleepTimerPreset.minutes > 0) {
            sleepRemainingSec = sleepTimerPreset.minutes * 60
            while (sleepRemainingSec > 0) {
                delay(1_000L)
                sleepRemainingSec--
            }
            player.pause()
            sleepTimerPreset = SleepTimerPreset.OFF
            resumeBannerText = "睡眠定时已到，已自动暂停播放"
        } else {
            sleepRemainingSec = 0
        }
    }

    // ExoPlayer listener
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) isEnded = false
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
                videoFormat = player.videoFormat
                audioFormat = player.audioFormat
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = player.duration.coerceAtLeast(0L)
                    videoFormat = player.videoFormat
                    audioFormat = player.audioFormat
                    isEnded = false
                }
                if (playbackState == Player.STATE_ENDED) {
                    latestOnSavePosition(0L, player.duration.coerceAtLeast(0L))
                    if (sleepTimerPreset == SleepTimerPreset.END_OF_VIDEO) {
                        sleepTimerPreset = SleepTimerPreset.OFF
                        isEnded = true
                        controlsVisible = true
                        resumeBannerText = "本片已播完，睡眠定时自动暂停"
                        return
                    }
                    when (latestRepeatPolicy) {
                        RepeatPolicy.REPEAT_ONE -> {
                            player.seekTo(0L)
                            player.play()
                        }
                        RepeatPolicy.PLAY_NEXT -> {
                            if (latestHasNext) {
                                latestOnNext()
                            } else {
                                isEnded = true
                                controlsVisible = true
                            }
                        }
                        RepeatPolicy.STOP_AT_END -> {
                            isEnded = true
                            controlsVisible = true
                        }
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (latestSettings.autoRotateVideo && !hasSavedPrefForVideo && activity != null && !isLandscapeForced) {
                    if (videoSize.width > videoSize.height && videoSize.width > 0) {
                        isLandscapeForced = true
                        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage ?: "视频解码或读取失败"
                controlsVisible = true
            }
        }
        player.addListener(listener)

        onDispose {
            if (!positionSavedOnExit) {
                latestOnSavePosition(player.currentPosition.coerceAtLeast(0L), player.duration.coerceAtLeast(0L))
            }
            player.removeListener(listener)
            boundPlayerView?.player = null
            player.clearVideoSurface()
            player.release()
        }
    }

    // Restore brightness, portrait orientation, and system bars when leaving player
    DisposableEffect(activity) {
        onDispose {
            activity?.let { act ->
                val attrs = act.window.attributes
                if (attrs.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                    attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    act.window.attributes = attrs
                }
                if (act.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                    act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
                if (!isExiting) {
                    val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
                    insetsController.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    // Edge-to-edge immersive system bars
    LaunchedEffect(controlsVisible, activity, isInPipMode, isExiting) {
        if (isInPipMode || isExiting) return@LaunchedEffect
        activity?.let { act ->
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (controlsVisible) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Poll playback position & periodically persist resume checkpoint
    LaunchedEffect(player, isExiting) {
        if (isExiting) return@LaunchedEffect
        var tick = 0
        while (true) {
            if (!isScrubbingSlider) {
                currentPosMs = player.currentPosition.coerceAtLeast(0L)
                bufferedPosMs = player.bufferedPosition.coerceAtLeast(0L)
                val d = player.duration
                if (d > 0L) durationMs = d
                // Seamless A-B interval looping
                if (loopStartMs >= 0L && loopEndMs > loopStartMs + 300L && currentPosMs >= loopEndMs) {
                    player.seekTo(loopStartMs)
                    currentPosMs = loopStartMs
                }
            }
            if (tick % 10 == 0 && player.isPlaying && durationMs > 0L) {
                latestOnSavePosition(player.currentPosition.coerceAtLeast(0L), durationMs)
            }
            tick++
            delay(250)
        }
    }

    // Auto-hide controls after 3s while playing (paused when any bottom sheet or scrubbing is active)
    LaunchedEffect(controlsVisible, isPlaying, isScrubbingSlider, activeSheet, isEnded) {
        if (controlsVisible && isPlaying && !isScrubbingSlider && activeSheet == ActiveSheet.NONE && !isEnded) {
            delay(3_000)
            controlsVisible = false
        }
    }

    LaunchedEffect(showUnlockButton) {
        if (showUnlockButton) {
            delay(3_000)
            showUnlockButton = false
        }
    }

    var singleTapJob by remember { mutableStateOf<Job?>(null) }
    var doubleTapClearJob by remember { mutableStateOf<Job?>(null) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapZone by remember { mutableStateOf<TapZone?>(null) }

    val edgeSafeMarginPx = with(density) { 24.dp.toPx() }
    val touchSlopPx = with(density) { 12.dp.toPx() }

    val techSpecSubtitle = remember(videoFormat, source) {
        val vf = videoFormat
        buildString {
            if (vf != null && vf.width > 0 && vf.height > 0) {
                append("${vf.width} × ${vf.height}")
                if (vf.frameRate > 0f) {
                    append(" · ${String.format(Locale.US, "%.0f", vf.frameRate)} FPS")
                }
            }
            if (source is VideoPlaybackSource.CloudEncryptedStream) {
                if (isNotEmpty()) append(" · ")
                append("云端密文流播")
            } else if (source is VideoPlaybackSource.LocalPlainFile) {
                if (isNotEmpty()) append(" · ")
                append("Seal 隐藏目录")
            }
        }
    }

    fun enterPip() {
        val act = activity ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vaultApp?.suppressAutoLock?.set(true)
            val vf = videoFormat
            val aspect = if (vf != null && vf.width > 0 && vf.height > 0) {
                Rational(vf.width.coerceIn(1, 2390), vf.height.coerceIn(1, 1000))
                    .let { r ->
                        val f = r.toFloat()
                        when {
                            f > 2.38f -> Rational(238, 100)
                            f < 0.42f -> Rational(42, 100)
                            else -> r
                        }
                    }
            } else {
                Rational(16, 9)
            }
            runCatching {
                act.enterPictureInPictureMode(
                    PictureInPictureParams.Builder()
                        .setAspectRatio(aspect)
                        .build()
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050608))
    ) {
        // 1. ExoPlayer TextureView Surface (RenderNode-composited: smooth pinch-zoom & zero SurfaceView exit jank!)
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.cinema_texture_player_view, null, false) as PlayerView).apply {
                    this.player = player
                    useController = false
                    this.resizeMode = resizeMode
                    keepScreenOn = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    boundPlayerView = this
                }
            },
            update = { view ->
                if (!isExiting && view.player !== player) {
                    view.player = player
                }
                if (view.resizeMode != resizeMode) {
                    view.resizeMode = resizeMode
                }
                view.keepScreenOn = !isExiting
                view.subtitleView?.apply {
                    setApplyEmbeddedStyles(false)
                    setApplyEmbeddedFontSizes(false)
                    setFractionalTextSize(settings.subtitleSize.fraction)
                    val edgeType = if (settings.subtitleOutlineEnabled) {
                        CaptionStyleCompat.EDGE_TYPE_OUTLINE
                    } else {
                        CaptionStyleCompat.EDGE_TYPE_NONE
                    }
                    setStyle(
                        CaptionStyleCompat(
                            settings.subtitleColor.argb,
                            settings.subtitleBg.argb,
                            AndroidColor.TRANSPARENT,
                            edgeType,
                            AndroidColor.BLACK,
                            null,
                        )
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = zoomScale,
                    scaleY = zoomScale,
                    translationX = zoomOffset.x,
                    translationY = zoomOffset.y,
                ),
        )

        // In PiP mode, render ONLY the clean video surface with zero overlays
        if (isInPipMode) return@Box

        // 2. Unified Gesture Arbitration Overlay (respecting granular settings switches!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(player, isGestureLocked) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val viewW = size.width.toFloat().coerceAtLeast(1f)
                        val viewH = size.height.toFloat().coerceAtLeast(1f)

                        if (down.position.x < edgeSafeMarginPx || down.position.x > viewW - edgeSafeMarginPx) {
                            return@awaitEachGesture
                        }

                        if (isGestureLocked) {
                            do {
                                val ev = awaitPointerEvent()
                            } while (ev.changes.any { it.pressed })
                            showUnlockButton = !showUnlockButton
                            return@awaitEachGesture
                        }

                        val curSettings = latestSettings
                        val startPos = down.position
                        val startTimeMs = System.currentTimeMillis()
                        var mode = ActiveGestureMode.NONE
                        var seekStartPosMs = player.currentPosition.coerceAtLeast(0L)
                        var currentSeekTargetMs = seekStartPosMs
                        val startBrightness = if (brightnessLevel >= 0f) {
                            brightnessLevel
                        } else {
                            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                        }
                        val startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat()

                        while (true) {
                            val elapsed = System.currentTimeMillis() - startTimeMs
                            val waitTimeout = if (
                                curSettings.gestureLongPressEnabled &&
                                mode == ActiveGestureMode.NONE &&
                                elapsed < 300L
                            ) {
                                300L - elapsed
                            } else {
                                null
                            }

                            val event = if (waitTimeout != null) {
                                withTimeoutOrNull(waitTimeout) { awaitPointerEvent() }
                            } else {
                                awaitPointerEvent()
                            }

                            if (event == null) {
                                if (mode == ActiveGestureMode.NONE && curSettings.gestureLongPressEnabled) {
                                    mode = ActiveGestureMode.LONG_PRESS_SPEED
                                    isLongPressSpeedActive = true
                                    player.setPlaybackSpeed(curSettings.longPressSpeed)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                continue
                            }

                            val pressedChanges = event.changes.filter { it.pressed }
                            if (pressedChanges.isEmpty()) break

                            if (pressedChanges.size >= 2) {
                                if (mode == ActiveGestureMode.LONG_PRESS_SPEED) {
                                    isLongPressSpeedActive = false
                                    player.setPlaybackSpeed(normalSpeed)
                                }
                                mode = ActiveGestureMode.PINCH_ZOOM
                                showBrightnessHud = false
                                showVolumeHud = false
                                seekHudTargetMs = -1L

                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val newScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                                zoomScale = newScale
                                zoomOffset = if (newScale > 1.02f) {
                                    Offset(
                                        x = (zoomOffset.x + panChange.x).coerceIn(-viewW * 0.6f, viewW * 0.6f),
                                        y = (zoomOffset.y + panChange.y).coerceIn(-viewH * 0.6f, viewH * 0.6f),
                                    )
                                } else {
                                    Offset.Zero
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                continue
                            }

                            val change = pressedChanges.first()
                            val totalDx = change.position.x - startPos.x
                            val totalDy = change.position.y - startPos.y

                            if (mode == ActiveGestureMode.NONE) {
                                if (abs(totalDx) > touchSlopPx || abs(totalDy) > touchSlopPx) {
                                    mode = when {
                                        abs(totalDx) > abs(totalDy) * 1.25f && curSettings.gestureSeekEnabled -> {
                                            seekStartPosMs = player.currentPosition.coerceAtLeast(0L)
                                            ActiveGestureMode.HORIZONTAL_SEEK
                                        }
                                        startPos.x < viewW * 0.42f && curSettings.gestureBrightnessEnabled -> {
                                            ActiveGestureMode.VERTICAL_BRIGHTNESS
                                        }
                                        startPos.x > viewW * 0.58f && curSettings.gestureVolumeEnabled -> {
                                            ActiveGestureMode.VERTICAL_VOLUME
                                        }
                                        else -> ActiveGestureMode.NONE
                                    }
                                }
                            }

                            when (mode) {
                                ActiveGestureMode.HORIZONTAL_SEEK -> {
                                    val totalDur = player.duration.coerceAtLeast(0L)
                                    if (totalDur > 0L) {
                                        val spanMs = minOf(maxOf(totalDur, 30_000L), 180_000L)
                                        val deltaMs = ((totalDx / viewW) * spanMs).toLong()
                                        currentSeekTargetMs = (seekStartPosMs + deltaMs).coerceIn(0L, totalDur)
                                        seekHudTargetMs = currentSeekTargetMs
                                        seekHudDeltaMs = currentSeekTargetMs - seekStartPosMs
                                    }
                                    change.consume()
                                }
                                ActiveGestureMode.VERTICAL_BRIGHTNESS -> {
                                    val delta = -totalDy / (viewH * 0.65f)
                                    val target = (startBrightness + delta).coerceIn(0.02f, 1.0f)
                                    brightnessLevel = target
                                    showBrightnessHud = true
                                    activity?.let { act ->
                                        val attrs = act.window.attributes
                                        attrs.screenBrightness = target
                                        act.window.attributes = attrs
                                    }
                                    change.consume()
                                }
                                ActiveGestureMode.VERTICAL_VOLUME -> {
                                    val delta = -totalDy / (viewH * 0.65f)
                                    val target = (startVolume + delta).coerceIn(0f, 1f)
                                    volumeLevel = target
                                    showVolumeHud = true
                                    val volIndex = (target * maxVolume).toInt().coerceIn(0, maxVolume)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volIndex, 0)
                                    change.consume()
                                }
                                ActiveGestureMode.PINCH_ZOOM -> {
                                    if (zoomScale > 1.02f) {
                                        val pan = event.calculatePan()
                                        zoomOffset = Offset(
                                            x = (zoomOffset.x + pan.x).coerceIn(-viewW * 0.6f, viewW * 0.6f),
                                            y = (zoomOffset.y + pan.y).coerceIn(-viewH * 0.6f, viewH * 0.6f),
                                        )
                                        change.consume()
                                    }
                                }
                                else -> Unit
                            }
                        }

                        when (mode) {
                            ActiveGestureMode.LONG_PRESS_SPEED -> {
                                isLongPressSpeedActive = false
                                player.setPlaybackSpeed(normalSpeed)
                            }
                            ActiveGestureMode.HORIZONTAL_SEEK -> {
                                if (seekHudTargetMs >= 0L) {
                                    player.seekTo(seekHudTargetMs)
                                    currentPosMs = seekHudTargetMs
                                }
                                seekHudTargetMs = -1L
                            }
                            ActiveGestureMode.VERTICAL_BRIGHTNESS -> showBrightnessHud = false
                            ActiveGestureMode.VERTICAL_VOLUME -> showVolumeHud = false
                            ActiveGestureMode.NONE -> {
                                val now = System.currentTimeMillis()
                                val zone = when {
                                    startPos.x < viewW * 0.35f -> TapZone.LEFT
                                    startPos.x > viewW * 0.65f -> TapZone.RIGHT
                                    else -> TapZone.CENTER
                                }
                                val isDoubleTap = (now - lastTapTimeMs) < 280L && lastTapZone == zone
                                lastTapTimeMs = now
                                lastTapZone = zone

                                if (isDoubleTap) {
                                    singleTapJob?.cancel()
                                    val stepSec = curSettings.doubleTapSeekSeconds
                                    when (zone) {
                                        TapZone.LEFT -> {
                                            val target = (player.currentPosition - stepSec * 1000L).coerceAtLeast(0L)
                                            player.seekTo(target)
                                            currentPosMs = target
                                            doubleTapSide = TapZone.LEFT
                                            doubleTapDeltaSec = if (doubleTapDeltaSec < 0) doubleTapDeltaSec - stepSec else -stepSec
                                            doubleTapClearJob?.cancel()
                                            doubleTapClearJob = coroutineScope.launch {
                                                delay(750)
                                                doubleTapSide = null
                                                doubleTapDeltaSec = 0
                                            }
                                        }
                                        TapZone.RIGHT -> {
                                            val maxDur = player.duration.coerceAtLeast(0L)
                                            val target = (player.currentPosition + stepSec * 1000L)
                                                .let { if (maxDur > 0L) minOf(it, maxDur) else it }
                                            player.seekTo(target)
                                            currentPosMs = target
                                            doubleTapSide = TapZone.RIGHT
                                            doubleTapDeltaSec = if (doubleTapDeltaSec > 0) doubleTapDeltaSec + stepSec else stepSec
                                            doubleTapClearJob?.cancel()
                                            doubleTapClearJob = coroutineScope.launch {
                                                delay(750)
                                                doubleTapSide = null
                                                doubleTapDeltaSec = 0
                                            }
                                        }
                                        TapZone.CENTER -> {
                                            if (player.isPlaying) player.pause() else player.play()
                                        }
                                    }
                                } else {
                                    singleTapJob?.cancel()
                                    singleTapJob = coroutineScope.launch {
                                        delay(260)
                                        controlsVisible = !controlsVisible
                                    }
                                }
                            }
                            ActiveGestureMode.PINCH_ZOOM -> Unit
                        }
                    }
                }
        )

        // 3. Buffering / Error / Ended States (Section 6 state clarity)
        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(
                color = SkyAccent,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (playbackError != null) {
            Surface(
                color = Color(0xE6141821),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("视频播放异常", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(playbackError!!, color = Color(0xFFA7AFBF), fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { showCodecDialog = true }) {
                            Text("查看编码信息", color = Color.White)
                        }
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoGlow),
                            onClick = {
                                playbackError = null
                                player.prepare()
                                player.play()
                            },
                        ) {
                            Text("重试播放", color = Color.White)
                        }
                    }
                }
            }
        }

        if (isEnded && playbackError == null) {
            Surface(
                color = Color(0xE6141821),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("播放已结束", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = {
                            isEnded = false
                            player.seekTo(0L)
                            player.play()
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("重播", color = Color.White)
                        }
                        if (hasNext) {
                            Button(
                                colors = ButtonDefaults.buttonColors(containerColor = IndigoGlow),
                                onClick = onNext,
                            ) {
                                Text("下一集", color = Color.White)
                            }
                        }
                        TextButton(onClick = { exitPlayer() }) {
                            Text("返回", color = Color(0xFFA7AFBF))
                        }
                    }
                }
            }
        }

        // 4. Floating Gesture HUDs
        AnimatedVisibility(
            visible = isLongPressSpeedActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp),
        ) {
            Surface(
                color = Color(0xD9141821),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.FastForward, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${settings.longPressSpeed}x 倍速播放中", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        if (showBrightnessHud) {
            GestureProgressHud(
                icon = Icons.Default.Brightness6,
                label = "亮度 ${(brightnessLevel * 100).toInt()}%",
                progress = brightnessLevel.coerceIn(0f, 1f),
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (showVolumeHud) {
            GestureProgressHud(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                label = "音量 ${(volumeLevel * 100).toInt()}%",
                progress = volumeLevel.coerceIn(0f, 1f),
                modifier = Modifier.align(Alignment.Center),
            )
        }

        val activeScrubTargetMs = when {
            seekHudTargetMs >= 0L -> seekHudTargetMs
            isScrubbingSlider -> sliderPositionMs
            else -> -1L
        }
        if (activeScrubTargetMs >= 0L) {
            val previewBitmap = remember(activeScrubTargetMs, durationMs, spriteFrames) {
                if (spriteFrames.isEmpty() || durationMs <= 0L) null
                else {
                    val ratio = (activeScrubTargetMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 0.999f)
                    val idx = (ratio * spriteFrames.size).toInt().coerceIn(0, spriteFrames.lastIndex)
                    spriteFrames[idx]
                }
            }
            Surface(
                color = Color(0xE6141821),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (previewBitmap != null && !previewBitmap.isRecycled) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "预览帧",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(196.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = "${formatDuration(activeScrubTargetMs)} / ${formatDuration(durationMs)}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                    if (seekHudTargetMs >= 0L) {
                        val sign = if (seekHudDeltaMs >= 0L) "+" else "-"
                        Text("$sign${formatDuration(abs(seekHudDeltaMs))}", color = SkyAccent, fontSize = 13.sp)
                    }
                }
            }
        }

        if (doubleTapSide != null && doubleTapDeltaSec != 0) {
            val align = if (doubleTapSide == TapZone.LEFT) Alignment.CenterStart else Alignment.CenterEnd
            Surface(
                color = Color(0xCC141821),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .align(align)
                    .padding(horizontal = 36.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (doubleTapDeltaSec < 0) Icons.Default.FastRewind else Icons.Default.FastForward,
                        contentDescription = null,
                        tint = SkyAccent,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (doubleTapDeltaSec > 0) "+${doubleTapDeltaSec}s" else "${doubleTapDeltaSec}s",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Resume toast pill
        AnimatedVisibility(
            visible = resumeBannerText != null && !isGestureLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 16.dp, bottom = 136.dp),
        ) {
            Surface(
                color = Color(0xE0141821),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.clickable {
                    player.seekTo(0L)
                    currentPosMs = 0L
                    resumeBannerText = null
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(resumeBannerText.orEmpty(), color = Color.White, fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("从头播放", color = SkyAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 5. Gesture-Locked Unlock Pill
        AnimatedVisibility(
            visible = isGestureLocked && showUnlockButton,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 20.dp),
        ) {
            Surface(
                color = Color(0xE0141821),
                shape = CircleShape,
                border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.5f)),
                modifier = Modifier.clickable {
                    isGestureLocked = false
                    showUnlockButton = false
                    controlsVisible = true
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = "解锁触控", tint = SkyAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("点击解锁手势", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        // 6. Main Control Overlay (Top Bar + Golden Center 3 Controls + Bottom Progress & 5-Tool Bar)
        AnimatedVisibility(
            visible = controlsVisible && !isGestureLocked && playbackError == null && !isEnded,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar (Section 5.2)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.84f), Color.Transparent))
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { exitPlayer() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "退出播放器", tint = Color.White)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showCodecDialog = true }
                            .padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 15.sp,
                        )
                        if (techSpecSubtitle.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (source is VideoPlaybackSource.CloudEncryptedStream) {
                                    Icon(Icons.Default.Cloud, contentDescription = null, tint = InfoCyan, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = techSpecSubtitle,
                                    color = if (source is VideoPlaybackSource.CloudEncryptedStream) InfoCyan else Color(0xFFA7AFBF),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    IconButton(onClick = onPanicLock, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Security, contentDescription = "紧急锁屏", tint = SkyAccent)
                    }
                    extraTopActions()
                }

                // Center Golden 3 Controls (Section 5.3: Rewind - Play/Pause 64dp - Forward)
                if (!isBuffering) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                val t = (player.currentPosition - settings.doubleTapSeekSeconds * 1000L).coerceAtLeast(0L)
                                player.seekTo(t)
                                currentPosMs = t
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.Black.copy(alpha = 0.48f), CircleShape),
                        ) {
                            Icon(Icons.Default.Replay10, contentDescription = "后退", tint = Color.White, modifier = Modifier.size(28.dp))
                        }

                        IconButton(
                            onClick = { if (player.isPlaying) player.pause() else player.play() },
                            modifier = Modifier
                                .size(64.dp)
                                .background(IndigoGlow.copy(alpha = 0.88f), CircleShape)
                                .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "暂停" else "播放",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                val maxDur = player.duration.coerceAtLeast(0L)
                                val t = (player.currentPosition + settings.doubleTapSeekSeconds * 1000L)
                                    .let { if (maxDur > 0L) minOf(it, maxDur) else it }
                                player.seekTo(t)
                                currentPosMs = t
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.Black.copy(alpha = 0.48f), CircleShape),
                        ) {
                            Icon(Icons.Default.Forward10, contentDescription = "前进", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                }

                // Side Quick Lock & Quick Rotate buttons (48dp touch targets)
                IconButton(
                    onClick = {
                        isGestureLocked = true
                        controlsVisible = false
                        showUnlockButton = true
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 12.dp)
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.52f), CircleShape),
                ) {
                    Icon(Icons.Default.Lock, contentDescription = "锁定手势", tint = Color.White)
                }

                IconButton(
                    onClick = {
                        isLandscapeForced = !isLandscapeForced
                        activity?.requestedOrientation = if (isLandscapeForced) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        }
                        persistCurrentPlaybackPref(landscape = isLandscapeForced)
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp)
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.52f), CircleShape),
                ) {
                    Icon(
                        imageVector = if (isLandscapeForced) Icons.Default.ScreenLockRotation else Icons.Default.ScreenRotation,
                        contentDescription = "横竖屏切换",
                        tint = Color.White,
                    )
                }

                // Bottom Progress + 5-Entry Clean Toolbar (Section 5.4 & 5.5)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.90f)))
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    // Quick A-B Loop & Bookmarks pill row above scrubber
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val abLabel = when {
                            loopStartMs < 0L -> "A-B 循环"
                            loopEndMs < 0L -> "A ${formatDuration(loopStartMs)} → 定 B 点"
                            else -> "A-B ${formatDuration(loopStartMs)}–${formatDuration(loopEndMs)} ×"
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (loopStartMs >= 0L) SkyAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(
                                1.dp,
                                if (loopStartMs >= 0L) SkyAccent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.16f),
                            ),
                            modifier = Modifier.clickable {
                                val nowPos = player.currentPosition.coerceAtLeast(0L)
                                when {
                                    loopStartMs < 0L -> {
                                        loopStartMs = nowPos
                                        loopEndMs = -1L
                                    }
                                    loopEndMs < 0L -> {
                                        if (nowPos > loopStartMs + 500L) {
                                            loopEndMs = nowPos
                                            player.seekTo(loopStartMs)
                                        } else {
                                            loopStartMs = -1L
                                            loopEndMs = -1L
                                        }
                                    }
                                    else -> {
                                        loopStartMs = -1L
                                        loopEndMs = -1L
                                    }
                                }
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Repeat, null, tint = if (loopStartMs >= 0L) SkyAccent else Color.White, modifier = Modifier.size(13.dp))
                                Text(abLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }

                        if (onAddBookmark != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (bookmarks.isNotEmpty()) Color(0xFFEAB15B).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(
                                    1.dp,
                                    if (bookmarks.isNotEmpty()) Color(0xFFEAB15B).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f),
                                ),
                                modifier = Modifier.clickable {
                                    if (bookmarks.isNotEmpty()) {
                                        activeSheet = ActiveSheet.BOOKMARKS
                                    } else {
                                        bookmarkDraftPosMs = player.currentPosition.coerceAtLeast(0L)
                                        showAddBookmarkDialog = true
                                    }
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (bookmarks.isNotEmpty()) Icons.Default.Bookmark else Icons.Default.BookmarkAdd,
                                        contentDescription = null,
                                        tint = if (bookmarks.isNotEmpty()) Color(0xFFEAB15B) else Color.White,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (bookmarks.isNotEmpty()) "书签 (${bookmarks.size})" else "加书签",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        if (onSetCoverFrame != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier.clickable {
                                    onSetCoverFrame(player.currentPosition.coerceAtLeast(0L))
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text("设为封面", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }

                    // Prev / Scrubber / Next row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val shownPos = if (isScrubbingSlider) sliderPositionMs else currentPosMs
                        Text(
                            text = formatDuration(shownPos),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Slider(
                            value = if (durationMs > 0L) (shownPos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                            onValueChange = { frac ->
                                isScrubbingSlider = true
                                sliderPositionMs = (frac * durationMs).toLong()
                            },
                            onValueChangeFinished = {
                                player.seekTo(sliderPositionMs)
                                currentPosMs = sliderPositionMs
                                isScrubbingSlider = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = SkyAccent,
                                activeTrackColor = SkyAccent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                        )
                        Text(
                            text = formatDuration(durationMs),
                            color = Color(0xFFA7AFBF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    // Primary Bottom Toolbar Entries: [喜欢] | 倍速 | 字幕 | 音轨 | 比例 | 更多
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onToggleFavorite != null) {
                            val favBounce = remember { Animatable(1f) }
                            LaunchedEffect(isFavorite) {
                                if (isFavorite) {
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
                            BottomPlayerToolButton(
                                icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                label = if (isFavorite) "已喜欢" else "喜欢",
                                highlighted = isFavorite,
                                highlightColor = RoseDanger,
                                iconScale = favBounce.value,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleFavorite()
                                },
                            )
                        }
                        BottomPlayerToolButton(
                            icon = Icons.Default.Speed,
                            label = if (abs(normalSpeed - 1f) < 0.01f) "倍速" else "${normalSpeed}x",
                            highlighted = abs(normalSpeed - 1f) >= 0.01f,
                            onClick = { activeSheet = ActiveSheet.SPEED },
                        )
                        BottomPlayerToolButton(
                            icon = Icons.Default.Subtitles,
                            label = "字幕",
                            onClick = { activeSheet = ActiveSheet.SUBTITLE },
                        )
                        BottomPlayerToolButton(
                            icon = Icons.Default.Audiotrack,
                            label = "音轨",
                            onClick = { activeSheet = ActiveSheet.AUDIO },
                        )
                        BottomPlayerToolButton(
                            icon = Icons.Default.AspectRatio,
                            label = when (resizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "填充"
                                AspectRatioFrameLayout.RESIZE_MODE_FILL -> "拉伸"
                                else -> "比例"
                            },
                            highlighted = resizeMode != AspectRatioFrameLayout.RESIZE_MODE_FIT,
                            onClick = {
                                resizeMode = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                                persistCurrentPlaybackPref(resize = resizeMode)
                            },
                        )
                        BottomPlayerToolButton(
                            icon = Icons.Default.MoreHoriz,
                            label = "更多",
                            onClick = { activeSheet = ActiveSheet.MORE },
                        )
                    }
                }
            }
        }

        // 7. One-Time Gesture Guide Overlay (Section 6.3)
        if (!settings.gestureHintSeen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .clickable { onDismissGestureHint() }
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF141821),
                    contentColor = Color.White,
                    border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("播放手势快捷指引", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                        Text("• 左侧上下滑动：调节屏幕亮度\n• 右侧上下滑动：调节媒体音量\n• 画面左右滑动：精准拖拽进度与帧预览\n• 左右双击：快退 / 快进 ${settings.doubleTapSeekSeconds} 秒（连击累加）\n• 长按屏幕：临时 ${settings.longPressSpeed}x 倍速，松手恢复\n• 双指捏合：画面自由缩放", color = Color(0xFFA7AFBF), fontSize = 13.sp, lineHeight = 20.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onDismissGestureHint,
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoGlow),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("知道了，开始观看", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 8. Material 3 Bottom Sheets (24dp top radius, Section 5.6 / 6.4 / 7 / 8)
        if (activeSheet != ActiveSheet.NONE) {
            ModalBottomSheet(
                onDismissRequest = { activeSheet = ActiveSheet.NONE },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                containerColor = Color(0xFF141821),
                contentColor = Color.White,
            ) {
                when (activeSheet) {
                    ActiveSheet.SPEED -> {
                        SpeedControlSheetContent(
                            currentSpeed = normalSpeed,
                            onSpeedSelected = { spd ->
                                normalSpeed = spd
                                player.setPlaybackSpeed(spd)
                                persistCurrentPlaybackPref(speed = spd)
                            },
                        )
                    }
                    ActiveSheet.SUBTITLE -> {
                        SubtitleWorkbenchSheetContent(
                            tracks = currentTracks,
                            settings = settings,
                            hasExternalSubtitle = externalSubtitleUri != null,
                            subtitleOffsetMs = subtitleOffsetMs,
                            onSubtitleOffsetDelta = { delta ->
                                subtitleOffsetMs = (subtitleOffsetMs + delta).coerceIn(-30_000L, 30_000L)
                            },
                            onResetSubtitleOffset = { subtitleOffsetMs = 0L },
                            onPickExternalSubtitle = {
                                (context.applicationContext as? VaultGalleryApp)?.suppressAutoLock?.set(true)
                                subtitlePickerLauncher.launch(arrayOf("*/*"))
                            },
                            onClearExternalSubtitle = {
                                externalSubtitleUri = null
                                subtitleOffsetMs = 0L
                            },
                            onSelectSubtitle = { group, idx ->
                                player.trackSelectionParameters = player.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, idx))
                                    .build()
                            },
                            onDisableSubtitles = {
                                player.trackSelectionParameters = player.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                    .build()
                            },
                            onSizeChange = onUpdateSubtitleSize,
                            onColorChange = onUpdateSubtitleColor,
                            onBgChange = onUpdateSubtitleBg,
                            onOutlineChange = onUpdateSubtitleOutline,
                        )
                    }
                    ActiveSheet.AUDIO -> {
                        AudioTrackSheetContent(
                            tracks = currentTracks,
                            audioBoostPercent = audioBoostPercent,
                            onAudioBoostChange = { audioBoostPercent = it },
                            onSelectAudio = { group, idx ->
                                player.trackSelectionParameters = player.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, idx))
                                    .build()
                                activeSheet = ActiveSheet.NONE
                            },
                        )
                    }
                    ActiveSheet.MORE -> {
                        MoreControlsSheetContent(
                            repeatPolicy = repeatPolicy,
                            decoderMode = decoderMode,
                            sleepTimerPreset = sleepTimerPreset,
                            sleepRemainingSec = sleepRemainingSec,
                            isLandscape = isLandscapeForced,
                            zoomScale = zoomScale,
                            hasPrevious = hasPrevious,
                            hasNext = hasNext,
                            queueCount = queueEntries.size,
                            canCaptureFrame = onCaptureFrame != null,
                            canSetCover = onSetCoverFrame != null,
                            canFindSimilar = onFindSimilar != null,
                            onRepeatChange = { repeatPolicy = it },
                            onDecoderModeChange = { mode ->
                                pendingReloadPosMs = player.currentPosition.coerceAtLeast(0L)
                                decoderMode = mode
                            },
                            onSleepTimerChange = { sleepTimerPreset = it },
                            onToggleOrientation = {
                                isLandscapeForced = !isLandscapeForced
                                activity?.requestedOrientation = if (isLandscapeForced) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                }
                                persistCurrentPlaybackPref(landscape = isLandscapeForced)
                            },
                            onEnterPip = {
                                activeSheet = ActiveSheet.NONE
                                enterPip()
                            },
                            onCaptureFrame = {
                                activeSheet = ActiveSheet.NONE
                                onCaptureFrame?.invoke(player.currentPosition.coerceAtLeast(0L))
                            },
                            onSetCover = {
                                activeSheet = ActiveSheet.NONE
                                onSetCoverFrame?.invoke(player.currentPosition.coerceAtLeast(0L))
                            },
                            onFindSimilar = {
                                activeSheet = ActiveSheet.NONE
                                onFindSimilar?.invoke()
                            },
                            onResetZoom = {
                                zoomScale = 1f
                                zoomOffset = Offset.Zero
                            },
                            onPrevious = {
                                activeSheet = ActiveSheet.NONE
                                onPrevious()
                            },
                            onNext = {
                                activeSheet = ActiveSheet.NONE
                                onNext()
                            },
                            onOpenQueue = { activeSheet = ActiveSheet.QUEUE },
                            onShowVideoInfo = {
                                activeSheet = ActiveSheet.NONE
                                showCodecDialog = true
                            },
                        )
                    }
                    ActiveSheet.BOOKMARKS -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                                .navigationBarsPadding(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("精彩片段书签 (${bookmarks.size})", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                                TextButton(
                                    onClick = {
                                        activeSheet = ActiveSheet.NONE
                                        bookmarkDraftPosMs = player.currentPosition.coerceAtLeast(0L)
                                        showAddBookmarkDialog = true
                                    }
                                ) {
                                    Icon(Icons.Default.BookmarkAdd, null, tint = SkyAccent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("添加当前时刻", color = SkyAccent, fontSize = 12.sp)
                                }
                            }
                            if (bookmarks.isEmpty()) {
                                Text("暂无书签，点击右上角即可标记高光时刻。", color = Color(0xFFA7AFBF), fontSize = 13.sp)
                            } else {
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 280.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsIndexed(bookmarks) { _, bm ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFF1C2230),
                                            border = BorderStroke(1.dp, Color(0xFF293142)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    player.seekTo(bm.positionMs)
                                                    currentPosMs = bm.positionMs
                                                    activeSheet = ActiveSheet.NONE
                                                },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = formatDuration(bm.positionMs),
                                                    color = Color(0xFFEAB15B),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    text = bm.label.ifBlank { "精彩片段" },
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                if (onDeleteBookmark != null) {
                                                    IconButton(
                                                        onClick = { onDeleteBookmark(bm.id) },
                                                        modifier = Modifier.size(32.dp),
                                                    ) {
                                                        Icon(Icons.Default.DeleteOutline, contentDescription = "删除书签", tint = Color(0xFFA7AFBF), modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    ActiveSheet.QUEUE -> {
                        PlaybackQueueSheetContent(
                            entries = queueEntries,
                            onPickIndex = { idx ->
                                activeSheet = ActiveSheet.NONE
                                onSelectQueueIndex(idx)
                            },
                        )
                    }
                    ActiveSheet.NONE -> Unit
                }
            }
        }

        // Add Bookmark Dialog
        if (showAddBookmarkDialog && onAddBookmark != null) {
            var bmLabel by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showAddBookmarkDialog = false },
                title = { Text("添加精彩片段书签（${formatDuration(bookmarkDraftPosMs)}）") },
                text = {
                    OutlinedTextField(
                        value = bmLabel,
                        onValueChange = { bmLabel = it },
                        label = { Text("备注（可选，支持在全局搜索中检索）") },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showAddBookmarkDialog = false
                            onAddBookmark(bookmarkDraftPosMs, bmLabel)
                        }
                    ) {
                        Text("保存书签")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddBookmarkDialog = false }) { Text("取消") }
                },
            )
        }

        // Video Technical Diagnostics Dialog (Section 5.6 / 4.5)
        if (showCodecDialog) {
            AlertDialog(
                onDismissRequest = { showCodecDialog = false },
                title = { Text("视频编码与诊断信息") },
                text = {
                    val vf = videoFormat
                    val af = audioFormat
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("文件：$title")
                        Text("分辨率：${if (vf != null) "${vf.width} × ${vf.height}" else "未知"}")
                        Text("帧率：${if (vf != null && vf.frameRate > 0f) String.format(Locale.US, "%.2f FPS", vf.frameRate) else "未知"}")
                        Text("视频编码：${vf?.sampleMimeType ?: "未知"} ${vf?.codecs?.let { "($it)" }.orEmpty()}")
                        Text("视频码率：${if (vf != null && vf.bitrate > 0) "${vf.bitrate / 1000} kbps" else "未知"}")
                        Text("音频编码：${af?.sampleMimeType ?: "无音轨"}")
                        Text("声道 / 采样率：${if (af != null) "${af.channelCount}ch · ${af.sampleRate} Hz" else "-"}")
                        Text("时长：${formatDuration(durationMs)}")
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showCodecDialog = false }) { Text("关闭") }
                },
            )
        }
    }
}

@Composable
private fun BottomPlayerToolButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    highlightColor: Color = SkyAccent,
    iconScale: Float = 1f,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) highlightColor else Color.White,
            modifier = Modifier
                .size(22.dp)
                .scale(iconScale),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = if (highlighted) highlightColor else Color(0xFFD1D7E3),
            fontSize = 11.sp,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun SpeedControlSheetContent(
    currentSpeed: Float,
    onSpeedSelected: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("播放倍速", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White, modifier = Modifier.weight(1f))
            Text(
                text = String.format(Locale.US, "%.2fx", currentSpeed),
                color = SkyAccent,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = { onSpeedSelected(1.0f) }) {
                Text("重置 1.0x", color = SkyAccent)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SPEED_STEPS.forEach { spd ->
                FilterChip(
                    selected = abs(currentSpeed - spd) < 0.02f,
                    onClick = { onSpeedSelected(spd) },
                    label = { Text("${spd}x") },
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text("微调倍速（0.25x – 4.00x）", color = Color(0xFFA7AFBF), fontSize = 12.sp)
        Slider(
            value = currentSpeed.coerceIn(0.25f, 4.0f),
            onValueChange = { raw ->
                val snapped = (kotlin.math.round(raw * 20f) / 20f).coerceIn(0.25f, 4.0f)
                onSpeedSelected(snapped)
            },
            valueRange = 0.25f..4.0f,
            colors = SliderDefaults.colors(thumbColor = SkyAccent, activeTrackColor = SkyAccent),
        )
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun SubtitleWorkbenchSheetContent(
    tracks: Tracks,
    settings: VaultSettingsState,
    hasExternalSubtitle: Boolean,
    subtitleOffsetMs: Long,
    onSubtitleOffsetDelta: (Long) -> Unit,
    onResetSubtitleOffset: () -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onClearExternalSubtitle: () -> Unit,
    onSelectSubtitle: (Tracks.Group, Int) -> Unit,
    onDisableSubtitles: () -> Unit,
    onSizeChange: (SubtitleSizePreset) -> Unit,
    onColorChange: (SubtitleColorPreset) -> Unit,
    onBgChange: (SubtitleBgPreset) -> Unit,
    onOutlineChange: (Boolean) -> Unit,
) {
    val textGroups = remember(tracks) { tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("字幕工作台（样式实时生效）", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White, modifier = Modifier.weight(1f))
            TextButton(onClick = onPickExternalSubtitle) {
                Text("加载外挂字幕", color = SkyAccent, fontSize = 12.sp)
            }
            if (hasExternalSubtitle) {
                TextButton(onClick = onClearExternalSubtitle) {
                    Text("移除", color = Color(0xFFFF6B72), fontSize = 12.sp)
                }
            }
        }

        // Track list
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val anySelected = textGroups.any { g -> (0 until g.length).any { g.isTrackSelected(it) } }
            FilterChip(
                selected = !anySelected,
                onClick = onDisableSubtitles,
                label = { Text("关闭字幕") },
            )
            textGroups.forEachIndexed { gIdx, group ->
                for (i in 0 until group.length) {
                    val fmt = group.getTrackFormat(i)
                    val label = fmt.label ?: fmt.language ?: "内嵌字幕 ${gIdx + 1}"
                    FilterChip(
                        selected = group.isTrackSelected(i),
                        onClick = { onSelectSubtitle(group, i) },
                        label = { Text(label) },
                    )
                }
            }
        }
        if (textGroups.isEmpty()) {
            Text("当前视频未检测到内嵌字幕轨（下方样式设置将自动应用于含字幕视频）", color = Color(0xFFA7AFBF), fontSize = 12.sp)
        }

        if (hasExternalSubtitle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("字幕时间同步（外挂 SRT/VTT）", color = Color(0xFFA7AFBF), fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(
                    text = if (subtitleOffsetMs == 0L) "0 ms" else "${if (subtitleOffsetMs > 0) "+" else ""}${subtitleOffsetMs} ms",
                    color = SkyAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(selected = false, onClick = { onSubtitleOffsetDelta(-500L) }, label = { Text("-0.5s", fontSize = 11.sp) })
                FilterChip(selected = false, onClick = { onSubtitleOffsetDelta(-100L) }, label = { Text("-0.1s", fontSize = 11.sp) })
                FilterChip(selected = subtitleOffsetMs == 0L, onClick = onResetSubtitleOffset, label = { Text("重置", fontSize = 11.sp) })
                FilterChip(selected = false, onClick = { onSubtitleOffsetDelta(100L) }, label = { Text("+0.1s", fontSize = 11.sp) })
                FilterChip(selected = false, onClick = { onSubtitleOffsetDelta(500L) }, label = { Text("+0.5s", fontSize = 11.sp) })
            }
        }

        HorizontalDivider(color = Color(0xFF293142))

        // Size
        Text("字幕字号", color = Color(0xFFA7AFBF), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SubtitleSizePreset.entries.forEach { preset ->
                FilterChip(
                    selected = settings.subtitleSize == preset,
                    onClick = { onSizeChange(preset) },
                    label = { Text(preset.label) },
                )
            }
        }

        // Color
        Text("文字颜色", color = Color(0xFFA7AFBF), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SubtitleColorPreset.entries.forEach { preset ->
                FilterChip(
                    selected = settings.subtitleColor == preset,
                    onClick = { onColorChange(preset) },
                    label = { Text(preset.label) },
                )
            }
        }

        // Background
        Text("背景遮罩", color = Color(0xFFA7AFBF), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SubtitleBgPreset.entries.forEach { preset ->
                FilterChip(
                    selected = settings.subtitleBg == preset,
                    onClick = { onBgChange(preset) },
                    label = { Text(preset.label) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("文字黑色描边（提升浅色画面可读性）", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Switch(checked = settings.subtitleOutlineEnabled, onCheckedChange = onOutlineChange)
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun AudioTrackSheetContent(
    tracks: Tracks,
    audioBoostPercent: Int,
    onAudioBoostChange: (Int) -> Unit,
    onSelectAudio: (Tracks.Group, Int) -> Unit,
) {
    val audioGroups = remember(tracks) { tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("音轨与音量增强", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)

        // Loudness Booster (100% -> 200%)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("音量响度增强", color = Color(0xFFA7AFBF), fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("${audioBoostPercent}%", color = SkyAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(100, 125, 150, 175, 200).forEach { pct ->
                FilterChip(
                    selected = audioBoostPercent == pct,
                    onClick = { onAudioBoostChange(pct) },
                    label = { Text(if (pct == 100) "原声 100%" else "${pct}%", fontSize = 12.sp) },
                )
            }
        }
        HorizontalDivider(color = Color(0xFF293142))
        if (audioGroups.isEmpty()) {
            Text("当前视频没有可选音轨", color = Color(0xFFA7AFBF), fontSize = 13.sp)
        } else {
            audioGroups.forEachIndexed { gIdx, group ->
                for (i in 0 until group.length) {
                    val fmt = group.getTrackFormat(i)
                    val selected = group.isTrackSelected(i)
                    val lang = fmt.label ?: fmt.language ?: "音轨 ${gIdx + 1}"
                    val codec = fmt.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US) ?: "AUDIO"
                    val channels = when (fmt.channelCount) {
                        1 -> "Mono"
                        2 -> "Stereo"
                        6 -> "5.1"
                        8 -> "7.1"
                        else -> if (fmt.channelCount > 0) "${fmt.channelCount}ch" else ""
                    }
                    val rate = if (fmt.sampleRate > 0) "${fmt.sampleRate / 1000} kHz" else ""
                    val spec = listOf(codec, channels, rate).filter { it.isNotEmpty() }.joinToString(" · ")

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) SkyAccent.copy(alpha = 0.18f) else Color(0xFF1C2230),
                        border = BorderStroke(1.dp, if (selected) SkyAccent else Color(0xFF293142)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectAudio(group, i) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Audiotrack, contentDescription = null, tint = if (selected) SkyAccent else Color.White)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lang, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                if (spec.isNotEmpty()) {
                                    Text(spec, color = Color(0xFFA7AFBF), fontSize = 11.sp)
                                }
                            }
                            if (selected) {
                                Text("使用中", color = SkyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun MoreControlsSheetContent(
    repeatPolicy: RepeatPolicy,
    decoderMode: DecoderMode,
    sleepTimerPreset: SleepTimerPreset,
    sleepRemainingSec: Int,
    isLandscape: Boolean,
    zoomScale: Float,
    hasPrevious: Boolean,
    hasNext: Boolean,
    queueCount: Int,
    canCaptureFrame: Boolean,
    canSetCover: Boolean = false,
    canFindSimilar: Boolean = false,
    onRepeatChange: (RepeatPolicy) -> Unit,
    onDecoderModeChange: (DecoderMode) -> Unit,
    onSleepTimerChange: (SleepTimerPreset) -> Unit,
    onToggleOrientation: () -> Unit,
    onEnterPip: () -> Unit,
    onCaptureFrame: () -> Unit,
    onSetCover: () -> Unit = {},
    onFindSimilar: () -> Unit = {},
    onResetZoom: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowVideoInfo: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("更多播放控制", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)

        // Repeat Mode
        Text("播完行为", color = Color(0xFFA7AFBF), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RepeatPolicy.entries.forEach { policy ->
                FilterChip(
                    selected = repeatPolicy == policy,
                    onClick = { onRepeatChange(policy) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (policy == RepeatPolicy.REPEAT_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(policy.label) },
                )
            }
        }

        // Sleep Timer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("睡眠定时暂停", color = Color(0xFFA7AFBF), fontSize = 12.sp, modifier = Modifier.weight(1f))
            if (sleepRemainingSec > 0) {
                Text(
                    text = "剩余 ${sleepRemainingSec / 60}:${String.format(Locale.US, "%02d", sleepRemainingSec % 60)}",
                    color = SkyAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            } else if (sleepTimerPreset == SleepTimerPreset.END_OF_VIDEO) {
                Text("播完本片暂停", color = SkyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SleepTimerPreset.entries.forEach { preset ->
                FilterChip(
                    selected = sleepTimerPreset == preset,
                    onClick = { onSleepTimerChange(preset) },
                    label = { Text(preset.label, fontSize = 11.sp) },
                )
            }
        }

        // Decoder Mode
        Text("解码策略", color = Color(0xFFA7AFBF), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DecoderMode.entries.forEach { mode ->
                FilterChip(
                    selected = decoderMode == mode,
                    onClick = { onDecoderModeChange(mode) },
                    label = { Text(mode.label, fontSize = 11.sp) },
                )
            }
        }

        // Action tiles grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetActionTile(
                icon = if (isLandscape) Icons.Default.ScreenLockRotation else Icons.Default.ScreenRotation,
                label = if (isLandscape) "切回竖屏" else "横屏全屏",
                onClick = onToggleOrientation,
                modifier = Modifier.weight(1f),
            )
            SheetActionTile(
                icon = Icons.Default.PictureInPictureAlt,
                label = "画中画小窗",
                onClick = onEnterPip,
                modifier = Modifier.weight(1f),
            )
            if (canCaptureFrame) {
                SheetActionTile(
                    icon = Icons.Default.CameraAlt,
                    label = "隐私截帧",
                    onClick = onCaptureFrame,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (canSetCover || canFindSimilar) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (canSetCover) {
                    SheetActionTile(
                        icon = Icons.Default.PhotoLibrary,
                        label = "当前帧设封面",
                        onClick = onSetCover,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (canFindSimilar) {
                    SheetActionTile(
                        icon = Icons.Default.AutoAwesome,
                        label = "查找相似画面",
                        onClick = onFindSimilar,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetActionTile(
                icon = Icons.Default.SkipPrevious,
                label = "上一个",
                enabled = hasPrevious,
                onClick = onPrevious,
                modifier = Modifier.weight(1f),
            )
            SheetActionTile(
                icon = Icons.Default.SkipNext,
                label = "下一个",
                enabled = hasNext,
                onClick = onNext,
                modifier = Modifier.weight(1f),
            )
            SheetActionTile(
                icon = Icons.AutoMirrored.Filled.QueueMusic,
                label = "队列 ($queueCount)",
                enabled = queueCount > 0,
                onClick = onOpenQueue,
                modifier = Modifier.weight(1f),
            )
            SheetActionTile(
                icon = Icons.Default.Info,
                label = "编码信息",
                onClick = onShowVideoInfo,
                modifier = Modifier.weight(1f),
            )
        }

        if (zoomScale > 1.05f) {
            OutlinedButton(onClick = onResetZoom, modifier = Modifier.fillMaxWidth()) {
                Text("重置画面缩放 (${String.format(Locale.US, "%.1f", zoomScale)}x)", color = SkyAccent)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun SheetActionTile(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1C2230),
        border = BorderStroke(1.dp, Color(0xFF293142)),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) Color.White else Color(0xFF555E70),
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = label,
                color = if (enabled) Color(0xFFD1D7E3) else Color(0xFF555E70),
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PlaybackQueueSheetContent(
    entries: List<QueueEntry>,
    onPickIndex: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding(),
    ) {
        Text("播放队列（共 ${entries.size} 项）", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(entries, key = { _, e -> e.id }) { index, entry ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (entry.isCurrent) SkyAccent.copy(alpha = 0.18f) else Color(0xFF1C2230),
                    border = BorderStroke(1.dp, if (entry.isCurrent) SkyAccent else Color(0xFF293142)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPickIndex(index) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${index + 1}",
                            color = if (entry.isCurrent) SkyAccent else Color(0xFF778092),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(24.dp),
                        )
                        Text(
                            text = entry.title,
                            color = if (entry.isCurrent) SkyAccent else Color.White,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (entry.durationMs > 0L) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(formatDuration(entry.durationMs), color = Color(0xFFA7AFBF), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@OptIn(UnstableApi::class)
private class SubtitleRoutingDataSourceFactory(
    private val videoFactory: DataSource.Factory,
    private val subtitleFactory: DataSource.Factory,
    private val subtitleUri: Uri,
) : DataSource.Factory {
    override fun createDataSource(): DataSource = object : DataSource {
        private var delegate: DataSource? = null
        private val listeners = ArrayList<TransferListener>()

        override fun addTransferListener(transferListener: TransferListener) {
            listeners.add(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val isSub = dataSpec.uri == subtitleUri || dataSpec.uri.scheme == "content"
            val target = (if (isSub) subtitleFactory else videoFactory).createDataSource()
            listeners.forEach { target.addTransferListener(it) }
            delegate = target
            return target.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return delegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
        }

        override fun getUri(): Uri? = delegate?.uri

        override fun close() {
            delegate?.close()
            delegate = null
        }
    }
}

private val SRT_VTT_TIMESTAMP_REGEX = Regex("""(\d{2}):(\d{2}):(\d{2})([,.])(\d{3})""")

internal fun shiftSrtOrVttTimestamps(content: String, offsetMs: Long): String {
    if (offsetMs == 0L) return content
    return SRT_VTT_TIMESTAMP_REGEX.replace(content) { match ->
        val h = match.groupValues[1].toLong()
        val m = match.groupValues[2].toLong()
        val s = match.groupValues[3].toLong()
        val sep = match.groupValues[4]
        val ms = match.groupValues[5].toLong()
        val total = (h * 3_600_000L + m * 60_000L + s * 1_000L + ms + offsetMs).coerceAtLeast(0L)
        val nh = total / 3_600_000L
        val nm = (total % 3_600_000L) / 60_000L
        val ns = (total % 60_000L) / 1_000L
        val nms = total % 1_000L
        String.format(Locale.US, "%02d:%02d:%02d%s%03d", nh, nm, ns, sep, nms)
    }
}

private fun buildShiftedSubtitleTempUri(
    context: Context,
    sourceUri: Uri,
    offsetMs: Long,
    mimeType: String,
): Uri? {
    return runCatching {
        val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
            ?: return null
        val shifted = shiftSrtOrVttTimestamps(raw, offsetMs)
        val ext = if (mimeType == MimeTypes.TEXT_VTT) "vtt" else "srt"
        val outFile = File(context.cacheDir, "shifted_sub.$ext")
        outFile.writeText(shifted)
        Uri.fromFile(outFile)
    }.getOrNull()
}

private fun guessSubtitleMimeType(uriStr: String): String {
    val lower = uriStr.lowercase(Locale.US)
    return when {
        lower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
        lower.endsWith(".ass") || lower.endsWith(".ssa") -> MimeTypes.TEXT_SSA
        lower.endsWith(".ttml") || lower.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
        else -> MimeTypes.APPLICATION_SUBRIP
    }
}

@Composable
private fun GestureProgressHud(
    icon: ImageVector,
    label: String,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color(0xE6141821),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .width(180.dp)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = SkyAccent,
                trackColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
            )
        }
    }
}
