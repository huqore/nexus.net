package net.nexus.app.ui

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import net.nexus.app.R
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

private val AccentPresets = listOf(
    0xFF8B5CF6, 0xFF6366F1, 0xFF3B82F6, 0xFF0EA5E9, 0xFF14B8A6, 0xFF22C55E,
    0xFF84CC16, 0xFFEAB308, 0xFFF97316, 0xFFEF4444, 0xFFEC4899, 0xFFD946EF,
    0xFFFFFFFF, 0xFF000000, // pure white and pure black accents
).map { Color(it) }

// Light and white were two identical-looking options; only one light background is offered.
private val ParticlePresets = listOf(0xFFFFFFFF, 0xFFFF85A1, 0xFF7DD3FC, 0xFFFFC857, 0xFF5EEAD4, 0xFFC4B5FD).map { Color(it) }

private enum class BgKind { DARK, AMOLED, LIGHT }

private fun hsvColor(h: Float, s: Float, v: Float) =
    Color(android.graphics.Color.HSVToColor(floatArrayOf(h.coerceIn(0f, 359.9f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))))

// [tinted] = false for white/black/grey accents: their hue is meaningless (0 = red), so no tint
private fun bgFor(kind: BgKind, hue: Float, tinted: Boolean = true): Color = when (kind) {
    BgKind.DARK -> hsvColor(hue, if (tinted) 0.38f else 0f, 0.055f)
    BgKind.AMOLED -> Color.Black
    BgKind.LIGHT -> hsvColor(hue, if (tinted) 0.04f else 0f, 0.98f)
}

/**
 * Custom theme editor: pick an accent (presets or hue/saturation/brightness) and a background
 * style; the live preview is built with the same customPalette() the app will use.
 */
