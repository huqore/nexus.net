package net.nexus.app.core

import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

/**
 * Latency of an LTE (Yandex CDN) server when the full ping can't answer in time.
 *
 * The normal ping starts a fresh core and makes a real request through the proxy. Through the CDN in
 * packet-up mode the first exchange of a cold connection is slow (the CDN holds the start of the
 * response), so that ping times out although the running tunnel works fine (Happ shows the same
 * empty first ping). Here we time a TLS handshake with the CDN edge under the server's own name:
 * the real delay to the entrance, and proof the CDN serves this resource (wrong/blocked = no ping).
 *
 * [roundTrip] is the number to show: one small request on an open connection, phone - CDN - our node
 * and back. The full ping of a cold core adds every handshake on top and says 700-1100 ms for the
 * same server, so the list jumped between that and the entrance.
 */
object CdnPing {
    /** Handshake time in ms, or -2 if the edge is unreachable or doesn't serve this name. */
    fun measure(pingConfig: String, timeoutMs: Int = 5_000): Int = open(pingConfig, timeoutMs) { _, _, ms -> ms }

    /** One request to the node behind the CDN, ms; -2 when the CDN or the node does not answer. */
    fun roundTrip(pingConfig: String, timeoutMs: Int = 3_000): Int = open(pingConfig, timeoutMs) { ssl, target, _ ->
        val input = java.io.BufferedInputStream(ssl.inputStream)
        // the first one may wait for the CDN to reach the node, the best of the next ones is the delay itself:
        // mobile data wakes up slowly and jitters, so one sample would often show double
        var best = -2
        for (i in 0 until 5) {
            val start = System.nanoTime()
            val ask = "GET ${target.path}/${java.util.UUID.randomUUID()} HTTP/1.1\r\nHost: ${target.host}\r\nUser-Agent: Mozilla/5.0\r\nAccept: */*\r\nConnection: keep-alive\r\n\r\n"
            val code = runCatching { ssl.outputStream.write(ask.toByteArray()); ssl.outputStream.flush(); answer(input) }.getOrNull() ?: break
            val ms = ((System.nanoTime() - start) / 1_000_000).toInt().coerceAtLeast(1)
            // 502-504: the CDN is fine, the node behind it is not
            if (code.status !in 200..499) return@open -2
            if (best < 0 || ms < best) best = ms
            if (!code.reusable) break
        }
        best
    }

    internal class Answer(val status: Int, val reusable: Boolean)

    /** Reads one answer with its body, so that the connection can be used again. */
    internal fun answer(input: java.io.InputStream): Answer? {
        fun line(): String? {
            val b = StringBuilder()
            while (true) { val c = input.read(); if (c < 0) return null; if (c == '\n'.code) return b.toString().trimEnd('\r'); if (b.length < 16_384) b.append(c.toChar()) }
        }
        val status = line()?.split(' ')?.getOrNull(1)?.toIntOrNull() ?: return null
        var length = -1L; var close = false
        while (true) {
            val h = line() ?: return Answer(status, false)
            if (h.isEmpty()) break
            if (h.startsWith("Content-Length:", true)) length = h.substringAfter(':').trim().toLongOrNull() ?: -1
            if (h.startsWith("Connection:", true) && h.contains("close", true)) close = true
        }
        if (close || length !in 0..65_536) return Answer(status, false)
        repeat(length.toInt()) { if (input.read() < 0) return Answer(status, false) }
        return Answer(status, true)
    }

    private class Target(val host: String, val path: String)

    private fun open(pingConfig: String, timeoutMs: Int, use: (SSLSocket, Target, Int) -> Int): Int = runCatching {
        val proxy = JSONObject(pingConfig).getJSONArray("outbounds").let { arr ->
            (0 until arr.length()).map { arr.getJSONObject(it) }.first { it.optString("tag") == "proxy" }
        }
        val srv = proxy.getJSONObject("settings").getJSONArray("vnext").getJSONObject(0)
        val host = srv.getString("address")
        val port = srv.optInt("port", 443)
        val sni = proxy.optJSONObject("streamSettings")?.optJSONObject("tlsSettings")?.optString("serverName")
            ?.takeIf { it.isNotBlank() } ?: host
        val http = proxy.optJSONObject("streamSettings")?.let { it.optJSONObject("xhttpSettings") ?: it.optJSONObject("splithttpSettings") }
        val target = Target(http?.optString("host")?.takeIf { it.isNotBlank() } ?: sni, "/" + http?.optString("path").orEmpty().substringBefore('?').trim('/'))
        handshake(host, port, sni, timeoutMs) { ssl, ms -> use(ssl, target, ms) }
    }.getOrDefault(-2)

    private fun handshake(host: String, port: Int, sni: String, timeoutMs: Int, use: (SSLSocket, Int) -> Int): Int {
        val start = System.nanoTime()
        Socket().use { raw ->
            raw.connect(InetSocketAddress(host, port), timeoutMs)
            raw.soTimeout = timeoutMs
            val ssl = SSLContext.getDefault().socketFactory.createSocket(raw, sni, port, false) as SSLSocket
            ssl.use {
                it.sslParameters = it.sslParameters.apply { serverNames = listOf(SNIHostName(sni)) }
                it.startHandshake() // certificate must be valid for the name: the CDN really serves it
                return use(it, ((System.nanoTime() - start) / 1_000_000).toInt().coerceAtLeast(1))
            }
        }
    }
}
