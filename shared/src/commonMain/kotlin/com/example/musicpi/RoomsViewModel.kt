package com.example.musicpi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.error_all_off
import musicpi.shared.generated.resources.error_change_room

/** Holds the state of the rooms screen and survives, for example, rotating the phone. */
class RoomsViewModel(private val api: RoomsApi) : ViewModel() {
    private val _state = MutableStateFlow(RoomsUiState())
    val state: StateFlow<RoomsUiState> = _state.asStateFlow()

    // Commands are sent one after the other, so the last one the user made also wins on the server.
    private val commandOrder = Mutex()

    // "Try again" in the reconnect dialog: ends the wait before the next attempt.
    private val retries = Channel<Unit>(Channel.CONFLATED)

    /**
     * Keeps the state up to date until cancelled. Runs only while the app is visible, so each start is a return to
     * the app: until the Pi answers again, the rooms shown are only how they were, and the state says so.
     */
    suspend fun followServer() {
        _state.update { if (it.connection == Connection.Connected) it.copy(connection = Connection.Checking) else it }
        while (true) {
            if (refresh()) {
                try {
                    // Radio changes come every few seconds and do not concern the rooms: loading the rooms for each of
                    // them kept the phone busy all the time.
                    api.changes().filter { it != PiChange.Playback }.collect { if (it == PiChange.Rooms) refresh() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The stream broke; the next refresh finds out whether the server is still there.
                }
            }
            withTimeoutOrNull(RETRY_DELAY_MS) { retries.receive() }
        }
    }

    /** Tries to reach the Pi now rather than at the next attempt. */
    fun retry() {
        retries.trySend(Unit)
    }

    private suspend fun refresh(): Boolean {
        val rooms = try {
            // A time limit of its own: on iOS a connection to an address that does not answer otherwise waits for
            // the whole request timeout, and the app would look connected meanwhile.
            withTimeoutOrNull(ANSWER_TIMEOUT_MS) { api.rooms() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (rooms == null) {
            _state.update { it.copy(connection = Connection.Unreachable) }
            return false
        }
        _state.update { it.received(rooms) }
        return true
    }

    fun setPower(zone: Zone, power: Boolean) =
        change(PendingChange(zone) { it.copy(power = power) }) { api.setPower(zone, power) }

    fun setSource(zone: Zone, source: Int) =
        change(PendingChange(zone) { it.copy(source = source) }) { api.setSource(zone, source) }

    fun setVolume(zone: Zone, volume: Int) =
        change(PendingChange(zone) { it.copy(volume = volume) }) { api.setVolume(zone, volume) }

    /** Switches all rooms off: they show as off at once, then as the Pi answers. */
    fun allOff() {
        val changes = _state.value.zones.filter { it.power }.map { zone -> PendingChange(zone) { it.copy(power = false) } }
        if (changes.isEmpty()) return
        _state.update { it.copy(pending = it.pending + changes) }
        viewModelScope.launch {
            try {
                val rooms = commandOrder.withLock { api.setSystemPower(false) }
                _state.update { it.received(rooms).copy(pending = it.pending - changes.toSet(), commandError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(pending = it.pending - changes.toSet(), commandError = uiText(Res.string.error_all_off)) }
            }
        }
    }

    /** Shows the change at once, sends it, and then shows what the server answered. */
    private fun change(change: PendingChange, send: suspend () -> Rooms) {
        _state.update { it.copy(pending = it.pending + change) }
        viewModelScope.launch {
            try {
                val rooms = commandOrder.withLock { send() }
                _state.update { it.received(rooms).copy(pending = it.pending - change, commandError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(pending = it.pending - change, commandError = uiText(Res.string.error_change_room, change.zone.name))
                }
            }
        }
    }

    override fun onCleared() = api.close()

    private companion object {
        const val RETRY_DELAY_MS = 2_000L
        const val ANSWER_TIMEOUT_MS = 4_000L
    }
}
