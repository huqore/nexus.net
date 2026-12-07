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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
@Composable
fun ServersScreen(vm: MainViewModel) {
    val providers by vm.providers.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val pinging by vm.pinging.collectAsStateWithLifecycle()

    val ctx = LocalContext.current
    val allServers = remember(providers) { providers.flatMap { it.servers } }
    val bestServer = remember(allServers) { Store(ctx).peekAutoServer(allServers) }
    val (wlAll, regularAll) = remember(allServers) { allServers.partition { Store.isWlBypass(it) } }
    var category by rememberSaveable { mutableStateOf(ServerCategory.ALL) }
    val regular = remember(regularAll, category) { regularAll.filter { category.accepts(it, wl = false) } }
    val wl = remember(wlAll, category) { wlAll.filter { category.accepts(it, wl = true) } }

    val gridState = rememberLazyGridState()
    val fadeTarget by remember { derivedStateOf { gridState.canScrollBackward } }
    val fade by animateFloatAsState(if (fadeTarget) 1f else 0f, tween(220), label = "gridFade")
    // Material 3: a segmented list (rows grouped into one rounded block, 2 dp apart) instead of tiles
    val m3 = NX.style == DesignStyle.MATERIAL3

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Static header: a title that collapsed on scroll resized the grid every frame and could
            // flip back and forth at the threshold (the scroll stutter); the whole header stays put.
            Text(
                slopify(stringResource(R.string.servers_title), "🌍"), fontSize = 34.sp, fontWeight = FontWeight.Bold,
                color = slopInk(androidx.compose.ui.graphics.Color.Unspecified), style = slopHeadline(),
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().crumbly(),
            )
            if (providers.isNotEmpty()) {
                Row(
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
                    val isPingCooldown by vm.isPingCooldownActive.collectAsStateWithLifecycle()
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
                Box(Modifier.crumbly()) { CategoryTabs(category) {
                    if (it != category) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        category = it
                    }
                } }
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
            columns = GridCells.Fixed(6),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                // Soft fade where the grid slides under the pinned header (only once scrolled)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (fade > 0f) {
                        val h = 34.dp.toPx() * fade
                        drawRect(
                            Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = h),
                            size = androidx.compose.ui.geometry.Size(size.width, h),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 130.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(if (m3) 2.dp else 10.dp),
        ) {
            if (regular.isNotEmpty()) {
                item(key = "h_wifi", span = { GridItemSpan(maxLineSpan) }) {
                    GroupHeader(Icons.Filled.Wifi, R.string.wifi_category, Modifier.animateItem().crumbly())
                }
                if (m3) itemsIndexed(regular, key = { _, it -> it.id }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { i, s ->
                    M3ServerRow(
                        s, selected = s.id == settings.selectedServerId, pinging = s.id in pinging,
                        first = i == 0, last = i == regular.lastIndex, modifier = Modifier.animateItem().crumbly(),
                    ) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.select(s.id)
                    }
                } else itemsIndexed(regular, key = { _, it -> it.id }, span = { i, _ -> GridItemSpan(tileSpan(i, regular.size)) }) { i, s ->
                    ServerTile(
                        s, selected = s.id == settings.selectedServerId, pinging = s.id in pinging,
                        modifier = Modifier.animateItem().crumbly(), wide = false,
                    ) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.select(s.id)
                    }
                }
            }
            if (wl.isNotEmpty()) {
                item(key = "h_wl", span = { GridItemSpan(maxLineSpan) }) {
                    GroupHeader(Icons.Filled.Shield, R.string.wl_bypass_category, Modifier.animateItem().padding(top = if (m3) 18.dp else 6.dp).crumbly())
                }
                if (m3) itemsIndexed(wl, key = { _, it -> it.id }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { i, s ->
                    M3ServerRow(
                        s, selected = s.id == settings.selectedServerId, pinging = s.id in pinging,
                        first = i == 0, last = i == wl.lastIndex, modifier = Modifier.animateItem().crumbly(),
                    ) {
                        HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                        vm.select(s.id)
                    }
                } else itemsIndexed(wl, key = { _, it -> it.id }, span = { i, _ -> GridItemSpan(tileSpan(i, wl.size)) }) { i, s ->
                    ServerTile(
                        s, selected = s.id == settings.selectedServerId, pinging = s.id in pinging,
                        modifier = Modifier.animateItem().crumbly(), wide = false,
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
}

/** Grid span (of 6) for tile [i] of [n]: 2 normally, 3 or 6 in an incomplete last row. */
private fun tileSpan(i: Int, n: Int): Int {
    val lastRow = n % 3
    return if (lastRow != 0 && i >= n - lastRow) 6 / lastRow else 2
}

@Composable
private fun GroupHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, titleRes: Int, modifier: Modifier = Modifier) {
    val m3 = NX.style == DesignStyle.MATERIAL3
    Row(
        modifier.fillMaxWidth().padding(start = if (m3) 16.dp else 6.dp, bottom = if (m3) 8.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, tint = if (m3) NX.md3.primary else NX.accent, modifier = Modifier.size(17.dp))
        Text(
            stringResource(titleRes), fontSize = if (m3) 14.sp else 13.sp, fontWeight = if (m3) FontWeight.Medium else FontWeight.SemiBold,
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
    if (m3) { M3SegmentedTabs(tabs, selected, onSelect); return }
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
                            indication = if (m3) androidx.compose.material3.ripple() else null,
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
private fun ServerTile(server: Server, selected: Boolean, pinging: Boolean, modifier: Modifier = Modifier, wide: Boolean = false, onClick: () -> Unit) {
    val style = NX.style
    val m3 = style == DesignStyle.MATERIAL3
    val glass = style == DesignStyle.LIQUID_GLASS
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // M3 answers a press with its ripple; the other styles have no ripple, so they squish instead
    val scale by animateFloatAsState(
        if (pressed && !m3) 0.95f else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "tilePress",
    )
    val radius by androidx.compose.animation.core.animateDpAsState(
        if (m3 && selected) 28.dp else if (m3) 16.dp else 20.dp,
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
    val textColor = if (m3 && selected) NX.md3.onPrimaryContainer else NX.text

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
                indication = if (m3) androidx.compose.material3.ripple() else null,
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
        FlagBox(server.name, size = 36.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textColor,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        // LTE number only where there is one (no empty placeholder line)
        if (sub != null) Text(
            sub, fontSize = 10.sp, color = if (m3 && selected) textColor.copy(alpha = 0.75f) else NX.muted,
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
    if (NX.style == DesignStyle.MATERIAL3) {
        M3ActionCard(
            modifier, Icons.Filled.Bolt, stringResource(R.string.globe_auto_select),
            if (bestServer != null) cleanServerName(bestServer.name) else "AUTO", selected = selected, onClick = onClick,
        )
        return
    }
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
    if (NX.style == DesignStyle.MATERIAL3) {
        M3ActionCard(
            modifier, Icons.Filled.Refresh, stringResource(R.string.globe_ping_test),
            if (isPinging) stringResource(R.string.globe_pinging) else stringResource(R.string.globe_all_servers_short),
            selected = false, spinning = isPinging, enabled = enabled, onClick = onClick,
        )
        return
    }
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

// ---------------------------------------------------------------- Material 3

/** Auto-select / ping test as M3 tonal cards: no outline, icon in a tonal circle, press morphs the corners. */
@Composable
private fun M3ActionCard(
    modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String,
    selected: Boolean, spinning: Boolean = false, enabled: Boolean = true, onClick: () -> Unit,
) {
    val md = NX.md3
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val radius by androidx.compose.animation.core.animateDpAsState(
        if (pressed) 12.dp else if (selected) 28.dp else 20.dp, spring(dampingRatio = 0.7f, stiffness = 500f), label = "m3CardR",
    )
    val bg by animateColorAsState(if (selected) md.primaryContainer else md.surfaceContainerHigh, tween(250), label = "m3CardBg")
    val fg = if (selected) md.onPrimaryContainer else md.onSurface
    val spin = if (spinning) rememberInfiniteTransition(label = "m3Spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "m3SpinA",
    ) else null
    Row(
        modifier.height(72.dp).clip(RoundedCornerShape(radius)).background(bg)
            .clickable(interaction, androidx.compose.material3.ripple(), enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(if (selected) md.primary else md.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon, null, tint = if (selected) md.onPrimary else md.onSecondaryContainer,
                modifier = Modifier.size(20.dp).graphicsLayer { spin?.let { rotationZ = it.value } },
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = fg, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            Text(sub, fontSize = 12.sp, color = if (selected) fg.copy(alpha = 0.75f) else md.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** M3 segmented button: outlined, full-round ends, the selected segment tonal with a check mark. */
@Composable
private fun M3SegmentedTabs(tabs: List<ServerCategory>, selected: ServerCategory, onSelect: (ServerCategory) -> Unit) {
    val md = NX.md3
    val outer = RoundedCornerShape(percent = 50)
    Row(
        Modifier.fillMaxWidth().height(40.dp).clip(outer).border(1.dp, md.outline, outer),
    ) {
        tabs.forEachIndexed { i, tab ->
            val sel = tab == selected
            val bg by animateColorAsState(if (sel) md.secondaryContainer else Color.Transparent, tween(200), label = "segBg")
            val fg = if (sel) md.onSecondaryContainer else md.onSurface
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(md.outline))
            Row(
                Modifier.weight(1f).fillMaxHeight().background(bg)
                    .selectable(
                        selected = sel, interactionSource = remember { MutableInteractionSource() },
                        indication = androidx.compose.material3.ripple(), role = Role.Tab,
                    ) { onSelect(tab) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.animation.AnimatedVisibility(sel) {
                    Row {
                        Icon(Icons.Filled.Check, null, tint = fg, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                }
                Text(stringResource(tab.titleRes), color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/**
 * One server as an M3 list item inside a segmented group: big outer corners on the first and last
 * row, small ones between; round flag avatar, name and LTE number, ping, and a radio button.
 */
@Composable
private fun M3ServerRow(
    server: Server, selected: Boolean, pinging: Boolean, first: Boolean, last: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val md = NX.md3
    val top by androidx.compose.animation.core.animateDpAsState(if (first || selected) 24.dp else 4.dp, spring(dampingRatio = 0.75f, stiffness = 500f), label = "rowTop")
    val bottom by androidx.compose.animation.core.animateDpAsState(if (last || selected) 24.dp else 4.dp, spring(dampingRatio = 0.75f, stiffness = 500f), label = "rowBottom")
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    val bg by animateColorAsState(if (selected) md.primaryContainer else md.surfaceContainerHigh, tween(250), label = "rowBg")
    val fg = if (selected) md.onPrimaryContainer else md.onSurface
    val full = cleanServerName(server.name)
    val lte = LteSuffix.find(full)
    val title = lte?.let { full.substring(0, it.range.first).trim() }?.ifEmpty { null } ?: full
    val sub = lte?.groupValues?.get(1)
    Row(
        modifier.fillMaxWidth().height(if (sub != null) 72.dp else 64.dp).clip(shape).background(bg)
            .selectable(
                selected = selected, interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(), role = Role.RadioButton, onClick = onClick,
            )
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlagBox(server.name, size = 40.dp, circle = true)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, fontSize = 13.sp, color = if (selected) fg.copy(alpha = 0.75f) else md.onSurfaceVariant, maxLines = 1)
        }
        PingBadge(server.pingMs, pinging)
        androidx.compose.material3.RadioButton(
            selected = selected, onClick = null, modifier = Modifier.padding(start = 4.dp).size(40.dp),
            colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = md.primary, unselectedColor = md.onSurfaceVariant),
        )
    }
}
