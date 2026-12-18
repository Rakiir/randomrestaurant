package com.randomrestaurant.app

import androidx.annotation.DrawableRes
import org.json.JSONArray
import org.json.JSONObject

/**
 * A restaurant on a list. [address] and [placeId] are set when it was confirmed
 * against Google's results, so directions and hours go to that exact place.
 */
data class Restaurant(
    val name: String,
    val address: String? = null,
    val placeId: String? = null,
)

/**
 * A group of restaurants with its own button, like a part of town.
 *
 * [searchArea] is added to Google searches so "Milanos" finds the one nearby.
 * Hidden categories keep their restaurants but don't get a button.
 * [buttonColor] and [textColor] are ARGB colors for its button; null uses the app's theme.
 */
data class Category(
    val id: String,
    val name: String,
    val searchArea: String,
    val restaurants: List<Restaurant>,
    val hidden: Boolean = false,
    val buttonColor: Int? = null,
    val textColor: Int? = null,
)

/** Everything the app saves: categories in button order, and picking settings. */
data class AppData(
    val categories: List<Category>,
    /** With a Places API key, only pick restaurants open now or opening within [openWithinMinutes]. */
    val onlyPickOpen: Boolean = true,
    val openWithinMinutes: Int = 30,
)

private fun restaurants(vararg names: String) = names.map { Restaurant(it) }

/** What the app starts with on a fresh install. */
val defaultCategories = listOf(
    Category(
        id = "ud",
        name = "UD",
        searchArea = "Columbus, OH",
        restaurants = restaurants(
            "Chipotle", "Butter Cafe", "Ginger & Spice", "Fusian", "Milanos",
            "Buffalo Wild Wings", "Lily's Bistro", "Thai 9", "Trolley Stop", "Panera Bread",
            "Bibibop", "R Taco", "Potbelly Sandwiches", "Arby's",
        ),
    ),
    Category(
        id = "beavercreek",
        name = "Beavercreek",
        searchArea = "Beavercreek, OH",
        restaurants = restaurants(
            "Chili's", "BD Mongolian", "Longhorn", "Milanos", "Olive Garden",
            "Noodles & Co", "Red Robin", "China Wok", "Frisch's Big Boy", "What the Pho",
            "Bar Louie", "The Pub", "Applebee's", "Sky Asian", "Wandering Griffin",
        ),
    ),
)

val defaultAppData = AppData(categories = defaultCategories)

/** Colors offered for buttons and their text, as ARGB. */
val colorChoices: List<Int> = listOf(
    0xFF1976D2, 0xFF303F9F, 0xFF7B1FA2, 0xFFC2185B, 0xFFD32F2F, 0xFFF57C00, 0xFFFFA000,
    0xFFAFB42B, 0xFF388E3C, 0xFF00796B, 0xFF0097A7, 0xFF5D4037, 0xFF616161, 0xFF000000,
    0xFFFFFFFF, 0xFFFFF9C4, 0xFFFFCDD2, 0xFFC8E6C9, 0xFFBBDEFB, 0xFFE1BEE7, 0xFFFFE0B2,
).map { it.toInt() }

/** Buttons alternate between two icons, in the order the categories are listed. */
@DrawableRes
fun categoryIcon(index: Int): Int =
    if (index % 2 == 0) R.drawable.ic_restaurant else R.drawable.ic_local_dining

/**
 * Adds [restaurant] to [list], with its name trimmed. Returns null when the name is blank
 * or the same restaurant is already there: the same Google place, or for unconfirmed
 * entries the same name (ignoring case). Two McDonald's at different addresses are fine.
 */
fun addRestaurant(list: List<Restaurant>, restaurant: Restaurant): List<Restaurant>? {
    val trimmed = restaurant.copy(name = restaurant.name.trim())
    if (trimmed.name.isEmpty()) return null
    val duplicate = list.any {
        if (trimmed.placeId != null || it.placeId != null) it.placeId == trimmed.placeId
        else it.name.equals(trimmed.name, ignoreCase = true)
    }
    return if (duplicate) null else list + trimmed
}

/** True when [name] isn't blank and no other category (besides [exceptId]) already uses it. */
fun isCategoryNameAvailable(categories: List<Category>, name: String, exceptId: String? = null): Boolean {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return false
    return categories.none { it.id != exceptId && it.name.equals(trimmed, ignoreCase = true) }
}

/** Moves the item at [from] by [offset] places, if that stays in range. */
fun <T> List<T>.move(from: Int, offset: Int): List<T> {
    val to = from + offset
    if (from !in indices || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

// ---- Saving and loading -------------------------------------------------------------

private const val FORMAT_VERSION = 2

fun encodeAppData(data: AppData): String = JSONObject()
    .put("app", "Random Restaurant")
    .put("version", FORMAT_VERSION)
    .put("onlyPickOpen", data.onlyPickOpen)
    .put("openWithinMinutes", data.openWithinMinutes)
    .put("categories", encodeCategories(data.categories))
    .toString(2)

/** Reads a saved file. Also accepts the older format that was only a list of categories. */
fun decodeAppData(json: String): AppData {
    val trimmed = json.trim()
    if (trimmed.startsWith("[")) return AppData(categories = decodeCategories(JSONArray(trimmed)))
    val o = JSONObject(trimmed)
    return AppData(
        categories = decodeCategories(o.getJSONArray("categories")),
        onlyPickOpen = o.optBoolean("onlyPickOpen", true),
        openWithinMinutes = o.optInt("openWithinMinutes", 30),
    )
}

fun encodeCategories(categories: List<Category>): JSONArray {
    val array = JSONArray()
    categories.forEach { c ->
        val restaurants = JSONArray()
        c.restaurants.forEach { r ->
            restaurants.put(
                JSONObject().put("name", r.name).apply {
                    r.address?.let { put("address", it) }
                    r.placeId?.let { put("placeId", it) }
                }
            )
        }
        array.put(
            JSONObject()
                .put("id", c.id)
                .put("name", c.name)
                .put("searchArea", c.searchArea)
                .put("restaurants", restaurants)
                .put("hidden", c.hidden)
                .apply {
                    c.buttonColor?.let { put("buttonColor", it) }
                    c.textColor?.let { put("textColor", it) }
                }
        )
    }
    return array
}

fun decodeCategories(array: JSONArray): List<Category> = List(array.length()) { i ->
    val o = array.getJSONObject(i)
    val restaurants = o.getJSONArray("restaurants")
    Category(
        id = o.getString("id"),
        name = o.getString("name"),
        searchArea = o.optString("searchArea"),
        restaurants = List(restaurants.length()) { j ->
            // Older saves stored plain names.
            when (val item = restaurants.get(j)) {
                is JSONObject -> Restaurant(
                    name = item.getString("name"),
                    address = item.optString("address").takeIf { it.isNotEmpty() },
                    placeId = item.optString("placeId").takeIf { it.isNotEmpty() },
                )
                else -> Restaurant(item.toString())
            }
        },
        hidden = o.optBoolean("hidden", false),
        buttonColor = if (o.has("buttonColor")) o.getInt("buttonColor") else null,
        textColor = if (o.has("textColor")) o.getInt("textColor") else null,
    )
}
