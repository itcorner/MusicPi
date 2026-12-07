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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The saved Pi once it has been read; [server] is null when none was saved yet. */
private class Saved(val server: Server?)

/** Chooses between the two screens: the rooms, and the settings to connect to the Pi. */
@Composable
fun App(settings: AppSettings, discovery: Flow<List<FoundServer>>, offerTestServer: Boolean) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            val saved by remember(settings) { settings.server.map { Saved(it) } }
                .collectAsStateWithLifecycle(null)
            var settingsOpen by rememberSaveable { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            // Reading the file takes a moment; showing nothing avoids a flash of the wrong screen.
            val server = (saved ?: return@Surface).server
            if (server == null || settingsOpen) {
                val close = { settingsOpen = false }
                NavigationBackHandler(
                    state = rememberNavigationEventState(NavigationEventInfo.None),
                    isBackEnabled = server != null,
                    onBackCompleted = close,
                )
                // Searches only while this screen is in front, and again after the user allowed access to the network.
                val found by discovery.collectAsStateWithLifecycle(emptyList(), minActiveState = Lifecycle.State.RESUMED)
                SettingsScreen(
                    current = server,
                    found = found,
                    offerTestServer = offerTestServer,
                    connect = { url -> connect(url, saved = server) },
                    onSave = { newServer ->
                        scope.launch {
                            settings.setServer(newServer)
                            settingsOpen = false
                        }
                    },
                    onBack = if (server == null) null else close,
                )
            } else {
                ConnectedRooms(server, onOpenSettings = { settingsOpen = true })
            }
        }
    }
}

@Composable
private fun ConnectedRooms(server: Server, onOpenSettings: () -> Unit) {
    // The key gives every Pi its own view model, so rooms of another one never show up.
    val viewModel = viewModel(key = "${server.url} ${server.ca?.fingerprint}") { RoomsViewModel(RoomsApi(server)) }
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
