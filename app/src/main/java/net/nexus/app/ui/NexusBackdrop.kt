package net.nexus.app.ui

import android.graphics.Paint
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import net.nexus.app.vpn.VpnState
import net.nexus.app.vpn.VpnStatus
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** What the NEXUS background needs to know about the screen in front of it. */
internal object NexusScene {
    /** The home tab is open: the background plays at full strength, elsewhere it goes quiet. */
    var home by mutableStateOf(true)

    /** The compact home is open: the planet takes the place of the wave and the grid there. */
    var globe by mutableStateOf(false)

    /** The credits are open: the wave rises behind the names. */
    var stage by mutableStateOf(false)

    /** Centre (root px) and size of the button's box: the grid is laid out around it. */
    var dial by mutableStateOf(Offset.Unspecified)
    var dialSize by mutableStateOf(0f)

    /** Top of the server block (root px); cells go quiet behind it. */
    var floor by mutableStateOf(Float.MAX_VALUE)

    /** Counts splashes: turning the VPN on makes the ring jump and sends a splash along the wave. */
    var splash by mutableIntStateOf(0)
        private set

    fun splash() { splash++ }
}

private class Glide(var x: Float) {
    var v = 0f
    fun step(to: Float, k: Float, z: Float, dt: Float) { v += ((to - x) * k - v * z) * dt; x += v * dt }
}

/**
 * Background of the NEXUS style: a glow behind the button and, by choice, a woven wave ([grid] = false)
 * or a grid that pulses from the touched cell and lights up around the button once connected.
 * [level] 1..5 is its brightness, 0 leaves the glow alone.
 */
@Composable
fun NexusBackdrop(grid: Boolean, level: Int, modifier: Modifier = Modifier) {
    val status by VpnState.status.collectAsStateWithLifecycle()
    val tones = NX.md3
    val light = NX.isLightTheme
    val home = NexusScene.home
    val glow by animateFloatAsState(if (!home || NexusScene.globe) .10f else if (status == VpnStatus.CONNECTED) .34f else .20f, tween(700), label = "nxGlow")
    val glowColor by animateColorAsState(
        when (status) {
            VpnStatus.CONNECTING -> NX.yellow
            VpnStatus.ERROR -> NX.red
            else -> remember(tones) { tones.primary.toOklch().let { oklch(if (light) .7f else .5f, (it[1] * 2f).coerceAtMost(.24f), it[2]) } }
        }, tween(500), label = "nxGlowColor",
    )
    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        val c = NexusScene.dial.takeIf { it != Offset.Unspecified } ?: Offset(size.width / 2, size.height * .4f)
        val r = min(size.width * .75f, size.height * .6f)
        drawCircle(Brush.radialGradient(listOf(glowColor.copy(alpha = glow), Color.Transparent), c, r), r, c)
    }
    val art by animateFloatAsState(if (NexusScene.globe && home) 0f else 1f, tween(350), label = "nxArt")
    if (level > 0 && art > .01f) {
        val shown = if (art < 1f) modifier.graphicsLayer { alpha = art } else modifier
        if (grid) PulsingGrid(status, level, shown) else WovenWave(status, level, shown)
    }
}

// ------------------------------------------------------------------------------------- the rainbow of the Prism theme

private const val HUES = 60
private val rainbowDark = Array(HUES) { Color.hsv(it * 360f / HUES, .55f, 1f).linear() }
private val rainbowDay = Array(HUES) { Color.hsv(it * 360f / HUES, .7f, .72f).linear() }

/** [base] with [k] of the rainbow in it, at [turn] of the colour circle; everything is squared rgb. */
internal fun shimmer(out: FloatArray, base: FloatArray, turn: Float, k: Float, day: Boolean) {
    val c = (if (day) rainbowDay else rainbowDark)[(((turn % 1f) + 1f) % 1f * HUES).toInt().coerceAtMost(HUES - 1)]
    for (i in 0..2) out[i] = base[i] + (c[i] - base[i]) * k
}

/** [base] with [k] of the rainbow in it, once round the circle: for sweep gradients. */
internal fun rainbowAround(base: Color, k: Float, light: Boolean): List<Color> =
    List(13) { androidx.compose.ui.graphics.lerp(base, Color.hsv(it % 12 * 30f, if (light) .7f else .5f, if (light) .75f else 1f), k) }

