package net.nexus.app.ui

import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Image
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.nexus.app.MainViewModel
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import net.nexus.app.R
import net.nexus.app.data.DesignStyle
import net.nexus.app.data.Settings
import kotlin.math.roundToInt

/** Parts of the preview the user can tap to customise. */
private enum class Spot(val labelRes: Int) {
    STYLE(R.string.sandbox_spot_style),
    BUTTON(R.string.sandbox_spot_button),
    NAV(R.string.sandbox_spot_nav),
    BACKGROUND(R.string.sandbox_spot_bg),
}

/**
 * Appearance sandbox: a live miniature of the home screen. Tapping «NEXUS.net» opens the design
 * styles (they flow out of a drop into three columns), the power button opens its shape and press
 * effect, the bar opens regular / compact.
 */
@Composable
fun AppearanceSandbox(
    settings: Settings,
    vm: MainViewModel,
    initialOpen: Int = -1,
    // Hoisted by the caller: the section around the sandbox is built differently in Material You,
    // so state kept in here was lost when the style switched (the open panel vanished).
    openIndex: androidx.compose.runtime.MutableIntState? = null,
) {
    val ctx = LocalContext.current
    val local = rememberSaveable { androidx.compose.runtime.mutableIntStateOf(initialOpen) }
    val state = openIndex ?: local
    val open: Spot? = Spot.entries.getOrNull(state.intValue)
    val fx = remember { PressFxTrigger() }
    fun tick() = HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(nxIcon(Icons.Filled.TouchApp, NexusIcons.Hand), null, tint = NX.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.sandbox_hint), fontSize = 12.sp, color = NX.muted2, lineHeight = 16.sp)
        }
        PreviewPhone(settings, open, fx) { spot ->
            tick()
            state.intValue = if (open == spot) -1 else spot.ordinal
            if (spot == Spot.BUTTON && settings.pressEffect) fx.fire()
        }
        AnimatedContent(
            targetState = open,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false) },
            label = "sandboxPanel",
        ) { spot ->
            Box(if (NX.nexus && spot != null) Modifier.fillMaxWidth().nexusCard().padding(16.dp) else Modifier) { when (spot) {
                Spot.STYLE -> StyleDropPicker(settings.designStyle) { tick(); ThemeTransition.change { vm.setDesignStyle(it) } }
                Spot.BUTTON -> ButtonPanel(settings, onShape = { id ->
                    tick()
                    if (settings.designStyle == DesignStyle.LIQUID_GLASS) vm.setGlassButtonShape(id) else vm.setM3ButtonShape(id)
                }, onEffect = { tick(); vm.setPressEffect(it); if (it) fx.fire() }, onSize = { tick(); vm.setButtonSize(it) })
                Spot.NAV -> NavPanel(settings.navCompact) { tick(); vm.setNavCompact(it) }
                Spot.BACKGROUND -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    PhotoBgPanel(settings, vm)
                    // the style's own backdrop is only drawn without a photo
                    if (settings.bgPhotoVer == 0L) when (settings.designStyle) {
                        DesignStyle.LIQUID_GLASS -> StarsPanel(settings, vm)
                        DesignStyle.NEXUS -> NexusBgPanel(settings, vm)
                        DesignStyle.FLUENT -> BloomPanel(settings.fluentBloom) { tick(); vm.setFluentBloom(it) }
                        else -> BgPanel(settings.bgShapes) { vm.setBgShapes(it) }
                    }
                }
                null -> Spacer(Modifier.height(0.dp))
            } }
        }
    }
}

// ------------------------------------------------------------------------------------- preview

