package net.nexus.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import net.nexus.app.vpn.VpnStatus

/** Where a flag stands right now (dp) and how much of it is seen. */
internal class GlobeFlag {
    var x = 0f; var y = 0f; var w = 0f
    var alpha = 0f
    var placed = false
    /** On the screen at all: only then it exists and takes taps. */
    var shown by mutableStateOf(false)
    // the place itself on the planet
    var px = 0f; var py = 0f; var pz = -1f
}

/** What the screen wants from the planet. */
internal class GlobeGoal(
    val width: Float, val height: Float,
    /** Centre of the power button, dp from the top. */
    val button: Float,
    /** Lowest line of the header block: the planet starts under it. */
    val header: Float,
    val inset: Float,
    val status: VpnStatus, val auto: Boolean,
    val spot: GlobeSpot?, val spots: List<GlobeSpot>, val quick: List<GlobeSpot>,
    val servers: Boolean, val tall: Boolean,
    /** Top of the open server sheet. */
    val sheet: Float,
    val wave: Boolean,
    /** Auto is comparing the servers right now: how far it is, 0..1, and who has not answered yet. */
    val measuring: Boolean = false, val progress: Float = 0f,
) {
    val on get() = status == VpnStatus.CONNECTED
    val busy get() = status == VpnStatus.CONNECTING
    val idle get() = !on && !busy
    private val small = min(width * .513f, (button - header - 19f) / 1.975f)
    /** Radius of the planet on the home tab. */
    val homeR = max(small * 1.42f, min(width * .54f, 340f))
    val homeY = button - small * 1.975f + 42f + homeR
    val listR = min(width * .74f, 360f)
    /** A short screen: the planet looks a little further south, so the button does not cover Europe. */
    val south = ((760f - height) / 200f).coerceIn(0f, 1f) * 15f
    val roomy = (sheet / 392f).coerceIn(.62f, 1f)
}

/**
 * Motion of the planet, its satellite and the flags. Numbers are in dp of the screen; [step] moves
 * everything by one frame, the drawing only reads the result.
 */
internal class GlobeScene {
    // camera: centre, radius, the place that faces the viewer
    var x = 0f; var y = 0f; var r = 0f; var lat = 35f; var lon = 38f
    private val speed = FloatArray(5)
    var turn = GlobeTurn(lat, lon); private set
    private var ready = false

    var on = 0f; var busy = 0f; var link = 0f; var live = 1f; var list = 0f; var names = 0f
    var wave = 9f; var dots = 0f; var time = 0f
    var from: FloatArray? = null
    /** Brightness of everything tied to the chosen server; 0 when its place is unknown. */
    var chosen = 0f

    // satellite
    private var theta = -2.2f; private var spin = 0f
    var satX = 0f; var satY = 0f; var satZ = 0f; var satSize = 0f; var satHidden = false
    val satAxes = FloatArray(9)
    var aimX = 0f; var aimY = 0f; var beam = 0f
    private var aimed = false
    private var aimVX = 0f; private var aimVY = 0f
    private var scanFor = 9f
    var scan: GlobeSpot? = null; private set
    /** Ring of the button, 0..1: fills up while servers are compared, the link starts from a full one. */
    var fill = 0f; private set
    /** The satellite is alive: it drifts, turns its panels to the sun and looks at a server now and then. */
    var panels = .3f; private set
    private var glance: GlobeSpot? = null; private var glanceIn = 2.5f
    private val dice = java.util.Random(53)

    val flags = HashMap<String, GlobeFlag>()
    fun flag(id: String) = flags.getOrPut(id) { GlobeFlag() }
    var autoShown by mutableStateOf(false)
    var autoW = 0f; var autoX = 0f; var autoY = 0f

    // finger on the planet
    private var dragLat = 0f; private var dragLon = 0f; private var vLat = 0f; private var vLon = 0f; private var held = false; private var freeFor = 9f
    fun grab() { held = true; vLat = 0f; vLon = 0f }
    fun drag(dx: Float, dy: Float) { val k = 57f / r.coerceAtLeast(60f); vLon = -dx * k; vLat = dy * k; dragLon = (dragLon + vLon).coerceIn(-55f, 55f); dragLat = (dragLat + vLat).coerceIn(-45f, 30f); freeFor = 0f }
    fun release() { held = false; freeFor = 0f }
    fun center() { vLat = 0f; vLon = 0f; freeFor = 9f }

    /** Redraw signals: the planet itself changes rarely, the things around it all the time. */
    var globeFrame by mutableLongStateOf(0L)
    var inkFrame by mutableLongStateOf(0L)
    /** The planet stands still: it can be kept as a ready picture. */
    var still by mutableStateOf(false)
    var moving = true; private set
    private var was: GlobeGoal? = null

