package com.example.musicpi

import android.app.KeyguardManager
import androidx.activity.ComponentActivity
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Biometric.Fallback
import androidx.biometric.AuthenticationRequest.Biometric.Strength
import androidx.biometric.AuthenticationResult
import androidx.biometric.registerForAuthenticationResult
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Asks with Android's own prompt: fingerprint or face, or the phone's PIN, pattern or password instead.
 *
 * Create it while the activity is created (as a property of the activity), like other activity results:
 * Android refuses to register it later.
 */
class ActivityDeviceLock(private val activity: ComponentActivity) : DeviceLock {
    private var waiting: CancellableContinuation<Boolean>? = null

    private val launcher = activity.registerForAuthenticationResult { result ->
        waiting?.resume(result is AuthenticationResult.Success)
        waiting = null
    }

    override fun isAvailable(): Boolean = activity.getSystemService(KeyguardManager::class.java).isDeviceSecure

    override suspend fun confirm(reason: String): Boolean = suspendCancellableCoroutine { continuation ->
        // Only one prompt at a time: an older question counts as cancelled.
        waiting?.resume(false)
        waiting = continuation
        continuation.invokeOnCancellation { launcher.cancel() }
        launcher.launch(
            AuthenticationRequest.biometricRequest(title = reason, Fallback.DeviceCredential) {
                // Class 2 includes face unlock on phones without a secure face sensor; enough for this purpose.
                setMinStrength(Strength.Class2)
            },
        )
    }
}
