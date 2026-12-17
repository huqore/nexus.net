package net.nexus.app

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import net.nexus.app.core.ConfigBuilder
import net.nexus.app.core.XrayCore
import net.nexus.app.data.FetchResult
import net.nexus.app.data.Provider
import net.nexus.app.data.Server
import net.nexus.app.data.Settings
import net.nexus.app.data.SplitMode
import net.nexus.app.data.NexusSync
import net.nexus.app.data.Store
import net.nexus.app.data.SubscriptionFetcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import net.nexus.app.vpn.NexusVpnService
import net.nexus.app.vpn.VpnState
import net.nexus.app.vpn.VpnStatus
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

import net.nexus.app.auth.TelegramAuthManager
import net.nexus.app.auth.TelegramAuthState
import net.nexus.app.auth.TelegramUser
import net.nexus.app.auth.HandshakeResult
import net.nexus.app.update.AppReleaseInfo
import net.nexus.app.update.UpdateChecker
import net.nexus.app.update.UpdateDownloader
import net.nexus.app.update.UpdateInstaller
import net.nexus.app.update.UpdatePatcher
import net.nexus.app.update.UpdateState
import java.io.File
import kotlinx.coroutines.CancellationException

/** A message for the UI, resolved to text in the activity so it follows the app language. */
data class UiText(@StringRes val id: Int, val args: List<Any> = emptyList())

