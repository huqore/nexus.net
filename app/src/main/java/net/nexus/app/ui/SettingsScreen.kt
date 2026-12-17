package net.nexus.app.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.FileDownload

import androidx.compose.material.icons.filled.FileUpload

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.drawBehind
import kotlin.math.PI
import androidx.compose.ui.graphics.luminance
import kotlin.math.sin
import kotlin.math.cos
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.nexus.app.BuildConfig
import net.nexus.app.MainViewModel
import net.nexus.app.R
import net.nexus.app.auth.SubscriptionNotifier
import net.nexus.app.core.XrayCore
import net.nexus.app.data.AppFont
import net.nexus.app.data.AppIcon
import net.nexus.app.data.AppTheme
import net.nexus.app.data.HapticIntensity
import net.nexus.app.data.Settings
import net.nexus.app.data.SplitMode
import net.nexus.app.update.UpdateConfig
import net.nexus.app.update.UpdateState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SettingsSubscreen {
    MAIN,
    CONNECTION,
    APPEARANCE,
    APP_PICKER,
    ACCOUNT,
    MEMES,
    CATS,
    CREDITS
}

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    initialSubscreen: SettingsSubscreen = SettingsSubscreen.MAIN,
    /** Changes each time the settings tab icon is tapped while settings is open. */
    homeSignal: Int = 0,
) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var subscreen by rememberSaveable { mutableStateOf(initialSubscreen) }
    var seenHome by rememberSaveable { mutableStateOf(homeSignal) }
    LaunchedEffect(homeSignal) {
        if (homeSignal != seenHome) {
            seenHome = homeSignal
            subscreen = SettingsSubscreen.MAIN
        }
    }

    // Hoisted scroll states to preserve exact scroll position across navigation
    val mainListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val connectionListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val appearanceListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    BackHandler(enabled = subscreen != SettingsSubscreen.MAIN) {
        subscreen = when (subscreen) {
            SettingsSubscreen.APP_PICKER -> SettingsSubscreen.CONNECTION
            SettingsSubscreen.CATS -> SettingsSubscreen.MEMES
            else -> SettingsSubscreen.MAIN
        }
    }

    AnimatedContent(
        targetState = subscreen,
        transitionSpec = {
            val isBack = (targetState == SettingsSubscreen.MAIN) ||
                (initialState == SettingsSubscreen.CATS && targetState == SettingsSubscreen.MEMES) ||
                (initialState == SettingsSubscreen.APP_PICKER && targetState == SettingsSubscreen.CONNECTION)

            if (isBack) {
                (slideInHorizontally(
                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                    initialOffsetX = { width -> -(width * 0.25f).toInt() }
                ) + fadeIn(
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                )).togetherWith(
                    slideOutHorizontally(
                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                        targetOffsetX = { width -> width }
                    ) + fadeOut(
                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                    )
                ).using(SizeTransform(clip = false))
            } else {
                (slideInHorizontally(
                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                    initialOffsetX = { width -> width }
                ) + fadeIn(
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                )).togetherWith(
                    slideOutHorizontally(
                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                        targetOffsetX = { width -> -(width * 0.25f).toInt() }
                    ) + fadeOut(
                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                    )
                ).using(SizeTransform(clip = false))
            }
        },
        label = "settingsSubscreens",
        modifier = Modifier.fillMaxSize()
    ) { currentSubscreen ->
        when (currentSubscreen) {
            SettingsSubscreen.APP_PICKER -> {
                AppPicker(
                    selected = s.splitApps,
                    onToggle = vm::toggleSplitApp,
                    onBack = { subscreen = SettingsSubscreen.CONNECTION }
                )
            }
            SettingsSubscreen.CONNECTION -> {
                ConnectionSettingsScreen(
                    settings = s,
                    vm = vm,
                    listState = connectionListState,
                    onPickApps = { subscreen = SettingsSubscreen.APP_PICKER },
                    onBack = { subscreen = SettingsSubscreen.MAIN }
                )
            }
            SettingsSubscreen.APPEARANCE -> {
                AppearanceSettingsScreen(
                    settings = s,
                    vm = vm,
                    listState = appearanceListState,
                    onBack = { subscreen = SettingsSubscreen.MAIN }
                )
            }
            SettingsSubscreen.MAIN -> {
                MainSettingsList(
                    vm = vm,
                    settings = s,
                    listState = mainListState,
                    onOpenConnection = { subscreen = SettingsSubscreen.CONNECTION },
                    onOpenAppearance = { subscreen = SettingsSubscreen.APPEARANCE },
                    onOpenAccount = { subscreen = SettingsSubscreen.ACCOUNT },
                    onOpenMemes = { subscreen = SettingsSubscreen.MEMES },
                    onOpenCredits = { subscreen = SettingsSubscreen.CREDITS },
                )
            }
            SettingsSubscreen.ACCOUNT -> {
                AccountSettingsScreen(vm = vm, onBack = { subscreen = SettingsSubscreen.MAIN })
            }
            SettingsSubscreen.MEMES -> {
                MemesScreen(vm = vm, onOpenCats = { subscreen = SettingsSubscreen.CATS },
                    onBack = { subscreen = SettingsSubscreen.MAIN })
            }
            SettingsSubscreen.CATS -> {
                CatShopScreen(vm) { subscreen = SettingsSubscreen.MEMES }
            }
            SettingsSubscreen.CREDITS -> {
                CreditsScreen(onBack = { subscreen = SettingsSubscreen.MAIN })
            }
        }
    }
}

