package com.example.musicpi

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.ByteString.Companion.encodeUtf8
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppSettingsTest {
    @Test
    fun savesTheAddressInAFolderThatDoesNotExistYet() = runBlocking {
        // On a fresh iOS installation the app's settings folder is missing.
        val settings = createSettings(NSTemporaryDirectory() + NSUUID().UUIDString)
        assertNull(settings.server.first())
        for (server in listOf(Server("https://a.local", CaCertificate("ca".encodeUtf8()), "0123456789abcdef0123456789abcdef",
                                     listOf("https://192.168.1.5", "https://10.0.0.5:8443")),
                              Server("https://b.local"))) {
            settings.setServer(server)
            assertEquals(server, settings.server.first())
        }
    }

    @Test
    fun theAppLockIsOffUntilTurnedOn() = runBlocking {
        val settings = createSettings(NSTemporaryDirectory() + NSUUID().UUIDString)
        assertFalse(settings.appLock.first())
        settings.setAppLock(true)
        assertTrue(settings.appLock.first())
        settings.setAppLock(false)
        assertFalse(settings.appLock.first())
    }

    @Test
    fun theThemeFollowsThePhoneUntilPicked() = runBlocking {
        val settings = createSettings(NSTemporaryDirectory() + NSUUID().UUIDString)
        assertEquals(ThemeChoice.System, settings.theme.first())
        for (theme in listOf(ThemeChoice.Dark, ThemeChoice.Light, ThemeChoice.System)) {
            settings.setTheme(theme)
            assertEquals(theme, settings.theme.first())
        }
    }

    @Test
    fun theRoomOrderIsThePisUntilArranged() = runBlocking {
        val settings = createSettings(NSTemporaryDirectory() + NSUUID().UUIDString)
        assertEquals(emptyList(), settings.roomOrder.first())
        settings.setRoomOrder(listOf("1-3", "2-1", "1-1"))
        assertEquals(listOf("1-3", "2-1", "1-1"), settings.roomOrder.first())
    }
}
