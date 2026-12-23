package net.nexus.app.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import net.nexus.app.data.DesignStyle
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import net.nexus.app.MainViewModel
import net.nexus.app.R
import net.nexus.app.data.Server
import net.nexus.app.data.Store

/**
 * Servers: a pinned header (title that collapses on scroll, Auto + Ping, category tabs) over a
 * 3-column grid of country tiles. Content scrolling under the header fades out softly.
 */
/** What sits above the server list: the "Servers" title, the NEXUS.net wordmark (compact home) or nothing. */
enum class ServersHeader { TITLE, BRAND, NONE }

@Composable
fun ServersScreen(
    vm: MainViewModel,
    header: ServersHeader = ServersHeader.TITLE,
    /** Room under the last row: the floating bottom bar by default, less when something else sits below. */
    bottomPad: androidx.compose.ui.unit.Dp = 130.dp,
    /** Height at the bottom where the list dissolves (something translucent floats over it there). */
    bottomFade: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val providers by vm.providers.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val pinging by vm.pinging.collectAsStateWithLifecycle()
    val freshPings by vm.freshPings.collectAsStateWithLifecycle()

    val ctx = LocalContext.current
    val allServers = remember(providers) { providers.flatMap { it.servers } }
    val bestServer = remember(allServers) { Store(ctx).peekAutoServer(allServers) }
    val (wlAll, regularAll) = remember(allServers) { allServers.partition { Store.isWlBypass(it) } }
    var category by rememberSaveable { mutableStateOf(ServerCategory.ALL) }
    val categoryNow = androidx.compose.runtime.rememberUpdatedState(category)
    val regular = remember(regularAll, category) { regularAll.filter { category.accepts(it, wl = false) } }
    val wl = remember(wlAll, category) { wlAll.filter { category.accepts(it, wl = true) } }

    val gridState = rememberLazyGridState()
    val fadeTarget by remember { derivedStateOf { gridState.canScrollBackward } }
    val fadeState = animateFloatAsState(if (fadeTarget) 1f else 0f, tween(220), label = "gridFade")
    // M3 and Liquid Glass: wide Auto + square ping, button group, 2-column grid (Fluent keeps its tiles)
    val style = NX.style
    val modern = style == DesignStyle.MATERIAL3 || style == DesignStyle.LIQUID_GLASS
    val gap = if (NX.nexus) 7.dp else if (!modern) 10.dp else if (style == DesignStyle.LIQUID_GLASS) 8.dp else 4.dp
    val side = if (NX.nexus) 16.dp else 14.dp
    val glassStyle = style == DesignStyle.LIQUID_GLASS
    // tiles that already popped in: the entrance plays when the tab opens (or the style changes);
    // switching All / AI / Games is animateItem's fade and slide, like the old tiles
    val played = remember(style) { HashSet<String>() }

    var hold by remember { mutableStateOf<HoldTarget?>(null) }
    val onHold: (Server, androidx.compose.ui.geometry.Offset) -> Unit = { s, at ->
        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TOGGLE)
        hold = HoldTarget(s, at)
    }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            Modifier.fillMaxWidth().padding(start = side, end = side, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Static header: a title that collapsed on scroll resized the grid every frame and could
            // flip back and forth at the threshold (the scroll stutter); the whole header stays put.
            val isPingCooldown by vm.isPingCooldownActive.collectAsStateWithLifecycle()
            when (header) {
                ServersHeader.TITLE -> if (NX.nexus) NexusTitle(stringResource(R.string.servers_title), Modifier.padding(top = 2.dp, bottom = 2.dp).crumbly())
                else Text(
                    slopify(stringResource(R.string.servers_title), "🌍"), fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFamily = NX.titleFont,
                    color = slopInk(androidx.compose.ui.graphics.Color.Unspecified), style = slopHeadline(),
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().crumbly(),
                )
                ServersHeader.BRAND -> if (NX.nexus) Box(Modifier.fillMaxWidth().padding(top = 4.dp).crumbly(), contentAlignment = Alignment.Center) { NexusWordmark() }
                else Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp).crumbly(),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom,
                ) {
                    Text("NEXUS", fontSize = 30.sp, fontWeight = FontWeight.Black, color = NX.text)
                    Text(".net", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = NX.accentLight)
                }
                ServersHeader.NONE -> Unit
            }
            if (providers.isNotEmpty()) {
                // Liquid Glass: Auto and "ping all" share the row in two equal iOS cells
                if (glassStyle) GlassTopActions(
                    autoSelected = settings.selectedServerId == Store.AUTO_SERVER_ID, best = bestServer,
                    isPinging = pinging.isNotEmpty() || isPingCooldown, pingEnabled = !isPingCooldown,
                    onAuto = { vm.select(Store.AUTO_SERVER_ID) },
                    onPing = {
                        if (!isPingCooldown) {
                            HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                            vm.pingServers(allServers)
                        }
                    },
                    modifier = Modifier.crumbly(),
                ) else if (modern) Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (NX.nexus) 10.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModernAutoCard(
                        Modifier.weight(1f).crumbly(), selected = settings.selectedServerId == Store.AUTO_SERVER_ID,
                        best = bestServer, onClick = { vm.select(Store.AUTO_SERVER_ID) },
                    )
                    Box(Modifier.crumbly()) {
                        ModernPingButton(isPinging = pinging.isNotEmpty() || isPingCooldown, enabled = !isPingCooldown) {
                            if (!isPingCooldown) {
                                HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                                vm.pingServers(allServers)
                            }
                        }
                    }
                } else Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutoServerButton(
                        modifier = Modifier.weight(1f).crumbly(),
                        selected = settings.selectedServerId == Store.AUTO_SERVER_ID,
                        bestServer = bestServer,
                        onClick = { vm.select(Store.AUTO_SERVER_ID) }
                    )
                    // spins while anything is measured; tappable again 2.5 s after the last start
                    val isPinging = pinging.isNotEmpty() || isPingCooldown
                    PingTestButton(
                        modifier = Modifier.weight(1f).crumbly(),
                        isPinging = isPinging,
                        enabled = !isPingCooldown,
                        onClick = {
                            if (!isPingCooldown) {
                                HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                                vm.pingServers(allServers)
                            }
                        }
                    )
                }
                val pick: (ServerCategory) -> Unit = {
                    if (it != category) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        category = it
                    }
                }
                Box(Modifier.crumbly()) {
                    when {
                        // iOS segmented control
                        glassStyle -> NxChoiceGroup(ServerCategory.entries, category, pick, height = 36.dp) { o, _ ->
                            Text(stringResource(o.titleRes), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        modern -> ModernCategoryGroup(category, pick)
                        else -> CategoryTabs(category, pick)
                    }
                }
            }
        }

        if (providers.isEmpty()) {
            Spacer(Modifier.height(30.dp))
            Text(
                stringResource(R.string.empty_servers), color = NX.muted, fontSize = 18.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp),
            )
            return@Column
        }

        LazyVerticalGrid(
            // 6 slots: a full row is 3 tiles of 2; a last row of 1 or 2 tiles stretches to fill it
            columns = GridCells.Fixed(if (glassStyle) 1 else if (modern) 2 else 6),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                // swipe left/right anywhere over the list: next / previous category (All, AI, Games)
                .swipeCategories { dir ->
                    val all = ServerCategory.entries
                    val next = all[(all.indexOf(categoryNow.value) + dir).coerceIn(0, all.size - 1)]
                    if (next != categoryNow.value) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        category = next
                    }
                }
                // Soft fade where the grid slides under the pinned header (only once scrolled)
                .graphicsLayer { compositingStrategy = if (fadeState.value > 0f || bottomFade > 0.dp) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
                .drawWithContent {
                    drawContent()
                    if (bottomFade > 0.dp) {
                        // full -> faint just above the bar, a hint of the tiles behind it, nothing under the tab bar
                        val band = bottomFade.toPx()
                        val top = size.height - band
                        val lead = (48.dp.toPx() / band).coerceIn(0.05f, 0.5f)
                        val barEnd = ((48.dp + 72.dp).toPx() / band).coerceIn(lead + 0.05f, 0.9f)
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Black, lead to Color.Black.copy(alpha = 0.3f), barEnd to Color.Black.copy(alpha = 0.06f), 1f to Color.Transparent,
                                startY = top, endY = size.height,
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(0f, top),
                            size = androidx.compose.ui.geometry.Size(size.width, band),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    val fade = fadeState.value
                    if (fade > 0f) {
                        val h = 34.dp.toPx() * fade
                        drawRect(
                            Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = h),
                            size = androidx.compose.ui.geometry.Size(size.width, h),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
            contentPadding = PaddingValues(start = side, end = side, top = 14.dp, bottom = bottomPad),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(if (glassStyle) 0.dp else gap),
        ) {
            if (regular.isNotEmpty()) {
                item(key = "h_wifi", span = { GridItemSpan(maxLineSpan) }) {
                    GroupHeader(nxIcon(Icons.Filled.Wifi, NexusIcons.Wifi), R.string.wifi_category, Modifier.animateItem().padding(bottom = if (modern && !NX.nexus) 4.dp else 0.dp).crumbly())
                }
                if (glassStyle) itemsIndexed(regular, key = { _, it -> it.id }) { i, s ->
                    GlassServerRow(
                        if (s.id in freshPings) s else s.copy(pingMs = -1), selected = s.id == settings.selectedServerId, pinging = s.id in pinging,
                        first = i == 0, last = i == regular.lastIndex, modifier = Modifier.animateItem().crumbly().holdToMenu { onHold(s, it) },
                    ) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.select(s.id)
                    }
                } else if (modern) itemsIndexed(regular, key = { _, it -> it.id }, span = { i, _ -> GridItemSpan(if (regular.size % 2 == 1 && i == regular.lastIndex) 2 else 1) }) { i, s ->
                    ModernServerTile(
                        if (s.id in freshPings) s else s.copy(pingMs = -1), selected = s.id == settings.selectedServerId, pinging = s.id in pinging,
                        index = i, total = regular.size, tall = false, played = played,
                        modifier = Modifier.animateItem().crumbly().holdToMenu { onHold(s, it) },
                    ) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.select(s.id)
                    }
                } else itemsIndexed(regular, key = { _, it -> it.id }, span = { i, _ -> GridItemSpan(tileSpan(i, regular.size)) }) { i, s ->
                    ServerTile(
                        if (s.id in freshPings) s else s.copy(pingMs = -1), selected = s.id == settings.selectedServerId, pinging = s.id in pinging,
                        modifier = Modifier.animateItem().crumbly().holdToMenu { onHold(s, it) }, wide = false,
                    ) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.select(s.id)
                    }
                }
            }
            if (wl.isNotEmpty()) {
                item(key = "h_wl", span = { GridItemSpan(maxLineSpan) }) {
                    GroupHeader(nxIcon(Icons.Filled.Shield, NexusIcons.ShieldCheck), R.string.wl_bypass_category, Modifier.animateItem().padding(top = if (NX.nexus) 12.dp else if (modern) 18.dp else 6.dp, bottom = if (modern && !NX.nexus) 4.dp else 0.dp).crumbly())
                }
                if (glassStyle) itemsIndexed(wl, key = { _, it -> it.id }) { i, s ->
                    GlassServerRow(
                        if (s.id in freshPings) s else s.copy(pingMs = -1), selected = s.id == settings.selectedServerId, pinging = s.id in pinging,
                        first = i == 0, last = i == wl.lastIndex, modifier = Modifier.animateItem().crumbly().holdToMenu { onHold(s, it) },
                    ) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.select(s.id)
                    }
                } else if (modern) itemsIndexed(wl, key = { _, it -> it.id }, span = { i, _ -> GridItemSpan(if (wl.size % 2 == 1 && i == wl.lastIndex) 2 else 1) }) { i, s ->
                    ModernServerTile(
                        if (s.id in freshPings) s else s.copy(pingMs = -1), selected = s.id == settings.selectedServerId, pinging = s.id in pinging,
                        index = i, total = wl.size, tall = true, played = played,
                        modifier = Modifier.animateItem().crumbly().holdToMenu { onHold(s, it) },
                    ) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.select(s.id)
                    }
                } else itemsIndexed(wl, key = { _, it -> it.id }, span = { i, _ -> GridItemSpan(tileSpan(i, wl.size)) }) { i, s ->
                    ServerTile(
                        if (s.id in freshPings) s else s.copy(pingMs = -1), selected = s.id == settings.selectedServerId, pinging = s.id in pinging,
                        modifier = Modifier.animateItem().crumbly().holdToMenu { onHold(s, it) }, wide = false,
                    ) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.select(s.id)
                    }
                }
            }
            if (regular.isEmpty() && wl.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(R.string.servers_cat_empty), color = NX.muted, fontSize = 15.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 30.dp),
                    )
                }
            }
        }
    }
    ServerHoldMenu(
        target = hold,
        onPick = { s ->
            HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
            vm.select(s.id)
        },
        onPing = { s -> vm.pingOne(s) },
        onDismiss = { hold = null },
    )
    }
}

