package com.example.game.world

import com.example.game.ColliderBox
import kotlin.math.floor

/** Solid boxes bucketed into 24 m cells, so thousands of trees and walls stay cheap to test. */
class ColliderGrid(boxes: List<ColliderBox> = emptyList()) {
    private val cells = HashMap<Int, ArrayList<ColliderBox>>()

    init { boxes.forEach(::add) }

    private fun index(v: Float) = floor((v + 1900f) / 24f).toInt()

    fun add(b: ColliderBox) {
        for (i in index(b.minX)..index(b.maxX)) for (j in index(b.minZ)..index(b.maxZ)) {
            cells.getOrPut(j * 1024 + i) { ArrayList(4) }.add(b)
        }
    }

    /** True when a body of this radius and height standing at [y] overlaps something solid. */
    fun hits(x: Float, z: Float, radius: Float, y: Float, bodyHeight: Float = 1.6f): Boolean {
        for (i in index(x - radius)..index(x + radius)) for (j in index(z - radius)..index(z + radius)) {
            val list = cells[j * 1024 + i] ?: continue
            for (k in list.indices) {
                val c = list[k]
                if (x + radius > c.minX && x - radius < c.maxX && z + radius > c.minZ && z - radius < c.maxZ &&
                    y + bodyHeight > c.minY && y + 0.08f < c.maxY
                ) return true
            }
        }
        return false
    }
}
