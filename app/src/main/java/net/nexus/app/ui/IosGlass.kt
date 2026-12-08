package net.nexus.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Liquid Glass done the way Apple does it (HIG "Materials", iOS 26): glass is only the floating
 * navigation/control layer (tab bar, the power button, knobs while held). Content sits on plain
 * system surfaces: inset grouped lists of solid cells with hairline separators, iOS switches.
 * Colours are the iOS system ones, derived from the theme so blue/red/green themes stay themselves.
 */
internal object Ios {
    private val dark: Boolean get() = !NX.isLightTheme
    private val bg: Color get() = NX.palette.bg

    /** systemGroupedBackground: the screen. */
    val background: Color get() = bg
    /** AMOLED / pure black: lift the surfaces a step so cells never sink into the background. */
    private val lift: Float get() = if (dark && bg.luminance() < 0.004f) 0.03f else 0f
    /** secondarySystemGroupedBackground: a cell (#1C1C1E on black, white on light). */
    val cell: Color get() = if (dark) mix(bg, Color.White, 0.11f + lift) else Color.White
    /** tertiary fill: unchecked switch track, segmented track, icon buttons (#2C2C2E / #E5E5EA). */
    val fill: Color get() = if (dark) mix(bg, Color.White, 0.17f + lift) else mix(bg, Color.Black, 0.055f)
    /** systemGray4: a held cell, the selected segment (#3A3A3C / #D1D1D6). */
    val fillStrong: Color get() = if (dark) mix(bg, Color.White, 0.24f + lift) else mix(bg, Color.Black, 0.12f)

    /** Straight sRGB mix (Compose's lerp mixes in Oklab, which keeps near-black far too dark). */
    private fun mix(a: Color, b: Color, t: Float): Color = Color(
        red = a.red + (b.red - a.red) * t, green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t, alpha = 1f,
    )

    /** Readable ink on [c]: white on dark/saturated colours, near-black on light ones (white theme accent). */
    fun on(c: Color): Color = if (c.luminance() > 0.6f) Color(0xFF1C1C1E) else Color.White
    /** Opaque separator between cells. */
    val separator: Color get() = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.16f)
    val label: Color get() = NX.palette.text
    /** secondaryLabel. */
    val secondary: Color get() = if (dark) NX.palette.text.copy(alpha = 0.6f) else Color(0x993C3C43)
    /** systemGreen: the iOS switch. */
    val green: Color get() = if (dark) Color(0xFF30D158) else Color(0xFF34C759)

    /** Corner radius of an inset grouped section (iOS 26 rounder cells). */
    val groupRadius = 26.dp
}

/** True inside an [IosGroup]: rows draw the hairline separator above themselves. */
internal val LocalIosGrouped = staticCompositionLocalOf { false }

/**
 * Inset grouped section body: one solid cell-coloured card. Every row draws a hairline above
 * itself ([iosSeparator]); the content is lifted by one hairline and clipped, so the first row's
 * line is cut off and only the lines between rows remain (like iOS).
 */
@Composable
internal fun IosGroup(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(Ios.groupRadius)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Ios.cell)
            .layout { m, c ->
                val cut = maxOf(1, 0.5.dp.roundToPx())
                val p = m.measure(c)
                val h = (p.height - cut).coerceAtLeast(0)
                layout(p.width, h) { p.place(0, -cut) }
            },
    ) {
        CompositionLocalProvider(LocalIosGrouped provides true) {
            androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) { content() }
        }
    }
}

/** Hairline above this row, inset by [inset] (text start), only inside an [IosGroup]. */
@Composable
internal fun Modifier.iosSeparator(inset: Dp = 16.dp): Modifier {
    if (!LocalIosGrouped.current) return this
    val sep = Ios.separator
    return this.drawWithContent {
        drawContent()
        val t = maxOf(1f, 0.5.dp.toPx())
        val x0 = inset.toPx()
        drawRect(sep, Offset(x0, 0f), Size(size.width - x0, t))
    }
}

/** iOS cell press: the cell turns systemGray4 at once and fades back after the finger lifts. */
@Composable
internal fun Modifier.iosPressHighlight(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val c by animateColorAsState(
        if (pressed) Ios.fillStrong else Ios.fillStrong.copy(alpha = 0f),
        tween(if (pressed) 0 else 320), label = "iosCellPress",
    )
    return this.background(c)
}

/**
 * iOS 26 switch: 51x31, green when on. Held, the knob stretches and turns into clear glass that
 * floats a little above the track (the track shows through it), then settles back to white.
 */
@Composable
internal fun IosSwitch(checked: Boolean, interaction: MutableInteractionSource, modifier: Modifier = Modifier) {
    val pressed by interaction.collectIsPressedAsState()
    val pos by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.78f, stiffness = 420f), label = "iosSwitchPos")
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 520f), label = "iosSwitchPress")
    // the theme accent, not a fixed iOS green (owner); a white accent gets a dark knob to stay visible
    val accent = NX.accent
    val track by animateColorAsState(if (checked) accent else Ios.fill, tween(220), label = "iosSwitchTrack")
    val knobColor = if (checked && accent.luminance() > 0.75f) Color(0xFF1C1C1E) else Color.White
    val light = NX.isLightTheme
    Canvas(modifier.size(51.dp, 31.dp)) {
        drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2f))
        val pad = 2.dp.toPx()
        val d = size.height - 2 * pad
        val w = d + 8.dp.toPx() * press
        val cx = pad + (size.width - 2 * pad - w) * pos + w / 2f
        val cy = size.height / 2f
        val grow = 1f + 0.22f * press
        val kw = w * grow
        val kh = d * grow
        val tl = Offset(cx - kw / 2f, cy - kh / 2f)
        val ks = Size(kw, kh)
        val cr = CornerRadius(kh / 2f)
        // resting knob: white with a soft drop shadow
        drawRoundRect(Color.Black.copy(alpha = 0.16f * (1f - press)), tl + Offset(0f, 1.5.dp.toPx()), ks, cr)
        drawRoundRect(knobColor.copy(alpha = 1f - 0.8f * press), tl, ks, cr)
        if (press > 0.01f) {
            // held: clear glass, a bright specular rim and a soft highlight at the top
            drawRoundRect(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.38f * press), Color.White.copy(alpha = 0f)),
                    startY = tl.y, endY = tl.y + kh * 0.6f,
                ), tl, ks, cr,
            )
            drawRoundRect(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = (if (light) 0.95f else 0.85f) * press), Color.White.copy(alpha = 0.25f * press)),
                    startY = tl.y, endY = tl.y + kh,
                ), tl, ks, cr, style = Stroke(1.2.dp.toPx()),
            )
        }
    }
}

/** Settings-style icon: a white glyph on a small rounded square in the theme accent. */
@Composable
internal fun IosIconTile(icon: ImageVector, tint: Color = NX.accent) {
    Box(
        Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(tint),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Ios.on(tint), modifier = Modifier.size(19.dp))
    }
}
