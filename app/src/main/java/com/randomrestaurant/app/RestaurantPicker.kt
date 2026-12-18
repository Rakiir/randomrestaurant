package com.randomrestaurant.app

import kotlin.random.Random

/**
 * Picks a random index from a list of [size] items, never repeating [lastIndex]
 * when there is more than one item to choose from.
 */
fun pickIndex(size: Int, lastIndex: Int?, random: Random = Random.Default): Int {
    require(size > 0) { "Cannot pick from an empty list" }
    if (size == 1) return 0
    if (lastIndex == null || lastIndex !in 0 until size) return random.nextInt(size)
    // Choose among the other size - 1 indices, skipping over lastIndex.
    val pick = random.nextInt(size - 1)
    return if (pick >= lastIndex) pick + 1 else pick
}
