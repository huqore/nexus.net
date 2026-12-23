package net.nexus.app.ui

import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import net.nexus.app.data.Store
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.layout.layout
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.addOutline
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.roundToInt
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import net.nexus.app.auth.SubscriptionNotifier
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.nexus.app.MainViewModel
import net.nexus.app.R
import net.nexus.app.data.Provider
import net.nexus.app.data.Server
import net.nexus.app.data.AppTheme
import net.nexus.app.vpn.VpnState
import net.nexus.app.vpn.VpnStatus

/** Home screen: logo, power button, status, server card, speed + ping tiles. */
@Composable
fun ConnectScreen(vm: MainViewModel, onToggle: () -> Unit, onAddServers: () -> Unit, serversOpen: Boolean = false, onServersOpen: (Boolean) -> Unit = {}) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    // "Small" button = the compact home (server list + connect bar). The wide layout already shows
    // the servers next to the button, so it keeps the button there.
    // The NEXUS style has its own compact home, the planet (below).
    val globe = globeHome(settings) && !LocalWideLayout.current
    if (settings.buttonSize == net.nexus.app.data.ButtonSize.COMPACT && !LocalWideLayout.current && !globe) {
        CompactHome(vm, onToggle)
        return
    }
    val providers by vm.providers.collectAsStateWithLifecycle()
    val status by VpnState.status.collectAsStateWithLifecycle()
    val activeId by VpnState.serverId.collectAsStateWithLifecycle()
    val speed by vm.speedMbps.collectAsStateWithLifecycle()
    val speedTesting by vm.speedTesting.collectAsStateWithLifecycle()
    val pinging by vm.pinging.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]

    val ctx = LocalContext.current
    val isAuto = settings.selectedServerId == Store.AUTO_SERVER_ID
    val allServers = remember(providers) { providers.flatMap { it.servers } }
    val selected = remember(allServers, isAuto, activeId, settings.selectedServerId) {
        if (isAuto) {
            allServers.firstOrNull { it.id == activeId } ?: Store(ctx).peekAutoServer(allServers)
        } else {
            allServers.firstOrNull { it.id == settings.selectedServerId }
        }
    }
    val connected = status == VpnStatus.CONNECTED
    val connecting = status == VpnStatus.CONNECTING

    val connectedAt by VpnState.connectedAt.collectAsStateWithLifecycle()

    var sessionDurationMs by remember { mutableStateOf(0L) }
    LaunchedEffect(connected, connectedAt) {
        if (connected && connectedAt > 0) {
            while (isActive) {
                sessionDurationMs = (System.currentTimeMillis() - connectedAt).coerceAtLeast(0L)
                delay(1000)
            }
        } else {
            sessionDurationMs = 0L
        }
    }

    val durationText = fmtDuration(sessionDurationMs)


    val tgUser by vm.telegramUser.collectAsStateWithLifecycle()
    val daysLeft: Long? = if (!tgUser?.expireAt.isNullOrBlank()) {
        SubscriptionNotifier.getDaysLeft(tgUser!!.expireAt)
    } else null
    var dismissedNotification by rememberSaveable { mutableStateOf(false) }
    var showInAppNotification by remember { mutableStateOf(false) }

    val isHuqore = tgUser?.cleanUsername?.removePrefix("nexus_")?.equals("huqore", ignoreCase = true) == true
    val showExpiryWarning = tgUser != null && !isHuqore && daysLeft != null && daysLeft <= 3

    LaunchedEffect(showExpiryWarning) {
        if (showExpiryWarning && !dismissedNotification) {
            delay(450)
            showInAppNotification = true
        }
    }

    val mbpsUnit = stringResource(R.string.unit_mbps)
    val msUnit = stringResource(R.string.unit_ms)
    val tapText = stringResource(R.string.tap_to_test)
    val speedValue = speed?.let { String.format(locale, if (it < 10) "%.1f %s" else "%.0f %s", it, mbpsUnit) }
        ?: if (connected) tapText else "—"
    val pingMs = selected?.pingMs ?: -1
    val pingValue = if (pingMs > 0) "$pingMs $msUnit" else "—"

    val glowAlphaTarget = when {
        connected -> 0.35f
        connecting -> 0.22f
        else -> 0.12f
    }
    val glowAlpha by animateFloatAsState(glowAlphaTarget, tween(600, easing = FastOutSlowInEasing), label = "glowAlpha")
    // The full-screen glow fades in only after the tab has slid in: drawn at full strength during the
    // tab transition it washed over the other screen like a film.
    val glowIn = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { delay(60); glowIn.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) }
    val glowColor by animateColorAsState(
        when (status) {
            VpnStatus.CONNECTED -> NX.accent
            VpnStatus.CONNECTING -> NX.yellow
            VpnStatus.ERROR -> NX.red
            VpnStatus.DISCONNECTED -> NX.accent
        },
        tween(500),
        label = "glowColor"
    )

    // NEXUS style: its own layout (NexusHome.kt); the secret RGB theme keeps its classic button
    if (NX.nexus && settings.appTheme != AppTheme.SECRET_RGB) {
        val tap = { HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK) }
        Box(Modifier.fillMaxSize()) {
            // on the planet they fall in front of it
            if (!globe) HomeParticles(settings)
            if (globe) {
                val fresh by vm.freshPings.collectAsStateWithLifecycle()
                val pingWait by vm.isPingCooldownActive.collectAsStateWithLifecycle()
                val rx by VpnState.rxSpeedBps.collectAsStateWithLifecycle()
                val scan by VpnState.scan.collectAsStateWithLifecycle()
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                // the list opens with pings in it: the first time they are measured without asking
                LaunchedEffect(serversOpen, status) {
                    if (serversOpen && status != VpnStatus.CONNECTING && vm.freshPings.value.size < 2 && vm.pinging.value.isEmpty()) vm.pingServers(allServers)
                }
                // the result of a test stays for a while, then the live speed comes back
                var tested by remember { mutableStateOf(false) }
                LaunchedEffect(speedTesting) { if (speedTesting) tested = true else if (tested) { delay(15_000); tested = false } }
                val best = remember(allServers) { Store(ctx).peekAutoServer(allServers) }
                NexusGlobeHome(
                    GlobeHomeState(
                        status, durationText, allServers, selected, isAuto, best, pinging, fresh, pingWait,
                        down = speed?.takeIf { tested } ?: (rx * 8 / 1e6), speedTesting = speedTesting,
                        pressEffect = settings.pressEffect, navCompact = settings.navCompact, scan = scan,
                    ),
                    GlobeHomeActions(
                        onToggle = { HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TOGGLE); onToggle() },
                        onOpenServers = { if (it) tap(); onServersOpen(it) }, 
                        // one after the other: a running download would spoil the ping
                        onMeasure = {
                            tap(); vm.checkSelected()
                            if (connected) scope.launch {
                                delay(150)
                                kotlinx.coroutines.withTimeoutOrNull(4_000) { vm.pinging.first { selected?.id !in it } }
                                vm.runSpeedTest()
                            }
                        },
                        onPingAll = { tap(); vm.pingServers(allServers) },
                        onSelect = vm::select, onPingOne = vm::pingOne, onTick = { tap() },
                        onHold = { HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TOGGLE) },
                    ),
                    serversOpen,
                    particles = { HomeParticles(settings) },
                )
            } else NexusHome(
                status = status, duration = durationText, selected = selected, isAuto = isAuto,
                pingMs = pingMs, pinging = selected != null && selected.id in pinging,
                speed = speed?.let { String.format(locale, if (it < 10) "%.1f %s" else "%.0f %s", it, mbpsUnit) }, speedTesting = speedTesting,
                pressEffect = settings.pressEffect, navCompact = settings.navCompact,
                onToggle = { HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TOGGLE); onToggle() },
                onServer = { tap(); onAddServers() }, onPing = { tap(); vm.checkSelected() }, onSpeed = { tap(); vm.runSpeedTest() },
            )
            ExpiryNotice(showExpiryWarning && showInAppNotification && !dismissedNotification, daysLeft ?: 0L, Modifier.align(Alignment.TopCenter)) { dismissedNotification = true }
        }
        return
    }

    val rootPos = remember { floatArrayOf(0f, 0f) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { val p = it.positionInRoot(); rootPos[0] = p.x; rootPos[1] = p.y }) {
        // dynamic animated ambient glow behind the button
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * 0.34f)
            val r = size.width * 0.95f
            drawCircle(
                Brush.radialGradient(
                    listOf(glowColor.copy(alpha = glowAlpha * glowIn.value), Color.Transparent),
                    center = c, radius = r,
                ),
                radius = r, center = c,
            )
        }

        // Liquid Glass drop: drawn ABOVE the whole screen (a slot holds its place in the column) and
        // refracts the recorded column, so the status text and timer bend under it when it stretches.
        val dropOnTop = NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS && LiquidBackdrop.supported &&
            settings.appTheme != AppTheme.SECRET_RGB
        var slotPos by remember { mutableStateOf(Offset.Zero) }
        // Wide layout (tablet, phone on its side, Quest window): servers sit in the next pane. On a short
        // window (landscape phone) only the button and status are left here and the button shrinks.
        val wide = LocalWideLayout.current
        val windowH = LocalConfiguration.current.screenHeightDp
        val shortWindow = wide && windowH < 560
        val buttonSize = if (shortWindow) (windowH * 0.5f).coerceIn(140f, 220f).dp else 252.dp
        val dropButtonSize = buttonSize * (240f / 252f)
        // Off, the button rests a little smaller; turning on it grows to full size (every style)
        val onScale by animateFloatAsState(
            if (connected || connecting) 1f else 0.9f,
            spring(dampingRatio = 0.6f, stiffness = 300f), label = "btnOnScale",
        )
        // what falls is recorded with the screen: the glass drop bends it as it passes underneath
        Box(Modifier.fillMaxSize().then(if (dropOnTop) Modifier.liquidHomeSource() else Modifier)) {
        HomeParticles(settings)
        Column(
            Modifier.fillMaxSize()
                .statusBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Adaptive: shorter phones get a smaller power button so nothing slides under the bottom bar.
            // Same grid in every style (owner's rule): only materials/colours differ.
            // Same grid with either bar (owner): the compact bar only trims the bottom gap a little
            Spacer(Modifier.height(if (shortWindow) 8.dp else 32.dp))
            if (!shortWindow) Box(Modifier.crumbly()) { Header() }
            Spacer(Modifier.weight(1f))
            if (dropOnTop) Box(Modifier.size(buttonSize).onGloballyPositioned { c ->
                val p = c.positionInRoot(); slotPos = Offset(p.x - rootPos[0], p.y - rootPos[1])
            }) else Box(Modifier.crumbly().graphicsLayer { scaleX = onScale; scaleY = onScale }) { PowerButton(
                status = status, isSecretRgb = settings.appTheme == AppTheme.SECRET_RGB, buttonSize = buttonSize,
                m3Shape = ButtonShapes.pickable(settings.m3ButtonShape), glassShape = settings.glassButtonShape, pressEffect = settings.pressEffect,
            ) {
                HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TOGGLE)
                onToggle()
            } }
            // Liquid Glass shows the status inside the server tile (owner picked C2), no capsule here
            if (NX.style != net.nexus.app.data.DesignStyle.LIQUID_GLASS) {
                Spacer(Modifier.height(20.dp))
                Box(Modifier.crumbly()) { StatusCapsule(status, if (connected) durationText else null) }
            }
            Spacer(Modifier.weight(1f))
            // the server card and tiles reach further to the sides than the rest of the column
            if (!shortWindow) Column(Modifier.fillMaxWidth().padding(horizontal = 0.dp).layout { m, c ->
                val extra = 10.dp.roundToPx()
                val p = m.measure(c.copy(minWidth = c.maxWidth + extra * 2, maxWidth = c.maxWidth + extra * 2))
                layout(c.maxWidth, p.height) { p.place(-extra, 0) }
            }) {
            if (NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS) {
                // Liquid Glass: one glass platter like an iOS widget (server on top, two stats below)
                Box(Modifier.crumbly()) {
                    GlassHomePlatter(
                        selected, isAuto, connected, status, durationText,
                        speedValue = speedValue, speedTesting = speedTesting,
                        pingValue = pingValue, pinging = selected != null && selected.id in pinging,
                        onServer = {
                            HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                            onAddServers()
                        },
                        onSpeed = {
                            HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                            vm.runSpeedTest()
                        },
                        onPing = {
                            HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                            vm.checkSelected()
                        },
                    )
                }
            } else {
            Box(Modifier.crumbly()) { ServerCard(selected, isAuto, connected) {
                HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                onAddServers()
            } }
            // M3: server card and the two tiles read as one segmented group (big outer, small inner corners)
            val m3Group = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
            Spacer(Modifier.height(if (m3Group) 4.dp else 14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (m3Group) 4.dp else 14.dp)) {
                InfoTile(
                    Modifier.weight(1f).crumbly(), Icons.Filled.BarChart, stringResource(R.string.speed_label),
                    speedValue, speedTesting, m3Corners = M3Corners(8f, 8f, 28f, 8f), onClick = {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.runSpeedTest()
                    },
                )
                InfoTile(
                    Modifier.weight(1f).crumbly(), Icons.Filled.AccessTime, stringResource(R.string.ping_label),
                    pingValue, selected != null && selected.id in pinging, m3Corners = M3Corners(8f, 8f, 8f, 28f), onClick = {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.checkSelected()
                    },
                )
            }
            }
            }

            // Room for the bottom bar. Floating docks (Material You / Liquid Glass) sit higher than
            // Fluent's edge bar, so they need extra clearance to keep a clean gap above them.
            val fluentBar = NX.style == net.nexus.app.data.DesignStyle.FLUENT
            if (wide) Spacer(Modifier.navigationBarsPadding().height(if (shortWindow) 12.dp else 24.dp))
            else Spacer(Modifier.height(if (settings.navCompact) (if (fluentBar) 104.dp else 126.dp) else if (fluentBar) 112.dp else 134.dp))
        }
        }

        if (dropOnTop) Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(slotPos.x.toInt(), slotPos.y.toInt()) }.crumbly()
                .graphicsLayer { scaleX = onScale; scaleY = onScale }
        ) {
            val fxClick = {
                HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TOGGLE)
                onToggle()
            }
            val tint by animateColorAsState(
                when (status) {
                    VpnStatus.CONNECTED -> Color.White
                    VpnStatus.CONNECTING -> NX.yellow
                    VpnStatus.ERROR -> NX.red
                    VpnStatus.DISCONNECTED -> NX.muted2
                }, tween(350), label = "dropIconTint",
            )
            LiquidDropButton(
                status = status, buttonSize = dropButtonSize, iconTint = tint, pressEffect = settings.pressEffect,
                kind = DropKind.fromId(settings.glassButtonShape), source = LiquidBackdrop.home, onClick = fxClick,
            )
        }

        ExpiryNotice(showExpiryWarning && showInAppNotification && !dismissedNotification, daysLeft ?: 0L, Modifier.align(Alignment.TopCenter)) { dismissedNotification = true }
    }
}

