package net.nexus.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Touch feedback of the NEXUS style: the surface lightens at once and fades back, no spreading circle. */
internal object NexusIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Glow(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 5301

    private class Glow(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private val lit = Animatable(0f)
        override fun onAttach() {
            coroutineScope.launch {
                var pressed = 0; var focused = 0; var hovered = 0
                source.interactions.collect {
                    when (it) {
                        is PressInteraction.Press -> pressed++
                        is PressInteraction.Release, is PressInteraction.Cancel -> pressed--
                        is FocusInteraction.Focus -> focused++
                        is FocusInteraction.Unfocus -> focused--
                        is HoverInteraction.Enter -> hovered++
                        is HoverInteraction.Exit -> hovered--
                    }
                    val to = if (pressed > 0) 1f else if (focused > 0) .8f else if (hovered > 0) .5f else 0f
                    // a quick tap is still seen: it lights up at once and only fades slowly
                    launch { if (to >= lit.value) lit.snapTo(to) else lit.animateTo(to, tween(280)) }
                }
            }
        }
        override fun ContentDrawScope.draw() {
            drawContent()
            if (lit.value > 0f) drawRect(NX.md3.onSurface.copy(alpha = .09f * lit.value))
        }
    }
}

/** Waiting mark: a ring of short ticks with a light running along it (as on the button) in NEXUS, the stock circle elsewhere. */
@Composable
internal fun NxSpinner(size: Dp, color: Color, stroke: Dp = 2.dp) {
    if (!NX.nexus) { CircularProgressIndicator(Modifier.size(size), strokeWidth = stroke, color = color); return }
    val run = rememberInfiniteTransition(label = "nxSpin").animateFloat(0f, 1f, infiniteRepeatable(tween(950, easing = LinearEasing)), label = "nxSpinRun")
    Canvas(Modifier.size(size)) {
        val n = if (size < 24.dp) 10 else 16
        val r = this.size.minDimension / 2; val w = (r * .2f).coerceAtMost(3.4f * density)
        for (i in 0 until n) {
            val a = 2 * PI.toFloat() * i / n - PI.toFloat() / 2
            val behind = ((run.value - i / n.toFloat()) % 1f + 1f) % 1f
            val d = Offset(cos(a), sin(a))
            drawLine(color.copy(alpha = color.alpha * (.16f + .84f * (1 - behind) * (1 - behind))), center + d * (r * .58f), center + d * (r - w / 2), w, StrokeCap.Round)
        }
    }
}