@Composable
private fun PreviewPhone(settings: Settings, open: Spot?, fx: PressFxTrigger, onSpot: (Spot) -> Unit) {
    val style = settings.designStyle.base
    val nexus = settings.designStyle == DesignStyle.NEXUS
    val m3 = style == DesignStyle.MATERIAL3
    val wide = LocalWideLayout.current
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(392.dp)
            .clip(shape)
            .background(if (m3) NX.md3.surface else NX.bg)
            .border(
                if (open == Spot.BACKGROUND) 2.dp else 1.dp,
                if (open == Spot.BACKGROUND) NX.accent else if (m3) NX.md3.outlineVariant else NX.cardBorder, shape,
            )
            // tapping the empty background (not a framed part) opens the background settings
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpot(Spot.BACKGROUND) },
    ) {
        val previewPhoto = rememberCustomPhoto(CustomPhoto.BACKGROUND, settings.bgPhotoVer)
        if (previewPhoto != null) PhotoBackdrop(previewPhoto, settings.bgPhotoBlur, settings.bgPhotoDim)
        else if (style == DesignStyle.LIQUID_GLASS && settings.showStars) StarField(level = settings.starLevel, shooting = settings.shootingLevel, interactive = false)
        if (nexus && previewPhoto == null && settings.nexusBgLevel > 0) NexusBackdropArt(settings.nexusGrid, .4f + settings.nexusBgLevel * .2f)
        if (m3 && !nexus && previewPhoto == null) BackgroundShapes(
            settings.bgShapes,
            listOf(NX.md3.surfaceContainerHigh.copy(alpha = 0.85f), NX.md3.surfaceContainerHighest.copy(alpha = 0.62f)),
        )
        if (style == DesignStyle.FLUENT && previewPhoto == null) FluentBloom(NX.accent, NX.accentLight, settings.fluentBloom)
        // Soft accent glow like the real home screen
        Canvas(Modifier.fillMaxSize()) {
            val c = androidx.compose.ui.geometry.Offset(size.width / 2, size.height * 0.42f)
            drawCircle(Brush.radialGradient(listOf(NX.accent.copy(alpha = if (nexus) 0.24f else 0.16f), Color.Transparent), center = c, radius = size.width * 0.7f), radius = size.width * 0.7f, center = c)
        }
        // On a tablet the miniature is a tablet too: the bar stands on the left, servers on the right
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        if (wide) Box(Modifier.padding(start = 14.dp).width(if (settings.navCompact) 72.dp else 88.dp)) {
            Hotspot(Spot.NAV, open == Spot.NAV, onSpot) { MiniRail(nexus, settings.navCompact) }
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Hotspot(Spot.STYLE, open == Spot.STYLE, onSpot) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)) {
                    if (nexus) NexusWordmark(25.sp) else Row(verticalAlignment = Alignment.Bottom) {
                        Text("NEXUS", fontSize = 26.sp, fontWeight = FontWeight.Black, color = NX.text)
                        Text(".net", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = NX.accentLight)
                    }
                    if (!nexus) Text("VPN", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = NX.muted, letterSpacing = 6.sp)
                }
            }
            val size = settings.buttonSize
            if (nexus && globeHome(settings) && !wide) {
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp)) {
                    Hotspot(Spot.BUTTON, open == Spot.BUTTON, onSpot) { NexusGlobeStill(Modifier.fillMaxSize()) }
                }
            } else if (size == net.nexus.app.data.ButtonSize.COMPACT && !wide) {
                // compact home, as on the real screen: server tiles that run under the connect bar and fade there
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp)) {
                    MiniServerTiles(style, Modifier.fillMaxSize())
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        Hotspot(Spot.BUTTON, open == Spot.BUTTON, onSpot) { MiniConnectBar(style, Modifier.padding(6.dp)) }
                    }
                }
            } else {
            Spacer(Modifier.weight(1f))
            Hotspot(Spot.BUTTON, open == Spot.BUTTON, onSpot) {
                if (nexus) Box(Modifier.padding(6.dp)) { NexusOrbStill(150.dp, live = true) }
                else Box(Modifier.padding(10.dp).size(128.dp), contentAlignment = Alignment.Center) {
                    PressFxLayer(
                        fx,
                        if (m3) PressFxKind.SHAPE_BURST else PressFxKind.RING,
                        if (m3) listOf(NX.md3.primary, NX.md3.tertiary, NX.md3.primaryContainer, NX.md3.secondaryContainer) else listOf(NX.accent),
                    )
                    MiniPowerButton(settings)
                }
            }
            Spacer(Modifier.weight(1f))
            }
            if (!wide) Hotspot(Spot.NAV, open == Spot.NAV, onSpot) {
                Box(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                    if (nexus) MiniDock(settings.navCompact, servers = settings.buttonSize != net.nexus.app.data.ButtonSize.COMPACT || globeHome(settings))
                    else MiniNav(style, settings.navCompact, Modifier.padding(horizontal = 8.dp), servers = settings.buttonSize != net.nexus.app.data.ButtonSize.COMPACT)
                }
            }
        }
        if (wide) MiniServerTiles(style, Modifier.weight(1.1f).padding(top = 40.dp, end = 14.dp, bottom = 14.dp).fillMaxHeight())
        }
    }
}

