package com.vaultgallery.app.media

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.os.Build
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.Options
import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultSession
import okio.Buffer
import java.io.File
import java.io.IOException

data class VaultEncryptedImage(
    val file: File,
    val mimeType: String = "image/jpeg",
    val versionKey: Long = file.lastModified(),
)

/**
 * Thumbnail request for local unencrypted video files (e.g. inside Seal's hidden `.Seal` folder).
 * Decoded strictly in RAM with disk caching disabled so hidden video frames never leak to disk.
 */
data class LocalVideoThumbnail(
    val file: File,
    val lastModified: Long = file.lastModified(),
)

/**
 * Decrypts encrypted vault thumbnails (.thm) or full photos (.vlt) strictly in RAM
 * so plaintext images never touch Coil's disk cache.
 */
class VaultEncryptedImageFetcher(
    private val request: VaultEncryptedImage,
    private val options: Options,
    private val session: VaultSession,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        if (!request.file.exists()) {
            throw IOException("Encrypted image file does not exist: ${request.file.name}")
        }
        val plainBytes = session.withVmk { vmk ->
            ChunkedAesGcmCrypto.decryptToBytes(request.file, vmk)
        }
        val buffer = Buffer().write(plainBytes)
        return SourceResult(
            source = ImageSource(source = buffer, context = options.context),
            mimeType = request.mimeType,
            dataSource = DataSource.MEMORY,
        )
    }

    class Factory(private val session: VaultSession) : Fetcher.Factory<VaultEncryptedImage> {
        override fun create(
            data: VaultEncryptedImage,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = VaultEncryptedImageFetcher(data, options, session)
    }
}

class LocalVideoThumbnailFetcher(
    private val request: LocalVideoThumbnail,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        if (!request.file.exists()) {
            throw IOException("Video file not found: ${request.file.absolutePath}")
        }
        val retriever = MediaMetadataRetriever()
        val bitmap = try {
            retriever.setDataSource(request.file.absolutePath)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    -1L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    480,
                    480,
                )
            } else {
                retriever.frameAtTime
            } ?: throw IOException("Unable to extract video frame: ${request.file.name}")
        } finally {
            runCatching { retriever.release() }
        }

        // Return BitmapDrawable directly (eliminates wasteful Bitmap -> JPEG compress -> JPEG decode round-trip!)
        return DrawableResult(
            drawable = BitmapDrawable(options.context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.MEMORY,
        )
    }

    class Factory : Fetcher.Factory<LocalVideoThumbnail> {
        override fun create(
            data: LocalVideoThumbnail,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = LocalVideoThumbnailFetcher(data, options)
    }
}

fun createVaultImageLoader(context: Context, session: VaultSession): ImageLoader {
    return ImageLoader.Builder(context)
        .components {
            add(VaultEncryptedImageFetcher.Factory(session))
            add(LocalVideoThumbnailFetcher.Factory())
        }
        // Tuned RAM cache (25% heap) + RGB_565 cuts thumbnail memory footprint by ~50% while staying disk-zero
        .memoryCache {
            MemoryCache.Builder(context)
                .maxSizePercent(0.25)
                .build()
        }
        .allowRgb565(true)
        // Strictly disable disk cache so decrypted vault & hidden Seal thumbnails never hit flash storage
        .diskCachePolicy(CachePolicy.DISABLED)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .crossfade(120)
        .build()
}
