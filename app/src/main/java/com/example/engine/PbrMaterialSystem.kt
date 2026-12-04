package com.example.engine

import com.example.data.ChapterBiomePalette
import com.example.data.WeatherType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/**
 * Physically Based Rendering (PBR) material descriptor used by both world geometry
 * and articulated character parts (metallic armor plates, optical visors, organic chitin).
 */
data class PbrMaterial(
    val metallic: Float,
    val roughness: Float,
    val aoStrength: Float = 0.85f,
    val subsurface: Float = 0.0f,
    val clearcoat: Float = 0.0f,
    val patternMode: Int = 0
)

/**
 * Real-time dynamic point light slot uploaded to the OpenGL ES 3.0 PBR fragment shader.
 */
data class PbrDynamicLight(
    var x: Float = 0f,
    var y: Float = 2f,
    var z: Float = 0f,
    var r: Float = 0f,
    var g: Float = 0f,
    var b: Float = 0f,
    var intensity: Float = 0f
) {
    fun set(px: Float, py: Float, pz: Float, cr: Float, cg: Float, cb: Float, strength: Float) {
        x = px; y = py; z = pz
        r = cr * strength
        g = cg * strength
        b = cb * strength
        intensity = strength
    }

    fun clear() {
        x = 0f; y = 10f; z = 0f
        r = 0f; g = 0f; b = 0f
        intensity = 0f
    }
}

/**
 * Biome-specific Image-Based Lighting (IBL) & directional light rig driving dynamic
 * reflections across metallic power armor and subsurface scattering on organic enemies.
 */
data class EnvironmentLightProfile(
    val id: String,
    val labelPt: String,
    val keyDir: FloatArray,
    val keyColor: FloatArray,
    val fillDir: FloatArray,
    val fillColor: FloatArray,
    val envSkyColor: FloatArray,
    val envHorizonColor: FloatArray,
    val envGroundColor: FloatArray,
    val clearSkyColor: FloatArray,
    val fogColor: FloatArray,
    val fogDensity: Float,
    val wetness: Float,
    val exposure: Float,
    val rimStrength: Float
)

object PbrMaterialSystem {

    // Curated physically grounded surface presets
    val HEAVY_COG_ARMOR = PbrMaterial(
        metallic = 0.86f,
        roughness = 0.28f,
        aoStrength = 0.92f,
        subsurface = 0.0f,
        clearcoat = 0.24f,
        patternMode = 4
    )

    val DARK_GUNMETAL = PbrMaterial(
        metallic = 0.82f,
        roughness = 0.34f,
        aoStrength = 0.95f,
        subsurface = 0.0f,
        clearcoat = 0.14f,
        patternMode = 4
    )

    val BALLISTIC_UNDERSUIT = PbrMaterial(
        metallic = 0.08f,
        roughness = 0.76f,
        aoStrength = 0.90f,
        subsurface = 0.0f,
        clearcoat = 0.04f,
        patternMode = 0
    )

    val OPTICAL_VISOR = PbrMaterial(
        metallic = 0.94f,
        roughness = 0.08f,
        aoStrength = 0.65f,
        subsurface = 0.0f,
        clearcoat = 1.0f,
        patternMode = 6
    )

    val ABYSSAL_CHITIN = PbrMaterial(
        metallic = 0.26f,
        roughness = 0.34f,
        aoStrength = 0.92f,
        subsurface = 0.42f,
        clearcoat = 0.68f,
        patternMode = 5
    )

    val ORGANIC_BIO_SAC = PbrMaterial(
        metallic = 0.10f,
        roughness = 0.20f,
        aoStrength = 0.70f,
        subsurface = 0.88f,
        clearcoat = 0.90f,
        patternMode = 6
    )

    val PSIONIC_CARAPACE = PbrMaterial(
        metallic = 0.52f,
        roughness = 0.22f,
        aoStrength = 0.86f,
        subsurface = 0.65f,
        clearcoat = 0.94f,
        patternMode = 5
    )

