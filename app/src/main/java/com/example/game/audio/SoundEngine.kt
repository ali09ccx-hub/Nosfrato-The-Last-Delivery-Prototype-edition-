package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.model.GameScreenMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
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
    ITEM_LAND,
    KEY_DROP,
    METAL_DROP,
    WOOD_DROP,
    SAFE_UNLOCK,
    MINECART_ROLL,
    BLAST_EXPLOSION,
    SCIENTIST_SHRIEK,
    SCIENTIST_LAUGH,
    SCIENTIST_BUBBLE,
    GIANT_STOMP,
    GIANT_GROAN,
    GIANT_ROAR,
    COOK_GRUNT,
    COOK_CHOP,
    COOK_ROAR,
    NOSFERATU_LAUGH,
    NOSFERATU_ROAR,
    ASSISTANT_MUTTER,
    SKELETON_CHATTER,
    TRANQ_SHOOT,
    TRANQ_RELOAD,
    NOSFERATU_DASH,
    ENEMY_COLLAPSE
}

/**
 * Procedural Gothic Horror Audio & Dynamic Multi-Track Music Engine.
 *
 * Features:
 * - Zero-asset synthesized SFX with subtle palace hall reverb & pitch jitter
 * - Material-specific item drop/throw impact acoustics (Key jingle, Heavy Metal clank, Wood knock)
 * - Distinct character vocalizations & workstation Foley (Cook cleaver chop, Scientist bubbling/laugh,
 *   Nosferatu hiss/roar/chuckle, Giant subterranean groan/roar, Caretaker mutter, Skeleton jaw chatter)
 * - Real-time streaming Multi-Track Gothic Horror Music Mixer:
 *     * TITLE/LOBBY: Gothic Pipe Organ + mournful D-minor Piano/Harpsichord Arpeggio
 *     * FLOOR 0 (Basement/Mine): Subterranean bowed cello drone + eerie metallic cavern echoes
 *     * FLOOR 1 (Main Manor): Haunting Victorian music-box theme + dark ambient strings
 *     * FLOOR 2 (Kings' Floor): Oppressive cathedral pipe organ + dark low choir pad
 *     * DYNAMIC CHASE MUSIC: Smoothly fades IN when any enemy spots/chases the player
 *       (driving minor ostinato strings, pounding timpani heartbeat, menacing dissonant brass,
 *       plus gothic shriek swell when Nosferatu himself hunts!) and fades OUT once escaped!
 */
class SoundEngine {
    private val sampleRate = 22050
    private val musicSampleRate = 16000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val clips = mutableMapOf<SoundEffect, ShortArray>()
    private val lastPlayedMs = mutableMapOf<SoundEffect, Long>()
    private val activeSfxCount = java.util.concurrent.atomic.AtomicInteger(0)

    companion object {
        private const val SIN_TABLE_BITS = 11
        private const val SIN_TABLE_SIZE = 1 shl SIN_TABLE_BITS // 2048
        private const val SIN_TABLE_MASK = SIN_TABLE_SIZE - 1
        private val SIN_TABLE = FloatArray(SIN_TABLE_SIZE) { i ->
            sin(2.0 * PI * i.toDouble() / SIN_TABLE_SIZE.toDouble()).toFloat()
        }

        private fun fastSin01(phase01: Float): Float {
            val idx = (phase01 * SIN_TABLE_SIZE).toInt() and SIN_TABLE_MASK
            return SIN_TABLE[idx]
        }

        private fun fastSoftClip(x: Float): Float {
            val ax = if (x < 0f) -x else x
            return x / (1f + ax * 0.65f)
        }
    }

    @Volatile
    var isMuted: Boolean = false

    @Volatile
    var masterVolume: Float = 0.85f

    // Dynamic music state (lock-free volatile reads by streaming audio thread)
    @Volatile
    private var musicMode: GameScreenMode = GameScreenMode.TITLE
    @Volatile
    private var musicFloor: Int = 1
    @Volatile
    private var musicChasing: Boolean = false
    @Volatile
    private var musicNosferatuChasing: Boolean = false
    @Volatile
    private var musicDanger: Float = 0f
    @Volatile
    private var released: Boolean = false

    private var musicJob: Job? = null

    init {
        scope.launch {
            SoundEffect.entries.forEach { effect ->
                clips[effect] = synthesize(effect)
            }
        }
        startDynamicMusicStream()
    }

    fun updateMusicState(
        mode: GameScreenMode,
        floor: Int,
        isChasing: Boolean,
        nosferatuChasing: Boolean,
        danger: Float
    ) {
        musicMode = mode
        musicFloor = floor.coerceIn(0, 2)
        musicChasing = isChasing
        musicNosferatuChasing = nosferatuChasing
        musicDanger = danger.coerceIn(0f, 1f)
    }

    fun release() {
        released = true
        musicJob?.cancel()
        scope.cancel()
    }

