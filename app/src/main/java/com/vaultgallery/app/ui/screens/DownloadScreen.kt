package com.vaultgallery.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.vaultgallery.app.data.VaultSettingsState
import com.vaultgallery.app.download.CookieHealthStatus
import com.vaultgallery.app.download.DownloadQualityPreset
import com.vaultgallery.app.download.DownloadTaskState
import com.vaultgallery.app.download.DownloadTaskStatus
import com.vaultgallery.app.download.UrlExtractor
import com.vaultgallery.app.download.VideoPreviewInfo
import com.vaultgallery.app.download.WebViewCookieExtractor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.vaultgallery.app.ui.theme.DestructiveConfirmDialog
import com.vaultgallery.app.ui.theme.GlassCard
import com.vaultgallery.app.ui.theme.ObsidianBackdrop
import com.vaultgallery.app.ui.theme.SecurityNoticeBanner
import com.vaultgallery.app.ui.theme.VaultTheme

/**
 * Built-in Seal/yt-dlp + FFmpeg Downloader Screen (Tab 4).
 * Includes WebView Cookie Login launcher, format/cover preview, quality presets,
 * auto AES-256 Vault encryption, persistent Room task history, and yt-dlp kernel self-update.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadScreen(
    tasks: List<DownloadTaskState>,
    settings: VaultSettingsState,
    ytDlpVersion: String?,
    isUpdatingYtDlp: Boolean,
    videoPreview: VideoPreviewInfo?,
    isFetchingPreview: Boolean,
    previewError: String?,
    isDecoyMode: Boolean,
    imageLoader: ImageLoader,
    onOpenSettings: () -> Unit,
    onOpenCookieLogin: () -> Unit,
    onOpenCookieLoginForSite: (String) -> Unit = { onOpenCookieLogin() },
    onOpenTaskCenter: () -> Unit = {},
    onRefreshVersion: () -> Unit,
    onUpdateYtDlp: () -> Unit,
    onRestoreBundledYtDlp: () -> Unit,
    onImportCookiesFile: (String) -> Unit,
    onFetchPreview: (String) -> Unit,
    onClearPreview: () -> Unit,
    onEnqueueDownload: (
        rawText: String,
        quality: DownloadQualityPreset,
        autoEncrypt: Boolean,
        explicitFormatId: String,
        previewTitle: String,
    ) -> Unit,
    onCancelTask: (String) -> Unit,
    onRetryTask: (String) -> Unit,
    onRemoveTask: (String) -> Unit,
    onClearFinished: () -> Unit,
    onPlayDownloadedFile: (String) -> Unit,
    onToggleAria2c: (Boolean) -> Unit,
    onToggleQuickDownloadAutoStart: (Boolean) -> Unit,
    onToggleDownloadSubtitles: (Boolean) -> Unit = {},
    onSaveAdvancedConfig: (cookiesText: String, proxyUrl: String, userAgent: String, customArgs: String) -> Unit,
    onClearCookies: () -> Unit,
    onLockClick: () -> Unit,
) {
    val context = LocalContext.current
    val colors = VaultTheme.colors

    var urlInput by remember { mutableStateOf("") }
    var selectedQuality by remember(settings.downloadQuality) {
        mutableStateOf(DownloadQualityPreset.fromKey(settings.downloadQuality))
    }
    var selectedFormatId by remember(videoPreview?.url) { mutableStateOf("") }
    var autoEncrypt by remember(settings.downloadAutoEncrypt) {
        mutableStateOf(settings.downloadAutoEncrypt)
    }
    var showAdvancedDialog by remember { mutableStateOf(false) }
    var showClearCookiesConfirm by remember { mutableStateOf(false) }

    val importCookiesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()?.let { raw ->
                onImportCookiesFile(raw)
            }
        }
    }

    val (cookieCount, cookieDomains) = remember(settings.downloadCookiesText) {
        WebViewCookieExtractor.summarizeCookiesText(settings.downloadCookiesText)
    }
    val siteCookieHealth = remember(settings.downloadCookiesText) {
        WebViewCookieExtractor.inspectSiteCookieHealth(settings.downloadCookiesText)
    }
    val detectedUrls = remember(urlInput) { UrlExtractor.extractUrls(urlInput) }

    LaunchedEffect(isDecoyMode) {
        if (!isDecoyMode && ytDlpVersion == null) {
            onRefreshVersion()
        }
    }

    val activeCount = remember(tasks) { tasks.count { it.status.isActive } }
    val finishedCount = remember(tasks) { tasks.count { !it.status.isActive } }

    ObsidianBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = colors.textPrimary,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = colors.textPrimary,
                        actionIconContentColor = colors.textPrimary,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("视频下载", fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "进入设置",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                Text(
                                    text = if (isDecoyMode) {
                                        "内置下载中心 · 点此进设置"
                                    } else {
                                        val cookieTag = if (cookieCount > 0 && settings.downloadCookiesEnabled) " · Cookie 已就绪($cookieCount)" else ""
                                        "yt-dlp ${ytDlpVersion ?: "就绪"}$cookieTag"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (cookieCount > 0 && settings.downloadCookiesEnabled) colors.synced else colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    actions = {
                        if (!isDecoyMode) {
                            IconButton(onClick = onOpenCookieLogin) {
                                Icon(
                                    imageVector = Icons.Default.Cookie,
                                    contentDescription = "内置浏览器登录提取 Cookie",
                                    tint = if (cookieCount > 0) colors.synced else colors.accent,
                                )
                            }
                            IconButton(onClick = { showAdvancedDialog = true }) {
                                Icon(Icons.Default.Tune, contentDescription = "代理与高级参数")
                            }
                            IconButton(onClick = onUpdateYtDlp, enabled = !isUpdatingYtDlp) {
                                if (isUpdatingYtDlp) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.SystemUpdateAlt, contentDescription = "更新 yt-dlp 内核")
                                }
                            }
                        }
                        IconButton(onClick = onLockClick) {
                            Icon(Icons.Default.Lock, contentDescription = "立即锁定")
                        }
                    },
                )
            },
        ) { innerPadding ->
            if (isDecoyMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = colors.textSecondary.copy(alpha = 0.55f),
                            modifier = Modifier.size(54.dp),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("暂无下载任务", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("当前模式下未启用外部网络下载", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
                return@Scaffold
            }

            LazyColumn(
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = 128.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // 1. Multi-Site Cookie Health Board (expiry warnings + 1-tap refresh per site)
                item(key = "cookie_health_board") {
                    val alertSites = siteCookieHealth.filter {
                        it.status == CookieHealthStatus.EXPIRED || it.status == CookieHealthStatus.EXPIRING_SOON
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (alertSites.isNotEmpty()) colors.warning.copy(alpha = 0.10f) else colors.cardSurface,
                        contentColor = colors.textPrimary,
                        border = BorderStroke(
                            1.dp,
                            if (alertSites.isNotEmpty()) colors.warning.copy(alpha = 0.40f) else colors.cardBorder,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Cookie,
                                        contentDescription = null,
                                        tint = if (alertSites.isNotEmpty()) colors.warning else colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            alertSites.isNotEmpty() -> "${alertSites.joinToString("/") { it.siteName }} 凭证需刷新"
                                            cookieCount == 0 -> "多站点登录 Cookie 看板（点击站点一键提取）"
                                            else -> "多站点登录状态 · 共托管 $cookieCount 条 Cookie"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            ) {
                                siteCookieHealth.forEach { health ->
                                    val dotColor = when (health.status) {
                                        CookieHealthStatus.HEALTHY -> colors.synced
                                        CookieHealthStatus.EXPIRING_SOON -> colors.warning
                                        CookieHealthStatus.EXPIRED -> colors.danger
                                        CookieHealthStatus.MISSING -> colors.textSecondary
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = dotColor.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onOpenCookieLoginForSite(health.loginUrl) },
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(1.dp),
                                        ) {
                                            Text(
                                                text = "${health.siteName} · ${health.status.label}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = dotColor,
                                            )
                                            Text(
                                                text = health.statusDetail,
                                                fontSize = 9.sp,
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Link Input & Preset Card
                item(key = "download_input_card") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = {
                                urlInput = it
                                if (it.isBlank()) onClearPreview()
                            },
                            placeholder = {
                                Text("粘贴 X / 抖音 / YouTube / B站 / TikTok 链接（支持多行批量粘贴）...", fontSize = 13.sp)
                            },
                            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (urlInput.isNotEmpty()) {
                                    IconButton(onClick = { urlInput = ""; onClearPreview() }) {
                                        Icon(Icons.Default.Close, contentDescription = "清空", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (detectedUrls.size > 1) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "✓ 已识别 ${detectedUrls.size} 条链接，点击「开始下载」将自动批量入队并按来源打标",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.synced,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            DownloadQualityPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = selectedFormatId.isEmpty() && selectedQuality == preset,
                                    onClick = {
                                        selectedQuality = preset
                                        selectedFormatId = ""
                                    },
                                    label = { Text(preset.label, fontSize = 11.sp) },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.EnhancedEncryption,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("下载后自动 AES-256 加密入库", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                                Text("关闭时保存到 .nomedia 隐藏目录，直接进入影库与沉浸刷", fontSize = 11.sp, color = colors.textSecondary)
                            }
                            Switch(checked = autoEncrypt, onCheckedChange = { autoEncrypt = it })
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    if (clipText.isNotBlank()) urlInput = clipText
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(0.95f),
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("粘贴", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { onFetchPreview(urlInput) },
                                enabled = urlInput.isNotBlank() && !isFetchingPreview,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(0.95f),
                            ) {
                                if (isFetchingPreview) {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("解析", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    val raw = urlInput.trim()
                                    if (raw.isNotEmpty()) {
                                        onEnqueueDownload(
                                            raw,
                                            selectedQuality,
                                            autoEncrypt,
                                            selectedFormatId,
                                            videoPreview?.title.orEmpty(),
                                        )
                                        urlInput = ""
                                        selectedFormatId = ""
                                    }
                                },
                                enabled = urlInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1.35f),
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (autoEncrypt) "下载并加密" else "开始下载",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        if (previewError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "解析失败：$previewError",
                                color = colors.danger,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                // 3. Video Format & Cover Preview Card (when parsed)
                if (videoPreview != null) {
                    item(key = "video_preview_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.cardSurface,
                            contentColor = colors.textPrimary,
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!videoPreview.thumbnailUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = videoPreview.thumbnailUrl,
                                            imageLoader = imageLoader,
                                            contentDescription = videoPreview.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(108.dp)
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.thumbnailPlaceholder),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = videoPreview.title,
                                            color = colors.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val meta = buildList {
                                            if (videoPreview.uploader.isNotBlank()) add(videoPreview.uploader)
                                            if (videoPreview.durationSec > 0L) add(formatDuration(videoPreview.durationSec * 1000L))
                                        }.joinToString(" · ")
                                        if (meta.isNotEmpty()) {
                                            Text(meta, color = colors.textSecondary, fontSize = 11.sp)
                                        }
                                    }
                                    IconButton(onClick = onClearPreview) {
                                        Icon(Icons.Default.Close, contentDescription = "关闭预览", modifier = Modifier.size(18.dp))
                                    }
                                }

                                if (videoPreview.formats.isNotEmpty()) {
                                    Text("可选分辨率/格式（点击即选定）：", fontSize = 11.sp, color = colors.textSecondary)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                    ) {
                                        videoPreview.formats.forEach { fmt ->
                                            val sizeSuffix = if (fmt.sizeBytes > 0L) " · ${formatFileSize(fmt.sizeBytes)}" else " · 大小未知"
                                            FilterChip(
                                                selected = selectedFormatId == fmt.formatId,
                                                onClick = {
                                                    selectedFormatId = if (selectedFormatId == fmt.formatId) "" else fmt.formatId
                                                },
                                                label = { Text("${fmt.label}$sizeSuffix", fontSize = 11.sp) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Persistent Task Queue & History
                if (tasks.isNotEmpty()) {
                    item(key = "tasks_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (activeCount > 0) "下载队列（进行中 $activeCount / 共 ${tasks.size}）" else "下载记录（${tasks.size}）",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onOpenTaskCenter) {
                                Text("任务中心", fontSize = 12.sp)
                            }
                            if (finishedCount > 0) {
                                TextButton(onClick = onClearFinished) {
                                    Icon(Icons.Default.ClearAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("清空", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    items(tasks, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            onCancel = { onCancelTask(task.id) },
                            onRetry = { onRetryTask(task.id) },
                            onRemove = { onRemoveTask(task.id) },
                            onPlay = { task.outputFilePath?.let(onPlayDownloadedFile) },
                            onOpenCookieLogin = onOpenCookieLogin,
                            onUpdateYtDlp = onUpdateYtDlp,
                        )
                    }
                }
            }
        }
    }

    if (showAdvancedDialog) {
        var proxyDraft by remember(settings.downloadProxyUrl) { mutableStateOf(settings.downloadProxyUrl) }
        var uaDraft by remember(settings.downloadUserAgent) { mutableStateOf(settings.downloadUserAgent) }
        var customArgsDraft by remember(settings.downloadCustomArgs) { mutableStateOf(settings.downloadCustomArgs) }
        AlertDialog(
            onDismissRequest = { showAdvancedDialog = false },
            title = { Text("Seal 下载网络与高级配置") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    if (cookieCount > 0) {
                        Text(
                            text = "当前已加载 $cookieCount 条 Cookie（${cookieDomains.take(4).joinToString(", ")}）",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.synced,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = { importCookiesLauncher.launch(arrayOf("text/plain", "*/*")) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text("导入 cookies.txt", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                onRestoreBundledYtDlp()
                                showAdvancedDialog = false
                            },
                            enabled = !isUpdatingYtDlp,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text("恢复抖音修复内核", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("aria2c 16线程极速下载", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("多线程并行拉取直连 MP4 + HLS 并发分片", fontSize = 11.sp, color = colors.textSecondary)
                        }
                        Switch(
                            checked = settings.downloadUseAria2c,
                            onCheckedChange = onToggleAria2c,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("同步拉取中英双语字幕", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("下载 YouTube/外语视频时自动加密保存字幕并在影院播放器挂载", fontSize = 11.sp, color = colors.textSecondary)
                        }
                        Switch(
                            checked = settings.downloadSubtitlesEnabled,
                            onCheckedChange = onToggleDownloadSubtitles,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("分享即秒下（免确认弹窗）", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("从 X/抖音分享链接时直接后台开始下载并退回原 App", fontSize = 11.sp, color = colors.textSecondary)
                        }
                        Switch(
                            checked = settings.quickDownloadAutoStart,
                            onCheckedChange = onToggleQuickDownloadAutoStart,
                        )
                    }
                    OutlinedTextField(
                        value = proxyDraft,
                        onValueChange = { proxyDraft = it },
                        label = { Text("代理地址（如 http://127.0.0.1:7890）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = uaDraft,
                        onValueChange = { uaDraft = it },
                        label = { Text("User-Agent（WebView 登录会自动填充）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = customArgsDraft,
                        onValueChange = { customArgsDraft = it },
                        label = { Text("自定义 yt-dlp 参数（可选）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SecurityNoticeBanner(
                        text = if (cookieCount > 0) {
                            "已安全托管 $cookieCount 条登录凭证（${cookieDomains.take(3).joinToString(", ")}）。出于隐私安全，页面绝不明文回显原始 Cookie 内容。"
                        } else {
                            "尚未导入登录 Cookie，可通过上方「导入 cookies.txt」或顶部浏览器按钮安全提取。"
                        },
                        isWarning = false,
                    )
                    if (cookieCount > 0) {
                        TextButton(
                            onClick = { showClearCookiesConfirm = true }
                        ) {
                            Text("清空全部 Cookie 与登录缓存", color = colors.danger, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveAdvancedConfig(settings.downloadCookiesText, proxyDraft, uaDraft, customArgsDraft)
                        showAdvancedDialog = false
                    }
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdvancedDialog = false }) { Text("取消") }
            },
        )
    }

    if (showClearCookiesConfirm) {
        DestructiveConfirmDialog(
            title = "清空全部 Cookie 与登录缓存？",
            message = "将清除内置浏览器会话与已提取的 $cookieCount 条登录 Cookie。之后下载 X / 抖音等需登录站点时需重新提取。",
            confirmLabel = "确认清空",
            onConfirm = {
                showClearCookiesConfirm = false
                onClearCookies()
            },
            onDismiss = { showClearCookiesConfirm = false },
        )
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTaskState,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onPlay: () -> Unit,
    onOpenCookieLogin: () -> Unit,
    onUpdateYtDlp: () -> Unit,
) {
    val colors = VaultTheme.colors
    val statusColor = when (task.status) {
        DownloadTaskStatus.COMPLETED -> colors.synced
        DownloadTaskStatus.FAILED -> colors.danger
        DownloadTaskStatus.CANCELED -> colors.textSecondary
        else -> colors.accent
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, if (task.status.isActive) colors.accent.copy(alpha = 0.4f) else colors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title.ifBlank { task.url },
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = statusColor.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = task.status.label,
                                color = statusColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = task.quality.label + if (task.autoEncrypt) " · 自动加密" else "",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }

                when {
                    task.status.isActive -> {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Default.Cancel, contentDescription = "取消下载", tint = colors.danger)
                        }
                    }
                    task.status == DownloadTaskStatus.COMPLETED -> {
                        if (task.outputFilePath != null) {
                            IconButton(onClick = onPlay) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "立即播放", tint = colors.accent)
                            }
                        } else {
                            Icon(Icons.Default.CheckCircle, contentDescription = "已完成", tint = colors.synced, modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "移除记录", tint = colors.textSecondary)
                        }
                    }
                    else -> {
                        IconButton(onClick = onRetry) {
                            Icon(Icons.Default.Refresh, contentDescription = "重试", tint = colors.accent)
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "移除记录", tint = colors.textSecondary)
                        }
                    }
                }
            }

            if (task.status.isActive) {
                if (task.status == DownloadTaskStatus.DOWNLOADING && task.progress > 0f) {
                    LinearProgressIndicator(
                        progress = { task.progress.coerceIn(0f, 1f) },
                        color = colors.accent,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LinearProgressIndicator(
                        color = colors.accent,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            val clipboard = LocalClipboardManager.current
            var showTechDetail by remember(task.id) { mutableStateOf(false) }
            if (task.status == DownloadTaskStatus.FAILED && !task.errorMessage.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = colors.danger,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = humanizeError(task.errorMessage),
                        color = colors.danger,
                        fontSize = 11.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showTechDetail = !showTechDetail }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showTechDetail) "收起技术详情" else "查看技术详情",
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                    )
                    Icon(
                        imageVector = if (showTechDetail) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
                AnimatedVisibility(visible = showTechDetail) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = task.errorMessage,
                                fontSize = 10.sp,
                                color = colors.textSecondary,
                            )
                            TextButton(
                                onClick = { clipboard.setText(AnnotatedString(task.errorMessage)) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            ) {
                                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("复制日志", fontSize = 11.sp)
                            }
                        }
                    }
                }
            } else if (task.statusLine.isNotBlank()) {
                Text(
                    text = task.statusLine,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (task.status == DownloadTaskStatus.FAILED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenCookieLogin,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("登录 Cookie", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = onUpdateYtDlp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("更新 yt-dlp", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
