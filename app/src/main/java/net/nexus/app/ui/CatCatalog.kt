package net.nexus.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.nexus.app.auth.TelegramAuthManager
import org.json.JSONObject
import java.io.File

/** Market settings: prices in hours, case odds in basis points, the skin list. Mirrors nexus-app/lib/catSkins.ts. */
internal class Catalog(
    val version: String,
    private val values: Map<Rarity, Int>,
    private val buys: Map<Rarity, Int>,
    private val sellShare: Double,
    val reserveHours: Int,
    private val cases: Map<Rarity, List<Pair<Rarity, Int>>>,
    val hero: List<CatSkin>,
    val skins: List<CatSkin>,
) {
    fun value(r: Rarity) = values[r] ?: 0
    fun buy(r: Rarity) = buys[r] ?: 0
    val sellPercent get() = (sellShare * 100).let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it) }
    fun sell(r: Rarity) = kotlin.math.floor(value(r) * sellShare + 1e-9).toInt()
    fun odds(r: Rarity) = cases[r].orEmpty().filter { it.second > 0 }.map { it.first to it.second / 100f }
}

internal object CatCatalog {
    const val BASE = "plain"
    private const val FILE = "cat-market.json"

    private val builtIn = Catalog(
        "built-in",
        Rarity.entries.zip(listOf(24, 48, 72, 96, 120, 120)).toMap(),
        Rarity.entries.zip(listOf(24, 72, 96, 120, 144, 168)).toMap(),
        0.4, 72,
        mapOf(
            Rarity.COMMON to listOf(Rarity.COMMON to 8000, Rarity.RARE to 1600, Rarity.SUPER to 350, Rarity.EPIC to 50),
            Rarity.RARE to listOf(Rarity.RARE to 7800, Rarity.SUPER to 1700, Rarity.EPIC to 400, Rarity.LEGEND to 100),
            Rarity.SUPER to listOf(Rarity.SUPER to 7800, Rarity.EPIC to 1700, Rarity.LEGEND to 450, Rarity.MYTHIC to 50),
            Rarity.EPIC to listOf(Rarity.EPIC to 7800, Rarity.LEGEND to 1900, Rarity.MYTHIC to 300),
            Rarity.LEGEND to listOf(Rarity.LEGEND to 9200, Rarity.MYTHIC to 800),
            Rarity.MYTHIC to listOf(Rarity.MYTHIC to 10000),
        ),
        listOf(CatSkin.GALAXY, CatSkin.FAT, CatSkin.ECLIPSE),
        CatSkin.bundled,
    )

    var current by mutableStateOf(builtIn)
        private set

    fun find(id: String): CatSkin? = current.skins.find { it.id == id } ?: CatSkin.bundled.find { it.id == id }

    private fun artDir(ctx: Context) = File(ctx.filesDir, "cat-art").apply { mkdirs() }
    private fun artFile(ctx: Context, id: String, v: String) = File(artDir(ctx), "${id}_$v.webp")

    /** Settings saved from the last successful download; call once at start. */
    fun init(ctx: Context) {
        val saved = File(ctx.filesDir, FILE)
        if (current !== builtIn || !saved.exists()) return
        runCatching { parse(JSONObject(saved.readText())) { id, v -> artFile(ctx, id, v).takeIf { it.exists() } } }.getOrNull()?.let { current = it }
    }

    /** Fetch the server's settings and any new art. Keeps the current settings when anything fails. */
    suspend fun refresh(ctx: Context) {
        val json = TelegramAuthManager.catMarket() ?: return
        val next = withContext(Dispatchers.IO) {
            val version = json.optString("version")
            if (version.isNotEmpty() && version == current.version) return@withContext null
            // download art first: a skin whose art is missing is left out of the parsed list
            json.optJSONArray("skins")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    val id = s.optString("id")
                    val v = s.optString("image")
                    if (v.isEmpty() || !ID.matches(id) || !ID.matches(v)) continue
                    val f = artFile(ctx, id, v)
                    if (f.exists()) continue
                    val bytes = TelegramAuthManager.catArt(id, v) ?: continue
                    if (BitmapFactory.decodeByteArray(bytes, 0, bytes.size) == null) continue
                    val tmp = File(f.path + ".tmp")
                    tmp.writeBytes(bytes)
                    tmp.renameTo(f)
                }
            }
            runCatching { parse(json) { id, v -> artFile(ctx, id, v).takeIf { it.exists() } } }.getOrNull()?.also {
                File(ctx.filesDir, FILE).writeText(json.toString())
            }
        } ?: return
        current = next
    }

    private val ID = Regex("^[A-Za-z0-9_.-]{1,32}$")

    internal fun parse(j: JSONObject, art: (String, String) -> File?): Catalog {
        fun hoursOf(key: String) = j.getJSONObject(key).let { o -> Rarity.entries.associateWith { r -> o.getInt(r.id).also { require(it > 0) } } }
        val cases = j.getJSONObject("cases").let { o ->
            Rarity.entries.associateWith { r ->
                val c = o.getJSONObject(r.id)
                c.keys().asSequence().mapNotNull { k -> Rarity.of(k)?.let { it to c.getInt(k) } }
                    .sortedBy { it.first.ordinal }.toList().also { list -> require(list.sumOf { it.second } == 10_000) }
            }
        }
        val arr = j.getJSONArray("skins")
        val skins = (0 until arr.length()).mapNotNull { i ->
            val s = arr.getJSONObject(i)
            val id = s.getString("id")
            val rarity = Rarity.of(s.getString("rarity")) ?: return@mapNotNull null
            val known = CatSkin.bundled.find { it.id == id }
            fun lines(key: String) = s.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getString(it) } }
            val v = s.optString("image")
            val file = if (v.isNotEmpty()) art(id, v) else null
            if (file == null && known == null) return@mapNotNull null // no art to show
            CatSkin(
                id, rarity,
                s.optString("ru").ifEmpty { known?.ru ?: id },
                s.optString("en").ifEmpty { known?.en ?: s.optString("ru").ifEmpty { id } },
                lines("phrasesRu") ?: known?.phrases(true).orEmpty(),
                lines("phrasesEn") ?: known?.phrases(false).orEmpty(),
                if (file != null) 0 else known!!.art, file, s.optBoolean("hidden", false),
            )
        }
        require(skins.any { it.id == BASE })
        val hero = j.optJSONArray("hero")?.let { a -> (0 until a.length()).mapNotNull { k -> skins.find { it.id == a.getString(k) } } }
            ?.takeIf { it.isNotEmpty() } ?: skins.filter { it.rarity == Rarity.MYTHIC }.take(3)
        return Catalog(j.optString("version"), hoursOf("value"), hoursOf("buy"), j.getDouble("sellShare"),
            j.getInt("reserveHours"), cases, hero, skins)
    }
}

/** Full art (both poses, 2:1) of a skin: built in or downloaded. */
@Composable
internal fun skinPainter(skin: CatSkin): Painter {
    val file = skin.artFile
    if (file == null) return painterResource(skin.art)
    return remember(file) {
        BitmapFactory.decodeFile(file.path)?.let { BitmapPainter(it.asImageBitmap()) }
    } ?: painterResource(CatSkin.PLAIN.art)
}
