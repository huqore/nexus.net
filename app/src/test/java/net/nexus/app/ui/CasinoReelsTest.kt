package net.nexus.app.ui

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class CasinoReelsTest {
    @Test fun serverWinsAndRefundsStayTriples() {
        for (symbol in 0..4) assertEquals(List(3) { symbol }, reelStops(symbol))
    }

    @Test fun missesCanShowAnyPairButNeverATriple() {
        val random = Random(501)
        val seen = mutableSetOf<List<Int>>()
        repeat(10000) {
            val result = reelStops(-1, random)
            assertTrue(result.all { it in 0..5 })
            assertTrue(result[0] != result[1] || result[1] != result[2])
            seen.add(result)
        }
        assertEquals(210, seen.size)
    }
}
