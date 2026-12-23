package net.nexus.app.ui

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.nexus.app.data.DesignStyle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 tonal roles derived from the active colour theme's accent hue.
 * Dark themes get MD3 dark tones (surface ≈ T6…T22, primary ≈ T80), light themes the light set.
 */
@Immutable
data class Md3Tones(
    val isLight: Boolean,
    val surface: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val outline: Color,
    val outlineVariant: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
)

private fun hsv(h: Float, s: Float, v: Float, a: Float = 1f): Color =
    Color(android.graphics.Color.HSVToColor(floatArrayOf(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))).copy(alpha = a)

private fun hueOf(c: Color): Float {
    val out = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), out)
    return out[0]
}

/**
 * Themes whose colour the usual pastel would spoil (a coal becomes a peach, wet asphalt becomes sky blue):
 * accent of the palette to hue, saturation, brightness, and brightness in the light mode.
 */
private val OwnTones = mapOf(
    Color(0xFFFF7A1A) to floatArrayOf(25f, .74f, 1f, .72f),
    Color(0xFF7D9BAA) to floatArrayOf(202f, .24f, .82f, .44f),
    Color(0xFF6B78F5) to floatArrayOf(233f, .46f, 1f, .72f),
    Color(0xFFC08A5A) to floatArrayOf(29f, .44f, .84f, .52f),
    Color(0xFFB9BDD6) to floatArrayOf(230f, .08f, .93f, .42f),
    Color(0xFFA5BC62) to floatArrayOf(74f, .42f, .82f, .42f),
)

/**
 * [vivid]: the user's own accent (custom theme). M3's tonal recipe flattens every accent to a
 * pastel (primary s≈0.32), so a picked saturated blue came out washed out. Vivid keeps the accent's
 * real saturation on primary/containers; surfaces stay calm.
 */
fun md3TonesFor(p: NexusColorPalette, vivid: Boolean = false): Md3Tones {
    // White, black and grey accents have no hue (HSV reports 0 = red): build neutral grey tones,
    // otherwise "white screen" / a white custom accent came out red.
    val hsvA = FloatArray(3).also { android.graphics.Color.colorToHSV(p.accent.toArgb(), it) }
    if (hsvA[1] < 0.12f) {
        val n = md3TonesForHue(p, hueOf(p.accent)).neutral()
        if (hsvA[2] > 0.45f) return n
        // Black accent: a graphite theme (black on a dark screen would be invisible, white would
        // not be "black"): dark grey button with white ink, light mode gets a true black button.
        fun grey(v: Float) = coolGrey(v, if (v > 0.85f) 0.012f else 0.035f)
        return if (n.isLight) n.copy(
            primary = grey(0.08f), onPrimary = Color.White, primaryContainer = grey(0.86f), onPrimaryContainer = grey(0.06f),
            secondaryContainer = grey(0.88f), onSecondaryContainer = grey(0.08f), tertiary = grey(0.3f),
        ) else n.copy(
            // black screen: black surfaces whether AMOLED is on or not (grey surfaces read as "grey
            // screen"), silver accents so text and switches stay readable on black
            surface = grey(0.015f), surfaceContainerLowest = Color.Black, surfaceContainerLow = grey(0.05f),
            surfaceContainer = grey(0.075f), surfaceContainerHigh = grey(0.11f), surfaceContainerHighest = grey(0.15f),
            primary = grey(0.66f), onPrimary = Color.Black, primaryContainer = grey(0.17f), onPrimaryContainer = Color.White,
            secondaryContainer = grey(0.14f), onSecondaryContainer = grey(0.95f), tertiary = grey(0.55f),
            outline = grey(0.38f), outlineVariant = grey(0.18f),
        )
    }
    val t = md3TonesForHue(p, hueOf(p.accent))
    if (vivid && hsvA[1] >= 0.3f) return t.vivid(hsvA[0], hsvA[1], hsvA[2])
    // Saturated pure red (hue ~0): the pastel M3 primary (s 0.32) reads as pink; keep it red.
    val h = hsvA[0]
    if (hsvA[1] > 0.7f && (h >= 356f || h <= 8f)) return if (t.isLight) t.copy(
        primary = hsv(h, 0.85f, 0.78f), onPrimary = Color.White,
    ) else t.copy(
        primary = hsv(h, 0.72f, 0.98f), onPrimary = Color.White,
        primaryContainer = hsv(h, 0.85f, 0.52f), secondaryContainer = hsv(h, 0.6f, 0.34f),
    )
    // a bright accent comes darkened from the light mode (lightVariant)
    (OwnTones[p.accent] ?: OwnTones.entries.firstOrNull { it.key.luminance() > .45f && androidx.compose.ui.graphics.lerp(it.key, Color.Black, .32f) == p.accent }?.value)?.let { o ->
        return if (t.isLight) t.copy(primary = hsv(o[0], (o[1] * 1.3f).coerceIn(if (o[1] < .1f) .1f else .35f, .95f), o[3]), onPrimary = Color.White) else t.copy(
            primary = hsv(o[0], o[1], o[2]), primaryContainer = hsv(o[0], (o[1] * 1.25f).coerceAtMost(.85f), .46f), secondaryContainer = hsv(o[0], o[1], .32f),
        )
    }
    return t
}

