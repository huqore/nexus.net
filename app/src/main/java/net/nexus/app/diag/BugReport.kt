package net.nexus.app.diag

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.nexus.app.R
import net.nexus.app.auth.TelegramAuthManager
import net.nexus.app.auth.TelegramUser
import net.nexus.app.data.Store

/** Sending and copying of the report, shared by the dialog and the rescue screen. */
object BugReport {
    private const val COOLDOWN_MS = 7 * 60 * 1000L

    /** [done]: the report is with the support; [message] is what to tell the user. */
    class Result(val done: Boolean, val message: String)

    /** One report per 7 minutes (the server checks too). */
    suspend fun send(ctx: Context, user: TelegramUser?, comment: String): Result {
        val prefs = ctx.getSharedPreferences("nexus_diag", Context.MODE_PRIVATE)
        val left = COOLDOWN_MS - (System.currentTimeMillis() - prefs.getLong("last_bug_sent", 0L))
        if (left > 0) return Result(false, ctx.getString(R.string.bug_cooldown, minutes(left / 1000)))
        val res = withContext(Dispatchers.IO) {
            TelegramAuthManager.sendBugReport(user, Store(ctx).getOrCreateHwid(), comment.trim(), Diag.headline(ctx), Diag.buildReport(ctx))
        }
        return when (res) {
            is TelegramAuthManager.BugSend.Sent -> {
                prefs.edit().putLong("last_bug_sent", System.currentTimeMillis()).apply()
                Result(true, ctx.getString(R.string.bug_sent))
            }
            is TelegramAuthManager.BugSend.Cooldown -> Result(false, ctx.getString(R.string.bug_cooldown, minutes(res.waitSec.toLong())))
            is TelegramAuthManager.BugSend.Failed -> Result(false, ctx.getString(R.string.bug_send_failed))
        }
    }

    fun copy(ctx: Context, comment: String = "") {
        val text = buildString {
            if (comment.isNotBlank()) appendLine(comment.trim()).appendLine()
            append(Diag.buildReport(ctx))
        }
        runCatching { ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("NEXUS bug report", text)) }
    }

    private fun minutes(sec: Long): Int = ((sec + 59) / 60).toInt().coerceAtLeast(1)
}
