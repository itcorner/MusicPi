package com.example.musicpi

import kotlinx.serialization.Serializable

/** One room, with the same fields as a zone in the Pi's `GET /api/rooms` response. */
@Serializable
data class Zone(
    val controller: Int,
    val zone: Int,
    val name: String,
    val power: Boolean,
    val source: Int,
    val volume: Int,
)

/** Sample data for previews and tests. */
val fakeZones = listOf(
    Zone(controller = 1, zone = 1, name = "Living Room", power = true, source = 1, volume = 20),
    Zone(controller = 1, zone = 2, name = "Kitchen", power = false, source = 1, volume = 34),
    Zone(controller = 1, zone = 3, name = "Bathroom", power = true, source = 2, volume = 12),
)
