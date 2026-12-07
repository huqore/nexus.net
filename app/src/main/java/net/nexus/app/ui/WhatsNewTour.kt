package net.nexus.app.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * One-time 5.0 guide: where things are and what each setting does. Shown once after sign-in to
 * everyone on 5.0 (new installs see it after the sign-in screen), skippable, never again after.
 * Drawn in Material 3 whatever style the app is in; every page has a small live mock of the real UI.
 */
object WhatsNew {
    private const val VERSION = "5.0.0-guide" // bumped once: testers saw the first draft
    private const val PREFS = "whats_new"
    private const val KEY = "seen"

    fun shouldShow(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) != VERSION

    fun markSeen(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, VERSION).apply()
    }
}

private class Tip(val icon: ImageVector?, val num: String?, val title: String, val text: String)

private class GuidePage(val title: String, val body: String, val tips: List<Tip>, val mock: @Composable () -> Unit)

private fun t(ru: String, en: String) = AppLang.t(ru, en)

private fun guidePages(): List<GuidePage> = listOf(
    GuidePage(
        t("Добро пожаловать в NEXUS.net 5.0", "Welcome to NEXUS.net 5.0"),
        t("Приложение нарисовано заново. Короткая инструкция: где что находится и что за что отвечает. Меньше минуты.",
            "The app has been redrawn. A short guide to where things are and what each setting does. Under a minute."),
        emptyList(),
    ) { MockHome(animate = false) },
    GuidePage(
        t("Главная", "Home"),
        t("Здесь подключение и всё о текущей сессии.", "Connecting, and everything about the current session."),
        listOf(
            Tip(Icons.Filled.PowerSettingsNew, null, t("Кнопка в центре", "The button in the middle"), t("Включает и выключает VPN", "Turns the VPN on and off")),
            Tip(Icons.Filled.Public, null, t("Карточка сервера", "Server card"), t("Какой сервер выбран. Нажми, чтобы открыть список серверов", "The selected server. Tap it to open the server list")),
            Tip(Icons.Filled.BarChart, null, t("Скорость и пинг", "Speed and ping"), t("Нажми на «Скорость», чтобы замерить её прямо сейчас", "Tap Speed to measure it right now")),
            Tip(Icons.Filled.Home, null, t("Нижняя панель", "Bottom bar"), t("Главная, Серверы и Настройки", "Home, Servers and Settings")),
        ),
    ) { MockHome(animate = true) },
    GuidePage(
        t("Серверы", "Servers"),
        t("Выбери, через какую страну идёт интернет. Отмеченный сервер используется при подключении.", "Pick the country your traffic goes through. The checked server is used when you connect."),
        listOf(
            Tip(Icons.Filled.Wifi, null, t("Wi-Fi (домашняя сеть)", "Wi-Fi (home network)"), t("Обычные серверы для Wi-Fi и домашнего интернета", "Regular servers for Wi-Fi and home internet")),
            Tip(Icons.Filled.Shield, null, t("WL Bypass (мобильная сеть)", "WL Bypass (mobile network)"), t("Для мобильного интернета, когда оператор пускает только по белым спискам", "For mobile data when the carrier only allows whitelisted sites")),
            Tip(Icons.Filled.Bolt, null, t("Автовыбор", "Auto-select"), t("Сам берёт самый быстрый сервер для твоей сети", "Picks the fastest server for your network by itself")),
            Tip(Icons.Filled.Refresh, null, t("Тест пинга", "Ping test"), t("Замеряет задержку всех серверов. Чем меньше число, тем быстрее", "Measures every server's delay. The lower, the faster")),
            Tip(Icons.Filled.AutoAwesome, null, t("Вкладки AI и Игры", "AI and Games tabs"), t("Серверы, где работают нейросети, и серверы с низким пингом для игр", "Servers where AI services work, and low-ping servers for games")),
        ),
    ) { MockServers() },
    GuidePage(
        t("Настройки → Подключение", "Settings → Connection"),
        t("Как именно работает VPN.", "How exactly the VPN works."),
        listOf(
            Tip(Icons.AutoMirrored.Filled.CallSplit, null, t("Раздельное туннелирование", "Split tunnelling"), t("Какие приложения идут через VPN, а какие напрямую", "Which apps go through the VPN and which go direct")),
            Tip(Icons.Filled.Public, null, t("Российские приложения без VPN", "Russian apps without VPN"), t("Банки, Госуслуги и маркетплейсы работают напрямую", "Banks, Gosuslugi and marketplaces go direct")),
            Tip(Icons.Filled.Lock, null, "Kill Switch", t("Если VPN оборвётся, интернет блокируется, и ничего не утечёт", "If the VPN drops, the internet is blocked so nothing leaks")),
            Tip(Icons.Filled.PlayArrow, null, t("Подключаться при запуске", "Connect on launch"), t("VPN включается сам, когда открываешь приложение", "The VPN turns on by itself when you open the app")),
            Tip(Icons.Filled.Block, null, t("Блокировка рекламы", "Ad blocking"), t("Режет баннеры и трекеры через AdGuard DNS", "Cuts banners and trackers via AdGuard DNS")),
        ),
    ) { MockSwitches() },
    GuidePage(
        t("Настройки → Внешний вид", "Settings → Appearance"),
        t("Приложение можно сделать под себя.", "Make the app your own."),
        listOf(
            Tip(Icons.Filled.Style, null, t("Стиль оформления", "Design style"), t("Material 3, Liquid Glass или Fluent: у каждого свои формы и анимации", "Material 3, Liquid Glass or Fluent, each with its own shapes and motion")),
            Tip(Icons.Filled.Palette, null, t("Цветовая схема", "Colour scheme"), t("Готовые темы или своя: цвет, фон, частицы, эффекты", "Ready themes or your own: colour, background, particles, effects")),
            Tip(Icons.Filled.Interests, null, t("Форма кнопки", "Button shape"), t("«Живая» форма меняется сама", "The Live shape changes by itself")),
            Tip(Icons.Filled.Apps, null, t("Иконка приложения", "App icon"), t("Другая иконка на рабочем столе", "A different icon on the home screen")),
        ),
    ) { MockStyles() },
    GuidePage(
        t("Виджеты", "Widgets"),
        t("Подключайся, не открывая приложение.", "Connect without opening the app."),
        listOf(
            Tip(null, "1", t("Зажми пустое место на рабочем столе", "Long-press an empty spot on the home screen"), t("Откроется меню рабочего стола", "The home screen menu opens")),
            Tip(null, "2", t("Виджеты → NEXUS.net", "Widgets → NEXUS.net"), t("Перетащи виджет на экран", "Drag a widget onto the screen")),
            Tip(null, "3", t("Растяни под себя", "Resize it"), t("От кнопки 1×1 до панели с таймером, сменой сервера и автовыбором", "From a 1×1 button to a panel with a timer, next server and auto-select")),
        ),
    ) { MockWidgets() },
    GuidePage(
        t("Готово", "All set"),
        t("Ещё пара мест, которые пригодятся.", "A couple more places worth knowing."),
        listOf(
            Tip(Icons.Filled.AccountCircle, null, t("Аккаунт и подписка", "Account and subscription"), t("Вверху настроек", "At the top of Settings")),
            Tip(Icons.AutoMirrored.Outlined.HelpOutline, null, t("Поддержка", "Support"), t("Настройки → Ссылки → Поддержка", "Settings → Links → Support")),
            Tip(Icons.Filled.Casino, null, t("Мемасики", "Memes"), t("Казино на дни подписки и пасхалки, Настройки → Мемасики", "A casino for subscription days and easter eggs, Settings → Memes")),
        ),
    ) { MockDone() },
)

