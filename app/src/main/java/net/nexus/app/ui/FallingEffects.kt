package net.nexus.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.nexus.app.data.AppTheme
import net.nexus.app.data.CustomParticles
import net.nexus.app.vpn.VpnState
import net.nexus.app.vpn.VpnStatus
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/** What falls on the home screen in a ready-made theme. */
val AppTheme.particles: CustomParticles get() = when (this) {
    AppTheme.SAKURA -> CustomParticles.SAKURA
    AppTheme.WINTER -> CustomParticles.SNOW
    AppTheme.ASH -> CustomParticles.ASH
    AppTheme.RAIN -> CustomParticles.RAIN
    AppTheme.METEOR -> CustomParticles.METEOR
    AppTheme.PRISM -> CustomParticles.PRISM
    AppTheme.MAPLE -> CustomParticles.MAPLE
    AppTheme.MEADOW -> CustomParticles.MEADOW
    else -> CustomParticles.NONE
}

/** [tint] null = the natural colours of the thing that falls. */
@Composable
fun FallingParticles(kind: CustomParticles, tint: Color? = null) = when (kind) {
    CustomParticles.NONE -> Unit
    CustomParticles.SAKURA -> SakuraPetalsOverlay(tint = tint)
    CustomParticles.SNOW -> WinterSnowOverlay(tint = tint)
    CustomParticles.ASH -> AshEmbersOverlay(tint = tint)
    CustomParticles.RAIN -> RainOverlay(tint)
    CustomParticles.METEOR -> MeteorOverlay(tint)
    CustomParticles.PRISM -> PrismOverlay(tint)
    CustomParticles.MAPLE -> MapleOverlay(tint)
    CustomParticles.MEADOW -> MeadowOverlay(tint)
}

/** Where the clock starts: far enough for everything to be in the air already. */
internal var fallStart = 20f

/** Seconds that only go forward: nothing jumps when a loop starts over. Stands still when animations are off in the system. */
@Composable
internal fun rememberFallClock(): FloatState {
    val time = remember { mutableFloatStateOf(fallStart) }
    val still = MotionPrefs.reduced
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        val from = time.floatValue; val start = withFrameNanos { it }
        while (true) withFrameNanos { time.floatValue = from + (it - start) / 1e9f }
    }
    return time
}

/** One thing in the air: fixed random numbers 0..1, each effect reads them its own way. */
private class Mote(r: java.util.Random) {
    val x = r.nextFloat(); val y = r.nextFloat(); val a = r.nextFloat(); val b = r.nextFloat()
    val c = r.nextFloat(); val phase = r.nextFloat() * 6.283f; val tone = r.nextInt(64)
}

@Composable
private fun rememberMotes(count: Int, seed: Long) = remember { java.util.Random(seed).let { r -> List(if (Perf.low) count * 2 / 3 else count) { Mote(r) } } }

private fun wrap(v: Float, size: Float) = ((v % size) + size) % size

/** Pseudo-random 0..1 for the n-th flight of a mote. */
private fun roll(n: Float, k: Float): Float { val v = sin(n * 12.9898f + k * 78.233f) * 43758.547f; return v - floor(v) }

private val lightInk @Composable get() = NX.isLightTheme

