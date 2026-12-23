package net.nexus.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import net.nexus.app.data.DesignStyle
import net.nexus.app.data.Server
import kotlin.math.roundToInt

/** A server that was held down, and where the finger was (root px). */
data class HoldTarget(val server: Server, val at: Offset)

/**
 * Hold a server for 0.5 s (owner): the element gives way a little under the finger (a slow shrink), springs
 * back when the time is up and reports the finger position; the release that follows is eaten so
 * the normal tap (select) does not fire. Moving the finger (scrolling) cancels.
 */
fun Modifier.holdToMenu(onHold: (Offset) -> Unit): Modifier = composed {
    val scope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // the gesture lives across recompositions: always call the latest callback (fresh server, settings)
    val latest = androidx.compose.runtime.rememberUpdatedState(onHold)
    this
        .onGloballyPositioned { coords = it }
        .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val slop = viewConfiguration.touchSlop
                // after a short beat the element starts giving way, so the hold is felt
                val give = scope.launch {
                    kotlinx.coroutines.delay(120)
                    scale.animateTo(0.965f, tween(380))
                }
                val ended = withTimeoutOrNull(500) {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                        if (!c.pressed) return@withTimeoutOrNull true
                        if ((c.position - down.position).getDistance() > slop || c.isConsumed) return@withTimeoutOrNull true
                    }
                    @Suppress("UNREACHABLE_CODE") true
                }
                give.cancel()
                if (ended == null) {
                    // held long enough: a small springy pop, then the menu
                    scope.launch { scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 520f)) }
                    val at = coords?.positionInRoot()?.plus(down.position) ?: down.position
                    latest.value(at)
                    // eat the rest of this touch so the tap (select) doesn't fire on release
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        ev.changes.forEach { it.consume() }
                        if (ev.changes.none { it.pressed }) break
                    }
                } else {
                    scope.launch { scale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 600f)) }
                }
            }
        }
}

private fun t(ru: String, en: String) = AppLang.t(ru, en)

/**
 * The menu that grows out of a drop under the finger, next to it (never on top of it), without
 * dimming or blurring the screen. Liquid Glass: a frosted drop that flows open. Material 3: an
 * Expressive connected button group that springs out of the finger. Fluent: a Windows 11 context
 * menu. Tapping anywhere else closes it.
 */
@Composable
fun ServerHoldMenu(target: HoldTarget?, onPick: (Server) -> Unit, onPing: (Server) -> Unit, onDismiss: () -> Unit) {
    var shown by remember { mutableStateOf<HoldTarget?>(null) }
    val p = remember { Animatable(0f) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val style = NX.style
    LaunchedEffect(target) {
        if (target != null) {
            shown = target
            p.snapTo(0f)
            p.animateTo(1f, if (style == DesignStyle.FLUENT) tween(200) else spring(dampingRatio = 0.62f, stiffness = 300f))
        } else if (shown != null) {
            p.animateTo(0f, tween(150))
            shown = null
        }
    }
    val cur = shown ?: return
    // Back closes the menu instead of leaving the screen
    androidx.activity.compose.BackHandler(enabled = target != null) { onDismiss() }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        // tap catcher: nothing is dimmed, a tap anywhere just closes the menu
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss))
        val d = LocalDensity.current
        val (w, h) = when (style) {
            DesignStyle.MATERIAL3, DesignStyle.NEXUS -> if (NX.nexus) 264.dp to 60.dp else 272.dp to 64.dp
            DesignStyle.FLUENT -> 236.dp to 96.dp
            DesignStyle.LIQUID_GLASS -> 240.dp to 104.dp
        }
        val fx = with(d) { (cur.at.x - origin.x).toDp() }
        val fy = with(d) { (cur.at.y - origin.y).toDp() }
        // beside the finger: below it, or above it when there is no room (the tab bar is at the bottom)
        val x = (fx - w / 2).coerceIn(12.dp, (maxWidth - w - 12.dp).coerceAtLeast(12.dp))
        val below = fy + 26.dp + h < maxHeight - 120.dp
        val y = if (below) fy + 26.dp else fy - h - 26.dp
        val k = p.value
        val pick = { onPick(cur.server); onDismiss() }
        val ping = { onPing(cur.server); onDismiss() }
        when (style) {
            DesignStyle.LIQUID_GLASS -> GlassDropMenu(k, fx, fy, x, y, w, h, pick, ping)
            DesignStyle.MATERIAL3, DesignStyle.NEXUS ->
                if (NX.nexus) NexusHoldMenu(k, fx, x, y, w, h, below, pick, ping) else M3HoldMenu(k, fx, fy, x, y, w, h, below, pick, ping)
            DesignStyle.FLUENT -> FluentHoldMenu(k, x, y, w, h, below, pick, ping)
        }
    }
}