/** Dashed frame showing where to tap; solid and tinted when its panel is open. */
@Composable
private fun Hotspot(spot: Spot, active: Boolean, onClick: (Spot) -> Unit, content: @Composable () -> Unit) {
    val color by animateColorAsState(if (active) NX.accent else NX.muted.copy(alpha = 0.55f), label = "spotColor")
    val fill by animateColorAsState(if (active) NX.accent.copy(alpha = 0.08f) else Color.Transparent, label = "spotFill")
    val density = LocalDensity.current
    val dash = remember(density) { with(density) { PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())) } }
    Box {
    Box(
        Modifier
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(fill)
            .drawBehind {
                drawRoundRect(
                    color, cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = if (active) null else dash),
                )
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick(spot) },
    ) {
        Box(Modifier.padding(top = 6.dp)) { content() }
    }
        // Label sits on the frame's top edge, like a legend, so it never covers the content
        Text(
            stringResource(spot.labelRes),
            fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (active) NX.bg else NX.muted2,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .clip(RoundedCornerShape(50))
                .background(if (active) NX.accent else NX.iconBtn)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun MiniPowerButton(settings: Settings) {
    val style = settings.designStyle.base
    val m3Radii = rememberShapeMorph(ButtonShapes.pickable(settings.m3ButtonShape))
    val kind = DropKind.fromId(settings.glassButtonShape)
    val path = remember { Path() }
    val tones = NX.md3
    val light = NX.isLightTheme
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            when (style) {
                DesignStyle.NEXUS -> Unit // drawn by NexusOrbStill
                DesignStyle.MATERIAL3 -> {
                    ButtonShapes.path(path, m3Radii, center.x, center.y, r * 0.92f)
                    drawPath(path, tones.primary)
                }
                DesignStyle.LIQUID_GLASS -> drawGlassDrop(path, kind, r * 0.84f, light)
                DesignStyle.FLUENT -> {
                    val rr = r * 0.86f
                    drawCircle(NX.accent.copy(alpha = 0.18f), radius = rr, style = Stroke(9.dp.toPx()))
                    drawCircle(NX.accent, radius = rr, style = Stroke(3.5.dp.toPx()))
                    drawCircle(Brush.verticalGradient(listOf(NX.btnGradTop, NX.btnGradBottom)), radius = rr - 6.dp.toPx())
                }
            }
        }
        Icon(
            Icons.Filled.PowerSettingsNew, null,
            tint = if (style == DesignStyle.MATERIAL3) tones.onPrimary else NX.text,
            modifier = Modifier.size(44.dp),
        )
    }
}

