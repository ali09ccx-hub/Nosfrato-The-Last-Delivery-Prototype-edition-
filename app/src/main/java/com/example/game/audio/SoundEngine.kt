package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
    KNOCK_DOOR,
    DOOR_CREAK,
    DOOR_SLAM,
    DRAWER_OPEN,
    CHEST_OPEN,
    GRAMOPHONE_PLAY,
    TRAIN_ESCAPE,
    SHOVE_RESIST,
    HEARTBEAT,
    STEP_PLAYER,
    STEP_NOSFERATU,
    PICKUP,
    LOCK_RATTLE,
    SPARK_FUSE,
    WIRE_CUT,
    LEVER_CLUNK,
    SKELETON_RATTLE,
    BAT_SCREECH,
    CHASE_STING,
    JUMPSCARE,
    WIND_GUST,
    PEBBLE_TOSS,
    ESCAPE_CHIME
}

class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val clips = mutableMapOf<SoundEffect, ShortArray>()
    private val lastPlayedMs = mutableMapOf<SoundEffect, Long>()

    @Volatile
    var isMuted: Boolean = false

    init {
        scope.launch {
            SoundEffect.entries.forEach { effect ->
                clips[effect] = synthesize(effect)
            }
        }
    }

    fun play(effect: SoundEffect, volume: Float = 0.85f, minIntervalMs: Long = 90L) {
        if (isMuted) return
        val vol = volume.coerceIn(0.02f, 1.0f)
        val now = System.currentTimeMillis()
        val prev = lastPlayedMs[effect] ?: 0L
        if (now - prev < minIntervalMs) return
        lastPlayedMs[effect] = now

        val pcm = clips[effect] ?: return
        scope.launch {
            playPcmStatic(pcm, vol)
        }
    }

    private fun playPcmStatic(pcm: ShortArray, volume: Float) {
        var track: AudioTrack? = null
        try {
            val byteSize = pcm.size * 2
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.setVolume(volume)
            track.play()
            val durationMs = (pcm.size * 1000L / sampleRate) + 40L
            Thread.sleep(durationMs)
        } catch (_: Throwable) {
            // Safe fallback on headless test/device audio constraints
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun synthesize(effect: SoundEffect): ShortArray {
        val rng = Random(effect.ordinal * 313 + 7)
        val durationSec = when (effect) {
            SoundEffect.STEP_PLAYER -> 0.13f
            SoundEffect.STEP_NOSFERATU -> 0.24f
            SoundEffect.KNOCK_DOOR -> 0.42f
            SoundEffect.DOOR_CREAK -> 0.88f
            SoundEffect.DOOR_SLAM -> 0.52f
            SoundEffect.DRAWER_OPEN -> 0.46f
            SoundEffect.CHEST_OPEN -> 0.70f
            SoundEffect.GRAMOPHONE_PLAY -> 2.10f
            SoundEffect.TRAIN_ESCAPE -> 2.00f
            SoundEffect.SHOVE_RESIST -> 0.36f
            SoundEffect.HEARTBEAT -> 0.65f
            SoundEffect.PICKUP -> 0.28f
            SoundEffect.LOCK_RATTLE -> 0.26f
            SoundEffect.SPARK_FUSE -> 0.44f
            SoundEffect.WIRE_CUT -> 0.22f
            SoundEffect.LEVER_CLUNK -> 0.38f
            SoundEffect.SKELETON_RATTLE -> 0.48f
            SoundEffect.BAT_SCREECH -> 0.52f
            SoundEffect.CHASE_STING -> 1.25f
            SoundEffect.JUMPSCARE -> 0.95f
            SoundEffect.WIND_GUST -> 2.80f
            SoundEffect.PEBBLE_TOSS -> 0.22f
            SoundEffect.ESCAPE_CHIME -> 1.35f
        }
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        var lpState = 0f

        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = 1f - (t / durationSec)
            val noise = rng.nextFloat() * 2f - 1f
            lpState = lpState * 0.82f + noise * 0.18f

            val raw = when (effect) {
                SoundEffect.STEP_PLAYER -> {
                    val woodThud = sin(2f * PI.toFloat() * (92f - t * 240f) * t) * exp(-t * 28f)
                    val grit = lpState * 0.38f * exp(-t * 38f)
                    woodThud * 0.55f + grit
                }
                SoundEffect.STEP_NOSFERATU -> {
                    val heavy = sin(2f * PI.toFloat() * (56f - t * 65f) * t) * exp(-t * 14f)
                    val sub = sin(2f * PI.toFloat() * 34f * t) * exp(-t * 11f)
                    (heavy * 0.65f + sub * 0.35f + lpState * 0.25f * exp(-t * 20f))
                }
                SoundEffect.KNOCK_DOOR -> {
                    val hit1 = if (t < 0.14f) sin(2f * PI.toFloat() * 120f * t) * exp(-t * 26f) + lpState * 0.3f * exp(-t * 30f) else 0f
                    val hit2 = if (t > 0.18f) sin(2f * PI.toFloat() * 115f * (t - 0.18f)) * exp(-(t - 0.18f) * 26f) + lpState * 0.3f * exp(-(t - 0.18f) * 30f) else 0f
                    (hit1 + hit2) * 0.85f
                }
                SoundEffect.DOOR_CREAK -> {
                    val f = 175f + sin(t * 9f) * 38f + t * 55f
                    val woodRes = sin(2f * PI.toFloat() * f * t) * 0.35f + sin(2f * PI.toFloat() * (f * 2.02f) * t) * 0.22f
                    val friction = lpState * 0.18f * sin(PI.toFloat() * (t / durationSec))
                    (woodRes * sin(PI.toFloat() * (t / durationSec)) + friction) * 0.8f
                }
                SoundEffect.DOOR_SLAM -> {
                    val impact = sin(2f * PI.toFloat() * 48f * t) * exp(-t * 10f)
                    val reverb = lpState * 0.72f * exp(-t * 9f)
                    (impact * 0.75f + reverb)
                }
                SoundEffect.DRAWER_OPEN -> {
                    val slide = lpState * 0.55f * sin(PI.toFloat() * (t / durationSec))
                    val woodKnock = if (t > 0.32f) sin(2f * PI.toFloat() * 140f * (t - 0.32f)) * exp(-(t - 0.32f) * 32f) else 0f
                    slide + woodKnock * 0.5f
                }
                SoundEffect.CHEST_OPEN -> {
                    val latch = if (t < 0.12f) sin(2f * PI.toFloat() * 680f * t) * exp(-t * 35f) * 0.4f else 0f
                    val hinge = sin(2f * PI.toFloat() * (135f + t * 80f) * t) * 0.35f * sin(PI.toFloat() * (t / durationSec))
                    latch + hinge + lpState * 0.2f * env
                }
                SoundEffect.GRAMOPHONE_PLAY -> {
                    // Vintage haunting waltz chords with vinyl crackle
                    val melodyFreq = when {
                        t < 0.52f -> 220.0f
                        t < 1.05f -> 261.63f
                        t < 1.58f -> 246.94f
                        else -> 196.0f
                    }
                    val horn = (sin(2f * PI.toFloat() * melodyFreq * t) * 0.45f +
                        sin(2f * PI.toFloat() * melodyFreq * 1.5f * t) * 0.22f)
                    val crackle = if (rng.nextFloat() < 0.03f) noise * 0.45f else lpState * 0.15f
                    (horn + crackle) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.TRAIN_ESCAPE -> {
                    // Deep steam horn chord + rhythmic iron rail chug
                    val horn = sin(2f * PI.toFloat() * 110f * t) * 0.35f +
                        sin(2f * PI.toFloat() * 146.83f * t) * 0.30f +
                        sin(2f * PI.toFloat() * 185f * t) * 0.22f
                    val chugPulse = if (((t * 6f).toInt() % 2) == 0) 0.45f else 0.12f
                    val steam = lpState * chugPulse
                    (horn * (0.4f + 0.6f * env) + steam) * 0.85f
                }
                SoundEffect.SHOVE_RESIST -> {
                    val thud = sin(2f * PI.toFloat() * (98f - t * 140f) * t) * exp(-t * 16f)
                    val grunt = sin(2f * PI.toFloat() * 150f * t) * exp(-t * 14f) * 0.3f
                    (thud * 0.7f + grunt + lpState * 0.5f * exp(-t * 20f))
                }
                SoundEffect.HEARTBEAT -> {
                    val lub = if (t < 0.16f) sin(2f * PI.toFloat() * 44f * t) * exp(-t * 18f) else 0f
                    val dub = if (t in 0.22f..0.44f) sin(2f * PI.toFloat() * 38f * (t - 0.22f)) * exp(-(t - 0.22f) * 20f) else 0f
                    (lub * 0.9f + dub * 0.75f)
                }
                SoundEffect.PICKUP -> {
                    val f = if (t < 0.12f) 415f else 587f
                    (sin(2f * PI.toFloat() * f * t) * 0.45f + sin(2f * PI.toFloat() * f * 2f * t) * 0.18f) * exp(-t * 9f)
                }
                SoundEffect.LOCK_RATTLE -> {
                    val click1 = sin(2f * PI.toFloat() * 760f * t) * exp(-t * 36f)
                    val click2 = if (t > 0.08f) sin(2f * PI.toFloat() * 640f * (t - 0.08f)) * exp(-(t - 0.08f) * 36f) else 0f
                    (click1 + click2) * 0.4f + lpState * 0.35f * exp(-t * 22f)
                }
                SoundEffect.SPARK_FUSE -> {
                    val hum = sin(2f * PI.toFloat() * 100f * t) * 0.28f
                    (hum + noise * 0.42f * exp(-t * 4f)) * env
                }
                SoundEffect.WIRE_CUT -> {
                    val snip = sin(2f * PI.toFloat() * 1150f * t) * exp(-t * 34f)
                    snip * 0.55f + lpState * 0.4f * exp(-t * 30f)
                }
                SoundEffect.LEVER_CLUNK -> {
                    val clank = sin(2f * PI.toFloat() * 165f * t) * exp(-t * 12f)
                    val ring = sin(2f * PI.toFloat() * 370f * t) * exp(-t * 16f)
                    clank * 0.65f + ring * 0.32f + lpState * 0.25f * exp(-t * 24f)
                }
                SoundEffect.SKELETON_RATTLE -> {
                    val pulse = if (((t * 16f).toInt() % 2) == 0) 1f else 0.15f
                    (lpState * 0.45f + sin(2f * PI.toFloat() * 540f * t) * 0.2f) * pulse * env
                }
                SoundEffect.BAT_SCREECH -> {
                    val f = 1850f - t * 1100f + sin(t * 52f) * 220f
                    sin(2f * PI.toFloat() * f * t) * 0.38f * env + lpState * 0.2f * env
                }
                SoundEffect.CHASE_STING -> {
                    // Low cello/organ horror chord swell
                    val c1 = sin(2f * PI.toFloat() * 65.4f * t)
                    val c2 = sin(2f * PI.toFloat() * 69.3f * t)
                    val c3 = sin(2f * PI.toFloat() * 98.0f * t)
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    ((c1 + c2 + c3) / 3f) * swell * 0.72f + lpState * 0.14f * swell
                }
                SoundEffect.JUMPSCARE -> {
                    val d1 = sin(2f * PI.toFloat() * (260f - t * 110f) * t)
                    val d2 = sin(2f * PI.toFloat() * 138f * t)
                    ((d1 * 0.45f + d2 * 0.35f) + lpState * 0.55f) * exp(-t * 2.1f)
                }
                SoundEffect.WIND_GUST -> {
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val howl = sin(2f * PI.toFloat() * (145f + sin(t * 2.1f) * 28f) * t) * 0.12f
                    (lpState * 0.26f + howl) * swell
                }
                SoundEffect.PEBBLE_TOSS -> {
                    val b1 = sin(2f * PI.toFloat() * 560f * t) * exp(-t * 30f)
                    val b2 = if (t > 0.11f) sin(2f * PI.toFloat() * 480f * (t - 0.11f)) * exp(-(t - 0.11f) * 35f) else 0f
                    (b1 + b2) * 0.45f + lpState * 0.2f * exp(-t * 26f)
                }
                SoundEffect.ESCAPE_CHIME -> {
                    val note = when {
                        t < 0.40f -> 261.63f
                        t < 0.80f -> 329.63f
                        else -> 392.00f
                    }
                    (sin(2f * PI.toFloat() * note * t) * 0.45f + sin(2f * PI.toFloat() * note * 0.5f * t) * 0.25f) * env
                }
            }
            out[i] = (raw.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
