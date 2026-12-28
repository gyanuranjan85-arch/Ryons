package com.example.game.world

import com.example.game.engine.GlMesh
import com.example.game.engine.MeshBuilder
import com.example.game.engine.ProceduralTextures
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class TexturedChunk(
    val mesh: GlMesh,
    val textureId: Int,
    val specPower: Float = 0.20f,
    val windowGlow: Float = 0f,
    val maxDist: Float = 560f,
    val alwaysDraw: Boolean = false,
    val castsShadow: Boolean = true
)

data class StreetLightPos(val x: Float, val y: Float, val z: Float)
data class TrafficSignalPos(
    val x: Float,
    val y: Float,
    val z: Float,
    val axisNS: Boolean,
    val faceSign: Float
)

class CityGeometry(
    val chunks: List<TexturedChunk>,
    val waterMesh: GlMesh,
    val parkPondMesh: GlMesh,
    val streetLights: List<StreetLightPos>,
    val trafficSignals: List<TrafficSignalPos>
) {
    fun release() {
        chunks.forEach { it.mesh.release() }
        waterMesh.release()
        parkPondMesh.release()
    }
}

/**
 * High-detail 3,600 m × 3,600 m (12.96 km²) RYONS world geometry builder.
 * Builds surrounding ocean, irregular coastline & beaches, West -> East Grand Silver River
 * with 4 bridges, Southport Peninsula + 2 bridges, Harbor Key Offshore Island + bridge,
 * Crystal Dam & Reservoir, Sapphire & Crystal Lakes, Main City Roundabout & Stadium,
 * Skyline Flyover, Mountain Pass & Tunnels, Villages, Farmlands & Forests in 7×7 spatial chunks.
 */
object CityMeshBuilder {
    fun build(tex: ProceduralTextures): CityGeometry {
        val chunks = mutableListOf<TexturedChunk>()
        // Shops and pavement furniture first, while the heap is still empty.
        StreetBuilder.build { solid, signs ->
            if (solid.vertexCount > 0) chunks.add(TexturedChunk(solid.build(), tex.white, specPower = 0.30f, maxDist = 190f))
            if (signs.vertexCount > 0) chunks.add(TexturedChunk(signs.build(), tex.signs, specPower = 0.20f, maxDist = 190f, castsShadow = false))
        }
        val lightPositions = mutableListOf<StreetLightPos>()
        val signals = mutableListOf<TrafficSignalPos>()
        val grassBuilder = MeshBuilder(2048)
        val soilBuilder = MeshBuilder(4096)
        val asphaltBuilder = MeshBuilder(32768)
        val sidewalkBuilder = MeshBuilder(16384)
        val plazaBuilder = MeshBuilder(1024)
        val marbleBuilder = MeshBuilder(1024)
        val woodBuilder = MeshBuilder(4096)
        val markingsBuilder = MeshBuilder(16384)
        val bridgeBuilder = MeshBuilder(8192)
        val landmarksBuilder = MeshBuilder(8192)
        val propsBuilder = MeshBuilder(8192)

        buildTerrain(tex, chunks)
        buildRoads(asphaltBuilder, soilBuilder, sidewalkBuilder, markingsBuilder, bridgeBuilder)
        buildStreetFurniture(propsBuilder, woodBuilder, lightPositions)

        grassBuilder.flatGroundQuad(-138f, -12f, -588f, -462f, CityLayout.Y_PLAZA - 0.01f, 16f, 16f, 0xFF9AC282.toInt())
        plazaBuilder.flatGroundQuad(12f, 138f, -588f, -462f, CityLayout.Y_PLAZA, 24f, 24f, 0xFFF0EDE5.toInt())
        marbleBuilder.flatGroundQuad(162f, 288f, -588f, -462f, CityLayout.Y_PLAZA, 20f, 20f, 0xFFECEAE4.toInt())
        buildMainCityStadium(grassBuilder, soilBuilder, landmarksBuilder)
        buildCentralRoundabout(asphaltBuilder, plazaBuilder, landmarksBuilder)

        for ((ix, iz) in CityLayout.SIGNAL_INTERSECTIONS) {
            for (stripe in -5..5 step 2) {
                val off = stripe * 1.15f
                for (side in floatArrayOf(-9.4f, 9.4f)) {
                    markingsBuilder.flatGroundQuad(ix + off - 0.35f, ix + off + 0.35f, iz + side - 1.2f, iz + side + 1.2f, TerrainSystem.groundHeight(ix, iz + side) + 0.09f, 1f, 1f, 0xFFF0EEEA.toInt())
                    markingsBuilder.flatGroundQuad(ix + side - 1.2f, ix + side + 1.2f, iz + off - 0.35f, iz + off + 0.35f, TerrainSystem.groundHeight(ix + side, iz) + 0.09f, 1f, 1f, 0xFFF0EEEA.toInt())
                }
            }
            buildTrafficSignal(markingsBuilder, ix + 9.4f, iz + 9.4f, -1f, 0f)
            signals.add(TrafficSignalPos(ix + 5.6f, 5.75f, iz + 9.4f, axisNS = true, faceSign = 1f))
            buildTrafficSignal(markingsBuilder, ix - 9.4f, iz - 9.4f, 0f, 1f)
            signals.add(TrafficSignalPos(ix - 9.4f, 5.75f, iz - 5.6f, axisNS = false, faceSign = -1f))
        }

        buildCrystalDam(landmarksBuilder, asphaltBuilder)
        buildDockyard(landmarksBuilder)
        buildFieldFences(woodBuilder)
        buildFuelStationCanopy(landmarksBuilder, 108f, -338f)
        buildFuelStationCanopy(landmarksBuilder, -78f, -720f)
        buildFuelStationCanopy(landmarksBuilder, -1125f, 320f)
        buildFuelStationCanopy(landmarksBuilder, 1125f, 930f)
        buildForestCabinsAndRangerTower(woodBuilder, landmarksBuilder)
        buildWaterfrontDocksAndLighthouse(woodBuilder, propsBuilder)
        val treeChunks = buildTrees()

        val glassChunks = HashMap<Int, MeshBuilder>()
        val commChunks = HashMap<Int, MeshBuilder>()
        val aptChunks = HashMap<Int, MeshBuilder>()
        val houseChunks = HashMap<Int, MeshBuilder>()
        val whChunks = HashMap<Int, MeshBuilder>()
        val trimChunks = HashMap<Int, MeshBuilder>()
        fun bucket(x: Float, z: Float): Int {
            val gx = ((x + 1800f) / 450f).toInt().coerceIn(0, 7)
            val gz = ((z + 1800f) / 450f).toInt().coerceIn(0, 7)
            return gz * 8 + gx
        }
        fun mbOf(m: HashMap<Int, MeshBuilder>, k: Int) = m.getOrPut(k) { MeshBuilder(768) }
        for (b in CityLayout.BUILDINGS) {
            val key = bucket(b.cx, b.cz)
            val trim = mbOf(trimChunks, key)
            val gy = TerrainSystem.rawTerrainHeight(b.cx, b.cz).coerceAtLeast(0f)
            val lift = if (gy > 0.3f) gy - 0.3f else 0f
            val targets = listOf(trim, mbOf(commChunks, key), mbOf(glassChunks, key), mbOf(aptChunks, key), mbOf(houseChunks, key), mbOf(whChunks, key))
            targets.forEach { it.offsetY = lift }
            when (b.style) {
                CityLayout.BuildingStyle.HOLLOW_SHOP -> buildHollowShowcaseShop(b, mbOf(commChunks, key), marbleBuilder, woodBuilder, trim)
                CityLayout.BuildingStyle.GLASS_TOWER -> buildSkyscraper(b, mbOf(glassChunks, key), trim)
                CityLayout.BuildingStyle.MODERN_COMMERCIAL -> buildCommercial(b, mbOf(commChunks, key), trim)
                CityLayout.BuildingStyle.APARTMENT_BRICK -> buildApartment(b, mbOf(aptChunks, key), trim)
                CityLayout.BuildingStyle.OLD_TOWN_HOUSE -> buildOldTownHouse(b, mbOf(aptChunks, key), trim)
                CityLayout.BuildingStyle.RESIDENTIAL_HOUSE -> buildHouse(b, mbOf(houseChunks, key), trim)
                CityLayout.BuildingStyle.VILLA -> buildVilla(b, mbOf(houseChunks, key), trim)
                CityLayout.BuildingStyle.WAREHOUSE -> buildWarehouse(b, mbOf(whChunks, key), trim)
                CityLayout.BuildingStyle.FACTORY -> buildFactory(b, mbOf(whChunks, key), trim)
                CityLayout.BuildingStyle.HOSPITAL -> buildHospital(b, mbOf(commChunks, key), trim)
                CityLayout.BuildingStyle.POLICE_STATION -> buildPoliceStation(b, mbOf(commChunks, key), trim)
                CityLayout.BuildingStyle.FIRE_STATION -> buildFireStation(b, mbOf(aptChunks, key), trim)
                CityLayout.BuildingStyle.BANK -> buildBank(b, mbOf(glassChunks, key), trim)
                CityLayout.BuildingStyle.UNIVERSITY -> buildUniversity(b, mbOf(commChunks, key), trim)
                CityLayout.BuildingStyle.MALL -> buildMall(b, mbOf(glassChunks, key), trim)
                CityLayout.BuildingStyle.HOTEL -> buildSkyscraper(b, mbOf(glassChunks, key), trim)
                CityLayout.BuildingStyle.BARN -> buildBarn(b, mbOf(houseChunks, key), trim)
                CityLayout.BuildingStyle.RURAL_SCHOOL -> buildHouse(b, mbOf(houseChunks, key), trim)
                CityLayout.BuildingStyle.CLOCK_TOWER -> buildClockTower(b, mbOf(aptChunks, key), trim)
                CityLayout.BuildingStyle.POWER_STATION -> buildPowerStation(b, mbOf(whChunks, key), trim)
            }
        }

        // === 5. GRAND PARK, STREETLAMPS & BILLBOARDS ===
        buildGrandPark(plazaBuilder, marbleBuilder, woodBuilder, propsBuilder)
        buildBillboard(propsBuilder, 130f, -622f, 0xFF4FB0C6.toInt())
        buildBillboard(propsBuilder, -188f, -430f, 0xFFE2B86A.toInt())
        buildBillboard(propsBuilder, 315f, -720f, 0xFFE06D5D.toInt())

        chunks.add(TexturedChunk(grassBuilder.build(), tex.grass, specPower = 0.08f, maxDist = 3600f, alwaysDraw = true, castsShadow = false))
        chunks.add(TexturedChunk(soilBuilder.build(), tex.soil, specPower = 0.12f, maxDist = 3600f, alwaysDraw = true, castsShadow = false))
        chunks.add(TexturedChunk(asphaltBuilder.build(), tex.asphalt, specPower = 0.10f, maxDist = 3600f, alwaysDraw = true, castsShadow = false))
        chunks.add(TexturedChunk(sidewalkBuilder.build(), tex.sidewalk, specPower = 0.18f, maxDist = 3600f, alwaysDraw = true, castsShadow = false))
        chunks.add(TexturedChunk(plazaBuilder.build(), tex.plazaStone, specPower = 0.24f, maxDist = 1800f, alwaysDraw = true, castsShadow = false))
        chunks.add(TexturedChunk(marbleBuilder.build(), tex.marbleFloor, specPower = 0.85f, maxDist = 1200f, alwaysDraw = true, castsShadow = false))
        chunks.add(TexturedChunk(woodBuilder.build(), tex.woodFloor, specPower = 0.22f, maxDist = 1600f, alwaysDraw = true, castsShadow = true))
        chunks.add(TexturedChunk(markingsBuilder.build(), tex.white, specPower = 0.18f, maxDist = 1400f, alwaysDraw = true, castsShadow = false))
        chunks.add(TexturedChunk(bridgeBuilder.build(), tex.sidewalk, specPower = 0.24f, maxDist = 2200f, alwaysDraw = true, castsShadow = true))
        chunks.add(TexturedChunk(landmarksBuilder.build(), tex.sidewalk, specPower = 0.30f, maxDist = 2400f, alwaysDraw = true, castsShadow = true))
        treeChunks.values.forEach { chunks.add(TexturedChunk(it.build(), tex.white, specPower = 0.08f, maxDist = 620f)) }
        chunks.add(TexturedChunk(propsBuilder.build(), tex.white, specPower = 0.45f, maxDist = 580f, castsShadow = true))

        glassChunks.values.forEach { chunks.add(TexturedChunk(it.build(), tex.glassTower, specPower = 1.0f, windowGlow = 0.96f, maxDist = 720f)) }
        commChunks.values.forEach { chunks.add(TexturedChunk(it.build(), tex.modernCommercial, specPower = 0.42f, windowGlow = 0.82f, maxDist = 580f)) }
        aptChunks.values.forEach { chunks.add(TexturedChunk(it.build(), tex.apartmentBrick, specPower = 0.20f, windowGlow = 0.84f, maxDist = 520f)) }
        houseChunks.values.forEach { chunks.add(TexturedChunk(it.build(), tex.houseStucco, specPower = 0.16f, windowGlow = 0.80f, maxDist = 460f)) }
        whChunks.values.forEach { chunks.add(TexturedChunk(it.build(), tex.warehouseMetal, specPower = 0.72f, windowGlow = 0.48f, maxDist = 540f)) }
        trimChunks.values.forEach { chunks.add(TexturedChunk(it.build(), tex.white, specPower = 0.34f, maxDist = 580f)) }

        // === 6. REAL OCEAN, CENTRAL WEST->EAST GRAND RIVER, LAKES & RESERVOIR ===
        val water = buildWaterMesh()
        val ponds = MeshBuilder(256)
        for (p in CityLayout.PONDS) ponds.disc(p.cx, -0.08f, p.cz, p.radius, 24, 0xFF730000.toInt())
        return CityGeometry(
            chunks = chunks,
            waterMesh = water.build(),
            parkPondMesh = ponds.build(),
            streetLights = lightPositions,
            trafficSignals = signals
        )
    }