/** Falling particles of the seasonal and custom themes, behind everything on the home screen. */
@Composable
private fun HomeParticles(settings: net.nexus.app.data.Settings) {
    when (val theme = settings.appTheme) {
        AppTheme.SECRET_RGB -> SecretBunnyCatOverlay()
        AppTheme.CUSTOM -> FallingParticles(settings.customParticles, settings.customParticleColor.takeIf { it != 0 }?.let { Color(it) })
        else -> FallingParticles(theme.particles)
    }
}

/** "The subscription is about to run out", sliding in from the top. */
@Composable
private fun ExpiryNotice(visible: Boolean, daysLeft: Long, modifier: Modifier, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { -it - 60 },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + fadeIn(tween(300)),
        exit = slideOutVertically(
            targetOffsetY = { -it - 60 },
            animationSpec = tween(220, easing = FastOutSlowInEasing)
        ) + fadeOut(tween(180)),
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        InAppSubscriptionNotification(
            daysLeft = daysLeft,
            onRenew = {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/NEXUSnet_robot")).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    ctx.startActivity(intent)
                }
            },
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun Header() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (Memes.slop) {
            // meme slop design: badge, gradient wordmark, marketing tagline with a rocket
            SlopBadge()
            Text("NEXUS.net", fontSize = 44.sp, fontWeight = FontWeight.Black, color = Color.Unspecified, style = slopHeadline())
            Spacer(Modifier.height(4.dp))
            Text(
                AppLang.t("Свобода интернета нового поколения 🚀", "Next-gen internet freedom 🚀"),
                fontSize = 15.sp, fontWeight = FontWeight.Medium, color = NX.muted2,
            )
            return@Column
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text("NEXUS", fontSize = 44.sp, fontWeight = FontWeight.Black, color = NX.text)
            Text(".net", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = NX.accentLight)
        }
        Spacer(Modifier.height(4.dp))
        Text("VPN", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = NX.muted, letterSpacing = 10.sp)
    }
}

