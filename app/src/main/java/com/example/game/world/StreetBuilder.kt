package com.example.game.world

import com.example.game.engine.MeshBuilder
import kotlin.math.abs
import kotlin.math.hypot

private typealias StreetJob = (MeshBuilder, MeshBuilder) -> Unit

/** Street-level shopfronts and pavement furniture, in small chunks so they only draw nearby. */
object StreetBuilder {
    const val CHUNK = 200f

    /** Signboard texture: 2 columns x 16 rows, in this order. */
    val SIGN_LABELS = listOf(
        "GROCERY", "BAKERY", "CAFÉ", "RESTAURANT", "BARBER", "CLOTHING", "ELECTRONICS", "PHARMACY",
        "MOBILE SHOP", "AUTO REPAIR", "CAR DEALER", "SUPERMARKET", "MARKET", "OFFICE", "SWEETS", "BOOKS",
        "STOP", "PARKING", "BUS STOP", "SCHOOL", "40", "HOSPITAL"
    )

    private val AWNING = intArrayOf(
        0xFF2E7D4F.toInt(), 0xFFB5522F.toInt(), 0xFF6B4432.toInt(), 0xFFA8323A.toInt(), 0xFF2D4F8C.toInt(),
        0xFF5B3A78.toInt(), 0xFF1F6F7A.toInt(), 0xFF2F8F5B.toInt(), 0xFF2458A6.toInt(), 0xFF4A4F57.toInt(),
        0xFF7A2430.toInt(), 0xFFC07A1E.toInt(), 0xFF8A6A2A.toInt(), 0xFF3C4A5C.toInt(), 0xFFB04070.toInt(), 0xFF35563C.toInt()
    )
    private val GOODS = intArrayOf(
        0xFFD9483B.toInt(), 0xFFE8A93A.toInt(), 0xFF5FA85A.toInt(), 0xFF3F7FC0.toInt(), 0xFFE9E4D8.toInt(), 0xFF9C5BB0.toInt()
    )

    private const val MAX_UNITS = 850

    private fun key(x: Float, z: Float): Int {
        val gx = ((x + 1800f) / CHUNK).toInt().coerceIn(0, 17)
        val gz = ((z + 1800f) / CHUNK).toInt().coerceIn(0, 17)
        return gz * 18 + gx
    }

    /**
     * Builds one chunk at a time and hands it to [upload], so only a single chunk of vertices is
     * ever held on the (small) Android Java heap.
     */
    fun build(solids: MutableList<com.example.game.ColliderBox>, upload: (solid: MeshBuilder, signs: MeshBuilder) -> Unit) {
        val jobs = HashMap<Int, ArrayList<StreetJob>>()
        fun add(x: Float, z: Float, job: StreetJob) {
            jobs.getOrPut(key(x, z)) { ArrayList() }.add(job)
        }
        shopfronts(::add)
        pavements(::add, solids)
        for (list in jobs.values) {
            val solid = MeshBuilder(2048)
            val signs = MeshBuilder(64)
            for (job in list) job(solid, signs)
            upload(solid, signs)
        }
    }

    /** A wall-mounted frame: u runs along the wall, out points away from it. */
    private class Face(val mx: Float, val mz: Float, val nx: Float, val nz: Float, val y: Float) {
        val tx = -nz
        val tz = nx
        fun x(u: Float, out: Float) = mx + tx * u + nx * out
        fun z(u: Float, out: Float) = mz + tz * u + nz * out

        fun box(m: MeshBuilder, u: Float, h: Float, out: Float, along: Float, height: Float, depth: Float, color: Int, emissive: Float = 0f) {
            val w = if (nx != 0f) depth else along
            val d = if (nx != 0f) along else depth
            m.box(x(u, out), y + h, z(u, out), w, height, d, color, emissive = emissive)
        }

        /** Quad facing out of the wall, seen with [u0] on the left. */
        fun panel(m: MeshBuilder, u0: Float, u1: Float, h0: Float, h1: Float, out: Float,
                  s0: Float, t0: Float, s1: Float, t1: Float, color: Int, emissive: Float) {
            // tangent (-nz, nx) points to the viewer's left, so start at the high end of u
            m.quad(
                x(u1, out), y + h0, z(u1, out), s0, t1,
                x(u0, out), y + h0, z(u0, out), s1, t1,
                x(u0, out), y + h1, z(u0, out), s1, t0,
                x(u1, out), y + h1, z(u1, out), s0, t0,
                MeshBuilder.red(color), MeshBuilder.green(color), MeshBuilder.blue(color), emissive
            )
        }
    }

