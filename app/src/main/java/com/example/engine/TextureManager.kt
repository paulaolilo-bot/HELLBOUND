package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.opengl.GLES30
import android.opengl.GLUtils
import com.example.R
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Manages high-resolution photorealistic OpenGL ES 3.0 textures (mipmapped trilinear filtering)
 * loaded at native resolution without Android DPI upscaling, plus procedural high-res
 * human skin and ripstop combat fabric textures.
 */
class TextureManager {

    private val textureIds = IntArray(TEXTURE_COUNT)
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val appCtx = context.applicationContext

        textureIds[TEX_NONE] = createSolidWhiteTexture()
        textureIds[TEX_ASPHALT] = loadDrawableTexture(appCtx, R.drawable.img_tex_asphalt_4k_1796405551716, repeatY = true)
        textureIds[TEX_CONCRETE_RUIN] = loadDrawableTexture(appCtx, R.drawable.img_tex_concrete_ruin_4k_1796405546954, repeatY = true)
        textureIds[TEX_TACTICAL_GEAR] = loadDrawableTexture(appCtx, R.drawable.img_tex_tactical_metal_4k_1796405549534, repeatY = true)
        textureIds[TEX_ORGANIC_FLESH] = loadDrawableTexture(appCtx, R.drawable.img_tex_organic_chitin_4k_1796405548057, repeatY = true)
        textureIds[TEX_SKYBOX] = loadDrawableTexture(appCtx, R.drawable.img_tex_sky_city_4k_1796405550187, repeatY = false)
        textureIds[TEX_HUMAN_SKIN] = createHumanSkinTexture()
        textureIds[TEX_FABRIC_CAMO] = createCombatFabricTexture()

        initialized = true
    }

    fun bind(slot: Int) {
        if (!initialized) return
        val safeSlot = slot.coerceIn(0, TEXTURE_COUNT - 1)
        val id = textureIds[safeSlot]
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (id != 0) id else textureIds[TEX_NONE])
    }

    fun release() {
        if (!initialized) return
        GLES30.glDeleteTextures(textureIds.size, textureIds, 0)
        for (i in textureIds.indices) textureIds[i] = 0
        initialized = false
    }

    private fun loadDrawableTexture(context: Context, resId: Int, repeatY: Boolean): Int {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, resId, opts)
        }.getOrNull() ?: return createSolidWhiteTexture()

        val id = uploadBitmapToGl(bitmap, repeatY = repeatY)
        bitmap.recycle()
        return id
    }

    private fun createSolidWhiteTexture(): Int {
        val bmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        val id = uploadBitmapToGl(bmp, repeatY = true)
        bmp.recycle()
        return id
    }

    /**
     * Generates a crisp 256x256 realistic human skin & subtle dermal texture with pores,
     * warm sub-dermal tonal shift, and subtle jawline/stubble micro-contrast.
     */
    private fun createHumanSkinTexture(): Int {
        val size = 256
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val n1 = sin(u * 62.83f + cos(v * 50.26f)) * 0.5f + 0.5f
                val n2 = sin((u * 131f + v * 97f)) * cos((u * 83f - v * 119f)) * 0.5f + 0.5f
                val pore = (n1 * 0.6f + n2 * 0.4f) - 0.5f

                // Warm natural complexion variation (slightly rosier cheeks/nose, cooler stubble jaw)
                val r = (224f + pore * 16f + sin(v * 6.28f) * 6f).toInt().coerceIn(170, 248)
                val g = (176f + pore * 14f - cos(u * 6.28f) * 4f).toInt().coerceIn(128, 212)
                val b = (146f + pore * 12f).toInt().coerceIn(102, 185)
                pixels[y * size + x] = Color.argb(255, r, g, b)
            }
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val id = uploadBitmapToGl(bmp, repeatY = true)
        bmp.recycle()
        return id
    }

    /**
     * Generates a crisp 256x256 ripstop military combat uniform (BDU cloth) texture
     * with authentic cross-hatch nylon weave, subtle multi-tone tactical camo patches, and fold creases.
     */
    private fun createCombatFabricTexture(): Int {
        val size = 256
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val warpGrid = if (y % 8 == 0) -14 else 0
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val weftGrid = if (x % 8 == 0) -14 else 0
                val microWeave = if (((x + y) and 1) == 0) 6 else -6

                // Organic urban/tactical camo macro blobs (seamless periodic trig)
                val c1 = sin(u * 6.283f * 2f + cos(v * 6.283f * 2f) * 1.4f)
                val c2 = cos(v * 6.283f * 3f - sin(u * 6.283f * 2f) * 1.2f)
                val camo = c1 * 0.55f + c2 * 0.45f

                // Subtle diagonal fabric tension creases
                val crease = sin((u * 3f + v * 5f) * 6.283f) * 7f

                val baseR: Float
                val baseG: Float
                val baseB: Float
                when {
                    camo > 0.32f -> {
                        // Olive-khaki tactical patch
                        baseR = 138f; baseG = 142f; baseB = 122f
                    }
                    camo < -0.28f -> {
                        // Deep charcoal-slate shadow patch
                        baseR = 76f; baseG = 82f; baseB = 86f
                    }
                    else -> {
                        // Mid urban slate-olive field cloth
                        baseR = 108f; baseG = 114f; baseB = 104f
                    }
                }
                val delta = warpGrid + weftGrid + microWeave + crease.toInt()
                val r = (baseR + delta).toInt().coerceIn(36, 210)
                val g = (baseG + delta).toInt().coerceIn(38, 212)
                val b = (baseB + delta).toInt().coerceIn(38, 206)
                pixels[y * size + x] = Color.argb(255, r, g, b)
            }
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val id = uploadBitmapToGl(bmp, repeatY = true)
        bmp.recycle()
        return id
    }

    private fun uploadBitmapToGl(bitmap: Bitmap, repeatY: Boolean): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val texId = ids[0]
        if (texId == 0) return 0

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(
            GLES30.GL_TEXTURE_2D,
            GLES30.GL_TEXTURE_WRAP_T,
            if (repeatY) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        )
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        return texId
    }

    companion object {
        const val TEX_NONE = 0
        const val TEX_ASPHALT = 1
        const val TEX_CONCRETE_RUIN = 2
        const val TEX_TACTICAL_GEAR = 3
        const val TEX_ORGANIC_FLESH = 4
        const val TEX_SKYBOX = 5
        const val TEX_HUMAN_SKIN = 6
        const val TEX_FABRIC_CAMO = 7
        const val TEXTURE_COUNT = 8
    }
}
