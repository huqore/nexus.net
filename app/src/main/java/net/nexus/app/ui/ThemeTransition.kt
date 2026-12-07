package net.nexus.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/**
 * Smooth style / colour-theme switches. Right before a change the current frame is frozen into a
 * bitmap; the new look is then revealed through a circle growing from where the finger last
 * touched, while the frozen frame fades. The first frames of the new style (the costly ones) are
 * hidden under the still picture, so the switch never stutters or flashes.
 */
object ThemeTransition {
    private var layer: GraphicsLayer? = null
    private var scope: CoroutineScope? = null
    internal var snapshot by mutableStateOf<ImageBitmap?>(null)
    internal val progress = Animatable(1f)
    internal var origin = Offset.Zero
    private var busy = false
    /** Layout of the host (the themed root), to map a control's position into it. */
    internal var host: androidx.compose.ui.layout.LayoutCoordinates? = null
    /** Set right before [change] by a control that restyles the app (AMOLED/light switches). */
    private var pendingAnchor: androidx.compose.ui.layout.LayoutCoordinates? = null
    /** While set, the reveal keeps a live hole around the anchor from the first frame on. */
    internal var holeActive = false

    /**
     * The next [change] grows its circle from the centre of [anchor] (not the finger) and keeps the
     * anchor itself live from the very first frame, so a switch's thumb slides in the new theme
     * at the same moment the theme starts changing, instead of freezing under the snapshot.
     */
    fun anchorNextAt(anchor: androidx.compose.ui.layout.LayoutCoordinates?) { pendingAnchor = anchor }

    internal fun attach(l: GraphicsLayer, s: CoroutineScope) { layer = l; scope = s }

    /** Runs [apply] (a settings change that restyles the app) behind the reveal animation. */
    fun change(apply: () -> Unit) {
        val l = layer; val s = scope
        val anchor = pendingAnchor; pendingAnchor = null
        if (l == null || s == null || busy || MotionPrefs.reduced) { apply(); return }
        busy = true
        val h = host
        if (anchor != null && h != null && anchor.isAttached && h.isAttached) {
            runCatching {
                origin = h.localPositionOf(anchor, Offset(anchor.size.width / 2f, anchor.size.height / 2f))
                holeActive = true
            }
        }
        s.launch {
            try {
                snapshot = runCatching { l.toImageBitmap() }.getOrNull()
                apply()
                progress.snapTo(0f)
                // let the new style compose and draw a couple of frames under the frozen picture
                withFrameNanos { }; withFrameNanos { }
                if (snapshot != null) {
                    progress.animateTo(1f, tween(620, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
                }
            } finally {
                snapshot = null
                progress.snapTo(1f)
                holeActive = false
                busy = false
            }
        }
    }
}

/** Put on the root of the themed tree: records frames for [ThemeTransition] and draws the reveal. */
fun Modifier.themeTransitionHost(): Modifier = composed {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    remember(layer, scope) { ThemeTransition.attach(layer, scope); true }
    val circle = remember { Path() }
    this
        .onGloballyPositioned { ThemeTransition.host = it }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                ThemeTransition.origin = down.position
            }
        }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            val snap = ThemeTransition.snapshot ?: return@drawWithContent
            val p = ThemeTransition.progress.value
            if (p >= 1f) return@drawWithContent
            val o = ThemeTransition.origin.takeIf { it != Offset.Zero } ?: Offset(size.width / 2f, size.height * 0.3f)
            // radius reaching the farthest corner
            val far = max(
                max(hypot(o.x, o.y), hypot(size.width - o.x, o.y)),
                max(hypot(o.x, size.height - o.y), hypot(size.width - o.x, size.height - o.y)),
            )
            circle.reset()
            val hole = if (ThemeTransition.holeActive) 34.dp.toPx() else 0f
            circle.addOval(androidx.compose.ui.geometry.Rect(o, max(far * p, hole)))
            // the old frame stays outside the growing circle and fades out over the last part
            val alpha = if (p < 0.6f) 1f else (1f - (p - 0.6f) / 0.4f)
            clipPath(circle, clipOp = ClipOp.Difference) {
                drawImage(snap, alpha = alpha.coerceIn(0f, 1f))
            }
        }
}
