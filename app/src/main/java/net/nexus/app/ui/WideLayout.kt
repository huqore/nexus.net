package net.nexus.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.nexus.app.R

/**
 * True when the window is wide enough for two panes: tablets, foldables open, a phone turned on its
 * side, a Meta Quest window. Screens use it to drop the room they keep for the bottom bar.
 */
val LocalWideLayout = compositionLocalOf { false }

/** Window width from which the home screen shows the power button and the server list side by side. */
val WideLayoutMinWidth: Dp = 600.dp

/**
 * Side navigation for the wide layout. Two destinations: home (button and servers together) and settings.
 * M3 rail: a pill indicator behind the selected icon, label under it.
 */
@Composable
fun WideNavRail(
    homeSelected: Boolean,
    onHome: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (NX.nexus) {
        Box(modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding().padding(start = 16.dp, end = 4.dp), contentAlignment = Alignment.Center) {
            NexusDock(
                listOf(Tab.CONNECT, Tab.SETTINGS), if (homeSelected) Tab.CONNECT else Tab.SETTINGS,
                onSelect = { if (it == Tab.CONNECT) onHome() else onSettings() }, onSlideTick = {}, compact = compact, rail = true,
            )
        }
        return
    }
    Column(
        modifier
            .fillMaxHeight()
            .width(88.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        RailItem(
            selected = homeSelected, label = stringResource(R.string.tab_connect),
            icon = if (homeSelected) Icons.Filled.Home else Icons.Outlined.Home, onClick = onHome,
        )
        RailItem(
            selected = !homeSelected, label = stringResource(R.string.tab_settings),
            icon = if (!homeSelected) Icons.Filled.Settings else Icons.Outlined.Settings, onClick = onSettings,
        )
    }
}

@Composable
private fun RailItem(selected: Boolean, label: String, icon: ImageVector, onClick: () -> Unit) {
    val pill by animateColorAsState(if (selected) NX.accentDim else Color.Transparent, tween(220), label = "railPill")
    val tint by animateColorAsState(if (selected) NX.accentLight else NX.muted2, tween(220), label = "railTint")
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.width(56.dp).height(32.dp).clip(RoundedCornerShape(50)).background(pill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = tint, maxLines = 1)
    }
}
