package com.example.game.entities

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.OutfitStyle
import com.example.game.engine.GlMesh
import com.example.game.engine.MeshBuilder
import com.example.game.engine.WorldShader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Procedurally sculpted, articulated human (~1.78 m): smooth lofted body parts with real
 * proportions, a face, hair, hands with fingers and shoes. The gait is distance based, so the
 * planted foot stays on the ground instead of sliding.
 *
 * @param detailed full mesh for the player; pedestrians use a lighter one.
 * @param build body width multiplier, to vary pedestrians.
 */
class ArticulatedCharacterRig(
    outfit: OutfitStyle,
    private val detailed: Boolean = false,
    female: Boolean = false,
    build: Float = 1f
) {
    private val pelvis: GlMesh
    private val torso: GlMesh
    private val head: GlMesh
    private val upperArm: GlMesh
    private val leftForearm: GlMesh
    private val rightForearm: GlMesh
    private val thigh: GlMesh
    private val shin: GlMesh
    private val foot: GlMesh

    private val shoulderX = (if (female) 0.178f else 0.205f) * build
    private val hipX = (if (female) 0.094f else 0.092f) * build

    private val seg = if (detailed) 24 else 10
    private val limbSeg = if (detailed) 16 else 8

    init {
        val w = build
        val skin = outfit.skinColor
        val jacket = outfit.jacketColor
        val shirt = outfit.shirtColor
        val pants = outfit.pantsColor
        val belt = 0xFF1D1A18.toInt()

        // Hips and seat.
        val pb = MeshBuilder(if (detailed) 900 else 320)
        val hw = if (female) 0.168f else 0.152f
        loft(pb, listOf(
            Ring(-0.105f, 0.060f * w, 0.060f),
            Ring(-0.060f, 0.135f * w, 0.095f, cz = -0.004f),
            Ring(0.000f, hw * w, 0.112f, cz = -0.008f),
            Ring(0.060f, (hw - 0.010f) * w, 0.100f),
            Ring(0.100f, (if (female) 0.122f else 0.140f) * w, 0.094f)
        ), seg) { y, _ -> if (y > 0.062f) belt else pants }
        pelvis = pb.build()

        // Waist, ribcage, chest and shoulders, with an open jacket front showing the shirt.
        val tb = MeshBuilder(if (detailed) 2000 else 700)
        val waist = if (female) 0.116f else 0.139f
        val chest = if (female) 0.156f else 0.180f
        val shoulder = if (female) 0.176f else 0.200f
        loft(tb, listOf(
            Ring(0.070f, (waist + 0.006f) * w, 0.097f),
            Ring(0.160f, waist * w, 0.093f, sq = 2.3f),
            Ring(0.260f, (waist + 0.020f) * w, 0.104f, cz = 0.004f, sq = 2.4f),
            Ring(0.350f, chest * w, if (female) 0.122f else 0.118f, cz = if (female) 0.018f else 0.008f, sq = 2.5f),
            Ring(0.420f, (chest + 0.012f) * w, 0.108f, cz = 0.004f, sq = 2.6f),
            Ring(0.475f, shoulder * w, 0.090f, sq = 2.8f),
            Ring(0.515f, (shoulder - 0.040f) * w, 0.078f, sq = 2.4f),
            Ring(0.545f, 0.098f * w, 0.068f, cz = -0.004f),
            Ring(0.570f, 0.058f, 0.058f, cz = -0.004f)
        ), seg, capTop = true) { y, a ->
            val front = abs(a - HALF_PI)
            val vWidth = 0.16f + ((y - 0.10f).coerceAtLeast(0f)) * 1.05f
            when {
                y > 0.545f -> skin
                front < vWidth * 0.62f -> shirt
                front < vWidth * 0.62f + 0.16f -> shade(jacket, 0.78f)
                y < 0.11f -> shade(jacket, 0.72f)
                else -> jacket
            }
        }
        torso = tb.build()

        head = buildHead(outfit, female)

        val ab = MeshBuilder(if (detailed) 700 else 280)
        val armW = (if (female) 0.86f else 1f) * w
        loft(ab, listOf(
            Ring(-0.305f, 0.034f * armW, 0.035f * armW),
            Ring(-0.230f, 0.039f * armW, 0.041f * armW),
            Ring(-0.130f, 0.047f * armW, 0.050f * armW),
            Ring(-0.040f, 0.054f * armW, 0.056f * armW),
            Ring(0.020f, 0.052f * armW, 0.053f * armW),
            Ring(0.050f, 0.028f * armW, 0.030f * armW)
        ), limbSeg, capTop = true) { _, _ -> jacket }
        upperArm = ab.build()

        fun makeForearm(right: Boolean): GlMesh {
            val b = MeshBuilder(if (detailed) 1800 else 420)
            loft(b, listOf(
                Ring(-0.262f, 0.024f * armW, 0.030f * armW),
                Ring(-0.232f, 0.026f * armW, 0.032f * armW),
                Ring(-0.226f, 0.033f * armW, 0.037f * armW),
                Ring(-0.140f, 0.039f * armW, 0.042f * armW),
                Ring(-0.040f, 0.043f * armW, 0.044f * armW),
                Ring(0.025f, 0.030f * armW, 0.032f * armW)
            ), limbSeg, capTop = true) { y, _ -> if (y < -0.229f) skin else jacket }
            // Palm, facing the thigh.
            loft(b, listOf(
                Ring(-0.345f, 0.012f, 0.034f),
                Ring(-0.320f, 0.017f, 0.038f),
                Ring(-0.285f, 0.019f, 0.031f),
                Ring(-0.258f, 0.021f, 0.027f)
            ), if (detailed) 12 else 6, capBottom = true) { _, _ -> skin }
            val inward = if (right) -1f else 1f
            if (detailed) {
                val lengths = floatArrayOf(0.066f, 0.076f, 0.072f, 0.056f)
                for (i in 0 until 4) {
                    val z = 0.026f - i * 0.0175f
                    val tip = -0.340f - lengths[i]
                    loft(b, listOf(
                        Ring(tip, 0.0062f, 0.0062f, cz = z, cx = inward * 0.008f),
                        Ring(tip + lengths[i] * 0.5f, 0.0078f, 0.0078f, cz = z, cx = inward * 0.003f),
                        Ring(-0.338f, 0.0086f, 0.0086f, cz = z)
                    ), 7, capBottom = true) { _, _ -> skin }
                }
                loft(b, listOf(
                    Ring(-0.352f, 0.0075f, 0.0075f, cz = 0.052f, cx = inward * 0.012f),
                    Ring(-0.320f, 0.010f, 0.010f, cz = 0.044f, cx = inward * 0.010f),
                    Ring(-0.285f, 0.013f, 0.013f, cz = 0.026f, cx = inward * 0.006f)
                ), 8, capBottom = true) { _, _ -> skin }
            } else {
                loft(b, listOf(
                    Ring(-0.400f, 0.008f, 0.024f),
                    Ring(-0.342f, 0.012f, 0.034f)
                ), 6, capBottom = true) { _, _ -> skin }
            }
            return b.build()
        }
        leftForearm = makeForearm(false)
        rightForearm = makeForearm(true)

        val legW = (if (female) 0.95f else 1f) * w
        val th = MeshBuilder(if (detailed) 700 else 320)
        loft(th, listOf(
            Ring(-0.455f, 0.050f * legW, 0.054f * legW),
            Ring(-0.400f, 0.053f * legW, 0.058f * legW),
            Ring(-0.300f, 0.062f * legW, 0.067f * legW),
            Ring(-0.180f, 0.073f * legW, 0.079f * legW),
            Ring(-0.060f, 0.082f * legW, 0.090f * legW, cz = -0.004f),
            Ring(0.030f, 0.070f * legW, 0.078f * legW),
            Ring(0.060f, 0.040f * legW, 0.046f * legW)
        ), limbSeg, capTop = true) { _, _ -> pants }
        thigh = th.build()

        val sb = MeshBuilder(if (detailed) 700 else 320)
        loft(sb, listOf(
            Ring(-0.435f, 0.047f * legW, 0.052f * legW),
            Ring(-0.385f, 0.042f * legW, 0.047f * legW),
            Ring(-0.280f, 0.046f * legW, 0.052f * legW, cz = -0.004f),
            Ring(-0.140f, 0.056f * legW, 0.065f * legW, cz = -0.010f),
            Ring(-0.040f, 0.053f * legW, 0.058f * legW),
            Ring(0.025f, 0.050f * legW, 0.053f * legW),
            Ring(0.050f, 0.030f * legW, 0.032f * legW)
        ), limbSeg, capTop = true) { _, _ -> pants }
        shin = sb.build()

        val fb = MeshBuilder(if (detailed) 700 else 280)
        val sole = 0xFFDCD9D2.toInt()
        loft(fb, listOf(
            Ring(-0.080f, 0.046f, 0.122f, cz = 0.048f, sq = 2.7f),
            Ring(-0.056f, 0.052f, 0.132f, cz = 0.048f, sq = 2.7f),
            Ring(-0.040f, 0.049f, 0.122f, cz = 0.042f, sq = 2.5f),
            Ring(-0.014f, 0.045f, 0.088f, cz = 0.018f, sq = 2.3f),
            Ring(0.014f, 0.042f, 0.052f, cz = -0.002f),
            Ring(0.032f, 0.040f, 0.043f)
        ), limbSeg, capBottom = true, capTop = true) { y, _ -> if (y < -0.052f) sole else outfit.shoeColor }
        foot = fb.build()
    }

    private fun buildHead(outfit: OutfitStyle, female: Boolean): GlMesh {
        val skin = outfit.skinColor
        val hair = outfit.hairColor
        val b = MeshBuilder(if (detailed) 4200 else 900)
        val hs = if (detailed) 24 else 12
        val jaw = if (female) 0.90f else 1f
        // neck
        loft(b, listOf(
            Ring(-0.020f, 0.054f * jaw, 0.056f * jaw),
            Ring(0.050f, 0.047f * jaw, 0.050f * jaw),
            Ring(0.120f, 0.049f * jaw, 0.050f * jaw, cz = -0.004f)
        ), limbSeg) { _, _ -> shade(skin, 0.93f) }
        val skull = listOf(
            Ring(0.076f, 0.022f, 0.026f, cz = 0.062f),
            Ring(0.092f, 0.048f * jaw, 0.054f, cz = 0.040f),
            Ring(0.118f, 0.066f * jaw, 0.078f, cz = 0.020f),
            Ring(0.150f, 0.076f * jaw, 0.090f, cz = 0.010f),
            Ring(0.185f, 0.081f, 0.096f, cz = 0.006f),
            Ring(0.215f, 0.080f, 0.096f, cz = 0.003f),
            Ring(0.245f, 0.085f, 0.102f, cz = 0.000f),
            Ring(0.278f, 0.079f, 0.097f, cz = -0.005f),
            Ring(0.302f, 0.062f, 0.078f, cz = -0.008f),
            Ring(0.318f, 0.032f, 0.042f, cz = -0.010f)
        )
        loft(b, skull, hs, capBottom = true, capTop = true) { _, _ -> skin }

        // nose
        loft(b, listOf(
            Ring(0.163f, 0.016f, 0.012f, cz = 0.100f),
            Ring(0.174f, 0.014f, 0.017f, cz = 0.101f),
            Ring(0.195f, 0.008f, 0.012f, cz = 0.098f),
            Ring(0.228f, 0.006f, 0.006f, cz = 0.096f)
        ), if (detailed) 10 else 5, capBottom = true) { _, _ -> skin }
        for (side in intArrayOf(-1, 1)) {
            val x = side * 0.031f
            if (detailed) {
                blob(b, x, 0.214f, 0.0915f, 0.0135f, 0.0072f, 0.009f, 0xFFD9D4CE.toInt())
                blob(b, x, 0.214f, 0.0985f, 0.0056f, 0.0060f, 0.004f, 0xFF33241C.toInt())
                blob(b, x, 0.2215f, 0.0955f, 0.0150f, 0.0033f, 0.008f, shade(skin, 0.82f)) // upper lid
                blob(b, x * 1.04f, 0.2335f, 0.0975f, 0.0185f, 0.0036f, 0.007f, shade(hair, 0.9f)) // brow
                blob(b, side * 0.082f, 0.190f, -0.004f, 0.009f, 0.027f, 0.017f, shade(skin, 0.95f)) // ear
            } else {
                blob(b, x, 0.214f, 0.095f, 0.009f, 0.005f, 0.006f, 0xFF2A201C.toInt())
            }
        }
        val lip = mixColor(skin, 0xFFA04B4E.toInt(), if (female) 0.65f else 0.38f)
        blob(b, 0f, 0.1375f, 0.0925f, 0.022f, 0.0052f, 0.008f, lip)
        blob(b, 0f, 0.1275f, 0.0905f, 0.019f, 0.0060f, 0.008f, shade(lip, 1.08f))

        // Hair: a shell over the skull that stops at the hairline.
        val style = if (female) 3 else outfit.hairStyle % 4
        val grow = floatArrayOf(1.055f, 1.10f, 1.17f, 1.10f)[style]
        val shell = skull.mapIndexed { i, r ->
            val top = if (i >= 7) (grow - 1f) * 0.16f else 0f
            Ring(r.y + top + (if (i == skull.lastIndex) 0.010f else 0f), r.rx * grow, r.rz * grow, cz = r.cz - 0.003f)
        }
        val longHair = female || style == 3
        val hairline = { a: Float ->
            val f = sin(a)
            if (f >= 0f) 0.218f + (0.276f - 0.218f) * f.pow(0.6f) else 0.218f + (0.118f - 0.218f) * (-f)
        }
        loft(b, shell, hs, capTop = true, keep = { y, a -> y > hairline(a) }) { _, _ -> hair }
        if (longHair) {
            loft(b, listOf(
                Ring(-0.050f, 0.050f, 0.026f, cz = -0.082f),
                Ring(0.020f, 0.080f, 0.042f, cz = -0.070f),
                Ring(0.110f, 0.092f, 0.060f, cz = -0.048f),
                Ring(0.200f, 0.090f, 0.078f, cz = -0.030f)
            ), hs, capBottom = true) { _, _ -> shade(hair, 0.92f) }
        }
        return b.build()
    }

    private class Ring(
        val y: Float, val rx: Float, val rz: Float,
        val cz: Float = 0f, val cx: Float = 0f, val sq: Float = 2f
    )

    private fun px(r: Ring, a: Float): Float {
        val c = cos(a)
        return r.cx + (if (r.sq == 2f) c else sign(c) * abs(c).pow(2f / r.sq)) * r.rx
    }

    private fun pz(r: Ring, a: Float): Float {
        val s = sin(a)
        return r.cz + (if (r.sq == 2f) s else sign(s) * abs(s).pow(2f / r.sq)) * r.rz
    }

    /** Smooth-shaded surface through horizontal cross sections, ordered bottom to top. */
    private fun loft(
        b: MeshBuilder, rings: List<Ring>, n: Int,
        capBottom: Boolean = false, capTop: Boolean = false,
        keep: ((Float, Float) -> Boolean)? = null,
        color: (Float, Float) -> Int
    ) {
        val step = TWO_PI / n
        val last = rings.lastIndex
        val norm = FloatArray((last + 1) * n * 3)
        for (i in 0..last) for (s in 0 until n) {
            val a = s * step
            val r = rings[i]
            val lo = rings[max(0, i - 1)]
            val hi = rings[minOf(last, i + 1)]
            val ux = px(r, a + step) - px(r, a - step)
            val uz = pz(r, a + step) - pz(r, a - step)
            val vx = px(hi, a) - px(lo, a)
            val vy = hi.y - lo.y
            val vz = pz(hi, a) - pz(lo, a)
            // outward normal = up-tangent x around-tangent
            var nx = vy * uz
            var ny = vz * ux - vx * uz
            var nz = -vy * ux
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-7f)
            nx /= len; ny /= len; nz /= len
            val k = (i * n + s) * 3
            norm[k] = nx; norm[k + 1] = ny; norm[k + 2] = nz
        }
        fun emit(i: Int, s: Int, c: Int) {
            val r = rings[i]
            val a = (s % n) * step
            val k = (i * n + s % n) * 3
            val x = px(r, a)
            val z = pz(r, a)
            // tiny per-vertex variation reads as skin and fabric grain
            val grain = 1f + 0.035f * sin(x * 911f + r.y * 577f + z * 733f)
            b.vertex(
                x, r.y, z, norm[k], norm[k + 1], norm[k + 2], 0.5f, 0.5f,
                MeshBuilder.red(c) * grain, MeshBuilder.green(c) * grain, MeshBuilder.blue(c) * grain
            )
        }
        for (i in 0 until last) for (s in 0 until n) {
            val midY = (rings[i].y + rings[i + 1].y) * 0.5f
            val midA = (s + 0.5f) * step
            if (keep != null && !keep(midY, midA)) continue
            val c = color(midY, midA)
            emit(i, s + 1, c); emit(i, s, c); emit(i + 1, s, c)
            emit(i, s + 1, c); emit(i + 1, s, c); emit(i + 1, s + 1, c)
        }
        fun cap(r: Ring, up: Boolean) {
            val ny = if (up) 1f else -1f
            for (s in 0 until n) {
                val a0 = s * step
                val a1 = (s + 1) * step
                val c = color(r.y, a0)
                val cr = MeshBuilder.red(c); val cg = MeshBuilder.green(c); val cbl = MeshBuilder.blue(c)
                fun v(x: Float, z: Float) = b.vertex(x, r.y, z, 0f, ny, 0f, 0.5f, 0.5f, cr, cg, cbl)
                v(r.cx, r.cz)
                if (up) { v(px(r, a1), pz(r, a1)); v(px(r, a0), pz(r, a0)) }
                else { v(px(r, a0), pz(r, a0)); v(px(r, a1), pz(r, a1)) }
            }
        }
        if (capBottom) cap(rings.first(), false)
        if (capTop) cap(rings.last(), true)
    }

    /** Small ellipsoid used for facial features. */
    private fun blob(b: MeshBuilder, x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float, c: Int) {
        val lat = if (detailed) 5 else 3
        val rings = (0..lat).map { i ->
            val t = -HALF_PI + PI_F * i / lat
            val k = cos(t).coerceAtLeast(0.05f)
            Ring(y + sin(t) * ry, rx * k, rz * k, cz = z, cx = x)
        }
        loft(b, rings, if (detailed) 10 else 5) { _, _ -> c }
    }

    fun release() {
        pelvis.release(); torso.release(); head.release(); upperArm.release()
        leftForearm.release(); rightForearm.release(); thigh.release(); shin.release(); foot.release()
    }

    private val mRoot = FloatArray(16)
    private val mHips = FloatArray(16)
    private val mTorso = FloatArray(16)
    private val mPart = FloatArray(16)
    private val mSub = FloatArray(16)
    private val mFoot = FloatArray(16)
    private val mWeapon = FloatArray(16)
    private val mMvp = FloatArray(16)

    fun draw(
        shader: WorldShader,
        vpMatrix: FloatArray,
        whiteTexId: Int,
        x: Float, y: Float, z: Float,
        yawDeg: Float,
        speedRatio: Float,
        animPhase: Float,
        airborne: Float,
        interactBlend: Float,
        scale: Float = 1.0f,
        seated: Boolean = false,
        aimBlend: Float = 0f,
        aimPitchDeg: Float = 0f,
        reloadBlend: Float = 0f,
        recoilKick: Float = 0f,
        heldWeapon: GlMesh? = null,
        muzzleFlashMesh: GlMesh? = null,
        muzzleFlashAlpha: Float = 0f,
        crouch: Float = 0f
    ) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, whiteTexId)
        GLES20.glUniform1f(shader.uSpecPower, 0.16f)
        GLES20.glUniform1f(shader.uWindowGlow, 0f)

        Matrix.setIdentityM(mRoot, 0)
        Matrix.translateM(mRoot, 0, x, y, z)
        Matrix.rotateM(mRoot, 0, yawDeg, 0f, 1f, 0f)
        if (scale != 1f) Matrix.scaleM(mRoot, 0, scale, scale, scale)

        if (seated) {
            System.arraycopy(mRoot, 0, mTorso, 0, 16)
            Matrix.rotateM(mTorso, 0, -6f, 1f, 0f, 0f)
            emit(shader, vpMatrix, mTorso, pelvis)
            emit(shader, vpMatrix, mTorso, torso)
            System.arraycopy(mTorso, 0, mPart, 0, 16)
            Matrix.translateM(mPart, 0, 0f, 0.555f, 0f)
            emit(shader, vpMatrix, mPart, head)
            drawArm(shader, vpMatrix, -1f, -58f, 38f, null, 0f, null, 0f)
            drawArm(shader, vpMatrix, 1f, -58f, 38f, null, 0f, null, 0f)
            return
        }

        val speed = speedRatio * 7.2f
        val moving = smooth(0.05f, 0.9f, speed)
        val run = smooth(2.3f, 4.6f, speed)
        val air = airborne.coerceIn(0f, 1f)
        val p = animPhase
        val sp = sin(p)
        val cp = cos(p)

        // Leg angles in degrees. Negative hip pitch swings the leg forward; positive knee folds back.
        val hipAmp = mix(25f, 40f, run) * moving
        fun hip(s: Float) = -hipAmp * s - 7f * run * moving
        fun knee(s: Float, c: Float): Float {
            val swing = max(0f, c).pow(1.4f) * mix(56f, 98f, run)
            val stance = max(0f, -c) * mix(9f, 24f, run)
            return (swing + stance) * moving + 2f + abs(s) * 2f * moving
        }
        var lHip = hip(sp)
        var rHip = hip(-sp)
        var lKnee = knee(sp, cp)
        var rKnee = knee(-sp, -cp)

        // Landing and interaction crouch.
        val bend = crouch.coerceIn(0f, 1f)
        lHip -= 26f * bend; rHip -= 26f * bend
        lKnee += 50f * bend; rKnee += 50f * bend

        // Pelvis height comes from whichever leg reaches lowest, so that foot stays planted.
        val reach = max(legReach(lHip, lKnee), legReach(rHip, rKnee))
        val flight = abs(sp).pow(2f) * 0.055f * run * moving
        val pelvisY = reach + ANKLE_HEIGHT + flight

        if (air > 0.1f) {
            lHip = -38f * air; lKnee = 62f * air
            rHip = -8f * air; rKnee = 30f * air
        }

        val idle = 1f - moving
        val breath = sin(p * 0.9f) * idle
        val sway = sin(p * 0.37f) * 0.012f * idle
        val lean = (mix(3f, 13f, run) * moving * (1f - aimBlend * 0.6f) + interactBlend * 14f + aimBlend * 3f + bend * 18f) * (1f - air * 0.4f)
        val twist = sp * mix(5f, 9f, run) * moving * (1f - aimBlend * 0.85f)
        val aimPitch = aimPitchDeg.coerceIn(-36f, 36f)

        System.arraycopy(mRoot, 0, mHips, 0, 16)
        Matrix.translateM(mHips, 0, sway, pelvisY, 0f)

        System.arraycopy(mHips, 0, mPart, 0, 16)
        Matrix.rotateM(mPart, 0, -twist * 0.6f, 0f, 1f, 0f)
        emit(shader, vpMatrix, mPart, pelvis)

        System.arraycopy(mHips, 0, mTorso, 0, 16)
        Matrix.rotateM(mTorso, 0, lean, 1f, 0f, 0f)
        Matrix.rotateM(mTorso, 0, twist, 0f, 1f, 0f)
        System.arraycopy(mTorso, 0, mPart, 0, 16)
        val inhale = 1f + breath * 0.012f
        Matrix.scaleM(mPart, 0, inhale, 1f, inhale)
        emit(shader, vpMatrix, mPart, torso)

        System.arraycopy(mTorso, 0, mPart, 0, 16)
        Matrix.translateM(mPart, 0, 0f, 0.555f + breath * 0.003f, 0f)
        Matrix.rotateM(mPart, 0, -twist * 0.8f + sin(p * 0.23f) * 9f * idle, 0f, 1f, 0f)
        Matrix.rotateM(mPart, 0, -lean * 0.6f + aimPitch * 0.45f * aimBlend, 1f, 0f, 0f)
        emit(shader, vpMatrix, mPart, head)

        val armSwing = sp * mix(22f, 46f, run) * moving
        val baseElbow = mix(10f + 10f * moving, 82f, run)
        val reloadWave = sin(reloadBlend * PI_F)
        val armed = heldWeapon != null

        val lPitch = when {
            air > 0.1f -> -42f * air
            reloadBlend > 0.05f -> -64f - reloadWave * 22f
            armed && aimBlend > 0.05f -> (-76f + aimPitch) * aimBlend + armSwing * (1f - aimBlend)
            else -> armSwing - interactBlend * 62f
        }
        val lElbow = when {
            reloadBlend > 0.05f -> 46f + reloadWave * 28f
            armed && aimBlend > 0.05f -> 38f * aimBlend
            else -> max(baseElbow + max(0f, -sp) * 18f * moving, interactBlend * 35f)
        }
        val rPitch = when {
            air > 0.1f -> -30f * air
            reloadBlend > 0.05f -> -52f + reloadWave * 14f
            armed && aimBlend > 0.05f -> (-88f + aimPitch - recoilKick * 18f) * aimBlend - armSwing * (1f - aimBlend)
            armed -> -40f + aimPitch * 0.4f - recoilKick * 14f
            else -> -armSwing - interactBlend * 40f
        }
        val rElbow = if (armed) 8f + aimBlend * 4f + recoilKick * 14f + reloadWave * 18f else baseElbow + max(0f, sp) * 18f * moving

        drawArm(shader, vpMatrix, -1f, lPitch, lElbow, null, 0f, null, 0f)
        drawArm(shader, vpMatrix, 1f, rPitch, rElbow, heldWeapon, recoilKick, muzzleFlashMesh, muzzleFlashAlpha)
        drawLeg(shader, vpMatrix, -1f, lHip, lKnee, air)
        drawLeg(shader, vpMatrix, 1f, rHip, rKnee, air)
    }

    private fun legReach(hipDeg: Float, kneeDeg: Float): Float {
        val h = hipDeg * DEG
        val k = (hipDeg + kneeDeg) * DEG
        return THIGH * cos(h) + SHIN * cos(k)
    }

    private fun drawArm(
        shader: WorldShader, vp: FloatArray, side: Float,
        pitchDeg: Float, elbowDeg: Float,
        weapon: GlMesh?, recoilKick: Float, muzzleFlash: GlMesh?, muzzleAlpha: Float
    ) {
        System.arraycopy(mTorso, 0, mPart, 0, 16)
        Matrix.translateM(mPart, 0, side * shoulderX, 0.455f, 0f)
        Matrix.rotateM(mPart, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(mPart, 0, side * 6f, 0f, 0f, 1f)
        emit(shader, vp, mPart, upperArm)

        System.arraycopy(mPart, 0, mSub, 0, 16)
        Matrix.translateM(mSub, 0, 0f, -0.29f, 0f)
        Matrix.rotateM(mSub, 0, -elbowDeg, 1f, 0f, 0f)
        emit(shader, vp, mSub, if (side < 0f) leftForearm else rightForearm)

        if (weapon != null) {
            System.arraycopy(mSub, 0, mWeapon, 0, 16)
            Matrix.translateM(mWeapon, 0, 0f, -0.31f, 0.04f - recoilKick * 0.07f)
            Matrix.rotateM(mWeapon, 0, 88f - recoilKick * 12f, 1f, 0f, 0f)
            GLES20.glUniform1f(shader.uSpecPower, 0.48f)
            emit(shader, vp, mWeapon, weapon)
            if (muzzleFlash != null && muzzleAlpha > 0.05f) {
                Matrix.translateM(mWeapon, 0, 0f, 0.05f, 0.56f)
                val s = 0.7f + muzzleAlpha * 0.9f
                Matrix.scaleM(mWeapon, 0, s, s, s * 1.4f)
                emit(shader, vp, mWeapon, muzzleFlash)
            }
            GLES20.glUniform1f(shader.uSpecPower, 0.16f)
        }
    }

    private fun drawLeg(shader: WorldShader, vp: FloatArray, side: Float, hipDeg: Float, kneeDeg: Float, air: Float) {
        System.arraycopy(mHips, 0, mPart, 0, 16)
        Matrix.translateM(mPart, 0, side * hipX, 0f, 0f)
        Matrix.rotateM(mPart, 0, hipDeg, 1f, 0f, 0f)
        emit(shader, vp, mPart, thigh)

        System.arraycopy(mPart, 0, mSub, 0, 16)
        Matrix.translateM(mSub, 0, 0f, -THIGH, 0f)
        Matrix.rotateM(mSub, 0, kneeDeg, 1f, 0f, 0f)
        emit(shader, vp, mSub, shin)

        System.arraycopy(mSub, 0, mFoot, 0, 16)
        Matrix.translateM(mFoot, 0, 0f, -SHIN, 0f)
        // Keep the sole level with the ground, with a little toe drop while the leg trails.
        val toe = if (air > 0.1f) 20f else max(0f, hipDeg) * 0.45f
        Matrix.rotateM(mFoot, 0, -(hipDeg + kneeDeg) + toe, 1f, 0f, 0f)
        emit(shader, vp, mFoot, foot)
    }

    private fun emit(shader: WorldShader, vp: FloatArray, model: FloatArray, mesh: GlMesh) {
        Matrix.multiplyMM(mMvp, 0, vp, 0, model, 0)
        GLES20.glUniformMatrix4fv(shader.uModel, 1, false, model, 0)
        GLES20.glUniformMatrix4fv(shader.uMvp, 1, false, mMvp, 0)
        mesh.draw(shader.aPos, shader.aNorm, shader.aUv, shader.aColor, shader.aEmissive)
    }

    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun smooth(e0: Float, e1: Float, v: Float): Float {
        val t = ((v - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun shade(c: Int, k: Float): Int {
        fun ch(s: Int) = (((c shr s) and 0xFF) * k).toInt().coerceIn(0, 255) shl s
        return (0xFF shl 24) or ch(16) or ch(8) or ch(0)
    }

    private fun mixColor(a: Int, b: Int, t: Float): Int {
        fun ch(s: Int) = mix(((a shr s) and 0xFF).toFloat(), ((b shr s) and 0xFF).toFloat(), t).toInt().coerceIn(0, 255) shl s
        return (0xFF shl 24) or ch(16) or ch(8) or ch(0)
    }

    private companion object {
        const val PI_F = 3.14159265f
        const val TWO_PI = 6.2831855f
        const val HALF_PI = 1.5707964f
        const val DEG = 0.017453292f
        const val THIGH = 0.44f
        const val SHIN = 0.43f
        const val ANKLE_HEIGHT = 0.08f
    }
}
