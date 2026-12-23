package net.nexus.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Change of a tab, exactly as in 5.2: both pages slide by a third of the width and fade. */
internal fun AnimatedContentTransitionScope<*>.tabMotion(forward: Boolean): ContentTransform {
    val dir = if (forward) 1 else -1
    return (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { (it * .3f).toInt() * dir } + fadeIn(tween(260, easing = FastOutSlowInEasing)))
        .togetherWith(slideOutHorizontally(tween(250, easing = FastOutSlowInEasing)) { -(it * .3f).toInt() * dir } + fadeOut(tween(200, easing = FastOutSlowInEasing)))
        .using(SizeTransform(clip = false))
}

/** A page of the settings, exactly as in 5.2: comes over from the edge, the one below moves by a quarter; back is the reverse. */
internal fun AnimatedContentTransitionScope<*>.pageMotion(back: Boolean): ContentTransform {
    val come: (Int) -> Int = if (back) { w -> -(w * .25f).toInt() } else { w -> w }
    val go: (Int) -> Int = if (back) { w -> w } else { w -> -(w * .25f).toInt() }
    return (slideInHorizontally(tween(300, easing = FastOutSlowInEasing), come) + fadeIn(tween(260, easing = FastOutSlowInEasing)))
        .togetherWith(slideOutHorizontally(tween(300, easing = FastOutSlowInEasing), go) + fadeOut(tween(220, easing = FastOutSlowInEasing)))
        .using(SizeTransform(clip = false))
}

/** A name that is always readable in full: gets smaller down to [min], then takes a second line. */
@Composable
internal fun FitText(
    text: String, max: Float, min: Float, weight: FontWeight, color: Color,
    modifier: Modifier = Modifier, letterSpacing: TextUnit = TextUnit.Unspecified,
) = BoxWithConstraints(modifier) {
    val whole = text.replace("LTE #", "LTE\u00A0#") // the number never leaves its word
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current.merge(TextStyle(fontWeight = weight, letterSpacing = letterSpacing))
    val room = constraints.maxWidth
    val fit = remember(whole, room, max, min, base) {
        generateSequence(max) { it - .5f }.takeWhile { it >= min }
            .firstOrNull { measurer.measure(whole, base.copy(fontSize = it.sp), maxLines = 1, softWrap = false).size.width <= room }
    }
    val size = fit ?: min
    Text(whole, style = base, fontSize = size.sp, lineHeight = (size * 1.2f).sp, color = color, maxLines = if (fit != null) 1 else 2, softWrap = fit == null, overflow = TextOverflow.Ellipsis)
}
