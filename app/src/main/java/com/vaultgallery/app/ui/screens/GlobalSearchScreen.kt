package com.vaultgallery.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultgallery.app.ai.AiSemanticSearchHit
import com.vaultgallery.app.data.MediaType
import com.vaultgallery.app.data.SyncStatus
import com.vaultgallery.app.ui.DurationFilter
import com.vaultgallery.app.ui.UnifiedLibraryItem
import com.vaultgallery.app.ui.VaultViewModel
import com.vaultgallery.app.ui.theme.MediaStatusChip
import com.vaultgallery.app.ui.theme.MediaStatusKind

private enum class SearchQuickFilter(val label: String) {
    ALL("全部"),
    UNFINISHED("未看完"),
    FAVORITE("喜欢"),
    CLOUD_ONLY("仅云端"),
    PENDING_ENCRYPT("待加密"),
    RECENT("最近7天"),
}

private enum class SearchSourceFilter(val label: String) {
    ALL("全部来源"),
    VAULT("保险箱"),
    PLAINTEXT("待加密目录"),
}

private enum class SearchTypeFilter(val label: String) {
    ALL("全部类型"),
    VIDEO("仅视频"),
    PHOTO("仅照片"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GlobalSearchScreen(
    viewModel: VaultViewModel,
    initialQuery: String = "",
    onBack: () -> Unit,
    onOpenVaultMedia: (mediaId: String, seekMs: Long) -> Unit,
    onOpenSealMedia: (path: String, seekMs: Long) -> Unit,
    onSelectFolderAndReturn: (String) -> Unit,
    onOpenAiCenter: () -> Unit = {},
    onPlayKeysInFeed: (label: String, videoKeys: List<String>) -> Unit = { _, _ -> },
) {
    val allItems by viewModel.allUnifiedLibraryItems.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val allBookmarks by viewModel.allBookmarks.collectAsState()
    val aiIndexedCount by viewModel.aiIndexedCount.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var aiSemanticHits by remember { mutableStateOf<List<AiSemanticSearchHit>>(emptyList()) }
    var quickFilter by remember { mutableStateOf(SearchQuickFilter.ALL) }
    var typeFilter by remember { mutableStateOf(SearchTypeFilter.ALL) }
    var durationFilter by remember { mutableStateOf(DurationFilter.ALL) }
    var sourceFilter by remember { mutableStateOf(SearchSourceFilter.ALL) }
    var showAdvancedSheet by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (initialQuery.isBlank()) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val trimmed = query.trim()
    val itemByKey = remember(allItems) { allItems.associateBy { it.key } }
    val itemByVaultId = remember(allItems) {
        allItems.mapNotNull { it.vaultEntity?.let { v -> v.id to it } }.toMap()
    }

    LaunchedEffect(trimmed, aiIndexedCount) {
        if (trimmed.length >= 2 && aiIndexedCount > 0) {
            viewModel.searchSemanticFrames(trimmed) { hits ->
                aiSemanticHits = hits
            }
        } else {
            aiSemanticHits = emptyList()
        }
    }

    val matchedBookmarks = remember(allBookmarks, trimmed) {
        if (trimmed.isEmpty()) emptyList()
        else allBookmarks.filter { it.label.contains(trimmed, ignoreCase = true) }
    }
    val sevenDaysAgo = remember { System.currentTimeMillis() - 7L * 24L * 3600L * 1000L }

    // Collect distinct tags across encrypted library
    val allTags = remember(allItems) {
        allItems.mapNotNull { it.vaultEntity?.tags }
            .flatMap { raw -> raw.split(",", "，", " ", "#").map { it.trim() } }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    val matchedFolders = remember(folders, trimmed) {
        if (trimmed.isEmpty()) emptyList()
        else folders.filter { it.name.contains(trimmed, ignoreCase = true) }
    }

    val matchedTags = remember(allTags, trimmed) {
        if (trimmed.isEmpty()) emptyList()
        else allTags.filter { it.first.contains(trimmed, ignoreCase = true) }
    }

    val hasActiveFilters = quickFilter != SearchQuickFilter.ALL ||
        typeFilter != SearchTypeFilter.ALL ||
        durationFilter != DurationFilter.ALL ||
        sourceFilter != SearchSourceFilter.ALL

    val filteredMedia = remember(allItems, trimmed, quickFilter, typeFilter, durationFilter, sourceFilter) {
        if (trimmed.isEmpty() && !hasActiveFilters) {
            emptyList()
        } else {
            allItems.filter { item ->
                val matchesQuery = trimmed.isEmpty() ||
                    item.title.contains(trimmed, ignoreCase = true) ||
                    item.sourceLabel.contains(trimmed, ignoreCase = true) ||
                    (item.vaultEntity?.tags?.contains(trimmed, ignoreCase = true) == true)

                val matchesQuick = when (quickFilter) {
                    SearchQuickFilter.ALL -> true
                    SearchQuickFilter.UNFINISHED -> item.mediaType == MediaType.VIDEO && item.lastPositionMs > 2_000L
                    SearchQuickFilter.FAVORITE -> item.isFavorite
                    SearchQuickFilter.CLOUD_ONLY -> item.vaultEntity?.syncStatus == SyncStatus.CLOUD_ONLY
                    SearchQuickFilter.PENDING_ENCRYPT -> !item.isEncryptedVault
                    SearchQuickFilter.RECENT -> item.timestamp >= sevenDaysAgo
                }

                val matchesType = when (typeFilter) {
                    SearchTypeFilter.ALL -> true
                    SearchTypeFilter.VIDEO -> item.mediaType == MediaType.VIDEO
                    SearchTypeFilter.PHOTO -> item.mediaType == MediaType.PHOTO
                }

                val matchesDuration = when (durationFilter) {
                    DurationFilter.ALL -> true
                    DurationFilter.UNDER_1M -> item.mediaType == MediaType.VIDEO && item.durationMs in 1L..59_999L
                    DurationFilter.MIN_1_TO_10 -> item.mediaType == MediaType.VIDEO && item.durationMs in 60_000L..599_999L
                    DurationFilter.MIN_10_TO_30 -> item.mediaType == MediaType.VIDEO && item.durationMs in 600_000L..1_799_999L
                    DurationFilter.OVER_30M -> item.mediaType == MediaType.VIDEO && item.durationMs >= 1_800_000L
                }

                val matchesSource = when (sourceFilter) {
                    SearchSourceFilter.ALL -> true
                    SearchSourceFilter.VAULT -> item.isEncryptedVault
                    SearchSourceFilter.PLAINTEXT -> !item.isEncryptedVault
                }

                matchesQuery && matchesQuick && matchesType && matchesDuration && matchesSource
            }
        }
    }

    val matchedVideos = remember(filteredMedia) { filteredMedia.filter { it.mediaType == MediaType.VIDEO } }
    val matchedPhotos = remember(filteredMedia) { filteredMedia.filter { it.mediaType == MediaType.PHOTO } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Top search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    placeholder = { Text("搜索文件名、标签、文件夹...", fontSize = 14.sp) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "清空", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (trimmed.isNotEmpty()) viewModel.addRecentSearch(trimmed)
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
                IconButton(onClick = { showAdvancedSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "高级筛选",
                        tint = if (typeFilter != SearchTypeFilter.ALL ||
                            durationFilter != DurationFilter.ALL ||
                            sourceFilter != SearchSourceFilter.ALL
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            // Quick filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SearchQuickFilter.entries) { chip ->
                    FilterChip(
                        selected = quickFilter == chip,
                        onClick = { quickFilter = chip },
                        label = { Text(chip.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }

            // Active advanced filter summary pills
            if (typeFilter != SearchTypeFilter.ALL ||
                durationFilter != DurationFilter.ALL ||
                sourceFilter != SearchSourceFilter.ALL
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (typeFilter != SearchTypeFilter.ALL) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { typeFilter = SearchTypeFilter.ALL },
                                label = { Text("${typeFilter.label} ×", fontSize = 11.sp) },
                            )
                        }
                    }
                    if (durationFilter != DurationFilter.ALL) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { durationFilter = DurationFilter.ALL },
                                label = { Text("${durationFilter.label} ×", fontSize = 11.sp) },
                            )
                        }
                    }
                    if (sourceFilter != SearchSourceFilter.ALL) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { sourceFilter = SearchSourceFilter.ALL },
                                label = { Text("${sourceFilter.label} ×", fontSize = 11.sp) },
                            )
                        }
                    }
                }
            }

