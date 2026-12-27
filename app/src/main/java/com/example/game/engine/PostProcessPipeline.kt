package com.example.game.engine

import android.opengl.GLES20
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Lightweight offscreen Framebuffer Object + attached color texture (+ optional depth renderbuffer).
 */
class GlRenderTarget(
    val fboId: Int,
    val texId: Int,
    val depthRbId: Int,
    val width: Int,
    val height: Int
) {
    fun bind() {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glViewport(0, 0, width, height)
    }

    fun release() {
        if (fboId != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
        if (texId != 0) GLES20.glDeleteTextures(1, intArrayOf(texId), 0)
        if (depthRbId != 0) GLES20.glDeleteRenderbuffers(1, intArrayOf(depthRbId), 0)
    }

    companion object {
        fun create(w: Int, h: Int, withDepth: Boolean, linearFilter: Boolean): GlRenderTarget? {
            val safeW = w.coerceAtLeast(16)
            val safeH = h.coerceAtLeast(16)
            val fboArr = IntArray(1)
            val texArr = IntArray(1)
            val rbArr = IntArray(1)

            GLES20.glGenFramebuffers(1, fboArr, 0)
            GLES20.glGenTextures(1, texArr, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texArr[0])
            val filter = if (linearFilter) GLES20.GL_LINEAR else GLES20.GL_NEAREST
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, filter)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, filter)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, safeW, safeH, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
            )

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboArr[0])
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texArr[0], 0
            )

            var depthRb = 0
            if (withDepth) {
                GLES20.glGenRenderbuffers(1, rbArr, 0)
                depthRb = rbArr[0]
                GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, depthRb)
                GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, safeW, safeH)
                GLES20.glFramebufferRenderbuffer(
                    GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, depthRb
                )
            }

            val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, 0)

            if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
                Log.w("RyonsPost", "FBO incomplete ($status) for ${safeW}x${safeH}, disabling target cleanly")
                if (fboArr[0] != 0) GLES20.glDeleteFramebuffers(1, fboArr, 0)
                if (texArr[0] != 0) GLES20.glDeleteTextures(1, texArr, 0)
                if (depthRb != 0) GLES20.glDeleteRenderbuffers(1, rbArr, 0)
                return null
            }
            return GlRenderTarget(fboArr[0], texArr[0], depthRb, safeW, safeH)
        }
    }
}

/**
 * Full multi-pass mobile rendering pipeline:
 *  1. Directional RGBA Shadow Map FBO (512 / 1024)
 *  2. Linear Scene Depth FBO (half-res)
 *  3. Scene HDR RGBA8 FBO (packed /4.0 range for zero float-extension dependency)
 *  4. Depth-Based SSAO FBO + separable edge-smooth blur
 *  5. Dual-pass Bloom bright extract + separable Gaussian blur pyramid
 *  6. Quarter-res radial Volumetric Light Scattering (God-Rays)
 *  7. Final ACES Tone Mapped + Color Graded + sRGB Composite to screen
 */
class PostProcessPipeline {
    val shadowShader = ShadowDepthShader()
    val depthShader = SceneDepthShader()
    val ssaoShader = SsaoShader()
    val bloomExtractShader = BloomExtractShader()
    val blurShader = BlurShader()
    val volumetricShader = VolumetricShader()
    val compositeShader = PostCompositeShader()

    var shadowTarget: GlRenderTarget? = null
        private set
    var sceneTarget: GlRenderTarget? = null
        private set
    var depthTarget: GlRenderTarget? = null
        private set
    var ssaoTarget: GlRenderTarget? = null
        private set
    var ssaoBlurTarget: GlRenderTarget? = null
        private set
    var bloomA: GlRenderTarget? = null
        private set
    var bloomB: GlRenderTarget? = null
        private set
    var volumetricTarget: GlRenderTarget? = null
        private set

