package com.transmission.remote.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.LabelOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.transmission.remote.core.data.TorrentSorter
import com.transmission.remote.core.model.LabelSummary
import com.transmission.remote.core.model.Torrent
import com.transmission.remote.core.util.Formatters
import com.transmission.remote.ui.theme.AppMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabelsScreen(
    allTorrents: List<Torrent>,
    labelSummaries: List<LabelSummary>,
    unlabeledCount: Int,
    onSelectLabelAndFilter: (String?) -> Unit,
    onOpenTorrentDetail: (Long) -> Unit,
    onBack: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var expandedLabel by remember { mutableStateOf<String?>(null) }

    val filteredLabels = remember(labelSummaries, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) labelSummaries else labelSummaries.filter { it.name.lowercase().contains(q) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("标签查看 (${labelSummaries.size})") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("搜索标签名称...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            if (filteredLabels.isEmpty() && unlabeledCount == 0) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Label,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "暂无任何标签",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "添加种子时或进入种子详情即可设置标签",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredLabels, key = { it.name }) { summary ->
                        val matchingTorrents = remember(allTorrents, summary.name) {
                            allTorrents.filter { t ->
                                t.labels.any { it.equals(summary.name, ignoreCase = true) }
                            }
                        }
                        val isExpanded = expandedLabel == summary.name

                        LabelExplorerCard(
                            title = summary.name,
                            count = summary.count,
                            totalSize = summary.totalSize,
                            activeCount = summary.activeCount,
                            isUnlabeled = false,
                            expanded = isExpanded,
                            torrents = matchingTorrents,
                            onToggleExpand = {
                                expandedLabel = if (isExpanded) null else summary.name
                            },
                            onFilterMainList = { onSelectLabelAndFilter(summary.name) },
                            onOpenTorrent = onOpenTorrentDetail
                        )
                    }

                    if (unlabeledCount > 0 && search.isBlank()) {
                        item(key = TorrentSorter.UNLABELED_SENTINEL) {
                            val unlabeledTorrents = remember(allTorrents) {
                                allTorrents.filter { it.labels.isEmpty() }
                            }
                            val isExpanded = expandedLabel == TorrentSorter.UNLABELED_SENTINEL
                            LabelExplorerCard(
                                title = "未标签",
                                count = unlabeledCount,
                                totalSize = unlabeledTorrents.sumOf { it.totalSize },
                                activeCount = unlabeledTorrents.count { it.isActive },
                                isUnlabeled = true,
                                expanded = isExpanded,
                                torrents = unlabeledTorrents,
                                onToggleExpand = {
                                    expandedLabel = if (isExpanded) null else TorrentSorter.UNLABELED_SENTINEL
                                },
                                onFilterMainList = {
                                    onSelectLabelAndFilter(TorrentSorter.UNLABELED_SENTINEL)
                                },
                                onOpenTorrent = onOpenTorrentDetail
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabelExplorerCard(
    title: String,
    count: Int,
    totalSize: Long,
    activeCount: Int,
    isUnlabeled: Boolean,
    expanded: Boolean,
    torrents: List<Torrent>,
    onToggleExpand: () -> Unit,
    onFilterMainList: () -> Unit,
    onOpenTorrent: (Long) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isUnlabeled) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isUnlabeled) {
                                Icons.Rounded.LabelOff
                            } else {
                                Icons.AutoMirrored.Rounded.Label
                            },
                            contentDescription = null,
                            tint = if (isUnlabeled) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$count 个种子 · ${Formatters.formatBytes(totalSize)}" +
                            if (activeCount > 0) " · $activeCount 个活动中" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(
                    onClick = onFilterMainList,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Rounded.FilterList,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("筛选")
                }

                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "收起" else "展开"
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = AppMotion.standardSpring()) + fadeIn(),
                exit = shrinkVertically(animationSpec = AppMotion.standardSpring()) + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider()
                    torrents.forEachIndexed { index, torrent ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenTorrent(torrent.id) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = torrent.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${torrent.status.label} · ${Formatters.formatPercent(torrent.percentDone)} · ${Formatters.formatBytes(torrent.totalSize)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (index < torrents.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}
