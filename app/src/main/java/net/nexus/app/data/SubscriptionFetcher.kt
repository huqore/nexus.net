package net.nexus.app.data

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class FetchResult(
    val name: String,
    val servers: List<Server>,
    val upload: Long = 0,
    val download: Long = 0,
    val total: Long = 0,
    val expireAt: Long = 0,
    val announce: String = "",
    val channelUrl: String = "",
    val supportUrl: String = "",
    val siteUrl: String = "",
)

/** Downloads a subscription URL and turns it into servers + account info (traffic, expiry, links). */
object SubscriptionFetcher {

    private const val MAX_BYTES = 8 * 1024 * 1024

    /**
     * NEXUS links (chad.<our domain>/…) are tried on every NEXUS domain, the working one first, so a
     * blocked domain falls back to the mirror. Other subscriptions are fetched exactly as given.
     */
    fun fetch(url: String, hwid: String? = null): FetchResult {
        val variants = ApiHosts.subscriptionUrlVariants(url.trim())
        // Direct first; on a whitelist-only network retry through the running VPN tunnel
        return net.nexus.app.vpn.TunnelRoute.directThenTunnel { proxy ->
            // NEXUS links: settle on the fastest domain first (cached), so a blocked one costs ~1.5 s, not 15 s
            if (proxy == null && variants.size > 1) runCatching { net.nexus.app.auth.TelegramAuthManager.pickFastestDomain() }
            var last: java.io.IOException? = null
            for (variant in ApiHosts.subscriptionUrlVariants(url.trim())) {
                try {
                    return@directThenTunnel fetchOne(variant, hwid, proxy)
                } catch (e: java.io.IOException) {
                    last = e
                }
            }
            throw last ?: java.io.IOException("Subscription unreachable")
        }
    }

