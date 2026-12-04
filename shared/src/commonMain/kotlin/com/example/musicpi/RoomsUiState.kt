package com.example.musicpi

/** A change the user made that the server has not confirmed yet. */
class PendingChange(val zone: Zone, val apply: (Zone) -> Zone)

/** What the screen shows. It never changes; every event creates a new one. */
data class RoomsUiState(
    /** The last answer from the server, or null before the first one. */
    val rooms: Rooms? = null,
    val pending: List<PendingChange> = emptyList(),
    val serverReachable: Boolean = true,
    /** Why the last command failed, or null. */
    val commandError: String? = null,
) {
    /** The server's zones with the pending changes on top, so a control stays where the user put it. */
    val zones: List<Zone>
        get() = pending.fold(rooms?.zones.orEmpty()) { zones, change ->
            zones.map { if (it.controller == change.zone.controller && it.zone == change.zone.zone) change.apply(it) else it }
        }

    /** Answers can arrive out of order; an older one must not replace a newer one. */
    fun received(answer: Rooms): RoomsUiState {
        val outdated = rooms != null && answer.epoch == rooms.epoch && answer.revision < rooms.revision
        return copy(rooms = if (outdated) rooms else answer, serverReachable = true)
    }
}
