package net.nexus.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import net.nexus.app.data.DesignStyle
import net.nexus.app.data.HapticIntensity
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private class Credit(val name: String, val roleRu: String, val roleEn: String, val link: String?)

private fun person(name: String, ru: String = "Помощь проекту", en: String = "Helped the project") = Credit("@$name", ru, en, "https://t.me/$name")

/** Who made the app, in the order the owner gave, then the people who helped along the way. */
private val Cast = listOf(
    person("huqore", "Основатель проекта", "Project founder"),
    person("IRockstarov", "Сделал рабочий клиент, версия 1.0.0", "Built the working client, v1.0.0"),
    Credit("Gemini 3.8", "Писал обновления до 4.0.0", "Wrote the updates up to 4.0.0", null),
    Credit("Opus 5.5", "Пишет приложение начиная с 4.0.0", "Writing the app since 4.0.0", null),
    person("FloralFlarya"), person("founber"), person("euwe0"), person("vertxl"), person("r1ngoch1"), person("aqwertyd"), person("narezany"),
)

/** How far [index] is from the front of a drum of [n] names turned to [pos], the short way round. */
internal fun drumOffset(index: Int, pos: Float, n: Int): Float {
    val d = index - pos
    return d - n * floor(d / n + .5f)
}

/** The whole turn that brings [index] to the front from [pos] by the shortest way. */
internal fun drumTarget(index: Int, pos: Float, n: Int): Float = (pos + drumOffset(index, pos, n)).roundToInt().toFloat()

/**
 * Credits as the end titles of a film: big names on a drum that turns by itself, one name in the light
 * at a time. The finger turns it too, with a tick for every name; a tap opens the Telegram of the one
 * in front. In the NEXUS style the wave rises behind it.
 */
@Composable
fun CreditsScreen(haptic: HapticIntensity, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val n = Cast.size
    val shown = LocalInspectionMode.current // a still picture opens on the first name
    val pos = remember { Animatable(if (shown) 0f else -1.4f) }
    val src = remember { MutableInteractionSource() }
    val dragged by src.collectIsDraggedAsState()
    var touches by remember { mutableIntStateOf(0) }
    val still = MotionPrefs.reduced || shown
    if (NX.nexus) DisposableEffect(Unit) { NexusScene.stage = true; onDispose { NexusScene.stage = false } }

    // turns by itself; after a touch it waits longer before going on
    LaunchedEffect(dragged, touches, still) {
        if (dragged) return@LaunchedEffect
        if (still) { if (touches == 0) pos.snapTo(0f); return@LaunchedEffect }
        if (touches == 0) pos.animateTo(0f, tween(1100, easing = CubicBezierEasing(.16f, 1f, .3f, 1f))) else delay(3_500)
        while (true) { delay(1_500); pos.animateTo(pos.value.roundToInt() + 1f, tween(1_000, easing = CubicBezierEasing(.45f, 0f, .15f, 1f))) }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { pos.value.roundToInt() }.drop(1).collect { if (dragged) HapticManager.trigger(ctx, haptic, HapticType.TICK) }
    }

    val m3 = NX.style == DesignStyle.MATERIAL3 || NX.nexus
    val ink = if (m3) NX.md3.onSurface else NX.text
    val soft = if (m3) NX.md3.onSurfaceVariant else NX.muted2
    val accent = if (m3) NX.md3.primary else NX.accentLight

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) { SubscreenHeader(AppLang.t("Благодарности", "Credits"), onBack) }
        BoxWithConstraints(
            Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = if (LocalWideLayout.current) 0.dp else 84.dp).clipToBounds()
                .draggable(
                    rememberDraggableState { d -> scope.launch { pos.snapTo(pos.value - d / (STEP * density)) } }, Orientation.Vertical, interactionSource = src,
                    onDragStopped = { v ->
                        val to = (pos.value - v * .16f / (STEP * density)).roundToInt().toFloat()
                        touches++
                        scope.launch { pos.animateTo(to, spring(.85f, 110f)) }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            // one size for everybody: the longest name fits
            val measurer = rememberTextMeasurer()
            val face = LocalTextStyle.current.merge(TextStyle(fontFamily = UnboundedFamily, letterSpacing = (-.045).em))
            val room = constraints.maxWidth - 40 * density
            val size = remember(room, face) {
                val widest = Cast.maxOf { measurer.measure(it.name, face.copy(fontSize = 30.sp), maxLines = 1, softWrap = false).size.width }
                min(34f, 30f * room / widest)
            }
            val radius = min(maxHeight.value * .46f, 270f)
            Cast.forEachIndexed { i, c ->
                Column(
                    Modifier.fillMaxWidth().graphicsLayer {
                        val d = drumOffset(i, pos.value, n)
                        val near = (1 - abs(d)).coerceIn(0f, 1f); val open = near * near * (3 - 2 * near)
                        val a = (d * STEP / radius).coerceIn(-PI.toFloat() / 2, PI.toFloat() / 2)
                        val face3 = cos(a)
                        // the front name keeps some air under it for its role
                        translationY = (radius * sin(a) + (1 - open) * (if (d > 0) 1 else -1) * AIR * min(1f, abs(d))) * density
                        rotationX = -a * 180f / PI.toFloat() * .85f
                        cameraDistance = 14f
                        val s = .56f + .1f * face3 + .34f * open
                        scaleX = s; scaleY = s
                    }.clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                        touches++
                        if (abs(drumOffset(i, pos.value, n)) > .5f) scope.launch { pos.animateTo(drumTarget(i, pos.value, n), spring(.9f, 90f)) }
                        else if (c.link != null) runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.height(24.dp)) // as tall as the role below: the name stays in the middle
                    // the light is in the ink, read while drawing: no extra layer per name
                    BasicText(
                        c.name, style = face.copy(fontSize = size.sp, lineHeight = (size * 1.25f).sp), maxLines = 1, softWrap = false,
                        color = ColorProducer { ink.copy(alpha = drumLight(drumOffset(i, pos.value, n), radius)) },
                    )
                    Row(
                        Modifier.height(24.dp).graphicsLayer { alpha = ((1 - abs(drumOffset(i, pos.value, n)) * 2.2f)).coerceIn(0f, 1f) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(AppLang.t(c.roleRu, c.roleEn), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = soft, maxLines = 1, softWrap = false)
                        if (c.link != null) Icon(
                            nxIcon(Icons.AutoMirrored.Filled.OpenInNew, NexusIcons.ExternalLink), null, tint = accent, modifier = Modifier.padding(start = 7.dp).size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

/** How bright a name [d] places from the front is; it goes out before the edge of the drum. */
internal fun drumLight(d: Float, radius: Float): Float {
    val near = (1 - abs(d)).coerceIn(0f, 1f)
    val front = cos((d * STEP / radius).coerceIn(-PI.toFloat() / 2, PI.toFloat() / 2))
    return ((.14f + .3f * front + .56f * near * near * (3 - 2 * near)) * ((front - .12f) / .3f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
}

/** Distance between two names in front and the extra air around the front one, dp. */
private const val STEP = 58f
private const val AIR = 16f
