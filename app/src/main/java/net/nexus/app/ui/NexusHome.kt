package net.nexus.app.ui

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import android.graphics.Paint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import net.nexus.app.R
import net.nexus.app.data.Server
import net.nexus.app.vpn.VpnStatus
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Gap from the window's bottom edge to the NEXUS dock: the system bar, but never less than 14 dp. */
@Composable
internal fun nexusDockBottom(): Dp = max(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), 14.dp)

/** NEXUS.net in the brand letters, "VPN" spaced out under it. */
@Composable
internal fun NexusWordmark(size: TextUnit = 40.sp, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            buildAnnotatedString { append("NEXUS"); withStyle(SpanStyle(color = NX.md3.primary)) { append(".net") } },
            fontFamily = UnboundedFamily, fontSize = size, letterSpacing = (-.045).em, color = NX.md3.onSurface, maxLines = 1, softWrap = false,
            style = LocalTextStyle.current.copy(lineHeight = size),
        )
        Spacer(Modifier.height(9.dp))
        // the trailing letter space is balanced by the same padding on the left
        Text("VPN", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 9.7.sp, color = NX.md3.outline, maxLines = 1, modifier = Modifier.padding(start = 9.7.dp))
    }
}

/** Raised surface shared by the server block and the dock's keys: a violet-grey gradient with a lit top edge. */
internal fun Modifier.nexusPanel(shape: Shape, rim: Float = .24f): Modifier = composed {
    val t = NX.md3
    if (t.isLight) this.tapShield().clip(shape).background(Color.White).border(1.dp, t.primary.copy(alpha = .16f), shape)
    else this.tapShield().clip(shape)
        .background(Brush.verticalGradient(listOf(lerp(t.surfaceContainerHighest, t.primaryContainer, .32f), lerp(t.surfaceContainerHigh, t.primaryContainer, .16f))))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .18f), t.primary.copy(alpha = rim * .7f))), shape)
}

/**
 * Home screen of the NEXUS style: wordmark, a glass drop in a woven ring, the state, one server pill
 * with ping and speed. Only the drop takes taps, so the grid behind the ring can be played with.
 */
