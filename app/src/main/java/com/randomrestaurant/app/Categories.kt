package com.randomrestaurant.app

import androidx.annotation.DrawableRes
import org.json.JSONArray
import org.json.JSONObject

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
    val restaurants: List<String>,
    val hidden: Boolean = false,
    val buttonColor: Int? = null,
    val textColor: Int? = null,
)

/** Colors offered for buttons and their text, as ARGB. */
val colorChoices: List<Int> = listOf(
    0xFF1976D2, 0xFF303F9F, 0xFF7B1FA2, 0xFFC2185B, 0xFFD32F2F, 0xFFF57C00, 0xFFFFA000,
    0xFFAFB42B, 0xFF388E3C, 0xFF00796B, 0xFF0097A7, 0xFF5D4037, 0xFF616161, 0xFF000000,
    0xFFFFFFFF, 0xFFFFF9C4, 0xFFFFCDD2, 0xFFC8E6C9, 0xFFBBDEFB, 0xFFE1BEE7, 0xFFFFE0B2,
).map { it.toInt() }

/**
 * The categories the app starts with. People can add, edit, hide and delete
 * categories in the app's settings; their changes are saved on the phone.
 */
val defaultCategories = listOf(
    Category(
        id = "ud",
        name = "UD",
        searchArea = "Columbus, OH",
        restaurants = listOf(
            "Chipotle",
            "Butter Cafe",
            "Ginger & Spice",
            "Fusian",
            "Milanos",
            "Buffalo Wild Wings",
            "Lily's Bistro",
            "Thai 9",
            "Trolley Stop",
            "Panera Bread",
            "Bibibop",
            "R Taco",
            "Potbelly Sandwiches",
            "Arby's",
        ),
    ),
    Category(
        id = "beavercreek",
        name = "Beavercreek",
        searchArea = "Beavercreek, OH",
        restaurants = listOf(
            "Chili's",
            "BD Mongolian",
            "Longhorn",
            "Milanos",
            "Olive Garden",
            "Noodles & Co",
            "Red Robin",
            "China Wok",
            "Frisch's Big Boy",
            "What the Pho",
            "Bar Louie",
            "The Pub",
            "Applebee's",
            "Sky Asian",
            "Wandering Griffin",
        ),
    ),
)

/** Buttons alternate between two icons, in the order the categories are listed. */
@DrawableRes
fun categoryIcon(index: Int): Int =
    if (index % 2 == 0) R.drawable.ic_restaurant else R.drawable.ic_local_dining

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

/** True when [name] isn't blank and no other category (besides [exceptId]) already uses it. */
fun isCategoryNameAvailable(categories: List<Category>, name: String, exceptId: String? = null): Boolean {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return false
    return categories.none { it.id != exceptId && it.name.equals(trimmed, ignoreCase = true) }
}

fun encodeCategories(categories: List<Category>): String {
    val array = JSONArray()
    categories.forEach { c ->
        array.put(
            JSONObject()
                .put("id", c.id)
                .put("name", c.name)
                .put("searchArea", c.searchArea)
                .put("restaurants", JSONArray(c.restaurants))
                .put("hidden", c.hidden)
                .apply {
                    c.buttonColor?.let { put("buttonColor", it) }
                    c.textColor?.let { put("textColor", it) }
                }
        )
    }
    return array.toString()
}

fun decodeCategories(json: String): List<Category> {
    val array = JSONArray(json)
    return List(array.length()) { i ->
        val o = array.getJSONObject(i)
        val restaurants = o.getJSONArray("restaurants")
        Category(
            id = o.getString("id"),
            name = o.getString("name"),
            searchArea = o.optString("searchArea"),
            restaurants = List(restaurants.length()) { restaurants.getString(it) },
            hidden = o.optBoolean("hidden", false),
            buttonColor = if (o.has("buttonColor")) o.getInt("buttonColor") else null,
            textColor = if (o.has("textColor")) o.getInt("textColor") else null,
        )
    }
}
