package net.nexus.app.ui

import org.junit.Assert.*
import org.junit.Test

class CatShakeDetectorTest {
    @Test fun ignoresWalkingSingleBumpsAndUnrelatedMovements() {
        val d = CatShakeDetector(true)
        repeat(50) { assertFalse(d.sample(it * 20L, if (it % 2 == 0) 8f else -8f, 3f, 1f)) }
        assertFalse(d.sample(1100, 25f, 0f, 0f))
        assertFalse(d.sample(1120, -25f, 0f, 0f))
        assertFalse(d.sample(1250, 25f, 0f, 0f))
        assertFalse(d.sample(1350, 0f, 25f, 0f))
        assertFalse(d.sample(1800, -25f, 0f, 0f))
    }

    @Test fun strongShakesRepeatAfterCooldown() {
        val d = CatShakeDetector(true)
        assertFalse(d.sample(0, 0f, 16f, 1f))
        assertTrue(d.sample(100, 1f, -18f, 0f))
        assertFalse(d.sample(220, 0f, 16f, 1f))
        assertFalse(d.sample(320, 0f, -18f, 0f))
        assertFalse(d.sample(800, 0f, 0f, 19f))
        assertTrue(d.sample(930, 0f, 0f, -19f))
    }

    @Test fun rawAccelerometerRemovesGravity() {
        val d = CatShakeDetector(false)
        repeat(30) { assertFalse(d.sample(it * 20L, 0f, 0f, 9.81f)) }
        assertFalse(d.sample(600, 19f, 0f, 9.81f))
        assertTrue(d.sample(680, -21f, 0f, 9.81f))
    }
}
