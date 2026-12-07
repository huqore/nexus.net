package net.nexus.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import net.nexus.app.data.DesignStyle

/** Shared lit pill of a Liquid Glass option group: one drop that flows from the old choice to the new. */
class GlassPill {
    var origin by mutableStateOf(Offset.Zero)
    var target by mutableStateOf<Rect?>(null)
}

val LocalGlassPill = staticCompositionLocalOf<GlassPill?> { null }

/** Row side: report this row's bounds as the pill target while it is selected. */
fun Modifier.glassPillTarget(pill: GlassPill?, selected: Boolean): Modifier =
    if (pill == null) this else onGloballyPositioned { c ->
        if (selected) {
            val b = c.boundsInRoot()
            pill.target = b.translate(-pill.origin.x, -pill.origin.y)
        }
    }

/**
 * Column of options. In Liquid Glass the selected pill is drawn once, behind all rows: on a change its
 * leading edge runs ahead and the trailing edge follows later, so the drop stretches towards the new
 * option and then gathers there (up or down, whichever way the choice went).
 */
@Composable
fun GlassRadioGroup(spacing: Dp, content: @Composable ColumnScope.() -> Unit) {
    if (NX.style != DesignStyle.LIQUID_GLASS) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing), content = content)
        return
    }
    val pill = remember { GlassPill() }
    val top = remember { Animatable(Float.NaN) }
    val bottom = remember { Animatable(Float.NaN) }
    val left = remember { Animatable(0f) }
    val right = remember { Animatable(0f) }
    val t = pill.target
    LaunchedEffect(t) {
        val r = t ?: return@LaunchedEffect
        if (top.value.isNaN()) {
            top.snapTo(r.top); bottom.snapTo(r.bottom); left.snapTo(r.left); right.snapTo(r.right); return@LaunchedEffect
        }
        val down = r.top > top.value
        val lead = spring<Float>(dampingRatio = 0.72f, stiffness = 520f)
        val trail = spring<Float>(dampingRatio = 0.62f, stiffness = 150f)
        coroutineScope {
            launch { top.animateTo(r.top, if (down) trail else lead) }
            launch { bottom.animateTo(r.bottom, if (down) lead else trail) }
            launch { left.animateTo(r.left, lead) }
            launch { right.animateTo(r.right, lead) }
        }
    }
    val light = NX.isLightTheme
    // The options share one glass slab (the section no longer draws a card in Liquid Glass)
    val slab = androidx.compose.foundation.shape.RoundedCornerShape(30.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(slab)
            .background(Glass.fill(light, 1))
            .nxBorder(slab)
            .padding(6.dp)
            .onGloballyPositioned { pill.origin = it.boundsInRoot().topLeft }
            .drawBehind {
                if (top.value.isNaN()) return@drawBehind
                val h = (bottom.value - top.value).coerceAtLeast(1f)
                val w = right.value - left.value
                val rest = t?.height ?: h
                val tl = Offset(left.value, top.value)
                val sz = Size(w, h)
                val cr = CornerRadius(minOf(sz.width, rest) / 2f)
                drawRoundRect(Glass.fill(light, 3), tl, sz, cr)
                drawRoundRect(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = if (light) 0.9f else 0.32f), Color.White.copy(alpha = if (light) 0.4f else 0.06f)),
                        startY = tl.y, endY = tl.y + sz.height,
                    ),
                    tl, sz, cr, style = Stroke(0.8.dp.toPx()),
                )
            }
    ) {
        CompositionLocalProvider(LocalGlassPill provides pill) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing), content = content)
        }
    }
}
