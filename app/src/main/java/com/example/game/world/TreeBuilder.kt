package com.example.game.world

import com.example.game.engine.MeshBuilder
import kotlin.math.*
import kotlin.random.Random

/**
 * Oaks, pines, poplars and palms: tapered bark trunks with limbs, and crowns made of many
 * alpha-cut leaf cards, plus shrubs and grass tufts around them. Cards use the 2x2 foliage atlas
 * (broadleaf, pine, palm frond, grass tuft). Per vertex "emissive" is the wind sway amount.
 */
object TreeBuilder {
    class Result(
        val trunks: HashMap<Int, MeshBuilder>,
        val leaves: HashMap<Int, MeshBuilder>,
        /** Low-poly crowns drawn only into the shadow map. */
        val shade: HashMap<Int, MeshBuilder>
    )

    private const val BROAD = 0
    private const val PINE = 1
    private const val FROND = 2
    private const val TUFT = 3

    fun build(): Result {
        val rng = Random(515)
        val trunks = HashMap<Int, MeshBuilder>()
        val leaves = HashMap<Int, MeshBuilder>()
        val shade = HashMap<Int, MeshBuilder>()
        val tints = intArrayOf(0xFFFFFFFF.toInt(), 0xFFE9F2D8.toInt(), 0xFFD2E6C8.toInt(), 0xFFF2EBC4.toInt(), 0xFFC6DCC0.toInt())
        for ((tx, tz) in CityLayout.TREE_POSITIONS) {
            val key = ((tz + 1800f) / 450f).toInt().coerceIn(0, 7) * 8 + ((tx + 1800f) / 450f).toInt().coerceIn(0, 7)
            val wood = trunks.getOrPut(key) { MeshBuilder(2048) }
            val crown = leaves.getOrPut(key) { MeshBuilder(4096) }
            val y = TerrainSystem.groundHeight(tx, tz) - 0.1f
            val coastal = TerrainSystem.waterDistance(tx, tz) < 55f && tz > 600f
            val kind = when {
                coastal -> 3
                y > 12f || (tx < -600f && tz < -400f) -> 0
                rng.nextFloat() < 0.22f -> 0
                rng.nextFloat() < 0.12f -> 2
                else -> 1
            }
            val h = 3.0f + rng.nextFloat() * 2.6f
            val r = 2.1f + rng.nextFloat() * 1.3f
            val tint = tints[rng.nextInt(tints.size)]
            val turn = rng.nextFloat() * 6.283f
            val shadow = shade.getOrPut(key) { MeshBuilder(2048) }
            when (kind) {
                0 -> shadow.ellipsoid(tx, y + h * 1.3f, tz, r * 0.7f, h * 0.75f, r * 0.7f, 3, 5, tint)
                2 -> shadow.ellipsoid(tx, y + h + 1.4f, tz, r * 0.42f, h * 0.8f, r * 0.42f, 3, 5, tint)
                3 -> shadow.ellipsoid(tx + cos(turn), y + h + 2.6f, tz + sin(turn), 2.4f, 0.4f, 2.4f, 2, 6, tint)
                else -> shadow.ellipsoid(tx, y + h + r * 0.6f, tz, r * 0.95f, r * 0.7f, r * 0.95f, 3, 6, tint)
            }
            when (kind) {
                0 -> { // pine: tiers of drooping needle branches
                    val top = y + h * 2.1f
                    limb(wood, tx, y, tz, tx, top, tz, 0.34f, 0.06f, 6)
                    for (tier in 0 until 5) {
                        val f = tier / 5f
                        val by = y + h * 0.55f + (top - y - h * 0.55f) * f
                        val len = r * 1.25f * (1f - f * 0.72f)
                        for (k in 0 until 5) {
                            val a = turn + k * 1.2566f + tier * 0.63f
                            val dx = cos(a); val dz = sin(a)
                            val wx = -dz * len * 0.42f; val wz = dx * len * 0.42f
                            val ex = tx + dx * len; val ez = tz + dz * len
                            val iy = by + len * 0.42f; val ey = by - len * 0.12f
                            card(crown, PINE, tint,
                                tx - wx * 0.35f, iy, tz - wz * 0.35f, tx + wx * 0.35f, iy, tz + wz * 0.35f,
                                ex + wx, ey, ez + wz, ex - wx, ey, ez - wz, tx, by - 1f, tz, 0.5f)
                        }
                    }
                    clump(crown, rng, PINE, tint, tx, top + 0.2f, tz, 0.5f, 0.5f, 3, 0.7f)
                }
                2 -> { // poplar: tall narrow column
                    limb(wood, tx, y, tz, tx, y + h * 1.6f, tz, 0.3f, 0.08f, 6)
                    for (s in 0 until 5) clump(crown, rng, BROAD, tint, tx, y + 2.2f + s * h * 0.34f, tz,
                        r * (0.42f - s * 0.04f), 0.6f, 4, r * 0.55f)
                }
                3 -> { // palm: leaning trunk and arching fronds
                    val lean = 0.5f + rng.nextFloat() * 0.6f
                    val mx = tx + cos(turn) * lean * 0.4f; val mz = tz + sin(turn) * lean * 0.4f
                    val ex = tx + cos(turn) * lean * 1.3f; val ez = tz + sin(turn) * lean * 1.3f
                    val top = y + h + 2.6f
                    limb(wood, tx, y, tz, mx, y + (top - y) * 0.55f, mz, 0.3f, 0.23f, 7)
                    limb(wood, mx, y + (top - y) * 0.55f, mz, ex, top, ez, 0.23f, 0.18f, 7)
                    for (k in 0 until 9) {
                        val a = turn + k * 0.698f
                        val dx = cos(a); val dz = sin(a)
                        val wx = -dz * 0.8f; val wz = dx * 0.8f
                        val px = ex + dx * 1.7f; val pz = ez + dz * 1.7f; val py = top + 0.55f
                        val qx = ex + dx * 3.5f; val qz = ez + dz * 3.5f; val qy = top - 0.7f - (k % 3) * 0.3f
                        frond(crown, tint, ex, top, ez, px, py, pz, qx, qy, qz, wx, wz)
                    }
                }
                else -> { // oak: short trunk, spreading limbs, rounded crown
                    val fork = y + h * 0.7f
                    limb(wood, tx, y, tz, tx, fork, tz, 0.44f, 0.28f, 7)
                    val cy = y + h + r * 0.55f
                    for (k in 0 until 4) {
                        val a = turn + k * 1.571f
                        val ex = tx + cos(a) * r * 0.65f; val ez = tz + sin(a) * r * 0.65f
                        val ey = cy + (rng.nextFloat() - 0.35f) * r * 0.5f
                        limb(wood, tx, fork - 0.2f, tz, ex, ey, ez, 0.19f, 0.05f, 4)
                        clump(crown, rng, BROAD, tint, ex, ey, ez, r * 0.45f, r * 0.35f, 4, r * 0.62f)
                    }
                    clump(crown, rng, BROAD, tint, tx, cy + r * 0.35f, tz, r * 0.6f, r * 0.4f, 6, r * 0.68f)
                }
            }
            // shrubs and tufts at the foot, never on a road
            repeat(2) { n ->
                val a = turn + n * 2.6f + rng.nextFloat()
                val d = 1.3f + rng.nextFloat() * 2.4f
                val sx = tx + cos(a) * d; val sz = tz + sin(a) * d
                val hit = RoadNet.nearest(sx, sz, 14f)
                if (hit == null || hit.dist > hit.halfWidth + 1.5f) {
                    val gy = TerrainSystem.groundHeight(sx, sz)
                    if (n == 0 && kind != 0) clump(crown, rng, BROAD, tint, sx, gy + 0.4f, sz, 0.3f, 0.15f, 4, 0.55f)
                    else for (k in 0..1) upright(crown, TUFT, tint, sx, gy - 0.05f, sz, a + k * 1.571f, 0.65f, 0.75f)
                }
            }
        }
        return Result(trunks, leaves, shade)
    }

