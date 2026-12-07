package net.nexus.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.nexus.app.data.DesignStyle

private class Credit(val name: String, val roleRu: String, val roleEn: String, val link: String?, val indent: Dp)

/** Who made the app, in the order the owner gave. The two people open their Telegram on tap. */
private val Credits = listOf(
    Credit("@huqore", "Основатель проекта", "Project founder", "https://t.me/huqore", 0.dp),
    Credit("@IRockstarov", "Сделал рабочий клиент, версия 1.0.0", "Built the working client, v1.0.0", "https://t.me/IRockstarov", 44.dp),
    Credit("Gemini 3.8", "Писал обновления до 4.0.0", "Wrote the updates up to 4.0.0", null, 14.dp),
    Credit("Opus 5.5", "Пишет приложение начиная с 4.0.0", "Writing the app since 4.0.0", null, 58.dp),
)

/** People who helped along the way; each name opens their Telegram. */
private val Helpers = listOf("FloralFlarya", "founber", "euwe0", "vertxl", "r1ngoch1", "aqwertyd", "narezany")

/**
 * Credits: the people (and models) behind NEXUS.net, set loosely down the page with staggered
 * indents, then the site and the bot as two small planets on their orbits. Each design style
 * draws the planets in its own material: M3 shapes, glass spheres, flat Fluent discs.
 */
@Composable
fun CreditsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val open: (String) -> Unit = { url ->
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    val m3 = NX.style == DesignStyle.MATERIAL3
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item { SubscreenHeader(title = AppLang.t("Благодарности", "Credits"), onBack = onBack) }
        item {
            Text(
                AppLang.t("Разработчики", "Developers"),
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (m3) NX.md3.primary else NX.accentLight,
                modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 8.dp),
            )
        }
        Credits.forEachIndexed { i, c ->
            item(key = c.name) { CreditEntry(c, i) { c.link?.let(open) } }
        }
        item {
            Text(
                AppLang.t("Помощники", "Helpers"),
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (m3) NX.md3.primary else NX.accentLight,
                modifier = Modifier.padding(start = 4.dp, top = 32.dp, bottom = 4.dp),
            )
        }
        item {
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Helpers.forEachIndexed { i, h ->
                    HelperName("@$h", Credits.size + i) { open("https://t.me/$h") }
                }
            }
        }
        item {
            Text(
                AppLang.t("Ссылки", "Links"),
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (m3) NX.md3.primary else NX.accentLight,
                modifier = Modifier.padding(start = 4.dp, top = 36.dp, bottom = 4.dp),
            )
        }
        item {
            Column(Modifier.fillMaxWidth()) {
                Planet(
                    label = AppLang.t("Сайт", "Website"), sub = net.nexus.app.data.ApiHosts.primary(),
                    tone = 0, indent = 0.dp, phase = 0f,
                ) { open(net.nexus.app.data.ApiHosts.siteUrl()) }
                Planet(
                    label = AppLang.t("Бот", "Bot"), sub = "@NEXUSnet_robot",
                    tone = 1, indent = 72.dp, phase = 1.7f,
                ) { open("https://t.me/NEXUSnet_robot") }
            }
        }
    }
}

@Composable
private fun CreditEntry(c: Credit, index: Int, onClick: () -> Unit) {
    // entries drift in one after another, the first time the screen opens
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(70L * index)
        appear.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 220f))
    }
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val m3 = NX.style == DesignStyle.MATERIAL3
    Column(
        Modifier
            .padding(start = c.indent, top = 10.dp, bottom = 10.dp)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 24.dp.toPx()
                val s = if (pressed) 0.96f else 1f
                scaleX = s; scaleY = s
            }
            .clip(RoundedCornerShape(if (m3) 20.dp else 16.dp))
            .then(
                if (c.link != null) Modifier.clickable(interactionSource = src, indication = nxIndication(), onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                c.name,
                fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold,
                color = if (m3) NX.md3.onSurface else NX.text,
            )
            if (c.link != null) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null,
                    tint = if (m3) NX.md3.onSurfaceVariant else NX.muted, modifier = Modifier.size(16.dp))
            }
        }
        Text(
            AppLang.t(c.roleRu, c.roleEn),
            fontSize = 14.sp, lineHeight = 18.sp,
            color = if (m3) NX.md3.onSurfaceVariant else NX.muted2,
        )
    }
}

