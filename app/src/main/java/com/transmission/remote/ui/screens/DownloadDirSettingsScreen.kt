package com.transmission.remote.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.transmission.remote.core.util.Formatters
import com.transmission.remote.ui.MainUiState
import com.transmission.remote.ui.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadDirSettingsScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val serverDefaultDir = uiState.sessionSettings?.downloadDir.orEmpty()
    var defaultDirInput by remember(serverDefaultDir) { mutableStateOf(serverDefaultDir) }
    var newPresetInput by remember { mutableStateOf("") }
    val freeSpaceCache = remember { mutableStateMapOf<String, Long>() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(uiState.preferences.savedDirectories, serverDefaultDir) {
        val dirs = (listOf(serverDefaultDir) + uiState.preferences.savedDirectories)
            .filter { it.isNotBlank() }
            .distinct()
        dirs.forEach { dir ->
            if (dir !in freeSpaceCache) {
                freeSpaceCache[dir] = viewModel.fetchFreeSpace(dir)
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
                title = { Text("默认保存目录选择") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Transmission 服务器当前默认目录",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = defaultDirInput,
                            onValueChange = { defaultDirInput = it },
                            label = { Text("默认保存路径") },
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                            supportingText = {
                                val space = freeSpaceCache[defaultDirInput] ?: uiState.freeSpaceBytes
                                if (space >= 0) {
                                    Text("可用空间: ${Formatters.formatFreeSpaceGb(space)}")
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                enabled = uiState.activeServer != null && defaultDirInput.isNotBlank(),
                                onClick = {
                                    viewModel.setDefaultDownloadDirectory(defaultDirInput)
                                    scope.launch {
                                        freeSpaceCache[defaultDirInput.trim()] = viewModel.fetchFreeSpace(defaultDirInput.trim())
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("应用为服务端默认目录")
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "常用保存目录（添加种子时可直接下拉选择）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newPresetInput,
                            onValueChange = { newPresetInput = it },
                            label = { Text("添加常用目录路径") },
                            placeholder = { Text("/volume1/media/movies") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            enabled = newPresetInput.isNotBlank(),
                            onClick = {
                                val dir = newPresetInput.trim()
                                viewModel.addPresetDirectory(dir)
                                newPresetInput = ""
                                scope.launch {
                                    freeSpaceCache[dir] = viewModel.fetchFreeSpace(dir)
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("添加")
                        }
                    }
                }
            }

            items(uiState.preferences.savedDirectories.distinct(), key = { it }) { dir ->
                val isCurrentDefault = dir == serverDefaultDir
                val space = freeSpaceCache[dir] ?: -1L
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isCurrentDefault) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = if (isCurrentDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dir,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrentDefault) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(
                                text = if (space >= 0) "可用空间: ${Formatters.formatFreeSpaceGb(space)}" else "正在获取空间或路径未挂载",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isCurrentDefault) {
                            FilledTonalButton(
                                enabled = uiState.activeServer != null,
                                onClick = {
                                    defaultDirInput = dir
                                    viewModel.setDefaultDownloadDirectory(dir)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("设为默认")
                            }
                        }
                        IconButton(onClick = { viewModel.removePresetDirectory(dir) }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "删除常用目录",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
