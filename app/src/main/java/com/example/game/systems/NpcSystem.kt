package com.example.game.systems

import com.example.game.ColliderBox
import com.example.game.OutfitStyle
import com.example.game.world.CityLayout
import com.example.game.world.TerrainSystem
import com.example.game.world.RoadNet
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.random.Random

class NpcAgent(
    val id: Int,
    val name: String,
    val outfitIndex: Int,
    var x: Float,
    var z: Float,
    var yaw: Float,
    var dirX: Float,
    var dirZ: Float,
    val baseSpeed: Float,
    var animPhase: Float,
    val scale: Float,
    val greeting: String
) {
    var curSpeed: Float = 0f
    var greetingTimer: Float = 0f
    var fleeTimer: Float = 0f
    var fleeDirX: Float = 0f
    var fleeDirZ: Float = 1f
    var ejectedTimer: Float = 0f
    var hp: Float = 100f
    // Pavement route: walking along [edge] from [fromNode], on one [side] of the road.
    var edge: RoadNet.Edge? = null
    var fromNode: Int = 0
    var side: Float = 1f
    var waitTimer: Float = 0f
}

/**
 * Dynamic pedestrian streaming system for the 3.2 km × 3.2 km RYONS world.
 * - 8 diverse outfits across 4 distinct hairstyles.
 * - Reacts to speeding vehicles (evasive step-back), carjacking, and gunfire.
 * - Distance-tiered AI updates keep FPS high on low-end Android devices.
 */
class NpcSystem {
    val agents = mutableListOf<NpcAgent>()
    private val rng = Random(707)
    private var tickCounter = 0

    val npcOutfits: List<OutfitStyle> = listOf(
        OutfitStyle("npc_0", "Business", 0, 0xFF283444.toInt(), 0xFFECEAE4.toInt(), 0xFF202731.toInt(), 0xFF2E2723.toInt(), 0xFFE2B86A.toInt(), 0xFF231D18.toInt(), 0xFFCFA082.toInt(), 0),
        OutfitStyle("npc_1", "Terracotta", 0, 0xFFA6523E.toInt(), 0xFFF0ECE4.toInt(), 0xFF2E3848.toInt(), 0xFFDDD8CE.toInt(), 0xFFE6A24C.toInt(), 0xFF1E1713.toInt(), 0xFFBC8666.toInt(), 3),
        OutfitStyle("npc_2", "Sage", 0, 0xFF567360.toInt(), 0xFFEDE8DF.toInt(), 0xFF34383F.toInt(), 0xFF7D5D42.toInt(), 0xFFE2B86A.toInt(), 0xFF423023.toInt(), 0xFFD8AE90.toInt(), 1),
        OutfitStyle("npc_3", "Denim", 0, 0xFF33557D.toInt(), 0xFFCFD6DE.toInt(), 0xFF1E222A.toInt(), 0xFFE0DDD6.toInt(), 0xFF4FB0C6.toInt(), 0xFF2A211C.toInt(), 0xFF9F6E52.toInt(), 2),
        OutfitStyle("npc_4", "Camel", 0, 0xFFB08E62.toInt(), 0xFF2B313B.toInt(), 0xFF232830.toInt(), 0xFFE5E0D6.toInt(), 0xFFE06D5D.toInt(), 0xFF181412.toInt(), 0xFFCA9B7C.toInt(), 1),
        OutfitStyle("npc_5", "Burgundy", 0, 0xFF6B323C.toInt(), 0xFFE8E2D8.toInt(), 0xFF242830.toInt(), 0xFFDDD8CE.toInt(), 0xFFE2B86A.toInt(), 0xFF38281E.toInt(), 0xFFD2A384.toInt(), 3),
        OutfitStyle("npc_6", "Medic", 0, 0xFF265C82.toInt(), 0xFFF2F5F8.toInt(), 0xFF1E3245.toInt(), 0xFFECEAE4.toInt(), 0xFFD93C32.toInt(), 0xFF221C17.toInt(), 0xFFC59676.toInt(), 0),
        OutfitStyle("npc_7", "Forest", 0, 0xFF354A38.toInt(), 0xFFD9D4C8.toInt(), 0xFF2B2D30.toInt(), 0xFF5E422A.toInt(), 0xFFE6A24C.toInt(), 0xFF1B1612.toInt(), 0xFFAD7B5E.toInt(), 2)
    )

