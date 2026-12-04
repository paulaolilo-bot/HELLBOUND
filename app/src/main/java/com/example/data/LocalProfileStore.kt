package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Properties

/**
 * Local device persistence for players who choose "Jogar sem Google" (Offline Local Mode).
 * Uses pure Java Properties in app-private storage so full campaign progress, arsenal upgrades,
 * cosmetics, achievements, mission records, and Horde personal bests survive restarts reliably
 * without requiring Google Sign-In or Firebase Auth.
 */
class LocalProfileStore(private val storageFile: File) {

    constructor(context: Context) : this(File(context.applicationContext.filesDir, FILE_NAME))

    private val mutex = Mutex()
    private val _profile = MutableStateFlow<PlayerProfile?>(null)
    private val _records = MutableStateFlow<List<MissionRecord>>(emptyList())
    private val _leaderboard = MutableStateFlow<List<HordeLeaderboardEntry>>(emptyList())

    val profileFlow: Flow<PlayerProfile?> = _profile.asStateFlow()
    val missionRecordsFlow: Flow<List<MissionRecord>> = _records.asStateFlow()
    val hordeLeaderboardFlow: Flow<List<HordeLeaderboardEntry>> = _leaderboard.asStateFlow()

    suspend fun ensureInitialized(callsign: String?): PlayerProfile = mutex.withLock {
        val existing = _profile.value
        if (existing != null) return existing

        val loaded = withContext(Dispatchers.IO) { readFromDisk() }
        if (loaded != null) {
            _profile.value = loaded.profile
            _records.value = loaded.records.sortedBy { it.chapterNumber }
            _leaderboard.value = loaded.leaderboard
            return loaded.profile
        }

        val safeCallsign = (callsign?.trim()?.takeIf { it.isNotEmpty() } ?: "SGT. VARGA")
            .uppercase()
            .take(24)
        val initial = PlayerProfile(
            id = LOCAL_UID,
            userId = LOCAL_UID,
            callsign = safeCallsign
        )
        _profile.value = initial
        _records.value = emptyList()
        _leaderboard.value = emptyList()
        withContext(Dispatchers.IO) { writeToDisk(LocalSnapshot(initial, emptyList(), emptyList())) }
        initial
    }

    suspend fun updateProfile(transform: (PlayerProfile) -> PlayerProfile): PlayerProfile = mutex.withLock {
        val current = _profile.value ?: ensureLoadedUnlocked()
        val updated = transform(current)
        _profile.value = updated
        withContext(Dispatchers.IO) {
            writeToDisk(LocalSnapshot(updated, _records.value, _leaderboard.value))
        }
        updated
    }

    suspend fun updateProfileAndMissionRecord(
        profileTransform: (PlayerProfile) -> PlayerProfile,
        chapterNumber: Int,
        recordTransform: (MissionRecord?) -> MissionRecord
    ) = mutex.withLock {
        val current = _profile.value ?: ensureLoadedUnlocked()
        val updatedProfile = profileTransform(current)
        val mutableRecords = _records.value.toMutableList()
        val idx = mutableRecords.indexOfFirst { it.chapterNumber.toInt() == chapterNumber }
        val updatedRecord = recordTransform(if (idx >= 0) mutableRecords[idx] else null)
        if (idx >= 0) mutableRecords[idx] = updatedRecord else mutableRecords.add(updatedRecord)
        val sortedRecords = mutableRecords.sortedBy { it.chapterNumber }

        _profile.value = updatedProfile
        _records.value = sortedRecords
        withContext(Dispatchers.IO) {
            writeToDisk(LocalSnapshot(updatedProfile, sortedRecords, _leaderboard.value))
        }
    }

    suspend fun updateProfileAndHordeBest(
        profileTransform: (PlayerProfile) -> PlayerProfile,
        hordeTransform: (HordeLeaderboardEntry?) -> HordeLeaderboardEntry
    ) = mutex.withLock {
        val current = _profile.value ?: ensureLoadedUnlocked()
        val updatedProfile = profileTransform(current)
        val existingBest = _leaderboard.value.firstOrNull { it.userId == LOCAL_UID }
        val updatedEntry = hordeTransform(existingBest)
        val updatedList = listOf(updatedEntry)

        _profile.value = updatedProfile
        _leaderboard.value = updatedList
        withContext(Dispatchers.IO) {
            writeToDisk(LocalSnapshot(updatedProfile, _records.value, updatedList))
        }
    }

