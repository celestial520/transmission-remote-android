package com.transmission.remote.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.transmission.remote.core.data.TorrentSorter
import com.transmission.remote.core.model.Torrent
import com.transmission.remote.core.model.TorrentFilter
import com.transmission.remote.core.model.TorrentStatus
import com.transmission.remote.core.util.Formatters
import com.transmission.remote.ui.MainUiState
import com.transmission.remote.ui.MainViewModel
import com.transmission.remote.ui.theme.AppMotion
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onOpenTorrentDetail: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenServers: () -> Unit,
    onOpenSpeedSettings: () -> Unit,
    onOpenDirectorySettings: () -> Unit,
    onOpenLabels: () -> Unit,
    onOpenLogs: () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddSheet by remember { mutableStateOf(false) }
    var showQuickSpeedSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var deleteConfirmIds by remember { mutableStateOf<List<Long>?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(uiState.pendingMagnetUri) {
        if (!uiState.pendingMagnetUri.isNullOrBlank()) {
            showAddSheet = true
        }
    }

    val inSelectionMode = uiState.selectedTorrentIds.isNotEmpty()

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { runCatching { drawerState.close() } }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            MainDrawerContent(
                servers = uiState.servers,
                activeServer = uiState.activeServer,
                isConnected = uiState.isConnected,
                sortOption = uiState.preferences.sortOption,
                sortAscending = uiState.preferences.sortAscending,
                themeMode = uiState.preferences.themeMode,
                freeSpaceBytes = uiState.freeSpaceBytes,
                labelSummaries = uiState.labelSummaries,
                unlabeledCount = uiState.unlabeledCount,
                selectedLabel = uiState.selectedLabel,
                onSelectServer = { id ->
                    viewModel.selectServer(id)
                    scope.launch { runCatching { drawerState.close() } }
                },
                onManageServers = {
                    scope.launch { runCatching { drawerState.close() } }
                    onOpenServers()
                },
                onSelectSortOption = { viewModel.selectSortOption(it) },
                onSelectLabel = { label ->
                    viewModel.selectLabel(label)
                    scope.launch { runCatching { drawerState.close() } }
                },
                onOpenLabelsScreen = {
                    scope.launch { runCatching { drawerState.close() } }
                    onOpenLabels()
                },
                onCycleThemeMode = { viewModel.cycleThemeMode() },
                onOpenSpeedSettings = {
                    scope.launch { runCatching { drawerState.close() } }
                    onOpenSpeedSettings()
                },
                onOpenDirectorySettings = {
                    scope.launch { runCatching { drawerState.close() } }
                    onOpenDirectorySettings()
                },
                onOpenLogs = {
                    scope.launch { runCatching { drawerState.close() } }
                    onOpenLogs()
                },
                onOpenSettings = {
                    scope.launch { runCatching { drawerState.close() } }
                    onOpenSettings()
                }
            )
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                AnimatedContent(
                    targetState = inSelectionMode,
                    label = "topBarMode"
                ) { selecting ->
                    if (selecting) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            ),
                            navigationIcon = {
                                IconButton(onClick = { viewModel.clearSelection() }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "取消选择")
                                }
                            },
                            title = { Text("已选 ${uiState.selectedTorrentIds.size} 项") },
                            actions = {
                                IconButton(onClick = { viewModel.selectAllVisible() }) {
                                    Icon(Icons.Rounded.SelectAll, contentDescription = "全选")
                                }
                            }
                        )
                    } else {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                titleContentColor = MaterialTheme.colorScheme.onPrimary,
                                navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                                actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { runCatching { drawerState.open() } } }) {
                                    Icon(Icons.Rounded.Menu, contentDescription = "打开侧边栏")
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = uiState.activeServer?.name ?: "Transmission",
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "↓ ${Formatters.formatSpeed(uiState.sessionStats.downloadSpeed)}  ↑ ${Formatters.formatSpeed(uiState.sessionStats.uploadSpeed)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f)
                                    )
                                }
                            },
                            actions = {
                                val altOn = uiState.sessionSettings?.altSpeedEnabled == true
                                val speedTint by animateColorAsState(
                                    targetValue = if (altOn) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimary
                                    },
                                    label = "altSpeedTint"
                                )
                                IconButton(onClick = { viewModel.toggleAltSpeed() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = if (altOn) "备用限速已开启" else "切换备用限速",
                                        tint = speedTint
                                    )
                                }
                                IconButton(onClick = { viewModel.toggleSearchVisibility() }) {
                                    Icon(Icons.Rounded.Search, contentDescription = "搜索种子")
                                }
                                IconButton(onClick = { viewModel.refresh(userInitiated = true) }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
                                }
                                Box {
                                    IconButton(onClick = { showOverflowMenu = true }) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "更多菜单")
                                    }
                                    DropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("添加种子") },
                                            leadingIcon = { Icon(Icons.Rounded.Add, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showAddSheet = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("快速限速面板") },
                                            leadingIcon = { Icon(Icons.Rounded.Speed, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showQuickSpeedSheet = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("标签查看 (${uiState.labelSummaries.size})") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Label, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenLabels()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("全部开始") },
                                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                viewModel.startTorrents(emptyList())
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("全部暂停") },
                                            leadingIcon = { Icon(Icons.Rounded.Pause, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                viewModel.stopTorrents(emptyList())
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("设置") },
                                            leadingIcon = { Icon(Icons.Rounded.Settings, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenSettings()
                                            }
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            },
            floatingActionButton = {
                AnimatedVisibility(
                    visible = uiState.preferences.showAddFab && uiState.activeServer != null && !inSelectionMode,
                    enter = scaleIn(animationSpec = AppMotion.snappySpring()) + fadeIn(),
                    exit = scaleOut(animationSpec = AppMotion.snappySpring()) + fadeOut()
                ) {
                    FloatingActionButton(
                        onClick = { showAddSheet = true },
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加种子")
                    }
                }
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = inSelectionMode,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    Surface(
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            val ids = uiState.selectedTorrentIds.toList()
                            IconButton(onClick = { viewModel.startTorrents(ids) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "开始")
                            }
                            IconButton(onClick = { viewModel.stopTorrents(ids) }) {
                                Icon(Icons.Rounded.Pause, contentDescription = "暂停")
                            }
                            IconButton(onClick = { viewModel.verifyTorrents(ids) }) {
                                Icon(Icons.Rounded.Verified, contentDescription = "校验")
                            }
                            IconButton(onClick = { deleteConfirmIds = ids }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "删除",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Animated search bar
                AnimatedVisibility(
                    visible = uiState.isSearchVisible,
                    enter = expandVertically(animationSpec = AppMotion.standardSpring()) + fadeIn(),
                    exit = shrinkVertically(animationSpec = AppMotion.standardSpring()) + fadeOut()
                ) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = { Text("按名称、保存目录或标签搜索...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "清除搜索")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                if (uiState.activeServer == null) {
                    EmptyServerPlaceholder(
                        onAddServer = onOpenServers,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Status filter chips
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(TorrentFilter.entries, key = { it.name }) { filter ->
                            val count = countForFilter(uiState.allTorrents, filter)
                            FilterChip(
                                selected = uiState.selectedFilter == filter,
                                onClick = { viewModel.selectFilter(filter) },
                                label = { Text("${filter.label} ($count)") }
                            )
                        }
                    }

                    // Active Label filter banner
                    AnimatedVisibility(visible = uiState.selectedLabel != null) {
                        val labelName = if (uiState.selectedLabel == TorrentSorter.UNLABELED_SENTINEL) {
                            "未标签"
                        } else {
                            uiState.selectedLabel.orEmpty()
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Label,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "当前标签筛选：$labelName",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.setLabelFilterExplicit(null) }) {
                                    Text("清除")
                                }
                            }
                        }
                    }

                    // Connection error banner
                    AnimatedVisibility(visible = uiState.errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = uiState.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenLogs) {
                                    Text("日志")
                                }
                            }
                        }
                    }

                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = { viewModel.refresh(userInitiated = true) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        when {
                            uiState.isInitialLoading && uiState.allTorrents.isEmpty() -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                            uiState.filteredTorrents.isEmpty() -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "当前筛选下没有种子",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (uiState.selectedFilter != TorrentFilter.ALL ||
                                            uiState.selectedLabel != null ||
                                            uiState.searchQuery.isNotBlank()
                                        ) {
                                            TextButton(onClick = {
                                                viewModel.selectFilter(TorrentFilter.ALL)
                                                viewModel.setLabelFilterExplicit(null)
                                                viewModel.setSearchQuery("")
                                            }) {
                                                Text("重置所有筛选")
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                LazyColumn(
                                    contentPadding = PaddingValues(
                                        start = 12.dp,
                                        end = 12.dp,
                                        top = 4.dp,
                                        bottom = 96.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(
                                        items = uiState.filteredTorrents.distinctBy { it.id },
                                        key = { it.id }
                                    ) { torrent ->
                                        TorrentCard(
                                            torrent = torrent,
                                            selected = torrent.id in uiState.selectedTorrentIds,
                                            onClick = {
                                                if (inSelectionMode) {
                                                    viewModel.toggleTorrentSelection(torrent.id)
                                                } else {
                                                    onOpenTorrentDetail(torrent.id)
                                                }
                                            },
                                            onLongClick = { viewModel.toggleTorrentSelection(torrent.id) },
                                            onTogglePlayPause = {
                                                if (torrent.isPaused) {
                                                    viewModel.startTorrents(listOf(torrent.id))
                                                } else {
                                                    viewModel.stopTorrents(listOf(torrent.id))
                                                }
                                            },
                                            onLabelClick = { label -> viewModel.selectLabel(label) },
                                            modifier = Modifier.animateItem(
                                                placementSpec = AppMotion.intOffsetSpring()
                                            )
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

    if (showAddSheet) {
        val torrentDirs = remember(uiState.allTorrents) {
            uiState.allTorrents.map { it.downloadDir.trim() }.filter { it.isNotEmpty() }.distinct()
        }
        AddTorrentSheet(
            initialMagnet = uiState.pendingMagnetUri,
            defaultDownloadDir = uiState.sessionSettings?.downloadDir
                ?: uiState.activeServer?.defaultDownloadDir.orEmpty(),
            savedDirectories = uiState.preferences.savedDirectories,
            torrentDirectories = torrentDirs,
            existingLabels = uiState.labelSummaries.map { it.name },
            startImmediatelyDefault = uiState.preferences.startAddedTorrents,
            onFetchFreeSpace = { dir -> viewModel.fetchFreeSpace(dir) },
            onSavePresetDirectory = { dir -> viewModel.addPresetDirectory(dir) },
            onDismiss = {
                showAddSheet = false
                viewModel.setPendingMagnetUri(null)
            },
            onSubmit = { link, base64, dir, paused, priority, labels ->
                viewModel.addTorrent(link, base64, dir, paused, priority, labels)
            }
        )
    }

    if (showQuickSpeedSheet) {
        QuickSpeedLimitSheet(
            session = uiState.sessionSettings,
            onDismiss = { showQuickSpeedSheet = false },
            onApply = { args -> viewModel.updateSessionArguments(args, "限速设置已生效") }
        )
    }

    deleteConfirmIds?.let { ids ->
        DeleteTorrentDialog(
            count = ids.size,
            onDismiss = { deleteConfirmIds = null },
            onConfirm = { deleteLocalData ->
                viewModel.removeTorrents(ids, deleteLocalData)
                deleteConfirmIds = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun TorrentCard(
    torrent: Torrent,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onLabelClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = torrent.percentDone.toFloat().coerceIn(0f, 1f),
        animationSpec = AppMotion.standardSpring(),
        label = "progress_${torrent.id}"
    )

    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "cardColor_${torrent.id}"
    )

    val progressColor = when {
        torrent.hasError -> MaterialTheme.colorScheme.error
        torrent.isCompleted -> MaterialTheme.colorScheme.tertiary
        torrent.isPaused -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = torrent.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${torrent.status.label} · ${Formatters.formatBytes(torrent.downloadedEver)} / ${Formatters.formatBytes(torrent.totalSize)} · ${Formatters.formatPercent(torrent.percentDone)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (torrent.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (torrent.isPaused) "开始" else "暂停",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = Formatters.formatSpeed(torrent.rateDownload),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = Formatters.formatSpeed(torrent.rateUpload),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Text(
                    text = buildString {
                        if (!torrent.isCompleted && torrent.eta > 0) {
                            append("剩余 ${Formatters.formatEta(torrent.eta)} · ")
                        }
                        append("分享率 ${Formatters.formatRatio(torrent.uploadRatio)}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (torrent.labels.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    torrent.labels.forEach { label ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable { onLabelClick(label) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Label,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }

            if (torrent.hasError) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = torrent.errorString.ifBlank { "任务出现错误 (代码 ${torrent.error})" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyServerPlaceholder(
    onAddServer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "欢迎使用 Transmission",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "尚未添加 Transmission 服务器，请先配置服务器地址、端口及账号信息。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onAddServer) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("添加 Transmission 服务器")
            }
        }
    }
}

@Composable
fun DeleteTorrentDialog(
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: (deleteLocalData: Boolean) -> Unit
) {
    var deleteLocalData by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("删除种子") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("确定要移除选中的 $count 个种子吗？")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { deleteLocalData = !deleteLocalData },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = deleteLocalData,
                        onCheckedChange = { deleteLocalData = it }
                    )
                    Text("同时删除服务器本地已下载数据")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(deleteLocalData) }) {
                Text("确定删除")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

private fun countForFilter(torrents: List<Torrent>, filter: TorrentFilter): Int = when (filter) {
    TorrentFilter.ALL -> torrents.size
    TorrentFilter.DOWNLOADING -> torrents.count { it.isDownloading }
    TorrentFilter.SEEDING -> torrents.count { it.isSeeding }
    TorrentFilter.ACTIVE -> torrents.count { it.isActive }
    TorrentFilter.PAUSED -> torrents.count { it.isPaused }
    TorrentFilter.COMPLETED -> torrents.count { it.isCompleted }
    TorrentFilter.ERROR -> torrents.count { it.hasError }
}
