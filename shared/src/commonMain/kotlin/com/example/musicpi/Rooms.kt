package com.example.musicpi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Everything the app shows, as returned by `GET /api/rooms` and by every command. */
@Serializable
data class Rooms(
    val zones: List<Zone> = emptyList(),
    val inputs: List<Input> = emptyList(),
    @SerialName("config_required") val configRequired: Boolean = false,
    @SerialName("backend_status") val controllerStatus: ControllerStatus? = null,
    /** Counts up with every change; starts again when [epoch] changes, which is when the server restarts. */
    val revision: Int = 0,
    val epoch: String = "",
)

/** Whether the Pi can talk to the Russound controller. */
@Serializable
data class ControllerStatus(val connected: Boolean = true, val message: String = "")
