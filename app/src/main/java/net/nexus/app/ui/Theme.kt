package net.nexus.app.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import android.os.Build
import android.content.Context
import android.app.WallpaperManager
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember

import androidx.compose.ui.unit.Density
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import net.nexus.app.R
import net.nexus.app.data.AppFont
import net.nexus.app.data.AppTheme
import net.nexus.app.data.DesignStyle
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance

enum class Tab { CONNECT, SERVERS, SETTINGS }

data class NexusColorPalette(
    val bg: Color,
    val card: Color,
    val cardBorder: Color,
    val chip: Color,
    val iconBtn: Color,
    val accent: Color,
    val accentDim: Color,
    val accentLight: Color,
    val text: Color,
    val muted: Color,
    val muted2: Color,
    val yellow: Color = Color(0xFFE5C14A),
    val green: Color = Color(0xFF3DDC97),
    val red: Color = Color(0xFFFF5C6C),
    val purple: Color = Color(0xFFA78BFA),
    val btnGradTop: Color = Color(0xFF1B1733),
    val btnGradBottom: Color = Color(0xFF120F22),
    val sheetBg: Color = Color(0xF2110F22),
)

val BaseThemeColors = NexusColorPalette(
    bg = Color(0xFF0A0914),
    card = Color(0xFF15132A),
    cardBorder = Color(0xFF2B2650),
    chip = Color(0xFF1E1A3D),
    iconBtn = Color(0xFF1F1B3A),
    accent = Color(0xFF8B5CF6),
    accentDim = Color(0xFF251C4D),
    accentLight = Color(0xFFB79CFF),
    text = Color(0xFFF1EFFA),
    muted = Color(0xFF8C88A8),
    muted2 = Color(0xFFB0ACC8),
    yellow = Color(0xFFE5C14A),
    green = Color(0xFF3DDC97),
    red = Color(0xFFFF5C6C),
    purple = Color(0xFFA78BFA),
    btnGradTop = Color(0xFF1B1733),
    btnGradBottom = Color(0xFF120F22),
    sheetBg = Color(0xFD110F22),
)

val HomeScreenFallbackColors = NexusColorPalette(
    bg = Color(0xFF0F1216),
    card = Color(0xFF181C22),
    cardBorder = Color(0xFF2C333D),
    chip = Color(0xFF222831),
    iconBtn = Color(0xFF222831),
    accent = Color(0xFF38BDF8),
    accentDim = Color(0xFF1E3A5F),
    accentLight = Color(0xFF7DD3FC),
    text = Color(0xFFF1F5F9),
    muted = Color(0xFF94A3B8),
    muted2 = Color(0xFFCBD5E1),
    yellow = Color(0xFFE5C14A),
    green = Color(0xFF3DDC97),
    red = Color(0xFFFF5C6C),
    purple = Color(0xFF38BDF8),
    btnGradTop = Color(0xFF252D37),
    btnGradBottom = Color(0xFF181C22),
    sheetBg = Color(0xFD181C22),
)

/**
 * Home Screen theme for Fluent / Liquid Glass (Material 3 uses the system dynamic scheme directly).
 * Android 12+: the seed is the system's own Monet palette — the colour the user picked in
 * "Wallpaper & style", not just the wallpaper's dominant pixel (that ignored the user's choice and
 * often landed on a dull grey-brown). Older Android: WallpaperColors. Saturation follows the
 * wallpaper instead of being forced to neon, surfaces come from the same hue.
 */
/**
 * Seed colours for the Home Screen theme, taken from the system wallpaper itself (never from the
 * in-app photo, never from the app's own look). Of the colours Android extracts from the wallpaper
 * the most colourful one wins, so a dim, mostly grey wallpaper with a mauve tint still gives mauve.
 * The system dynamic scheme is only the last resort: vendor skins (vivo, HONOR) often hand out a
 * stock blue scheme that has nothing to do with the wallpaper.
 */
data class WallpaperSeed(val primary: Color, val secondary: Color?, val fromSystemScheme: Boolean = false)

private fun satOf(c: Color) = FloatArray(3).also { android.graphics.Color.colorToHSV(c.toArgb(), it) }[1]

fun wallpaperSeed(context: Context): WallpaperSeed? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            val colors = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) ?: wm.getWallpaperColors(WallpaperManager.FLAG_LOCK)
            if (colors != null) {
                val all = listOfNotNull(colors.primaryColor, colors.secondaryColor, colors.tertiaryColor).map { Color(it.toArgb()) }
                // the first colour covers the most area; a clearly more colourful one is the real tint
                val main = all.first()
                val vivid = all.maxByOrNull { satOf(it) } ?: main
                val pick = if (satOf(vivid) > satOf(main) + 0.08f) vivid else main
                return WallpaperSeed(pick, all.firstOrNull { it != pick })
            }
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { dynamicDarkColorScheme(context) }.getOrNull()?.let { dyn ->
            // light scheme primary is tone 40 of the seed palette: carries its real chroma
            val lightDyn = runCatching { androidx.compose.material3.dynamicLightColorScheme(context) }.getOrNull()
            return WallpaperSeed(lightDyn?.primary ?: dyn.primary, dyn.tertiary, fromSystemScheme = true)
        }
    }
    return null
}

/** Hue distance in degrees (0..180). */
fun hueDistance(a: Color, b: Color): Float {
    val ha = FloatArray(3).also { android.graphics.Color.colorToHSV(a.toArgb(), it) }[0]
    val hb = FloatArray(3).also { android.graphics.Color.colorToHSV(b.toArgb(), it) }[0]
    val d = kotlin.math.abs(ha - hb) % 360f
    return if (d > 180f) 360f - d else d
}

