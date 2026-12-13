package net.nexus.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Country flags bundled with the app, drawn in code (no image files), so a server in a new
 * country shows its flag the day it appears in the panel. Simplified where a flag has a detailed
 * emblem: at 36 dp the colours and layout are what make it recognisable.
 *
 * [byName] maps a server name (Russian or English, or a flag emoji in it) to an ISO code;
 * [draw] paints the flag of that code, false if the code is unknown.
 */
object Flags {

    /** Country names and city names, checked in order: earlier entries win on overlaps. */
    private val NAMES: List<Pair<String, List<String>>> = listOf(
        "GB" to listOf("великобритан", "британ", "англи", "лондон", "united kingdom", "britain", "england", "london"),
        "AE" to listOf("оаэ", "эмират", "emirates", "uae", "дубай", "dubai"),
        "US" to listOf("сша", "америк", "usa", "united states", "america", "нью-йорк", "new york"),
        "RU" to listOf("росси", "russia", "москв", "moscow"),
        "UA" to listOf("украин", "ukraine", "киев", "kyiv", "kiev"),
        "BY" to listOf("беларус", "белорус", "belarus", "минск", "minsk"),
        "KZ" to listOf("казахстан", "kazakhstan", "алмат", "almaty", "астан", "astana"),
        "UZ" to listOf("узбекистан", "uzbekistan", "ташкент", "tashkent"),
        "KG" to listOf("киргиз", "кыргыз", "kyrgyz", "бишкек", "bishkek"),
        "TJ" to listOf("таджик", "tajik"),
        "AM" to listOf("армени", "armenia", "ереван", "yerevan"),
        "GE" to listOf("грузи", "georgia", "тбилиси", "tbilisi"),
        "AZ" to listOf("азербайджан", "azerbaijan", "баку", "baku"),
        "MD" to listOf("молдов", "moldova", "кишин", "chisinau"),
        "FR" to listOf("франци", "france", "париж", "paris"),
        "IT" to listOf("итали", "italy", "милан", "milan", "рим ", "rome"),
        "ES" to listOf("испани", "spain", "мадрид", "madrid"),
        "PT" to listOf("португал", "portugal", "лиссабон", "lisbon"),
        "AU" to listOf("австрали", "australia", "сидне", "sydney"),
        "AT" to listOf("австри", "austria", "вена", "vienna"),
        "CH" to listOf("швейцар", "switzerland", "цюрих", "zurich"),
        "BE" to listOf("бельги", "belgium", "брюссел", "brussels"),
        "LU" to listOf("люксембург", "luxembourg"),
        "IE" to listOf("ирланди", "ireland", "дублин", "dublin"),
        "DK" to listOf("дания", "денмарк", "denmark", "копенгаген", "copenhagen"),
        "NO" to listOf("норвег", "norway", "осло", "oslo"),
        "IS" to listOf("исланди", "iceland"),
        "CZ" to listOf("чехи", "czech", "прага", "prague"),
        "SK" to listOf("словаки", "slovakia"),
        "SI" to listOf("словени", "slovenia"),
        "HU" to listOf("венгри", "hungary", "будапешт", "budapest"),
        "RO" to listOf("румыни", "romania", "бухарест", "bucharest"),
        "BG" to listOf("болгари", "bulgaria"),
        "GR" to listOf("греци", "greece", "афин", "athens"),
        "RS" to listOf("серби", "serbia", "белград", "belgrade"),
        "HR" to listOf("хорвати", "croatia"),
        "LT" to listOf("литв", "lithuania", "вильнюс", "vilnius"),
        "LV" to listOf("латви", "latvia"),
        "MK" to listOf("македони", "macedonia"),
        "MT" to listOf("мальт", "malta"),
        "MC" to listOf("монако", "monaco"),
        "TR" to listOf("турци", "turkey", "türkiye", "turkiye", "стамбул", "istanbul"),
        "IL" to listOf("израил", "israel", "тель-авив", "tel aviv"),
        "SA" to listOf("саудов", "saudi"),
        "QA" to listOf("катар", "qatar"),
        "IR" to listOf("иран", "iran"),
        "EG" to listOf("египет", "египт", "egypt"),
        "MA" to listOf("марокко", "morocco"),
        "NG" to listOf("нигери", "nigeria"),
        "ZA" to listOf("юар", "южная африка", "south africa"),
        "IN" to listOf("инди", "india", "мумба", "mumbai"),
        "CN" to listOf("китай", "china", "пекин", "beijing", "шанха", "shanghai"),
        "HK" to listOf("гонконг", "hong kong", "hongkong"),
        "JP" to listOf("япони", "japan", "токио", "tokyo"),
        "KR" to listOf("корея", "korea", "сеул", "seoul"),
        "SG" to listOf("сингапур", "singapore"),
        "VN" to listOf("вьетнам", "vietnam"),
        "TH" to listOf("таиланд", "тайланд", "thailand", "бангкок", "bangkok"),
        "ID" to listOf("индонези", "indonesia", "джакарт", "jakarta"),
        "PH" to listOf("филиппин", "philippines"),
        "MN" to listOf("монголи", "mongolia"),
        "NZ" to listOf("зеланди", "new zealand"),
        "CA" to listOf("канад", "canada", "торонто", "toronto"),
        "MX" to listOf("мексик", "mexico"),
        "BR" to listOf("бразили", "brazil", "brasil"),
        "AR" to listOf("аргентин", "argentina"),
        "CL" to listOf("чили", "chile"),
        "CO" to listOf("колумби", "colombia"),
        "PE" to listOf("перу", "peru"),
    )

