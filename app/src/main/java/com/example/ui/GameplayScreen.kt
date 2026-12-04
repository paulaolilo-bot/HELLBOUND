package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.GameCatalog
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.data.HordeOutcomePayload
import com.example.data.HudButtonPos
import com.example.data.HudControlId
import com.example.data.MissionOutcomePayload
import com.example.data.PlayerProfile
import com.example.engine.GameEngine
import com.example.engine.GameGLRenderer
import com.example.engine.GameMode
import com.example.engine.GamepadInputBridge
import com.example.engine.HudSnapshot
import com.example.engine.MissionEndState
import com.example.engine.ProceduralAudioEngine
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.CrimsonImpact
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HudCyan
import com.example.ui.theme.MilitaryAmber
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.TacticalSteel
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun GameplayScreen(
    chapterNumber: Int,
    initialCheckpoint: Int,
    gameMode: GameMode = GameMode.CAMPAIGN,
    hordeArenaId: String = "sector_zero",
    profile: PlayerProfile,
    settings: GameSettings,
    newlyUnlockedAchievements: List<String>,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onCheckpointReached: (Int) -> Unit,
    onMissionEnded: (MissionOutcomePayload) -> Unit,
    onHordeEnded: (HordeOutcomePayload) -> Unit = {},
    onLaunchNextChapter: (Int) -> Unit,
    onExitToMenu: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val audioEngine = remember { ProceduralAudioEngine(context.applicationContext) }
    var hud by remember { mutableStateOf(HudSnapshot()) }
    var isPaused by remember { mutableStateOf(false) }

    val engine = remember(chapterNumber, initialCheckpoint, gameMode, hordeArenaId) {
        GameEngine(
            chapterNumber = chapterNumber,
            profile = profile,
            initialCheckpoint = initialCheckpoint,
            gameMode = gameMode,
            hordeArenaId = hordeArenaId,
            playIntroCutscene = true,
            onAudioCue = { cue -> audioEngine.playCue(cue) },
            onCheckpointReached = onCheckpointReached,
            onMissionEnded = onMissionEnded,
            onHordeEnded = onHordeEnded
        )
    }

    LaunchedEffect(settings) {
        engine.settings = settings
        audioEngine.settings = settings
    }

    LaunchedEffect(isPaused) {
        engine.paused = isPaused
    }

    DisposableEffect(engine) {
        GamepadInputBridge.activeEngine = engine
        audioEngine.startAmbientMusic()
        onDispose {
            if (GamepadInputBridge.activeEngine === engine) {
                GamepadInputBridge.activeEngine = null
            }
            audioEngine.release()
        }
    }

    BackHandler {
        if (hud.cutsceneActive) {
            engine.skipCutscene()
        } else if (hud.missionEndState == MissionEndState.PLAYING) {
            isPaused = !isPaused
        } else {
            onExitToMenu()
        }
    }

    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    isPaused = true
                    glViewRef?.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize().background(AbyssalGraphite)) {
        // 1. Live OpenGL ES 3.0 3D Viewport
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    runCatching { setEGLConfigChooser(8, 8, 8, 8, 16, 0) }
                    preserveEGLContextOnPause = true
                    setRenderer(GameGLRenderer(ctx, engine) { snapshot -> hud = snapshot })
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Right-side velocity-aware drag-to-aim 3D camera gesture area
        if (!isPaused && !hud.cutsceneActive && !hud.hordeIntermissionActive && hud.missionEndState == MissionEndState.PLAYING) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(0.62f)
                    .fillMaxSize()
                    .pointerInput(engine) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val mag = sqrt(dragAmount.x * dragAmount.x + dragAmount.y * dragAmount.y)
                            val accelBoost = 1f + (mag / 48f).coerceAtMost(0.65f)
                            engine.input.addLookDelta(
                                dragAmount.x * 0.22f * accelBoost,
                                -dragAmount.y * 0.16f * accelBoost
                            )
                        }
                    }
            )
        }

        // 3. Sniper Optical Scope OR Center Reticle, Hitmarker & Directional Damage Arcs
        if (!hud.cutsceneActive && hud.missionEndState == MissionEndState.PLAYING) {
            if (hud.isSniperScopeActive) {
                SniperScopeOverlay(hud = hud)
            } else {
                TacticalReticleAndDamageOverlay(hud = hud)
            }
        }

        // 3B. DBNO (Downed But Not Out) Revive Overlay
        if (hud.isDowned && !hud.cutsceneActive && hud.missionEndState == MissionEndState.PLAYING) {
            DownedDbnoOverlay(hud = hud)
        }

        // 4. Top Tactical Telemetry & Boss Bar (hidden during intro cutscene)
        if (!hud.cutsceneActive) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Top-Left: Radar + Shield/HP/Stamina + Ally Squadmate Status
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                TacticalMiniRadar(blips = hud.radarBlips)

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Surface(
                        color = TacticalSteel.copy(alpha = 0.80f),
                        border = BorderStroke(1.dp, ArmorBorder),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).width(156.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("ESCUDO", style = MaterialTheme.typography.labelSmall, color = HudCyan)
                                Text("${hud.shield}/${hud.maxShield}", style = MaterialTheme.typography.labelSmall, color = HudCyan)
                            }
                            LinearProgressIndicator(
                                progress = { hud.shield.toFloat() / hud.maxShield.coerceAtLeast(1) },
                                modifier = Modifier.fillMaxWidth().height(5.dp),
                                color = HudCyan,
                                trackColor = ArmorBorder
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("SAÚDE", style = MaterialTheme.typography.labelSmall, color = if (hud.hp < 35) CrimsonImpact else ShieldEmerald)
                                Text("${hud.hp}/${hud.maxHp}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                            LinearProgressIndicator(
                                progress = { hud.hp.toFloat() / hud.maxHp.coerceAtLeast(1) },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = if (hud.hp < 35) CrimsonImpact else ShieldEmerald,
                                trackColor = ArmorBorder
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                val posture = when {
                                    hud.isDowned -> "ABATIDO"
                                    hud.isSliding -> "DESLIZANDO"
                                    hud.isInCover -> "EM COBERTURA"
                                    hud.isCrouching -> "AGACHADO"
                                    hud.isSprinting -> "SPRINT"
                                    else -> "EM COMBATE"
                                }
                                val postureColor = when {
                                    hud.isDowned -> CrimsonImpact
                                    hud.isSliding || hud.isInCover -> HudCyan
                                    else -> MilitaryAmber
                                }
                                Text(posture, style = MaterialTheme.typography.labelSmall, color = postureColor)
                                Text("EST ${hud.stamina}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    AllySquadStatusPill(hud = hud)
                }
            }

            // Top-Center: Active Objective + Horde Telemetry + Boss Health Bar + Alerts
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = TacticalSteel.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, MilitaryAmber.copy(alpha = 0.65f)),
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(hud.objectiveText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("${hud.chapterTitle}  •  ${hud.objectiveProgress}", style = MaterialTheme.typography.labelSmall, color = MilitaryAmber)
                    }
                }

                if (hud.gameMode == GameMode.HORDE) {
                    Spacer(Modifier.height(5.dp))
                    HordeStatusPill(hud = hud)
                }

                // Boss Health Bar with Phase Indicators
                if (hud.bossName != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = AbyssalGraphite.copy(alpha = 0.88f),
                        border = BorderStroke(1.5.dp, CrimsonImpact),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).width(280.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(hud.bossName!!.uppercase(), style = MaterialTheme.typography.labelMedium, color = CrimsonImpact)
                                Text("FASE ${hud.bossPhase}/3", style = MaterialTheme.typography.labelSmall, color = MilitaryAmber)
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { hud.bossHpFraction },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = CrimsonImpact,
                                trackColor = ArmorBorder
                            )
                        }
                    }
                }

                if (hud.bossWarningText != null) {
                    Spacer(Modifier.height(4.dp))
                    Surface(color = CrimsonImpact.copy(alpha = 0.88f), shape = MaterialTheme.shapes.extraSmall) {
                        Text(
                            text = hud.bossWarningText!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                if (hud.checkpointBannerText != null) {
                    Spacer(Modifier.height(4.dp))
                    Surface(color = ShieldEmerald.copy(alpha = 0.90f), shape = MaterialTheme.shapes.extraSmall) {
                        Text(
                            text = hud.checkpointBannerText!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = AbyssalGraphite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Top-Right: Weapon Ammo Readout, FPS & Pause
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = TacticalSteel.copy(alpha = 0.84f),
                    border = BorderStroke(1.dp, if (hud.activeReloadBuffActive) MilitaryAmber else ArmorBorder),
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(hud.weaponName.uppercase(), style = MaterialTheme.typography.labelMedium, color = MilitaryAmber)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${hud.ammoInMag}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (hud.ammoInMag <= 3) CrimsonImpact else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = " / ${hud.reserveAmmo}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        if (settings.showFps) {
                            Text("${hud.fps} FPS • ${settings.graphicsQuality.labelPt.uppercase()}", style = MaterialTheme.typography.labelSmall, color = HudCyan)
                        }
                    }
                }

                // Tactical Left/Right Over-the-Shoulder Camera Swap
                Surface(
                    color = TacticalSteel.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.72f)),
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    IconButton(
                        onClick = { engine.input.swapShoulderPressed = true },
                        modifier = Modifier.size(48.dp).testTag("hud_shoulder_swap_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Filled.SwapHoriz,
                                contentDescription = stringResource(R.string.cd_shoulder_swap_button),
                                tint = HudCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (hud.isRightShoulder) "OMB D" else "OMB E",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                Surface(
                    color = TacticalSteel.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, ArmorBorder),
                    shape = CircleShape
                ) {
                    IconButton(
                        onClick = { isPaused = true },
                        modifier = Modifier.size(48.dp).testTag("hud_pause_button")
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.cd_pause_button), tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            // Active Reload Bar (center-bottom above dialogue)
            if (hud.isReloading) {
                ActiveReloadBar(
                    progress = hud.reloadProgress,
                    windowStart = hud.activeReloadWindowStart,
                    windowEnd = hud.activeReloadWindowEnd,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = 56.dp)
                )
            }

            // Radio Narrative Dialogue Subtitle Box with HD Tactical Portrait
            val dialogue = hud.activeDialogue
            if (dialogue != null) {
                Surface(
                    color = AbyssalGraphite.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.78f)),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .fillMaxWidth(0.52f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CharacterPortraitAvatar(
                            speaker = dialogue.speaker,
                            size = 52.dp,
                            accent = HudCyan
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${dialogue.speaker} // ${dialogue.role}", style = MaterialTheme.typography.labelSmall, color = HudCyan)
                            Spacer(Modifier.height(2.dp))
                            Text(dialogue.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
        }

        // 4B. 3D Intro Cutscene Letterbox Overlay
        if (hud.cutsceneActive && !isPaused && hud.missionEndState == MissionEndState.PLAYING) {
            CutsceneLetterboxOverlay(
                hud = hud,
                onSkip = { engine.skipCutscene() }
            )
        }

        // 5. Customizable Touchscreen Controls Layer
        if (!isPaused && !hud.cutsceneActive && !hud.hordeIntermissionActive && hud.missionEndState == MissionEndState.PLAYING) {
            TouchControlsLayer(
                engine = engine,
                hud = hud,
                settings = settings
            )
        }

        // 5B. Horde Intermission Fortification Shop Overlay
        if (hud.hordeIntermissionActive && !isPaused && !hud.cutsceneActive && hud.missionEndState == MissionEndState.PLAYING) {
            HordeIntermissionShopOverlay(
                hud = hud,
                onBuyItem = { itemType -> engine.purchaseHordeItem(itemType) },
                onSkipIntermission = { engine.skipHordeIntermission() }
            )
        }

        // 6. Pause Menu Overlay
        if (isPaused && hud.missionEndState == MissionEndState.PLAYING) {
            PauseOverlay(
                hud = hud,
                settings = settings,
                onResume = { isPaused = false },
                onUpdateGraphics = { q ->
                    onUpdateSettings { it.copy(graphicsQuality = q, targetFps = if (q == GraphicsQuality.LOW) 30 else 60) }
                },
                onRestartCheckpoint = {
                    engine.respawnAtCheckpoint()
                    isPaused = false
                },
                onRestartMission = {
                    engine.restartMissionFull()
                    isPaused = false
                },
                onExitHq = onExitToMenu
            )
        }

        // 7. Victory / Defeat / Horde Summary Overlay
        if (hud.missionEndState != MissionEndState.PLAYING) {
            MissionEndOverlay(
                hud = hud,
                newlyUnlockedAchievements = newlyUnlockedAchievements,
                onRespawnCheckpoint = { engine.respawnAtCheckpoint() },
                onRestartMission = { engine.restartMissionFull() },
                onNextMission = {
                    val next = (chapterNumber + 1).coerceAtMost(7)
                    onLaunchNextChapter(next)
                },
                onExitHq = onExitToMenu
            )
        }
    }
}

@Composable
private fun TouchControlsLayer(
    engine: GameEngine,
    hud: HudSnapshot,
    settings: GameSettings
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val scale = settings.hudScale

        fun posOf(id: HudControlId): HudButtonPos =
            settings.hudPositions[id] ?: HudButtonPos(id.defaultX, id.defaultY)

        // Left Virtual Thumbstick
        val joyPos = posOf(HudControlId.JOYSTICK)
        val joySizeDp = 108.dp * scale
        val joySizePx = with(density) { joySizeDp.toPx() }
        VirtualJoystick(
            sizeDp = joySizeDp,
            modifier = Modifier.offset {
                IntOffset(
                    x = (joyPos.xFrac * widthPx - joySizePx / 2f).roundToInt(),
                    y = (joyPos.yFrac * heightPx - joySizePx / 2f).roundToInt()
                )
            },
            onMove = { mx, my ->
                engine.input.moveX = mx
                engine.input.moveY = my
            }
        )

        // Hold-to-Fire Primary Button with Simultaneous Drag-to-Aim
        val firePos = posOf(HudControlId.FIRE)
        val fireSize = 76.dp * scale
        HudHoldButton(
            label = "FOGO",
            icon = Icons.Filled.Whatshot,
            accent = MilitaryAmber,
            active = engine.input.firing,
            sizeDp = fireSize,
            pos = firePos,
            widthPx = widthPx,
            heightPx = heightPx,
            cd = stringResource(R.string.cd_fire_button),
            testTag = "hud_fire_button",
            onPressChange = { pressed -> engine.input.firing = pressed },
            onDragDelta = { dx, dy ->
                engine.input.addLookDelta(dx * 0.20f, -dy * 0.14f)
            }
        )

        // ADS Aim Toggle/Hold Button
        val aimPos = posOf(HudControlId.AIM)
        HudTapButton(
            label = if (hud.isAiming) "ADS ON" else "MIRA",
            icon = Icons.Filled.GpsFixed,
            accent = if (hud.isAiming) HudCyan else MaterialTheme.colorScheme.onSurface,
            sizeDp = 58.dp * scale,
            pos = aimPos,
            widthPx = widthPx,
            heightPx = heightPx,
            cd = stringResource(R.string.cd_aim_button),
            testTag = "hud_aim_button",
            onTap = { engine.input.aiming = !engine.input.aiming }
        )

        // Cover / Vault / Switch Cover / Combat Roll Button
        val coverLabel = when {
            hud.canVaultCover -> "SALTAR"
            hud.canSwitchCover -> "TROCAR"
            hud.isInCover -> "SAIR"
            hud.canSnapCover -> "COBERT."
            else -> "ROLAR"
        }
        HudTapButton(
            label = coverLabel,
            icon = Icons.Filled.Shield,
            accent = if (hud.canVaultCover) ShieldEmerald else if (hud.isInCover || hud.canSnapCover) HudCyan else MilitaryAmber,
            sizeDp = 62.dp * scale,
            pos = posOf(HudControlId.COVER),
            widthPx = widthPx,
            heightPx = heightPx,
            cd = stringResource(R.string.cd_cover_button),
            testTag = "hud_cover_button",
            onTap = {
                if (hud.canVaultCover) {
                    engine.tryVaultCover()
                } else {
                    engine.input.coverPressed = true
                }
            }
        )

        // Melee / Lethal Execution Button
        HudTapButton(
            label = if (hud.canExecuteEnemy) "EXEC!" else "LÂMINA",
            icon = Icons.Filled.Bolt,
            accent = if (hud.canExecuteEnemy) MilitaryAmber else CrimsonImpact,
            sizeDp = (if (hud.canExecuteEnemy) 60.dp else 52.dp) * scale,
            pos = posOf(HudControlId.MELEE),
            widthPx = widthPx,
            heightPx = heightPx,
            cd = stringResource(R.string.cd_melee_button),
            testTag = "hud_melee_button",
            onTap = { engine.input.meleePressed = true }
        )

        // Reload / Active Reload Button
        HudTapButton(
            label = if (hud.isReloading) "ATIVA!" else "RECAR.",
            icon = Icons.Filled.Refresh,
            accent = if (hud.isReloading) MilitaryAmber else MaterialTheme.colorScheme.onSurface,
            sizeDp = 54.dp * scale,
            pos = posOf(HudControlId.RELOAD),
            widthPx = widthPx,
            heightPx = heightPx,
            cd = stringResource(R.string.cd_reload_button),
            testTag = "hud_reload_button",
            onTap = { engine.input.reloadPressed = true }
        )

        // Sprint Toggle Button
        HudTapButton(
            label = if (hud.isSprinting) "SPRINT" else "CORRER",
            icon = Icons.Filled.DirectionsRun,
            accent = if (hud.isSprinting) ShieldEmerald else MaterialTheme.colorScheme.onSurface,
            sizeDp = 52.dp * scale,
            pos = posOf(HudControlId.SPRINT),
            widthPx = widthPx,
            heightPx = heightPx,
            cd = stringResource(R.string.cd_sprint_button),
            testTag = "hud_sprint_button",
            onTap = { engine.input.sprinting = !engine.input.sprinting }
        )

        // Crouch / Tactical Power Slide Button (when Sprinting -> DESLIZ.)
        val crouchLabel = when {
            hud.isSliding -> "DESLIZ."
            hud.isSprinting && !hud.isInCover -> "DESLIZ."
            hud.isCrouching -> "LEVANT."
            else -> "AGACH."
        }
        HudTapButton(
            label = crouchLabel,
            icon = null,
            accent = if (hud.isSliding || hud.isSprinting || hud.isCrouching) HudCyan else MaterialTheme.colorScheme.onSurface,
            sizeDp = 50.dp * scale,
            pos = posOf(HudControlId.CROUCH),
            widthPx = widthPx,
            heightPx = heightPx,
            cd = stringResource(R.string.cd_crouch_button),
            testTag = "hud_crouch_button",
            onTap = { engine.input.crouchPressed = true }
        )

        // Switch Weapon Button
        HudTapButton(
            label = "ARMA",
            icon = Icons.Filled.SwapHoriz,
            accent = MilitaryAmber,
            sizeDp = 52.dp * scale,
            pos = posOf(HudControlId.SWITCH_WEAPON),
            widthPx = widthPx,
            heightPx = heightPx,
            cd = stringResource(R.string.cd_switch_weapon_button),
            testTag = "hud_switch_weapon_button",
            onTap = { engine.input.switchWeaponPressed = true }
        )

        // Hold-to-Aim 3D Arc Grenade Button
        HudHoldButton(
            label = if (hud.isHoldingGrenade) "SOLTAR" else "GR ${hud.grenades}",
            icon = null,
            accent = if (hud.isHoldingGrenade) MilitaryAmber else if (hud.grenades > 0) ShieldEmerald else ArmorBorder,
            active = hud.isHoldingGrenade,
            sizeDp = 52.dp * scale,
            pos = posOf(HudControlId.GRENADE),
            widthPx = widthPx,
            heightPx = heightPx,
            cd = stringResource(R.string.cd_grenade_button),
            testTag = "hud_grenade_button",
            onPressChange = { pressed ->
                if (pressed) {
                    if (hud.grenades > 0) engine.input.grenadeHolding = true
                } else {
                    if (engine.input.grenadeHolding) {
                        engine.input.grenadeHolding = false
                        engine.input.grenadePressed = true
                    }
                }
            }
        )

        // Contextual Interact Button (lights up when near Ammo, Medkit, Terminal or Extraction)
        if (hud.interactPrompt != null) {
            val iPos = posOf(HudControlId.INTERACT)
            val btnW = with(density) { 180.dp.toPx() }
            val btnH = with(density) { 48.dp.toPx() }
            Button(
                onClick = { engine.input.interactPressed = true },
                colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = AbyssalGraphite),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (iPos.xFrac * widthPx - btnW / 2f).roundToInt(),
                            y = (iPos.yFrac * heightPx - btnH / 2f).roundToInt()
                        )
                    }
                    .height(48.dp)
                    .testTag("hud_interact_button")
            ) {
                Icon(Icons.Filled.TouchApp, contentDescription = stringResource(R.string.cd_interact_button), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(hud.interactPrompt!!.uppercase(), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    sizeDp: Dp,
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (sizeDp / 2f).toPx() }
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .size(sizeDp)
            .background(TacticalSteel.copy(alpha = 0.42f), CircleShape)
            .border(2.dp, HudCyan.copy(alpha = 0.65f), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val center = Offset(radiusPx, radiusPx)
                    fun updateStick(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
                        val clamped = dist.coerceAtMost(radiusPx * 0.78f)
                        knobX = (dx / dist) * clamped
                        knobY = (dy / dist) * clamped
                        onMove((knobX / (radiusPx * 0.78f)).coerceIn(-1f, 1f), (-knobY / (radiusPx * 0.78f)).coerceIn(-1f, 1f))
                    }
                    updateStick(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null && change.pressed) {
                            change.consume()
                            updateStick(change.position)
                        } else {
                            break
                        }
                    } while (true)
                    knobX = 0f
                    knobY = 0f
                    onMove(0f, 0f)
                }
            }
            .testTag("hud_virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(sizeDp * 0.42f)
                .background(HudCyan.copy(alpha = 0.78f), CircleShape)
                .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
        )
    }
}

