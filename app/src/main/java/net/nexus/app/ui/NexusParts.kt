package net.nexus.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import net.nexus.app.R
import net.nexus.app.data.AppIcon
import net.nexus.app.data.AppTheme
import net.nexus.app.data.DesignStyle
import net.nexus.app.data.Server
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Building blocks of the NEXUS style: plates with a lit top edge, rows that share one outline,
 * switch, slider, segmented control, server tiles, theme and icon pickers. Everything is painted in
 * the draw phase (no clip layers, no ripples), so long lists scroll without extra passes.
 */

private const val OUTER = 24f
private const val INNER = 7f

// ------------------------------------------------------------------------------------- plates

/** Paints one plate. [lit] 0..1 fades in the chosen look: the accent itself ([main]) or its container. */
private fun DrawScope.plate(path: Path, t: Md3Tones, tl: Float, tr: Float, br: Float, bl: Float, lit: Float, press: Float, main: Boolean) {
    val h = density * .5f
    path.rewind()
    path.addRoundRect(RoundRect(Rect(h, h, size.width - h, size.height - h), CornerRadius(tl), CornerRadius(tr), CornerRadius(br), CornerRadius(bl)))
    val l = lit.coerceIn(0f, 1f); val p = press.coerceIn(0f, 1f)
    val top = if (t.isLight) Color.White else lerp(t.surfaceContainerHigh, t.surfaceContainerHighest, p * .7f).copy(alpha = .92f)
    val low = if (t.isLight) lerp(Color.White, t.surfaceContainerHighest, p * .5f) else lerp(t.surfaceContainer, t.surfaceContainerHigh, p).copy(alpha = .94f)
    val onTop = if (!main) t.primaryContainer else if (t.isLight) t.primary else lerp(t.primary, Color.White, .3f)
    val onLow = if (main) t.primary else t.primaryContainer
    drawPath(path, Brush.verticalGradient(listOf(lerp(top, onTop, l), lerp(low, onLow, l))))
    val edge = if (t.isLight) t.outlineVariant.copy(alpha = 1 - l * .6f) else Color.White.copy(alpha = .13f)
    val edgeLow = if (t.isLight) edge else Color.White.copy(alpha = .065f)
    drawPath(path, Brush.verticalGradient(listOf(edge, edgeLow)), style = Stroke(density))
}

/** A plate of its own: card, button, tile. */
@Composable
internal fun Modifier.nexusCard(radius: Dp = OUTER.dp, lit: State<Float>? = null, press: State<Float>? = null, main: Boolean = false, litRadius: Dp = radius): Modifier {
    val t = NX.md3
    val path = remember { Path() }
    return this.tapShield().drawBehind {
        val l = lit?.value ?: 0f; val p = press?.value ?: 0f
        val r = min((radius.value + (litRadius.value - radius.value) * max(l, p)) * density, size.minDimension / 2)
        plate(path, t, r, r, r, r, l, p, main)
    }
}

internal class NexusGroupState {
    var coords: LayoutCoordinates? = null
    var height by mutableIntStateOf(0)

    /** The row chosen among radio rows: its pill belongs to the group and glides from row to row. */
    var chosen by mutableStateOf<Any?>(null)
    val top = Animatable(0f)
    val tall = Animatable(0f)
    suspend fun glide(y: Float, h: Float) {
        if (tall.value == 0f || MotionPrefs.reduced) { top.snapTo(y); tall.snapTo(h) }
        else kotlinx.coroutines.coroutineScope { launch { tall.animateTo(h, spring(1f, 420f)) }; top.animateTo(y, spring(.9f, 420f)) }
    }
}

private val LocalNexusGroup = compositionLocalOf<NexusGroupState?> { null }

/** One solid panel; the rows inside are parted by a thin line only. */
@Composable
internal fun NexusGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val state = remember { NexusGroupState() }
    val t = NX.md3
    val path = remember { Path() }
    CompositionLocalProvider(LocalNexusGroup provides state, LocalSegmentedList provides true) {
        Column(
            modifier.fillMaxWidth().onPlaced { state.coords = it; state.height = it.size.height }.tapShield()
                .drawBehind { val r = min(OUTER * density, size.height / 2); plate(path, t, r, r, r, r, 0f, 0f, main = false); if (state.chosen != null) pill(t, state.top.value, state.tall.value, 1f) },
            content = content,
        )
    }
}

/**
 * One row of a [NexusGroup]: a line above it (not above the first one), a soft light while pressed and a
 * violet pill when chosen. On its own it is a whole panel; [first] and [last] are for rows of a lazy
 * list, where each one draws its own part of the panel.
 */