/** oklch (the colour space the NEXUS design is described in) to sRGB, clamped. */
internal fun oklch(l: Float, c: Float, h: Float, alpha: Float = 1f): Color {
    val r = Math.toRadians(h.toDouble())
    val a = c * kotlin.math.cos(r); val b = c * kotlin.math.sin(r)
    fun cube(x: Double) = x * x * x
    val x = cube(l + 0.3963377774 * a + 0.2158037573 * b)
    val y = cube(l - 0.1055613458 * a - 0.0638541728 * b)
    val z = cube(l - 0.0894841775 * a - 1.291485548 * b)
    fun g(v: Double) = (if (v <= 0.0031308) 12.92 * v.coerceAtLeast(0.0) else 1.055 * Math.pow(v, 1 / 2.4) - 0.055).coerceIn(0.0, 1.0).toFloat()
    return Color(
        g(4.0767416621 * x - 3.3077115913 * y + 0.2309699292 * z),
        g(-1.2684380046 * x + 2.6097574011 * y - 0.3413193965 * z),
        g(-0.0041960863 * x - 0.7034186147 * y + 1.707614701 * z), alpha,
    )
}

/** Lightness, chroma, hue of a colour in oklch. */
internal fun Color.toOklch(): FloatArray {
    fun lin(v: Float): Double = if (v <= 0.04045f) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    val r = lin(red); val g = lin(green); val b = lin(blue)
    val x = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
    val y = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
    val z = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
    val a = 1.9779984951 * x - 2.428592205 * y + 0.4505937099 * z
    val k = 0.0259040371 * x + 0.7827717662 * y - 0.808675766 * z
    return floatArrayOf(
        (0.2104542553 * x + 0.793617785 * y - 0.0040720468 * z).toFloat(),
        kotlin.math.hypot(a, k).toFloat(),
        ((Math.toDegrees(kotlin.math.atan2(k, a)) + 360) % 360).toFloat(),
    )
}

/**
 * The NEXUS colours: the theme's accent stays, everything around it turns into near-black surfaces of
 * the same hue, each a step lighter (light mode: near-white ones).
 */
