package com.vaultgallery.app.download

import android.content.Context
import android.util.Log
import com.vaultgallery.app.R
import com.vaultgallery.app.cloud.VaultSyncManager
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.crypto.VaultSession
import com.vaultgallery.app.data.BatchTagMode
import com.vaultgallery.app.data.DownloadTaskDao
import com.vaultgallery.app.data.DownloadTaskEntity
import com.vaultgallery.app.data.MediaOrganizeUtils
import com.vaultgallery.app.data.SealHiddenRepository
import com.vaultgallery.app.data.VaultMediaRepository
import com.vaultgallery.app.data.VaultPreferences
import com.vaultgallery.app.data.VaultSettingsState
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class DownloadQualityPreset(val key: String, val label: String) {
    BEST("BEST", "最高画质"),
    P1080("P1080", "1080p"),
    P720("P720", "720p"),
    AUDIO_ONLY("AUDIO_ONLY", "仅音频");

    companion object {
        fun fromKey(key: String?): DownloadQualityPreset {
            return entries.firstOrNull { it.key == key } ?: BEST
        }
    }
}

enum class DownloadTaskStatus(val label: String) {
    QUEUED("排队中"),
    FETCHING_INFO("解析链接中"),
    DOWNLOADING("下载中"),
    MERGING("合并音视频"),
    IMPORTING("加密入库中"),
    COMPLETED("已完成"),
    FAILED("失败"),
    CANCELED("已取消");

    val isActive: Boolean
        get() = this == QUEUED || this == FETCHING_INFO || this == DOWNLOADING || this == MERGING || this == IMPORTING
}

data class DownloadTaskState(
    val id: String,
    val url: String,
    val title: String = "",
    val quality: DownloadQualityPreset = DownloadQualityPreset.BEST,
    val formatId: String = "",
    val autoEncrypt: Boolean = false,
    val status: DownloadTaskStatus = DownloadTaskStatus.QUEUED,
    val progress: Float = 0f,
    val etaSeconds: Long = -1L,
    val statusLine: String = "",
    val outputFilePath: String? = null,
    val encryptedIntoVault: Boolean = false,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

data class DownloadCompletionEvent(
    val taskId: String,
    val title: String,
    val outputPath: String?,
    val encryptedIntoVault: Boolean,
)

data class VideoFormatOption(
    val formatId: String,
    val label: String,
    val ext: String,
    val sizeBytes: Long,
    val hasAudio: Boolean,
    val isVideo: Boolean,
)

data class VideoPreviewInfo(
    val url: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val formats: List<VideoFormatOption>,
)

@Serializable
private data class RawYtDlpInfo(
    val title: String? = null,
    val uploader: String? = null,
    val channel: String? = null,
    val duration: Double? = null,
    val thumbnail: String? = null,
    @SerialName("webpage_url") val webpageUrl: String? = null,
    val formats: List<RawYtDlpFormat>? = null,
)

@Serializable
private data class RawYtDlpFormat(
    @SerialName("format_id") val formatId: String? = null,
    val ext: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val vcodec: String? = null,
    val acodec: String? = null,
    val filesize: Long? = null,
    @SerialName("filesize_approx") val filesizeApprox: Long? = null,
    @SerialName("format_note") val formatNote: String? = null,
)

/**
 * Pure URL extractor modeled after Seal's `matchUrlFromSharedText`, hardened for
 * X/Twitter invisible bidi chars, multi-URL share payloads (preferring deep media/status
 * URLs over bare root domains), HTML entities, and CJK no-space share texts.
 */
object UrlExtractor {
    private val INVISIBLE_FORMAT_CHARS = Regex("[\u200B-\u200F\u202A-\u202E\u2060-\u206F\uFEFF\u00AD]")
    // Positive ASCII URL class with NO IGNORE_CASE / negated non-ASCII range:
    // On Android ICU regex, `[^\u0080-\uFFFF]` + IGNORE_CASE case-folds U+017F (ſ) -> 's' and U+212A (K) -> 'k',
    // which silently chopped every X URL right before `/status/`!
    private val URL_REGEX = Regex("""[Hh][Tt][Tt][Pp][Ss]?://[A-Za-z0-9._~:/?#@!$&'*+,;=%-]+""")
    private val MEDIA_PATH_HINT_REGEX = Regex(
        """/(status|statuses|video|videos|reel|reels|shorts|watch|share|note|slides|BV[0-9A-Za-z]+|t/|i/)|://(v\.douyin\.com|youtu\.be|b23\.tv|t\.co|vm\.tiktok\.com|vt\.tiktok\.com)/.+""",
        RegexOption.IGNORE_CASE,
    )

    fun extractUrls(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        val normalized = rawText
            .replace(INVISIBLE_FORMAT_CHARS, "")
            .replace("&amp;", "&")
        val all = URL_REGEX.findAll(normalized)
            .map { match ->
                match.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'')
            }
            .filter { it.length > 10 }
            .distinct()
            .toList()
        if (all.size <= 1) return all

        // If share text includes both a bare root domain (e.g. https://x.com/) and a real content URL,
        // drop the bare root domains and order media/status URLs first.
        val nonRoot = all.filterNot(::isRootDomainOnly)
        val candidates = if (nonRoot.isNotEmpty()) nonRoot else all
        return candidates.sortedByDescending(::urlPriorityScore)
    }

    fun extractFirstUrl(rawText: String): String? = extractUrls(rawText).firstOrNull()

    fun extractBestUrl(vararg chunks: String?): String? {
        val combined = chunks.filterNot { it.isNullOrBlank() }.joinToString("\n")
        return extractUrls(combined).firstOrNull()
    }

    fun isRootDomainOnly(url: String): Boolean {
        val trimmed = url.trim()
        val afterScheme = trimmed.substringAfter("://", "")
        if (afterScheme.isEmpty()) return true
        val slashIdx = afterScheme.indexOf('/')
        if (slashIdx == -1) return true
        val pathAndQuery = afterScheme.substring(slashIdx + 1)
        return pathAndQuery.isEmpty() || pathAndQuery == "#"
    }

    private fun urlPriorityScore(url: String): Int = when {
        isRootDomainOnly(url) -> 0
        MEDIA_PATH_HINT_REGEX.containsMatchIn(url) -> 100
        else -> 50
    }
}

