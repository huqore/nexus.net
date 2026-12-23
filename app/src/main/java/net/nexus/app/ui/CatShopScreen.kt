package net.nexus.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.nexus.app.MainViewModel
import net.nexus.app.auth.TelegramAuthManager
import net.nexus.app.data.DesignStyle
import net.nexus.app.ui.AppLang.t
import kotlin.math.roundToInt

@Composable
internal fun Pet(skin: CatSkin, size: Dp, side: Boolean = false, flip: Boolean = false) {
    val zoom = if (skin == CatSkin.PLAIN) 1.17f else 1f
    Image(
        skinPainter(skin), null,
        Modifier.size(size).graphicsLayer { scaleX = if (flip) -zoom else zoom; scaleY = zoom },
        alignment = if (side) Alignment.CenterStart else Alignment.CenterEnd,
        contentScale = ContentScale.Crop,
    )
}

@Composable
internal fun PetStage(pack: CatPack, enabled: Boolean) {
    val (count, _, level, speech) = pack
    // more picks than runners: the window slides, so the preview shows them taking turns
    var shift by remember(pack.selected, count) { mutableIntStateOf(0) }
    LaunchedEffect(pack.selected, count) {
        if (pack.selected.size > count) while (true) { delay(ROTATE_MS / 3); shift++ }
    }
    val skins = pack.runners(shift)
    val scale = when (pack.size) { 0 -> .74f; 2 -> 1.18f; else -> 1f }
    val stageHeight = when (count) { in 4..5 -> 84.dp; MAX_CATS -> 154.dp; else -> 130.dp }
    val lines = pack.selected.flatMap { it.phrases(AppLang.isRu()) }
    var phrase by remember(pack.selected, speech) { mutableIntStateOf(0) }
    val talking = enabled && speech > 0
    LaunchedEffect(talking, speech, phrase) {
        if (talking) {
            delay(if (speech == 1) 6500L else 2000L)
            phrase = (phrase + 1) % lines.size
        }
    }
    val flight = remember(enabled) { Animatable(1f) }
    val scope = rememberCoroutineScope()
    if (enabled) CatShakeEffect {
        scope.launch {
            flight.snapTo(0f)
            flight.animateTo(1f, tween(580, easing = LinearEasing))
        }
    }
    fun Modifier.scatter(index: Int) = graphicsLayer {
        val t = flight.value
        val lift = 4f * t * (1f - t)
        val side = if (index % 2 == 0) 1f else -1f
        translationX = side * lift * 9.dp.toPx()
        translationY = -lift * (19 + 6 * (index % 3)).dp.toPx()
        rotationZ = side * lift * 18f
    }
    val jump by rememberInfiniteTransition(label = "Котокролы").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1100 - level * 170), RepeatMode.Reverse), label = "Прыжок",
    )
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(stageHeight * scale + with(LocalDensity.current) { 36.sp.toDp() }).alpha(if (enabled) 1f else .45f)
            .clickable(remember { MutableInteractionSource() }, null, enabled = talking, onClickLabel = t("Другая реплика", "Next phrase")) {
                phrase = (phrase + 1) % lines.size
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Keep larger packs in two ranks so the back row and its outfits remain visible.
        if (count > 3) {
            val first = if (count <= 5) count else (count + 1) / 2
            val cell = minOf(maxWidth / first, 70.dp * scale)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                skins.chunked(first).forEachIndexed { row, group ->
                    Row(verticalAlignment = Alignment.Bottom) {
                        group.forEachIndexed { i, skin ->
                            Box(Modifier.scatter(row * first + i).graphicsLayer {
                                translationY = if (enabled) -(if ((row + i) % 2 == 0) jump else 1 - jump) * 7.dp.toPx() else 0f
                            }) { Pet(skin, cell, side = i % 2 == 0, flip = i >= group.size / 2) }
                        }
                    }
                }
            }
        } else {
            val span = maxWidth / 2 - 46.dp * scale
            val shift = if (count == 2) minOf(59.dp * scale, span / 2) else 0.dp
            for (i in count - 1 downTo 1) {
                val x = if (count == 2) -shift else if (i == 2) span else -span
                Box(Modifier.scatter(i).offset(x = x, y = (-5).dp)
                    .graphicsLayer { translationY = if (enabled) -jump * 9.dp.toPx() else 0f }) {
                    Pet(skins[i], 85.dp * scale, side = true, flip = i == 2)
                }
            }
            Box(Modifier.scatter(0).offset(x = shift).graphicsLayer { translationY = if (enabled) (jump - 1) * 5.dp.toPx() else 0f }) {
                Pet(skins.first(), 124.dp * scale)
            }
        }
        if (talking) {
            Text(
                lines[phrase], color = NX.onAccent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                modifier = Modifier.align(Alignment.TopCenter).offset(x = maxWidth * .19f).widthIn(max = maxWidth * .6f)
                    .background(NX.accent, RoundedCornerShape(18.dp, 18.dp, 18.dp, 3.dp))
                    .padding(horizontal = 13.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
internal fun PetToggle(enabled: Boolean, change: (Boolean) -> Unit) {
    val touch = remember { MutableInteractionSource() }
    Box(
        Modifier.sizeIn(minWidth = 52.dp, minHeight = 48.dp)
            .semantics { contentDescription = t("Показывать котокролов", "Show cat-rabbits") }
            .toggleable(enabled, touch, indication = null, role = Role.Switch, onValueChange = change),
        contentAlignment = Alignment.Center,
    ) {
        when (NX.style) {
            DesignStyle.LIQUID_GLASS -> IosSwitch(enabled, touch)
            DesignStyle.FLUENT -> FluentSwitch(enabled, touch)
            DesignStyle.MATERIAL3, DesignStyle.NEXUS -> if (NX.nexus) NexusSwitch(enabled, touch) else Switch(enabled, onCheckedChange = null, interactionSource = touch)
        }
    }
}

@Composable
private fun RowScope.PetLabel(icon: ImageVector, label: String) {
    Icon(icon, null, tint = NX.accentLight, modifier = Modifier.size(21.dp))
    Spacer(Modifier.width(10.dp))
    Text(label, color = NX.text, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
}

@Composable
private fun CountButton(add: Boolean, enabled: Boolean, click: () -> Unit) {
    if (NX.nexus) {
        NexusIconButton(if (add) NexusIcons.Plus else NexusIcons.Minus, if (add) t("Добавить котокрола", "Add cat-rabbit") else t("Убрать котокрола", "Remove cat-rabbit"), 44.dp, enabled, click)
        return
    }
    IconButton(onClick = click, enabled = enabled) {
        Box(
            Modifier.size(34.dp).background(if (NX.style == DesignStyle.MATERIAL3) NX.md3.surfaceContainerHighest else NX.chip, if (NX.style == DesignStyle.FLUENT) nxCardShape(6.dp) else CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (add) Icons.Rounded.Add else Icons.Rounded.Remove,
                if (add) t("Добавить котокрола", "Add cat-rabbit") else t("Убрать котокрола", "Remove cat-rabbit"),
                tint = NX.accentLight.copy(alpha = if (enabled) 1f else .4f), modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun RageSlider(level: Int, change: (Int) -> Unit) {
    // Follow every pointer position. Only the displayed level and stored preference are discrete.
    var drag by remember { mutableStateOf<Float?>(null) }
    val settled by animateFloatAsState(
        targetValue = drag ?: level.toFloat(),
        animationSpec = if (drag == null) tween(180, easing = FastOutSlowInEasing) else snap(),
        label = "Frenzy thumb",
    )
    val position = drag ?: settled
    val fraction = (position - 1) / 4f
    val rest = NX.text.copy(alpha = .16f)
    val track = Brush.horizontalGradient(0f to NX.accent, fraction to NX.accent, fraction to rest, 1f to rest)
    Box(Modifier.semantics(mergeDescendants = true) {
        contentDescription = t("Уровень бешенства", "Frenzy level")
        progressBarRangeInfo = ProgressBarRangeInfo(level.toFloat(), 1f..5f, 3)
        setProgress { change(it.roundToInt().coerceIn(1, 5)); true }
    }) {
        NxColorSlider(position, 1f..5f, track, onFinished = { drag = null }) { value ->
            val previous = drag?.roundToInt() ?: level
            drag = value
            val next = value.roundToInt().coerceIn(1, 5)
            if (next != previous) change(next)
        }
    }
}

private fun frenzy(level: Int) = when (level) {
    1 -> t("Спят", "Asleep")
    2 -> t("Еле ползут", "Barely awake")
    3 -> t("Тыгыдык", "Zoomies")
    4 -> t("Сорвались с цепи", "Off the leash")
    else -> t("Вызовите экзорциста", "Call an exorcist")
}

@Composable
private fun PetChoice(icon: ImageVector, label: String, choices: List<String>, index: Int, change: (Int) -> Unit) {
    Row(Modifier.padding(top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        PetLabel(icon, label)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val tight = maxWidth / LocalDensity.current.fontScale < 272.dp
        NxChoiceGroup(choices.indices.toList(), index, change) { i, selected ->
            Text(choices[i], fontSize = if (tight) 12.sp else 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun PetControls(pack: CatPack, update: (CatPack) -> Unit) {
    Section(title = null) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PetLabel(nxIcon(Icons.Rounded.Pets, NexusIcons.PawPrint), t("Количество", "Count"))
                CountButton(false, pack.count > 1) { update(pack.copy(count = pack.count - 1)) }
                Text("${pack.count}", Modifier.widthIn(min = 28.dp), fontWeight = FontWeight.Bold,
                    fontSize = 18.sp, color = NX.text, textAlign = TextAlign.Center)
                CountButton(true, pack.count < MAX_CATS) { update(pack.copy(count = pack.count + 1)) }
            }
            HorizontalDivider(Modifier.padding(top = 6.dp), color = NX.text.copy(alpha = .10f))
            PetChoice(nxIcon(Icons.Rounded.AspectRatio, NexusIcons.Scaling), t("Размер", "Size"),
                listOf(t("Мини", "Small"), t("Обычный", "Medium"), t("Большой", "Large")), pack.size) {
                update(pack.copy(size = it))
            }
            Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                PetLabel(nxIcon(Icons.Rounded.LocalFireDepartment, NexusIcons.Flame), t("Уровень бешенства", "Frenzy level"))
                Text("${pack.level}/5", Modifier.padding(start = 8.dp), color = NX.accentLight,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(frenzy(pack.level), Modifier.padding(start = 31.dp, top = 2.dp), color = NX.muted2, fontSize = 14.sp)
            RageSlider(pack.level) { update(pack.copy(level = it)) }
            PetChoice(nxIcon(Icons.Rounded.ChatBubbleOutline, NexusIcons.MessageCircle), t("Болтливость", "Chattiness"),
                listOf(t("Молчат", "Silent"), t("Иногда", "Sometimes"), t("Часто", "Often")), pack.speech) {
                update(pack.copy(speech = it))
            }
        }
    }
}
