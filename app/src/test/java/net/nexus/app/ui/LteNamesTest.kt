package net.nexus.app.ui

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

class LteNamesTest {
    private val locale = Locale.getDefault()
    @Before fun ru() { Locale.setDefault(Locale("ru")) }
    @After fun back() { Locale.setDefault(locale) }

    @Test fun lteOneIsGermanyAndLteTwoIsFinland() {
        assertEquals("Германия LTE #1", cleanServerName("🇪🇺 LTE #1 | WL bypass "))
        assertEquals("Финляндия LTE #2", cleanServerName("🇪🇺 LTE #2 | WL bypass "))
        assertEquals("DE", countryCodeFor("🇪🇺 LTE #1 | WL bypass "))
        assertEquals("FI", countryCodeFor("🇪🇺 LTE #2 | WL bypass "))
    }

    @Test fun panelFlagSelectsBothLabelAndIcon() {
        val name = "🇳🇱 LTE #3 | WL bypass"
        assertEquals("NL", countryCodeFor(name))
        assertEquals("Нидерланды LTE #3", cleanServerName(name))
        assertEquals("Швеция LTE #3", cleanServerName(name.replace("🇳🇱", "🇸🇪")))
        assertEquals("NL", countryCodeFor("🇳🇱 Германия LTE #1 | WL bypass"))
        assertEquals("Нидерланды LTE #2", cleanServerName("LTE 2 🇳🇱 | WL bypass"))
    }

    @Test fun panelCountryBeatsGenericFlagAndOldNumbers() {
        assertEquals("Нидерланды LTE #1", cleanServerName("🇪🇺 Нидерланды LTE #1 | WL bypass"))
        assertEquals("Япония LTE #17", cleanServerName("🇪🇺 🇯🇵 lte # 17 | WL bypass"))
        assertEquals("Франция LTE #7", cleanServerName("France LTE #7 | WL bypass"))
        assertEquals("WL", countryCodeFor("🇪🇺 LTE #3 | WL bypass"))
        assertEquals("LTE #3", cleanServerName("🇪🇺 LTE #3 | WL bypass"))
    }

    @Test fun flagWithoutArtworkStillHasACountry() {
        assertEquals("NP", countryCodeFor("🇳🇵 LTE 4"))
        assertEquals("🇳🇵", Flags.emojiFor("NP"))
        assertEquals("Непал LTE #4", cleanServerName("🇳🇵 LTE 4"))
    }
}
