package net.nexus.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import net.nexus.app.data.AppIcon

object AppIconManager {
    fun applyIcon(context: Context, targetIcon: AppIcon) {
        val pm = context.packageManager
        val packageName = context.packageName

        // 1. Enable target alias first so there is always at least one active launcher
        val targetComponent = ComponentName(packageName, targetIcon.aliasName)
        try {
            if (pm.getComponentEnabledSetting(targetComponent) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 2. Disable all other aliases
        (AppIcon.entries.filter { it != targetIcon }.map { it.aliasName } + AppIcon.retiredAliases).forEach { alias ->
            val component = ComponentName(packageName, alias)
            try {
                if (pm.getComponentEnabledSetting(component) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                    pm.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /** The picture of the launcher icon the user picked (used in notifications and the picker). */
    fun avatarRes(icon: AppIcon): Int = when (icon) {
        AppIcon.DEFAULT -> net.nexus.app.R.drawable.ic_avatar_margy_main
        AppIcon.MD3 -> net.nexus.app.R.drawable.ic_avatar_nexus_m3
        AppIcon.MARGY_N -> net.nexus.app.R.drawable.ic_avatar_margyn
        AppIcon.VIOLET_NEXUS -> net.nexus.app.R.drawable.ic_avatar_violet_nexus
        AppIcon.GREY_NEXUS -> net.nexus.app.R.drawable.ic_avatar_grey_nexus
        AppIcon.DARK_SAYKO -> net.nexus.app.R.drawable.ic_avatar_dark_sayko
        AppIcon.WHITE_SAYKO -> net.nexus.app.R.drawable.ic_avatar_white_sayko
        AppIcon.NEXUS_WHITE -> net.nexus.app.R.drawable.ic_avatar_nexus_white
        AppIcon.NEXUS_DARK -> net.nexus.app.R.drawable.ic_avatar_nexus_dark
    }
}
