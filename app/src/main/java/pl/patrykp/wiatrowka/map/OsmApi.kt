package pl.patrykp.wiatrowka.map

import java.net.HttpURLConnection
import java.net.URL
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import pl.patrykp.wiatrowka.data.RiskFeature

object OsmApi {

    fun fetchRiskFeatures(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
    ): List<RiskFeature> {
        val url = "https://api.openstreetmap.org/api/0.6/map?bbox=$west,$south,$east,$north"
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 45000
        connection.setRequestProperty("User-Agent", "Wiatrowka/0.3.2 (aplikacja Patryka)")
        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            connection.errorStream?.close()
            throw IllegalStateException("OSM API HTTP $responseCode")
        }
        val nodes = mutableMapOf<Long, Pair<Double, Double>>()
        val features = mutableListOf<RiskFeature>()
        connection.inputStream.use { stream ->
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(stream, "UTF-8")
            var event = parser.eventType
            var wayRefs: MutableList<Long>? = null
            var wayTags: MutableMap<String, String>? = null
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "node" -> {
                            val id = parser.getAttributeValue(null, "id")?.toLongOrNull()
                            val latitude = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                            val longitude = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                            if (id != null && latitude != null && longitude != null) {
                                nodes[id] = Pair(latitude, longitude)
                            }
                        }
                        "way" -> {
                            wayRefs = mutableListOf()
                            wayTags = mutableMapOf()
                        }
                        "nd" -> {
                            parser.getAttributeValue(null, "ref")?.toLongOrNull()?.let { ref ->
                                wayRefs?.add(ref)
                            }
                        }
                        "tag" -> {
                            val key = parser.getAttributeValue(null, "k")
                            val value = parser.getAttributeValue(null, "v")
                            if (key != null && value != null) {
                                wayTags?.put(key, value)
                            }
                        }
                    }
                } else if (event == XmlPullParser.END_TAG && parser.name == "way") {
                    val refs = wayRefs.orEmpty()
                    val tags = wayTags.orEmpty()
                    val classification = Overpass.classifyTags(tags)
                    if (classification != null) {
                        val points = refs.mapNotNull { ref -> nodes[ref] }
                        if (points.isNotEmpty()) {
                            val name = tags["name"]
                            val label = if (name.isNullOrBlank()) {
                                classification.second
                            } else {
                                "${classification.second}: $name"
                            }
                            features.add(
                                RiskFeature(
                                    level = classification.first,
                                    label = label,
                                    points = points,
                                    closed = points.size > 2 && points.first() == points.last(),
                                ),
                            )
                        }
                    }
                    wayRefs = null
                    wayTags = null
                }
                event = parser.next()
            }
        }
        return features.take(900)
    }
}
