package com.example.engine

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.data.WeaponCategory
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hierarchical 3D transform stack with integrated high-res PBR texture binding,
 * shared across live TPS gameplay, detailed architectural maps, and the 360-degree Showcase.
 */
class MatrixTransformStack {
    private val stack = Array(18) { FloatArray(16) }
    private var top = 0
    val mvpTemp = FloatArray(16)

    init {
        Matrix.setIdentityM(stack[0], 0)
    }

    val current: FloatArray
        get() = stack[top]

    fun resetIdentity() {
        top = 0
        Matrix.setIdentityM(stack[0], 0)
    }

    fun push() {
        if (top < stack.lastIndex) {
            System.arraycopy(stack[top], 0, stack[top + 1], 0, 16)
            top++
        }
    }

    fun pop() {
        if (top > 0) top--
    }

    fun translate(x: Float, y: Float, z: Float) {
        Matrix.translateM(stack[top], 0, x, y, z)
    }

    fun rotateX(deg: Float) {
        if (deg != 0f) Matrix.rotateM(stack[top], 0, deg, 1f, 0f, 0f)
    }

    fun rotateY(deg: Float) {
        if (deg != 0f) Matrix.rotateM(stack[top], 0, deg, 0f, 1f, 0f)
    }

    fun rotateZ(deg: Float) {
        if (deg != 0f) Matrix.rotateM(stack[top], 0, deg, 0f, 0f, 1f)
    }

    fun scale(sx: Float, sy: Float, sz: Float) {
        Matrix.scaleM(stack[top], 0, sx, sy, sz)
    }

    fun drawPart(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        mesh: GlMesh,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f,
        patternMode: Int = 4,
        metallic: Float = 0.25f,
        roughness: Float = 0.58f,
        aoStrength: Float = 0.90f,
        subsurface: Float = -1f,
        clearcoat: Float = -1f,
        textures: TextureManager? = null,
        texSlot: Int = TextureManager.TEX_NONE,
        texMode: Int = ShaderProgram.TEX_MODE_NONE,
        uvScaleX: Float = 1f,
        uvScaleY: Float = 1f,
        texBlend: Float = 0.84f
    ) {
        val resolvedSubsurface = if (subsurface >= 0f) subsurface else when (patternMode) {
            7 -> 0.54f // Photorealistic human dermal subsurface scattering
            5 -> 0.46f // Organic alien creature muscle & sinew SSS
            else -> 0.0f
        }
        val resolvedClearcoat = if (clearcoat >= 0f) clearcoat else when (patternMode) {
            6 -> 1.0f  // Optical rifle scope / wet eye highlight
            5 -> 0.68f // Moist organic creature skin
            7 -> 0.12f // Natural human skin oil/sweat satin finish
            4 -> 0.16f // Weathered military gunmetal / Kevlar plate
            else -> 0.03f // Matte ripstop BDU fabric & leather
        }

        if (textures != null && texMode != ShaderProgram.TEX_MODE_NONE) {
            textures.bind(texSlot)
            shader.setTextureState(texMode, uvScaleX, uvScaleY, texBlend)
        } else {
            textures?.bind(TextureManager.TEX_NONE)
            shader.setTextureState(ShaderProgram.TEX_MODE_NONE, 1f, 1f, 0f)
        }

        push()
        scale(sx, sy, sz)
        Matrix.multiplyMM(mvpTemp, 0, vpMatrix, 0, current, 0)
        GLES30.glUniformMatrix4fv(shader.uModelMatrix, 1, false, current, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpTemp, 0)
        GLES30.glUniform4f(shader.uColor, r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), a)
        GLES30.glUniform1f(shader.uEmissive, emissive)
        GLES30.glUniform1i(shader.uPatternMode, patternMode)
        GLES30.glUniform1f(shader.uMetallic, metallic)
        GLES30.glUniform1f(shader.uRoughness, roughness)
        GLES30.glUniform1f(shader.uAoStrength, aoStrength)
        GLES30.glUniform1f(shader.uSubsurface, resolvedSubsurface)
        GLES30.glUniform1f(shader.uClearcoat, resolvedClearcoat)
        mesh.draw()
        pop()
    }
}

/**
 * Photorealistic Human Special-Forces Soldier Renderer (Sgt. Lucas Varga & Cabo Marcus Reyes).
 *
 * Designed strictly as realistic human infantry (NOT robots):
 * - Smooth high-poly sculpted human head, face, eyes, brows, jaw, beard stubble, ears & hair/open FAST helmet
 * - Dermal subsurface scattering on face, neck, and rolled-sleeve muscular forearms
 * - Ripstop BDU combat shirt & cargo trousers with matte cloth texture & natural fold sheen
 * - Contoured Kevlar Plate Carrier vest with real woven fabric + scratched gunmetal plates (TEX_TACTICAL_GEAR)
 * - Tactical comms headset, assault rucksack, MOLLE pouches, knee pads, leather boots & authentic military firearms
 */
