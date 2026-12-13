package com.example.musicpi

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.lock_off_prompt
import musicpi.shared.generated.resources.lock_on_prompt
import musicpi.shared.generated.resources.nav_radio
import musicpi.shared.generated.resources.nav_rooms
import musicpi.shared.generated.resources.not_now
import musicpi.shared.generated.resources.reinstalled_text
import musicpi.shared.generated.resources.reinstalled_title
import musicpi.shared.generated.resources.tab_radio
import musicpi.shared.generated.resources.tab_rooms
import musicpi.shared.generated.resources.trust_new
import musicpi.shared.generated.resources.unlock_prompt
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The settings once they have been read; [server] is null when none was saved yet. */
private class Saved(val server: Server?, val appLock: Boolean, val theme: ThemeChoice, val roomOrder: List<String>)

/** Chooses between the two screens: the rooms, and the settings to connect to the Pi. */
@Composable
fun App(
    settings: AppSettings,
    discovery: Flow<List<FoundServer>>,
    deviceLock: DeviceLock,
    offerTestServer: Boolean,
    /** Tells when the phone's network changes, so a lost connection to the Pi is noticed at once. */
    networkChanges: Flow<Unit> = emptyFlow(),
    /** Asks for access to the local network where the platform requires it; does nothing once it is allowed. */
    askLocalNetwork: () -> Unit = {},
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
            // About and the licenses, below the settings.
            var settingsPage by rememberSaveable { mutableStateOf(SettingsPage.Main) }
            // Rooms or Radio. Kept here, outside the tabs, so that closing the settings returns to the tab they were
            // opened from; it also survives turning the phone.
            var tab by rememberSaveable { mutableStateOf(Tab.Rooms) }
            // Trying the app with a made-up Pi (see DemoPi). Not saved: the next start begins at the welcome again.
            var demo by rememberSaveable { mutableStateOf(false) }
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
                    // Only until a real Pi is chosen.
                    val inDemo = demo && server == null
                    val demoSession = viewModel { DemoSession() }
                    // Back to the welcome, from Settings or from the demo's explanation; the next demo starts as new.
                    val leaveDemo = {
                        demoSession.leave()
                        demo = false
                        tab = Tab.Rooms
                        settingsOpen = false
                        settingsPage = SettingsPage.Main
                    }
                    // Read again whenever the settings open, so they show what the Pi says now.
                    val piSoftware = rememberPiSoftware(server, reload = settingsOpen)
                    val updateNotices by settings.updateNotices.collectAsStateWithLifecycle(false)
                    val seenUpdate by settings.seenUpdate.collectAsStateWithLifecycle(null)
                    val unseenUpdate = piSoftware?.update?.key?.takeIf { it != seenUpdate }
                    // Seen once the settings show it; the dot comes back only for the next version.
                    if (settingsOpen && settingsPage == SettingsPage.Main && unseenUpdate != null) {
                        LaunchedEffect(unseenUpdate) { settings.setSeenUpdate(unseenUpdate) }
                    }
                    // Once per start, when there is a Pi to reach; at the first start only when the user goes to find it.
                    var askedForNetwork by rememberSaveable { mutableStateOf(false) }
                    if (server != null && !askedForNetwork) {
                        LaunchedEffect(Unit) {
                            askedForNetwork = true
                            askLocalNetwork()
                        }
                    }
                    if (server == null && !inDemo && !settingsOpen) {
                        // The first start: what the app does and how the setup goes, before the settings.
                        WelcomeScreen(
                            onStart = {
                                if (!askedForNetwork) {
                                    askedForNetwork = true
                                    askLocalNetwork()
                                }
                                settingsOpen = true
                            },
                            onDemo = { demo = true },
                        )
                    } else if ((server == null && !inDemo) || settingsOpen) {
                        // Back leads to the rooms, or during the first setup to the welcome screen; from About and the
                        // licenses one page up.
                        val close = { settingsOpen = false; settingsPage = SettingsPage.Main }
                        val up = { settingsPage = settingsPage.back }
                        NavigationBackHandler(
                            state = rememberNavigationEventState(NavigationEventInfo.None),
                            isBackEnabled = !locked,
                            onBackCompleted = { if (settingsPage == SettingsPage.Main) close() else up() },
                        )
                        // Searches only while this screen is in front, and again after the user allowed access to
                        // the network. Not in the demo, which has no way to another Pi but leaving it.
                        val found by remember(inDemo) { if (inDemo) emptyFlow() else discovery }.collectAsStateWithLifecycle(
                            emptyList(),
                            minActiveState = Lifecycle.State.RESUMED,
                        )
                        when (settingsPage) {
                        SettingsPage.About -> AboutScreen(onBack = up, onOpenLicenses = { settingsPage = SettingsPage.Licenses })
                        SettingsPage.Licenses -> LicensesScreen(onBack = up)
                        SettingsPage.Main -> SettingsScreen(
                            current = server,
                            demo = inDemo,
                            onLeaveDemo = leaveDemo,
                            piSoftware = piSoftware,
                            found = found,
                            offerTestServer = offerTestServer,
                            appLock = current.appLock,
                            appLockAvailable = lockAvailable,
                            updateNotices = updateNotices,
                            onUpdateNoticesChange = { on -> scope.launch { settings.setUpdateNotices(on) } },
                            theme = current.theme,
                            onThemeChange = { theme -> scope.launch { settings.setTheme(theme) } },
                            onAppLockChange = { on ->
                                scope.launch {
                                    // Asks first, so that tapping around cannot turn it off. Turning it off without a screen
                                    // lock needs no question: the app is not locked then anyway.
                                    val confirmed = (!on && !lockAvailable) ||
                                        deviceLock.confirm(getString(if (on) Res.string.lock_on_prompt else Res.string.lock_off_prompt))
                                    if (confirmed) {
                                        if (on) appLock.unlock()
                                        settings.setAppLock(on)
                                    }
                                }
                            },
                            connect = { url -> connect(url, saved = server) },
                            onSave = { newServer ->
                                scope.launch {
                                    // The same Pi (same confirmed CA) keeps the other addresses it is known at.
                                    val samePi = server?.ca != null && newServer.ca == server.ca
                                    settings.setServer(if (samePi) newServer.withAddresses(server.allUrls) else newServer)
                                    settingsOpen = false
                                    demo = false
                                }
                            },
                            onBack = close,
                            onOpenAbout = { settingsPage = SettingsPage.About },
                        )
                        }
                    } else if (server == null) {
                        // The demo: the same screens, with the made-up Pi instead of a real one. Its room order is
                        // kept only in memory, so it never mixes with the order of the real rooms.
                        val session = demoSession
                        val demoPi = session.pi(demoRoomNames())
                        var demoOrder by rememberSaveable { mutableStateOf(emptyList<String>()) }
                        CompositionLocalProvider(LocalDemo provides DemoControls(leave = leaveDemo)) {
                            ConnectedRooms(
                                server = session.server,
                                openApi = { demoPi },
                                discovery = emptyFlow(),
                                networkChanges = emptyFlow(),
                                onServerChange = {},
                                roomOrder = demoOrder,
                                onRoomOrderChange = { demoOrder = it },
                                tab = tab,
                                onTabChange = { tab = it },
                                onOpenSettings = { settingsOpen = true },
                                updateDot = false,
                            )
                        }
                    } else {
                        ConnectedRooms(
                            server = server,
                            openApi = { RoomsApi(server) },
                            discovery = discovery,
                            networkChanges = networkChanges,
                            onServerChange = { changed -> scope.launch { settings.setServer(changed) } },
                            roomOrder = current.roomOrder,
                            onRoomOrderChange = { keys -> scope.launch { settings.setRoomOrder(keys) } },
                            tab = tab,
                            onTabChange = { tab = it },
                            onOpenSettings = { settingsOpen = true },
                            updateDot = updateNotices && unseenUpdate != null,
                        )
                    }
                }
                if (locked) {
                    LockedScreen(unlock = { if (deviceLock.confirm(getString(Res.string.unlock_prompt))) appLock.unlock() })
                }
            }
        }
    }
}

