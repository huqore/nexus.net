package net.nexus.app.core

import net.nexus.app.data.Server
import net.nexus.app.data.Store

/** Delay of one server, ms. Blocks for as long as the core waits, so call it off the main thread. */
object ServerPing {
    const val FAILED = -2

    /** A real request through the server. */
    fun full(s: Server, url: String): Int {
        val cfg = runCatching { ConfigBuilder.forPing(s) }.getOrNull() ?: return FAILED
        return runCatching { XrayCore.measure(cfg, url).toInt() }.getOrNull()?.takeIf { it > 0 } ?: FAILED
    }

    /** LTE servers only: the delay to the CDN entrance. */
    fun entrance(s: Server): Int {
        if (!Store.isWlBypass(s)) return FAILED
        val cfg = runCatching { ConfigBuilder.forPing(s) }.getOrNull() ?: return FAILED
        return CdnPing.measure(cfg).takeIf { it > 0 } ?: FAILED
    }

    /** LTE servers only: one request to the node through the CDN. A lost packet on mobile data is not a dead server, so it asks twice. */
    private fun throughCdn(s: Server): Int {
        if (!Store.isWlBypass(s)) return FAILED
        val cfg = runCatching { ConfigBuilder.forPing(s) }.getOrNull() ?: return FAILED
        repeat(2) { CdnPing.roundTrip(cfg).let { if (it > 0) return it } }
        return FAILED
    }

    /** The node itself has answered. */
    fun sure(s: Server, url: String): Int = throughCdn(s).takeIf { it > 0 } ?: full(s, url)

    /** LTE through the CDN: a cold full ping often times out though the tunnel works; then the entrance counts. */
    fun measure(s: Server, url: String): Int = sure(s, url).takeIf { it > 0 } ?: entrance(s)
}