@Composable
internal fun Modifier.nexusSegment(selected: Boolean = false, interaction: InteractionSource? = null, first: Boolean? = null, last: Boolean? = null, radio: Boolean = false): Modifier {
    val group = LocalNexusGroup.current
    val glides = radio && group != null
    val tall = remember { mutableIntStateOf(0) }
    val t = NX.md3
    val pressed = interaction?.let { val p by it.collectIsPressedAsState(); p } ?: false
    val press = animateFloatAsState(if (pressed) 1f else 0f, spring(1f, if (pressed) 1600f else 420f), label = "nxRowPress")
    val lit = animateFloatAsState(if (selected && !glides) 1f else 0f, spring(.8f, 480f), label = "nxRowOn")
    val top = remember { mutableIntStateOf(0) }
    if (glides && selected) {
        val me = remember { Any() }
        DisposableEffect(Unit) { group!!.chosen = me; onDispose { if (group.chosen === me) group.chosen = null } }
        LaunchedEffect(Unit) { snapshotFlow { top.intValue to tall.intValue }.filter { it.second > 0 }.collectLatest { (y, h) -> group!!.glide(y.toFloat(), h.toFloat()) } }
    }
    val path = remember { Path() }
    return this
        .onPlaced { c ->
            val g = group?.coords
            if (g != null && g.isAttached) { top.intValue = g.localPositionOf(c, Offset.Zero).y.roundToInt(); tall.intValue = c.size.height }
        }
        .tapShield()
        .drawBehind {
            val head = first ?: (group == null || top.intValue <= 1)
            if (group == null) {
                // the panel goes on past the row's edges and is cut there, so neighbours join without a seam
                val more = OUTER * 2 * density
                val up = if (first == false) more else 0f; val down = if (last == false) more else 0f
                clipRect { inset(0f, -up, 0f, -down) { val r = min(OUTER * density, size.height / 2); plate(path, t, r, r, r, r, 0f, 0f, main = false) } }
            }
            if (!head) {
                val x = 18 * density
                drawRect(if (t.isLight) t.outlineVariant.copy(alpha = .7f) else Color.White.copy(alpha = .075f), Offset(x, 0f), Size(size.width - 2 * x, density.coerceAtLeast(1f)))
            }
            val l = lit.value.coerceIn(0f, 1f); val p = press.value.coerceIn(0f, 1f)
            if (l > 0f || p > 0f) {
                val g = 5 * density
                val at = Offset(g, g); val z = Size(size.width - 2 * g, size.height - 2 * g); val r = CornerRadius(min((OUTER - 5) * density, z.height / 2))
                if (p > 0f) drawRoundRect((if (t.isLight) t.primary else Color.White).copy(alpha = .07f * p), at, z, r)
                if (l > 0f) pill(t, 0f, size.height, l)
            }
        }
}

/** The mark of a chosen row that takes [h] px from [y] down. */
private fun DrawScope.pill(t: Md3Tones, y: Float, h: Float, l: Float) {
    val g = 5 * density
    if (h <= 2 * g) return
    val at = Offset(g, y + g); val z = Size(size.width - 2 * g, h - 2 * g); val r = CornerRadius(min((OUTER - 5) * density, z.height / 2))
    drawRoundRect(t.primaryContainer.copy(alpha = l), at, z, r)
    if (!t.isLight) drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .16f * l), Color.Transparent), at.y, at.y + z.height), at, z, r, style = Stroke(density))
}

@Composable
internal fun rememberPress(src: InteractionSource): State<Float> {
    val pressed by src.collectIsPressedAsState()
    return animateFloatAsState(if (pressed) 1f else 0f, spring(.65f, if (pressed) 1600f else 380f), label = "nxPress")
}

// ------------------------------------------------------------------------------------- headers

/** Big page title of the main tabs. */
@Composable
internal fun NexusTitle(text: String, modifier: Modifier = Modifier) = Text(
    text, fontFamily = UnboundedFamily, fontSize = 29.sp, lineHeight = 33.sp, letterSpacing = (-.045).em, color = NX.md3.onSurface,
    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = modifier.fillMaxWidth().padding(start = 4.dp),
)

