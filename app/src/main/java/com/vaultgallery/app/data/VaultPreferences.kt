package com.vaultgallery.app.data

import android.content.Context
import android.os.Environment
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val Context.vaultDataStore by preferencesDataStore(name = "vault_preferences")

@Serializable
data class VideoPlaybackPref(
    val isLandscape: Boolean = false,
    val resizeMode: Int = 0, // AspectRatioFrameLayout.RESIZE_MODE_FIT
    val speed: Float = 1.0f,
)

@Serializable
data class LocalPlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
)

enum class GalleryLayoutMode(val label: String) {
    VIDEO_LIST("宽屏列表"),
    GRID_2("2列大图"),
    GRID_3("3列紧凑"),
    GRID_4("4列高密"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色模式"),
    DARK("深色模式"),
}

enum class SubtitleSizePreset(val label: String, val fraction: Float) {
    SMALL("小", 0.042f),
    MEDIUM("中", 0.056f),
    LARGE("大", 0.072f),
    XLARGE("特大", 0.090f),
}

enum class SubtitleColorPreset(val label: String, val argb: Int) {
    WHITE("白色", 0xFFFFFFFF.toInt()),
    YELLOW("黄色", 0xFFFFE066.toInt()),
    CYAN("亮青", 0xFF7DD3FC.toInt()),
}

enum class SubtitleBgPreset(val label: String, val argb: Int) {
    NONE("无背景", 0x00000000),
    SEMI_BLACK("半透明黑", 0x99000000.toInt()),
    SOLID_BLACK("实色黑", 0xE6000000.toInt()),
}

enum class UnlockMethod(val key: String, val label: String) {
    BIOMETRIC("BIOMETRIC", "指纹 / 面容解锁"),
    PASSWORD("PASSWORD", "密码解锁");

    companion object {
        fun fromKey(key: String?): UnlockMethod? = entries.firstOrNull { it.key == key }
    }
}

data class VaultSettingsState(
    val autoLockOnBackground: Boolean = true,
    val backgroundLockGraceMinutes: Int = 5, // 0 = immediate, 1 / 5 / 10 / 30 min grace period
    val lastUnlockMethod: UnlockMethod? = null,
    val flagSecureEnabled: Boolean = true,
    val autoBackupEnabled: Boolean = true,
    val wifiOnlyBackup: Boolean = true,
    val driveConnected: Boolean = false,
    val lastSyncTimestamp: Long = 0L,
    val lastBackupVerifiedAt: Long = 0L,
    val verifiedDriveFileIds: Set<String> = emptySet(),
    val recentSearchQueries: List<String> = emptyList(),
    // Player gesture preferences (Section 6 & 10.3)
    val doubleTapSeekSeconds: Int = 10,
    val longPressSpeed: Float = 2.0f,
    val autoRotateVideo: Boolean = false,
    val gestureBrightnessEnabled: Boolean = true,
    val gestureVolumeEnabled: Boolean = true,
    val gestureSeekEnabled: Boolean = true,
    val gestureLongPressEnabled: Boolean = true,
    val gestureHintSeen: Boolean = false,
    // Subtitle styling preferences (Section 7.2)
    val subtitleSize: SubtitleSizePreset = SubtitleSizePreset.MEDIUM,
    val subtitleColor: SubtitleColorPreset = SubtitleColorPreset.WHITE,
    val subtitleBg: SubtitleBgPreset = SubtitleBgPreset.SEMI_BLACK,
    val subtitleOutlineEnabled: Boolean = true,
    // Cloud streaming cache limit (MB)
    val remoteCacheLimitMb: Int = 1024,
    // Seal hidden folder integration
    val sealDirectoryPath: String = defaultSealHiddenPath(),
    val includeSealTmp: Boolean = true,
    val deleteSealOriginalAfterImport: Boolean = false,
    val favoriteSealPaths: Set<String> = emptySet(),
    val sealBannerDismissedCount: Int = 0,
    // TikTok Feed preferences
    val feedShuffleMode: Boolean = false,
    val feedAutoScrollNext: Boolean = false,
    val feedFillScreen: Boolean = false,
    // Built-in Seal/yt-dlp Downloader preferences
    val downloadQuality: String = "BEST",
    val downloadAutoEncrypt: Boolean = true,
    val downloadUseAria2c: Boolean = true,
    val quickDownloadAutoStart: Boolean = true,
    val pendingAutoEncryptPaths: Set<String> = emptySet(),
    val downloadCookiesEnabled: Boolean = true,
    val downloadCookiesText: String = "",
    val downloadUserAgent: String = "",
    val downloadProxyUrl: String = "",
    val downloadForceIpv4: Boolean = false,
    val downloadConcurrentFragments: Int = 4,
    val downloadUseArchive: Boolean = false,
    val downloadSubtitlesEnabled: Boolean = false,
    val downloadCustomArgs: String = "",
    // WebDAV / NAS zero-knowledge encrypted backup (password stored encrypted via Android Keystore)
    val webdavServerUrl: String = "",
    val webdavUsername: String = "",
    val webdavEncryptedPassword: String = "",
    val webdavRemoteFolder: String = "VaultGallery",
    val webdavLastSyncAt: Long = 0L,
    // Appearance, UX v2.2/v3.0 & Panic Lock sensors
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val oledPureBlack: Boolean = false,
    val layoutMode: GalleryLayoutMode = GalleryLayoutMode.VIDEO_LIST,
    val swipeActionsEnabled: Boolean = true,
    val livePreviewEnabled: Boolean = true,
    val feedOneHandedMode: Boolean = false,
    val aiIndexOnlyCharging: Boolean = true,
    val aiModelMirror: String = "HF_MIRROR",
    val customAiTags: List<String> = emptyList(),
    val panicShakeEnabled: Boolean = false,
    val panicFlipFaceDownEnabled: Boolean = false,
) {
    companion object {
        fun defaultSealHiddenPath(): String {
            return File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                ".Seal",
            ).absolutePath
        }
    }
}