    private var screenW = 0
    private var screenH = 0
    private var currentShadowSize = 0
    private var postEnabled = false
    private val quadBuf: FloatBuffer

    init {
        val verts = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        quadBuf = ByteBuffer.allocateDirect(verts.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply { put(verts); position(0) }
    }

    fun ensureTargets(width: Int, height: Int, wantPost: Boolean, shadowSize: Int): Boolean {
        if (shadowSize != currentShadowSize) {
            shadowTarget?.release()
            shadowTarget = if (shadowSize > 0) GlRenderTarget.create(shadowSize, shadowSize, withDepth = true, linearFilter = false) else null
            currentShadowSize = shadowSize
        }

        if (!wantPost) {
            if (postEnabled) releasePostTargets()
            postEnabled = false
            return false
        }

        val targetW = width.coerceAtLeast(320)
        val targetH = height.coerceAtLeast(180)
        if (targetW == screenW && targetH == screenH && postEnabled && sceneTarget != null) {
            return true
        }

        releasePostTargets()
        screenW = targetW
        screenH = targetH

        sceneTarget = GlRenderTarget.create(targetW, targetH, withDepth = true, linearFilter = true)
        depthTarget = GlRenderTarget.create((targetW / 2).coerceAtLeast(160), (targetH / 2).coerceAtLeast(90), withDepth = true, linearFilter = false)
        ssaoTarget = GlRenderTarget.create((targetW / 2).coerceAtLeast(160), (targetH / 2).coerceAtLeast(90), withDepth = false, linearFilter = true)
        ssaoBlurTarget = GlRenderTarget.create((targetW / 2).coerceAtLeast(160), (targetH / 2).coerceAtLeast(90), withDepth = false, linearFilter = true)
        val bw = (targetW / 4).coerceAtLeast(80)
        val bh = (targetH / 4).coerceAtLeast(45)
        bloomA = GlRenderTarget.create(bw, bh, withDepth = false, linearFilter = true)
        bloomB = GlRenderTarget.create(bw, bh, withDepth = false, linearFilter = true)
        volumetricTarget = GlRenderTarget.create(bw, bh, withDepth = false, linearFilter = true)

        postEnabled = sceneTarget != null
        return postEnabled
    }

    fun runSsao(strength: Float, radius: Float) {
        val dt = depthTarget ?: return
        val st = ssaoTarget ?: return
        val sb = ssaoBlurTarget ?: return

        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)
        st.bind()
        GLES20.glUseProgram(ssaoShader.program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, dt.texId)
        GLES20.glUniform1i(ssaoShader.uDepthTex, 0)
        GLES20.glUniform2f(ssaoShader.uTexelSize, 1f / dt.width, 1f / dt.height)
        GLES20.glUniform1f(ssaoShader.uRadius, radius)
        GLES20.glUniform1f(ssaoShader.uStrength, strength)
        drawFullscreenQuad(ssaoShader.aPos)

        // Two-pass separable blur smooths dither pattern cleanly while retaining edge crispness
        runBlurPass(st.texId, sb, 1f / st.width, 0f)
        runBlurPass(sb.texId, st, 0f, 1f / st.height)
    }

    fun runBloom(threshold: Float) {
        val sc = sceneTarget ?: return
        val ba = bloomA ?: return
        val bb = bloomB ?: return

        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)

        // Extract bright HDR emissives
        ba.bind()
        GLES20.glUseProgram(bloomExtractShader.program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sc.texId)
        GLES20.glUniform1i(bloomExtractShader.uSceneTex, 0)
        GLES20.glUniform1f(bloomExtractShader.uThreshold, threshold)
        drawFullscreenQuad(bloomExtractShader.aPos)

