package com.example.engine

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.EnemyClass
import com.example.data.WeaponCategory
import com.example.data.WeatherType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sin

class GameGLRenderer(
    private val context: Context,
    private val engine: GameEngine,
    private val onHudSnapshot: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private val shader = ShaderProgram()
    private val meshes = MeshLibrary()
    private val textures = TextureManager()
    private val worldRenderer = WorldArchitectureRenderer(shader, meshes, textures)
    private val soldierRenderer = SoldierCharacterRenderer(shader, meshes, textures)
    private val enemyRenderer = EnemyCharacterRenderer(shader, meshes, textures)

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val dynamicLights = Array(ShaderProgram.MAX_DYNAMIC_LIGHTS) { PbrDynamicLight() }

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
        textures.init(context)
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
        val envProfile = PbrMaterialSystem.resolveBiomeLighting(biome, engine.elapsedSec)

        GLES30.glClearColor(
            envProfile.clearSkyColor[0],
            envProfile.clearSkyColor[1],
            envProfile.clearSkyColor[2],
            1f
        )
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        shader.use()

        val aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, engine.camFovDeg, aspect, 0.15f, maxOf(quality.drawDistance, 180f))
        Matrix.setLookAtM(
            viewMatrix, 0,
            engine.camEye.x, engine.camEye.y, engine.camEye.z,
            engine.camTarget.x, engine.camTarget.y, engine.camTarget.z,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Upload Biome-Driven PBR IBL & Directional Key/Fill Rig
        shader.applyEnvironmentLighting(
            profile = envProfile,
            camX = engine.camEye.x,
            camY = engine.camEye.y,
            camZ = engine.camEye.z,
            timeSec = engine.elapsedSec,
            rimScale = if (quality.enableSecondaryLight) 1.0f else 0.45f
        )

        // 0. 360° Panoramic Ruined-City Storm Skybox Dome (eliminates empty background void!)
        worldRenderer.drawSkyboxDome(vpMatrix, engine.camEye, biome)

        // Gather up to 4 Real-Time Dynamic Environment & Combat Point Lights
        val activeLightCount = gatherDynamicLights(quality.enableSecondaryLight)
        shader.applyDynamicLights(dynamicLights, activeLightCount)

        // Weapon-mounted volumetric tactical flashlight cone
        if (quality.enableSecondaryLight && !engine.player.dead) {
            val muzzle = engine.computeMuzzleWorldPos()
            val spotDir = Math3D.forwardFromYawPitch(engine.player.yawDeg, engine.player.pitchDeg)
            GLES30.glUniform3f(shader.uSpotPos, muzzle.x, muzzle.y, muzzle.z)
            GLES30.glUniform3f(shader.uSpotDir, spotDir.x, spotDir.y, spotDir.z)
            GLES30.glUniform3f(shader.uSpotColor, 0.92f, 0.96f, 1.05f)
        } else {
            GLES30.glUniform3f(shader.uSpotPos, 0f, 10f, 0f)
            GLES30.glUniform3f(shader.uSpotDir, 0f, -1f, 0f)
            GLES30.glUniform3f(shader.uSpotColor, 0f, 0f, 0f)
        }

        // 1. Detailed 4K Textured Streets, Curbs, Sidewalks, Streetlamps & Distant City Skyline
        worldRenderer.drawEnvironmentAndStreets(
            vpMatrix = vpMatrix,
            level = engine.level,
            elapsedSec = engine.elapsedSec,
            enableExtraProps = quality.enableSecondaryLight
        )

        // 2. Detailed Multi-Part Architecture (Ruined Buildings, Jersey Barriers + Sandbags, Pillars, Props)
        worldRenderer.drawWorldBlocks(
            vpMatrix = vpMatrix,
            level = engine.level,
            elapsedSec = engine.elapsedSec,
            gameMode = engine.gameMode
        )

        // 3. Cover snap floor indicator ring
        val snap = engine.nearbyCoverCandidate
        if (snap != null && !engine.player.inCover && !engine.player.downed) {
            drawSimpleEffectMesh(
                meshes.cylinder, snap.snapX, 0.04f, snap.snapZ, 0.82f, 0.03f, 0.82f, 0f,
                0.22f, 0.78f, 0.98f, 0.58f, emissive = 0.9f, patternMode = 6
            )
        }

        // 4. Real-time 3D Grenade Arc Trajectory Preview & Blast Ring
        if (engine.input.grenadeHolding && engine.player.grenades > 0 && !engine.player.downed) {
            val arc = engine.computeGrenadeArcPoints()
            for (pt in arc) {
                drawSimpleEffectMesh(meshes.smoothSphere, pt.x, pt.y, pt.z, 0.13f, 0.13f, 0.13f, 0f, 0.25f, 0.96f, 0.55f, 0.9f, 1.0f, 6)
            }
            val land = arc.lastOrNull()
            if (land != null) {
                drawSimpleEffectMesh(meshes.cylinder, land.x, 0.05f, land.z, 3.2f, 0.04f, 3.2f, 0f, 0.98f, 0.45f, 0.14f, 0.30f, 0.95f, 6)
            }
        }

        // 5. Photorealistic Human Soldier Protagonist (Sgt. Lucas Varga)
        val inSniperScope = engine.player.aiming && engine.activeWeapon.spec.category == WeaponCategory.SNIPER
        if (!inSniperScope) {
            val p = engine.player
            val reloadProg = if (p.reloadTimer > 0f) (1f - p.reloadTimer / p.reloadTotal).coerceIn(0f, 1f) else 0f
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
                drawShadow = quality.enableShadows,
                speedRatio = p.speedRatio,
                aimPitchDeg = p.pitchDeg,
                turnBankDeg = p.turnBankDeg,
                reloadProgress = reloadProg
            )
        }

        // 6. Photorealistic Human AI Squadmate (Cabo Marcus Reyes)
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
            armorRgb = floatArrayOf(0.24f, 0.30f, 0.26f),
            accentRgb = floatArrayOf(0.22f, 0.56f, 0.70f),
            visorRgb = allyVisor,
            ledRgb = floatArrayOf(0.18f, 0.86f, 1.0f),
            camoRgb = floatArrayOf(0.18f, 0.20f, 0.22f),
            camoAccentRgb = floatArrayOf(0.30f, 0.34f, 0.36f),
            isReconMedic = true,
            muzzleFlashTimer = ally.muzzleFlashTimer,
            isAiming = ally.aiState == AllyAiState.COVER_FIRE,
            drawShadow = quality.enableShadows
        )

        // 7. Horde Mode Auto-Turrets
        for (t in engine.turrets) {
            if (!t.alive) continue
            soldierRenderer.drawDetailedTurret(vpMatrix, t, quality.enableShadows)
        }

        // 8. Smooth High-Poly Organic Creatures & Both Alpha Bosses (4K Flesh/Chitin Texture + SSS)
        for (e in engine.enemies) {
            if (!e.alive) continue
            enemyRenderer.drawEnemy(vpMatrix, e, quality.enableShadows)
        }

        // 9. Projectiles
        for (p in engine.projectiles) {
            drawSimpleEffectMesh(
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
            drawSimpleEffectMesh(
                meshes.capsule, mid.x, mid.y, mid.z, 0.048f, 0.048f, len, yaw,
                t.colorRgb[0], t.colorRgb[1], t.colorRgb[2], 0.86f, emissive = 1.0f, patternMode = 6
            )
        }

        // 11. Combat Impact Sparks, Smoke & Debris Particles
        for (p in engine.particles) {
            val alpha = (p.lifeSec / p.maxLifeSec).coerceIn(0f, 1f)
            drawSimpleEffectMesh(
                meshes.octaSphere, p.x, p.y, p.z, p.size, p.size, p.size, 0f,
                p.colorRgb[0], p.colorRgb[1], p.colorRgb[2], alpha, emissive = 0.82f, patternMode = 0
            )
        }

        // 12. Atmospheric 3D Weather
        drawWeather(biome.weather, quality.weatherParticleCount)
    }

    private fun gatherDynamicLights(enableMultiLights: Boolean): Int {
        var count = 0
        val px = engine.player.x
        val pz = engine.player.z

        // Slot 0: Primary combat flash
        val c0 = engine.dynamicLightColor
        if (c0[0] > 0.01f || c0[1] > 0.01f || c0[2] > 0.01f) {
            dynamicLights[count++].set(
                engine.dynamicLightPos.x, engine.dynamicLightPos.y, engine.dynamicLightPos.z,
                c0[0], c0[1], c0[2], 1.55f
            )
        }

        if (!enableMultiLights) return count

        // Slot 1: Ally muzzle flash OR nearest live glowing projectile
        if (engine.ally.muzzleFlashTimer > 0f && count < ShaderProgram.MAX_DYNAMIC_LIGHTS) {
            dynamicLights[count++].set(
                engine.ally.x, engine.ally.y + 1.35f, engine.ally.z,
                1.0f, 0.78f, 0.35f, 1.25f
            )
        } else if (engine.projectiles.isNotEmpty() && count < ShaderProgram.MAX_DYNAMIC_LIGHTS) {
            var bestProj = engine.projectiles[0]
            var bestDistSq = PbrMaterialSystem.distanceSquared(px, pz, bestProj.x, bestProj.z)
            for (i in 1 until engine.projectiles.size) {
                val cand = engine.projectiles[i]
                val dSq = PbrMaterialSystem.distanceSquared(px, pz, cand.x, cand.z)
                if (dSq < bestDistSq) {
                    bestDistSq = dSq
                    bestProj = cand
                }
            }
            if (bestDistSq < 360f) {
                dynamicLights[count++].set(
                    bestProj.x, bestProj.y + 0.25f, bestProj.z,
                    bestProj.colorRgb[0], bestProj.colorRgb[1], bestProj.colorRgb[2], 1.15f
                )
            }
        }

        // Slot 2: Nearest glowing environment fixture (Lava Rift / Terminal / Streetlamp pool)
        if (count < ShaderProgram.MAX_DYNAMIC_LIGHTS) {
            var nearestEnv: WorldBlock? = null
            var nearestEnvDistSq = 400f
            for (blk in engine.level.blocks) {
                if (blk.destroyed) continue
                val isEmitter = blk.style == BlockStyle.RIFT_LAVA ||
                    ((blk.style == BlockStyle.TERMINAL || blk.style == BlockStyle.EXTRACTION_BEACON) && !blk.interacted)
                if (!isEmitter) continue
                val dSq = PbrMaterialSystem.distanceSquared(px, pz, blk.cx, blk.cz)
                if (dSq < nearestEnvDistSq) {
                    nearestEnvDistSq = dSq
                    nearestEnv = blk
                }
            }
            if (nearestEnv != null) {
                val flicker = 0.85f + 0.15f * sin(engine.elapsedSec * 5.2f)
                val height = if (nearestEnv.style == BlockStyle.RIFT_LAVA) 0.9f else 2.0f
                dynamicLights[count++].set(
                    nearestEnv.cx, height, nearestEnv.cz,
                    nearestEnv.colorRgb[0], nearestEnv.colorRgb[1], nearestEnv.colorRgb[2],
                    1.05f * flicker
                )
            }
        }

        // Slot 3: Active Boss glow OR firing turret
        if (count < ShaderProgram.MAX_DYNAMIC_LIGHTS) {
            val boss = engine.enemies.firstOrNull { it.alive && it.isBoss }
            if (boss != null) {
                val pulse = 0.85f + 0.20f * sin(engine.elapsedSec * 3.6f)
                if (boss.archetype == EnemyClass.LEVIATHAN_BOSS) {
                    val r = if (boss.bossPhase == 3) 1.0f else 0.65f
                    dynamicLights[count++].set(boss.x, 3.2f, boss.z, r, 0.24f, 1.0f, 1.45f * pulse)
                } else {
                    val r = if (boss.bossPhase == 3) 0.22f else 1.0f
                    val g = if (boss.bossPhase == 3) 0.92f else 0.34f
                    val b = if (boss.bossPhase == 3) 1.0f else 0.12f
                    dynamicLights[count++].set(boss.x, 3.0f, boss.z, r, g, b, 1.45f * pulse)
                }
            } else {
                val firingTurret = engine.turrets.firstOrNull { it.alive && it.muzzleFlashTimer > 0f }
                if (firingTurret != null) {
                    dynamicLights[count++].set(
                        firingTurret.x, 1.25f, firingTurret.z,
                        1.0f, 0.72f, 0.24f, 1.15f
                    )
                }
            }
        }

        return count
    }

    private fun drawWeather(weather: WeatherType, count: Int) {
        val active = count.coerceIn(0, engine.weatherParticles.size)
        for (i in 0 until active) {
            val wp = engine.weatherParticles[i]
            when (weather) {
                WeatherType.RAIN -> drawSimpleEffectMesh(meshes.cube, wp.x, wp.y, wp.z, 0.022f, wp.length, 0.022f, 0f, 0.65f, 0.78f, 0.92f, 0.40f, 0.35f, 0)
                WeatherType.STORM_RAIN -> drawSimpleEffectMesh(meshes.cube, wp.x, wp.y, wp.z, 0.028f, wp.length, 0.028f, 0f, 0.72f, 0.84f, 1.0f, 0.52f, 0.55f, 0)
                WeatherType.ASH_EMBERS -> drawSimpleEffectMesh(meshes.octaSphere, wp.x, wp.y, wp.z, wp.length, wp.length, wp.length, 0f, 1.0f, 0.45f, 0.12f, 0.82f, 1.0f, 0)
                WeatherType.SPORES -> drawSimpleEffectMesh(meshes.octaSphere, wp.x, wp.y, wp.z, wp.length, wp.length, wp.length, 0f, 0.25f, 0.95f, 0.65f, 0.68f, 0.95f, 0)
            }
        }
    }

    private fun drawSimpleEffectMesh(
        mesh: GlMesh,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rotY: Float,
        r: Float, g: Float, b: Float, a: Float,
        emissive: Float,
        patternMode: Int
    ) {
        textures.bind(TextureManager.TEX_NONE)
        shader.setTextureState(ShaderProgram.TEX_MODE_NONE, 1f, 1f, 0f)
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
        GLES30.glUniform1f(shader.uMetallic, 0.15f)
        GLES30.glUniform1f(shader.uRoughness, 0.40f)
        GLES30.glUniform1f(shader.uAoStrength, 0.90f)
        GLES30.glUniform1f(shader.uSubsurface, 0.0f)
        GLES30.glUniform1f(shader.uClearcoat, 0.60f)
        mesh.draw()
    }
}
