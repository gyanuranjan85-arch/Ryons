package com.example.game.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES20
import com.example.game.world.StreetBuilder.SIGN_LABELS
import android.opengl.GLUtils
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Synced Physically Based Rendering (PBR) texture bundle for a surface material.
 *  - albedoId: base color RGB (alpha < 1 encodes night-lit interior window panes)
 *  - normalId: tangent-space normal map derived via Sobel gradient of the heightfield
 *  - ormId:    packed R = Ambient Occlusion, G = Roughness, B = Metallic
 */
data class PbrTextureSet(
    val albedoId: Int,
    val normalId: Int,
    val ormId: Int,
    val defaultRoughness: Float = 0.72f,
    val defaultMetallic: Float = 0.0f,
    val normalStrength: Float = 1.0f,
    val rainPorosity: Float = 0.0f,
    val clearcoat: Float = 0.0f
)

/**
 * Fast, non-blocking procedural PBR material library.
 *
 * `init {}` allocates lightweight GL texture handles (< 2 ms) seeded with clean base colors
 * so Frame #1 renders immediately without stalling Android's SurfaceSyncGroup (1000 ms limit).
 * Calling `stepStreamingUpload()` once per frame upgrades one complete multi-channel PBR set
 * (Albedo + Sobel Normal Map + packed ORM AO/Roughness/Metallic + Mipmaps) in-place into the
 * existing texture handles — zero handle swaps, zero world rebuilds, zero startup stutter.
 */
class ProceduralTextures(private val texScale: Int = 1) {
    // Legacy single-ID handles kept for compatibility
    val white: Int
    val asphalt: Int
    val sidewalk: Int
    val plazaStone: Int
    val grass: Int
    val rock: Int
    val soil: Int
    val glassTower: Int
    val modernCommercial: Int
    val apartmentBrick: Int
    val houseStucco: Int
    val warehouseMetal: Int
    val marbleFloor: Int
    val woodFloor: Int
    val softShadow: Int
    val softGlow: Int
    /** Signboard atlas, see StreetBuilder.SIGN_LABELS. */
    val signs: Int
    val bark: Int
    /** 2x2 alpha atlas: broadleaf, pine, palm frond, grass tuft. */
    val foliage: Int

    // Full PBR texture bundles
    val flatNormal: Int
    val neutralOrm: Int
    val pbrWhite: PbrTextureSet
    val pbrAsphalt: PbrTextureSet
    val pbrSidewalk: PbrTextureSet
    val pbrPlazaStone: PbrTextureSet
    val pbrGrass: PbrTextureSet
    val pbrRock: PbrTextureSet
    val pbrSoil: PbrTextureSet
    val pbrGlassTower: PbrTextureSet
    val pbrModernCommercial: PbrTextureSet
    val pbrApartmentBrick: PbrTextureSet
    val pbrHouseStucco: PbrTextureSet
    val pbrWarehouseMetal: PbrTextureSet
    val pbrMarbleFloor: PbrTextureSet
    val pbrWoodFloor: PbrTextureSet

    private val allIds = mutableListOf<Int>()
    private val byAlbedoId = HashMap<Int, PbrTextureSet>(20)
    private var streamIndex = 0
    val isFullyLoaded: Boolean get() = streamIndex >= 13