@Composable
private fun HudHoldButton(
    label: String,
    icon: ImageVector?,
    accent: Color,
    active: Boolean,
    sizeDp: Dp,
    pos: HudButtonPos,
    widthPx: Float,
    heightPx: Float,
    cd: String,
    testTag: String,
    onPressChange: (Boolean) -> Unit,
    onDragDelta: ((Float, Float) -> Unit)? = null
) {
    val sizePx = with(LocalDensity.current) { sizeDp.toPx() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (pos.xFrac * widthPx - sizePx / 2f).roundToInt(),
                    y = (pos.yFrac * heightPx - sizePx / 2f).roundToInt()
                )
            }
            .size(sizeDp.coerceAtLeast(48.dp))
            .background(if (active) accent.copy(alpha = 0.82f) else TacticalSteel.copy(alpha = 0.64f), CircleShape)
            .border(2.dp, accent, CircleShape)
            .semantics { contentDescription = cd }
            .pointerInput(onDragDelta) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    onPressChange(true)
                    var lastPos = down.position
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null && change.pressed) {
                            val delta = change.position - lastPos
                            lastPos = change.position
                            if (onDragDelta != null && (delta.x != 0f || delta.y != 0f)) {
                                onDragDelta(delta.x, delta.y)
                            }
                            change.consume()
                        } else {
                            break
                        }
                    } while (true)
                    onPressChange(false)
                }
            }
            .testTag(testTag)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (active) AbyssalGraphite else accent, modifier = Modifier.size(22.dp))
            }
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) AbyssalGraphite else Color.White)
        }
    }
}

