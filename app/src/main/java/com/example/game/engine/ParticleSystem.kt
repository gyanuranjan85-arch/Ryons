package com.example.game.engine

import android.opengl.GLES20
import com.example.game.WeatherType
import com.example.game.world.TerrainSystem
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-GC, GPU-batched 3D billboard particle engine powering real environmental effects:
 * - 3D falling rain streaks + surface impact splashes
 * - Vehicle tire dust & drift smoke
 * - Tailpipe exhaust & damaged engine smoke plumes
 * - Crystal Dam rushing spillway mist clouds
 * - Wind-drifted falling forest leaves & sunlit dust motes
 * - Dynamic distance-capped emission tuned per GraphicsQuality preset
 */
class ParticleSystem(private val maxCapacity: Int = 650) {
    private val active = BooleanArray(maxCapacity)
    private val px = FloatArray(maxCapacity)
    private val py = FloatArray(maxCapacity)
    private val pz = FloatArray(maxCapacity)
    private val vx = FloatArray(maxCapacity)
    private val vy = FloatArray(maxCapacity)
    private val vz = FloatArray(maxCapacity)
    private val age = FloatArray(maxCapacity)
    private val life = FloatArray(maxCapacity)
    private val size0 = FloatArray(maxCapacity)
    private val size1 = FloatArray(maxCapacity)
    private val cr = FloatArray(maxCapacity)
    private val cg = FloatArray(maxCapacity)
    private val cb = FloatArray(maxCapacity)
    private val ca = FloatArray(maxCapacity)
    private val stretch = FloatArray(maxCapacity) // > 0 renders tall vertical rain/spark streak
    private val gravity = FloatArray(maxCapacity)

    private var cursor = 0
    private var liveCount = 0
    private val rng = Random(707)