@Composable
internal fun NexusHome(
    status: VpnStatus, duration: String, selected: Server?, isAuto: Boolean, pingMs: Int, pinging: Boolean,
    speed: String?, speedTesting: Boolean, pressEffect: Boolean, navCompact: Boolean,
    onToggle: () -> Unit, onServer: () -> Unit, onPing: () -> Unit, onSpeed: () -> Unit,
) {
    val wide = LocalWideLayout.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // landscape phone: only the button and the state fit beside the server list
        val short = wide && maxHeight < 560.dp
        val dial = min(min(maxWidth * .77f, maxHeight * if (short) .6f else .36f), 330.dp)
        val word = min(maxWidth.value * .098f, 42f)
        val glass = LiquidBackdrop.supported
        var slot by remember { mutableStateOf(Offset.Zero) }
        val root = remember { floatArrayOf(0f, 0f) }
        val sway = remember { floatArrayOf(0f, 0f) }
        var seat by remember { mutableStateOf(Offset.Unspecified) }
        // The grid is laid out around the button. Tabs slide, so its place counts only once it has settled.
        LaunchedEffect(seat) {
            if (seat == Offset.Unspecified) return@LaunchedEffect
            if (NexusScene.dial != Offset.Unspecified) delay(350)
            NexusScene.dial = seat
        }
        // only when the VPN has just come on, not each time this page opens
        var before by remember { mutableStateOf(status) }
        LaunchedEffect(status) { if (status != before && status == VpnStatus.CONNECTED && pressEffect) NexusScene.splash(); before = status }
        val toneTarget = when (status) {
            VpnStatus.CONNECTED -> NX.md3.primary
            VpnStatus.CONNECTING -> NX.yellow
            VpnStatus.ERROR -> NX.red
            VpnStatus.DISCONNECTED -> NX.md3.outline
        }
        val tone by animateColorAsState(toneTarget, tween(500), label = "nxTone")

        Column(
            Modifier.fillMaxSize()
                .onGloballyPositioned { val p = it.positionInRoot(); root[0] = p.x; root[1] = p.y }
                .then(if (glass) Modifier.liquidHomeSource() else Modifier)
                .statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!short) {
                Spacer(Modifier.height(min(this@BoxWithConstraints.maxHeight * .026f, 24.dp)))
                NexusWordmark(word.sp, Modifier.crumbly())
            }
            Spacer(Modifier.weight(1.1f))
            Box(
                Modifier.size(dial).onGloballyPositioned {
                    val p = it.positionInRoot()
                    slot = Offset(p.x - root[0], p.y - root[1])
                    seat = p + Offset(it.size.width / 2f, it.size.height / 2f)
                    NexusScene.dialSize = it.size.width.toFloat()
                },
                contentAlignment = Alignment.Center,
            ) {
                NexusRing(status, tone, Modifier.fillMaxSize().crumbly(), sway, splashes = true)
                if (!glass) NexusFlatDrop(status, dial * .59f, tone, pressEffect, onToggle)
            }
            Spacer(Modifier.height(18.dp))
            NexusState(status, duration, Modifier.crumbly())
            Spacer(Modifier.weight(1f))
            if (!short) NexusServerPill(
                status == VpnStatus.CONNECTED, selected, isAuto, pingMs, pinging, speed, speedTesting, onServer, onPing, onSpeed,
                Modifier.crumbly().onGloballyPositioned { NexusScene.floor = it.positionInRoot().y },
            )
            Spacer(Modifier.height(nexusDockBottom() + if (wide) 10.dp else if (navCompact) 92.dp else 100.dp))
        }

        if (glass) Box(
            Modifier.offset { IntOffset(slot.x.toInt(), slot.y.toInt()) }.size(dial).crumbly(),
            contentAlignment = Alignment.Center,
        ) {
            val sign by animateColorAsState(
                when (status) {
                    VpnStatus.CONNECTED -> Color.White
                    VpnStatus.CONNECTING -> NX.yellow
                    VpnStatus.ERROR -> NX.red
                    VpnStatus.DISCONNECTED -> NX.md3.onSurfaceVariant
                }, tween(350), label = "nxSign",
            )
            LiquidDropButton(
                status = status, buttonSize = dial * .7024f, iconTint = sign, pressEffect = pressEffect,
                kind = DropKind.NEXUS, source = LiquidBackdrop.home, tone = tone, body = nexusBody(), sway = sway,
                label = toggleLabel(status), onClick = onToggle,
            )
        }
    }
}

@Composable
private fun toggleLabel(status: VpnStatus) =
    stringResource(if (status == VpnStatus.CONNECTED || status == VpnStatus.CONNECTING) R.string.nexus_turn_off else R.string.nexus_turn_on)

/** The deep violet the drop fills with while connected; a grey theme keeps a grey drop. */
@Composable
private fun nexusBody(): Color {
    val t = NX.md3
    return remember(t) { if (t.isLight) t.primary else t.primary.toOklch().let { oklch(.4f, (it[1] * if (it[1] < .055f) 1.05f else 1.95f).coerceAtMost(.22f), it[2]) } }
}

