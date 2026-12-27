package com.example.game.systems

import com.example.game.entities.VehicleMesh
import com.example.game.world.CityLayout
import com.example.game.world.RoadNet
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.random.Random

class TrafficCar(
    val id: Int,
    val meshIndex: Int,
    val type: VehicleMesh.VehicleType,
    var x: Float,
    var z: Float,
    var yaw: Float,
    var speed: Float = 0f,
    var roadIx: Int = 7,
    var roadIz: Int = 7,
    var dirX: Int = 1,
    var dirZ: Int = 0,
    val aiMaxSpeed: Float = 11f,
    var hasDriver: Boolean = true,
    var driverOutfitIndex: Int = 0,
    var isPlayerDriven: Boolean = false,
    var isHijackedOrParked: Boolean = false,
    var health: Float = 100f,
    var paintColor: Int = 0xFFEBECE8.toInt()
)

/**
 * Road-locked AI traffic & parked showcase vehicle system across the 3.2 km × 3.2 km world.
 * - Supports all 12 sculpted vehicle classes matching SaveData.ownedCars IDs.
 * - Every AI car carries a visible seated NPC driver until carjacked.
 * - Tracks per-vehicle health & paint color synced with the Garage system.
 * - Uses distance-tiered AI throttling & strict Oriented Bounding Box (OBB) collision.
 */
class TrafficSystem {
    val carSpecs: List<Pair<VehicleMesh.VehicleType, Int>> = listOf(
        VehicleMesh.VehicleType.LUXURY_SEDAN to 0xFFD8DEE6.toInt(),  // 0: Aurelia S8 (Silver)
        VehicleMesh.VehicleType.SPORT_SEDAN to 0xFF1E4478.toInt(),   // 1: Stratos M4 (Midnight Blue)
        VehicleMesh.VehicleType.LUXURY_SUV to 0xFF1D2229.toInt(),    // 2: Monarch G63 (Obsidian)
        VehicleMesh.VehicleType.FULL_SUV to 0xFFEBECE8.toInt(),      // 3: Fortier VX (Pearl White)
        VehicleMesh.VehicleType.OFFROAD_4X4 to 0xFFA62426.toInt(),   // 4: Nomad 4x4 (Crimson)
        VehicleMesh.VehicleType.HYPERCAR to 0xFFDDA63A.toInt(),      // 5: Apex Hyper (Sunset Gold)
        VehicleMesh.VehicleType.SUPERCAR to 0xFF21523E.toInt(),      // 6: Veloce V10 (British Green)
        VehicleMesh.VehicleType.HATCHBACK to 0xFF7A828C.toInt(),     // 7: Kestrel GT (Nardo Grey)
        VehicleMesh.VehicleType.PICKUP to 0xFFC5AF88.toInt(),        // 8: Hauler 4x4 (Matte Sand)
        VehicleMesh.VehicleType.POLICE to 0xFF181D24.toInt(),        // 9: Police Interceptor
        VehicleMesh.VehicleType.AMBULANCE to 0xFFF2F4F8.toInt(),     // 10: EMS Rescue
        VehicleMesh.VehicleType.TAXI to 0xFFE6AC32.toInt()           // 11: City Taxi
    )

    val cars = mutableListOf<TrafficCar>()
    private val rng = Random(909)
    private var tickCounter = 0

    init {
        // 6 Parked showcase rides (NO drivers, placed cleanly across key districts)
        cars.add(TrafficCar(0, 5, carSpecs[5].first, 96f, -468f, 270f, 0f, hasDriver = false, isHijackedOrParked = true, paintColor = carSpecs[5].second)) // Apex Hyper at Square
        cars.add(TrafficCar(1, 0, carSpecs[0].first, 22f, -525f, 180f, 0f, hasDriver = false, isHijackedOrParked = true, paintColor = carSpecs[0].second))  // Aurelia S8 at Plaza
        cars.add(TrafficCar(2, 9, carSpecs[9].first, 375f, -642f, 90f, 0f, hasDriver = false, isHijackedOrParked = true, paintColor = carSpecs[9].second)) // Police HQ Cruiser
        cars.add(TrafficCar(3, 10, carSpecs[10].first, 375f, -490f, 180f, 0f, hasDriver = false, isHijackedOrParked = true, paintColor = carSpecs[10].second)) // Hospital Ambulance
        cars.add(TrafficCar(4, 2, carSpecs[2].first, 122f, -360f, 0f, 0f, hasDriver = false, isHijackedOrParked = true, paintColor = carSpecs[2].second))   // Monarch G63 at Garage
        cars.add(TrafficCar(5, 4, carSpecs[4].first, -995f, 108f, 270f, 0f, hasDriver = false, isHijackedOrParked = true, paintColor = carSpecs[4].second)) // Nomad 4x4 at Westbridge

        // 24 Dynamic AI traffic cars circulating the entire city road network
        for (i in 0 until 24) {
            val specIdx = i % carSpecs.size
            val c = TrafficCar(
                id = 10 + i,
                meshIndex = specIdx,
                type = carSpecs[specIdx].first,
                x = 0f, z = 0f, yaw = 0f,
                aiMaxSpeed = 10.5f + rng.nextFloat() * 5.5f,
                hasDriver = true,
                driverOutfitIndex = i % 8,
                isHijackedOrParked = false,
                paintColor = carSpecs[specIdx].second
            )
            placeCarNearPlayer(c, CityLayout.PLAYER_SPAWN_X, CityLayout.PLAYER_SPAWN_Z, minR = 32f, maxR = 260f)
            cars.add(c)
        }
    }

