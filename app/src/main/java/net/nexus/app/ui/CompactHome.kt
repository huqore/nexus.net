package net.nexus.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import net.nexus.app.MainViewModel
import net.nexus.app.R
import net.nexus.app.data.DesignStyle
import net.nexus.app.data.Store
import net.nexus.app.vpn.VpnState
import net.nexus.app.vpn.VpnStatus

/**
 * Compact home ("small" button size): the server list fills the screen and a connect bar sits at the
 * bottom, above the tab bar. Picking a server and connecting happen on one screen.
 */
@Composable
fun CompactHome(vm: MainViewModel, onToggle: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val fluentBar = NX.style == DesignStyle.FLUENT
    // the same clearance the big-button home keeps above the floating bar, minus the gap it leaves
    val navRoom = if (NX.nexus) nexusDockBottom() + if (settings.navCompact) 74.dp else 82.dp
    else if (settings.navCompact) (if (fluentBar) 92.dp else 112.dp) else if (fluentBar) 100.dp else 120.dp
    val barH = 72.dp
    // The list runs under the translucent connect bar and dissolves there, no hard edge
    Box(Modifier.fillMaxSize()) {
        ServersScreen(vm, header = ServersHeader.BRAND, bottomPad = navRoom + barH + 20.dp, bottomFade = navRoom + barH + 48.dp)
        ConnectBar(
            vm, onToggle,
            Modifier.align(Alignment.BottomCenter).padding(start = if (NX.nexus) 16.dp else 14.dp, end = if (NX.nexus) 16.dp else 14.dp, bottom = navRoom)
                .then(if (NX.nexus) Modifier.widthIn(max = 420.dp) else Modifier).height(barH),
        )
    }
}

@Composable
private fun ConnectBar(vm: MainViewModel, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val providers by vm.providers.collectAsStateWithLifecycle()
    val status by VpnState.status.collectAsStateWithLifecycle()
    val activeId by VpnState.serverId.collectAsStateWithLifecycle()
    val connectedAt by VpnState.connectedAt.collectAsStateWithLifecycle()
    val connected = status == VpnStatus.CONNECTED
    val connecting = status == VpnStatus.CONNECTING
    val on = connected || connecting

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connected) { while (connected && isActive) { now = System.currentTimeMillis(); delay(1000) } }

    val isAuto = settings.selectedServerId == Store.AUTO_SERVER_ID
    val all = remember(providers) { providers.flatMap { it.servers } }
    val server = if (isAuto) all.firstOrNull { it.id == activeId } else all.firstOrNull { it.id == settings.selectedServerId }
    val serverText = when {
        server != null -> cleanServerName(server.name)
        isAuto -> stringResource(R.string.auto_server_title)
        else -> stringResource(R.string.choose_server)
    }
    val title = stringResource(
        when (status) {
            VpnStatus.CONNECTED -> R.string.status_connected
            VpnStatus.CONNECTING -> R.string.status_connecting
            VpnStatus.ERROR -> R.string.status_error
            VpnStatus.DISCONNECTED -> R.string.status_disconnected
        }
    )
    val sub = if (connected && connectedAt > 0) "$serverText · ${fmtDuration((now - connectedAt).coerceAtLeast(0))}" else serverText

    val style = NX.style
    val shape = when (style) {
        DesignStyle.FLUENT -> nxCardShape(22.dp)
        DesignStyle.LIQUID_GLASS -> RoundedCornerShape(percent = 50)
        else -> if (NX.nexus) CircleShape else RoundedCornerShape(28.dp)
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (NX.nexus) Modifier.nexusPanel(shape) else when (style) {
                    // translucent tonal surface: the servers behind it still show
                    DesignStyle.MATERIAL3 -> Modifier.background(NX.md3.surfaceContainerHigh.copy(alpha = 0.92f))
                    DesignStyle.LIQUID_GLASS -> Modifier.glassBlur().background(NX.card.copy(alpha = 0.8f)).nxBorder(shape)
                    else -> Modifier.background(NX.card.copy(alpha = 0.94f)).nxBorder(shape)
                }
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = nxIndication(), role = Role.Switch) {
                HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TOGGLE)
                onToggle()
            }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PowerToggle(on = on, connecting = connecting, m3ShapeId = settings.m3ButtonShape)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            AnimatedContent(title, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "barTitle") { t ->
                Text(t, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = NX.text, maxLines = 1)
            }
            Text(sub, fontSize = 13.sp, color = NX.muted2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * The compact home's switch, drawn in the current style: Material 3 — a tonal track with the chosen
 * Expressive shape as the thumb; Liquid Glass — a small glass drop in a clear track; Fluent — a plain pill.
 * Static on purpose: the thumb slides, nothing spins or morphs.
 */
@Composable
private fun PowerToggle(on: Boolean, connecting: Boolean, m3ShapeId: String) {
    val style = NX.style
    val m3 = style == DesignStyle.MATERIAL3
    val glass = style == DesignStyle.LIQUID_GLASS
    val lit = on && !connecting
    val track by animateColorAsState(
        when {
            connecting -> NX.yellow.copy(alpha = 0.35f)
            lit -> when { m3 -> NX.md3.primary; glass -> NX.accent.copy(alpha = 0.6f); else -> NX.accent }
            else -> when { m3 -> NX.md3.surfaceContainerHighest; glass -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f); else -> NX.iconBtn }
        }, tween(250), label = "toggleTrack",
    )
    val thumb by animateColorAsState(
        when {
            glass -> androidx.compose.ui.graphics.Color.White.copy(alpha = if (lit) 0.92f else 0.7f)
            lit -> if (m3) NX.md3.onPrimary else NX.onAccent
            else -> if (m3) NX.md3.outline else NX.muted2
        }, tween(250), label = "toggleThumb",
    )
    val icon by animateColorAsState(
        when {
            glass -> if (lit) NX.accent else NX.muted
            lit -> if (m3) NX.md3.primary else NX.accent
            else -> if (m3) NX.md3.surfaceContainerHighest else NX.card
        }, tween(250), label = "toggleIcon",
    )
    val x by animateDpAsState(if (on) 30.dp else 0.dp, spring(dampingRatio = 0.7f, stiffness = 500f), label = "toggleX")
    val thumbShape: androidx.compose.ui.graphics.Shape = if (m3 && !NX.nexus) {
        val id = ButtonShapes.pickable(m3ShapeId).let { if (it == ButtonShapes.LIVE) ButtonShapes.LIVE_CYCLE[0] else it }
        remember(id) { PolarShape(ButtonShapes.radii(id)) }
    } else CircleShape
    Box(
        Modifier.width(72.dp).height(42.dp).clip(CircleShape).background(track)
            .then(if (glass) Modifier.border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.22f), CircleShape) else Modifier)
            .padding(4.dp)
    ) {
        Box(
            Modifier.offset(x = x).size(34.dp).clip(thumbShape).background(thumb)
                .then(if (glass) Modifier.drawWithContent {
                    drawContent()
                    // a drop of glass: highlight across the top and a bright rim
                    drawCircle(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f), 0.5f to androidx.compose.ui.graphics.Color.Transparent,
                        ),
                        radius = size.minDimension / 2f * 0.9f,
                    )
                    drawCircle(
                        androidx.compose.ui.graphics.Color.White, radius = size.minDimension / 2f - 0.5.dp.toPx(),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()), alpha = 0.8f,
                    )
                } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PowerSettingsNew, null, tint = icon, modifier = Modifier.size(20.dp))
        }
    }
}
