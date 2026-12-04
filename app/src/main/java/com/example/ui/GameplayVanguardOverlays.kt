package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameCatalog
import com.example.data.HordeShopItemType
import com.example.engine.HudSnapshot
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.CrimsonImpact
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HudCyan
import com.example.ui.theme.MilitaryAmber
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.TacticalSteel

@Composable
fun CutsceneLetterboxOverlay(
    hud: HudSnapshot,
    onSkip: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Top cinematic black bar
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(54.dp)
                .background(Color.Black.copy(alpha = 0.94f))
        )

        // Bottom cinematic bar with chapter/arena title and Skip button
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.94f))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hud.cutsceneTitle.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MilitaryAmber
                    )
                    if (hud.cutsceneSubtitle.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = hud.cutsceneSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }

                Spacer(Modifier.width(16.dp))

                OutlinedButton(
                    onClick = onSkip,
                    border = BorderStroke(1.5.dp, MilitaryAmber),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("skip_cutscene_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.cd_skip_cutscene),
                        tint = MilitaryAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("PULAR CENA", style = MaterialTheme.typography.labelLarge, color = MilitaryAmber)
                }
            }
        }
    }
}

@Composable
fun SniperScopeOverlay(hud: HudSnapshot) {
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val scopeRadius = size.minDimension * 0.44f

            // Optical scope outer blackout vignette
            drawRect(
                brush = Brush.radialGradient(
                    0.0f to Color.Transparent,
                    0.78f to Color.Transparent,
                    0.83f to Color.Black.copy(alpha = 0.72f),
                    0.88f to Color.Black.copy(alpha = 0.96f),
                    1.0f to Color.Black,
                    center = Offset(cx, cy),
                    radius = scopeRadius * 1.24f
                ),
                size = size
            )

            val reticleColor = if (hud.targetUnderCrosshair) CrimsonImpact else HudCyan.copy(alpha = 0.92f)

            // Outer optical lens ring
            drawCircle(
                color = reticleColor.copy(alpha = 0.65f),
                radius = scopeRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 3f)
            )

            // Horizontal and vertical mil-dot crosshairs
            drawLine(reticleColor, Offset(cx - scopeRadius, cy), Offset(cx - 10f, cy), strokeWidth = 1.8f)
            drawLine(reticleColor, Offset(cx + 10f, cy), Offset(cx + scopeRadius, cy), strokeWidth = 1.8f)
            drawLine(reticleColor, Offset(cx, cy - scopeRadius), Offset(cx, cy - 10f), strokeWidth = 1.8f)
            drawLine(reticleColor, Offset(cx, cy + 10f), Offset(cx, cy + scopeRadius), strokeWidth = 1.8f)

            // Mil-dot ticks along axes
            for (i in 1..4) {
                val offset = i * (scopeRadius * 0.17f)
                val tick = if (i % 2 == 0) 9f else 5f
                drawLine(reticleColor, Offset(cx - offset, cy - tick), Offset(cx - offset, cy + tick), strokeWidth = 1.6f)
                drawLine(reticleColor, Offset(cx + offset, cy - tick), Offset(cx + offset, cy + tick), strokeWidth = 1.6f)
                drawLine(reticleColor, Offset(cx - tick, cy + offset), Offset(cx + tick, cy + offset), strokeWidth = 1.6f)
            }

            // Center precision illuminated dot
            drawCircle(
                color = if (hud.targetUnderCrosshair) CrimsonImpact else MilitaryAmber,
                radius = 3.2f,
                center = Offset(cx, cy)
            )

            // Hitmarker X inside scope
            if (hud.hitMarkerTimer > 0f) {
                val hmColor = if (hud.hitMarkerCritical) MilitaryAmber else Color.White
                drawLine(hmColor, Offset(cx - 16f, cy - 16f), Offset(cx - 7f, cy - 7f), strokeWidth = 3f)
                drawLine(hmColor, Offset(cx + 7f, cy - 7f), Offset(cx + 16f, cy - 16f), strokeWidth = 3f)
                drawLine(hmColor, Offset(cx - 16f, cy + 16f), Offset(cx - 7f, cy + 7f), strokeWidth = 3f)
                drawLine(hmColor, Offset(cx + 7f, cy + 7f), Offset(cx + 16f, cy + 16f), strokeWidth = 3f)
            }
        }

        // Optical Telemetry Rangefinder Pill
        Surface(
            color = AbyssalGraphite.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, if (hud.targetUnderCrosshair) CrimsonImpact else HudCyan),
            shape = MaterialTheme.shapes.extraSmall,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 152.dp)
                .testTag("sniper_rangefinder_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ÓPTICA 4.0X", style = MaterialTheme.typography.labelSmall, color = MilitaryAmber)
                val distText = if (hud.rangefinderMeters > 0) "${hud.rangefinderMeters}m" else "--m"
                Text(
                    text = "ALVO: $distText",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hud.targetUnderCrosshair) CrimsonImpact else HudCyan
                )
            }
        }
    }
}