    val parkedCount: Int = 6

    fun meshIndexForVehicleId(vehicleId: String): Int =
        carSpecs.indexOfFirst { it.first.vehicleId == vehicleId }.coerceAtLeast(0)

    fun setPaintColor(vehicleId: String, colorHex: Int): Int {
        val idx = meshIndexForVehicleId(vehicleId)
        for (c in cars) {
            if (c.meshIndex == idx) c.paintColor = colorHex
        }
        return idx
    }

    /** 0 = NS green, 1 = NS yellow, 2 = EW green, 3 = EW yellow */
    fun signalPhase(worldTime: Float): Int {
        val m = worldTime % 24f
        return when {
            m < 9.5f -> 0
            m < 12f -> 1
            m < 21.5f -> 2
            else -> 3
        }
    }

    fun update(
        dt: Float,
        maxActive: Int,
        worldTime: Float,
        playerX: Float,
        playerZ: Float,
        npcs: List<NpcAgent>,
        maxNpcs: Int
    ) {
        tickCounter++
        val phase = signalPhase(worldTime)
        val count = (maxActive + parkedCount).coerceAtMost(cars.size)
        val nCount = maxNpcs.coerceAtMost(npcs.size)

        for (i in 0 until count) {
            val c = cars[i]
            if (c.isPlayerDriven || c.isHijackedOrParked) continue

            val distToPlayer = hypot(c.x - playerX, c.z - playerZ)
            // Recycle distant AI traffic cars seamlessly around the player
            if (distToPlayer > 330f) {
                placeCarNearPlayer(c, playerX, playerZ, minR = 140f, maxR = 260f)
                continue
            }

            // Distance-tiered AI throttling for smooth FPS on low-end Android devices
            val stepDt: Float
            if (distToPlayer > 175f) {
                if ((tickCounter + i) % 3 != 0) continue
                stepDt = dt * 3f
            } else {
                stepDt = dt
            }

            val from = RoadNet.nodes.getOrNull(c.roadIx)
            val to = RoadNet.nodes.getOrNull(c.roadIz)
            if (from == null || to == null) { placeCarNearPlayer(c, playerX, playerZ, minR = 140f, maxR = 260f); continue }
            val segLen = hypot(to.x - from.x, to.z - from.z).coerceAtLeast(0.1f)
            val ux = (to.x - from.x) / segLen; val uz = (to.z - from.z) / segLen
            // aim at a point slightly ahead on the right-hand lane
            val along = ((c.x - from.x) * ux + (c.z - from.z) * uz + 7f).coerceIn(0f, segLen)
            var dx = from.x + ux * along - uz * CityLayout.LANE_OFFSET - c.x
            var dz = from.z + uz * along + ux * CityLayout.LANE_OFFSET - c.z
            val remaining = (to.x - c.x) * ux + (to.z - c.z) * uz
            if (remaining < 3.4f) {
                chooseNextDirection(c)
                continue
            }
            val dist = hypot(dx, dz).coerceAtLeast(0.01f)
            dx /= dist; dz /= dist

            val tier = from.links.firstOrNull { it.other(c.roadIx) == c.roadIz }?.tier ?: CityLayout.RoadTier.LOCAL
            var targetSpeed = c.aiMaxSpeed * when (tier) {
                CityLayout.RoadTier.HIGHWAY -> 1.45f
                CityLayout.RoadTier.AVENUE -> 1.0f
                CityLayout.RoadTier.LOCAL -> 0.88f
                CityLayout.RoadTier.RURAL -> 0.72f
            }
            val movingNS = abs(uz) > abs(ux)
            val blockedByLight = (movingNS && phase != 0) || (!movingNS && phase != 2)
            if (blockedByLight && remaining in 9.5f..18.5f && CityLayout.SIGNAL_INTERSECTIONS.any { abs(it.first - to.x) < 1f && abs(it.second - to.z) < 1f }) {
                targetSpeed = 0f
            }

            // Yield for player in road
            val pdx = playerX - c.x; val pdz = playerZ - c.z
            val pAhead = pdx * dx + pdz * dz
            val pLat = abs(pdx * -dz + pdz * dx)
            if (pAhead in 0f..13f && pLat < c.type.halfW + 1.4f) {
                targetSpeed = 0f
            }

            // Yield for nearby pedestrians
            if (targetSpeed > 0f && distToPlayer < 175f) {
                for (ni in 0 until nCount) {
                    val n = npcs[ni]
                    val ndx = n.x - c.x; val ndz = n.z - c.z
                    val nAhead = ndx * dx + ndz * dz
                    val nLat = abs(ndx * -dz + ndz * dx)
                    if (nAhead in 0f..10.5f && nLat < c.type.halfW + 1.1f) {
                        targetSpeed = 0f
                        break
                    }
                }
            }

            // Maintain safe spacing behind any other vehicle
            if (targetSpeed > 0f) {
                for (j in 0 until count) {
                    if (i == j) continue
                    val other = cars[j]
                    val odx = other.x - c.x; val odz = other.z - c.z
                    val ahead = odx * dx + odz * dz
                    val lat = abs(odx * -dz + odz * dx)
                    if (ahead in 0f..(c.type.halfL + other.type.halfL + 6.5f) && lat < c.type.halfW + other.type.halfW + 0.8f) {
                        targetSpeed = 0f
                        break
                    }
                }
            }

            val accel = if (targetSpeed > c.speed) 4.6f else 12.0f
            c.speed = (c.speed + (targetSpeed - c.speed).coerceIn(-accel * stepDt, accel * stepDt)).coerceAtLeast(0f)
            c.x += dx * c.speed * stepDt
            c.z += dz * c.speed * stepDt

            val desiredYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            c.yaw = lerpAngle(c.yaw, desiredYaw, (stepDt * 7.5f).coerceAtMost(1f))
        }
    }

