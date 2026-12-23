package net.nexus.app.ui

import androidx.compose.animation.core.animateFloat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import net.nexus.app.BuildConfig
import net.nexus.app.MainViewModel
import net.nexus.app.R
import net.nexus.app.update.AppReleaseInfo
import net.nexus.app.update.UpdateInstaller
import net.nexus.app.update.UpdateState
import java.io.File

@Composable
fun UpdateDialog(
    state: UpdateState,
    vm: MainViewModel,
    onConnect: () -> Unit = {},
) {
    when (state) {
        is UpdateState.Available -> {
            if (state.autoPrompt && net.nexus.app.update.UpdateChecker.isEmergency(state.release.versionName, BuildConfig.VERSION_NAME)) {
                EmergencyUpdateDialog(release = state.release, onConnect = onConnect, onLater = { vm.dismissUpdateDialog() })
            } else if (state.autoPrompt) {
                AvailableDialog(
                    release = state.release,
                    onUpdate = { vm.startDownloadUpdate(state.release) },
                    onDismiss = { vm.dismissUpdateDialog() }
                )
            }
        }
        is UpdateState.Downloading -> {
            DownloadingDialog(
                release = state.release,
                progress = state.progress,
                bytesDownloaded = state.bytesDownloaded,
                totalBytes = state.totalBytes,
                isPatch = state.isPatch,
                assembling = state.assembling,
                onCancel = { vm.cancelUpdateDownload() }
            )
        }
        is UpdateState.ReadyToInstall -> {
            ReadyDialog(
                release = state.release,
                apkFile = state.apkFile,
                onInstall = { vm.installUpdate(state.apkFile) },
                onDismiss = { vm.dismissUpdateDialog() }
            )
        }
        else -> Unit
    }
}

@Composable
private fun AvailableDialog(
    release: AppReleaseInfo,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var hasInstallPermission by remember { mutableStateOf(UpdateInstaller.canInstallApk(ctx)) }
    var askedPermission by remember { mutableStateOf(false) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val granted = UpdateInstaller.canInstallApk(ctx)
                hasInstallPermission = granted
                if (granted && askedPermission) {
                    askedPermission = false
                    onUpdate()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DialogFrame(
        onDismiss = onDismiss,
        icon = nxIcon(Icons.Filled.SystemUpdate, NexusIcons.Download), tint = NX.accentLight,
        title = stringResource(R.string.update_dialog_title),
        subtitle = {
            Text("v${BuildConfig.VERSION_NAME} → v${release.versionName}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = NX.accentLight)
            // on its own line: next to the versions it was squeezed into a one-word column
            if (release.downloadSize > 0) Text(
                if (release.patch != null) stringResource(R.string.update_patch_size, formatMb(release.downloadSize), formatMb(release.apkSize))
                else formatMb(release.downloadSize),
                fontSize = 12.sp, color = NX.muted,
            )
        },
        actions = {
            if (!hasInstallPermission) {
                PermissionNote(stringResource(R.string.update_permission_required), stringResource(R.string.update_permission_pre_hint))
                MainButton(stringResource(R.string.update_btn_grant_permission), nxIcon(Icons.Filled.Security, NexusIcons.ShieldAlert), NX.yellow, Color.Black) {
                    askedPermission = true
                    UpdateInstaller.openInstallPermissionSettings(ctx)
                }
            } else MainButton(stringResource(R.string.update_btn_update), nxIcon(Icons.Filled.Download, NexusIcons.Download), NX.accent, NX.onAccent, onUpdate)
            QuietButton(stringResource(R.string.update_btn_later), onDismiss)
        },
    ) {
        Text(stringResource(R.string.update_changelog_title), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = NX.muted2)
        Spacer(Modifier.height(8.dp))
        Text(
            release.changelog.ifBlank { stringResource(R.string.update_no_changelog) },
            fontSize = 14.sp, color = NX.text, lineHeight = 20.sp,
        )
    }
}

/**
 * One frame for every update dialog: the header and the buttons are always on screen, only the middle
 * scrolls. Before, a long text pushed the buttons off a small screen and the update could not be started.
 */
@Composable
private fun DialogFrame(
    onDismiss: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    subtitle: @Composable () -> Unit,
    actions: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
    dismissable: Boolean = true,
    body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = dismissable, dismissOnClickOutside = dismissable),
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 460.dp).fillMaxWidth()
                .nxDialogSurface(RoundedCornerShape(28.dp)).padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(tint.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = NX.text)
                    subtitle()
                }
            }
            Column(
                Modifier.padding(vertical = 18.dp).weight(1f, fill = false).heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                content = body,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), content = actions)
        }
    }
}

