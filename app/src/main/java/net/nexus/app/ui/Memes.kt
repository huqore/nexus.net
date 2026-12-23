package net.nexus.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.PI
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import kotlinx.coroutines.delay
import net.nexus.app.R
import net.nexus.app.data.HapticIntensity
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * "Мемасики" (Settings): joke features.
 *  - cat-rabbits running around the screen (persisted toggle);
 *  - lags mode: choppy frames, freezes, delayed / doubled touches, a fake "not responding" (persisted);
 *  - crumble: the home and servers screens fall apart; only 3 s of hard shaking (or an app restart)
 *    puts them back. In memory only, on purpose.
 */
object Memes {
    var cats by mutableStateOf(false); private set
    var lags by mutableStateOf(false); private set
    /** "Slop design": the whole app dressed as a generic AI-made app, whatever style/theme is set. */
    var slop by mutableStateOf(false); private set
    /** "Australia": the whole interface upside down (touches still land where they look). */
    var flipped by mutableStateOf(false); private set
    /** Crumbled until shaken back or the process restarts. */
    var crumbled by mutableStateOf(false); private set
    /** Strong-shake progress 0..1 while crumbled (shared by both screens). */
    var shakeProgress by mutableFloatStateOf(0f)
    internal val worlds = HashMap<String, CrumbleWorld>()

    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("memes", Context.MODE_PRIVATE)
        prefs = p
        cats = p.getBoolean("cats", false)
        lags = p.getBoolean("lags", false)
        slop = p.getBoolean("slop", false)
        flipped = p.getBoolean("flipped", false)
    }

    fun updateCats(v: Boolean) { cats = v; prefs?.edit()?.putBoolean("cats", v)?.apply() }
    fun updateLags(v: Boolean) { lags = v; prefs?.edit()?.putBoolean("lags", v)?.apply() }
    fun updateSlop(v: Boolean) { slop = v; prefs?.edit()?.putBoolean("slop", v)?.apply() }
    fun updateFlipped(v: Boolean) { flipped = v; prefs?.edit()?.putBoolean("flipped", v)?.apply() }

    fun crumble() { worlds.clear(); shakeProgress = 0f; crumbled = true }
    fun assemble() { crumbled = false; shakeProgress = 0f; worlds.clear() }
}

// ------------------------------------------------------------------------------------------ cat-rabbits

/** Where the tab bar sits on screen (root px), reported by [FloatingNavBar] for the cat-rabbits. */
object DockBounds {
    @Volatile var rect = androidx.compose.ui.geometry.Rect.Zero
}

fun Modifier.dockBounds(): Modifier = tapShield().onGloballyPositioned { DockBounds.rect = it.boundsInRoot() }

private enum class CatMode { RUN, THINK, AIR, HELD }

private class Runner(first: CatSkin, val side: Boolean, val sizeDp: Float, firstLines: List<String>) {
    /** Changes when more skins are picked than run: they take turns. */
    var skin by mutableStateOf(first)
    var lines = firstLines
    var x = 0f; var y = 0f            // centre x and feet y, root px
    var vx = 0f; var vy = 0f
    var mode = CatMode.THINK
    var onDock = false
    var landingOnDock: Boolean? = null
    /** Came from the floor: drawn behind the tab bar until it lands on top of it. */
    var behind = true
    var tx = 0f; var speed = 0f
    var think = Random.nextFloat() * 1.2f
    var hopPh = Random.nextFloat(); var hopRate = 3f; var hopH = 0f; var hop = 0f
    var dir = 1f; var turn = 1f
    var rot = 0f; var vrot = 0f
    var say by mutableStateOf<String?>(null)
    var sayT = 0f
    var quietFor = 6f + Random.nextFloat() * 14f // seconds until it may chat again
    var thrown = false
    /** False while it is behind the tab bar: then it takes no touches, so the bar's buttons work. */
    var touchable by mutableStateOf(true)
}

private val pokePhrases = listOf(
    "Эй!", "Ай!", "Не трогай!", "Мяу?!", "Щекотно!", "Кусь!", "Отстань!", "Пфф!", "Ну хватит!", "Я занят!", "Мур?", "За что?!",
    "Я не кнопка!", "Только не за уши!", "А погладить?", "Сам ты тык!", "Я почти уснул!", "Лапы вверх!",
)
private val heldPhrases = listOf(
    "Пусти!", "Куда несёшь?", "Высоко!", "Мяу!", "Аккуратнее!",
    "Вижу свой дом!", "Уши по ветру!", "Ещё кружок!", "На ручки!", "А где пол?", "Сажай у домика!",
)
private val idlePhrases = listOf(
    "Скучно...", "Как быстро!", "Пинг огонь", "Летим через Финляндию", "Где мой мегабит?",
    "Скорость норм", "Белые списки? Пфф", "Я в VPN", "Кто тут лагает?", "Мур, туннель",
    "Германия, жди", "Подключаюсь...", "Ого, 5 мс", "Сервер, не спи",
    "Кто съел курсор?", "Где морковка?", "Пойду будить остальных", "Чур, я на крыше!",
    "Уши ловят сигнал", "Тут тепло", "Бегом за клубком!", "Я тут главный кот",
)