/** How much of it the wave and the ring show; connecting and an error keep their own colour. */
internal fun prismShare(status: VpnStatus) = when { !NX.prism -> 0f; status == VpnStatus.CONNECTED -> 1f; status == VpnStatus.DISCONNECTED -> .12f; else -> 0f }

// ------------------------------------------------------------------------------------- the wave

private const val COLS = 40
private const val ROWS = 36

/**
 * The woven wave of the site's first screen: a sheet of cloth seen from the side, 72 threads over a
 * soft fill. One mesh, computed once per frame and drawn with a single call.
 */
internal class WaveMesh(ribs: Int) {
    private val fabric = (COLS + 1) * (ROWS + 1)
    private val threads = ribs
    private val count = fabric + threads * (COLS + 1) * 3
    val xy = FloatArray(count * 2)
    val colors = IntArray(count)
    val index: ShortArray
    private val height = FloatArray(fabric)
    private val shade = FloatArray(fabric)
    private val px = FloatArray(fabric)
    private val deepAt = FloatArray(3); private val hiAt = FloatArray(3)

    init {
        val i = ArrayList<Short>(COLS * ROWS * 6 + threads * COLS * 12)
        fun quad(a: Int, b: Int, c: Int, d: Int) { i += a.toShort(); i += b.toShort(); i += c.toShort(); i += b.toShort(); i += d.toShort(); i += c.toShort() }
        for (r in 0 until ROWS) for (c in 0 until COLS) { val k = r * (COLS + 1) + c; quad(k, k + 1, k + COLS + 1, k + COLS + 2) }
        for (t in 0 until threads) for (c in 0 until COLS) {
            val k = fabric + (t * (COLS + 1) + c) * 3
            quad(k, k + 3, k + 1, k + 4); quad(k + 1, k + 4, k + 2, k + 5)
        }
        index = i.toShortArray()
    }

