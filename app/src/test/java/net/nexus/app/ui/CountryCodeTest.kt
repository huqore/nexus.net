package net.nexus.app.ui

import net.nexus.app.data.Server
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CountryCodeTest {
    private fun s(name: String) = Server(id = name, name = name, protocol = "vless", network = "tcp", security = "reality", source = "LINK")

    @Test fun wifiSuffixIsNotFinland() {
        assertEquals("NL", countryCodeFor("🇳🇱 Нидерланды Wi-Fi"))
        assertEquals("SE", countryCodeFor("🇸🇪 Швеция Wi-Fi"))
        assertEquals("FI", countryCodeFor("🇫🇮 Финляндия Wi-Fi"))
    }

    @Test fun newCountries() {
        assertEquals("EE", countryCodeFor("Эстония"))
        assertEquals("AL", countryCodeFor("Албания"))
        assertEquals("EE", countryCodeFor("EE v2"))
    }

    @Test fun lteHostsMapToTheirNode() {
        assertEquals("DE", countryCodeFor("LTE #1 | WL bypass"))
        assertEquals("FI", countryCodeFor("LTE #2 | WL bypass"))
    }

    @Test fun categories() {
        assertTrue(ServerCategory.AI.accepts(s("Албания"), wl = false))
        assertTrue(ServerCategory.AI.accepts(s("LTE #2 | WL bypass"), wl = true))
        assertTrue(!ServerCategory.AI.accepts(s("LTE #1 | WL bypass"), wl = true))
        assertTrue(ServerCategory.GAMES.accepts(s("Эстония"), wl = false))
        assertTrue(!ServerCategory.GAMES.accepts(s("Финляндия"), wl = false))
    }

    @Test fun shapesAreNormalised() {
        ButtonShapes.all.forEach { d ->
            val r = ButtonShapes.radii(d.id)
            assertEquals(ButtonShapes.SAMPLES, r.size)
            assertEquals(d.id, 1f, r.max(), 1e-4f)
            assertTrue(d.id, r.min() > 0.4f)
        }
    }
}