    /**
     * Water surfaces as a grid so each vertex knows how deep it is (stored in the red channel:
     * 0 at the shore, 1 in deep water). The water shader turns that into colour, foam and alpha.
     */
    private fun buildWaterMesh(): MeshBuilder {
        val m = MeshBuilder(32000)
        val seaDepth = { x: Float, z: Float -> (-TerrainSystem.waterDistance(x, z) / 34f).coerceIn(0f, 1f) }
        val block = 96f
        val cell = 16f
        var bz = TerrainSystem.MIN_COORD
        while (bz < TerrainSystem.MAX_COORD) {
            var bx = TerrainSystem.MIN_COORD
            while (bx < TerrainSystem.MAX_COORD) {
                var allDeep = true
                var anyWater = false
                for (j in 0..6) for (i in 0..6) {
                    val d = TerrainSystem.waterDistance(bx + i * cell, bz + j * cell)
                    if (d > -40f) allDeep = false
                    if (d < 10f) anyWater = true
                }
                val x1 = minOf(bx + block, TerrainSystem.MAX_COORD)
                val z1 = minOf(bz + block, TerrainSystem.MAX_COORD)
                if (allDeep) {
                    waterQuad(m, bx, bz, x1, z1, TerrainSystem.SEA_Y, 1f, 1f, 1f, 1f)
                } else if (anyWater) {
                    var z = bz
                    while (z < z1) {
                        var x = bx
                        while (x < x1) {
                            val xb = minOf(x + cell, x1); val zb = minOf(z + cell, z1)
                            if (minOf(
                                    TerrainSystem.waterDistance(x, z), TerrainSystem.waterDistance(xb, z),
                                    TerrainSystem.waterDistance(x, zb), TerrainSystem.waterDistance(xb, zb)
                                ) < 10f
                            ) {
                                waterQuad(m, x, z, xb, zb, TerrainSystem.SEA_Y, seaDepth(x, z), seaDepth(xb, z), seaDepth(xb, zb), seaDepth(x, zb))
                            }
                            x += cell
                        }
                        z += cell
                    }
                }
                bx += block
            }
            bz += block
        }
        // Open ocean beyond the playable square.
        val lo = TerrainSystem.MIN_COORD; val hi = TerrainSystem.MAX_COORD; val far = 2800f
        waterQuad(m, -far, -far, far, lo, TerrainSystem.SEA_Y, 1f, 1f, 1f, 1f)
        waterQuad(m, -far, hi, far, far, TerrainSystem.SEA_Y, 1f, 1f, 1f, 1f)
        waterQuad(m, -far, lo, lo, hi, TerrainSystem.SEA_Y, 1f, 1f, 1f, 1f)
        waterQuad(m, hi, lo, far, hi, TerrainSystem.SEA_Y, 1f, 1f, 1f, 1f)

        lake(m, TerrainSystem.RESERVOIR_CENTER_X, TerrainSystem.RESERVOIR_WATER_Y, TerrainSystem.RESERVOIR_CENTER_Z, TerrainSystem.RESERVOIR_RX + 8f, TerrainSystem.RESERVOIR_RZ + 8f)
        lake(m, TerrainSystem.ALPINE_LAKE_X, TerrainSystem.ALPINE_LAKE_Y, TerrainSystem.ALPINE_LAKE_Z, TerrainSystem.ALPINE_LAKE_R + 8f, TerrainSystem.ALPINE_LAKE_R * 0.8f + 8f)
        lake(m, TerrainSystem.RIDGEVIEW_LAKE_X, TerrainSystem.RIDGEVIEW_LAKE_Y, TerrainSystem.RIDGEVIEW_LAKE_Z, TerrainSystem.RIDGEVIEW_LAKE_R + 7f, TerrainSystem.RIDGEVIEW_LAKE_R * 0.9f + 7f)
        return m
    }

    private fun waterQuad(m: MeshBuilder, x0: Float, z0: Float, x1: Float, z1: Float, y: Float, d00: Float, d10: Float, d11: Float, d01: Float) {
        fun v(x: Float, z: Float, d: Float) = m.vertex(x, y, z, 0f, 1f, 0f, 0f, 0f, d, 0f, 0f)
        v(x0, z0, d00); v(x1, z1, d11); v(x1, z0, d10)
        v(x0, z0, d00); v(x0, z1, d01); v(x1, z1, d11)
    }