internal fun Md3Tones.nexus(): Md3Tones {
    val (l, c0, h) = primary.toOklch().let { Triple(it[0], it[1], it[2]) }
    if (isLight) {
        val c = c0 / 1.7f
        return copy(
            surface = oklch(.955f, c * .12f, h), surfaceContainerLowest = Color.White, surfaceContainerLow = oklch(.975f, c * .08f, h),
            surfaceContainer = oklch(.98f, c * .06f, h), surfaceContainerHigh = oklch(.99f, c * .03f, h), surfaceContainerHighest = oklch(.91f, c * .2f, h),
            primaryContainer = oklch(.89f, c * .62f, h), onPrimaryContainer = oklch(.3f, c * 1.3f, h),
            secondaryContainer = oklch(.89f, c * .5f, h), onSecondaryContainer = oklch(.3f, c * 1.3f, h),
            outline = oklch(.6f, c * .3f, h), outlineVariant = oklch(.89f, c * .16f, h),
            onSurface = oklch(.2f, c * .4f, h), onSurfaceVariant = oklch(.4f, c * .35f, h),
        )
    }
    val c = c0.coerceAtMost(.17f)
    val black = surface.luminance() < 0.0005f
    fun s(v: Float, k: Float, cap: Float) = oklch(v, (c * k).coerceAtMost(cap), h)
    return copy(
        surface = if (black) Color.Black else s(.125f, .14f, .02f),
        surfaceContainerLowest = if (black) Color.Black else s(.125f, .14f, .02f),
        surfaceContainerLow = if (black) s(.13f, .12f, .02f) else s(.18f, .26f, .029f),
        surfaceContainer = if (black) s(.165f, .15f, .02f) else s(.215f, .31f, .034f),
        surfaceContainerHigh = if (black) s(.2f, .17f, .024f) else s(.245f, .34f, .037f),
        surfaceContainerHighest = if (black) s(.27f, .2f, .03f) else s(.325f, .42f, .045f),
        onPrimary = if (l > .6f) oklch(.24f, c * 1.05f, h) else Color.White,
        primaryContainer = s(.36f, 1.15f, .122f), onPrimaryContainer = s(.93f, .35f, .038f),
        secondaryContainer = s(.33f, .9f, .1f), onSecondaryContainer = s(.93f, .35f, .038f),
        outline = s(.6f, .2f, .03f), outlineVariant = if (black) s(.24f, .16f, .02f) else s(.3f, .3f, .035f),
        onSurface = oklch(.965f, c * .1f, h), onSurfaceVariant = oklch(.8f, c * .16f, h),
    )
}

private fun Md3Tones.vivid(h: Float, s: Float, v: Float): Md3Tones {
    fun ink(on: Color) = if (on.luminance() > 0.42f) hsv(h, 0.85f, 0.16f) else Color.White
    return if (isLight) {
        // light: the accent itself, darkened only as far as white text needs
        val primary = hsv(h, s, v.coerceAtMost(0.74f))
        copy(
            primary = primary, onPrimary = ink(primary),
            primaryContainer = hsv(h, (s * 0.32f).coerceIn(0.14f, 0.3f), 0.99f), onPrimaryContainer = hsv(h, 0.9f, 0.24f),
            secondaryContainer = hsv(h, (s * 0.2f).coerceIn(0.08f, 0.2f), 0.95f), onSecondaryContainer = hsv(h, 0.7f, 0.22f),
            tertiary = hsv(h + 50f, s * 0.8f, 0.55f),
        )
    } else {
        // dark: the accent at full saturation, lifted just enough to glow on a dark surface
        val primary = hsv(h, s * 0.94f, v.coerceAtLeast(0.86f))
        copy(
            primary = primary, onPrimary = ink(primary),
            primaryContainer = hsv(h, (s * 0.92f).coerceAtMost(0.9f), 0.44f), onPrimaryContainer = hsv(h, 0.12f, 1f),
            secondaryContainer = hsv(h, (s * 0.6f).coerceAtMost(0.6f), 0.30f), onSecondaryContainer = hsv(h, 0.1f, 0.96f),
            tertiary = hsv(h + 50f, s * 0.6f, 0.94f),
            outline = hsv(h, 0.22f, 0.58f),
        )
    }
}

/**
 * Neutral greys get a faint cool cast (hue 225, like the Fluent white/black palettes 0D0E12 etc.):
 * mathematically pure grey reads warm, almost yellow, on OLED next to the tinted themes.
 */
private const val COOL_HUE = 225f
private fun coolGrey(v: Float, s: Float = 0.035f): Color = Color(android.graphics.Color.HSVToColor(floatArrayOf(COOL_HUE, s, v)))

private fun Md3Tones.neutral(): Md3Tones {
    fun g(c: Color): Color {
        val o = FloatArray(3); android.graphics.Color.colorToHSV(c.toArgb(), o)
        // dark greys carry the tint, near-white ones only a trace (white must stay white)
        return coolGrey(o[2], if (o[2] > 0.85f) 0.012f else 0.035f).copy(alpha = c.alpha)
    }
    return copy(
        surface = g(surface), surfaceContainerLowest = g(surfaceContainerLowest), surfaceContainerLow = g(surfaceContainerLow),
        surfaceContainer = g(surfaceContainer), surfaceContainerHigh = g(surfaceContainerHigh), surfaceContainerHighest = g(surfaceContainerHighest),
        primary = g(primary), onPrimary = g(onPrimary), primaryContainer = g(primaryContainer), onPrimaryContainer = g(onPrimaryContainer),
        secondaryContainer = g(secondaryContainer), onSecondaryContainer = g(onSecondaryContainer), tertiary = g(tertiary),
        outline = g(outline), outlineVariant = g(outlineVariant), onSurface = g(onSurface), onSurfaceVariant = g(onSurfaceVariant),
    )
}

