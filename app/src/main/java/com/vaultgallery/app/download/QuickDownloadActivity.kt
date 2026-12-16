package com.vaultgallery.app.download

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.vaultgallery.app.VaultGalleryApp
import com.vaultgallery.app.data.VaultSettingsState
import com.vaultgallery.app.ui.theme.VaultGalleryTheme
import com.vaultgallery.app.ui.theme.VaultTheme
import kotlinx.coroutines.launch

/**
 * Translucent share-target overlay Activity modeled after Seal's QuickDownloadActivity.
 * Scans all Intent extras, ClipData, HTML text, and custom URI fields so apps like X/Twitter
 * or browsers never get truncated to a bare root domain.
 */
class QuickDownloadActivity : ComponentActivity() {

    private var urlTextState by mutableStateOf("")
    private var triedClipboardFallback = false

    private fun extractSharedUrl(intent: Intent?): String {
        if (intent == null) return ""
        val candidates = ArrayList<String>()

        fun addCandidate(raw: CharSequence?) {
            val text = raw?.toString()?.trim().orEmpty()
            if (text.isNotEmpty()) candidates.add(text)
        }

        // 1. Standard share & view fields (use CharSequence to support SpannableString extras!)
        addCandidate(intent.getCharSequenceExtra(Intent.EXTRA_TEXT))
        addCandidate(intent.getStringExtra(Intent.EXTRA_HTML_TEXT))
        addCandidate(intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT))
        addCandidate(intent.getCharSequenceExtra(Intent.EXTRA_TITLE))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            addCandidate(intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT))
        }
        addCandidate(intent.dataString)

        // 2. ClipData (Android 10+ Sharesheet & browsers often carry the complete link here)
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                val item = clip.getItemAt(i)
                addCandidate(item.text)
                addCandidate(item.htmlText)
                addCandidate(item.uri?.toString())
                runCatching { item.coerceToText(this) }.getOrNull()?.let(::addCandidate)
            }
        }

        // 3. Fallback scan of any other String/CharSequence/Uri extras containing an http(s) URL
        intent.extras?.let { bundle ->
            for (key in bundle.keySet()) {
                @Suppress("DEPRECATION")
                val value = runCatching { bundle.get(key) }.getOrNull() ?: continue
                val str = when (value) {
                    is CharSequence -> value.toString()
                    is Uri -> value.toString()
                    else -> null
                }
                if (str != null && (str.contains("http://", true) || str.contains("https://", true))) {
                    addCandidate(str)
                }
            }
        }

        val best = UrlExtractor.extractBestUrl(*candidates.toTypedArray())
        Log.d(
            TAG,
            "Share intent action=${intent.action} candidates=${candidates.size} resolvedIsRoot=${best?.let(UrlExtractor::isRootDomainOnly)}",
        )
        return best ?: candidates.firstOrNull().orEmpty()
    }

    private fun readClipboardBestUrl(): String? {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = cm.primaryClip ?: return null
        val parts = (0 until clip.itemCount).mapNotNull { idx ->
            runCatching { clip.getItemAt(idx).coerceToText(this)?.toString() }.getOrNull()
        }
        return UrlExtractor.extractBestUrl(*parts.toTypedArray())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        triedClipboardFallback = false
        val updated = extractSharedUrl(intent)
        if (updated.isNotBlank()) {
            urlTextState = updated
            tryInstantEnqueueIfEnabled(updated)
        }
    }

    private fun tryInstantEnqueueIfEnabled(url: String) {
        if (url.isBlank() || UrlExtractor.isRootDomainOnly(url)) return
        val container = (application as VaultGalleryApp).container
        lifecycleScope.launch {
            val settings = container.preferences.snapshot()
            if (settings.quickDownloadAutoStart) {
                val quality = DownloadQualityPreset.fromKey(settings.downloadQuality)
                val count = container.downloadManager.enqueueFromText(
                    rawText = url,
                    quality = quality,
                    autoEncrypt = settings.downloadAutoEncrypt,
                )
                if (count > 0) {
                    Toast.makeText(
                        this@QuickDownloadActivity,
                        "⚡ 已极速开始后台下载（自动入库）",
                        Toast.LENGTH_SHORT,
                    ).show()
                    finish()
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Android 10+ only grants clipboard read once the Activity has window focus.
        // If the source app (e.g. X fullscreen player) only shared a bare root domain like https://x.com,
        // automatically upgrade it if the user's clipboard already holds a specific video/post URL!
        if (hasFocus && !triedClipboardFallback && UrlExtractor.isRootDomainOnly(urlTextState)) {
            triedClipboardFallback = true
            val clipUrl = readClipboardBestUrl()
            if (!clipUrl.isNullOrBlank() && !UrlExtractor.isRootDomainOnly(clipUrl)) {
                urlTextState = clipUrl
                Toast.makeText(this, "已自动从剪贴板补全完整分享链接", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        window.apply {
            setBackgroundDrawable(ColorDrawable(0))
            setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
            )
        }

        val initialUrl = extractSharedUrl(intent)
        if (initialUrl.isBlank()) {
            Toast.makeText(this, "未从分享内容中识别到有效链接", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        urlTextState = initialUrl

        val app = application as VaultGalleryApp
        val container = app.container

        // Instant zero-tap mode (just like Seal): if enabled & URL is a valid media link, start immediately and exit!
        lifecycleScope.launch {
            val snapshot = container.preferences.snapshot()
            if (snapshot.quickDownloadAutoStart && !UrlExtractor.isRootDomainOnly(initialUrl)) {
                val preset = DownloadQualityPreset.fromKey(snapshot.downloadQuality)
                val count = container.downloadManager.enqueueFromText(
                    rawText = initialUrl,
                    quality = preset,
                    autoEncrypt = snapshot.downloadAutoEncrypt,
                )
                if (count > 0) {
                    Toast.makeText(
                        this@QuickDownloadActivity,
                        "⚡ 已极速开始后台下载" + if (snapshot.downloadAutoEncrypt) "（完成后自动入库）" else "",
                        Toast.LENGTH_SHORT,
                    ).show()
                    finish()
                    return@launch
                }
            }
            renderQuickDownloadSheet(container)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    private fun renderQuickDownloadSheet(container: com.vaultgallery.app.AppContainer) {
        setContent {
            val settings by container.preferences.settingsFlow.collectAsStateWithLifecycle(
                initialValue = VaultSettingsState()
            )
            VaultGalleryTheme(themeMode = settings.themeMode) {
                val colors = VaultTheme.colors
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val scope = rememberCoroutineScope()

                var quality by remember(settings.downloadQuality) {
                    mutableStateOf(DownloadQualityPreset.fromKey(settings.downloadQuality))
                }
                var autoEncrypt by remember(settings.downloadAutoEncrypt) {
                    mutableStateOf(settings.downloadAutoEncrypt)
                }
                val isRootOnly = UrlExtractor.isRootDomainOnly(urlTextState)

                ModalBottomSheet(
                    onDismissRequest = { finish() },
                    sheetState = sheetState,
                    containerColor = colors.cardSurface,
                    contentColor = colors.textPrimary,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "快捷下载到私密影库",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                        }

                        OutlinedTextField(
                            value = urlTextState,
                            onValueChange = { urlTextState = it },
                            label = { Text("视频链接") },
                            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val pasted = readClipboardBestUrl()
                                        if (!pasted.isNullOrBlank()) {
                                            urlTextState = pasted
                                        } else {
                                            Toast.makeText(this@QuickDownloadActivity, "剪贴板中未检测到有效链接", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentPaste,
                                        contentDescription = "粘贴剪贴板链接",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                            isError = isRootOnly,
                            supportingText = if (isRootOnly) {
                                {
                                    Text(
                                        text = "仅获取到根域名（源 App 未附带具体帖子链接），请在 X 中点「复制链接」后点右侧粘贴",
                                        fontSize = 11.sp,
                                    )
                                }
                            } else null,
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            DownloadQualityPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = quality == preset,
                                    onClick = { quality = preset },
                                    label = { Text(preset.label, fontSize = 12.sp) },
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Default.EnhancedEncryption,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "下载完成后自动加密入库",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = "若保险箱已解锁则自动加密并清理明文，未解锁时解锁后自动导入",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary,
                                )
                            }
                            Switch(checked = autoEncrypt, onCheckedChange = { autoEncrypt = it })
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            TextButton(
                                onClick = { finish() },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("取消")
                            }
                            Button(
                                onClick = {
                                    if (UrlExtractor.isRootDomainOnly(urlTextState)) {
                                        Toast.makeText(
                                            this@QuickDownloadActivity,
                                            "当前仅包含根域名，请先复制具体视频链接再粘贴",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                        return@Button
                                    }
                                    val count = container.downloadManager.enqueueFromText(
                                        rawText = urlTextState,
                                        quality = quality,
                                        autoEncrypt = autoEncrypt,
                                    )
                                    if (count > 0) {
                                        scope.launch {
                                            container.preferences.setDownloadQuality(quality.key)
                                            container.preferences.setDownloadAutoEncrypt(autoEncrypt)
                                        }
                                        Toast.makeText(
                                            this@QuickDownloadActivity,
                                            "已加入后台下载（$count 个链接）",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        finish()
                                    } else {
                                        Toast.makeText(
                                            this@QuickDownloadActivity,
                                            "未检测到有效的 http/https 链接",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(2f),
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("立即后台下载", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "QuickDownloadActivity"
    }
}