    /** Elliptical lake: shallow ring at the rim, deep centre. */
    private fun lake(m: MeshBuilder, cx: Float, y: Float, cz: Float, rx: Float, rz: Float) {
        fun v(a: Float, k: Float, d: Float) =
            m.vertex(cx + cos(a) * rx * k, y, cz + sin(a) * rz * k, 0f, 1f, 0f, 0f, 0f, d, 0f, 0f)
        for (i in 0 until 48) {
            val a0 = i / 48f * 6.2831855f; val a1 = (i + 1) / 48f * 6.2831855f
            v(a0, 0f, 1f); v(a1, 0.65f, 0.8f); v(a0, 0.65f, 0.8f)
            v(a0, 0.65f, 0.8f); v(a1, 0.65f, 0.8f); v(a1, 1f, 0f)
            v(a0, 0.65f, 0.8f); v(a1, 1f, 0f); v(a0, 1f, 0f)
        }
    }

    /** One continuous 22.5 m height-field over the whole map, split into 8x8 chunks. */
    private fun buildTerrain(tex: ProceduralTextures, chunks: MutableList<TexturedChunk>) {
        val cells = 160
        val step = 22.5f
        val n = cells + 1
        // Keep the ground above the water wherever people can walk (they are stopped 1.5 m out).
        fun heightAt(x: Float, z: Float): Float {
            val raw = TerrainSystem.rawTerrainHeight(x, z)
            return if (TerrainSystem.waterDistance(x, z) > -3f) maxOf(raw, -0.45f) else raw
        }
        val h = FloatArray(n * n) { heightAt(-1800f + (it % n) * step, -1800f + (it / n) * step) }
        val urban = setOf("commercial", "downtown", "government", "residential")
        for (cz in 0 until 8) for (cx in 0 until 8) {
            val grass = MeshBuilder(2400)
            val rock = MeshBuilder(256)
            val soil = MeshBuilder(256)
            val pave = MeshBuilder(256)
            for (j in cz * 20 until (cz + 1) * 20) for (i in cx * 20 until (cx + 1) * 20) {
                val x0 = -1800f + i * step; val x1 = x0 + step
                val z0 = -1800f + j * step; val z1 = z0 + step
                val h00 = h[j * n + i]; val h10 = h[j * n + i + 1]
                val h01 = h[(j + 1) * n + i]; val h11 = h[(j + 1) * n + i + 1]
                if (h00 < -3f && h10 < -3f && h01 < -3f && h11 < -3f) continue
                fun tri(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, qx: Float, qy: Float, qz: Float) {
                    var nx = (by - ay) * (qz - az) - (bz - az) * (qy - ay)
                    var ny = (bz - az) * (qx - ax) - (bx - ax) * (qz - az)
                    var nz = (bx - ax) * (qy - ay) - (by - ay) * (qx - ax)
                    val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                    val s = if (ny < 0f) -1f / l else 1f / l
                    nx *= s; ny *= s; nz *= s
                    val mx = (ax + bx + qx) / 3f; val mz = (az + bz + qz) / 3f; val my = (ay + by + qy) / 3f
                    var c = TerrainSystem.surfaceColor(mx, mz, my, ny)
                    val paved = my < 1f && CityLayout.DISTRICTS.any { it.id in urban && mx >= it.minX && mx <= it.maxX && mz >= it.minZ && mz <= it.maxZ }
                    if (paved) c = 0xFFB9BCB6.toInt()
                    val target = when {
                        paved -> pave
                        ny < 0.8f || my > 70f -> rock
                        (my < 1.2f && TerrainSystem.waterDistance(mx, mz) < 12f) || TerrainSystem.fieldAt(mx, mz) >= 0 -> soil
                        else -> grass
                    }
                    target.tri(ax, ay, az, ax / 12f, az / 12f, bx, by, bz, bx / 12f, bz / 12f, qx, qy, qz, qx / 12f, qz / 12f,
                        nx, ny, nz, MeshBuilder.red(c), MeshBuilder.green(c), MeshBuilder.blue(c))
                }
                // Cells crossing a shoreline are split finer so beaches and river banks follow the water.
                var wLo = Float.MAX_VALUE; var wHi = -Float.MAX_VALUE
                for (v in 0..2) for (u in 0..2) {
                    val w = TerrainSystem.waterDistance(x0 + u * step * 0.5f, z0 + v * step * 0.5f)
                    if (w < wLo) wLo = w
                    if (w > wHi) wHi = w
                }
                if (wLo < -3f && wHi > -3f) {
                    val parts = 5
                    val sub = step / parts
                    val hs = FloatArray((parts + 1) * (parts + 1)) {
                        heightAt(x0 + (it % (parts + 1)) * sub, z0 + (it / (parts + 1)) * sub)
                    }
                    for (v in 0 until parts) for (u in 0 until parts) {
                        val ax = x0 + u * sub; val az = z0 + v * sub
                        val bx = ax + sub; val bz = az + sub
                        val a00 = hs[v * (parts + 1) + u]; val a10 = hs[v * (parts + 1) + u + 1]
                        val a01 = hs[(v + 1) * (parts + 1) + u]; val a11 = hs[(v + 1) * (parts + 1) + u + 1]
                        tri(ax, a00, az, ax, a01, bz, bx, a11, bz)
                        tri(ax, a00, az, bx, a11, bz, bx, a10, az)
                    }
                } else {
                    tri(x0, h00, z0, x0, h01, z1, x1, h11, z1)
                    tri(x0, h00, z0, x1, h11, z1, x1, h10, z0)
                }
            }
            fun add(m: MeshBuilder, t: Int, spec: Float) {
                if (m.vertexCount > 0) chunks.add(TexturedChunk(m.build(), t, specPower = spec, maxDist = 3600f, alwaysDraw = true, castsShadow = false))
            }
            add(grass, tex.grass, 0.08f)
            add(rock, tex.rock, 0.16f)
            add(soil, tex.soil, 0.12f)
            add(pave, tex.sidewalk, 0.18f)
        }
    }

    private fun strip(m: MeshBuilder, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
                      nx: Float, nz: Float, from: Float, to: Float, yFrom: Float, yTo: Float, color: Int) {
        val len = hypot(bx - ax, bz - az)
        m.quad(
            ax + nx * from, ay + yFrom, az + nz * from, 0f, 0f,
            ax + nx * to, ay + yTo, az + nz * to, 1.6f, 0f,
            bx + nx * to, by + yTo, bz + nz * to, 1.6f, len / 8f,
            bx + nx * from, by + yFrom, bz + nz * from, 0f, len / 8f,
            MeshBuilder.red(color), MeshBuilder.green(color), MeshBuilder.blue(color)
        )
    }

