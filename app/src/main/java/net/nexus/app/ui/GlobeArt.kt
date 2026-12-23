package net.nexus.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Colours of the planet, taken from the current NEXUS palette, so it follows every theme. */
internal class GlobeLook(t: Md3Tones, bg: Color) {
    val day = t.isLight
    val deep: Color; val body: Color; val rim: Color; val dot: Color; val hot: Color; val panel: Color
    /** Link, leaders and points: the ink that reads best on the planet. */
    val line: Color
    val halo = if (t.isLight) .6f else 1f
    init {
        val (_, c0, h) = t.primary.toOklch()
        val c = if (t.isLight) c0 / 1.7f else c0
        fun tone(l: Float, k: Float, top: Float) = oklch(l, (c * k).coerceAtMost(top), h)
        if (t.isLight) {
            deep = tone(.975f, .1f, .02f); body = tone(.89f, .5f, .06f); rim = tone(.68f, 1.5f, .19f)
            dot = tone(.52f, 1.1f, .14f); hot = tone(.34f, 1.1f, .14f); panel = tone(.55f, 1.8f, .2f); line = tone(.45f, 1.5f, .18f)
        } else {
            deep = if (bg.toOklch()[0] < .03f) tone(.13f, .5f, .05f) else tone(.17f, .6f, .06f)
            body = tone(.27f, 1.05f, .12f); rim = tone(.61f, 2.3f, .245f)
            dot = tone(.82f, .85f, .1f); hot = Color.White; panel = tone(.56f, 2.1f, .22f); line = Color.White
        }
    }

    // Everything below is drawn in units of the planet's radius around its centre, so the brushes are made once.
    private fun rimLight(d: Float) = (d.pow(7) * .55f + d.pow(42) * .6f).coerceIn(0f, 1f)
    val sphere = Brush.radialGradient(0f to lerp(deep, body, .25f), .3f to lerp(deep, body, .4f), 1f to body, center = Offset(0f, -.4f), radius = 1.4f)
    /** The light comes from below: its circle hangs a little above the planet, so the top edge stays dark. */
    val crescent = Brush.radialGradient(
        *listOf(0f, .5f, .7f, .8f, .87f, .92f, .95f, .975f, 1f).map { it to rim.copy(alpha = rimLight(it)) }.toTypedArray(),
        center = Offset(0f, -.09f), radius = 1.09f,
    )
    val glow = Brush.radialGradient(
        *(0..10).map { i -> val f = .62f + .038f * i; val g = max(f * 1.5f - .94f, 0f); f to rim.copy(alpha = ((exp(-g * 26) * .62f + exp(-g * 7) * .3f) * halo * (1 - i / 10f * .3f)).let { if (i == 10) 0f else it }) }.toTypedArray(),
        center = Offset(0f, .06f), radius = 1.5f,
    )
    val spot = Brush.radialGradient(*(0..8).map { i -> val s = i / 8f * .55f; i / 8f to rim.copy(alpha = if (i == 8) 0f else .62f * exp(-s * s * 60) + .3f * exp(-s * s * 9)) }.toTypedArray(), center = Offset.Zero, radius = .55f)
    val sweep = Brush.sweepGradient(*(0..12).map { i -> val a = (i / 12f - .5f) * 2 * PI.toFloat(); i / 12f to rim.copy(alpha = exp(-a * a * 1.7f)) }.toTypedArray(), center = Offset.Zero)
}

/** Dots of the land and the borders of the countries, read once. */
internal object GlobeData {
    const val NEAR = 20_714
    const val BORDERS = 4_341