    fun update(w: Float, h: Float, density: Float, time: Float, wy: Float, wh: Float, glow: Float, hit: Float, deep0: FloatArray, hi0: FloatArray, day: Boolean, prism: Float) {
        val deep = if (prism > .01f) deepAt else deep0; val hi = if (prism > .01f) hiAt else hi0
        fun tint(u: Float, v: Float) {
            if (prism <= .01f) return
            val turn = u * .85f + v * .3f + time * .02f
            shimmer(deepAt, deep0, turn, prism * .55f, day); shimmer(hiAt, hi0, turn, prism * .85f, day)
        }
        val wide = max(w, 520f * density)
        val left = (w - wide) / 2
        val tall = h * wh
        val splash = if (hit < 4f) exp(-hit * 1.9f) * (hit / .12f).coerceIn(0f, 1f) else 0f
        for (r in 0..ROWS) {
            val v = r / ROWS.toFloat()
            val s1 = v * 3.1f; val s2 = v * 4.8f; val s3 = v * 4f + time * .17f; val s4 = v * 2.7f
            for (c in 0..COLS) {
                val u = (c / COLS.toFloat() - .5f) * (1.26f - .26f * v) + .5f
                val k = u * 6.2f + time * .24f
                val front = .12f + .15f * sin(k + s1) + .13f * cos(k * .59f - s2)
                val ridge = .29f * sin(s3 + u * 3.6f) + .12f * cos(k + s4)
                val lift = max(u, 0f)
                var y = .07f + v * .23f + front * (1 - v) + ridge * v + .4f * lift * lift * lift
                if (splash > .002f) {
                    val d = abs(u - .5f); val e = d * 3.4f - hit * 1.9f
                    y += .15f * sin(d * 17f - hit * 11f) * splash * exp(-e * e)
                }
                val n = r * (COLS + 1) + c
                px[n] = u; height[n] = y
            }
        }
        for (r in 0..ROWS) {
            val v = r / ROWS.toFloat()
            val r0 = max(r - 1, 0); val r1 = min(r + 1, ROWS)
            for (c in 0..COLS) {
                val n = r * (COLS + 1) + c
                val c0 = max(c - 1, 0); val c1 = min(c + 1, COLS)
                val a = r * (COLS + 1) + c0; val b = r * (COLS + 1) + c1
                val p = r0 * (COLS + 1) + c; val q = r1 * (COLS + 1) + c
                val du = (c1 - c0) / COLS.toFloat(); val dv = (r1 - r0) / ROWS.toFloat()
                val ux = (px[b] - px[a]) / du; val hu = (height[b] - height[a]) / du
                val uv = (px[q] - px[p]) / dv; val hv = (height[q] - height[p]) / dv
                var nx = -.65f * hu; var ny = .65f * ux; var nz = ux * hv - hu * uv
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f) * if (nz < 0) -1f else 1f
                nx /= len; ny /= len; nz /= len
                val l = (1 - nz) * (1 - nz)
                val q5 = (nx * -.343f + ny * .908f + nz * .242f).coerceAtLeast(0f); val s = q5 * q5 * q5 * q5 * q5
                shade[n] = l
                val fade = fade(v) * edge(px[n]) * glow
                xy[n * 2] = left + px[n] * wide; xy[n * 2 + 1] = h * wy + tall * (.5f - height[n])
                val m = l * .68f + s * .32f
                tint(px[n], v)
                colors[n] = if (day) argb(fade * l * .16f, hi, deep, .35f) else argb(fade * (.34f + l * .5f), deep, .05f + .67f * m)
            }
        }
        // threads: a tent-shaped ribbon (clear, solid, clear) gives a smooth line without MSAA
        val half = 1.1f * density.coerceAtLeast(1f) * .62f
        for (t in 0 until threads) {
            val v = (t + .5f) / threads
            val row = v * ROWS; val r = row.toInt().coerceAtMost(ROWS - 1); val f = row - r
            val fv = fade(v)
            for (c in 0..COLS) {
                val a = r * (COLS + 1) + c; val b = a + COLS + 1
                val u = px[a] + (px[b] - px[a]) * f
                val x = left + u * wide
                val y = h * wy + tall * (.5f - (height[a] + (height[b] - height[a]) * f))
                val l = shade[a] + (shade[b] - shade[a]) * f
                val n = fabric + (t * (COLS + 1) + c) * 3
                xy[n * 2] = x; xy[n * 2 + 1] = y - half
                xy[n * 2 + 2] = x; xy[n * 2 + 3] = y
                xy[n * 2 + 4] = x; xy[n * 2 + 5] = y + half
                tint(u, v)
                val alpha = fv * edge(u) * glow * if (day) .5f else .28f + .55f * l
                val solid = if (day) argb(alpha, hi, deep, .35f) else argb(alpha, hi, 1f)
                colors[n] = solid and 0xFFFFFF; colors[n + 1] = solid; colors[n + 2] = solid and 0xFFFFFF
            }
        }
    }

    private fun fade(v: Float) = smooth(0f, .32f, v) * (1 - smooth(.76f, 1f, v))
    private fun edge(u: Float) = .35f + .65f * smooth(-.05f, .8f, u)
    private fun byte(v: Float) = (v * 255f + .5f).toInt().coerceIn(0, 255)
    private fun argb(a: Float, c: FloatArray, k: Float) =
        (byte(a) shl 24) or (byte(sqrt(c[0] * k)) shl 16) or (byte(sqrt(c[1] * k)) shl 8) or byte(sqrt(c[2] * k))
    private fun argb(a: Float, c: FloatArray, d: FloatArray, m: Float) =
        (byte(a) shl 24) or (byte(sqrt(c[0] + (d[0] - c[0]) * m)) shl 16) or (byte(sqrt(c[1] + (d[1] - c[1]) * m)) shl 8) or byte(sqrt(c[2] + (d[2] - c[2]) * m))
}

private fun smooth(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }
private fun Color.linear() = floatArrayOf(red * red, green * green, blue * blue)

