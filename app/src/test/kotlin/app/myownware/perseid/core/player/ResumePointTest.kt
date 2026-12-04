package app.myownware.perseid.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResumePointTest {
    @Test
    fun keepsTheSpotInTheMiddleOfAFile() {
        assertEquals(754_000L, resumePoint(positionMs = 754_000, durationMs = 3_600_000))
    }

    @Test
    fun startsOverWhenBarelyStarted() {
        assertEquals(0L, resumePoint(positionMs = 2_000, durationMs = 3_600_000))
    }

    @Test
    fun countsTheLastSecondsAsFinished() {
        assertNull(resumePoint(positionMs = 3_596_000, durationMs = 3_600_000))
        assertNull(resumePoint(positionMs = 3_600_000, durationMs = 3_600_000))
    }

    @Test
    fun keepsTheSpotWhenTheDurationIsUnknown() {
        assertEquals(90_000L, resumePoint(positionMs = 90_000, durationMs = Long.MIN_VALUE + 1))
    }
}
