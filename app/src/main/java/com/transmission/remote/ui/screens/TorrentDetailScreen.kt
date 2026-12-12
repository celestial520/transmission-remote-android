package com.transmission.remote.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.transmission.remote.core.model.Torrent
import com.transmission.remote.core.util.Formatters
import com.transmission.remote.ui.MainUiState
import com.transmission.remote.ui.MainViewModel
import com.transmission.remote.ui.theme.AppMotion
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TorrentDetailScreen(
    torrentId: Long,
    uiState: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(torrentId) {
        viewModel.loadTorrentDetail(torrentId)
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.clearTorrentDetail() }
    }

    val torrent = uiState.detailTorrent?.takeIf { it.id == torrentId }
        ?: uiState.allTorrents.firstOrNull { it.id == torrentId }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showEditLabelsDialog by remember { mutableStateOf(false) }
    var showBandwidthDialog by remember { mutableStateOf(false) }

    val tabs = listOf("概览", "文件", "Tracker", "用户")
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Text(
                        text = torrent?.name ?: "种子详情",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                actions = {
                    if (torrent != null) {
                        IconButton(onClick = {
                            if (torrent.isPaused) {
                                viewModel.startTorrents(listOf(torrent.id))
                            } else {
                                viewModel.stopTorrents(listOf(torrent.id))
                            }
                        }) {
                            Icon(
                                imageVector = if (torrent.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (torrent.isPaused) "开始" else "暂停"
                            )
                        }
                        IconButton(onClick = { viewModel.loadTorrentDetail(torrentId) }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "删除",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (torrent == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.isDetailLoading) {
                    CircularProgressIndicator()
                } else {
                    Text("未找到该种子信息")
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                PrimaryTabRow(selectedTabIndex = pagerState.currentPage) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            text = { Text(title) }
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (page) {
                        0 -> GeneralTab(
                            torrent = torrent,
                            onVerify = { viewModel.verifyTorrents(listOf(torrent.id)) },
                            onReannounce = { viewModel.reannounceTorrents(listOf(torrent.id)) },
                            onMoveLocation = { showMoveDialog = true },
                            onEditLabels = { showEditLabelsDialog = true },
                            onEditBandwidth = { showBandwidthDialog = true }
                        )
                        1 -> FilesTab(
                            torrent = torrent,
                            onSetWanted = { indices, wanted ->
                                viewModel.setFilesWanted(torrent.id, indices, wanted)
                            },
                            onSetPriority = { indices, priority ->
                                viewModel.setFilesPriority(torrent.id, indices, priority)
                            }
                        )
                        2 -> TrackersTab(torrent = torrent)
                        3 -> PeersTab(torrent = torrent)
                    }
                }
            }
        }
    }

    if (showDeleteDialog && torrent != null) {
        DeleteTorrentDialog(
            count = 1,
            onDismiss = { showDeleteDialog = false },
            onConfirm = { deleteData ->
                showDeleteDialog = false
                viewModel.removeTorrents(listOf(torrent.id), deleteData)
                onBack()
            }
        )
    }

    if (showMoveDialog && torrent != null) {
        val knownDirs = remember(uiState.preferences.savedDirectories, uiState.allTorrents, uiState.sessionSettings) {
            (listOfNotNull(uiState.sessionSettings?.downloadDir) +
                uiState.preferences.savedDirectories +
                uiState.allTorrents.map { it.downloadDir })
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
        MoveLocationDialog(
            currentDir = torrent.downloadDir,
            defaultDir = uiState.sessionSettings?.downloadDir.orEmpty(),
            savedDirs = knownDirs,
            onFetchFreeSpace = { dir -> viewModel.fetchFreeSpace(dir) },
            onSavePresetDirectory = { dir -> viewModel.addPresetDirectory(dir) },
            onDismiss = { showMoveDialog = false },
            onConfirm = { newPath, moveData ->
                showMoveDialog = false
                viewModel.setTorrentLocation(listOf(torrent.id), newPath, moveData)
            }
        )
    }

    if (showEditLabelsDialog && torrent != null) {
        EditLabelsDialog(
            currentLabels = torrent.labels,
            allKnownLabels = uiState.labelSummaries.map { it.name },
            onDismiss = { showEditLabelsDialog = false },
            onSave = { updated ->
                showEditLabelsDialog = false
                viewModel.updateTorrentLabels(torrent.id, updated)
            }
        )
    }

    if (showBandwidthDialog && torrent != null) {
        TorrentBandwidthDialog(
            torrent = torrent,
            onDismiss = { showBandwidthDialog = false },
            onSave = { priority, dlEnabled, dlLimit, ulEnabled, ulLimit ->
                showBandwidthDialog = false
                viewModel.updateTorrentBandwidth(
                    torrentId = torrent.id,
                    priority = priority,
                    downloadLimited = dlEnabled,
                    downloadLimitKbps = dlLimit,
                    uploadLimited = ulEnabled,
                    uploadLimitKbps = ulLimit
                )
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneralTab(
    torrent: Torrent,
    onVerify: () -> Unit,
    onReannounce: () -> Unit,
    onMoveLocation: () -> Unit,
    onEditLabels: () -> Unit,
    onEditBandwidth: () -> Unit
) {
    val progress by animateFloatAsState(
        targetValue = torrent.percentDone.toFloat().coerceIn(0f, 1f),
        animationSpec = AppMotion.standardSpring(),
        label = "detailProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = torrent.status.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = Formatters.formatPercent(torrent.percentDone),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    strokeCap = StrokeCap.Round
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "↓ ${Formatters.formatSpeed(torrent.rateDownload)} · ↑ ${Formatters.formatSpeed(torrent.rateUpload)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "剩余: ${Formatters.formatEta(torrent.eta)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Quick action row
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onVerify) {
                Icon(Icons.Rounded.Verified, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("校验数据")
            }
            OutlinedButton(onClick = onReannounce) {
                Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("重新汇报")
            }
            OutlinedButton(onClick = onMoveLocation) {
                Icon(Icons.Rounded.DriveFileMove, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("更改目录")
            }
            OutlinedButton(onClick = onEditBandwidth) {
                Icon(Icons.Rounded.Speed, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("单种限速")
            }
        }

        // Labels management card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.Label, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("标签", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = onEditLabels) {
                        Text("编辑标签")
                    }
                }

                if (torrent.labels.isEmpty()) {
                    Text(
                        text = "暂无标签，点击右上角可添加",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        torrent.labels.forEach { label ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Metadata info card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoRow("保存目录", torrent.downloadDir)
                InfoRow("总大小", Formatters.formatBytes(torrent.totalSize))
                InfoRow("已下载", Formatters.formatBytes(torrent.downloadedEver))
                InfoRow("已上传", Formatters.formatBytes(torrent.uploadedEver))
                InfoRow("分享率", Formatters.formatRatio(torrent.uploadRatio))
                InfoRow("连接用户", "${torrent.peersConnected} (下载来源 ${torrent.peersSendingToUs} / 上传目标 ${torrent.peersGettingFromUs})")
                InfoRow("添加时间", Formatters.formatEpochSeconds(torrent.addedDate))
                InfoRow("完成时间", Formatters.formatEpochSeconds(torrent.doneDate))
                InfoRow("Hash", torrent.hashString)
                if (torrent.creator.isNotBlank()) InfoRow("制作工具", torrent.creator)
                if (torrent.comment.isNotBlank()) InfoRow("备注", torrent.comment)
                if (torrent.hasError) InfoRow("错误信息", torrent.errorString)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value.ifBlank { "--" },
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun FilesTab(
    torrent: Torrent,
    onSetWanted: (List<Int>, Boolean) -> Unit,
    onSetPriority: (List<Int>, Int) -> Unit
) {
    if (torrent.files.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无文件列表（可能正在获取元数据）")
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onSetWanted(torrent.files.map { it.index }, true) },
                modifier = Modifier.weight(1f)
            ) {
                Text("全部下载")
            }
            OutlinedButton(
                onClick = { onSetWanted(torrent.files.map { it.index }, false) },
                modifier = Modifier.weight(1f)
            ) {
                Text("全部跳过")
            }
        }
        HorizontalDivider()

        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(torrent.files, key = { it.index }) { file ->
                var priorityMenu by remember { mutableStateOf(false) }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = file.wanted,
                            onCheckedChange = { wanted ->
                                onSetWanted(listOf(file.index), wanted)
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { file.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                strokeCap = StrokeCap.Round
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${Formatters.formatBytes(file.bytesCompleted)} / ${Formatters.formatBytes(file.length)} (${Formatters.formatPercent(file.progress.toDouble())})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box {
                            val prioLabel = when {
                                file.priority < 0 -> "低"
                                file.priority > 0 -> "高"
                                else -> "中"
                            }
                            TextButton(onClick = { priorityMenu = true }) {
                                Text(prioLabel)
                            }
                            DropdownMenu(
                                expanded = priorityMenu,
                                onDismissRequest = { priorityMenu = false }
                            ) {
                                listOf(-1 to "低优先级", 0 to "正常优先级", 1 to "高优先级").forEach { (p, title) ->
                                    DropdownMenuItem(
                                        text = { Text(title) },
                                        onClick = {
                                            priorityMenu = false
                                            onSetPriority(listOf(file.index), p)
                                        }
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

@Composable
private fun TrackersTab(torrent: Torrent) {
    if (torrent.trackers.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无 Tracker 信息")
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(
            items = torrent.trackers,
            key = { idx, tracker -> "${idx}_${tracker.id}_${tracker.announce}" }
        ) { _, tracker ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = tracker.announce,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Tier ${tracker.tier} · 做种: ${if (tracker.seederCount >= 0) tracker.seederCount else "--"} · 下载: ${if (tracker.leecherCount >= 0) tracker.leecherCount else "--"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (tracker.lastAnnounceResult.isNotBlank()) {
                        Text(
                            text = "状态: ${tracker.lastAnnounceResult}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (tracker.lastAnnounceSucceeded) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PeersTab(torrent: Torrent) {
    if (torrent.peers.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("当前无已连接用户")
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(
            items = torrent.peers,
            key = { idx, peer -> "${idx}_${peer.address}:${peer.port}" }
        ) { _, peer ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${peer.address}:${peer.port}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${peer.clientName.ifBlank { "未知客户端" }} · 进度 ${Formatters.formatPercent(peer.progress)} · ${peer.flagStr}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "↓ ${Formatters.formatSpeed(peer.rateToClient)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "↑ ${Formatters.formatSpeed(peer.rateToPeer)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveLocationDialog(
    currentDir: String,
    defaultDir: String,
    savedDirs: List<String>,
    onFetchFreeSpace: suspend (String) -> Long,
    onSavePresetDirectory: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (path: String, moveData: Boolean) -> Unit
) {
    var path by remember { mutableStateOf(currentDir) }
    var moveData by remember { mutableStateOf(true) }
    var showFolderPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("更改保存目录") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("新保存目录") },
                    leadingIcon = {
                        IconButton(onClick = { showFolderPicker = true }) {
                            Icon(
                                Icons.Rounded.FolderOpen,
                                contentDescription = "选择文件夹",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (savedDirs.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        savedDirs.take(6).forEach { dir ->
                            FilterChip(
                                selected = path == dir,
                                onClick = { path = dir },
                                label = { Text(dir, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { moveData = !moveData },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = moveData, onCheckedChange = { moveData = it })
                    Text("移动已有文件到新目录")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = path.isNotBlank(),
                onClick = { onConfirm(path, moveData) }
            ) {
                Text("确定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )

    if (showFolderPicker) {
        DirectoryPickerDialog(
            currentSelection = path,
            defaultDir = defaultDir,
            directories = savedDirs,
            onFetchFreeSpace = onFetchFreeSpace,
            onAddDirectory = onSavePresetDirectory,
            onSelect = { selected ->
                path = selected
                showFolderPicker = false
            },
            onDismiss = { showFolderPicker = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditLabelsDialog(
    currentLabels: List<String>,
    allKnownLabels: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var labels by remember { mutableStateOf(currentLabels) }
    var newLabel by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑标签") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text("输入新标签") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        enabled = newLabel.isNotBlank(),
                        onClick = {
                            val clean = newLabel.trim()
                            if (clean.isNotEmpty() && clean !in labels) {
                                labels = labels + clean
                            }
                            newLabel = ""
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加")
                    }
                }

                if (labels.isNotEmpty()) {
                    Text("当前标签", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        labels.forEach { label ->
                            InputChip(
                                selected = true,
                                onClick = { labels = labels - label },
                                label = { Text(label) },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "移除", modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }

                val suggestions = allKnownLabels.filter { it !in labels }
                if (suggestions.isNotEmpty()) {
                    Text("快速添加已有标签", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        suggestions.take(10).forEach { suggestion ->
                            FilterChip(
                                selected = false,
                                onClick = { labels = labels + suggestion },
                                label = { Text("+ $suggestion") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(labels) }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun TorrentBandwidthDialog(
    torrent: Torrent,
    onDismiss: () -> Unit,
    onSave: (priority: Int, dlEnabled: Boolean, dlLimit: Long, ulEnabled: Boolean, ulLimit: Long) -> Unit
) {
    var priority by remember { mutableIntStateOf(torrent.bandwidthPriority) }
    var dlEnabled by remember { mutableStateOf(torrent.downloadLimited) }
    var dlText by remember { mutableStateOf(torrent.downloadLimit.coerceAtLeast(100).toString()) }
    var ulEnabled by remember { mutableStateOf(torrent.uploadLimited) }
    var ulText by remember { mutableStateOf(torrent.uploadLimit.coerceAtLeast(50).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("单种限速与优先级") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val options = listOf(-1 to "低", 0 to "正常", 1 to "高")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    options.forEachIndexed { idx, (value, label) ->
                        SegmentedButton(
                            selected = priority == value,
                            onClick = { priority = value },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size)
                        ) {
                            Text(label)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("下载限速 (KB/s)")
                    Switch(checked = dlEnabled, onCheckedChange = { dlEnabled = it })
                }
                if (dlEnabled) {
                    OutlinedTextField(
                        value = dlText,
                        onValueChange = { dlText = it.filter { ch -> ch.isDigit() } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("上传限速 (KB/s)")
                    Switch(checked = ulEnabled, onCheckedChange = { ulEnabled = it })
                }
                if (ulEnabled) {
                    OutlinedTextField(
                        value = ulText,
                        onValueChange = { ulText = it.filter { ch -> ch.isDigit() } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    priority,
                    dlEnabled,
                    dlText.toLongOrNull() ?: 0L,
                    ulEnabled,
                    ulText.toLongOrNull() ?: 0L
                )
            }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
