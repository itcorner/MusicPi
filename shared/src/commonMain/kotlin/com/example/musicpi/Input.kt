package com.example.musicpi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A source the rooms can play, from `inputs` in the Pi's `GET /api/rooms` response. */
@Serializable
data class Input(
    val id: Int,
    /** What the user sees, such as the station currently playing (`display_name` in the API). */
    @SerialName("display_name") val displayName: String,
)

/** Sample data for previews and tests. */
val fakeInputs = listOf(
    Input(id = 1, displayName = "Radio 88.6"),
    Input(id = 2, displayName = "Jazz Radio"),
    Input(id = 3, displayName = "TV"),
)