@Composable
internal fun PowerButton(
    status: VpnStatus,
    isSecretRgb: Boolean = false,
    buttonSize: androidx.compose.ui.unit.Dp = 240.dp,
    m3Shape: String = "cookie12",
    glassShape: String = ButtonShapes.DROP,
    pressEffect: Boolean = true,
    onClick: () -> Unit,
) {
    val fx = remember { PressFxTrigger() }
    val userClick = onClick
    @Suppress("NAME_SHADOWING")
    // The effect celebrates turning ON only; switching off is just switching off (owner)
    val turningOn = status == VpnStatus.DISCONNECTED || status == VpnStatus.ERROR
    val onClick: () -> Unit = { if (pressEffect && turningOn) fx.fire(); userClick() }
    val connected = status == VpnStatus.CONNECTED
    val connecting = status == VpnStatus.CONNECTING
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "powerButtonPress"
    )

    // Infinite animations only while they are visible (connected/connecting). When the VPN is
    // off the button is static, so the screen is not redrawn 60 times a second for nothing.
    val anim = rememberPowerButtonAnim(active = connected || connecting)
    val angle by anim.angle
    val breathePulse by anim.breathe
    val wave1 by anim.wave1
    val wave2 by anim.wave2
    val rippleProgress by anim.ripple

    val targetRingAlpha = when {
        connected -> 1f
        connecting -> 0.85f
        else -> 0.35f
    }
    val ringAlpha by animateFloatAsState(targetRingAlpha, tween(400), label = "ringAlpha")

    val ringColor by animateColorAsState(
        when (status) {
            VpnStatus.CONNECTED -> NX.accent
            VpnStatus.CONNECTING -> NX.yellow
            VpnStatus.ERROR -> NX.red
            VpnStatus.DISCONNECTED -> NX.accent
        },
        tween(400),
        label = "ringColor"
    )

    val expressive = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
    val iconTint by animateColorAsState(
        when (status) {
            VpnStatus.CONNECTED -> if (expressive) NX.md3.onPrimary else if (NX.style == net.nexus.app.data.DesignStyle.FLUENT && NX.btnGradTop.luminance() > .5f) NX.text else Color.White
            VpnStatus.CONNECTING -> NX.yellow
            VpnStatus.ERROR -> NX.red
            VpnStatus.DISCONNECTED -> if (expressive) NX.md3.onSecondaryContainer else NX.muted2
        },
        tween(350),
        label = "iconTint"
    )

    val iconScale by animateFloatAsState(
        if (connected) 1.06f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "iconScale"
    )

    // Liquid Glass on Android 13+: the button is a drop of liquid glass (LiquidDropButton.kt);
    // without the shader (older Android) a round glass button stands in for it
    if (NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS && !isSecretRgb) {
        if (LiquidBackdrop.supported) LiquidDropButton(
            status = status, buttonSize = buttonSize, iconTint = iconTint, pressEffect = pressEffect,
            kind = DropKind.fromId(glassShape), onClick = userClick,
        ) else GlassPowerButton(status, buttonSize, iconTint, fx, interactionSource, angle, onClick)
        return
    }

    Box(
        Modifier
            .size(buttonSize)
            .liquidJelly()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Liquid Glass on Android 13+: the button face is a thick refracting lens instead of a gradient disc
        val glassFace = NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS && LiquidBackdrop.supported && !isSecretRgb
        if (glassFace) {
            Box(Modifier.size(buttonSize - (22.dp + 7.dp * 1.3f) * 2 + 2.dp).liquidGlass(CircleShape, GlassSpec.Lens))
        }
        val prism by animateFloatAsState(prismShare(status), tween(900), label = "btnPrism")
        val expressiveShape = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3 && !isSecretRgb
        if (expressiveShape) {
            PressFxLayer(fx, PressFxKind.SHAPE_BURST, listOf(NX.md3.primary, NX.md3.tertiary, NX.md3.primaryContainer, NX.md3.secondaryContainer))
        } else {
            PressFxLayer(fx, PressFxKind.RING, listOf(NX.accent))
        }
        if (expressiveShape) ExpressivePowerShape(connected, connecting, angle, breathePulse, ButtonShapes.pickable(m3Shape)) else
        Canvas(Modifier.fillMaxSize()) {
            val outer = size.minDimension / 2
            val stroke = 7.dp.toPx()
            val r = outer - 22.dp.toPx()

            // Outer soft breathing glow and smooth expanding waves in active theme color
            if (connected) {
                drawCircle(
                    Brush.radialGradient(
                        listOf(NX.accent.copy(alpha = 0.40f * breathePulse), Color.Transparent),
                        radius = outer * 1.18f
                    ),
                    radius = outer * 1.18f,
                )

                // Soft wave 1 - expanding ripple in theme accent
                val rWave1 = r + (outer - r + 16.dp.toPx()) * wave1
                val alphaWave1 = (0.38f * (1f - wave1)).coerceIn(0f, 1f)
                drawCircle(
                    color = NX.accent.copy(alpha = alphaWave1),
                    radius = rWave1,
                    style = Stroke(3.5.dp.toPx()),
                )

                // Soft wave 2 - staggered second ripple in theme accentLight
                val rWave2 = r + (outer - r + 16.dp.toPx()) * wave2
                val alphaWave2 = (0.30f * (1f - wave2)).coerceIn(0f, 1f)
                drawCircle(
                    color = NX.accentLight.copy(alpha = alphaWave2),
                    radius = rWave2,
                    style = Stroke(2.5.dp.toPx()),
                )
            }

            // Radar ripple ring when connecting
            if (connecting) {
                val rippleR = r + (outer - r) * rippleProgress
                val rippleAlpha = ((1f - rippleProgress) * 0.45f).coerceIn(0f, 1f)
                drawCircle(
                    color = NX.yellow.copy(alpha = rippleAlpha),
                    radius = rippleR,
                    style = Stroke(3.dp.toPx()),
                )
            }

            // soft halo + crisp ring in active theme color
            val haloAlpha = if (connected) 0.30f * breathePulse else 0.18f * ringAlpha
            val ringBrush = if (prism > .01f) Brush.sweepGradient(rainbowAround(ringColor, prism, NX.isLightTheme)) else androidx.compose.ui.graphics.SolidColor(ringColor)
            drawCircle(ringBrush, radius = r, alpha = haloAlpha, style = Stroke(stroke * 2.8f))
            drawCircle(ringBrush, radius = r, alpha = ringAlpha, style = Stroke(stroke))

            if (connecting) {
                rotate(angle) {
                    drawArc(
                        color = NX.accentLight, startAngle = 0f, sweepAngle = 100f, useCenter = false,
                        topLeft = Offset(center.x - r, center.y - r), size = Size(r * 2, r * 2),
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
            if (!glassFace) {
                drawCircle(
                    Brush.verticalGradient(listOf(NX.btnGradTop, NX.btnGradBottom)),
                    radius = r - stroke * 1.3f,
                )
            } else {
                // Glass button sheen: a soft highlight across the top of the lens (iOS glass buttons)
                val faceR = r - stroke * 1.3f
                drawCircle(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (NX.isLightTheme) 0.55f else 0.20f),
                        0.42f to Color.White.copy(alpha = 0f),
                        startY = center.y - faceR, endY = center.y + faceR,
                    ),
                    radius = faceR * 0.94f,
                )
            }
            if (connected) {
                // Soft inner glow inside button in theme accent
                drawCircle(
                    Brush.radialGradient(
                        listOf(NX.accent.copy(alpha = 0.20f * breathePulse), Color.Transparent),
                        radius = (r - stroke * 1.3f) * 0.95f
                    ),
                    radius = (r - stroke * 1.3f) * 0.95f,
                )
            }
        }
        if (isSecretRgb) {
            Image(
                painter = painterResource(R.drawable.img_cat_power),
                contentDescription = "Secret Cat Button",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(178.dp)
                    .clip(CircleShape)
                    .scale(iconScale)
            )
        } else {
            Icon(
                Icons.Filled.PowerSettingsNew, null,
                tint = iconTint,
                modifier = Modifier
                    .size(86.dp)
                    .scale(iconScale),
            )
        }
    }
}

