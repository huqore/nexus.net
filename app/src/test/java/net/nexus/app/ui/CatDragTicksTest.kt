package net.nexus.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatDragTicksTest {
    @Test fun onlyActualMovementTriggersTicks() {
        val ticks = CatDragTicks(24f)
        ticks.start(100f, 50f, 0)
        repeat(30) {
            assertFalse(ticks.moved(100f + it % 2, 50f, it * 20L))
        }
        assertTrue(ticks.moved(124f, 50f, 600))
        assertFalse(ticks.moved(124f, 50f, 1200))
        assertTrue(ticks.moved(100f, 50f, 1300))
    }

    @Test fun fastDragIsRateLimitedAndNewGestureResetsAnchor() {
        val ticks = CatDragTicks(48f)
        ticks.start(0f, 0f, 0)
        assertFalse(ticks.moved(0f, 50f, 30))
        assertTrue(ticks.moved(0f, 80f, 80))
        assertFalse(ticks.moved(0f, 160f, 100))
        ticks.start(300f, 200f, 120)
        assertFalse(ticks.moved(300f, 201f, 500))
        assertTrue(ticks.moved(335f, 235f, 600))
    }
}
