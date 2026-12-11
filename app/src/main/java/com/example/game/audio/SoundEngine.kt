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
    STEP_WOOD,
    STEP_GRASS,
    STEP_NOSFERATU,
    PICKUP,
    EQUIP_TOOL,
    LOCK_RATTLE,
    SPARK_FUSE,
    WIRE_CUT,
    LEVER_CLUNK,
    SKELETON_RATTLE,
    BAT_SCREECH,
    CHASE_STING,
    NOSFERATU_HISS,
    SERVANT_ALERT,
    JUMPSCARE,
    CAPTURE_GRAB,
    WIND_GUST,
    PEBBLE_TOSS,
    ESCAPE_CHIME,
    FLOOR_CREAK,
    GLASS_CRUNCH,
    ITEM_LAND
}

class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val clips = mutableMapOf<SoundEffect, ShortArray>()
    private val lastPlayedMs = mutableMapOf<SoundEffect, Long>()

    @Volatile
    var isMuted: Boolean = false

    @Volatile
    var masterVolume: Float = 0.85f

    init {
        scope.launch {
            SoundEffect.entries.forEach { effect ->
                clips[effect] = synthesize(effect)
            }
        }
    }

    fun play(effect: SoundEffect, volume: Float = 0.85f, minIntervalMs: Long = 90L) {
        if (isMuted || masterVolume <= 0.01f) return
        val vol = (volume * masterVolume).coerceIn(0.02f, 1.0f)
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
            SoundEffect.STEP_PLAYER, SoundEffect.STEP_WOOD, SoundEffect.STEP_GRASS -> 0.14f
            SoundEffect.STEP_NOSFERATU -> 0.28f
            SoundEffect.KNOCK_DOOR -> 0.48f
            SoundEffect.DOOR_CREAK -> 0.96f
            SoundEffect.DOOR_SLAM -> 0.62f
            SoundEffect.DRAWER_OPEN -> 0.48f
            SoundEffect.CHEST_OPEN -> 0.72f
            SoundEffect.GRAMOPHONE_PLAY -> 2.30f
            SoundEffect.TRAIN_ESCAPE -> 2.15f
            SoundEffect.SHOVE_RESIST -> 0.40f
            SoundEffect.HEARTBEAT -> 0.68f
            SoundEffect.PICKUP -> 0.30f
            SoundEffect.EQUIP_TOOL -> 0.16f
            SoundEffect.LOCK_RATTLE -> 0.28f
            SoundEffect.SPARK_FUSE -> 0.48f
            SoundEffect.WIRE_CUT -> 0.24f
            SoundEffect.LEVER_CLUNK -> 0.42f
            SoundEffect.SKELETON_RATTLE -> 0.52f
            SoundEffect.BAT_SCREECH -> 0.58f
            SoundEffect.CHASE_STING -> 1.40f
            SoundEffect.NOSFERATU_HISS -> 0.92f
            SoundEffect.SERVANT_ALERT -> 0.72f
            SoundEffect.JUMPSCARE -> 1.15f
            SoundEffect.CAPTURE_GRAB -> 0.85f
            SoundEffect.WIND_GUST -> 3.00f
            SoundEffect.PEBBLE_TOSS -> 0.26f
            SoundEffect.ESCAPE_CHIME -> 1.45f
            SoundEffect.FLOOR_CREAK -> 0.72f
            SoundEffect.GLASS_CRUNCH -> 0.52f
            SoundEffect.ITEM_LAND -> 0.38f
        }
        val count = (sampleRate * durationSec).toInt()
        val dry = FloatArray(count)
        var lpState = 0f

        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = 1f - (t / durationSec)
            val noise = rng.nextFloat() * 2f - 1f
            lpState = lpState * 0.80f + noise * 0.20f

            dry[i] = when (effect) {
                SoundEffect.STEP_PLAYER -> {
                    val stoneTap = sin(2f * PI.toFloat() * (112f - t * 290f) * t) * exp(-t * 32f)
                    val bootScuff = lpState * 0.42f * exp(-t * 42f)
                    stoneTap * 0.58f + bootScuff
                }
                SoundEffect.STEP_WOOD -> {
                    val hollow = sin(2f * PI.toFloat() * (88f - t * 180f) * t) * exp(-t * 24f)
                    val creak = sin(2f * PI.toFloat() * 215f * t) * exp(-t * 36f) * 0.22f
                    hollow * 0.62f + creak + lpState * 0.30f * exp(-t * 38f)
                }
                SoundEffect.STEP_GRASS -> {
                    val rustle = noise * 0.36f * sin(PI.toFloat() * (t / durationSec))
                    val softThud = sin(2f * PI.toFloat() * 68f * t) * exp(-t * 26f) * 0.28f
                    rustle + softThud
                }
                SoundEffect.STEP_NOSFERATU -> {
                    val heavy = sin(2f * PI.toFloat() * (52f - t * 55f) * t) * exp(-t * 12f)
                    val sub = sin(2f * PI.toFloat() * 31f * t) * exp(-t * 9f)
                    val cloakSwish = lpState * 0.24f * exp(-t * 16f)
                    heavy * 0.65f + sub * 0.40f + cloakSwish
                }
                SoundEffect.KNOCK_DOOR -> {
                    val hit1 = if (t < 0.14f) sin(2f * PI.toFloat() * 115f * t) * exp(-t * 24f) + lpState * 0.32f * exp(-t * 28f) else 0f
                    val hit2 = if (t in 0.19f..0.34f) sin(2f * PI.toFloat() * 110f * (t - 0.19f)) * exp(-(t - 0.19f) * 24f) + lpState * 0.32f * exp(-(t - 0.19f) * 28f) else 0f
                    val hit3 = if (t > 0.35f) sin(2f * PI.toFloat() * 108f * (t - 0.35f)) * exp(-(t - 0.35f) * 22f) else 0f
                    (hit1 + hit2 + hit3 * 0.7f) * 0.85f
                }
                SoundEffect.DOOR_CREAK -> {
                    val f = 165f + sin(t * 11f) * 42f + t * 65f
                    val woodRes = sin(2f * PI.toFloat() * f * t) * 0.34f +
                        sin(2f * PI.toFloat() * (f * 2.03f) * t) * 0.22f +
                        sin(2f * PI.toFloat() * (f * 3.12f) * t) * 0.10f
                    val friction = lpState * 0.18f * sin(PI.toFloat() * (t / durationSec))
                    (woodRes * sin(PI.toFloat() * (t / durationSec)) + friction) * 0.85f
                }
                SoundEffect.DOOR_SLAM -> {
                    val impact = sin(2f * PI.toFloat() * 44f * t) * exp(-t * 8.5f)
                    val crack = lpState * 0.80f * exp(-t * 10f)
                    (impact * 0.78f + crack)
                }
                SoundEffect.DRAWER_OPEN -> {
                    val slide = lpState * 0.55f * sin(PI.toFloat() * (t / durationSec))
                    val woodKnock = if (t > 0.32f) sin(2f * PI.toFloat() * 145f * (t - 0.32f)) * exp(-(t - 0.32f) * 30f) else 0f
                    slide + woodKnock * 0.52f
                }
                SoundEffect.CHEST_OPEN -> {
                    val latch = if (t < 0.12f) sin(2f * PI.toFloat() * 720f * t) * exp(-t * 32f) * 0.42f else 0f
                    val hinge = sin(2f * PI.toFloat() * (130f + t * 85f) * t) * 0.36f * sin(PI.toFloat() * (t / durationSec))
                    latch + hinge + lpState * 0.22f * env
                }
                SoundEffect.GRAMOPHONE_PLAY -> {
                    val melodyFreq = when {
                        t < 0.55f -> 220.0f
                        t < 1.12f -> 261.63f
                        t < 1.68f -> 246.94f
                        else -> 196.0f
                    }
                    val horn = sin(2f * PI.toFloat() * melodyFreq * t) * 0.42f +
                        sin(2f * PI.toFloat() * melodyFreq * 1.5f * t) * 0.22f +
                        sin(2f * PI.toFloat() * melodyFreq * 2f * t) * 0.10f
                    val crackle = if (rng.nextFloat() < 0.03f) noise * 0.45f else lpState * 0.14f
                    (horn + crackle) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.TRAIN_ESCAPE -> {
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
                    thud * 0.7f + grunt + lpState * 0.5f * exp(-t * 20f)
                }
                SoundEffect.HEARTBEAT -> {
                    val lub = if (t < 0.16f) sin(2f * PI.toFloat() * 44f * t) * exp(-t * 18f) else 0f
                    val dub = if (t in 0.22f..0.44f) sin(2f * PI.toFloat() * 38f * (t - 0.22f)) * exp(-(t - 0.22f) * 20f) else 0f
                    lub * 0.92f + dub * 0.78f
                }
                SoundEffect.PICKUP -> {
                    val f = if (t < 0.12f) 440f else 622f
                    (sin(2f * PI.toFloat() * f * t) * 0.42f + sin(2f * PI.toFloat() * f * 2f * t) * 0.18f) * exp(-t * 9f)
                }
                SoundEffect.EQUIP_TOOL -> {
                    val click = sin(2f * PI.toFloat() * 520f * t) * exp(-t * 36f)
                    val leather = lpState * 0.26f * exp(-t * 28f)
                    click * 0.45f + leather
                }
                SoundEffect.LOCK_RATTLE -> {
                    val click1 = sin(2f * PI.toFloat() * 780f * t) * exp(-t * 36f)
                    val click2 = if (t > 0.08f) sin(2f * PI.toFloat() * 640f * (t - 0.08f)) * exp(-(t - 0.08f) * 36f) else 0f
                    (click1 + click2) * 0.42f + lpState * 0.35f * exp(-t * 22f)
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
                    val pulse = if (((t * 18f).toInt() % 2) == 0) 1f else 0.18f
                    val clack = sin(2f * PI.toFloat() * (560f + sin(t * 34f) * 140f) * t) * 0.26f
                    (lpState * 0.48f + clack) * pulse * env
                }
                SoundEffect.BAT_SCREECH -> {
                    val f = 1850f - t * 1100f + sin(t * 52f) * 220f
                    sin(2f * PI.toFloat() * f * t) * 0.38f * env + lpState * 0.2f * env
                }
                SoundEffect.CHASE_STING -> {
                    val c1 = sin(2f * PI.toFloat() * 65.4f * t)
                    val c2 = sin(2f * PI.toFloat() * 69.3f * t)
                    val c3 = sin(2f * PI.toFloat() * 98.0f * t)
                    val violin = sin(2f * PI.toFloat() * (440f + t * 140f) * t) * 0.22f
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    (((c1 + c2 + c3) / 3f) * 0.68f + violin + lpState * 0.14f) * swell
                }
                SoundEffect.NOSFERATU_HISS -> {
                    val breath = noise * 0.48f * sin(PI.toFloat() * (t / durationSec))
                    val snarl = sin(2f * PI.toFloat() * (112f - t * 40f + sin(t * 48f) * 18f) * t) * 0.38f * env
                    breath + snarl
                }
                SoundEffect.SERVANT_ALERT -> {
                    val rasp = sin(2f * PI.toFloat() * (185f + sin(t * 32f) * 24f - t * 55f) * t) * 0.46f
                    val grit = lpState * 0.35f
                    (rasp + grit) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.JUMPSCARE -> {
                    val screech = sin(2f * PI.toFloat() * (310f - t * 130f + sin(t * 60f) * 35f) * t) * 0.46f
                    val subBoom = sin(2f * PI.toFloat() * 52f * t) * exp(-t * 3.5f) * 0.55f
                    val shriek = noise * 0.42f * exp(-t * 1.8f)
                    (screech + subBoom + shriek) * env
                }
                SoundEffect.CAPTURE_GRAB -> {
                    val thump = sin(2f * PI.toFloat() * (76f - t * 48f) * t) * exp(-t * 9f) * 0.72f
                    val tear = noise * 0.48f * exp(-t * 12f)
                    val rattle = sin(2f * PI.toFloat() * 210f * t) * exp(-t * 14f) * 0.35f
                    thump + tear + rattle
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
                SoundEffect.FLOOR_CREAK -> {
                    val f = 140f + sin(t * 22f) * 42f + t * 90f
                    val board = sin(2f * PI.toFloat() * f * t) * 0.48f + sin(2f * PI.toFloat() * (f * 1.97f) * t) * 0.26f
                    val snap = if (t < 0.08f) lpState * 0.55f else lpState * 0.15f
                    (board * sin(PI.toFloat() * (t / durationSec)) + snap) * 0.9f
                }
                SoundEffect.GLASS_CRUNCH -> {
                    val crisp = noise * 0.72f * exp(-t * 8f)
                    val tink = (sin(2f * PI.toFloat() * 1650f * t) + sin(2f * PI.toFloat() * 2380f * t)) * 0.22f * exp(-t * 14f)
                    (crisp + tink) * 0.88f
                }
                SoundEffect.ITEM_LAND -> {
                    val metal = sin(2f * PI.toFloat() * 340f * t) * exp(-t * 18f) * 0.55f
                    val thud = sin(2f * PI.toFloat() * 98f * t) * exp(-t * 24f) * 0.55f
                    val bounce = if (t > 0.14f) sin(2f * PI.toFloat() * 420f * (t - 0.14f)) * exp(-(t - 0.14f) * 24f) * 0.40f else 0f
                    metal + thud + bounce + lpState * 0.22f * exp(-t * 20f)
                }
            }
        }

        // Apply subtle gothic manor hall reverb tap (~42ms delay) to long non-step sounds
        val reverbDelay = (sampleRate * 0.042f).toInt()
        val addReverb = effect != SoundEffect.STEP_PLAYER && effect != SoundEffect.STEP_WOOD && effect != SoundEffect.STEP_GRASS
        val out = ShortArray(count)
        for (i in 0 until count) {
            val echo = if (addReverb && i >= reverbDelay) dry[i - reverbDelay] * 0.26f else 0f
            val mixed = (dry[i] + echo).coerceIn(-1f, 1f)
            out[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
