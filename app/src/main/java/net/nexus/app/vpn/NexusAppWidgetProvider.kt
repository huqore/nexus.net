package net.nexus.app.vpn

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import net.nexus.app.MainActivity
import net.nexus.app.R
import net.nexus.app.data.Server
import net.nexus.app.data.Store
import net.nexus.app.ui.HapticManager
import net.nexus.app.ui.HapticType
import net.nexus.app.ui.cleanServerName

/** 2x2: status, server, big power button. Kept under the old class name so placed widgets survive. */
class NexusAppWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        NexusWidgets.render(context, manager, ids, NexusWidgets.Kind.MAIN)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) =
        NexusWidgets.render(context, manager, intArrayOf(id), NexusWidgets.Kind.MAIN)

    companion object {
        /** Kept for the service / tile callers: refreshes every NEXUS widget of every size. */
        fun updateAllWidgets(context: Context) = NexusWidgets.updateAll(context)
        fun handleToggle(context: Context) = NexusWidgets.toggle(context)
    }
}

/** 1x1: one power button. */
class NexusWidgetSmall : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        NexusWidgets.render(context, manager, ids, NexusWidgets.Kind.SMALL)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) =
        NexusWidgets.render(context, manager, intArrayOf(id), NexusWidgets.Kind.SMALL)
}

/** 4x1: power, server and status, live session timer, next server. */
class NexusWidgetStrip : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        NexusWidgets.render(context, manager, ids, NexusWidgets.Kind.STRIP)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) =
        NexusWidgets.render(context, manager, intArrayOf(id), NexusWidgets.Kind.STRIP)
}

/** 4x2: status and timer, server, connect / next server / auto-select. */
class NexusWidgetPanel : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        NexusWidgets.render(context, manager, ids, NexusWidgets.Kind.PANEL)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) =
        NexusWidgets.render(context, manager, intArrayOf(id), NexusWidgets.Kind.PANEL)
}

/**
 * One renderer for all widget sizes. Every button goes through [NexusWidgetToggleReceiver], which is
 * not exported, by explicit PendingIntents (immutable), so other apps can't drive the VPN through it.
 */
object NexusWidgets {
    enum class Kind(val layout: Int, val provider: Class<*>) {
        MAIN(R.layout.widget_nexus, NexusAppWidgetProvider::class.java),
        SMALL(R.layout.widget_small, NexusWidgetSmall::class.java),
        STRIP(R.layout.widget_strip, NexusWidgetStrip::class.java),
        PANEL(R.layout.widget_panel, NexusWidgetPanel::class.java),
    }

