package com.example.engine

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.data.WeaponCategory
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hierarchical 3D transform stack + high-detail Gears-of-War-style heavy soldier,
 * weapon, and sentry turret renderer shared between live TPS gameplay and the
 * 360-degree Customization Showcase.
 */
class MatrixTransformStack {
    private val stack = Array(16) { FloatArray(16) }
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
        metallic: Float = 0.78f,
        roughness: Float = 0.28f,
        aoStrength: Float = 0.90f,
        subsurface: Float = -1f,
        clearcoat: Float = -1f
    ) {
        val resolvedSubsurface = if (subsurface >= 0f) subsurface else when (patternMode) {
            5 -> 0.45f // Organic Abyssal chitin carapace
            else -> 0.0f
        }
        val resolvedClearcoat = if (clearcoat >= 0f) clearcoat else when (patternMode) {
            6 -> 1.0f  // Optical visor glass / glowing tactical LED cell
            5 -> 0.68f // Moist organic Abyssal exoskeleton
            4 -> 0.24f // Brushed heavy titanium/steel COG armor plating
            else -> 0.04f // Matte ballistic kevlar undersuit / fabric pouches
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

class SoldierCharacterRenderer(
    private val shader: ShaderProgram,
    private val meshes: MeshLibrary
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
        drawShadow: Boolean = true
    ) {
        // Ground contact shadow ellipse
        if (drawShadow) {
            xf.resetIdentity()
            xf.translate(x, y + 0.025f, z)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 1.15f, 0.02f, 1.15f, 0.02f, 0.03f, 0.04f, 0.56f, 0f, 0, 0f, 0.9f)
        }

        val moving = animState == PlayerAnimState.WALK || animState == PlayerAnimState.RUN ||
            animState == PlayerAnimState.SPRINT || animState == PlayerAnimState.COVER_MOVE
        val stridePhase = if (moving) sin(animTime) else 0f
        val strideCos = if (moving) cos(animTime) else 0f
        val strideAmp = when (animState) {
            PlayerAnimState.SPRINT -> 36f
            PlayerAnimState.RUN -> 26f
            PlayerAnimState.WALK, PlayerAnimState.COVER_MOVE -> 18f
            else -> 0f
        }

        val crouchDrop = when (animState) {
            PlayerAnimState.CROUCH, PlayerAnimState.COVER_IDLE, PlayerAnimState.COVER_MOVE -> -0.34f
            PlayerAnimState.ROLL -> -0.52f
            PlayerAnimState.DOWNED -> -0.62f
            PlayerAnimState.DEAD -> -0.86f
            else -> 0f
        }
        val bob = if (moving) abs(stridePhase) * 0.075f else sin(animTime * 2.1f) * 0.014f
        val leanSide = if (animState == PlayerAnimState.COVER_PEEK_SIDE) 0.34f else 0f
        val torsoPitch = when {
            animState == PlayerAnimState.SPRINT -> -18f
            animState == PlayerAnimState.ROLL -> -62f
            animState == PlayerAnimState.VAULT -> -26f
            animState == PlayerAnimState.CROUCH || animState == PlayerAnimState.COVER_IDLE || animState == PlayerAnimState.COVER_MOVE -> -20f
            animState == PlayerAnimState.DOWNED -> -14f
            isAiming -> -6f
            else -> -3f
        }
        val torsoTwist = when {
            meleeTimer > 0f || executionTimer > 0f -> -32f
            isAiming -> 10f
            else -> 4f
        }

        val undersuitR = armorRgb[0] * 0.36f
        val undersuitG = armorRgb[1] * 0.38f
        val undersuitB = armorRgb[2] * 0.42f
        val darkSteelR = armorRgb[0] * 0.62f
        val darkSteelG = armorRgb[1] * 0.64f
        val darkSteelB = armorRgb[2] * 0.68f

        xf.resetIdentity()
        xf.translate(x, y, z)
        xf.rotateY(-yawDeg)
        if (leanSide != 0f) xf.translate(leanSide, 0f, 0f)
        if (animState == PlayerAnimState.DEAD) {
            xf.translate(0f, 0.22f, 0f)
            xf.rotateX(84f)
        }

        // === PELVIS / WAIST RIG (Root Joint) ===
        val hipY = 0.88f + crouchDrop + bob
        xf.push()
        xf.translate(0f, hipY, 0f)

        // Heavy octagonal pelvic armor & codpiece
        xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 0.44f, 0.22f, 0.34f, darkSteelR, darkSteelG, darkSteelB, 1f, 0f, 4, 0.78f, 0.32f)
        xf.push()
        xf.translate(0f, -0.05f, -0.15f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.18f, 0.20f, 0.10f, armorRgb[0], armorRgb[1], armorRgb[2], 1f, 0f, 4, 0.82f, 0.28f)
        xf.pop()

        // Tactical utility belt + 4 beveled ammo/grenade pouches
        xf.push()
        xf.translate(0f, 0.09f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.48f, 0.09f, 0.36f, 0.13f, 0.14f, 0.16f, 1f, 0f, 0, 0.25f, 0.68f)
        // Belt buckle accent
        xf.push(); xf.translate(0f, 0f, -0.185f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.12f, 0.08f, 0.04f, accentRgb[0], accentRgb[1], accentRgb[2], 1f, 0.1f, 4, 0.85f, 0.24f)
        xf.pop()
        // Side & rear tactical pouches
        for (side in listOf(-1f, 1f)) {
            xf.push(); xf.translate(side * 0.23f, -0.02f, -0.05f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.09f, 0.14f, 0.12f, 0.18f, 0.19f, 0.17f, 1f, 0f, 0, 0.18f, 0.75f)
            xf.pop()
            xf.push(); xf.translate(side * 0.15f, -0.02f, 0.17f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.11f, 0.13f, 0.08f, 0.16f, 0.17f, 0.18f, 1f, 0f, 0, 0.22f, 0.72f)
            xf.pop()
        }
        xf.pop()

        // === ARTICULATED LEGS (Hip -> Thigh -> Knee -> Shin Greave -> Heavy Boot) ===
        val leftThighPitch = when {
            animState == PlayerAnimState.DOWNED -> -68f
            animState == PlayerAnimState.CROUCH || animState == PlayerAnimState.COVER_IDLE -> -46f
            animState == PlayerAnimState.VAULT -> -52f
            else -> stridePhase * strideAmp
        }
        val rightThighPitch = when {
            animState == PlayerAnimState.DOWNED -> -18f
            animState == PlayerAnimState.CROUCH || animState == PlayerAnimState.COVER_IDLE -> -22f
            animState == PlayerAnimState.VAULT -> 28f
            else -> -stridePhase * strideAmp
        }
        val leftKneeBend = when {
            animState == PlayerAnimState.DOWNED -> 78f
            animState == PlayerAnimState.CROUCH || animState == PlayerAnimState.COVER_IDLE -> 64f
            else -> ((-strideCos).coerceAtLeast(0f) * 34f + 8f)
        }
        val rightKneeBend = when {
            animState == PlayerAnimState.DOWNED -> 90f
            animState == PlayerAnimState.CROUCH || animState == PlayerAnimState.COVER_IDLE -> 54f
            else -> ((strideCos).coerceAtLeast(0f) * 34f + 8f)
        }

        drawArticulatedLeg(vpMatrix, -0.165f, leftThighPitch, leftKneeBend, armorRgb, accentRgb, undersuitR, undersuitG, undersuitB, darkSteelR, darkSteelG, darkSteelB, hasHolster = false)
        drawArticulatedLeg(vpMatrix, 0.165f, rightThighPitch, rightKneeBend, armorRgb, accentRgb, undersuitR, undersuitG, undersuitB, darkSteelR, darkSteelG, darkSteelB, hasHolster = true)

        // === HEAVY ARMORED TORSO (Gears-of-War V-Taper Cuirass + LED Cells + Backpack) ===
        xf.push()
        xf.translate(0f, 0.14f, 0f)
        xf.rotateX(torsoPitch)
        xf.rotateY(torsoTwist)

        // Sculpted V-taper ballistic cuirass
        xf.push()
        xf.translate(0f, 0.28f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.taperedChest, 0.64f, 0.56f, 0.44f, armorRgb[0], armorRgb[1], armorRgb[2], 1f, 0f, 4, 0.80f, 0.30f)

        // Layered front pectoral beveled armor plates (Left & Right)
        for (side in listOf(-1f, 1f)) {
            xf.push()
            xf.translate(side * 0.135f, 0.06f, -0.20f)
            xf.rotateY(side * -14f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.23f, 0.24f, 0.08f, armorRgb[0] * 1.08f, armorRgb[1] * 1.08f, armorRgb[2] * 1.08f, 1f, 0f, 4, 0.84f, 0.26f)
            xf.pop()
        }

        // Front central sternum armored badge + glowing tactical LED chest chevron
        xf.push()
        xf.translate(0f, 0.08f, -0.24f)
        xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 0.14f, 0.15f, 0.06f, darkSteelR, darkSteelG, darkSteelB, 1f, 0f, 4, 0.86f, 0.25f)
        xf.translate(0f, 0f, -0.025f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.075f, 0.075f, 0.03f, ledRgb[0], ledRgb[1], ledRgb[2], 1f, 1.0f, 6, 0.9f, 0.12f)
        xf.pop()

        // Armored collar gorget with twin collar LED indicator strips (Gears signature!)
        xf.push()
        xf.translate(0f, 0.28f, 0.01f)
        xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 0.36f, 0.10f, 0.34f, darkSteelR, darkSteelG, darkSteelB, 1f, 0f, 4, 0.82f, 0.28f)
        for (side in listOf(-1f, 1f)) {
            xf.push()
            xf.translate(side * 0.14f, 0.03f, -0.14f)
            xf.rotateY(side * -24f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.08f, 0.035f, 0.04f, ledRgb[0], ledRgb[1], ledRgb[2], 1f, 1.0f, 6, 0.9f, 0.12f)
            xf.pop()
        }
        xf.pop()

        // === DETAILED BACKPACK & DORSAL LED SPINE (Hero View in Over-the-Shoulder TPS!) ===
        xf.push()
        xf.translate(0f, 0.04f, 0.24f)
        // Main milled armored pack body
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.40f, 0.44f, 0.18f, darkSteelR, darkSteelG, darkSteelB, 1f, 0f, 4, 0.82f, 0.30f)
        // Upper thruster / vent hood
        xf.push(); xf.translate(0f, 0.18f, 0.03f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.32f, 0.13f, 0.15f, accentRgb[0] * 0.8f, accentRgb[1] * 0.8f, accentRgb[2] * 0.8f, 1f, 0.05f, 4, 0.85f, 0.25f)
        xf.pop()
        // Iconic dual glowing vertical COG energy strips on back armor!
        for (side in listOf(-1f, 1f)) {
            xf.push()
            xf.translate(side * 0.11f, -0.02f, 0.095f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.042f, 0.28f, 0.03f, ledRgb[0], ledRgb[1], ledRgb[2], 1f, 1.0f, 6, 0.92f, 0.10f)
            xf.pop()
        }
        // Central dorsal circular core cell
        xf.push(); xf.translate(0f, 0.02f, 0.098f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.11f, 0.11f, 0.05f, ledRgb[0], ledRgb[1], ledRgb[2], 1f, 1.0f, 6, 0.9f, 0.10f)
        xf.pop()
        // Cabo Reyes distinct tall tactical squad radio antenna + medic cross cell
        if (isReconMedic) {
            xf.push()
            xf.translate(-0.18f, 0.36f, 0.04f)
            xf.rotateZ(8f)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.022f, 0.44f, 0.022f, 0.22f, 0.26f, 0.32f, 1f, 0f, 4, 0.85f, 0.28f)
            xf.translate(0f, 0.23f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.055f, 0.055f, 0.055f, 0.20f, 0.96f, 0.72f, 1f, 1.0f, 6, 0.9f, 0.10f)
            xf.pop()
        }
        xf.pop() // end backpack

        // === SCULPTED HEAD & TACTICAL COMBAT HELMET ===
        xf.push()
        xf.translate(0f, 0.36f, 0f)
        // Armored neck seal
        xf.drawPart(shader, vpMatrix, meshes.capsule, 0.16f, 0.16f, 0.16f, undersuitR, undersuitG, undersuitB, 1f, 0f, 0, 0.20f, 0.72f)
        xf.translate(0f, 0.14f, -0.01f)
        xf.rotateY(-torsoTwist * 0.65f) // Head keeps looking forward along aim!
        // Domed sculpted helmet shell
        xf.drawPart(shader, vpMatrix, meshes.helmetDome, 0.36f, 0.36f, 0.39f, armorRgb[0] * 1.06f, armorRgb[1] * 1.06f, armorRgb[2] * 1.06f, 1f, 0f, 4, 0.82f, 0.26f)
        // Top armored ridge crest
        xf.push(); xf.translate(0f, 0.165f, 0.01f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.09f, 0.06f, 0.29f, accentRgb[0] * 0.9f, accentRgb[1] * 0.9f, accentRgb[2] * 0.9f, 1f, 0.05f, 4, 0.85f, 0.24f)
        xf.pop()
        // Cheek/respirator armored jaw plates
        for (side in listOf(-1f, 1f)) {
            xf.push()
            xf.translate(side * 0.135f, -0.055f, -0.10f)
            xf.rotateY(side * -22f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.09f, 0.11f, 0.14f, darkSteelR, darkSteelG, darkSteelB, 1f, 0f, 4, 0.82f, 0.28f)
            xf.pop()
        }
        // Optical glowing helmet visor (front -Z)
        if (isReconMedic) {
            // Dual-slit glowing recon visor for Cabo Reyes
            for (side in listOf(-1f, 1f)) {
                xf.push()
                xf.translate(side * 0.065f, 0.015f, -0.175f)
                xf.rotateY(side * -16f)
                xf.rotateZ(side * -8f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.11f, 0.052f, 0.04f, visorRgb[0], visorRgb[1], visorRgb[2], 1f, 1.0f, 6, 0.95f, 0.08f)
                xf.pop()
            }
        } else {
            // Iconic wide armored Varga combat visor
            xf.push()
            xf.translate(0f, 0.018f, -0.178f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.24f, 0.088f, 0.05f, visorRgb[0], visorRgb[1], visorRgb[2], 1f, 1.0f, 6, 0.95f, 0.08f)
            xf.pop()
        }
        // Tactical helmet rangefinder module on left temple
        xf.push()
        xf.translate(-0.175f, 0.05f, -0.03f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.05f, 0.09f, 0.11f, darkSteelR, darkSteelG, darkSteelB, 1f, 0f, 4, 0.8f, 0.3f)
        xf.translate(0f, 0.02f, -0.06f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.032f, 0.032f, 0.032f, ledRgb[0], ledRgb[1], ledRgb[2], 1f, 1.0f, 6, 0.9f, 0.1f)
        xf.pop()
        xf.pop() // end head

        // === MASSIVE GEARS-STYLE LAYERED SHOULDER PAULDRONS & ARTICULATED ARMS ===
        val isMeleeActive = meleeTimer > 0f || executionTimer > 0f
        val rShoulderPitch = when {
            isMeleeActive -> 74f
            isAiming -> 68f + recoilOffset * 6f
            animState == PlayerAnimState.SPRINT -> 22f - stridePhase * 28f
            else -> 44f + recoilOffset * 5f
        }
        val rElbowBend = when {
            isMeleeActive -> 20f
            isAiming -> 28f
            else -> 42f
        }
        val lShoulderPitch = when {
            isMeleeActive -> -18f
            isAiming -> 64f + recoilOffset * 5f
            animState == PlayerAnimState.SPRINT -> 24f + stridePhase * 28f
            else -> 48f
        }
        val lElbowBend = when {
            isMeleeActive -> 45f
            isAiming -> 48f
            else -> 58f
        }

        // Left Shoulder & Arm (with wrist tactical display LED)
        drawArticulatedArm(
            vpMatrix = vpMatrix,
            side = -1f,
            shoulderPitch = lShoulderPitch,
            shoulderYaw = if (isAiming || !isMeleeActive) 26f else -10f,
            elbowBend = lElbowBend,
            armorRgb = armorRgb,
            accentRgb = accentRgb,
            ledRgb = ledRgb,
            undersuitR = undersuitR, undersuitG = undersuitG, undersuitB = undersuitB,
            darkSteelR = darkSteelR, darkSteelG = darkSteelG, darkSteelB = darkSteelB,
            weaponCategory = null,
            camoRgb = camoRgb,
            camoAccentRgb = camoAccentRgb,
            isMeleeActive = false,
            isExecution = false,
            muzzleFlashTimer = 0f
        )

        // Right Shoulder, Arm & Equipped Multi-Part 3D Weapon / Energy Blade
        drawArticulatedArm(
            vpMatrix = vpMatrix,
            side = 1f,
            shoulderPitch = rShoulderPitch,
            shoulderYaw = if (isMeleeActive) -12f else -14f,
            elbowBend = rElbowBend,
            armorRgb = armorRgb,
            accentRgb = accentRgb,
            ledRgb = ledRgb,
            undersuitR = undersuitR, undersuitG = undersuitG, undersuitB = undersuitB,
            darkSteelR = darkSteelR, darkSteelG = darkSteelG, darkSteelB = darkSteelB,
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

    private fun drawArticulatedLeg(
        vpMatrix: FloatArray,
        hipX: Float,
        thighPitch: Float,
        kneeBend: Float,
        armorRgb: FloatArray,
        accentRgb: FloatArray,
        undersuitR: Float, undersuitG: Float, undersuitB: Float,
        darkSteelR: Float, darkSteelG: Float, darkSteelB: Float,
        hasHolster: Boolean
    ) {
        xf.push()
        xf.translate(hipX, -0.06f, 0f)
        xf.rotateX(thighPitch)

        // Hip joint ball
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.17f, 0.17f, 0.17f, undersuitR, undersuitG, undersuitB, 1f, 0f, 0, 0.25f, 0.7f)

        // Muscular armored thigh
        xf.push()
        xf.translate(0f, -0.20f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.capsule, 0.22f, 0.42f, 0.24f, undersuitR * 1.15f, undersuitG * 1.15f, undersuitB * 1.15f, 1f, 0f, 0, 0.30f, 0.65f)
        // Outer & front chamfered thigh armor plates
        xf.push(); xf.translate(0f, 0.01f, -0.06f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.23f, 0.32f, 0.16f, armorRgb[0] * 0.92f, armorRgb[1] * 0.92f, armorRgb[2] * 0.92f, 1f, 0f, 4, 0.78f, 0.32f)
        xf.pop()
        if (hasHolster) {
            xf.push(); xf.translate(0.125f, 0.02f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.07f, 0.20f, 0.13f, 0.14f, 0.15f, 0.16f, 1f, 0f, 4, 0.55f, 0.45f)
            xf.pop()
        }
        xf.pop()

        // Knee joint & Heavy Octagonal Knee Pad -> Lower Leg
        xf.push()
        xf.translate(0f, -0.40f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.16f, 0.16f, 0.16f, darkSteelR, darkSteelG, darkSteelB, 1f, 0f, 4, 0.75f, 0.35f)
        xf.push(); xf.translate(0f, 0.01f, -0.115f)
        xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 0.18f, 0.18f, 0.09f, accentRgb[0] * 0.92f, accentRgb[1] * 0.92f, accentRgb[2] * 0.92f, 1f, 0.04f, 4, 0.85f, 0.25f)
        xf.pop()

        // Knee flexion rotation for shin & boot
        xf.rotateX(-kneeBend)

        // Heavy armored shin greave (Gears bulky lower leg armor!)
        xf.push()
        xf.translate(0f, -0.20f, 0.01f)
        xf.drawPart(shader, vpMatrix, meshes.capsule, 0.19f, 0.40f, 0.21f, darkSteelR, darkSteelG, darkSteelB, 1f, 0f, 4, 0.72f, 0.35f)
        xf.push(); xf.translate(0f, -0.02f, -0.055f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.22f, 0.34f, 0.17f, armorRgb[0], armorRgb[1], armorRgb[2], 1f, 0f, 4, 0.82f, 0.28f)
        xf.pop()
        xf.pop()

        // Heavy Armored Combat Boot (Ankle + Beveled Toe Cap + Sole)
        xf.push()
        xf.translate(0f, -0.41f, -0.05f)
        xf.rotateX(kneeBend * 0.55f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.22f, 0.13f, 0.34f, darkSteelR * 0.9f, darkSteelG * 0.9f, darkSteelB * 0.9f, 1f, 0f, 4, 0.75f, 0.34f)
        xf.push(); xf.translate(0f, -0.01f, -0.11f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.21f, 0.10f, 0.14f, accentRgb[0] * 0.7f, accentRgb[1] * 0.7f, accentRgb[2] * 0.7f, 1f, 0f, 4, 0.85f, 0.26f)
        xf.pop()
        xf.pop()

        xf.pop() // end knee
        xf.pop() // end hip
    }

    private fun drawArticulatedArm(
        vpMatrix: FloatArray,
        side: Float,
        shoulderPitch: Float,
        shoulderYaw: Float,
        elbowBend: Float,
        armorRgb: FloatArray,
        accentRgb: FloatArray,
        ledRgb: FloatArray,
        undersuitR: Float, undersuitG: Float, undersuitB: Float,
        darkSteelR: Float, darkSteelG: Float, darkSteelB: Float,
        weaponCategory: WeaponCategory?,
        camoRgb: FloatArray,
        camoAccentRgb: FloatArray,
        isMeleeActive: Boolean,
        isExecution: Boolean,
        muzzleFlashTimer: Float
    ) {
        xf.push()
        xf.translate(side * 0.37f, 0.18f, 0.01f)

        // Massive Domed Layered Gears Shoulder Pauldron (angled outward!)
        xf.push()
        xf.translate(side * 0.04f, 0.04f, 0f)
        xf.rotateZ(side * -18f)
        xf.drawPart(shader, vpMatrix, meshes.pauldron, 0.34f, 0.30f, 0.38f, armorRgb[0] * 1.04f, armorRgb[1] * 1.04f, armorRgb[2] * 1.04f, 1f, 0f, 4, 0.85f, 0.25f)
        // Secondary lower layered pauldron trim flange
        xf.push(); xf.translate(side * 0.06f, -0.09f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.24f, 0.08f, 0.34f, accentRgb[0], accentRgb[1], accentRgb[2], 1f, 0.06f, 4, 0.86f, 0.24f)
        xf.pop()
        // Glowing shoulder tactical LED strip
        xf.push(); xf.translate(side * 0.145f, 0.01f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.03f, 0.04f, 0.18f, ledRgb[0], ledRgb[1], ledRgb[2], 1f, 1.0f, 6, 0.9f, 0.10f)
        xf.pop()
        xf.pop()

        // Shoulder Ball + Articulated Upper Arm
        xf.rotateY(shoulderYaw)
        xf.rotateX(shoulderPitch)

        xf.push()
        xf.translate(0f, -0.16f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.capsule, 0.18f, 0.32f, 0.19f, undersuitR, undersuitG, undersuitB, 1f, 0f, 0, 0.28f, 0.68f)
        // Bicep guard plate
        xf.push(); xf.translate(side * 0.045f, -0.02f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.13f, 0.20f, 0.18f, darkSteelR, darkSteelG, darkSteelB, 1f, 0f, 4, 0.80f, 0.30f)
        xf.pop()
        xf.pop()

        // Elbow Joint & Heavy Armored Forearm Gauntlet
        xf.push()
        xf.translate(0f, -0.32f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.15f, 0.15f, 0.15f, darkSteelR, darkSteelG, darkSteelB, 1f, 0f, 4, 0.78f, 0.32f)
        xf.rotateX(elbowBend)

        // Heavy beveled forearm gauntlet
        xf.push()
        xf.translate(0f, -0.15f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.19f, 0.30f, 0.20f, armorRgb[0], armorRgb[1], armorRgb[2], 1f, 0f, 4, 0.84f, 0.26f)
        // Wrist tactical holo-LED bar on left forearm
        if (side < 0f) {
            xf.push(); xf.translate(-0.095f, -0.02f, -0.02f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.03f, 0.13f, 0.08f, ledRgb[0], ledRgb[1], ledRgb[2], 1f, 1.0f, 6, 0.9f, 0.1f)
            xf.pop()
        }
        xf.pop()

        // Armored Glove / Hand
        xf.push()
        xf.translate(0f, -0.32f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.13f, 0.13f, 0.15f, 0.14f, 0.15f, 0.17f, 1f, 0f, 4, 0.55f, 0.48f)

        // Equipped Weapon OR Glowing Tactical Energy Blade on Right Hand
        if (isMeleeActive) {
            xf.push()
            xf.translate(0f, -0.04f, -0.10f)
            xf.rotateX(-90f)
            // Gauntlet emitter housing
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.14f, 0.20f, 0.14f, darkSteelR, darkSteelG, darkSteelB, 1f, 0.1f, 4, 0.88f, 0.22f)
            // Blazing golden energy blade
            val bladeLen = if (isExecution) 1.25f else 0.92f
            xf.translate(0f, bladeLen * 0.52f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.hornSpike, 0.11f, bladeLen, 0.22f, 1.0f, 0.72f, 0.16f, 0.96f, 1.0f, 6, 0.95f, 0.08f)
            xf.pop()
        } else if (weaponCategory != null) {
            xf.push()
            // Align weapon barrel forward along soldier's -Z aim axis
            xf.rotateX(-(shoulderPitch + elbowBend) + 4f)
            xf.rotateY(-shoulderYaw)
            xf.translate(-0.04f, 0.02f, -0.22f)
            drawDetailedWeapon(vpMatrix, weaponCategory, camoRgb, camoAccentRgb, muzzleFlashTimer)
            xf.pop()
        }

        xf.pop() // end hand
        xf.pop() // end elbow
        xf.pop() // end shoulder
    }

    private fun drawDetailedWeapon(
        vpMatrix: FloatArray,
        category: WeaponCategory,
        camo: FloatArray,
        accent: FloatArray,
        muzzleFlashTimer: Float
    ) {
        val gunmetalR = camo[0] * 0.65f
        val gunmetalG = camo[1] * 0.65f
        val gunmetalB = camo[2] * 0.68f
        var muzzleZ = -0.58f

        when (category) {
            WeaponCategory.PISTOL -> {
                muzzleZ = -0.34f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.075f, 0.11f, 0.38f, camo[0], camo[1], camo[2], 1f, 0f, 4, 0.86f, 0.25f)
                xf.push(); xf.translate(0f, -0.09f, 0.08f); xf.rotateX(16f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.065f, 0.14f, 0.09f, 0.14f, 0.15f, 0.17f, 1f, 0f, 0, 0.3f, 0.7f)
                xf.pop()
                xf.push(); xf.translate(0f, -0.04f, -0.16f)
                xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.035f, 0.035f, 0.035f, 0.98f, 0.22f, 0.16f, 1f, 1.0f, 6, 0.9f, 0.1f)
                xf.pop()
            }
            WeaponCategory.ASSAULT_RIFLE -> {
                // Lancer-inspired heavy military rifle with under-barrel bayonet rail & holo-sight!
                muzzleZ = -0.68f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.13f, 0.18f, 0.86f, camo[0], camo[1], camo[2], 1f, 0f, 4, 0.85f, 0.28f)
                // Ventilated barrel shroud + muzzle brake
                xf.push(); xf.translate(0f, 0.03f, -0.48f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.065f, 0.34f, 0.065f, gunmetalR, gunmetalG, gunmetalB, 1f, 0f, 4, 0.9f, 0.22f)
                xf.pop()
                // Under-barrel serrated tactical bayonet rail
                xf.push(); xf.translate(0f, -0.09f, -0.26f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.055f, 0.08f, 0.36f, accent[0], accent[1], accent[2], 1f, 0.12f, 4, 0.90f, 0.20f)
                xf.pop()
                // Curved magazine
                xf.push(); xf.translate(0f, -0.14f, -0.05f); xf.rotateX(-14f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.075f, 0.20f, 0.11f, gunmetalR, gunmetalG, gunmetalB, 1f, 0f, 4, 0.80f, 0.32f)
                xf.pop()
                // Top holographic reflex sight with glowing cyan optic
                xf.push(); xf.translate(0f, 0.12f, 0.04f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.08f, 0.07f, 0.18f, gunmetalR, gunmetalG, gunmetalB, 1f, 0f, 4, 0.85f, 0.26f)
                xf.translate(0f, 0.01f, -0.095f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.055f, 0.045f, 0.02f, 0.22f, 0.88f, 1.0f, 1f, 1.0f, 6, 0.95f, 0.08f)
                xf.pop()
            }
            WeaponCategory.SHOTGUN -> {
                muzzleZ = -0.62f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.14f, 0.17f, 0.74f, camo[0], camo[1], camo[2], 1f, 0f, 4, 0.84f, 0.28f)
                // Twin heavy barrels
                xf.push(); xf.translate(0f, 0.04f, -0.44f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.085f, 0.36f, 0.085f, gunmetalR, gunmetalG, gunmetalB, 1f, 0f, 4, 0.9f, 0.22f)
                xf.pop()
                // Heavy pump forend
                xf.push(); xf.translate(0f, -0.06f, -0.26f)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.16f, 0.10f, 0.28f, accent[0], accent[1], accent[2], 1f, 0.08f, 4, 0.78f, 0.32f)
                xf.pop()
            }
            WeaponCategory.SNIPER -> {
                muzzleZ = -0.94f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.11f, 0.15f, 0.84f, camo[0], camo[1], camo[2], 1f, 0f, 4, 0.86f, 0.26f)
                // Long precision fluted barrel + muzzle brake
                xf.push(); xf.translate(0f, 0.03f, -0.64f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.055f, 0.58f, 0.055f, gunmetalR, gunmetalG, gunmetalB, 1f, 0f, 4, 0.92f, 0.20f)
                xf.pop()
                // Large telescopic optical scope + glowing cyan objective lens
                xf.push(); xf.translate(0f, 0.14f, -0.06f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.095f, 0.42f, 0.095f, accent[0], accent[1], accent[2], 1f, 0.1f, 4, 0.88f, 0.22f)
                xf.pop()
                xf.push(); xf.translate(0f, 0.14f, -0.28f)
                xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.075f, 0.075f, 0.04f, 0.22f, 0.92f, 1.0f, 1f, 1.0f, 6, 0.95f, 0.08f)
                xf.pop()
            }
            WeaponCategory.HEAVY_MG -> {
                muzzleZ = -0.82f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.22f, 0.24f, 0.80f, camo[0], camo[1], camo[2], 1f, 0f, 4, 0.85f, 0.28f)
                // Rotary heavy barrel assembly
                xf.push(); xf.translate(0f, -0.02f, -0.56f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.17f, 0.50f, 0.17f, gunmetalR, gunmetalG, gunmetalB, 1f, 0f, 4, 0.92f, 0.20f)
                xf.pop()
                // Side drum magazine with glowing ammo strip
                xf.push(); xf.translate(0.14f, -0.10f, -0.05f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.20f, 0.22f, 0.20f, accent[0], accent[1], accent[2], 1f, 0.08f, 4, 0.84f, 0.28f)
                xf.pop()
            }
            WeaponCategory.EXPLOSIVE -> {
                muzzleZ = -0.72f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.16f, 0.18f, 0.78f, camo[0], camo[1], camo[2], 1f, 0f, 4, 0.84f, 0.28f)
                // Revolving 6-shot grenade cylinder drum
                xf.push(); xf.translate(0f, -0.04f, -0.08f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.27f, 0.26f, 0.27f, accent[0], accent[1], accent[2], 1f, 0.12f, 4, 0.86f, 0.26f)
                xf.pop()
                // Wide launcher bore tube
                xf.push(); xf.translate(0f, 0.04f, -0.48f); xf.rotateX(90f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.13f, 0.42f, 0.13f, gunmetalR, gunmetalG, gunmetalB, 1f, 0f, 4, 0.88f, 0.24f)
                xf.pop()
            }
            WeaponCategory.EXPERIMENTAL -> {
                muzzleZ = -0.76f
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.17f, 0.20f, 0.84f, camo[0], camo[1], camo[2], 1f, 0.06f, 4, 0.88f, 0.22f)
                // Split plasma accelerator rails + glowing plasma core coil!
                for (side in listOf(-1f, 1f)) {
                    xf.push(); xf.translate(side * 0.075f, 0.02f, -0.48f)
                    xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.045f, 0.10f, 0.48f, gunmetalR, gunmetalG, gunmetalB, 1f, 0f, 4, 0.92f, 0.18f)
                    xf.pop()
                }
                xf.push(); xf.translate(0f, 0.02f, -0.34f)
                xf.drawPart(shader, vpMatrix, meshes.capsule, 0.08f, 0.08f, 0.56f, 0.18f, 0.95f, 1.0f, 1f, 1.0f, 6, 0.95f, 0.08f)
                xf.pop()
            }
        }

        if (muzzleFlashTimer > 0f) {
            xf.push()
            xf.translate(0f, 0.03f, muzzleZ - 0.12f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.34f, 0.34f, 0.44f, 1.0f, 0.84f, 0.34f, 0.92f, 1.0f, 6, 0.5f, 0.1f)
            xf.pop()
        }
    }

    fun drawDetailedTurret(vpMatrix: FloatArray, t: TurretEntity, drawShadow: Boolean) {
        if (drawShadow) {
            xf.resetIdentity()
            xf.translate(t.x, 0.025f, t.z)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 1.35f, 0.02f, 1.35f, 0.02f, 0.03f, 0.04f, 0.52f, 0f, 0, 0f, 0.9f)
        }
        xf.resetIdentity()
        xf.translate(t.x, 0f, t.z)

        // 3 Splayed Armored Tripod Legs
        for (i in 0 until 3) {
            xf.push()
            xf.rotateY(i * 120f)
            xf.translate(0f, 0.36f, -0.26f)
            xf.rotateX(34f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.14f, 0.86f, 0.14f, 0.24f, 0.27f, 0.31f, 1f, 0f, 4, 0.82f, 0.30f)
            xf.pop()
        }
        // Central Armored Pedestal Collar
        xf.push(); xf.translate(0f, 0.72f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 0.54f, 0.32f, 0.54f, 0.20f, 0.23f, 0.28f, 1f, 0f, 4, 0.85f, 0.28f)
        xf.pop()

        // Rotating Turret Gun Head
        xf.push()
        xf.translate(0f, 1.12f, 0f)
        xf.rotateY(-t.yawDeg)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.64f, 0.42f, 0.74f, 0.88f, 0.58f, 0.16f, 1f, 0.08f, 4, 0.85f, 0.26f)
        // Side ammo drum
        xf.push(); xf.translate(0.38f, -0.02f, 0.04f)
        xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.22f, 0.32f, 0.28f, 0.22f, 0.25f, 0.30f, 1f, 0f, 4, 0.82f, 0.30f)
        xf.pop()
        // Twin heavy rotary barrels
        for (side in listOf(-0.12f, 0.12f)) {
            xf.push()
            xf.translate(side, -0.02f, -0.64f)
            xf.rotateX(90f)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.095f, 0.78f, 0.095f, 0.16f, 0.18f, 0.22f, 1f, 0f, 4, 0.92f, 0.20f)
            xf.pop()
        }
        // Targeting sensor visor + green status beacon
        xf.push(); xf.translate(0f, 0.26f, -0.14f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.24f, 0.14f, 0.22f, 0.18f, 0.21f, 0.25f, 1f, 0f, 4, 0.85f, 0.26f)
        xf.translate(0f, 0f, -0.12f)
        xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.11f, 0.11f, 0.06f, 0.20f, 0.96f, 0.52f, 1f, 1.0f, 6, 0.95f, 0.08f)
        xf.pop()
        if (t.muzzleFlashTimer > 0f) {
            xf.push(); xf.translate(0f, -0.02f, -1.12f)
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.34f, 0.34f, 0.38f, 1.0f, 0.80f, 0.26f, 0.92f, 1.0f, 6, 0.5f, 0.1f)
            xf.pop()
        }
        xf.pop()
    }
}