@Composable
fun DownedDbnoOverlay(hud: HudSnapshot) {
    val pulseTransition = rememberInfiniteTransition(label = "dbnoPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "dbnoAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .border(BorderStroke(8.dp, CrimsonImpact.copy(alpha = pulseAlpha)))
            .background(CrimsonImpact.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = AbyssalGraphite.copy(alpha = 0.90f),
            border = BorderStroke(2.dp, CrimsonImpact),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .testTag("dbno_overlay")
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .width(320.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocalHospital, contentDescription = null, tint = CrimsonImpact, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("OPERADOR ABATIDO!", style = MaterialTheme.typography.titleMedium, color = CrimsonImpact)
                }

                Text(
                    text = if (hud.reviveProgress > 0.02f) {
                        "CB. MARCUS REYES ESTÁ TE REANIMANDO..."
                    } else {
                        "AGUARDE RESGATE DO CB. MARCUS REYES (${hud.bleedoutSecondsLeft}s)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hud.reviveProgress > 0.02f) ShieldEmerald else MilitaryAmber
                )

                LinearProgressIndicator(
                    progress = {
                        if (hud.reviveProgress > 0.02f) hud.reviveProgress else (hud.bleedoutSecondsLeft / 18f).coerceIn(0f, 1f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = if (hud.reviveProgress > 0.02f) ShieldEmerald else CrimsonImpact,
                    trackColor = ArmorBorder
                )

                Text(
                    text = "Reanimações de emergência restantes: ${hud.revivesRemaining}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AllySquadStatusPill(hud: HudSnapshot) {
    val accent = if (hud.allyDowned) CrimsonImpact else ShieldEmerald
    Surface(
        color = TacticalSteel.copy(alpha = 0.80f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.72f)),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier.testTag("ally_status_pill")
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .width(156.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(hud.allyName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                Text(hud.allyStatusText, style = MaterialTheme.typography.labelSmall, color = accent)
            }
            Spacer(Modifier.height(3.dp))
            LinearProgressIndicator(
                progress = { hud.allyHpFraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = accent,
                trackColor = ArmorBorder
            )
        }
    }
}

@Composable
fun HordeStatusPill(hud: HudSnapshot) {
    Surface(
        color = AbyssalGraphite.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, MilitaryAmber.copy(alpha = 0.75f)),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier.testTag("horde_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ONDA ${hud.hordeWave}", style = MaterialTheme.typography.labelMedium, color = MilitaryAmber)
            Text("SUCATA: ${hud.hordeScrap}", style = MaterialTheme.typography.labelMedium, color = HudCyan)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = ShieldEmerald, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text("${hud.hordeTurretsActive}/3", style = MaterialTheme.typography.labelSmall, color = ShieldEmerald)
            }
            if (hud.hordeDamageBuffActive) {
                Text("+35% DANO", style = MaterialTheme.typography.labelSmall, color = CrimsonImpact)
            }
        }
    }
}

@Composable
fun HordeIntermissionShopOverlay(
    hud: HudSnapshot,
    onBuyItem: (HordeShopItemType) -> Unit,
    onSkipIntermission: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalGraphite.copy(alpha = 0.82f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TacticalSteel,
            border = BorderStroke(1.5.dp, MilitaryAmber),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .testTag("horde_shop_overlay")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "INTERVALO DE FORTIFICAÇÃO — PRÓXIMA ONDA ${hud.hordeWave + 1} EM ${hud.hordeIntermissionSec}s",
                            style = MaterialTheme.typography.titleMedium,
                            color = MilitaryAmber
                        )
                        Text(
                            text = "Use Sucata Tática para instalar Torres Sentinelas 3D, recarregar munição ou fortalecer o esquadrão.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        color = ElevatedPanel,
                        border = BorderStroke(1.dp, HudCyan),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Build, contentDescription = null, tint = HudCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SUCATA: ${hud.hordeScrap}", style = MaterialTheme.typography.titleMedium, color = HudCyan)
                        }
                    }
                }

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(GameCatalog.hordeShopItems) { item ->
                        val canAfford = hud.hordeScrap >= item.scrapCost
                        val turretLimitReached = item.type == HordeShopItemType.SENTRY_TURRET && hud.hordeTurretsActive >= 3
                        val enabled = canAfford && !turretLimitReached

                        Surface(
                            color = ElevatedPanel,
                            border = BorderStroke(1.dp, if (enabled) HudCyan.copy(alpha = 0.7f) else ArmorBorder),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.width(196.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    minLines = 2
                                )
                                Spacer(Modifier.height(2.dp))
                                Button(
                                    onClick = { onBuyItem(item.type) },
                                    enabled = enabled,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MilitaryAmber,
                                        contentColor = AbyssalGraphite
                                    ),
                                    shape = MaterialTheme.shapes.extraSmall,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("horde_buy_${item.type.name.lowercase()}")
                                ) {
                                    Text(
                                        text = if (turretLimitReached) "MÁX. 3 TORRES" else "${item.scrapCost} SUCATA",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Torres Ativas: ${hud.hordeTurretsActive}/3  •  Abates: ${hud.kills}  •  Pontos: ${hud.score}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ShieldEmerald
                    )

                    Button(
                        onClick = onSkipIntermission,
                        colors = ButtonDefaults.buttonColors(containerColor = ShieldEmerald, contentColor = AbyssalGraphite),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("horde_skip_intermission_button")
                    ) {
                        Icon(Icons.Filled.FastForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PRÓXIMA ONDA AGORA", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