    private fun buildRoads(asphalt: MeshBuilder, soil: MeshBuilder, walk: MeshBuilder, marks: MeshBuilder, bridge: MeshBuilder) {
        val nodes = RoadNet.nodes
        for ((index, e) in RoadNet.edges.withIndex()) {
            val a = nodes[e.a]; val b = nodes[e.b]
            val len = e.length.coerceAtLeast(0.1f)
            val dx = (b.x - a.x) / len; val dz = (b.z - a.z) / len
            val nx = -dz; val nz = dx
            val hw = e.halfWidth
            val rural = e.tier == CityLayout.RoadTier.RURAL && !e.bridge
            val surface = if (rural) soil else asphalt
            val col = if (rural) 0xFF9C8B72.toInt() else 0xFFD8DAE0.toInt()
            val lift = 0.01f * (4 - e.tier.ordinal)
            strip(surface, a.x, a.y + lift, a.z, b.x, b.y + lift, b.z, nx, nz, -hw, hw, 0f, 0f, col)

            val paint = 0xFFF2C249.toInt()
            if (!rural) {
                val mx0 = a.x + dx * len * 0.2f; val mz0 = a.z + dz * len * 0.2f
                val mx1 = a.x + dx * len * 0.7f; val mz1 = a.z + dz * len * 0.7f
                val y0 = a.y + (b.y - a.y) * 0.2f + 0.08f; val y1 = a.y + (b.y - a.y) * 0.7f + 0.08f
                strip(marks, mx0, y0, mz0, mx1, y1, mz1, nx, nz, -0.14f, 0.14f, 0f, 0f, paint)
                if (e.tier == CityLayout.RoadTier.HIGHWAY) for (side in floatArrayOf(-hw + 0.7f, hw - 0.7f)) {
                    strip(marks, a.x, a.y + 0.08f, a.z, b.x, b.y + 0.08f, b.z, nx, nz, side - 0.1f, side + 0.1f, 0f, 0f, 0xFFF0EEEA.toInt())
                }
            }
            for (side in floatArrayOf(-1f, 1f)) {
                val sx = nx * side; val sz = nz * side
                if (e.bridge) {
                    val concrete = 0xFFB4B8BC.toInt()
                    // parapet wall and deck fascia, both windings
                    for (flip in floatArrayOf(0f, 0.3f)) {
                        val off = hw + 0.2f + flip
                        val px = sx * off; val pz = sz * off
                        val r = MeshBuilder.red(concrete); val g = MeshBuilder.green(concrete); val bl = MeshBuilder.blue(concrete)
                        bridge.quad(a.x + px, a.y - 1.2f, a.z + pz, 0f, 0f, a.x + px, a.y + 1.1f, a.z + pz, 0f, 1f,
                            b.x + px, b.y + 1.1f, b.z + pz, 2f, 1f, b.x + px, b.y - 1.2f, b.z + pz, 2f, 0f, r, g, bl)
                        bridge.quad(b.x + px, b.y - 1.2f, b.z + pz, 2f, 0f, b.x + px, b.y + 1.1f, b.z + pz, 2f, 1f,
                            a.x + px, a.y + 1.1f, a.z + pz, 0f, 1f, a.x + px, a.y - 1.2f, a.z + pz, 0f, 0f, r, g, bl)
                    }
                    continue
                }
                val mx = (a.x + b.x) / 2f + sx * (hw + 2f); val mz = (a.z + b.z) / 2f + sz * (hw + 2f)
                val crossing = RoadNet.nearest(mx, mz, 9f)?.let { it.edge !== e && it.dist < it.halfWidth } == true
                if (crossing) continue
                if (e.urban) {
                    strip(walk, a.x, a.y, a.z, b.x, b.y, b.z, sx, sz, hw, hw + CityLayout.SIDEWALK_WIDTH, 0.22f, 0.22f, 0xFFE6E3DC.toInt())
                    strip(walk, a.x, a.y, a.z, b.x, b.y, b.z, sx, sz, hw + CityLayout.SIDEWALK_WIDTH, hw + CityLayout.SIDEWALK_WIDTH + 1.5f, 0.22f, -0.7f, 0xFFB8B4AC.toInt())
                } else {
                    strip(soil, a.x, a.y, a.z, b.x, b.y, b.z, sx, sz, hw, hw + 3.5f, 0f, -0.75f, 0xFF9A8D74.toInt())
                    // guard rail above steep drops
                    if (TerrainSystem.naturalHeight(mx + sx * 14f, mz + sz * 14f) < (a.y + b.y) / 2f - 4f) {
                        strip(bridge, a.x, a.y, a.z, b.x, b.y, b.z, sx, sz, hw + 0.6f, hw + 0.9f, 0.9f, 0.9f, 0xFFD8DCE0.toInt())
                        bridge.box(a.x + sx * (hw + 0.75f), a.y + 0.45f, a.z + sz * (hw + 0.75f), 0.3f, 0.9f, 0.3f, 0xFF8A9098.toInt())
                    }
                }
            }
            if (e.bridge && index % 3 == 0) {
                val cx = (a.x + b.x) / 2f; val cz = (a.z + b.z) / 2f
                val top = (a.y + b.y) / 2f - 0.2f
                bridge.cylinder(cx, -3.6f, cz, 2.2f, 2.2f, top + 3.6f, 8, 0xFF8D949B.toInt())
            }
        }
        // round off joints and junctions so bends have no gaps
        for (node in nodes) {
            val widest = node.links.maxByOrNull { it.halfWidth } ?: continue
            val bend = node.links.size != 2 || run {
                val p = nodes[node.links[0].let { if (nodes[it.a] === node) it.b else it.a }]
                val q = nodes[node.links[1].let { if (nodes[it.a] === node) it.b else it.a }]
                val ux = p.x - node.x; val uz = p.z - node.z; val vx = q.x - node.x; val vz = q.z - node.z
                (ux * vx + uz * vz) / (hypot(ux, uz) * hypot(vx, vz)).coerceAtLeast(0.1f) > -0.995f
            }
            if (!bend) continue
            val rural = node.links.all { it.tier == CityLayout.RoadTier.RURAL && !it.bridge }
            (if (rural) soil else asphalt).disc(node.x, node.y + 0.005f, node.z, widest.halfWidth, 12,
                if (rural) 0xFF9C8B72.toInt() else 0xFFD8DAE0.toInt())
        }
        // suspension towers and cables on the Grand Central Bridge
        val cz = TerrainSystem.riverCenterZ(-150f)
        val half = TerrainSystem.riverHalfWidth(-150f)
        val tower = 0xFFC8553C.toInt()
        for (tz in floatArrayOf(cz - half * 0.55f, cz + half * 0.55f)) {
            for (x in floatArrayOf(-162f, -138f)) bridge.box(x, 16f, tz, 2.4f, 38f, 3f, tower)
            bridge.box(-150f, 33f, tz, 26f, 2f, 2.4f, tower)
            for (s in floatArrayOf(-1f, 1f)) for (x in floatArrayOf(-161.6f, -138.4f)) {
                strip(bridge, x, 33f, tz, x, 3f, tz + s * half * 0.45f, 1f, 0f, -0.2f, 0.2f, 0f, 0f, tower)
            }
        }
    }

    /** Lamps, benches, bins, bus stops, utility poles and a highway toll gantry. */
    private fun buildStreetFurniture(props: MeshBuilder, wood: MeshBuilder, lights: MutableList<StreetLightPos>) {
        val nodes = RoadNet.nodes
        for ((i, e) in RoadNet.edges.withIndex()) {
            if (e.bridge) continue
            val a = nodes[e.a]; val b = nodes[e.b]
            val len = e.length.coerceAtLeast(0.1f)
            val nx = -(b.z - a.z) / len; val nz = (b.x - a.x) / len
            val side = if (i % 2 == 0) 1f else -1f
            val off = e.halfWidth + 1.4f
            val x = a.x + nx * off * side; val z = a.z + nz * off * side
            val other = RoadNet.nearest(x, z, 12f)
            if (other != null && other.dist < other.halfWidth) continue
            if (e.urban && i % 3 == 0 && lights.size < 320) {
                buildStreetLamp(props, x, a.y, z, if (nx * side > 0f) -1f else 1f)
                lights.add(StreetLightPos(x - (if (nx * side > 0f) 1.4f else -1.4f), a.y + 6.2f, z))
            } else if (e.urban && i % 11 == 1) {
                wood.box(x, a.y + 0.65f, z, 1.0f, 0.55f, 2.6f, 0xFF8C6242.toInt())
                props.cylinder(x, a.y + 0.2f, z + 2.4f, 0.4f, 0.45f, 1.1f, 6, 0xFF2F4A3C.toInt())
            } else if (e.urban && i % 37 == 5) {
                props.box(x, a.y + 2.9f, z, 2.2f, 0.18f, 4.6f, 0xFF285872.toInt())
                props.box(x, a.y + 1.5f, z - 2.1f, 0.18f, 2.7f, 0.18f, 0xFF3E4A56.toInt())
                props.box(x, a.y + 1.5f, z + 2.1f, 0.18f, 2.7f, 0.18f, 0xFF3E4A56.toInt())
            } else if (!e.urban && i % 4 == 0) {
                props.cylinder(x + nx * side * 4f, a.y - 0.5f, z + nz * side * 4f, 0.2f, 0.14f, 8.5f, 5, 0xFF6B5138.toInt())
                props.box(x + nx * side * 4f, a.y + 7.5f, z + nz * side * 4f, 2.2f, 0.14f, 0.14f, 0xFF4A3828.toInt())
            }
        }
        RoadNet.nearest(-133f, 430f, 30f)?.let { hit ->
            val x = -137f; val z = 430f; val y = hit.y
            props.box(x, y + 6.8f, z, 26f, 1.6f, 5f, 0xFFECEAE4.toInt())
            props.box(x - 11.6f, y + 3.2f, z, 1.4f, 6.4f, 3f, 0xFFD8DCE0.toInt())
            props.box(x + 11.6f, y + 3.2f, z, 1.4f, 6.4f, 3f, 0xFFD8DCE0.toInt())
        }
    }

    private fun buildDockyard(b: MeshBuilder) {
        val colors = intArrayOf(0xFFB8342E.toInt(), 0xFF285898.toInt(), 0xFFD8942E.toInt(), 0xFF2C6E4A.toInt(), 0xFF6B747E.toInt())
        val rng = Random(404)
        for (row in 0..3) for (col in 0..4) {
            for (s in 0 until 1 + rng.nextInt(3)) {
                b.box(960f + col * 36f, 1.6f + s * 3.1f, 1400f + row * 24f, 14f, 3.0f, 6.2f, colors[(row + col + s) % colors.size])
            }
        }
        for (cx in floatArrayOf(990f, 1090f)) {
            b.box(cx - 14f, 16f, 1520f, 2.2f, 32f, 2.2f, 0xFFD8A02C.toInt())
            b.box(cx + 14f, 16f, 1520f, 2.2f, 32f, 2.2f, 0xFFD8A02C.toInt())
            b.box(cx, 31f, 1520f, 44f, 2.8f, 3.2f, 0xFFD8A02C.toInt())
        }
    }

    private fun buildFieldFences(wood: MeshBuilder) {
        for (f in TerrainSystem.FIELDS) {
            val corners = arrayOf(f[0] to f[1], f[2] to f[1], f[2] to f[3], f[0] to f[3])
            for (c in 0..3) {
                val (ax, az) = corners[c]; val (bx, bz) = corners[(c + 1) % 4]
                val posts = (hypot(bx - ax, bz - az) / 10f).toInt()
                for (i in 0 until posts) {
                    val x = ax + (bx - ax) * i / posts; val z = az + (bz - az) * i / posts
                    val road = RoadNet.nearest(x, z, 10f)
                    if (road != null) continue
                    wood.box(x, TerrainSystem.rawTerrainHeight(x, z) + 0.6f, z, 0.25f, 1.3f, 0.25f, 0xFF7D5A3C.toInt())
                }
            }
        }
    }