    private val names = listOf(
        "Aarav", "Maya", "Liam", "Sora", "Devon", "Elena", "Rohan", "Hana",
        "Noah", "Chloe", "Omar", "Clara", "Kenji", "Priya", "Lucas", "Zara"
    )
    private val greetings = listOf(
        "Head west up to Blackstone Mountains and Apex Circuit!",
        "Crystal Dam above Sapphire Lake feeds the entire valley.",
        "Auto Garage south of the square paints and repairs all 12 rides.",
        "Take the bridges southeast to Southport Peninsula Harbor!",
        "Drive over the coastal bridge to visit Harbor Key Lighthouse."
    )

    init {
        for (i in 0 until 36) {
            val a = NpcAgent(
                id = i,
                name = names[i % names.size],
                outfitIndex = i % npcOutfits.size,
                x = 0f, z = 0f, yaw = 0f, dirX = 1f, dirZ = 0f,
                baseSpeed = 1.1f + rng.nextFloat() * 0.55f,
                animPhase = rng.nextFloat() * 6.28f,
                scale = 0.94f + rng.nextFloat() * 0.11f,
                greeting = greetings[i % greetings.size]
            )
            respawnAroundPlayer(a, CityLayout.PLAYER_SPAWN_X, CityLayout.PLAYER_SPAWN_Z, if (i < 12) 6f else 26f, if (i < 12) 55f else 135f)
            agents.add(a)
        }
    }

    fun spawnEjectedDriver(x: Float, z: Float, outDirX: Float, outDirZ: Float, outfitIndex: Int) {
        val slot = agents.lastOrNull() ?: return
        slot.x = x
        slot.z = z
        slot.fleeDirX = outDirX
        slot.fleeDirZ = outDirZ
        slot.ejectedTimer = 0.85f
        slot.fleeTimer = 8.0f
        slot.greetingTimer = 0f
        slot.yaw = Math.toDegrees(atan2(-outDirX.toDouble(), -outDirZ.toDouble())).toFloat()
        slot.animPhase = 0f
        slot.hp = 100f
        slot.curSpeed = 3.2f
    }

    fun triggerPanicNear(sx: Float, sz: Float, radius: Float) {
        for (a in agents) {
            val dx = a.x - sx; val dz = a.z - sz
            val d = hypot(dx, dz)
            if (d < radius && d > 0.01f) {
                a.fleeDirX = dx / d
                a.fleeDirZ = dz / d
                a.fleeTimer = 6.5f + rng.nextFloat() * 3f
            }
        }
    }

