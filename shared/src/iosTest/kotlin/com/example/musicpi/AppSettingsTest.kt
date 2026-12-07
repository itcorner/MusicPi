package com.example.musicpi

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.ByteString.Companion.encodeUtf8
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
        assertNull(settings.server.first())
        for (server in listOf(Server("https://a.local", CaCertificate("ca".encodeUtf8())), Server("https://b.local"))) {
            settings.setServer(server)
            assertEquals(server, settings.server.first())
        }
    }
}