/** Measure displacement from the last tick, so tiny finger movements never build up a buzz. */
internal class CatDragTicks(private val stepPx: Float) {
    private var anchor = Offset.Zero
    private var lastTick = 0L

    fun start(x: Float, y: Float, nowMs: Long) {
        anchor = Offset(x, y)
        lastTick = nowMs
    }

    fun moved(x: Float, y: Float, nowMs: Long): Boolean {
        if (nowMs - lastTick < 80 || (Offset(x, y) - anchor).getDistanceSquared() < stepPx * stepPx) return false
        start(x, y, nowMs)
        return true
    }
}

/** Registered only while cats are visible and the app is in the foreground. */
@Composable
internal fun CatShakeEffect(scatter: () -> Unit) {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return
    val context = LocalContext.current
    val onShake by rememberUpdatedState(scatter)
    LifecycleResumeEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val detector = CatShakeDetector(sensor?.type == Sensor.TYPE_LINEAR_ACCELERATION)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val a = event.values
                if (detector.sample(event.timestamp / 1_000_000L, a[0], a[1], a[2])) onShake()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onPauseOrDispose { manager?.unregisterListener(listener) }
    }
}

/**
 * Up to six cat-rabbits living around the tab bar: each hops for a second or two, stops for a
 * moment to think (sometimes says something), then hops on, jumps up onto the bar or down from it.
 * On the floor they run behind the bar, never over its buttons. Grab one to carry it and let go to
 * throw it; a tap startles it. Everything moves in the draw/layout phase: no recomposition per frame.
 */
