package com.example.game.entities

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.OutfitStyle
import com.example.game.engine.GlMesh
import com.example.game.engine.MeshBuilder
import com.example.game.engine.WorldShader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Refined articulated human character (~1.79m tall) with natural proportions,
 * sculpted anatomy, jaw/nose/ears/lips, 4 distinct hairstyles (`outfit.hairStyle`),
 * articulated hands with thumbs, athletic sneakers, seated driving pose,
 * weapon aim/recoil pose, and carjack reach animation.
 */
class ArticulatedCharacterRig(outfit: OutfitStyle) {
    val torso: GlMesh
    val head: GlMesh
    val leftUpperArm: GlMesh
    val rightUpperArm: GlMesh
    val leftForearm: GlMesh
    val rightForearm: GlMesh
    val leftThigh: GlMesh
    val rightThigh: GlMesh
    val leftShin: GlMesh
    val rightShin: GlMesh

    init {
        val tb = MeshBuilder(420)
        // Pelvis, hips, tailored belt & buckle
        tb.ellipsoid(0f, 0.0f, 0f, 0.166f, 0.112f, 0.116f, 8, 12, outfit.pantsColor)
        tb.cylinder(0f, 0.04f, 0f, 0.158f, 0.162f, 0.046f, 12, 0xFF1D1A18.toInt())
        tb.box(0f, 0.062f, 0.117f, 0.056f, 0.040f, 0.022f, outfit.accentColor)
        // Anatomical torso taper (waist -> ribcage -> broad shoulders)
        tb.cylinder(0f, 0.08f, 0f, 0.152f, 0.204f, 0.45f, 14, outfit.jacketColor)
        tb.ellipsoid(0f, 0.36f, 0.024f, 0.194f, 0.132f, 0.132f, 8, 12, outfit.jacketColor)
        // Shirt V-front + jacket lapels / zipper seam
        tb.box(0f, 0.34f, 0.132f, 0.118f, 0.37f, 0.075f, outfit.shirtColor)
        tb.box(-0.070f, 0.33f, 0.145f, 0.034f, 0.39f, 0.038f, outfit.accentColor)
        tb.box(0.070f, 0.33f, 0.145f, 0.034f, 0.39f, 0.038f, outfit.accentColor)
        // Collar, trapezius slope & rounded deltoid shoulders
        tb.cylinder(0f, 0.495f, 0f, 0.140f, 0.102f, 0.078f, 12, outfit.jacketColor)
        tb.ellipsoid(-0.21f, 0.468f, 0f, 0.080f, 0.080f, 0.086f, 8, 10, outfit.jacketColor)
        tb.ellipsoid(0.21f, 0.468f, 0f, 0.080f, 0.080f, 0.086f, 8, 10, outfit.jacketColor)
        // Subtle minimal urban pack on back
        tb.box(0f, 0.31f, -0.158f, 0.21f, 0.31f, 0.075f, outfit.pantsColor)
        tb.box(0f, 0.42f, -0.200f, 0.13f, 0.024f, 0.015f, outfit.accentColor)
        torso = tb.build()

        // Contoured head with jaw taper, nose bridge, lips, eyes, eyebrows, ears & 4 hairstyles
        val hb = MeshBuilder(440)
        hb.cylinder(0f, 0.0f, 0f, 0.062f, 0.054f, 0.112f, 12, outfit.skinColor)
        hb.ellipsoid(0f, 0.198f, 0.008f, 0.100f, 0.124f, 0.114f, 10, 14, outfit.skinColor)
        hb.ellipsoid(0f, 0.142f, 0.028f, 0.074f, 0.060f, 0.080f, 8, 10, outfit.skinColor) // Chin/jaw
        hb.ellipsoid(0f, 0.186f, 0.116f, 0.016f, 0.028f, 0.021f, 5, 6, outfit.skinColor) // Nose
        hb.ellipsoid(0f, 0.145f, 0.102f, 0.026f, 0.009f, 0.013f, 4, 6, 0xFF9C5E52.toInt()) // Lips
        hb.ellipsoid(-0.102f, 0.196f, -0.004f, 0.017f, 0.032f, 0.019f, 6, 6, outfit.skinColor) // Left ear
        hb.ellipsoid(0.102f, 0.196f, -0.004f, 0.017f, 0.032f, 0.019f, 6, 6, outfit.skinColor) // Right ear

        // Distinct hairstyles driven by outfit.hairStyle (0..3)
        when (outfit.hairStyle % 4) {
            0 -> {
                // Short textured fade / cropped urban cut
                hb.ellipsoid(0f, 0.252f, -0.012f, 0.106f, 0.086f, 0.114f, 9, 12, outfit.hairColor)
                hb.ellipsoid(0f, 0.288f, 0.028f, 0.088f, 0.044f, 0.086f, 7, 10, outfit.hairColor)
            }
            1 -> {
                // Swept side-part volume
                hb.ellipsoid(0f, 0.246f, -0.016f, 0.110f, 0.098f, 0.118f, 9, 12, outfit.hairColor)
                hb.ellipsoid(0.028f, 0.292f, 0.044f, 0.092f, 0.056f, 0.094f, 7, 10, outfit.hairColor)
                hb.ellipsoid(-0.042f, 0.278f, 0.058f, 0.058f, 0.036f, 0.068f, 6, 8, outfit.hairColor)
                hb.ellipsoid(0f, 0.208f, -0.086f, 0.088f, 0.078f, 0.056f, 6, 8, outfit.hairColor)
            }
            2 -> {
                // Full curly / textured crown
                hb.ellipsoid(0f, 0.258f, -0.012f, 0.118f, 0.106f, 0.124f, 9, 12, outfit.hairColor)
                hb.ellipsoid(-0.066f, 0.268f, 0.012f, 0.068f, 0.068f, 0.084f, 6, 8, outfit.hairColor)
                hb.ellipsoid(0.066f, 0.268f, 0.012f, 0.068f, 0.068f, 0.084f, 6, 8, outfit.hairColor)
                hb.ellipsoid(0f, 0.298f, 0.032f, 0.092f, 0.062f, 0.088f, 6, 8, outfit.hairColor)
            }
            else -> {
                // Slicked back with ponytail
                hb.ellipsoid(0f, 0.246f, -0.020f, 0.107f, 0.090f, 0.116f, 9, 12, outfit.hairColor)
                hb.ellipsoid(0f, 0.274f, 0.018f, 0.092f, 0.046f, 0.090f, 7, 10, outfit.hairColor)
                hb.ellipsoid(0f, 0.214f, -0.116f, 0.044f, 0.044f, 0.044f, 6, 8, outfit.accentColor)
                hb.cylinder(0f, 0.115f, -0.132f, 0.026f, 0.044f, 0.125f, 8, outfit.hairColor)
            }
        }

        // Crisp expressive eyes & brows
        hb.box(-0.036f, 0.215f, 0.103f, 0.031f, 0.010f, 0.015f, outfit.hairColor)
        hb.box(0.036f, 0.215f, 0.103f, 0.031f, 0.010f, 0.015f, outfit.hairColor)
        hb.box(-0.036f, 0.198f, 0.105f, 0.024f, 0.014f, 0.012f, 0xFFEDEAE4.toInt())
        hb.box(0.036f, 0.198f, 0.105f, 0.024f, 0.014f, 0.012f, 0xFFEDEAE4.toInt())
        hb.box(-0.036f, 0.198f, 0.108f, 0.012f, 0.012f, 0.010f, 0xFF1A1E24.toInt())
        hb.box(0.036f, 0.198f, 0.108f, 0.012f, 0.012f, 0.010f, 0xFF1A1E24.toInt())
        head = hb.build()

        fun makeUpperArm(): GlMesh {
            val b = MeshBuilder(128)
            b.cylinder(0f, -0.28f, 0f, 0.047f, 0.061f, 0.28f, 10, outfit.jacketColor)
            b.ellipsoid(0f, -0.28f, 0f, 0.047f, 0.044f, 0.047f, 6, 8, outfit.jacketColor)
            return b.build()
        }
        leftUpperArm = makeUpperArm()
        rightUpperArm = makeUpperArm()

        fun makeForearm(isRight: Boolean): GlMesh {
            val b = MeshBuilder(156)
            b.cylinder(0f, -0.23f, 0f, 0.037f, 0.046f, 0.23f, 10, outfit.jacketColor)
            b.cylinder(0f, -0.244f, 0f, 0.039f, 0.039f, 0.028f, 10, outfit.shirtColor)
            // Sculpted palm + thumb silhouette
            b.ellipsoid(0f, -0.296f, 0.008f, 0.034f, 0.052f, 0.024f, 6, 8, outfit.skinColor)
            b.ellipsoid(if (isRight) -0.028f else 0.028f, -0.284f, 0.024f, 0.014f, 0.024f, 0.016f, 4, 6, outfit.skinColor)
            return b.build()
        }
        leftForearm = makeForearm(false)
        rightForearm = makeForearm(true)

        fun makeThigh(): GlMesh {
            val b = MeshBuilder(128)
            b.ellipsoid(0f, -0.02f, 0f, 0.080f, 0.070f, 0.080f, 6, 10, outfit.pantsColor)
            b.cylinder(0f, -0.43f, 0f, 0.059f, 0.079f, 0.41f, 10, outfit.pantsColor)
            b.ellipsoid(0f, -0.43f, 0f, 0.057f, 0.054f, 0.059f, 6, 8, outfit.pantsColor)
            return b.build()
        }
        leftThigh = makeThigh()
        rightThigh = makeThigh()

        fun makeShin(): GlMesh {
            val b = MeshBuilder(148)
            b.cylinder(0f, -0.39f, 0f, 0.045f, 0.057f, 0.39f, 10, outfit.pantsColor)
            b.ellipsoid(0f, -0.41f, 0.052f, 0.050f, 0.040f, 0.114f, 6, 8, outfit.shoeColor)
            b.box(0f, -0.452f, 0.052f, 0.100f, 0.026f, 0.222f, 0xFFEDEBE6.toInt())
            b.box(0f, -0.402f, 0.095f, 0.094f, 0.026f, 0.054f, outfit.accentColor)
            return b.build()
        }
        leftShin = makeShin()
        rightShin = makeShin()
    }

