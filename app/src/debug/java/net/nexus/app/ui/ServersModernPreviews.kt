package net.nexus.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Wifi
import net.nexus.app.data.AppTheme
import net.nexus.app.data.DesignStyle
import net.nexus.app.data.HapticIntensity
import net.nexus.app.data.Server
import java.util.Locale

private fun s(name: String, ping: Int) = Server(
    id = name, name = name, protocol = "vless", network = "xhttp", security = "reality", source = "LINK", pingMs = ping,
    outbounds = """[{"protocol":"vless","settings":{"vnext":[{"address":"example.invalid","port":443}]}}]""",
)

/** Servers tab pieces in edge states: long and >1 s pings, a ping being measured, LTE chips, odd last tile. */
@Composable
private fun ServersShowcase(style: DesignStyle, theme: AppTheme, fontScale: Float = 1f) {
    NexusTheme(fontScale = fontScale, appTheme = theme, designStyle = style) {
        val played = remember { HashSet<String>() }
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernAutoCard(Modifier.weight(1f), selected = false, best = s("Германия LTE #1", 90)) {}
                ModernPingButton(isPinging = false, enabled = true) {}
            }
            ModernCategoryGroup(ServerCategory.AI) {}
            val wifi = listOf(s("Нидерланды", 150), s("Швеция", 1340), s("Эстония", -1), s("Албания", -2), s("Финляндия", 83))
            val wl = listOf(s("Германия LTE #1", 485), s("Финляндия LTE #2", 1234))
            (wifi + wl).forEach { played += it.id }
            val gap = if (style == DesignStyle.LIQUID_GLASS) 8.dp else 4.dp
            // same headers and spacing as the real grid (header item + 4 dp bottom pad, WL header 18 dp top)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                GroupHeader(androidx.compose.material.icons.Icons.Filled.Wifi, net.nexus.app.R.string.wifi_category, Modifier.padding(bottom = 4.dp))
                wifi.chunked(2).forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (style == DesignStyle.LIQUID_GLASS) 8.dp else 4.dp)) {
                        row.forEachIndexed { c, srv ->
                            val i = r * 2 + c
                            ModernServerTile(
                                srv, selected = i == 0, pinging = i == 2, index = i, total = wifi.size, tall = false,
                                played = played, modifier = Modifier.weight(1f),
                            ) {}
                        }
                    }
                }
            }
            GroupHeader(androidx.compose.material.icons.Icons.Filled.Shield, net.nexus.app.R.string.wl_bypass_category, Modifier.padding(top = 8.dp, bottom = 4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                wl.forEachIndexed { i, srv ->
                    ModernServerTile(srv, selected = i == 0, pinging = false, index = i, total = 2, tall = true, played = played, modifier = Modifier.weight(1f)) {}
                }
            }
        }
    }
}

@Preview(name = "Servers M3 black", widthDp = 412, heightDp = 860)
@Composable
fun PreviewServersM3Black() = ServersShowcase(DesignStyle.MATERIAL3, AppTheme.BLACK_SCREEN)

@Preview(name = "Servers M3 black font 1.3", widthDp = 412, heightDp = 960)
@Composable
fun PreviewServersM3BlackBigFont() = ServersShowcase(DesignStyle.MATERIAL3, AppTheme.BLACK_SCREEN, fontScale = 1.3f)

@Preview(name = "Servers M3 base", widthDp = 412, heightDp = 860)
@Composable
fun PreviewServersM3Base() = ServersShowcase(DesignStyle.MATERIAL3, AppTheme.BASE)

@Preview(name = "Servers Liquid Glass", widthDp = 412, heightDp = 860)
@Composable
fun PreviewServersGlass() = ServersShowcase(DesignStyle.LIQUID_GLASS, AppTheme.BASE)

@Composable
private fun LteShowcase(
    style: DesignStyle, theme: AppTheme = AppTheme.BASE, scale: Float = 1f,
    category: ServerCategory = ServerCategory.ALL,
) {
    // Robolectric sets the resource locale but leaves the JVM locale used by AppLang in English.
    val locale = LocalConfiguration.current.locales[0]
    val previous = remember(locale) { Locale.getDefault().also { Locale.setDefault(locale) } }
    DisposableEffect(locale) { onDispose { Locale.setDefault(previous) } }
    NexusTheme(fontScale = scale, appTheme = theme, designStyle = style) {
        val servers = remember(category) {
            listOf(s("🇩🇪 LTE #1 | WL bypass", -1), s("🇫🇮 LTE #2 | WL bypass", 1234), s("🇳🇱 LTE #3 | WL bypass", 114))
                .filter { category.accepts(it, wl = true) }
        }
        val played = remember { servers.mapTo(hashSetOf()) { it.id } }
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            GroupHeader(androidx.compose.material.icons.Icons.Filled.Shield, net.nexus.app.R.string.wl_bypass_category, Modifier.padding(bottom = 8.dp))
            when (style) {
                DesignStyle.LIQUID_GLASS -> servers.forEachIndexed { i, server ->
                    GlassServerRow(server, selected = false, pinging = server.pingMs < 0, first = i == 0, last = i == servers.lastIndex) {}
                }
                DesignStyle.FLUENT -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    servers.forEach { server ->
                        ServerTile(server, selected = false, pinging = server.pingMs < 0, modifier = Modifier.weight(1f)) {}
                    }
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    servers.chunked(2).forEachIndexed { row, items ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items.forEachIndexed { col, server ->
                                val i = row * 2 + col
                                ModernServerTile(server, false, server.pingMs < 0, i, servers.size, true, played, Modifier.weight(1f)) {}
                            }
                        }
                    }
                }
            }
        }
        CatRabbitsOverlay(HapticIntensity.OFF)
    }
}

@Preview(widthDp = 400, heightDp = 380, locale = "ru")
@Composable fun PreviewLteM3() = LteShowcase(DesignStyle.MATERIAL3)

@Preview(widthDp = 412, heightDp = 420, locale = "ru")
@Composable fun PreviewLteBlackLarge() = LteShowcase(DesignStyle.MATERIAL3, AppTheme.BLACK_SCREEN, 1.3f)

@Preview(widthDp = 400, heightDp = 380, locale = "ru")
@Composable fun PreviewLteGlass() = LteShowcase(DesignStyle.LIQUID_GLASS)

@Preview(widthDp = 400, heightDp = 320, locale = "ru")
@Composable fun PreviewLteFluent() = LteShowcase(DesignStyle.FLUENT)

@Preview(widthDp = 400, heightDp = 260, locale = "ru")
@Composable fun PreviewAiLteM3() = LteShowcase(DesignStyle.MATERIAL3, category = ServerCategory.AI)

@Preview(widthDp = 412, heightDp = 280, locale = "ru")
@Composable fun PreviewAiLteLarge() = LteShowcase(DesignStyle.MATERIAL3, AppTheme.BLACK_SCREEN, 1.3f, ServerCategory.AI)

@Preview(widthDp = 400, heightDp = 300, locale = "ru")
@Composable fun PreviewAiLteGlass() = LteShowcase(DesignStyle.LIQUID_GLASS, category = ServerCategory.AI)

@Preview(widthDp = 400, heightDp = 300, locale = "ru")
@Composable fun PreviewAiLteFluent() = LteShowcase(DesignStyle.FLUENT, category = ServerCategory.AI)