    /** Pines, broadleaves, poplars and palms with trunks, layered crowns and leaf sprays. */
    private fun buildTrees(): HashMap<Int, MeshBuilder> {
        val rng = Random(515)
        val out = HashMap<Int, MeshBuilder>()
        val pines = intArrayOf(0xFF2F5E3A.toInt(), 0xFF396B42.toInt(), 0xFF285033.toInt())
        val leaves = intArrayOf(0xFF4A7D42.toInt(), 0xFF568948.toInt(), 0xFF6B8A42.toInt(), 0xFF7FA048.toInt(), 0xFF3F6E3A.toInt())
        for ((tx, tz) in CityLayout.TREE_POSITIONS) {
            val key = ((tz + 1800f) / 450f).toInt().coerceIn(0, 7) * 8 + ((tx + 1800f) / 450f).toInt().coerceIn(0, 7)
            val m = out.getOrPut(key) { MeshBuilder(4096) }
            val y = TerrainSystem.rawTerrainHeight(tx, tz).coerceAtLeast(CityLayout.Y_BASE_GRASS) - 0.15f
            val h = 3.2f + rng.nextFloat() * 3.2f
            val r = 2.2f + rng.nextFloat() * 1.6f
            val bark = 0xFF5E4630.toInt()
            val coastal = TerrainSystem.waterDistance(tx, tz) < 55f && tz > 600f
            val kind = when {
                coastal -> 3
                y > 12f || (tx < -600f && tz < -400f) -> 0
                rng.nextFloat() < 0.22f -> 0
                rng.nextFloat() < 0.12f -> 2
                else -> 1
            }
            fun spray(cy: Float, radius: Float, color: Int, count: Int) {
                val cr = MeshBuilder.red(color) * 1.12f; val cg = MeshBuilder.green(color) * 1.12f; val cb = MeshBuilder.blue(color) * 1.12f
                repeat(count) {
                    val ang = rng.nextFloat() * 6.283f
                    val px = tx + cos(ang) * radius; val pz = tz + sin(ang) * radius
                    val py = cy + (rng.nextFloat() - 0.5f) * radius
                    val s = 0.55f + rng.nextFloat() * 0.5f
                    m.tri(px - s, py, pz, 0f, 0f, px + s, py + 0.2f, pz + s * 0.6f, 1f, 0f, px, py + s, pz - s, 0.5f, 1f, 0f, 1f, 0f, cr, cg, cb)
                    m.tri(px - s, py, pz, 0f, 0f, px, py + s, pz - s, 0.5f, 1f, px + s, py + 0.2f, pz + s * 0.6f, 1f, 0f, 0f, 1f, 0f, cr, cg, cb)
                }
            }
            when (kind) {
                0 -> {
                    val c = pines[rng.nextInt(pines.size)]
                    m.cylinder(tx, y, tz, 0.34f, 0.2f, h, 5, bark)
                    for (tier in 0..2) m.cylinder(tx, y + h * 0.55f + tier * h * 0.38f, tz, r * (1.15f - tier * 0.26f), 0.05f, h * 0.62f, 6, c)
                    spray(y + h * 0.8f, r, c, 4)
                }
                1 -> {
                    val c = leaves[rng.nextInt(leaves.size)]
                    m.cylinder(tx, y, tz, 0.42f, 0.24f, h, 5, bark)
                    m.cylinder(tx + 0.5f, y + h * 0.6f, tz, 0.18f, 0.08f, h * 0.6f, 4, bark)
                    m.ellipsoid(tx, y + h + r * 0.45f, tz, r, r * 0.8f, r, 3, 5, c)
                    m.ellipsoid(tx + r * 0.55f, y + h + r * 0.15f, tz + r * 0.25f, r * 0.62f, r * 0.55f, r * 0.62f, 2, 5, leaves[rng.nextInt(leaves.size)])
                    m.ellipsoid(tx - r * 0.35f, y + h + r * 0.95f, tz - r * 0.3f, r * 0.6f, r * 0.55f, r * 0.6f, 2, 5, c)
                    spray(y + h + r * 0.55f, r * 1.08f, c, 4)
                }
                2 -> {
                    val c = leaves[rng.nextInt(leaves.size)]
                    m.cylinder(tx, y, tz, 0.3f, 0.2f, 2f, 5, bark)
                    m.ellipsoid(tx, y + 2f + h * 0.8f, tz, r * 0.45f, h * 0.95f, r * 0.45f, 4, 6, c)
                    spray(y + 2f + h * 0.8f, r * 0.55f, c, 5)
                }
                else -> {
                    m.cylinder(tx, y, tz, 0.3f, 0.2f, h + 2f, 5, 0xFF8A7050.toInt())
                    spray(y + h + 2f, 1.0f, 0xFF4E8A3E.toInt(), 5)
                    for (k in 0 until 6) {
                        val ang = k * 1.047f
                        val ex = tx + cos(ang) * 3.2f; val ez = tz + sin(ang) * 3.2f
                        val w = 0.55f
                        for (dir in 0..1) {
                            val s = if (dir == 0) w else -w
                            m.tri(tx, y + h + 2f, tz, 0f, 0f, ex - sin(ang) * s, y + h + 1.1f, ez + cos(ang) * s, 1f, 0f,
                                ex + sin(ang) * s, y + h + 1.1f, ez - cos(ang) * s, 0.5f, 1f, 0f, 1f, 0f, 0.3f, 0.55f, 0.24f)
                        }
                    }
                }
            }
        }
        return out
    }

    private fun buildCentralRoundabout(asphalt: MeshBuilder, plaza: MeshBuilder, trim: MeshBuilder) {
        val rx = TerrainSystem.ROUNDABOUT_X
        val rz = TerrainSystem.ROUNDABOUT_Z
        val rInner = 14f
        val rOuter = 33f
        val rC = MeshBuilder.red(0xFFD8DAE0.toInt()); val gC = MeshBuilder.green(0xFFD8DAE0.toInt()); val bC = MeshBuilder.blue(0xFFD8DAE0.toInt())
        for (i in 0 until 24) {
            val a0 = (i / 24.0) * Math.PI * 2.0
            val a1 = ((i + 1) / 24.0) * Math.PI * 2.0
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            asphalt.quad(
                rx + c0 * rInner, 0.02f, rz + s0 * rInner, 0f, 0f,
                rx + c1 * rInner, 0.02f, rz + s1 * rInner, 0f, 1f,
                rx + c1 * rOuter, 0.02f, rz + s1 * rOuter, 2f, 1f,
                rx + c0 * rOuter, 0.02f, rz + s0 * rOuter, 2f, 0f,
                rC, gC, bC
            )
        }
        plaza.disc(rx, 0.25f, rz, rInner - 0.5f, 20, 0xFF9AC282.toInt())
        trim.cylinder(rx, 0.25f, rz, 3.6f, 2.8f, 2.4f, 12, 0xFFE6E1D6.toInt())
        trim.cylinder(rx, 2.65f, rz, 1.3f, 0.8f, 6.2f, 10, 0xFFD9B266.toInt())
        trim.ellipsoid(rx, 9.2f, rz, 1.2f, 1.2f, 1.2f, 5, 6, 0xFF42C4E8.toInt(), emissive = 0.65f)
    }

    private fun buildMainCityStadium(grass: MeshBuilder, soil: MeshBuilder, trim: MeshBuilder) {
        val sx = 225f; val sz = -225f
        soil.flatGroundQuad(sx - 54f, sx + 54f, sz - 42f, sz + 42f, CityLayout.Y_BASE_GRASS + 0.10f, 10f, 8f, 0xFFA64A3E.toInt()) // Track oval
        grass.flatGroundQuad(sx - 44f, sx + 44f, sz - 32f, sz + 32f, CityLayout.Y_BASE_GRASS + 0.14f, 12f, 8f, 0xFF3E8E46.toInt()) // Pitch
        // White pitch markings + grandstands
        trim.flatGroundQuad(sx - 40f, sx + 40f, sz - 0.4f, sz + 0.4f, 0.04f, 1f, 1f, 0xFFF4F4F4.toInt())
        trim.box(sx, 4.5f, sz - 48f, 96f, 9.0f, 12f, 0xFFDAD6CE.toInt())
        trim.box(sx, 4.5f, sz + 48f, 96f, 9.0f, 12f, 0xFFDAD6CE.toInt())
        for (fx in listOf(sx - 48f, sx + 48f)) {
            for (fz in listOf(sz - 40f, sz + 40f)) {
                trim.cylinder(fx, 0f, fz, 0.8f, 0.6f, 22f, 6, 0xFF3E4A56.toInt())
                trim.box(fx, 22.4f, fz, 4.8f, 1.8f, 1.2f, 0xFFFFF4D8.toInt(), emissive = 0.95f)
            }
        }
    }