    private fun sign(m: MeshBuilder, f: Face, u: Float, h: Float, out: Float, width: Float, label: Int) {
        val col = label % 2
        val row = label / 2
        val s0 = col * 0.5f
        val t0 = row / 16f
        f.panel(m, u - width / 2, u + width / 2, h - width / 8, h + width / 8, out, s0, t0, s0 + 0.5f, t0 + 1f / 16f, -1, 0.28f)
    }

    private fun shopfronts(add: (Float, Float, StreetJob) -> Unit) {
        var units = 0
        val dirs = arrayOf(floatArrayOf(1f, 0f), floatArrayOf(-1f, 0f), floatArrayOf(0f, 1f), floatArrayOf(0f, -1f))
        CityLayout.BUILDINGS.forEachIndexed { index, b ->
            if (units >= MAX_UNITS) return@forEachIndexed
            val pick = (index * 2654435761L ushr 7).toInt() and 0xFFFF
            val chance = when (b.style) {
                CityLayout.BuildingStyle.MODERN_COMMERCIAL -> 100
                CityLayout.BuildingStyle.APARTMENT_BRICK -> 38
                CityLayout.BuildingStyle.OLD_TOWN_HOUSE -> 45
                CityLayout.BuildingStyle.GLASS_TOWER -> 30
                CityLayout.BuildingStyle.RESIDENTIAL_HOUSE -> 7
                else -> 0
            }
            if (pick % 100 >= chance) return@forEachIndexed

            var best = 22f
            var face: FloatArray? = null
            var roadY = 0f
            for (d in dirs) {
                val hit = RoadNet.nearest(b.cx + d[0] * b.w / 2, b.cz + d[1] * b.d / 2, best) ?: continue
                if (hit.dist < best && !hit.bridge && hit.urban) { best = hit.dist; face = d; roadY = hit.y }
            }
            val n = face ?: return@forEachIndexed
            val f = Face(b.cx + n[0] * b.w / 2, b.cz + n[1] * b.d / 2, n[0], n[1], roadY + 0.22f)
            val length = if (n[0] != 0f) b.d else b.w
            val count = (length / 6.5f).toInt().coerceIn(1, 3)
            val unit = length / count
            for (i in 0 until count) {
                val u = -length / 2 + unit * (i + 0.5f)
                val type = (pick / 7 + i * 5) % 16
                add(f.mx, f.mz) { m, s -> shop(m, s, f, u, unit, type) }
                units++
            }
        }
    }

