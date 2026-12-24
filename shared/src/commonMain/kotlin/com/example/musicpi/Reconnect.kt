package com.example.musicpi

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.reconnect_connecting
import musicpi.shared.generated.resources.reconnect_hint
import musicpi.shared.generated.resources.reconnect_no_answer
import musicpi.shared.generated.resources.reconnect_searching
import musicpi.shared.generated.resources.settings
import musicpi.shared.generated.resources.try_again
import org.jetbrains.compose.resources.stringResource

/**
 * In front of the rooms and the radio while the Pi does not answer, so nothing looks like it works when it does not.
 * The screen behind stays visible but cannot be touched. It closes by itself as soon as the Pi answers. Settings stays
 * reachable, to choose another Pi or enter an address when the Pi's announcements do not get through.
 */
@Composable
internal fun ReconnectDialog(
    connection: Connection,
    searching: Boolean,
    addresses: List<String>,
    /** Since when the Pi has not answered, or null while it is only being checked. */
    since: TimeMark?,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .blocksTouchesBehind()
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
            Column(
                // Grows smoothly when the time without an answer and the hint appear, rather than jumping.
                Modifier.animateContentSize().padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ReconnectArt(Modifier.size(132.dp))
                Text(
                    stringResource(if (searching) Res.string.reconnect_searching else Res.string.reconnect_connecting),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                )
                Text(
                    addresses.take(MAX_ADDRESSES_SHOWN).joinToString(" · ") { it.withoutScheme() },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (connection == Connection.Unreachable && since != null) {
                    val seconds by produceState(since.elapsedNow().inWholeSeconds, since) {
                        while (true) {
                            value = since.elapsedNow().inWholeSeconds
                            delay(1_000)
                        }
                    }
                    Text(
                        stringResource(Res.string.reconnect_no_answer, minutesAndSeconds(seconds)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        stringResource(Res.string.reconnect_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.settings), textAlign = TextAlign.Center, maxLines = 2)
                    }
                    Button(onClick = onRetry, modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.try_again), textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
        }
    }
}

/**
 * Whether the reconnect dialog shows, following [connection]. Not at once: right after the app starts or comes back,
 * or after a network change, a first attempt often fails and the next one answers a moment later, which flashed the
 * dialog. It shows once the Pi has not been connected for [UNREACHABLE_SETTLE] and has not answered, or for
 * [CHECKING_SETTLE] while it is still being checked; then it stays until the Pi answers, so it does not flicker.
 */
internal fun reconnectDialogShown(
    connection: Flow<Connection>,
    time: TimeSource = TimeSource.Monotonic,
): Flow<Boolean> = channelFlow {
    var notConnectedSince: TimeMark? = null
    var shown = false
    connection.distinctUntilChanged().collectLatest { now ->
        if (now == Connection.Connected) {
            notConnectedSince = null
            shown = false
            send(false)
            return@collectLatest
        }
        val since = notConnectedSince ?: time.markNow().also { notConnectedSince = it }
        if (!shown) {
            send(false)
            delay(settleTime(now) - since.elapsedNow())
            shown = true
        }
        send(true)
    }
}.distinctUntilChanged()

private fun settleTime(connection: Connection): Duration =
    if (connection == Connection.Unreachable) UNREACHABLE_SETTLE else CHECKING_SETTLE

/** How long the Pi may not answer before the reconnect dialog shows. */
internal val UNREACHABLE_SETTLE = 500.milliseconds

/** How long checking may take before the reconnect dialog shows. */
internal val CHECKING_SETTLE = 1_000.milliseconds

/** The app icon with rings spreading out from it, as if it were calling. */
@Composable
private fun ReconnectArt(modifier: Modifier = Modifier) {
    val ring = MaterialTheme.colorScheme.primary
    // With less motion the two rings stand still, half-way out.
    val progress by decorativeAnimation(
        from = 0f, to = 1f, still = 0.25f,
        spec = infiniteRepeatable(tween(PULSE_MS, easing = LinearEasing), RepeatMode.Restart),
    )
    Canvas(modifier.clearAndSetSemantics {}) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension / 2
        val tile = radius * 0.95f
        // Two rings, half a pulse apart, growing from the tile's edge outwards and fading as they go.
        for (offset in listOf(0f, 0.5f)) {
            val phase = (progress + offset) % 1f
            val r = tile * 0.62f + (radius - tile * 0.62f) * phase
            drawCircle(ring.copy(alpha = 0.55f * (1f - phase)), radius = r, center = center, style = Stroke(width = radius * 0.03f))
        }
        drawAppTile(center, tile)
    }
}

/**
 * Takes the touches its content leaves, so nothing behind the dialog reacts. Unlike the app lock's ignoreTouches it
 * lets them reach its content first (the main pass goes from the content outwards), so the buttons work.
 */
private fun Modifier.blocksTouchesBehind(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent().changes.forEach { it.consume() }
        }
    }
}

/** `https://musicpi.local` as people write it: `musicpi.local`. */
private fun String.withoutScheme() = removePrefix("https://").removePrefix("http://")

/** 75 seconds as `1:15`. */
internal fun minutesAndSeconds(seconds: Long): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

private const val PULSE_MS = 1_800
private const val MAX_ADDRESSES_SHOWN = 3

@Preview
@Composable
private fun ReconnectDialogPreview() {
    MusicPiTheme {
        ReconnectDialog(
            connection = Connection.Unreachable,
            searching = false,
            addresses = listOf("https://musicpi.local", "https://192.168.1.97"),
            since = TimeSource.Monotonic.markNow(),
            onRetry = {},
            onOpenSettings = {},
        )
    }
}