    const val ACTION_TOGGLE = "net.nexus.app.widget.TOGGLE"
    const val ACTION_NEXT = "net.nexus.app.widget.NEXT"
    const val ACTION_AUTO = "net.nexus.app.widget.AUTO"

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val snap by lazy { runCatching { snapshot(context) }.getOrNull() }
        Kind.entries.forEach { k ->
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, k.provider)) }.getOrNull()
            if (ids != null && ids.isNotEmpty()) snap?.let { render(context, manager, ids, k, it) }
        }
    }

    private fun active() = VpnState.status.value.let { it == VpnStatus.CONNECTED || it == VpnStatus.CONNECTING }

    fun toggle(context: Context) {
        val settings = Store(context).loadSettings()
        HapticManager.trigger(context, settings.hapticIntensity, HapticType.TOGGLE)
        if (active()) {
            NexusVpnService.stop(context)
        } else if (VpnService.prepare(context) == null) {
            NexusVpnService.start(context, settings.selectedServerId ?: Store.AUTO_SERVER_ID)
        } else {
            // no VPN permission yet: the button already opens the app for that (see render)
            openApp(context, connect = true)
        }
        updateAll(context)
    }

    /** Cycles Auto -> server 1 -> server 2 -> ... -> Auto; reconnects right away if the VPN is on. */
    fun next(context: Context) = select(context) { current, servers ->
        val order = listOf(Store.AUTO_SERVER_ID) + servers.map { it.id }
        val i = order.indexOf(current ?: Store.AUTO_SERVER_ID)
        order[(i + 1).mod(order.size)]
    }

    fun auto(context: Context) = select(context) { _, _ -> Store.AUTO_SERVER_ID }

    private fun select(context: Context, pick: (String?, List<Server>) -> String) {
        val store = Store(context)
        val settings = store.loadSettings()
        val servers = store.loadProviders().flatMap { it.servers }
        val id = pick(settings.selectedServerId, servers)
        HapticManager.trigger(context, settings.hapticIntensity, HapticType.TICK)
        if (id == Store.AUTO_SERVER_ID) store.autoLockedServerId = null
        if (id != settings.selectedServerId) {
            store.saveSettings(settings.copy(selectedServerId = id))
            servers.firstOrNull { it.id == id }?.let { s ->
                context.getSharedPreferences("selection", Context.MODE_PRIVATE).edit()
                    .putString("name", s.name).putBoolean("wl", Store.isWlBypass(s)).apply()
            }
            if (active()) NexusVpnService.start(context, id)
        }
        updateAll(context)
    }

    private fun openApp(context: Context, connect: Boolean) {
        runCatching { context.startActivity(appIntent(context, connect)) }
    }

    private fun appIntent(context: Context, connect: Boolean) =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (connect) putExtra(MainActivity.EXTRA_WIDGET_CONNECT, true)
        }

    private fun action(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code,
        Intent(context, NexusWidgetToggleReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /**
     * What a widget shows at a given size (dp). Every NEXUS widget can be resized to anything from
     * 1x1 up: one row -> button / strip (timer and next button appear as it widens), taller -> the
     * 2x2 card, wide and tall -> the panel. The four entries in the picker only differ in start size.
     */
    private data class Variant(val kind: Kind, val timer: Boolean = true, val next: Boolean = true)

    private fun variantFor(w: Float, h: Float): Variant = when {
        w < 100f -> Variant(Kind.SMALL)
        h < 100f -> when {
            w < 170f -> Variant(Kind.STRIP, timer = false, next = false) // 1x2
            w < 240f -> Variant(Kind.STRIP, timer = false)                // 1x3
            else -> Variant(Kind.STRIP)                                    // 1x4+
        }
        w < 240f -> Variant(Kind.MAIN)
        else -> Variant(Kind.PANEL)
    }

    /** Size breakpoints for Android 12+, where the launcher picks the layout itself while resizing. */
    private val breakpoints = listOf(
        40f to 40f, 110f to 40f, 170f to 40f, 240f to 40f, 110f to 100f, 240f to 100f,
    )

    /** Everything a widget shows, read once per refresh (not once per size variant). */
    private class Snapshot(
        val settings: net.nexus.app.data.Settings,
        val servers: List<Server>,
        val needsPermission: Boolean,
    )

    private fun snapshot(context: Context): Snapshot {
        val store = Store(context)
        return Snapshot(
            store.loadSettings(),
            store.loadProviders().flatMap { it.servers },
            VpnService.prepare(context) != null,
        )
    }

    fun render(context: Context, manager: AppWidgetManager, ids: IntArray, kind: Kind) {
        val snap = runCatching { snapshot(context) }.getOrNull() ?: return
        render(context, manager, ids, kind, snap)
    }

    private fun render(context: Context, manager: AppWidgetManager, ids: IntArray, kind: Kind, snap: Snapshot) {
        ids.forEach { id ->
            runCatching {
                val views = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    RemoteViews(breakpoints.associate { (w, h) -> android.util.SizeF(w, h) to build(context, variantFor(w, h), snap) })
                } else {
                    // older launchers: pick from the reported size (portrait: min width x max height)
                    val o = manager.getAppWidgetOptions(id)
                    val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
                    val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
                    build(context, if (w > 0 && h > 0) variantFor(w.toFloat(), h.toFloat()) else Variant(kind), snap)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }

    private fun color(context: Context, id: Int) = ContextCompat.getColor(context, id)

    private fun build(context: Context, variant: Variant, snap: Snapshot): RemoteViews {
        val kind = variant.kind
        val v = RemoteViews(context.packageName, kind.layout)
        val settings = snap.settings
        val selected = snap.servers.firstOrNull { it.id == settings.selectedServerId }
        val status = VpnState.status.value
        val on = status == VpnStatus.CONNECTED
        val busy = status == VpnStatus.CONNECTING
        val isAuto = settings.selectedServerId == null || settings.selectedServerId == Store.AUTO_SERVER_ID
        val hasServers = if (isAuto) snap.servers.isNotEmpty() else selected != null

        val serverName = when {
            isAuto && (on || busy) && VpnState.serverName.value != null -> cleanServerName(VpnState.serverName.value!!)
            isAuto -> context.getString(R.string.auto_server_title)
            else -> selected?.let { cleanServerName(it.name) } ?: context.getString(R.string.choose_server)
        }
        val statusText = context.getString(
            when (status) {
                VpnStatus.CONNECTED -> R.string.status_connected
                VpnStatus.CONNECTING -> R.string.status_connecting
                else -> R.string.status_disconnected
            }
        )
        val statusColor = color(context, when {
            on -> R.color.widget_ok
            busy -> R.color.widget_wait
            else -> R.color.widget_muted
        })
        val dot = when {
            on -> R.drawable.widget_dot_green
            busy -> R.drawable.widget_dot_yellow
            else -> R.drawable.widget_dot_gray
        }
        // permission still missing: the power button opens the app, which asks for it and connects
        val needsPermission = !on && !busy && snap.needsPermission
        val togglePi = if (needsPermission) PendingIntent.getActivity(
            context, 10, appIntent(context, connect = true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ) else action(context, ACTION_TOGGLE, 1)
        val openPi = PendingIntent.getActivity(
            context, 0, appIntent(context, connect = false),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        v.setOnClickPendingIntent(R.id.widget_root, if (kind == Kind.SMALL) togglePi else openPi)
        v.setOnClickPendingIntent(R.id.widget_toggle_btn, togglePi)

        if (kind != Kind.PANEL) {
            // round power button: filled accent while on, tonal container while off
            v.setInt(R.id.widget_toggle_btn, "setBackgroundResource",
                if (on) R.drawable.widget_power_btn_connected else R.drawable.widget_power_btn_disconnected)
            v.setInt(R.id.widget_toggle_btn, "setColorFilter", color(context, when {
                on -> R.color.widget_on_accent
                busy -> R.color.widget_wait
                else -> R.color.widget_on_container
            }))
        }
        if (kind == Kind.SMALL) return v

        v.setTextViewText(R.id.widget_server_name, if (hasServers) serverName else context.getString(R.string.widget_no_servers))
        v.setTextViewText(R.id.widget_status_text, statusText)
        v.setTextColor(R.id.widget_status_text, statusColor)
        v.setImageViewResource(R.id.widget_status_dot, dot)

        if (kind == Kind.MAIN) {
            val sub = when {
                isAuto && !on && !busy -> context.getString(R.string.auto_server_desc)
                isAuto -> context.getString(R.string.auto_server_title)
                else -> ""
            }
            v.setTextViewText(R.id.widget_server_sub, sub)
            v.setViewVisibility(R.id.widget_server_sub, if (sub.isEmpty()) View.GONE else View.VISIBLE)
            return v
        }

        // live session timer: a Chronometer counts on its own, no per-second widget updates
        val since = VpnState.connectedAt.value
        if (on && since > 0 && variant.timer) {
            val base = SystemClock.elapsedRealtime() - (System.currentTimeMillis() - since).coerceAtLeast(0)
            v.setChronometer(R.id.widget_timer, base, null, true)
            v.setViewVisibility(R.id.widget_timer, View.VISIBLE)
        } else {
            v.setChronometer(R.id.widget_timer, SystemClock.elapsedRealtime(), null, false)
            v.setViewVisibility(R.id.widget_timer, View.GONE)
        }
        v.setOnClickPendingIntent(R.id.widget_next_btn, action(context, ACTION_NEXT, 2))
        v.setViewVisibility(R.id.widget_next_btn, if (hasServers && variant.next) View.VISIBLE else View.GONE)

        if (kind == Kind.PANEL) {
            v.setOnClickPendingIntent(R.id.widget_auto_btn, action(context, ACTION_AUTO, 3))
            v.setViewVisibility(R.id.widget_auto_btn, if (hasServers && !isAuto) View.VISIBLE else View.GONE)
            v.setInt(R.id.widget_toggle_btn, "setBackgroundResource",
                if (on || busy) R.drawable.widget_pill_on else R.drawable.widget_pill_off)
            val ink = color(context, if (on || busy) R.color.widget_on_accent else R.color.widget_on_container)
            v.setInt(R.id.widget_toggle_icon, "setColorFilter", ink)
            v.setTextColor(R.id.widget_toggle_text, ink)
            v.setTextViewText(R.id.widget_toggle_text, context.getString(
                if (on || busy) R.string.widget_disconnect else R.string.widget_connect))
        }
        return v
    }
}
