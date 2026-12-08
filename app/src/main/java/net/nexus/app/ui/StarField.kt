package net.nexus.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Finger on the screen, fed from MainActivity.dispatchTouchEvent (window px; the sky is full screen). */
object StarTouch {
    @Volatile var x = 0f
    @Volatile var y = 0f
    @Volatile var down = false
    /** Taps waiting to launch a shooting star from where the finger lifted. */
    val taps = java.util.concurrent.ConcurrentLinkedQueue<Offset>()
    private var downAt = 0L
    private var dx = 0f
    private var dy = 0f

    fun feed(ev: android.view.MotionEvent) {
        x = ev.rawX; y = ev.rawY
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { down = true; downAt = ev.eventTime; dx = x; dy = y }
            android.view.MotionEvent.ACTION_UP -> {
                down = false
                val moved = kotlin.math.abs(x - dx) + kotlin.math.abs(y - dy)
                if (ev.eventTime - downAt < 250 && moved < 30f && taps.size < 4) taps.add(Offset(x, y))
            }
            android.view.MotionEvent.ACTION_CANCEL -> down = false
        }
    }
}

/** Sky settings, set by MainActivity from Settings. */
object StarPrefs {
    var level by androidx.compose.runtime.mutableIntStateOf(3)
    var shooting by androidx.compose.runtime.mutableIntStateOf(2)
}

/**
 * A star lives: fades in somewhere random, scintillates (irregular twinkle from two unrelated
 * frequencies plus rare quick sparkles, like real air turbulence), fades out, is born elsewhere.
 * Brightness follows a power law: most stars are faint pinpricks, a few are bright; colour is a
 * subtle temperature (blue-white, white, warm, rarely orange).
 */
private class Star {
    var x = 0f; var y = 0f; var s = 0f; var f1 = 1f; var f2 = 1f; var ph = 0f; var ph2 = 0f
    var age = 0f; var life = 1f
    var vx = 0f; var vy = 0f
    var glow = 0f              // brightens near the finger
    var sparkle = 0f           // brief scintillation flash
    var tint = 0               // index into STAR_TINTS

    fun born(first: Boolean) {
        x = Random.nextFloat(); y = Random.nextFloat()
        val u = Random.nextFloat()
        s = u * u * u // power law: few bright stars
        f1 = 0.7f + Random.nextFloat() * 1.6f; f2 = 2.3f + Random.nextFloat() * 3.1f
        ph = Random.nextFloat() * 6.28f; ph2 = Random.nextFloat() * 6.28f
        life = 9f + Random.nextFloat() * 22f
        age = if (first) Random.nextFloat() * life else 0f
        // the sky turns very slowly; individual stars barely move
        vx = (Random.nextFloat() - 0.5f) * 0.0012f; vy = (Random.nextFloat() - 0.5f) * 0.0008f
        glow = 0f; sparkle = 0f
        val t = Random.nextFloat()
        tint = when { t < 0.22f -> 1; t < 0.34f -> 2; t < 0.38f -> 3; else -> 0 }
    }
}

/** white, blue-white, warm, orange (multiplied over the white dot). */
private val STAR_TINTS = listOf(
    androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFFFFFFF), androidx.compose.ui.graphics.BlendMode.Modulate),
    androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFCFDDFF), androidx.compose.ui.graphics.BlendMode.Modulate),
    androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFFFF1D6), androidx.compose.ui.graphics.BlendMode.Modulate),
    androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFFFC9A0), androidx.compose.ui.graphics.BlendMode.Modulate),
)

private class Meteor(val start: Offset, val dir: Offset, val speed: Float, val len: Float) {
    var t = 0f
    val flight = 0.8f + Random.nextFloat() * 0.6f
}

/** Stars per level 1..5 and seconds between shooting stars per level 0..4 (0 = none). */
fun starCountFor(level: Int) = 56 + 40 * (level.coerceIn(1, 5) - 1)
// Top level is a real starfall: a shooting star every ~0.5 s, often two or three together.
private fun meteorEvery(level: Int) = when (level) { 1 -> 14f; 2 -> 6f; 3 -> 2.4f; 4 -> 0.5f; else -> 0f }
private fun meteorBurst(level: Int) = when (level) { 4 -> 0.45f; 3 -> 0.2f; else -> 0.1f }

