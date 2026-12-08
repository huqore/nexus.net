package net.nexus.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent

/**
 * Fluent 2 (Windows 11) details: small radii (8 dp cards, 4-6 dp controls), a neutral 1 px
 * "elevation" stroke that is lighter on top than at the bottom, the 40x20 toggle switch and the
 * accent selection bar of list items. Colours still come from the active theme.
 */
internal object Fluent {
    /** Card / control stroke: light catches the top edge, the bottom edge sits in shadow. */
    val stroke: Brush
        get() = if (NX.isLightTheme) Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.06f), Color.Black.copy(alpha = 0.14f)),
        ) else Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.05f)),
        )
}

/**
 * Windows 11 toggle: 40x20. Off: outlined track with a small grey knob. On: accent track with a
 * white knob. Held, the knob stretches sideways (as on Windows), then slides on release.
 */
@Composable
internal fun FluentSwitch(checked: Boolean, interaction: MutableInteractionSource, modifier: Modifier = Modifier) {
    val pressed by interaction.collectIsPressedAsState()
    val pos by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 700f), label = "fluentSwitchPos")
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(120), label = "fluentSwitchPress")
    val on by animateFloatAsState(if (checked) 1f else 0f, tween(150), label = "fluentSwitchOn")
    val accent = NX.accent
    val outline by animateColorAsState(NX.muted, label = "fluentSwitchOutline")
    val knobOff = NX.muted2
    val knobOn = if (NX.isLightTheme || accent.luminanceApprox() < 0.6f) Color.White else Color.Black
    Canvas(modifier.size(40.dp, 20.dp)) {
        val cr = CornerRadius(size.height / 2f)
        // track: outlined when off, filled with the accent when on
        drawRoundRect(accent.copy(alpha = on), cornerRadius = cr)
        if (on < 1f) drawRoundRect(
            outline.copy(alpha = 1f - on), topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
            size = Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
            cornerRadius = cr, style = Stroke(1.dp.toPx()),
        )
        val d = 12.dp.toPx() + 2.dp.toPx() * press
        val w = d + 5.dp.toPx() * press
        val inset = (size.height - 12.dp.toPx()) / 2f
        val x = inset + (size.width - 2 * inset - w) * pos
        val knob = androidx.compose.ui.graphics.lerp(knobOff, knobOn, on)
        drawRoundRect(knob, Offset(x, (size.height - d) / 2f), Size(w, d), CornerRadius(d / 2f))
    }
}

private fun Color.luminanceApprox(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** Fluent list selection: a short accent pill at the leading edge of the selected item. */
@Composable
internal fun Modifier.fluentSelectionBar(selected: Boolean): Modifier {
    val f by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 600f), label = "fluentBar")
    val accent = NX.accent
    return this.then(Modifier.drawBehindCompat { 
        if (f > 0.01f) {
            val h = 16.dp.toPx() * f
            drawRoundRect(accent, Offset(0f, (size.height - h) / 2f), Size(3.dp.toPx(), h), CornerRadius(1.5.dp.toPx()))
        }
    })
}

private fun Modifier.drawBehindCompat(block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit): Modifier =
    this.then(Modifier.drawWithContent { drawContent(); block() })