    fun play(effect: SoundEffect, volume: Float = 0.85f, minIntervalMs: Long = 90L) {
        if (released || isMuted || masterVolume <= 0.01f) return
        val vol = (volume * masterVolume).coerceIn(0.02f, 1.0f)
        val now = System.currentTimeMillis()
        val prev = lastPlayedMs[effect] ?: 0L
        if (now - prev < minIntervalMs) return
        lastPlayedMs[effect] = now

        val pcm = clips[effect] ?: return
        if (activeSfxCount.get() >= 6) return
        val varyPitch = effect == SoundEffect.STEP_PLAYER || effect == SoundEffect.STEP_WOOD ||
            effect == SoundEffect.STEP_GRASS || effect == SoundEffect.STEP_NOSFERATU ||
            effect == SoundEffect.GIANT_STOMP || effect == SoundEffect.ITEM_LAND ||
            effect == SoundEffect.KEY_DROP || effect == SoundEffect.METAL_DROP ||
            effect == SoundEffect.WOOD_DROP || effect == SoundEffect.COOK_CHOP ||
            effect == SoundEffect.SKELETON_CHATTER
        val rateMult = if (varyPitch) 0.93f + Random.nextFloat() * 0.14f else 1.0f
        scope.launch {
            if (activeSfxCount.incrementAndGet() <= 6) {
                try {
                    playPcmStatic(pcm, vol, rateMult)
                } finally {
                    activeSfxCount.decrementAndGet()
                }
            } else {
                activeSfxCount.decrementAndGet()
            }
        }
    }

