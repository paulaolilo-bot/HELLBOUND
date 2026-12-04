package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameCatalog
import com.example.data.PlayerProfile
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.CrimsonImpact
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HudCyan
import com.example.ui.theme.MilitaryAmber
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.TacticalSteel
import com.example.viewmodel.AppScreen

@Composable
fun MainMenuScreen(
    profile: PlayerProfile,
    onContinueCampaign: () -> Unit,
    onNewCampaign: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onSignOut: () -> Unit
) {
    var showNewCampaignDialog by remember { mutableStateOf(false) }
    val activeChapter = GameCatalog.chapterByNumber(profile.lastPlayedChapter.toInt())
    val primaryWeapon = GameCatalog.weaponById(profile.equippedPrimaryId)
    val secondaryWeapon = GameCatalog.weaponById(profile.equippedSecondaryId)
    val armorSkin = GameCatalog.cosmeticById(profile.equippedArmorSkinId)
    val xpNeeded = GameCatalog.xpRequiredForLevel(profile.level.toInt()).coerceAtLeast(1)
    val xpProgress = ((profile.xp % xpNeeded).toFloat() / xpNeeded.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalGraphite)
    ) {
        val briefingPainter = rememberSafeDrawablePainter(R.drawable.img_briefing_ops_1796407906703, maxDimPx = 1280)
        if (briefingPainter != null) {
            Image(
                painter = briefingPainter,
                contentDescription = stringResource(R.string.cd_briefing_ops),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to AbyssalGraphite.copy(alpha = 0.94f),
                        0.55f to AbyssalGraphite.copy(alpha = 0.78f),
                        1.0f to AbyssalGraphite.copy(alpha = 0.88f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Top Soldier Command Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CharacterPortraitAvatar(
                        speaker = "SGT. LUCAS VARGA",
                        size = 44.dp,
                        accent = MilitaryAmber,
                        showLiveDot = true
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.game_full_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MilitaryAmber
                        )
                        Text(
                            text = "OPERADOR: ${profile.callsign}  •  DIFICULDADE: ${profile.difficulty().labelPt.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Level & XP Pill
                    Surface(
                        color = TacticalSteel.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, ArmorBorder),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(
                                text = "NÍVEL ${profile.level}  •  ${profile.xp} XP",
                                style = MaterialTheme.typography.labelMedium,
                                color = HudCyan
                            )
                            Spacer(Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { xpProgress },
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(4.dp),
                                color = HudCyan,
                                trackColor = ArmorBorder
                            )
                        }
                    }

                    // Tactical Credits Pill
                    Surface(
                        color = TacticalSteel.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, MilitaryAmber.copy(alpha = 0.65f)),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${profile.tacticalCredits}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MilitaryAmber
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "CR",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = stringResource(R.string.menu_sign_out),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Main Split Landscape Command Grid
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Left Tactical Navigation Column
                Column(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onContinueCampaign,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MilitaryAmber,
                            contentColor = AbyssalGraphite
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("continue_campaign_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.menu_continue).uppercase()} (${activeChapter.code})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showNewCampaignDialog = true },
                            border = BorderStroke(1.dp, ArmorBorder),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("new_campaign_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = HudCyan)
                            Spacer(Modifier.width(6.dp))
                            Text("NOVA CAMPANHA", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }

                        OutlinedButton(
                            onClick = { onNavigate(AppScreen.ChapterSelect) },
                            border = BorderStroke(1.dp, ArmorBorder),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("chapters_button")
                        ) {
                            Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp), tint = MilitaryAmber)
                            Spacer(Modifier.width(6.dp))
                            Text("CAPÍTULOS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    MenuNavCard(
                        icon = Icons.Filled.Whatshot,
                        title = "MODO HORDA: SOBREVIVÊNCIA",
                        subtitle = "Recorde: Onda ${profile.bestHordeWave} • ${profile.bestHordeScore} pts • Ranking Global",
                        accent = CrimsonImpact,
                        testTag = "horde_mode_button",
                        onClick = { onNavigate(AppScreen.HordeHub) }
                    )

                    MenuNavCard(
                        icon = Icons.Filled.GpsFixed,
                        title = "ARSENAL E MELHORIAS",
                        subtitle = "${profile.unlockedWeaponIds.size}/7 armas desbloqueadas",
                        accent = MilitaryAmber,
                        testTag = "arsenal_button",
                        onClick = { onNavigate(AppScreen.Arsenal) }
                    )

                    MenuNavCard(
                        icon = Icons.Filled.Storefront,
                        title = "PERSONALIZAÇÃO & LOJA",
                        subtitle = "Armadura: ${armorSkin.name} • ${profile.ownedSkinIds.size} itens",
                        accent = HudCyan,
                        testTag = "customize_button",
                        onClick = { onNavigate(AppScreen.CustomizeStore) }
                    )

                    MenuNavCard(
                        icon = Icons.Filled.EmojiEvents,
                        title = "ESTATÍSTICAS & CONQUISTAS",
                        subtitle = "${profile.totalKills} abates • ${profile.unlockedAchievementIds.size}/${GameCatalog.achievements.size} conquistas",
                        accent = ShieldEmerald,
                        testTag = "stats_button",
                        onClick = { onNavigate(AppScreen.StatsAchievements) }
                    )

                    MenuNavCard(
                        icon = Icons.Filled.Settings,
                        title = "CONFIGURAÇÕES & EDITOR HUD",
                        subtitle = "Gráficos Baixa/Média/Alta • Controles • Áudio",
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        testTag = "settings_button",
                        onClick = { onNavigate(AppScreen.Settings) }
                    )
                }

                // Right Active Mission Briefing & Loadout Card
                Column(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = TacticalSteel.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, ArmorBorder),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "DIRETRIZ ATIVA // ${activeChapter.code}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = HudCyan
                                    )
                                    Text(
                                        text = "${profile.completedChapters.size}/7 CAPÍTULOS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ShieldEmerald
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = activeChapter.title,
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = activeChapter.locationLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MilitaryAmber
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = activeChapter.synopsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                color = ElevatedPanel.copy(alpha = 0.9f),
                                border = BorderStroke(1.dp, ArmorBorder),
                                shape = MaterialTheme.shapes.extraSmall
                            ) {
                                val briefingSpeaker = activeChapter.introDialogues.firstOrNull()?.speaker ?: "CPT. HENRIQUE DORIA"
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CharacterPortraitAvatar(
                                        speaker = briefingSpeaker,
                                        size = 44.dp,
                                        accent = HudCyan,
                                        showLiveDot = false
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = activeChapter.briefingQuote,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Active Loadout Strip
                    Surface(
                        color = TacticalSteel.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, ArmorBorder),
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
                                Column {
                                    Text("CARGA EQUIPADA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "${primaryWeapon.name}  +  ${secondaryWeapon.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            TextButton(onClick = { onNavigate(AppScreen.Arsenal) }) {
                                Text("ALTERAR", style = MaterialTheme.typography.labelMedium, color = MilitaryAmber)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewCampaignDialog) {
        AlertDialog(
            onDismissRequest = { showNewCampaignDialog = false },
            containerColor = TacticalSteel,
            title = { Text("Iniciar Nova Campanha?", style = MaterialTheme.typography.titleLarge, color = MilitaryAmber) },
            text = {
                Text(
                    "Você começará novamente pela Missão 01 — A Queda a partir do primeiro checkpoint. Suas armas desbloqueadas, melhorias, créditos e skins permanecem salvos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNewCampaignDialog = false
                        onNewCampaign()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MilitaryAmber, contentColor = AbyssalGraphite)
                ) {
                    Text("INICIAR MISSÃO 01")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewCampaignDialog = false }) {
                    Text("CANCELAR", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun MenuNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = TacticalSteel.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, ArmorBorder),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