@Composable
private fun MainSettingsList(
    vm: MainViewModel,
    settings: Settings,
    listState: LazyListState,
    onOpenConnection: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenAccount: () -> Unit = {},
    onOpenMemes: () -> Unit = {},
    onOpenCredits: () -> Unit = {},
) {
    var showScreamer by remember { mutableStateOf(false) }
    var screamerTapCount by remember { mutableIntStateOf(0) }
    var lastScreamerTapTime by remember { mutableLongStateOf(0L) }
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    val tgUser by vm.telegramUser.collectAsStateWithLifecycle()
    val currentLang = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
    val coreVersion = remember { XrayCore.version() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val ctx = LocalContext.current
    val openUrl: (String) -> Unit = { link ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            ctx.startActivity(intent)
        }
    }

    // Pinned title (like Servers): the cards slide under it and fade softly
    val fadeOn by remember { androidx.compose.runtime.derivedStateOf { listState.canScrollBackward } }
    val fade by androidx.compose.animation.core.animateFloatAsState(if (fadeOn) 1f else 0f, tween(220), label = "settingsFade")
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
    Text(
        slopify(stringResource(R.string.settings_title), "⚙️"), fontSize = 34.sp, fontWeight = FontWeight.Bold,
        style = slopHeadline(),
        // Liquid Glass: an iOS large title, leading-aligned
        textAlign = if (NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)
            .then(if (NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS) Modifier.padding(horizontal = 20.dp) else Modifier),
    )
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().topFade(fade),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {

        // 1) Аккаунт: компактная карточка, подробности — на отдельном экране
        item {
            AccountSection(vm, detailed = false, onOpen = onOpenAccount, onLogout = { showLogoutConfirm = true })
        }

        // 2) Разделы настроек: одна группа строк (как ссылки), без заголовка-дубля над каждой
        item {
            val splitSubtitle = when (settings.splitMode) {
                SplitMode.OFF -> stringResource(R.string.split_all_apps)
                SplitMode.BYPASS -> stringResource(R.string.split_bypass_selected) + ": ${settings.splitApps.size}"
                SplitMode.ONLY -> stringResource(R.string.split_only_selected) + ": ${settings.splitApps.size}"
            }
            val connSubtitle = listOfNotNull(
                splitSubtitle,
                if (settings.killSwitch) "Kill Switch" else null,
                if (settings.bypassRussianApps) stringResource(R.string.settings_ru_short) else null,
            ).joinToString(" • ")
            Section(null, segmented = true) {
                Column(verticalArrangement = Arrangement.spacedBy(nxListGap(8.dp))) {
                    LinkRow(
                        icon = Icons.Filled.Dns,
                        title = stringResource(R.string.settings_section_conn),
                        subtitle = connSubtitle,
                        onClick = onOpenConnection
                    )
                    LinkRow(
                        icon = Icons.Filled.Palette,
                        title = stringResource(R.string.settings_section_appearance),
                        subtitle = "${stringResource(settings.designStyle.titleRes)} • ${settings.appTheme.title}",
                        onClick = onOpenAppearance
                    )
                    LinkRow(
                        icon = Icons.Filled.Casino,
                        title = stringResource(R.string.memes_title),
                        subtitle = stringResource(R.string.memes_subtitle),
                        onClick = onOpenMemes
                    )
                    LinkRow(
                        icon = Icons.Filled.Favorite,
                        title = AppLang.t("Благодарности", "Credits"),
                        subtitle = AppLang.t("Кто делал NEXUS.net", "Who made NEXUS.net"),
                        onClick = onOpenCredits
                    )
                }
            }
        }

        // 4) ССЫЛКИ
        item {
            Section(stringResource(R.string.links_title), segmented = true) {
                Column(verticalArrangement = Arrangement.spacedBy(nxListGap(8.dp))) {
                    LinkRow(
                        icon = Icons.AutoMirrored.Filled.Send,
                        title = stringResource(R.string.link_bot),
                        subtitle = "t.me/NEXUSnet_robot",
                        onClick = { openUrl("https://t.me/NEXUSnet_robot") }
                    )
                    LinkRow(
                        icon = Icons.Filled.Language,
                        title = stringResource(R.string.link_site),
                        subtitle = net.nexus.app.data.ApiHosts.primary(),
                        onClick = { openUrl(net.nexus.app.data.ApiHosts.siteUrl()) }
                    )
                    LinkRow(
                        icon = Icons.AutoMirrored.Outlined.HelpOutline,
                        title = stringResource(R.string.link_support),
                        subtitle = "@NEXUS_net_support",
                        onClick = { openUrl("https://t.me/NEXUS_net_support") }
                    )
                    LinkRow(
                        icon = Icons.Filled.Campaign,
                        title = stringResource(R.string.link_channel),
                        subtitle = "@NEXUSnet_news",
                        onClick = { openUrl("https://t.me/NEXUSnet_news") }
                    )
                }
            }
        }

        // 5) О ПРИЛОЖЕНИИ + ОБНОВЛЕНИЯ (одна карточка: версия рядом с кнопкой проверки)
        item {
            val updateState by vm.updateState.collectAsStateWithLifecycle()
            Section(stringResource(R.string.settings_section_about), segmented = true) {
                val m3 = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
                val tonal = ButtonDefaults.buttonColors(
                    containerColor = if (m3) NX.md3.secondaryContainer else NX.chip,
                    contentColor = if (m3) NX.md3.onSecondaryContainer else NX.text,
                )
                Column(verticalArrangement = Arrangement.spacedBy(nxListGap(8.dp))) {
                    Row(
                        modifier = Modifier.fillMaxWidth().nxSegment(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(stringResource(R.string.about_version), color = NX.muted2, fontSize = 13.sp, maxLines = 1)
                            Text("v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.SemiBold, color = NX.text, fontSize = 16.sp, maxLines = 1)
                            when (val st = updateState) {
                                is UpdateState.UpToDate -> Text(stringResource(R.string.update_latest_short), fontSize = 12.sp, color = NX.green, maxLines = 1)
                                is UpdateState.Error -> Text(stringResource(R.string.update_check_failed, st.message), fontSize = 12.sp, color = NX.red, maxLines = 2, lineHeight = 15.sp)
                                else -> {}
                            }
                        }
                        val available = updateState is UpdateState.Available
                        Button(
                            onClick = { if (available) vm.showUpdateDialog() else vm.checkForUpdates(manual = true) },
                            enabled = updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading,
                            shape = nxButtonShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            colors = if (available) ButtonDefaults.buttonColors(containerColor = NX.accent, contentColor = NX.onAccent) else tonal,
                        ) {
                            when (val st = updateState) {
                                is UpdateState.Checking -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NX.text)
                                is UpdateState.Available -> Text("v${st.release.versionName}", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                else -> {
                                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.update_check_short), maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().nxSegment(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.about_core), color = NX.text, fontSize = 15.sp, maxLines = 1)
                        val cleanCore = if (coreVersion.contains("Xray-core")) {
                            "Xray-core " + coreVersion.substringAfter("Xray-core").trim().removePrefix("v").let { "v$it" }
                        } else {
                            coreVersion
                        }
                        Text(cleanCore, color = NX.muted2, fontSize = 13.sp, maxLines = 1)
                    }
                    SwitchRow(
                        title = stringResource(R.string.settings_auto_check),
                        subtitle = null,
                        checked = settings.autoCheckUpdates,
                        onChange = { vm.setAutoCheckUpdates(it) },
                    )
                    var bugOpen by remember { mutableStateOf(false) }
                    val bugUser by vm.telegramUser.collectAsStateWithLifecycle()
                    LinkRow(
                        icon = Icons.Filled.BugReport,
                        title = stringResource(R.string.bug_report_row),
                        subtitle = stringResource(R.string.bug_report_row_sub),
                        onClick = { bugOpen = true }
                    )
                    if (bugOpen) BugReportDialog(user = bugUser, afterCrash = false, onDismiss = { bugOpen = false })

                    // Move settings between phones: theme, connection, split tunnelling, launch options
                    val ioCtx = LocalContext.current
                    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
                    ) { uri ->
                        if (uri != null) {
                            val ok = runCatching {
                                ioCtx.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportSettingsJson().toByteArray(Charsets.UTF_8)) } != null
                            }.getOrDefault(false)
                            Toast.makeText(ioCtx, ioCtx.getString(if (ok) R.string.settings_export_done else R.string.settings_export_failed), Toast.LENGTH_SHORT).show()
                        }
                    }
                    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                    ) { uri ->
                        if (uri != null) {
                            val text = runCatching {
                                ioCtx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                            }.getOrNull()
                            val lang = text?.let { vm.importSettingsJson(it) }
                            if (lang == null) {
                                Toast.makeText(ioCtx, ioCtx.getString(R.string.settings_import_failed), Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(ioCtx, ioCtx.getString(R.string.settings_import_done), Toast.LENGTH_SHORT).show()
                                val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                                if (lang.isNotBlank() && lang != current) {
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
                                    (ioCtx as? android.app.Activity)?.recreate()
                                }
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().nxSegment(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.settings_transfer_hint), color = NX.muted, fontSize = 13.sp, lineHeight = 17.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { exportLauncher.launch("nexus-settings.json") },
                                modifier = Modifier.weight(1f),
                                shape = nxButtonShape(14.dp),
                                colors = tonal,
                            ) {
                                Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_export), maxLines = 1, softWrap = false)
                            }
                            Button(
                                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                                modifier = Modifier.weight(1f),
                                shape = nxButtonShape(14.dp),
                                colors = tonal,
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_import), maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        // 6) АВТОР: @HUQORE
        item {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.about_author),
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startTime = System.currentTimeMillis()
                            var longPressed = false
                            val holdJob = coroutineScope.launch {
                                delay(3000L)
                                longPressed = true
                                screamerTapCount = 0
                                HapticManager.trigger(context, HapticIntensity.STRONG, HapticType.CLICK)
                                vm.setAppTheme(AppTheme.SECRET_RGB)
                                Toast.makeText(context, "Secret RGB theme activated", Toast.LENGTH_SHORT).show()
                            }
                            val up = waitForUpOrCancellation()
                            holdJob.cancel()
                            if (up != null && !longPressed) {
                                val duration = System.currentTimeMillis() - startTime
                                if (duration < 550L) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastScreamerTapTime < 850L) {
                                        screamerTapCount++
                                    } else {
                                        screamerTapCount = 1
                                    }
                                    lastScreamerTapTime = now

                                    if (screamerTapCount >= 3) {
                                        screamerTapCount = 0
                                        showScreamer = true
                                    } else {
                                        HapticManager.trigger(context, settings.hapticIntensity, HapticType.CLICK)
                                    }
                                } else {
                                    screamerTapCount = 0
                                }
                            }
                        }
                    },
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                color = NX.muted.copy(alpha = 0.40f),
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showScreamer) {
        ScreamerDialog(onDismiss = { showScreamer = false })
    }
    }


    if (showLogoutConfirm && tgUser != null) {
        LogoutConfirmationDialog(
            username = tgUser!!.formattedUsername,
            onConfirm = {
                showLogoutConfirm = false
                vm.logoutTelegram()
            },
            onDismiss = {
                showLogoutConfirm = false
            }
        )
    }
}

