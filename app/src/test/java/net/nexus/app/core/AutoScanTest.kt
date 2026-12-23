package net.nexus.app.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import net.nexus.app.data.Server
import net.nexus.app.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoScanTest {
    private fun s(name: String, ping: Int = -1) = Server(id = name, name = name, protocol = "vless", network = "tcp", security = "reality", source = "LINK", pingMs = ping)
    private fun scan(full: (Server) -> Int, entrance: (Server) -> Int = { -2 }) = AutoScan(CoroutineScope(Dispatchers.IO), full, entrance)

    @Test fun theOldPingDoesNotMatterOnlyTheNewOne() = runBlocking {
        val now = mapOf("Швеция" to 500, "Германия" to 90, "Финляндия" to 40)
        val r = scan({ now.getValue(it.name) }).run(listOf(s("Швеция", 20), s("Германия", 30), s("Финляндия", 300))) {}
        assertEquals("Финляндия", r.best?.name); assertEquals(3, r.pings.size)
    }

    @Test fun aSilentServerDoesNotHoldTheOthers() = runBlocking {
        val t = System.nanoTime()
        val r = scan({ if (it.name == "a") { Thread.sleep(7_000); 1 } else 80 }).run(listOf(s("a"), s("b"))) {}
        assertEquals("b", r.best?.name)
        assertTrue((System.nanoTime() - t) / 1e6 < 4_000)
    }

    @Test fun deadServersGiveNoWinner() = runBlocking {
        val r = scan({ -2 }).run(listOf(s("a"), s("b"))) {}
        assertNull(r.best); assertEquals(mapOf("a" to -2, "b" to -2), r.pings)
    }

    @Test fun lteFallsBackToTheEntranceButARealAnswerWins() = runBlocking {
        val both = listOf(s("LTE 1"), s("LTE 2"))
        assertEquals("LTE 2", scan({ -2 }, { if (it.name == "LTE 2") 30 else 60 }).run(both) {}.best?.name)
        assertEquals("LTE 1", scan({ if (it.name == "LTE 1") 700 else -2 }, { 30 }).run(both) {}.best?.name)
    }

    @Test fun theOtherGroupIsAskedOnlyWhenTheFirstIsDead() = runBlocking {
        val asked = java.util.Collections.synchronizedList(ArrayList<String>())
        fun with(lte: Int) = scan({ asked += it.name; if (it.name.startsWith("LTE")) lte else 40 })
        assertEquals("LTE 1", with(300).run(listOf(s("LTE 1")), listOf(s("Германия"))) { _, _ -> }.best?.name)
        assertEquals(listOf("LTE 1"), asked.toList())
        val r = with(-2).run(listOf(s("LTE 1")), listOf(s("Германия"))) { _, _ -> }
        assertEquals("Германия", r.best?.name); assertEquals(mapOf("LTE 1" to -2, "Германия" to 40), r.pings)
    }

    @Test fun lteDoesNotWaitForAHangingRequestWhenTheEntranceIsKnown() = runBlocking {
        val t = System.nanoTime()
        val r = scan({ Thread.sleep(7_000); -2 }, { 35 }).run(listOf(s("LTE 1"), s("LTE 2"))) {}
        assertEquals(35, r.pings.getValue(r.best!!.id)); assertTrue((System.nanoTime() - t) / 1e6 < 3_200)
    }

    @Test fun aFewLateOnesAreNotWaitedForButACloseOneIs() = runBlocking {
        val t = System.nanoTime()
        val r = scan({ when (it.name) { "a" -> { Thread.sleep(100); 90 }; "b" -> { Thread.sleep(500); 60 }; else -> { Thread.sleep(5_000); 1 } } }).run(listOf(s("a"), s("b"), s("c"))) {}
        assertEquals("b", r.best?.name); assertTrue((System.nanoTime() - t) / 1e6 < 1_800)
    }

    @Test fun candidatesFollowTheNetwork() {
        val all = listOf(s("Германия"), s("LTE #1 | WL bypass"))
        assertEquals(listOf("Германия"), Store.autoCandidates(all, onWifi = true, follow = true).map { it.name })
        assertEquals(listOf("LTE #1 | WL bypass"), Store.autoCandidates(all, onWifi = false, follow = true).map { it.name })
        assertEquals(listOf("Германия"), Store.autoCandidates(all, onWifi = false, follow = false).map { it.name })
        assertEquals(1, Store.autoCandidates(all.takeLast(1), onWifi = true, follow = true).size)
    }
}