    private fun shop(m: MeshBuilder, s: MeshBuilder, f: Face, u: Float, unit: Float, type: Int) {
        val frame = 0xFF2B2F36.toInt()
        val glass = 0xFF22313A.toInt()
        val accent = AWNING[type]
        val half = unit / 2 - 0.15f

        f.box(m, u, 1.6f, 0.05f, unit - 0.1f, 3.3f, 0.12f, 0xFFD8D2C6.toInt())
        // display window on one side, glass door on the other
        val winW = unit - 2.0f
        val winU = u - half + winW / 2 + 0.1f
        f.box(m, winU, 1.55f, 0.11f, winW, 2.3f, 0.08f, glass)
        // lit ceiling strip, sky reflection near the top of the pane and slim mullions
        f.box(m, winU, 2.56f, 0.16f, winW - 0.2f, 0.10f, 0.04f, 0xFFFFE2A8.toInt(), 0.75f)
        f.box(m, winU, 2.22f, 0.155f, winW - 0.3f, 0.34f, 0.01f, 0xFF4C6674.toInt())
        val panes = (winW / 1.2f).toInt().coerceIn(1, 4)
        for (k in 1 until panes) f.box(m, winU - winW / 2 + winW * k / panes, 1.55f, 0.20f, 0.05f, 2.3f, 0.03f, frame)
        f.box(m, winU, 0.36f, 0.13f, winW + 0.1f, 0.12f, 0.14f, frame)
        f.box(m, winU, 2.74f, 0.13f, winW + 0.1f, 0.09f, 0.14f, frame)
        // goods on two shelves behind the pane
        val items = (winW / 0.55f).toInt().coerceIn(2, 7)
        for (shelf in floatArrayOf(0.62f, 1.36f)) f.box(m, winU, shelf, 0.17f, winW - 0.1f, 0.05f, 0.06f, 0xFFB9A98C.toInt())
        for (k in 0 until items) {
            val gu = winU - winW / 2 + winW * (k + 0.5f) / items
            val tall = 0.26f + ((k * 5 + type) % 4) * 0.08f
            val short = 0.20f + ((k * 3 + type) % 3) * 0.07f
            f.box(m, gu, 0.65f + tall / 2, 0.17f, 0.22f, tall, 0.05f, GOODS[(k + type) % GOODS.size], 0.12f)
            f.box(m, gu + 0.08f, 1.39f + short / 2, 0.17f, 0.30f, short, 0.05f, GOODS[(k * 3 + type) % GOODS.size], 0.12f)
        }
        val doorU = u + half - 0.75f
        f.box(m, doorU, 1.28f, 0.13f, 1.25f, 2.5f, 0.08f, frame)
        f.box(m, doorU, 1.30f, 0.17f, 1.05f, 2.3f, 0.04f, 0xFF2C414C.toInt())
        f.box(m, doorU - 0.38f, 1.15f, 0.22f, 0.06f, 0.45f, 0.05f, 0xFFE0C47A.toInt())
        f.box(m, doorU, 0.05f, 0.35f, 1.45f, 0.10f, 0.55f, 0xFF8E8A82.toInt())
        f.box(m, doorU, 2.72f, 0.20f, 0.34f, 0.14f, 0.12f, 0xFFFFE2A8.toInt(), 0.9f)

        // striped awning
        val stripes = ((unit - 0.4f) / 0.6f).toInt().coerceIn(4, 14)
        val left = u - half
        val sw = half * 2 / stripes
        for (k in 0 until stripes) {
            val c = if (k % 2 == 0) accent else 0xFFF1ECE0.toInt()
            val r = MeshBuilder.red(c); val g = MeshBuilder.green(c); val bl = MeshBuilder.blue(c)
            val a = left + sw * k; val e = a + sw
            val x0 = f.x(a, 0.10f); val z0 = f.z(a, 0.10f); val x1 = f.x(e, 0.10f); val z1 = f.z(e, 0.10f)
            val x2 = f.x(e, 1.15f); val z2 = f.z(e, 1.15f); val x3 = f.x(a, 1.15f); val z3 = f.z(a, 1.15f)
            val hi = f.y + 3.08f; val lo = f.y + 2.72f
            m.quad(x0, hi, z0, 0f, 0f, x1, hi, z1, 1f, 0f, x2, lo, z2, 1f, 1f, x3, lo, z3, 0f, 1f, r, g, bl)
            m.quad(x3, lo, z3, 0f, 1f, x2, lo, z2, 1f, 1f, x1, hi, z1, 1f, 0f, x0, hi, z0, 0f, 0f, r * 0.6f, g * 0.6f, bl * 0.6f)
            f.box(m, a + sw / 2, 2.66f, 1.15f, sw, 0.14f, 0.03f, c)
        }

        // signboard
        val signW = minOf(unit - 0.6f, 3.0f)
        f.box(m, u, 3.55f, 0.12f, signW + 0.14f, signW / 4 + 0.12f, 0.12f, accent)
        sign(s, f, u, 3.55f, 0.19f, signW, type)

        // things outside, by trade
        when (type) {
            0, 11, 12 -> for (k in 0 until 3) {
                val cu = winU - 0.8f + k * 0.8f
                f.box(m, cu, 0.26f, 0.55f, 0.66f, 0.36f, 0.5f, 0xFF8C6239.toInt())
                f.box(m, cu, 0.49f, 0.55f, 0.56f, 0.12f, 0.42f, GOODS[(k + type) % 3])
            }
            2, 3 -> {
                val cu = winU
                m.cylinder(f.x(cu, 0.95f), f.y, f.z(cu, 0.95f), 0.05f, 0.05f, 0.72f, 6, frame)
                m.cylinder(f.x(cu, 0.95f), f.y + 0.72f, f.z(cu, 0.95f), 0.42f, 0.42f, 0.05f, 10, 0xFFE9E2D0.toInt())
                for (side in intArrayOf(-1, 1)) {
                    f.box(m, cu + side * 0.68f, 0.44f, 0.95f, 0.40f, 0.07f, 0.40f, accent)
                    f.box(m, cu + side * 0.87f, 0.70f, 0.95f, 0.06f, 0.48f, 0.40f, accent)
                    f.box(m, cu + side * 0.68f, 0.21f, 0.95f, 0.08f, 0.42f, 0.08f, frame)
                }
            }
            4 -> for (k in 0 until 6) {
                val c = if (k % 3 == 0) 0xFFC83C3C.toInt() else if (k % 3 == 1) 0xFFF4F4F4.toInt() else 0xFF3060B0.toInt()
                f.box(m, doorU + 0.72f, 1.25f + k * 0.13f, 0.22f, 0.14f, 0.13f, 0.14f, c, 0.3f)
            }
            7 -> {
                f.box(m, doorU - 0.85f, 2.35f, 0.20f, 0.46f, 0.15f, 0.06f, 0xFF35C46A.toInt(), 0.8f)
                f.box(m, doorU - 0.85f, 2.35f, 0.20f, 0.15f, 0.46f, 0.06f, 0xFF35C46A.toInt(), 0.8f)
            }
            9 -> for (k in 0 until 3) {
                m.cylinder(f.x(winU + 0.9f, 0.6f), f.y + k * 0.22f, f.z(winU + 0.9f, 0.6f), 0.38f, 0.38f, 0.19f, 9, 0xFF1C1D20.toInt())
            }
            else -> {
                f.box(m, winU - winW / 2 + 0.2f, 0.45f, 0.8f, 0.55f, 0.82f, 0.06f, frame)
                f.box(m, winU - winW / 2 + 0.2f, 0.50f, 0.85f, 0.45f, 0.62f, 0.03f, accent, 0.2f)
            }
        }
    }