fun paletteFromSeed(s: WallpaperSeed?): NexusColorPalette {
    val c = s?.primary ?: return HomeScreenFallbackColors
    val second = s.secondary
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(c.toArgb(), it) }
    val hue = hsv[0]
    val sat = hsv[1]
    fun hsvc(s: Float, v: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, s.coerceIn(0f, 1f), v)))
    // truly grey / black-and-white wallpaper: a neutral theme. A faint tint (mauve, beige) is kept:
    // the accent below lifts its saturation, as Android does for themed icons.
    if (sat < 0.035f) return WhiteScreenThemeColors
    // keep the wallpaper's own intensity: muted wallpaper -> calm accent, vivid one -> vivid accent
    val accentSat = (sat * 1.15f).coerceIn(0.35f, 0.9f)
    val accent = hsvc(accentSat, 0.92f)
    val tint = (accentSat * 0.4f).coerceIn(0.14f, 0.32f)
    return NexusColorPalette(
        bg = hsvc(tint, 0.06f),
        card = hsvc(tint * 0.9f, 0.105f),
        cardBorder = accent.copy(alpha = 0.32f),
        chip = hsvc(tint * 0.8f, 0.155f),
        iconBtn = hsvc(tint * 0.8f, 0.155f),
        accent = accent,
        accentDim = accent.copy(alpha = 0.26f),
        accentLight = hsvc(accentSat * 0.4f, 0.98f),
        text = Color(0xFFF8FAFC),
        muted = hsvc(0.16f, 0.66f),
        muted2 = hsvc(0.2f, 0.85f),
        yellow = Color(0xFFFBBF24),
        green = Color(0xFF34D399),
        red = Color(0xFFFB7185),
        purple = second ?: accent,
        btnGradTop = hsvc(tint, 0.20f),
        btnGradBottom = hsvc(tint, 0.08f),
        sheetBg = hsvc(tint, 0.08f).copy(alpha = 0.97f),
    )
}

/**
 * Bumps whenever the wallpaper (or the system palette picked for it) changes, so the Home Screen
 * theme follows a new wallpaper live instead of keeping the colours from app start.
 */
@Composable
fun rememberWallpaperGeneration(context: Context): Int {
    var gen by remember { mutableStateOf(0) }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        androidx.compose.runtime.DisposableEffect(context) {
            val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            val listener = WallpaperManager.OnColorsChangedListener { _, _ -> gen++ }
            runCatching { wm?.addOnColorsChangedListener(listener, android.os.Handler(android.os.Looper.getMainLooper())) }
            onDispose { runCatching { wm?.removeOnColorsChangedListener(listener) } }
        }
    }
    return gen
}

@Composable
fun rememberDynamicPalette(context: Context): NexusColorPalette {
    val gen = rememberWallpaperGeneration(context)
    return remember(context, gen) { paletteFromSeed(wallpaperSeed(context)) }
}

val WhiteScreenThemeColors = NexusColorPalette(
    bg = Color(0xFF0D0E12),
    card = Color(0xFF16171D),
    cardBorder = Color(0xFF2E313D),
    chip = Color(0xFF21232B),
    iconBtn = Color(0xFF21232B),
    accent = Color(0xFFE5E7EB),
    accentDim = Color(0xFF2D303C),
    accentLight = Color(0xFFFFFFFF),
    text = Color(0xFFF3F4F6),
    muted = Color(0xFF9CA3AF),
    muted2 = Color(0xFFD1D5DB),
    yellow = Color(0xFFE5C14A),
    green = Color(0xFF3DDC97),
    red = Color(0xFFFF5C6C),
    purple = Color(0xFFE5E7EB),
    btnGradTop = Color(0xFF282A36),
    btnGradBottom = Color(0xFF17181F),
    sheetBg = Color(0xFD15161C),
)

val AmoledBlackThemeColors = NexusColorPalette(
    bg = Color(0xFF000000),
    card = Color(0xFF0A0912),
    cardBorder = Color(0xFF1F1A3A),
    chip = Color(0xFF141126),
    iconBtn = Color(0xFF141126),
    accent = Color(0xFF8B5CF6),
    accentDim = Color(0xFF201642),
    accentLight = Color(0xFFB79CFF),
    text = Color(0xFFF5F3FF),
    muted = Color(0xFF827D9E),
    muted2 = Color(0xFFA9A4C4),
    yellow = Color(0xFFE5C14A),
    green = Color(0xFF3DDC97),
    red = Color(0xFFFF5C6C),
    purple = Color(0xFFA78BFA),
    btnGradTop = Color(0xFF151026),
    btnGradBottom = Color(0xFF07050E),
    sheetBg = Color(0xFD07050E),
)

val GreenScreenThemeColors = NexusColorPalette(
    bg = Color(0xFF07120C),
    card = Color(0xFF0E1F16),
    cardBorder = Color(0xFF193B2B),
    chip = Color(0xFF132A1F),
    iconBtn = Color(0xFF132A1F),
    accent = Color(0xFF34D399),
    accentDim = Color(0xFF123824),
    accentLight = Color(0xFF6EE7B7),
    text = Color(0xFFECFDF5),
    muted = Color(0xFF7D9E8D),
    muted2 = Color(0xFFA7F3D0),
    yellow = Color(0xFFE5C14A),
    green = Color(0xFF34D399),
    red = Color(0xFFFF5C6C),
    purple = Color(0xFF34D399),
    btnGradTop = Color(0xFF163826),
    btnGradBottom = Color(0xFF0B1F15),
    sheetBg = Color(0xFD0C1C13),
)

