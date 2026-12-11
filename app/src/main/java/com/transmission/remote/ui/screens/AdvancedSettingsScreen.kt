package com.transmission.remote.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.transmission.remote.ui.MainUiState
import com.transmission.remote.ui.MainViewModel
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedSettingsScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val session = uiState.sessionSettings
    val prefs = uiState.preferences

    var incompleteEnabled by remember(session) { mutableStateOf(session?.incompleteDirEnabled ?: false) }
    var incompleteDir by remember(session) { mutableStateOf(session?.incompleteDir.orEmpty()) }
    var seedRatioLimited by remember(session) { mutableStateOf(session?.seedRatioLimited ?: false) }
    var seedRatioText by remember(session) { mutableStateOf((session?.seedRatioLimit ?: 2.0).toString()) }
    var peerPortText by remember(session) { mutableStateOf((session?.peerPort ?: 51413).toString()) }
    var randomPort by remember(session) { mutableStateOf(session?.peerPortRandomOnStart ?: false) }
    var portForwarding by remember(session) { mutableStateOf(session?.portForwardingEnabled ?: true) }
    var encryption by remember(session) { mutableStateOf(session?.encryption ?: "preferred") }
    var dhtEnabled by remember(session) { mutableStateOf(session?.dhtEnabled ?: true) }
    var pexEnabled by remember(session) { mutableStateOf(session?.pexEnabled ?: true) }
    var lpdEnabled by remember(session) { mutableStateOf(session?.lpdEnabled ?: false) }
    var utpEnabled by remember(session) { mutableStateOf(session?.utpEnabled ?: true) }
    var dlQueueEnabled by remember(session) { mutableStateOf(session?.downloadQueueEnabled ?: true) }
    var dlQueueSizeText by remember(session) { mutableStateOf((session?.downloadQueueSize ?: 5).toString()) }
    var ulQueueEnabled by remember(session) { mutableStateOf(session?.seedQueueEnabled ?: false) }
    var ulQueueSizeText by remember(session) { mutableStateOf((session?.seedQueueSize ?: 10).toString()) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { snackbarHostState.showSnackbar(it) }
    }

    fun saveDaemonOptions() {
        val args = buildJsonObject {
            put("incomplete-dir-enabled", JsonPrimitive(incompleteEnabled))
            if (incompleteDir.isNotBlank()) {
                put("incomplete-dir", JsonPrimitive(incompleteDir.trim()))
            }
            put("seedRatioLimited", JsonPrimitive(seedRatioLimited))
            put("seedRatioLimit", JsonPrimitive(seedRatioText.toDoubleOrNull() ?: 2.0))
            put("peer-port", JsonPrimitive((peerPortText.toIntOrNull() ?: 51413).coerceIn(1, 65535)))
            put("peer-port-random-on-start", JsonPrimitive(randomPort))
            put("port-forwarding-enabled", JsonPrimitive(portForwarding))
            put("encryption", JsonPrimitive(encryption))
            put("dht-enabled", JsonPrimitive(dhtEnabled))
            put("pex-enabled", JsonPrimitive(pexEnabled))
            put("lpd-enabled", JsonPrimitive(lpdEnabled))
            put("utp-enabled", JsonPrimitive(utpEnabled))
            put("download-queue-enabled", JsonPrimitive(dlQueueEnabled))
            put("download-queue-size", JsonPrimitive((dlQueueSizeText.toIntOrNull() ?: 5).coerceAtLeast(1)))
            put("seed-queue-enabled", JsonPrimitive(ulQueueEnabled))
            put("seed-queue-size", JsonPrimitive((ulQueueSizeText.toIntOrNull() ?: 10).coerceAtLeast(1)))
        }
        viewModel.updateSessionArguments(args, "高级选项已保存")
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
                title = { Text("高级选项") },
                actions = {
                    IconButton(
                        enabled = uiState.activeServer != null,
                        onClick = { saveDaemonOptions() }
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "保存")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("客户端默认行为", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    SwitchRow(
                        label = "添加种子后默认立即开始",
                        checked = prefs.startAddedTorrents,
                        onCheckedChange = { viewModel.setStartAddedTorrents(it) }
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("目录与做种规则", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    SwitchRow(
                        label = "启用未完成文件临时目录",
                        checked = incompleteEnabled,
                        onCheckedChange = { incompleteEnabled = it }
                    )
                    if (incompleteEnabled) {
                        OutlinedTextField(
                            value = incompleteDir,
                            onValueChange = { incompleteDir = it },
                            label = { Text("未完成文件目录") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    SwitchRow(
                        label = "到达默认分享率后停止做种",
                        checked = seedRatioLimited,
                        onCheckedChange = { seedRatioLimited = it }
                    )
                    if (seedRatioLimited) {
                        OutlinedTextField(
                            value = seedRatioText,
                            onValueChange = { seedRatioText = it },
                            label = { Text("默认停止分享率") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("网络、端口与加密", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = peerPortText,
                        onValueChange = { peerPortText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("传入 Peer 端口") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SwitchRow("启动时随机选择端口", randomPort) { randomPort = it }
                    SwitchRow("启用端口转发 (UPnP / NAT-PMP)", portForwarding) { portForwarding = it }
                    SwitchRow("启用 DHT 网络", dhtEnabled) { dhtEnabled = it }
                    SwitchRow("启用 PEX 节点交换", pexEnabled) { pexEnabled = it }
                    SwitchRow("启用 LPD 本地节点发现", lpdEnabled) { lpdEnabled = it }
                    SwitchRow("启用 uTP 协议", utpEnabled) { utpEnabled = it }

                    Text("协议加密模式", style = MaterialTheme.typography.labelLarge)
                    val encOptions = listOf(
                        "required" to "强制加密",
                        "preferred" to "优先加密",
                        "tolerated" to "允许明文"
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        encOptions.forEachIndexed { idx, (value, title) ->
                            SegmentedButton(
                                selected = encryption == value,
                                onClick = { encryption = value },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = encOptions.size)
                            ) {
                                Text(title)
                            }
                        }
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("队列限制", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    SwitchRow("限制最大同时下载数", dlQueueEnabled) { dlQueueEnabled = it }
                    if (dlQueueEnabled) {
                        OutlinedTextField(
                            value = dlQueueSizeText,
                            onValueChange = { dlQueueSizeText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("同时下载队列数量") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    SwitchRow("限制最大同时做种数", ulQueueEnabled) { ulQueueEnabled = it }
                    if (ulQueueEnabled) {
                        OutlinedTextField(
                            value = ulQueueSizeText,
                            onValueChange = { ulQueueSizeText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("同时做种队列数量") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Button(
                enabled = uiState.activeServer != null,
                onClick = { saveDaemonOptions() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("保存到 Transmission 服务器")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
