package net.nexus.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.nexus.app.R
import net.nexus.app.data.DesignStyle
import net.nexus.app.data.Server

/*
 * Servers tab for Material 3 and Liquid Glass (agreed on the HTML prototype): a wide Auto card with
 * a square ping button, a connected button group for the categories, and a 2-column grid. In M3
 * the grid is a segmented group like the home screen cards (4 dp apart, big outer corners, small
 * inner ones); in Liquid Glass the tiles are separate glass capsules 8 dp apart.
 *
 * Motion is springs only: shape changes (selection, corners, flag) use one spring, a press squeezes
 * in quickly and springs back, tiles pop in one after another when the tab opens or the category
 * changes.
 */

private val ShapeSpring = spring<Dp>(dampingRatio = 0.62f, stiffness = 260f)
private val PressIn = tween<Dp>(180)
private val PressOutF = spring<Float>(dampingRatio = 0.55f, stiffness = 380f)
private val PressInF = tween<Float>(180)

private val LteTail = Regex("""\s*LTE\s*#?\s*(\d+)\s*$""", RegexOption.IGNORE_CASE)

private fun pingText(ms: Int): String = when {
    ms == -1 -> "—"
    ms < 0 -> "n/a"
    ms >= 1000 -> String.format(java.util.Locale.US, "%.1f s", ms / 1000f).replace('.', ',')
    else -> "$ms ms"
}

@Composable
private fun cornerSpec(pressed: Boolean): AnimationSpec<Dp> = if (pressed) PressIn else ShapeSpring

/** Wide "Auto-select" card: tonal in M3, glass in Liquid Glass; filled and rounder when selected. */
@Composable
fun ModernAutoCard(modifier: Modifier, selected: Boolean, best: Server?, onClick: () -> Unit) {
    val glass = NX.style == DesignStyle.LIQUID_GLASS
    val md = NX.md3
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val r by animateDpAsState(
        when { pressed -> 14.dp; selected -> 36.dp; else -> 24.dp }, cornerSpec(pressed), label = "autoR",
    )
    val shape = RoundedCornerShape(r)
    val bg by animateColorAsState(
        when {
            glass && selected -> NX.accent.copy(alpha = 0.24f)
            glass -> Color.Transparent
            selected -> md.primaryContainer
            else -> md.surfaceContainerHigh
        }, tween(350), label = "autoBg",
    )
    val fg = if (glass) NX.text else if (selected) md.onPrimaryContainer else md.onSurface
    Row(
        modifier.height(72.dp)
            .liquidJelly(1f, lens = shape)
            .clip(shape)
            .then(if (glass) Modifier.background(NX.card).nxBorder(shape) else Modifier)
            .background(bg)
            .clickable(interaction, nxIndication(), onClick = onClick)
            .padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icBg by animateColorAsState(
            when {
                glass -> Color.White.copy(alpha = if (selected) 0.24f else 0.14f)
                selected -> md.primary
                else -> md.secondaryContainer
            }, tween(350), label = "autoIc",
        )
        Box(Modifier.size(44.dp).clip(CircleShape).background(icBg), contentAlignment = Alignment.Center) {
            Icon(
                Icons.Filled.Bolt, null, modifier = Modifier.size(22.dp),
                tint = if (glass) NX.text else if (selected) md.onPrimary else md.onSecondaryContainer,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.globe_auto_select), color = fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
            Text(
                best?.let { cleanServerName(it.name) } ?: "AUTO", fontSize = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                color = if (glass) NX.muted else if (selected) fg.copy(alpha = 0.75f) else md.onSurfaceVariant,
            )
        }
    }
}

/** Square ping-test button: tonal square in M3 (goes round while pressed), a glass circle in Liquid Glass. */
@Composable
fun ModernPingButton(isPinging: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val glass = NX.style == DesignStyle.LIQUID_GLASS
    val md = NX.md3
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val r by animateDpAsState(if (glass || pressed) 36.dp else 24.dp, cornerSpec(pressed), label = "pingR")
    val shape = RoundedCornerShape(r)
    val spin = if (isPinging) rememberInfiniteTransition(label = "pingSpin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "pingSpinA",
    ) else null
    Box(
        Modifier.size(72.dp)
            .liquidJelly(1f, lens = shape)
            .clip(shape)
            .then(if (glass) Modifier.background(NX.card).nxBorder(shape) else Modifier.background(md.secondaryContainer))
            .clickable(interaction, nxIndication(), enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Refresh, stringResource(R.string.globe_ping_test),
            tint = if (glass) NX.text else md.onSecondaryContainer,
            modifier = Modifier.size(26.dp).graphicsLayer { spin?.let { rotationZ = it.value } },
        )
    }
}

