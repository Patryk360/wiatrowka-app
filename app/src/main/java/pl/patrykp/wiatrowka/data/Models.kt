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
    val rifleId: String? = null,
    val pelletId: String? = null,
    val meanSpreadMm: Double? = null,
    val maxSpreadMm: Double? = null,
    val targetScore: Int? = null,
    val weatherSnapshot: WeatherSnapshot? = null,
)

@Serializable
data class WeatherSnapshot(
    val temperatureCelsius: Double = 0.0,
    val windSpeedKmh: Double = 0.0,
    val windGustsKmh: Double = 0.0,
    val windDirectionDegrees: Int = 0,
    val pressureHpa: Double = 0.0,
    val fetchedAtMillis: Long = 0L,
)

@Serializable
data class ZeroEntry(
    val distanceMeters: Int,
    val elevationClicks: Int = 0,
    val windageClicks: Int = 0,
)

@Serializable
data class Rifle(
    val id: String,
    val name: String,
    val caliberMm: Double = 4.5,
    val type: String = "",
    val muzzleVelocity: Double = 0.0,
    val scopeName: String = "",
    val zeroEntries: List<ZeroEntry> = emptyList(),
)

@Serializable
data class Pellet(
    val id: String,
    val name: String,
    val caliberMm: Double = 4.5,
    val massGrams: Double = 0.0,
    val ballisticCoefficient: Double = 0.0,
    val stockCount: Int = 0,
    val pricePln: Double = 0.0,
)

@Serializable
data class AppData(
    val places: List<ShootingPlace> = emptyList(),
    val sessions: List<ShootingSession> = emptyList(),
    val rifles: List<Rifle> = emptyList(),
    val pellets: List<Pellet> = emptyList(),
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
