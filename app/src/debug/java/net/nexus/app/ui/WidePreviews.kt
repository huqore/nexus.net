package net.nexus.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import net.nexus.app.MainViewModel
import net.nexus.app.data.DesignStyle

/** Wide layout (tablet, phone on its side, Quest window) as MainActivity draws it. Debug only. */
@Composable
private fun WideHarness(style: DesignStyle, connected: Boolean = true, wide: Boolean = true, size: net.nexus.app.data.ButtonSize = net.nexus.app.data.ButtonSize.NORMAL, appearance: Boolean = false) {
    val app = LocalContext.current.applicationContext as Application
    val vm = remember {
        fun s(name: String, ping: Int) = net.nexus.app.data.Server(
            id = name, name = name, protocol = "vless", network = "xhttp", security = "reality", source = "LINK", pingMs = ping,
        )
        net.nexus.app.data.Store(app).saveProviders(
            listOf(
                net.nexus.app.data.Provider(
                    id = "demo", name = "Demo", url = null,
                    servers = listOf(
                        s("🇩🇪 Германия Wi-Fi", 38), s("🇫🇮 Финляндия Wi-Fi", 45), s("🇳🇱 Нидерланды Wi-Fi", 52),
                        s("🇸🇪 Швеция Wi-Fi", 61), s("Эстония", 89), s("Албания", 140),
                        s("LTE #1 | WL bypass", 64), s("LTE #2 | WL bypass", 71),
                    ),
                    total = 200L * 1024 * 1024 * 1024, download = 37L * 1024 * 1024 * 1024,
                )
            )
        )
        MainViewModel(app).also { it.setButtonSize(size) }
    }
    if (connected) net.nexus.app.vpn.VpnState.connected("🇩🇪 Германия Wi-Fi", isAuto = true, serverName = "🇩🇪 Германия Wi-Fi")
    else net.nexus.app.vpn.VpnState.disconnected()
    NexusTheme(fontScale = 1f, designStyle = style) {
        if (wide) CompositionLocalProvider(LocalWideLayout provides true) {
            val short = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 560
            Row(Modifier.fillMaxSize()) {
                WideNavRail(homeSelected = true, onHome = {}, onSettings = {})
                Box(Modifier.weight(0.9f).fillMaxHeight()) { ConnectScreen(vm, onToggle = {}, onAddServers = {}) }
                Box(Modifier.weight(1.1f).fillMaxHeight()) { ServersScreen(vm, header = if (short) ServersHeader.NONE else ServersHeader.TITLE, bottomPad = 16.dp) }
            }
        } else Box(Modifier.fillMaxSize()) {
            navTabsState.value = if (size == net.nexus.app.data.ButtonSize.COMPACT) listOf(Tab.CONNECT, Tab.SETTINGS) else listOf(Tab.CONNECT, Tab.SERVERS, Tab.SETTINGS)
            if (appearance) SettingsScreen(vm, initialSubscreen = SettingsSubscreen.APPEARANCE) else ConnectScreen(vm, onToggle = {}, onAddServers = {})
            FloatingNavBar(selected = Tab.CONNECT, onSelect = {}, modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
        }
    }
}

@Preview(name = "W Landscape M", widthDp = 860, heightDp = 400) @Composable fun W_Landscape_M() = WideHarness(DesignStyle.MATERIAL3)
@Preview(name = "W Landscape G", widthDp = 860, heightDp = 400) @Composable fun W_Landscape_G() = WideHarness(DesignStyle.LIQUID_GLASS, connected = false)
@Preview(name = "W Tablet M", widthDp = 1280, heightDp = 800) @Composable fun W_Tablet_M() = WideHarness(DesignStyle.MATERIAL3)
@Preview(name = "W Tablet F", widthDp = 1280, heightDp = 800) @Composable fun W_Tablet_F() = WideHarness(DesignStyle.FLUENT, connected = false)
@Preview(name = "W Bug dialog", widthDp = 400, heightDp = 860)
@Composable fun W_Bug_Dialog() = NexusTheme(fontScale = 1f) { BugReportDialog(user = null, afterCrash = true, onDismiss = {}) }
@Preview(name = "W Compact M", widthDp = 400, heightDp = 860) @Composable fun W_Compact_M() = WideHarness(DesignStyle.MATERIAL3, wide = false, size = net.nexus.app.data.ButtonSize.COMPACT)
@Preview(name = "W Compact F off", widthDp = 400, heightDp = 860) @Composable fun W_Compact_F() = WideHarness(DesignStyle.FLUENT, connected = false, wide = false, size = net.nexus.app.data.ButtonSize.COMPACT)
@Preview(name = "W Compact G", widthDp = 400, heightDp = 860) @Composable fun W_Compact_G() = WideHarness(DesignStyle.LIQUID_GLASS, wide = false, size = net.nexus.app.data.ButtonSize.COMPACT)
@Preview(name = "W Normal M off", widthDp = 371, heightDp = 805) @Composable fun W_Normal_M_off() = WideHarness(DesignStyle.MATERIAL3, connected = false, wide = false)
@Preview(name = "W Appear compact M", widthDp = 400, heightDp = 2600) @Composable fun W_Appear_Compact_M() = WideHarness(DesignStyle.MATERIAL3, wide = false, size = net.nexus.app.data.ButtonSize.COMPACT, appearance = true)

@Composable
private fun SandboxHarness(size: net.nexus.app.data.ButtonSize, style: DesignStyle) {
    val app = LocalContext.current.applicationContext as Application
    val vm = remember { MainViewModel(app).also { it.setButtonSize(size); it.setDesignStyle(style) } }
    val settings = vm.settings.value
    NexusTheme(fontScale = 1f, designStyle = style) {
        Box(Modifier.fillMaxSize().padding(16.dp)) { AppearanceSandbox(settings, vm, initialOpen = 1) }
    }
}
@Preview(name = "X Sandbox compact M", widthDp = 400, heightDp = 900) @Composable fun X_Sandbox_Compact_M() = SandboxHarness(net.nexus.app.data.ButtonSize.COMPACT, DesignStyle.MATERIAL3)
