package net.nexus.app.ui

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import net.nexus.app.R
import net.nexus.app.auth.TelegramUser

/**
 * Market rarities. Prices are subscription hours and must match the server (nexus-app/lib/catSkins.ts):
 * a case costs [value], a skin of that rarity sells for 40% of it, buying one skin directly costs [buy].
 * [odds] are the case's drop chances in percent.
 */
internal enum class Rarity(
    val id: String, val ru: String, val en: String, val ruMany: String, val enMany: String,
    val color: Color, val caseArt: Int,
) {
    COMMON("common", "Обычный", "Common", "Обычные", "Common", Color(0xFFB8BCC6), R.drawable.cat_case_common),
    RARE("rare", "Редкий", "Rare", "Редкие", "Rare", Color(0xFF6FD39A), R.drawable.cat_case_rare),
    SUPER("super", "Суперредкий", "Super rare", "Суперредкие", "Super rare", Color(0xFF6AA8FF), R.drawable.cat_case_super),
    EPIC("epic", "Эпический", "Epic", "Эпические", "Epic", Color(0xFFB98CFF), R.drawable.cat_case_epic),
    LEGEND("legend", "Легендарный", "Legendary", "Легендарные", "Legendary", Color(0xFFFFA15C), R.drawable.cat_case_legend),
    MYTHIC("mythic", "Мифический", "Mythic", "Мифические", "Mythic", Color(0xFFFF5F7A), R.drawable.cat_case_mythic);

    val title get() = AppLang.t(ru, en)
    val many get() = AppLang.t(ruMany, enMany)
    /** Case price, hours (server settings). */
    val value get() = CatCatalog.current.value(this)
    val buy get() = CatCatalog.current.buy(this)
    val sell get() = CatCatalog.current.sell(this)
    /** Skins in the shop (retired ones are left out). */
    val skins get() = CatSkin.entries.filter { it.rarity == this && !it.hidden }
    /** Drop chances in percent, rarities with a zero chance left out. */
    val odds: List<Pair<Rarity, Float>> get() = CatCatalog.current.odds(this)

    companion object { fun of(id: String) = entries.find { it.id == id } }
}

/**
 * A skin. The list, rarities, names and phrases come from the server ([CatCatalog]); these 28 are built in
 * (art in the APK) and are used until the server answers or when it is unreachable.
 * Equal by [id]: a pick saved yesterday is the same skin as today's catalog entry.
 */
