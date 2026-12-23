package net.nexus.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.nexus.app.R
import net.nexus.app.data.AppTheme
import net.nexus.app.data.ButtonSize
import net.nexus.app.data.DesignStyle
import net.nexus.app.data.Server
import net.nexus.app.data.Settings
import net.nexus.app.data.Store
import net.nexus.app.vpn.VpnState
import net.nexus.app.vpn.VpnStatus
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The compact layout of the NEXUS style is the planet («Орбита»); the secret RGB theme keeps its old home. */
internal fun globeHome(s: Settings) = s.buttonSize == ButtonSize.COMPACT && s.designStyle == DesignStyle.NEXUS && s.appTheme != AppTheme.SECRET_RGB

/** Everything the compact home shows and does. */
internal class GlobeHomeState(
    val status: VpnStatus, val duration: String, val servers: List<Server>, val selected: Server?, val isAuto: Boolean, val best: Server?,
    val pinging: Set<String>, val freshPings: Set<String>, val pingWait: Boolean,
    /** Download, Mbit/s: the last test, or what goes through the VPN right now. */
    val down: Double?, val speedTesting: Boolean,
    val pressEffect: Boolean, val navCompact: Boolean,
    /** Auto is comparing these servers. */
    val scan: VpnState.Scan? = null,
) {
    val measuring get() = scan != null && isAuto && status == VpnStatus.CONNECTING
}

internal class GlobeHomeActions(
    val onToggle: () -> Unit, val onOpenServers: (Boolean) -> Unit, 
    /** Measures the chosen server again: its ping, then the speed. */
    val onMeasure: () -> Unit, val onPingAll: () -> Unit,
    val onSelect: (String) -> Unit, val onPingOne: (Server) -> Unit, val onTick: () -> Unit, val onHold: () -> Unit,
)

/**
 * Compact home of the NEXUS style: the planet with every server on it, a satellite that looks for the
 * quickest one, a smaller power button and the server card. The server list is a sheet over the planet.
 */
@Composable
internal fun NexusGlobeHome(s: GlobeHomeState, act: GlobeHomeActions, serversOpen: Boolean, particles: @Composable () -> Unit = {}) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current.density
        val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val w = maxWidth.value; val h = maxHeight.value
        val dockTop = nexusDockBottom() + if (s.navCompact) 64.dp else 72.dp
        val cardBottom = dockTop + 9.dp
        val cardH = 74.dp
        // a short phone gets a smaller button, so it does not sit on the south of Europe
        val button = (124 - (760 - h).coerceIn(0f, 120f) * .32f).dp
        val buttonY = h - (cardBottom + cardH + 13.dp + button / 2).value
        // the wordmark stands exactly where the big-button home has it
        val word = min(w * .098f, 42f)
        val top = inset.value + 10f + min((h - inset.value) * .026f, 24f)
        val gap = 8f + ((h - 640f) / 170f).coerceIn(0f, 1f) * 14f
        val header = top + word + 27f + gap + 62f
        val halfTop = max(h * .464f, inset.value + 236f)
        val tallTop = inset.value + 84f

        val sheet = rememberGlobeSheet(h * density, halfTop * density, tallTop * density, serversOpen, act.onOpenServers)
        val spots = remember(s.servers) { GlobeMap.spots(s.servers) }
        val spot = remember(spots, s.selected) { s.selected?.let { sel -> spots.firstOrNull { p -> p.servers.any { it.id == sel.id } } } }
        // Auto compares: the satellite goes round the servers that have not answered yet, from west to east
        val quick = remember(spots, s.scan) {
            val c = s.scan ?: return@remember emptyList()
            spots.filter { p -> p.servers.any { it.id in c.ids } }.let { all -> all.filter { p -> p.servers.any { it.id in c.ids && it.id !in c.pings } }.ifEmpty { all } }.sortedBy { it.lon }
        }
        val goal = GlobeGoal(
            w, h, buttonY, header, inset.value, s.status, s.isAuto, spot, spots, quick,
            serversOpen, serversOpen && sheet.tall, if (sheet.tall) tallTop else halfTop, s.pressEffect,
            s.measuring, s.scan?.let { it.pings.size / it.ids.size.coerceAtLeast(1).toFloat() } ?: 0f,
        )
        val scene = remember { GlobeScene() }
        val nameless = !serversOpen
        val choose: (GlobeSpot) -> Unit = { p -> act.onTick(); scene.center(); act.onSelect(p.nearest.id) }
        val auto = {
            act.onTick(); scene.center()
            if (!s.isAuto) act.onSelect(Store.AUTO_SERVER_ID)
            else if (s.status == VpnStatus.DISCONNECTED || s.status == VpnStatus.ERROR) { if (serversOpen) act.onOpenServers(false); act.onToggle() }
        }

        GlobeView(scene, goal, Modifier.fillMaxSize())
        particles()
        for (p in spots) androidx.compose.runtime.key(p.id) {
            val f = remember(scene) { scene.flag(p.id) }
            if (f.shown) GlobeFlagChip(scene, f, p, on = p.id == spot?.id && (!s.isAuto || s.status == VpnStatus.CONNECTED), named = !nameless, edge = w) { choose(p) }
        }
        if (scene.autoShown) AutoChip(scene, s.isAuto, auto)

        // --- name and state
        Column(Modifier.fillMaxWidth().padding(top = top.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val away by animateFloatAsState(if (serversOpen) 1f else 0f, tween(260), label = "nxOrbHead")
            NexusWordmark(word.sp, Modifier.crumbly().graphicsLayer { alpha = 1 - away })
            Spacer(Modifier.height(gap.dp))
            GlobeStatus(s, Modifier.crumbly().graphicsLayer { alpha = 1 - away; translationY = -22.dp.toPx() * away })
        }

        // --- button, server
        val home by animateFloatAsState(if (serversOpen) 0f else 1f, spring(.9f, 380f), label = "nxOrbHome")
        if (home > .02f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = home.coerceIn(0f, 1f); translationY = (1 - home) * 60.dp.toPx() }) {
            GlobePower(scene, s.status, button, Modifier.align(Alignment.TopCenter).offset(y = (buttonY - button.value / 2).dp).crumbly(), act.onToggle)
            GlobeServerCard(
                s, Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = cardBottom).height(cardH).crumbly(),
                onServer = { act.onOpenServers(true) }, onMeasure = act.onMeasure,
            )
        }

        GlobeSheet(sheet, s, act, dockTop)
    }
}

