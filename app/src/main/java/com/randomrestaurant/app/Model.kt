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
    /** e.g. "Mexican". Restaurants with a cuisine get grouped on the Cuisine tab. */
    val cuisine: String? = null,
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
    /** Colors for the "I'm Feeling Lucky" button, as ARGB; null uses the app's theme. */
    val luckyButtonColor: Int? = null,
    val luckyTextColor: Int? = null,
    /** Colors for Cuisine tab buttons, by [cuisineKey]. Cuisines not here use the defaults. */
    val cuisineColors: Map<String, ButtonStyle> = emptyMap(),
)

/** A button's colors as ARGB; null uses the default. */
data class ButtonStyle(val buttonColor: Int? = null, val textColor: Int? = null)

/** Default button color, deep purple (ARGB -11922292), with white text. */
const val DEFAULT_BUTTON_COLOR: Int = -11922292
const val DEFAULT_TEXT_COLOR: Int = -1 // 0xFFFFFFFF

/** A fresh install starts empty; people add their own categories in settings. */
val defaultAppData = AppData(categories = emptyList())

/**
 * Colors offered for buttons and their text, as ARGB: at least three shades each of
 * red, orange, yellow, lime, green, blue, cyan, aqua, purple and pink, then neutrals.
 */
val colorChoices: List<Int> = listOf(
    0xFFFF1744, 0xFFF44336, 0xFFB71C1C, // red
    0xFFFFCC80, 0xFFFF9800, 0xFFE65100, // orange
    0xFFFFF59D, 0xFFFFEB3B, 0xFFF9A825, // yellow
    0xFFE6EE9C, 0xFFCDDC39, 0xFF827717, // lime
    0xFFA5D6A7, 0xFF4CAF50, 0xFF1B5E20, // green
    0xFF90CAF9, 0xFF1976D2, 0xFF0D47A1, // blue
    0xFF80DEEA, 0xFF00BCD4, 0xFF006064, // cyan
    0xFFA7FFEB, 0xFF1DE9B6, 0xFF00897B, // aqua
    0xFFCE93D8, 0xFF9C27B0, 0xFF4A148C, // purple
    0xFF7851A9, 0xFFB57EDC, // royal purple, lavender
    0xFFF8BBD0, 0xFFE91E63, 0xFF880E4F, // pink
    0xFFFFFFFF, 0xFFBDBDBD, 0xFF616161, 0xFF000000, 0xFF795548, // white, greys, black, brown
).map { it.toInt() }

/** Cuisine names as people typed them, grouped ignoring case and spacing. */
fun cuisineKey(cuisine: String): String = cuisine.trim().lowercase()

/** Turns Google's place type, e.g. "Mexican Restaurant", into a cuisine, e.g. "Mexican". */
fun cuisineFromGoogleType(type: String?): String? {
    val cleaned = type?.trim()
        ?.removeSuffix(" Restaurant")?.removeSuffix(" restaurant")
        ?.trim()
    return cleaned?.takeIf { it.isNotEmpty() && !it.equals("Restaurant", ignoreCase = true) }
}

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
    .apply {
        data.luckyButtonColor?.let { put("luckyButtonColor", it) }
        data.luckyTextColor?.let { put("luckyTextColor", it) }
        if (data.cuisineColors.isNotEmpty()) {
            val colors = JSONObject()
            data.cuisineColors.forEach { (cuisine, style) ->
                colors.put(
                    cuisine,
                    JSONObject().apply {
                        style.buttonColor?.let { put("buttonColor", it) }
                        style.textColor?.let { put("textColor", it) }
                    },
                )
            }
            put("cuisineColors", colors)
        }
    }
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
        luckyButtonColor = if (o.has("luckyButtonColor")) o.getInt("luckyButtonColor") else null,
        luckyTextColor = if (o.has("luckyTextColor")) o.getInt("luckyTextColor") else null,
        cuisineColors = o.optJSONObject("cuisineColors")?.let { colors ->
            colors.keys().asSequence().associateWith { key ->
                val style = colors.getJSONObject(key)
                ButtonStyle(
                    buttonColor = if (style.has("buttonColor")) style.getInt("buttonColor") else null,
                    textColor = if (style.has("textColor")) style.getInt("textColor") else null,
                )
            }
        } ?: emptyMap(),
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
                    r.cuisine?.let { put("cuisine", it) }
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
                    cuisine = item.optString("cuisine").takeIf { it.isNotBlank() },
                )
                else -> Restaurant(item.toString())
            }
        },
        hidden = o.optBoolean("hidden", false),
        buttonColor = if (o.has("buttonColor")) o.getInt("buttonColor") else null,
        textColor = if (o.has("textColor")) o.getInt("textColor") else null,
    )
}