@Composable
private fun ConnectedRooms(
    server: Server,
    /** Makes the connection the screens use: to [server], or to the made-up Pi of the demo. */
    openApi: () -> PiApi,
    discovery: Flow<List<FoundServer>>,
    networkChanges: Flow<Unit>,
    onServerChange: (Server) -> Unit,
    roomOrder: List<String>,
    onRoomOrderChange: (List<String>) -> Unit,
    tab: Tab,
    onTabChange: (Tab) -> Unit,
    onOpenSettings: () -> Unit,
    updateDot: Boolean,
) {
    // The key gives every Pi its own view model, so rooms of another one never show up.
    val viewModel = viewModel(key = "${server.url} ${server.ca?.fingerprint}") { RoomsViewModel(openApi(), networkChanges) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Connected while the rooms are visible, disconnected in the settings and in the background.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.followServer() }
    }

    // The Pi tells which installation it is; remembered, it finds the Pi again at another address.
    val answeredId = state.rooms?.installationId
    LaunchedEffect(answeredId) {
        if (answeredId != null && answeredId != server.installationId) onServerChange(server.copy(installationId = answeredId))
    }

    val current by rememberUpdatedState(server)
    val unreachable = state.connection == Connection.Unreachable

    // Learns the Pi's other addresses from its announcements while it answers (for a short while after each
    // connection, to spare the battery), so they can be tried directly later, also over a VPN.
    LaunchedEffect(state.connection == Connection.Connected, server.url, lifecycleOwner) {
        if (state.connection != Connection.Connected || server.ca == null || server.installationId == null) return@LaunchedEffect
        withTimeoutOrNull(LEARN_ADDRESSES_MS) {
            discovery.collect { found ->
                val urls = found.filter { it.installationId == current.installationId }.flatMap { it.urls }
                val learned = current.withAddresses(urls)
                if (learned != current) onServerChange(learned)
            }
        }
    }

    // While the Pi does not answer, its other addresses are tried directly, without waiting for announcements: this is
    // what finds it over a VPN or on a network that blocks announcements. Only the confirmed CA (or, for a Pi the phone
    // trusts by itself, the installation ID) makes an address count as the same Pi.
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(unreachable, server, attempt, lifecycleOwner) {
        if (!unreachable || server.addresses.isEmpty()) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                for (url in server.addresses) {
                    val rooms = withTimeoutOrNull(PROBE_TIMEOUT_MS) { answer(Server(url, server.ca)) } ?: continue
                    val sameId = server.installationId == null || rooms.installationId == server.installationId
                    if (server.ca != null || (sameId && server.installationId != null)) {
                        onServerChange(server.movedTo(url).copy(installationId = rooms.installationId ?: server.installationId))
                        return@repeatOnLifecycle
                    }
                }
                delay(PROBE_EVERY_MS)
            }
        }
    }

    // When the Pi stops answering for a while, it is looked for on the network: at another address it is switched
    // to without asking if its certificate comes from the CA the user confirmed; a reinstalled Pi is asked about.
    // The while counts from when it stopped answering, also across a look at the settings.
    val noAnswerSince = state.unreachableSince
    var searching by remember { mutableStateOf(false) }
    var reinstalled by remember { mutableStateOf<FindResult.Reinstalled?>(null) }
    var declined by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(noAnswerSince, server, lifecycleOwner) {
        searching = false
        if (noAnswerSince == null) return@LaunchedEffect
        delay(SEARCH_AFTER - noAnswerSince.elapsedNow())
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            searching = true
            discovery.collectLatest { found ->
                when (val result = findAgain(server, found)) {
                    is FindResult.Moved -> if (result.server.url != server.url) {
                        onServerChange(server.movedTo(result.server.url).copy(installationId = result.server.installationId))
                    }
                    is FindResult.Reinstalled -> if (reinstalled == null && declined != result.ca.fingerprint) reinstalled = result
                    FindResult.NotFound -> Unit
                }
            }
        }
    }

    // The reconnect dialog: at once when the Pi does not answer, after a moment while it is only being checked, so
    // that coming back to the app does not flash it when the Pi answers right away.
    var checkingLong by remember { mutableStateOf(false) }
    LaunchedEffect(state.connection) {
        checkingLong = false
        if (state.connection == Connection.Checking) {
            delay(SHOW_CHECKING_AFTER_MS)
            checkingLong = true
        }
    }
    val showReconnect = reinstalled == null && (unreachable || (state.connection == Connection.Checking && checkingLong))

    // Rooms and Radio share the tabs at the bottom.
    val bottomBar = @Composable { MainTabs(tab, onSelect = onTabChange) }
    Box {
    // Always this box, only its modifier changes: the screen keeps its state (scroll position, open sheets) behind the dialog.
    Box(if (showReconnect) Modifier.blur(4.dp).clearAndSetSemantics {} else Modifier) {
    if (tab == Tab.Radio) {
        val radio = viewModel(key = "radio ${server.url} ${server.ca?.fingerprint}") { RadioViewModel(openApi()) }
        val radioState by radio.state.collectAsStateWithLifecycle()
        LaunchedEffect(radio, lifecycleOwner) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { radio.follow() }
        }
        RadioScreen(
            state = radioState,
            onCommand = radio::send,
            onFavorite = radio::editFavorite,
            onMoveFavorite = radio::moveFavorite,
            search = radio::search,
            onOpenSettings = onOpenSettings,
            bottomBar = bottomBar,
            updateDot = updateDot,
        )
    } else {
        RoomsScreen(
            state = state,
            order = roomOrder,
            onOrderChange = onRoomOrderChange,
            onPowerChange = viewModel::setPower,
            onSourceChange = viewModel::setSource,
            onVolumeChange = viewModel::setVolume,
            onAllOff = viewModel::allOff,
            onOpenSettings = onOpenSettings,
            bottomBar = bottomBar,
            updateDot = updateDot,
        )
    }
    }
    if (showReconnect) {
        ReconnectDialog(
            connection = state.connection,
            searching = searching,
            addresses = server.allUrls,
            since = noAnswerSince,
            onRetry = {
                viewModel.retry()
                attempt++
            },
            onOpenSettings = onOpenSettings,
        )
    }
    }
    reinstalled?.let { found ->
        ReinstalledDialog(
            found = found,
            onTrust = {
                reinstalled = null
                onServerChange(found.server.withAddresses(server.allUrls))
            },
            onDecline = {
                declined = found.ca.fingerprint
                reinstalled = null
            },
        )
    }
}

