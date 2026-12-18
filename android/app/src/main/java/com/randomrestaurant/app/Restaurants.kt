package com.randomrestaurant.app

import androidx.annotation.DrawableRes

/**
 * A place you might go eat, with the restaurants to pick from there.
 *
 * To customize the app, edit the names and restaurant lists below.
 * You can also add or remove whole locations; each one gets its own button.
 */
data class Location(
    val name: String,
    @DrawableRes val icon: Int,
    val restaurants: List<String>,
)

val locations = listOf(
    Location(
        name = "UD",
        icon = R.drawable.ic_restaurant,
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
