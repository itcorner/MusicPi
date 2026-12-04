package com.example.musicpi

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppSettingsTest {
    @Test
    fun savesTheAddressInAFolderThatDoesNotExistYet() = runBlocking {
        // On a fresh iOS installation the app's settings folder is missing.
        val settings = createSettings(NSTemporaryDirectory() + NSUUID().UUIDString)
        assertNull(settings.serverUrl.first())
        settings.setServerUrl("https://musicpi.local")
        assertEquals("https://musicpi.local", settings.serverUrl.first())
    }
}
