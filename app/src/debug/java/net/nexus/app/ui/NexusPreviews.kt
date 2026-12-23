package net.nexus.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import net.nexus.app.MainViewModel
import net.nexus.app.data.AppTheme
import net.nexus.app.data.ButtonSize
import net.nexus.app.data.DesignStyle
import net.nexus.app.vpn.VpnState

/** The NEXUS style on real screens (debug only). [st]: 0 off, 1 connecting, 2 on, 3 error. */
@Composable
private fun NexusHarness(
    st: Int = 2, tab: Tab = Tab.CONNECT, sub: SettingsSubscreen = SettingsSubscreen.MAIN, theme: AppTheme = AppTheme.BASE,
    grid: Boolean = false, light: Boolean = false, wide: Boolean = false, compact: Boolean = false, small: Boolean = false, amoled: Boolean = false, pick: String? = null, plain: Boolean = false,
    accent: Int = 0xFF8B5CF6.toInt(), bg: Int = 0xFF0A0812.toInt(), flat: Boolean = false, user: Boolean = false,
) {
    LiquidBackdrop.disabled = flat // Android 8-12: the painted drop
    val app = LocalContext.current.applicationContext as Application
    val vm = remember {
        fun s(name: String, ping: Int) = net.nexus.app.data.Server(id = name, name = name, protocol = "vless", network = "xhttp", security = "reality", source = "LINK", pingMs = ping)
        net.nexus.app.data.Store(app).saveProviders(listOf(net.nexus.app.data.Provider(
            id = "demo", name = "Demo", url = null, total = 200L shl 30, download = 37L shl 30,
            servers = listOf(s("🇩🇪 Германия Wi-Fi", 38), s("🇫🇮 Финляндия Wi-Fi", 45), s("🇳🇱 Нидерланды Wi-Fi", 52), s("🇸🇪 Швеция Wi-Fi", 61), s("Эстония", 89), s("Албания", 140), s("LTE #1 | WL bypass", 64), s("LTE #2 | WL bypass", 71)) +
                if (small || pick != null) listOf(s("🇩🇪 Германия 2 Wi-Fi", 35), s("🇸🇪 Швеция 2 Wi-Fi", 58), s("Польша", 44), s("🇳🇱 LTE #3 | WL bypass", 63)) else emptyList(),
        )))
        net.nexus.app.data.Store(app).saveTelegramUser(null)
        MainViewModel(app).also { it.setDesignStyle(DesignStyle.NEXUS); it.setNexusGrid(grid); it.setAppTheme(theme); it.setNavCompact(compact); it.setButtonSize(if (small) ButtonSize.COMPACT else ButtonSize.NORMAL); it.select(pick ?: net.nexus.app.data.Store.AUTO_SERVER_ID) }.also {
            // shown only: a user saved in the store would start a real sync with the server
            if (user) it.telegramUser.value =
                net.nexus.app.auth.TelegramUser("@demo_with_a_long_name", telegramId = 1000000001, expireAt = "2027-06-30T00:00:00Z", usedTrafficBytes = 37L shl 30, trafficLimitBytes = 200L shl 30)
        }
    }
    val de = pick ?: "🇩🇪 Германия Wi-Fi"
    remember { Perf.init(app, plain) }
    val globe = small && !wide; NexusScene.globe = globe
    when (st) { 0 -> VpnState.disconnected(); 1 -> VpnState.connecting(de, serverName = de); 2 -> VpnState.connected(de, isAuto = pick == null, serverName = de)
        4 -> { VpnState.connecting(net.nexus.app.data.Store.AUTO_SERVER_ID, isAuto = true); VpnState.scanning(setOf("🇩🇪 Германия Wi-Fi", "🇫🇮 Финляндия Wi-Fi", "🇳🇱 Нидерланды Wi-Fi", "🇸🇪 Швеция Wi-Fi", "Эстония", "Албания", "Польша"), mapOf("Эстония" to 89, "Польша" to 44, "🇳🇱 Нидерланды Wi-Fi" to 52, "Албания" to 140)) }
        else -> VpnState.failed("demo") }
    NexusScene.home = tab == Tab.CONNECT || globe && tab == Tab.SERVERS
    navTabsState.value = listOf(Tab.CONNECT, Tab.SERVERS, Tab.SETTINGS)
    NexusTheme(appTheme = theme, designStyle = DesignStyle.NEXUS, nexusGrid = grid, lightMode = light, amoled = amoled, customAccent = accent, customBg = bg) {
        val settings by vm.settings.collectAsState()
        if (wide) CompositionLocalProvider(LocalWideLayout provides true) {
            Row(Modifier.fillMaxSize()) {
                WideNavRail(homeSelected = tab != Tab.SETTINGS, onHome = {}, onSettings = {}, compact = compact)
                if (tab == Tab.SETTINGS) Box(Modifier.weight(1f)) { SettingsScreen(vm, initialSubscreen = sub) }
                else {
                    val short = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 560
                    Box(Modifier.weight(.9f).fillMaxHeight()) { ConnectScreen(vm, onToggle = {}, onAddServers = {}) }
                    Box(Modifier.weight(1.1f).fillMaxHeight()) { ServersScreen(vm, header = if (short) ServersHeader.NONE else ServersHeader.TITLE, bottomPad = 16.dp) }
                }
            }
        } else Box(Modifier.fillMaxSize()) {
            if (globe && tab == Tab.SERVERS) ConnectScreen(vm, onToggle = {}, onAddServers = {}, serversOpen = true)
            else when (tab) {
                Tab.CONNECT -> ConnectScreen(vm, onToggle = {}, onAddServers = {})
                Tab.SERVERS -> ServersScreen(vm)
                Tab.SETTINGS -> SettingsScreen(vm, initialSubscreen = sub)
            }
            FloatingNavBar(selected = tab, onSelect = {}, modifier = Modifier.align(Alignment.BottomCenter), compact = settings.navCompact)
        }
    }
}

