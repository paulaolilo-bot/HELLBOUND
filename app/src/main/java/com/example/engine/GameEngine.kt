package com.example.engine

import com.example.data.CosmeticItem
import com.example.data.DifficultyLevel
import com.example.data.EnemyClass
import com.example.data.GameCatalog
import com.example.data.GameSettings
import com.example.data.HordeOutcomePayload
import com.example.data.HordeShopItemType
import com.example.data.MissionOutcomePayload
import com.example.data.PlayerProfile
import com.example.data.RadioDialogue
import com.example.data.WeaponCategory
import com.example.data.WeatherType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class GameEngine(
    private val chapterNumber: Int,
    private val profile: PlayerProfile,
    initialCheckpoint: Int = 0,
    val gameMode: GameMode = GameMode.CAMPAIGN,
    val hordeArenaId: String = "sector_zero",
    playIntroCutscene: Boolean = false,
    private val onAudioCue: (AudioCue) -> Unit = {},
    private val onCheckpointReached: (Int) -> Unit = {},
    private val onMissionEnded: (MissionOutcomePayload) -> Unit = {},
    private val onHordeEnded: (HordeOutcomePayload) -> Unit = {}
) {
    val input = InputCommandState()
    val level: LevelBlueprint = WorldLevelBuilder.buildLevel(
        if (gameMode == GameMode.HORDE) GameCatalog.hordeArenaById(hordeArenaId).chapterBlueprint else chapterNumber
    )
    val difficulty: DifficultyLevel = profile.difficulty()

    val armorCosmetic: CosmeticItem = GameCatalog.cosmeticById(profile.equippedArmorSkinId)
    val visorCosmetic: CosmeticItem = GameCatalog.cosmeticById(profile.equippedVisorId)
    val weaponCamoCosmetic: CosmeticItem = GameCatalog.cosmeticById(profile.equippedWeaponCamoId)

    val player = PlayerState()
    val ally = AllyEntity()
    val weapons: MutableList<WeaponRuntimeState> = mutableListOf()
    var activeWeaponIndex: Int = 0
        private set

    val enemies: MutableList<EnemyEntity> = mutableListOf()
    val turrets: MutableList<TurretEntity> = mutableListOf()
    val projectiles: MutableList<ProjectileEntity> = mutableListOf()
    val tracers: MutableList<TracerBeam> = mutableListOf()
    val particles: MutableList<ParticleEntity> = mutableListOf()
    val weatherParticles: MutableList<WeatherParticle> = mutableListOf()
    val cutscene = CutsceneState()

    @Volatile var paused: Boolean = false
    @Volatile var settings: GameSettings = GameSettings()

    // Camera computed state (read by OpenGL renderer)
    var camEye = Vec3(0f, 2.3f, 30f)
        private set
    var camTarget = Vec3(0f, 1.5f, 20f)
        private set
    var camFovDeg: Float = 62f
        private set
    var camShakeTimer: Float = 0f
    var camShakeIntensity: Float = 0f

    // Dynamic lighting feedback (muzzle flash, explosion, boss overload)
    var dynamicLightPos = Vec3(0f, 2f, 0f)
        private set
    var dynamicLightColor = floatArrayOf(0f, 0f, 0f)
        private set
    private var dynamicLightTimer = 0f

    // Cover proximity indicator (read by renderer & HUD)
    var nearbyCoverCandidate: CoverCandidate? = null
        private set
    var switchCoverCandidate: CoverCandidate? = null
        private set

    // Mission & Horde progression
    var currentObjectiveIndex: Int = 0
        private set
    var activeCheckpointIndex: Int = initialCheckpoint.coerceIn(0, level.checkpoints.lastIndex)
        private set
    var missionEndState: MissionEndState = MissionEndState.PLAYING
        private set

    var hordeWave: Int = 1
        private set
    var hordeScrap: Int = 90
        private set
    var hordeIntermissionTimer: Float = 0f
        private set
    var hordeBossesDefeated: Int = 0
        private set

    private var nextEnemyId = 1
    private var nextTurretId = 1
    var elapsedSec: Float = 0f
        private set
    private var footstepTimer = 0f
    private var hitMarkerTimer = 0f
    private var hitMarkerCrit = false
    private var lastHitFeedback = ""
    private var targetUnderCrosshair = false
    private var rangefinderMeters = 0
    private val damageArcs = mutableListOf<DirectionalHitArc>()

    private val dialogueQueue = ArrayDeque<RadioDialogue>()
    private var activeDialogue: RadioDialogue? = null
    private var dialogueTimer = 0f
    private var checkpointBannerText: String? = null
    private var checkpointBannerTimer = 0f
    private var bossWarningText: String? = null
    private var bossWarningTimer = 0f

    // Run stats
    var kills: Int = 0
        private set
    var headshots: Int = 0
        private set
    var coverKills: Int = 0
        private set
    var meleeExecutions: Int = 0
        private set
    var shotsFired: Int = 0
        private set
    var shotsHit: Int = 0
        private set
    var score: Int = 0
        private set
    var bossDefeated: Boolean = false
        private set
    var leviathanDefeated: Boolean = false
        private set
    private var outcomeReported = false
    private var measuredFps = 60

    val activeWeapon: WeaponRuntimeState
        get() = weapons[activeWeaponIndex]

    init {
        setupLoadout()
        initWeatherPool()
        spawnAtCheckpoint(activeCheckpointIndex, resetMission = true, triggerCutscene = playIntroCutscene)
    }

    private fun setupLoadout() {
        weapons.clear()
        val ids = listOf(profile.equippedPrimaryId, profile.equippedSecondaryId).distinct()
        ids.forEach { id ->
            val spec = GameCatalog.weaponById(id)
            val dmgLvl = profile.damageLevel(id)
            val magLvl = profile.magLevel(id)
            val relLvl = profile.reloadLevel(id)
            val recLvl = profile.recoilLevel(id)
            val magCap = GameCatalog.effectiveMagSize(spec, magLvl)
            weapons += WeaponRuntimeState(
                spec = spec,
                effectiveDamage = GameCatalog.effectiveDamage(spec, dmgLvl),
                magCapacity = magCap,
                reloadDuration = GameCatalog.effectiveReloadSec(spec, relLvl),
                recoilKick = GameCatalog.effectiveRecoil(spec, recLvl),
                ammoInMag = magCap,
                reserveAmmo = spec.maxReserveAmmo
            )
        }
        activeWeaponIndex = 0
    }

    private fun initWeatherPool() {
        weatherParticles.clear()
        val weather = level.chapter.biome.weather
        val maxCount = 210
        for (i in 0 until maxCount) {
            weatherParticles += createWeatherParticle(weather, randomY = true)
        }
    }

    private fun createWeatherParticle(weather: WeatherType, randomY: Boolean): WeatherParticle {
        val rx = player.x + (Random.nextFloat() - 0.5f) * 34f
        val rz = player.z + (Random.nextFloat() - 0.5f) * 34f
        val ry = if (randomY) Random.nextFloat() * 14f + 0.5f else when (weather) {
            WeatherType.RAIN, WeatherType.STORM_RAIN -> 13f + Random.nextFloat() * 4f
            WeatherType.ASH_EMBERS -> 0.4f + Random.nextFloat() * 1.5f
            WeatherType.SPORES -> Random.nextFloat() * 10f + 0.5f
        }
        return when (weather) {
            WeatherType.RAIN -> WeatherParticle(rx, ry, rz, -1.6f, -18f - Random.nextFloat() * 5f, 0.8f, 0.85f)
            WeatherType.STORM_RAIN -> WeatherParticle(rx, ry, rz, -3.4f, -24f - Random.nextFloat() * 6f, 1.4f, 1.15f)
            WeatherType.ASH_EMBERS -> WeatherParticle(rx, ry, rz, (Random.nextFloat() - 0.5f) * 1.8f, 1.6f + Random.nextFloat() * 1.8f, (Random.nextFloat() - 0.5f) * 1.8f, 0.14f)
            WeatherType.SPORES -> WeatherParticle(rx, ry, rz, (Random.nextFloat() - 0.5f) * 0.9f, (Random.nextFloat() - 0.3f) * 0.8f, (Random.nextFloat() - 0.5f) * 0.9f, 0.16f)
        }
    }

    fun startIntroCutscene(title: String, subtitle: String, startEye: Vec3, lookAt: Vec3, duration: Float = 4.2f) {
        cutscene.active = true
        cutscene.elapsedSec = 0f
        cutscene.durationSec = duration
        cutscene.titleText = title
        cutscene.subtitleText = subtitle
        cutscene.startEye = startEye
        cutscene.endEye = Vec3(player.x + 1.2f, 2.4f, player.z + 4.4f)
        cutscene.lookTarget = lookAt
    }

    fun skipCutscene() {
        if (cutscene.active) {
            cutscene.active = false
            updateCamera(1f)
        }
    }

    fun respawnAtCheckpoint() {
        spawnAtCheckpoint(activeCheckpointIndex, resetMission = false, triggerCutscene = false)
    }

    fun restartMissionFull() {
        activeCheckpointIndex = 0
        currentObjectiveIndex = 0
        hordeWave = 1
        hordeScrap = 90
        hordeIntermissionTimer = 0f
        hordeBossesDefeated = 0
        kills = 0; headshots = 0; coverKills = 0; meleeExecutions = 0; shotsFired = 0; shotsHit = 0; score = 0
        elapsedSec = 0f; bossDefeated = false; leviathanDefeated = false; outcomeReported = false
        turrets.clear()
        level.blocks.forEach {
            it.destroyed = false
            it.interacted = false
            if (it.style == BlockStyle.EXPLOSIVE_BARREL) it.hp = 35f
            if (it.style == BlockStyle.SUPPLY_CRATE) it.hp = 60f
        }
        setupLoadout()
        spawnAtCheckpoint(0, resetMission = true, triggerCutscene = false)
    }

    private fun spawnAtCheckpoint(cpIdx: Int, resetMission: Boolean, triggerCutscene: Boolean) {
        val cp = level.checkpoints[cpIdx.coerceIn(0, level.checkpoints.lastIndex)]
        player.x = cp.spawnX
        player.y = 0f
        player.z = cp.spawnZ
        player.yawDeg = cp.yawDeg
        player.facingYawDeg = cp.yawDeg
        player.pitchDeg = -5f
        player.hp = player.maxHp
        player.shield = player.maxShield
        player.stamina = 100f
        player.grenades = 3
        player.dead = false
        player.downed = false
        player.bleedoutTimer = 0f
        player.reviveProgress = 0f
        player.revivesRemaining = 2
        player.inCover = false
        player.coverBlock = null
        player.peekingFromCover = false
        player.crouching = false
        player.reloadTimer = 0f
        player.rollTimer = 0f
        player.vaultTimer = 0f
        player.meleeTimer = 0f
        player.executionTimer = 0f
        player.coverDashTimer = 0f
        player.slideTimer = 0f
        player.velX = 0f
        player.velZ = 0f
        player.speedRatio = 0f
        player.turnBankDeg = 0f
        player.hordeDamageBuffTimer = 0f
        player.animState = PlayerAnimState.IDLE
        camInitialized = false

        // Spawn AI Squadmate Cabo Marcus Reyes right beside Sgt. Varga
        ally.x = (cp.spawnX - 2.2f).coerceIn(-level.arenaHalfX + 2f, level.arenaHalfX - 2f)
        ally.z = (cp.spawnZ + 0.6f).coerceIn(-level.arenaHalfZ + 2f, level.arenaHalfZ - 2f)
        ally.yawDeg = cp.yawDeg
        ally.hp = ally.maxHp
        ally.shield = ally.maxShield
        ally.aiState = AllyAiState.FOLLOW
        ally.downedTimer = 0f

        weapons.forEach {
            it.ammoInMag = it.magCapacity
            it.reserveAmmo = maxOf(it.reserveAmmo, it.magCapacity * 3)
        }
        projectiles.clear()
        tracers.clear()
        particles.clear()
        damageArcs.clear()
        missionEndState = MissionEndState.PLAYING
        outcomeReported = false

        if (gameMode == GameMode.HORDE) {
            dialogueQueue.clear()
            val arena = GameCatalog.hordeArenaById(hordeArenaId)
            dialogueQueue.addLast(
                RadioDialogue("CPT. HENRIQUE DORIA", "HORDA TÁTICA", "Defendam ${arena.name}! Acumule Sucata Tática para instalar Torres Sentinelas entre as ondas.")
            )
            spawnHordeWave(hordeWave)
            if (triggerCutscene) {
                startIntroCutscene(
                    title = "MODO HORDA // ${arena.name.uppercase()}",
                    subtitle = "SOBREVIVA ÀS ONDAS ABISSAIS — CHEFE A CADA 5 ONDAS",
                    startEye = Vec3(-12f, 11f, -8f),
                    lookAt = Vec3(0f, 1.5f, 4f)
                )
            }
        } else if (resetMission) {
            dialogueQueue.clear()
            level.chapter.introDialogues.forEach { dialogueQueue.addLast(it) }
            currentObjectiveIndex = if (cpIdx > 0 && level.objectives.size > 1) 1 else 0
            spawnWaveForCurrentObjective()
            if (triggerCutscene) {
                startIntroCutscene(
                    title = "${level.chapter.code} // ${level.chapter.title}",
                    subtitle = level.chapter.locationLabel.uppercase(),
                    startEye = Vec3(13f, 10.5f, -6f),
                    lookAt = Vec3(0f, 1.6f, 6f)
                )
            }
        } else {
            enemies.clear()
            spawnWaveForCurrentObjective()
        }
        updateCamera(1f)
    }

    private fun spawnHordeWave(waveNum: Int) {
        val spawns = WorldLevelBuilder.generateHordeWave(waveNum, level.arenaHalfX, level.arenaHalfZ)
        enemies.clear()
        val waveScale = 1f + (waveNum - 1) * 0.10f
        spawns.forEach { def ->
            val scaledHp = def.archetype.maxHp * difficulty.enemyHpMult * waveScale
            enemies += EnemyEntity(
                id = nextEnemyId++,
                archetype = def.archetype,
                x = def.x,
                z = def.z,
                spawnX = def.x,
                spawnZ = def.z,
                hp = scaledHp,
                maxHp = scaledHp,
                aiState = if (def.archetype == EnemyClass.COLOSSUS_BOSS || def.archetype == EnemyClass.LEVIATHAN_BOSS) EnemyAiState.ATTACK else EnemyAiState.CHASE
            )
        }
        checkpointBannerText = if (waveNum % 5 == 0) {
            "ONDA $waveNum — ALERTA DE CHEFE ABISSAL!"
        } else {
            "ONDA $waveNum INICIADA — ${enemies.size} HOSTIS"
        }
        checkpointBannerTimer = 3.2f
        if (waveNum % 5 == 0) {
            onAudioCue(AudioCue.ENEMY_ROAR)
        }
    }

    private fun spawnWaveForCurrentObjective() {
        val obj = level.objectives.getOrNull(currentObjectiveIndex) ?: return
        if (obj.type == ObjectiveType.ELIMINATE_WAVE || obj.type == ObjectiveType.DEFEAT_BOSS) {
            val wave = level.waves.getOrNull(obj.waveIndex) ?: return
            enemies.clear()
            wave.forEach { spawnDef ->
                val scaledHp = spawnDef.archetype.maxHp * difficulty.enemyHpMult
                enemies += EnemyEntity(
                    id = nextEnemyId++,
                    archetype = spawnDef.archetype,
                    x = spawnDef.x,
                    z = spawnDef.z,
                    spawnX = spawnDef.x,
                    spawnZ = spawnDef.z,
                    hp = scaledHp,
                    maxHp = scaledHp,
                    aiState = if (spawnDef.archetype == EnemyClass.COLOSSUS_BOSS || spawnDef.archetype == EnemyClass.LEVIATHAN_BOSS) EnemyAiState.ATTACK else EnemyAiState.PATROL
                )
            }
            if (obj.type == ObjectiveType.DEFEAT_BOSS) {
                onAudioCue(AudioCue.ENEMY_ROAR)
                val boss = enemies.firstOrNull { it.isBoss }
                if (boss?.archetype == EnemyClass.LEVIATHAN_BOSS) {
                    triggerBossWarning("MATRIARCA LEVIATÃ EMERGIU — FASE 1: DESCARGA PSIÔNICA")
                } else {
                    triggerBossWarning("COLOSSO DO ABISMO EMERGIU — FASE 1: BLINDAGEM SÍSMICA")
                }
            }
        }
    }

    fun update(dtRaw: Float, currentFps: Int = 60) {
        measuredFps = currentFps
        if (paused || missionEndState != MissionEndState.PLAYING) return
        val dt = Math3D.clamp(dtRaw, 0.001f, 0.05f)
        elapsedSec += dt

        updateWeather(dt)

        if (cutscene.active) {
            cutscene.elapsedSec += dt
            val t = (cutscene.elapsedSec / cutscene.durationSec).coerceIn(0f, 1f)
            val smooth = t * t * (3f - 2f * t)
            camEye = Vec3(
                Math3D.lerp(cutscene.startEye.x, cutscene.endEye.x, smooth),
                Math3D.lerp(cutscene.startEye.y, cutscene.endEye.y, smooth),
                Math3D.lerp(cutscene.startEye.z, cutscene.endEye.z, smooth)
            )
            val targetEnd = Vec3(player.x, 1.6f, player.z - 6f)
            camTarget = Vec3(
                Math3D.lerp(cutscene.lookTarget.x, targetEnd.x, smooth),
                Math3D.lerp(cutscene.lookTarget.y, targetEnd.y, smooth),
                Math3D.lerp(cutscene.lookTarget.z, targetEnd.z, smooth)
            )
            camFovDeg = Math3D.lerp(54f, 60f, smooth)
            if (t >= 1f) {
                cutscene.active = false
            }
            return
        }

        updateTimersAndDialogues(dt)
        updatePlayerMovementAndCover(dt)
        updateWeaponsAndCombat(dt)
        updateAllySquadmate(dt)
        updateTurrets(dt)
        updateProjectiles(dt)
        updateEnemiesAndBoss(dt)
        updateParticlesAndTracers(dt)
        if (gameMode == GameMode.HORDE) {
            updateHordeProgression(dt)
        } else {
            updateObjectives()
        }
        updateCamera(dt)
    }

    private fun updateWeather(dt: Float) {
        val weather = level.chapter.biome.weather
        val activeCount = settings.graphicsQuality.weatherParticleCount.coerceIn(0, weatherParticles.size)
        for (i in 0 until activeCount) {
            val wp = weatherParticles[i]
            wp.x += wp.vx * dt
            wp.y += wp.vy * dt
            wp.z += wp.vz * dt
            val outOfRange = abs(wp.x - player.x) > 20f || abs(wp.z - player.z) > 20f
            val hitBounds = when (weather) {
                WeatherType.RAIN, WeatherType.STORM_RAIN -> wp.y < 0.1f
                WeatherType.ASH_EMBERS -> wp.y > 14f
                WeatherType.SPORES -> wp.y < 0.2f || wp.y > 12f
            }
            if (outOfRange || hitBounds) {
                val fresh = createWeatherParticle(weather, randomY = false)
                wp.x = fresh.x; wp.y = fresh.y; wp.z = fresh.z
                wp.vx = fresh.vx; wp.vy = fresh.vy; wp.vz = fresh.vz
                wp.length = fresh.length
            }
        }
    }

    private fun updateTimersAndDialogues(dt: Float) {
        if (hitMarkerTimer > 0f) hitMarkerTimer = (hitMarkerTimer - dt).coerceAtLeast(0f)
        if (camShakeTimer > 0f) camShakeTimer = (camShakeTimer - dt).coerceAtLeast(0f)
        if (player.meleeCooldown > 0f) player.meleeCooldown = (player.meleeCooldown - dt).coerceAtLeast(0f)
        if (player.meleeTimer > 0f) player.meleeTimer = (player.meleeTimer - dt).coerceAtLeast(0f)
        if (player.executionTimer > 0f) player.executionTimer = (player.executionTimer - dt).coerceAtLeast(0f)
        if (player.hordeDamageBuffTimer > 0f) player.hordeDamageBuffTimer = (player.hordeDamageBuffTimer - dt).coerceAtLeast(0f)

        if (dynamicLightTimer > 0f) {
            dynamicLightTimer = (dynamicLightTimer - dt).coerceAtLeast(0f)
            if (dynamicLightTimer <= 0f) dynamicLightColor = floatArrayOf(0f, 0f, 0f)
        }
        if (checkpointBannerTimer > 0f) {
            checkpointBannerTimer -= dt
            if (checkpointBannerTimer <= 0f) checkpointBannerText = null
        }
        if (bossWarningTimer > 0f) {
            bossWarningTimer -= dt
            if (bossWarningTimer <= 0f) bossWarningText = null
        }

        val arcIt = damageArcs.iterator()
        while (arcIt.hasNext()) {
            val a = arcIt.next()
            a.timer -= dt
            if (a.timer <= 0f) arcIt.remove()
        }

        if (activeDialogue != null) {
            dialogueTimer -= dt
            if (dialogueTimer <= 0f) activeDialogue = null
        }
        if (activeDialogue == null && dialogueQueue.isNotEmpty()) {
            val next = dialogueQueue.removeFirst()
            activeDialogue = next
            dialogueTimer = next.durationSec
        }

        // DBNO bleedout countdown
        if (player.downed && !player.dead) {
            player.bleedoutTimer -= dt
            if (player.bleedoutTimer <= 0f) {
                triggerFinalDefeat()
            }
            return
        }

        // Regenerative tactical shield after 3.5s out of fire
        player.timeSinceDamaged += dt
        if (player.timeSinceDamaged >= 3.5f && player.shield < player.maxShield && !player.dead) {
            player.shield = (player.shield + 18f * dt).coerceAtMost(player.maxShield)
        }
    }

    private fun updatePlayerMovementAndCover(dt: Float) {
        val (lookYaw, lookPitch) = input.consumeLookDelta()
        val scopeFactor = if (player.aiming && activeWeapon.spec.category == WeaponCategory.SNIPER) 0.34f else if (player.aiming) 0.58f else 1.0f
        val sens = settings.aimSensitivity * scopeFactor
        player.yawDeg = (player.yawDeg + lookYaw * sens) % 360f
        player.pitchDeg = Math3D.clamp(player.pitchDeg + lookPitch * sens, -38f, 32f)

        if (input.swapShoulderPressed) {
            input.swapShoulderPressed = false
            player.cameraShoulderSign = -player.cameraShoulderSign
        }

        player.recoilPitchOffset = Math3D.lerp(player.recoilPitchOffset, 0f, dt * 11f)
        player.aiming = input.aiming && !player.downed && player.rollTimer <= 0f && player.vaultTimer <= 0f && player.coverDashTimer <= 0f

        // Soft tactical ADS aim-assist / target magnetism for fluid mobile gunplay
        if ((player.aiming || input.firing) && !player.downed && !player.dead && abs(lookYaw) < 8f) {
            applyTacticalAimAssist(dt)
        }

        // If player is Downed (DBNO), allow slow tactical crawl toward cover/ally
        if (player.downed) {
            player.animState = PlayerAnimState.DOWNED
            player.velX = 0f; player.velZ = 0f; player.speedRatio = 0f; player.turnBankDeg = 0f
            val yawRad = Math.toRadians(player.yawDeg.toDouble())
            val wishX = cos(yawRad).toFloat() * input.moveX + sin(yawRad).toFloat() * input.moveY
            val wishZ = sin(yawRad).toFloat() * input.moveX - cos(yawRad).toFloat() * input.moveY
            val len = sqrt(wishX * wishX + wishZ * wishZ)
            if (len > 0.1f) {
                val (rx, rz) = Math3D.resolveCircleCollisions(
                    player.x + (wishX / len) * 1.15f * dt,
                    player.z + (wishZ / len) * 1.15f * dt,
                    0.48f, level.blocks
                )
                player.x = Math3D.clamp(rx, -level.arenaHalfX + 1.2f, level.arenaHalfX - 1.2f)
                player.z = Math3D.clamp(rz, -level.arenaHalfZ + 1.2f, level.arenaHalfZ - 1.2f)
            }
            return
        }

        // Cover Vault parabolic arc interpolation
        if (player.vaultTimer > 0f) {
            player.vaultTimer = (player.vaultTimer - dt).coerceAtLeast(0f)
            val progress = 1f - (player.vaultTimer / player.vaultTotal).coerceIn(0f, 1f)
            player.x = Math3D.lerp(player.vaultStartX, player.vaultEndX, progress)
            player.z = Math3D.lerp(player.vaultStartZ, player.vaultEndZ, progress)
            player.y = sin(progress * PI).toFloat() * 1.18f
            player.animState = PlayerAnimState.VAULT
            player.animTime += dt * 11f
            player.speedRatio = 0.8f
            if (player.vaultTimer <= 0f) {
                player.y = 0f
                player.animState = PlayerAnimState.IDLE
            }
            return
        }

        // Execution lock brief dramatic strike
        if (player.executionTimer > 0f) {
            player.animState = PlayerAnimState.EXECUTION
            player.animTime += dt * 14f
            player.velX = 0f; player.velZ = 0f; player.speedRatio = 0f
            return
        }

        nearbyCoverCandidate = Math3D.findNearestCoverCandidate(player.x, player.z, 2.3f, level.blocks)
        switchCoverCandidate = if (player.inCover) {
            Math3D.findNearestCoverCandidate(player.x, player.z, 6.2f, level.blocks, excludeBlockId = player.coverBlock?.id)
        } else null

        if (input.crouchPressed) {
            input.crouchPressed = false
            if (!player.inCover) {
                val activeSprintIntent = input.sprinting || input.moveY > 0.85f
                // Sprint + Crouch triggers Tactical Power Slide!
                if (activeSprintIntent && player.sprinting && player.speedRatio > 0.58f && player.stamina >= 16f && player.slideTimer <= 0f) {
                    player.stamina = (player.stamina - 16f).coerceAtLeast(0f)
                    player.slideTimer = 0.54f
                    player.sprinting = false
                    player.crouching = true
                    val vLen = sqrt(player.velX * player.velX + player.velZ * player.velZ)
                    if (vLen > 0.25f) {
                        player.slideDirX = player.velX / vLen
                        player.slideDirZ = player.velZ / vLen
                    } else {
                        val yawRad = Math.toRadians(player.yawDeg.toDouble())
                        player.slideDirX = sin(yawRad).toFloat()
                        player.slideDirZ = -cos(yawRad).toFloat()
                    }
                    onAudioCue(AudioCue.COVER_SNAP)
                    spawnImpactParticles(Vec3(player.x, 0.14f, player.z), floatArrayOf(0.56f, 0.54f, 0.50f), 7)
                } else {
                    player.crouching = !player.crouching
                }
            } else {
                exitCover()
            }
        }

        if (input.coverPressed) {
            input.coverPressed = false
            handleCoverOrRollAction()
        }

        if (player.coverDashTimer > 0f) {
            player.coverDashTimer = (player.coverDashTimer - dt).coerceAtLeast(0f)
            player.x = Math3D.lerp(player.x, player.coverDashTargetX, dt * 13f)
            player.z = Math3D.lerp(player.z, player.coverDashTargetZ, dt * 13f)
            player.animState = PlayerAnimState.SPRINT
            player.animTime += dt * 10f
            player.speedRatio = 1.0f
            return
        }

        // Tactical Power Slide physics (allows hip-fire / ADS while sliding!)
        if (player.slideTimer > 0f) {
            player.slideTimer = (player.slideTimer - dt).coerceAtLeast(0f)
            val progress = 1f - (player.slideTimer / 0.54f).coerceIn(0f, 1f)
            val slideSpeed = Math3D.lerp(10.6f, 3.0f, progress * progress)
            val stepX = player.slideDirX * slideSpeed * dt
            val stepZ = player.slideDirZ * slideSpeed * dt
            val (rx, rz) = Math3D.resolveCircleCollisions(player.x + stepX, player.z + stepZ, 0.48f, level.blocks)
            player.x = Math3D.clamp(rx, -level.arenaHalfX + 1.2f, level.arenaHalfX - 1.2f)
            player.z = Math3D.clamp(rz, -level.arenaHalfZ + 1.2f, level.arenaHalfZ - 1.2f)
            player.velX = player.slideDirX * slideSpeed
            player.velZ = player.slideDirZ * slideSpeed
            player.speedRatio = (slideSpeed / 7.8f).coerceIn(0f, 1.25f)
            val targetFace = if (player.aiming || input.firing) player.yawDeg else Math3D.yawDegFromDir(player.slideDirX, player.slideDirZ)
            player.facingYawDeg = Math3D.lerpAngleDeg(player.facingYawDeg, targetFace, dt * 14f)
            player.turnBankDeg = Math3D.lerp(player.turnBankDeg, 0f, dt * 10f)
            player.animState = PlayerAnimState.SLIDE
            player.animTime += dt * 8f
            if (Random.nextFloat() < 0.45f) {
                spawnImpactParticles(Vec3(player.x, 0.12f, player.z), floatArrayOf(0.50f, 0.48f, 0.45f), 2)
            }
            return
        }

        if (player.rollTimer > 0f) {
            player.rollTimer = (player.rollTimer - dt).coerceAtLeast(0f)
            val rollSpeed = 9.2f
            val (rx, rz) = Math3D.resolveCircleCollisions(
                player.x + player.rollDirX * rollSpeed * dt,
                player.z + player.rollDirZ * rollSpeed * dt,
                0.48f, level.blocks
            )
            player.x = Math3D.clamp(rx, -level.arenaHalfX + 1.2f, level.arenaHalfX - 1.2f)
            player.z = Math3D.clamp(rz, -level.arenaHalfZ + 1.2f, level.arenaHalfZ - 1.2f)
            player.velX = player.rollDirX * rollSpeed
            player.velZ = player.rollDirZ * rollSpeed
            player.speedRatio = 1.0f
            player.animState = PlayerAnimState.ROLL
            player.animTime += dt * 12f
            return
        }

        val moveX = Math3D.clamp(input.moveX, -1f, 1f)
        val moveY = Math3D.clamp(input.moveY, -1f, 1f)
        val moveMag = sqrt(moveX * moveX + moveY * moveY).coerceAtMost(1f)

        val yawRad = Math.toRadians(player.yawDeg.toDouble())
        val fwdX = sin(yawRad).toFloat(); val fwdZ = -cos(yawRad).toFloat()
        val rightX = cos(yawRad).toFloat(); val rightZ = sin(yawRad).toFloat()

        val wishX = rightX * moveX + fwdX * moveY
        val wishZ = rightZ * moveX + fwdZ * moveY

        if (player.inCover && player.coverBlock != null) {
            val blk = player.coverBlock!!
            if (blk.destroyed) {
                exitCover()
            } else {
                val pullAwayDot = wishX * player.coverNormalX + wishZ * player.coverNormalZ
                if (pullAwayDot > 0.72f && !player.aiming && !input.firing) {
                    exitCover()
                } else {
                    val slideInput = wishX * player.coverTangentX + wishZ * player.coverTangentZ
                    val slideSpeed = 3.9f
                    player.velX = 0f; player.velZ = 0f
                    player.speedRatio = abs(slideInput).coerceIn(0f, 1f) * 0.5f
                    player.turnBankDeg = Math3D.lerp(player.turnBankDeg, 0f, dt * 10f)
                    if (abs(slideInput) > 0.1f && !player.peekingFromCover) {
                        val nextX = player.x + player.coverTangentX * slideInput * slideSpeed * dt
                        val nextZ = player.z + player.coverTangentZ * slideInput * slideSpeed * dt
                        if (abs(player.coverTangentX) > 0.5f) {
                            player.x = Math3D.clamp(nextX, player.coverMinSlide, player.coverMaxSlide)
                        } else {
                            player.z = Math3D.clamp(nextZ, player.coverMinSlide, player.coverMaxSlide)
                        }
                        player.animTime += dt * 6.5f
                    }
                    player.peekingFromCover = player.aiming || input.firing
                    player.facingYawDeg = if (player.peekingFromCover) {
                        Math3D.lerpAngleDeg(player.facingYawDeg, player.yawDeg, dt * 16f)
                    } else {
                        Math3D.lerpAngleDeg(player.facingYawDeg, Math3D.yawDegFromDir(player.coverNormalX, player.coverNormalZ), dt * 12f)
                    }
                    player.animState = when {
                        player.meleeTimer > 0f -> PlayerAnimState.MELEE
                        player.reloadTimer > 0f -> PlayerAnimState.RELOAD
                        player.peekingFromCover && blk.coverHeight == CoverHeight.LOW -> PlayerAnimState.COVER_PEEK_TOP
                        player.peekingFromCover -> PlayerAnimState.COVER_PEEK_SIDE
                        abs(slideInput) > 0.15f -> PlayerAnimState.COVER_MOVE
                        else -> PlayerAnimState.COVER_IDLE
                    }
                    player.stamina = (player.stamina + 28f * dt).coerceAtMost(100f)
                    return
                }
            }
        }

        val wantsSprint = (input.sprinting || moveY > 0.90f) && !player.aiming && !player.crouching && moveMag > 0.5f && player.stamina > 6f
        player.sprinting = wantsSprint
        player.stamina = if (wantsSprint) (player.stamina - 22f * dt).coerceAtLeast(0f) else (player.stamina + 22f * dt).coerceAtMost(100f)

        val targetSpeed = when {
            player.aiming -> 2.85f
            player.crouching -> 3.15f
            player.sprinting -> 7.8f
            moveMag < 0.55f -> 3.35f
            else -> 5.55f
        }

        val wishLen = sqrt(wishX * wishX + wishZ * wishZ)
        val desiredVx = if (moveMag > 0.06f && wishLen > 0.001f) (wishX / wishLen) * targetSpeed * moveMag else 0f
        val desiredVz = if (moveMag > 0.06f && wishLen > 0.001f) (wishZ / wishLen) * targetSpeed * moveMag else 0f

        // Fluid grounded inertia: crisp acceleration, natural deceleration without robotic instant-stop
        val accelRate = if (moveMag > 0.06f) 15.5f else 13.5f
        val velBlend = (dt * accelRate).coerceIn(0f, 1f)
        player.velX = Math3D.lerp(player.velX, desiredVx, velBlend)
        player.velZ = Math3D.lerp(player.velZ, desiredVz, velBlend)

        val curSpeed = sqrt(player.velX * player.velX + player.velZ * player.velZ)
        player.speedRatio = (curSpeed / 7.8f).coerceIn(0f, 1.15f)

        if (curSpeed > 0.08f) {
            val (rx, rz) = Math3D.resolveCircleCollisions(
                player.x + player.velX * dt,
                player.z + player.velZ * dt,
                0.48f, level.blocks
            )
            player.x = Math3D.clamp(rx, -level.arenaHalfX + 1.2f, level.arenaHalfX - 1.2f)
            player.z = Math3D.clamp(rz, -level.arenaHalfZ + 1.2f, level.arenaHalfZ - 1.2f)

            val targetFace = if (player.aiming || input.firing) player.yawDeg else Math3D.yawDegFromDir(player.velX, player.velZ)
            player.facingYawDeg = Math3D.lerpAngleDeg(player.facingYawDeg, targetFace, dt * 13.5f)
            player.animTime += dt * (curSpeed * 1.48f)

            // Dynamic torso banking into strafes & turns
            val faceRad = Math.toRadians(player.facingYawDeg.toDouble())
            val fRightX = cos(faceRad).toFloat(); val fRightZ = sin(faceRad).toFloat()
            val lateralVel = player.velX * fRightX + player.velZ * fRightZ
            val desiredBank = Math3D.clamp(lateralVel * 1.9f + lookYaw * 0.42f, -13f, 13f)
            player.turnBankDeg = Math3D.lerp(player.turnBankDeg, desiredBank, dt * 10f)

            footstepTimer -= dt
            if (footstepTimer <= 0f) {
                footstepTimer = if (player.sprinting) 0.27f else 0.43f
                onAudioCue(AudioCue.FOOTSTEP)
            }
        } else {
            player.velX = 0f; player.velZ = 0f; player.speedRatio = 0f
            player.turnBankDeg = Math3D.lerp(player.turnBankDeg, 0f, dt * 12f)
            if (player.aiming || input.firing) {
                player.facingYawDeg = Math3D.lerpAngleDeg(player.facingYawDeg, player.yawDeg, dt * 16f)
            }
        }

        player.animState = when {
            player.meleeTimer > 0f -> PlayerAnimState.MELEE
            player.reloadTimer > 0f -> PlayerAnimState.RELOAD
            player.crouching -> PlayerAnimState.CROUCH
            curSpeed <= 0.25f -> PlayerAnimState.IDLE
            player.sprinting -> PlayerAnimState.SPRINT
            curSpeed < 3.6f || player.aiming -> PlayerAnimState.WALK
            else -> PlayerAnimState.RUN
        }
    }

    private fun applyTacticalAimAssist(dt: Float) {
        var bestYawDiff = 7.0f
        var bestPitchDiff = 6.0f
        var bestScore = Float.MAX_VALUE
        var found = false

        for (e in enemies) {
            if (!e.alive) continue
            val targetH = when (e.archetype) {
                EnemyClass.SKITTERER -> 0.58f
                EnemyClass.JUGGERNAUT -> 1.55f
                EnemyClass.COLOSSUS_BOSS -> 2.35f
                EnemyClass.LEVIATHAN_BOSS -> 2.15f
                else -> 1.22f
            }
            val tx = e.x - camEye.x
            val ty = targetH - camEye.y
            val tz = e.z - camEye.z
            val horiz = sqrt(tx * tx + tz * tz).coerceAtLeast(0.01f)
            val dist = sqrt(tx * tx + ty * ty + tz * tz)
            if (dist < 1.2f || dist > 48f) continue

            val targetYaw = Math3D.yawDegFromDir(tx, tz)
            val targetPitch = Math.toDegrees(atan2(ty.toDouble(), horiz.toDouble())).toFloat()

            var dYaw = (targetYaw - player.yawDeg) % 360f
            if (dYaw > 180f) dYaw -= 360f
            if (dYaw < -180f) dYaw += 360f
            val dPitch = targetPitch - player.pitchDeg

            if (abs(dYaw) < 6.8f && abs(dPitch) < 5.6f) {
                val coneScore = abs(dYaw) + abs(dPitch) * 1.15f
                if (coneScore < bestScore) {
                    val dir = Vec3(tx / dist, ty / dist, tz / dist)
                    val blocked = Math3D.raycastWorld(camEye, dir, (dist - 0.55f).coerceAtLeast(0.2f), level.blocks, ignoreLowCover = false)
                    if (blocked == null) {
                        bestScore = coneScore
                        bestYawDiff = dYaw
                        bestPitchDiff = dPitch
                        found = true
                    }
                }
            }
        }

        if (found) {
            val strength = if (player.aiming) 4.2f else 2.0f
            val step = (dt * strength).coerceIn(0f, 0.25f)
            player.yawDeg = (player.yawDeg + bestYawDiff * step) % 360f
            player.pitchDeg = Math3D.clamp(player.pitchDeg + bestPitchDiff * step, -38f, 32f)
        }
    }

    fun tryVaultCover(): Boolean {
        val blk = player.coverBlock ?: return false
        if (!player.inCover || blk.coverHeight != CoverHeight.LOW) return false

        // Compute landing spot directly across the low cover barrier
        val thickness = if (abs(player.coverNormalX) > 0.5f) blk.halfX * 2f else blk.halfZ * 2f
        val leapDist = thickness + 1.15f
        val endX = Math3D.clamp(player.x - player.coverNormalX * leapDist, -level.arenaHalfX + 1.5f, level.arenaHalfX - 1.5f)
        val endZ = Math3D.clamp(player.z - player.coverNormalZ * leapDist, -level.arenaHalfZ + 1.5f, level.arenaHalfZ - 1.5f)

        exitCover()
        player.vaultStartX = player.x
        player.vaultStartZ = player.z
        player.vaultEndX = endX
        player.vaultEndZ = endZ
        player.vaultTotal = 0.38f
        player.vaultTimer = 0.38f
        player.animState = PlayerAnimState.VAULT
        onAudioCue(AudioCue.VAULT_LEAP)
        return true
    }

    fun handleCoverOrRollAction() {
        if (player.downed) return
        if (player.inCover) {
            // Pushing forward into low cover vaults cleanly over it!
            if (player.coverBlock?.coverHeight == CoverHeight.LOW && input.moveY > 0.45f) {
                if (tryVaultCover()) return
            }
            val switchTarget = switchCoverCandidate
            if (switchTarget != null) {
                attachToCover(switchTarget, dash = true)
            } else {
                exitCover()
            }
            return
        }
        val candidate = nearbyCoverCandidate
        if (candidate != null) {
            attachToCover(candidate, dash = false)
        } else if (player.stamina >= 22f && player.rollTimer <= 0f) {
            player.stamina = (player.stamina - 22f).coerceAtLeast(0f)
            val yawRad = Math.toRadians(player.yawDeg.toDouble())
            val fwdX = sin(yawRad).toFloat(); val fwdZ = -cos(yawRad).toFloat()
            val rightX = cos(yawRad).toFloat(); val rightZ = sin(yawRad).toFloat()
            val rx = rightX * input.moveX + fwdX * input.moveY
            val rz = rightZ * input.moveX + fwdZ * input.moveY
            val rLen = sqrt(rx * rx + rz * rz)
            if (rLen > 0.2f) {
                player.rollDirX = rx / rLen; player.rollDirZ = rz / rLen
            } else {
                player.rollDirX = fwdX; player.rollDirZ = fwdZ
            }
            player.rollTimer = 0.42f
            player.crouching = false
            onAudioCue(AudioCue.COVER_SNAP)
        }
    }

    private fun attachToCover(c: CoverCandidate, dash: Boolean) {
        player.inCover = true
        player.crouching = false
        player.sprinting = false
        player.coverBlock = c.block
        player.coverNormalX = c.normalX
        player.coverNormalZ = c.normalZ
        player.coverTangentX = c.tangentX
        player.coverTangentZ = c.tangentZ
        player.coverMinSlide = c.minSlide
        player.coverMaxSlide = c.maxSlide
        if (dash) {
            player.coverDashTargetX = c.snapX
            player.coverDashTargetZ = c.snapZ
            player.coverDashTimer = 0.24f
            player.animState = PlayerAnimState.SPRINT
        } else {
            player.x = c.snapX
            player.z = c.snapZ
            player.animState = PlayerAnimState.COVER_IDLE
        }
        onAudioCue(AudioCue.COVER_SNAP)
    }

    private fun exitCover() {
        player.inCover = false
        player.coverBlock = null
        player.peekingFromCover = false
        if (player.rollTimer <= 0f && player.vaultTimer <= 0f) {
            player.animState = PlayerAnimState.IDLE
        }
    }

    fun findExecutableEnemy(): EnemyEntity? {
        var best: EnemyEntity? = null
        var bestDistSq = 3.4f * 3.4f
        for (e in enemies) {
            if (!e.alive || e.isBoss) continue
            if (e.hp > e.maxHp * 0.40f && e.hp > 45f) continue
            val dx = e.x - player.x
            val dz = e.z - player.z
            val dSq = dx * dx + dz * dz
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                best = e
            }
        }
        return best
    }

    fun handleMeleeOrExecution(): Boolean {
        if (player.downed || player.dead || player.meleeCooldown > 0f) return false
        if (player.inCover) exitCover()

        // First check for high-impact Execution on staggered/low-HP non-boss enemy
        val execTarget = findExecutableEnemy()
        if (execTarget != null) {
            player.meleeCooldown = 0.85f
            player.executionTimer = 0.36f
            player.animState = PlayerAnimState.EXECUTION
            player.facingYawDeg = Math3D.yawDegFromDir(execTarget.x - player.x, execTarget.z - player.z)
            meleeExecutions++
            onAudioCue(AudioCue.EXECUTION_IMPACT)
            addCameraShake(0.32f, 0.22f)
            // Execution restores shield & HP + bonus score/scrap
            player.shield = (player.shield + 35f).coerceAtMost(player.maxShield)
            player.hp = (player.hp + 18f).coerceAtMost(player.maxHp)
            if (gameMode == GameMode.HORDE) hordeScrap += 35
            score += 120
            applyDamageToEnemy(execTarget, execTarget.hp + 500f, HitRegion.WEAK_POINT, Vec3(execTarget.x, 1.3f, execTarget.z))
            lastHitFeedback = "EXECUÇÃO TÁTICA! +ESCUDO"
            hitMarkerTimer = 0.85f
            hitMarkerCrit = true
            spawnImpactParticles(Vec3(execTarget.x, 1.2f, execTarget.z), floatArrayOf(1.0f, 0.72f, 0.14f), 18)
            return true
        }

        // Standard Tactical Blade Slash in 3.2m range
        player.meleeCooldown = 0.55f
        player.meleeTimer = 0.28f
        player.animState = PlayerAnimState.MELEE
        onAudioCue(AudioCue.MELEE_SLASH)

        var hitAny = false
        for (e in enemies) {
            if (!e.alive) continue
            val dx = e.x - player.x
            val dz = e.z - player.z
            val d = sqrt(dx * dx + dz * dz)
            if (d <= 3.1f + e.radius) {
                hitAny = true
                applyDamageToEnemy(e, 75f, HitRegion.TORSO, Vec3(e.x, 1.15f, e.z))
                if (e.alive && !e.isBoss) {
                    e.aiState = EnemyAiState.STAGGER
                    e.stateTimer = 0.75f
                }
            }
        }
        return hitAny
    }

    fun computeGrenadeArcPoints(): List<Vec3> {
        if (player.grenades <= 0 || player.downed) return emptyList()
        val origin = computeMuzzleWorldPos() + Vec3(0f, 0.25f, 0f)
        val dir = Math3D.forwardFromYawPitch(player.yawDeg, (player.pitchDeg + 12f).coerceAtMost(36f))
        val speed = 18.5f
        val vx = dir.x * speed
        val vy0 = dir.y * speed + 4.8f
        val vz = dir.z * speed
        val g = 16.0f

        val pts = mutableListOf<Vec3>()
        var t = 0.08f
        while (t <= 2.0f) {
            val px = origin.x + vx * t
            val py = origin.y + vy0 * t - 0.5f * g * t * t
            val pz = origin.z + vz * t
            if (py <= 0.12f) {
                pts += Vec3(px, 0.12f, pz)
                break
            }
            pts += Vec3(px, py, pz)
            t += 0.10f
        }
        return pts
    }

    private fun updateWeaponsAndCombat(dt: Float) {
        if (player.fireCooldown > 0f) player.fireCooldown = (player.fireCooldown - dt).coerceAtLeast(0f)
        if (player.muzzleFlashTimer > 0f) player.muzzleFlashTimer = (player.muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (player.activeReloadBuffTimer > 0f) player.activeReloadBuffTimer = (player.activeReloadBuffTimer - dt).coerceAtLeast(0f)

        if (player.downed) return

        if (input.meleePressed) {
            input.meleePressed = false
            handleMeleeOrExecution()
        }

        if (input.switchWeaponPressed) {
            input.switchWeaponPressed = false
            if (weapons.size > 1) {
                activeWeaponIndex = (activeWeaponIndex + 1) % weapons.size
                player.reloadTimer = 0f
                player.activeReloadAttempted = false
                onAudioCue(AudioCue.COVER_SNAP)
            }
        }

        if (input.reloadPressed) {
            input.reloadPressed = false
            handleReloadInput()
        }
        if (player.reloadTimer > 0f) {
            player.reloadTimer -= dt
            if (player.reloadTimer <= 0f) finishReload(perfect = false)
        }

        if (input.grenadePressed) {
            input.grenadePressed = false
            throwGrenade()
        }

        if (input.interactPressed) {
            input.interactPressed = false
            handleInteract()
        }

        val aimOrigin = computeAimRayOrigin()
        val aimDir = Math3D.forwardFromYawPitch(player.yawDeg, player.pitchDeg + player.recoilPitchOffset)
        val worldHit = Math3D.raycastWorld(aimOrigin, aimDir, activeWeapon.spec.rangeMeters, level.blocks, ignoreLowCover = player.inCover && player.peekingFromCover)
        var closestDist = worldHit?.first ?: activeWeapon.spec.rangeMeters
        var aimedEnemy = false
        for (e in enemies) {
            if (!e.alive) continue
            val res = Math3D.raycastEnemyHitbox(aimOrigin, aimDir, e.x, e.y, e.z, e.radius * 1.15f, e.height, e.isBoss, closestDist)
            if (res != null && res.first < closestDist) {
                closestDist = res.first
                aimedEnemy = true
            }
        }
        targetUnderCrosshair = aimedEnemy
        rangefinderMeters = closestDist.toInt().coerceIn(1, 120)

        if (input.firing && player.fireCooldown <= 0f && player.reloadTimer <= 0f && player.rollTimer <= 0f && player.vaultTimer <= 0f) {
            fireActiveWeapon()
        }
    }

    private fun updateAllySquadmate(dt: Float) {
        if (ally.muzzleFlashTimer > 0f) ally.muzzleFlashTimer = (ally.muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (ally.fireCooldown > 0f) ally.fireCooldown = (ally.fireCooldown - dt).coerceAtLeast(0f)
        ally.animTime += dt * 5f

        if (ally.aiState == AllyAiState.DOWNED) {
            ally.downedTimer += dt
            // Self-stabilizes after 18s if player couldn't reach him
            if (ally.downedTimer >= 18f) {
                ally.hp = ally.maxHp * 0.55f
                ally.shield = ally.maxShield * 0.5f
                ally.aiState = AllyAiState.FOLLOW
                ally.downedTimer = 0f
                onAudioCue(AudioCue.REVIVE_COMPLETE)
            }
            return
        }

        ally.timeSinceDamaged += dt
        if (ally.timeSinceDamaged >= 4f && ally.shield < ally.maxShield) {
            ally.shield = (ally.shield + 14f * dt).coerceAtMost(ally.maxShield)
        }

        // Priority 1: Player is DBNO -> Sprint to revive!
        if (player.downed) {
            ally.aiState = AllyAiState.REVIVING_PLAYER
            val dx = player.x - ally.x
            val dz = player.z - ally.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist > 1.75f) {
                moveAllyTowards(player.x, player.z, 6.4f, dt)
            } else {
                ally.yawDeg = Math3D.yawDegFromDir(dx, dz)
                player.reviveProgress = (player.reviveProgress + dt / 2.4f).coerceIn(0f, 1f)
                if (player.reviveProgress >= 1f) {
                    player.downed = false
                    player.reviveProgress = 0f
                    player.bleedoutTimer = 0f
                    player.revivesRemaining = (player.revivesRemaining - 1).coerceAtLeast(0)
                    player.hp = player.maxHp * 0.68f
                    player.shield = player.maxShield * 0.70f
                    player.animState = PlayerAnimState.IDLE
                    ally.aiState = AllyAiState.COVER_FIRE
                    onAudioCue(AudioCue.REVIVE_COMPLETE)
                    dialogueQueue.addLast(RadioDialogue("CB. MARCUS REYES", "ESQUADRÃO 7", "De pé, Sargento! Estou te dando cobertura — volte para a luta!"))
                }
            }
            return
        }

        // Find nearest visible enemy for suppressing fire
        var target: EnemyEntity? = null
        var bestDist = 30f
        val allyEye = Vec3(ally.x, 1.55f, ally.z)
        for (e in enemies) {
            if (!e.alive) continue
            val d = sqrt((e.x - ally.x) * (e.x - ally.x) + (e.z - ally.z) * (e.z - ally.z))
            if (d < bestDist && Math3D.hasLineOfSight(allyEye, Vec3(e.x, e.height * 0.6f, e.z), level.blocks)) {
                bestDist = d
                target = e
            }
        }

        val desiredX = Math3D.clamp(player.x - 2.6f, -level.arenaHalfX + 2f, level.arenaHalfX - 2f)
        val desiredZ = Math3D.clamp(player.z + 1.4f, -level.arenaHalfZ + 2f, level.arenaHalfZ - 2f)
        val distToPlayer = sqrt((desiredX - ally.x) * (desiredX - ally.x) + (desiredZ - ally.z) * (desiredZ - ally.z))

        if (distToPlayer > 4.2f) {
            ally.aiState = AllyAiState.FOLLOW
            moveAllyTowards(desiredX, desiredZ, 5.2f, dt)
        } else if (target != null) {
            ally.aiState = AllyAiState.COVER_FIRE
            ally.yawDeg = Math3D.lerpAngleDeg(ally.yawDeg, Math3D.yawDegFromDir(target.x - ally.x, target.z - ally.z), dt * 10f)
            if (ally.fireCooldown <= 0f) {
                ally.fireCooldown = 0.58f
                ally.muzzleFlashTimer = 0.06f
                val start = Vec3(ally.x, 1.42f, ally.z)
                val end = Vec3(target.x, target.height * 0.6f, target.z)
                tracers += TracerBeam(start, end, floatArrayOf(0.28f, 0.90f, 1.0f), lifeSec = 0.09f)
                applyDamageToEnemy(target, 16f, HitRegion.TORSO, end, fromPlayer = false)
            }
        } else {
            ally.aiState = AllyAiState.FOLLOW
            ally.yawDeg = Math3D.lerpAngleDeg(ally.yawDeg, player.yawDeg, dt * 5f)
        }
    }

    private fun moveAllyTowards(tx: Float, tz: Float, speed: Float, dt: Float) {
        val dx = tx - ally.x
        val dz = tz - ally.z
        val dist = sqrt(dx * dx + dz * dz)
        if (dist < 0.25f) return
        val (rx, rz) = Math3D.resolveCircleCollisions(
            ally.x + (dx / dist) * speed * dt,
            ally.z + (dz / dist) * speed * dt,
            0.48f, level.blocks
        )
        ally.x = Math3D.clamp(rx, -level.arenaHalfX + 1.5f, level.arenaHalfX - 1.5f)
        ally.z = Math3D.clamp(rz, -level.arenaHalfZ + 1.5f, level.arenaHalfZ - 1.5f)
        ally.yawDeg = Math3D.lerpAngleDeg(ally.yawDeg, Math3D.yawDegFromDir(dx, dz), dt * 9f)
    }

    private fun updateTurrets(dt: Float) {
        for (t in turrets) {
            if (!t.alive) continue
            if (t.fireCooldown > 0f) t.fireCooldown = (t.fireCooldown - dt).coerceAtLeast(0f)
            if (t.muzzleFlashTimer > 0f) t.muzzleFlashTimer = (t.muzzleFlashTimer - dt).coerceAtLeast(0f)
            if (t.ammo <= 0 || t.hp <= 0f) {
                t.alive = false
                continue
            }

            var target: EnemyEntity? = null
            var bestDist = 28f
            val origin = Vec3(t.x, 1.35f, t.z)
            for (e in enemies) {
                if (!e.alive) continue
                val d = sqrt((e.x - t.x) * (e.x - t.x) + (e.z - t.z) * (e.z - t.z))
                if (d < bestDist && Math3D.hasLineOfSight(origin, Vec3(e.x, e.height * 0.55f, e.z), level.blocks)) {
                    bestDist = d
                    target = e
                }
            }
            if (target != null) {
                t.yawDeg = Math3D.lerpAngleDeg(t.yawDeg, Math3D.yawDegFromDir(target.x - t.x, target.z - t.z), dt * 14f)
                if (t.fireCooldown <= 0f) {
                    t.fireCooldown = 0.24f
                    t.muzzleFlashTimer = 0.05f
                    t.ammo--
                    val end = Vec3(target.x, target.height * 0.55f, target.z)
                    tracers += TracerBeam(origin, end, floatArrayOf(1.0f, 0.72f, 0.22f), lifeSec = 0.08f)
                    onAudioCue(AudioCue.TURRET_SHOT)
                    applyDamageToEnemy(target, 18f, HitRegion.TORSO, end, fromPlayer = true)
                }
            }
        }
    }

    fun purchaseHordeItem(type: HordeShopItemType): Boolean {
        if (gameMode != GameMode.HORDE) return false
        val spec = GameCatalog.hordeShopItems.firstOrNull { it.type == type } ?: return false
        if (type == HordeShopItemType.SENTRY_TURRET && turrets.count { it.alive } >= 3) return false
        if (hordeScrap < spec.scrapCost) return false
        hordeScrap -= spec.scrapCost
        when (type) {
            HordeShopItemType.AMMO_REFILL -> {
                weapons.forEach {
                    it.ammoInMag = it.magCapacity
                    it.reserveAmmo = it.spec.maxReserveAmmo
                }
                player.grenades = (player.grenades + 3).coerceAtMost(6)
                lastHitFeedback = "MUNIÇÃO E GRANADAS REABASTECIDAS"
            }
            HordeShopItemType.MEDKIT_SHIELD -> {
                player.hp = player.maxHp
                player.shield = player.maxShield
                lastHitFeedback = "BIO-GEL + ESCUDO 100%"
            }
            HordeShopItemType.SENTRY_TURRET -> {
                val yawRad = Math.toRadians(player.yawDeg.toDouble())
                val tx = Math3D.clamp(player.x + sin(yawRad).toFloat() * 2.2f, -level.arenaHalfX + 2f, level.arenaHalfX - 2f)
                val tz = Math3D.clamp(player.z - cos(yawRad).toFloat() * 2.2f, -level.arenaHalfZ + 2f, level.arenaHalfZ - 2f)
                turrets += TurretEntity(id = nextTurretId++, x = tx, z = tz, yawDeg = player.yawDeg)
                lastHitFeedback = "TORRE SENTINELA 3D INSTALADA!"
            }
            HordeShopItemType.DAMAGE_OVERCHARGE -> {
                player.hordeDamageBuffTimer = 65f
                lastHitFeedback = "SOBRECARGA DE DANO +35% ATIVA!"
            }
            HordeShopItemType.REVIVE_ALLY -> {
                ally.hp = ally.maxHp
                ally.shield = ally.maxShield
                ally.aiState = AllyAiState.FOLLOW
                ally.downedTimer = 0f
                player.revivesRemaining = 2
                lastHitFeedback = "ESQUADRÃO REFORÇADO +2 REVIVES!"
            }
        }
        hitMarkerTimer = 0.8f
        hitMarkerCrit = true
        onAudioCue(AudioCue.ACTIVE_RELOAD_SUCCESS)
        return true
    }

    fun skipHordeIntermission() {
        if (gameMode == GameMode.HORDE && hordeIntermissionTimer > 0f) {
            hordeIntermissionTimer = 0.05f
        }
    }

    private fun updateHordeProgression(dt: Float) {
        if (hordeIntermissionTimer > 0f) {
            hordeIntermissionTimer -= dt
            if (hordeIntermissionTimer <= 0f) {
                hordeIntermissionTimer = 0f
                hordeWave++
                spawnHordeWave(hordeWave)
            }
            return
        }
        if (enemies.none { it.alive }) {
            // Wave cleared!
            hordeScrap += 65 + hordeWave * 15
            score += 350 * hordeWave
            player.revivesRemaining = maxOf(player.revivesRemaining, 1)
            onAudioCue(AudioCue.OBJECTIVE_COMPLETE)
            checkpointBannerText = "ONDA $hordeWave CONCLUÍDA! ESTAÇÃO DE SUPRIMENTOS ABERTA"
            checkpointBannerTimer = 4.0f
            hordeIntermissionTimer = 18.0f
        }
    }

    fun handleReloadInput() {
        val w = activeWeapon
        if (player.reloadTimer > 0f) {
            if (!player.activeReloadAttempted) {
                player.activeReloadAttempted = true
                val progress = 1f - (player.reloadTimer / player.reloadTotal).coerceIn(0f, 1f)
                if (progress in 0.54f..0.72f) {
                    finishReload(perfect = true)
                } else {
                    player.reloadTimer += 0.35f
                }
            }
            return
        }
        if (w.ammoInMag < w.magCapacity && w.reserveAmmo > 0) {
            player.reloadTotal = w.reloadDuration
            player.reloadTimer = w.reloadDuration
            player.activeReloadAttempted = false
            onAudioCue(AudioCue.RELOAD_START)
        }
    }

    private fun finishReload(perfect: Boolean) {
        val w = activeWeapon
        val needed = w.magCapacity - w.ammoInMag
        val loaded = minOf(needed, w.reserveAmmo)
        w.ammoInMag += loaded
        w.reserveAmmo -= loaded
        player.reloadTimer = 0f
        player.activeReloadAttempted = false
        if (perfect) {
            player.activeReloadBuffTimer = 6.0f
            lastHitFeedback = "RECARGA ATIVA +25% DANO"
            hitMarkerTimer = 0.65f
            hitMarkerCrit = true
            onAudioCue(AudioCue.ACTIVE_RELOAD_SUCCESS)
        }
    }

    fun fireActiveWeapon() {
        val w = activeWeapon
        if (w.ammoInMag <= 0) {
            handleReloadInput()
            return
        }
        w.ammoInMag--
        shotsFired++
        player.fireCooldown = 60f / w.spec.fireRateRpm
        player.muzzleFlashTimer = 0.06f

        val buffMult = (if (player.activeReloadBuffTimer > 0f) 1.25f else 1.0f) *
            (if (player.hordeDamageBuffTimer > 0f) 1.35f else 1.0f)
        val muzzlePos = computeMuzzleWorldPos()
        val aimOrigin = computeAimRayOrigin()
        val baseDir = Math3D.forwardFromYawPitch(player.yawDeg, player.pitchDeg + player.recoilPitchOffset)

        dynamicLightPos = muzzlePos
        dynamicLightColor = if (w.spec.category == WeaponCategory.EXPERIMENTAL) {
            floatArrayOf(0.2f, 0.88f, 1.0f)
        } else {
            floatArrayOf(1.0f, 0.72f, 0.30f)
        }
        dynamicLightTimer = 0.08f

        player.recoilPitchOffset = (player.recoilPitchOffset + w.recoilKick * (if (player.aiming) 0.65f else 1.0f)).coerceAtMost(7.5f)
        addCameraShake(0.08f, w.recoilKick * 0.035f)
        playWeaponAudio(w.spec.category)
        alertEnemiesToNoise(player.x, player.z, 26f)

        if (w.spec.category == WeaponCategory.EXPLOSIVE) {
            val speed = 28f
            projectiles += ProjectileEntity(
                x = muzzlePos.x, y = muzzlePos.y, z = muzzlePos.z,
                vx = baseDir.x * speed, vy = baseDir.y * speed + 3.2f, vz = baseDir.z * speed,
                fromPlayer = true,
                damage = w.effectiveDamage * buffMult,
                explosiveRadius = w.spec.explosiveRadius,
                gravity = 12.5f,
                colorRgb = floatArrayOf(1.0f, 0.45f, 0.14f),
                scale = 0.22f
            )
            return
        }

        val spreadMult = when {
            player.aiming -> 0.35f
            player.inCover -> 0.55f
            player.crouching -> 0.65f
            else -> 1.15f
        }
        val tracerColor = if (w.spec.category == WeaponCategory.EXPERIMENTAL) {
            floatArrayOf(0.18f, 0.92f, 1.0f)
        } else {
            floatArrayOf(1.0f, 0.85f, 0.42f)
        }

        var connectedAnyPellet = false
        for (p in 0 until w.spec.pellets) {
            val spreadRad = Math.toRadians((w.spec.spreadDeg * spreadMult).toDouble()).toFloat()
            val dir = Vec3(
                baseDir.x + (Random.nextFloat() - 0.5f) * 2f * spreadRad,
                baseDir.y + (Random.nextFloat() - 0.5f) * 2f * spreadRad,
                baseDir.z + (Random.nextFloat() - 0.5f) * 2f * spreadRad
            ).normalized()

            val worldHit = Math3D.raycastWorld(
                aimOrigin, dir, w.spec.rangeMeters, level.blocks,
                ignoreLowCover = player.inCover && player.peekingFromCover
            )
            var bestDist = worldHit?.first ?: w.spec.rangeMeters
            var hitEnemy: EnemyEntity? = null
            var hitRegion: HitRegion = HitRegion.TORSO

            for (e in enemies) {
                if (!e.alive) continue
                val res = Math3D.raycastEnemyHitbox(aimOrigin, dir, e.x, e.y, e.z, e.radius, e.height, e.isBoss, bestDist)
                if (res != null && res.first < bestDist) {
                    bestDist = res.first
                    hitEnemy = e
                    hitRegion = res.second
                }
            }

            val hitPoint = aimOrigin + dir * bestDist
            tracers += TracerBeam(muzzlePos, hitPoint, tracerColor)

            if (hitEnemy != null) {
                connectedAnyPellet = true
                val armorFactor = if (hitRegion == HitRegion.HEAD || hitRegion == HitRegion.WEAK_POINT) {
                    1.0f
                } else {
                    (hitEnemy.archetype.armorMultiplier * w.spec.armorPiercing).coerceAtMost(1.25f)
                }
                val finalDamage = w.effectiveDamage * buffMult * hitRegion.multiplier * armorFactor
                applyDamageToEnemy(hitEnemy, finalDamage, hitRegion, hitPoint, fromPlayer = true)
                if (w.spec.explosiveRadius > 0f) {
                    triggerExplosion(hitPoint, w.spec.explosiveRadius, w.effectiveDamage * 0.45f, fromPlayer = true)
                }
            } else if (worldHit != null) {
                val blk = worldHit.second
                spawnImpactParticles(hitPoint, floatArrayOf(0.95f, 0.78f, 0.42f), 5)
                if (blk.destructible && !blk.destroyed) {
                    damageWorldBlock(blk, w.effectiveDamage * buffMult)
                }
            }
        }

        if (connectedAnyPellet) shotsHit++
        if (w.ammoInMag <= 0 && w.reserveAmmo > 0) handleReloadInput()
    }

    fun throwGrenade() {
        if (player.grenades <= 0 || player.dead || player.downed) return
        player.grenades--
        val origin = computeMuzzleWorldPos()
        val dir = Math3D.forwardFromYawPitch(player.yawDeg, (player.pitchDeg + 12f).coerceAtMost(36f))
        val speed = 18.5f
        projectiles += ProjectileEntity(
            x = origin.x, y = origin.y + 0.25f, z = origin.z,
            vx = dir.x * speed, vy = dir.y * speed + 4.8f, vz = dir.z * speed,
            fromPlayer = true,
            damage = 165f,
            explosiveRadius = 6.2f,
            gravity = 16.0f,
            colorRgb = floatArrayOf(0.25f, 0.95f, 0.45f),
            scale = 0.20f,
            lifeSec = 2.0f
        )
        onAudioCue(AudioCue.LAUNCHER_SHOT)
    }

    fun isNearDownedAlly(): Boolean {
        if (ally.aiState != AllyAiState.DOWNED) return false
        val dx = player.x - ally.x
        val dz = player.z - ally.z
        return dx * dx + dz * dz <= 3.2f * 3.2f
    }

    fun findNearbyInteractable(): WorldBlock? {
        var best: WorldBlock? = null
        var bestDistSq = 3.2f * 3.2f
        for (b in level.blocks) {
            if (b.destroyed || b.interacted) continue
            val interactable = b.style == BlockStyle.AMMO_CACHE ||
                b.style == BlockStyle.MEDKIT_STATION ||
                (gameMode == GameMode.CAMPAIGN && (b.style == BlockStyle.TERMINAL || b.style == BlockStyle.EXTRACTION_BEACON))
            if (!interactable) continue
            val dx = player.x - b.cx
            val dz = player.z - b.cz
            val dSq = dx * dx + dz * dz
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                best = b
            }
        }
        return best
    }

    fun handleInteract() {
        if (isNearDownedAlly()) {
            ally.hp = ally.maxHp * 0.75f
            ally.shield = ally.maxShield
            ally.aiState = AllyAiState.FOLLOW
            ally.downedTimer = 0f
            lastHitFeedback = "CB. MARCUS REYES REANIMADO!"
            hitMarkerTimer = 0.9f
            hitMarkerCrit = true
            onAudioCue(AudioCue.REVIVE_COMPLETE)
            return
        }
        val target = findNearbyInteractable() ?: return
        when (target.style) {
            BlockStyle.AMMO_CACHE -> {
                weapons.forEach { it.reserveAmmo = it.spec.maxReserveAmmo }
                player.grenades = 3
                target.interacted = true
                lastHitFeedback = "MUNIÇÃO E GRANADAS REABASTECIDAS"
                hitMarkerTimer = 0.9f
                hitMarkerCrit = false
                onAudioCue(AudioCue.ACTIVE_RELOAD_SUCCESS)
            }
            BlockStyle.MEDKIT_STATION -> {
                player.hp = player.maxHp
                player.shield = player.maxShield
                target.interacted = true
                lastHitFeedback = "INTEGRIDADE RESTAURADA 100%"
                hitMarkerTimer = 0.9f
                hitMarkerCrit = false
                onAudioCue(AudioCue.ACTIVE_RELOAD_SUCCESS)
            }
            BlockStyle.TERMINAL, BlockStyle.EXTRACTION_BEACON -> {
                target.interacted = true
                score += 250
                onAudioCue(AudioCue.OBJECTIVE_COMPLETE)
                checkpointBannerText = "SISTEMA ATIVADO — CHECKPOINT SALVO"
                checkpointBannerTimer = 3.5f
                advanceCheckpointIfAvailable()
            }
            else -> Unit
        }
    }

    private fun applyDamageToEnemy(
        enemy: EnemyEntity,
        damage: Float,
        region: HitRegion,
        hitPos: Vec3,
        fromPlayer: Boolean = true
    ) {
        if (!enemy.alive) return
        enemy.hp -= damage
        enemy.hitFlashTimer = 0.14f
        if (enemy.aiState == EnemyAiState.PATROL || enemy.aiState == EnemyAiState.INVESTIGATE) {
            enemy.aiState = EnemyAiState.ATTACK
        } else if (damage > 35f && !enemy.isBoss && enemy.archetype != EnemyClass.JUGGERNAUT) {
            enemy.aiState = EnemyAiState.STAGGER
            enemy.stateTimer = 0.35f
        }

        val isCrit = region == HitRegion.HEAD || region == HitRegion.WEAK_POINT
        if (fromPlayer) {
            hitMarkerTimer = 0.25f
            hitMarkerCrit = isCrit
            lastHitFeedback = if (isCrit) "${region.labelPt} ${damage.toInt()}" else "${damage.toInt()}"
            onAudioCue(if (isCrit) AudioCue.HEADSHOT_CRIT else AudioCue.HIT_MARKER)
        }
        spawnImpactParticles(hitPos, if (isCrit) floatArrayOf(1.0f, 0.82f, 0.18f) else floatArrayOf(0.85f, 0.16f, 0.16f), 6)

        if (enemy.hp <= 0f) {
            enemy.alive = false
            kills++
            if (isCrit && fromPlayer) headshots++
            if (player.inCover && fromPlayer) coverKills++
            score += (enemy.archetype.xpReward * (if (isCrit) 2 else 1))
            if (gameMode == GameMode.HORDE) {
                hordeScrap += when {
                    enemy.isBoss -> 150
                    enemy.archetype == EnemyClass.JUGGERNAUT -> 45
                    else -> 22
                }
            }
            if (enemy.isBoss) {
                bossDefeated = true
                if (enemy.archetype == EnemyClass.LEVIATHAN_BOSS) leviathanDefeated = true
                if (gameMode == GameMode.HORDE) hordeBossesDefeated++
                triggerExplosion(Vec3(enemy.x, 2.2f, enemy.z), 8f, 0f, fromPlayer = true)
            } else {
                spawnImpactParticles(Vec3(enemy.x, 1.1f, enemy.z), floatArrayOf(0.95f, 0.35f, 0.15f), 12)
            }
        }
    }

    private fun damageWorldBlock(blk: WorldBlock, damage: Float) {
        blk.hp -= damage
        if (blk.hp <= 0f && !blk.destroyed) {
            blk.destroyed = true
            if (blk.style == BlockStyle.EXPLOSIVE_BARREL) {
                triggerExplosion(Vec3(blk.cx, blk.cy, blk.cz), 6.5f, 180f, fromPlayer = true)
            } else {
                spawnImpactParticles(Vec3(blk.cx, blk.cy, blk.cz), blk.colorRgb, 12)
                activeWeapon.reserveAmmo = (activeWeapon.reserveAmmo + activeWeapon.magCapacity)
                    .coerceAtMost(activeWeapon.spec.maxReserveAmmo)
            }
        }
    }

    private fun triggerExplosion(center: Vec3, radius: Float, maxDamage: Float, fromPlayer: Boolean) {
        onAudioCue(AudioCue.EXPLOSION)
        addCameraShake(0.35f, 0.24f)
        dynamicLightPos = center + Vec3(0f, 1.2f, 0f)
        dynamicLightColor = floatArrayOf(1.0f, 0.52f, 0.14f)
        dynamicLightTimer = 0.28f
        spawnImpactParticles(center, floatArrayOf(1.0f, 0.48f, 0.12f), 24)
        spawnImpactParticles(center, floatArrayOf(0.28f, 0.28f, 0.30f), 12)

        if (maxDamage <= 0f) return
        val rSq = radius * radius
        if (fromPlayer) {
            for (e in enemies) {
                if (!e.alive) continue
                val dx = e.x - center.x; val dz = e.z - center.z
                val dSq = dx * dx + dz * dz
                if (dSq < rSq) {
                    val falloff = 1f - (sqrt(dSq) / radius) * 0.65f
                    applyDamageToEnemy(e, maxDamage * falloff, HitRegion.TORSO, Vec3(e.x, 1.2f, e.z))
                }
            }
            for (b in level.blocks) {
                if (b.destructible && !b.destroyed && b.style == BlockStyle.EXPLOSIVE_BARREL) {
                    val dx = b.cx - center.x; val dz = b.cz - center.z
                    if (dx * dx + dz * dz < rSq) damageWorldBlock(b, maxDamage)
                }
            }
        } else {
            val dx = player.x - center.x; val dz = player.z - center.z
            val dSq = dx * dx + dz * dz
            if (dSq < rSq) {
                val falloff = 1f - (sqrt(dSq) / radius) * 0.65f
                applyDamageToPlayer(maxDamage * falloff, center.x, center.z)
            }
            // Also check ally damage
            val adx = ally.x - center.x; val adz = ally.z - center.z
            if (adx * adx + adz * adz < rSq && ally.aiState != AllyAiState.DOWNED) {
                applyDamageToAlly(maxDamage * 0.45f)
            }
        }
    }

    private fun applyDamageToAlly(rawDamage: Float) {
        if (ally.aiState == AllyAiState.DOWNED) return
        ally.timeSinceDamaged = 0f
        var dmg = rawDamage
        if (ally.shield > 0f) {
            val ab = minOf(ally.shield, dmg)
            ally.shield -= ab
            dmg -= ab
        }
        if (dmg > 0f) ally.hp = (ally.hp - dmg).coerceAtLeast(0f)
        if (ally.hp <= 0f) {
            ally.aiState = AllyAiState.DOWNED
            ally.downedTimer = 0f
            dialogueQueue.addLast(RadioDialogue("CB. MARCUS REYES", "ESQUADRÃO 7", "Fui atingido, Sargento! Preciso de reanimação!"))
        }
    }

    private fun updateProjectiles(dt: Float) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.lifeSec -= dt
            if (p.lifeSec <= 0f || !p.active) {
                if (p.explosiveRadius > 0f && p.active) triggerExplosion(Vec3(p.x, p.y, p.z), p.explosiveRadius, p.damage, p.fromPlayer)
                it.remove()
                continue
            }
            val prev = Vec3(p.x, p.y, p.z)
            p.vy -= p.gravity * dt
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt

            if (p.y <= 0.08f) {
                if (p.explosiveRadius > 0f) triggerExplosion(Vec3(p.x, 0.25f, p.z), p.explosiveRadius, p.damage, p.fromPlayer)
                else spawnImpactParticles(Vec3(p.x, 0.1f, p.z), p.colorRgb, 4)
                it.remove()
                continue
            }

            val step = Vec3(p.x - prev.x, p.y - prev.y, p.z - prev.z)
            val dist = step.length()
            if (dist > 0.001f) {
                val hitWall = Math3D.raycastWorld(prev, step * (1f / dist), dist, level.blocks)
                if (hitWall != null) {
                    val hp = prev + step * (hitWall.first / dist)
                    if (p.explosiveRadius > 0f) triggerExplosion(hp, p.explosiveRadius, p.damage, p.fromPlayer)
                    else spawnImpactParticles(hp, p.colorRgb, 4)
                    it.remove()
                    continue
                }
            }

            if (p.fromPlayer) {
                var hit = false
                for (e in enemies) {
                    if (!e.alive) continue
                    val dx = p.x - e.x; val dz = p.z - e.z
                    if (dx * dx + dz * dz < (e.radius + p.scale) * (e.radius + p.scale) && p.y in 0f..e.height) {
                        if (p.explosiveRadius > 0f) triggerExplosion(Vec3(p.x, p.y, p.z), p.explosiveRadius, p.damage, true)
                        else applyDamageToEnemy(e, p.damage, HitRegion.TORSO, Vec3(p.x, p.y, p.z))
                        hit = true
                        break
                    }
                }
                if (hit) it.remove()
            } else {
                val dx = p.x - player.x; val dz = p.z - player.z
                val playerHeight = if (player.inCover && !player.peekingFromCover) 0.95f else 1.75f
                if (dx * dx + dz * dz < 0.55f * 0.55f && p.y in 0f..playerHeight) {
                    if (p.explosiveRadius > 0f) triggerExplosion(Vec3(p.x, p.y, p.z), p.explosiveRadius, p.damage, false)
                    else applyDamageToPlayer(p.damage, prev.x, prev.z)
                    it.remove()
                }
            }
        }
    }

    private fun updateEnemiesAndBoss(dt: Float) {
        val playerEye = Vec3(player.x, if (player.inCover && !player.peekingFromCover) 0.85f else 1.55f, player.z)
        val pendingSpawns = mutableListOf<EnemyEntity>()

        for (e in enemies) {
            if (!e.alive) continue
            e.animTime += dt * 5f
            if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)
            if (e.attackCooldown > 0f) e.attackCooldown = (e.attackCooldown - dt).coerceAtLeast(0f)

            val dx = player.x - e.x
            val dz = player.z - e.z
            val distToPlayer = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            val dirToPlayerX = dx / distToPlayer
            val dirToPlayerZ = dz / distToPlayer

            if (e.archetype == EnemyClass.COLOSSUS_BOSS) {
                updateColossusBoss(e, dt, distToPlayer, dirToPlayerX, dirToPlayerZ, playerEye, pendingSpawns)
                continue
            }
            if (e.archetype == EnemyClass.LEVIATHAN_BOSS) {
                updateLeviathanBoss(e, dt, distToPlayer, dirToPlayerX, dirToPlayerZ, playerEye, pendingSpawns)
                continue
            }

            if (e.aiState == EnemyAiState.STAGGER) {
                e.stateTimer -= dt
                if (e.stateTimer <= 0f) e.aiState = EnemyAiState.ATTACK
                continue
            }

            val enemyEye = Vec3(e.x, e.height * 0.78f, e.z)
            val canSeePlayer = distToPlayer < 34f && Math3D.hasLineOfSight(enemyEye, playerEye, level.blocks)

            when (e.aiState) {
                EnemyAiState.PATROL -> {
                    if (canSeePlayer || distToPlayer < 16f) {
                        e.aiState = if (e.archetype.usesCover) EnemyAiState.SEEK_COVER else EnemyAiState.CHASE
                        onAudioCue(AudioCue.ENEMY_ROAR)
                    } else {
                        val targetX = e.spawnX + sin(elapsedSec * 0.6f + e.id).toFloat() * 3.2f
                        val targetZ = e.spawnZ + cos(elapsedSec * 0.5f + e.id).toFloat() * 2.0f
                        moveEnemyTowards(e, targetX, targetZ, e.archetype.moveSpeed * 0.45f, dt)
                    }
                }
                EnemyAiState.INVESTIGATE -> {
                    if (canSeePlayer) {
                        e.aiState = EnemyAiState.ATTACK
                    } else {
                        val ix = e.investigateX ?: e.spawnX
                        val iz = e.investigateZ ?: e.spawnZ
                        moveEnemyTowards(e, ix, iz, e.archetype.moveSpeed * 0.75f, dt)
                        if (abs(e.x - ix) < 1.2f && abs(e.z - iz) < 1.2f) e.aiState = EnemyAiState.PATROL
                    }
                }
                EnemyAiState.SEEK_COVER -> {
                    if (e.targetCoverX == null) {
                        val cov = Math3D.findNearestCoverCandidate(e.x, e.z, 9f, level.blocks)
                        if (cov != null) {
                            e.targetCoverX = cov.block.cx - dirToPlayerX * (cov.block.halfX + 0.9f)
                            e.targetCoverZ = cov.block.cz - dirToPlayerZ * (cov.block.halfZ + 0.9f)
                        } else {
                            e.aiState = EnemyAiState.ATTACK
                        }
                    }
                    val cx = e.targetCoverX; val cz = e.targetCoverZ
                    if (cx != null && cz != null) {
                        moveEnemyTowards(e, cx, cz, e.archetype.moveSpeed, dt)
                        if (abs(e.x - cx) < 0.8f && abs(e.z - cz) < 0.8f) {
                            e.aiState = EnemyAiState.ATTACK
                            e.stateTimer = 3.5f
                        }
                    }
                }
                EnemyAiState.RETREAT -> {
                    moveEnemyTowards(e, e.x - dirToPlayerX * 6f, e.z - dirToPlayerZ * 6f, e.archetype.moveSpeed * 0.95f, dt)
                    e.stateTimer -= dt
                    if (e.stateTimer <= 0f || distToPlayer > 14f) e.aiState = EnemyAiState.ATTACK
                }
                EnemyAiState.FLANK -> {
                    val side = if (e.id % 2 == 0) 1f else -1f
                    moveEnemyTowards(e, player.x - dirToPlayerZ * side * 4.5f, player.z + dirToPlayerX * side * 4.5f, e.archetype.moveSpeed * 1.05f, dt)
                    if (distToPlayer < e.archetype.attackRange + 1.0f) e.aiState = EnemyAiState.ATTACK
                }
                EnemyAiState.CHASE -> {
                    if (e.archetype == EnemyClass.STALKER && distToPlayer in 6f..18f) {
                        e.aiState = EnemyAiState.FLANK
                    } else if (distToPlayer <= e.archetype.attackRange * 0.92f && canSeePlayer) {
                        e.aiState = EnemyAiState.ATTACK
                    } else {
                        moveEnemyTowards(e, player.x, player.z, e.archetype.moveSpeed, dt)
                    }
                }
                EnemyAiState.ATTACK -> {
                    e.yawDeg = Math3D.lerpAngleDeg(e.yawDeg, Math3D.yawDegFromDir(dirToPlayerX, dirToPlayerZ), dt * 10f)
                    if (e.archetype.usesCover && distToPlayer < 6.5f && e.hp < e.maxHp * 0.45f) {
                        e.aiState = EnemyAiState.RETREAT
                        e.stateTimer = 2.2f
                        continue
                    }
                    if (!canSeePlayer || distToPlayer > e.archetype.attackRange) {
                        e.aiState = if (e.archetype == EnemyClass.STALKER) EnemyAiState.FLANK else EnemyAiState.CHASE
                        continue
                    }
                    if (e.attackCooldown <= 0f) {
                        e.attackCooldown = e.archetype.fireCooldown
                        val dmg = e.archetype.attackDamage * difficulty.enemyDamageMult
                        when (e.archetype) {
                            EnemyClass.SKITTERER, EnemyClass.STALKER -> {
                                if (distToPlayer <= e.archetype.attackRange + 0.6f) applyDamageToPlayer(dmg, e.x, e.z)
                            }
                            EnemyClass.ARTIFICER -> {
                                val flightT = (distToPlayer / 16f).coerceIn(0.6f, 1.8f)
                                val g = 14f
                                projectiles += ProjectileEntity(
                                    x = e.x, y = e.height * 0.85f, z = e.z,
                                    vx = dx / flightT, vy = (0.5f * g * flightT * flightT - 1.2f) / flightT, vz = dz / flightT,
                                    fromPlayer = false, damage = dmg, explosiveRadius = 3.2f, gravity = g,
                                    colorRgb = floatArrayOf(0.32f, 0.96f, 0.24f), scale = 0.24f, lifeSec = 3.0f
                                )
                            }
                            else -> {
                                val speed = if (e.archetype == EnemyClass.JUGGERNAUT) 22f else 25f
                                val aimY = if (player.inCover && !player.peekingFromCover) 0.85f else 1.25f
                                val dir = Vec3(player.x - e.x, aimY - e.height * 0.72f, player.z - e.z).normalized()
                                projectiles += ProjectileEntity(
                                    x = e.x + dir.x * 0.8f, y = e.height * 0.72f, z = e.z + dir.z * 0.8f,
                                    vx = dir.x * speed, vy = dir.y * speed, vz = dir.z * speed,
                                    fromPlayer = false, damage = dmg, explosiveRadius = 0f, gravity = 0f,
                                    colorRgb = floatArrayOf(1.0f, 0.28f, 0.16f),
                                    scale = if (e.archetype == EnemyClass.JUGGERNAUT) 0.22f else 0.14f
                                )
                            }
                        }
                    }
                }
                EnemyAiState.STAGGER -> Unit
            }
        }
        if (pendingSpawns.isNotEmpty()) enemies.addAll(pendingSpawns)
    }

    private fun updateColossusBoss(
        boss: EnemyEntity, dt: Float, distToPlayer: Float, dirX: Float, dirZ: Float, playerEye: Vec3, pendingSpawns: MutableList<EnemyEntity>
    ) {
        val hpRatio = boss.hp / boss.maxHp
        val newPhase = when {
            hpRatio > 0.66f -> 1
            hpRatio > 0.33f -> 2
            else -> 3
        }
        if (newPhase != boss.bossPhase) {
            boss.bossPhase = newPhase
            boss.bossCoreExposed = true
            onAudioCue(AudioCue.ENEMY_ROAR)
            addCameraShake(0.45f, 0.25f)
            if (newPhase == 2) {
                triggerBossWarning("FASE 2 — FÚRIA DE PLASMA! RASTEJADORES CONVOSCO!")
                level.chapter.midDialogues.forEach { dialogueQueue.addLast(it) }
                pendingSpawns += EnemyEntity(nextEnemyId++, EnemyClass.SKITTERER, -10f, 0f, -8f, -10f, -8f, hp = EnemyClass.SKITTERER.maxHp, maxHp = EnemyClass.SKITTERER.maxHp, aiState = EnemyAiState.CHASE)
                pendingSpawns += EnemyEntity(nextEnemyId++, EnemyClass.SKITTERER, 10f, 0f, -8f, 10f, -8f, hp = EnemyClass.SKITTERER.maxHp, maxHp = EnemyClass.SKITTERER.maxHp, aiState = EnemyAiState.CHASE)
            } else {
                triggerBossWarning("FASE 3 — SOBRECARGA DO NÚCLEO! FOGO NO PONTO FRACO!")
            }
        }

        boss.yawDeg = Math3D.lerpAngleDeg(boss.yawDeg, Math3D.yawDegFromDir(dirX, dirZ), dt * 4.5f)
        if (distToPlayer > 11f) {
            moveEnemyTowards(boss, player.x, player.z, boss.archetype.moveSpeed * (1f + (boss.bossPhase - 1) * 0.18f), dt)
        }

        if (boss.attackCooldown <= 0f) {
            boss.attackCooldown = (1.55f - boss.bossPhase * 0.25f).coerceAtLeast(0.75f)
            val dmg = boss.archetype.attackDamage * difficulty.enemyDamageMult
            val spreadCount = if (boss.bossPhase >= 2) 3 else 1
            for (s in -(spreadCount / 2)..(spreadCount / 2)) {
                val ang = Math.toRadians((boss.yawDeg + s * 9f).toDouble())
                val vx = sin(ang).toFloat() * 24f
                val vz = -cos(ang).toFloat() * 24f
                val vy = ((playerEye.y - 2.6f) / (distToPlayer / 24f)).coerceIn(-6f, 4f)
                projectiles += ProjectileEntity(
                    x = boss.x, y = 2.6f, z = boss.z, vx = vx, vy = vy, vz = vz,
                    fromPlayer = false, damage = dmg * 0.72f,
                    explosiveRadius = if (boss.bossPhase == 3) 2.2f else 0f,
                    gravity = 0f, colorRgb = floatArrayOf(1.0f, 0.22f, 0.10f), scale = 0.28f
                )
            }
        }

        boss.bossSpecialTimer -= dt
        if (boss.bossSpecialTimer <= 0f) {
            boss.bossTelegraphTimer = 1.4f
            boss.bossCoreExposed = true
            boss.bossSpecialTimer = (7.2f - boss.bossPhase * 1.1f).coerceAtLeast(4.2f)
            triggerBossWarning("ALERTA: ONDA SÍSMICA DO COLOSSO — BUSQUE COBERTURA!")
            onAudioCue(AudioCue.ENEMY_ROAR)
        }
        if (boss.bossTelegraphTimer > 0f) {
            boss.bossTelegraphTimer -= dt
            dynamicLightPos = Vec3(boss.x, 3.0f, boss.z)
            dynamicLightColor = floatArrayOf(1.0f, 0.22f, 0.08f)
            dynamicLightTimer = 0.15f
            if (boss.bossTelegraphTimer <= 0f) {
                triggerExplosion(Vec3(boss.x, 0.8f, boss.z), 10.5f, 34f * difficulty.enemyDamageMult, fromPlayer = false)
                boss.bossCoreExposed = boss.bossPhase == 3
            }
        }
    }

    private fun updateLeviathanBoss(
        boss: EnemyEntity, dt: Float, distToPlayer: Float, dirX: Float, dirZ: Float, playerEye: Vec3, pendingSpawns: MutableList<EnemyEntity>
    ) {
        val hpRatio = boss.hp / boss.maxHp
        val newPhase = when {
            hpRatio > 0.66f -> 1
            hpRatio > 0.33f -> 2
            else -> 3
        }
        if (newPhase != boss.bossPhase) {
            boss.bossPhase = newPhase
            boss.bossCoreExposed = true
            onAudioCue(AudioCue.ENEMY_ROAR)
            addCameraShake(0.45f, 0.26f)
            if (newPhase == 2) {
                triggerBossWarning("MATRIARCA FASE 2 — ENXAME DE ESPECTROS SOMBRIOS!")
                level.chapter.midDialogues.forEach { dialogueQueue.addLast(it) }
                pendingSpawns += EnemyEntity(nextEnemyId++, EnemyClass.STALKER, -12f, 0f, -6f, -12f, -6f, hp = EnemyClass.STALKER.maxHp, maxHp = EnemyClass.STALKER.maxHp, aiState = EnemyAiState.FLANK)
                pendingSpawns += EnemyEntity(nextEnemyId++, EnemyClass.STALKER, 12f, 0f, -6f, 12f, -6f, hp = EnemyClass.STALKER.maxHp, maxHp = EnemyClass.STALKER.maxHp, aiState = EnemyAiState.FLANK)
            } else {
                triggerBossWarning("MATRIARCA FASE 3 — FEIXE PSIÔNICO ORBITAL! ATINJA A COROA!")
            }
        }

        boss.yawDeg = Math3D.lerpAngleDeg(boss.yawDeg, Math3D.yawDegFromDir(dirX, dirZ), dt * 5.2f)
        // Leviathan glides laterally across the Citadel Plaza
        val strafeX = sin(elapsedSec * 0.75f).toFloat() * 14f
        val desiredZ = if (distToPlayer > 16f) player.z - 12f else -10f
        moveEnemyTowards(boss, strafeX, desiredZ, boss.archetype.moveSpeed * (1f + (boss.bossPhase - 1) * 0.15f), dt)

        if (boss.attackCooldown <= 0f) {
            boss.attackCooldown = (1.35f - boss.bossPhase * 0.20f).coerceAtLeast(0.68f)
            val dmg = boss.archetype.attackDamage * difficulty.enemyDamageMult
            val fan = if (boss.bossPhase == 3) 5 else 3
            for (s in -(fan / 2)..(fan / 2)) {
                val ang = Math.toRadians((boss.yawDeg + s * 7.5f).toDouble())
                val vx = sin(ang).toFloat() * 26f
                val vz = -cos(ang).toFloat() * 26f
                val vy = ((playerEye.y - 3.2f) / (distToPlayer / 26f)).coerceIn(-6f, 4f)
                projectiles += ProjectileEntity(
                    x = boss.x, y = 3.2f, z = boss.z, vx = vx, vy = vy, vz = vz,
                    fromPlayer = false, damage = dmg * 0.65f,
                    explosiveRadius = if (boss.bossPhase >= 2) 2.4f else 0f,
                    gravity = 0f, colorRgb = floatArrayOf(0.76f, 0.20f, 1.0f), scale = 0.26f
                )
            }
        }

        // Special telegraphed Psionic Beam Barrage targeted on player's position
        boss.bossSpecialTimer -= dt
        if (boss.bossSpecialTimer <= 0f) {
            boss.bossTelegraphTimer = 1.35f
            boss.bossCoreExposed = true
            boss.bossSpecialTimer = (6.4f - boss.bossPhase * 0.9f).coerceAtLeast(3.8f)
            triggerBossWarning("ALERTA: DESCARGA PSIÔNICA DA MATRIARCA — SAIA DO ALVO!")
            onAudioCue(AudioCue.ENEMY_ROAR)
        }
        if (boss.bossTelegraphTimer > 0f) {
            boss.bossTelegraphTimer -= dt
            dynamicLightPos = Vec3(boss.x, 3.6f, boss.z)
            dynamicLightColor = floatArrayOf(0.75f, 0.22f, 1.0f)
            dynamicLightTimer = 0.16f
            if (boss.bossTelegraphTimer <= 0f) {
                tracers += TracerBeam(Vec3(boss.x, 3.4f, boss.z), Vec3(player.x, 1.0f, player.z), floatArrayOf(0.82f, 0.25f, 1.0f), lifeSec = 0.26f)
                triggerExplosion(Vec3(player.x, 0.6f, player.z), 4.6f, 32f * difficulty.enemyDamageMult, fromPlayer = false)
                boss.bossCoreExposed = boss.bossPhase == 3
            }
        }
    }

    private fun moveEnemyTowards(e: EnemyEntity, tx: Float, tz: Float, speed: Float, dt: Float) {
        val dx = tx - e.x; val dz = tz - e.z
        val dist = sqrt(dx * dx + dz * dz)
        if (dist < 0.2f) return
        val (rx, rz) = Math3D.resolveCircleCollisions(
            e.x + (dx / dist) * speed * dt, e.z + (dz / dist) * speed * dt, e.radius, level.blocks
        )
        e.x = Math3D.clamp(rx, -level.arenaHalfX + 1.5f, level.arenaHalfX - 1.5f)
        e.z = Math3D.clamp(rz, -level.arenaHalfZ + 1.5f, level.arenaHalfZ - 1.5f)
        e.yawDeg = Math3D.lerpAngleDeg(e.yawDeg, Math3D.yawDegFromDir(dx, dz), dt * 8f)
    }

    private fun alertEnemiesToNoise(noiseX: Float, noiseZ: Float, radius: Float) {
        val rSq = radius * radius
        for (e in enemies) {
            if (!e.alive || e.aiState != EnemyAiState.PATROL) continue
            val dx = e.x - noiseX; val dz = e.z - noiseZ
            if (dx * dx + dz * dz <= rSq) {
                e.aiState = EnemyAiState.INVESTIGATE
                e.investigateX = noiseX
                e.investigateZ = noiseZ
            }
        }
    }

    fun applyDamageToPlayer(rawDamage: Float, sourceX: Float, sourceZ: Float) {
        if (player.dead || player.downed || missionEndState != MissionEndState.PLAYING) return
        if (player.rollTimer > 0.08f || player.vaultTimer > 0.05f || player.executionTimer > 0f) return

        val fromX = sourceX - player.x
        val fromZ = sourceZ - player.z
        val len = sqrt(fromX * fromX + fromZ * fromZ).coerceAtLeast(0.01f)
        var damage = rawDamage
        if (player.slideTimer > 0.08f) {
            damage *= 0.65f
        }
        if (player.inCover && !player.peekingFromCover) {
            val dot = (fromX / len) * player.coverNormalX + (fromZ / len) * player.coverNormalZ
            if (dot < -0.25f) {
                spawnImpactParticles(Vec3(player.x - player.coverNormalX * 0.45f, 0.9f, player.z - player.coverNormalZ * 0.45f), floatArrayOf(0.85f, 0.82f, 0.72f), 4)
                return
            }
            damage *= 0.75f
        }

        player.timeSinceDamaged = 0f
        onAudioCue(AudioCue.PLAYER_DAMAGED)
        addCameraShake(0.18f, 0.14f)

        val worldAngle = Math3D.yawDegFromDir(fromX, fromZ)
        var rel = (worldAngle - player.yawDeg) % 360f
        if (rel > 180f) rel -= 360f
        if (rel < -180f) rel += 360f
        damageArcs += DirectionalHitArc(rel)

        if (player.shield > 0f) {
            val absorbed = minOf(player.shield, damage)
            player.shield -= absorbed
            damage -= absorbed
        }
        if (damage > 0f) {
            player.hp = (player.hp - damage).coerceAtLeast(0f)
        }

        if (player.hp <= 0f) {
            // DBNO check: if revives remain & Cabo Reyes is standing, enter Downed state!
            if (player.revivesRemaining > 0 && ally.aiState != AllyAiState.DOWNED) {
                exitCover()
                player.downed = true
                player.bleedoutTimer = 14.0f
                player.reviveProgress = 0f
                player.animState = PlayerAnimState.DOWNED
                dialogueQueue.addLast(RadioDialogue("CB. MARCUS REYES", "ESQUADRÃO 7", "Aguente firme, Sargento! Estou indo te reanimar agora!"))
            } else {
                triggerFinalDefeat()
            }
        }
    }

    private fun triggerFinalDefeat() {
        player.dead = true
        player.downed = false
        player.animState = PlayerAnimState.DEAD
        missionEndState = MissionEndState.DEFEAT
        reportOutcomeIfNeeded(completed = false)
    }

    private fun updateObjectives() {
        val obj = level.objectives.getOrNull(currentObjectiveIndex) ?: return
        val objectiveDone = when (obj.type) {
            ObjectiveType.ELIMINATE_WAVE, ObjectiveType.DEFEAT_BOSS -> enemies.none { it.alive }
            ObjectiveType.INTERACT_OBJECT -> level.blocks.firstOrNull { it.id == obj.targetBlockId }?.interacted == true
        }

        if (objectiveDone) {
            currentObjectiveIndex++
            if (currentObjectiveIndex >= level.objectives.size) {
                missionEndState = MissionEndState.VICTORY
                dialogueQueue.clear()
                activeDialogue = level.chapter.outroDialogue
                dialogueTimer = 8f
                onAudioCue(AudioCue.OBJECTIVE_COMPLETE)
                reportOutcomeIfNeeded(completed = true)
            } else {
                onAudioCue(AudioCue.OBJECTIVE_COMPLETE)
                advanceCheckpointIfAvailable()
                if (currentObjectiveIndex == 1 && level.chapter.midDialogues.isNotEmpty() && chapterNumber != 5 && chapterNumber != 7) {
                    level.chapter.midDialogues.forEach { dialogueQueue.addLast(it) }
                }
                spawnWaveForCurrentObjective()
            }
        }
    }

    private fun advanceCheckpointIfAvailable() {
        if (activeCheckpointIndex < level.checkpoints.lastIndex) {
            activeCheckpointIndex++
            checkpointBannerText = "CHECKPOINT ALCANÇADO — PROGRESSO SINCRONIZADO"
            checkpointBannerTimer = 3.2f
            onCheckpointReached(activeCheckpointIndex)
        }
    }

    private fun reportOutcomeIfNeeded(completed: Boolean) {
        if (outcomeReported) return
        outcomeReported = true
        if (gameMode == GameMode.HORDE) {
            val xpEarned = ((hordeWave * 95 + kills * 18 + headshots * 14 + meleeExecutions * 25) * difficulty.rewardMult).toInt()
            val creditsEarned = ((hordeWave * 75 + kills * 10 + meleeExecutions * 18) * difficulty.rewardMult).toInt()
            onHordeEnded(
                HordeOutcomePayload(
                    arenaId = hordeArenaId,
                    waveReached = hordeWave,
                    score = score,
                    durationSeconds = elapsedSec.toInt().coerceAtLeast(1),
                    difficulty = difficulty,
                    kills = kills,
                    headshots = headshots,
                    coverKills = coverKills,
                    meleeExecutions = meleeExecutions,
                    shotsFired = shotsFired,
                    shotsHit = shotsHit,
                    bossesDefeated = hordeBossesDefeated,
                    xpEarned = xpEarned,
                    creditsEarned = creditsEarned
                )
            )
            return
        }

        val xpEarned = if (completed) {
            ((level.chapter.completionXp + kills * 22 + headshots * 18 + meleeExecutions * 25) * difficulty.rewardMult).toInt()
        } else {
            (kills * 12 + headshots * 10 + meleeExecutions * 15)
        }
        val creditsEarned = if (completed) {
            ((level.chapter.completionCredits + kills * 14 + coverKills * 8 + meleeExecutions * 20) * difficulty.rewardMult).toInt()
        } else {
            (kills * 6 + meleeExecutions * 10)
        }
        onMissionEnded(
            MissionOutcomePayload(
                chapterNumber = chapterNumber,
                completed = completed,
                score = score + if (completed) 500 else 0,
                durationSeconds = elapsedSec.toInt().coerceAtLeast(1),
                difficulty = difficulty,
                kills = kills,
                headshots = headshots,
                coverKills = coverKills,
                meleeExecutions = meleeExecutions,
                shotsFired = shotsFired,
                shotsHit = shotsHit,
                bossDefeated = bossDefeated,
                leviathanDefeated = leviathanDefeated,
                checkpointIndex = activeCheckpointIndex,
                xpEarned = xpEarned,
                creditsEarned = creditsEarned
            )
        )
    }

    private fun updateParticlesAndTracers(dt: Float) {
        val tIt = tracers.iterator()
        while (tIt.hasNext()) {
            val t = tIt.next()
            t.lifeSec -= dt
            if (t.lifeSec <= 0f) tIt.remove()
        }
        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.lifeSec -= dt
            if (p.lifeSec <= 0f) {
                pIt.remove()
                continue
            }
            p.vy -= 9.5f * dt
            p.x += p.vx * dt
            p.y = (p.y + p.vy * dt).coerceAtLeast(0.05f)
            p.z += p.vz * dt
        }
    }

    private fun spawnImpactParticles(pos: Vec3, colorRgb: FloatArray, count: Int) {
        val cap = settings.graphicsQuality.maxParticles
        val allowed = (cap - particles.size).coerceAtLeast(0).coerceAtMost(count)
        for (i in 0 until allowed) {
            particles += ParticleEntity(
                x = pos.x, y = pos.y, z = pos.z,
                vx = (Random.nextFloat() - 0.5f) * 6.5f,
                vy = Random.nextFloat() * 4.5f + 1.0f,
                vz = (Random.nextFloat() - 0.5f) * 6.5f,
                colorRgb = colorRgb,
                size = 0.11f + Random.nextFloat() * 0.14f,
                lifeSec = 0.25f + Random.nextFloat() * 0.35f,
                maxLifeSec = 0.6f
            )
        }
    }

    private var camInitialized = false

    private fun updateCamera(dt: Float) {
        val isSniperAds = player.aiming && activeWeapon.spec.category == WeaponCategory.SNIPER
        val targetFov = when {
            isSniperAds -> 22f
            player.executionTimer > 0f -> 46f
            player.aiming -> activeWeapon.spec.adsZoomFov
            player.slideTimer > 0f -> 71f
            player.sprinting -> 68f
            else -> 60f
        }
        camFovDeg = Math3D.lerp(camFovDeg, targetFov, (dt * 11f).coerceIn(0f, 1f))

        val yawRad = Math.toRadians(player.yawDeg.toDouble())
        val sway = if (isSniperAds) sin(elapsedSec * 1.9f).toFloat() * 0.35f else 0f
        val pitchRad = Math.toRadians((player.pitchDeg + player.recoilPitchOffset + sway).toDouble())
        val fwd = Vec3(
            (sin(yawRad) * cos(pitchRad)).toFloat(),
            sin(pitchRad).toFloat(),
            (-cos(yawRad) * cos(pitchRad)).toFloat()
        ).normalized()
        val right = Vec3(cos(yawRad).toFloat(), 0f, sin(yawRad).toFloat())

        val walkBobY = if (!player.aiming && !player.inCover && !player.downed && player.slideTimer <= 0f && player.rollTimer <= 0f && player.vaultTimer <= 0f) {
            sin(player.animTime * 2f).toFloat() * 0.038f * player.speedRatio
        } else 0f

        val pivotY = player.y + walkBobY + when {
            player.downed -> 0.72f
            player.slideTimer > 0f -> 0.88f
            player.rollTimer > 0f -> 1.02f
            player.inCover && !player.peekingFromCover -> 1.15f
            player.crouching -> 1.24f
            else -> 1.62f
        }
        val shoulderMag = when {
            isSniperAds -> 0.15f
            player.aiming -> 0.72f
            else -> 0.85f
        }
        val desiredShoulder = player.cameraShoulderSign * shoulderMag
        player.smoothedShoulderOffset = if (!camInitialized) {
            desiredShoulder
        } else {
            Math3D.lerp(player.smoothedShoulderOffset, desiredShoulder, (dt * 11f).coerceIn(0f, 1f))
        }

        val camDist = when {
            isSniperAds -> 0.65f
            player.executionTimer > 0f -> 2.15f
            player.aiming -> 2.25f
            player.slideTimer > 0f -> 3.85f
            else -> 4.15f
        }

        val pivot = Vec3(player.x, pivotY, player.z) + right * player.smoothedShoulderOffset
        val desiredEye = pivot - fwd * camDist + Vec3(0f, 0.22f, 0f)

        val toEye = desiredEye - pivot
        val toEyeLen = toEye.length().coerceAtLeast(0.01f)
        val wallHit = Math3D.raycastWorld(pivot, toEye * (1f / toEyeLen), toEyeLen, level.blocks, ignoreLowCover = true)
        var resolvedEye = if (wallHit != null) {
            pivot + (toEye * (1f / toEyeLen)) * (wallHit.first - 0.28f).coerceAtLeast(0.6f)
        } else desiredEye

        if (camInitialized && wallHit == null) {
            val smoothFactor = (dt * 17f).coerceIn(0f, 1f)
            resolvedEye = Vec3(
                Math3D.lerp(camEye.x, resolvedEye.x, smoothFactor),
                Math3D.lerp(camEye.y, resolvedEye.y, smoothFactor),
                Math3D.lerp(camEye.z, resolvedEye.z, smoothFactor)
            )
        }
        camInitialized = true

        if (camShakeTimer > 0f) {
            val amp = camShakeIntensity * (camShakeTimer / 0.35f).coerceIn(0f, 1f)
            resolvedEye = resolvedEye + Vec3(
                (Random.nextFloat() - 0.5f) * amp,
                (Random.nextFloat() - 0.5f) * amp,
                (Random.nextFloat() - 0.5f) * amp
            )
        }

        camEye = resolvedEye
        camTarget = pivot + fwd * 22f
    }

    private fun computeAimRayOrigin(): Vec3 = camEye

    fun computeMuzzleWorldPos(): Vec3 {
        val yawRad = Math.toRadians(player.yawDeg.toDouble())
        val fwd = Vec3(sin(yawRad).toFloat(), 0f, -cos(yawRad).toFloat())
        val right = Vec3(cos(yawRad).toFloat(), 0f, sin(yawRad).toFloat())
        val h = player.y + if (player.crouching || (player.inCover && !player.peekingFromCover)) 1.05f else 1.48f
        return Vec3(player.x, h, player.z) + right * 0.38f + fwd * 0.78f
    }

    private fun addCameraShake(duration: Float, intensity: Float) {
        camShakeTimer = maxOf(camShakeTimer, duration)
        camShakeIntensity = maxOf(camShakeIntensity, intensity)
    }

    private fun triggerBossWarning(text: String) {
        bossWarningText = text
        bossWarningTimer = 4.2f
    }

    private fun playWeaponAudio(cat: WeaponCategory) {
        val cue = when (cat) {
            WeaponCategory.PISTOL -> AudioCue.PISTOL_SHOT
            WeaponCategory.ASSAULT_RIFLE -> AudioCue.RIFLE_SHOT
            WeaponCategory.SHOTGUN -> AudioCue.SHOTGUN_SHOT
            WeaponCategory.SNIPER -> AudioCue.SNIPER_SHOT
            WeaponCategory.HEAVY_MG -> AudioCue.HEAVY_SHOT
            WeaponCategory.EXPLOSIVE -> AudioCue.LAUNCHER_SHOT
            WeaponCategory.EXPERIMENTAL -> AudioCue.PLASMA_SHOT
        }
        onAudioCue(cue)
    }

    fun buildHudSnapshot(): HudSnapshot {
        val aliveCount = enemies.count { it.alive }
        val obj = level.objectives.getOrNull(currentObjectiveIndex)
        val (objTitle, objProg) = if (gameMode == GameMode.HORDE) {
            if (hordeIntermissionTimer > 0f) {
                "INTERVALO TÁTICO — PREPARE A ONDA ${hordeWave + 1}" to "Estação de Suprimentos: ${hordeIntermissionTimer.toInt()}s"
            } else {
                val arena = GameCatalog.hordeArenaById(hordeArenaId)
                "HORDA // ${arena.name} — ONDA $hordeWave" to "Hostis restantes: $aliveCount"
            }
        } else {
            val prog = when (obj?.type) {
                ObjectiveType.ELIMINATE_WAVE -> "Hostis restantes: $aliveCount"
                ObjectiveType.DEFEAT_BOSS -> "Fase ${enemies.firstOrNull { it.isBoss }?.bossPhase ?: 3}/3"
                ObjectiveType.INTERACT_OBJECT -> "Aproxime-se e pressione INTERAGIR"
                null -> "Setor limpo"
            }
            (obj?.titlePt ?: "Missão Concluída") to prog
        }

        val nearbyInteract = findNearbyInteractable()
        val interactPrompt = when {
            isNearDownedAlly() -> "Reanimar Cb. Marcus Reyes"
            nearbyInteract?.style == BlockStyle.AMMO_CACHE -> "Reabastecer Munição"
            nearbyInteract?.style == BlockStyle.MEDKIT_STATION -> "Usar Kit Médico"
            nearbyInteract?.style == BlockStyle.TERMINAL -> "Ativar Terminal Tático"
            nearbyInteract?.style == BlockStyle.EXTRACTION_BEACON -> "Abrir Comporta Blindada"
            else -> null
        }

        val boss = enemies.firstOrNull { it.alive && it.isBoss }

        // Mini tactical radar blips (enemies + objective + allied squadmate!)
        val radarRange = 28f
        val yawRad = Math.toRadians((-player.yawDeg).toDouble())
        val cosY = cos(yawRad).toFloat(); val sinY = sin(yawRad).toFloat()
        val blips = mutableListOf<RadarBlip>()
        for (e in enemies) {
            if (!e.alive) continue
            val dx = e.x - player.x; val dz = e.z - player.z
            val rx = (dx * cosY - dz * sinY) / radarRange
            val rz = (dx * sinY + dz * cosY) / radarRange
            val dist = sqrt(rx * rx + rz * rz)
            val clampScale = if (dist > 0.92f) 0.92f / dist else 1f
            blips += RadarBlip(rx * clampScale, rz * clampScale, e.isBoss, false)
        }
        // Ally blip on radar
        run {
            val dx = ally.x - player.x; val dz = ally.z - player.z
            val rx = (dx * cosY - dz * sinY) / radarRange
            val rz = (dx * sinY + dz * cosY) / radarRange
            val dist = sqrt(rx * rx + rz * rz).coerceAtLeast(0.01f)
            val clampScale = if (dist > 0.92f) 0.92f / dist else 1f
            blips += RadarBlip(rx * clampScale, rz * clampScale, false, false, isAlly = true)
        }
        if (gameMode == GameMode.CAMPAIGN && obj != null) {
            val dx = obj.waypointX - player.x; val dz = obj.waypointZ - player.z
            val rx = (dx * cosY - dz * sinY) / radarRange
            val rz = (dx * sinY + dz * cosY) / radarRange
            val dist = sqrt(rx * rx + rz * rz).coerceAtLeast(0.01f)
            val clampScale = if (dist > 0.94f) 0.94f / dist else 1f
            blips += RadarBlip(rx * clampScale, rz * clampScale, false, true)
        }

        val w = activeWeapon
        val reloadProgress = if (player.reloadTimer > 0f) 1f - (player.reloadTimer / player.reloadTotal).coerceIn(0f, 1f) else 0f

        val xpPreview = if (gameMode == GameMode.HORDE) {
            ((hordeWave * 95 + kills * 18 + headshots * 14 + meleeExecutions * 25) * difficulty.rewardMult).toInt()
        } else if (missionEndState == MissionEndState.VICTORY) {
            ((level.chapter.completionXp + kills * 22 + headshots * 18 + meleeExecutions * 25) * difficulty.rewardMult).toInt()
        } else kills * 12
        val creditsPreview = if (gameMode == GameMode.HORDE) {
            ((hordeWave * 75 + kills * 10 + meleeExecutions * 18) * difficulty.rewardMult).toInt()
        } else if (missionEndState == MissionEndState.VICTORY) {
            ((level.chapter.completionCredits + kills * 14 + coverKills * 8 + meleeExecutions * 20) * difficulty.rewardMult).toInt()
        } else kills * 6

        val allyStatus = when (ally.aiState) {
            AllyAiState.FOLLOW -> "EM FORMAÇÃO"
            AllyAiState.COVER_FIRE -> "FOGO DE COBERTURA"
            AllyAiState.REVIVING_PLAYER -> "REANIMANDO VOCÊ!"
            AllyAiState.DOWNED -> "ABATIDO — AJUDE!"
        }

        return HudSnapshot(
            gameMode = gameMode,
            chapterNumber = chapterNumber,
            chapterTitle = if (gameMode == GameMode.HORDE) "HORDA — ONDA $hordeWave" else "${level.chapter.code} — ${level.chapter.title}",
            objectiveText = objTitle,
            objectiveProgress = objProg,
            hp = player.hp.toInt(),
            maxHp = player.maxHp.toInt(),
            shield = player.shield.toInt(),
            maxShield = player.maxShield.toInt(),
            stamina = player.stamina.toInt(),
            weaponId = w.spec.id,
            weaponName = w.spec.name,
            weaponCategory = w.spec.category.labelPt,
            ammoInMag = w.ammoInMag,
            magCapacity = w.magCapacity,
            reserveAmmo = w.reserveAmmo,
            grenades = player.grenades,
            isReloading = player.reloadTimer > 0f,
            reloadProgress = reloadProgress,
            activeReloadBuffActive = player.activeReloadBuffTimer > 0f,
            isAiming = player.aiming,
            isSniperScopeActive = player.aiming && w.spec.category == WeaponCategory.SNIPER,
            rangefinderMeters = rangefinderMeters,
            isInCover = player.inCover,
            canVaultCover = player.inCover && player.coverBlock?.coverHeight == CoverHeight.LOW,
            canExecuteEnemy = findExecutableEnemy() != null,
            isCrouching = player.crouching,
            isSprinting = player.sprinting,
            isSliding = player.slideTimer > 0f,
            isRightShoulder = player.cameraShoulderSign >= 0f,
            canSnapCover = !player.inCover && nearbyCoverCandidate != null,
            canSwitchCover = player.inCover && switchCoverCandidate != null,
            isHoldingGrenade = input.grenadeHolding && player.grenades > 0,
            interactPrompt = interactPrompt,
            isDowned = player.downed,
            bleedoutSecondsLeft = player.bleedoutTimer.toInt().coerceAtLeast(0),
            reviveProgress = player.reviveProgress,
            revivesRemaining = player.revivesRemaining,
            allyName = "CB. REYES",
            allyHpFraction = (ally.hp / ally.maxHp).coerceIn(0f, 1f),
            allyDowned = ally.aiState == AllyAiState.DOWNED,
            allyStatusText = allyStatus,
            cutsceneActive = cutscene.active,
            cutsceneTitle = cutscene.titleText,
            cutsceneSubtitle = cutscene.subtitleText,
            hordeWave = hordeWave,
            hordeScrap = hordeScrap,
            hordeIntermissionActive = gameMode == GameMode.HORDE && hordeIntermissionTimer > 0f,
            hordeIntermissionSec = hordeIntermissionTimer.toInt().coerceAtLeast(0),
            hordeTurretsActive = turrets.count { it.alive },
            hordeDamageBuffActive = player.hordeDamageBuffTimer > 0f,
            crosshairSpread = (if (player.aiming) 0.55f else 1.0f) + player.recoilPitchOffset * 0.14f,
            targetUnderCrosshair = targetUnderCrosshair,
            hitMarkerTimer = hitMarkerTimer,
            hitMarkerCritical = hitMarkerCrit,
            lastHitFeedbackText = lastHitFeedback,
            damageArcs = damageArcs.toList(),
            activeDialogue = activeDialogue,
            checkpointBannerText = checkpointBannerText,
            bossName = boss?.archetype?.displayNamePt,
            bossHpFraction = if (boss != null) (boss.hp / boss.maxHp).coerceIn(0f, 1f) else 0f,
            bossPhase = boss?.bossPhase ?: 1,
            bossWarningText = bossWarningText,
            radarBlips = blips,
            kills = kills,
            headshots = headshots,
            coverKills = coverKills,
            meleeExecutions = meleeExecutions,
            score = score,
            elapsedSec = elapsedSec.toInt(),
            fps = measuredFps,
            missionEndState = missionEndState,
            xpEarned = xpPreview,
            creditsEarned = creditsPreview
        )
    }
}
