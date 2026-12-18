package com.randomrestaurant.app

import java.net.URLEncoder

private fun encode(text: String): String =
    URLEncoder.encode(text, "UTF-8").replace("+", "%20")

/** Opens Google Maps with directions to the restaurant (in the Maps app if installed). */
fun directionsUrl(restaurant: String, area: String, placeId: String? = null): String {
    val base = "https://www.google.com/maps/dir/?api=1&destination=${encode("$restaurant, $area")}"
    return if (placeId != null) "$base&destination_place_id=${encode(placeId)}" else base
}

/** A Google search for the restaurant's menu. */
fun menuUrl(restaurant: String, area: String): String =
    "https://www.google.com/search?q=${encode("$restaurant $area menu")}"
