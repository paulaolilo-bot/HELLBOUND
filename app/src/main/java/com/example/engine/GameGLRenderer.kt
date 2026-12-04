package com.example.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.WeaponCategory
import com.example.data.WeatherType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sin

class GameGLRenderer(
    private val engine: GameEngine,
    private val onHudSnapshot: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private val shader = ShaderProgram()
    private val meshes = MeshLibrary()
    private val soldierRenderer = SoldierCharacterRenderer(shader, meshes)
    private val enemyRenderer = EnemyCharacterRenderer(shader, meshes)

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
        GLES30.glUniform1f(shader.uTime, engine.elapsedSec)
        GLES30.glUniform1f(shader.uWetness, biome.wetness)
        GLES30.glUniform1f(shader.uFresnelStrength, if (quality.enableSecondaryLight) 0.56f else 0.24f)

        // Dynamic combat point light
        if (quality.enableSecondaryLight || engine.dynamicLightColor[0] > 0.01f || engine.dynamicLightColor[2] > 0.01f) {
            GLES30.glUniform3f(shader.uPointLightPos, engine.dynamicLightPos.x, engine.dynamicLightPos.y, engine.dynamicLightPos.z)
            GLES30.glUniform3f(shader.uPointLightColor, engine.dynamicLightColor[0], engine.dynamicLightColor[1], engine.dynamicLightColor[2])
        } else {
            GLES30.glUniform3f(shader.uPointLightPos, 0f, 10f, 0f)
            GLES30.glUniform3f(shader.uPointLightColor, 0f, 0f, 0f)
        }

        // Weapon-mounted tactical flashlight cone
        if (quality.enableSecondaryLight && !engine.player.dead) {
            val muzzle = engine.computeMuzzleWorldPos()
            val spotDir = Math3D.forwardFromYawPitch(engine.player.yawDeg, engine.player.pitchDeg)
            GLES30.glUniform3f(shader.uSpotPos, muzzle.x, muzzle.y, muzzle.z)
            GLES30.glUniform3f(shader.uSpotDir, spotDir.x, spotDir.y, spotDir.z)
            GLES30.glUniform3f(shader.uSpotColor, 0.90f, 0.94f, 1.0f)
        } else {
            GLES30.glUniform3f(shader.uSpotPos, 0f, 10f, 0f)
            GLES30.glUniform3f(shader.uSpotDir, 0f, -1f, 0f)
            GLES30.glUniform3f(shader.uSpotColor, 0f, 0f, 0f)
        }

        // 1. Wet/weathered tactical floor plane
        drawWorldMesh(
            mesh = meshes.groundPlane,
            x = 0f, y = 0f, z = 0f,
            sx = engine.level.arenaHalfX * 2.15f, sy = 1f, sz = engine.level.arenaHalfZ * 2.15f,
            rotY = 0f,
            r = biome.floorRgb[0], g = biome.floorRgb[1], b = biome.floorRgb[2], a = 1f,
            emissive = 0f, patternMode = 1, metallic = 0.14f, roughness = 0.56f
        )

        // 2. World blocks (walls, cover barriers, pillars, lava/psionic rifts, barrels, terminals, stations)
        val pulse = 0.72f + 0.28f * sin(engine.elapsedSec * 4.5f)
        for (blk in engine.level.blocks) {
            if (blk.destroyed) continue
            val mesh = when (blk.style) {
                BlockStyle.PILLAR, BlockStyle.EXPLOSIVE_BARREL -> meshes.cylinder
                BlockStyle.LOW_COVER, BlockStyle.AMMO_CACHE, BlockStyle.SUPPLY_CRATE, BlockStyle.MEDKIT_STATION -> meshes.beveledArmor
                else -> meshes.cube
            }
            val pattern = when (blk.style) {
                BlockStyle.LOW_COVER, BlockStyle.HIGH_COVER, BlockStyle.WALL -> 2
                BlockStyle.RIFT_LAVA -> 3
                BlockStyle.TERMINAL, BlockStyle.EXTRACTION_BEACON -> 6
                else -> 0
            }
            val em = when {
                blk.interacted -> 0.08f
                blk.style == BlockStyle.TERMINAL || blk.style == BlockStyle.EXTRACTION_BEACON -> blk.emissive * pulse
                else -> blk.emissive
            }
            drawWorldMesh(
                mesh = mesh,
                x = blk.cx, y = blk.cy, z = blk.cz,
                sx = blk.halfX * 2f, sy = blk.halfY * 2f, sz = blk.halfZ * 2f,
                rotY = 0f,
                r = blk.colorRgb[0], g = blk.colorRgb[1], b = blk.colorRgb[2], a = 1f,
                emissive = em, patternMode = pattern,
                metallic = if (blk.style == BlockStyle.LOW_COVER || blk.style == BlockStyle.EXPLOSIVE_BARREL) 0.42f else 0.16f,
                roughness = 0.52f
            )
            if ((blk.style == BlockStyle.TERMINAL || blk.style == BlockStyle.EXTRACTION_BEACON) && !blk.interacted && engine.gameMode == GameMode.CAMPAIGN) {
                drawWorldMesh(
                    meshes.cylinder, blk.cx, 3.6f, blk.cz, 0.22f, 5.2f, 0.22f, 0f,
                    blk.colorRgb[0], blk.colorRgb[1], blk.colorRgb[2], 0.34f, emissive = 0.95f, patternMode = 6
                )
            }
        }

        // 3. Cover snap floor indicator ring
        val snap = engine.nearbyCoverCandidate
        if (snap != null && !engine.player.inCover && !engine.player.downed) {
            drawWorldMesh(
                meshes.cylinder, snap.snapX, 0.04f, snap.snapZ, 0.85f, 0.04f, 0.85f, 0f,
                0.22f, 0.78f, 0.98f, 0.65f, emissive = 0.9f, patternMode = 6
            )
        }

        // 4. Real-time 3D Grenade Arc Trajectory Preview & Blast Ring when holding Grenade
        if (engine.input.grenadeHolding && engine.player.grenades > 0 && !engine.player.downed) {
            val arc = engine.computeGrenadeArcPoints()
            for (pt in arc) {
                drawWorldMesh(meshes.smoothSphere, pt.x, pt.y, pt.z, 0.14f, 0.14f, 0.14f, 0f, 0.25f, 0.96f, 0.55f, 0.9f, 1.0f, 6)
            }
            val land = arc.lastOrNull()
            if (land != null) {
                drawWorldMesh(meshes.cylinder, land.x, 0.06f, land.z, 3.2f, 0.05f, 3.2f, 0f, 0.98f, 0.45f, 0.14f, 0.32f, 0.95f, 6)
            }
        }

        // 5. High-Detail Articulated 3D Protagonist (Sgt. Lucas Varga)
        val inSniperScope = engine.player.aiming && engine.activeWeapon.spec.category == WeaponCategory.SNIPER
        if (!inSniperScope) {
            val p = engine.player
            soldierRenderer.drawHeavySoldier(
                vpMatrix = vpMatrix,
                x = p.x, y = p.y, z = p.z,
                yawDeg = p.facingYawDeg,
                animState = p.animState,
                animTime = p.animTime,
                weaponCategory = engine.activeWeapon.spec.category,
                armorRgb = engine.armorCosmetic.primaryRgb,
                accentRgb = engine.armorCosmetic.accentRgb,
                visorRgb = engine.visorCosmetic.primaryRgb,
                ledRgb = engine.visorCosmetic.primaryRgb,
                camoRgb = engine.weaponCamoCosmetic.primaryRgb,
                camoAccentRgb = engine.weaponCamoCosmetic.accentRgb,
                isReconMedic = false,
                meleeTimer = p.meleeTimer,
                executionTimer = p.executionTimer,
                muzzleFlashTimer = p.muzzleFlashTimer,
                recoilOffset = p.recoilPitchOffset,
                isAiming = p.aiming,
                drawShadow = quality.enableShadows
            )
        }

        // 6. High-Detail Articulated 3D AI Squadmate (Cabo Marcus Reyes)
        val ally = engine.ally
        val allyAnim = when (ally.aiState) {
            AllyAiState.DOWNED -> PlayerAnimState.DOWNED
            AllyAiState.COVER_FIRE -> PlayerAnimState.IDLE
            AllyAiState.FOLLOW, AllyAiState.REVIVING_PLAYER -> PlayerAnimState.RUN
        }
        val allyVisor = if (ally.aiState == AllyAiState.DOWNED) floatArrayOf(0.95f, 0.22f, 0.20f) else floatArrayOf(0.18f, 0.96f, 0.72f)
        soldierRenderer.drawHeavySoldier(
            vpMatrix = vpMatrix,
            x = ally.x, y = ally.y, z = ally.z,
            yawDeg = ally.yawDeg,
            animState = allyAnim,
            animTime = ally.animTime,
            weaponCategory = WeaponCategory.ASSAULT_RIFLE,
            armorRgb = floatArrayOf(0.20f, 0.28f, 0.38f),
            accentRgb = floatArrayOf(0.16f, 0.68f, 0.88f),
            visorRgb = allyVisor,
            ledRgb = floatArrayOf(0.18f, 0.86f, 1.0f),
            camoRgb = floatArrayOf(0.18f, 0.21f, 0.26f),
            camoAccentRgb = floatArrayOf(0.18f, 0.78f, 0.96f),
            isReconMedic = true,
            muzzleFlashTimer = ally.muzzleFlashTimer,
            isAiming = ally.aiState == AllyAiState.COVER_FIRE,
            drawShadow = quality.enableShadows
        )

        // 7. Horde Mode High-Detail 3D Auto-Turrets (Torres Sentinelas)
        for (t in engine.turrets) {
            if (!t.alive) continue
            soldierRenderer.drawDetailedTurret(vpMatrix, t, quality.enableShadows)
        }

        // 8. High-Detail Articulated 3D Enemies & Both Alpha Bosses
        for (e in engine.enemies) {
            if (!e.alive) continue
            enemyRenderer.drawEnemy(vpMatrix, e, quality.enableShadows)
        }

        // 9. Projectiles
        for (p in engine.projectiles) {
            drawWorldMesh(
                meshes.smoothSphere, p.x, p.y, p.z, p.scale * 2f, p.scale * 2f, p.scale * 2f, 0f,
                p.colorRgb[0], p.colorRgb[1], p.colorRgb[2], 1f, emissive = 0.95f, patternMode = 6
            )
        }

        // 10. Bullet, Ally, Turret & Psionic Tracers
        for (t in engine.tracers) {
            val mid = (t.start + t.end) * 0.5f
            val diff = t.end - t.start
            val len = diff.length().coerceAtLeast(0.1f)
            val yaw = Math3D.yawDegFromDir(diff.x, diff.z)
            drawWorldMesh(
                meshes.cube, mid.x, mid.y, mid.z, 0.055f, 0.055f, len, yaw,
                t.colorRgb[0], t.colorRgb[1], t.colorRgb[2], 0.86f, emissive = 1.0f, patternMode = 6
            )
        }

        // 11. Combat Particles (Sparks, Explosions, Smoke)
        for (p in engine.particles) {
            val alpha = (p.lifeSec / p.maxLifeSec).coerceIn(0f, 1f)
            drawWorldMesh(
                meshes.cube, p.x, p.y, p.z, p.size, p.size, p.size, 0f,
                p.colorRgb[0], p.colorRgb[1], p.colorRgb[2], alpha, emissive = 0.85f, patternMode = 0
            )
        }

        // 12. Atmospheric 3D Weather (Rain streaks, Volcanic Embers, Bioluminescent Spores)
        drawWeather(biome.weather, quality.weatherParticleCount)
    }

    private fun drawWeather(weather: WeatherType, count: Int) {
        val active = count.coerceIn(0, engine.weatherParticles.size)
        for (i in 0 until active) {
            val wp = engine.weatherParticles[i]
            when (weather) {
                WeatherType.RAIN -> drawWorldMesh(meshes.cube, wp.x, wp.y, wp.z, 0.024f, wp.length, 0.024f, 0f, 0.65f, 0.78f, 0.92f, 0.42f, 0.35f, 0)
                WeatherType.STORM_RAIN -> drawWorldMesh(meshes.cube, wp.x, wp.y, wp.z, 0.03f, wp.length, 0.03f, 0f, 0.72f, 0.84f, 1.0f, 0.55f, 0.55f, 0)
                WeatherType.ASH_EMBERS -> drawWorldMesh(meshes.cube, wp.x, wp.y, wp.z, wp.length, wp.length, wp.length, 0f, 1.0f, 0.45f, 0.12f, 0.82f, 1.0f, 0)
                WeatherType.SPORES -> drawWorldMesh(meshes.octaSphere, wp.x, wp.y, wp.z, wp.length, wp.length, wp.length, 0f, 0.25f, 0.95f, 0.65f, 0.68f, 0.95f, 0)
            }
        }
    }

    private fun drawWorldMesh(
        mesh: GlMesh,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rotY: Float,
        r: Float, g: Float, b: Float, a: Float,
        emissive: Float,
        patternMode: Int,
        metallic: Float = 0.18f,
        roughness: Float = 0.58f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, -rotY, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES30.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(shader.uColor, r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), a)
        GLES30.glUniform1f(shader.uEmissive, emissive)
        GLES30.glUniform1i(shader.uPatternMode, patternMode)
        GLES30.glUniform1f(shader.uMetallic, metallic)
        GLES30.glUniform1f(shader.uRoughness, roughness)
        mesh.draw()
    }
}