@Composable
private fun HudTapButton(
    label: String,
    icon: ImageVector?,
    accent: Color,
    sizeDp: Dp,
    pos: HudButtonPos,
    widthPx: Float,
    heightPx: Float,
    cd: String,
    testTag: String,
    onTap: () -> Unit
) {
    val sizePx = with(LocalDensity.current) { sizeDp.toPx() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (pos.xFrac * widthPx - sizePx / 2f).roundToInt(),
                    y = (pos.yFrac * heightPx - sizePx / 2f).roundToInt()
                )
            }
            .size(sizeDp.coerceAtLeast(48.dp))
            .background(TacticalSteel.copy(alpha = 0.64f), CircleShape)
            .border(1.5.dp, accent.copy(alpha = 0.88f), CircleShape)
            .semantics { contentDescription = cd }
            .pointerInput(onTap) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    onTap()
                    waitForUpOrCancellation()
                }
            }
            .testTag(testTag)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
    }
}

@Composable
private fun TacticalReticleAndDamageOverlay(hud: HudSnapshot) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(220.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val gap = (10f * hud.crosshairSpread).coerceIn(6f, 34f)
            val tickLen = 11f
            val reticleColor = when {
                hud.targetUnderCrosshair -> CrimsonImpact
                hud.activeReloadBuffActive -> MilitaryAmber
                else -> Color.White.copy(alpha = 0.90f)
            }

            // 4 tactical crosshair ticks + center dot
            drawLine(reticleColor, Offset(cx - gap - tickLen, cy), Offset(cx - gap, cy), strokeWidth = 2.4f, cap = StrokeCap.Round)
            drawLine(reticleColor, Offset(cx + gap, cy), Offset(cx + gap + tickLen, cy), strokeWidth = 2.4f, cap = StrokeCap.Round)
            drawLine(reticleColor, Offset(cx, cy - gap - tickLen), Offset(cx, cy - gap), strokeWidth = 2.4f, cap = StrokeCap.Round)
            drawLine(reticleColor, Offset(cx, cy + gap), Offset(cx, cy + gap + tickLen), strokeWidth = 2.4f, cap = StrokeCap.Round)
            drawCircle(reticleColor, radius = 2.2f, center = Offset(cx, cy))

            // Hitmarker X flash
            if (hud.hitMarkerTimer > 0f) {
                val hmColor = if (hud.hitMarkerCritical) MilitaryAmber else Color.White
                val d1 = 6f
                val d2 = 15f
                drawLine(hmColor, Offset(cx - d2, cy - d2), Offset(cx - d1, cy - d1), strokeWidth = 3f)
                drawLine(hmColor, Offset(cx + d1, cy - d1), Offset(cx + d2, cy - d2), strokeWidth = 3f)
                drawLine(hmColor, Offset(cx - d2, cy + d2), Offset(cx - d1, cy + d1), strokeWidth = 3f)
                drawLine(hmColor, Offset(cx + d1, cy + d1), Offset(cx + d2, cy + d2), strokeWidth = 3f)
            }

            // Directional damage indicator arcs
            for (arc in hud.damageArcs) {
                val alpha = (arc.timer / 0.85f).coerceIn(0f, 1f)
                drawArc(
                    color = CrimsonImpact.copy(alpha = alpha * 0.9f),
                    startAngle = arc.relativeAngleDeg - 110f,
                    sweepAngle = 40f,
                    useCenter = false,
                    topLeft = Offset(cx - 84f, cy - 84f),
                    size = Size(168f, 168f),
                    style = Stroke(width = 7f, cap = StrokeCap.Round)
                )
            }
        }

        if (hud.hitMarkerTimer > 0f && hud.lastHitFeedbackText.isNotEmpty()) {
            Text(
                text = hud.lastHitFeedbackText,
                style = MaterialTheme.typography.labelMedium,
                color = if (hud.hitMarkerCritical) MilitaryAmber else Color.White,
                modifier = Modifier.offset(y = (-28).dp)
            )
        }
    }
}

