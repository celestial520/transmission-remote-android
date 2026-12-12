package com.transmission.remote.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.transmission.remote.BuildConfig
import com.transmission.remote.core.network.ApkDownloadEvent
import com.transmission.remote.core.network.ApkDownloader
import com.transmission.remote.core.network.ReleaseUpdateInfo
import com.transmission.remote.core.network.UpdateChecker
import com.transmission.remote.core.util.Formatters
import com.transmission.remote.ui.theme.AppMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

private sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class Success(val info: ReleaseUpdateInfo) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

private sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val fraction: Float
    ) : ApkDownloadState

    data class Downloaded(val file: File, val needsPermission: Boolean) : ApkDownloadState
    data class Error(val message: String) : ApkDownloadState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var checkState by remember { mutableStateOf<UpdateCheckState>(UpdateCheckState.Idle) }
    var downloadState by remember { mutableStateOf<ApkDownloadState>(ApkDownloadState.Idle) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose { downloadJob?.cancel() }
    }

    fun openExternalUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("未找到可打开链接的应用") }
        }
    }

    fun launchInstaller(file: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        }.onFailure { err ->
            scope.launch {
                snackbarHostState.showSnackbar("无法调起系统安装器: ${err.message}")
            }
        }.getOrDefault(false)
    }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val current = downloadState as? ApkDownloadState.Downloaded ?: return@rememberLauncherForActivityResult
        if (canInstallPackages(context)) {
            downloadState = current.copy(needsPermission = false)
            launchInstaller(current.file)
        } else {
            scope.launch { snackbarHostState.showSnackbar("未授予「安装未知应用」权限，请开启后重试") }
        }
    }

    fun triggerInstallOrAskPermission(file: File) {
        if (canInstallPackages(context)) {
            downloadState = ApkDownloadState.Downloaded(file, needsPermission = false)
            launchInstaller(file)
        } else {
            downloadState = ApkDownloadState.Downloaded(file, needsPermission = true)
        }
    }

    fun startInAppDownload(info: ReleaseUpdateInfo) {
        val url = info.apkDownloadUrl ?: return
        downloadJob?.cancel()
        val updatesDir = File(context.cacheDir, "updates")
        val targetName = "Transmission-${info.tagName}.apk"
        downloadJob = scope.launch {
            ApkDownloader.download(
                url = url,
                targetDir = updatesDir,
                fileName = targetName,
                expectedSizeBytes = info.apkSizeBytes
            ).collect { event ->
                when (event) {
                    is ApkDownloadEvent.Progress -> {
                        downloadState = ApkDownloadState.Downloading(
                            downloadedBytes = event.downloadedBytes,
                            totalBytes = event.totalBytes,
                            fraction = event.fraction
                        )
                    }
                    is ApkDownloadEvent.Completed -> {
                        triggerInstallOrAskPermission(event.file)
                    }
                    is ApkDownloadEvent.Failed -> {
                        downloadState = ApkDownloadState.Error(event.message)
                    }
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
                title = { Text("关于") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // App Hero Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    W01AppBadge()

                    Text(
                        text = "Transmission",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "版本 v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    Text(
                        text = "Material 3 开源 Transmission 远程管理客户端",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Manual Check for Updates Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "版本更新",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Button(
                            enabled = checkState !is UpdateCheckState.Checking &&
                                downloadState !is ApkDownloadState.Downloading,
                            onClick = {
                                checkState = UpdateCheckState.Checking
                                downloadState = ApkDownloadState.Idle
                                scope.launch {
                                    val result = UpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                                    checkState = result.fold(
                                        onSuccess = { UpdateCheckState.Success(it) },
                                        onFailure = {
                                            UpdateCheckState.Error(it.message ?: "网络请求失败")
                                        }
                                    )
                                }
                            }
                        ) {
                            if (checkState is UpdateCheckState.Checking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("检查中...")
                            } else {
                                Text("检查更新")
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = checkState,
                        label = "updateCheckState"
                    ) { state ->
                        when (state) {
                            UpdateCheckState.Idle -> {
                                Text(
                                    text = "仅支持手动检查，点击右上角「检查更新」从 GitHub Releases 获取最新版本信息。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            UpdateCheckState.Checking -> {
                                Text(
                                    text = "正在连接 GitHub 查询最新 Release...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            is UpdateCheckState.Error -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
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
                                            text = "检查失败：${state.message}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                            is UpdateCheckState.Success -> {
                                val info = state.info
                                if (!info.hasUpdate) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "当前已是最新版本（v${BuildConfig.VERSION_NAME}，GitHub 最新：${info.tagName}）",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "发现新版本：${info.tagName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            if (info.apkSizeBytes > 0) {
                                                Text(
                                                    text = "安装包大小：${Formatters.formatBytes(info.apkSizeBytes)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                            if (info.releaseNotes.isNotBlank()) {
                                                Text(
                                                    text = info.releaseNotes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }

                                            // In-app download progress / install area
                                            AnimatedVisibility(visible = downloadState !is ApkDownloadState.Idle) {
                                                DownloadProgressSection(
                                                    downloadState = downloadState,
                                                    onCancel = {
                                                        downloadJob?.cancel()
                                                        downloadState = ApkDownloadState.Idle
                                                    },
                                                    onInstall = { file -> triggerInstallOrAskPermission(file) },
                                                    onRequestPermission = {
                                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                            val intent = Intent(
                                                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                                Uri.parse("package:${context.packageName}")
                                                            )
                                                            installPermissionLauncher.launch(intent)
                                                        }
                                                    }
                                                )
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (info.apkDownloadUrl != null &&
                                                    downloadState !is ApkDownloadState.Downloading
                                                ) {
                                                    Button(
                                                        onClick = { startInAppDownload(info) },
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.Download,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            if (downloadState is ApkDownloadState.Downloaded) {
                                                                "重新下载"
                                                            } else {
                                                                "应用内下载"
                                                            }
                                                        )
                                                    }
                                                }
                                                OutlinedButton(
                                                    onClick = { openExternalUrl(info.htmlUrl) },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Rounded.OpenInNew,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("浏览器打开")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Open Source Info Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ListItem(
                        leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
                        headlineContent = { Text("GitHub 开源仓库") },
                        supportingContent = { Text(UpdateChecker.REPO_URL) },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                        },
                        modifier = Modifier.clickable { openExternalUrl(UpdateChecker.REPO_URL) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ListItem(
                        leadingContent = { Icon(Icons.Rounded.Gavel, contentDescription = null) },
                        headlineContent = { Text("开源协议") },
                        supportingContent = { Text("MIT License") }
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadProgressSection(
    downloadState: ApkDownloadState,
    onCancel: () -> Unit,
    onInstall: (File) -> Unit,
    onRequestPermission: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (downloadState) {
                ApkDownloadState.Idle -> Unit
                is ApkDownloadState.Downloading -> {
                    val hasTotal = downloadState.totalBytes > 0 && downloadState.fraction >= 0f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (hasTotal) {
                                "正在下载安装包 (${Formatters.formatPercent(downloadState.fraction.toDouble())})"
                            } else {
                                "正在下载安装包..."
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = onCancel) {
                            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("取消")
                        }
                    }

                    if (hasTotal) {
                        val animated by animateFloatAsState(
                            targetValue = downloadState.fraction.coerceIn(0f, 1f),
                            animationSpec = AppMotion.standardSpring(),
                            label = "apkDownloadProgress"
                        )
                        LinearProgressIndicator(
                            progress = { animated },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            text = "${Formatters.formatBytes(downloadState.downloadedBytes)} / ${Formatters.formatBytes(downloadState.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            text = "已下载 ${Formatters.formatBytes(downloadState.downloadedBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is ApkDownloadState.Downloaded -> {
                    Text(
                        text = if (downloadState.needsPermission) {
                            "下载完成！安装前请先开启「允许安装未知应用」权限。"
                        } else {
                            "安装包下载完成（${Formatters.formatBytes(downloadState.file.length())}）"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    if (downloadState.needsPermission) {
                        Button(
                            onClick = onRequestPermission,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.InstallMobile, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("前往授权并安装")
                        }
                    } else {
                        Button(
                            onClick = { onInstall(downloadState.file) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.InstallMobile, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("立即安装")
                        }
                    }
                }
                is ApkDownloadState.Error -> {
                    Text(
                        text = "下载出错：${downloadState.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

private fun canInstallPackages(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.packageManager.canRequestPackageInstalls()
    } else {
        true
    }
}

@Composable
private fun W01AppBadge() {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFFFAFBFD),
        shadowElevation = 3.dp,
        modifier = Modifier.size(76.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(54.dp)) {
                val w = size.width
                val h = size.height
                val slate = Color(0xFF26303C)
                val red = Color(0xFFEB342E)
                val strokeW = w * 0.12f

                drawLine(
                    color = slate,
                    start = Offset(w * 0.5f, h * 0.25f),
                    end = Offset(w * 0.5f, h * 0.78f),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
                val chevron = Path().apply {
                    moveTo(w * 0.27f, h * 0.57f)
                    lineTo(w * 0.5f, h * 0.80f)
                    lineTo(w * 0.73f, h * 0.57f)
                }
                drawPath(
                    path = chevron,
                    color = slate,
                    style = Stroke(
                        width = strokeW,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                drawLine(
                    color = red,
                    start = Offset(w * 0.23f, h * 0.22f),
                    end = Offset(w * 0.77f, h * 0.22f),
                    strokeWidth = w * 0.13f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
