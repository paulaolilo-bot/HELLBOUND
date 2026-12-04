package com.example.engine

import com.example.data.EnemyClass
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-detail articulated 3D renderer for all 5 Abyssal Creature Classes
 * and both Alpha Bosses (Colosso do Abismo & Matriarca Leviata), using
 * sculpted chitin armor, claws, dorsal spikes, and pulsing bioluminescent cores.
 */
class EnemyCharacterRenderer(
    private val shader: ShaderProgram,
    private val meshes: MeshLibrary
) {
    private val xf = MatrixTransformStack()

    fun drawEnemy(vpMatrix: FloatArray, e: EnemyEntity, drawShadow: Boolean) {
        val flash = if (e.hitFlashTimer > 0f) 0.58f else 0f
        if (drawShadow) {
            val sr = e.radius * 2.15f
            xf.resetIdentity()
            xf.translate(e.x, 0.025f, e.z)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, sr, 0.02f, sr, 0.02f, 0.02f, 0.03f, 0.52f, 0f, 0, 0f, 0.9f)
        }

        // Golden execution-ready rotating halo above low-HP non-boss enemies
        if (!e.isBoss && (e.hp <= e.maxHp * 0.40f || e.hp <= 45f)) {
            xf.resetIdentity()
            xf.translate(e.x, e.height + 0.42f + sin(e.animTime * 4f) * 0.06f, e.z)
            xf.rotateY(e.animTime * 110f)
            xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 0.34f, 0.08f, 0.34f, 1.0f, 0.74f, 0.14f, 0.92f, 1.0f, 6, 0.95f, 0.1f)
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

    private fun drawSkitterer(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val scuttle = sin(e.animTime * 2.4f)
        val bob = abs(scuttle) * 0.08f

        xf.push()
        xf.translate(0f, 0.44f + bob, 0f)
        // Segmented chitin body
        xf.drawPart(shader, vpMatrix, meshes.pauldron, 0.68f, 0.36f, 0.92f, 0.34f + flash, 0.12f, 0.14f, 1f, flash, 5, 0.35f, 0.32f)
        // Abdomen tail bulb
        xf.push(); xf.translate(0f, 0.04f, 0.46f); xf.rotateX(-18f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.48f, 0.38f, 0.56f, 0.24f + flash, 0.09f, 0.12f, 1f, flash, 5, 0.3f, 0.35f)
        xf.pop()
        // 3 Dorsal chitin spikes
        for (i in 0 until 3) {
            xf.push(); xf.translate(0f, 0.24f, -0.18f + i * 0.24f); xf.rotateX(-24f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.11f, 0.30f, 0.11f, 0.58f + flash, 0.20f, 0.14f, 1f, 0.15f, 5, 0.4f, 0.3f)
            xf.pop()
        }
        // Glowing predator head + twin serrated mandibles
        xf.push(); xf.translate(0f, 0.05f, -0.50f)
        xf.drawPart(shader, vpMatrix, meshes.helmetDome, 0.40f, 0.32f, 0.42f, 0.42f + flash, 0.14f, 0.14f, 1f, 0.2f + flash, 5, 0.4f, 0.3f)
        xf.push(); xf.translate(0f, 0.03f, -0.18f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.24f, 0.08f, 0.06f, 1.0f, 0.45f, 0.12f, 1f, 1.0f, 6, 0.9f, 0.1f)
        xf.pop()
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.16f, -0.06f, -0.22f); xf.rotateX(-82f); xf.rotateZ(side * 22f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.09f, 0.32f, 0.09f, 0.96f, 0.52f, 0.18f, 1f, 0.65f, 5, 0.5f, 0.25f)
            xf.pop()
        }
        xf.pop()

        // 4 Articulated spider-predator legs
        for (side in listOf(-1f, 1f)) {
            for (pair in listOf(-1f, 1f)) {
                val swing = scuttle * 26f * side * pair
                xf.push()
                xf.translate(side * 0.30f, -0.02f, pair * 0.24f)
                xf.rotateY(swing)
                xf.rotateZ(side * -42f)
                xf.drawPart(shader, vpMatrix, meshes.capsule, 0.10f, 0.44f, 0.10f, 0.24f + flash, 0.10f, 0.12f, 1f, flash, 5, 0.35f, 0.4f)
                xf.translate(0f, -0.22f, 0f)
                xf.rotateZ(side * 64f)
                xf.translate(0f, -0.18f, 0f)
                xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.10f, 0.42f, 0.10f, 0.44f + flash, 0.16f, 0.14f, 1f, 0.1f, 5, 0.45f, 0.32f)
                xf.pop()
            }
        }
        xf.pop()
    }

    private fun drawSpitter(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val stride = sin(e.animTime) * 24f
        val bob = abs(sin(e.animTime)) * 0.08f

        xf.push()
        xf.translate(0f, 0.84f + bob, 0f)
        // Digitigrade articulated alien trooper legs
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.18f, -0.06f, 0f); xf.rotateX(stride * side)
            xf.translate(0f, -0.20f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.capsule, 0.20f, 0.42f, 0.22f, 0.24f + flash, 0.22f, 0.28f, 1f, flash, 5, 0.35f, 0.42f)
            xf.translate(0f, -0.22f, 0f); xf.rotateX(-18f)
            xf.translate(0f, -0.18f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.18f, 0.38f, 0.20f, 0.32f + flash, 0.20f, 0.22f, 1f, flash, 4, 0.65f, 0.38f)
            xf.pop()
        }

        // Hunched Locust-style armored torso
        xf.push(); xf.translate(0f, 0.32f, -0.04f); xf.rotateX(-14f)
        xf.drawPart(shader, vpMatrix, meshes.taperedChest, 0.62f, 0.62f, 0.44f, 0.26f + flash, 0.22f, 0.28f, 1f, flash, 5, 0.45f, 0.38f)
        // Glowing dorsal bio-sac with deep organic subsurface scattering
        xf.push(); xf.translate(0f, 0.08f, 0.24f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.30f, 0.34f, 0.22f, 0.96f, 0.32f, 0.14f, 1f, 0.85f, 6, 0.18f, 0.16f, 0.72f, subsurface = 0.92f, clearcoat = 0.95f)
        xf.pop()
        // Spiked shoulder chitin pauldrons
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.36f, 0.20f, 0f); xf.rotateZ(side * -22f)
            xf.drawPart(shader, vpMatrix, meshes.pauldron, 0.28f, 0.26f, 0.32f, 0.36f + flash, 0.20f, 0.20f, 1f, flash, 4, 0.70f, 0.34f)
            xf.translate(0f, 0.18f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.10f, 0.26f, 0.10f, 0.56f + flash, 0.24f, 0.18f, 1f, 0.1f, 5, 0.5f, 0.3f)
            xf.pop()
        }
        // Sculpted jagged alien head + triple glowing crimson eyes
        xf.push(); xf.translate(0f, 0.44f, -0.06f); xf.rotateX(14f)
        xf.drawPart(shader, vpMatrix, meshes.helmetDome, 0.38f, 0.36f, 0.42f, 0.36f + flash, 0.20f, 0.22f, 1f, 0.12f + flash, 5, 0.45f, 0.34f)
        xf.push(); xf.translate(0f, 0.03f, -0.20f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.26f, 0.08f, 0.06f, 1.0f, 0.24f, 0.12f, 1f, 1.0f, 6, 0.9f, 0.1f)
        xf.pop()
        xf.pop()
        // Arms holding glowing Abyssal bio-carbine
        xf.push(); xf.translate(0.32f, 0.04f, -0.34f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.14f, 0.18f, 0.72f, 0.22f, 0.18f, 0.24f, 1f, 0.1f, 5, 0.6f, 0.34f)
        xf.translate(0f, 0.03f, -0.36f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.14f, 0.14f, 0.14f, 1.0f, 0.34f, 0.12f, 1f, 1.0f, 6, 0.9f, 0.1f)
        xf.pop()
        xf.pop()
        xf.pop()
    }

    private fun drawJuggernaut(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val stomp = sin(e.animTime * 0.95f)
        val bob = abs(stomp) * 0.10f

        xf.push()
        xf.translate(0f, 1.05f + bob, 0f)
        // Massive armored siege piston legs
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.34f, -0.10f, 0f); xf.rotateX(stomp * 18f * side)
            xf.translate(0f, -0.42f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.40f, 0.88f, 0.46f, 0.22f + flash, 0.17f, 0.18f, 1f, flash, 4, 0.80f, 0.30f)
            xf.push(); xf.translate(0f, 0.08f, -0.24f)
            xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 0.30f, 0.30f, 0.14f, 0.46f + flash, 0.18f, 0.14f, 1f, 0.08f, 4, 0.85f, 0.26f)
            xf.pop()
            xf.pop()
        }

        // Colossal hulking armored torso + glowing furnace chest core
        xf.push(); xf.translate(0f, 0.42f, 0f); xf.rotateX(-8f)
        xf.drawPart(shader, vpMatrix, meshes.taperedChest, 1.24f, 1.06f, 0.92f, 0.24f + flash, 0.17f, 0.17f, 1f, flash, 4, 0.82f, 0.30f)
        // Glowing chest furnace vents
        xf.push(); xf.translate(0f, 0.08f, -0.47f)
        xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 0.42f, 0.36f, 0.12f, 1.0f, 0.36f, 0.10f, 1f, 0.95f, 6, 0.9f, 0.12f)
        xf.pop()

        // Oversized spiked siege shoulder pauldrons & crushing gauntlet arms
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.72f, 0.36f, 0f)
            xf.rotateZ(side * -24f)
            xf.drawPart(shader, vpMatrix, meshes.pauldron, 0.58f, 0.52f, 0.66f, 0.46f + flash, 0.18f, 0.14f, 1f, 0.08f + flash, 4, 0.86f, 0.24f)
            xf.push(); xf.translate(side * 0.14f, 0.32f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.20f, 0.46f, 0.20f, 0.74f + flash, 0.26f, 0.14f, 1f, 0.18f, 5, 0.6f, 0.28f)
            xf.pop()
            // Massive articulated forearm + spiked gauntlet
            xf.rotateZ(side * 24f)
            xf.rotateX(if (side > 0f) 42f else 18f - stomp * 16f)
            xf.translate(0f, -0.46f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.36f, 0.72f, 0.38f, 0.28f + flash, 0.18f, 0.18f, 1f, flash, 4, 0.82f, 0.30f)
            if (side > 0f) {
                // Heavy siege cannon integrated on right gauntlet
                xf.translate(0f, -0.34f, -0.34f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.24f, 0.82f, 0.24f, 0.16f, 0.16f, 0.18f, 1f, 0.1f, 4, 0.9f, 0.22f)
            }
            xf.pop()
        }

        // Heavy Armored Juggernaut Skull Helmet + Burning Visor
        xf.push(); xf.translate(0f, 0.68f, -0.10f)
        xf.drawPart(shader, vpMatrix, meshes.helmetDome, 0.56f, 0.54f, 0.58f, 0.34f + flash, 0.18f, 0.16f, 1f, 0.15f + flash, 4, 0.84f, 0.26f)
        xf.push(); xf.translate(0f, 0.04f, -0.28f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.38f, 0.12f, 0.08f, 1.0f, 0.42f, 0.10f, 1f, 1.0f, 6, 0.95f, 0.08f)
        xf.pop()
        xf.pop()

        xf.pop()
        xf.pop()
    }

    private fun drawStalker(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val sprint = sin(e.animTime * 2.2f)
        val bob = abs(sprint) * 0.12f

        xf.push()
        xf.translate(0f, 0.92f + bob, 0f)
        // Sleek reverse-joint assassin legs
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.15f, -0.06f, 0f); xf.rotateX(sprint * 34f * side)
            xf.translate(0f, -0.22f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.capsule, 0.14f, 0.44f, 0.16f, 0.11f + flash, 0.10f, 0.17f, 0.88f, flash, 5, 0.55f, 0.28f)
            xf.translate(0f, -0.22f, 0f); xf.rotateX(-28f)
            xf.translate(0f, -0.20f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.capsule, 0.11f, 0.44f, 0.13f, 0.16f + flash, 0.12f, 0.24f, 0.88f, flash, 5, 0.60f, 0.26f)
            xf.pop()
        }
        // Elongated crouched obsidian torso
        xf.push(); xf.translate(0f, 0.34f, -0.08f); xf.rotateX(-24f)
        xf.drawPart(shader, vpMatrix, meshes.taperedChest, 0.46f, 0.64f, 0.34f, 0.12f + flash, 0.11f, 0.19f, 0.88f, 0.08f + flash, 5, 0.65f, 0.24f)
        // Swept horned predator head with glowing violet optics
        xf.push(); xf.translate(0f, 0.44f, -0.08f); xf.rotateX(22f)
        xf.drawPart(shader, vpMatrix, meshes.helmetDome, 0.34f, 0.34f, 0.44f, 0.16f + flash, 0.12f, 0.26f, 0.92f, 0.18f, 5, 0.70f, 0.22f)
        xf.push(); xf.translate(0f, 0.02f, -0.20f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.24f, 0.07f, 0.06f, 0.76f, 0.24f, 1.0f, 1f, 1.0f, 6, 0.95f, 0.08f)
        xf.pop()
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.12f, 0.16f, 0.12f); xf.rotateX(-58f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.08f, 0.34f, 0.08f, 0.62f, 0.20f, 0.95f, 0.95f, 0.65f, 5, 0.7f, 0.2f)
            xf.pop()
        }
        xf.pop()

        // Twin long curved violet energy blades on slashing forearms!
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.30f, 0.16f, -0.06f)
            xf.rotateX(48f + sprint * 22f * side)
            xf.translate(0f, -0.24f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.capsule, 0.12f, 0.48f, 0.12f, 0.14f + flash, 0.12f, 0.22f, 0.9f, flash, 5, 0.6f, 0.26f)
            xf.translate(0f, -0.34f, -0.18f); xf.rotateX(-78f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.08f, 0.72f, 0.18f, 0.78f, 0.22f, 1.0f, 0.94f, 1.0f, 6, 0.95f, 0.08f)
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
        // Heavy boots/legs
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.22f, -0.08f, 0f); xf.rotateX(walk * side)
            xf.translate(0f, -0.36f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.26f, 0.76f, 0.28f, 0.20f + flash, 0.28f, 0.20f, 1f, flash, 5, 0.45f, 0.38f)
            xf.pop()
        }
        // Armored toxic grenadier torso
        xf.push(); xf.translate(0f, 0.34f, 0f); xf.rotateX(-12f)
        xf.drawPart(shader, vpMatrix, meshes.taperedChest, 0.78f, 0.72f, 0.60f, 0.22f + flash, 0.32f, 0.22f, 1f, flash, 5, 0.48f, 0.36f)
        // Dual Glowing Translucent Acid Canisters on back with organic SSS + wet glass clearcoat
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.22f, 0.22f, 0.36f); xf.rotateX(12f)
            xf.drawPart(shader, vpMatrix, meshes.capsule, 0.32f, 0.68f, 0.32f, 0.28f, 0.96f, 0.24f, 0.94f, 0.92f, 6, 0.25f, 0.10f, 0.75f, subsurface = 0.88f, clearcoat = 1.0f)
            xf.push(); xf.translate(0f, 0.32f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 0.30f, 0.12f, 0.30f, 0.18f, 0.22f, 0.18f, 1f, 0f, 4, 0.88f, 0.26f)
            xf.pop()
            xf.pop()
        }
        // Respirator helmet + glowing green goggles
        xf.push(); xf.translate(0f, 0.50f, -0.08f); xf.rotateX(12f)
        xf.drawPart(shader, vpMatrix, meshes.helmetDome, 0.42f, 0.40f, 0.44f, 0.26f + flash, 0.36f, 0.24f, 1f, 0.15f, 5, 0.5f, 0.34f)
        xf.push(); xf.translate(0f, 0.04f, -0.21f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.28f, 0.10f, 0.06f, 0.34f, 1.0f, 0.26f, 1f, 1.0f, 6, 0.95f, 0.08f)
        xf.pop()
        xf.pop()
        // Acid Mortar Launcher arm
        xf.push(); xf.translate(0.42f, 0.06f, -0.34f); xf.rotateX(75f)
        xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.24f, 0.74f, 0.24f, 0.20f, 0.28f, 0.20f, 1f, 0.1f, 4, 0.78f, 0.30f)
        xf.translate(0f, -0.38f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.20f, 0.20f, 0.20f, 0.34f, 1.0f, 0.24f, 1f, 1.0f, 6, 0.9f, 0.1f)
        xf.pop()
        xf.pop()
        xf.pop()
    }

    private fun drawColossusBoss(vpMatrix: FloatArray, e: EnemyEntity, flash: Float) {
        val pulse = 0.82f + 0.22f * sin(e.animTime * 2.5f)
        val stomp = sin(e.animTime * 1.1f)
        val bob = abs(stomp) * 0.16f
        val coreRgb = if (e.bossPhase == 3) floatArrayOf(0.22f, 0.96f, 1.0f) else floatArrayOf(1.0f, 0.28f, 0.10f)

        // Towering Armored Titan Legs with Knee Spikes
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.92f, 1.95f + bob * 0.4f, 0f)
            xf.rotateX(stomp * 14f * side)
            // Thigh pillar
            xf.push(); xf.translate(0f, -0.52f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.82f, 1.05f, 0.92f, 0.22f + flash, 0.14f, 0.14f, 1f, flash, 5, 0.65f, 0.34f)
            xf.pop()
            // Spiked Knee Guard
            xf.push(); xf.translate(0f, -1.04f, -0.48f); xf.rotateX(-70f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.44f, 0.72f, 0.44f, 0.48f + flash, 0.18f, 0.14f, 1f, 0.18f, 4, 0.82f, 0.28f)
            xf.pop()
            // Heavy armored shin + foot
            xf.push(); xf.translate(0f, -1.48f, 0.04f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.86f, 0.95f, 1.04f, 0.26f + flash, 0.15f, 0.15f, 1f, flash, 4, 0.78f, 0.30f)
            xf.pop()
            xf.pop()
        }

        // Colossal Ribbed Titan Torso
        xf.push(); xf.translate(0f, 3.05f + bob, 0f)
        xf.drawPart(shader, vpMatrix, meshes.taperedChest, 2.55f, 2.15f, 1.85f, 0.24f + flash, 0.14f, 0.15f, 1f, flash, 5, 0.62f, 0.34f)

        // Pulsing Weak-Point Reactor Core framed by Opening Armored Rib Plates!
        val ribOpen = if (e.bossCoreExposed || e.bossPhase >= 2) 0.26f else 0.08f
        xf.push(); xf.translate(0f, 0.10f, -0.94f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 1.05f * pulse, 1.05f * pulse, 0.72f, coreRgb[0], coreRgb[1], coreRgb[2], 1f, 1.0f, 6, 0.35f, 0.08f, 0.75f, subsurface = 0.95f, clearcoat = 1.0f)
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * (0.58f + ribOpen), 0f, -0.06f); xf.rotateY(side * -22f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.42f, 1.15f, 0.26f, 0.34f + flash, 0.16f, 0.15f, 1f, 0.1f, 4, 0.88f, 0.24f, 0.95f, clearcoat = 0.35f)
            xf.pop()
        }
        xf.pop()

        // Dorsal Magma Spines along Back with incandescent subsurface scatter
        for (i in -1..1) {
            xf.push(); xf.translate(i * 0.56f, 0.88f, 0.65f); xf.rotateX(-32f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.36f, 1.15f, 0.36f, coreRgb[0] * 0.85f, coreRgb[1] * 0.65f, coreRgb[2] * 0.5f, 1f, 0.75f, 5, 0.38f, 0.22f, 0.85f, subsurface = 0.85f, clearcoat = 0.82f)
            xf.pop()
        }

        // Giant Articulated Arms with Horned Pauldrons & Crushing Siege Fists
        val armSwing = sin(e.animTime * 1.4f) * 24f
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 1.56f, 0.62f, 0f)
            xf.rotateZ(side * -18f)
            xf.drawPart(shader, vpMatrix, meshes.pauldron, 1.15f, 1.05f, 1.25f, 0.38f + flash, 0.16f, 0.14f, 1f, 0.12f, 4, 0.85f, 0.26f)
            xf.push(); xf.translate(side * 0.28f, 0.62f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.36f, 0.96f, 0.36f, 0.62f + flash, 0.22f, 0.14f, 1f, 0.2f, 5, 0.65f, 0.28f)
            xf.pop()
            xf.rotateZ(side * 18f)
            xf.rotateX(armSwing * side + 18f)
            xf.translate(0f, -0.72f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.capsule, 0.68f, 1.25f, 0.72f, 0.26f + flash, 0.15f, 0.15f, 1f, flash, 5, 0.6f, 0.34f)
            xf.translate(0f, -0.82f, -0.18f); xf.rotateX(22f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.84f, 1.02f, 0.90f, 0.36f + flash, 0.16f, 0.14f, 1f, 0.15f, 4, 0.86f, 0.24f)
            xf.pop()
        }

        // Horned Titan Skull Head + Glowing Jaw Furnace
        xf.push(); xf.translate(0f, 1.42f, -0.22f)
        xf.drawPart(shader, vpMatrix, meshes.helmetDome, 1.18f, 1.05f, 1.25f, 0.30f + flash, 0.14f, 0.14f, 1f, 0.18f + flash, 5, 0.72f, 0.30f)
        xf.push(); xf.translate(0f, 0.08f, -0.60f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.82f, 0.24f, 0.20f, coreRgb[0], coreRgb[1], coreRgb[2], 1f, 1.0f, 6, 0.95f, 0.08f)
        xf.pop()
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.54f, 0.38f, -0.05f); xf.rotateZ(side * -34f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.28f, 0.92f, 0.28f, 0.66f + flash, 0.24f, 0.16f, 1f, 0.25f, 5, 0.7f, 0.25f)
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

        // Multi-segmented Undulating Bio-Psionic Serpentine Tail
        xf.push(); xf.translate(0f, 1.75f, 0.10f)
        for (seg in 0 until 4) {
            xf.rotateZ(tailSway * 0.35f)
            xf.rotateX(6f)
            val w = (0.78f - seg * 0.14f).coerceAtLeast(0.24f)
            xf.translate(0f, -0.44f, 0.08f)
            xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, w, 0.52f, w, 0.16f + flash, 0.14f, 0.28f, 1f, 0.08f + flash, 5, 0.68f, 0.26f)
        }
        xf.translate(0f, -0.42f, 0f); xf.rotateX(180f)
        xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.32f, 0.72f, 0.32f, psiRgb[0], psiRgb[1], psiRgb[2], 0.95f, 0.9f, 6, 0.9f, 0.1f)
        xf.pop()

        // Armored Royal Psionic Thorax
        xf.push(); xf.translate(0f, 2.75f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.taperedChest, 1.85f, 1.85f, 1.32f, 0.18f + flash, 0.15f, 0.32f, 1f, 0.14f + flash, 5, 0.74f, 0.24f)
        // Pulsing Psionic Heart Core
        xf.push(); xf.translate(0f, 0.10f, -0.72f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.92f, 0.92f, 0.74f, psiRgb[0], psiRgb[1], psiRgb[2], 1f, 1.0f, 6, 0.95f, 0.08f)
        xf.pop()

        // 4 Articulated Sweeping Crystal-Energy Wings (Iridescent Clearcoat + Translucent SSS!)
        for (side in listOf(-1f, 1f)) {
            // Upper Royal Energy Wing
            xf.push(); xf.translate(side * 0.95f, 0.56f, 0.38f)
            xf.rotateY(side * -22f)
            xf.rotateZ(side * (-26f - wingFlap))
            xf.translate(side * 1.45f, 0.12f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 2.75f, 0.18f, 0.88f, psiRgb[0], psiRgb[1], psiRgb[2], 0.84f, 0.96f, 6, 0.60f, 0.10f, 0.78f, subsurface = 0.85f, clearcoat = 1.0f)
            xf.translate(side * 1.42f, 0f, 0f); xf.rotateZ(side * -90f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.42f, 1.15f, 0.22f, 0.28f, 0.95f, 1.0f, 0.92f, 1.0f, 6, 0.75f, 0.08f, 0.75f, subsurface = 0.90f, clearcoat = 1.0f)
            xf.pop()

            // Lower Sweeping Wing Blade
            xf.push(); xf.translate(side * 0.85f, -0.04f, 0.42f)
            xf.rotateY(side * -28f)
            xf.rotateZ(side * (16f - wingFlap * 0.75f))
            xf.translate(side * 1.15f, -0.10f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 2.15f, 0.16f, 0.64f, psiRgb[0] * 0.88f, psiRgb[1] * 0.88f, psiRgb[2], 0.80f, 0.90f, 6, 0.60f, 0.10f, 0.78f, subsurface = 0.82f, clearcoat = 1.0f)
            xf.pop()

            // Twin Articulated Clawed Psionic Arms
            xf.push(); xf.translate(side * 0.98f, 0.18f, -0.22f)
            xf.rotateX(44f + sin(e.animTime * 2.1f) * 16f * side)
            xf.translate(0f, -0.52f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.capsule, 0.34f, 0.95f, 0.34f, 0.20f + flash, 0.16f, 0.34f, 1f, 0.12f, 5, 0.72f, 0.26f)
            xf.translate(0f, -0.62f, -0.16f); xf.rotateX(-65f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.22f, 0.86f, 0.22f, 0.32f, 0.96f, 1.0f, 0.95f, 1.0f, 6, 0.95f, 0.08f)
            xf.pop()
        }

        // Sculpted Matriarch Crown Head + Floating Cyan Psionic Halo Weak-Point!
        xf.push(); xf.translate(0f, 1.38f, -0.10f)
        xf.drawPart(shader, vpMatrix, meshes.helmetDome, 0.92f, 0.96f, 0.98f, 0.22f + flash, 0.18f, 0.38f, 1f, 0.22f, 5, 0.78f, 0.22f)
        // Glowing Cyan Crown Weak-Point Crystal
        xf.push(); xf.translate(0f, 0.62f, 0f); xf.rotateY(e.animTime * 65f)
        xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 0.86f, 0.26f, 0.86f, 0.24f, 0.96f, 1.0f, 0.96f, 1.0f, 6, 0.95f, 0.08f)
        xf.translate(0f, 0.34f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.34f, 0.78f, 0.34f, psiRgb[0], psiRgb[1], psiRgb[2], 1f, 1.0f, 6, 0.95f, 0.08f)
        xf.pop()
        // Glowing Royal Eyes
        xf.push(); xf.translate(0f, 0.08f, -0.48f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.62f, 0.16f, 0.12f, 0.24f, 0.96f, 1.0f, 1f, 1.0f, 6, 0.95f, 0.08f)
        xf.pop()
        xf.pop()

        xf.pop()
        xf.pop()
    }
}