@Composable
fun WhatsNewTour(onTick: () -> Unit, onDone: () -> Unit) {
    val md = NX.md3
    val pages = remember { guidePages() }
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
    var leaving by remember { mutableStateOf(false) }
    val exit = remember { Animatable(0f) }
    LaunchedEffect(leaving) { if (leaving) { exit.animateTo(1f, tween(300, easing = FastOutSlowInEasing)); onDone() } }
    fun finish() { if (!leaving) leaving = true }

    LaunchedEffect(pager) {
        var last = pager.currentPage
        snapshotFlow { pager.currentPage }.collect { if (it != last) { last = it; onTick() } }
    }
    BackHandler { if (pager.currentPage > 0) scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } else finish() }

    val progress by animateFloatAsState((pager.currentPage + 1f) / pages.size, spring(dampingRatio = 0.9f, stiffness = 300f), label = "guideProgress")
    val lastPage = pager.currentPage == pages.lastIndex

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                alpha = enter.value * (1f - exit.value)
                translationY = (1f - enter.value) * 48f + exit.value * 48f
            }
            .background(md.surface)
            .clickable(remember { MutableInteractionSource() }, indication = null) {}, // swallow touches to the app below
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    t("Шаг ${pager.currentPage + 1} из ${pages.size}", "Step ${pager.currentPage + 1} of ${pages.size}"),
                    color = md.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { finish() }, enabled = !lastPage) {
                    Text(if (lastPage) "" else t("Пропустить", "Skip"), color = md.primary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp).height(4.dp),
                color = md.primary, trackColor = md.secondaryContainer,
            )

            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i ->
                val off = (pager.currentPage - i) + pager.currentPageOffsetFraction
                val p = pages[i]
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)
                        // M3 shared-axis feel: the page drifts a little and fades as it leaves
                        .graphicsLayer { alpha = 1f - 0.6f * abs(off).coerceAtMost(1f) },
                ) {
                    Spacer(Modifier.height(20.dp))
                    Box(
                        Modifier.fillMaxWidth().height(232.dp).clip(RoundedCornerShape(28.dp)).background(md.surfaceContainer)
                            .graphicsLayer { translationX = off * size.width * 0.25f },
                        contentAlignment = Alignment.Center,
                    ) { p.mock() }
                    Spacer(Modifier.height(24.dp))
                    Text(p.title, color = md.onSurface, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Normal)
                    Spacer(Modifier.height(8.dp))
                    Text(p.body, color = md.onSurfaceVariant, fontSize = 16.sp, lineHeight = 24.sp)
                    if (p.tips.isNotEmpty()) Spacer(Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        p.tips.forEachIndexed { k, tip -> TipRow(tip, first = k == 0, last = k == p.tips.lastIndex) }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (pager.currentPage > 0) {
                    TextButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) {
                        Text(t("Назад", "Back"), color = md.primary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.weight(1f))
                val w by animateDpAsState(if (lastPage) 160.dp else 124.dp, spring(dampingRatio = 0.7f, stiffness = 500f), label = "guideBtn")
                Button(
                    onClick = { if (lastPage) finish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    modifier = Modifier.width(w).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = md.primary, contentColor = md.onPrimary),
                ) {
                    Text(if (lastPage) t("Начать", "Get started") else t("Дальше", "Next"), fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

/** M3 list item inside a segmented group: leading icon (or step number) in a tonal circle. */
@Composable
private fun TipRow(tip: Tip, first: Boolean, last: Boolean) {
    val md = NX.md3
    val shape = RoundedCornerShape(
        topStart = if (first) 20.dp else 4.dp, topEnd = if (first) 20.dp else 4.dp,
        bottomStart = if (last) 20.dp else 4.dp, bottomEnd = if (last) 20.dp else 4.dp,
    )
    Row(
        Modifier.fillMaxWidth().clip(shape).background(md.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(md.secondaryContainer), contentAlignment = Alignment.Center) {
            if (tip.icon != null) Icon(tip.icon, null, tint = md.onSecondaryContainer, modifier = Modifier.size(20.dp))
            else Text(tip.num.orEmpty(), color = md.onSecondaryContainer, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(tip.title, color = md.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp)
            Text(tip.text, color = md.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

// ---------------------------------------------------------------- live mocks of the real UI

/** Ticks every [ms]: drives the mocks' little demos (tap, select, toggle). */
@Composable
private fun rememberTicker(ms: Long): Int {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(ms) { while (true) { delay(ms); tick++ } }
    return tick
}

/** The power button with the "Live" shape: morphs through the shape cycle. */
@Composable
private fun LiveButton(size: Dp, fill: Color, iconTint: Color, icon: ImageVector = Icons.Filled.PowerSettingsNew) {
    val inf = rememberInfiniteTransition(label = "liveBtn")
    val n = ButtonShapes.LIVE_CYCLE.size
    val t by inf.animateFloat(0f, n.toFloat(), infiniteRepeatable(tween(n * 1800, easing = LinearEasing)), label = "liveT")
    val shapes = remember { ButtonShapes.LIVE_CYCLE.map { ButtonShapes.radii(it) } }
    val path = remember { Path() }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val i = t.toInt() % n
            val m = ((t - t.toInt() - 0.6f) / 0.4f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
            ButtonShapes.path(path, ButtonShapes.morph(shapes[i], shapes[(i + 1) % n], m), center.x, center.y, this.size.minDimension / 2f, rotation = t * 20f)
            drawPath(path, fill)
        }
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(size * 0.36f))
    }
}

@Composable
private fun MockServerPill(name: String, ping: String) {
    val md = NX.md3
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(md.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlagBox(name, size = 24.dp, circle = true)
        Spacer(Modifier.width(10.dp))
        Text(name, color = md.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(12.dp))
        Text(ping, color = md.onSurfaceVariant, fontSize = 13.sp)
    }
}

/** Home: the button switches on and off with a touch ripple, the status follows. */
@Composable
private fun MockHome(animate: Boolean) {
    val md = NX.md3
    val tick = if (animate) rememberTicker(1700) else 1
    val on = tick % 2 == 1
    val fill by animateColorAsState(if (on) md.primary else md.surfaceContainerHighest, tween(400), label = "mockFill")
    val tint by animateColorAsState(if (on) md.onPrimary else md.onSurfaceVariant, tween(400), label = "mockTint")
    val touch = remember { Animatable(1f) }
    LaunchedEffect(tick) { if (animate) { touch.snapTo(0f); touch.animateTo(1f, tween(600)) } }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (on) t("Подключено", "Connected") else t("Отключено", "Disconnected"),
            color = if (on) md.primary else md.onSurfaceVariant, fontSize = 15.sp, fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(12.dp))
        Box(contentAlignment = Alignment.Center) {
            LiveButton(108.dp, fill, tint)
            if (animate && touch.value < 1f) Box(
                Modifier.size((40 + 80 * touch.value).dp).clip(CircleShape)
                    .background(md.onSurface.copy(alpha = 0.18f * (1f - touch.value))),
            )
        }
        Spacer(Modifier.height(14.dp))
        MockServerPill(t("Германия", "Germany"), "115 ms")
    }
}

/** Servers: Auto + three rows, the selection walks down the list. */
@Composable
private fun MockServers() {
    val md = NX.md3
    val sel = rememberTicker(1400) % 3
    val rows = listOf(t("Германия", "Germany") to "115 ms", t("Финляндия", "Finland") to "91 ms", t("Германия LTE #1", "Germany LTE #1") to "79 ms")
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { i, (name, ping) ->
            val s = i == sel
            val bg by animateColorAsState(if (s) md.primaryContainer else md.surfaceContainerHigh, tween(250), label = "mockRow")
            val top = if (i == 0) 20.dp else 4.dp; val bottom = if (i == rows.lastIndex) 20.dp else 4.dp
            Row(
                Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
                    .background(bg).padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlagBox(name, size = 32.dp, circle = true)
                Spacer(Modifier.width(12.dp))
                Text(name, color = if (s) md.onPrimaryContainer else md.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ping, color = md.onSurfaceVariant, fontSize = 13.sp)
                RadioButton(selected = s, onClick = null, modifier = Modifier.size(40.dp), colors = RadioButtonDefaults.colors(selectedColor = md.primary, unselectedColor = md.onSurfaceVariant))
            }
        }
    }
}

/** Connection settings: real M3 switches flipping one after another. */
@Composable
private fun MockSwitches() {
    val md = NX.md3
    val tick = rememberTicker(900)
    val rows = listOf("Kill Switch", t("Российские приложения без VPN", "Russian apps without VPN"), t("Подключаться при запуске", "Connect on launch"))
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { i, title ->
            val on = Math.floorMod(tick - i, 6) < 3
            val top = if (i == 0) 20.dp else 4.dp; val bottom = if (i == rows.lastIndex) 20.dp else 4.dp
            Row(
                Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
                    .background(md.surfaceContainerHigh).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, color = md.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Switch(
                    checked = on, onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = md.onPrimary, checkedTrackColor = md.primary,
                        uncheckedThumbColor = md.outline, uncheckedTrackColor = md.surfaceContainerHighest, uncheckedBorderColor = md.outline,
                    ),
                )
            }
        }
    }
}

/** Appearance: the same little home screen redrawn in Material 3, Liquid Glass and Fluent in turn. */
@Composable
private fun MockStyles() {
    val md = NX.md3
    val style = rememberTicker(2200) % 3
    val names = listOf("Material 3", "Liquid Glass", "Fluent")
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Crossfade(style, Modifier.weight(1f).fillMaxWidth(), animationSpec = tween(450), label = "mockStyle") { s ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (s) {
                    0 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LiveButton(88.dp, md.primary, md.onPrimary)
                        Spacer(Modifier.height(12.dp))
                        MockServerPill(t("Финляндия", "Finland"), "91 ms")
                    }
                    1 -> Box(
                        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF1B2A6B), Color(0xFF6A2C8C), Color(0xFF0E5E7A)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(88.dp).clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.28f))))
                                    .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Filled.PowerSettingsNew, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f))
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FlagBox(t("Финляндия", "Finland"), size = 22.dp, circle = true)
                                Spacer(Modifier.width(8.dp))
                                Text(t("Финляндия", "Finland"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    else -> Box(Modifier.fillMaxSize().background(md.surfaceContainerLowest), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(88.dp).clip(CircleShape).background(md.surfaceContainerHigh)
                                    .border(2.dp, Brush.sweepGradient(listOf(md.primary, md.tertiary, md.primary)), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Filled.PowerSettingsNew, null, tint = md.primary, modifier = Modifier.size(32.dp)) }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                Modifier.clip(RoundedCornerShape(8.dp)).background(md.surfaceContainerHigh)
                                    .border(1.dp, md.outlineVariant, RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FlagBox(t("Финляндия", "Finland"), size = 22.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(t("Финляндия", "Finland"), color = md.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        // which style is on screen: an M3 segmented indicator
        Row(
            Modifier.padding(12.dp).fillMaxWidth().height(32.dp).clip(RoundedCornerShape(50)).border(1.dp, md.outline, RoundedCornerShape(50)),
        ) {
            names.forEachIndexed { i, n ->
                val bg by animateColorAsState(if (i == style) md.secondaryContainer else Color.Transparent, tween(300), label = "mockSeg")
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(md.outline))
                Box(Modifier.weight(1f).fillMaxHeight().background(bg), contentAlignment = Alignment.Center) {
                    Text(n, color = if (i == style) md.onSecondaryContainer else md.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

/** Widgets: a home-screen grid where the widget is stretched from 1x1 to a full panel. */
@Composable
private fun MockWidgets() {
    val md = NX.md3
    val inf = rememberInfiniteTransition(label = "mockWidgets")
    val t by inf.animateFloat(0f, 4f, infiniteRepeatable(tween(6400, easing = LinearEasing)), label = "mockWT")
    Canvas(Modifier.fillMaxSize().padding(20.dp)) {
        val cell = minOf(size.width / 4.6f, size.height / 3.6f)
        val gap = cell * 0.15f
        val ox = (size.width - (cell * 4 + gap * 3)) / 2f
        val oy = (size.height - (cell * 3 + gap * 2)) / 2f
        for (y in 0 until 3) for (x in 0 until 4) {
            drawRoundRect(md.surfaceContainerHighest, Offset(ox + x * (cell + gap) + cell * 0.2f, oy + y * (cell + gap) + cell * 0.2f), Size(cell * 0.6f, cell * 0.6f), CornerRadius(cell * 0.2f))
        }
        val sizes = listOf(1f to 1f, 2f to 1f, 4f to 1f, 4f to 2f)
        val i = t.toInt() % 4
        val e = ((t - t.toInt() - 0.65f) / 0.35f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        val (w0, h0) = sizes[i]; val (w1, h1) = sizes[(i + 1) % 4]
        val w = w0 + (w1 - w0) * e; val h = h0 + (h1 - h0) * e
        val pw = w * cell + (w - 1) * gap; val ph = h * cell + (h - 1) * gap
        val p = Offset(ox, oy)
        drawRoundRect(md.primaryContainer, p, Size(pw, ph), CornerRadius(cell * 0.3f))
        // power glyph
        val c = Offset(p.x + cell / 2f, p.y + cell / 2f); val r = cell * 0.18f
        drawArc(md.onPrimaryContainer, -60f, 300f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.28f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawLine(md.onPrimaryContainer, Offset(c.x, c.y - r * 1.2f), Offset(c.x, c.y - r * 0.1f), r * 0.28f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        val wide = ((w - 1.6f) / 0.4f).coerceIn(0f, 1f)
        if (wide > 0f) {
            drawRoundRect(md.onPrimaryContainer.copy(alpha = 0.9f * wide), Offset(p.x + cell * 1.05f, p.y + cell * 0.34f), Size(cell * 0.75f * wide, cell * 0.12f), CornerRadius(20f))
            drawRoundRect(md.onPrimaryContainer.copy(alpha = 0.5f * wide), Offset(p.x + cell * 1.05f, p.y + cell * 0.56f), Size(cell * 0.5f * wide, cell * 0.1f), CornerRadius(20f))
        }
        val full = ((w - 3.2f) / 0.8f).coerceIn(0f, 1f)
        if (full > 0f) for (k in 0 until 2) drawCircle(md.primary.copy(alpha = full), cell * 0.24f, Offset(p.x + pw - cell * (0.5f + k * 0.65f), p.y + cell / 2f))
    }
}

@Composable
private fun MockDone() {
    val md = NX.md3
    LiveButton(120.dp, md.primaryContainer, md.onPrimaryContainer, Icons.Filled.Check)
}