    fun px(v: FloatArray) = x + turn.x(v[0], v[1], v[2]) * r
    fun py(v: FloatArray) = y - turn.y(v[0], v[1], v[2]) * r

    fun step(g: GlobeGoal, dtIn: Float, calm: Boolean, weak: Boolean) {
        val dt = dtIn.coerceIn(0f, .05f)
        time += dt
        fun k(a: Float, b: Float, s: Float) = if (calm) b else (a + (b - a) * (1 - exp(-dt * s))).let { if (abs(b - it) < 2e-4f) b else it }
        val near = (!g.idle || !g.auto) && !g.measuring
        val spot = g.spot

        // --- camera
        val far = spot != null && near && angle(spot.v, HomeV) > 1.05f
        val sLat = spot?.lat ?: 36f; val sLon = spot?.lon ?: 38f
        val roll = if (far) .6f else .15f
        var tx = g.width / 2; var ty = g.homeY; var tr = g.homeR
        var tLat = if (near && spot != null) mix(36f, sLat - 20, .15f) else 35f
        var tLon = if (near && spot != null) mix(38f, sLon, roll) else 38f + if (calm || weak) 0f else sin(time / 5.2f) * 8f
        tLat -= g.south
        if (g.servers) {
            tr = if (g.tall) g.listR * .84f else g.listR; ty = if (g.tall) min(g.inset + 210f, tr * 1.05f + g.inset) else max(g.sheet - 42f, tr * .82f)
            tLat = if (spot != null) mix(37f, sLat - 15, .3f) else 37f; tLon = if (spot != null) mix(38f, sLon, if (far) .6f else .2f) else 38f
        }
        if (!held) {
            dragLon = (dragLon + vLon).coerceIn(-55f, 55f); dragLat = (dragLat + vLat).coerceIn(-45f, 30f); vLon *= .93f; vLat *= .93f
            freeFor += dt; if (freeFor > 3.5f) { dragLon = k(dragLon, 0f, 2.5f); dragLat = k(dragLat, 0f, 2.5f) }
        }
        tLon += dragLon; tLat = (tLat + dragLat).coerceIn(-60f, 80f)
        val old = floatArrayOf(x, y, r, lat, lon)
        val to = floatArrayOf(tx, ty, tr, tLat, tLon)
        if (!ready || calm) { for (i in 0..4) { old[i] = to[i]; speed[i] = 0f } }
        else for (i in 0..4) {
            val w = if (i > 2 && held) 26f else 6.2f
            speed[i] += ((to[i] - old[i]) * w * w - 2 * w * speed[i]) * dt; old[i] += speed[i] * dt
            if (abs(to[i] - old[i]) < .004f && abs(speed[i]) < .02f) { old[i] = to[i]; speed[i] = 0f }
        }
        val turned = !ready || abs(old[0] - x) + abs(old[1] - y) + abs(old[2] - r) + abs(old[3] - lat) + abs(old[4] - lon) > 1e-4f
        x = old[0]; y = old[1]; r = old[2]; lat = old[3]; lon = old[4]
        if (turned) turn = GlobeTurn(lat, lon)
        moving = turned && (abs(speed[1]) > 8 || abs(speed[4]) > 3 || held)

        // --- states
        val before = on + busy + dots + chosen + wave
        if (was?.on == false && g.on && g.wave && !calm) wave = 0f
        val full = when { !g.busy && !g.on -> 0f; g.measuring -> .05f + .87f * g.progress; else -> 1f }
        fill = if (calm || !ready) full else if (full < fill) max(full, fill - dt / .3f) else min(full, fill + dt / if (g.measuring) .9f else .45f)
        on = k(on, if (g.on) 1f else 0f, 4f); busy = k(busy, if (g.busy) 1f else 0f, 6f)
        live = k(live, if (g.auto) 1f else 0f, 6f); list = k(list, if (g.servers) 1f else 0f, 5f)
        // while Auto compares servers the satellite goes over the ones still silent, then settles on the winner
        scanFor += dt
        if (!g.measuring || calm || g.quick.isEmpty()) { scan = null; scanFor = 9f }
        else if (scanFor > .38f) { scanFor = 0f; val i = g.quick.indexOfFirst { it.id == scan?.id }; scan = g.quick[(i + 1) % g.quick.size] }
        val linking = (g.on || g.busy && !g.measuring) && fill > .995f
        chosen = k(chosen, if (spot != null) 1f else 0f, 8f)
        link = if (linking && spot != null) min(1f, link + if (calm) 1f else dt / .65f) else max(0f, link - dt / .25f)
        if (wave < 3f) wave += dt * 1.15f else wave = 9f
        val old0 = from
        from = when {
            spot == null -> old0
            old0 == null || calm -> spot.v
            else -> FloatArray(3) { k(old0[it], spot.v[it], 8f) }.also { val l = sqrt(it[0] * it[0] + it[1] * it[1] + it[2] * it[2]).coerceAtLeast(1e-4f); for (i in 0..2) it[i] /= l }
        }
        val shift = old0 != null && from != null && from !== old0 && on > .01f && abs(old0[0] - from!![0]) + abs(old0[1] - from!![1]) + abs(old0[2] - from!![2]) > 1e-4f

        // --- satellite: circles the planet while nothing is chosen, parks at the top of its orbit otherwise
        val roam = g.idle && g.auto && !g.servers && !calm
        if (roam) spin = k(spin, .3f + .13f * sin(time * .45f), 1.5f)
        else { var d = -theta % (2 * PI.toFloat()); if (d < -.4f) d += 2 * PI.toFloat(); spin = if (calm) 0f else k(spin, (d * 2.6f).coerceIn(-3f, 3.4f), 7f); if (calm) theta = 0f }
        theta += spin * dt
        val lib = if (calm) 0f else sin(time / 1.9f) * .035f
        val a = theta + lib
        val ox = (P0[0] * cos(a) + Q0[0] * sin(a)) * .93f; val oy = (P0[1] * cos(a) + Q0[1] * sin(a)) * .93f; val oz = (P0[2] * cos(a) + Q0[2] * sin(a)) * .93f
        val sway = if (calm) 0f else 1f
        val dx = sway * (sin(time * .53f) * 4f + sin(time * 1.21f + 1f) * 1.7f); val dy = sway * (sin(time * .41f + 2f) * 3.4f + sin(time * 1.03f) * 1.5f)
        satX = mix((x + ox * r).coerceIn(58f, g.width - 64f), g.width - 66f, list) + dx
        // on a short screen the wings stay above the server card
        val low = g.button + 62f - abs(satAxes[1]) * 1.75f * satSize
        satY = mix(min(y - oy * r, low), g.inset + (if (g.tall) 58f else 104f * g.roomy) + lib * 60, list) + dy
        satZ = mix(oz, .6f, list)
        satHidden = satZ < 0 && hypot(satX - x, satY - y) < r * 1.05f
        satSize = mix(min(r * .165f, 47f), 38f * if (g.tall) 1f else g.roomy, list) * mix(.82f, 1f, (satZ + .5f).coerceIn(0f, 1f))
        // with nothing to serve it turns to some server for a moment and then away again
        if (!calm && !g.busy && !(g.on && g.auto) && g.spots.isNotEmpty()) {
            glanceIn -= dt
            if (glanceIn < 0) { glance = if (glance == null) g.spots[dice.nextInt(g.spots.size)] else null; glanceIn = if (glance == null) 2f + dice.nextFloat() * 3f else 1.3f + dice.nextFloat() }
        } else glance = null
        val target = scan?.v ?: from
        val look = if (g.idle || !g.auto) glance?.v else null
        val hasTarget = look != null || target != null && !g.idle && !g.measuring || scan != null
        val wantX = if (hasTarget) px(look ?: target!!) else x; val wantY = if (hasTarget) py(look ?: target!!) else y
        if (!aimed || calm) { aimX = wantX; aimY = wantY; aimed = true } else {
            // heavy, but nimble: it overshoots a little and settles
            val w = if (scan != null) 17f else 8.5f; val z = if (scan != null) .8f else .55f
            repeat(2) {
                val h = dt / 2
                aimVX += ((wantX - aimX) * w * w - 2 * z * w * aimVX) * h; aimX += aimVX * h
                aimVY += ((wantY - aimY) * w * w - 2 * z * w * aimVY) * h; aimY += aimVY * h
            }
        }
        panels = if (calm) .3f else .35f + .5f * sin(time * .33f) + .12f * sin(time * 1.4f)
        beam = if (target == null || satHidden) 0f else live * max(on, if (g.busy) busy else 0f) * chosenOr(scan != null) * (if (g.measuring && scan == null) 0f else 1f) * (turn.z(target[0], target[1], target[2]) * 4).coerceIn(0f, 1f)
        orient(g.idle && look == null, -oz * r, if (calm) 0f else .2f * sin(time * .37f) + .07f * sin(time * 1.63f) - spin * .12f)

        flags(g, ::k)
        autoShown = !satHidden && !(g.servers && g.tall)
        autoX = (satX - autoW / 2 + 6).coerceIn(8f, max(8f, g.width - autoW - 10)); autoY = k(autoY, satY - (abs(satAxes[1]) * 1.35f + .42f) * satSize - 34f, if (ready) 9f else 1e4f)

        val changed = turned || shift || busy > .01f || on + busy + dots + chosen + wave != before
        if (changed) globeFrame++
        if (still == changed) still = !changed
        inkFrame++
        ready = true; was = g
    }

