package net.nexus.app

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.graphics.graphicsLayer
import android.Manifest
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import net.nexus.app.ui.glassSource
import net.nexus.app.ui.*
import net.nexus.app.vpn.NexusVpnService
import net.nexus.app.vpn.VpnState
import net.nexus.app.vpn.VpnStatus

class MainActivity : AppCompatActivity() {
    private val vm: MainViewModel by viewModels()
    /** Bumped by a widget's power button when the VPN permission is still missing. */
    private var widgetConnect by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // a recreated activity (rotation, colour change) gets its old intent again: handle it once
        if (savedInstanceState == null) handleDeepLink(intent)
        Memes.init(this)
        net.nexus.app.ui.Perf.init(this)
        enableEdgeToEdge()
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            StarPrefs.level = settings.starLevel
            StarPrefs.shooting = settings.shootingLevel
            NexusTheme(
                fontScale = settings.fontScale,
                appTheme = settings.appTheme,
                appFont = settings.appFont,
                designStyle = settings.designStyle,
                customAccent = settings.customAccent,
                customBg = settings.customBg,
                amoled = settings.amoledMode,
                lightMode = settings.lightMode,
                showStars = settings.showStars,
                bgShapes = settings.bgShapes,
                fluentBloom = settings.fluentBloom,
                bgPhotoVer = settings.bgPhotoVer,
                bgPhotoBlur = settings.bgPhotoBlur,
                bgPhotoDim = settings.bgPhotoDim,
            ) {
                val ctx = LocalContext.current
                var tab by rememberSaveable { mutableStateOf(Tab.CONNECT) }
                // bumped when the settings tab is tapped while already open: back to the settings root
                var settingsHome by rememberSaveable { mutableStateOf(0) }
                val status by VpnState.status.collectAsStateWithLifecycle()
                val vpnError by VpnState.error.collectAsStateWithLifecycle()
                val updateState by vm.updateState.collectAsStateWithLifecycle()
                val tgAuthState by vm.telegramAuthState.collectAsStateWithLifecycle()
                val tgUser by vm.telegramUser.collectAsStateWithLifecycle()
                val cats = remember(tgUser?.telegramId, tgUser?.appToken) {
                    tgUser?.let { CatPreferences(ctx, it) }
                }
                // market settings from the server: new skins, prices and odds without an update
                LaunchedEffect(Unit) { runCatching { net.nexus.app.ui.CatCatalog.refresh(ctx) } }

                fun startVpn() {
                    val id = settings.selectedServerId ?: net.nexus.app.data.Store.AUTO_SERVER_ID
                    NexusVpnService.start(ctx, id)
                }

                val vpnPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                    if (it.resultCode == RESULT_OK) startVpn()
                    else Toast.makeText(ctx, ctx.getString(R.string.vpn_permission_denied), Toast.LENGTH_SHORT).show()
                }
                val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    if (NexusVpnService.instance?.isConnected == true) {
                        VpnState.connected()
                    } else if (NexusVpnService.instance == null && status == VpnStatus.CONNECTED) {
                        VpnState.disconnected()
                    }
                }
                DisposableEffect(Unit) {
                    val filter = android.content.IntentFilter("net.nexus.app.ACTION_SESSION_REVOKED")
                    val receiver = object : android.content.BroadcastReceiver() {
                        override fun onReceive(context: android.content.Context?, intent: Intent?) {
                            vm.revokeSession(getString(R.string.device_unlinked))
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                    } else {
                        ctx.registerReceiver(receiver, filter)
                    }
                    onDispose {
                        runCatching { ctx.unregisterReceiver(receiver) }
                    }
                }
                LaunchedEffect(Unit) {
                    vm.events.collect { Toast.makeText(ctx, ctx.getString(it.id, *it.args.toTypedArray()), Toast.LENGTH_SHORT).show() }
                }
                LaunchedEffect(vpnError) {
                    vpnError?.let { Toast.makeText(ctx, "${ctx.getString(R.string.status_error)}: $it", Toast.LENGTH_LONG).show() }
                }

                fun toggleVpn() {
                    HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TOGGLE)
                    when (status) {
                        VpnStatus.CONNECTED, VpnStatus.CONNECTING -> NexusVpnService.stop(ctx)
                        else -> {
                            val prepare = VpnService.prepare(ctx)
                            if (prepare != null) vpnPermission.launch(prepare) else startVpn()
                        }
                    }
                }

                // Widget power button without VPN permission: ask for it here and connect (once per tap).
                // same lifetime as widgetConnect (this activity instance), so the counters never drift
                var widgetConnectDone by remember { mutableStateOf(0) }
                LaunchedEffect(widgetConnect, tgUser != null) {
                    if (widgetConnect > widgetConnectDone && tgUser != null) {
                        widgetConnectDone = widgetConnect
                        if (status == VpnStatus.DISCONNECTED || status == VpnStatus.ERROR) toggleVpn()
                    }
                }

                // Auto-connect when the APP starts (5.0; it used to be on phone boot). Once per process,
                // only signed in, only if the VPN permission is already granted (no dialog on launch).
                val signedIn = tgUser != null
                LaunchedEffect(signedIn) {
                    if (!signedIn || AutoConnect.done) return@LaunchedEffect
                    AutoConnect.done = true
                    if (settings.autoConnectOnBoot && status == VpnStatus.DISCONNECTED && VpnService.prepare(ctx) == null) startVpn()
                }

                LaunchedEffect(status) {
                    when (status) {
                        VpnStatus.CONNECTED -> HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.SUCCESS)
                        VpnStatus.ERROR -> HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.ERROR)
                        else -> {}
                    }
                }

                // System swipe back gesture handlers:
                // 1. If on SERVERS or SETTINGS, back swipe returns to CONNECT
                BackHandler(enabled = tab != Tab.CONNECT) {
                    tab = Tab.CONNECT
                }

                // 2. If on CONNECT, minimize to background smoothly with moveTaskToBack(true) instead of crashing/killing the app
                BackHandler(enabled = tab == Tab.CONNECT) {
                    (ctx as? android.app.Activity)?.moveTaskToBack(true)
                }

                // After a crash, ANR or memory kill: offer to send the report (once per incident)
                var crashReport by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    crashReport = withContext(kotlinx.coroutines.Dispatchers.IO) { net.nexus.app.diag.Diag.hasUnseenProblem(ctx) }
                }

                // Compact home has the server list built in: no Servers tab in the bottom bar
                val compactHome = settings.buttonSize == net.nexus.app.data.ButtonSize.COMPACT
                LaunchedEffect(compactHome) {
                    navTabsState.value = if (compactHome) listOf(Tab.CONNECT, Tab.SETTINGS) else listOf(Tab.CONNECT, Tab.SERVERS, Tab.SETTINGS)
                }

                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val wide = maxWidth >= WideLayoutMinWidth
                    LaunchedEffect(wide, compactHome, tab) { if (!wide && compactHome && tab == Tab.SERVERS) tab = Tab.CONNECT }
                    // landscape phone: a short window, the servers pane drops its big title
                    val shortWindow = maxHeight < 560.dp
                    if (tgUser == null) {
                        OnboardingScreen(vm = vm)
                    } else if (wide) {
                        // Tablet, foldable, phone on its side, Quest window: rail + button and servers side by side
                        CompositionLocalProvider(LocalWideLayout provides true) {
                            Row(Modifier.fillMaxSize().displayCutoutPadding()) {
                                WideNavRail(
                                    homeSelected = tab != Tab.SETTINGS,
                                    onHome = { HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TICK); tab = Tab.CONNECT },
                                    onSettings = {
                                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TICK)
                                        if (tab == Tab.SETTINGS) settingsHome++
                                        tab = Tab.SETTINGS
                                    },
                                )
                                Crossfade(targetState = tab == Tab.SETTINGS, label = "wideTab", modifier = Modifier.weight(1f).fillMaxHeight()) { onSettings ->
                                    if (onSettings) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                            Box(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                                                CompositionLocalProvider(LocalCats provides cats) {
                                                    SettingsScreen(vm, homeSignal = settingsHome)
                                                }
                                            }
                                        }
                                    } else {
                                        Row(Modifier.fillMaxSize().glassSource(zIndex = 1f).liquidSceneSource()) {
                                            Box(Modifier.weight(0.9f).fillMaxHeight()) {
                                                Crumbleable("home") { ConnectScreen(vm, onToggle = ::toggleVpn, onAddServers = { }) }
                                            }
                                            Box(Modifier.weight(1.1f).fillMaxHeight().navigationBarsPadding()) {
                                                Crumbleable("servers") {
                                                    ServersScreen(
                                                        vm,
                                                        header = if (shortWindow) ServersHeader.NONE else ServersHeader.TITLE,
                                                        bottomPad = 16.dp,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                val forward = targetState.ordinal > initialState.ordinal
                                val springSpec = spring<androidx.compose.ui.unit.IntOffset>(
                                    stiffness = Spring.StiffnessMediumLow,
                                    dampingRatio = Spring.DampingRatioNoBouncy
                                )
                                if (forward) {
                                    (slideInHorizontally(
                                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                                        initialOffsetX = { width -> (width * 0.3f).toInt() }
                                    ) + fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing)))
                                        .togetherWith(
                                            slideOutHorizontally(
                                                animationSpec = tween(250, easing = FastOutSlowInEasing),
                                                targetOffsetX = { width -> -(width * 0.3f).toInt() }
                                            ) + fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing))
                                        )
                                } else {
                                    (slideInHorizontally(
                                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                                        initialOffsetX = { width -> -(width * 0.3f).toInt() }
                                    ) + fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing)))
                                        .togetherWith(
                                            slideOutHorizontally(
                                                animationSpec = tween(250, easing = FastOutSlowInEasing),
                                                targetOffsetX = { width -> (width * 0.3f).toInt() }
                                            ) + fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing))
                                        )
                                }.using(SizeTransform(clip = false))
                            },
                            label = "tabTransition",
                            modifier = Modifier.fillMaxSize().glassSource(zIndex = 1f).liquidSceneSource()

                        ) { currentTab ->
                            when (currentTab) {
                                Tab.CONNECT -> Crumbleable("home") { ConnectScreen(vm, onToggle = ::toggleVpn, onAddServers = { tab = Tab.SERVERS }) }
                                Tab.SERVERS -> Crumbleable("servers") { ServersScreen(vm) }
                                Tab.SETTINGS -> CompositionLocalProvider(LocalCats provides cats) {
                                    SettingsScreen(vm, homeSignal = settingsHome)
                                }
                            }
                        }
                        FloatingNavBar(
                            selected = tab, onSelect = { if (it == Tab.SETTINGS && tab == Tab.SETTINGS) settingsHome++; tab = it },
                            modifier = Modifier.align(Alignment.BottomCenter),
                            onSlideTick = { HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TICK) },
                            compact = settings.navCompact,
                        )
                    }
                    if (tgUser != null) {
                        if (Memes.cats && cats != null && !cats.shopVisible) {
                            CatRabbitsOverlay(settings.hapticIntensity, cats.pack)
                        }
                        LagsOverlay(onCloseApp = { finish() })
                    }
                    UpdateDialog(state = updateState, vm = vm, onConnect = ::toggleVpn)
                    if (crashReport) BugReportDialog(user = tgUser, afterCrash = true, onDismiss = { crashReport = false })
                    TelegramAuthDialog(state = tgAuthState, vm = vm)
                }
            }
        }
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean =
        StarTouch.feed(ev).let { false } || TouchLag.intercept(ev) { super.dispatchTouchEvent(it) } || super.dispatchTouchEvent(ev)

    override fun onResume() {
        net.nexus.app.ui.MotionPrefs.refresh(this)
        super.onResume()
        vm.reloadSelection() // a widget may have switched the server while the app was in the background
        vm.checkActiveTelegramAuthNow()
        vm.silentUpdateSubscriptions()
        vm.checkAndSyncOnResume()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_WIDGET_CONNECT, false) == true) {
            intent.removeExtra(EXTRA_WIDGET_CONNECT)
            widgetConnect++
        }
        // Tap on the "update is out" notification: check now, the Available state opens the dialog
        if (intent?.getBooleanExtra(net.nexus.app.update.UpdateCheckJob.EXTRA_OPEN_UPDATE, false) == true) {
            intent.removeExtra(net.nexus.app.update.UpdateCheckJob.EXTRA_OPEN_UPDATE)
            vm.checkForUpdates(manual = false)
        }
        val uri = intent?.data ?: return
        if (uri.scheme.equals("nexus", ignoreCase = true)) {
            // Direct auth payload from Telegram bot or web login
            val userBase64 = uri.getQueryParameter("user")
                ?: uri.getQueryParameter("tg_auth")
            val sessionParam = uri.getQueryParameter("session")

            // Any page or app can fire nexus://auth, so it only finishes a login this app started
            vm.handleAuthDeepLink(userBase64, sessionParam)
            // No server/subscription import from deep links: any web page can fire nexus://,
            // so a silent import would let a third party route the user's traffic through its server.
        }
    }

    companion object {
        const val EXTRA_WIDGET_CONNECT = "net.nexus.app.extra.WIDGET_CONNECT"
    }
}

/** Process-wide: the launch auto-connect runs once, not again on activity recreation. */
private object AutoConnect { var done = false }