    init {
        flatNormal = uploadSolid(Color.rgb(128, 128, 255), repeat = true)
        neutralOrm = uploadSolid(Color.rgb(255, 192, 0), repeat = true)
        white = uploadSolid(Color.WHITE, repeat = true)
        pbrWhite = register(PbrTextureSet(white, flatNormal, neutralOrm, defaultRoughness = 0.65f, defaultMetallic = 0.05f, normalStrength = 0f))

        // Reserve handles instantly with representative solid base colors so frame #1 looks clean immediately!
        pbrAsphalt = register(reservePbr(Color.rgb(78, 80, 84), 0.95f, 0.0f, 0.16f, 0.92f, 0.0f))
        asphalt = pbrAsphalt.albedoId

        pbrSidewalk = register(reservePbr(Color.rgb(168, 166, 161), 0.78f, 0.0f, 0.90f, 0.72f, 0.0f))
        sidewalk = pbrSidewalk.albedoId

        pbrPlazaStone = register(reservePbr(Color.rgb(194, 183, 165), 0.68f, 0.0f, 1.0f, 0.65f, 0.0f))
        plazaStone = pbrPlazaStone.albedoId

        pbrGrass = register(reservePbr(Color.rgb(72, 114, 54), 0.92f, 0.0f, 0.85f, 0.35f, 0.0f))
        grass = pbrGrass.albedoId

        pbrRock = register(reservePbr(Color.rgb(112, 116, 122), 0.88f, 0.0f, 1.15f, 0.55f, 0.0f))
        rock = pbrRock.albedoId

        pbrSoil = register(reservePbr(Color.rgb(194, 174, 138), 0.90f, 0.0f, 0.90f, 0.62f, 0.0f))
        soil = pbrSoil.albedoId

        pbrGlassTower = register(reservePbr(Color.rgb(76, 108, 138), 0.10f, 0.45f, 0.95f, 0.18f, 0.85f))
        glassTower = pbrGlassTower.albedoId

        pbrModernCommercial = register(reservePbr(Color.rgb(186, 182, 174), 0.68f, 0.08f, 1.0f, 0.45f, 0.0f))
        modernCommercial = pbrModernCommercial.albedoId

        pbrApartmentBrick = register(reservePbr(Color.rgb(162, 102, 82), 0.84f, 0.0f, 1.05f, 0.55f, 0.0f))
        apartmentBrick = pbrApartmentBrick.albedoId

        pbrHouseStucco = register(reservePbr(Color.rgb(214, 206, 190), 0.82f, 0.0f, 0.85f, 0.42f, 0.0f))
        houseStucco = pbrHouseStucco.albedoId

        pbrWarehouseMetal = register(reservePbr(Color.rgb(138, 146, 154), 0.42f, 0.72f, 1.1f, 0.22f, 0.0f))
        warehouseMetal = pbrWarehouseMetal.albedoId

        pbrMarbleFloor = register(reservePbr(Color.rgb(220, 216, 208), 0.18f, 0.0f, 0.70f, 0.15f, 0.65f))
        marbleFloor = pbrMarbleFloor.albedoId

        pbrWoodFloor = register(reservePbr(Color.rgb(122, 82, 52), 0.64f, 0.0f, 0.90f, 0.40f, 0.0f))
        woodFloor = pbrWoodFloor.albedoId

        softShadow = uploadBitmap(createSoftRadial(0xFF000000.toInt(), 0.72f), repeat = false)
        softGlow = uploadBitmap(createSoftRadial(0xFFFFFFFF.toInt(), 1.0f), repeat = false)
        bark = uploadBitmap(buildBark(), repeat = true)
        register(PbrTextureSet(bark, flatNormal, neutralOrm, defaultRoughness = 0.92f, normalStrength = 0f))
        foliage = uploadBitmap(buildFoliageAtlas(), repeat = false)
        signs = uploadBitmap(buildSignAtlas(), repeat = false)
        register(PbrTextureSet(signs, flatNormal, neutralOrm, defaultRoughness = 0.6f, normalStrength = 0f))
    }

    /** Upgrades one full PBR texture set (Albedo + Sobel Normal + ORM) per call in-place. */
    private fun buildSignAtlas(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 1024, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val text = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val backs = intArrayOf(0xFF1F5C3A.toInt(), 0xFF8E3F25.toInt(), 0xFF4A3024.toInt(), 0xFF7E2029.toInt(), 0xFF1F3A6B.toInt(), 0xFF262A31.toInt())
        SIGN_LABELS.forEachIndexed { i, label ->
            val x = (i % 2) * 256f
            val y = (i / 2) * 64f
            fill.color = when (i) { 16 -> 0xFFB8312C.toInt(); in 17..21 -> 0xFF2D5FA8.toInt(); else -> backs[i % backs.size] }
            canvas.drawRect(x, y, x + 256f, y + 64f, fill)
            fill.color = 0xFFF3EBDA.toInt()
            canvas.drawRect(x + 8f, y + 54f, x + 248f, y + 57f, fill)
            text.color = 0xFFF8F3E6.toInt()
            text.textSize = 40f
            val w = text.measureText(label)
            if (w > 232f) text.textSize = 40f * 232f / w
            canvas.drawText(label, x + 128f, y + 45f, text)
        }
        return bmp
    }

    fun stepStreamingUpload(): Boolean {
        if (streamIndex >= 13) return false
        val sz = 128
        when (streamIndex++) {
            0 -> uploadAsphaltPbr(pbrAsphalt, sz)
            1 -> uploadSidewalkPbr(pbrSidewalk, sz)
            2 -> uploadPlazaStonePbr(pbrPlazaStone, sz)
            3 -> uploadGrassPbr(pbrGrass, sz)
            4 -> uploadMountainRockPbr(pbrRock, sz)
            5 -> uploadSoilSandPbr(pbrSoil, sz)
            6 -> uploadGlassTowerPbr(pbrGlassTower, if (texScale >= 2) 192 else 128)
            7 -> uploadCommercialPbr(pbrModernCommercial, if (texScale >= 2) 192 else 128)
            8 -> uploadApartmentBrickPbr(pbrApartmentBrick, if (texScale >= 2) 192 else 128)
            9 -> uploadHouseStuccoPbr(pbrHouseStucco, sz)
            10 -> uploadWarehouseMetalPbr(pbrWarehouseMetal, sz)
            11 -> uploadMarblePbr(pbrMarbleFloor, sz)
            12 -> uploadWoodPbr(pbrWoodFloor, sz)
        }
        return true
    }

