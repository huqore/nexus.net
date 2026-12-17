package net.nexus.app.ui

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The server's /api/v1/client/cat-market answer (default settings plus a new, a retired and a renamed skin). */
class CatCatalogTest {
    private val json = JSONObject(javaClass.classLoader!!.getResource("cat-market-sample.json")!!.readText())

    @Test fun readsServerSettings() {
        val art = File.createTempFile("robo", ".webp")
        val c = CatCatalog.parse(json) { id, v -> if (id == "robo" && v == "v1") art else null }
        assertEquals(29, c.skins.size)
        assertEquals(168, c.buy(Rarity.MYTHIC))
        assertEquals(120, c.value(Rarity.MYTHIC))
        assertEquals(48, c.sell(Rarity.MYTHIC))
        assertEquals(72, c.reserveHours)
        assertEquals(listOf(Rarity.COMMON to 80f, Rarity.RARE to 16f, Rarity.SUPER to 3.5f, Rarity.EPIC to .5f), c.odds(Rarity.COMMON))
        assertEquals(listOf("galaxy", "fat", "eclipse"), c.hero.map { it.id })
        val robo = c.skins.single { it.id == "robo" }
        assertEquals(art, robo.artFile)
        assertEquals(listOf("Бип"), robo.phrases(true))
        assertTrue(c.skins.single { it.id == "nexus" }.hidden)
        assertEquals("Пчела", c.skins.single { it.id == "bee" }.ru)
        assertEquals(CatSkin.FAT.phrases(true), c.skins.single { it.id == "fat" }.phrases(true))
    }

    @Test fun newSkinWithoutArtIsLeftOut() {
        val c = CatCatalog.parse(json) { _, _ -> null }
        assertNull(c.skins.find { it.id == "robo" })
        assertEquals(28, c.skins.size)
    }

    @Test fun brokenOddsAreRejected() {
        val bad = JSONObject(json.toString())
        bad.getJSONObject("cases").getJSONObject("mythic").put("mythic", 9999)
        assertTrue(runCatching { CatCatalog.parse(bad) { _, _ -> null } }.isFailure)
    }
}
