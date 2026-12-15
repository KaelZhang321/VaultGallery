package com.vaultgallery.app.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.os.Build
import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Generates and decrypts 4-frame encrypted video scrub preview strips (`.spr`) strictly in RAM
 * so dragging the player timeline shows instant visual thumbnails without writing plaintext to disk.
 */
object VideoSpritePreviewManager {

    const val FRAME_COUNT = 4
    private const val TILE_W = 240
    private const val TILE_H = 135
    private val SAMPLE_FRACTIONS = floatArrayOf(0.12f, 0.37f, 0.62f, 0.86f)

    suspend fun loadOrGenerateForEncryptedVideo(
        encryptedVideoFile: File,
        spriteFile: File,
        session: VaultSession,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        if (spriteFile.exists()) {
            val loaded = decodeEncryptedSprite(spriteFile, session)
            if (loaded.isNotEmpty()) return@withContext loaded
        }

        val generated = extractFramesFromEncrypted(encryptedVideoFile, session)
        if (generated.isNotEmpty()) {
            runCatching {
                val stripBytes = encodeFramesToStripJpeg(generated)
                session.withVmk { vmk ->
                    ChunkedAesGcmCrypto.encryptBytes(stripBytes, spriteFile, vmk)
                }
            }
        }
        generated
    }

    suspend fun generateForPlainVideo(plainVideoFile: File): List<Bitmap> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(plainVideoFile.absolutePath)
            extractFourFrames(retriever)
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeEncryptedSprite(spriteFile: File, session: VaultSession): List<Bitmap> {
        return runCatching {
            val plainJpeg = session.withVmk { vmk ->
                ChunkedAesGcmCrypto.decryptToBytes(spriteFile, vmk)
            }
            val strip = BitmapFactory.decodeByteArray(plainJpeg, 0, plainJpeg.size) ?: return emptyList()
            try {
                val count = FRAME_COUNT
                val tileW = (strip.width / count).coerceAtLeast(1)
                val tileH = strip.height.coerceAtLeast(1)
                (0 until count).map { idx ->
                    Bitmap.createBitmap(strip, idx * tileW, 0, tileW, tileH)
                }
            } finally {
                strip.recycle()
            }
        }.getOrDefault(emptyList())
    }

    private fun extractFramesFromEncrypted(encryptedFile: File, session: VaultSession): List<Bitmap> {
        val retriever = MediaMetadataRetriever()
        val dataSource = VaultEncryptedMediaDataSource(encryptedFile, session)
        return try {
            retriever.setDataSource(dataSource)
            extractFourFrames(retriever)
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
            runCatching { dataSource.close() }
        }
    }

    private fun extractFourFrames(retriever: MediaMetadataRetriever): List<Bitmap> {
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
        if (durationMs <= 1_000L) return emptyList()

        val result = mutableListOf<Bitmap>()
        for (fraction in SAMPLE_FRACTIONS) {
            val timeUs = (durationMs * fraction).toLong() * 1000L
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    TILE_W,
                    TILE_H,
                )
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            if (frame != null) {
                val normalized = Bitmap.createScaledBitmap(frame, TILE_W, TILE_H, true)
                if (normalized !== frame) frame.recycle()
                result.add(normalized)
            }
        }
        return result
    }

    private fun encodeFramesToStripJpeg(frames: List<Bitmap>): ByteArray {
        val strip = Bitmap.createBitmap(TILE_W * frames.size, TILE_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(strip)
        frames.forEachIndexed { idx, bmp ->
            val dst = Rect(idx * TILE_W, 0, (idx + 1) * TILE_W, TILE_H)
            canvas.drawBitmap(bmp, null, dst, null)
        }
        return try {
            ByteArrayOutputStream().use { out ->
                strip.compress(Bitmap.CompressFormat.JPEG, 74, out)
                out.toByteArray()
            }
        } finally {
            strip.recycle()
        }
    }
}
