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

/**
 * Shared pointer handling. Only the thumb can be grabbed: a touch anywhere else on the track is left
 * to the list, so scrolling past a slider never changes a colour by accident. The grab keeps the
 * finger's offset from the thumb (no jump), and once the finger slides well off the slider vertically
 * the thumb stops and the gesture is released.
 */
private fun Modifier.sliderInput(
    range: ClosedFloatingPointRange<Float>,
    pad: Dp,
    fraction: () -> Float,
    onChange: () -> (Float) -> Unit,
    onDrag: (Boolean) -> Unit,
    onVelocity: (Float) -> Unit = {},
): Modifier = pointerInput(range) {
    fun width() = (size.width - 2 * pad.toPx()).coerceAtLeast(1f)
    fun thumbX() = pad.toPx() + fraction() * width()
    fun valueAt(x: Float): Float {
        val f = ((x - pad.toPx()) / width()).coerceIn(0f, 1f)
        return range.start + f * (range.endInclusive - range.start)
    }
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val grab = 26.dp.toPx()
        if (abs(down.position.x - thumbX()) > grab) return@awaitEachGesture // not on the thumb
        down.consume()
        val offset = down.position.x - thumbX()
        onDrag(true)
        val vt = VelocityTracker()
        vt.addPosition(down.uptimeMillis, down.position)
        val leave = size.height / 2f + 36.dp.toPx()
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) break
            // finger slid off the slider: freeze the thumb where it is and let go
            if (abs(ch.position.y - size.height / 2f) > leave) break
            ch.consume()
            vt.addPosition(ch.uptimeMillis, ch.position)
            onVelocity(vt.calculateVelocity().x)
            onChange()(valueAt(ch.position.x - offset))
        }
        onVelocity(0f)
        onDrag(false)
    }
}

/**
 * Material 3 (Expressive) slider, per the M3 spec: 16 dp rounded track split by a 4 dp x 44 dp bar
 * handle with a 6 dp gap on each side, inner track corners 2 dp, a 4 dp stop dot at the end; the
 * handle narrows to 2 dp while pressed. Here both track parts carry the colour gradient.
 */
@Composable
private fun WaveSlider(value: Float, range: ClosedFloatingPointRange<Float>, track: Brush, onChange: (Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    var dragging by remember { mutableStateOf(false) }
    val handleW by animateDpAsState(if (dragging) 2.dp else 4.dp, spring(dampingRatio = 0.7f, stiffness = 900f), label = "handleW")
    val handle = NX.md3.primary
    val stop = NX.md3.onSurface
    val seg = remember { Path() }
    val f = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    val frac by rememberUpdatedState(f)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .sliderInput(range, 8.dp, { frac }, { change }, { dragging = it }),
    ) {
        val pad = 8.dp.toPx()
        val cy = size.height / 2f
        val x = pad + f * (size.width - 2 * pad)
        val gap = 6.dp.toPx()
        val thick = 16.dp.toPx()
        val outer = CornerRadius(thick / 2f)
        val inner = CornerRadius(2.dp.toPx())
        fun segment(l: Float, r: Float, leftOuter: Boolean) {
            if (r - l < 1f) return
            seg.reset()
            seg.addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    Rect(l, cy - thick / 2f, r, cy + thick / 2f),
                    topLeft = if (leftOuter) outer else inner, bottomLeft = if (leftOuter) outer else inner,
                    topRight = if (leftOuter) inner else outer, bottomRight = if (leftOuter) inner else outer,
                )
            )
            // the gradient spans the whole track, not each piece
            clipPath(seg) { drawRect(track, Offset(pad, cy - thick / 2f), Size(size.width - 2 * pad, thick)) }
        }
        segment(pad - 0f, x - gap - 2.dp.toPx() / 2f, leftOuter = true)
        segment(x + gap + 2.dp.toPx() / 2f, size.width - pad, leftOuter = false)
        // stop indicator at the end of the track
        if (size.width - pad - x > gap + 12.dp.toPx()) {
            drawCircle(stop.copy(alpha = 0.85f), 2.dp.toPx(), Offset(size.width - pad - thick / 2f, cy))
        }
        // handle: the bar, with a hairline so it reads on any colour
        val hw = handleW.toPx()
        val hh = 44.dp.toPx()
        drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(x - hw / 2f - 1.dp.toPx(), cy - hh / 2f), Size(hw + 2.dp.toPx(), hh), CornerRadius(hw))
        drawRoundRect(handle, Offset(x - hw / 2f, cy - hh / 2f), Size(hw, hh), CornerRadius(hw / 2f))
    }
}

