package com.transmission.remote

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.transmission.remote.ui.MainViewModel
import com.transmission.remote.ui.navigation.TransmissionNavHost
import com.transmission.remote.ui.theme.TransmissionRemoteTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TransmissionRemoteTheme(
                themeMode = uiState.preferences.themeMode,
                useDynamicColor = uiState.preferences.useDynamicColor,
                colorPalette = uiState.preferences.colorPalette
            ) {
                TransmissionNavHost(viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForegroundChanged(true)
    }

    override fun onStop() {
        super.onStop()
        viewModel.onForegroundChanged(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.dataString ?: return
        if (data.startsWith("magnet:", ignoreCase = true)) {
            viewModel.setPendingMagnetUri(data)
        }
    }
}