// ------------------------------------------------------------------------------------- the planet

@Composable
private fun GlobeView(scene: GlobeScene, goal: GlobeGoal, modifier: Modifier) {
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val tones = NX.md3; val bg = NX.bg
    val look = remember(tones, bg) { GlobeLook(tones, bg) }
    val now by rememberUpdatedState(goal)
    val painter = remember { GlobePainter() }
    val satellite = remember { Satellite() }
    val inspection = LocalInspectionMode.current
    val weak = Perf.low || Perf.plain
    val radius = max(goal.homeR, goal.listR) * density
    val edge = if (Perf.low) 1536 else 3072
    var chart by remember { mutableStateOf(if (inspection) GlobeData.chart(ctx, radius, density, edge, !Perf.low) else GlobeData.ready(radius, density, edge, !Perf.low)) }
    var failed by remember { mutableStateOf(false) }
    if (!Perf.plain) LaunchedEffect(radius, density) {
        if (!inspection) withContext(Dispatchers.Default) { GlobeData.chart(ctx, radius, density, edge, !Perf.low) }.let { if (it != null) chart = it else if (chart == null) failed = true }
        scene.globeFrame++
    }
    remember(scene) {
        // the first picture is ready before the first frame; previews show the settled scene
        if (inspection) repeat(260) { scene.step(goal, .05f, MotionPrefs.reduced, weak) } else scene.step(goal, 0f, true, weak)
        if (chart != null) scene.dots = 1f
        true
    }
    LaunchedEffect(scene) {
        var last = 0L
        while (true) {
            val t = withFrameNanos { it }
            if (!NexusClock.due(t)) continue
            val dt = if (last == 0L) 0f else (t - last) / 1e9f; last = t
            val calm = MotionPrefs.reduced
            // The map comes in over half a second. Each of its steps has to repaint the planet: it may be kept as a
            // ready picture already, and then it stayed bare until something else moved it.
            if (chart != null && scene.dots < 1f) { scene.dots = min(1f, scene.dots + if (calm) 1f else dt / .5f); scene.globeFrame++; scene.still = false }
            scene.step(now, dt, calm, weak)
            if (scene.resting(now, calm, weak)) { delay(90); last = 0L }
        }
    }
    LaunchedEffect(look, chart, failed) { scene.globeFrame++; scene.inkFrame++ }

    Box(
        modifier.pointerInput(scene) {
            detectDragGestures(onDragStart = { scene.grab() }, onDragEnd = { scene.release() }, onDragCancel = { scene.release() }) { c, d -> c.consume(); scene.drag(d.x / density, d.y / density) }
        }
    ) {
        fun DrawScope.sat() = drawIntoCanvas {
            satellite.draw(it.nativeCanvas, scene.satX * density, scene.satY * density, scene.satSize * density, scene.satAxes, look, scene.live, scene.panels, scene.time, density)
        }
        Canvas(Modifier.fillMaxSize()) { scene.inkFrame; if (scene.satZ < 0) sat() }
        // the planet is kept as a ready picture while it stands still, so only the link and the satellite cost anything
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = if (scene.still) CompositingStrategy.Offscreen else CompositingStrategy.Auto }) {
            scene.globeFrame
            painter.draw(
                this, ctx, look, chart, scene.turn, scene.x * density, scene.y * density, scene.r * density,
                scene.on * scene.chosen, scene.busy, scene.time * 136f, scene.from, scene.wave, scene.dots, scene.moving, failed,
            )
        }
        val path = remember { Path() }
        val at = remember { FloatArray(3) }
        Canvas(Modifier.fillMaxSize()) {
            scene.inkFrame
            ink(scene, now, look, path, at)
            if (scene.satZ >= 0) sat()
        }
    }
}