val BlueScreenThemeColors = NexusColorPalette(
    bg = Color(0xFF06101E),
    card = Color(0xFF0C1B33),
    cardBorder = Color(0xFF173566),
    chip = Color(0xFF122748),
    iconBtn = Color(0xFF122748),
    accent = Color(0xFF38BDF8),
    accentDim = Color(0xFF0E305C),
    accentLight = Color(0xFF7DD3FC),
    text = Color(0xFFF0F9FF),
    muted = Color(0xFF7A93B0),
    muted2 = Color(0xFFBAE6FD),
    yellow = Color(0xFFE5C14A),
    green = Color(0xFF3DDC97),
    red = Color(0xFFFF5C6C),
    purple = Color(0xFF38BDF8),
    btnGradTop = Color(0xFF132E59),
    btnGradBottom = Color(0xFF091B33),
    sheetBg = Color(0xFD0A1930),
)

val RedScreenThemeColors = NexusColorPalette(
    bg = Color(0xFF100606),
    card = Color(0xFF1D0B0B),
    cardBorder = Color(0xFF431616),
    chip = Color(0xFF2B1010),
    iconBtn = Color(0xFF2B1010),
    accent = Color(0xFFEF2B2B),       // true red (hue 0), the old rose read as pink
    accentDim = Color(0xFF451010),
    accentLight = Color(0xFFFF5B4A),
    text = Color(0xFFFFF2F0),
    muted = Color(0xFFB07D78),
    muted2 = Color(0xFFFFCFC9),
    yellow = Color(0xFFE5C14A),
    green = Color(0xFF3DDC97),
    red = Color(0xFFFF5C4C),
    purple = Color(0xFFEF2B2B),
    btnGradTop = Color(0xFF331010),
    btnGradBottom = Color(0xFF160606),
    sheetBg = Color(0xFD170808),
)

val PinkScreenThemeColors = NexusColorPalette(
    bg = Color(0xFF140812),
    card = Color(0xFF220E1E),
    cardBorder = Color(0xFF451B3D),
    chip = Color(0xFF31142B),
    iconBtn = Color(0xFF31142B),
    accent = Color(0xFFEC4899),
    accentDim = Color(0xFF4C1637),
    accentLight = Color(0xFFF472B6),
    text = Color(0xFFFDF2F8),
    muted = Color(0xFFA27B96),
    muted2 = Color(0xFFFBCFE8),
    yellow = Color(0xFFFDE047),
    green = Color(0xFF4ADE80),
    red = Color(0xFFFB7185),
    purple = Color(0xFFC084FC),
    btnGradTop = Color(0xFF381532),
    btnGradBottom = Color(0xFF1B0918),
    sheetBg = Color(0xFD1A0A17),
)

val YellowScreenThemeColors = NexusColorPalette(
    bg = Color(0xFF120E05),
    card = Color(0xFF1F1709),
    cardBorder = Color(0xFF423213),
    chip = Color(0xFF2B200C),
    iconBtn = Color(0xFF2B200C),
    accent = Color(0xFFF59E0B),
    accentDim = Color(0xFF452B07),
    accentLight = Color(0xFFFBBF24),
    text = Color(0xFFFFFBEB),
    muted = Color(0xFFA6936E),
    muted2 = Color(0xFFFDE68A),
    yellow = Color(0xFFFBBF24),
    green = Color(0xFF34D399),
    red = Color(0xFFFB923C),
    purple = Color(0xFFF59E0B),
    btnGradTop = Color(0xFF38260B),
    btnGradBottom = Color(0xFF171005),
    sheetBg = Color(0xFD171106),
)

val SakuraBaseThemeColors = NexusColorPalette(
    bg = Color(0xFF130910),
    card = Color(0xFF1F0E1A),
    cardBorder = Color(0xFF4D1C3E),
    chip = Color(0xFF2D1226),
    iconBtn = Color(0xFF2D1226),
    accent = Color(0xFFFF5E88),       // Cherry blossom rose pink
    accentDim = Color(0xFF4D1635),
    accentLight = Color(0xFFFFCCD5),  // Soft petal beige-pink
    text = Color(0xFFFFF5F7),         // Creamy petal white
    muted = Color(0xFFA8869B),
    muted2 = Color(0xFFFCE7DF),       // Petal beige cream
    yellow = Color(0xFFFDE047),
    green = Color(0xFF4ADE80),
    red = Color(0xFFE11D48),          // Deep petal crimson
    purple = Color(0xFFFB7185),
    btnGradTop = Color(0xFF38142C),
    btnGradBottom = Color(0xFF160813),
    sheetBg = Color(0xFD180B15),
)

val WinterBaseThemeColors = NexusColorPalette(
    bg = Color(0xFF060A13),
    card = Color(0xFF0B1424),
    cardBorder = Color(0xFF1B2E52),
    chip = Color(0xFF12203B),
    iconBtn = Color(0xFF12203B),
    accent = Color(0xFF38BDF8),       // Sky / ice cyan
    accentDim = Color(0xFF0F2D54),
    accentLight = Color(0xFFF0F9FF),  // Crisp arctic white
    text = Color(0xFFF0F9FF),         // Arctic white
    muted = Color(0xFF7E94B4),
    muted2 = Color(0xFFBAE6FD),       // Ice light blue
    yellow = Color(0xFFFDE047),
    green = Color(0xFF34D399),
    red = Color(0xFFFF5C6C),
    purple = Color(0xFF0284C7),       // Deep ocean blue
    btnGradTop = Color(0xFF132546),
    btnGradBottom = Color(0xFF070E1A),
    sheetBg = Color(0xFD08101D),
)