@Composable
fun CustomThemeEditor(
    initialAccent: Int,
    initialBg: Int,
    initialParticles: net.nexus.app.data.CustomParticles = net.nexus.app.data.CustomParticles.NONE,
    initialParticleColor: Int = 0,
    onDismiss: () -> Unit,
    onApply: (accent: Int, bg: Int, particles: net.nexus.app.data.CustomParticles, particleColor: Int) -> Unit,
) {
    var particles by remember { androidx.compose.runtime.mutableStateOf(initialParticles) }
    // 0 = natural colours, 1 = follow the accent, otherwise a fixed ARGB colour
    var particleColor by remember { androidx.compose.runtime.mutableIntStateOf(initialParticleColor) }
    val start = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialAccent, it) }
    }
    var hue by remember { mutableFloatStateOf(start[0]) }
    // Full range: any shade down to pure black (brightness 0) or pure white (saturation 0, brightness 1)
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    var bgKind by remember {
        val c = Color(initialBg)
        mutableIntStateOf(
            when {
                c.red + c.green + c.blue < 0.02f -> BgKind.AMOLED.ordinal
                (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue) > 0.5f -> BgKind.LIGHT.ordinal
                else -> BgKind.DARK.ordinal
            }
        )
    }

    val accent = hsvColor(hue, sat, value)
    val bg = bgFor(BgKind.entries[bgKind], hue, tinted = sat >= 0.12f && value > 0.05f)
    val p = remember(accent, bg) { customPalette(accent, bg) }
    // Readable text on the accent: dark on bright accents (yellow, lime), white otherwise.
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF14121A) else Color.White

    val nexus = NX.nexus
    val m3 = !nexus && NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
    val glass = NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS
    val light = NX.isLightTheme
    // Each design style gets its own editor: M3 tonal surfaces and pills, glass panes with lit rims
    val sheet = RoundedCornerShape(if (glass) 36.dp else 28.dp)
    val label: @Composable (Int) -> Unit = { id ->
        Text(
            stringResource(id),
            color = if (m3) NX.md3.primary else if (glass) NX.accentLight else NX.muted2,
            fontSize = if (m3) 14.sp else 13.sp, fontWeight = FontWeight.SemiBold,
        )
    }
    val chipShape = RoundedCornerShape(percent = 50)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(sheet)
                .then(
                    when {
                        nexus -> Modifier.background(NX.md3.surfaceContainer).border(1.dp, if (light) NX.md3.outlineVariant else Color.White.copy(alpha = .09f), sheet)
                        m3 -> Modifier.background(NX.md3.surfaceContainerHigh)
                        glass -> Modifier
                            .background(NX.sheetBg.copy(alpha = 0.92f))
                            .background(Glass.fill(light, 2))
                            .nxBorder(sheet)
                        else -> Modifier
                            .background(NX.sheetBg.copy(alpha = 1f))
                            .background(NX.card)
                            .border(1.dp, NX.cardBorder, sheet)
                    }
                )
                .verticalScroll(rememberScrollState())
                .padding(if (m3) 24.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.custom_theme_title),
                fontSize = if (m3) 24.sp else 20.sp, fontWeight = if (m3) FontWeight.Normal else FontWeight.Bold,
                color = if (m3) NX.md3.onSurface else NX.text,
                fontFamily = if (nexus) UnboundedFamily else androidx.compose.material3.LocalTextStyle.current.fontFamily,
            )

            // Live preview: a small home screen in the chosen colours, with the particles falling in it.
            val tint: Color? = when (particleColor) { 0 -> null; 1 -> accent; else -> Color(particleColor) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(if (glass) 28.dp else 20.dp))
                    .background(p.bg)
                    .border(1.dp, if (glass) Color.White.copy(alpha = 0.18f) else p.cardBorder, RoundedCornerShape(if (glass) 28.dp else 20.dp)),
            ) {
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val c = androidx.compose.ui.geometry.Offset(size.width / 2, size.height * 0.42f)
                    drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent), center = c, radius = size.width * 0.55f), radius = size.width * 0.55f, center = c)
                }
                FallingParticles(particles, tint)
                Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("NEXUS", color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        Text(".net", color = p.accentLight, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    PreviewPowerButton(accent, onAccent, m3, glass)
                    Spacer(Modifier.weight(1f))
                    val cardShape = if (glass) chipShape else RoundedCornerShape(if (m3) 16.dp else 14.dp)
                    Row(
                        Modifier.fillMaxWidth().clip(cardShape)
                            .background(if (glass) Color.White.copy(alpha = 0.10f) else p.card)
                            .border(1.dp, if (glass) Color.White.copy(alpha = 0.22f) else p.cardBorder, cardShape)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // the same card as on the home screen, with its real hint, not a caption about the preview
                        Text(stringResource(R.string.server_card_hint), color = p.muted2, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }

            label(R.string.custom_accent)
            // Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentPresets.chunked(7).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { c ->
                            val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(c.toArgb(), it) }
                            // Black/white have no hue: picking them keeps the hue (it still tints the background)
                            val grey = hsv[1] < 0.01f
                            val sel = (grey || kotlin.math.abs(hsv[0] - hue) < 2f) && kotlin.math.abs(hsv[1] - sat) < 0.03f && kotlin.math.abs(hsv[2] - value) < 0.03f
                            Swatch(
                                fill = Brush.linearGradient(listOf(c, c)), selected = sel, m3 = m3, glass = glass,
                                onClick = { if (!grey) hue = hsv[0]; sat = hsv[1]; value = hsv[2] },
                            ) {
                                if (sel) Icon(nxIcon(Icons.Filled.Check, NexusIcons.Check), null, tint = if (c.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Hue / saturation / brightness: M3 wavy sliders, glass drops, Fluent bars
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SliderLabel(stringResource(R.string.custom_hue), m3)
                NxColorSlider(hue, 0f..359.9f, Brush.horizontalGradient((0..6).map { hsvColor(it * 60f, sat, value) })) { hue = it }
                SliderLabel(stringResource(R.string.custom_saturation), m3)
                NxColorSlider(sat, 0f..1f, Brush.horizontalGradient(listOf(hsvColor(hue, 0f, value), hsvColor(hue, 1f, value)))) { sat = it }
                SliderLabel(stringResource(R.string.custom_brightness), m3)
                NxColorSlider(value, 0f..1f, Brush.horizontalGradient(listOf(hsvColor(hue, sat, 0f), hsvColor(hue, sat, 1f)))) { value = it }
            }

            label(R.string.custom_background)
            // M3: connected button group whose chosen button morphs into a pill; glass: a drop
            // flowing between panes; Fluent: chips
            NxChoiceGroup(
                options = BgKind.entries.toList(),
                selected = BgKind.entries[bgKind],
                onSelect = { bgKind = it.ordinal },
                height = 52.dp,
            ) { kind, sel ->
                val swatch = bgFor(kind, hue, tinted = sat >= 0.12f && value > 0.05f)
                Box(
                    Modifier.size(16.dp).clip(CircleShape).background(swatch)
                        .border(1.dp, androidx.compose.material3.LocalContentColor.current.copy(alpha = 0.6f), CircleShape)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(when (kind) { BgKind.DARK -> R.string.custom_bg_dark; BgKind.AMOLED -> R.string.custom_bg_amoled; BgKind.LIGHT -> R.string.custom_bg_light }),
                    fontSize = 13.sp, maxLines = 1, softWrap = false,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    color = androidx.compose.material3.LocalContentColor.current,
                )
            }

            label(R.string.custom_particles)
            ParticlePicker(particles) { particles = it }

            if (particles != net.nexus.app.data.CustomParticles.NONE) {
                label(R.string.custom_particle_color)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    // natural, follow accent, then fixed colours
                    val options = listOf(0, 1) + ParticlePresets.map { it.toArgb() }
                    options.forEach { opt ->
                        val sel = particleColor == opt
                        Swatch(
                            fill = when (opt) {
                                0 -> Brush.sweepGradient(listOf(Color(0xFFFF85A1), Color(0xFFBAE6FD), Color(0xFFFFB347), Color(0xFFFF85A1)))
                                1 -> Brush.linearGradient(listOf(accent, accent))
                                else -> Brush.linearGradient(listOf(Color(opt), Color(opt)))
                            },
                            selected = sel, m3 = m3, glass = glass,
                            onClick = { particleColor = opt },
                            modifier = Modifier.semantics { contentDescription = if (opt == 0) "natural" else if (opt == 1) "accent" else "colour" },
                        ) {
                            if (opt == 1) Text("A", color = onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            else if (sel) Icon(nxIcon(Icons.Filled.Check, NexusIcons.Check), null, tint = if (opt != 0 && Color(opt).luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (nexus) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    NexusPill(stringResource(R.string.custom_cancel), null, Modifier.weight(1f).height(54.dp), onClick = onDismiss)
                    NexusButton(stringResource(R.string.custom_apply), null, Modifier.weight(1f), color = accent, ink = onAccent) { onApply(accent.toArgb(), bg.toArgb(), particles, particleColor) }
                }
                return@Column
            }
            val btn = if (m3 || glass) chipShape else RoundedCornerShape(14.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(if (m3) 48.dp else 46.dp).clip(btn)
                        .then(
                            when {
                                m3 -> Modifier.border(1.dp, NX.md3.outlineVariant, btn) // M3 outlined button
                                glass -> Modifier.background(Glass.fill(light, 1)).border(0.8.dp, Color.White.copy(alpha = 0.22f), btn)
                                else -> Modifier.background(NX.chip)
                            }
                        )
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.custom_cancel), color = if (m3) NX.md3.primary else NX.text, fontWeight = FontWeight.SemiBold) }
                Box(
                    Modifier.weight(1f).height(if (m3) 48.dp else 46.dp).clip(btn).background(accent)
                        .then(if (glass) Modifier.border(0.8.dp, Color.White.copy(alpha = 0.45f), btn) else Modifier)
                        .clickable { onApply(accent.toArgb(), bg.toArgb(), particles, particleColor) },
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.custom_apply), color = onAccent, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun SliderLabel(text: String, m3: Boolean) {
    Text(text, color = if (m3) NX.md3.onSurfaceVariant else NX.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
}

/** M3 selected check that grows in from nothing (the chip text slides aside to make room). */
@Composable
private fun AnimatedCheck(visible: Boolean) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.expandHorizontally() + androidx.compose.animation.scaleIn(),
        exit = androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.scaleOut(),
    ) {
        Row {
            Icon(nxIcon(Icons.Filled.Check, NexusIcons.Check), null, tint = androidx.compose.material3.LocalContentColor.current, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(3.dp))
        }
    }
}

/** Round colour swatch; the chosen one: M3 morphs into a rounded square with a ring, glass gets a lit rim. */
@Composable
private fun Swatch(
    fill: Brush, selected: Boolean, m3: Boolean, glass: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, content: @Composable () -> Unit,
) {
    val corner by androidx.compose.animation.core.animateDpAsState(if (m3 && selected) 11.dp else 17.dp, label = "swatchCorner")
    val shape = RoundedCornerShape(corner)
    Box(
        modifier.size(34.dp)
            .then(if (m3 && selected) Modifier.border(2.dp, NX.md3.primary, shape).padding(3.dp) else Modifier)
            .clip(shape)
            .background(fill)
            .then(
                when {
                    m3 -> Modifier
                    glass -> Modifier
                        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.12f))))
                        .border(if (selected) 2.dp else 0.8.dp, Color.White.copy(alpha = if (selected) 0.95f else 0.4f), shape)
                    else -> Modifier.border(if (selected) 3.dp else 1.dp, if (selected) NX.text else NX.cardBorder, shape)
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Preview power button in the style the app uses: M3 cookie, glass drop, Fluent circle. */
@Composable
private fun PreviewPowerButton(accent: Color, onAccent: Color, m3: Boolean, glass: Boolean) {
    Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            when {
                NX.nexus -> nexusOrbMark(center, r * .72f, accent)
                m3 -> {
                    val path = androidx.compose.ui.graphics.Path()
                    ButtonShapes.path(path, ButtonShapes.radii("cookie12"), center.x, center.y, r)
                    drawPath(path, accent)
                }
                glass -> {
                    drawCircle(accent.copy(alpha = 0.55f), r)
                    drawCircle(
                        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(r * 0.7f, r * 0.55f), radius = r * 0.9f), r,
                    )
                    drawCircle(
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.8f), Color.White.copy(alpha = 0.12f))), r,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()),
                    )
                }
                else -> drawCircle(accent, r * 0.92f)
            }
        }
        Icon(nxIcon(Icons.Filled.PowerSettingsNew, NexusIcons.Power), null, tint = if (glass) Color.White else onAccent, modifier = Modifier.size(30.dp))
    }
}