    // =========================================================================
    // ULTRA-FAST WAVETABLE PROCEDURAL GOTHIC HORROR & DYNAMIC CHASE MUSIC MIXER
    // Zero per-sample sin/exp/tanh calls -> <1% CPU usage, silky 60 FPS!
    // =========================================================================
    private fun startDynamicMusicStream() {
        musicJob = scope.launch(Dispatchers.IO) {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    musicSampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) return@launch
                val chunkSamples = musicSampleRate / 8 // 125ms chunks (2000 samples)
                val bufferBytes = maxOf(minBuf * 2, chunkSamples * 4)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(musicSampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()

                val pcm = ShortArray(chunkSamples)
                var sampleIndex = 0L
                var chaseMix = 0f
                var nosfMix = 0f
                var smoothGain = 0f
                var titleMix = 1f
                var f0Mix = 0f
                var f1Mix = 0f
                var f2Mix = 0f
                var endMix = 0f
                var failMix = 0f
                var lpChaseNoise = 0f
                var rngState = 19220304

                val titleChords = arrayOf(
                    floatArrayOf(73.42f, 146.83f, 174.61f, 220.00f),
                    floatArrayOf(58.27f, 116.54f, 146.83f, 174.61f),
                    floatArrayOf(98.00f, 146.83f, 196.00f, 233.08f),
                    floatArrayOf(55.00f, 110.00f, 138.59f, 164.81f)
                )
                val titleArp = floatArrayOf(
                    293.66f, 349.23f, 440.00f, 466.16f, 440.00f, 349.23f, 329.63f, 277.18f,
                    293.66f, 349.23f, 440.00f, 587.33f, 554.37f, 440.00f, 349.23f, 329.63f
                )
                val manorBox = floatArrayOf(
                    587.33f, 0f, 698.46f, 659.25f, 587.33f, 0f, 554.37f, 0f,
                    440.00f, 587.33f, 698.46f, 0f, 659.25f, 587.33f, 440.00f, 0f
                )
                val kingsChords = arrayOf(
                    floatArrayOf(65.41f, 130.81f, 155.56f, 196.00f),
                    floatArrayOf(61.74f, 123.47f, 146.83f, 185.00f),
                    floatArrayOf(55.00f, 110.00f, 130.81f, 164.81f),
                    floatArrayOf(61.74f, 123.47f, 155.56f, 196.00f)
                )
                val chaseOstinato = floatArrayOf(
                    146.83f, 155.56f, 146.83f, 220.00f,
                    146.83f, 155.56f, 207.65f, 196.00f,
                    146.83f, 174.61f, 155.56f, 146.83f,
                    138.59f, 146.83f, 233.08f, 207.65f
                )

                val invSr = 1f / musicSampleRate
                val blockSize = 32 // Update control-rate envelopes every 2ms (32x less CPU!)
                val blockDt = blockSize * invSr

                while (isActive && !released) {
                    val mutedNow = isMuted || masterVolume <= 0.01f
                    if (mutedNow) {
                        delay(140L)
                        continue
                    }

                    val mode = musicMode
                    val fl = musicFloor
                    val chasing = musicChasing && mode == GameScreenMode.PLAYING
                    val nosfChase = musicNosferatuChasing && chasing
                    val danger = if (mode == GameScreenMode.PLAYING) musicDanger else 0f
                    val targetGain = when (mode) {
                        GameScreenMode.PAUSED -> masterVolume * 0.14f
                        GameScreenMode.LOADING -> masterVolume * 0.18f
                        else -> masterVolume * 0.34f
                    }

                    val wantTitle = if (mode == GameScreenMode.TITLE || mode == GameScreenMode.LOBBY || mode == GameScreenMode.INTRO) 1f else 0f
                    val wantPlay = if (mode == GameScreenMode.PLAYING || mode == GameScreenMode.PAUSED || mode == GameScreenMode.DAY_TRANSITION) 1f else 0f
                    val wantF0 = if (wantPlay > 0.5f && fl == 0) 1f else 0f
                    val wantF1 = if (wantPlay > 0.5f && fl == 1) 1f else 0f
                    val wantF2 = if (wantPlay > 0.5f && fl == 2) 1f else 0f
                    val wantEnd = if (mode == GameScreenMode.ESCAPED) 1f else 0f
                    val wantFail = if (mode == GameScreenMode.GAME_OVER || mode == GameScreenMode.CAPTURED) 1f else 0f
                    val wantChase = if (chasing) 1f else 0f
                    val wantNosf = if (nosfChase) 1f else 0f

                    var idx = 0
                    while (idx < chunkSamples) {
                        val end = minOf(idx + blockSize, chunkSamples)
                        val tBlock = (sampleIndex + idx).toDouble() / musicSampleRate.toDouble()
                        val tfB = tBlock.toFloat()

                        // Control-rate crossfade envelopes (every 2ms)
                        chaseMix += (wantChase - chaseMix) * (if (wantChase > chaseMix) 2.25f else 0.38f) * blockDt
                        nosfMix += (wantNosf - nosfMix) * (if (wantNosf > nosfMix) 1.8f else 0.45f) * blockDt
                        titleMix += (wantTitle - titleMix) * 1.4f * blockDt
                        f0Mix += (wantF0 - f0Mix) * 1.1f * blockDt
                        f1Mix += (wantF1 - f1Mix) * 1.1f * blockDt
                        f2Mix += (wantF2 - f2Mix) * 1.1f * blockDt
                        endMix += (wantEnd - endMix) * 1.2f * blockDt
                        failMix += (wantFail - failMix) * 1.8f * blockDt
                        smoothGain += (targetGain - smoothGain) * 3.5f * blockDt

                        // Precompute block-level chord & envelope scalars
                        val titleChord = titleChords[((tBlock / 4.0).toInt()) % titleChords.size]
                        val titleChordEnv = 0.72f + 0.28f * fastSin01(((tBlock % 4.0) / 8.0).toFloat())
                        val titleArpFreq = titleArp[((tBlock / 0.50).toInt()) % titleArp.size]
                        val titleArpT = (tBlock % 0.50).toFloat()
                        val titlePianoEnv = exp(-titleArpT * 4.2f) * (titleArpT / 0.015f).coerceIn(0f, 1f)

                        val f0Breath = 0.65f + 0.35f * fastSin01(0.14f * tfB)
                        val f0ChimeT = (tBlock % 5.5).toFloat()
                        val f0ChimeFreq = if (((tBlock / 5.5).toInt() and 1) == 0) 293.66f else 311.13f
                        val f0ChimeEnv = exp(-f0ChimeT * 1.4f) * 0.12f

                        val f1Breath = 0.72f + 0.28f * fastSin01(0.18f * tfB)
                        val mbFreq = manorBox[((tBlock / 0.68).toInt()) % manorBox.size]
                        val mbLocal = (tBlock % 0.68).toFloat()
                        val mbEnv = if (mbFreq > 1f) exp(-mbLocal * 4.8f) * (mbLocal / 0.008f).coerceIn(0f, 1f) else 0f

                        val kingsChord = kingsChords[((tBlock / 4.8).toInt()) % kingsChords.size]
                        val kingsSwell = 0.68f + 0.32f * fastSin01(((tBlock % 4.8) / 9.6).toFloat())

                        val stepDur = 0.10135f
                        val oFreq = chaseOstinato[((tBlock / stepDur).toInt()) % chaseOstinato.size]
                        val stepT = (tBlock % stepDur).toFloat()
                        val bowEnv = exp(-stepT * 18f) * (stepT / 0.008f).coerceIn(0f, 1f)
                        val beatT = (tBlock % (stepDur * 4f)).toFloat()
                        val kick1Freq = (72f - beatT * 110f).coerceAtLeast(36f)
                        val kick1Env = exp(-beatT * 14f) * 0.62f
                        val offT = ((tBlock + stepDur * 1.5) % (stepDur * 4f)).toFloat()
                        val kick2Freq = (58f - offT * 80f).coerceAtLeast(34f)
                        val kick2Env = exp(-offT * 18f) * 0.32f
                        val barT = (tBlock % (stepDur * 8f)).toFloat()
                        val brassEnv = exp(-barT * 3.4f) * (barT / 0.025f).coerceIn(0f, 1f)
                        val brassFreq = if (((tBlock / (stepDur * 8f)).toInt() and 1) == 0) 73.42f else 77.78f
                        val percEnv = exp(-stepT * 26f) * 0.18f
                        val nosfTrem = (0.65f + 0.35f * fastSin01(12f * tfB)) * nosfMix

                        val ambientDuck = 1f - chaseMix * 0.78f

                        for (i in idx until end) {
                            val tf = (sampleIndex + i).toFloat() * invSr
                            var ambientSample = 0f

                            if (titleMix > 0.005f) {
                                var organ = 0f
                                for (k in 0..3) {
                                    val n = titleChord[k]
                                    val p = n * tf
                                    organ += fastSin01(p) * 0.20f + fastSin01(p * 2f) * 0.08f
                                }
                                val pp = titleArpFreq * tf
                                val piano = (fastSin01(pp) * 0.30f + fastSin01(pp * 2f) * 0.11f) * titlePianoEnv
                                ambientSample += (organ * titleChordEnv + piano * 0.85f) * titleMix
                            }

                            if (f0Mix > 0.005f) {
                                val cello = (fastSin01(55.0f * tf) * 0.36f +
                                    fastSin01(58.27f * tf) * (0.14f + danger * 0.18f) +
                                    fastSin01(110.0f * tf) * 0.14f) * f0Breath
                                val chime = fastSin01(f0ChimeFreq * tf) * f0ChimeEnv
                                ambientSample += (cello + chime) * f0Mix
                            }

                            if (f1Mix > 0.005f) {
                                val pad = (fastSin01(73.42f * tf) * 0.24f +
                                    fastSin01(110.0f * tf) * 0.16f +
                                    fastSin01(146.83f * tf) * 0.10f) * f1Breath
                                val mb = if (mbEnv > 0.002f) {
                                    (fastSin01(mbFreq * tf) * 0.17f + fastSin01(mbFreq * 2.01f * tf) * 0.06f) * mbEnv
                                } else 0f
                                ambientSample += (pad + mb) * f1Mix
                            }

                            if (f2Mix > 0.005f) {
                                var cathedral = 0f
                                for (k in 0..3) {
                                    val p = kingsChord[k] * tf
                                    cathedral += fastSin01(p) * 0.17f + fastSin01(p * 1.5f) * 0.05f
                                }
                                ambientSample += cathedral * kingsSwell * f2Mix
                            }

                            if (endMix > 0.005f) {
                                val victory = (fastSin01(146.83f * tf) * 0.26f +
                                    fastSin01(185.00f * tf) * 0.22f +
                                    fastSin01(220.00f * tf) * 0.20f +
                                    fastSin01(293.66f * tf) * 0.16f)
                                ambientSample += victory * endMix
                            }

                            if (failMix > 0.005f) {
                                val funeral = fastSin01(48.99f * tf) * 0.42f +
                                    fastSin01(51.91f * tf) * 0.24f +
                                    fastSin01(73.42f * tf) * 0.18f
                                ambientSample += funeral * failMix
                            }

                            var chaseSample = 0f
                            if (chaseMix > 0.004f) {
                                val op = oFreq * tf
                                val strings = (fastSin01(op) * 0.42f + fastSin01(op * 2f) * 0.26f + fastSin01(op * 3f) * 0.14f) * bowEnv
                                val localBeat = beatT + (i - idx) * invSr
                                val localOff = offT + (i - idx) * invSr
                                val kick1 = fastSin01(kick1Freq * localBeat) * kick1Env
                                val kick2 = fastSin01(kick2Freq * localOff) * kick2Env
                                val bp = brassFreq * tf
                                val brass = (fastSin01(bp) * 0.34f + fastSin01(bp * 2f) * 0.20f) * brassEnv
                                rngState = rngState * 1664525 + 1013904223
                                val rawN = ((rngState ushr 16) and 0xFFFF) * (1f / 32768f) - 1f
                                lpChaseNoise = lpChaseNoise * 0.78f + rawN * 0.22f
                                val perc = lpChaseNoise * percEnv
                                val nosfShriek = if (nosfMix > 0.01f) {
                                    (fastSin01(587.33f * tf) * 0.12f + fastSin01(622.25f * tf) * 0.14f) * nosfTrem
                                } else 0f
                                chaseSample = (strings + kick1 + kick2 + brass + perc + nosfShriek) * chaseMix
                            }

                            val combined = (ambientSample * ambientDuck + chaseSample * 1.18f) * smoothGain
                            val softLimited = fastSoftClip(combined).coerceIn(-0.96f, 0.96f)
                            pcm[i] = (softLimited * Short.MAX_VALUE).toInt().toShort()
                        }
                        idx = end
                    }
                    sampleIndex += chunkSamples
                    val written = track.write(pcm, 0, chunkSamples)
                    if (written < 0) break
                }
            } catch (_: Throwable) {
                // Graceful no-op in headless JVM / Robolectric tests
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun playPcmStatic(pcm: ShortArray, volume: Float, rateMultiplier: Float = 1.0f) {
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
            if (rateMultiplier != 1.0f) {
                track.playbackRate = (sampleRate * rateMultiplier).toInt().coerceIn(sampleRate / 2, sampleRate * 2)
            }
            track.setVolume(volume)
            track.play()
            val durationMs = ((pcm.size * 1000L / sampleRate) / rateMultiplier).toLong() + 45L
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
            SoundEffect.PEBBLE_TOSS -> 0.24f
            SoundEffect.ESCAPE_CHIME -> 1.45f
            SoundEffect.FLOOR_CREAK -> 0.72f
            SoundEffect.GLASS_CRUNCH -> 0.48f
            SoundEffect.ITEM_LAND -> 0.36f
            SoundEffect.KEY_DROP -> 0.44f
            SoundEffect.METAL_DROP -> 0.48f
            SoundEffect.WOOD_DROP -> 0.32f
            SoundEffect.SAFE_UNLOCK -> 0.85f
            SoundEffect.MINECART_ROLL -> 1.10f
            SoundEffect.BLAST_EXPLOSION -> 1.65f
            SoundEffect.SCIENTIST_SHRIEK -> 0.88f
            SoundEffect.SCIENTIST_LAUGH -> 1.05f
            SoundEffect.SCIENTIST_BUBBLE -> 0.88f
            SoundEffect.GIANT_STOMP -> 0.34f
            SoundEffect.GIANT_GROAN -> 1.15f
            SoundEffect.GIANT_ROAR -> 1.25f
            SoundEffect.COOK_GRUNT -> 0.62f
            SoundEffect.COOK_CHOP -> 0.26f
            SoundEffect.COOK_ROAR -> 0.96f
            SoundEffect.NOSFERATU_LAUGH -> 1.18f
            SoundEffect.NOSFERATU_ROAR -> 1.10f
            SoundEffect.ASSISTANT_MUTTER -> 0.90f
            SoundEffect.SKELETON_CHATTER -> 0.64f
            SoundEffect.TRANQ_SHOOT -> 0.34f
            SoundEffect.TRANQ_RELOAD -> 0.44f
            SoundEffect.NOSFERATU_DASH -> 0.46f
            SoundEffect.ENEMY_COLLAPSE -> 0.62f
        }
        val count = (sampleRate * durationSec).toInt()
        val dry = FloatArray(count)
        var lpWarm = 0f
        var lpSoft = 0f

        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = 1f - (t / durationSec)
            val noise = rng.nextFloat() * 2f - 1f
            lpWarm = lpWarm * 0.86f + noise * 0.14f
            lpSoft = lpSoft * 0.92f + lpWarm * 0.08f

            dry[i] = when (effect) {
                SoundEffect.STEP_PLAYER -> {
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
                    val atk = (t / 0.012f).coerceIn(0f, 1f)
                    val hollow = sin(2f * PI.toFloat() * 72f * t) * exp(-t * 22f) * 0.42f
                    val oakTone = sin(2f * PI.toFloat() * 136f * t) * exp(-t * 34f) * 0.14f
                    val soleSoft = lpSoft * 0.30f * exp(-t * 28f)
                    (hollow + oakTone + soleSoft) * atk * 0.72f
                }
                SoundEffect.STEP_GRASS -> {
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val softBrush = lpWarm * 0.24f * swell
                    val earthThud = sin(2f * PI.toFloat() * 58f * t) * exp(-t * 24f) * (t / 0.015f).coerceIn(0f, 1f) * 0.28f
                    (softBrush + earthThud) * 0.76f
                }
                SoundEffect.STEP_NOSFERATU -> {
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
                    val slideEnv = sin(PI.toFloat() * (t / durationSec))
                    val woodGlide = (lpSoft * 0.42f + sin(2f * PI.toFloat() * (96f + t * 24f) * t) * 0.14f) * slideEnv
                    val woodStop = if (t > 0.33f) sin(2f * PI.toFloat() * 118f * (t - 0.33f)) * exp(-(t - 0.33f) * 26f) * 0.44f else 0f
                    woodGlide + woodStop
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
                    val pulse = 0.55f + 0.45f * sin(2f * PI.toFloat() * 9f * t)
                    val clack = sin(2f * PI.toFloat() * (360f + sin(t * 28f) * 75f) * t) * 0.22f
                    (lpWarm * 0.38f + clack) * pulse * env * 0.82f
                }
                SoundEffect.BAT_SCREECH -> {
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
                    val whoosh = lpSoft * 0.36f * sin(PI.toFloat() * (t / durationSec))
                    val flick = sin(2f * PI.toFloat() * (220f + t * 180f) * t) * exp(-t * 18f) * 0.24f
                    whoosh + flick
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
                    val crisp = lpWarm * 0.58f * exp(-t * 9f)
                    val tink = (sin(2f * PI.toFloat() * 880f * t) + sin(2f * PI.toFloat() * 1240f * t)) * 0.14f * exp(-t * 16f)
                    (crisp + tink) * 0.80f
                }
                SoundEffect.ITEM_LAND -> {
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val metal = sin(2f * PI.toFloat() * 275f * t) * exp(-t * 20f) * 0.38f
                    val harmonic = sin(2f * PI.toFloat() * 440f * t) * exp(-t * 28f) * 0.14f
                    val thud = sin(2f * PI.toFloat() * 84f * t) * exp(-t * 22f) * 0.54f
                    val settle = if (t > 0.13f) sin(2f * PI.toFloat() * 310f * (t - 0.13f)) * exp(-(t - 0.13f) * 26f) * 0.22f else 0f
                    (metal + harmonic + thud + settle + lpSoft * 0.24f * exp(-t * 22f)) * atk
                }
                SoundEffect.KEY_DROP -> {
                    // Crisp brass key metallic jingle + rapid secondary bounce clink!
                    val hit1 = (sin(2f * PI.toFloat() * 1120f * t) * 0.30f + sin(2f * PI.toFloat() * 1680f * t) * 0.22f + sin(2f * PI.toFloat() * 790f * t) * 0.24f) * exp(-t * 18f)
                    val t2 = (t - 0.11f).coerceAtLeast(0f)
                    val hit2 = if (t > 0.11f) (sin(2f * PI.toFloat() * 1290f * t2) * 0.24f + sin(2f * PI.toFloat() * 1890f * t2) * 0.16f) * exp(-t2 * 22f) else 0f
                    val t3 = (t - 0.23f).coerceAtLeast(0f)
                    val hit3 = if (t > 0.23f) sin(2f * PI.toFloat() * 1410f * t3) * exp(-t3 * 28f) * 0.16f else 0f
                    (hit1 + hit2 + hit3 + lpWarm * 0.14f * exp(-t * 24f)) * 0.90f
                }
                SoundEffect.METAL_DROP -> {
                    // Heavy steel/iron tool clang with resonant metallic body & heavy floor impact
                    val atk = (t / 0.006f).coerceIn(0f, 1f)
                    val clang = (sin(2f * PI.toFloat() * 215f * t) * 0.42f +
                        sin(2f * PI.toFloat() * 485f * t) * 0.28f +
                        sin(2f * PI.toFloat() * 820f * t) * 0.14f) * exp(-t * 11f)
                    val heavyThud = sin(2f * PI.toFloat() * 64f * t) * exp(-t * 16f) * 0.56f
                    val t2 = (t - 0.16f).coerceAtLeast(0f)
                    val rebound = if (t > 0.16f) sin(2f * PI.toFloat() * 340f * t2) * exp(-t2 * 18f) * 0.26f else 0f
                    (clang + heavyThud + rebound + lpWarm * 0.26f * exp(-t * 18f)) * atk
                }
                SoundEffect.WOOD_DROP -> {
                    // Hollow hardwood knock + wooden bounce clatter (for wooden tranq gun/darts)
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val knock1 = (sin(2f * PI.toFloat() * 155f * t) * 0.48f + sin(2f * PI.toFloat() * 320f * t) * 0.24f) * exp(-t * 22f)
                    val t2 = (t - 0.12f).coerceAtLeast(0f)
                    val knock2 = if (t > 0.12f) sin(2f * PI.toFloat() * 180f * t2) * exp(-t2 * 26f) * 0.30f else 0f
                    (knock1 + knock2 + lpSoft * 0.28f * exp(-t * 20f)) * atk
                }
                SoundEffect.SAFE_UNLOCK -> {
                    val tum1 = if (t < 0.25f) sin(2f * PI.toFloat() * 520f * t) * exp(-t * 26f) * 0.38f else 0f
                    val tum2 = if (t in 0.28f..0.52f) sin(2f * PI.toFloat() * 640f * (t - 0.28f)) * exp(-(t - 0.28f) * 26f) * 0.42f else 0f
                    val bolt = if (t > 0.54f) (sin(2f * PI.toFloat() * 145f * (t - 0.54f)) * 0.62f + lpWarm * 0.36f) * exp(-(t - 0.54f) * 10f) else 0f
                    tum1 + tum2 + bolt
                }
                SoundEffect.MINECART_ROLL -> {
                    val rumble = sin(2f * PI.toFloat() * (56f + sin(t * 9f) * 10f) * t) * 0.44f
                    val railClack = sin(2f * PI.toFloat() * 210f * t) * (0.16f + 0.14f * sin(2f * PI.toFloat() * 5.5f * t))
                    val grind = lpWarm * 0.42f
                    (rumble + railClack + grind) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.BLAST_EXPLOSION -> {
                    val subBoom = sin(2f * PI.toFloat() * (42f - t * 14f).coerceAtLeast(18f) * t) * exp(-t * 2.2f) * 0.78f
                    val shock = lpWarm * 0.72f * exp(-t * 2.6f)
                    val rockTumble = if (t > 0.35f) lpSoft * 0.48f * exp(-(t - 0.35f) * 2.8f) else 0f
                    (subBoom + shock + rockTumble).coerceIn(-0.92f, 0.92f)
                }
                SoundEffect.SCIENTIST_SHRIEK -> {
                    val cackle = sin(2f * PI.toFloat() * (340f + sin(t * 32f) * 85f - t * 90f) * t) * 0.36f
                    val hiss = lpWarm * 0.32f
                    (cackle + hiss) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.SCIENTIST_LAUGH -> {
                    // Manic staccato "he-he-he-ha!" scientist cackle
                    val burst = (0.5f + 0.5f * sin(2f * PI.toFloat() * 5.2f * t)).coerceIn(0f, 1f)
                    val pitch = 270f + sin(2f * PI.toFloat() * 5.2f * t) * 65f - t * 40f
                    val vocal = (sin(2f * PI.toFloat() * pitch * t) * 0.38f + sin(2f * PI.toFloat() * pitch * 2.1f * t) * 0.16f)
                    (vocal + lpWarm * 0.18f) * burst * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.SCIENTIST_BUBBLE -> {
                    // Chemical lab flask bubbling + fizzing liquid
                    val popPhase = (t * 8.5f) % 1f
                    val bubbleFreq = 260f + popPhase * 420f + sin(t * 17f) * 60f
                    val bubble = sin(2f * PI.toFloat() * bubbleFreq * t) * exp(-popPhase * 6f) * 0.36f
                    val fizz = lpWarm * 0.24f
                    (bubble + fizz) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.GIANT_STOMP -> {
                    val atk = (t / 0.012f).coerceIn(0f, 1f)
                    val bass = sin(2f * PI.toFloat() * 34f * t) * exp(-t * 9.5f) * 0.74f
                    val stone = sin(2f * PI.toFloat() * 64f * t) * exp(-t * 14f) * 0.36f
                    val grit = lpSoft * 0.30f * exp(-t * 13f)
                    (bass + stone + grit) * atk
                }
                SoundEffect.GIANT_GROAN -> {
                    // Deep subterranean hollow colossus groan
                    val f = 54f - t * 11f + sin(t * 12f) * 5f
                    val groan = sin(2f * PI.toFloat() * f * t) * 0.52f + sin(2f * PI.toFloat() * f * 2.0f * t) * 0.24f
                    val rasp = lpSoft * 0.34f
                    (groan + rasp) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.GIANT_ROAR -> {
                    // Earth-shaking blind mine monster roar!
                    val f = 76f - t * 24f + sin(t * 28f) * 14f
                    val sub = sin(2f * PI.toFloat() * 38f * t) * 0.44f
                    val growl = sin(2f * PI.toFloat() * f * t) * 0.42f + sin(2f * PI.toFloat() * (f * 2.4f) * t) * 0.20f
                    val breath = lpWarm * 0.46f
                    (sub + growl + breath) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.COOK_GRUNT -> {
                    val belly = sin(2f * PI.toFloat() * (98f - t * 28f + sin(t * 18f) * 8f) * t) * 0.46f
                    val breath = lpSoft * 0.28f
                    (belly + breath) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.COOK_CHOP -> {
                    // Heavy steel butcher cleaver slamming onto hardwood block!
                    val atk = (t / 0.005f).coerceIn(0f, 1f)
                    val woodBlock = sin(2f * PI.toFloat() * 124f * t) * exp(-t * 24f) * 0.58f
                    val steelRing = sin(2f * PI.toFloat() * 680f * t) * exp(-t * 32f) * 0.22f
                    val slice = lpWarm * 0.44f * exp(-t * 28f)
                    (woodBlock + steelRing + slice) * atk
                }
                SoundEffect.COOK_ROAR -> {
                    // Enraged heavy butcher shout/bellow
                    val f = 112f - t * 22f + sin(t * 24f) * 12f
                    val bellow = sin(2f * PI.toFloat() * f * t) * 0.46f + sin(2f * PI.toFloat() * f * 2.0f * t) * 0.22f
                    (bellow + lpWarm * 0.36f) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.NOSFERATU_LAUGH -> {
                    // Cold sinister aristocratic vampire chuckle ("heh... heh... heh...")
                    val pulse = (0.5f + 0.5f * sin(2f * PI.toFloat() * 3.4f * t)).coerceIn(0f, 1f)
                    val f = 92f - t * 14f + sin(t * 21f) * 10f
                    val throat = sin(2f * PI.toFloat() * f * t) * 0.44f + sin(2f * PI.toFloat() * f * 2.2f * t) * 0.16f
                    val hiss = lpWarm * 0.30f
                    (throat + hiss) * (0.35f + 0.65f * pulse) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.NOSFERATU_ROAR -> {
                    // Terrifying rasping demonic vampire shriek-roar when spotting or chasing!
                    val f = 148f - t * 44f + sin(t * 48f) * 24f
                    val shriek = sin(2f * PI.toFloat() * (f * 2.6f) * t) * 0.30f
                    val snarl = sin(2f * PI.toFloat() * f * t) * 0.44f
                    val sub = sin(2f * PI.toFloat() * 58f * t) * 0.32f
                    val hiss = lpWarm * 0.52f
                    (shriek + snarl + sub + hiss) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.ASSISTANT_MUTTER -> {
                    // Wheezing frail caretaker mutter in dark corridors
                    val syl = (0.55f + 0.45f * sin(2f * PI.toFloat() * 4.2f * t))
                    val f = 142f + sin(t * 14f) * 18f
                    val voice = sin(2f * PI.toFloat() * f * t) * 0.34f + lpSoft * 0.32f
                    voice * syl * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.SKELETON_CHATTER -> {
                    // Rapid eerie bone jaw clack-clack-clack
                    val step = (t * 14f) % 1f
                    val clack = (sin(2f * PI.toFloat() * 520f * t) * 0.34f + sin(2f * PI.toFloat() * 880f * t) * 0.18f + lpWarm * 0.34f) * exp(-step * 10f)
                    clack * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.TRANQ_SHOOT -> {
                    val airPop = lpWarm * 0.65f * exp(-t * 16f)
                    val spring = sin(2f * PI.toFloat() * (420f - t * 680f).coerceAtLeast(110f) * t) * exp(-t * 18f) * 0.50f
                    val thump = sin(2f * PI.toFloat() * 115f * t) * exp(-t * 22f) * 0.42f
                    (airPop + spring + thump).coerceIn(-0.92f, 0.92f)
                }
                SoundEffect.TRANQ_RELOAD -> {
                    val c1 = if (t < 0.16f) sin(2f * PI.toFloat() * 340f * t) * exp(-t * 28f) * 0.44f else 0f
                    val slide = if (t in 0.14f..0.34f) lpSoft * 0.32f else 0f
                    val latch = if (t > 0.30f) sin(2f * PI.toFloat() * 520f * (t - 0.30f)) * exp(-(t - 0.30f) * 26f) * 0.48f else 0f
                    c1 + slide + latch
                }
                SoundEffect.NOSFERATU_DASH -> {
                    val whoosh = lpWarm * 0.68f * sin(PI.toFloat() * (t / durationSec))
                    val snarl = sin(2f * PI.toFloat() * (145f + sin(t * 36f) * 28f) * t) * exp(-t * 4.5f) * 0.38f
                    (whoosh + snarl).coerceIn(-0.92f, 0.92f)
                }
                SoundEffect.ENEMY_COLLAPSE -> {
                    val drop = sin(2f * PI.toFloat() * 54f * t) * exp(-t * 9f) * 0.72f
                    val settle = if (t > 0.22f) sin(2f * PI.toFloat() * 42f * (t - 0.22f)) * exp(-(t - 0.22f) * 14f) * 0.42f else 0f
                    val cloth = lpSoft * 0.38f * exp(-t * 10f)
                    (drop + settle + cloth).coerceIn(-0.92f, 0.92f)
                }
            }
        }

        val isStep = effect == SoundEffect.STEP_PLAYER || effect == SoundEffect.STEP_WOOD ||
            effect == SoundEffect.STEP_GRASS || effect == SoundEffect.STEP_NOSFERATU ||
            effect == SoundEffect.GIANT_STOMP
        if (isStep) {
            var sLp = 0f
            for (i in 0 until count) {
                sLp = sLp * 0.72f + dry[i] * 0.28f
                dry[i] = sLp
            }
        }

        val reverbDelay = (sampleRate * 0.042f).toInt()
        val addReverb = !isStep
        val fadeInSamples = (sampleRate * 0.008f).toInt().coerceAtLeast(1)
        val fadeOutSamples = (sampleRate * 0.016f).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val echo = if (addReverb && i >= reverbDelay) dry[i - reverbDelay] * 0.24f else 0f
            val fadeIn = if (i < fadeInSamples) {
                0.5f - 0.5f * cos(PI.toFloat() * i / fadeInSamples)
            } else 1f
            val remain = count - 1 - i
            val fadeOut = if (remain < fadeOutSamples) {
                0.5f - 0.5f * cos(PI.toFloat() * remain / fadeOutSamples)
            } else 1f
            val mixed = ((dry[i] + echo) * fadeIn * fadeOut).coerceIn(-0.95f, 0.95f)
            out[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
