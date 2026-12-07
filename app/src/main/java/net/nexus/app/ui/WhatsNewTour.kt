package net.nexus.app.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import net.nexus.app.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * One-time "what's new in 5.0" tour. Shown once after sign-in to everyone who installs or updates
 * to 5.0 (new installs see it after the sign-in screen), skippable at any page, never again after.
 */
object WhatsNew {
    private const val VERSION = "5.0.0"
    private const val PREFS = "whats_new"
    private const val KEY = "seen"

    fun shouldShow(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) != VERSION

    fun markSeen(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, VERSION).apply()
    }
}

private const val PAGES = 5

/** Per-page hue of the background glow, so every swipe recolours the whole screen. */
private val PageHues = floatArrayOf(262f, 200f, 320f, 150f, 28f)

private fun hue(h: Float, s: Float = 0.75f, v: Float = 1f) =
    Color(android.graphics.Color.HSVToColor(floatArrayOf(((h % 360f) + 360f) % 360f, s, v)))

@Composable
fun WhatsNewTour(onTick: () -> Unit, onDone: () -> Unit) {
    val pager = rememberPagerState(pageCount = { PAGES })
    val scope = rememberCoroutineScope()
    val dark = !NX.isLightTheme
    val ink = if (dark) Color.White else Color(0xFF14121C)
    val base = if (dark) Color(0xFF07060C) else Color(0xFFF6F4FB)

    // whole-tour entrance: everything rises and fades in once
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    var leaving by remember { mutableStateOf(false) }
    val exit = remember { Animatable(0f) }
    LaunchedEffect(leaving) {
        if (leaving) { exit.animateTo(1f, tween(380, easing = FastOutSlowInEasing)); onDone() }
    }
    fun finish() { if (!leaving) leaving = true }

    LaunchedEffect(pager) {
        var last = pager.currentPage
        androidx.compose.runtime.snapshotFlow { pager.currentPage }.collect { if (it != last) { last = it; onTick() } }
    }
    BackHandler {
        if (pager.currentPage > 0) scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } else finish()
    }

    // continuous page position (0..4) drives the background colour between pages
    val pos = pager.currentPage + pager.currentPageOffsetFraction
    val i0 = pos.toInt().coerceIn(0, PAGES - 1)
    val i1 = (i0 + 1).coerceAtMost(PAGES - 1)
    val f = (pos - i0).coerceIn(0f, 1f)
    val glowHue = PageHues[i0] + (PageHues[i1] - PageHues[i0]) * f

    val inf = rememberInfiniteTransition(label = "wn")
    val drift by inf.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "drift")

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                alpha = enter.value * (1f - exit.value)
                val s = 1f + 0.04f * exit.value
                scaleX = s; scaleY = s
            }
            .background(base)
            .clickable(remember { MutableInteractionSource() }, indication = null) {} // swallow touches to the app below
    ) {
        // living background: two soft glows that orbit slowly and take the page's colour
        Canvas(Modifier.fillMaxSize()) {
            val a = hue(glowHue, 0.8f, 1f)
            val b = hue(glowHue + 55f, 0.7f, 1f)
            val r = size.maxDimension * 0.62f
            val c1 = Offset(size.width * (0.25f + 0.12f * cos(drift)), size.height * (0.22f + 0.06f * sin(drift)))
            val c2 = Offset(size.width * (0.8f + 0.1f * sin(drift * 1.3f)), size.height * (0.72f + 0.07f * cos(drift)))
            val k = if (dark) 0.42f else 0.30f
            drawCircle(Brush.radialGradient(listOf(a.copy(alpha = k), Color.Transparent), c1, r), r, c1)
            drawCircle(Brush.radialGradient(listOf(b.copy(alpha = k * 0.8f), Color.Transparent), c2, r * 0.9f), r * 0.9f, c2)
        }

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // top bar: page counter + skip
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
                    .graphicsLayer { translationY = (1f - enter.value) * -40f },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${pager.currentPage + 1} / $PAGES", color = ink.copy(alpha = 0.5f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                if (pager.currentPage < PAGES - 1) {
                    Text(
                        stringResource(R.string.wn_skip), color = ink.copy(alpha = 0.75f), fontSize = 15.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { finish() }.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }

            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                TourPage(page, pager, ink, glowHue, drift)
            }

            // bottom: stretching page dots + morphing button
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 20.dp)
                    .graphicsLayer { translationY = (1f - enter.value) * 60f },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(PAGES) { i ->
                        val near = (1f - abs(pos - i)).coerceIn(0f, 1f)
                        Box(
                            Modifier.height(8.dp).width((8 + 20 * near).dp).clip(RoundedCornerShape(50))
                                .background(lerp(ink.copy(alpha = 0.22f), hue(glowHue, 0.65f, if (dark) 1f else 0.8f), near))
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
                val last = pager.currentPage == PAGES - 1
                val btnW by animateDpAsState(if (last) 260.dp else 180.dp, spring(dampingRatio = 0.62f, stiffness = 420f), label = "btnW")
                val btnColor by animateColorAsState(hue(glowHue, 0.62f, if (dark) 1f else 0.78f), label = "btnColor")
                Box(
                    Modifier.width(btnW).height(56.dp).clip(RoundedCornerShape(28.dp))
                        .background(Brush.horizontalGradient(listOf(btnColor, lerp(btnColor, hue(glowHue + 40f, 0.6f, 1f), 0.6f))))
                        .clickable {
                            if (last) finish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(if (last) R.string.wn_go else R.string.wn_next),
                        color = if (btnColor.luminance() > 0.55f) Color(0xFF14121C) else Color.White,
                        fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

@Composable
private fun TourPage(page: Int, pager: PagerState, ink: Color, glowHue: Float, drift: Float) {
    val titles = intArrayOf(R.string.wn_t0, R.string.wn_t1, R.string.wn_t2, R.string.wn_t3, R.string.wn_t4)
    val bodies = intArrayOf(R.string.wn_b0, R.string.wn_b1, R.string.wn_b2, R.string.wn_b3, R.string.wn_b4)
    // -1..1: how far this page is from the centre; drives parallax, scale and fade
    val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(260.dp).graphicsLayer {
                translationX = off * size.width * 0.45f // hero lags behind the text
                val s = 1f - 0.18f * abs(off).coerceAtMost(1f)
                scaleX = s; scaleY = s
                alpha = 1f - 0.7f * abs(off).coerceAtMost(1f)
                rotationZ = off * -12f
            },
            contentAlignment = Alignment.Center,
        ) {
            when (page) {
                0 -> HeroLive(glowHue, ink)
                1 -> HeroStyles(glowHue, ink)
                2 -> HeroTheme(drift)
                3 -> HeroWidgets(glowHue, ink)
                else -> HeroReady(glowHue, ink)
            }
        }
        Spacer(Modifier.height(36.dp))
        Text(
            stringResource(titles[page]), color = ink, fontSize = 32.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, lineHeight = 36.sp,
            modifier = Modifier.graphicsLayer { translationX = off * -60f; alpha = 1f - abs(off).coerceAtMost(1f) },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(bodies[page]), color = ink.copy(alpha = 0.72f), fontSize = 16.sp, lineHeight = 23.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { translationX = off * -120f; alpha = 1f - 1.4f * abs(off).coerceAtMost(0.71f) },
        )
    }
}

/** Page 1: the "Live" power button shape morphing through its cycle, with a glow and "5.0". */
@Composable
private fun HeroLive(glowHue: Float, ink: Color) {
    val inf = rememberInfiniteTransition(label = "live")
    val t by inf.animateFloat(0f, ButtonShapes.LIVE_CYCLE.size.toFloat(), infiniteRepeatable(tween(ButtonShapes.LIVE_CYCLE.size * 1500, easing = LinearEasing)), label = "t")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "spin")
    val pulse by inf.animateFloat(0.92f, 1.06f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val path = remember { Path() }
    val shapes = remember { ButtonShapes.LIVE_CYCLE.map { ButtonShapes.radii(it) } }
    Canvas(Modifier.fillMaxSize()) {
        val i = t.toInt() % shapes.size
        val local = t - t.toInt()
        // hold each shape, then morph quickly into the next one
        val m = ((local - 0.55f) / 0.45f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        val r = ButtonShapes.morph(shapes[i], shapes[(i + 1) % shapes.size], m)
        val c = center
        val rad = size.minDimension * 0.34f
        val col = hue(glowHue, 0.7f, 1f)
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.55f), Color.Transparent), c, rad * 1.9f * pulse), rad * 1.9f * pulse, c)
        ButtonShapes.path(path, r, c.x, c.y, rad, rotation = spin)
        drawPath(path, Brush.linearGradient(listOf(col, hue(glowHue + 50f, 0.65f, 1f)), Offset(c.x - rad, c.y - rad), Offset(c.x + rad, c.y + rad)))
        drawPath(path, Color.White.copy(alpha = 0.35f), style = Stroke(2.dp.toPx()))
        // orbiting sparks
        repeat(3) { k ->
            val a = (spin * 2.2f + k * 120f) * PI.toFloat() / 180f
            val p = Offset(c.x + cos(a) * rad * 1.45f, c.y + sin(a) * rad * 1.45f)
            drawCircle(ink.copy(alpha = 0.8f), 3.dp.toPx(), p)
        }
    }
    Text("5.0", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Black)
}