/** A still of a glass drop of [kind] as it looks connected: its bump count and depth, rim and sheen. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGlassDrop(path: Path, kind: DropKind, r: Float, light: Boolean, tint: Color? = null) {
    path.reset()
    val n = 180
    for (i in 0..n) {
        val a = i * 2f * Math.PI.toFloat() / n
        val rr = r * (0.94f + kind.spikes * 0.1f * (0.5f + 0.5f * kotlin.math.cos(kind.lobes * a)))
        val x = center.x + rr * kotlin.math.cos(a); val y = center.y + rr * kotlin.math.sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, (tint ?: Color.White).copy(alpha = if (tint != null) 0.28f else if (light) 0.45f else 0.16f))
    drawPath(path, Brush.verticalGradient(0f to Color.White.copy(alpha = if (light) 0.6f else 0.24f), 0.5f to Color.Transparent, startY = center.y - r, endY = center.y + r))
    drawPath(
        path,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.8f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.32f)), startY = center.y - r, endY = center.y + r),
        style = Stroke((1f + kind.refraction).dp.toPx()),
    )
    // specular dot: sharper on dense liquids, softer on light ones
    drawCircle(Color.White.copy(alpha = 0.25f + 0.4f * kind.refraction), radius = r * (0.07f + 0.05f * kind.dispersion / 1.35f), center = androidx.compose.ui.geometry.Offset(center.x - r * 0.38f, center.y - r * 0.4f))
}

/** Miniature of the real bar: equal slots, the selected one in its pill; compact = icons only, narrower. */
@Composable
private fun MiniNav(style: DesignStyle, compact: Boolean, modifier: Modifier = Modifier, servers: Boolean = true) {
    val w by animateFloatAsState(if (compact) 0.62f else 1f, spring(dampingRatio = 0.7f, stiffness = 300f), label = "miniNavW")
    val m3 = style == DesignStyle.MATERIAL3
    val glass = style == DesignStyle.LIQUID_GLASS
    val shape = when { m3 -> RoundedCornerShape(22.dp); glass -> RoundedCornerShape(50); else -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp) }
    Row(
        modifier
            .fillMaxWidth(w)
            .clip(shape)
            .background(
                when {
                    m3 -> NX.md3.surfaceContainerHigh
                    glass -> Color.White.copy(alpha = if (NX.isLightTheme) 0.5f else 0.1f)
                    else -> NX.card
                }
            )
            .border(1.dp, if (m3) NX.md3.outlineVariant else NX.cardBorder, shape)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniNavItem(Icons.Filled.Home, R.string.tab_connect, true, compact, style)
        if (servers) MiniNavItem(Icons.Filled.Dns, R.string.tab_servers, false, compact, style)
        MiniNavItem(Icons.Filled.Settings, R.string.tab_settings, false, compact, style)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.MiniNavItem(icon: ImageVector, label: Int, selected: Boolean, compact: Boolean, style: DesignStyle) {
    val m3 = style == DesignStyle.MATERIAL3
    val pill = when {
        !selected -> Color.Transparent
        m3 -> NX.md3.secondaryContainer
        style == DesignStyle.LIQUID_GLASS -> Color.White.copy(alpha = 0.18f)
        else -> NX.accent.copy(alpha = 0.16f)
    }
    val tint = when { m3 && selected -> NX.md3.onSecondaryContainer; m3 -> NX.md3.onSurfaceVariant; selected -> NX.accentLight; else -> NX.muted }
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        Column(
            Modifier.clip(RoundedCornerShape(50)).background(pill).padding(horizontal = if (compact) 14.dp else 10.dp, vertical = if (compact) 6.dp else 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            if (!compact) Text(stringResource(label), fontSize = 9.sp, color = tint, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

// --------------------------------------------------------------------------------------- panels

/**
 * The design styles flow out of one small drop: a drop of the accent colour swells, then
 * splits and stretches into columns that settle into the style previews.
 */
@Composable
private fun StyleDropPicker(selected: DesignStyle, onSelect: (DesignStyle) -> Unit) {
    if (NX.nexus) { NexusStyleGrid(selected, onSelect); return }
    val inspection = androidx.compose.ui.platform.LocalInspectionMode.current
    val progress = remember { Animatable(if (inspection) 1f else 0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 150f)) }
    val styles = DesignStyle.entries
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(144.dp)) {
            val density = LocalDensity.current
            val gap = 8.dp
            val colW = (maxWidth - gap * (styles.size - 1)) / styles.size
            val drop = 30.dp
            styles.forEachIndexed { i, style ->
                // the middle columns leave the drop first, the outer ones follow
                val delay = if (i == 0 || i == styles.lastIndex) 0.12f else 0f
                val p = ((progress.value - delay) / (1f - delay)).coerceIn(0f, 1.2f)
                val pc = p.coerceIn(0f, 1f)
                val w = drop + (colW - drop) * p
                val h = drop + (maxHeight - drop) * p
                val finalX = (colW + gap) * i
                val startX = (maxWidth - drop) / 2
                val x = startX + (finalX - startX) * pc
                val corner = (drop / 2) + (18.dp - drop / 2) * pc
                val isSel = style == selected
                val border by animateColorAsState(if (isSel) NX.accent else NX.cardBorder, label = "dropBorder")
                val shape = RoundedCornerShape(corner)
                Box(
                    Modifier
                        .offset { with(density) { IntOffset(x.toPx().roundToInt(), 0) } }
                        .width(w.coerceAtLeast(1.dp))
                        .height(h.coerceAtLeast(1.dp))
                        .graphicsLayer { alpha = (progress.value * 4f).coerceIn(0f, 1f) }
                        .clip(shape)
                        .background(lerpColor(NX.accent, NX.card, (pc * 1.6f).coerceIn(0f, 1f)))
                        .border(if (isSel) 2.dp else 1.dp, border.copy(alpha = pc), shape)
                        .clickable(enabled = pc > 0.9f) { onSelect(style) },
                ) {
                    if (pc > 0.55f) {
                        Column(
                            Modifier.fillMaxSize().padding(6.dp).graphicsLayer { alpha = ((pc - 0.55f) / 0.45f).coerceIn(0f, 1f) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            DesignStylePreview(style, Modifier.fillMaxWidth().weight(1f))
                            Spacer(Modifier.height(5.dp))
                            Text(
                                stringResource(style.titleRes), fontSize = 11.5.sp, lineHeight = 14.sp, maxLines = 2, minLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSel) NX.accentLight else NX.text,
                            )
                        }
                    }
                }
            }
        }
        Text(stringResource(selected.subtitleRes), fontSize = 12.sp, color = NX.muted, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

@Composable
private fun ButtonPanel(settings: Settings, onShape: (String) -> Unit, onEffect: (Boolean) -> Unit, onSize: (net.nexus.app.data.ButtonSize) -> Unit) {
    val style = settings.designStyle
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Size first: "small" turns the home into the compact list + connect bar
        PanelTitle(stringResource(R.string.btn_size_title))
        NxChoiceGroup(listOf(net.nexus.app.data.ButtonSize.NORMAL, net.nexus.app.data.ButtonSize.COMPACT), settings.buttonSize, onSize, height = 40.dp) { o, _ ->
            Text(
                stringResource(when (o) {
                    net.nexus.app.data.ButtonSize.COMPACT -> if (NX.nexus) R.string.btn_size_orbit else R.string.btn_size_small
                    net.nexus.app.data.ButtonSize.NORMAL -> R.string.btn_size_normal
                }),
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            )
        }
        Text(
            stringResource(when (settings.buttonSize) {
                net.nexus.app.data.ButtonSize.COMPACT -> if (globeHome(settings)) R.string.btn_size_globe_sub else R.string.btn_size_small_sub
                net.nexus.app.data.ButtonSize.NORMAL -> R.string.btn_size_normal_sub
            }),
            fontSize = 12.sp, color = NX.muted2, lineHeight = 16.sp,
        )
        // the planet has one round button: no shapes to choose from
        if (!globeHome(settings)) Spacer(Modifier.height(2.dp))
        if (!globeHome(settings)) PanelTitle(stringResource(R.string.sandbox_shape_title))
        if (globeHome(settings)) Unit else if (style == DesignStyle.FLUENT) {
            Text(stringResource(R.string.sandbox_shape_fluent), fontSize = 13.sp, color = NX.muted2)
        } else if (style == DesignStyle.NEXUS) {
            Text(stringResource(R.string.sandbox_shape_nexus), fontSize = 13.sp, color = NX.muted2)
        } else {
            if (style == DesignStyle.LIQUID_GLASS) {
                val current = DropKind.fromId(settings.glassButtonShape)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropKind.picks.forEach { k ->
                        DropCell(k, k == current, Modifier.weight(1f)) { onShape(k.id) }
                    }
                }
            } else {
                val current = ButtonShapes.pickable(settings.m3ButtonShape)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ButtonShapes.all.forEach { d -> ShapeCell(d.id, d.id == current, Modifier.weight(1f)) { onShape(d.id) } }
                }
                Text(ButtonShapes.def(current).let { AppLang.t(it.ru, it.en) }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = NX.accentLight, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.sandbox_effect_title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NX.text)
                Text(
                    stringResource(
                        when (style) {
                            DesignStyle.NEXUS -> if (globeHome(settings)) R.string.sandbox_effect_globe else R.string.sandbox_effect_nexus
                            DesignStyle.MATERIAL3 -> R.string.sandbox_effect_m3
                            DesignStyle.LIQUID_GLASS -> R.string.sandbox_effect_glass
                            DesignStyle.FLUENT -> R.string.sandbox_effect_fluent
                        }
                    ),
                    fontSize = 12.sp, color = NX.muted2, lineHeight = 16.sp,
                )
            }
            NxSwitch(checked = settings.pressEffect, onCheckedChange = onEffect)
        }
    }
}

@Composable
private fun ChoiceCell(selected: Boolean, label: String, modifier: Modifier, onClick: () -> Unit, caption: Boolean = false, draw: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit) {
    val bg by animateColorAsState(if (selected) NX.accent.copy(alpha = 0.16f) else Color.Transparent, label = "cellBg")
    val fill = if (selected) NX.accent else NX.muted.copy(alpha = 0.55f)
    val scale by animateFloatAsState(if (selected) 1f else 0.86f, spring(dampingRatio = 0.5f, stiffness = 400f), label = "cellScale")
    Box(
        modifier
            .height(if (caption) 76.dp else 60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(if (selected) 1.5.dp else 0.dp, if (selected) NX.accent else Color.Transparent, RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(40.dp).graphicsLayer { scaleX = scale; scaleY = scale }) { draw(fill) }
            if (caption) Text(label, fontSize = 10.sp, color = if (selected) NX.accentLight else NX.muted2, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ShapeCell(id: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    // the live shape is shown alive in the picker too
    val radii = if (id == ButtonShapes.LIVE) rememberShapeMorph(id) else remember(id) { ButtonShapes.radii(id) }
    val path = remember { Path() }
    ChoiceCell(selected, ButtonShapes.def(id).let { AppLang.t(it.ru, it.en) }, modifier, onClick) { fill ->
        ButtonShapes.path(path, radii, center.x, center.y, size.minDimension / 2f)
        drawPath(path, fill)
    }
}

@Composable
private fun DropCell(kind: DropKind, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val path = remember { Path() }
    val light = NX.isLightTheme
    val accent = NX.accent
    ChoiceCell(selected, AppLang.t(kind.ru, kind.en), modifier, onClick, caption = true) { _ ->
        drawGlassDrop(path, kind, size.minDimension / 2f * 0.9f, light, tint = if (selected) accent else null)
    }
}

@Composable
private fun NavPanel(compact: Boolean, onChange: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PanelTitle(stringResource(R.string.sandbox_spot_nav))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NavOption(false, compact, R.string.sandbox_nav_regular, Modifier.weight(1f)) { onChange(false) }
            NavOption(true, compact, R.string.sandbox_nav_compact, Modifier.weight(1f)) { onChange(true) }
        }
        Text(
            stringResource(if (compact) R.string.sandbox_nav_compact_sub else R.string.sandbox_nav_regular_sub),
            fontSize = 12.sp, color = NX.muted2, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** Compact choice card: the real bar drawn at full proportions and scaled down, plus its name. */
@Composable
private fun NavOption(value: Boolean, current: Boolean, title: Int, modifier: Modifier, onClick: () -> Unit) {
    val sel = value == current
    val border by animateColorAsState(if (sel) NX.accent else NX.cardBorder, label = "navOptBorder")
    val bg by animateColorAsState(if (sel) NX.accent.copy(alpha = 0.10f) else Color.Transparent, label = "navOptBg")
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(if (sel) 2.dp else 1.dp, border, RoundedCornerShape(18.dp))
            .selectable(selected = sel, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // The bar is laid out at real size in a fixed box and only then scaled down, so the compact
        // one is visibly narrower and the regular one keeps its labels (a fixed width on the bar
        // itself made both the same width, and a short box clipped the labels).
        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.requiredSize(if (NX.nexus) 330.dp else 280.dp, 76.dp).graphicsLayer { val s = if (NX.nexus) .46f else .52f; scaleX = s; scaleY = s },
                contentAlignment = Alignment.Center,
            ) { if (NX.nexus) MiniDock(value) else MiniNav(NX.style, value) }
        }
        Text(stringResource(title), fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold, color = if (sel) NX.accentLight else NX.text)
    }
}

@Composable
private fun BgPanel(count: Int, onChange: (Int) -> Unit) {
    val ctx = LocalContext.current
    var last by remember { mutableStateOf(if (count > 0) count else 4) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelTitle(stringResource(R.string.sandbox_spot_bg))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.sandbox_bg_shapes), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NX.text)
                Text(stringResource(R.string.sandbox_bg_sub), fontSize = 12.sp, color = NX.muted2, lineHeight = 16.sp)
            }
            NxSwitch(
                checked = count > 0,
                onCheckedChange = { on -> HapticManager.trigger(ctx, net.nexus.app.data.HapticIntensity.LIGHT, HapticType.CLICK); onChange(if (on) last else 0) })
        }
        androidx.compose.animation.AnimatedVisibility(visible = count > 0) {
            Column {
                Text(stringResource(R.string.sandbox_bg_count, count.coerceAtLeast(1)), fontSize = 13.sp, color = NX.muted2)
                NxSlider(
                    value = count.coerceAtLeast(1).toFloat(),
                    onValueChange = { v -> val n = kotlin.math.round(v).toInt(); if (n != count) { last = n; onChange(n) } },
                    valueRange = 1f..BG_SHAPES_MAX.toFloat(),
                    steps = BG_SHAPES_MAX - 2)
            }
        }
    }
}

/** The NEXUS dock in miniature: every size is the real one (NexusDock) times the same factor, so it never looks flattened. */
@Composable
private fun MiniDock(compact: Boolean, servers: Boolean = true) {
    val t = NX.md3
    val keys = listOfNotNull(R.string.tab_connect to NexusIcons.Home, (R.string.tab_servers to NexusIcons.Servers).takeIf { servers }, R.string.tab_settings to NexusIcons.Settings)
    val small by animateFloatAsState(if (compact) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 300f), label = "miniDockW")
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val k = (maxWidth.value / 361f).coerceAtMost(1f)
        val others = keys.size - 1
        val width = androidx.compose.ui.util.lerp(361f, 88f + 62f * others + 14f, small.coerceIn(0f, 1.1f)); val high = 72f - 8f * small
        Row(
            Modifier.size((width * k).dp, (high * k).dp).clip(CircleShape).background(t.surfaceContainerLow).border(1.dp, t.primary.copy(alpha = .22f), CircleShape).padding((7 * k).dp),
            horizontalArrangement = Arrangement.spacedBy((6 * k).dp),
        ) {
            keys.forEachIndexed { i, (label, icon) ->
                Row(
                    Modifier.weight(if (i == 0) 1.95f - .38f * small else 1f).fillMaxHeight().then(if (i == 0) Modifier.clip(CircleShape).background(t.primary) else Modifier.nexusPanel(CircleShape, 0f)),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, null, tint = if (i == 0) t.onPrimary else t.onSurfaceVariant, modifier = Modifier.size((24 * k).dp))
                    if (i == 0 && !compact) Text(stringResource(label), fontSize = (15 * k).sp, letterSpacing = (-.02).em, fontWeight = FontWeight.Bold, color = t.onPrimary, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = (9 * k).dp))
                }
            }
        }
    }
}

