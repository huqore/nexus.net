package net.nexus.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import net.nexus.app.MainViewModel
import net.nexus.app.data.AppTheme
import net.nexus.app.data.DesignStyle

/** Full-screen harnesses (debug only): real screens with a real ViewModel under Robolectric. */
@Composable
internal fun ScreenHarness(style: DesignStyle, tab: Tab, theme: AppTheme = AppTheme.BASE, sub: SettingsSubscreen = SettingsSubscreen.MAIN, accent: Int = 0xFF8B5CF6.toInt(), bg: Int = 0xFF0A0812.toInt(), amoled: Boolean = false, light: Boolean = false, particles: net.nexus.app.data.CustomParticles? = null, glassLight: Pair<Float, Float>? = null, connected: Boolean = false, compact: Boolean = false, shape: String? = null, flat: Boolean = false) {
    LiquidBackdrop.disabled = flat
    val app = LocalContext.current.applicationContext as Application
    val vm = remember {
        // Seed demo servers so the Servers screen is reviewable (WL vs Wi-Fi split included).
        fun s(name: String, ping: Int) = net.nexus.app.data.Server(
            id = name, name = name, protocol = "vless", network = "xhttp", security = "reality", source = "LINK", pingMs = ping,
        )
        net.nexus.app.data.Store(app).saveProviders(
            listOf(
                net.nexus.app.data.Provider(
                    id = "demo", name = "Demo", url = null,
                    servers = listOf(
                        // Real NEXUS lineup, in the order the app shows it.
                        s("🇩🇪 Германия Wi-Fi", 38), s("🇫🇮 Финляндия Wi-Fi", 45), s("🇳🇱 Нидерланды Wi-Fi", 52),
                        s("🇸🇪 Швеция Wi-Fi", 61), s("Эстония", 89), s("Албания", 140),
                        s("LTE #1 | WL bypass", 64), s("LTE #2 | WL bypass", 71),
                    ),
                    total = 200L * 1024 * 1024 * 1024, download = 37L * 1024 * 1024 * 1024,
                )
            )
        )
        MainViewModel(app).also { m -> m.setAppTheme(theme); particles?.let { m.setCustomTheme(accent, bg, it) }; shape?.let { m.setM3ButtonShape(it) } }
    }
    glassLight?.let { (lx, ly) -> GlassLight.x = lx; GlassLight.y = ly }
    // VpnState is process-global: set it explicitly for every harness so renders do not leak into each other.
    if (connected) net.nexus.app.vpn.VpnState.connected("🇩🇪 Германия Wi-Fi", isAuto = true, serverName = "🇩🇪 Германия Wi-Fi")
    else net.nexus.app.vpn.VpnState.disconnected()
    NexusTheme(appTheme = theme, designStyle = style, customAccent = accent, customBg = bg, amoled = amoled, lightMode = light) {
        Box(Modifier.fillMaxSize()) {
            when (tab) {
                Tab.CONNECT -> ConnectScreen(vm, onToggle = {}, onAddServers = {})
                Tab.SERVERS -> ServersScreen(vm)
                Tab.SETTINGS -> SettingsScreen(vm, initialSubscreen = sub)
            }
            FloatingNavBar(selected = tab, onSelect = {}, modifier = Modifier.align(Alignment.BottomCenter), compact = compact)
        }
    }
}