@Composable
private fun NexusState(status: VpnStatus, duration: String, modifier: Modifier) {
    val color by animateColorAsState(
        when (status) {
            VpnStatus.CONNECTED -> NX.md3.primary
            VpnStatus.CONNECTING -> NX.yellow
            VpnStatus.ERROR -> NX.red
            VpnStatus.DISCONNECTED -> NX.md3.onSurface
        }, tween(400), label = "nxState",
    )
    Column(modifier.height(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(
            status, label = "nxStateText", contentAlignment = Alignment.TopCenter,
            transitionSpec = { (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220))) togetherWith (slideOutVertically(tween(120)) { -it / 3 } + fadeOut(tween(100))) using null },
        ) { s ->
            Text(
                stringResource(
                    when (s) {
                        VpnStatus.CONNECTED -> R.string.status_connected
                        VpnStatus.CONNECTING -> R.string.status_connecting
                        VpnStatus.ERROR -> R.string.status_error
                        VpnStatus.DISCONNECTED -> R.string.status_disconnected
                    }
                ),
                fontFamily = UnboundedFamily, fontSize = 23.sp, letterSpacing = (-.04).em, color = color, maxLines = 1,
            )
        }
        AnimatedVisibility(status == VpnStatus.CONNECTED, enter = fadeIn(tween(250)) + expandVertically(), exit = fadeOut(tween(150)) + shrinkVertically()) {
            Text(
                duration, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = NX.md3.onSurfaceVariant, maxLines = 1,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            )
        }
    }
}

// ------------------------------------------------------------------------------------- server pill

@Composable
internal fun NexusServerPill(
    on: Boolean, selected: Server?, isAuto: Boolean, pingMs: Int, pinging: Boolean, speed: String?, speedTesting: Boolean,
    onServer: () -> Unit, onPing: () -> Unit, onSpeed: () -> Unit, modifier: Modifier = Modifier,
) {
    val any = isAuto && !on || selected == null
    val name = when {
        selected == null && !isAuto -> stringResource(R.string.choose_server)
        any -> stringResource(R.string.auto_server_title)
        else -> cleanServerName(selected!!.name)
    }
    val ping = if (pingMs > 0) "$pingMs ${stringResource(R.string.unit_ms)}" else "—"
    BoxWithConstraints(
        modifier.widthIn(max = 420.dp).fillMaxWidth().height(80.dp)
            .shadow(10.dp, CircleShape, ambientColor = Color.Black.copy(alpha = .5f), spotColor = Color.Black.copy(alpha = .5f))
            .nexusPanel(CircleShape)
    ) {
        val narrow = maxWidth < 368.dp
        val key = if (narrow) 44.dp else 48.dp; val gap = if (narrow) 6.dp else 8.dp; val edge = if (narrow) 13.dp else 16.dp
        // The arrow and the two keys have their own fixed places and only fade: nothing in the pill is pushed aside
        val keys by animateFloatAsState(if (on) 1f else 0f, tween(220), label = "nxPillKeys")
        val src = remember { MutableInteractionSource() }
        val press = rememberPress(src)
        val flash = if (NX.isLightTheme) NX.md3.primary else Color.White
        Box(
            Modifier.fillMaxSize().drawBehind { val p = press.value.coerceIn(0f, 1f); if (p > 0f) drawRect(flash.copy(alpha = .09f * p)) }
                .clickable(src, null, role = Role.Button, onClick = onServer),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Row(
                Modifier.fillMaxSize().padding(start = if (narrow) 14.dp else 17.dp, end = if (on) key * 2 + gap + edge + 8.dp else 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(if (any) null else selected, label = "nxFlag", contentKey = { it?.id }, transitionSpec = { (fadeIn(tween(200)) + scaleIn(tween(240), .7f)) togetherWith (fadeOut(tween(140)) + scaleOut(tween(140), .7f)) using null }) { s ->
                    if (s != null) FlagBox(s.name, size = 46.dp)
                    else Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(NX.md3.primary), contentAlignment = Alignment.Center) {
                        Icon(NexusIcons.Auto, null, tint = NX.md3.onPrimary, modifier = Modifier.size(23.dp))
                    }
                }
                Spacer(Modifier.width(if (narrow) 10.dp else 13.dp))
                Column(Modifier.weight(1f)) {
                    AnimatedContent(name, label = "nxServer", transitionSpec = { (slideInVertically(tween(220)) { it / 3 } + fadeIn(tween(200))) togetherWith (slideOutVertically(tween(100)) { -it / 4 } + fadeOut(tween(90))) using null }) {
                        FitText(it, if (narrow) 16.5f else 18f, 14f, FontWeight.Bold, NX.md3.onSurface, letterSpacing = (-.02).em)
                    }
                    val sub = when {
                        any -> stringResource(R.string.auto_server_desc)
                        on && speed != null -> "$ping · $speed"
                        on && isAuto && !narrow -> "${stringResource(R.string.nexus_auto)} · $ping"
                        on -> ping
                        else -> stringResource(R.string.nexus_server)
                    }
                    Text(
                        sub, fontSize = if (narrow) 13.sp else 14.sp, fontWeight = FontWeight.Medium, color = NX.md3.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    )
                }
            }
            if (keys < 1f) Icon(NexusIcons.Next, null, tint = NX.md3.onSurfaceVariant, modifier = Modifier.padding(end = 20.dp).size(20.dp).graphicsLayer { alpha = 1 - keys })
            if (keys > 0f) Row(
                // a touch between the keys is a missed key, not a tap on the server
                Modifier.graphicsLayer { alpha = keys }.then(if (on) Modifier.pointerInput(Unit) { detectTapGestures { } } else Modifier).padding(end = edge),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                RoundAction(NexusIcons.Ping, stringResource(R.string.nexus_ping_now), key, pinging, on, onPing)
                RoundAction(NexusIcons.Speed, stringResource(R.string.nexus_speed_now), key, speedTesting, on, onSpeed)
            }
        }
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, size: Dp, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) .9f else 1f, spring(.5f, 500f), label = "nxAction")
    Box(
        Modifier.size(size).graphicsLayer { scaleX = s; scaleY = s }.clip(CircleShape).background(NX.md3.primary)
            .clickable(src, null, enabled = enabled, role = Role.Button) { if (!busy) onClick() }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (busy) NxSpinner(22.dp, NX.md3.onPrimary)
        else Icon(icon, null, tint = NX.md3.onPrimary, modifier = Modifier.size(24.dp))
    }
}

