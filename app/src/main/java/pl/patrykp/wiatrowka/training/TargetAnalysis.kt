package pl.patrykp.wiatrowka.training

import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class HitPoint(
    val xPx: Float,
    val yPx: Float,
)

data class GroupAnalysis(
    val hitCount: Int,
    val centerXMm: Double,
    val centerYMm: Double,
    val offsetXMm: Double,
    val offsetYMm: Double,
    val meanSpreadMm: Double,
    val maxSpreadMm: Double,
    val correction: ScopeCorrection,
    val score: Int,
)

object TargetAnalysis {

    fun analyze(
        points: List<HitPoint>,
        centerXPx: Float,
        centerYPx: Float,
        pixelsPerMm: Double,
        distanceMeters: Int,
        targetRadiusMm: Double,
    ): GroupAnalysis? {
        if (points.isEmpty() || pixelsPerMm <= 0.0) {
            return null
        }
        val centerX = points.sumOf { point -> point.xPx.toDouble() } / points.size
        val centerY = points.sumOf { point -> point.yPx.toDouble() } / points.size
        val distancesFromCenter = points.map { point ->
            hypot((point.xPx - centerX), (point.yPx - centerY)) / pixelsPerMm
        }
        val meanSpread = distancesFromCenter.average()
        var maxSpread = 0.0
        for (first in points.indices) {
            for (second in first + 1 until points.size) {
                val spread = hypot(
                    (points[first].xPx - points[second].xPx).toDouble(),
                    (points[first].yPx - points[second].yPx).toDouble(),
                ) / pixelsPerMm
                if (spread > maxSpread) {
                    maxSpread = spread
                }
            }
        }
        val offsetX = (centerX - centerXPx) / pixelsPerMm
        val offsetY = (centerYPx - centerY) / pixelsPerMm
        val correction = ScopeClicks.correction(offsetX, offsetY, distanceMeters)
        var score = 0
        if (targetRadiusMm > 0.0) {
            for (point in points) {
                val radial = hypot(
                    (point.xPx - centerXPx).toDouble(),
                    (point.yPx - centerYPx).toDouble(),
                ) / pixelsPerMm
                val fraction = (radial / targetRadiusMm).coerceIn(0.0, 1.0)
                score += (10.0 * (1.0 - fraction)).roundToInt()
            }
        }
        return GroupAnalysis(
            hitCount = points.size,
            centerXMm = centerX / pixelsPerMm,
            centerYMm = centerY / pixelsPerMm,
            offsetXMm = offsetX,
            offsetYMm = offsetY,
            meanSpreadMm = meanSpread,
            maxSpreadMm = maxSpread,
            correction = correction,
            score = score,
        )
    }

    fun pixelsPerMm(calibrationDistancePx: Double, diameterMm: Double): Double {
        if (diameterMm <= 0.0) {
            return 0.0
        }
        return calibrationDistancePx / diameterMm
    }

    fun distancePx(first: HitPoint, second: HitPoint): Double {
        return hypot(
            (first.xPx - second.xPx).toDouble(),
            (first.yPx - second.yPx).toDouble(),
        )
    }

    fun estimateBackgroundLuminance(samples: List<Int>): Double {
        if (samples.isEmpty()) {
            return 255.0
        }
        val sorted = samples.sorted()
        return sorted[sorted.size / 2].toDouble()
    }

    fun spreadRadiusMm(meanSpreadMm: Double): Double {
        return meanSpreadMm * sqrt(2.0)
    }
}
