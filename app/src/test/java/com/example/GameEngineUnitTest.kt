package com.example

import com.example.data.EnemyClass
import com.example.data.GameCatalog
import com.example.data.PlayerProfile
import com.example.engine.CoverHeight
import com.example.engine.EnemyAiState
import com.example.engine.GameEngine
import com.example.engine.HitRegion
import com.example.engine.Math3D
import com.example.engine.MissionEndState
import com.example.engine.PlayerAnimState
import com.example.engine.Vec3
import com.example.engine.WorldLevelBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineUnitTest {

    private fun testProfile(): PlayerProfile = PlayerProfile(
        userId = "test_uid_1",
        callsign = "SGT. VARGA",
        unlockedWeaponIds = listOf("vx9_pistol", "m47_rifle", "krag12_shotgun", "aegis_plasma"),
        equippedPrimaryId = "m47_rifle",
        equippedSecondaryId = "vx9_pistol"
    )

    @Test
    fun movementSprintCrouchAndCombatRollWork() {
        val engine = GameEngine(chapterNumber = 1, profile = testProfile())
        val startZ = engine.player.z

        // Move forward with sprint
        engine.input.moveY = 1.0f
        engine.input.sprinting = true
        repeat(20) { engine.update(0.03f) }
        assertTrue("Player should advance forward (-Z)", engine.player.z < startZ - 1.5f)
        assertTrue("Sprint should consume stamina", engine.player.stamina < 100f)

        // Toggle crouch
        engine.input.moveY = 0f
        engine.input.sprinting = false
        engine.input.crouchPressed = true
        engine.update(0.02f)
        assertTrue("Player should be crouching", engine.player.crouching)
        assertEquals(PlayerAnimState.CROUCH, engine.player.animState)

        // Combat roll in open ground grants i-frames
        engine.player.stamina = 100f
        engine.player.x = 0f
        engine.player.z = 27f
        engine.update(0.02f)
        engine.handleCoverOrRollAction()
        assertTrue("Combat roll timer should activate", engine.player.rollTimer > 0.2f)
        val hpBeforeRollHit = engine.player.hp
        val shieldBeforeRollHit = engine.player.shield
        engine.applyDamageToPlayer(30f, 0f, 0f)
        assertEquals(hpBeforeRollHit, engine.player.hp, 0.01f)
        assertEquals(shieldBeforeRollHit, engine.player.shield, 0.01f)
    }

    @Test
    fun coverSystemSnapProtectionAndPeekWork() {
        val engine = GameEngine(chapterNumber = 1, profile = testProfile())
        val lowCover = engine.level.blocks.first { it.coverHeight == CoverHeight.LOW }
        // Place player right behind the +Z face of low cover
        engine.player.x = lowCover.cx
        engine.player.z = lowCover.maxZ + 0.9f
        engine.update(0.02f)

        assertNotNull("Nearby cover candidate should be detected", engine.nearbyCoverCandidate)
        engine.handleCoverOrRollAction()
        assertTrue("Player should snap into cover", engine.player.inCover)
        assertEquals(PlayerAnimState.COVER_IDLE, engine.player.animState)

        // Incoming fire from opposite side of cover (-Z) is blocked while crouched in cover
        val shieldBefore = engine.player.shield
        engine.applyDamageToPlayer(25f, lowCover.cx, lowCover.minZ - 8f)
        assertEquals("Cover should absorb frontal fire", shieldBefore, engine.player.shield, 0.01f)

        // Aiming while in low cover triggers pop-up peek state
        engine.input.aiming = true
        engine.update(0.02f)
        assertTrue("Player should peek when aiming from cover", engine.player.peekingFromCover)
        assertEquals(PlayerAnimState.COVER_PEEK_TOP, engine.player.animState)
    }

    @Test
    fun combatWeaponsReloadActiveReloadAndRegionalHitboxesWork() {
        val engine = GameEngine(chapterNumber = 1, profile = testProfile())
        val initialMag = engine.activeWeapon.ammoInMag

        // Fire weapon & check ammo consumption
        engine.fireActiveWeapon()
        assertEquals(initialMag - 1, engine.activeWeapon.ammoInMag)
        assertEquals(1, engine.shotsFired)

        // Weapon switch
        val firstId = engine.activeWeapon.spec.id
        engine.input.switchWeaponPressed = true
        engine.update(0.02f)
        assertNotEquals("Weapon should switch to secondary", firstId, engine.activeWeapon.spec.id)

        // Active reload timing sweet-spot grants instant reload + 25% damage buff
        engine.activeWeapon.ammoInMag = 2
        engine.handleReloadInput()
        assertTrue("Reload timer should start", engine.player.reloadTimer > 0f)
        // Advance into 54%-72% active reload sweet spot
        engine.player.reloadTimer = engine.player.reloadTotal * 0.36f
        engine.handleReloadInput()
        assertEquals("Active reload completes magazine immediately", engine.activeWeapon.magCapacity, engine.activeWeapon.ammoInMag)
        assertTrue("Active reload damage buff should activate", engine.player.activeReloadBuffTimer > 0f)

        // Regional hitbox verification: Head > Torso > Limb
        val headHit = Math3D.raycastEnemyHitbox(
            origin = Vec3(0f, 1.65f, 5f),
            dir = Vec3(0f, 0f, -1f),
            enemyX = 0f, enemyY = 0f, enemyZ = 0f,
            radius = 0.6f, height = 1.8f, isBoss = false, maxDist = 20f
        )
        assertEquals(HitRegion.HEAD, headHit?.second)
        assertTrue(HitRegion.HEAD.multiplier > HitRegion.TORSO.multiplier)
        assertTrue(HitRegion.TORSO.multiplier > HitRegion.LIMB.multiplier)
    }

    @Test
    fun allFiveChaptersAndBossPhasesFunctionCorrectly() {
        val seenClasses = mutableSetOf<EnemyClass>()
        for (ch in 1..5) {
            val bp = WorldLevelBuilder.buildLevel(ch)
            assertEquals(ch, bp.chapter.chapterNumber)
            assertTrue("Chapter $ch must have checkpoints", bp.checkpoints.isNotEmpty())
            assertTrue("Chapter $ch must have objectives", bp.objectives.isNotEmpty())
            assertTrue("Chapter $ch must have low cover blocks", bp.blocks.any { it.coverHeight == CoverHeight.LOW })
            bp.waves.flatten().forEach { seenClasses.add(it.archetype) }
        }
        assertTrue(seenClasses.contains(EnemyClass.SKITTERER))
        assertTrue(seenClasses.contains(EnemyClass.SPITTER))
        assertTrue(seenClasses.contains(EnemyClass.JUGGERNAUT))
        assertTrue(seenClasses.contains(EnemyClass.STALKER))
        assertTrue(seenClasses.contains(EnemyClass.ARTIFICER))
        assertTrue(seenClasses.contains(EnemyClass.COLOSSUS_BOSS))

        // Verify Chapter 5 Boss 3-phase progression
        val bossEngine = GameEngine(chapterNumber = 5, profile = testProfile(), initialCheckpoint = 1)
        val boss = bossEngine.enemies.firstOrNull { it.archetype == EnemyClass.COLOSSUS_BOSS }
        assertNotNull("Boss should spawn at checkpoint 1 of Chapter 5", boss)
        assertEquals(1, boss!!.bossPhase)

        boss.hp = boss.maxHp * 0.50f
        bossEngine.update(0.03f)
        assertEquals("Boss should enter Phase 2 below 66% HP", 2, boss.bossPhase)

        boss.hp = boss.maxHp * 0.20f
        bossEngine.update(0.03f)
        assertEquals("Boss should enter Phase 3 below 33% HP", 3, boss.bossPhase)

        // Defeating all enemies finishes Mission 05 with Victory
        bossEngine.enemies.forEach { it.alive = false }
        bossEngine.update(0.03f)
        assertEquals(MissionEndState.VICTORY, bossEngine.missionEndState)
    }

    @Test
    fun catalogHasSevenWeaponsAndValidProgressionMath() {
        assertEquals(7, GameCatalog.weapons.size)
        assertEquals(5, GameCatalog.chapters.size)
        assertTrue(GameCatalog.achievements.size >= 10)
        assertEquals(1, GameCatalog.computeLevelFromXp(0))
        assertTrue(GameCatalog.computeLevelFromXp(1500) > 1)

        // Verify enemy noise investigation AI transition
        val engine = GameEngine(chapterNumber = 1, profile = testProfile())
        val patrolling = engine.enemies.first()
        patrolling.aiState = EnemyAiState.PATROL
        patrolling.x = engine.player.x + 2f
        patrolling.z = engine.player.z - 6f
        engine.fireActiveWeapon()
        assertEquals(EnemyAiState.INVESTIGATE, patrolling.aiState)
    }
}