    private fun ensureLoadedUnlocked(): PlayerProfile {
        val loaded = readFromDisk()
        if (loaded != null) {
            _profile.value = loaded.profile
            _records.value = loaded.records.sortedBy { it.chapterNumber }
            _leaderboard.value = loaded.leaderboard
            return loaded.profile
        }
        val initial = PlayerProfile(id = LOCAL_UID, userId = LOCAL_UID, callsign = "SGT. VARGA")
        _profile.value = initial
        return initial
    }

    private data class LocalSnapshot(
        val profile: PlayerProfile,
        val records: List<MissionRecord>,
        val leaderboard: List<HordeLeaderboardEntry>
    )

    private fun readFromDisk(): LocalSnapshot? {
        return try {
            if (!storageFile.exists()) return null
            val props = Properties()
            storageFile.inputStream().use { props.load(it) }
            if (props.getProperty("profile.userId").isNullOrBlank()) return null

            val profile = PlayerProfile(
                id = props.getProperty("profile.id", LOCAL_UID),
                userId = props.getProperty("profile.userId", LOCAL_UID),
                callsign = props.getProperty("profile.callsign", "SGT. VARGA"),
                xp = props.getProperty("profile.xp")?.toLongOrNull() ?: 0L,
                level = (props.getProperty("profile.level")?.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                tacticalCredits = (props.getProperty("profile.tacticalCredits")?.toLongOrNull() ?: 250L).coerceAtLeast(0L),
                selectedDifficulty = props.getProperty("profile.selectedDifficulty", DifficultyLevel.VETERAN.name),
                highestUnlockedChapter = (props.getProperty("profile.highestUnlockedChapter")?.toLongOrNull() ?: 1L).coerceIn(1L, 7L),
                lastPlayedChapter = (props.getProperty("profile.lastPlayedChapter")?.toLongOrNull() ?: 1L).coerceIn(1L, 7L),
                lastCheckpointIndex = (props.getProperty("profile.lastCheckpointIndex")?.toLongOrNull() ?: 0L).coerceIn(0L, 10L),
                completedChapters = decodeLongList(props.getProperty("profile.completedChapters")),
                unlockedWeaponIds = decodeStringList(props.getProperty("profile.unlockedWeaponIds"), listOf("vx9_pistol", "m47_rifle")),
                weaponDamageLevels = decodeLongMap(props.getProperty("profile.weaponDamageLevels")),
                weaponMagLevels = decodeLongMap(props.getProperty("profile.weaponMagLevels")),
                weaponReloadLevels = decodeLongMap(props.getProperty("profile.weaponReloadLevels")),
                weaponRecoilLevels = decodeLongMap(props.getProperty("profile.weaponRecoilLevels")),
                equippedPrimaryId = props.getProperty("profile.equippedPrimaryId", "m47_rifle"),
                equippedSecondaryId = props.getProperty("profile.equippedSecondaryId", "vx9_pistol"),
                ownedSkinIds = decodeStringList(props.getProperty("profile.ownedSkinIds"), listOf("armor_vanguard", "visor_cyan", "camo_matte")),
                equippedArmorSkinId = props.getProperty("profile.equippedArmorSkinId", "armor_vanguard"),
                equippedVisorId = props.getProperty("profile.equippedVisorId", "visor_cyan"),
                equippedWeaponCamoId = props.getProperty("profile.equippedWeaponCamoId", "camo_matte"),
                unlockedAchievementIds = decodeStringList(props.getProperty("profile.unlockedAchievementIds"), emptyList()),
                totalKills = props.getProperty("profile.totalKills")?.toLongOrNull() ?: 0L,
                headshots = props.getProperty("profile.headshots")?.toLongOrNull() ?: 0L,
                coverKills = props.getProperty("profile.coverKills")?.toLongOrNull() ?: 0L,
                shotsFired = props.getProperty("profile.shotsFired")?.toLongOrNull() ?: 0L,
                shotsHit = props.getProperty("profile.shotsHit")?.toLongOrNull() ?: 0L,
                missionsCompleted = props.getProperty("profile.missionsCompleted")?.toLongOrNull() ?: 0L,
                bossDefeatedCount = props.getProperty("profile.bossDefeatedCount")?.toLongOrNull() ?: 0L,
                bestHordeWave = props.getProperty("profile.bestHordeWave")?.toLongOrNull() ?: 0L,
                bestHordeScore = props.getProperty("profile.bestHordeScore")?.toLongOrNull() ?: 0L,
                meleeExecutions = props.getProperty("profile.meleeExecutions")?.toLongOrNull() ?: 0L
            )

            val recordCount = props.getProperty("records.count")?.toIntOrNull() ?: 0
            val records = buildList {
                for (i in 0 until recordCount) {
                    val prefix = "record.$i."
                    val ch = props.getProperty("${prefix}chapterNumber")?.toLongOrNull() ?: continue
                    add(
                        MissionRecord(
                            id = props.getProperty("${prefix}id", "mission_$ch"),
                            userId = LOCAL_UID,
                            chapterNumber = ch,
                            bestScore = props.getProperty("${prefix}bestScore")?.toLongOrNull() ?: 0L,
                            bestTimeSeconds = props.getProperty("${prefix}bestTimeSeconds")?.toLongOrNull() ?: 0L,
                            highestDifficultyCleared = props.getProperty("${prefix}highestDifficultyCleared", "NONE"),
                            completed = props.getProperty("${prefix}completed")?.toBooleanStrictOrNull() ?: false,
                            kills = props.getProperty("${prefix}kills")?.toLongOrNull() ?: 0L,
                            headshots = props.getProperty("${prefix}headshots")?.toLongOrNull() ?: 0L
                        )
                    )
                }
            }

            val leaderboard = if (props.getProperty("horde.hasEntry") == "true") {
                listOf(
                    HordeLeaderboardEntry(
                        id = LOCAL_UID,
                        userId = LOCAL_UID,
                        callsign = props.getProperty("horde.callsign", profile.callsign),
                        bestWave = props.getProperty("horde.bestWave")?.toLongOrNull() ?: 1L,
                        bestScore = props.getProperty("horde.bestScore")?.toLongOrNull() ?: 0L,
                        arenaId = props.getProperty("horde.arenaId", "sector_zero"),
                        difficulty = props.getProperty("horde.difficulty", DifficultyLevel.VETERAN.name),
                        kills = props.getProperty("horde.kills")?.toLongOrNull() ?: 0L
                    )
                )
            } else emptyList()

            LocalSnapshot(profile, records, leaderboard)
        } catch (_: Exception) {
            null
        }
    }

    private fun writeToDisk(snapshot: LocalSnapshot) {
        try {
            storageFile.parentFile?.mkdirs()
            val p = snapshot.profile
            val props = Properties().apply {
                setProperty("profile.id", p.id.ifBlank { LOCAL_UID })
                setProperty("profile.userId", p.userId.ifBlank { LOCAL_UID })
                setProperty("profile.callsign", p.callsign)
                setProperty("profile.xp", p.xp.toString())
                setProperty("profile.level", p.level.toString())
                setProperty("profile.tacticalCredits", p.tacticalCredits.toString())
                setProperty("profile.selectedDifficulty", p.selectedDifficulty)
                setProperty("profile.highestUnlockedChapter", p.highestUnlockedChapter.toString())
                setProperty("profile.lastPlayedChapter", p.lastPlayedChapter.toString())
                setProperty("profile.lastCheckpointIndex", p.lastCheckpointIndex.toString())
                setProperty("profile.completedChapters", p.completedChapters.joinToString(","))
                setProperty("profile.unlockedWeaponIds", p.unlockedWeaponIds.joinToString(","))
                setProperty("profile.weaponDamageLevels", encodeLongMap(p.weaponDamageLevels))
                setProperty("profile.weaponMagLevels", encodeLongMap(p.weaponMagLevels))
                setProperty("profile.weaponReloadLevels", encodeLongMap(p.weaponReloadLevels))
                setProperty("profile.weaponRecoilLevels", encodeLongMap(p.weaponRecoilLevels))
                setProperty("profile.equippedPrimaryId", p.equippedPrimaryId)
                setProperty("profile.equippedSecondaryId", p.equippedSecondaryId)
                setProperty("profile.ownedSkinIds", p.ownedSkinIds.joinToString(","))
                setProperty("profile.equippedArmorSkinId", p.equippedArmorSkinId)
                setProperty("profile.equippedVisorId", p.equippedVisorId)
                setProperty("profile.equippedWeaponCamoId", p.equippedWeaponCamoId)
                setProperty("profile.unlockedAchievementIds", p.unlockedAchievementIds.joinToString(","))
                setProperty("profile.totalKills", p.totalKills.toString())
                setProperty("profile.headshots", p.headshots.toString())
                setProperty("profile.coverKills", p.coverKills.toString())
                setProperty("profile.shotsFired", p.shotsFired.toString())
                setProperty("profile.shotsHit", p.shotsHit.toString())
                setProperty("profile.missionsCompleted", p.missionsCompleted.toString())
                setProperty("profile.bossDefeatedCount", p.bossDefeatedCount.toString())
                setProperty("profile.bestHordeWave", p.bestHordeWave.toString())
                setProperty("profile.bestHordeScore", p.bestHordeScore.toString())
                setProperty("profile.meleeExecutions", p.meleeExecutions.toString())

                setProperty("records.count", snapshot.records.size.toString())
                snapshot.records.forEachIndexed { idx, rec ->
                    val prefix = "record.$idx."
                    setProperty("${prefix}id", rec.id)
                    setProperty("${prefix}chapterNumber", rec.chapterNumber.toString())
                    setProperty("${prefix}bestScore", rec.bestScore.toString())
                    setProperty("${prefix}bestTimeSeconds", rec.bestTimeSeconds.toString())
                    setProperty("${prefix}highestDifficultyCleared", rec.highestDifficultyCleared)
                    setProperty("${prefix}completed", rec.completed.toString())
                    setProperty("${prefix}kills", rec.kills.toString())
                    setProperty("${prefix}headshots", rec.headshots.toString())
                }

                val horde = snapshot.leaderboard.firstOrNull()
                if (horde != null) {
                    setProperty("horde.hasEntry", "true")
                    setProperty("horde.callsign", horde.callsign)
                    setProperty("horde.bestWave", horde.bestWave.toString())
                    setProperty("horde.bestScore", horde.bestScore.toString())
                    setProperty("horde.arenaId", horde.arenaId)
                    setProperty("horde.difficulty", horde.difficulty)
                    setProperty("horde.kills", horde.kills.toString())
                } else {
                    setProperty("horde.hasEntry", "false")
                }
            }
            storageFile.outputStream().use { props.store(it, "Operation: Last Frontier Local Profile") }
        } catch (_: Exception) {
            // Keep in-memory state active even if disk write fails transiently
        }
    }

    private fun encodeLongMap(map: Map<String, Long>): String =
        map.entries.joinToString(",") { "${it.key}:${it.value}" }

    private fun decodeLongMap(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = mutableMapOf<String, Long>()
        raw.split(",").forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 2 && parts[0].isNotBlank()) {
                out[parts[0]] = parts[1].toLongOrNull() ?: 0L
            }
        }
        return out
    }

    private fun decodeLongList(raw: String?): List<Long> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toLongOrNull() }
    }

    private fun decodeStringList(raw: String?, fallback: List<String>): List<String> {
        if (raw == null) return fallback
        if (raw.isBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
    }

    companion object {
        const val LOCAL_UID = "local_vanguard_operator"
        private const val FILE_NAME = "last_frontier_local_profile.properties"
        private const val PREFS_NAME = "last_frontier_session_prefs"
        private const val KEY_LOCAL_SESSION = "local_guest_session_active"
        private const val KEY_LOCAL_CALLSIGN = "local_guest_callsign"

        fun isLocalSessionActive(context: Context): Boolean {
            return runCatching {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean(KEY_LOCAL_SESSION, false)
            }.getOrDefault(false)
        }

        fun getLocalCallsign(context: Context): String {
            return runCatching {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_LOCAL_CALLSIGN, "SGT. VARGA")
                    ?.takeIf { it.isNotBlank() } ?: "SGT. VARGA"
            }.getOrDefault("SGT. VARGA")
        }

        fun setLocalSession(context: Context, active: Boolean, callsign: String = "SGT. VARGA") {
            runCatching {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_LOCAL_SESSION, active)
                    .putString(KEY_LOCAL_CALLSIGN, callsign.trim().ifBlank { "SGT. VARGA" }.uppercase().take(24))
                    .apply()
            }
        }
    }
}
