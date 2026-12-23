package net.nexus.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusSyncTest {
    private fun s(id: String, name: String, ping: Int = -1, out: String = "[]") =
        Server(id = id, name = name, protocol = "vless", network = "tcp", security = "reality", source = "BFF", outbounds = out, pingMs = ping)

    @Test fun refreshKeepsIdsAndPings() {
        val list = listOf(Provider(id = NexusSync.PROVIDER_ID, name = "NEXUS", servers = listOf(s("node_de_1", "DE", 38), s("node_fi_1", "FI", 45))))
        // Fallback source: random ids, no pings
        val fresh = listOf(s("uuid-1", "DE"), s("uuid-2", "FI"), s("uuid-3", "NL"))
        val out = NexusSync.withNexus(list, fresh, 0, 0, 0, 0)
        val servers = out.single().servers
        assertEquals(listOf("node_de_1", "node_fi_1", "uuid-3"), servers.map { it.id })
        assertEquals(listOf(38, 45, -1), servers.map { it.pingMs })
    }

    @Test fun directSubscriptionKeepsTabsUntilTheNextHandshake() {
        val old = s("chosen", "🇳🇱 LTE #3 | WL bypass", 114).copy(tabs = ServerTabs(false, true))
        val fresh = s("new", "🇳🇱 LTE #3 | WL bypass").copy(source = "LINK")
        val cached = NexusSync.mergeServers(listOf(old), listOf(fresh)).single()
        assertEquals(old.tabs, cached.tabs)
        val updated = NexusSync.mergeServers(listOf(cached), listOf(old.copy(tabs = ServerTabs(true, false)))).single()
        assertEquals(ServerTabs(true, false), updated.tabs)
        assertEquals("chosen", updated.id)
        assertEquals(114, updated.pingMs)
    }

    @Test fun subscriptionUrlGroupIsFoldedIntoOne() {
        val list = listOf(
            Provider(id = NexusSync.PROVIDER_ID, name = "NEXUS", servers = listOf(s("a", "DE"))),
            Provider(id = "x", name = "NEXUS sub", url = "https://chad.nexus-net.xyz/abc", servers = listOf(s("b", "DE"))),
            Provider(id = "other", name = "Other", url = "https://example.com/sub", servers = listOf(s("c", "US"))),
        )
        val out = NexusSync.withNexus(list, listOf(s("new", "DE")), 0, 0, 0, 0)
        assertEquals(listOf(NexusSync.PROVIDER_ID, "other"), out.map { it.id })
        assertEquals("a", out.first().servers.single().id)
    }

    @Test fun withoutNexusDropsOnlyNexus() {
        val list = listOf(
            Provider(id = NexusSync.PROVIDER_ID, name = "NEXUS", servers = listOf(s("a", "DE"))),
            Provider(id = "other", name = "Other", url = "https://example.com/sub", servers = listOf(s("c", "US"))),
        )
        val out = NexusSync.withoutNexus(list)
        assertEquals(listOf("other"), out.map { it.id })
        assertTrue(out.none { NexusSync.isNexus(it) })
    }

    @Test fun idsSurviveSpellingDifferencesBetweenSources() {
        val list = listOf(Provider(id = NexusSync.PROVIDER_ID, name = "NEXUS", servers = listOf(s("lte1", "🇩🇪 Германия LTE #1 | WL", 90))))
        val out = NexusSync.withNexus(list, listOf(s("uuid-9", "Германия LTE 1 WL")), 0, 0, 0, 0)
        assertEquals("lte1", out.single().servers.single().id)
    }

    @Test fun fallbackSourceWithoutTheSelectedServerKeepsIt() {
        val list = listOf(Provider(id = NexusSync.PROVIDER_ID, name = "NEXUS", servers = listOf(s("de", "Германия"), s("lte1", "Германия LTE #1 | WL"))))
        // the subscription URL lacks the LTE node: the user's pick must not vanish (and fall back to "Германия")
        val merged = NexusSync.withNexus(list, listOf(s("x", "Германия")), 0, 0, 0, 0)
        val kept = NexusSync.keepSelected(list, merged, "lte1")
        assertTrue(kept.single().servers.any { it.id == "lte1" })
        assertEquals(merged, NexusSync.keepSelected(list, merged, "de"))
    }

    @Test fun lostServerIsReplacedByItsNearestKin() {
        val all = listOf(s("1", "Швеция Wi-Fi"), s("2", "🇩🇪 Германия Wi-Fi"), s("3", "🇳🇱 LTE #1 | WL bypass"))
        assertEquals("2", NexusSync.replacementFor(all, "🇩🇪 Германия Wi-Fi", false)?.id)
        assertEquals("2", NexusSync.replacementFor(all, "Германия Wi-Fi", false)?.id)
        // renamed or removed: stay in the same group
        assertEquals("3", NexusSync.replacementFor(all, "LTE #9 | WL bypass", true)?.id)
        assertEquals("1", NexusSync.replacementFor(all, "Польша", false)?.id)
        assertEquals(null, NexusSync.replacementFor(emptyList(), "Польша", false))
    }

    @Test fun oldDefaultStyleMovesToNexusOnce() {
        fun style(json: String) = Store.styleFrom(org.json.JSONObject(json))
        assertEquals(DesignStyle.NEXUS, style("{}"))
        assertEquals(DesignStyle.NEXUS, style("""{"designStyle":"material3"}"""))
        assertEquals(DesignStyle.LIQUID_GLASS, style("""{"designStyle":"liquid_glass"}"""))
        assertEquals(DesignStyle.FLUENT, style("""{"designStyle":"fluent"}"""))
        // chosen again after the update: kept
        assertEquals(DesignStyle.MATERIAL3, style("""{"designStyle":"material3","nexusBgLevel":3}"""))
    }
}