/**
 * Account and subscription. [detailed] = false: the compact card on the main settings list (who,
 * status, until when, logout + refresh), tapping it opens the account screen; true: everything.
 */
@Composable
private fun AccountSection(vm: MainViewModel, detailed: Boolean, onOpen: () -> Unit, onLogout: () -> Unit) {
    if (NX.style != net.nexus.app.data.DesignStyle.FLUENT) {
        AccountModern(vm, detailed, onOpen, onLogout)
        return
    }
    val tgUser by vm.telegramUser.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // tgUser is hoisted above
    val isSyncing by vm.isSyncingTelegram.collectAsStateWithLifecycle()
    val providersList by vm.providers.collectAsStateWithLifecycle()
    val nexusProvider = providersList.firstOrNull { !it.isLocal } ?: providersList.firstOrNull()

    Section(if (detailed) null else stringResource(R.string.settings_section_user)) {
        if (tgUser == null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.tg_auth_banner_subtitle),
                    fontSize = 13.sp,
                    color = NX.muted2,
                    lineHeight = 18.sp,
                )
                Button(
                    onClick = { vm.startTelegramAuth() },
                    colors = ButtonDefaults.buttonColors(containerColor = NX.accent),
                    shape = nxButtonShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.tg_auth_btn_login),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            val user = tgUser!!
            // Collapsed by default: who, status, until when, and the two actions.
            // Tapping the header unfolds the details (traffic, devices, statistics).
            val expanded = detailed
            val chevron by androidx.compose.animation.core.animateFloatAsState(
                if (expanded) 180f else 0f, spring(dampingRatio = 0.7f, stiffness = 420f), label = "acctChevron",
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !detailed) { onOpen() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = user.formattedUsername,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = NX.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (user.telegramId > 0) {
                            Text(
                                "ID: ${user.telegramId}",
                                fontSize = 12.sp,
                                color = NX.muted,
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (user.isSubscribed) NX.green.copy(alpha = 0.18f) else NX.red.copy(alpha = 0.18f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(if (user.isSubscribed) R.string.sub_status_active else R.string.sub_status_expired),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (user.isSubscribed) NX.green else NX.red,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (!detailed) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = NX.muted, modifier = Modifier.padding(start = 6.dp).size(22.dp))
                }

                val daysLeft: Long? = if (user.expireAt.isNotBlank()) {
                    SubscriptionNotifier.getDaysLeft(user.expireAt)
                } else if (nexusProvider != null && nexusProvider.expireAt > 0) {
                    java.lang.Math.ceil((nexusProvider.expireAt * 1000 - System.currentTimeMillis()) / 86_400_000.0).toLong()
                } else null

                val formattedDate: String? = runCatching {
                    if (user.expireAt.isNotBlank()) {
                        try {
                            val instant = java.time.Instant.parse(user.expireAt)
                            val zdt = instant.atZone(java.time.ZoneId.systemDefault())
                            java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy").format(zdt)
                        } catch (_: Exception) {
                            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                            val date = sdf.parse(user.expireAt)
                            SimpleDateFormat("dd.MM.yyyy", Locale.US).format(date!!)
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

                AnimatedVisibility(
                    visible = !expanded,
                    enter = fadeIn(tween(180, delayMillis = 80)) + expandVertically(spring(dampingRatio = 1f, stiffness = 420f), expandFrom = Alignment.Top),
                    exit = fadeOut(tween(90)) + shrinkVertically(spring(dampingRatio = 1f, stiffness = 520f), shrinkTowards = Alignment.Top),
                ) {
                    Text(daysText, fontSize = 13.sp, color = NX.muted2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                val usedBytes = if (user.usedTrafficBytes > 0) user.usedTrafficBytes else (nexusProvider?.used ?: 0L)
                val totalBytes = if (user.trafficLimitBytes > 0) user.trafficLimitBytes else (nexusProvider?.total ?: 0L)

                val trafficText = run {
                    val usedGb = usedBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                    val totalGb = totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                    @Suppress("UNUSED_VARIABLE") val unusedGb = usedGb + totalGb
                    val usedStr = AppLang.bytes(usedBytes, gbDecimals = 1)
                    if (totalBytes > 0) {
                        "$usedStr / " + AppLang.bytes(totalBytes, gbDecimals = 1)
                    } else {
                        "$usedStr / ∞"
                    }
                }

                val activeDevs = maxOf(1, user.activeDevicesCount)
                val devicesText = "$activeDevs/${user.devicesCount}"
                // Unfold: height springs open without bounce, the content fades in a beat later so
                // it never shows half-clipped; folding is quicker than unfolding.
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(spring(dampingRatio = 0.92f, stiffness = 340f), expandFrom = Alignment.Top) +
                        fadeIn(tween(240, delayMillis = 70)) +
                        androidx.compose.animation.slideInVertically(spring(dampingRatio = 0.9f, stiffness = 340f)) { -it / 10 },
                    exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = 520f), shrinkTowards = Alignment.Top) +
                        fadeOut(tween(110)),
                ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NX.chip)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_sub_label),
                            fontSize = 13.sp,
                            color = NX.muted2,
                            maxLines = 1,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                        Text(
                            text = daysText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NX.text,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_traffic_label),
                            fontSize = 13.sp,
                            color = NX.muted2,
                            maxLines = 1,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                        Text(
                            text = trafficText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NX.text,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_devices_label),
                            fontSize = 13.sp,
                            color = NX.muted2,
                            maxLines = 1,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                        Text(
                            text = devicesText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NX.text,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }


                val todayTrafficBytes = remember { net.nexus.app.data.TrafficStatsManager.getTodayBytes(context) }
                val weekTrafficBytes = remember { net.nexus.app.data.TrafficStatsManager.getWeekBytes(context) }
                val monthTrafficBytes = remember { net.nexus.app.data.TrafficStatsManager.getMonthBytes(context) }
                val isOneMonthPlus = daysLeft == null || daysLeft > 30 || user.cleanUsername.equals("huqore", ignoreCase = true)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NX.chip)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.traffic_stats_title),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = NX.text
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.traffic_stats_today),
                            fontSize = 13.sp,
                            color = NX.muted2
                        )
                        Text(
                            text = net.nexus.app.data.TrafficStatsManager.formatTraffic(todayTrafficBytes),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NX.text
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.traffic_stats_week),
                            fontSize = 13.sp,
                            color = NX.muted2
                        )
                        Text(
                            text = net.nexus.app.data.TrafficStatsManager.formatTraffic(weekTrafficBytes),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NX.text
                        )
                    }
                    if (isOneMonthPlus) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.traffic_stats_month),
                                fontSize = 13.sp,
                                color = NX.muted2
                            )
                            Text(
                                text = net.nexus.app.data.TrafficStatsManager.formatTraffic(monthTrafficBytes),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NX.text
                            )
                        }
                    }
                }

                }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val syncCooldown by vm.syncCooldownSeconds.collectAsStateWithLifecycle()
                    TextButton(
                        onClick = { onLogout() },
                        modifier = Modifier.weight(1f),
                        shape = nxButtonShape(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.acct_logout_short),
                            color = NX.red, fontSize = 13.sp, maxLines = 1, softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = { vm.syncTelegramSubscription() },
                        colors = ButtonDefaults.buttonColors(containerColor = NX.accent),
                        shape = nxButtonShape(14.dp),
                        modifier = Modifier.weight(1.3f),
                        enabled = !isSyncing && syncCooldown == 0
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NX.onAccent, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (syncCooldown > 0) {
                                stringResource(R.string.tg_auth_btn_sync_cooldown, syncCooldown)
                            } else {
                                stringResource(R.string.acct_refresh_short)
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

}

@Composable
private fun AccountSettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    val tgUser by vm.telegramUser.collectAsStateWithLifecycle()
    val accountList = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(
        state = accountList,
        modifier = Modifier.fillMaxSize().statusBarsPadding().topFade(rememberTopFade(accountList)),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubscreenHeader(title = stringResource(R.string.settings_section_user), onBack = onBack) }
        item { AccountSection(vm, detailed = true, onOpen = {}, onLogout = { showLogoutConfirm = true }) }
    }
    if (showLogoutConfirm && tgUser != null) {
        LogoutConfirmationDialog(
            username = tgUser!!.formattedUsername,
            onConfirm = { showLogoutConfirm = false; vm.logoutTelegram(); onBack() },
            onDismiss = { showLogoutConfirm = false },
        )
    }
}

