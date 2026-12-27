package com.example.game.world

import com.example.game.ColliderBox
import com.example.game.DistrictInfo
import com.example.game.InteractType
import com.example.game.InteractableItem
import com.example.game.ShopCategory
import com.example.game.ShopMapPin
import com.example.game.world.TerrainSystem.smoothstep
import kotlin.math.*
import kotlin.random.Random

/** Districts, buildings, shops, vegetation and colliders placed around [RoadNet] on [TerrainSystem]. */
object CityLayout {
    const val WORLD_HALF = 1800f
    const val ROAD_WIDTH = 16f
    const val ROAD_HALF = 8f
    const val LANE_OFFSET = 3.4f
    const val SIDEWALK_WIDTH = 4.0f

    const val PLAYER_SPAWN_X = 75f
    const val PLAYER_SPAWN_Z = -525f

    const val Y_BASE_GRASS = -0.35f
    const val Y_ASPHALT = 0.00f
    const val Y_MARKINGS = 0.07f
    const val Y_SIDEWALK = 0.22f
    const val Y_PLAZA = 0.24f
    const val Y_WALK_GROUND = 0.24f

    enum class RoadTier { HIGHWAY, AVENUE, LOCAL, RURAL }

    data class PondDef(val cx: Float, val cz: Float, val radius: Float)
    val PONDS: List<PondDef> = listOf(PondDef(-75f, -525f, 16f))
    data class CabinDef(val x: Float, val z: Float, val yaw: Float)
    val FOREST_CABINS: List<CabinDef> = listOf(
        CabinDef(-300f, 880f, 35f), CabinDef(470f, 560f, -20f), CabinDef(-240f, 1100f, 15f),
        CabinDef(TerrainSystem.SUMMIT_WEST_X, TerrainSystem.SUMMIT_WEST_Z, 0f),
        CabinDef(TerrainSystem.SUMMIT_EAST_X, TerrainSystem.SUMMIT_EAST_Z, 180f)
    )

    /** Four-way grid junctions that carry traffic lights. */
    val SIGNAL_INTERSECTIONS: List<Pair<Float, Float>> = RoadNet.nodes.withIndex()
        .filter { (i, n) ->
            n.links.size == 4 && n.links.all { it.urban } &&
                n.links.all { e -> val o = RoadNet.nodes[e.other(i)]; abs(o.x - n.x) < 1.5f || abs(o.z - n.z) < 1.5f }
        }
        .map { it.value.x to it.value.z }
        .filterIndexed { i, _ -> i % 2 == 0 }
    val DISTRICTS: List<DistrictInfo> = listOf(
        DistrictInfo("park", "Grand Park", "Park", -75f, -525f, -148f, -2f, -598f, -452f, 90f, 0xFF58C48A),
        DistrictInfo("commercial", "Central Square", "Commercial", 75f, -525f, -150f, 300f, -600f, -300f, 180f, 0xFFE2B86A),
        DistrictInfo("downtown", "Ryons Downtown", "Downtown", 75f, -750f, -150f, 450f, -900f, -600f, 180f, 0xFF64B5E6),
        DistrictInfo("government", "Government Plaza", "Civic", 300f, -525f, 150f, 450f, -600f, -300f, 180f, 0xFF4CA6B8),
        DistrictInfo("residential", "Old Town & Residential", "Residential", -300f, -600f, -520f, -150f, -900f, -150f, 90f, 0xFFD99562),
        DistrictInfo("recreational", "Riverside", "Riverside", 75f, -45f, -450f, 560f, -300f, 30f, 0f, 0xFF58C48A),
        DistrictInfo("north_heights", "Northvale", "Northvale", 150f, -1000f, -450f, 520f, -1420f, -900f, 180f, 0xFF9BB7E0),
        DistrictInfo("silver_heights", "Silver Heights", "Silver Heights", 1180f, -760f, 850f, 1700f, -1450f, -250f, 180f, 0xFF7AD4C4),
        DistrictInfo("dam", "Crystal Dam", "Crystal Dam", TerrainSystem.DAM_X, TerrainSystem.DAM_Z, -900f, -300f, -1560f, -1080f, 0f, 0xFF42C4E8),
        DistrictInfo("mountains", "Blackstone Mountains", "Mountains", -1150f, -800f, -1800f, -520f, -1800f, -420f, 180f, 0xFFA5B2C2),
        DistrictInfo("westbridge", "Westbridge", "Westbridge", -1125f, 150f, -1450f, -780f, -120f, 420f, 90f, 0xFF6CAAD8),
        DistrictInfo("villages", "Greenfield Valley", "Countryside", -940f, 960f, -1720f, -420f, 420f, 1760f, 90f, 0xFF7EC96D),
        DistrictInfo("forest", "Open Countryside", "Countryside", 60f, 620f, -420f, 640f, 240f, 1740f, 0f, 0xFF4DA666),
        DistrictInfo("southport", "Southport", "Southport", 1200f, 1200f, 780f, 1780f, 760f, 1780f, 270f, 0xFFF0985C)
    )
    enum class BuildingStyle {
        GLASS_TOWER, MODERN_COMMERCIAL, APARTMENT_BRICK, OLD_TOWN_HOUSE,
        RESIDENTIAL_HOUSE, VILLA, WAREHOUSE, FACTORY, HOLLOW_SHOP, HOSPITAL,
        POLICE_STATION, FIRE_STATION, BANK, UNIVERSITY, MALL, HOTEL,
        BARN, RURAL_SCHOOL, CLOCK_TOWER, POWER_STATION
    }