/**
 * Liquid Glass power button, the iOS 26 way: a round button of regular glass (blurred, lightly
 * lensed backdrop, specular rim) floating over the home screen. Connected, it turns into
 * "prominent" glass tinted with the theme accent; connecting draws a thin activity arc around it.
 * Held, it swells a little and lights up under the finger (interactive glass), then springs back.
 */
@Composable
private fun GlassPowerButton(
    status: VpnStatus,
    buttonSize: androidx.compose.ui.unit.Dp,
    iconTint: Color,
    fx: PressFxTrigger,
    interaction: MutableInteractionSource,
    angle: Float,
    onClick: () -> Unit,
) {
    val connected = status == VpnStatus.CONNECTED
    val connecting = status == VpnStatus.CONNECTING
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 1.06f else 1f, spring(dampingRatio = 0.5f, stiffness = 380f), label = "glassBtnScale")
    val glow by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 120 else 420), label = "glassBtnGlow")
    val prominent by animateFloatAsState(if (connected) 1f else 0f, tween(450), label = "glassBtnTint")
    val tint by animateColorAsState(
        when (status) {
            VpnStatus.CONNECTING -> NX.yellow
            VpnStatus.ERROR -> NX.red
            else -> NX.accent
        }, tween(400), label = "glassBtnTintColor",
    )
    val extraTint = when (status) { VpnStatus.CONNECTING -> 0.14f; VpnStatus.ERROR -> 0.2f; else -> 0f }
    val tintAlpha by animateFloatAsState(extraTint, tween(400), label = "glassBtnExtraTint")
    val light = NX.isLightTheme
    val face = buttonSize * 0.74f
    val prism by animateFloatAsState(prismShare(status), tween(900), label = "glassBtnPrism")
    Box(Modifier.size(buttonSize), contentAlignment = Alignment.Center) {
        PressFxLayer(fx, PressFxKind.RING, listOf(NX.accent))
        Canvas(Modifier.fillMaxSize()) {
            val fr = face.toPx() / 2f
            if (prominent > 0.01f) drawCircle(
                Brush.radialGradient(listOf(tint.copy(alpha = 0.30f * prominent), Color.Transparent), radius = fr * 1.5f),
                radius = fr * 1.5f,
            )
            if (connecting) {
                val r = fr + 14.dp.toPx()
                drawCircle(tint.copy(alpha = 0.16f), radius = r, style = Stroke(3.dp.toPx()))
                rotate(angle) {
                    drawArc(
                        tint, startAngle = 0f, sweepAngle = 80f, useCenter = false,
                        topLeft = Offset(center.x - r, center.y - r), size = Size(r * 2, r * 2),
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }
        Box(
            Modifier
                .size(face)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow(if (light) 14.dp else 20.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
                .then(
                    if (LiquidBackdrop.supported) Modifier.liquidGlass(CircleShape, GlassSpec.Button)
                    else Modifier.clip(CircleShape).background(Ios.fill)
                )
                .drawWithContent {
                    val r = size.minDimension / 2f
                    // prominent (tinted) glass when connected, a faint status tint otherwise
                    if (prism > .01f) {
                        drawCircle(Brush.sweepGradient(rainbowAround(tint, prism * .8f, light)), alpha = 0.66f * prominent + tintAlpha)
                        drawCircle(Brush.radialGradient(0f to tint, .5f to tint, 1f to tint.copy(alpha = 0f)), alpha = 0.66f * prominent + tintAlpha)
                    } else drawCircle(tint.copy(alpha = 0.66f * prominent + tintAlpha))
                    // soft sheen across the top
                    drawCircle(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = if (light) 0.45f else 0.18f),
                            0.45f to Color.Transparent,
                        ),
                        radius = r * 0.96f,
                    )
                    // interactive glass: lights up while held
                    if (glow > 0.01f) drawCircle(
                        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.26f * glow), Color.Transparent), radius = r),
                    )
                    // specular rim: bright top-left, faint return bottom-right
                    drawCircle(
                        Brush.linearGradient(
                            0f to Color.White.copy(alpha = if (light) 0.95f else 0.6f),
                            0.45f to Color.White.copy(alpha = 0.06f),
                            1f to Color.White.copy(alpha = if (light) 0.6f else 0.28f),
                            start = Offset.Zero, end = Offset(size.width, size.height),
                        ),
                        radius = r - 0.6.dp.toPx(), style = Stroke(1.2.dp.toPx()),
                    )
                    drawContent()
                }
                .clip(CircleShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PowerSettingsNew, null, tint = iconTint, modifier = Modifier.size(face * 0.42f))
        }
    }
}