val RgbBaseThemeColors = NexusColorPalette(
    bg = Color(0xFF0A0A0E),
    card = Color(0xFF14141C),
    cardBorder = Color(0xFF282836),
    chip = Color(0xFF1E1E2A),
    iconBtn = Color(0xFF1E1E2A),
    accent = Color(0xFFFF0055),
    accentDim = Color(0xFF3D0818),
    accentLight = Color(0xFFFF5599),
    text = Color(0xFFF8FAFC),
    muted = Color(0xFF94A3B8),
    muted2 = Color(0xFFE2E8F0),
    yellow = Color(0xFFFFCC00),
    green = Color(0xFF00FF88),
    red = Color(0xFFFF3366),
    purple = Color(0xFF9933FF),
    btnGradTop = Color(0xFF222230),
    btnGradBottom = Color(0xFF0E0E14),
    sheetBg = Color(0xFD0F0F16),
)

/** Wet asphalt and a grey sky: the only cold theme without a bright blue. */
val RainThemeColors = NexusColorPalette(
    bg = Color(0xFF090C0E), card = Color(0xFF12181B), cardBorder = Color(0xFF26323A), chip = Color(0xFF1B242A), iconBtn = Color(0xFF1B242A),
    accent = Color(0xFF7D9BAA), accentDim = Color(0xFF223038), accentLight = Color(0xFFB4CBD6),
    text = Color(0xFFF2F7F9), muted = Color(0xFF84959E), muted2 = Color(0xFFD3DFE5),
    yellow = Color(0xFFFFC83D), green = Color(0xFF4ADE80), red = Color(0xFFFF5C5C), purple = Color(0xFFB4CBD6),
    btnGradTop = Color(0xFF202B31), btnGradBottom = Color(0xFF0B0F12), sheetBg = Color(0xFD0C1114),
)

/** Night sky, deep indigo. */
val MeteorThemeColors = NexusColorPalette(
    bg = Color(0xFF070915), card = Color(0xFF10132A), cardBorder = Color(0xFF262B55), chip = Color(0xFF191D3E), iconBtn = Color(0xFF191D3E),
    accent = Color(0xFF6B78F5), accentDim = Color(0xFF1E2459), accentLight = Color(0xFFAAB2FF),
    text = Color(0xFFF3F4FF), muted = Color(0xFF8589B0), muted2 = Color(0xFFD5D8FA),
    yellow = Color(0xFFFFC83D), green = Color(0xFF4ADE80), red = Color(0xFFFF5C5C), purple = Color(0xFFAAB2FF),
    btnGradTop = Color(0xFF1D2248), btnGradBottom = Color(0xFF0A0C1C), sheetBg = Color(0xFD0A0C1C),
)

/** Dry leaves: brown and bronze, the bright spots are the leaves themselves. */
val MapleThemeColors = NexusColorPalette(
    bg = Color(0xFF0F0A07), card = Color(0xFF1B130E), cardBorder = Color(0xFF3A2B20), chip = Color(0xFF281C15), iconBtn = Color(0xFF281C15),
    accent = Color(0xFFC08A5A), accentDim = Color(0xFF3E2A1B), accentLight = Color(0xFFE2BC94),
    text = Color(0xFFFBF4EC), muted = Color(0xFFA08D7C), muted2 = Color(0xFFE9DACB),
    yellow = Color(0xFFFFC83D), green = Color(0xFF4ADE80), red = Color(0xFFFF5C5C), purple = Color(0xFFE2BC94),
    btnGradTop = Color(0xFF30221A), btnGradBottom = Color(0xFF130D09), sheetBg = Color(0xFD130D09),
)

/** A meadow at dusk: olive and straw. */
val MeadowThemeColors = NexusColorPalette(
    bg = Color(0xFF0A0C06), card = Color(0xFF14180D), cardBorder = Color(0xFF2D3520), chip = Color(0xFF1F2515), iconBtn = Color(0xFF1F2515),
    accent = Color(0xFFA5BC62), accentDim = Color(0xFF2C3818), accentLight = Color(0xFFCFE09A),
    text = Color(0xFFF7F9EE), muted = Color(0xFF909A7C), muted2 = Color(0xFFE0E7CC),
    yellow = Color(0xFFFFC83D), green = Color(0xFF4ADE80), red = Color(0xFFFF5C5C), purple = Color(0xFFCFE09A),
    btnGradTop = Color(0xFF262E19), btnGradBottom = Color(0xFF0D1008), sheetBg = Color(0xFD0D1008),
)

/** Black room, clear glass: the colour comes from the light in it (NX.prism). */
val PrismThemeColors = NexusColorPalette(
    bg = Color(0xFF060608), card = Color(0xFF141519), cardBorder = Color(0xFF2E3038), chip = Color(0xFF1E1F25), iconBtn = Color(0xFF1E1F25),
    accent = Color(0xFFB9BDD6), accentDim = Color(0xFF2A2C36), accentLight = Color(0xFFE2E4EC),
    text = Color(0xFFF6F6F8), muted = Color(0xFF8D8F9A), muted2 = Color(0xFFDCDDE4),
    yellow = Color(0xFFFFC83D), green = Color(0xFF4ADE80), red = Color(0xFFFF5C5C), purple = Color(0xFFE2E4EC),
    btnGradTop = Color(0xFF2A2C36), btnGradBottom = Color(0xFF0C0D10), sheetBg = Color(0xFD0B0B0E),
)

/** Glowing coals under cold ash; the flakes themselves fall on the home screen (AshEmbersOverlay). */
val AshThemeColors = NexusColorPalette(
    bg = Color(0xFF0E0A08),
    card = Color(0xFF1A1310),
    cardBorder = Color(0xFF3A2A20),
    chip = Color(0xFF271C16),
    iconBtn = Color(0xFF271C16),
    accent = Color(0xFFFF7A1A),
    accentDim = Color(0xFF4A230C),
    accentLight = Color(0xFFFFC79A),
    text = Color(0xFFFFF6EF),
    muted = Color(0xFFA8917F),
    muted2 = Color(0xFFF0DACA),
    yellow = Color(0xFFFFC83D),
    green = Color(0xFF4ADE80),
    red = Color(0xFFFF4B3E),
    purple = Color(0xFFFF9B54),
    btnGradTop = Color(0xFF33231A),
    btnGradBottom = Color(0xFF140D09),
    sheetBg = Color(0xFD120C09),
)

