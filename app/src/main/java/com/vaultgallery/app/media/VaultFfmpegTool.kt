package com.vaultgallery.app.media

import android.content.Context
import android.util.Log
import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultSession
import com.yausername.ffmpeg.FFmpeg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.Locale
import java.util.UUID

enum class VideoCompressPreset(
    val label: String,
    val detail: String,
    val maxHeight: Int,
    val videoCodec: String,
    val crf: Int,
) {
    BALANCED_1080_H265("1080p 高效瘦身 (HEVC)", "画质接近原片，体积通常减少 45%~65%", 1080, "libx265", 26),
    COMPACT_720_H265("720p 极致省空间 (HEVC)", "适合大体积长视频存档，体积减少 65%~80%", 720, "libx265", 28),
    COMPAT_720_H264("720p 通用兼容 (H.264)", "老设备/多端兼容最佳，转码速度更快", 720, "libx264", 24),
}

data class FfmpegProcessResult(
    val outputFile: File,
    val originalBytes: Long,
    val outputBytes: Long,
)

/**
 * Zero-bloat local FFmpeg toolbox reusing the `libffmpeg.so` already bundled by `youtubedl-android`.
 *
 * Security guarantee:
 * - All encrypted `.vlt` inputs are decrypted strictly into an app-private `cacheDir/ffmpeg_work/{uuid}`
 *   staging folder, processed offline, encrypted back into Vault, and deleted in `finally`.
 */
object VaultFfmpegTool {
    private const val TAG = "VaultFfmpegTool"
    private val TIME_REGEX = Regex("""time=(\d{2}):(\d{2}):(\d{2})\.(\d{2})""")

    suspend fun trimLossless(
        context: Context,
        sourceFile: File,
        isEncrypted: Boolean,
        session: VaultSession,
        startMs: Long,
        endMs: Long,
        targetFileName: String,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): Result<FfmpegProcessResult> = runInPrivateWorkspace(
        context = context,
        sourceFile = sourceFile,
        isEncrypted = isEncrypted,
        session = session,
        onProgress = onProgress,
    ) { workDir, plainInput, origBytes ->
        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = endMs.coerceAtLeast(safeStart + 500L)
        val durationMs = (safeEnd - safeStart).coerceAtLeast(500L)
        val outFile = File(workDir, ensureExtension(targetFileName, "mp4"))

        onProgress(0.25f, "正在无损裁剪片段...")
        val args = listOf(
            "-y",
            "-ss", formatFfmpegTimestamp(safeStart),
            "-to", formatFfmpegTimestamp(safeEnd),
            "-i", plainInput.absolutePath,
            "-c", "copy",
            "-avoid_negative_ts", "make_zero",
            "-movflags", "+faststart",
            outFile.absolutePath,
        )
        executeFfmpeg(context, args, durationMs) { p ->
            onProgress(0.25f + p * 0.65f, "正在无损封装 (${(p * 100).toInt()}%)...")
        }
        if (!outFile.isFile || outFile.length() < 1024L) {
            throw IllegalStateException("裁剪输出文件为空，请确认起止时间有效")
        }
        FfmpegProcessResult(outFile, origBytes, outFile.length())
    }

    suspend fun compressVideo(
        context: Context,
        sourceFile: File,
        isEncrypted: Boolean,
        session: VaultSession,
        totalDurationMs: Long,
        preset: VideoCompressPreset,
        targetFileName: String,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): Result<FfmpegProcessResult> = runInPrivateWorkspace(
        context = context,
        sourceFile = sourceFile,
        isEncrypted = isEncrypted,
        session = session,
        onProgress = onProgress,
    ) { workDir, plainInput, origBytes ->
        val outFile = File(workDir, ensureExtension(targetFileName, "mp4"))
        onProgress(0.15f, "正在启动 ${preset.label} 压制...")
        val scaleFilter = "scale=-2:'min(${preset.maxHeight},ih)'"
        val args = buildList {
            add("-y")
            add("-i"); add(plainInput.absolutePath)
            add("-vf"); add(scaleFilter)
            add("-c:v"); add(preset.videoCodec)
            add("-crf"); add(preset.crf.toString())
            add("-preset"); add("veryfast")
            if (preset.videoCodec == "libx265") {
                add("-tag:v"); add("hvc1")
            }
            add("-c:a"); add("aac")
            add("-b:a"); add("128k")
            add("-movflags"); add("+faststart")
            add(outFile.absolutePath)
        }
        executeFfmpeg(context, args, totalDurationMs.coerceAtLeast(1_000L)) { p ->
            onProgress(0.15f + p * 0.78f, "瘦身压制中 ${(p * 100).toInt()}%...")
        }
        if (!outFile.isFile || outFile.length() < 1024L) {
            throw IllegalStateException("压制输出异常，请尝试切换 H.264 兼容预设")
        }
        FfmpegProcessResult(outFile, origBytes, outFile.length())
    }

