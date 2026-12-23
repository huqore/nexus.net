package net.nexus.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.nexus.app.MainViewModel
import net.nexus.app.R
import net.nexus.app.auth.SubscriptionNotifier
import net.nexus.app.data.DesignStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Account and subscription for Material 3 and Liquid Glass, built as a list group instead of the
 * Fluent card: a header row (avatar, name, status), one row per fact with an icon, the traffic
 * statistics and the actions. M3: tonal segments; glass: floating capsules and a glass slab.
 * [detailed] = false is the compact entry on the main settings list (tap opens the full screen).
 */
@Composable
internal fun AccountModern(vm: MainViewModel, detailed: Boolean, onOpen: () -> Unit, onLogout: () -> Unit) {
    val tgUser by vm.telegramUser.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isSyncing by vm.isSyncingTelegram.collectAsStateWithLifecycle()
    val syncCooldown by vm.syncCooldownSeconds.collectAsStateWithLifecycle()
    val providersList by vm.providers.collectAsStateWithLifecycle()
    val nexusProvider = providersList.firstOrNull { !it.isLocal } ?: providersList.firstOrNull()
    val m3 = NX.style == DesignStyle.MATERIAL3
    val gap = if (NX.nexus) 3.dp else if (m3) 2.dp else 8.dp

    Section(if (detailed) null else stringResource(R.string.settings_section_user), segmented = true) {
        val user = tgUser
        if (user == null) {
            Column(Modifier.fillMaxWidth().nxSegment(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.tg_auth_banner_subtitle), fontSize = 14.sp, color = NX.muted2, lineHeight = 19.sp)
                if (NX.nexus) NexusButton(stringResource(R.string.tg_auth_btn_login), NexusIcons.Send, Modifier.fillMaxWidth()) { vm.startTelegramAuth() }
                else Button(
                    onClick = { vm.startTelegramAuth() },
                    colors = ButtonDefaults.buttonColors(containerColor = NX.accent, contentColor = NX.onAccent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.tg_auth_btn_login), fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        } else {

        val daysLeft: Long? = if (user.expireAt.isNotBlank()) SubscriptionNotifier.getDaysLeft(user.expireAt)
        else if (nexusProvider != null && nexusProvider.expireAt > 0)
            kotlin.math.ceil((nexusProvider.expireAt * 1000 - System.currentTimeMillis()) / 86_400_000.0).toLong()
        else null
        val formattedDate: String? = runCatching {
            if (user.expireAt.isNotBlank()) {
                runCatching {
                    val zdt = java.time.Instant.parse(user.expireAt).atZone(java.time.ZoneId.systemDefault())
                    java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy").format(zdt)
                }.getOrElse {
                    SimpleDateFormat("dd.MM.yyyy", Locale.US).format(SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(user.expireAt)!!)
                }
            } else if (nexusProvider != null && nexusProvider.expireAt > 0) {
                SimpleDateFormat("dd.MM.yyyy", Locale.US).format(Date(nexusProvider.expireAt * 1000))
            } else null
        }.getOrNull()
        val daysText = when {
            formattedDate != null && daysLeft != null && daysLeft > 365 -> stringResource(R.string.sub_until_plain, formattedDate)
            formattedDate != null && daysLeft != null && daysLeft in 1..365 -> stringResource(R.string.sub_until_date, formattedDate, daysLeft)
            formattedDate != null && daysLeft == 0L -> stringResource(R.string.sub_until_today, formattedDate)
            formattedDate != null && daysLeft != null && daysLeft < 0 -> stringResource(R.string.sub_expired_on, formattedDate)
            formattedDate != null -> stringResource(R.string.sub_until_plain, formattedDate)
            daysLeft != null && daysLeft in 1..365 -> stringResource(R.string.sub_days_left, daysLeft)
            else -> stringResource(R.string.sub_unlimited)
        }
        val usedBytes = if (user.usedTrafficBytes > 0) user.usedTrafficBytes else (nexusProvider?.used ?: 0L)
        val totalBytes = if (user.trafficLimitBytes > 0) user.trafficLimitBytes else (nexusProvider?.total ?: 0L)
        val trafficText = AppLang.bytes(usedBytes, gbDecimals = 1) + " / " + (if (totalBytes > 0) AppLang.bytes(totalBytes, gbDecimals = 1) else "∞")
        val devicesText = "${maxOf(1, user.activeDevicesCount)}/${user.devicesCount}"

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            // header: avatar with the initial, name, id, status
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (!detailed) Modifier.clickable { onOpen() } else Modifier)
                    .nxSegment(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(user.formattedUsername, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = NX.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (detailed) "ID: ${user.telegramId}" else daysText,
                        fontSize = 13.sp, color = NX.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                val ok = user.isSubscribed
                Text(
                    stringResource(if (ok) R.string.sub_status_active else R.string.sub_status_expired),
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    color = if (ok) NX.green else NX.red,
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .background((if (ok) NX.green else NX.red).copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
                if (!detailed) Icon(nxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, NexusIcons.Next), null, tint = NX.muted, modifier = Modifier.padding(start = 4.dp).size(22.dp))
            }

            if (detailed) {
                FactRow(nxIcon(Icons.Filled.Event, NexusIcons.CalendarDays), stringResource(R.string.settings_sub_label), daysText)
                FactRow(nxIcon(Icons.Filled.DataUsage, NexusIcons.Gauge), stringResource(R.string.settings_traffic_label), trafficText)
                FactRow(nxIcon(Icons.Filled.Devices, NexusIcons.Smartphone), stringResource(R.string.settings_devices_label), devicesText)

                val today = remember { net.nexus.app.data.TrafficStatsManager.getTodayBytes(context) }
                val week = remember { net.nexus.app.data.TrafficStatsManager.getWeekBytes(context) }
                val month = remember { net.nexus.app.data.TrafficStatsManager.getMonthBytes(context) }
                val showMonth = daysLeft == null || daysLeft > 30 || user.cleanUsername.equals("huqore", ignoreCase = true)
                Column(Modifier.fillMaxWidth().nxSegment(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.traffic_stats_title), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = NX.muted2)
                    StatLine(stringResource(R.string.traffic_stats_today), net.nexus.app.data.TrafficStatsManager.formatTraffic(today))
                    StatLine(stringResource(R.string.traffic_stats_week), net.nexus.app.data.TrafficStatsManager.formatTraffic(week))
                    if (showMonth) StatLine(stringResource(R.string.traffic_stats_month), net.nexus.app.data.TrafficStatsManager.formatTraffic(month))
                }
            }

            Row(
                Modifier.fillMaxWidth().nxSegment(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (NX.nexus) {
                    NexusPill(stringResource(R.string.acct_logout_short), NexusIcons.LogOut, Modifier.weight(1f), ink = NX.red, onClick = onLogout)
                    NexusPill(
                        if (syncCooldown > 0) stringResource(R.string.tg_auth_btn_sync_cooldown, syncCooldown) else stringResource(R.string.acct_refresh_short),
                        NexusIcons.RefreshCw, Modifier.weight(1.25f), enabled = !isSyncing && syncCooldown == 0, busy = isSyncing,
                    ) { vm.syncTelegramSubscription() }
                    return@Row
                }
                TextButton(onClick = onLogout, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.acct_logout_short), color = NX.red, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { vm.syncTelegramSubscription() },
                    enabled = !isSyncing && syncCooldown == 0,
                    modifier = Modifier.weight(1.4f).heightIn(min = 44.dp),
                    colors = if (m3) ButtonDefaults.buttonColors(containerColor = NX.md3.primary, contentColor = NX.md3.onPrimary)
                    else ButtonDefaults.buttonColors(containerColor = NX.accent.copy(alpha = 0.55f), contentColor = NX.text),
                ) {
                    if (isSyncing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = androidx.compose.material3.LocalContentColor.current)
                    else Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (syncCooldown > 0) stringResource(R.string.tg_auth_btn_sync_cooldown, syncCooldown) else stringResource(R.string.acct_refresh_short),
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    }
}

/** One fact as a list item: a bare leading icon, label, value on the right. */
@Composable
private fun FactRow(icon: ImageVector, label: String, value: String) {
    val m3 = NX.style == DesignStyle.MATERIAL3
    Row(Modifier.fillMaxWidth().nxSegment(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (NX.nexus) NX.md3.primary else if (m3) NX.md3.onSurfaceVariant else NX.text.copy(alpha = 0.8f), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, fontSize = 15.sp, color = NX.muted2, maxLines = 1, modifier = Modifier.weight(1f))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NX.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, color = NX.muted, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = NX.text)
    }
}
