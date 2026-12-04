package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.data.HudButtonPos
import com.example.data.HudControlId
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HudCyan
import com.example.ui.theme.MilitaryAmber
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.TacticalSteel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onOpenHudEditor: () -> Unit,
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar ao QG", tint = MilitaryAmber)
                }
                Spacer(Modifier.width(6.dp))
                Text("CONFIGURAÇÕES & OTIMIZAÇÃO ANDROID", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            }

            Button(
                onClick = onOpenHudEditor,
                colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = AbyssalGraphite),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("open_hud_editor_button")
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("PERSONALIZAR CONTROLES HUD", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Graphics & Performance Optimization
            Surface(
                color = TacticalSteel,
                border = BorderStroke(1.dp, ArmorBorder),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("QUALIDADE GRÁFICA & DESEMPENHO", style = MaterialTheme.typography.titleMedium, color = MilitaryAmber)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GraphicsQuality.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.graphicsQuality == preset,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(
                                            graphicsQuality = preset,
                                            targetFps = if (preset == GraphicsQuality.LOW) 30 else 60
                                        )
                                    }
                                },
                                label = { Text(preset.labelPt.uppercase(), style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MilitaryAmber,
                                    selectedLabelColor = AbyssalGraphite
                                ),
                                modifier = Modifier.testTag("gfx_${preset.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = settings.graphicsQuality.descriptionPt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Taxa de Quadros Alvo", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 60).forEach { fps ->
                                FilterChip(
                                    selected = settings.targetFps == fps,
                                    onClick = { onUpdateSettings { it.copy(targetFps = fps) } },
                                    label = { Text("$fps FPS", style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = HudCyan,
                                        selectedLabelColor = AbyssalGraphite
                                    )
                                )
                            }
                        }
                    }

                    ToggleRow("Exibir Contador de FPS no HUD", settings.showFps) { enabled ->
                        onUpdateSettings { it.copy(showFps = enabled) }
                    }

                    Surface(
                        color = ElevatedPanel,
                        border = BorderStroke(1.dp, ArmorBorder),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Gamepad, contentDescription = null, tint = ShieldEmerald, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("SUPORTE A CONTROLE BLUETOOTH ATIVO", style = MaterialTheme.typography.labelMedium, color = ShieldEmerald)
                                Text(
                                    "Analógicos: Mover/Mirar • L2/R2: Mirar/Atirar • A: Cobertura/Rolar • X: Recarga • Y: Arma • RB: Granada • R3: Lâmina/Execução",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Right: Controls, Vibration & Audio
            Surface(
                color = TacticalSteel,
                border = BorderStroke(1.dp, ArmorBorder),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("CONTROLES, VIBRAÇÃO & ÁUDIO", style = MaterialTheme.typography.titleMedium, color = HudCyan)

                    SliderRow(
                        label = "Sensibilidade de Mira",
                        value = settings.aimSensitivity,
                        range = 0.35f..2.5f,
                        valueText = "${(settings.aimSensitivity * 100).toInt()}%"
                    ) { v -> onUpdateSettings { it.copy(aimSensitivity = v) } }

                    SliderRow(
                        label = "Escala dos Botões HUD",
                        value = settings.hudScale,
                        range = 0.75f..1.35f,
                        valueText = "${(settings.hudScale * 100).toInt()}%"
                    ) { v -> onUpdateSettings { it.copy(hudScale = v) } }

                    ToggleRow("Vibração Háptica de Combate", settings.vibrationEnabled) { enabled ->
                        onUpdateSettings { it.copy(vibrationEnabled = enabled) }
                    }

                    SliderRow(
                        label = "Volume Geral",
                        value = settings.masterVolume,
                        range = 0f..1f,
                        valueText = "${(settings.masterVolume * 100).toInt()}%"
                    ) { v -> onUpdateSettings { it.copy(masterVolume = v) } }

                    SliderRow(
                        label = "Efeitos Sonoros (Armas & Explosões)",
                        value = settings.sfxVolume,
                        range = 0f..1f,
                        valueText = "${(settings.sfxVolume * 100).toInt()}%"
                    ) { v -> onUpdateSettings { it.copy(sfxVolume = v) } }

                    SliderRow(
                        label = "Música Ambiente Cinematográfica",
                        value = settings.musicVolume,
                        range = 0f..1f,
                        valueText = "${(settings.musicVolume * 100).toInt()}%"
                    ) { v -> onUpdateSettings { it.copy(musicVolume = v) } }
                }
            }
        }
    }
}

@Composable
fun HudEditorScreen(
    settings: GameSettings,
    onSaveLayout: (Float, Map<HudControlId, HudButtonPos>) -> Unit,
    onResetDefault: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var scale by remember(settings.hudScale) { mutableFloatStateOf(settings.hudScale) }
    val positions = remember(settings.hudPositions) {
        mutableStateMapOf<HudControlId, HudButtonPos>().apply { putAll(settings.hudPositions) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalGraphite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Top toolbar
        Surface(
            color = TacticalSteel.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, ArmorBorder),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("ARRASTE OS BOTÕES PARA PERSONALIZAR", style = MaterialTheme.typography.labelMedium, color = MilitaryAmber)
                Text("Escala ${(scale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = HudCyan)
                Slider(
                    value = scale,
                    onValueChange = { scale = it },
                    valueRange = 0.75f..1.35f,
                    modifier = Modifier.width(120.dp),
                    colors = SliderDefaults.colors(thumbColor = MilitaryAmber, activeTrackColor = MilitaryAmber)
                )
                OutlinedButton(
                    onClick = {
                        scale = 1.0f
                        HudControlId.entries.forEach { c -> positions[c] = HudButtonPos(c.defaultX, c.defaultY) }
                        onResetDefault()
                    },
                    modifier = Modifier.height(40.dp)
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = "Restaurar", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PADRÃO", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = {
                        onSaveLayout(scale, positions.toMap())
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ShieldEmerald, contentColor = AbyssalGraphite),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("save_hud_layout_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = "Salvar", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SALVAR", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Draggable HUD Control Nodes
        HudControlId.entries.forEach { control ->
            val pos = positions[control] ?: HudButtonPos(control.defaultX, control.defaultY)
            val baseDp = if (control == HudControlId.JOYSTICK) 96.dp else if (control == HudControlId.FIRE) 72.dp else 56.dp
            val sizeDp = baseDp * scale
            val sizePx = with(density) { sizeDp.toPx() }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (pos.xFrac * widthPx - sizePx / 2f).roundToInt(),
                            y = (pos.yFrac * heightPx - sizePx / 2f).roundToInt()
                        )
                    }
                    .size(sizeDp)
                    .background(ElevatedPanel.copy(alpha = 0.85f), CircleShape)
                    .border(2.dp, if (control == HudControlId.FIRE) MilitaryAmber else HudCyan, CircleShape)
                    .pointerInput(control) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val cur = positions[control] ?: HudButtonPos(control.defaultX, control.defaultY)
                            val nx = (cur.xFrac + dragAmount.x / widthPx).coerceIn(0.06f, 0.94f)
                            val ny = (cur.yFrac + dragAmount.y / heightPx).coerceIn(0.18f, 0.92f)
                            positions[control] = HudButtonPos(nx, ny)
                        }
                    }
                    .testTag("hud_drag_${control.name.lowercase()}")
            ) {
                Text(
                    text = control.labelPt.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = AbyssalGraphite, checkedTrackColor = MilitaryAmber)
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MilitaryAmber)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = MilitaryAmber, activeTrackColor = MilitaryAmber, inactiveTrackColor = ArmorBorder)
        )
    }
}
