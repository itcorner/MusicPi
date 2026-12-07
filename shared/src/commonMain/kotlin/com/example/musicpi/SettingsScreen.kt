package com.example.musicpi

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(if (current == null) "Connect to your Pi" else "Settings") },
                actions = { if (onBack != null) TextButton(onClick = onBack) { Text("Cancel") } },
            )
        },
    ) { barPadding ->
        Column(
            modifier = Modifier.padding(barPadding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (found.isEmpty()) "Looking for your Pi on the network…" else "Found on your network",
                style = MaterialTheme.typography.titleMedium,
            )
            found.forEach { server ->
                OutlinedButton(
                    onClick = { tryAddresses(server.urls) },
                    enabled = !connecting,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("${server.name} (${server.urls.first().substringAfter("://")})") }
            }
            OutlinedTextField(
                value = address,
                onValueChange = ::edit,
                modifier = Modifier.fillMaxWidth(),
                enabled = !connecting,
                label = { Text("Address of the Pi") },
                placeholder = { Text("musicpi.local") },
                supportingText = { Text(problem ?: "The address you open in the browser.") },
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
            unreachableUrl?.let { url ->
                TextButton(
                    // Keeps the CA the user confirmed for this address earlier.
                    onClick = { onSave(current?.takeIf { it.url == url } ?: Server(url)) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save anyway") }
            }
            if (offerTestServer) {
                TextButton(
                    onClick = { edit(testServerUrl) },
                    enabled = !connecting,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Use the test environment") }
            }
            // During the first setup there is nothing to protect yet.
            HorizontalDivider()
            ThemePicker(theme, onThemeChange)
            if (current != null) {
                AppLockSwitch(on = appLock, available = appLockAvailable, onChange = onAppLockChange)
            }
        }
    }
}

@Composable
private fun ThemePicker(theme: ThemeChoice, onChange: (ThemeChoice) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Appearance", style = MaterialTheme.typography.titleMedium)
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
            Text("Ask to unlock the app", style = MaterialTheme.typography.titleMedium)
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
        Switch(checked = on, onCheckedChange = null, enabled = enabled)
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
