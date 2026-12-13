package net.nexus.app.ui

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.util.Locale
import net.nexus.app.data.AppTheme
import net.nexus.app.data.DesignStyle

@Composable
private fun PetShopPreview(style: DesignStyle, large: Boolean = false, mixed: Boolean = false,
                           loading: Boolean = false, offline: Boolean = false) {
    val locale = LocalConfiguration.current.locales[0]
    val previous = remember(locale) { Locale.getDefault().also { Locale.setDefault(locale) } }
    DisposableEffect(locale) { onDispose { Locale.setDefault(previous) } }
    val owned = if (mixed) setOf(CatSkin.PLAIN, CatSkin.NEXUS, CatSkin.FAT) else setOf(CatSkin.PLAIN)
    var pack by remember { mutableStateOf(CatPack(count = if (large || mixed) MAX_CATS else 3,
        selected = owned.toList(), level = if (large) 5 else 3)) }
    var enabled by remember { mutableStateOf(true) }
    NexusTheme(fontScale = if (large) 1.3f else 1f,
        appTheme = if (large) AppTheme.BLACK_SCREEN else AppTheme.BASE, designStyle = style) {
        CatShopContent(pack, owned, enabled, ShopStatus(loading, if (offline) "offline" else null, 20),
            {}, { enabled = it }, { pack = it.normalized(owned) }, {}, {}, bottom = 16.dp)
    }
}

@Preview(widthDp = 400, heightDp = 1080, locale = "ru")
@Composable fun PreviewPetShopM3() = PetShopPreview(DesignStyle.MATERIAL3)

@Preview(widthDp = 400, heightDp = 1148, locale = "ru")
@Composable fun PreviewPetShopGlass() = PetShopPreview(DesignStyle.LIQUID_GLASS)

@Preview(widthDp = 400, heightDp = 1100, locale = "ru")
@Composable fun PreviewPetShopFluent() = PetShopPreview(DesignStyle.FLUENT)

@Preview(widthDp = 400, heightDp = 1310, locale = "ru")
@Composable fun PreviewPetShopMix() = PetShopPreview(DesignStyle.MATERIAL3, mixed = true)

@Preview(widthDp = 400, heightDp = 1370, locale = "en")
@Composable fun PreviewPetShopEnglish() = PetShopPreview(DesignStyle.LIQUID_GLASS, mixed = true)

@Preview(widthDp = 360, heightDp = 1490, locale = "ru")
@Composable fun PreviewPetShopLarge() = PetShopPreview(DesignStyle.MATERIAL3, large = true, offline = true)

@Preview(widthDp = 360, heightDp = 1320, locale = "en")
@Composable fun PreviewPetShopLoading() = PetShopPreview(DesignStyle.FLUENT, loading = true)

@Preview(widthDp = 400, heightDp = 490, locale = "ru")
@Composable fun PreviewPetShopDetail() {
    val previous = remember { Locale.getDefault().also { Locale.setDefault(Locale.forLanguageTag("ru")) } }
    DisposableEffect(Unit) { onDispose { Locale.setDefault(previous) } }
    NexusTheme(fontScale = 1f) { SkinDetails(CatSkin.FAT, ShopStatus(days = 9), {}, {}, {}) }
}

@Preview(widthDp = 400, heightDp = 150, locale = "en")
@Composable fun PreviewPetShopRunners() {
    NexusTheme {
        CatRabbitsOverlay(net.nexus.app.data.HapticIntensity.OFF, CatPack(6, 2, 4,
            selected = listOf(CatSkin.KING, CatSkin.ARMY, CatSkin.SANTA, CatSkin.SPACE, CatSkin.NEXUS, CatSkin.FAT)))
    }
}

@Composable
private fun PreviewOdds(style: DesignStyle, large: Boolean = false) {
    val locale = LocalConfiguration.current.locales[0]
    val previous = remember(locale) { Locale.getDefault().also { Locale.setDefault(locale) } }
    DisposableEffect(locale) { onDispose { Locale.setDefault(previous) } }
    NexusTheme(fontScale = if (large) 1.3f else 1f, designStyle = style,
        appTheme = if (large) AppTheme.BLACK_SCREEN else AppTheme.BASE) {
        Column(Modifier.padding(20.dp)) {
            Section(null, segmented = style != DesignStyle.FLUENT) {
                CasinoOdds(7, style == DesignStyle.FLUENT)
            }
        }
    }
}

@Preview(widthDp = 400, heightDp = 290, locale = "ru")
@Composable fun PreviewPetShopOdds() = PreviewOdds(DesignStyle.MATERIAL3)

@Preview(widthDp = 400, heightDp = 290, locale = "ru")
@Composable fun PreviewPetShopOddsGlass() = PreviewOdds(DesignStyle.LIQUID_GLASS)

@Preview(widthDp = 400, heightDp = 340, locale = "en")
@Composable fun PreviewPetShopOddsFluent() = PreviewOdds(DesignStyle.FLUENT)

@Preview(widthDp = 360, heightDp = 380, locale = "ru")
@Composable fun PreviewPetShopOddsLarge() = PreviewOdds(DesignStyle.MATERIAL3, large = true)
