package net.nexus.app.ui

import kotlin.random.Random

/** The server has settled the spin. Draw uniformly among the 210 non-triples on a miss. */
internal fun reelStops(symbol: Int, random: Random = Random): List<Int> {
    if (symbol >= 0) return List(3) { symbol }
    while (true) {
        val a = random.nextInt(6)
        val b = random.nextInt(6)
        val c = random.nextInt(6)
        if (a != b || b != c) return listOf(a, b, c)
    }
}