    /**
     * One download on the app's shared OkHttp client: pooled + HTTP/2 connections (reused across
     * refreshes), DNS-over-HTTPS fallback when a domain is DNS-blocked, gzip, and a 6 s connect timeout
     * (it was a fresh HttpURLConnection with a 15 s connect timeout per domain).
     */
    private fun fetchOne(url: String, hwid: String? = null, proxy: java.net.Proxy? = null): FetchResult {
        val trimmed = url.trim()
        if (!net.nexus.app.security.UrlValidator.isSecureUrl(trimmed, allowLoopback = true)) {
            error("Insecure subscription URL: HTTPS is required to protect credentials")
        }
        val model = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
        val request = okhttp3.Request.Builder()
            .url(trimmed)
            .header("Cache-Control", "no-cache, no-store, must-revalidate")
            .header("Pragma", "no-cache")
            .header("User-Agent", "Happ/3.4.1 (NEXUS.net; Android $model)")
            .header("Accept", "*/*")
            .apply {
                if (!hwid.isNullOrBlank()) {
                    // Remnawave fills the device card from exactly these headers; without x-device-os /
                    // x-ver-os the device showed up with an empty platform (bot: an "empty" device)
                    header("x-hwid", hwid)
                    header("x-device-os", "Android")
                    header("x-ver-os", android.os.Build.VERSION.RELEASE ?: "")
                    header("x-device-model", model)
                    header("X-Platform", "Android")
                    header("X-App", "NEXUS.net App/${net.nexus.app.BuildConfig.VERSION_NAME}")
                }
            }
            .get()
            .build()
        val client = net.nexus.app.auth.TelegramAuthManager.sharedClient.newBuilder()
            .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            // never follow https -> http: the device id headers would go out in cleartext
            .followSslRedirects(false)
            .apply { if (proxy != null) proxy(proxy).callTimeout(30, java.util.concurrent.TimeUnit.SECONDS) }
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            if (!response.request.url.isHttps && !net.nexus.app.security.UrlValidator.isSecureUrl(response.request.url.toString(), allowLoopback = true)) {
                error("Insecure subscription redirect")
            }
            // Cap the size without trusting Content-Length
            val peek = response.peekBody(MAX_BYTES.toLong() + 1)
            if (peek.contentLength() > MAX_BYTES) error("response too large")
            val body = peek.string()
            fun h(name: String): String = decodeHeader(response.header(name))

            val info = parseUserInfo(response.header("subscription-userinfo"))
            val title = h("profile-title").ifBlank {
                java.net.URL(url).let { it.ref?.takeIf { r -> r.isNotBlank() } ?: it.host }
            }

            val servers = parseBody(body)
            if (servers.isEmpty()) error("no servers found")

            return FetchResult(
                name = title,
                servers = servers,
                upload = info["upload"] ?: 0, download = info["download"] ?: 0,
                total = info["total"] ?: 0, expireAt = info["expire"] ?: 0,
                announce = h("announce"),
                channelUrl = h("announce-url"),
                supportUrl = h("support-url"),
                siteUrl = h("profile-web-page-url"),
            )
        }
    }

    fun decodeHeader(v: String?): String {
        if (v.isNullOrBlank()) return ""
        val trimmed = v.trim()
        if (trimmed.startsWith("base64:", ignoreCase = true)) {
            val payload = trimmed.substring(7).trim()
            decodeBase64Safe(payload)?.let { return it.trim() }
        }
        return trimmed
    }

    private fun parseUserInfo(v: String?): Map<String, Long> {
        if (v.isNullOrBlank()) return emptyMap()
        return v.split(";").mapNotNull {
            val kv = it.trim().split("=", limit = 2)
            if (kv.size == 2) kv[0].trim().lowercase() to (kv[1].trim().toDoubleOrNull()?.toLong() ?: return@mapNotNull null)
            else null
        }.toMap()
    }

    /** Safe multi-format Base64 decoder supporting both Standard and URL-Safe alphabets without throwing. */
    fun decodeBase64Safe(text: String): String? {
        val clean = text.trim().replace("\r", "").replace("\n", "").replace(" ", "")
        if (clean.isEmpty()) return null

        // 1. Try standard base64 (Base64.DEFAULT)
        runCatching {
            String(Base64.decode(clean, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }

        // 2. Try URL-safe base64 (Base64.URL_SAFE)
        runCatching {
            String(Base64.decode(clean, Base64.URL_SAFE), Charsets.UTF_8)
        }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }

        // 3. Normalize url-safe characters (- to + and _ to /) and ensure proper padding
        val normalized = clean.replace('-', '+').replace('_', '/')
        val pad = when (normalized.length % 4) {
            2 -> normalized + "=="
            3 -> normalized + "="
            else -> normalized
        }
        return runCatching {
            String(Base64.decode(pad, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private val proxyProtocols = setOf("vless", "vmess", "trojan", "shadowsocks", "hysteria", "wireguard", "socks", "http")

    /**
     * Accepts:
     * - RemnaWave / v2ray JSON configs (array or single config)
     * - Direct share link lines (vless://, vmess://, etc.)
     * - Base64 encoded lines (whole file or line-by-line)
     */
    fun parseBody(raw: String): List<Server> {
        val text = raw.trim().removePrefix("\uFEFF")
        if (text.isEmpty()) return emptyList()

        // 1. JSON configs
        if (text.startsWith("[") || text.startsWith("{")) {
            val fromJson = parseJsonConfigs(text)
            if (fromJson.isNotEmpty()) return fromJson
        }

        // 2. Direct share links lines
        val directServers = LinkParser.parseLines(text)
        if (directServers.isNotEmpty()) return directServers

        // 3. Whole-body base64 decode
        val decoded = decodeBase64Safe(text)
        if (decoded != null && decoded != text) {
            val fromDecoded = parseBody(decoded)
            if (fromDecoded.isNotEmpty()) return fromDecoded
        }

        // 4. Per-line decode (in case each line is individually base64 encoded or mixed)
        val perLineServers = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .flatMap { line ->
                LinkParser.parse(line)?.let { listOf(it) }
                    ?: decodeBase64Safe(line)?.let { parseBody(it) }
                    ?: emptyList()
            }.toList()
        if (perLineServers.isNotEmpty()) return perLineServers

        return emptyList()
    }

    fun parseJsonConfigs(text: String): List<Server> {
        val root = runCatching {
            if (text.startsWith("[")) JSONArray(text)
            else JSONObject(text)
        }.getOrNull() ?: return emptyList()

        if (root is JSONArray) {
            return (0 until root.length()).mapNotNull { i ->
                val cfg = root.optJSONObject(i) ?: return@mapNotNull null
                parseSingleXrayConfig(cfg, i + 1)
            }
        } else if (root is JSONObject) {
            val outs = root.optJSONArray("outbounds")
            if (outs != null) {
                val proxyOuts = (0 until outs.length()).mapNotNull { outs.optJSONObject(it) }
                    .filter { it.optString("tag") == "proxy" || it.optString("protocol") in proxyProtocols }
                if (proxyOuts.size > 1) {
                    return proxyOuts.mapIndexed { idx, pOut ->
                        val stream = pOut.optJSONObject("streamSettings")
                        val tagName = pOut.optString("tag").ifBlank { "server ${idx + 1}" }
                        Server(
                            id = UUID.randomUUID().toString(),
                            name = tagName,
                            protocol = pOut.optString("protocol"),
                            network = stream?.optString("network")?.ifEmpty { "tcp" } ?: "tcp",
                            security = stream?.optString("security")?.ifEmpty { "none" } ?: "none",
                            source = "LINK",
                            outbounds = JSONArray().put(pOut).toString(),
                        )
                    }
                }
            }
            return listOfNotNull(parseSingleXrayConfig(root, 1))
        }
        return emptyList()
    }

    private fun parseSingleXrayConfig(cfg: JSONObject, index: Int): Server? {
        val outs = cfg.optJSONArray("outbounds") ?: return null
        val first = (0 until outs.length()).mapNotNull { outs.optJSONObject(it) }
            .firstOrNull { it.optString("tag") == "proxy" || it.optString("protocol") in proxyProtocols }
            ?: return null
        val stream = first.optJSONObject("streamSettings")
        val name = cfg.optString("remarks").ifBlank {
            cfg.optString("ps").ifBlank {
                first.optString("tag").takeIf { it != "proxy" && it.isNotBlank() } ?: "config $index"
            }
        }
        return Server(
            id = UUID.randomUUID().toString(),
            name = name,
            protocol = first.optString("protocol"),
            network = stream?.optString("network")?.ifEmpty { "tcp" } ?: "tcp",
            security = stream?.optString("security")?.ifEmpty { "none" } ?: "none",
            source = "JSON",
            fullConfig = cfg.toString(),
        )
    }
}