@Composable
private fun WovenWave(status: VpnStatus, level: Int, modifier: Modifier) {
    val ribs = if (Perf.low) 36 else 72
    // the frame on the screen and the next one, which is worked out off the UI thread
    val front = remember { mutableStateOf<WaveMesh?>(null, neverEqualPolicy()) }
    val spare = remember { arrayOf(WaveMesh(ribs), WaveMesh(ribs)) }
    val tones = NX.md3
    val day = NX.isLightTheme
    val (deep, hi) = remember(tones) {
        val (_, c0, h) = tones.primary.toOklch()
        val c = if (tones.isLight) c0 / 1.7f else c0
        oklch(if (tones.isLight) .6f else .47f, min(.24f, c * 2.3f), h).linear() to oklch(if (tones.isLight) .66f else .8f, c * 1.05f, h).linear()
    }
    // base line, height, brightness, pace, rainbow; away from the home screen the wave settles and stands still
    val pose = when {
        NexusScene.stage -> floatArrayOf(.40f, .52f, .62f, .6f, prismShare(VpnStatus.CONNECTED))
        !NexusScene.home -> floatArrayOf(.72f, .34f, .34f, 0f, prismShare(status))
        status == VpnStatus.CONNECTED -> floatArrayOf(.32f, .62f, 1.15f, 1.5f, prismShare(status))
        status == VpnStatus.CONNECTING -> floatArrayOf(.34f, .5f, .8f, 3.4f, prismShare(status))
        else -> floatArrayOf(.34f, .42f, .42f, .35f, prismShare(status))
    }
    val look by rememberUpdatedState(WaveLook(pose, deep, hi, day, level, NexusScene.splash, if (NexusScene.stage) 2 else if (NexusScene.home) 1 else 0))
    val now = remember { Array(5) { Glide(pose[it]) } }
    val area = remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current.density
    LaunchedEffect(density) {
        var last = 0L
        var time = 4f
        var calm = 0f; var page = look.page
        var splash = 9f; var splashes = NexusScene.splash
        while (true) {
            val t = withFrameNanos { it }
            if (!NexusClock.due(t)) continue
            val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceIn(0f, .05f); last = t
            val l = look; val box = area.value; val still = MotionPrefs.reduced
            if (l.splash != splashes) { splashes = l.splash; if (!still) splash = 0f }
            // between pages the wave swims over slowly, a change of the connection is quick
            if (l.page != page) { page = l.page; calm = 1.6f }
            calm -= dt
            val pull = if (calm > 0f) 13f else 42f; val drag = if (calm > 0f) 7.2f else 10.5f
            splash += dt
            var moving = splash < 3f || l.pose[3] > 0f && !still
            for (i in 0..4) {
                if (still) now[i].x = l.pose[i]
                else { repeat(3) { now[i].step(l.pose[i], pull, drag, dt / 3) }; if (abs(l.pose[i] - now[i].x) > .004f || abs(now[i].v) > .01f) moving = true }
            }
            if (!still) time += dt * now[3].x
            if (box.width == 0) { snapshotFlow { area.value }.first { it.width > 0 }; last = 0L; continue }
            val next = if (front.value === spare[1]) spare[0] else spare[1]
            withContext(Dispatchers.Default) {
                next.update(box.width.toFloat(), box.height.toFloat(), density, time, now[0].x, now[1].x, now[2].x.coerceIn(0f, 1.25f) * l.level / 3f, splash, l.deep, l.hi, l.day, now[4].x.coerceIn(0f, 1f))
            }
            front.value = next
            // nothing moves: sleep until the look or the size changes instead of drawing the same picture
            if (!moving) { snapshotFlow { look to area.value }.first { it.first != l || it.second != box }; last = 0L }
        }
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val lines = remember { FloatArray(COLS * 4) }
    Canvas(modifier.fillMaxSize().onSizeChanged { area.value = it }.graphicsLayer()) {
        // the very first picture is worked out in place, so the screen never opens without the wave
        val mesh = front.value ?: spare[0].also {
            val l = look
            it.update(size.width, size.height, density, 4f, now[0].x, now[1].x, now[2].x * l.level / 3f, 9f, l.deep, l.hi, l.day, now[4].x.coerceIn(0f, 1f))
        }
        drawIntoCanvas { canvas ->
            val g = canvas.nativeCanvas
            if (meshes(g)) {
                paint.color = -1
                g.drawVertices(android.graphics.Canvas.VertexMode.TRIANGLES, mesh.xy.size, mesh.xy, 0, null, 0, mesh.colors, 0, mesh.index, 0, mesh.index.size, paint)
            } else mesh.threadsAsLines(lines) { color -> paint.color = color; paint.strokeWidth = density; g.drawLines(lines, paint) }
        }
    }
}

/** Everything the wave's look depends on; compared to know when a resting wave has to be drawn again. */
private class WaveLook(val pose: FloatArray, val deep: FloatArray, val hi: FloatArray, val day: Boolean, val level: Int, val splash: Int, val page: Int) {
    override fun equals(other: Any?) = other is WaveLook && pose.contentEquals(other.pose) && deep === other.deep && hi === other.hi &&
        day == other.day && level == other.level && splash == other.splash && page == other.page
    override fun hashCode() = pose.contentHashCode()
}

/** Android 8-9 cannot draw meshes on the GPU. */
internal fun meshes(g: android.graphics.Canvas) = !Perf.plain && (Build.VERSION.SDK_INT >= 29 || !g.isHardwareAccelerated)

/** Android 8-9 cannot draw meshes on the GPU: plain lines, one brightness per thread. */
private inline fun WaveMesh.threadsAsLines(out: FloatArray, draw: (Int) -> Unit) {
    val fabric = (COLS + 1) * (ROWS + 1)
    val threads = (colors.size - fabric) / (3 * (COLS + 1))
    for (t in 0 until threads) {
        val k = fabric + t * (COLS + 1) * 3
        for (c in 0 until COLS) {
            val n = (k + c * 3 + 1) * 2
            out[c * 4] = xy[n]; out[c * 4 + 1] = xy[n + 1]; out[c * 4 + 2] = xy[n + 6]; out[c * 4 + 3] = xy[n + 7]
        }
        draw(colors[k + (COLS / 2) * 3 + 1])
    }
}

// ------------------------------------------------------------------------------------- the grid

private class GridRing(val x: Float, val y: Float, val strength: Float) { var age = 0f }

/** Touches on empty places of the app, for the grid: see [nexusTaps]. */
internal object NexusTaps {
    var last by mutableStateOf(Offset.Unspecified)
    var count by mutableIntStateOf(0)
    /** Time of the last touch that landed on a card or a panel: it belongs to them, not to the grid. */
    var shielded = -1L
}

/** Reports touches nobody else took (not on a button, list row or the drop) to the pulsing grid. */
fun Modifier.nexusTaps(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        if (!down.isConsumed && down.uptimeMillis != NexusTaps.shielded) { NexusTaps.last = down.position; NexusTaps.count++ }
    }
}

