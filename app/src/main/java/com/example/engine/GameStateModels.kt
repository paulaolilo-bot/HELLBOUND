package com.example.engine

import com.example.data.EnemyClass
import com.example.data.RadioDialogue
import com.example.data.WeaponSpec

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
    ROLL,
    RELOAD,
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
    var rollTimer: Float = 0f,
    var rollDirX: Float = 0f,
    var rollDirZ: Float = -1f,
    var reloadTimer: Float = 0f,
    var reloadTotal: Float = 1.8f,
    var activeReloadAttempted: Boolean = false,
    var activeReloadBuffTimer: Float = 0f,
    var fireCooldown: Float = 0f,
    var recoilPitchOffset: Float = 0f,
    var animState: PlayerAnimState = PlayerAnimState.IDLE,
    var animTime: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var dead: Boolean = false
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
    val radius: Float
        get() = when (archetype) {
            EnemyClass.SKITTERER -> 0.55f
            EnemyClass.STALKER -> 0.52f
            EnemyClass.SPITTER -> 0.60f
            EnemyClass.ARTIFICER -> 0.72f
            EnemyClass.JUGGERNAUT -> 0.92f
            EnemyClass.COLOSSUS_BOSS -> 2.15f
        }

    val height: Float
        get() = when (archetype) {
            EnemyClass.SKITTERER -> 0.95f
            EnemyClass.STALKER -> 1.85f
            EnemyClass.SPITTER -> 1.80f
            EnemyClass.ARTIFICER -> 2.05f
            EnemyClass.JUGGERNAUT -> 2.45f
            EnemyClass.COLOSSUS_BOSS -> 4.90f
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
    val isObjective: Boolean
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
    FOOTSTEP
}

class InputCommandState {
    @Volatile var moveX: Float = 0f
    @Volatile var moveY: Float = 0f // +1 forward, -1 backward
    @Volatile var firing: Boolean = false
    @Volatile var aiming: Boolean = false
    @Volatile var sprinting: Boolean = false
    @Volatile private var pendingLookYaw: Float = 0f
    @Volatile private var pendingLookPitch: Float = 0f
    @Volatile var coverPressed: Boolean = false
    @Volatile var crouchPressed: Boolean = false
    @Volatile var reloadPressed: Boolean = false
    @Volatile var switchWeaponPressed: Boolean = false
    @Volatile var grenadePressed: Boolean = false
    @Volatile var interactPressed: Boolean = false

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
    val chapterNumber: Int = 1,
    val chapterTitle: String = "A QUEDA",
    val objectiveText: String = "",
    val objectiveProgress: String = "",
    val hp: Int = 100,
    val maxHp: Int = 100,
    val shield: Int = 60,
    val maxShield: Int = 60,
    val stamina: Int = 100,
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
    val isInCover: Boolean = false,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val canSnapCover: Boolean = false,
    val canSwitchCover: Boolean = false,
    val interactPrompt: String? = null,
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
    val score: Int = 0,
    val elapsedSec: Int = 0,
    val fps: Int = 60,
    val missionEndState: MissionEndState = MissionEndState.PLAYING,
    val xpEarned: Int = 0,
    val creditsEarned: Int = 0
)