/**
 * Built-in Seal/yt-dlp + FFmpeg download engine with Room task persistence,
 * WebView cookies + User-Agent support, format preview, and auto AES-256 Vault encryption.
 */
class VaultDownloadManager(
    private val context: Context,
    private val preferences: VaultPreferences,
    private val taskDao: DownloadTaskDao,
    private val sealRepository: SealHiddenRepository,
    private val mediaRepository: VaultMediaRepository,
    private val session: VaultSession,
    private val syncManager: VaultSyncManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()
    private val downloadSemaphore = Semaphore(permits = 3)
    private val encryptSemaphore = Semaphore(permits = 2)
    private val runningJobs = ConcurrentHashMap<String, Job>()
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var engineInitialized = false

    @Volatile
    private var aria2cInitialized = false

    @Volatile
    private var lastWrittenCookiesHash: Int = 0

    private val _tasks = MutableStateFlow<List<DownloadTaskState>>(emptyList())
    val tasks: StateFlow<List<DownloadTaskState>> = _tasks.asStateFlow()

    private val _ytDlpVersion = MutableStateFlow<String?>(null)
    val ytDlpVersion: StateFlow<String?> = _ytDlpVersion.asStateFlow()

    private val _isUpdatingEngine = MutableStateFlow(false)
    val isUpdatingEngine: StateFlow<Boolean> = _isUpdatingEngine.asStateFlow()

    private val _completionEvents = MutableSharedFlow<DownloadCompletionEvent>(extraBufferCapacity = 16)
    val completionEvents: SharedFlow<DownloadCompletionEvent> = _completionEvents.asSharedFlow()

    init {
        scope.launch {
            val saved = runCatching { taskDao.getAll() }.getOrDefault(emptyList())
            val restored = saved.map { entity ->
                val rawStatus = runCatching { DownloadTaskStatus.valueOf(entity.statusName) }
                    .getOrDefault(DownloadTaskStatus.CANCELED)
                val finalStatus = if (rawStatus.isActive) DownloadTaskStatus.CANCELED else rawStatus
                val finalLine = if (rawStatus.isActive) "上次下载已中断，点击重试可继续" else entity.statusLine
                val state = DownloadTaskState(
                    id = entity.id,
                    url = entity.url,
                    title = entity.title,
                    quality = DownloadQualityPreset.fromKey(entity.qualityKey),
                    formatId = entity.formatId,
                    autoEncrypt = entity.autoEncrypt,
                    status = finalStatus,
                    progress = entity.progress,
                    statusLine = finalLine,
                    outputFilePath = entity.outputFilePath,
                    encryptedIntoVault = entity.encryptedIntoVault,
                    errorMessage = entity.errorMessage,
                    createdAt = entity.createdAt,
                )
                if (rawStatus.isActive) {
                    runCatching { taskDao.upsert(state.toEntity()) }
                }
                state
            }
            _tasks.value = restored
        }
    }

    /**
     * Background warm-up invoked from `VaultGalleryApp.onCreate()`: pre-initializes yt-dlp,
     * FFmpeg, aria2c, and caches `ytdlp_cookies.txt` so QuickDownload starts instantly with zero cold lag.
     */
    fun warmUpAsync() {
        scope.launch {
            ensureInitialized()
            runCatching {
                val settings = preferences.snapshot()
                if (settings.downloadCookiesEnabled && settings.downloadCookiesText.isNotBlank()) {
                    prepareCookiesFile(settings.downloadCookiesText)
                }
            }
        }
    }

    suspend fun ensureInitialized(): Result<Unit> = withContext(Dispatchers.IO) {
        if (engineInitialized) return@withContext Result.success(Unit)
        initMutex.withLock {
            if (engineInitialized) return@withContext Result.success(Unit)
            runCatching {
                syncBundledYtDlpIfNeeded()
                YoutubeDL.getInstance().init(context)
                FFmpeg.getInstance().init(context)
                aria2cInitialized = runCatching {
                    Aria2c.getInstance().init(context)
                    true
                }.getOrDefault(false)
                engineInitialized = true
                _ytDlpVersion.value = formatCurrentVersionLabel()
            }
        }
    }

    fun refreshVersionAsync() {
        scope.launch {
            if (ensureInitialized().isSuccess) {
                _ytDlpVersion.value = formatCurrentVersionLabel()
            }
        }
    }

    /**
     * `youtubedl-android` only extracts `R.raw.ytdlp` when the target file does not yet exist.
     * On app upgrades, remove any older extracted binary when our bundled Douyin-fixed yt-dlp
     * stamp changes so `YoutubeDL.init()` unpacks the patched binary immediately.
     */
    private fun syncBundledYtDlpIfNeeded() {
        val ytdlpDir = File(File(context.noBackupFilesDir, "youtubedl-android"), "yt-dlp")
        val ytdlpBin = File(ytdlpDir, "yt-dlp")
        val stampFile = File(ytdlpDir, BUNDLED_STAMP_FILE)
        val currentStamp = runCatching { stampFile.takeIf { it.isFile }?.readText()?.trim() }.getOrNull()
        if (currentStamp != BUNDLED_YTDLP_STAMP) {
            if (ytdlpBin.exists()) {
                runCatching { ytdlpBin.delete() }
            }
            ytdlpDir.mkdirs()
            runCatching { stampFile.writeText(BUNDLED_YTDLP_STAMP) }
        }
    }

    /**
     * Restores the bundled yt-dlp binary (with Douyin PR #17826 & short-link fix) directly
     * from `R.raw.ytdlp`, useful if an upstream update regresses Douyin extraction.
     */
    suspend fun restoreBundledYtDlp(): Result<String> = withContext(Dispatchers.IO) {
        _isUpdatingEngine.value = true
        try {
            ensureInitialized().getOrThrow()
            val ytdlpDir = File(File(context.noBackupFilesDir, "youtubedl-android"), "yt-dlp").apply { mkdirs() }
            val ytdlpBin = File(ytdlpDir, "yt-dlp")
            val tmpFile = File(ytdlpDir, "yt-dlp.tmp")
            context.resources.openRawResource(R.raw.ytdlp).use { input ->
                tmpFile.outputStream().use { output -> input.copyTo(output) }
            }
            tmpFile.setExecutable(true, false)
            if (ytdlpBin.exists()) ytdlpBin.delete()
            if (!tmpFile.renameTo(ytdlpBin)) {
                tmpFile.copyTo(ytdlpBin, overwrite = true)
                tmpFile.delete()
            }
            ytdlpBin.setExecutable(true, false)
            File(ytdlpDir, BUNDLED_STAMP_FILE).writeText(BUNDLED_YTDLP_STAMP)
            val ver = formatCurrentVersionLabel()
            _ytDlpVersion.value = ver
            Result.success("已恢复内置抖音修复版内核 ($ver)")
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            _isUpdatingEngine.value = false
        }
    }

    private fun formatCurrentVersionLabel(): String? {
        val raw = runCatching { YoutubeDL.getInstance().version(context) }.getOrNull() ?: return null
        val stampFile = File(File(context.noBackupFilesDir, "youtubedl-android"), "yt-dlp/$BUNDLED_STAMP_FILE")
        val isBundled = runCatching { stampFile.isFile && stampFile.readText().trim() == BUNDLED_YTDLP_STAMP }.getOrDefault(false)
        return if (isBundled) "$raw (抖音修复版)" else raw
    }

    suspend fun updateYtDlp(): Result<String> = withContext(Dispatchers.IO) {
        _isUpdatingEngine.value = true
        try {
            ensureInitialized().getOrThrow()
            val status = YoutubeDL.getInstance().updateYoutubeDL(
                context,
                YoutubeDL.UpdateChannel._NIGHTLY,
            )
            if (status == YoutubeDL.UpdateStatus.DONE) {
                val stampFile = File(File(context.noBackupFilesDir, "youtubedl-android"), "yt-dlp/$BUNDLED_STAMP_FILE")
                runCatching { stampFile.writeText("upstream-nightly") }
            }
            val newVersion = formatCurrentVersionLabel()
            _ytDlpVersion.value = newVersion
            val msg = when (status) {
                YoutubeDL.UpdateStatus.DONE -> "yt-dlp 已更新至最新 Nightly (${newVersion ?: "nightly"})"
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp 已是最新版本 (${newVersion ?: "latest"})"
                else -> "yt-dlp 检查完成 (${newVersion ?: ""})"
            }
            Result.success(msg)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            _isUpdatingEngine.value = false
        }
    }

    /**
     * Fetches real video cover, title, duration, and selectable resolutions/sizes before downloading.
     */
    suspend fun fetchVideoPreview(rawText: String): Result<VideoPreviewInfo> = withContext(Dispatchers.IO) {
        val url = UrlExtractor.extractFirstUrl(rawText)
            ?: return@withContext Result.failure(IllegalArgumentException("未识别到有效的 http/https 链接"))
        runCatching {
            ensureInitialized().getOrThrow()
            val settings = preferences.snapshot()
            val request = YoutubeDLRequest(url).apply {
                addOption("--dump-single-json")
                addOption("--no-playlist")
                addOption("-R", "1")
                addOption("--socket-timeout", "12")
                applyCommonSealNetworkOptions(settings)
            }
            val resp = YoutubeDL.getInstance().execute(request, "preview_${UUID.randomUUID()}", null)
            val rawJson = resp.out.trim().lineSequence().lastOrNull { it.startsWith("{") }
                ?: throw IllegalStateException("未返回有效的媒体信息")
            val parsed = json.decodeFromString<RawYtDlpInfo>(rawJson)

            val formatOptions = buildSelectableFormats(parsed.formats.orEmpty())
            VideoPreviewInfo(
                url = parsed.webpageUrl ?: url,
                title = parsed.title?.takeIf { it.isNotBlank() } ?: url,
                uploader = parsed.uploader ?: parsed.channel ?: "",
                durationSec = (parsed.duration ?: 0.0).toLong().coerceAtLeast(0L),
                thumbnailUrl = parsed.thumbnail?.replace("http://", "https://"),
                formats = formatOptions,
            )
        }
    }

    fun enqueueFromText(
        rawText: String,
        quality: DownloadQualityPreset,
        autoEncrypt: Boolean,
        explicitFormatId: String = "",
        previewTitle: String = "",
    ): Int {
        val urls = UrlExtractor.extractUrls(rawText)
        if (urls.isEmpty()) return 0
        urls.forEachIndexed { idx, url ->
            enqueueSingle(
                url = url,
                quality = quality,
                autoEncrypt = autoEncrypt,
                explicitFormatId = if (idx == 0) explicitFormatId else "",
                previewTitle = if (idx == 0) previewTitle else "",
            )
        }
        return urls.size
    }

    fun enqueueSingle(
        url: String,
        quality: DownloadQualityPreset,
        autoEncrypt: Boolean,
        explicitFormatId: String = "",
        previewTitle: String = "",
    ): String {
        val taskId = UUID.randomUUID().toString()
        val initial = DownloadTaskState(
            id = taskId,
            url = url.trim(),
            title = previewTitle.ifBlank {
                url.trim().removePrefix("https://").removePrefix("http://").take(48)
            },
            quality = quality,
            formatId = explicitFormatId,
            autoEncrypt = autoEncrypt,
            status = DownloadTaskStatus.QUEUED,
            statusLine = "等待下载槽位...",
        )
        _tasks.update { listOf(initial) + it.take(119) }
        persistTaskAsync(initial)
        VaultDownloadService.start(context)

        val job = scope.launch {
            executeTask(initial)
        }
        runningJobs[taskId] = job
        job.invokeOnCompletion { runningJobs.remove(taskId) }
        return taskId
    }

    fun cancelTask(taskId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(taskId) }
        runningJobs.remove(taskId)?.cancel()
        updateTask(taskId, persist = true) {
            if (it.status.isActive) {
                it.copy(status = DownloadTaskStatus.CANCELED, statusLine = "已手动取消", errorMessage = null)
            } else it
        }
    }

    fun retryTask(taskId: String) {
        val target = _tasks.value.firstOrNull { it.id == taskId } ?: return
        if (target.status.isActive) return
        removeTask(taskId)
        enqueueSingle(target.url, target.quality, target.autoEncrypt, target.formatId, target.title)
    }

    fun removeTask(taskId: String) {
        if (runningJobs.containsKey(taskId)) {
            cancelTask(taskId)
        }
        _tasks.update { list -> list.filterNot { it.id == taskId } }
        scope.launch { runCatching { taskDao.deleteById(taskId) } }
    }

    fun clearFinishedTasks() {
        _tasks.update { list -> list.filter { it.status.isActive } }
        scope.launch { runCatching { taskDao.clearFinished() } }
    }

    private suspend fun executeTask(task: DownloadTaskState) {
        val taskTempDir = File(context.cacheDir, "ytdlp_tmp/${task.id}").apply { mkdirs() }
        var externalTempDir: File? = null
        try {
            var downloadedFile: File? = null
            var canDirectEncryptFromInternal = false

            // Stage 1: Network download slot (up to 3 concurrent downloads; released before encryption!)
            downloadSemaphore.withPermit {
                updateTask(task.id, persist = true) {
                    it.copy(status = DownloadTaskStatus.FETCHING_INFO, statusLine = "初始化下载引擎...")
                }
                ensureInitialized().getOrThrow()

                val settings = preferences.snapshot()
                // Zero-copy same-partition staging: when autoEncrypt is ON and Vault is unlocked,
                // keep BOTH temp & output inside internal cacheDir to avoid slow /sdcard FUSE double-copy!
                canDirectEncryptFromInternal = task.autoEncrypt &&
                    session.isUnlocked.value &&
                    session.vaultMode.value == VaultMode.REAL

                val outputDir: File
                val effectiveTempDir: File
                if (canDirectEncryptFromInternal) {
                    outputDir = taskTempDir
                    effectiveTempDir = taskTempDir
                } else {
                    outputDir = sealRepository.resolvePreferredDownloadDir(settings.sealDirectoryPath)
                    val sameFsTmp = File(outputDir, ".tmp_vault/${task.id}")
                    effectiveTempDir = if (sameFsTmp.mkdirs() || sameFsTmp.isDirectory) {
                        externalTempDir = sameFsTmp
                        sameFsTmp
                    } else {
                        taskTempDir
                    }
                }

                val useAria2c = settings.downloadUseAria2c && aria2cInitialized
                updateTask(task.id, persist = true) {
                    it.copy(
                        status = DownloadTaskStatus.DOWNLOADING,
                        statusLine = if (useAria2c) "正在解析并启动多线程拉取..." else "正在解析并拉取媒体流...",
                    )
                }

                val resultPathFile = File(taskTempDir, "output_filepath.txt")
                val request = YoutubeDLRequest(task.url).apply {
                    addOption("--no-mtime")
                    addOption("--no-playlist")
                    addOption("--newline")
                    addOption("--progress")
                    if (useAria2c) {
                        addOption("--downloader", "libaria2c.so")
                        addOption("--downloader", "dash,m3u8:native")
                        addOption(
                            "--downloader-args",
                            "aria2c:-x 16 -s 16 -k 1M --min-split-size=1M --file-allocation=none --retry-wait=1 --max-tries=3 --summary-interval=1",
                        )
                    }
                    // Always enable multi-threaded fragment downloads for HLS/m3u8/DASH streams
                    // (even when aria2c handles progressive HTTPS!)
                    val effectiveFragments = settings.downloadConcurrentFragments.coerceAtLeast(4)
                    addOption("--concurrent-fragments", effectiveFragments)
                    addOption("--buffer-size", "64K")
                    addOption("--http-chunk-size", "10M")
                    addOption("-R", "2")
                    addOption("--extractor-retries", "2")
                    addOption("--fragment-retries", "4")
                    addOption("--socket-timeout", "10")
                    addOption("-P", outputDir.absolutePath)
                    addOption("-P", "temp:${effectiveTempDir.absolutePath}")
                    addOption("-o", "%(title).120B [%(id)s].%(ext)s")
                    // Use --print-to-file instead of --print so yt-dlp does NOT enter --quiet mode and streams live progress!
                    addCommands(listOf("--print-to-file", "after_move:filepath", resultPathFile.absolutePath))

                    if (settings.downloadUseArchive) {
                        val archiveFile = File(context.filesDir, "ytdlp_archive.txt")
                        addOption("--download-archive", archiveFile.absolutePath)
                    }
                    if (settings.downloadSubtitlesEnabled && task.quality != DownloadQualityPreset.AUDIO_ONLY) {
                        addOption("--write-subs")
                        addOption("--write-auto-subs")
                        addOption("--sub-langs", "zh-Hans,zh-Hant,zh,en.*")
                        addOption("--convert-subs", "srt")
                    }

                    applyCommonSealNetworkOptions(settings)

                    if (task.formatId.isNotBlank()) {
                        addOption("-f", task.formatId)
                        if (task.quality != DownloadQualityPreset.AUDIO_ONLY) {
                            addOption("--merge-output-format", "mp4")
                        }
                    } else {
                        // Match Seal's format sorting (`-S proto,vcodec:h264,ext:mp4:m4a`) instead of forcing
                        // `-f bestvideo+bestaudio`, so X/Twitter & Douyin grab fast direct progressive HTTPS MP4
                        // instead of stalling on hundreds of segmented HLS chunks!
                        when (task.quality) {
                            DownloadQualityPreset.BEST -> {
                                addOption("-S", "proto,vcodec:h264,ext:mp4:m4a")
                                addOption("--merge-output-format", "mp4")
                            }
                            DownloadQualityPreset.P1080 -> {
                                addOption("-S", "res:1080,proto,vcodec:h264,ext:mp4:m4a")
                                addOption("--merge-output-format", "mp4")
                            }
                            DownloadQualityPreset.P720 -> {
                                addOption("-S", "res:720,proto,vcodec:h264,ext:mp4:m4a")
                                addOption("--merge-output-format", "mp4")
                            }
                            DownloadQualityPreset.AUDIO_ONLY -> {
                                addOption("-x")
                                addOption("--audio-format", "m4a")
                            }
                        }
                    }

                    // Append optional custom yt-dlp flags cleanly
                    if (settings.downloadCustomArgs.isNotBlank()) {
                        val tokens = settings.downloadCustomArgs.trim().split(Regex("\\s+"))
                        var i = 0
                        while (i < tokens.size) {
                            val tok = tokens[i]
                            if (tok.startsWith("-") && i + 1 < tokens.size && !tokens[i + 1].startsWith("-")) {
                                addOption(tok, tokens[i + 1])
                                i += 2
                            } else {
                                addOption(tok)
                                i++
                            }
                        }
                    }
                }

                val beforeSnapshot = outputDir.listFiles()?.map { it.absolutePath }?.toSet().orEmpty()

                var lastProgressEmitMs = 0L
                var lastStatusWasMerging = false
                val response = YoutubeDL.getInstance().execute(request, task.id) { progress, etaInSeconds, line ->
                    val trimmedLine = line.trim()
                    val isMerging = trimmedLine.contains("[Merger]", ignoreCase = true) ||
                        trimmedLine.contains("Merging formats", ignoreCase = true) ||
                        trimmedLine.contains("[ExtractAudio]", ignoreCase = true)
                    val now = android.os.SystemClock.elapsedRealtime()
                    val statusChanged = isMerging != lastStatusWasMerging
                    if (!statusChanged && progress < 100f && now - lastProgressEmitMs < 120L) {
                        return@execute
                    }
                    lastProgressEmitMs = now
                    lastStatusWasMerging = isMerging
                    val aria2 = parseAria2Progress(trimmedLine)
                    val parsedProgress = when {
                        progress >= 0f -> (progress / 100f).coerceIn(0f, 1f)
                        aria2 != null -> aria2.fraction
                        else -> -1f
                    }

                    updateTask(task.id, persist = false) { cur ->
                        val nextStatus = if (isMerging) DownloadTaskStatus.MERGING else DownloadTaskStatus.DOWNLOADING
                        cur.copy(
                            status = nextStatus,
                            progress = if (parsedProgress >= 0f) parsedProgress else cur.progress,
                            etaSeconds = etaInSeconds,
                            statusLine = when {
                                isMerging -> "FFmpeg 正在无损封装 MP4..."
                                aria2 != null -> aria2.displayLine
                                parsedProgress >= 0f && etaInSeconds > 0L ->
                                    "${(parsedProgress * 100).toInt()}% · 剩余 ${etaInSeconds}s"
                                parsedProgress >= 0f ->
                                    "${(parsedProgress * 100).toInt()}% 下载中..."
                                trimmedLine.isNotEmpty() -> trimmedLine.take(64)
                                else -> cur.statusLine
                            },
                        )
                    }
                }

                val printedPath = runCatching {
                    resultPathFile.takeIf { it.isFile }?.readLines()
                        ?.map { it.trim() }
                        ?.lastOrNull { it.startsWith("/") && File(it).isFile }
                }.getOrNull()
                    ?: response.out
                        .lineSequence()
                        .map { it.trim() }
                        .lastOrNull { it.startsWith("/") && File(it).isFile }

                downloadedFile = printedPath?.let(::File)?.takeIf { it.isFile }
                    ?: outputDir.listFiles()
                        ?.filter {
                            it.isFile &&
                                it.name != "output_filepath.txt" &&
                                it.absolutePath !in beforeSnapshot &&
                                SealHiddenRepository.isValidSealMediaFile(it.name, it.length(), inTmpDir = false)
                        }
                        ?.maxByOrNull { it.lastModified() }
            }

            // Stage 2: Decoupled local AES-256-GCM Vault encryption pipeline (does NOT block next download!)
            val outputFile = downloadedFile
            var encryptedIntoVault = false
            var resolvedOutputHandle: String? = outputFile?.absolutePath
            var queuedForUnlockImport = false
            val finalTitle = outputFile?.nameWithoutExtension ?: task.title

            if (outputFile != null && task.autoEncrypt) {
                if (session.isUnlocked.value && session.vaultMode.value == VaultMode.REAL) {
                    updateTask(task.id, persist = true) {
                        it.copy(
                            title = finalTitle,
                            status = DownloadTaskStatus.IMPORTING,
                            progress = 1f,
                            statusLine = "正在高速加密入库...",
                        )
                    }
                    val siblingSubtitles = findSiblingSubtitles(outputFile)
                    val importSummary = encryptSemaphore.withPermit {
                        mediaRepository.importLocalFiles(
                            files = listOf(outputFile),
                            deleteOriginals = true,
                            targetFolderId = null,
                        )
                    }
                    if (importSummary.importedCount > 0 || importSummary.duplicateCount > 0) {
                        encryptedIntoVault = true
                        val importedId = importSummary.importedMediaIds.firstOrNull()
                        if (importedId != null) {
                            // Auto-attach source platform tag (#X / #抖音 / #YouTube / #B站 / etc.)
                            val platformTag = MediaOrganizeUtils.detectSourcePlatformTag(task.url)
                            if (platformTag != null) {
                                runCatching {
                                    val ent = mediaRepository.getById(importedId)
                                    if (ent != null) {
                                        val merged = MediaOrganizeUtils.applyTagOperation(ent.tags, platformTag, BatchTagMode.ADD)
                                        mediaRepository.updateTags(importedId, merged)
                                    }
                                }
                            }
                            // Auto-encrypt preferred bilingual subtitle sidecar (.srt/.vtt -> encrypted .sub)
                            val preferredSub = siblingSubtitles.firstOrNull { it.name.contains("zh", ignoreCase = true) }
                                ?: siblingSubtitles.firstOrNull()
                            if (preferredSub != null) {
                                mediaRepository.saveEncryptedSubtitle(importedId, preferredSub)
                            }
                        }
                        siblingSubtitles.forEach { runCatching { it.delete() } }
                        resolvedOutputHandle = importedId?.let { "vault:$it" }
                        syncManager.enqueueAutoBackupIfEnabled()
                    }
                } else {
                    // Vault locked while downloading (or locked mid-download): move out of cacheDir if staged internally
                    val persistPath = if (canDirectEncryptFromInternal) {
                        val safeDir = sealRepository.resolvePreferredDownloadDir(preferences.snapshot().sealDirectoryPath)
                        val dest = File(safeDir, outputFile.name)
                        runCatching {
                            outputFile.copyTo(dest, overwrite = true)
                            outputFile.delete()
                            dest.absolutePath
                        }.getOrDefault(outputFile.absolutePath)
                    } else {
                        outputFile.absolutePath
                    }
                    resolvedOutputHandle = persistPath
                    preferences.addPendingAutoEncryptPath(persistPath)
                    queuedForUnlockImport = true
                }
            }

            updateTask(task.id, persist = true) {
                it.copy(
                    title = finalTitle,
                    status = DownloadTaskStatus.COMPLETED,
                    progress = 1f,
                    etaSeconds = 0L,
                    outputFilePath = resolvedOutputHandle,
                    encryptedIntoVault = encryptedIntoVault,
                    statusLine = when {
                        encryptedIntoVault -> "已自动加密导入影库"
                        queuedForUnlockImport -> "已下载，解锁后将自动加密入库"
                        else -> "已保存到私密影库"
                    },
                    errorMessage = null,
                )
            }

            _completionEvents.emit(
                DownloadCompletionEvent(
                    taskId = task.id,
                    title = finalTitle,
                    outputPath = resolvedOutputHandle,
                    encryptedIntoVault = encryptedIntoVault,
                )
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Download failed for ${task.url}", t)
            val currentStatus = _tasks.value.firstOrNull { it.id == task.id }?.status
            if (currentStatus != DownloadTaskStatus.CANCELED) {
                val rawErr = t.localizedMessage
                    ?.lineSequence()
                    ?.lastOrNull { it.contains("ERROR:", ignoreCase = true) }
                    ?.removePrefix("ERROR:")
                    ?.trim()
                    ?: t.localizedMessage?.take(220)
                    ?: "下载失败"

                val hint = when {
                    UrlExtractor.isRootDomainOnly(task.url) ->
                        "\n建议：当前链接仅包含根域名，请复制具体推文或视频的完整链接（如 x.com/用户名/status/...）"
                    rawErr.contains("cookie", true) ||
                        rawErr.contains("login", true) ||
                        rawErr.contains("sign in", true) ||
                        rawErr.contains("nsfw", true) ||
                        rawErr.contains("age", true) ||
                        rawErr.contains("403", true) ||
                        rawErr.contains("authenticate", true) ||
                        rawErr.contains("No video could be found", true) ||
                        rawErr.contains("fresh cookies", true) ->
                        "\n建议：点击右上角「登录 Cookie」登录对应网站（或导入 cookies.txt）后重试"
                    rawErr.contains("Unable to extract", true) ||
                        rawErr.contains("Unsupported URL", true) ->
                        "\n建议：点击右上角「更新内核」升级 yt-dlp 后重试"
                    else -> ""
                }

                updateTask(task.id, persist = true) {
                    it.copy(
                        status = DownloadTaskStatus.FAILED,
                        statusLine = "下载失败",
                        errorMessage = (rawErr + hint).trim(),
                    )
                }
            }
        } finally {
            runCatching { taskTempDir.deleteRecursively() }
            runCatching { externalTempDir?.deleteRecursively() }
        }
    }

    private fun findSiblingSubtitles(videoFile: File): List<File> {
        val parent = videoFile.parentFile ?: return emptyList()
        val stem = videoFile.nameWithoutExtension
        return parent.listFiles()
            ?.filter { f ->
                f.isFile &&
                    f.name.startsWith(stem) &&
                    (f.extension.equals("srt", ignoreCase = true) || f.extension.equals("vtt", ignoreCase = true))
            }
            ?.sortedByDescending { it.length() }
            .orEmpty()
    }

    private fun YoutubeDLRequest.applyCommonSealNetworkOptions(settings: VaultSettingsState) {
        if (settings.downloadCookiesEnabled && settings.downloadCookiesText.isNotBlank()) {
            prepareCookiesFile(settings.downloadCookiesText)?.let { cookieFile ->
                addOption("--cookies", cookieFile.absolutePath)
            }
        }
        if (settings.downloadUserAgent.isNotBlank()) {
            addOption("--add-header", "User-Agent:${settings.downloadUserAgent}")
        }
        if (settings.downloadProxyUrl.isNotBlank()) {
            addOption("--proxy", settings.downloadProxyUrl.trim())
        }
        if (settings.downloadForceIpv4) {
            addOption("-4")
        }
    }

    private fun buildSelectableFormats(rawFormats: List<RawYtDlpFormat>): List<VideoFormatOption> {
        val result = ArrayList<VideoFormatOption>()
        val seenLabels = HashSet<String>()

        rawFormats
            .filter { !it.formatId.isNullOrBlank() }
            .sortedByDescending { (it.height ?: 0) * 10_000 + (if (it.ext == "mp4") 100 else 0) }
            .forEach { f ->
                val id = f.formatId ?: return@forEach
                val isVideo = f.vcodec != null && f.vcodec != "none" && (f.height ?: 0) > 0
                val hasAudio = f.acodec != null && f.acodec != "none"
                if (!isVideo && !hasAudio) return@forEach
                val ext = f.ext.orEmpty().ifBlank { "mp4" }
                val size = f.filesize ?: f.filesizeApprox ?: 0L
                val label = if (isVideo) {
                    "${f.height}p ${ext.uppercase()}"
                } else {
                    "音频 ${ext.uppercase()}"
                }
                if (!seenLabels.add(label)) return@forEach
                val effectiveFormatId = if (isVideo && !hasAudio) "$id+bestaudio/best" else id
                result.add(
                    VideoFormatOption(
                        formatId = effectiveFormatId,
                        label = label,
                        ext = ext,
                        sizeBytes = size,
                        hasAudio = hasAudio,
                        isVideo = isVideo,
                    )
                )
            }
        return result.take(8)
    }

    private fun prepareCookiesFile(cookiesText: String): File? {
        if (cookiesText.isBlank()) return null
        return runCatching {
            val file = File(context.filesDir, "ytdlp_cookies.txt")
            val textHash = cookiesText.hashCode()
            if (file.isFile && file.length() > 0L && textHash == lastWrittenCookiesHash) {
                return@runCatching file
            }
            val parsed = WebViewCookieExtractor.parseNetscapeCookies(cookiesText)
            val content = if (parsed.isNotEmpty()) {
                val normalized = WebViewCookieExtractor.ensureXSubdomainAuthCookies(parsed)
                WebViewCookieExtractor.buildNetscapeFileContent(normalized)
            } else {
                val cleaned = cookiesText.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').trim()
                if (cleaned.startsWith("# Netscape")) "$cleaned\n" else WebViewCookieExtractor.NETSCAPE_HEADER + "$cleaned\n"
            }
            file.writeText(content)
            lastWrittenCookiesHash = textHash
            file
        }.getOrNull()
    }

    private fun updateTask(
        taskId: String,
        persist: Boolean,
        transform: (DownloadTaskState) -> DownloadTaskState,
    ) {
        var updatedItem: DownloadTaskState? = null
        _tasks.update { list ->
            list.map {
                if (it.id == taskId) {
                    transform(it).also { u -> updatedItem = u }
                } else it
            }
        }
        if (persist) {
            updatedItem?.let(::persistTaskAsync)
        }
    }

    private fun persistTaskAsync(task: DownloadTaskState) {
        scope.launch {
            runCatching { taskDao.upsert(task.toEntity()) }
        }
    }

    private fun DownloadTaskState.toEntity(): DownloadTaskEntity = DownloadTaskEntity(
        id = id,
        url = url,
        title = title,
        qualityKey = quality.key,
        formatId = formatId,
        autoEncrypt = autoEncrypt,
        statusName = status.name,
        progress = progress,
        statusLine = statusLine,
        outputFilePath = outputFilePath,
        encryptedIntoVault = encryptedIntoVault,
        errorMessage = errorMessage,
        createdAt = createdAt,
    )

    companion object {
        private const val TAG = "VaultDownloadManager"
        private const val BUNDLED_STAMP_FILE = ".vault_bundled_stamp"
        private const val BUNDLED_YTDLP_STAMP = "2026.12.12-douyin-pr17826-v1"
        private val ARIA2_PROGRESS_REGEX = Regex("""\((\d{1,3})%\)""")
        private val ARIA2_SPEED_REGEX = Regex("""DL:([0-9.]+[A-Za-z]+)""")
        private val ARIA2_ETA_REGEX = Regex("""ETA:([0-9a-zA-Z]+)""")

        internal data class Aria2Progress(
            val fraction: Float,
            val displayLine: String,
        )

        internal fun parseAria2Progress(line: String): Aria2Progress? {
            if (!line.startsWith("[#")) return null
            val pct = ARIA2_PROGRESS_REGEX.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return null
            val speed = ARIA2_SPEED_REGEX.find(line)?.groupValues?.getOrNull(1)
            val eta = ARIA2_ETA_REGEX.find(line)?.groupValues?.getOrNull(1)
            val display = buildString {
                append("$pct%")
                if (!speed.isNullOrBlank()) append(" · $speed/s")
                if (!eta.isNullOrBlank()) append(" · 剩余 $eta")
            }
            return Aria2Progress(
                fraction = (pct / 100f).coerceIn(0f, 1f),
                displayLine = display,
            )
        }
    }
}
