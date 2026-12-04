package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DifficultyLevel
import com.example.data.GameCatalog
import com.example.data.MissionRecord
import com.example.data.PlayerProfile
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HudCyan
import com.example.ui.theme.MilitaryAmber
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.TacticalSteel

@Composable
fun ChapterSelectScreen(
    profile: PlayerProfile,
    records: List<MissionRecord>,
    onDifficultyChange: (DifficultyLevel) -> Unit,
    onLaunchChapter: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedNum by remember { mutableIntStateOf(profile.lastPlayedChapter.toInt().coerceIn(1, 7)) }
    val selectedChapter = GameCatalog.chapterByNumber(selectedNum)
    val isUnlocked = selectedNum <= profile.highestUnlockedChapter.toInt()
    val record = records.firstOrNull { it.chapterNumber.toInt() == selectedNum }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalGraphite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chapters_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar ao QG", tint = MilitaryAmber)
                }
                Spacer(Modifier.width(6.dp))
                Text("SELEÇÃO DE CAPÍTULOS", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DifficultyLevel.entries.forEach { diff ->
                    val active = profile.difficulty() == diff
                    FilterChip(
                        selected = active,
                        onClick = { onDifficultyChange(diff) },
                        label = { Text(diff.labelPt.uppercase(), style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MilitaryAmber,
                            selectedLabelColor = AbyssalGraphite
                        ),
                        modifier = Modifier.testTag("difficulty_${diff.name.lowercase()}")
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Chapter List
            LazyColumn(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(GameCatalog.chapters) { chapter ->
                    val unlocked = chapter.chapterNumber <= profile.highestUnlockedChapter.toInt()
                    val completed = profile.completedChapters.contains(chapter.chapterNumber.toLong())
                    val selected = chapter.chapterNumber == selectedNum

                    Surface(
                        color = if (selected) ElevatedPanel else TacticalSteel,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MilitaryAmber else ArmorBorder
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedNum = chapter.chapterNumber }
                            .testTag("chapter_card_${chapter.chapterNumber}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(chapter.code, style = MaterialTheme.typography.labelSmall, color = if (unlocked) HudCyan else MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    chapter.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant
                                )
                                Text(chapter.locationLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            when {
                                completed -> Icon(Icons.Filled.CheckCircle, contentDescription = "Concluída", tint = ShieldEmerald, modifier = Modifier.size(22.dp))
                                !unlocked -> Icon(Icons.Filled.Lock, contentDescription = "Bloqueada", tint = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            // Chapter Tactical Briefing Detail
            Surface(
                color = TacticalSteel,
                border = BorderStroke(1.dp, ArmorBorder),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    AnimatedContent(
                        targetState = selectedChapter,
                        transitionSpec = { (fadeIn() + slideInVertically { it / 12 }).togetherWith(fadeOut()) },
                        label = "chapterBriefingAnim"
                    ) { chap ->
                        val chapRecord = records.firstOrNull { it.chapterNumber.toInt() == chap.chapterNumber }
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${chap.code} // ${chap.locationLabel.uppercase()}", style = MaterialTheme.typography.labelMedium, color = HudCyan)
                                Surface(
                                    color = ElevatedPanel,
                                    border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.6f)),
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = "CLIMA: ${chap.biome.weather.labelPt.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HudCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(chap.title, style = MaterialTheme.typography.displayMedium, color = MilitaryAmber)
                            Spacer(Modifier.height(10.dp))
                            Text(chap.synopsis, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(10.dp))

                            Surface(
                                color = ElevatedPanel,
                                border = BorderStroke(1.dp, ArmorBorder),
                                shape = MaterialTheme.shapes.extraSmall
                            ) {
                                val leadSpeaker = chap.introDialogues.firstOrNull()?.speaker ?: "CPT. HENRIQUE DORIA"
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CharacterPortraitAvatar(
                                        speaker = leadSpeaker,
                                        size = 46.dp,
                                        accent = HudCyan,
                                        showLiveDot = false
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(leadSpeaker, style = MaterialTheme.typography.labelSmall, color = HudCyan)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = chap.briefingQuote,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMiniChip("RECOMPENSA", "+${chap.completionXp} XP / +${chap.completionCredits} CR", MilitaryAmber)
                                if (chap.unlockWeaponId != null) {
                                    val wName = GameCatalog.weaponById(chap.unlockWeaponId).name
                                    StatMiniChip("DESBLOQUEIA", wName, HudCyan)
                                }
                                if (chap.chapterNumber == 5 || chap.chapterNumber == 7) {
                                    val bossLabel = if (chap.chapterNumber == 5) "Colosso do Abismo" else "Matriarca Leviatã"
                                    StatMiniChip("CHEFE ALFA", bossLabel, MilitaryAmber)
                                }
                                if (chapRecord != null && chapRecord.completed) {
                                    StatMiniChip("RECORDE", "${chapRecord.bestScore} PTS • ${chapRecord.bestTimeSeconds}s", ShieldEmerald)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onLaunchChapter(selectedChapter.chapterNumber) },
                        enabled = isUnlocked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MilitaryAmber,
                            contentColor = AbyssalGraphite
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("launch_chapter_button")
                    ) {
                        Icon(if (isUnlocked) Icons.Filled.PlayArrow else Icons.Filled.Lock, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isUnlocked) "INICIAR ${selectedChapter.code} — ${selectedChapter.title}" else "CONCLUA A MISSÃO ANTERIOR PARA DESBLOQUEAR",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniChip(label: String, value: String, accent: androidx.compose.ui.graphics.Color) {
    Surface(
        color = ElevatedPanel,
        border = BorderStroke(1.dp, ArmorBorder),
        shape = MaterialTheme.shapes.extraSmall
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelMedium, color = accent)
        }
    }
}
