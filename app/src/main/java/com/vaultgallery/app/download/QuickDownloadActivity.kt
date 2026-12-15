package com.vaultgallery.app.download

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import com.vaultgallery.app.VaultGalleryApp
import com.vaultgallery.app.data.VaultSettingsState
import com.vaultgallery.app.ui.theme.VaultGalleryTheme
import com.vaultgallery.app.ui.theme.VaultTheme
import kotlinx.coroutines.launch

/**
 * Translucent share-target overlay Activity modeled directly after Seal's QuickDownloadActivity.
 * Allows sharing any link from X/Twitter, Douyin, YouTube, Bilibili, TikTok, or browser to download
 * directly into VaultGallery's private library without leaving the source app.
 */
class QuickDownloadActivity : ComponentActivity() {

    private fun extractSharedUrl(intent: Intent?): String {
        if (intent == null) return ""
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val raw = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                UrlExtractor.extractFirstUrl(raw) ?: raw.trim()
            }
            Intent.ACTION_VIEW -> intent.dataString.orEmpty()
            else -> ""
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

        val app = application as VaultGalleryApp
        val container = app.container

        setContent {
            val settings by container.preferences.settingsFlow.collectAsStateWithLifecycle(
                initialValue = VaultSettingsState()
            )
            VaultGalleryTheme(themeMode = settings.themeMode) {
                val colors = VaultTheme.colors
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val scope = rememberCoroutineScope()

                var urlText by remember { mutableStateOf(initialUrl) }
                var quality by remember(settings.downloadQuality) {
                    mutableStateOf(DownloadQualityPreset.fromKey(settings.downloadQuality))
                }
                var autoEncrypt by remember(settings.downloadAutoEncrypt) {
                    mutableStateOf(settings.downloadAutoEncrypt)
                }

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
                            value = urlText,
                            onValueChange = { urlText = it },
                            label = { Text("视频链接") },
                            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            maxLines = 2,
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
                                    text = "若保险箱已解锁则自动加密并清理明文，未解锁时保存到 .nomedia 隐藏区",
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
                                    val count = container.downloadManager.enqueueFromText(
                                        rawText = urlText,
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
}