@Composable
internal fun CatRabbitsOverlay(haptics: HapticIntensity, pack: CatPack = CatPack()) {
    val context = LocalContext.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val d = LocalDensity.current
        val den = d.density
        val wPx = with(d) { maxWidth.toPx() }
        val hPx = with(d) { maxHeight.toPx() }
        val navInset = WindowInsets.navigationBars.getBottom(d).toFloat()
        val g = 2000f * den
        var frame by remember { mutableLongStateOf(0L) }
        val ru = AppLang.isRu()
        val runners = remember(pack, ru, wPx, hPx) {
            pack.runners().mapIndexed { i, skin ->
                Runner(skin, i % 2 == 0, pack.sizeDp, skin.phrases(ru)).apply {
                    x = -1f
                    if (pack.speech == 2) quietFor *= .3f
                }
            }
        }
        // More picks than runners: every few seconds one runner hands over to a skin that is not out yet.
        LaunchedEffect(runners) {
            if (pack.selected.size <= runners.size) return@LaunchedEffect
            while (true) {
                kotlinx.coroutines.delay(ROTATE_MS)
                val out = runners.map { it.skin }.toSet()
                val next = pack.selected.filter { it !in out }.randomOrNull() ?: continue
                runners.random().apply { skin = next; lines = next.phrases(ru) }
            }
        }

        fun floorY(): Float {
            val dock = DockBounds.rect
            val base = hPx - navInset - 4f * den
            return if (dock.isEmpty) base else maxOf(base, dock.bottom - 2f * den)
        }

        fun dockSpan(r: Runner): ClosedFloatingPointRange<Float>? {
            val dock = DockBounds.rect
            if (dock.isEmpty || dock.top < hPx * 0.4f) return null
            val m = 20f * den + r.sizeDp * den * 0.3f
            return if (dock.width > 2 * m) (dock.left + m)..(dock.right - m) else null
        }

        fun speak(r: Runner, list: List<String>, t: Float = 1.6f) {
            if (pack.speech == 0) return
            val common = when {
                ru -> list
                list === pokePhrases -> listOf("Hey!", "It tickles!", "Paws up!", "Not the ears!", "I was asleep!")
                list === heldPhrases -> listOf("Put me down!", "So high!", "Where to?", "One more ride!", "Wheee!")
                else -> listOf("Who ate my cursor?", "Follow the yarn!", "Time for a nap!", "I live here now!")
            }
            r.say = if (Random.nextBoolean()) r.lines.random() else common.random()
            r.sayT = t
        }

        fun jumpTo(r: Runner, tx: Float, ty: Float, flight: Float) {
            r.tx = tx
            r.landingOnDock = ty != floorY()
            r.vx = (tx - r.x) / flight
            r.vy = (ty - r.y) / flight - 0.5f * g * flight
            r.mode = CatMode.AIR
            r.thrown = false
            if (abs(tx - r.x) > 4f) r.dir = if (tx > r.x) 1f else -1f
        }

        // Reuse storage between decisions. Nothing along the route blocks another cat.
        val stops = remember(runners) { FloatArray(runners.size) }

        fun decide(r: Runner) {
            val diameter = r.sizeDp * den
            val half = diameter / 2f
            val span = dockSpan(r)
            val dock = DockBounds.rect
            if (span == null) r.onDock = false
            val hidden = !r.onDock && r.x > dock.left && r.x < dock.right
            val jump = span != null && Random.nextFloat() < when {
                hidden -> .78f
                r.onDock -> .27f
                else -> .38f
            }
            val top = if (jump) !r.onDock else r.onDock
            // The floor is continuous, including the entire area behind the navigation bar.
            val low = if (top && span != null) span.start else half
            val high = maxOf(low, if (top && span != null) span.endInclusive else wPx - half)
            var count = 0
            for (other in runners) {
                if (other === r || other.x < 0f || other.mode == CatMode.HELD) continue
                val lane = if (other.mode == CatMode.AIR) other.landingOnDock else other.onDock
                if (lane == top) stops[count++] = if (other.mode == CatMode.THINK) other.x else other.tx
            }
            r.speed = (30f + Random.nextFloat() * 28f) * den * pack.speed
            val goal = if (jump) {
                low + Random.nextFloat() * (high - low)
            } else {
                val reach = maxOf(.75f * diameter, r.speed * (1f + Random.nextFloat()))
                val step = if (Random.nextBoolean()) reach else -reach
                val direct = (r.x + step).coerceIn(low, high)
                if (abs(direct - r.x) < .65f * diameter) r.x - step else direct
            }
            val target = catDestination(low, high, r.x, goal, diameter, stops, count, walking = !jump)
            if (jump) {
                r.behind = true
                r.onDock = false
                jumpTo(r, target, if (top) dock.top else floorY(), .55f + Random.nextFloat() * .14f)
                return
            }
            r.tx = target
            r.hopRate = (1.9f + Random.nextFloat() * 0.7f) * pack.speed
            r.hopH = diameter * (0.12f + Random.nextFloat() * 0.1f)
            r.mode = CatMode.RUN
        }

        CatShakeEffect {
            // Different arcs and landing spots, even when all six start in the same corner.
            val start = Random.nextInt(runners.size)
            runners.forEachIndexed { index, r ->
                if (r.mode == CatMode.HELD || r.x < 0f) return@forEachIndexed
                val diameter = r.sizeDp * den
                r.y -= r.hop
                r.hop = 0f
                val rise = minOf(hPx * (.23f + .32f * Random.nextFloat()), (r.y - diameter).coerceAtLeast(0f))
                r.vy = -sqrt(2f * g * rise)
                val flight = (-r.vy + sqrt(r.vy * r.vy + 2f * g * (floorY() - r.y).coerceAtLeast(0f))) / g
                val slot = (start + index) % runners.size
                val goal = catStart(slot, runners.size, wPx, diameter)
                val jitter = (Random.nextFloat() - .5f) * diameter
                r.vx = (goal + jitter - r.x) / flight.coerceAtLeast(.3f)
                r.vrot = (if (Random.nextBoolean()) 1f else -1f) * (110f + Random.nextFloat() * 210f)
                r.mode = CatMode.AIR
                r.landingOnDock = null
                r.thrown = false
                r.onDock = false
                r.behind = true
            }
        }

        fun land(r: Runner, onDock: Boolean, y: Float) {
            r.landingOnDock = null
            r.y = y; r.onDock = onDock
            r.rot = ((r.rot % 360f + 540f) % 360f) - 180f
            r.behind = !onDock
            if (r.thrown && abs(r.vy) > 900f * den) { r.vy = -r.vy * 0.3f; r.vx *= 0.6f; r.y -= 1f; return }
            r.vx = 0f; r.vy = 0f; r.vrot = 0f
            r.mode = CatMode.THINK
            r.think = if (r.thrown) 0.6f else 0.3f
            if (r.thrown) speak(r, pokePhrases, 1.2f)
            r.thrown = false
        }

        LaunchedEffect(runners) {
            var last = 0L
            while (true) {
                val now = withFrameNanos { it }
                // walking keeps the common beat; carried and flying cats follow every frame
                if (runners.none { it.mode == CatMode.HELD || it.mode == CatMode.AIR } && !NexusClock.due(now)) continue
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.05f) // frame times can step back (rotation, resume)
                last = now
                for ((index, r) in runners.withIndex()) {
                    val half = r.sizeDp * den / 2f
                    if (r.x < 0f) {
                        r.x = catStart(index, runners.size, wPx, 2 * half)
                        val span = dockSpan(r)
                        val dock = DockBounds.rect
                        r.onDock = span != null && r.x > dock.left && r.x < dock.right
                        if (r.onDock && span != null && span.start <= span.endInclusive) r.x = r.x.coerceIn(span.start, span.endInclusive)
                        r.behind = !r.onDock
                        r.y = if (r.onDock) dock.top else floorY()
                    }
                    r.turn += (r.dir - r.turn) * (dt * 10f).coerceAtMost(1f)
                    if (r.sayT > 0f) { r.sayT -= dt; if (r.sayT <= 0f) r.say = null }
                    r.quietFor -= dt
                    val dk = DockBounds.rect
                    val hidden = r.behind && r.mode != CatMode.HELD && !dk.isEmpty &&
                        r.x + half > dk.left && r.x - half < dk.right && r.y - r.hop > dk.top
                    if (r.touchable == hidden) r.touchable = !hidden
                    when (r.mode) {
                        CatMode.HELD -> {}
                        CatMode.THINK -> {
                            r.hop = 0f
                            r.rot += (0f - r.rot) * (dt * 8f).coerceAtMost(1f)
                            // the surface may have moved (bar resized, rotated screen)
                            r.y = if (r.onDock && !DockBounds.rect.isEmpty) DockBounds.rect.top else floorY()
                            r.think -= dt * pack.speed
                            if (r.think <= 0f) {
                                // now and then, not all the time: at most once in ~20-40 s per cat
                                if (pack.speech != 0 && !hidden && r.quietFor <= 0f && Random.nextFloat() < 0.3f && runners.none { it.say != null }) {
                                    speak(r, idlePhrases, 2.2f)
                                    r.quietFor = (20f + Random.nextFloat() * 20f) * if (pack.speech == 2) .25f else 1f
                                }
                                decide(r)
                            }
                        }
                        CatMode.RUN -> {
                            r.rot += (0f - r.rot) * (dt * 8f).coerceAtMost(1f)
                            val dx = r.tx - r.x
                            if (abs(dx) > 1.5f) r.dir = if (dx > 0) 1f else -1f
                            val stepMax = abs(r.speed * dt); r.x += dx.coerceIn(-stepMax, stepMax)
                            r.hopPh += dt * r.hopRate
                            r.hop = abs(sin(r.hopPh * PI.toFloat())) * r.hopH
                            r.y = if (r.onDock && !DockBounds.rect.isEmpty) DockBounds.rect.top else floorY()
                            if (r.onDock && (dk.isEmpty || r.x < dk.left || r.x > dk.right)) { r.mode = CatMode.AIR; r.vx = r.dir * r.speed; r.vy = 0f; r.onDock = false; r.behind = true }
                            else if (abs(r.tx - r.x) <= 1.5f) {
                                // arrived: a short stop to think it over
                                r.hop = 0f; r.mode = CatMode.THINK
                                r.think = 0.35f + if (Random.nextFloat() < 0.4f) 0.4f + Random.nextFloat() * 1.4f else 0f
                            }
                        }
                        CatMode.AIR -> {
                            r.hop = 0f
                            val prevY = r.y
                            r.vy += g * dt
                            r.x += r.vx * dt; r.y += r.vy * dt
                            r.rot += r.vrot * dt
                            if (r.x < half) { r.x = half; r.vx = abs(r.vx) * 0.5f }
                            if (r.x > wPx - half) { r.x = wPx - half; r.vx = -abs(r.vx) * 0.5f }
                            if (r.y - 2 * half < 0f) { r.y = 2 * half; r.vy = abs(r.vy) * 0.3f }
                            if (r.vy > 0f) {
                                val dock = DockBounds.rect
                                val overDock = r.landingOnDock != false && !dock.isEmpty && dock.top >= hPx * .4f &&
                                    r.x >= dock.left + half * .5f && r.x <= dock.right - half * .5f
                                when {
                                    overDock && prevY <= dock.top + 1f && r.y >= dock.top -> land(r, true, dock.top)
                                    r.y >= floorY() -> land(r, false, floorY())
                                }
                            }
                        }
                    }
                }
                frame = now
            }
        }

        val dockR = with(d) { 28.dp.toPx() }
        runners.forEach { r ->
            val sizePx = r.sizeDp * den
            val clip = remember(r) { androidx.compose.ui.graphics.Path() }
            Box(
                Modifier
                    .offset { frame; IntOffset((r.x - sizePx / 2f).toInt(), (r.y - sizePx - r.hop).toInt()) }
                    .size(r.sizeDp.dp)
                    .then(if (!r.touchable) Modifier else Modifier.pointerInput(r, haptics) {
                        detectTapGestures(onPress = {
                            HapticManager.trigger(context, haptics, HapticType.CLICK)
                        }) {
                            if (r.mode == CatMode.HELD) return@detectTapGestures
                            r.landingOnDock = null
                            // startled: a jump on the spot, a squeak, then it bolts
                            speak(r, pokePhrases, 1.4f)
                            r.vx = (Random.nextFloat() - 0.5f) * 160f * den
                            r.vy = -sqrt(2f * g * sizePx * 1.4f)
                            r.vrot = (Random.nextFloat() - 0.5f) * 500f
                            r.mode = CatMode.AIR
                        }
                    }.pointerInput(r, haptics, wPx, hPx, den) {
                        var lastT = 0L
                        val ticks = CatDragTicks(24.dp.toPx())
                        detectDragGestures(
                            onDragStart = {
                                r.landingOnDock = null
                                r.mode = CatMode.HELD; r.behind = false; r.onDock = false
                                r.vx = 0f; r.vy = 0f; r.hop = 0f
                                lastT = System.nanoTime()
                                ticks.start(r.x, r.y, lastT / 1_000_000L)
                                speak(r, heldPhrases, 1.2f)
                            },
                            onDrag = { ch, drag ->
                                ch.consume()
                                val t = System.nanoTime()
                                val dts = ((t - lastT) / 1e9f).coerceAtLeast(0.004f)
                                lastT = t
                                r.x = (r.x + drag.x).coerceIn(sizePx / 2f, maxOf(sizePx / 2f, wPx - sizePx / 2f))
                                r.y = (r.y + drag.y).coerceIn(sizePx, maxOf(sizePx, hPx))
                                if (ticks.moved(r.x, r.y, t / 1_000_000L)) {
                                    HapticManager.trigger(context, haptics, HapticType.TICK)
                                }
                                r.vx = r.vx * 0.5f + drag.x / dts * 0.5f
                                r.vy = r.vy * 0.5f + drag.y / dts * 0.5f
                                r.rot = (r.vx / den * 0.02f).coerceIn(-25f, 25f)
                                if (abs(drag.x) > 1f) r.dir = if (drag.x > 0) 1f else -1f
                            },
                            onDragEnd = {
                                // let go: it flies on with the hand's speed
                                r.vx = r.vx.coerceIn(-3000f * den, 3000f * den)
                                r.vy = r.vy.coerceIn(-3000f * den, 3000f * den)
                                r.vrot = r.vx / den * 0.25f
                                r.thrown = true
                                // let go below the bar's top: it falls behind the bar, not over the buttons
                                r.behind = !DockBounds.rect.isEmpty && r.y > DockBounds.rect.top
                                r.mode = CatMode.AIR
                            },
                            onDragCancel = { r.thrown = true; r.mode = CatMode.AIR },
                        )
                    })
                    .drawWithContent {
                        frame
                        val dock = DockBounds.rect
                        if (r.behind && r.mode != CatMode.HELD && !dock.isEmpty && r.y - r.hop > dock.top) {
                            // behind the bar: whatever overlaps it is hidden, so the buttons stay clear
                            val ox = r.x - sizePx / 2f; val oy = r.y - sizePx - r.hop
                            val rad = minOf(dock.height / 2f, dockR)
                            clip.apply {
                                reset()
                                addRoundRect(androidx.compose.ui.geometry.RoundRect(
                                    dock.left - ox, dock.top - oy, dock.right - ox, dock.bottom - oy, rad, rad,
                                ))
                            }
                            clipPath(clip, androidx.compose.ui.graphics.ClipOp.Difference) {
                                this@drawWithContent.drawContent()
                            }
                        } else drawContent()
                    }
                    .graphicsLayer {
                        frame
                        scaleX = r.turn
                        val lean = if (r.mode == CatMode.RUN) sin(r.hopPh * PI.toFloat() * 2f) * 6f else 0f
                        rotationZ = r.rot + lean
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, if (r.mode == CatMode.AIR || r.mode == CatMode.HELD) 0.5f else 1f)
                    },
            ) {
                Image(skinPainter(r.skin), null, Modifier.fillMaxSize(),
                    alignment = if (r.side) Alignment.CenterStart else Alignment.CenterEnd, contentScale = ContentScale.Crop)
            }
            val say = r.say
            if (say != null) {
                Text(
                    say,
                    color = Color.Black,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .offset { frame; IntOffset((r.x).toInt(), (r.y - sizePx - r.hop - 26f * den).toInt()) }
                        .graphicsLayer {
                            frame
                            alpha = (r.sayT / 0.25f).coerceIn(0f, 1f)
                            translationX = (r.x - size.width / 2f).coerceIn(0f, (wPx - size.width).coerceAtLeast(0f)) - r.x
                        }
                        .background(Color.White, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------------------ crumble

/**
 * One UI element that came loose: its layout box ([home]) and a rigid body of exactly that size
 * that falls, collides with the other elements and the screen edges, slides and tips over.
 */
internal class Body(id: Int) {
    val phys = PhysBody(id)
    var home: androidx.compose.ui.geometry.Rect? = null
    var held = false
    private var started = false
    /** On screen right now (a list row scrolled away or a hidden element must not collide). */
    var attached = false
    /** Just created: gets nudged inside the walls once before its first step. */
    var fresh = true

    /**
     * New layout box (text that changed width, a timer ticking). The element must not move on screen
     * because of it: the body keeps its place, only its size follows the box.
     */
    fun rehome(r: androidx.compose.ui.geometry.Rect) {
        home = r
        attached = true
        phys.setBox(r.width, r.height)
        if (held) phys.freeze()
        if (!started) {
            started = true
            phys.px = r.center.x; phys.py = r.center.y
            phys.vx = (Random.nextFloat() - 0.5f) * 220f
            phys.vy = -Random.nextFloat() * 150f
            phys.w = (Random.nextFloat() - 0.5f) * 2.4f
        }
    }

    val ready get() = started && attached && home != null
    /** Offset from the layout box and the angle in degrees, for the graphics layer. */
    val dx get() = phys.px - (home?.center?.x ?: phys.px)
    val dy get() = phys.py - (home?.center?.y ?: phys.py)
    val shown get() = Math.toDegrees(phys.ang.toDouble()).toFloat()
}

/** Elements of one screen as rigid bodies in a box the size of the screen (above the tab bar). */
internal class CrumbleWorld {
    val bodies = HashMap<Int, Body>()
    var bounds = androidx.compose.ui.geometry.Rect.Zero
    var gathering = 0f
    var frame by mutableLongStateOf(0L)
    private val world = PhysWorld()
    private var nextId = 1

    fun body(key: Int): Body = bodies.getOrPut(key) { Body(nextId++) }

    fun kick(power: Float) {
        for (b in bodies.values) if (b.ready && !b.held) {
            b.phys.vy = -power * (0.4f + Random.nextFloat() * 0.8f)
            b.phys.vx += (Random.nextFloat() - 0.5f) * power * 0.7f
            b.phys.w += (Random.nextFloat() - 0.5f) * 6f
        }
    }

    fun step(dt: Float, g: Float) {
        if (bounds.width <= 0f) return
        // the pile lies on the tab bar, not behind it
        val dock = DockBounds.rect
        val floor = if (!dock.isEmpty && dock.top > bounds.top + bounds.height * 0.5f) minOf(bounds.bottom, dock.top) else bounds.bottom
        world.setBounds(bounds.left, bounds.top, bounds.right, floor)
        // bodies whose element is on screen take part
        world.bodies.clear()
        for (b in bodies.values) if (b.ready) {
            if (b.fresh) {
                // an element born below the floor (a list row under the tab bar) starts just above it
                b.fresh = false
                val p = b.phys
                p.px = p.px.coerceIn(bounds.left + p.hw, maxOf(bounds.left + p.hw, bounds.right - p.hw))
                p.py = p.py.coerceIn(bounds.top + p.hh, maxOf(bounds.top + p.hh, floor - p.hh - 1f))
            }
            world.bodies += b.phys
        }
        world.step(dt, g)
    }
}

private val LocalCrumbleWorld = androidx.compose.runtime.staticCompositionLocalOf<CrumbleWorld?> { null }

/**
 * An element that falls off its place while the interface is crumbled (it stays live: buttons
 * still work wherever they landed). Put it on leaf elements, not on their parents too.
 */
fun Modifier.crumbly(): Modifier = composed {
    val world = LocalCrumbleWorld.current
    if (world == null || !Memes.crumbled) return@composed this
    val key = androidx.compose.runtime.currentCompositeKeyHash
    val body = remember(world) { world.body(key) }
    androidx.compose.runtime.DisposableEffect(body) { onDispose { body.attached = false; body.held = false; body.phys.unfreeze() } }
    this
        // outside the layer: the layout box, not where the element has fallen to
        .onGloballyPositioned { c -> body.rehome(c.boundsInRoot()) }
        .graphicsLayer {
            world.frame
            val k = world.gathering.let { it * it * (3f - 2f * it) }
            translationX = body.dx * (1f - k)
            translationY = body.dy * (1f - k)
            rotationZ = body.shown * (1f - k)
            if (body.held) { scaleX = 1.03f; scaleY = 1.03f } else { scaleX = 1f; scaleY = 1f }
        }
        // grab it: drag it about, twist it (two fingers, or swing it with one), let go to throw it
        .pointerInput(world) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var moved = 0f
                var vx = 0f; var vy = 0f; var vr = 0f
                var lastT = down.uptimeMillis
                while (true) {
                    val ev = awaitPointerEvent()
                    val pressed = ev.changes.filter { it.pressed }
                    if (pressed.isEmpty()) break
                    val pan = ev.calculatePan()
                    val twist = if (pressed.size > 1) ev.calculateRotation() else 0f
                    // local (rotated) delta back to screen space
                    val a = body.phys.ang.toDouble()
                    val sx = (pan.x * kotlin.math.cos(a) - pan.y * kotlin.math.sin(a)).toFloat()
                    val sy = (pan.x * kotlin.math.sin(a) + pan.y * kotlin.math.cos(a)).toFloat()
                    moved += abs(sx) + abs(sy) + abs(twist) * 3f
                    if (moved > viewConfiguration.touchSlop) {
                        // held: the body becomes kinematic (infinite mass), so it shoves the others aside
                        if (!body.held) { body.held = true; body.phys.freeze() }
                        val swing = if (pressed.size == 1) sx * 0.12f else 0f
                        body.phys.px += sx; body.phys.py += sy
                        body.phys.ang += Math.toRadians((twist + swing).toDouble()).toFloat()
                        val t = ev.changes.first().uptimeMillis
                        val dts = ((t - lastT).coerceAtLeast(1L)) / 1000f
                        lastT = t
                        vx = vx * 0.6f + sx / dts * 0.4f; vy = vy * 0.6f + sy / dts * 0.4f; vr = vr * 0.6f + (twist + swing) / dts * 0.4f
                        body.phys.vx = vx; body.phys.vy = vy; body.phys.w = Math.toRadians(vr.toDouble()).toFloat()
                        ev.changes.forEach { it.consume() }
                    }
                }
                if (body.held) {
                    body.held = false
                    body.phys.unfreeze()
                    body.phys.vx = vx.coerceIn(-4000f, 4000f); body.phys.vy = vy.coerceIn(-4000f, 4000f)
                    body.phys.w = Math.toRadians(vr.coerceIn(-900f, 900f).toDouble()).toFloat()
                }
            }
        }
}

/**
 * Hosts one screen's crumble world: shaking throws the loose elements about, 3 s of hard shaking
 * (or an app restart) puts everything back.
 */
@Composable
fun Crumbleable(id: String, content: @Composable () -> Unit) {
    if (!Memes.crumbled) { content(); return }
    val world = remember(id) { Memes.worlds.getOrPut(id) { CrumbleWorld() } }
    val ctx = LocalContext.current
    val d = LocalDensity.current
    val g = with(d) { 900.dp.toPx() }
    val strong = remember { floatArrayOf(0f) }
    DisposableEffect(world) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val acc = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val linear = acc?.type == Sensor.TYPE_LINEAR_ACCELERATION
        var lastKick = 0L
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val (x, y, z) = Triple(e.values[0], e.values[1], e.values[2])
                val m = sqrt(x * x + y * y + z * z) - if (linear) 0f else 9.81f
                val now = System.currentTimeMillis()
                if (m > 14f) lastStrong = now
                // Only a real shake throws things about: walking, tapping or turning the phone in the
                // hand (2-6 m/s2) used to kick the whole pile, so it never stayed where it was put.
                if (m > 9f && now - lastKick > 220) {
                    lastKick = now
                    world.kick(with(d) { (30.dp.toPx() + (m - 9f) * 45f).coerceAtMost(2400f) })
                }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (acc != null) sm.registerListener(l, acc, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(l) }
    }
    LaunchedEffect(world) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.04f)
                last = now
                val since = (System.currentTimeMillis() - lastStrong) / 1000f
                if (since < 0.35f) strong[0] += dt else if (since > 0.9f) strong[0] = (strong[0] - dt * 1.5f).coerceAtLeast(0f)
                Memes.shakeProgress = (strong[0] / 3f).coerceIn(0f, 1f)
                if (strong[0] >= 3f && world.gathering == 0f) world.gathering = 0.0001f
                if (world.gathering > 0f) {
                    world.gathering = (world.gathering + dt / 0.7f).coerceAtMost(1f)
                    if (world.gathering >= 1f) Memes.assemble()
                } else world.step(dt, g)
                world.frame = now
            }
        }
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned { world.bounds = it.boundsInRoot() }) {
        androidx.compose.runtime.CompositionLocalProvider(LocalCrumbleWorld provides world) { content() }
        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp, start = 48.dp, end = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(AppLang.t("Тряси телефон сильнее, чтобы собрать", "Shake the phone hard to put it back"), color = NX.text, fontSize = 13.sp)
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(5.dp).background(NX.chip, RoundedCornerShape(3.dp))) {
                Box(Modifier.fillMaxWidth(Memes.shakeProgress.coerceAtLeast(0.001f)).height(5.dp).background(NX.accent, RoundedCornerShape(3.dp)))
            }
        }
    }
}