@Composable
private fun ScreamerDialog(onDismiss: () -> Unit) {
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapTime by remember { mutableLongStateOf(0L) }
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current

    val entryScale = remember { Animatable(0.02f) }
    val flashAlpha = remember { Animatable(0.9f) }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        HapticManager.trigger(ctx, HapticIntensity.STRONG, HapticType.ERROR)
        launch {
            entryScale.animateTo(
                targetValue = 1.35f,
                animationSpec = tween(durationMillis = 75, easing = LinearEasing)
            )
            entryScale.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 65, easing = FastOutSlowInEasing)
            )
        }
        launch {
            flashAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = LinearEasing)
            )
        }
        launch {
            val shakeSteps = listOf(35f, -30f, 22f, -16f, 10f, -5f, 0f)
            for (step in shakeSteps) {
                shakeOffset.animateTo(step, animationSpec = tween(35, easing = LinearEasing))
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "screamerStretch")
    val stretchX by infiniteTransition.animateFloat(
        initialValue = 0.38f,
        targetValue = 1.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(170, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stretchX"
    )
    val stretchY by infiniteTransition.animateFloat(
        initialValue = 1.85f,
        targetValue = 0.38f,
        animationSpec = infiniteRepeatable(
            animation = tween(170, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stretchY"
    )

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.98f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    val now = System.currentTimeMillis()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (now - lastTapTime < 800L) {
                        tapCount++
                    } else {
                        tapCount = 1
                    }
                    lastTapTime = now

                    if (tapCount >= 3) {
                        onDismiss()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.img_cat_surprise),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = entryScale.value * stretchX
                        scaleY = entryScale.value * stretchY
                        translationX = shakeOffset.value
                    }
            )

            if (flashAlpha.value > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFFF0033).copy(alpha = flashAlpha.value))
                )
            }
        }
    }
}

/**
 * Внутренний экран: Настройки подключения
 */
