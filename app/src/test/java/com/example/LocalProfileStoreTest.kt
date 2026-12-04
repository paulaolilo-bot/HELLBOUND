package com.example

import com.example.data.DifficultyLevel
import com.example.data.GameCatalog
import com.example.data.HordeOutcomePayload
import com.example.data.LocalProfileStore
import com.example.data.MissionOutcomePayload
import com.example.data.ProfileRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LocalProfileStoreTest {

    @Test
    fun localOfflineModePersistsProgressWithoutGoogleAuth() = runTest {
        val tempFile = File.createTempFile("last_frontier_local_test", ".json")
        tempFile.delete()
        try {
            val store = LocalProfileStore(tempFile)
            val repo = ProfileRepository(store)
            assertTrue(repo.isLocalMode)

            val initRes = repo.ensureProfileInitialized("SGT. TESTE")
            assertTrue(initRes.isSuccess)

            val profile = repo.observeProfile(LocalProfileStore.LOCAL_UID).first()
            assertNotNull(profile)
            assertEquals("SGT. TESTE", profile!!.callsign)
            assertEquals(250L, profile.tacticalCredits)

            // Save checkpoint locally
            assertTrue(repo.saveCheckpoint(chapterNumber = 2, checkpointIndex = 1).isSuccess)
            val afterCheckpoint = repo.observeProfile(LocalProfileStore.LOCAL_UID).first()!!
            assertEquals(2L, afterCheckpoint.lastPlayedChapter)
            assertEquals(1L, afterCheckpoint.lastCheckpointIndex)

            // Complete mission 1 locally & unlock reward weapon
            val missionRes = repo.recordMissionOutcome(
                current = afterCheckpoint,
                outcome = MissionOutcomePayload(
                    chapterNumber = 1,
                    completed = true,
                    score = 1850,
                    durationSeconds = 190,
                    difficulty = DifficultyLevel.VETERAN,
                    kills = 18,
                    headshots = 6,
                    coverKills = 8,
                    meleeExecutions = 2,
                    shotsFired = 100,
                    shotsHit = 72,
                    bossDefeated = false,
                    checkpointIndex = 2,
                    xpEarned = 320,
                    creditsEarned = 220
                )
            )
            assertTrue(missionRes.isSuccess)
            val afterMission = repo.observeProfile(LocalProfileStore.LOCAL_UID).first()!!
            assertTrue(afterMission.completedChapters.contains(1L))
            assertTrue(afterMission.unlockedWeaponIds.contains("krag12_shotgun"))
            assertTrue(afterMission.tacticalCredits >= 470L)

            // Record Horde run locally
            val hordeRes = repo.recordHordeOutcome(
                current = afterMission,
                outcome = HordeOutcomePayload(
                    arenaId = "forge_omega",
                    waveReached = 6,
                    score = 4400,
                    durationSeconds = 320,
                    difficulty = DifficultyLevel.VETERAN,
                    kills = 42,
                    headshots = 12,
                    coverKills = 10,
                    meleeExecutions = 4,
                    shotsFired = 200,
                    shotsHit = 150,
                    bossesDefeated = 1,
                    xpEarned = 600,
                    creditsEarned = 350
                )
            )
            assertTrue(hordeRes.isSuccess)
            val lb = repo.observeHordeLeaderboard().first()
            assertEquals(1, lb.size)
            assertEquals(6L, lb.first().bestWave)

            // Reload from disk in a fresh LocalProfileStore instance to verify persistence
            val reloadedStore = LocalProfileStore(tempFile)
            val reloadedProfile = reloadedStore.ensureInitialized(null)
            assertEquals("SGT. TESTE", reloadedProfile.callsign)
            assertEquals(6L, reloadedProfile.bestHordeWave)
            assertTrue(reloadedProfile.completedChapters.contains(1L))
            val shotgun = GameCatalog.weaponById("krag12_shotgun")
            assertTrue(reloadedProfile.unlockedWeaponIds.contains(shotgun.id))
        } finally {
            tempFile.delete()
        }
    }
}
