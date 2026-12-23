package net.nexus.app.ui

import net.nexus.app.data.Server
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GlobeMapTest {
    private fun s(name: String, ping: Int = -1) = Server(id = name, name = name, protocol = "vless", network = "tcp", security = "reality", source = "LINK", pingMs = ping)

    @Test fun twoServersOfOneCountryShareAFlagAndTheQuickerOneIsPicked() {
        val spots = GlobeMap.spots(listOf(s("Германия 1", 41), s("Германия 2", 37), s("Швеция", -1), s("Швеция 2", 60)))
        assertEquals(listOf("DE", "SE"), spots.map { it.code })
        assertEquals("Германия 2", spots[0].nearest.name)
        assertEquals("Швеция 2", spots[1].nearest.name) // a server that did not answer never wins
    }

    @Test fun bypassServersStandInsideRussiaApartFromTheOrdinaryOnes() {
        val spots = GlobeMap.spots(listOf(s("Германия", 41), s("LTE #1 | WL bypass"), s("🇳🇱 LTE #3 | WL bypass"), s("🇯🇵 LTE #7 | WL bypass"), s("WL bypass")))
        assertEquals(5, spots.size)
        assertEquals(5, spots.map { it.id }.toSet().size)
        val wl = spots.filter { it.wl }
        assertEquals(4, wl.size)
        assertTrue(wl.all { it.lon > 50 && it.lat > 50 })
        for (a in wl) for (b in wl) if (a !== b) assertTrue(abs(a.lat - b.lat) + abs(a.lon - b.lon) > 8)
    }

    @Test fun serverWithoutACountryStaysOffTheMap() {
        assertTrue(GlobeMap.spots(listOf(s("Мой сервер"))).isEmpty())
        assertNotNull(GlobeMap.place("AL")); assertNotNull(GlobeMap.place("RU")); assertNotNull(GlobeMap.place("PE"))
    }

    @Test fun chartAndTurnGoThereAndBack() {
        val v = globeVec(52.2f, 21f)
        val q = GlobeChart.turn.of(v); val k = GlobeChart.stretch(q[2])
        val back = GlobeChart.place(GlobeChart.pos(q[0] * k), 1 - GlobeChart.pos(q[1] * k))!!
        for (i in 0..2) assertEquals(v[i], back[i], 1e-3f)
        assertNull(GlobeChart.place(0f, 0f)) // the corner lies outside the planet
    }

    @Test fun chosenPlaceFacesTheViewer() {
        val q = GlobeTurn(50f, 10f).of(globeVec(50f, 10f))
        assertEquals(0f, q[0], 1e-4f); assertEquals(0f, q[1], 1e-4f); assertEquals(1f, q[2], 1e-4f)
    }
}