@Preview(name = "S Connect F", widthDp = 400, heightDp = 860) @Composable fun S_Connect_F() = ScreenHarness(DesignStyle.FLUENT, Tab.CONNECT)
@Preview(name = "S Connect M", widthDp = 400, heightDp = 860) @Composable fun S_Connect_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT)
@Preview(name = "S Connect G", widthDp = 400, heightDp = 860) @Composable fun S_Connect_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT)
@Preview(name = "S Servers F", widthDp = 400, heightDp = 860) @Composable fun S_Servers_F() = ScreenHarness(DesignStyle.FLUENT, Tab.SERVERS)
@Preview(name = "S Servers M", widthDp = 400, heightDp = 860) @Composable fun S_Servers_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SERVERS)
@Preview(name = "S Servers G", widthDp = 400, heightDp = 860) @Composable fun S_Servers_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS)
@Preview(name = "S Settings F", widthDp = 400, heightDp = 2200) @Composable fun S_Settings_F() = ScreenHarness(DesignStyle.FLUENT, Tab.SETTINGS)
@Preview(name = "S Settings M", widthDp = 400, heightDp = 2200) @Composable fun S_Settings_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS)
@Preview(name = "S Settings G", widthDp = 400, heightDp = 2200) @Composable fun S_Settings_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SETTINGS)
@Preview(name = "S Appear F", widthDp = 400, heightDp = 2600) @Composable fun S_Appear_F() = ScreenHarness(DesignStyle.FLUENT, Tab.SETTINGS, sub = SettingsSubscreen.APPEARANCE)
@Preview(name = "S Appear M", widthDp = 400, heightDp = 2600) @Composable fun S_Appear_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS, sub = SettingsSubscreen.APPEARANCE)
@Preview(name = "S Appear G", widthDp = 400, heightDp = 2600) @Composable fun S_Appear_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SETTINGS, sub = SettingsSubscreen.APPEARANCE)
@Preview(name = "S Appear M Prism", widthDp = 320, heightDp = 2000) @Composable fun S_Appear_M_Prism() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS, AppTheme.PRISM, sub = SettingsSubscreen.APPEARANCE)
@Preview(name = "S Appear G Light", widthDp = 400, heightDp = 2600) @Composable fun S_Appear_G_Light() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SETTINGS, light = true, sub = SettingsSubscreen.APPEARANCE)
@Preview(name = "S Connect M Prism", widthDp = 400, heightDp = 860) @Composable fun S_Connect_M_Prism() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, AppTheme.PRISM)
@Preview(name = "S Credits M", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun S_Credits_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS, sub = SettingsSubscreen.CREDITS)
@Preview(name = "S Credits G", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun S_Credits_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SETTINGS, sub = SettingsSubscreen.CREDITS)
@Preview(name = "S Credits F", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun S_Credits_F() = ScreenHarness(DesignStyle.FLUENT, Tab.SETTINGS, light = true, sub = SettingsSubscreen.CREDITS)
@Preview(name = "S Conn M", widthDp = 400, heightDp = 1600) @Composable fun S_Conn_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS, sub = SettingsSubscreen.CONNECTION)
@Preview(name = "S Conn G", widthDp = 400, heightDp = 1600) @Composable fun S_Conn_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SETTINGS, sub = SettingsSubscreen.CONNECTION)
@Preview(name = "S Servers G Winter", widthDp = 400, heightDp = 860) @Composable fun S_Servers_G_Winter() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER)
@Preview(name = "S Settings M White", widthDp = 400, heightDp = 2200) @Composable fun S_Settings_M_White() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS, AppTheme.WHITE_SCREEN)
@Preview(name = "S Connect M Winter", widthDp = 400, heightDp = 860) @Composable fun S_Connect_M_Winter() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, AppTheme.WINTER)
@Preview(name = "S Servers M Winter", widthDp = 400, heightDp = 860) @Composable fun S_Servers_M_Winter() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SERVERS, AppTheme.WINTER)
@Preview(name = "S Settings M Winter", widthDp = 400, heightDp = 2200) @Composable fun S_Settings_M_Winter() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS, AppTheme.WINTER)
@Preview(name = "S Connect M Short", widthDp = 392, heightDp = 760) @Composable fun S_Connect_M_Short() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, AppTheme.WINTER)
@Preview(name = "S Connect M Custom", widthDp = 400, heightDp = 860) @Composable fun S_Connect_M_Custom() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, AppTheme.CUSTOM, accent = 0xFFF97316.toInt(), bg = 0xFF120A06.toInt())
@Preview(name = "S Connect F Custom", widthDp = 400, heightDp = 860) @Composable fun S_Connect_F_Custom() = ScreenHarness(DesignStyle.FLUENT, Tab.CONNECT, AppTheme.CUSTOM, accent = 0xFFF97316.toInt(), bg = 0xFF120A06.toInt())
@Preview(name = "S Servers G Custom", widthDp = 400, heightDp = 860) @Composable fun S_Servers_G_Custom() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.CUSTOM, accent = 0xFFF97316.toInt(), bg = 0xFF120A06.toInt())
@Preview(name = "S Settings F CustomLight", widthDp = 400, heightDp = 1200) @Composable fun S_Settings_F_CustomLight() = ScreenHarness(DesignStyle.FLUENT, Tab.SETTINGS, AppTheme.CUSTOM, accent = 0xFF0EA5E9.toInt(), bg = 0xFFF7FAFC.toInt())
@Preview(name = "Custom Editor", widthDp = 400, heightDp = 900) @Composable fun P_CustomEditor() = NexusTheme() {
    CustomThemeEditor(initialAccent = 0xFFF97316.toInt(), initialBg = 0xFF120A06.toInt(), onDismiss = {}, initialParticles = net.nexus.app.data.CustomParticles.SNOW, initialParticleColor = 1, onApply = { _, _, _, _ -> })
}
@Preview(name = "L Connect F", widthDp = 400, heightDp = 860) @Composable fun L_Connect_F() = ScreenHarness(DesignStyle.FLUENT, Tab.CONNECT, light = true)
@Preview(name = "L Settings F", widthDp = 400, heightDp = 1100) @Composable fun L_Settings_F() = ScreenHarness(DesignStyle.FLUENT, Tab.SETTINGS, light = true)
@Preview(name = "A Connect F", widthDp = 400, heightDp = 860) @Composable fun A_Connect_F() = ScreenHarness(DesignStyle.FLUENT, Tab.CONNECT, amoled = true)
@Preview(name = "L Connect M", widthDp = 400, heightDp = 860) @Composable fun L_Connect_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, light = true)
@Preview(name = "L Settings M", widthDp = 400, heightDp = 1100) @Composable fun L_Settings_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS, light = true)
@Preview(name = "A Connect M", widthDp = 400, heightDp = 860) @Composable fun A_Connect_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, amoled = true)
@Preview(name = "L Connect G", widthDp = 400, heightDp = 860) @Composable fun L_Connect_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, light = true)
@Preview(name = "L Settings G", widthDp = 400, heightDp = 1100) @Composable fun L_Settings_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SETTINGS, light = true)
@Preview(name = "A Connect G", widthDp = 400, heightDp = 860) @Composable fun A_Connect_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, amoled = true)
@Preview(name = "P Ash", widthDp = 400, heightDp = 700) @Composable fun P_Ash() = NexusTheme() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().androidxBg()) { AshEmbersOverlay() }
}
private fun Modifier.androidxBg(): Modifier = this.then(androidx.compose.ui.Modifier.background(androidx.compose.ui.graphics.Color(0xFF120A06)))
@Preview(name = "V Settings M", widthDp = 400, heightDp = 860) @Composable fun V_Settings_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS)
@Preview(name = "V Appear M", widthDp = 400, heightDp = 860) @Composable fun V_Appear_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS, sub = SettingsSubscreen.APPEARANCE)
@Preview(name = "V Ash", widthDp = 400, heightDp = 860) @Composable fun V_Ash() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, AppTheme.CUSTOM, accent = 0xFFF97316.toInt(), bg = 0xFF120A06.toInt(), particles = net.nexus.app.data.CustomParticles.ASH)
@Preview(name = "V Ash G", widthDp = 400, heightDp = 860) @Composable fun V_Ash_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, AppTheme.CUSTOM, accent = 0xFFF97316.toInt(), bg = 0xFF120A06.toInt(), particles = net.nexus.app.data.CustomParticles.ASH)
@Preview(name = "V GL 0", widthDp = 400, heightDp = 860) @Composable fun V_GL_0() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER, glassLight = -1.0f to 0.3f)
@Preview(name = "V GL 1", widthDp = 400, heightDp = 860) @Composable fun V_GL_1() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER, glassLight = -0.75f to 0.237f)
@Preview(name = "V GL 2", widthDp = 400, heightDp = 860) @Composable fun V_GL_2() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER, glassLight = -0.5f to 0.175f)
@Preview(name = "V GL 3", widthDp = 400, heightDp = 860) @Composable fun V_GL_3() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER, glassLight = -0.25f to 0.113f)
@Preview(name = "V GL 4", widthDp = 400, heightDp = 860) @Composable fun V_GL_4() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER, glassLight = 0.0f to 0.05f)
@Preview(name = "V GL 5", widthDp = 400, heightDp = 860) @Composable fun V_GL_5() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER, glassLight = 0.25f to 0.113f)
@Preview(name = "V GL 6", widthDp = 400, heightDp = 860) @Composable fun V_GL_6() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER, glassLight = 0.5f to 0.175f)
@Preview(name = "V GL 7", widthDp = 400, heightDp = 860) @Composable fun V_GL_7() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER, glassLight = 0.75f to 0.237f)
@Preview(name = "V GL 8", widthDp = 400, heightDp = 860) @Composable fun V_GL_8() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER, glassLight = 1.0f to 0.3f)
@Preview(name = "V GLC 0", widthDp = 400, heightDp = 860) @Composable fun V_GLC_0() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, glassLight = -1.0f to 0.3f)
@Preview(name = "V GLC 1", widthDp = 400, heightDp = 860) @Composable fun V_GLC_1() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, glassLight = -0.75f to 0.237f)
@Preview(name = "V GLC 2", widthDp = 400, heightDp = 860) @Composable fun V_GLC_2() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, glassLight = -0.5f to 0.175f)
@Preview(name = "V GLC 3", widthDp = 400, heightDp = 860) @Composable fun V_GLC_3() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, glassLight = -0.25f to 0.113f)
@Preview(name = "V GLC 4", widthDp = 400, heightDp = 860) @Composable fun V_GLC_4() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, glassLight = 0.0f to 0.05f)
@Preview(name = "V GLC 5", widthDp = 400, heightDp = 860) @Composable fun V_GLC_5() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, glassLight = 0.25f to 0.113f)
@Preview(name = "V GLC 6", widthDp = 400, heightDp = 860) @Composable fun V_GLC_6() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, glassLight = 0.5f to 0.175f)
@Preview(name = "V GLC 7", widthDp = 400, heightDp = 860) @Composable fun V_GLC_7() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, glassLight = 0.75f to 0.237f)
@Preview(name = "V GLC 8", widthDp = 400, heightDp = 860) @Composable fun V_GLC_8() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, glassLight = 1.0f to 0.3f)

