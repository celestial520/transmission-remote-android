package com.transmission.remote.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.transmission.remote.ui.MainViewModel
import com.transmission.remote.ui.screens.AboutScreen
import com.transmission.remote.ui.screens.AdvancedSettingsScreen
import com.transmission.remote.ui.screens.DownloadDirSettingsScreen
import com.transmission.remote.ui.screens.LabelsScreen
import com.transmission.remote.ui.screens.LogsScreen
import com.transmission.remote.ui.screens.MainScreen
import com.transmission.remote.ui.screens.ServersScreen
import com.transmission.remote.ui.screens.SettingsScreen
import com.transmission.remote.ui.screens.SpeedLimitSettingsScreen
import com.transmission.remote.ui.screens.TorrentDetailScreen
import com.transmission.remote.ui.theme.AppMotion

object Routes {
    const val MAIN = "main"
    const val DETAIL = "detail/{torrentId}"
    const val SETTINGS = "settings"
    const val SERVERS = "servers"
    const val SPEED = "speed"
    const val DIRECTORY = "directory"
    const val ADVANCED = "advanced"
    const val LABELS = "labels"
    const val LOGS = "logs"
    const val ABOUT = "about"

    fun detail(torrentId: Long) = "detail/$torrentId"
}

@Composable
fun TransmissionNavHost(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = Routes.MAIN,
        enterTransition = AppMotion.navEnter,
        exitTransition = AppMotion.navExit,
        popEnterTransition = AppMotion.navPopEnter,
        popExitTransition = AppMotion.navPopExit
    ) {
        composable(Routes.MAIN) {
            MainScreen(
                uiState = uiState,
                viewModel = viewModel,
                onOpenTorrentDetail = { id -> navController.navigate(Routes.detail(id)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenServers = { navController.navigate(Routes.SERVERS) },
                onOpenSpeedSettings = { navController.navigate(Routes.SPEED) },
                onOpenDirectorySettings = { navController.navigate(Routes.DIRECTORY) },
                onOpenLabels = { navController.navigate(Routes.LABELS) },
                onOpenLogs = { navController.navigate(Routes.LOGS) }
            )
        }

        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("torrentId") { type = NavType.LongType })
        ) { entry ->
            val torrentId = entry.arguments?.getLong("torrentId") ?: return@composable
            TorrentDetailScreen(
                torrentId = torrentId,
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                uiState = uiState,
                viewModel = viewModel,
                onOpenServers = { navController.navigate(Routes.SERVERS) },
                onOpenDirectorySettings = { navController.navigate(Routes.DIRECTORY) },
                onOpenSpeedSettings = { navController.navigate(Routes.SPEED) },
                onOpenAdvancedSettings = { navController.navigate(Routes.ADVANCED) },
                onOpenLogs = { navController.navigate(Routes.LOGS) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SERVERS) {
            ServersScreen(
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SPEED) {
            SpeedLimitSettingsScreen(
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.DIRECTORY) {
            DownloadDirSettingsScreen(
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.ADVANCED) {
            AdvancedSettingsScreen(
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.LABELS) {
            LabelsScreen(
                allTorrents = uiState.allTorrents,
                labelSummaries = uiState.labelSummaries,
                unlabeledCount = uiState.unlabeledCount,
                onSelectLabelAndFilter = { label ->
                    viewModel.setLabelFilterExplicit(label)
                    navController.popBackStack(Routes.MAIN, inclusive = false)
                },
                onOpenTorrentDetail = { torrentId ->
                    navController.navigate(Routes.detail(torrentId))
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.LOGS) {
            LogsScreen(
                logs = logs,
                onExportText = { viewModel.logRepo.exportAsText() },
                onClearLogs = { viewModel.logRepo.clear() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.ABOUT) {
            AboutScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
