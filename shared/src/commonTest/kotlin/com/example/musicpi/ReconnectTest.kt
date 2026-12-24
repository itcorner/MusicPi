package com.example.musicpi

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ReconnectTest {
    /** Follows the dialog for [connection] and returns what it showed so far, as a list that keeps growing. */
    private fun TestScope.dialog(connection: MutableStateFlow<Connection>): List<Boolean> {
        val shown = mutableListOf<Boolean>()
        backgroundScope.launch { reconnectDialogShown(connection, testScheduler.timeSource).collect { shown += it } }
        runCurrent()
        return shown
    }

    @Test
    fun aPiThatAnswersAtTheSecondAttemptDoesNotFlashTheDialog() = runTest {
        val connection = MutableStateFlow(Connection.Checking)
        val shown = dialog(connection)
        advanceTimeBy(100)
        connection.value = Connection.Unreachable
        advanceTimeBy(300)
        connection.value = Connection.Connected
        advanceTimeBy(5_000)
        assertEquals(listOf(false), shown)
    }

    @Test
    fun aPiThatDoesNotAnswerShowsTheDialogHalfASecondAfterTheConnectionWasLost() = runTest {
        val connection = MutableStateFlow(Connection.Checking)
        val shown = dialog(connection)
        advanceTimeBy(200)
        connection.value = Connection.Unreachable
        advanceTimeBy(299)
        assertEquals(listOf(false), shown)
        advanceTimeBy(2)
        assertEquals(listOf(false, true), shown)
    }

    @Test
    fun checkingShowsTheDialogAfterASecond() = runTest {
        val connection = MutableStateFlow(Connection.Checking)
        val shown = dialog(connection)
        advanceTimeBy(999)
        assertEquals(listOf(false), shown)
        advanceTimeBy(2)
        assertEquals(listOf(false, true), shown)
    }

    @Test
    fun theDialogStaysUntilThePiAnswersThenWaitsAgain() = runTest {
        val connection = MutableStateFlow(Connection.Unreachable)
        val shown = dialog(connection)
        advanceTimeBy(501)
        // Checked again, which takes a moment: the dialog does not close and open again meanwhile.
        connection.value = Connection.Checking
        advanceTimeBy(100)
        connection.value = Connection.Unreachable
        advanceTimeBy(100)
        assertEquals(listOf(false, true), shown)
        connection.value = Connection.Connected
        runCurrent()
        assertEquals(listOf(false, true, false), shown)
        connection.value = Connection.Unreachable
        advanceTimeBy(400)
        assertEquals(listOf(false, true, false), shown)
        advanceTimeBy(101)
        assertEquals(listOf(false, true, false, true), shown)
    }
}