/** Beam of the satellite, the link, points of the servers and the lines to the flags pushed aside. */
private fun DrawScope.ink(s: GlobeScene, g: GlobeGoal, look: GlobeLook, path: Path, at: FloatArray) {
    val d = density
    if (s.beam > .02f) {
        val bx = s.satX - s.satAxes[3] * s.satSize * .6f; val by = s.satY + s.satAxes[4] * s.satSize * .6f
        val l = kotlin.math.hypot(s.aimX - bx, s.aimY - by).coerceAtLeast(1f)
        val nx = -(s.aimY - by) / l; val ny = (s.aimX - bx) / l
        path.rewind()
        path.moveTo((bx + nx * 3) * d, (by + ny * 3) * d); path.lineTo((s.aimX + nx * 13) * d, (s.aimY + ny * 13) * d)
        path.quadraticTo((s.aimX + ny * 14) * d, (s.aimY - nx * 14) * d, (s.aimX - nx * 13) * d, (s.aimY - ny * 13) * d)
        path.lineTo((bx - nx * 3) * d, (by - ny * 3) * d); path.close()
        drawPath(path, Brush.linearGradient(listOf(look.rim.copy(alpha = .72f * s.beam), look.rim.copy(alpha = .06f * s.beam)), Offset(bx * d, by * d), Offset(s.aimX * d, s.aimY * d)))
        // the signal: short waves run down the beam
        if (!MotionPrefs.reduced) for (i in 0..2) {
            val u = (s.time * .62f + i / 3f) % 1f; val half = 3 + 10 * u
            val cx = bx + (s.aimX - bx) * u; val cy = by + (s.aimY - by) * u; val push = 5 * u + 2
            val tx = (s.aimX - bx) / l * push; val ty = (s.aimY - by) / l * push
            path.rewind(); path.moveTo((cx + nx * half) * d, (cy + ny * half) * d); path.quadraticTo((cx + tx * 2) * d, (cy + ty * 2) * d, (cx - nx * half) * d, (cy - ny * half) * d)
            drawPath(path, look.line.copy(alpha = .55f * s.beam * kotlin.math.sin(u * Math.PI.toFloat())), style = Stroke(1.5f * d, cap = StrokeCap.Round))
        }
    }
    if (s.link > .001f && s.from != null) {
        val e = 1 - (1 - s.link) * (1 - s.link) * (1 - s.link)
        path.rewind(); var pen = false
        for (i in 0..72) {
            s.linkAt(g, (i / 72f * e).coerceIn(.0005f, .9995f), at)
            if (at[2] == 0f) { pen = false; continue }
            if (pen) path.lineTo(at[0] * d, at[1] * d) else path.moveTo(at[0] * d, at[1] * d); pen = true
        }
        drawPath(path, look.line.copy(alpha = .92f * s.chosen), style = Stroke(2 * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (s.on > .5f && !MotionPrefs.reduced) for (i in 0..1) {
            s.linkAt(g, ((s.time / 2.6f + i / 2f) % 1f).coerceIn(.0005f, .9995f), at)
            if (at[2] == 0f) continue
            val c = Offset(at[0] * d, at[1] * d)
            drawCircle(look.rim.copy(alpha = .3f * s.on), 8 * d, c); drawCircle(look.rim.copy(alpha = .5f * s.on), 5.4f * d, c); drawCircle(look.line.copy(alpha = s.on), 3.3f * d, c)
        }
    }
    val lit = (s.scan ?: g.spot.takeIf { !g.auto || !g.idle && !g.measuring })?.id
    for (p in g.spots) {
        val f = s.flags[p.id] ?: continue
        if (f.alpha < .02f || !f.placed || f.pz < 0) continue
        val cur = p.id == lit; val a = f.alpha
        val o = Offset(f.px * d, f.py * d)
        val round = s.list < .5f
        val fx = if (round) f.x + 14 else if (p.side < 0) f.x + f.w else f.x
        val l = kotlin.math.hypot(fx - f.px, f.y - f.py)
        if (l > 15 || !round) {
            val stop = if (round) 13f else 0f
            drawLine(look.line.copy(alpha = (if (cur) .8f else .4f) * a), o, Offset((fx - (fx - f.px) / l.coerceAtLeast(1f) * stop) * d, (f.y - (f.y - f.py) / l.coerceAtLeast(1f) * stop) * d), d)
        }
        if (cur) drawCircle(look.rim.copy(alpha = .4f * a), 10 * d, o)
        if (!round || l >= 14) drawCircle(look.hot.copy(alpha = a), (if (cur) 4.6f else 2.6f) * d, o)
    }
}

@Composable
private fun GlobeFlagChip(scene: GlobeScene, f: GlobeFlag, p: GlobeSpot, on: Boolean, named: Boolean, edge: Float, onClick: () -> Unit) {
    val t = NX.md3; val density = LocalDensity.current.density
    val label = remember(p) { cleanServerName(p.servers.first().name).let { if (p.servers.size > 1) it.replace(NumberTail, "") else it } }
    val place = Modifier.graphicsLayer {
        scene.inkFrame
        // a long name never leaves the screen, even in the frame before its width reaches the scene
        translationX = if (named) min(f.x * density, edge * density - size.width - 8 * density).coerceAtLeast(8 * density) else (f.x - 4) * density; translationY = f.y * density - size.height / 2
    }.graphicsLayer { scene.inkFrame; alpha = f.alpha.coerceIn(0f, 1f) }
    if (named) Row(
        place.onSizeChanged { f.w = it.width / density }.height(30.dp).clip(CircleShape)
            .background(if (on) t.primary else if (t.isLight) Color.White else t.surfaceContainerHigh)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick).padding(start = 5.dp, end = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(20.dp).clip(CircleShape)) { CountryFlag(p.code, 20.dp) }
        Text(if (p.wl) "LTE" else label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = if (on) t.onPrimary else t.onSurface, maxLines = 1, softWrap = false)
    } else Box(
        place.size(36.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val ring = if (on) t.primary else NX.bg.copy(alpha = .5f)
        Box(Modifier.size(26.dp).drawBehind { val w = (if (on) 3f else 1.5f) * density; drawCircle(ring, this.size.minDimension / 2 + w) }.clip(CircleShape)) { CountryFlag(p.code, 26.dp) }
    }
}

private val LteTail = Regex("""\s*LTE\s*#?\s*(\d+)\s*$""", RegexOption.IGNORE_CASE)
private val NumberTail = Regex("""\s+#?\d+$""")

/** The word that flies with the satellite; the satellite itself takes taps too. */
@Composable
private fun AutoChip(scene: GlobeScene, on: Boolean, onClick: () -> Unit) {
    val t = NX.md3; val density = LocalDensity.current.density
    val back by animateColorAsState(if (on) t.primary else if (t.isLight) Color.White else t.surfaceContainerHighest, tween(250), label = "nxAutoChip")
    val ink by animateColorAsState(if (on) t.onPrimary else t.onSurface, tween(250), label = "nxAutoChipInk")
    Column(
        Modifier.graphicsLayer { scene.inkFrame; translationX = scene.autoX * density; translationY = scene.autoY * density }
            .onSizeChanged { scene.autoW = it.width / density }
            .selectable(on, remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.height(30.dp).clip(CircleShape).background(back).padding(start = 9.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(NexusIcons.Auto, null, tint = ink, modifier = Modifier.size(15.dp))
            Text(stringResource(R.string.nexus_auto), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1, softWrap = false)
        }
        Spacer(Modifier.height(66.dp))
    }
}

// ------------------------------------------------------------------------------------- the controls

@Composable
private fun GlobeStatus(s: GlobeHomeState, modifier: Modifier) {
    val t = NX.md3
    val on = s.status == VpnStatus.CONNECTED
    val color by animateColorAsState(if (s.status == VpnStatus.ERROR) NX.red else t.onSurface, tween(300), label = "nxOrbState")
    Column(modifier.height(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(
            s.status, label = "nxOrbStateText",
            transitionSpec = { (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220))) togetherWith (slideOutVertically(tween(120)) { -it / 3 } + fadeOut(tween(100))) using null },
        ) {
            Text(
                stringResource(when (it) { VpnStatus.CONNECTED -> R.string.status_connected; VpnStatus.CONNECTING -> R.string.status_connecting; VpnStatus.ERROR -> R.string.status_error; VpnStatus.DISCONNECTED -> R.string.status_disconnected }),
                fontFamily = UnboundedFamily, fontSize = 24.sp, letterSpacing = (-.045).em, color = color, maxLines = 1, softWrap = false,
            )
        }
        Spacer(Modifier.height(4.dp))
        val scan = s.scan
        val name = if (s.measuring && scan != null) stringResource(R.string.globe_scan, scan.pings.size, scan.ids.size)
            else if (s.isAuto && !on && s.status != VpnStatus.CONNECTING) stringResource(R.string.globe_home_auto) else s.selected?.let { cleanServerName(it.name) } ?: stringResource(R.string.choose_server)
        Row(Modifier.padding(horizontal = 20.dp)) {
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = t.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"), modifier = Modifier.weight(1f, fill = false))
            if (on) Text(
                s.duration, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = t.onSurface, maxLines = 1, softWrap = false,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"), modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
}

@Composable
private fun GlobePower(scene: GlobeScene, status: VpnStatus, size: Dp, modifier: Modifier, onToggle: () -> Unit) {
    val t = NX.md3; val bg = NX.bg
    val src = remember { MutableInteractionSource() }
    val press = rememberPress(src)
    val on = status == VpnStatus.CONNECTED; val busy = status == VpnStatus.CONNECTING; val bad = status == VpnStatus.ERROR
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(420), label = "nxOrbLit")
    val ink by animateColorAsState(if (on) t.onPrimary else if (bad) NX.red else if (busy) t.primary else t.onSurface, tween(300), label = "nxOrbInk")
    val ring by animateColorAsState(if (on) (if (t.isLight) t.primaryContainer else lerp(bg, t.primary, .3f)) else if (bad) lerp(bg, NX.red, .4f) else bg, tween(420), label = "nxOrbRing")
    val label = stringResource(if (on || busy) R.string.nexus_turn_off else R.string.nexus_turn_on)
    Box(modifier.size(size + 28.dp).offset(y = (-14).dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size).graphicsLayer { val k = 1 - .06f * press.value; scaleX = k; scaleY = k }
                .tapShield()
                .drawBehind {
                    val r = this.size.minDimension / 2
                    drawCircle(ring, r + 7 * density)
                    // the ring fills up while servers are compared; from the full ring the link sets off to the country
                    scene.inkFrame
                    if (scene.fill > .003f && !bad) {
                        val o = r + 3.6f * density; val box = Size(o * 2, o * 2); val at = Offset(r - o, r - o)
                        drawArc(t.primary, -90f, 360f * scene.fill, false, at, box, 1 - .45f * scene.on, Stroke(3.2f * density, cap = StrokeCap.Round))
                        if (busy && !MotionPrefs.reduced) rotate(scene.time * 300f % 360f) {
                            drawArc(if (t.isLight) t.primary else Color.White, -90f, 46f, false, at, box, if (scene.fill > .995f) .85f else .22f, Stroke(3.2f * density, cap = StrokeCap.Round))
                        }
                    }
                    drawCircle(Brush.verticalGradient(if (t.isLight) listOf(Color.White, t.surfaceContainerHighest) else listOf(t.surfaceContainerHighest, t.surfaceContainerHigh)), r)
                    if (!t.isLight) drawCircle(Brush.verticalGradient(listOf(Color.White.copy(alpha = .16f), Color.White.copy(alpha = .04f))), r - density / 2, style = Stroke(density))
                    if (lit > 0f) drawCircle(
                        if (t.isLight) Brush.radialGradient(listOf(lerp(t.primary, Color.White, .16f), t.primary), Offset(r, r * .7f), r * 1.3f)
                        else Brush.radialGradient(0f to Color.White, .16f to Color.White, .75f to lerp(t.primary, Color.White, .45f), 1f to lerp(t.primary, Color.White, .08f), center = Offset(r, r * .85f), radius = r * 1.15f),
                        r, alpha = lit,
                    )
                }
                .clip(CircleShape).clickable(src, null, role = Role.Button, onClick = onToggle).semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) { Icon(NexusIcons.Power, null, tint = ink, modifier = Modifier.size(size * .34f)) }
    }
}

/** Download speed under the ping: the last test, or what goes through right now. */
@Composable
private fun GlobeSpeed(value: Double?, busy: Boolean) {
    val t = NX.md3
    val k by animateFloatAsState((value ?: 0.0).toFloat(), if (MotionPrefs.reduced) androidx.compose.animation.core.snap() else tween(500), label = "nxOrbSpeed")
    val dim by animateFloatAsState(if (busy) .6f else 1f, tween(250), label = "nxOrbSpeedDim")
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.graphicsLayer { alpha = dim }) {
        Icon(NexusIcons.ArrowRight, null, tint = t.onSurface, modifier = Modifier.size(12.dp).graphicsLayer { rotationZ = 90f })
        Spacer(Modifier.width(3.dp))
        Text(
            String.format(Locale.getDefault(), if (k in .05f..9.95f) "%.1f" else "%.0f", k) + " " + stringResource(R.string.unit_mbps),
            fontSize = 13.sp, fontWeight = FontWeight.Bold, color = t.onSurface, maxLines = 1, softWrap = false, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun GlobeServerCard(s: GlobeHomeState, modifier: Modifier, onServer: () -> Unit, onMeasure: () -> Unit) {
    val t = NX.md3
    val on = s.status == VpnStatus.CONNECTED
    // on Auto the card names the country as soon as the comparison is over
    val any = s.isAuto && !on && (s.status != VpnStatus.CONNECTING || s.measuring) || s.selected == null
    val name = when { s.selected == null && !s.isAuto -> stringResource(R.string.choose_server); any -> stringResource(R.string.auto_server_title); else -> cleanServerName(s.selected!!.name) }
    // «Нидерланды LTE #3»: the number moves to the small line, so the country is never cut
    val lte = if (any) null else LteTail.find(name)
    val sub = stringResource(when { any -> R.string.globe_home_quick; s.selected != null && Store.isWlBypass(s.selected) -> R.string.globe_home_wl; s.isAuto -> R.string.auto_server_title; else -> R.string.globe_home_picked }) + (lte?.let { ", LTE " + it.groupValues[1] } ?: "")
    BoxWithConstraints(modifier.widthIn(max = 460.dp).fillMaxWidth().nexusPanel(RoundedCornerShape(28.dp))) {
        val narrow = maxWidth < 335.dp
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).fillMaxHeight().clickable(role = Role.Button, onClick = onServer).padding(start = if (narrow) 12.dp else 15.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!any) FlagBox(s.selected!!.name, size = 46.dp)
                else Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(t.primary), contentAlignment = Alignment.Center) { Icon(NexusIcons.Auto, null, tint = t.onPrimary, modifier = Modifier.size(23.dp)) }
                Spacer(Modifier.width(if (narrow) 10.dp else 13.dp))
                Column(Modifier.weight(1f)) {
                    Text(sub, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = t.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(lte?.let { name.substring(0, it.range.first) }?.ifBlank { null } ?: name, fontSize = if (narrow) 16.sp else 17.5.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.02).em, color = t.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            val src = remember { MutableInteractionSource() }
            val press = rememberPress(src)
            val label = stringResource(R.string.nexus_ping_now)
            val busy = s.selected != null && s.selected.id in s.pinging
            val low = if (on) 58.dp else 46.dp
            Box(
                Modifier.padding(start = 6.dp).height(low).graphicsLayer { val k = 1 - .05f * press.value; scaleX = k; scaleY = k }
                    .clip(RoundedCornerShape(16.dp)).background(if (t.isLight) t.surfaceContainerHighest else Color.White.copy(alpha = .09f))
                    .clickable(src, null, enabled = !busy && !s.speedTesting && s.selected != null, role = Role.Button, onClick = onMeasure).padding(horizontal = if (narrow) 9.dp else 12.dp).semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    NexusPing(s.selected?.pingMs ?: -1, busy, t.onSurface, false)
                    if (on) { Spacer(Modifier.height(5.dp)); GlobeSpeed(s.down, s.speedTesting) }
                }
            }
            // connected, the measurements need the room; the card itself still opens the list
            if (on) Spacer(Modifier.width(if (narrow) 8.dp else 9.dp)) else Box(Modifier.width(if (narrow) 34.dp else 42.dp).fillMaxHeight().clickable(role = Role.Button, onClick = onServer).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                Icon(NexusIcons.Next, null, tint = t.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ------------------------------------------------------------------------------------- the sheet

/** Sheet with three stops: closed, half, full. Follows the finger, also from inside the list. */
private class GlobeSheetState(start: Float, private val scope: kotlinx.coroutines.CoroutineScope) {
    /** Top edge, px. */
    var at by mutableFloatStateOf(start)
        private set
    private var run: Job? = null
    var closed = 0f; var half = 0f; var full = 0f
    var tall by mutableStateOf(false)
    var onOpen: (Boolean) -> Unit = {}

    fun drag(dy: Float): Float {
        run?.cancel()
        val was = at; at = (was + dy).coerceIn(full, closed)
        return at - was
    }
    fun settle(v: Float) {
        val aim = at + v * .16f
        val stop = listOf(full, half, closed).minBy { abs(it - aim) }
        go(stop, v)
    }
    fun go(stop: Float, v: Float = 0f) {
        if (stop == closed) { onOpen(false); tall = false } else tall = stop == full
        glide(stop, v)
    }
    fun glide(stop: Float, v: Float = 0f) {
        run?.cancel()
        if (MotionPrefs.reduced) at = stop
        else run = scope.launch { animate(at, stop, v, spring(.92f, 420f)) { x, _ -> at = x } }
    }
    val resting get() = at == full || at == half || at == closed

    val scroll = object : NestedScrollConnection {
        // the finger pulls the list up: the sheet opens to its full height first
        override fun onPreScroll(available: Offset, source: NestedScrollSource) =
            if (available.y < 0 && source == NestedScrollSource.UserInput && at > full) Offset(0f, drag(available.y)) else Offset.Zero
        // the list is at its top and the finger goes on down: the sheet follows it
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
            if (available.y > 0 && source == NestedScrollSource.UserInput) Offset(0f, drag(available.y)) else Offset.Zero
        override suspend fun onPreFling(available: Velocity): Velocity { if (resting) return Velocity.Zero; settle(available.y); return available }
    }
}

/** Previews open the sheet in full through this. */
internal val LocalSheetTall = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
private fun rememberGlobeSheet(closed: Float, half: Float, full: Float, open: Boolean, onOpen: (Boolean) -> Unit): GlobeSheetState {
    val scope = rememberCoroutineScope()
    val tall = LocalSheetTall.current
    val s = remember { GlobeSheetState(if (!open) closed else if (tall) full else half, scope).also { it.tall = open && tall } }
    s.closed = closed; s.half = half; s.full = full; s.onOpen = onOpen
    LaunchedEffect(open, closed, half, full) {
        val to = if (!open) closed else if (s.tall) full else half
        if (!open) s.tall = false
        if (s.at != to) s.glide(to)
    }
    return s
}

@Composable
private fun GlobeSheet(sheet: GlobeSheetState, s: GlobeHomeState, act: GlobeHomeActions, dockTop: Dp) {
    val visible by remember { androidx.compose.runtime.derivedStateOf { sheet.at < sheet.closed - 1f } }
    var hold by remember { mutableStateOf<HoldTarget?>(null) }
    if (!visible) return
    BackHandler(sheet.tall) { sheet.go(sheet.half) }
    val t = NX.md3
    val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    var category by rememberSaveable { mutableStateOf(ServerCategory.ALL) }
    val categoryNow by rememberUpdatedState(category)
    val list = rememberLazyListState()
    val pull = Modifier.draggable(rememberDraggableState { sheet.drag(it) }, Orientation.Vertical, onDragStopped = { sheet.settle(it) })
    Column(
        Modifier.fillMaxSize().offset { IntOffset(0, sheet.at.roundToInt()) }.tapShield()
            .clip(shape).background(if (t.isLight) t.surfaceContainerLow else t.surfaceContainerLow)
            .border(1.dp, Brush.verticalGradient(0f to (if (t.isLight) t.outlineVariant else Color.White.copy(alpha = .12f)), .12f to Color.Transparent), shape)
            // nothing under the sheet should take its taps
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
    ) {
        Column(pull) {
            val label = stringResource(if (sheet.tall) R.string.globe_sheet_less else R.string.globe_sheet_more)
            Box(
                Modifier.fillMaxWidth().height(26.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { act.onTick(); sheet.go(if (sheet.tall) sheet.half else sheet.full) }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(38.dp, 4.dp).background(t.onSurfaceVariant.copy(alpha = .45f), CircleShape)) }
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.servers_title), fontFamily = UnboundedFamily, fontSize = 23.sp, letterSpacing = (-.045).em, color = t.onSurface, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f).padding(start = 4.dp))
                val busy = s.pinging.isNotEmpty() || s.pingWait
                val refresh = stringResource(R.string.globe_ping_test)
                Box(
                    Modifier.size(44.dp).nexusCard(22.dp).clip(CircleShape).clickable(enabled = !s.pingWait && s.servers.isNotEmpty(), role = Role.Button, onClick = act.onPingAll).semantics { contentDescription = refresh },
                    contentAlignment = Alignment.Center,
                ) { if (busy) NxSpinner(21.dp, t.primary) else Icon(NexusIcons.RefreshCw, null, tint = t.primary, modifier = Modifier.size(20.dp)) }
            }
        }
        if (s.servers.isEmpty()) {
            Text(stringResource(R.string.empty_servers), color = t.onSurfaceVariant, fontSize = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 20.dp))
            return@Column
        }
        Box(Modifier.padding(horizontal = 16.dp)) { NexusCategories(category) { act.onTick(); category = it } }
        val picked = if (s.isAuto) Store.AUTO_SERVER_ID else s.selected?.id
        val (wl, wifi) = remember(s.servers, category) {
            s.servers.partition { Store.isWlBypass(it) }.let { (a, b) -> a.filter { category.accepts(it, true) } to b.filter { category.accepts(it, false) } }
        }
        val dock = dockTop
        // the sheet reaches below the screen by its own offset: the list keeps clear of the dock there
        val below = with(LocalDensity.current) { (if (sheet.tall) sheet.full else sheet.half).toDp() }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f).nestedScroll(sheet.scroll)
                .swipeCategories { dir -> ServerCategory.entries.let { all -> all[(all.indexOf(categoryNow) + dir).coerceIn(0, all.size - 1)] }.let { if (it != categoryNow) { act.onTick(); category = it } } }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val end = size.height - sheet.at - (dock - 8.dp).toPx(); val band = 40.dp.toPx()
                    drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), end - band, end), Offset(0f, end - band), Size(size.width, size.height - end + band), blendMode = BlendMode.DstIn)
                },
            state = list, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = dock + 26.dp + below),
        ) {
            item(key = "auto") {
                SheetRow(picked == Store.AUTO_SERVER_ID, first = true, stringResource(R.string.auto_server_title), s.best?.let { cleanServerName(it.name) }, Modifier, { act.onSelect(Store.AUTO_SERVER_ID); act.onTick() }, { ink, back ->
                    Box(Modifier.size(40.dp).background(back, CircleShape), contentAlignment = Alignment.Center) { Icon(NexusIcons.Auto, null, tint = ink, modifier = Modifier.size(20.dp)) }
                }) { }
            }
            for ((title, group) in listOf(R.string.wifi_category to wifi, R.string.wl_bypass_category to wl)) {
                if (group.isEmpty()) continue
                item(key = "h$title") { Text(stringResource(title), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = t.primary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.animateItem().padding(start = 10.dp, end = 10.dp, top = 18.dp, bottom = 8.dp)) }
                itemsIndexed(group, key = { _, it -> it.id }) { i, srv ->
                    SheetRow(srv.id == picked, first = i == 0, cleanServerName(srv.name), null, Modifier.animateItem().holdToMenu { act.onHold(); hold = HoldTarget(srv, it) }, { act.onTick(); act.onSelect(srv.id) }, { _, _ ->
                        FlagBox(srv.name, 40.dp, circle = true)
                    }) { on -> NexusPing(if (srv.id in s.freshPings) srv.pingMs else -1, srv.id in s.pinging, if (on) t.onPrimary else t.onSurfaceVariant, on) }
                }
            }
            if (wifi.isEmpty() && wl.isEmpty()) item(key = "none") { Text(stringResource(R.string.servers_cat_empty), color = t.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 24.dp)) }
        }
    }
    ServerHoldMenu(target = hold, onPick = { act.onTick(); act.onSelect(it.id) }, onPing = act.onPingOne, onDismiss = { hold = null })
}

