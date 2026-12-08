package com.example.musicpi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay

/**
 * Three bars that jump like a level meter, the sign that a player is playing (the app icon's bars, alive).
 *
 * They change a few times per second instead of moving smoothly: a smooth animation redraws the screen at its full
 * rate (up to 120 times per second on an iPhone), which costs much battery for a small sign. Only this canvas is
 * redrawn at each step; nothing around it is composed again.
 */
@Composable
fun EqualizerBars(color: Color, size: Dp, modifier: Modifier = Modifier) {
    val step = remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(STEP_MS)
            step.intValue = (step.intValue + 1) % LEVELS.size
        }
    }
    Canvas(modifier.size(size)) {
        val levels = LEVELS[step.intValue] // Read while drawing, so a step only redraws.
        val gap = this.size.width * 0.14f
        val bar = (this.size.width - gap * 2) / 3
        levels.forEachIndexed { index, fraction ->
            val h = this.size.height * fraction
            drawRoundRect(
                color,
                topLeft = Offset(index * (bar + gap), this.size.height - h),
                size = Size(bar, h),
                cornerRadius = CornerRadius(bar / 2),
            )
        }
    }
}

private const val STEP_MS = 140L

/** Heights of the three bars, one row per step; irregular, so the pattern does not look like a loop. */
private val LEVELS = listOf(
    floatArrayOf(0.45f, 0.95f, 0.6f),
    floatArrayOf(0.7f, 0.6f, 0.85f),
    floatArrayOf(1f, 0.4f, 0.5f),
    floatArrayOf(0.6f, 0.8f, 0.35f),
    floatArrayOf(0.35f, 1f, 0.7f),
    floatArrayOf(0.8f, 0.55f, 1f),
    floatArrayOf(0.5f, 0.75f, 0.6f),
    floatArrayOf(0.9f, 0.35f, 0.8f),
    floatArrayOf(0.4f, 0.65f, 0.45f),
    floatArrayOf(0.65f, 0.9f, 0.7f),
)
