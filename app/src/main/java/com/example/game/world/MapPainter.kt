package com.example.game.world

/** Orthographic base map rasterised from the same terrain functions that build the 3D world. */
object MapPainter {
    /** ARGB pixels, north at the top, covering the full 3,600 m square. */
    fun render(size: Int): IntArray {
        val step = 3600f / size
        val out = IntArray(size * size)
        val height = FloatArray(size * size) { i ->
            TerrainSystem.naturalHeight(-1800f + (i % size + 0.5f) * step, -1800f + (i / size + 0.5f) * step)
        }
        for (j in 0 until size) for (i in 0 until size) {
            val x = -1800f + (i + 0.5f) * step
            val z = -1800f + (j + 0.5f) * step
            val k = j * size + i
            val h = height[k]
            val wd = TerrainSystem.waterDistance(x, z)
            val high = TerrainSystem.isInReservoir(x, z) || TerrainSystem.isInAlpineLake(x, z) || TerrainSystem.isInRidgeviewLake(x, z)
            if (wd < 0f || high) {
                val t = if (high) 0.4f else (-wd / 90f).coerceIn(0f, 1f)
                out[k] = rgb(72 - 40 * t, 156 - 62 * t, 204 - 46 * t)
                continue
            }
            val hx = height[j * size + minOf(i + 1, size - 1)] - height[j * size + maxOf(i - 1, 0)]
            val hz = height[minOf(j + 1, size - 1) * size + i] - height[maxOf(j - 1, 0) * size + i]
            val slope = kotlin.math.hypot(hx, hz) / (2f * step)
            val ny = 1f / kotlin.math.sqrt(1f + slope * slope)
            var c = TerrainSystem.surfaceColor(x, z, h, ny)
            // hill shading, light from the north-west
            val shade = (1f + (hx + hz) / (2f * step) * 0.55f).coerceIn(0.62f, 1.35f)
            if (CityLayout.DISTRICTS.any { it.id in URBAN && x >= it.minX && x <= it.maxX && z >= it.minZ && z <= it.maxZ } && h < 3f && wd > 14f) c = 0xFF8D9187.toInt()
            out[k] = rgb((c shr 16 and 255) * shade, (c shr 8 and 255) * shade, (c and 255) * shade)
        }
        return out
    }
    private val URBAN = setOf("commercial", "downtown", "government", "residential")
    private fun rgb(r: Float, g: Float, b: Float): Int =
        (0xFF shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
}