    /** Planters, benches, bins, poles with wires and road signs along town pavements. */
    private fun pavements(add: (Float, Float, StreetJob) -> Unit, solids: MutableList<com.example.game.ColliderBox>) {
        var n = 0
        for (e in RoadNet.edges) {
            if (e.bridge || !e.urban || e.length < 6f) continue
            val a = RoadNet.nodes[e.a]; val b = RoadNet.nodes[e.b]
            val ux = (b.x - a.x) / e.length; val uz = (b.z - a.z) / e.length
            var t = 4f
            while (t < e.length) {
                n++
                val side = if (n % 2 == 0) 1f else -1f
                val kind = (n * 7) % 9
                val off = e.halfWidth + 0.9f
                val x = a.x + ux * t - uz * side * off
                val z = a.z + uz * t + ux * side * off
                val y = a.y + (b.y - a.y) * (t / e.length) + 0.22f
                t += 17f
                val other = RoadNet.nearest(x, z, 12f)
                if (RoadNet.covers(x, z, if (kind == 2) 0.75f else 0.6f)) continue
                if (abs(x - CityLayout.PLAYER_SPAWN_X) + abs(z - CityLayout.PLAYER_SPAWN_Z) < 6f) continue
                val serial = n
                add(x, z) { m, signMesh -> pavementItem(m, signMesh, kind, serial, x, y, z, ux, uz, side) }
                // planters, bins, benches and poles are solid
                val half = when (kind) { 0, 5 -> 0.5f; 1 -> 0.3f; 2 -> 0.45f; else -> 0.14f }
                solids.add(com.example.game.ColliderBox(x - half, x + half, z - half, z + half, y - 3f, y + 2f))
            }
        }
    }

