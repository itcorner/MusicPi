package com.example.musicpi

import androidx.compose.runtime.Composable
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

/** Settings → Accessibility → Motion → Reduce Motion. Compose on iOS does not follow it by itself. */
@Composable
internal actual fun phoneAsksForLessMotion(): () -> Boolean = { UIAccessibilityIsReduceMotionEnabled() }