internal class CatSkin(
    val id: String, val rarity: Rarity, val ru: String, val en: String,
    private val ruLines: List<String>, private val enLines: List<String>,
    /** Built-in art, 0 when the art comes from the server ([artFile]). */
    val art: Int, val artFile: java.io.File? = null, val hidden: Boolean = false,
) {
    val title get() = AppLang.t(ru, en)
    val base get() = id == CatCatalog.BASE
    val buyHours get() = CatCatalog.current.buy(rarity)
    val sellHours get() = rarity.sell

    fun phrases(russian: Boolean): List<String> = (if (russian) ruLines else enLines).ifEmpty { if (russian) ruLines + enLines else enLines + ruLines }
        .ifEmpty { listOf("Мур?") }

    override fun equals(other: Any?) = other is CatSkin && other.id == id
    override fun hashCode() = id.hashCode()
    override fun toString() = id

    companion object {
        val PLAIN = CatSkin("plain", Rarity.COMMON, "Обычный", "Classic",
            listOf("Я не кнопка!", "Где морковка?", "Мур?", "Чур, я на крыше!"),
            listOf("Not a button!", "Any carrots?", "Purr?", "Dibs on the roof!"), R.drawable.cat_plain)
        val NEXUS = CatSkin("nexus", Rarity.COMMON, "NEXUS", "NEXUS",
            listOf("Уши ловят сигнал", "Пинг — мяу!", "Я в тоннеле!", "Поймал пакет!"),
            listOf("Ears online!", "Ping meow!", "In the tunnel!", "Packet caught!"), R.drawable.cat_nexus)
        val BEE = CatSkin("bee", Rarity.COMMON, "Пчёлка", "Bee",
            listOf("Жжжмур!", "Где тут мёд?", "Опылю всё!", "Не жалю, честно"),
            listOf("Bzzz-purr!", "Where’s the honey?", "Pollen time!", "I don’t sting"), R.drawable.cat_bee)
        val FROG = CatSkin("frog", Rarity.COMMON, "Лягушка", "Frog",
            listOf("Ква-мяу!", "Где моё болото?", "Прыг-скок!", "Поцелуешь?"),
            listOf("Ribbit-meow!", "Where’s my pond?", "Hop hop!", "Kiss me?"), R.drawable.cat_frog)
        val STRAWBERRY = CatSkin("strawberry", Rarity.COMMON, "Клубничка", "Strawberry",
            listOf("Я сладкий!", "Не ешь меня!", "Со сливками?", "Ягодный режим"),
            listOf("So sweet!", "Don’t eat me!", "With cream?", "Berry mode"), R.drawable.cat_strawberry)
        val LOAF = CatSkin("loaf", Rarity.COMMON, "Батон", "Loaf",
            listOf("Я свежий!", "Хрусь!", "Не режь меня!", "Пахну булкой"),
            listOf("Freshly baked!", "Crunch!", "Don’t slice me!", "I smell of bread"), R.drawable.cat_loaf)
        val ARMY = CatSkin("army", Rarity.RARE, "Армейский", "Soldier",
            listOf("Уши по стойке!", "Служу морковке!", "Есть, тащить!", "Отбой!"),
            listOf("Ears up!", "Carrot patrol!", "Yes, sir!", "Lights out!"), R.drawable.cat_army)
        val SANTA = CatSkin("santa", Rarity.RARE, "Дед Мороз", "Santa",
            listOf("Мешок не трогай!", "Где мои сани?", "Мур-мур-муроз!", "Снег заказан!"),
            listOf("Paws off my bag!", "Where’s my sleigh?", "Ho ho meow!", "Let it snow!"), R.drawable.cat_santa)
        val COWBOY = CatSkin("cowboy", Rarity.RARE, "Ковбой", "Cowboy",
            listOf("Йи-ха!", "Тут мой салун", "Руки вверх, мяу!", "Где мой конь?"),
            listOf("Yee-haw!", "My saloon now", "Paws up, partner!", "Where’s my horse?"), R.drawable.cat_cowboy)
        val PIRATE = CatSkin("pirate", Rarity.RARE, "Пират", "Pirate",
            listOf("Йо-хо-мяу!", "Где сундук?", "Свистать всех!", "Сокровища мои!"),
            listOf("Yo-ho-meow!", "Where’s the chest?", "All hands!", "My treasure!"), R.drawable.cat_pirate)
        val DINO = CatSkin("dino", Rarity.RARE, "Динозаврик", "Dino",
            listOf("Р-р-р... мяу", "Я древний!", "Где метеорит?", "Хвост длиннее!"),
            listOf("Rawr... meow", "I’m ancient!", "Meteor incoming?", "Longer tail!"), R.drawable.cat_dino)
        val MAFIA = CatSkin("mafia", Rarity.RARE, "Мафия", "Mafioso",
            listOf("Есть предложение", "Морковку — мне", "Это семейное", "Без глупостей"),
            listOf("An offer for you", "Carrots to me", "It’s family", "No funny stuff"), R.drawable.cat_mafia)
        val SAKURA = CatSkin("sakura", Rarity.SUPER, "Сакура", "Sakura",
            listOf("Весна пришла!", "Лепестки летят", "Ня!", "Цвету и пахну"),
            listOf("Spring is here!", "Petals flying", "Nya!", "In full bloom"), R.drawable.cat_sakura)
        val NINJA = CatSkin("ninja", Rarity.SUPER, "Ниндзя", "Ninja",
            listOf("Ты меня не видел", "Тсс...", "Скрытный режим", "Я уже за тобой"),
            listOf("You never saw me", "Shh...", "Stealth mode", "Right behind you"), R.drawable.cat_ninja)
        val VAMPIRE = CatSkin("vampire", Rarity.SUPER, "Вампир", "Vampire",
            listOf("Я не кусаюсь", "Солнце, уйди!", "Морковный сок?", "Сплю днём"),
            listOf("I don’t bite", "Sun, go away!", "Carrot juice?", "Napping by day"), R.drawable.cat_vampire)
        val MILLIONAIRE = CatSkin("millionaire", Rarity.SUPER, "Миллионер", "Millionaire",
            listOf("Сдачи не надо", "Куплю всё!", "Мур-мур, $", "Я инвестор"),
            listOf("Keep the change", "I’ll buy it all!", "Purr-r-ofit", "I’m an investor"), R.drawable.cat_millionaire)
        val KING = CatSkin("king", Rarity.EPIC, "Королевский", "Royal",
            listOf("Корону поправь!", "Несу величие!", "Где мой трон?", "Казнить будильник!"),
            listOf("Fix my crown!", "Your Meowjesty!", "Where’s my throne?", "Banish the alarm!"), R.drawable.cat_king)
        val SPACE = CatSkin("space", Rarity.EPIC, "Космонавт", "Astronaut",
            listOf("Земля, я Кусь!", "Поехали!", "Где гравитация?", "Вышел на орбиту!"),
            listOf("Earth, it’s Meow!", "Lift-off!", "Gravity, hello?", "In orbit!"), R.drawable.cat_space)
        val SAMURAI = CatSkin("samurai", Rarity.EPIC, "Самурай", "Samurai",
            listOf("Путь морковки", "Честь и уши!", "Хай!", "Мой меч остр"),
            listOf("Way of the carrot", "Honour and ears!", "Hai!", "Sharp blade"), R.drawable.cat_samurai)
        val WIZARD = CatSkin("wizard", Rarity.EPIC, "Маг", "Wizard",
            listOf("Абра-кадабр-мяу!", "Колдую пинг", "Где мой посох?", "Сейчас исчезну"),
            listOf("Abracadameow!", "Casting ping", "Where’s my staff?", "Poof, I’m gone"), R.drawable.cat_wizard)
        val CYBORG = CatSkin("cyborg", Rarity.EPIC, "Киборг", "Cyborg",
            listOf("Загрузка: 100%", "Бип-буп-мяу", "Я из будущего", "Обновляюсь..."),
            listOf("Loading: 100%", "Beep-boop-meow", "From the future", "Updating..."), R.drawable.cat_cyborg)
        val ANGEL = CatSkin("angel", Rarity.LEGEND, "Ангел", "Angel",
            listOf("Мир вам!", "Нимб не трогай", "Я на облачке", "Добро пожаловать"),
            listOf("Peace to you!", "Mind the halo", "On cloud nine", "Welcome!"), R.drawable.cat_angel)
        val DEMON = CatSkin("demon", Rarity.LEGEND, "Демон", "Demon",
            listOf("Хе-хе-хе...", "Тут жарковато", "Подпиши тут", "Я не злой"),
            listOf("Heh heh heh...", "Bit hot in here", "Sign right here", "I’m not evil"), R.drawable.cat_demon)
        val ICE = CatSkin("ice", Rarity.LEGEND, "Ледяной", "Frost",
            listOf("Брр!", "Остынь!", "Я ледышка", "Не растопи"),
            listOf("Brrr!", "Chill out!", "Ice cube mode", "Don’t melt me"), R.drawable.cat_ice)
        val FIRE = CatSkin("fire", Rarity.LEGEND, "Огненный", "Blaze",
            listOf("Горячо!", "Я в огне!", "Не тушить!", "Пш-ш-ш!"),
            listOf("Hot hot hot!", "I’m on fire!", "Don’t put me out!", "Sizzle!"), R.drawable.cat_fire)
        val GALAXY = CatSkin("galaxy", Rarity.MYTHIC, "Галактика", "Galaxy",
            listOf("Я вся вселенная", "Звёзды мои", "Летим к Марсу?", "Бесконечность!"),
            listOf("I am the universe", "Stars are mine", "Off to Mars?", "To infinity!"), R.drawable.cat_galaxy)
        val FAT = CatSkin("fat", Rarity.MYTHIC, "Толстый", "Chonky",
            listOf("Я на массе!", "Обед уже был?", "Это всё шерсть!", "Можно добавки?"),
            listOf("I’m bulking!", "Lunch yet?", "It’s all fluff!", "Seconds, please!"), R.drawable.cat_fat)
        val ECLIPSE = CatSkin("eclipse", Rarity.MYTHIC, "Затмение", "Eclipse",
            listOf("Тьма и свет", "Солнце скрыто", "Я — затмение", "Смотри, не ослепни"),
            listOf("Dark and light", "Sun’s hiding", "I am the eclipse", "Don’t stare!"), R.drawable.cat_eclipse)

        val bundled = listOf(PLAIN, NEXUS, BEE, FROG, STRAWBERRY, LOAF, ARMY, SANTA, COWBOY, PIRATE, DINO, MAFIA, SAKURA, NINJA, VAMPIRE, MILLIONAIRE, KING, SPACE, SAMURAI, WIZARD, CYBORG, ANGEL, DEMON, ICE, FIRE, GALAXY, FAT, ECLIPSE)

        /** The live catalog (server settings, or the built-in list). */
        val entries: List<CatSkin> get() = CatCatalog.current.skins
    }
}