@Composable
private fun MainButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    color: Color,
    ink: Color,
    onClick: () -> Unit,
) = MainButton(text, icon, color, ink, true, onClick)

@Composable
private fun MainButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    color: Color,
    ink: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) = if (NX.nexus) NexusButton(text, icon, Modifier.fillMaxWidth(), enabled = enabled, color = color, ink = ink, onClick = onClick) else Button(
    onClick = onClick,
    enabled = enabled,
    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    shape = RoundedCornerShape(26.dp),
    colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = ink),
) {
    if (icon != null) {
        Icon(icon, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(text, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable
private fun QuietButton(text: String, onClick: () -> Unit) = if (NX.nexus) NexusTextButton(text, Modifier.fillMaxWidth(), NX.md3.onSurfaceVariant, onClick = onClick) else TextButton(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    colors = ButtonDefaults.textButtonColors(contentColor = NX.muted2),
) { Text(text) }

@Composable
private fun PermissionNote(title: String, hint: String?) = Row(
    Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).background(NX.yellow.copy(alpha = 0.12f)).padding(12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    Icon(nxIcon(Icons.Filled.Security, NexusIcons.ShieldAlert), null, tint = NX.yellow, modifier = Modifier.size(22.dp))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NX.text, lineHeight = 17.sp)
        if (hint != null) Text(hint, fontSize = 12.sp, color = NX.muted2, lineHeight = 16.sp)
    }
}

@Composable
private fun DownloadingDialog(
    release: AppReleaseInfo,
    progress: Float,
    bytesDownloaded: Long,
    totalBytes: Long,
    isPatch: Boolean = false,
    assembling: Boolean = false,
    onCancel: () -> Unit,
) {
    DialogFrame(
        onDismiss = {}, dismissable = false,
        icon = nxIcon(Icons.Filled.Download, NexusIcons.Download), tint = NX.accentLight,
        title = stringResource(
            when {
                assembling -> R.string.update_assembling
                isPatch -> R.string.update_downloading_patch
                else -> R.string.update_downloading
            }
        ),
        subtitle = { Text("v${release.versionName}", fontSize = 13.sp, color = NX.muted) },
        actions = { QuietButton(stringResource(R.string.update_btn_cancel), onCancel) },
    ) {
        val bar = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
        if (NX.nexus) NexusBar(progress)
        else if (progress >= 0f) LinearProgressIndicator(progress = { progress }, modifier = bar, color = NX.accent, trackColor = NX.cardBorder)
        else LinearProgressIndicator(modifier = bar, color = NX.accent, trackColor = NX.cardBorder)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (progress >= 0f) "${(progress * 100).toInt()}%" else "…", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NX.accentLight)
            if (!assembling) Text(
                "${formatMb(bytesDownloaded)} / ${if (totalBytes > 0) formatMb(totalBytes) else "…"}",
                fontSize = 12.sp, color = NX.muted,
            )
        }
    }
}