// Promo video frames (Russian UI, connected state)
@Preview(name = "R Connect M", widthDp = 400, heightDp = 860, locale = "ru") @Composable fun R_Connect_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT)
@Preview(name = "R Connect M On", widthDp = 400, heightDp = 860, locale = "ru") @Composable fun R_Connect_M_On() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, connected = true)
@Preview(name = "R Connect G On", widthDp = 400, heightDp = 860, locale = "ru") @Composable fun R_Connect_G_On() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.CONNECT, AppTheme.WINTER, connected = true)
@Preview(name = "R Connect F On", widthDp = 400, heightDp = 860, locale = "ru") @Composable fun R_Connect_F_On() = ScreenHarness(DesignStyle.FLUENT, Tab.CONNECT, connected = true)
@Preview(name = "R Ash On", widthDp = 400, heightDp = 860, locale = "ru") @Composable fun R_Ash_On() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, AppTheme.CUSTOM, accent = 0xFFF97316.toInt(), bg = 0xFF120A06.toInt(), particles = net.nexus.app.data.CustomParticles.ASH, connected = true)
@Preview(name = "R Light M On", widthDp = 400, heightDp = 860, locale = "ru") @Composable fun R_Light_M_On() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, light = true, connected = true)
@Preview(name = "R Servers M", widthDp = 400, heightDp = 860, locale = "ru") @Composable fun R_Servers_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SERVERS)
@Preview(name = "R Servers G", widthDp = 400, heightDp = 860, locale = "ru") @Composable fun R_Servers_G() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WINTER)
@Preview(name = "R Appear M", widthDp = 400, heightDp = 860, locale = "ru") @Composable fun R_Appear_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS, sub = SettingsSubscreen.APPEARANCE)
@Preview(name = "R Conn M", widthDp = 400, heightDp = 860, locale = "ru") @Composable fun R_Conn_M() = ScreenHarness(DesignStyle.MATERIAL3, Tab.SETTINGS, sub = SettingsSubscreen.CONNECTION)

