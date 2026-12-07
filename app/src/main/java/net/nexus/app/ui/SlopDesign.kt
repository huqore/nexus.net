package net.nexus.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Meme: "slop design". The app put on the uniform of every generated landing page: violet-to-blue
 * gradients, glowing violet borders, slate text, emerald "success", Roboto instead of the brand
 * font, aurora blobs, twinkling sparkles and the obligatory "AI-powered" pill. Applied over any
 * style and theme from NexusTheme; switching it off restores the user's own look untouched.
 */

/** Tailwind defaults, the house colours of slop: violet-500, indigo-900, slate-50/400, emerald-500. */
val SlopPalette = NexusColorPalette(
    bg = Color(0xFF0B0B1A),
    card = Color(0xFF14142B),
    cardBorder = Color(0x998B5CF6),
    chip = Color(0xFF1E1B4B),
    iconBtn = Color(0xFF1E1B4B),
    accent = Color(0xFF8B5CF6),
    accentDim = Color(0xFF312E81),
    accentLight = Color(0xFFC4B5FD),
    text = Color(0xFFF8FAFC),
    muted = Color(0xFF94A3B8),
    muted2 = Color(0xFFCBD5E1),
    yellow = Color(0xFFFBBF24),
    green = Color(0xFF10B981),
    red = Color(0xFFF43F5E),
    purple = Color(0xFFEC4899),
    btnGradTop = Color(0xFF8B5CF6),
    btnGradBottom = Color(0xFF3B82F6),
    sheetBg = Color(0xF20F0F23),
)

/** Violet -> pink -> blue: the gradient of every generated landing page. */
val SlopBrush = Brush.linearGradient(listOf(Color(0xFFA78BFA), Color(0xFFEC4899), Color(0xFF60A5FA)))

/** Headline style: gradient text while slop design is on (pass color = Color.Unspecified then). */
@Composable
fun slopHeadline(): androidx.compose.ui.text.TextStyle =
    if (Memes.slop) androidx.compose.material3.LocalTextStyle.current.copy(brush = SlopBrush)
    else androidx.compose.material3.LocalTextStyle.current

/** Ink for a headline: unspecified under slop so the gradient brush shows. */
fun slopInk(normal: Color): Color = if (Memes.slop) Color.Unspecified else normal

/** Emoji in front of a text while slop design is on; the plain text otherwise. */
fun slopify(text: String, emoji: String): String = if (Memes.slop) "$emoji $text" else text

private class Sparkle(val x: Float, val y: Float, val size: Float, val phase: Float)

/** Aurora blobs drifting behind everything, plus four-point sparkles that twinkle. */
@Composable
fun SlopBackdrop() {
    val t by rememberInfiniteTransition(label = "slop").animateFloat(
        0f, 1f, infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart), label = "slopT",
    )
    val sparkles = remember {
        val r = java.util.Random(42)
        List(16) { Sparkle(r.nextFloat(), r.nextFloat(), 5f + r.nextFloat() * 9f, r.nextFloat()) }
    }
    val star = remember { Path() }
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val a = t * 2f * PI.toFloat()
        val w = size.width; val h = size.height
        fun blob(color: Color, cx: Float, cy: Float, r: Float) = drawCircle(
            Brush.radialGradient(listOf(color, Color.Transparent), center = Offset(cx, cy), radius = r),
            radius = r, center = Offset(cx, cy),
        )
        blob(Color(0x737C3AED), w * (0.2f + 0.12f * cos(a)), h * (0.18f + 0.06f * sin(a)), w * 0.85f)
        blob(Color(0x5C3B82F6), w * (0.85f + 0.1f * sin(a)), h * (0.62f + 0.08f * cos(a)), w * 0.8f)
        blob(Color(0x47EC4899), w * (0.45f + 0.15f * sin(a + 1.3f)), h * (0.92f + 0.04f * cos(a)), w * 0.7f)
        sparkles.forEach { s ->
            val tw = (sin((t * 6f + s.phase) * 2f * PI.toFloat()) + 1f) / 2f
            val r = s.size * density * (0.4f + 0.6f * tw)
            val c = Offset(s.x * w, s.y * h)
            star.reset()
            // four-point sparkle: thin diamond arms with a pinched waist
            star.moveTo(c.x, c.y - r)
            star.quadraticTo(c.x, c.y, c.x + r, c.y)
            star.quadraticTo(c.x, c.y, c.x, c.y + r)
            star.quadraticTo(c.x, c.y, c.x - r, c.y)
            star.quadraticTo(c.x, c.y, c.x, c.y - r)
            star.close()
            drawPath(star, Color.White.copy(alpha = 0.25f + 0.6f * tw))
        }
    }
}