        // Separable dual-scale Gaussian blur
        runBlurPass(ba.texId, bb, 1.35f / ba.width, 0f)
        runBlurPass(bb.texId, ba, 0f, 1.35f / ba.height)
        runBlurPass(ba.texId, bb, 2.2f / ba.width, 0f)
        runBlurPass(bb.texId, ba, 0f, 2.2f / ba.height)
    }

    fun runVolumetrics(sunU: Float, sunV: Float, sr: Float, sg: Float, sb: Float, intensity: Float) {
        val dt = depthTarget ?: return
        val vt = volumetricTarget ?: return
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)
        vt.bind()
        GLES20.glUseProgram(volumetricShader.program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, dt.texId)
        GLES20.glUniform1i(volumetricShader.uDepthTex, 0)
        GLES20.glUniform2f(volumetricShader.uSunScreenPos, sunU, sunV)
        GLES20.glUniform3f(volumetricShader.uSunColor, sr, sg, sb)
        GLES20.glUniform1f(volumetricShader.uIntensity, intensity)
        drawFullscreenQuad(volumetricShader.aPos)
    }

    fun compositeToScreen(
        viewportW: Int, viewportH: Int,
        bloomStrength: Float,
        ssaoStrength: Float,
        volStrength: Float,
        dofStrength: Float,
        exposure: Float,
        contrast: Float,
        saturation: Float,
        shadowTintR: Float, shadowTintG: Float, shadowTintB: Float,
        hiTintR: Float, hiTintG: Float, hiTintB: Float
    ) {
        val sc = sceneTarget ?: return
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)

        GLES20.glUseProgram(compositeShader.program)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sc.texId)
        GLES20.glUniform1i(compositeShader.uSceneTex, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomA?.texId ?: sc.texId)
        GLES20.glUniform1i(compositeShader.uBloomTex, 1)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ssaoTarget?.texId ?: sc.texId)
        GLES20.glUniform1i(compositeShader.uSsaoTex, 2)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, depthTarget?.texId ?: sc.texId)
        GLES20.glUniform1i(compositeShader.uDepthTex, 3)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE4)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, volumetricTarget?.texId ?: sc.texId)
        GLES20.glUniform1i(compositeShader.uVolTex, 4)

        GLES20.glUniform1f(compositeShader.uBloomStrength, bloomStrength)
        GLES20.glUniform1f(compositeShader.uSsaoStrength, ssaoStrength)
        GLES20.glUniform1f(compositeShader.uVolStrength, volStrength)
        GLES20.glUniform1f(compositeShader.uDofStrength, dofStrength)
        GLES20.glUniform1f(compositeShader.uExposure, exposure)
        GLES20.glUniform1f(compositeShader.uContrast, contrast)
        GLES20.glUniform1f(compositeShader.uSaturation, saturation)
        GLES20.glUniform3f(compositeShader.uShadowTint, shadowTintR, shadowTintG, shadowTintB)
        GLES20.glUniform3f(compositeShader.uHighlightTint, hiTintR, hiTintG, hiTintB)

        drawFullscreenQuad(compositeShader.aPos)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun runBlurPass(srcTexId: Int, dst: GlRenderTarget, dx: Float, dy: Float) {
        dst.bind()
        GLES20.glUseProgram(blurShader.program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, srcTexId)
        GLES20.glUniform1i(blurShader.uTex, 0)
        GLES20.glUniform2f(blurShader.uDirection, dx, dy)
        drawFullscreenQuad(blurShader.aPos)
    }

    private fun drawFullscreenQuad(aPos: Int) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        quadBuf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 8, quadBuf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(aPos)
    }

    private fun releasePostTargets() {
        sceneTarget?.release(); sceneTarget = null
        depthTarget?.release(); depthTarget = null
        ssaoTarget?.release(); ssaoTarget = null
        ssaoBlurTarget?.release(); ssaoBlurTarget = null
        bloomA?.release(); bloomA = null
        bloomB?.release(); bloomB = null
        volumetricTarget?.release(); volumetricTarget = null
    }

    fun release() {
        shadowTarget?.release(); shadowTarget = null
        releasePostTargets()
        currentShadowSize = 0
        postEnabled = false
    }
}