/** Rain in three depths, and drops that crawl down the glass in front of it: stop, gather, run on. */
@Composable
private fun RainOverlay(tint: Color?) {
    val clock = rememberFallClock(); val d = LocalDensity.current.density
    val rain = rememberMotes(72, 81); val beads = rememberMotes(13, 82)
    val light = lightInk
    val ink = tint ?: if (light) Color(0xFF4F7182) else Color(0xFFBFD6E2)
    val shine = if (light) Color(0xFF33505E) else Color.White
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val t = clock.floatValue; val w = size.width; val h = size.height
        val lean = .13f
        for (p in rain) {
            val near = p.a * p.a // most of the rain is far away
            val len = (11 + 24 * near) * d
            val fall = h + len * 2
            val y = wrap(p.y * fall + (330 + 430 * near) * d * t, fall) - len
            val x = wrap(p.x * (w + h * lean) - y * lean, w + 20 * d) - 10 * d
            val a = .13f + .25f * near; val s = (.8f + .8f * near) * d
            val head = Offset(x, y); val tail = Offset(x + len * lean, y - len)
            drawLine(ink, tail, head, s, StrokeCap.Round, alpha = a * .55f)
            drawLine(ink, Offset(x + len * lean * .45f, y - len * .45f), head, s, StrokeCap.Round, alpha = a)
        }
        for (p in beads) {
            val r = (1.7f + 2.1f * p.a) * d
            // stick and slip: the way down is a staircase with soft steps
            val run = t * (.028f + .035f * p.b) + p.y; val lap = floor(run); val u = run - lap
            val steps = 5f; val k = u * steps; val part = k - floor(k); val slip = ((part - .55f) / .45f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
            val y = (floor(k) + slip) / steps * (h + 60 * d) - 20 * d
            val x0 = roll(lap, p.x * 9) * w
            val x = x0 + sin(y / (46 * d) + p.phase) * 3.5f * d
            val trail = (18 + 60 * p.c) * d * (.35f + .65f * slip)
            drawLine(Brush.verticalGradient(listOf(Color.Transparent, ink.copy(alpha = .3f)), y - trail, y), Offset(x0 + sin((y - trail) / (46 * d) + p.phase) * 3.5f * d, y - trail), Offset(x, y - r), r * .75f, StrokeCap.Round)
            drawOval(ink.copy(alpha = .42f), Offset(x - r, y - r * 1.25f), androidx.compose.ui.geometry.Size(r * 2, r * 2.5f))
            drawCircle(shine.copy(alpha = .8f), r * .3f, Offset(x - r * .32f, y - r * .5f))
        }
    }
}

/** A clear night: still stars, fine dust sinking slowly, and now and then a meteor. */
@Composable
private fun MeteorOverlay(tint: Color?) {
    val clock = rememberFallClock(); val d = LocalDensity.current.density
    val stars = rememberMotes(44, 91); val dust = rememberMotes(16, 92); val meteors = rememberMotes(6, 93)
    val light = lightInk
    val ink = tint ?: if (light) Color(0xFF4C55B8) else Color(0xFFD9DDFF)
    val warm = tint ?: if (light) Color(0xFF8A5A00) else Color(0xFFFFE3B8)
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val t = clock.floatValue; val w = size.width; val h = size.height
        for (p in stars) {
            val blink = .55f + .45f * sin(t * (.5f + p.b * 1.3f) + p.phase)
            drawCircle(if (p.tone % 6 == 0) warm else ink, (.4f + .75f * p.a * p.a) * d, Offset(p.x * w, p.y * h), alpha = (.3f + .65f * p.a) * blink)
        }
        for (p in dust) {
            val fall = h + 20 * d
            val y = wrap(p.y * fall + (9 + 15 * p.a) * d * t, fall) - 10 * d
            drawCircle(ink, (.45f + .45f * p.b) * d, Offset(wrap(p.x * w + sin(t * .3f + p.phase) * 14 * d, w), y), alpha = .25f + .3f * p.c)
        }
        for (p in meteors) {
            val period = 4.6f + 3.6f * p.b; val at = t / period + p.a; val lap = floor(at); val u = (at - lap) * period / (.95f + .5f * p.c)
            if (u >= 1f) continue
            // flies in from the upper right, brightest in the middle of its way
            val way = (230 + 190 * roll(lap, p.b * 5)) * d; val glow = sin(u * PI.toFloat())
            val sx = (.25f + .95f * roll(lap, p.x * 7)) * w; val sy = (-.05f + .55f * roll(lap, p.y * 7)) * h
            val dx = -.79f; val dy = .61f
            val head = Offset(sx + dx * way * u, sy + dy * way * u); val len = min(way * u, (70 + 70 * p.c) * d)
            val tail = Offset(head.x - dx * len, head.y - dy * len)
            drawLine(Brush.linearGradient(listOf(Color.Transparent, ink.copy(alpha = .75f * glow)), tail, head), tail, head, 2f * d, StrokeCap.Round)
            drawCircle(if (light) warm else Color.White, 1.4f * d, head, alpha = glow)
        }
    }
}

private val Spectrum = listOf(0xFFFF5A6E, 0xFFFFA23E, 0xFFFFE45C, 0xFF5CF08D, 0xFF4FC6FF, 0xFF9A7BFF).map { Color(it) }

