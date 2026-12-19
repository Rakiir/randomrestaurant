package com.randomrestaurant.app

/** A restaurant together with the category it's listed in (for its search area). */
data class Entry(val category: Category, val restaurant: Restaurant) {
    /** Identifies this entry across list edits, for "don't pick the same place twice". */
    val key: String get() = "${category.id}|${restaurant.placeId ?: restaurant.name}"
}

/** Every restaurant in the categories that aren't hidden. */
fun visibleEntries(categories: List<Category>): List<Entry> =
    categories.filter { !it.hidden }.flatMap { c -> c.restaurants.map { Entry(c, it) } }

/** A Cuisine tab button: every visible restaurant with that cuisine. */
data class CuisineGroup(val name: String, val entries: List<Entry>)

/**
 * One group per cuisine among visible restaurants, ignoring case and extra spaces
 * ("thai" and "Thai " are the same), sorted by name. Uses the first spelling it finds.
 */
fun cuisineGroups(categories: List<Category>): List<CuisineGroup> =
    visibleEntries(categories)
        .filter { !it.restaurant.cuisine.isNullOrBlank() }
        .groupBy { cuisineKey(it.restaurant.cuisine!!) }
        .map { (_, entries) -> CuisineGroup(entries.first().restaurant.cuisine!!.trim(), entries) }
        .sortedBy { it.name.lowercase() }
