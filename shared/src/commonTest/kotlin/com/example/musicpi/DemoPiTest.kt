package com.example.musicpi

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class DemoPiTest {
    private val clock = TestTimeSource()
    private val pi = DemoPi(listOf("Living room", "Kitchen", "Dining room", "Terrace", "Bathroom"), clock, answerDelayMs = 0)

    private suspend fun radio(index: Int) = pi.playback().outputs[index]

    @Test
    fun startsWithFiveRoomsTwoOfThemPlayingTheRadio() = runTest {
        val rooms = pi.rooms()
        assertEquals(listOf("Living room", "Kitchen", "Dining room", "Terrace", "Bathroom"), rooms.zones.map { it.name })
        assertEquals(listOf(true, true, false, false, false), rooms.zones.map { it.power })
        assertEquals(listOf("Radio 88.6", "Jazz24", "TV"), rooms.inputs.map { it.displayName })
        assertNull(rooms.installationId, "nothing for the app to remember as a Pi")
    }

    @Test
    fun roomsChangeAndSayTheyChanged() = runTest {
        val kitchen = pi.rooms().zones[1]
        val before = pi.rooms().revision
        val rooms = pi.setVolume(kitchen, 60)
        assertEquals(60, rooms.zones[1].volume)
        assertTrue(rooms.revision > before)
        assertEquals(false, pi.setPower(kitchen, false).zones[1].power)
        assertEquals(3, pi.setSource(kitchen, 3).zones[1].source)
        assertTrue(pi.setSystemPower(false).zones.none { it.power })
    }

    @Test
    fun theStreamConnectsAtOnceAndReportsChanges() = runTest {
        val first = pi.changes().first()
        assertEquals(PiChange.Connected, first)
        val kitchen = pi.rooms().zones[1]
        val seen = backgroundScope.async { pi.changes().take(2).toList() }
        testScheduler.runCurrent()
        pi.setPower(kitchen, false)
        assertEquals(listOf(PiChange.Connected, PiChange.Rooms), seen.await())
    }

    @Test
    fun aNewStationPlaysAfterAMomentAndNamesTheInput() = runTest {
        val one = radio(0)
        assertTrue(one.playing)
        val favorite = one.favorites.first { it.name == "Klassik Radio" }
        assertEquals("applied", pi.send(one, RadioCommand.Favorite(favorite), "key").status)
        val switching = radio(0)
        assertEquals("Klassik Radio", switching.station)
        assertTrue(switching.switching, "goes on with the previous station for a moment")
        assertNull(switching.title)
        clock += 2.seconds
        val switched = radio(0)
        assertFalse(switched.switching)
        assertTrue(switched.title!!.startsWith("Wolfgang Amadeus Mozart"))
        assertEquals("Klassik Radio", pi.rooms().inputs[0].displayName)
    }

    @Test
    fun songsChangeNowAndThen() = runTest {
        val before = radio(1).title
        clock += 41.seconds
        assertNotEquals(before, radio(1).title)
    }

    @Test
    fun stopAndPlay() = runTest {
        pi.send(radio(0), RadioCommand.Stop, "key")
        assertFalse(radio(0).playing)
        assertNull(radio(0).title)
        pi.send(radio(0), RadioCommand.Play, "key")
        assertTrue(radio(0).playing)
        assertFalse(radio(0).switching, "starting from silence is no switch")
    }

    @Test
    fun aFoundStationCanBePlayedAndKept() = runTest {
        val found = pi.searchStations("jazz")
        assertEquals(listOf("Jazz24", "One Jazz"), found.map { it.name })
        val oneJazz = found.last()
        pi.send(radio(1), RadioCommand.TuneIn(oneJazz.id, oneJazz.name), "key")
        assertEquals("One Jazz", radio(1).station)
        assertEquals("s328971", radio(1).stationId, "a real TuneIn ID, so it has a logo")
        pi.editFavorites(radio(1), FavoriteEdit.Add(oneJazz.id, oneJazz.name), "key")
        assertEquals(tuneInKey(oneJazz.id), radio(1).favorites.last().key)
        assertTrue(pi.searchStations("nothing like this").isEmpty())
    }

    @Test
    fun favoritesAreRemovedAndMoved() = runTest {
        val keys = radio(0).favorites.map { it.key!! }
        pi.editFavorites(radio(0), FavoriteEdit.Move(keys[4], 0), "key")
        assertEquals(listOf(keys[4]) + keys.take(4), radio(0).favorites.map { it.key })
        pi.editFavorites(radio(0), FavoriteEdit.Remove(keys[0]), "key")
        assertFalse(keys[0] in radio(0).favoriteKeys)
    }

    @Test
    fun everyDemoStartsTheSame() = runTest {
        pi.setSystemPower(false)
        val fresh = DemoPi(listOf("Living room", "Kitchen", "Dining room", "Terrace", "Bathroom"), clock, answerDelayMs = 0)
        assertEquals(listOf(true, true, false, false, false), fresh.rooms().zones.map { it.power })
    }
}