    // 9 floats per vertex (x, y, z, u, v, r, g, b, a), 6 vertices per quad
    private val floatsPerVert = 9
    private val vertsData = FloatArray(maxCapacity * 6 * floatsPerVert)
    private val vboBuf: FloatBuffer = ByteBuffer.allocateDirect(vertsData.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var vboId = 0

    private var leafAccum = 0f
    private var moteAccum = 0f
    private var mistAccum = 0f
    private var rainAccum = 0f

    fun initGl() {
        val arr = IntArray(1)
        GLES20.glGenBuffers(1, arr, 0)
        vboId = arr[0]
    }

    fun release() {
        if (vboId != 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
            vboId = 0
        }
    }

    fun emit(
        x: Float, y: Float, z: Float,
        velX: Float, velY: Float, velZ: Float,
        lifetime: Float,
        startSize: Float, endSize: Float,
        r: Float, g: Float, b: Float, a: Float,
        grav: Float = 0f,
        verticalStretch: Float = 0f,
        budget: Int = maxCapacity
    ) {
        if (liveCount >= budget.coerceAtMost(maxCapacity)) return
        var i = cursor
        for (attempt in 0 until maxCapacity) {
            if (!active[i]) {
                active[i] = true
                px[i] = x; py[i] = y; pz[i] = z
                vx[i] = velX; vy[i] = velY; vz[i] = velZ
                age[i] = 0f; life[i] = lifetime.coerceAtLeast(0.08f)
                size0[i] = startSize; size1[i] = endSize
                cr[i] = r; cg[i] = g; cb[i] = b; ca[i] = a
                gravity[i] = grav
                stretch[i] = verticalStretch
                liveCount++
                cursor = (i + 1) % maxCapacity
                return
            }
            i = (i + 1) % maxCapacity
        }
    }

    fun emitTireDust(x: Float, y: Float, z: Float, isOffroad: Boolean, isDrift: Boolean, budget: Int) {
        val r = if (isDrift) 0.88f else if (isOffroad) 0.62f else 0.72f
        val g = if (isDrift) 0.88f else if (isOffroad) 0.52f else 0.72f
        val b = if (isDrift) 0.90f else if (isOffroad) 0.40f else 0.74f
        val a = if (isDrift) 0.46f else 0.34f
        emit(
            x + (rng.nextFloat() - 0.5f) * 0.5f,
            y + 0.16f,
            z + (rng.nextFloat() - 0.5f) * 0.5f,
            (rng.nextFloat() - 0.5f) * 1.4f,
            0.7f + rng.nextFloat() * 0.9f,
            (rng.nextFloat() - 0.5f) * 1.4f,
            lifetime = if (isDrift) 1.05f else 0.75f,
            startSize = if (isDrift) 0.55f else 0.40f,
            endSize = if (isDrift) 1.85f else 1.25f,
            r = r, g = g, b = b, a = a,
            grav = -0.35f,
            budget = budget
        )
    }

    fun emitExhaust(x: Float, y: Float, z: Float, backX: Float, backZ: Float, accelLoad: Float, budget: Int) {
        emit(
            x, y + 0.25f, z,
            backX * (1.2f + accelLoad * 1.8f) + (rng.nextFloat() - 0.5f) * 0.4f,
            0.5f + rng.nextFloat() * 0.4f,
            backZ * (1.2f + accelLoad * 1.8f) + (rng.nextFloat() - 0.5f) * 0.4f,
            lifetime = 0.65f,
            startSize = 0.18f, endSize = 0.72f,
            r = 0.72f, g = 0.74f, b = 0.78f, a = 0.22f + accelLoad * 0.14f,
            grav = -0.5f,
            budget = budget
        )
    }

    fun emitEngineSmoke(x: Float, y: Float, z: Float, severity: Float, budget: Int) {
        val tone = 0.58f - severity * 0.36f
        emit(
            x + (rng.nextFloat() - 0.5f) * 0.45f,
            y + 0.95f,
            z + (rng.nextFloat() - 0.5f) * 0.45f,
            (rng.nextFloat() - 0.5f) * 0.8f,
            1.6f + rng.nextFloat() * 1.1f,
            (rng.nextFloat() - 0.5f) * 0.8f,
            lifetime = 1.45f,
            startSize = 0.42f, endSize = 1.85f,
            r = tone, g = tone, b = tone + 0.02f, a = 0.38f + severity * 0.22f,
            grav = -0.45f,
            budget = budget
        )
    }

    fun emitSplash(x: Float, y: Float, z: Float, budget: Int) {
        for (k in 0..2) {
            emit(
                x + (rng.nextFloat() - 0.5f) * 0.6f,
                y + 0.15f,
                z + (rng.nextFloat() - 0.5f) * 0.6f,
                (rng.nextFloat() - 0.5f) * 2.2f,
                1.8f + rng.nextFloat() * 1.8f,
                (rng.nextFloat() - 0.5f) * 2.2f,
                lifetime = 0.48f,
                startSize = 0.16f, endSize = 0.55f,
                r = 0.78f, g = 0.90f, b = 1.0f, a = 0.46f,
                grav = 6.5f,
                budget = budget
            )
        }
    }

    fun update(
        dt: Float,
        camX: Float, camY: Float, camZ: Float,
        weather: WeatherType,
        sunsetFactor: Float,
        nightFactor: Float,
        worldClock: Float,
        budget: Int
    ) {
        val windX = sin(worldClock * 0.35f) * 1.4f + 0.9f
        val windZ = cos(worldClock * 0.28f) * 0.8f

        // Environmental 3D Rain streaks & ground splashes near camera
        if (weather == WeatherType.RAIN) {
            val rate = (budget * 0.38f).coerceIn(28f, 185f)
            rainAccum += dt * rate
            while (rainAccum >= 1f) {
                rainAccum -= 1f
                val rx = camX + (rng.nextFloat() - 0.5f) * 44f
                val rz = camZ + (rng.nextFloat() - 0.5f) * 44f
                val ry = camY + 12f + rng.nextFloat() * 10f
                emit(
                    rx, ry, rz,
                    windX * 0.8f, -24f - rng.nextFloat() * 6f, windZ * 0.8f,
                    lifetime = 0.68f,
                    startSize = 0.055f, endSize = 0.055f,
                    r = 0.72f, g = 0.84f, b = 0.98f, a = 0.38f,
                    grav = 0f, verticalStretch = 1.35f, budget = budget
                )
            }
        }

        // Falling wind-blown leaves inside forest, parks, villages & alpine slopes
        val inLeafZone = (camX in -450f..640f && camZ > 280f) ||
            (camX in -155f..5f && camZ in -605f..-445f) ||
            (camX < -420f && camZ > 450f) ||
            (camX < -460f && camZ < -320f)
        if (inLeafZone && weather != WeatherType.RAIN) {
            leafAccum += dt * 7.5f
            while (leafAccum >= 1f) {
                leafAccum -= 1f
                val lx = camX + (rng.nextFloat() - 0.5f) * 32f
                val lz = camZ + (rng.nextFloat() - 0.5f) * 32f
                val ly = TerrainSystem.groundHeight(lx, lz) + 6f + rng.nextFloat() * 5f
                val warm = rng.nextFloat()
                emit(
                    lx, ly, lz,
                    windX * 1.1f + (rng.nextFloat() - 0.5f) * 0.6f,
                    -0.85f - rng.nextFloat() * 0.4f,
                    windZ * 1.1f + (rng.nextFloat() - 0.5f) * 0.6f,
                    lifetime = 4.5f,
                    startSize = 0.16f, endSize = 0.14f,
                    r = 0.55f + warm * 0.35f, g = 0.62f - warm * 0.12f, b = 0.24f, a = 0.72f,
                    grav = 0.08f, budget = budget
                )
            }
        }

        // Subtle golden sunlit atmospheric dust motes around camera
        if (nightFactor < 0.4f && weather == WeatherType.CLEAR) {
            moteAccum += dt * 5.0f
            while (moteAccum >= 1f) {
                moteAccum -= 1f
                val mx = camX + (rng.nextFloat() - 0.5f) * 26f
                val my = camY + (rng.nextFloat() - 0.45f) * 8f
                val mz = camZ + (rng.nextFloat() - 0.5f) * 26f
                emit(
                    mx, my, mz,
                    windX * 0.25f, 0.12f + (rng.nextFloat() - 0.5f) * 0.18f, windZ * 0.25f,
                    lifetime = 3.2f,
                    startSize = 0.07f, endSize = 0.02f,
                    r = 1.0f, g = 0.88f + (1f - sunsetFactor) * 0.10f, b = 0.64f + (1f - sunsetFactor) * 0.25f,
                    a = 0.24f + sunsetFactor * 0.18f,
                    budget = budget
                )
            }
        }

        // Continuous mist clouds rising from Crystal Dam rushing spillway waterfall
        if (hypot(camX - TerrainSystem.DAM_X, camZ - TerrainSystem.DAM_Z) < 260f) {
            mistAccum += dt * 11f
            while (mistAccum >= 1f) {
                mistAccum -= 1f
                val mx = TerrainSystem.DAM_X + 34f + (rng.nextFloat() - 0.5f) * 16f
                val mz = TerrainSystem.DAM_Z + (rng.nextFloat() - 0.5f) * 62f
                emit(
                    mx, 0.2f, mz,
                    1.2f + rng.nextFloat() * 1.4f, 1.8f + rng.nextFloat() * 1.6f, (rng.nextFloat() - 0.5f) * 1.2f,
                    lifetime = 2.8f,
                    startSize = 3.2f, endSize = 9.5f,
                    r = 0.85f, g = 0.93f, b = 0.98f, a = 0.22f,
                    grav = -0.25f, budget = budget
                )
            }
        }

        // Integrate all active particles
        for (i in 0 until maxCapacity) {
            if (!active[i]) continue
            age[i] += dt
            if (age[i] >= life[i]) {
                active[i] = false
                liveCount--
                continue
            }
            vy[i] -= gravity[i] * dt
            vx[i] += windX * dt * (if (stretch[i] > 0f) 0.0f else 0.08f)
            px[i] += vx[i] * dt
            py[i] += vy[i] * dt
            pz[i] += vz[i] * dt
            // Rain drops splash slightly when touching terrain
            if (stretch[i] > 0f && py[i] <= TerrainSystem.groundHeight(px[i], pz[i])) {
                active[i] = false
                liveCount--
            }
        }
    }

    fun draw(
        shader: ParticleShader,
        vpMatrix: FloatArray,
        softGlowTex: Int,
        camRightX: Float, camRightZ: Float,
        hdrMode: Boolean
    ) {
        if (liveCount <= 0 || vboId == 0) return

        var f = 0
        var quadCount = 0
        for (i in 0 until maxCapacity) {
            if (!active[i]) continue
            val t = (age[i] / life[i]).coerceIn(0f, 1f)
            val s = size0[i] + (size1[i] - size0[i]) * t
            val fade = if (t < 0.16f) t / 0.16f else (1f - t) / 0.84f
            val a = ca[i] * fade
            if (a <= 0.01f) continue

            val hx = camRightX * s
            val hz = camRightZ * s
            val hy = if (stretch[i] > 0f) s * 14f * stretch[i] else s
            val x = px[i]; val y = py[i]; val z = pz[i]
            val r = cr[i]; val g = cg[i]; val b = cb[i]

            // Tri 1
            f = putVert(f, x - hx, y - hy, z - hz, 0f, 1f, r, g, b, a)
            f = putVert(f, x + hx, y - hy, z + hz, 1f, 1f, r, g, b, a)
            f = putVert(f, x + hx, y + hy, z + hz, 1f, 0f, r, g, b, a)
            // Tri 2
            f = putVert(f, x - hx, y - hy, z - hz, 0f, 1f, r, g, b, a)
            f = putVert(f, x + hx, y + hy, z + hz, 1f, 0f, r, g, b, a)
            f = putVert(f, x - hx, y + hy, z - hz, 0f, 0f, r, g, b, a)
            quadCount++
        }
        if (quadCount == 0) return

        vboBuf.position(0)
        vboBuf.put(vertsData, 0, f)
        vboBuf.position(0)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        GLES20.glUseProgram(shader.program)
        GLES20.glUniformMatrix4fv(shader.uVp, 1, false, vpMatrix, 0)
        GLES20.glUniform1i(shader.uTex, 0)
        GLES20.glUniform1f(shader.uHdrMode, if (hdrMode) 1f else 0f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, softGlowTex)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, f * 4, vboBuf, GLES20.GL_DYNAMIC_DRAW)

        val stride = floatsPerVert * 4
        GLES20.glEnableVertexAttribArray(shader.aPos)
        GLES20.glEnableVertexAttribArray(shader.aUv)
        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(shader.aUv, 2, GLES20.GL_FLOAT, false, stride, 12)
        GLES20.glVertexAttribPointer(shader.aColor, 4, GLES20.GL_FLOAT, false, stride, 20)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, quadCount * 6)
        GLES20.glDisableVertexAttribArray(shader.aPos)
        GLES20.glDisableVertexAttribArray(shader.aUv)
        GLES20.glDisableVertexAttribArray(shader.aColor)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)

        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun putVert(
        idx: Int,
        x: Float, y: Float, z: Float,
        u: Float, v: Float,
        r: Float, g: Float, b: Float, a: Float
    ): Int {
        vertsData[idx] = x
        vertsData[idx + 1] = y
        vertsData[idx + 2] = z
        vertsData[idx + 3] = u
        vertsData[idx + 4] = v
        vertsData[idx + 5] = r
        vertsData[idx + 6] = g
        vertsData[idx + 7] = b
        vertsData[idx + 8] = a
        return idx + 9
    }
}