@Composable
private fun ReadyDialog(
    release: AppReleaseInfo,
    apkFile: File,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var hasInstallPermission by remember { mutableStateOf(UpdateInstaller.canInstallApk(ctx)) }

    // Starts the installer at once when the permission is there, also after it was granted in the system
    // settings (it used to be checked only once, so the dialog kept asking for it after the return).
    var launched by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        hasInstallPermission = UpdateInstaller.canInstallApk(ctx)
        if (hasInstallPermission && !launched) {
            launched = true
            onInstall()
        }
        onPauseOrDispose { }
    }

    DialogFrame(
        onDismiss = onDismiss,
        icon = nxIcon(Icons.Filled.CheckCircle, NexusIcons.Check), tint = NX.green,
        title = stringResource(R.string.update_ready_title),
        subtitle = { Text("v${release.versionName}", fontSize = 13.sp, color = NX.muted) },
        actions = {
            if (!hasInstallPermission) {
                PermissionNote(stringResource(R.string.update_permission_required), null)
                MainButton(stringResource(R.string.update_btn_grant_permission), nxIcon(Icons.Filled.Security, NexusIcons.ShieldAlert), NX.yellow, Color.Black) {
                    UpdateInstaller.openInstallPermissionSettings(ctx)
                }
            } else MainButton(stringResource(R.string.update_btn_install), null, NX.green, Color.Black, onInstall)
            QuietButton(stringResource(R.string.cancel), onDismiss)
        },
    ) {
        Text(stringResource(R.string.update_ready_desc), fontSize = 14.sp, color = NX.muted2, lineHeight = 20.sp)
    }
}

/** Download bar; a light runs along it while the size is not known. */
@Composable
private fun NexusBar(progress: Float) {
    val c = NX.md3
    val run = androidx.compose.animation.core.rememberInfiniteTransition(label = "nxBar").animateFloat(
        0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1300)), label = "nxBarRun")
    val part by androidx.compose.animation.core.animateFloatAsState(progress.coerceIn(0f, 1f), label = "nxBarPart")
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)) {
        val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
        drawRoundRect(c.surfaceContainerHighest, cornerRadius = r)
        if (progress >= 0f) drawRoundRect(c.primary, size = androidx.compose.ui.geometry.Size((size.width * part).coerceAtLeast(size.height), size.height), cornerRadius = r)
        else { val w = size.width * .35f; drawRoundRect(c.primary, androidx.compose.ui.geometry.Offset((size.width + w) * run.value - w, 0f), androidx.compose.ui.geometry.Size(w, size.height), r) }
    }
}

private fun formatMb(bytes: Long): String {
    return AppLang.bytes(bytes, gbDecimals = 1)
}

/** Channel where every release APK is posted. */
private const val APK_CHANNEL_URL = "https://t.me/NEXUSnet_news"

/**
 * Emergency update (X of X.Y.Z went up). Telegram is often unreachable without the VPN, so the
 * dialog lets the user connect first and then opens the channel with the new APK by itself.
 * It can only be put off once the VPN is up (the user has a working way to the channel).
 */
@Composable
private fun EmergencyUpdateDialog(release: AppReleaseInfo, onConnect: () -> Unit, onLater: () -> Unit) {
    val ctx = LocalContext.current
    val status by net.nexus.app.vpn.VpnState.status.collectAsStateWithLifecycle()
    val connected = status == net.nexus.app.vpn.VpnStatus.CONNECTED
    val connecting = status == net.nexus.app.vpn.VpnStatus.CONNECTING
    var opened by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    fun openChannel() {
        runCatching {
            ctx.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(APK_CHANNEL_URL))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        opened = true
    }
    LaunchedEffect(connected) { if (connected && !opened) openChannel() }

    DialogFrame(
        onDismiss = { if (connected) onLater() }, dismissable = connected,
        icon = nxIcon(Icons.Filled.SystemUpdate, NexusIcons.Download), tint = NX.red,
        title = stringResource(R.string.update_emergency_title),
        subtitle = { Text("v${BuildConfig.VERSION_NAME} → v${release.versionName}", fontSize = 13.sp, color = NX.muted) },
        actions = {
            MainButton(
                stringResource(
                    when {
                        connected -> R.string.update_emergency_open
                        connecting -> R.string.update_emergency_connecting
                        else -> R.string.update_emergency_connect
                    }
                ),
                null, NX.accent, NX.onAccent, !connecting,
            ) { if (connected) openChannel() else onConnect() }
            if (connected) QuietButton(stringResource(R.string.update_emergency_later), onLater)
        },
    ) {
        Text(stringResource(R.string.update_emergency_text), fontSize = 14.sp, color = NX.text, lineHeight = 20.sp)
    }
}