/** A splinter: corners around the middle (angle, distance) and the point where its facets meet. */
private class Shard(p: Mote, seed: Int) {
    val n = 3 + p.tone % 3
    private val r = java.util.Random(seed * 31L + 7)
    val angle = FloatArray(n) { (it + r.nextFloat() * .6f - .3f) / n * 2 * PI.toFloat() }
    val far = FloatArray(n) { .6f + .55f * r.nextFloat() }
    val mx = r.nextFloat() * .5f - .25f; val my = r.nextFloat() * .5f - .25f
    val x = FloatArray(n); val y = FloatArray(n)
}

/** Splinters of glass turning on the way down: cold while the VPN is off, once it is on a rainbow plays inside them. */
@Composable
private fun PrismOverlay(tint: Color?) {
    val clock = rememberFallClock(); val d = LocalDensity.current.density
    val motes = rememberMotes(18, 95); val shards = remember(motes) { motes.mapIndexed { i, p -> Shard(p, i) } }
    val light = lightInk
    val status by VpnState.status.collectAsStateWithLifecycle()
    val lit = animateFloatAsState(if (status == VpnStatus.CONNECTED) 1f else .12f, tween(1100), label = "prismLit")
    val glass = tint ?: if (light) Color(0xFF6C7488) else Color(0xFFDDE3F2)
    val path = remember { Path() }
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val t = clock.floatValue; val w = size.width; val h = size.height; val k = lit.value
        for (i in motes.indices) {
            val p = motes[i]; val s = shards[i]
            val near = (i + .5f) / motes.size; val r = (8 + 20 * near * near) * d
            val fall = h + 90 * d
            val cy = wrap(p.y * fall + (13 + 27 * near) * d * t, fall) - 45 * d
            val cx = p.x * w + sin(t * .28f + p.phase) * 14 * d
            val turn = p.phase + t * (p.b - .5f) * .8f; val flip = p.a * 6.28f + t * (.25f + .45f * p.c)
            val ca = cos(turn); val sa = sin(turn); val thin = .15f + .85f * abs(cos(flip))
            fun px(x: Float, y: Float) = cx + (x * thin * ca - y * sa) * r
            fun py(x: Float, y: Float) = cy + (x * thin * sa + y * ca) * r
            for (j in 0 until s.n) { val x = cos(s.angle[j]) * s.far[j]; val y = sin(s.angle[j]) * s.far[j] * 1.25f; s.x[j] = px(x, y); s.y[j] = py(x, y) }
            val m = Offset(px(s.mx, s.my), py(s.mx, s.my)); val depth = .35f + .65f * near
            for (j in 0 until s.n) {
                val e = (j + 1) % s.n; val a = Offset(s.x[j], s.y[j]); val b = Offset(s.x[e], s.y[e])
                // each facet catches the light at its own moment of the turn
                val shine = .5f + .5f * sin(flip * 2 + j * 2.1f + turn)
                val c1 = tint ?: Spectrum[(j * 2 + i) % 6]; val c2 = tint ?: Spectrum[(j * 2 + i + 2) % 6]
                path.rewind(); path.moveTo(a.x, a.y); path.lineTo(b.x, b.y); path.lineTo(m.x, m.y); path.close()
                drawPath(path, glass, alpha = depth * (.05f + .24f * shine * shine))
                drawPath(path, Brush.linearGradient(listOf(c1, c2), a, b), alpha = k * depth * (.1f + .4f * shine))
                drawLine(androidx.compose.ui.graphics.lerp(glass, c1, k * .8f), a, b, .9f * d, alpha = depth * (.4f + .55f * shine))
                drawLine(glass, a, m, .6f * d, alpha = depth * (.15f + .2f * shine))
            }
        }
    }
}

/** Right half of a maple leaf, tip up, one unit from the middle to the tip. */
private val MapleHalf = floatArrayOf(0f, -1f, .13f, -.72f, .28f, -.79f, .21f, -.35f, .45f, -.6f, .51f, -.45f, .83f, -.5f, .72f, -.22f, .86f, -.13f, .4f, .22f, .46f, .39f, .05f, .32f)

private fun mapleLeaf() = Path().apply {
    val m = MapleHalf; val n = m.size / 2
    moveTo(m[0], m[1])
    for (i in 1 until n) lineTo(m[i * 2], m[i * 2 + 1])
    for (i in n - 1 downTo 1) lineTo(-m[i * 2], m[i * 2 + 1])
    close()
}

