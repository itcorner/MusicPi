package com.example.musicpi

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class AppLockTest {
    private val clock = TestTimeSource()
    private val lock = AppLock(clock, grace = 1.minutes)

    @Test
    fun startsLocked() {
        assertFalse(lock.unlocked)
    }

    @Test
    fun staysUnlockedAfterAShortTimeInTheBackground() {
        lock.unlock()
        lock.onBackground()
        clock += 59.seconds
        lock.onForeground()
        assertTrue(lock.unlocked)
    }

    @Test
    fun locksAfterAMinuteInTheBackground() {
        lock.unlock()
        lock.onBackground()
        clock += 1.minutes
        lock.onForeground()
        assertFalse(lock.unlocked)
    }

    @Test
    fun countsEachTimeInTheBackgroundOnItsOwn() {
        lock.unlock()
        repeat(3) {
            lock.onBackground()
            clock += 30.seconds
            lock.onForeground()
        }
        assertTrue(lock.unlocked)
    }

    @Test
    fun aSlowUnlockDoesNotLockAgain() {
        // The phone's PIN screen sends the app to the background; typing the PIN took longer than the grace.
        lock.onBackground()
        clock += 2.minutes
        lock.unlock()
        lock.onForeground()
        assertTrue(lock.unlocked)
    }
}
