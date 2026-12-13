package com.example.musicpi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.about
import musicpi.shared.generated.resources.address_hint
import musicpi.shared.generated.resources.address_label
import musicpi.shared.generated.resources.app_lock_text
import musicpi.shared.generated.resources.app_lock_title
import musicpi.shared.generated.resources.app_lock_unavailable
import musicpi.shared.generated.resources.appearance
import musicpi.shared.generated.resources.arrow_back
import musicpi.shared.generated.resources.back
import musicpi.shared.generated.resources.back_to_welcome
import musicpi.shared.generated.resources.ca_changed_title
import musicpi.shared.generated.resources.ca_changed_warning
import musicpi.shared.generated.resources.ca_compare
import musicpi.shared.generated.resources.ca_own_certificate
import musicpi.shared.generated.resources.ca_question_title
import musicpi.shared.generated.resources.ca_trust
import musicpi.shared.generated.resources.cancel
import musicpi.shared.generated.resources.change_pi
import musicpi.shared.generated.resources.chevron_right
import musicpi.shared.generated.resources.choose_other_pi
import musicpi.shared.generated.resources.connect
import musicpi.shared.generated.resources.connect_title
import musicpi.shared.generated.resources.connecting
import musicpi.shared.generated.resources.enter_address
import musicpi.shared.generated.resources.for_developers
import musicpi.shared.generated.resources.keep_address
import musicpi.shared.generated.resources.looking_for_pis
import musicpi.shared.generated.resources.no_connection
import musicpi.shared.generated.resources.not_an_address
import musicpi.shared.generated.resources.open_pi_page
import musicpi.shared.generated.resources.pi_software
import musicpi.shared.generated.resources.pi_update_available
import musicpi.shared.generated.resources.pi_updating
import musicpi.shared.generated.resources.pi_version_development
import musicpi.shared.generated.resources.pi_version_local
import musicpi.shared.generated.resources.pis_on_network
import musicpi.shared.generated.resources.save_anyway
import musicpi.shared.generated.resources.demo_pi
import musicpi.shared.generated.resources.demo_pi_text
import musicpi.shared.generated.resources.leave_demo
import musicpi.shared.generated.resources.settings
import musicpi.shared.generated.resources.system_certificate
import musicpi.shared.generated.resources.test_env_hint
import musicpi.shared.generated.resources.theme_dark
import musicpi.shared.generated.resources.theme_light
import musicpi.shared.generated.resources.theme_system
import musicpi.shared.generated.resources.this_phone
import musicpi.shared.generated.resources.this_pi
import musicpi.shared.generated.resources.trusted_certificate
import musicpi.shared.generated.resources.update_browser_warning
import musicpi.shared.generated.resources.update_notices_text
import musicpi.shared.generated.resources.update_notices_title
import musicpi.shared.generated.resources.update_text
import musicpi.shared.generated.resources.update_title
import musicpi.shared.generated.resources.use_test_env
import musicpi.shared.generated.resources.your_pi
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    /** The saved Pi, or null during the first setup and the demo. */
    current: Server?,
    /** In the demo, which has its made-up Pi and no way to another one but leaving it. */
    demo: Boolean = false,
    /** Ends the demo and goes back to the welcome. */
    onLeaveDemo: () -> Unit = {},
    /** What the saved Pi says about its software, or null. */
    piSoftware: PiSoftware?,
    /** The Pis that announce themselves on the network. */
    found: List<FoundServer>,
    offerTestServer: Boolean,
    /** Whether this phone asks for its unlock before showing the app. */
    appLock: Boolean,
    /** False when the phone has no screen lock to ask for. */
    appLockAvailable: Boolean,
    onAppLockChange: (Boolean) -> Unit,
    /** Whether this phone shows a dot on Settings when the Pi has an update. */
    updateNotices: Boolean,
    onUpdateNoticesChange: (Boolean) -> Unit,
    theme: ThemeChoice,
    onThemeChange: (ThemeChoice) -> Unit,
    connect: suspend (String) -> ConnectResult,
    onSave: (Server) -> Unit,
    /** Leaves without saving; null when there is nothing to go back to. */
    onBack: (() -> Unit)?,
    /** Shows the app's version, source and licenses. */
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var address by rememberSaveable { mutableStateOf(current?.url.orEmpty()) }
    var problem by remember { mutableStateOf<UiText?>(null) }
    // The address that did not answer. It can still be saved, for example while the Pi is off.
    var unreachableUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var connecting by remember { mutableStateOf(false) }
    var toConfirm by remember { mutableStateOf<ConnectResult.ConfirmCa?>(null) }
    var showUpdate by remember { mutableStateOf(false) }
    // Ends together with this screen, so leaving it also cancels a running attempt.
    val scope = rememberCoroutineScope()

    fun edit(text: String) {
        address = text
        problem = null
        unreachableUrl = null
    }

    /** Uses the first of the addresses that answers. */
    fun tryAddresses(urls: List<String>) {
        if (connecting) return
        edit(urls.first())
        connecting = true
        scope.launch {
            var result: ConnectResult = ConnectResult.Unreachable
            for (url in urls) {
                result = connect(url)
                if (result != ConnectResult.Unreachable) break
            }
            connecting = false
            when (result) {
                is ConnectResult.Connected -> onSave(result.server)
                is ConnectResult.ConfirmCa -> toConfirm = result
                ConnectResult.Unreachable -> {
                    unreachableUrl = urls.first()
                    problem = uiText(Res.string.no_connection, urls.first())
                }
            }
        }
    }

    fun connectToTyped() {
        val url = toServerUrl(address)
        if (url == null) problem = uiText(Res.string.not_an_address) else tryAddresses(listOf(url))
    }

    val update = piSoftware?.update
    if (showUpdate && current != null && update != null) {
        UpdateDialog(current, update, onDismiss = { showUpdate = false })
    }

    toConfirm?.let { question ->
        ConfirmCaDialog(
            question = question,
            onTrust = {
                toConfirm = null
                onSave(question.server)
            },
            onCancel = { toConfirm = null },
        )
    }

    // Choosing another Pi is folded away while one is connected; during the first setup it is all there is.
    var changing by rememberSaveable { mutableStateOf(current == null) }
    // The address field is for Pis that do not show up in the list; it opens by itself when nothing is found.
    var typing by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            FadingTopBar {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = { ScreenTitle(if (current == null && !demo) stringResource(Res.string.connect_title) else stringResource(Res.string.settings)) },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    painterResource(Res.drawable.arrow_back),
                                    contentDescription = if (current == null && !demo) stringResource(Res.string.back_to_welcome) else stringResource(Res.string.back),
                                )
                            }
                        }
                    },
                )
            }
        },
    ) { barPadding ->
        Column(
            // Scrolls on under the fading title bar: the bars' space is padding inside the scrolling column.
            modifier = Modifier.imePadding().verticalScroll(rememberScrollState())
                .padding(top = barPadding.calculateTopPadding(), bottom = barPadding.calculateBottomPadding())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            if (demo) {
                // The made-up Pi, like a real one in its card. Finding a real Pi starts at the welcome, after leaving.
                Section(stringResource(Res.string.your_pi)) {
                    PiCard {
                        Text(stringResource(Res.string.demo_pi), style = MaterialTheme.typography.titleMedium)
                        Hint(stringResource(Res.string.demo_pi_text))
                    }
                    OutlinedButton(onClick = onLeaveDemo, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.leave_demo)) }
                }
            } else if (current != null) {
                Section(stringResource(Res.string.your_pi)) {
                    // Everything about this Pi is in its card; choosing another one is an action below it.
                    CurrentPi(current, piSoftware, onShowUpdate = { showUpdate = true })
                    if (!changing) {
                        OutlinedButton(onClick = { changing = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.change_pi)) }
                    }
                }
            }
            if (changing && !demo) {
                Section(if (current == null) stringResource(Res.string.pis_on_network) else stringResource(Res.string.choose_other_pi)) {
                    if (found.isEmpty()) {
                        Hint(stringResource(Res.string.looking_for_pis))
                    }
                    found.forEach { server ->
                        FoundPi(
                            server = server,
                            isCurrent = current != null && (server.urls.contains(current.url) ||
                                (server.installationId != null && server.installationId == current.installationId)),
                            enabled = !connecting,
                            onConnect = { tryAddresses(server.urls) },
                        )
                    }
                    if (!typing && unreachableUrl == null) {
                        TextButton(onClick = { typing = true; edit("") }, enabled = !connecting) { Text(stringResource(Res.string.enter_address)) }
                    }
                    if (typing || unreachableUrl != null) {
                        Hint(stringResource(Res.string.address_hint))
                        OutlinedTextField(
                            value = address,
                            onValueChange = ::edit,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !connecting,
                            label = { Text(stringResource(Res.string.address_label)) },
                            placeholder = { Text("musicpi.local") },
                            supportingText = problem?.let { text -> { Text(text.text()) } },
                            isError = problem != null,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { connectToTyped() }),
                        )
                        Button(onClick = ::connectToTyped, enabled = !connecting, modifier = Modifier.fillMaxWidth()) {
                            Text(if (connecting) stringResource(Res.string.connecting) else stringResource(Res.string.connect))
                        }
                    } else if (problem != null) {
                        problem?.let { Text(it.text(), color = MaterialTheme.colorScheme.error) }
                    }
                    unreachableUrl?.let { url ->
                        TextButton(
                            // Keeps the CA the user confirmed for this Pi earlier.
                            onClick = { onSave(current?.copy(url = url) ?: Server(url)) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(Res.string.save_anyway)) }
                    }
                    if (current != null) {
                        TextButton(onClick = { changing = false; edit(current.url) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(Res.string.keep_address, current.url.substringAfter("://")))
                        }
                    }
                }
            }
            Section(stringResource(Res.string.this_phone)) {
                ThemePicker(theme, onThemeChange)
                // During the first setup there is nothing to protect yet.
                if (current != null) {
                    AppLockSwitch(on = appLock, available = appLockAvailable, onChange = onAppLockChange)
                    SwitchRow(
                        title = stringResource(Res.string.update_notices_title),
                        text = stringResource(Res.string.update_notices_text),
                        on = updateNotices,
                        onChange = onUpdateNoticesChange,
                    )
                }
            }
            if (offerTestServer && !demo) {
                Section(stringResource(Res.string.for_developers)) {
                    Hint(stringResource(Res.string.test_env_hint))
                    OutlinedButton(
                        onClick = {
                            changing = true
                            typing = true
                            tryAddresses(listOf(testServerUrl))
                        },
                        enabled = !connecting,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(Res.string.use_test_env)) }
                }
            }
            // Last, as in the phone's own settings.
            Section(stringResource(Res.string.about)) {
                // Looks like the other rows people know from their phone's settings, so it is clear that it opens a page.
                NavigationRow(title = "MusicPi", value = AppVersion.NAME, onClick = onOpenAbout)
            }
        }
    }
}

