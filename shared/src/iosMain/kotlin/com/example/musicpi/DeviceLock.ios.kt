package com.example.musicpi

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import kotlin.coroutines.resume

/** Asks with iOS's own prompt: Face ID or Touch ID, or the iPhone's passcode instead. */
class IosDeviceLock : DeviceLock {
    @OptIn(ExperimentalForeignApi::class)
    override fun isAvailable(): Boolean = LAContext().canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, null)

    override suspend fun confirm(reason: String): Boolean = suspendCancellableCoroutine { continuation ->
        // Apple recommends a new context for every question.
        val context = LAContext()
        continuation.invokeOnCancellation { context.invalidate() }
        context.evaluatePolicy(LAPolicyDeviceOwnerAuthentication, localizedReason = reason) { success, _ ->
            continuation.resume(success)
        }
    }
}
