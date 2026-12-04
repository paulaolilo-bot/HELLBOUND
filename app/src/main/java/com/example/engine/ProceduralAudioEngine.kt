package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.GameSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural PCM Audio & Haptic Engine.
 * Synthesizes distinct weapon signatures, reloads, hits, explosions, roars, and dark sci-fi ambient music in real time.
 */
class ProceduralAudioEngine(private val context: Context) {

    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var musicJob: Job? = null
    private var ambientTrack: AudioTrack? = null

    @Volatile var settings: GameSettings = GameSettings()

    private val cueBuffers: Map<AudioCue, ShortArray> by lazy {
        mapOf(
            AudioCue.PISTOL_SHOT to synthGunshot(0.11f, 340f, 110f, 0.85f),
            AudioCue.RIFLE_SHOT to synthGunshot(0.13f, 260f, 75f, 0.92f),
            AudioCue.SHOTGUN_SHOT to synthGunshot(0.24f, 170f, 45f, 1.0f),
            AudioCue.SNIPER_SHOT to synthGunshot(0.28f, 420f, 65f, 1.0f),
            AudioCue.HEAVY_SHOT to synthGunshot(0.12f, 210f, 60f, 0.88f),
            AudioCue.LAUNCHER_SHOT to synthThump(0.22f, 140f, 42f),
            AudioCue.PLASMA_SHOT to synthPlasma(0.18f, 920f, 240f),
            AudioCue.RELOAD_START to synthClick(0.08f, 740f),
            AudioCue.ACTIVE_RELOAD_SUCCESS to synthChime(0.20f, 880f, 1320f),
            AudioCue.HIT_MARKER to synthClick(0.045f, 1650f),
            AudioCue.HEADSHOT_CRIT to synthChime(0.16f, 1280f, 1920f),
            AudioCue.EXPLOSION to synthExplosion(0.55f),
            AudioCue.COVER_SNAP to synthThump(0.09f, 180f, 70f),
            AudioCue.PLAYER_DAMAGED to synthThump(0.16f, 120f, 40f),
            AudioCue.ENEMY_ROAR to synthRoar(0.45f),
            AudioCue.OBJECTIVE_COMPLETE to synthChime(0.32f, 523f, 784f),
            AudioCue.FOOTSTEP to synthThump(0.045f, 95f, 48f),
            AudioCue.MELEE_SLASH to synthPlasma(0.14f, 680f, 180f),
            AudioCue.EXECUTION_IMPACT to synthExplosion(0.32f),
            AudioCue.VAULT_LEAP to synthThump(0.12f, 220f, 90f),
            AudioCue.REVIVE_COMPLETE to synthChime(0.36f, 660f, 1046f),
            AudioCue.TURRET_SHOT to synthGunshot(0.09f, 410f, 140f, 0.72f)
        )
    }