    /**
     * Derives a rich dynamic PBR environment lighting rig from the active chapter biome,
     * including live weather modulation (orbital lightning bursts & volcanic ember pulses).
     */
    fun resolveBiomeLighting(biome: ChapterBiomePalette, elapsedSec: Float): EnvironmentLightProfile {
        val accent = biome.accentGlowRgb
        val sky = biome.skyRgb
        val fog = biome.fogRgb
        val floor = biome.floorRgb

        // Dynamic atmospheric pulse (volcanic heat flicker vs orbital storm lightning)
        val stormFlash = if (biome.weather == WeatherType.STORM_RAIN) {
            val cycle = sin(elapsedSec * 0.95f) * sin(elapsedSec * 4.7f) * sin(elapsedSec * 11.3f)
            if (cycle > 0.78f) ((cycle - 0.78f) / 0.22f).coerceIn(0f, 1f) else 0f
        } else 0f

        val emberPulse = if (biome.weather == WeatherType.ASH_EMBERS) {
            0.86f + 0.14f * sin(elapsedSec * 3.8f) + 0.06f * sin(elapsedSec * 9.2f)
        } else 1.0f

        return when (biome.weather) {
            WeatherType.ASH_EMBERS -> {
                // Volcanic Rift / Omega Forge: fiery magma uplight + smoky amber sky
                EnvironmentLightProfile(
                    id = "volcanic",
                    labelPt = "FENDA VULCÂNICA",
                    keyDir = floatArrayOf(0.42f, 0.76f, 0.48f),
                    keyColor = floatArrayOf(1.65f * emberPulse, 1.08f * emberPulse, 0.72f),
                    fillDir = floatArrayOf(-0.68f, -0.25f, -0.52f),
                    fillColor = floatArrayOf(1.15f * emberPulse, 0.36f * emberPulse, 0.12f),
                    envSkyColor = floatArrayOf(0.46f, 0.24f, 0.20f),
                    envHorizonColor = floatArrayOf(0.85f * emberPulse, 0.38f * emberPulse, 0.18f),
                    envGroundColor = floatArrayOf(0.54f * emberPulse, 0.18f, 0.08f),
                    clearSkyColor = sky,
                    fogColor = fog,
                    fogDensity = biome.fogDensity,
                    wetness = biome.wetness,
                    exposure = 1.18f,
                    rimStrength = 0.72f
                )
            }
            WeatherType.STORM_RAIN -> {
                // Citadel Atlas Orbital Storm: cold steel moonlight + periodic lightning flashes + psionic violet bounce
                val flashBoost = stormFlash * 2.1f
                EnvironmentLightProfile(
                    id = "storm",
                    labelPt = "TEMPESTADE ATLAS",
                    keyDir = floatArrayOf(0.50f, 0.82f, 0.28f),
                    keyColor = floatArrayOf(1.12f + flashBoost, 1.28f + flashBoost * 1.08f, 1.62f + flashBoost * 1.2f),
                    fillDir = floatArrayOf(-0.58f, 0.32f, -0.62f),
                    fillColor = floatArrayOf(0.42f + accent[0] * 0.35f, 0.32f + accent[1] * 0.35f, 0.85f + accent[2] * 0.35f),
                    envSkyColor = floatArrayOf(0.24f + stormFlash * 0.65f, 0.36f + stormFlash * 0.75f, 0.58f + stormFlash * 0.90f),
                    envHorizonColor = floatArrayOf(0.28f + stormFlash * 0.45f, 0.36f + stormFlash * 0.52f, 0.54f + stormFlash * 0.65f),
                    envGroundColor = floatArrayOf(0.14f, 0.17f, 0.24f),
                    clearSkyColor = floatArrayOf(
                        (sky[0] + stormFlash * 0.18f).coerceAtMost(1f),
                        (sky[1] + stormFlash * 0.22f).coerceAtMost(1f),
                        (sky[2] + stormFlash * 0.30f).coerceAtMost(1f)
                    ),
                    fogColor = floatArrayOf(
                        (fog[0] + stormFlash * 0.16f).coerceAtMost(1f),
                        (fog[1] + stormFlash * 0.20f).coerceAtMost(1f),
                        (fog[2] + stormFlash * 0.26f).coerceAtMost(1f)
                    ),
                    fogDensity = biome.fogDensity,
                    wetness = max(biome.wetness, 0.72f),
                    exposure = 1.15f,
                    rimStrength = 0.78f
                )
            }
            WeatherType.SPORES -> {
                // Subterranean Tunnels / Contaminated Lab: moody cyan/emerald bioluminescent bounce
                val bioPulse = 0.90f + 0.10f * sin(elapsedSec * 2.2f)
                EnvironmentLightProfile(
                    id = "subterranean",
                    labelPt = "BIOLUMINESCENTE",
                    keyDir = floatArrayOf(0.38f, 0.86f, 0.32f),
                    keyColor = floatArrayOf(0.95f, 1.32f, 1.24f),
                    fillDir = floatArrayOf(-0.62f, 0.28f, -0.58f),
                    fillColor = floatArrayOf(accent[0] * 0.75f * bioPulse, accent[1] * 0.85f * bioPulse, accent[2] * 0.85f * bioPulse),
                    envSkyColor = floatArrayOf(0.16f + accent[0] * 0.18f, 0.34f + accent[1] * 0.24f, 0.36f + accent[2] * 0.24f),
                    envHorizonColor = floatArrayOf(0.18f + accent[0] * 0.28f, 0.38f + accent[1] * 0.30f, 0.38f + accent[2] * 0.32f),
                    envGroundColor = floatArrayOf(0.09f + floor[0] * 0.3f, 0.18f + accent[1] * 0.14f, 0.16f + accent[2] * 0.14f),
                    clearSkyColor = sky,
                    fogColor = fog,
                    fogDensity = biome.fogDensity,
                    wetness = biome.wetness,
                    exposure = 1.22f,
                    rimStrength = 0.76f
                )
            }
            WeatherType.RAIN -> {
                // Ruined City / Military Sector: overcast tungsten + cool wet steel reflections
                EnvironmentLightProfile(
                    id = "urban_rain",
                    labelPt = "CHUVA URBANA",
                    keyDir = floatArrayOf(0.48f, 0.80f, 0.36f),
                    keyColor = floatArrayOf(1.48f, 1.42f, 1.34f),
                    fillDir = floatArrayOf(-0.64f, 0.34f, -0.54f),
                    fillColor = floatArrayOf(0.36f + accent[0] * 0.24f, 0.44f + accent[1] * 0.18f, 0.62f),
                    envSkyColor = floatArrayOf(0.34f, 0.42f, 0.54f),
                    envHorizonColor = floatArrayOf(0.42f + accent[0] * 0.16f, 0.44f + accent[1] * 0.12f, 0.50f),
                    envGroundColor = floatArrayOf(0.18f, 0.20f, 0.24f),
                    clearSkyColor = sky,
                    fogColor = fog,
                    fogDensity = biome.fogDensity,
                    wetness = biome.wetness,
                    exposure = 1.14f,
                    rimStrength = 0.66f
                )
            }
        }
    }