    fun update(
        dt: Float,
        maxActive: Int,
        playerX: Float,
        playerZ: Float,
        colliders: List<ColliderBox>,
        traffic: TrafficSystem,
        maxCars: Int
    ) {
        tickCounter++
        val count = maxActive.coerceAtMost(agents.size)
        val carCount = (maxCars + traffic.parkedCount).coerceAtMost(traffic.cars.size)

        for (i in 0 until count) {
            val a = agents[i]
            val pDist = hypot(a.x - playerX, a.z - playerZ)

            if (a.ejectedTimer <= 0f && pDist > 120f) {
                // after a jump across the map refill the streets nearby, otherwise appear out of sight
                if (pDist > 180f) respawnAroundPlayer(a, playerX, playerZ, 8f, 70f)
                else respawnAroundPlayer(a, playerX, playerZ, 45f, 100f)
                continue
            }

            // Distance-tiered AI throttling
            val stepDt: Float
            if (pDist > 92f && a.ejectedTimer <= 0f && a.fleeTimer <= 0f) {
                if ((tickCounter + i) % 3 != 0) continue
                stepDt = dt * 3f
            } else {
                stepDt = dt
            }

            if (a.greetingTimer > 0f) {
                a.greetingTimer -= stepDt
                a.curSpeed = 0f
                val targetYaw = Math.toDegrees(atan2((playerX - a.x).toDouble(), (playerZ - a.z).toDouble())).toFloat()
                a.yaw = lerpAngle(a.yaw, targetYaw, (stepDt * 6f).coerceAtMost(1f))
                a.animPhase += stepDt * 1.4f
                continue
            }

            // Standing for a moment, usually outside a shop.
            if (a.waitTimer > 0f) {
                if (a.fleeTimer <= 0f && a.ejectedTimer <= 0f) {
                    a.waitTimer -= stepDt
                    a.curSpeed = 0f
                    a.animPhase += stepDt * 1.4f
                    continue
                }
                a.waitTimer = 0f
            }

            var dx = a.dirX
            var dz = a.dirZ
            var desiredSpeed = a.baseSpeed

            if (a.fleeTimer <= 0f && a.ejectedTimer <= 0f) {
                followPavement(a)
                dx = a.dirX; dz = a.dirZ
                if (a.edge?.urban == true && rng.nextFloat() < 0.02f * stepDt) {
                    a.waitTimer = 3f + rng.nextFloat() * 6f
                    // face the shopfronts
                    a.edge?.let { e ->
                        val o = RoadNet.nodes[e.other(a.fromNode)]
                        val n = RoadNet.nodes[a.fromNode]
                        val len = hypot(o.x - n.x, o.z - n.z).coerceAtLeast(0.1f)
                        a.yaw = Math.toDegrees(atan2((-(o.z - n.z) / len * a.side).toDouble(), ((o.x - n.x) / len * a.side).toDouble())).toFloat()
                    }
                }
                // Keep clear of other pedestrians ahead by stepping to the right.
                for (j in 0 until count) {
                    if (j == i) continue
                    val o = agents[j]
                    val ox = o.x - a.x; val oz = o.z - a.z
                    val d = hypot(ox, oz)
                    if (d < 1.3f && d > 0.01f && ox * dx + oz * dz > 0f) {
                        val push = (1.3f - d) * 1.4f
                        dx += -a.dirZ * push
                        dz += a.dirX * push
                    }
                }
            }

            if (a.ejectedTimer > 0f) {
                a.ejectedTimer -= stepDt
                dx = a.fleeDirX; dz = a.fleeDirZ
                desiredSpeed = 2.6f
            } else if (a.fleeTimer > 0f) {
                a.fleeTimer -= stepDt
                dx = a.fleeDirX; dz = a.fleeDirZ
                desiredSpeed = 5.4f
            } else if (pDist < 85f) {
                // Step back/dodge when a fast vehicle approaches closely
                for (ci in 0 until carCount) {
                    val c = traffic.cars[ci]
                    if (abs(c.speed) < 6.5f) continue
                    val cdx = a.x - c.x; val cdz = a.z - c.z
                    val cd = hypot(cdx, cdz)
                    if (cd < 10.5f && cd > 0.1f) {
                        a.fleeDirX = cdx / cd
                        a.fleeDirZ = cdz / cd
                        a.fleeTimer = 2.2f
                        dx = a.fleeDirX; dz = a.fleeDirZ
                        desiredSpeed = 4.6f
                        break
                    }
                }
            }

            val px = a.x - playerX; val pz = a.z - playerZ
            if (pDist < 2.2f && pDist > 0.01f && a.fleeTimer <= 0f) {
                dx += (px / pDist) * 1.3f
                dz += (pz / pDist) * 1.3f
                if (pDist < 1.25f) desiredSpeed = 0f
            }

            val norm = hypot(dx, dz).coerceAtLeast(0.01f)
            dx /= norm; dz /= norm

            a.curSpeed += (desiredSpeed - a.curSpeed) * (stepDt * 7f).coerceAtMost(1f)
            val stepX = dx * a.curSpeed * stepDt
            val stepZ = dz * a.curSpeed * stepDt
            val rad = 0.46f

            var blocked = false
            if (!hitsObstacle(a.x + stepX, a.z, rad, colliders, traffic, maxCars)) {
                a.x += stepX
            } else blocked = true
            if (!hitsObstacle(a.x, a.z + stepZ, rad, colliders, traffic, maxCars)) {
                a.z += stepZ
            } else blocked = true

            if (blocked) {
                if (a.fleeTimer > 0f) {
                    val tx = -a.fleeDirZ; val tz = a.fleeDirX
                    val turn = if (rng.nextBoolean()) 1f else -1f
                    a.fleeDirX = tx * turn; a.fleeDirZ = tz * turn
                } else {
                    // something in the way: head back the way we came
                    a.edge?.let { e -> a.fromNode = e.other(a.fromNode); a.side = -a.side }
                }
            }

            if (a.curSpeed > 0.15f) {
                val desiredYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                a.yaw = lerpAngle(a.yaw, desiredYaw, (stepDt * 8f).coerceAtMost(1f))
                a.animPhase += stepDt * a.curSpeed / 1.4f * 6.2831855f
            } else {
                a.animPhase += stepDt * 1.3f
            }
        }
    }

