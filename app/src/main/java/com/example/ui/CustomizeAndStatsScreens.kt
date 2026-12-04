package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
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
import com.example.data.CosmeticItem
import com.example.data.CosmeticSlot
import com.example.data.GameCatalog
import com.example.data.PlayerProfile
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HudCyan
import com.example.ui.theme.MilitaryAmber
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.TacticalSteel

@Composable
fun CustomizeStoreScreen(
    profile: PlayerProfile,
    onPurchaseOrEquip: (CosmeticItem) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedSlot by remember { mutableStateOf(CosmeticSlot.ARMOR) }
    val filteredItems = GameCatalog.cosmetics.filter { it.slot == selectedSlot }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalGraphite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("store_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar ao QG", tint = MilitaryAmber)
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text("PERSONALIZAÇÃO & LOJA COSMÉTICA", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text("Itens 100% cosméticos desbloqueados com Créditos Táticos ganhos em combate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Surface(
                color = TacticalSteel,
                border = BorderStroke(1.dp, MilitaryAmber.copy(alpha = 0.7f)),
                shape = MaterialTheme.shapes.extraSmall
            ) {
                Text(
                    text = "${profile.tacticalCredits} CR",
                    style = MaterialTheme.typography.titleMedium,
                    color = MilitaryAmber,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Live 360° Interactive 3D Character Pedestal Showcase
            CharacterShowcase3DCard(
                profile = profile,
                modifier = Modifier
                    .weight(0.43f)
                    .fillMaxSize()
            )

            // Right: Cosmetic Category Chips + Item Grid
            Column(
                modifier = Modifier
                    .weight(0.57f)
                    .fillMaxSize()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CosmeticSlot.entries.forEach { slot ->
                        FilterChip(
                            selected = selectedSlot == slot,
                            onClick = { selectedSlot = slot },
                            label = { Text(slot.labelPt.uppercase(), style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HudCyan,
                                selectedLabelColor = AbyssalGraphite
                            ),
                            modifier = Modifier.testTag("slot_${slot.name.lowercase()}")
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filteredItems) { item ->
                        val owned = profile.ownedSkinIds.contains(item.id)
                        val equipped = when (item.slot) {
                            CosmeticSlot.ARMOR -> profile.equippedArmorSkinId == item.id
                            CosmeticSlot.VISOR -> profile.equippedVisorId == item.id
                            CosmeticSlot.WEAPON_CAMO -> profile.equippedWeaponCamoId == item.id
                        }
                        val primarySwatch = Color(item.primaryRgb[0], item.primaryRgb[1], item.primaryRgb[2])
                        val accentSwatch = Color(item.accentRgb[0], item.accentRgb[1], item.accentRgb[2])

                        Surface(
                            color = TacticalSteel,
                            border = BorderStroke(if (equipped) 2.dp else 1.dp, if (equipped) ShieldEmerald else ArmorBorder),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(primarySwatch, MaterialTheme.shapes.extraSmall)
                                            .border(2.dp, accentSwatch, MaterialTheme.shapes.extraSmall)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { onPurchaseOrEquip(item) },
                                    enabled = !equipped && (owned || profile.tacticalCredits >= item.costCredits),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (owned) HudCyan else MilitaryAmber,
                                        contentColor = AbyssalGraphite
                                    ),
                                    shape = MaterialTheme.shapes.extraSmall,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("cosmetic_btn_${item.id}")
                                ) {
                                    Text(
                                        text = when {
                                            equipped -> "EQUIPADO"
                                            owned -> "EQUIPAR"
                                            else -> "ADQUIRIR • ${item.costCredits} CR"
                                        },
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatsAchievementsScreen(
    profile: PlayerProfile,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalGraphite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("stats_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar ao QG", tint = MilitaryAmber)
            }
            Spacer(Modifier.width(6.dp))
            Text("ESTATÍSTICAS DE COMBATE & CONQUISTAS", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left Combat Telemetry Panel
            Surface(
                color = TacticalSteel,
                border = BorderStroke(1.dp, ArmorBorder),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .weight(0.42f)
                    .verticalScroll(rememberScrollState())
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("TELEMETRIA DO OPERADOR", style = MaterialTheme.typography.titleMedium, color = HudCyan)
                    StatLine("Patente / Nível", "Nível ${profile.level} (${profile.xp} XP)")
                    StatLine("Eliminações Totais", "${profile.totalKills}")
                    StatLine("Tiros Críticos na Cabeça", "${profile.headshots}")
                    StatLine("Execuções Corpo a Corpo", "${profile.meleeExecutions}")
                    StatLine("Abates em Cobertura", "${profile.coverKills}")
                    StatLine("Precisão Geral", "${profile.accuracyPercent()}% (${profile.shotsHit}/${profile.shotsFired})")
                    StatLine("Missões Concluídas", "${profile.missionsCompleted}")
                    StatLine("Capítulos Liberados", "${profile.highestUnlockedChapter}/7")
                    StatLine("Chefes Alfa Derrotados", "${profile.bossDefeatedCount}")
                    StatLine("Recorde Modo Horda", "Onda ${profile.bestHordeWave} (${profile.bestHordeScore} pts)")
                }
            }

            // Right Achievements List
            LazyColumn(
                modifier = Modifier.weight(0.58f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(GameCatalog.achievements) { ach ->
                    val unlocked = profile.unlockedAchievementIds.contains(ach.id)
                    Surface(
                        color = if (unlocked) ElevatedPanel else TacticalSteel,
                        border = BorderStroke(1.dp, if (unlocked) ShieldEmerald else ArmorBorder),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (unlocked) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                                contentDescription = if (unlocked) "Desbloqueada" else "Bloqueada",
                                tint = if (unlocked) ShieldEmerald else MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ach.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Text(ach.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MilitaryAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+${ach.rewardCredits} CR", style = MaterialTheme.typography.labelMedium, color = MilitaryAmber)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ElevatedPanel, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MilitaryAmber)
    }
}
