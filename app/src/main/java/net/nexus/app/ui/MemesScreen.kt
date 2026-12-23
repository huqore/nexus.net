package net.nexus.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.async
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import net.nexus.app.MainViewModel
import net.nexus.app.R
import net.nexus.app.auth.TelegramAuthManager
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.floor
import kotlin.random.Random

/** Reel symbols; index = outcome symbol. 0 x1, 1 x2, 2 x3, 3 x5, 4 jackpot, 5 filler. */
private val Symbols: List<Pair<ImageVector, Color>> = listOf(
    Icons.Filled.Bolt to Color(0xFF8AB4F8),
    Icons.Filled.Favorite to Color(0xFFFF6B81),
    Icons.Filled.Star to Color(0xFFFFC94D),
    Icons.Filled.Diamond to Color(0xFF6EE7F9),
    Icons.Filled.EmojiEvents to Color(0xFFFFB300),
    Icons.Filled.LocalFireDepartment to Color(0xFFFF8A3D),
)

private fun outcomeSymbol(o: String): Int = when (o) {
    "x1" -> 0; "x2" -> 1; "x3" -> 2; "x5" -> 3; "jackpot" -> 4; else -> -1
}

private fun daysWord(n: Int): String {
    val a = kotlin.math.abs(n)
    return AppLang.t(
        when { a % 10 == 1 && a % 100 != 11 -> "день"; a % 10 in 2..4 && a % 100 !in 12..14 -> "дня"; else -> "дней" },
        if (a == 1) "day" else "days",
    )
}