    data class BuildingDef(
        val cx: Float,
        val cz: Float,
        val w: Float,
        val d: Float,
        val h: Float,
        val style: BuildingStyle,
        val tint: Int = 0xFFFFFFFF.toInt(),
        val accentTint: Int = 0xFF333B46.toInt(),
        val setbacks: Int = 0,
        val hasBalconies: Boolean = false,
        val hasAntenna: Boolean = false,
        val awningColor: Int = 0,
        val isHollowGlass: Boolean = false,
        val isLandmark: Boolean = false
    )

    val BUILDINGS: List<BuildingDef> = buildList {
        // === 1. COMMERCIAL CENTRAL SQUARE PLAZA (0..150, -600..-450) — Hollow Enterable Showcase Shops ===
        add(BuildingDef(38f, -564f, 26f, 18f, 10.5f, BuildingStyle.HOLLOW_SHOP, 0xFFF4EFE6.toInt(), 0xFFE2B86A.toInt(), awningColor = 0xFF283444.toInt(), isHollowGlass = true, isLandmark = true)) // Apparel
        add(BuildingDef(112f, -564f, 26f, 18f, 10.5f, BuildingStyle.HOLLOW_SHOP, 0xFFECF2F7.toInt(), 0xFF4FB0C6.toInt(), awningColor = 0xFF1F4D5E.toInt(), isHollowGlass = true, isLandmark = true)) // Tech
        add(BuildingDef(38f, -486f, 24f, 16f, 8.2f, BuildingStyle.HOLLOW_SHOP, 0xFFF4EAD8.toInt(), 0xFFC78440.toInt(), awningColor = 0xFF7D3D2A.toInt(), isHollowGlass = true, isLandmark = true))  // Cafe
        add(BuildingDef(112f, -486f, 24f, 16f, 8.2f, BuildingStyle.HOLLOW_SHOP, 0xFFECEFE9.toInt(), 0xFF58C48A.toInt(), awningColor = 0xFF285C42.toInt(), isHollowGlass = true, isLandmark = true))  // Market

        // === ARMORY, CENTRAL AUTO GARAGE & TRANSIT (0..450, -450..-300) ===
        add(BuildingDef(38f, -408f, 26f, 18f, 8.8f, BuildingStyle.HOLLOW_SHOP, 0xFF343A44.toInt(), 0xFFE05A47.toInt(), awningColor = 0xFF8C2A24.toInt(), isHollowGlass = true, isLandmark = true)) // Armory
        add(BuildingDef(108f, -358f, 28f, 15f, 7.6f, BuildingStyle.HOLLOW_SHOP, 0xFFF0EEEA.toInt(), 0xFFE68A4C.toInt(), awningColor = 0xFFB84634.toInt(), isHollowGlass = true, isLandmark = true)) // Garage
        add(BuildingDef(225f, -376f, 36f, 20f, 9.5f, BuildingStyle.HOLLOW_SHOP, 0xFFEAECEB.toInt(), 0xFFE2B86A.toInt(), awningColor = 0xFF3D3422.toInt(), isHollowGlass = true, isLandmark = true)) // Transit Hub
        add(BuildingDef(375f, -382f, 42f, 24f, 11.0f, BuildingStyle.HOLLOW_SHOP, 0xFFDCE1E6.toInt(), 0xFFE6A24C.toInt(), awningColor = 0xFF6B4324.toInt(), isHollowGlass = true, isLandmark = true)) // Logistics Depot

        // === GOVERNMENT CIVIC PLAZA (150..450, -750..-450) ===
        add(BuildingDef(225f, -532f, 44f, 28f, 15.5f, BuildingStyle.HOLLOW_SHOP, 0xFFF2EFEA.toInt(), 0xFF4CA6B8.toInt(), awningColor = 0xFF1F3C4E.toInt(), isHollowGlass = true, isLandmark = true)) // City Hall
        add(BuildingDef(375f, -525f, 52f, 38f, 24f, BuildingStyle.HOSPITAL, 0xFFF4F6F9.toInt(), 0xFFE03E3E.toInt(), isLandmark = true)) // Metropolitan Hospital
        add(BuildingDef(375f, -675f, 44f, 32f, 16f, BuildingStyle.POLICE_STATION, 0xFFE5EAF0.toInt(), 0xFF2858A8.toInt(), isLandmark = true)) // Police HQ
        add(BuildingDef(225f, -675f, 40f, 30f, 14f, BuildingStyle.FIRE_STATION, 0xFFEDE8E2.toInt(), 0xFFC8342A.toInt(), isLandmark = true)) // Fire Dept

        // === DOWNTOWN MAIN CITY LANDMARKS (-150..300, -1050..-600) ===
        add(BuildingDef(75f, -675f, 50f, 36f, 40f, BuildingStyle.BANK, 0xFFEBE6DC.toInt(), 0xFFD9B266.toInt(), setbacks = 1, isLandmark = true))
        add(BuildingDef(-75f, -825f, 46f, 36f, 82f, BuildingStyle.HOTEL, 0xFFF4F0E8.toInt(), 0xFFE2B86A.toInt(), setbacks = 2, hasAntenna = true, isLandmark = true))
        add(BuildingDef(225f, -825f, 44f, 34f, 60f, BuildingStyle.HOTEL, 0xFFECEFF2.toInt(), 0xFF4FB0C6.toInt(), setbacks = 1, isLandmark = true))
        add(BuildingDef(375f, -225f, 76f, 58f, 20f, BuildingStyle.UNIVERSITY, 0xFFE8DED2.toInt(), 0xFF3E6A82.toInt(), isLandmark = true))
        add(BuildingDef(-75f, -225f, 84f, 64f, 22f, BuildingStyle.MALL, 0xFFF0EDE8.toInt(), 0xFF4CA6B8.toInt(), isLandmark = true))

        // === OLD TOWN & RESIDENTIAL HISTORIC LANDMARKS (-450..-150, -600..-300) ===
        add(BuildingDef(-265f, -495f, 18f, 18f, 36f, BuildingStyle.CLOCK_TOWER, 0xFFE8DAC4.toInt(), 0xFF7D3D2A.toInt(), isLandmark = true))
        add(BuildingDef(-365f, -525f, 34f, 24f, 12f, BuildingStyle.HOLLOW_SHOP, 0xFFF2E6D4.toInt(), 0xFFC78440.toInt(), awningColor = 0xFF7D3D2A.toInt(), isHollowGlass = true, isLandmark = true)) // Old Bazaar

        // === SAPPHIRE LAKE WATERFRONT BISTRO ===
        add(BuildingDef(535f, -345f, 30f, 20f, 9f, BuildingStyle.HOLLOW_SHOP, 0xFFF6EEE2.toInt(), 0xFF42C4E8.toInt(), awningColor = 0xFF1F4D5E.toInt(), isHollowGlass = true, isLandmark = true))

        // === SILVER HEIGHTS SUBURBAN LAKE DISTRICT (North-East, +900..+1500, -1450..-350) ===
        add(BuildingDef(1125f, -825f, 38f, 28f, 15f, BuildingStyle.HOSPITAL, 0xFFF2F5F7.toInt(), 0xFF42C4E8.toInt(), isLandmark = true))
        add(BuildingDef(1125f, -975f, 32f, 22f, 10f, BuildingStyle.HOLLOW_SHOP, 0xFFF4EDE2.toInt(), 0xFF4CA6B8.toInt(), awningColor = 0xFF285872.toInt(), isHollowGlass = true, isLandmark = true))

        // === WESTBRIDGE SECONDARY TOWN (West, south of West river mouth: -1450..-900, 0..380) ===
        add(BuildingDef(-1125f, 75f, 38f, 28f, 15f, BuildingStyle.HOSPITAL, 0xFFF2F5F7.toInt(), 0xFF42C4E8.toInt(), isLandmark = true))
        add(BuildingDef(-1275f, 75f, 40f, 28f, 13f, BuildingStyle.POLICE_STATION, 0xFFE5EAF0.toInt(), 0xFF2858A8.toInt(), isLandmark = true))
        add(BuildingDef(-975f, 75f, 34f, 24f, 11f, BuildingStyle.HOLLOW_SHOP, 0xFFF0E8DC.toInt(), 0xFFE05A47.toInt(), awningColor = 0xFF8C2A24.toInt(), isHollowGlass = true, isLandmark = true)) // Silver Armory Westbridge
        add(BuildingDef(-1275f, 225f, 34f, 22f, 10f, BuildingStyle.RURAL_SCHOOL, 0xFFEAE2D4.toInt(), 0xFF3E6A82.toInt(), isLandmark = true))

        // === SOUTHPORT PENINSULA CITY & EAST INDUSTRIAL PORT (+780..+1540, +560..+1520) ===
        add(BuildingDef(975f, 975f, 64f, 46f, 20f, BuildingStyle.FACTORY, 0xFFCFD6DC.toInt(), 0xFFC85A34.toInt(), isLandmark = true))
        add(BuildingDef(1275f, 975f, 58f, 42f, 17f, BuildingStyle.POWER_STATION, 0xFFD8DFE6.toInt(), 0xFFE6A24C.toInt(), isLandmark = true))
        add(BuildingDef(975f, 1125f, 54f, 38f, 15f, BuildingStyle.WAREHOUSE, 0xFFDCE2E8.toInt(), 0xFF285898.toInt(), isLandmark = true))
        add(BuildingDef(1275f, 1125f, 42f, 30f, 15f, BuildingStyle.POLICE_STATION, 0xFFE5EAF0.toInt(), 0xFF2858A8.toInt(), isLandmark = true))
        add(BuildingDef(1125f, 1275f, 48f, 34f, 22f, BuildingStyle.HOTEL, 0xFFF0ECE4.toInt(), 0xFF4FB0C6.toInt(), setbacks = 1, isLandmark = true))
        add(BuildingDef(1275f, 1275f, 30f, 20f, 9f, BuildingStyle.HOLLOW_SHOP, 0xFFF6EEE2.toInt(), 0xFF58C48A.toInt(), awningColor = 0xFF285C42.toInt(), isHollowGlass = true, isLandmark = true))

        // waterfront café-bistro, lighthouse-island villa
        add(BuildingDef(-1475f, 1575f, 14f, 12f, 7.2f, BuildingStyle.VILLA, 0xFFF8F4EC.toInt(), 0xFF42C4E8.toInt()))

        // ---------------- street-front buildings generated along the road network ----------------
        val rng = Random(2026)
        val glass = intArrayOf(0xFFD2E4F2.toInt(), 0xFFBED6E8.toInt(), 0xFFE4ECF2.toInt(), 0xFFC6D8E6.toInt())
        val accents = intArrayOf(0xFFE2B86A.toInt(), 0xFF4FB0C6.toInt(), 0xFF89C4E1.toInt(), 0xFF58C48A.toInt(), 0xFFE06D5D.toInt())
        val brick = intArrayOf(0xFFEEE2D8.toInt(), 0xFFE4D8CE.toInt(), 0xFFDDD8D2.toInt(), 0xFFEFE6DC.toInt())
        val old = intArrayOf(0xFFEED8C0.toInt(), 0xFFE6C8AE.toInt(), 0xFFECDCC8.toInt(), 0xFFDFBEAA.toInt())
        val house = intArrayOf(0xFFF2EBDC.toInt(), 0xFFDCE4DF.toInt(), 0xFFF5E7D6.toInt(), 0xFFE8E4DC.toInt())
        val roofs = intArrayOf(0xFF8C4634.toInt(), 0xFF3F4C54.toInt(), 0xFF6B4338.toInt(), 0xFF3D4B44.toInt())
        val awnings = intArrayOf(0xFF283C52.toInt(), 0xFF7D3D2A.toInt(), 0xFF285C42.toInt(), 0xFF1F4D5E.toInt(), 0xFF8C2A24.toInt())
        fun pick(a: IntArray) = a[rng.nextInt(a.size)]

        val cells = HashMap<Int, MutableList<BuildingDef>>()
        fun cellKey(x: Float, z: Float) = ((x + 2000f) / 100f).toInt() * 1000 + ((z + 2000f) / 100f).toInt()
        fun register(b: BuildingDef) { cells.getOrPut(cellKey(b.cx, b.cz)) { mutableListOf() }.add(b) }
        forEach { register(it) }

        fun free(cx: Float, cz: Float, w: Float, d: Float): Boolean {
            if (abs(cx) > 1760f || abs(cz) > 1760f) return false
            // keep authored open spaces clear
            if (cx + w / 2 > -140f && cx - w / 2 < 140f && cz + d / 2 > -590f && cz - d / 2 < -460f) return false
            if (cx + w / 2 > 10f && cx - w / 2 < 440f && cz + d / 2 > -440f && cz - d / 2 < -312f) return false
            if (cx in 150f..300f && cz in -300f..-150f) return false
            if (cx in 935f..1145f && cz in 1385f..1535f) return false // dockyard
            for ((fx, fz) in listOf(108f to -338f, -78f to -720f, -1125f to 320f, 1125f to 930f)) if (hypot(cx - fx, cz - fz) < 30f) return false
            var lo = 1e9f; var hi = -1e9f
            for (i in -1..1) for (j in -1..1) {
                val x = cx + i * w / 2; val z = cz + j * d / 2
                if (TerrainSystem.isAnyWaterBody(x, z, 6f)) return false
                if (TerrainSystem.fieldAt(x, z) >= 0) return false
                val hit = RoadNet.nearest(x, z, 20f)
                if (hit != null && hit.dist < hit.halfWidth + 2.4f) return false
                val h = TerrainSystem.naturalHeight(x, z)
                lo = min(lo, h); hi = max(hi, h)
            }
            if (hi - lo > 3.5f || hi > 70f) return false
            val gx = ((cx + 2000f) / 100f).toInt(); val gz = ((cz + 2000f) / 100f).toInt()
            for (a in -1..1) for (b in -1..1) cells[(gx + a) * 1000 + gz + b]?.forEach {
                if (abs(it.cx - cx) < (it.w + w) / 2 + 2f && abs(it.cz - cz) < (it.d + d) / 2 + 2f) return false
            }
            return true
        }

        fun near(x: Float, z: Float, cx: Float, cz: Float, r: Float) = hypot(x - cx, z - cz) < r

        /** One building suited to the district; returns null to leave a gap. */
        fun design(x: Float, z: Float, rural: Boolean): BuildingDef? {
            val r = rng.nextFloat()
            fun b(w: Float, d: Float, h: Float, st: BuildingStyle, tint: Int, acc: Int, awn: Int = 0, balc: Boolean = false, set: Int = 0, ant: Boolean = false) =
                BuildingDef(x, z, w, d, h, st, tint, acc, setbacks = set, hasBalconies = balc, hasAntenna = ant, awningColor = awn)
            fun cottage() = b(10f + r * 4f, 9f + rng.nextFloat() * 3f, 5.2f + r * 2f, BuildingStyle.RESIDENTIAL_HOUSE, pick(house), pick(roofs))
            fun shop() = b(14f + r * 8f, 12f, 6.5f + rng.nextFloat() * 4f, BuildingStyle.MODERN_COMMERCIAL, pick(house), pick(accents), pick(awnings))
            fun flats() = b(17f + r * 7f, 14f, 12f + rng.nextFloat() * 12f, BuildingStyle.APARTMENT_BRICK, pick(brick), 0xFF3E6A82.toInt(), balc = true)
            return when {
                near(x, z, 75f, -750f, 330f) -> if (r < 0.66f) {
                    val h = 38f + rng.nextFloat() * 58f
                    b(22f + r * 14f, 22f + rng.nextFloat() * 10f, h, BuildingStyle.GLASS_TOWER, pick(glass), pick(accents), set = if (h > 72f) 2 else 1, ant = h > 80f)
                } else shop()
                near(x, z, -300f, -500f, 260f) -> if (r < 0.75f) b(12f + r * 6f, 11f, 7f + rng.nextFloat() * 5f, BuildingStyle.OLD_TOWN_HOUSE, pick(old), pick(roofs)) else shop()
                near(x, z, 0f, -500f, 640f) -> if (r < 0.45f) shop() else flats()
                near(x, z, 1420f, 1330f, 190f) || near(x, z, 960f, 1520f, 200f) ->
                    if (r < 0.65f) b(24f + r * 12f, 18f, 8f + rng.nextFloat() * 4f, BuildingStyle.WAREHOUSE, 0xFFDCE2E8.toInt(), pick(accents))
                    else b(28f, 20f, 11f, BuildingStyle.FACTORY, 0xFFCFD6DC.toInt(), 0xFF9C4E2C.toInt())
                near(x, z, 1200f, 1200f, 480f) -> if (r < 0.5f) flats() else if (r < 0.8f) shop() else cottage()
                near(x, z, 1200f, -800f, 520f) -> when {
                    r < 0.62f -> b(13f + r * 5f, 11f, 6f + rng.nextFloat() * 2.5f, BuildingStyle.VILLA, 0xFFF8F4EC.toInt(), pick(roofs))
                    r < 0.78f -> flats()
                    r < 0.88f -> shop()
                    else -> null
                }
                near(x, z, -1125f, 150f, 330f) -> when {
                    r < 0.42f -> cottage()
                    r < 0.66f -> shop()
                    r < 0.84f -> flats()
                    else -> b(20f, 14f, 6f, BuildingStyle.WAREHOUSE, 0xFFD6CFC4.toInt(), pick(awnings))
                }
                near(x, z, -800f, 950f, 190f) || near(x, z, -1150f, 880f, 180f) || near(x, z, -660f, 1270f, 180f) -> when {
                    r < 0.72f -> cottage()
                    r < 0.84f -> shop()
                    else -> b(18f, 13f, 8f, BuildingStyle.BARN, 0xFFA6342C.toInt(), 0xFF4E4842.toInt())
                }
                near(x, z, 200f, -1000f, 420f) -> if (r < 0.7f) cottage() else flats()
                near(x, z, -1420f, 1590f, 230f) -> cottage()
                else -> when {
                    r > (if (rural) 0.12f else 0.2f) -> null
                    r < 0.035f -> b(17f, 12f, 8f, BuildingStyle.BARN, 0xFF9C4E2C.toInt(), 0xFF3E483C.toInt())
                    else -> cottage()
                }
            }
        }

        val ordered = RoadNet.edges.sortedBy { e -> val n = RoadNet.nodes[e.a]; hypot(n.x, n.z + 600f) }
        for (e in ordered) {
            if (size >= 2400) break
            if (e.bridge) continue
            val a = RoadNet.nodes[e.a]; val bn = RoadNet.nodes[e.b]
            val len = e.length.coerceAtLeast(0.1f)
            val tx = (bn.x - a.x) / len; val tz = (bn.z - a.z) / len
            val highway = e.tier == RoadTier.HIGHWAY && !e.urban
            var t = 0f
            while (t < len) {
                for (side in intArrayOf(-1, 1)) {
                    if (highway && rng.nextFloat() < 0.7f) continue
                    val nx = -tz * side; val nz = tx * side
                    val px = a.x + tx * t; val pz = a.z + tz * t
                    val proto = design(px + nx * 25f, pz + nz * 25f, e.tier == RoadTier.RURAL) ?: continue
                    val off = e.halfWidth + SIDEWALK_WIDTH + 0.6f + abs(nx) * proto.w / 2 + abs(nz) * proto.d / 2
                    val cx = px + nx * off; val cz = pz + nz * off
                    if (free(cx, cz, proto.w, proto.d)) {
                        val placed = proto.copy(cx = cx, cz = cz)
                        add(placed); register(placed)
                    }
                }
                t += 11f
            }
        }
    }
    val SHOP_PINS: List<ShopMapPin> = listOf(
        ShopMapPin("shop_clothes", "Apparel", ShopCategory.CLOTHES, 38f, -551f),
        ShopMapPin("shop_phones", "Tech", ShopCategory.PHONES, 112f, -551f),
        ShopMapPin("shop_cafe", "Café", ShopCategory.CAFE, 38f, -498f, isJob = true),
        ShopMapPin("shop_market", "Market", ShopCategory.MARKET, 112f, -498f),
        ShopMapPin("shop_armory", "Armory", ShopCategory.ARMORY, 38f, -395f),
        ShopMapPin("shop_garage", "Garage", ShopCategory.GARAGE, 108f, -345f, isJob = true),
        ShopMapPin("city_hall", "City Hall", ShopCategory.CITY_HALL, 225f, -516f, isJob = true),
        ShopMapPin("transit_hub", "Transit Hub", ShopCategory.GARAGE, 225f, -362f, isJob = true),
        ShopMapPin("logistics_depot", "Depot", ShopCategory.MARKET, 375f, -366f, isJob = true),
        ShopMapPin("shop_armory_west", "Westbridge Armory", ShopCategory.ARMORY, -975f, 92f),
        ShopMapPin("shop_market_old", "Old Bazaar", ShopCategory.MARKET, -365f, -510f),
        ShopMapPin("shop_lake_cafe", "Sapphire Bistro", ShopCategory.CAFE, 535f, -329f),
        ShopMapPin("shop_southport_market", "Southport Market", ShopCategory.MARKET, 1275f, 1291f)
    )

