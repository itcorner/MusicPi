package com.example.musicpi

/**
 * The phone's own unlock: fingerprint, face or the phone's PIN. Android and iOS ask for it differently, so each
 * platform brings its own implementation (androidMain, iosMain); the shared code only sees this interface.
 */
interface DeviceLock {
    /** False when the phone has no screen lock, so there is nothing to ask for. */
    fun isAvailable(): Boolean

    /** Shows the phone's unlock prompt; true once the owner unlocked, false when cancelled or failed. */
    suspend fun confirm(reason: String): Boolean
}

/** For previews and tests: a phone without a screen lock. */
object NoDeviceLock : DeviceLock {
    override fun isAvailable() = false
    override suspend fun confirm(reason: String) = false
}
