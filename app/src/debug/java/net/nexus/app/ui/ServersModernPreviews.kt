package net.nexus.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Wifi
import net.nexus.app.data.AppTheme
import net.nexus.app.data.DesignStyle
import net.nexus.app.data.Server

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
