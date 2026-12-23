package net.nexus.app.ui

import net.nexus.app.data.Server
import net.nexus.app.data.Store
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Where things are on the planet of the compact NEXUS home: unit vectors, the turn of the camera
 * and the place of every country. No Android classes here, so it is covered by plain unit tests.
 */

internal const val RAD = (PI / 180).toFloat()

/** Unit vector of a place: x to the east, y to the north pole, z to the viewer at 0, 0. */
internal fun globeVec(lat: Float, lon: Float) =
    floatArrayOf(cos(lat * RAD) * sin(lon * RAD), sin(lat * RAD), cos(lat * RAD) * cos(lon * RAD))

/** Turns the planet so that a chosen latitude and longitude face the viewer (z up out of the screen). */
internal class GlobeTurn(lat: Float, lon: Float) {
    private val sl = sin(lon * RAD); private val cl = cos(lon * RAD)
    private val sb = sin(lat * RAD); private val cb = cos(lat * RAD)
    fun x(a: Float, b: Float, c: Float) = a * cl - c * sl
    fun y(a: Float, b: Float, c: Float) = b * cb - (a * sl + c * cl) * sb
    fun z(a: Float, b: Float, c: Float) = b * sb + (a * sl + c * cl) * cb
    fun of(v: FloatArray) = floatArrayOf(x(v[0], v[1], v[2]), y(v[0], v[1], v[2]), z(v[0], v[1], v[2]))
    /** The way back: from the turned planet to the plain one. */
    fun back(x: Float, y: Float, z: Float): FloatArray {
        val m = z * cb - y * sb
        return floatArrayOf(x * cl + m * sl, y * cb + z * sb, m * cl - x * sl)
    }
}

/**
 * The map is one picture in the equal-area projection of Lambert, centred between Europe and the Urals.
 * It reaches 130 degrees around its centre: more than any turn of the planet can show at full strength.
 */
internal object GlobeChart {
    const val LAT = 38f
    const val LON = 38f
    const val REACH = 1.81f
    val turn = GlobeTurn(LAT, LON)
    /** Stretch of the chart at depth [z] (0..1 of the picture = [pos]). */
    fun stretch(z: Float) = sqrt(2f / (1f + z).coerceAtLeast(1e-3f))
    fun pos(v: Float) = (v / REACH + 1f) / 2f
    /** The place on the plain planet under the point ([u], [v]) of the picture; null outside the planet. */
    fun place(u: Float, v: Float): FloatArray? {
        val x = (u * 2 - 1) * REACH; val y = (1 - v * 2) * REACH
        val q = x * x + y * y
        if (q >= 3.99f) return null
        val f = sqrt(1 - q / 4)
        return turn.back(x * f, y * f, 1 - q / 2)
    }
}

/** One flag on the planet with every server behind it (Germany 1 and Germany 2 share a flag). */
internal class GlobeSpot(val id: String, val code: String, val wl: Boolean, val lat: Float, val lon: Float, val servers: List<Server>) {
    val v = globeVec(lat, lon)
    /** Side of the planet its name goes to on the Servers tab: -1 left, 1 right, 2 next to the point. */
    val side = if (wl) 2 else if (lon < 15f || lat > 55f && lon < 30f) -1 else 1
    /** What a tap on the flag connects to: the quickest answer; servers without a ping come last. */
    val nearest: Server get() = servers.minBy { if (it.pingMs > 0) it.pingMs else Int.MAX_VALUE }
    override fun equals(other: Any?) = other is GlobeSpot && id == other.id && servers == other.servers
    override fun hashCode() = id.hashCode()
}

internal object GlobeMap {
    /** Where a server usually stands: the capital or the largest data-centre city. */
    private val PLACES: Map<String, Pair<Float, Float>> = """
        DE 50.11 8.68|FI 60.17 24.94|NL 52.37 4.9|SE 59.33 18.07|EE 59.44 24.75|PL 52.23 21.01|AL 41.33 19.82|RU 55.75 37.62
        FR 48.86 2.35|GB 51.5 -.12|IE 53.35 -6.26|ES 40.42 -3.7|PT 38.72 -9.14|IT 45.46 9.19|CH 47.37 8.54|AT 48.21 16.37
        BE 50.85 4.35|LU 49.61 6.13|DK 55.68 12.57|NO 59.91 10.75|IS 64.15 -21.94|CZ 50.08 14.44|SK 48.15 17.11|HU 47.5 19.04
        RO 44.43 26.1|MD 47.01 28.86|UA 50.45 30.52|BY 53.9 27.57|KZ 51.17 71.45|UZ 41.3 69.24|GE 41.72 44.79|AM 40.18 44.51
        AZ 40.41 49.87|KG 42.87 74.59|TJ 38.56 68.79|TM 37.96 58.33|SI 46.05 14.51|BA 43.86 18.41|ME 42.44 19.26|CY 35.19 33.38
        BG 42.7 23.32|GR 37.98 23.73|RS 44.79 20.45|HR 45.81 15.98|LT 54.69 25.28|LV 56.95 24.11|MK 42 21.43|MT 35.9 14.51
        MC 43.74 7.42|TR 41.01 28.98|IL 32.09 34.78|SA 24.71 46.68|QA 25.29 51.53|AE 25.2 55.27|IR 35.69 51.39|EG 30.04 31.24
        MA 33.57 -7.59|NG 6.52 3.38|ZA -26.2 28.05|KE -1.29 36.82|IN 19.08 72.88|CN 39.9 116.41|HK 22.32 114.17|TW 25.03 121.57
        JP 35.68 139.65|KR 37.57 126.98|SG 1.35 103.82|MY 3.14 101.69|VN 21.03 105.85|TH 13.76 100.5|ID -6.21 106.85|PH 14.6 120.98
        MN 47.89 106.91|AU -33.87 151.21|NZ -36.85 174.76|US 40.71 -74.01|CA 43.65 -79.38|MX 19.43 -99.13|BR -23.55 -46.63
        AR -34.6 -58.38|CL -33.45 -70.67|CO 4.71 -74.07|PE -12.05 -77.04
    """.trim().split('|', '\n').associate { val (c, lat, lon) = it.trim().split(' '); c to (lat.toFloat() to lon.toFloat()) }

    /** WL Bypass goes in through Russia, so its flags stand there, well apart from each other (the place is only a sign). */
    private val INSIDE = mapOf("DE" to (55.5f to 74f), "FI" to (65.5f to 66f), "NL" to (61.5f to 91f))
    private val INSIDE_MORE = listOf(57f to 104f, 67f to 108f, 53.5f to 90f, 62f to 122f, 70f to 88f, 58.5f to 60f)

    fun place(code: String) = PLACES[code]

    /** Flags for [servers]. Servers without a known country stay in the list only. */
    fun spots(servers: List<Server>): List<GlobeSpot> {
        val out = ArrayList<GlobeSpot>()
        val (wl, plain) = servers.partition { Store.isWlBypass(it) }
        for ((code, list) in plain.groupBy { countryCodeFor(it.name) }) {
            val (lat, lon) = PLACES[code] ?: continue
            out += GlobeSpot(code, code, false, lat, lon, list)
        }
        val free = INSIDE_MORE.iterator()
        for ((code, list) in wl.groupBy { countryCodeFor(it.name) }) {
            val (lat, lon) = INSIDE[code] ?: if (free.hasNext()) free.next() else continue
            out += GlobeSpot("wl-$code", code, true, lat, lon, list)
        }
        return out
    }
}
