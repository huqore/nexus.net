package net.nexus.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.setValue

import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.addOutline

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.launch
import net.nexus.app.data.DesignStyle
import kotlin.math.abs

/**
 * Jelly glass (Liquid Glass style only): a barely-there, soft response, like iOS glass.
 *  - finger down: the object swells very slightly;
 *  - finger moves: it leans a touch towards the motion (tiny stretch, tiny follow), always easing
 *    towards the finger on a soft spring instead of jumping with it;
 *  - finger up: it eases back with a calm, almost invisible wobble.
 * Touches are only observed, never consumed: clicks, scrolling and drags keep working. If a parent
 * scrolls (or a child drags), the jelly lets go instead of travelling with the list.
 *
 * @param amount 1 = buttons and cards, smaller for big surfaces (the tab bar).
 */
fun Modifier.liquidJelly(amount: Float = 1f, lens: androidx.compose.ui.graphics.Shape? = null): Modifier = composed {
    if (NX.style != DesignStyle.LIQUID_GLASS) return@composed this
    val scope = rememberCoroutineScope()
    val sx = remember { Animatable(1f) }
    val sy = remember { Animatable(1f) }
    val tx = remember { Animatable(0f) }
    val ty = remember { Animatable(0f) }
    // Soft, slow springs: retargeting a running spring keeps its velocity, so following the finger is smooth
    // Pull it and it flows with the finger (rubber band), let go and it settles like liquid. Calm on
    // purpose (owner: the first version was too sharp and twitchy): soft springs, a dead zone, small travel.
    val follow = remember { spring<Float>(dampingRatio = 0.92f, stiffness = 190f) }
    val settle = remember { spring<Float>(dampingRatio = 0.6f, stiffness = 140f) }
    // Held, the element lights up like clear glass under a finger (Apple: interactive glass glows
    // from the touch point): a soft specular spot where the finger is and a brighter rim. No blur,
    // no sampled copy of the screen (that read as a matte smudge with a ghost circle).
    val glow = remember { Animatable(0f) }
    val touch = remember { floatArrayOf(0.5f, 0.3f) }
    fun ease(a: Animatable<Float, *>, target: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>) {
        scope.launch { a.animateTo(target, spec) }
    }

    this
        .pointerInput(amount) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                val swell = 1f + 0.02f * amount
                touch[0] = down.position.x / w; touch[1] = down.position.y / h
                if (lens != null) scope.launch { glow.animateTo(1f, androidx.compose.animation.core.tween(120)) }
                ease(sx, swell, follow)
                ease(sy, swell, follow)
                var moved = 0f
                while (true) {
                    // Final pass: we see whether a scroll/drag consumed the move
                    val ev = awaitPointerEvent(PointerEventPass.Final)
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    moved += abs(ch.positionChange().x) + abs(ch.positionChange().y)
                    if (ch.isConsumed && moved > 2f) break // someone else is scrolling: let go
                    touch[0] = ch.position.x / w; touch[1] = ch.position.y / h
                    val raw = ch.position - down.position
                    // dead zone: small finger wobble does nothing
                    val dz = 8.dp.toPx()
                    val d = androidx.compose.ui.geometry.Offset(
                        kotlin.math.sign(raw.x) * (abs(raw.x) - dz).coerceAtLeast(0f),
                        kotlin.math.sign(raw.y) * (abs(raw.y) - dz).coerceAtLeast(0f),
                    )
                    // rubber band: follows freely at first, resists the further you pull
                    val rx = kotlin.math.tanh(d.x / (w * 1.2f))
                    val ry = kotlin.math.tanh(d.y / (h * 1.2f))
                    val stretchX = abs(rx) * 0.05f * amount
                    val stretchY = abs(ry) * 0.05f * amount
                    ease(sx, swell + stretchX - stretchY * 0.45f, follow)
                    ease(sy, swell + stretchY - stretchX * 0.45f, follow)
                    ease(tx, rx * minOf(w * 0.08f, 32.dp.toPx()) * amount, follow)
                    ease(ty, ry * minOf(h * 0.08f, 22.dp.toPx()) * amount, follow)
                }
                if (lens != null) scope.launch { glow.animateTo(0f, androidx.compose.animation.core.tween(420)) }
                ease(sx, 1f, settle)
                ease(sy, 1f, settle)
                ease(tx, 0f, settle)
                ease(ty, 0f, settle)
            }
        }
        .then(
            if (lens != null) Modifier.drawWithContent {
                drawContent()
                val g = glow.value
                if (g <= 0.01f) return@drawWithContent
                val outline = lens.createOutline(size, layoutDirection, this)
                val path = androidx.compose.ui.graphics.Path().apply { addOutline(outline) }
                val light = NX.isLightTheme
                clipPath(path) {
                    val c = androidx.compose.ui.geometry.Offset(touch[0] * size.width, touch[1] * size.height)
                    drawCircle(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            listOf(
                                androidx.compose.ui.graphics.Color.White.copy(alpha = (if (light) 0.45f else 0.20f) * g),
                                androidx.compose.ui.graphics.Color.Transparent,
                            ),
                            center = c, radius = size.maxDimension * 0.75f,
                        ),
                        radius = size.maxDimension, center = c,
                    )
                }
                drawPath(
                    path,
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f * g),
                            androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f * g),
                        ),
                    ),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()),
                )
            } else Modifier
        )
        .graphicsLayer {
            scaleX = sx.value
            scaleY = sy.value
            translationX = tx.value
            translationY = ty.value
        }

}
