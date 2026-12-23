package net.nexus.app.diag

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Crash capture and a short event journal for bug reports.
 *
 * What is kept: Java crashes (stack trace), the system's own record of how the process ended
 * (native crash, ANR, killed for memory; Android 11+), and app events such as VPN state changes.
 * What is never kept: visited sites, core traffic logs, keys or tokens.
 */
object Diag {
    private const val DIR = "diag"
    private const val CRASH_FILE = "last_crash.txt"
    private const val EVENTS_FILE = "events.log"
    private const val PREFS = "nexus_diag"
    private const val KEY_SEEN_EXIT = "seen_exit_ts"
    private const val KEY_SEEN_CRASH = "seen_crash_ts"
    private const val MAX_EVENTS_BYTES = 48 * 1024

    @Volatile private var appContext: Context? = null
    private val lock = Any()
    private val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)

    private fun dir(ctx: Context) = File(ctx.filesDir, DIR).apply { mkdirs() }

    fun install(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        trimEvents(ctx)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                File(dir(ctx), CRASH_FILE).writeText(
                    "time=${System.currentTimeMillis()}\nthread=${thread.name}\n${sw.toString().take(16_000)}"
                )
                event("CRASH", "${error.javaClass.simpleName}: ${error.message.orEmpty().take(200)}")
            }
            previous?.uncaughtException(thread, error)
        }
        event("APP", "start v${net.nexus.app.BuildConfig.VERSION_NAME}")
    }

    /** Adds one line to the journal. Cheap enough to call on every VPN state change. */
    fun event(tag: String, message: String) {
        val ctx = appContext ?: return
        val line = synchronized(time) { time.format(Date()) } + " [$tag] " + message.replace('\n', ' ').take(300) + "\n"
        synchronized(lock) { runCatching { File(dir(ctx), EVENTS_FILE).appendText(line) } }
    }

    private fun trimEvents(ctx: Context) = synchronized(lock) {
        runCatching {
            val f = File(dir(ctx), EVENTS_FILE)
            if (f.length() > MAX_EVENTS_BYTES) {
                val keep = f.readText().takeLast(MAX_EVENTS_BYTES / 2)
                f.writeText(keep.substringAfter('\n'))
            }
        }
    }

    private fun eventsTail(ctx: Context, lines: Int = 80): String = synchronized(lock) {
        runCatching { File(dir(ctx), EVENTS_FILE).readLines().takeLast(lines).joinToString("\n") }.getOrDefault("")
    }

    private fun lastCrash(ctx: Context): Pair<Long, String>? = runCatching {
        val f = File(dir(ctx), CRASH_FILE)
        if (!f.exists()) return null
        val text = f.readText()
        val ts = text.lineSequence().firstOrNull()?.removePrefix("time=")?.toLongOrNull() ?: f.lastModified()
        ts to text.substringAfter('\n')
    }.getOrNull()

    /** When the last Java crash was written down, 0 if never. */
    internal fun crashTime(ctx: Context): Long = lastCrash(ctx)?.first ?: 0L

    private data class Exit(val ts: Long, val reason: String, val bad: Boolean, val text: String)

    private fun exits(ctx: Context): List<Exit> {
        if (Build.VERSION.SDK_INT < 30) return emptyList()
        val am = ctx.getSystemService(ActivityManager::class.java) ?: return emptyList()
        return runCatching {
            am.getHistoricalProcessExitReasons(ctx.packageName, 0, 6).map { e ->
                val reason = when (e.reason) {
                    ApplicationExitInfo.REASON_CRASH -> "CRASH"
                    ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
                    ApplicationExitInfo.REASON_ANR -> "ANR"
                    ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
                    ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCES"
                    ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
                    ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
                    ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
                    ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
                    ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
                    ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
                    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
                    else -> "OTHER(${e.reason})"
                }
                val bad = e.reason == ApplicationExitInfo.REASON_CRASH ||
                    e.reason == ApplicationExitInfo.REASON_CRASH_NATIVE ||
                    e.reason == ApplicationExitInfo.REASON_ANR ||
                    e.reason == ApplicationExitInfo.REASON_LOW_MEMORY ||
                    e.reason == ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE
                val trace = if (e.reason == ApplicationExitInfo.REASON_ANR) runCatching {
                    e.traceInputStream?.bufferedReader()?.use { r -> r.lineSequence().take(60).joinToString("\n") }
                }.getOrNull() else if (e.reason == ApplicationExitInfo.REASON_CRASH_NATIVE && Build.VERSION.SDK_INT >= 31) runCatching {
                    e.traceInputStream?.use { Tombstone.read(it.readBytes()) }?.prependIndent("    ")
                }.getOrNull() else null
                val text = buildString {
                    append(stamp(e.timestamp)).append("  ").append(reason)
                    append("  importance=").append(e.importance)
                    append("  pss=").append(e.pss / 1024).append("MB rss=").append(e.rss / 1024).append("MB")
                    e.description?.takeIf { it.isNotBlank() }?.let { append("\n    ").append(it.take(300)) }
                    trace?.let { append("\n").append(it) }
                }
                Exit(e.timestamp, reason, bad, text)
            }
        }.getOrDefault(emptyList())
    }

    private fun stamp(ts: Long) = synchronized(time) { time.format(Date(ts)) }

    /** A crash, ANR or memory kill happened since the last time the user saw it. */
    fun hasUnseenProblem(context: Context): Boolean {
        val ctx = context.applicationContext
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val crash = lastCrash(ctx)?.first ?: 0L
        val exit = exits(ctx).filter { it.bad }.maxOfOrNull { it.ts } ?: 0L
        return crash > prefs.getLong(KEY_SEEN_CRASH, 0L) || exit > prefs.getLong(KEY_SEEN_EXIT, 0L)
    }

    fun markSeen(context: Context) {
        val ctx = context.applicationContext
        val now = System.currentTimeMillis()
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_SEEN_CRASH, lastCrash(ctx)?.first ?: now)
            .putLong(KEY_SEEN_EXIT, exits(ctx).maxOfOrNull { it.ts } ?: now)
            .apply()
    }

    /** Short line for the chat message, e.g. "CRASH_NATIVE · Samsung SM-X200 · Android 14". */
    fun headline(context: Context): String {
        val ctx = context.applicationContext
        val kind = exits(ctx).firstOrNull { it.bad }?.reason
            ?: if (lastCrash(ctx) != null) "CRASH" else "REPORT"
        return "$kind · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}"
    }

    /** Full report text: device, app state, last crash, how the process ended, recent events. */
    fun buildReport(context: Context): String {
        val ctx = context.applicationContext
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also { runCatching { am?.getMemoryInfo(it) } }
        val cfg = ctx.resources.configuration
        val uiType = when (cfg.uiMode and Configuration.UI_MODE_TYPE_MASK) {
            Configuration.UI_MODE_TYPE_TELEVISION -> "tv"
            Configuration.UI_MODE_TYPE_VR_HEADSET -> "vr"
            Configuration.UI_MODE_TYPE_DESK -> "desk"
            Configuration.UI_MODE_TYPE_CAR -> "car"
            Configuration.UI_MODE_TYPE_WATCH -> "watch"
            else -> "normal"
        }
        val store = net.nexus.app.data.Store(ctx)
        val settings = runCatching { store.loadSettings() }.getOrNull()
        val netType = runCatching { if (store.onWifiOrEthernet()) "wifi/ethernet" else "mobile" }.getOrDefault("?")
        val vpn = net.nexus.app.vpn.VpnState

        return buildString {
            appendLine("== NEXUS.net bug report ==")
            appendLine("app: ${net.nexus.app.BuildConfig.VERSION_NAME} (${net.nexus.app.BuildConfig.VERSION_CODE})")
            appendLine("core: ${runCatching { net.nexus.app.core.XrayCore.version() }.getOrDefault("?")}")
            appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("android: ${Build.VERSION.RELEASE} / sdk ${Build.VERSION.SDK_INT}")
            appendLine("abi: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("ram: total ${mem.totalMem / 1_048_576}MB, free ${mem.availMem / 1_048_576}MB, lowRam=${am?.isLowRamDevice}, appLimit=${am?.memoryClass}MB")
            appendLine("screen: ${cfg.screenWidthDp}x${cfg.screenHeightDp}dp sw${cfg.smallestScreenWidthDp}dp, density ${ctx.resources.displayMetrics.densityDpi}, ui=$uiType")
            appendLine("graphics: shaders=${net.nexus.app.ui.LiquidBackdrop.supported} plain=${net.nexus.app.ui.Perf.plain} weakPhone=${net.nexus.app.ui.Perf.low} gpu=${net.nexus.app.ui.Perf.gpu.ifBlank { "?" }}, start=${StartGuard.mode} failed=${StartGuard.fails}")
            appendLine("network: $netType")
            appendLine("vpn: ${vpn.status.value}${vpn.serverName.value?.let { " · $it" } ?: ""}${vpn.error.value?.let { " · error: $it" } ?: ""}")
            if (settings != null) {
                appendLine(
                    "settings: killSwitch=${settings.killSwitch} split=${settings.splitMode} adblock=${settings.blockAds} " +
                        "ruApps=${settings.bypassRussianApps} autoNet=${settings.autoNetworkSwitch} design=${settings.designStyle}"
                )
            }
            runCatching {
                val servers = store.loadProviders().flatMap { it.servers }
                val sel = settings?.selectedServerId
                val pick = when { sel == null || sel == net.nexus.app.data.Store.AUTO_SERVER_ID -> "auto"; servers.any { it.id == sel } -> "ok"; else -> "missing" }
                appendLine("subscription: ${store.loadTelegramUser()?.status ?: "signed out"}, servers ${servers.size}, selected $pick")
            }
            appendLine("system font scale: ${cfg.fontScale}")
            val ex = exits(ctx)
            if (ex.isNotEmpty()) {
                appendLine()
                appendLine("== process exits (system) ==")
                ex.forEach { appendLine(it.text) }
            }
            lastCrash(ctx)?.let { (ts, text) ->
                appendLine()
                appendLine("== last crash ${stamp(ts)} ==")
                appendLine(text.take(8_000))
            }
            val ev = eventsTail(ctx)
            if (ev.isNotBlank()) {
                appendLine()
                appendLine("== events ==")
                appendLine(ev)
            }
        }
    }
}
