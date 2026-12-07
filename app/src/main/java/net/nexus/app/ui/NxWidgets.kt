package net.nexus.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import net.nexus.app.data.DesignStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Single-choice group, drawn per design style:
 *  - Material 3 Expressive: a connected button group. Inner corners are tight, outer ones round;
 *    the chosen button morphs into a full pill and widens a little, a pressed one squishes wider
 *    (bouncy spring), tonal colours from the M3 scheme.
 *  - Liquid Glass: one glass capsule with a lit drop behind the choice; on a change the drop's
 *    leading edge runs ahead and the trailing edge catches up, so it flows to the new option.
 *  - Fluent: separate rounded chips.
 */
@Composable
fun <T> NxChoiceGroup(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    enabled: (T) -> Boolean = { true },
    content: @Composable RowScope.(option: T, selected: Boolean) -> Unit,
) {
    when (NX.style) {
        DesignStyle.MATERIAL3 -> Row(modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            options.forEachIndexed { i, o ->
                val sel = o == selected
                val on = enabled(o)
                val src = remember { MutableInteractionSource() }
                val pressed by src.collectIsPressedAsState()
                val bounce = spring<Dp>(dampingRatio = 0.55f, stiffness = 650f)
                val full = height / 2
                val inner = 8.dp
                val ts by animateDpAsState(if (sel || pressed || i == 0) full else inner, bounce, label = "cgTs")
                val te by animateDpAsState(if (sel || pressed || i == options.lastIndex) full else inner, bounce, label = "cgTe")
                val w by animateFloatAsState(
                    when { pressed -> 1.22f; sel -> 1.12f; else -> 1f },
                    spring(dampingRatio = 0.55f, stiffness = 650f), label = "cgW",
                )
                val bg by animateColorAsState(
                    when { sel -> NX.md3.primary; else -> NX.md3.surfaceContainerHighest },
                    spring(stiffness = 700f), label = "cgBg",
                )
                val fg by animateColorAsState(if (sel) NX.md3.onPrimary else NX.md3.onSurfaceVariant, label = "cgFg")
                val shape = RoundedCornerShape(topStart = ts, bottomStart = ts, topEnd = te, bottomEnd = te)
                Row(
                    Modifier
                        .weight(w)
                        .height(height)
                        .clip(shape)
                        .background(if (on) bg else bg.copy(alpha = 0.38f))
                        .selectable(
                            selected = sel, enabled = on, role = Role.RadioButton,
                            interactionSource = src, indication = androidx.compose.material3.ripple(),
                            onClick = { onSelect(o) },
                        )
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(LocalContentColor provides if (on) fg else fg.copy(alpha = 0.5f)) { content(o, sel) }
                }
            }
        }

        DesignStyle.LIQUID_GLASS -> {
            val light = NX.isLightTheme
            val cap = RoundedCornerShape(percent = 50)
            val bounds = remember { mutableStateMapOf<Int, Rect>() }
            val left = remember { Animatable(Float.NaN) }
            val right = remember { Animatable(Float.NaN) }
            val idx = options.indexOf(selected)
            val target = bounds[idx]
            LaunchedEffect(target) {
                val r = target ?: return@LaunchedEffect
                if (left.value.isNaN()) { left.snapTo(r.left); right.snapTo(r.right); return@LaunchedEffect }
                val toRight = r.left > left.value
                val lead = spring<Float>(dampingRatio = 0.7f, stiffness = 520f)
                val trail = spring<Float>(dampingRatio = 0.6f, stiffness = 160f)
                coroutineScope {
                    launch { left.animateTo(r.left, if (toRight) trail else lead) }
                    launch { right.animateTo(r.right, if (toRight) lead else trail) }
                }
            }
            val accent = NX.accent
            Row(
                modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(cap)
                    .background(Glass.fill(light, 1))
                    .nxBorder(cap, 0.8.dp)
                    .drawBehind {
                        if (left.value.isNaN()) return@drawBehind
                        val pad = 4.dp.toPx()
                        val tl = Offset(left.value, pad)
                        val sz = Size((right.value - left.value).coerceAtLeast(1f), size.height - 2 * pad)
                        val cr = CornerRadius(sz.height / 2f)
                        drawRoundRect(accent.copy(alpha = if (light) 0.30f else 0.38f), tl, sz, cr)
                        drawRoundRect(Glass.fill(light, 3), tl, sz, cr)
                        drawRoundRect(
                            Brush.radialGradient(
                                listOf(Color.White.copy(alpha = if (light) 0.5f else 0.22f), Color.Transparent),
                                center = Offset(tl.x + sz.width * 0.3f, tl.y + sz.height * 0.2f), radius = sz.width * 0.6f,
                            ), tl, sz, cr,
                        )
                        drawRoundRect(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = if (light) 0.95f else 0.55f), Color.White.copy(alpha = 0.08f)),
                                startY = tl.y, endY = tl.y + sz.height,
                            ), tl, sz, cr, style = Stroke(1.dp.toPx()),
                        )
                    }
                    .padding(4.dp),
            ) {
                options.forEachIndexed { i, o ->
                    val sel = o == selected
                    val on = enabled(o)
                    Row(
                        Modifier
                            .weight(1f)
                            .height(height)
                            .onGloballyPositioned { bounds[i] = it.boundsInParent() }
                            .clip(cap)
                            .liquidJelly(0.6f)
                            .selectable(
                                selected = sel, enabled = on, role = Role.RadioButton,
                                interactionSource = remember { MutableInteractionSource() }, indication = null,
                                onClick = { onSelect(o) },
                            )
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides if (!on) NX.muted.copy(alpha = 0.5f) else if (sel) NX.text else NX.muted2) { content(o, sel) }
                    }
                }
            }
        }

        DesignStyle.FLUENT -> Row(modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { o ->
                val sel = o == selected
                val on = enabled(o)
                val shape = RoundedCornerShape(10.dp)
                Row(
                    Modifier
                        .weight(1f)
                        .height(height)
                        .clip(shape)
                        .background(if (sel) NX.accent else NX.chip.copy(alpha = if (on) 1f else 0.4f))
                        .border(1.dp, if (sel) NX.accent else NX.cardBorder, shape)
                        .selectable(
                            selected = sel, enabled = on, role = Role.RadioButton,
                            interactionSource = remember { MutableInteractionSource() }, indication = null,
                            onClick = { onSelect(o) },
                        )
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(LocalContentColor provides if (sel) NX.onAccent else if (on) NX.text else NX.muted) { content(o, sel) }
                }
            }
        }
    }
}