/** Maple leaves: they rock from side to side and turn over on the way down. */
@Composable
private fun MapleOverlay(tint: Color?) {
    val clock = rememberFallClock(); val d = LocalDensity.current.density
    val leaves = rememberMotes(19, 57)
    val leaf = remember { mapleLeaf() }
    val tones = remember(tint) { tint?.let { particleShades(it) } ?: listOf(Color(0xFFC2542D), Color(0xFFA63A2B), Color(0xFFD98A3A), Color(0xFF8E4A2A), Color(0xFFE0B05A)) }
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val t = clock.floatValue; val w = size.width; val h = size.height
        for (p in leaves) {
            val r = (8f + 7.5f * p.a) * d; val fall = h + 60 * d
            val swing = t * (.8f + .7f * p.b) + p.phase; val rock = sin(swing)
            // slower at the ends of the swing, like a real leaf
            val y = wrap(p.y * fall + (30 + 34 * p.a) * d * t + cos(swing * 2) * 5 * d, fall) - 30 * d
            val x = wrap(p.x * w + 9 * d * t + rock * (22 + 20 * p.c) * d, w + 40 * d) - 20 * d
            val turn = cos(t * (.5f + .8f * p.c) + p.phase * 2); val face = if (abs(turn) < .18f) .18f else abs(turn)
            val tone = tones[p.tone % tones.size]; val body = if (turn < 0) androidx.compose.ui.graphics.lerp(tone, Color.Black, .22f) else tone
            val a = .62f + .36f * p.a
            withTransform({ translate(x, y); rotate(rock * 34f + p.phase * 57f + t * (p.b - .5f) * 26f, Offset.Zero); scale(r * face, r, Offset.Zero) }) {
                drawPath(leaf, body, alpha = a)
                val vein = androidx.compose.ui.graphics.lerp(body, Color.Black, .35f)
                drawLine(body, Offset(0f, .3f), Offset(.07f, .92f), .075f, StrokeCap.Round, alpha = a)
                drawLine(vein, Offset(0f, .3f), Offset(0f, -.7f), .05f, alpha = a * .7f)
                drawLine(vein, Offset(0f, .25f), Offset(.56f, -.34f), .045f, alpha = a * .6f)
                drawLine(vein, Offset(0f, .25f), Offset(-.56f, -.34f), .045f, alpha = a * .6f)
            }
        }
    }
}

/** Dandelion seeds: a parachute of hairs with the seed hanging under it, swinging in the air. */
@Composable
private fun MeadowOverlay(tint: Color?) {
    val clock = rememberFallClock(); val d = LocalDensity.current.density
    val seeds = rememberMotes(17, 44)
    val light = lightInk
    val hair = tint ?: if (light) Color(0xFF6B7A45) else Color(0xFFF3F1DF)
    val seed = tint?.let { androidx.compose.ui.graphics.lerp(it, Color.Black, .3f) } ?: if (light) Color(0xFF5A4A22) else Color(0xFFBFA76A)
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val t = clock.floatValue; val w = size.width; val h = size.height
        for (p in seeds) {
            val r = (8 + 9 * p.a) * d; val fall = h + 80 * d
            val y = wrap(p.y * fall + (13 + 17 * p.a) * d * t + sin(t * .55f + p.phase) * 7 * d, fall) - 40 * d
            val gust = sin(t * (.35f + .3f * p.b) + p.phase)
            val x = wrap(p.x * w + (5 + 9 * p.c) * d * t + gust * 26 * d, w + 50 * d) - 25 * d
            val a = .32f + .45f * p.a; val open = 1f + .07f * sin(t * 1.3f + p.phase)
            withTransform({ translate(x, y); rotate(cos(t * (.35f + .3f * p.b) + p.phase) * 17f, Offset.Zero) }) {
                val knot = Offset(0f, r * .25f)
                for (i in 0..10) {
                    val k = (i - 5) / 5f; val g = k * 1.2f * open; val l = r * (1.02f - .1f * abs(k))
                    val end = Offset(knot.x + sin(g) * l, knot.y - cos(g) * l)
                    drawLine(hair, knot, end, .6f * d, StrokeCap.Round, alpha = a * .75f)
                    drawCircle(hair, .75f * d, end, alpha = a)
                }
                drawLine(hair, knot, Offset(0f, r * 1.25f), .7f * d, StrokeCap.Round, alpha = a * .85f)
                drawLine(seed, Offset(0f, r * 1.25f), Offset(0f, r * 1.52f), 1.9f * d, StrokeCap.Round, alpha = min(1f, a + .25f))
            }
        }
    }
}
