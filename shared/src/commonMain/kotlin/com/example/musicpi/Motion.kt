package com.example.musicpi

import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Whether the phone asks for less motion: Reduce Motion on iOS, "Remove animations" on Android. Read again whenever
 * the app comes back to the front, so a change in the phone's settings counts at once.
 */
@Composable
internal fun reduceMotion(): Boolean {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val asks = phoneAsksForLessMotion()
    return remember(lifecycleState, asks) { asks() }
}

/** Reads the phone's setting; see [reduceMotion]. */
@Composable
internal expect fun phoneAsksForLessMotion(): () -> Boolean

/**
 * A decorative value going from [from] to [to] for ever, as [spec] says; it stays at [still] while the phone asks for
 * less motion. Only for decoration: nothing may depend on it moving.
 */
@Composable
internal fun decorativeAnimation(from: Float, to: Float, still: Float, spec: InfiniteRepeatableSpec<Float>): State<Float> =
    if (reduceMotion()) {
        remember { mutableFloatStateOf(still) }
    } else {
        rememberInfiniteTransition().animateFloat(initialValue = from, targetValue = to, animationSpec = spec)
    }