/** Grid span (of 6) for tile [i] of [n]: 2 normally, 3 or 6 in an incomplete last row. */
private fun tileSpan(i: Int, n: Int): Int {
    val lastRow = n % 3
    return if (lastRow != 0 && i >= n - lastRow) 6 / lastRow else 2
}

@Composable
internal fun GroupHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, titleRes: Int, modifier: Modifier = Modifier) {
    val m3 = NX.style == DesignStyle.MATERIAL3
    if (NX.style == DesignStyle.LIQUID_GLASS) {
        // iOS section header: grey, no accent
        Row(
            modifier.fillMaxWidth().padding(start = 18.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, null, tint = Ios.secondary, modifier = Modifier.size(15.dp))
            Text(stringResource(titleRes), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ios.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    Row(
        modifier.fillMaxWidth().padding(start = if (m3 && !NX.nexus) 16.dp else 6.dp, bottom = if (m3 && !NX.nexus) 8.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, tint = if (m3) NX.md3.primary else NX.accent, modifier = Modifier.size(17.dp))
        Text(
            stringResource(titleRes), fontSize = if (m3) 14.sp else 13.sp, fontWeight = if (NX.nexus) FontWeight.Bold else if (m3) FontWeight.Medium else FontWeight.SemiBold,
            color = if (m3) NX.md3.primary else NX.muted2, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** «Все / AI / Игры»: one track, one sliding pill, in the language of the current style. */
@Composable
private fun CategoryTabs(selected: ServerCategory, onSelect: (ServerCategory) -> Unit) {
    val style = NX.style
    val m3 = style == DesignStyle.MATERIAL3
    val glass = style == DesignStyle.LIQUID_GLASS
    val tabs = ServerCategory.entries
    val idx by animateFloatAsState(
        tabs.indexOf(selected).toFloat(), spring(dampingRatio = 0.72f, stiffness = 380f), label = "catPill",
    )
    val trackShape = if (m3 || glass) RoundedCornerShape(percent = 50) else RoundedCornerShape(16.dp)
    val pillShape = if (m3 || glass) RoundedCornerShape(percent = 50) else RoundedCornerShape(12.dp)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .liquidJelly(0.4f)
            .height(50.dp)
            .clip(trackShape)
            .then(
                when {
                    m3 -> Modifier.background(NX.md3.surfaceContainerHigh)
                    glass -> Modifier.background(NX.card).nxBorder(trackShape)
                    else -> Modifier.background(NX.card).nxBorder(trackShape)
                }
            )
            .padding(4.dp)
    ) {
        val w = maxWidth / tabs.size
        Box(
            Modifier
                .offset(x = w * idx)
                .width(w)
                .fillMaxHeight()
                .clip(pillShape)
                .background(
                    when {
                        m3 -> NX.md3.secondaryContainer
                        glass -> Color.White.copy(alpha = if (NX.isLightTheme) 0.55f else 0.16f)
                        else -> NX.accent.copy(alpha = 0.18f)
                    }
                )
        )
        Row(Modifier.fillMaxSize()) {
            tabs.forEach { tab ->
                val sel = tab == selected
                val color by animateColorAsState(
                    when {
                        m3 && sel -> NX.md3.onSecondaryContainer
                        m3 -> NX.md3.onSurfaceVariant
                        sel -> NX.accentLight
                        else -> NX.muted
                    }, tween(200), label = "catText",
                )
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .selectable(
                            selected = sel,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = nxIndication(),
                            role = Role.Tab,
                        ) { onSelect(tab) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        when (tab) {
                            ServerCategory.ALL -> Icons.Filled.Public
                            ServerCategory.AI -> Icons.Filled.AutoAwesome
                            ServerCategory.GAMES -> Icons.Filled.SportsEsports
                        },
                        null, tint = color, modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(tab.titleRes), color = color, fontSize = 13.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, maxLines = 1,
                    )
                }
            }
        }
    }
}

private val LteSuffix = Regex("""\s*(LTE\s*#?\s*\d+)\s*$""", RegexOption.IGNORE_CASE)

/** One country in the grid: flag, name (LTE number on its own line), ping. */
@Composable
internal fun ServerTile(server: Server, selected: Boolean, pinging: Boolean, modifier: Modifier = Modifier, wide: Boolean = false, onClick: () -> Unit) {
    val style = NX.style
    val m3 = style == DesignStyle.MATERIAL3
    val glass = style == DesignStyle.LIQUID_GLASS
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // M3 answers a press with its ripple; the other styles have no ripple, so they squish instead
    val scale by animateFloatAsState(
        if (pressed && !m3) 0.95f else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "tilePress",
    )
    // M3 Expressive: the tile squeezes its corners while pressed and rounds out when selected
    val radius by androidx.compose.animation.core.animateDpAsState(
        if (m3 && pressed) 12.dp else if (m3 && selected) 32.dp else 20.dp,
        spring(dampingRatio = 0.7f, stiffness = 400f), label = "tileMorph",
    )
    // Liquid Glass tiles: clean round glass (the old "drop" with one square-ish tail corner read as a smudge)
    val shape = if (glass) RoundedCornerShape(percent = 50) else RoundedCornerShape(radius)
    val bg by animateColorAsState(
        when {
            m3 && selected -> NX.md3.primaryContainer
            m3 -> NX.md3.surfaceContainerHigh
            glass && selected -> NX.accent.copy(alpha = 0.22f)
            glass -> Color.Transparent
            selected -> NX.selectedFill
            else -> NX.card
        }, tween(250), label = "tileBg",
    )
    val border by animateColorAsState(
        if (selected) NX.selectedBorder else NX.cardBorder, tween(250), label = "tileBorder",
    )
    val textColor = if (m3 && selected) NX.md3.onPrimaryContainer else if (m3) NX.md3.onSurface else NX.text

    val full = cleanServerName(server.name)
    val lte = LteSuffix.find(full)
    val title = lte?.let { full.substring(0, it.range.first).trim() }?.ifEmpty { null } ?: full
    val sub = lte?.groupValues?.get(1)

    Column(
        modifier
            .liquidJelly(1f, lens = shape)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .then(if (glass) Modifier.background(NX.card).nxBorder(shape) else Modifier)
            .background(bg)
            .then(if (!m3 && !glass) Modifier.border(1.dp, border, shape) else Modifier)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = nxIndication(),
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = if (wide) 16.dp else 6.dp, vertical = if (wide) 10.dp else 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (wide) {
        // a row that spans 2 or 3 slots is laid out sideways: same info, a third of the height
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FlagBox(server.name, size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // second line: LTE number and ping, so the name gets the full width
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sub != null) {
                        Text(sub, fontSize = 11.sp, color = if (m3 && selected) textColor.copy(alpha = 0.75f) else NX.muted, maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                    }
                    PingBadge(server.pingMs, pinging)
                }
            }
        }
      } else {
        if (m3) {
            // round flag avatar; the selected tile gets a check badge on it
            Box(Modifier.size(44.dp)) {
                Box(Modifier.align(Alignment.Center)) { FlagBox(server.name, size = 40.dp, circle = true) }
                androidx.compose.animation.AnimatedVisibility(
                    selected, Modifier.align(Alignment.BottomEnd),
                    enter = androidx.compose.animation.scaleIn(spring(dampingRatio = 0.5f, stiffness = 600f)) + fadeIn(),
                    exit = androidx.compose.animation.scaleOut() + fadeOut(),
                ) {
                    Box(
                        Modifier.size(18.dp).clip(androidx.compose.foundation.shape.CircleShape).background(NX.md3.primaryContainer)
                            .padding(2.dp).clip(androidx.compose.foundation.shape.CircleShape).background(NX.md3.primary),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Check, null, tint = NX.md3.onPrimary, modifier = Modifier.size(11.dp)) }
                }
            }
        } else FlagBox(server.name, size = 36.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            title, fontSize = 13.sp, fontWeight = if (m3) FontWeight.Medium else FontWeight.SemiBold, color = textColor,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        // LTE number only where there is one (no empty placeholder line)
        if (sub != null) Text(
            sub, fontSize = 10.sp, color = if (m3 && selected) textColor.copy(alpha = 0.75f) else if (m3) NX.md3.onSurfaceVariant else NX.muted,
            maxLines = 1, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Box(Modifier.height(16.dp), contentAlignment = Alignment.Center) { PingBadge(server.pingMs, pinging) }
      }
    }
}

@Composable
private fun AutoServerButton(
    modifier: Modifier = Modifier,
    selected: Boolean,
    bestServer: Server?,
    onClick: () -> Unit
) {
    val shape = nxCardShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (isPressed) 0.98f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "autoBtnPress"
    )
    val bgColor by animateColorAsState(
        if (selected) NX.selectedFill else NX.card,
        tween(250),
        label = "autoBtnBg"
    )
    val borderColor by animateColorAsState(
        if (selected) NX.accent.copy(alpha = 0.6f) else NX.cardBorder,
        tween(250),
        label = "autoBtnBorder"
    )

    Row(
        modifier
            .height(66.dp)
            .liquidJelly()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            // Liquid Glass: the tile is real glass like every other card, the selection tints it on top
            .then(
                if (NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS)
                    Modifier.nxBorder(shape).background(if (selected) NX.accent.copy(alpha = 0.16f) else Color.Transparent)
                else Modifier.background(bgColor).border(1.dp, borderColor, shape)
            )
            .clickable(interactionSource = interactionSource, indication = nxIndication(), onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) NX.accent.copy(alpha = 0.25f) else NX.iconBtn),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Bolt, null, tint = if (selected) Color.White else NX.accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.globe_auto_select),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = NX.text,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            val sub = if (bestServer != null) cleanServerName(bestServer.name) else "AUTO"
            Text(
                sub,
                fontSize = 10.sp,
                color = NX.muted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PingTestButton(
    modifier: Modifier = Modifier,
    isPinging: Boolean,
    enabled: Boolean = !isPinging,
    onClick: () -> Unit
) {
    val shape = nxCardShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (isPressed) 0.98f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "pingBtnPress"
    )

    // Spin only while a ping is running.
    val rotationState = if (isPinging) {
        rememberInfiniteTransition(label = "pingRotate").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pingSpin"
        )
    } else null

    Row(
        modifier
            .height(66.dp)
            .liquidJelly()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(NX.card)
            .nxBorder(shape)
            .clickable(interactionSource = interactionSource, indication = nxIndication(), onClick = onClick, enabled = enabled)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(NX.iconBtn),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Refresh,
                null,
                tint = NX.accent,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationState?.let { rotationZ = it.value } }
            )
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.globe_ping_test),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = NX.text,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (isPinging) stringResource(R.string.globe_pinging) else stringResource(R.string.globe_all_servers_short),
                fontSize = 10.sp,
                color = NX.muted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * A clear horizontal swipe (64 dp, mostly sideways) reports -1 / +1 once per gesture. Touches are
 * only watched, never consumed: vertical scrolling, taps and holds keep working underneath.
 */
internal fun Modifier.swipeCategories(onSwipe: (Int) -> Unit): Modifier = composed {
    val latest = androidx.compose.runtime.rememberUpdatedState(onSwipe)
    pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
        var dx = 0f; var dy = 0f
        val need = 64.dp.toPx()
        while (true) {
            val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!c.pressed) break
            val d = c.position - c.previousPosition
            dx += d.x; dy += d.y
            // a crumbled tile being dragged about is not a category swipe
            if (Memes.crumbled) break
            if (kotlin.math.abs(dx) > need && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.8f) { latest.value(if (dx < 0) 1 else -1); break }
            if (kotlin.math.abs(dy) > need) break // that was a scroll
        }
    }
    }
}
