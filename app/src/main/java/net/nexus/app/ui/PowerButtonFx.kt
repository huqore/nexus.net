package net.nexus.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.material.icons.filled.PowerSettingsNew
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The kind of press effect the power button plays (one per design style). */
enum class PressFxKind { SHAPE_BURST, RING, NONE }

/** Fire-and-forget trigger for [PressFxLayer]. */
class PressFxTrigger {
    var fired by mutableLongStateOf(0L)
        private set
    fun fire() { if (!MotionPrefs.reduced) fired = System.nanoTime() }
}

/** System "Remove animations" (animator duration scale 0): decorative effects stay off. */
object MotionPrefs {
    var reduced by androidx.compose.runtime.mutableStateOf(false)
    fun refresh(ctx: android.content.Context) {
        reduced = runCatching {
            android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Smoothly morphs the button outline whenever [id] changes (M3 shape morph), so picking a new
 * shape in the sandbox flows from the old one instead of jumping.
 */
@Composable
fun rememberShapeMorph(id: String, active: Boolean = true): FloatArray {
    var from by remember { mutableStateOf(ButtonShapes.radii(id)) }
    var to by remember { mutableStateOf(ButtonShapes.radii(id)) }
    val t = remember { Animatable(1f) }
    LaunchedEffect(id, active) {
        suspend fun go(target: FloatArray) {
            if (target === to) return
            from = ButtonShapes.morph(from, to, t.value)
            to = target
            t.snapTo(0f)
            t.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f))
        }
        if (id != ButtonShapes.LIVE) { go(ButtonShapes.radii(id)); return@LaunchedEffect }
        // the live shape: a new form every few seconds while the VPN is on; off, it rests on its first form
        if (!active) { go(ButtonShapes.radii(ButtonShapes.LIVE_CYCLE[0])); return@LaunchedEffect }
        var i = 0
        while (true) {
            go(ButtonShapes.radii(ButtonShapes.LIVE_CYCLE[i % ButtonShapes.LIVE_CYCLE.size]))
            i++
            kotlinx.coroutines.delay(1_800)
        }
    }
    return ButtonShapes.morph(from, to, t.value.coerceIn(0f, 1f))
}

private class Particle(
    val angle: Float, val dist: Float, val sizeDp: Float, val spin: Float, val shape: FloatArray, val color: Int,
)

/**
 * Press effect drawn around the power button (it is allowed to spill outside the button):
 * M3 — a burst of small Expressive shapes in the theme colours; Fluent — a soft ring wave.
 * The glass shock wave is screen-wide and lives in [ShockWave].
 */
@Composable
fun PressFxLayer(trigger: PressFxTrigger, kind: PressFxKind, colors: List<Color>, modifier: Modifier = Modifier) {
    if (kind == PressFxKind.NONE) return
    val progress = remember { Animatable(1f) }
    var particles by remember { mutableStateOf(emptyList<Particle>()) }
    val fired = trigger.fired
    LaunchedEffect(fired) {
        if (fired == 0L) return@LaunchedEffect
        if (kind == PressFxKind.SHAPE_BURST) {
            val rnd = Random(fired)
            val pool = ButtonShapes.library.filter { it.id != ButtonShapes.LIVE && it.id != "circle" }
            val n = 12
            particles = List(n) { i ->
                Particle(
                    angle = (i * 360f / n + rnd.nextFloat() * 22f - 11f) * (Math.PI.toFloat() / 180f),
                    dist = 0.95f + rnd.nextFloat() * 0.55f,
                    sizeDp = 12f + rnd.nextFloat() * 12f,
                    spin = (if (rnd.nextBoolean()) 1f else -1f) * (90f + rnd.nextFloat() * 180f),
                    shape = ButtonShapes.radii(pool[rnd.nextInt(pool.size)].id),
                    color = i % colors.size.coerceAtLeast(1),
                )
            }
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(if (kind == PressFxKind.SHAPE_BURST) 760 else 900, easing = LinearOutSlowInEasing))
    }
    val path = remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val outer = size.minDimension / 2f
        when (kind) {
            PressFxKind.SHAPE_BURST -> {
                val travel = FastOutSlowInEasing.transform(p)
                val alpha = (1f - p).let { it * it }.coerceIn(0f, 1f)
                val pop = if (p < 0.18f) p / 0.18f else 1f - (p - 0.18f) * 0.45f
                particles.forEach { pt ->
                    val d = outer * (0.45f + pt.dist * travel)
                    val c = Offset(center.x + d * cos(pt.angle), center.y + d * sin(pt.angle))
                    val r = pt.sizeDp.dp.toPx() / 2f * pop
                    ButtonShapes.path(path, pt.shape, 0f, 0f, r)
                    translate(c.x, c.y) {
                        rotate(pt.spin * travel, pivot = Offset.Zero) {
                            drawPath(path, colors[pt.color % colors.size].copy(alpha = alpha))
                        }
                    }
                }
            }
            PressFxKind.RING -> {
                val e = FastOutSlowInEasing.transform(p)
                val color = colors.firstOrNull() ?: Color.White
                drawCircle(color.copy(alpha = 0.45f * (1f - p)), radius = outer * (0.7f + 0.65f * e), style = Stroke(3.dp.toPx() * (1f - p * 0.6f)))
                drawCircle(color.copy(alpha = 0.18f * (1f - p)), radius = outer * (0.7f + 0.4f * e), style = Stroke(10.dp.toPx() * (1f - p)))
            }
            PressFxKind.NONE -> Unit
        }
    }
}