    val INTERACTABLES: List<InteractableItem> = listOf(
        InteractableItem("shop_clothes", InteractType.SHOP_CLOTHES, "Apparel", 38f, 0f, -551f, 6.2f),
        InteractableItem("shop_phones", InteractType.SHOP_PHONES, "Tech Store", 112f, 0f, -551f, 6.2f),
        InteractableItem("shop_cafe", InteractType.SHOP_CAFE, "Café", 38f, 0f, -498f, 6.2f),
        InteractableItem("job_barista", InteractType.JOB_BARISTA, "Barista Job", 38f, 0f, -490f, 5.0f),
        InteractableItem("shop_market", InteractType.SHOP_MARKET, "Market", 112f, 0f, -498f, 6.2f),
        InteractableItem("shop_armory", InteractType.SHOP_ARMORY, "Armory", 38f, 0f, -395f, 6.8f),
        InteractableItem("shop_garage", InteractType.SHOP_GARAGE, "Garage", 108f, 0f, -345f, 7.2f),
        InteractableItem("job_valet", InteractType.JOB_VALET, "Valet Job", 118f, 0f, -356f, 6.0f),
        InteractableItem("city_hall", InteractType.SHOP_CITY_HALL, "City Hall", 225f, 0f, -516f, 7.5f),
        InteractableItem("job_security", InteractType.JOB_SECURITY, "Patrol Job", 213f, 0f, -516f, 6.2f),
        InteractableItem("job_taxi", InteractType.JOB_TAXI, "Taxi Job", 225f, 0f, -362f, 7.5f),
        InteractableItem("job_courier", InteractType.JOB_COURIER, "Courier Job", 375f, 0f, -366f, 8.0f),
        InteractableItem("shop_armory_west", InteractType.SHOP_ARMORY, "Westbridge Armory", -975f, 0f, 92f, 7.0f),
        InteractableItem("shop_market_old", InteractType.SHOP_MARKET, "Old Bazaar", -365f, 0f, -510f, 7.0f),
        InteractableItem("shop_lake_cafe", InteractType.SHOP_CAFE, "Sapphire Bistro", 535f, 0f, -329f, 7.0f),
        InteractableItem("shop_southport_market", InteractType.SHOP_MARKET, "Southport Market", 1275f, 0f, 1291f, 7.0f),
        InteractableItem("overlook_dam", InteractType.OVERLOOK_VIEW, "Crystal Dam", TerrainSystem.DAM_X, TerrainSystem.DAM_CREST_Y, TerrainSystem.DAM_Z, 16.0f),
        InteractableItem("overlook_bay", InteractType.OVERLOOK_VIEW, "Harbor Key Lighthouse", -1515f, 0f, 1580f, 10.0f),
        InteractableItem("overlook_west", InteractType.OVERLOOK_VIEW, "Eagle Overlook", TerrainSystem.SUMMIT_WEST_X, 0f, TerrainSystem.SUMMIT_WEST_Z, 14.0f),
        InteractableItem("overlook_east", InteractType.OVERLOOK_VIEW, "Pinecrest Lookout", TerrainSystem.SUMMIT_EAST_X, 0f, TerrainSystem.SUMMIT_EAST_Z, 14.0f)
    )