/** The side bar of a wide window in miniature. */
@Composable
private fun MiniRail(nexus: Boolean, compact: Boolean) {
    val t = NX.md3
    Column(
        Modifier.padding(8.dp).fillMaxWidth()
            .then(if (nexus) Modifier.clip(RoundedCornerShape(26.dp)).background(t.surfaceContainerLow).border(1.dp, t.primary.copy(alpha = .22f), RoundedCornerShape(26.dp)).padding(5.dp) else Modifier),
        verticalArrangement = Arrangement.spacedBy(if (nexus) 5.dp else 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        listOf(NexusIcons.Home to R.string.tab_connect, NexusIcons.Settings to R.string.tab_settings).forEachIndexed { i, (icon, label) ->
            val on = i == 0
            Column(
                Modifier.fillMaxWidth().height(if (on && !compact) 68.dp else 46.dp)
                    .then(if (on) Modifier.clip(RoundedCornerShape(21.dp)).background(if (nexus) t.primary else NX.accentDim) else if (nexus) Modifier.nexusPanel(RoundedCornerShape(21.dp), 0f) else Modifier),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(icon, null, tint = if (on) (if (nexus) t.onPrimary else NX.accentLight) else NX.muted, modifier = Modifier.size(19.dp))
                if (on && !compact) Text(stringResource(label), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (nexus) t.onPrimary else NX.accentLight, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** NEXUS background: the wave or the pulsing grid, on/off and brightness. */
@Composable
private fun NexusBgPanel(settings: Settings, vm: net.nexus.app.MainViewModel) {
    val ctx = LocalContext.current
    val tick = { HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TICK) }
    val level = settings.nexusBgLevel
    var last by remember { mutableStateOf(if (level > 0) level else 3) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.nexus_bg_title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NX.text, modifier = Modifier.weight(1f).padding(end = 12.dp))
            NxSwitch(checked = level > 0, onCheckedChange = { tick(); vm.setNexusBgLevel(if (it) last else 0) })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(false to R.string.nexus_bg_wave, true to R.string.nexus_bg_grid).forEach { (grid, title) ->
                val sel = level > 0 && settings.nexusGrid == grid
                val border by animateColorAsState(if (sel) NX.accent else NX.cardBorder, label = "bgArtBorder")
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).border(if (sel) 2.dp else 1.dp, border, RoundedCornerShape(18.dp))
                        .selectable(selected = sel, role = Role.RadioButton) { tick(); vm.setNexusGrid(grid) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height(84.dp).background(NX.md3.surface)) { NexusBackdropArt(grid) }
                    Text(stringResource(title), fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold, color = if (sel) NX.accentLight else NX.text, maxLines = 1, modifier = Modifier.padding(vertical = 9.dp))
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(visible = level > 0) {
            Column {
                Text(stringResource(R.string.sandbox_bloom_level, level.coerceAtLeast(1)), fontSize = 13.sp, color = NX.muted2)
                NxSlider(
                    value = level.coerceAtLeast(1).toFloat(),
                    onValueChange = { v -> val n = kotlin.math.round(v).toInt(); if (n != level) { tick(); last = n; vm.setNexusBgLevel(n) } },
                    valueRange = 1f..5f, steps = 3)
            }
        }
    }
}

/** Fluent background: the accent bloom, on/off and brightness. */
@Composable
private fun BloomPanel(level: Int, onChange: (Int) -> Unit) {
    var last by remember { mutableStateOf(if (level > 0) level else 3) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelTitle(stringResource(R.string.sandbox_spot_bg))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.sandbox_bloom), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NX.text)
                Text(stringResource(R.string.sandbox_bloom_sub), fontSize = 12.sp, color = NX.muted2, lineHeight = 16.sp)
            }
            NxSwitch(checked = level > 0, onCheckedChange = { on -> onChange(if (on) last else 0) })
        }
        androidx.compose.animation.AnimatedVisibility(visible = level > 0) {
            Column {
                Text(stringResource(R.string.sandbox_bloom_level, level.coerceAtLeast(1)), fontSize = 13.sp, color = NX.muted2)
                NxSlider(
                    value = level.coerceAtLeast(1).toFloat(),
                    onValueChange = { v -> val n = kotlin.math.round(v).toInt(); if (n != level) { last = n; onChange(n) } },
                    valueRange = 1f..5f,
                    steps = 3)
            }
        }
    }
}