@Composable
fun rememberSecretRgbPalette(): NexusColorPalette {
    val transition = rememberInfiniteTransition(label = "secretRgbWave")
    val turn = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "secretRgbHue"
    )
    val hue by remember { derivedStateOf { (turn.value / 15f).toInt() * 15f } }

    val accent = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1.0f, 1.0f)))
    val accentLight = Color(android.graphics.Color.HSVToColor(floatArrayOf((hue + 45f) % 360f, 0.85f, 1.0f)))
    val accentDim = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1.0f, 0.45f)))
    val cardBorder = Color(android.graphics.Color.HSVToColor(floatArrayOf((hue + 180f) % 360f, 0.95f, 0.85f))).copy(alpha = 0.75f)

    return RgbBaseThemeColors.copy(
        bg = Color(0xFF07070C),
        card = Color(0xFF0F0F18),
        accent = accent,
        accentLight = accentLight,
        accentDim = accentDim,
        cardBorder = cardBorder,
        purple = Color(android.graphics.Color.HSVToColor(floatArrayOf((hue + 60f) % 360f, 1f, 1f))),
        green = Color(android.graphics.Color.HSVToColor(floatArrayOf((hue + 120f) % 360f, 1f, 1f))),
        yellow = Color(android.graphics.Color.HSVToColor(floatArrayOf((hue + 180f) % 360f, 1f, 1f))),
        red = Color(android.graphics.Color.HSVToColor(floatArrayOf((hue + 240f) % 360f, 1f, 1f)))
    )
}

/** Live colours of the user's custom theme (pushed from Settings by NexusTheme). */
object CustomThemeColors {
    var accent by mutableStateOf(Color(0xFF8B5CF6))
    var bg by mutableStateOf(Color(0xFF0A0812))
}

/** Builds a full palette from just an accent and a background colour (dark or light). */
fun customPalette(accent: Color, bg: Color): NexusColorPalette {
    val light = bg.luminance() > 0.5f
    val ink = if (light) Color.Black else Color.White
    val text = if (light) Color(0xFF16141C) else Color(0xFFF2F0F7)
    fun l(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)
    val card = l(l(bg, ink, if (light) 0.035f else 0.055f), accent, 0.06f)
    val chip = l(l(bg, ink, if (light) 0.07f else 0.10f), accent, 0.10f)
    return NexusColorPalette(
        bg = bg,
        card = card,
        cardBorder = accent.copy(alpha = if (light) 0.40f else 0.35f),
        chip = chip,
        iconBtn = chip,
        accent = accent,
        accentDim = l(bg, accent, if (light) 0.22f else 0.30f),
        accentLight = if (light) l(accent, Color.Black, 0.25f) else l(accent, Color.White, 0.55f),
        text = text,
        muted = l(text, bg, 0.45f),
        muted2 = l(text, accent, 0.35f),
        purple = l(accent, ink, 0.2f),
        btnGradTop = l(bg, accent, if (light) 0.10f else 0.18f),
        btnGradBottom = l(bg, ink, if (light) 0.02f else 0.03f),
        sheetBg = l(bg, ink, 0.03f).copy(alpha = 0.97f),
    )
}

/** AMOLED toggle: same theme on a pure-black background, cards only faintly lifted. */
fun amoledVariant(p: NexusColorPalette): NexusColorPalette {
    fun k(c: Color, t: Float) = androidx.compose.ui.graphics.lerp(Color.Black, c, t)
    return p.copy(
        bg = Color.Black,
        card = k(p.card, 0.55f),
        chip = k(p.chip, 0.75f),
        iconBtn = k(p.iconBtn, 0.75f),
        accentDim = k(p.accentDim, 0.8f),
        btnGradTop = k(p.btnGradTop, 0.7f),
        btnGradBottom = Color.Black,
        sheetBg = Color.Black.copy(alpha = 0.97f),
    )
}

/** Light-mode toggle: a light variant of the theme built from its accent. */
fun lightVariant(p: NexusColorPalette): NexusColorPalette {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(p.accent.toArgb(), it) }
    val bg = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 0.05f, 0.985f)))
    // Bright accents (yellow, cyan, white-ish) get darker so they stay readable on white.
    val accent = if (p.accent.luminance() > 0.45f) androidx.compose.ui.graphics.lerp(p.accent, Color.Black, 0.32f) else p.accent
    return customPalette(accent, bg).copy(
        yellow = Color(0xFFB7791F),
        green = Color(0xFF15803D),
        red = Color(0xFFDC2626),
    )
}

fun AppTheme.palette(): NexusColorPalette = when (this) {
    AppTheme.BASE -> BaseThemeColors
    AppTheme.AMOLED_BLACK -> AmoledBlackThemeColors
    AppTheme.GREEN_SCREEN -> GreenScreenThemeColors
    AppTheme.BLUE_SCREEN -> BlueScreenThemeColors
    AppTheme.RED_SCREEN -> RedScreenThemeColors
    AppTheme.WHITE_SCREEN -> WhiteScreenThemeColors
    AppTheme.HOME_SCREEN -> HomeScreenFallbackColors
    AppTheme.PINK_SCREEN -> PinkScreenThemeColors
    AppTheme.YELLOW_SCREEN -> YellowScreenThemeColors
    AppTheme.SAKURA -> SakuraBaseThemeColors
    AppTheme.WINTER -> WinterBaseThemeColors
    AppTheme.ASH -> AshThemeColors
    AppTheme.RAIN -> RainThemeColors
    AppTheme.METEOR -> MeteorThemeColors
    AppTheme.PRISM -> PrismThemeColors
    AppTheme.MAPLE -> MapleThemeColors
    AppTheme.MEADOW -> MeadowThemeColors
    AppTheme.SECRET_RGB -> RgbBaseThemeColors
    AppTheme.CUSTOM -> customPalette(CustomThemeColors.accent, CustomThemeColors.bg)
}