@Composable
private fun TacticalMiniRadar(blips: List<com.example.engine.RadarBlip>) {
    Canvas(
        modifier = Modifier
            .size(78.dp)
            .background(AbyssalGraphite.copy(alpha = 0.72f), CircleShape)
            .border(1.5.dp, HudCyan.copy(alpha = 0.75f), CircleShape)
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension / 2f - 4f
        drawCircle(ArmorBorder.copy(alpha = 0.6f), radius = r * 0.55f, center = Offset(cx, cy), style = Stroke(1f))
        drawLine(ArmorBorder.copy(alpha = 0.5f), Offset(cx, 4f), Offset(cx, size.height - 4f), strokeWidth = 1f)
        drawLine(ArmorBorder.copy(alpha = 0.5f), Offset(4f, cy), Offset(size.width - 4f, cy), strokeWidth = 1f)
        // Player center chevron
        drawCircle(HudCyan, radius = 3.5f, center = Offset(cx, cy))
        for (b in blips) {
            val bx = cx + b.relX * r
            val by = cy + b.relZ * r
            val color = when {
                b.isAlly -> ShieldEmerald
                b.isObjective -> MilitaryAmber
                b.isBoss -> Color.Magenta
                else -> CrimsonImpact
            }
            drawCircle(color, radius = if (b.isBoss) 5.5f else if (b.isAlly) 4.4f else 3.8f, center = Offset(bx, by))
        }
    }
}

