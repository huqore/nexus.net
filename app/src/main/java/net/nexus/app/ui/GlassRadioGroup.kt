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

/** Column of options. Liquid Glass shows them as an iOS selection list (checkmarks, see RadioRow). */
@Composable
fun GlassRadioGroup(spacing: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing), content = content)
}
