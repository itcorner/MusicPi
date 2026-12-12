package com.example.musicpi

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** "Remove animations" in the accessibility settings sets the animator duration scale to 0. */
@Composable
internal actual fun phoneAsksForLessMotion(): () -> Boolean {
    val resolver = LocalContext.current.contentResolver
    return { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
