package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "last_frontier_settings")

enum class GraphicsQuality(
    val labelPt: String,
    val descriptionPt: String,
    val drawDistance: Float,
    val maxParticles: Int,
    val enableShadows: Boolean,
    val enableSecondaryLight: Boolean,
    val weatherParticleCount: Int
) {
    LOW("Baixa", "Celulares de entrada • 30 FPS estáveis • Clima leve", 58f, 36, false, false, 36),
    MEDIUM("Média", "Intermediários • Sombras + Lanterna + Clima 3D", 86f, 84, true, true, 105),
    HIGH("Alta", "Avançados • Distância máxima • Iluminação Fresnel + Clima denso", 124f, 160, true, true, 210);

    companion object {
        fun fromRaw(raw: String?): GraphicsQuality =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class HudControlId(
    val labelPt: String,
    val defaultX: Float,
    val defaultY: Float
) {
    JOYSTICK("Joystick", 0.13f, 0.74f),
    CROUCH("Agachar", 0.25f, 0.85f),
    FIRE("Disparo", 0.87f, 0.70f),
    AIM("Mira ADS", 0.76f, 0.56f),
    COVER("Cobertura", 0.76f, 0.81f),
    RELOAD("Recarga", 0.90f, 0.44f),
    SPRINT("Correr", 0.14f, 0.44f),
    SWITCH_WEAPON("Trocar Arma", 0.65f, 0.84f),
    GRENADE("Granada", 0.65f, 0.66f),
    MELEE("Lâmina", 0.65f, 0.48f),
    INTERACT("Interagir", 0.50f, 0.72f)
}

data class HudButtonPos(val xFrac: Float, val yFrac: Float)

data class GameSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val targetFps: Int = 60,
    val showFps: Boolean = true,
    val aimSensitivity: Float = 1.0f,
    val vibrationEnabled: Boolean = true,
    val masterVolume: Float = 0.85f,
    val sfxVolume: Float = 0.90f,
    val musicVolume: Float = 0.60f,
    val hudScale: Float = 1.0f,
    val hudPositions: Map<HudControlId, HudButtonPos> = HudControlId.entries.associateWith {
        HudButtonPos(it.defaultX, it.defaultY)
    }
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val GRAPHICS = stringPreferencesKey("graphics_quality")
        val TARGET_FPS = intPreferencesKey("target_fps")
        val SHOW_FPS = booleanPreferencesKey("show_fps")
        val SENSITIVITY = floatPreferencesKey("aim_sensitivity")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
        val MASTER_VOL = floatPreferencesKey("master_volume")
        val SFX_VOL = floatPreferencesKey("sfx_volume")
        val MUSIC_VOL = floatPreferencesKey("music_volume")
        val HUD_SCALE = floatPreferencesKey("hud_scale")
        fun hudX(id: HudControlId) = floatPreferencesKey("hud_x_${id.name}")
        fun hudY(id: HudControlId) = floatPreferencesKey("hud_y_${id.name}")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            val positions = HudControlId.entries.associateWith { control ->
                HudButtonPos(
                    xFrac = (prefs[Keys.hudX(control)] ?: control.defaultX).coerceIn(0.06f, 0.94f),
                    yFrac = (prefs[Keys.hudY(control)] ?: control.defaultY).coerceIn(0.14f, 0.92f)
                )
            }
            GameSettings(
                graphicsQuality = GraphicsQuality.fromRaw(prefs[Keys.GRAPHICS]),
                targetFps = (prefs[Keys.TARGET_FPS] ?: 60).let { if (it <= 30) 30 else 60 },
                showFps = prefs[Keys.SHOW_FPS] ?: true,
                aimSensitivity = (prefs[Keys.SENSITIVITY] ?: 1.0f).coerceIn(0.35f, 2.5f),
                vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
                masterVolume = (prefs[Keys.MASTER_VOL] ?: 0.85f).coerceIn(0f, 1f),
                sfxVolume = (prefs[Keys.SFX_VOL] ?: 0.90f).coerceIn(0f, 1f),
                musicVolume = (prefs[Keys.MUSIC_VOL] ?: 0.60f).coerceIn(0f, 1f),
                hudScale = (prefs[Keys.HUD_SCALE] ?: 1.0f).coerceIn(0.75f, 1.35f),
                hudPositions = positions
            )
        }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = GameSettings(
                graphicsQuality = GraphicsQuality.fromRaw(prefs[Keys.GRAPHICS]),
                targetFps = prefs[Keys.TARGET_FPS] ?: 60,
                showFps = prefs[Keys.SHOW_FPS] ?: true,
                aimSensitivity = prefs[Keys.SENSITIVITY] ?: 1.0f,
                vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
                masterVolume = prefs[Keys.MASTER_VOL] ?: 0.85f,
                sfxVolume = prefs[Keys.SFX_VOL] ?: 0.90f,
                musicVolume = prefs[Keys.MUSIC_VOL] ?: 0.60f,
                hudScale = prefs[Keys.HUD_SCALE] ?: 1.0f,
                hudPositions = HudControlId.entries.associateWith { c ->
                    HudButtonPos(prefs[Keys.hudX(c)] ?: c.defaultX, prefs[Keys.hudY(c)] ?: c.defaultY)
                }
            )
            val updated = transform(current)
            prefs[Keys.GRAPHICS] = updated.graphicsQuality.name
            prefs[Keys.TARGET_FPS] = updated.targetFps
            prefs[Keys.SHOW_FPS] = updated.showFps
            prefs[Keys.SENSITIVITY] = updated.aimSensitivity
            prefs[Keys.VIBRATION] = updated.vibrationEnabled
            prefs[Keys.MASTER_VOL] = updated.masterVolume
            prefs[Keys.SFX_VOL] = updated.sfxVolume
            prefs[Keys.MUSIC_VOL] = updated.musicVolume
            prefs[Keys.HUD_SCALE] = updated.hudScale
            updated.hudPositions.forEach { (id, pos) ->
                prefs[Keys.hudX(id)] = pos.xFrac.coerceIn(0.06f, 0.94f)
                prefs[Keys.hudY(id)] = pos.yFrac.coerceIn(0.14f, 0.92f)
            }
        }
    }

    suspend fun resetHudLayout() {
        updateSettings {
            it.copy(
                hudScale = 1.0f,
                hudPositions = HudControlId.entries.associateWith { c -> HudButtonPos(c.defaultX, c.defaultY) }
            )
        }
    }
}
