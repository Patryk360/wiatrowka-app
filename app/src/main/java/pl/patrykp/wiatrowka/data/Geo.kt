package pl.patrykp.wiatrowka.data

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {

    fun destination(
        latitude: Double,
        longitude: Double,
        bearingDegrees: Double,
        distanceMeters: Double,
    ): Pair<Double, Double> {
        val angularDistance = distanceMeters / 6371000.0
        val bearing = bearingDegrees * PI / 180.0
        val startLatitude = latitude * PI / 180.0
        val startLongitude = longitude * PI / 180.0
        val endLatitude = asin(
            sin(startLatitude) * cos(angularDistance) +
                cos(startLatitude) * sin(angularDistance) * cos(bearing),
        )
        val endLongitude = startLongitude + atan2(
            sin(bearing) * sin(angularDistance) * cos(startLatitude),
            cos(angularDistance) - sin(startLatitude) * sin(endLatitude),
        )
        return Pair(endLatitude * 180.0 / PI, endLongitude * 180.0 / PI)
    }

    fun sectorPoints(place: ShootingPlace): List<Pair<Double, Double>> {
        val halfWidth = place.sectorWidthDegrees / 2.0
        val points = mutableListOf(Pair(place.latitude, place.longitude))
        var offset = -halfWidth
        while (offset <= halfWidth) {
            points.add(
                destination(
                    place.latitude,
                    place.longitude,
                    place.directionDegrees + offset,
                    place.sectorRangeMeters.toDouble(),
                ),
            )
            offset += 5.0
        }
        points.add(Pair(place.latitude, place.longitude))
        return points
    }

    fun distanceMeters(
        firstLatitude: Double,
        firstLongitude: Double,
        secondLatitude: Double,
        secondLongitude: Double,
    ): Double {
        val latitudeDelta = (secondLatitude - firstLatitude) * PI / 180.0
        val longitudeDelta = (secondLongitude - firstLongitude) * PI / 180.0
        val value = sin(latitudeDelta / 2).pow(2) +
            cos(firstLatitude * PI / 180.0) * cos(secondLatitude * PI / 180.0) *
            sin(longitudeDelta / 2).pow(2)
        return 6371000.0 * 2 * atan2(sqrt(value), sqrt(1 - value))
    }

    fun directionLabel(degrees: Int): String {
        val labels = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val normalized = ((degrees % 360) + 360) % 360
        return labels[((normalized + 22) / 45) % 8]
    }
}