@Composable
fun MemesScreen(vm: MainViewModel, onOpenCats: () -> Unit, onBack: () -> Unit) {
    PinnedSubscreen(stringResource(R.string.memes_title), onBack) {
        item { CasinoSection(vm) }
        item {
            val fluent = NX.style == net.nexus.app.data.DesignStyle.FLUENT
            Section(AppLang.t("Приколы", "Pranks"), segmented = !fluent) {
                Column(verticalArrangement = Arrangement.spacedBy(if (fluent) 14.dp else nxListGap(8.dp))) {
                    LinkRow(nxIcon(Icons.Filled.Pets, NexusIcons.Rabbit), AppLang.t("Котокролы", "Cat-rabbits"),
                        AppLang.t("Настройки и магазин скинов", "Settings and skin shop"), onOpenCats)
                    SwitchRow(AppLang.t("Лаги", "Lags"), AppLang.t("Рывки, фризы, задержка касаний", "Stutter, freezes, touch delay"), Memes.lags) { Memes.updateLags(it) }
                    SwitchRow(
                        AppLang.t("Слоп-дизайн", "Slop design"),
                        AppLang.t("Приложение как будто сгенерил ИИ: градиенты, свечение, искорки. Поверх любого стиля и темы",
                            "As if an AI generated the app: gradients, glow, sparkles. Over any style and theme"),
                        Memes.slop,
                        restyles = true,
                    ) { ThemeTransition.change { Memes.updateSlop(it) } }
                    SwitchRow(
                        AppLang.t("Австралия", "Australia"),
                        AppLang.t("Весь интерфейс вверх ногами. Кнопки работают", "The whole interface upside down. Buttons still work"),
                        Memes.flipped,
                    ) { Memes.updateFlipped(it) }
                    Column(Modifier.fillMaxWidth().nxSegment(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!fluent) Text(
                            AppLang.t("Интерфейс рассыпется по экрану, собрать — потрясти телефон", "The interface falls apart; shake the phone to put it back"),
                            fontSize = 13.sp, color = NX.muted, lineHeight = 17.sp,
                        )
                        val crumbled = if (Memes.crumbled) AppLang.t("Рассыпано — иди на главный и тряси", "Crumbled: go home and shake") else AppLang.t("Рассыпать интерфейс", "Crumble the interface")
                        if (NX.nexus) NexusPill(crumbled, null, Modifier.fillMaxWidth(), enabled = !Memes.crumbled) { Memes.crumble() }
                        else Button(
                            onClick = { Memes.crumble() },
                            enabled = !Memes.crumbled,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = if (fluent) nxButtonShape(14.dp) else RoundedCornerShape(percent = 50),
                            colors = when (NX.style) {
                                net.nexus.app.data.DesignStyle.MATERIAL3 -> ButtonDefaults.buttonColors(containerColor = NX.md3.secondaryContainer, contentColor = NX.md3.onSecondaryContainer)
                                net.nexus.app.data.DesignStyle.LIQUID_GLASS -> ButtonDefaults.buttonColors(containerColor = Glass.fill(NX.isLightTheme, 3), contentColor = NX.text)
                                else -> ButtonDefaults.buttonColors(containerColor = NX.chip, contentColor = NX.text)
                            },
                        ) {
                            Text(
                                if (Memes.crumbled) AppLang.t("Рассыпано — иди на главный и тряси", "Crumbled: go home and shake")
                                else AppLang.t("Рассыпать интерфейс", "Crumble the interface"),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CasinoSection(vm: MainViewModel) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val user by vm.telegramUser.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<JSONObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var spinning by remember { mutableStateOf(false) }
    var stake by remember { mutableIntStateOf(1) }
    var message by remember { mutableStateOf<Pair<String, Color>?>(null) }
    val reels = remember { List(3) { Animatable(Random.nextInt(6).toFloat()) } }

    val tgId = user?.telegramId ?: 0L
    val token = user?.appToken.orEmpty()

    suspend fun reload() {
        loading = true
        state = if (tgId > 0 && token.isNotBlank()) TelegramAuthManager.casinoState(tgId, token) else null
        state?.optJSONArray("stakes")?.let { arr ->
            val list = (0 until arr.length()).map { arr.optInt(it) }
            if (list.isNotEmpty() && stake !in list) stake = list.first()
        }
        loading = false
    }
    // wait for the screen's slide-in to finish: the answer re-lays out the section, and doing that
    // mid-transition was the short hitch when opening Memes
    LaunchedEffect(tgId) { kotlinx.coroutines.delay(420); reload() }

    fun reasonText(r: String?, nextAt: Long): String = when (r) {
        "no_sub" -> AppLang.t("Нужна активная подписка", "An active subscription is needed")
        "trial" -> AppLang.t("На пробном периоде казино закрыто", "Not available on a trial")
        "cooldown" -> AppLang.t("Крутки кончились, новые: ", "Out of spins, new ones: ") +
            SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(nextAt))
        "too_few_days" -> AppLang.t("Мало дней на подписке для ставки", "Too few days left to bet")
        "panel" -> AppLang.t("Панель не ответила, дни не тронуты", "The panel didn't answer, days untouched")
        "busy" -> AppLang.t("Уже крутится", "Already spinning")
        else -> AppLang.t("Нет связи с сервером", "No connection to the server")
    }

    fun spin() {
        if (spinning) return
        spinning = true
        message = null
        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
        scope.launch {
            val req = async { TelegramAuthManager.casinoSpin(tgId, token, stake) }
            // reels run fast until the server answers
            val fast = reels.map { r -> launch { while (true) r.animateTo(r.value + 6f, tween(420, easing = LinearEasing)) } }
            val res = req.await()
            fast.forEach { it.cancel() }
            fast.joinAll()
            val ok = res?.optBoolean("success", false) == true
            val outcome = res?.optString("outcome").orEmpty()
            val targets = reelStops(if (ok) outcomeSymbol(outcome) else -1)
            coroutineScope {
                reels.forEachIndexed { i, r ->
                    launch {
                        val base = floor(r.value / 6f) * 6f + 6f * (2 + i)
                        r.animateTo(base + targets[i], tween(900 + 450 * i, easing = CubicBezierEasing(0.15f, 0.7f, 0.25f, 1.02f)))
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TICK)
                    }
                }
            }
            if (ok) {
                val delta = res!!.optInt("delta")
                message = when {
                    outcome == "jackpot" -> AppLang.t("ДЖЕКПОТ! +$delta ${daysWord(delta)}", "JACKPOT! +$delta ${daysWord(delta)}") to NX.yellow
                    delta > 0 -> "+$delta ${daysWord(delta)}" to NX.green
                    delta == 0 -> AppLang.t("Ставка вернулась", "Stake returned") to NX.text
                    else -> AppLang.t("Мимо: $delta ${daysWord(delta)}", "Lost: $delta ${daysWord(delta)}") to NX.red
                }
                HapticManager.trigger(ctx, settings.hapticIntensity, if (delta > 0) HapticType.SUCCESS else HapticType.ERROR)
                vm.syncTelegramSubscription(quiet = true)
            } else {
                message = reasonText(res?.optString("reason"), res?.optLong("nextAt") ?: 0L) to NX.red
            }
            reload()
            spinning = false
        }
    }

    val stakes = state?.optJSONArray("stakes")?.let { arr -> (0 until arr.length()).map { arr.optInt(it) } } ?: emptyList()
    val canPlay = state?.optBoolean("canPlay", false) == true
    val spinsLeft = state?.optInt("spinsLeft", 0) ?: 0
    val spinsTotal = state?.optInt("spinsTotal", 3) ?: 3

    val fluent = NX.style == net.nexus.app.data.DesignStyle.FLUENT
    val m3 = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
    Section(
        AppLang.t("Казино", "Casino"),
        segmented = !fluent,
        headerAction = {
            if (state != null) Text(
                AppLang.t("Крутки: $spinsLeft из $spinsTotal", "Spins: $spinsLeft of $spinsTotal"),
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                color = if (m3) (if (spinsLeft > 0) NX.md3.onSecondaryContainer else NX.md3.onSurfaceVariant) else if (spinsLeft > 0) NX.accent else NX.muted,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(if (m3) NX.md3.secondaryContainer else if (fluent) NX.chip else Glass.fill(NX.isLightTheme, 2))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (fluent) 14.dp else nxListGap(8.dp))) {
            // 1. machine: three reels behind one frame, the middle row is the pay line
            Column(Modifier.fillMaxWidth().nxSegment(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val frame = RoundedCornerShape(if (fluent) 24.dp else 22.dp)
                Box(
                    Modifier.fillMaxWidth().clip(frame)
                        .background(
                            when (NX.style) {
                                net.nexus.app.data.DesignStyle.MATERIAL3 -> NX.md3.surfaceContainerHighest
                                net.nexus.app.data.DesignStyle.LIQUID_GLASS -> Color.Black.copy(alpha = if (NX.isLightTheme) 0.06f else 0.22f)
                                else -> NX.bg.copy(alpha = 0.6f)
                            }
                        )
                        .then(if (fluent) Modifier.border(1.dp, NX.cardBorder, frame) else Modifier)
                        .padding(8.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        reels.forEach { r -> Reel(r.value, Modifier.weight(1f)) }
                    }
                }
                // 2. result of the last spin, big and plain
                message?.let { (text, color) ->
                    Text(text, color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
            // 3. stake: a connected button group (M3), a glass drop (glass), chips (Fluent)
            Column(Modifier.fillMaxWidth().nxSegment(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(AppLang.t("Ставка", "Stake"), fontSize = 13.sp, color = if (m3) NX.md3.onSurfaceVariant else NX.muted2)
                NxChoiceGroup(
                    options = state?.optJSONArray("allStakes")?.let { a -> (0 until a.length()).map { a.optInt(it) } }
                        ?.filter { it > 0 }?.takeIf { it.isNotEmpty() } ?: listOf(1, 3, 5, 7),
                    selected = stake,
                    onSelect = { stake = it; HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TICK) },
                    enabled = { it in stakes && !spinning },
                    height = 44.dp,
                ) { d, _ ->
                    Text("$d ${daysWord(d)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                        color = androidx.compose.material3.LocalContentColor.current)
                }
            }
            val odds = state?.optJSONObject("odds")?.let { o -> o.keys().asSequence().associateWith { o.optInt(it) } }
                ?.takeIf { it.values.sum() == 10_000 } ?: DefaultCasinoOdds
            CasinoOdds(stake, fluent, odds, state?.optInt("jackpotDays", 30) ?: 30)
            Column(Modifier.fillMaxWidth().nxSegment(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (NX.nexus) NexusButton(
                    AppLang.t("Крутить на $stake ${daysWord(stake)}", "Spin for $stake ${daysWord(stake)}"), null, Modifier.fillMaxWidth(),
                    enabled = canPlay && stake in stakes || loading, busy = spinning || loading,
                ) { spin() }
                else Button(
                    onClick = { spin() },
                    enabled = canPlay && !spinning && stake in stakes,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = if (fluent) nxButtonShape(18.dp) else RoundedCornerShape(percent = 50),
                    colors = if (m3) ButtonDefaults.buttonColors(containerColor = NX.md3.primary, contentColor = NX.md3.onPrimary)
                    else ButtonDefaults.buttonColors(containerColor = NX.accent, contentColor = NX.onAccent),
                ) {
                    if (spinning || loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = androidx.compose.material3.LocalContentColor.current)
                    else Text(AppLang.t("Крутить на $stake ${daysWord(stake)}", "Spin for $stake ${daysWord(stake)}"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                val info = when {
                    loading -> null
                    tgId <= 0 -> AppLang.t("Казино доступно аккаунтам с Telegram", "Casino needs a Telegram-linked account")
                    state == null -> reasonText(null, 0)
                    !canPlay -> reasonText(state?.optString("reason"), state?.optLong("nextAt") ?: 0L)
                    else -> buildString {
                        val left = state!!.optInt("leftDays")
                        append(AppLang.t("На подписке $left ${daysWord(left)}", "$left ${daysWord(left)} left"))
                        val reset = state!!.optLong("nextAt")
                        if (reset > 0) append(AppLang.t(" · крутки обновятся ", " · spins reset ") + SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(reset)))
                    }
                }
                // the line is always there (empty while loading) so the section never changes height
                Text(info ?: "", color = NX.muted, fontSize = 12.sp, textAlign = TextAlign.Center, minLines = 1, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun PayRow(symbol: Int, name: String, win: String, chance: String, color: Color) {
    val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.width(if (largeText) 60.dp else 66.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (symbol >= 0) repeat(3) { Icon(Symbols[symbol].first, null, tint = Symbols[symbol].second, modifier = Modifier.size(if (largeText) 15.dp else 18.dp)) }
            else Text(AppLang.t("прочие", "other"), fontSize = if (largeText) 11.sp else 12.sp, color = NX.muted)
        }
        Text(name, fontSize = 13.sp, color = NX.text, modifier = Modifier.weight(1f))
        Text(win, fontSize = if (largeText) 12.sp else 13.sp, fontWeight = FontWeight.SemiBold, color = color)
        Text(chance, fontSize = 12.sp, color = NX.muted, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
    }
}

/** One reel: [pos] in symbol units, the strip wraps every 6 symbols. */
@Composable
private fun Reel(pos: Float, modifier: Modifier) {
    val itemH = 64.dp
    Box(
        modifier
            .height(itemH)
            .clip(RoundedCornerShape(18.dp))
            .background(
                when (NX.style) {
                    net.nexus.app.data.DesignStyle.MATERIAL3 -> NX.md3.surfaceContainerLow
                    net.nexus.app.data.DesignStyle.LIQUID_GLASS -> Glass.fill(NX.isLightTheme, 2)
                    else -> NX.chip
                }
            )
            .then(if (NX.style == net.nexus.app.data.DesignStyle.MATERIAL3) Modifier else Modifier.nxBorder(RoundedCornerShape(18.dp), 0.8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val base = floor(pos).toInt()
        val frac = pos - base
        for (k in -1..1) {
            val idx = (((base + k) % 6) + 6) % 6
            val (icon, tint) = Symbols[idx]
            Icon(
                icon, contentDescription = null, tint = tint,
                modifier = Modifier.size(34.dp).graphicsLayer {
                    // symbols move down as pos grows
                    translationY = (k - frac) * -itemH.toPx() * -1f
                    alpha = (1f - kotlin.math.abs(k - frac) * 0.85f).coerceIn(0f, 1f)
                },
            )
        }
    }
}

internal val DefaultCasinoOdds = mapOf("jackpot" to 100, "x5" to 300, "x3" to 1000, "x2" to 1600, "x1" to 3000, "lose" to 4000)

@Composable
internal fun CasinoOdds(stake: Int, fluent: Boolean, odds: Map<String, Int> = DefaultCasinoOdds, jackpot: Int = 30) {
    // Net change in subscription days. Odds and the jackpot come from the server (casino-config.json).
    fun pct(o: String): String {
        val v = (odds[o] ?: 0) / 100.0
        val s = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString().trimEnd('0')
        return (if (AppLang.isRu()) s.replace('.', ',') else s) + "%"
    }
    Column(
        Modifier.fillMaxWidth()
            .then(if (fluent) Modifier.clip(RoundedCornerShape(18.dp)).background(NX.chip.copy(alpha = 0.5f)).padding(horizontal = 14.dp, vertical = 10.dp) else Modifier.nxSegment()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PayRow(4, AppLang.t("Джекпот", "Jackpot"), "+$jackpot ${daysWord(jackpot)}", pct("jackpot"), NX.yellow)
        PayRow(3, "x5", "+${stake * 4} ${daysWord(stake * 4)}", pct("x5"), NX.green)
        PayRow(2, "x3", "+${stake * 2} ${daysWord(stake * 2)}", pct("x3"), NX.green)
        PayRow(1, "x2", "+$stake ${daysWord(stake)}", pct("x2"), NX.green)
        PayRow(0, AppLang.t("Возврат", "Refund"), AppLang.t("ставка цела", "stake kept"), pct("x1"), NX.text)
        PayRow(-1, AppLang.t("Мимо", "Miss"), "−$stake ${daysWord(stake)}", pct("lose"), NX.red)
    }
}
