package net.nexus.app.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val LteRegex = Regex("""\blte\s*#?\s*(\d+)\b""", RegexOption.IGNORE_CASE)

private fun countryLabel(code: String): String {
    val ru = AppLang.isRu()
    return when (code) {
        "US" -> if (ru) "США" else "USA"
        "GB" -> if (ru) "Великобритания" else "United Kingdom"
        else -> Locale("", code).getDisplayCountry(if (ru) Locale("ru") else Locale.ENGLISH)
    }
}

/** Strips leading country flag emojis from server name so it's not duplicated beside the FlagBox. */
fun cleanServerName(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return name

    // Resolve the original panel name before stripping its flag. Tiles split off the LTE badge.
    LteRegex.find(trimmed)?.let { match ->
        val lte = "LTE #" + match.groupValues[1]
        val code = countryCodeFor(trimmed)
        return if (code.isEmpty() || code == "WL") lte else countryLabel(code) + " " + lte
    }

    var i = 0
    val len = trimmed.length
    var strippedAny = false

    while (i < len) {
        val cp = trimmed.codePointAt(i)
        val charCount = Character.charCount(cp)

        // Regional Indicator Symbols: 0x1F1E6 (A) .. 0x1F1FF (Z)
        if (cp in 0x1F1E6..0x1F1FF) {
            i += charCount
            strippedAny = true
        } else if (cp == 0x1F3F4 || (cp in 0xE0061..0xE007F) || cp == 0xFE0F || cp == 0x200D) {
            i += charCount
            strippedAny = true
        } else if (strippedAny && Character.isWhitespace(cp)) {
            i += charCount
        } else {
            break
        }
    }

    val result = trimmed.substring(i).trimStart()
    val base = if (result.isNotEmpty()) result else trimmed

    // Strip redundant "WI-FI", "Wi-Fi", "wifi" suffix/prefix and separators
    val strippedWifi = base.replace(Regex("""(?i)\s*[|\-–—]?\s*wi-?fi\b"""), "").trim()
    val name = if (strippedWifi.isNotEmpty()) strippedWifi else base
    // Server names come from the panel in Russian: translate country names for the English UI.
    return if (AppLang.isRu()) name else COUNTRY_EN.entries.fold(name) { acc, (ru, en) -> acc.replace(ru, en, ignoreCase = true) }
}

private val COUNTRY_EN = linkedMapOf(
    "Германия" to "Germany", "Финляндия" to "Finland", "Нидерланды" to "Netherlands", "Швеция" to "Sweden",
    "Польша" to "Poland", "Франция" to "France", "Великобритания" to "United Kingdom", "США" to "USA",
    "Турция" to "Turkey", "Казахстан" to "Kazakhstan", "Латвия" to "Latvia", "Эстония" to "Estonia",
    "Литва" to "Lithuania", "Албания" to "Albania", "Австрия" to "Austria", "Швейцария" to "Switzerland", "Россия" to "Russia",
    "Япония" to "Japan", "Сингапур" to "Singapore", "Канада" to "Canada", "Испания" to "Spain", "Италия" to "Italy",
)

/**
 * App language for text built in code: the in-app choice, else the system language.
 * Used where there is no Context (formatters, managers); UI text should use string resources.
 */
object AppLang {
    fun isRu(): Boolean = runCatching {
        val tags = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (tags.isNotBlank()) tags.startsWith("ru", ignoreCase = true) else Locale.getDefault().language == "ru"
    }.getOrDefault(true)

    fun t(ru: String, en: String): String = if (isRu()) ru else en

    /** "1.25 GB" / "1.25 ГБ" with the given decimals for GB and up. */
    fun bytes(bytes: Long, gbDecimals: Int = 2): String {
        val ru = isRu()
        val units = if (ru) listOf("Б", "КБ", "МБ", "ГБ", "ТБ") else listOf("B", "KB", "MB", "GB", "TB")
        if (bytes <= 0L) return "0 " + units[2]
        var v = bytes.toDouble(); var i = 0
        while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
        val digits = when { i >= 3 -> gbDecimals; i == 2 -> 1; else -> 0 }
        return String.format(Locale.US, "%." + digits + "f %s", v, units[i])
    }