    private fun shorts(ctx: Context, name: String): ShortArray = ctx.assets.open("globe/$name").use { it.readBytes() }.let { b ->
        ShortArray(b.size / 2).also { ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it) }
    }

    @Volatile private var dotsRef: ShortArray? = null
    @Volatile private var linesRef: ShortArray? = null
    fun dots(ctx: Context) = dotsRef ?: shorts(ctx, "dots.bin").also { dotsRef = it }
    fun lines(ctx: Context) = linesRef ?: shorts(ctx, "borders.bin").also { linesRef = it }

    // the last pictures (home and sandbox) stay while the planet is in use, so coming back to the home tab costs nothing
    private val kept = object : LinkedHashMap<String, Bitmap>() { override fun removeEldestEntry(eldest: Map.Entry<String, Bitmap>) = size > 2 }

    /**
     * Paints the map for a planet of radius [r] px. One byte per pixel, dots and borders together; the
     * colours come at drawing time. [edge] is the largest side of the picture.
     */
    @Synchronized
    fun chart(ctx: Context, r: Float, density: Float, edge: Int, plenty: Boolean): Bitmap? {
        ready(r, density, edge, plenty)?.let { return it }
        return runCatching { paint(ctx, side(r, edge), r, density, plenty) }.getOrNull()?.also { synchronized(kept) { kept[key(r, density, edge, plenty)] = it } }
    }

    private fun side(r: Float, edge: Int) = (r * GlobeChart.REACH * 2).toInt().coerceIn(256, edge) / 4 * 4
    private fun key(r: Float, density: Float, edge: Int, plenty: Boolean) = "${side(r, edge)} $plenty ${(r / density).roundToInt()}"
    /** The picture if it has been painted already; never waits. */
    fun ready(r: Float, density: Float, edge: Int, plenty: Boolean): Bitmap? = synchronized(kept) { kept[key(r, density, edge, plenty)] }

    /** The planet is switched off: give its memory back. */
    fun forget() { synchronized(kept) { kept.clear() }; dotsRef = null; linesRef = null }

    private fun paint(ctx: Context, n: Int, r: Float, density: Float, plenty: Boolean): Bitmap {
        val dots = dots(ctx); val t = GlobeChart.turn; val unit = 1 / 32767f
        val scale = n / (2 * GlobeChart.REACH) / r          // picture pixels per screen pixel
        val radius = r / density                            // dp
        val fine = if (plenty) ((radius / 200f - 1.1f) / .45f).coerceIn(0f, 1f) else 0f
        val size = max((radius * 1.107f / 88f * (.62f - .24f * fine) * density + 1f) * .4f * scale, 1f)
        val px = ByteArray(n * n)
        val reach = size + .7f; val span = reach.toInt() + 1
        for (i in 0 until if (fine > 0) dots.size / 3 else NEAR) {
            val a = dots[i * 3] * unit; val b = dots[i * 3 + 1] * unit; val c = dots[i * 3 + 2] * unit
            val z = t.z(a, b, c); if (z < -.85f) continue
            val k = GlobeChart.stretch(z)
            val x = GlobeChart.pos(t.x(a, b, c) * k) * n; val y = (1 - GlobeChart.pos(t.y(a, b, c) * k)) * n
            val full = if (i < NEAR) 255f else 255f * fine
            val x0 = max(x.toInt() - span, 0); val x1 = min(x.toInt() + span, n - 1)
            for (py in max(y.toInt() - span, 0)..min(y.toInt() + span, n - 1)) {
                val dy = py + .5f - y; val row = py * n
                for (qx in x0..x1) {
                    val dx = qx + .5f - x
                    val cover = reach - sqrt(dx * dx + dy * dy)
                    if (cover <= 0f) continue
                    val v = (min(cover / 1.4f, 1f) * full).toInt()
                    if (v > (px[row + qx].toInt() and 255)) px[row + qx] = v.toByte()
                }
            }
        }
        val map = Bitmap.createBitmap(n, n, Bitmap.Config.ALPHA_8)
        map.copyPixelsFromBuffer(ByteBuffer.wrap(px))
        // borders: a gap is cut between the dots first, then a thin quiet line runs along it
        val lines = lines(ctx); val all = lines.size / 6
        val seg = FloatArray(all * 4); var len = 0; var land = 0
        for (i in 0 until all) {
            if (i == BORDERS) land = len
            val o = i * 6; var ok = true
            for (e in 0..1) {
                val a = lines[o + e * 3] * unit; val b = lines[o + e * 3 + 1] * unit; val c = lines[o + e * 3 + 2] * unit
                val z = t.z(a, b, c); if (z < -.8f) { ok = false; break }
                val k = GlobeChart.stretch(z)
                seg[len + e * 2] = GlobeChart.pos(t.x(a, b, c) * k) * n; seg[len + e * 2 + 1] = (1 - GlobeChart.pos(t.y(a, b, c) * k)) * n
            }
            if (ok) len += 4
        }
        val g = Canvas(map); val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        val w = (radius / 230f).coerceIn(.8f, 1.5f) * density * scale
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT); p.alpha = 95; p.strokeWidth = 2.1f * w
        g.drawLines(seg, 0, land, p)
        p.xfermode = null; p.alpha = 105; p.strokeWidth = .9f * w
        g.drawLines(seg, 0, land, p)
        p.alpha = 72; p.strokeWidth = .8f * w
        g.drawLines(seg, land, len - land, p)
        return map
    }
}