    private fun chosenOr(scanning: Boolean) = if (scanning) 1f else chosen

    /** Nothing moves by itself: the loop may look around rarely instead of every frame. */
    fun resting(g: GlobeGoal, calm: Boolean, weak: Boolean) = still && !held && (calm || weak && g.idle && !g.auto) && abs(fill - (if (g.idle) 0f else 1f)) < .001f && abs(link - (if (g.on && g.spot != null) 1f else 0f)) < .001f &&
        abs(list - if (g.servers) 1f else 0f) < .002f && flags.values.none { it.alpha > .001f && it.alpha < .55f }

    private fun orient(idle: Boolean, depth: Float, wobble: Float) {
        val d = unit(aimX - satX, -(aimY - satY), if (idle) depth else -18f)
        var ax = unit(d[1] - d[2] * .12f, d[2] * 0f - d[0], d[0] * .12f)
        if (ax[0] < 0) ax = floatArrayOf(-ax[0], -ax[1], -ax[2])
        val up = floatArrayOf(-d[0], -d[1], -d[2])
        val z = floatArrayOf(ax[1] * up[2] - ax[2] * up[1], ax[2] * up[0] - ax[0] * up[2], ax[0] * up[1] - ax[1] * up[0])
        val c = cos(.5f + wobble); val s = sin(.5f + wobble)
        for (i in 0..2) { satAxes[i] = ax[i] * c + z[i] * s; satAxes[3 + i] = up[i]; satAxes[6 + i] = z[i] * c - ax[i] * s }
    }

