package net.nexus.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CrumblePhysicsTest {
    private fun world(): PhysWorld = PhysWorld().apply { setBounds(0f, 0f, 1000f, 2000f) }

    @Test fun boxesFallStackAndSettle() {
        val w = world()
        // a column of cards dropped onto each other, slightly offset and tilted
        val sizes = listOf(800f to 180f, 400f to 160f, 400f to 160f, 600f to 120f, 300f to 300f, 700f to 90f)
        sizes.forEachIndexed { i, (bw, bh) ->
            w.bodies += PhysBody(i + 1).apply { setBox(bw, bh); px = 500f + (i % 3 - 1) * 60f; py = 300f + i * 260f; ang = 0.15f * (i % 2 * 2 - 1) }
        }
        repeat(60 * 8) { w.step(1f / 60f, 2700f) } // 8 s
        for (b in w.bodies) {
            assertTrue("body ${b.id} at rest (v=${b.vx},${b.vy} w=${b.w})", abs(b.vx) < 30f && abs(b.vy) < 30f && abs(b.w) < 0.3f)
            assertTrue("body ${b.id} inside (x=${b.px} y=${b.py})", b.px in -1f..1001f && b.py in -1f..2001f)
            val reach = maxOf(b.hw, b.hh)
            assertTrue("body ${b.id} not under the floor", b.py - 2f <= 2000f - minOf(b.hw, b.hh))
            assertTrue(reach > 0f)
        }
    }

    @Test fun kinematicBoxPushesOthers() {
        val w = world()
        val a = PhysBody(1).apply { setBox(200f, 200f); px = 500f; py = 1890f }
        val pusher = PhysBody(2).apply { setBox(200f, 200f); px = 250f; py = 1890f; freeze() }
        w.bodies += a; w.bodies += pusher
        repeat(60) { pusher.px += 6f; pusher.vx = 360f; w.step(1f / 60f, 2700f) }
        assertTrue("pushed right (x=${a.px})", a.px > 560f)
    }
}