    private fun hitsObstacle(
        x: Float, z: Float, r: Float,
        colliders: List<ColliderBox>,
        traffic: TrafficSystem, maxCars: Int
    ): Boolean {
        val gy = TerrainSystem.groundHeight(x, z)
        for (c in colliders) {
            if (x + r > c.minX && x - r < c.maxX && z + r > c.minZ && z - r < c.maxZ) {
                if (c.minY > 1f && (gy + 1.6f <= c.minY || gy + 0.1f >= c.maxY)) continue
                if (c.minY <= 1f && c.maxY < 20f && gy >= c.maxY) continue
                return true
            }
        }
        return traffic.hitsAnyCarOBB(x, z, r, maxCars, -1)
    }

    /** Distance from the road centre to where people walk. */
    private fun lane(e: RoadNet.Edge, id: Int): Float {
        val jitter = ((id * 37) % 10) / 10f - 0.5f
        return e.halfWidth + if (e.urban) CityLayout.SIDEWALK_WIDTH * 0.5f + jitter * 1.8f else 1.4f + jitter
    }

    /** Steers towards a point a few metres ahead on the pavement, picking a new street at junctions. */
    private fun followPavement(a: NpcAgent) {
        var e = a.edge
        if (e == null || RoadNet.nodes[a.fromNode].let { hypot(it.x - a.x, it.z - a.z) } > e.length + 30f) {
            val hit = RoadNet.nearest(a.x, a.z, 40f) ?: return
            e = hit.edge
            a.edge = e
            a.fromNode = e.a
        }
        val from = RoadNet.nodes[a.fromNode]
        val to = RoadNet.nodes[e.other(a.fromNode)]
        val len = hypot(to.x - from.x, to.z - from.z).coerceAtLeast(0.1f)
        var ux = (to.x - from.x) / len; var uz = (to.z - from.z) / len
        val off = lane(e, a.id)
        val t = ((a.x - from.x) * ux + (a.z - from.z) * uz).coerceIn(0f, len)

        if (t > len - 1.5f) {
            val nodeIndex = e.other(a.fromNode)
            val options = to.links.filter { it !== e && !it.bridge }
            val next = if (options.isEmpty()) e else options[rng.nextInt(options.size)]
            a.fromNode = nodeIndex
            a.edge = next
            val other = RoadNet.nodes[next.other(nodeIndex)]
            val nLen = hypot(other.x - to.x, other.z - to.z).coerceAtLeast(0.1f)
            ux = (other.x - to.x) / nLen; uz = (other.z - to.z) / nLen
            val ahead = minOf(nLen, 8f)
            val nOff = lane(next, a.id)
            // stay on whichever pavement is closer, so people cross only when they must
            fun dist(side: Float) = hypot(to.x + ux * ahead - uz * side * nOff - a.x, to.z + uz * ahead + ux * side * nOff - a.z)
            a.side = if (dist(1f) <= dist(-1f)) 1f else -1f
            return
        }

        val look = minOf(len, t + 3f)
        val tx = from.x + ux * look - uz * a.side * off
        val tz = from.z + uz * look + ux * a.side * off
        val d = hypot(tx - a.x, tz - a.z)
        if (d > 0.05f) {
            a.dirX = (tx - a.x) / d
            a.dirZ = (tz - a.z) / d
        }
    }