/**
 * The map wrapped around the planet: a net of [N] x [N] cells whose corners are turned by hand, the
 * picture is stretched over it by the graphics chip in one call. Works the same on every Android from 10.
 */
internal class GlobeNet {
    companion object { const val N = 56 }
    private val count = (N + 1) * (N + 1)
    private val world = FloatArray(count * 3)
    val xy = FloatArray(count * 2)
    val colors = IntArray(count)

    init {
        for (j in 0..N) for (i in 0..N) {
            val p = GlobeChart.place(i / N.toFloat(), j / N.toFloat()) ?: continue
            val k = (j * (N + 1) + i) * 3
            world[k] = p[0]; world[k + 1] = p[1]; world[k + 2] = p[2]
        }
    }

    /** [wave]: how far (radians) the light has run from [from]; [on]: glow around it. */
    fun update(turn: GlobeTurn, cx: Float, cy: Float, r: Float, look: GlobeLook, from: FloatArray?, on: Float, wave: Float, fade: Float) {
        val dr = look.dot.red * 255; val dg = look.dot.green * 255; val db = look.dot.blue * 255
        val hr = look.hot.red * 255 - dr; val hg = look.hot.green * 255 - dg; val hb = look.hot.blue * 255 - db
        val lit = from != null && (on > .01f || wave < 2.6f)
        val waveK = 1 - step01(1f, 2.6f, wave)
        val rest = (if (look.day) .72f else .58f).let { it + (.92f - it) * on }
        for (n in 0 until count) {
            val a = world[n * 3]; val b = world[n * 3 + 1]; val c = world[n * 3 + 2]
            if (a == 0f && b == 0f && c == 0f) { xy[n * 2] = cx; xy[n * 2 + 1] = cy; colors[n] = 0; continue }
            var x = turn.x(a, b, c); var y = turn.y(a, b, c); val z = turn.z(a, b, c)
            if (z <= 0f) {
                val l = hypot(x, y).coerceAtLeast(1e-4f); x /= l; y /= l
                xy[n * 2] = cx + x * r; xy[n * 2 + 1] = cy - y * r; colors[n] = 0; continue
            }
            xy[n * 2] = cx + x * r; xy[n * 2 + 1] = cy - y * r
            var h = 0f
            if (lit) {
                val g = acos((a * from!![0] + b * from[1] + c * from[2]).coerceIn(-1f, 1f))
                val d = (g - wave) * 9f
                h = (exp(-d * d) * waveK + exp(-g * g * 14f) * on * .8f).coerceIn(0f, 1f)
            }
            val alpha = step01(0f, .22f, z) * (rest + (1 - rest) * h) * fade
            colors[n] = ((alpha * 255).toInt() shl 24) or ((dr + hr * h).toInt() shl 16) or ((dg + hg * h).toInt() shl 8) or (db + hb * h).toInt()
        }
    }
}

