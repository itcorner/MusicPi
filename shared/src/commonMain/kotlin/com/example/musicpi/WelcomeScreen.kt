package com.example.musicpi

import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.find_my_pi
import musicpi.shared.generated.resources.setup_1
import musicpi.shared.generated.resources.setup_2
import musicpi.shared.generated.resources.setup_3
import musicpi.shared.generated.resources.setup_4
import musicpi.shared.generated.resources.setup_title
import musicpi.shared.generated.resources.try_demo
import musicpi.shared.generated.resources.welcome_later
import musicpi.shared.generated.resources.welcome_text
import musicpi.shared.generated.resources.welcome_title
import org.jetbrains.compose.resources.stringResource

/**
 * The first start, before any Pi was chosen: what MusicPi does and how the setup goes. Fits on one screen: the
 * illustration takes the height that is left and shrinks on small phones.
 */
@Composable
fun WelcomeScreen(onStart: () -> Unit, onDemo: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            // At least the screen's height, so the illustration takes what is left; with large text on a small phone
            // the rest is taller than the screen, and then it scrolls, so the buttons can always be reached.
            modifier = Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).widthIn(max = 560.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Clipped: when no room is left, it shrinks away instead of being drawn over the title.
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.Center) {
                WelcomeArt(Modifier.heightIn(max = 260.dp).fillMaxHeight().aspectRatio(1f))
            }
            Text(
                stringResource(Res.string.welcome_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(Res.string.welcome_text),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )
            SetupSteps()
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text(stringResource(Res.string.find_my_pi)) }
            // Quieter than finding the Pi: for a look at the app before (or without) having one.
            TextButton(onClick = onDemo, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.try_demo)) }
            Text(
                stringResource(Res.string.welcome_later),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun SetupSteps() {
    val gradients = LocalGradients.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface),
        border = BorderStroke(1.dp, gradients.cardBorder),
    ) {
        Column(Modifier.background(gradients.card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(Res.string.setup_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            // Lines of each step's text, as laid out. All numbers are aligned the same way: centred beside texts of one
            // or two lines, beside the first line as soon as any step needs more (small phones, large text).
            var lines by remember { mutableStateOf(mapOf<Int, Int>()) }
            val firstLine = lines.values.any { it > 2 }
            listOf(Res.string.setup_1, Res.string.setup_2, Res.string.setup_3, Res.string.setup_4).forEachIndexed { index, text ->
                Step(index + 1, stringResource(text), firstLine) { count -> if (lines[index] != count) lines = lines + (index to count) }
            }
        }
    }
}

@Composable
private fun Step(number: Int, text: String, firstLine: Boolean, onLines: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        // Beside the first line: the number stands on the same baseline as the text's first line.
        val align = if (firstLine) Modifier.alignByBaseline() else Modifier
        Box(
            align.size(24.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = align.weight(1f),
            onTextLayout = { onLines(it.lineCount) },
        )
    }
}

/**
 * The app icon, refined: its navy tile with the three bars of the web UI's favicon, here with depth, a glow and the
 * sound spreading out in rings. Drawn rather than an image file, so it is sharp at every size.
 */
@Composable
private fun WelcomeArt(modifier: Modifier = Modifier) {
    val ring = MaterialTheme.colorScheme.primary
    // One slow cycle in which every dot completes whole turns, so the animation repeats without a jump.
    val cycle by decorativeAnimation(
        from = 0f, to = 1f, still = 0f,
        spec = infiniteRepeatable(tween(ORBIT_CYCLE_MS, easing = LinearEasing), RepeatMode.Restart),
    )
    // The glow breathes: a little fainter and a little brighter than at rest, one breath every 8 seconds. On a dark
    // screen the same strength looks much stronger, so it breathes less there.
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glow by decorativeAnimation(
        from = if (dark) GLOW_FAINT_DARK else GLOW_FAINT_LIGHT,
        to = if (dark) GLOW_BRIGHT_DARK else GLOW_BRIGHT_LIGHT,
        still = GLOW_AT_REST,
        spec = infiniteRepeatable(tween(BREATH_MS / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )
    Canvas(modifier.clearAndSetSemantics {}) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension / 2
        // Glow behind everything.
        drawCircle(
            Brush.radialGradient(listOf(IconBar.copy(alpha = glow), Color.Transparent), center = center, radius = radius),
            radius = radius,
            center = center,
        )
        // Sound rings, thinner and fainter outwards, with a dot travelling on each.
        for (index in 0..2) {
            val r = radius * (0.69f + index * 0.12f)
            val alpha = 0.45f - index * 0.13f
            drawCircle(ring.copy(alpha = alpha), radius = r, center = center, style = Stroke(width = radius * (0.014f - index * 0.003f)))
            // Each dot travels its ring at its own pace, the middle one the other way round.
            val turns = ORBIT_CYCLE_MS.toDouble() / ORBIT_TURN_MS[index] * ORBIT_DIRECTION[index]
            val angle = (-50.0 + index * 115.0 + 360.0 * turns * cycle) * PI / 180
            drawCircle(
                ring.copy(alpha = alpha + 0.2f),
                radius = radius * (0.03f - index * 0.006f),
                center = center + Offset((cos(angle) * r).toFloat(), (sin(angle) * r).toFloat()),
            )
        }
        drawAppTile(center, tile = radius * 1.0f)
    }
}

/** How long each dot takes for one turn, from the inner ring outwards. */
private val ORBIT_TURN_MS = intArrayOf(40_000, 28_000, 60_000)
/** Clockwise (1) or counter-clockwise (-1), from the inner ring outwards. */
private val ORBIT_DIRECTION = intArrayOf(1, -1, 1)
/** A multiple of every turn time (14 minutes), so that one cycle ends where it started. */
private const val ORBIT_CYCLE_MS = 840_000
private const val GLOW_AT_REST = 0.35f
private const val GLOW_FAINT_LIGHT = 0.24f
private const val GLOW_BRIGHT_LIGHT = 0.58f
private const val GLOW_FAINT_DARK = 0.28f
private const val GLOW_BRIGHT_DARK = 0.46f
private const val BREATH_MS = 8_000

/**
 * The app icon's tile, [tile] wide and centred on [center]: a soft shadow, navy with light from above and a fine
 * light edge, and the favicon's three bars. Shared by the welcome screen and the reconnect dialog.
 */
internal fun DrawScope.drawAppTile(center: Offset, tile: Float) {
    // The tile: a soft shadow, then navy with light from above and a fine light edge.
    val corner = CornerRadius(tile * 0.24f)
    val tileTopLeft = center - Offset(tile / 2, tile / 2)
    // A soft shadow: layers that grow and fade, slightly below the tile.
    for (layer in 1..6) {
        val spread = tile * 0.012f * layer
        drawRoundRect(
            Color.Black.copy(alpha = 0.035f),
            topLeft = tileTopLeft + Offset(-spread, tile * 0.04f - spread),
            size = Size(tile + spread * 2, tile + spread * 2),
            cornerRadius = CornerRadius(corner.x + spread),
        )
    }
    drawRoundRect(
        Brush.verticalGradient(listOf(Color(0xFF1C3F66), IconTile, Color(0xFF0A1726)), startY = tileTopLeft.y, endY = tileTopLeft.y + tile),
        topLeft = tileTopLeft,
        size = Size(tile, tile),
        cornerRadius = corner,
    )
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.04f)), startY = tileTopLeft.y, endY = tileTopLeft.y + tile),
        topLeft = tileTopLeft,
        size = Size(tile, tile),
        cornerRadius = corner,
        style = Stroke(width = tile * 0.012f),
    )
    // The favicon's bars (x 12, 28, 44; 8 wide; centred on y 32 in a 64 grid), with a glow and a gloss.
    val unit = tile / 64f
    val barBrush = Brush.verticalGradient(
        listOf(Color(0xFFB5E3FF), IconBar, Color(0xFF2F77FF)),
        startY = tileTopLeft.y + 12 * unit,
        endY = tileTopLeft.y + 52 * unit,
    )
    for ((x, height) in listOf(12f to 16f, 28f to 40f, 44f to 24f)) {
        val topLeft = tileTopLeft + Offset(x * unit, (32f - height / 2) * unit)
        val bar = Size(8 * unit, height * unit)
        val halo = 2.5f * unit
        drawRoundRect(
            IconBar.copy(alpha = 0.18f),
            topLeft = topLeft - Offset(halo, halo),
            size = Size(bar.width + halo * 2, bar.height + halo * 2),
            cornerRadius = CornerRadius(4 * unit + halo),
        )
        drawRoundRect(barBrush, topLeft = topLeft, size = bar, cornerRadius = CornerRadius(4 * unit))
        drawRoundRect(
            Color.White.copy(alpha = 0.35f),
            topLeft = topLeft + Offset(1.5f * unit, 2f * unit),
            size = Size(1.6f * unit, bar.height * 0.4f),
            cornerRadius = CornerRadius(unit),
        )
    }
}

/** The launcher icon's colors (androidApp res: ic_launcher_background and the foreground's bars). */
internal val IconTile = Color(0xFF10233A)
internal val IconBar = Color(0xFF5BB9FF)

@Preview
@Composable
private fun WelcomeScreenPreview() {
    MusicPiTheme { WelcomeScreen(onStart = {}, onDemo = {}) }
}
