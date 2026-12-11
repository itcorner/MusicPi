package com.example.musicpi

import kotlinx.serialization.json.Json
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.error_change_room
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class RoomsTest {
    private val livingRoom = fakeZones.first()
    private val rooms = Rooms(zones = fakeZones, inputs = fakeInputs, revision = 5, epoch = "a")

    @Test
    fun readsTheServersAnswerAndIgnoresUnknownFields() {
        val answer = """
            {"api_version":1,"backend_status":{"connected":false,"message":"No answer"},"config_required":false,
             "epoch":"ddbf","inputs":[{"display_name":"Radio 88.6","id":1,"name":"Radio","playback_status":"ok"}],
             "message":"","revision":7,"shortcuts":[],"system_power":true,
             "zones":[{"controller":1,"name":"Kitchen","power":true,"source":1,"volume":34,"zone":2}]}
        """
        assertEquals(
            Rooms(
                zones = listOf(Zone(controller = 1, zone = 2, name = "Kitchen", power = true, source = 1, volume = 34)),
                inputs = listOf(Input(id = 1, displayName = "Radio 88.6")),
                controllerStatus = ControllerStatus(connected = false, message = "No answer"),
                revision = 7,
                epoch = "ddbf",
            ),
            Json { ignoreUnknownKeys = true }.decodeFromString<Rooms>(answer),
        )
    }

    @Test
    fun pendingChangesStayVisibleUntilConfirmed() {
        val change = PendingChange(livingRoom) { it.copy(volume = 60) }
        val state = RoomsUiState(rooms = rooms, pending = listOf(change))
        assertEquals(listOf(60, 34, 12), state.zones.map { it.volume })
        assertEquals(listOf(60, 34, 12), state.received(rooms.copy(revision = 6)).zones.map { it.volume })
        assertEquals(listOf(20, 34, 12), state.copy(pending = state.pending - change).zones.map { it.volume })
    }

    @Test
    fun ignoresOlderAnswersExceptAfterAServerRestart() {
        val state = RoomsUiState(rooms = rooms, connection = Connection.Unreachable)
        assertEquals(5, state.received(rooms.copy(revision = 4)).rooms?.revision)
        assertEquals(6, state.received(rooms.copy(revision = 6)).rooms?.revision)
        assertEquals(1, state.received(rooms.copy(revision = 1, epoch = "b")).rooms?.revision)
        assertEquals(Connection.Connected, state.received(rooms).connection)
    }

    @Test
    fun showsTheMostImportantProblem() {
        val state = RoomsUiState(rooms = rooms, commandError = uiText(Res.string.error_change_room, "Kitchen"))
        assertNull(problemText(state.copy(commandError = null)))
        assertEquals(uiText(Res.string.error_change_room, "Kitchen"), problemText(state))
        // A Pi that does not answer is the reconnect dialog's business, not a card in the list.
        assertEquals(uiText(Res.string.error_change_room, "Kitchen"), problemText(state.copy(connection = Connection.Unreachable)))
    }

    @Test
    fun readsTheInstallationIdWhenThePiSendsIt() {
        val json = Json { ignoreUnknownKeys = true }
        assertEquals("0123456789abcdef0123456789abcdef",
            json.decodeFromString<Rooms>("""{"installation_id":"0123456789abcdef0123456789abcdef"}""").installationId)
        assertEquals(null, json.decodeFromString<Rooms>("""{"installation_id":null}""").installationId)
        assertEquals(null, json.decodeFromString<Rooms>("""{}""").installationId, "older Pi software")
    }

    @Test
    fun startsAsCheckingUntilThePiAnswers() {
        assertEquals(Connection.Checking, RoomsUiState().connection)
    }

    @Test
    fun countsTheTimeWithoutAnswerFromTheFirstMissedOne() {
        val clock = TestTimeSource()
        val first = clock.markNow()
        clock += 30.seconds
        val later = clock.markNow()
        // Coming back from the settings checks again; that must not start the count again.
        val unreachable = RoomsUiState(rooms = rooms).noAnswer(first).noAnswer(later)
        assertEquals(Connection.Unreachable, unreachable.connection)
        assertEquals(first, unreachable.unreachableSince)
        assertEquals(30.seconds, unreachable.unreachableSince?.elapsedNow())
        // Once the Pi answers, the next time without an answer counts anew.
        val answered = unreachable.received(rooms)
        assertNull(answered.unreachableSince)
        assertEquals(later, answered.noAnswer(later).unreachableSince)
    }

    @Test
    fun formatsHowLongThePiHasNotAnswered() {
        assertEquals("0:05", minutesAndSeconds(5))
        assertEquals("1:15", minutesAndSeconds(75))
        assertEquals("12:00", minutesAndSeconds(720))
    }
}
