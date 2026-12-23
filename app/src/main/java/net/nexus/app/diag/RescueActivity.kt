package net.nexus.app.diag

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import net.nexus.app.MainActivity
import net.nexus.app.R
import net.nexus.app.data.Store

/** Shown when the app could not open twice in a row (see [StartGuard]): plain views only, nothing that could fall again. */
class RescueActivity : AppCompatActivity() {
    private fun dp(v: Int) = (v * resources.displayMetrics.density + .5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.setLayerType(View.LAYER_TYPE_SOFTWARE, null) // even a broken graphics driver can show this
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
            addView(text("NEXUS.net", 22f, Color.WHITE, bold = true))
            addView(text(getString(R.string.bug_title_crash), 24f, Color.WHITE, bold = true), top(28))
            addView(text(getString(R.string.bug_body_crash), 15f, 0xFFB9B3C9.toInt()), top(12))
            val send = button(getString(R.string.bug_send), main = true)
            send.setOnClickListener {
                send.isEnabled = false; send.alpha = .5f
                lifecycleScope.launch {
                    val r = runCatching { BugReport.send(this@RescueActivity, Store(this@RescueActivity).loadTelegramUser(), "") }
                        .getOrElse { BugReport.Result(false, getString(R.string.bug_send_failed)) }
                    if (r.done) Diag.markSeen(this@RescueActivity) else { send.isEnabled = true; send.alpha = 1f }
                    Toast.makeText(this@RescueActivity, r.message, Toast.LENGTH_LONG).show()
                }
            }
            addView(send, top(28, dp(54)))
            addView(button(getString(R.string.bug_copy), main = false).apply {
                setOnClickListener { BugReport.copy(this@RescueActivity); Toast.makeText(this@RescueActivity, R.string.bug_copied, Toast.LENGTH_SHORT).show() }
            }, top(10, dp(54)))
            addView(button(getString(R.string.bug_open_app), main = false).apply {
                setOnClickListener {
                    StartGuard.retry()
                    startActivity(Intent(this@RescueActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    finish()
                }
            }, top(10, dp(54)))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true; clipToPadding = false; setBackgroundColor(0xFF09070F.toInt())
            addView(column, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, i ->
            val b = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val side = maxOf(dp(24), (v.width - dp(520)) / 2)
            v.setPadding(b.left + side, b.top + dp(24), b.right + side, b.bottom + dp(24)); i
        }
        setContentView(scroll)
    }

    private fun top(margin: Int, height: Int = LinearLayout.LayoutParams.WRAP_CONTENT) =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height).apply { topMargin = dp(margin) }

    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s; setTextColor(color); setTextSize(TypedValue.COMPLEX_UNIT_DIP, size); setLineSpacing(0f, 1.12f)
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    private fun button(s: String, main: Boolean) = text(s, 16f, if (main) 0xFF1B0B3B.toInt() else Color.WHITE, bold = true).apply {
        gravity = Gravity.CENTER; isClickable = true; isFocusable = true; accessibilityDelegate = AsButton
        background = GradientDrawable().apply { cornerRadius = dp(27).toFloat(); setColor(if (main) 0xFFC9B3FF.toInt() else 0xFF241F31.toInt()) }
    }

    private object AsButton : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: android.view.accessibility.AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info); info.className = "android.widget.Button"
        }
    }
}
