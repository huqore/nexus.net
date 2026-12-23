package net.nexus.app.data

import org.json.JSONArray
import org.json.JSONObject

/** Missing or malformed rules use the built-in categories. Both false means "All" only. */
data class ServerTabs(val ai: Boolean, val games: Boolean) {
    fun toJson(): JSONObject = JSONObject().put("ai", ai).put("games", games)

    companion object {
        fun fromJson(json: JSONObject?): ServerTabs? {
            val ai = json?.opt("ai") as? Boolean ?: return null
            val games = json.opt("games") as? Boolean ?: return null
            return ServerTabs(ai, games)
        }
    }
}

/**
 * One connectable server.
 *
 * Either [outbounds] (JSON array of Xray outbound objects, built from a share link)
 * or [fullConfig] (a complete Xray JSON config from a subscription) is set.
 */
data class Server(
    val id: String,
    val name: String,
    val protocol: String,       // vless | vmess | trojan | shadowsocks | json
    val network: String,        // tcp | xhttp | ws | grpc | ...
    val security: String,       // reality | tls | none
    val source: String,         // LINK | JSON
    val outbounds: String? = null,
    val fullConfig: String? = null,
    val pingMs: Int = -1,       // -1 = not tested, -2 = failed
    val tabs: ServerTabs? = null,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("protocol", protocol)
        .put("network", network).put("security", security).put("source", source)
        .put("outbounds", outbounds).put("fullConfig", fullConfig).put("pingMs", pingMs)
        .put("tabs", tabs?.toJson())

    companion object {
        fun fromJson(o: JSONObject) = Server(
            id = o.getString("id"),
            name = o.optString("name"),
            protocol = o.optString("protocol"),
            network = o.optString("network"),
            security = o.optString("security"),
            source = o.optString("source", "LINK"),
            outbounds = o.optString("outbounds").ifEmpty { null },
            fullConfig = o.optString("fullConfig").ifEmpty { null },
            pingMs = o.optInt("pingMs", -1),
            tabs = ServerTabs.fromJson(o.optJSONObject("tabs")),
        )
    }
}

data class Provider(
    val id: String,
    val name: String,
    val url: String? = null,            // subscription URL; null for the local "My servers" bucket
    val servers: List<Server> = emptyList(),
    val upload: Long = 0,
    val download: Long = 0,
    val total: Long = 0,                // 0 = unlimited / unknown
    val expireAt: Long = 0,             // unix seconds, 0 = never / unknown
    val announce: String = "",
    val channelUrl: String = "",
    val supportUrl: String = "",
    val siteUrl: String = "",
    val updatedAt: Long = 0,            // unix millis
    val expanded: Boolean = true,
) {
    val used: Long get() = upload + download
    val isLocal: Boolean get() = url == null

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("url", url)
        .put("servers", JSONArray().also { a -> servers.forEach { a.put(it.toJson()) } })
        .put("upload", upload).put("download", download).put("total", total)
        .put("expireAt", expireAt).put("announce", announce)
        .put("channelUrl", channelUrl).put("supportUrl", supportUrl).put("siteUrl", siteUrl)
        .put("updatedAt", updatedAt).put("expanded", expanded)

    companion object {
        fun fromJson(o: JSONObject): Provider {
            val arr = o.optJSONArray("servers") ?: JSONArray()
            return Provider(
                id = o.getString("id"),
                name = o.optString("name"),
                url = o.optString("url").ifEmpty { null },
                servers = (0 until arr.length()).map { Server.fromJson(arr.getJSONObject(it)) },
                upload = o.optLong("upload"), download = o.optLong("download"),
                total = o.optLong("total"), expireAt = o.optLong("expireAt"),
                announce = o.optString("announce"),
                channelUrl = o.optString("channelUrl"), supportUrl = o.optString("supportUrl"),
                siteUrl = o.optString("siteUrl"),
                updatedAt = o.optLong("updatedAt"), expanded = o.optBoolean("expanded", true),
            )
        }
    }
}

enum class SplitMode { OFF, BYPASS, ONLY }

enum class HapticIntensity { OFF, LIGHT, MEDIUM, STRONG }

/**
 * Home screen layout ("Компоновка"). NORMAL: the big power button. COMPACT: the server list on top
 * and a connect bar at the bottom (no separate Servers tab). The 5.2 test builds also had a "large"
 * button; it was dropped and reads as NORMAL.
 */
