package net.nexus.app.ui

import androidx.compose.runtime.SideEffect
import kotlinx.coroutines.flow.collectLatest

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.foundation.gestures.waitForUpOrCancellation

import androidx.compose.foundation.gestures.awaitFirstDown

import androidx.compose.foundation.gestures.awaitEachGesture

import androidx.compose.foundation.gestures.detectHorizontalDragGestures

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.unit.TextUnit
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.core.animateDpAsState
import net.nexus.app.data.DesignStyle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.nexus.app.MainViewModel
import net.nexus.app.R
import net.nexus.app.data.Provider
import net.nexus.app.data.Server
import net.nexus.app.data.Store
import kotlin.math.ceil

// ---------------------------------------------------------------- small pieces

/** Right half of a simplified Albanian eagle (x from the centre, y from the top, in flag heights). */
private val AlbaniaEagleHalf = listOf(
    0f to 0.30f, 0.035f to 0.23f, 0.075f to 0.17f, 0.12f to 0.165f, 0.15f to 0.20f, 0.11f to 0.215f,
    0.08f to 0.245f, 0.065f to 0.30f, 0.11f to 0.30f, 0.20f to 0.22f, 0.30f to 0.19f, 0.37f to 0.23f,
    0.31f to 0.30f, 0.37f to 0.33f, 0.29f to 0.38f, 0.34f to 0.42f, 0.25f to 0.46f, 0.29f to 0.50f,
    0.19f to 0.52f, 0.10f to 0.55f, 0.13f to 0.63f, 0.08f to 0.645f, 0.11f to 0.75f, 0.05f to 0.725f,
    0.04f to 0.81f, 0f to 0.77f,
)

private val LteRegex = Regex("""lte\s*#?(\d+)\b""", RegexOption.IGNORE_CASE)
private val WifiWord = Regex("""wi-?fi""")
private val IsoWord = listOf("de", "fi", "nl", "se", "ee", "al", "pl", "ru", "us").associateWith { Regex("\\b" + it + "\\b") }
private fun iso(n: String, code: String) = IsoWord.getValue(code).containsMatchIn(n)

/** Server tabs on the Servers screen. Which countries belong where is the owner's call. */
enum class ServerCategory(val titleRes: Int, val codes: Set<String>, val wlCodes: Set<String>) {
    ALL(R.string.servers_cat_all, emptySet(), emptySet()),
    AI(R.string.servers_cat_ai, setOf("FI", "SE", "AL"), setOf("FI")),
    GAMES(R.string.servers_cat_games, setOf("DE", "NL", "EE"), emptySet());

    fun accepts(server: Server, wl: Boolean): Boolean {
        if (this == ALL) return true
        val code = countryCodeFor(server.name)
        return if (wl) code in wlCodes else code in codes
    }
}

fun countryCodeFor(name: String): String {
    // "Wi-Fi" in a name must not read as the ISO code "fi"
    val n = name.lowercase().replace(WifiWord, " ")
    LteRegex.find(n)?.let { m -> lteCountry(m.groupValues[1])?.let { return it } }
    return when {
        n.contains("wl") || n.contains("bypass") -> "WL"
        n.contains("\u0433\u0435\u0440\u043C\u0430\u043D") || n.contains("germany") || name.contains("\uD83C\uDDE9\uD83C\uDDEA") || iso(n, "de") -> "DE"
        n.contains("\u0444\u0438\u043D\u043B\u044F\u043D\u0434") || n.contains("finland") || name.contains("\uD83C\uDDEB\uD83C\uDDEE") || iso(n, "fi") -> "FI"
        n.contains("\u043D\u0438\u0434\u0435\u0440\u043B\u0430\u043D\u0434") || n.contains("netherlands") || n.contains("amsterdam") || name.contains("\uD83C\uDDF3\uD83C\uDDF1") || iso(n, "nl") -> "NL"
        n.contains("\u0448\u0432\u0435\u0446") || n.contains("sweden") || n.contains("stockholm") || name.contains("\uD83C\uDDF8\uD83C\uDDEA") || iso(n, "se") -> "SE"
        n.contains("\u044D\u0441\u0442\u043E\u043D") || n.contains("estonia") || n.contains("tallinn") || name.contains("\uD83C\uDDEA\uD83C\uDDEA") || iso(n, "ee") -> "EE"
        n.contains("\u0430\u043B\u0431\u0430\u043D") || n.contains("albania") || n.contains("tirana") || name.contains("\uD83C\uDDE6\uD83C\uDDF1") || iso(n, "al") -> "AL"
        n.contains("\u043F\u043E\u043B\u044C\u0448") || n.contains("poland") || n.contains("warsaw") || name.contains("\uD83C\uDDF5\uD83C\uDDF1") || iso(n, "pl") -> "PL"
        n.contains("\u0440\u043E\u0441\u0441\u0438\u044F") || n.contains("russia") || name.contains("\uD83C\uDDF7\uD83C\uDDFA") || iso(n, "ru") -> "RU"
        n.contains("usa") || n.contains("united") || name.contains("\uD83C\uDDFA\uD83C\uDDF8") || iso(n, "us") -> "US"
        else -> ""
    }
}