// ------------------------------------------------------------------------------------- the ring

/** Radius, width, flow, brightness, turning of the light, how much of the ring stays in the dark. */
private class RingPose(val r: Float, val w: Float, val speed: Float, val a: Float, val turn: Float, val cut: Float)

private fun ringPose(s: VpnStatus) = when (s) {
    VpnStatus.DISCONNECTED -> RingPose(109f, 9f, .35f, .6f, .15f, .35f)
    VpnStatus.CONNECTING -> RingPose(116f, 17f, 3.6f, 1f, 4.6f, .95f)
    VpnStatus.CONNECTED -> RingPose(122f, 21f, .9f, 1.25f, .45f, .45f)
    VpnStatus.ERROR -> RingPose(111f, 13f, .12f, .85f, .1f, .35f)
}

/** Ring woven of 34 thin threads around the drop; a light travels along them. */
@Composable
internal fun NexusRing(status: VpnStatus, color: Color, modifier: Modifier = Modifier, sway: FloatArray? = null, splashes: Boolean = false, live: Boolean = true) {
    val goal by rememberUpdatedState(ringPose(status))
    val ink by rememberUpdatedState(color)
    val density = LocalDensity.current.density
    val art = remember(density) { RingArt(ringPose(status), density) }
    val prism = animateFloatAsState(prismShare(status), tween(900), label = "nxRingPrism")
    val day = NX.isLightTheme
    var frame by remember { mutableLongStateOf(0L) }
    val seen = remember { intArrayOf(NexusScene.splash) }
    LaunchedEffect(if (splashes) NexusScene.splash else 0) { if (splashes && NexusScene.splash != seen[0] && !MotionPrefs.reduced) art.age = 0f; seen[0] = NexusScene.splash }
    if (live) LaunchedEffect(art) {
        var last = withFrameNanos { it }
        while (true) {
            val t = withFrameNanos { it }
            if (!NexusClock.due(t)) continue
            art.step(goal, ((t - last) / 1e9f).coerceIn(0f, .05f)); last = t
            if (MotionPrefs.reduced) { frame = t; val was = goal; snapshotFlow { goal }.first { it !== was }; continue }
            art.prism = prism.value
            art.weave(ink.toArgb())
            frame = t
        }
    }
    Canvas(modifier.onSizeChanged { art.box = min(it.width, it.height).toFloat() }.graphicsLayer {
        frame
        if (sway != null) { translationX = sway[0] * .35f; translationY = sway[1] * .35f }
    }) {
        frame
        art.prism = prism.value; art.day = day
        art.draw(this, ink)
    }
}

