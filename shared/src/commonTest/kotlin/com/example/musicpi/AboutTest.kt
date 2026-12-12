package com.example.musicpi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AboutTest {
    @Test
    fun eachPlatformListsWhatItShips() {
        // As the build reports them: shared code in both apps, OkHttp only on Android, the Darwin client only on iOS.
        val shared = setOf("android", "metadata")
        val androidOnly = setOf("android")
        val iosOnly = setOf("metadata")
        val skia = setOf("ios") // described by hand
        assertTrue(shippedHere(shared, ios = false))
        assertTrue(shippedHere(shared, ios = true))
        assertTrue(shippedHere(androidOnly, ios = false))
        assertFalse(shippedHere(androidOnly, ios = true))
        assertFalse(shippedHere(iosOnly, ios = false))
        assertTrue(shippedHere(iosOnly, ios = true))
        assertFalse(shippedHere(skia, ios = false))
        assertTrue(shippedHere(skia, ios = true))
        assertTrue(shippedHere(emptySet(), ios = false), "a library without targets is listed everywhere")
    }

    @Test
    fun backLeadsOnePageUp() {
        assertEquals(SettingsPage.About, SettingsPage.Licenses.back)
        assertEquals(SettingsPage.Main, SettingsPage.About.back)
    }
}