/**
 * Status under the power button: one tonal capsule in the theme's colours. Only the dot carries the
 * state colour (green / yellow / red); while connected the session time slides in after a divider.
 */
@Composable
private fun StatusCapsule(status: VpnStatus, duration: String?) {
    val m3 = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
    val shape = if (NX.style != net.nexus.app.data.DesignStyle.FLUENT) RoundedCornerShape(percent = 50) else nxCardShape(16.dp)
    val ink = if (m3) NX.md3.onSecondaryContainer else NX.text
    val dotColor by animateColorAsState(
        when (status) {
            VpnStatus.CONNECTED -> NX.green
            VpnStatus.CONNECTING -> NX.yellow
            VpnStatus.ERROR -> NX.red
            VpnStatus.DISCONNECTED -> NX.muted
        }, tween(350), label = "capsuleDot",
    )
    val text = when (status) {
        VpnStatus.CONNECTED -> R.string.status_connected
        VpnStatus.CONNECTING -> R.string.status_connecting
        VpnStatus.ERROR -> R.string.status_error
        VpnStatus.DISCONNECTED -> R.string.status_disconnected
    }
    val dotScale = if (status == VpnStatus.CONNECTING) rememberInfiniteTransition(label = "capsulePulse").animateFloat(
        0.85f, 1.35f, infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "capsulePulseA",
    ).value else 1f
    Row(
        Modifier
            .clip(shape)
            .then(if (m3) Modifier.background(NX.md3.secondaryContainer) else Modifier.background(NX.card.copy(alpha = 0.85f)).nxBorder(shape))
            .animateContentSize(spring(dampingRatio = 0.8f, stiffness = 380f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).scale(dotScale).clip(CircleShape).background(dotColor))
        Spacer(Modifier.width(10.dp))
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                (slideInVertically(tween(260)) { h -> h / 2 } + fadeIn(tween(220)))
                    .togetherWith(slideOutVertically(tween(200)) { h -> -h / 2 } + fadeOut(tween(100))).using(androidx.compose.animation.SizeTransform(clip = false))
            },
            label = "capsuleText",
        ) { res ->
            val emoji = when (res) {
                R.string.status_connected -> "🚀"
                R.string.status_connecting -> "⚡"
                R.string.status_error -> "❌"
                else -> "💤"
            }
            Text(slopify(stringResource(res), emoji), color = ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        AnimatedVisibility(
            visible = duration != null,
            enter = fadeIn(tween(250)) + expandHorizontally(tween(300)),
            exit = fadeOut(tween(180)) + shrinkHorizontally(tween(250)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("  ·  ", color = ink.copy(alpha = 0.5f), fontSize = 16.sp)
                Text(
                    duration.orEmpty(), color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    // tabular figures: the running seconds keep their width
                    style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}

@Composable
private fun ServerCard(
    selected: Server?,
    isAuto: Boolean,
    isConnected: Boolean,
    onClick: () -> Unit
) {
    val m3 = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shape = when {
        NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS -> RoundedCornerShape(percent = 50)
        m3 -> m3PressShape(M3Corners(28f, 28f, 8f, 8f), isPressed)
        else -> nxCardShape(22.dp)
    }
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !m3) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "serverCardPress"
    )

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .then(if (m3) Modifier.background(NX.md3.surfaceContainerHigh) else Modifier.background(NX.card).nxBorder(shape))
            .clickable(
                interactionSource = interactionSource,
                indication = nxIndication(),
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isAuto && !isConnected) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(if (m3) NX.md3.primaryContainer else NX.iconBtn), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = if (m3) NX.md3.onPrimaryContainer else NX.accent, modifier = Modifier.size(24.dp))
            }
        } else if (selected != null) {
            FlagBox(selected.name, size = 40.dp)
        } else {
            Box(Modifier.size(40.dp).clip(CircleShape).background(NX.iconBtn), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = NX.accent, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        val titleText = when {
            isAuto && isConnected && selected != null -> stringResource(R.string.auto_server_connected, cleanServerName(selected.name))
            isAuto -> stringResource(R.string.auto_server_title)
            selected != null -> cleanServerName(selected.name)
            else -> stringResource(R.string.choose_server)
        }
        AnimatedContent(
            targetState = titleText,
            transitionSpec = { (slideInVertically(tween(220)) { it / 3 } + fadeIn(tween(200))).togetherWith(slideOutVertically(tween(180)) { -it / 3 } + fadeOut(tween(100))).using(androidx.compose.animation.SizeTransform(clip = false)) },
            modifier = Modifier.weight(1f),
            label = "serverNameTransition"
        ) { text ->
            Column {
                FitText(text, 18f, 15f, FontWeight.Medium, if (m3) NX.md3.onSurface else Color.Unspecified)
                if (isAuto && !isConnected) {
                    Text(
                        stringResource(R.string.auto_server_desc),
                        fontSize = 12.sp,
                        color = if (m3) NX.md3.onSurfaceVariant else NX.muted,
                        maxLines = 1
                    )
                }
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = if (m3) NX.md3.onSurfaceVariant else NX.muted, modifier = Modifier.size(28.dp))
    }
}

/**
 * Liquid Glass home, laid out like Control Center on an iPhone (owner picked variant C): a big
 * square glass tile with the server (flag, name, "change"), two smaller glass tiles for speed and
 * ping stacked beside it. Each tile is its own piece of glass.
 */
@Composable
private fun GlassHomePlatter(
    selected: Server?, isAuto: Boolean, isConnected: Boolean, status: VpnStatus, duration: String,
    speedValue: String, speedTesting: Boolean, pingValue: String, pinging: Boolean,
    onServer: () -> Unit, onSpeed: () -> Unit, onPing: () -> Unit,
) {
    // strict grid: two square columns 12 dp apart; the server tile is cell x cell, the two stat
    // tiles split the other column's height with the same 12 dp gap
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 12.dp
        val cell = (maxWidth - gap) / 2
        val small = (cell - gap) / 2
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            GlassTile(Modifier.size(cell), RoundedCornerShape(30.dp), onServer) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        if (selected != null && !(isAuto && !isConnected)) FlagBox(selected.name, size = 44.dp)
                        else Box(Modifier.size(44.dp).clip(CircleShape).background(NX.accent), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Bolt, null, tint = Ios.on(NX.accent), modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Ios.secondary, modifier = Modifier.size(24.dp))
                    }
                    Column {
                        val title = when {
                            isAuto && isConnected && selected != null -> cleanServerName(selected.name)
                            isAuto -> stringResource(R.string.auto_server_title)
                            selected != null -> cleanServerName(selected.name)
                            else -> stringResource(R.string.choose_server)
                        }
                        AnimatedContent(
                            targetState = title,
                            transitionSpec = { (slideInVertically(tween(220)) { it / 3 } + fadeIn(tween(200))).togetherWith(slideOutVertically(tween(180)) { -it / 3 } + fadeOut(tween(100))).using(androidx.compose.animation.SizeTransform(clip = false)) },
                            label = "glassTileName",
                        ) { t -> FitText(t, 20f, 16f, FontWeight.Bold, Ios.label) }
                        Spacer(Modifier.height(6.dp))
                        // status lives here: a coloured dot, then the running time (or the state while not connected)
                        val dot by animateColorAsState(
                            when (status) {
                                VpnStatus.CONNECTED -> NX.green
                                VpnStatus.CONNECTING -> NX.yellow
                                VpnStatus.ERROR -> NX.red
                                VpnStatus.DISCONNECTED -> Ios.secondary
                            }, tween(350), label = "glassTileDot",
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                            Spacer(Modifier.width(7.dp))
                            Text(
                                when (status) {
                                    VpnStatus.CONNECTED -> duration
                                    VpnStatus.CONNECTING -> stringResource(R.string.status_connecting)
                                    VpnStatus.ERROR -> stringResource(R.string.status_error)
                                    VpnStatus.DISCONNECTED -> stringResource(R.string.status_disconnected)
                                },
                                fontSize = if (status == VpnStatus.CONNECTED) 16.sp else 14.sp,
                                fontWeight = FontWeight.Bold, color = Ios.label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                GlassTile(Modifier.size(cell, small), RoundedCornerShape(24.dp), onSpeed) {
                    GlassStat(Icons.Filled.BarChart, stringResource(R.string.speed_label), speedValue, speedTesting)
                }
                GlassTile(Modifier.size(cell, small), RoundedCornerShape(24.dp), onPing) {
                    GlassStat(Icons.Filled.AccessTime, stringResource(R.string.ping_label), pingValue, pinging)
                }
            }
        }
    }
}