private class RingArt(first: RingPose, private val density: Float) {
    private var r = first.r; private var w = first.w; private var vr = 0f; private var vw = 0f
    private var speed = first.speed; private var a = first.a; private var turnV = first.turn; private var cut = first.cut
    private var time = 0f; private var turn = 0f
    var age = 9f
    var box = 0f
    var prism = 0f; var day = false
    private val spare = arrayOf(RingMesh(if (Perf.low) 20 else 34, if (Perf.low) 90 else 132), RingMesh(if (Perf.low) 20 else 34, if (Perf.low) 90 else 132))
    private var shown = spare[0]
    private var ready = false
    private var inkShown = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = android.graphics.Path()

    fun step(to: RingPose, dt: Float) {
        if (MotionPrefs.reduced) { r = to.r; w = to.w; speed = to.speed; a = to.a; turnV = to.turn; cut = to.cut; ready = false; return }
        repeat(4) { val h = dt / 4; vr += ((to.r - r) * 130 - vr * 13) * h; r += vr * h; vw += ((to.w - w) * 130 - vw * 13) * h; w += vw * h }
        val k = min(1f, dt * 5)
        speed += (to.speed - speed) * k; a += (to.a - a) * k; turnV += (to.turn - turnV) * k; cut += (to.cut - cut) * k
        time += dt * speed; turn += dt * turnV; age += dt
    }

    /** Works out the next frame off the UI thread; the one on the screen stays untouched meanwhile. */
    suspend fun weave(ink: Int) {
        if (box <= 0f) return
        val next = if (shown === spare[0]) spare[1] else spare[0]
        withContext(Dispatchers.Default) { fill(next, ink) }
        shown = next; inkShown = ink; ready = true
    }

    private fun fill(m: RingMesh, ink: Int) = m.update(box, density, r, w, a, cut, time, turn, age, ink, prism, day)

    fun draw(scope: DrawScope, color: Color) = with(scope) {
        val ink = color.toArgb()
        // the first frame, a still ring and a ring without motion are worked out here
        if (!ready || inkShown != ink && MotionPrefs.reduced) { box = min(size.width, size.height); fill(shown, ink); inkShown = ink; ready = true }
        drawIntoCanvas { c ->
            val g = c.nativeCanvas; val m = shown
            g.save(); g.translate(size.width / 2, size.height / 2)
            if (meshes(g)) {
                paint.style = Paint.Style.FILL; paint.color = -1
                g.drawVertices(android.graphics.Canvas.VertexMode.TRIANGLES, m.xy.size, m.xy, 0, null, 0, m.colors, 0, m.index, 0, m.index.size, paint)
            } else {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = m.stroke
                for (j in 0 until m.lines) {
                    path.rewind()
                    for (i in 0 until m.steps) { val n = m.at(j, i) * 2; if (i == 0) path.moveTo(m.xy[n], m.xy[n + 1]) else path.lineTo(m.xy[n], m.xy[n + 1]) }
                    path.close()
                    paint.color = m.colors[m.at(j, m.steps * 2 / 5)]
                    g.drawPath(path, paint)
                }
            }
            g.restore()
        }
    }
}

/**
 * The ring as one mesh: every thread is a tent-shaped ribbon (clear, solid, clear), the travelling
 * light is in the vertex colours. Drawn with a single call; as strokes it was ~4500 separate paths a frame.
 */
