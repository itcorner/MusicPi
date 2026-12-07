package com.example.musicpi

import androidx.compose.runtime.Composable

/**
 * Makes the parts the system draws, such as the clock and battery at the top, match the app's theme even when it
 * differs from the phone's setting. Each platform does this its own way.
 */
@Composable
internal expect fun SystemBarsTheme(choice: ThemeChoice, darkTheme: Boolean)