    fun pbrFor(albedoTexId: Int): PbrTextureSet = byAlbedoId[albedoTexId] ?: pbrWhite

    fun release() {
        if (allIds.isNotEmpty()) {
            GLES20.glDeleteTextures(allIds.size, allIds.toIntArray(), 0)
            allIds.clear()
        }
        byAlbedoId.clear()
    }

    private fun register(set: PbrTextureSet): PbrTextureSet {
        byAlbedoId[set.albedoId] = set
        return set
    }

    private fun reservePbr(
        baseColor: Int,
        defaultRoughness: Float,
        defaultMetallic: Float,
        normalStrength: Float,
        rainPorosity: Float,
        clearcoat: Float
    ): PbrTextureSet {
        val albedoId = uploadSolid(baseColor, repeat = true)
        val normalId = uploadSolid(Color.rgb(128, 128, 255), repeat = true)
        val ormId = uploadSolid(packOrm(1f, defaultRoughness, defaultMetallic), repeat = true)
        return PbrTextureSet(albedoId, normalId, ormId, defaultRoughness, defaultMetallic, normalStrength, rainPorosity, clearcoat)
    }

    private fun buildBark(): Bitmap {
        val w = 128; val h = 256
        val px = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val u = x.toFloat() / w; val v = y.toFloat() / h
            // long vertical ridges broken by short horizontal cracks
            val ridge = kotlin.math.abs(kotlin.math.sin(u * 37.699f + tileNoise(u, v, 8, 61) * 5f))
            val grain = tileNoise(u, v, 48, 67)
            val t = (ridge * 0.75f + grain * 0.25f)
            val c = (46f + t * 92f).toInt().coerceIn(34, 140)
            px[y * w + x] = Color.rgb(c, (c * 0.82f).toInt(), (c * 0.64f).toInt())
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun buildFoliageAtlas(): Bitmap {
        val b = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = java.util.Random(91)
        fun green(base: Int, spread: Int): Int {
            val k = rnd.nextInt(spread) - spread / 2
            return Color.rgb((((base shr 16) and 255) + k).coerceIn(0, 255), (((base shr 8) and 255) + k).coerceIn(0, 255), ((base and 255) + k / 2).coerceIn(0, 255))
        }
        fun leaf(x: Float, y: Float, len: Float, wid: Float, deg: Float, color: Int) {
            c.save(); c.rotate(deg, x, y)
            p.color = color; p.style = Paint.Style.FILL
            c.drawOval(x - len / 2, y - wid / 2, x + len / 2, y + wid / 2, p)
            p.color = 0x55000000; p.strokeWidth = 1f
            c.drawLine(x - len / 2, y, x + len / 2, y, p)
            c.restore()
        }
        // broadleaf cluster
        repeat(230) {
            val a = rnd.nextFloat() * 6.283f; val d = Math.sqrt(rnd.nextDouble()).toFloat() * 108f
            leaf(128f + kotlin.math.cos(a) * d, 128f + kotlin.math.sin(a) * d, 30f, 17f, rnd.nextFloat() * 360f, green(0x517A36, 56))
        }
        // pine branch: needles along a stem running from top to bottom
        p.color = 0xFF4A3524.toInt(); p.strokeWidth = 7f
        c.drawLine(384f, 6f, 384f, 240f, p)
        for (i in 0 until 46) {
            val y = 8f + i * 5f
            val len = 26f + 92f * (i / 46f) - if (i > 40) 40f else 0f
            for (s in intArrayOf(-1, 1)) {
                p.color = green(0x2F5A36, 40); p.strokeWidth = 5f
                c.drawLine(384f, y, 384f + s * len, y + 22f + rnd.nextInt(8), p)
            }
        }
        // palm frond: rib left to right with long leaflets
        p.color = 0xFF6E7A32.toInt(); p.strokeWidth = 6f
        c.drawLine(4f, 384f, 250f, 384f, p)
        for (i in 0 until 26) {
            val x = 8f + i * 9f
            val len = 108f * kotlin.math.sin((i + 3) / 32f * 3.1416f)
            for (s in intArrayOf(-1, 1)) leaf(x + len * 0.28f, 384f + s * len * 0.5f, len, 10f, s * 62f, green(0x548238, 44))
        }
        // grass tuft rooted at the bottom edge
        for (i in 0 until 70) {
            val x = 384f + rnd.nextInt(150) - 75
            p.color = green(0x5F8A3A, 52); p.strokeWidth = 4.5f
            c.drawLine(384f + (x - 384f) * 0.35f, 510f, x + rnd.nextInt(60) - 30, 300f + rnd.nextInt(130), p)
        }
        return b
    }

    private fun uploadSolid(argb: Int, repeat: Boolean): Int {
        val b = Bitmap.createBitmap(intArrayOf(argb, argb, argb, argb), 2, 2, Bitmap.Config.ARGB_8888)
        return uploadBitmap(b, repeat)
    }

    private fun uploadBitmap(bitmap: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        replaceTexture(id, bitmap, repeat)
        allIds.add(id)
        return id
    }

    private fun replaceRgba(texId: Int, pixels: IntArray, size: Int) {
        val b = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        replaceTexture(texId, b, repeat = true)
    }

    private fun replaceTexture(texId: Int, bitmap: Bitmap, repeat: Boolean) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
    }