@Composable
fun CountryFlag(code: String, size: Dp, modifier: Modifier = Modifier) {
    when (code) {
        "DE" -> {
            // Germany: 3 horizontal stripes Black, Red, Gold
            Canvas(modifier = modifier.fillMaxSize()) {
                val h = this.size.height / 3f
                drawRect(Color(0xFF1E1E1E), Offset(0f, 0f), Size(this.size.width, h))
                drawRect(Color(0xFFDD0000), Offset(0f, h), Size(this.size.width, h))
                drawRect(Color(0xFFFFCC00), Offset(0f, h * 2f), Size(this.size.width, h))
            }
        }
        "FI" -> {
            // Finland: White background with Blue Nordic cross
            Canvas(modifier = modifier.fillMaxSize()) {
                drawRect(Color(0xFFFFFFFF), Offset.Zero, this.size)
                val barH = this.size.height * 0.26f
                val barW = this.size.width * 0.22f
                val crossX = this.size.width * 0.36f
                drawRect(Color(0xFF003580), Offset(0f, (this.size.height - barH) / 2f), Size(this.size.width, barH))
                drawRect(Color(0xFF003580), Offset(crossX - barW / 2f, 0f), Size(barW, this.size.height))
            }
        }
        "NL" -> {
            // Netherlands: 3 horizontal stripes Bright Red, White, Cobalt Blue
            Canvas(modifier = modifier.fillMaxSize()) {
                val h = this.size.height / 3f
                drawRect(Color(0xFFC8102E), Offset(0f, 0f), Size(this.size.width, h))
                drawRect(Color(0xFFFFFFFF), Offset(0f, h), Size(this.size.width, h))
                drawRect(Color(0xFF003DA5), Offset(0f, h * 2f), Size(this.size.width, h))
            }
        }
        "SE" -> {
            // Sweden: Blue background with Yellow Nordic cross
            Canvas(modifier = modifier.fillMaxSize()) {
                drawRect(Color(0xFF006AA7), Offset.Zero, this.size)
                val barH = this.size.height * 0.26f
                val barW = this.size.width * 0.22f
                val crossX = this.size.width * 0.36f
                drawRect(Color(0xFFFECC00), Offset(0f, (this.size.height - barH) / 2f), Size(this.size.width, barH))
                drawRect(Color(0xFFFECC00), Offset(crossX - barW / 2f, 0f), Size(barW, this.size.height))
            }
        }
        "EE" -> {
            // Estonia: 3 horizontal stripes Blue, Black, White
            Canvas(modifier = modifier.fillMaxSize()) {
                val h = this.size.height / 3f
                drawRect(Color(0xFF0072CE), Offset(0f, 0f), Size(this.size.width, h))
                drawRect(Color(0xFF111111), Offset(0f, h), Size(this.size.width, h))
                drawRect(Color(0xFFFFFFFF), Offset(0f, h * 2f), Size(this.size.width, h))
            }
        }
        "AL" -> {
            // Albania: red field with a simplified black double-headed eagle
            Canvas(modifier = modifier.fillMaxSize()) {
                drawRect(Color(0xFFE41E20), Offset.Zero, this.size)
                val u = this.size.height
                val cx = this.size.width / 2f
                val path = androidx.compose.ui.graphics.Path()
                AlbaniaEagleHalf.forEachIndexed { i, (x, y) ->
                    if (i == 0) path.moveTo(cx + x * u, y * u) else path.lineTo(cx + x * u, y * u)
                }
                AlbaniaEagleHalf.asReversed().forEach { (x, y) -> path.lineTo(cx - x * u, y * u) }
                path.close()
                drawPath(path, Color(0xFF111111))
            }
        }
        "PL" -> {
            // Poland: 2 horizontal stripes White, Crimson Red
            Canvas(modifier = modifier.fillMaxSize()) {
                val h = this.size.height / 2f
                drawRect(Color(0xFFFFFFFF), Offset(0f, 0f), Size(this.size.width, h))
                drawRect(Color(0xFFDC143C), Offset(0f, h), Size(this.size.width, h))
            }
        }
        "RU" -> {
            // Russia: 3 horizontal stripes White, Blue, Red
            Canvas(modifier = modifier.fillMaxSize()) {
                val h = this.size.height / 3f
                drawRect(Color(0xFFFFFFFF), Offset(0f, 0f), Size(this.size.width, h))
                drawRect(Color(0xFF0039A6), Offset(0f, h), Size(this.size.width, h))
                drawRect(Color(0xFFD52B1E), Offset(0f, h * 2f), Size(this.size.width, h))
            }
        }
        "US" -> {
            // USA
            Canvas(modifier = modifier.fillMaxSize()) {
                val stripeH = this.size.height / 7f
                for (i in 0 until 7) {
                    drawRect(if (i % 2 == 0) Color(0xFFB22234) else Color.White, Offset(0f, i * stripeH), Size(this.size.width, stripeH))
                }
                drawRect(Color(0xFF3C3B6E), Offset.Zero, Size(this.size.width * 0.45f, stripeH * 4f))
            }
        }
        "WL" -> {
            // Whitelist Bypass (Shield vector icon styled to theme)
            Box(
                modifier = modifier.fillMaxSize().background(NX.accentDim.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Shield,
                    contentDescription = null,
                    tint = NX.accentLight,
                    modifier = Modifier.size(size * 0.56f)
                )
            }
        }
        else -> {
            // Generic server icon
            Box(
                modifier = modifier.fillMaxSize().background(NX.iconBtn),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Dns,
                    contentDescription = null,
                    tint = NX.muted2,
                    modifier = Modifier.size(size * 0.52f)
                )
            }
        }
    }
}