@Composable
private fun NexusSandbox(open: Int, small: Boolean = false) {
    val app = LocalContext.current.applicationContext as Application
    val vm = remember { MainViewModel(app).also { it.setDesignStyle(DesignStyle.NEXUS); it.setNexusGrid(false); it.setButtonSize(if (small) ButtonSize.COMPACT else ButtonSize.NORMAL); it.setNavCompact(false) } }
    VpnState.disconnected()
    NexusTheme(designStyle = DesignStyle.NEXUS) {
        val settings by vm.settings.collectAsState()
        Box(Modifier.fillMaxSize().padding(16.dp)) { AppearanceSandbox(settings, vm, initialOpen = open) }
    }
}

@Preview(name = "NX on", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_On() = NexusHarness()
@Preview(name = "NX lte", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Lte() = NexusHarness(pick = "🇳🇱 LTE #3 | WL bypass", theme = AppTheme.RAIN)
@Preview(name = "NX lte off", widthDp = 360, heightDp = 640, locale = "ru") @Composable fun NX_Lte_Off() = NexusHarness(0, pick = "🇳🇱 LTE #3 | WL bypass")
@Preview(name = "NX lte narrow", widthDp = 320, heightDp = 568, locale = "ru") @Composable fun NX_Lte_Narrow() = NexusHarness(pick = "🇳🇱 LTE #3 | WL bypass", light = true)
@Preview(name = "NX credits", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Credits() = NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.CREDITS, theme = AppTheme.RAIN)
@Preview(name = "NX credits light", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Credits_Light() = NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.CREDITS, light = true)
@Preview(name = "NX credits small", widthDp = 320, heightDp = 568) @Composable fun NX_Credits_Small() = NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.CREDITS)
@Preview(name = "NX credits live", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Credits_Live() = CompositionLocalProvider(androidx.compose.ui.platform.LocalInspectionMode provides false) { NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.CREDITS) }
@Preview(name = "NX off grid", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Off_Grid() = NexusHarness(0, grid = true)
@Preview(name = "NX on grid", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_On_Grid() = NexusHarness(2, grid = true)
@Preview(name = "NX connecting", widthDp = 360, heightDp = 640, locale = "ru") @Composable fun NX_Connecting_Small() = NexusHarness(1)
@Preview(name = "NX narrow", widthDp = 320, heightDp = 568, locale = "ru") @Composable fun NX_Narrow() = NexusHarness(2, compact = true)
@Preview(name = "NX light", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Light() = NexusHarness(light = true)
@Preview(name = "NX error amoled", widthDp = 393, heightDp = 852) @Composable fun NX_Error_Amoled() = NexusHarness(3, amoled = true)
@Preview(name = "NX red", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Red() = NexusHarness(theme = AppTheme.CUSTOM, accent = 0xFFE11D48.toInt(), bg = 0xFF120609.toInt())
@Preview(name = "GL on", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun GL_On() = NexusHarness(small = true)
@Preview(name = "GL scan", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun GL_Scan() = NexusHarness(4, small = true)
@Preview(name = "GL ash", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun GL_Ash() = NexusHarness(2, small = true, theme = AppTheme.ASH)
@Preview(name = "NX ash", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Ash() = NexusHarness(2, grid = true, theme = AppTheme.ASH)
@Preview(name = "NX white grid", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_White_Grid() = NexusHarness(2, grid = true, theme = AppTheme.WHITE_SCREEN)
@Preview(name = "FX Rain Home", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Rain_Home() = NexusHarness(2, flat = true, theme = AppTheme.RAIN)
@Preview(name = "FX Rain Orb", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Rain_Orb() = NexusHarness(2, small = true, theme = AppTheme.RAIN)
@Preview(name = "FX Meteor Home", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Meteor_Home() { fallStart = 21.3f; NexusHarness(2, flat = true, theme = AppTheme.METEOR) }
@Preview(name = "FX Meteor Orb", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Meteor_Orb() = NexusHarness(2, small = true, theme = AppTheme.METEOR)
@Preview(name = "FX Maple Home", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Maple_Home() = NexusHarness(2, flat = true, theme = AppTheme.MAPLE)
@Preview(name = "FX Maple Orb", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Maple_Orb() = NexusHarness(2, small = true, theme = AppTheme.MAPLE)
@Preview(name = "FX Meadow Home", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Meadow_Home() = NexusHarness(2, flat = true, theme = AppTheme.MEADOW)
@Preview(name = "FX Meadow Orb", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Meadow_Orb() = NexusHarness(2, small = true, theme = AppTheme.MEADOW)
@Preview(name = "FX Prism Home", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Prism_Home() = NexusHarness(2, flat = true, theme = AppTheme.PRISM)
@Preview(name = "FX Prism Off", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Prism_Off() = NexusHarness(0, flat = true, theme = AppTheme.PRISM)
@Preview(name = "FX Prism Light", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Prism_Light() = NexusHarness(2, flat = true, light = true, theme = AppTheme.PRISM)
@Preview(name = "FX Prism Orb", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun FX_Prism_Orb() = NexusHarness(2, small = true, theme = AppTheme.PRISM)
@Preview(name = "GL off", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun GL_Off() = NexusHarness(0, small = true)
@Preview(name = "GL busy", widthDp = 360, heightDp = 780, locale = "ru") @Composable fun GL_Busy() = NexusHarness(1, small = true)
@Preview(name = "GL error", widthDp = 393, heightDp = 852) @Composable fun GL_Error_Amoled() = NexusHarness(3, small = true, amoled = true)
@Preview(name = "GL small", widthDp = 360, heightDp = 640, locale = "ru") @Composable fun GL_Small() = NexusHarness(2, small = true, pick = "Албания")
@Preview(name = "GL narrow", widthDp = 320, heightDp = 568, locale = "ru") @Composable fun GL_Narrow() = NexusHarness(0, small = true, compact = true)
@Preview(name = "GL light", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun GL_Light() = NexusHarness(2, small = true, light = true, theme = AppTheme.BLUE_SCREEN)
@Preview(name = "GL light off", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun GL_Light_Off() = NexusHarness(0, small = true, light = true)
@Preview(name = "GL wl green", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun GL_Wl() = NexusHarness(2, small = true, theme = AppTheme.GREEN_SCREEN, pick = "🇳🇱 LTE #3 | WL bypass")
@Preview(name = "GL servers", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun GL_Servers() = NexusHarness(2, tab = Tab.SERVERS, small = true)
@Preview(name = "GL servers light", widthDp = 360, heightDp = 640, locale = "ru") @Composable fun GL_Servers_Light() = NexusHarness(0, tab = Tab.SERVERS, small = true, light = true, pick = "Польша")
@Preview(name = "GL plain", widthDp = 360, heightDp = 780, locale = "ru") @Composable fun GL_Plain() = NexusHarness(2, small = true, plain = true)
@Preview(name = "GL sandbox", widthDp = 360, heightDp = 820, locale = "ru") @Composable fun GL_Sandbox() = NexusSandbox(1, small = true)
@Preview(name = "NX servers", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Servers() = NexusHarness(tab = Tab.SERVERS)
@Preview(name = "NX settings", widthDp = 393, heightDp = 1500, locale = "ru") @Composable fun NX_Settings() = NexusHarness(tab = Tab.SETTINGS)
@Preview(name = "NX appear", widthDp = 393, heightDp = 2600, locale = "ru") @Composable fun NX_Appear() = NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.APPEARANCE)
@Preview(name = "NX tablet", widthDp = 1280, heightDp = 800, locale = "ru") @Composable fun NX_Tablet() = NexusHarness(wide = true)
@Preview(name = "NX tablet appear", widthDp = 1100, heightDp = 1100, locale = "ru") @Composable fun NX_Tablet_Appear() = NexusHarness(wide = true, tab = Tab.SETTINGS, sub = SettingsSubscreen.APPEARANCE)
@Preview(name = "NX tablet flat", widthDp = 1280, heightDp = 800, locale = "ru") @Composable fun NX_Tablet_Flat() = NexusHarness(wide = true, flat = true)
@Preview(name = "NX flat off", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Flat_Off() = NexusHarness(0, flat = true)
@Preview(name = "NX flat light", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Flat_Light() = NexusHarness(2, flat = true, light = true)
@Preview(name = "NX flat on", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Flat_On() = NexusHarness(2, flat = true, grid = true)
@Preview(name = "NX landscape", widthDp = 860, heightDp = 400, locale = "ru") @Composable fun NX_Landscape() = NexusHarness(wide = true, compact = true)
@Preview(name = "NX memes", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun NX_Memes() = NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.MEMES, grid = true)
@Preview(name = "NX sandbox style", widthDp = 360, heightDp = 760, locale = "ru") @Composable fun NX_Sandbox_Style() = NexusSandbox(0)
@Preview(name = "NX sandbox button", widthDp = 360, heightDp = 760, locale = "ru") @Composable fun NX_Sandbox_Button() = NexusSandbox(1)
@Preview(name = "NX sandbox nav", widthDp = 360, heightDp = 760, locale = "ru") @Composable fun NX_Sandbox_Nav() = NexusSandbox(2)
@Preview(name = "NX sandbox bg", widthDp = 360, heightDp = 760, locale = "ru") @Composable fun NX_Sandbox_Bg() = NexusSandbox(3)
@Preview(name = "NX servers narrow", widthDp = 320, heightDp = 900, locale = "ru") @Composable fun NX_Servers_Narrow() = NexusHarness(tab = Tab.SERVERS, amoled = true)
@Preview(name = "NX servers light", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun NX_Servers_Light() = NexusHarness(tab = Tab.SERVERS, light = true)
@Preview(name = "NX settings light", widthDp = 371, heightDp = 1500, locale = "ru") @Composable fun NX_Settings_Light() = NexusHarness(tab = Tab.SETTINGS, light = true)
@Preview(name = "NX appear light", widthDp = 371, heightDp = 2300, locale = "ru") @Composable fun NX_Appear_Light() = NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.APPEARANCE, light = true, theme = AppTheme.BLUE_SCREEN)
@Preview(name = "NX appear narrow", widthDp = 320, heightDp = 2300, locale = "ru") @Composable fun NX_Appear_Narrow() = NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.APPEARANCE, amoled = true, theme = AppTheme.GREEN_SCREEN)
@Preview(name = "NX connection", widthDp = 371, heightDp = 1100, locale = "ru") @Composable fun NX_Connection() = NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.CONNECTION)
@Preview(name = "NX account", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun NX_Account() = NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.ACCOUNT, user = true)
@Preview(name = "NX apps", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun NX_Apps() = NexusHarness(tab = Tab.SETTINGS, sub = SettingsSubscreen.APP_PICKER)
@Preview(name = "NX app rows", widthDp = 371, heightDp = 300, locale = "ru") @Composable fun NX_App_Rows() = NexusTheme(designStyle = DesignStyle.NEXUS) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(16.dp)) {
        NexusAppRow(null, "Приложение с очень длинным названием", "com.example.long.package.name.demo", true, first = true, last = false) {}
        NexusAppRow(null, "Demo", "com.example.demo", false, first = false, last = false) {}
        NexusAppRow(null, "Demo 2", "com.example.demo2", true, first = false, last = true) {}
    }
}

@Composable
private fun NexusOnb(step: Int, light: Boolean = false) {
    val app = LocalContext.current.applicationContext as Application
    val vm = remember { MainViewModel(app) }
    VpnState.disconnected(); NexusScene.home = true
    NexusTheme(designStyle = DesignStyle.NEXUS, lightMode = light) { OnboardingScreen(vm, initialStep = step) }
}
@Preview(name = "NX onb lang", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun NX_Onb_Lang() = NexusOnb(0)
@Preview(name = "NX onb way", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun NX_Onb_Way() = NexusOnb(1)
@Preview(name = "NX onb site", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun NX_Onb_Site() = NexusOnb(2)
@Preview(name = "NX onb lang small", widthDp = 320, heightDp = 568, locale = "ru") @Composable fun NX_Onb_Lang_Small() = NexusOnb(0, true)
@Preview(name = "NX onb way small", widthDp = 320, heightDp = 568, locale = "ru") @Composable fun NX_Onb_Way_Small() = NexusOnb(1, true)
@Preview(name = "NX onb site small", widthDp = 320, heightDp = 568, locale = "ru") @Composable fun NX_Onb_Site_Small() = NexusOnb(2, true)
@Preview(name = "NX hold", widthDp = 371, heightDp = 500, locale = "ru") @Composable fun NX_Hold() = NexusTheme(designStyle = DesignStyle.NEXUS) {
    Box(Modifier.fillMaxSize()) {
        var on by remember { androidx.compose.runtime.mutableStateOf<HoldTarget?>(HoldTarget(net.nexus.app.data.Server(id = "a", name = "a", protocol = "vless", network = "tcp", security = "reality", source = "LINK"), androidx.compose.ui.geometry.Offset(400f, 300f))) }
        ServerHoldMenu(on, {}, {}, { on = null })
    }
}
@Preview(name = "NX hold flat", widthDp = 371, heightDp = 420, locale = "ru") @Composable fun NX_HoldStill() = NexusTheme(designStyle = DesignStyle.NEXUS) {
    Box(Modifier.fillMaxSize()) { NexusHoldMenu(1f, 180.dp, 50.dp, 100.dp, 264.dp, 60.dp, true, {}, {}) }
}
@Preview(name = "NX parts", widthDp = 371, heightDp = 760, locale = "ru") @Composable fun NX_Parts() = NexusPartsSheet(false)
@Preview(name = "NX parts light", widthDp = 371, heightDp = 760, locale = "ru") @Composable fun NX_Parts_Light() = NexusPartsSheet(true)
@Composable private fun NexusPartsSheet(light: Boolean) = NexusTheme(designStyle = DesignStyle.NEXUS, lightMode = light) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        NexusButton("Войти через Telegram", NexusIcons.Send) {}
        NexusButton("Открыть за 3 дня", null, sub = "останется 12 дней") {}
        NexusButton("busy", null, Modifier, busy = true) {}
        NexusButton("Недоступно", null, Modifier, enabled = false) {}
        NexusButton("Подтвердить", null, color = NX.red, ink = androidx.compose.ui.graphics.Color.White) {}
        NexusPill("Отмена", null) {}
        NexusInput("", {}, "Логин"); NexusInput("robert", {}, "Логин", error = true); NexusInput("", {}, "Что случилось? (необязательно)", lines = 3)
        Row { NxSpinner(18.dp, NX.accent); NxSpinner(56.dp, NX.accent, 4.dp); NexusBadge(NexusIcons.Bug, NX.red); NexusIconButton(NexusIcons.Plus, null) {}; NexusTextButton("Закрыть") {} }
        NxColorSlider(.4f, 0f..1f, androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(androidx.compose.ui.graphics.Color.Red, androidx.compose.ui.graphics.Color.Blue))) {}
    }
}
@Preview(name = "NX notice", widthDp = 340, heightDp = 260, locale = "ru") @Composable fun NX_Notice() = androidx.compose.foundation.layout.Column {
    for (l in listOf(false, true)) Box(Modifier.height(125.dp)) { NexusTheme(designStyle = DesignStyle.NEXUS, lightMode = l) { Box(Modifier.padding(12.dp)) { InAppSubscriptionNotification(2, {}, {}) } } }
}

@Composable
private fun StyleSandbox(style: DesignStyle, light: Boolean = false, grid: Boolean = false, theme: AppTheme = AppTheme.BASE, amoled: Boolean = false) {
    val app = LocalContext.current.applicationContext as Application
    val vm = remember { MainViewModel(app).also { it.setDesignStyle(style); it.setNexusGrid(grid); it.setButtonSize(ButtonSize.NORMAL); it.setNavCompact(false) } }
    VpnState.disconnected()
    NexusTheme(appTheme = theme, designStyle = style, lightMode = light, amoled = amoled) {
        val settings by vm.settings.collectAsState()
        Box(Modifier.fillMaxSize().padding(16.dp)) { AppearanceSandbox(settings, vm, initialOpen = 0) }
    }
}
@Preview(name = "NX box winter", widthDp = 371, heightDp = 660, locale = "ru") @Composable fun NX_Box_Winter() = StyleSandbox(DesignStyle.NEXUS, grid = true, theme = AppTheme.WINTER, amoled = true)
@Preview(name = "NX box light", widthDp = 320, heightDp = 660, locale = "ru") @Composable fun NX_Box_Light() = StyleSandbox(DesignStyle.NEXUS, light = true, grid = true)
@Preview(name = "S box M", widthDp = 371, heightDp = 660, locale = "ru") @Composable fun S_Box_M() = StyleSandbox(DesignStyle.MATERIAL3, theme = AppTheme.WINTER, amoled = true)
@Preview(name = "S box G", widthDp = 371, heightDp = 660, locale = "ru") @Composable fun S_Box_G() = StyleSandbox(DesignStyle.LIQUID_GLASS)
@Preview(name = "S box F", widthDp = 371, heightDp = 660, locale = "ru") @Composable fun S_Box_F() = StyleSandbox(DesignStyle.FLUENT)
@Preview(name = "S box M light", widthDp = 320, heightDp = 660, locale = "ru") @Composable fun S_Box_M_Light() = StyleSandbox(DesignStyle.MATERIAL3, light = true)
