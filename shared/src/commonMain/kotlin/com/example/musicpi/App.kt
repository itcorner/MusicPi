package com.example.musicpi

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The saved address once it has been read; [url] is null when none was saved yet. */
private class SavedServer(val url: String?)

/** Chooses between the two screens: the rooms, and the settings to connect to the Pi. */
@Composable
fun App(settings: AppSettings, offerTestServer: Boolean) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            val savedServer by remember(settings) { settings.serverUrl.map { SavedServer(it) } }
                .collectAsStateWithLifecycle(null)
            var settingsOpen by rememberSaveable { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            // Reading the file takes a moment; showing nothing avoids a flash of the wrong screen.
            val server = savedServer ?: return@Surface
            val url = server.url
            if (url == null || settingsOpen) {
                val close = { settingsOpen = false }
                NavigationBackHandler(
                    state = rememberNavigationEventState(NavigationEventInfo.None),
                    isBackEnabled = url != null,
                    onBackCompleted = close,
                )
                SettingsScreen(
                    currentUrl = url,
                    offerTestServer = offerTestServer,
                    checkServer = ::serverAnswers,
                    onSave = { newUrl ->
                        scope.launch {
                            settings.setServerUrl(newUrl)
                            settingsOpen = false
                        }
                    },
                    onBack = if (url == null) null else close,
                )
            } else {
                ConnectedRooms(url, onOpenSettings = { settingsOpen = true })
            }
        }
    }
}

@Composable
private fun ConnectedRooms(serverUrl: String, onOpenSettings: () -> Unit) {
    // The key gives every address its own view model, so rooms of another Pi never show up.
    val viewModel = viewModel(key = serverUrl) { RoomsViewModel(RoomsApi(serverUrl)) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Connected while the rooms are visible, disconnected in the settings and in the background.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.followServer() }
    }

    RoomsScreen(
        state = state,
        onPowerChange = viewModel::setPower,
        onSourceChange = viewModel::setSource,
        onVolumeChange = viewModel::setVolume,
        onOpenSettings = onOpenSettings,
    )
}
