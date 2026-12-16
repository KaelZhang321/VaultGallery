package com.vaultgallery.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.cloud.SyncProgressState
import com.vaultgallery.app.data.SealTmpJunkSummary
import com.vaultgallery.app.data.SubtitleBgPreset
import com.vaultgallery.app.data.SubtitleColorPreset
import com.vaultgallery.app.data.SubtitleSizePreset
import com.vaultgallery.app.data.ThemeMode
import com.vaultgallery.app.data.VaultSettingsState
import com.vaultgallery.app.download.WebViewCookieExtractor
import com.vaultgallery.app.security.AppDisguisePreset
import com.vaultgallery.app.ui.theme.GlassCard
import com.vaultgallery.app.ui.theme.ObsidianBackdrop
import com.vaultgallery.app.ui.theme.VaultTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: VaultSettingsState,
    syncState: SyncProgressState,
    remoteCacheBytes: Long,
    sealTmpJunkSummary: SealTmpJunkSummary,
    biometricEnabled: Boolean,
    biometricHardwareAvailable: Boolean,
    isDecoyMode: Boolean,
    decoyConfigured: Boolean,
    currentDisguise: AppDisguisePreset,
    onSetThemeMode: (ThemeMode) -> Unit,
    onToggleOledPureBlack: (Boolean) -> Unit = {},
    onToggleSwipeActions: (Boolean) -> Unit = {},
    onToggleLivePreview: (Boolean) -> Unit = {},
    onToggleFeedOneHanded: (Boolean) -> Unit = {},
    onRefreshCacheSize: () -> Unit,
    onConnectOrSyncDrive: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onSetDoubleTapSeekSec: (Int) -> Unit,
    onSetLongPressSpeed: (Float) -> Unit,
    onToggleAutoRotateVideo: (Boolean) -> Unit,
    onToggleGestureBrightness: (Boolean) -> Unit,
    onToggleGestureVolume: (Boolean) -> Unit,
    onToggleGestureSeek: (Boolean) -> Unit,
    onToggleGestureLongPress: (Boolean) -> Unit,
    onSetSubtitleSize: (SubtitleSizePreset) -> Unit,
    onSetSubtitleColor: (SubtitleColorPreset) -> Unit,
    onSetSubtitleBg: (SubtitleBgPreset) -> Unit,
    onToggleSubtitleOutline: (Boolean) -> Unit,
    onSetRemoteCacheLimitMb: (Int) -> Unit,
    onClearRemoteCache: () -> Unit,
    onOpenCookieLogin: () -> Unit,
    onClearDownloadCookies: () -> Unit,
    onToggleDownloadCookiesEnabled: (Boolean) -> Unit,
    onToggleDownloadForceIpv4: (Boolean) -> Unit,
    onSetDownloadConcurrentFragments: (Int) -> Unit,
    onToggleDownloadUseArchive: (Boolean) -> Unit,
    onCleanSealTmpJunk: () -> Unit,
    onToggleIncludeSealTmp: (Boolean) -> Unit,
    onToggleDeleteSealAfterImport: (Boolean) -> Unit,
    onRequestAllFilesPermission: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onSetBackgroundLockGraceMinutes: (Int) -> Unit,
    onToggleFlagSecure: (Boolean) -> Unit,
    onTogglePanicShake: (Boolean) -> Unit,
    onTogglePanicFlip: (Boolean) -> Unit,
    onApplyDisguise: (AppDisguisePreset) -> Unit,
    onConfigureDecoyPassword: (String, (Boolean, String) -> Unit) -> Unit,
    onDisableDecoyVault: () -> Unit,
    onChangePassword: (currentPwd: String, newPwd: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onOpenPrivacyStorage: () -> Unit = {},
    onOpenBackupRecovery: () -> Unit = {},
    onOpenTaskCenter: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {},
    onOpenLocalAi: () -> Unit = {},
    onOpenLanTransfer: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    onLockClick: () -> Unit,
) {
    var showChangePwdDialog by remember { mutableStateOf(false) }
    var showDecoyPwdDialog by remember { mutableStateOf(false) }
    var showDisableDecoyConfirm by remember { mutableStateOf(false) }

    val colors = VaultTheme.colors

    LaunchedEffect(Unit) {
        onRefreshCacheSize()
    }

    ObsidianBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = colors.textPrimary,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = colors.textPrimary,
                        navigationIconContentColor = colors.textPrimary,
                        actionIconContentColor = colors.textPrimary,
                    ),
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                            }
                        }
                    },
                    title = { Text("设置与隐私中心", fontWeight = FontWeight.Bold, color = colors.textPrimary) },
                    actions = {
                        IconButton(onClick = onLockClick) {
                            Icon(Icons.Default.Lock, contentDescription = "立即锁定")
                        }
                    },
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 0. v2.1 Global Control Centers (Security & Storage / Backup & Recovery / Task Center)
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "核心管理中心",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "集中体检隐私风险、核验云端备份完整性、导出离线恢复包与管理后台队列",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsCenterRow(
                        icon = Icons.Default.Shield,
                        title = "安全与存储中心",
                        subtitle = "本地密文构成、待加密明文风险提示与安全缓存清理",
                        accent = colors.synced,
                        onClick = onOpenPrivacyStorage,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCenterRow(
                        icon = Icons.Default.CloudDone,
                        title = "备份与恢复中心",
                        subtitle = if (settings.driveConnected) {
                            "完整性校验、已验证空间释放与离线加密恢复包"
                        } else {
                            "连接 Google Drive、执行完整性检查与导出恢复包"
                        },
                        accent = colors.accent,
                        onClick = onOpenBackupRecovery,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCenterRow(
                        icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                        title = "任务中心",
                        subtitle = "统一查看下载、加密入库、云同步与目录扫描任务",
                        accent = colors.info,
                        onClick = onOpenTaskCenter,
                    )
                    if (!isDecoyMode) {
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsCenterRow(
                            icon = Icons.Default.AutoAwesome,
                            title = "本地 AI 智能中心",
                            subtitle = "100% 离线语义搜片、智能场景标签与画面找同款",
                            accent = colors.accent,
                            onClick = onOpenLocalAi,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsCenterRow(
                            icon = Icons.Default.Compare,
                            title = "智能相似去重",
                            subtitle = "5 帧感知哈希（dHash）识别同片不同画质与裁剪副本",
                            accent = colors.warning,
                            onClick = onOpenDuplicates,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsCenterRow(
                            icon = Icons.Default.Wifi,
                            title = "局域网 Wi-Fi 无线互传",
                            subtitle = "电脑浏览器输入一次性 6 位 PIN 拖拽上传并即时加密入库",
                            accent = colors.synced,
                            onClick = onOpenLanTransfer,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCenterRow(
                        icon = Icons.Default.DeleteOutline,
                        title = "加密回收站（30 天）",
                        subtitle = "误删视频/照片暂存隔离区，随时一键无损还原",
                        accent = colors.danger,
                        onClick = onOpenTrash,
                    )
                }

                // 1. Theme Mode Switcher (Follow System / Light / Dark + Pure Black OLED)
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "外观与深浅模式",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "可自由切换白天浅色、夜间深色或跟随手机系统自动切换",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            val icon = when (mode) {
                                ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                                ThemeMode.LIGHT -> Icons.Default.LightMode
                                ThemeMode.DARK -> Icons.Default.DarkMode
                            }
                            val shortLabel = when (mode) {
                                ThemeMode.SYSTEM -> "跟随系统"
                                ThemeMode.LIGHT -> "浅色"
                                ThemeMode.DARK -> "深色"
                            }
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = ThemeMode.entries.size),
                                icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            ) {
                                Text(shortLabel, fontSize = 13.sp)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SettingToggleRow(
                        icon = Icons.Default.DarkMode,
                        title = "纯黑 OLED 影院底（深色模式下生效）",
                        subtitle = "使用 #000000 纯黑背景，夜间在 OLED 屏幕上更沉浸省电",
                        checked = settings.oledPureBlack,
                        onCheckedChange = onToggleOledPureBlack,
                    )
                    SettingToggleRow(
                        icon = Icons.Default.SwapHoriz,
                        title = "宽屏列表轻滑快捷操作",
                        subtitle = "在 1 列宽屏列表右滑快速喜欢、左滑一键入库或移入回收站",
                        checked = settings.swipeActionsEnabled,
                        onCheckedChange = onToggleSwipeActions,
                    )
                    SettingToggleRow(
                        icon = Icons.Default.FastForward,
                        title = "视频静默动态预览",
                        subtitle = "长按选中视频后可无声预览多帧画面（仅本地文件，零明文落盘）",
                        checked = settings.livePreviewEnabled,
                        onCheckedChange = onToggleLivePreview,
                    )
                    SettingToggleRow(
                        icon = Icons.Default.TouchApp,
                        title = "沉浸刷单手下沉模式",
                        subtitle = "将竖屏沉浸刷右侧按钮组下沉至大拇指自然舒适区",
                        checked = settings.feedOneHandedMode,
                        onCheckedChange = onToggleFeedOneHanded,
                    )
                }

                // 1. Video Player Gesture Settings (V1.1)
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "视频播放与手势体验",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FastForward, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("左右双击快进/快退步长", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = settings.doubleTapSeekSeconds == sec,
                                onClick = { onSetDoubleTapSeekSec(sec) },
                                label = { Text("${sec}秒") },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("长按屏幕临时倍速", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1.5f, 2.0f, 2.5f, 3.0f).forEach { spd ->
                            FilterChip(
                                selected = abs(settings.longPressSpeed - spd) < 0.05f,
                                onClick = { onSetLongPressSpeed(spd) },
                                label = { Text("${spd}x") },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    SettingToggleRow(
                        icon = Icons.Default.ScreenRotation,
                        title = "首次打开宽屏视频自动横屏",
                        subtitle = "默认关闭（保持竖屏播放）；单视频切换横竖屏后会自动记住",
                        checked = settings.autoRotateVideo,
                        onCheckedChange = onToggleAutoRotateVideo,
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = colors.cardBorder)
                    Spacer(modifier = Modifier.height(6.dp))

                    Text("手势独立开关（防误触）", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                    SettingToggleRow(
                        icon = Icons.Default.Brightness6,
                        title = "左侧上下滑动调亮度",
                        subtitle = "仅调节应用内窗口亮度，不改变系统亮度",
                        checked = settings.gestureBrightnessEnabled,
                        onCheckedChange = onToggleGestureBrightness,
                    )
                    SettingToggleRow(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        title = "右侧上下滑动调音量",
                        subtitle = "滑动调节媒体音量",
                        checked = settings.gestureVolumeEnabled,
                        onCheckedChange = onToggleGestureVolume,
                    )
                    SettingToggleRow(
                        icon = Icons.Default.SwapHoriz,
                        title = "横向滑动拖动进度",
                        subtitle = "全屏横向滑动精准跳转时间轴",
                        checked = settings.gestureSeekEnabled,
                        onCheckedChange = onToggleGestureSeek,
                    )
                    SettingToggleRow(
                        icon = Icons.Default.TouchApp,
                        title = "长按屏幕临时倍速",
                        subtitle = "长按任意处临时开启 ${settings.longPressSpeed}x 倍速，松手恢复",
                        checked = settings.gestureLongPressEnabled,
                        onCheckedChange = onToggleGestureLongPress,
                    )
                }

                // 1.5 Default Subtitle Style Card (Section 7.2)
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Subtitles, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "默认字幕样式",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("字号", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleSizePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.subtitleSize == preset,
                                onClick = { onSetSubtitleSize(preset) },
                                label = { Text(preset.label) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("字体颜色", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleColorPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.subtitleColor == preset,
                                onClick = { onSetSubtitleColor(preset) },
                                label = { Text(preset.label) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("背景遮罩", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleBgPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.subtitleBg == preset,
                                onClick = { onSetSubtitleBg(preset) },
                                label = { Text(preset.label) },
                            )
                        }
                    }
                    SettingToggleRow(
                        icon = Icons.Default.Subtitles,
                        title = "字幕文字描边",
                        subtitle = "在浅色视频画面上保持清晰可读",
                        checked = settings.subtitleOutlineEnabled,
                        onCheckedChange = onToggleSubtitleOutline,
                    )
                }

                // 2. V2.0 Advanced Disguise, Decoy Vault & Panic Lock (hidden in Decoy mode)
                if (!isDecoyMode) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "高级伪装与紧急锁屏（V2.0）",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "桌面应用图标与名称伪装（切换后桌面数秒内生效）",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppDisguisePreset.entries.forEach { preset ->
                                val selected = preset == currentDisguise
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) colors.accent.copy(alpha = 0.16f) else colors.cardInnerSurface,
                                    contentColor = colors.textPrimary,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) colors.accent else colors.cardBorder,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onApplyDisguise(preset) },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Image(
                                            painter = painterResource(id = preset.iconRes),
                                            contentDescription = preset.displayName,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp)),
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = preset.displayName,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) colors.accent else colors.textPrimary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = colors.cardBorder)
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.PhonelinkLock, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "伪装密码双保险箱（Decoy Vault）",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = if (decoyConfigured) {
                                        "已开启：锁屏输入伪装密码将进入完全独立的伪装空间，不暴露真实云备份"
                                    } else {
                                        "未开启：设置独立伪装密码以应对被迫解锁场景"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (decoyConfigured) colors.synced else colors.textSecondary,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showDecoyPwdDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(if (decoyConfigured) "重设伪装密码" else "设置伪装密码")
                            }
                            if (decoyConfigured) {
                                OutlinedButton(
                                    onClick = { showDisableDecoyConfirm = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("关闭并清空", color = colors.danger)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = colors.cardBorder)
                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            icon = Icons.Default.Vibration,
                            title = "摇一摇紧急锁屏",
                            subtitle = "连续用力晃动手机立即锁定并清零内存密钥",
                            checked = settings.panicShakeEnabled,
                            onCheckedChange = onTogglePanicShake,
                        )
                        SettingToggleRow(
                            icon = Icons.Default.Sensors,
                            title = "屏幕翻扣桌面紧急锁屏",
                            subtitle = "将手机从正面翻转屏幕朝下扣放时自动瞬间锁定",
                            checked = settings.panicFlipFaceDownEnabled,
                            onCheckedChange = onTogglePanicFlip,
                        )
                    }

                    // 3. Cloud Backup & HTTP Range Streaming Cache (V1.2)
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Google Drive 隐藏备份与流播缓存",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
                        val lastSyncText = if (settings.lastSyncTimestamp > 0L) {
                            "上次同步：${formatter.format(Date(settings.lastSyncTimestamp))}"
                        } else {
                            "尚未同步过"
                        }
                        Text(
                            text = if (settings.driveConnected) {
                                "状态：已连接（appDataFolder，仅本应用可见）\n$lastSyncText"
                            } else {
                                "状态：未连接。连接后支持密文备份及云端 HTTP Range 秒开流播。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (settings.driveConnected) colors.synced else colors.textSecondary,
                        )

                        if (!syncState.lastError.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("错误：${syncState.lastError}", style = MaterialTheme.typography.bodySmall, color = colors.danger)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onConnectOrSyncDrive,
                            enabled = !syncState.isSyncing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (syncState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(syncState.statusText.ifBlank { "同步中..." })
                            } else {
                                Icon(Icons.Default.CloudSync, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (settings.driveConnected) "立即同步云端" else "授权连接 Google Drive")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = colors.cardBorder)
                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            icon = Icons.Default.CloudSync,
                            title = "导入后自动后台备份",
                            subtitle = "加密导入照片/视频后自动调度 WorkManager 上传",
                            checked = settings.autoBackupEnabled,
                            onCheckedChange = onToggleAutoBackup,
                        )
                        SettingToggleRow(
                            icon = Icons.Default.Wifi,
                            title = "仅在 Wi-Fi 下自动备份",
                            subtitle = "避免大体积加密视频消耗移动流量",
                            checked = settings.wifiOnlyBackup,
                            onCheckedChange = onToggleWifiOnly,
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "云端流播密文缓存（当前已用 ${formatFileSize(remoteCacheBytes)}）",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(512 to "512 MB", 1024 to "1 GB", 2048 to "2 GB").forEach { (mb, label) ->
                                FilterChip(
                                    selected = settings.remoteCacheLimitMb == mb,
                                    onClick = { onSetRemoteCacheLimitMb(mb) },
                                    label = { Text(label) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onClearRemoteCache,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("清空云端密文流播缓存")
                        }
                    }

                    // 4. Built-in Seal Downloader, Cookie Login & Tmp Cleaner
                    val (cookieCount, cookieDomains) = remember(settings.downloadCookiesText) {
                        WebViewCookieExtractor.summarizeCookiesText(settings.downloadCookiesText)
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Seal 下载引擎与 Cookie 登录中心",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (cookieCount > 0) {
                                "Cookie 状态：已提取 $cookieCount 条（${cookieDomains.take(4).joinToString(", ")}）"
                            } else {
                                "Cookie 状态：未登录（下载 X / 抖音 / YouTube 受限视频前建议登录提取）"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (cookieCount > 0) colors.synced else colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = onOpenCookieLogin,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.4f),
                            ) {
                                Icon(Icons.Default.Cookie, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("浏览器登录提取", fontSize = 13.sp)
                            }
                            if (cookieCount > 0) {
                                OutlinedButton(
                                    onClick = onClearDownloadCookies,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("清登录缓存", color = colors.danger, fontSize = 13.sp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        SettingToggleRow(
                            icon = Icons.Default.Cookie,
                            title = "下载时启用 Cookie 鉴权",
                            subtitle = "自动附带登录 Cookie 与匹配 User-Agent",
                            checked = settings.downloadCookiesEnabled,
                            onCheckedChange = onToggleDownloadCookiesEnabled,
                        )
                        SettingToggleRow(
                            icon = Icons.Default.Language,
                            title = "强制使用 IPv4 (-4)",
                            subtitle = "解决部分代理/双栈网络下解析超时或 403 失败",
                            checked = settings.downloadForceIpv4,
                            onCheckedChange = onToggleDownloadForceIpv4,
                        )
                        SettingToggleRow(
                            icon = Icons.Default.History,
                            title = "启用下载去重归档 (--download-archive)",
                            subtitle = "自动跳过曾经下载过的重复视频链接",
                            checked = settings.downloadUseArchive,
                            onCheckedChange = onToggleDownloadUseArchive,
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("并发分片线程数", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 4, 8, 12).forEach { count ->
                                FilterChip(
                                    selected = settings.downloadConcurrentFragments == count,
                                    onClick = { onSetDownloadConcurrentFragments(count) },
                                    label = { Text("${count} 线程") },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = colors.cardBorder)
                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "当前监控目录：${settings.sealDirectoryPath}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        SettingToggleRow(
                            icon = Icons.Default.FolderSpecial,
                            title = "扫描 Seal/tmp 中已完成的视频",
                            subtitle = "自动联动 Download/.Seal、Download/Seal 与 Seal/tmp（自动过滤 .part 等碎片）",
                            checked = settings.includeSealTmp,
                            onCheckedChange = onToggleIncludeSealTmp,
                        )
                        SettingToggleRow(
                            icon = Icons.Default.FolderSpecial,
                            title = "加密入库后默认删除 .Seal 原文件",
                            subtitle = "从 Seal 隐藏目录加密移入保险箱时默认勾选清理明文原文件",
                            checked = settings.deleteSealOriginalAfterImport,
                            onCheckedChange = onToggleDeleteSealAfterImport,
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onCleanSealTmpJunk,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (sealTmpJunkSummary.fileCount > 0) {
                                    "清理 Seal/tmp 残片（${sealTmpJunkSummary.fileCount} 个 · ${formatFileSize(sealTmpJunkSummary.totalBytes)}）"
                                } else {
                                    "扫描清理 Seal/tmp 临时残片（当前干净）"
                                },
                                color = if (sealTmpJunkSummary.fileCount > 0) colors.warning else colors.textPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onRequestAllFilesPermission,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("管理本机所有文件访问权限")
                        }
                    }
                }

                // 5. Security Card
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "基础安全防护",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (!isDecoyMode) {
                        SettingToggleRow(
                            icon = Icons.Default.Fingerprint,
                            title = "生物识别快捷解锁",
                            subtitle = if (biometricHardwareAvailable) {
                                "Android Keystore 硬件密钥门控，指纹/面容快速解锁"
                            } else {
                                "当前设备未配置强生物识别"
                            },
                            checked = biometricEnabled,
                            enabled = biometricHardwareAvailable,
                            onCheckedChange = onToggleBiometric,
                        )
                    }

                    SettingToggleRow(
                        icon = Icons.Default.LockClock,
                        title = "切后台自动锁定",
                        subtitle = if (settings.backgroundLockGraceMinutes == 0) {
                            "离开应用后立即清零内存主密钥与缩略图缓存"
                        } else {
                            "离开应用超过 ${settings.backgroundLockGraceMinutes} 分钟后自动锁定；期间返回无需再次验证指纹"
                        },
                        checked = settings.autoLockOnBackground,
                        onCheckedChange = onToggleAutoLock,
                    )

                    if (settings.autoLockOnBackground) {
                        Text(
                            text = "切后台免重解宽限时长（手动点锁屏/摇一摇仍立即锁定）",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            listOf(
                                0 to "立即锁定",
                                1 to "1分钟",
                                5 to "5分钟",
                                10 to "10分钟",
                                30 to "30分钟",
                            ).forEach { (mins, label) ->
                                FilterChip(
                                    selected = settings.backgroundLockGraceMinutes == mins,
                                    onClick = { onSetBackgroundLockGraceMinutes(mins) },
                                    label = { Text(label, fontSize = 12.sp) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    SettingToggleRow(
                        icon = Icons.Default.ScreenshotMonitor,
                        title = "禁止截屏与录屏 (FLAG_SECURE)",
                        subtitle = "隐藏多任务预览并阻止系统截屏",
                        checked = settings.flagSecureEnabled,
                        onCheckedChange = onToggleFlagSecure,
                    )

                    if (!isDecoyMode) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showChangePwdDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("修改主密码")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(104.dp))
            }
        }
    }

    if (showChangePwdDialog) {
        ChangePasswordDialog(
            onDismiss = { showChangePwdDialog = false },
            onSubmit = { cur, next, callback ->
                onChangePassword(cur, next) { ok, msg ->
                    callback(ok, msg)
                    if (ok) showChangePwdDialog = false
                }
            },
        )
    }

    if (showDecoyPwdDialog) {
        var decoyPwd by remember { mutableStateOf("") }
        var confirmDecoy by remember { mutableStateOf("") }
        var errMsg by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!busy) showDecoyPwdDialog = false },
            title = { Text("设置伪装密码") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "在锁屏页输入此密码将进入一个完全独立的伪装保险箱（独立加密目录与数据库，不显示云同步）。注意：重设伪装密码会新建空伪装空间。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    OutlinedTextField(
                        value = decoyPwd,
                        onValueChange = { decoyPwd = it; errMsg = null },
                        label = { Text("伪装密码（至少 4 位）") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    OutlinedTextField(
                        value = confirmDecoy,
                        onValueChange = { confirmDecoy = it; errMsg = null },
                        label = { Text("再次确认伪装密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    if (errMsg != null) {
                        Text(errMsg!!, color = colors.danger, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        when {
                            decoyPwd.length < 4 -> errMsg = "伪装密码至少 4 位"
                            decoyPwd != confirmDecoy -> errMsg = "两次输入的密码不一致"
                            else -> {
                                busy = true
                                onConfigureDecoyPassword(decoyPwd) { ok, msg ->
                                    busy = false
                                    if (ok) showDecoyPwdDialog = false else errMsg = msg
                                }
                            }
                        }
                    },
                ) {
                    Text("确认启用")
                }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { showDecoyPwdDialog = false }) { Text("取消") }
            },
        )
    }

    if (showDisableDecoyConfirm) {
        AlertDialog(
            onDismissRequest = { showDisableDecoyConfirm = false },
            title = { Text("关闭并清空伪装保险箱？") },
            text = { Text("将删除伪装空间中的所有文件与伪装密码，真实保险箱不受任何影响。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisableDecoyConfirm = false
                        onDisableDecoyVault()
                    }
                ) {
                    Text("确认清空", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisableDecoyConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = VaultTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSubmit: (currentPwd: String, newPwd: String, onResult: (Boolean, String) -> Unit) -> Unit,
) {
    val colors = VaultTheme.colors
    var currentPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("修改主密码") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPwd,
                    onValueChange = { currentPwd = it; errorText = null },
                    label = { Text("当前主密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                OutlinedTextField(
                    value = newPwd,
                    onValueChange = { newPwd = it; errorText = null },
                    label = { Text("新主密码（至少 6 位）") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                OutlinedTextField(
                    value = confirmPwd,
                    onValueChange = { confirmPwd = it; errorText = null },
                    label = { Text("确认新主密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (errorText != null) {
                    Text(errorText!!, color = colors.danger, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    when {
                        newPwd.length < 6 -> errorText = "新主密码至少 6 位"
                        newPwd != confirmPwd -> errorText = "两次输入的新密码不一致"
                        else -> {
                            busy = true
                            onSubmit(currentPwd, newPwd) { ok, msg ->
                                busy = false
                                if (!ok) errorText = msg
                            }
                        }
                    }
                },
            ) {
                Text("确认修改")
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun SettingsCenterRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    val colors = VaultTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp),
            ) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
            )
        }
    }
}