/** Everything that can fall, three in a row. */
@Composable
private fun ParticlePicker(selected: net.nexus.app.data.CustomParticles, onPick: (net.nexus.app.data.CustomParticles) -> Unit) {
    val shape = RoundedCornerShape(if (NX.nexus) 16.dp else 12.dp)
    val on = if (NX.nexus) NX.md3.primaryContainer else NX.accentDim; val ink = if (NX.nexus) NX.md3.onPrimaryContainer else NX.text
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        net.nexus.app.data.CustomParticles.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { kind ->
                    val sel = kind == selected
                    Box(
                        Modifier.weight(1f).height(44.dp).clip(shape).background(if (sel) on else NX.chip)
                            .border(1.dp, if (sel) NX.accent else NX.cardBorder, shape)
                            .selectable(selected = sel, role = androidx.compose.ui.semantics.Role.RadioButton) { onPick(kind) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(when (kind) {
                                net.nexus.app.data.CustomParticles.NONE -> R.string.particles_none
                                net.nexus.app.data.CustomParticles.SAKURA -> R.string.particles_sakura
                                net.nexus.app.data.CustomParticles.SNOW -> R.string.particles_snow
                                net.nexus.app.data.CustomParticles.ASH -> R.string.particles_ash
                                net.nexus.app.data.CustomParticles.RAIN -> R.string.particles_rain
                                net.nexus.app.data.CustomParticles.METEOR -> R.string.particles_meteor
                                net.nexus.app.data.CustomParticles.PRISM -> R.string.particles_prism
                                net.nexus.app.data.CustomParticles.MAPLE -> R.string.particles_maple
                                net.nexus.app.data.CustomParticles.MEADOW -> R.string.particles_meadow
                            }),
                            fontSize = 12.5.sp, maxLines = 1, softWrap = false, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) ink else NX.text,
                        )
                    }
                }
            }
        }
    }
}
