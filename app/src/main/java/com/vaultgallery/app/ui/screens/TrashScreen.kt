package com.vaultgallery.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.vaultgallery.app.data.VaultMediaEntity
import com.vaultgallery.app.media.VaultEncryptedImage
import com.vaultgallery.app.ui.VaultViewModel
import com.vaultgallery.app.ui.theme.DestructiveConfirmDialog
import com.vaultgallery.app.ui.theme.SecurityNoticeBanner
import com.vaultgallery.app.ui.theme.VaultTheme
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    viewModel: VaultViewModel,
    imageLoader: ImageLoader,
    thumbFileFor: (String) -> File,
    onBack: () -> Unit,
) {
    val trashed by viewModel.trashedMedia.collectAsState()
    val colors = VaultTheme.colors
    var showEmptyConfirm by remember { mutableStateOf(false) }
    var itemPendingWipe by remember { mutableStateOf<VaultMediaEntity?>(null) }

    val totalBytes = remember(trashed) { trashed.sumOf { it.sizeBytes } }
    val nowMs = remember(trashed) { System.currentTimeMillis() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("加密回收站", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (trashed.isEmpty()) "30 天防误删保护" else "${trashed.size} 项 · 占用 ${formatFileSize(totalBytes)}",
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
                actions = {
                    if (trashed.isNotEmpty()) {
                        TextButton(onClick = { showEmptyConfirm = true }) {
                            Text("清空", color = colors.danger, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        if (trashed.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(52.dp),
                    )
                    Text("加密回收站为空", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "在影库删除的加密视频和照片会先暂存于此保留 30 天，到期后自动彻底销毁。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    SecurityNoticeBanner(
                        text = "回收站内文件仍保持 AES-256-GCM 密文隔离状态，不会出现在影库、沉浸刷、喜欢或搜索中，到期前可随时一键无损还原。",
                        isWarning = false,
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { viewModel.restoreTrashedItems(trashed) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.RestoreFromTrash, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("全部还原", fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { showEmptyConfirm = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteForever, null, tint = colors.danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("全部彻底销毁", color = colors.danger, fontSize = 13.sp)
                        }
                    }
                }

                items(trashed, key = { it.id }) { item ->
                    val elapsedDays = ((nowMs - item.trashedAt).coerceAtLeast(0L) / (24L * 3600L * 1000L)).toInt()
                    val remainDays = (30 - elapsedDays).coerceAtLeast(1)
                    val thumbFile = remember(item.id) { thumbFileFor(item.id) }
                    val thumbModel = remember(item.id, item.thumbVersion) {
                        if (thumbFile.exists()) {
                            VaultEncryptedImage(
                                file = thumbFile,
                                versionKey = item.thumbVersion.toLong() * 31L + thumbFile.lastModified(),
                            )
                        } else null
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(88.dp)
                                    .aspectRatio(16f / 10f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.thumbnailPlaceholder),
                            ) {
                                if (thumbModel != null) {
                                    AsyncImage(
                                        model = thumbModel,
                                        imageLoader = imageLoader,
                                        contentDescription = item.originalName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = item.originalName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "剩余 $remainDays 天 · ${formatFileSize(item.sizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (remainDays <= 5) colors.danger else colors.textSecondary,
                                )
                            }
                            IconButton(onClick = { viewModel.restoreTrashedItems(listOf(item)) }) {
                                Icon(
                                    Icons.Rounded.RestoreFromTrash,
                                    contentDescription = "还原",
                                    tint = colors.success,
                                )
                            }
                            IconButton(onClick = { itemPendingWipe = item }) {
                                Icon(
                                    Icons.Rounded.DeleteForever,
                                    contentDescription = "彻底销毁",
                                    tint = colors.danger,
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showEmptyConfirm) {
        DestructiveConfirmDialog(
            title = "清空加密回收站？",
            message = "即将彻底销毁 ${trashed.size} 个文件（共 ${formatFileSize(totalBytes)}）。\n\n本地密文与云端副本均将被永久清理，此操作不可撤销。",
            confirmLabel = "彻底清空",
            onConfirm = {
                showEmptyConfirm = false
                viewModel.emptyTrash()
            },
            onDismiss = { showEmptyConfirm = false },
        )
    }

    val targetWipe = itemPendingWipe
    if (targetWipe != null) {
        DestructiveConfirmDialog(
            title = "彻底销毁该文件？",
            message = "「${targetWipe.originalName}」（${formatFileSize(targetWipe.sizeBytes)}）将被永久删除。\n\n此操作不可恢复。",
            confirmLabel = "彻底销毁",
            onConfirm = {
                itemPendingWipe = null
                viewModel.deleteTrashedPermanently(listOf(targetWipe))
            },
            onDismiss = { itemPendingWipe = null },
        )
    }
}
