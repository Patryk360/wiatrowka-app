package pl.patrykp.wiatrowka

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.patrykp.wiatrowka.training.ScopeClicks

class ScopeClicksTest {

    @Test
    fun mmPerClickAt25Meters() {
        assertEquals(1.818, ScopeClicks.mmPerClick(25), 0.01)
    }

    @Test
    fun mmPerClickScalesWithDistance() {
        assertEquals(3.636, ScopeClicks.mmPerClick(50), 0.01)
        assertEquals(0.727, ScopeClicks.mmPerClick(10), 0.01)
    }

    @Test
    fun groupAboveCenterNeedsDownClicks() {
        val correction = ScopeClicks.correction(
            offsetXMm = 0.0,
            offsetYMm = 18.18,
            distanceMeters = 25,
        )
        assertEquals(-10, correction.verticalClicks)
        assertEquals("10 klików w dół", correction.verticalLabel)
    }

    @Test
    fun groupLeftOfCenterNeedsRightClicks() {
        val correction = ScopeClicks.correction(
            offsetXMm = -18.18,
            offsetYMm = 0.0,
            distanceMeters = 25,
        )
        assertEquals(10, correction.horizontalClicks)
        assertEquals("10 klików w prawo", correction.horizontalLabel)
    }

    @Test
    fun centeredGroupNeedsNoCorrection() {
        val correction = ScopeClicks.correction(0.0, 0.0, 25)
        assertEquals(0, correction.verticalClicks)
        assertEquals(0, correction.horizontalClicks)
    }
}