private enum class Tab { Rooms, Radio }

/**
 * Rooms and Radio as a small capsule floating above the content, which scrolls on underneath it (see [listPadding]).
 * To stand out from the cards behind it, especially in dark mode, the content fades into the background towards the
 * bottom edge, and the capsule has its own surface with an accent-coloured edge.
 */
@Composable
private fun MainTabs(selected: Tab, onSelect: (Tab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val gradients = LocalGradients.current
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to gradients.bottom.copy(alpha = 0.85f), 1f to gradients.bottom))
            .navigationBarsPadding()
            .padding(top = 28.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .shadow(18.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                .clip(CircleShape)
                .background(colors.surfaceContainer.copy(alpha = 0.97f))
                .border(1.5.dp, colors.primary.copy(alpha = 0.5f), CircleShape)
                .padding(4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            TabItem(stringResource(Res.string.tab_rooms), Res.drawable.nav_rooms, selected == Tab.Rooms) { onSelect(Tab.Rooms) }
            TabItem(stringResource(Res.string.tab_radio), Res.drawable.nav_radio, selected == Tab.Radio) { onSelect(Tab.Radio) }
        }
    }
}

@Composable
private fun TabItem(label: String, icon: DrawableResource, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(if (selected) colors.primary else Color.Transparent)
    val content by animateColorAsState(if (selected) colors.onPrimary else colors.onSurfaceVariant)
    Row(
        Modifier
            .clip(CircleShape)
            .background(background)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = content)
    }
}

