package com.example.game.world

import kotlin.math.*

/**
 * RYONS 3,600 m geographical masterplan: coastline, river system, lakes, mountain ranges,
 * terrain heights and surface colours. Pure Kotlin (no Android types) so it is unit-testable.
 * -z is north.
 */
object TerrainSystem {
    const val MIN_COORD = -1800f
    const val MAX_COORD = 1800f
    const val WORLD_SIZE = 3600f
    const val SEA_Y = -0.95f
    private const val BASE = -0.35f

    const val RESERVOIR_CENTER_X = -600f
    const val RESERVOIR_CENTER_Z = -1360f
    const val RESERVOIR_RX = 200f
    const val RESERVOIR_RZ = 150f
    const val RESERVOIR_WATER_Y = 14.5f
    const val DAM_X = -600f
    const val DAM_Z = -1180f
    const val DAM_HALF_W = 135f
    const val DAM_CREST_Y = 19.5f
    const val DAM_WEST_RAMP_START_X = -892f
    const val DAM_EAST_RAMP_END_X = -308f
    const val ALPINE_LAKE_X = -1420f
    const val ALPINE_LAKE_Z = -1200f
    const val ALPINE_LAKE_R = 85f
    const val ALPINE_LAKE_Y = 30f
    const val RIDGEVIEW_LAKE_X = -930f
    const val RIDGEVIEW_LAKE_Z = -660f
    const val RIDGEVIEW_LAKE_R = 70f
    const val RIDGEVIEW_LAKE_Y = 12f
    const val SAPPHIRE_LAKE_X = 760f
    const val SAPPHIRE_LAKE_Z = -430f
    const val SAPPHIRE_LAKE_RX = 140f
    const val SAPPHIRE_LAKE_RZ = 220f
    const val CRYSTAL_LAKE_X = 1430f
    const val CRYSTAL_LAKE_Z = -1150f
    const val CRYSTAL_LAKE_RX = 115f
    const val CRYSTAL_LAKE_RZ = 190f
    const val ROUNDABOUT_X = -150f
    const val ROUNDABOUT_Z = -600f
    const val ROUNDABOUT_RADIUS = 24f
    const val SUMMIT_WEST_X = -1180f
    const val SUMMIT_WEST_Z = -1050f
    const val SUMMIT_EAST_X = 150f
    const val SUMMIT_EAST_Z = -1500f

    fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
    fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    // ---------------- geometry helpers ----------------
    private fun p(vararg v: Int): FloatArray = FloatArray(v.size) { v[it].toFloat() }

    /** Catmull-Rom smoothing of a flat x,z array. */
    fun smooth(c: FloatArray, closed: Boolean, sub: Int): FloatArray {
        val n = c.size / 2
        val out = ArrayList<Float>(n * sub * 2 + 2)
        fun idx(i: Int) = if (closed) ((i % n) + n) % n else i.coerceIn(0, n - 1)
        for (i in 0 until if (closed) n else n - 1) {
            val a = idx(i - 1); val b = idx(i); val d = idx(i + 1); val e = idx(i + 2)
            for (s in 0 until sub) {
                val t = s / sub.toFloat()
                for (k in 0..1) {
                    val p0 = c[a * 2 + k]; val p1 = c[b * 2 + k]; val p2 = c[d * 2 + k]; val p3 = c[e * 2 + k]
                    out.add(0.5f * (2f * p1 + (p2 - p0) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t * t + (3f * p1 - p0 - 3f * p2 + p3) * t * t * t))
                }
            }
        }
        if (!closed) { out.add(c[c.size - 2]); out.add(c[c.size - 1]) }
        return out.toFloatArray()
    }

    fun segDist(px: Float, pz: Float, ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = bx - ax; val dz = bz - az
        val l = dx * dx + dz * dz
        val t = if (l < 1e-4f) 0f else (((px - ax) * dx + (pz - az) * dz) / l).coerceIn(0f, 1f)
        return hypot(px - ax - dx * t, pz - az - dz * t)
    }

