package com.vaultgallery.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.ui.VaultViewModel
import com.vaultgallery.app.ui.theme.SecurityNoticeBanner
import com.vaultgallery.app.ui.theme.VaultTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanTransferScreen(
    viewModel: VaultViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val colors = VaultTheme.colors
    val state by viewModel.lanTransferState.collectAsState()
    val vaultMode by viewModel.vaultMode.collectAsState()

    // Guarantee LAN port is closed immediately upon leaving this screen
    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopLanTransferServer()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("局域网 Wi-Fi 加密互传", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "电脑浏览器直传视频并即时 AES-256 加密入库 · 离开即停服",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SecurityNoticeBanner(
                    text = "仅绑定本地 Wi-Fi 局域网网卡，每次启动生成随机 6 位一次性 PIN 码（连续输错 5 次自动锁定）。切后台锁定或退出本页面时自动关闭端口。",
                    isWarning = false,
                )
            }

            if (vaultMode == VaultMode.DECOY) {
                item {
                    SecurityNoticeBanner(
                        text = "当前处于诱饵空间，局域网互传已自动禁用。",
                        isWarning = true,
                    )
                }
            } else {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (state.isRunning) colors.synced.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    tint = if (state.isRunning) colors.synced else colors.textSecondary,
                                    modifier = Modifier.size(26.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (state.isRunning) "互传服务运行中" else "互传服务未开启",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (state.isRunning) {
                                            "本次已安全加密接收 ${state.uploadedCount} 个文件"
                                        } else {
                                            "请确保电脑与手机连接在同一个 Wi-Fi 下"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }

                            if (state.isRunning) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.cardInnerSurface,
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text("1. 电脑浏览器访问地址", fontSize = 11.sp, color = colors.textSecondary)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = state.url,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accent,
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cm.setPrimaryClip(ClipData.newPlainText("VaultLAN", state.url))
                                                    Toast.makeText(context, "已复制局域网地址", Toast.LENGTH_SHORT).show()
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("复制", fontSize = 11.sp)
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text("2. 一次性 6 位访问 PIN 码", fontSize = 11.sp, color = colors.textSecondary)
                                        Text(
                                            text = state.oneTimePin.chunked(3).joinToString("  "),
                                            fontSize = 30.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (state.pinLockedOut) colors.danger else colors.textPrimary,
                                        )
                                        if (state.pinLockedOut) {
                                            Text("PIN 连续输错 5 次已锁定，请点击下方重启服务刷新 PIN。", fontSize = 11.sp, color = colors.danger)
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("允许电脑端浏览并下载私密库", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text("默认关闭（仅允许上传入库），开启后需通过 PIN 才可下载", fontSize = 11.sp, color = colors.textSecondary)
                                }
                                Switch(
                                    checked = state.allowBrowseDownload,
                                    onCheckedChange = { viewModel.setLanAllowBrowseDownload(it) },
                                )
                            }

                            if (!state.errorMessage.isNullOrBlank()) {
                                Text(state.errorMessage!!, fontSize = 12.sp, color = colors.danger)
                            }

                            Button(
                                onClick = {
                                    if (state.isRunning) viewModel.stopLanTransferServer()
                                    else viewModel.startLanTransferServer()
                                },
                                colors = if (state.isRunning) {
                                    ButtonDefaults.buttonColors(containerColor = colors.danger)
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.PowerSettingsNew, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.isRunning) "立即停止局域网服务" else "开启局域网 Wi-Fi 互传")
                            }
                        }
                    }
                }

                if (state.recentLogs.isNotEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("实时传输日志", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                state.recentLogs.forEach { logLine ->
                                    Text(logLine, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