/** One Control Center tile: real glass (shader) or a cell fallback, specular rim, swells a touch when held. */
@Composable
private fun GlassTile(modifier: Modifier, shape: RoundedCornerShape, onClick: () -> Unit, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 1.04f else 1f, spring(dampingRatio = 0.5f, stiffness = 420f), label = "glassTileScale")
    val light = NX.isLightTheme
    Box(
        modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f))
            .then(if (LiquidBackdrop.supported) Modifier.liquidGlass(shape, GlassSpec.Card) else Modifier.clip(shape).background(Ios.cell))
            .clip(shape)
            .drawWithContent {
                drawContent()
                val o = shape.createOutline(size, layoutDirection, this)
                val path = androidx.compose.ui.graphics.Path().apply { addOutline(o) }
                drawPath(
                    path,
                    Brush.linearGradient(
                        0f to Color.White.copy(alpha = if (light) 0.9f else 0.45f),
                        0.5f to Color.White.copy(alpha = 0.04f),
                        1f to Color.White.copy(alpha = if (light) 0.5f else 0.18f),
                        start = Offset.Zero, end = Offset(size.width, size.height),
                    ),
                    style = Stroke(1.dp.toPx()),
                )
                if (pressed) drawPath(path, Color.White.copy(alpha = 0.06f))
            }
            .clickable(interactionSource = src, indication = null, onClick = onClick),
    ) { content() }
}