internal fun step01(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

/** Draws the planet itself. All sizes in px. */
internal class GlobePainter {
    private val net = GlobeNet()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val disc = androidx.compose.ui.graphics.Path()
    private var points = FloatArray(0)

    fun draw(
        scope: DrawScope, ctx: Context, look: GlobeLook, chart: Bitmap?, turn: GlobeTurn, cx: Float, cy: Float, r: Float,
        on: Float, busy: Float, sweep: Float, from: FloatArray?, wave: Float, fade: Float, moving: Boolean, plain: Boolean = false,
    ) = with(scope) {
        val lit = .34f + .66f * on
        withTransform({ translate(cx, cy); scale(r, r, Offset.Zero) }) {
            drawCircle(look.glow, 1.5f, Offset(0f, .06f), alpha = max(lit, busy * .45f))
            if (busy > .01f) rotate(sweep, Offset.Zero) { drawCircle(look.sweep, 1.02f, Offset.Zero, alpha = busy * .5f, style = Stroke(.05f)) }
            drawCircle(look.sphere, 1f, Offset.Zero)
            drawCircle(look.crescent, 1f, Offset.Zero, alpha = lit)
            if (busy > .01f) rotate(sweep, Offset.Zero) {
                drawCircle(look.sweep, .955f, Offset.Zero, alpha = busy * .3f, style = Stroke(.09f)); drawCircle(look.sweep, .985f, Offset.Zero, alpha = busy, style = Stroke(.03f))
            }
            if (from != null && on > .01f) {
                val x = turn.x(from[0], from[1], from[2]); val y = turn.y(from[0], from[1], from[2]); val a = on * (turn.z(from[0], from[1], from[2]) * 3).coerceIn(0f, 1f)
                if (a > .01f) {
                    disc.rewind(); disc.addOval(androidx.compose.ui.geometry.Rect(Offset.Zero, 1f))
                    clipPath(disc) { withTransform({ translate(x, -y) }) { drawCircle(look.spot, .55f, Offset.Zero, alpha = a) } }
                }
            }
        }
        drawIntoCanvas { c ->
            val g = c.nativeCanvas
            // no picture (Android 8-9, safe start, not enough memory for it): the dots are drawn one by one
            if (!meshes(g) || plain) plainDots(g, ctx, look, turn, cx, cy, r, density, .6f + .4f * on, moving)
            else if (chart != null && fade > 0f) {
                net.update(turn, cx, cy, r, look, from, on, wave, fade)
                paint.color = -1
                g.drawBitmapMesh(chart, GlobeNet.N, GlobeNet.N, net.xy, 0, net.colors, 0, paint)
            }
        }
    }

    /** Android 8-9 and the safe start: single points and lines, three steps of brightness, fewer while it turns. */
    private fun plainDots(g: Canvas, ctx: Context, look: GlobeLook, turn: GlobeTurn, cx: Float, cy: Float, r: Float, density: Float, bright: Float, moving: Boolean) {
        val dots = runCatching { GlobeData.dots(ctx) }.getOrNull() ?: return
        val unit = 1 / 32767f; val each = if (moving) 3 else 1
        if (points.isEmpty()) points = FloatArray(GlobeData.NEAR * 2)
        val zone = floatArrayOf(.04f, .14f, .3f, 2f)
        paint.color = look.dot.toArgb(); paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = r * 1.107f / 88f * .66f
        for (k in 0..2) {
            var n = 0
            for (i in 0 until GlobeData.NEAR step each) {
                val a = dots[i * 3] * unit; val b = dots[i * 3 + 1] * unit; val c = dots[i * 3 + 2] * unit
                val z = turn.z(a, b, c)
                if (z > zone[k] && z <= zone[k + 1]) { points[n++] = cx + turn.x(a, b, c) * r; points[n++] = cy - turn.y(a, b, c) * r }
            }
            paint.alpha = (255 * bright * (.3f + .35f * k)).toInt().coerceIn(0, 255)
            g.drawPoints(points, 0, n, paint)
        }
        if (moving) return
        val lines = runCatching { GlobeData.lines(ctx) }.getOrNull() ?: return
        var n = 0
        for (i in 0 until GlobeData.BORDERS) {
            val o = i * 6
            val a = lines[o] * unit; val b = lines[o + 1] * unit; val c = lines[o + 2] * unit
            val d = lines[o + 3] * unit; val e = lines[o + 4] * unit; val f = lines[o + 5] * unit
            if (turn.z(a, b, c) < .15f || turn.z(d, e, f) < .15f) continue
            points[n++] = cx + turn.x(a, b, c) * r; points[n++] = cy - turn.y(a, b, c) * r
            points[n++] = cx + turn.x(d, e, f) * r; points[n++] = cy - turn.y(d, e, f) * r
        }
        for ((color, w, al) in listOf(Triple(look.body, 2.6f, .6f), Triple(look.dot, .9f, .5f))) {
            paint.color = color.toArgb(); paint.alpha = (255 * al).toInt(); paint.strokeWidth = w * density
            g.drawLines(points, 0, n, paint)
        }
    }
}

// ------------------------------------------------------------------------------------- the satellite

/**
 * The satellite: a six-sided metal body, a deep dish on a tripod below it and two long wings of three thin
 * panels that turn on their own axis. Flat faces, turned and lit by hand; unit = [draw]'s size.
 */
internal class Satellite {
    /** [part]: 0 metal, 1 solar panel, 2 dark parts, 3 coloured side of the body, 4 dish; [u]: place along the wing. */
    private class Face(val p: FloatArray, val n: FloatArray, val part: Int, val wing: Boolean, val u: Float) { var z = 0f }
    private val faces = ArrayList<Face>()
    private val seen: Array<Face?>
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }

    init {
        fun ring(seg: Int, y0: Float, y1: Float, r0: Float, r1: Float, out: Float, part: (Int) -> Int) {
            // [out] = 1 the outer side, -1 the inner side
            val dy = y1 - y0; val dr = r1 - r0; val l = hypot(dy, dr)
            for (i in 0 until seg) {
                val a = i * 2 * PI.toFloat() / seg; val b = (i + 1) * 2 * PI.toFloat() / seg; val m = (a + b) / 2
                val nr = dy / l * out; val ny = -dr / l * out
                faces += Face(floatArrayOf(cos(a) * r0, y0, sin(a) * r0, cos(b) * r0, y0, sin(b) * r0, cos(b) * r1, y1, sin(b) * r1, cos(a) * r1, y1, sin(a) * r1), floatArrayOf(cos(m) * nr, ny, sin(m) * nr), part(i), false, 0f)
            }
        }
        fun cap(seg: Int, y: Float, r: Float, d: Float, part: Int) {
            faces += Face(FloatArray(seg * 3) { val a = it / 3 * 2 * PI.toFloat() / seg; when (it % 3) { 0 -> cos(a) * r; 1 -> y; else -> sin(a) * r } }, floatArrayOf(0f, d, 0f), part, false, 0f)
        }
        fun plate(x0: Float, x1: Float, h: Float, part: Int) {
            for (d in intArrayOf(-1, 1)) faces += Face(floatArrayOf(x0, -h, d * .006f, x1, -h, d * .006f, x1, h, d * .006f, x0, h, d * .006f), floatArrayOf(0f, 0f, d.toFloat()), part, true, (x0 + x1) / 2)
        }
        // body: metal edges, two sides carry the colour of the theme
        ring(6, -.2f, .3f, .22f, .22f, 1f) { if (it % 3 == 1) 3 else 0 }
        ring(6, .3f, .36f, .22f, .14f, 1f) { 0 }; cap(6, .36f, .14f, 1f, 2)
        ring(6, -.26f, -.2f, .15f, .22f, 1f) { 2 }
        ring(5, .36f, .58f, .012f, .008f, 1f) { 0 }
        // dish: both sides of a bowl, brighter to the rim, and the feed in its focus
        val r = floatArrayOf(.05f, .17f, .27f, .35f); val y = FloatArray(4) { -.27f - r[it] * r[it] * 1.55f }
        for (i in 0..2) { ring(30, y[i + 1], y[i], r[i + 1], r[i], 1f) { 4 }; ring(30, y[i + 1], y[i], r[i + 1], r[i], -1f) { 4 } }
        ring(5, -.55f, -.27f, .012f, .012f, 1f) { 2 }; ring(6, -.6f, -.54f, .045f, .02f, 1f) { 0 }; cap(6, -.6f, .045f, -1f, 2)
        for (d in intArrayOf(-1, 1)) {
            plate(min(d * .2f, d * .44f), max(d * .2f, d * .44f), .022f, 2)
            for (k in 0..2) { val a = d * (.44f + k * .44f); val b = d * (.44f + k * .44f + .405f); plate(min(a, b), max(a, b), .2f, 1) }
        }
        seen = arrayOfNulls(faces.size)
    }

    private val q = FloatArray(2)
    private val v = FloatArray(3)

    /**
     * [m]: the three axes of the satellite as columns; [live]: panels lit, grey otherwise; [tilt]: turn of
     * the wings; [time]: seconds, for the light running over the panels and the lamp at the wing tip.
     */
    fun draw(g: Canvas, x: Float, y: Float, size: Float, m: FloatArray, look: GlobeLook, live: Float, tilt: Float, time: Float, density: Float) {
        val tc = cos(tilt); val ts = sin(tilt)
        fun turn(f: Face, a: Float, b: Float, c: Float) { val by = if (f.wing) b * tc - c * ts else b; val cz = if (f.wing) b * ts + c * tc else c
            v[0] = m[0] * a + m[3] * by + m[6] * cz; v[1] = m[1] * a + m[4] * by + m[7] * cz; v[2] = m[2] * a + m[5] * by + m[8] * cz }
        fun at(f: Face, a: Float, b: Float, c: Float) { turn(f, a, b, c); q[0] = x + v[0] * size; q[1] = y - v[1] * size }
        var count = 0
        for (f in faces) {
            turn(f, f.n[0], f.n[1], f.n[2]); if (v[2] <= .001f) continue
            var z = 0f; val k = f.p.size / 3
            for (i in 0 until k) { turn(f, f.p[i * 3], f.p[i * 3 + 1], f.p[i * 3 + 2]); z += v[2] }
            f.z = z / k; seen[count++] = f
        }
        java.util.Arrays.sort(seen, 0, count) { a, b -> a!!.z.compareTo(b!!.z) }
        val p0 = look.panel; val gleam = sin(time * .42f) * 2.4f
        for (i in 0 until count) {
            val f = seen[i]!!
            turn(f, f.n[0], f.n[1], f.n[2]); val nx = v[0]; val ny = v[1]; val nz = v[2]
            val l = max((nx * -.5f + ny * .72f + nz * .48f), 0f)
            val s = max(nx * -.28f + ny * .42f + nz * .86f, 0f).pow(22)
            fun tone(base: Float, k: Float) = { c: Float -> (base + (c - base) * live * .55f) * k }
            path.rewind()
            for (e in 0 until f.p.size / 3) { at(f, f.p[e * 3], f.p[e * 3 + 1], f.p[e * 3 + 2]); if (e == 0) path.moveTo(q[0], q[1]) else path.lineTo(q[0], q[1]) }
            path.close()
            when (f.part) {
                0 -> { val k = .3f + .72f * l + s * .3f; color(.9f * k, .91f * k, .95f * k) }
                2 -> { val k = .1f + .16f * l; color(k, k, k * 1.12f) }
                3 -> { val c = tone(.4f, .45f + .85f * l); color(c(p0.red) + s * .25f, c(p0.green) + s * .25f, c(p0.blue) + s * .25f) }
                4 -> { val k = .5f + .42f * l + s * .22f; color(.95f * k, .95f * k, .98f * k) }
                else -> { val d = f.u - gleam; val shine = exp(-d * d * 5f); val c = tone(.2f, .3f + .3f * l + .5f * shine); color(c(p0.red) + .04f, c(p0.green) + .04f, c(p0.blue) + .05f) }
            }
            // the hair-thin outline closes the seams between faces
            paint.style = Paint.Style.FILL_AND_STROKE; paint.strokeWidth = .3f * density
            g.drawPath(path, paint)
            if (f.part == 1) {
                val d = f.u - gleam; val shine = exp(-d * d * 5f)
                fun c(ch: Float) = (.72f + (ch + (1 - ch) * .55f - .72f) * live)
                color(c(p0.red), c(p0.green), c(p0.blue)); paint.style = Paint.Style.STROKE
                val z = f.p[2]; val x0 = f.p[0]; val x1 = f.p[3]; val h = f.p[7]
                fun wire(ax: Float, ay: Float, bx: Float, by: Float) { at(f, ax, ay, z); val sx = q[0]; val sy = q[1]; at(f, bx, by, z); g.drawLine(sx, sy, q[0], q[1], paint) }
                paint.strokeWidth = .45f * density; paint.alpha = (90 + 90 * shine).toInt()
                for (e in 1..3) { val a = x0 + (x1 - x0) * e / 4f; wire(a, -h, a, h) }
                wire(x0, 0f, x1, 0f)
                paint.strokeWidth = .8f * density; paint.alpha = (190 + 65 * shine).toInt()
                g.drawPath(path, paint)
            }
        }
        // the lamp at the end of a wing: two short flashes, then a pause
        val beat = time % 2.4f; val flash = max(exp(-(beat - .15f) * (beat - .15f) * 260f), exp(-(beat - .45f) * (beat - .45f) * 260f)) * live
        if (flash > .02f) {
            val cx = x + m[0] * 1.73f * size; val cy = y - m[1] * 1.73f * size
            paint.style = Paint.Style.FILL
            paint.color = look.rim.toArgb(); paint.alpha = (110 * flash).toInt(); g.drawCircle(cx, cy, 5f * density, paint)
            paint.color = -1; paint.alpha = (255 * flash).toInt(); g.drawCircle(cx, cy, 1.7f * density, paint)
        }
    }

    private fun color(r: Float, g: Float, b: Float) { paint.color = android.graphics.Color.rgb(byte(r), byte(g), byte(b)) }

    private fun byte(v: Float) = (v * 255).toInt().coerceIn(0, 255)
}