private fun md3TonesForHue(p: NexusColorPalette, h: Float): Md3Tones {
    val light = p.bg.luminance() > 0.5f
    val amoled = !light && p.bg.luminance() < 0.0005f
    if (amoled) return Md3Tones(
        isLight = false,
        surface = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = hsv(h, 0.25f, 0.05f),
        surfaceContainer = hsv(h, 0.26f, 0.085f),
        surfaceContainerHigh = hsv(h, 0.26f, 0.125f),
        surfaceContainerHighest = hsv(h, 0.24f, 0.165f),
        primary = hsv(h, 0.32f, 0.99f),
        onPrimary = hsv(h, 0.75f, 0.30f),
        primaryContainer = hsv(h, 0.70f, 0.50f),
        onPrimaryContainer = hsv(h, 0.12f, 1.0f),
        secondaryContainer = hsv(h, 0.45f, 0.30f),
        onSecondaryContainer = hsv(h, 0.10f, 0.95f),
        tertiary = hsv(h + 60f, 0.30f, 0.92f),
        outline = hsv(h, 0.08f, 0.50f),
        outlineVariant = hsv(h, 0.12f, 0.22f),
        onSurface = hsv(h, 0.05f, 0.92f),
        onSurfaceVariant = hsv(h, 0.08f, 0.80f),
    )
    // Plain dark (AMOLED off): a visibly grey M3 dark scheme, so the AMOLED toggle reads as a
    // real change (it was 5% value before — almost black, the toggle looked dead).
    return if (!light) Md3Tones(
        isLight = false,
        surface = hsv(h, 0.14f, 0.105f),
        surfaceContainerLowest = hsv(h, 0.14f, 0.08f),
        surfaceContainerLow = hsv(h, 0.14f, 0.125f),
        surfaceContainer = hsv(h, 0.14f, 0.15f),
        surfaceContainerHigh = hsv(h, 0.13f, 0.19f),
        surfaceContainerHighest = hsv(h, 0.12f, 0.235f),
        primary = hsv(h, 0.32f, 0.99f),
        onPrimary = hsv(h, 0.75f, 0.30f),
        primaryContainer = hsv(h, 0.70f, 0.50f),
        onPrimaryContainer = hsv(h, 0.12f, 1.0f),
        secondaryContainer = hsv(h, 0.45f, 0.36f),
        onSecondaryContainer = hsv(h, 0.10f, 0.95f),
        tertiary = hsv(h + 60f, 0.30f, 0.92f),
        outline = hsv(h, 0.08f, 0.58f),
        outlineVariant = hsv(h, 0.10f, 0.29f),
        onSurface = hsv(h, 0.05f, 0.92f),
        onSurfaceVariant = hsv(h, 0.08f, 0.80f),
    ) else Md3Tones(
        isLight = true,
        surface = hsv(h, 0.03f, 0.99f),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = hsv(h, 0.04f, 0.97f),
        surfaceContainer = hsv(h, 0.05f, 0.95f),
        surfaceContainerHigh = hsv(h, 0.06f, 0.93f),
        surfaceContainerHighest = hsv(h, 0.07f, 0.90f),
        primary = hsv(h, 0.65f, 0.55f),
        onPrimary = Color.White,
        primaryContainer = hsv(h, 0.18f, 0.98f),
        onPrimaryContainer = hsv(h, 0.80f, 0.22f),
        secondaryContainer = hsv(h, 0.12f, 0.93f),
        onSecondaryContainer = hsv(h, 0.55f, 0.20f),
        tertiary = hsv(h + 60f, 0.55f, 0.50f),
        outline = hsv(h, 0.07f, 0.47f),
        outlineVariant = hsv(h, 0.08f, 0.80f),
        onSurface = hsv(h, 0.10f, 0.11f),
        onSurfaceVariant = hsv(h, 0.08f, 0.30f),
    )
}