@Composable
fun rememberThemePalette(theme: AppTheme, context: Context): NexusColorPalette {
    return when (theme) {
        AppTheme.HOME_SCREEN -> rememberDynamicPalette(context)
        AppTheme.SECRET_RGB -> rememberSecretRgbPalette()
        AppTheme.CUSTOM -> {
            val a = CustomThemeColors.accent
            val b = CustomThemeColors.bg
            remember(a, b) { customPalette(a, b) }
        }
        else -> theme.palette()
    }
}

/** Dynamic colour tokens responding to the active theme */
object NX {
    var palette by mutableStateOf(BaseThemeColors)

    /** Visual language (Fluent / Material 3 / Liquid Glass) layered on top of the colour theme. */
    var style by mutableStateOf(DesignStyle.MATERIAL3)

    /** The NEXUS style: [style] is then MATERIAL3 (its base), this adds the NEXUS home, dock, background and tones. */
    var nexus by mutableStateOf(false)

    /** Page titles: Unbounded in the NEXUS style, the text font elsewhere. */
    val titleFont: FontFamily get() = if (nexus) UnboundedFamily else RussoOneFamily

    /** MD3 tonal roles for the current palette; recomputed only when the palette changes. */
    private var tonesFor: NexusColorPalette? = null
    private var tonesVivid = false
    private var tonesNexus = false
    private var tonesCache: Md3Tones? = null
    /** The Prism theme: the wave and the ring shimmer with the colours of the rainbow. */
    var prism by mutableStateOf(false)
    /** Custom theme: keep the picked accent's saturation in the M3 tones (see md3TonesFor). */
    var vividAccent by mutableStateOf(false)
    /** Set by NexusTheme for Material You (wallpaper dynamic colour); null = derive from palette. */
    var md3Override: Md3Tones? by mutableStateOf(null)

    val md3: Md3Tones
        get() {
            md3Override?.let { return it }
            val p = palette
            val vivid = vividAccent
            val nx = nexus
            if (tonesFor !== p || tonesVivid != vivid || tonesNexus != nx || tonesCache == null) {
                tonesCache = md3TonesFor(p, vivid).let { if (nx) it.nexus() else it }
                tonesNexus = nx
                tonesFor = p
                tonesVivid = vivid
            }
            return tonesCache!!
        }

    val isLightTheme: Boolean get() = palette.bg.luminance() > 0.5f

    val bg: Color get() = when (style) {
        DesignStyle.MATERIAL3, DesignStyle.NEXUS -> md3.surface
        else -> palette.bg
    }
    val card: Color get() = when (style) {
        DesignStyle.FLUENT -> palette.card
        DesignStyle.MATERIAL3, DesignStyle.NEXUS -> md3.surfaceContainerLow
        DesignStyle.LIQUID_GLASS -> Glass.fill(isLightTheme, 0)
    }
    val cardBorder: Color get() = when (style) {
        DesignStyle.FLUENT -> palette.cardBorder
        DesignStyle.MATERIAL3, DesignStyle.NEXUS -> md3.outlineVariant
        DesignStyle.LIQUID_GLASS -> Ios.separator
    }
    val chip: Color get() = when (style) {
        DesignStyle.FLUENT -> palette.chip
        DesignStyle.MATERIAL3, DesignStyle.NEXUS -> md3.surfaceContainerHigh
        DesignStyle.LIQUID_GLASS -> Ios.fill
    }
    val iconBtn: Color get() = when (style) {
        DesignStyle.FLUENT -> palette.iconBtn
        DesignStyle.MATERIAL3, DesignStyle.NEXUS -> md3.surfaceContainerHighest
        DesignStyle.LIQUID_GLASS -> Glass.fill(isLightTheme, 2)
    }
    val accent: Color get() = if (style == DesignStyle.MATERIAL3) md3.primary else palette.accent