/** Back button and the title of an inner page: one line when it fits, two when it does not, never cut. */
@Composable
internal fun NexusHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        val src = remember { MutableInteractionSource() }
        Box(
            Modifier.size(46.dp).nexusCard(16.dp, press = rememberPress(src), litRadius = 23.dp).clickable(src, null, role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Icon(NexusIcons.ArrowLeft, stringResource(R.string.back), tint = NX.md3.onSurface, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(14.dp))
        BoxWithConstraints(Modifier.weight(1f)) {
            val measurer = rememberTextMeasurer()
            val base = LocalTextStyle.current.merge(TextStyle(fontFamily = UnboundedFamily, letterSpacing = (-.035).em))
            val max = constraints.maxWidth
            val size = remember(title, max) {
                listOf(20f, 19f, 18f, 17f).firstOrNull { measurer.measure(title, base.copy(fontSize = it.sp), maxLines = 1, softWrap = false).size.width <= max } ?: 19f
            }
            Text(title, style = base, fontSize = size.sp, lineHeight = (size * 1.18f).sp, color = NX.md3.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------------------------- controls

/** Switch: a solid capsule and one round knob that stretches under the finger; the capsule lights up when on. */
@Composable
internal fun NexusSwitch(checked: Boolean, interaction: InteractionSource, modifier: Modifier = Modifier) {
    val t = NX.md3
    val on = animateFloatAsState(if (checked) 1f else 0f, spring(.7f, 480f), label = "nxSwitch")
    val press = rememberPress(interaction)
    Canvas(modifier.size(54.dp, 32.dp)) {
        val k = on.value; val fill = k.coerceIn(0f, 1f); val r = CornerRadius(size.height / 2)
        drawRoundRect(lerp(if (t.isLight) t.outlineVariant else lerp(t.surfaceContainerHighest, Color.White, .1f), t.primary, fill), cornerRadius = r)
        val gap = 4 * density; val d = size.height - 2 * gap; val w = d + 5 * density * press.value
        val x = gap + (size.width - 2 * gap - w) * k
        drawRoundRect(lerp(if (t.isLight) Color.White else t.onSurfaceVariant, t.onPrimary, fill), Offset(x, gap), Size(w, d), CornerRadius(d / 2))
    }
}

/** Mark of a chosen row: a filled disc with a tick; an empty ring for the others. */
@Composable
internal fun NexusChoice(selected: Boolean) {
    val t = NX.md3
    val on = animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "nxChoice")
    val tick = remember { Path() }
    Canvas(Modifier.size(24.dp)) {
        val k = on.value.coerceIn(0f, 1f); val c = Offset(size.width / 2, size.height / 2); val r = 11 * density
        if (k < 1f) drawCircle(t.onSurfaceVariant.copy(alpha = .38f * (1 - k)), r - density * .75f, c, style = Stroke(1.5f * density))
        if (k > 0f) {
            // fades in at nearly full size: no tiny ticks in two rows at once
            drawCircle(t.onPrimaryContainer, r * (.86f + .14f * k), c, alpha = k)
            val s = density * 4.8f
            tick.rewind(); tick.moveTo(c.x - s, c.y + s * .05f); tick.lineTo(c.x - s * .25f, c.y + s * .72f); tick.lineTo(c.x + s, c.y - s * .66f)
            drawPath(tick, t.primaryContainer, alpha = k, style = Stroke(density * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Switch that stands alone: the NEXUS one in its style, the stock one elsewhere. */
@Composable
internal fun NxSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    if (!NX.nexus) { androidx.compose.material3.Switch(checked = checked, onCheckedChange = onCheckedChange, colors = nxSwitchColors(NX.iconBtn)); return }
    val src = remember { MutableInteractionSource() }
    NexusSwitch(checked, src, Modifier.toggleable(checked, src, null, role = Role.Switch, onValueChange = onCheckedChange).padding(vertical = 8.dp).height(32.dp))
}

/** Slider with whole steps: a solid track with a bright bar in the NEXUS style, the stock one elsewhere. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun NxSlider(value: Float, onValueChange: (Float) -> Unit, valueRange: ClosedFloatingPointRange<Float>, steps: Int = 0) {
    if (!NX.nexus) {
        androidx.compose.material3.Slider(
            value = value, onValueChange = onValueChange, valueRange = valueRange, steps = steps,
            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = NX.accent, activeTrackColor = NX.accent, inactiveTrackColor = NX.iconBtn),
        )
        return
    }
    val t = NX.md3
    androidx.compose.material3.Slider(
        value = value, onValueChange = onValueChange, valueRange = valueRange, steps = steps,
        thumb = { Box(Modifier.size(8.dp, 32.dp).clip(CircleShape).background(t.onSurface)) },
        track = { s ->
            Canvas(Modifier.fillMaxWidth().height(14.dp)) {
                val f = ((s.value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
                val cr = CornerRadius(size.height / 2); val gap = 9 * density; val x = size.width * f
                if (x - gap > size.height / 2) drawRoundRect(t.primary, size = Size(x - gap, size.height), cornerRadius = cr)
                if (x + gap < size.width - size.height / 2) drawRoundRect(t.surfaceContainerHighest, Offset(x + gap, 0f), Size(size.width - x - gap, size.height), cr)
            }
        },
    )
}

/** Segmented control: a dark track and one violet pill that glides to the choice. */
@Composable
internal fun <T> NexusSeg(
    options: List<T>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, height: Dp = 52.dp,
    enabled: (T) -> Boolean = { true }, role: Role = Role.RadioButton, content: @Composable RowScope.(T, Boolean) -> Unit,
) {
    val t = NX.md3
    val at = animateFloatAsState(options.indexOf(selected).coerceAtLeast(0).toFloat(), spring(.78f, 420f), label = "nxSeg")
    Row(
        modifier.fillMaxWidth().height(height).tapShield().drawBehind {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(if (t.isLight) t.surfaceContainerHighest.copy(alpha = .55f) else t.surfaceContainerLow.copy(alpha = .88f), cornerRadius = r)
            drawRoundRect(if (t.isLight) t.outlineVariant else Color.White.copy(alpha = .08f), Offset(density / 2, density / 2), Size(size.width - density, size.height - density), r, style = Stroke(density))
            val p = 4 * density; val w = (size.width - 2 * p) / options.size
            val o = Offset(p + w * at.value, p); val s = Size(w, size.height - 2 * p)
            drawRoundRect(t.primaryContainer, o, s, CornerRadius(s.height / 2))
            if (!t.isLight) drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .16f), Color.Transparent)), o, s, CornerRadius(s.height / 2), style = Stroke(density))
        }.padding(4.dp),
    ) {
        options.forEach { o ->
            val sel = o == selected; val on = enabled(o)
            val ink by animateColorAsState(if (sel) t.onPrimaryContainer else t.onSurfaceVariant, tween(200), label = "nxSegInk")
            Row(
                Modifier.weight(1f).fillMaxHeight()
                    .selectable(sel, remember { MutableInteractionSource() }, null, enabled = on, role = role) { onSelect(o) },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) { CompositionLocalProvider(LocalContentColor provides if (on) ink else ink.copy(alpha = .4f)) { content(o, sel) } }
        }
    }
}

/** Quiet pill button for secondary actions. */
@Composable
internal fun NexusPill(text: String, icon: ImageVector?, modifier: Modifier = Modifier, ink: Color = NX.md3.onSurface, enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val press = rememberPress(src)
    val t = NX.md3
    Row(
        modifier.height(50.dp).tapShield()
            .graphicsLayer { val s = 1 - .035f * press.value; scaleX = s; scaleY = s }
            .drawBehind { drawRoundRect(t.surfaceContainerHighest.copy(alpha = if (enabled) 1f else .5f), cornerRadius = CornerRadius(size.height / 2)) }
            .clickable(src, null, enabled = enabled && !busy, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (enabled) ink else ink.copy(alpha = .55f)
        if (busy) NxSpinner(20.dp, c)
        else {
            if (icon != null) { Icon(icon, null, tint = c, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
            Text(text, color = c, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------------------------- servers

@Composable
internal fun NexusAutoCard(modifier: Modifier, selected: Boolean, best: Server?, onClick: () -> Unit) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    val lit = animateFloatAsState(if (selected) 1f else 0f, spring(.75f, 420f), label = "nxAuto")
    val ink by animateColorAsState(if (selected) t.onPrimary else t.onSurface, tween(250), label = "nxAutoInk")
    val soft by animateColorAsState(if (selected) t.onPrimary.copy(alpha = .72f) else t.onSurfaceVariant, tween(250), label = "nxAutoSoft")
    Row(
        modifier.height(66.dp).nexusCard(OUTER.dp, lit, rememberPress(src), main = true, litRadius = 33.dp)
            .selectable(selected, src, null, role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(if (selected) t.onPrimary.copy(alpha = .13f) else t.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) { Icon(NexusIcons.Auto, null, tint = if (selected) t.onPrimary else t.primary, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.globe_auto_select), color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(best?.let { cleanServerName(it.name) } ?: stringResource(R.string.nexus_auto), color = soft, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun NexusPingAll(busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val label = stringResource(R.string.globe_ping_test)
    val spin = if (busy) rememberInfiniteTransition(label = "nxPingAll").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "nxPingAllA") else null
    Box(
        Modifier.size(66.dp).nexusCard(OUTER.dp, press = rememberPress(src), litRadius = 33.dp).clickable(src, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(NexusIcons.RefreshCw, null, tint = NX.md3.primary, modifier = Modifier.size(25.dp).graphicsLayer { rotationZ = spin?.value ?: 0f }) }
}

@Composable
internal fun NexusCategories(selected: ServerCategory, onSelect: (ServerCategory) -> Unit) =
    NexusSeg(ServerCategory.entries, selected, onSelect, role = Role.Tab) { tab, _ ->
        Icon(
            when (tab) { ServerCategory.ALL -> NexusIcons.Globe; ServerCategory.AI -> NexusIcons.Sparkles; ServerCategory.GAMES -> NexusIcons.Gamepad2 },
            null, tint = LocalContentColor.current, modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(stringResource(tab.titleRes), color = LocalContentColor.current, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }

private val Lte = Regex("""\s*LTE\s*#?\s*(\d+)\s*$""", RegexOption.IGNORE_CASE)

/** Server tile: flag and signal on top, the name at the bottom; the chosen one is filled with the accent. */
@Composable
internal fun NexusServerTile(server: Server, selected: Boolean, pinging: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    val press = rememberPress(src)
    val lit = animateFloatAsState(if (selected) 1f else 0f, spring(.72f, 380f), label = "nxTile")
    val ink by animateColorAsState(if (selected) t.onPrimary else t.onSurface, tween(250), label = "nxTileInk")
    val soft by animateColorAsState(if (selected) t.onPrimary else t.onSurfaceVariant, tween(250), label = "nxTileSoft")
    val full = remember(server.name) { cleanServerName(server.name) }
    val lte = remember(full) { Lte.find(full) }
    val name = lte?.let { full.substring(0, it.range.first).trim() }?.ifEmpty { null } ?: full
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 350
    Column(
        modifier.fillMaxWidth().height(if (narrow && lte != null) 102.dp else 92.dp)
            .graphicsLayer { val s = 1 - .03f * press.value; scaleX = s; scaleY = s }
            .nexusCard(21.dp, lit, main = true, litRadius = 30.dp)
            .selectable(selected, src, null, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).hairline(11f)) { CountryFlag(countryCodeFor(server.name), 34.dp) }
            Spacer(Modifier.weight(1f))
            NexusPing(server.pingMs, pinging, soft, selected)
        }
        val lteLabel: @Composable () -> Unit = {
            if (lte != null) Text("LTE ${lte.groupValues[1]}", color = soft.copy(alpha = .75f), fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
        val nameText: @Composable (Modifier) -> Unit = { m ->
            Text(name, color = ink, fontSize = 16.sp, lineHeight = 19.sp, letterSpacing = (-.02).em, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = m)
        }
        if (narrow) Column { lteLabel(); nameText(Modifier) }
        else Row(verticalAlignment = Alignment.CenterVertically) { nameText(Modifier.weight(1f, fill = false)); if (lte != null) Spacer(Modifier.width(7.dp)); lteLabel() }
    }
}

/** Ping and three signal bars in the usual colours (green, yellow, red); the bars run while measuring. */
@Composable
internal fun NexusPing(ms: Int, measuring: Boolean, ink: Color, onAccent: Boolean) {
    val run = if (measuring) rememberInfiniteTransition(label = "nxBars").animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "nxBarsA") else null
    // a new result is counted up to (or from the old one), the bars and their colour follow the number
    val count = remember { androidx.compose.animation.core.Animatable(ms.coerceAtLeast(0).toFloat()) }
    LaunchedEffect(ms) {
        if (ms <= 0 || MotionPrefs.reduced) count.snapTo(ms.coerceAtLeast(0).toFloat())
        else count.animateTo(ms.toFloat(), tween(750, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val shown = count.value.toInt().coerceAtLeast(if (ms > 0) 1 else 0)
    val bars = when { ms < 0 -> 0; shown < 250 -> 3; shown < 500 -> 2; else -> 1 }
    val color by animateColorAsState(if (onAccent || ms < 0) ink else when (bars) { 3 -> NX.green; 2 -> NX.yellow; else -> NX.red }, tween(300), label = "nxPingColor")
    val dim by animateFloatAsState(if (measuring) .5f else 1f, tween(300), label = "nxPingDim")
    val lit = (0..2).map { i -> animateFloatAsState(if (i < bars) 1f else .25f, tween(260, delayMillis = i * 90), label = "nxPingBar") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            when { ms == -1 -> "—"; ms < 0 -> "n/a"; else -> "$shown ${stringResource(R.string.unit_ms)}" },
            color = ink.copy(alpha = ink.alpha * dim), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
        Spacer(Modifier.width(7.dp))
        Canvas(Modifier.size(15.5.dp, 13.dp)) {
            for (i in 0..2) {
                val h = size.height * (.38f + .31f * i)
                // measuring: a soft wave goes over the bars
                val on = run?.let { val c = .5f + .5f * kotlin.math.cos((it.value - i * .2f) * 6.2832f); .25f + .75f * c * c } ?: lit[i].value
                drawRoundRect((if (run != null) ink else color).copy(alpha = on), Offset(i * 6 * density, size.height - h), Size(3.5f * density, h), CornerRadius(2 * density))
            }
        }
    }
}

// ------------------------------------------------------------------------------------- themes, styles, icons

/** Colour themes: the home screen in small in the colours of each one, the name under it. */
@Composable
internal fun NexusThemeGrid(themes: List<AppTheme>, selected: AppTheme, palette: @Composable (AppTheme) -> NexusColorPalette, onPick: (AppTheme) -> Unit) {
    val cols = if (LocalWideLayout.current) 8 else 4
    Column(Modifier.fillMaxWidth().nexusSegment().padding(horizontal = 8.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        themes.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                row.forEach { theme -> NexusThemeTile(theme, palette(theme), theme == selected, Modifier.weight(1f)) { onPick(theme) } }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun NexusThemeTile(theme: AppTheme, palette: NexusColorPalette, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = NX.md3
    val light = t.isLight
    val black = t.surface == Color.Black
    // the very colours the app will get, not the raw palette
    val look = remember(palette.accent, palette.bg, light) { md3TonesFor(if (light) lightVariant(palette) else palette).nexus() }
    // themes with something of their own (petals, snow, ash, the wallpaper's colours) carry its sign on the button
    val mark = when (theme) { AppTheme.SAKURA -> NexusIcons.Flower2; AppTheme.WINTER -> NexusIcons.Snowflake; AppTheme.ASH -> NexusIcons.Flame; AppTheme.RAIN -> NexusIcons.Rain; AppTheme.METEOR -> NexusIcons.Meteor; AppTheme.PRISM -> NexusIcons.Prism; AppTheme.MAPLE -> NexusIcons.Leaf; AppTheme.MEADOW -> NexusIcons.Seed; AppTheme.HOME_SCREEN -> NexusIcons.Wallpaper; else -> NexusIcons.Power }
    val sign = androidx.compose.ui.graphics.vector.rememberVectorPainter(mark)
    PickCell(selected, modifier, onClick, pad = 5.dp) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.3f).clip(RoundedCornerShape(14.dp))) { miniHome(look, palette.accent, black, sign, theme == AppTheme.PRISM) }
        // "Home Screen" is wider than its picture: it may use the margins of the cell too
        val long = theme.title.length > 8; val slim = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 350
        Text(theme.title, Modifier.padding(top = 6.dp).wrapContentWidth(unbounded = true), color = if (selected) t.onSurface else t.onSurfaceVariant, fontSize = if (!long) 11.5.sp else if (slim) 9.5.sp else 11.sp, lineHeight = 15.sp, letterSpacing = (-.02).em, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/** The heart of the home screen in small: the wave, the ring and the drop in the theme's colours. */
private fun DrawScope.miniHome(look: Md3Tones, hue: Color, black: Boolean, sign: androidx.compose.ui.graphics.painter.Painter, prism: Boolean) {
    fun ink(turn: Float) = if (prism) Color.hsv(turn * 360f, if (look.isLight) .7f else .5f, if (look.isLight) .75f else 1f) else look.primary
    val w = size.width; val h = size.height; val light = look.isLight
    drawRect(if (black) Color.Black else look.surface)
    val c = Offset(w / 2, h * .5f); val r = h * .255f
    drawRect(Brush.radialGradient(listOf(hue.copy(alpha = if (light) .32f else .42f), Color.Transparent), c, w * .6f))
    val wave = Path()
    for (i in 0 until 7) {
        val v = i / 6f
        wave.rewind()
        for (s in 0..18) {
            val x = s / 18f; val k = x * 6.2f + 1f
            val y = h * (.8f - .34f * x * x * x - .18f * v) + h * (.08f * kotlin.math.sin(k + v * 2.6f) * (1.2f - v) + .055f * kotlin.math.cos(k * .6f - v * 4f))
            if (s == 0) wave.moveTo(0f, y) else wave.lineTo(x * w, y)
        }
        drawPath(wave, ink(v * .85f).copy(alpha = .1f + .3f * kotlin.math.sin(v * 3.14f)), style = Stroke(density * .7f))
    }
    for (i in 0..3) rotate(i * 20f - 30f, c) {
        val a = r * 1.52f; val b = r * (1.32f + .05f * i)
        drawOval(ink(i * .22f).copy(alpha = .5f), Offset(c.x - a, c.y - b), Size(a * 2, b * 2), style = Stroke(density * .7f))
    }
    drawCircle(Brush.verticalGradient(listOf(lerp(hue, Color.White, .3f), hue), c.y - r, c.y + r), r, c)
    if (light) drawCircle(Color.Black.copy(alpha = .12f), r, c, style = Stroke(density))
    val z = r * 1.08f
    translate(c.x - z / 2, c.y - z / 2) { with(sign) { draw(Size(z, z), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(if (hue.luminance() > .45f) Color.Black.copy(alpha = .75f) else Color.White)) } }
    drawRoundRect((if (light) Color.Black else Color.White).copy(alpha = .1f), Offset(density / 2, density / 2), Size(w - density, h - density), CornerRadius(14 * density), style = Stroke(density))
}

/** Thin edge over a picture, so white flags and icons do not melt into a white plate (nor black ones into a dark one). */
@Composable
private fun Modifier.hairline(radius: Float): Modifier {
    val c = if (NX.md3.isLight) Color.Black.copy(alpha = .13f) else Color.White.copy(alpha = .14f)
    return drawWithContent { drawContent(); drawRoundRect(c, cornerRadius = CornerRadius(radius * density), style = Stroke(2 * density)) }
}

/** Names under the samples: a little smaller on the narrowest phones instead of cut. */
@Composable
private fun pickText(size: Float) = (if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 350) 11f else size).sp

/** Cell of a picker: a lighter plate and an accent hairline mark the choice. */
@Composable
private fun PickCell(selected: Boolean, modifier: Modifier, onClick: () -> Unit, pad: Dp = 6.dp, content: @Composable ColumnScope.(State<Float>) -> Unit) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    val press = rememberPress(src)
    val k = animateFloatAsState(if (selected) 1f else 0f, spring(.6f, 420f), label = "nxPick")
    Column(
        modifier
            .graphicsLayer { val s = 1 - .045f * press.value; scaleX = s; scaleY = s }
            .drawBehind {
                val a = k.value.coerceIn(0f, 1f)
                if (a <= 0f) return@drawBehind
                drawRoundRect(t.surfaceContainerHighest.copy(alpha = a), cornerRadius = CornerRadius(20 * density))
                val w = 1.5f * density
                drawRoundRect(t.primary.copy(alpha = a), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(20 * density - w / 2), style = Stroke(w))
            }
            .selectable(selected, src, null, role = Role.RadioButton, onClick = onClick)
            .padding(start = pad, end = pad, top = pad, bottom = pad + 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content(k) }
}

/** Launcher icons, three in a row. */
@Composable
internal fun NexusIconGrid(icons: List<AppIcon>, selected: AppIcon, onPick: (AppIcon) -> Unit) {
    val t = NX.md3
    val cols = if (LocalWideLayout.current) 9 else 3
    Column(Modifier.fillMaxWidth().nexusCard().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        icons.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { icon ->
                    val on = icon == selected
                    PickCell(on, Modifier.weight(1f), { onPick(icon) }) {
                        Spacer(Modifier.height(5.dp))
                        Image(painterResource(AppIconManager.avatarRes(icon)), icon.title, Modifier.size(58.dp).clip(RoundedCornerShape(17.dp)).hairline(17f), contentScale = ContentScale.Crop)
                        Text(icon.title, Modifier.padding(top = 9.dp), color = if (on) t.onSurface else t.onSurfaceVariant, fontSize = pickText(12.5f), lineHeight = 16.sp, letterSpacing = (-.015).em, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Design styles, all four in one row: each shows its button, background and bar. */
@Composable
internal fun NexusStyleGrid(selected: DesignStyle, onSelect: (DesignStyle) -> Unit) {
    val t = NX.md3
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            DesignStyle.entries.forEach { style ->
                val on = style == selected
                PickCell(on, Modifier.weight(1f, fill = false).widthIn(max = 104.dp), { onSelect(style) }, pad = 5.dp) {
                    DesignStylePreview(style, Modifier.fillMaxWidth().aspectRatio(.72f))
                    Text(
                        stringResource(style.titleRes), Modifier.padding(top = 6.dp), color = if (on) t.onSurface else t.onSurfaceVariant, fontSize = pickText(12f), lineHeight = 14.sp,
                        letterSpacing = (-.015).em, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2, minLines = 2,
                    )
                }
            }
        }
        Text(stringResource(selected.subtitleRes), fontSize = 13.sp, lineHeight = 17.sp, color = t.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

// ------------------------------------------------------------------------------------- settings rows

/** Icon of a row: the line one in the NEXUS style, the stock one elsewhere. */
@Composable
internal fun nxIcon(stock: ImageVector, line: ImageVector): ImageVector = if (NX.nexus) line else stock

@Composable
private fun RowTexts(title: String, subtitle: String?, ink: Color, soft: Color, modifier: Modifier) = Column(modifier) {
    Text(title, color = ink, fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = (-.01).em, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (!subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(3.dp))
        Text(subtitle, color = soft, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun NexusLinkRow(icon: ImageVector, title: String, subtitle: String?, selected: Boolean = false, onClick: () -> Unit) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    val ink = if (selected) t.onPrimaryContainer else t.onSurface
    val soft = if (selected) t.onPrimaryContainer.copy(alpha = .75f) else t.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().nexusSegment(selected, src).clickable(src, null, role = Role.Button, onClick = onClick)
            .heightIn(min = 66.dp).padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) ink else t.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        RowTexts(title, subtitle, ink, soft, Modifier.weight(1f))
        Icon(NexusIcons.Next, null, tint = soft.copy(alpha = .8f), modifier = Modifier.padding(start = 8.dp).size(19.dp))
    }
}

@Composable
internal fun NexusRadioRow(selected: Boolean, label: String, onClick: () -> Unit) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().nexusSegment(selected, src, radio = true).selectable(selected, src, null, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 58.dp).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexusChoice(selected)
        Spacer(Modifier.width(16.dp))
        Text(
            label, color = animateColorAsState(if (selected) t.onPrimaryContainer else t.onSurface, tween(220), label = "nxRadioInk").value, fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = (-.01).em,
            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun NexusSwitchRow(title: String, subtitle: String?, checked: Boolean, src: MutableInteractionSource, switchModifier: Modifier, onChange: (Boolean) -> Unit) {
    val t = NX.md3
    Row(
        Modifier.fillMaxWidth().nexusSegment(interaction = src).toggleable(checked, src, null, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 66.dp).padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowTexts(title, subtitle, t.onSurface, t.onSurfaceVariant, Modifier.weight(1f).padding(end = 14.dp))
        NexusSwitch(checked, src, switchModifier)
    }
}

/** Search field on a plate. */
@Composable
internal fun NexusSearch(value: String, hint: String, onChange: (String) -> Unit) {
    val t = NX.md3
    androidx.compose.foundation.text.BasicTextField(
        value, onChange, singleLine = true, cursorBrush = androidx.compose.ui.graphics.SolidColor(t.primary),
        textStyle = LocalTextStyle.current.merge(TextStyle(color = t.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)),
        modifier = Modifier.fillMaxWidth(),
    ) { field ->
        Row(Modifier.fillMaxWidth().height(54.dp).nexusCard(27.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(NexusIcons.Search, null, tint = t.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) Text(hint, color = t.onSurfaceVariant, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                field()
            }
        }
    }
}

/** One app of the split-tunnelling list. */
@Composable
internal fun NexusAppRow(icon: androidx.compose.ui.graphics.ImageBitmap?, label: String, pkg: String, checked: Boolean, first: Boolean, last: Boolean, onToggle: () -> Unit) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().nexusSegment(interaction = src, first = first, last = last).toggleable(checked, src, null, role = Role.Checkbox) { onToggle() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Image(icon, null, Modifier.size(42.dp))
        else Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(t.surfaceContainerHighest))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(label, color = t.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pkg, color = t.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val k = animateFloatAsState(if (checked) 1f else 0f, spring(.6f, 600f), label = "nxCheck")
        Box(Modifier.size(24.dp).drawBehind {
            val f = k.value.coerceIn(0f, 1f); val w = 2 * density
            drawRoundRect(t.primary.copy(alpha = f), cornerRadius = CornerRadius(8 * density))
            drawRoundRect(t.outline.copy(alpha = .7f * (1 - f)), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(7 * density), style = Stroke(w))
        }, contentAlignment = Alignment.Center) {
            if (checked) Icon(NexusIcons.Check, null, tint = t.onPrimary, modifier = Modifier.size(16.dp))
        }
    }
}
