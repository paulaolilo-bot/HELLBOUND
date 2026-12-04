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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.GameCatalog
import com.example.data.PlayerProfile
import com.example.data.WeaponSpec
import com.example.data.WeaponStatType
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HudCyan
import com.example.ui.theme.MilitaryAmber
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.TacticalSteel

@Composable
fun ArsenalScreen(
    profile: PlayerProfile,
    onUnlockWeapon: (WeaponSpec) -> Unit,
    onUpgradeWeapon: (String, WeaponStatType) -> Unit,
    onEquipWeapon: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedWeaponId by remember { mutableStateOf(profile.equippedPrimaryId) }
    val weapon = GameCatalog.weaponById(selectedWeaponId)
    val unlocked = profile.unlockedWeaponIds.contains(weapon.id)
    val isPrimary = profile.equippedPrimaryId == weapon.id
    val isSecondary = profile.equippedSecondaryId == weapon.id

    val dmgLvl = profile.damageLevel(weapon.id)
    val magLvl = profile.magLevel(weapon.id)
    val relLvl = profile.reloadLevel(weapon.id)
    val recLvl = profile.recoilLevel(weapon.id)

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("arsenal_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar ao QG", tint = MilitaryAmber)
                }
                Spacer(Modifier.width(6.dp))
                Text("ARSENAL DA VANGUARDA", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            }
            Surface(
                color = TacticalSteel,
                border = BorderStroke(1.dp, MilitaryAmber.copy(alpha = 0.7f)),
                shape = MaterialTheme.shapes.extraSmall
            ) {
                Text(
                    text = "${profile.tacticalCredits} CRÉDITOS TÁTICOS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MilitaryAmber,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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
            // 7 Weapons List
            LazyColumn(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(GameCatalog.weapons) { w ->
                    val wUnlocked = profile.unlockedWeaponIds.contains(w.id)
                    val selected = w.id == weapon.id
                    val badge = when {
                        profile.equippedPrimaryId == w.id -> "PRIMÁRIA"
                        profile.equippedSecondaryId == w.id -> "SECUNDÁRIA"
                        wUnlocked -> "PRONTA"
                        else -> "${w.unlockCost} CR"
                    }

                    Surface(
                        color = if (selected) ElevatedPanel else TacticalSteel,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MilitaryAmber else ArmorBorder),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedWeaponId = w.id }
                            .testTag("weapon_card_${w.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(w.category.labelPt.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color(w.accentColorHex))
                                Text(w.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!wUnlocked) {
                                    Icon(Icons.Filled.Lock, contentDescription = "Bloqueada", tint = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (profile.equippedPrimaryId == w.id || profile.equippedSecondaryId == w.id) ShieldEmerald else MilitaryAmber
                                )
                            }
                        }
                    }
                }
            }

            // Weapon Specs & Upgrades Detail Panel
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
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(weapon.category.labelPt.uppercase(), style = MaterialTheme.typography.labelMedium, color = Color(weapon.accentColorHex))
                                Text(weapon.name, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Text(
                                text = "${weapon.fireRateRpm.toInt()} RPM  •  ALCANCE ${weapon.rangeMeters.toInt()}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = HudCyan
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(weapon.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        Spacer(Modifier.height(14.dp))

                        // 4 Upgradeable Attributes
                        UpgradeStatRow(
                            label = "DANO BALÍSTICO",
                            valueText = "${GameCatalog.effectiveDamage(weapon, dmgLvl).toInt()}" + if (weapon.pellets > 1) " x${weapon.pellets}" else "",
                            level = dmgLvl,
                            unlocked = unlocked,
                            credits = profile.tacticalCredits,
                            testTag = "upgrade_damage",
                            onUpgrade = { onUpgradeWeapon(weapon.id, WeaponStatType.DAMAGE) }
                        )
                        Spacer(Modifier.height(8.dp))
                        UpgradeStatRow(
                            label = "CAPACIDADE DO PENTE",
                            valueText = "${GameCatalog.effectiveMagSize(weapon, magLvl)} balas",
                            level = magLvl,
                            unlocked = unlocked,
                            credits = profile.tacticalCredits,
                            testTag = "upgrade_magazine",
                            onUpgrade = { onUpgradeWeapon(weapon.id, WeaponStatType.MAGAZINE) }
                        )
                        Spacer(Modifier.height(8.dp))
                        UpgradeStatRow(
                            label = "VELOCIDADE DE RECARGA",
                            valueText = "%.2fs".format(GameCatalog.effectiveReloadSec(weapon, relLvl)),
                            level = relLvl,
                            unlocked = unlocked,
                            credits = profile.tacticalCredits,
                            testTag = "upgrade_reload",
                            onUpgrade = { onUpgradeWeapon(weapon.id, WeaponStatType.RELOAD) }
                        )
                        Spacer(Modifier.height(8.dp))
                        UpgradeStatRow(
                            label = "CONTROLE DE RECUO",
                            valueText = "Estabilidade ${((1f - (GameCatalog.effectiveRecoil(weapon, recLvl) / 3f)).coerceIn(0.15f, 0.98f) * 100).toInt()}%",
                            level = recLvl,
                            unlocked = unlocked,
                            credits = profile.tacticalCredits,
                            testTag = "upgrade_recoil",
                            onUpgrade = { onUpgradeWeapon(weapon.id, WeaponStatType.RECOIL) }
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // Equip / Unlock Actions
                    if (!unlocked) {
                        Button(
                            onClick = { onUnlockWeapon(weapon) },
                            enabled = profile.tacticalCredits >= weapon.unlockCost,
                            colors = ButtonDefaults.buttonColors(containerColor = MilitaryAmber, contentColor = AbyssalGraphite),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("unlock_weapon_button")
                        ) {
                            Text(
                                text = if (profile.tacticalCredits >= weapon.unlockCost)
                                    "DESBLOQUEAR POR ${weapon.unlockCost} CR"
                                else "CRÉDITOS INSUFICIENTES (${weapon.unlockCost} CR)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onEquipWeapon(weapon.id, true) },
                                enabled = !isPrimary,
                                colors = ButtonDefaults.buttonColors(containerColor = MilitaryAmber, contentColor = AbyssalGraphite),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("equip_primary_button")
                            ) {
                                if (isPrimary) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(if (isPrimary) "PRIMÁRIA ATIVA" else "EQUIPAR PRIMÁRIA", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onEquipWeapon(weapon.id, false) },
                                enabled = !isSecondary,
                                border = BorderStroke(1.dp, if (isSecondary) ShieldEmerald else HudCyan),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("equip_secondary_button")
                            ) {
                                Text(
                                    if (isSecondary) "SECUNDÁRIA ATIVA" else "EQUIPAR SECUNDÁRIA",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSecondary) ShieldEmerald else HudCyan
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpgradeStatRow(
    label: String,
    valueText: String,
    level: Int,
    unlocked: Boolean,
    credits: Long,
    testTag: String,
    onUpgrade: () -> Unit
) {
    val cost = GameCatalog.upgradeCost(level)
    val canUpgrade = unlocked && level < 5 && credits >= cost

    Surface(
        color = ElevatedPanel,
        border = BorderStroke(1.dp, ArmorBorder),
        shape = MaterialTheme.shapes.extraSmall
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$valueText  (Nv.$level/5)", style = MaterialTheme.typography.labelSmall, color = HudCyan)
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (level + 1) / 6f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp),
                    color = MilitaryAmber,
                    trackColor = ArmorBorder
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onUpgrade,
                enabled = canUpgrade,
                colors = ButtonDefaults.buttonColors(containerColor = MilitaryAmber, contentColor = AbyssalGraphite),
                shape = MaterialTheme.shapes.extraSmall,
                modifier = Modifier
                    .height(40.dp)
                    .testTag(testTag)
            ) {
                if (level >= 5) {
                    Text("MÁX", style = MaterialTheme.typography.labelSmall)
                } else {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Melhorar", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$cost CR", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