/** Colour slider in the current design style: M3 wavy track, glass drop, Fluent plain bar. */
@Composable
fun NxColorSlider(value: Float, range: ClosedFloatingPointRange<Float>, track: Brush, onChange: (Float) -> Unit) {
    when (NX.style) {
        DesignStyle.MATERIAL3 -> WaveSlider(value, range, track, onChange)
        DesignStyle.LIQUID_GLASS -> DropSlider(value, range, track, onChange)
        DesignStyle.FLUENT -> Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(10.dp)
                    .clip(RoundedCornerShape(percent = 50)).background(track)
            )
            androidx.compose.material3.Slider(
                value = value, onValueChange = onChange, valueRange = range,
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = Color.White, activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent,
                ),
            )
        }
    }
}

/** Shared pointer handling: tap or drag anywhere on the track sets the value. */
private fun Modifier.sliderInput(
    range: ClosedFloatingPointRange<Float>,
    pad: Dp,
    onChange: () -> (Float) -> Unit,
    onDrag: (Boolean) -> Unit,
    onVelocity: (Float) -> Unit = {},
): Modifier = pointerInput(range) {
    fun valueAt(x: Float): Float {
        val p = pad.toPx()
        val f = ((x - p) / (size.width - 2 * p).coerceAtLeast(1f)).coerceIn(0f, 1f)
        return range.start + f * (range.endInclusive - range.start)
    }
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onDrag(true)
        onChange()(valueAt(down.position.x))
        val vt = VelocityTracker()
        vt.addPosition(down.uptimeMillis, down.position)
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) break
            ch.consume()
            vt.addPosition(ch.uptimeMillis, ch.position)
            onVelocity(vt.calculateVelocity().x)
            onChange()(valueAt(ch.position.x))
        }
        onVelocity(0f)
        onDrag(false)
    }
}

