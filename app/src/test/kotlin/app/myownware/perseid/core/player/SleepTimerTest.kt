package app.myownware.perseid.core.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val player = FakeTarget()
    private val published = mutableListOf<Long>()
    private val timer = SleepTimer(scope, player, { published += it }, clock = { 1_000 }, minuteMs = 10)

    @After
    fun stop() = scope.cancel()

    @Test
    fun pausesWhenTheMinutesRunOut() =
        runBlocking {
            timer.set(2)
            assertEquals(1_020L, published.last())

            delay(200)

            assertEquals(1, player.pauses)
            assertEquals(SLEEP_OFF, published.last())
        }

    @Test
    fun endOfFilePausesThroughThePlayerInsteadOfACountdown() =
        runBlocking {
            timer.set(SLEEP_END_OF_FILE)
            assertTrue(player.atEnd)
            assertEquals(SLEEP_END_OF_FILE, published.last())

            delay(100)
            assertEquals(0, player.pauses)

            timer.cancel()
            assertFalse(player.atEnd)
            assertEquals(SLEEP_OFF, published.last())
        }

    @Test
    fun aNewChoiceReplacesTheRunningTimer() =
        runBlocking {
            timer.set(SLEEP_END_OF_FILE)
            timer.set(5)
            assertFalse(player.atEnd)

            timer.set(SLEEP_OFF)
            delay(150)

            assertEquals(0, player.pauses)
            assertEquals(SLEEP_OFF, published.last())
        }

    private class FakeTarget : SleepTarget {
        var pauses = 0
        var atEnd = false

        override fun pause() {
            pauses++
        }

        override fun pauseAtEndOfFile(enabled: Boolean) {
            atEnd = enabled
        }
    }
}
