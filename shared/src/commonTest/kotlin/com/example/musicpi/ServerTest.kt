package com.example.musicpi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerTest {
    // A real CA of the test environment, with the fingerprint OpenSSL printed for it.
    private val pem = """
        -----BEGIN CERTIFICATE-----
        MIIB8zCCAZmgAwIBAgIQSyyuTTkG4g1sG+Jn76R+vDAKBggqhkjOPQQDAjArMSkw
        JwYDVQQDDCBNdXNpY1BpIHRlc3QgbG9jYWwgQ0EgMjAyNi0xMi0wNDAeFw0yNjEy
        MDQyMzE1NDhaFw0zNjEyMDEyMzE1NDhaMCsxKTAnBgNVBAMMIE11c2ljUGkgdGVz
        dCBsb2NhbCBDQSAyMDI2LTEyLTA0MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE
        dl6FwFKPhJuFWhCZhtlGcfixG4u9xXkAvhdpuu39jHZj/ypuPQNhCNHIxM6SvYsu
        i2HizubC4kK9w7C8vPaAtaOBnjCBmzASBgNVHRMBAf8ECDAGAQH/AgEAMA4GA1Ud
        DwEB/wQEAwIBBjAdBgNVHQ4EFgQUXgvWdA7uqgT1Ohs5ieYZIh5x4FswVgYDVR0e
        AQH/BEwwSqBIMAuCCWxvY2FsaG9zdDAhgh9tYWNib29rLWFpci12b24tYWxleGFu
        ZGVyLmxvY2FsMAqHCAoAAAD/AAAAMAqHCH8AAAD/AAAAMAoGCCqGSM49BAMCA0gA
        MEUCIHGS2D7mrX4gr7aRMI+3J4XFqJlpItbXP0SFXZGRL+RNAiEAnY0BAH+PYle4
        fzTDDy6ZTvkzNxyXG08aZQY9xBj45Ok=
        -----END CERTIFICATE-----
    """
    private val fingerprint = "FC:5E:A3:1C:16:34:29:45:7D:F3:86:3B:37:92:76:33:" +
        "6D:D2:87:B8:C8:41:0C:2C:4F:D8:F6:06:29:AA:F7:C2"

    @Test
    fun showsTheSameFingerprintAsThePi() {
        assertEquals(fingerprint, CaCertificate.fromPem(pem)?.fingerprint)
    }

    @Test
    fun refusesWhatIsNotACertificate() {
        for (text in listOf("", "<html></html>", "-----BEGIN CERTIFICATE-----\n-----END CERTIFICATE-----", "-----BEGIN CERTIFICATE-----\n%%%\n-----END CERTIFICATE-----")) {
            assertNull(CaCertificate.fromPem(text), text)
        }
    }

    @Test
    fun prefersTheAnnouncedNameAndFallsBackToTheAddress() {
        fun urls(announced: String?, ip: String?) = foundServer("musicpi", announced, listOfNotNull(ip), 443)?.urls
        assertEquals(listOf("https://musicpi.local", "https://192.168.1.5"), urls("https://musicpi.local", "192.168.1.5"))
        assertEquals(listOf("https://192.168.1.5"), urls("not an address", "192.168.1.5"))
        assertEquals(listOf("https://192.168.1.5"), urls("http://musicpi.local", "192.168.1.5"), "never unencrypted")
        assertNull(urls(null, null))
        assertEquals(
            listOf("https://musicpi.local", "https://192.168.1.97", "https://192.168.1.105"),
            foundServer("musicpi", "https://musicpi.local", listOf("192.168.1.97", "192.168.1.105"), 443)?.urls,
            "every address of a Pi on Ethernet and Wi-Fi",
        )
    }

    @Test
    fun keepsOnlyAValidAnnouncedId() {
        val id = "0123456789abcdef0123456789abcdef"
        assertEquals(id, foundServer("musicpi", "https://musicpi.local", emptyList(), 443, announcedId = id)?.installationId)
        for (bad in listOf(null, "", "XYZ", id.uppercase(), id + "0")) {
            assertNull(foundServer("musicpi", "https://musicpi.local", emptyList(), 443, announcedId = bad)?.installationId, bad)
        }
    }

    @Test
    fun remembersEveryAddressOfThePiOnce() {
        val server = Server("https://musicpi.local").withAddresses(listOf("https://musicpi.local", "https://192.168.1.5"))
        assertEquals(listOf("https://192.168.1.5"), server.addresses, "the main address is not repeated")
        assertEquals(server, server.withAddresses(listOf("https://192.168.1.5")))
        assertEquals(listOf("https://musicpi.local", "https://192.168.1.5"), server.allUrls)
    }

    @Test
    fun keepsTheOldAddressWhenThePiAnswersAtAnother() {
        val moved = Server("https://musicpi.local", addresses = listOf("https://192.168.1.5", "https://10.0.0.5")).movedTo("https://192.168.1.5")
        assertEquals("https://192.168.1.5", moved.url)
        assertEquals(listOf("https://musicpi.local", "https://10.0.0.5"), moved.addresses)
    }
}
