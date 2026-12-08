package net.nexus.app.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Material 3 Expressive shapes for the power button, built as polar outlines r(angle).
 * Every shape is sampled at the same [SAMPLES] angles, so any two shapes morph into each other
 * by blending their radii (the M3 "shape morph").
 */
object ButtonShapes {
    const val SAMPLES = 360
    const val DROP = "drop"
    const val LIVE = "live"
    /** What the live shape morphs through, one after another. */
    val LIVE_CYCLE = listOf("cookie12", "cookie9", "cookie6", "cookie4") // owner: the live button morphs only through the cookies offered in the picker

    class Def(val id: String, val ru: String, val en: String, val smooth: Int = 0, val fn: (Float) -> Float)

    private fun peak(t: Float, n: Int, p: Float) = ((1f + cos(n * t)) / 2f).pow(p)

    /** Regular polygon with n sides, one vertex pointing up. */
    private fun poly(t: Float, n: Int): Float {
        val seg = (2 * PI / n).toFloat()
        val a = ((t + PI.toFloat() / 2f) % seg + seg) % seg - seg / 2f
        return cos(PI.toFloat() / n) / cos(a)
    }

    /** Every shape: the first five are the button picker, the rest only fly in the press burst. */
    val library: List<Def> = listOf(
        Def("cookie12", "Печенье 12", "Cookie 12") { 1f + 0.065f * cos(12 * it) },
        Def("cookie9", "Печенье 9", "Cookie 9") { 1f + 0.08f * cos(9 * it - PI.toFloat() / 2f) },
        Def("cookie6", "Печенье 6", "Cookie 6") { 1f + 0.1f * cos(6 * it) },
        Def("cookie4", "Печенье 4", "Cookie 4") { 1f + 0.13f * cos(4 * it) },
        // "live": never sits still, it keeps morphing through the shapes in LIVE_CYCLE (see rememberShapeMorph)
        Def(LIVE, "Живая", "Live") { 1f + 0.065f * cos(12 * it) },
        Def("circle", "Круг", "Circle") { 1f }, // no longer offered; onboarding still uses it
        Def("sunny", "Солнце", "Sunny", smooth = 3) { 0.88f + 0.12f * peak(it, 8, 2f) },
        Def("very_sunny", "Яркое солнце", "Very sunny", smooth = 3) { 0.74f + 0.26f * peak(it, 8, 1.6f) },
        Def("burst", "Вспышка", "Burst", smooth = 2) { 0.74f + 0.26f * peak(it, 12, 3f) },
        Def("soft_burst", "Мягкая вспышка", "Soft burst", smooth = 4) { 0.82f + 0.18f * peak(it, 10, 1.4f) },
        Def("clover4", "Клевер 4", "Clover 4", smooth = 4) { 0.62f + 0.38f * abs(cos(2 * it)).pow(0.6f) },
        Def("clover8", "Клевер 8", "Clover 8", smooth = 4) { 0.72f + 0.28f * abs(cos(4 * it)).pow(0.6f) },
        Def("flower", "Цветок", "Flower", smooth = 3) { 0.76f + 0.24f * abs(cos(3 * it)).pow(0.9f) },
        Def("pentagon", "Пятиугольник", "Pentagon", smooth = 14) { poly(it, 5) },
        Def("squircle", "Сквиркл", "Squircle") {
            val c = abs(cos(it)); val s = abs(sin(it))
            (c.pow(4f) + s.pow(4f)).pow(-0.25f)
        },
        Def("triangle", "Треугольник", "Triangle", smooth = 22) { poly(it, 3) },
    )

    /** Shapes offered for the button (owner: only these five). */
    val all: List<Def> get() = library.take(5)

    /** A saved id that is no longer offered falls back to the default. */
    fun pickable(id: String): String = when {
        all.any { it.id == id } -> id
        id == "circle" -> LIVE // the old circle choice became the live shape
        else -> all.first().id
    }

    fun def(id: String): Def = library.firstOrNull { it.id == id } ?: library.first()

    private val cache = HashMap<String, FloatArray>()

    /** Radii normalised so the farthest point is 1. */
    private val CookieN = Regex("""cookie(\d+)""")

    /** "cookieN" with any lobe count also works (fewer lobes = deeper bumps), for living shapes. */
    private fun dynamicDef(id: String): Def? {
        if (library.any { it.id == id }) return null
        val n = CookieN.matchEntire(id)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(3, 24) ?: return null
        val a = minOf(0.16f, 0.5f / n + 0.02f)
        return Def(id, id, id) { 1f + a * cos(n * it - PI.toFloat() / 2f) }
    }

    fun radii(id: String): FloatArray = cache.getOrPut(id) {
        val d = dynamicDef(id) ?: def(id)
        val raw = FloatArray(SAMPLES) { i -> d.fn(i * 2f * PI.toFloat() / SAMPLES) }
        val sm = if (d.smooth > 0) FloatArray(SAMPLES) { i ->
            var sum = 0f
            for (k in -d.smooth..d.smooth) sum += raw[(i + k + SAMPLES) % SAMPLES]
            sum / (2 * d.smooth + 1)
        } else raw
        val max = sm.max()
        FloatArray(SAMPLES) { sm[it] / max }
    }

    /** Blend of two shapes; [t] = 0 is [a], 1 is [b]. */
    fun morph(a: FloatArray, b: FloatArray, t: Float): FloatArray =
        if (t <= 0f) a else if (t >= 1f) b else FloatArray(SAMPLES) { a[it] + (b[it] - a[it]) * t }

    /**
     * Writes the outline into [out]. [depth] scales the lobes (1 = as designed, 0 = circle),
     * [rotation] is in degrees.
     */
    fun path(out: Path, r: FloatArray, cx: Float, cy: Float, radius: Float, depth: Float = 1f, rotation: Float = 0f) {
        out.reset()
        val rot = rotation * PI.toFloat() / 180f
        for (i in 0 until SAMPLES) {
            val t = i * 2f * PI.toFloat() / SAMPLES
            val rr = radius * (1f + (r[i] - 1f) * depth)
            val x = cx + rr * cos(t + rot)
            val y = cy + rr * sin(t + rot)
            if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
        }
        out.close()
    }
}

/** A [ButtonShapes] outline as a Compose [Shape] (for clipping and thumbnails). */
class PolarShape(private val radii: FloatArray, private val rotation: Float = 0f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = Path()
        ButtonShapes.path(p, radii, size.width / 2f, size.height / 2f, size.minDimension / 2f, rotation = rotation)
        return Outline.Generic(p)
    }
}