@Composable
fun FlagBox(name: String, size: Dp = 42.dp) {
    val code = countryCodeFor(name)
    val isWl = code == "WL"
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .border(1.dp, if (isWl) NX.accentLight.copy(alpha = 0.7f) else NX.cardBorder.copy(alpha = 0.65f), shape),
        contentAlignment = Alignment.Center,
    ) {
        CountryFlag(code = code, size = size)
    }
}

private fun AnnotatedString.Builder.part(text: String, color: Color) =
    withStyle(SpanStyle(color = color)) { append(text) }

/** "VLESS · XHTTP · REALITY · JSON" with the same colour coding as the reference. */
@Composable
fun TagLine(s: Server) {
    val text = buildAnnotatedString {
        part(protoLabel(s.protocol), if (s.protocol == "shadowsocks") NX.green else NX.accent)
        part(" - ", NX.muted)
        part(s.network.uppercase(), NX.muted2)
        if (s.security != "none") {
            part(" - ", NX.muted); part(s.security.uppercase(), NX.accent)
        }
        part(" - ", NX.muted)
        part(s.source, if (s.source == "JSON") NX.yellow else NX.purple)
    }
    Text(text, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

@Composable
fun PingBadge(ms: Int, loading: Boolean) {
    if (loading) {
        CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 2.dp, color = NX.accent)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        when {
            ms == -1 -> Text("—", color = NX.muted, fontSize = 13.sp)
            ms == -2 -> Text("n/a", color = NX.muted, fontSize = 13.sp)
            else -> {
                val c = when { ms < 250 -> NX.green; ms < 500 -> NX.yellow; else -> NX.red }
                val animatedColor by animateColorAsState(c, tween(300), label = "pingColor")
                Box(Modifier.size(6.dp).clip(CircleShape).background(animatedColor))
                Spacer(Modifier.width(5.dp))
                Text("$ms ms", color = NX.text.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
fun ServerRow(
    server: Server, selected: Boolean, pinging: Boolean,
    onClick: () -> Unit, onDelete: () -> Unit,
) {
    val shape = nxCardShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val rowScale by animateFloatAsState(
        if (isPressed) 0.98f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "serverRowPress"
    )
    val bgColor by animateColorAsState(
        if (selected) NX.selectedFill else Color.Transparent,
        tween(250),
        label = "rowBg"
    )
    val borderColor by animateColorAsState(
        if (selected) NX.selectedBorder else Color.Transparent,
        tween(250),
        label = "rowBorder"
    )

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
            }
            .then(
                if (LocalSegmentedList.current && NX.style == DesignStyle.MATERIAL3) Modifier.m3Segment(selected)
                else Modifier.clip(shape).background(bgColor).border(1.dp, borderColor, shape)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = if (NX.style == DesignStyle.MATERIAL3) androidx.compose.material3.ripple() else null,
                onClick = onClick,
            )
            // M3 one-line list item with a leading avatar: 56dp minimum.
            .heightIn(min = 0.dp)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlagBox(server.name, size = 36.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            cleanServerName(server.name),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        PingBadge(server.pingMs, pinging)
    }
}

@Composable
fun IconCircleButton(icon: ImageVector, onClick: () -> Unit, spinning: Boolean = false) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (isPressed) 0.88f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "iconBtnPress"
    )

    val angle = if (spinning) {
        val t = rememberInfiniteTransition(label = "spin")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "a").value
    } else 0f
    Box(
        Modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(NX.iconBtn)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = NX.muted2, modifier = Modifier.size(22.dp).rotate(angle)) }
}

@Composable
private fun LinkChip(icon: ImageVector, label: String, color: Color, url: String) {
    val uri = LocalUriHandler.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (isPressed) 0.94f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "linkChipPress"
    )

    Row(
        Modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(NX.chip)
            .clickable(interactionSource = interactionSource, indication = null) {
                runCatching { uri.openUri(url) }
            }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = color, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------- provider card

@Composable
fun ProviderCard(
    p: Provider, selectedId: String?, refreshing: Boolean, pinging: Set<String>,
    onToggle: () -> Unit, onRefresh: () -> Unit, onPingAll: () -> Unit, onDeleteProvider: () -> Unit,
    onSelect: (Server) -> Unit, onDeleteServer: (Server) -> Unit,
) {
    val shape = nxCardShape(28.dp)

    val (wlServers, regularServers) = remember(p.servers) {
        p.servers.partition { Store.isWlBypass(it) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (regularServers.isNotEmpty()) {
            ServerGroup(Icons.Filled.Wifi, R.string.wifi_category, regularServers, selectedId, pinging, onSelect, shape)
        }
        if (wlServers.isNotEmpty()) {
            ServerGroup(Icons.Filled.Shield, R.string.wl_bypass_category, wlServers, selectedId, pinging, onSelect, shape)
        }
    }
}

/**
 * One server section (Wi-Fi / WL bypass).
 * M3 Expressive: header above, rows as a segmented list (selected row morphs, primaryContainer).
 * Fluent / Liquid Glass: the classic card with header and divider.
 */
@Composable
private fun ServerGroup(
    icon: ImageVector, titleRes: Int, servers: List<Server>, selectedId: String?, pinging: Set<String>,
    onSelect: (Server) -> Unit, shape: androidx.compose.ui.graphics.Shape,
) {    if (NX.style == DesignStyle.MATERIAL3) {
        // Material 3 Expressive: header above, servers as a segmented list (selected row morphs).
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(icon, null, tint = NX.md3.primary, modifier = Modifier.size(18.dp))
                Text(stringResource(titleRes), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = NX.md3.primary)
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                CompositionLocalProvider(LocalSegmentedList provides true) {
                    servers.forEach { s ->
                        ServerRow(server = s, selected = s.id == selectedId, pinging = s.id in pinging, onClick = { onSelect(s) }, onDelete = { })
                    }
                }
            }
        }
        return
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NX.card)
            .nxBorder(shape)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = NX.accent, modifier = Modifier.size(16.dp))
            Text(text = stringResource(titleRes), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NX.muted2, letterSpacing = 0.5.sp)
        }
        // Liquid Glass separates by depth, not by lines (iOS 26): no divider under the group title
        if (NX.style != DesignStyle.LIQUID_GLASS) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).height(1.dp)
                    .background(NX.cardBorder.copy(alpha = 0.6f))
            )
        } else {
            Spacer(Modifier.height(4.dp))
        }
        servers.forEach { s ->
            ServerRow(server = s, selected = s.id == selectedId, pinging = s.id in pinging, onClick = { onSelect(s) }, onDelete = { })
        }
    }
}

