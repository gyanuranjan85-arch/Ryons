package com.example

import com.example.game.world.CityLayout
import com.example.game.world.ColliderGrid
import com.example.game.world.CityRouter
import com.example.game.world.RoadNet
import com.example.game.world.TerrainSystem
import com.example.game.world.WorldLocations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class WorldIntegrityTest {
    @Test
    fun locationDatabase_isStableAndInBounds() {
        val all = WorldLocations.ALL
        assertTrue(all.size >= 70)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(all.all { it.x in -1800f..1800f && it.z in -1800f..1800f })
    }

    @Test
    fun roadNetwork_isOneConnectedPieceWithoutDeadEnds() {
        assertTrue(RoadNet.nodes.all { it.links.size >= 2 })
        val seen = hashSetOf(0)
        val stack = ArrayDeque(listOf(0))
        while (stack.isNotEmpty()) {
            val n = stack.removeLast()
            for (e in RoadNet.nodes[n].links) if (seen.add(e.other(n))) stack.add(e.other(n))
        }
        assertEquals(RoadNet.nodes.size, seen.size)
    }

    @Test
    fun roads_haveDriveableGradientsAndDryDecks() {
        for (e in RoadNet.edges) {
            val a = RoadNet.nodes[e.a]; val b = RoadNet.nodes[e.b]
            assertTrue(abs(a.y - b.y) <= maxOf(e.length, 4f) * 0.2f)
            val x = (a.x + b.x) / 2f; val z = (a.z + b.z) / 2f
            assertTrue("road under water at $x,$z", !TerrainSystem.isBlockedWater(x, z, TerrainSystem.groundHeight(x, z)))
        }
    }

    @Test
    fun gps_reachesEveryLocationAlongRoads() {
        for (loc in WorldLocations.ALL) {
            val (points, metres) = CityRouter.computeRoadRoute(CityLayout.PLAYER_SPAWN_X, CityLayout.PLAYER_SPAWN_Z, loc.x, loc.z)
            assertTrue("no route to ${loc.id}", points.size >= 2)
            // every leg between the two off-road ends must be a short road segment
            for (i in 2 until points.size - 1) {
                assertTrue(hypot(points[i].x - points[i - 1].x, points[i].z - points[i - 1].z) < 40f)
            }
            assertTrue(metres >= 0)
        }
    }

    @Test
    fun buildings_areClearOfRoadsAndWater() {
        for (b in CityLayout.BUILDINGS) {
            assertTrue(!TerrainSystem.isAnyWaterBody(b.cx, b.cz))
            val hit = RoadNet.nearest(b.cx, b.cz, 40f) ?: continue
            assertTrue("${b.style} on road at ${b.cx},${b.cz}", hit.dist >= hit.halfWidth + minOf(b.w, b.d) / 2f - 1f)
        }
    }

    @Test
    fun solidThings_blockAndRoadsStayClear() {
        val grid = ColliderGrid(CityLayout.buildColliders())
        fun solid(x: Float, z: Float) = grid.hits(x, z, 0.48f, TerrainSystem.groundHeight(x, z))
        for (b in CityLayout.BUILDINGS) assertTrue("walk-through building at ${b.cx},${b.cz}", solid(b.cx, b.cz))
        for ((x, z) in CityLayout.TREE_POSITIONS) assertTrue("walk-through tree at $x,$z", solid(x, z))
        for (e in RoadNet.edges) {
            val a = RoadNet.nodes[e.a]; val b = RoadNet.nodes[e.b]
            val x = (a.x + b.x) / 2f; val z = (a.z + b.z) / 2f
            assertTrue("road blocked at $x,$z", !solid(x, z))
        }
    }
}
