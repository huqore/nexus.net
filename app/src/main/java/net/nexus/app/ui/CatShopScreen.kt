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
private fun Pet(skin: CatSkin, size: Dp, side: Boolean = false, flip: Boolean = false) {
    val zoom = if (skin == CatSkin.PLAIN) 1.17f else 1f
    Image(
        painterResource(skin.art), null,
        Modifier.size(size).graphicsLayer { scaleX = if (flip) -zoom else zoom; scaleY = zoom },
        alignment = if (side) Alignment.CenterStart else Alignment.CenterEnd,
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun PetStage(pack: CatPack, enabled: Boolean) {
    val (count, _, level, speech) = pack
    val skins = pack.runners()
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
private fun PetToggle(enabled: Boolean, change: (Boolean) -> Unit) {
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
            DesignStyle.MATERIAL3 -> Switch(enabled, onCheckedChange = null, interactionSource = touch)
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
private fun PetControls(pack: CatPack, update: (CatPack) -> Unit) {
    Section(title = null) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PetLabel(Icons.Rounded.Pets, t("Количество", "Count"))
                CountButton(false, pack.count > 1) { update(pack.copy(count = pack.count - 1)) }
                Text("${pack.count}", Modifier.widthIn(min = 28.dp), fontWeight = FontWeight.Bold,
                    fontSize = 18.sp, color = NX.text, textAlign = TextAlign.Center)
                CountButton(true, pack.count < MAX_CATS) { update(pack.copy(count = pack.count + 1)) }
            }
            HorizontalDivider(Modifier.padding(top = 6.dp), color = NX.text.copy(alpha = .10f))
            PetChoice(Icons.Rounded.AspectRatio, t("Размер", "Size"),
                listOf(t("Мини", "Small"), t("Обычный", "Medium"), t("Большой", "Large")), pack.size) {
                update(pack.copy(size = it))
            }
            Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                PetLabel(Icons.Rounded.LocalFireDepartment, t("Уровень бешенства", "Frenzy level"))
                Text("${pack.level}/5", Modifier.padding(start = 8.dp), color = NX.accentLight,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(frenzy(pack.level), Modifier.padding(start = 31.dp, top = 2.dp), color = NX.muted2, fontSize = 14.sp)
            RageSlider(pack.level) { update(pack.copy(level = it)) }
            PetChoice(Icons.Rounded.ChatBubbleOutline, t("Болтливость", "Chattiness"),
                listOf(t("Молчат", "Silent"), t("Иногда", "Sometimes"), t("Часто", "Often")), pack.speech) {
                update(pack.copy(speech = it))
            }
        }
    }
}

@Composable
private fun SkinGrid(items: List<CatSkin>, pack: CatPack, mine: Boolean, select: (CatSkin) -> Unit) {
    val gap = if (NX.style == DesignStyle.MATERIAL3) 5.dp else 8.dp
    val shape = nxCardShape(16.dp)
    val color = if (NX.style == DesignStyle.LIQUID_GLASS) Ios.cell else NX.card
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth / LocalDensity.current.fontScale >= 340.dp) 3 else 2
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            items.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.height(IntrinsicSize.Min)) {
                    row.forEach { skin ->
                        val n = pack.runners().count { it == skin }
                        val active = n > 0
                        val full = mine && !active && pack.selected.size >= MAX_CATS
                        Box(Modifier.weight(1f).fillMaxHeight().clip(shape)
                            .background(if (active) NX.selectedFill else color)
                            .then(if (active) Modifier.border(1.dp, NX.accentLight, shape) else Modifier.nxBorder(shape))
                            .semantics { if (mine) selected = active }
                            .clickable(enabled = !full && (!active || pack.selected.size > 1)) { select(skin) }) {
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Pet(skin, if (mine) 68.dp else 84.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(skin.title, color = NX.text, fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                val action = when {
                                    active -> "× $n"
                                    full -> t("Лимит 6", "Limit 6")
                                    mine -> t("Добавить", "Add")
                                    else -> skin.price
                                }
                                Text(action, color = NX.accentLight, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                            if (active) Icon(Icons.Rounded.CheckCircle, null, tint = NX.accentLight,
                                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp))
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

internal data class ShopStatus(val busy: Boolean = false, val reason: String? = null, val days: Int? = null)

private fun shopMessage(reason: String?) = when (reason) {
    "auth" -> t("Войдите в аккаунт заново", "Sign in again")
    "trial" -> t("Покупки недоступны на пробной подписке", "Purchases are unavailable during a trial")
    "no_sub" -> t("Нужна своя активная подписка", "An active personal subscription is required")
    "too_few_days" -> t("После покупки должен остаться хотя бы день", "At least one day must remain after purchase")
    "panel" -> t("Покупка отклонена. Дни не списаны", "Purchase declined. No days deducted")
    "pending" -> t("Проверяем списание. Повторно платить не нужно", "Checking the purchase. No need to pay again")
    "busy" -> t("Дождитесь завершения операции", "Another transaction is in progress")
    "price" -> t("Цена изменилась. Обновите приложение", "Price changed. Update the app")
    else -> t("Нет связи с магазином", "Shop unavailable")
}

@Composable
internal fun SkinDetails(skin: CatSkin, state: ShopStatus, onTry: () -> Unit, onMix: (() -> Unit)?, onBuy: () -> Unit) {
    val reason = state.reason ?: if ((state.days ?: 0) <= skin.days) "too_few_days" else null
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(skin.title, color = NX.text, fontWeight = FontWeight.Bold, fontSize = 23.sp)
        Image(painterResource(skin.art), skin.title, Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(2f))
        val shape = if (NX.style == DesignStyle.FLUENT) nxCardShape(8.dp) else CircleShape
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = NX.accent)
        else if (reason != null) Text(shopMessage(reason), color = NX.muted, textAlign = TextAlign.Center)
        Button(onClick = onBuy, enabled = !state.busy && reason == null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = shape,
            colors = ButtonDefaults.buttonColors(containerColor = NX.accent, contentColor = NX.onAccent)) {
            Text(t("Купить за ${skin.price}", "Buy for ${skin.price}"), fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onTry, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(t("Примерить бесплатно", "Try on for free"), color = NX.accentLight)
        }
        if (onMix != null) OutlinedButton(onClick = onMix, shape = shape, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(t("Примерить вместе", "Try on together"), color = NX.accentLight)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CatShopContent(
    pack: CatPack, owned: Set<CatSkin>, enabled: Boolean, status: ShopStatus,
    onBack: () -> Unit, toggle: (Boolean) -> Unit, update: (CatPack) -> Unit,
    reload: () -> Unit, buy: (CatSkin) -> Unit, bottom: Dp = 120.dp,
) {
    var detail by remember { mutableStateOf<CatSkin?>(null) }
    var fitting by remember { mutableStateOf<List<CatSkin>?>(null) }
    var purchase by remember { mutableStateOf<CatSkin?>(null) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val preview = fitting
    val current = if (preview != null) pack.copy(count = maxOf(pack.count, preview.size), selected = preview) else pack
    fun tryOn(skins: List<CatSkin>) {
        detail = null
        fitting = skins
        scope.launch { scroll.animateScrollTo(0) }
    }
    fun leave() { if (fitting != null) fitting = null else onBack() }
    BackHandler(enabled = preview != null) { leave() }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(scroll)
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth()) {
            SubscreenHeader(t("Котокролы", "Cat-rabbits"), ::leave)
            Box(Modifier.align(Alignment.TopEnd)) { PetToggle(enabled, toggle) }
        }
        PetStage(current, enabled || preview != null)
        Row(Modifier.padding(bottom = 10.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (preview != null) Icons.Rounded.Visibility else Icons.Rounded.CheckCircle, null,
                tint = NX.accentLight, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            val title = current.selected.singleOrNull()?.title ?: if (preview != null) t("Примерка", "Preview")
                else t("Смешанные скины", "Mixed skins")
            Text(title, color = NX.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            if (preview != null) TextButton(onClick = { fitting = null }) {
                Text(t("Снять", "Take off"), color = NX.accentLight)
            }
        }
        PetControls(current) { next ->
            if (preview == null) update(next)
            else {
                if (next.count != current.count) fitting = preview.take(next.count)
                // Never persist an unowned skin or an automatic increase for a temporary fitting.
                update(next.copy(selected = pack.selected, count = if (next.count == current.count) pack.count else next.count))
            }
        }
        if (owned.size > 1) {
            ShopHeading(t("Мои скины", "My skins"), t("Выберите один или несколько", "Choose one or more"))
            SkinGrid(CatSkin.entries.filter { it in owned }, pack, true) {
                fitting = null
                update(pack.toggle(it))
            }
        }
        val available = CatSkin.entries.filterNot { it in owned }
        if (available.isNotEmpty()) {
            ShopHeading(t("Магазин скинов", "Skin shop"), t("Цены в днях подписки", "Prices in subscription days"))
            if (status.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 10.dp), color = NX.accent)
            else if (status.reason != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(shopMessage(status.reason), Modifier.weight(1f), color = NX.muted, fontSize = 14.sp)
                    IconButton(onClick = reload) { Icon(Icons.Rounded.Refresh, t("Обновить", "Refresh"), tint = NX.accentLight) }
                }
            }
            SkinGrid(available, pack, false) { detail = it }
        }
    }
    detail?.let { skin ->
        ModalBottomSheet(onDismissRequest = { detail = null }, containerColor = NX.bg,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                SkinDetails(skin, status, onTry = { tryOn(listOf(skin)) },
                    onMix = if (skin in current.selected || current.selected.size >= MAX_CATS) null else ({ tryOn(current.selected + skin) }),
                    onBuy = { detail = null; purchase = skin })
            }
        }
    }
    purchase?.let { skin ->
        AlertDialog(onDismissRequest = { purchase = null },
            title = { Text(t("Купить «${skin.title}»?", "Buy ${skin.title}?")) },
            text = { Text(t("Стоимость — ${skin.price} подписки. Скин останется на аккаунте навсегда.",
                "Your subscription will be shortened by ${skin.price}. The skin is yours permanently.")) },
            confirmButton = { TextButton(enabled = !status.busy, onClick = {
                purchase = null
                fitting = null
                buy(skin)
            }) { Text(t("Купить", "Buy")) } },
            dismissButton = { TextButton(onClick = { purchase = null }) { Text(t("Отмена", "Cancel")) } })
    }
}

@Composable
private fun ShopHeading(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp)) {
        Text(title, color = NX.text, fontWeight = FontWeight.Bold, fontSize = 21.sp)
        Text(subtitle, color = NX.muted2, fontSize = 13.sp)
    }
}

@Composable
internal fun CatShopScreen(vm: MainViewModel, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val cats = LocalCats.current ?: return
    val current by vm.telegramUser.collectAsStateWithLifecycle()
    val user = current ?: return
    DisposableEffect(cats) {
        cats.shopVisible = true
        onDispose { cats.shopVisible = false }
    }
    key(cats) {
        var status by remember { mutableStateOf(ShopStatus(busy = true)) }
        val scope = rememberCoroutineScope()
        suspend fun request(skin: CatSkin?) {
            if (user.appToken.isBlank()) {
                status = ShopStatus(reason = "auth")
                return
            }
            status = ShopStatus(busy = true)
            val result = TelegramAuthManager.catShop(user, skin?.id, skin?.days ?: 0)
            val list = result?.optJSONArray("owned")
            if (list != null) {
                val ids = (0 until list.length()).map { list.optString(it) }
                cats.sync(CatSkin.entries.filter { it.id in ids }.toSet())
            }
            val reason = result?.optString("reason")?.takeIf { it.isNotBlank() }
            status = ShopStatus(reason = reason ?: if (list == null) "offline" else null,
                days = result?.optInt("days", 0))
            if (skin != null && skin in cats.owned) {
                android.widget.Toast.makeText(context,
                    t("«${skin.title}» теперь в «Моих скинах»", "${skin.title} is now in My skins"),
                    android.widget.Toast.LENGTH_SHORT).show()
                vm.syncTelegramSubscription(quiet = true)
            }
        }
        LaunchedEffect(Unit) { request(null) }
        CatShopContent(cats.pack, cats.owned, Memes.cats, status, onBack, Memes::updateCats,
            { next ->
                if (next.level != cats.pack.level) {
                    HapticManager.trigger(context, vm.settings.value.hapticIntensity, HapticType.TICK)
                }
                cats.update(next)
            },
            reload = { if (!status.busy) scope.launch { request(null) } },
            buy = { if (!status.busy) scope.launch { request(it) } })
    }
}