/** Material You: tones straight from a (wallpaper-based) dynamic ColorScheme. */
/** The same dark tones on a pure-black base (AMOLED): surfaces go black, containers stay just visible. */
fun Md3Tones.onAmoledBlack(): Md3Tones {
    fun deepen(c: Color, k: Float) = androidx.compose.ui.graphics.lerp(c, Color.Black, k)
    return copy(
        surface = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = deepen(surfaceContainerLow, 0.55f),
        surfaceContainer = deepen(surfaceContainer, 0.45f),
        surfaceContainerHigh = deepen(surfaceContainerHigh, 0.38f),
        surfaceContainerHighest = deepen(surfaceContainerHighest, 0.32f),
        outlineVariant = deepen(outlineVariant, 0.25f),
    )
}

fun md3TonesFrom(cs: ColorScheme, light: Boolean): Md3Tones = Md3Tones(
    isLight = light,
    surface = cs.surface,
    surfaceContainerLowest = cs.surfaceContainerLowest,
    surfaceContainerLow = cs.surfaceContainerLow,
    surfaceContainer = cs.surfaceContainer,
    surfaceContainerHigh = cs.surfaceContainerHigh,
    surfaceContainerHighest = cs.surfaceContainerHighest,
    primary = cs.primary,
    onPrimary = cs.onPrimary,
    primaryContainer = cs.primaryContainer,
    onPrimaryContainer = cs.onPrimaryContainer,
    secondaryContainer = cs.secondaryContainer,
    onSecondaryContainer = cs.onSecondaryContainer,
    tertiary = cs.tertiary,
    outline = cs.outline,
    outlineVariant = cs.outlineVariant,
    onSurface = cs.onSurface,
    onSurfaceVariant = cs.onSurfaceVariant,
)

fun Md3Tones.toColorScheme(): ColorScheme = if (isLight) lightColorScheme(
    primary = primary, onPrimary = onPrimary,
    primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
    secondaryContainer = secondaryContainer, onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary,
    background = surface, onBackground = onSurface,
    surface = surface, onSurface = onSurface,
    surfaceVariant = surfaceContainerHighest, onSurfaceVariant = onSurfaceVariant,
    surfaceContainerLowest = surfaceContainerLowest, surfaceContainerLow = surfaceContainerLow,
    surfaceContainer = surfaceContainer, surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = surfaceContainerHighest,
    outline = outline, outlineVariant = outlineVariant,
) else darkColorScheme(
    primary = primary, onPrimary = onPrimary,
    primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
    secondaryContainer = secondaryContainer, onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary,
    background = surface, onBackground = onSurface,
    surface = surface, onSurface = onSurface,
    surfaceVariant = surfaceContainerHighest, onSurfaceVariant = onSurfaceVariant,
    surfaceContainerLowest = surfaceContainerLowest, surfaceContainerLow = surfaceContainerLow,
    surfaceContainer = surfaceContainer, surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = surfaceContainerHighest,
    outline = outline, outlineVariant = outlineVariant,
)

/**
 * Liquid Glass content fills. Since 5.0 (Apple HIG: no glass in the content layer) these are the
 * solid iOS system surfaces: 0-1 = cell, 2 = tertiary fill, 3 = systemGray4 (selected / held).
 * [light] is kept for the call sites; the colours follow the active palette ([Ios]).
 */
internal object Glass {
    @Suppress("UNUSED_PARAMETER")
    fun fill(light: Boolean, level: Int): Color = when (level) {
        0, 1 -> Ios.cell
        2 -> Ios.fill
        else -> Ios.fillStrong
    }

    /** Specular rim: bright where light hits (top-left), fading, with a faint return at bottom-right. */
    fun rim(light: Boolean): Brush = Brush.linearGradient(
        0f to Color.White.copy(alpha = if (light) 1f else 0.62f),
        0.35f to Color.White.copy(alpha = if (light) 0.45f else 0.10f),
        0.65f to Color.White.copy(alpha = if (light) 0.30f else 0.05f),
        1f to Color.White.copy(alpha = if (light) 0.85f else 0.26f),
        start = Offset.Zero, end = Offset.Infinite,
    )

