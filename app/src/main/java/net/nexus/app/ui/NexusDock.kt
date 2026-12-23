package net.nexus.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import net.nexus.app.R
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Dock of the NEXUS style: separate keys in one capsule. The active key is wider and filled with the
 * accent (the colour spreads from the touch), a finger can slide along the keys. [rail] = the same
 * capsule standing at the left edge of a wide window.
 */
@Composable
internal fun NexusDock(
    tabs: List<Tab>, selected: Tab, onSelect: (Tab) -> Unit, onSlideTick: () -> Unit,
    compact: Boolean, rail: Boolean = false, modifier: Modifier = Modifier,
) {
    val t = NX.md3
    var over by remember { mutableStateOf<Tab?>(null) }
    val shown = over ?: if (selected in tabs) selected else tabs.first()
    val list by rememberUpdatedState(tabs)
    val current by rememberUpdatedState(selected)
    val pick by rememberUpdatedState(onSelect)
    val tick by rememberUpdatedState(onSlideTick)
    val shape = RoundedCornerShape(36.dp)
    val slide = Modifier.pointerInput(rail) {
        // The keys are ordinary buttons; once the finger travels, the capsule takes the gesture over
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var sliding = false
            fun at(p: Offset): Tab {
                val f = if (rail) p.y / size.height else p.x / size.width
                return list[(f * list.size).toInt().coerceIn(0, list.size - 1)]
            }
            while (true) {
                val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                val d = ch.position - down.position
                if (!sliding && abs(if (rail) d.y else d.x) > 12.dp.toPx()) sliding = true
                if (!ch.pressed) {
                    if (sliding) { ch.consume(); val k = at(ch.position); if (k != current) pick(k) }
                    break
                }
                if (sliding) { ch.consume(); val k = at(ch.position); if (k != over) { if (over != null) tick(); over = k } }
            }
            over = null
        }
    }
    val capsule = modifier
        .dockBounds()
        .shadow(18.dp, shape, ambientColor = Color.Black.copy(alpha = if (t.isLight) .14f else .55f), spotColor = Color.Black.copy(alpha = if (t.isLight) .2f else .55f))
        .clip(shape)
        .background(if (t.isLight) Color.White else t.surfaceContainerLow)
        .border(1.dp, t.primary.copy(alpha = if (t.isLight) .18f else .22f), shape)
        .selectableGroup()
        .then(slide)
        .padding(7.dp)
    val big by animateFloatAsState(if (compact) 0f else 1f, spring(.8f, 320f), label = "nxDockSize")
    if (rail) Column(capsule.width((58 + 18 * big).dp), Arrangement.spacedBy(6.dp)) {
        for (tab in tabs) {
            val on = tab == shown
            val h by animateFloatAsState(if (on) (if (compact) 84f else 104f) else (if (compact) 56f else 68f), spring(.86f, 300f), label = "nxKeyH")
            Key(tab, on, compact, true, Modifier.fillMaxWidth().height(h.dp)) { onSelect(tab) }
        }
    } else Row(capsule.height((50 + 8 * big).dp).then(if (compact) Modifier else Modifier.widthIn(max = 420.dp).fillMaxWidth()), Arrangement.spacedBy(6.dp)) {
        for (tab in tabs) {
            val on = tab == shown
            val grow by animateFloatAsState(if (on) 1.95f else 1f, spring(.86f, 300f), label = "nxKeyW")
            val w by animateFloatAsState(if (on) 88f else 56f, spring(.86f, 300f), label = "nxKeyWc")
            Key(tab, on, compact, false, if (compact) Modifier.width(w.dp).height(50.dp) else Modifier.weight(grow.coerceAtLeast(.5f)).height((50 + 8 * big).dp)) { onSelect(tab) }
        }
    }
}

@Composable
private fun Key(tab: Tab, on: Boolean, compact: Boolean, rail: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .95f else 1f, spring(.5f, 600f), label = "nxKeyPress")
    val ink by animateColorAsState(if (on) t.onPrimary else t.onSurfaceVariant, tween(200), label = "nxKeyInk")
    val words by animateFloatAsState(if (on && !compact) 1f else 0f, tween(if (on) 380 else 260, easing = CubicBezierEasing(.22f, 1f, .36f, 1f)), label = "nxKeyWords")
    // accent spreading over the key: from the finger, or from the middle when the tab changed by itself
    val light = remember { floatArrayOf(-1f, -1f) }
    val flood = remember { Animatable(if (on) 1f else 0f) }
    val fade = remember { Animatable(if (on) 1f else 0f) }
    LaunchedEffect(on) {
        if (on) { fade.snapTo(1f); if (flood.value < 1f) { flood.snapTo(0f); flood.animateTo(1f, tween(600, easing = CubicBezierEasing(.22f, 1f, .36f, 1f))) } }
        else { fade.animateTo(0f, tween(220)); flood.snapTo(0f); light[0] = -1f }
    }
    val shape = RoundedCornerShape(29.dp)
    val label = stringResource(when (tab) { Tab.CONNECT -> R.string.tab_connect; Tab.SERVERS -> R.string.tab_servers; Tab.SETTINGS -> R.string.tab_settings })
    val accent = t.primary
    Box(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (t.isLight) Modifier.clip(shape).background(accent.copy(alpha = .11f)) else Modifier.nexusPanel(shape, 0f))
            .pointerInput(Unit) {
                awaitEachGesture { val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial); light[0] = d.position.x; light[1] = d.position.y }
            }
            .drawBehind {
                if (fade.value <= 0f) return@drawBehind
                val o = if (light[0] < 0f) Offset(size.width / 2, size.height / 2) else Offset(light[0].coerceIn(0f, size.width), light[1].coerceIn(0f, size.height))
                drawCircle(accent, hypot(size.width, size.height) * 1.05f * flood.value, o, alpha = fade.value)
            }
            .selectable(selected = on, interactionSource = src, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val icon = when (tab) { Tab.CONNECT -> NexusIcons.Home; Tab.SERVERS -> NexusIcons.Servers; Tab.SETTINGS -> NexusIcons.Settings }
        val word: @Composable () -> Unit = {
            if (words > 0f) Text(
                label, color = ink, fontSize = if (rail) 12.5.sp else 15.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.02).em, maxLines = 1, softWrap = false,
                modifier = Modifier.graphicsLayer { alpha = ((words - .25f) / .75f).coerceIn(0f, 1f) }.layout { m, c ->
                    val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
                    val gap = (if (rail) 7.dp else 9.dp).roundToPx()
                    if (rail) layout(p.width, ((p.height + gap) * words).toInt()) { p.place(0, gap) }
                    else layout(((p.width + gap) * words).toInt(), p.height) { p.place(gap, 0) }
                },
            )
        }
        if (rail) Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) { Icon(icon, null, tint = ink); word() }
        else Row(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterVertically) { Icon(icon, null, tint = ink); word() }
    }
}