    /** Signed distance to closed polygon, positive inside. */
    private fun polySigned(poly: FloatArray, x: Float, z: Float): Float {
        var best = Float.MAX_VALUE
        var inside = false
        var jx = poly[poly.size - 2]; var jz = poly[poly.size - 1]
        var i = 0
        while (i < poly.size) {
            val ix = poly[i]; val iz = poly[i + 1]
            val dx = jx - ix; val dz = jz - iz
            val l = dx * dx + dz * dz
            val t = if (l < 1e-4f) 0f else (((x - ix) * dx + (z - iz) * dz) / l).coerceIn(0f, 1f)
            val ex = x - ix - dx * t; val ez = z - iz - dz * t
            val d2 = ex * ex + ez * ez
            if (d2 < best) best = d2
            if ((iz > z) != (jz > z) && x < dx * (z - iz) / dz + ix) inside = !inside
            jx = ix; jz = iz
            i += 2
        }
        val d = sqrt(best)
        return if (inside) d else -d
    }

    // ---------------- coastline ----------------
    private val MAINLAND = smooth(p(
        -1640,-1640, -1200,-1710, -780,-1620, -300,-1710, 150,-1660, 600,-1730, 1050,-1650, 1600,-1690,
        1720,-1400, 1650,-1050, 1730,-700, 1690,-380, 1750,60, 1660,380, 1600,600, 1300,660, 960,640,
        730,800, 690,1100, 760,1400, 620,1640, 250,1700, -150,1620, -330,1450, -470,1660, -900,1600,
        -990,1360, -1300,1320, -1660,1270, -1720,950, -1610,620, -1710,260, -1600,-90, -1720,-430,
        -1640,-800, -1740,-1200), true, 6)
    private val SOUTHPORT_ISLE = smooth(p(
        850,850, 1150,800, 1500,800, 1700,900, 1670,1200, 1730,1500, 1580,1690, 1200,1730, 900,1660,
        825,1420, 875,1150), true, 6)
    private val HARBOR_KEY = smooth(p(
        -1660,1480, -1480,1420, -1250,1455, -1130,1580, -1250,1710, -1500,1730, -1690,1640), true, 6)
    private val ISLETS = arrayOf(p(380, 1765, 28), p(-1765, 90, 26), p(1768, 520, 24))

    /** Positive on land, negative in the sea. */
    fun coastSignedDist(x: Float, z: Float): Float {
        var d = max(polySigned(MAINLAND, x, z), max(polySigned(SOUTHPORT_ISLE, x, z), polySigned(HARBOR_KEY, x, z)))
        for (i in ISLETS) d = max(d, i[2] - hypot(x - i[0], z - i[1]))
        return d + 11f * sin(x * 0.023f + z * 0.011f) * sin(z * 0.019f - x * 0.007f)
    }
    fun isOcean(x: Float, z: Float, margin: Float = 0f) = coastSignedDist(x, z) < margin

    // ---------------- rivers ----------------
    // Grand River control points (x, z, halfWidth) - x strictly increasing
    private val RIVER = floatArrayOf(
        -1900f,-560f,78f, -1500f,-520f,58f, -1150f,-340f,52f, -850f,-20f,64f, -560f,150f,98f, -150f,130f,108f,
        150f,140f,104f, 430f,60f,70f, 750f,-20f,62f, 1100f,-110f,70f, 1500f,-150f,82f, 1900f,-160f,108f)
    private val riverZ = FloatArray(381)
    private val riverHW = FloatArray(381)

