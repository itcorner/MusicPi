package com.example.musicpi

/** Names one room on the Pi. Room names can change, the controller and zone number do not. */
val Zone.key: String get() = "$controller-$zone"

/**
 * The rooms in the order the user arranged them on this phone. Rooms that are not in [order] (new ones, or all of
 * them before the user arranged anything) follow in the Pi's order; keys of rooms that are gone are skipped.
 */
fun List<Zone>.inOrder(order: List<String>): List<Zone> {
    val position = order.withIndex().associate { (index, key) -> key to index }
    // sortedBy keeps the Pi's order among rooms with the same position, so the unlisted ones stay as the Pi has them.
    return sortedBy { position[it.key] ?: Int.MAX_VALUE }
}

/** [keys] with the room at [from] moved to [to]. */
fun moved(keys: List<String>, from: Int, to: Int): List<String> =
    keys.toMutableList().apply { add(to, removeAt(from)) }