    /** Tapered limb between two points with wrapped bark. */
    private fun limb(m: MeshBuilder, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r0: Float, r1: Float, sides: Int) {
        val len = sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0))
        val v1 = len / 2f
        for (s in 0 until sides) {
            val a = s * 6.2832f / sides; val b = (s + 1) * 6.2832f / sides
            val ca = cos(a); val sa = sin(a); val cb = cos(b); val sb = sin(b)
            val u0 = s.toFloat() / sides; val u1 = (s + 1f) / sides
            fun p(cx: Float, cy: Float, cz: Float, r: Float, c: Float, sn: Float, u: Float, v: Float) =
                m.vertex(cx + c * r, cy, cz + sn * r, c, 0f, sn, u, v, 1f, 1f, 1f)
            p(x0, y0, z0, r0, ca, sa, u0, 0f); p(x1, y1, z1, r1, cb, sb, u1, v1); p(x0, y0, z0, r0, cb, sb, u1, 0f)
            p(x0, y0, z0, r0, ca, sa, u0, 0f); p(x1, y1, z1, r1, ca, sa, u0, v1); p(x1, y1, z1, r1, cb, sb, u1, v1)
        }
    }

    /** Randomly turned leaf cards filling a rounded volume. */
    private fun clump(m: MeshBuilder, rng: Random, cell: Int, tint: Int, cx: Float, cy: Float, cz: Float,
                      spread: Float, rise: Float, count: Int, size: Float) {
        repeat(count) {
            val ox = cx + (rng.nextFloat() - 0.5f) * 2f * spread
            val oy = cy + (rng.nextFloat() - 0.5f) * 2f * rise
            val oz = cz + (rng.nextFloat() - 0.5f) * 2f * spread
            val yaw = rng.nextFloat() * 6.283f
            val tilt = (rng.nextFloat() - 0.5f) * 2.2f
            val s = size * (0.85f + rng.nextFloat() * 0.35f)
            val ax = cos(yaw) * s; val az = sin(yaw) * s
            val bx = -sin(yaw) * sin(tilt) * s; val by = cos(tilt) * s; val bz = cos(yaw) * sin(tilt) * s
            card(m, cell, tint,
                ox - ax + bx, oy + by, oz - az + bz, ox + ax + bx, oy + by, oz + az + bz,
                ox + ax - bx, oy - by, oz + az - bz, ox - ax - bx, oy - by, oz - az - bz,
                cx, cy - rise, cz, 1f)
        }
    }

    private fun upright(m: MeshBuilder, cell: Int, tint: Int, x: Float, y: Float, z: Float, yaw: Float, half: Float, h: Float) {
        val ax = cos(yaw) * half; val az = sin(yaw) * half
        card(m, cell, tint, x - ax, y + h, z - az, x + ax, y + h, z + az, x + ax, y, z + az, x - ax, y, z - az, x, y - 1f, z, 0.6f)
    }

    private fun frond(m: MeshBuilder, tint: Int, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
                      cx: Float, cy: Float, cz: Float, wx: Float, wz: Float) {
        val u0 = (FROND % 2) * 0.5f; val v0 = (FROND / 2) * 0.5f
        fun p(x: Float, y: Float, z: Float, u: Float, v: Float, sway: Float) =
            m.vertex(x, y, z, 0f, 1f, 0f, u0 + u * 0.5f, v0 + v * 0.5f, MeshBuilder.red(tint), MeshBuilder.green(tint), MeshBuilder.blue(tint), sway)
        fun strip(px: Float, py: Float, pz: Float, qx: Float, qy: Float, qz: Float, ua: Float, ub: Float, sa: Float, sb: Float) {
            p(px - wx, py, pz - wz, ua, 0.02f, sa); p(px + wx, py, pz + wz, ua, 0.98f, sa); p(qx + wx, qy, qz + wz, ub, 0.98f, sb)
            p(px - wx, py, pz - wz, ua, 0.02f, sa); p(qx + wx, qy, qz + wz, ub, 0.98f, sb); p(qx - wx, qy, qz - wz, ub, 0.02f, sb)
        }
        strip(ax, ay, az, bx, by, bz, 0.02f, 0.5f, 0f, 0.5f)
        strip(bx, by, bz, cx, cy, cz, 0.5f, 0.98f, 0.5f, 1f)
    }

    /** Quad a-b (top) c-d (bottom). Normals point away from (ox,oy,oz) so crowns shade like volumes. */
    private fun card(
        m: MeshBuilder, cell: Int, tint: Int,
        ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float,
        ox: Float, oy: Float, oz: Float, sway: Float
    ) {
        val u0 = (cell % 2) * 0.5f + 0.004f; val v0 = (cell / 2) * 0.5f + 0.004f
        val r = MeshBuilder.red(tint); val g = MeshBuilder.green(tint); val b = MeshBuilder.blue(tint)
        fun p(x: Float, y: Float, z: Float, u: Float, v: Float, w: Float) {
            var nx = x - ox; var ny = y - oy; var nz = z - oz
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.01f)
            nx /= l; ny /= l; nz /= l
            m.vertex(x, y, z, nx, ny, nz, u0 + u * 0.492f, v0 + v * 0.492f, r, g, b, w)
        }
        val top = sway; val bottom = if (cell == TUFT) 0f else sway * 0.6f
        p(ax, ay, az, 0f, 0f, top); p(bx, by, bz, 1f, 0f, top); p(cx, cy, cz, 1f, 1f, bottom)
        p(ax, ay, az, 0f, 0f, top); p(cx, cy, cz, 1f, 1f, bottom); p(dx, dy, dz, 0f, 1f, bottom)
    }
}
