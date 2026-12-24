package pl.patrykp.wiatrowka

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import pl.patrykp.wiatrowka.training.HitPoint
import pl.patrykp.wiatrowka.training.TargetAnalysis

class TargetAnalysisTest {

    @Test
    fun symmetricGroupHasZeroOffsetAndKnownSpread() {
        val points = listOf(
            HitPoint(90f, 100f),
            HitPoint(110f, 100f),
            HitPoint(100f, 90f),
            HitPoint(100f, 110f),
        )
        val result = TargetAnalysis.analyze(
            points = points,
            centerXPx = 100f,
            centerYPx = 100f,
            pixelsPerMm = 2.0,
            distanceMeters = 25,
            targetRadiusMm = 85.0,
        )
        assertNotNull(result)
        result!!
        assertEquals(4, result.hitCount)
        assertEquals(0.0, result.offsetXMm, 0.001)
        assertEquals(0.0, result.offsetYMm, 0.001)
        assertEquals(5.0, result.meanSpreadMm, 0.001)
        assertEquals(10.0, result.maxSpreadMm, 0.001)
        assertEquals(0, result.correction.verticalClicks)
        assertEquals(0, result.correction.horizontalClicks)
    }

    @Test
    fun shiftedGroupReportsOffsetAndCorrection() {
        val points = listOf(
            HitPoint(136f, 64f),
            HitPoint(144f, 64f),
        )
        val result = TargetAnalysis.analyze(
            points = points,
            centerXPx = 100f,
            centerYPx = 100f,
            pixelsPerMm = 2.0,
            distanceMeters = 25,
            targetRadiusMm = 85.0,
        )
        assertNotNull(result)
        result!!
        assertEquals(20.0, result.offsetXMm, 0.001)
        assertEquals(18.0, result.offsetYMm, 0.001)
        assertEquals(-10, result.correction.verticalClicks)
        assertEquals(-11, result.correction.horizontalClicks)
    }

    @Test
    fun emptyPointsGiveNull() {
        val result = TargetAnalysis.analyze(
            points = emptyList(),
            centerXPx = 100f,
            centerYPx = 100f,
            pixelsPerMm = 2.0,
            distanceMeters = 25,
            targetRadiusMm = 85.0,
        )
        assertNull(result)
    }

    @Test
    fun pixelsPerMmFromCalibration() {
        assertEquals(2.0, TargetAnalysis.pixelsPerMm(340.0, 170.0), 0.001)
        assertEquals(0.0, TargetAnalysis.pixelsPerMm(340.0, 0.0), 0.001)
    }

    @Test
    fun scoreDecreasesWithDistanceFromCenter() {
        val near = TargetAnalysis.analyze(
            points = listOf(HitPoint(100f, 100f)),
            centerXPx = 100f,
            centerYPx = 100f,
            pixelsPerMm = 1.0,
            distanceMeters = 25,
            targetRadiusMm = 100.0,
        )
        val far = TargetAnalysis.analyze(
            points = listOf(HitPoint(190f, 100f)),
            centerXPx = 100f,
            centerYPx = 100f,
            pixelsPerMm = 1.0,
            distanceMeters = 25,
            targetRadiusMm = 100.0,
        )
        assertEquals(10, near!!.score)
        assertEquals(1, far!!.score)
    }
}
