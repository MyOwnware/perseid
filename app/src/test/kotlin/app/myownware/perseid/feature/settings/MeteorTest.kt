package app.myownware.perseid.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeteorTest {
    @Test
    fun aMeteorFallsDownAndToTheLeftThenFades() {
        val start = checkNotNull(meteorFlight(0.1f, 0.8f))
        val later = checkNotNull(meteorFlight(0.9f, 0.8f))
        assertTrue(later.y > start.y)
        assertTrue(later.x < start.x)
        assertEquals(1f, start.alpha)
        assertTrue(later.alpha < 1f)
    }

    @Test
    fun aMeteorIsHiddenOutsideItsFlight() {
        assertNull(meteorFlight(-0.1f, 0.5f))
        assertNull(meteorFlight(1f, 0.5f))
    }

    @Test
    fun everyMeteorAppearsAgainAndStartsInsideTheStrip() {
        for (index in 0 until 3) {
            assertNotNull((0L until 6_000L step 50).firstNotNullOfOrNull { meteorAt(it, index) })
        }
        val seen = (0L until 30_000L step 50).mapNotNull { meteorAt(it, 0) }
        assertTrue(seen.all { it.x in -0.5f..1f })
        assertEquals(meteorAt(1_234, 1), meteorAt(1_234, 1))
    }
}
