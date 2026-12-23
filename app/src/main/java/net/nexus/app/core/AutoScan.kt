package net.nexus.app.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import net.nexus.app.data.Server
import java.util.concurrent.ConcurrentHashMap

/**
 * Compares the servers right before Auto connects, so it never goes by a delay measured hours ago.
 * The servers of the current network go first; the others are asked only when none of those is alive.
 * Waits as long as it can change anything: whoever is [LAG_MS] later than the first answer has lost already.
 */
class AutoScan(
    private val scope: CoroutineScope,
    private val full: (Server) -> Int,
    private val entrance: (Server) -> Int = { ServerPing.FAILED },
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    /** What is known so far: ms by server id, [ServerPing.FAILED] for the ones that did not answer. */
    class Result(val best: Server?, val pings: Map<String, Int>)

    /** [first], and when nobody there answers, [then]. */
    suspend fun run(first: List<Server>, then: List<Server>, onStep: (List<Server>, Map<String, Int>) -> Unit): Result {
        val a = run(first) { onStep(first, it) }
        if (a.best != null || then.isEmpty()) return a
        val b = run(then) { onStep(then, it) }
        return Result(b.best, a.pings + b.pings)
    }

    suspend fun run(servers: List<Server>, onStep: (Map<String, Int>) -> Unit): Result {
        val begun = java.util.concurrent.atomic.AtomicInteger()
        val sure = ConcurrentHashMap<String, Int>(); val rough = ConcurrentHashMap<String, Int>()
        val gate = Semaphore(PARALLEL)
        // The core's ping cannot be interrupted: the late ones finish on their own and are ignored.
        val jobs = servers.flatMap { s ->
            listOf(
                scope.launch(Dispatchers.IO) { gate.withPermit { begun.incrementAndGet(); sure[s.id] = runCatching { full(s) }.getOrDefault(ServerPing.FAILED) } },
                scope.launch(Dispatchers.IO) { runCatching { entrance(s) }.getOrDefault(ServerPing.FAILED).let { if (it > 0) rough[s.id] = it } },
            )
        }
        val start = clock(); var told = -1; var answered1 = -1L
        try {
            while (true) {
                val seen = HashMap(sure)
                if (seen.size != told) { told = seen.size; onStep(merge(seen, rough)) }
                val spent = clock() - start
                if (answered1 < 0 && seen.values.any { it > 0 }) answered1 = spent
                val late = answered1 >= 0 && spent - answered1 > LAG_MS && begun.get() >= servers.size
                // LTE: the entrance is known, the first request through a cold CDN may hang for long
                if (seen.size >= servers.size || spent > LIMIT_MS || late || spent > PATIENCE_MS && (answered1 >= 0 || rough.isNotEmpty())) break
                delay(40)
            }
        } finally { jobs.forEach { it.cancel() } }
        val known = merge(HashMap(sure), rough)
        onStep(known)
        val answered = servers.filter { (sure[it.id] ?: 0) > 0 }
        val best = answered.minByOrNull { sure.getValue(it.id) } ?: servers.filter { (rough[it.id] ?: 0) > 0 }.minByOrNull { rough.getValue(it.id) }
        return Result(best, known)
    }

    private fun merge(sure: Map<String, Int>, rough: Map<String, Int>): Map<String, Int> =
        rough + sure.filter { (id, ms) -> ms > 0 || id !in rough }

    companion object {
        const val PARALLEL = 6
        const val LAG_MS = 900L
        const val PATIENCE_MS = 2_600L
        const val LIMIT_MS = 4_000L
    }
}
