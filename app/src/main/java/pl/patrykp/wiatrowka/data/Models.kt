package pl.patrykp.wiatrowka.data

import kotlinx.serialization.Serializable

@Serializable
enum class PlaceStatus {
    VERIFIED,
    UNCERTAIN,
    DO_NOT_SHOOT,
}

@Serializable
data class ShootingPlace(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val status: PlaceStatus = PlaceStatus.UNCERTAIN,
    val notes: String = "",
    val distanceMeters: Int = 25,
    val directionDegrees: Int = 0,
    val sectorRangeMeters: Int = 80,
    val sectorWidthDegrees: Int = 30,
    val createdAtMillis: Long = 0L,
)

@Serializable
data class ShootingSession(
    val id: String,
    val dateMillis: Long,
    val placeId: String? = null,
    val placeName: String = "",
    val distanceMeters: Int = 25,
    val rifle: String = "",
    val pellet: String = "",
    val weather: String = "",
    val wind: String = "",
    val notes: String = "",
    val hits: Int = 0,
    val misses: Int = 0,
    val durationSeconds: Long = 0L,
)

@Serializable
data class AppData(
    val places: List<ShootingPlace> = emptyList(),
    val sessions: List<ShootingSession> = emptyList(),
)

enum class RiskLevel {
    RED,
    ORANGE,
    YELLOW,
}

data class RiskFeature(
    val level: RiskLevel,
    val label: String,
    val points: List<Pair<Double, Double>>,
    val closed: Boolean,
)