@Composable
private fun HelperName(name: String, index: Int, onClick: () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(70L * index)
        appear.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 220f))
    }
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val m3 = NX.style == DesignStyle.MATERIAL3
    Text(
        name,
        fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold,
        color = if (m3) NX.md3.onSurface else NX.text,
        modifier = Modifier
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 18.dp.toPx()
                val s = if (pressed) 0.94f else 1f
                scaleX = s; scaleY = s
            }
            .clip(RoundedCornerShape(if (m3) 16.dp else 12.dp))
            .clickable(interactionSource = src, indication = nxIndication(), onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

/** A link as a small planet on a tilted orbit, gently bobbing; the label sits beside it. */
@Composable
private fun Planet(label: String, sub: String, tone: Int, indent: Dp, phase: Float, onClick: () -> Unit) {
    val inf = rememberInfiniteTransition(label = "planet")
    // a State, read only while drawing: the bob costs no recomposition
    val t = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart), label = "bob")
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val style = NX.style
    val light = NX.isLightTheme
    val body = when (style) {
        DesignStyle.MATERIAL3 -> if (tone == 0) NX.md3.primary else NX.md3.tertiary
        else -> if (tone == 0) NX.accent else NX.accentLight
    }
    val ring = if (style == DesignStyle.MATERIAL3) NX.md3.outline else NX.text.copy(alpha = 0.55f)
    val shapeRadii = remember(tone) { ButtonShapes.radii(if (tone == 0) "cookie9" else "cookie6") }
    val path = remember { Path() }
    Row(
        Modifier
            .padding(start = indent, top = 14.dp, bottom = 14.dp)
            .clip(RoundedCornerShape(28.dp))
            .clickable(interactionSource = src, indication = nxIndication(), onClick = onClick)
            .padding(end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(
            Modifier
                .size(width = 96.dp, height = 72.dp)
                .graphicsLayer {
                    val s = if (pressed) 0.9f else 1f
                    scaleX = s; scaleY = s
                    translationY = kotlin.math.sin((t.value + phase) * 2f * Math.PI.toFloat()) * 4.dp.toPx()
                },
        ) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = 22.dp.toPx()
            val orbit = Size(size.width * 0.98f, r * 0.9f)
            val orbitTl = Offset(c.x - orbit.width / 2f, c.y - orbit.height / 2f)
            val stroke = Stroke(1.6.dp.toPx())
            // back half of the orbit, behind the planet
            clipRect(bottom = c.y) { drawOval(ring, orbitTl, orbit, style = stroke) }
            when (style) {
                DesignStyle.MATERIAL3 -> {
                    // an M3 Expressive shape as the planet, slowly turning
                    ButtonShapes.path(path, shapeRadii, c.x, c.y, r, rotation = t.value * 360f)
                    drawPath(path, body)
                }
                DesignStyle.LIQUID_GLASS -> {
                    drawCircle(body.copy(alpha = 0.5f), r, c)
                    drawCircle(
                        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.6f), Color.Transparent),
                            center = Offset(c.x - r * 0.35f, c.y - r * 0.4f), radius = r * 0.85f), r, c,
                    )
                    drawCircle(
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.15f)), startY = c.y - r, endY = c.y + r),
                        r, c, style = Stroke(1.2.dp.toPx()),
                    )
                }
                DesignStyle.FLUENT -> {
                    drawCircle(body, r, c)
                    drawCircle(Color.Black.copy(alpha = if (light) 0.08f else 0.22f), r, Offset(c.x + r * 0.25f, c.y + r * 0.2f))
                    drawCircle(body, r * 0.8f, Offset(c.x - r * 0.12f, c.y - r * 0.1f))
                }
            }
            // front half of the orbit, over the planet
            clipRect(top = c.y) { drawOval(ring, orbitTl, orbit, style = stroke) }
        }
        Spacer(Modifier.width(6.dp))
        Column {
            Text(label, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = NX.text, maxLines = 1, softWrap = false)
            Text(sub, fontSize = 13.sp, color = NX.muted, maxLines = 1, softWrap = false)
        }
    }
}
