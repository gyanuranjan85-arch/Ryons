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
                baseSpeed = 1.45f + rng.nextFloat() * 0.7f,
                animPhase = rng.nextFloat() * 6.28f,
                scale = 0.94f + rng.nextFloat() * 0.11f,
                greeting = greetings[i % greetings.size]
            )
            if (i < 10) {
                val angle = (i / 10f) * 6.28318f
                val r = 14f + rng.nextFloat() * 24f
                a.x = CityLayout.PLAYER_SPAWN_X + kotlin.math.cos(angle) * r
                a.z = CityLayout.PLAYER_SPAWN_Z + kotlin.math.sin(angle) * r
                a.dirX = if (rng.nextBoolean()) 1f else -1f
                a.dirZ = if (rng.nextBoolean()) 0.3f else -0.3f
            } else {
                respawnAroundPlayer(a, CityLayout.PLAYER_SPAWN_X, CityLayout.PLAYER_SPAWN_Z, 26f, 135f)
            }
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

            if (a.ejectedTimer <= 0f && pDist > 170f) {
                respawnAroundPlayer(a, playerX, playerZ, 70f, 142f)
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

            var dx = a.dirX
            var dz = a.dirZ
            var desiredSpeed = a.baseSpeed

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
                val tx = -a.dirZ; val tz = a.dirX
                a.dirX = if (rng.nextBoolean()) tx else -tx
                a.dirZ = if (rng.nextBoolean()) tz else -tz
                if (a.fleeTimer > 0f) {
                    a.fleeDirX = a.dirX; a.fleeDirZ = a.dirZ
                }
            }

            if (a.fleeTimer <= 0f && a.ejectedTimer <= 0f && rng.nextFloat() < 0.008f) {
                val rot = if (rng.nextBoolean()) 1f else -1f
                val nx = -a.dirZ * rot; val nz = a.dirX * rot
                a.dirX = nx; a.dirZ = nz
            }

            if (a.curSpeed > 0.15f) {
                val desiredYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                a.yaw = lerpAngle(a.yaw, desiredYaw, (stepDt * 8f).coerceAtMost(1f))
                a.animPhase += stepDt * a.curSpeed * 3.8f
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

    private fun respawnAroundPlayer(a: NpcAgent, px: Float, pz: Float, minR: Float, maxR: Float) {
        // walk beside a real road, never in water; busier near settlements
        var cx = px; var cz = pz
        val nodes = RoadNet.nodes
        for (attempt in 0 until 500) {
            val i = rng.nextInt(nodes.size)
            val n = nodes[i]
            val d = hypot(n.x - px, n.z - pz)
            if (d < minR || d > maxR) continue
            val e = n.links[rng.nextInt(n.links.size)]
            if (e.bridge || (!e.urban && rng.nextFloat() < 0.7f)) continue
            val o = nodes[e.other(i)]
            val len = hypot(o.x - n.x, o.z - n.z).coerceAtLeast(0.1f)
            val ux = (o.x - n.x) / len; val uz = (o.z - n.z) / len
            val side = if (rng.nextBoolean()) e.halfWidth + 2f else -(e.halfWidth + 2f)
            val x = n.x - uz * side; val z = n.z + ux * side
            if (TerrainSystem.isAnyWaterBody(x, z, 3f)) continue
            cx = x; cz = z
            a.dirX = ux; a.dirZ = uz
            break
        }
        a.x = cx; a.z = cz
        a.fleeTimer = 0f; a.ejectedTimer = 0f; a.greetingTimer = 0f; a.hp = 100f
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