enum class ButtonSize(val id: String) {
    NORMAL("normal"), COMPACT("compact");

    companion object {
        fun fromId(id: String?): ButtonSize = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

/** Order = order in the picker, four in a row: two rows of plain colours, the seasons, then water, fire, space and glass. */
enum class AppTheme(val id: String, val title: String) {
    HOME_SCREEN("home_screen", "Home Screen"),
    BASE("base", "Base"),
    AMOLED_BLACK("amoled_black", "AMOLED Black"),
    GREEN_SCREEN("green_screen", "Green"),
    BLUE_SCREEN("blue_screen", "Blue"),
    RED_SCREEN("red_screen", "Red"),
    WHITE_SCREEN("white_screen", "White"),
    PINK_SCREEN("pink_screen", "Pink"),
    YELLOW_SCREEN("yellow_screen", "Yellow"),
    // the four seasons
    SAKURA("sakura", "Sakura"),
    MEADOW("meadow", "Meadow"),
    MAPLE("maple", "Maple"),
    WINTER("winter", "Winter"),
    RAIN("rain", "Rain"),
    ASH("ash", "Ash"),
    METEOR("meteor", "Meteor"),
    PRISM("prism", "Prism"),
    SECRET_RGB("secret_rgb", "Crazy RGB"),
    /** User-made theme: accent + background chosen in Settings; palette derived from them. */
    CUSTOM("custom", "Custom");

    companion object {
        /** Two themes left in 5.3: Ash took the place of RGB, and Black looked the same as White. */
        fun fromId(id: String?): AppTheme = when (id) {
            "rgb" -> ASH
            "black_screen" -> WHITE_SCREEN
            else -> entries.firstOrNull { it.id == id } ?: BASE
        }
    }
}

/**
 * Launcher icons. Alias class names are kept from older builds (a removed alias that is enabled on a
 * phone would make the app vanish from the launcher), only their pictures changed in 5.0.
 */
enum class AppIcon(val id: String, val title: String, val aliasName: String) {
    DEFAULT("default", "NEXUS", "net.nexus.app.LauncherDefault"),
    MD3("md3", "Material 3", "net.nexus.app.LauncherMd3"),
    MARGY_N("margyn", "MargyN", "net.nexus.app.LauncherMargyN"),
    VIOLET_NEXUS("violet_nexus", "Violet Neizis", "net.nexus.app.LauncherBase"),
    GREY_NEXUS("grey_nexus", "Grey Neizis", "net.nexus.app.LauncherMinimalGrey"),
    DARK_SAYKO("dark_sayko", "Dark Sayko", "net.nexus.app.LauncherTotalBlack"),
    WHITE_SAYKO("white_sayko", "White Sayko", "net.nexus.app.LauncherWhiteViolet"),
    NEXUS_WHITE("nexus_white", "NEXUS white", "net.nexus.app.LauncherInversionMinimal"),
    NEXUS_DARK("nexus_dark", "NEXUS dark", "net.nexus.app.LauncherNexusDark");

    companion object {
        /** Aliases still in the manifest but no longer offered; always switched off. */
        val retiredAliases = listOf("net.nexus.app.LauncherNyaVpn")
        fun fromId(id: String?): AppIcon = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** Falling particles for the custom theme. */
enum class CustomParticles(val id: String) {
    NONE("none"), SAKURA("Sakura"), MEADOW("meadow"), MAPLE("maple"), SNOW("snow"), RAIN("rain"), ASH("ash"), METEOR("meteor"), PRISM("prism");

    companion object {
        fun fromId(id: String?): CustomParticles = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/** Overall visual language, independent of the colour theme. Order = order in the picker: NEXUS is the main style since 5.3. */
enum class DesignStyle(val id: String, val titleRes: Int, val subtitleRes: Int) {
    NEXUS("nexus", net.nexus.app.R.string.style_nexus, net.nexus.app.R.string.style_nexus_sub),
    MATERIAL3("material3", net.nexus.app.R.string.style_material3, net.nexus.app.R.string.style_material3_sub),
    LIQUID_GLASS("liquid_glass", net.nexus.app.R.string.style_liquid_glass, net.nexus.app.R.string.style_liquid_glass_sub),
    FLUENT("fluent", net.nexus.app.R.string.style_fluent, net.nexus.app.R.string.style_fluent_sub);

    /** NEXUS stands on the Material 3 components; its own home, dock, background and colours come on top (NX.nexus). */
    val base: DesignStyle get() = if (this == NEXUS) MATERIAL3 else this

    companion object {
        fun fromId(id: String?): DesignStyle = entries.firstOrNull { it.id == id } ?: NEXUS
    }
}

enum class AppFont(val id: String, val titleRes: Int) {
    RUSSO_ONE("russo_one", net.nexus.app.R.string.font_russo_one),
    SYSTEM("system", net.nexus.app.R.string.font_system);

    companion object {
        fun fromId(id: String?): AppFont = entries.firstOrNull { it.id == id } ?: RUSSO_ONE
    }
}

data class Settings(
    val splitMode: SplitMode = SplitMode.OFF,
    val splitApps: Set<String> = emptySet(),
    val testUrl: String = "https://www.gstatic.com/generate_204",
    val selectedServerId: String? = null,
    val autoCheckUpdates: Boolean = true,
    val autoConnectOnBoot: Boolean = false,
    val hapticIntensity: HapticIntensity = HapticIntensity.MEDIUM,
    val killSwitch: Boolean = false,
    val blockAds: Boolean = false,
    val appTheme: AppTheme = AppTheme.BASE,
    val appIcon: AppIcon = AppIcon.DEFAULT,
    val appFont: AppFont = AppFont.RUSSO_ONE,
    val use3dGlobe: Boolean = true,
    val themeGridMode: Boolean = true,
    val designStyle: DesignStyle = DesignStyle.NEXUS,
    /** NEXUS background: the woven wave or the pulsing grid, brightness 1..5 (0 = off). */
    val nexusGrid: Boolean = false,
    val nexusBgLevel: Int = 3,
    /** Custom theme colours (ARGB), used when appTheme == CUSTOM. */
    val customAccent: Int = 0xFF8B5CF6.toInt(),
    val customBg: Int = 0xFF0A0812.toInt(),
    val customParticles: CustomParticles = CustomParticles.NONE,
    /** Particle colour for the custom theme (ARGB); 0 = the particles' natural colours. */
    val customParticleColor: Int = 0,
    /** AMOLED: pure-black background for any colour theme (replaces the old "AMOLED Black" theme). */
    val amoledMode: Boolean = false,
    /** Light mode: a light variant of any colour theme. Mutually exclusive with AMOLED. */
    val lightMode: Boolean = false,
    /** Russian apps (banks, Gosuslugi, Yandex, VK, marketplaces...) go around the VPN. */
    val bypassRussianApps: Boolean = false,
    /** Auto mode follows the network: Wi-Fi servers on Wi-Fi, whitelist-bypass servers on mobile data. */
    val autoNetworkSwitch: Boolean = true,
    /** Liquid Glass background: twinkling stars and a shooting star every ~10 s. */
    val showStars: Boolean = true,
    /** Liquid Glass sky: how many stars 1..5 and how often shooting stars fly 0..4. */
    val starLevel: Int = 3,
    val fluentBloom: Int = 3,
    val shootingLevel: Int = 2,
    /** Compact bottom bar: icons only, a smaller island; the label pops up on tap. Any style. */
    val navCompact: Boolean = false,
    /** Power button shape per style (ids from ButtonShapes). Fluent has no shape choice. */
    val m3ButtonShape: String = "cookie12",
    val glassButtonShape: String = "drop",
    /** Press effect of the power button: M3 shape burst, glass shock wave, Fluent ring. */
    val pressEffect: Boolean = true,
    /** Home screen layout (COMPACT = server list + connect bar). */
    val buttonSize: ButtonSize = ButtonSize.NORMAL,
    /** Own photo behind the interface: 0 = none, otherwise the save time (new value = reload). */
    val bgPhotoVer: Long = 0L,
    /** Blur of the background photo, 0..40 dp. */
    val bgPhotoBlur: Int = 18,
    /** Darkening over the background photo, 0..85 %. */
    val bgPhotoDim: Int = 45,
    /** Material 3 shapes drifting behind the content (0 = off, up to 8). */
    val bgShapes: Int = 4,
)