    /** Fill/outline of a selected list item (server row, option) in the current style. */
    val selectedFill: Color get() = when (style) {
        DesignStyle.FLUENT -> palette.accentDim
        DesignStyle.MATERIAL3, DesignStyle.NEXUS -> md3.secondaryContainer
        DesignStyle.LIQUID_GLASS -> Ios.fillStrong
    }
    val selectedBorder: Color get() = when (style) {
        DesignStyle.FLUENT -> palette.accent.copy(alpha = 0.45f)
        DesignStyle.MATERIAL3, DesignStyle.NEXUS -> Color.Transparent
        DesignStyle.LIQUID_GLASS -> Color.Transparent
    }
    /** Content on an accent-filled control (M3: onPrimary; other styles: white as before). */
    // white text on a white accent (White theme) disappeared: light accents get near-black ink
    val onAccent: Color get() = if (style == DesignStyle.MATERIAL3) md3.onPrimary else if (palette.accent.luminance() > 0.6f) Color(0xFF16161A) else Color.White
    val accentDim: Color get() = if (style == DesignStyle.MATERIAL3) md3.secondaryContainer else palette.accentDim
    val accentLight: Color get() = if (style == DesignStyle.MATERIAL3) md3.primary else palette.accentLight
    val text: Color get() = if (style == DesignStyle.MATERIAL3) md3.onSurface else palette.text
    val muted: Color get() = when {
        style == DesignStyle.MATERIAL3 -> md3.onSurfaceVariant
        // iOS secondaryLabel
        style == DesignStyle.LIQUID_GLASS -> Ios.secondary
        else -> palette.muted
    }
    val muted2: Color get() = when {
        style == DesignStyle.MATERIAL3 -> md3.onSurfaceVariant
        style == DesignStyle.LIQUID_GLASS && !isLightTheme -> palette.text.copy(alpha = 0.85f)
        else -> palette.muted2
    }
    val yellow: Color get() = palette.yellow
    val green: Color get() = palette.green
    val red: Color get() = palette.red
    val purple: Color get() = palette.purple
    val btnGradTop: Color get() = when (style) {
        DesignStyle.FLUENT -> palette.btnGradTop
        DesignStyle.MATERIAL3, DesignStyle.NEXUS -> md3.surfaceContainerHigh
        DesignStyle.LIQUID_GLASS -> Ios.fill
    }
    val btnGradBottom: Color get() = when (style) {
        DesignStyle.FLUENT -> palette.btnGradBottom
        DesignStyle.MATERIAL3, DesignStyle.NEXUS -> md3.surfaceContainerHigh
        DesignStyle.LIQUID_GLASS -> Ios.fill
    }
    val sheetBg: Color get() = when (style) {
        DesignStyle.FLUENT -> palette.sheetBg
        DesignStyle.MATERIAL3, DesignStyle.NEXUS -> md3.surfaceContainerLow
        DesignStyle.LIQUID_GLASS -> Ios.cell
    }
}

/**
 * Brand font since 5.0: Onest (OFL), a strict neo-grotesque with proper Cyrillic, replacing the
 * soft Russo One. One variable file; each weight is pinned through the wght axis.
 * (The val keeps its old name so every call site stays as it was.)
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun onest(w: Int) = Font(
    R.font.onest, FontWeight(w),
    variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(w)),
)

val RussoOneFamily = FontFamily(
    onest(400), onest(500), onest(600), onest(700), onest(800), onest(900),
)

/** Headline font of the NEXUS style: Unbounded (OFL), Latin + Russian letters only. */
val UnboundedFamily = FontFamily(Font(R.font.unbounded, FontWeight.Normal), Font(R.font.unbounded, FontWeight.Black))

