package com.example.musicpi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ktor.client.plugins.ClientRequestException
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.error_favorites_failed
import musicpi.shared.generated.resources.error_favorites_no_answer
import musicpi.shared.generated.resources.error_output_failed
import musicpi.shared.generated.resources.error_output_no_answer

/** What the radio screen shows. */
data class RadioUiState(
    /** The last answer, or null before the first one. */
    val playback: Playback? = null,
    val reachable: Boolean = true,
    /** Outputs with a command on its way, by [RadioOutput.key]. */
    val busy: Set<String> = emptySet(),
    /** Why the last command failed, or null. */
    val error: UiText? = null,
    /**
     * Favorites being added (true) or removed (false), by key, until the Pi has done it: the stars show the wanted
     * state at once.
     */
    val favoriteChanges: Map<String, Boolean> = emptyMap(),
    /** The favorites' order as the user arranged it, by agent, until the Pi has carried out every move. */
    val favoriteOrders: Map<String, List<String>> = emptyMap(),
) {
    /** [output]'s favorites, in the order the user arranged them while moves are on their way. */
    fun favorites(output: RadioOutput): List<Station> = output.favorites.inOrder(favoriteOrders[output.agent.agentId])

    /** Whether [key] is a favorite of [output], counting changes on their way. */
    fun isFavorite(output: RadioOutput, key: String?): Boolean =
        key != null && (favoriteChanges[key] ?: (key in output.favoriteKeys))
}

/** Keeps the radio players up to date while the screen is visible and sends what the user chooses. */
class RadioViewModel(private val api: RoomsApi) : ViewModel() {
    private val _state = MutableStateFlow(RadioUiState())
    val state: StateFlow<RadioUiState> = _state.asStateFlow()