@Preview(name = "V5 Connect M Clover", widthDp = 400, heightDp = 860) @Composable fun V5_Connect_M_Clover() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, compact = true, shape = "clover4")
@Preview(name = "V5 Servers G Compact", widthDp = 400, heightDp = 860) @Composable fun V5_Servers_G_Compact() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, compact = true)

@Composable
private fun SandboxHarness(style: DesignStyle, open: Int) {
    val app = LocalContext.current.applicationContext as Application
    val vm = remember { MainViewModel(app).also { it.setDesignStyle(style) } }
    NexusTheme(appTheme = AppTheme.BASE, designStyle = style) {
        Box(Modifier.fillMaxSize().background(NX.bg).padding(16.dp)) {
            val settings by vm.settings.collectAsState()
            AppearanceSandbox(settings, vm, initialOpen = open)
        }
    }
}
@Preview(name = "V5 Sandbox Style", widthDp = 400, heightDp = 760) @Composable fun V5_Sandbox_Style() = SandboxHarness(DesignStyle.MATERIAL3, 0)
@Preview(name = "V5 Sandbox Button", widthDp = 400, heightDp = 900) @Composable fun V5_Sandbox_Button() = SandboxHarness(DesignStyle.MATERIAL3, 1)
@Preview(name = "V5 Sandbox Nav", widthDp = 400, heightDp = 760) @Composable fun V5_Sandbox_Nav() = SandboxHarness(DesignStyle.LIQUID_GLASS, 2)
@Preview(name = "V5 Sandbox Drops", widthDp = 400, heightDp = 900) @Composable fun V5_Sandbox_Drops() = SandboxHarness(DesignStyle.LIQUID_GLASS, 1)
@Preview(name = "V5 Connect M Amoled", widthDp = 400, heightDp = 860) @Composable fun V5_Connect_M_Amoled() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, amoled = true)
@Preview(name = "V5 Connect M Black", widthDp = 400, heightDp = 860) @Composable fun V5_Connect_M_Black() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, AppTheme.CUSTOM, accent = 0xFF000000.toInt(), bg = 0xFF0E0E0E.toInt())

