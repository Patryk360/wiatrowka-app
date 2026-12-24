package pl.patrykp.wiatrowka

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.patrykp.wiatrowka.data.ShootingSession
import pl.patrykp.wiatrowka.stats.Stats
import pl.patrykp.wiatrowka.stats.StatsFilter

class StatsTest {

    private fun session(
        id: String,
        dateMillis: Long,
        hits: Int,
        misses: Int,
        rifle: String = "HW30",
        pellet: String = "Exact",
        distance: Int = 25,
        spread: Double? = null,
    ): ShootingSession {
        return ShootingSession(
            id = id,
            dateMillis = dateMillis,
            distanceMeters = distance,
            rifle = rifle,
            pellet = pellet,
            hits = hits,
            misses = misses,
            meanSpreadMm = spread,
        )
    }

    private val sessions = listOf(
        session("1", 3000L, 8, 2, spread = 12.0),
        session("2", 1000L, 5, 5, spread = 20.0),
        session("3", 2000L, 9, 1, rifle = "PCP", distance = 50, spread = 8.0),
    )

    @Test
    fun seriesIsSortedByDate() {
        val points = Stats.series(sessions, StatsFilter())
        assertEquals(listOf("2", "3", "1"), points.map { point -> point.sessionId })
    }

    @Test
    fun accuracyPerSession() {
        assertEquals(50.0, Stats.accuracy(sessions[1]), 0.001)
        assertEquals(90.0, Stats.accuracy(sessions[2]), 0.001)
    }

    @Test
    fun summaryAveragesAreShotWeighted() {
        val summary = Stats.summary(sessions, StatsFilter())
        assertEquals(3, summary.sessionCount)
        assertEquals(30, summary.totalShots)
        assertEquals(22 * 100.0 / 30, summary.averageAccuracyPercent, 0.001)
        assertEquals(90.0, summary.bestAccuracyPercent, 0.001)
        assertEquals((12.0 + 20.0 + 8.0) / 3, summary.averageSpreadMm!!, 0.001)
    }

    @Test
    fun filterByRifle() {
        val filtered = Stats.applyFilter(sessions, StatsFilter(rifle = "PCP"))
        assertEquals(1, filtered.size)
        assertEquals("3", filtered.first().id)
    }

    @Test
    fun filterByDistanceAndPellet() {
        val filtered = Stats.applyFilter(
            sessions,
            StatsFilter(pellet = "Exact", distanceMeters = 25),
        )
        assertEquals(2, filtered.size)
    }

    @Test
    fun summaryWithoutSpreadDataHasNullSpread() {
        val plain = listOf(session("9", 1000L, 3, 1))
        val summary = Stats.summary(plain, StatsFilter())
        assertNull(summary.averageSpreadMm)
    }

    @Test
    fun emptySummaryIsZeroed() {
        val summary = Stats.summary(emptyList(), StatsFilter())
        assertEquals(0, summary.sessionCount)
        assertEquals(0.0, summary.averageAccuracyPercent, 0.001)
    }

    @Test
    fun filterOptionListsAreDistinct() {
        assertEquals(listOf("HW30", "PCP"), Stats.rifleNames(sessions))
        assertEquals(listOf(25, 50), Stats.distances(sessions))
    }
}
