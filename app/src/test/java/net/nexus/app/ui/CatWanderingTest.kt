package net.nexus.app.ui

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class CatWanderingTest {
    @Test fun spreadAtLaunch() {
        for (n in 1..MAX_CATS) for (width in listOf(320f, 360f, 412f, 720f)) {
            val x = List(n) { catStart(it, n, width, 68f) }
            assertTrue(x.all { it in 34f..(width - 34f) })
            assertTrue(x.zipWithNext().all { it.second - it.first >= 50f })
        }
    }

    @Test fun packedDockAndCornersNeverForceTinySteps() {
        for (width in listOf(320f, 360f, 412f)) {
            for (low in listOf(34f, 92f)) {
                val high = width - low
                val stops = FloatArray(6) { low + it * (high - low) / 5 }
                repeat(100) { step ->
                    for (i in stops.indices) {
                        val from = stops[i]
                        val goal = from + (if ((step + i) % 2 == 0) 48f else -48f)
                        val others = stops.filterIndexed { j, _ -> j != i }.toFloatArray()
                        val next = catDestination(low, high, from, goal, 68f, others, 5, true)
                        assertTrue(next in low..high)
                        assertTrue(abs(next - from) >= minOf(44f, .28f * (high - low)) - .001f)
                        stops[i] = next
                    }
                }
            }
        }
    }

    @Test fun crossingIsAllowedAndCrowdedStopsAreLessAttractive() {
        val others = floatArrayOf(90f, 130f, 165f, 208f, 238f)
        assertTrue(catDestination(34f, 326f, 34f, 300f, 68f, others, 5, true) > 238f)
        val pile = FloatArray(5) { 180f }
        assertTrue(abs(catDestination(34f, 326f, 80f, 180f, 68f, pile, 5, false) - 180f) > 40f)
        assertEquals(52f, catDestination(52f, 52f, 52f, 0f, 68f, pile, 5, true), 0f)
    }
}