/**
 * Liquid Glass slider, after Apple's sliders: a slim capsule track and a white capsule knob with a
 * soft shadow. Pressed, the knob turns into clear liquid glass: it grows, magnifies the colour under
 * it and stretches with the motion, then settles back into a solid knob. Compact (36 dp).
 */
@Composable
private fun DropSlider(value: Float, range: ClosedFloatingPointRange<Float>, track: Brush, onChange: (Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    val light = NX.isLightTheme
    var dragging by remember { mutableStateOf(false) }
    // 0 = solid white knob, 1 = clear glass lens
    val glass by animateFloatAsState(if (dragging) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 420f), label = "knobGlass")
    val stretch = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val f = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    val frac by rememberUpdatedState(f)
    val knob = remember { Path() }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .sliderInput(
                range, 20.dp, { frac }, { change }, { dragging = it },
                onVelocity = { v ->
                    val t = (v / 3000f).coerceIn(-1f, 1f) * 0.3f
                    scope.launch { stretch.animateTo(t, if (t == 0f) spring(dampingRatio = 0.4f, stiffness = 300f) else tween(60)) }
                },
            ),
    ) {
        val pad = 20.dp.toPx()
        val cy = size.height / 2f
        val x = pad + f * (size.width - 2 * pad)
        // track: slim capsule
        val th = 8.dp.toPx()
        val tl = Offset(pad - th / 2f, cy - th / 2f)
        val ts = Size(size.width - 2 * pad + th, th)
        val cr = CornerRadius(th / 2f)
        drawRoundRect(track, tl, ts, cr)
        drawRoundRect(Color.White.copy(alpha = if (light) 0.7f else 0.25f), tl, ts, cr, style = Stroke(0.7.dp.toPx()))

        // knob: 38 x 24 capsule at rest, grows ~1.3x as glass
        val grow = 1f + 0.3f * glass
        val s = stretch.value * glass
        val w = 19.dp.toPx() * grow * (1f + abs(s))
        val h = 12.dp.toPx() * grow / sqrt(1f + abs(s))
        val r = Rect(x - w, cy - h, x + w, cy + h)
        knob.reset()
        knob.addRoundRect(androidx.compose.ui.geometry.RoundRect(r, CornerRadius(h)))
        // shadow under the solid knob
        drawRoundRect(Color.Black.copy(alpha = 0.22f * (1f - glass) + 0.1f), Offset(r.left, r.top + 2.dp.toPx()), r.size, CornerRadius(h))
        clipPath(knob) {
            // lens: the colour underneath, magnified
            scale(scaleX = 1.8f, scaleY = 1.8f, pivot = Offset(x, cy)) {
                drawRoundRect(track, tl, ts, cr)
            }
            drawRect(Color.White.copy(alpha = if (light) 0.16f else 0.08f), r.topLeft, r.size)
            drawRect(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), center = Offset(x - w * 0.4f, cy - h * 0.5f), radius = h * 1.4f),
                r.topLeft, r.size,
            )
            // solid white knob over the lens, fading out as it turns to glass
            drawRect(Color.White.copy(alpha = 1f - glass), r.topLeft, r.size)
        }
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.2f), Color.White.copy(alpha = 0.6f)), startY = r.top, endY = r.bottom),
            r.topLeft, r.size, CornerRadius(h), style = Stroke(1.2.dp.toPx()), alpha = glass,
        )
    }
}
