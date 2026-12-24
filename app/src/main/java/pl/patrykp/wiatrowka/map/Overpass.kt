package pl.patrykp.wiatrowka.map

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pl.patrykp.wiatrowka.data.RiskFeature
import pl.patrykp.wiatrowka.data.RiskLevel

object Overpass {

    suspend fun fetchRiskFeatures(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
    ): List<RiskFeature> = withContext(Dispatchers.IO) {
        val bbox = "$south,$west,$north,$east"
        val query = """
            [out:json][timeout:25];
            (
              way["building"]($bbox);
              nwr["amenity"~"^(school|kindergarten|college|university|hospital)$"]($bbox);
              nwr["leisure"~"^(playground|park|pitch|sports_centre)$"]($bbox);
              nwr["landuse"~"^(cemetery|residential|military)$"]($bbox);
              way["highway"~"^(motorway|trunk|primary|secondary|tertiary|unclassified|residential|living_street|service)$"]($bbox);
              way["highway"~"^(footway|path|track|cycleway|pedestrian|steps)$"]($bbox);
              nwr["boundary"="protected_area"]($bbox);
              nwr["military"]($bbox);
            );
            out geom 900;
        """.trimIndent()
        val body = "data=" + URLEncoder.encode(query, "UTF-8")
        val endpoints = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
            "https://overpass.private.coffee/api/interpreter",
        )
        var lastFailure: Exception? = null
        for (endpoint in endpoints) {
            try {
                return@withContext parse(request(endpoint, body))
            } catch (error: Exception) {
                lastFailure = error
            }
        }
        try {
            return@withContext OsmApi.fetchRiskFeatures(south, west, north, east)
        } catch (error: Exception) {
            throw IllegalStateException(
                "Serwery OpenStreetMap są teraz przeciążone. Spróbuj ponownie za chwilę.",
                lastFailure ?: error,
            )
        }
    }

    private fun request(endpoint: String, body: String): String {
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 35000
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        connection.setRequestProperty("User-Agent", "Wiatrowka/0.3.1 (aplikacja Patryka)")
        connection.doOutput = true
        connection.outputStream.use { stream ->
            stream.write(body.toByteArray(Charsets.UTF_8))
        }
        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            connection.errorStream?.close()
            throw IllegalStateException("Overpass HTTP $responseCode")
        }
        val text = connection.inputStream.bufferedReader().use { reader -> reader.readText() }
        if (!text.trimStart().startsWith("{")) {
            throw IllegalStateException("Overpass returned a non-JSON response")
        }
        return text
    }

    private fun parse(text: String): List<RiskFeature> {
        val root = Json.parseToJsonElement(text).jsonObject
        val elements = root["elements"]?.jsonArray ?: JsonArray(emptyList())
        val features = mutableListOf<RiskFeature>()
        for (element in elements) {
            val item = element.jsonObject
            val tags = item["tags"]?.jsonObject ?: JsonObject(emptyMap())
            val classification = classify(tags) ?: continue
            val points = extractPoints(item)
            if (points.isEmpty()) {
                continue
            }
            val name = tags["name"]?.jsonPrimitive?.content
            val label = if (name.isNullOrBlank()) {
                classification.second
            } else {
                "${classification.second}: $name"
            }
            val closed = points.size > 2 && points.first() == points.last()
            features.add(
                RiskFeature(
                    level = classification.first,
                    label = label,
                    points = points,
                    closed = closed,
                ),
            )
        }
        return features
    }

    private fun extractPoints(item: JsonObject): List<Pair<Double, Double>> {
        val geometry = item["geometry"]?.jsonArray
        if (geometry != null) {
            return geometry.mapNotNull { node ->
                val nodeObject = node.jsonObject
                val latitude = nodeObject["lat"]?.jsonPrimitive?.doubleOrNull
                val longitude = nodeObject["lon"]?.jsonPrimitive?.doubleOrNull
                if (latitude == null || longitude == null) {
                    null
                } else {
                    Pair(latitude, longitude)
                }
            }
        }
        val center = item["center"]?.jsonObject
        if (center != null) {
            val latitude = center["lat"]?.jsonPrimitive?.doubleOrNull
            val longitude = center["lon"]?.jsonPrimitive?.doubleOrNull
            if (latitude != null && longitude != null) {
                return listOf(Pair(latitude, longitude))
            }
        }
        val latitude = item["lat"]?.jsonPrimitive?.doubleOrNull
        val longitude = item["lon"]?.jsonPrimitive?.doubleOrNull
        if (latitude != null && longitude != null) {
            return listOf(Pair(latitude, longitude))
        }
        val members = item["members"]?.jsonArray ?: return emptyList()
        val points = mutableListOf<Pair<Double, Double>>()
        for (member in members) {
            points.addAll(extractPoints(member.jsonObject))
        }
        return points
    }

    private fun classify(tags: JsonObject): Pair<RiskLevel, String>? {
        return classifyTags(
            tags.mapValues { entry -> entry.value.jsonPrimitive.content },
        )
    }

    fun classifyTags(tags: Map<String, String>): Pair<RiskLevel, String>? {
        fun tag(key: String): String? = tags[key]
        val amenity = tag("amenity")
        val leisure = tag("leisure")
        val landuse = tag("landuse")
        val highway = tag("highway")
        return when {
            amenity == "school" || amenity == "kindergarten" ->
                Pair(RiskLevel.RED, "Szkoła / przedszkole")
            amenity == "college" || amenity == "university" ->
                Pair(RiskLevel.RED, "Uczelnia")
            amenity == "hospital" -> Pair(RiskLevel.RED, "Szpital")
            leisure == "playground" -> Pair(RiskLevel.RED, "Plac zabaw")
            landuse == "cemetery" -> Pair(RiskLevel.RED, "Cmentarz")
            landuse == "military" || tag("military") != null ->
                Pair(RiskLevel.RED, "Teren wojskowy")
            tag("boundary") == "protected_area" ->
                Pair(RiskLevel.RED, "Obszar chroniony")
            tag("building") != null -> Pair(RiskLevel.RED, "Budynek")
            highway in setOf(
                "motorway", "trunk", "primary", "secondary", "tertiary",
                "unclassified", "residential", "living_street", "service",
            ) -> Pair(RiskLevel.ORANGE, "Droga")
            leisure == "park" -> Pair(RiskLevel.YELLOW, "Park")
            leisure == "pitch" || leisure == "sports_centre" ->
                Pair(RiskLevel.YELLOW, "Boisko / obiekt sportowy")
            landuse == "residential" -> Pair(RiskLevel.YELLOW, "Teren zabudowy")
            highway in setOf("footway", "path", "track", "cycleway", "pedestrian", "steps") ->
                Pair(RiskLevel.YELLOW, "Ścieżka")
            else -> null
        }
    }
}
