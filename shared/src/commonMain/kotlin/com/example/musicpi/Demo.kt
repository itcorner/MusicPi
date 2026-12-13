package com.example.musicpi

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.close
import musicpi.shared.generated.resources.demo
import musicpi.shared.generated.resources.demo_room_1
import musicpi.shared.generated.resources.demo_room_2
import musicpi.shared.generated.resources.demo_room_3
import musicpi.shared.generated.resources.demo_room_4
import musicpi.shared.generated.resources.demo_room_5
import musicpi.shared.generated.resources.demo_text
import org.jetbrains.compose.resources.stringResource

/**
 * True below the demo's screens. A CompositionLocal reaches every composable below where it is provided, without
 * being passed through each of them: here the title bars, which then show [DemoBadge].
 */
val LocalDemo = staticCompositionLocalOf { false }

/** The demo's room names, in the phone's language. */
@Composable
internal fun demoRoomNames(): List<String> =
    listOf(Res.string.demo_room_1, Res.string.demo_room_2, Res.string.demo_room_3, Res.string.demo_room_4, Res.string.demo_room_5)
        .map { stringResource(it) }

/**
 * Keeps the made-up Pi while the demo runs. A view model rather than `remember`, because the screens' view models hold
 * it too and outlive `remember` when the phone changes, for example, to dark mode.
 */
internal class DemoSession : ViewModel() {
    private var pi: DemoPi? = null
    private var run = 0

    fun pi(roomNames: List<String>): DemoPi = pi ?: DemoPi(roomNames).also { pi = it }

    /**
     * Stands for the made-up Pi where the screens want a [Server]; never saved or connected to. Each demo has its own,
     * so the screens' view models, which are kept by the server's address, start afresh with the next demo too.
     */
    val server: Server get() = Server(url = "demo-$run")

    /** Ends this demo: the next one starts as new. */
    fun leave() {
        pi = null
        run++
    }
}

/** A small "Demo" label next to the title; tapping it tells what the demo is. */
@Composable
internal fun DemoBadge() {
    if (!LocalDemo.current) return
    var explain by remember { mutableStateOf(false) }
    Surface(
        shape = CircleShape,
        // The colors of the tonal buttons (Change station), so it fits in rather than standing out.
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.padding(start = 10.dp),
    ) {
        Text(
            stringResource(Res.string.demo),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.clickable(role = Role.Button) { explain = true }.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text(stringResource(Res.string.demo)) },
            text = { Text(stringResource(Res.string.demo_text)) },
            confirmButton = { TextButton(onClick = { explain = false }) { Text(stringResource(Res.string.close)) } },
        )
    }
}