@Composable
private fun ConnectionSettingsScreen(
    settings: Settings,
    vm: MainViewModel,
    listState: LazyListState,
    onPickApps: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .topFade(rememberTopFade(listState)), // cards dissolve under the status bar, no hard cut
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SubscreenHeader(title = stringResource(R.string.settings_section_conn), onBack = onBack)
        }

        // Раздельное туннелирование
        item {
            Section(stringResource(R.string.settings_split), segmented = true) {
                Column(verticalArrangement = Arrangement.spacedBy(nxListGap(6.dp))) {
                    GlassRadioGroup(nxListGap(6.dp)) {
                        RadioRow(settings.splitMode == SplitMode.OFF, stringResource(R.string.split_all_apps)) {
                            vm.setSplitMode(SplitMode.OFF)
                        }
                        RadioRow(settings.splitMode == SplitMode.BYPASS, stringResource(R.string.split_bypass_selected)) {
                            vm.setSplitMode(SplitMode.BYPASS)
                        }
                        RadioRow(settings.splitMode == SplitMode.ONLY, stringResource(R.string.split_only_selected)) {
                            vm.setSplitMode(SplitMode.ONLY)
                        }
                    }
                    if (settings.splitMode != SplitMode.OFF) {
                        LinkRow(
                            icon = Icons.Filled.Apps,
                            title = stringResource(R.string.split_pick_apps),
                            subtitle = stringResource(R.string.split_selected_count, settings.splitApps.size),
                            onClick = onPickApps,
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.split_note),
                fontSize = 12.sp,
                color = NX.muted,
                lineHeight = 16.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }

        // Параметры соединения
        item {
            val ruCtx = LocalContext.current
            val ruFound = remember { net.nexus.app.data.RussianApps.installed(ruCtx.packageManager, ruCtx.packageName).size }
            Section(stringResource(R.string.settings_conn_params), segmented = true) {
                Column(verticalArrangement = Arrangement.spacedBy(nxListGap(8.dp))) {
                    SwitchRow(
                        stringResource(R.string.settings_auto_connect_boot),
                        stringResource(R.string.settings_auto_connect_boot_desc),
                        settings.autoConnectOnBoot,
                    ) { vm.setAutoConnectOnBoot(it) }
                    SwitchRow("Kill Switch", stringResource(R.string.kill_switch_desc_short), settings.killSwitch) { vm.setKillSwitch(it) }
                    // Russian apps direct: banks, Gosuslugi, Yandex, VK, marketplaces... go around the VPN
                    SwitchRow(
                        stringResource(R.string.settings_ru_apps),
                        stringResource(R.string.settings_ru_apps_desc, ruFound),
                        settings.bypassRussianApps,
                    ) { vm.setBypassRussianApps(it) }
                    SwitchRow(
                        stringResource(R.string.settings_adblock),
                        stringResource(R.string.settings_adblock_desc),
                        settings.blockAds,
                    ) { vm.setBlockAds(it) }
                }
            }
        }
    }
}

/**
 * Внутренний экран: Язык, внешний вид и отклик
 */
@Composable
private fun AppearanceSettingsScreen(
    settings: Settings,
    vm: MainViewModel,
    listState: LazyListState,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val currentLang = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
    var showCustomEditor by remember { mutableStateOf(false) }
    val sandboxOpen = rememberSaveable { androidx.compose.runtime.mutableIntStateOf(-1) }
    if (showCustomEditor) {
        CustomThemeEditor(
            initialAccent = settings.customAccent,
            initialBg = settings.customBg,
            initialParticles = settings.customParticles,
            initialParticleColor = settings.customParticleColor,
            onDismiss = { showCustomEditor = false },
            onApply = { accent, bg, particles, particleColor ->
                HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                ThemeTransition.change { vm.setCustomTheme(accent, bg, particles, particleColor) }
                showCustomEditor = false
            },
        )
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .topFade(rememberTopFade(listState)), // cards dissolve under the status bar, no hard cut
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SubscreenHeader(title = stringResource(R.string.settings_section_appearance), onBack = onBack)
        }

        // 0: Песочница внешнего вида: живое превью главного экрана, части нажимаются
        item {
            Section(stringResource(R.string.appearance_style_title)) {
                AppearanceSandbox(settings, vm, openIndex = sandboxOpen)
            }
        }

        // 3: Цветовая схема: фон-переключатели сегментами (M3) / стеклянными капсулами, затем сетка
        item {
            Section(title = stringResource(R.string.appearance_theme_title), segmented = true) {
                Column(verticalArrangement = Arrangement.spacedBy(nxListGap(8.dp))) {
                    // Background modes for any colour scheme (AMOLED replaced the old "amoled black" theme).
                    SwitchRow(
                        title = stringResource(R.string.appearance_amoled_toggle),
                        subtitle = stringResource(R.string.appearance_amoled_sub),
                        checked = settings.amoledMode,
                        restyles = true,
                        onTap = { HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TOGGLE) },
                    ) { ThemeTransition.change { vm.setAmoledMode(it) } }
                    SwitchRow(
                        title = stringResource(R.string.appearance_light_toggle),
                        subtitle = stringResource(R.string.appearance_light_sub),
                        checked = settings.lightMode,
                        restyles = true,
                        onTap = { HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.TOGGLE) },
                    ) { ThemeTransition.change { vm.setLightMode(it) } }
                    val themes = remember { AppTheme.entries.filter { it != AppTheme.SECRET_RGB && it != AppTheme.AMOLED_BLACK && it != AppTheme.CUSTOM } }
                    val rows = remember(themes) { themes.chunked(3) }
                    Column(
                        Modifier.fillMaxWidth().themeGridContainer(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rows.forEach { rowThemes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowThemes.forEach { theme ->
                                    ThemeCube(
                                        modifier = Modifier.weight(1f),
                                        theme = theme,
                                        // the wallpaper tile shows the wallpaper's real colours, not a stock sample
                                        palette = if (theme == net.nexus.app.data.AppTheme.HOME_SCREEN) rememberDynamicPalette(ctx) else theme.palette(),
                                        selected = settings.appTheme == theme,
                                        onClick = {
                                            HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                                            ThemeTransition.change { vm.setAppTheme(theme) }
                                        }
                                    )
                                }
                                repeat(3 - rowThemes.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        // Custom theme: M3 living cookie, glass grey capsule, Fluent plain button
                        CustomThemeCookie(
                            selected = settings.appTheme == AppTheme.CUSTOM,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp),
                        ) {
                            HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                            showCustomEditor = true
                        }
                    }
                }
            }
        }

        // Language is chosen during onboarding (first screen), so it is not repeated here.

        // Font is fixed to the brand font (Russo One): no picker.

        // 2: Вибрация
        item {
            Section(stringResource(R.string.settings_haptics_label), segmented = true) {
                GlassRadioGroup(nxListGap(6.dp)) {
                    RadioRow(settings.hapticIntensity == HapticIntensity.OFF, stringResource(R.string.haptic_off)) {
                        vm.setHapticIntensity(HapticIntensity.OFF)
                    }
                    RadioRow(settings.hapticIntensity == HapticIntensity.LIGHT, stringResource(R.string.haptic_light)) {
                        HapticManager.trigger(ctx, HapticIntensity.LIGHT, HapticType.CLICK)
                        vm.setHapticIntensity(HapticIntensity.LIGHT)
                    }
                    RadioRow(settings.hapticIntensity == HapticIntensity.MEDIUM, stringResource(R.string.haptic_medium)) {
                        HapticManager.trigger(ctx, HapticIntensity.MEDIUM, HapticType.CLICK)
                        vm.setHapticIntensity(HapticIntensity.MEDIUM)
                    }
                    RadioRow(settings.hapticIntensity == HapticIntensity.STRONG, stringResource(R.string.haptic_strong)) {
                        HapticManager.trigger(ctx, HapticIntensity.STRONG, HapticType.CLICK)
                        vm.setHapticIntensity(HapticIntensity.STRONG)
                    }
                }
            }
        }

        // 4: Иконка приложения: компактная сетка по 3 в ряд
        item {
            Section(stringResource(R.string.appearance_icon_title)) {
                val pick: (AppIcon) -> Unit = { icon ->
                    HapticManager.trigger(ctx, settings.hapticIntensity, HapticType.CLICK)
                    vm.setAppIcon(icon)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // by colour, dark to light: black backgrounds, tinted ones, light ones
                    listOf(
                        AppIcon.DEFAULT, AppIcon.NEXUS_DARK, AppIcon.DARK_SAYKO,
                        AppIcon.VIOLET_NEXUS, AppIcon.MD3, AppIcon.GREY_NEXUS,
                        AppIcon.NEXUS_WHITE, AppIcon.WHITE_SAYKO, AppIcon.MARGY_N,
                    ).chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            row.forEach { icon ->
                                IconTile(icon, selected = settings.appIcon == icon, modifier = Modifier.fillMaxWidth(if (row.size == 1) 0.32f else 1f).then(if (row.size == 1) Modifier else Modifier.weight(1f))) { pick(icon) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One launcher icon in the picker grid: the real icon picture, its name, a ring when chosen. */
@Composable
private fun IconTile(icon: AppIcon, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ring by androidx.compose.animation.animateColorAsState(if (selected) NX.accent else Color.Transparent, label = "iconRing")
    val m3 = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
    // M3: the chosen icon's squircle morphs rounder; others keep the launcher shape
    val corner by androidx.compose.animation.core.animateDpAsState(
        if (selected && m3) 28.dp else 18.dp, spring(dampingRatio = 0.55f, stiffness = 500f), label = "iconCorner",
    )
    val scale by androidx.compose.animation.core.animateFloatAsState(
        1f, spring(dampingRatio = 0.6f, stiffness = 420f), label = "iconScale",
    )
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .border(2.5.dp, ring, RoundedCornerShape(corner + 4.dp))
                .padding(4.dp)
                .clip(RoundedCornerShape(corner)),
        ) {
            Image(
                painter = painterResource(AppIconManager.avatarRes(icon)),
                contentDescription = icon.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            icon.title, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) NX.accentLight else NX.text,
        )
    }
}

@Composable
internal fun SubscreenHeader(title: String, onBack: () -> Unit) {
    if (NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS) {
        // iOS 26: a round back button, then the large bold title
        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Ios.fill).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.back),
                    tint = Ios.label, modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = slopify(title, "✨"), fontSize = 32.sp, fontWeight = FontWeight.Bold,
                color = Ios.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(NX.iconBtn)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = NX.text
            )
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = slopify(title, "✨"),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = slopInk(NX.text),
            style = slopHeadline(),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ---------------------------------------------------------------- helpers & subcomponents

@Composable
internal fun Section(
    title: String?,
    headerAction: (@Composable () -> Unit)? = null,
    segmented: Boolean = false,
    content: @Composable () -> Unit
) {
    val m3 = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
    if (m3) {
        // Material 3 Expressive section: group header above the container.
        Column(Modifier.fillMaxWidth()) {
            if (title != null) Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.1.sp,
                    color = NX.md3.primary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                headerAction?.invoke()
            }
            if (segmented) {
                // Segmented list (M3 Expressive): 2dp-spaced segments, 4dp inner / 20dp outer corners.
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))) {
                    CompositionLocalProvider(LocalSegmentedList provides true) { content() }
                }
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(NX.md3.surfaceContainer)
                        .border(1.dp, NX.md3.outlineVariant, RoundedCornerShape(24.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) { content() }
            }
        }
        return
    }
    val glass = NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS
    if (glass) {
        // Liquid Glass = iOS inset grouped list: a grey sentence-case header, then one solid card;
        // segmented rows share it with hairlines between them (no glass in the content layer).
        Column(Modifier.fillMaxWidth()) {
            if (title != null) Row(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    color = Ios.secondary, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                headerAction?.invoke()
            }
            if (segmented) {
                IosGroup { content() }
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Ios.groupRadius))
                        .background(Ios.cell)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { content() }
            }
        }
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (glass) Modifier.liquidJelly(0.25f) else Modifier)
            .clip(nxCardShape(22.dp))
            .background(NX.card)
            .nxBorder(nxCardShape(22.dp))
            .padding(if (glass) 16.dp else 18.dp),
        verticalArrangement = Arrangement.spacedBy(if (glass) 10.dp else 14.dp),
    ) {
        if (title != null) Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                // list sub-header: titleSmall in the accent, like the M3 group headers
                fontSize = if (glass) 14.sp else 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (glass) NX.accentLight else NX.text,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            headerAction?.invoke()
        }
        content()
    }
}

