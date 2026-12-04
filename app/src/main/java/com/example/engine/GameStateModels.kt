package com.example.engine

import com.example.data.EnemyClass
import com.example.data.RadioDialogue
import com.example.data.WeaponSpec

enum class GameMode {
    CAMPAIGN,
    HORDE
}

enum class PlayerAnimState {
    IDLE,
    WALK,
    RUN,
    SPRINT,
    CROUCH,
    COVER_IDLE,
    COVER_MOVE,
    COVER_PEEK_TOP,
    COVER_PEEK_SIDE,
    VAULT,
    MELEE,
    EXECUTION,
    ROLL,
    SLIDE,
    RELOAD,
    DOWNED,
    DEAD
}

enum class EnemyAiState {
    PATROL,
    INVESTIGATE,
    SEEK_COVER,
    ATTACK,
    FLANK,
    CHASE,
    RETREAT,
    STAGGER
}

enum class AllyAiState {
    FOLLOW,
    COVER_FIRE,
    REVIVING_PLAYER,
    DOWNED
}

data class WeaponRuntimeState(
    val spec: WeaponSpec,
    val effectiveDamage: Float,
    val magCapacity: Int,
    val reloadDuration: Float,
    val recoilKick: Float,
    var ammoInMag: Int,
    var reserveAmmo: Int
)

data class PlayerState(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 26f,
    var yawDeg: Float = 0f,
    var pitchDeg: Float = -6f,
    var facingYawDeg: Float = 0f,
    var hp: Float = 100f,
    val maxHp: Float = 100f,
    var shield: Float = 60f,
    val maxShield: Float = 60f,
    var stamina: Float = 100f,
    var timeSinceDamaged: Float = 5f,
    var grenades: Int = 3,
    var crouching: Boolean = false,
    var sprinting: Boolean = false,
    var aiming: Boolean = false,
    var inCover: Boolean = false,
    var coverBlock: WorldBlock? = null,
    var coverNormalX: Float = 0f,
    var coverNormalZ: Float = 1f,
    var coverTangentX: Float = 1f,
    var coverTangentZ: Float = 0f,
    var coverMinSlide: Float = -2f,
    var coverMaxSlide: Float = 2f,
    var peekingFromCover: Boolean = false,
    var coverDashTimer: Float = 0f,
    var coverDashTargetX: Float = 0f,
    var coverDashTargetZ: Float = 0f,
    // Cover Vault / Mantle arc state
    var vaultTimer: Float = 0f,
    var vaultTotal: Float = 0.38f,
    var vaultStartX: Float = 0f,
    var vaultStartZ: Float = 0f,
    var vaultEndX: Float = 0f,
    var vaultEndZ: Float = 0f,
    // Melee & Execution state
    var meleeTimer: Float = 0f,
    var meleeCooldown: Float = 0f,
    var executionTimer: Float = 0f,
    // DBNO (Downed But Not Out) Revive state
    var downed: Boolean = false,
    var bleedoutTimer: Float = 0f,
    var revivesRemaining: Int = 2,
    var reviveProgress: Float = 0f,
    var rollTimer: Float = 0f,
    var rollDirX: Float = 0f,
    var rollDirZ: Float = -1f,
    var reloadTimer: Float = 0f,
    var reloadTotal: Float = 1.8f,
    var activeReloadAttempted: Boolean = false,
    var activeReloadBuffTimer: Float = 0f,
    var hordeDamageBuffTimer: Float = 0f,
    var fireCooldown: Float = 0f,
    var recoilPitchOffset: Float = 0f,
    var animState: PlayerAnimState = PlayerAnimState.IDLE,
    var animTime: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var dead: Boolean = false,
    // Fluid movement momentum, tactical slide & dynamic camera shoulder
    var velX: Float = 0f,
    var velZ: Float = 0f,
    var speedRatio: Float = 0f,
    var turnBankDeg: Float = 0f,
    var slideTimer: Float = 0f,
    var slideDirX: Float = 0f,
    var slideDirZ: Float = -1f,
    var cameraShoulderSign: Float = 1f,
    var smoothedShoulderOffset: Float = 0.85f
)

data class AllyEntity(
    val name: String = "CB. MARCUS REYES",
    var x: Float = -2.4f,
    var y: Float = 0f,
    var z: Float = 27.5f,
    var yawDeg: Float = 0f,
    var hp: Float = 135f,
    val maxHp: Float = 135f,
    var shield: Float = 65f,
    val maxShield: Float = 65f,
    var aiState: AllyAiState = AllyAiState.FOLLOW,
    var fireCooldown: Float = 0.6f,
    var muzzleFlashTimer: Float = 0f,
    var animTime: Float = 0f,
    var downedTimer: Float = 0f,
    var timeSinceDamaged: Float = 5f
)