/** "2 дня 5 ч" / "2 days 5 h". */
internal fun catHours(hours: Int): String {
    val d = hours / 24
    val h = hours % 24
    val ru = AppLang.isRu()
    val days = when {
        d == 0 -> ""
        ru -> "$d " + when {
            d % 10 == 1 && d % 100 != 11 -> "день"
            d % 10 in 2..4 && d % 100 !in 12..14 -> "дня"
            else -> "дней"
        }
        else -> if (d == 1) "1 day" else "$d days"
    }
    val rest = if (h == 0) "" else if (ru) "$h ч" else "$h h"
    return listOf(days, rest).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { if (ru) "0 ч" else "0 h" }
}

/** "2 д 5 ч" / "2d 5h", for small cards. */
internal fun catHoursShort(hours: Int): String {
    val d = hours / 24
    val h = hours % 24
    val ru = AppLang.isRu()
    return listOfNotNull(
        if (d > 0) (if (ru) "$d д" else "${d}d") else null,
        if (h > 0) (if (ru) "$h ч" else "${h}h") else null,
    ).joinToString(" ").ifEmpty { "0" }
}

internal const val MAX_CATS = 6
/** How often a waiting cat-rabbit swaps in when more are picked than run. */
internal const val ROTATE_MS = 9_000L