    /** Exact Oriented Bounding Box (OBB) collision test against every active vehicle */
    fun hitsAnyCarOBB(px: Float, pz: Float, radius: Float, maxActive: Int, ignoreCarIdx: Int): Boolean {
        val count = (maxActive + parkedCount).coerceAtMost(cars.size)
        for (i in 0 until count) {
            if (i == ignoreCarIdx) continue
            val c = cars[i]
            val dx = px - c.x
            val dz = pz - c.z
            if (dx * dx + dz * dz > 24f) continue // fast reject covering long SUVs/ambulances
            val rad = Math.toRadians(c.yaw.toDouble()).toFloat()
            val sn = kotlin.math.sin(rad); val cs = kotlin.math.cos(rad)
            val localX = dx * cs - dz * sn
            val localZ = dx * sn + dz * cs
            if (abs(localX) < c.type.halfW + radius && abs(localZ) < c.type.halfL + radius) {
                return true
            }
        }
        return false
    }

    fun nearestVehicle(px: Float, pz: Float, maxActive: Int, maxDist: Float): Int {
        val count = (maxActive + parkedCount).coerceAtMost(cars.size)
        var bestIdx = -1
        var bestD = maxDist
        for (i in 0 until count) {
            val c = cars[i]
            val d = hypot(c.x - px, c.z - pz)
            if (d < bestD) { bestD = d; bestIdx = i }
        }
        return bestIdx
    }

    fun placeCarNearPlayer(c: TrafficCar, px: Float, pz: Float, minR: Float, maxR: Float) {
        val nodes = RoadNet.nodes
        var pick = rng.nextInt(nodes.size)
        // random sampling favouring the ring around the player; keep the closest miss
        var bestMiss = Float.MAX_VALUE
        for (attempt in 0 until 600) {
            val i = rng.nextInt(nodes.size)
            val d = hypot(nodes[i].x - px, nodes[i].z - pz)
            val miss = if (d < minR) minR - d else if (d > maxR) d - maxR else 0f
            if (miss < bestMiss) { bestMiss = miss; pick = i }
            if (miss == 0f) break
        }
        val from = nodes[pick]
        val to = from.links[rng.nextInt(from.links.size)].other(pick)
        val dx = nodes[to].x - from.x; val dz = nodes[to].z - from.z
        val len = hypot(dx, dz).coerceAtLeast(0.1f)
        c.x = from.x - dz / len * CityLayout.LANE_OFFSET
        c.z = from.z + dx / len * CityLayout.LANE_OFFSET
        c.roadIx = pick; c.roadIz = to
        c.yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        c.speed = 0f
    }

    private fun chooseNextDirection(c: TrafficCar) {
        val node = RoadNet.nodes.getOrNull(c.roadIz) ?: return
        val options = node.links.map { it.other(c.roadIz) }.filter { it != c.roadIx }
        val next = if (options.isEmpty()) c.roadIx else options[rng.nextInt(options.size)]
        c.roadIx = c.roadIz
        c.roadIz = next
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return a + diff * t
    }
}
