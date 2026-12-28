package com.example.game.world

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The one terrain surface. The 3D mesh is built from these samples and the player, cars and people
 * stand on the same triangles, so nothing sinks into or floats above a hillside. Hills, mountains
 * and shorelines are sampled finer than flat land, and the ground is cut away under every road.
 */
object TerrainGrid {
    const val CELLS = 160
    const val STEP = 22.5f
    private const val MIN = -1800f

    /** [f] sub-divisions per side, [h] holds (f+1)x(f+1) heights row by row. */
    class Cell(val f: Int, val h: FloatArray)

    private val cells: Array<Cell> by lazy { build() }

    fun cell(i: Int, j: Int): Cell = cells[j * CELLS + i]

    fun heightAt(x: Float, z: Float): Float {
        val gx = ((x - MIN) / STEP).coerceIn(0f, CELLS - 0.001f)
        val gz = ((z - MIN) / STEP).coerceIn(0f, CELLS - 0.001f)
        val i = gx.toInt(); val j = gz.toInt()
        val c = cells[j * CELLS + i]
        val lx = (gx - i) * c.f; val lz = (gz - j) * c.f
        val u = min(lx.toInt(), c.f - 1); val v = min(lz.toInt(), c.f - 1)
        val fu = lx - u; val fv = lz - v
        val n = c.f + 1
        val h00 = c.h[v * n + u]; val h10 = c.h[v * n + u + 1]
        val h01 = c.h[(v + 1) * n + u]; val h11 = c.h[(v + 1) * n + u + 1]
        // same diagonal as the rendered triangles
        return if (fv >= fu) h00 + (h01 - h00) * fv + (h11 - h01) * fu
        else h00 + (h10 - h00) * fu + (h11 - h10) * fv
    }

    private fun sample(x: Float, z: Float): Float {
        var h = TerrainSystem.rawTerrainHeight(x, z)
        // broken rock on the higher slopes
        if (h > 6f) h += (TerrainSystem.noise(x / 13f, z / 13f) - 0.5f) * 3.4f * TerrainSystem.smoothstep(6f, 34f, h)
        return if (TerrainSystem.waterDistance(x, z) > -3f) max(h, -0.45f) else h
    }

    private fun build(): Array<Cell> {
        val n = CELLS + 1
        val corner = FloatArray(n * n) { sample(MIN + (it % n) * STEP, MIN + (it / n) * STEP) }
        val out = Array(CELLS * CELLS) { c ->
            val i = c % CELLS; val j = c / CELLS
            val x0 = MIN + i * STEP; val z0 = MIN + j * STEP
            val own = floatArrayOf(corner[j * n + i], corner[j * n + i + 1], corner[(j + 1) * n + i], corner[(j + 1) * n + i + 1])
            val mid = sample(x0 + STEP / 2f, z0 + STEP / 2f)
            var lo = mid; var hi = mid
            for (h in own) { lo = min(lo, h); hi = max(hi, h) }
            var wLo = Float.MAX_VALUE; var wHi = -Float.MAX_VALUE
            for (v in 0..2) for (u in 0..2) {
                val w = TerrainSystem.waterDistance(x0 + u * STEP / 2f, z0 + v * STEP / 2f)
                wLo = min(wLo, w); wHi = max(wHi, w)
            }
            val f = when {
                wLo < -3f && wHi > -3f -> 6
                hi - lo > 4f || hi > 10f -> 3
                else -> 1
            }
            val sub = STEP / f
            Cell(f, if (f == 1) own else FloatArray((f + 1) * (f + 1)) { sample(x0 + (it % (f + 1)) * sub, z0 + (it / (f + 1)) * sub) })
        }

        // Cut the ground away under every road so no hillside can cover or block it.
        for (e in RoadNet.edges) {
            if (e.bridge) continue
            val a = RoadNet.nodes[e.a]; val b = RoadNet.nodes[e.b]
            val steps = max(1, (e.length / 3f).toInt())
            for (s in 0..steps) {
                val t = s / steps.toFloat()
                carve(out, a.x + (b.x - a.x) * t, a.z + (b.z - a.z) * t, e.halfWidth, a.y + (b.y - a.y) * t - 0.35f)
            }
        }

        // One height per shared corner.
        for (cj in 0..CELLS) for (ci in 0..CELLS) {
            var m = Float.MAX_VALUE
            for (dj in -1..0) for (di in -1..0) {
                val i = ci + di; val j = cj + dj
                if (i !in 0 until CELLS || j !in 0 until CELLS) continue
                val c = out[j * CELLS + i]
                m = min(m, c.h[(if (dj == -1) c.f else 0) * (c.f + 1) + (if (di == -1) c.f else 0)])
            }
            for (dj in -1..0) for (di in -1..0) {
                val i = ci + di; val j = cj + dj
                if (i !in 0 until CELLS || j !in 0 until CELLS) continue
                val c = out[j * CELLS + i]
                c.h[(if (dj == -1) c.f else 0) * (c.f + 1) + (if (di == -1) c.f else 0)] = m
            }
        }

        // Finer cells follow their coarser neighbour's edge, so there are no cracks.
        for (j in 0 until CELLS) for (i in 0 until CELLS) {
            val c = out[j * CELLS + i]
            if (c.f == 1) continue
            for (side in 0..3) {
                val ni = i + when (side) { 0 -> -1; 1 -> 1; else -> 0 }
                val nj = j + when (side) { 2 -> -1; 3 -> 1; else -> 0 }
                if (ni !in 0 until CELLS || nj !in 0 until CELLS) continue
                val nb = out[nj * CELLS + ni]
                if (nb.f >= c.f) continue
                for (t in 0..c.f) {
                    val p = t * nb.f / c.f.toFloat()
                    val k = min(floor(p).toInt(), nb.f - 1)
                    val a = edge(nb, side xor 1, k); val b = edge(nb, side xor 1, k + 1)
                    c.h[edgeIndex(c, side, t)] = a + (b - a) * (p - k)
                }
            }
        }
        return out
    }

    /** Sides: 0 west, 1 east, 2 north (low z), 3 south. */
    private fun edgeIndex(c: Cell, side: Int, t: Int): Int = when (side) {
        0 -> t * (c.f + 1)
        1 -> t * (c.f + 1) + c.f
        2 -> t
        else -> c.f * (c.f + 1) + t
    }

    private fun edge(c: Cell, side: Int, t: Int) = c.h[edgeIndex(c, side, t)]

    private fun carve(out: Array<Cell>, x: Float, z: Float, half: Float, limit: Float) {
        val far = half + STEP * 1.45f
        val i0 = ((x - far - MIN) / STEP).toInt().coerceIn(0, CELLS - 1)
        val i1 = ((x + far - MIN) / STEP).toInt().coerceIn(0, CELLS - 1)
        val j0 = ((z - far - MIN) / STEP).toInt().coerceIn(0, CELLS - 1)
        val j1 = ((z + far - MIN) / STEP).toInt().coerceIn(0, CELLS - 1)
        for (j in j0..j1) for (i in i0..i1) {
            val c = out[j * CELLS + i]
            val sub = STEP / c.f
            val reach = half + sub * 1.45f
            for (v in 0..c.f) {
                val dz = MIN + j * STEP + v * sub - z
                for (u in 0..c.f) {
                    val dx = MIN + i * STEP + u * sub - x
                    val k = v * (c.f + 1) + u
                    if (c.h[k] > limit && dx * dx + dz * dz < reach * reach) c.h[k] = limit
                }
            }
        }
    }
}
