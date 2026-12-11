package com.transmission.remote.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.transmission.remote.core.data.TorrentSorter
import com.transmission.remote.core.model.LabelSummary
import com.transmission.remote.core.model.ServerConfig
import com.transmission.remote.core.model.SortOption
import com.transmission.remote.core.model.ThemeMode
import com.transmission.remote.core.util.Formatters
import com.transmission.remote.ui.theme.AppMotion

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainDrawerContent(
    servers: List<ServerConfig>,
    activeServer: ServerConfig?,
    isConnected: Boolean,
    sortOption: SortOption,
    sortAscending: Boolean,
    themeMode: ThemeMode,
    freeSpaceBytes: Long,
    labelSummaries: List<LabelSummary>,
    unlabeledCount: Int,
    selectedLabel: String?,
    onSelectServer: (String) -> Unit,
    onManageServers: () -> Unit,
    onSelectSortOption: (SortOption) -> Unit,
    onSelectLabel: (String?) -> Unit,
    onOpenLabelsScreen: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onOpenSpeedSettings: () -> Unit,
    onOpenDirectorySettings: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var serverMenuExpanded by remember { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (serverMenuExpanded) 180f else 0f,
        animationSpec = AppMotion.standardSpring(),
        label = "serverArrow"
    )

    ModalDrawerSheet(
        modifier = Modifier.width(310.dp),
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            // Top Header matching classic Transmission drawer + Material 3 polish
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = activeServer?.avatarLetter() ?: "T",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            val dotColor by animateColorAsState(
                                targetValue = if (isConnected) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                label = "connDot"
                            )
                            Surface(
                                shape = CircleShape,
                                color = dotColor,
                                modifier = Modifier.size(14.dp),
                                tonalElevation = 2.dp
                            ) {}
                        }

                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "设置",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { serverMenuExpanded = !serverMenuExpanded }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeServer?.name ?: "未配置服务器",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeServer?.let { "${it.host}:${it.port}" } ?: "点击添加服务器",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "切换服务器",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.rotate(arrowRotation)
                        )
                    }

                    AnimatedVisibility(
                        visible = serverMenuExpanded,
                        enter = expandVertically(animationSpec = AppMotion.standardSpring()) + fadeIn(),
                        exit = shrinkVertically(animationSpec = AppMotion.standardSpring()) + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.16f))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            servers.forEach { server ->
                                val selected = server.id == activeServer?.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            serverMenuExpanded = false
                                            onSelectServer(server.id)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = server.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        serverMenuExpanded = false
                                        onManageServers()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "管理 / 添加服务器",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Scrollable middle: Labels + Sort By
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
            ) {
                // Label viewing section
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "标签查看",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "全部管理",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenLabelsScreen)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (labelSummaries.isNotEmpty() || unlabeledCount > 0) {
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedLabel == null,
                            onClick = { onSelectLabel(null) },
                            label = { Text("全部") }
                        )
                        labelSummaries.take(8).forEach { label ->
                            FilterChip(
                                selected = selectedLabel == label.name,
                                onClick = { onSelectLabel(label.name) },
                                label = { Text("${label.name} (${label.count})") }
                            )
                        }
                        if (unlabeledCount > 0) {
                            FilterChip(
                                selected = selectedLabel == TorrentSorter.UNLABELED_SENTINEL,
                                onClick = { onSelectLabel(TorrentSorter.UNLABELED_SENTINEL) },
                                label = { Text("未标签 ($unlabeledCount)") }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "暂无标签（可在种子详情中添加标签）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                Text(
                    text = "排序方式",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                )

                SortOption.entries.forEach { option ->
                    val isSelected = option == sortOption
                    val dirRotation by animateFloatAsState(
                        targetValue = if (sortAscending) 0f else 180f,
                        animationSpec = AppMotion.standardSpring(),
                        label = "sortDir_${option.name}"
                    )
                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = option.label,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        selected = isSelected,
                        onClick = { onSelectSortOption(option) },
                        badge = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = if (sortAscending) "升序" else "降序",
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(dirRotation),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                // Quick shortcuts for Speed Limit, Default Dir, Labels, Logs
                NavigationDrawerItem(
                    icon = { Icon(Icons.AutoMirrored.Rounded.Label, contentDescription = null) },
                    label = { Text("标签浏览器") },
                    selected = false,
                    onClick = onOpenLabelsScreen,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Rounded.Speed, contentDescription = null) },
                    label = { Text("限速设置") },
                    selected = false,
                    onClick = onOpenSpeedSettings,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                    label = { Text("默认保存目录") },
                    selected = false,
                    onClick = onOpenDirectorySettings,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }

            HorizontalDivider()

            // Bottom pinned section matching screenshot 2: Theme Mode, Logs, Settings, Free Space
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(vertical = 6.dp)
            ) {
                NavigationDrawerItem(
                    icon = {
                        AnimatedContent(
                            targetState = themeMode,
                            transitionSpec = {
                                fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                            },
                            label = "themeIcon"
                        ) { mode ->
                            Icon(
                                imageVector = when (mode) {
                                    ThemeMode.AUTO -> Icons.Rounded.BrightnessAuto
                                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    ThemeMode.DARK -> Icons.Rounded.Bedtime
                                },
                                contentDescription = mode.label
                            )
                        }
                    },
                    label = { Text("夜间模式") },
                    badge = {
                        Text(
                            text = themeMode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    selected = false,
                    onClick = onCycleThemeMode,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                NavigationDrawerItem(
                    icon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                    label = { Text("运行日志") },
                    selected = false,
                    onClick = onOpenLogs,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                NavigationDrawerItem(
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text("设置") },
                    selected = false,
                    onClick = onOpenSettings,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "可用空间：${Formatters.formatFreeSpaceGb(freeSpaceBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
