package com.example.musicpi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.arrow_back
import org.jetbrains.compose.resources.painterResource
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    /** The saved Pi, or null during the first setup. */
    current: Server?,
    /** The Pis that announce themselves on the network. */
    found: List<FoundServer>,
    offerTestServer: Boolean,
    /** Whether this phone asks for its unlock before showing the app. */
    appLock: Boolean,
    /** False when the phone has no screen lock to ask for. */
    appLockAvailable: Boolean,
    onAppLockChange: (Boolean) -> Unit,
    theme: ThemeChoice,
    onThemeChange: (ThemeChoice) -> Unit,
    connect: suspend (String) -> ConnectResult,
    onSave: (Server) -> Unit,
    /** Leaves without saving; null when there is nothing to go back to. */
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var address by rememberSaveable { mutableStateOf(current?.url.orEmpty()) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    // The address that did not answer. It can still be saved, for example while the Pi is off.
    var unreachableUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var connecting by remember { mutableStateOf(false) }
    var toConfirm by remember { mutableStateOf<ConnectResult.ConfirmCa?>(null) }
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
                    problem = "No connection to ${urls.first()}. Check the address, that this device is on the same " +
                        "network, and that the app may access devices on it."
                }
            }
        }
    }

    fun connectToTyped() {
        val url = toServerUrl(address)
        if (url == null) problem = "This is not an address. Example: musicpi.local" else tryAddresses(listOf(url))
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
                    title = { ScreenTitle(if (current == null) "Connect to your Pi" else "Settings") },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    painterResource(Res.drawable.arrow_back),
                                    contentDescription = if (current == null) "Back to the welcome screen" else "Back",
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
            if (current != null) {
                Section("Your Pi") {
                    CurrentPi(current)
                    if (!changing) {
                        OutlinedButton(onClick = { changing = true }, modifier = Modifier.fillMaxWidth()) { Text("Change Pi") }
                    }
                }
            }
            if (changing) {
                Section(if (current == null) "Pis on your network" else "Choose another Pi") {
                    if (found.isEmpty()) {
                        Hint("Looking for Pis on this network… This phone has to be on the same Wi-Fi as the Pi.")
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
                        TextButton(onClick = { typing = true; edit("") }, enabled = !connecting) { Text("Not listed? Enter its address") }
                    }
                    if (typing || unreachableUrl != null) {
                        Hint("The address you open in the browser, for example musicpi.local or 192.168.1.97.")
                        OutlinedTextField(
                            value = address,
                            onValueChange = ::edit,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !connecting,
                            label = { Text("Address of the Pi") },
                            placeholder = { Text("musicpi.local") },
                            supportingText = problem?.let { text -> { Text(text) } },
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
                            Text(if (connecting) "Connecting…" else "Connect")
                        }
                    } else if (problem != null) {
                        Text(problem.orEmpty(), color = MaterialTheme.colorScheme.error)
                    }
                    unreachableUrl?.let { url ->
                        TextButton(
                            // Keeps the CA the user confirmed for this Pi earlier.
                            onClick = { onSave(current?.copy(url = url) ?: Server(url)) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Save anyway, for example while the Pi is off") }
                    }
                    if (current != null) {
                        TextButton(onClick = { changing = false; edit(current.url) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Keep ${current.url.substringAfter("://")}")
                        }
                    }
                }
            }
            Section("This phone") {
                ThemePicker(theme, onThemeChange)
                // During the first setup there is nothing to protect yet.
                if (current != null) {
                    AppLockSwitch(on = appLock, available = appLockAvailable, onChange = onAppLockChange)
                }
            }
            if (offerTestServer) {
                Section("For developers") {
                    Hint("Only in builds for development: connects to the test environment on the development computer " +
                        "(the real web server with a simulated Russound controller, no real rooms).")
                    OutlinedButton(
                        onClick = {
                            changing = true
                            typing = true
                            tryAddresses(listOf(testServerUrl))
                        },
                        enabled = !connecting,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Use the test environment") }
                }
            }
        }
    }
}

/** A page title, bold so that it reads as the heading of the screen. */
@Composable
internal fun ScreenTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The Pi the app is connected to: its address and the certificate the user trusted. */
@Composable
private fun CurrentPi(server: Server) {
    PiCard {
        Text(server.url.substringAfter("://"), style = MaterialTheme.typography.titleMedium)
        Hint(
            server.ca?.let { "Trusted certificate: ${it.fingerprint.take(11)}…" }
                ?: "Uses a certificate this phone already trusts.",
        )
    }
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
                Text("This Pi", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            } else {
                Button(onClick = onConnect, enabled = enabled) { Text("Connect") }
            }
        }
    }
}

@Composable
private fun PiCard(content: @Composable () -> Unit) {
    val gradients = LocalGradients.current
    Card(
        modifier = Modifier.fillMaxWidth(),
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
        Text("Appearance", style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ThemeChoice.entries.forEachIndexed { index, choice ->
                SegmentedButton(
                    selected = choice == theme,
                    onClick = { onChange(choice) },
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeChoice.entries.size),
                ) {
                    Text(
                        when (choice) {
                            ThemeChoice.System -> "As phone"
                            ThemeChoice.Light -> "Light"
                            ThemeChoice.Dark -> "Dark"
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
    val enabled = available || on
    Row(
        // The whole row reacts to a tap, and screen readers announce it as one switch.
        modifier = Modifier.fillMaxWidth().toggleable(value = on, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Ask to unlock the app", style = MaterialTheme.typography.titleSmall)
            Text(
                text = if (available) {
                    "Asks for your fingerprint, face or the phone's PIN when the app opens, so small children " +
                        "cannot change the music by accident. Only on this phone."
                } else {
                    "Set a screen lock on this phone first."
                },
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
        title = { Text(if (question.replacesTrustedCa) "The Pi's certificate has changed" else "Is this your Pi?") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (question.replacesTrustedCa) {
                    Text(
                        "This is expected only if the Pi was installed again. Otherwise, another device may be " +
                            "pretending to be your Pi.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text("${question.server.url} uses its own certificate. Trust it only if this fingerprint is the Pi's:")
                // Eight pairs per line, so that no pair is torn apart while comparing.
                Text(question.ca.fingerprint.chunked(24).joinToString("\n"), fontFamily = FontFamily.Monospace)
                Text(
                    "To compare, open ${question.server.url}/ca/ on a computer that already trusts the Pi, or look at " +
                        "what the installation printed.",
                )
            }
        },
        confirmButton = { TextButton(onClick = onTrust) { Text("It matches, trust it") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Preview
@Composable
private fun SettingsScreenPreview() {
    MusicPiTheme {
        SettingsScreen(
            current = Server("https://musicpi.local"),
            found = listOf(FoundServer("musicpi", listOf("https://musicpi.local"))),
            offerTestServer = true,
            appLock = false,
            appLockAvailable = true,
            onAppLockChange = {},
            theme = ThemeChoice.System,
            onThemeChange = {},
            connect = { ConnectResult.Unreachable },
            onSave = {},
            onBack = {},
        )
    }
}
