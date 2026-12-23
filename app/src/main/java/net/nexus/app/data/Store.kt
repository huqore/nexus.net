package net.nexus.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Tiny persistence layer: everything lives as JSON in SharedPreferences. */
class Store(context: Context) {
    private val prefsContext = context.applicationContext
    private val prefs = prefsContext.getSharedPreferences("nexus", Context.MODE_PRIVATE)

    fun loadProviders(): List<Provider> = runCatching {
        val arr = JSONArray(prefs.getString("providers", "[]"))
        (0 until arr.length()).map { Provider.fromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    fun saveProviders(list: List<Provider>) {
        val arr = JSONArray().also { a -> list.forEach { a.put(it.toJson()) } }
        prefs.edit().putString("providers", arr.toString()).apply()
    }

    fun loadSettings(): Settings = runCatching {
        settingsFromJson(JSONObject(prefs.getString("settings", "{}") ?: "{}"))
    }.getOrDefault(Settings())

    /** Settings from their JSON form (stored prefs and the export file share it). */
    fun settingsFromJson(o: JSONObject): Settings = run {
        val apps = o.optJSONArray("splitApps") ?: JSONArray()
        Settings(
            splitMode = runCatching { SplitMode.valueOf(o.optString("splitMode", "OFF")) }.getOrDefault(SplitMode.OFF),
            splitApps = (0 until apps.length()).map { apps.getString(it) }.toSet(),
            testUrl = o.optString("testUrl").ifBlank { Settings().testUrl },
            selectedServerId = o.optString("selectedServerId").ifEmpty { null },
            autoCheckUpdates = o.optBoolean("autoCheckUpdates", true),
            autoConnectOnBoot = o.optBoolean("autoConnectOnBoot", false),
            hapticIntensity = runCatching { HapticIntensity.valueOf(o.optString("hapticIntensity", "MEDIUM")) }.getOrDefault(HapticIntensity.MEDIUM),
            killSwitch = o.optBoolean("killSwitch", false),
            blockAds = o.optBoolean("blockAds", false),
            // The old "amoled black" theme became a toggle: migrate it to Base + AMOLED on.
            appTheme = AppTheme.fromId(o.optString("appTheme", "base")).let { if (it == AppTheme.AMOLED_BLACK) AppTheme.BASE else it },
            amoledMode = o.optBoolean("amoledMode", o.optString("appTheme") == "amoled_black"),
            lightMode = o.optBoolean("lightMode", false),
            appIcon = AppIcon.fromId(o.optString("appIcon", "default")),
            appFont = AppFont.fromId(o.optString("appFont", "russo_one")),
            use3dGlobe = o.optBoolean("use3dGlobe", true),
            themeGridMode = o.optBoolean("themeGridMode", true),
            designStyle = styleFrom(o),
            nexusGrid = o.optBoolean("nexusGrid", false),
            nexusBgLevel = o.optInt("nexusBgLevel", 3).coerceIn(0, 5),
            customAccent = o.optInt("customAccent", Settings().customAccent),
            customBg = o.optInt("customBg", Settings().customBg),
            customParticles = CustomParticles.fromId(o.optString("customParticles", "none")),
            customParticleColor = o.optInt("customParticleColor", 0),
            bypassRussianApps = o.optBoolean("bypassRussianApps", false),
            autoNetworkSwitch = o.optBoolean("autoNetworkSwitch", true),
            showStars = o.optBoolean("showStars", true),
            starLevel = o.optInt("starLevel", 3).coerceIn(1, 5),
            fluentBloom = o.optInt("fluentBloom", 3).coerceIn(0, 5),
            shootingLevel = o.optInt("shootingLevel", 2).coerceIn(0, 4),
            navCompact = o.optBoolean("navCompact", false),
            bgPhotoVer = o.optLong("bgPhotoVer", 0L),
            buttonSize = ButtonSize.fromId(o.optString("buttonSize", "normal")),
            bgPhotoBlur = o.optInt("bgPhotoBlur", 18).coerceIn(0, 40),
            bgPhotoDim = o.optInt("bgPhotoDim", 45).coerceIn(0, 85),
            m3ButtonShape = o.optString("m3ButtonShape", "cookie12"),
            glassButtonShape = o.optString("glassButtonShape", "drop"),
            pressEffect = o.optBoolean("pressEffect", true),
            bgShapes = o.optInt("bgShapes", 4).coerceIn(0, 8),
        )
    }

    fun saveSettings(s: Settings) {
        prefs.edit().putString("settings", settingsToJson(s).toString()).apply()
    }

    /** JSON form of [Settings] (stored prefs and the export file share it). */
    fun settingsToJson(s: Settings): JSONObject {
        val o = JSONObject()
            .put("splitMode", s.splitMode.name)
            .put("splitApps", JSONArray(s.splitApps.toList()))
            .put("testUrl", s.testUrl)
            .put("selectedServerId", s.selectedServerId)
            .put("autoCheckUpdates", s.autoCheckUpdates)
            .put("autoConnectOnBoot", s.autoConnectOnBoot)
            .put("hapticIntensity", s.hapticIntensity.name)
            .put("killSwitch", s.killSwitch)
            .put("blockAds", s.blockAds)
            .put("appTheme", s.appTheme.id)
            .put("appIcon", s.appIcon.id)
            .put("appFont", s.appFont.id)
            .put("use3dGlobe", s.use3dGlobe)
            .put("themeGridMode", s.themeGridMode)
            .put("designStyle", s.designStyle.id)
            .put("nexusGrid", s.nexusGrid)
            .put("nexusBgLevel", s.nexusBgLevel)
            .put("customAccent", s.customAccent)
            .put("customBg", s.customBg)
            .put("customParticles", s.customParticles.id)
            .put("customParticleColor", s.customParticleColor)
            .put("amoledMode", s.amoledMode)
            .put("lightMode", s.lightMode)
            .put("bypassRussianApps", s.bypassRussianApps)
            .put("autoNetworkSwitch", s.autoNetworkSwitch)
            .put("showStars", s.showStars)
            .put("starLevel", s.starLevel)
            .put("fluentBloom", s.fluentBloom)
            .put("shootingLevel", s.shootingLevel)
            .put("navCompact", s.navCompact)
            .put("bgPhotoVer", s.bgPhotoVer)
            .put("buttonSize", s.buttonSize.id)
            .put("bgPhotoBlur", s.bgPhotoBlur)
            .put("bgPhotoDim", s.bgPhotoDim)
            .put("m3ButtonShape", s.m3ButtonShape)
            .put("glassButtonShape", s.glassButtonShape)
            .put("pressEffect", s.pressEffect)
            .put("bgShapes", s.bgShapes)
        return o
    }

    fun isWlBypass(server: Server): Boolean = Companion.isWlBypass(server)

    /** Best server for the current network: Wi-Fi -> regular servers, mobile data -> whitelist bypass. */
    fun pickForNetwork(servers: List<Server>, onWifi: Boolean): Server? = Companion.pickForNetwork(servers, onWifi)

    /** Finds the best server by lowest positive ping, or falls back to the first available server.
     * Excludes WL bypass servers if other servers have a valid ping. */
    fun findBestServer(): Server? = findNextBestServer(null)

    /** Finds the best server excluding a specific server ID (e.g. for failover). */
    fun findNextBestServer(excludeId: String?, from: List<Server>? = null): Server? {
        val servers = (from ?: loadProviders().flatMap { it.servers })
            .filter { it.outbounds != null || it.fullConfig != null }
            .filter { excludeId == null || it.id != excludeId }
        if (servers.isEmpty()) return null
        val withPing = servers.filter { it.pingMs > 0 }.sortedBy { it.pingMs }

        // If other (non-WL-bypass) servers have positive ping, select among them
        val nonWlWithPing = withPing.filterNot { isWlBypass(it) }
        if (nonWlWithPing.isNotEmpty()) {
            return nonWlWithPing.first()
        }

        // If only WL-bypass servers have positive ping, use them
        if (withPing.isNotEmpty()) {
            return withPing.first()
        }

        // Fallback when no ping is measured yet: prefer non-WL bypass
        return servers.firstOrNull { !isWlBypass(it) } ?: servers.firstOrNull()
    }

    /** Server that "Auto" locked onto the first time it connected (null = not chosen yet). */
    /** The user turned the VPN on and has not turned it off: a system restart of the service reconnects. */
    var vpnWanted: Boolean
        get() = prefs.getBoolean("vpn_wanted", false)
        set(value) = prefs.edit().putBoolean("vpn_wanted", value).apply()

    var autoLockedServerId: String?
        get() = prefs.getString("auto_locked_server", null)
        set(value) = prefs.edit().putString("auto_locked_server", value).apply()

    /** Servers Auto should compare right now, and the ones to try when none of them answers. */
    fun autoCandidates(): Pair<List<Server>, List<Server>> {
        val all = connectableServers()
        val first = autoCandidates(all, onWifiOrEthernet(), loadSettings().autoNetworkSwitch)
        return first to all - first.toSet()
    }

    /** Auto had to take a server of the other group, nobody in the right one was alive: the lock holds while this network lasts. */
    private var autoFallback: String?
        get() = prefs.getString("auto_fallback", null)
        set(value) = prefs.edit().putString("auto_fallback", value).apply()

    /** Locks Auto onto the winner of the comparison; null = nobody answered. */
    fun lockAuto(best: Server?, fallback: Boolean) {
        autoLockedServerId = best?.id
        autoFallback = best?.takeIf { fallback }?.let { "${onWifiOrEthernet()}|${it.id}" }
    }

    private fun connectableServers(): List<Server> =
        loadProviders().flatMap { it.servers }.filter { it.outbounds != null || it.fullConfig != null }

    /**
     * Auto mode compares the servers when the user connects (NexusVpnService.compareForAuto) and then sticks
     * to the winner (no periodic re-pinging/switching). While connected it re-picks only when the locked server disappears from the subscription, or when the
     * user taps "Auto-select" again (MainViewModel clears the lock).
     */
    fun resolveAutoServer(): Server? {
        val all = connectableServers()
        autoLockedServerId?.let { id -> all.firstOrNull { it.id == id }?.takeIf { lockStillFits(it, all) }?.let { return it } }
        val best = if (loadSettings().autoNetworkSwitch) pickForNetwork(all, onWifiOrEthernet()) ?: findBestServer()
        else findBestServer()
        autoLockedServerId = best?.id
        return best
    }

    /**
     * What Auto would connect to, without locking anything (for UI labels / ping target). Pass the
     * servers already in memory: the UI calls this on every ping result, and re-reading + parsing all
     * providers from disk (several times) each time stalled the main thread on slow phones.
     */
    fun peekAutoServer(servers: List<Server>? = null): Server? {
        val all = (servers ?: loadProviders().flatMap { it.servers }).filter { it.outbounds != null || it.fullConfig != null }
        autoLockedServerId?.let { id -> all.firstOrNull { it.id == id }?.takeIf { lockStillFits(it, all) }?.let { return it } }
        return (if (loadSettings().autoNetworkSwitch) pickForNetwork(all, onWifiOrEthernet()) else null) ?: findNextBestServer(null, all)
    }

    /**
     * A WL-bypass (LTE / CDN) server is slow by design and only needed on mobile data under
     * whitelists. Once locked on mobile, Auto used to keep it on home Wi-Fi forever; now the lock
     * is dropped on Wi-Fi/Ethernet and Auto re-picks a regular server.
     */
    private fun lockStillFits(s: Server, all: List<Server>? = null): Boolean {
        val wifi = onWifiOrEthernet()
        if (autoFallback == "$wifi|${s.id}") return true
        // Following the network: the lock must belong to this network's group (Wi-Fi vs mobile)
        if (loadSettings().autoNetworkSwitch && (all ?: connectableServers()).any { isWlBypass(it) }) return isWlBypass(s) != wifi
        return !isWlBypass(s) || !wifi
    }

    /** True when a non-VPN Wi-Fi or Ethernet network with internet is up (works while our VPN is on). */
    fun onWifiOrEthernet(): Boolean = runCatching {
        val cm = prefsContext.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        cm.allNetworks.any { n ->
            val c = cm.getNetworkCapabilities(n) ?: return@any false
            !c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) &&
                c.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
                    c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET))
        }
    }.getOrDefault(false)

    /** Looks a server up by id across all providers (used by the VPN service). Supports AUTO_SERVER_ID. */
    fun findServer(id: String?): Server? = when (id) {
        null -> null
        AUTO_SERVER_ID -> resolveAutoServer()
        else -> loadProviders().asSequence().flatMap { it.servers.asSequence() }.firstOrNull { it.id == id }
    }

    /**
     * The server to connect to when [id] is not in the list any more (renamed or removed node, a list that
     * came back after a renewal). The new pick is saved, so the app, widgets and tile agree on it.
     */
    fun replaceLostServer(): Server? {
        val sel = prefsContext.getSharedPreferences("selection", Context.MODE_PRIVATE)
        val pick = NexusSync.replacementFor(connectableServers(), sel.getString("name", null), sel.getBoolean("wl", false)) ?: return null
        saveSettings(loadSettings().copy(selectedServerId = pick.id))
        return pick
    }

    fun loadTelegramUser(): net.nexus.app.auth.TelegramUser? = runCatching {
        val s = prefs.getString("telegram_user", null) ?: return null
        net.nexus.app.auth.TelegramUser.fromJson(JSONObject(s))
    }.getOrNull()

    /** Username of the last successful website sign-in (offered next time; the password never is). */
    var lastWebLogin: String
        get() = prefs.getString("last_web_login", "") ?: ""
        set(v) { prefs.edit().putString("last_web_login", v).apply() }

    fun saveTelegramUser(user: net.nexus.app.auth.TelegramUser?) {
        if (user == null) {
            prefs.edit().remove("telegram_user").apply()
        } else {
            prefs.edit().putString("telegram_user", user.toJson().toString()).apply()
        }
    }

    fun getOrCreateHwid(): String {
        val existing = prefs.getString("device_hwid", null)
        if (!existing.isNullOrBlank()) return existing

        val androidId = runCatching {
            android.provider.Settings.Secure.getString(prefsContext.contentResolver, android.provider.Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()

        val rawFingerprint = "${android.os.Build.MANUFACTURER}:${android.os.Build.MODEL}:${android.os.Build.HARDWARE}:$androidId"
        val newHwid = if (androidId.isNotBlank() && androidId != "9774d56d682e549c") {
            try {
                val md = java.security.MessageDigest.getInstance("SHA-256")
                md.digest(rawFingerprint.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            } catch (_: Exception) {
                androidId
            }
        } else {
            java.util.UUID.randomUUID().toString()
        }
        prefs.edit().putString("device_hwid", newHwid).apply()
        return newHwid
    }

    var lastExpiryNotifiedDay: String?
        get() = prefs.getString("last_expiry_notified_day", null)
        set(value) = prefs.edit().putString("last_expiry_notified_day", value).apply()

    companion object {
        /**
         * Saved style. NEXUS became the main one in 5.3: settings written before it (no NEXUS keys in them)
         * that sat on the old default move over once; a deliberate Liquid Glass / Fluent choice stays.
         */
        internal fun styleFrom(o: JSONObject): DesignStyle {
            val saved = DesignStyle.fromId(o.optString("designStyle", "nexus"))
            return if (saved == DesignStyle.MATERIAL3 && !o.has("nexusBgLevel")) DesignStyle.NEXUS else saved
        }

        /** Wi-Fi -> regular servers, mobile data -> whitelist-bypass servers; lowest ping first. Null if that group is empty. */
        fun pickForNetwork(servers: List<Server>, onWifi: Boolean): Server? {
            val pool = servers.filter { isWlBypass(it) != onWifi }
            return pool.filter { it.pingMs > 0 }.minByOrNull { it.pingMs } ?: pool.firstOrNull()
        }

        /** Who Auto chooses from: the servers of this network ([follow]), otherwise the ordinary ones; everybody if that group is empty. */
        fun autoCandidates(all: List<Server>, onWifi: Boolean, follow: Boolean): List<Server> =
            all.filter { if (follow) isWlBypass(it) != onWifi else !isWlBypass(it) }.ifEmpty { all }

        const val AUTO_SERVER_ID = "__auto__"

        private val WL_WORD = Regex("""(^|[^\p{L}\p{N}])wl([^\p{L}\p{N}]|$)""", RegexOption.IGNORE_CASE)

        /**
         * A server belongs to the "Whitelist bypass" section only when its NAME says so
         * ("Whitelist bypass", "WL bypass", "WL-…", a standalone "WL"). Everything else —
         * e.g. "🇵🇱 Польша Wi-Fi" — is a regular Wi-Fi server, even if it runs on the same
         * CDN/IP range as the WL nodes. The config contents must not decide the section.
         */
        fun isWlBypass(server: Server): Boolean {
            val n = server.name.lowercase()
            return n.contains("whitelist") ||
                n.contains("white list") ||
                n.contains("wl bypass") ||
                n.contains("wl-bypass") ||
                n.contains("wl_bypass") ||
                n.contains("обход белых") ||
                WL_WORD.containsMatchIn(server.name)
        }
    }
}