internal class RingMesh(val lines: Int, val steps: Int) {
    private val row = (steps + 1) * 3
    val xy = FloatArray(lines * row * 2)
    val colors = IntArray(lines * row)
    val index = ShortArray(lines * steps * 12)
    var stroke = 1f; private set
    private val step = 2 * PI.toFloat() / steps
    private val cosT = FloatArray(steps + 1) { cos(it * step) }
    private val sinT = FloatArray(steps + 1) { sin(it * step) }
    private val light = FloatArray(steps + 1)
    private val hue = IntArray(steps + 1); private val base = FloatArray(3); private val mixed = FloatArray(3)
    private val c2 = FloatArray(steps + 1); private val s2 = FloatArray(steps + 1)
    private val c3 = FloatArray(steps + 1); private val s3 = FloatArray(steps + 1)

    init {
        var n = 0
        for (j in 0 until lines) for (i in 0 until steps) {
            val k = j * row + i * 3
            for (e in 0..1) {
                index[n++] = (k + e).toShort(); index[n++] = (k + e + 3).toShort(); index[n++] = (k + e + 1).toShort()
                index[n++] = (k + e + 1).toShort(); index[n++] = (k + e + 3).toShort(); index[n++] = (k + e + 4).toShort()
            }
        }
    }

    /** Vertex on the middle of thread [j] at step [i]. */
    fun at(j: Int, i: Int) = j * row + i * 3 + 1

    fun update(box: Float, density: Float, r: Float, w: Float, a: Float, cut: Float, time: Float, turn: Float, age: Float, ink: Int, prism: Float = 0f, day: Boolean = false) {
        val u = box / 300f
        val half = max(.75f * u, density * .7f); stroke = half
        val tau = 2 * PI.toFloat()
        // the same for all threads at one angle: the sines are split so the inner loop only multiplies
        for (i in 0..steps) {
            val t = if (i == steps) 0f else i * step
            val wide = w * (.68f + .32f * sin(t + time * .4f + 1))
            val p2 = 2 * t + time * .55f + .7f * sin(t - time * .3f); val p3 = 3 * t - time * .7f
            c2[i] = wide * cos(p2); s2[i] = wide * sin(p2)
            c3[i] = w * .2f * cos(p3); s3[i] = w * .2f * sin(p3)
            var at = ((t - turn + 1.9f) / tau) % 1f; if (at < 0) at += 1f
            light[i] = 1 - cut * when { at < .3f -> 1 - at / .3f; at < .42f -> 0f; at < .72f -> (at - .42f) / .3f; else -> 1f }
        }
        val plain = ink and 0xFFFFFF
        if (prism > .01f) for (e in 0..2) { val v = ((ink shr (16 - 8 * e)) and 255) / 255f; base[e] = v * v }
        for (i in 0..steps) hue[i] = if (prism <= .01f) plain else {
            shimmer(mixed, base, (if (i == steps) 0 else i) / steps.toFloat() + turn * .1f, prism * .6f, day)
            var c = 0
            for (e in 0..2) c = (c shl 8) or (kotlin.math.sqrt(mixed[e]) * 255f + .5f).toInt().coerceIn(0, 255)
            c
        }
        val inkA = (ink ushr 24) / 255f
        for (j in 0 until lines) {
            val v = j / (lines - 1f)
            val late = max(0f, age - v * .16f)
            val push = if (age > 3f) 0f else 15f * sin(min(1f, late / .75f) * PI.toFloat()) * exp(-late * 1.6f)
            val alpha = min(1f, a * (.2f + .62f * sin(PI.toFloat() * (.08f + v * .84f)))) * inkA * 255f
            val cv = cos(v * 2.9f); val sv = sin(v * 2.9f); val cw = cos(v * 2); val sw = sin(v * 2)
            for (i in 0..steps) {
                val rr = min(149f, r + push + c2[i] * cv - s2[i] * sv + s3[i] * cw + c3[i] * sw) * u
                val n = j * row + i * 3; val x = cosT[i]; val y = sinT[i]
                xy[n * 2] = x * (rr - half); xy[n * 2 + 1] = y * (rr - half)
                xy[n * 2 + 2] = x * rr; xy[n * 2 + 3] = y * rr
                xy[n * 2 + 4] = x * (rr + half); xy[n * 2 + 5] = y * (rr + half)
                val rgb = hue[i]
                colors[n] = rgb; colors[n + 2] = rgb
                colors[n + 1] = ((alpha * light[i]).toInt().coerceIn(0, 255) shl 24) or rgb
            }
        }
    }
}

