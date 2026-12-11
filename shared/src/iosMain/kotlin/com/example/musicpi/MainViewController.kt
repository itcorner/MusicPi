package com.example.musicpi

import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import kotlin.experimental.ExperimentalNativeApi

private val settings: AppSettings by lazy {
    val directories = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
    createSettings(directories.first() as String)
}

@OptIn(ExperimentalNativeApi::class)
fun MainViewController() = ComposeUIViewController {
    App(
        settings = settings,
        discovery = discoverServers(),
        networkChanges = networkChanges(),
        deviceLock = IosDeviceLock(),
        offerTestServer = kotlin.native.Platform.isDebugBinary,
    )
}