data class TurretEntity(
    val id: Int,
    var x: Float,
    var z: Float,
    var yawDeg: Float = 0f,
    var hp: Float = 240f,
    val maxHp: Float = 240f,
    var ammo: Int = 120,
    var fireCooldown: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var alive: Boolean = true
)

data class WeatherParticle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var length: Float
)

data class CutsceneState(
    var active: Boolean = false,
    var elapsedSec: Float = 0f,
    var durationSec: Float = 4.6f,
    var titleText: String = "",
    var subtitleText: String = "",
    var startEye: Vec3 = Vec3(0f, 8f, 10f),
    var endEye: Vec3 = Vec3(0f, 3f, 28f),
    var lookTarget: Vec3 = Vec3(0f, 1.5f, 0f)
)

data class EnemyEntity(
    val id: Int,
    val archetype: EnemyClass,
    var x: Float,
    var y: Float = 0f,
    var z: Float,
    val spawnX: Float,
    val spawnZ: Float,
    var yawDeg: Float = 180f,
    var hp: Float,
    val maxHp: Float,
    var aiState: EnemyAiState = EnemyAiState.PATROL,
    var stateTimer: Float = 0f,
    var attackCooldown: Float = 1.2f,
    var hitFlashTimer: Float = 0f,
    var animTime: Float = 0f,
    var targetCoverX: Float? = null,
    var targetCoverZ: Float? = null,
    var investigateX: Float? = null,
    var investigateZ: Float? = null,
    var bossPhase: Int = 1,
    var bossSpecialTimer: Float = 5.0f,
    var bossTelegraphTimer: Float = 0f,
    var bossCoreExposed: Boolean = false,
    var alive: Boolean = true
) {
    val isBoss: Boolean
        get() = archetype == EnemyClass.COLOSSUS_BOSS || archetype == EnemyClass.LEVIATHAN_BOSS

    val radius: Float
        get() = when (archetype) {
            EnemyClass.SKITTERER -> 0.55f
            EnemyClass.STALKER -> 0.52f
            EnemyClass.SPITTER -> 0.60f
            EnemyClass.ARTIFICER -> 0.72f
            EnemyClass.JUGGERNAUT -> 0.92f
            EnemyClass.COLOSSUS_BOSS -> 2.15f
            EnemyClass.LEVIATHAN_BOSS -> 2.05f
        }

    val height: Float
        get() = when (archetype) {
            EnemyClass.SKITTERER -> 0.95f
            EnemyClass.STALKER -> 1.85f
            EnemyClass.SPITTER -> 1.80f
            EnemyClass.ARTIFICER -> 2.05f
            EnemyClass.JUGGERNAUT -> 2.45f
            EnemyClass.COLOSSUS_BOSS -> 4.90f
            EnemyClass.LEVIATHAN_BOSS -> 5.20f
        }
}

data class ProjectileEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    val fromPlayer: Boolean,
    val damage: Float,
    val explosiveRadius: Float,
    val gravity: Float,
    val colorRgb: FloatArray,
    val scale: Float = 0.14f,
    var lifeSec: Float = 2.5f,
    var active: Boolean = true
)

data class TracerBeam(
    val start: Vec3,
    val end: Vec3,
    val colorRgb: FloatArray,
    var lifeSec: Float = 0.09f
)

data class ParticleEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    val colorRgb: FloatArray,
    val size: Float,
    var lifeSec: Float,
    val maxLifeSec: Float
)

data class DirectionalHitArc(
    val relativeAngleDeg: Float,
    var timer: Float = 0.85f
)

data class RadarBlip(
    val relX: Float,
    val relZ: Float,
    val isBoss: Boolean,
    val isObjective: Boolean,
    val isAlly: Boolean = false
)

enum class AudioCue {
    PISTOL_SHOT,
    RIFLE_SHOT,
    SHOTGUN_SHOT,
    SNIPER_SHOT,
    HEAVY_SHOT,
    LAUNCHER_SHOT,
    PLASMA_SHOT,
    RELOAD_START,
    ACTIVE_RELOAD_SUCCESS,
    HIT_MARKER,
    HEADSHOT_CRIT,
    EXPLOSION,
    COVER_SNAP,
    PLAYER_DAMAGED,
    ENEMY_ROAR,
    OBJECTIVE_COMPLETE,
    FOOTSTEP,
    MELEE_SLASH,
    EXECUTION_IMPACT,
    VAULT_LEAP,
    REVIVE_COMPLETE,
    TURRET_SHOT
}