/** Page 2: three mini power buttons, one per style, taking turns in the spotlight. */
@Composable
private fun HeroStyles(glowHue: Float, ink: Color) {
    val inf = rememberInfiniteTransition(label = "styles")
    val t by inf.animateFloat(0f, 3f, infiniteRepeatable(tween(4800, easing = LinearEasing)), label = "t")
    val shine by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "shine")
    val m3Shape = remember { ButtonShapes.radii("cookie9") }
    val path = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        val col = hue(glowHue, 0.65f, 1f)
        val slot = size.width / 3f
        for (k in 0 until 3) {
            // how much this style is in the spotlight (smooth bump around its turn)
            var d = abs(t - k - 0.5f); d = minOf(d, 3f - d)
            val focus = (1f - d / 1.2f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
            val cx = slot * k + slot / 2f
            val cy = size.height / 2f - 18.dp.toPx() * focus
            val r = slot * (0.30f + 0.10f * focus)
            when (k) {
                0 -> { // Material 3: tonal container + expressive cookie shape
                    drawRoundRect(col.copy(alpha = 0.22f), Offset(cx - r * 1.25f, cy - r * 1.25f), Size(r * 2.5f, r * 2.5f), CornerRadius(r * 0.7f))
                    ButtonShapes.path(path, m3Shape, cx, cy, r, rotation = t * 60f)
                    drawPath(path, col)
                }
                1 -> { // Liquid Glass: clear lens with a moving specular highlight
                    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), col.copy(alpha = 0.35f)), Offset(cx, cy), r), r, Offset(cx, cy))
                    drawCircle(Color.White.copy(alpha = 0.7f), r, Offset(cx, cy), style = Stroke(1.5.dp.toPx()))
                    val a = shine * 2f * PI.toFloat()
                    drawCircle(Color.White.copy(alpha = 0.85f), r * 0.16f, Offset(cx + cos(a) * r * 0.55f, cy + sin(a) * r * 0.55f))
                }
                else -> { // Fluent: acrylic card with a reveal border
                    drawRoundRect(ink.copy(alpha = 0.08f), Offset(cx - r * 1.2f, cy - r * 1.2f), Size(r * 2.4f, r * 2.4f), CornerRadius(8.dp.toPx()))
                    drawRoundRect(
                        Brush.sweepGradient(listOf(col, Color.Transparent, hue(glowHue + 60f), Color.Transparent, col), Offset(cx, cy)),
                        Offset(cx - r * 1.2f, cy - r * 1.2f), Size(r * 2.4f, r * 2.4f), CornerRadius(8.dp.toPx()), style = Stroke(1.5.dp.toPx()),
                    )
                    drawCircle(col, r * 0.7f, Offset(cx, cy))
                }
            }
            drawPowerGlyph(Offset(cx, cy), r * 0.42f, if (k == 1) Color.White else Color.White.copy(alpha = 0.95f))
        }
    }
}

