package com.example.musicpi

import kotlin.test.Test
import kotlin.test.assertEquals

class RoomOrderTest {
    private val living = fakeZones[0] // 1-1
    private val kitchen = fakeZones[1] // 1-2
    private val bathroom = fakeZones[2] // 1-3

    @Test
    fun withoutAnOrderThePisOrderStays() {
        assertEquals(fakeZones, fakeZones.inOrder(emptyList()))
    }

    @Test
    fun arrangedRoomsComeInTheSavedOrder() {
        assertEquals(listOf(bathroom, living, kitchen), fakeZones.inOrder(listOf("1-3", "1-1", "1-2")))
    }

    @Test
    fun newRoomsFollowInThePisOrder() {
        assertEquals(listOf(bathroom, living, kitchen), fakeZones.inOrder(listOf("1-3")))
    }

    @Test
    fun roomsThatAreGoneAreSkipped() {
        assertEquals(listOf(kitchen, living, bathroom), fakeZones.inOrder(listOf("2-5", "1-2")))
    }

    @Test
    fun movesARoomUpAndDown() {
        val keys = listOf("1-1", "1-2", "1-3")
        assertEquals(listOf("1-3", "1-1", "1-2"), moved(keys, from = 2, to = 0))
        assertEquals(listOf("1-2", "1-1", "1-3"), moved(keys, from = 0, to = 1))
    }
}
