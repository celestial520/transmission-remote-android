package com.transmission.remote.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.transmission.remote.BuildConfig
import com.transmission.remote.core.data.AppBackup
import com.transmission.remote.core.model.AppColorPalette
import com.transmission.remote.core.model.ThemeMode
import com.transmission.remote.core.util.Formatters
import com.transmission.remote.ui.MainUiState
import com.transmission.remote.ui.MainViewModel
import com.transmission.remote.worker.NotificationHelper
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onOpenServers: () -> Unit,
    onOpenDirectorySettings: () -> Unit,
    onOpenSpeedSettings: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = uiState.preferences

    var showIntervalDialog by remember { mutableStateOf(false) }
    var showBackupOptionsDialog by remember { mutableStateOf(false) }
    var showImportOptionsDialog by remember { mutableStateOf(false) }
    var pendingRestoreBackup by remember { mutableStateOf<AppBackup?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setNotificationsEnabled(granted)
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val jsonText = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(jsonText.toByteArray(Charsets.UTF_8))
                    } ?: error("无法写入目标文件")
                }.onSuccess {
                    snackbarHostState.showSnackbar("备份成功，已保存为 JSON 文件")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("备份失败: ${err.message}")
                }
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("无法读取该文件")
                    viewModel.parseBackupJson(text).getOrThrow()
                }.onSuccess { backup ->
                    pendingRestoreBackup = backup
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("解析备份失败: ${err.message}")
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("选项") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // 1. Items matching Screenshot 1 ("选项")
            ListItem(
                headlineContent = { Text("更新间隔") },
                supportingContent = {
                    Text(
                        if (prefs.updateIntervalSeconds <= 0) {
                            "种子列表更新间隔：仅手动刷新"
                        } else {
                            "种子列表更新间隔：每 ${prefs.updateIntervalSeconds} 秒"
                        }
                    )
                },
                leadingContent = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                modifier = Modifier.clickable { showIntervalDialog = true }
            )

            ListItem(
                headlineContent = { Text("服务器") },
                supportingContent = { Text("添加或删除服务器 (${uiState.servers.size})") },
                leadingContent = { Icon(Icons.Rounded.Dns, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenServers)
            )

            ListItem(
                headlineContent = { Text("通知") },
                supportingContent = { Text("种子完成通知") },
                leadingContent = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
                trailingContent = {
                    Switch(
                        checked = prefs.notificationsEnabled,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !NotificationHelper.hasNotificationPermission(context)
                            ) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setNotificationsEnabled(enable)
                            }
                        }
                    )
                },
                modifier = Modifier.clickable {
                    val next = !prefs.notificationsEnabled
                    if (next && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !NotificationHelper.hasNotificationPermission(context)
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.setNotificationsEnabled(next)
                    }
                }
            )

            ListItem(
                headlineContent = { Text("显示“添加种子”浮动按钮") },
                trailingContent = {
                    Checkbox(
                        checked = prefs.showAddFab,
                        onCheckedChange = { viewModel.setShowAddFab(it) }
                    )
                },
                modifier = Modifier.clickable { viewModel.setShowAddFab(!prefs.showAddFab) }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            // 2. Requested extra features: Default Download Dir, Speed Limit, Logs
            ListItem(
                headlineContent = { Text("默认保存目录选择") },
                supportingContent = {
                    Text(
                        uiState.sessionSettings?.downloadDir?.ifBlank { "未连接服务器" }
                            ?: "管理服务器默认路径与常用保存目录"
                    )
                },
                leadingContent = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenDirectorySettings)
            )

            ListItem(
                headlineContent = { Text("限速设置") },
                supportingContent = { Text("全局上传/下载限速、备用龟速模式与定时计划") },
                leadingContent = { Icon(Icons.Rounded.Speed, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenSpeedSettings)
            )

            ListItem(
                headlineContent = { Text("运行日志") },
                supportingContent = { Text("查看 RPC 通信、连接与操作记录") },
                leadingContent = { Icon(Icons.Rounded.Description, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenLogs)
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            // 3. Backup & Restore
            ListItem(
                headlineContent = { Text("导出配置备份") },
                supportingContent = { Text("备份所有服务器账号、密码及应用设置") },
                leadingContent = { Icon(Icons.Rounded.Backup, contentDescription = null) },
                modifier = Modifier.clickable { showBackupOptionsDialog = true }
            )

            ListItem(
                headlineContent = { Text("导入配置恢复") },
                supportingContent = { Text("从备份文件或剪贴板恢复服务器与设置") },
                leadingContent = { Icon(Icons.Rounded.Restore, contentDescription = null) },
                modifier = Modifier.clickable { showImportOptionsDialog = true }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            // 4. Appearance & Theme Mode (Auto / Light / Dark + Dynamic Color + Palette)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "主题与配色",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = ThemeMode.entries.size
                            )
                        ) {
                            Text(mode.label)
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setUseDynamicColor(!prefs.useDynamicColor) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Material You 动态取色", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "跟随系统壁纸自动生成主题颜色",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.useDynamicColor,
                            onCheckedChange = { viewModel.setUseDynamicColor(it) }
                        )
                    }
                }

                Text(
                    text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && prefs.useDynamicColor) {
                        "主题色板（关闭动态取色后生效）"
                    } else {
                        "主题色板"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppColorPalette.entries.forEach { palette ->
                        val selected = prefs.colorPalette == palette
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                if (prefs.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    viewModel.setUseDynamicColor(false)
                                }
                                viewModel.setColorPalette(palette)
                            }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(palette.seedHex))
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 2.5.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = palette.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            // 5. Advanced ("高级") & About ("关于")
            ListItem(
                headlineContent = { Text("高级") },
                supportingContent = { Text("高级选项（端口、加密、做种率、队列、DHT/PEX）") },
                leadingContent = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenAdvancedSettings)
            )
            ListItem(
                headlineContent = { Text("关于") },
                supportingContent = { Text("当前版本 v${BuildConfig.VERSION_NAME} · 手动检查更新") },
                leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenAbout)
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showIntervalDialog) {
        val options = listOf(0, 2, 5, 10, 15, 30, 60)
        AlertDialog(
            onDismissRequest = { showIntervalDialog = false },
            title = { Text("更新间隔") },
            text = {
                Column {
                    options.forEach { sec ->
                        val label = if (sec == 0) "仅手动刷新" else "每 $sec 秒"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setUpdateInterval(sec)
                                    showIntervalDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = prefs.updateIntervalSeconds == sec,
                                onClick = {
                                    viewModel.setUpdateInterval(sec)
                                    showIntervalDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showIntervalDialog = false }) { Text("关闭") }
            }
        )
    }

    if (showBackupOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showBackupOptionsDialog = false },
            title = { Text("导出配置备份") },
            text = {
                Text("将导出 ${uiState.servers.size} 个服务器配置（含地址、端口、账号与密码）以及全部外观、排序、目录和通知设置。\n注意：备份文件含明文密码，请妥善保存。")
            },
            confirmButton = {
                Button(onClick = {
                    showBackupOptionsDialog = false
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                    exportFileLauncher.launch("transmission-backup-$stamp.json")
                }) {
                    Text("保存为文件")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showBackupOptionsDialog = false
                        scope.launch {
                            val jsonText = viewModel.exportBackupJson()
                            clipboard.setText(AnnotatedString(jsonText))
                            snackbarHostState.showSnackbar("备份内容已复制到剪贴板")
                        }
                    }) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("复制 JSON")
                    }
                    TextButton(onClick = { showBackupOptionsDialog = false }) { Text("取消") }
                }
            }
        )
    }

    if (showImportOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showImportOptionsDialog = false },
            title = { Text("导入配置恢复") },
            text = { Text("请选择从本地备份文件（.json）导入，或直接读取剪贴板中的备份 JSON。") },
            confirmButton = {
                Button(onClick = {
                    showImportOptionsDialog = false
                    importFileLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                }) {
                    Text("选择备份文件")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showImportOptionsDialog = false
                        val clipText = clipboard.getText()?.text.orEmpty()
                        if (clipText.isBlank()) {
                            scope.launch { snackbarHostState.showSnackbar("剪贴板为空") }
                        } else {
                            viewModel.parseBackupJson(clipText)
                                .onSuccess { pendingRestoreBackup = it }
                                .onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar("剪贴板内容无效: ${err.message}")
                                    }
                                }
                        }
                    }) {
                        Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("从剪贴板读取")
                    }
                    TextButton(onClick = { showImportOptionsDialog = false }) { Text("取消") }
                }
            }
        )
    }

    pendingRestoreBackup?.let { backup ->
        val exportedAt = Formatters.formatEpochSeconds(backup.exportedAtMillis / 1000L)
        val serverNames = backup.servers.joinToString("、") { it.name }.ifBlank { "无" }
        AlertDialog(
            onDismissRequest = { pendingRestoreBackup = null },
            title = { Text("确认恢复备份") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("导出时间：$exportedAt")
                    Text("服务器 (${backup.servers.size} 个)：$serverNames")
                    Text("常用目录：${backup.preferences.savedDirectories.size} 个")
                    Text(
                        text = "你可以选择「完全覆盖」恢复所有服务器与设置，或「仅合并服务器」保留当前设置。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    pendingRestoreBackup = null
                    viewModel.restoreBackup(backup, mergeServersOnly = false)
                }) {
                    Text("完全覆盖恢复")
                }
            },
            dismissButton = {
                Row {
                    OutlinedButton(onClick = {
                        pendingRestoreBackup = null
                        viewModel.restoreBackup(backup, mergeServersOnly = true)
                    }) {
                        Text("仅合并服务器")
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(onClick = { pendingRestoreBackup = null }) { Text("取消") }
                }
            }
        )
    }
}
