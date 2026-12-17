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

private val noShop: suspend (String, CatSkin?, Rarity?) -> ShopReply = { _, _, _ -> ShopReply(null, null, null, "offline") }

@Composable
private fun Ru(locale: String = "ru", content: @Composable () -> Unit) {
    val previous = remember { Locale.getDefault().also { Locale.setDefault(Locale.forLanguageTag(locale)) } }
    DisposableEffect(Unit) { onDispose { Locale.setDefault(previous) } }
    content()
}

@Composable
private fun PetShopPreview(style: DesignStyle, large: Boolean = false, mixed: Boolean = false,
                           market: Boolean = false, tab: Int = 0) {
    val locale = LocalConfiguration.current.locales[0]
    val previous = remember(locale) { Locale.getDefault().also { Locale.setDefault(locale) } }
    DisposableEffect(locale) { onDispose { Locale.setDefault(previous) } }
    val owned = if (mixed) setOf(CatSkin.PLAIN, CatSkin.NEXUS, CatSkin.FROG, CatSkin.PIRATE, CatSkin.KING, CatSkin.FAT)
        else setOf(CatSkin.PLAIN)
    var pack by remember { mutableStateOf(CatPack(count = if (large || mixed) MAX_CATS else 3,
        selected = owned.toList().take(3), level = if (large) 5 else 3)) }
    var enabled by remember { mutableStateOf(true) }
    NexusTheme(fontScale = if (large) 1.3f else 1f,
        appTheme = if (large) AppTheme.BLACK_SCREEN else AppTheme.BASE, designStyle = style) {
        CatShopContent(pack, owned, enabled, ShopState(hours = 23 * 24 + 5),
            {}, { enabled = it }, { pack = it.normalized(owned) }, noShop, bottom = 16.dp,
            startInMarket = market, startTab = tab)
    }
}

@Preview(widthDp = 400, heightDp = 1180, locale = "ru")
@Composable fun PreviewPetShopM3() = PetShopPreview(DesignStyle.MATERIAL3, mixed = true)

@Preview(widthDp = 400, heightDp = 1180, locale = "en")
@Composable fun PreviewPetShopGlass() = PetShopPreview(DesignStyle.LIQUID_GLASS, mixed = true)

@Preview(widthDp = 400, heightDp = 1500, locale = "ru")
@Composable fun PreviewMarketCases() = PetShopPreview(DesignStyle.MATERIAL3, mixed = true, market = true)

@Preview(widthDp = 400, heightDp = 1500, locale = "en")
@Composable fun PreviewMarketCasesFluent() = PetShopPreview(DesignStyle.FLUENT, mixed = true, market = true)

@Preview(widthDp = 400, heightDp = 2000, locale = "ru")
@Composable fun PreviewMarketCollection() = PetShopPreview(DesignStyle.MATERIAL3, mixed = true, market = true, tab = 1)

@Preview(widthDp = 800, heightDp = 1300, locale = "ru")
@Composable fun PreviewMarketCollectionTablet() = PetShopPreview(DesignStyle.LIQUID_GLASS, mixed = true, market = true, tab = 1)

@Preview(widthDp = 400, heightDp = 900, locale = "ru")
@Composable fun PreviewMarketCaseSheet() = Ru {
    NexusTheme { androidx.compose.foundation.layout.Column(Modifier.padding(20.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        CaseSheet(Rarity.SUPER, setOf(CatSkin.PLAIN, CatSkin.NINJA), 30, noShop) {}
    } }
}

@Preview(widthDp = 400, heightDp = 640, locale = "ru")
@Composable fun PreviewMarketWon() = Ru {
    NexusTheme { androidx.compose.foundation.layout.Column(Modifier.padding(20.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        WonSheet(Rarity.EPIC, CatSkin.ANGEL, setOf(CatSkin.ANGEL), 300, noShop, {}, {}, {})
    } }
}

@Preview(widthDp = 400, heightDp = 640, locale = "en")
@Composable fun PreviewMarketSkinLocked() = Ru("en") {
    NexusTheme { androidx.compose.foundation.layout.Column(Modifier.padding(20.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        SkinSheet(CatSkin.GALAXY, setOf(CatSkin.PLAIN), CatPack(), 300, noShop, {}, {})
    } }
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
