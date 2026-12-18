package com.randomrestaurant.app

import androidx.annotation.DrawableRes

/**
 * A place you might go eat, with the restaurants to pick from there.
 *
 * [restaurants] are the starting list; people can add and remove restaurants
 * in the app's settings, and their changes are saved on the phone.
 * [searchArea] is added to Google searches so "Milanos" finds the one nearby.
 *
 * You can add or remove whole locations here; each one gets its own button.
 */
data class Location(
    val name: String,
    @DrawableRes val icon: Int,
    val searchArea: String,
    val restaurants: List<String>,
)

val locations = listOf(
    Location(
        name = "UD",
        icon = R.drawable.ic_restaurant,
        searchArea = "University of Dayton, Dayton, OH",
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
    Location(
        name = "Beavercreek",
        icon = R.drawable.ic_local_dining,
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
