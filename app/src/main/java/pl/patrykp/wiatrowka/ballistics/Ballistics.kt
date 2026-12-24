package pl.patrykp.wiatrowka.ballistics

import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tan

data class TypicalPellet(
    val name: String,
    val caliberMm: Double,
    val massGrams: Double,
    val ballisticCoefficient: Double,
)

data class BallisticInput(
    val muzzleVelocity: Double,
    val massGrams: Double,
    val ballisticCoefficient: Double,
    val maxDistanceMeters: Int,
    val windSpeedKmh: Double,
    val windAngleDegrees: Double,
    val sightHeightMm: Double,
    val zeroDistanceMeters: Int,
)

data class BallisticRow(
    val distanceMeters: Int,
    val velocity: Double,
    val energyJoules: Double,
    val dropCm: Double,
    val dropMoa: Double,
    val dropMil: Double,
    val windDriftCm: Double,
    val timeSeconds: Double,
)

object Ballistics {

    val typicalPellets = listOf(
        TypicalPellet("JSB Exact Diabolo 4,50", 4.5, 0.547, 0.0210),
        TypicalPellet("JSB Exact Heavy 4,52", 4.5, 0.670, 0.0230),
        TypicalPellet("JSB Exact RS 4,52", 4.5, 0.475, 0.0180),
        TypicalPellet("H&N Field Target Trophy 4,50", 4.5, 0.570, 0.0210),
        TypicalPellet("H&N Baracuda Match 4,50", 4.5, 0.690, 0.0240),
        TypicalPellet("RWS Superdome 4,50", 4.5, 0.540, 0.0160),
        TypicalPellet("JSB Exact 5,50", 5.5, 1.030, 0.0280),
        TypicalPellet("H&N Baracuda 5,50", 5.5, 1.370, 0.0300),
        TypicalPellet("Śrut płaski treningowy 4,50", 4.5, 0.500, 0.0100),
    )

    const val GRAIN_TO_GRAM = 0.06479891

    fun grainsToGrams(grains: Double): Double = grains * GRAIN_TO_GRAM

    fun gramsToGrains(grams: Double): Double = grams / GRAIN_TO_GRAM

    fun dragConstant(ballisticCoefficient: Double): Double {
        val safeBc = ballisticCoefficient.coerceAtLeast(0.001)
        return 0.000055 / safeBc
    }

    fun velocityAt(input: BallisticInput, distanceMeters: Double): Double {
        return input.muzzleVelocity * exp(-dragConstant(input.ballisticCoefficient) * distanceMeters)
    }

    fun energyJoules(massGrams: Double, velocity: Double): Double {
        return 0.5 * (massGrams / 1000.0) * velocity * velocity
    }

    fun flightTime(input: BallisticInput, distanceMeters: Double): Double {
        val decay = dragConstant(input.ballisticCoefficient)
        if (decay < 1e-9) {
            return distanceMeters / input.muzzleVelocity
        }
        return (exp(decay * distanceMeters) - 1.0) / (decay * input.muzzleVelocity)
    }

    fun computeTable(input: BallisticInput): List<BallisticRow> {
        val rows = mutableListOf<BallisticRow>()
        val step = 5
        var distance = 0
        while (distance <= input.maxDistanceMeters) {
            rows.add(computeRow(input, distance.toDouble()))
            distance += step
        }
        if (input.maxDistanceMeters % step != 0) {
            rows.add(computeRow(input, input.maxDistanceMeters.toDouble()))
        }
        return rows
    }

    fun computeRow(input: BallisticInput, distanceMeters: Double): BallisticRow {
        val velocity = velocityAt(input, distanceMeters)
        val time = flightTime(input, distanceMeters)
        val dropBoreMeters = 0.5 * GRAVITY * time * time
        val zeroTime = flightTime(input, input.zeroDistanceMeters.toDouble())
        val zeroDropBoreMeters = 0.5 * GRAVITY * zeroTime * zeroTime
        val sightMeters = input.sightHeightMm / 1000.0
        val launchAngle = atan((zeroDropBoreMeters + sightMeters) / input.zeroDistanceMeters)
        val heightAtDistance = distanceMeters * tan(launchAngle) - dropBoreMeters
        val dropRelativeMeters = sightMeters - heightAtDistance
        val dropCm = -dropRelativeMeters * 100.0
        val angleRadians = if (distanceMeters > 0.0) {
            atan(kotlin.math.abs(dropRelativeMeters) / distanceMeters) *
                if (dropRelativeMeters < 0.0) 1.0 else -1.0
        } else {
            0.0
        }
        val dropMoa = angleRadians * MOA_PER_RADIAN
        val dropMil = angleRadians * MIL_PER_RADIAN
        val crosswind = input.windSpeedKmh / 3.6 * sin(input.windAngleDegrees * Math.PI / 180.0)
        val lagTime = time - distanceMeters / input.muzzleVelocity
        val driftMeters = crosswind * lagTime
        return BallisticRow(
            distanceMeters = distanceMeters.toInt(),
            velocity = velocity,
            energyJoules = energyJoules(input.massGrams, velocity),
            dropCm = dropCm,
            dropMoa = dropMoa,
            dropMil = dropMil,
            windDriftCm = driftMeters * 100.0,
            timeSeconds = time,
        )
    }

    fun holdoverText(row: BallisticRow): String {
        return when {
            row.distanceMeters == 0 -> "—"
            row.dropCm < -0.05 -> "celuj %.1f cm nad cel (%.1f MOA / %.2f mil)".format(
                -row.dropCm,
                -row.dropMoa,
                -row.dropMil,
            )
            row.dropCm > 0.05 -> "celuj %.1f cm pod cel (%.1f MOA / %.2f mil)".format(
                row.dropCm,
                row.dropMoa,
                row.dropMil,
            )
            else -> "celuj w środek"
        }
    }

    private const val GRAVITY = 9.81
    private const val MOA_PER_RADIAN = 3437.75
    private const val MIL_PER_RADIAN = 1000.0
}

fun crosswindComponent(windSpeedKmh: Double, windAngleDegrees: Double): Double {
    return windSpeedKmh * sin(windAngleDegrees * Math.PI / 180.0)
}

fun headwindComponent(windSpeedKmh: Double, windAngleDegrees: Double): Double {
    return windSpeedKmh * cos(windAngleDegrees * Math.PI / 180.0)
}
