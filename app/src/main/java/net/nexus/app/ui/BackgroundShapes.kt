package net.nexus.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** One quiet background shape: where it floats, how big, which forms it cycles through. */
private class BgShape(
    val fx: Float, val fy: Float, val sizeFrac: Float, val spinDeg: Float, val forms: List<String>,
    val periodS: Float, val phase: Float, val tone: Int,
)

// Placed around the edges (partly off-screen) so content stays readable; order = how they are added.
private val BgLayout = listOf(
    BgShape(-0.08f, 0.10f, 0.62f, 9f, listOf("clover8", "cookie9", "flower", "cookie12"), 5.9f, 0.0f, 0),
    BgShape(1.02f, 0.20f, 0.42f, -12f, listOf("cookie6", "sunny", "cookie4", "clover4"), 5.2f, 1.3f, 1),
    BgShape(0.08f, 0.93f, 0.55f, -9f, listOf("cookie9", "cookie6", "soft_burst", "cookie12"), 6.5f, 2.1f, 0),
    BgShape(1.00f, 0.86f, 0.36f, 15f, listOf("squircle", "cookie4", "pentagon", "clover4"), 4.5f, 3.0f, 1),
    BgShape(0.92f, 0.52f, 0.24f, 21f, listOf("cookie12", "flower", "cookie6"), 4.2f, 0.7f, 0),
    BgShape(0.02f, 0.50f, 0.28f, -18f, listOf("sunny", "cookie9", "clover8"), 4.9f, 1.9f, 1),
    BgShape(0.55f, 0.02f, 0.30f, 12f, listOf("cookie4", "cookie12", "squircle"), 5.5f, 2.6f, 0),
    BgShape(0.45f, 1.02f, 0.34f, -15f, listOf("flower", "cookie6", "sunny"), 6.2f, 0.4f, 1),
)
const val BG_SHAPES_MAX = 8

/**
 * Material 3 shapes drifting behind the content: they slowly turn and, every few seconds, melt
 * into another form. Ticks at ~20 fps — the motion is so slow it looks continuous, and the screen
 * is not redrawn 60 times a second just for decoration. [count] = 0 draws nothing.
 */
@Composable
fun BackgroundShapes(count: Int, colors: List<Color>, modifier: Modifier = Modifier) {
    if (count <= 0) return
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (MotionPrefs.reduced) return@LaunchedEffect
        val start = androidx.compose.runtime.withFrameNanos { it } // the frames' own clock, so t never goes below zero
        while (true) {
            // withFrameNanos suspends while nothing is drawn (app in the background, screen off),
            // the old plain delay loop kept waking the CPU 30 times a second forever
            val now = androidx.compose.runtime.withFrameNanos { it }
            t = (now - start) / 1e9f
            delay(if (Perf.low) 66 else 33) // ~30 fps (15 on weak phones): the motion is slow
        }
    }
    val path = remember { Path() }
    // own layer: redrawing the shapes does not re-record the content drawn over them
    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        val w = size.width
        BgLayout.take(count.coerceAtMost(BG_SHAPES_MAX)).forEach { s ->
            val cycle = (t + s.phase * s.periodS) / s.periodS
            val i = cycle.toInt()
            val f = cycle - i
            // hold a form, then melt into the next over the last 35% of the period
            val m = ((f - 0.65f) / 0.35f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
            val a = ButtonShapes.radii(s.forms[i % s.forms.size])
            val b = ButtonShapes.radii(s.forms[(i + 1) % s.forms.size])
            val r = ButtonShapes.morph(a, b, m)
            val drift = 18f * density
            val cx = s.fx * w + sin(t * 0.33f + s.phase) * drift
            val cy = s.fy * size.height + cos(t * 0.27f + s.phase) * drift
            ButtonShapes.path(path, r, cx, cy, s.sizeFrac * w / 2f, rotation = t * s.spinDeg + s.phase * 57f)
            drawPath(path, colors[s.tone % colors.size])
        }
    }
}
