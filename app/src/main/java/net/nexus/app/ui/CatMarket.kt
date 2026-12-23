package net.nexus.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.nexus.app.MainViewModel
import net.nexus.app.auth.TelegramAuthManager
import net.nexus.app.data.DesignStyle
import net.nexus.app.ui.AppLang.t
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ------------------------------------------------------------------ images

/** Front pose (right half of the art), downsampled once: cards, picks and the roulette share it. */
private object SkinThumbs {
    private val cache = HashMap<String, ImageBitmap>()
    fun get(ctx: Context, skin: CatSkin): ImageBitmap {
        val key = skin.artFile?.path ?: skin.id
        return synchronized(cache) { cache[key] } ?: load(ctx, skin, key)
    }
    private fun load(ctx: Context, skin: CatSkin, key: String): ImageBitmap {
        val o = BitmapFactory.Options().apply { inSampleSize = 2 }
        val full = skin.artFile?.let { BitmapFactory.decodeFile(it.path, o) }
            ?: BitmapFactory.decodeResource(ctx.resources, skin.art.takeIf { it != 0 } ?: CatSkin.PLAIN.art, o)
        val half = full.width / 2
        val front = android.graphics.Bitmap.createBitmap(full, half, 0, full.width - half, full.height)
        if (front != full) full.recycle()
        return front.asImageBitmap().also { synchronized(cache) { cache[key] = it } }
    }
    fun warm(ctx: Context) = CatSkin.entries.forEach { get(ctx, it) }
}

@Composable
private fun SkinThumb(skin: CatSkin, modifier: Modifier, locked: Boolean = false) {
    val ctx = LocalContext.current
    val bmp = remember(skin) { SkinThumbs.get(ctx, skin) }
    Image(bmp, null, modifier, contentScale = ContentScale.Fit, colorFilter = if (locked) LockedFilter else null)
}

/** Not-yet-dropped skins: the real skin, nearly black (owner set brightness 0.02). */
private val LockedFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(.02f, .02f, .02f, 1f) })

private fun Modifier.rarityGlow(c: Color, strength: Float) = drawBehind {
    drawRect(Brush.radialGradient(listOf(c.copy(alpha = strength), Color.Transparent),
        center = Offset(size.width / 2, size.height * .55f), radius = minOf(size.width, size.height) * .55f))
}

@Composable
private fun RarityDot(c: Color, size: Dp = 8.dp) = Box(Modifier.size(size).background(c, CircleShape))

// ------------------------------------------------------------------ state

internal data class ShopState(val busy: Boolean = false, val reason: String? = null, val hours: Int? = null)
internal data class ShopReply(val owned: Set<CatSkin>?, val hours: Int?, val skin: CatSkin?, val reason: String?)

private fun shopMessage(reason: String?) = when (reason) {
    "auth" -> t("Войдите в аккаунт заново", "Sign in again")
    "trial" -> t("Недоступно на пробной подписке", "Unavailable during a trial")
    "no_sub" -> t("Нужна своя активная подписка", "An active personal subscription is required")
    "too_few_days" -> t("После покупки на подписке должно остаться минимум 3 дня", "At least 3 days must remain after the purchase")
    "panel" -> t("Операция отклонена. Дни не списаны", "Declined. No days were deducted")
    "pending" -> t("Проверяем прошлую операцию. Повторно платить не нужно", "Checking the previous operation. No need to pay again")
    "busy" -> t("Дождитесь завершения операции", "Another operation is in progress")
    "price" -> t("Цены изменились. Обновите приложение", "Prices changed. Update the app")
    "complete" -> t("Всё из этого кейса уже собрано", "You already have everything from this case")
    "not_owned" -> t("Этого скина нет в коллекции", "This skin is not in your collection")
    else -> t("Нет связи с маркетом", "Market unavailable")
}

private sealed interface Sheet {
    data class Case(val r: Rarity) : Sheet
    data class Roll(val r: Rarity, val prize: CatSkin) : Sheet
    data class Won(val r: Rarity, val prize: CatSkin) : Sheet
    data class Skin(val s: CatSkin) : Sheet
}

private fun canSpend(hours: Int?, cost: Int) = hours != null && hours - cost >= CatCatalog.current.reserveHours

// ------------------------------------------------------------------ small parts

@Composable
private fun nxButtonShape() = if (NX.style == DesignStyle.FLUENT) nxCardShape(8.dp) else CircleShape