    /** Fine grain so large glass areas don't look like flat plastic. */
    val noise: ImageBitmap by lazy {
        val n = 96
        val bmp = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
        val rnd = java.util.Random(7)
        for (y in 0 until n) for (x in 0 until n) {
            val v = rnd.nextInt(256)
            bmp.setPixel(x, y, android.graphics.Color.argb(255, v, v, v))
        }
        bmp.asImageBitmap()
    }
}

/** Haze state shared by the Liquid Glass backdrop/content (sources) and glass bars (effects). */
val LocalGlassHaze = staticCompositionLocalOf<HazeState?> { null }

/** Marks content that frosted glass bars should blur (no-op outside Liquid Glass). */
@Composable
fun Modifier.glassSource(zIndex: Float = 0f): Modifier {
    val haze = LocalGlassHaze.current
    return if (haze != null && NX.style == DesignStyle.LIQUID_GLASS) this.then(Modifier.hazeSource(haze, zIndex = zIndex)) else this
}

/**
 * Real backdrop blur (Android 12+) of everything behind this element, iOS-style:
 * strong blur, light tint, a little grain. Older Android gets a denser tint instead.
 */
@Composable
fun Modifier.glassBlur(): Modifier {
    val haze = LocalGlassHaze.current ?: return this
    if (NX.style != DesignStyle.LIQUID_GLASS) return this
    if (LiquidBackdrop.supported) return this // the refracting glass blurs the backdrop itself
    val light = NX.isLightTheme
    val base = NX.palette.bg
    return this.then(
        Modifier.hazeEffect(
            state = haze,
            style = HazeStyle(
                backgroundColor = base,
                tints = listOf(HazeTint(if (light) Color.White.copy(alpha = 0.30f) else base.copy(alpha = 0.22f))),
                blurRadius = 20.dp,
                noiseFactor = 0.08f,
                fallbackTint = HazeTint(base.copy(alpha = 0.86f)),
            ),
        )
    )
}

/**
 * Card outline that follows the design style:
 * Fluent — the classic 1dp tinted border; Material 3 — none (tonal elevation instead);
 * Liquid Glass — layered glass: depth gradient, top-left specular bloom, bottom caustic,
 * fine grain under the content, and a directional specular rim.
 */
fun Modifier.nxBorder(shape: Shape, width: Dp = 1.dp, color: Color = NX.cardBorder): Modifier = when (NX.style) {
    // meme slop design: the obligatory violet-pink-blue gradient outline on every card
    DesignStyle.FLUENT -> when {
        Memes.slop -> this.border(width.coerceAtLeast(1.5.dp), SlopBrush, shape)
        // Fluent 2: neutral elevation stroke; an explicit colour (selection, accent) is kept as asked
        color == NX.cardBorder -> this.border(width, Fluent.stroke, shape)
        else -> this.border(width, color, shape)
    }
    // Material You: same geometry as Fluent; 1dp outlineVariant contour on tonal containers.
    DesignStyle.MATERIAL3, DesignStyle.NEXUS -> this.tapShield().border(width, NX.md3.outlineVariant, shape)
    // Liquid Glass: real refracting glass on Android 13+ (LiquidGlassEngine.kt); older Android
    // keeps the drawn layers (LiquidGlass.kt). Speculars follow device tilt either way.
    // Liquid Glass: content cards are plain iOS cells, no outline and no glass (Apple HIG: glass
    // only for the floating navigation/control layer).
    DesignStyle.LIQUID_GLASS -> this
}

