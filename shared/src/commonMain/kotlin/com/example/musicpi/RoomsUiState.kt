package com.example.musicpi

import kotlin.time.ComparableTimeMark

/** A change the user made that the server has not confirmed yet. */
class PendingChange(val zone: Zone, val apply: (Zone) -> Zone)

/** Whether the Pi answers. */
enum class Connection {
    /** Not known yet: the app has just started or come back, and the Pi has not answered since. */
    Checking,
    Connected,
    Unreachable,
}

/** What the screen shows. It never changes; every event creates a new one. */
data class RoomsUiState(
    /** The last answer from the server, or null before the first one. */
    val rooms: Rooms? = null,
    val pending: List<PendingChange> = emptyList(),
    /** Until the Pi answers, what is shown is only how it was: the controls are locked behind the reconnect dialog. */
    val connection: Connection = Connection.Checking,
    /**
     * Since when the Pi has not answered, or null while it does. Kept here rather than in the screen, so that a look
     * at the settings does not start the count again.
     */
    val unreachableSince: ComparableTimeMark? = null,
    /** Why the last command failed, or null. */
    val commandError: UiText? = null,
) {
    /** The server's zones with the pending changes on top, so a control stays where the user put it. */
    val zones: List<Zone>
        get() = pending.fold(rooms?.zones.orEmpty()) { zones, change ->
            zones.map { if (it.controller == change.zone.controller && it.zone == change.zone.zone) change.apply(it) else it }
        }

    /** Answers can arrive out of order; an older one must not replace a newer one. */
    fun received(answer: Rooms): RoomsUiState {
        val outdated = rooms != null && answer.epoch == rooms.epoch && answer.revision < rooms.revision
        return copy(rooms = if (outdated) rooms else answer, connection = Connection.Connected, unreachableSince = null)
    }

    /** The Pi did not answer; the time without an answer counts from the first time, at [now]. */
    fun noAnswer(now: ComparableTimeMark): RoomsUiState =
        copy(connection = Connection.Unreachable, unreachableSince = unreachableSince ?: now)
}