    // --- flags -----------------------------------------------------------------------------------

    private class Pin(val spot: GlobeSpot, val f: GlobeFlag) { var x = f.px; var y = f.py }

    private fun flags(g: GlobeGoal, k: (Float, Float, Float) -> Float) {
        val quiet = g.idle && g.auto && !g.servers
        names = k(names, if (g.servers && g.tall) 0f else if (quiet) .75f else 1f, 7f)
        val lit = (scan ?: g.spot.takeIf { !g.auto || !g.idle && !g.measuring })?.id
        val live = ArrayList<Pin>()
        for (s in g.spots) {
            val f = flag(s.id)
            f.px = px(s.v); f.py = py(s.v); f.pz = turn.z(s.v[0], s.v[1], s.v[2])
            val seen = f.pz > (if (s.id == lit) .03f else .18f) && f.px > 4 && f.px < g.width - 4 && f.py > g.inset + 8 && (!g.servers || f.py < g.sheet - 8)
            if (seen) live += Pin(s, f)
            val goal = if (!seen || names < .05f && g.tall) 0f else if (s.id == lit || g.servers) 1f else .62f
            f.alpha = k(f.alpha, goal, 8f)
        }
        if (!g.servers) round(live, g, k) else columns(live, g, k)
        for (s in g.spots) { val f = flag(s.id); val seen = live.any { it.f === f }; if (!seen && f.alpha < .02f) f.placed = false; val show = f.alpha > .03f && f.placed; if (f.shown != show) f.shown = show }
    }

    private fun GlobeFlag.moveTo(nx: Float, ny: Float, s: Float, k: (Float, Float, Float) -> Float) {
        if (!placed) { x = nx; y = ny; placed = true } else { x = k(x, nx, s); y = k(y, ny, s) }
    }

    /** Home tab: round flags on their countries; neighbours push each other apart. */
    private fun round(live: List<Pin>, g: GlobeGoal, k: (Float, Float, Float) -> Float) {
        for (n in 0 until 60) {
            for (i in live.indices) for (j in 0 until i) {
                val a = live[i]; val b = live[j]
                val dx = a.x - b.x; val dy = a.y - b.y; val l = hypot(dx, dy).coerceAtLeast(.01f); val d = (31f - l) / 2
                if (d > 0) { a.x += dx / l * d; a.y += dy / l * d; b.x -= dx / l * d; b.y -= dy / l * d }
            }
            if (n < 45) for (p in live) { p.x += (p.f.px - p.x) * .06f; p.y += (p.f.py - p.y) * .06f }
        }
        for (p in live) p.f.moveTo((p.x - 14).coerceIn(6f, g.width - 34), p.y, 18f, k)
    }

