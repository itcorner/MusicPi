package com.example.musicpi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerUrlTest {
    @Test
    fun completesWhatTheUserTyped() {
        val expected = mapOf(
            "musicpi.local" to "https://musicpi.local",
            "  MusicPi.local/ " to "https://musicpi.local",
            "192.168.1.5" to "https://192.168.1.5",
            "musicpi.local:8443" to "https://musicpi.local:8443",
            "https://musicpi.local:443/status?x=1#top" to "https://musicpi.local",
            "http://10.0.2.2:8000" to "http://10.0.2.2:8000",
            "http://musicpi:80" to "http://musicpi",
        )
        for ((input, url) in expected) assertEquals(url, toServerUrl(input), input)
    }

    @Test
    fun refusesWhatIsNotAnAddress() {
        for (input in listOf("", "   ", "my pi", "ftp://musicpi.local", "https://", "http://pi:port")) {
            assertNull(toServerUrl(input), input)
        }
    }
}