/** ProviderCard wired to the view model; used by both the Connect and Servers screens. */
@Composable
fun BoundProviderCard(vm: MainViewModel, p: Provider, selectedId: String?, refreshing: Set<String>, pinging: Set<String>) {
    ProviderCard(
        p = p, selectedId = selectedId, refreshing = p.id in refreshing, pinging = pinging,
        onToggle = { vm.toggleExpanded(p.id) },
        onRefresh = { vm.refresh(p.id) },
        onPingAll = { vm.pingProvider(p.id) },
        onDeleteProvider = { vm.deleteProvider(p.id) },
        onSelect = { vm.select(it.id) },
        onDeleteServer = { vm.deleteServer(it.id) },
    )
}

// ---------------------------------------------------------------- bottom bar

private val NavTabs = listOf(Tab.CONNECT, Tab.SERVERS, Tab.SETTINGS)

/** 0 = the tab drop is at rest, 1 = it is moving / held. The screen uses it for a tiny blur. */
object NavMotion {
    var amount by androidx.compose.runtime.mutableFloatStateOf(0f)
}

/**
 * Bottom navigation with a single sliding selection indicator.
 * Tap selects a tab; press-and-hold then drag makes the indicator follow the finger,
 * switching tabs as it passes over them ([onSlideTick] fires on each change) and
 * snapping to the nearest tab on release. Works in all three design styles.
 */
