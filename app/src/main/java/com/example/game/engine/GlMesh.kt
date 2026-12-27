package com.example.game.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex layout: 12 floats (48 bytes) per vertex:
 * [0..2]  position (x, y, z)
 * [3..5]  normal (nx, ny, nz)
 * [6..7]  uv (u, v)
 * [8..10] color (r, g, b)
 * [11]    emissive (0 = matte lit, >0 = night/constant glow boost)
 */
class GlMesh(
    val vboId: Int,
    val vertexCount: Int,
    val centerX: Float = 0f,
    val centerY: Float = 0f,
    val centerZ: Float = 0f,
    val radius: Float = 10f
) {
    fun draw(aPos: Int, aNorm: Int, aUv: Int, aColor: Int, aEmissive: Int) {
        if (vertexCount <= 0 || vboId == 0) return
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 0)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 12)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, 24)
        GLES20.glVertexAttribPointer(aColor, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 32)
        GLES20.glVertexAttribPointer(aEmissive, 1, GLES20.GL_FLOAT, false, STRIDE_BYTES, 44)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    fun release() {
        if (vboId != 0) {
            val arr = intArrayOf(vboId)
            GLES20.glDeleteBuffers(1, arr, 0)
        }
    }

    companion object {
        const val FLOATS_PER_VERTEX = 12
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

class MeshBuilder(initialVerts: Int = 256) {
    private var data = FloatArray(initialVerts * GlMesh.FLOATS_PER_VERTEX)
    private var floatCount = 0

    private var minX = Float.MAX_VALUE
    private var minY = Float.MAX_VALUE
    private var minZ = Float.MAX_VALUE
    private var maxX = -Float.MAX_VALUE
    private var maxY = -Float.MAX_VALUE
    private var maxZ = -Float.MAX_VALUE

    /** Lifts everything appended while set, so structures can sit on uneven terrain. */
    var offsetY = 0f

    val vertexCount: Int get() = floatCount / GlMesh.FLOATS_PER_VERTEX

    private fun ensureCapacity(extraFloats: Int) {
        if (floatCount + extraFloats > data.size) {
            var newSize = data.size * 2
            while (newSize < floatCount + extraFloats) newSize *= 2
            data = data.copyOf(newSize)
        }
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        @Suppress("NAME_SHADOWING") val y = y + offsetY
        ensureCapacity(GlMesh.FLOATS_PER_VERTEX)
        val i = floatCount
        data[i] = x; data[i + 1] = y; data[i + 2] = z
        data[i + 3] = nx; data[i + 4] = ny; data[i + 5] = nz
        data[i + 6] = u; data[i + 7] = v
        data[i + 8] = r; data[i + 9] = g; data[i + 10] = b
        data[i + 11] = emissive
        floatCount += GlMesh.FLOATS_PER_VERTEX

        if (x < minX) minX = x; if (x > maxX) maxX = x
        if (y < minY) minY = y; if (y > maxY) maxY = y
        if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
    }

    fun tri(
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        vertex(x1, y1, z1, nx, ny, nz, u1, v1, r, g, b, emissive)
        vertex(x2, y2, z2, nx, ny, nz, u2, v2, r, g, b, emissive)
        vertex(x3, y3, z3, nx, ny, nz, u3, v3, r, g, b, emissive)
    }

    fun quad(
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        x4: Float, y4: Float, z4: Float, u4: Float, v4: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        val ax = x2 - x1; val ay = y2 - y1; val az = z2 - z1
        val bx = x3 - x1; val by = y3 - y1; val bz = z3 - z1
        var nx = ay * bz - az * by
        var ny = az * bx - ax * bz
        var nz = ax * by - ay * bx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
        nx /= len; ny /= len; nz /= len
        tri(x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, r, g, b, emissive)
        tri(x1, y1, z1, u1, v1, x3, y3, z3, u3, v3, x4, y4, z4, u4, v4, nx, ny, nz, r, g, b, emissive)
    }

    fun flatGroundQuad(
        x0: Float, x1: Float, z0: Float, z1: Float, y: Float,
        uTile: Float, vTile: Float,
        color: Int,
        emissive: Float = 0f
    ) {
        val r = red(color); val g = green(color); val b = blue(color)
        quad(
            x0, y, z0, 0f, 0f,
            x0, y, z1, 0f, vTile,
            x1, y, z1, uTile, vTile,
            x1, y, z0, uTile, 0f,
            r, g, b, emissive
        )
    }

    fun box(
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        color: Int,
        uvScale: Float = 0f,
        topColor: Int = color,
        emissive: Float = 0f,
        bottomFace: Boolean = false
    ) {
        val hw = w * 0.5f; val hh = h * 0.5f; val hd = d * 0.5f
        val x0 = cx - hw; val x1 = cx + hw
        val y0 = cy - hh; val y1 = cy + hh
        val z0 = cz - hd; val z1 = cz + hd

        val r = red(color); val g = green(color); val b = blue(color)
        val tr = red(topColor); val tg = green(topColor); val tb = blue(topColor)

        val uw = if (uvScale > 0f) w / uvScale else 1f
        val ud = if (uvScale > 0f) d / uvScale else 1f
        val vh = if (uvScale > 0f) h / uvScale else 1f

        // Slight vertical AO shading baked at bottom corners for grounded realism
        val ao = 0.84f

        // Front (+Z)
        vertex(x0, y0, z1, 0f, 0f, 1f, 0f, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x1, y0, z1, 0f, 0f, 1f, uw, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x1, y1, z1, 0f, 0f, 1f, uw, 0f, r, g, b, emissive)
        vertex(x0, y0, z1, 0f, 0f, 1f, 0f, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x1, y1, z1, 0f, 0f, 1f, uw, 0f, r, g, b, emissive)
        vertex(x0, y1, z1, 0f, 0f, 1f, 0f, 0f, r, g, b, emissive)

        // Back (-Z)
        vertex(x1, y0, z0, 0f, 0f, -1f, 0f, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x0, y0, z0, 0f, 0f, -1f, uw, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x0, y1, z0, 0f, 0f, -1f, uw, 0f, r, g, b, emissive)
        vertex(x1, y0, z0, 0f, 0f, -1f, 0f, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x0, y1, z0, 0f, 0f, -1f, uw, 0f, r, g, b, emissive)
        vertex(x1, y1, z0, 0f, 0f, -1f, 0f, 0f, r, g, b, emissive)

        // Right (+X)
        vertex(x1, y0, z1, 1f, 0f, 0f, 0f, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x1, y0, z0, 1f, 0f, 0f, ud, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x1, y1, z0, 1f, 0f, 0f, ud, 0f, r, g, b, emissive)
        vertex(x1, y0, z1, 1f, 0f, 0f, 0f, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x1, y1, z0, 1f, 0f, 0f, ud, 0f, r, g, b, emissive)
        vertex(x1, y1, z1, 1f, 0f, 0f, 0f, 0f, r, g, b, emissive)

        // Left (-X)
        vertex(x0, y0, z0, -1f, 0f, 0f, 0f, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x0, y0, z1, -1f, 0f, 0f, ud, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x0, y1, z1, -1f, 0f, 0f, ud, 0f, r, g, b, emissive)
        vertex(x0, y0, z0, -1f, 0f, 0f, 0f, vh, r * ao, g * ao, b * ao, emissive)
        vertex(x0, y1, z1, -1f, 0f, 0f, ud, 0f, r, g, b, emissive)
        vertex(x0, y1, z0, -1f, 0f, 0f, 0f, 0f, r, g, b, emissive)

        // Top (+Y)
        quad(
            x0, y1, z0, 0f, 0f,
            x0, y1, z1, 0f, ud,
            x1, y1, z1, uw, ud,
            x1, y1, z0, uw, 0f,
            tr, tg, tb, emissive
        )

        if (bottomFace) {
            quad(
                x0, y0, z1, 0f, 0f,
                x0, y0, z0, 0f, ud,
                x1, y0, z0, uw, ud,
                x1, y0, z1, uw, 0f,
                r * 0.72f, g * 0.72f, b * 0.72f, emissive
            )
        }
    }

    /** Tapered building block or gable roof */
    fun gableRoof(
        cx: Float, baseY: Float, cz: Float,
        w: Float, h: Float, d: Float,
        alongX: Boolean,
        color: Int
    ) {
        val hw = w * 0.5f; val hd = d * 0.5f
        val r = red(color); val g = green(color); val b = blue(color)
        val r2 = r * 0.88f; val g2 = g * 0.88f; val b2 = b * 0.88f
        if (alongX) {
            // Slopes front/back
            quad(cx - hw, baseY, cz + hd, 0f, 1f, cx + hw, baseY, cz + hd, 1f, 1f, cx + hw, baseY + h, cz, 1f, 0f, cx - hw, baseY + h, cz, 0f, 0f, r, g, b)
            quad(cx + hw, baseY, cz - hd, 0f, 1f, cx - hw, baseY, cz - hd, 1f, 1f, cx - hw, baseY + h, cz, 1f, 0f, cx + hw, baseY + h, cz, 0f, 0f, r2, g2, b2)
            tri(cx + hw, baseY, cz + hd, 0f, 1f, cx + hw, baseY, cz - hd, 1f, 1f, cx + hw, baseY + h, cz, 0.5f, 0f, 1f, 0f, 0f, r2, g2, b2)
            tri(cx - hw, baseY, cz - hd, 0f, 1f, cx - hw, baseY, cz + hd, 1f, 1f, cx - hw, baseY + h, cz, 0.5f, 0f, -1f, 0f, 0f, r2, g2, b2)
        } else {
            quad(cx + hw, baseY, cz + hd, 0f, 1f, cx + hw, baseY, cz - hd, 1f, 1f, cx, baseY + h, cz - hd, 1f, 0f, cx, baseY + h, cz + hd, 0f, 0f, r, g, b)
            quad(cx - hw, baseY, cz - hd, 0f, 1f, cx - hw, baseY, cz + hd, 1f, 1f, cx, baseY + h, cz + hd, 1f, 0f, cx, baseY + h, cz - hd, 0f, 0f, r2, g2, b2)
            tri(cx - hw, baseY, cz + hd, 0f, 1f, cx + hw, baseY, cz + hd, 1f, 1f, cx, baseY + h, cz + hd, 0.5f, 0f, 0f, 0f, 1f, r2, g2, b2)
            tri(cx + hw, baseY, cz - hd, 0f, 1f, cx - hw, baseY, cz - hd, 1f, 1f, cx, baseY + h, cz - hd, 0.5f, 0f, 0f, 0f, -1f, r2, g2, b2)
        }
    }

    /** Tapered cylinder / limb / tree trunk / pole */
    fun cylinder(
        cx: Float, baseY: Float, cz: Float,
        bottomRadius: Float, topRadius: Float, height: Float,
        segments: Int,
        color: Int,
        capTop: Boolean = true,
        capBottom: Boolean = false,
        emissive: Float = 0f
    ) {
        val r = red(color); val g = green(color); val b = blue(color)
        val topY = baseY + height
        val slope = (bottomRadius - topRadius) / height.coerceAtLeast(0.01f)
        val invN = 1f / sqrt(1f + slope * slope)

        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            val x0b = cx + c0 * bottomRadius; val z0b = cz + s0 * bottomRadius
            val x1b = cx + c1 * bottomRadius; val z1b = cz + s1 * bottomRadius
            val x0t = cx + c0 * topRadius; val z0t = cz + s0 * topRadius
            val x1t = cx + c1 * topRadius; val z1t = cz + s1 * topRadius

            val n0x = c0 * invN; val n0z = s0 * invN; val ny = slope * invN
            val n1x = c1 * invN; val n1z = s1 * invN

            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments

            vertex(x0b, baseY, z0b, n0x, ny, n0z, u0, 1f, r * 0.90f, g * 0.90f, b * 0.90f, emissive)
            vertex(x1b, baseY, z1b, n1x, ny, n1z, u1, 1f, r * 0.90f, g * 0.90f, b * 0.90f, emissive)
            vertex(x1t, topY, z1t, n1x, ny, n1z, u1, 0f, r, g, b, emissive)

            vertex(x0b, baseY, z0b, n0x, ny, n0z, u0, 1f, r * 0.90f, g * 0.90f, b * 0.90f, emissive)
            vertex(x1t, topY, z1t, n1x, ny, n1z, u1, 0f, r, g, b, emissive)
            vertex(x0t, topY, z0t, n0x, ny, n0z, u0, 0f, r, g, b, emissive)

            if (capTop && topRadius > 0.001f) {
                tri(cx, topY, cz, 0.5f, 0.5f, x1t, topY, z1t, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, x0t, topY, z0t, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, 0f, 1f, 0f, r, g, b, emissive)
            }
            if (capBottom && bottomRadius > 0.001f) {
                tri(cx, baseY, cz, 0.5f, 0.5f, x0b, baseY, z0b, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, x1b, baseY, z1b, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 0f, -1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f, emissive)
            }
        }
    }

    /** Smooth ellipsoid for sculpted heads, foliage clusters, shoulders, hips */
    fun ellipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        latSegs: Int, lonSegs: Int,
        color: Int,
        emissive: Float = 0f
    ) {
        val r = red(color); val g = green(color); val b = blue(color)
        for (i in 0 until latSegs) {
            val v0 = i.toFloat() / latSegs
            val v1 = (i + 1).toFloat() / latSegs
            val phi0 = (v0 - 0.5f) * PI.toFloat()
            val phi1 = (v1 - 0.5f) * PI.toFloat()
            val cp0 = cos(phi0); val sp0 = sin(phi0)
            val cp1 = cos(phi1); val sp1 = sin(phi1)
            val shade0 = 0.82f + 0.18f * (sp0 * 0.5f + 0.5f)
            val shade1 = 0.82f + 0.18f * (sp1 * 0.5f + 0.5f)

            for (j in 0 until lonSegs) {
                val u0 = j.toFloat() / lonSegs
                val u1 = (j + 1).toFloat() / lonSegs
                val th0 = u0 * 2f * PI.toFloat()
                val th1 = u1 * 2f * PI.toFloat()
                val ct0 = cos(th0); val st0 = sin(th0)
                val ct1 = cos(th1); val st1 = sin(th1)

                val x00 = cx + rx * cp0 * ct0; val y00 = cy + ry * sp0; val z00 = cz + rz * cp0 * st0
                val x10 = cx + rx * cp0 * ct1; val y10 = cy + ry * sp0; val z10 = cz + rz * cp0 * st1
                val x11 = cx + rx * cp1 * ct1; val y11 = cy + ry * sp1; val z11 = cz + rz * cp1 * st1
                val x01 = cx + rx * cp1 * ct0; val y01 = cy + ry * sp1; val z01 = cz + rz * cp1 * st0

                vertex(x00, y00, z00, cp0 * ct0, sp0, cp0 * st0, u0, 1f - v0, r * shade0, g * shade0, b * shade0, emissive)
                vertex(x11, y11, z11, cp1 * ct1, sp1, cp1 * st1, u1, 1f - v1, r * shade1, g * shade1, b * shade1, emissive)
                vertex(x10, y10, z10, cp0 * ct1, sp0, cp0 * st1, u1, 1f - v0, r * shade0, g * shade0, b * shade0, emissive)

                vertex(x00, y00, z00, cp0 * ct0, sp0, cp0 * st0, u0, 1f - v0, r * shade0, g * shade0, b * shade0, emissive)
                vertex(x01, y01, z01, cp1 * ct0, sp1, cp1 * st0, u0, 1f - v1, r * shade1, g * shade1, b * shade1, emissive)
                vertex(x11, y11, z11, cp1 * ct1, sp1, cp1 * st1, u1, 1f - v1, r * shade1, g * shade1, b * shade1, emissive)
            }
        }
    }

    /** Horizontal disc/ring wheel for vehicles facing along X axis (thickness along X) */
    fun wheelX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float, segments: Int,
        tireColor: Int, rimColor: Int
    ) {
        val hw = width * 0.5f
        val tr = red(tireColor); val tg = green(tireColor); val tb = blue(tireColor)
        val rr = red(rimColor); val rg = green(rimColor); val rb = blue(rimColor)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val y0 = cy + cos(a0) * radius; val z0 = cz + sin(a0) * radius
            val y1 = cy + cos(a1) * radius; val z1 = cz + sin(a1) * radius
            val ny0 = cos(a0); val nz0 = sin(a0)
            val ny1 = cos(a1); val nz1 = sin(a1)

            // Tread
            vertex(cx - hw, y0, z0, 0f, ny0, nz0, 0f, 0f, tr, tg, tb, 0f)
            vertex(cx + hw, y0, z0, 0f, ny0, nz0, 1f, 0f, tr, tg, tb, 0f)
            vertex(cx + hw, y1, z1, 0f, ny1, nz1, 1f, 1f, tr, tg, tb, 0f)
            vertex(cx - hw, y0, z0, 0f, ny0, nz0, 0f, 0f, tr, tg, tb, 0f)
            vertex(cx + hw, y1, z1, 0f, ny1, nz1, 1f, 1f, tr, tg, tb, 0f)
            vertex(cx - hw, y1, z1, 0f, ny1, nz1, 0f, 1f, tr, tg, tb, 0f)

            // Outer rim caps
            val ri = radius * 0.58f
            val ry0 = cy + cos(a0) * ri; val rz0 = cz + sin(a0) * ri
            val ry1 = cy + cos(a1) * ri; val rz1 = cz + sin(a1) * ri
            tri(cx + hw, cy, cz, 0.5f, 0.5f, cx + hw, ry0, rz0, 0f, 0f, cx + hw, ry1, rz1, 1f, 1f, 1f, 0f, 0f, rr, rg, rb)
            tri(cx - hw, cy, cz, 0.5f, 0.5f, cx - hw, ry1, rz1, 0f, 0f, cx - hw, ry0, rz0, 1f, 1f, -1f, 0f, 0f, rr, rg, rb)
            // Tire sidewalls
            quad(cx + hw, ry0, rz0, 0f, 0f, cx + hw, y0, z0, 1f, 0f, cx + hw, y1, z1, 1f, 1f, cx + hw, ry1, rz1, 0f, 1f, tr, tg, tb)
            quad(cx - hw, ry1, rz1, 0f, 0f, cx - hw, y1, z1, 1f, 0f, cx - hw, y0, z0, 1f, 1f, cx - hw, ry0, rz0, 0f, 1f, tr, tg, tb)
        }
    }

    /** Horizontal disc/cone for sky-facing shadow blobs, fountain discs, puddles */
    fun disc(cx: Float, y: Float, cz: Float, radius: Float, segments: Int, color: Int, emissive: Float = 0f) {
        val r = red(color); val g = green(color); val b = blue(color)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            tri(
                cx, y, cz, 0.5f, 0.5f,
                cx + c1 * radius, y, cz + s1 * radius, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f,
                cx + c0 * radius, y, cz + s0 * radius, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f,
                0f, 1f, 0f, r, g, b, emissive
            )
        }
    }

    /** Build OpenGL VBO and clear builder memory */
    fun build(): GlMesh {
        val vCount = vertexCount
        if (vCount == 0) return GlMesh(0, 0)

        val buf: FloatBuffer = ByteBuffer.allocateDirect(floatCount * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(data, 0, floatCount)
        buf.position(0)

        val vbo = IntArray(1)
        GLES20.glGenBuffers(1, vbo, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, floatCount * 4, buf, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        // the GPU has its copy now: free the Java-side vertices straight away
        data = FloatArray(GlMesh.FLOATS_PER_VERTEX)
        floatCount = 0

        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val dx = maxX - cx; val dy = maxY - cy; val dz = maxZ - cz
        val rad = sqrt(dx * dx + dy * dy + dz * dz)

        return GlMesh(vbo[0], vCount, cx, cy, cz, rad)
    }

    companion object {
        fun red(color: Int): Float = ((color shr 16) and 0xFF) / 255f
        fun green(color: Int): Float = ((color shr 8) and 0xFF) / 255f
        fun blue(color: Int): Float = (color and 0xFF) / 255f
    }
}
