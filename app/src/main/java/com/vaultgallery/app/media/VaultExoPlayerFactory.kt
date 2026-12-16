package com.vaultgallery.app.media

import android.content.Context
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory

/**
 * Single source of truth for building low-latency, hardware-accelerated Media3 ExoPlayer
 * instances across both the TikTok vertical feed and the full Cinema Gesture Player.
 *
 * Key performance tuning:
 * - Low-latency [DefaultLoadControl]: starts local/encrypted playback after 250ms buffer
 *   (vs Media3's 2500ms default) while keeping a 3s back-buffer for instant short rewinds.
 * - Async MediaCodec buffer queueing on Android 12+ (API 31+) for lower frame drop rate.
 * - CBR seeking enabled so unindexed / fragmented MP4 & downloaded streams remain seekable.
 */
@OptIn(UnstableApi::class)
object VaultExoPlayerFactory {

    val mediaAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .setUsage(C.USAGE_MEDIA)
        .build()

    fun createExtractorsFactory(): DefaultExtractorsFactory =
        DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)

    fun createRenderersFactory(
        context: Context,
        extensionMode: Int = DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,
    ): DefaultRenderersFactory =
        DefaultRenderersFactory(context)
            .setExtensionRendererMode(extensionMode)
            .setEnableDecoderFallback(true)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    forceEnableMediaCodecAsynchronousQueueing()
                }
            }

    fun createTrackSelector(context: Context): DefaultTrackSelector =
        DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setAudioOffloadPreferences(
                    TrackSelectionParameters.AudioOffloadPreferences.Builder()
                        .setAudioOffloadMode(
                            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
                        )
                        .build()
                )
                .build()
        }

    fun createLoadControl(isCloudStream: Boolean): LoadControl {
        return if (isCloudStream) {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 15_000,
                    /* maxBufferMs = */ 45_000,
                    /* bufferForPlaybackMs = */ 1_000,
                    /* bufferForPlaybackAfterRebufferMs = */ 2_000,
                )
                .setBackBuffer(5_000, true)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        } else {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 6_000,
                    /* maxBufferMs = */ 20_000,
                    /* bufferForPlaybackMs = */ 250,
                    /* bufferForPlaybackAfterRebufferMs = */ 500,
                )
                .setBackBuffer(3_000, true)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        }
    }

    fun createPlayer(
        context: Context,
        extensionMode: Int = DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,
        isCloudStream: Boolean = false,
        mediaSourceFactory: MediaSource.Factory? = null,
    ): ExoPlayer {
        val builder = ExoPlayer.Builder(context, createRenderersFactory(context, extensionMode))
            .setTrackSelector(createTrackSelector(context))
            .setLoadControl(createLoadControl(isCloudStream))
            .setAudioAttributes(mediaAudioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
        if (mediaSourceFactory != null) {
            builder.setMediaSourceFactory(mediaSourceFactory)
        }
        return builder.build().apply {
            volume = 1f
        }
    }
}