/** Liquid Glass: a 14 dp drop at the finger flows into the menu (size, corners and place spring together). */
@Composable
private fun GlassDropMenu(k: Float, fx: Dp, fy: Dp, x: Dp, y: Dp, w: Dp, h: Dp, pick: () -> Unit, ping: () -> Unit) {
    val dot = 14.dp
    val kk = k.coerceAtLeast(0f)
    val cw = lerp(dot, w, kk); val ch = lerp(dot, h, kk)
    val cx = lerp(fx - dot / 2, x, kk); val cy = lerp(fy - dot / 2, y, kk)
    val r = lerp(dot / 2, 26.dp, kk.coerceAtMost(1f))
    val shape = RoundedCornerShape(r)
    val light = NX.isLightTheme
    Box(
        Modifier
            .offset { IntOffset(cx.roundToPx(), cy.roundToPx()) }
            .size(cw.coerceAtLeast(1.dp), ch.coerceAtLeast(1.dp))
            .shadow(24.dp, shape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.4f))
            .clip(shape)
            .background(if (light) Color.White.copy(alpha = 0.94f) else Ios.fill.copy(alpha = 0.96f))
            .drawWithContent {
                drawContent()
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = if (light) 0.9f else 0.35f), Color.White.copy(alpha = 0.06f))),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r.toPx()), style = Stroke(1.dp.toPx()),
                )
            },
    ) {
        Column(Modifier.width(w).graphicsLayer { alpha = ((k - 0.45f) / 0.4f).coerceIn(0f, 1f) }) {
            GlassMenuItem(t("Выбрать сервер", "Select server"), Icons.Filled.Check, pick)
            Box(Modifier.fillMaxWidth().padding(start = 18.dp).height(0.6.dp).background(Ios.separator))
            GlassMenuItem(t("Пинг только этого", "Ping only this one"), Icons.Filled.Refresh, ping)
        }
    }
}

@Composable
private fun GlassMenuItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().height(52.dp).iosPressHighlight(src).clickable(src, null, onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 16.sp, color = Ios.label, modifier = Modifier.weight(1f), maxLines = 1)
        Icon(icon, null, tint = Ios.label, modifier = Modifier.size(20.dp))
    }
}

/** NEXUS: one dark capsule like the dock, two actions in it; the touched one gets the violet pill. */
@Composable
internal fun NexusHoldMenu(k: Float, fx: Dp, x: Dp, y: Dp, w: Dp, h: Dp, below: Boolean, pick: () -> Unit, ping: () -> Unit) {
    val kk = k.coerceAtLeast(0f)
    val shape = RoundedCornerShape(h / 2)
    val px = ((fx - x) / w).coerceIn(0f, 1f)
    var chosen by remember { mutableStateOf(-1) }
    val scope = rememberCoroutineScope()
    fun choose(i: Int, action: () -> Unit) {
        if (chosen != -1) return
        chosen = i
        scope.launch { kotlinx.coroutines.delay(200); action() }
    }
    Row(
        Modifier
            .offset { IntOffset(x.roundToPx(), y.roundToPx()) }
            .size(w, h)
            .graphicsLayer {
                scaleX = .3f + .7f * kk; scaleY = .3f + .7f * kk
                alpha = kk.coerceAtMost(1f)
                transformOrigin = TransformOrigin(px, if (below) 0f else 1f)
            }
            .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = .5f), spotColor = Color.Black.copy(alpha = .5f))
            .nexusPanel(shape)
            .padding(5.dp),
    ) {
        NexusHoldItem(Modifier.weight(1f), t("Выбрать", "Select"), NexusIcons.Check, chosen == 0) { choose(0, pick) }
        NexusHoldItem(Modifier.weight(1f), t("Пинг", "Ping"), NexusIcons.Ping, chosen == 1) { choose(1, ping) }
    }
}

