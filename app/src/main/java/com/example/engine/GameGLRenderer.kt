package com.example.engine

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
        Matrix.perspectiveM(projMatrix, 0, engine.camFovDeg, aspect, 0.15f, quality.drawDistance)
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

        // 1. Wet/weathered tactical floor plane with procedural rain ripples & puddle reflections
        drawWorldMesh(
            mesh = meshes.groundPlane,
            x = 0f, y = 0f, z = 0f,
            sx = engine.level.arenaHalfX * 2.15f, sy = 1f, sz = engine.level.arenaHalfZ * 2.15f,
            rotY = 0f,
            r = biome.floorRgb[0], g = biome.floorRgb[1], b = biome.floorRgb[2], a = 1f,
            emissive = 0f, patternMode = 1, metallic = 0.16f, roughness = 0.54f,
            aoStrength = 0.92f, subsurface = 0f, clearcoat = biome.wetness * 0.65f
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
                BlockStyle.AMMO_CACHE, BlockStyle.SUPPLY_CRATE, BlockStyle.EXPLOSIVE_BARREL -> 4
                else -> 0
            }
            val em = when {
                blk.interacted -> 0.08f
                blk.style == BlockStyle.TERMINAL || blk.style == BlockStyle.EXTRACTION_BEACON -> blk.emissive * pulse
                else -> blk.emissive
            }
            val metallic = when (blk.style) {
                BlockStyle.EXPLOSIVE_BARREL, BlockStyle.AMMO_CACHE, BlockStyle.SUPPLY_CRATE -> 0.72f
                BlockStyle.LOW_COVER -> 0.44f
                BlockStyle.TERMINAL, BlockStyle.EXTRACTION_BEACON -> 0.85f
                else -> 0.16f
            }
            val roughness = when (blk.style) {
                BlockStyle.EXPLOSIVE_BARREL, BlockStyle.AMMO_CACHE -> 0.34f
                BlockStyle.LOW_COVER -> 0.48f
                BlockStyle.TERMINAL, BlockStyle.EXTRACTION_BEACON -> 0.16f
                else -> 0.62f
            }
            val clearcoat = when (blk.style) {
                BlockStyle.TERMINAL, BlockStyle.EXTRACTION_BEACON -> 0.9f
                BlockStyle.EXPLOSIVE_BARREL -> 0.35f
                else -> biome.wetness * 0.28f
            }
            drawWorldMesh(
                mesh = mesh,
                x = blk.cx, y = blk.cy, z = blk.cz,
                sx = blk.halfX * 2f, sy = blk.halfY * 2f, sz = blk.halfZ * 2f,
                rotY = 0f,
                r = blk.colorRgb[0], g = blk.colorRgb[1], b = blk.colorRgb[2], a = 1f,
                emissive = em, patternMode = pattern,
                metallic = metallic,
                roughness = roughness,
                aoStrength = 0.90f,
                subsurface = if (blk.style == BlockStyle.RIFT_LAVA) 0.55f else 0f,
                clearcoat = clearcoat
            )
            if ((blk.style == BlockStyle.TERMINAL || blk.style == BlockStyle.EXTRACTION_BEACON) && !blk.interacted && engine.gameMode == GameMode.CAMPAIGN) {
                drawWorldMesh(
                    meshes.cylinder, blk.cx, 3.6f, blk.cz, 0.22f, 5.2f, 0.22f, 0f,
                    blk.colorRgb[0], blk.colorRgb[1], blk.colorRgb[2], 0.34f, emissive = 0.95f, patternMode = 6,
                    metallic = 0.9f, roughness = 0.1f, aoStrength = 0.8f, subsurface = 0f, clearcoat = 1f
                )
            }
        }

        // 3. Cover snap floor indicator ring
        val snap = engine.nearbyCoverCandidate
        if (snap != null && !engine.player.inCover && !engine.player.downed) {
            drawWorldMesh(
                meshes.cylinder, snap.snapX, 0.04f, snap.snapZ, 0.85f, 0.04f, 0.85f, 0f,
                0.22f, 0.78f, 0.98f, 0.65f, emissive = 0.9f, patternMode = 6, clearcoat = 1f
            )
        }

        // 4. Real-time 3D Grenade Arc Trajectory Preview & Blast Ring when holding Grenade
        if (engine.input.grenadeHolding && engine.player.grenades > 0 && !engine.player.downed) {
            val arc = engine.computeGrenadeArcPoints()
            for (pt in arc) {
                drawWorldMesh(meshes.smoothSphere, pt.x, pt.y, pt.z, 0.14f, 0.14f, 0.14f, 0f, 0.25f, 0.96f, 0.55f, 0.9f, 1.0f, 6, clearcoat = 1f)
            }
            val land = arc.lastOrNull()
            if (land != null) {
                drawWorldMesh(meshes.cylinder, land.x, 0.06f, land.z, 3.2f, 0.05f, 3.2f, 0f, 0.98f, 0.45f, 0.14f, 0.32f, 0.95f, 6, clearcoat = 1f)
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

        // 8. High-Detail Articulated 3D Enemies & Both Alpha Bosses (with Organic SSS + Chitin Clearcoat!)
        for (e in engine.enemies) {
            if (!e.alive) continue
            enemyRenderer.drawEnemy(vpMatrix, e, quality.enableShadows)
        }

        // 9. Projectiles
        for (p in engine.projectiles) {
            drawWorldMesh(
                meshes.smoothSphere, p.x, p.y, p.z, p.scale * 2f, p.scale * 2f, p.scale * 2f, 0f,
                p.colorRgb[0], p.colorRgb[1], p.colorRgb[2], 1f, emissive = 0.95f, patternMode = 6,
                subsurface = 0.4f, clearcoat = 1f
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
                t.colorRgb[0], t.colorRgb[1], t.colorRgb[2], 0.86f, emissive = 1.0f, patternMode = 6,
                clearcoat = 0.8f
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

    /**
     * Collects up to 4 highest-priority dynamic point lights around the player so metallic armor
     * plates and wet organic carapaces respond dynamically to gunfire, projectiles, lava rifts, and bosses.
     */
    private fun gatherDynamicLights(enableMultiLights: Boolean): Int {
        var count = 0
        val px = engine.player.x
        val pz = engine.player.z

        // Slot 0: Primary combat flash (player muzzle flash, grenade/barrel explosion, boss burst)
        val c0 = engine.dynamicLightColor
        if (c0[0] > 0.01f || c0[1] > 0.01f || c0[2] > 0.01f) {
            dynamicLights[count++].set(
                engine.dynamicLightPos.x, engine.dynamicLightPos.y, engine.dynamicLightPos.z,
                c0[0], c0[1], c0[2], 1.55f
            )
        }

        if (!enableMultiLights) return count

        // Slot 1: Active ally/turret gunfire flash OR nearest live glowing projectile (plasma, acid, psionic orb)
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

        // Slot 2: Nearest glowing world environment fixture (Lava Rift, Tactical Terminal, Extraction Beacon)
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

        // Slot 3: Active Alpha Boss energy core glow (Colossus furnace / Leviathan psionic crown) OR firing turret
        if (count < ShaderProgram.MAX_DYNAMIC_LIGHTS) {
            val boss = engine.enemies.firstOrNull { it.alive && it.isBoss }
            if (boss != null) {
                val pulse = 0.85f + 0.20f * sin(engine.elapsedSec * 3.6f)
                if (boss.archetype == EnemyClass.LEVIATHAN_BOSS) {
                    val r = if (boss.bossPhase == 3) 1.0f else 0.65f
                    val g = 0.24f
                    val b = 1.0f
                    dynamicLights[count++].set(boss.x, 3.2f, boss.z, r, g, b, 1.45f * pulse)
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
        roughness: Float = 0.58f,
        aoStrength: Float = 0.90f,
        subsurface: Float = 0.0f,
        clearcoat: Float = 0.0f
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
        GLES30.glUniform1f(shader.uAoStrength, aoStrength)
        GLES30.glUniform1f(shader.uSubsurface, subsurface)
        GLES30.glUniform1f(shader.uClearcoat, clearcoat)
        mesh.draw()
    }
}