    suspend fun extractAudioM4a(
        context: Context,
        sourceFile: File,
        isEncrypted: Boolean,
        session: VaultSession,
        totalDurationMs: Long,
        targetFileName: String,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): Result<FfmpegProcessResult> = runInPrivateWorkspace(
        context = context,
        sourceFile = sourceFile,
        isEncrypted = isEncrypted,
        session = session,
        onProgress = onProgress,
    ) { workDir, plainInput, origBytes ->
        val outFile = File(workDir, ensureExtension(targetFileName, "m4a"))
        onProgress(0.20f, "正在提取高码率 M4A 音频...")
        val args = listOf(
            "-y",
            "-i", plainInput.absolutePath,
            "-vn",
            "-c:a", "aac",
            "-b:a", "192k",
            "-movflags", "+faststart",
            outFile.absolutePath,
        )
        executeFfmpeg(context, args, totalDurationMs.coerceAtLeast(1_000L)) { p ->
            onProgress(0.20f + p * 0.70f, "提取音频 ${(p * 100).toInt()}%...")
        }
        if (!outFile.isFile || outFile.length() < 512L) {
            throw IllegalStateException("该视频可能不包含有效音轨")
        }
        FfmpegProcessResult(outFile, origBytes, outFile.length())
    }

    private suspend fun runInPrivateWorkspace(
        context: Context,
        sourceFile: File,
        isEncrypted: Boolean,
        session: VaultSession,
        onProgress: (Float, String) -> Unit,
        block: (workDir: File, plainInput: File, origBytes: Long) -> FfmpegProcessResult,
    ): Result<FfmpegProcessResult> = withContext(Dispatchers.IO) {
        val workDir = File(context.cacheDir, "ffmpeg_work/${UUID.randomUUID()}").apply { mkdirs() }
        var decryptedInput: File? = null
        try {
            FFmpeg.getInstance().init(context)
            val plainInput: File
            val origBytes: Long
            if (isEncrypted) {
                onProgress(0.05f, "正在内存中解封源视频到私有缓存...")
                val tmpIn = File(workDir, "src_input.mp4")
                FileOutputStream(tmpIn).use { fos ->
                    session.withVmk { vmk ->
                        ChunkedAesGcmCrypto.decryptToStream(sourceFile, fos, vmk)
                    }
                }
                decryptedInput = tmpIn
                plainInput = tmpIn
                origBytes = tmpIn.length()
            } else {
                plainInput = sourceFile
                origBytes = sourceFile.length()
            }

            val res = block(workDir, plainInput, origBytes)
            // Keep only the output file for the caller to encrypt/move; delete decrypted input immediately!
            decryptedInput?.delete()
            Result.success(res)
        } catch (t: Throwable) {
            Log.e(TAG, "FFmpeg operation failed", t)
            runCatching { workDir.deleteRecursively() }
            Result.failure(t)
        }
    }

    fun cleanupResultWorkspace(outputFile: File) {
        val parent = outputFile.parentFile
        if (parent != null && parent.parentFile?.name == "ffmpeg_work") {
            runCatching { parent.deleteRecursively() }
        } else {
            runCatching { outputFile.delete() }
        }
    }

    private fun executeFfmpeg(
        context: Context,
        args: List<String>,
        expectedDurationMs: Long,
        onFraction: (Float) -> Unit,
    ) {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val ffmpegBin = File(nativeDir, "libffmpeg.so")
        if (!ffmpegBin.isFile) {
            throw IllegalStateException("未找到内置 FFmpeg 组件 (${ffmpegBin.absolutePath})")
        }
        val ffmpegLibDir = File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib")
        val ldPaths = listOfNotNull(
            ffmpegLibDir.takeIf { it.isDirectory }?.absolutePath,
            nativeDir.absolutePath,
        ).joinToString(":")

        val cmd = listOf(ffmpegBin.absolutePath) + args
        val pb = ProcessBuilder(cmd).redirectErrorStream(true)
        pb.environment()["LD_LIBRARY_PATH"] = ldPaths

        val proc = pb.start()
        val tailLines = ArrayDeque<String>(12)
        BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
            var line = reader.readLine()
            while (line != null) {
                if (tailLines.size >= 12) tailLines.removeFirst()
                tailLines.addLast(line)
                val parsedMs = parseFfmpegTimeMs(line)
                if (parsedMs != null && expectedDurationMs > 0L) {
                    onFraction((parsedMs.toFloat() / expectedDurationMs.toFloat()).coerceIn(0f, 0.99f))
                }
                line = reader.readLine()
            }
        }
        val code = proc.waitFor()
        if (code != 0) {
            val detail = tailLines.lastOrNull { it.isNotBlank() } ?: "exit=$code"
            throw IllegalStateException("FFmpeg 处理失败 ($code): ${detail.take(160)}")
        }
        onFraction(1f)
    }

    internal fun parseFfmpegTimeMs(line: String): Long? {
        val m = TIME_REGEX.find(line) ?: return null
        val h = m.groupValues[1].toLongOrNull() ?: return null
        val min = m.groupValues[2].toLongOrNull() ?: return null
        val sec = m.groupValues[3].toLongOrNull() ?: return null
        val cs = m.groupValues[4].toLongOrNull() ?: return null
        return ((h * 3600L + min * 60L + sec) * 1000L) + cs * 10L
    }

    internal fun formatFfmpegTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1000L
        val millis = safe % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", hours, minutes, seconds, millis)
    }

    private fun ensureExtension(name: String, ext: String): String {
        val clean = name.trim().replace(Regex("""[/\\:*?"<>|]"""), "_").ifBlank { "vault_clip" }
        val stem = clean.substringBeforeLast('.')
        return "$stem.$ext"
    }
}