@Composable
private fun ActiveReloadBar(
    progress: Float,
    windowStart: Float,
    windowEnd: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AbyssalGraphite.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, MilitaryAmber),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp).width(168.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("TOQUE RECARGA NA ZONA ÂMBAR", style = MaterialTheme.typography.labelSmall, color = MilitaryAmber)
            Spacer(Modifier.height(3.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
                drawRect(ArmorBorder, size = size)
                drawRect(
                    color = MilitaryAmber,
                    topLeft = Offset(size.width * windowStart, 0f),
                    size = Size(size.width * (windowEnd - windowStart), size.height)
                )
                val markerX = (size.width * progress).coerceIn(0f, size.width)
                drawLine(Color.White, Offset(markerX, -2f), Offset(markerX, size.height + 2f), strokeWidth = 4f)
            }
        }
    }
}

@Composable
private fun PauseOverlay(
    hud: HudSnapshot,
    settings: GameSettings,
    onResume: () -> Unit,
    onUpdateGraphics: (GraphicsQuality) -> Unit,
    onRestartCheckpoint: () -> Unit,
    onRestartMission: () -> Unit,
    onExitHq: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(AbyssalGraphite.copy(alpha = 0.84f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TacticalSteel,
            border = BorderStroke(1.5.dp, MilitaryAmber),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(0.56f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.hud_paused), style = MaterialTheme.typography.headlineMedium, color = MilitaryAmber)
                Text("${hud.chapterTitle} • Abates: ${hud.kills} • Pontos: ${hud.score}", style = MaterialTheme.typography.labelMedium, color = HudCyan)

                // Quick Live Graphics Preset Switcher
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GraphicsQuality.entries.forEach { q ->
                        FilterChip(
                            selected = settings.graphicsQuality == q,
                            onClick = { onUpdateGraphics(q) },
                            label = { Text(q.labelPt.uppercase(), style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = HudCyan, selectedLabelColor = AbyssalGraphite)
                        )
                    }
                }

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = MilitaryAmber, contentColor = AbyssalGraphite),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_resume_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.hud_resume).uppercase(), style = MaterialTheme.typography.labelLarge)
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRestartCheckpoint, modifier = Modifier.weight(1f).height(46.dp)) {
                        Text(stringResource(R.string.hud_restart_checkpoint).uppercase(), style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onRestartMission, modifier = Modifier.weight(1f).height(46.dp)) {
                        Text(stringResource(R.string.hud_restart_mission).uppercase(), style = MaterialTheme.typography.labelSmall)
                    }
                }

                OutlinedButton(
                    onClick = onExitHq,
                    border = BorderStroke(1.dp, CrimsonImpact),
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("pause_exit_hq_button")
                ) {
                    Text(stringResource(R.string.hud_exit_hq).uppercase(), style = MaterialTheme.typography.labelMedium, color = CrimsonImpact)
                }
            }
        }
    }
}