private var lastStrong = 0L

// ------------------------------------------------------------------------------------------ lags

/** Choppy frames, freezes and the fake "not responding" dialog while lags mode is on. */
@Composable
fun LagsOverlay(onCloseApp: () -> Unit) {
    if (!Memes.lags) return
    val d = LocalDensity.current
    var fakeAnr by remember { mutableStateOf(false) }
    // freezes: the main thread really stops for a moment
    LaunchedEffect(Unit) {
        while (true) {
            delay(4000L + Random.nextLong(9000L))
            Thread.sleep(200L + Random.nextLong(800L))
        }
    }
    // choppy: every frame the main thread stalls, so animations jump instead of gliding (~8-12 fps)
    DisposableEffect(Unit) {
        val ch = android.view.Choreographer.getInstance()
        var on = true
        val cb = object : android.view.Choreographer.FrameCallback {
            override fun doFrame(t: Long) {
                if (!on) return
                Thread.sleep(70L + Random.nextLong(50L))
                ch.postFrameCallback(this)
            }
        }
        ch.postFrameCallback(cb)
        onDispose { on = false; ch.removeFrameCallback(cb) }
    }
    // fake ANR every minute or two
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L + Random.nextLong(90_000L))
            fakeAnr = true
        }
    }
    if (fakeAnr) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(AppLang.t("Приложение NEXUS.net не отвечает", "NEXUS.net isn't responding")) },
            confirmButton = { TextButton(onClick = { fakeAnr = false }) { Text(AppLang.t("Подождать", "Wait")) } },
            dismissButton = { TextButton(onClick = { fakeAnr = false; onCloseApp() }) { Text(AppLang.t("Закрыть приложение", "Close app")) } },
        )
    }
}

