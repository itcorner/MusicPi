package com.example.musicpi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.locked_text
import musicpi.shared.generated.resources.locked_title
import musicpi.shared.generated.resources.unlock
import org.jetbrains.compose.resources.stringResource

/**
 * Shown on top of the app while it is locked. Asks for the phone's unlock right away, and again on a tap.
 *
 * Its background lets the blurred app shine through. Where blurring is not possible, it covers the app almost
 * completely, so that only an outline remains.
 */
@Composable
fun LockedScreen(unlock: suspend () -> Unit, modifier: Modifier = Modifier) {
    var asking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun ask() {
        if (asking) return
        asking = true
        scope.launch {
            try {
                unlock()
            } finally {
                asking = false
            }
        }
    }

    // Once each time the app gets locked, as soon as it is in front. After a cancel, the button asks again.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        ask()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = if (canBlur) 0.45f else 0.85f))
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(Res.string.locked_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(Res.string.locked_text),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = ::ask, enabled = !asking) { Text(stringResource(Res.string.unlock)) }
    }
}

@Preview
@Composable
private fun LockedScreenPreview() {
    MusicPiTheme { LockedScreen(unlock = {}) }
}