            // Content: either landing (recent history + popular tags) or grouped results
            if (trimmed.isEmpty() && !hasActiveFilters) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    if (settings.recentSearchQueries.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "最近搜索（仅存本地）",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    TextButton(onClick = { viewModel.clearRecentSearches() }) {
                                        Text("清空历史", fontSize = 12.sp)
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    settings.recentSearchQueries.forEach { term ->
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .clickable { query = term }
                                                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.History,
                                                    null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(term, fontSize = 13.sp)
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "删除历史",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clickable { viewModel.removeRecentSearch(term) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (allTags.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "常用标签",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    allTags.take(12).forEach { (tag, count) ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.clickable {
                                                query = tag
                                                viewModel.addRecentSearch(tag)
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Tag,
                                                    null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text("$tag ($count)", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (settings.recentSearchQueries.isEmpty() && allTags.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 64.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Search,
                                        null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Text(
                                        "按文件名、标签或文件夹即时检索",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        "点击上方筛选标签或右上角筛选按钮按时长与来源筛选",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val hasAnyResult = matchedFolders.isNotEmpty() ||
                    matchedTags.isNotEmpty() ||
                    matchedBookmarks.isNotEmpty() ||
                    aiSemanticHits.isNotEmpty() ||
                    matchedVideos.isNotEmpty() ||
                    matchedPhotos.isNotEmpty()

                if (!hasAnyResult) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                "未找到匹配的媒体或文件夹",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "尝试缩短关键词或放宽上方筛选条件",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (hasActiveFilters) {
                                TextButton(
                                    onClick = {
                                        quickFilter = SearchQuickFilter.ALL
                                        typeFilter = SearchTypeFilter.ALL
                                        durationFilter = DurationFilter.ALL
                                        sourceFilter = SearchSourceFilter.ALL
                                    }
                                ) {
                                    Text("重置所有筛选")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (aiIndexedCount == 0 && trimmed.length >= 2) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenAiCenter),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "开启离线本地 AI 索引，即可用“海边/夜景/夕阳/霓虹”自然语言搜画面直达秒数 →",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        if (aiSemanticHits.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    SearchGroupHeader("✨ AI 语义画面命中（直达对应秒数）", aiSemanticHits.size)
                                    val aiVideoKeys = aiSemanticHits.mapNotNull { hit ->
                                        itemByKey[hit.mediaKey]?.takeIf { it.mediaType == MediaType.VIDEO }?.key
                                    }
                                    if (aiVideoKeys.isNotEmpty()) {
                                        TextButton(
                                            onClick = { onPlayKeysInFeed("AI 搜片：$trimmed", aiVideoKeys) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Icon(Icons.Rounded.PlayCircleOutline, null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("沉浸刷连播", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                            items(aiSemanticHits, key = { "ai:${it.mediaKey}" }) { hit ->
                                val item = itemByKey[hit.mediaKey] ?: return@items
                                fun openAt(tsMs: Long) {
                                    if (trimmed.isNotEmpty()) viewModel.addRecentSearch(trimmed)
                                    item.vaultEntity?.let { onOpenVaultMedia(it.id, tsMs) }
                                        ?: item.sealFile?.let { onOpenSealMedia(it.path, tsMs) }
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { openAt(hit.bestTimestampMs) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${hit.matchedReason} · 最佳匹配 ${formatDuration(hit.bestTimestampMs)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                        if (hit.matchedTimestampsMs.isNotEmpty() && item.mediaType == MediaType.VIDEO) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                hit.matchedTimestampsMs.forEachIndexed { idx, tsMs ->
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = if (idx == 0) {
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                                        },
                                                        border = BorderStroke(
                                                            1.dp,
                                                            MaterialTheme.colorScheme.primary.copy(alpha = if (idx == 0) 0.45f else 0.2f),
                                                        ),
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable { openAt(tsMs) },
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            Icon(
                                                                Icons.Rounded.PlayCircleOutline,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(13.dp),
                                                            )
                                                            Text(
                                                                text = "空降 ${formatDuration(tsMs)}",
                                                                fontSize = 11.sp,
                                                                fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Medium,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (matchedBookmarks.isNotEmpty()) {
                            item {
                                SearchGroupHeader("精彩片段书签", matchedBookmarks.size)
                            }
                            items(matchedBookmarks, key = { "bm:${it.id}" }) { bm ->
                                val parent = itemByVaultId[bm.mediaId] ?: return@items
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (trimmed.isNotEmpty()) viewModel.addRecentSearch(trimmed)
                                            onOpenVaultMedia(bm.mediaId, bm.positionMs)
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(Icons.Rounded.Bookmark, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${bm.label} · ${formatDuration(bm.positionMs)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = parent.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (matchedFolders.isNotEmpty()) {
                            item {
                                SearchGroupHeader("文件夹", matchedFolders.size)
                            }
                            items(matchedFolders, key = { "folder:${it.id}" }) { folder ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (trimmed.isNotEmpty()) viewModel.addRecentSearch(trimmed)
                                            onSelectFolderAndReturn(folder.id)
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Folder,
                                            null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = folder.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }

                        if (matchedTags.isNotEmpty()) {
                            item {
                                SearchGroupHeader("标签", matchedTags.size)
                            }
                            item {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    matchedTags.forEach { (tag, count) ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier.clickable {
                                                query = tag
                                                viewModel.addRecentSearch(tag)
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Tag,
                                                    null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text("$tag ($count)", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (matchedVideos.isNotEmpty()) {
                            item {
                                SearchGroupHeader("视频", matchedVideos.size)
                            }
                            items(matchedVideos, key = { "vid:${it.key}" }) { item ->
                                SearchResultMediaRow(
                                    item = item,
                                    onClick = {
                                        if (trimmed.isNotEmpty()) viewModel.addRecentSearch(trimmed)
                                        item.vaultEntity?.let { onOpenVaultMedia(it.id, -1L) }
                                            ?: item.sealFile?.let { onOpenSealMedia(it.path, -1L) }
                                    },
                                )
                            }
                        }

                        if (matchedPhotos.isNotEmpty()) {
                            item {
                                SearchGroupHeader("照片", matchedPhotos.size)
                            }
                            items(matchedPhotos, key = { "img:${it.key}" }) { item ->
                                SearchResultMediaRow(
                                    item = item,
                                    onClick = {
                                        if (trimmed.isNotEmpty()) viewModel.addRecentSearch(trimmed)
                                        item.vaultEntity?.let { onOpenVaultMedia(it.id, -1L) }
                                            ?: item.sealFile?.let { onOpenSealMedia(it.path, -1L) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdvancedSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAdvancedSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("高级筛选", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("媒体类型", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchTypeFilter.entries.forEach { t ->
                            FilterChip(
                                selected = typeFilter == t,
                                onClick = { typeFilter = t },
                                label = { Text(t.label) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("视频时长", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DurationFilter.entries.forEach { d ->
                            FilterChip(
                                selected = durationFilter == d,
                                onClick = { durationFilter = d },
                                label = { Text(d.label) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("存储来源", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchSourceFilter.entries.forEach { s ->
                            FilterChip(
                                selected = sourceFilter == s,
                                onClick = { sourceFilter = s },
                                label = { Text(s.label) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        onClick = {
                            typeFilter = SearchTypeFilter.ALL
                            durationFilter = DurationFilter.ALL
                            sourceFilter = SearchSourceFilter.ALL
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("重置")
                    }
                    Button(
                        onClick = { showAdvancedSheet = false },
                        modifier = Modifier.weight(2f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("应用筛选")
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchGroupHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun SearchResultMediaRow(
    item: UnifiedLibraryItem,
    onClick: () -> Unit,
) {
    val statusKind = when {
        !item.isEncryptedVault -> MediaStatusKind.PENDING_ENCRYPT
        item.vaultEntity?.syncStatus == SyncStatus.CLOUD_ONLY -> MediaStatusKind.CLOUD_ONLY
        item.vaultEntity?.syncStatus == SyncStatus.ERROR -> MediaStatusKind.SYNC_ERROR
        else -> MediaStatusKind.VAULT_ENCRYPTED
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (item.mediaType == MediaType.VIDEO) {
                        Icons.Rounded.PlayCircleOutline
                    } else {
                        Icons.Rounded.Image
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MediaStatusChip(kind = statusKind)
                    val meta = buildList {
                        if (item.durationMs > 0L) add(formatDuration(item.durationMs))
                        if (item.sizeBytes > 0L) add(formatFileSize(item.sizeBytes))
                    }.joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