/** A page title, bold so that it reads as the heading of the screen. */
@Composable
internal fun ScreenTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        DemoBadge()
    }
}

/** A group of settings under a bold heading. */
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() })
        content()
    }
}

@Composable
internal fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * A row that opens something: a [title], an optional [text] below it, an optional [value] on the right and an arrow.
 * The whole row reacts to a tap.
 */
@Composable
internal fun NavigationRow(title: String, onClick: () -> Unit, text: String? = null, value: String? = null) {
    PiCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                text?.let { Hint(it) }
            }
            value?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Icon(painterResource(Res.drawable.chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The Pi the app is connected to: its address, the certificate the user trusted and its software. */
@Composable
private fun CurrentPi(server: Server, software: PiSoftware?, onShowUpdate: () -> Unit) {
    PiCard {
        Text(server.url.substringAfter("://"), style = MaterialTheme.typography.titleMedium)
        Hint(
            server.ca?.let { stringResource(Res.string.trusted_certificate, it.fingerprint.take(11)) }
                ?: stringResource(Res.string.system_certificate),
        )
        software?.version?.let { version ->
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.pi_software), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(versionText(version), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val update = software?.update
        if (software?.updating == true) {
            Text(stringResource(Res.string.pi_updating), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        } else if (update != null) {
            Row(
                // The whole row opens what to do about it.
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onShowUpdate).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Badge(containerColor = MaterialTheme.colorScheme.primary)
                Text(stringResource(Res.string.pi_update_available), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                Text(versionText(update), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                Icon(painterResource(Res.drawable.chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** A version of the Pi's software as people read it: `1.0.0`, "Development build e01d651". */
@Composable
internal fun versionText(version: PiVersion): String = when (version) {
    is PiVersion.Release -> version.name
    is PiVersion.Development -> stringResource(Res.string.pi_version_development, version.revision)
    is PiVersion.Local -> stringResource(Res.string.pi_version_local, version.revision)
}

/**
 * What to do about an update: installing needs the administrator, on the Pi's System page in a browser. Says
 * beforehand when that browser will warn about the Pi's certificate.
 */
@Composable
private fun UpdateDialog(server: Server, update: PiVersion, onDismiss: () -> Unit) {
    val links = LocalUriHandler.current
    // Checked each time, so a certificate installed meanwhile counts.
    val trusted = remember { server.ca == null || phoneTrusts(server.ca) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.update_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.update_text, versionText(update)))
                if (!trusted) {
                    Text(stringResource(Res.string.update_browser_warning, server.url.substringAfter("://")))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                links.openUri(systemPageUrl(server))
            }) { Text(stringResource(Res.string.open_pi_page)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** One Pi from the network search: the connected one is marked, the others can be connected to. */
@Composable
private fun FoundPi(server: FoundServer, isCurrent: Boolean, enabled: Boolean, onConnect: () -> Unit) {
    PiCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(server.name, style = MaterialTheme.typography.titleMedium)
                Hint(server.urls.first().substringAfter("://"))
            }
            if (isCurrent) {
                Text(stringResource(Res.string.this_pi), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            } else {
                Button(onClick = onConnect, enabled = enabled) { Text(stringResource(Res.string.connect)) }
            }
        }
    }
}

@Composable
private fun PiCard(onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val gradients = LocalGradients.current
    Card(
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface),
        border = BorderStroke(1.dp, gradients.cardBorder),
    ) {
        Column(modifier = Modifier.fillMaxWidth().background(gradients.card).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

@Composable
private fun ThemePicker(theme: ThemeChoice, onChange: (ThemeChoice) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.appearance), style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ThemeChoice.entries.forEachIndexed { index, choice ->
                SegmentedButton(
                    selected = choice == theme,
                    onClick = { onChange(choice) },
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeChoice.entries.size),
                ) {
                    Text(
                        when (choice) {
                            ThemeChoice.System -> stringResource(Res.string.theme_system)
                            ThemeChoice.Light -> stringResource(Res.string.theme_light)
                            ThemeChoice.Dark -> stringResource(Res.string.theme_dark)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppLockSwitch(on: Boolean, available: Boolean, onChange: (Boolean) -> Unit) {
    // Turning it off stays possible after the screen lock was removed.
    SwitchRow(
        title = stringResource(Res.string.app_lock_title),
        text = if (available) stringResource(Res.string.app_lock_text) else stringResource(Res.string.app_lock_unavailable),
        on = on,
        onChange = onChange,
        enabled = available || on,
    )
}

/** A setting that is on or off, with a title and an explanation. */
@Composable
private fun SwitchRow(title: String, text: String, on: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(
        // The whole row reacts to a tap, and screen readers announce it as one switch.
        modifier = Modifier.fillMaxWidth().toggleable(value = on, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SwipeSwitch(checked = on, onCheckedChange = null, enabled = enabled, onSwipe = onChange)
    }
}

@Composable
private fun ConfirmCaDialog(question: ConnectResult.ConfirmCa, onTrust: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (question.replacesTrustedCa) stringResource(Res.string.ca_changed_title) else stringResource(Res.string.ca_question_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (question.replacesTrustedCa) {
                    Text(
                        stringResource(Res.string.ca_changed_warning),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(stringResource(Res.string.ca_own_certificate, question.server.url))
                // Eight pairs per line, so that no pair is torn apart while comparing.
                Text(question.ca.fingerprint.chunked(24).joinToString("\n"), fontFamily = FontFamily.Monospace)
                Text(
                    stringResource(Res.string.ca_compare, "${question.server.url}/ca/"),
                )
            }
        },
        confirmButton = { TextButton(onClick = onTrust) { Text(stringResource(Res.string.ca_trust)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Preview
@Composable
private fun SettingsScreenPreview() {
    MusicPiTheme {
        SettingsScreen(
            current = Server("https://musicpi.local"),
            piSoftware = PiSoftware(PiVersion.Release("1.0.0-rc.4"), PiVersion.Release("1.0.0"), updating = false),
            found = listOf(FoundServer("musicpi", listOf("https://musicpi.local"))),
            offerTestServer = true,
            appLock = false,
            appLockAvailable = true,
            onAppLockChange = {},
            updateNotices = false,
            onUpdateNoticesChange = {},
            theme = ThemeChoice.System,
            onThemeChange = {},
            connect = { ConnectResult.Unreachable },
            onSave = {},
            onBack = {},
            onOpenAbout = {},
        )
    }
}