/** One soft white dot (bright core, feathered edge), drawn scaled for every star: no hard disc edges. */
private val softDot: androidx.compose.ui.graphics.ImageBitmap by lazy {
    val n = 48
    val bmp = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    p.shader = android.graphics.RadialGradient(
        n / 2f, n / 2f, n / 2f,
        intArrayOf(0xFFFFFFFF.toInt(), 0xCCFFFFFF.toInt(), 0x40FFFFFF, 0x00FFFFFF),
        floatArrayOf(0f, 0.18f, 0.45f, 1f),
        android.graphics.Shader.TileMode.CLAMP,
    )
    c.drawCircle(n / 2f, n / 2f, n / 2f, p)
    bmp.asImageBitmap()
}

/**
 * Living starry sky for Liquid Glass: stars fade in and out at new places, twinkle and drift; the
 * finger pushes nearby stars aside and lights them up; a tap launches a shooting star; shooting
 * stars fly on their own with glowing tails. ~30 fps while calm, full rate while anything moves fast.
 */
@Composable
fun StarField(modifier: Modifier = Modifier, level: Int = 3, shooting: Int = 2, interactive: Boolean = true) {
    // slow phones: fewer stars (every sky frame also re-renders the glass over it)
    val n = if (Perf.low) minOf(starCountFor(level), 48) else starCountFor(level)
    val stars = remember(n) { List(n) { Star().apply { born(true) } } }
    val meteors = remember { ArrayList<Meteor>() }
    var frame by remember { mutableLongStateOf(0L) }
    val size = remember { floatArrayOf(1f, 1f, 0f, 0f) } // w, h, window x/y of the canvas
    val every = meteorEvery(shooting)

    fun launch(from: Offset?, w: Float, h: Float, unit: Float) {
        val fromLeft = from?.let { it.x < w / 2 } ?: Random.nextBoolean()
        val ang = ((14f + Random.nextFloat() * 30f) * PI / 180f).toFloat()
        val dir = Offset(if (fromLeft) cos(ang) else -cos(ang), sin(ang))
        val start = from ?: Offset(
            w * (if (fromLeft) Random.nextFloat() * 0.5f else 0.5f + Random.nextFloat() * 0.5f),
            h * Random.nextFloat() * 0.45f,
        )
        meteors += Meteor(start, dir, (520f + Random.nextFloat() * 420f) * unit, (70f + Random.nextFloat() * 90f) * unit)
    }

    LaunchedEffect(n, every) {
        var last = 0L
        var nextMeteor = if (every > 0f) 2f + Random.nextFloat() * every else Float.MAX_VALUE
        while (true) {
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.1f)
            last = now
            val (w, h) = size[0] to size[1]
            val unit = w / 400f
            for (st in stars) {
                st.age += dt
                if (st.age >= st.life) st.born(false)
                st.x += st.vx * dt; st.y += st.vy * dt
                if (st.x < -0.02f || st.x > 1.02f || st.y < -0.02f || st.y > 1.02f) st.born(false)
                // finger: nearby stars only get a little brighter (they used to be shoved aside and
                // swell up, which looked like jelly); the glow eases in and out
                if (interactive && StarTouch.down) {
                    val px = st.x * w - (StarTouch.x - size[2]); val py = st.y * h - (StarTouch.y - size[3])
                    val d2 = px * px + py * py
                    val r = 120f * unit
                    if (d2 < r * r) {
                        val f = 1f - sqrt(d2) / r
                        st.glow += (f - st.glow) * (1f - exp(-dt * 6f))
                    }
                }
                st.glow *= exp(-dt * 1.5f)
                // rare scintillation flash, more often for brighter stars
                if (Random.nextFloat() < dt * (0.02f + 0.12f * st.s)) st.sparkle = 1f
                st.sparkle *= exp(-dt * 7f)
            }
            if (interactive) while (true) {
                val tap = StarTouch.taps.poll() ?: break
                launch(Offset(tap.x - size[2], tap.y - size[3]), w, h, unit)
            }
            nextMeteor -= dt
            if (nextMeteor <= 0f && every > 0f) {
                launch(null, w, h, unit)
                if (Random.nextFloat() < meteorBurst(shooting)) launch(null, w, h, unit) // often two at once at the top level
                if (shooting >= 4 && Random.nextFloat() < 0.2f) launch(null, w, h, unit)
                nextMeteor = every * (0.5f + Random.nextFloat())
            }
            meteors.forEach { it.t += dt }
            meteors.removeAll { it.t > it.flight }
            while (meteors.size > (if (Perf.low) 6 else 14)) meteors.removeAt(0)
            frame = now
            // calm sky: no need for every vsync (each backdrop frame re-renders the glass)
            if (meteors.isEmpty() && !StarTouch.down) delay(if (Perf.low) 45 else 28)
        }
    }

    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        frame
        size[0] = this.size.width; size[1] = this.size.height
        val unit = 1.dp.toPx()
        for (st in stars) {
            // slow fade in (2.5 s) and out (3 s): stars appear and vanish, they never pop
            val life = smooth((st.age / 2.5f).coerceAtMost(1f)) * smooth(((st.life - st.age) / 3f).coerceIn(0f, 1f))
            // scintillation: two unrelated frequencies + a rare flash; faint stars flicker less
            val t = st.age
            val sc = 0.5f * sin(t * st.f1 + st.ph) + 0.3f * sin(t * st.f2 + st.ph2) + 0.2f * sin(t * (st.f1 + st.f2) * 1.9f)
            val depth = 0.18f + 0.32f * st.s
            val tw = (1f + sc * depth + st.sparkle * 0.6f).coerceAtLeast(0.2f)
            val base = 0.10f + 0.70f * st.s
            val a = (base * tw + st.glow * 0.35f).coerceIn(0f, 1f) * life
            if (a <= 0.01f) continue
            val r = (1.1f + st.s * 2.6f + st.sparkle * 0.8f) * unit // feathered dot; the core is ~1/5 of it
            val cx = st.x * this.size.width; val cy = st.y * this.size.height
            val d = (r * 2f).toInt().coerceAtLeast(2)
            drawImage(
                softDot, srcOffset = IntOffset.Zero, srcSize = IntSize(softDot.width, softDot.height),
                dstOffset = IntOffset((cx - d / 2f).toInt(), (cy - d / 2f).toInt()), dstSize = IntSize(d, d),
                alpha = a, colorFilter = STAR_TINTS[st.tint], filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
            )
            // the brightest few get a faint halo and thin diffraction glints that breathe with the twinkle
            if (st.s > 0.55f) {
                val g = ((st.s - 0.55f) / 0.45f) * a
                val hd = (r * 5f).toInt()
                drawImage(
                    softDot, srcOffset = IntOffset.Zero, srcSize = IntSize(softDot.width, softDot.height),
                    dstOffset = IntOffset((cx - hd / 2f).toInt(), (cy - hd / 2f).toInt()), dstSize = IntSize(hd, hd),
                    alpha = 0.12f * g, colorFilter = STAR_TINTS[st.tint], filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
                )
                val len = r * (3.2f + 1.6f * tw)
                val sw = 0.6f * unit
                val c0 = Color.White.copy(alpha = 0.55f * g)
                drawLine(Brush.horizontalGradient(listOf(Color.Transparent, c0, Color.Transparent), cx - len, cx + len), Offset(cx - len, cy), Offset(cx + len, cy), sw)
                drawLine(Brush.verticalGradient(listOf(Color.Transparent, c0, Color.Transparent), cy - len, cy + len), Offset(cx, cy - len), Offset(cx, cy + len), sw)
            }
        }
        for (m in meteors) {
            val p = m.t / m.flight
            val head = m.start + m.dir * (m.speed * m.t)
            val fade = if (p < 0.12f) p / 0.12f else ((1f - p) / 0.88f).coerceAtLeast(0f)
            val tail = head - m.dir * (m.len * (0.5f + 0.5f * fade))
            drawLine(
                Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.18f * fade)), start = tail, end = head),
                start = tail, end = head, strokeWidth = 5f * unit, cap = StrokeCap.Round,
            )
            drawLine(
                Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.85f * fade)), start = tail, end = head),
                start = tail, end = head, strokeWidth = 1.6f * unit, cap = StrokeCap.Round,
            )
            drawCircle(Color.White.copy(alpha = 0.3f * fade), radius = 5f * unit, center = head)
            drawCircle(Color.White.copy(alpha = 0.95f * fade), radius = 1.5f * unit, center = head)
        }
    }
}

private fun smooth(x: Float): Float = x * x * (3f - 2f * x)