@Composable
fun FloatingNavBar(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
    onSlideTick: () -> Unit = {},
    compact: Boolean = false,
) {
    val style = NX.style
    // Compact bar: no labels. A tap needs none (the screen changes); holding a finger on the bar
    // shows the label of the tab under it, and the label glides along while the finger slides.
    var pressX by remember { mutableFloatStateOf(-1f) }
    var longHold by remember { mutableStateOf(false) }
    // Tab the label sticks to: it only lets go once the finger is 70% of the way to the next tab
    var tipIdx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val m3 = style == DesignStyle.MATERIAL3
    val glass = style == DesignStyle.LIQUID_GLASS

    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(0f) }
    val selectedIndex = NavTabs.indexOf(selected).coerceAtLeast(0)
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentTick by rememberUpdatedState(onSlideTick)
    var pressed by remember { mutableStateOf(false) }
    // The indicator is a liquid drop: it springs to the target, stretches with its speed and
    // swells while the finger is on the bar (iOS 26 tab bar).
    val indicator = remember { androidx.compose.animation.core.Animatable(selectedIndex.toFloat()) }
    // While dragging the drop sits exactly under the finger (no animation to restart = no jitter);
    // after release it springs to the selected tab.
    // Drag: ONE continuous spring, stepped every frame, pulls the drop towards the finger and keeps
    // its own velocity (restarting an animation per touch event froze the drop).
    var dragVelocity by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(dragging) {
        if (!dragging) return@LaunchedEffect
        val k = 900f
        val c = 2f * 0.8f * kotlin.math.sqrt(k)
        var v = 0f
        var last = 0L
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            last = now
            val x = indicator.value
            v += (k * (dragPos - x) - c * v) * dt
            indicator.snapTo(x + v * dt)
            dragVelocity = v
        }
    }
    // Release / tap: an under-damped spring (starting with the finger's speed) overshoots a little
    // and wobbles in place, like jelly.
    LaunchedEffect(selectedIndex, dragging) {
        if (!dragging) {
            val v0 = dragVelocity
            dragVelocity = 0f
            indicator.animateTo(selectedIndex.toFloat(), spring(dampingRatio = 0.74f, stiffness = 210f), initialVelocity = v0)
        }
    }
    // Overshoot stays inside the dock: the drop may lean past the end tab only a little
    val indicatorPos = indicator.value.coerceIn(-0.08f, NavTabs.size - 1 + 0.08f)
    val stretch = ((kotlin.math.abs(indicator.velocity) + kotlin.math.abs(dragVelocity)) * 0.028f).coerceAtMost(0.18f)
    val liftScale by animateFloatAsState(
        when { dragging -> 1.2f; pressed -> 1.12f; else -> 1f },
        spring(dampingRatio = 0.55f, stiffness = 320f), label = "navLift",
    )

    val padH = if (glass) 8.dp else 12.dp
    // "Live" bar: switching regular <-> compact morphs it (narrower island, labels fold away)
    // instead of jumping; cp = 0 regular, 1 compact.
    val cp by animateFloatAsState(if (compact) 1f else 0f, spring(dampingRatio = 0.82f, stiffness = 300f), label = "navCompact")
    val padV = androidx.compose.ui.unit.lerp(if (glass) 7.dp else 10.dp, 8.dp, cp)
    val light = NX.isLightTheme
    val pillColor = when {
        m3 -> NX.md3.secondaryContainer
        glass -> Color.White.copy(alpha = if (light) 0.49f else if (dragging) 0.22f else 0.154f)
        else -> NX.accent.copy(alpha = if (dragging) 0.20f else 0.14f)
    }
    val glassRim = Color.White.copy(alpha = if (light) 0.9f else 0.28f)

    val rowModifier = Modifier
        .fillMaxWidth()
        .pointerInput(Unit) {
            val padPx = padH.toPx()
            var hoverIndex = -1
            fun follow(x: Float) {
                val itemW = (size.width - 2 * padPx) / NavTabs.size
                dragPos = ((x - padPx) / itemW - 0.5f).coerceIn(0f, (NavTabs.size - 1).toFloat())
                // Only a light tick while passing over tabs; the screen does not change under the finger
                val idx = kotlin.math.round(dragPos).toInt()
                if (idx != hoverIndex) {
                    if (hoverIndex != -1) currentTick()
                    hoverIndex = idx
                }
            }
            // One touch: the drop follows the finger as soon as it moves (no long press needed)
            detectHorizontalDragGestures(
                onDragStart = { o -> hoverIndex = -1; dragging = true; follow(o.x) },
                onHorizontalDrag = { change, _ -> change.consume(); follow(change.position.x) },
                onDragEnd = {
                    // The tab switches only when the finger is lifted
                    val tab = NavTabs[kotlin.math.round(dragPos).toInt().coerceIn(0, NavTabs.size - 1)]
                    dragging = false
                    if (tab != currentSelected) currentOnSelect(tab)
                },
                onDragCancel = { dragging = false },
            )
        }
        .pointerInput(Unit) {
            // Swell the drop the moment the finger lands, like pressing iOS glass
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                val padPx = padH.toPx()
                val itemW = (size.width - 2 * padPx) / NavTabs.size
                pressX = ((down.position.x - padPx) / itemW - 0.5f).coerceIn(0f, (NavTabs.size - 1).toFloat())
                tipIdx = kotlin.math.round(pressX).toInt()
                pressed = true
                waitForUpOrCancellation(pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                pressed = false
            }
        }
        .drawBehind {
            // Real glass draws its indicator as a separate lens drop (see the glass branch below)
            if (glass && LiquidBackdrop.supported) return@drawBehind
            val padPx = padH.toPx()
            val itemW = (size.width - 2 * padPx) / NavTabs.size
            val grow = (liftScale - 1f) * itemW / 2
            val tl = Offset(padPx + indicatorPos * itemW - grow, padV.toPx() - grow / 3)
            val sz = Size(itemW + 2 * grow, size.height - 2 * padV.toPx() + 2 * grow / 3)
            val r = when { glass -> 24.dp.toPx(); m3 -> sz.height / 2; else -> 16.dp.toPx() }
            drawRoundRect(pillColor, topLeft = tl, size = sz, cornerRadius = CornerRadius(r, r))
            if (glass) {
                drawRoundRect(
                    glassRim, topLeft = tl, size = sz, cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 0.8.dp.toPx()),
                )
            }
        }
        .padding(horizontal = padH, vertical = padV)

    // Highlight follows the indicator while sliding, the real selection otherwise.
    val highlighted = if (dragging) NavTabs[kotlin.math.round(dragPos).toInt().coerceIn(0, NavTabs.size - 1)] else selected

    val items: @Composable RowScope.() -> Unit = {
        NavItem(Tab.CONNECT, Icons.Filled.Home, R.string.tab_connect, highlighted, onSelect, cp)
        NavItem(Tab.SERVERS, Icons.Filled.Dns, R.string.tab_servers, highlighted, onSelect, cp)
        NavItem(Tab.SETTINGS, Icons.Filled.Settings, R.string.tab_settings, highlighted, onSelect, cp)
    }
    // Floating docks get narrower in compact mode (an island, not a full-width bar)
    val dockSide = 44.dp * cp
    LaunchedEffect(pressed) {
        longHold = false
        if (pressed) { kotlinx.coroutines.delay(320); longHold = true }
    }
    val finger = if (dragging) dragPos else pressX
    LaunchedEffect(finger) {
        while (finger - tipIdx >= 0.7f && tipIdx < NavTabs.size - 1) tipIdx++
        while (tipIdx - finger >= 0.7f && tipIdx > 0) tipIdx--
    }
    val tipPos = if (pressX < 0f) -1f else tipIdx.toFloat()
    val tip: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {
        if (compact) NavLabelTip(tipPos, compact && (dragging || longHold) && tipPos >= 0f, padH)
    }

    if (glass) {
        // iOS-style floating glass capsule: fully round ends.
        val capsule = RoundedCornerShape(percent = 50)
        Box(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp + dockSide, vertical = 10.dp)
                .liquidJelly(amount = 0.3f)
        ) {
            tip()
            val realGlass = LiquidBackdrop.supported
            // Shadow on its own layer so recording the bar for the drop never clips it
            Box(
                Modifier
                    .matchParentSize()
                    .dockBounds()
                    .shadow(
                        if (light) 12.dp else 18.dp, capsule,
                        ambientColor = Color.Black.copy(alpha = if (light) 0.12f else 0.5f),
                        spotColor = Color.Black.copy(alpha = if (light) 0.16f else 0.5f),
                    )
            )
            // The bar (glass + icons + labels) is recorded so the drop on top can refract the icons
            Box(if (realGlass) Modifier.liquidDockSource() else Modifier) {
                Box(
                    Modifier
                        .matchParentSize()
                        .then(
                            // Android 13+: the bar refracts the screen content scrolling under it
                            if (realGlass) Modifier.liquidGlass(capsule, GlassSpec.Bar, LiquidBackdrop.scene)
                            else Modifier.clip(capsule).glassBlur().background(NX.card).nxBorder(capsule)
                        )
                )
                Row(modifier = rowModifier, horizontalArrangement = Arrangement.SpaceAround, content = items)
            }
            if (realGlass) {
                // Selection indicator. At rest: a plain light pill, the tab stays perfectly clear.
                // While it moves or is held: a glass drop OVER the icons that bends them (iOS 26),
                // fading in and out smoothly.
                val moving = dragging || pressed || kotlin.math.abs(indicator.velocity) > 0.08f
                val motion by animateFloatAsState(
                    if (moving) 1f else 0f,
                    spring(dampingRatio = 1f, stiffness = if (moving) 600f else 180f), label = "dropMotion",
                )
                SideEffect { NavMotion.amount = motion }
                val dropSpec = GlassSpec.Drop.copy(
                    strength = GlassSpec.Drop.strength * (0.4f + 0.6f * motion),
                    dispersion = GlassSpec.Drop.dispersion * (0.5f + 0.5f * motion),
                    blur = 0.8f * motion,
                    // no white wash: the tab under the drop keeps its real colours
                    tintDark = 0f,
                    tintLight = 0.04f * motion,
                    saturation = 1.0f + 0.15f * motion,
                )
                BoxWithConstraints(Modifier.matchParentSize().padding(horizontal = padH, vertical = padV)) {
                    val itemW = maxWidth / NavTabs.size
                    val grow = itemW * ((liftScale - 1f) / 2f)
                    val extra = itemW * stretch           // stretches along the motion...
                    val squash = maxHeight * (stretch * 0.24f) // ...and thins a little, like a liquid drop
                    Box(
                        Modifier
                            .offset(x = itemW * indicatorPos - grow - extra / 2, y = -grow / 3 + squash / 2)
                            .width(itemW + grow * 2 + extra)
                            .height(maxHeight + grow * 2 / 3 - squash)
                            .liquidGlass(RoundedCornerShape(percent = 50), dropSpec, LiquidBackdrop.dock)
                    )
                }
            }
        }
        return
    }
    if (m3) {
        // Material You Expressive dock: floating tonal pill with an outline and soft elevation;
        // the active indicator is a fully rounded pill that slides with the finger.
        val dock = RoundedCornerShape(28.dp)
        Box(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp + dockSide, vertical = 8.dp)
        ) {
            tip()
            Box(
                Modifier
                    .matchParentSize()
                    .dockBounds()
                    .shadow(10.dp, dock, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.45f))
                    .clip(dock)
                    .background(NX.md3.surfaceContainerHigh)
                    .border(1.dp, NX.md3.outlineVariant, dock)
            )
            Row(modifier = rowModifier, horizontalArrangement = Arrangement.SpaceAround, content = items)
        }
        return
    }
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Box(modifier = modifier.fillMaxWidth()) {
        tip()
        Box(
            modifier = Modifier
                .matchParentSize()
                .dockBounds()
                .clip(shape)
                .background(if (m3) NX.md3.surfaceContainer else NX.bg)
                .then(if (m3) Modifier else Modifier.background(NX.sheetBg))
                // M3 navigation bar has no outline (tonal container only).
                .then(
                    if (m3) Modifier.border(1.dp, NX.md3.outlineVariant, shape)
                    else Modifier.nxBorder(shape, color = NX.cardBorder.copy(alpha = 0.85f))
                )
        )
        Box(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Row(
                // M3 navigation bar: 80dp container.
                modifier = rowModifier,
                horizontalArrangement = Arrangement.SpaceAround,
                content = items,
            )
        }
    }
}