@Composable
private fun RadioRow(selected: Boolean, label: String, onClick: () -> Unit) {
    if (NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS) {
        // iOS selection list: plain row, accent checkmark on the right
        val src = remember { MutableInteractionSource() }
        val check by animateFloatAsState(if (selected) 1f else 0f, tween(160), label = "iosCheck")
        Row(
            Modifier
                .fillMaxWidth()
                .iosSeparator()
                .iosPressHighlight(src)
                .clickable(interactionSource = src, indication = null, onClick = onClick)
                .heightIn(min = 50.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label, fontSize = 16.sp, color = Ios.label, maxLines = 1, softWrap = false,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Filled.Check, null, tint = NX.accent,
                modifier = Modifier.size(20.dp).graphicsLayer { alpha = check; scaleX = 0.7f + 0.3f * check; scaleY = 0.7f + 0.3f * check },
            )
        }
        return
    }
    val pill = LocalGlassPill.current
    val segmentedM3 = LocalSegmentedList.current && NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (isPressed) 0.98f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "radioRowPress"
    )

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(
                if (segmentedM3) Modifier.m3Segment(selected, interactionSource)
                else if (NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS) Modifier
                    // glass: the options share one drop (the section); the lit pill is drawn by
                    // GlassRadioGroup and flows between options; alone, the row draws its own
                    .liquidJelly(0.6f)
                    .glassPillTarget(pill, selected)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(if (selected && pill == null) Glass.fill(NX.isLightTheme, 3) else Color.Transparent)
                    .then(if (selected && pill == null) Modifier.nxBorder(RoundedCornerShape(percent = 50), 0.8.dp) else Modifier)
                else Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) NX.chip else Color.Transparent)
                    .then(if (NX.style == net.nexus.app.data.DesignStyle.FLUENT) Modifier.fluentSelectionBar(selected) else Modifier)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = if (NX.style == net.nexus.app.data.DesignStyle.MATERIAL3) androidx.compose.material3.ripple() else null,
                onClick = onClick,
            )
            .heightIn(min = if (segmentedM3) 56.dp else 0.dp)
            .padding(horizontal = if (segmentedM3) 16.dp else 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = androidx.compose.material3.RadioButtonDefaults.colors(
                selectedColor = if (segmentedM3) NX.md3.onPrimaryContainer else NX.accent,
                unselectedColor = if (segmentedM3) NX.md3.onSurfaceVariant else NX.muted,
            )
        )
        Spacer(Modifier.width(if (segmentedM3) 16.dp else 8.dp))
        Text(
            text = label,
            fontSize = if (segmentedM3) 15.sp else 14.sp,
            fontWeight = if (segmentedM3 && selected) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                segmentedM3 && selected -> NX.md3.onPrimaryContainer
                segmentedM3 -> NX.md3.onSurface
                selected -> NX.text
                else -> NX.muted2
            },
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * One row of a settings group: an M3 Expressive segment (tonal, 4dp inner corners) in a segmented
 * Material section, a soft glass pill in Liquid Glass, plain in Fluent.
 */
@Composable
internal fun Modifier.nxSegment(): Modifier = when {
    NX.style == net.nexus.app.data.DesignStyle.MATERIAL3 && LocalSegmentedList.current ->
        this.m3Segment().padding(horizontal = 16.dp, vertical = 14.dp)
    NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS -> this
        .iosSeparator()
        .padding(horizontal = 16.dp, vertical = 12.dp)
    else -> this
}

/** Title, supporting text and a switch; the whole row toggles. */
@Composable
internal fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    /**
     * For toggles that restyle the whole app (AMOLED, light): the theme changes at once, but the
     * reveal starts at this switch and keeps it live, so its thumb slides in step with the change
     * (before, the snapshot froze the switch wherever the finger wasn't, so it looked jerky).
     */
    restyles: Boolean = false,
    /** Runs right on the tap (haptics), even when [restyles] delays [onChange]. */
    onTap: () -> Unit = {},
    onChange: (Boolean) -> Unit,
) {
    val m3 = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
    val seg = m3 && LocalSegmentedList.current
    val src = remember { MutableInteractionSource() }
    // the switch's own layout: the theme reveal grows from it and keeps it live (see ThemeTransition)
    val switchAt = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val toggle: (Boolean) -> Unit = { v ->
        onTap()
        if (restyles) ThemeTransition.anchorNextAt(switchAt[0])
        onChange(v)
    }
    if (NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS) {
        // iOS settings row: title + grey footnote, the iOS switch on the right
        Row(
            Modifier
                .fillMaxWidth()
                .iosSeparator()
                .toggleable(
                    value = checked, interactionSource = src, indication = null,
                    role = androidx.compose.ui.semantics.Role.Switch, onValueChange = toggle,
                )
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, fontSize = 16.sp, color = Ios.label, maxLines = 2, lineHeight = 21.sp)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, fontSize = 13.sp, color = Ios.secondary, lineHeight = 17.sp)
                }
            }
            IosSwitch(
                checked, src,
                modifier = if (restyles) Modifier.onGloballyPositioned { switchAt[0] = it } else Modifier,
            )
        }
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (seg) Modifier.m3Segment(interaction = src).heightIn(min = 64.dp) else Modifier)
            .toggleable(
                value = checked,
                interactionSource = src,
                indication = if (m3) androidx.compose.material3.ripple() else null,
                role = androidx.compose.ui.semantics.Role.Switch,
                onValueChange = toggle,
            )
            .padding(
                horizontal = if (NX.style == net.nexus.app.data.DesignStyle.FLUENT) 0.dp else 16.dp,
                vertical = if (NX.style == net.nexus.app.data.DesignStyle.FLUENT) 2.dp else 12.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                title, fontSize = if (m3) 16.sp else 14.sp, fontWeight = FontWeight.Medium,
                color = if (m3) NX.md3.onSurface else NX.text, maxLines = 2, lineHeight = 20.sp,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle, fontSize = if (m3) 14.sp else 12.sp,
                    color = if (m3) NX.md3.onSurfaceVariant else NX.muted, lineHeight = if (m3) 19.sp else 16.sp,
                )
            }
        }
        if (NX.style == net.nexus.app.data.DesignStyle.FLUENT && !net.nexus.app.ui.Memes.slop) FluentSwitch(
            checked, src,
            modifier = if (restyles) Modifier.onGloballyPositioned { switchAt[0] = it } else Modifier,
        ) else Switch(
            checked = checked, onCheckedChange = null, colors = nxSwitchColors(NX.cardBorder), interactionSource = src,
            modifier = if (restyles) Modifier.onGloballyPositioned { switchAt[0] = it } else Modifier,
        )
    }
}

@Composable
internal fun LinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    if (NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS) {
        // iOS settings row: icon tile, title, grey detail, chevron; the cell greys while held
        val src = remember { MutableInteractionSource() }
        Row(
            Modifier
                .fillMaxWidth()
                .iosSeparator(inset = 58.dp)
                .iosPressHighlight(src)
                .clickable(interactionSource = src, indication = null, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IosIconTile(icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, color = Ios.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(
                    subtitle, fontSize = 13.sp, color = Ios.secondary, lineHeight = 17.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                tint = Ios.secondary.copy(alpha = 0.55f), modifier = Modifier.size(22.dp),
            )
        }
        return
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (isPressed) 0.97f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "linkRowPress"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(
                when (NX.style) {
                    // M3 list item inside an outlined card: no outline/fill of its own (the card
                    // already has one), 56dp+ min height, state layer via ripple.
                    net.nexus.app.data.DesignStyle.MATERIAL3 ->
                        if (LocalSegmentedList.current) Modifier.m3Segment(interaction = interactionSource).heightIn(min = 64.dp)
                        else Modifier.clip(RoundedCornerShape(14.dp)).background(NX.cardBorder.copy(alpha = 0.25f))
                    // Fluent 2 settings card row: 6 dp corners, subtle fill, elevation stroke
                    else -> Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(NX.cardBorder.copy(alpha = 0.25f))
                        .nxBorder(RoundedCornerShape(6.dp))
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = if (NX.style == net.nexus.app.data.DesignStyle.MATERIAL3) androidx.compose.material3.ripple() else null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val m3 = NX.style == net.nexus.app.data.DesignStyle.MATERIAL3
        val seg = m3 && LocalSegmentedList.current
        if (NX.style == net.nexus.app.data.DesignStyle.FLUENT) Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(NX.iconBtn),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = NX.accentLight, modifier = Modifier.size(18.dp))
        } else {
            // M3 list item: a bare 24dp leading icon, no tinted circle behind it
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (m3) NX.md3.onSurfaceVariant else NX.text.copy(alpha = 0.8f),
                modifier = Modifier.padding(horizontal = 4.dp).size(24.dp),
            )
        }

        Spacer(Modifier.width(if (seg) 16.dp else 12.dp))

        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = NX.text,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = NX.muted,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = NX.muted,
            modifier = Modifier.size(20.dp),
        )
    }
}

