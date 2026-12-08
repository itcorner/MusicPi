package com.example.musicpi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.error_all_off
import musicpi.shared.generated.resources.error_change_room

/** Holds the state of the rooms screen and survives, for example, rotating the phone. */
class RoomsViewModel(private val api: RoomsApi) : ViewModel() {
    private val _state = MutableStateFlow(RoomsUiState())
    val state: StateFlow<RoomsUiState> = _state.asStateFlow()

    // Commands are sent one after the other, so the last one the user made also wins on the server.
    private val commandOrder = Mutex()

    /** Keeps the state up to date until cancelled. Runs only while the app is visible. */
    suspend fun followServer() {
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
            delay(RETRY_DELAY_MS)
        }
    }

    private suspend fun refresh(): Boolean = try {
        val rooms = api.rooms()
        _state.update { it.received(rooms) }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        _state.update { it.copy(serverReachable = false) }
        false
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
    }
}
