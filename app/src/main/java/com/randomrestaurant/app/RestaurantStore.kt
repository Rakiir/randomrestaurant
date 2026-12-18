package com.randomrestaurant.app

import android.content.Context
import org.json.JSONArray

/** Saves each location's restaurant list on the phone, so edits in settings stick. */
class RestaurantStore(context: Context) {
    private val prefs = context.getSharedPreferences("restaurants", Context.MODE_PRIVATE)

    fun load(location: Location): List<String> {
        val saved = prefs.getString(key(location), null) ?: return location.restaurants
        return runCatching { decodeList(saved) }.getOrDefault(location.restaurants)
    }

    fun save(location: Location, restaurants: List<String>) {
        prefs.edit().putString(key(location), encodeList(restaurants)).apply()
    }

    fun reset(location: Location) {
        prefs.edit().remove(key(location)).apply()
    }

    private fun key(location: Location) = "list:${location.name}"
}

fun encodeList(items: List<String>): String = JSONArray(items).toString()

fun decodeList(json: String): List<String> {
    val array = JSONArray(json)
    return List(array.length()) { array.getString(it) }
}

/**
 * Adds [name] to [list], trimmed. Returns null when the name is blank or already
 * in the list (ignoring case), so the caller can tell the person why nothing happened.
 */
fun addRestaurant(list: List<String>, name: String): List<String>? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return null
    if (list.any { it.equals(trimmed, ignoreCase = true) }) return null
    return list + trimmed
}