@Composable
private fun RowScope.NavItem(
    tab: Tab, icon: ImageVector, label: Int, selected: Tab, onSelect: (Tab) -> Unit, cp: Float = 0f,
) {
    val sel = tab == selected
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (isPressed) 0.92f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "navPressScale"
    )
    val iconScale by animateFloatAsState(
        if (sel) 1.15f else 1.0f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "navIconScale"
    )
    val m3 = NX.style == DesignStyle.MATERIAL3
    val iconColor by animateColorAsState(
        when {
            m3 && sel -> NX.md3.onSecondaryContainer
            m3 -> NX.md3.onSurfaceVariant
            sel -> NX.accentLight
            else -> NX.muted
        },
        tween(220),
        label = "navIconColor"
    )
    val textColor by animateColorAsState(
        when {
            m3 && sel -> NX.md3.onSurface
            m3 -> NX.md3.onSurfaceVariant
            sel -> NX.accentLight
            else -> NX.muted
        },
        tween(220),
        label = "navTextColor"
    )

    Column(
        Modifier
            .weight(1f)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onSelect(tab) }
            )
            .padding(vertical = androidx.compose.ui.unit.lerp(6.dp, 8.dp, cp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The selection pill is drawn by the bar (one sliding indicator), not per item.
        Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
            Icon(
                icon, stringResource(label),
                tint = iconColor,
                modifier = Modifier
                    .size(androidx.compose.ui.unit.lerp(26.dp, 27.dp, cp))
                    .scale(iconScale)
            )
        }
        if (cp < 0.999f) Text(
            stringResource(label),
            // M3: labelMedium (12sp, medium weight, 0.5sp tracking).
            fontSize = 12.sp,
            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor, maxLines = 1, softWrap = false,
            // folds away: height and opacity follow the morph
            modifier = Modifier
                .graphicsLayer { alpha = (1f - cp * 1.6f).coerceIn(0f, 1f) }
                .layout { m, c ->
                    val pl = m.measure(c)
                    val h = (pl.height * (1f - cp)).toInt().coerceAtLeast(0)
                    layout(pl.width, h) { pl.place(0, 0) }
                },
        )
    }
}


