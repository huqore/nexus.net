package net.nexus.app.ui

import org.junit.Assert.*
import org.junit.Test

class CatPackTest {
    @Test fun exactShopOrderAndBilingualPhrases() {
        assertEquals(listOf("plain", "nexus", "army", "santa", "space", "fat", "king"), CatSkin.entries.map { it.id })
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 7), CatSkin.entries.map { it.days })
        for (ru in listOf(false, true)) {
            val lines = CatSkin.entries.flatMap { it.phrases(ru) }
            assertEquals(lines.size, lines.distinct().size)
            assertTrue(lines.all { line -> line.any { it in 'А'..'я' } == ru })
        }
    }

    @Test fun everyPossibleMixIsBalanced() {
        for (n in 1..MAX_CATS) for (k in 1..minOf(n, CatSkin.entries.size)) {
            val selected = CatSkin.entries.take(k)
            val group = CatPack(count = n, selected = selected).runners()
            assertEquals(n, group.size)
            val distribution = selected.map { skin -> group.count { it == skin } }
            assertTrue(distribution.all { it > 0 })
            assertTrue(distribution.max() - distribution.min() <= 1)
            assertEquals(selected, group.take(k))
        }
    }

    @Test fun protectsLastSkinAndDropsUnowned() {
        val single = CatPack(count = 1)
        assertEquals(single, single.toggle(CatSkin.PLAIN))
        val both = single.toggle(CatSkin.ARMY)
        assertEquals(2, both.count)
        assertEquals(listOf(CatSkin.PLAIN, CatSkin.ARMY), both.runners())
        assertEquals(listOf(CatSkin.ARMY), both.toggle(CatSkin.PLAIN).selected)
        assertEquals(listOf(CatSkin.PLAIN), both.normalized(emptySet()).selected)
        assertEquals(single, both.copy(count = 1).normalized(CatSkin.entries.toSet()))
    }

    @Test fun noSeventhRunnerFromMixOrOldPreferences() {
        val all = CatSkin.entries.toSet()
        for (old in 7..10) {
            val pack = CatPack(count = old, selected = all.toList()).normalized(all)
            assertEquals(6, pack.count)
            assertEquals(6, pack.selected.size)
            assertEquals(6, pack.runners().size)
            assertEquals(pack, pack.toggle(CatSkin.KING))
        }
    }

    @Test fun clampsOldPreferencesAndUsesThreeSizesAndFiveSpeeds() {
        val pack = CatPack(35, -1, 8, 5, emptyList()).normalized(emptySet())
        assertEquals(CatPack(6, 0, 5, 2), pack)
        assertEquals(1, CatPack(count = 0).normalized(emptySet()).count)
        assertEquals(listOf(36f, 50f, 68f), (0..2).map { CatPack(size = it).sizeDp })
        assertTrue((1..5).map { CatPack(level = it).speed }.zipWithNext().all { it.first < it.second })
    }
}
