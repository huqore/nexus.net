package net.nexus.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Fluent background: a soft "bloom" of accent-coloured ribbons fanning out of the lower corner,
 * slowly breathing, over a faint mica tint. Nothing like the M3 shapes.
 * [level] 0 = off, 1..5 = brightness.
 */
@Composable
fun FluentBloom(accent: Color, accentLight: Color, level: Int, modifier: Modifier = Modifier) {
    if (level <= 0) return
    val t by rememberInfiniteTransition(label = "bloom").animateFloat(
        0f, 1f, infiniteRepeatable(tween(36_000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    val strength = 0.25f + 0.15f * level.coerceIn(1, 5)
    val petal = remember { Path() }
    val status by net.nexus.app.vpn.VpnState.status.collectAsStateWithLifecycle()
    val prism by androidx.compose.animation.core.animateFloatAsState(prismShare(status), tween(1100), label = "bloomPrism")
    val hues = remember(accent, prism, NX.isLightTheme) { if (prism > .01f) rainbowAround(accent, prism * .8f, NX.isLightTheme) else null }
    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        val w = size.width; val h = size.height
        // mica: faint accent tint from the top, a little deeper at the corner where the bloom lives
        drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.05f * strength), Color.Transparent, accent.copy(alpha = 0.08f * strength))))
        val focus = Offset(w * 1.02f, h * 1.04f)
        val len = maxOf(w, h) * 1.05f
        val ph = t * 2f * PI.toFloat()
        val petals = 5
        for (i in 0 until petals) {
            val k = i / (petals - 1f)
            val base = -175f + k * 80f // fan from pointing left to pointing up
            val sway = sin(ph + i * 1.3f) * 5f
            val l = len * (0.78f + 0.22f * sin(ph * 0.5f + i).let { (it + 1f) / 2f })
            val wid = l * (0.20f - 0.03f * k)
            val col = hues?.get(i * 2) ?: lerp(accent, accentLight, k)
            // a long soft ribbon: narrow at the focus, wide in the middle, rounded at the tip
            petal.reset()
            petal.moveTo(focus.x, focus.y)
            petal.cubicTo(focus.x + l * 0.35f, focus.y - wid, focus.x + l * 0.80f, focus.y - wid * 1.15f, focus.x + l, focus.y - wid * 0.25f)
            petal.cubicTo(focus.x + l * 1.04f, focus.y + wid * 0.2f, focus.x + l * 0.70f, focus.y + wid * 0.55f, focus.x, focus.y)
            petal.close()
            rotate(base + sway, pivot = focus) {
                drawPath(
                    petal,
                    Brush.linearGradient(
                        0f to col.copy(alpha = 0f),
                        0.25f to col.copy(alpha = 0.10f * strength),
                        0.7f to col.copy(alpha = 0.22f * strength),
                        1f to col.copy(alpha = 0.04f * strength),
                        start = focus, end = Offset(focus.x + l, focus.y),
                    ),
                )
            }
        }
        // glow where the ribbons meet
        drawCircle(
            Brush.radialGradient(listOf(accentLight.copy(alpha = 0.18f * strength), Color.Transparent), center = focus, radius = len * 0.55f),
            radius = len * 0.55f, center = focus,
        )
    }
}
