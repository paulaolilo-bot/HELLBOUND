package com.example

import com.example.data.GameCatalog
import com.example.engine.PbrDynamicLight
import com.example.engine.PbrMaterialSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PbrMaterialSystemTest {

    @Test
    fun allChapterBiomesResolveValidPbrLightingProfiles() {
        for (chapter in GameCatalog.chapters) {
            val profile = PbrMaterialSystem.resolveBiomeLighting(chapter.biome, elapsedSec = 4.2f)
            assertTrue("Key light color should be positive", profile.keyColor.all { it > 0f })
            assertTrue("Env sky color should be non-negative", profile.envSkyColor.all { it >= 0f })
            assertTrue("Env horizon color should be non-negative", profile.envHorizonColor.all { it >= 0f })
            assertTrue("Env ground color should be non-negative", profile.envGroundColor.all { it >= 0f })
            assertTrue("Exposure must be positive", profile.exposure > 0.5f)
            assertTrue("Wetness must be in [0, 1]", profile.wetness in 0f..1f)
            assertTrue("Rim strength must be positive", profile.rimStrength > 0f)
        }
    }

    @Test
    fun pbrMaterialPresetsDistinguishMetallicArmorAndOrganicChitin() {
        val armor = PbrMaterialSystem.HEAVY_COG_ARMOR
        val undersuit = PbrMaterialSystem.BALLISTIC_UNDERSUIT
        val chitin = PbrMaterialSystem.ABYSSAL_CHITIN
        val bioSac = PbrMaterialSystem.ORGANIC_BIO_SAC

        assertTrue("COG armor should be strongly metallic", armor.metallic >= 0.8f)
        assertTrue("COG armor should have low roughness for crisp specular", armor.roughness <= 0.35f)
        assertEquals("Metallic armor should not use organic subsurface", 0f, armor.subsurface, 0.001f)

        assertTrue("Undersuit should be matte dielectric", undersuit.metallic <= 0.15f && undersuit.roughness >= 0.7f)
        assertTrue("Abyssal chitin should combine subsurface scattering and glossy clearcoat", chitin.subsurface >= 0.35f && chitin.clearcoat >= 0.6f)
        assertTrue("Bio-sac should have strong subsurface translucency", bioSac.subsurface >= 0.8f)
    }

    @Test
    fun showcasePresetsAndDynamicLightSlotsAreWellFormed() {
        assertTrue("Expected at least 4 showcase lighting environments", PbrMaterialSystem.showcaseLightingPresets.size >= 4)
        val light = PbrDynamicLight()
        light.set(2f, 3f, -1f, 1.0f, 0.5f, 0.2f, 1.5f)
        assertEquals(1.5f, light.r, 0.001f)
        assertEquals(0.75f, light.g, 0.001f)
        assertEquals(0.30f, light.b, 0.001f)
        light.clear()
        assertEquals(0f, light.intensity, 0.001f)
        assertEquals(0f, light.r, 0.001f)
    }
}
