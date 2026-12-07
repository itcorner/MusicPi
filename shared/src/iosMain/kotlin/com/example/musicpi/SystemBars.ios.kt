package com.example.musicpi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.uikit.LocalUIViewController
import platform.UIKit.UIUserInterfaceStyle

/**
 * Tells iOS which style the app's screen has. The status bar follows on its own, and with "as the phone is set"
 * iOS decides again.
 */
@Composable
internal actual fun SystemBarsTheme(choice: ThemeChoice, darkTheme: Boolean) {
    val controller = LocalUIViewController.current
    SideEffect {
        controller.overrideUserInterfaceStyle = when (choice) {
            ThemeChoice.System -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
            ThemeChoice.Light -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
            ThemeChoice.Dark -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
        }
    }
}
