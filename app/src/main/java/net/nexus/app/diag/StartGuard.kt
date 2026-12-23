package net.nexus.app.diag

import android.content.Context
import java.io.File

/**
 * Watches the first seconds of the app. A mark is put on disk before the first screen is built and taken
 * away once it has lived for a while or was closed by the user. A mark still there at the next start means
 * the app died while opening, also when the graphics driver took it down without a Java error.
 *
 * One such death: plain graphics (no shaders, no meshes). Two in a row: [RescueActivity], a simple
 * screen without Compose from which the report can be sent.
 */
object StartGuard {
    enum class Mode { NORMAL, SAFE, RESCUE }

    private const val PREFS = "nexus_diag"
    private const val KEY_SAFE = "safe_graphics_for"
    const val HEALTHY_MS = 6_000L

    @Volatile var mode = Mode.NORMAL
        private set
    @Volatile var fails = 0
        private set
    private var retrying = false

    private fun mark(ctx: Context) = File(File(ctx.filesDir, "diag").apply { mkdirs() }, "start")
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** This very install: plain graphics are kept until the next update, which may bring a fix. */
    private fun build(ctx: Context) = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime }.getOrDefault(0L)

    /** What to do after [fails] deaths in a row. */
    fun modeFor(fails: Int, keptSafe: Boolean): Mode = when {
        fails >= 2 -> Mode.RESCUE
        fails == 1 || keptSafe -> Mode.SAFE
        else -> Mode.NORMAL
    }

    /** Call before the first screen is built. */
    fun begin(ctx: Context): Mode = runCatching {
        val f = mark(ctx)
        val left = if (f.exists()) f.readText().split(';') else null
        if (retrying) { // "open the app" on the rescue screen: one more try, a death brings the screen back
            retrying = false; fails = 1; mode = Mode.SAFE
            f.writeText("1;${System.currentTimeMillis()}")
            return mode
        }
        fails = if (left == null) 0 else (left[0].toIntOrNull() ?: 0) + 1
        if (fails == 1) {
            // a Java error is written down, so its cause is known; a silent death is most likely the graphics
            val java = Diag.crashTime(ctx) >= (left?.getOrNull(1)?.toLongOrNull() ?: 0L)
            if (!java) prefs(ctx).edit().putLong(KEY_SAFE, build(ctx)).commit()
        }
        mode = modeFor(fails, prefs(ctx).getLong(KEY_SAFE, -1L) == build(ctx))
        if (fails > 0) Diag.event("START", "died while opening x$fails, now $mode")
        if (mode != Mode.RESCUE) f.writeText("$fails;${System.currentTimeMillis()}")
        mode
    }.getOrDefault(Mode.NORMAL)

    /** The app has lived long enough or went to the background in good health. */
    fun healthy(ctx: Context) {
        if (mode == Mode.RESCUE) return
        runCatching { mark(ctx).delete() }
    }

    fun retry() { retrying = true }
}
