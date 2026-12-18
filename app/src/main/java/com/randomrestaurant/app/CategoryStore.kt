package com.randomrestaurant.app

import android.content.Context
import org.json.JSONArray

/** Saves the categories and their restaurants on the phone. */
class CategoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("restaurants", Context.MODE_PRIVATE)

    fun load(): List<Category> {
        prefs.getString(KEY, null)?.let { saved ->
            runCatching { decodeCategories(saved) }.onSuccess { return it }
        }
        // First run, or upgrading from the version where only restaurant lists were
        // saved (one "list:<name>" entry per location): keep those edits.
        return defaultCategories.map { category ->
            val oldList = prefs.getString("list:${category.name}", null)
                ?.let { runCatching { JSONArray(it) }.getOrNull() }
                ?.let { array -> List(array.length()) { array.getString(it) } }
            if (oldList != null) category.copy(restaurants = oldList) else category
        }
    }

    fun save(categories: List<Category>) {
        prefs.edit().putString(KEY, encodeCategories(categories)).apply()
    }

    private companion object {
        const val KEY = "categories"
    }
}