/** Cards, panels and docks: a touch on them never reaches the grid behind. Takes nothing from clicks and scrolling. */
internal fun Modifier.tapShield(): Modifier = this then TapShield

private object TapShield : ModifierNodeElement<TapShieldNode>() {
    override fun create() = TapShieldNode()
    override fun update(node: TapShieldNode) {}
    override fun hashCode() = 7
    override fun equals(other: Any?) = other === this
}

private class TapShieldNode : Modifier.Node(), PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass == PointerEventPass.Main) pointerEvent.changes.forEach { if (it.changedToDownIgnoreConsumed()) NexusTaps.shielded = it.uptimeMillis }
    }
    override fun onCancelPointerInput() {}
    override fun sharePointerInputWithSiblings() = true
}

@Composable
private fun PulsingGrid(status: VpnStatus, level: Int, modifier: Modifier) {
    val tones = NX.md3
    val color by animateColorAsState(
        when (status) {
            VpnStatus.CONNECTING -> NX.yellow
            VpnStatus.ERROR -> NX.red
            else -> remember(tones) { if (tones.isLight) tones.primary else tones.primary.toOklch().let { oklch(.7f, (it[1] * 1.75f).coerceAtMost(.24f), it[2]) } }
        }, tween(600), label = "gridColor",
    )
    val shades = remember(color, tones) { gridShades(color, tones.isLight) }
    val statusNow by rememberUpdatedState(status)
    val rings = remember { ArrayList<GridRing>() }
    val front = remember { floatArrayOf(if (status == VpnStatus.CONNECTED) 1e5f else 0f) }
    val calm = remember { floatArrayOf(if (NexusScene.home) 1f else .45f) }
    val clock = remember { floatArrayOf(0f) }
    val area = remember { floatArrayOf(0f, 0f, 1f) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(NexusTaps.count) {
        if (NexusTaps.count > 0 && !MotionPrefs.reduced && NexusTaps.last != Offset.Unspecified) { rings += GridRing(NexusTaps.last.x, NexusTaps.last.y, 1f); while (rings.size > 6) rings.removeAt(0) }
    }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        var beat = 0f
        while (true) {
            val t = withFrameNanos { it }
            if (!NexusClock.due(t)) continue
            val dt = ((t - last) / 1e9f).coerceIn(0f, .05f); last = t
            val (w, h, d) = area
            val far = hypot(w, h) * .9f
            val still = MotionPrefs.reduced
            clock[0] += dt
            beat = if (statusNow == VpnStatus.CONNECTING) beat - dt else 0f
            if (statusNow == VpnStatus.CONNECTING && beat <= 0f && !still) {
                val o = NexusScene.dial.takeIf { it != Offset.Unspecified } ?: Offset(w / 2, h * .4f)
                rings += GridRing(o.x, o.y, .5f); beat = 1.05f
            }
            val was = front[0]
            front[0] = if (statusNow == VpnStatus.CONNECTED) (if (still) 1e5f else min(far * 1.3f, was + dt * 430f * d)) else (if (still) 0f else max(0f, min(was, far) - dt * 1100f * d))
            val calmTo = if (NexusScene.home) 1f else .45f
            calm[0] += (calmTo - calm[0]) * min(1f, dt * 4)
            val speed = max(520f * d, w * .9f)
            rings.forEach { it.age += dt }
            rings.removeAll { it.age * speed - 140f * d > far }
            frame = t
            val moving = rings.isNotEmpty() || abs(front[0] - was) > .5f || abs(calmTo - calm[0]) > .01f
            // away from the home screen a quiet grid stands still until it is touched
            if (!moving && (still || !NexusScene.home)) {
                val was = listOf(statusNow, NexusScene.home, NexusTaps.count, MotionPrefs.reduced)
                snapshotFlow { listOf(statusNow, NexusScene.home, NexusTaps.count, MotionPrefs.reduced) }.first { it != was }
                last = withFrameNanos { it }
            }
        }
    }
    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        frame
        area[0] = size.width; area[1] = size.height; area[2] = density
        drawGrid(color, shades, .4f + level * .2f, rings, front[0], calm[0], clock[0], NexusScene.dial, NexusScene.dialSize, if (NexusScene.home) NexusScene.floor else Float.MAX_VALUE)
    }
}