    /** (x, z) of every tree: forests, street trees, gardens and countryside. */
    val TREE_POSITIONS: List<Pair<Float, Float>> = buildList {
        val rng = Random(707)
        listOf(-124f, -104f, -46f, -26f).forEach { tx -> listOf(-572f, -548f, -502f, -478f).forEach { tz -> add(tx to tz) } }
        add(22f to -525f); add(128f to -525f); add(75f to -576f); add(75f to -474f)
        val boxes = BUILDINGS.groupBy { ((it.cx + 2000f) / 60f).toInt() * 1000 + ((it.cz + 2000f) / 60f).toInt() }
        fun inBuilding(x: Float, z: Float): Boolean {
            val gx = ((x + 2000f) / 60f).toInt(); val gz = ((z + 2000f) / 60f).toInt()
            for (a in -1..1) for (b in -1..1) boxes[(gx + a) * 1000 + gz + b]?.forEach {
                if (abs(it.cx - x) < it.w / 2 + 2.5f && abs(it.cz - z) < it.d / 2 + 2.5f) return true
            }
            return false
        }
        var z = -1750f
        while (z < 1750f) {
            var x = -1750f
            while (x < 1750f) {
                val tx = x + rng.nextFloat() * 22f; val tz = z + rng.nextFloat() * 22f
                val dens = TerrainSystem.forestDensity(tx, tz)
                val chance = rng.nextFloat()
                x += 28f
                if (chance > dens * 0.82f + 0.035f) continue
                if (tx in -140f..450f && tz in -600f..-150f) continue
                if (TerrainSystem.isAnyWaterBody(tx, tz, 9f) || TerrainSystem.fieldAt(tx, tz) >= 0) continue
                if (TerrainSystem.naturalHeight(tx, tz) > 68f) continue
                val hit = RoadNet.nearest(tx, tz, 18f)
                if (hit != null && hit.dist < hit.halfWidth + 5f) continue
                if (inBuilding(tx, tz)) continue
                add(tx to tz)
            }
            z += 28f
        }
    }