    private fun buildCrystalDam(b: MeshBuilder, asphalt: MeshBuilder) {
        val dx = TerrainSystem.DAM_X
        val dz = TerrainSystem.DAM_Z
        val wallCol = 0xFFD4D8DC.toInt()
        val darkConc = 0xFF7B828A.toInt()
        val railCol = 0xFF3E4A56.toInt()
        b.box(dx, 9.4f, dz, TerrainSystem.DAM_HALF_W * 2f, 20.08f, 24f, wallCol, topColor = 0xFF565E68.toInt())
        asphalt.flatGroundQuad(dx - TerrainSystem.DAM_HALF_W, dx + TerrainSystem.DAM_HALF_W, dz - 8.5f, dz + 8.5f, TerrainSystem.DAM_CREST_Y + 0.02f, 24f, 2.5f, 0xFFD8DAE0.toInt())
        var bx = dx - TerrainSystem.DAM_HALF_W + 24f
        while (bx <= dx + TerrainSystem.DAM_HALF_W - 24f) {
            b.box(bx, 6.8f, dz + 16f, 10f, 16.5f, 12f, darkConc)
            bx += 42f
        }
        val rAsph = MeshBuilder.red(0xFFD8DAE0.toInt()); val gAsph = MeshBuilder.green(0xFFD8DAE0.toInt()); val bAsph = MeshBuilder.blue(0xFFD8DAE0.toInt())
        val rConc = MeshBuilder.red(0xFF949A9F.toInt()); val gConc = MeshBuilder.green(0xFF949A9F.toInt()); val bConc = MeshBuilder.blue(0xFF949A9F.toInt())
        val wStart = TerrainSystem.DAM_WEST_RAMP_START_X
        val wEnd = dx - TerrainSystem.DAM_HALF_W
        asphalt.quad(wStart, CityLayout.Y_ASPHALT, dz - 8.5f, 0f, 0f, wStart, CityLayout.Y_ASPHALT, dz + 8.5f, 0f, 2.5f, wEnd, TerrainSystem.DAM_CREST_Y + 0.02f, dz + 8.5f, 12f, 2.5f, wEnd, TerrainSystem.DAM_CREST_Y + 0.02f, dz - 8.5f, 12f, 0f, rAsph, gAsph, bAsph)
        b.quad(wStart, -0.25f, dz - 11.5f, 0f, 0f, wStart, -0.25f, dz + 11.5f, 0f, 1f, wEnd, TerrainSystem.DAM_CREST_Y - 0.1f, dz + 11.5f, 1f, 1f, wEnd, TerrainSystem.DAM_CREST_Y - 0.1f, dz - 11.5f, 1f, 0f, rConc, gConc, bConc)
        b.box((wStart + wEnd) * 0.5f, 4.5f, dz, wEnd - wStart, 9.5f, 20f, darkConc)

        val eStart = dx + TerrainSystem.DAM_HALF_W
        val eEnd = TerrainSystem.DAM_EAST_RAMP_END_X
        asphalt.quad(eStart, TerrainSystem.DAM_CREST_Y + 0.02f, dz - 8.5f, 0f, 0f, eStart, TerrainSystem.DAM_CREST_Y + 0.02f, dz + 8.5f, 0f, 2.5f, eEnd, CityLayout.Y_ASPHALT, dz + 8.5f, 8f, 2.5f, eEnd, CityLayout.Y_ASPHALT, dz - 8.5f, 8f, 0f, rAsph, gAsph, bAsph)
        b.quad(eStart, TerrainSystem.DAM_CREST_Y - 0.1f, dz - 11.5f, 0f, 0f, eStart, TerrainSystem.DAM_CREST_Y - 0.1f, dz + 11.5f, 0f, 1f, eEnd, -0.25f, dz + 11.5f, 1f, 1f, eEnd, -0.25f, dz - 11.5f, 1f, 0f, rConc, gConc, bConc)
        b.box((eStart + eEnd) * 0.5f, 4.5f, dz, eEnd - eStart, 9.5f, 20f, darkConc)

        b.box(dx, 20.4f, dz - 11f, TerrainSystem.DAM_HALF_W * 2f, 1.8f, 1.2f, railCol)
        b.box(dx, 20.4f, dz + 11f, TerrainSystem.DAM_HALF_W * 2f, 1.8f, 1.2f, railCol)
        b.box(dx - 68f, 22.0f, dz + 12f, 16f, 5.2f, 10f, 0xFFEAECE8.toInt())
        b.box(dx + 68f, 22.0f, dz + 12f, 16f, 5.2f, 10f, 0xFFEAECE8.toInt())
        // Dual spillway waterfalls
        b.quad(dx - 62f, 14.5f, dz + 12.6f, 0f, 0f, dx - 16f, 14.5f, dz + 12.6f, 1f, 0f, dx - 16f, -1.0f, dz + 38f, 1f, 1f, dx - 62f, -1.0f, dz + 38f, 0f, 1f, 0.78f, 0.94f, 1.0f, emissive = 0.38f)
        b.quad(dx + 16f, 14.5f, dz + 12.6f, 0f, 0f, dx + 62f, 14.5f, dz + 12.6f, 1f, 0f, dx + 62f, -1.0f, dz + 38f, 1f, 1f, dx + 16f, -1.0f, dz + 38f, 0f, 1f, 0.78f, 0.94f, 1.0f, emissive = 0.38f)
        b.box(dx + 108f, 5.2f, dz + 28f, 48f, 11.5f, 24f, 0xFFDCE2E8.toInt())
        b.box(dx + 108f, 11.2f, dz + 28f, 50f, 1.2f, 26f, 0xFF3E6A82.toInt())
    }

    private fun buildForestCabinsAndRangerTower(wood: MeshBuilder, trim: MeshBuilder) {
        for (c in CityLayout.FOREST_CABINS) {
            val gy = TerrainSystem.rawTerrainHeight(c.x, c.z).coerceAtLeast(CityLayout.Y_BASE_GRASS)
            wood.box(c.x, gy + 2.4f, c.z, 10f, 4.8f, 8f, 0xFF8A6242.toInt())
            trim.gableRoof(c.x, gy + 4.8f, c.z, 11.4f, 3.2f, 9.4f, alongX = true, color = 0xFF423A34.toInt())
            trim.box(c.x, gy + 1.5f, c.z + 4.1f, 1.4f, 2.2f, 0.25f, 0xFF3E2C1E.toInt())
            trim.box(c.x - 2.6f, gy + 2.6f, c.z + 4.08f, 1.6f, 1.4f, 0.2f, 0xFFFFDDA0.toInt(), emissive = 0.75f)
        }
        val rtx = 20f; val rtz = 860f
        val rty = TerrainSystem.rawTerrainHeight(rtx, rtz).coerceAtLeast(CityLayout.Y_BASE_GRASS)
        wood.box(rtx - 3f, rty + 9f, rtz - 3f, 0.8f, 18f, 0.8f, 0xFF634832.toInt())
        wood.box(rtx + 3f, rty + 9f, rtz - 3f, 0.8f, 18f, 0.8f, 0xFF634832.toInt())
        wood.box(rtx - 3f, rty + 9f, rtz + 3f, 0.8f, 18f, 0.8f, 0xFF634832.toInt())
        wood.box(rtx + 3f, rty + 9f, rtz + 3f, 0.8f, 18f, 0.8f, 0xFF634832.toInt())
        trim.box(rtx, rty + 19.5f, rtz, 8.2f, 3.8f, 8.2f, 0xFFEAE2D2.toInt())
        trim.gableRoof(rtx, rty + 21.4f, rtz, 9.6f, 2.6f, 9.6f, alongX = true, color = 0xFF5D4B3E.toInt())
    }

    private fun buildWaterfrontDocksAndLighthouse(wood: MeshBuilder, props: MeshBuilder) {
        // Riverfront Promenade Boat Docks on North Shore of Grand Silver River below Main City (X = -80..+120, Z ~ +50)
        for (dx in listOf(-60f, 30f, 120f)) {
            wood.flatGroundQuad(dx - 4.5f, dx + 4.5f, 36f, 108f, 0.45f, 2f, 10f, 0xFFB8966E.toInt())
            props.box(dx + 12f, -0.45f, 98f, 5.6f, 2.1f, 14f, 0xFFF4F2EE.toInt())
            props.box(dx + 12f, 0.9f, 98f, 4.2f, 1.7f, 7.0f, 0xFF285878.toInt())
        }
        // Harbor Key Offshore Island Beacon Lighthouse (-1515, 1580)
        val lx = -1515f; val lz = 1580f
        props.cylinder(lx, 0f, lz, 4.8f, 2.8f, 30f, 12, 0xFFF4EFE6.toInt())
        props.cylinder(lx, 14f, lz, 3.9f, 3.3f, 4.8f, 12, 0xFFD94A3D.toInt())
        props.cylinder(lx, 30.2f, lz, 2.9f, 2.9f, 3.6f, 10, 0xFFFFF2B8.toInt(), emissive = 1.0f)
        props.cylinder(lx, 33.8f, lz, 3.3f, 0.2f, 3.2f, 10, 0xFFD94A3D.toInt())
    }

    private fun buildFuelStationCanopy(b: MeshBuilder, x: Float, z: Float) {
        b.box(x, 5.5f, z, 32f, 0.8f, 14f, 0xFFF2F0EA.toInt())
        b.box(x, 5.95f, z, 32.4f, 0.36f, 14.4f, 0xFFE06D5D.toInt(), emissive = 0.78f)
        b.box(x, 5.0f, z, 26f, 0.12f, 10f, 0xFFFFF5E0.toInt(), emissive = 0.96f)
        for (px in listOf(x - 14f, x + 14f)) {
            for (pz in listOf(z - 5f, z + 5f)) b.box(px, 2.7f, pz, 0.75f, 5.4f, 0.75f, 0xFFCCD0D6.toInt())
        }
        for (ix in listOf(x - 10.5f, x + 11.5f)) {
            b.box(ix, 0.32f, z, 2.4f, 0.28f, 4.8f, 0xFFA2A6AC.toInt())
            b.box(ix, 1.3f, z, 1.0f, 2.0f, 1.4f, 0xFFE06D5D.toInt())
        }
    }

