package com.example.musicpi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.error_all_off
import musicpi.shared.generated.resources.error_change_room
import kotlin.time.TimeSource

/**
 * Holds the state of the rooms screen and survives, for example, rotating the phone. [networkChanges] tells when the
 * phone's network changes (see [networkChanges]), so a connection that broke with it is noticed at once.
 */
class RoomsViewModel(
    private val api: RoomsApi,
    private val networkChanges: Flow<Unit> = emptyFlow(),
) : ViewModel() {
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
            var networkChanged = false
            if (refresh()) {
                try {
                    networkChanged = followChanges()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The stream broke; the next refresh finds out whether the server is still there.
                }
            }
            // After a network change the Pi is asked again at once, so the reconnect dialog appears within seconds.
            if (!networkChanged) withTimeoutOrNull(RETRY_DELAY_MS) { retries.receive() }
        }
    }

    /**
     * Follows the Pi's changes until its stream ends (false), which it does every few minutes, or the phone's network
     * changes (true): the stream may then hang on a connection that no longer exists, unnoticed until its timeout.
     */
    private suspend fun followChanges(): Boolean = coroutineScope {
        // Radio changes come every few seconds and do not concern the rooms: loading the rooms for each of them kept
        // the phone busy all the time.
        val stream = async {
            api.changes().filter { it != PiChange.Playback }.collect { if (it == PiChange.Rooms) refresh() }
            false
        }
        val network = async { networkChanges.firstOrNull() != null || awaitCancellation() }
        val changed = select<Boolean> { stream.onAwait { it }; network.onAwait { it } }
        coroutineContext.cancelChildren()
        changed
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
            _state.update { it.noAnswer(TimeSource.Monotonic.markNow()) }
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
