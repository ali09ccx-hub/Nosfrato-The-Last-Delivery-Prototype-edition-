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
            SoundEffect.STEP_PLAYER, SoundEffect.STEP_WOOD -> 0.16f
            SoundEffect.STEP_GRASS -> 0.19f
            SoundEffect.STEP_NOSFERATU -> 0.30f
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
            SoundEffect.BAT_SCREECH -> 0.54f
            SoundEffect.CHASE_STING -> 1.40f
            SoundEffect.NOSFERATU_HISS -> 0.92f
            SoundEffect.SERVANT_ALERT -> 0.72f
            SoundEffect.JUMPSCARE -> 1.15f
            SoundEffect.CAPTURE_GRAB -> 0.85f
            SoundEffect.WIND_GUST -> 3.00f
            SoundEffect.PEBBLE_TOSS -> 0.26f
            SoundEffect.ESCAPE_CHIME -> 1.45f
            SoundEffect.FLOOR_CREAK -> 0.72f
            SoundEffect.GLASS_CRUNCH -> 0.48f
            SoundEffect.ITEM_LAND -> 0.36f
        }
        val count = (sampleRate * durationSec).toInt()
        val dry = FloatArray(count)
        var lpWarm = 0f
        var lpSoft = 0f

        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = 1f - (t / durationSec)
            val noise = rng.nextFloat() * 2f - 1f
            // 2-stage low-pass noise filters to remove harsh ear-piercing high-frequency static
            lpWarm = lpWarm * 0.86f + noise * 0.14f
            lpSoft = lpSoft * 0.92f + lpWarm * 0.08f

            dry[i] = when (effect) {
                SoundEffect.STEP_PLAYER -> {
                    // Warm, muffled natural leather boot step on stone: soft heel strike + gentle toe roll
                    val heelAtk = (t / 0.012f).coerceIn(0f, 1f)
                    val heelThud = sin(2f * PI.toFloat() * 76f * t) * exp(-t * 28f) * heelAtk * 0.38f
                    val stoneBody = sin(2f * PI.toFloat() * 118f * t) * exp(-t * 42f) * heelAtk * 0.14f
                    val toeTime = (t - 0.045f).coerceAtLeast(0f)
                    val toeAtk = if (t > 0.045f) (toeTime / 0.014f).coerceIn(0f, 1f) else 0f
                    val toeSole = (sin(2f * PI.toFloat() * 64f * toeTime) * 0.16f + lpSoft * 0.34f) * exp(-toeTime * 34f) * toeAtk
                    val scuff = lpSoft * 0.32f * exp(-t * 32f) * heelAtk
                    (heelThud + stoneBody + toeSole + scuff) * 0.72f
                }
                SoundEffect.STEP_WOOD -> {
                    // Warm hollow oak floorboard footstep (ear-friendly low-mid woody resonance, zero sharp clicks)
                    val atk = (t / 0.012f).coerceIn(0f, 1f)
                    val hollow = sin(2f * PI.toFloat() * 72f * t) * exp(-t * 22f) * 0.42f
                    val oakTone = sin(2f * PI.toFloat() * 136f * t) * exp(-t * 34f) * 0.14f
                    val soleSoft = lpSoft * 0.30f * exp(-t * 28f)
                    (hollow + oakTone + soleSoft) * atk * 0.72f
                }
                SoundEffect.STEP_GRASS -> {
                    // Soft velvety earth thud + low-passed leafy brush (zero harsh white noise!)
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val softBrush = lpWarm * 0.24f * swell
                    val earthThud = sin(2f * PI.toFloat() * 58f * t) * exp(-t * 24f) * (t / 0.015f).coerceIn(0f, 1f) * 0.28f
                    (softBrush + earthThud) * 0.76f
                }
                SoundEffect.STEP_NOSFERATU -> {
                    // Deep ominous muffled palace boot thud (powerful bass feel without sharp ear fatigue)
                    val atk = (t / 0.014f).coerceIn(0f, 1f)
                    val heavy = sin(2f * PI.toFloat() * 48f * t) * exp(-t * 11f) * 0.56f
                    val sub = sin(2f * PI.toFloat() * 29f * t) * exp(-t * 8.5f) * 0.36f
                    val cloakSwish = lpSoft * 0.26f * exp(-t * 14f)
                    (heavy + sub + cloakSwish) * atk
                }
                SoundEffect.KNOCK_DOOR -> {
                    val hit1 = if (t < 0.14f) sin(2f * PI.toFloat() * 110f * t) * exp(-t * 24f) + lpSoft * 0.34f * exp(-t * 28f) else 0f
                    val hit2 = if (t in 0.19f..0.34f) sin(2f * PI.toFloat() * 105f * (t - 0.19f)) * exp(-(t - 0.19f) * 24f) + lpSoft * 0.34f * exp(-(t - 0.19f) * 28f) else 0f
                    val hit3 = if (t > 0.35f) sin(2f * PI.toFloat() * 102f * (t - 0.35f)) * exp(-(t - 0.35f) * 22f) else 0f
                    (hit1 + hit2 + hit3 * 0.7f) * 0.80f
                }
                SoundEffect.DOOR_CREAK -> {
                    val f = 152f + sin(t * 10f) * 34f + t * 52f
                    val woodRes = sin(2f * PI.toFloat() * f * t) * 0.30f +
                        sin(2f * PI.toFloat() * (f * 2.02f) * t) * 0.16f +
                        sin(2f * PI.toFloat() * (f * 3.05f) * t) * 0.06f
                    val friction = lpSoft * 0.22f * sin(PI.toFloat() * (t / durationSec))
                    (woodRes * sin(PI.toFloat() * (t / durationSec)) + friction) * 0.78f
                }
                SoundEffect.DOOR_SLAM -> {
                    val impact = sin(2f * PI.toFloat() * 44f * t) * exp(-t * 8.5f)
                    val crack = lpWarm * 0.65f * exp(-t * 10f)
                    (impact * 0.72f + crack)
                }
                SoundEffect.DRAWER_OPEN -> {
                    val slide = lpWarm * 0.45f * sin(PI.toFloat() * (t / durationSec))
                    val woodKnock = if (t > 0.32f) sin(2f * PI.toFloat() * 132f * (t - 0.32f)) * exp(-(t - 0.32f) * 28f) else 0f
                    slide + woodKnock * 0.46f
                }
                SoundEffect.CHEST_OPEN -> {
                    val latch = if (t < 0.12f) sin(2f * PI.toFloat() * 540f * t) * exp(-t * 32f) * 0.32f else 0f
                    val hinge = sin(2f * PI.toFloat() * (124f + t * 72f) * t) * 0.32f * sin(PI.toFloat() * (t / durationSec))
                    latch + hinge + lpSoft * 0.24f * env
                }
                SoundEffect.GRAMOPHONE_PLAY -> {
                    val melodyFreq = when {
                        t < 0.55f -> 220.0f
                        t < 1.12f -> 261.63f
                        t < 1.68f -> 246.94f
                        else -> 196.0f
                    }
                    val horn = sin(2f * PI.toFloat() * melodyFreq * t) * 0.38f +
                        sin(2f * PI.toFloat() * melodyFreq * 1.5f * t) * 0.18f +
                        sin(2f * PI.toFloat() * melodyFreq * 2f * t) * 0.08f
                    val crackle = lpWarm * 0.18f
                    (horn + crackle) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.TRAIN_ESCAPE -> {
                    val horn = sin(2f * PI.toFloat() * 110f * t) * 0.32f +
                        sin(2f * PI.toFloat() * 146.83f * t) * 0.26f +
                        sin(2f * PI.toFloat() * 185f * t) * 0.18f
                    val chugPulse = 0.26f + 0.18f * sin(2f * PI.toFloat() * 3.2f * t)
                    val steam = lpWarm * chugPulse
                    (horn * (0.4f + 0.6f * env) + steam) * 0.80f
                }
                SoundEffect.SHOVE_RESIST -> {
                    val thud = sin(2f * PI.toFloat() * 82f * t) * exp(-t * 15f)
                    val grunt = sin(2f * PI.toFloat() * 135f * t) * exp(-t * 14f) * 0.26f
                    thud * 0.68f + grunt + lpSoft * 0.45f * exp(-t * 18f)
                }
                SoundEffect.HEARTBEAT -> {
                    val lub = if (t < 0.16f) sin(2f * PI.toFloat() * 44f * t) * exp(-t * 18f) * (t / 0.012f).coerceIn(0f, 1f) else 0f
                    val dub = if (t in 0.22f..0.44f) sin(2f * PI.toFloat() * 38f * (t - 0.22f)) * exp(-(t - 0.22f) * 20f) * ((t - 0.22f) / 0.012f).coerceIn(0f, 1f) else 0f
                    lub * 0.88f + dub * 0.74f
                }
                SoundEffect.PICKUP -> {
                    val f = if (t < 0.12f) 415f else 554f
                    (sin(2f * PI.toFloat() * f * t) * 0.36f + sin(2f * PI.toFloat() * f * 1.5f * t) * 0.14f) * exp(-t * 9f)
                }
                SoundEffect.EQUIP_TOOL -> {
                    val click = sin(2f * PI.toFloat() * 420f * t) * exp(-t * 34f)
                    val leather = lpSoft * 0.28f * exp(-t * 26f)
                    click * 0.38f + leather
                }
                SoundEffect.LOCK_RATTLE -> {
                    val click1 = sin(2f * PI.toFloat() * 580f * t) * exp(-t * 34f)
                    val click2 = if (t > 0.08f) sin(2f * PI.toFloat() * 490f * (t - 0.08f)) * exp(-(t - 0.08f) * 34f) else 0f
                    (click1 + click2) * 0.34f + lpWarm * 0.28f * exp(-t * 22f)
                }
                SoundEffect.SPARK_FUSE -> {
                    val hum = sin(2f * PI.toFloat() * 100f * t) * 0.26f
                    (hum + lpWarm * 0.38f * exp(-t * 4f)) * env
                }
                SoundEffect.WIRE_CUT -> {
                    val snip = sin(2f * PI.toFloat() * 760f * t) * exp(-t * 32f)
                    snip * 0.42f + lpWarm * 0.34f * exp(-t * 28f)
                }
                SoundEffect.LEVER_CLUNK -> {
                    val clank = sin(2f * PI.toFloat() * 155f * t) * exp(-t * 12f)
                    val ring = sin(2f * PI.toFloat() * 320f * t) * exp(-t * 16f)
                    clank * 0.60f + ring * 0.26f + lpSoft * 0.28f * exp(-t * 22f)
                }
                SoundEffect.SKELETON_RATTLE -> {
                    // Smooth dry bone clatter (smooth sinusoidal pulse instead of harsh square click)
                    val pulse = 0.55f + 0.45f * sin(2f * PI.toFloat() * 9f * t)
                    val clack = sin(2f * PI.toFloat() * (360f + sin(t * 28f) * 75f) * t) * 0.22f
                    (lpWarm * 0.38f + clack) * pulse * env * 0.82f
                }
                SoundEffect.BAT_SCREECH -> {
                    // Spooky fluttering bat cry tuned below ear-fatigue band
                    val f = 940f - t * 420f + sin(t * 44f) * 110f
                    (sin(2f * PI.toFloat() * f * t) * 0.24f + lpWarm * 0.22f) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.CHASE_STING -> {
                    val c1 = sin(2f * PI.toFloat() * 65.4f * t)
                    val c2 = sin(2f * PI.toFloat() * 69.3f * t)
                    val c3 = sin(2f * PI.toFloat() * 98.0f * t)
                    val strings = sin(2f * PI.toFloat() * (340f + t * 90f) * t) * 0.16f
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    (((c1 + c2 + c3) / 3f) * 0.64f + strings + lpSoft * 0.16f) * swell
                }
                SoundEffect.NOSFERATU_HISS -> {
                    val breath = lpWarm * 0.46f * sin(PI.toFloat() * (t / durationSec))
                    val snarl = sin(2f * PI.toFloat() * (104f - t * 34f + sin(t * 42f) * 14f) * t) * 0.36f * env
                    breath + snarl
                }
                SoundEffect.SERVANT_ALERT -> {
                    val rasp = sin(2f * PI.toFloat() * (172f + sin(t * 28f) * 20f - t * 48f) * t) * 0.42f
                    val grit = lpWarm * 0.30f
                    (rasp + grit) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.JUMPSCARE -> {
                    val screech = sin(2f * PI.toFloat() * (260f - t * 105f + sin(t * 52f) * 26f) * t) * 0.40f
                    val subBoom = sin(2f * PI.toFloat() * 50f * t) * exp(-t * 3.5f) * 0.52f
                    val shriek = lpWarm * 0.42f * exp(-t * 2.0f)
                    (screech + subBoom + shriek) * env
                }
                SoundEffect.CAPTURE_GRAB -> {
                    val thump = sin(2f * PI.toFloat() * 68f * t) * exp(-t * 9f) * 0.68f
                    val tear = lpWarm * 0.42f * exp(-t * 12f)
                    val rattle = sin(2f * PI.toFloat() * 185f * t) * exp(-t * 14f) * 0.28f
                    thump + tear + rattle
                }
                SoundEffect.WIND_GUST -> {
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val howl = sin(2f * PI.toFloat() * (138f + sin(t * 2.1f) * 24f) * t) * 0.10f
                    (lpSoft * 0.32f + howl) * swell
                }
                SoundEffect.PEBBLE_TOSS -> {
                    val b1 = sin(2f * PI.toFloat() * 440f * t) * exp(-t * 28f)
                    val b2 = if (t > 0.11f) sin(2f * PI.toFloat() * 380f * (t - 0.11f)) * exp(-(t - 0.11f) * 32f) else 0f
                    (b1 + b2) * 0.38f + lpSoft * 0.24f * exp(-t * 24f)
                }
                SoundEffect.ESCAPE_CHIME -> {
                    val note = when {
                        t < 0.40f -> 261.63f
                        t < 0.80f -> 329.63f
                        else -> 392.00f
                    }
                    (sin(2f * PI.toFloat() * note * t) * 0.40f + sin(2f * PI.toFloat() * note * 0.5f * t) * 0.22f) * env
                }
                SoundEffect.FLOOR_CREAK -> {
                    val f = 132f + sin(t * 18f) * 36f + t * 72f
                    val board = sin(2f * PI.toFloat() * f * t) * 0.42f + sin(2f * PI.toFloat() * (f * 1.96f) * t) * 0.18f
                    val snap = if (t < 0.08f) lpWarm * 0.42f else lpSoft * 0.16f
                    (board * sin(PI.toFloat() * (t / durationSec)) + snap) * 0.84f
                }
                SoundEffect.GLASS_CRUNCH -> {
                    // Realistic dry glass crunch without piercing high-frequency shrillness
                    val crisp = lpWarm * 0.58f * exp(-t * 9f)
                    val tink = (sin(2f * PI.toFloat() * 880f * t) + sin(2f * PI.toFloat() * 1240f * t)) * 0.14f * exp(-t * 16f)
                    (crisp + tink) * 0.80f
                }
                SoundEffect.ITEM_LAND -> {
                    // Grounded metallic/wooden tool impact + small second bounce
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val metal = sin(2f * PI.toFloat() * 290f * t) * exp(-t * 18f) * 0.42f
                    val thud = sin(2f * PI.toFloat() * 88f * t) * exp(-t * 22f) * 0.52f
                    val bounce = if (t > 0.14f) sin(2f * PI.toFloat() * 340f * (t - 0.14f)) * exp(-(t - 0.14f) * 24f) * 0.30f else 0f
                    (metal + thud + bounce + lpSoft * 0.26f * exp(-t * 20f)) * atk
                }
            }
        }

        // Smooth single-pole output softening on footstep clips to guarantee velvety ear comfort
        val isStep = effect == SoundEffect.STEP_PLAYER || effect == SoundEffect.STEP_WOOD ||
            effect == SoundEffect.STEP_GRASS || effect == SoundEffect.STEP_NOSFERATU
        if (isStep) {
            var sLp = 0f
            for (i in 0 until count) {
                sLp = sLp * 0.72f + dry[i] * 0.28f
                dry[i] = sLp
            }
        }

        // Subtle gothic manor hall reverb tap (~42ms delay) on non-step sounds + universal click-free cosine fade-in/fade-out
        val reverbDelay = (sampleRate * 0.042f).toInt()
        val addReverb = !isStep
        val fadeInSamples = (sampleRate * 0.008f).toInt().coerceAtLeast(1)
        val fadeOutSamples = (sampleRate * 0.016f).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val echo = if (addReverb && i >= reverbDelay) dry[i - reverbDelay] * 0.24f else 0f
            val fadeIn = if (i < fadeInSamples) {
                0.5f - 0.5f * kotlin.math.cos(PI.toFloat() * i / fadeInSamples)
            } else 1f
            val remain = count - 1 - i
            val fadeOut = if (remain < fadeOutSamples) {
                0.5f - 0.5f * kotlin.math.cos(PI.toFloat() * remain / fadeOutSamples)
            } else 1f
            val mixed = ((dry[i] + echo) * fadeIn * fadeOut).coerceIn(-0.95f, 0.95f)
            out[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
