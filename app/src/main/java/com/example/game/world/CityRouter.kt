package com.example.game.world

import com.example.game.RoutePoint
import com.example.game.world.CityLayout.RoadTier
import java.util.PriorityQueue
import kotlin.math.hypot

/** A* over the real road graph. */
object CityRouter {
    private class Q(val id: Int, val f: Float) : Comparable<Q> {
        override fun compareTo(other: Q) = f.compareTo(other.f)
    }

    private fun dry(ax: Float, az: Float, bx: Float, bz: Float): Boolean {
        val n = (hypot(bx - ax, bz - az) / 8f).toInt()
        for (i in 1 until n) {
            val x = ax + (bx - ax) * i / n; val z = az + (bz - az) * i / n
            if (TerrainSystem.isAnyWaterBody(x, z, -2f)) return false
        }
        return true
    }

    /** Nearest road node, preferring one that can be reached without crossing water. */
    fun nearestNode(x: Float, z: Float): Int {
        val order = RoadNet.nodes.indices
            .filter { RoadNet.nodes[it].links.isNotEmpty() }
            .sortedBy { val n = RoadNet.nodes[it]; hypot(n.x - x, n.z - z) }
        return order.take(40).firstOrNull { val n = RoadNet.nodes[it]; dry(x, z, n.x, n.z) } ?: order.first()
    }

    fun computeRoadRoute(startX: Float, startZ: Float, endX: Float, endZ: Float): Pair<List<RoutePoint>, Int> {
        val nodes = RoadNet.nodes
        val start = nearestNode(startX, startZ)
        val goal = nearestNode(endX, endZ)
        val g = FloatArray(nodes.size) { Float.MAX_VALUE }
        val from = IntArray(nodes.size) { -1 }
        fun h(i: Int) = hypot(nodes[i].x - nodes[goal].x, nodes[i].z - nodes[goal].z) * 0.85f
        val open = PriorityQueue<Q>()
        g[start] = 0f
        open.add(Q(start, h(start)))
        while (open.isNotEmpty()) {
            val q = open.poll()!!
            val cur = q.id
            if (cur == goal) break
            if (q.f > g[cur] + h(cur) + 0.01f) continue
            for (e in nodes[cur].links) {
                val next = e.other(cur)
                val factor = when (e.tier) {
                    RoadTier.HIGHWAY -> 0.85f
                    RoadTier.AVENUE -> 0.95f
                    RoadTier.LOCAL -> 1f
                    RoadTier.RURAL -> 1.25f
                }
                val cost = g[cur] + e.length * factor
                if (cost < g[next]) {
                    g[next] = cost; from[next] = cur
                    open.add(Q(next, cost + h(next)))
                }
            }
        }
        val path = ArrayList<RoutePoint>()
        var c = goal
        while (c >= 0) {
            path.add(RoutePoint(nodes[c].x, nodes[c].z))
            if (c == start) break
            c = from[c]
        }
        path.reverse()
        val pts = ArrayList<RoutePoint>(path.size + 2)
        pts.add(RoutePoint(startX, startZ))
        pts.addAll(path)
        if (dry(path.last().x, path.last().z, endX, endZ)) pts.add(RoutePoint(endX, endZ))
        var dist = 0f
        for (i in 1 until pts.size) dist += hypot(pts[i].x - pts[i - 1].x, pts[i].z - pts[i - 1].z)
        return pts to dist.toInt()
    }
}