/** Page 3: a ring of colour swatches orbiting a shape that keeps repainting itself. */
@Composable
private fun HeroTheme(drift: Float) {
    val inf = rememberInfiniteTransition(label = "theme")
    val h by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "h")
    val shapes = remember { listOf("flower", "clover8", "sunny", "cookie6").map { ButtonShapes.radii(it) } }
    val path = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        val c = center
        val ring = size.minDimension * 0.42f
        repeat(10) { k ->
            val a = drift + k * (2 * PI.toFloat() / 10)
            val p = Offset(c.x + cos(a) * ring, c.y + sin(a) * ring)
            val sel = abs(((h / 36f) % 10f) - k) < 0.5f
            drawCircle(hue(k * 36f, 0.7f, 1f), (if (sel) 15 else 10).dp.toPx(), p)
            if (sel) drawCircle(Color.White, 15.dp.toPx(), p, style = Stroke(2.dp.toPx()))
        }
        val st = (h / 90f)
        val i = st.toInt() % shapes.size
        val m = (st - st.toInt()).let { ((it - 0.6f) / 0.4f).coerceIn(0f, 1f) }
        ButtonShapes.path(path, ButtonShapes.morph(shapes[i], shapes[(i + 1) % shapes.size], m), c.x, c.y, size.minDimension * 0.24f, rotation = h)
        val col = hue(h, 0.7f, 1f)
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.5f), Color.Transparent), c, size.minDimension * 0.4f), size.minDimension * 0.4f, c)
        drawPath(path, Brush.linearGradient(listOf(col, hue(h + 60f, 0.6f, 1f)), Offset(c.x - 80f, c.y - 80f), Offset(c.x + 80f, c.y + 80f)))
        drawPowerGlyph(c, size.minDimension * 0.09f, Color.White)
    }
}