    /** Servers tab: names in two columns beside Europe, WL Bypass next to its points. */
    private fun columns(live: List<Pin>, g: GlobeGoal, k: (Float, Float, Float) -> Float) {
        if (live.isEmpty()) return
        val home = live.filter { !it.spot.wl }
        val lo = home.minOfOrNull { it.f.px } ?: (g.width / 2); val hi = home.filter { it.spot.side == 1 }.maxOfOrNull { it.f.px } ?: (g.width / 2)
        val top = g.inset + 22f; val bottom = g.sheet - 24f
        for (left in booleanArrayOf(true, false)) {
            // the right column is one stack, WL Bypass above the countries: they never cover each other
            val col = live.filter { (it.spot.side == -1) == left }.sortedWith(compareBy({ if (it.spot.side == 2) 0 else 1 }, { it.f.py }, { it.spot.lon }))
            if (col.isEmpty()) continue
            val gap = min(38f, (bottom - top) / max(1, col.size - 1))
            val y = FloatArray(col.size) { col[it].f.py }
            repeat(60) { for (i in 1 until y.size) { val d = gap - (y[i] - y[i - 1]); if (d > 0) { y[i] += d / 2; y[i - 1] -= d / 2 } } }
            // the column stays between the status bar and the sheet; what is pushed keeps the gap
            y[y.size - 1] = min(y.last(), bottom); for (i in y.size - 2 downTo 0) y[i] = min(y[i], y[i + 1] - gap)
            y[0] = max(y[0], top); for (i in 1 until y.size) y[i] = max(y[i], y[i - 1] + gap)
            col.forEachIndexed { i, p ->
                val x = when (p.spot.side) { 2 -> p.f.px + 13; -1 -> lo - 30 - p.f.w; else -> hi + 30 }
                p.f.moveTo(x.coerceIn(8f, max(8f, g.width - 8 - p.f.w)), y[i], 14f, k)
            }
        }
    }

    // --- the link --------------------------------------------------------------------------------

    /** Points of the link from the button to the server: over the surface, bending round the horizon. */
    fun linkAt(g: GlobeGoal, u: Float, out: FloatArray) {
        val v = from ?: return
        val by = mix(g.button - 58f, g.sheet + 10f, list)
        val h = ((y - by) / r).coerceIn(-.95f, .95f)
        val a1 = h; val a2 = sqrt(1 - h * h)
        val qx = turn.x(v[0], v[1], v[2]); val qy = turn.y(v[0], v[1], v[2]); val qz = turn.z(v[0], v[1], v[2])
        val w = acos((a1 * qy + a2 * qz).coerceIn(-.9995f, .9995f)); val sw = sin(w)
        var sx = qy * a2 - qz * a1; var sy = -qx * a2; var sz = qx * a1
        val sl = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-4f); sx /= sl; sy /= sl; sz /= sl
        val a = sin((1 - u) * w) / sw; val b = sin(u * w) / sw; val arc = sin(PI.toFloat() * u)
        val lift = 1 + .1f * arc * min(1f, w); val side = .2f * arc * sw
        val px = qx * b * lift + sx * side; val py = (a1 * a + qy * b) * lift + sy * side; val pz = (a2 * a + qz * b) * lift + sz * side
        out[0] = x + px * r; out[1] = y - py * r
        out[2] = if (pz > 0 || hypot(px, py) > 1) 1f else 0f
    }

    companion object {
        private val HomeV = globeVec(40f, 38f)
        private val P0 = floatArrayOf(.64f, .86f, .56f)
        private val Q0: FloatArray = run {
            val q = floatArrayOf(-.42f, -.2f, .79f)
            val pp = P0[0] * P0[0] + P0[1] * P0[1] + P0[2] * P0[2]
            val d = (q[0] * P0[0] + q[1] * P0[1] + q[2] * P0[2]) / pp
            val r = FloatArray(3) { q[it] - d * P0[it] }
            val k = sqrt(pp) / sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2])
            FloatArray(3) { r[it] * k }
        }
        fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
        private fun unit(a: Float, b: Float, c: Float): FloatArray { val l = sqrt(a * a + b * b + c * c).coerceAtLeast(1e-4f); return floatArrayOf(a / l, b / l, c / l) }
        private fun angle(a: FloatArray, b: FloatArray) = acos((a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).coerceIn(-1f, 1f))
    }
}