@Composable
private fun GlassStat(icon: ImageVector, label: String, value: String, loading: Boolean) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = NX.accent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Ios.secondary, maxLines = 1)
        }
        Box(Modifier.height(28.dp), contentAlignment = Alignment.CenterStart) {
            if (loading) NxSpinner(18.dp, NX.accent)
            else AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (slideInVertically(tween(200)) { it / 2 } + fadeIn(tween(180)))
                        .togetherWith(slideOutVertically(tween(160)) { -it / 2 } + fadeOut(tween(100))).using(androidx.compose.animation.SizeTransform(clip = false))
                },
                label = "glassStatValue",
            ) { v ->
                Text(v, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Ios.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun InfoTile(
    modifier: Modifier, icon: ImageVector, label: String, value: String, loading: Boolean,
    m3Corners: M3Corners = M3Corners(22f, 22f, 22f, 22f), onClick: () -> Unit,
) {
    val m3 = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shape = when {
        NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS -> RoundedCornerShape(36.dp)
        m3 -> m3PressShape(m3Corners, isPressed)
        else -> nxCardShape(22.dp)
    }
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !m3) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "infoTilePress"
    )

    Row(
        modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .then(if (m3) Modifier.background(NX.md3.surfaceContainerHigh) else Modifier.background(NX.card).nxBorder(shape))
            .clickable(
                interactionSource = interactionSource,
                indication = nxIndication(),
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (m3) Box(Modifier.size(44.dp).clip(CircleShape).background(NX.md3.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = NX.md3.onSecondaryContainer, modifier = Modifier.size(22.dp))
        } else Icon(icon, null, tint = NX.accent, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f, fill = false)) {
            Text(label, color = if (m3) NX.md3.onSurfaceVariant else NX.muted, fontSize = 12.sp, maxLines = 1)
            Box(Modifier.height(26.dp), contentAlignment = Alignment.CenterStart) {
                if (loading) {
                    NxSpinner(16.dp, if (m3) NX.md3.primary else NX.accent)
                } else {
                    AnimatedContent(
                        targetState = value,
                        transitionSpec = {
                            (slideInVertically(tween(200)) { it / 2 } + fadeIn(tween(180)))
                                .togetherWith(slideOutVertically(tween(160)) { -it / 2 } + fadeOut(tween(100))).using(androidx.compose.animation.SizeTransform(clip = false))
                        },
                        label = "infoTileValue"
                    ) { targetVal ->
                        Text(
                            targetVal,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (m3) NX.md3.onSurface else androidx.compose.ui.graphics.Color.Unspecified,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}


@Composable
internal fun InAppSubscriptionNotification(
    daysLeft: Long,
    onRenew: () -> Unit,
    onDismiss: () -> Unit
) {
    var offsetY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetY by animateFloatAsState(
        targetValue = offsetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "notificationSwipeY"
    )

    val nexus = NX.nexus
    val shape = RoundedCornerShape(if (nexus) 24.dp else 14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, animatedOffsetY.roundToInt()) }
            .draggable(
                state = rememberDraggableState { delta ->
                    offsetY = (offsetY + delta).coerceAtMost(0f)
                },
                orientation = Orientation.Vertical,
                onDragStopped = { velocity ->
                    if (offsetY < -35f || velocity < -250f) {
                        onDismiss()
                    } else {
                        offsetY = 0f
                    }
                }
            )
            .shadow(
                elevation = 14.dp,
                shape = shape,
                spotColor = Color.Black.copy(alpha = 0.8f),
                ambientColor = NX.yellow.copy(alpha = 0.25f)
            )
            .then(if (nexus) Modifier.nexusPanel(shape) else Modifier.clip(shape).background(Color(0xFF0F172A)))
            .then(if (nexus) Modifier else Modifier.border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        NX.yellow.copy(alpha = 0.7f),
                        NX.yellow.copy(alpha = 0.35f),
                        Color(0xFF38BDF8).copy(alpha = 0.25f)
                    )
                ),
                shape = shape
            ))
            .clickable { onRenew() }
            .padding(horizontal = if (nexus) 14.dp else 10.dp, vertical = if (nexus) 10.dp else 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(NX.yellow.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = nxIcon(Icons.Filled.HourglassTop, NexusIcons.Hourglass),
                    contentDescription = null,
                    tint = NX.yellow,
                    modifier = Modifier.size(15.dp)
                )
            }

            Spacer(Modifier.width(8.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.sub_expiry_warning_title),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (nexus) NX.md3.onSurface else Color.White,
                        maxLines = 1
                    )

                }
                Text(
                    text = when {
                        daysLeft <= 0 -> stringResource(R.string.sub_expiry_warning_expired)
                        daysLeft == 1L -> stringResource(R.string.sub_expiry_warning_today)
                        else -> stringResource(R.string.sub_expiry_warning_desc, daysLeft)
                    },
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = NX.yellow,
                    maxLines = 1
                )
            }

            Spacer(Modifier.width(6.dp))

            if (nexus) Box(
                Modifier.height(36.dp).clip(CircleShape).background(NX.yellow).clickable(onClick = onRenew).padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.sub_expiry_renew_short), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (NX.isLightTheme) Color.White else Color.Black, maxLines = 1) }
            else Button(
                onClick = onRenew,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NX.yellow,
                    contentColor = Color.Black
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.heightIn(min = 28.dp)
            ) {
                Text(
                    text = stringResource(R.string.sub_expiry_renew_short),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            Spacer(Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = nxIcon(Icons.Filled.Close, NexusIcons.X),
                    contentDescription = "Close",
                    tint = NX.muted2,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

private class PowerButtonAnim(
    val angle: androidx.compose.runtime.State<Float>,
    val breathe: androidx.compose.runtime.State<Float>,
    val wave1: androidx.compose.runtime.State<Float>,
    val wave2: androidx.compose.runtime.State<Float>,
    val ripple: androidx.compose.runtime.State<Float>,
)

private val StaticPowerButtonAnim = PowerButtonAnim(
    angle = androidx.compose.runtime.mutableFloatStateOf(0f),
    breathe = androidx.compose.runtime.mutableFloatStateOf(1f),
    wave1 = androidx.compose.runtime.mutableFloatStateOf(1f),
    wave2 = androidx.compose.runtime.mutableFloatStateOf(1f),
    ripple = androidx.compose.runtime.mutableFloatStateOf(1f),
)

@Composable
private fun rememberPowerButtonAnim(active: Boolean): PowerButtonAnim {
    if (!active) return StaticPowerButtonAnim
    val spin = rememberInfiniteTransition(label = "spin")
    return PowerButtonAnim(
        angle = spin.animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "angle"),
        breathe = spin.animateFloat(0.75f, 1.0f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathePulse"),
        wave1 = spin.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "wave1"),
        wave2 = spin.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, delayMillis = 1300, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "wave2"),
        ripple = spin.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "ripple"),
    )
}