    private fun pavementItem(
        m: MeshBuilder, signMesh: MeshBuilder, kind: Int, n: Int,
        x: Float, y: Float, z: Float, ux: Float, uz: Float, side: Float
    ) {
        when (kind) {
                    0, 5 -> { // planter with shrubs
                        m.box(x, y + 0.22f, z, 1.1f, 0.44f, 1.1f, 0xFF9A948A.toInt(), topColor = 0xFF4A3526.toInt())
                        m.ellipsoid(x, y + 0.72f, z, 0.52f, 0.38f, 0.52f, 5, 8, 0xFF3F6B34.toInt())
                        m.ellipsoid(x + 0.2f, y + 0.92f, z - 0.12f, 0.28f, 0.24f, 0.28f, 4, 7, 0xFF57873F.toInt())
                    }
                    1 -> { // litter bin
                        m.cylinder(x, y, z, 0.27f, 0.32f, 0.85f, 9, 0xFF2F5A45.toInt())
                        m.cylinder(x, y + 0.85f, z, 0.35f, 0.35f, 0.08f, 9, 0xFF23302A.toInt())
                    }
                    2 -> { // bench along the kerb
                        val alongX = abs(ux) > abs(uz)
                        m.box(x, y + 0.46f, z, if (alongX) 1.9f else 0.5f, 0.09f, if (alongX) 0.5f else 1.9f, 0xFF8C6242.toInt())
                        for (k in intArrayOf(-1, 1)) {
                            m.box(x + if (alongX) k * 0.75f else 0f, y + 0.22f, z + if (alongX) 0f else k * 0.75f, 0.12f, 0.44f, 0.12f, 0xFF2B2F36.toInt())
                        }
                        val bx = x + if (alongX) 0f else if (-uz * side > 0f) 0.24f else -0.24f
                        val bz = z + if (!alongX) 0f else if (ux * side > 0f) 0.24f else -0.24f
                        m.box(bx, y + 0.80f, bz, if (alongX) 1.9f else 0.07f, 0.34f, if (alongX) 0.07f else 1.9f, 0xFF8C6242.toInt())
                    }
                    3 -> { // utility pole with a run of wire to the next one
                        m.cylinder(x, y, z, 0.11f, 0.15f, 8.2f, 6, 0xFF5E5348.toInt())
                        m.box(x, y + 7.7f, z, 1.3f, 0.09f, 0.09f, 0xFF3A332C.toInt())
                        m.box(x, y + 7.7f, z, 0.09f, 0.09f, 1.3f, 0xFF3A332C.toInt())
                    }
                    4 -> { // road sign facing oncoming traffic
                        val label = 16 + (n / 9) % 6
                        m.cylinder(x, y, z, 0.05f, 0.05f, 2.5f, 6, 0xFF9AA0A6.toInt())
                        val faceX = if (abs(ux) > abs(uz)) -ux / abs(ux) * side else 0f
                        val faceZ = if (faceX == 0f) -uz / abs(uz).coerceAtLeast(1e-3f) * side else 0f
                        val f = Face(x, z, faceX, faceZ, y)
                        val plate = if (label == 16) 0xFFB8312C.toInt() else 0xFF2D5FA8.toInt()
                        f.box(m, 0f, 2.6f, 0.02f, 1.2f, 0.36f, 0.05f, plate)
                        sign(signMesh, f, 0f, 2.6f, 0.06f, 1.1f, label)
                    }
                    6 -> for (k in -1..1) { // bollards
                        m.cylinder(x + ux * k * 0.9f, y, z + uz * k * 0.9f, 0.08f, 0.09f, 0.8f, 7, 0xFF33383F.toInt())
                    }
                    7 -> if (n % 3 == 0) { // street food cart
                        m.box(x, y + 0.75f, z, 1.5f, 0.8f, 0.9f, 0xFFB8432F.toInt(), topColor = 0xFFD9D4C8.toInt())
                        for (k in intArrayOf(-1, 1)) m.cylinder(x + k * 0.55f, y, z, 0.2f, 0.2f, 0.36f, 8, 0xFF1C1D20.toInt())
                        m.cylinder(x, y + 1.1f, z, 0.04f, 0.04f, 1.25f, 5, 0xFF9AA0A6.toInt())
                        m.cylinder(x, y + 2.3f, z, 1.25f, 0.08f, 0.45f, 10, 0xFFE8B23A.toInt())
                        for (k in 0 until 4) m.box(x - 0.45f + k * 0.3f, y + 1.24f, z, 0.2f, 0.16f, 0.5f, GOODS[k])
                    }
        }
    }
}
