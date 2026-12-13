package net.nexus.app.ui

import net.nexus.app.data.Server
import net.nexus.app.data.ServerTabs
import org.json.JSONObject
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

    @Test fun netherlandsIsInAiOnWifiAndLteWithoutChangingGames() {
        val wifi = s("🇳🇱 Нидерланды Wi-Fi")
        val mobile = s("🇳🇱 LTE #3 | WL bypass")
        assertTrue(ServerCategory.AI.accepts(wifi, wl = false))
        assertTrue(ServerCategory.AI.accepts(mobile, wl = true))
        assertTrue(ServerCategory.ALL.accepts(wifi, wl = false))
        assertTrue(ServerCategory.ALL.accepts(mobile, wl = true))
        assertTrue(ServerCategory.GAMES.accepts(wifi, wl = false))
        assertTrue(!ServerCategory.GAMES.accepts(mobile, wl = true))
        assertTrue(!ServerCategory.AI.accepts(s("🇩🇪 LTE #3 | WL bypass"), wl = true))
    }

    @Test fun explicitTabsOverrideCountryAndSurviveStorage() {
        val mobile = s("🇳🇱 LTE #3 | WL bypass")
        val configured = mobile.copy(tabs = ServerTabs.fromJson(JSONObject("""{"ai":false,"games":true}""")))
        val restored = Server.fromJson(JSONObject(configured.toJson().toString()))
        assertTrue(!ServerCategory.AI.accepts(restored, true))
        assertTrue(ServerCategory.GAMES.accepts(restored, true))
        assertTrue(ServerCategory.ALL.accepts(restored, true))
        val onlyAll = mobile.copy(tabs = ServerTabs(false, false))
        assertEquals(listOf(ServerCategory.ALL), ServerCategory.entries.filter { it.accepts(onlyAll, true) })
        assertEquals(null, ServerTabs.fromJson(JSONObject("""{"ai":"false","games":true}""")))
        assertEquals(null, Server.fromJson(mobile.toJson()).tabs)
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