/**
 * The padding of a list that scrolls on under the fading title bar and the floating tabs: it starts below the title
 * and its end stays reachable above the tabs.
 */
internal fun listPadding(bars: PaddingValues) =
    PaddingValues(start = 16.dp, end = 16.dp, top = bars.calculateTopPadding(), bottom = bars.calculateBottomPadding() + 16.dp)

/** The Pi announces the saved identity, but with a new certificate: the user compares the fingerprint first. */
@Composable
private fun ReinstalledDialog(found: FindResult.Reinstalled, onTrust: () -> Unit, onDecline: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDecline,
        title = { Text(stringResource(Res.string.reinstalled_title)) },
        text = {
            Text(
                stringResource(
                    Res.string.reinstalled_text,
                    found.name,
                    "${found.server.url.replace("https://", "http://")}/ca/",
                    found.ca.fingerprint,
                ),
            )
        },
        confirmButton = { TextButton(onClick = onTrust) { Text(stringResource(Res.string.trust_new)) } },
        dismissButton = { TextButton(onClick = onDecline) { Text(stringResource(Res.string.not_now)) } },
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

/** How long the Pi may not answer before it is looked for at another address. */
private val SEARCH_AFTER = 10.seconds

/** While the Pi does not answer, how often its other addresses are tried, and how long each may take. */
private const val PROBE_EVERY_MS = 5_000L
private const val PROBE_TIMEOUT_MS = 4_000L

/** How long the announcements are listened to after connecting, to learn the Pi's other addresses. */
private const val LEARN_ADDRESSES_MS = 30_000L

/** How long checking may take before the reconnect dialog shows. */
private const val SHOW_CHECKING_AFTER_MS = 1_000L