/** Row of the sheet: a thin line above, a solid pill of the accent when chosen. */
@Composable
private fun SheetRow(
    on: Boolean, first: Boolean, name: String, sub: String?, modifier: Modifier, onClick: () -> Unit,
    mark: @Composable (Color, Color) -> Unit, tail: @Composable (Boolean) -> Unit,
) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    val press = rememberPress(src)
    val lit by animateFloatAsState(if (on) 1f else 0f, spring(.85f, 460f), label = "nxSheetRow")
    val ink = lerp(t.onSurface, t.onPrimary, lit.coerceIn(0f, 1f))
    Row(
        modifier.fillMaxWidth().height(60.dp)
            .drawBehind {
                val a = lit.coerceIn(0f, 1f)
                if (!first) drawRect((if (t.isLight) t.outlineVariant else Color.White.copy(alpha = .08f)).let { it.copy(alpha = it.alpha * (1 - a)) }, Offset(64 * density, 0f), Size(size.width - 78 * density, density))
                val r = androidx.compose.ui.geometry.CornerRadius(22 * density)
                if (press.value > 0f && a < 1f) drawRoundRect((if (t.isLight) t.primary else Color.White).copy(alpha = .07f * press.value.coerceIn(0f, 1f)), cornerRadius = r)
                if (a > 0f) drawRoundRect(t.primary, cornerRadius = r, alpha = a)
            }
            .selectable(on, src, null, role = Role.RadioButton, onClick = onClick).padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mark(if (on) t.primary else t.onSurface, if (on) t.onPrimary else t.surfaceContainerHighest)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ink.copy(alpha = .72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        tail(on)
    }
}

