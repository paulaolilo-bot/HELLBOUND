package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

enum class WeaponStatType { DAMAGE, MAGAZINE, RELOAD, RECOIL }

data class MissionOutcomePayload(
    val chapterNumber: Int,
    val completed: Boolean,
    val score: Int,
    val durationSeconds: Int,
    val difficulty: DifficultyLevel,
    val kills: Int,
    val headshots: Int,
    val coverKills: Int,
    val meleeExecutions: Int = 0,
    val shotsFired: Int,
    val shotsHit: Int,
    val bossDefeated: Boolean,
    val leviathanDefeated: Boolean = false,
    val checkpointIndex: Int,
    val xpEarned: Int,
    val creditsEarned: Int
)

data class HordeOutcomePayload(
    val arenaId: String,
    val waveReached: Int,
    val score: Int,
    val durationSeconds: Int,
    val difficulty: DifficultyLevel,
    val kills: Int,
    val headshots: Int,
    val coverKills: Int,
    val meleeExecutions: Int,
    val shotsFired: Int,
    val shotsHit: Int,
    val bossesDefeated: Int,
    val xpEarned: Int,
    val creditsEarned: Int
)

class ProfileRepository private constructor(
    private val db: FirebaseFirestore?,
    private val localStore: LocalProfileStore?
) {

    constructor(db: FirebaseFirestore) : this(db = db, localStore = null)

    constructor(localStore: LocalProfileStore) : this(db = null, localStore = localStore)

    constructor(context: Context, isLocalOffline: Boolean = false) : this(
        db = if (isLocalOffline) null else FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localStore = if (isLocalOffline) LocalProfileStore(context.applicationContext) else null
    )

    val isLocalMode: Boolean get() = localStore != null

    private fun requireDb(): FirebaseFirestore =
        db ?: throw IllegalStateException("Firestore indisponível no modo local.")

    private fun requireUserId(): String {
        if (localStore != null) return LocalProfileStore.LOCAL_UID
        return Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Usuário precisa estar autenticado com Google.")
    }

    fun observeProfile(uid: String): Flow<PlayerProfile?> {
        localStore?.let { return it.profileFlow }
        return flow {
            require(uid.isNotBlank()) { "UID inválido" }
            val path = "users/$uid"
            emitAll(
                requireDb().collection("users").document(uid)
                    .snapshots()
                    .map { snap ->
                        if (!snap.exists()) null
                        else snap.toObject(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val ex = firestoreError ?: (error as? Exception)
                        if (ex != null && Firebase.auth.currentUser?.uid == uid) {
                            handleFirestoreError(ex, OperationType.GET, path)
                        }
                        throw error
                    }
            )
        }
    }

    fun observeMissionRecords(uid: String): Flow<List<MissionRecord>> {
        localStore?.let { return it.missionRecordsFlow }
        return flow {
            require(uid.isNotBlank()) { "UID inválido" }
            val path = "users/$uid/missionRecords"
            emitAll(
                requireDb().collection("users").document(uid).collection("missionRecords")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(MissionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.chapterNumber }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val ex = firestoreError ?: (error as? Exception)
                        if (ex != null && Firebase.auth.currentUser?.uid == uid) {
                            handleFirestoreError(ex, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }
    }

    fun observeHordeLeaderboard(limitCount: Long = 25L): Flow<List<HordeLeaderboardEntry>> {
        localStore?.let { return it.hordeLeaderboardFlow }
        return flow {
            requireUserId()
            val path = "hordeLeaderboard"
            emitAll(
                requireDb().collection("hordeLeaderboard")
                    .orderBy("bestScore", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(limitCount)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(HordeLeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedWith(compareByDescending<HordeLeaderboardEntry> { it.bestWave }.thenByDescending { it.bestScore })
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val ex = firestoreError ?: (error as? Exception)
                        if (ex != null && Firebase.auth.currentUser != null) {
                            handleFirestoreError(ex, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }
    }

    suspend fun ensureProfileInitialized(displayName: String?): Result<Unit> {
        localStore?.let { store ->
            return try {
                store.ensureInitialized(displayName)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        var path = "users/${runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = requireDb().collection("users").document(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeCallsign = (displayName?.trim()?.takeIf { it.isNotEmpty() } ?: "SGT. VARGA")
                    .uppercase()
                    .take(24)
                val initialPayload = mapOf(
                    "userId" to uid,
                    "callsign" to safeCallsign,
                    "xp" to 0L,
                    "level" to 1L,
                    "tacticalCredits" to 250L,
                    "selectedDifficulty" to DifficultyLevel.VETERAN.name,
                    "highestUnlockedChapter" to 1L,
                    "lastPlayedChapter" to 1L,
                    "lastCheckpointIndex" to 0L,
                    "completedChapters" to emptyList<Long>(),
                    "unlockedWeaponIds" to listOf("vx9_pistol", "m47_rifle"),
                    "weaponDamageLevels" to mapOf("vx9_pistol" to 0L, "m47_rifle" to 0L),
                    "weaponMagLevels" to mapOf("vx9_pistol" to 0L, "m47_rifle" to 0L),
                    "weaponReloadLevels" to mapOf("vx9_pistol" to 0L, "m47_rifle" to 0L),
                    "weaponRecoilLevels" to mapOf("vx9_pistol" to 0L, "m47_rifle" to 0L),
                    "equippedPrimaryId" to "m47_rifle",
                    "equippedSecondaryId" to "vx9_pistol",
                    "ownedSkinIds" to listOf("armor_vanguard", "visor_cyan", "camo_matte"),
                    "equippedArmorSkinId" to "armor_vanguard",
                    "equippedVisorId" to "visor_cyan",
                    "equippedWeaponCamoId" to "camo_matte",
                    "unlockedAchievementIds" to emptyList<String>(),
                    "totalKills" to 0L,
                    "headshots" to 0L,
                    "coverKills" to 0L,
                    "shotsFired" to 0L,
                    "shotsHit" to 0L,
                    "missionsCompleted" to 0L,
                    "bossDefeatedCount" to 0L,
                    "bestHordeWave" to 0L,
                    "bestHordeScore" to 0L,
                    "meleeExecutions" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(initialPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMissionOutcome(
        current: PlayerProfile,
        outcome: MissionOutcomePayload
    ): Result<List<String>> {
        val newTotalKills = (current.totalKills + outcome.kills).coerceAtMost(10_000_000L)
        val newHeadshots = (current.headshots + outcome.headshots).coerceAtMost(10_000_000L)
        val newCoverKills = (current.coverKills + outcome.coverKills).coerceAtMost(10_000_000L)
        val newMeleeExecutions = (current.meleeExecutions + outcome.meleeExecutions).coerceAtMost(10_000_000L)
        val newShotsFired = (current.shotsFired + outcome.shotsFired).coerceAtMost(100_000_000L)
        val newShotsHit = (current.shotsHit + outcome.shotsHit).coerceAtMost(100_000_000L)
        val newMissionsCompleted = current.missionsCompleted + if (outcome.completed) 1L else 0L
        val newBossCount = current.bossDefeatedCount + if (outcome.bossDefeated) 1L else 0L

        val completedSet = current.completedChapters.toMutableSet()
        if (outcome.completed) completedSet.add(outcome.chapterNumber.toLong())

        val unlockedWeapons = current.unlockedWeaponIds.toMutableSet()
        val chapterSpec = GameCatalog.chapterByNumber(outcome.chapterNumber)
        if (outcome.completed && chapterSpec.unlockWeaponId != null) {
            unlockedWeapons.add(chapterSpec.unlockWeaponId)
        }

        val nextUnlockedChapter = if (outcome.completed) {
            maxOf(current.highestUnlockedChapter, (outcome.chapterNumber + 1).coerceAtMost(7).toLong())
        } else {
            current.highestUnlockedChapter
        }

        val achievementsSet = current.unlockedAchievementIds.toMutableSet()
        val newlyUnlocked = mutableListOf<String>()
        var bonusAchievementCredits = 0L

        fun checkAch(id: String, condition: Boolean) {
            if (condition && !achievementsSet.contains(id)) {
                achievementsSet.add(id)
                newlyUnlocked.add(id)
                bonusAchievementCredits += GameCatalog.achievements.firstOrNull { it.id == id }?.rewardCredits?.toLong() ?: 0L
            }
        }

        checkAch("ach_first_blood", newTotalKills >= 1L)
        checkAch("ach_cover_master", newCoverKills >= 15L)
        checkAch("ach_sharpshooter", newHeadshots >= 15L)
        checkAch("ach_ch1_clear", completedSet.contains(1L))
        checkAch("ach_ch2_clear", completedSet.contains(2L))
        checkAch("ach_ch3_clear", completedSet.contains(3L))
        checkAch("ach_ch4_clear", completedSet.contains(4L))
        checkAch("ach_ch6_clear", completedSet.contains(6L))
        checkAch("ach_ch7_clear", completedSet.contains(7L))
        checkAch("ach_boss_slayer", newBossCount >= 1L)
        checkAch("ach_leviathan_slayer", outcome.leviathanDefeated)
        checkAch("ach_arsenal_pro", unlockedWeapons.size >= 4)
        checkAch("ach_veteran_50", newTotalKills >= 50L)
        checkAch("ach_executioner", newMeleeExecutions >= 5L)

        val newXp = (current.xp + outcome.xpEarned).coerceAtMost(10_000_000L)
        val newLevel = GameCatalog.computeLevelFromXp(newXp.toInt()).toLong().coerceIn(1L, 100L)
        val newCredits = (current.tacticalCredits + outcome.creditsEarned + bonusAchievementCredits)
            .coerceAtMost(10_000_000L)

        val nextPlayedChapter = if (outcome.completed) {
            (outcome.chapterNumber + 1).coerceAtMost(7).toLong()
        } else {
            outcome.chapterNumber.toLong().coerceIn(1L, 7L)
        }
        val nextCheckpoint = if (outcome.completed) 0L else outcome.checkpointIndex.toLong().coerceIn(0L, 10L)

        localStore?.let { store ->
            return try {
                store.updateProfileAndMissionRecord(
                    profileTransform = { p ->
                        p.copy(
                            xp = newXp,
                            level = newLevel,
                            tacticalCredits = newCredits,
                            selectedDifficulty = outcome.difficulty.name,
                            highestUnlockedChapter = nextUnlockedChapter.coerceIn(1L, 7L),
                            lastPlayedChapter = nextPlayedChapter,
                            lastCheckpointIndex = nextCheckpoint,
                            completedChapters = completedSet.sorted().take(10),
                            unlockedWeaponIds = unlockedWeapons.toList().take(12),
                            unlockedAchievementIds = achievementsSet.toList().take(30),
                            totalKills = newTotalKills,
                            headshots = newHeadshots,
                            coverKills = newCoverKills,
                            meleeExecutions = newMeleeExecutions,
                            shotsFired = newShotsFired,
                            shotsHit = newShotsHit,
                            missionsCompleted = newMissionsCompleted,
                            bossDefeatedCount = newBossCount
                        )
                    },
                    chapterNumber = outcome.chapterNumber,
                    recordTransform = { existing ->
                        if (existing == null) {
                            MissionRecord(
                                id = "mission_${outcome.chapterNumber}",
                                userId = LocalProfileStore.LOCAL_UID,
                                chapterNumber = outcome.chapterNumber.toLong().coerceIn(1L, 7L),
                                bestScore = outcome.score.toLong().coerceAtLeast(0L),
                                bestTimeSeconds = outcome.durationSeconds.toLong().coerceIn(0L, 86400L),
                                highestDifficultyCleared = if (outcome.completed) outcome.difficulty.name else "NONE",
                                completed = outcome.completed,
                                kills = outcome.kills.toLong().coerceIn(0L, 10000L),
                                headshots = outcome.headshots.toLong().coerceIn(0L, 10000L)
                            )
                        } else {
                            val bestDifficulty = pickHigherDifficulty(
                                existing.highestDifficultyCleared,
                                if (outcome.completed) outcome.difficulty.name else "NONE"
                            )
                            val bestTime = when {
                                !outcome.completed -> existing.bestTimeSeconds
                                existing.bestTimeSeconds <= 0L -> outcome.durationSeconds.toLong()
                                else -> minOf(existing.bestTimeSeconds, outcome.durationSeconds.toLong())
                            }.coerceIn(0L, 86400L)
                            existing.copy(
                                bestScore = maxOf(existing.bestScore, outcome.score.toLong()).coerceAtMost(10_000_000L),
                                bestTimeSeconds = bestTime,
                                highestDifficultyCleared = bestDifficulty,
                                completed = existing.completed || outcome.completed,
                                kills = maxOf(existing.kills, outcome.kills.toLong()).coerceIn(0L, 10000L),
                                headshots = maxOf(existing.headshots, outcome.headshots.toLong()).coerceIn(0L, 10000L)
                            )
                        }
                    }
                )
                Result.success(newlyUnlocked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        var path = "users/${runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = requireDb().collection("users").document(uid)
            path = userRef.path

            val profileUpdate = mapOf(
                "xp" to newXp,
                "level" to newLevel,
                "tacticalCredits" to newCredits,
                "selectedDifficulty" to outcome.difficulty.name,
                "highestUnlockedChapter" to nextUnlockedChapter.coerceIn(1L, 7L),
                "lastPlayedChapter" to nextPlayedChapter,
                "lastCheckpointIndex" to nextCheckpoint,
                "completedChapters" to completedSet.sorted().take(10),
                "unlockedWeaponIds" to unlockedWeapons.toList().take(12),
                "unlockedAchievementIds" to achievementsSet.toList().take(30),
                "totalKills" to newTotalKills,
                "headshots" to newHeadshots,
                "coverKills" to newCoverKills,
                "meleeExecutions" to newMeleeExecutions,
                "shotsFired" to newShotsFired,
                "shotsHit" to newShotsHit,
                "missionsCompleted" to newMissionsCompleted,
                "bossDefeatedCount" to newBossCount,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.update(profileUpdate).await()

            val missionDocId = "mission_${outcome.chapterNumber}"
            val recordRef = userRef.collection("missionRecords").document(missionDocId)
            path = recordRef.path
            val existingRecord = recordRef.get().await()
                .toObject(MissionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            if (existingRecord == null) {
                val createRecord = mapOf(
                    "userId" to uid,
                    "chapterNumber" to outcome.chapterNumber.toLong().coerceIn(1L, 7L),
                    "bestScore" to outcome.score.toLong().coerceAtLeast(0L),
                    "bestTimeSeconds" to outcome.durationSeconds.toLong().coerceIn(0L, 86400L),
                    "highestDifficultyCleared" to if (outcome.completed) outcome.difficulty.name else "NONE",
                    "completed" to outcome.completed,
                    "kills" to outcome.kills.toLong().coerceIn(0L, 10000L),
                    "headshots" to outcome.headshots.toLong().coerceIn(0L, 10000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                recordRef.set(createRecord).await()
            } else {
                val bestDifficulty = pickHigherDifficulty(
                    existingRecord.highestDifficultyCleared,
                    if (outcome.completed) outcome.difficulty.name else "NONE"
                )
                val bestTime = when {
                    !outcome.completed -> existingRecord.bestTimeSeconds
                    existingRecord.bestTimeSeconds <= 0L -> outcome.durationSeconds.toLong()
                    else -> minOf(existingRecord.bestTimeSeconds, outcome.durationSeconds.toLong())
                }.coerceIn(0L, 86400L)

                val updateRecord = mapOf(
                    "bestScore" to maxOf(existingRecord.bestScore, outcome.score.toLong()).coerceAtMost(10_000_000L),
                    "bestTimeSeconds" to bestTime,
                    "highestDifficultyCleared" to bestDifficulty,
                    "completed" to (existingRecord.completed || outcome.completed),
                    "kills" to maxOf(existingRecord.kills, outcome.kills.toLong()).coerceIn(0L, 10000L),
                    "headshots" to maxOf(existingRecord.headshots, outcome.headshots.toLong()).coerceIn(0L, 10000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                recordRef.update(updateRecord).await()
            }

            Result.success(newlyUnlocked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCheckpoint(chapterNumber: Int, checkpointIndex: Int): Result<Unit> {
        localStore?.let { store ->
            return try {
                store.updateProfile {
                    it.copy(
                        lastPlayedChapter = chapterNumber.toLong().coerceIn(1L, 7L),
                        lastCheckpointIndex = checkpointIndex.toLong().coerceIn(0L, 10L)
                    )
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        var path = "users/${runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = requireDb().collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "lastPlayedChapter" to chapterNumber.toLong().coerceIn(1L, 7L),
                    "lastCheckpointIndex" to checkpointIndex.toLong().coerceIn(0L, 10L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetCampaignProgress(): Result<Unit> {
        localStore?.let { store ->
            return try {
                store.updateProfile { it.copy(lastPlayedChapter = 1L, lastCheckpointIndex = 0L) }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        var path = "users/${runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = requireDb().collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "lastPlayedChapter" to 1L,
                    "lastCheckpointIndex" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun unlockWeapon(profile: PlayerProfile, weapon: WeaponSpec): Result<Unit> {
        try {
            require(!profile.unlockedWeaponIds.contains(weapon.id)) { "Arma já desbloqueada." }
            require(profile.tacticalCredits >= weapon.unlockCost) { "Créditos Táticos insuficientes." }
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val updatedUnlocked = (profile.unlockedWeaponIds + weapon.id).distinct().take(12)
        val remainingCredits = (profile.tacticalCredits - weapon.unlockCost).coerceAtLeast(0L)

        localStore?.let { store ->
            return try {
                store.updateProfile {
                    it.copy(tacticalCredits = remainingCredits, unlockedWeaponIds = updatedUnlocked)
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        var path = "users/${runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = requireDb().collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "tacticalCredits" to remainingCredits,
                    "unlockedWeaponIds" to updatedUnlocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upgradeWeapon(
        profile: PlayerProfile,
        weaponId: String,
        stat: WeaponStatType
    ): Result<Unit> {
        val currentLvl = when (stat) {
            WeaponStatType.DAMAGE -> profile.damageLevel(weaponId)
            WeaponStatType.MAGAZINE -> profile.magLevel(weaponId)
            WeaponStatType.RELOAD -> profile.reloadLevel(weaponId)
            WeaponStatType.RECOIL -> profile.recoilLevel(weaponId)
        }
        val cost = GameCatalog.upgradeCost(currentLvl)
        try {
            require(profile.unlockedWeaponIds.contains(weaponId)) { "Desbloqueie a arma primeiro." }
            require(currentLvl < 5) { "Melhoria já está no nível máximo." }
            require(profile.tacticalCredits >= cost) { "Créditos Táticos insuficientes." }
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val currentMap = when (stat) {
            WeaponStatType.DAMAGE -> profile.weaponDamageLevels.toMutableMap()
            WeaponStatType.MAGAZINE -> profile.weaponMagLevels.toMutableMap()
            WeaponStatType.RELOAD -> profile.weaponReloadLevels.toMutableMap()
            WeaponStatType.RECOIL -> profile.weaponRecoilLevels.toMutableMap()
        }
        currentMap[weaponId] = (currentLvl + 1).toLong()
        val remainingCredits = (profile.tacticalCredits - cost).coerceAtLeast(0L)

        localStore?.let { store ->
            return try {
                store.updateProfile { p ->
                    when (stat) {
                        WeaponStatType.DAMAGE -> p.copy(tacticalCredits = remainingCredits, weaponDamageLevels = currentMap)
                        WeaponStatType.MAGAZINE -> p.copy(tacticalCredits = remainingCredits, weaponMagLevels = currentMap)
                        WeaponStatType.RELOAD -> p.copy(tacticalCredits = remainingCredits, weaponReloadLevels = currentMap)
                        WeaponStatType.RECOIL -> p.copy(tacticalCredits = remainingCredits, weaponRecoilLevels = currentMap)
                    }
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        var path = "users/${runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = requireDb().collection("users").document(uid)
            path = ref.path
            val fieldKey = when (stat) {
                WeaponStatType.DAMAGE -> "weaponDamageLevels"
                WeaponStatType.MAGAZINE -> "weaponMagLevels"
                WeaponStatType.RELOAD -> "weaponReloadLevels"
                WeaponStatType.RECOIL -> "weaponRecoilLevels"
            }
            ref.update(
                mapOf(
                    "tacticalCredits" to remainingCredits,
                    fieldKey to currentMap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun equipWeapon(profile: PlayerProfile, weaponId: String, asPrimary: Boolean): Result<Unit> {
        try {
            require(profile.unlockedWeaponIds.contains(weaponId)) { "Arma não desbloqueada." }
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val newPrimary = if (asPrimary) weaponId else if (profile.equippedPrimaryId == weaponId) profile.equippedSecondaryId else profile.equippedPrimaryId
        val newSecondary = if (asPrimary) (if (profile.equippedSecondaryId == weaponId) profile.equippedPrimaryId else profile.equippedSecondaryId) else weaponId

        localStore?.let { store ->
            return try {
                store.updateProfile { it.copy(equippedPrimaryId = newPrimary, equippedSecondaryId = newSecondary) }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        var path = "users/${runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = requireDb().collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "equippedPrimaryId" to newPrimary,
                    "equippedSecondaryId" to newSecondary,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun purchaseOrEquipCosmetic(profile: PlayerProfile, item: CosmeticItem): Result<Unit> {
        val alreadyOwned = profile.ownedSkinIds.contains(item.id)
        val newCredits = try {
            if (alreadyOwned) {
                profile.tacticalCredits
            } else {
                require(profile.tacticalCredits >= item.costCredits) { "Créditos Táticos insuficientes." }
                (profile.tacticalCredits - item.costCredits).coerceAtLeast(0L)
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val newOwned = if (alreadyOwned) profile.ownedSkinIds else (profile.ownedSkinIds + item.id).distinct().take(30)

        localStore?.let { store ->
            return try {
                store.updateProfile { p ->
                    when (item.slot) {
                        CosmeticSlot.ARMOR -> p.copy(tacticalCredits = newCredits, ownedSkinIds = newOwned, equippedArmorSkinId = item.id)
                        CosmeticSlot.VISOR -> p.copy(tacticalCredits = newCredits, ownedSkinIds = newOwned, equippedVisorId = item.id)
                        CosmeticSlot.WEAPON_CAMO -> p.copy(tacticalCredits = newCredits, ownedSkinIds = newOwned, equippedWeaponCamoId = item.id)
                    }
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        var path = "users/${runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = requireDb().collection("users").document(uid)
            path = ref.path
            val slotKey = when (item.slot) {
                CosmeticSlot.ARMOR -> "equippedArmorSkinId"
                CosmeticSlot.VISOR -> "equippedVisorId"
                CosmeticSlot.WEAPON_CAMO -> "equippedWeaponCamoId"
            }
            ref.update(
                mapOf(
                    "tacticalCredits" to newCredits,
                    "ownedSkinIds" to newOwned,
                    slotKey to item.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDifficulty(difficulty: DifficultyLevel): Result<Unit> {
        localStore?.let { store ->
            return try {
                store.updateProfile { it.copy(selectedDifficulty = difficulty.name) }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        var path = "users/${runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = requireDb().collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "selectedDifficulty" to difficulty.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordHordeOutcome(
        current: PlayerProfile,
        outcome: HordeOutcomePayload
    ): Result<List<String>> {
        val newTotalKills = (current.totalKills + outcome.kills).coerceAtMost(10_000_000L)
        val newHeadshots = (current.headshots + outcome.headshots).coerceAtMost(10_000_000L)
        val newCoverKills = (current.coverKills + outcome.coverKills).coerceAtMost(10_000_000L)
        val newMeleeExecutions = (current.meleeExecutions + outcome.meleeExecutions).coerceAtMost(10_000_000L)
        val newShotsFired = (current.shotsFired + outcome.shotsFired).coerceAtMost(100_000_000L)
        val newShotsHit = (current.shotsHit + outcome.shotsHit).coerceAtMost(100_000_000L)
        val newBossCount = (current.bossDefeatedCount + outcome.bossesDefeated).coerceAtMost(100_000L)
        val newBestWave = maxOf(current.bestHordeWave, outcome.waveReached.toLong()).coerceIn(1L, 10_000L)
        val newBestScore = maxOf(current.bestHordeScore, outcome.score.toLong()).coerceIn(0L, 100_000_000L)

        val achievementsSet = current.unlockedAchievementIds.toMutableSet()
        val newlyUnlocked = mutableListOf<String>()
        var bonusCredits = 0L

        fun checkAch(id: String, condition: Boolean) {
            if (condition && !achievementsSet.contains(id)) {
                achievementsSet.add(id)
                newlyUnlocked.add(id)
                bonusCredits += GameCatalog.achievements.firstOrNull { it.id == id }?.rewardCredits?.toLong() ?: 0L
            }
        }

        checkAch("ach_first_blood", newTotalKills >= 1L)
        checkAch("ach_cover_master", newCoverKills >= 15L)
        checkAch("ach_sharpshooter", newHeadshots >= 15L)
        checkAch("ach_veteran_50", newTotalKills >= 50L)
        checkAch("ach_horde_wave5", newBestWave >= 5L)
        checkAch("ach_executioner", newMeleeExecutions >= 5L)
        checkAch("ach_boss_slayer", newBossCount >= 1L)

        val newXp = (current.xp + outcome.xpEarned).coerceAtMost(10_000_000L)
        val newLevel = GameCatalog.computeLevelFromXp(newXp.toInt()).toLong().coerceIn(1L, 100L)
        val newCredits = (current.tacticalCredits + outcome.creditsEarned + bonusCredits).coerceAtMost(10_000_000L)
        val safeArena = if (outcome.arenaId in setOf("sector_zero", "forge_omega", "citadel_atlas")) outcome.arenaId else "sector_zero"

        localStore?.let { store ->
            return try {
                store.updateProfileAndHordeBest(
                    profileTransform = { p ->
                        p.copy(
                            xp = newXp,
                            level = newLevel,
                            tacticalCredits = newCredits,
                            unlockedAchievementIds = achievementsSet.toList().take(30),
                            totalKills = newTotalKills,
                            headshots = newHeadshots,
                            coverKills = newCoverKills,
                            meleeExecutions = newMeleeExecutions,
                            shotsFired = newShotsFired,
                            shotsHit = newShotsHit,
                            bossDefeatedCount = newBossCount,
                            bestHordeWave = newBestWave,
                            bestHordeScore = newBestScore
                        )
                    },
                    hordeTransform = { existing ->
                        HordeLeaderboardEntry(
                            id = LocalProfileStore.LOCAL_UID,
                            userId = LocalProfileStore.LOCAL_UID,
                            callsign = current.callsign.ifBlank { "SGT. VARGA" }.take(32),
                            bestWave = maxOf(existing?.bestWave ?: 0L, outcome.waveReached.toLong()).coerceIn(1L, 10_000L),
                            bestScore = maxOf(existing?.bestScore ?: 0L, outcome.score.toLong()).coerceIn(0L, 100_000_000L),
                            arenaId = safeArena,
                            difficulty = outcome.difficulty.name,
                            kills = maxOf(existing?.kills ?: 0L, outcome.kills.toLong()).coerceIn(0L, 1_000_000L)
                        )
                    }
                )
                Result.success(newlyUnlocked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        var path = "users/${runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = requireDb().collection("users").document(uid)
            path = userRef.path

            userRef.update(
                mapOf(
                    "xp" to newXp,
                    "level" to newLevel,
                    "tacticalCredits" to newCredits,
                    "unlockedAchievementIds" to achievementsSet.toList().take(30),
                    "totalKills" to newTotalKills,
                    "headshots" to newHeadshots,
                    "coverKills" to newCoverKills,
                    "meleeExecutions" to newMeleeExecutions,
                    "shotsFired" to newShotsFired,
                    "shotsHit" to newShotsHit,
                    "bossDefeatedCount" to newBossCount,
                    "bestHordeWave" to newBestWave,
                    "bestHordeScore" to newBestScore,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val lbRef = requireDb().collection("hordeLeaderboard").document(uid)
            path = lbRef.path
            val existingLb = lbRef.get().await()
                .toObject(HordeLeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            if (existingLb == null) {
                lbRef.set(
                    mapOf(
                        "userId" to uid,
                        "callsign" to current.callsign.ifBlank { "SGT. VARGA" }.take(32),
                        "bestWave" to outcome.waveReached.toLong().coerceIn(1L, 10_000L),
                        "bestScore" to outcome.score.toLong().coerceIn(0L, 100_000_000L),
                        "arenaId" to safeArena,
                        "difficulty" to outcome.difficulty.name,
                        "kills" to outcome.kills.toLong().coerceIn(0L, 1_000_000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (outcome.score.toLong() > existingLb.bestScore || outcome.waveReached.toLong() > existingLb.bestWave) {
                lbRef.update(
                    mapOf(
                        "callsign" to current.callsign.ifBlank { "SGT. VARGA" }.take(32),
                        "bestWave" to maxOf(existingLb.bestWave, outcome.waveReached.toLong()).coerceIn(1L, 10_000L),
                        "bestScore" to maxOf(existingLb.bestScore, outcome.score.toLong()).coerceIn(0L, 100_000_000L),
                        "arenaId" to safeArena,
                        "difficulty" to outcome.difficulty.name,
                        "kills" to maxOf(existingLb.kills, outcome.kills.toLong()).coerceIn(0L, 1_000_000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(newlyUnlocked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun pickHigherDifficulty(a: String, b: String): String {
        val order = listOf("NONE", "RECRUIT", "VETERAN", "FRONTIER")
        return if (order.indexOf(b) > order.indexOf(a)) b else a
    }
}