internal data class CatPack(
    val count: Int = 3,
    val size: Int = 1,
    val level: Int = 3,
    val speech: Int = 1,
    val selected: List<CatSkin> = listOf(CatSkin.PLAIN),
) {
    val speed get() = when (level) { 1 -> .35f; 2 -> .65f; 4 -> 1.65f; 5 -> 2.6f; else -> 1f }
    val sizeDp get() = when (size) { 0 -> 36f; 2 -> 68f; else -> 50f }

    // Any number of skins can be chosen; only [count] cat-rabbits run.
    fun normalized(owned: Set<CatSkin>): CatPack {
        val valid = selected.distinct().filter { it.base || it in owned }.map { CatCatalog.find(it.id) ?: it }
        return copy(count = count.coerceIn(1, MAX_CATS), size = size.coerceIn(0, 2), level = level.coerceIn(1, 5),
            speech = speech.coerceIn(0, 2), selected = valid.ifEmpty { listOf(CatSkin.PLAIN) })
    }

    /** Adding a skin also adds a runner (up to [MAX_CATS]) so the new one shows up at once. */
    fun toggle(skin: CatSkin): CatPack = when {
        skin !in selected -> copy(selected = selected + skin, count = minOf(MAX_CATS, maxOf(count, selected.size + 1)))
        selected.size > 1 -> copy(selected = selected - skin)
        else -> this
    }

    /**
     * Who runs: every pick cycles while there is room. With more picks than runners a window of
     * [count] slides over them by [shift] (the newest first), so everyone gets a turn.
     */
    fun runners(shift: Int = 0): List<CatSkin> {
        val n = count.coerceIn(1, MAX_CATS)
        if (selected.size <= n) return List(n) { selected[it % selected.size] }
        val start = selected.size - n + shift
        return List(n) { selected[(start + it).mod(selected.size)] }
    }
}

// Local preferences and an offline copy of the collection, isolated per signed-in account.
// Prices, drops and actual grants are decided exclusively by the authenticated shop endpoint.
internal class CatPreferences(ctx: Context, user: TelegramUser) {
    private val key = if (user.telegramId > 0) "tg_${user.telegramId}" else
        "site_" + java.security.MessageDigest.getInstance("SHA-256")
            .digest(user.appToken.ifBlank { user.cleanUsername }.toByteArray()).joinToString("") { "%02x".format(it) }
    private val prefs = ctx.applicationContext.getSharedPreferences("cats_$key", Context.MODE_PRIVATE)
    private fun skins(key: String) = prefs.getString(key, "").orEmpty().split(",").mapNotNull { id -> CatCatalog.find(id) }

    var shopVisible by mutableStateOf(false)
    var owned by mutableStateOf(skins("owned").toSet() + CatSkin.PLAIN)
        private set
    var pack by mutableStateOf(CatPack(prefs.getInt("count", 3), prefs.getInt("size", 1),
        prefs.getInt("level", 3), prefs.getInt("speech", 1), skins("mix")).normalized(owned))
        private set

    fun update(next: CatPack) {
        pack = next.normalized(owned)
        prefs.edit().putInt("count", pack.count).putInt("size", pack.size).putInt("level", pack.level)
            .putInt("speech", pack.speech).putString("mix", pack.selected.joinToString(",") { it.id }).apply()
    }

    fun sync(skins: Set<CatSkin>) {
        owned = skins + CatSkin.PLAIN
        prefs.edit().putString("owned", owned.joinToString(",") { it.id }).apply()
        update(pack)
    }
}

internal val LocalCats = staticCompositionLocalOf<CatPreferences?> { null }