    /**
     * Runs until cancelled; the caller runs it only while the screen is visible. Loads again when the Pi reports a
     * radio change, at most every [MIN_REFRESH_MS]; without the event stream, every [FALLBACK_REFRESH_MS].
     */
    suspend fun follow() {
        while (true) {
            refresh()
            try {
                // Filtered before conflating, so a rooms change cannot replace a waiting radio change.
                api.changes().filter { it != PiChange.Rooms }.conflate().collect {
                    refresh()
                    // Several changes in a row (a station change brings a new station, then its song) are loaded
                    // together. Changes made in the app are loaded right after the command (see send).
                    delay(MIN_REFRESH_MS)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No event stream: load now and then, and try the stream again.
                delay(FALLBACK_REFRESH_MS)
            }
        }
    }

    private suspend fun refresh() {
        try {
            val playback = api.playback()
            _state.update { it.copy(playback = playback, reachable = true) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _state.update { it.copy(reachable = false) }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    /** Sends [command] and follows it until the Pi has carried it out (or refused it). */
    fun send(output: RadioOutput, command: RadioCommand) {
        if (output.key in _state.value.busy) return
        _state.update { it.copy(busy = it.busy + output.key, error = null) }
        viewModelScope.launch {
            try {
                val status = followed(output) { current -> api.send(current, command, newKey()) }
                if (status != "applied") {
                    _state.update { it.copy(error = uiText(Res.string.error_output_failed, output.output.label, status)) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(error = uiText(Res.string.error_output_no_answer, output.output.label)) }
            } finally {
                try {
                    refresh()
                    untilSwitched(output.key)
                } finally {
                    _state.update { it.copy(busy = it.busy - output.key) }
                }
            }
        }
    }

    /**
     * After a station change the Pi may still report MPD playing the previous station: keeps the card busy until the
     * new one plays, at most [SWITCH_LIMIT_MS], so it then shows the new station's song right away.
     */
    private suspend fun untilSwitched(key: String) {
        var waited = 0L
        while (waited < SWITCH_LIMIT_MS && _state.value.playback?.outputs?.firstOrNull { it.key == key }?.switching == true) {
            delay(SWITCH_POLL_MS)
            waited += SWITCH_POLL_MS
            refresh()
        }
    }

    /** Adds or removes a favorite of [output]'s agent and follows it until the Pi has done it (or refused it). */
    fun editFavorite(output: RadioOutput, edit: FavoriteEdit) {
        if (edit.key in _state.value.favoriteChanges) return
        _state.update { it.copy(favoriteChanges = it.favoriteChanges + (edit.key to (edit is FavoriteEdit.Add)), error = null) }
        viewModelScope.launch {
            sendFavoriteEdit(output, edit)
            // The star keeps the wanted state until the new list is there, then shows what the Pi has.
            _state.update { it.copy(favoriteChanges = it.favoriteChanges - edit.key) }
        }
    }

    /**
     * Moves favorite [key] of [output]'s agent to [index]. [order] is the whole list as the user arranged it; it is
     * shown until the Pi has carried out every move.
     */
    fun moveFavorite(output: RadioOutput, key: String, index: Int, order: List<String>) {
        val agent = output.agent.agentId
        movesWaiting[agent] = (movesWaiting[agent] ?: 0) + 1
        _state.update { it.copy(favoriteOrders = it.favoriteOrders + (agent to order), error = null) }
        viewModelScope.launch {
            sendFavoriteEdit(output, FavoriteEdit.Move(key, index))
            val left = (movesWaiting[agent] ?: 1) - 1
            movesWaiting[agent] = left
            if (left == 0) _state.update { it.copy(favoriteOrders = it.favoriteOrders - agent) }
        }
    }

    // Moves per agent that the Pi has not carried out yet; only touched on the main thread.
    private val movesWaiting = mutableMapOf<String, Int>()

    // One favorites edit at a time, each with the revisions of the list the previous one left: edits sent at once
    // would all name the same revisions, and all but the first would be refused.
    private val favoritesOrder = Mutex()

    private suspend fun sendFavoriteEdit(shown: RadioOutput, edit: FavoriteEdit) = favoritesOrder.withLock {
        try {
            val output = _state.value.playback?.outputs?.firstOrNull { it.key == shown.key } ?: shown
            val status = followed(output) { current -> api.editFavorites(current, edit, newKey()) }
            if (status != "applied") _state.update { it.copy(error = uiText(Res.string.error_favorites_failed, status)) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _state.update { it.copy(error = uiText(Res.string.error_favorites_no_answer)) }
        } finally {
            refresh()
        }
    }

    /**
     * Submits an operation for [shown] and follows it until it is finished. A 409 means something changed since the
     * screen was drawn: it is tried again with what the Pi has now.
     */
    private suspend fun followed(shown: RadioOutput, submit: suspend (RadioOutput) -> Operation): String {
        var output = shown
        repeat(3) { attempt ->
            val operation = try {
                submit(output)
            } catch (e: ClientRequestException) {
                // 409: something changed since the screen was drawn. Try again with what the Pi has now.
                if (e.response.status.value != 409 || attempt == 2) throw e
                output = api.playback().outputs.firstOrNull { it.key == shown.key } ?: throw e
                return@repeat
            }
            var status = operation.status
            var waited = 0L
            while (status !in finishedStates && waited < FOLLOW_LIMIT_MS) {
                delay(POLL_MS)
                waited += POLL_MS
                status = api.operation(output.agent.agentId, operation.id).status
            }
            return if (status in finishedStates) status else "outcome_unknown"
        }
        return "outcome_unknown"
    }

    /** Stations on TuneIn, or an explanation why there are none. */
    suspend fun search(query: String): Result<List<FoundStation>> = try {
        Result.success(api.searchStations(query.trim()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override fun onCleared() = api.close()

    private companion object {
        const val MIN_REFRESH_MS = 1_000L
        const val FALLBACK_REFRESH_MS = 10_000L
        const val POLL_MS = 1_000L
        const val FOLLOW_LIMIT_MS = 30_000L
        const val SWITCH_POLL_MS = 300L
        const val SWITCH_LIMIT_MS = 6_000L

        /** 16 to 128 letters, digits, `_` or `-`, as the Pi requires. */
        fun newKey(): String = "app-" + List(24) { "abcdefghijklmnopqrstuvwxyz0123456789"[Random.nextInt(36)] }.joinToString("")
    }
}