class InputCommandState {
    @Volatile var moveX: Float = 0f
    @Volatile var moveY: Float = 0f // +1 forward, -1 backward
    @Volatile var firing: Boolean = false
    @Volatile var aiming: Boolean = false
    @Volatile var sprinting: Boolean = false
    @Volatile var grenadeHolding: Boolean = false
    @Volatile private var pendingLookYaw: Float = 0f
    @Volatile private var pendingLookPitch: Float = 0f
    @Volatile var coverPressed: Boolean = false
    @Volatile var crouchPressed: Boolean = false
    @Volatile var reloadPressed: Boolean = false
    @Volatile var switchWeaponPressed: Boolean = false
    @Volatile var grenadePressed: Boolean = false
    @Volatile var meleePressed: Boolean = false
    @Volatile var interactPressed: Boolean = false
    @Volatile var swapShoulderPressed: Boolean = false

    @Synchronized
    fun addLookDelta(dxDeg: Float, dyDeg: Float) {
        pendingLookYaw += dxDeg
        pendingLookPitch += dyDeg
    }

    @Synchronized
    fun consumeLookDelta(): Pair<Float, Float> {
        val out = pendingLookYaw to pendingLookPitch
        pendingLookYaw = 0f
        pendingLookPitch = 0f
        return out
    }
}

enum class MissionEndState {
    PLAYING,
    VICTORY,
    DEFEAT
}

data class HudSnapshot(
    val gameMode: GameMode = GameMode.CAMPAIGN,
    val chapterNumber: Int = 1,
    val chapterTitle: String = "A QUEDA",
    val objectiveText: String = "",
    val objectiveProgress: String = "",
    val hp: Int = 100,
    val maxHp: Int = 100,
    val shield: Int = 60,
    val maxShield: Int = 60,
    val stamina: Int = 100,
    val weaponId: String = "m47_rifle",
    val weaponName: String = "M47 Vanguarda",
    val weaponCategory: String = "Rifle de Assalto",
    val ammoInMag: Int = 32,
    val magCapacity: Int = 32,
    val reserveAmmo: Int = 224,
    val grenades: Int = 3,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val activeReloadWindowStart: Float = 0.54f,
    val activeReloadWindowEnd: Float = 0.72f,
    val activeReloadBuffActive: Boolean = false,
    val isAiming: Boolean = false,
    val isSniperScopeActive: Boolean = false,
    val rangefinderMeters: Int = 0,
    val isInCover: Boolean = false,
    val canVaultCover: Boolean = false,
    val canExecuteEnemy: Boolean = false,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val isSliding: Boolean = false,
    val isRightShoulder: Boolean = true,
    val canSnapCover: Boolean = false,
    val canSwitchCover: Boolean = false,
    val isHoldingGrenade: Boolean = false,
    val interactPrompt: String? = null,
    // DBNO & AI Squadmate status
    val isDowned: Boolean = false,
    val bleedoutSecondsLeft: Int = 0,
    val reviveProgress: Float = 0f,
    val revivesRemaining: Int = 2,
    val allyName: String = "CB. REYES",
    val allyHpFraction: Float = 1f,
    val allyDowned: Boolean = false,
    val allyStatusText: String = "EM FORMAÇÃO",
    // Cutscene state
    val cutsceneActive: Boolean = false,
    val cutsceneTitle: String = "",
    val cutsceneSubtitle: String = "",
    // Horde mode telemetry
    val hordeWave: Int = 1,
    val hordeScrap: Int = 0,
    val hordeIntermissionActive: Boolean = false,
    val hordeIntermissionSec: Int = 0,
    val hordeTurretsActive: Int = 0,
    val hordeDamageBuffActive: Boolean = false,
    val crosshairSpread: Float = 1f,
    val targetUnderCrosshair: Boolean = false,
    val hitMarkerTimer: Float = 0f,
    val hitMarkerCritical: Boolean = false,
    val lastHitFeedbackText: String = "",
    val damageArcs: List<DirectionalHitArc> = emptyList(),
    val activeDialogue: RadioDialogue? = null,
    val checkpointBannerText: String? = null,
    val bossName: String? = null,
    val bossHpFraction: Float = 0f,
    val bossPhase: Int = 1,
    val bossWarningText: String? = null,
    val radarBlips: List<RadarBlip> = emptyList(),
    val kills: Int = 0,
    val headshots: Int = 0,
    val coverKills: Int = 0,
    val meleeExecutions: Int = 0,
    val score: Int = 0,
    val elapsedSec: Int = 0,
    val fps: Int = 60,
    val missionEndState: MissionEndState = MissionEndState.PLAYING,
    val xpEarned: Int = 0,
    val creditsEarned: Int = 0
)