/** "All / AI / Games" as an M3 Expressive connected button group (glass capsules in Liquid Glass). */
@Composable
fun ModernCategoryGroup(selected: ServerCategory, onSelect: (ServerCategory) -> Unit) {
    val glass = NX.style == DesignStyle.LIQUID_GLASS
    val md = NX.md3
    val tabs = ServerCategory.entries
    Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(if (glass) 6.dp else 2.dp)) {
        tabs.forEachIndexed { i, tab ->
            val sel = tab == selected
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            fun outer(isOuter: Boolean) = if (glass || sel || isOuter) 22.dp else 8.dp
            val spec = cornerSpec(pressed)
            val s by animateDpAsState(if (pressed && !sel) 16.dp else outer(i == 0), spec, label = "segS")
            val e by animateDpAsState(if (pressed && !sel) 16.dp else outer(i == tabs.lastIndex), spec, label = "segE")
            val shape = RoundedCornerShape(topStart = s, bottomStart = s, topEnd = e, bottomEnd = e)
            val bg by animateColorAsState(
                when {
                    glass && sel -> NX.accent.copy(alpha = 0.28f)
                    glass -> Color.Transparent
                    sel -> md.primary
                    else -> md.surfaceContainerHigh
                }, tween(300), label = "segBg",
            )
            val fg by animateColorAsState(
                when { glass -> NX.text; sel -> md.onPrimary; else -> md.onSecondaryContainer }, tween(300), label = "segFg",
            )
            Row(
                Modifier.weight(1f).fillMaxHeight()
                    .liquidJelly(0.6f, lens = shape)
                    .clip(shape)
                    .then(if (glass) Modifier.background(NX.card).nxBorder(shape) else Modifier)
                    .background(bg)
                    .selectable(sel, interaction, nxIndication(), role = Role.Tab) { onSelect(tab) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    when (tab) {
                        ServerCategory.ALL -> Icons.Filled.Public
                        ServerCategory.AI -> Icons.Filled.AutoAwesome
                        ServerCategory.GAMES -> Icons.Filled.SportsEsports
                    },
                    null, tint = fg, modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(tab.titleRes), color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/**
 * One server tile. [index]/[total] place it in its group (outer corners, a lone last tile spans
 * both columns). [played] remembers which tiles already popped in, so scrolling back does not
 * replay the entrance.
 */
@Composable
fun ModernServerTile(
    server: Server, selected: Boolean, pinging: Boolean, index: Int, total: Int, tall: Boolean,
    played: MutableSet<String>, modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val glass = NX.style == DesignStyle.LIQUID_GLASS
    val md = NX.md3
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    // corners: M3 segmented group (28 outer / 8 inner), glass capsules (24); selected rounds out, press squeezes
    val big = 28.dp; val small = 8.dp
    val rows = (total + 1) / 2
    fun base(outer: Boolean) = if (glass) 24.dp else if (outer) big else small
    fun corner(outer: Boolean) = when {
        pressed -> if (glass) 28.dp else 20.dp
        selected -> if (glass) 32.dp else big
        else -> base(outer)
    }
    val spec = cornerSpec(pressed)
    val tl by animateDpAsState(corner(index == 0), spec, label = "tl")
    val tr by animateDpAsState(corner(index == 1 || total == 1), spec, label = "tr")
    val bl by animateDpAsState(corner(index == (rows - 1) * 2), spec, label = "bl")
    val br by animateDpAsState(corner(index == total - 1), spec, label = "br")
    val shape = RoundedCornerShape(topStart = tl, topEnd = tr, bottomStart = bl, bottomEnd = br)

    val scale by animateFloatAsState(
        if (pressed) (if (glass) 1.04f else 0.965f) else 1f, if (pressed) PressInF else PressOutF, label = "tileScale",
    )
    // entrance: rises 14 dp from 92 % size while fading in, staggered by position
    val enter = remember { Animatable(if (server.id in played) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (enter.value < 1f) {
            delay(45L * index)
            played += server.id
            launch { enter.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 220f)) }
        }
    }
    val fade by animateFloatAsState(if (enter.value > 0f) 1f else 0f, tween(300), label = "tileFade")

    val bg by animateColorAsState(
        when {
            glass && selected -> NX.accent.copy(alpha = 0.24f)
            glass -> Color.Transparent
            selected -> md.primaryContainer
            else -> md.surfaceContainerHigh
        }, tween(350), label = "tileBg",
    )
    val fg = if (glass) NX.text else if (selected) md.onPrimaryContainer else md.onSurface
    val dim = if (glass) NX.muted else if (selected) md.onPrimaryContainer.copy(alpha = 0.8f) else md.onSurfaceVariant
    val flagR by animateDpAsState(if (selected && !glass) 14.dp else 20.dp, ShapeSpring, label = "flagR")

    val full = cleanServerName(server.name)
    val lte = LteTail.find(full)
    val title = lte?.let { full.substring(0, it.range.first).trim() }?.ifEmpty { null } ?: full
    val lteNum = lte?.groupValues?.get(1)

    Row(
        modifier
            .graphicsLayer {
                val e = enter.value
                alpha = fade
                translationY = (1f - e) * 14.dp.toPx()
                val s = (0.92f + 0.08f * e) * scale
                scaleX = s; scaleY = s
            }
            .liquidJelly(1f, lens = shape)
            .clip(shape)
            .then(if (glass) Modifier.background(NX.card).nxBorder(shape) else Modifier)
            .background(bg)
            .selectable(selected, interaction, nxIndication(), role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = if (tall) 26.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(flagR))) { CountryFlag(countryCodeFor(server.name), 40.dp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            FitName(title, fg)
            Spacer(Modifier.height(4.dp))
            // the ping line always holds the same text box (value, dash or dimmed value while measuring),
            // so tiles keep their height while a ping runs; no fixed dp height, it must grow with the font
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (lteNum != null) {
                    Box(
                        Modifier.height(18.dp).clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    glass -> Color.White.copy(alpha = 0.14f)
                                    selected -> md.onPrimaryContainer.copy(alpha = 0.16f)
                                    else -> md.secondaryContainer
                                }
                            )
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // no font padding and a line box trimmed to the glyphs, so the label sits dead centre
                        Text(
                            "LTE $lteNum", maxLines = 1, softWrap = false,
                            color = if (glass) NX.text else if (selected) md.onPrimaryContainer else md.onSecondaryContainer,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 11.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp,
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                                    androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                                    androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                                ),
                            ),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                PingLabel(server.pingMs, pinging, dim, Modifier.weight(1f))
            }
        }
    }
}

/**
 * Ping on a tile: a coloured dot and the value. While measuring, the dot pulses and the old value
 * (or a dash) stays dimmed, same size, so nothing jumps. The value always fits: "1234 ms" becomes
 * "1,2 s", and if even "109 ms" is too wide (LTE chip + large font) the unit is dropped.
 */
@Composable
private fun PingLabel(ms: Int, measuring: Boolean, color: Color, modifier: Modifier) {
    val pulse = if (measuring) rememberInfiniteTransition(label = "pingPulse").animateFloat(
        0.25f, 1f, infiniteRepeatable(tween(600), androidx.compose.animation.core.RepeatMode.Reverse), label = "pingPulseA",
    ) else null
    val dot by animateColorAsState(
        when { measuring || ms < 0 -> color.copy(alpha = 0.6f); ms < 250 -> NX.green; ms < 500 -> NX.yellow; else -> NX.red },
        tween(300), label = "pingDot",
    )
    val textAlpha by animateFloatAsState(if (measuring) 0.45f else 1f, tween(250), label = "pingTextA")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (ms >= 0 || measuring) {
            Box(Modifier.size(6.dp).graphicsLayer { alpha = pulse?.value ?: 1f }.clip(CircleShape).background(dot))
            Spacer(Modifier.width(4.dp))
        }
        val style = androidx.compose.material3.LocalTextStyle.current.merge(androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
        val full = pingText(ms)
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f)) {
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val max = constraints.maxWidth
            val shown = remember(full, max) {
                listOf(full, full.replace(" ", ""), full.substringBefore(' '))
                    .firstOrNull { measurer.measure(it, style, maxLines = 1).size.width <= max } ?: full.substringBefore(' ')
            }
            Text(shown, color = color.copy(alpha = color.alpha * textAlpha), style = style, maxLines = 1, softWrap = false)
        }
    }
}

/** Country name: 15 sp, shrinking to 13 sp before it would be cut (long names at a large font scale). */
@Composable
private fun FitName(text: String, color: Color) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        // measure with the font the text is drawn in (the brand font is wider than the default)
        val base = androidx.compose.material3.LocalTextStyle.current
        val max = constraints.maxWidth
        val size = remember(text, max) {
            listOf(15, 14, 13).firstOrNull { sz ->
                measurer.measure(text, base.merge(androidx.compose.ui.text.TextStyle(fontSize = sz.sp, fontWeight = FontWeight.SemiBold)), maxLines = 1).size.width <= max
            } ?: 13
        }
        Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}