/** Liquid Glass background: the starry sky instead of M3 shapes. */
@Composable
private fun StarsPanel(settings: Settings, vm: net.nexus.app.MainViewModel) {
    val ctx = LocalContext.current
    val tick = { HapticManager.trigger(ctx, net.nexus.app.data.HapticIntensity.LIGHT, HapticType.TICK) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelTitle(stringResource(R.string.sandbox_spot_bg))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.appearance_stars_toggle), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NX.text)
                Text(net.nexus.app.ui.AppLang.t("Живые звёзды: гаснут, загораются, разбегаются от пальца. Тап запускает падающую звезду",
                    "Living stars: fade, flare up, scatter from your finger. A tap launches a shooting star"), fontSize = 12.sp, color = NX.muted2, lineHeight = 16.sp)
            }
            NxSwitch(checked = settings.showStars, onCheckedChange = { tick(); vm.setShowStars(it) })
        }
        androidx.compose.animation.AnimatedVisibility(visible = settings.showStars) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(net.nexus.app.ui.AppLang.t("Звёзд: ", "Stars: ") + starCountFor(settings.starLevel), fontSize = 13.sp, color = NX.muted2)
                NxSlider(
                    value = settings.starLevel.toFloat(),
                    onValueChange = { v -> val n = kotlin.math.round(v).toInt(); if (n != settings.starLevel) { tick(); vm.setStarLevel(n) } },
                    valueRange = 1f..5f, steps = 3)
                val names = listOf(
                    net.nexus.app.ui.AppLang.t("нет", "none"), net.nexus.app.ui.AppLang.t("редко", "rare"),
                    net.nexus.app.ui.AppLang.t("иногда", "sometimes"), net.nexus.app.ui.AppLang.t("часто", "often"),
                    net.nexus.app.ui.AppLang.t("звездопад", "meteor shower"),
                )
                Text(net.nexus.app.ui.AppLang.t("Падающие звёзды: ", "Shooting stars: ") + names[settings.shootingLevel.coerceIn(0, 4)], fontSize = 13.sp, color = NX.muted2)
                NxSlider(
                    value = settings.shootingLevel.toFloat(),
                    onValueChange = { v -> val n = kotlin.math.round(v).toInt(); if (n != settings.shootingLevel) { tick(); vm.setShootingLevel(n) } },
                    valueRange = 0f..4f, steps = 3)
            }
        }
    }
}