class SoldierCharacterRenderer(
    private val shader: ShaderProgram,
    private val meshes: MeshLibrary,
    private val textures: TextureManager? = null
) {
    private val xf = MatrixTransformStack()

    fun drawHeavySoldier(
        vpMatrix: FloatArray,
        x: Float, y: Float, z: Float,
        yawDeg: Float,
        animState: PlayerAnimState,
        animTime: Float,
        weaponCategory: WeaponCategory,
        armorRgb: FloatArray,
        accentRgb: FloatArray,
        visorRgb: FloatArray,
        ledRgb: FloatArray,
        camoRgb: FloatArray,
        camoAccentRgb: FloatArray,
        isReconMedic: Boolean,
        meleeTimer: Float = 0f,
        executionTimer: Float = 0f,
        muzzleFlashTimer: Float = 0f,
        recoilOffset: Float = 0f,
        isAiming: Boolean = false,
        drawShadow: Boolean = true,
        speedRatio: Float = -1f,
        aimPitchDeg: Float = 0f,
        turnBankDeg: Float = 0f,
        reloadProgress: Float = 0f
    ) {
        // Soft grounded contact shadow
        if (drawShadow) {
            xf.resetIdentity()
            xf.translate(x, y + 0.022f, z)
            xf.drawPart(
                shader, vpMatrix, meshes.cylinder, 1.02f, 0.015f, 1.02f,
                0.015f, 0.02f, 0.025f, 0.54f, 0f, 0, 0f, 0.95f,
                textures = textures
            )
        }

        val effectiveSpeed = if (speedRatio >= 0f) {
            speedRatio.coerceIn(0f, 1f)
        } else {
            when (animState) {
                PlayerAnimState.SPRINT -> 1.0f
                PlayerAnimState.RUN -> 0.72f
                PlayerAnimState.WALK, PlayerAnimState.COVER_MOVE -> 0.42f
                else -> 0f
            }
        }
        val moving = effectiveSpeed > 0.05f &&
            animState != PlayerAnimState.SLIDE &&
            animState != PlayerAnimState.ROLL &&
            animState != PlayerAnimState.DOWNED &&
            animState != PlayerAnimState.DEAD

        val stridePhase = if (moving) sin(animTime) else 0f
        val strideCos = if (moving) cos(animTime) else 0f
        val strideAmp = (34f * effectiveSpeed).coerceIn(0f, 38f)

        val crouchDrop = when (animState) {
            PlayerAnimState.CROUCH, PlayerAnimState.COVER_IDLE, PlayerAnimState.COVER_MOVE -> -0.34f
            PlayerAnimState.SLIDE -> -0.56f
            PlayerAnimState.ROLL -> -0.54f
            PlayerAnimState.DOWNED -> -0.64f
            PlayerAnimState.DEAD -> -0.86f
            else -> 0f
        }
        val bob = if (moving) abs(stridePhase) * 0.068f * effectiveSpeed else sin(animTime * 1.9f) * 0.012f
        val leanSide = if (animState == PlayerAnimState.COVER_PEEK_SIDE) 0.34f else 0f
        val torsoPitch = when {
            animState == PlayerAnimState.SLIDE -> 24f
            animState == PlayerAnimState.SPRINT -> -18f
            animState == PlayerAnimState.ROLL -> -62f
            animState == PlayerAnimState.VAULT -> -26f
            animState == PlayerAnimState.CROUCH || animState == PlayerAnimState.COVER_IDLE || animState == PlayerAnimState.COVER_MOVE -> -18f
            animState == PlayerAnimState.DOWNED -> -14f
            isAiming -> (-5f + aimPitchDeg * 0.42f).coerceIn(-22f, 18f)
            else -> (-2f + aimPitchDeg * 0.25f).coerceIn(-16f, 14f)
        }
        val torsoTwist = when {
            meleeTimer > 0f || executionTimer > 0f -> -34f
            animState == PlayerAnimState.SLIDE -> 16f
            isAiming -> 14f
            else -> 6f
        }

        // Authentic grounded military colors blended with equipped cosmetic palette (NO neon robot colors)
        val uniformR = (0.24f + armorRgb[0] * 0.32f).coerceIn(0.18f, 0.56f)
        val uniformG = (0.26f + armorRgb[1] * 0.32f).coerceIn(0.20f, 0.58f)
        val uniformB = (0.22f + armorRgb[2] * 0.28f).coerceIn(0.18f, 0.54f)

        val vestR = (0.34f + armorRgb[0] * 0.48f).coerceIn(0.24f, 0.78f)
        val vestG = (0.36f + armorRgb[1] * 0.48f).coerceIn(0.24f, 0.78f)
        val vestB = (0.32f + armorRgb[2] * 0.44f).coerceIn(0.22f, 0.76f)

        val gearDarkR = 0.20f
        val gearDarkG = 0.21f
        val gearDarkB = 0.20f

        val leatherR = 0.24f
        val leatherG = 0.19f
        val leatherB = 0.15f

        // Natural human skin tone (slightly warmer tan for Cabo Reyes, rugged weathered tone for Sgt. Varga)
        val skinR = if (isReconMedic) 0.76f else 0.88f
        val skinG = if (isReconMedic) 0.56f else 0.69f
        val skinB = if (isReconMedic) 0.44f else 0.56f

        xf.resetIdentity()
        xf.translate(x, y, z)
        xf.rotateY(-yawDeg)
        if (leanSide != 0f) xf.translate(leanSide, 0f, 0f)
        if (turnBankDeg != 0f && animState != PlayerAnimState.DEAD) {
            xf.rotateZ(turnBankDeg.coerceIn(-12f, 12f))
        }
        if (animState == PlayerAnimState.DEAD) {
            xf.translate(0f, 0.20f, 0f)
            xf.rotateX(84f)
        }

        // === PELVIS / HIPS (Root Joint) ===
        val hipY = 0.90f + crouchDrop + bob
        xf.push()
        xf.translate(0f, hipY, 0f)

        // Ripstop tactical trouser pelvis + combat duty belt
        xf.drawPart(
            shader, vpMatrix, meshes.beveledArmor, 0.39f, 0.22f, 0.27f,
            uniformR, uniformG, uniformB, 1f, 0f, 8, 0.02f, 0.84f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2f, uvScaleY = 1.5f, texBlend = 0.82f
        )

        // Heavy nylon/leather duty belt + sculpted MOLLE pouches & combat knife sheath
        xf.push()
        xf.translate(0f, 0.085f, 0f)
        xf.drawPart(
            shader, vpMatrix, meshes.beveledArmor, 0.42f, 0.075f, 0.295f,
            leatherR, leatherG, leatherB, 1f, 0f, 4, 0.14f, 0.66f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2.5f, uvScaleY = 0.5f, texBlend = 0.70f
        )
        // Brushed steel cobra belt buckle
        xf.push(); xf.translate(0f, 0f, -0.148f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.085f, 0.06f, 0.028f, 0.45f, 0.44f, 0.40f, 1f, 0f, 4, 0.78f, 0.34f, textures = textures)
        xf.pop()
        // Side dump pouch & tactical canteen
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.21f, -0.02f, -0.02f)
            xf.drawPart(
                shader, vpMatrix, meshes.beveledArmor, 0.085f, 0.135f, 0.115f,
                vestR * 0.85f, vestG * 0.85f, vestB * 0.85f, 1f, 0f, 8, 0.05f, 0.82f,
                textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
                texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.5f, uvScaleY = 1.5f, texBlend = 0.80f
            )
            xf.pop()
        }
        xf.pop()

        // === ARTICULATED HUMAN LEGS (Cargo Trousers + Knee Pads + Leather Combat Boots) ===
        val leftThighPitch = when {
            animState == PlayerAnimState.SLIDE -> -78f
            animState == PlayerAnimState.DOWNED -> -68f
            animState == PlayerAnimState.CROUCH || animState == PlayerAnimState.COVER_IDLE -> -46f
            animState == PlayerAnimState.VAULT -> -52f
            else -> stridePhase * strideAmp
        }
        val rightThighPitch = when {
            animState == PlayerAnimState.SLIDE -> 24f
            animState == PlayerAnimState.DOWNED -> -18f
            animState == PlayerAnimState.CROUCH || animState == PlayerAnimState.COVER_IDLE -> -22f
            animState == PlayerAnimState.VAULT -> 28f
            else -> -stridePhase * strideAmp
        }
        val leftKneeBend = when {
            animState == PlayerAnimState.SLIDE -> 14f
            animState == PlayerAnimState.DOWNED -> 78f
            animState == PlayerAnimState.CROUCH || animState == PlayerAnimState.COVER_IDLE -> 64f
            else -> ((-strideCos).coerceAtLeast(0f) * 34f * effectiveSpeed + 6f)
        }
        val rightKneeBend = when {
            animState == PlayerAnimState.SLIDE -> 98f
            animState == PlayerAnimState.DOWNED -> 90f
            animState == PlayerAnimState.CROUCH || animState == PlayerAnimState.COVER_IDLE -> 54f
            else -> ((strideCos).coerceAtLeast(0f) * 34f * effectiveSpeed + 6f)
        }

        drawHumanLeg(vpMatrix, -0.14f, leftThighPitch, leftKneeBend, uniformR, uniformG, uniformB, vestR, vestG, vestB, leatherR, leatherG, leatherB, hasHolster = false)
        drawHumanLeg(vpMatrix, 0.14f, rightThighPitch, rightKneeBend, uniformR, uniformG, uniformB, vestR, vestG, vestB, leatherR, leatherG, leatherB, hasHolster = true)

        // === ATHLETIC HUMAN TORSO + KEVLAR PLATE CARRIER VEST + ASSAULT RUCKSACK ===
        xf.push()
        xf.translate(0f, 0.11f, 0f)
        xf.rotateX(torsoPitch)
        xf.rotateY(torsoTwist)

        // Sculpted athletic human torso in tactical BDU combat shirt
        xf.push()
        xf.translate(0f, 0.28f, 0f)
        xf.drawPart(
            shader, vpMatrix, meshes.humanTorso, 0.56f, 0.54f, 0.42f,
            uniformR * 1.05f, uniformG * 1.05f, uniformB * 1.05f, 1f, 0f, 8, 0.02f, 0.85f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2.4f, uvScaleY = 2.2f, texBlend = 0.86f
        )

        // Contoured Kevlar Plate Carrier Ballistic Vest (4K woven Kevlar + scratched gunmetal plates!)
        xf.push()
        xf.translate(0f, 0.02f, 0f)
        xf.drawPart(
            shader, vpMatrix, meshes.tacticalVest, 0.52f, 0.44f, 0.42f,
            vestR, vestG, vestB, 1f, 0f, 4, 0.24f, 0.62f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2.2f, uvScaleY = 2.0f, texBlend = 0.90f
        )

        // 3 Front MOLLE rifle magazine pouches across chest rig
        for (i in -1..1) {
            xf.push()
            xf.translate(i * 0.088f, -0.07f, -0.175f)
            xf.drawPart(
                shader, vpMatrix, meshes.beveledArmor, 0.072f, 0.14f, 0.055f,
                vestR * 0.86f, vestG * 0.86f, vestB * 0.86f, 1f, 0f, 8, 0.06f, 0.80f,
                textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
                texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.2f, uvScaleY = 1.2f, texBlend = 0.82f
            )
            xf.pop()
        }

        // Shoulder ballistic webbing straps + squad tactical morale patch (accent trim)
        for (side in listOf(-1f, 1f)) {
            xf.push()
            xf.translate(side * 0.145f, 0.21f, 0f)
            xf.drawPart(
                shader, vpMatrix, meshes.beveledArmor, 0.078f, 0.055f, 0.24f,
                gearDarkR, gearDarkG, gearDarkB, 1f, 0f, 8, 0.08f, 0.78f,
                textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
                texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1f, uvScaleY = 2f, texBlend = 0.75f
            )
            xf.pop()
        }

        // Tactical Field Radio Pack + Flexible Whip Antenna on back-left shoulder
        xf.push()
        xf.translate(-0.15f, 0.08f, 0.18f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.085f, 0.15f, 0.065f, 0.16f, 0.17f, 0.18f, 1f, 0f, 4, 0.55f, 0.45f, textures = textures)
        xf.translate(0f, 0.26f, 0f)
        xf.rotateZ(7f)
        xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.014f, 0.42f, 0.014f, 0.15f, 0.16f, 0.17f, 1f, 0f, 4, 0.65f, 0.42f, textures = textures)
        xf.pop()

        // Authentic Military Canvas/Nylon Assault Rucksack on Back (Hero TPS View — NO glowing robot bars!)
        xf.push()
        xf.translate(0.02f, -0.01f, 0.205f)
        xf.drawPart(
            shader, vpMatrix, meshes.beveledArmor, 0.34f, 0.38f, 0.17f,
            vestR * 0.88f, vestG * 0.88f, vestB * 0.84f, 1f, 0f, 8, 0.04f, 0.84f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.8f, uvScaleY = 1.8f, texBlend = 0.88f
        )
        // Lower rear tactical zippered pouch
        xf.push(); xf.translate(0f, -0.10f, 0.085f)
        xf.drawPart(
            shader, vpMatrix, meshes.beveledArmor, 0.26f, 0.14f, 0.08f,
            uniformR * 0.92f, uniformG * 0.92f, uniformB * 0.92f, 1f, 0f, 8, 0.04f, 0.85f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.6f, uvScaleY = 1.2f, texBlend = 0.85f
        )
        xf.pop()
        // Rolled tactical tarp / sleeping bedroll strapped across top of pack
        xf.push(); xf.translate(0f, 0.18f, 0.02f); xf.rotateZ(90f)
        xf.drawPart(
            shader, vpMatrix, meshes.capsule, 0.095f, 0.33f, 0.095f,
            0.28f, 0.31f, 0.24f, 1f, 0f, 8, 0.02f, 0.88f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2f, uvScaleY = 1.5f, texBlend = 0.82f
        )
        xf.pop()
        // Subtle subdued cloth squad patch on pack (red medic cross for Reyes, amber chevron for Varga)
        xf.push(); xf.translate(0f, 0.05f, 0.092f)
        if (isReconMedic) {
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.09f, 0.03f, 0.015f, 0.78f, 0.18f, 0.16f, 1f, 0f, 8, 0.02f, 0.80f, textures = textures)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.03f, 0.09f, 0.015f, 0.78f, 0.18f, 0.16f, 1f, 0f, 8, 0.02f, 0.80f, textures = textures)
        } else {
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.10f, 0.05f, 0.015f, accentRgb[0] * 0.75f, accentRgb[1] * 0.75f, accentRgb[2] * 0.75f, 1f, 0f, 8, 0.05f, 0.78f, textures = textures)
        }
        xf.pop()
        xf.pop() // end rucksack
        xf.pop() // end vest

        // === REALISTIC HUMAN NECK, HEAD, FACE, EYES, HAIR / OPEN TACTICAL HELMET ===
        xf.push()
        xf.translate(0f, 0.31f, -0.01f)
        // Sculpted human neck (real skin + tactical scarf/shemagh collar)
        xf.drawPart(
            shader, vpMatrix, meshes.anatomicalLimb, 0.135f, 0.15f, 0.135f,
            skinR * 0.94f, skinG * 0.94f, skinB * 0.94f, 1f, 0f, 7, 0f, 0.48f,
            textures = textures, texSlot = TextureManager.TEX_HUMAN_SKIN,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.5f, uvScaleY = 1.5f, texBlend = 0.72f
        )
        // Rugged military shemagh / collar wrap at base of neck
        xf.push(); xf.translate(0f, -0.035f, 0f)
        xf.drawPart(
            shader, vpMatrix, meshes.beveledArmor, 0.21f, 0.075f, 0.20f,
            0.30f, 0.28f, 0.24f, 1f, 0f, 8, 0.02f, 0.88f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2f, uvScaleY = 1f, texBlend = 0.80f
        )
        xf.pop()

        // Head pivot (tracks player look direction cleanly!)
        xf.translate(0f, 0.155f, -0.01f)
        xf.rotateY(-torsoTwist * 0.70f)
        xf.rotateX((aimPitchDeg * 0.35f).coerceIn(-18f, 18f))

        // High-poly sculpted human head with realistic dermal SSS skin
        xf.drawPart(
            shader, vpMatrix, meshes.humanHead, 0.27f, 0.295f, 0.285f,
            skinR, skinG, skinB, 1f, 0f, 7, 0f, 0.45f,
            textures = textures, texSlot = TextureManager.TEX_HUMAN_SKIN,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.2f, uvScaleY = 1.2f, texBlend = 0.62f
        )

        // Realistic Human Facial Features (Brows, Eyes with Sclera + Iris, Rugged Beard/Stubble, Ears)
        val hairR = if (isReconMedic) 0.10f else 0.14f
        val hairG = if (isReconMedic) 0.09f else 0.11f
        val hairB = if (isReconMedic) 0.08f else 0.09f

        // Sculpted Eyebrows
        for (side in listOf(-1f, 1f)) {
            xf.push()
            xf.translate(side * 0.038f, 0.042f, -0.122f)
            xf.rotateZ(side * -8f)
            xf.drawPart(shader, vpMatrix, meshes.capsule, 0.036f, 0.011f, 0.014f, hairR, hairG, hairB, 1f, 0f, 8, 0f, 0.85f, textures = textures)
            xf.pop()

            // Realistic Human Eyes (Sclera + Dark Iris)
            xf.push()
            xf.translate(side * 0.036f, 0.022f, -0.114f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.023f, 0.016f, 0.018f, 0.90f, 0.88f, 0.86f, 1f, 0f, 4, 0f, 0.14f, clearcoat = 0.85f, textures = textures)
            xf.translate(0f, 0f, -0.008f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.013f, 0.013f, 0.009f, 0.10f, 0.13f, 0.15f, 1f, 0f, 4, 0.05f, 0.08f, clearcoat = 0.95f, textures = textures)
            xf.pop()

            // Human Ears + Peltor ComTac Tactical Comms Headset Ear-Cups
            xf.push()
            xf.translate(side * 0.112f, 0.005f, 0.008f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.036f, 0.072f, 0.060f, 0.18f, 0.20f, 0.17f, 1f, 0f, 4, 0.22f, 0.56f, textures = textures)
            xf.pop()
        }

        // Tactical Radio Boom Microphone curving across left cheek
        xf.push()
        xf.translate(-0.088f, -0.042f, -0.072f)
        xf.rotateY(-36f)
        xf.rotateZ(74f)
        xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.009f, 0.095f, 0.009f, 0.12f, 0.13f, 0.14f, 1f, 0f, 4, 0.4f, 0.5f, textures = textures)
        xf.pop()

        // Rugged Veteran Short Beard / Stubble Jaw Contour (Sgt. Lucas Varga signature grit!)
        if (!isReconMedic) {
            xf.push()
            xf.translate(0f, -0.068f, -0.065f)
            xf.drawPart(shader, vpMatrix, meshes.humanHead, 0.228f, 0.145f, 0.205f, 0.22f, 0.18f, 0.15f, 1f, 0f, 8, 0f, 0.88f, textures = textures)
            xf.pop()
        }

        // Headgear: Rugged Veteran Bandana + Cropped Hair (Varga) vs Open-Face Spec-Ops FAST Helmet (Reyes)
        if (isReconMedic) {
            // Open-face Special Forces FAST Ballistic Helmet (leaves full human face visible!)
            xf.push()
            xf.translate(0f, 0.025f, 0.006f)
            xf.drawPart(
                shader, vpMatrix, meshes.openCombatHelmet, 0.30f, 0.295f, 0.31f,
                vestR * 0.92f, vestG * 0.92f, vestB * 0.92f, 1f, 0f, 4, 0.18f, 0.55f,
                textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
                texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.6f, uvScaleY = 1.6f, texBlend = 0.85f
            )
            // Front NVG mount bracket on helmet forehead
            xf.push(); xf.translate(0f, 0.085f, -0.155f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.055f, 0.052f, 0.032f, 0.16f, 0.17f, 0.18f, 1f, 0f, 4, 0.72f, 0.36f, textures = textures)
            xf.pop()
            xf.pop()

            // Dark ballistic eye-protection sunglasses (tinted glass — realistic, NOT glowing robot!)
            for (side in listOf(-1f, 1f)) {
                xf.push()
                xf.translate(side * 0.038f, 0.022f, -0.132f)
                xf.rotateY(side * -14f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.056f, 0.032f, 0.015f, 0.08f, 0.12f, 0.14f, 0.92f, 0f, 4, 0.35f, 0.10f, clearcoat = 0.95f, textures = textures)
                xf.pop()
            }
        } else {
            // Sgt. Lucas Varga: Cropped rugged dark military hair + dark combat bandana (classic Gears veteran!)
            xf.push()
            xf.translate(0f, 0.016f, 0.004f)
            xf.drawPart(shader, vpMatrix, meshes.hairCap, 0.278f, 0.288f, 0.295f, hairR, hairG, hairB, 1f, 0f, 8, 0.02f, 0.86f, textures = textures)
            xf.pop()

            // Tied Tactical Combat Bandana around forehead (tinted subtly by equipped visor/accent cosmetic)
            xf.push()
            xf.translate(0f, 0.072f, 0.002f)
            xf.drawPart(
                shader, vpMatrix, meshes.cylinder, 0.258f, 0.058f, 0.278f,
                (0.16f + visorRgb[0] * 0.18f).coerceAtMost(0.45f),
                (0.18f + visorRgb[1] * 0.18f).coerceAtMost(0.45f),
                (0.20f + visorRgb[2] * 0.18f).coerceAtMost(0.45f),
                1f, 0f, 8, 0.02f, 0.86f,
                textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
                texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2.5f, uvScaleY = 0.5f, texBlend = 0.78f
            )
            // Resting ballistic goggles pushed up on forehead bandana
            for (side in listOf(-1f, 1f)) {
                xf.push()
                xf.translate(side * 0.044f, 0.012f, -0.142f)
                xf.rotateY(side * -14f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.068f, 0.042f, 0.026f, 0.14f, 0.15f, 0.16f, 1f, 0f, 4, 0.45f, 0.24f, clearcoat = 0.85f, textures = textures)
                xf.pop()
            }
            xf.pop()
        }
        xf.pop() // end head

        // === MUSCULAR HUMAN ARMS (Rolled Sleeves + Exposed Skin Forearms + Tactical Gloves) ===
        val isMeleeActive = meleeTimer > 0f || executionTimer > 0f
        val reloadLift = if (reloadProgress > 0.01f) sin(reloadProgress * Math.PI).toFloat() * 28f else 0f
        val rShoulderPitch = when {
            isMeleeActive -> 76f
            animState == PlayerAnimState.SLIDE -> 58f
            isAiming -> (68f + aimPitchDeg * 0.55f + recoilOffset * 5f).coerceIn(32f, 98f)
            animState == PlayerAnimState.SPRINT -> 26f - stridePhase * 22f
            else -> 46f + recoilOffset * 4.5f - reloadLift * 0.4f
        }
        val rElbowBend = when {
            isMeleeActive -> 18f
            isAiming -> 30f
            else -> 44f + reloadLift * 0.6f
        }
        val lShoulderPitch = when {
            isMeleeActive -> -16f
            reloadProgress > 0.01f -> 56f + reloadLift
            animState == PlayerAnimState.SLIDE -> 52f
            isAiming -> (65f + aimPitchDeg * 0.55f + recoilOffset * 4.5f).coerceIn(30f, 96f)
            animState == PlayerAnimState.SPRINT -> 28f + stridePhase * 22f
            else -> 50f
        }
        val lElbowBend = when {
            isMeleeActive -> 44f
            reloadProgress > 0.01f -> 72f + reloadLift * 0.5f
            isAiming -> 48f
            else -> 56f
        }

        // Left Human Arm (Supporting Weapon Forend)
        drawHumanArm(
            vpMatrix = vpMatrix,
            side = -1f,
            shoulderPitch = lShoulderPitch,
            shoulderYaw = if (isAiming || !isMeleeActive) 28f else -8f,
            elbowBend = lElbowBend,
            uniformR = uniformR, uniformG = uniformG, uniformB = uniformB,
            vestR = vestR, vestG = vestG, vestB = vestB,
            skinR = skinR, skinG = skinG, skinB = skinB,
            leatherR = leatherR, leatherG = leatherG, leatherB = leatherB,
            weaponCategory = null,
            camoRgb = camoRgb,
            camoAccentRgb = camoAccentRgb,
            isMeleeActive = false,
            isExecution = false,
            muzzleFlashTimer = 0f
        )

        // Right Human Arm + Authentic Military Weapon / Combat Knife
        drawHumanArm(
            vpMatrix = vpMatrix,
            side = 1f,
            shoulderPitch = rShoulderPitch,
            shoulderYaw = if (isMeleeActive) -10f else -14f,
            elbowBend = rElbowBend,
            uniformR = uniformR, uniformG = uniformG, uniformB = uniformB,
            vestR = vestR, vestG = vestG, vestB = vestB,
            skinR = skinR, skinG = skinG, skinB = skinB,
            leatherR = leatherR, leatherG = leatherG, leatherB = leatherB,
            weaponCategory = weaponCategory,
            camoRgb = camoRgb,
            camoAccentRgb = camoAccentRgb,
            isMeleeActive = isMeleeActive,
            isExecution = executionTimer > 0f,
            muzzleFlashTimer = muzzleFlashTimer
        )

        xf.pop() // end chest center
        xf.pop() // end torso
        xf.pop() // end pelvis
    }

    private fun drawHumanLeg(
        vpMatrix: FloatArray,
        hipX: Float,
        thighPitch: Float,
        kneeBend: Float,
        uniformR: Float, uniformG: Float, uniformB: Float,
        vestR: Float, vestG: Float, vestB: Float,
        leatherR: Float, leatherG: Float, leatherB: Float,
        hasHolster: Boolean
    ) {
        xf.push()
        xf.translate(hipX, -0.05f, 0f)
        xf.rotateX(thighPitch)

        // Smooth hip-to-thigh anatomical blend
        xf.drawPart(
            shader, vpMatrix, meshes.smoothSphere, 0.175f, 0.175f, 0.175f,
            uniformR, uniformG, uniformB, 1f, 0f, 8, 0.02f, 0.85f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.5f, uvScaleY = 1.5f, texBlend = 0.84f
        )

        // Sculpted muscular thigh in ripstop cargo trousers
        xf.push()
        xf.translate(0f, -0.21f, 0f)
        xf.drawPart(
            shader, vpMatrix, meshes.anatomicalLimb, 0.24f, 0.44f, 0.25f,
            uniformR, uniformG, uniformB, 1f, 0f, 8, 0.02f, 0.85f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2.0f, uvScaleY = 2.2f, texBlend = 0.86f
        )
        // Drop-leg Kydex pistol holster & thigh strap on right leg
        if (hasHolster) {
            xf.push(); xf.translate(0.11f, 0.02f, -0.01f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.065f, 0.18f, 0.12f, 0.16f, 0.17f, 0.16f, 1f, 0f, 4, 0.25f, 0.52f, textures = textures)
            xf.pop()
        }
        xf.pop()

        // Knee Joint + Contoured Soft Tactical Knee Pad
        xf.push()
        xf.translate(0f, -0.42f, 0f)
        xf.drawPart(
            shader, vpMatrix, meshes.smoothSphere, 0.155f, 0.155f, 0.16f,
            uniformR * 0.92f, uniformG * 0.92f, uniformB * 0.92f, 1f, 0f, 8, 0.02f, 0.85f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.4f, uvScaleY = 1.4f, texBlend = 0.82f
        )
        // Curved molded knee pad cap
        xf.push(); xf.translate(0f, 0.01f, -0.088f)
        xf.drawPart(
            shader, vpMatrix, meshes.pauldron, 0.135f, 0.145f, 0.08f,
            vestR * 0.65f, vestG * 0.65f, vestB * 0.65f, 1f, 0f, 4, 0.14f, 0.55f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.2f, uvScaleY = 1.2f, texBlend = 0.78f
        )
        xf.pop()

        // Lower Leg Flexion
        xf.rotateX(-kneeBend)

        // Sculpted Calf / BDU Trouser Shin tucked into combat boot
        xf.push()
        xf.translate(0f, -0.20f, 0.01f)
        xf.drawPart(
            shader, vpMatrix, meshes.anatomicalLimb, 0.195f, 0.42f, 0.205f,
            uniformR * 0.94f, uniformG * 0.94f, uniformB * 0.94f, 1f, 0f, 8, 0.02f, 0.86f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.8f, uvScaleY = 2.0f, texBlend = 0.86f
        )
        xf.pop()

        // Sculpted Rounded Leather Tactical Combat Boot
        xf.push()
        xf.translate(0f, -0.415f, -0.045f)
        xf.rotateX(kneeBend * 0.52f)
        xf.drawPart(
            shader, vpMatrix, meshes.combatBoot, 0.19f, 0.145f, 0.31f,
            leatherR, leatherG, leatherB, 1f, 0f, 4, 0.12f, 0.58f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.5f, uvScaleY = 1.5f, texBlend = 0.65f
        )
        xf.pop()

        xf.pop() // end knee
        xf.pop() // end hip
    }

    private fun drawHumanArm(
        vpMatrix: FloatArray,
        side: Float,
        shoulderPitch: Float,
        shoulderYaw: Float,
        elbowBend: Float,
        uniformR: Float, uniformG: Float, uniformB: Float,
        vestR: Float, vestG: Float, vestB: Float,
        skinR: Float, skinG: Float, skinB: Float,
        leatherR: Float, leatherG: Float, leatherB: Float,
        weaponCategory: WeaponCategory?,
        camoRgb: FloatArray,
        camoAccentRgb: FloatArray,
        isMeleeActive: Boolean,
        isExecution: Boolean,
        muzzleFlashTimer: Float
    ) {
        xf.push()
        xf.translate(side * 0.305f, 0.19f, 0.005f)

        // Smooth human deltoid shoulder in combat shirt (NO giant robot pauldrons!)
        xf.drawPart(
            shader, vpMatrix, meshes.smoothSphere, 0.185f, 0.185f, 0.185f,
            uniformR * 1.04f, uniformG * 1.04f, uniformB * 1.04f, 1f, 0f, 8, 0.02f, 0.85f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.6f, uvScaleY = 1.6f, texBlend = 0.85f
        )
        // Subtle curved Kevlar shoulder brassard pad strapped to upper arm
        xf.push()
        xf.translate(side * 0.055f, -0.02f, 0f)
        xf.rotateZ(side * -14f)
        xf.drawPart(
            shader, vpMatrix, meshes.pauldron, 0.155f, 0.16f, 0.185f,
            vestR * 0.92f, vestG * 0.92f, vestB * 0.92f, 1f, 0f, 4, 0.18f, 0.66f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.4f, uvScaleY = 1.4f, texBlend = 0.85f
        )
        xf.pop()

        xf.rotateY(shoulderYaw)
        xf.rotateX(shoulderPitch)

        // Upper Arm Bicep (Rolled-up BDU Sleeve)
        xf.push()
        xf.translate(0f, -0.155f, 0f)
        xf.drawPart(
            shader, vpMatrix, meshes.anatomicalLimb, 0.175f, 0.31f, 0.18f,
            uniformR, uniformG, uniformB, 1f, 0f, 8, 0.02f, 0.85f,
            textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.8f, uvScaleY = 1.8f, texBlend = 0.86f
        )
        // Rolled sleeve cuff fold
        xf.push(); xf.translate(0f, -0.105f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.145f, 0.042f, 0.145f, uniformR * 0.88f, uniformG * 0.88f, uniformB * 0.88f, 1f, 0f, 8, 0.02f, 0.88f, textures = textures)
        xf.pop()
        xf.pop()

        // Elbow Joint & Muscular Exposed Human Forearm (Dermal SSS!)
        xf.push()
        xf.translate(0f, -0.305f, 0f)
        xf.drawPart(
            shader, vpMatrix, meshes.smoothSphere, 0.125f, 0.125f, 0.125f,
            skinR * 0.95f, skinG * 0.95f, skinB * 0.95f, 1f, 0f, 7, 0f, 0.48f,
            textures = textures, texSlot = TextureManager.TEX_HUMAN_SKIN,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.2f, uvScaleY = 1.2f, texBlend = 0.65f
        )
        xf.rotateX(elbowBend)

        // Muscular Human Forearm (real human skin, tapered to wrist!)
        xf.push()
        xf.translate(0f, -0.145f, 0f)
        xf.drawPart(
            shader, vpMatrix, meshes.anatomicalLimb, 0.145f, 0.29f, 0.148f,
            skinR, skinG, skinB, 1f, 0f, 7, 0f, 0.46f,
            textures = textures, texSlot = TextureManager.TEX_HUMAN_SKIN,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.5f, uvScaleY = 1.8f, texBlend = 0.68f
        )
        // Rugged field watch on left wrist
        if (side < 0f) {
            xf.push(); xf.translate(0f, -0.095f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.108f, 0.036f, 0.108f, 0.12f, 0.13f, 0.12f, 1f, 0f, 4, 0.45f, 0.40f, textures = textures)
            xf.pop()
        }
        xf.pop()

        // Leather Tactical Combat Glove & Hand
        xf.push()
        xf.translate(0f, -0.30f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.105f, 0.115f, 0.12f, leatherR, leatherG, leatherB, 1f, 0f, 4, 0.14f, 0.62f, textures = textures)

        // Equipped Combat Knife (Melee/Execution) OR Realistic Military Firearm
        if (isMeleeActive) {
            xf.push()
            xf.translate(0f, -0.04f, -0.10f)
            xf.rotateX(-90f)
            // Knurled combat knife handle
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.045f, 0.16f, 0.045f, 0.14f, 0.14f, 0.13f, 1f, 0f, 4, 0.25f, 0.68f, textures = textures)
            // Steel Bowie tactical combat blade (brushed steel glint, not cartoon neon!)
            val bladeLen = if (isExecution) 0.68f else 0.52f
            xf.translate(0f, bladeLen * 0.56f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.04f, bladeLen, 0.10f, 0.72f, 0.76f, 0.80f, 1f, 0.08f, 4, 0.92f, 0.18f, clearcoat = 0.5f, textures = textures)
            xf.pop()
        } else if (weaponCategory != null) {
            xf.push()
            xf.rotateX(-(shoulderPitch + elbowBend) + 3f)
            xf.rotateY(-shoulderYaw)
            xf.translate(-0.04f, 0.02f, -0.22f)
            drawAuthenticMilitaryWeapon(vpMatrix, weaponCategory, camoRgb, camoAccentRgb, muzzleFlashTimer)
            xf.pop()
        }

        xf.pop() // end hand
        xf.pop() // end elbow
        xf.pop() // end shoulder
    }

    private fun drawAuthenticMilitaryWeapon(
        vpMatrix: FloatArray,
        category: WeaponCategory,
        camo: FloatArray,
        accent: FloatArray,
        muzzleFlashTimer: Float
    ) {
        val bodyR = (0.18f + camo[0] * 0.35f).coerceIn(0.14f, 0.48f)
        val bodyG = (0.19f + camo[1] * 0.35f).coerceIn(0.15f, 0.48f)
        val bodyB = (0.20f + camo[2] * 0.32f).coerceIn(0.15f, 0.46f)
        val steelR = 0.16f; val steelG = 0.17f; val steelB = 0.19f
        var muzzleZ = -0.58f

        when (category) {
            WeaponCategory.PISTOL -> {
                muzzleZ = -0.32f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.055f, 0.09f, 0.34f, bodyR, bodyG, bodyB, 1f, 0f, 4, 0.78f, 0.32f, textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR, texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.5f, uvScaleY = 1.5f)
                xf.push(); xf.translate(0f, -0.075f, 0.08f); xf.rotateX(16f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.048f, 0.13f, 0.075f, 0.12f, 0.12f, 0.13f, 1f, 0f, 8, 0.12f, 0.74f, textures = textures)
                xf.pop()
            }
            WeaponCategory.ASSAULT_RIFLE -> {
                muzzleZ = -0.68f
                // Upper & lower machined receiver + polymer buttstock
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.095f, 0.14f, 0.76f, bodyR, bodyG, bodyB, 1f, 0f, 4, 0.72f, 0.36f, textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR, texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2f, uvScaleY = 1.2f)
                // Rifled steel barrel + flash hider
                xf.push(); xf.translate(0f, 0.025f, -0.46f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.042f, 0.38f, 0.042f, steelR, steelG, steelB, 1f, 0f, 4, 0.88f, 0.26f, textures = textures)
                xf.pop()
                // Contoured tactical stock resting at shoulder
                xf.push(); xf.translate(0f, -0.02f, 0.42f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.075f, 0.13f, 0.24f, 0.14f, 0.15f, 0.14f, 1f, 0f, 4, 0.18f, 0.65f, textures = textures)
                xf.pop()
                // Curved STANAG rifle magazine
                xf.push(); xf.translate(0f, -0.13f, -0.04f); xf.rotateX(-14f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.058f, 0.20f, 0.095f, steelR, steelG, steelB, 1f, 0f, 4, 0.78f, 0.34f, textures = textures)
                xf.pop()
                // Top EOTech/ACOG tactical optic sight
                xf.push(); xf.translate(0f, 0.095f, 0.02f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.062f, 0.062f, 0.17f, steelR, steelG, steelB, 1f, 0f, 4, 0.80f, 0.30f, textures = textures)
                xf.pop()
            }
            WeaponCategory.SHOTGUN -> {
                muzzleZ = -0.62f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.105f, 0.135f, 0.68f, bodyR, bodyG, bodyB, 1f, 0f, 4, 0.74f, 0.36f, textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR, texMode = ShaderProgram.TEX_MODE_MESH_UV)
                xf.push(); xf.translate(0f, 0.03f, -0.44f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.062f, 0.38f, 0.062f, steelR, steelG, steelB, 1f, 0f, 4, 0.88f, 0.25f, textures = textures)
                xf.pop()
                // Ribbed tactical pump forend
                xf.push(); xf.translate(0f, -0.04f, -0.24f)
                xf.drawPart(shader, vpMatrix, meshes.capsule, 0.105f, 0.09f, 0.26f, 0.18f, 0.15f, 0.12f, 1f, 0f, 8, 0.12f, 0.72f, textures = textures)
                xf.pop()
            }
            WeaponCategory.SNIPER -> {
                muzzleZ = -0.94f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.088f, 0.125f, 0.82f, bodyR, bodyG, bodyB, 1f, 0f, 4, 0.76f, 0.34f, textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR, texMode = ShaderProgram.TEX_MODE_MESH_UV)
                xf.push(); xf.translate(0f, 0.025f, -0.62f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.042f, 0.62f, 0.042f, steelR, steelG, steelB, 1f, 0f, 4, 0.90f, 0.22f, textures = textures)
                xf.pop()
                // Telescopic precision sniper scope with subtle optical glass sheen
                xf.push(); xf.translate(0f, 0.115f, -0.05f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.072f, 0.42f, 0.072f, 0.14f, 0.15f, 0.16f, 1f, 0f, 4, 0.84f, 0.26f, textures = textures)
                xf.pop()
                xf.push(); xf.translate(0f, 0.115f, -0.265f)
                xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.058f, 0.058f, 0.025f, 0.16f, 0.42f, 0.56f, 1f, 0.18f, 4, 0.5f, 0.08f, clearcoat = 1.0f, textures = textures)
                xf.pop()
            }
            WeaponCategory.HEAVY_MG -> {
                muzzleZ = -0.80f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.16f, 0.18f, 0.76f, bodyR, bodyG, bodyB, 1f, 0f, 4, 0.78f, 0.34f, textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR, texMode = ShaderProgram.TEX_MODE_MESH_UV)
                xf.push(); xf.translate(0f, -0.01f, -0.52f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.11f, 0.48f, 0.11f, steelR, steelG, steelB, 1f, 0f, 4, 0.90f, 0.24f, textures = textures)
                xf.pop()
                xf.push(); xf.translate(0.11f, -0.09f, -0.04f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.17f, 0.18f, 0.17f, 0.24f, 0.26f, 0.20f, 1f, 0f, 4, 0.65f, 0.42f, textures = textures)
                xf.pop()
            }
            WeaponCategory.EXPLOSIVE -> {
                muzzleZ = -0.70f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.13f, 0.15f, 0.74f, bodyR, bodyG, bodyB, 1f, 0f, 4, 0.76f, 0.36f, textures = textures)
                xf.push(); xf.translate(0f, -0.03f, -0.08f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.22f, 0.22f, 0.22f, 0.22f, 0.24f, 0.20f, 1f, 0f, 4, 0.80f, 0.32f, textures = textures)
                xf.pop()
                xf.push(); xf.translate(0f, 0.03f, -0.45f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.105f, 0.42f, 0.105f, steelR, steelG, steelB, 1f, 0f, 4, 0.86f, 0.28f, textures = textures)
                xf.pop()
            }
            WeaponCategory.EXPERIMENTAL -> {
                muzzleZ = -0.74f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.13f, 0.16f, 0.80f, bodyR, bodyG, bodyB, 1f, 0f, 4, 0.82f, 0.28f, textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR, texMode = ShaderProgram.TEX_MODE_MESH_UV)
                for (side in listOf(-1f, 1f)) {
                    xf.push(); xf.translate(side * 0.06f, 0.02f, -0.45f)
                    xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.038f, 0.085f, 0.46f, steelR, steelG, steelB, 1f, 0f, 4, 0.90f, 0.20f, textures = textures)
                    xf.pop()
                }
                xf.push(); xf.translate(0f, 0.02f, -0.34f)
                xf.drawPart(shader, vpMatrix, meshes.capsule, 0.055f, 0.055f, 0.44f, accent[0], accent[1], accent[2], 1f, 0.72f, 6, 0.85f, 0.12f, textures = textures)
                xf.pop()
            }
        }

        if (muzzleFlashTimer > 0f) {
            xf.push()
            xf.translate(0f, 0.025f, muzzleZ - 0.12f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.30f, 0.30f, 0.42f, 1.0f, 0.82f, 0.32f, 0.90f, 1.0f, 6, 0.2f, 0.1f, textures = textures)
            xf.pop()
        }
    }

    fun drawDetailedTurret(vpMatrix: FloatArray, t: TurretEntity, drawShadow: Boolean) {
        if (drawShadow) {
            xf.resetIdentity()
            xf.translate(t.x, 0.022f, t.z)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 1.25f, 0.015f, 1.25f, 0.02f, 0.02f, 0.03f, 0.50f, 0f, 0, 0f, 0.92f, textures = textures)
        }
        xf.resetIdentity()
        xf.translate(t.x, 0f, t.z)

        // Heavy military steel tripod legs
        for (i in 0 until 3) {
            xf.push()
            xf.rotateY(i * 120f)
            xf.translate(0f, 0.36f, -0.25f)
            xf.rotateX(32f)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.09f, 0.86f, 0.09f, 0.22f, 0.24f, 0.22f, 1f, 0f, 4, 0.80f, 0.35f, textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR, texMode = ShaderProgram.TEX_MODE_MESH_UV)
            xf.pop()
        }
        // Central azimuth pedestal
        xf.push(); xf.translate(0f, 0.72f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.38f, 0.30f, 0.38f, 0.20f, 0.22f, 0.20f, 1f, 0f, 4, 0.82f, 0.32f, textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR, texMode = ShaderProgram.TEX_MODE_MESH_UV)
        xf.pop()

        // Rotating olive-drab military M240 remote sentry weapon station
        xf.push()
        xf.translate(0f, 1.08f, 0f)
        xf.rotateY(-t.yawDeg)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.56f, 0.36f, 0.68f, 0.36f, 0.38f, 0.30f, 1f, 0f, 4, 0.65f, 0.40f, textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR, texMode = ShaderProgram.TEX_MODE_MESH_UV)
        xf.push(); xf.translate(0.34f, -0.02f, 0.04f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.20f, 0.28f, 0.26f, 0.28f, 0.30f, 0.22f, 1f, 0f, 4, 0.65f, 0.42f, textures = textures)
        xf.pop()
        for (side in listOf(-0.10f, 0.10f)) {
            xf.push()
            xf.translate(side, -0.01f, -0.60f)
            xf.rotateX(90f)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.075f, 0.74f, 0.075f, 0.14f, 0.15f, 0.17f, 1f, 0f, 4, 0.90f, 0.24f, textures = textures)
            xf.pop()
        }
        // Thermal optical targeting pod
        xf.push(); xf.translate(0f, 0.24f, -0.14f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.20f, 0.13f, 0.20f, 0.18f, 0.20f, 0.18f, 1f, 0f, 4, 0.75f, 0.34f, textures = textures)
        xf.translate(0f, 0f, -0.105f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.08f, 0.08f, 0.04f, 0.18f, 0.88f, 0.46f, 1f, 0.85f, 6, 0.90f, 0.10f, textures = textures)
        xf.pop()
        if (t.muzzleFlashTimer > 0f) {
            xf.push(); xf.translate(0f, -0.01f, -1.04f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.30f, 0.30f, 0.36f, 1.0f, 0.80f, 0.26f, 0.90f, 1.0f, 6, 0.2f, 0.1f, textures = textures)
            xf.pop()
        }
        xf.pop()
    }
}
