package app.myownware.perseid.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SleepLabelTest {
    @Test
    fun minutesLeftRoundUpSoTheLastMinuteStillShows() {
        assertEquals(15L, sleepMinutesLeft(ends = 900_000, now = 0))
        assertEquals(1L, sleepMinutesLeft(ends = 900_000, now = 899_000))
        assertEquals(2L, sleepMinutesLeft(ends = 90_000, now = 0))
        assertEquals(0L, sleepMinutesLeft(ends = 1_000, now = 5_000))
    }
}
