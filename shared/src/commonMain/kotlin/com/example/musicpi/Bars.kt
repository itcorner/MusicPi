package com.example.musicpi

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * The title bar of a screen whose content scrolls on underneath it: it fades from the background's colour to
 * transparent, like the bottom edge behind the tabs, instead of cutting the content off at a hard line.
 */
@Composable
fun FadingTopBar(content: @Composable () -> Unit) {
    val top = LocalGradients.current.top
    Column(
        Modifier
            .fillMaxWidth()
            // Solid behind the status bar and the title's upper half, so nothing shows next to the clock; fading below.
            .background(
                Brush.verticalGradient(0f to top, 0.5f to top, 0.78f to top.copy(alpha = 0.9f), 1f to Color.Transparent),
            ),
    ) {
        content()
        // The fade below the title, over the first lines of the content.
        Spacer(Modifier.height(FADE_BELOW_TITLE))
    }
}

private val FADE_BELOW_TITLE = 16.dp

/**
 * A switch that also reacts to sliding: a finger moving right switches it on, moving left switches it off, as on
 * an iPhone. Tapping works as usual. [onSwipe] is for switches whose taps are handled by the row around them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSwipe: (Boolean) -> Unit = onCheckedChange ?: {},
) {
    val current by rememberUpdatedState(checked)
    val swipe by rememberUpdatedState(onSwipe)
    // No ripple around the knob: it is foreign on an iPhone, and after a slide it could stay visible for a moment.
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier.pointerInput(enabled) {
            if (!enabled) return@pointerInput
            var moved = 0f
            var switched = false
            detectHorizontalDragGestures(onDragStart = { moved = 0f; switched = false }) { pointer, amount ->
                pointer.consume()
                moved += amount
                // Once per gesture, as soon as the finger has clearly moved in one direction.
                val threshold = SWIPE_THRESHOLD.toPx()
                if (!switched && moved > threshold && !current) {
                    switched = true
                    swipe(true)
                } else if (!switched && moved < -threshold && current) {
                    switched = true
                    swipe(false)
                }
            }
        },
    )
    }
}

private val SWIPE_THRESHOLD = 8.dp

