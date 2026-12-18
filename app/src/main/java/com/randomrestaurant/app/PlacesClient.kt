package com.randomrestaurant.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** What Google knows about a restaurant: its address and weekly opening hours. */
data class PlaceDetails(
    val name: String,
    val address: String?,
    val placeId: String?,
    /** One line per day, e.g. "Monday: 11:00 AM – 10:00 PM", Monday first. */
    val weeklyHours: List<String>,
)

/**
 * Looks restaurants up with the Google Places API (Text Search, New).
 * Needs an API key with the Places API (New) enabled.
 */
class PlacesClient(private val apiKey: String) {
    val isConfigured: Boolean get() = apiKey.isNotBlank()

    suspend fun lookUp(restaurant: String, area: String): PlaceDetails? = withContext(Dispatchers.IO) {
        val connection = URL("https://places.googleapis.com/v1/places:searchText")
            .openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("X-Goog-Api-Key", apiKey)
            connection.setRequestProperty(
                "X-Goog-FieldMask",
                "places.id,places.displayName,places.formattedAddress,places.regularOpeningHours.weekdayDescriptions",
            )
            val body = JSONObject()
                .put("textQuery", searchQuery(restaurant, area))
                .put("pageSize", 1)
                .toString()
            connection.outputStream.use { it.write(body.toByteArray()) }

            val code = connection.responseCode
            if (code !in 200..299) {
                val error = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw PlacesException("Google Places returned $code: ${error ?: "no details"}")
            }
            parsePlaceDetails(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }
}

class PlacesException(message: String) : Exception(message)

/** Parses a Places Text Search response, returning the first match, or null if none. */
fun parsePlaceDetails(json: String): PlaceDetails? {
    val places = JSONObject(json).optJSONArray("places") ?: return null
    if (places.length() == 0) return null
    val place = places.getJSONObject(0)
    val days = place.optJSONObject("regularOpeningHours")?.optJSONArray("weekdayDescriptions")
    return PlaceDetails(
        name = place.optJSONObject("displayName")?.optString("text").orEmpty(),
        address = place.optString("formattedAddress").takeIf { it.isNotEmpty() },
        placeId = place.optString("id").takeIf { it.isNotEmpty() },
        weeklyHours = if (days == null) emptyList() else List(days.length()) { days.getString(it) },
    )
}
