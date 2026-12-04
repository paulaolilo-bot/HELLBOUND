package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "SGT. VARGA",
    val xp: Long = 0L,
    val level: Long = 1L,
    val tacticalCredits: Long = 250L,
    val selectedDifficulty: String = DifficultyLevel.VETERAN.name,
    val highestUnlockedChapter: Long = 1L,
    val lastPlayedChapter: Long = 1L,
    val lastCheckpointIndex: Long = 0L,
    val completedChapters: List<Long> = emptyList(),
    val unlockedWeaponIds: List<String> = listOf("vx9_pistol", "m47_rifle"),
    val weaponDamageLevels: Map<String, Long> = mapOf("vx9_pistol" to 0L, "m47_rifle" to 0L),
    val weaponMagLevels: Map<String, Long> = mapOf("vx9_pistol" to 0L, "m47_rifle" to 0L),
    val weaponReloadLevels: Map<String, Long> = mapOf("vx9_pistol" to 0L, "m47_rifle" to 0L),
    val weaponRecoilLevels: Map<String, Long> = mapOf("vx9_pistol" to 0L, "m47_rifle" to 0L),
    val equippedPrimaryId: String = "m47_rifle",
    val equippedSecondaryId: String = "vx9_pistol",
    val ownedSkinIds: List<String> = listOf("armor_vanguard", "visor_cyan", "camo_matte"),
    val equippedArmorSkinId: String = "armor_vanguard",
    val equippedVisorId: String = "visor_cyan",
    val equippedWeaponCamoId: String = "camo_matte",
    val unlockedAchievementIds: List<String> = emptyList(),
    val totalKills: Long = 0L,
    val headshots: Long = 0L,
    val coverKills: Long = 0L,
    val shotsFired: Long = 0L,
    val shotsHit: Long = 0L,
    val missionsCompleted: Long = 0L,
    val bossDefeatedCount: Long = 0L,
    val bestHordeWave: Long = 0L,
    val bestHordeScore: Long = 0L,
    val meleeExecutions: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun damageLevel(weaponId: String): Int = (weaponDamageLevels[weaponId] ?: 0L).toInt().coerceIn(0, 5)
    fun magLevel(weaponId: String): Int = (weaponMagLevels[weaponId] ?: 0L).toInt().coerceIn(0, 5)
    fun reloadLevel(weaponId: String): Int = (weaponReloadLevels[weaponId] ?: 0L).toInt().coerceIn(0, 5)
    fun recoilLevel(weaponId: String): Int = (weaponRecoilLevels[weaponId] ?: 0L).toInt().coerceIn(0, 5)
    fun difficulty(): DifficultyLevel = DifficultyLevel.fromRaw(selectedDifficulty)
    fun accuracyPercent(): Int = if (shotsFired <= 0L) 0 else ((shotsHit * 100L) / shotsFired).toInt().coerceIn(0, 100)
}

@Keep
@IgnoreExtraProperties
data class MissionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chapterNumber: Long = 1L,
    val bestScore: Long = 0L,
    val bestTimeSeconds: Long = 0L,
    val highestDifficultyCleared: String = "NONE",
    val completed: Boolean = false,
    val kills: Long = 0L,
    val headshots: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HordeLeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "SGT. VARGA",
    val bestWave: Long = 1L,
    val bestScore: Long = 0L,
    val arenaId: String = "sector_zero",
    val difficulty: String = DifficultyLevel.VETERAN.name,
    val kills: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
