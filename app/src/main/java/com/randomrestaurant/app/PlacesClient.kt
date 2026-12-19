package com.randomrestaurant.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/** What Google knows about a restaurant. */
data class PlaceDetails(
    val name: String,
    val address: String?,
    val placeId: String?,
    /** One line per day, e.g. "Monday: 11:00 AM – 10:00 PM", Monday first. */
    val weeklyHours: List<String>,
    /** Null when Google has no hours for the place. */
    val periods: List<OpenPeriod>?,
    val utcOffsetMinutes: Int?,
    /** Google's kind of place, e.g. "Mexican Restaurant". */
    val primaryType: String? = null,
)

/**
 * Talks to the Google Places API (New). Needs an API key with Places API (New) enabled.
 * Lookups are remembered while the app is open, so each restaurant is fetched once.
 */
class PlacesClient(private val apiKey: String) {
    val isConfigured: Boolean get() = apiKey.isNotBlank()

    private val cache = ConcurrentHashMap<String, PlaceDetails>()
    private val notFound = ConcurrentHashMap.newKeySet<String>()

    /** Details for a restaurant: by its Google place when confirmed, otherwise by searching its name. */
    suspend fun lookUp(restaurant: Restaurant, area: String): PlaceDetails? {
        val key = restaurant.placeId ?: searchQuery(restaurant.name, area)
        cache[key]?.let { return it }
        if (key in notFound) return null
        val details = if (restaurant.placeId != null) {
            parsePlace(JSONObject(request("GET", "places/${URLEncoder.encode(restaurant.placeId, "UTF-8")}", FIELDS, null)))
        } else {
            search(searchQuery(restaurant.name, area), max = 1).firstOrNull()
        }
        if (details == null) notFound += key else cache[key] = details
        return details
    }

    /** Google's matches for a text search, e.g. "McDonald's, Columbus, OH". */
    suspend fun search(query: String, max: Int = 10): List<PlaceDetails> {
        val body = JSONObject().put("textQuery", query).put("pageSize", max).toString()
        val fields = FIELDS.split(",").joinToString(",") { "places.$it" }
        return parsePlaceSearch(request("POST", "places:searchText", fields, body))
    }

    private suspend fun request(method: String, path: String, fieldMask: String, body: String?): String =
        withContext(Dispatchers.IO) {
            val connection = URL("https://places.googleapis.com/v1/$path").openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.setRequestProperty("X-Goog-Api-Key", apiKey)
                connection.setRequestProperty("X-Goog-FieldMask", fieldMask)
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { it.write(body.toByteArray()) }
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    val error = connection.errorStream?.bufferedReader()?.use { it.readText() }
                    throw PlacesException("Google Places returned $code: ${error ?: "no details"}")
                }
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }

    private companion object {
        const val FIELDS = "id,displayName,formattedAddress,utcOffsetMinutes,primaryTypeDisplayName," +
            "regularOpeningHours.weekdayDescriptions,regularOpeningHours.periods"
    }
}

class PlacesException(message: String) : Exception(message)

/** Parses a Places Text Search response into its matches, best first. */
fun parsePlaceSearch(json: String): List<PlaceDetails> {
    val places = JSONObject(json).optJSONArray("places") ?: return emptyList()
    return List(places.length()) { parsePlace(places.getJSONObject(it)) }
}

/** Kept for callers that want only the best match. */
fun parsePlaceDetails(json: String): PlaceDetails? = parsePlaceSearch(json).firstOrNull()

fun parsePlace(place: JSONObject): PlaceDetails {
    val hours = place.optJSONObject("regularOpeningHours")
    val days = hours?.optJSONArray("weekdayDescriptions")
    return PlaceDetails(
        name = place.optJSONObject("displayName")?.optString("text").orEmpty(),
        address = place.optString("formattedAddress").takeIf { it.isNotEmpty() },
        placeId = place.optString("id").takeIf { it.isNotEmpty() },
        weeklyHours = if (days == null) emptyList() else List(days.length()) { days.getString(it) },
        periods = hours?.optJSONArray("periods")?.let(::parsePeriods),
        utcOffsetMinutes = if (place.has("utcOffsetMinutes")) place.getInt("utcOffsetMinutes") else null,
        primaryType = place.optJSONObject("primaryTypeDisplayName")?.optString("text")?.takeIf { it.isNotEmpty() },
    )
}

private fun parsePeriods(array: JSONArray): List<OpenPeriod> = List(array.length()) { i ->
    val period = array.getJSONObject(i)
    fun point(o: JSONObject) = minuteOfWeek(o.optInt("day"), o.optInt("hour"), o.optInt("minute"))
    OpenPeriod(
        open = point(period.getJSONObject("open")),
        close = period.optJSONObject("close")?.let(::point),
    )
}
