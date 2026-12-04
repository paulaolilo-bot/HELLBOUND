package com.example.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.EnemyClass
import com.example.data.WeaponCategory
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class GameGLRenderer(
    private val engine: GameEngine,
    private val onHudSnapshot: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private val shader = ShaderProgram()
    private val meshes = MeshLibrary()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var surfaceWidth = 1280
    private var surfaceHeight = 720
    private var lastFrameNanos = 0L
    private var hudEmitAccum = 0f
    private var fpsFrameCount = 0
    private var fpsTimer = 0f
    private var currentFps = 60

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val sky = engine.level.chapter.biome.skyRgb
        GLES30.glClearColor(sky[0], sky[1], sky[2], 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        shader.compile()
        meshes.init()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        // Frame-pacing optimization for 30 FPS low-power mode
        val targetFps = engine.settings.targetFps
        if (targetFps <= 30) {
            val minFrameMs = 33L
            val elapsedMs = (dt * 1000f).toLong()
            if (elapsedMs < minFrameMs) {
                try { Thread.sleep(minFrameMs - elapsedMs) } catch (_: InterruptedException) {}
            }
        }

        fpsFrameCount++
        fpsTimer += dt
        if (fpsTimer >= 0.5f) {
            currentFps = (fpsFrameCount / fpsTimer).toInt().coerceIn(1, 120)
            fpsFrameCount = 0
            fpsTimer = 0f
        }

        engine.update(dt, currentFps)

        hudEmitAccum += dt
        if (hudEmitAccum >= 0.045f) {
            hudEmitAccum = 0f
            onHudSnapshot(engine.buildHudSnapshot())
        }

        renderScene()
    }

    private fun renderScene() {
        val biome = engine.level.chapter.biome
        val quality = engine.settings.graphicsQuality

        GLES30.glClearColor(biome.skyRgb[0], biome.skyRgb[1], biome.skyRgb[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        shader.use()

        val aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, engine.camFovDeg, aspect, 0.15f, quality.drawDistance)
        Matrix.setLookAtM(
            viewMatrix, 0,
            engine.camEye.x, engine.camEye.y, engine.camEye.z,
            engine.camTarget.x, engine.camTarget.y, engine.camTarget.z,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES30.glUniform3f(shader.uLightDir, 0.45f, 0.82f, 0.35f)
        GLES30.glUniform3f(shader.uCameraPos, engine.camEye.x, engine.camEye.y, engine.camEye.z)
        GLES30.glUniform3f(shader.uFogColor, biome.fogRgb[0], biome.fogRgb[1], biome.fogRgb[2])
        GLES30.glUniform1f(shader.uFogDensity, biome.fogDensity)

        if (quality.enableSecondaryLight || engine.dynamicLightColor[0] > 0.01f || engine.dynamicLightColor[2] > 0.01f) {
            GLES30.glUniform3f(shader.uPointLightPos, engine.dynamicLightPos.x, engine.dynamicLightPos.y, engine.dynamicLightPos.z)
            GLES30.glUniform3f(shader.uPointLightColor, engine.dynamicLightColor[0], engine.dynamicLightColor[1], engine.dynamicLightColor[2])
        } else {
            GLES30.glUniform3f(shader.uPointLightPos, 0f, 10f, 0f)
            GLES30.glUniform3f(shader.uPointLightColor, 0f, 0f, 0f)
        }

        // 1. Ground floor plane with procedural tactical tile detail
        drawMesh(
            mesh = meshes.groundPlane,
            x = 0f, y = 0f, z = 0f,
            sx = engine.level.arenaHalfX * 2.15f, sy = 1f, sz = engine.level.arenaHalfZ * 2.15f,
            rotY = 0f,
            r = biome.floorRgb[0], g = biome.floorRgb[1], b = biome.floorRgb[2], a = 1f,
            emissive = 0f,
            patternMode = 1
        )

        // 2. World blocks (walls, cover barriers, pillars, lava rifts, barrels, terminals, ammo/med stations)
        val pulse = 0.72f + 0.28f * sin(System.nanoTime() / 220_000_000.0).toFloat()
        for (blk in engine.level.blocks) {
            if (blk.destroyed) continue
            val mesh = when (blk.style) {
                BlockStyle.PILLAR, BlockStyle.EXPLOSIVE_BARREL -> meshes.cylinder
                else -> meshes.cube
            }
            val pattern = when (blk.style) {
                BlockStyle.LOW_COVER, BlockStyle.HIGH_COVER, BlockStyle.WALL -> 2
                BlockStyle.RIFT_LAVA -> 3
                else -> 0
            }
            val em = when {
                blk.interacted -> 0.08f
                blk.style == BlockStyle.TERMINAL || blk.style == BlockStyle.EXTRACTION_BEACON -> blk.emissive * pulse
                else -> blk.emissive
            }
            drawMesh(
                mesh = mesh,
                x = blk.cx, y = blk.cy, z = blk.cz,
                sx = blk.halfX * 2f, sy = blk.halfY * 2f, sz = blk.halfZ * 2f,
                rotY = 0f,
                r = blk.colorRgb[0], g = blk.colorRgb[1], b = blk.colorRgb[2], a = 1f,
                emissive = em,
                patternMode = pattern
            )
            // Hologram beacon beam above interactive objective terminals
            if ((blk.style == BlockStyle.TERMINAL || blk.style == BlockStyle.EXTRACTION_BEACON) && !blk.interacted) {
                drawMesh(
                    meshes.cylinder,
                    blk.cx, 3.6f, blk.cz,
                    0.22f, 5.2f, 0.22f, 0f,
                    blk.colorRgb[0], blk.colorRgb[1], blk.colorRgb[2], 0.34f,
                    emissive = 0.95f, patternMode = 0
                )
            }
        }

        // 3. Cover snap floor indicator ring when near usable cover
        val snap = engine.nearbyCoverCandidate
        if (snap != null && !engine.player.inCover) {
            drawMesh(
                meshes.cylinder,
                snap.snapX, 0.04f, snap.snapZ,
                0.85f, 0.04f, 0.85f, 0f,
                0.22f, 0.78f, 0.98f, 0.65f,
                emissive = 0.9f, patternMode = 0
            )
        }

        // 4. Articulated 3D Soldier (Protagonist Sgt. Lucas Varga)
        drawPlayerSoldier(quality.enableShadows)

        // 5. Articulated 3D Enemies & Colosso Boss
        for (e in engine.enemies) {
            if (!e.alive) continue
            drawEnemy(e, quality.enableShadows)
        }

        // 6. Projectiles (Grenades, Plasma Bolts, Acid Mortars)
        for (p in engine.projectiles) {
            drawMesh(
                meshes.octaSphere,
                p.x, p.y, p.z,
                p.scale * 2f, p.scale * 2f, p.scale * 2f, 0f,
                p.colorRgb[0], p.colorRgb[1], p.colorRgb[2], 1f,
                emissive = 0.95f, patternMode = 0
            )
        }

        // 7. Bullet & Plasma Tracers
        for (t in engine.tracers) {
            val mid = (t.start + t.end) * 0.5f
            val diff = t.end - t.start
            val len = diff.length().coerceAtLeast(0.1f)
            val yaw = Math3D.yawDegFromDir(diff.x, diff.z)
            drawMesh(
                meshes.cube,
                mid.x, mid.y, mid.z,
                0.06f, 0.06f, len,
                yaw,
                t.colorRgb[0], t.colorRgb[1], t.colorRgb[2], 0.85f,
                emissive = 1.0f, patternMode = 0
            )
        }

        // 8. Combat Particles (Sparks, Explosions, Smoke)
        for (p in engine.particles) {
            val alpha = (p.lifeSec / p.maxLifeSec).coerceIn(0f, 1f)
            drawMesh(
                meshes.cube,
                p.x, p.y, p.z,
                p.size, p.size, p.size, 0f,
                p.colorRgb[0], p.colorRgb[1], p.colorRgb[2], alpha,
                emissive = 0.85f, patternMode = 0
            )
        }
    }

    private fun drawPlayerSoldier(drawShadow: Boolean) {
        val p = engine.player
        val armor = engine.armorCosmetic.primaryRgb
        val accent = engine.armorCosmetic.accentRgb
        val visor = engine.visorCosmetic.primaryRgb
        val camo = engine.weaponCamoCosmetic.primaryRgb
        val camoAccent = engine.weaponCamoCosmetic.accentRgb

        if (drawShadow) {
            drawMesh(meshes.cylinder, p.x, 0.02f, p.z, 1.05f, 0.02f, 1.05f, 0f, 0.03f, 0.04f, 0.05f, 0.52f, 0f, 0)
        }

        val yaw = p.facingYawDeg
        val crouchDrop = when (p.animState) {
            PlayerAnimState.CROUCH, PlayerAnimState.COVER_IDLE, PlayerAnimState.COVER_MOVE -> -0.44f
            PlayerAnimState.ROLL -> -0.58f
            PlayerAnimState.DEAD -> -0.95f
            else -> 0f
        }
        val stride = if (p.animState == PlayerAnimState.WALK || p.animState == PlayerAnimState.RUN ||
            p.animState == PlayerAnimState.SPRINT || p.animState == PlayerAnimState.COVER_MOVE
        ) sin(p.animTime) * 0.24f else 0f

        val yawRad = Math.toRadians(yaw.toDouble())
        val fwdX = sin(yawRad).toFloat(); val fwdZ = -cos(yawRad).toFloat()
        val rightX = cos(yawRad).toFloat(); val rightZ = sin(yawRad).toFloat()

        val leanOffset = if (p.animState == PlayerAnimState.COVER_PEEK_SIDE) 0.35f else 0f
        val bx = p.x + rightX * leanOffset
        val bz = p.z + rightZ * leanOffset
        val bob = abs(stride) * 0.14f

        // Legs
        drawMesh(meshes.cube, bx - rightX * 0.16f + fwdX * stride, 0.42f + crouchDrop * 0.45f, bz - rightZ * 0.16f + fwdZ * stride, 0.22f, 0.78f, 0.24f, yaw, armor[0] * 0.8f, armor[1] * 0.8f, armor[2] * 0.8f, 1f, 0f, 0)
        drawMesh(meshes.cube, bx + rightX * 0.16f - fwdX * stride, 0.42f + crouchDrop * 0.45f, bz + rightZ * 0.16f - fwdZ * stride, 0.22f, 0.78f, 0.24f, yaw, armor[0] * 0.8f, armor[1] * 0.8f, armor[2] * 0.8f, 1f, 0f, 0)

        // Heavy Armored Torso + Tactical Backpack
        val torsoY = 1.08f + crouchDrop + bob
        drawMesh(meshes.cube, bx, torsoY, bz, 0.56f, 0.66f, 0.36f, yaw, armor[0], armor[1], armor[2], 1f, 0f, 0)
        drawMesh(meshes.cube, bx - fwdX * 0.24f, torsoY + 0.04f, bz - fwdZ * 0.24f, 0.38f, 0.48f, 0.18f, yaw, accent[0] * 0.65f, accent[1] * 0.65f, accent[2] * 0.65f, 1f, 0.15f, 0)

        // Broad Shoulder Pauldrons (Gears silhouette!)
        drawMesh(meshes.cube, bx - rightX * 0.36f, torsoY + 0.22f, bz - rightZ * 0.36f, 0.24f, 0.26f, 0.32f, yaw, accent[0], accent[1], accent[2], 1f, 0.05f, 0)
        drawMesh(meshes.cube, bx + rightX * 0.36f, torsoY + 0.22f, bz + rightZ * 0.36f, 0.24f, 0.26f, 0.32f, yaw, accent[0], accent[1], accent[2], 1f, 0.05f, 0)

        // Helmet & Glowing Tactical Visor
        val headY = torsoY + 0.52f
        drawMesh(meshes.cube, bx, headY, bz, 0.34f, 0.34f, 0.36f, yaw, armor[0] * 1.1f, armor[1] * 1.1f, armor[2] * 1.1f, 1f, 0f, 0)
        drawMesh(meshes.cube, bx + fwdX * 0.16f, headY + 0.02f, bz + fwdZ * 0.16f, 0.26f, 0.12f, 0.08f, yaw, visor[0], visor[1], visor[2], 1f, 0.95f, 0)

        // Equipped 3D Weapon Mesh (distinct silhouette per all 7 categories!)
        val wPosX = bx + rightX * 0.34f + fwdX * 0.42f
        val wPosY = torsoY + 0.06f
        val wPosZ = bz + rightZ * 0.34f + fwdZ * 0.42f
        when (engine.activeWeapon.spec.category) {
            WeaponCategory.PISTOL -> {
                drawMesh(meshes.cube, wPosX, wPosY, wPosZ, 0.09f, 0.14f, 0.42f, yaw, camo[0], camo[1], camo[2], 1f, 0f, 0)
            }
            WeaponCategory.SHOTGUN -> {
                drawMesh(meshes.cube, wPosX, wPosY, wPosZ + fwdZ * 0.15f, 0.14f, 0.18f, 0.85f, yaw, camo[0], camo[1], camo[2], 1f, 0f, 0)
                drawMesh(meshes.cube, wPosX, wPosY - 0.05f, wPosZ + fwdZ * 0.22f, 0.16f, 0.10f, 0.35f, yaw, camoAccent[0], camoAccent[1], camoAccent[2], 1f, 0.1f, 0)
            }
            WeaponCategory.SNIPER -> {
                drawMesh(meshes.cube, wPosX + fwdX * 0.25f, wPosY, wPosZ + fwdZ * 0.25f, 0.10f, 0.15f, 1.35f, yaw, camo[0], camo[1], camo[2], 1f, 0f, 0)
                drawMesh(meshes.cylinder, wPosX + fwdX * 0.12f, wPosY + 0.12f, wPosZ + fwdZ * 0.12f, 0.08f, 0.35f, 0.08f, yaw, camoAccent[0], camoAccent[1], camoAccent[2], 1f, 0.25f, 0)
            }
            WeaponCategory.HEAVY_MG -> {
                drawMesh(meshes.cube, wPosX + fwdX * 0.18f, wPosY - 0.06f, wPosZ + fwdZ * 0.18f, 0.24f, 0.24f, 1.15f, yaw, camo[0], camo[1], camo[2], 1f, 0f, 0)
                drawMesh(meshes.cylinder, wPosX + fwdX * 0.42f, wPosY - 0.06f, wPosZ + fwdZ * 0.42f, 0.18f, 0.55f, 0.18f, yaw, camoAccent[0], camoAccent[1], camoAccent[2], 1f, 0.15f, 0)
            }
            WeaponCategory.EXPLOSIVE -> {
                drawMesh(meshes.cylinder, wPosX + fwdX * 0.12f, wPosY, wPosZ + fwdZ * 0.12f, 0.28f, 0.32f, 0.28f, yaw, camoAccent[0], camoAccent[1], camoAccent[2], 1f, 0.15f, 0)
                drawMesh(meshes.cube, wPosX + fwdX * 0.25f, wPosY + 0.04f, wPosZ + fwdZ * 0.25f, 0.16f, 0.18f, 0.92f, yaw, camo[0], camo[1], camo[2], 1f, 0f, 0)
            }
            WeaponCategory.EXPERIMENTAL -> {
                drawMesh(meshes.cube, wPosX + fwdX * 0.18f, wPosY, wPosZ + fwdZ * 0.18f, 0.18f, 0.22f, 1.05f, yaw, camo[0], camo[1], camo[2], 1f, 0.1f, 0)
                drawMesh(meshes.cube, wPosX + fwdX * 0.26f, wPosY + 0.04f, wPosZ + fwdZ * 0.26f, 0.20f, 0.08f, 0.65f, yaw, 0.18f, 0.92f, 1.0f, 1f, 0.95f, 0)
            }
            WeaponCategory.ASSAULT_RIFLE -> {
                drawMesh(meshes.cube, wPosX + fwdX * 0.16f, wPosY, wPosZ + fwdZ * 0.16f, 0.13f, 0.18f, 0.95f, yaw, camo[0], camo[1], camo[2], 1f, 0f, 0)
                drawMesh(meshes.cube, wPosX + fwdX * 0.12f, wPosY + 0.09f, wPosZ + fwdZ * 0.12f, 0.08f, 0.06f, 0.45f, yaw, camoAccent[0], camoAccent[1], camoAccent[2], 1f, 0.2f, 0)
            }
        }

        // Muzzle flash burst
        if (p.muzzleFlashTimer > 0f) {
            val mfX = wPosX + fwdX * 0.65f
            val mfZ = wPosZ + fwdZ * 0.65f
            drawMesh(meshes.octaSphere, mfX, wPosY, mfZ, 0.34f, 0.34f, 0.34f, yaw, 1.0f, 0.82f, 0.32f, 0.92f, 1.0f, 0)
        }
    }

    private fun drawEnemy(e: EnemyEntity, drawShadow: Boolean) {
        val flash = if (e.hitFlashTimer > 0f) 0.65f else 0f
        if (drawShadow) {
            val sr = e.radius * 2.1f
            drawMesh(meshes.cylinder, e.x, 0.02f, e.z, sr, 0.02f, sr, 0f, 0.03f, 0.03f, 0.04f, 0.5f, 0f, 0)
        }
        val bob = abs(sin(e.animTime)) * 0.12f
        val yawRad = Math.toRadians(e.yawDeg.toDouble())
        val fwdX = sin(yawRad).toFloat(); val fwdZ = -cos(yawRad).toFloat()
        val rightX = cos(yawRad).toFloat(); val rightZ = sin(yawRad).toFloat()

        when (e.archetype) {
            EnemyClass.SKITTERER -> {
                // Fast quadrupedal biomechanical rusher
                drawMesh(meshes.cube, e.x, 0.48f + bob, e.z, 0.72f, 0.42f, 1.05f, e.yawDeg, 0.34f + flash, 0.14f, 0.16f, 1f, flash, 0)
                drawMesh(meshes.octaSphere, e.x + fwdX * 0.45f, 0.62f + bob, e.z + fwdZ * 0.45f, 0.42f, 0.36f, 0.42f, e.yawDeg, 0.95f, 0.42f, 0.14f, 1f, 0.85f, 0)
            }
            EnemyClass.SPITTER -> {
                // Tactical ranged Abissal soldier
                drawMesh(meshes.cube, e.x, 0.95f + bob, e.z, 0.66f, 1.1f, 0.48f, e.yawDeg, 0.26f + flash, 0.24f, 0.30f, 1f, flash, 0)
                drawMesh(meshes.cube, e.x, 1.62f + bob, e.z, 0.40f, 0.38f, 0.42f, e.yawDeg, 0.38f + flash, 0.22f, 0.22f, 1f, 0.2f + flash, 0)
                drawMesh(meshes.cube, e.x + fwdX * 0.22f, 1.64f + bob, e.z + fwdZ * 0.22f, 0.28f, 0.10f, 0.10f, e.yawDeg, 1.0f, 0.28f, 0.14f, 1f, 0.95f, 0)
            }
            EnemyClass.JUGGERNAUT -> {
                // Hulking armored brute with heavy shoulder plates
                drawMesh(meshes.cube, e.x, 1.15f + bob, e.z, 1.28f, 1.45f, 0.95f, e.yawDeg, 0.24f + flash, 0.18f, 0.18f, 1f, flash, 0)
                drawMesh(meshes.cube, e.x - rightX * 0.72f, 1.65f + bob, e.z - rightZ * 0.72f, 0.48f, 0.58f, 0.68f, e.yawDeg, 0.45f + flash, 0.18f, 0.14f, 1f, 0.1f, 0)
                drawMesh(meshes.cube, e.x + rightX * 0.72f, 1.65f + bob, e.z + rightZ * 0.72f, 0.48f, 0.58f, 0.68f, e.yawDeg, 0.45f + flash, 0.18f, 0.14f, 1f, 0.1f, 0)
                drawMesh(meshes.cube, e.x, 2.15f + bob, e.z, 0.54f, 0.52f, 0.54f, e.yawDeg, 0.95f, 0.35f, 0.12f, 1f, 0.65f, 0)
            }
            EnemyClass.STALKER -> {
                // Sleek dark flanker with glowing cyan/violet eyes
                drawMesh(meshes.cube, e.x, 0.95f + bob, e.z, 0.48f, 1.25f, 0.38f, e.yawDeg, 0.10f + flash, 0.11f, 0.16f, 0.86f, flash, 0)
                drawMesh(meshes.octaSphere, e.x, 1.68f + bob, e.z, 0.38f, 0.38f, 0.42f, e.yawDeg, 0.68f, 0.22f, 0.98f, 0.95f, 0.90f, 0)
            }
            EnemyClass.ARTIFICER -> {
                // Bio-artillery creature with glowing acid dorsal sac
                drawMesh(meshes.cube, e.x, 0.98f + bob, e.z, 0.82f, 1.15f, 0.78f, e.yawDeg, 0.22f + flash, 0.30f, 0.22f, 1f, flash, 0)
                drawMesh(meshes.octaSphere, e.x - fwdX * 0.35f, 1.55f + bob, e.z - fwdZ * 0.35f, 0.76f, 0.72f, 0.76f, e.yawDeg, 0.30f, 0.96f, 0.25f, 1f, 0.88f, 0)
                drawMesh(meshes.cube, e.x + fwdX * 0.25f, 1.72f + bob, e.z + fwdZ * 0.25f, 0.42f, 0.38f, 0.42f, e.yawDeg, 0.28f + flash, 0.38f, 0.25f, 1f, 0.2f, 0)
            }
            EnemyClass.COLOSSUS_BOSS -> {
                // Towering multi-segment Titan Boss with pulsing exposed Core weak point!
                val pulse = 0.75f + 0.25f * sin(e.animTime * 2.2f)
                val coreColor = if (e.bossPhase == 3) floatArrayOf(0.22f, 0.95f, 1.0f) else floatArrayOf(1.0f, 0.26f, 0.10f)
                // Massive armored legs
                drawMesh(meshes.cube, e.x - rightX * 0.95f, 1.1f, e.z - rightZ * 0.95f, 0.85f, 2.2f, 1.0f, e.yawDeg, 0.22f + flash, 0.14f, 0.14f, 1f, flash, 0)
                drawMesh(meshes.cube, e.x + rightX * 0.95f, 1.1f, e.z + rightZ * 0.95f, 0.85f, 2.2f, 1.0f, e.yawDeg, 0.22f + flash, 0.14f, 0.14f, 1f, flash, 0)
                // Colossal armored chest & spines
                drawMesh(meshes.cube, e.x, 2.85f + bob, e.z, 2.6f, 2.15f, 1.85f, e.yawDeg, 0.26f + flash, 0.15f, 0.15f, 1f, flash, 0)
                // Exposed Glowing Weak-Point Core on Chest
                drawMesh(meshes.octaSphere, e.x + fwdX * 0.95f, 2.95f + bob, e.z + fwdZ * 0.95f, 1.05f * pulse, 1.05f * pulse, 0.75f, e.yawDeg, coreColor[0], coreColor[1], coreColor[2], 1f, 1.0f, 0)
                // Massive Seismic Arms
                val armSwing = sin(e.animTime * 1.4f) * 0.35f
                drawMesh(meshes.cube, e.x - rightX * 1.85f, 2.4f + armSwing, e.z - rightZ * 1.85f, 0.85f, 2.4f, 0.95f, e.yawDeg, 0.34f + flash, 0.16f, 0.14f, 1f, 0.15f, 0)
                drawMesh(meshes.cube, e.x + rightX * 1.85f, 2.4f - armSwing, e.z + rightZ * 1.85f, 0.85f, 2.4f, 0.95f, e.yawDeg, 0.34f + flash, 0.16f, 0.14f, 1f, 0.15f, 0)
                // Horned Crown Head
                drawMesh(meshes.cube, e.x, 4.35f + bob, e.z, 1.15f, 0.95f, 1.15f, e.yawDeg, 0.30f + flash, 0.14f, 0.14f, 1f, 0.2f, 0)
                drawMesh(meshes.cube, e.x + fwdX * 0.58f, 4.40f + bob, e.z + fwdZ * 0.58f, 0.82f, 0.24f, 0.20f, e.yawDeg, coreColor[0], coreColor[1], coreColor[2], 1f, 1.0f, 0)
            }
        }
    }

    private fun drawMesh(
        mesh: GlMesh,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rotY: Float,
        r: Float, g: Float, b: Float, a: Float,
        emissive: Float,
        patternMode: Int
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotY != 0f) {
            Matrix.rotateM(modelMatrix, 0, -rotY, 0f, 1f, 0f)
        }
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES30.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(shader.uColor, r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), a)
        GLES30.glUniform1f(shader.uEmissive, emissive)
        GLES30.glUniform1i(shader.uPatternMode, patternMode)
        mesh.draw()
    }
}