    fun districtAt(x: Float, z: Float): DistrictInfo =
        DISTRICTS.firstOrNull { x >= it.minX && x <= it.maxX && z >= it.minZ && z <= it.maxZ } ?: DISTRICTS.first { it.id == "forest" }

    fun buildColliders(): List<ColliderBox> {
        val list = ArrayList<ColliderBox>(BUILDINGS.size + TREE_POSITIONS.size + 48)
        for (b in BUILDINGS) {
            val hw = b.w * 0.5f; val hd = b.d * 0.5f
            val by = TerrainSystem.groundHeight(b.cx, b.cz).coerceAtLeast(0f)
            list.add(ColliderBox(b.cx - hw, b.cx + hw, b.cz - hd, b.cz + hd, by, by + b.h))
        }
        // Grand Park fountain inside Main City (-75, -525)
        list.add(ColliderBox(-82f, -68f, -532f, -518f, 0f, 2.4f))
        // Roundabout center monument island (-150, -600) — leaves outer 14m..34m driving ring clear!
        list.add(ColliderBox(TerrainSystem.ROUNDABOUT_X - 11f, TerrainSystem.ROUNDABOUT_X + 11f, TerrainSystem.ROUNDABOUT_Z - 11f, TerrainSystem.ROUNDABOUT_Z + 11f, 0f, 8f))
        // Main City Sports Stadium grandstands perimeter (160..290, -290..-160)
        list.add(ColliderBox(172f, 278f, -278f, -264f, 0f, 9f))
        list.add(ColliderBox(172f, 278f, -186f, -172f, 0f, 9f))
        // Forest & mountain cabins anchored to ground
        for (c in FOREST_CABINS) {
            val cy = TerrainSystem.groundHeight(c.x, c.z)
            list.add(ColliderBox(c.x - 6f, c.x + 6f, c.z - 5f, c.z + 5f, cy, cy + 7f))
        }
        // Crystal Dam abutment side barriers & solid lower concrete wall (crest at Y=19.5m remains drivable!)
        list.add(ColliderBox(TerrainSystem.DAM_X - TerrainSystem.DAM_HALF_W, TerrainSystem.DAM_X + TerrainSystem.DAM_HALF_W, TerrainSystem.DAM_Z - 13.5f, TerrainSystem.DAM_Z - 10.5f, 18f, 23f))
        list.add(ColliderBox(TerrainSystem.DAM_X - TerrainSystem.DAM_HALF_W, TerrainSystem.DAM_X + TerrainSystem.DAM_HALF_W, TerrainSystem.DAM_Z + 10.5f, TerrainSystem.DAM_Z + 13.5f, 18f, 23f))
        list.add(ColliderBox(TerrainSystem.DAM_X - TerrainSystem.DAM_HALF_W, TerrainSystem.DAM_X + TerrainSystem.DAM_HALF_W, TerrainSystem.DAM_Z - 12f, TerrainSystem.DAM_Z + 12f, 0f, 17.5f))
        for (p in PONDS) {
            val r = p.radius * 0.72f
            val py = TerrainSystem.rawTerrainHeight(p.cx, p.cz).coerceAtLeast(0f)
            list.add(ColliderBox(p.cx - r, p.cx + r, p.cz - r, p.cz + r, -2f, py + 3.0f))
        }
        // only trees beside roads need collision; deep forest stays cheap
        for ((tx, tz) in TREE_POSITIONS) {
            if (RoadNet.nearest(tx, tz, 34f) == null) continue
            val ty = TerrainSystem.groundHeight(tx, tz)
            list.add(ColliderBox(tx - 0.65f, tx + 0.65f, tz - 0.65f, tz + 0.65f, ty, ty + 5.5f))
        }
        // Outer world ocean borders at +/- 1760m
        list.add(ColliderBox(1760f, 1840f, -1840f, 1840f, -10f, 160f))
        list.add(ColliderBox(-1840f, -1760f, -1840f, 1840f, -10f, 160f))
        list.add(ColliderBox(-1840f, 1840f, -1840f, -1760f, -10f, 160f))
        list.add(ColliderBox(-1840f, 1840f, 1760f, 1840f, -10f, 160f))
        return list
    }

}
