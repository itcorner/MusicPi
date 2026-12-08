package com.example.musicpi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Three bars that move like a level meter, the sign that a player is playing (the app icon's bars, alive).
 *
 * Smooth, but drawn 30 times per second rather than at the screen's full rate (up to 120 times on an iPhone): for a
 * sign this small the difference cannot be seen, the battery notices it. Each frame redraws only this canvas; nothing
 * around it is composed again.
 */
@Composable
fun EqualizerBars(color: Color, size: Dp, modifier: Modifier = Modifier) {
    val elapsedMs = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(FRAME_MS)
            elapsedMs.longValue += FRAME_MS
        }
    }
    Canvas(modifier.size(size)) {
        val t = elapsedMs.longValue / 1000f // Read while drawing, so a frame only redraws.
        val gap = this.size.width * 0.14f
        val bar = (this.size.width - gap * 2) / 3
        for (index in 0..2) {
            val h = this.size.height * barLevel(index, t)
            drawRoundRect(
                color,
                topLeft = Offset(index * (bar + gap), this.size.height - h),
                size = Size(bar, h),
                cornerRadius = CornerRadius(bar / 2),
            )
        }
    }
}

/** Height of bar [index] at [t] seconds, between 0.25 and 1: two waves per bar, so the movement never looks looped. */
internal fun barLevel(index: Int, t: Float): Float {
    val (slow, fast, phase) = WAVES[index]
    val level = 0.6f + 0.25f * sin(slow * t + phase) + 0.15f * sin(fast * t + phase * 2)
    return level.coerceIn(0.25f, 1f)
}

private const val FRAME_MS = 33L

/** Per bar: a slow and a fast wave (radians per second) and where it starts. */
private val WAVES = listOf(
    Triple(5.1f, 11.3f, 0.0f),
    Triple(6.7f, 9.1f, 2.1f),
    Triple(4.3f, 12.7f, 4.2f),
)