/** Page 4: a home-screen grid where one widget grows from a 1x1 button to a full panel. */
@Composable
private fun HeroWidgets(glowHue: Float, ink: Color) {
    val inf = rememberInfiniteTransition(label = "widgets")
    val t by inf.animateFloat(0f, 4f, infiniteRepeatable(tween(6400, easing = LinearEasing)), label = "t")
    Canvas(Modifier.fillMaxSize()) {
        val col = hue(glowHue, 0.6f, 1f)
        val cell = size.width / 4.6f
        val gap = cell * 0.12f
        val ox = (size.width - (cell * 4 + gap * 3)) / 2f
        val oy = (size.height - (cell * 4 + gap * 3)) / 2f
        // app-icon placeholders
        for (y in 0 until 4) for (x in 0 until 4) {
            val p = Offset(ox + x * (cell + gap) + cell * 0.2f, oy + y * (cell + gap) + cell * 0.2f)
            drawRoundRect(ink.copy(alpha = 0.10f), p, Size(cell * 0.6f, cell * 0.6f), CornerRadius(cell * 0.18f))
        }
        // widget size steps: 1x1 -> 2x1 -> 4x1 -> 4x2, eased between steps
        val sizes = listOf(1f to 1f, 2f to 1f, 4f to 1f, 4f to 2f)
        val i = t.toInt() % 4
        val e = ((t - t.toInt() - 0.65f) / 0.35f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        val (w0, h0) = sizes[i]; val (w1, h1) = sizes[(i + 1) % 4]
        val w = w0 + (w1 - w0) * e; val h = h0 + (h1 - h0) * e
        val pw = w * cell + (w - 1) * gap; val ph = h * cell + (h - 1) * gap
        val p = Offset(ox, oy + (cell + gap))
        drawRoundRect(col.copy(alpha = 0.25f), p - Offset(4f, 4f), Size(pw + 8f, ph + 8f), CornerRadius(cell * 0.32f))
        drawRoundRect(Brush.linearGradient(listOf(col, hue(glowHue + 45f, 0.55f, 1f)), p, p + Offset(pw, ph)), p, Size(pw, ph), CornerRadius(cell * 0.3f))
        drawPowerGlyph(Offset(p.x + cell / 2f, p.y + cell / 2f), cell * 0.2f, Color.White)
        // extra controls fade in as the widget gets room for them
        val wide = ((w - 1.6f) / 0.4f).coerceIn(0f, 1f)
        if (wide > 0f) {
            drawRoundRect(Color.White.copy(alpha = 0.85f * wide), Offset(p.x + cell * 1.05f, p.y + cell * 0.34f), Size(cell * 0.75f * wide, cell * 0.12f), CornerRadius(20f))
            drawRoundRect(Color.White.copy(alpha = 0.5f * wide), Offset(p.x + cell * 1.05f, p.y + cell * 0.56f), Size(cell * 0.5f * wide, cell * 0.10f), CornerRadius(20f))
        }
        val full = ((w - 3.2f) / 0.8f).coerceIn(0f, 1f)
        if (full > 0f) for (k in 0 until 2) {
            drawCircle(Color.White.copy(alpha = 0.3f * full), cell * 0.24f, Offset(p.x + pw - cell * (0.5f + k * 0.65f), p.y + cell / 2f))
        }
    }
}

/** Last page: a power button that keeps "connecting" with expanding rings. */
@Composable
private fun HeroReady(glowHue: Float, ink: Color) {
    val inf = rememberInfiniteTransition(label = "ready")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "t")
    Canvas(Modifier.fillMaxSize()) {
        val c = center
        val col = hue(glowHue, 0.65f, 1f)
        val r = size.minDimension * 0.24f
        repeat(3) { k ->
            val p = (t + k / 3f) % 1f
            drawCircle(col.copy(alpha = (1f - p) * 0.6f), r * (1f + p * 1.1f), c, style = Stroke((3f * (1f - p) + 1f).dp.toPx()))
        }
        drawCircle(Brush.linearGradient(listOf(col, hue(glowHue + 50f, 0.6f, 1f)), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)), r, c)
        drawPowerGlyph(c, r * 0.4f, Color.White)
        drawCircle(ink.copy(alpha = 0.06f), r * 2.2f, c, style = Stroke(1.dp.toPx()))
    }
}

/** The power symbol: an open ring with a bar through the gap. */
private fun DrawScope.drawPowerGlyph(c: Offset, r: Float, color: Color) {
    val w = r * 0.24f
    drawArc(color, -60f, 300f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawLine(color, Offset(c.x, c.y - r * 1.15f), Offset(c.x, c.y - r * 0.1f), w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
}