/**
 * Backdrop for Liquid Glass: deep space with slowly drifting saturated colour fields in the
 * theme's hues and a faint star field. Glass needs colour and detail behind it to read as glass.
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, stars: Boolean = true) {
    // The theme's colour lives under the glass: three soft, still fields of the accent (like an iOS
    // wallpaper) behind a veil, so every theme reads as itself and the glass has colour to refract.
    // Still on purpose: a moving backdrop re-renders every glass element each frame.
    val light = NX.isLightTheme
    val p = NX.palette
    val prism = NX.prism
    androidx.compose.foundation.layout.Box(
        modifier.fillMaxSize().background(Ios.background).drawBehind {
            val a = if (light) 0.22f else 0.55f
            fun field(c: Color, x: Float, y: Float, r: Float) {
                val center = Offset(size.width * x, size.height * y)
                val rad = size.minDimension * r
                drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = c.alpha * 0.35f), Color.Transparent), center, rad), rad, center)
            }
            if (prism) {
                // clear glass takes its colour from the light: the two ends of the rainbow and its middle
                field(Color(0xFF7A6BFF).copy(alpha = a * 0.55f), 0.12f, 0.16f, 0.95f)
                field(Color(0xFFFF6A7E).copy(alpha = a * 0.38f), 0.98f, 0.5f, 0.85f)
                field(Color(0xFF3FD0B4).copy(alpha = a * 0.4f), 0.15f, 0.95f, 0.8f)
            } else {
            field(p.accent.copy(alpha = a), 0.12f, 0.16f, 0.95f)
            field(p.accentDim.copy(alpha = a * 0.9f), 0.95f, 0.55f, 0.85f)
            field(p.accent.copy(alpha = a * 0.6f), 0.2f, 0.95f, 0.8f)
            }
            // veil: keeps text readable and the colour calm
            drawRect(if (light) Color.White.copy(alpha = 0.35f) else Ios.background.copy(alpha = 0.55f))
        }
    ) {
        // Inside the recorded backdrop, so the glass refracts the stars as well
        if (stars && !light) StarField(level = StarPrefs.level, shooting = StarPrefs.shooting)
    }
}

/**
 * Corner shape for a card/container in the current style.
 * Material 3: "medium" corner radius (12dp), the spec default for cards.
 * Liquid Glass: slightly softer than Fluent (closer to iOS continuous corners).
 * Fluent: Fluent 2 / Windows 11 cards, 8 dp at most.
 */
fun nxCardShape(fluent: Dp): androidx.compose.foundation.shape.RoundedCornerShape =
    androidx.compose.foundation.shape.RoundedCornerShape(
        when (NX.style) {
            DesignStyle.MATERIAL3, DesignStyle.NEXUS -> fluent
            DesignStyle.LIQUID_GLASS -> fluent + 8.dp // iOS 26 rounder cells
            DesignStyle.FLUENT -> if (Memes.slop) fluent else minOf(fluent, 8.dp)
        }
    )

/**
 * Switch colours per style. Material 3 uses the stock M3 tokens of the M3 colour scheme
 * (checked: primary track + onPrimary handle; unchecked: surfaceContainerHighest track,
 * outline border/handle). Liquid Glass: frosted track. Fluent: unchanged.
 */
@Composable
fun nxSwitchColors(fluentUncheckedTrack: Color): androidx.compose.material3.SwitchColors = when (NX.style) {
    DesignStyle.MATERIAL3, DesignStyle.NEXUS -> androidx.compose.material3.SwitchDefaults.colors()
    // iOS look for the stock switch where IosSwitch isn't used: green track, white knob, no outline
    DesignStyle.LIQUID_GLASS -> androidx.compose.material3.SwitchDefaults.colors(
        checkedThumbColor = Ios.on(NX.accent).let { if (it == Color.White) Color.White else Color(0xFF1C1C1E) },
        checkedTrackColor = NX.accent,
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = Color.White,
        uncheckedTrackColor = Ios.fill,
        uncheckedBorderColor = Color.Transparent,
    )
    DesignStyle.FLUENT -> androidx.compose.material3.SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = NX.accent,
        uncheckedThumbColor = NX.muted,
        uncheckedTrackColor = fluentUncheckedTrack,
    )
}

/**
 * Dialog container per style.
 * Material 3: surfaceContainerHigh, 28dp ("extra-large") corners, no outline (dialog spec).
 * Liquid Glass: dialogs live in their own window (no backdrop blur), so use a dense frosted fill
 * plus the glass rim. Fluent: unchanged (card colour + tinted border).
 */
