package com.example.game.systems

import com.example.game.ActiveJobState
import com.example.game.JobType
import kotlin.random.Random

/**
 * Manages the 5 open-world jobs so players earn cash & XP organically
 * to unlock the Gun License ($500) at City Hall and purchase weapons at the Armory.
 */
class JobSystem {
    private val rng = Random(4242)

    private val deliverySpots = listOf(
        Triple(225f, -516f, "Ryons City Hall"),
        Triple(38f, -551f, "Apparel Boutique"),
        Triple(112f, -551f, "Tech Store"),
        Triple(38f, -498f, "Central Café"),
        Triple(112f, -498f, "Plaza Market"),
        Triple(108f, -345f, "Auto Garage"),
        Triple(225f, -362f, "Metro Transit Hub"),
        Triple(375f, -366f, "Logistics Depot"),
        Triple(38f, -395f, "Central Armory"),
        Triple(-975f, 92f, "Westbridge Armory"),
        Triple(-365f, -510f, "Old Town Bazaar"),
        Triple(-75f, -225f, "Ryons Grand Mall"),
        Triple(535f, -329f, "Sapphire Lake Bistro"),
        Triple(-1515f, 1580f, "Harbor Key Lighthouse"),
        Triple(-75f, -525f, "Grand Park")
    )

    private val securityRoute = listOf(
        Triple(225f, -472f, "South Gate"),
        Triple(172f, -525f, "West Courtyard"),
        Triple(278f, -525f, "East Plaza")
    )

    fun startJob(type: JobType): ActiveJobState {
        return when (type) {
            JobType.COURIER -> {
                val dest = deliverySpots.filter { it.third != "Logistics Depot" }[rng.nextInt(deliverySpots.size - 1)]
                ActiveJobState(type, stage = 0, totalStages = 1, targetX = dest.first, targetZ = dest.second, targetLabel = dest.third, rewardCash = type.pay, rewardXp = type.xp)
            }
            JobType.TAXI -> {
                val pickup = deliverySpots[rng.nextInt(deliverySpots.size)]
                ActiveJobState(type, stage = 0, totalStages = 2, targetX = pickup.first, targetZ = pickup.second, targetLabel = "Pickup: ${pickup.third}", rewardCash = type.pay, rewardXp = type.xp)
            }
            JobType.BARISTA -> {
                ActiveJobState(type, stage = 0, totalStages = 1, targetX = 38f, targetZ = -490f, targetLabel = "Serve Counter", rewardCash = type.pay, rewardXp = type.xp, workProgress = 0.01f)
            }
            JobType.SECURITY -> {
                val p0 = securityRoute[0]
                ActiveJobState(type, stage = 0, totalStages = 3, targetX = p0.first, targetZ = p0.second, targetLabel = p0.third, rewardCash = type.pay, rewardXp = type.xp)
            }
            JobType.VALET -> {
                val drop = listOf(
                    Triple(-75f, -795f, "Grand Aurelia Hotel"),
                    Triple(535f, -329f, "Sapphire Lake Bistro"),
                    Triple(225f, -516f, "Ryons City Hall"),
                    Triple(1125f, 1305f, "Southport Harbor Hotel")
                )[rng.nextInt(4)]
                ActiveJobState(type, stage = 0, totalStages = 1, targetX = drop.first, targetZ = drop.second, targetLabel = drop.third, rewardCash = type.pay, rewardXp = type.xp)
            }
        }
    }

    /** Returns updated job state, or null when completed (caller grants rewardCash/rewardXp). */
    fun advanceStage(job: ActiveJobState): ActiveJobState? {
        val nextStage = job.stage + 1
        if (nextStage >= job.totalStages) return null
        return when (job.type) {
            JobType.TAXI -> {
                val drop = deliverySpots[rng.nextInt(deliverySpots.size)]
                job.copy(stage = nextStage, targetX = drop.first, targetZ = drop.second, targetLabel = "Drop: ${drop.third}")
            }
            JobType.SECURITY -> {
                val pt = securityRoute[nextStage.coerceIn(0, securityRoute.lastIndex)]
                job.copy(stage = nextStage, targetX = pt.first, targetZ = pt.second, targetLabel = pt.third)
            }
            else -> null
        }
    }
}