    private fun buildBillboard(props: MeshBuilder, x: Float, z: Float, accent: Int) {
        props.cylinder(x, 0f, z, 0.55f, 0.48f, 11f, 6, 0xFF2E3540.toInt())
        props.box(x, 12.2f, z, 14f, 5.8f, 0.8f, 0xFF1F2834.toInt())
        props.box(x, 12.2f, z + 0.45f, 12.8f, 4.8f, 0.18f, accent, emissive = 0.72f)
    }

    private fun buildUniversity(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 14f, topColor = 0xFF3E4856.toInt())
        trim.box(b.cx, b.h + 0.5f, b.cz, b.w + 1.2f, 1.0f, b.d + 1.2f, b.accentTint)
        trim.cylinder(b.cx, b.h + 1f, b.cz, 10f, 8.5f, 6f, 12, 0xFFECEAE2.toInt())
        trim.ellipsoid(b.cx, b.h + 7f, b.cz, 8.6f, 6.2f, 8.6f, 6, 12, 0xFF3E6A82.toInt())
        for (i in -3..3) trim.cylinder(b.cx + i * 8f, 0.2f, b.cz + b.d * 0.5f + 2.5f, 0.85f, 0.75f, 11f, 8, 0xFFECEAE2.toInt())
    }

    private fun buildMall(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 16f, topColor = 0xFF424A54.toInt())
        trim.box(b.cx, b.h + 0.6f, b.cz, b.w + 1f, 1.2f, b.d + 1f, b.accentTint, emissive = 0.55f)
        trim.ellipsoid(b.cx, b.h + 2.2f, b.cz, b.w * 0.28f, 6.5f, b.d * 0.24f, 6, 12, 0xFF88CCE8.toInt(), emissive = 0.35f)
    }

    private fun buildClockTower(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 10f)
        for (ox in listOf(-b.w * 0.52f, b.w * 0.52f)) trim.box(b.cx + ox, b.h - 5.5f, b.cz, 0.4f, 5.2f, 5.2f, 0xFFFFF2C8.toInt(), emissive = 0.92f)
        for (oz in listOf(-b.d * 0.52f, b.d * 0.52f)) trim.box(b.cx, b.h - 5.5f, b.cz + oz, 5.2f, 5.2f, 0.4f, 0xFFFFF2C8.toInt(), emissive = 0.92f)
        trim.cylinder(b.cx, b.h, b.cz, b.w * 0.62f, 0.4f, 14f, 4, b.accentTint)
    }

    private fun buildFactory(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 14f, topColor = 0xFF565D66.toInt())
        trim.box(b.cx, b.h + 0.3f, b.cz, b.w + 0.5f, 0.6f, b.d + 0.5f, b.accentTint)
        trim.cylinder(b.cx - b.w * 0.28f, b.h, b.cz - b.d * 0.25f, 3.2f, 2.0f, 22f, 10, 0xFF8C9298.toInt())
        trim.cylinder(b.cx - b.w * 0.28f, b.h + 17f, b.cz - b.d * 0.25f, 2.3f, 2.1f, 3.2f, 10, 0xFFD94A3D.toInt())
        trim.cylinder(b.cx + b.w * 0.28f, b.h, b.cz - b.d * 0.25f, 3.2f, 2.0f, 20f, 10, 0xFF8C9298.toInt())
    }

    private fun buildPowerStation(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 12f, topColor = 0xFF5A626B.toInt())
        for (ox in listOf(-b.w * 0.28f, b.w * 0.28f)) {
            trim.cylinder(b.cx + ox, 0f, b.cz + b.d * 0.85f, 10.5f, 7.2f, 26f, 12, 0xFFD6DCE2.toInt())
            trim.cylinder(b.cx + ox, 26f, b.cz + b.d * 0.85f, 7.2f, 8.2f, 8f, 12, 0xFFE2E6EC.toInt())
        }
    }

    private fun buildOldTownHouse(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 9f)
        trim.gableRoof(b.cx, b.h, b.cz, b.w + 1.0f, 3.6f, b.d + 1.0f, alongX = true, color = b.accentTint)
        if (b.awningColor != 0) trim.box(b.cx, 3.6f, b.cz + b.d * 0.5f + 1.0f, b.w * 0.78f, 0.25f, 2.0f, b.awningColor)
    }

    private fun buildVilla(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 10f, topColor = 0xFFE4E0D8.toInt())
        trim.box(b.cx, b.h + 0.25f, b.cz, b.w + 1.6f, 0.5f, b.d + 1.6f, b.accentTint)
        trim.flatGroundQuad(b.cx - 4f, b.cx + 5f, b.cz + b.d * 0.5f + 2f, b.cz + b.d * 0.5f + 8f, 0.16f, 1f, 1f, 0xFF38A4C8.toInt(), emissive = 0.20f)
    }

    private fun buildHospital(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 12f, topColor = 0xFFE6EAEE.toInt())
        trim.box(b.cx, b.h + 0.3f, b.cz, b.w + 0.6f, 0.8f, b.d + 0.6f, b.accentTint, emissive = 0.45f)
        trim.box(b.cx, b.h + 1.0f, b.cz, 10f, 0.5f, 3f, b.accentTint, emissive = 0.9f)
        trim.box(b.cx, b.h + 1.0f, b.cz, 3f, 0.5f, 10f, b.accentTint, emissive = 0.9f)
        trim.box(b.cx, 5.2f, b.cz + b.d * 0.5f + 0.35f, 6.5f, 1.6f, 0.4f, b.accentTint, emissive = 0.9f)
        trim.box(b.cx, 5.2f, b.cz + b.d * 0.5f + 0.35f, 1.8f, 4.8f, 0.4f, b.accentTint, emissive = 0.9f)
    }

    private fun buildPoliceStation(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 11f, topColor = 0xFF3E4856.toInt())
        trim.box(b.cx, b.h + 0.35f, b.cz, b.w + 0.7f, 0.9f, b.d + 0.7f, b.accentTint, emissive = 0.55f)
        trim.box(b.cx, 5.0f, b.cz + b.d * 0.5f + 0.35f, b.w * 0.62f, 1.3f, 0.4f, b.accentTint, emissive = 0.85f)
    }

    private fun buildFireStation(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 10f, topColor = 0xFF42464C.toInt())
        trim.box(b.cx, b.h + 0.35f, b.cz, b.w + 0.7f, 0.9f, b.d + 0.7f, b.accentTint, emissive = 0.45f)
        for (ox in listOf(-9.5f, 0f, 9.5f)) trim.box(b.cx + ox, 2.8f, b.cz + b.d * 0.5f + 0.16f, 6.2f, 5.6f, 0.25f, b.accentTint)
        trim.box(b.cx + b.w * 0.38f, b.h + 5.5f, b.cz - b.d * 0.3f, 6.5f, 11f, 6.5f, b.accentTint)
    }

    private fun buildBank(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 13f, topColor = 0xFF3E444C.toInt())
        trim.box(b.cx, b.h + 0.3f, b.cz, b.w + 0.8f, 0.85f, b.d + 0.8f, b.accentTint, emissive = 0.85f)
        for (i in -2..2) trim.cylinder(b.cx + i * 5.2f, 0.2f, b.cz + b.d * 0.5f + 2.2f, 0.95f, 0.82f, 9.0f, 10, 0xFFECEAE2.toInt())
        trim.box(b.cx, 9.6f, b.cz + b.d * 0.5f + 2.2f, b.w * 0.74f, 1.3f, 3.6f, 0xFFE2DDD2.toInt())
    }

    private fun buildBarn(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 8f)
        trim.gableRoof(b.cx, b.h, b.cz, b.w + 1.4f, 5.2f, b.d + 1.4f, alongX = true, color = b.accentTint)
        trim.box(b.cx, 2.5f, b.cz + b.d * 0.5f + 0.14f, 6.2f, 5.0f, 0.22f, 0xFFEDEAE2.toInt())
        trim.cylinder(b.cx + b.w * 0.66f, 0f, b.cz - b.d * 0.25f, 3.8f, 3.6f, 16.5f, 12, 0xFFC8CED4.toInt())
        trim.ellipsoid(b.cx + b.w * 0.66f, 16.5f, b.cz - b.d * 0.25f, 3.6f, 2.6f, 3.6f, 6, 10, 0xFFAEB6C0.toInt())
    }

    private fun buildHollowShowcaseShop(b: CityLayout.BuildingDef, facade: MeshBuilder, marble: MeshBuilder, wood: MeshBuilder, trim: MeshBuilder) {
        val hw = b.w * 0.5f; val hd = b.d * 0.5f; val fz = b.cz + hd; val wt = 0.65f
        if (b.accentTint == 0xFF4FB0C6.toInt() || b.accentTint == 0xFF4CA6B8.toInt() || b.accentTint == 0xFF42C4E8.toInt()) {
            marble.flatGroundQuad(b.cx - hw + 0.3f, b.cx + hw - 0.3f, b.cz - hd + 0.3f, b.cz + hd - 0.3f, 0.28f, 4f, 4f, 0xFFF2F5F9.toInt())
        } else {
            wood.flatGroundQuad(b.cx - hw + 0.3f, b.cx + hw - 0.3f, b.cz - hd + 0.3f, b.cz + hd - 0.3f, 0.28f, 4f, 4f, 0xFFD8B894.toInt())
        }
        facade.box(b.cx - hw + wt * 0.5f, b.h * 0.5f, b.cz, wt, b.h, b.d, b.tint, uvScale = 8f)
        facade.box(b.cx + hw - wt * 0.5f, b.h * 0.5f, b.cz, wt, b.h, b.d, b.tint, uvScale = 8f)
        facade.box(b.cx, b.h * 0.5f, b.cz - hd + wt * 0.5f, b.w, b.h, wt, b.tint, uvScale = 8f)
        trim.box(b.cx, b.h, b.cz, b.w + 0.6f, 0.7f, b.d + 0.6f, 0xFF2E3540.toInt())
        trim.box(b.cx - hw + 0.45f, b.h * 0.5f, fz - 0.25f, 0.9f, b.h, 0.58f, b.accentTint)
        trim.box(b.cx + hw - 0.45f, b.h * 0.5f, fz - 0.25f, 0.9f, b.h, 0.58f, b.accentTint)
        trim.box(b.cx, 0.45f, fz - 0.25f, b.w, 0.85f, 0.55f, 0xFF252C36.toInt())
        trim.box(b.cx, 4.9f, fz - 0.25f, b.w, 1.0f, 0.55f, 0xFF252C36.toInt())
        trim.box(b.cx, 5.75f, fz + 0.16f, b.w * 0.78f, 0.98f, 0.30f, b.accentTint, emissive = 0.88f)
        if (b.awningColor != 0) trim.box(b.cx, 4.25f, fz + 1.2f, b.w * 0.94f, 0.26f, 2.3f, b.awningColor)
        trim.box(b.cx - b.w * 0.22f, b.h - 0.68f, b.cz, 3.0f, 0.18f, 3.0f, 0xFFFFEDC8.toInt(), emissive = 1.0f)
        trim.box(b.cx + b.w * 0.22f, b.h - 0.68f, b.cz, 3.0f, 0.18f, 3.0f, 0xFFFFEDC8.toInt(), emissive = 1.0f)
    }

    private fun buildSkyscraper(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        val h1 = if (b.setbacks > 0) b.h * 0.60f else b.h
        facade.box(b.cx, h1 * 0.5f, b.cz, b.w, h1, b.d, b.tint, uvScale = 16f, topColor = 0xFF3E4650.toInt())
        trim.box(b.cx, 2.4f, b.cz, b.w + 0.6f, 4.8f, b.d + 0.6f, 0xFF28303B.toInt())
        trim.box(b.cx, h1 + 0.2f, b.cz, b.w + 0.35f, 0.6f, b.d + 0.35f, b.accentTint, emissive = 0.78f)
        var curH = h1; var curW = b.w; var curD = b.d
        for (s in 1..b.setbacks) {
            curW *= 0.74f; curD *= 0.74f
            val sh = (b.h - h1) / b.setbacks
            facade.box(b.cx, curH + sh * 0.5f, b.cz, curW, sh, curD, b.tint, uvScale = 13f, topColor = 0xFF424A56.toInt())
            trim.box(b.cx, curH + sh + 0.2f, b.cz, curW + 0.3f, 0.5f, curD + 0.3f, b.accentTint, emissive = 0.85f)
            curH += sh
        }
        trim.box(b.cx, curH + 1.8f, b.cz, curW * 0.4f, 3.6f, curD * 0.4f, 0xFF565E68.toInt())
        if (b.hasAntenna) {
            trim.cylinder(b.cx, curH + 3.6f, b.cz, 0.36f, 0.08f, 18f, 6, 0xFFC8CED4.toInt())
            trim.ellipsoid(b.cx, curH + 22f, b.cz, 0.55f, 0.55f, 0.55f, 4, 5, 0xFFFF4A3D.toInt(), emissive = 1.0f)
        }
    }

    private fun buildCommercial(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 12f, topColor = 0xFF5A5E64.toInt())
        trim.box(b.cx, b.h + 0.25f, b.cz, b.w + 0.6f, 0.65f, b.d + 0.6f, b.accentTint)
        if (b.awningColor != 0) trim.box(b.cx, 4.0f, b.cz + b.d * 0.5f + 1.1f, b.w * 0.82f, 0.28f, 2.2f, b.awningColor)
    }

    private fun buildApartment(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 11f, topColor = 0xFF4B4F56.toInt())
        trim.box(b.cx, b.h + 0.3f, b.cz, b.w + 0.7f, 0.65f, b.d + 0.7f, b.accentTint)
        if (b.hasBalconies) {
            val floors = (b.h / 4.8f).toInt().coerceAtMost(4)
            for (f in 1 until floors) {
                val fy = f * 4.5f
                trim.box(b.cx - b.w * 0.26f, fy, b.cz + b.d * 0.5f + 0.8f, 4.0f, 0.25f, 1.5f, 0xFFDCD8D0.toInt())
                trim.box(b.cx + b.w * 0.26f, fy, b.cz + b.d * 0.5f + 0.8f, 4.0f, 0.25f, 1.5f, 0xFFDCD8D0.toInt())
            }
        }
    }

    private fun buildHouse(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 9f)
        trim.gableRoof(b.cx, b.h, b.cz, b.w + 1.2f, 3.6f, b.d + 1.2f, alongX = true, color = b.accentTint)
        trim.box(b.cx, 1.4f, b.cz + b.d * 0.5f + 0.08f, 1.5f, 2.4f, 0.14f, 0xFF6B472E.toInt())
    }

    private fun buildWarehouse(b: CityLayout.BuildingDef, facade: MeshBuilder, trim: MeshBuilder) {
        facade.box(b.cx, b.h * 0.5f, b.cz, b.w, b.h, b.d, b.tint, uvScale = 14f, topColor = 0xFF6E757E.toInt())
        trim.box(b.cx, b.h + 0.25f, b.cz, b.w + 0.4f, 0.5f, b.d + 0.4f, b.accentTint)
        trim.box(b.cx - b.w * 0.26f, 2.5f, b.cz + b.d * 0.5f + 0.1f, 5.2f, 5.0f, 0.2f, 0xFF424A54.toInt())
        trim.box(b.cx + b.w * 0.26f, 2.5f, b.cz + b.d * 0.5f + 0.1f, 5.2f, 5.0f, 0.2f, 0xFF424A54.toInt())
    }

    private fun buildGrandPark(plaza: MeshBuilder, marble: MeshBuilder, wood: MeshBuilder, trim: MeshBuilder) {
        plaza.flatGroundQuad(-79f, -71f, -588f, -462f, 0.26f, 2f, 24f, 0xFFEAE2D2.toInt())
        plaza.flatGroundQuad(-138f, -12f, -529f, -521f, 0.26f, 24f, 2f, 0xFFEAE2D2.toInt())
        marble.cylinder(-75f, 0.24f, -525f, 6.2f, 6.6f, 0.9f, 16, 0xFFE6E1D6.toInt())
        marble.disc(-75f, 1.02f, -525f, 5.6f, 16, 0xFF4FB0C6.toInt(), emissive = 0.25f)
        marble.cylinder(-75f, 0.32f, -525f, 0.8f, 0.5f, 3.6f, 10, 0xFFF0EBE2.toInt())
        trim.ellipsoid(-75f, 4.5f, -525f, 0.8f, 1.3f, 0.8f, 5, 6, 0xFFD8F0FF.toInt(), emissive = 0.55f)
        wood.cylinder(-38f, 0.26f, -558f, 5.2f, 5.2f, 0.35f, 8, 0xFF9C7B5A.toInt())
        trim.cylinder(-38f, 3.9f, -558f, 6.0f, 0.2f, 2.4f, 8, 0xFF3A4D46.toInt())
        for (bz in listOf(-558f, -492f)) {
            wood.box(-67f, 0.65f, bz, 0.9f, 0.55f, 3.2f, 0xFF8C6242.toInt())
            wood.box(-83f, 0.65f, bz, 0.9f, 0.55f, 3.2f, 0xFF8C6242.toInt())
        }
    }

    private fun buildStreetLamp(trim: MeshBuilder, x: Float, baseY: Float, z: Float, armDir: Float) {
        trim.cylinder(x, baseY, z, 0.16f, 0.09f, 6.6f, 6, 0xFF2B323D.toInt())
        trim.box(x + armDir * 0.75f, baseY + 6.50f, z, 1.6f, 0.14f, 0.14f, 0xFF2B323D.toInt())
        trim.box(x + armDir * 1.38f, baseY + 6.33f, z, 0.82f, 0.18f, 0.42f, 0xFFFFE5B4.toInt(), emissive = 1.0f)
    }

    private fun buildTrafficSignal(trim: MeshBuilder, x: Float, z: Float, armX: Float, armZ: Float) {
        trim.cylinder(x, 0.22f, z, 0.20f, 0.14f, 6.6f, 6, 0xFF242A33.toInt())
        trim.box(x + armX * 1.9f, 6.45f, z + armZ * 1.9f, if (armX != 0f) 4.0f else 0.24f, 0.24f, if (armZ != 0f) 4.0f else 0.24f, 0xFF242A33.toInt())
        trim.box(x + armX * 3.8f, 5.75f, z + armZ * 3.8f, 0.64f, 1.65f, 0.64f, 0xFF14181F.toInt())
    }
}