private data class AppItem(val pkg: String, val label: String, val icon: ImageBitmap?)

private fun loadApps(ctx: android.content.Context, preselected: Set<String>): List<AppItem> {
    val pm = ctx.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(launcher, 0)
        .map { it.activityInfo.packageName }.distinct().filter { it != ctx.packageName }
        .mapNotNull { pkg ->
            runCatching {
                AppItem(
                    pkg, pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(),
                    runCatching { pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull(),
                )
            }.getOrNull()
        }
        .sortedWith(compareByDescending<AppItem> { it.pkg in preselected }.thenBy { it.label.lowercase() })
}

@Composable
private fun AppPicker(selected: Set<String>, onToggle: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppItem>?>(null) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { loadApps(ctx, selected) } }

    val backInteraction = remember { MutableInteractionSource() }
    val backPressed by backInteraction.collectIsPressedAsState()
    val backScale by animateFloatAsState(
        if (backPressed) 0.88f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "backScale"
    )

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        scaleX = backScale
                        scaleY = backScale
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(
                        interactionSource = backInteraction,
                        indication = null,
                        onClick = onBack
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
            }
            Text(stringResource(R.string.settings_split), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text(stringResource(R.string.split_search), color = NX.muted) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = NX.accent) }
        } else {
            val filtered = list.filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp)) {
                items(filtered, key = { it.pkg }) { app ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(app.pkg) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (app.icon != null) Image(app.icon, null, Modifier.size(44.dp))
                        else Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(NX.iconBtn))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.pkg, fontSize = 12.sp, color = NX.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Checkbox(checked = app.pkg in selected, onCheckedChange = null)
                    }
                }
            }
        }
    }
}

private fun getThemeLiveIcon(theme: AppTheme): Pair<ImageVector, Color>? = when (theme) {
    AppTheme.SAKURA -> Icons.Filled.Spa to Color(0xFFFF85A1)
    AppTheme.WINTER -> Icons.Filled.AcUnit to Color(0xFF38BDF8)
    AppTheme.RGB -> Icons.Filled.Animation to Color(0xFFA855F7)
    AppTheme.HOME_SCREEN -> Icons.Filled.Wallpaper to Color(0xFFFBBF24)
    else -> null
}

@Composable
private fun ThemeOptionRow(
    theme: AppTheme,
    palette: NexusColorPalette,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (isPressed) 0.98f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "themeRowPress"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) NX.chip else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = androidx.compose.material3.RadioButtonDefaults.colors(
                selectedColor = NX.accent,
                unselectedColor = NX.muted
            )
        )
        Spacer(Modifier.width(10.dp))
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = theme.title,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) NX.text else NX.muted2,
                maxLines = 1,
                softWrap = false
            )
            val liveIcon = getThemeLiveIcon(theme)
            if (liveIcon != null) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = liveIcon.first,
                    contentDescription = "Live Theme",
                    tint = liveIcon.second,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ColorCircle(palette.bg, borderColor = palette.cardBorder)
            ColorCircle(palette.card, borderColor = palette.cardBorder)
            ColorCircle(palette.accent)
            ColorCircle(palette.accentLight)
        }
    }
}

@Composable
private fun ColorCircle(color: Color, borderColor: Color? = null, size: androidx.compose.ui.unit.Dp = 16.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(50))
            .background(color)
            .then(
                if (borderColor != null) Modifier.border(1.dp, borderColor, RoundedCornerShape(50))
                else Modifier
            )
    )
}

/** Custom-theme entry: M3 a spinning, morphing cookie; glass an iOS grey capsule; Fluent a plain button. */
@Composable
private fun CustomThemeCookie(selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val glass = NX.style == net.nexus.app.data.DesignStyle.LIQUID_GLASS
    if (glass) {
        // iOS grey capsule button with an accent label (no wobbling drop)
        val src = remember { MutableInteractionSource() }
        val pressed by src.collectIsPressedAsState()
        Row(
            modifier
                .graphicsLayer { alpha = if (pressed) 0.6f else 1f }
                .clip(RoundedCornerShape(percent = 50))
                .background(if (selected) NX.accent.copy(alpha = 0.22f) else Ios.fill)
                .clickable(interactionSource = src, indication = null, onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = NX.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.custom_theme_title), color = NX.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        return
    }
    if (NX.style == net.nexus.app.data.DesignStyle.FLUENT) {
        val shape = RoundedCornerShape(10.dp)
        Row(
            modifier
                .clip(shape)
                .background(if (selected) NX.accent.copy(alpha = 0.18f) else NX.chip)
                .border(if (selected) 2.dp else 1.dp, if (selected) NX.accent else NX.cardBorder, shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = NX.accentLight, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.custom_theme_title), color = NX.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        return
    }
    val inf = rememberInfiniteTransition(label = "customCookie")
    // States, not values: read only while drawing, so the cookie redraws without recomposing
    val spin = inf.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "spin")
    val phase = inf.animateFloat(0f, 4f, infiniteRepeatable(tween(12000, easing = LinearEasing)), label = "morph")
    val ids = remember { listOf("cookie9", "cookie6", "cookie12", "cookie4") }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "cookiePress")
    val fill = if (selected) NX.accent else NX.selectedFill
    val ink = if (selected && !glass) NX.onAccent else if (glass) NX.text else NX.accent
    val light = NX.isLightTheme
    val accent = NX.accent
    val path = remember { androidx.compose.ui.graphics.Path() }
    Box(
        modifier = modifier
            .size(64.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .drawBehind {
                val ph = phase.value
                val radii = if (glass) {
                    // Liquid Glass: a living drop of glass (a slowly wobbling blob), not a spinning cookie
                    val wob = ph * (PI.toFloat() / 2f)
                    FloatArray(ButtonShapes.SAMPLES) { k ->
                        val a = k * 2f * PI.toFloat() / ButtonShapes.SAMPLES
                        1f + 0.045f * sin(2 * a + wob * 3f) + 0.035f * sin(3 * a - wob * 2f) + 0.02f * cos(a + wob * 5f)
                    }
                } else {
                    val i = ph.toInt() % ids.size
                    val f = ph - ph.toInt()
                    // hold each shape, then a quick smooth blend into the next
                    val t = ((f - 0.6f) / 0.4f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                    ButtonShapes.morph(ButtonShapes.radii(ids[i]), ButtonShapes.radii(ids[(i + 1) % ids.size]), t)
                }
                ButtonShapes.path(path, radii, size.width / 2f, size.height / 2f, size.minDimension / 2f * 0.94f, rotation = if (glass) 0f else spin.value)
                if (glass) {
                    drawPath(path, if (selected) accent.copy(alpha = 0.35f) else Glass.fill(light, 3))
                    drawPath(path, androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(Color.White.copy(alpha = if (light) 0.5f else 0.22f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.35f, size.height * 0.3f), radius = size.minDimension * 0.5f,
                    ))
                    drawPath(path, androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.1f)),
                    ), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                } else drawPath(path, fill)
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Add, contentDescription = AppTheme.CUSTOM.title, tint = ink, modifier = Modifier.size(28.dp))
    }
}

/** Container of the theme grid inside a segmented group: an M3 segment, a glass slab, nothing in Fluent. */
@Composable
private fun Modifier.themeGridContainer(): Modifier = when (NX.style) {
    net.nexus.app.data.DesignStyle.MATERIAL3 -> this.m3Segment().padding(10.dp)
    net.nexus.app.data.DesignStyle.LIQUID_GLASS -> this.iosSeparator().padding(12.dp)
    else -> this.padding(top = 4.dp)
}