    fun playCue(cue: AudioCue) {
        triggerHapticsForCue(cue)
        val vol = (settings.masterVolume * settings.sfxVolume).coerceIn(0f, 1f)
        if (vol <= 0.01f) return

        val pcm = cueBuffers[cue] ?: return
        scope.launch {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                val scaled = ShortArray(pcm.size) { i -> (pcm[i] * vol).toInt().coerceIn(-32767, 32767).toShort() }
                track.write(scaled, 0, scaled.size)
                track.play()
                val durationMs = ((pcm.size.toFloat() / sampleRate) * 1000f).toLong() + 35L
                kotlinx.coroutines.delay(durationMs)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // AudioTrack gracefully ignored in headless/test runtimes
            }
        }
    }

    fun startAmbientMusic() {
        if (musicJob?.isActive == true) return
        musicJob = scope.launch {
            try {
                val chunkSamples = sampleRate / 2
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(chunkSamples * 2)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                ambientTrack = track
                track.play()

                val buf = ShortArray(chunkSamples)
                var sampleIndex = 0L
                while (isActive) {
                    val vol = (settings.masterVolume * settings.musicVolume * 0.24f).coerceIn(0f, 0.35f)
                    for (i in 0 until chunkSamples) {
                        val t = (sampleIndex++).toDouble() / sampleRate
                        // Dark military sci-fi minor drone + subtle tactical pulse
                        val bass = sin(2.0 * PI * 55.0 * t) * 0.55 + sin(2.0 * PI * 82.41 * t) * 0.28
                        val pad = sin(2.0 * PI * 130.81 * t + sin(t * 0.4)) * 0.17
                        val pulse = 0.7 + 0.3 * sin(2.0 * PI * 1.15 * t)
                        buf[i] = ((bass + pad) * pulse * vol * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                    }
                    track.write(buf, 0, buf.size)
                }
            } catch (_: Exception) {
                // Ignore if audio device unavailable
            }
        }
    }

    fun stopAmbientMusic() {
        musicJob?.cancel()
        musicJob = null
        try {
            ambientTrack?.stop()
            ambientTrack?.release()
        } catch (_: Exception) {
        }
        ambientTrack = null
    }

    fun release() {
        stopAmbientMusic()
        scope.cancel()
    }

    private fun triggerHapticsForCue(cue: AudioCue) {
        if (!settings.vibrationEnabled) return
        val (durationMs, amp) = when (cue) {
            AudioCue.PISTOL_SHOT, AudioCue.RIFLE_SHOT, AudioCue.HEAVY_SHOT -> 16L to 75
            AudioCue.SHOTGUN_SHOT, AudioCue.SNIPER_SHOT, AudioCue.LAUNCHER_SHOT, AudioCue.PLASMA_SHOT -> 34L to 140
            AudioCue.EXPLOSION, AudioCue.EXECUTION_IMPACT -> 110L to 220
            AudioCue.PLAYER_DAMAGED -> 65L to 170
            AudioCue.HEADSHOT_CRIT, AudioCue.COVER_SNAP, AudioCue.MELEE_SLASH, AudioCue.VAULT_LEAP -> 26L to 115
            AudioCue.REVIVE_COMPLETE -> 50L to 140
            else -> return
        }
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amp))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun synthGunshot(duration: Float, fStart: Float, fEnd: Float, gain: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        return ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 22f).toDouble()).toFloat()
            val freq = fStart + (fEnd - fStart) * (t / duration)
            val body = sin(2.0 * PI * freq * t).toFloat() * 0.55f
            val crack = (Random.nextFloat() * 2f - 1f) * 0.75f
            ((body + crack) * env * gain * 28000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthPlasma(duration: Float, fStart: Float, fEnd: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        return ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 10f).toDouble()).toFloat()
            val freq = fStart + (fEnd - fStart) * (t / duration)
            val wave = sin(2.0 * PI * freq * t + 3.0 * sin(2.0 * PI * 45.0 * t)).toFloat()
            (wave * env * 24000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthExplosion(duration: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        var lp = 0f
        return ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 5.2f).toDouble()).toFloat()
            val white = Random.nextFloat() * 2f - 1f
            lp = lp * 0.84f + white * 0.16f
            val sub = sin(2.0 * PI * (68f - t * 40f).coerceAtLeast(24f) * t).toFloat() * 0.6f
            ((lp * 1.4f + sub) * env * 30000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthThump(duration: Float, fStart: Float, fEnd: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        return ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 16f).toDouble()).toFloat()
            val f = fStart + (fEnd - fStart) * (t / duration)
            (sin(2.0 * PI * f * t).toFloat() * env * 22000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthClick(duration: Float, freq: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        return ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 40f).toDouble()).toFloat()
            (sin(2.0 * PI * freq * t).toFloat() * env * 18000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthChime(duration: Float, f1: Float, f2: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        return ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 9f).toDouble()).toFloat()
            val f = if (t < duration * 0.45f) f1 else f2
            (sin(2.0 * PI * f * t).toFloat() * env * 20000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthRoar(duration: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        return ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = sin(PI * (t / duration)).toFloat()
            val growl = sin(2.0 * PI * (115f - t * 65f) * t + 4.0 * sin(2.0 * PI * 28.0 * t)).toFloat()
            val grit = (Random.nextFloat() * 2f - 1f) * 0.35f
            ((growl * 0.7f + grit) * env * 25000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }
}