    /** Replaces normal texture in-place with Sobel gradient normal map derived from heightfield [0..1]. */
    private fun uploadNormalFromHeight(normalTexId: Int, height: FloatArray, size: Int, strength: Float) {
        val out = IntArray(size * size)
        val last = size - 1
        val isPow2 = (size and last) == 0
        for (y in 0 until size) {
            val ym = if (isPow2) (y - 1) and last else (y - 1 + size) % size
            val yp = if (isPow2) (y + 1) and last else (y + 1) % size
            val rOff = y * size
            for (x in 0 until size) {
                val xm = if (isPow2) (x - 1) and last else (x - 1 + size) % size
                val xp = if (isPow2) (x + 1) and last else (x + 1) % size
                val tl = height[ym * size + xm]
                val t = height[ym * size + x]
                val tr = height[ym * size + xp]
                val l = height[rOff + xm]
                val r = height[rOff + xp]
                val bl = height[yp * size + xm]
                val b = height[yp * size + x]
                val br = height[yp * size + xp]
                val dx = (tr + 2f * r + br - tl - 2f * l - bl) * strength
                val dy = (bl + 2f * b + br - tl - 2f * t - tr) * strength
                var nx = -dx
                var ny = -dy
                var nz = 1f
                val inv = 1f / sqrt(nx * nx + ny * ny + nz * nz)
                nx *= inv; ny *= inv; nz *= inv
                out[rOff + x] = Color.rgb(
                    ((nx * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255),
                    ((ny * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255),
                    ((nz * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                )
            }
        }
        replaceRgba(normalTexId, out, size)
    }

    private fun tileHash(ix: Int, iy: Int, period: Int, seed: Int): Float {
        val x = ((ix % period) + period) % period
        val y = ((iy % period) + period) % period
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n shr 13)) * 1274126177
        return ((n xor (n shr 16)) and 0xFFFF) / 65535f
    }

    private fun tileNoise(u: Float, v: Float, period: Int, seed: Int): Float {
        val fx = u * period
        val fy = v * period
        val ix = floor(fx).toInt()
        val iy = floor(fy).toInt()
        val tx = fx - ix
        val ty = fy - iy
        val sx = tx * tx * (3f - 2f * tx)
        val sy = ty * ty * (3f - 2f * ty)
        val n00 = tileHash(ix, iy, period, seed)
        val n10 = tileHash(ix + 1, iy, period, seed)
        val n01 = tileHash(ix, iy + 1, period, seed)
        val n11 = tileHash(ix + 1, iy + 1, period, seed)
        return (n00 + (n10 - n00) * sx) + ((n01 + (n11 - n01) * sx) - (n00 + (n10 - n00) * sx)) * sy
    }

    private fun tileFbm2(u: Float, v: Float, baseFreq: Int, seed: Int): Float =
        tileNoise(u, v, baseFreq, seed) * 0.65f + tileNoise(u, v, baseFreq * 2, seed + 17) * 0.35f

    private fun packOrm(ao: Float, roughness: Float, metallic: Float): Int = Color.rgb(
        (ao.coerceIn(0f, 1f) * 255f).toInt(),
        (roughness.coerceIn(0.04f, 1f) * 255f).toInt(),
        (metallic.coerceIn(0f, 1f) * 255f).toInt()
    )

    private fun createSoftRadial(rgbColor: Int, maxAlpha: Float): Bitmap {
        val size = 64
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val r = Color.red(rgbColor); val g = Color.green(rgbColor); val bl = Color.blue(rgbColor)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.48f,
            intArrayOf(
                Color.argb((255 * maxAlpha).toInt(), r, g, bl),
                Color.argb((140 * maxAlpha).toInt(), r, g, bl),
                Color.argb(0, r, g, bl)
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        return b
    }

    private fun uploadAsphaltPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        // Fine neutral grain only: large crack and blotch shapes read as water ripples at road scale.
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val agg = tileNoise(u, v, 40, 11)
                val micro = tileNoise(u, v, 96, 29)
                h[rOff + x] = agg * 0.4f + micro * 0.6f
                val base = (92f + (agg - 0.5f) * 18f + (micro - 0.5f) * 30f).toInt().coerceIn(64, 122)
                albedo[rOff + x] = Color.rgb(base + 1, base, base - 2)
                orm[rOff + x] = packOrm(0.92f, 0.95f, 0f)
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 0.5f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadSidewalkPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        val cells = 4
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val cy = (v * cells).toInt(); val fv = v * cells - cy
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val cx = (u * cells).toInt(); val fu = u * cells - cx
                val seam = if (fu < 0.035f || fu > 0.965f || fv < 0.035f || fv > 0.965f) 1f else 0f
                val bevel = (minOf(fu, 1f - fu, fv, 1f - fv) / 0.09f).coerceIn(0f, 1f)
                val stain = tileFbm2(u, v, 8, 22)
                val slabVar = (tileHash(cx, cy, cells, 19) - 0.5f) * 18f
                val height = (bevel * 0.74f + stain * 0.20f - seam * 0.52f).coerceIn(0f, 1f)
                h[rOff + x] = height
                val tone = (168f + slabVar + (stain - 0.5f) * 28f - seam * 54f).coerceIn(82f, 220f).toInt()
                albedo[rOff + x] = Color.rgb(tone, (tone - 2).coerceAtLeast(0), (tone - 7).coerceAtLeast(0))
                orm[rOff + x] = packOrm(0.42f + bevel * 0.44f + stain * 0.14f - seam * 0.20f, 0.76f + seam * 0.14f, 0f)
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 2.2f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadPlazaStonePbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        val rows = 8; val cols = 4
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val row = (v * rows).toInt(); val fv = v * rows - row
            val off = if (row % 2 == 0) 0f else 0.5f
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val uu = u * cols + off
                val col = floor(uu).toInt(); val fu = uu - col
                val edge = minOf(fu, 1f - fu, fv, 1f - fv)
                val seam = if (edge < 0.055f) 1f else 0f
                val bevel = (edge / 0.12f).coerceIn(0f, 1f)
                val stone = tileFbm2(u, v, 10, 33)
                val tileVar = (tileHash(col, row, 16, 47) - 0.5f) * 26f
                val height = (bevel * 0.68f + stone * 0.24f - seam * 0.44f).coerceIn(0f, 1f)
                h[rOff + x] = height
                val r = (194f + tileVar + (stone - 0.5f) * 22f - seam * 56f).coerceIn(92f, 232f).toInt()
                val g = (183f + tileVar + (stone - 0.5f) * 20f - seam * 52f).coerceIn(86f, 224f).toInt()
                val b = (165f + tileVar + (stone - 0.5f) * 18f - seam * 46f).coerceIn(76f, 210f).toInt()
                albedo[rOff + x] = Color.rgb(r, g, b)
                orm[rOff + x] = packOrm(0.42f + bevel * 0.44f + stone * 0.14f, 0.64f + seam * 0.24f, 0f)
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 2.3f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadGrassPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val meadow = tileNoise(u, v, 6, 44)
                val clumps = tileFbm2(u, v, 24, 73) * 0.6f + tileNoise(u, v, 96, 51) * 0.4f
                val dry = ((meadow - 0.56f) * 2.2f).coerceIn(0f, 1f)
                val height = (clumps * 0.72f + meadow * 0.28f).coerceIn(0f, 1f)
                h[rOff + x] = height
                val r = (70f + clumps * 24f + dry * 26f).coerceIn(28f, 152f).toInt()
                val g = (100f + clumps * 30f + (1f - dry) * 8f).coerceIn(48f, 178f).toInt()
                val b = (54f + clumps * 16f + dry * 10f).coerceIn(20f, 102f).toInt()
                albedo[rOff + x] = Color.rgb(r, g, b)
                orm[rOff + x] = packOrm(0.50f + height * 0.50f, 0.88f + (1f - clumps) * 0.08f, 0f)
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 0.9f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadMountainRockPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val warp = tileNoise(u, v, 4, 101)
                val strata = sin((v + warp * 0.22f) * 2f * Math.PI.toFloat() * 6f) * 0.5f + 0.5f
                val crag = 1f - abs(tileFbm2(u + warp * 0.1f, v, 8, 131) - 0.5f) * 2f
                val height = (strata * 0.34f + crag * 0.66f).coerceIn(0f, 1f)
                h[rOff + x] = height
                val base = 88f + height * 68f + (warp - 0.5f) * 26f
                val moss = ((1f - crag) * 0.7f - 0.35f).coerceIn(0f, 0.42f)
                albedo[rOff + x] = Color.rgb(
                    (base * (1f - moss * 0.4f) + moss * 42f).coerceIn(40f, 190f).toInt(),
                    (base * (1f - moss * 0.15f) + moss * 68f).coerceIn(42f, 192f).toInt(),
                    ((base + 6f) * (1f - moss * 0.45f) + moss * 34f).coerceIn(44f, 198f).toInt()
                )
                orm[rOff + x] = packOrm(0.36f + crag * 0.50f + strata * 0.14f, 0.82f + (1f - crag) * 0.14f, 0f)
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 3.0f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadSoilSandPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val grit = tileFbm2(u, v, 16, 179)
                val ripple = sin((u * 5f + grit * 0.9f) * 2f * Math.PI.toFloat()) * 0.5f + 0.5f
                val height = (ripple * 0.38f + grit * 0.62f).coerceIn(0f, 1f)
                h[rOff + x] = height
                albedo[rOff + x] = Color.rgb(
                    (182f + grit * 42f - (1f - ripple) * 16f).coerceIn(120f, 238f).toInt(),
                    (162f + grit * 38f - (1f - ripple) * 14f).coerceIn(104f, 220f).toInt(),
                    (128f + grit * 30f - (1f - ripple) * 12f).coerceIn(78f, 185f).toInt()
                )
                orm[rOff + x] = packOrm(0.58f + height * 0.42f, 0.86f + (1f - grit) * 0.10f, 0f)
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 2.0f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadGlassTowerPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        val cols = 6; val rows = 6
        val rng = Random(55)
        val litGrid = BooleanArray(cols * rows) { rng.nextFloat() < 0.44f }
        val tintGrid = FloatArray(cols * rows) { rng.nextFloat() }
        val alphaGrid = IntArray(cols * rows) { 74 + rng.nextInt(54) }
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val ry = (v * rows).toInt().coerceIn(0, rows - 1); val fv = v * rows - ry
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val cx = (u * cols).toInt().coerceIn(0, cols - 1); val fu = u * cols - cx
                val isMullion = fu < 0.07f || fu > 0.93f || fv < 0.19f
                val idx = ry * cols + cx
                if (isMullion) {
                    val spandrel = fv < 0.19f
                    h[rOff + x] = if (spandrel) 0.90f else 0.78f
                    val base = if (spandrel) 38 else 52
                    albedo[rOff + x] = Color.argb(255, base, base + 10, base + 22)
                    orm[rOff + x] = packOrm(0.85f, if (spandrel) 0.42f else 0.30f, 0.82f)
                } else {
                    h[rOff + x] = 0.24f
                    val skyRef = tintGrid[idx]
                    val grad = (1f - fv) * 26f
                    val a = if (litGrid[idx]) alphaGrid[idx] else 255
                    albedo[rOff + x] = Color.argb(
                        a,
                        (74 + skyRef * 34 + grad).toInt().coerceIn(0, 255),
                        (104 + skyRef * 42 + grad).toInt().coerceIn(0, 255),
                        (132 + skyRef * 48 + grad).toInt().coerceIn(0, 255)
                    )
                    orm[rOff + x] = packOrm(0.82f, 0.07f + skyRef * 0.05f, 0.18f)
                }
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 2.4f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadCommercialPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        val cols = 4; val rows = 4
        val rng = Random(66)
        val litGrid = BooleanArray(cols * rows) { rng.nextFloat() < 0.42f }
        val alphaGrid = IntArray(cols * rows) { 82 + rng.nextInt(54) }
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val ry = (v * rows).toInt().coerceIn(0, rows - 1); val fv = v * rows - ry
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val cx = (u * cols).toInt().coerceIn(0, cols - 1); val fu = u * cols - cx
                val inFrame = fu in 0.14f..0.86f && fv in 0.22f..0.84f
                val inGlass = fu in 0.18f..0.82f && fv in 0.26f..0.80f &&
                    abs(fu - 0.5f) > 0.02f && abs(fv - 0.53f) > 0.02f
                when {
                    inGlass -> {
                        val idx = ry * cols + cx
                        h[rOff + x] = 0.12f
                        albedo[rOff + x] = Color.argb(if (litGrid[idx]) alphaGrid[idx] else 255, 54, 74, 96)
                        orm[rOff + x] = packOrm(0.72f, 0.09f, 0.22f)
                    }
                    inFrame -> {
                        h[rOff + x] = 0.52f
                        albedo[rOff + x] = Color.argb(255, 84, 88, 94)
                        orm[rOff + x] = packOrm(0.48f, 0.40f, 0.65f)
                    }
                    else -> {
                        val stone = tileNoise(u, v, 12, 66)
                        val band = if (fv < 0.10f) -26f else 0f
                        val base = (192f + (stone - 0.5f) * 28f + band).coerceIn(110f, 224f).toInt()
                        h[rOff + x] = (0.86f + stone * 0.12f - if (fv < 0.10f) 0.14f else 0f).coerceIn(0f, 1f)
                        albedo[rOff + x] = Color.argb(255, base, (base - 5).coerceAtLeast(0), (base - 14).coerceAtLeast(0))
                        orm[rOff + x] = packOrm(0.84f, 0.78f, 0f)
                    }
                }
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 2.4f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadApartmentBrickPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        val cols = 4; val rows = 4
        val rng = Random(77)
        val litGrid = BooleanArray(cols * rows) { rng.nextFloat() < 0.46f }
        val alphaGrid = IntArray(cols * rows) { 70 + rng.nextInt(58) }
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val ry = (v * rows).toInt().coerceIn(0, rows - 1); val fv = v * rows - ry
            val bRow = (v * 32f).toInt(); val bFv = v * 32f - bRow
            val bOff = if (bRow % 2 == 0) 0f else 0.5f
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val cx = (u * cols).toInt().coerceIn(0, cols - 1); val fu = u * cols - cx
                val inTrim = fu in 0.16f..0.84f && fv in 0.20f..0.82f
                val inGlass = fu in 0.20f..0.80f && fv in 0.24f..0.78f
                when {
                    inGlass -> {
                        val idx = ry * cols + cx
                        h[rOff + x] = 0.10f
                        albedo[rOff + x] = Color.argb(if (litGrid[idx]) alphaGrid[idx] else 255, 50, 62, 76)
                        orm[rOff + x] = packOrm(0.68f, 0.08f, 0.15f)
                    }
                    inTrim -> {
                        h[rOff + x] = 0.94f
                        albedo[rOff + x] = Color.argb(255, 222, 214, 204)
                        orm[rOff + x] = packOrm(0.72f, 0.72f, 0f)
                    }
                    fv < 0.08f -> {
                        h[rOff + x] = 0.96f
                        albedo[rOff + x] = Color.argb(255, 204, 196, 184)
                        orm[rOff + x] = packOrm(0.85f, 0.78f, 0f)
                    }
                    else -> {
                        val bu = u * 16f + bOff
                        val bCol = floor(bu).toInt(); val bFu = bu - bCol
                        val mortar = if (bFu < 0.08f || bFv < 0.14f) 1f else 0f
                        val brickVar = (tileHash(bCol, bRow, 32, 77) - 0.5f) * 26f
                        h[rOff + x] = if (mortar > 0.5f) 0.42f else 0.82f
                        if (mortar > 0.5f) {
                            albedo[rOff + x] = Color.argb(255, 134, 118, 108)
                            orm[rOff + x] = packOrm(0.46f, 0.94f, 0f)
                        } else {
                            albedo[rOff + x] = Color.argb(
                                255,
                                (166f + brickVar).toInt().coerceIn(0, 255),
                                (104f + brickVar * 0.7f).toInt().coerceIn(0, 255),
                                (84f + brickVar * 0.5f).toInt().coerceIn(0, 255)
                            )
                            orm[rOff + x] = packOrm(0.88f, 0.86f, 0f)
                        }
                    }
                }
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 2.5f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadHouseStuccoPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val w1 = u in 0.14f..0.40f && v in 0.20f..0.52f
                val w2 = u in 0.60f..0.86f && v in 0.20f..0.52f
                val f1 = u in 0.11f..0.43f && v in 0.17f..0.55f
                val f2 = u in 0.57f..0.89f && v in 0.17f..0.55f
                val inGlass = (w1 || w2) && abs(u - 0.27f) > 0.015f && abs(u - 0.73f) > 0.015f && abs(v - 0.36f) > 0.018f
                when {
                    inGlass -> {
                        h[rOff + x] = 0.15f
                        albedo[rOff + x] = Color.argb(85, 58, 72, 86)
                        orm[rOff + x] = packOrm(0.75f, 0.10f, 0.14f)
                    }
                    f1 || f2 -> {
                        h[rOff + x] = 0.96f
                        albedo[rOff + x] = Color.argb(255, 236, 232, 222)
                        orm[rOff + x] = packOrm(0.82f, 0.66f, 0f)
                    }
                    else -> {
                        val plaster = tileNoise(u, v, 16, 88)
                        val plinth = if (v > 0.82f) -52f else 0f
                        val base = (218f + (plaster - 0.5f) * 20f + plinth).coerceIn(110f, 238f).toInt()
                        h[rOff + x] = (0.76f + plaster * 0.18f).coerceIn(0f, 1f)
                        albedo[rOff + x] = Color.argb(255, base, (base - 8).coerceAtLeast(0), (base - 24).coerceAtLeast(0))
                        orm[rOff + x] = packOrm(if (v > 0.82f) 0.70f else 0.92f, 0.86f, 0f)
                    }
                }
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 1.9f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadWarehouseMetalPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val rib = sin(u * 2f * Math.PI.toFloat() * 16f) * 0.5f + 0.5f
                val grime = tileNoise(u, v, 8, 117)
                val band = v in 0.44f..0.48f
                val clerestory = v in 0.12f..0.24f
                h[rOff + x] = if (band) 0.92f else if (clerestory) 0.18f else rib * 0.84f
                when {
                    clerestory -> {
                        albedo[rOff + x] = Color.argb(120, 68, 90, 108)
                        orm[rOff + x] = packOrm(0.68f, 0.14f, 0.25f)
                    }
                    band -> {
                        albedo[rOff + x] = Color.rgb(82, 90, 98)
                        orm[rOff + x] = packOrm(0.62f, 0.48f, 0.72f)
                    }
                    else -> {
                        val b = (132f + rib * 28f - grime * 16f).toInt().coerceIn(70, 190)
                        albedo[rOff + x] = Color.rgb(b, b + 8, b + 16)
                        orm[rOff + x] = packOrm(0.68f + rib * 0.30f, 0.36f + grime * 0.20f, 0.78f - grime * 0.16f)
                    }
                }
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 3.0f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadMarblePbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val cy = (v * 4f).toInt(); val fv = v * 4f - cy
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val cx = (u * 4f).toInt(); val fu = u * 4f - cx
                val seam = if (fu < 0.025f || fu > 0.975f || fv < 0.025f || fv > 0.975f) 1f else 0f
                val warp = tileFbm2(u, v, 6, 99)
                val vein = abs(sin((u * 3f + v * 2f + warp * 2.2f) * Math.PI.toFloat()))
                val veinMask = (1f - (vein * 3.8f).coerceIn(0f, 1f))
                val alt = if ((cx + cy) % 2 == 0) 0f else -14f
                val tone = (224f + alt - veinMask * 44f - seam * 52f).coerceIn(90f, 240f).toInt()
                h[rOff + x] = (0.94f - seam * 0.50f).coerceIn(0f, 1f)
                albedo[rOff + x] = Color.rgb(tone, (tone - 4).coerceAtLeast(0), (tone - 12).coerceAtLeast(0))
                orm[rOff + x] = packOrm(1f - seam * 0.45f, 0.14f + veinMask * 0.10f + seam * 0.52f, 0f)
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 1.5f)
        replaceRgba(set.ormId, orm, size)
    }

    private fun uploadWoodPbr(set: PbrTextureSet, size: Int) {
        val albedo = IntArray(size * size)
        val orm = IntArray(size * size)
        val h = FloatArray(size * size)
        val planks = 8
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val row = (v * planks).toInt(); val fv = v * planks - row
            val rOff = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val seam = if (fv < 0.06f || fv > 0.94f) 1f else 0f
                val grain = sin((fv * 28f + tileNoise(u, v, 8, 123 + row) * 3.2f)) * 0.5f + 0.5f
                val plankVar = (tileHash(0, row, planks, 123) - 0.5f) * 24f
                h[rOff + x] = (0.78f + grain * 0.12f - seam * 0.58f).coerceIn(0f, 1f)
                albedo[rOff + x] = Color.rgb(
                    (124f + plankVar + grain * 18f - seam * 48f).coerceIn(40f, 190f).toInt(),
                    (84f + plankVar * 0.7f + grain * 12f - seam * 34f).coerceIn(28f, 145f).toInt(),
                    (54f + plankVar * 0.5f + grain * 8f - seam * 22f).coerceIn(18f, 108f).toInt()
                )
                orm[rOff + x] = packOrm(1f - seam * 0.45f, 0.58f + (1f - grain) * 0.16f + seam * 0.22f, 0f)
            }
        }
        replaceRgba(set.albedoId, albedo, size)
        uploadNormalFromHeight(set.normalId, h, size, 2.0f)
        replaceRgba(set.ormId, orm, size)
    }
}