/** Label bubble above the compact bar while a finger rests on it; follows [pos] (tab index, fractional). */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.NavLabelTip(pos: Float, shown: Boolean, padH: Dp) {
    val p by animateFloatAsState(
        if (shown) 1f else 0f,
        if (shown) spring(dampingRatio = 0.7f, stiffness = 380f) else tween(180), label = "navTip",
    )
    // Remember the last tab so the bubble fades out with its label instead of blanking
    var lastPos by remember { mutableFloatStateOf(0f) }
    if (shown) lastPos = pos
    // a light spring only smooths touch jitter; it is fast enough to stay under the finger
    val glide by animateFloatAsState(lastPos, spring(dampingRatio = 0.78f, stiffness = 520f), label = "navTipGlide")
    if (p <= 0.01f) return
    val idx = kotlin.math.round(lastPos).toInt().coerceIn(0, NavTabs.size - 1)
    val label = stringResource(
        when (NavTabs[idx]) { Tab.CONNECT -> R.string.tab_connect; Tab.SERVERS -> R.string.tab_servers; Tab.SETTINGS -> R.string.tab_settings }
    )
    BoxWithConstraints(Modifier.matchParentSize().padding(horizontal = padH)) {
        val itemW = maxWidth / NavTabs.size
        Box(
            Modifier
                .offset(x = itemW * glide, y = (-50).dp)
                .width(itemW),
            contentAlignment = Alignment.TopCenter,
        ) {
            androidx.compose.animation.AnimatedContent(
                targetState = label,
                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(90)) },
                label = "navTipLabel",
                modifier = Modifier
                    .wrapContentWidth(unbounded = true)
                    .graphicsLayer {
                        alpha = p.coerceIn(0f, 1f)
                        scaleX = 0.7f + 0.3f * p; scaleY = 0.7f + 0.3f * p
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                        translationY = (1f - p) * 8.dp.toPx()
                    }
                    .shadow(6.dp, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .background(NX.text),
            ) { text ->
                Text(
                    text, color = NX.bg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}
