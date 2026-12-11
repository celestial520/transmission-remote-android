package com.transmission.remote.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.transmission.remote.core.util.Formatters
import com.transmission.remote.ui.MainUiState
import com.transmission.remote.ui.MainViewModel
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpeedLimitSettingsScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val session = uiState.sessionSettings

    var dlEnabled by remember(session) { mutableStateOf(session?.speedLimitDownEnabled ?: false) }
    var dlLimitText by remember(session) { mutableStateOf((session?.speedLimitDown ?: 1024L).toString()) }
    var ulEnabled by remember(session) { mutableStateOf(session?.speedLimitUpEnabled ?: false) }
    var ulLimitText by remember(session) { mutableStateOf((session?.speedLimitUp ?: 256L).toString()) }

    var altEnabled by remember(session) { mutableStateOf(session?.altSpeedEnabled ?: false) }
    var altDlText by remember(session) { mutableStateOf((session?.altSpeedDown ?: 50L).toString()) }
    var altUlText by remember(session) { mutableStateOf((session?.altSpeedUp ?: 50L).toString()) }

    var altTimeEnabled by remember(session) { mutableStateOf(session?.altSpeedTimeEnabled ?: false) }
    var beginHour by remember(session) { mutableStateOf(((session?.altSpeedTimeBegin ?: 540) / 60).toString()) }
    var beginMin by remember(session) { mutableStateOf(((session?.altSpeedTimeBegin ?: 540) % 60).toString()) }
    var endHour by remember(session) { mutableStateOf(((session?.altSpeedTimeEnd ?: 1020) / 60).toString()) }
    var endMin by remember(session) { mutableStateOf(((session?.altSpeedTimeEnd ?: 1020) % 60).toString()) }
    var dayMask by remember(session) { mutableIntStateOf(session?.altSpeedTimeDay ?: 127) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { snackbarHostState.showSnackbar(it) }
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
                title = { Text("限速设置") },
                actions = {
                    IconButton(
                        enabled = uiState.activeServer != null,
                        onClick = {
                            val beginTotal = ((beginHour.toIntOrNull() ?: 9).coerceIn(0, 23) * 60) +
                                (beginMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                            val endTotal = ((endHour.toIntOrNull() ?: 17).coerceIn(0, 23) * 60) +
                                (endMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                            val args = buildJsonObject {
                                put("speed-limit-down-enabled", JsonPrimitive(dlEnabled))
                                put("speed-limit-down", JsonPrimitive((dlLimitText.toLongOrNull() ?: 0L).coerceAtLeast(0)))
                                put("speed-limit-up-enabled", JsonPrimitive(ulEnabled))
                                put("speed-limit-up", JsonPrimitive((ulLimitText.toLongOrNull() ?: 0L).coerceAtLeast(0)))
                                put("alt-speed-enabled", JsonPrimitive(altEnabled))
                                put("alt-speed-down", JsonPrimitive((altDlText.toLongOrNull() ?: 50L).coerceAtLeast(0)))
                                put("alt-speed-up", JsonPrimitive((altUlText.toLongOrNull() ?: 50L).coerceAtLeast(0)))
                                put("alt-speed-time-enabled", JsonPrimitive(altTimeEnabled))
                                put("alt-speed-time-begin", JsonPrimitive(beginTotal))
                                put("alt-speed-time-end", JsonPrimitive(endTotal))
                                put("alt-speed-time-day", JsonPrimitive(dayMask))
                            }
                            viewModel.updateSessionArguments(args, "全局限速设置已保存")
                        }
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
                    Text("常规全局限速", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("限制最大下载速度")
                        Switch(checked = dlEnabled, onCheckedChange = { dlEnabled = it })
                    }
                    OutlinedTextField(
                        value = dlLimitText,
                        onValueChange = { dlLimitText = it.filter { ch -> ch.isDigit() } },
                        enabled = dlEnabled,
                        label = { Text("下载上限 (KB/s)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("限制最大上传速度")
                        Switch(checked = ulEnabled, onCheckedChange = { ulEnabled = it })
                    }
                    OutlinedTextField(
                        value = ulLimitText,
                        onValueChange = { ulLimitText = it.filter { ch -> ch.isDigit() } },
                        enabled = ulEnabled,
                        label = { Text("上传上限 (KB/s)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("备用限速（龟速模式）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("一键切换为较小的带宽占用", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = altEnabled, onCheckedChange = { altEnabled = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = altDlText,
                            onValueChange = { altDlText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("备用下载 (KB/s)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = altUlText,
                            onValueChange = { altUlText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("备用上传 (KB/s)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("按计划自动启用备用限速")
                        Switch(checked = altTimeEnabled, onCheckedChange = { altTimeEnabled = it })
                    }

                    if (altTimeEnabled) {
                        Text(
                            text = "生效时段：${Formatters.formatMinutesOfDay(((beginHour.toIntOrNull() ?: 9) * 60) + (beginMin.toIntOrNull() ?: 0))} - ${Formatters.formatMinutesOfDay(((endHour.toIntOrNull() ?: 17) * 60) + (endMin.toIntOrNull() ?: 0))}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = beginHour,
                                onValueChange = { beginHour = it.filter { c -> c.isDigit() }.take(2) },
                                label = { Text("开始时") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = beginMin,
                                onValueChange = { beginMin = it.filter { c -> c.isDigit() }.take(2) },
                                label = { Text("开始分") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endHour,
                                onValueChange = { endHour = it.filter { c -> c.isDigit() }.take(2) },
                                label = { Text("结束时") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endMin,
                                onValueChange = { endMin = it.filter { c -> c.isDigit() }.take(2) },
                                label = { Text("结束分") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val days = listOf(
                            1 to "周日",
                            2 to "周一",
                            4 to "周二",
                            8 to "周三",
                            16 to "周四",
                            32 to "周五",
                            64 to "周六"
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            days.forEach { (bit, label) ->
                                val selected = (dayMask and bit) != 0
                                FilterChip(
                                    selected = selected,
                                    onClick = { dayMask = dayMask xor bit },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            Button(
                enabled = uiState.activeServer != null,
                onClick = {
                    val beginTotal = ((beginHour.toIntOrNull() ?: 9).coerceIn(0, 23) * 60) +
                        (beginMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val endTotal = ((endHour.toIntOrNull() ?: 17).coerceIn(0, 23) * 60) +
                        (endMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val args = buildJsonObject {
                        put("speed-limit-down-enabled", JsonPrimitive(dlEnabled))
                        put("speed-limit-down", JsonPrimitive((dlLimitText.toLongOrNull() ?: 0L).coerceAtLeast(0)))
                        put("speed-limit-up-enabled", JsonPrimitive(ulEnabled))
                        put("speed-limit-up", JsonPrimitive((ulLimitText.toLongOrNull() ?: 0L).coerceAtLeast(0)))
                        put("alt-speed-enabled", JsonPrimitive(altEnabled))
                        put("alt-speed-down", JsonPrimitive((altDlText.toLongOrNull() ?: 50L).coerceAtLeast(0)))
                        put("alt-speed-up", JsonPrimitive((altUlText.toLongOrNull() ?: 50L).coerceAtLeast(0)))
                        put("alt-speed-time-enabled", JsonPrimitive(altTimeEnabled))
                        put("alt-speed-time-begin", JsonPrimitive(beginTotal))
                        put("alt-speed-time-end", JsonPrimitive(endTotal))
                        put("alt-speed-time-day", JsonPrimitive(dayMask))
                    }
                    viewModel.updateSessionArguments(args, "全局限速设置已保存")
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("保存限速设置")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