/** The shades light takes on while it crosses the grid: a little to each side of the accent, white-hot in the middle. */
private fun gridShades(color: Color, light: Boolean): Triple<Color, Color, Color> {
    val (l, c, h) = color.toOklch()
    return Triple(oklch(l, c, h - 38f), if (light) oklch(l * .8f, c, h) else androidx.compose.ui.graphics.lerp(color, Color.White, .6f), oklch(l, c, h + 38f))
}

private fun DrawScope.drawGrid(color: Color, shades: Triple<Color, Color, Color>, bright: Float, rings: List<GridRing>, front: Float, calm: Float, t: Float, dial: Offset, dialSize: Float, floorY: Float, cellSize: Float = 0f) {
    val w = size.width; val h = size.height
    var cell = if (dialSize > 0) dialSize * .7f / 4f else 56f * density
    if (cell < 40f * density) cell *= 2f
    if (cellSize > 0f) cell = cellSize
    val o = if (dial == Offset.Unspecified) Offset(w / 2, h * .4f) else dial
    val far = hypot(w, h) * .9f; val speed = max(520f * density, w * .9f); val thick = cell * 2.4f
    val x0 = ((o.x % cell) + cell) % cell - cell; val y0 = ((o.y % cell) + cell) % cell - cell
    val cols = ceil((w - x0) / cell).toInt(); val rows = ceil((h - y0) / cell).toInt()
    val line = density.coerceAtMost(1.5f)
    fun a(v: Float) = (v * bright).coerceIn(0f, 1f)
    val quiet = color.copy(alpha = a(.19f))
    for (c in 0..cols) { val x = floor(x0 + c * cell); drawRect(quiet, Offset(x, 0f), Size(line, h)) }
    for (r in 0..rows) { val y = floor(y0 + r * cell); drawRect(quiet, Offset(0f, y), Size(w, line)) }
    // light flows over the lines on the slant and changes its shade on the way; away from home it is off
    val flow = ((calm - .45f) / .55f).coerceIn(0f, 1f)
    if (flow > .01f) {
        val step = 460f * density; val go = (t * 62f * density) % step
        val k = .8f; val from = Offset(go * k, go * .6f)
        val shine = Brush.linearGradient(
            0f to color.copy(alpha = 0f), .2f to color.copy(alpha = 0f), .38f to shades.first.copy(alpha = a(.42f) * flow), .5f to shades.second.copy(alpha = a(.8f) * flow),
            .62f to shades.third.copy(alpha = a(.42f) * flow), .8f to color.copy(alpha = 0f), 1f to color.copy(alpha = 0f),
            start = from, end = from + Offset(step * k, step * .6f), tileMode = androidx.compose.ui.graphics.TileMode.Repeated,
        )
        val bold = line * 1.35f
        for (c in 0..cols) drawRect(shine, Offset(floor(x0 + c * cell), 0f), Size(bold, h))
        for (r in 0..rows) drawRect(shine, Offset(0f, floor(y0 + r * cell)), Size(w, bold))
    }
    // a few drifting specks
    for (i in 0 until 26) {
        val sx = abs(sin(i * 12.9898f) * 43758.547f) % 1f; val sy = abs(sin(i * 78.233f) * 12543.123f) % 1f; val sp = 2f + (i * 7 % 13) / 13f * 6f
        val y = ((sy * h - t * sp * density) % h + h) % h
        drawCircle(color.copy(alpha = a((.15f + (i * 5 % 11) / 11f * .4f) * (.7f + .3f * sin(t * .5f + sx * 40)))), (.5f + (i * 3 % 7) / 7f * 1.1f) * density, Offset(sx * w, y))
    }
    if (rings.isEmpty() && front <= 0f) return
    val stroke = Stroke(line)
    for (c in 0 until cols) for (r in 0 until rows) {
        val x = x0 + (c + .5f) * cell; val y = y0 + (r + .5f) * cell
        var fill = 0f; var edge = 0f
        for (k in rings) {
            val dist = hypot(x - k.x, y - k.y); val off = abs(dist - k.age * speed)
            if (off >= thick) continue
            val v = cos(off / thick * (Math.PI.toFloat() / 2)) * max(0f, 1 - dist / far) * k.strength
            fill = max(fill, v * .55f); edge = max(edge, v * .95f)
        }
        if (front > 0f) {
            val dist = hypot(x - o.x, y - o.y); val e = ((front - dist) / (cell * 3.4f)).coerceIn(0f, 1f)
            if (e > 0f) {
                val q = t * .9f
                val breath = .76f + .24f * sin(c * .75f + q) * cos(r * .6f - q * .8f) + .05f * sin(c * 5.1f + r * 3.7f + q * 1.6f)
                val v = e * e * (3 - 2 * e) * (.34f + .66f * max(0f, 1 - dist / (far * .7f)).pow(1.4f)) * breath
                fill = max(fill, v * .4f + sin(e * Math.PI.toFloat()) * .14f); edge = max(edge, v * .5f)
            }
        }
        val hush = calm * if (floorY == Float.MAX_VALUE) 1f else (.24f + (floorY - y) / (cell * 3.4f) * .76f).coerceIn(.24f, 1f)
        fill *= hush; edge *= hush
        if (fill < .012f && edge < .012f) continue
        val at = Offset(floor(x0 + c * cell) + line, floor(y0 + r * cell) + line); val z = Size(floor(cell) - line, floor(cell) - line)
        drawRect(color.copy(alpha = a(fill)), at, z)
        drawRect(color.copy(alpha = a(edge)), at, z, style = stroke)
    }
}