@Composable
private fun WideButton(
    title: String, sub: String? = null, modifier: Modifier = Modifier.fillMaxWidth(),
    ghost: Boolean = false, warn: Boolean = false, enabled: Boolean = true, onClick: () -> Unit,
) {
    if (NX.nexus) {
        NexusButton(title, null, modifier, enabled, sub = sub, onClick = onClick,
            color = if (warn) Color(0xFFE5484D) else if (ghost) NX.md3.surfaceContainerHighest else NX.md3.primary,
            ink = if (warn) Color.White else if (ghost) NX.md3.onSurface else NX.md3.onPrimary)
        return
    }
    val colors = when {
        warn -> ButtonDefaults.buttonColors(containerColor = Color(0xFFE5484D), contentColor = Color.White)
        ghost -> ButtonDefaults.buttonColors(containerColor = NX.chip, contentColor = NX.text)
        else -> ButtonDefaults.buttonColors(containerColor = NX.accent, contentColor = NX.onAccent)
    }
    Button(onClick, modifier.heightIn(min = if (sub != null) 58.dp else 52.dp), enabled = enabled,
        shape = nxButtonShape(), colors = colors, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = LocalContentColor.current.copy(alpha = .75f))
        }
    }
}

/** Two taps: the first arms the button for 3 s. */
@Composable
private fun ConfirmButton(
    title: String, armed: String, sub: String, modifier: Modifier, ghost: Boolean, enabled: Boolean, onConfirm: () -> Unit,
) {
    var hot by remember { mutableStateOf(false) }
    LaunchedEffect(hot) { if (hot) { delay(3000); hot = false } }
    WideButton(if (hot) armed else title, sub, modifier, ghost = ghost && !hot, warn = hot, enabled = enabled) {
        if (hot) { hot = false; onConfirm() } else hot = true
    }
}