@Composable
private fun NexusHoldItem(modifier: Modifier, label: String, icon: ImageVector, chosen: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val md = NX.md3
    val lit by androidx.compose.animation.core.animateFloatAsState(if (pressed || chosen) 1f else 0f, tween(140), label = "nxHold")
    val ink = androidx.compose.ui.graphics.lerp(md.onSurface, md.onPrimary, lit)
    Row(
        modifier.fillMaxSize().clip(RoundedCornerShape(50)).background(md.primary.copy(alpha = lit)).clickable(src, null, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = androidx.compose.ui.graphics.lerp(md.primary, md.onPrimary, lit), modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/**
 * Material 3 Expressive: a connected button group (filled "Select" + tonal "Ping") that springs out
 * of the finger. The container grows from a dot with a bouncy spring, the buttons pop in after it.
 */
@Composable
private fun M3HoldMenu(k: Float, fx: Dp, fy: Dp, x: Dp, y: Dp, w: Dp, h: Dp, below: Boolean, pick: () -> Unit, ping: () -> Unit) {
    val md = NX.md3
    val kk = k.coerceAtLeast(0f)
    val shape = RoundedCornerShape(h / 2)
    // pivot at the finger, so the group visibly comes out of it
    val px = ((fx - x) / w).coerceIn(0f, 1f)
    Box(
        Modifier
            .offset { IntOffset(x.roundToPx(), y.roundToPx()) }
            .size(w, h)
            .graphicsLayer {
                scaleX = 0.2f + 0.8f * kk; scaleY = 0.2f + 0.8f * kk
                alpha = kk.coerceAtMost(1f)
                transformOrigin = TransformOrigin(px, if (below) 0f else 1f)
            }
            .shadow(8.dp, shape)
            .clip(shape)
            .background(md.surfaceContainerHigh)
            .padding(6.dp),
    ) {
        val inner = ((k - 0.35f) / 0.5f).coerceIn(0f, 1.2f)
        // both buttons look the same (nothing is pre-chosen); the one you tap lights up in primary,
        // then the group closes
        var chosen by remember { mutableStateOf(-1) }
        val scope = rememberCoroutineScope()
        fun choose(i: Int, action: () -> Unit) {
            if (chosen != -1) return
            chosen = i
            scope.launch { kotlinx.coroutines.delay(200); action() }
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            M3MenuButton(Modifier.weight(1f), t("Выбрать", "Select"), Icons.Filled.Check, chosen == 0, inner, first = true) { choose(0, pick) }
            M3MenuButton(Modifier.weight(1f), t("Пинг", "Ping"), Icons.Filled.Refresh, chosen == 1, inner, first = false) { choose(1, ping) }
        }
    }
}

@Composable
private fun M3MenuButton(modifier: Modifier, label: String, icon: ImageVector, chosen: Boolean, k: Float, first: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val md = NX.md3
    val lit = pressed || chosen
    val bg by androidx.compose.animation.animateColorAsState(if (lit) md.primary else md.secondaryContainer, tween(140), label = "m3HoldBg")
    val fg by androidx.compose.animation.animateColorAsState(if (lit) md.onPrimary else md.onSecondaryContainer, tween(140), label = "m3HoldFg")
    val inner by androidx.compose.animation.core.animateDpAsState(if (lit) 26.dp else 8.dp, spring(dampingRatio = 0.5f, stiffness = 700f), label = "m3HoldBtn")
    val outer = 26.dp
    val shape = if (first) RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = inner, bottomEnd = inner)
    else RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = outer, bottomEnd = outer)
    Row(
        modifier
            .fillMaxSize()
            .graphicsLayer { val s = 0.7f + 0.3f * k.coerceAtMost(1f); scaleX = s; scaleY = s; alpha = k.coerceIn(0f, 1f) }
            .clip(shape)
            .background(bg)
            .clickable(src, androidx.compose.material3.ripple(), onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Fluent: a Windows 11 context menu: 8 dp card, elevation stroke, slides 8 dp out of the finger's side. */
@Composable
private fun FluentHoldMenu(k: Float, x: Dp, y: Dp, w: Dp, h: Dp, below: Boolean, pick: () -> Unit, ping: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier
            .offset { IntOffset(x.roundToPx(), (y + (if (below) (-8).dp else 8.dp) * (1f - k)).roundToPx()) }
            .size(w, h)
            .graphicsLayer { alpha = k; val s = 0.96f + 0.04f * k; scaleX = s; scaleY = s }
            .shadow(16.dp, shape)
            .clip(shape)
            .background(NX.card)
            .border(1.dp, Fluent.stroke, shape)
            .padding(4.dp),
    ) {
        FluentMenuItem(t("Выбрать сервер", "Select server"), Icons.Filled.Check, pick)
        FluentMenuItem(t("Пинг только этого", "Ping only this one"), Icons.Filled.Refresh, ping)
    }
}

@Composable
private fun FluentMenuItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = NX.accentLight, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = NX.text, fontSize = 14.sp, maxLines = 1)
    }
}
