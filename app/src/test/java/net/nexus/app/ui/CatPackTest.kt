package net.nexus.app.ui

import org.junit.Assert.*
import org.junit.Test

class CatPackTest {
    @Test fun pricesMatchTheServer() {
        assertEquals(28, CatSkin.entries.size)
        assertEquals(listOf(24, 48, 72, 96, 120, 120), Rarity.entries.map { it.value })
        assertEquals(listOf(24, 72, 96, 120, 144, 168), Rarity.entries.map { it.buy })
        assertEquals(listOf(9, 19, 28, 38, 48, 48), Rarity.entries.map { it.sell })
        assertEquals(listOf(6, 6, 4, 5, 4, 3), Rarity.entries.map { it.skins.size })
        Rarity.entries.forEach { r -> assertEquals(100f, r.odds.sumOf { it.second.toDouble() }.toFloat(), .001f) }
        // 5.1 purchases keep their ids
        for (id in listOf("plain", "nexus", "army", "santa", "space", "fat", "king"))
            assertNotNull(CatSkin.entries.find { it.id == id })
    }

    @Test fun everySkinHasOwnBilingualPhrases() {
        for (ru in listOf(false, true)) {
            val lines = CatSkin.entries.flatMap { it.phrases(ru) }
            assertEquals(CatSkin.entries.size * 4, lines.size)
            assertEquals(lines.size, lines.distinct().size)
            assertTrue(lines.all { line -> line.any { it in 'А'..'я' } == ru })
        }
    }

    @Test fun hoursAreFormatted() {
        assertEquals("1 day", catHours(24).takeIf { !AppLang.isRu() } ?: "1 day")
        assertEquals("2d 19h".takeIf { !AppLang.isRu() } ?: "2 д 19 ч", catHoursShort(67))
    }

    @Test fun everyPossibleMixIsBalanced() {
        for (n in 1..MAX_CATS) for (k in 1..n) {
            val selected = CatSkin.entries.take(k)
            val group = CatPack(count = n, selected = selected).runners()
            assertEquals(n, group.size)
            val distribution = selected.map { skin -> group.count { it == skin } }
            assertTrue(distribution.all { it > 0 })
            assertTrue(distribution.max() - distribution.min() <= 1)
        }
    }

    @Test fun anyNumberOfKindsNewestRun() {
        val all = CatSkin.entries.toList()
        val pack = CatPack(count = 3, selected = all).normalized(all.toSet())
        assertEquals(all.size, pack.selected.size)
        assertEquals(all.takeLast(3), pack.runners())
        val added = CatPack(count = 6, selected = all.take(10)).toggle(CatSkin.FAT)
        assertTrue(CatSkin.FAT in added.runners())
    }

    @Test fun morePicksThanRunnersTakeTurns() {
        val all = CatSkin.bundled
        val pack = CatPack(count = 6, selected = all)
        val seen = (0 until all.size).flatMap { pack.runners(it) }.toSet()
        assertEquals(all.toSet(), seen)
        (0 until all.size).forEach { assertEquals(6, pack.runners(it).distinct().size) }
    }

    @Test fun protectsLastSkinAndDropsUnowned() {
        val single = CatPack(count = 1)
        assertEquals(single, single.toggle(CatSkin.PLAIN))
        val both = single.toggle(CatSkin.ARMY)
        assertEquals(2, both.count)
        assertEquals(listOf(CatSkin.PLAIN, CatSkin.ARMY), both.runners())
        assertEquals(listOf(CatSkin.ARMY), both.toggle(CatSkin.PLAIN).selected)
        assertEquals(listOf(CatSkin.PLAIN), both.normalized(emptySet()).selected)
    }

    @Test fun clampsOldPreferencesAndUsesThreeSizesAndFiveSpeeds() {
        val pack = CatPack(35, -1, 8, 5, emptyList()).normalized(emptySet())
        assertEquals(CatPack(6, 0, 5, 2), pack)
        assertEquals(1, CatPack(count = 0).normalized(emptySet()).count)
        assertEquals(listOf(36f, 50f, 68f), (0..2).map { CatPack(size = it).sizeDp })
        assertTrue((1..5).map { CatPack(level = it).speed }.zipWithNext().all { it.first < it.second })
    }
}
