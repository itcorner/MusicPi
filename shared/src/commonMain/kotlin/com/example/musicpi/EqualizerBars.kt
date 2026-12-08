package com.example.musicpi

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/** Three bars that move like a level meter, the sign that a player is playing (the app icon's bars, alive). */
@Composable
fun EqualizerBars(color: Color, size: Dp, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition()
    // Different durations, so the bars never move in step and the pattern hardly repeats.
    val heights = listOf(520, 380, 450).mapIndexed { index, duration ->
        val height by transition.animateFloat(
            initialValue = listOf(0.35f, 1f, 0.6f)[index],
            targetValue = listOf(1f, 0.3f, 0.95f)[index],
            animationSpec = infiniteRepeatable(tween(duration, easing = LinearEasing), RepeatMode.Reverse),
        )
        height
    }
    Canvas(modifier.size(size)) {
        val gap = this.size.width * 0.14f
        val bar = (this.size.width - gap * 2) / 3
        heights.forEachIndexed { index, fraction ->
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
