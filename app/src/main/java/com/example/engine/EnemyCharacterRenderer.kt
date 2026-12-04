package com.example.engine

import com.example.data.EnemyClass
import kotlin.math.abs
import kotlin.math.sin

/**
 * High-detail Smooth Organic 3D Creature & Alpha Boss Renderer.
 *
 * Uses high-subdivision anatomical & organic meshes textured with photorealistic
 * 4K alien flesh/muscle/chitin textures (`TEX_ORGANIC_FLESH`) and weathered
 * scavenged metal (`TEX_TACTICAL_GEAR`), with real subsurface scattering and wet clearcoat.
 * Zero blocky cubes or robot silhouettes.
 */
class EnemyCharacterRenderer(
    private val shader: ShaderProgram,
    private val meshes: MeshLibrary,
    private val textures: TextureManager? = null
) {
    private val xf = MatrixTransformStack()

    fun drawEnemy(vpMatrix: FloatArray, e: EnemyEntity, drawShadow: Boolean) {
        val flash = if (e.hitFlashTimer > 0f) 0.52f else 0f
        if (drawShadow) {
            val sr = e.radius * 2.1f
            xf.resetIdentity()
            xf.translate(e.x, 0.022f, e.z)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, sr, 0.015f, sr, 0.015f, 0.02f, 0.025f, 0.52f, 0f, 0, 0f, 0.94f, textures = textures)
        }

        // Subtle golden tactical ring above low-HP staggered enemies ready for melee execution
        if (!e.isBoss && (e.hp <= e.maxHp * 0.40f || e.hp <= 45f)) {
            xf.resetIdentity()
            xf.translate(e.x, e.height + 0.36f + sin(e.animTime * 4f) * 0.05f, e.z)
            xf.rotateY(e.animTime * 110f)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.28f, 0.05f, 0.28f, 1.0f, 0.74f, 0.14f, 0.88f, 0.95f, 6, 0.85f, 0.12f, textures = textures)
        }

        xf.resetIdentity()
        xf.translate(e.x, e.y, e.z)
        xf.rotateY(-e.yawDeg)

        when (e.archetype) {
            EnemyClass.SKITTERER -> drawSkitterer(vpMatrix, e, flash)
            EnemyClass.SPITTER -> drawSpitter(vpMatrix, e, flash)
            EnemyClass.JUGGERNAUT -> drawJuggernaut(vpMatrix, e, flash)
            EnemyClass.STALKER -> drawStalker(vpMatrix, e, flash)
            EnemyClass.ARTIFICER -> drawArtificer(vpMatrix, e, flash)
            EnemyClass.COLOSSUS_BOSS -> drawColossusBoss(vpMatrix, e, flash)
            EnemyClass.LEVIATHAN_BOSS -> drawLeviathanBoss(vpMatrix, e, flash)
        }
    }

    private fun drawOrganic(
        vpMatrix: FloatArray,
        mesh: GlMesh,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f,
        uvScale: Float = 2.0f,
        subsurface: Float = 0.50f,
        clearcoat: Float = 0.66f
    ) {
        xf.drawPart(
            shader, vpMatrix, mesh, sx, sy, sz,
            r, g, b, a, emissive,
            patternMode = 5, metallic = 0.14f, roughness = 0.34f, aoStrength = 0.92f,
            subsurface = subsurface, clearcoat = clearcoat,
            textures = textures, texSlot = TextureManager.TEX_ORGANIC_FLESH,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = uvScale, uvScaleY = uvScale, texBlend = 0.88f
        )
    }

    private fun drawScrapArmor(
        vpMatrix: FloatArray,
        mesh: GlMesh,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
        uvScale: Float = 1.8f
    ) {
        xf.drawPart(
            shader, vpMatrix, mesh, sx, sy, sz,
            r, g, b, 1f, emissive,
            patternMode = 4, metallic = 0.68f, roughness = 0.42f, aoStrength = 0.94f,
            clearcoat = 0.22f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = uvScale, uvScaleY = uvScale, texBlend = 0.85f
        )
    }

    private fun drawSkitterer(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val scuttle = sin(e.animTime * 2.4f)
        val bob = abs(scuttle) * 0.08f

        xf.push()
        xf.translate(0f, 0.44f + bob, 0f)
        // Muscular crouched alien stalker hound body
        drawOrganic(vpMatrix, meshes.pauldron, 0.70f, 0.38f, 0.96f, 0.64f + flash, 0.34f, 0.32f, emissive = flash, uvScale = 2.2f)
        // Fleshy segmented abdomen
        xf.push(); xf.translate(0f, 0.04f, 0.46f); xf.rotateX(-16f)
        drawOrganic(vpMatrix, meshes.smoothSphere, 0.50f, 0.40f, 0.58f, 0.52f + flash, 0.26f, 0.28f, emissive = flash, uvScale = 1.8f)
        xf.pop()
        // Curved organic dorsal bone spines
        for (i in 0 until 3) {
            xf.push(); xf.translate(0f, 0.22f, -0.18f + i * 0.24f); xf.rotateX(-24f)
            drawOrganic(vpMatrix, meshes.hornSpike, 0.11f, 0.32f, 0.11f, 0.72f + flash, 0.42f, 0.34f, emissive = 0.08f)
            xf.pop()
        }
        // Snouted predator skull + glowing eyes + twin curved jaws
        xf.push(); xf.translate(0f, 0.05f, -0.50f)
        drawOrganic(vpMatrix, meshes.helmetDome, 0.42f, 0.34f, 0.46f, 0.68f + flash, 0.34f, 0.32f, emissive = flash)
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.08f, 0.04f, -0.20f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.065f, 0.048f, 0.048f, 1.0f, 0.42f, 0.10f, 1f, 1.0f, 6, 0.2f, 0.1f, textures = textures)
            xf.pop()
            xf.push(); xf.translate(side * 0.14f, -0.06f, -0.22f); xf.rotateX(-82f); xf.rotateZ(side * 20f)
            drawOrganic(vpMatrix, meshes.hornSpike, 0.085f, 0.34f, 0.085f, 0.82f, 0.68f, 0.52f, emissive = 0.12f)
            xf.pop()
        }
        xf.pop()

        // 4 Articulated sinewy legs with curved claws
        for (side in listOf(-1f, 1f)) {
            for (pair in listOf(-1f, 1f)) {
                val swing = scuttle * 26f * side * pair
                xf.push()
                xf.translate(side * 0.30f, -0.02f, pair * 0.24f)
                xf.rotateY(swing)
                xf.rotateZ(side * -42f)
                drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.12f, 0.44f, 0.12f, 0.48f + flash, 0.26f, 0.26f, emissive = flash)
                xf.translate(0f, -0.22f, 0f)
                xf.rotateZ(side * 64f)
                xf.translate(0f, -0.18f, 0f)
                drawOrganic(vpMatrix, meshes.hornSpike, 0.10f, 0.42f, 0.10f, 0.62f + flash, 0.32f, 0.28f)
                xf.pop()
            }
        }
        xf.pop()
    }

    private fun drawSpitter(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val stride = sin(e.animTime) * 24f
        val bob = abs(sin(e.animTime)) * 0.08f

        xf.push()
        xf.translate(0f, 0.86f + bob, 0f)
        // Muscular humanoid-mutant legs
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.17f, -0.06f, 0f); xf.rotateX(stride * side)
            xf.translate(0f, -0.21f, 0f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.21f, 0.44f, 0.23f, 0.56f + flash, 0.46f, 0.48f, emissive = flash)
            xf.translate(0f, -0.21f, 0f); xf.rotateX(-18f)
            xf.translate(0f, -0.19f, 0f)
            drawScrapArmor(vpMatrix, meshes.anatomicalLimb, 0.18f, 0.40f, 0.19f, 0.42f + flash, 0.34f, 0.32f, emissive = flash)
            xf.pop()
        }

        // Hunched muscular Locust-style mutated shock-trooper torso
        xf.push(); xf.translate(0f, 0.32f, -0.04f); xf.rotateX(-14f)
        drawOrganic(vpMatrix, meshes.taperedChest, 0.62f, 0.62f, 0.46f, 0.58f + flash, 0.44f, 0.44f, emissive = flash, uvScale = 2.4f)
        // Translucent glowing bio-plasma sac on spine
        xf.push(); xf.translate(0f, 0.08f, 0.24f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.28f, 0.34f, 0.22f, 0.96f, 0.34f, 0.14f, 1f, 0.80f, 5, 0.10f, 0.18f, 0.72f, subsurface = 0.94f, clearcoat = 0.95f, textures = textures, texSlot = TextureManager.TEX_ORGANIC_FLESH, texMode = ShaderProgram.TEX_MODE_MESH_UV)
        xf.pop()
        // Curved scarred shoulder carapace + bone spikes
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.35f, 0.19f, 0f); xf.rotateZ(side * -22f)
            drawScrapArmor(vpMatrix, meshes.pauldron, 0.27f, 0.25f, 0.30f, 0.48f + flash, 0.34f, 0.30f, emissive = flash)
            xf.translate(0f, 0.17f, 0f)
            drawOrganic(vpMatrix, meshes.hornSpike, 0.095f, 0.25f, 0.095f, 0.76f + flash, 0.58f, 0.46f)
            xf.pop()
        }
        // Sculpted predator mutant skull + glowing ember eyes
        xf.push(); xf.translate(0f, 0.43f, -0.06f); xf.rotateX(14f)
        drawOrganic(vpMatrix, meshes.helmetDome, 0.36f, 0.35f, 0.42f, 0.62f + flash, 0.44f, 0.42f, emissive = flash)
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.07f, 0.03f, -0.19f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.06f, 0.042f, 0.042f, 1.0f, 0.28f, 0.10f, 1f, 1.0f, 6, 0.1f, 0.1f, textures = textures)
            xf.pop()
        }
        xf.pop()
        // Muscular arms + organic bio-rifle
        xf.push(); xf.translate(0.31f, 0.05f, -0.16f); xf.rotateX(52f)
        drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.16f, 0.36f, 0.16f, 0.56f + flash, 0.42f, 0.40f, emissive = flash)
        xf.pop()
        xf.push(); xf.translate(0.30f, 0.04f, -0.36f)
        drawScrapArmor(vpMatrix, meshes.capsule, 0.12f, 0.15f, 0.72f, 0.32f, 0.28f, 0.28f, emissive = 0.06f)
        xf.translate(0f, 0.02f, -0.36f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.12f, 0.12f, 0.12f, 1.0f, 0.34f, 0.12f, 1f, 0.95f, 6, 0.2f, 0.1f, textures = textures)
        xf.pop()
        xf.pop()
        xf.pop()
    }

    private fun drawJuggernaut(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val stomp = sin(e.animTime * 0.95f)
        val bob = abs(stomp) * 0.10f

        xf.push()
        xf.translate(0f, 1.06f + bob, 0f)
        // Massive muscular armored war-beast legs
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.33f, -0.08f, 0f); xf.rotateX(stomp * 18f * side)
            xf.translate(0f, -0.24f, 0f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.38f, 0.52f, 0.42f, 0.54f + flash, 0.34f, 0.32f, emissive = flash)
            xf.translate(0f, -0.36f, 0f)
            drawScrapArmor(vpMatrix, meshes.anatomicalLimb, 0.36f, 0.48f, 0.40f, 0.44f + flash, 0.30f, 0.28f, emissive = flash)
            xf.push(); xf.translate(0f, 0.18f, -0.20f)
            drawScrapArmor(vpMatrix, meshes.pauldron, 0.26f, 0.24f, 0.16f, 0.56f + flash, 0.32f, 0.24f)
            xf.pop()
            xf.pop()
        }

        // Hulking scarred organic-armored brute torso
        xf.push(); xf.translate(0f, 0.42f, 0f); xf.rotateX(-10f)
        drawOrganic(vpMatrix, meshes.taperedChest, 1.24f, 1.08f, 0.92f, 0.56f + flash, 0.34f, 0.32f, emissive = flash, uvScale = 2.6f)
        // Molten glowing wound/core cavity in sternum
        xf.push(); xf.translate(0f, 0.08f, -0.45f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.38f, 0.34f, 0.16f, 1.0f, 0.36f, 0.10f, 1f, 0.92f, 5, 0.1f, 0.16f, 0.72f, subsurface = 0.95f, clearcoat = 0.92f, textures = textures, texSlot = TextureManager.TEX_ORGANIC_FLESH, texMode = ShaderProgram.TEX_MODE_MESH_UV)
        xf.pop()

        // Massive curved spiked siege shoulders & crushing muscular arms
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.70f, 0.35f, 0f)
            xf.rotateZ(side * -22f)
            drawScrapArmor(vpMatrix, meshes.pauldron, 0.56f, 0.50f, 0.62f, 0.52f + flash, 0.32f, 0.26f, emissive = flash)
            xf.push(); xf.translate(side * 0.14f, 0.30f, 0f)
            drawOrganic(vpMatrix, meshes.hornSpike, 0.18f, 0.46f, 0.18f, 0.78f + flash, 0.58f, 0.44f)
            xf.pop()
            xf.rotateZ(side * 22f)
            xf.rotateX(if (side > 0f) 42f else 18f - stomp * 16f)
            xf.translate(0f, -0.42f, 0f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.34f, 0.72f, 0.36f, 0.54f + flash, 0.34f, 0.32f, emissive = flash)
            if (side > 0f) {
                xf.translate(0f, -0.34f, -0.32f); xf.rotateX(90f)
                drawScrapArmor(vpMatrix, meshes.cylinder, 0.22f, 0.80f, 0.22f, 0.26f, 0.26f, 0.28f)
            }
            xf.pop()
        }

        // Horned organic war-beast head
        xf.push(); xf.translate(0f, 0.66f, -0.10f)
        drawOrganic(vpMatrix, meshes.helmetDome, 0.54f, 0.52f, 0.58f, 0.58f + flash, 0.36f, 0.32f, emissive = flash)
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.11f, 0.05f, -0.26f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.09f, 0.06f, 0.06f, 1.0f, 0.44f, 0.10f, 1f, 1.0f, 6, 0.1f, 0.1f, textures = textures)
            xf.pop()
            xf.push(); xf.translate(side * 0.24f, 0.20f, 0.04f); xf.rotateZ(side * -32f)
            drawOrganic(vpMatrix, meshes.hornSpike, 0.12f, 0.38f, 0.12f, 0.76f, 0.60f, 0.46f)
            xf.pop()
        }
        xf.pop()

        xf.pop()
        xf.pop()
    }

    private fun drawStalker(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val sprint = sin(e.animTime * 2.2f)
        val bob = abs(sprint) * 0.11f

        xf.push()
        xf.translate(0f, 0.92f + bob, 0f)
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.15f, -0.06f, 0f); xf.rotateX(sprint * 34f * side)
            xf.translate(0f, -0.22f, 0f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.15f, 0.44f, 0.16f, 0.34f + flash, 0.26f, 0.44f, a = 0.92f, emissive = flash)
            xf.translate(0f, -0.22f, 0f); xf.rotateX(-28f)
            xf.translate(0f, -0.20f, 0f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.12f, 0.44f, 0.13f, 0.38f + flash, 0.28f, 0.50f, a = 0.92f, emissive = flash)
            xf.pop()
        }
        xf.push(); xf.translate(0f, 0.34f, -0.08f); xf.rotateX(-24f)
        drawOrganic(vpMatrix, meshes.taperedChest, 0.46f, 0.64f, 0.35f, 0.34f + flash, 0.26f, 0.46f, a = 0.92f, emissive = flash)
        xf.push(); xf.translate(0f, 0.43f, -0.08f); xf.rotateX(22f)
        drawOrganic(vpMatrix, meshes.helmetDome, 0.33f, 0.33f, 0.44f, 0.38f + flash, 0.28f, 0.52f, a = 0.94f, emissive = flash)
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.07f, 0.03f, -0.19f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.06f, 0.04f, 0.04f, 0.80f, 0.26f, 1.0f, 1f, 1.0f, 6, 0.2f, 0.1f, textures = textures)
            xf.pop()
            xf.push(); xf.translate(side * 0.11f, 0.16f, 0.12f); xf.rotateX(-58f)
            drawOrganic(vpMatrix, meshes.hornSpike, 0.075f, 0.34f, 0.075f, 0.62f, 0.32f, 0.88f, emissive = 0.25f)
            xf.pop()
        }
        xf.pop()

        // Organic bone-scythe forearm blades
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.29f, 0.16f, -0.06f)
            xf.rotateX(48f + sprint * 22f * side)
            xf.translate(0f, -0.24f, 0f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.13f, 0.46f, 0.13f, 0.36f + flash, 0.26f, 0.48f, emissive = flash)
            xf.translate(0f, -0.34f, -0.16f); xf.rotateX(-78f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.08f, 0.72f, 0.16f, 0.78f, 0.24f, 1.0f, 0.95f, 0.92f, 6, 0.5f, 0.12f, textures = textures)
            xf.pop()
        }
        xf.pop()
        xf.pop()
    }

    private fun drawArtificer(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val walk = sin(e.animTime) * 18f
        val bob = abs(sin(e.animTime)) * 0.07f

        xf.push()
        xf.translate(0f, 0.88f + bob, 0f)
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.21f, -0.08f, 0f); xf.rotateX(walk * side)
            xf.translate(0f, -0.36f, 0f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.25f, 0.74f, 0.26f, 0.42f + flash, 0.52f, 0.38f, emissive = flash)
            xf.pop()
        }
        xf.push(); xf.translate(0f, 0.34f, 0f); xf.rotateX(-12f)
        drawOrganic(vpMatrix, meshes.taperedChest, 0.78f, 0.72f, 0.60f, 0.44f + flash, 0.56f, 0.40f, emissive = flash, uvScale = 2.4f)
        // Translucent glowing bio-acid sacs on back
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.21f, 0.20f, 0.35f); xf.rotateX(12f)
            xf.drawPart(shader, vpMatrix, meshes.capsule, 0.30f, 0.64f, 0.30f, 0.30f, 0.96f, 0.24f, 0.94f, 0.85f, 5, 0.12f, 0.12f, 0.75f, subsurface = 0.90f, clearcoat = 1.0f, textures = textures, texSlot = TextureManager.TEX_ORGANIC_FLESH, texMode = ShaderProgram.TEX_MODE_MESH_UV)
            xf.pop()
        }
        xf.push(); xf.translate(0f, 0.48f, -0.08f); xf.rotateX(12f)
        drawOrganic(vpMatrix, meshes.helmetDome, 0.40f, 0.38f, 0.44f, 0.46f + flash, 0.58f, 0.40f, emissive = flash)
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.08f, 0.04f, -0.20f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.075f, 0.055f, 0.055f, 0.34f, 1.0f, 0.26f, 1f, 1.0f, 6, 0.1f, 0.1f, textures = textures)
            xf.pop()
        }
        xf.pop()
        // Bio-acid mortar arm
        xf.push(); xf.translate(0.42f, 0.06f, -0.34f); xf.rotateX(75f)
        drawScrapArmor(vpMatrix, meshes.cylinder, 0.22f, 0.74f, 0.22f, 0.32f, 0.40f, 0.30f)
        xf.translate(0f, -0.38f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.19f, 0.19f, 0.19f, 0.34f, 1.0f, 0.24f, 1f, 1.0f, 6, 0.2f, 0.1f, textures = textures)
        xf.pop()
        xf.pop()
        xf.pop()
    }

    private fun drawColossusBoss(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val pulse = 0.84f + 0.20f * sin(e.animTime * 2.5f)
        val stomp = sin(e.animTime * 1.1f)
        val bob = abs(stomp) * 0.16f
        val coreRgb = if (e.bossPhase == 3) floatArrayOf(0.22f, 0.96f, 1.0f) else floatArrayOf(1.0f, 0.28f, 0.10f)

        // Towering Organic Titan Legs with Curved Bone Knee Spurs
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.92f, 1.95f + bob * 0.4f, 0f)
            xf.rotateX(stomp * 14f * side)
            xf.push(); xf.translate(0f, -0.52f, 0f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.86f, 1.08f, 0.92f, 0.56f + flash, 0.32f, 0.30f, emissive = flash, uvScale = 3.0f)
            xf.pop()
            xf.push(); xf.translate(0f, -1.04f, -0.46f); xf.rotateX(-70f)
            drawOrganic(vpMatrix, meshes.hornSpike, 0.42f, 0.74f, 0.42f, 0.78f + flash, 0.56f, 0.44f, emissive = 0.12f)
            xf.pop()
            xf.push(); xf.translate(0f, -1.48f, 0.04f)
            drawScrapArmor(vpMatrix, meshes.anatomicalLimb, 0.88f, 0.98f, 1.02f, 0.46f + flash, 0.30f, 0.28f, emissive = flash, uvScale = 2.5f)
            xf.pop()
            xf.pop()
        }

        // Colossal Sculpted Titan Ribcage Torso
        xf.push(); xf.translate(0f, 3.05f + bob, 0f)
        drawOrganic(vpMatrix, meshes.taperedChest, 2.55f, 2.18f, 1.88f, 0.58f + flash, 0.32f, 0.32f, emissive = flash, uvScale = 3.4f)

        // Exposed Glowing Volcanic Heart Core framed by curved rib plates
        val ribOpen = if (e.bossCoreExposed || e.bossPhase >= 2) 0.26f else 0.08f
        xf.push(); xf.translate(0f, 0.10f, -0.94f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 1.02f * pulse, 1.02f * pulse, 0.72f, coreRgb[0], coreRgb[1], coreRgb[2], 1f, 1.0f, 6, 0.2f, 0.10f, 0.75f, subsurface = 0.95f, clearcoat = 1.0f, textures = textures)
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * (0.58f + ribOpen), 0f, -0.06f); xf.rotateY(side * -22f)
            drawScrapArmor(vpMatrix, meshes.pauldron, 0.44f, 1.12f, 0.30f, 0.52f + flash, 0.30f, 0.26f)
            xf.pop()
        }
        xf.pop()

        // Dorsal Magma Bone Spines
        for (i in -1..1) {
            xf.push(); xf.translate(i * 0.56f, 0.88f, 0.65f); xf.rotateX(-32f)
            drawOrganic(vpMatrix, meshes.hornSpike, 0.36f, 1.18f, 0.36f, coreRgb[0] * 0.88f, coreRgb[1] * 0.65f, coreRgb[2] * 0.5f, emissive = 0.65f, subsurface = 0.88f)
            xf.pop()
        }

        // Giant Muscular Arms & Horned Carapace Shoulders
        val armSwing = sin(e.animTime * 1.4f) * 24f
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 1.54f, 0.62f, 0f)
            xf.rotateZ(side * -18f)
            drawScrapArmor(vpMatrix, meshes.pauldron, 1.12f, 1.02f, 1.22f, 0.52f + flash, 0.30f, 0.26f, emissive = 0.08f)
            xf.push(); xf.translate(side * 0.28f, 0.62f, 0f)
            drawOrganic(vpMatrix, meshes.hornSpike, 0.34f, 0.98f, 0.34f, 0.80f + flash, 0.58f, 0.44f, emissive = 0.14f)
            xf.pop()
            xf.rotateZ(side * 18f)
            xf.rotateX(armSwing * side + 18f)
            xf.translate(0f, -0.72f, 0f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.70f, 1.28f, 0.74f, 0.56f + flash, 0.32f, 0.32f, emissive = flash, uvScale = 2.6f)
            xf.translate(0f, -0.82f, -0.18f); xf.rotateX(22f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.82f, 1.02f, 0.88f, 0.62f + flash, 0.34f, 0.30f, emissive = 0.10f)
            xf.pop()
        }

        // Horned Organic Titan Skull
        xf.push(); xf.translate(0f, 1.42f, -0.22f)
        drawOrganic(vpMatrix, meshes.helmetDome, 1.18f, 1.08f, 1.28f, 0.60f + flash, 0.32f, 0.30f, emissive = flash)
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.26f, 0.10f, -0.56f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.22f, 0.14f, 0.14f, coreRgb[0], coreRgb[1], coreRgb[2], 1f, 1.0f, 6, 0.2f, 0.1f, textures = textures)
            xf.pop()
            xf.push(); xf.translate(side * 0.52f, 0.38f, -0.04f); xf.rotateZ(side * -34f)
            drawOrganic(vpMatrix, meshes.hornSpike, 0.28f, 0.96f, 0.28f, 0.82f + flash, 0.62f, 0.48f, emissive = 0.16f)
            xf.pop()
        }
        xf.pop()
        xf.pop()
    }

    private fun drawLeviathanBoss(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val hover = 0.52f + sin(e.animTime * 1.4f) * 0.30f
        val wingFlap = sin(e.animTime * 1.9f) * 22f
        val tailSway = sin(e.animTime * 2.2f) * 14f
        val psiRgb = if (e.bossPhase == 3) floatArrayOf(1.0f, 0.22f, 0.74f) else floatArrayOf(0.68f, 0.24f, 1.0f)

        xf.push()
        xf.translate(0f, hover, 0f)

        // Smooth Serpentine Bio-Psionic Tail
        xf.push(); xf.translate(0f, 1.75f, 0.10f)
        for (seg in 0 until 4) {
            xf.rotateZ(tailSway * 0.35f)
            xf.rotateX(6f)
            val w = (0.76f - seg * 0.14f).coerceAtLeast(0.24f)
            xf.translate(0f, -0.44f, 0.08f)
            drawOrganic(vpMatrix, meshes.smoothSphere, w, 0.56f, w, 0.42f + flash, 0.30f, 0.58f, emissive = 0.08f + flash)
        }
        xf.translate(0f, -0.42f, 0f); xf.rotateX(180f)
        xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.30f, 0.74f, 0.30f, psiRgb[0], psiRgb[1], psiRgb[2], 0.95f, 0.9f, 6, 0.4f, 0.1f, textures = textures)
        xf.pop()

        // Organic Royal Thorax + Glowing Psionic Heart
        xf.push(); xf.translate(0f, 2.75f, 0f)
        drawOrganic(vpMatrix, meshes.taperedChest, 1.85f, 1.85f, 1.36f, 0.44f + flash, 0.32f, 0.62f, emissive = 0.10f + flash, uvScale = 3.0f)
        xf.push(); xf.translate(0f, 0.10f, -0.72f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.90f, 0.90f, 0.72f, psiRgb[0], psiRgb[1], psiRgb[2], 1f, 1.0f, 6, 0.2f, 0.08f, subsurface = 0.95f, clearcoat = 1.0f, textures = textures)
        xf.pop()

        // 4 Sweeping Organic Membrane Energy Wings + Clawed Arms
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.95f, 0.56f, 0.38f)
            xf.rotateY(side * -22f)
            xf.rotateZ(side * (-26f - wingFlap))
            xf.translate(side * 1.45f, 0.12f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.pauldron, 2.75f, 0.20f, 0.92f, psiRgb[0], psiRgb[1], psiRgb[2], 0.82f, 0.88f, 5, 0.25f, 0.12f, 0.78f, subsurface = 0.88f, clearcoat = 1.0f, textures = textures, texSlot = TextureManager.TEX_ORGANIC_FLESH, texMode = ShaderProgram.TEX_MODE_MESH_UV)
            xf.translate(side * 1.40f, 0f, 0f); xf.rotateZ(side * -90f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.40f, 1.15f, 0.22f, 0.28f, 0.95f, 1.0f, 0.92f, 1.0f, 6, 0.5f, 0.08f, textures = textures)
            xf.pop()

            xf.push(); xf.translate(side * 0.85f, -0.04f, 0.42f)
            xf.rotateY(side * -28f)
            xf.rotateZ(side * (16f - wingFlap * 0.75f))
            xf.translate(side * 1.15f, -0.10f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.pauldron, 2.15f, 0.18f, 0.66f, psiRgb[0] * 0.88f, psiRgb[1] * 0.88f, psiRgb[2], 0.78f, 0.84f, 5, 0.25f, 0.12f, 0.78f, subsurface = 0.84f, clearcoat = 1.0f, textures = textures, texSlot = TextureManager.TEX_ORGANIC_FLESH, texMode = ShaderProgram.TEX_MODE_MESH_UV)
            xf.pop()

            xf.push(); xf.translate(side * 0.96f, 0.18f, -0.22f)
            xf.rotateX(44f + sin(e.animTime * 2.1f) * 16f * side)
            xf.translate(0f, -0.52f, 0f)
            drawOrganic(vpMatrix, meshes.anatomicalLimb, 0.34f, 0.96f, 0.34f, 0.44f + flash, 0.32f, 0.62f, emissive = 0.10f)
            xf.translate(0f, -0.62f, -0.16f); xf.rotateX(-65f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.22f, 0.88f, 0.22f, 0.32f, 0.96f, 1.0f, 0.95f, 1.0f, 6, 0.5f, 0.08f, textures = textures)
            xf.pop()
        }

        // Sculpted Matriarch Head + Floating Psionic Crown Weak-Point
        xf.push(); xf.translate(0f, 1.38f, -0.10f)
        drawOrganic(vpMatrix, meshes.helmetDome, 0.92f, 0.96f, 0.98f, 0.48f + flash, 0.34f, 0.68f, emissive = 0.18f)
        xf.push(); xf.translate(0f, 0.62f, 0f); xf.rotateY(e.animTime * 65f)
        xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.82f, 0.22f, 0.82f, 0.24f, 0.96f, 1.0f, 0.94f, 1.0f, 6, 0.5f, 0.08f, textures = textures)
        xf.translate(0f, 0.34f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.32f, 0.78f, 0.32f, psiRgb[0], psiRgb[1], psiRgb[2], 1f, 1.0f, 6, 0.5f, 0.08f, textures = textures)
        xf.pop()
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.20f, 0.08f, -0.46f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.18f, 0.11f, 0.10f, 0.24f, 0.96f, 1.0f, 1f, 1.0f, 6, 0.2f, 0.08f, textures = textures)
            xf.pop()
        }
        xf.pop()
        xf.pop()
        xf.pop()
    }
}