@Composable
private fun OnbHarness(step: Int) {
    val app = LocalContext.current.applicationContext as Application
    val vm = remember { MainViewModel(app) }
    NexusTheme(appTheme = AppTheme.BASE, designStyle = DesignStyle.MATERIAL3) { OnboardingScreen(vm, initialStep = step) }
}
@Preview(name = "V5 Onb Lang", widthDp = 400, heightDp = 860) @Composable fun V5_Onb_Lang() = OnbHarness(0)
@Preview(name = "V5 Onb Choice", widthDp = 400, heightDp = 860) @Composable fun V5_Onb_Choice() = OnbHarness(1)
@Preview(name = "V5 Onb Site", widthDp = 400, heightDp = 860) @Composable fun V5_Onb_Site() = OnbHarness(2)

// Home in the owner's black theme: connected (status capsule with the timer) and disconnected
@Preview(name = "S Connect M Black on", widthDp = 400, heightDp = 860) @Composable fun S_Connect_M_Black_On() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, AppTheme.WHITE_SCREEN, connected = true)
@Preview(name = "S Connect M Black off", widthDp = 400, heightDp = 860) @Composable fun S_Connect_M_Black_Off() = ScreenHarness(DesignStyle.MATERIAL3, Tab.CONNECT, AppTheme.WHITE_SCREEN)
@Preview(name = "S Settings G White", widthDp = 400, heightDp = 1500) @Composable fun S_Settings_G_White() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SETTINGS, AppTheme.WHITE_SCREEN)
@Preview(name = "S Servers G Amoled", widthDp = 400, heightDp = 860) @Composable fun S_Servers_G_Amoled() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SERVERS, AppTheme.WHITE_SCREEN, amoled = true)
@Preview(name = "S Conn G White", widthDp = 400, heightDp = 1000) @Composable fun S_Conn_G_White() = ScreenHarness(DesignStyle.LIQUID_GLASS, Tab.SETTINGS, AppTheme.WHITE_SCREEN, sub = SettingsSubscreen.CONNECTION)