/**
 * M3 Expressive power button: a 12-lobe "cookie" shape from the Expressive shape library.
 * Off: calm tonal surface. Connecting: lobes breathe and spin. Connected: primaryContainer,
 * slow rotation and a soft primary glow.
 */
@Composable
private fun ExpressivePowerShape(connected: Boolean, connecting: Boolean, angle: Float, pulse: Float, shapeId: String = "cookie12") {
    val radii = rememberShapeMorph(shapeId, active = connected || connecting)
    val fill by animateColorAsState(
        when {
            // a touch softer than pure primary: on the white theme a solid white cookie out-shouted the screen
            connected -> androidx.compose.ui.graphics.lerp(NX.md3.primary, NX.md3.surface, 0.12f)
            connecting -> NX.md3.primaryContainer
            else -> NX.md3.secondaryContainer
        },
        tween(450), label = "cookieFill",
    )
    // Lobe depth relative to the shape as designed: deeper when connected, breathing while connecting
    val lobe by animateFloatAsState(if (connected) 1.2f else if (connecting) 0.8f + 0.6f * pulse else 1f, tween(400), label = "cookieLobe")
    // Own continuous rotation (the ring's 1.1 s spinner wraps 360->0, which made the cookie jump).
    // Slow while connected, faster while connecting, still when off.
    val spinning = connected || connecting
    val cookieTurn = if (spinning) {
        rememberInfiniteTransition(label = "cookieSpin").animateFloat(
            0f, 360f,
            infiniteRepeatable(tween(if (connecting) 4_000 else 24_000, easing = LinearEasing), RepeatMode.Restart),
            label = "cookieTurn",
        ).value
    } else 0f
    val glow = NX.md3.primary
    val prism by animateFloatAsState(prismShare(if (connected) VpnStatus.CONNECTED else if (connecting) VpnStatus.CONNECTING else VpnStatus.DISCONNECTED), tween(900), label = "cookiePrism")
    val light = NX.isLightTheme
    val path = remember { androidx.compose.ui.graphics.Path() }
    val ring = remember { androidx.compose.ui.graphics.Path() }
    val seg = remember { androidx.compose.ui.graphics.Path() }
    val measure = remember { androidx.compose.ui.graphics.PathMeasure() }
    Canvas(Modifier.fillMaxSize()) {
        val outer = size.minDimension / 2
        val base = outer - 14.dp.toPx()
        if (connected) {
            drawCircle(
                Brush.radialGradient(listOf(glow.copy(alpha = 0.2f * pulse), Color.Transparent), radius = outer * 1.15f),
                radius = outer * 1.15f,
            )
        }
        ButtonShapes.path(path, radii, center.x, center.y, base, depth = lobe, rotation = cookieTurn)
        drawPath(path, fill)
        // the light splits at the edge only: the middle stays clear for the sign
        if (prism > .01f) {
            drawPath(path, Brush.sweepGradient(rainbowAround(fill, prism * .7f, light)))
            drawPath(path, Brush.radialGradient(0f to fill, .45f to fill, 1f to fill.copy(alpha = 0f), radius = base))
        }
        if (connecting) {
            // The loading stroke runs along the button's own outline (same lobes, same spin), a few dp
            // outside it, instead of a plain circle around a cookie.
            ButtonShapes.path(ring, radii, center.x, center.y, base + 8.dp.toPx(), depth = lobe, rotation = cookieTurn)
            measure.setPath(ring, true)
            val len = measure.length
            if (len > 0f) {
                val segLen = len * 0.24f
                val start = (angle / 360f) * len
                val end = start + segLen
                seg.reset()
                measure.getSegment(start, minOf(end, len), seg, true)
                if (end > len) measure.getSegment(0f, end - len, seg, true)
                drawPath(seg, NX.md3.primary, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
        }
    }
}


/** Corner radii (dp) of an M3 segmented piece: top-start, top-end, bottom-start, bottom-end. */
internal data class M3Corners(val ts: Float, val te: Float, val bs: Float, val be: Float)

/** M3 Expressive press feedback: all corners round out to 20 dp while pressed, then spring back. */
@Composable
internal fun m3PressShape(c: M3Corners, pressed: Boolean): androidx.compose.ui.graphics.Shape {
    val spec = spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.6f, stiffness = 700f)
    fun t(v: Float) = if (pressed) 20.dp else v.dp
    val a by animateDpAsState(t(c.ts), spec, label = "c1")
    val b by animateDpAsState(t(c.te), spec, label = "c2")
    val d by animateDpAsState(t(c.bs), spec, label = "c3")
    val e by animateDpAsState(t(c.be), spec, label = "c4")
    return RoundedCornerShape(topStart = a, topEnd = b, bottomStart = d, bottomEnd = e)
}
