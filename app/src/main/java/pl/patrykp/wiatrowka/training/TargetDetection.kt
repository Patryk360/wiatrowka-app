package pl.patrykp.wiatrowka.training

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min

object TargetDetection {

    private const val MAX_SIDE = 900

    fun detectHits(bitmap: Bitmap, thresholdFactor: Double = 0.55): List<HitPoint> {
        val scale = if (max(bitmap.width, bitmap.height) > MAX_SIDE) {
            MAX_SIDE.toDouble() / max(bitmap.width, bitmap.height)
        } else {
            1.0
        }
        val smallWidth = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val smallHeight = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(bitmap, smallWidth, smallHeight, true)
        val pixels = IntArray(smallWidth * smallHeight)
        small.getPixels(pixels, 0, smallWidth, 0, 0, smallWidth, smallHeight)
        val luminance = DoubleArray(pixels.size)
        for (index in pixels.indices) {
            val color = pixels[index]
            val red = (color shr 16) and 0xFF
            val green = (color shr 8) and 0xFF
            val blue = color and 0xFF
            luminance[index] = 0.299 * red + 0.587 * green + 0.114 * blue
        }
        val borderSamples = mutableListOf<Int>()
        for (x in 0 until smallWidth) {
            borderSamples.add(luminance[x].toInt())
            borderSamples.add(luminance[(smallHeight - 1) * smallWidth + x].toInt())
        }
        for (y in 0 until smallHeight) {
            borderSamples.add(luminance[y * smallWidth].toInt())
            borderSamples.add(luminance[y * smallWidth + smallWidth - 1].toInt())
        }
        val background = TargetAnalysis.estimateBackgroundLuminance(borderSamples)
        val threshold = background * thresholdFactor
        val dark = BooleanArray(pixels.size) { index -> luminance[index] < threshold }
        val visited = BooleanArray(pixels.size)
        val results = mutableListOf<HitPoint>()
        val minArea = max(6, (smallWidth * smallHeight) / 20000)
        val maxArea = (smallWidth * smallHeight) / 25
        val queue = ArrayDeque<Int>()
        for (start in dark.indices) {
            if (!dark[start] || visited[start]) {
                continue
            }
            queue.clear()
            queue.add(start)
            visited[start] = true
            var sumX = 0.0
            var sumY = 0.0
            var area = 0
            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                val cx = current % smallWidth
                val cy = current / smallWidth
                sumX += cx
                sumY += cy
                area++
                val neighbors = intArrayOf(
                    if (cx > 0) current - 1 else -1,
                    if (cx < smallWidth - 1) current + 1 else -1,
                    if (cy > 0) current - smallWidth else -1,
                    if (cy < smallHeight - 1) current + smallWidth else -1,
                )
                for (next in neighbors) {
                    if (next >= 0 && dark[next] && !visited[next]) {
                        visited[next] = true
                        queue.add(next)
                    }
                }
            }
            if (area in minArea..maxArea) {
                val centerX = sumX / area / scale
                val centerY = sumY / area / scale
                results.add(HitPoint(centerX.toFloat(), centerY.toFloat()))
            }
        }
        if (small !== bitmap) {
            small.recycle()
        }
        return results.sortedWith(compareBy({ point -> point.yPx }, { point -> point.xPx }))
    }

    fun nearestPointIndex(points: List<HitPoint>, tap: HitPoint, maxDistancePx: Double): Int {
        var bestIndex = -1
        var bestDistance = Double.MAX_VALUE
        points.forEachIndexed { index, point ->
            val distance = TargetAnalysis.distancePx(point, tap)
            if (distance < bestDistance) {
                bestDistance = distance
                bestIndex = index
            }
        }
        return if (bestDistance <= maxDistancePx) bestIndex else -1
    }

    fun clampThreshold(value: Double): Double {
        return min(0.9, max(0.2, value))
    }
}
