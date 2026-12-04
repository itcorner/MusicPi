package com.example.musicpi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    /** The saved address, or null during the first setup. */
    currentUrl: String?,
    offerTestServer: Boolean,
    /** Whether a MusicPi server answers at an address. */
    checkServer: suspend (String) -> Boolean,
    onSave: (String) -> Unit,
    /** Leaves without saving; null when there is nothing to go back to. */
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var address by rememberSaveable { mutableStateOf(currentUrl.orEmpty()) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    // The address that did not answer. It can still be saved, for example while the Pi is off.
    var unreachableUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    // Ends together with this screen, so leaving it also cancels a running check.
    val scope = rememberCoroutineScope()

    fun edit(text: String) {
        address = text
        problem = null
        unreachableUrl = null
    }

    fun connect() {
        if (checking) return
        val url = toServerUrl(address)
        if (url == null) {
            problem = "This is not an address. Example: musicpi.local"
            return
        }
        problem = null
        unreachableUrl = null
        checking = true
        scope.launch {
            val answers = checkServer(url)
            checking = false
            if (answers) {
                onSave(url)
            } else {
                unreachableUrl = url
                problem = "No connection to $url. Check the address, that this device is on the same network, " +
                    "and that the app may access devices on it."
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(if (currentUrl == null) "Connect to your Pi" else "Settings") },
                actions = { if (onBack != null) TextButton(onClick = onBack) { Text("Cancel") } },
            )
        },
    ) { barPadding ->
        Column(
            modifier = Modifier.padding(barPadding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = address,
                onValueChange = ::edit,
                modifier = Modifier.fillMaxWidth(),
                enabled = !checking,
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
                keyboardActions = KeyboardActions(onDone = { connect() }),
            )
            Button(onClick = ::connect, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
                Text(if (checking) "Connecting…" else "Connect")
            }
            unreachableUrl?.let { url ->
                TextButton(onClick = { onSave(url) }, modifier = Modifier.fillMaxWidth()) { Text("Save anyway") }
            }
            if (offerTestServer) {
                TextButton(
                    onClick = { edit(testServerUrl) },
                    enabled = !checking,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Use the test environment") }
            }
        }
    }
}

@Preview
@Composable
private fun SettingsScreenPreview() {
    MaterialTheme {
        SettingsScreen(
            currentUrl = "https://musicpi.local",
            offerTestServer = true,
            checkServer = { true },
            onSave = {},
            onBack = {},
        )
    }
}
