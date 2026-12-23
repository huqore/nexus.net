package net.nexus.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreditsDrumTest {
    @Test fun theDrumHasNoEnd() {
        assertEquals(1f, drumOffset(0, 10f, 11), .001f)
        assertEquals(-1f, drumOffset(10, 0f, 11), .001f)
        for (p in -400..400) for (i in 0 until 11) assertTrue(kotlin.math.abs(drumOffset(i, p / 7f, 11)) <= 5.51f)
    }

    @Test fun aTapTurnsTheShortWay() {
        assertEquals(22f, drumTarget(0, 20f, 11), .001f)
        assertEquals(-1f, drumTarget(10, 0f, 11), .001f)
    }
}
