package com.example.musicpi

import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.encodeUtf8
import kotlin.test.Test
import kotlin.test.assertEquals

class PiFinderTest {
    private val ours = CaCertificate("our CA".encodeUtf8())
    private val newCa = CaCertificate("new CA".encodeUtf8())
    private val id = "0123456789abcdef0123456789abcdef"
    private val otherId = "fedcba9876543210fedcba9876543210"
    private val saved = Server("https://musicpi.local", ours, id)

    /** A network where [answers] maps an address to the CA its certificate comes from and the ID it answers with. */
    private class Network(val answers: Map<String, Pair<CaCertificate, String?>>) {
        val probed = mutableListOf<String>()

        suspend fun probe(server: Server): Rooms? {
            probed += server.url
            val (ca, id) = answers[server.url] ?: return null
            return if (server.ca == ca) Rooms(installationId = id) else null
        }

        suspend fun confirm(url: String): ConnectResult {
            val (ca, id) = answers[url] ?: return ConnectResult.Unreachable
            return ConnectResult.ConfirmCa(Server(url, ca, id), ca, replacesTrustedCa = false)
        }
    }

    private suspend fun find(network: Network, found: List<FoundServer>, server: Server = saved) =
        findAgain(server, found, network::probe, network::confirm)

    @Test
    fun theSamePiAtAnotherAddressIsSwitchedToWithoutAsking() = runTest {
        val network = Network(mapOf("https://192.168.1.97" to (ours to id)))
        val result = find(network, listOf(FoundServer("musicpi", listOf("https://192.168.1.97"), id)))
        assertEquals(FindResult.Moved(Server("https://192.168.1.97", ours, id)), result)
    }

    @Test
    fun theTrustedCaDecidesNotTheAnnouncement() = runTest {
        // A device announces the saved ID but cannot show a certificate from our CA: never switched to on its own.
        val network = Network(mapOf("https://evil.local" to (newCa to id)))
        val result = find(network, listOf(FoundServer("musicpi", listOf("https://evil.local"), id)))
        assertEquals(FindResult.Reinstalled("musicpi", Server("https://evil.local", newCa, id), newCa), result,
            "at most the question, with the fingerprint to compare")
    }

    @Test
    fun aPiThatAnnouncesAnotherIdIsNotTried() = runTest {
        val network = Network(mapOf("https://otherpi.local" to (ours to otherId)))
        assertEquals(FindResult.NotFound, find(network, listOf(FoundServer("otherpi", listOf("https://otherpi.local"), otherId))))
        assertEquals(emptyList(), network.probed)
    }

    @Test
    fun piWithoutAnIdIsTriedAfterThoseThatAnnounceTheSavedOne() = runTest {
        val network = Network(mapOf("https://a.local" to (ours to id), "https://b.local" to (ours to id)))
        find(network, listOf(FoundServer("old", listOf("https://b.local"), null), FoundServer("musicpi", listOf("https://a.local"), id)))
        assertEquals(listOf("https://a.local"), network.probed)
    }

    @Test
    fun aRestoredIdOnTheTrustedPiIsTakenOver() = runTest {
        // The same Pi (same CA) took over another Pi's identity with a restore: still the Pi the user trusted.
        val network = Network(mapOf("https://musicpi.local:443" to (ours to otherId)))
        val result = find(network, listOf(FoundServer("musicpi", listOf("https://musicpi.local:443"), null)))
        assertEquals(FindResult.Moved(Server("https://musicpi.local:443", ours, otherId)), result)
    }

    @Test
    fun withoutASavedIdOnlyTheCaCounts() = runTest {
        val noId = Server("https://musicpi.local", ours)
        val network = Network(mapOf("https://192.168.1.105" to (newCa to otherId)))
        assertEquals(FindResult.NotFound, find(network, listOf(FoundServer("musicpi", listOf("https://192.168.1.105"), otherId)), noId))
    }

    @Test
    fun aPiTrustedByThePhoneItselfMovesOnlyWithTheSameId() = runTest {
        val systemTrusted = Server("https://musicpi.local", null, id)
        val network = object {
            suspend fun probe(server: Server): Rooms? = when (server.url) {
                "https://a.local" -> Rooms(installationId = otherId)
                "https://b.local" -> Rooms(installationId = id)
                else -> null
            }
        }
        val found = listOf(FoundServer("x", listOf("https://a.local"), null), FoundServer("musicpi", listOf("https://b.local"), null))
        assertEquals(FindResult.Moved(Server("https://b.local", null, id)),
            findAgain(systemTrusted, found, network::probe) { ConnectResult.Unreachable })
    }
}