/** Main button: a bright pill. [color] replaces the accent (green, yellow, red) together with its [ink]. */
@Composable
internal fun NexusButton(
    text: String, icon: ImageVector?, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false,
    color: Color = NX.md3.primary, ink: Color = NX.md3.onPrimary, sub: String? = null, onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val press = rememberPress(src)
    val light = NX.md3.isLight
    Row(
        modifier.heightIn(min = 54.dp).tapShield()
            .graphicsLayer { val s = 1 - .03f * press.value; scaleX = s; scaleY = s; alpha = if (enabled) 1f else .45f }
            .drawBehind {
                val r = CornerRadius(min(size.height / 2, 30 * density))
                drawRoundRect(Brush.verticalGradient(listOf(lerp(color, Color.White, if (light) .08f else .28f), color)), cornerRadius = r)
                if (press.value > 0f) drawRoundRect(Color.White.copy(alpha = .16f * press.value.coerceIn(0f, 1f)), cornerRadius = r)
            }
            .clickable(src, null, enabled = enabled && !busy, role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) NxSpinner(22.dp, ink)
        else {
            if (icon != null) { Icon(icon, null, tint = ink, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)) }
            androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, color = ink, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                if (sub != null) Text(sub, color = ink.copy(alpha = .75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Words that work as a button. */
@Composable
internal fun NexusTextButton(text: String, modifier: Modifier = Modifier, ink: Color = NX.md3.primary, icon: ImageVector? = null, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val press = rememberPress(src)
    Row(
        modifier.defaultMinSize(minHeight = 48.dp).graphicsLayer { alpha = 1 - .45f * press.value.coerceIn(0f, 1f) }
            .clickable(src, null, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = ink, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(7.dp)) }
        Text(text, color = ink, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** Small square button with an icon: back, plus, minus. */
@Composable
internal fun NexusIconButton(icon: ImageVector, label: String?, size: Dp = 46.dp, enabled: Boolean = true, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier.size(size).graphicsLayer { alpha = if (enabled) 1f else .4f }.nexusCard(size * .35f, press = rememberPress(src), litRadius = size / 2)
            .clickable(src, null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = NX.md3.onSurface, modifier = Modifier.size(size * .48f)) }
}

/** Text field: one line with a label that moves up, or a tall one ([lines] > 1) with a plain hint. */
@Composable
internal fun NexusInput(
    value: String, onValue: (String) -> Unit, label: String, modifier: Modifier = Modifier, lines: Int = 1, error: Boolean = false,
    keyboard: KeyboardOptions = KeyboardOptions.Default, visual: VisualTransformation = VisualTransformation.None, trailing: (@Composable () -> Unit)? = null,
) {
    val t = NX.md3
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val ring by animateFloatAsState(if (focused || error) 1f else 0f, spring(.8f, 500f), label = "nxFieldRing")
    val up by animateFloatAsState(if (focused || value.isNotEmpty()) 1f else 0f, spring(.9f, 700f), label = "nxFieldLabel")
    val ringColor = if (error) NX.red else t.primary
    val one = lines == 1
    BasicTextField(
        value, onValue, modifier.fillMaxWidth(), singleLine = one, minLines = lines, interactionSource = src, keyboardOptions = keyboard, visualTransformation = visual,
        cursorBrush = SolidColor(t.primary),
        textStyle = LocalTextStyle.current.merge(TextStyle(color = t.onSurface, fontSize = if (one) 17.sp else 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)),
    ) { field ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).tapShield().drawBehind {
                val r = 20 * density
                drawRoundRect(if (t.isLight) Color.White else t.surfaceContainerHigh.copy(alpha = .9f), cornerRadius = CornerRadius(r))
                val h = density
                drawRoundRect(if (t.isLight) t.outlineVariant else Color.White.copy(alpha = .1f), Offset(h / 2, h / 2), Size(size.width - h, size.height - h), CornerRadius(r), style = Stroke(h))
                if (ring > 0f) drawRoundRect(ringColor.copy(alpha = ring.coerceIn(0f, 1f)), Offset(h, h), Size(size.width - 2 * h, size.height - 2 * h), CornerRadius(r - h), style = Stroke(2 * h))
            },
            verticalAlignment = if (one) Alignment.CenterVertically else Alignment.Top,
        ) {
            Box(Modifier.weight(1f).padding(start = 20.dp, end = if (trailing == null) 20.dp else 4.dp)) {
                if (one) {
                    Text(
                        label, color = if (error) NX.red else if (focused) t.primary else t.onSurfaceVariant, fontSize = 16.sp, lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 21.dp).graphicsLayer { transformOrigin = TransformOrigin(0f, 0f); val s = 1 - .25f * up; scaleX = s; scaleY = s; translationY = -12 * density * up },
                    )
                    Box(Modifier.padding(top = 29.dp, bottom = 11.dp)) { field() }
                } else Box(Modifier.padding(vertical = 16.dp)) {
                    if (value.isEmpty()) Text(label, color = t.onSurfaceVariant, fontSize = 16.sp, lineHeight = 22.sp)
                    field()
                }
            }
            trailing?.invoke()
        }
    }
}

/** Round mark on top of a dialog. */
@Composable
internal fun NexusBadge(icon: ImageVector, tint: Color, size: Dp = 56.dp) =
    Box(Modifier.size(size).clip(CircleShape).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * .46f))
    }
