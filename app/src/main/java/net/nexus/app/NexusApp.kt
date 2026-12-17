package net.nexus.app

import android.app.Application
import net.nexus.app.data.ApiHosts

class NexusApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Crash capture and event journal for bug reports (see diag/Diag)
        net.nexus.app.diag.Diag.install(this)
        // 5.2 test builds had a photo on the power button; the feature is gone, so is its file
        runCatching { java.io.File(filesDir, "custom/button.jpg").delete() }
        // Cat-rabbit market settings saved from the server last time (prices, odds, skins)
        runCatching { net.nexus.app.ui.CatCatalog.init(this) }
        // Remembered working domain and the server-provided domain list (see ApiHosts)
        ApiHosts.init(this)
        val cm = getSystemService(android.net.ConnectivityManager::class.java)
        net.nexus.app.core.ConfigBuilder.networkKey = { cm?.activeNetwork?.toString() ?: "" }
        // Background update check every 6 h, posts a notification when a new version is out
        net.nexus.app.update.UpdateCheckJob.schedule(this)
    }
}