    fun release() {
        torso.release(); head.release()
        leftUpperArm.release(); rightUpperArm.release()
        leftForearm.release(); rightForearm.release()
        leftThigh.release(); rightThigh.release()
        leftShin.release(); rightShin.release()
    }

    private val mRoot = FloatArray(16)
    private val mTorso = FloatArray(16)
    private val mPart = FloatArray(16)
    private val mSub = FloatArray(16)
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
        muzzleFlashAlpha: Float = 0f
    ) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, whiteTexId)
        GLES20.glUniform1f(shader.uSpecPower, 0.16f)
        GLES20.glUniform1f(shader.uWindowGlow, 0f)

        if (seated) {
            Matrix.setIdentityM(mRoot, 0)
            Matrix.translateM(mRoot, 0, x, y, z)
            Matrix.rotateM(mRoot, 0, yawDeg, 0f, 1f, 0f)
            if (scale != 1f) Matrix.scaleM(mRoot, 0, scale, scale, scale)

            System.arraycopy(mRoot, 0, mTorso, 0, 16)
            Matrix.rotateM(mTorso, 0, -6f, 1f, 0f, 0f)
            emitMesh(shader, vpMatrix, mTorso, torso)

            System.arraycopy(mTorso, 0, mPart, 0, 16)
            Matrix.translateM(mPart, 0, 0f, 0.53f, 0f)
            emitMesh(shader, vpMatrix, mPart, head)

            drawArm(shader, vpMatrix, mTorso, -0.21f, -58f, 38f, leftUpperArm, leftForearm, null, 0f, null, 0f)
            drawArm(shader, vpMatrix, mTorso, 0.21f, -58f, 38f, rightUpperArm, rightForearm, null, 0f, null, 0f)
            return
        }

        val breath = sin(animPhase * 0.45f) * 0.014f * (1f - speedRatio * 0.5f)
        val stride = animPhase * (if (speedRatio > 0.72f) 1.05f else 0.9f)
        val bob = abs(sin(stride)) * 0.055f * speedRatio * (1f - airborne)
        val forwardLean = (speedRatio * 10f * (1f - aimBlend * 0.6f) + interactBlend * 12f + aimBlend * 3f) * (1f - airborne * 0.4f)
        val torsoTwist = sin(stride) * 7f * speedRatio * (1f - aimBlend * 0.85f)
        val aimPitchClamped = aimPitchDeg.coerceIn(-36f, 36f)

        Matrix.setIdentityM(mRoot, 0)
        Matrix.translateM(mRoot, 0, x, y + (0.90f + bob + breath) * scale, z)
        Matrix.rotateM(mRoot, 0, yawDeg, 0f, 1f, 0f)
        if (scale != 1f) Matrix.scaleM(mRoot, 0, scale, scale, scale)

        System.arraycopy(mRoot, 0, mTorso, 0, 16)
        Matrix.rotateM(mTorso, 0, forwardLean, 1f, 0f, 0f)
        Matrix.rotateM(mTorso, 0, torsoTwist, 0f, 1f, 0f)
        emitMesh(shader, vpMatrix, mTorso, torso)

        System.arraycopy(mTorso, 0, mPart, 0, 16)
        Matrix.translateM(mPart, 0, 0f, 0.53f, 0f)
        Matrix.rotateM(mPart, 0, -torsoTwist * 0.65f, 0f, 1f, 0f)
        Matrix.rotateM(mPart, 0, -forwardLean * 0.45f + aimPitchClamped * 0.45f * aimBlend + sin(animPhase * 0.3f) * 1.4f, 1f, 0f, 0f)
        emitMesh(shader, vpMatrix, mPart, head)

        val legSwing = sin(stride) * (28f + speedRatio * 18f) * speedRatio
        val armSwing = -sin(stride) * (26f + speedRatio * 20f) * speedRatio
        val reloadWave = sin(reloadBlend * Math.PI.toFloat())

        val lArmPitch = when {
            airborne > 0.1f -> -38f * airborne
            reloadBlend > 0.05f -> -64f - reloadWave * 22f
            heldWeapon != null && aimBlend > 0.05f -> (-76f + aimPitchClamped) * aimBlend + armSwing * (1f - aimBlend)
            else -> armSwing * (1f - aimBlend) - interactBlend * 62f
        }
        val lElbow = when {
            reloadBlend > 0.05f -> 46f + reloadWave * 28f
            heldWeapon != null && aimBlend > 0.05f -> 38f * aimBlend
            else -> (abs(cos(stride)) * 22f * speedRatio + 10f).coerceAtLeast(8f + interactBlend * 35f)
        }
        val rArmPitch = when {
            airborne > 0.1f -> -24f * airborne
            reloadBlend > 0.05f -> -52f + reloadWave * 14f
            heldWeapon != null && aimBlend > 0.05f -> (-88f + aimPitchClamped - recoilKick * 18f) * aimBlend + (-armSwing) * (1f - aimBlend)
            heldWeapon != null -> -40f + aimPitchClamped * 0.4f - recoilKick * 14f
            else -> -armSwing - interactBlend * 40f
        }
        val rElbow = if (heldWeapon != null) (8f + aimBlend * 4f + recoilKick * 14f + reloadWave * 18f) else (abs(sin(stride)) * 22f * speedRatio + 10f).coerceAtLeast(8f)

        drawArm(shader, vpMatrix, mTorso, -0.21f, lArmPitch, lElbow, leftUpperArm, leftForearm, null, 0f, null, 0f)
        drawArm(shader, vpMatrix, mTorso, 0.21f, rArmPitch, rElbow, rightUpperArm, rightForearm, heldWeapon, recoilKick, muzzleFlashMesh, muzzleFlashAlpha)

        val lLegPitch = if (airborne > 0.1f) -26f * airborne else legSwing
        val rLegPitch = if (airborne > 0.1f) 18f * airborne else -legSwing
        val lKnee = if (airborne > 0.1f) 42f * airborne else (if (cos(stride) > 0f) cos(stride) * 42f * speedRatio else 4f * speedRatio)
        val rKnee = if (airborne > 0.1f) 28f * airborne else (if (cos(stride) < 0f) -cos(stride) * 42f * speedRatio else 4f * speedRatio)
        drawLeg(shader, vpMatrix, mRoot, -0.105f, lLegPitch, lKnee, leftThigh, leftShin)
        drawLeg(shader, vpMatrix, mRoot, 0.105f, rLegPitch, rKnee, rightThigh, rightShin)
    }

    private fun drawArm(
        shader: WorldShader,
        vp: FloatArray,
        parent: FloatArray,
        offsetX: Float,
        pitchDeg: Float,
        elbowDeg: Float,
        upper: GlMesh,
        lower: GlMesh,
        weapon: GlMesh?,
        recoilKick: Float,
        muzzleFlash: GlMesh?,
        muzzleAlpha: Float
    ) {
        System.arraycopy(parent, 0, mPart, 0, 16)
        Matrix.translateM(mPart, 0, offsetX, 0.47f, 0f)
        Matrix.rotateM(mPart, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(mPart, 0, if (offsetX < 0f) -5f else 5f, 0f, 0f, 1f)
        emitMesh(shader, vp, mPart, upper)

        System.arraycopy(mPart, 0, mSub, 0, 16)
        Matrix.translateM(mSub, 0, 0f, -0.27f, 0f)
        Matrix.rotateM(mSub, 0, -elbowDeg, 1f, 0f, 0f)
        emitMesh(shader, vp, mSub, lower)

        if (weapon != null) {
            System.arraycopy(mSub, 0, mWeapon, 0, 16)
            Matrix.translateM(mWeapon, 0, 0f, -0.30f, 0.04f - recoilKick * 0.07f)
            Matrix.rotateM(mWeapon, 0, 88f - recoilKick * 12f, 1f, 0f, 0f)
            GLES20.glUniform1f(shader.uSpecPower, 0.48f)
            emitMesh(shader, vp, mWeapon, weapon)
            if (muzzleFlash != null && muzzleAlpha > 0.05f) {
                Matrix.translateM(mWeapon, 0, 0f, 0.05f, 0.56f)
                val s = 0.7f + muzzleAlpha * 0.9f
                Matrix.scaleM(mWeapon, 0, s, s, s * 1.4f)
                emitMesh(shader, vp, mWeapon, muzzleFlash)
            }
            GLES20.glUniform1f(shader.uSpecPower, 0.16f)
        }
    }

    private fun drawLeg(
        shader: WorldShader,
        vp: FloatArray,
        parent: FloatArray,
        offsetX: Float,
        pitchDeg: Float,
        kneeDeg: Float,
        thigh: GlMesh,
        shin: GlMesh
    ) {
        System.arraycopy(parent, 0, mPart, 0, 16)
        Matrix.translateM(mPart, 0, offsetX, -0.02f, 0f)
        Matrix.rotateM(mPart, 0, pitchDeg, 1f, 0f, 0f)
        emitMesh(shader, vp, mPart, thigh)

        System.arraycopy(mPart, 0, mSub, 0, 16)
        Matrix.translateM(mSub, 0, 0f, -0.42f, 0f)
        Matrix.rotateM(mSub, 0, kneeDeg, 1f, 0f, 0f)
        emitMesh(shader, vp, mSub, shin)
    }

    private fun emitMesh(shader: WorldShader, vp: FloatArray, model: FloatArray, mesh: GlMesh) {
        Matrix.multiplyMM(mMvp, 0, vp, 0, model, 0)
        GLES20.glUniformMatrix4fv(shader.uModel, 1, false, model, 0)
        GLES20.glUniformMatrix4fv(shader.uMvp, 1, false, mMvp, 0)
        mesh.draw(shader.aPos, shader.aNorm, shader.aUv, shader.aColor, shader.aEmissive)
    }
}