@Composable
private fun ThemeCube(
    modifier: Modifier = Modifier,
    theme: AppTheme,
    palette: NexusColorPalette,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (isPressed) 0.94f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "themeCubePress"
    )
    val style = NX.style
    val glassCube = style == net.nexus.app.data.DesignStyle.LIQUID_GLASS
    val m3 = style == net.nexus.app.data.DesignStyle.MATERIAL3
    // The tile IS a tiny home screen in the theme's colours: title, the power button in this style's
    // shape, and the server card, which here carries the theme's name. No caption under it, so a
    // row is one square high.
    val m3Corner by androidx.compose.animation.core.animateDpAsState(
        if (m3 && isPressed) 30.dp else 18.dp, spring(dampingRatio = 0.55f, stiffness = 800f), label = "cubeCorner",
    )
    val shape = RoundedCornerShape(if (glassCube) 24.dp else if (m3) m3Corner else 12.dp)
    val ring by androidx.compose.animation.animateColorAsState(if (selected) NX.accent else Color.Transparent, label = "cubeRing")
    val cookie = remember { ButtonShapes.radii("cookie12") }
    val btnPath = remember { androidx.compose.ui.graphics.Path() }

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .border(2.dp, ring, shape)
            .padding(3.dp)
            .aspectRatio(0.92f)
            .clip(shape)
            .background(palette.bg)
            // glass: a hairline, like an iOS thumbnail
            .border(if (glassCube) 0.8.dp else 1.dp, if (glassCube) palette.text.copy(alpha = 0.14f) else palette.cardBorder.copy(alpha = 0.7f), shape)
            .clickable(interactionSource = interactionSource, indication = nxIndication(), onClick = onClick),
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val cr = { r: Float -> androidx.compose.ui.geometry.CornerRadius(r) }
            // title "NEXUS.net"
            drawRoundRect(palette.text.copy(alpha = 0.85f), androidx.compose.ui.geometry.Offset(w * 0.31f, h * 0.10f),
                androidx.compose.ui.geometry.Size(w * 0.25f, h * 0.04f), cr(h * 0.02f))
            drawRoundRect(palette.accentLight, androidx.compose.ui.geometry.Offset(w * 0.58f, h * 0.10f),
                androidx.compose.ui.geometry.Size(w * 0.11f, h * 0.04f), cr(h * 0.02f))
            // power button with its glow
            val c = androidx.compose.ui.geometry.Offset(w / 2f, h * 0.43f)
            val r = w * 0.16f
            drawCircle(
                Brush.radialGradient(listOf(palette.accent.copy(alpha = 0.36f), Color.Transparent), center = c, radius = r * 2.3f),
                radius = r * 2.3f, center = c,
            )
            when {
                m3 -> { ButtonShapes.path(btnPath, cookie, c.x, c.y, r * 1.08f); drawPath(btnPath, palette.accent) }
                glassCube -> {
                    drawCircle(palette.accent.copy(alpha = 0.55f), r, c)
                    drawCircle(
                        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.5f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(c.x - r * 0.35f, c.y - r * 0.4f), radius = r * 0.8f), r, c,
                    )
                    drawCircle(Color.White.copy(alpha = 0.7f), r, c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                }
                else -> drawCircle(palette.accent, r, c)
            }
            val ink = if (palette.accent.luminance() > 0.6f) Color.Black.copy(alpha = 0.75f) else Color.White
            drawArc(ink, -60f, 300f, false, androidx.compose.ui.geometry.Offset(c.x - r * 0.42f, c.y - r * 0.42f),
                androidx.compose.ui.geometry.Size(r * 0.84f, r * 0.84f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            drawLine(ink, androidx.compose.ui.geometry.Offset(c.x, c.y - r * 0.55f), androidx.compose.ui.geometry.Offset(c.x, c.y - r * 0.1f),
                1.4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
        // the "server card", holding the theme's name
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 6.dp, end = 6.dp, bottom = 7.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (glassCube) 50 else 30))
                .background(palette.card)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            val liveIcon = getThemeLiveIcon(theme)
            if (liveIcon != null) {
                Icon(liveIcon.first, contentDescription = null, tint = liveIcon.second, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = theme.title,
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = palette.text,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IconOptionRow(
    icon: AppIcon,
    drawableRes: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (isPressed) 0.98f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "iconRowPress"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) NX.chip else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = androidx.compose.material3.RadioButtonDefaults.colors(
                selectedColor = NX.accent,
                unselectedColor = NX.muted
            )
        )
        Spacer(Modifier.width(10.dp))
        Image(
            painter = painterResource(drawableRes),
            contentDescription = null,
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = icon.title,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) NX.text else NX.muted2,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            softWrap = false
        )
    }
}


@Composable
private fun LogoutConfirmationDialog(
    username: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val shape = nxCardShape(26.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .nxDialogSurface(shape)
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(NX.red.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = NX.red,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = stringResource(R.string.logout_confirm_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = NX.text,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(10.dp))

                val prefix = stringResource(R.string.logout_confirm_msg_prefix)
                val suffix = stringResource(R.string.logout_confirm_msg_suffix)
                Text(
                    text = buildAnnotatedString {
                        append(prefix)
                        append(' ')
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = NX.text)) {
                            append(username)
                        }
                        append(suffix)
                    },
                    fontSize = 14.sp,
                    color = NX.muted2,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(Modifier.height(24.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.fillMaxWidth(),
                        shape = nxButtonShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NX.red,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.logout_confirm_btn_confirm),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        shape = nxButtonShape(14.dp),
                        border = BorderStroke(1.dp, NX.cardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = NX.text
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.logout_confirm_btn_cancel),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DesignStylePreview(style: net.nexus.app.data.DesignStyle, modifier: Modifier) {
    val p = NX.palette
    val tones = NX.md3
    val shape = RoundedCornerShape(14.dp)
    Box(modifier.clip(shape)) {
        when (style) {
            net.nexus.app.data.DesignStyle.FLUENT -> {
                Box(Modifier.fillMaxSize().background(p.bg))
                Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(3) { i ->
                        Box(
                            Modifier.fillMaxWidth(if (i == 2) 0.7f else 1f).height(18.dp)
                                .clip(RoundedCornerShape(7.dp)).background(p.card)
                                .border(1.dp, p.cardBorder, RoundedCornerShape(7.dp))
                        )
                    }
                }
            }
            net.nexus.app.data.DesignStyle.MATERIAL3 -> {
                Box(Modifier.fillMaxSize().background(tones.surface))
                Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(11.dp)).background(tones.surfaceContainerHigh))
                    Box(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(6.dp)).background(tones.surfaceContainer))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.width(30.dp).height(16.dp).clip(RoundedCornerShape(8.dp)).background(tones.primary))
                        Box(Modifier.width(30.dp).height(16.dp).clip(RoundedCornerShape(8.dp)).background(tones.secondaryContainer))
                    }
                }
            }
            net.nexus.app.data.DesignStyle.LIQUID_GLASS -> {
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    drawRect(p.bg)
                    drawCircle(
                        androidx.compose.ui.graphics.Brush.radialGradient(listOf(p.accent.copy(alpha = 0.9f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width * 0.2f, size.height * 0.25f), radius = size.minDimension * 0.9f),
                        radius = size.minDimension * 0.9f, center = androidx.compose.ui.geometry.Offset(size.width * 0.2f, size.height * 0.25f),
                    )
                    drawCircle(
                        androidx.compose.ui.graphics.Brush.radialGradient(listOf(p.accentLight.copy(alpha = 0.8f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width * 0.9f, size.height * 0.85f), radius = size.minDimension * 0.8f),
                        radius = size.minDimension * 0.8f, center = androidx.compose.ui.geometry.Offset(size.width * 0.9f, size.height * 0.85f),
                    )
                }
                Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(2) {
                        Box(
                            Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(
                                    1.dp,
                                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.1f))),
                                    RoundedCornerShape(12.dp),
                                )
                        )
                    }
                    Box(Modifier.width(44.dp).height(16.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.28f)))
                }
            }
        }
    }
}


/** Title + subtitle + switch row used for the AMOLED / light-theme toggles. */
@Composable
private fun ThemeModeToggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NX.text, maxLines = 1, softWrap = false)
            Text(text = subtitle, fontSize = 12.sp, color = NX.muted2, lineHeight = 16.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = nxSwitchColors(NX.iconBtn))
    }
}