    init {
        val n = RIVER.size / 3
        val xs = smooth(FloatArray(n * 2) { RIVER[(it / 2) * 3 + if (it % 2 == 0) 0 else 1] }, false, 12)
        val ws = smooth(FloatArray(n * 2) { RIVER[(it / 2) * 3 + if (it % 2 == 0) 0 else 2] }, false, 12)
        var k = 0
        for (i in riverZ.indices) {
            val x = -1900f + i * 10f
            while (k < xs.size / 2 - 2 && xs[(k + 1) * 2] < x) k++
            val t = ((x - xs[k * 2]) / (xs[(k + 1) * 2] - xs[k * 2]).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            riverZ[i] = lerp(xs[k * 2 + 1], xs[(k + 1) * 2 + 1], t)
            riverHW[i] = lerp(ws[k * 2 + 1], ws[(k + 1) * 2 + 1], t)
        }
    }

    private fun table(a: FloatArray, x: Float): Float {
        val f = ((x + 1900f) / 10f).coerceIn(0f, a.size - 1.001f)
        val i = f.toInt()
        return lerp(a[i], a[i + 1], f - i)
    }
    fun riverCenterZ(x: Float) = table(riverZ, x)
    fun riverHalfWidth(x: Float) = table(riverHW, x)

    /** Dam outflow stream running south into the Grand River. */
    fun damTributaryX(z: Float): Float {
        val t = smoothstep(DAM_Z, 150f, z)
        return lerp(DAM_X, -540f, t) + sin(t * 9f) * 45f * sin(t * PI.toFloat())
    }
    private val CREEK = smooth(p(250,880, 170,1080, 270,1320, 130,1520, 170,1760), false, 8)

    private fun riverDist(x: Float, z: Float): Float {
        var best = Float.MAX_VALUE
        var i = ((x + 1900f) / 10f).toInt() - 22
        val end = i + 44
        i = i.coerceIn(0, riverZ.size - 1)
        while (i <= end.coerceIn(0, riverZ.size - 1)) {
            val d = hypot(x - (-1900f + i * 10f), z - riverZ[i]) - riverHW[i]
            if (d < best) best = d
            i++
        }
        if (z > DAM_Z + 14f && z < 160f) best = min(best, abs(x - damTributaryX(z)) - 19f)
        if (z > 800f && x in -100f..500f) {
            var k = 0
            while (k < CREEK.size - 2) {
                best = min(best, segDist(x, z, CREEK[k], CREEK[k + 1], CREEK[k + 2], CREEK[k + 3]) - 13f)
                k += 2
            }
        }
        return best
    }
    fun isInRiver(x: Float, z: Float, margin: Float = 0f) = riverDist(x, z) <= margin

    // ---------------- sea level lakes ----------------
    data class LakeDef(val name: String, val cx: Float, val cz: Float, val rx: Float, val rz: Float)
    val LAKES = listOf(
        LakeDef("Sapphire Lake", SAPPHIRE_LAKE_X, SAPPHIRE_LAKE_Z, SAPPHIRE_LAKE_RX, SAPPHIRE_LAKE_RZ),
        LakeDef("Crystal Lake", CRYSTAL_LAKE_X, CRYSTAL_LAKE_Z, CRYSTAL_LAKE_RX, CRYSTAL_LAKE_RZ),
        LakeDef("Willow Water", 1300f, -560f, 66f, 105f),
        LakeDef("Millbrook Lake", -1340f, 640f, 100f, 92f),
        LakeDef("Heron Lake", 250f, 880f, 92f, 66f),
        LakeDef("Greenfield Pond", -560f, 1150f, 52f, 44f),
        LakeDef("Northern Mere", 700f, -1420f, 80f, 48f),
        LakeDef("Fernwood Pool", -420f, 700f, 72f, 52f)
    )
    private fun lakeDist(l: LakeDef, x: Float, z: Float): Float {
        val wx = x + sin(z * 0.021f) * l.rx * 0.11f
        val wz = z + cos(x * 0.018f) * l.rz * 0.10f
        return (hypot((wx - l.cx) / l.rx, (wz - l.cz) / l.rz) - 1f) * min(l.rx, l.rz)
    }

    // ---------------- cached water distance grid (10 m) ----------------
    private const val G = 361
    private val waterGrid: FloatArray by lazy {
        FloatArray(G * G) { i ->
            val x = MIN_COORD + (i % G) * 10f
            val z = MIN_COORD + (i / G) * 10f
            var d = min(coastSignedDist(x, z), riverDist(x, z))
            for (l in LAKES) d = min(d, lakeDist(l, x, z))
            d
        }
    }
    /** Distance to the nearest sea-level water (positive on dry land). */
    fun waterDistance(x: Float, z: Float): Float {
        val fx = ((x - MIN_COORD) / 10f).coerceIn(0f, G - 1.001f)
        val fz = ((z - MIN_COORD) / 10f).coerceIn(0f, G - 1.001f)
        val i = fx.toInt(); val j = fz.toInt()
        val g = waterGrid
        return lerp(lerp(g[j * G + i], g[j * G + i + 1], fx - i), lerp(g[(j + 1) * G + i], g[(j + 1) * G + i + 1], fx - i), fz - j)
    }

    // ---------------- elevated lakes ----------------
    private fun ell(x: Float, z: Float, cx: Float, cz: Float, rx: Float, rz: Float) =
        hypot((x + sin(z * 0.02f) * 10f - cx) / rx, (z + cos(x * 0.017f) * 9f - cz) / rz)
    fun isInReservoir(x: Float, z: Float, margin: Float = 0f) =
        z <= DAM_Z - 6f && ell(x, z, RESERVOIR_CENTER_X, RESERVOIR_CENTER_Z, RESERVOIR_RX + margin, RESERVOIR_RZ + margin) <= 1f
    fun isInAlpineLake(x: Float, z: Float, margin: Float = 0f) =
        ell(x, z, ALPINE_LAKE_X, ALPINE_LAKE_Z, ALPINE_LAKE_R + margin, ALPINE_LAKE_R * 0.8f + margin) <= 1f
    fun isInRidgeviewLake(x: Float, z: Float, margin: Float = 0f) =
        ell(x, z, RIDGEVIEW_LAKE_X, RIDGEVIEW_LAKE_Z, RIDGEVIEW_LAKE_R + margin, RIDGEVIEW_LAKE_R * 0.9f + margin) <= 1f

    fun isAnyWaterBody(x: Float, z: Float, margin: Float = 0f) =
        waterDistance(x, z) < margin || isInReservoir(x, z, margin) ||
            isInAlpineLake(x, z, margin) || isInRidgeviewLake(x, z, margin)

    /** True when something standing at height [y] would be in water (bridges and dam stay passable). */
    fun isBlockedWater(x: Float, z: Float, y: Float): Boolean {
        if (waterDistance(x, z) < -0.2f && y < 1.0f) return true
        if (isInReservoir(x, z) && y < RESERVOIR_WATER_Y) return true
        if (isInAlpineLake(x, z) && y < ALPINE_LAKE_Y) return true
        if (isInRidgeviewLake(x, z) && y < RIDGEVIEW_LAKE_Y) return true
        return false
    }

    // ---------------- mountains ----------------
    class Ridge(val pts: FloatArray, val height: Float, val width: Float)
    val RIDGES = listOf(
        Ridge(smooth(p(-1640,-1520, -1330,-1440, -1130,-1150, -1260,-930, -1130,-720, -1230,-560), false, 6), 150f, 330f),
        Ridge(smooth(p(-1080,-1600, -880,-1500, -950,-1300), false, 6), 100f, 230f),
        Ridge(smooth(p(-1640,-900, -1520,-640, -1600,-380), false, 6), 75f, 230f),
        Ridge(smooth(p(-330,-1680, 130,-1500, 520,-1590), false, 6), 95f, 270f),
        Ridge(smooth(p(920,-1720, 1150,-1560, 1330,-1490), false, 6), 52f, 210f),
        Ridge(smooth(p(-900,480, -720,560, -620,720), false, 6), 30f, 170f),
        Ridge(smooth(p(-650,1400, -330,1290, 0,1330), false, 6), 34f, 240f),
        Ridge(smooth(p(420,520, 520,380, 660,330), false, 6), 18f, 130f),
        Ridge(smooth(p(-1620,850, -1520,1060, -1400,1150), false, 6), 24f, 160f)
    )

    private fun hash(i: Int, j: Int): Float {
        var h = i * 374761393 + j * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
    }
    fun noise(x: Float, z: Float): Float {
        val i = floor(x).toInt(); val j = floor(z).toInt()
        val u = smoothstep(0f, 1f, x - i); val v = smoothstep(0f, 1f, z - j)
        return lerp(lerp(hash(i, j), hash(i + 1, j), u), lerp(hash(i, j + 1), hash(i + 1, j + 1), u), v)
    }
    private fun ridged(x: Float, z: Float): Float {
        var sum = 0f; var amp = 0.55f; var f = 1f / 170f
        repeat(4) {
            val n = 1f - abs(noise(x * f + it * 17f, z * f - it * 9f) * 2f - 1f)
            sum += n * n * amp
            amp *= 0.5f; f *= 2.1f
        }
        return sum
    }

    private fun mountain(x: Float, z: Float): Float {
        var best = 0f
        val wx = x + (noise(x / 140f, z / 140f) - 0.5f) * 110f
        val wz = z + (noise(x / 140f + 31f, z / 140f) - 0.5f) * 110f
        for (r in RIDGES) {
            var d = Float.MAX_VALUE
            var i = 0
            while (i < r.pts.size - 2) {
                d = min(d, segDist(wx, wz, r.pts[i], r.pts[i + 1], r.pts[i + 2], r.pts[i + 3]))
                i += 2
            }
            if (d < r.width) {
                val u = 1f - d / r.width
                best = max(best, r.height * u.pow(1.7f) * (0.45f + 0.85f * ridged(x, z)))
            }
        }
        return best
    }

    /** Settlement footprints (cx, cz, radius) that stay level. */
    val FLAT_ZONES = arrayOf(
        p(0,-550,600), p(200,-1000,330), p(1200,-850,420), p(-1130,140,380), p(1250,1220,520),
        p(-800,950,200), p(-1150,880,200), p(-660,1270,190), p(-1420,1570,190))
    private fun flatness(x: Float, z: Float): Float {
        var f = 0f
        for (c in FLAT_ZONES) f = max(f, 1f - smoothstep(c[2] * 0.75f, c[2] * 1.15f, hypot(x - c[0], z - c[1])))
        return f
    }

    /** Terrain before roads are cut into it. */
    fun naturalHeight(x: Float, z: Float): Float {
        val wd = waterDistance(x, z)
        val open = 1f - flatness(x, z)
        var h = BASE
        if (wd > 8f && open > 0.01f) {
            val rolling = (noise(x / 210f, z / 210f) - 0.35f).coerceAtLeast(0f) * 7f
            h += (rolling * smoothstep(20f, 90f, wd) + mountain(x, z) * smoothstep(8f, 170f, wd)) * open
        }
        if (wd < 8f) h = lerp(-3.4f, BASE, smoothstep(-14f, 6f, wd))
        h = basin(h, x, z, RESERVOIR_CENTER_X, RESERVOIR_CENTER_Z, RESERVOIR_RX, RESERVOIR_RZ, RESERVOIR_WATER_Y, z < DAM_Z - 14f)
        h = basin(h, x, z, ALPINE_LAKE_X, ALPINE_LAKE_Z, ALPINE_LAKE_R, ALPINE_LAKE_R * 0.8f, ALPINE_LAKE_Y, true)
        h = basin(h, x, z, RIDGEVIEW_LAKE_X, RIDGEVIEW_LAKE_Z, RIDGEVIEW_LAKE_R, RIDGEVIEW_LAKE_R * 0.9f, RIDGEVIEW_LAKE_Y, true)
        return h
    }
    private fun basin(h: Float, x: Float, z: Float, cx: Float, cz: Float, rx: Float, rz: Float, y: Float, active: Boolean): Float {
        if (!active || abs(x - cx) > rx * 2f || abs(z - cz) > rz * 2f) return h
        val d = ell(x, z, cx, cz, rx, rz)
        return when {
            d < 1.04f -> y - 3.6f
            d < 1.9f -> lerp(max(h, y + 1.4f), h, smoothstep(1.3f, 1.9f, d))
            else -> h
        }
    }

    /** Terrain with road cuttings and embankments applied - the surface the player sees. */
    fun rawTerrainHeight(x: Float, z: Float): Float {
        var h = naturalHeight(x, z)
        val hit = RoadNet.nearest(x, z, 40f)
        if (hit != null && !hit.bridge && waterDistance(x, z) > 2f) {
            val w = hit.halfWidth
            h = lerp(h, hit.y - 0.45f, 1f - smoothstep(w + 17f, w + 32f, hit.dist))
        }
        return h
    }

    fun isNearCityRoad(x: Float, z: Float): Boolean = RoadNet.nearest(x, z, 15f) != null

    fun groundHeight(x: Float, z: Float): Float {
        if (abs(z - DAM_Z) <= 13f && x in (DAM_X - DAM_HALF_W)..(DAM_X + DAM_HALF_W)) return DAM_CREST_Y
        val hit = RoadNet.nearest(x, z, 14f)
        if (hit != null) {
            if (hit.dist <= hit.halfWidth + 0.8f) return hit.y
            if (hit.dist <= hit.halfWidth + CityLayout.SIDEWALK_WIDTH + 0.6f && hit.urban && !hit.bridge) return hit.y + 0.22f
        }
        if (x in -138f..288f && z in -588f..-462f) return CityLayout.Y_PLAZA
        return max(BASE, TerrainGrid.heightAt(x, z))
    }

    // ---------------- farm land ----------------
    val FIELDS = listOf(
        p(-1060,700,-920,820,0), p(-900,720,-760,860,1), p(-1040,960,-900,1100,2), p(-880,1000,-720,1120,0),
        p(-1500,800,-1360,940,1), p(-1340,980,-1200,1140,0), p(-900,1300,-760,1440,2), p(-520,900,-380,1040,1),
        p(-520,1220,-380,1340,0), p(-1500,240,-1380,420,2), p(380,1000,540,1130,0), p(380,1160,560,1300,1),
        p(-60,620,60,760,2), p(-1450,-10,-1400,140,0), p(380,1360,520,1480,2))
    fun fieldAt(x: Float, z: Float): Int {
        for (f in FIELDS) if (x >= f[0] && x <= f[2] && z >= f[1] && z <= f[3]) return f[4].toInt()
        return -1
    }
    fun forestDensity(x: Float, z: Float): Float {
        var d = smoothstep(0.52f, 0.72f, noise(x / 190f + 7f, z / 190f + 3f))
        val rag = noise(x / 90f, z / 90f) * 260f
        d = max(d, 0.8f * smoothstep(-640f, -860f, x + rag) * smoothstep(-340f, -560f, z + rag))     // highland forest
        d = max(d, 1f - smoothstep(180f, 330f, hypot(x + 320f, z - 900f)))      // Pinewood
        d = max(d, 1f - smoothstep(120f, 260f, hypot(x - 480f, z - 520f)))      // Oakwood
        return d * (1f - flatness(x, z))
    }

    /** Shared by the 3D terrain mesh and the world map so both always agree. */
    fun surfaceColor(x: Float, z: Float, h: Float, ny: Float): Int {
        val wd = waterDistance(x, z)
        val g = noise(x / 37f, z / 37f)
        if (wd < 12f && h < 1.2f) return if (noise(x / 160f, z / 160f) > 0.66f) 0xFF8D8A80.toInt() else 0xFFE4E2DA.toInt()
        if (ny < 0.74f) return if (g > 0.5f) 0xFF83807A.toInt() else 0xFF736E66.toInt()
        if (h > 115f) return 0xFFE9EDF0.toInt()
        if (h > 75f) return if (g > 0.5f) 0xFF9B968A.toInt() else 0xFF88857C.toInt()
        if (ny < 0.85f && h > 8f) return 0xFF8A8264.toInt()
        val f = fieldAt(x, z)
        if (f >= 0) {
            val stripe = (((x + z * 0.15f) / 9f).toInt() and 1) == 0
            return when (f) {
                0 -> if (stripe) 0xFFC9AE57.toInt() else 0xFFB99C49.toInt()
                1 -> if (stripe) 0xFF8D6E4A.toInt() else 0xFF7A5D3E.toInt()
                else -> if (stripe) 0xFF7FA445.toInt() else 0xFF6E903B.toInt()
            }
        }
        if (forestDensity(x, z) > 0.45f) return if (g > 0.5f) 0xFF45663A.toInt() else 0xFF3C5A33.toInt()
        if (h > 30f) return 0xFF62804A.toInt()
        return when {
            g > 0.68f -> 0xFF86A25A.toInt()
            g > 0.4f -> 0xFF769550.toInt()
            else -> 0xFF6A8948.toInt()
        }
    }
}
