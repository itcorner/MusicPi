package com.example.musicpi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** The settings once they have been read; [server] is null when none was saved yet. */
private class Saved(val server: Server?, val appLock: Boolean, val theme: ThemeChoice, val roomOrder: List<String>)

/** Chooses between the two screens: the rooms, and the settings to connect to the Pi. */
@Composable
fun App(
    settings: AppSettings,
    discovery: Flow<List<FoundServer>>,
    deviceLock: DeviceLock,
    offerTestServer: Boolean,
) {
    // Read before the theme, because the theme depends on it.
    val saved by remember(settings) { combine(settings.server, settings.appLock, settings.theme, settings.roomOrder, ::Saved) }
        .collectAsStateWithLifecycle(null)
    MusicPiTheme(saved?.theme ?: ThemeChoice.System) {
        // Transparent, so that the gradient behind it shows through. The text colour has to be given then: Compose
        // cannot pick one that fits a transparent background.
        Surface(
            modifier = Modifier.fillMaxSize().background(LocalGradients.current.background),
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            var settingsOpen by rememberSaveable { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            val appLock = viewModel { AppLock() }
            LifecycleEventEffect(Lifecycle.Event.ON_STOP) { appLock.onBackground() }
            LifecycleEventEffect(Lifecycle.Event.ON_START) { appLock.onForeground() }
            // Read again whenever the app comes back: the screen lock may have been removed meanwhile.
            val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
            val lockAvailable = remember(lifecycleState) { deviceLock.isAvailable() }

            // Reading the file takes a moment; showing nothing avoids a flash of the wrong screen.
            val current = saved ?: return@Surface
            // Without a screen lock there is nothing to unlock with, so the app would stay closed for good.
            val locked = current.appLock && lockAvailable && !appLock.unlocked
            Box {
                // While locked the app stays visible behind the lock, so it is clear what unlocking leads to, but it
                // cannot be read, reached by screen readers or touched. Unlocking keeps it as it is: nothing reloads.
                Box(if (locked) Modifier.blur(8.dp).ignoreTouches().clearAndSetSemantics {} else Modifier) {
                    val server = current.server
                    if (server == null || settingsOpen) {
                        val close = { settingsOpen = false }
                        NavigationBackHandler(
                            state = rememberNavigationEventState(NavigationEventInfo.None),
                            isBackEnabled = server != null && !locked,
                            onBackCompleted = close,
                        )
                        // Searches only while this screen is in front, and again after the user allowed access to
                        // the network.
                        val found by discovery.collectAsStateWithLifecycle(
                            emptyList(),
                            minActiveState = Lifecycle.State.RESUMED,
                        )
                        SettingsScreen(
                            current = server,
                            found = found,
                            offerTestServer = offerTestServer,
                            appLock = current.appLock,
                            appLockAvailable = lockAvailable,
                            theme = current.theme,
                            onThemeChange = { theme -> scope.launch { settings.setTheme(theme) } },
                            onAppLockChange = { on ->
                                scope.launch {
                                    // Asks first, so that tapping around cannot turn it off. Turning it off without a screen
                                    // lock needs no question: the app is not locked then anyway.
                                    val confirmed = (!on && !lockAvailable) ||
                                        deviceLock.confirm(if (on) "Turn on the app lock" else "Turn off the app lock")
                                    if (confirmed) {
                                        if (on) appLock.unlock()
                                        settings.setAppLock(on)
                                    }
                                }
                            },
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
                        ConnectedRooms(
                            server = server,
                            roomOrder = current.roomOrder,
                            onRoomOrderChange = { keys -> scope.launch { settings.setRoomOrder(keys) } },
                            onOpenSettings = { settingsOpen = true },
                        )
                    }
                }
                if (locked) {
                    LockedScreen(unlock = { if (deviceLock.confirm("Unlock MusicPi")) appLock.unlock() })
                }
            }
        }
    }
}

@Composable
private fun ConnectedRooms(
    server: Server,
    roomOrder: List<String>,
    onRoomOrderChange: (List<String>) -> Unit,
    onOpenSettings: () -> Unit,
) {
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
        order = roomOrder,
        onOrderChange = onRoomOrderChange,
        onPowerChange = viewModel::setPower,
        onSourceChange = viewModel::setSource,
        onVolumeChange = viewModel::setVolume,
        onOpenSettings = onOpenSettings,
    )
}

/** Swallows every touch before the content below sees it, so nothing behind the lock reacts. */
private fun Modifier.ignoreTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            // The initial pass reaches this box before its content; consumed touches are ignored by buttons and sliders.
            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}