@Composable
private fun BalancePill(hours: Int?) {
    val shown by animateIntAsState(hours ?: 0, tween(700, easing = FastOutSlowInEasing), label = "balance")
    Row(Modifier.clip(CircleShape).background(NX.chip).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(t("Подписка ", "Plan "), color = NX.muted2, fontSize = 12.sp, maxLines = 1)
        Text(if (hours == null) "…" else catHours(shown), color = NX.text, fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun Heading(title: String, hint: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.Bottom) {
        Text(title, color = NX.text, fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.weight(1f))
        if (hint != null) Text(hint, color = NX.muted2, fontSize = 12.sp)
    }
}

@Composable
private fun MarketCard(modifier: Modifier = Modifier, shape: androidx.compose.ui.graphics.Shape = nxCardShape(20.dp),
                 content: @Composable ColumnScope.() -> Unit) {
    val color = if (NX.style == DesignStyle.LIQUID_GLASS) Ios.cell else NX.card
    Column(modifier.clip(shape).background(color).nxBorder(shape), content = content)
}

@Composable
private fun OddsBar(r: Rarity, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        r.odds.forEach { (k, v) -> Box(Modifier.weight(v).fillMaxHeight().background(k.color)) }
    }
}

private fun skinsWord(n: Int) = if (AppLang.isRu()) "$n " + when {
    n % 10 == 1 && n % 100 != 11 -> "скин"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "скина"
    else -> "скинов"
} else if (n == 1) "1 skin" else "$n skins"

private fun Rarity.droppable() = odds.flatMap { (k, _) -> k.skins.filterNot { it.base } }

// ------------------------------------------------------------------ the screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CatShopContent(
    pack: CatPack, owned: Set<CatSkin>, enabled: Boolean, state: ShopState,
    onBack: () -> Unit, toggle: (Boolean) -> Unit, update: (CatPack) -> Unit,
    act: suspend (action: String, skin: CatSkin?, box: Rarity?) -> ShopReply,
    tick: () -> Unit = {}, bottom: Dp = 120.dp, startInMarket: Boolean = false, startTab: Int = 0,
) {
    var market by rememberSaveable { mutableStateOf(startInMarket) }
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var flash by remember { mutableStateOf<CatSkin?>(null) }
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { withContext(Dispatchers.Default) { SkinThumbs.warm(ctx) } }
    BackHandler(enabled = market) { market = false }

    fun putOnScreen(s: CatSkin) {
        val adding = s !in pack.selected
        update(pack.toggle(s))
        if (adding) { sheet = null; market = false; flash = s }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 18.dp).padding(top = 12.dp)) {
            Box(Modifier.fillMaxWidth()) {
                SubscreenHeader(if (market) t("Маркет", "Market") else t("Котокролы", "Cat-rabbits")) {
                    if (market) market = false else onBack()
                }
                Box(Modifier.align(Alignment.TopEnd).padding(top = 4.dp)) {
                    if (market) BalancePill(state.hours) else PetToggle(enabled, toggle)
                }
            }
            if (market) NxChoiceGroup(listOf(0, 1), tab, { tab = it }, Modifier.padding(bottom = 6.dp), height = 44.dp) { i, sel ->
                Text(if (i == 0) t("Кейсы", "Cases") else t("Коллекция", "Collection"),
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp)
            }
        }
        AnimatedContent(market to tab, Modifier.weight(1f), label = "market page", transitionSpec = {
            val dir = if (targetState.first != initialState.first) (if (targetState.first) 1 else -1)
                else (if (targetState.second > initialState.second) 1 else -1)
            (slideInHorizontally(tween(380, easing = EaseOutCubic)) { it / 10 * dir } + fadeIn(tween(300))) togetherWith
                (slideOutHorizontally(tween(260)) { -it / 12 * dir } + fadeOut(tween(200)))
        }) { (m, tb) ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = bottom)) {
                    when {
                        !m -> PetsPage(pack, owned, enabled, flash, update, onMarket = { market = true })
                        tb == 0 -> CasesPage(owned) { sheet = Sheet.Case(it) }
                        else -> CollectionPage(owned, pack) { sheet = Sheet.Skin(it) }
                    }
                }
            }
        }
    }
    LaunchedEffect(flash) { if (flash != null) { delay(1200); flash = null } }

    sheet?.let { current ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { if (current !is Sheet.Roll) sheet = null }, sheetState = sheetState,
            shape = if (NX.nexus) RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp) else androidx.compose.material3.BottomSheetDefaults.ExpandedShape,
            dragHandle = { if (NX.nexus) Box(Modifier.padding(vertical = 12.dp).size(44.dp, 5.dp).background(NX.md3.outlineVariant, CircleShape)) else androidx.compose.material3.BottomSheetDefaults.DragHandle() },
            containerColor = if (NX.nexus) NX.md3.surfaceContainerLow else NX.bg) {
            AnimatedContent(current, label = "sheet", transitionSpec = {
                (fadeIn(tween(280)) + scaleIn(tween(320), initialScale = .96f)) togetherWith fadeOut(tween(160))
            }) { s ->
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                    .padding(horizontal = 20.dp).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (s) {
                        is Sheet.Case -> CaseSheet(s.r, owned, state.hours, act) { prize -> sheet = Sheet.Roll(s.r, prize) }
                        is Sheet.Roll -> RollSheet(s.r, s.prize, tick) { sheet = Sheet.Won(s.r, s.prize) }
                        is Sheet.Won -> WonSheet(s.r, s.prize, owned, state.hours, act,
                            again = { sheet = Sheet.Case(s.r) }, keep = { sheet = null }, sold = { sheet = null })
                        is Sheet.Skin -> SkinSheet(s.s, owned, pack, state.hours, act, put = { putOnScreen(s.s) }, done = { sheet = null })
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ on screen

@Composable
private fun PetsPage(pack: CatPack, owned: Set<CatSkin>, enabled: Boolean, flash: CatSkin?,
                     update: (CatPack) -> Unit, onMarket: () -> Unit) {
    PetStage(pack, enabled)
    val mine = CatSkin.entries.filter { it in owned }
    Section(title = null) {
        Column {
            Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Кто бегает", "Who runs"), color = NX.text, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f))
                Text(t("выбрано ${pack.selected.size} из ${mine.size}", "${pack.selected.size} of ${mine.size} chosen"),
                    color = NX.muted2, fontSize = 12.sp)
            }
            if (pack.selected.size > pack.count) Text(
                t("На экране одновременно ${pack.count}, остальные выбегают по очереди",
                    "${pack.count} run at a time, the rest take turns"),
                Modifier.padding(bottom = 10.dp), color = NX.muted2, fontSize = 12.sp)
            BoxWithConstraints {
                val cols = (maxWidth / 84.dp).toInt().coerceIn(4, 8)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    mine.chunked(cols).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { s -> PetPick(s, s in pack.selected, s == flash, Modifier.weight(1f)) { update(pack.toggle(s)) } }
                            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            WideButton(t("Больше котокролов", "More cat-rabbits"), t("кейсы и коллекция", "cases and collection"), onClick = onMarket)
        }
    }
    Spacer(Modifier.height(10.dp))
    PetControls(pack, update)
}

@Composable
private fun PetPick(s: CatSkin, on: Boolean, flash: Boolean, modifier: Modifier, click: () -> Unit) {
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(flash) {
        if (flash) {
            delay(250)
            pulse.animateTo(1.12f, tween(200, easing = EaseOutCubic))
            pulse.animateTo(1f, spring(dampingRatio = .4f, stiffness = 300f))
        }
    }
    val shape = nxCardShape(16.dp)
    val border by animateColorAsState(if (on) NX.accentLight else Color.Transparent, label = "pick")
    Box(modifier.graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }.clip(shape)
        .background(if (on) NX.selectedFill else NX.chip).border(1.5.dp, border, shape).clickable(onClick = click)
        .padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 6.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            SkinThumb(s, Modifier.fillMaxWidth().aspectRatio(1f))
            Text(s.title, color = if (on) NX.text else NX.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (on) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(9.dp).background(NX.accentLight, CircleShape))
    }
}

// ------------------------------------------------------------------ cases

@Composable
private fun CasesPage(owned: Set<CatSkin>, open: (Rarity) -> Unit) {
    MythicHero { open(Rarity.MYTHIC) }
    Heading(t("Кейсы", "Cases"), t("шансы внутри каждого", "odds inside each"))
    val bob = rememberInfiniteTransition(label = "cases")
    val phase by bob.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "bob")
    BoxWithConstraints {
        val cols = if (maxWidth >= 520.dp) 3 else 2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Rarity.entries.chunked(cols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { r ->
                        val n = r.droppable().size
                        MarketCard(Modifier.weight(1f).clickable { open(r) }) {
                            Box(Modifier.fillMaxWidth().height(118.dp).rarityGlow(r.color, .28f), contentAlignment = Alignment.Center) {
                                Image(painterResource(r.caseArt), null, Modifier.size(96.dp).graphicsLayer {
                                    translationY = sin(phase + r.ordinal * .9f) * 4.dp.toPx()
                                })
                            }
                            Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                                Text(r.title, color = NX.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                                OddsBar(r, Modifier.padding(vertical = 8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(skinsWord(n), color = NX.muted2, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    Text(catHours(r.value), color = r.color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    Heading(t("Как это работает", "How it works"))
    MarketCard(Modifier.fillMaxWidth()) {
        val share = CatCatalog.current.sellPercent
        val reserve = catHours(CatCatalog.current.reserveHours)
        Text(t("Выпадает только тот скин, которого у вас ещё нет. " +
                "Любой скин, кроме базового, можно продать за $share% цены кейса его редкости. Скин можно купить и без кейса. " +
                "Открывать и покупать можно, пока после оплаты на подписке остаётся не меньше $reserve.",
            "You only get skins you don’t have yet. " +
                "Any skin except the basic one sells for $share% of its rarity’s case price. Skins can also be bought directly. " +
                "Opening and buying need at least $reserve left on your plan afterwards."),
            Modifier.padding(14.dp), color = NX.muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun MythicHero(open: () -> Unit) {
    val r = Rarity.MYTHIC
    val shape = nxCardShape(24.dp)
    Column(Modifier.fillMaxWidth().clip(shape)
        .background(Brush.linearGradient(listOf(r.color.copy(alpha = .30f), Color(0xFF6A3CFF).copy(alpha = .18f), NX.card)))
        .nxBorder(shape).clickable(onClick = open).padding(16.dp)) {
        Text(t("МИФИЧЕСКИЙ КЕЙС", "MYTHIC CASE"), color = r.color, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        val hero = CatCatalog.current.hero
        Text(hero.joinToString(", ") { it.title }, color = NX.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.fillMaxWidth().height(150.dp).rarityGlow(r.color, .35f), contentAlignment = Alignment.BottomCenter) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
                hero.getOrNull(0)?.let { SkinThumb(it, Modifier.size(104.dp).offset(x = 18.dp).graphicsLayer { scaleX = -1f }) }
                hero.getOrNull(1)?.let { SkinThumb(it, Modifier.size(140.dp)) }
                hero.getOrNull(2)?.let { SkinThumb(it, Modifier.size(104.dp).offset(x = (-18).dp)) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("Только мифические скины", "Mythic skins only"), color = NX.muted2, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(catHours(r.value), color = NX.onAccent, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.clip(CircleShape).background(NX.accent).padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}

@Composable
internal fun CaseSheet(r: Rarity, owned: Set<CatSkin>, hours: Int?,
                      act: suspend (String, CatSkin?, Rarity?) -> ShopReply, rolled: (CatSkin) -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val shake = remember { Animatable(0f) }
    val grow = remember { Animatable(1f) }
    val pool = r.droppable()
    val left = pool.count { it !in owned }
    val cost = r.value
    Box(Modifier.size(170.dp).rarityGlow(r.color, .45f), contentAlignment = Alignment.Center) {
        Image(painterResource(r.caseArt), null, Modifier.size(140.dp).graphicsLayer {
            rotationZ = shake.value; scaleX = grow.value; scaleY = grow.value
            alpha = (1f - (grow.value - 1.2f) / .3f).coerceIn(0f, 1f)
        })
    }
    Text(t("${r.ru} кейс", "${r.en} case"), color = NX.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Text(t("Ещё может выпасть: ", "Still to get: ") + skinsWord(left), color = NX.muted2, fontSize = 13.sp)
    Spacer(Modifier.height(14.dp))
    // what's inside: owned ones are faded
    BoxWithConstraints {
        val cols = (maxWidth / 76.dp).toInt().coerceIn(4, 8)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            pool.chunked(cols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { s ->
                        Column(Modifier.weight(1f).tapShield().clip(nxCardShape(12.dp)).background(NX.chip)
                            .drawBehind { drawRect(s.rarity.color, Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx())) }
                            .graphicsLayer { alpha = if (s in owned) .45f else 1f }.padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            SkinThumb(s, Modifier.fillMaxWidth().aspectRatio(1f))
                            Text(s.title, color = NX.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    MarketCard(Modifier.fillMaxWidth()) {
        r.odds.forEachIndexed { i, (k, v) ->
            if (i > 0) HorizontalDivider(color = NX.text.copy(alpha = .08f))
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                RarityDot(k.color)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(k.many, color = NX.text, fontSize = 14.sp)
                    Text(t("продажа ", "sells for ") + catHours(k.sell), color = NX.muted2, fontSize = 12.sp)
                }
                Text((if (v % 1f == 0f) v.toInt().toString() else v.toString().replace('.', if (AppLang.isRu()) ',' else '.')) + "%",
                    color = NX.text, fontSize = 14.sp)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    val afford = canSpend(hours, cost)
    WideButton(if (left == 0) t("Всё уже собрано", "All collected") else t("Открыть за ", "Open for ") + catHours(cost),
        enabled = !busy && left > 0 && afford) {
        busy = true; error = null
        scope.launch {
            val anim = launch {
                shake.animateTo(0f, keyframes {
                    durationMillis = 1000
                    -7f at 120; 7f at 240; -6f at 360; 5f at 480; -3f at 600; 0f at 800
                })
            }
            val reply = act("open", null, r)
            anim.join()
            if (reply.skin != null) {
                grow.animateTo(1.5f, tween(240))
                rolled(reply.skin)
            } else {
                error = shopMessage(reply.reason)
                busy = false
            }
        }
    }
    val hint = error ?: if (hours != null && !afford && left > 0) shopMessage("too_few_days") else null
    if (hint != null) Text(hint, Modifier.padding(top = 8.dp), color = NX.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
}

@Composable
private fun RollSheet(r: Rarity, prize: CatSkin, tick: () -> Unit, done: () -> Unit) {
    val stop = 44
    val tiles = remember(prize) {
        val odds = r.odds
        List(52) { i ->
            if (i == stop) prize else {
                var x = Random.nextFloat() * 100f
                val k = odds.firstOrNull { (_, v) -> (x - v).also { x = it } < 0f }?.first ?: odds.first().first
                k.skins.filterNot { it.base }.randomOrNull() ?: prize
            }
        }
    }
    Text(t("${r.ru} кейс", "${r.en} case"), color = NX.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Text(t("Крутим…", "Spinning…"), color = NX.muted2, fontSize = 13.sp)
    Spacer(Modifier.height(16.dp))
    val tile = 104.dp
    val gap = 8.dp
    val offset = remember { Animatable(0f) }
    var landed by remember { mutableStateOf(false) }
    val d = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().height(150.dp).tapShield().clip(nxCardShape(18.dp)).background(NX.card)) {
        val step = with(d) { (tile + gap).toPx() }
        val half = with(d) { maxWidth.toPx() } / 2
        val hit by remember { derivedStateOf { ((half + offset.value) / step).toInt() } }
        LaunchedEffect(hit) { if (offset.value > 0f && !landed) tick() }
        LaunchedEffect(prize) {
            val target = stop * step + with(d) { (tile / 2).toPx() } - half + (Random.nextFloat() * 60f - 30f) * d.density
            offset.animateTo(target, tween(6200, easing = CubicBezierEasing(.06f, .62f, .08f, 1f)))
            landed = true
            delay(700)
            done()
        }
        Row(Modifier.fillMaxHeight().wrapContentWidth(Alignment.Start, unbounded = true)
            .graphicsLayer { translationX = -offset.value }.padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(gap)) {
            tiles.forEachIndexed { i, s ->
                val on = i == hit
                val win = landed && i == stop
                val sc by animateFloatAsState(if (win) 1.12f else if (on) 1.06f else 1f, tween(if (win) 450 else 90), label = "tile")
                Column(Modifier.width(tile).fillMaxHeight().graphicsLayer { scaleX = sc; scaleY = sc }
                    .clip(nxCardShape(14.dp))
                    .background(if (win) s.rarity.color.copy(alpha = .22f) else NX.chip)
                    .border(2.dp, s.rarity.color.copy(alpha = if (on) 1f else .55f), nxCardShape(14.dp)).padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    SkinThumb(s, Modifier.fillMaxWidth().weight(1f))
                    Text(s.title, color = NX.text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Box(Modifier.align(Alignment.Center).width(3.dp).fillMaxHeight().background(NX.accentLight))
    }
    Spacer(Modifier.height(16.dp))
    WideButton(t("Открываем…", "Opening…"), ghost = true, enabled = false) {}
}

@Composable
private fun Celebration(skin: CatSkin, big: Boolean, modifier: Modifier) {
    val c = skin.rarity.color
    val rot = rememberInfiniteTransition(label = "rays")
    val angle by rot.animateFloat(0f, 360f, infiniteRepeatable(tween(if (big) 14000 else 22000, easing = LinearEasing)), label = "a")
    val show = remember { Animatable(0f) }
    val sparks = remember { Animatable(0f) }
    val pieces = remember {
        List(if (big) 40 else 22) {
            floatArrayOf(Random.nextFloat() * 6.283f, 100f + Random.nextFloat() * 110f, .5f + Random.nextFloat(),
                Random.nextFloat() * .15f, if (it % 3 == 0) 1f else 0f)
        }
    }
    LaunchedEffect(Unit) {
        launch { show.animateTo(1f, tween(900, easing = EaseOutCubic)) }
        sparks.animateTo(1f, tween(1600, easing = LinearEasing))
    }
    val pop = remember { Animatable(.4f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = .45f, stiffness = 260f)) }
    Box(modifier.drawBehind {
        val ctr = Offset(size.width / 2, size.height / 2)
        val rad = size.minDimension * .62f
        rotate(angle, ctr) {
            repeat(12) { i ->
                drawArc(Brush.radialGradient(listOf(c.copy(alpha = (if (big) .5f else .3f) * show.value), Color.Transparent), ctr, rad),
                    i * 30f, 11f, true, Offset(ctr.x - rad, ctr.y - rad), Size(rad * 2, rad * 2))
            }
        }
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = (if (big) .7f else .5f) * show.value), Color.Transparent), ctr, rad * .7f),
            rad * .7f, ctr)
        val p = sparks.value
        if (p < 1f) pieces.forEach { (a, dist, sz, delayF, white) ->
            val tt = ((p - delayF) / (1f - delayF)).coerceIn(0f, 1f)
            val e = 1f - (1f - tt) * (1f - tt) * (1f - tt)
            val pos = ctr + Offset(cos(a), sin(a)) * (dist * density * .9f * e)
            drawCircle(if (white == 1f) Color.White else c, 3.5f * density * sz * (1f - tt), pos, alpha = 1f - tt)
        }
    }, contentAlignment = Alignment.Center) {
        SkinThumb(skin, Modifier.fillMaxSize(.78f).graphicsLayer {
            scaleX = pop.value; scaleY = pop.value; alpha = ((pop.value - .4f) / .6f).coerceIn(0f, 1f)
        })
    }
}

@Composable
internal fun WonSheet(r: Rarity, prize: CatSkin, owned: Set<CatSkin>, hours: Int?,
                     act: suspend (String, CatSkin?, Rarity?) -> ShopReply,
                     again: () -> Unit, keep: () -> Unit, sold: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val top = prize.rarity >= Rarity.LEGEND
    Text(t("Выпал скин", "You got"), color = NX.muted2, fontSize = 13.sp)
    Celebration(prize, top, Modifier.size(240.dp))
    Text(prize.title, color = NX.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    Row(verticalAlignment = Alignment.CenterVertically) {
        RarityDot(prize.rarity.color)
        Spacer(Modifier.width(6.dp))
        Text(prize.rarity.title, color = prize.rarity.color, fontSize = 14.sp)
    }
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ConfirmButton(t("Продать", "Sell"), t("Точно продать?", "Sell for sure?"), "+" + catHours(prize.sellHours),
            Modifier.weight(1f), ghost = true, enabled = !busy && prize in owned) {
            busy = true
            scope.launch {
                val reply = act("sell", prize, null)
                if (reply.reason == null) sold() else { error = shopMessage(reply.reason); busy = false }
            }
        }
        WideButton(t("Забрать", "Keep"), t("в коллекцию", "to collection"), Modifier.weight(1f), onClick = keep)
    }
    Spacer(Modifier.height(8.dp))
    val left = r.droppable().count { it !in owned }
    WideButton(t("Ещё кейс · ", "Another case · ") + catHours(r.value), ghost = true,
        enabled = !busy && left > 0 && canSpend(hours, r.value), onClick = again)
    error?.let { Text(it, Modifier.padding(top = 8.dp), color = NX.muted, fontSize = 13.sp, textAlign = TextAlign.Center) }
}

// ------------------------------------------------------------------ collection

@Composable
private fun CollectionPage(owned: Set<CatSkin>, pack: CatPack, open: (CatSkin) -> Unit) {
    val total = CatSkin.entries.count { !it.hidden || it in owned }
    val have = CatSkin.entries.count { it in owned }
    MarketCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(t("Собрано $have из $total", "$have of $total collected"), color = NX.text, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            val p by animateFloatAsState(have / total.toFloat(), tween(700), label = "progress")
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(NX.chip)) {
                Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(NX.accent))
            }
        }
    }
    Rarity.entries.forEach { r ->
        val list = CatSkin.entries.filter { it.rarity == r && (!it.hidden || it in owned) }
        if (list.isEmpty()) return@forEach
        Row(Modifier.padding(top = 18.dp, bottom = 8.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RarityDot(r.color)
            Spacer(Modifier.width(8.dp))
            Text(r.many, color = NX.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(t("${list.count { it in owned }} из ${list.size}", "${list.count { it in owned }} of ${list.size}"),
                color = NX.muted2, fontSize = 12.sp)
        }
        BoxWithConstraints {
            val cols = if (maxWidth >= 520.dp) 5 else 3
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                list.chunked(cols).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { s -> SkinCard(s, s in owned, s in pack.selected, Modifier.weight(1f)) { open(s) } }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkinCard(s: CatSkin, own: Boolean, running: Boolean, modifier: Modifier, click: () -> Unit) {
    val c = s.rarity.color
    MarketCard(modifier.clickable(onClick = click), nxCardShape(18.dp)) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinThumb(s, Modifier.fillMaxWidth(.9f).aspectRatio(1f).rarityGlow(c, if (own) .30f else .14f), locked = !own)
                Text(if (own) s.title else "???", color = if (own) NX.text else NX.muted2, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RarityDot(c, 6.dp)
                    Spacer(Modifier.width(4.dp))
                    Text(when {
                        s.base -> t("Базовый", "Basic")
                        own -> "+" + catHoursShort(s.sellHours)
                        else -> catHoursShort(s.buyHours)
                    }, color = NX.muted2, fontSize = 11.sp, maxLines = 1)
                }
            }
            if (running) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp).background(NX.accentLight, CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(nxIcon(Icons.Rounded.Check, NexusIcons.Check), t("На экране", "On screen"), tint = NX.onAccent, modifier = Modifier.size(12.dp))
            }
        }
    }
}

@Composable
internal fun SkinSheet(s: CatSkin, owned: Set<CatSkin>, pack: CatPack, hours: Int?,
                      act: suspend (String, CatSkin?, Rarity?) -> ShopReply, put: () -> Unit, done: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val own = s in owned
    val r = s.rarity
    val dim by animateFloatAsState(if (own) 1f else .02f, tween(600), label = "unlock")
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).drawBehind {
        drawOval(Brush.radialGradient(listOf(r.color.copy(alpha = if (own) .38f else .16f), Color.Transparent),
            Offset(size.width / 2, size.height / 2), size.width / 2.4f))
    }, contentAlignment = Alignment.Center) {
        Image(skinPainter(s), null, Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(2f),
            colorFilter = if (dim < 1f) ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(dim, dim, dim, 1f) }) else null)
    }
    Text(if (own) s.title else "???", color = NX.text, fontSize = 23.sp, fontWeight = FontWeight.Bold)
    Row(verticalAlignment = Alignment.CenterVertically) {
        RarityDot(r.color)
        Spacer(Modifier.width(6.dp))
        Text(r.title, color = NX.muted2, fontSize = 13.sp)
    }
    Spacer(Modifier.height(14.dp))
    MarketCard(Modifier.fillMaxWidth()) {
        val rows = if (s.base) listOf(t("Базовый скин", "Basic skin") to t("есть у всех", "everyone has it"),
            t("Продажа", "Sale") to t("нельзя", "not possible"))
        else listOf(
            t("Купить без кейса", "Buy directly") to catHours(s.buyHours),
            t("Продажа", "Sells for") to catHours(s.sellHours),
            t("Выпадает из кейсов", "Drops from") to Rarity.entries.filter { c -> c.odds.any { it.first == r } }
                .joinToString(", ") { AppLang.t(it.ru.lowercase(), it.en.lowercase()) },
        )
        rows.forEachIndexed { i, (k, v) ->
            if (i > 0) HorizontalDivider(color = NX.text.copy(alpha = .08f))
            Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(k, color = NX.muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(v, color = NX.text, fontSize = 14.sp, textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 200.dp))
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    val on = s in pack.selected
    val putTitle = if (on) t("Убрать с экрана", "Remove from screen") else t("На экран", "Put on screen")
    val putSub = if (on) t("бегает сейчас", "running now") else t("будет бегать", "will run around")
    when {
        s.base -> WideButton(putTitle, putSub, enabled = !(on && pack.selected.size == 1), onClick = put)
        own -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConfirmButton(t("Продать", "Sell"), t("Точно продать?", "Sell for sure?"), "+" + catHours(s.sellHours),
                Modifier.weight(1f), ghost = true, enabled = !busy) {
                busy = true
                scope.launch {
                    val reply = act("sell", s, null)
                    if (reply.reason == null) done() else { error = shopMessage(reply.reason); busy = false }
                }
            }
            WideButton(putTitle, putSub, Modifier.weight(1f), enabled = !(on && pack.selected.size == 1), onClick = put)
        }
        else -> {
            val afford = canSpend(hours, s.buyHours)
            ConfirmButton(t("Купить за ", "Buy for ") + catHours(s.buyHours), t("Точно купить?", "Buy for sure?"),
                t("спишется с подписки", "taken from your plan"), Modifier.fillMaxWidth(), ghost = false, enabled = !busy && afford) {
                busy = true
                scope.launch {
                    val reply = act("buy", s, null)
                    if (reply.reason != null) error = shopMessage(reply.reason)
                    busy = false
                }
            }
            val hint = error ?: if (hours != null && !afford) shopMessage("too_few_days") else null
            if (hint != null) Text(hint, Modifier.padding(top = 8.dp), color = NX.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
    if (own && error != null) Text(error!!, Modifier.padding(top = 8.dp), color = NX.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
}

// ------------------------------------------------------------------ wiring

@Composable
internal fun CatShopScreen(vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val cats = LocalCats.current ?: return
    val current by vm.telegramUser.collectAsStateWithLifecycle()
    val user = current ?: return
    DisposableEffect(cats) {
        cats.shopVisible = true
        onDispose { cats.shopVisible = false }
    }
    key(cats) {
        var state by remember { mutableStateOf(ShopState(busy = true)) }
        suspend fun request(action: String, skin: CatSkin?, box: Rarity?): ShopReply {
            if (user.appToken.isBlank()) {
                state = ShopState(reason = "auth")
                return ShopReply(null, null, null, "auth")
            }
            state = state.copy(busy = true)
            val hours = when (action) {
                "buy" -> skin?.buyHours ?: 0
                "sell" -> skin?.sellHours ?: 0
                "open" -> box?.value ?: 0
                else -> 0
            }
            val result = TelegramAuthManager.catShop(user, action, skin?.id, box?.id, hours)
            val list = result?.optJSONArray("owned")
            val owned = list?.let { l -> (0 until l.length()).map { l.optString(it) }.toSet() }
                ?.let { ids -> CatSkin.entries.filter { it.id in ids }.toSet() }
            if (owned != null) cats.sync(owned)
            val reason = result?.optString("reason")?.takeIf { it.isNotBlank() } ?: if (list == null) "offline" else null
            val left = result?.takeIf { it.has("hours") }?.optInt("hours")
            val won = result?.optString("skin")?.let { id -> CatSkin.entries.find { it.id == id } }
            state = ShopState(reason = reason, hours = left ?: state.hours)
            // the server's prices moved on: take the new ones so the next tap goes through
            if (reason == "price") runCatching { CatCatalog.refresh(context) }
            if (action != "state" && reason == null) vm.syncTelegramSubscription(quiet = true)
            return ShopReply(owned, left, won, reason)
        }
        LaunchedEffect(Unit) {
            runCatching { CatCatalog.refresh(context) }
            request("state", null, null)
        }
        CatShopContent(cats.pack, cats.owned, Memes.cats, state, onBack, Memes::updateCats,
            update = { next ->
                if (next.level != cats.pack.level) {
                    HapticManager.trigger(context, vm.settings.value.hapticIntensity, HapticType.TICK)
                }
                cats.update(next)
            },
            act = { a, sk, b -> request(a, sk, b) },
            tick = { HapticManager.trigger(context, vm.settings.value.hapticIntensity, HapticType.TICK) })
    }
}
