package pl.patrykp.wiatrowka

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.patrykp.wiatrowka.ballistics.BallisticInput
import pl.patrykp.wiatrowka.ballistics.Ballistics

class BallisticsTest {

    private val baseInput = BallisticInput(
        muzzleVelocity = 250.0,
        massGrams = 0.547,
        ballisticCoefficient = 0.021,
        maxDistanceMeters = 100,
        windSpeedKmh = 0.0,
        windAngleDegrees = 90.0,
        sightHeightMm = 40.0,
        zeroDistanceMeters = 25,
    )

    @Test
    fun muzzleEnergyMatchesFormula() {
        val energy = Ballistics.energyJoules(0.547, 250.0)
        assertEquals(17.09, energy, 0.05)
    }

    @Test
    fun velocityDecaysWithDistance() {
        val velocity50 = Ballistics.velocityAt(baseInput, 50.0)
        assertEquals(219.3, velocity50, 1.5)
        val velocity100 = Ballistics.velocityAt(baseInput, 100.0)
        assertTrue(velocity100 < velocity50)
        assertTrue(velocity100 > 150.0)
    }

    @Test
    fun dropIsZeroAtZeroDistance() {
        val row = Ballistics.computeRow(baseInput, 25.0)
        assertEquals(0.0, row.dropCm, 0.05)
    }

    @Test
    fun dropBeyondZeroIsNegative() {
        val row = Ballistics.computeRow(baseInput, 50.0)
        assertTrue(row.dropCm < -6.0)
        assertTrue(row.dropCm > -9.0)
        assertTrue(row.dropMoa < 0.0)
        assertTrue(row.dropMil < 0.0)
    }

    @Test
    fun pelletIsAboveLineOfSightBeforeZero() {
        val row = Ballistics.computeRow(baseInput, 21.0)
        assertTrue(row.dropCm > 0.0)
        assertTrue(row.dropMoa > 0.0)
    }

    @Test
    fun pelletStartsBelowLineOfSight() {
        val row = Ballistics.computeRow(baseInput, 10.0)
        assertTrue(row.dropCm < 0.0)
    }

    @Test
    fun crosswindPushesPelletSideways() {
        val windy = baseInput.copy(windSpeedKmh = 10.0, windAngleDegrees = 90.0)
        val row = Ballistics.computeRow(windy, 50.0)
        assertTrue(row.windDriftCm > 2.0)
        assertTrue(row.windDriftCm < 6.0)
    }

    @Test
    fun headwindGivesNoDrift() {
        val headwind = baseInput.copy(windSpeedKmh = 10.0, windAngleDegrees = 0.0)
        val row = Ballistics.computeRow(headwind, 50.0)
        assertEquals(0.0, row.windDriftCm, 0.001)
    }

    @Test
    fun tableCoversRangeInFiveMeterSteps() {
        val rows = Ballistics.computeTable(baseInput)
        assertEquals(21, rows.size)
        assertEquals(0, rows.first().distanceMeters)
        assertEquals(100, rows.last().distanceMeters)
        assertEquals(5, rows[1].distanceMeters)
    }

    @Test
    fun grainConversionRoundTrips() {
        val grams = Ballistics.grainsToGrams(8.44)
        assertEquals(0.547, grams, 0.001)
        assertEquals(8.44, Ballistics.gramsToGrains(grams), 0.01)
    }

    @Test
    fun holdoverTextAsksToAimAboveBeyondZero() {
        val row = Ballistics.computeRow(baseInput, 50.0)
        val text = Ballistics.holdoverText(row)
        assertTrue(text.contains("nad cel"))
    }
}