    /** ISO code for a server name, or null. [lower] is the name in lower case. */
    fun byName(name: String, lower: String): String? {
        fromEmoji(name)?.let { if (has(it)) return it }
        return NAMES.firstOrNull { (_, keys) -> keys.any { lower.contains(it) } }?.first
    }

    private val countryCodes by lazy { java.util.Locale.getISOCountries().toSet() }

    /** Skip regional flags like 🇪🇺, which don't identify a country. */
    internal fun fromEmoji(s: String): String? {
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            i += Character.charCount(cp)
            val a = cp - 0x1F1E6
            if (a !in 0..25 || i == s.length) continue
            val b = s.codePointAt(i) - 0x1F1E6
            if (b !in 0..25) continue
            i += 2
            val code = "${'A' + a}${'A' + b}"
            if (code in countryCodes) return code
        }
        return null
    }

    internal fun emojiFor(code: String): String? {
        if (code !in countryCodes) return null
        return buildString { code.forEach { appendCodePoint(0x1F1E6 + (it - 'A')) } }
    }

    fun has(code: String): Boolean = code in DRAW

    fun draw(scope: DrawScope, code: String): Boolean {
        val f = DRAW[code] ?: return false
        scope.f()
        return true
    }

    // ------------------------------------------------------------------ drawing helpers

    private fun c(v: Long) = Color(v)
    private val W = Color.White

    private fun DrawScope.hs(cols: List<Color>, weights: FloatArray? = null) {
        val ws = weights ?: FloatArray(cols.size) { 1f }
        val total = ws.sum(); var y = 0f
        cols.forEachIndexed { i, col ->
            val h = size.height * ws[i] / total
            drawRect(col, Offset(0f, y), Size(size.width, h + 0.5f)); y += h
        }
    }

    private fun DrawScope.vs(cols: List<Color>) {
        val w = size.width / cols.size
        cols.forEachIndexed { i, col -> drawRect(col, Offset(i * w, 0f), Size(w + 0.5f, size.height)) }
    }

    private fun DrawScope.nordic(bg: Color, cross: Color, inner: Color? = null) {
        drawRect(bg, Offset.Zero, size)
        val cx = size.width * 0.36f; val t = size.height * (if (inner != null) 0.28f else 0.2f)
        drawRect(cross, Offset(0f, (size.height - t) / 2f), Size(size.width, t))
        drawRect(cross, Offset(cx - t / 2f, 0f), Size(t, size.height))
        if (inner != null) {
            val i = t * 0.5f
            drawRect(inner, Offset(0f, (size.height - i) / 2f), Size(size.width, i))
            drawRect(inner, Offset(cx - i / 2f, 0f), Size(i, size.height))
        }
    }

    private fun starPath(cx: Float, cy: Float, r: Float, rot: Float = -90f, points: Int = 5, inner: Float = 0.4f): Path {
        val p = Path()
        for (k in 0 until points * 2) {
            val rr = if (k % 2 == 0) r else r * inner
            val a = (rot + k * 180f / points) * PI.toFloat() / 180f
            val x = cx + rr * cos(a); val y = cy + rr * sin(a)
            if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close(); return p
    }

    private fun DrawScope.star(cx: Float, cy: Float, r: Float, col: Color, rot: Float = -90f) =
        drawPath(starPath(cx, cy, r, rot), col)

    private fun DrawScope.poly(col: Color, vararg pts: Float) {
        val p = Path(); p.moveTo(pts[0], pts[1])
        var i = 2; while (i < pts.size) { p.lineTo(pts[i], pts[i + 1]); i += 2 }
        p.close(); drawPath(p, col)
    }

    /** Union Jack filling [w] x [h] at the origin. */
    private fun DrawScope.unionJack(w: Float, h: Float) {
        drawRect(c(0xFF012169), Offset.Zero, Size(w, h))
        drawLine(W, Offset(0f, 0f), Offset(w, h), h * 0.2f); drawLine(W, Offset(w, 0f), Offset(0f, h), h * 0.2f)
        drawLine(c(0xFFC8102E), Offset(0f, 0f), Offset(w, h), h * 0.07f); drawLine(c(0xFFC8102E), Offset(w, 0f), Offset(0f, h), h * 0.07f)
        drawRect(W, Offset(0f, h * 0.333f), Size(w, h * 0.334f)); drawRect(W, Offset(w / 2f - h * 0.167f, 0f), Size(h * 0.334f, h))
        drawRect(c(0xFFC8102E), Offset(0f, h * 0.4f), Size(w, h * 0.2f)); drawRect(c(0xFFC8102E), Offset(w / 2f - h * 0.1f, 0f), Size(h * 0.2f, h))
    }

    private fun DrawScope.canton() = clipRect(0f, 0f, size.width / 2f, size.height / 2f) { unionJack(size.width / 2f, size.height / 2f) }

    private val MapleLeaf = floatArrayOf(
        0f, -1f, 0.15f, -0.6f, 0.35f, -0.7f, 0.3f, -0.25f, 0.75f, -0.45f, 0.65f, -0.2f, 0.9f, 0.05f, 0.45f, 0.25f,
        0.5f, 0.45f, 0.06f, 0.35f, 0.06f, 0.8f, -0.06f, 0.8f, -0.06f, 0.35f, -0.5f, 0.45f, -0.45f, 0.25f, -0.9f, 0.05f,
        -0.65f, -0.2f, -0.75f, -0.45f, -0.3f, -0.25f, -0.35f, -0.7f, -0.15f, -0.6f,
    )

    // ------------------------------------------------------------------ the flags

    private val DRAW: Map<String, DrawScope.() -> Unit> = mapOf(
        "RU" to { hs(listOf(W, c(0xFF0039A6), c(0xFFD52B1E))) },
        "UA" to { hs(listOf(c(0xFF0057B7), c(0xFFFFD700))) },
        "PL" to { hs(listOf(W, c(0xFFDC143C))) },
        "DE" to { hs(listOf(c(0xFF1E1E1E), c(0xFFDD0000), c(0xFFFFCC00))) },
        "NL" to { hs(listOf(c(0xFFC8102E), W, c(0xFF003DA5))) },
        "EE" to { hs(listOf(c(0xFF0072CE), c(0xFF111111), W)) },
        "AT" to { hs(listOf(c(0xFFC8102E), W, c(0xFFC8102E))) },
        "HU" to { hs(listOf(c(0xFFCE2939), W, c(0xFF477050))) },
        "BG" to { hs(listOf(W, c(0xFF00966E), c(0xFFD62612))) },
        "LT" to { hs(listOf(c(0xFFFDB913), c(0xFF006A44), c(0xFFC1272D))) },
        "LV" to { hs(listOf(c(0xFF9E3039), W, c(0xFF9E3039)), weights = floatArrayOf(2f, 1f, 2f)) },
        "LU" to { hs(listOf(c(0xFFEF3340), W, c(0xFF00A3E0))) },
        "AM" to { hs(listOf(c(0xFFD90012), c(0xFF0033A0), c(0xFFF2A800))) },
        "RS" to { hs(listOf(c(0xFFC6363C), c(0xFF0C4076), W)) },
        "SI" to { hs(listOf(W, c(0xFF005DA4), c(0xFFED1C24))) },
        "SK" to { hs(listOf(W, c(0xFF0B4EA2), c(0xFFEE1C25))) },
        "HR" to { hs(listOf(c(0xFFFF0000), W, c(0xFF171796))) },
        "IR" to { hs(listOf(c(0xFF239F40), W, c(0xFFDA0000))) },
        "EG" to { hs(listOf(c(0xFFCE1126), W, c(0xFF000000))); drawCircle(c(0xFFC09300), size.height * 0.11f, center) },
        "ID" to { hs(listOf(c(0xFFFF0000), W)) },
        "MC" to { hs(listOf(c(0xFFCE1126), W)) },
        "ES" to { hs(listOf(c(0xFFAA151B), c(0xFFF1BF00), c(0xFFAA151B)), weights = floatArrayOf(1f, 2f, 1f)) },
        "CO" to { hs(listOf(c(0xFFFCD116), c(0xFF003893), c(0xFFCE1126)), weights = floatArrayOf(2f, 1f, 1f)) },
        "TH" to { hs(listOf(c(0xFFA51931), c(0xFFF4F5F8), c(0xFF2D2A4A), c(0xFFF4F5F8), c(0xFFA51931)), weights = floatArrayOf(1f, 1f, 2f, 1f, 1f)) },
        "TJ" to { hs(listOf(c(0xFFCC0000), W, c(0xFF006600)), weights = floatArrayOf(2f, 3f, 2f)); drawCircle(c(0xFFF8C300), size.height * 0.1f, center) },
        "FR" to { vs(listOf(c(0xFF0055A4), W, c(0xFFEF4135))) },
        "IT" to { vs(listOf(c(0xFF009246), W, c(0xFFCE2B37))) },
        "IE" to { vs(listOf(c(0xFF169B62), W, c(0xFFFF883E))) },
        "BE" to { vs(listOf(c(0xFF000000), c(0xFFFDDA24), c(0xFFEF3340))) },
        "RO" to { vs(listOf(c(0xFF002B7F), c(0xFFFCD116), c(0xFFCE1126))) },
        "MD" to { vs(listOf(c(0xFF0046AE), c(0xFFFFD200), c(0xFFCC092F))); drawCircle(c(0xFF8B5A2B), size.height * 0.12f, center) },
        "NG" to { vs(listOf(c(0xFF008751), W, c(0xFF008751))) },
        "PE" to { vs(listOf(c(0xFFD91023), W, c(0xFFD91023))) },
        "MT" to { vs(listOf(W, c(0xFFCF142B))) },
        "MN" to { vs(listOf(c(0xFFC4272F), c(0xFF015197), c(0xFFC4272F))); drawRect(c(0xFFF9CF02), Offset(size.width * 0.13f, size.height * 0.3f), Size(size.width * 0.07f, size.height * 0.4f)) },
        "MX" to { vs(listOf(c(0xFF006847), W, c(0xFFCE1126))); drawCircle(c(0xFF8C6239), size.height * 0.13f, center) },
        "DK" to { nordic(c(0xFFC8102E), W) },
        "NO" to { nordic(c(0xFFBA0C2F), W, c(0xFF00205B)) },
        "IS" to { nordic(c(0xFF02529C), W, c(0xFFDC1E35)) },
        "FI" to { nordic(W, c(0xFF003580)) },
        "SE" to { nordic(c(0xFF006AA7), c(0xFFFECC00)) },
        "GB" to { unionJack(size.width, size.height) },
        "US" to {
            val s = size.height / 13f
            for (i in 0 until 13) drawRect(if (i % 2 == 0) c(0xFFB22234) else W, Offset(0f, i * s), Size(size.width, s + 0.5f))
            val cw = size.width * 0.42f; val ch = s * 7
            drawRect(c(0xFF3C3B6E), Offset.Zero, Size(cw, ch))
            for (y in 0 until 4) for (x in 0 until 5) drawCircle(W, size.height * 0.025f, Offset(cw * (x + 0.5f) / 5f, ch * (y + 0.5f) / 4f))
        },
        "AU" to {
            drawRect(c(0xFF00008B), Offset.Zero, size); canton()
            star(size.width * 0.25f, size.height * 0.75f, size.height * 0.13f, W, -90f)
            listOf(0.75f to 0.2f, 0.62f to 0.48f, 0.88f to 0.42f, 0.75f to 0.82f).forEach { (x, y) -> star(size.width * x, size.height * y, size.height * 0.07f, W) }
        },
        "NZ" to {
            drawRect(c(0xFF00247D), Offset.Zero, size); canton()
            listOf(0.75f to 0.22f, 0.63f to 0.48f, 0.86f to 0.44f, 0.75f to 0.8f).forEach { (x, y) ->
                star(size.width * x, size.height * y, size.height * 0.085f, W); star(size.width * x, size.height * y, size.height * 0.06f, c(0xFFCC142B))
            }
        },
        "CH" to {
            drawRect(c(0xFFDA291C), Offset.Zero, size)
            val t = size.height * 0.2f; val l = size.height * 0.62f
            drawRect(W, Offset(center.x - l / 2f, center.y - t / 2f), Size(l, t)); drawRect(W, Offset(center.x - t / 2f, center.y - l / 2f), Size(t, l))
        },
        "GR" to {
            val s = size.height / 9f
            for (i in 0 until 9) drawRect(if (i % 2 == 0) c(0xFF0D5EAF) else W, Offset(0f, i * s), Size(size.width, s + 0.5f))
            drawRect(c(0xFF0D5EAF), Offset.Zero, Size(s * 5, s * 5))
            drawRect(W, Offset(0f, s * 2), Size(s * 5, s)); drawRect(W, Offset(s * 2, 0f), Size(s, s * 5))
        },
        "CZ" to { hs(listOf(W, c(0xFFD7141A))); poly(c(0xFF11457E), 0f, 0f, size.width * 0.5f, size.height / 2f, 0f, size.height) },
        "PH" to {
            hs(listOf(c(0xFF0038A8), c(0xFFCE1126))); poly(W, 0f, 0f, size.width * 0.45f, size.height / 2f, 0f, size.height)
            drawCircle(c(0xFFFCD116), size.height * 0.1f, Offset(size.width * 0.15f, size.height / 2f))
        },
        "PT" to {
            drawRect(c(0xFF046A38), Offset.Zero, Size(size.width * 0.4f, size.height)); drawRect(c(0xFFDA291C), Offset(size.width * 0.4f, 0f), Size(size.width * 0.6f, size.height))
            val p = Offset(size.width * 0.4f, size.height / 2f)
            drawCircle(c(0xFFFFE900), size.height * 0.25f, p); drawCircle(c(0xFFDA291C), size.height * 0.15f, p); drawCircle(W, size.height * 0.09f, p)
        },
        "AE" to {
            drawRect(c(0xFFFF0000), Offset.Zero, Size(size.width * 0.27f, size.height))
            translate(left = size.width * 0.27f) {
                val h = size.height / 3f
                drawRect(c(0xFF00732F), Offset.Zero, Size(size.width, h)); drawRect(W, Offset(0f, h), Size(size.width, h)); drawRect(c(0xFF000000), Offset(0f, h * 2), Size(size.width, h))
            }
        },
        "JP" to { drawRect(W, Offset.Zero, size); drawCircle(c(0xFFBC002D), size.height * 0.3f, center) },
        "KR" to {
            drawRect(W, Offset.Zero, size)
            val r = size.height * 0.25f
            drawArc(c(0xFFCD2E3A), 180f, 180f, true, Offset(center.x - r, center.y - r), Size(r * 2, r * 2))
            drawArc(c(0xFF0047A0), 0f, 180f, true, Offset(center.x - r, center.y - r), Size(r * 2, r * 2))
            val k = c(0xFF000000); val bw = size.height * 0.035f
            listOf(0.17f to 0.2f, 0.83f to 0.2f, 0.17f to 0.8f, 0.83f to 0.8f).forEach { (x, y) ->
                for (j in -1..1) drawRect(k, Offset(size.width * x - size.height * 0.09f, size.height * y + j * bw * 1.8f - bw / 2f), Size(size.height * 0.18f, bw))
            }
        },
        "CN" to {
            drawRect(c(0xFFEE1C25), Offset.Zero, size)
            val y = c(0xFFFFFF00); val u = size.height / 20f
            star(u * 5, u * 5, u * 3, y)
            listOf(10f to 2f, 12f to 4f, 12f to 7f, 10f to 9f).forEach { (x, yy) -> star(u * x, u * yy, u, y, 0f) }
        },
        "VN" to { drawRect(c(0xFFDA251D), Offset.Zero, size); star(center.x, center.y, size.height * 0.3f, c(0xFFFFFF00)) },
        "HK" to {
            drawRect(c(0xFFDE2910), Offset.Zero, size)
            for (k in 0 until 5) {
                val a = (-90f + k * 72f) * PI.toFloat() / 180f
                drawCircle(W, size.height * 0.11f, Offset(center.x + cos(a) * size.height * 0.15f, center.y + sin(a) * size.height * 0.15f))
            }
            drawCircle(c(0xFFDE2910), size.height * 0.04f, center)
        },
        "SG" to {
            hs(listOf(c(0xFFEF3340), W))
            val p = Offset(size.width * 0.2f, size.height * 0.25f)
            drawCircle(W, size.height * 0.16f, p); drawCircle(c(0xFFEF3340), size.height * 0.15f, p + Offset(size.height * 0.05f, 0f))
            for (k in 0 until 5) {
                val a = (-90f + k * 72f) * PI.toFloat() / 180f
                star(size.width * 0.3f + cos(a) * size.height * 0.08f, size.height * 0.25f + sin(a) * size.height * 0.08f, size.height * 0.03f, W)
            }
        },
        "TR" to {
            drawRect(c(0xFFE30A17), Offset.Zero, size)
            val cx = size.width * 0.36f; val r = size.height * 0.25f
            drawCircle(W, r, Offset(cx, center.y)); drawCircle(c(0xFFE30A17), r * 0.8f, Offset(cx + r * 0.25f, center.y))
            star(cx + r * 1.05f, center.y, r * 0.5f, W, 180f)
        },
        "AZ" to {
            hs(listOf(c(0xFF00B5E2), c(0xFFEF3340), c(0xFF509E2F)))
            val r = size.height * 0.12f
            drawCircle(W, r, Offset(center.x - r * 0.2f, center.y)); drawCircle(c(0xFFEF3340), r * 0.8f, Offset(center.x, center.y))
            star(center.x + r * 1.1f, center.y, r * 0.5f, W, 180f)
        },
        "UZ" to {
            hs(listOf(c(0xFF0099B5), c(0xFFCE1126), W, c(0xFFCE1126), c(0xFF1EB53A)), weights = floatArrayOf(10f, 1f, 10f, 1f, 10f))
            val p = Offset(size.width * 0.15f, size.height * 0.16f)
            drawCircle(W, size.height * 0.1f, p); drawCircle(c(0xFF0099B5), size.height * 0.09f, p + Offset(size.height * 0.035f, 0f))
        },
        "IL" to {
            drawRect(W, Offset.Zero, size)
            val b = c(0xFF0038B8); val s = size.height
            drawRect(b, Offset(0f, s * 0.1f), Size(size.width, s * 0.15f)); drawRect(b, Offset(0f, s * 0.75f), Size(size.width, s * 0.15f))
            val r = s * 0.17f; val st = Stroke(s * 0.035f)
            for (rot in listOf(-90f, 90f)) {
                val p = Path()
                for (k in 0 until 3) {
                    val a = (rot + k * 120f) * PI.toFloat() / 180f
                    if (k == 0) p.moveTo(center.x + r * cos(a), center.y + r * sin(a)) else p.lineTo(center.x + r * cos(a), center.y + r * sin(a))
                }
                p.close(); drawPath(p, b, style = st)
            }
        },
        "GE" to {
            drawRect(W, Offset.Zero, size)
            val r = c(0xFFFF0000); val t = size.height * 0.2f
            drawRect(r, Offset(0f, (size.height - t) / 2f), Size(size.width, t)); drawRect(r, Offset((size.width - t) / 2f, 0f), Size(t, size.height))
            val s = size.height * 0.06f; val l = size.height * 0.2f
            listOf(0.22f to 0.2f, 0.78f to 0.2f, 0.22f to 0.8f, 0.78f to 0.8f).forEach { (x, y) ->
                val p = Offset(size.width * x, size.height * y)
                drawRect(r, Offset(p.x - l / 2f, p.y - s / 2f), Size(l, s)); drawRect(r, Offset(p.x - s / 2f, p.y - l / 2f), Size(s, l))
            }
        },
        "KZ" to {
            drawRect(c(0xFF00AFCA), Offset.Zero, size)
            val y = c(0xFFFEC50C)
            drawCircle(y, size.height * 0.17f, Offset(center.x, size.height * 0.43f))
            for (k in 0 until 16) {
                val a = k * 22.5f * PI.toFloat() / 180f
                drawCircle(y, size.height * 0.025f, Offset(center.x + cos(a) * size.height * 0.24f, size.height * 0.43f + sin(a) * size.height * 0.24f))
            }
            drawRect(y, Offset(size.width * 0.05f, 0f), Size(size.width * 0.05f, size.height))
        },
        "KG" to {
            drawRect(c(0xFFE8112D), Offset.Zero, size)
            for (k in 0 until 20) {
                val a = k * 18f * PI.toFloat() / 180f
                drawLine(c(0xFFFFEF00), center, Offset(center.x + cos(a) * size.height * 0.32f, center.y + sin(a) * size.height * 0.32f), size.height * 0.04f)
            }
            drawCircle(c(0xFFFFEF00), size.height * 0.2f, center); drawCircle(c(0xFFE8112D), size.height * 0.13f, center)
        },
        "MK" to {
            drawRect(c(0xFFD20000), Offset.Zero, size)
            for (k in 0 until 8) {
                val a = k * 45f * PI.toFloat() / 180f
                drawLine(c(0xFFFFE600), center, Offset(center.x + cos(a) * size.width, center.y + sin(a) * size.width), size.height * 0.1f)
            }
            drawCircle(c(0xFFD20000), size.height * 0.17f, center); drawCircle(c(0xFFFFE600), size.height * 0.13f, center)
        },
        "BY" to {
            hs(listOf(c(0xFFC8313E), c(0xFF4AA657)), weights = floatArrayOf(2f, 1f))
            val sw = size.width * 0.11f
            drawRect(W, Offset.Zero, Size(sw, size.height))
            val d = size.height / 6f
            for (k in 0 until 6) poly(c(0xFFC8313E), sw / 2f, k * d + d * 0.1f, sw * 0.85f, k * d + d / 2f, sw / 2f, k * d + d * 0.9f, sw * 0.15f, k * d + d / 2f)
        },
        "SA" to {
            drawRect(c(0xFF006C35), Offset.Zero, size)
            drawRect(W, Offset(size.width * 0.25f, size.height * 0.68f), Size(size.width * 0.5f, size.height * 0.05f))
            for (k in 0 until 5) drawRect(W, Offset(size.width * (0.25f + k * 0.11f), size.height * 0.28f), Size(size.width * 0.06f, size.height * 0.28f))
        },
        "QA" to {
            drawRect(c(0xFF8D1B3D), Offset.Zero, size)
            drawRect(W, Offset.Zero, Size(size.width * 0.25f, size.height))
            val n = 9; val d = size.height / n
            for (k in 0 until n) poly(W, size.width * 0.25f, k * d, size.width * 0.36f, k * d + d / 2f, size.width * 0.25f, (k + 1) * d)
        },
        "MA" to {
            drawRect(c(0xFFC1272D), Offset.Zero, size)
            val r = size.height * 0.27f; val p = Path()
            for (k in 0 until 5) {
                val a = (-90f + k * 144f) * PI.toFloat() / 180f
                if (k == 0) p.moveTo(center.x + r * cos(a), center.y + r * sin(a)) else p.lineTo(center.x + r * cos(a), center.y + r * sin(a))
            }
            p.close(); drawPath(p, c(0xFF006233), style = Stroke(size.height * 0.045f))
        },
        "ZA" to {
            hs(listOf(c(0xFFE03C31), c(0xFF001489)))
            val j = Offset(size.width * 0.42f, size.height / 2f)
            fun y(col: Color, w: Float) {
                drawLine(col, Offset(0f, 0f), j, w, StrokeCap.Butt); drawLine(col, Offset(0f, size.height), j, w, StrokeCap.Butt)
                drawLine(col, j, Offset(size.width, j.y), w, StrokeCap.Butt)
            }
            y(W, size.height * 0.34f); y(c(0xFF007749), size.height * 0.2f)
            poly(c(0xFFFFB81C), 0f, size.height * 0.14f, size.width * 0.3f, size.height / 2f, 0f, size.height * 0.86f)
            poly(c(0xFF000000), 0f, size.height * 0.22f, size.width * 0.24f, size.height / 2f, 0f, size.height * 0.78f)
        },
        "IN" to {
            hs(listOf(c(0xFFFF9933), W, c(0xFF138808)))
            drawCircle(c(0xFF000080), size.height * 0.13f, center, style = Stroke(size.height * 0.03f))
            drawCircle(c(0xFF000080), size.height * 0.03f, center)
        },
        "BR" to {
            drawRect(c(0xFF009C3B), Offset.Zero, size)
            poly(c(0xFFFFDF00), size.width * 0.08f, center.y, center.x, size.height * 0.1f, size.width * 0.92f, center.y, center.x, size.height * 0.9f)
            drawCircle(c(0xFF002776), size.height * 0.24f, center)
            drawLine(W, Offset(center.x - size.height * 0.24f, center.y - size.height * 0.03f), Offset(center.x + size.height * 0.24f, center.y + size.height * 0.05f), size.height * 0.05f)
        },
        "AR" to { hs(listOf(c(0xFF74ACDF), W, c(0xFF74ACDF))); drawCircle(c(0xFFF6B40E), size.height * 0.1f, center) },
        "CL" to {
            hs(listOf(W, c(0xFFD52B1E)))
            drawRect(c(0xFF0039A6), Offset.Zero, Size(size.height / 2f, size.height / 2f))
            star(size.height / 4f, size.height / 4f, size.height * 0.1f, W)
        },
        "CA" to {
            vs(listOf(c(0xFFD80621), W, c(0xFFD80621)))
            drawRect(W, Offset(size.width * 0.25f, 0f), Size(size.width * 0.5f, size.height))
            drawRect(c(0xFFD80621), Offset.Zero, Size(size.width * 0.25f, size.height))
            drawRect(c(0xFFD80621), Offset(size.width * 0.75f, 0f), Size(size.width * 0.25f, size.height))
            val r = size.height * 0.36f; val p = Path()
            var i = 0
            while (i < MapleLeaf.size) {
                val x = center.x + MapleLeaf[i] * r; val y = center.y + MapleLeaf[i + 1] * r
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y); i += 2
            }
            p.close(); drawPath(p, c(0xFFD80621))
        },
        "AL" to {
            drawRect(c(0xFFE41E20), Offset.Zero, size)
            val u = size.height; val cx = size.width / 2f; val path = Path()
            AlbaniaEagle.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(cx + x * u, y * u) else path.lineTo(cx + x * u, y * u) }
            AlbaniaEagle.asReversed().forEach { (x, y) -> path.lineTo(cx - x * u, y * u) }
            path.close(); drawPath(path, c(0xFF111111))
        },
    )

    /** Right half of a simplified Albanian eagle (x from the centre, y from the top, in flag heights). */
    private val AlbaniaEagle = listOf(
        0f to 0.30f, 0.035f to 0.23f, 0.075f to 0.17f, 0.12f to 0.165f, 0.15f to 0.20f, 0.11f to 0.215f,
        0.08f to 0.245f, 0.065f to 0.30f, 0.11f to 0.30f, 0.20f to 0.22f, 0.30f to 0.19f, 0.37f to 0.23f,
        0.31f to 0.30f, 0.37f to 0.33f, 0.29f to 0.38f, 0.34f to 0.42f, 0.25f to 0.46f, 0.29f to 0.50f,
        0.19f to 0.52f, 0.10f to 0.55f, 0.13f to 0.63f, 0.08f to 0.645f, 0.11f to 0.75f, 0.05f to 0.725f,
        0.04f to 0.81f, 0f to 0.77f,
    )
}