/** The background as a still picture for the settings: the wave's threads or the grid with lit cells. */
@Composable
internal fun NexusBackdropArt(grid: Boolean, strength: Float = 1f, modifier: Modifier = Modifier) {
    val color = NX.md3.primary; val light = NX.md3.isLight
    val shades = remember(color, light) { gridShades(color, light) }
    Canvas(modifier.fillMaxSize()) {
        if (grid) {
            // the very grid of the real background, only with smaller cells
            val cell = min(30f * density, size.width / 5)
            drawGrid(color, shades, strength, emptyList(), cell * 5f, .55f, 0f, Offset(size.width / 2, size.height * .42f), 0f, Float.MAX_VALUE, cell)
        } else {
            val path = androidx.compose.ui.graphics.Path()
            for (i in 0 until 22) {
                val v = i / 21f
                path.reset()
                for (s in 0..36) {
                    val u = s / 36f; val k = u * 6.2f + 1f
                    val y = .07f + v * .23f + (.12f + .15f * sin(k + v * 3.1f) + .13f * cos(k * .59f - v * 4.8f)) * (1 - v) + (.29f * sin(v * 4 + u * 3.6f + .7f) + .12f * cos(k + v * 2.7f)) * v + .4f * u * u * u
                    val py = size.height * (.42f + .62f * (.45f - y))
                    if (s == 0) path.moveTo(0f, py) else path.lineTo(u * size.width, py)
                }
                drawPath(path, color.copy(alpha = (.5f * sin(v * Math.PI.toFloat()) * strength).coerceIn(0f, 1f)), style = Stroke(density * .8f))
            }
        }
    }
}

