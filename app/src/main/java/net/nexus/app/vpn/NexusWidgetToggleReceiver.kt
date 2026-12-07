package net.nexus.app.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Widget buttons. Not exported (android:exported="false"), so only this app's own PendingIntents
 * can reach it: other apps can't switch the VPN or the server through the widgets.
 */
class NexusWidgetToggleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NexusWidgets.ACTION_NEXT -> NexusWidgets.next(context)
            NexusWidgets.ACTION_AUTO -> NexusWidgets.auto(context)
            // old placed widgets send no action: treat as the power button
            else -> NexusWidgets.toggle(context)
        }
    }
}
