package net.nexus.app.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import hev.htproxy.TProxyService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.nexus.app.MainActivity
import net.nexus.app.R
import net.nexus.app.core.ConfigBuilder
import net.nexus.app.core.XrayCore
import net.nexus.app.data.SplitMode
import net.nexus.app.data.AppIcon
import net.nexus.app.data.NexusSync
import net.nexus.app.data.Store
import java.io.File

class NexusVpnService : VpnService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var tun: ParcelFileDescriptor? = null
    /**
     * Starts run one at a time. startVpn() blocks (DNS, native start), so cancelling its job did not
     * stop it: two starts overlapped (a quick server switch, tile + app), the second native start found
     * the tunnel busy ("hev-socks5-tunnel failed to start"), or the older start finished last and won.
     */
    private val startMutex = kotlinx.coroutines.sync.Mutex()
    private val startGen = java.util.concurrent.atomic.AtomicInteger()
    private var vpnJob: kotlinx.coroutines.Job? = null
    private var watchdogJob: kotlinx.coroutines.Job? = null
    private var sessionWatchdogJob: kotlinx.coroutines.Job? = null
    private var activeServerId: String? = null
    private var isAutoMode: Boolean = false
    private var speedTickerJob: kotlinx.coroutines.Job? = null

    val isConnected: Boolean get() = tun != null && XrayCore.isRunning

    private var isScreenOn: Boolean = true
    private var screenReceiverRegistered = false
    private val screenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        runCatching {
            val filter = android.content.IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            registerReceiver(screenReceiver, filter)
            screenReceiverRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopVpn()
            else -> {
                // No extra: the system restarted the service after killing it (START_STICKY) or started it
                // as the always-on VPN. Come back on the server the user chose, and only if they want it on.
                val restart = intent?.getStringExtra(EXTRA_SERVER_ID) == null
                val store = Store(this)
                if (restart && intent?.action != android.net.VpnService.SERVICE_INTERFACE && !store.vpnWanted) {
                    stopSelf(); return START_NOT_STICKY
                }
                net.nexus.app.diag.Diag.event("SVC", if (restart) "restart by system (${intent?.action ?: "killed"})" else "start")
                val serverId = intent?.getStringExtra(EXTRA_SERVER_ID)
                    ?: store.loadSettings().selectedServerId ?: Store.AUTO_SERVER_ID
                // Android 12+ may refuse a foreground start from the background (sticky restart): give up
                // quietly instead of crashing, the user reconnects from the app.
                if (runCatching { showNotification(getString(R.string.notif_connecting)) }.isFailure) {
                    net.nexus.app.diag.Diag.event("SVC", "foreground start refused")
                    stopSelf(); return START_NOT_STICKY
                }
                store.vpnWanted = true
                val gen = startGen.incrementAndGet()
                vpnJob?.cancel()
                vpnJob = scope.launch {
                    startMutex.lock()
                    try {
                        if (gen == startGen.get()) startVpn(serverId, gen, byUser = !restart)
                    } finally {
                        startMutex.unlock()
                    }
                }
            }
        }
        // Sticky: a memory kill on a weak device (tablets) brings the tunnel back instead of dropping it
        return START_STICKY
    }

    private fun stale(gen: Int) = gen != startGen.get()
    @Volatile private var stoppedGen = -1

    /**
     * A start that lost the race to a newer start leaves the cleanup to it; one that lost to a stop
     * (Disconnect pressed mid-connect) tears down what it brought up, or the tunnel would linger.
     */
    private fun abandon() {
        if (stoppedGen != startGen.get()) return
        stopBridge()
        XrayCore.stopQuietly()
        runCatching { tun?.close() }; tun = null
        // this start may have marked "connecting" after the stop: the UI must end up disconnected
        VpnState.disconnected()
        updateTileState()
        NexusAppWidgetProvider.updateAllWidgets(this)
    }

    /** Stops the native bridge and waits until it has really let go of the TUN (it stops asynchronously). */
    private fun stopBridge() {
        runCatching { TProxyService.TProxyStopService() }
        var waited = 0
        while (waited < 1_500 && runCatching { TProxyService.TProxyIsRunning() }.getOrDefault(false)) {
            Thread.sleep(25); waited += 25
        }
    }

    /**
     * Measures the servers Auto may choose from and locks it onto the quickest one. A tunnel that is still
     * up keeps working meanwhile. Nobody answered: the lock stays empty and the stored delays decide.
     */
    private suspend fun compareForAuto(store: Store, gen: Int) {
        val (first, then) = store.autoCandidates()
        store.lockAuto(null, fallback = false)
        if (first.size + then.size < 2) return
        VpnState.connecting(Store.AUTO_SERVER_ID, isAuto = true)
        VpnState.scanning(first.map { it.id }.toSet(), emptyMap())
        updateTileState()
        runCatching { XrayCore.init(this) }
        val url = store.loadSettings().testUrl
        val r = try {
            net.nexus.app.core.AutoScan(scope, { net.nexus.app.core.ServerPing.sure(it, url) }, net.nexus.app.core.ServerPing::entrance)
                .run(first, then) { asked, pings -> if (!stale(gen)) VpnState.scanning(asked.map { it.id }.toSet(), pings) }
        } finally { VpnState.scanned() }
        store.saveProviders(store.loadProviders().map { p -> p.copy(servers = p.servers.map { s -> r.pings[s.id]?.let { s.copy(pingMs = it) } ?: s }) })
        val other = r.best != null && r.best in then
        store.lockAuto(r.best, fallback = other)
        net.nexus.app.diag.Diag.event("AUTO", "compared ${r.pings.size}/${first.size}+${then.size}${if (other) ", other group" else ""}, best ${r.best?.let { r.pings[it.id] } ?: "none"}")
    }

    private suspend fun startVpn(serverId: String?, gen: Int, byUser: Boolean = false) {
        Store(this).let { store ->
            // Tapped "connect" on Auto, or Auto has nothing chosen yet. A reconnect of a live tunnel keeps its server.
            if ((serverId == null || serverId == Store.AUTO_SERVER_ID) && store.loadTelegramUser() != null && (byUser && !isConnected || store.autoLockedServerId == null)) {
                compareForAuto(store, gen)
                if (stale(gen)) { abandon(); return }
            }
        }
        stopBridge()
        XrayCore.stopQuietly()
        // The previous tunnel (a live one or the kill-switch block) stays up until the new one is
        // established, so reconnecting never leaves a gap where traffic goes around the VPN.
        val previousTun = tun

        val store = Store(this)
        // Tile, widget and boot start the service directly: never connect without a logged-in account.
        if (store.loadTelegramUser() == null) {
            runCatching { previousTun?.close() }; tun = null
            fail(getString(R.string.vpn_login_required), allowBlock = false); return
        }
        val isAuto = (serverId == Store.AUTO_SERVER_ID || serverId == null)
        isAutoMode = isAuto
        fun pick() = if (isAuto) store.resolveAutoServer() else store.findServer(serverId) ?: store.replaceLostServer()
        var server = pick()
        if (server == null) {
            // The list is empty: the subscription had ended (its servers are removed then) or was never
            // loaded. Ask once more, it may have been renewed since; then say what is wrong in plain words.
            VpnState.connecting(serverId ?: Store.AUTO_SERVER_ID, isAuto = isAuto)
            val user = store.loadTelegramUser()
            if (user != null) runCatching { backgroundSync(store, user, store.getOrCreateHwid(), starting = true) }
            if (stale(gen)) { abandon(); return }
            server = pick()
        }
        if (server == null) {
            val inactive = store.loadTelegramUser()?.isSubscribed == false
            runCatching { previousTun?.close() }; tun = null
            fail(getString(if (inactive) R.string.vpn_sub_inactive else R.string.vpn_no_servers), allowBlock = false); return
        }
        activeServerId = server.id
        VpnState.connecting(server.id, isAuto = isAuto, serverName = server.name)
        updateTileState()
        NexusAppWidgetProvider.updateAllWidgets(this)

        try {
            XrayCore.init(this)
            val socksPort = java.net.ServerSocket(0).use { it.localPort }
            VpnState.socksPort = socksPort
            val settings = store.loadSettings()
            val (socksUser, socksPass) = net.nexus.app.core.LocalSocksAuth.rotate(socksPort)
            val config = ConfigBuilder.forTunnel(server, socksPort, blockAds = settings.blockAds, socksUser = socksUser, socksPass = socksPass)

            val pfd = buildTun(store) ?: error("VPN permission was revoked")
            tun = pfd
            if (previousTun != null && previousTun !== pfd) runCatching { previousTun.close() }

            val yamlFile = File(filesDir, "hev-tunnel.yaml")
            val yamlContent = """
                tunnel:
                  name: tun0
                  mtu: 1360
                  ipv4: $TUN_IPV4
                  ipv6: '$TUN_IPV6'

                socks5:
                  port: $socksPort
                  address: 127.0.0.1
                  username: '$socksUser'
                  password: '$socksPass'
                  udp: 'udp'
                  udp-address: 127.0.0.1

                misc:
                  task-stack-size: 86016
                  connect-timeout: 5000
                  tcp-read-write-timeout: 300000
                  udp-read-write-timeout: 60000
                  log-file: /dev/null
                  log-level: error
                  limit-nofile: 65535
            """.trimIndent()
            yamlFile.writeText(yamlContent)

            // Start Xray in SOCKS mode (tunFd = 0)
            // Core log lines can name visited sites: keep them out of release logcat
            XrayCore.start(config, 0) { line -> if (net.nexus.app.BuildConfig.DEBUG) android.util.Log.i("NexusVPN", "Xray: $line") }

            if (stale(gen)) { abandon(); return } // a newer start or a stop came in

            // Bridge Android TUN to Xray SOCKS5 via high-performance lwIP native stack (same engine as INCY and Happ).
            // A bridge still shutting down makes the start fail: stop, wait, retry before giving up.
            var started = false
            for (attempt in 0 until 3) {
                started = runCatching { TProxyService.TProxyStartService(yamlFile.absolutePath, pfd.fd) }.getOrDefault(false)
                if (started || stale(gen)) break
                android.util.Log.w("NexusVPN", "hev start failed (attempt ${attempt + 1}), retrying")
                stopBridge()
                Thread.sleep(150L * (attempt + 1))
            }
            if (stale(gen)) { abandon(); return }
            if (!started) {
                error("hev-socks5-tunnel failed to start")
            }

            VpnState.connected(server.id, isAuto = isAuto, serverName = server.name)
            val notifText = if (isAuto) {
                getString(R.string.notif_connected_auto, server.name)
            } else {
                getString(R.string.notif_connected, server.name)
            }
            showNotification(notifText)
            startSpeedTicker(server.name)
            updateTileState()
            NexusAppWidgetProvider.updateAllWidgets(this)
            startSessionWatchdog()
            startNetworkWatch()

            if (isAuto) {
                startWatchdog(socksPort)
            }
        } catch (t: Throwable) {
            if (stale(gen)) { abandon(); return }
            runCatching { TProxyService.TProxyStopService() }
            XrayCore.stopQuietly()
            // fail() keeps the tunnel as a block when the kill switch is on, closes it otherwise
            fail(t.message ?: t.javaClass.simpleName)
            updateTileState()
            NexusAppWidgetProvider.updateAllWidgets(this)
        }
    }

    @Suppress("UNUSED_PARAMETER")
    private fun startWatchdog(socksPort: Int) {
        // Disabled on purpose: the periodic health probe (every 20-60 s) made Auto mode hop between
        // servers whenever the probe host was unreachable (e.g. on whitelist-only mobile networks).
        // Auto now locks onto one server (Store.resolveAutoServer); switching is the user's choice.
        watchdogJob?.cancel()
        watchdogJob = null
    }

    private fun buildTun(store: Store): ParcelFileDescriptor? {
        val settings = store.loadSettings()
        val b = Builder()
            .setSession("nexus.net")
            .setMtu(1360)
            .addAddress(TUN_IPV4, 16)
            .addRoute("0.0.0.0", 0)

        if (settings.blockAds) {
            b.addDnsServer("94.140.14.14")
            b.addDnsServer("94.140.15.15")
        } else {
            b.addDnsServer("1.1.1.1")
            b.addDnsServer("8.8.8.8")
        }

        // Add IPv6 route to prevent leaks on LTE / dual-stack networks
        runCatching {
            b.addAddress(TUN_IPV6, 128)
            b.addRoute("::", 0)
        }

        if (Build.VERSION.SDK_INT >= 29) b.setMetered(false)

        // "Russian apps direct": banks, Gosuslugi, Yandex, VK, marketplaces... never see the VPN.
        val ruApps = if (settings.bypassRussianApps) net.nexus.app.data.RussianApps.installed(packageManager, packageName) else emptyList()

        // The app itself always stays outside the tunnel: the core's own sockets to the proxy server
        // must not loop back into the TUN, and subscription updates must work while connected.
        when (settings.splitMode) {
            SplitMode.ONLY -> {
                val apps = settings.splitApps - packageName - ruApps.toSet()
                if (apps.isEmpty()) {
                    android.util.Log.w("NexusVPN", "SplitMode.ONLY selected with 0 apps, routing all traffic")
                } else {
                    apps.forEach { runCatching { b.addAllowedApplication(it) } }
                }
            }
            SplitMode.BYPASS -> {
                (settings.splitApps + ruApps).forEach { runCatching { b.addDisallowedApplication(it) } }
                b.addDisallowedApplication(packageName)
            }
            SplitMode.OFF -> {
                ruApps.forEach { runCatching { b.addDisallowedApplication(it) } }
                b.addDisallowedApplication(packageName)
            }
        }
        return b.establish()
    }

    /**
     * Connection failed or dropped. With the kill switch on (and an account logged in) the tunnel
     * is kept up with nothing reading it: every app's traffic goes into it and is dropped, so
     * nothing leaks around the VPN until the user reconnects or presses Disconnect.
     */
    private fun fail(message: String, allowBlock: Boolean = true) {
        speedTickerJob?.cancel()
        speedTickerJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        runCatching { TProxyService.TProxyStopService() }
        XrayCore.stopQuietly()
        if (allowBlock && engageKillSwitch(message)) return
        runCatching { tun?.close() }; tun = null
        VpnState.failed(message)
        updateTileState()
        NexusAppWidgetProvider.updateAllWidgets(this)
        stopForegroundCompat()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID)
        stopSelf()
    }

    private fun engageKillSwitch(message: String): Boolean {
        val store = Store(this)
        val enabled = runCatching { store.loadSettings().killSwitch }.getOrDefault(false)
        if (!enabled || store.loadTelegramUser() == null) return false
        if (tun == null) tun = runCatching { buildTun(store) }.getOrNull()
        if (tun == null) return false // no VPN permission: nothing to block with
        VpnState.failed(message)
        showNotification(getString(R.string.kill_switch_blocking))
        updateTileState()
        NexusAppWidgetProvider.updateAllWidgets(this)
        android.util.Log.w("NexusVPN", "Kill switch: traffic blocked after failure: $message")
        return true
    }

    private fun startSessionWatchdog() {
        sessionWatchdogJob?.cancel()
        sessionWatchdogJob = scope.launch(Dispatchers.IO) {
            val store = Store(this@NexusVpnService)
            val user = store.loadTelegramUser()
            val hwid = store.getOrCreateHwid()
            if (user != null) {
                runCatching {
                    net.nexus.app.auth.TelegramAuthManager.handshake(hwid, user.cleanUsername, user.telegramId, appToken = user.appToken)
                }
            }

            var ticks = 0
            while (isActive) {
                // Session check once a minute (was every 15 s): a kicked device still drops within a minute,
                // with 4x fewer wake-ups and requests while the VPN is on.
                delay(SESSION_CHECK_MS)
                if (!XrayCore.isRunning || tun == null) break
                // Every 30 min: pick up server changes (new keys after a link rotation, removed nodes,
                // an expired subscription) even while the app itself is closed.
                if (++ticks % BACKGROUND_SYNC_TICKS == 0) {
                    store.loadTelegramUser()?.let { u -> runCatching { backgroundSync(store, u, hwid) } }
                    if (!XrayCore.isRunning || tun == null) break
                }
                val currentUser = store.loadTelegramUser()
                if (currentUser != null) {
                    val valid = net.nexus.app.auth.TelegramAuthManager.validateDeviceSession(
                        hwid,
                        currentUser.cleanUsername,
                        currentUser.telegramId,
                        appToken = currentUser.appToken
                    )
                    if (!valid) {
                        android.util.Log.w("NexusVPN", "Remote session revoked: stopping VPN")
                        store.saveTelegramUser(null)
                        store.saveProviders(emptyList())
                        withContext(Dispatchers.Main) {
                            stopVpn()
                            showNotification(getString(R.string.device_unlinked))
                            val intent = Intent("net.nexus.app.ACTION_SESSION_REVOKED").apply {
                                setPackage(packageName)
                            }
                            sendBroadcast(intent)
                        }
                        break
                    }
                }
            }
        }
    }

    /**
     * Refreshes the account's NEXUS servers in storage. Stops the tunnel when the subscription is over,
     * and reconnects when the running server's config changed (or, in Auto, when it disappeared).
     */
    private suspend fun backgroundSync(store: Store, user: net.nexus.app.auth.TelegramUser, hwid: String, starting: Boolean = false) {
        val hs = net.nexus.app.auth.TelegramAuthManager.handshake(hwid, user.cleanUsername, user.telegramId, appToken = user.appToken)
        if (!hs.success || !hs.authenticated) return // a kicked device is handled by the session check
        val fresh = hs.user?.copy(appToken = user.appToken)
        if (fresh != null) store.saveTelegramUser(fresh)
        val before = store.loadProviders()

        if (fresh != null && !fresh.isSubscribed) {
            store.saveProviders(NexusSync.withoutNexus(before))
            net.nexus.app.auth.SubscriptionNotifier.checkAndNotify(this, fresh)
            net.nexus.app.diag.Diag.event("SUB", "not active (${fresh.status}): servers removed")
            if (!starting) withContext(Dispatchers.Main) { stopVpn() }
            return
        }
        if (hs.servers.isEmpty()) return

        val exp = runCatching {
            val e = fresh?.expireAt.orEmpty()
            if (e.isNotBlank()) java.time.Instant.parse(e).epochSecond else 0L
        }.getOrDefault(0L)
        val after = NexusSync.withNexus(
            before, hs.servers,
            upload = fresh?.usedTrafficBytes ?: 0L, download = 0L, total = fresh?.trafficLimitBytes ?: 0L, expireAt = exp,
        )
        store.saveProviders(after)
        if (starting) return

        val id = activeServerId ?: return
        val old = before.flatMap { it.servers }.firstOrNull { it.id == id }
        val new = after.flatMap { it.servers }.firstOrNull { it.id == id }
        val reconnectTo = when {
            new == null && isAutoMode -> Store.AUTO_SERVER_ID.also { store.autoLockedServerId = null }
            new != null && (old?.outbounds != new.outbounds || old?.fullConfig != new.fullConfig) ->
                if (isAutoMode) Store.AUTO_SERVER_ID else id
            else -> null
        } ?: return
        android.util.Log.i("NexusVPN", "Server config changed in the background: reconnecting")
        withContext(Dispatchers.Main) { start(this@NexusVpnService, reconnectTo) }
    }

    // ---- Auto mode follows the network: Wi-Fi servers on Wi-Fi, whitelist-bypass servers on mobile
    private var netCallback: android.net.ConnectivityManager.NetworkCallback? = null
    private var netCheckJob: kotlinx.coroutines.Job? = null
    private var lastOnWifi: Boolean? = null

    private fun startNetworkWatch() {
        stopNetworkWatch()
        val cm = getSystemService(android.net.ConnectivityManager::class.java) ?: return
        lastOnWifi = Store(this).onWifiOrEthernet()
        val cb = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) = scheduleNetworkCheck()
            override fun onLost(network: android.net.Network) = scheduleNetworkCheck()
            override fun onCapabilitiesChanged(network: android.net.Network, caps: android.net.NetworkCapabilities) = scheduleNetworkCheck()
        }
        val req = android.net.NetworkRequest.Builder()
            .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        runCatching { cm.registerNetworkCallback(req, cb); netCallback = cb }
    }

    private fun stopNetworkWatch() {
        netCheckJob?.cancel(); netCheckJob = null
        val cb = netCallback ?: return
        netCallback = null
        runCatching { getSystemService(android.net.ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) }
    }

    private fun scheduleNetworkCheck() {
        netCheckJob?.cancel()
        netCheckJob = scope.launch(Dispatchers.IO) {
            delay(3_000L) // let the switch settle (Wi-Fi drops, mobile takes over)
            val store = Store(this@NexusVpnService)
            if (!isAutoMode || !XrayCore.isRunning || !store.loadSettings().autoNetworkSwitch) return@launch
            val wifi = store.onWifiOrEthernet()
            if (wifi == lastOnWifi) return@launch
            lastOnWifi = wifi
            val current = activeServerId?.let { id -> store.loadProviders().flatMap { it.servers }.firstOrNull { it.id == id } } ?: return@launch
            val all = store.loadProviders().flatMap { it.servers }
            if (all.none { Store.isWlBypass(it) }) return@launch // no mobile servers to switch to
            if (Store.isWlBypass(current) != wifi) return@launch // already the right kind for this network
            android.util.Log.i("NexusVPN", "Network changed (wifi=$wifi): Auto switches server group")
            store.autoLockedServerId = null
            withContext(Dispatchers.Main) { start(this@NexusVpnService, Store.AUTO_SERVER_ID) }
        }
    }

    fun stopVpn() {
        Store(this).vpnWanted = false
        stoppedGen = startGen.incrementAndGet() // a start still in flight must not bring the tunnel back
        stopNetworkWatch()
        sessionWatchdogJob?.cancel()
        sessionWatchdogJob = null
        vpnJob?.cancel()
        vpnJob = null
        speedTickerJob?.cancel()
        speedTickerJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        runCatching { TProxyService.TProxyStopService() }
        XrayCore.stopQuietly()
        runCatching { tun?.close() }; tun = null
        VpnState.disconnected()
        updateTileState()
        NexusAppWidgetProvider.updateAllWidgets(this)
        stopForegroundCompat()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID)
        stopSelf()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) net.nexus.app.diag.Diag.event("MEM", "trim level $level")
    }

    override fun onRevoke() {
        net.nexus.app.diag.Diag.event("SVC", "revoked by system")
        // user turned the VPN off from system settings / another VPN took over
        stopVpn()
    }

    override fun onDestroy() {
        stopNetworkWatch()
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            screenReceiverRegistered = false
        }
        sessionWatchdogJob?.cancel()
        sessionWatchdogJob = null
        vpnJob?.cancel()
        vpnJob = null
        speedTickerJob?.cancel()
        speedTickerJob = null
        if (instance === this) instance = null
        runCatching { TProxyService.TProxyStopService() }
        XrayCore.stopQuietly()
        runCatching { tun?.close() }; tun = null
        if (VpnState.status.value != VpnStatus.ERROR) VpnState.disconnected()
        updateTileState()
        stopForegroundCompat()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID)
        scope.cancel()
        super.onDestroy()
    }

    private fun updateTileState() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                android.service.quicksettings.TileService.requestListeningState(
                    this,
                    android.content.ComponentName(this, NexusTileService::class.java)
                )
            }
        }
    }

    // ---------- notification ----------

    private fun stopForegroundCompat() =
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)

    private var lastNotifText: String = ""
    private var lastSpeedText: String = ""

    fun refreshNotification() {
        if (lastNotifText.isNotBlank()) {
            showNotification(lastNotifText)
        }
    }

    private fun showNotification(text: String) {
        lastNotifText = text; lastSpeedText = ""
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
        val activeAlias = Store(this).loadSettings().appIcon.aliasName
        val openIntent = Intent().apply {
            component = android.content.ComponentName(packageName, activeAlias)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val open = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getBroadcast(
            this, 1, Intent(this, VpnActionReceiver::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(net.nexus.app.R.drawable.ic_stat_vpn)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(open)
            .addAction(0, getString(R.string.notif_disconnect), stop)

        val n = builder.build()
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(this, NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
        nm.notify(NOTIF_ID, n)
    }

    private fun startSpeedTicker(serverName: String) {
        speedTickerJob?.cancel()
        speedTickerJob = scope.launch {
            val (baseRx, baseTx) = getTrafficBytes()
            var lastRx = baseRx
            var lastTx = baseTx
            var lastTime = System.currentTimeMillis()

            while (isActive && isConnected) {
                val interval = if (isScreenOn) 3000L else 30_000L
                delay(interval)
                val now = System.currentTimeMillis()
                val (curRx, curTx) = getTrafficBytes()
                val dtSec = ((now - lastTime) / 1000f).coerceAtLeast(0.5f)

                val rxDiff = (curRx - lastRx).coerceAtLeast(0)
                val txDiff = (curTx - lastTx).coerceAtLeast(0)
                val deltaBytes = rxDiff + txDiff
                if (deltaBytes > 0) {
                    net.nexus.app.data.TrafficStatsManager.recordBytes(this@NexusVpnService, deltaBytes)
                }

                val rxSpeedBps = (rxDiff / dtSec).toLong()
                val txSpeedBps = (txDiff / dtSec).toLong()

                val sessionRx = (curRx - baseRx).coerceAtLeast(0)
                val sessionTx = (curTx - baseTx).coerceAtLeast(0)

                lastRx = curRx
                lastTx = curTx
                lastTime = now

                VpnState.updateTraffic(sessionRx, sessionTx, rxSpeedBps, txSpeedBps)

                if (isScreenOn) {
                    val speedText = "↓ ${formatSpeed(rxSpeedBps)}   ↑ ${formatSpeed(txSpeedBps)}"
                    updateLiveNotification(serverName, speedText)
                }
            }
        }
    }

    private fun getTrafficBytes(): Pair<Long, Long> {
        val stats = runCatching { TProxyService.TProxyGetStats() }.getOrNull()
        if (stats != null && stats.size >= 4 && (stats[1] > 0 || stats[3] > 0)) {
            // Native hev-socks5-tunnel stats: [txPackets, txBytes, rxPackets, rxBytes]
            return Pair(stats[3], stats[1])
        }
        val rx = android.net.TrafficStats.getTotalRxBytes()
        val tx = android.net.TrafficStats.getTotalTxBytes()
        val r = if (rx != android.net.TrafficStats.UNSUPPORTED.toLong()) rx
                else android.net.TrafficStats.getUidRxBytes(android.os.Process.myUid()).coerceAtLeast(0)
        val t = if (tx != android.net.TrafficStats.UNSUPPORTED.toLong()) tx
                else android.net.TrafficStats.getUidTxBytes(android.os.Process.myUid()).coerceAtLeast(0)
        return Pair(r, t)
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        return when {
            else -> net.nexus.app.ui.AppLang.speed(bytesPerSec)
        }
    }

    private fun updateLiveNotification(serverName: String, speedText: String) {
        // every 3 s: nothing to redraw while the numbers stand still (idle tunnel)
        if (!isConnected || speedText == lastSpeedText) return
        lastSpeedText = speedText
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val activeAlias = Store(this).loadSettings().appIcon.aliasName
        val openIntent = Intent().apply {
            component = android.content.ComponentName(packageName, activeAlias)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val open = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getBroadcast(
            this, 1, Intent(this, VpnActionReceiver::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val cleanName = net.nexus.app.ui.cleanServerName(serverName)
        // Collapsed: just the app name and speed. The server shows only in the expanded notification.
        val title = getString(R.string.app_name)

        val builder = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(net.nexus.app.R.drawable.ic_stat_vpn)
            .setContentTitle(title)
            .setContentText(speedText)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$cleanName\n$speedText"))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(open)
            .addAction(0, getString(R.string.notif_disconnect), stop)

        nm.notify(NOTIF_ID, builder.build())
    }


    companion object {
        const val ACTION_START = "net.nexus.app.START"
        const val ACTION_STOP = "net.nexus.app.STOP"
        const val EXTRA_SERVER_ID = "server_id"
        private const val CHANNEL = "vpn_status"
        private const val NOTIF_ID = 1

        /** Session-check ticks are 15 s apart: 120 ticks = 30 min between background server syncs. */
        private const val SESSION_CHECK_MS = 60_000L
        private const val BACKGROUND_SYNC_TICKS = 30 // x 60 s = every 30 min

        private const val TUN_IPV4 = "198.18.0.1"
        private const val TUN_IPV6 = "fdfe:dcba:9876::1"

        @Volatile
        var instance: NexusVpnService? = null

        fun start(context: Context, serverId: String) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, NexusVpnService::class.java)
                    .setAction(ACTION_START)
                    .putExtra(EXTRA_SERVER_ID, serverId)
            )
        }

        fun stop(context: Context) {
            val s = instance
            if (s != null) {
                s.stopVpn()
            } else {
                runCatching {
                    context.startService(Intent(context, NexusVpnService::class.java).setAction(ACTION_STOP))
                }
            }
        }
    }
}
