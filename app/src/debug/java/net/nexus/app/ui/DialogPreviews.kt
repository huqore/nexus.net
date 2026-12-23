package net.nexus.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import net.nexus.app.MainViewModel
import net.nexus.app.auth.TelegramAuthState
import net.nexus.app.data.AppTheme
import net.nexus.app.data.DesignStyle
import net.nexus.app.update.AppReleaseInfo
import net.nexus.app.update.UpdateState

/** Debug-only harnesses for dialogs and the mandatory auth screen in every design style. */
private val demoRelease = AppReleaseInfo(
    tagName = "v4.0.0", versionName = "4.0.0",
    changelog = "• Material 3 redesign\n• Liquid Glass polish\n• Live slider in the bottom bar",
    downloadUrl = "https://example.invalid/app.apk", apkFileName = "app.apk", apkSize = 31_000_000,
)

@Composable
private fun DialogHarness(style: DesignStyle, content: @Composable (MainViewModel) -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val vm = remember { MainViewModel(app) }
    NexusTheme(appTheme = AppTheme.BASE, designStyle = style) {
        Box(Modifier.fillMaxSize()) { content(vm) }
    }
}

@Composable private fun Tg(style: DesignStyle) = DialogHarness(style) {
    TelegramAuthDialog(TelegramAuthState.WaitingConfirmation("s", "https://t.me/example_bot"), it)
}
@Composable private fun Upd(style: DesignStyle) = DialogHarness(style) {
    UpdateDialog(UpdateState.Available(demoRelease), it)
}
@Composable private fun Dl(style: DesignStyle) = DialogHarness(style) {
    UpdateDialog(UpdateState.Downloading(demoRelease, 0.42f, 13_000_000, 31_000_000), it)
}

@Preview(name = "D Tg F", widthDp = 400, heightDp = 860) @Composable fun D_Tg_F() = Tg(DesignStyle.FLUENT)
@Preview(name = "D Tg M", widthDp = 400, heightDp = 860) @Composable fun D_Tg_M() = Tg(DesignStyle.MATERIAL3)
@Preview(name = "D Tg G", widthDp = 400, heightDp = 860) @Composable fun D_Tg_G() = Tg(DesignStyle.LIQUID_GLASS)
@Preview(name = "D Upd F", widthDp = 400, heightDp = 860) @Composable fun D_Upd_F() = Upd(DesignStyle.FLUENT)
@Preview(name = "D Upd M", widthDp = 400, heightDp = 860) @Composable fun D_Upd_M() = Upd(DesignStyle.MATERIAL3)
@Preview(name = "D Upd G", widthDp = 400, heightDp = 860) @Composable fun D_Upd_G() = Upd(DesignStyle.LIQUID_GLASS)
@Preview(name = "D Dl M", widthDp = 400, heightDp = 860) @Composable fun D_Dl_M() = Dl(DesignStyle.MATERIAL3)
@Preview(name = "D Dl G", widthDp = 400, heightDp = 860) @Composable fun D_Dl_G() = Dl(DesignStyle.LIQUID_GLASS)

@Preview(name = "D Upd N small", widthDp = 320, heightDp = 568, locale = "ru") @Composable fun D_Upd_N_Small() = Upd(DesignStyle.NEXUS)
@Preview(name = "D Dl N small", widthDp = 320, heightDp = 568, locale = "ru") @Composable fun D_Dl_N_Small() = Dl(DesignStyle.NEXUS)
@Preview(name = "D Upd N", widthDp = 393, heightDp = 852, locale = "ru") @Composable fun D_Upd_N() = Upd(DesignStyle.NEXUS)

@Composable private fun TgN(light: Boolean, state: TelegramAuthState) {
    val app = LocalContext.current.applicationContext as Application
    val vm = remember { MainViewModel(app) }
    NexusTheme(designStyle = DesignStyle.NEXUS, lightMode = light) { Box(Modifier.fillMaxSize()) { TelegramAuthDialog(state, vm) } }
}
@Preview(name = "D Tg N", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun D_Tg_N() = TgN(false, TelegramAuthState.WaitingConfirmation("s", "https://t.me/example_bot"))
@Preview(name = "D Tg N err", widthDp = 320, heightDp = 568, locale = "ru") @Composable fun D_Tg_N_Err() = TgN(true, TelegramAuthState.Error("Не удалось связаться с сервером. Проверьте интернет и попробуйте ещё раз."))
@Preview(name = "D Bug N", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun D_Bug_N() = NexusTheme(designStyle = DesignStyle.NEXUS) { Box(Modifier.fillMaxSize()) { BugReportDialog(null, true, {}) } }
@Preview(name = "D Bug N light", widthDp = 320, heightDp = 568, locale = "ru") @Composable fun D_Bug_N_Light() = NexusTheme(designStyle = DesignStyle.NEXUS, lightMode = true) { Box(Modifier.fillMaxSize()) { BugReportDialog(null, true, {}) } }
@Preview(name = "D Out N", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun D_Out_N() = NexusTheme(designStyle = DesignStyle.NEXUS) { Box(Modifier.fillMaxSize()) { LogoutConfirmationDialog("@demo", {}, {}) } }
@Preview(name = "D Edit N", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun D_Edit_N() = EditN(false)
@Preview(name = "D Edit N light", widthDp = 371, heightDp = 805, locale = "ru") @Composable fun D_Edit_N_Light() = EditN(true)
@Composable private fun EditN(light: Boolean) = NexusTheme(designStyle = DesignStyle.NEXUS, lightMode = light) {
    Box(Modifier.fillMaxSize()) { CustomThemeEditor(0xFF8B5CF6.toInt(), 0xFF0B0714.toInt(), onDismiss = {}, onApply = { _, _, _, _ -> }) }
}