    fun speed(bytesPerSec: Long): String {
        val ru = isRu()
        return when {
            bytesPerSec < 1024 -> "$bytesPerSec " + (if (ru) "Б/с" else "B/s")
            bytesPerSec < 1024 * 1024 -> String.format(Locale.US, "%.0f %s", bytesPerSec / 1024f, if (ru) "КБ/с" else "KB/s")
            else -> String.format(Locale.US, "%.1f %s", bytesPerSec / (1024f * 1024f), if (ru) "МБ/с" else "MB/s")
        }
    }
}

fun fmtDuration(ms: Long): String {
    val s = ms / 1000
    return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
}

/**
 * Budget / old phone detection (low-RAM flag, under ~4.5 GB RAM, or Android 9 and older). On such
 * devices the AGSL refracting glass falls back to the drawn glass and the starry sky runs lighter,
 * so scrolling and tab switches stay smooth.
 */
object Perf {
    @Volatile var low = false
        private set

    /** The app died while opening last time (see diag/StartGuard): no shaders and no meshes, plain drawing only. */
    @Volatile var plain = false
        private set

    /** Graphics chip as the driver calls it; asked once, only where it decides about the shaders. */
    @Volatile var gpu = ""
        private set

    fun init(ctx: android.content.Context, plain: Boolean = false) {
        this.plain = plain
        val am = ctx.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        low = am?.isLowRamDevice == true ||
            (mi.totalMem in 1 until 4_500L * 1024 * 1024) ||
            android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P
        if (!low && !plain && android.os.Build.VERSION.SDK_INT >= 33) gpu = gpuName(ctx)
        if (low || plain || weakGpu(gpu)) LiquidBackdrop.disabled = true
    }

    /** Entry-level chips: the glass shader is slow on them and their drivers are the least reliable with it. */
    fun weakGpu(name: String) = Regex("(?i)PowerVR.*(GE\\d|SGX|G6\\d{3})|Mali-(4\\d\\d|T\\d|G31|G51|G52)|Adreno.*\\s([345]\\d\\d|60\\d|61[0-3])\\b").containsMatchIn(name)

    private fun gpuName(ctx: android.content.Context): String {
        val prefs = ctx.getSharedPreferences("nexus_perf", android.content.Context.MODE_PRIVATE)
        val key = "gpu:" + android.os.Build.FINGERPRINT
        prefs.getString(key, null)?.let { return it }
        val name = runCatching { askGpu() }.getOrDefault("")
        prefs.edit().clear().putString(key, name).apply()
        return name
    }

    private fun askGpu(): String {
        val egl = android.opengl.EGL14.eglGetDisplay(android.opengl.EGL14.EGL_DEFAULT_DISPLAY)
        // the display is shared with the system's own renderer in this process: it is never terminated here
        if (!android.opengl.EGL14.eglInitialize(egl, IntArray(1), 0, IntArray(1), 0)) return ""
        val e = android.opengl.EGL14.EGL_NONE
        val config = arrayOfNulls<android.opengl.EGLConfig>(1)
        val want = intArrayOf(android.opengl.EGL14.EGL_RENDERABLE_TYPE, android.opengl.EGL14.EGL_OPENGL_ES2_BIT, android.opengl.EGL14.EGL_SURFACE_TYPE, android.opengl.EGL14.EGL_PBUFFER_BIT, e)
        if (!android.opengl.EGL14.eglChooseConfig(egl, want, 0, config, 0, 1, IntArray(1), 0) || config[0] == null) return ""
        val none = android.opengl.EGL14.EGL_NO_CONTEXT
        val gl = android.opengl.EGL14.eglCreateContext(egl, config[0], none, intArrayOf(android.opengl.EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, e), 0)
        if (gl == null || gl == none) return ""
        val surface = android.opengl.EGL14.eglCreatePbufferSurface(egl, config[0], intArrayOf(android.opengl.EGL14.EGL_WIDTH, 1, android.opengl.EGL14.EGL_HEIGHT, 1, e), 0)
        try {
            if (!android.opengl.EGL14.eglMakeCurrent(egl, surface, surface, gl)) return ""
            return android.opengl.GLES20.glGetString(android.opengl.GLES20.GL_RENDERER).orEmpty()
        } finally {
            android.opengl.EGL14.eglMakeCurrent(egl, android.opengl.EGL14.EGL_NO_SURFACE, android.opengl.EGL14.EGL_NO_SURFACE, none)
            runCatching { android.opengl.EGL14.eglDestroySurface(egl, surface) }
            android.opengl.EGL14.eglDestroyContext(egl, gl)
        }
    }
}
