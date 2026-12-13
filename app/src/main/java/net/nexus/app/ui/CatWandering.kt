package net.nexus.app.ui

import kotlin.math.abs

/** Space centres uniformly, including the two edges where the bar leaves floor visible. */
internal fun catStart(index: Int, count: Int, width: Float, diameter: Float): Float {
    if (count <= 1) return width / 2f
    val half = minOf(diameter, width) / 2f
    return half + (width - 2 * half) * index / (count - 1)
}

/** Neighbours only influence the stop. Even a completely packed lane stays walkable. */
internal fun catDestination(
    low: Float, high: Float, from: Float, desired: Float, diameter: Float,
    stops: FloatArray, count: Int, walking: Boolean,
): Float {
    val span = high - low
    if (span <= 0f) return low
    val stride = if (walking) minOf(.65f * diameter, span * .28f) else 0f
    val goal = desired.coerceIn(low, high)
    var best = goal
    var bestCost = Float.POSITIVE_INFINITY
    // Include both edges and the requested destination. A neighbour can never veto a move.
    for (i in -1..12) {
        val x = if (i < 0) goal else low + span * (i / 12f)
        if (abs(x - from) < stride) continue
        var cost = abs(x - goal)
        for (j in 0 until count) {
            val overlap = (diameter - abs(x - stops[j])).coerceAtLeast(0f)
            cost += .85f * overlap * overlap / diameter
        }
        if (cost < bestCost) {
            best = x
            bestCost = cost
            if (cost == 0f) break
        }
    }
    return best
}