private const val SETTINGS_FILE_TYPE = "nexus.net-settings"

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    val providers = MutableStateFlow(store.loadProviders())
    val settings = MutableStateFlow(store.loadSettings())
    val events = MutableSharedFlow<UiText>(extraBufferCapacity = 8)

    val refreshing = MutableStateFlow<Set<String>>(emptySet())
    val pinging = MutableStateFlow<Set<String>>(emptySet())
    /**
     * Servers measured in this app session. Stored pings survive restarts (Auto uses them), but on
     * screen an old value looked like a fresh ping nobody ran (hours old, other network): only
     * pings measured since the app started are shown.
     */
    val freshPings = MutableStateFlow<Set<String>>(emptySet())
    val isPingCooldownActive = MutableStateFlow(false)
    private var pingLockUntil = 0L
    private var pingLockJob: Job? = null
    val adding = MutableStateFlow(false)
    /** Last speed-test result in Mbit/s (null = not measured). Measured only when the user taps the tile. */
    val speedMbps = MutableStateFlow<Double?>(null)
    val speedSamples = MutableStateFlow<List<Float>>(emptyList())
    val speedTesting = MutableStateFlow(false)

    private val pingGate = Semaphore(4)

    val updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private var downloadJob: Job? = null

    val telegramUser = MutableStateFlow<TelegramUser?>(store.loadTelegramUser())
    val telegramAuthState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Idle)
    val isSyncingTelegram = MutableStateFlow(false)
    private var telegramAuthJob: Job? = null

    val syncCooldownSeconds = MutableStateFlow(0)
    private var nextAllowedSyncTime = 0L
    private var wasPingedForNextSync = false
    private var cooldownJob: Job? = null

    fun onSubscriptionPinged() {
        val now = System.currentTimeMillis()
        if (nextAllowedSyncTime > now + SYNC_COOLDOWN_MS) {
            nextAllowedSyncTime = now + SYNC_COOLDOWN_MS
            updateCooldownTicker()
        }
        wasPingedForNextSync = true
    }

    private fun startCooldown(durationMs: Long) {
        val target = System.currentTimeMillis() + durationMs
        if (target > nextAllowedSyncTime) {
            nextAllowedSyncTime = target
        }
        updateCooldownTicker()
    }

    private fun updateCooldownTicker() {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val now = System.currentTimeMillis()
                val diff = nextAllowedSyncTime - now
                if (diff <= 0L) {
                    nextAllowedSyncTime = 0L
                    syncCooldownSeconds.value = 0
                    break
                }
                syncCooldownSeconds.value = ((diff + 999L) / 1000L).toInt()
                delay(200L)
            }
        }
    }

    init {
        net.nexus.app.ui.AppIconManager.applyIcon(app, settings.value.appIcon)
        cleanupDuplicateNexusProviders()
        // Logged out (also by an older build that left them behind): no account servers on the device.
        if (telegramUser.value == null) mutate { NexusSync.withoutNexus(it) }
        ensureSelection()
        refreshAllSubscriptions(quiet = true)
        startPeriodicHourlyRefresh()
        if (telegramUser.value != null) {
            net.nexus.app.auth.SubscriptionNotifier.checkAndNotify(app, telegramUser.value!!)
            viewModelScope.launch {
                syncTelegramSubscription(quiet = true)
            }
        }
        startPeriodicSessionWatchdog()
        viewModelScope.launch {
            VpnState.status.collect { st ->
                if (st == VpnStatus.CONNECTED) checkSelected() else {
                    speedMbps.value = null
                    speedSamples.value = emptyList()
                }
            }
        }
        if (settings.value.autoCheckUpdates) {
            viewModelScope.launch {
                delay(2500)
                checkForUpdates(manual = false)
            }
        }
    }

    // ---------- state helpers ----------

    private fun mutate(f: (List<Provider>) -> List<Provider>) {
        providers.update(f)
        store.saveProviders(providers.value)
    }

    private fun updateSettings(f: (Settings) -> Settings) {
        // the stored selection is authoritative (select() saves at once; widgets write it too), so a
        // server picked on a widget is never overwritten by this in-memory copy
        reloadSelection()
        settings.update(f)
        store.saveSettings(settings.value)
    }

    private fun emit(@StringRes id: Int, vararg args: Any) {
        events.tryEmit(UiText(id, args.toList()))
    }

    fun allServers(): List<Server> = providers.value.flatMap { it.servers }

    /**
     * Keeps the user's pick valid without ever switching Auto on by itself (owner: Auto only when
     * the user taps it). A server whose id changed after a subscription refresh is found again by
     * name; failing that the first regular server is chosen.
     */
    private fun ensureSelection() {
        val sel = settings.value.selectedServerId
        if (sel == Store.AUTO_SERVER_ID) return
        val all = allServers()
        if (all.isEmpty() || (sel != null && all.any { it.id == sel })) return
        val prefs = getApplication<Application>().getSharedPreferences("selection", android.content.Context.MODE_PRIVATE)
        val lastName = prefs.getString("name", null)
        val lastWl = prefs.getBoolean("wl", false)
        // Same server by name (exact, then without flags/punctuation); failing that, stay in the same
        // group: an LTE pick must never silently become a Wi-Fi server (and the other way round).
        val pick = all.firstOrNull { lastName != null && it.name == lastName }
            ?: all.firstOrNull { lastName != null && NexusSync.normName(it.name) == NexusSync.normName(lastName) }
            ?: all.firstOrNull { Store.isWlBypass(it) == lastWl }
            ?: all.firstOrNull { !Store.isWlBypass(it) } ?: all.first()
        updateSettings { it.copy(selectedServerId = pick.id) }
    }

    private fun rememberSelectionName(serverId: String) {
        val s = allServers().firstOrNull { it.id == serverId } ?: return
        getApplication<Application>().getSharedPreferences("selection", android.content.Context.MODE_PRIVATE).edit()
            .putString("name", s.name).putBoolean("wl", Store.isWlBypass(s)).apply()
    }

    private fun cleanupDuplicateNexusProviders() {
        val tgSub = telegramUser.value?.subscriptionUrl?.takeIf { it.isNotBlank() }
        mutate { list ->
            val nexusList = list.filter {
                net.nexus.app.data.ApiHosts.isNexusSubUrl(it.url) ||
                (it.name.contains("NEXUS", ignoreCase = true) && !it.isLocal)
            }
            if (nexusList.size <= 1) return@mutate list

            val toKeep = (if (tgSub != null) nexusList.firstOrNull { it.url == tgSub } else null)
                ?: nexusList.maxByOrNull { it.servers.size }
                ?: nexusList.first()

            list.filterNot { it in nexusList && it.id != toKeep.id }
        }
    }

    // ---------- adding / refreshing ----------

    fun addInput(text: String) {
        viewModelScope.launch(Dispatchers.IO) {
            adding.value = true
            try {
                val t = text.trim()
                if (t.startsWith("http://", true) || t.startsWith("https://", true) || net.nexus.app.data.ApiHosts.isNexusSubUrl(t)) {
                    emit(R.string.error_manual_sub_disabled)
                    return@launch
                }
                val servers = SubscriptionFetcher.parseBody(t)
                if (servers.isEmpty()) {
                    emit(R.string.add_fail)
                } else {
                    addLocal(servers)
                    emit(R.string.add_ok, servers.size)
                }
            } catch (e: Exception) {
                emit(R.string.refresh_failed, e.message ?: e.javaClass.simpleName)
            } finally {
                adding.value = false
            }
        }
    }

    private fun addLocal(servers: List<Server>) {
        mutate { list ->
            val local = list.firstOrNull { it.isLocal }
                ?: Provider(id = "local", name = getApplication<Application>().getString(R.string.local_provider))
            val updated = local.copy(servers = local.servers + servers, updatedAt = System.currentTimeMillis())
            if (list.any { it.isLocal }) list.map { if (it.isLocal) updated else it } else list + updated
        }
        ensureSelection()
    }

    /** Keeps ids (and therefore the selected server and ping values) stable across refreshes. */
    private fun mergeServers(old: List<Server>, new: List<Server>): List<Server> = NexusSync.mergeServers(old, new)

    /** Replaces the account's NEXUS servers, keeping ids, selection and pings of the ones still there. */
    private fun setNexusServers(servers: List<Server>, upload: Long, download: Long, total: Long, expireAt: Long, fallback: Boolean = false) {
        val sel = settings.value.selectedServerId
        mutate {
            val merged = NexusSync.withNexus(it, servers, upload, download, total, expireAt)
            if (fallback) NexusSync.keepSelected(it, merged, sel) else merged
        }
        ensureSelection()
    }

    /** Subscription is over: no servers to connect to, and a running tunnel would carry nothing. */
    private fun dropNexusServers() {
        mutate { NexusSync.withoutNexus(it) }
        ensureSelection()
        if (VpnState.status.value == VpnStatus.CONNECTED || VpnState.status.value == VpnStatus.CONNECTING) {
            viewModelScope.launch(Dispatchers.Main) { NexusVpnService.stop(getApplication()) }
        }
    }

    private fun expSecondsOf(user: TelegramUser): Long = runCatching {
        if (user.expireAt.isNotBlank()) java.time.Instant.parse(user.expireAt).epochSecond else 0L
    }.getOrDefault(0L)

    private fun upsertSubscription(url: String, r: FetchResult) {
        // The account's own subscription feeds the same NEXUS group as the handshake (ids, pings and
        // the user's pick survive); it used to replace the group with fresh random ids, which lost the
        // selected LTE server and fell back to the first regular one.
        if (net.nexus.app.data.ApiHosts.isNexusSubUrl(url) || r.name.contains("NEXUS", ignoreCase = true)) {
            if (r.servers.isNotEmpty()) setNexusServers(r.servers, r.upload, r.download, r.total, r.expireAt, fallback = true)
            return
        }
        mutate { list ->
            val existing = list.firstOrNull { it.url == url }
            val baseList = list.filterNot { it.url == url }

            val p = (existing ?: Provider(id = java.util.UUID.randomUUID().toString(), name = r.name, url = url)).copy(
                name = r.name,
                servers = mergeServers(existing?.servers ?: emptyList(), r.servers),
                upload = r.upload, download = r.download, total = r.total, expireAt = r.expireAt,
                announce = r.announce, channelUrl = r.channelUrl, supportUrl = r.supportUrl, siteUrl = r.siteUrl,
                updatedAt = System.currentTimeMillis(),
            )
            baseList + p
        }
        ensureSelection()
    }

    fun refresh(providerId: String, quiet: Boolean = false) {
        val p = providers.value.firstOrNull { it.id == providerId } ?: return
        val url = p.url ?: return
        if (providerId in refreshing.value) return

        val now = System.currentTimeMillis()
        if (now < nextAllowedSyncTime) {
            if (!quiet) {
                val remainingSec = ((nextAllowedSyncTime - now + 999L) / 1000L).toInt()
                emit(R.string.tg_sync_cooldown, remainingSec)
            }
            return
        }

        val cdMs = SYNC_COOLDOWN_MS // owner: a refresh every 5 s is fine
        wasPingedForNextSync = false
        startCooldown(cdMs)

        viewModelScope.launch(Dispatchers.IO) {
            refreshing.update { it + providerId }
            try {
                val r = SubscriptionFetcher.fetch(url, store.getOrCreateHwid())
                upsertSubscription(url, r)
                if (!quiet) emit(R.string.refreshed, r.servers.size)
            } catch (e: Exception) {
                if (!quiet) emit(R.string.refresh_failed, e.message ?: e.javaClass.simpleName)
            } finally {
                refreshing.update { it - providerId }
            }
        }
    }

    fun refreshAllSubscriptions(quiet: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            // In parallel, and with the device id like a manual refresh (the panel's device limit
            // could reject a background fetch that came without X-HWID).
            val hwid = store.getOrCreateHwid()
            providers.value.filter { !it.isLocal && !it.url.isNullOrBlank() }.map { p ->
                launch {
                    val url = p.url ?: return@launch
                    try {
                        val r = SubscriptionFetcher.fetch(url, hwid)
                        upsertSubscription(url, r)
                    } catch (e: Exception) {
                        if (!quiet) emit(R.string.refresh_failed, e.message ?: e.javaClass.simpleName)
                    }
                }
            }
        }
    }

    private fun startPeriodicHourlyRefresh() {
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                delay(3600_000L) // 1 hour
                if (settings.value.autoCheckUpdates) {
                    checkForUpdates(manual = false)
                }
                // NEXUS servers come from the handshake, not from a subscription URL: refresh them too.
                if (telegramUser.value != null) syncTelegramSubscription(quiet = true)
                refreshAllSubscriptions(quiet = true)
            }
        }
    }

    fun refreshStale(force: Boolean = false) {
        val limit = if (force) 0L else 30_000L // 30 sec cache freshness
        providers.value.filter { it.url != null && (force || System.currentTimeMillis() - it.updatedAt > limit) }
            .forEach { refresh(it.id, quiet = true) }
    }

    // ---------- editing ----------

    private var switchJob: Job? = null

    /** Picks up a server switched from a home-screen widget (it writes the stored settings). */
    fun reloadSelection() {
        val stored = store.loadSettings().selectedServerId
        if (stored != settings.value.selectedServerId) settings.update { it.copy(selectedServerId = stored) }
    }

    fun select(serverId: String) {
        // Tapping "Auto-select" (again) lets Auto pick a fresh server on the next connect.
        if (serverId == Store.AUTO_SERVER_ID) store.autoLockedServerId = null
        val oldId = settings.value.selectedServerId
        if (oldId == serverId) return

        updateSettings { it.copy(selectedServerId = serverId) }
        rememberSelectionName(serverId)

        val isVpnActive = VpnState.status.value == VpnStatus.CONNECTED ||
                          VpnState.status.value == VpnStatus.CONNECTING ||
                          NexusVpnService.instance?.isConnected == true

        if (isVpnActive) {
            switchJob?.cancel()
            switchJob = viewModelScope.launch(Dispatchers.Main) {
                NexusVpnService.start(getApplication(), serverId)
            }
        }
    }

    fun toggleExpanded(providerId: String) =
        mutate { l -> l.map { if (it.id == providerId) it.copy(expanded = !it.expanded) else it } }

    fun deleteProvider(providerId: String) {
        mutate { l -> l.filterNot { it.id == providerId } }
        ensureSelection()
    }

    fun deleteServer(serverId: String) {
        mutate { l -> l.map { p -> p.copy(servers = p.servers.filterNot { it.id == serverId }) }
            .filter { !it.isLocal || it.servers.isNotEmpty() } }
        ensureSelection()
    }

    // ---------- latency ----------

    fun silentUpdateSubscriptions() {
        // The VPN service may have refreshed the servers in the background: start from what is stored.
        if (pinging.value.isEmpty()) providers.value = store.loadProviders()
        viewModelScope.launch(Dispatchers.IO) {
            if (telegramUser.value != null) {
                syncTelegramSubscription(quiet = true)
            }
            refreshAllSubscriptions(quiet = true)
        }
    }

    fun pingServers(all: List<Server>) {
        if (all.isEmpty()) return
        val now = System.currentTimeMillis()
        // A new ping may start every 2.5 s, even while the last one is still finishing (servers that
        // are still being measured are skipped). It used to wait for every server first.
        if (now < pingLockUntil) return
        val servers = all.filter { it.id !in pinging.value }
        if (servers.isEmpty()) return
        pingLockUntil = now + PING_COOLDOWN_MS
        isPingCooldownActive.value = true
        pingLockJob?.cancel()
        pingLockJob = viewModelScope.launch {
            delay(PING_COOLDOWN_MS)
            isPingCooldownActive.value = false
        }
        onSubscriptionPinged()
        viewModelScope.launch(Dispatchers.IO) { measurePings(servers) }
    }

    /** Pings just [s] (server hold menu): no cooldown, every other server keeps its value. */
    fun pingOne(s: Server) {
        if (s.id in pinging.value) return
        viewModelScope.launch(Dispatchers.IO) { measurePings(listOf(s)) }
    }

    private suspend fun measurePings(servers: List<Server>) = kotlinx.coroutines.coroutineScope {
        run {
            val ids = servers.map { it.id }.toSet()
            pinging.update { it + ids }
            runCatching { XrayCore.init(getApplication()) }
            val url = settings.value.testUrl
            servers.map { s ->
                async {
                    pingGate.withPermit {
                        val cfg = runCatching { ConfigBuilder.forPing(s) }.getOrNull()
                        val ms = cfg?.let { c -> runCatching { XrayCore.measure(c, url).toInt() }.getOrNull()?.takeIf { it > 0 } }
                            // LTE through the CDN: a cold full ping often times out though the tunnel works;
                            // show the real delay to the CDN entrance instead of "n/a"
                            ?: cfg?.takeIf { Store.isWlBypass(s) }?.let { net.nexus.app.core.CdnPing.measure(it).takeIf { v -> v > 0 } }
                            ?: -2
                        // Always the fresh result: keeping the last good value hid every new measurement
                        // (a server showed the same 73 ms all day). Refreshes keep it via mergeServers.
                        providers.update { l -> l.map { p -> p.copy(servers = p.servers.map { if (it.id == s.id) it.copy(pingMs = ms) else it }) } }
                        freshPings.update { it + s.id }
                        pinging.update { it - s.id }
                        s.id to ms
                    }
                }
            }.awaitAll()
            store.saveProviders(providers.value)
            pinging.update { it - ids }
        }
    }

    fun pingProvider(providerId: String) {
        providers.value.firstOrNull { it.id == providerId }?.let { pingServers(it.servers) }
    }

    /** Re-measures the selected server's latency (also runs automatically after connecting). */
    fun checkSelected() {
        val selId = settings.value.selectedServerId
        val target = if (selId == Store.AUTO_SERVER_ID) {
            store.peekAutoServer(allServers())
        } else {
            allServers().firstOrNull { it.id == selId }
        } ?: return
        if (target.id in pinging.value) return
        pingServers(listOf(target))
    }

    // ---------- settings ----------

    fun setSplitMode(m: SplitMode) { updateSettings { it.copy(splitMode = m) }; reapplyTunnel() }
    fun toggleSplitApp(pkg: String) {
        updateSettings { it.copy(splitApps = if (pkg in it.splitApps) it.splitApps - pkg else it.splitApps + pkg) }
        reapplyTunnel()
    }
    fun setSplitApps(apps: Set<String>) { updateSettings { it.copy(splitApps = apps) }; reapplyTunnel() }

    private var reapplyJob: Job? = null

    /**
     * Which apps go around the VPN is fixed when the tunnel is built, so a change made while
     * connected (Russian apps direct, split tunnelling) only took effect on the next connect and
     * looked broken. Rebuild the tunnel on the same server; a short debounce batches quick taps.
     */
    private fun reapplyTunnel() {
        val active = VpnState.status.value == VpnStatus.CONNECTED || NexusVpnService.instance?.isConnected == true
        if (!active) return
        reapplyJob?.cancel()
        reapplyJob = viewModelScope.launch(Dispatchers.Main) {
            delay(700)
            if (VpnState.status.value != VpnStatus.CONNECTED && NexusVpnService.instance?.isConnected != true) return@launch
            val id = if (VpnState.isAutoSelected.value) Store.AUTO_SERVER_ID
                else VpnState.serverId.value ?: settings.value.selectedServerId ?: return@launch
            NexusVpnService.start(getApplication(), id)
        }
    }
    fun setTestUrl(url: String) = updateSettings { it.copy(testUrl = url.trim().ifEmpty { Settings().testUrl }) }
    fun setFontScale(scale: Float) = updateSettings { it.copy(fontScale = scale) }
    fun setAutoCheckUpdates(enabled: Boolean) = updateSettings { it.copy(autoCheckUpdates = enabled) }
    fun setAutoConnectOnBoot(enabled: Boolean) = updateSettings { it.copy(autoConnectOnBoot = enabled) }
    fun setHapticIntensity(intensity: net.nexus.app.data.HapticIntensity) = updateSettings { it.copy(hapticIntensity = intensity) }
    fun setKillSwitch(enabled: Boolean) = updateSettings { it.copy(killSwitch = enabled) }
    fun setBypassRussianApps(enabled: Boolean) { updateSettings { it.copy(bypassRussianApps = enabled) }; reapplyTunnel() }
    fun setAutoNetworkSwitch(enabled: Boolean) {
        updateSettings { it.copy(autoNetworkSwitch = enabled) }
        store.autoLockedServerId = null // re-pick for the current network next time Auto connects
    }
    fun setBlockAds(enabled: Boolean) = updateSettings { it.copy(blockAds = enabled) }
    fun setAppTheme(theme: net.nexus.app.data.AppTheme) = updateSettings { it.copy(appTheme = theme) }
    fun setAppFont(font: net.nexus.app.data.AppFont) = updateSettings { it.copy(appFont = font) }
    fun setDesignStyle(style: net.nexus.app.data.DesignStyle) = updateSettings { it.copy(designStyle = style) }
    fun setShowStars(on: Boolean) = updateSettings { it.copy(showStars = on) }
    fun setStarLevel(v: Int) = updateSettings { it.copy(starLevel = v.coerceIn(1, 5)) }
    fun setFluentBloom(v: Int) = updateSettings { it.copy(fluentBloom = v.coerceIn(0, 5)) }
    fun setShootingLevel(v: Int) = updateSettings { it.copy(shootingLevel = v.coerceIn(0, 4)) }
    fun setNavCompact(on: Boolean) = updateSettings { it.copy(navCompact = on) }
    fun setButtonSize(size: net.nexus.app.data.ButtonSize) = updateSettings { it.copy(buttonSize = size) }
    fun setBgPhoto(ver: Long) = updateSettings { it.copy(bgPhotoVer = ver) }
    fun setBgPhotoBlur(v: Int) = updateSettings { it.copy(bgPhotoBlur = v.coerceIn(0, 40)) }
    fun setBgPhotoDim(v: Int) = updateSettings { it.copy(bgPhotoDim = v.coerceIn(0, 85)) }
    fun setM3ButtonShape(id: String) = updateSettings { it.copy(m3ButtonShape = id) }
    fun setGlassButtonShape(id: String) = updateSettings { it.copy(glassButtonShape = id) }
    fun setPressEffect(on: Boolean) = updateSettings { it.copy(pressEffect = on) }
    fun setBgShapes(count: Int) = updateSettings { it.copy(bgShapes = count.coerceIn(0, 8)) }
    fun setAmoledMode(on: Boolean) = updateSettings { it.copy(amoledMode = on, lightMode = if (on) false else it.lightMode) }
    fun setLightMode(on: Boolean) = updateSettings { it.copy(lightMode = on, amoledMode = if (on) false else it.amoledMode) }
    fun setCustomTheme(accent: Int, bg: Int, particles: net.nexus.app.data.CustomParticles, particleColor: Int = 0) = updateSettings {
        it.copy(customAccent = accent, customBg = bg, customParticles = particles, customParticleColor = particleColor, appTheme = net.nexus.app.data.AppTheme.CUSTOM)
    }
    fun setAppIcon(icon: net.nexus.app.data.AppIcon) {
        updateSettings { it.copy(appIcon = icon) }
        net.nexus.app.ui.AppIconManager.applyIcon(getApplication(), icon)
        net.nexus.app.vpn.NexusVpnService.instance?.refreshNotification()
    }

    fun setUse3dGlobe(enabled: Boolean) = updateSettings { it.copy(use3dGlobe = enabled) }

    /**
     * Settings file for moving to another phone: theme and style, connection options (kill switch,
     * ad block, test URL), split-tunnel apps and launch options. Account, servers and the selected
     * server are not included (they belong to the account, not to the device).
     */
    fun exportSettingsJson(): String {
        val s = settings.value.copy(selectedServerId = null, bgPhotoVer = 0L) // photos stay on this phone
        return org.json.JSONObject()
            .put("type", SETTINGS_FILE_TYPE)
            .put("version", 1)
            .put("app", net.nexus.app.BuildConfig.VERSION_NAME)
            .put("language", androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags())
            .put("settings", store.settingsToJson(s))
            .toString(2)
    }

    /** Applies an exported settings file. Returns null on a broken/foreign file, else the language tag to apply ("" = keep). */
    fun importSettingsJson(text: String): String? = runCatching {
        val root = org.json.JSONObject(text)
        require(root.optString("type") == SETTINGS_FILE_TYPE)
        val imported = store.settingsFromJson(root.getJSONObject("settings"))
        val before = settings.value
        updateSettings { imported.copy(selectedServerId = before.selectedServerId) }
        if (imported.appIcon != before.appIcon) setAppIcon(imported.appIcon)
        root.optString("language", "")
    }.getOrNull()
    fun setThemeGridMode(grid: Boolean) = updateSettings { it.copy(themeGridMode = grid) }

    // ---------- updates ----------

    fun checkForUpdates(manual: Boolean = false) {
        val current = updateState.value
        if (current is UpdateState.Checking || current is UpdateState.Downloading) return

        viewModelScope.launch(Dispatchers.IO) {
            updateState.value = UpdateState.Checking
            try {
                val release = UpdateChecker.check()?.let { UpdatePatcher.resolve(getApplication(), it) }
                if (release != null) {
                    updateState.value = UpdateState.Available(release, autoPrompt = true)
                } else {
                    updateState.value = UpdateState.UpToDate
                    if (manual) {
                        emit(R.string.update_already_latest, BuildConfig.VERSION_NAME)
                    }
                }
            } catch (e: Exception) {
                updateState.value = UpdateState.Error(e.message ?: "Update check failed", isManual = manual)
                if (manual) {
                    emit(R.string.update_check_failed, e.message ?: "")
                }
            }
        }
    }

    fun startDownloadUpdate(release: AppReleaseInfo) {
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1) delta patch for the installed APK, if the release has one; 2) otherwise or on any failure, the full APK
                val patched = release.patch?.let { patch ->
                    updateState.value = UpdateState.Downloading(release, 0f, 0L, patch.size, isPatch = true)
                    try {
                        UpdatePatcher.downloadAndAssemble(getApplication(), release,
                            onDownload = { prog, read, total -> updateState.value = UpdateState.Downloading(release, prog, read, total, isPatch = true) },
                            onAssemble = { prog -> updateState.value = UpdateState.Downloading(release, prog, patch.size, patch.size, isPatch = true, assembling = true) })
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w("NexusUpdate", "patch update failed, downloading full APK: ${e.message}")
                        null
                    }
                }
                val file = patched ?: run {
                    val full = release.copy(patch = null)
                    updateState.value = UpdateState.Downloading(full, 0f, 0L, full.apkSize)
                    UpdateDownloader.download(getApplication(), full) { prog, read, total ->
                        updateState.value = UpdateState.Downloading(full, prog, read, total)
                    }
                }
                updateState.value = UpdateState.ReadyToInstall(release, file)
            } catch (e: CancellationException) {
                updateState.value = UpdateState.Available(release, autoPrompt = false)
            } catch (e: Exception) {
                updateState.value = UpdateState.Error(e.message ?: "Download failed", isManual = true)
                emit(R.string.update_check_failed, e.message ?: "")
            }
        }
    }

    fun cancelUpdateDownload() {
        downloadJob?.cancel()
        downloadJob = null
        val cur = updateState.value
        if (cur is UpdateState.Downloading) {
            updateState.value = UpdateState.Available(cur.release, autoPrompt = false)
        }
    }

    fun installUpdate(apkFile: File) {
        try {
            UpdateInstaller.installApk(getApplication(), apkFile)
        } catch (e: Exception) {
            emit(R.string.update_check_failed, e.message ?: "")
        }
    }

    fun dismissUpdateDialog() {
        val cur = updateState.value
        if (cur is UpdateState.Available) {
            updateState.value = cur.copy(autoPrompt = false)
        } else {
            updateState.value = UpdateState.Idle
        }
    }

    fun showUpdateDialog() {
        val cur = updateState.value
        if (cur is UpdateState.Available) {
            updateState.value = cur.copy(autoPrompt = true)
        }
    }

    // ---------- speed (only on tap) ----------

    /**
     * Downloads a test file through the core's loopback SOCKS inbound, i.e. through the VPN outbound
     * (the app itself is excluded from the TUN, so a plain request would measure the direct connection).
     */
    fun runSpeedTest() {
        if (speedTesting.value) return
        val port = VpnState.socksPort
        if (VpnState.status.value != VpnStatus.CONNECTED || port <= 0) {
            emit(R.string.speed_need_connect)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            speedTesting.value = true
            speedSamples.value = emptyList()
            try {
                val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port))
                val conn = URL("https://speed.cloudflare.com/__down?bytes=50000000").openConnection(proxy) as HttpURLConnection
                conn.connectTimeout = 8_000
                conn.readTimeout = 8_000
                var total = 0L
                val start = System.nanoTime()
                var lastSampleTime = start
                var lastSampleBytes = 0L
                val deadline = start + 7_000_000_000L
                try {
                    conn.inputStream.use { ins ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = ins.read(buf)
                            if (n < 0) break
                            total += n
                            val now = System.nanoTime()
                            val intervalSec = (now - lastSampleTime) / 1e9
                            if (intervalSec >= 0.25) {
                                val chunk = total - lastSampleBytes
                                val instantMbps = ((chunk * 8.0) / 1e6 / intervalSec).toFloat()
                                lastSampleTime = now
                                lastSampleBytes = total
                                if (instantMbps > 0f) {
                                    speedMbps.value = instantMbps.toDouble()
                                    speedSamples.update { (it + instantMbps).takeLast(24) }
                                }
                            }
                            if (now > deadline) break
                        }
                    }
                } finally {
                    conn.disconnect()
                }
                val seconds = (System.nanoTime() - start) / 1e9
                if (total <= 0 || seconds <= 0) error("no data")
                val finalMbps = (total * 8.0) / 1e6 / seconds
                speedMbps.value = finalMbps
                speedSamples.update { (it + finalMbps.toFloat()).takeLast(24) }
            } catch (e: Exception) {
                speedMbps.value = null
                speedSamples.value = emptyList()
                emit(R.string.speed_failed)
            } finally {
                speedTesting.value = false
            }
        }
    }

    // ---------- Telegram & Website Auth & Session Management ----------

    val isWebLoggingIn = MutableStateFlow(false)
    val webLoginError = MutableStateFlow<String?>(null)

    fun startPeriodicSessionWatchdog() {
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                // If VPN is actively connected, NexusVpnService handles periodic heartbeat.
                // We check every 25 seconds when VPN is disconnected to avoid unnecessary duplicate polling.
                val interval = if (net.nexus.app.vpn.VpnState.status.value == net.nexus.app.vpn.VpnStatus.CONNECTED) 30_000L else 20_000L
                delay(interval)
                val user = telegramUser.value
                if (user != null) {
                    val hwid = store.getOrCreateHwid()
                    val isValid = TelegramAuthManager.validateDeviceSession(hwid, user.cleanUsername, user.telegramId, appToken = user.appToken)
                    if (!isValid) {
                        android.util.Log.w("NexusAuth", "Device was unlinked or kicked remotely! Revoking local session.")
                        revokeSession(getApplication<android.app.Application>().getString(R.string.device_unlinked))
                    }
                }
            }
        }
    }

    fun checkAndSyncOnResume() {
        val user = telegramUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val hwid = store.getOrCreateHwid()
            val isValid = TelegramAuthManager.validateDeviceSession(hwid, user.cleanUsername, user.telegramId, appToken = user.appToken)
            if (!isValid) {
                revokeSession(getApplication<android.app.Application>().getString(R.string.device_unlinked))
            } else {
                syncTelegramSubscription(quiet = true)
            }
        }
    }

    fun revokeSession(reason: String = getApplication<android.app.Application>().getString(R.string.device_unlinked)) {
        viewModelScope.launch(Dispatchers.Main) {
            NexusVpnService.stop(getApplication())
            telegramUser.value = null
            store.saveTelegramUser(null)
            store.saveProviders(emptyList())
            providers.value = emptyList()
            telegramAuthState.value = TelegramAuthState.Idle
            emit(R.string.device_session_revoked)
        }
    }

    fun lastWebLogin(): String = store.lastWebLogin

    fun loginWithWebsite(identifier: String, pass: String, onSuccess: () -> Unit) {
        if (identifier.isBlank() || pass.isBlank()) {
            webLoginError.value = getApplication<android.app.Application>().getString(R.string.login_fill_all)
            return
        }
        webLoginError.value = null
        isWebLoggingIn.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = TelegramAuthManager.loginWithWebsite(identifier, pass)
                if (res.success && res.user != null) {
                    store.lastWebLogin = identifier.trim()
                    webLoginError.value = null
                    isWebLoggingIn.value = false
                    withContext(Dispatchers.Main) {
                        onSuccess()
                    }
                    applyConfirmedTelegramUser(res.user, sessionToken = res.token)
                } else {
                    isWebLoggingIn.value = false
                    webLoginError.value = res.error ?: getApplication<android.app.Application>().getString(R.string.login_wrong)
                }
            } catch (e: Exception) {
                isWebLoggingIn.value = false
                webLoginError.value = e.message ?: getApplication<android.app.Application>().getString(R.string.login_conn_error)
            }
        }
    }

    var activeTelegramSessionId: String? = null
        private set

    fun startTelegramAuth() {
        telegramAuthJob?.cancel()
        telegramAuthState.value = TelegramAuthState.CreatingSession
        telegramAuthJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val (sessionId, botUrl) = TelegramAuthManager.createLoginSession()
                activeTelegramSessionId = sessionId
                telegramAuthState.value = TelegramAuthState.WaitingConfirmation(sessionId, botUrl)

                // Poll every 1200ms for up to 3 minutes (150 iterations)
                var confirmedUser: TelegramUser? = null
                for (i in 0 until 150) {
                    delay(1200)
                    val u = TelegramAuthManager.checkLoginSession(sessionId)
                    if (u != null) {
                        confirmedUser = u
                        break
                    }
                }

                if (confirmedUser == null) {
                    activeTelegramSessionId = null
                    telegramAuthState.value = TelegramAuthState.Error(getApplication<android.app.Application>().getString(R.string.tg_auth_timeout))
                    return@launch
                }

                activeTelegramSessionId = null
                applyConfirmedTelegramUser(confirmedUser, sessionToken = sessionId)
            } catch (e: CancellationException) {
                // User cancelled or dismissed
            } catch (e: Exception) {
                activeTelegramSessionId = null
                telegramAuthState.value = TelegramAuthState.Error(e.message ?: getApplication<android.app.Application>().getString(R.string.tg_auth_error_title))
            }
        }
    }

    fun checkActiveTelegramAuthNow() {
        val sId = activeTelegramSessionId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val u = TelegramAuthManager.checkLoginSession(sId)
            if (u != null) {
                activeTelegramSessionId = null
                applyConfirmedTelegramUser(u, sessionToken = sId)
            }
        }
    }

    /**
     * nexus://auth?session=…&user=… can be fired by any web page or app. It is accepted only when it
     * belongs to the Telegram login THIS app started (same session id); otherwise a link carrying
     * someone else's valid account would silently switch this phone onto their account.
     */
    fun handleAuthDeepLink(userBase64: String?, sessionParam: String?) {
        val pending = activeTelegramSessionId ?: return
        if (sessionParam.isNullOrBlank()) return
        val same = sessionParam == pending || sessionParam.removePrefix("app_") == pending.removePrefix("app_")
        if (!same) return
        if (!userBase64.isNullOrBlank()) applyTelegramAuthBase64(userBase64) else checkAndApplyTelegramSession(sessionParam)
    }

    fun applyTelegramAuthBase64(base64Str: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val jsonStr = String(android.util.Base64.decode(base64Str, android.util.Base64.DEFAULT), Charsets.UTF_8)
                val json = org.json.JSONObject(jsonStr)
                val cleanUsername = json.optString("cleanUsername", "").ifBlank {
                    json.optString("tgUsername", "").removePrefix("@").trim()
                }
                val tgId = json.optLong("telegramId", 0L).let { if (it > 0) it else json.optLong("telegramChatId", 0L) }
                val subObj = json.optJSONObject("subscription")
                val subUrl = subObj?.optString("subscriptionUrl", "") ?: ""
                val status = subObj?.optString("status", "none") ?: "none"
                val expireAt = subObj?.optString("expireAt", "") ?: ""
                val devicesCount = subObj?.optInt("devicesCount", 3) ?: 3

                val u = TelegramUser(
                    tgUsername = cleanUsername,
                    siteName = json.optString("siteName", ""),
                    telegramId = tgId,
                    subscriptionUrl = subUrl,
                    expireAt = expireAt,
                    status = status,
                    devicesCount = devicesCount,
                    appToken = json.optString("appToken", ""),
                )
                // The payload arrives via a deep link that any web page can fire, so nothing in it is
                // trusted on its own: a server-signed appToken is mandatory and the account is only
                // committed after the server confirms it. The subscription URL always comes from the server.
                if (u.appToken.isBlank() || u.telegramId <= 0) {
                    emit(R.string.status_error)
                    return@launch
                }
                applyConfirmedTelegramUser(u.copy(subscriptionUrl = ""), requireServerAuth = true)
            } catch (e: Exception) {
                emit(R.string.status_error)
            }
        }
    }

    fun checkAndApplyTelegramSession(sessionId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val u = TelegramAuthManager.checkLoginSession(sessionId)
                if (u != null) {
                    applyConfirmedTelegramUser(u, sessionToken = sessionId)
                }
            } catch (_: Exception) {}
        }
    }

    private suspend fun applyConfirmedTelegramUser(
        confirmedUser: TelegramUser,
        sessionToken: String? = null,
        requireServerAuth: Boolean = false,
    ) {
        var serverCount = 0
        var finalUser = confirmedUser

        val hwid = store.getOrCreateHwid()
        if (!requireServerAuth) {
            telegramUser.value = finalUser
            store.saveTelegramUser(finalUser)
        }
        val hs = TelegramAuthManager.handshake(hwid, finalUser.cleanUsername, finalUser.telegramId, sessionToken = sessionToken, appToken = finalUser.appToken)
        if (requireServerAuth) {
            if (!(hs.success && hs.authenticated)) {
                emit(R.string.status_error)
                return
            }
            telegramUser.value = finalUser
            store.saveTelegramUser(finalUser)
        }
        if (hs.success && hs.authenticated) {
            if (hs.user != null) {
                finalUser = hs.user.copy(appToken = finalUser.appToken)
                telegramUser.value = finalUser
                store.saveTelegramUser(finalUser)
            }
            if (hs.servers.isNotEmpty()) {
                setNexusServers(hs.servers, finalUser.usedTrafficBytes, 0, finalUser.trafficLimitBytes, expSecondsOf(finalUser))
                serverCount = hs.servers.size
            } else if (hs.user != null && !hs.user.isSubscribed) {
                dropNexusServers()
            }
        }
        // The server says the subscription is not active: nothing to fetch from its link.
        val knownInactive = hs.success && hs.authenticated && hs.user != null && !hs.user.isSubscribed

        // Direct fallback during login if handshake returned no servers:
        // Fetch directly from subscription URL so serverCount is immediately populated!
        if (serverCount == 0 && !knownInactive) {
            val refreshedUser = TelegramAuthManager.refreshFromRemnaWave(finalUser)
            val effectiveUrl = refreshedUser.subscriptionUrl.ifBlank { finalUser.subscriptionUrl }
            if (effectiveUrl.isNotBlank() && (effectiveUrl.startsWith("http://") || effectiveUrl.startsWith("https://"))) {
                val fetchResult = runCatching { SubscriptionFetcher.fetch(effectiveUrl, hwid) }.getOrNull()
                if (fetchResult != null && fetchResult.servers.isNotEmpty()) {
                    finalUser = refreshedUser.copy(
                        usedTrafficBytes = fetchResult.upload,
                        trafficLimitBytes = fetchResult.total
                    )
                    telegramUser.value = finalUser
                    store.saveTelegramUser(finalUser)
                    setNexusServers(fetchResult.servers, fetchResult.upload, fetchResult.download, fetchResult.total, fetchResult.expireAt, fallback = true)
                    serverCount = fetchResult.servers.size
                }
            }
        }

        telegramAuthState.value = TelegramAuthState.Success(finalUser, serverCount)
        emit(R.string.tg_auth_success, finalUser.formattedUsername)
    }

    fun dismissTelegramAuthDialog() {
        activeTelegramSessionId = null
        telegramAuthJob?.cancel()
        telegramAuthJob = null
        telegramAuthState.value = TelegramAuthState.Idle
    }

    fun syncTelegramSubscription(quiet: Boolean = false) {
        val user = telegramUser.value ?: return
        if (isSyncingTelegram.value) return

        val now = System.currentTimeMillis()
        if (now < nextAllowedSyncTime) {
            if (!quiet) {
                val remainingSec = ((nextAllowedSyncTime - now + 999L) / 1000L).toInt()
                emit(R.string.tg_sync_cooldown, remainingSec)
            }
            return
        }

        val cdMs = SYNC_COOLDOWN_MS // owner: a refresh every 5 s is fine
        wasPingedForNextSync = false
        startCooldown(cdMs)

        viewModelScope.launch(Dispatchers.IO) {
            isSyncingTelegram.value = true
            try {
                val hwid = store.getOrCreateHwid()
                var hs = TelegramAuthManager.handshake(hwid, user.cleanUsername, user.telegramId, appToken = user.appToken)
                if (hs.success && !hs.authenticated) {
                    revokeSession(getApplication<android.app.Application>().getString(R.string.device_unlinked))
                    return@launch
                }

                // Subscription not active (expired / disabled): its servers no longer carry traffic.
                if (hs.success && hs.authenticated && hs.user != null && !hs.user.isSubscribed) {
                    val inactiveUser = hs.user.copy(appToken = user.appToken)
                    telegramUser.value = inactiveUser
                    store.saveTelegramUser(inactiveUser)
                    dropNexusServers()
                    net.nexus.app.auth.SubscriptionNotifier.checkAndNotify(getApplication(), inactiveUser)
                    if (!quiet) emit(R.string.tg_no_active_sub)
                    return@launch
                }

                // Fallback 1: If handshake failed or returned no servers, refresh user via RemnaWave API and fetch subscription URL directly
                var fromFallback = false
                if (!hs.success || hs.servers.isEmpty()) {
                    val refreshedUser = TelegramAuthManager.refreshFromRemnaWave(user)
                    val effectiveUrl = refreshedUser.subscriptionUrl.ifBlank { user.subscriptionUrl }
                    if (effectiveUrl.isNotBlank() && (effectiveUrl.startsWith("http://") || effectiveUrl.startsWith("https://"))) {
                        val fetchResult = runCatching { SubscriptionFetcher.fetch(effectiveUrl, hwid) }.getOrNull()
                        if (fetchResult != null && fetchResult.servers.isNotEmpty()) {
                            hs = HandshakeResult(
                                success = true,
                                authenticated = true,
                                user = refreshedUser,
                                servers = fetchResult.servers
                            )
                            fromFallback = true
                        }
                    }
                }

                if (hs.success) {
                    val activeUser = hs.user?.copy(appToken = user.appToken) ?: user
                    telegramUser.value = activeUser
                    store.saveTelegramUser(activeUser)
                    net.nexus.app.auth.SubscriptionNotifier.checkAndNotify(getApplication(), activeUser)

                    if (hs.servers.isNotEmpty()) {
                        setNexusServers(hs.servers, activeUser.usedTrafficBytes, 0, activeUser.trafficLimitBytes, expSecondsOf(activeUser), fallback = fromFallback)
                        if (!quiet) {
                            emit(R.string.tg_sync_success, hs.servers.size)
                        }
                    } else if (activeUser.status != "active" && !quiet) {
                        emit(R.string.tg_no_active_sub)
                    } else if (!quiet) {
                        val count = providers.value.flatMap { it.servers }.size
                        emit(R.string.tg_sync_success, count)
                    }
                } else {
                    // Fallback 2: Direct fetch from user's current subscriptionUrl if present
                    var fallbackSuccess = false
                    val effectiveUrl = user.subscriptionUrl
                    if (effectiveUrl.isNotBlank() && (effectiveUrl.startsWith("http://") || effectiveUrl.startsWith("https://"))) {
                        val fetchResult = runCatching { SubscriptionFetcher.fetch(effectiveUrl, hwid) }.getOrNull()
                        if (fetchResult != null && fetchResult.servers.isNotEmpty()) {
                            // Same NEXUS group as the handshake fills: no second copy of the servers.
                            setNexusServers(fetchResult.servers, fetchResult.upload, fetchResult.download, fetchResult.total, fetchResult.expireAt, fallback = true)
                            fallbackSuccess = true
                            if (!quiet) emit(R.string.tg_sync_success, fetchResult.servers.size)
                        }
                    }
                    if (!fallbackSuccess && !quiet) {
                        emit(R.string.tg_sync_failed, getApplication<android.app.Application>().getString(R.string.sync_server_error))
                    }
                }
            } catch (e: Exception) {
                if (!quiet) {
                    emit(R.string.tg_sync_failed, e.message ?: getApplication<android.app.Application>().getString(R.string.sync_error))
                }
            } finally {
                isSyncingTelegram.value = false
            }
        }
    }

    fun logoutTelegram() {
        // Disconnect VPN tunnel immediately on logout
        NexusVpnService.stop(getApplication())
        net.nexus.app.vpn.VpnState.disconnected()

        val user = telegramUser.value ?: return
        val hwid = store.getOrCreateHwid()
        viewModelScope.launch(Dispatchers.IO) {
            TelegramAuthManager.unregisterDevice(user, hwid)
        }
        mutate { list ->
            NexusSync.withoutNexus(list).filterNot { it.url != null && it.url == user.subscriptionUrl }
        }
        ensureSelection()
        telegramUser.value = null
        store.saveTelegramUser(null)
        emit(R.string.tg_auth_logged_out)
    }

    private companion object {
        const val PING_COOLDOWN_MS = 2_500L
        const val SYNC_COOLDOWN_MS = 5_000L
    }
}