    /**
     * Studio and biome presets for the live 360-degree PBR inspection showcase in Customization.
     */
    val showcaseLightingPresets: List<EnvironmentLightProfile> = listOf(
        EnvironmentLightProfile(
            id = "hangar",
            labelPt = "HANGAR TÁTICO",
            keyDir = floatArrayOf(0.54f, 0.72f, 0.44f),
            keyColor = floatArrayOf(1.62f, 1.56f, 1.48f),
            fillDir = floatArrayOf(-0.68f, 0.28f, -0.52f),
            fillColor = floatArrayOf(0.34f, 0.54f, 0.82f),
            envSkyColor = floatArrayOf(0.34f, 0.44f, 0.60f),
            envHorizonColor = floatArrayOf(0.46f, 0.42f, 0.40f),
            envGroundColor = floatArrayOf(0.14f, 0.16f, 0.20f),
            clearSkyColor = floatArrayOf(0.055f, 0.075f, 0.11f),
            fogColor = floatArrayOf(0.06f, 0.085f, 0.13f),
            fogDensity = 0.012f,
            wetness = 0.35f,
            exposure = 1.16f,
            rimStrength = 0.74f
        ),
        EnvironmentLightProfile(
            id = "volcanic_showcase",
            labelPt = "FORJA VULCÂNICA",
            keyDir = floatArrayOf(0.42f, 0.68f, 0.58f),
            keyColor = floatArrayOf(1.85f, 1.10f, 0.64f),
            fillDir = floatArrayOf(-0.60f, -0.22f, -0.55f),
            fillColor = floatArrayOf(1.20f, 0.34f, 0.10f),
            envSkyColor = floatArrayOf(0.42f, 0.20f, 0.16f),
            envHorizonColor = floatArrayOf(0.92f, 0.40f, 0.16f),
            envGroundColor = floatArrayOf(0.55f, 0.18f, 0.08f),
            clearSkyColor = floatArrayOf(0.11f, 0.05f, 0.04f),
            fogColor = floatArrayOf(0.15f, 0.06f, 0.045f),
            fogDensity = 0.014f,
            wetness = 0.22f,
            exposure = 1.15f,
            rimStrength = 0.80f
        ),
        EnvironmentLightProfile(
            id = "storm_showcase",
            labelPt = "CHUVA CIDADELA",
            keyDir = floatArrayOf(0.46f, 0.84f, 0.30f),
            keyColor = floatArrayOf(1.30f, 1.48f, 1.82f),
            fillDir = floatArrayOf(-0.62f, 0.35f, -0.58f),
            fillColor = floatArrayOf(0.62f, 0.30f, 0.96f),
            envSkyColor = floatArrayOf(0.28f, 0.42f, 0.68f),
            envHorizonColor = floatArrayOf(0.36f, 0.46f, 0.64f),
            envGroundColor = floatArrayOf(0.14f, 0.18f, 0.28f),
            clearSkyColor = floatArrayOf(0.045f, 0.07f, 0.125f),
            fogColor = floatArrayOf(0.06f, 0.095f, 0.16f),
            fogDensity = 0.015f,
            wetness = 0.82f,
            exposure = 1.18f,
            rimStrength = 0.86f
        ),
        EnvironmentLightProfile(
            id = "abyssal_showcase",
            labelPt = "NÚCLEO ABISSAL",
            keyDir = floatArrayOf(0.35f, 0.82f, 0.45f),
            keyColor = floatArrayOf(0.92f, 1.52f, 1.32f),
            fillDir = floatArrayOf(-0.65f, 0.25f, -0.55f),
            fillColor = floatArrayOf(0.24f, 0.92f, 0.56f),
            envSkyColor = floatArrayOf(0.14f, 0.38f, 0.34f),
            envHorizonColor = floatArrayOf(0.20f, 0.54f, 0.44f),
            envGroundColor = floatArrayOf(0.08f, 0.22f, 0.18f),
            clearSkyColor = floatArrayOf(0.035f, 0.09f, 0.075f),
            fogColor = floatArrayOf(0.05f, 0.12f, 0.095f),
            fogDensity = 0.016f,
            wetness = 0.55f,
            exposure = 1.20f,
            rimStrength = 0.82f
        )
    )

    fun distanceSquared(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx
        val dz = az - bz
        return dx * dx + dz * dz
    }

    fun clampChannel(v: Float): Float = abs(v).coerceIn(0f, 4f)
}
