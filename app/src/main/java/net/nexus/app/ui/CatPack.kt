package net.nexus.app.ui

import android.content.Context
import androidx.compose.runtime.*
import net.nexus.app.R
import net.nexus.app.auth.TelegramUser

internal enum class CatSkin(val id: String, val art: Int, val days: Int, val ru: String, val en: String) {
    PLAIN("plain", R.drawable.catrabbit_plain, 0, "Обычный", "Classic"),
    NEXUS("nexus", R.drawable.catrabbit_violet, 1, "NEXUS", "NEXUS"),
    ARMY("army", R.drawable.catrabbit_army, 2, "Армейский", "Soldier"),
    SANTA("santa", R.drawable.catrabbit_dedmoroz, 3, "Дед Мороз", "Santa"),
    SPACE("space", R.drawable.catrabbit_cosmo, 4, "Космонавт", "Astronaut"),
    FAT("fat", R.drawable.catrabbit_chonky, 5, "Толстый", "Chonky"),
    KING("king", R.drawable.catrabbit_royal, 7, "Королевский", "Royal");

    val title get() = AppLang.t(ru, en)
    val price get() = when (days) {
        0 -> AppLang.t("Бесплатно", "Free")
        1 -> AppLang.t("1 день", "1 day")
        in 2..4 -> AppLang.t("$days дня", "$days days")
        else -> AppLang.t("$days дней", "$days days")
    }

    fun phrases(russian: Boolean): List<String> = when (this) {
        PLAIN -> if (russian) listOf("Я не кнопка!", "Где морковка?", "Мур?", "Чур, я на крыше!")
            else listOf("Not a button!", "Any carrots?", "Purr?", "Dibs on the roof!")
        NEXUS -> if (russian) listOf("Уши ловят сигнал", "Пинг — мяу!", "Я в тоннеле!", "Поймал пакет!")
            else listOf("Ears online!", "Ping meow!", "In the tunnel!", "Packet caught!")
        ARMY -> if (russian) listOf("Уши по стойке!", "Служу морковке!", "Есть, тащить!", "Отбой!")
            else listOf("Ears up!", "Carrot patrol!", "Yes, sir!", "Lights out!")
        SANTA -> if (russian) listOf("Мешок не трогай!", "Где мои сани?", "Мур-мур-муроз!", "Снег заказан!")
            else listOf("Paws off my bag!", "Where’s my sleigh?", "Ho ho meow!", "Let it snow!")
        SPACE -> if (russian) listOf("Земля, я Кусь!", "Поехали!", "Где гравитация?", "Вышел на орбиту!")
            else listOf("Earth, it’s Meow!", "Lift-off!", "Gravity, hello?", "In orbit!")
        FAT -> if (russian) listOf("Я на массе!", "Обед уже был?", "Это всё шерсть!", "Можно добавки?")
            else listOf("I’m bulking!", "Lunch yet?", "It’s all fluff!", "Seconds, please!")
        KING -> if (russian) listOf("Корону поправь!", "Несу величие!", "Где мой трон?", "Казнить будильник!")
            else listOf("Fix my crown!", "Your Meowjesty!", "Where’s my throne?", "Banish the alarm!")
    }
}

internal const val MAX_CATS = 6

internal data class CatPack(
    val count: Int = MAX_CATS,
    val size: Int = 1,
    val level: Int = 3,
    val speech: Int = 1,
    val selected: List<CatSkin> = listOf(CatSkin.PLAIN),
) {
    val speed get() = when (level) { 1 -> .35f; 2 -> .65f; 4 -> 1.65f; 5 -> 2.6f; else -> 1f }
    val sizeDp get() = when (size) { 0 -> 36f; 2 -> 68f; else -> 50f }

    // Every selected skin appears at least once. Reducing the count keeps the first N picks.
    fun normalized(owned: Set<CatSkin>): CatPack {
        val n = count.coerceIn(1, MAX_CATS)
        val valid = selected.distinct().filter { it == CatSkin.PLAIN || it in owned }.take(n)
        return copy(count = n, size = size.coerceIn(0, 2), level = level.coerceIn(1, 5),
            speech = speech.coerceIn(0, 2), selected = valid.ifEmpty { listOf(CatSkin.PLAIN) })
    }

    fun toggle(skin: CatSkin): CatPack {
        val next = when {
            skin !in selected && selected.size < MAX_CATS -> selected + skin
            skin in selected && selected.size > 1 -> selected - skin
            else -> selected
        }
        return copy(count = maxOf(count, next.size), selected = next)
    }

    fun runners() = List(count.coerceIn(1, MAX_CATS)) { selected[it % selected.size] }
}

// Local preferences and an offline copy of permanent purchases, isolated per signed-in account.
// Pricing and actual grants are decided exclusively by the authenticated shop endpoint.
internal class CatPreferences(ctx: Context, user: TelegramUser) {
    private val key = if (user.telegramId > 0) "tg_${user.telegramId}" else
        "site_" + java.security.MessageDigest.getInstance("SHA-256")
            .digest(user.appToken.ifBlank { user.cleanUsername }.toByteArray()).joinToString("") { "%02x".format(it) }
    private val prefs = ctx.applicationContext.getSharedPreferences("cats_$key", Context.MODE_PRIVATE)
    private fun skins(key: String) = prefs.getString(key, "").orEmpty().split(",").mapNotNull { id ->
        CatSkin.entries.find { it.id == id }
    }

    var shopVisible by mutableStateOf(false)
    var owned by mutableStateOf(skins("owned").toSet() + CatSkin.PLAIN)
        private set
    var pack by mutableStateOf(CatPack(prefs.getInt("count", MAX_CATS), prefs.getInt("size", 1),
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