// ------------------------------------------------------------------------------------- still picture

/** The compact home in small, for the sandbox: the planet, flags and the button on it. */
@Composable
internal fun NexusGlobeStill(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current; val density = LocalDensity.current.density
    val t = NX.md3; val bg = NX.bg
    val look = remember(t, bg) { GlobeLook(t, bg) }
    val inspection = LocalInspectionMode.current
    BoxWithConstraints(modifier) {
        val r = min(maxWidth.value * .62f, maxHeight.value * .95f) * density
        var chart by remember { mutableStateOf(if (inspection) GlobeData.chart(ctx, r, density, 1280, false) else GlobeData.ready(r, density, 1280, false)) }
        if (!inspection && !Perf.plain) LaunchedEffect(r) { withContext(Dispatchers.Default) { GlobeData.chart(ctx, r, density, 1280, false) }?.let { chart = it } }
        val painter = remember { GlobePainter() }
        val turn = remember { GlobeTurn(24f, 26f) }
        Canvas(Modifier.fillMaxSize().clip(RoundedCornerShape(0.dp))) {
            painter.draw(this, ctx, look, chart, turn, size.width / 2, r + 10 * density, r, .55f, 0f, 0f, null, 9f, 1f, false)
        }
        val places = remember { listOf("DE" to (50f to 8.7f), "FI" to (60.2f to 25f), "NL" to (61.5f to 91f)) }
        val size = 20f
        for ((code, p) in places) {
            val v = remember { globeVec(p.first, p.second) }
            Box(Modifier.offset { IntOffset((constraints.maxWidth / 2 + turn.x(v[0], v[1], v[2]) * r - size / 2 * density).roundToInt(), (r + 10 * density - turn.y(v[0], v[1], v[2]) * r - size / 2 * density).roundToInt()) }.size(size.dp).clip(CircleShape)) { CountryFlag(code, size.dp) }
        }
        Box(Modifier.align(Alignment.TopCenter).offset(y = (maxHeight * .76f - 28.dp)).size(56.dp).drawBehind { drawCircle(lerp(bg, t.primary, .3f), this.size.minDimension / 2 + 4 * density) }.background(t.primary, CircleShape), contentAlignment = Alignment.Center) {
            Icon(NexusIcons.Power, null, tint = t.onPrimary, modifier = Modifier.size(24.dp))
        }
    }
}