private fun createTypography(fontFamily: FontFamily): Typography {
    val d = Typography()
    return Typography(
        // one figure style everywhere: the brand font's own digits (never a device monospace);
        // only the running timer uses tabular figures so it doesn't wobble
        displayLarge = d.displayLarge.copy(fontFamily = fontFamily),
        displayMedium = d.displayMedium.copy(fontFamily = fontFamily),
        displaySmall = d.displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = d.headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = d.headlineMedium.copy(fontFamily = fontFamily),
        headlineSmall = d.headlineSmall.copy(fontFamily = fontFamily),
        titleLarge = d.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = d.titleMedium.copy(fontFamily = fontFamily),
        titleSmall = d.titleSmall.copy(fontFamily = fontFamily),
        bodyLarge = d.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = d.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = d.bodySmall.copy(fontFamily = fontFamily),
        labelLarge = d.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = d.labelMedium.copy(fontFamily = fontFamily),
        labelSmall = d.labelSmall.copy(fontFamily = fontFamily),
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun NexusTheme(
    appTheme: AppTheme = AppTheme.BASE,
    appFont: AppFont = AppFont.RUSSO_ONE,
    designStyle: DesignStyle = DesignStyle.NEXUS,
    nexusGrid: Boolean = false,
    nexusBgLevel: Int = 3,
    customAccent: Int = 0xFF8B5CF6.toInt(),
    customBg: Int = 0xFF0A0812.toInt(),
    amoled: Boolean = false,
    lightMode: Boolean = false,
    showStars: Boolean = true,
    bgShapes: Int = 0,
    fluentBloom: Int = 3,
    bgPhotoVer: Long = 0L,
    bgPhotoBlur: Int = 18,
    bgPhotoDim: Int = 45,
    content: @Composable () -> Unit
) {
    val ctx = LocalContext.current
    // meme "slop design": one generic AI-app look over any style and theme (Fluent cards, violet
    // gradients, glow, system sans); the user's real settings stay untouched underneath
    val slop = Memes.slop
    @Suppress("NAME_SHADOWING") val nexus = !slop && designStyle == DesignStyle.NEXUS
    @Suppress("NAME_SHADOWING") val designStyle = if (slop) DesignStyle.FLUENT else designStyle.base
    CustomThemeColors.accent = Color(customAccent)
    CustomThemeColors.bg = Color(customBg)
    // Own background photo, drawn below (it does not colour the Home Screen theme: that is the wallpaper's)
    val photo = rememberCustomPhoto(CustomPhoto.BACKGROUND, bgPhotoVer)
    val basePalette = rememberThemePalette(appTheme, ctx)
    NX.palette = when {
        slop -> SlopPalette
        lightMode -> remember(basePalette) { lightVariant(basePalette) }
        amoled -> remember(basePalette) { amoledVariant(basePalette) }
        else -> basePalette
    }
    // Status-bar icons must be dark on the light theme.
    val view = androidx.compose.ui.platform.LocalView.current
    val lightBars = NX.palette.bg.luminance() > 0.5f
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
            }
        }
    }
    NX.style = designStyle
    NX.nexus = nexus
    // Material You: with the wallpaper colour theme on Android 12+, use the system dynamic scheme.
    val wallpaperGen = if (appTheme == AppTheme.HOME_SCREEN) rememberWallpaperGeneration(ctx) else 0
    // The system Material You scheme only when it really follows the wallpaper: same hue as the
    // wallpaper's own colour. Otherwise (stock blue on vendor skins) the tones come from our palette.
    val dynamicScheme = if (designStyle == DesignStyle.MATERIAL3 && appTheme == AppTheme.HOME_SCREEN &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) remember(ctx, lightMode, wallpaperGen) {
        runCatching {
            val cs = if (lightMode) androidx.compose.material3.dynamicLightColorScheme(ctx) else dynamicDarkColorScheme(ctx)
            val wall = wallpaperSeed(ctx)
            when {
                wall == null || wall.fromSystemScheme -> cs
                satOf(wall.primary) >= 0.035f && hueDistance(wall.primary, cs.primary) <= 30f -> cs
                else -> null
            }
        }.getOrNull()
    } else null
    // Written once: writing false and then true again made every pass schedule the next one, forever
    NX.prism = appTheme == AppTheme.PRISM
    NX.vividAccent = appTheme == AppTheme.CUSTOM || (appTheme == AppTheme.HOME_SCREEN && dynamicScheme == null)
    // Light mode -> the light system scheme; AMOLED -> the dark one on pure-black surfaces.
    NX.md3Override = dynamicScheme?.let { cs ->
        val tones = md3TonesFrom(cs, light = lightMode)
        (if (amoled && !lightMode) tones.onAmoledBlack() else tones).let { if (nexus) it.nexus() else it }
    }
    val density = LocalDensity.current
    // Text size does not follow the system setting (see MainActivity.attachBaseContext)
    val customDensity = Density(density = density.density, fontScale = 1f)
    // Always the brand font (Russo One); the old "system font" choice is ignored on purpose.
    val activeFontFamily = if (slop) androidx.compose.ui.text.font.FontFamily.SansSerif else RussoOneFamily
    val typography = remember(activeFontFamily) {
        createTypography(activeFontFamily)
    }

    CompositionLocalProvider(
        LocalDensity provides customDensity,
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = activeFontFamily)
    ) {
        val scheme = if (designStyle == DesignStyle.MATERIAL3) NX.md3.toColorScheme() else darkColorScheme(
            primary = NX.accent,
            onPrimary = if (appTheme == AppTheme.WHITE_SCREEN) Color.Black else Color.White,
            background = NX.bg,
            onBackground = NX.text,
            surface = NX.card,
            onSurface = NX.text,
            surfaceVariant = NX.iconBtn,
            onSurfaceVariant = NX.muted,
            outline = NX.cardBorder,
        )
        MaterialTheme(colorScheme = scheme, typography = typography) {
            CompositionLocalProvider(
                // NEXUS has its own touch feedback: no Material ripple anywhere, stock components included
                androidx.compose.foundation.LocalIndication provides if (nexus) NexusIndication else androidx.compose.foundation.LocalIndication.current,
                androidx.compose.material3.LocalRippleConfiguration provides if (nexus) null else androidx.compose.material3.LocalRippleConfiguration.current,
                LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = activeFontFamily)
            ) {
                // ONE stable tree for every style: content() is always called from the same place,
                // so switching style/theme keeps the current tab and settings sub-screen.
                val glass = designStyle == DesignStyle.LIQUID_GLASS
                val haze = remember { dev.chrisbanes.haze.HazeState() }
                if (glass || (nexus && LiquidBackdrop.supported)) GlassLightSensor()
                CompositionLocalProvider(LocalGlassHaze provides (if (glass) haze else null)) {
                    val flip = remember { androidx.compose.animation.core.Animatable(if (Memes.flipped) 180f else 0f) }
                    androidx.compose.runtime.LaunchedEffect(Memes.flipped) {
                        flip.animateTo(
                            if (Memes.flipped) 180f else 0f,
                            androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 90f),
                        )
                    }
                    Box(
                        Modifier.fillMaxSize()
                            .graphicsLayer { rotationZ = flip.value }
                            .themeTransitionHost().shockWave()
                            .then(if (nexus && nexusGrid && nexusBgLevel > 0) Modifier.nexusTaps() else Modifier)
                    ) {
                        // Own photo replaces the style's backdrop (and is what Liquid Glass refracts)
                        if (glass && photo != null) PhotoBackdrop(photo, bgPhotoBlur, bgPhotoDim, Modifier.glassSource(zIndex = 0f).liquidBackgroundSource())
                        else if (glass) GlassBackdrop(Modifier.glassSource(zIndex = 0f).liquidBackgroundSource(), stars = showStars)
                        // NEXUS: the backdrop is recorded too, the drop on the home screen refracts it
                        else if (nexus) Box(Modifier.fillMaxSize().liquidBackgroundSource().background(NX.bg)) {
                            if (photo != null) PhotoBackdrop(photo, bgPhotoBlur, bgPhotoDim)
                            NexusBackdrop(nexusGrid, if (photo != null) 0 else nexusBgLevel)
                        }
                        Surface(
                            color = if (glass || nexus) Color.Transparent else NX.bg,
                            contentColor = NX.text,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                if (!glass && !nexus && photo != null) PhotoBackdrop(photo, bgPhotoBlur, bgPhotoDim)
                                // Liquid Glass has its own backdrop (gradient + stars); shapes go to the others
                                // M3 gets its drifting shapes, Fluent its own accent bloom
                                if (photo == null && !nexus && designStyle == DesignStyle.MATERIAL3) BackgroundShapes(
                                    bgShapes,
                                    listOf(NX.md3.surfaceContainerHigh.copy(alpha = 0.85f), NX.md3.surfaceContainerHighest.copy(alpha = 0.62f)),
                                )
                                if (slop) SlopBackdrop()
                                else if (photo == null && designStyle == DesignStyle.FLUENT) FluentBloom(NX.accent, NX.accentLight, fluentBloom)
                                content()
                            }
                        }
                    }
                }
            }
        }
    }
}