@Composable
private fun PanelTitle(text: String) {
    Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NX.text)
}


/** Pick / replace / remove one of the user's own photos. [onVersion] gets the new stamp (0 = removed). */
@Composable
private fun PhotoPickRow(kind: CustomPhoto, version: Long, title: Int, sub: Int, onVersion: (Long) -> Unit) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) scope.launch {
            val v = CustomPhotos.save(ctx, uri, kind)
            if (v > 0L) onVersion(v)
            else android.widget.Toast.makeText(ctx, ctx.getString(R.string.photo_failed), android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val thumb = rememberCustomPhoto(kind, version)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(NX.iconBtn),
            contentAlignment = Alignment.Center,
        ) {
            if (thumb != null) androidx.compose.foundation.Image(thumb, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(nxIcon(Icons.Filled.Image, NexusIcons.Image), null, tint = NX.muted2, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(stringResource(title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NX.text)
            Text(stringResource(sub), fontSize = 12.sp, color = NX.muted2, lineHeight = 16.sp)
        }
        if (NX.nexus) {
            if (version > 0L) NexusTextButton(stringResource(R.string.photo_remove), ink = NX.md3.onSurfaceVariant) { CustomPhotos.delete(ctx, kind); onVersion(0L) }
            NexusTextButton(stringResource(if (version > 0L) R.string.photo_change else R.string.photo_pick)) {
                picker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            return@Row
        }
        if (version > 0L) androidx.compose.material3.TextButton(onClick = { CustomPhotos.delete(ctx, kind); onVersion(0L) }) {
            Text(stringResource(R.string.photo_remove), color = NX.muted2)
        }
        androidx.compose.material3.TextButton(onClick = {
            picker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) {
            Text(stringResource(if (version > 0L) R.string.photo_change else R.string.photo_pick), color = NX.accentLight, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Own background photo with blur and darkening sliders. */
@Composable
private fun PhotoBgPanel(settings: Settings, vm: net.nexus.app.MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelTitle(stringResource(R.string.sandbox_spot_bg))
        PhotoPickRow(CustomPhoto.BACKGROUND, settings.bgPhotoVer, R.string.photo_bg_title, R.string.photo_bg_sub) { vm.setBgPhoto(it) }
        androidx.compose.animation.AnimatedVisibility(visible = settings.bgPhotoVer > 0L) {
            Column {
                Text(stringResource(R.string.photo_blur, settings.bgPhotoBlur), fontSize = 13.sp, color = NX.muted2)
                NxSlider(
                    value = settings.bgPhotoBlur.toFloat(),
                    onValueChange = { v -> val n = kotlin.math.round(v).toInt(); if (n != settings.bgPhotoBlur) vm.setBgPhotoBlur(n) },
                    valueRange = 0f..40f)
                Text(stringResource(R.string.photo_dim, settings.bgPhotoDim), fontSize = 13.sp, color = NX.muted2)
                NxSlider(
                    value = settings.bgPhotoDim.toFloat(),
                    onValueChange = { v -> val n = kotlin.math.round(v).toInt(); if (n != settings.bgPhotoDim) vm.setBgPhotoDim(n) },
                    valueRange = 0f..85f)
            }
        }
    }
}


/** Compact-home preview: two rows of server tiles that fade toward the bar. */
@Composable
private fun MiniServerTiles(style: DesignStyle, modifier: Modifier = Modifier) {
    val m3 = style == DesignStyle.MATERIAL3
    val tile = if (m3) NX.md3.surfaceContainerHigh else NX.card
    Column(
        modifier.fillMaxWidth().padding(horizontal = 6.dp)
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0.45f to Color.Black, 0.8f to Color.Black.copy(alpha = 0.2f), 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
            },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(4) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(2) { col ->
                    val sel = row == 0 && col == 1
                    Row(
                        Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (sel) (if (m3) NX.md3.primaryContainer else NX.accentDim) else tile)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(18.dp).clip(CircleShape).background(NX.muted.copy(alpha = 0.5f)))
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.width(36.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(NX.muted.copy(alpha = 0.5f)))
                    }
                }
            }
        }
    }
}

/** Compact-home preview: the connect bar with its switch. */
@Composable
private fun MiniConnectBar(style: DesignStyle, modifier: Modifier = Modifier) {
    val m3 = style == DesignStyle.MATERIAL3
    Row(
        modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(if (style == DesignStyle.FLUENT) 14.dp else 23.dp))
            .background(if (m3) NX.md3.surfaceContainerHigh.copy(alpha = 0.9f) else NX.card.copy(alpha = 0.85f))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(44.dp).height(26.dp).clip(CircleShape).background(if (m3) NX.md3.primary else NX.accent).padding(3.dp), contentAlignment = Alignment.CenterEnd) {
            Box(Modifier.size(20.dp).clip(CircleShape).background(if (m3) NX.md3.onPrimary else NX.onAccent))
        }
        Spacer(Modifier.width(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.width(70.dp).height(7.dp).clip(RoundedCornerShape(4.dp)).background(NX.text.copy(alpha = 0.7f)))
            Box(Modifier.width(48.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(NX.muted.copy(alpha = 0.6f)))
        }
    }
}
