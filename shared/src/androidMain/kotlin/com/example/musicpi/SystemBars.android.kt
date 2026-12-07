package com.example.musicpi

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Dark icons in the status and navigation bar on a light app, light ones on a dark app. */
@Composable
internal actual fun SystemBarsTheme(choice: ThemeChoice, darkTheme: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return // Previews have no window.
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
}