/**
 * Touch lag for the activity: each gesture is delayed by 0.12-0.45 s, and now and then a tap is
 * delivered twice. Call from dispatchTouchEvent; returns true when it took the event.
 */
object TouchLag {
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var replaying = false
    private var delayMs = 0L

    fun intercept(ev: android.view.MotionEvent, deliver: (android.view.MotionEvent) -> Boolean): Boolean {
        if (!Memes.lags || replaying) return false
        if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) delayMs = 120L + Random.nextLong(330L)
        val copy = android.view.MotionEvent.obtain(ev)
        val twice = ev.actionMasked == android.view.MotionEvent.ACTION_UP && Random.nextFloat() < 0.12f
        val downX = ev.x; val downY = ev.y
        handler.postDelayed({
            replaying = true
            runCatching { deliver(copy) }
            replaying = false
            copy.recycle()
            if (twice) handler.postDelayed({
                val t = android.os.SystemClock.uptimeMillis()
                val dn = android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, downX, downY, 0)
                val up = android.view.MotionEvent.obtain(t, t + 40, android.view.MotionEvent.ACTION_UP, downX, downY, 0)
                replaying = true
                runCatching { deliver(dn); deliver(up) }
                replaying = false
                dn.recycle(); up.recycle()
            }, 90L)
        }, delayMs)
        return true
    }
}