/**
 * Material 3 Expressive slider: thick rounded track, a gap around a tall bar handle. While you
 * drag, the active part turns into a travelling wave (like Android's squiggly progress) and the
 * handle narrows; let go and it springs back to a straight track.
 */
@Composable
private fun WaveSlider(value: Float, range: ClosedFloatingPointRange<Float>, track: Brush, onChange: (Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    var dragging by remember { mutableStateOf(false) }
    val amp by animateFloatAsState(if (dragging) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 260f), label = "waveAmp")
    val handleW by animateDpAsState(if (dragging) 2.dp else 4.dp, spring(dampingRatio = 0.6f, stiffness = 600f), label = "handleW")
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(dragging) {
        if (!dragging) return@LaunchedEffect
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            if (last != 0L) phase.floatValue = (phase.floatValue + (now - last) / 1e9f * 2.4f) % 1000f
            last = now
        }
    }
    val handle = NX.md3.onSurface
    val path = remember { Path() }
    val f = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .sliderInput(range, 10.dp, { change }, { dragging = it }),
    ) {
        val pad = 10.dp.toPx()
        val cy = size.height / 2f
        val x = pad + f * (size.width - 2 * pad)
        val gap = 6.dp.toPx()
        val thick = 16.dp.toPx()
        // inactive part: straight and thick
        val inStart = x + gap + thick / 2f
        if (inStart < size.width - pad - thick / 2f) {
            drawLine(track, Offset(inStart, cy), Offset(size.width - pad - thick / 2f, cy), thick, StrokeCap.Round)
        }
        // active part: thick at rest, a thinner travelling wave while dragged
        val sw = thick + (7.dp.toPx() - thick) * amp
        val aEnd = x - gap - sw / 2f
        val aStart = pad + sw / 2f
        if (aEnd > aStart) {
            if (amp < 0.02f) {
                drawLine(track, Offset(aStart, cy), Offset(aEnd, cy), sw, StrokeCap.Round)
            } else {
                path.reset()
                val a = 4.5.dp.toPx() * amp
                val k = 2f * PI.toFloat() / 28.dp.toPx()
                val ph = phase.floatValue * 2f * PI.toFloat()
                var px = aStart
                path.moveTo(px, cy + a * sin(px * k - ph))
                val step = 2.dp.toPx()
                while (px < aEnd) {
                    px = (px + step).coerceAtMost(aEnd)
                    // the wave fades out near both ends so the track meets the handle cleanly
                    val edge = ((px - aStart) / (12.dp.toPx())).coerceIn(0f, 1f) * ((aEnd - px) / 12.dp.toPx()).coerceIn(0f, 1f)
                    path.lineTo(px, cy + a * edge * sin(px * k - ph))
                }
                drawPath(path, track, style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
        // handle: tall rounded bar with a faint outline so it reads on light colours too
        val hw = handleW.toPx()
        val hh = 40.dp.toPx()
        drawRoundRect(Color.Black.copy(alpha = 0.28f), Offset(x - hw / 2f - 1.dp.toPx(), cy - hh / 2f - 1.dp.toPx()),
            Size(hw + 2.dp.toPx(), hh + 2.dp.toPx()), CornerRadius(hw))
        drawRoundRect(handle, Offset(x - hw / 2f, cy - hh / 2f), Size(hw, hh), CornerRadius(hw / 2f))
    }
}

/**
 * Liquid Glass slider: a glass tube holding the colour, and a liquid drop for a thumb. The drop is
 * a lens: inside it the colour underneath is magnified and smeared, so it reads as liquid glass
 * sitting on the gradient. Dragged, it swells and stretches along the motion; let go, it settles
 * with a soft wobble.
 */
@Composable
private fun DropSlider(value: Float, range: ClosedFloatingPointRange<Float>, track: Brush, onChange: (Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    val light = NX.isLightTheme
    var dragging by remember { mutableStateOf(false) }
    val swell by animateFloatAsState(if (dragging) 1.18f else 1f, spring(dampingRatio = 0.45f, stiffness = 300f), label = "dropSwell")
    val stretch = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val f = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    val drop = remember { Path() }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .sliderInput(
                range, 18.dp, { change }, { dragging = it },
                onVelocity = { v ->
                    val t = (v / 2600f).coerceIn(-1f, 1f) * 0.42f
                    scope.launch { stretch.animateTo(t, if (t == 0f) spring(dampingRatio = 0.35f, stiffness = 260f) else tween(60)) }
                },
            ),
    ) {
        val pad = 18.dp.toPx()
        val cy = size.height / 2f
        val x = pad + f * (size.width - 2 * pad)
        // the tube
        val th = 14.dp.toPx()
        val tl = Offset(pad - th / 2f, cy - th / 2f)
        val ts = Size(size.width - 2 * pad + th, th)
        val cr = CornerRadius(th / 2f)
        drawRoundRect(track, tl, ts, cr, alpha = 0.92f)
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.18f)), startY = tl.y, endY = tl.y + th),
            tl, ts, cr,
        )
        drawRoundRect(Color.White.copy(alpha = if (light) 0.8f else 0.35f), tl, ts, cr, style = Stroke(0.8.dp.toPx()))

        // the drop: stretched along the motion, slightly flattened to keep its volume
        val s = stretch.value
        val r = 15.dp.toPx() * swell
        val rx = r * (1f + abs(s))
        val ry = r / sqrt(1f + abs(s))
        val lean = s * r * 0.35f // the tail lags behind the motion
        drop.reset()
        drop.addOval(Rect(x - rx - lean, cy - ry, x + rx - lean, cy + ry))
        drawOval(Color.Black.copy(alpha = if (light) 0.12f else 0.32f), Offset(x - rx - lean, cy - ry + 2.5.dp.toPx()), Size(rx * 2, ry * 2))
        clipPath(drop) {
            // lens: the colour under the drop, magnified sideways (so it blurs out) and taller
            scale(scaleX = 2.6f, scaleY = 1f, pivot = Offset(x, cy)) {
                drawRect(track, Offset(tl.x, cy - ry * 1.3f), Size(ts.width, ry * 2.6f))
            }
            drawRect(Color.White.copy(alpha = if (light) 0.18f else 0.08f), Offset(x - rx * 2, cy - ry), Size(rx * 4, ry * 2))
            // inner depth: darker towards the bottom edge, a caustic glow at the bottom
            drawOval(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f)), startY = cy, endY = cy + ry),
                Offset(x - rx - lean, cy - ry), Size(rx * 2, ry * 2),
            )
            drawOval(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent), center = Offset(x - lean, cy + ry * 0.7f), radius = rx * 0.7f),
                Offset(x - rx - lean, cy - ry), Size(rx * 2, ry * 2),
            )
            // specular highlight, top-left
            drawOval(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.75f), Color.Transparent), center = Offset(x - lean - rx * 0.35f, cy - ry * 0.5f), radius = r * 0.55f),
                Offset(x - rx - lean, cy - ry), Size(rx * 2, ry * 2),
            )
        }
        drawOval(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.55f)), startY = cy - ry, endY = cy + ry),
            Offset(x - rx - lean, cy - ry), Size(rx * 2, ry * 2), style = Stroke(1.3.dp.toPx()),
        )
    }
}