    private fun respawnAroundPlayer(a: NpcAgent, px: Float, pz: Float, minR: Float, maxR: Float) {
        // on a pavement near the player: busy in town, sparse in villages and countryside
        val nodes = RoadNet.nodes
        var placed = false
        for (attempt in 0 until 900) {
            val i = rng.nextInt(nodes.size)
            val n = nodes[i]
            val d = hypot(n.x - px, n.z - pz)
            if (d < minR || d > maxR || n.links.isEmpty()) continue
            val e = n.links[rng.nextInt(n.links.size)]
            if (e.bridge || (!e.urban && rng.nextFloat() < 0.85f) || (n.y > 30f && rng.nextFloat() < 0.8f)) continue
            val o = nodes[e.other(i)]
            val len = hypot(o.x - n.x, o.z - n.z).coerceAtLeast(0.1f)
            val ux = (o.x - n.x) / len; val uz = (o.z - n.z) / len
            val side = if (rng.nextBoolean()) 1f else -1f
            val t = rng.nextFloat() * len
            val off = lane(e, a.id)
            val x = n.x + ux * t - uz * side * off
            val z = n.z + uz * t + ux * side * off
            if (TerrainSystem.isAnyWaterBody(x, z, 2f)) continue
            a.x = x; a.z = z; a.edge = e; a.fromNode = i; a.side = side
            a.dirX = ux; a.dirZ = uz
            placed = true
            break
        }
        if (!placed) {
            // nothing suitable nearby (deep countryside): wait out of sight
            a.x = px + 400f; a.z = pz + 400f; a.edge = null
        }
        a.fleeTimer = 0f; a.ejectedTimer = 0f; a.greetingTimer = 0f; a.hp = 100f
        a.waitTimer = 0f
        a.curSpeed = a.baseSpeed
    }

    fun nearestNpc(px: Float, pz: Float, maxActive: Int, maxDist: Float): NpcAgent? {
        val count = maxActive.coerceAtMost(agents.size)
        var best: NpcAgent? = null
        var bestD = maxDist
        for (i in 0 until count) {
            val a = agents[i]
            val d = hypot(a.x - px, a.z - pz)
            if (d < bestD) { bestD = d; best = a }
        }
        return best
    }

    fun checkRayHit(ox: Float, oz: Float, dx: Float, dz: Float, maxRange: Float, maxActive: Int): Pair<NpcAgent, Float>? {
        val count = maxActive.coerceAtMost(agents.size)
        var best: NpcAgent? = null
        var bestDist = maxRange
        for (i in 0 until count) {
            val a = agents[i]
            val tx = a.x - ox; val tz = a.z - oz
            val proj = tx * dx + tz * dz
            if (proj <= 0.8f || proj > bestDist) continue
            val lat = abs(tx * -dz + tz * dx)
            if (lat < 0.72f) {
                bestDist = proj
                best = a
            }
        }
        return best?.let { it to bestDist }
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return a + diff * t
    }
}