class VaultPreferences(private val context: Context) {
    private object Keys {
        val AUTO_LOCK = booleanPreferencesKey("auto_lock_on_background")
        val BACKGROUND_LOCK_GRACE_MIN = intPreferencesKey("background_lock_grace_minutes")
        val LAST_UNLOCK_METHOD = stringPreferencesKey("last_unlock_method")
        val FLAG_SECURE = booleanPreferencesKey("flag_secure_enabled")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup_enabled")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_backup")
        val DRIVE_CONNECTED = booleanPreferencesKey("drive_connected")
        val LAST_SYNC = longPreferencesKey("last_sync_timestamp")
        val LAST_BACKUP_VERIFIED_AT = longPreferencesKey("last_backup_verified_at")
        val VERIFIED_DRIVE_FILE_IDS = stringSetPreferencesKey("verified_drive_file_ids")
        val RECENT_SEARCH_QUERIES = stringPreferencesKey("recent_search_queries_json")
        val DOUBLE_TAP_SEEK_SEC = intPreferencesKey("double_tap_seek_seconds")
        val LONG_PRESS_SPEED = floatPreferencesKey("long_press_speed")
        val AUTO_ROTATE_VIDEO = booleanPreferencesKey("auto_rotate_video")
        val GESTURE_BRIGHTNESS = booleanPreferencesKey("gesture_brightness_enabled")
        val GESTURE_VOLUME = booleanPreferencesKey("gesture_volume_enabled")
        val GESTURE_SEEK = booleanPreferencesKey("gesture_seek_enabled")
        val GESTURE_LONG_PRESS = booleanPreferencesKey("gesture_long_press_enabled")
        val GESTURE_HINT_SEEN = booleanPreferencesKey("gesture_hint_seen")
        val SUBTITLE_SIZE = stringPreferencesKey("subtitle_size_preset")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color_preset")
        val SUBTITLE_BG = stringPreferencesKey("subtitle_bg_preset")
        val SUBTITLE_OUTLINE = booleanPreferencesKey("subtitle_outline_enabled")
        val REMOTE_CACHE_LIMIT_MB = intPreferencesKey("remote_cache_limit_mb")
        val SEAL_DIR_PATH = stringPreferencesKey("seal_directory_path")
        val INCLUDE_SEAL_TMP = booleanPreferencesKey("include_seal_tmp")
        val DELETE_SEAL_AFTER_IMPORT = booleanPreferencesKey("delete_seal_after_import")
        val FAVORITE_SEAL_PATHS = stringSetPreferencesKey("favorite_seal_paths")
        val SEAL_BANNER_DISMISSED_COUNT = intPreferencesKey("seal_banner_dismissed_count")
        val FEED_SHUFFLE_MODE = booleanPreferencesKey("feed_shuffle_mode")
        val FEED_AUTO_SCROLL_NEXT = booleanPreferencesKey("feed_auto_scroll_next")
        val FEED_FILL_SCREEN = booleanPreferencesKey("feed_fill_screen")
        val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
        val DOWNLOAD_AUTO_ENCRYPT = booleanPreferencesKey("download_auto_encrypt_v2")
        val DOWNLOAD_USE_ARIA2C = booleanPreferencesKey("download_use_aria2c")
        val QUICK_DOWNLOAD_AUTO_START = booleanPreferencesKey("quick_download_auto_start")
        val PENDING_AUTO_ENCRYPT_PATHS = stringSetPreferencesKey("pending_auto_encrypt_paths")
        val DOWNLOAD_COOKIES_ENABLED = booleanPreferencesKey("download_cookies_enabled")
        val DOWNLOAD_COOKIES_TEXT = stringPreferencesKey("download_cookies_text")
        val DOWNLOAD_USER_AGENT = stringPreferencesKey("download_user_agent")
        val DOWNLOAD_PROXY_URL = stringPreferencesKey("download_proxy_url")
        val DOWNLOAD_FORCE_IPV4 = booleanPreferencesKey("download_force_ipv4")
        val DOWNLOAD_CONCURRENT_FRAGMENTS = intPreferencesKey("download_concurrent_fragments")
        val DOWNLOAD_USE_ARCHIVE = booleanPreferencesKey("download_use_archive")
        val DOWNLOAD_SUBTITLES_ENABLED = booleanPreferencesKey("download_subtitles_enabled")
        val DOWNLOAD_CUSTOM_ARGS = stringPreferencesKey("download_custom_args")
        val WEBDAV_SERVER_URL = stringPreferencesKey("webdav_server_url")
        val WEBDAV_USERNAME = stringPreferencesKey("webdav_username")
        val WEBDAV_ENCRYPTED_PASSWORD = stringPreferencesKey("webdav_encrypted_password")
        val WEBDAV_REMOTE_FOLDER = stringPreferencesKey("webdav_remote_folder")
        val WEBDAV_LAST_SYNC_AT = longPreferencesKey("webdav_last_sync_at")
        val LOCAL_PLAYBACK_PROGRESS = stringPreferencesKey("local_playback_progress_json")
        val THEME_MODE = stringPreferencesKey("app_theme_mode")
        val OLED_PURE_BLACK = booleanPreferencesKey("oled_pure_black")
        val LAYOUT_MODE = stringPreferencesKey("gallery_layout_mode")
        val SWIPE_ACTIONS_ENABLED = booleanPreferencesKey("swipe_actions_enabled")
        val LIVE_PREVIEW_ENABLED = booleanPreferencesKey("live_preview_enabled")
        val FEED_ONE_HANDED_MODE = booleanPreferencesKey("feed_one_handed_mode")
        val AI_INDEX_ONLY_CHARGING = booleanPreferencesKey("ai_index_only_charging")
        val AI_MODEL_MIRROR = stringPreferencesKey("ai_model_mirror")
        val CUSTOM_AI_TAGS = stringPreferencesKey("custom_ai_tags_json")
        val PANIC_SHAKE = booleanPreferencesKey("panic_shake_enabled")
        val PANIC_FLIP = booleanPreferencesKey("panic_flip_face_down_enabled")
        val VIDEO_PLAYBACK_PREFS = stringPreferencesKey("video_playback_prefs_json")
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val settingsFlow: Flow<VaultSettingsState> = context.vaultDataStore.data.map { prefs ->
        val layout = prefs[Keys.LAYOUT_MODE]?.let {
            runCatching { GalleryLayoutMode.valueOf(it) }.getOrNull()
        } ?: GalleryLayoutMode.VIDEO_LIST
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.SYSTEM
        val subSize = prefs[Keys.SUBTITLE_SIZE]?.let {
            runCatching { SubtitleSizePreset.valueOf(it) }.getOrNull()
        } ?: SubtitleSizePreset.MEDIUM
        val subColor = prefs[Keys.SUBTITLE_COLOR]?.let {
            runCatching { SubtitleColorPreset.valueOf(it) }.getOrNull()
        } ?: SubtitleColorPreset.WHITE
        val subBg = prefs[Keys.SUBTITLE_BG]?.let {
            runCatching { SubtitleBgPreset.valueOf(it) }.getOrNull()
        } ?: SubtitleBgPreset.SEMI_BLACK

        VaultSettingsState(
            autoLockOnBackground = prefs[Keys.AUTO_LOCK] ?: true,
            backgroundLockGraceMinutes = prefs[Keys.BACKGROUND_LOCK_GRACE_MIN] ?: 5,
            lastUnlockMethod = UnlockMethod.fromKey(prefs[Keys.LAST_UNLOCK_METHOD]),
            flagSecureEnabled = prefs[Keys.FLAG_SECURE] ?: true,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP] ?: true,
            wifiOnlyBackup = prefs[Keys.WIFI_ONLY] ?: true,
            driveConnected = prefs[Keys.DRIVE_CONNECTED] ?: false,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC] ?: 0L,
            lastBackupVerifiedAt = prefs[Keys.LAST_BACKUP_VERIFIED_AT] ?: 0L,
            verifiedDriveFileIds = prefs[Keys.VERIFIED_DRIVE_FILE_IDS] ?: emptySet(),
            recentSearchQueries = prefs[Keys.RECENT_SEARCH_QUERIES]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList(),
            doubleTapSeekSeconds = prefs[Keys.DOUBLE_TAP_SEEK_SEC] ?: 10,
            longPressSpeed = prefs[Keys.LONG_PRESS_SPEED] ?: 2.0f,
            autoRotateVideo = prefs[Keys.AUTO_ROTATE_VIDEO] ?: false,
            gestureBrightnessEnabled = prefs[Keys.GESTURE_BRIGHTNESS] ?: true,
            gestureVolumeEnabled = prefs[Keys.GESTURE_VOLUME] ?: true,
            gestureSeekEnabled = prefs[Keys.GESTURE_SEEK] ?: true,
            gestureLongPressEnabled = prefs[Keys.GESTURE_LONG_PRESS] ?: true,
            gestureHintSeen = prefs[Keys.GESTURE_HINT_SEEN] ?: false,
            subtitleSize = subSize,
            subtitleColor = subColor,
            subtitleBg = subBg,
            subtitleOutlineEnabled = prefs[Keys.SUBTITLE_OUTLINE] ?: true,
            remoteCacheLimitMb = prefs[Keys.REMOTE_CACHE_LIMIT_MB] ?: 1024,
            sealDirectoryPath = prefs[Keys.SEAL_DIR_PATH] ?: VaultSettingsState.defaultSealHiddenPath(),
            includeSealTmp = prefs[Keys.INCLUDE_SEAL_TMP] ?: true,
            deleteSealOriginalAfterImport = prefs[Keys.DELETE_SEAL_AFTER_IMPORT] ?: false,
            favoriteSealPaths = prefs[Keys.FAVORITE_SEAL_PATHS] ?: emptySet(),
            sealBannerDismissedCount = prefs[Keys.SEAL_BANNER_DISMISSED_COUNT] ?: 0,
            feedShuffleMode = prefs[Keys.FEED_SHUFFLE_MODE] ?: false,
            feedAutoScrollNext = prefs[Keys.FEED_AUTO_SCROLL_NEXT] ?: false,
            feedFillScreen = prefs[Keys.FEED_FILL_SCREEN] ?: false,
            downloadQuality = prefs[Keys.DOWNLOAD_QUALITY] ?: "BEST",
            downloadAutoEncrypt = prefs[Keys.DOWNLOAD_AUTO_ENCRYPT] ?: true,
            downloadUseAria2c = prefs[Keys.DOWNLOAD_USE_ARIA2C] ?: true,
            quickDownloadAutoStart = prefs[Keys.QUICK_DOWNLOAD_AUTO_START] ?: true,
            pendingAutoEncryptPaths = prefs[Keys.PENDING_AUTO_ENCRYPT_PATHS] ?: emptySet(),
            downloadCookiesEnabled = prefs[Keys.DOWNLOAD_COOKIES_ENABLED] ?: true,
            downloadCookiesText = prefs[Keys.DOWNLOAD_COOKIES_TEXT] ?: "",
            downloadUserAgent = prefs[Keys.DOWNLOAD_USER_AGENT] ?: "",
            downloadProxyUrl = prefs[Keys.DOWNLOAD_PROXY_URL] ?: "",
            downloadForceIpv4 = prefs[Keys.DOWNLOAD_FORCE_IPV4] ?: false,
            downloadConcurrentFragments = prefs[Keys.DOWNLOAD_CONCURRENT_FRAGMENTS] ?: 4,
            downloadUseArchive = prefs[Keys.DOWNLOAD_USE_ARCHIVE] ?: false,
            downloadSubtitlesEnabled = prefs[Keys.DOWNLOAD_SUBTITLES_ENABLED] ?: false,
            downloadCustomArgs = prefs[Keys.DOWNLOAD_CUSTOM_ARGS] ?: "",
            webdavServerUrl = prefs[Keys.WEBDAV_SERVER_URL] ?: "",
            webdavUsername = prefs[Keys.WEBDAV_USERNAME] ?: "",
            webdavEncryptedPassword = prefs[Keys.WEBDAV_ENCRYPTED_PASSWORD] ?: "",
            webdavRemoteFolder = prefs[Keys.WEBDAV_REMOTE_FOLDER] ?: "VaultGallery",
            webdavLastSyncAt = prefs[Keys.WEBDAV_LAST_SYNC_AT] ?: 0L,
            themeMode = theme,
            oledPureBlack = prefs[Keys.OLED_PURE_BLACK] ?: false,
            layoutMode = layout,
            swipeActionsEnabled = prefs[Keys.SWIPE_ACTIONS_ENABLED] ?: true,
            livePreviewEnabled = prefs[Keys.LIVE_PREVIEW_ENABLED] ?: true,
            feedOneHandedMode = prefs[Keys.FEED_ONE_HANDED_MODE] ?: false,
            aiIndexOnlyCharging = prefs[Keys.AI_INDEX_ONLY_CHARGING] ?: true,
            aiModelMirror = prefs[Keys.AI_MODEL_MIRROR] ?: "HF_MIRROR",
            customAiTags = prefs[Keys.CUSTOM_AI_TAGS]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList(),
            panicShakeEnabled = prefs[Keys.PANIC_SHAKE] ?: false,
            panicFlipFaceDownEnabled = prefs[Keys.PANIC_FLIP] ?: false,
        )
    }

    val localPlaybackProgressFlow: Flow<Map<String, LocalPlaybackProgress>> =
        context.vaultDataStore.data.map { prefs ->
            val raw = prefs[Keys.LOCAL_PLAYBACK_PROGRESS] ?: return@map emptyMap()
            runCatching { json.decodeFromString<Map<String, LocalPlaybackProgress>>(raw) }
                .getOrDefault(emptyMap())
        }

    suspend fun snapshot(): VaultSettingsState = settingsFlow.first()

    suspend fun setAutoLockOnBackground(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.AUTO_LOCK] = enabled }
    }

    suspend fun setBackgroundLockGraceMinutes(minutes: Int) {
        context.vaultDataStore.edit { it[Keys.BACKGROUND_LOCK_GRACE_MIN] = minutes.coerceIn(0, 120) }
    }

    suspend fun setLastUnlockMethod(method: UnlockMethod) {
        context.vaultDataStore.edit { it[Keys.LAST_UNLOCK_METHOD] = method.key }
    }

    suspend fun setFlagSecureEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.FLAG_SECURE] = enabled }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.AUTO_BACKUP] = enabled }
    }

    suspend fun setWifiOnlyBackup(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setDriveConnected(connected: Boolean) {
        context.vaultDataStore.edit { it[Keys.DRIVE_CONNECTED] = connected }
    }

    suspend fun setLastSyncTimestamp(timestamp: Long) {
        context.vaultDataStore.edit { it[Keys.LAST_SYNC] = timestamp }
    }

    suspend fun saveBackupVerificationSnapshot(verifiedAt: Long, verifiedIds: Set<String>) {
        context.vaultDataStore.edit {
            it[Keys.LAST_BACKUP_VERIFIED_AT] = verifiedAt
            it[Keys.VERIFIED_DRIVE_FILE_IDS] = verifiedIds
        }
    }

    suspend fun addRecentSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        context.vaultDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCH_QUERIES]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }).take(12)
            prefs[Keys.RECENT_SEARCH_QUERIES] = json.encodeToString(updated)
        }
    }

    suspend fun removeRecentSearchQuery(query: String) {
        context.vaultDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCH_QUERIES]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            } ?: return@edit
            val updated = current.filterNot { it.equals(query, ignoreCase = true) }
            prefs[Keys.RECENT_SEARCH_QUERIES] = json.encodeToString(updated)
        }
    }

    suspend fun clearRecentSearchQueries() {
        context.vaultDataStore.edit { it.remove(Keys.RECENT_SEARCH_QUERIES) }
    }

    suspend fun setDoubleTapSeekSeconds(seconds: Int) {
        context.vaultDataStore.edit { it[Keys.DOUBLE_TAP_SEEK_SEC] = seconds.coerceIn(3, 60) }
    }

    suspend fun setLongPressSpeed(speed: Float) {
        context.vaultDataStore.edit { it[Keys.LONG_PRESS_SPEED] = speed.coerceIn(1.25f, 4.0f) }
    }

    suspend fun setAutoRotateVideo(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.AUTO_ROTATE_VIDEO] = enabled }
    }

    suspend fun setGestureBrightnessEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.GESTURE_BRIGHTNESS] = enabled }
    }

    suspend fun setGestureVolumeEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.GESTURE_VOLUME] = enabled }
    }

    suspend fun setGestureSeekEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.GESTURE_SEEK] = enabled }
    }

    suspend fun setGestureLongPressEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.GESTURE_LONG_PRESS] = enabled }
    }

    suspend fun markGestureHintSeen() {
        context.vaultDataStore.edit { it[Keys.GESTURE_HINT_SEEN] = true }
    }

    suspend fun setSubtitleSize(preset: SubtitleSizePreset) {
        context.vaultDataStore.edit { it[Keys.SUBTITLE_SIZE] = preset.name }
    }

    suspend fun setSubtitleColor(preset: SubtitleColorPreset) {
        context.vaultDataStore.edit { it[Keys.SUBTITLE_COLOR] = preset.name }
    }

    suspend fun setSubtitleBg(preset: SubtitleBgPreset) {
        context.vaultDataStore.edit { it[Keys.SUBTITLE_BG] = preset.name }
    }

    suspend fun setSubtitleOutlineEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.SUBTITLE_OUTLINE] = enabled }
    }

    suspend fun setRemoteCacheLimitMb(limitMb: Int) {
        context.vaultDataStore.edit { it[Keys.REMOTE_CACHE_LIMIT_MB] = limitMb.coerceIn(128, 8192) }
    }

    suspend fun setSealDirectoryPath(path: String) {
        context.vaultDataStore.edit { it[Keys.SEAL_DIR_PATH] = path.trim() }
    }

    suspend fun setIncludeSealTmp(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.INCLUDE_SEAL_TMP] = enabled }
    }

    suspend fun setDeleteSealOriginalAfterImport(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.DELETE_SEAL_AFTER_IMPORT] = enabled }
    }

    suspend fun toggleFavoriteSealPath(path: String): Boolean {
        var nowFavorite = false
        context.vaultDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_SEAL_PATHS]?.toMutableSet() ?: mutableSetOf()
            nowFavorite = if (path in current) {
                current.remove(path)
                false
            } else {
                current.add(path)
                true
            }
            prefs[Keys.FAVORITE_SEAL_PATHS] = current
        }
        return nowFavorite
    }

    suspend fun removeFavoriteSealPaths(paths: Collection<String>) {
        context.vaultDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_SEAL_PATHS]?.toMutableSet() ?: return@edit
            current.removeAll(paths.toSet())
            prefs[Keys.FAVORITE_SEAL_PATHS] = current
        }
    }

    suspend fun setFeedShuffleMode(shuffle: Boolean) {
        context.vaultDataStore.edit { it[Keys.FEED_SHUFFLE_MODE] = shuffle }
    }

    suspend fun setFeedAutoScrollNext(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.FEED_AUTO_SCROLL_NEXT] = enabled }
    }

    suspend fun setFeedFillScreen(fill: Boolean) {
        context.vaultDataStore.edit { it[Keys.FEED_FILL_SCREEN] = fill }
    }

    suspend fun setSealBannerDismissedCount(count: Int) {
        context.vaultDataStore.edit { it[Keys.SEAL_BANNER_DISMISSED_COUNT] = count }
    }

    suspend fun setDownloadQuality(quality: String) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_QUALITY] = quality }
    }

    suspend fun setDownloadAutoEncrypt(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_AUTO_ENCRYPT] = enabled }
    }

    suspend fun setDownloadUseAria2c(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_USE_ARIA2C] = enabled }
    }

    suspend fun setQuickDownloadAutoStart(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.QUICK_DOWNLOAD_AUTO_START] = enabled }
    }

    suspend fun addPendingAutoEncryptPath(path: String) {
        context.vaultDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_AUTO_ENCRYPT_PATHS]?.toMutableSet() ?: mutableSetOf()
            current.add(path)
            prefs[Keys.PENDING_AUTO_ENCRYPT_PATHS] = current
        }
    }

    suspend fun drainPendingAutoEncryptPaths(): List<String> {
        var drained: List<String> = emptyList()
        context.vaultDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_AUTO_ENCRYPT_PATHS].orEmpty()
            drained = current.toList()
            if (current.isNotEmpty()) {
                prefs[Keys.PENDING_AUTO_ENCRYPT_PATHS] = emptySet()
            }
        }
        return drained
    }

    suspend fun setDownloadCookiesEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_COOKIES_ENABLED] = enabled }
    }

    suspend fun setDownloadCookiesText(cookies: String) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_COOKIES_TEXT] = cookies }
    }

    suspend fun setDownloadUserAgent(userAgent: String) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_USER_AGENT] = userAgent.trim() }
    }

    suspend fun setDownloadProxyUrl(proxyUrl: String) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_PROXY_URL] = proxyUrl.trim() }
    }

    suspend fun setDownloadForceIpv4(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_FORCE_IPV4] = enabled }
    }

    suspend fun setDownloadConcurrentFragments(count: Int) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_CONCURRENT_FRAGMENTS] = count.coerceIn(1, 16) }
    }

    suspend fun setDownloadUseArchive(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_USE_ARCHIVE] = enabled }
    }

    suspend fun setDownloadSubtitlesEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_SUBTITLES_ENABLED] = enabled }
    }

    suspend fun setDownloadCustomArgs(args: String) {
        context.vaultDataStore.edit { it[Keys.DOWNLOAD_CUSTOM_ARGS] = args.trim() }
    }

    suspend fun saveWebDavConfig(
        serverUrl: String,
        username: String,
        encryptedPassword: String,
        remoteFolder: String,
    ) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.WEBDAV_SERVER_URL] = serverUrl.trim()
            prefs[Keys.WEBDAV_USERNAME] = username.trim()
            prefs[Keys.WEBDAV_ENCRYPTED_PASSWORD] = encryptedPassword
            prefs[Keys.WEBDAV_REMOTE_FOLDER] = remoteFolder.trim().ifBlank { "VaultGallery" }
        }
    }

    suspend fun setWebDavLastSyncAt(epochMs: Long) {
        context.vaultDataStore.edit { it[Keys.WEBDAV_LAST_SYNC_AT] = epochMs }
    }

    suspend fun clearWebDavConfig() {
        context.vaultDataStore.edit { prefs ->
            prefs.remove(Keys.WEBDAV_SERVER_URL)
            prefs.remove(Keys.WEBDAV_USERNAME)
            prefs.remove(Keys.WEBDAV_ENCRYPTED_PASSWORD)
            prefs.remove(Keys.WEBDAV_REMOTE_FOLDER)
            prefs.remove(Keys.WEBDAV_LAST_SYNC_AT)
        }
    }

    suspend fun saveLocalPlaybackProgress(path: String, positionMs: Long, durationMs: Long) {
        context.vaultDataStore.edit { prefs ->
            val currentMap = prefs[Keys.LOCAL_PLAYBACK_PROGRESS]?.let { raw ->
                runCatching { json.decodeFromString<LinkedHashMap<String, LocalPlaybackProgress>>(raw) }.getOrNull()
            } ?: linkedMapOf()
            currentMap.remove(path)
            if (positionMs > 2_000L && (durationMs <= 0L || durationMs - positionMs > 3_000L)) {
                currentMap[path] = LocalPlaybackProgress(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    lastPlayedAt = System.currentTimeMillis(),
                )
            }
            while (currentMap.size > 500) {
                val oldestKey = currentMap.keys.firstOrNull() ?: break
                currentMap.remove(oldestKey)
            }
            prefs[Keys.LOCAL_PLAYBACK_PROGRESS] = json.encodeToString<Map<String, LocalPlaybackProgress>>(currentMap)
        }
    }

    suspend fun removeLocalPlaybackProgress(paths: Collection<String>) {
        context.vaultDataStore.edit { prefs ->
            val currentMap = prefs[Keys.LOCAL_PLAYBACK_PROGRESS]?.let { raw ->
                runCatching { json.decodeFromString<LinkedHashMap<String, LocalPlaybackProgress>>(raw) }.getOrNull()
            } ?: return@edit
            paths.forEach { currentMap.remove(it) }
            prefs[Keys.LOCAL_PLAYBACK_PROGRESS] = json.encodeToString<Map<String, LocalPlaybackProgress>>(currentMap)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.vaultDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setOledPureBlack(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.OLED_PURE_BLACK] = enabled }
    }

    suspend fun setLayoutMode(mode: GalleryLayoutMode) {
        context.vaultDataStore.edit { it[Keys.LAYOUT_MODE] = mode.name }
    }

    suspend fun setSwipeActionsEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.SWIPE_ACTIONS_ENABLED] = enabled }
    }

    suspend fun setLivePreviewEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.LIVE_PREVIEW_ENABLED] = enabled }
    }

    suspend fun setFeedOneHandedMode(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.FEED_ONE_HANDED_MODE] = enabled }
    }

    suspend fun setAiIndexOnlyCharging(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.AI_INDEX_ONLY_CHARGING] = enabled }
    }

    suspend fun setAiModelMirror(mirror: String) {
        context.vaultDataStore.edit { it[Keys.AI_MODEL_MIRROR] = mirror }
    }

    suspend fun addCustomAiTag(tag: String) {
        val cleaned = tag.trim().removePrefix("#")
        if (cleaned.isEmpty()) return
        context.vaultDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_AI_TAGS]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = (listOf(cleaned) + current.filterNot { it.equals(cleaned, ignoreCase = true) }).take(30)
            prefs[Keys.CUSTOM_AI_TAGS] = json.encodeToString(updated)
        }
    }

    suspend fun removeCustomAiTag(tag: String) {
        context.vaultDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_AI_TAGS]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            } ?: return@edit
            val updated = current.filterNot { it.equals(tag, ignoreCase = true) }
            prefs[Keys.CUSTOM_AI_TAGS] = json.encodeToString(updated)
        }
    }

    suspend fun setPanicShakeEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.PANIC_SHAKE] = enabled }
    }

    suspend fun setPanicFlipFaceDownEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.PANIC_FLIP] = enabled }
    }

    suspend fun getVideoPlaybackPref(videoKey: String): VideoPlaybackPref? {
        val raw = context.vaultDataStore.data.first()[Keys.VIDEO_PLAYBACK_PREFS] ?: return null
        val map = runCatching { json.decodeFromString<Map<String, VideoPlaybackPref>>(raw) }.getOrNull()
        return map?.get(videoKey)
    }

    suspend fun saveVideoPlaybackPref(videoKey: String, pref: VideoPlaybackPref) {
        context.vaultDataStore.edit { prefs ->
            val currentMap = prefs[Keys.VIDEO_PLAYBACK_PREFS]?.let { raw ->
                runCatching { json.decodeFromString<LinkedHashMap<String, VideoPlaybackPref>>(raw) }.getOrNull()
            } ?: linkedMapOf()

            currentMap.remove(videoKey)
            currentMap[videoKey] = pref
            while (currentMap.size > 1_000) {
                val oldestKey = currentMap.keys.firstOrNull() ?: break
                currentMap.remove(oldestKey)
            }
            prefs[Keys.VIDEO_PLAYBACK_PREFS] = json.encodeToString<Map<String, VideoPlaybackPref>>(currentMap)
        }
    }
}
