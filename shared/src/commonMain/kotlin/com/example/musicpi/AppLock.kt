package com.example.musicpi

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Whether the app is unlocked right now. Only used when the app lock is turned on in the settings.
 *
 * A view model, so turning the phone keeps it unlocked. It is deliberately not saved: when the system ends the
 * app in the background, the app starts locked again.
 */
class AppLock(
    private val timeSource: TimeSource = TimeSource.Monotonic,
    /** A quick look at another app does not lock it. */
    private val grace: Duration = 1.minutes,
) : ViewModel() {
    var unlocked by mutableStateOf(false)
        private set

    private var leftAt: TimeMark? = null

    fun unlock() {
        unlocked = true
        // Entering the phone's PIN can itself send the app to the background for a while.
        leftAt = null
    }

    fun onBackground() {
        leftAt = timeSource.markNow()
    }

    fun onForeground() {
        if (leftAt?.let { it.elapsedNow() >= grace } == true) unlocked = false
        leftAt = null
    }
}
