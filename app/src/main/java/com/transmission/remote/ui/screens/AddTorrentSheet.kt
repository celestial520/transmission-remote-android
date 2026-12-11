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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.transmission.remote.core.model.SessionSettings
import com.transmission.remote.core.util.Formatters
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTorrentSheet(
    initialMagnet: String?,
    defaultDownloadDir: String,
    savedDirectories: List<String>,
    existingLabels: List<String>,
    startImmediatelyDefault: Boolean,
    onFetchFreeSpace: suspend (String) -> Long,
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

    val allDirs = remember(defaultDownloadDir, savedDirectories) {
        (listOf(defaultDownloadDir) + savedDirectories)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    var downloadDir by remember(defaultDownloadDir) { mutableStateOf(defaultDownloadDir) }
    var dirDropdownExpanded by remember { mutableStateOf(false) }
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
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bytes = stream.readBytes()
                    selectedFileBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    selectedFileName = uri.lastPathSegment ?: "已选择种子文件"
                }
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

            // Save directory selector with dropdown + custom text + free space preview
            ExposedDropdownMenuBox(
                expanded = dirDropdownExpanded && allDirs.isNotEmpty(),
                onExpandedChange = { dirDropdownExpanded = !dirDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = downloadDir,
                    onValueChange = { downloadDir = it },
                    label = { Text("保存目录") },
                    leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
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