/** The pill every generated app has, glowing above the logo. */
@Composable
fun SlopBadge() {
    Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.TopCenter) {
        val shape = RoundedCornerShape(50)
        Text(
            AppLang.t("✨ Работает на ИИ", "✨ AI-powered"),
            fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
            modifier = Modifier
                .shadow(14.dp, shape, ambientColor = Color(0xFF8B5CF6), spotColor = Color(0xFF8B5CF6))
                .background(Brush.horizontalGradient(listOf(Color(0xFF8B5CF6), Color(0xFFEC4899), Color(0xFF3B82F6))), shape)
                .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

/** Slop design swaps every icon for an emoji; the rest of the time this is just the Material icon. */
private val SlopEmoji = mapOf(
    "AcUnit" to "❄️", "AccessTime" to "⏰", "Add" to "➕", "Animation" to "🎬", "Apps" to "📱",
    "ArrowBack" to "👈", "ArrowForward" to "👉", "AutoAwesome" to "✨", "BarChart" to "📊", "Bolt" to "⚡",
    "Campaign" to "📣", "Casino" to "🎰", "Check" to "✅", "CheckCircle" to "✅", "Close" to "❌",
    "DataUsage" to "📈", "Devices" to "📱", "Diamond" to "💎", "Dns" to "🗄️", "Download" to "⬇️",
    "EmojiEvents" to "🏆", "ErrorOutline" to "⚠️", "Event" to "📅", "Favorite" to "❤️", "FileDownload" to "📥",
    "FileUpload" to "📤", "HelpOutline" to "❓", "Home" to "🏠", "HourglassTop" to "⏳", "KeyboardArrowRight" to "👉",
    "Language" to "🌐", "LocalFireDepartment" to "🔥", "Lock" to "🔒", "Logout" to "🚪", "OpenInNew" to "🔗",
    "Palette" to "🎨", "PowerSettingsNew" to "🔌", "Public" to "🌍", "Refresh" to "🔄", "Schedule" to "⏰",
    "Security" to "🛡️", "Send" to "🚀", "Settings" to "⚙️", "Shield" to "🛡️", "Spa" to "🌸",
    "SportsEsports" to "🎮", "Star" to "⭐", "SystemUpdate" to "📲", "TouchApp" to "👆", "Visibility" to "👀",
    "VisibilityOff" to "🙈", "Wallpaper" to "🖼️", "Wifi" to "📶",
)

@Composable
private fun SlopEmojiIcon(emoji: String, modifier: Modifier) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.size(24.dp), contentAlignment = Alignment.Center) {
        val fs = with(androidx.compose.ui.platform.LocalDensity.current) { (minOf(maxWidth, maxHeight) * 0.8f).toSp() }
        Text(emoji, fontSize = fs, lineHeight = fs, maxLines = 1, softWrap = false)
    }
}

@Composable
fun Icon(
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = androidx.compose.material3.LocalContentColor.current,
) {
    if (Memes.slop) SlopEmojiIcon(SlopEmoji[imageVector.name.substringAfterLast('.')] ?: "✨", modifier)
    else androidx.compose.material3.Icon(imageVector, contentDescription, modifier, tint)
}

@Composable
fun Icon(
    painter: androidx.compose.ui.graphics.painter.Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = androidx.compose.material3.LocalContentColor.current,
) {
    if (Memes.slop) SlopEmojiIcon("✨", modifier)
    else androidx.compose.material3.Icon(painter, contentDescription, modifier, tint)
}

@Composable
fun Icon(
    bitmap: androidx.compose.ui.graphics.ImageBitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = androidx.compose.material3.LocalContentColor.current,
) {
    if (Memes.slop) SlopEmojiIcon("✨", modifier)
    else androidx.compose.material3.Icon(bitmap, contentDescription, modifier, tint)
}