fun Modifier.nxDialogSurface(shape: Shape): Modifier = when (NX.style) {
    DesignStyle.MATERIAL3, DesignStyle.NEXUS -> {
        val s = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
        if (NX.nexus) this.tapShield().clip(s).background(NX.md3.surfaceContainer).border(1.dp, if (NX.isLightTheme) NX.md3.outlineVariant else Color.White.copy(alpha = .09f), s)
        else this.tapShield().clip(s).background(NX.md3.surfaceContainerHigh)
    }
    // iOS alert/sheet: an elevated solid surface with large continuous corners
    DesignStyle.LIQUID_GLASS -> {
        val s = androidx.compose.foundation.shape.RoundedCornerShape(30.dp)
        this.clip(s).background(if (NX.isLightTheme) Color.White else Ios.fill)
    }
    DesignStyle.FLUENT -> this.clip(shape).background(NX.card).nxBorder(shape)
}

/** True inside an M3 Expressive segmented list group: rows draw their own segment container. */
val LocalSegmentedList = staticCompositionLocalOf { false }

/** Gap between list rows: 2dp segments in M3 Expressive, the classic spacing elsewhere. */
fun nxListGap(fluent: Dp): Dp = when (NX.style) {
    DesignStyle.MATERIAL3, DesignStyle.NEXUS -> if (NX.nexus) 3.dp else 2.dp
    DesignStyle.LIQUID_GLASS -> 0.dp // iOS grouped rows touch, a hairline between them
    else -> fluent
}

/**
 * M3 Expressive segmented list item container: 4dp inner corners (the group clip gives the
 * 16-20dp outer ones); a selected item morphs to 16dp all round on primaryContainer.
 */
@Composable
fun Modifier.m3Segment(
    selected: Boolean = false,
    interaction: androidx.compose.foundation.interaction.InteractionSource? = null,
): Modifier {
    if (NX.nexus) return nexusSegment(selected, interaction)
    // Pressed (M3 Expressive): the segment's corners round out and it lifts one tone, springing back on release
    val pressed = interaction?.let {
        val p by it.collectIsPressedAsState()
        p
    } ?: false
    val radius by androidx.compose.animation.core.animateDpAsState(
        when { pressed -> 22.dp; selected -> 16.dp; else -> 4.dp },
        androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = if (pressed) 900f else 400f),
        label = "segmentMorph",
    )
    val bg by androidx.compose.animation.animateColorAsState(
        when {
            selected -> NX.md3.primaryContainer
            pressed -> NX.md3.surfaceContainerHighest
            else -> NX.md3.surfaceContainerHigh
        },
        androidx.compose.animation.core.tween(if (pressed) 60 else 220), label = "segmentBg",
    )
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(radius)
    return this.tapShield().clip(shape).background(bg, shape)
}

/** Button shape: M3 Expressive buttons are fully rounded pills; other styles keep their radius. */
fun nxButtonShape(fluent: Dp): androidx.compose.foundation.shape.RoundedCornerShape =
    // Fluent 2 controls: 4-6 dp corners
    androidx.compose.foundation.shape.RoundedCornerShape(if (NX.style == DesignStyle.FLUENT && !Memes.slop) minOf(fluent, 6.dp) else fluent)

@Composable
fun rememberTopFade(state: androidx.compose.foundation.lazy.LazyListState): androidx.compose.runtime.State<Float> {
    val on by androidx.compose.runtime.remember(state) { androidx.compose.runtime.derivedStateOf { state.canScrollBackward } }
    return androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, androidx.compose.animation.core.tween(220), label = "topFade")
}

/** Dissolves the top edge of a scrolled list. The value is read while drawing, and at rest there is no extra layer. */
fun Modifier.topFade(amount: androidx.compose.runtime.State<Float>, height: Dp = 34.dp): Modifier = this
    .graphicsLayer {
        compositingStrategy = if (amount.value > 0f) androidx.compose.ui.graphics.CompositingStrategy.Offscreen else androidx.compose.ui.graphics.CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        if (amount.value > 0f) {
            val h = height.toPx() * amount.value
            drawRect(
                Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = h),
                size = androidx.compose.ui.geometry.Size(size.width, h),
                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
            )
        }
    }

/** Press feedback: the Material ripple (state layer) in Material 3, none in the other styles (they squish / glow). */
@Composable
fun nxIndication(): androidx.compose.foundation.Indication? =
    if (NX.style == DesignStyle.MATERIAL3 && !NX.nexus) androidx.compose.material3.ripple() else null
