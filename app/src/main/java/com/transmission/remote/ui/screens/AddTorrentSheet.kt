package com.transmission.remote.ui.screens

import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.transmission.remote.core.model.SessionSettings
import com.transmission.remote.core.util.Formatters
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTorrentSheet(
    initialMagnet: String?,
    defaultDownloadDir: String,
    savedDirectories: List<String>,
    torrentDirectories: List<String> = emptyList(),
    existingLabels: List<String>,
    startImmediatelyDefault: Boolean,
    onFetchFreeSpace: suspend (String) -> Long,
    onSavePresetDirectory: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: (
        magnetOrUrl: String?,
        metainfoBase64: String?,
        downloadDir: String?,
        paused: Boolean,
        priority: Int,
        labels: List<String>
    ) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var linkText by remember(initialMagnet) { mutableStateOf(initialMagnet.orEmpty()) }
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var selectedFileBase64 by remember { mutableStateOf<String?>(null) }
    var fileError by remember { mutableStateOf<String?>(null) }

    val allDirs = remember(defaultDownloadDir, savedDirectories, torrentDirectories) {
        (listOf(defaultDownloadDir) + savedDirectories + torrentDirectories)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    var downloadDir by remember(defaultDownloadDir) { mutableStateOf(defaultDownloadDir) }
    var dirDropdownExpanded by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var dirFreeSpace by remember { mutableStateOf(-1L) }

    var startImmediately by remember(startImmediatelyDefault) { mutableStateOf(startImmediatelyDefault) }
    var priority by remember { mutableIntStateOf(0) } // -1 low, 0 normal, 1 high
    var labelsInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (linkText.isBlank()) {
            val clipText = clipboard.getText()?.text?.trim().orEmpty()
            if (clipText.startsWith("magnet:?", ignoreCase = true) ||
                clipText.endsWith(".torrent", ignoreCase = true)
            ) {
                linkText = clipText
            }
        }
    }

    LaunchedEffect(downloadDir) {
        if (downloadDir.isNotBlank()) {
            dirFreeSpace = onFetchFreeSpace(downloadDir)
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            fileError = null
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bytes = stream.readBytes()
                    require(bytes.size <= 10 * 1024 * 1024) { "种子文件过大（超过 10 MB）" }
                    selectedFileBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    selectedFileName = uri.lastPathSegment ?: "已选择种子文件"
                } ?: error("无法打开所选文件")
            }.onFailure { err ->
                fileError = err.message ?: "读取文件失败"
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "添加种子",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = linkText,
                onValueChange = {
                    linkText = it
                    if (it.isNotBlank()) {
                        selectedFileBase64 = null
                        selectedFileName = null
                        fileError = null
                    }
                },
                label = { Text("磁力链接 (magnet:) 或种子 URL") },
                placeholder = { Text("magnet:?xt=urn:btih:...") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3,
                trailingIcon = {
                    IconButton(onClick = {
                        clipboard.getText()?.text?.let { linkText = it.trim() }
                    }) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = "粘贴")
                    }
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/x-bittorrent", "*/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(selectedFileName ?: "选择本地 .torrent 文件")
                }
                if (selectedFileBase64 != null) {
                    TextButton(onClick = {
                        selectedFileBase64 = null
                        selectedFileName = null
                    }) {
                        Text("清除")
                    }
                }
            }

            fileError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Save directory selector: clickable left folder icon opens full DirectoryPickerDialog
            ExposedDropdownMenuBox(
                expanded = dirDropdownExpanded && allDirs.isNotEmpty(),
                onExpandedChange = { dirDropdownExpanded = !dirDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = downloadDir,
                    onValueChange = { downloadDir = it },
                    label = { Text("保存目录（点击左侧图标选择文件夹）") },
                    leadingIcon = {
                        IconButton(onClick = {
                            dirDropdownExpanded = false
                            showFolderPicker = true
                        }) {
                            Icon(
                                Icons.Rounded.FolderOpen,
                                contentDescription = "选择文件夹",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    trailingIcon = {
                        if (allDirs.isNotEmpty()) {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = dirDropdownExpanded)
                        }
                    },
                    supportingText = {
                        if (dirFreeSpace >= 0) {
                            Text("该目录可用空间: ${Formatters.formatFreeSpaceGb(dirFreeSpace)}")
                        }
                    },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryEditable)
                        .fillMaxWidth(),
                    singleLine = true
                )
                if (allDirs.isNotEmpty()) {
                    ExposedDropdownMenu(
                        expanded = dirDropdownExpanded,
                        onDismissRequest = { dirDropdownExpanded = false }
                    ) {
                        allDirs.forEach { dir ->
                            DropdownMenuItem(
                                text = { Text(dir) },
                                onClick = {
                                    downloadDir = dir
                                    dirDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Labels input + quick chips from existing labels
            OutlinedTextField(
                value = labelsInput,
                onValueChange = { labelsInput = it },
                label = { Text("标签（逗号分隔，可选）") },
                placeholder = { Text("例如: 电影, 4K") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (existingLabels.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val currentSet = labelsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    existingLabels.take(10).forEach { label ->
                        val selected = label in currentSet
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = if (selected) currentSet - label else currentSet + label
                                labelsInput = next.joinToString(", ")
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "带宽优先级",
                    style = MaterialTheme.typography.labelLarge
                )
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
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { startImmediately = !startImmediately }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = startImmediately,
                    onCheckedChange = { startImmediately = it }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("添加后立即开始下载", style = MaterialTheme.typography.bodyLarge)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("取消")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = linkText.isNotBlank() || selectedFileBase64 != null,
                    onClick = {
                        val labels = labelsInput
                            .split(",", "，")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                        onSubmit(
                            linkText.takeIf { it.isNotBlank() },
                            selectedFileBase64,
                            downloadDir.takeIf { it.isNotBlank() },
                            !startImmediately,
                            priority,
                            labels
                        )
                        onDismiss()
                    }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("添加")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showFolderPicker) {
        DirectoryPickerDialog(
            currentSelection = downloadDir,
            defaultDir = defaultDownloadDir,
            directories = allDirs,
            onFetchFreeSpace = onFetchFreeSpace,
            onAddDirectory = onSavePresetDirectory,
            onSelect = { chosen ->
                downloadDir = chosen
                showFolderPicker = false
            },
            onDismiss = { showFolderPicker = false }
        )
    }
}

@Composable
fun DirectoryPickerDialog(
    currentSelection: String,
    defaultDir: String,
    directories: List<String>,
    onFetchFreeSpace: suspend (String) -> Long,
    onAddDirectory: (String) -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var customDir by remember { mutableStateOf("") }
    var extraDirs by remember { mutableStateOf<List<String>>(emptyList()) }
    val freeSpaceMap = remember { mutableStateMapOf<String, Long>() }

    val mergedDirs = remember(defaultDir, directories, extraDirs) {
        (listOf(defaultDir) + extraDirs + directories)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    LaunchedEffect(mergedDirs) {
        mergedDirs.forEach { dir ->
            if (dir !in freeSpaceMap) {
                freeSpaceMap[dir] = onFetchFreeSpace(dir)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择服务器保存目录") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customDir,
                        onValueChange = { customDir = it },
                        label = { Text("新增路径") },
                        placeholder = { Text("/downloads/movies") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalIconButton(
                        enabled = customDir.isNotBlank(),
                        onClick = {
                            val clean = customDir.trim()
                            onAddDirectory(clean)
                            extraDirs = listOf(clean) + extraDirs
                            customDir = ""
                            scope.launch {
                                freeSpaceMap[clean] = onFetchFreeSpace(clean)
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加目录")
                    }
                }

                HorizontalDivider()

                if (mergedDirs.isEmpty()) {
                    Text(
                        text = "暂无可选目录，请在上方输入服务器保存路径。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(mergedDirs, key = { it }) { dir ->
                            val isSelected = dir == currentSelection.trim()
                            val isDefault = dir == defaultDir.trim() && defaultDir.isNotBlank()
                            val space = freeSpaceMap[dir] ?: -1L

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(dir) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.FolderOpen
                                        },
                                        contentDescription = null,
                                        tint = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dir + if (isDefault) "（默认）" else "",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected || isDefault) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (space >= 0) {
                                                "可用空间: ${Formatters.formatFreeSpaceGb(space)}"
                                            } else {
                                                "点击选择此目录"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSpeedLimitSheet(
    session: SessionSettings?,
    onDismiss: () -> Unit,
    onApply: (kotlinx.serialization.json.JsonObject) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var downEnabled by remember(session) { mutableStateOf(session?.speedLimitDownEnabled ?: false) }
    var downLimit by remember(session) { mutableStateOf((session?.speedLimitDown ?: 1024L).toFloat()) }
    var upEnabled by remember(session) { mutableStateOf(session?.speedLimitUpEnabled ?: false) }
    var upLimit by remember(session) { mutableStateOf((session?.speedLimitUp ?: 256L).toFloat()) }
    var altEnabled by remember(session) { mutableStateOf(session?.altSpeedEnabled ?: false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "快速限速设置",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("启用备用限速（龟速模式）", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "当前备用限速: ↓ ${session?.altSpeedDown ?: 50} KB/s · ↑ ${session?.altSpeedUp ?: 50} KB/s",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = altEnabled, onCheckedChange = { altEnabled = it })
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("全局下载限速: ${downLimit.roundToInt()} KB/s")
                    Switch(checked = downEnabled, onCheckedChange = { downEnabled = it })
                }
                Slider(
                    value = downLimit.coerceIn(50f, 51200f),
                    onValueChange = { downLimit = it },
                    valueRange = 50f..51200f,
                    enabled = downEnabled
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("全局上传限速: ${upLimit.roundToInt()} KB/s")
                    Switch(checked = upEnabled, onCheckedChange = { upEnabled = it })
                }
                Slider(
                    value = upLimit.coerceIn(10f, 20480f),
                    onValueChange = { upLimit = it },
                    valueRange = 10f..20480f,
                    enabled = upEnabled
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("取消") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = {
                    val args = buildJsonObject {
                        put("alt-speed-enabled", JsonPrimitive(altEnabled))
                        put("speed-limit-down-enabled", JsonPrimitive(downEnabled))
                        put("speed-limit-down", JsonPrimitive(downLimit.roundToInt().toLong()))
                        put("speed-limit-up-enabled", JsonPrimitive(upEnabled))
                        put("speed-limit-up", JsonPrimitive(upLimit.roundToInt().toLong()))
                    }
                    onApply(args)
                    onDismiss()
                }) {
                    Text("应用限速")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