// ------------------------------------------------------------------------------------- drops without the shader

private fun DrawScope.stillDrop(on: Float, body: Color, top: Color, bottom: Color, light: Color) {
    val r = size.minDimension / 2f
    drawCircle(Brush.verticalGradient(listOf(lerp(top, body, on), lerp(bottom, body, on * .85f))))
    drawCircle(Brush.radialGradient(0f to Color.Transparent, .72f to Color.Transparent, 1f to light.copy(alpha = .42f), center = center - Offset(0f, r * .22f), radius = r * 1.18f))
    drawCircle(
        Brush.linearGradient(listOf(Color.White.copy(alpha = .75f), Color.White.copy(alpha = .06f), Color.White.copy(alpha = .3f)), Offset(r * .4f, 0f), Offset(r * 1.6f, r * 2)),
        radius = r - density * .6f, style = Stroke(density * 1.2f),
    )
}

/** Drop for Android 8-12 and weak phones: painted glass, same size and press, no refraction. */
@Composable
private fun NexusFlatDrop(status: VpnStatus, size: Dp, tone: Color, pressEffect: Boolean, onToggle: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) .92f else 1f, spring(.45f, 420f), label = "nxFlat")
    val on by animateFloatAsState(if (status == VpnStatus.CONNECTED) 1f else 0f, tween(450), label = "nxFlatOn")
    val body = nexusBody(); val t = NX.md3
    val label = toggleLabel(status)
    Box(
        Modifier.size(size).graphicsLayer { scaleX = s; scaleY = s }.clip(CircleShape)
            .clickable(src, null, role = Role.Button) {
                if (pressEffect && (status == VpnStatus.DISCONNECTED || status == VpnStatus.ERROR)) NexusScene.splash()
                onToggle()
            }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) { stillDrop(on, body, t.surfaceContainerHighest, t.surfaceContainer, tone) }
        Icon(
            NexusIcons.Power, null, modifier = Modifier.size(size * .364f),
            tint = when (status) { VpnStatus.CONNECTED -> Color.White; VpnStatus.CONNECTING -> NX.yellow; VpnStatus.ERROR -> NX.red; else -> t.onSurfaceVariant },
        )
    }
}

/** The button as a small mark: a drop of [r] in a few woven threads, for theme tiles. */
internal fun DrawScope.nexusOrbMark(c: Offset, r: Float, color: Color) {
    drawCircle(color, r * .86f, c)
    for (i in 0..3) {
        val k = r * (1.2f + i * .045f); val d = r * .07f * (i - 1.5f)
        drawOval(color.copy(alpha = .75f - i * .12f), Offset(c.x - k - d, c.y - k + d), androidx.compose.ui.geometry.Size((k + d) * 2, (k - d) * 2), style = Stroke(density * .8f))
    }
}

/** The connected button as a still picture, for the settings. */
@Composable
internal fun NexusOrbStill(size: Dp, color: Color = NX.md3.primary, live: Boolean = false) {
    val body = nexusBody(); val t = NX.md3
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        NexusRing(VpnStatus.CONNECTED, color, Modifier.fillMaxSize(), live = live)
        Canvas(Modifier.size(size * .59f)) { stillDrop(1f, body, t.surfaceContainerHighest, t.surfaceContainer, color) }
        Icon(NexusIcons.Power, null, tint = Color.White, modifier = Modifier.size(size * .215f))
    }
}