@Composable
private fun MissionEndOverlay(
    hud: HudSnapshot,
    newlyUnlockedAchievements: List<String>,
    onRespawnCheckpoint: () -> Unit,
    onRestartMission: () -> Unit,
    onNextMission: () -> Unit,
    onExitHq: () -> Unit
) {
    val isHorde = hud.gameMode == GameMode.HORDE
    val isVictory = hud.missionEndState == MissionEndState.VICTORY
    val accent = if (isHorde) MilitaryAmber else if (isVictory) ShieldEmerald else CrimsonImpact

    Box(
        modifier = Modifier.fillMaxSize().background(AbyssalGraphite.copy(alpha = 0.88f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TacticalSteel,
            border = BorderStroke(2.dp, accent),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(0.70f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = when {
                        isHorde -> "HORDA ENCERRADA — ONDA ${hud.hordeWave}"
                        isVictory -> stringResource(R.string.mission_victory_title)
                        else -> stringResource(R.string.mission_defeat_title)
                    },
                    style = MaterialTheme.typography.displayMedium,
                    color = accent
                )
                Text(hud.chapterTitle, style = MaterialTheme.typography.titleMedium, color = MilitaryAmber)

                if (isHorde) {
                    Text(
                        text = "RECORDE SINCRONIZADO COM O RANKING GLOBAL NA NUVEM",
                        style = MaterialTheme.typography.labelSmall,
                        color = ShieldEmerald
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    if (isHorde) {
                        EndStatBox("ONDA", "${hud.hordeWave}")
                        EndStatBox("PONTOS", "${hud.score}")
                    }
                    EndStatBox("ABATES", "${hud.kills}")
                    EndStatBox("EXECUÇÕES", "${hud.meleeExecutions}")
                    EndStatBox("CABEÇA", "${hud.headshots}")
                    EndStatBox("RECOMPENSA", "+${hud.xpEarned} XP / +${hud.creditsEarned} CR")
                }

                if (newlyUnlockedAchievements.isNotEmpty()) {
                    Surface(
                        color = ElevatedPanel,
                        border = BorderStroke(1.dp, MilitaryAmber),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MilitaryAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            val names = newlyUnlockedAchievements.mapNotNull { id ->
                                GameCatalog.achievements.firstOrNull { it.id == id }?.title
                            }.joinToString(", ")
                            Text("CONQUISTAS: $names", style = MaterialTheme.typography.labelMedium, color = MilitaryAmber)
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isHorde) {
                        Button(
                            onClick = onRestartMission,
                            colors = ButtonDefaults.buttonColors(containerColor = MilitaryAmber, contentColor = AbyssalGraphite),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("restart_horde_button")
                        ) {
                            Text("NOVA HORDA", style = MaterialTheme.typography.labelLarge)
                        }
                    } else if (isVictory && hud.chapterNumber < 7) {
                        Button(
                            onClick = onNextMission,
                            colors = ButtonDefaults.buttonColors(containerColor = MilitaryAmber, contentColor = AbyssalGraphite),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("next_mission_button")
                        ) {
                            Text("PRÓXIMA MISSÃO", style = MaterialTheme.typography.labelLarge)
                        }
                    } else if (!isVictory) {
                        Button(
                            onClick = onRespawnCheckpoint,
                            colors = ButtonDefaults.buttonColors(containerColor = MilitaryAmber, contentColor = AbyssalGraphite),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("respawn_checkpoint_button")
                        ) {
                            Text("CHECKPOINT", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onRestartMission,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("REINICIAR", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    OutlinedButton(
                        onClick = onExitHq,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("end_exit_hq_button")
                    ) {
                        Text("VOLTAR AO QG", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun EndStatBox(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = HudCyan)
    }
}
