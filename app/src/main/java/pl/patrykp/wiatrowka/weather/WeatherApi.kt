package pl.patrykp.wiatrowka.weather

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pl.patrykp.wiatrowka.data.Geo
import pl.patrykp.wiatrowka.data.WeatherSnapshot

enum class WeatherRating {
    GOOD,
    MEDIUM,
    BAD,
}

object WeatherRatingRules {

    fun rate(windSpeedKmh: Double, windGustsKmh: Double): WeatherRating {
        return when {
            windSpeedKmh < 10.0 && windGustsKmh < 18.0 -> WeatherRating.GOOD
            windSpeedKmh < 20.0 && windGustsKmh < 32.0 -> WeatherRating.MEDIUM
            else -> WeatherRating.BAD
        }
    }

    fun label(rating: WeatherRating): String {
        return when (rating) {
            WeatherRating.GOOD -> "Dobre warunki"
            WeatherRating.MEDIUM -> "Średnie warunki"
            WeatherRating.BAD -> "Złe warunki"
        }
    }
}

object WeatherApi {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetch(latitude: Double, longitude: Double): Result<WeatherSnapshot> {
        return withContext(Dispatchers.IO) {
            try {
                val url = URL(
                    "https://api.open-meteo.com/v1/forecast?latitude=$latitude" +
                        "&longitude=$longitude" +
                        "&current=temperature_2m,wind_speed_10m,wind_gusts_10m," +
                        "wind_direction_10m,surface_pressure&timezone=auto",
                )
                val connection = url.openConnection() as HttpURLConnection
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.setRequestProperty("User-Agent", "Wiatrowka/0.3.1")
                val code = connection.responseCode
                if (code !in 200..299) {
                    connection.disconnect()
                    return@withContext Result.failure(
                        IllegalStateException("Serwer pogody zwrócił kod $code"),
                    )
                }
                val text = connection.inputStream.bufferedReader().readText()
                connection.disconnect()
                Result.success(parseCurrent(text))
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }

    fun parseCurrent(text: String): WeatherSnapshot {
        val root = json.parseToJsonElement(text).jsonObject
        val current = root["current"]?.jsonObject
            ?: throw IllegalStateException("Brak danych bieżących w odpowiedzi pogodowej")
        return WeatherSnapshot(
            temperatureCelsius = current["temperature_2m"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
            windSpeedKmh = current["wind_speed_10m"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
            windGustsKmh = current["wind_gusts_10m"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
            windDirectionDegrees = current["wind_direction_10m"]?.jsonPrimitive?.intOrNull ?: 0,
            pressureHpa = current["surface_pressure"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
            fetchedAtMillis = System.currentTimeMillis(),
        )
    }

    fun describe(snapshot: WeatherSnapshot): String {
        val direction = Geo.directionLabel(snapshot.windDirectionDegrees)
        return "%.0f°C • wiatr %.0f km/h z %s • porywy %.0f km/h • %.0f hPa".format(
            snapshot.temperatureCelsius,
            snapshot.windSpeedKmh,
            direction,
            snapshot.windGustsKmh,
            snapshot.pressureHpa,
        )
    }

    fun windText(snapshot: WeatherSnapshot): String {
        val direction = Geo.directionLabel(snapshot.windDirectionDegrees)
        return "%.0f km/h z %s, porywy %.0f km/h".format(
            snapshot.windSpeedKmh,
            direction,
            snapshot.windGustsKmh,
        )
    }
}
