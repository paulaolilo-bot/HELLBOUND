package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Whatshot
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DifficultyLevel
import com.example.data.GameCatalog
import com.example.data.HordeLeaderboardEntry
import com.example.data.PlayerProfile
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.CrimsonImpact
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HudCyan
import com.example.ui.theme.MilitaryAmber
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.TacticalSteel

@Composable
fun HordeHubScreen(
    profile: PlayerProfile,
    leaderboard: List<HordeLeaderboardEntry>,
    onDifficultyChange: (DifficultyLevel) -> Unit,
    onLaunchHorde: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedArenaId by remember { mutableStateOf(GameCatalog.hordeArenas.first().id) }
    val selectedArena = GameCatalog.hordeArenaById(selectedArenaId)
    val blueprintChapter = GameCatalog.chapterByNumber(selectedArena.chapterBlueprint)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalGraphite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Top Header with Difficulty Filter
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("horde_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar ao QG", tint = MilitaryAmber)
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text("MODO HORDA: SOBREVIVÊNCIA", style = MaterialTheme.typography.headlineMedium, color = MilitaryAmber)
                    Text(
                        "Ondas infinitas • Torres Sentinelas 3D • Ranking Global na Nuvem",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DifficultyLevel.entries.forEach { diff ->
                    FilterChip(
                        selected = profile.difficulty() == diff,
                        onClick = { onDifficultyChange(diff) },
                        label = { Text(diff.labelPt.uppercase(), style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MilitaryAmber,
                            selectedLabelColor = AbyssalGraphite
                        ),
                        modifier = Modifier.testTag("horde_diff_${diff.name.lowercase()}")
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
            // Left: Arena Selector + Personal Record + Launch CTA
            Column(
                modifier = Modifier
                    .weight(0.48f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Personal Best Strip
                    Surface(
                        color = ElevatedPanel,
                        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.7f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = HudCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("SEU RECORDE PESSOAL", style = MaterialTheme.typography.labelMedium, color = HudCyan)
                            }
                            Text(
                                text = "ONDA ${profile.bestHordeWave}  •  ${profile.bestHordeScore} PTS",
                                style = MaterialTheme.typography.titleSmall,
                                color = MilitaryAmber
                            )
                        }
                    }

                    Text("SELECIONE A ARENA DE DEFESA", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    GameCatalog.hordeArenas.forEach { arena ->
                        val selected = arena.id == selectedArenaId
                        val arenaWeather = GameCatalog.chapterByNumber(arena.chapterBlueprint).biome.weather.labelPt
                        Surface(
                            color = if (selected) ElevatedPanel else TacticalSteel,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MilitaryAmber else ArmorBorder),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedArenaId = arena.id }
                                .testTag("horde_arena_${arena.id}")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(arena.name.uppercase(), style = MaterialTheme.typography.titleSmall, color = if (selected) MilitaryAmber else MaterialTheme.colorScheme.onSurface)
                                    Text(arenaWeather.uppercase(), style = MaterialTheme.typography.labelSmall, color = HudCyan)
                                }
                                Text(arena.location, style = MaterialTheme.typography.labelSmall, color = ShieldEmerald)
                                Spacer(Modifier.height(2.dp))
                                Text(arena.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                Button(
                    onClick = { onLaunchHorde(selectedArena.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = MilitaryAmber, contentColor = AbyssalGraphite),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("launch_horde_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "INICIAR HORDA — ${selectedArena.name.uppercase()} (${blueprintChapter.biome.weather.labelPt.uppercase()})",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Right: Live Cloud Global Leaderboard (Top 25)
            Surface(
                color = TacticalSteel,
                border = BorderStroke(1.dp, ArmorBorder),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .weight(0.52f)
                    .fillMaxHeight()
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MilitaryAmber, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("RANKING GLOBAL DA FRONTEIRA", style = MaterialTheme.typography.titleMedium, color = MilitaryAmber)
                        }
                        Text("TOP 25 NUVEM", style = MaterialTheme.typography.labelSmall, color = ShieldEmerald)
                    }

                    Spacer(Modifier.height(8.dp))

                    if (leaderboard.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Whatshot, contentDescription = null, tint = CrimsonImpact, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("NENHUM REGISTRO DE HORDA AINDA", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Complete sua primeira defesa no Modo Horda para estrear no ranking global da Vanguarda 7.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(leaderboard) { index, entry ->
                                val rank = index + 1
                                val isCurrentUser = entry.userId == profile.userId
                                val rankColor = when (rank) {
                                    1 -> MilitaryAmber
                                    2 -> Color(0xFFD6DCE5)
                                    3 -> Color(0xFFD48854)
                                    else -> HudCyan
                                }
                                val arenaTitle = GameCatalog.hordeArenaById(entry.arenaId).name
                                val diffLabel = DifficultyLevel.fromRaw(entry.difficulty).labelPt

                                Surface(
                                    color = if (isCurrentUser) ElevatedPanel else AbyssalGraphite.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, if (isCurrentUser) ShieldEmerald else ArmorBorder),
                                    shape = MaterialTheme.shapes.extraSmall,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "#$rank",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = rankColor,
                                                modifier = Modifier.width(34.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = if (isCurrentUser) "${entry.callsign} (VOCÊ)" else entry.callsign,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (isCurrentUser) ShieldEmerald else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "$arenaTitle • $diffLabel • ${entry.kills} abates",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("ONDA ${entry.bestWave}", style = MaterialTheme.typography.labelLarge, color = MilitaryAmber)
                                            Text("${entry.bestScore} PTS", style = MaterialTheme.typography.labelSmall, color = HudCyan)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
