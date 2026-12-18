package pl.patrykp.wiatrowka

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.patrykp.wiatrowka.data.Geo
import pl.patrykp.wiatrowka.data.ShootingPlace
import pl.patrykp.wiatrowka.target.BleTarget

class GeoTest {

    @Test
    fun destinationMovesNorth() {
        val point = Geo.destination(53.3372, 15.0447, 0.0, 1000.0)
        assertTrue(point.first > 53.3372)
        assertEquals(15.0447, point.second, 0.001)
    }

    @Test
    fun sectorStartsAndEndsAtPlace() {
        val place = ShootingPlace(
            id = "1",
            name = "Test",
            latitude = 53.3372,
            longitude = 15.0447,
            directionDegrees = 90,
            sectorRangeMeters = 80,
            sectorWidthDegrees = 30,
        )
        val points = Geo.sectorPoints(place)
        assertEquals(Pair(53.3372, 15.0447), points.first())
        assertEquals(Pair(53.3372, 15.0447), points.last())
        assertTrue(points.size > 5)
    }

    @Test
    fun parsesHitEvent() {
        val event = BleTarget.parseHitEvent("HIT;12;1840;53210")
        assertNotNull(event)
        assertEquals(12, event?.sequence)
        assertEquals(1840, event?.peak)
        assertEquals(53210L, event?.deviceMillis)
        assertNull(BleTarget.parseHitEvent("HELLO"))
    }
}
