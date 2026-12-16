package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.example.R
import com.example.game.model.GameScreenMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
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
    STEP_ASSISTANT,
    STEP_COOK,
    STEP_SCIENTIST,
    STEP_SKELETON,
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
    NOSFERATU_SPOT_GROAN,
    ASSISTANT_MUTTER,
    SKELETON_CHATTER,
    TRANQ_SHOOT,
    TRANQ_RELOAD,
    NOSFERATU_DASH,
    ENEMY_COLLAPSE,
    CAR_ENGINE_ARRIVE,
    CAR_DOOR_SHUT,
    BOMB_TICK_FUSE,
    GIANT_SWALLOW,
    COOK_CLEAVER_STRIKE,
    GENIE_SUMMON,
    LAMP_PICKUP,
    SPIDER_SKITTER,
    SPIDER_HISS,
    GHOST_WAIL,
    KNIFE_SLASH,
    PLAYER_HURT,
    STAIR_DROP_THUD,
    MENU_CLICK,
    FOREST_OWL,
    DISC_INSERT
}

/**
 * Click-Free Unified Software-Mixed Procedural Gothic Horror Audio & Dynamic Music Engine.
 *
 * Architecture:
 * - ONE single persistent streaming AudioTrack (22050 Hz, MODE_STREAM, generous 4x DMA buffer)
 *   mixing both the multi-track dynamic gothic horror music AND up to 12 polyphonic SFX voices.
 * - Eliminates Android AudioFlinger per-SFX AudioTrack creation/stop/release hardware clicks & pops!
 * - Uses continuous phase accumulators + linearly interpolated sine wavetable + smooth attack/release
 *   envelopes + DC blocker + unified soft-clip limiter so ZERO sudden crackling, zipper noise, or
 *   chord-boundary pops can ever occur.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val clips = ConcurrentHashMap<SoundEffect, ShortArray>()
    private val lastPlayedMs = ConcurrentHashMap<SoundEffect, Long>()

    private class SfxVoice {
        @Volatile var active: Boolean = false
        var pcm: ShortArray = EMPTY_PCM
        var pos: Float = 0f
        var rate: Float = 1f
        var gain: Float = 0f
        var startedSeq: Long = 0L
    }

    private val voiceLock = Any()
    private val voices = Array(MAX_SFX_VOICES) { SfxVoice() }
    private var voiceSeq = 0L

    companion object {
        private const val MAX_SFX_VOICES = 12
        private val EMPTY_PCM = ShortArray(0)
        private const val SIN_TABLE_BITS = 11
        private const val SIN_TABLE_SIZE = 1 shl SIN_TABLE_BITS // 2048
        private const val SIN_TABLE_MASK = SIN_TABLE_SIZE - 1
        private val SIN_TABLE = FloatArray(SIN_TABLE_SIZE + 1) { i ->
            sin(2.0 * PI * i.toDouble() / SIN_TABLE_SIZE.toDouble()).toFloat()
        }

        // Linearly interpolated wavetable sine for phase in [0, 1) — zero quantization crackle!
        private fun fastSin01(phase01: Float): Float {
            val wrapped = phase01 - kotlin.math.floor(phase01)
            val scaled = wrapped * SIN_TABLE_SIZE
            val idx = scaled.toInt() and SIN_TABLE_MASK
            val frac = scaled - idx
            val a = SIN_TABLE[idx]
            return a + (SIN_TABLE[idx + 1] - a) * frac
        }

        private fun fastSoftClip(x: Float): Float {
            val ax = if (x < 0f) -x else x
            return x / (1f + ax * 0.72f)
        }
    }

    @Volatile
    var isMuted: Boolean = false

    @Volatile
    var musicEnabled: Boolean = false

    @Volatile
    var masterVolume: Float = 0.85f

    @Volatile
    var musicVolume: Float = 0.80f

    @Volatile
    var sfxVolume: Float = 0.92f

    private val discPlayerLock = Any()
    private var discPlayer: MediaPlayer? = null

    // Dynamic music state (lock-free volatile reads by streaming audio thread)
    // Starts in FIRST_LAUNCH_SETUP with musicEnabled=false so ZERO music plays before player confirms setup!
    @Volatile
    private var musicMode: GameScreenMode = GameScreenMode.FIRST_LAUNCH_SETUP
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

    private var audioStreamJob: Job? = null

    init {
        scope.launch {
            SoundEffect.entries.forEach { effect ->
                if (!released) {
                    clips[effect] = synthesize(effect)
                }
            }
        }
        startUnifiedAudioStream()
    }

    fun updateMusicState(
        mode: GameScreenMode,
        floor: Int,
        isChasing: Boolean,
        nosferatuChasing: Boolean,
        danger: Float
    ) {
        musicMode = mode
        musicFloor = floor.coerceIn(0, 5)
        musicChasing = isChasing
        musicNosferatuChasing = nosferatuChasing
        musicDanger = danger.coerceIn(0f, 1f)
    }

    /**
     * Plays the real bundled MP3 record disc tracks on the Third Floor Record Player.
     * Respects masterVolume, musicVolume, and isMuted, and is completely safe under JVM Robolectric tests.
     */
    fun playDiscTrack(context: Context, discNumber: Int) {
        play(SoundEffect.DISC_INSERT, 0.88f, minIntervalMs = 0L)
        if (released || isMuted || masterVolume <= 0.01f) return
        val resId = when (discNumber) {
            1 -> R.raw.disc_track_1
            2 -> R.raw.disc_track_2
            3 -> R.raw.disc_track_1
            else -> R.raw.disc_track_2
        }
        runCatching {
            synchronized(discPlayerLock) {
                discPlayer?.runCatching {
                    if (isPlaying) stop()
                    release()
                }
                discPlayer = null
                val mp = MediaPlayer.create(context.applicationContext, resId) ?: return
                val vol = (masterVolume * maxOf(musicVolume, 0.35f)).coerceIn(0.05f, 1.0f)
                mp.setVolume(vol, vol)
                mp.isLooping = false
                if (discNumber == 3 || discNumber == 4) {
                    runCatching {
                        val params = mp.playbackParams
                        params.pitch = if (discNumber == 3) 0.88f else 0.94f
                        params.speed = if (discNumber == 3) 0.92f else 0.96f
                        mp.playbackParams = params
                    }
                }
                mp.setOnCompletionListener { player ->
                    synchronized(discPlayerLock) {
                        if (discPlayer === player) discPlayer = null
                    }
                    player.runCatching { release() }
                }
                mp.start()
                discPlayer = mp
            }
        }
    }

    fun updateDiscVolume() {
        runCatching {
            synchronized(discPlayerLock) {
                val mp = discPlayer ?: return
                val vol = if (isMuted || masterVolume <= 0.01f) 0f
                else (masterVolume * maxOf(musicVolume, 0.25f)).coerceIn(0f, 1f)
                mp.setVolume(vol, vol)
            }
        }
    }

    fun stopDiscTrack() {
        runCatching {
            synchronized(discPlayerLock) {
                discPlayer?.runCatching {
                    if (isPlaying) stop()
                    release()
                }
                discPlayer = null
            }
        }
    }

    fun release() {
        released = true
        stopDiscTrack()
        audioStreamJob?.cancel()
        scope.cancel()
    }

    fun play(effect: SoundEffect, volume: Float = 0.85f, minIntervalMs: Long = 90L) {
        if (released || isMuted || masterVolume <= 0.01f || sfxVolume <= 0.01f) return
        val vol = (volume * masterVolume * sfxVolume).coerceIn(0.02f, 1.0f)
        val now = System.currentTimeMillis()
        val prev = lastPlayedMs[effect] ?: 0L
        if (now - prev < minIntervalMs) return
        lastPlayedMs[effect] = now

        val pcm = clips[effect] ?: return
        if (pcm.isEmpty()) return

        val varyPitch = effect == SoundEffect.STEP_PLAYER || effect == SoundEffect.STEP_WOOD ||
            effect == SoundEffect.STEP_GRASS || effect == SoundEffect.STEP_NOSFERATU ||
            effect == SoundEffect.STEP_ASSISTANT || effect == SoundEffect.STEP_COOK ||
            effect == SoundEffect.STEP_SCIENTIST || effect == SoundEffect.STEP_SKELETON ||
            effect == SoundEffect.GIANT_STOMP || effect == SoundEffect.ITEM_LAND ||
            effect == SoundEffect.KEY_DROP || effect == SoundEffect.METAL_DROP ||
            effect == SoundEffect.WOOD_DROP || effect == SoundEffect.COOK_CHOP ||
            effect == SoundEffect.SKELETON_CHATTER || effect == SoundEffect.DOOR_CREAK
        val rateMult = if (varyPitch) 0.94f + Random.nextFloat() * 0.12f else 1.0f

        synchronized(voiceLock) {
            var chosen: SfxVoice? = null
            var oldest: SfxVoice = voices[0]
            for (v in voices) {
                if (!v.active) {
                    chosen = v
                    break
                }
                if (v.startedSeq < oldest.startedSeq) oldest = v
            }
            val slot = chosen ?: oldest
            slot.pcm = pcm
            slot.pos = 0f
            slot.rate = rateMult
            slot.gain = vol
            slot.startedSeq = ++voiceSeq
            slot.active = true
        }
    }

    // =========================================================================
    // SINGLE UNIFIED STREAMING MIXER (PHASE-CONTINUOUS MUSIC + 12 SFX VOICES)
    // Zero AudioTrack churn, zero phase jumps, zero clipping, zero crackling!
    // =========================================================================
    private fun startUnifiedAudioStream() {
        audioStreamJob = scope.launch(Dispatchers.IO) {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) return@launch
                // 46ms mix chunk (1024 samples @ 22050Hz) into generous 4x hardware ring buffer -> ultra-low latency + ZERO underruns!
                val chunkSamples = 1024
                val bufferBytes = maxOf(minBuf * 4, chunkSamples * 8)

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
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()

                val pcm = ShortArray(chunkSamples)
                var sampleIndex = 0L
                var chaseMix = 0f
                var nosfMix = 0f
                var smoothGain = 0f
                var titleMix = 0f
                var f0Mix = 0f
                var f1Mix = 0f
                var f2Mix = 0f
                var endMix = 0f
                var failMix = 0f
                var lpChaseNoise = 0f
                var rngState = 19220304

                // Smooth DC-blocker filter state (prevents any sub-audible DC pop)
                var dcPrevIn = 0f
                var dcPrevOut = 0f

                // Continuous phase accumulators (0..1) — NEVER jump phase on chord/note changes!
                val titleChordPh = FloatArray(4)
                val titleChordCurFreq = floatArrayOf(73.42f, 146.83f, 174.61f, 220.00f)
                var titleArpPh = 0f
                var f0Cello1Ph = 0f
                var f0Cello2Ph = 0f
                var f0Cello3Ph = 0f
                var f0ChimePh = 0f
                var f1Pad1Ph = 0f
                var f1Pad2Ph = 0f
                var f1Pad3Ph = 0f
                var mbPh = 0f
                var mbHarmPh = 0f
                val kingsChordPh = FloatArray(4)
                val kingsChordCurFreq = floatArrayOf(65.41f, 130.81f, 155.56f, 196.00f)
                val endPh = FloatArray(4)
                val failPh = FloatArray(3)
                var chaseStrPh = 0f
                var kick1Ph = 0f
                var kick2Ph = 0f
                var brassPh = 0f
                var nosfPh1 = 0f
                var nosfPh2 = 0f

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

                val invSr = 1f / sampleRate
                val blockSize = 32
                val blockDt = blockSize * invSr
                val invBlock = 1f / blockSize
                val invShortMax = 1f / Short.MAX_VALUE

                // Previous-block envelopes for silky per-sample linear interpolation (zero zipper noise!)
                var prevTitlePianoEnv = 0f
                var prevF0ChimeEnv = 0f
                var prevMbEnv = 0f
                var prevBowEnv = 0f
                var prevKick1Env = 0f
                var prevKick2Env = 0f
                var prevBrassEnv = 0f
                var prevPercEnv = 0f
                var prevSmoothGain = 0f

                // Reusable snapshot of active SFX voices for current chunk (zero allocation!)
                val activeVoices = arrayOfNulls<SfxVoice>(MAX_SFX_VOICES)

                while (isActive && !released) {
                    val mutedNow = isMuted || masterVolume <= 0.01f
                    val mode = musicMode
                    val fl = musicFloor
                    val musicVolNow = musicVolume.coerceIn(0f, 1f)
                    val musicAllowed = !mutedNow && musicEnabled && musicVolNow > 0.01f && mode != GameScreenMode.FIRST_LAUNCH_SETUP
                    val chasing = musicAllowed && musicChasing && mode == GameScreenMode.PLAYING
                    val nosfChase = musicNosferatuChasing && chasing
                    val danger = if (mode == GameScreenMode.PLAYING) musicDanger else 0f
                    val baseVol = masterVolume * musicVolNow
                    val targetGain = if (!musicAllowed) 0f else when (mode) {
                        GameScreenMode.PAUSED -> baseVol * 0.14f
                        GameScreenMode.LOADING -> baseVol * 0.18f
                        GameScreenMode.INTRO, GameScreenMode.PART2_INTRO -> baseVol * 0.24f
                        GameScreenMode.DEATH_CUTSCENE -> baseVol * 0.28f
                        else -> baseVol * 0.36f
                    }

                    val wantTitle = if (musicAllowed && (mode == GameScreenMode.TITLE || mode == GameScreenMode.LOBBY || mode == GameScreenMode.INTRO)) 1f else 0f
                    val wantPlay = if (musicAllowed && (mode == GameScreenMode.PLAYING || mode == GameScreenMode.PAUSED || mode == GameScreenMode.DAY_TRANSITION || mode == GameScreenMode.PART2_INTRO)) 1f else 0f
                    val wantF0 = if (wantPlay > 0.5f && (fl == 0 || fl == 4)) 1f else 0f
                    val wantF1 = if (wantPlay > 0.5f && (fl == 1 || fl == 3)) 1f else 0f
                    val wantF2 = if (wantPlay > 0.5f && (fl == 2 || fl == 5 || mode == GameScreenMode.PART2_INTRO)) 1f else 0f
                    val wantEnd = if (musicAllowed && mode == GameScreenMode.ESCAPED) 1f else 0f
                    val wantFail = if (musicAllowed && (mode == GameScreenMode.GAME_OVER || mode == GameScreenMode.PART2_GAME_OVER || mode == GameScreenMode.CAPTURED || mode == GameScreenMode.DEATH_CUTSCENE)) 1f else 0f
                    val wantChase = if (chasing) 1f else 0f
                    val wantNosf = if (nosfChase) 1f else 0f

                    var activeVoiceCount = 0
                    synchronized(voiceLock) {
                        for (v in voices) {
                            if (v.active) {
                                activeVoices[activeVoiceCount++] = v
                            }
                        }
                    }

                    // If both music and SFX are silent, still feed clean zero PCM so AudioTrack never starves/pops!
                    if ((!musicAllowed && smoothGain < 0.0005f) && (mutedNow || activeVoiceCount == 0)) {
                        pcm.fill(0)
                        sampleIndex += chunkSamples
                        val written = track.write(pcm, 0, chunkSamples)
                        if (written < 0) break
                        continue
                    }

                    var idx = 0
                    while (idx < chunkSamples) {
                        val end = minOf(idx + blockSize, chunkSamples)
                        val tBlock = (sampleIndex + idx).toDouble() / sampleRate.toDouble()
                        val tfB = tBlock.toFloat()

                        chaseMix += (wantChase - chaseMix) * (if (wantChase > chaseMix) 2.25f else 0.38f) * blockDt
                        nosfMix += (wantNosf - nosfMix) * (if (wantNosf > nosfMix) 1.8f else 0.45f) * blockDt
                        titleMix += (wantTitle - titleMix) * 1.4f * blockDt
                        f0Mix += (wantF0 - f0Mix) * 1.1f * blockDt
                        f1Mix += (wantF1 - f1Mix) * 1.1f * blockDt
                        f2Mix += (wantF2 - f2Mix) * 1.1f * blockDt
                        endMix += (wantEnd - endMix) * 1.2f * blockDt
                        failMix += (wantFail - failMix) * 1.8f * blockDt
                        prevSmoothGain = smoothGain
                        smoothGain += (targetGain - smoothGain) * 4.5f * blockDt

                        // Smooth portamento glide on chord tones (ZERO pitch-jump click at chord boundaries!)
                        val titleChord = titleChords[((tBlock / 4.0).toInt()) % titleChords.size]
                        for (k in 0..3) {
                            titleChordCurFreq[k] += (titleChord[k] - titleChordCurFreq[k]) * (blockDt * 18f).coerceAtMost(1f)
                        }
                        val titleChordEnv = 0.72f + 0.28f * fastSin01(((tBlock % 4.0) / 8.0).toFloat())
                        val titleArpFreq = titleArp[((tBlock / 0.50).toInt()) % titleArp.size]
                        val titleArpT = (tBlock % 0.50).toFloat()
                        val titlePianoEnv = exp(-titleArpT * 4.4f) * (titleArpT / 0.020f).coerceIn(0f, 1f) * ((0.50f - titleArpT) / 0.020f).coerceIn(0f, 1f)

                        val f0Breath = 0.65f + 0.35f * fastSin01(0.14f * tfB)
                        val f0ChimeT = (tBlock % 5.5).toFloat()
                        val f0ChimeFreq = if (((tBlock / 5.5).toInt() and 1) == 0) 293.66f else 311.13f
                        val f0ChimeEnv = exp(-f0ChimeT * 1.4f) * (f0ChimeT / 0.030f).coerceIn(0f, 1f) * ((5.5f - f0ChimeT) / 0.040f).coerceIn(0f, 1f) * 0.12f

                        val f1Breath = 0.72f + 0.28f * fastSin01(0.18f * tfB)
                        val mbFreq = manorBox[((tBlock / 0.68).toInt()) % manorBox.size]
                        val mbLocal = (tBlock % 0.68).toFloat()
                        val mbEnv = if (mbFreq > 1f) {
                            exp(-mbLocal * 4.8f) * (mbLocal / 0.015f).coerceIn(0f, 1f) * ((0.68f - mbLocal) / 0.020f).coerceIn(0f, 1f)
                        } else 0f

                        val kingsChord = kingsChords[((tBlock / 4.8).toInt()) % kingsChords.size]
                        for (k in 0..3) {
                            kingsChordCurFreq[k] += (kingsChord[k] - kingsChordCurFreq[k]) * (blockDt * 14f).coerceAtMost(1f)
                        }
                        val kingsSwell = 0.68f + 0.32f * fastSin01(((tBlock % 4.8) / 9.6).toFloat())

                        val stepDur = 0.10135f
                        val oFreq = chaseOstinato[((tBlock / stepDur).toInt()) % chaseOstinato.size]
                        val stepT = (tBlock % stepDur).toFloat()
                        val bowEnv = exp(-stepT * 18f) * (stepT / 0.012f).coerceIn(0f, 1f) * ((stepDur - stepT) / 0.010f).coerceIn(0f, 1f)
                        val beatDur = stepDur * 4f
                        val beatT = (tBlock % beatDur).toFloat()
                        val kick1Freq = (72f - beatT * 110f).coerceAtLeast(36f)
                        val kick1Env = exp(-beatT * 14f) * (beatT / 0.008f).coerceIn(0f, 1f) * 0.60f
                        val offT = ((tBlock + stepDur * 1.5) % beatDur).toFloat()
                        val kick2Freq = (58f - offT * 80f).coerceAtLeast(34f)
                        val kick2Env = exp(-offT * 18f) * (offT / 0.008f).coerceIn(0f, 1f) * 0.30f
                        val barDur = stepDur * 8f
                        val barT = (tBlock % barDur).toFloat()
                        val brassEnv = exp(-barT * 3.4f) * (barT / 0.030f).coerceIn(0f, 1f) * ((barDur - barT) / 0.025f).coerceIn(0f, 1f)
                        val brassFreq = if (((tBlock / barDur).toInt() and 1) == 0) 73.42f else 77.78f
                        val percEnv = exp(-stepT * 26f) * (stepT / 0.006f).coerceIn(0f, 1f) * 0.17f
                        val nosfTrem = (0.65f + 0.35f * fastSin01(12f * tfB)) * nosfMix

                        val ambientDuck = 1f - chaseMix * 0.78f

                        val dTitlePiano = (titlePianoEnv - prevTitlePianoEnv) * invBlock
                        val dF0Chime = (f0ChimeEnv - prevF0ChimeEnv) * invBlock
                        val dMb = (mbEnv - prevMbEnv) * invBlock
                        val dBow = (bowEnv - prevBowEnv) * invBlock
                        val dKick1 = (kick1Env - prevKick1Env) * invBlock
                        val dKick2 = (kick2Env - prevKick2Env) * invBlock
                        val dBrass = (brassEnv - prevBrassEnv) * invBlock
                        val dPerc = (percEnv - prevPercEnv) * invBlock
                        val dGain = (smoothGain - prevSmoothGain) * invBlock

                        var sTitlePiano = prevTitlePianoEnv
                        var sF0Chime = prevF0ChimeEnv
                        var sMb = prevMbEnv
                        var sBow = prevBowEnv
                        var sKick1 = prevKick1Env
                        var sKick2 = prevKick2Env
                        var sBrass = prevBrassEnv
                        var sPerc = prevPercEnv
                        var sGain = prevSmoothGain

                        for (i in idx until end) {
                            sTitlePiano += dTitlePiano
                            sF0Chime += dF0Chime
                            sMb += dMb
                            sBow += dBow
                            sKick1 += dKick1
                            sKick2 += dKick2
                            sBrass += dBrass
                            sPerc += dPerc
                            sGain += dGain

                            var ambientSample = 0f

                            if (titleMix > 0.004f) {
                                var organ = 0f
                                for (k in 0..3) {
                                    var p = titleChordPh[k] + titleChordCurFreq[k] * invSr
                                    if (p >= 1f) p -= 1f
                                    titleChordPh[k] = p
                                    organ += fastSin01(p) * 0.20f + fastSin01(p * 2f) * 0.08f
                                }
                                titleArpPh += titleArpFreq * invSr
                                if (titleArpPh >= 1f) titleArpPh -= 1f
                                val piano = (fastSin01(titleArpPh) * 0.30f + fastSin01(titleArpPh * 2f) * 0.11f) * sTitlePiano
                                ambientSample += (organ * titleChordEnv + piano * 0.85f) * titleMix
                            }

                            if (f0Mix > 0.004f) {
                                f0Cello1Ph += 55.0f * invSr; if (f0Cello1Ph >= 1f) f0Cello1Ph -= 1f
                                f0Cello2Ph += 58.27f * invSr; if (f0Cello2Ph >= 1f) f0Cello2Ph -= 1f
                                f0Cello3Ph += 110.0f * invSr; if (f0Cello3Ph >= 1f) f0Cello3Ph -= 1f
                                f0ChimePh += f0ChimeFreq * invSr; if (f0ChimePh >= 1f) f0ChimePh -= 1f
                                val cello = (fastSin01(f0Cello1Ph) * 0.36f +
                                    fastSin01(f0Cello2Ph) * (0.14f + danger * 0.18f) +
                                    fastSin01(f0Cello3Ph) * 0.14f) * f0Breath
                                val chime = fastSin01(f0ChimePh) * sF0Chime
                                ambientSample += (cello + chime) * f0Mix
                            }

                            if (f1Mix > 0.004f) {
                                f1Pad1Ph += 73.42f * invSr; if (f1Pad1Ph >= 1f) f1Pad1Ph -= 1f
                                f1Pad2Ph += 110.0f * invSr; if (f1Pad2Ph >= 1f) f1Pad2Ph -= 1f
                                f1Pad3Ph += 146.83f * invSr; if (f1Pad3Ph >= 1f) f1Pad3Ph -= 1f
                                val pad = (fastSin01(f1Pad1Ph) * 0.24f +
                                    fastSin01(f1Pad2Ph) * 0.16f +
                                    fastSin01(f1Pad3Ph) * 0.10f) * f1Breath
                                val mb = if (sMb > 0.001f && mbFreq > 1f) {
                                    mbPh += mbFreq * invSr; if (mbPh >= 1f) mbPh -= 1f
                                    mbHarmPh += (mbFreq * 2.01f) * invSr; if (mbHarmPh >= 1f) mbHarmPh -= 1f
                                    (fastSin01(mbPh) * 0.17f + fastSin01(mbHarmPh) * 0.06f) * sMb
                                } else 0f
                                ambientSample += (pad + mb) * f1Mix
                            }

                            if (f2Mix > 0.004f) {
                                var cathedral = 0f
                                for (k in 0..3) {
                                    var p = kingsChordPh[k] + kingsChordCurFreq[k] * invSr
                                    if (p >= 1f) p -= 1f
                                    kingsChordPh[k] = p
                                    cathedral += fastSin01(p) * 0.17f + fastSin01(p * 1.5f) * 0.05f
                                }
                                ambientSample += cathedral * kingsSwell * f2Mix
                            }

                            if (endMix > 0.004f) {
                                endPh[0] += 146.83f * invSr; if (endPh[0] >= 1f) endPh[0] -= 1f
                                endPh[1] += 185.00f * invSr; if (endPh[1] >= 1f) endPh[1] -= 1f
                                endPh[2] += 220.00f * invSr; if (endPh[2] >= 1f) endPh[2] -= 1f
                                endPh[3] += 293.66f * invSr; if (endPh[3] >= 1f) endPh[3] -= 1f
                                val victory = fastSin01(endPh[0]) * 0.26f +
                                    fastSin01(endPh[1]) * 0.22f +
                                    fastSin01(endPh[2]) * 0.20f +
                                    fastSin01(endPh[3]) * 0.16f
                                ambientSample += victory * endMix
                            }

                            if (failMix > 0.004f) {
                                failPh[0] += 48.99f * invSr; if (failPh[0] >= 1f) failPh[0] -= 1f
                                failPh[1] += 51.91f * invSr; if (failPh[1] >= 1f) failPh[1] -= 1f
                                failPh[2] += 73.42f * invSr; if (failPh[2] >= 1f) failPh[2] -= 1f
                                val funeral = fastSin01(failPh[0]) * 0.42f +
                                    fastSin01(failPh[1]) * 0.24f +
                                    fastSin01(failPh[2]) * 0.18f
                                ambientSample += funeral * failMix
                            }

                            var chaseSample = 0f
                            if (chaseMix > 0.004f) {
                                chaseStrPh += oFreq * invSr; if (chaseStrPh >= 1f) chaseStrPh -= 1f
                                kick1Ph += kick1Freq * invSr; if (kick1Ph >= 1f) kick1Ph -= 1f
                                kick2Ph += kick2Freq * invSr; if (kick2Ph >= 1f) kick2Ph -= 1f
                                brassPh += brassFreq * invSr; if (brassPh >= 1f) brassPh -= 1f

                                val strings = (fastSin01(chaseStrPh) * 0.42f + fastSin01(chaseStrPh * 2f) * 0.26f + fastSin01(chaseStrPh * 3f) * 0.14f) * sBow
                                val kick1 = fastSin01(kick1Ph) * sKick1
                                val kick2 = fastSin01(kick2Ph) * sKick2
                                val brass = (fastSin01(brassPh) * 0.34f + fastSin01(brassPh * 2f) * 0.20f) * sBrass
                                rngState = rngState * 1664525 + 1013904223
                                val rawN = ((rngState ushr 16) and 0xFFFF) * (1f / 32768f) - 1f
                                lpChaseNoise = lpChaseNoise * 0.78f + rawN * 0.22f
                                val perc = lpChaseNoise * sPerc
                                val nosfShriek = if (nosfMix > 0.01f) {
                                    nosfPh1 += 587.33f * invSr; if (nosfPh1 >= 1f) nosfPh1 -= 1f
                                    nosfPh2 += 622.25f * invSr; if (nosfPh2 >= 1f) nosfPh2 -= 1f
                                    (fastSin01(nosfPh1) * 0.12f + fastSin01(nosfPh2) * 0.14f) * nosfTrem
                                } else 0f
                                chaseSample = (strings + kick1 + kick2 + brass + perc + nosfShriek) * chaseMix
                            }

                            // Mix polyphonic SFX voices with linear pitch interpolation (ZERO AudioTrack pops!)
                            var sfxSum = 0f
                            if (activeVoiceCount > 0 && !mutedNow) {
                                for (vIdx in 0 until activeVoiceCount) {
                                    val v = activeVoices[vIdx] ?: continue
                                    if (!v.active) continue
                                    val arr = v.pcm
                                    val p = v.pos
                                    val pi = p.toInt()
                                    if (pi >= arr.size - 1) {
                                        v.active = false
                                    } else {
                                        val frac = p - pi
                                        val a = arr[pi].toFloat()
                                        val b = arr[pi + 1].toFloat()
                                        sfxSum += (a + (b - a) * frac) * invShortMax * v.gain
                                        v.pos = p + v.rate
                                    }
                                }
                            }

                            val rawMix = (ambientSample * ambientDuck + chaseSample * 1.15f) * sGain + sfxSum * 0.88f
                            // Subtle DC-blocking high-pass filter (~14Hz) eliminates any DC offset click
                            val dcBlocked = rawMix - dcPrevIn + 0.996f * dcPrevOut
                            dcPrevIn = rawMix
                            dcPrevOut = dcBlocked
                            val softLimited = fastSoftClip(dcBlocked).coerceIn(-0.96f, 0.96f)
                            pcm[i] = (softLimited * Short.MAX_VALUE).toInt().toShort()
                        }

                        prevTitlePianoEnv = titlePianoEnv
                        prevF0ChimeEnv = f0ChimeEnv
                        prevMbEnv = mbEnv
                        prevBowEnv = bowEnv
                        prevKick1Env = kick1Env
                        prevKick2Env = kick2Env
                        prevBrassEnv = brassEnv
                        prevPercEnv = percEnv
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

    /** Lightweight 2-pole resonant bandpass filter (Chamberlin SVF) for acoustic wood/iron/vocal formants. */
    private class BandpassFilter(private val sr: Float) {
        private var low = 0f
        private var band = 0f
        fun process(input: Float, freqHz: Float, q: Float): Float {
            val f = (2f * sin(PI.toFloat() * (freqHz / sr).coerceIn(0.002f, 0.42f)))
            val damp = (1f / q.coerceAtLeast(0.6f)).coerceIn(0.08f, 1.8f)
            val high = input - low - damp * band
            band += f * high
            low += f * band
            return band
        }
    }

    internal fun synthesize(effect: SoundEffect): ShortArray {
        val rng = Random(effect.ordinal * 313 + 7)
        val durationSec = when (effect) {
            SoundEffect.STEP_PLAYER, SoundEffect.STEP_WOOD -> 0.17f
            SoundEffect.STEP_GRASS -> 0.21f
            SoundEffect.STEP_NOSFERATU -> 0.34f
            SoundEffect.STEP_ASSISTANT -> 0.26f
            SoundEffect.STEP_COOK -> 0.30f
            SoundEffect.STEP_SCIENTIST -> 0.19f
            SoundEffect.STEP_SKELETON -> 0.22f
            SoundEffect.KNOCK_DOOR -> 0.64f
            SoundEffect.DOOR_CREAK -> 1.12f
            SoundEffect.DOOR_SLAM -> 0.68f
            SoundEffect.DRAWER_OPEN -> 0.56f
            SoundEffect.CHEST_OPEN -> 0.78f
            SoundEffect.GRAMOPHONE_PLAY -> 2.30f
            SoundEffect.TRAIN_ESCAPE -> 2.15f
            SoundEffect.SHOVE_RESIST -> 0.40f
            SoundEffect.HEARTBEAT -> 0.68f
            SoundEffect.PICKUP -> 0.26f
            SoundEffect.EQUIP_TOOL -> 0.18f
            SoundEffect.LOCK_RATTLE -> 0.34f
            SoundEffect.SPARK_FUSE -> 0.48f
            SoundEffect.WIRE_CUT -> 0.26f
            SoundEffect.LEVER_CLUNK -> 0.44f
            SoundEffect.SKELETON_RATTLE -> 0.52f
            SoundEffect.BAT_SCREECH -> 0.54f
            SoundEffect.CHASE_STING -> 1.40f
            SoundEffect.NOSFERATU_HISS -> 0.96f
            SoundEffect.SERVANT_ALERT -> 0.76f
            SoundEffect.JUMPSCARE -> 1.15f
            SoundEffect.CAPTURE_GRAB -> 0.85f
            SoundEffect.WIND_GUST -> 3.00f
            SoundEffect.PEBBLE_TOSS -> 0.26f
            SoundEffect.ESCAPE_CHIME -> 1.45f
            SoundEffect.FLOOR_CREAK -> 0.74f
            SoundEffect.GLASS_CRUNCH -> 0.48f
            SoundEffect.ITEM_LAND -> 0.42f
            SoundEffect.KEY_DROP -> 0.52f
            SoundEffect.METAL_DROP -> 0.54f
            SoundEffect.WOOD_DROP -> 0.38f
            SoundEffect.SAFE_UNLOCK -> 0.88f
            SoundEffect.MINECART_ROLL -> 1.10f
            SoundEffect.BLAST_EXPLOSION -> 1.85f
            SoundEffect.SCIENTIST_SHRIEK -> 0.88f
            SoundEffect.SCIENTIST_LAUGH -> 1.05f
            SoundEffect.SCIENTIST_BUBBLE -> 0.88f
            SoundEffect.GIANT_STOMP -> 0.38f
            SoundEffect.GIANT_GROAN -> 1.18f
            SoundEffect.GIANT_ROAR -> 1.28f
            SoundEffect.COOK_GRUNT -> 0.66f
            SoundEffect.COOK_CHOP -> 0.28f
            SoundEffect.COOK_ROAR -> 0.98f
            SoundEffect.NOSFERATU_LAUGH -> 1.22f
            SoundEffect.NOSFERATU_ROAR -> 1.14f
            SoundEffect.NOSFERATU_SPOT_GROAN -> 1.72f
            SoundEffect.ASSISTANT_MUTTER -> 0.92f
            SoundEffect.SKELETON_CHATTER -> 0.64f
            SoundEffect.TRANQ_SHOOT -> 0.34f
            SoundEffect.TRANQ_RELOAD -> 0.46f
            SoundEffect.NOSFERATU_DASH -> 0.48f
            SoundEffect.ENEMY_COLLAPSE -> 0.64f
            SoundEffect.CAR_ENGINE_ARRIVE -> 2.75f
            SoundEffect.CAR_DOOR_SHUT -> 0.58f
            SoundEffect.BOMB_TICK_FUSE -> 1.45f
            SoundEffect.GIANT_SWALLOW -> 1.38f
            SoundEffect.COOK_CLEAVER_STRIKE -> 0.74f
            SoundEffect.GENIE_SUMMON -> 1.95f
            SoundEffect.LAMP_PICKUP -> 0.42f
            SoundEffect.SPIDER_SKITTER -> 0.24f
            SoundEffect.SPIDER_HISS -> 0.72f
            SoundEffect.GHOST_WAIL -> 1.18f
            SoundEffect.KNIFE_SLASH -> 0.30f
            SoundEffect.PLAYER_HURT -> 0.48f
            SoundEffect.STAIR_DROP_THUD -> 0.44f
            SoundEffect.MENU_CLICK -> 0.11f
            SoundEffect.FOREST_OWL -> 1.25f
            SoundEffect.DISC_INSERT -> 0.48f
        }
        val count = (sampleRate * durationSec).toInt()
        val dry = FloatArray(count)
        var lpWarm = 0f
        var lpSoft = 0f
        var lpSub = 0f
        var contPhase = 0f
        var contPhase2 = 0f
        val bp1 = BandpassFilter(sampleRate.toFloat())
        val bp2 = BandpassFilter(sampleRate.toFloat())
        val bp3 = BandpassFilter(sampleRate.toFloat())
        val twoPi = 2f * PI.toFloat()

        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = 1f - (t / durationSec)
            val noise = rng.nextFloat() * 2f - 1f
            lpWarm = lpWarm * 0.86f + noise * 0.14f
            lpSoft = lpSoft * 0.92f + lpWarm * 0.08f
            lpSub = lpSub * 0.965f + lpSoft * 0.035f

            dry[i] = when (effect) {
                SoundEffect.STEP_PLAYER -> {
                    val heelAtk = (t / 0.010f).coerceIn(0f, 1f)
                    val heelThud = sin(twoPi * 74f * t) * exp(-t * 28f) * heelAtk * 0.40f
                    val stoneTap = bp1.process(noise, 380f, 2.2f) * exp(-t * 42f) * heelAtk * 0.24f
                    val toeTime = (t - 0.048f).coerceAtLeast(0f)
                    val toeAtk = if (t > 0.048f) (toeTime / 0.012f).coerceIn(0f, 1f) else 0f
                    val toeSole = (sin(twoPi * 62f * toeTime) * 0.18f + bp2.process(noise, 240f, 1.8f) * 0.26f) * exp(-toeTime * 32f) * toeAtk
                    (heelThud + stoneTap + toeSole) * 0.78f
                }
                SoundEffect.STEP_WOOD -> {
                    val atk = (t / 0.010f).coerceIn(0f, 1f)
                    val hollow = sin(twoPi * 78f * t) * exp(-t * 20f) * 0.42f
                    val boardRes = bp1.process(noise, 210f, 3.6f) * exp(-t * 24f) * 0.36f
                    val soleSoft = bp2.process(noise, 520f, 1.8f) * exp(-t * 36f) * 0.14f
                    (hollow + boardRes + soleSoft) * atk * 0.78f
                }
                SoundEffect.STEP_GRASS -> {
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val grassBrush = bp1.process(noise, 1450f, 1.1f) * 0.20f * swell
                    val soil = bp2.process(noise, 260f, 1.5f) * 0.24f * swell
                    val earthThud = sin(twoPi * 56f * t) * exp(-t * 24f) * (t / 0.014f).coerceIn(0f, 1f) * 0.28f
                    (grassBrush + soil + earthThud) * 0.80f
                }
                SoundEffect.STEP_NOSFERATU -> {
                    // Heavy echoing aristocratic leather boots + subtle dark cloak swish
                    val atk = (t / 0.012f).coerceIn(0f, 1f)
                    val bootHeel = sin(twoPi * 52f * t) * exp(-t * 11f) * 0.56f
                    val subFloor = sin(twoPi * 31f * t) * exp(-t * 8.5f) * 0.38f
                    val hardLeather = bp1.process(noise, 290f, 3.0f) * exp(-t * 24f) * 0.30f
                    val cloakSwish = bp2.process(noise, 680f, 1.4f) * exp(-t * 9f) * 0.14f
                    (bootHeel + subFloor + hardLeather + cloakSwish) * atk * 0.92f
                }
                SoundEffect.STEP_ASSISTANT -> {
                    // Aged servant shuffling leather slippers on stone/wood + faint robe drag
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val shuffle = bp1.process(noise, 920f, 1.6f) * 0.24f * swell
                    val softHeel = sin(twoPi * 86f * t) * exp(-t * 26f) * (t / 0.012f).coerceIn(0f, 1f) * 0.32f
                    val drag = bp2.process(noise, 340f, 1.8f) * 0.20f * swell
                    (shuffle + softHeel + drag) * 0.86f
                }
                SoundEffect.STEP_COOK -> {
                    // Heavy stomping kitchen boots + faint wet sole squelch & cleaver weight
                    val atk = (t / 0.012f).coerceIn(0f, 1f)
                    val stomp = sin(twoPi * 46f * t) * exp(-t * 13f) * 0.62f
                    val tileSlap = bp1.process(noise, 260f, 2.2f) * exp(-t * 22f) * 0.34f
                    val weightShift = bp2.process(noise, 640f, 2.0f) * exp(-t * 18f) * 0.16f
                    (stomp + tileSlap + weightShift) * atk * 0.92f
                }
                SoundEffect.STEP_SCIENTIST -> {
                    // Brisk dress-shoe heel click on clinical lab tiles
                    val atk = (t / 0.006f).coerceIn(0f, 1f)
                    val tileClick = bp1.process(noise, 1180f, 3.8f) * exp(-t * 42f) * 0.38f
                    val heelBody = sin(twoPi * 112f * t) * exp(-t * 30f) * 0.36f
                    val coatRustle = bp2.process(noise, 540f, 1.4f) * exp(-t * 18f) * 0.14f
                    (tileClick + heelBody + coatRustle) * atk * 0.86f
                }
                SoundEffect.STEP_SKELETON -> {
                    // Brittle dry bone-on-stone clack + subtle hollow tibia rattle
                    val atk = (t / 0.005f).coerceIn(0f, 1f)
                    val boneClack = bp1.process(noise, 1480f, 5.2f) * exp(-t * 36f) * 0.42f
                    val boneMid = bp2.process(noise, 640f, 4.0f) * exp(-t * 28f) * 0.32f
                    val t2 = (t - 0.065f).coerceAtLeast(0f)
                    val jointClick = if (t > 0.065f) bp3.process(noise, 1920f, 5.5f) * exp(-t2 * 45f) * (t2 / 0.004f).coerceIn(0f, 1f) * 0.24f else 0f
                    (boneClack + boneMid + jointClick) * atk * 0.88f
                }
                SoundEffect.KNOCK_DOOR -> {
                    // Authentic 3-knuckle knock on heavy hollow oak manor door
                    fun knockHit(localT: Float, pitchScale: Float): Float {
                        if (localT < 0f || localT > 0.19f) return 0f
                        val a = (localT / 0.005f).coerceIn(0f, 1f)
                        val body = sin(twoPi * (114f * pitchScale) * localT) * exp(-localT * 24f) * 0.48f
                        val panel = sin(twoPi * (238f * pitchScale) * localT) * exp(-localT * 38f) * 0.22f
                        val knuckle = lpWarm * exp(-localT * 46f) * 0.34f
                        return (body + panel + knuckle) * a
                    }
                    val k1 = knockHit(t, 1.00f)
                    val k2 = knockHit(t - 0.20f, 0.96f)
                    val k3 = knockHit(t - 0.40f, 0.92f) * 0.85f
                    (k1 + k2 + k3) * 0.88f
                }
                SoundEffect.DOOR_CREAK -> {
                    // Realistic antique wooden palace door: iron latch click -> organic stick-slip rusty hinge groan -> oak body
                    val latchT = t
                    val latch = if (latchT < 0.09f) {
                        val la = (latchT / 0.004f).coerceIn(0f, 1f)
                        (bp3.process(noise, 1520f, 5.0f) * 0.32f + sin(twoPi * 260f * latchT) * 0.24f) * exp(-latchT * 42f) * la
                    } else 0f

                    val ht = (t - 0.06f).coerceAtLeast(0f)
                    val hDur = (durationSec - 0.08f).coerceAtLeast(0.1f)
                    val hEnv = if (t >= 0.06f && t <= durationSec - 0.02f) {
                        sin(PI.toFloat() * (ht / hDur)).coerceIn(0f, 1f)
                    } else 0f
                    // Irregular stick-slip creak impulse rate (42 Hz..78 Hz) filtered through wood & iron hinge formants!
                    val slipRate = 48f + 16f * sin(ht * 5.2f) + 12f * sin(ht * 13.7f) + ht * 18f
                    contPhase += slipRate / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    // Soft sawtooth stick-slip excitation (not harsh square)
                    val excitation = (contPhase * 2f - 1f) * 0.55f + lpWarm * 0.45f
                    val woodFormant = bp1.process(excitation, 215f + sin(ht * 4.5f) * 42f, 4.6f) * 0.58f
                    val ironFormant = bp2.process(excitation, 540f + sin(ht * 7.1f) * 85f, 5.4f) * 0.30f
                    val oakBody = sin(twoPi * 82f * ht) * 0.14f
                    val creak = (woodFormant + ironFormant + oakBody) * hEnv * 0.82f
                    latch + creak
                }
                SoundEffect.DOOR_SLAM -> {
                    // Heavy solid oak door slam with frame thud & iron latch bounce
                    val atk = (t / 0.006f).coerceIn(0f, 1f)
                    val subImpact = sin(twoPi * (54f - t * 24f).coerceAtLeast(30f) * t) * exp(-t * 10f) * 0.68f
                    val woodBody = bp1.process(noise, 185f, 2.8f) * exp(-t * 14f) * 0.64f
                    val frameSmack = bp2.process(noise, 640f, 2.2f) * exp(-t * 26f) * 0.32f
                    val tr = (t - 0.11f).coerceAtLeast(0f)
                    val latchSettle = if (t > 0.11f) bp3.process(noise, 1450f, 5.0f) * exp(-tr * 36f) * (tr / 0.004f).coerceIn(0f, 1f) * 0.22f else 0f
                    (subImpact + woodBody + frameSmack + latchSettle) * atk * 0.92f
                }
                SoundEffect.DRAWER_OPEN -> {
                    // Natural wooden drawer sliding on dry wood runners + muffled hollow stop knock
                    val slideEnv = sin(PI.toFloat() * (t / durationSec)).coerceIn(0f, 1f)
                    val frictionMod = 0.72f + 0.28f * sin(twoPi * 7.5f * t)
                    val runnerScrape = bp1.process(noise, 340f + t * 120f, 2.6f) * 0.48f * frictionMod * slideEnv
                    val hollowBox = bp2.process(noise, 145f, 3.2f) * 0.36f * slideEnv
                    val ts = (t - 0.38f).coerceAtLeast(0f)
                    val stopAtk = (ts / 0.006f).coerceIn(0f, 1f)
                    val woodStop = if (t > 0.38f) {
                        (sin(twoPi * 122f * ts) * 0.38f + bp3.process(noise, 280f, 2.4f) * 0.26f) * exp(-ts * 24f) * stopAtk
                    } else 0f
                    (runnerScrape + hollowBox + woodStop) * 0.86f
                }
                SoundEffect.CHEST_OPEN -> {
                    val lEnv = (t / 0.005f).coerceIn(0f, 1f) * ((0.11f - t) / 0.012f).coerceIn(0f, 1f)
                    val clasp = if (t < 0.11f) bp3.process(noise, 1680f, 6.0f) * exp(-t * 34f) * lEnv * 0.42f else 0f
                    val ht = (t - 0.08f).coerceAtLeast(0f)
                    val hEnv = if (t > 0.08f) sin(PI.toFloat() * (ht / (durationSec - 0.08f))).coerceIn(0f, 1f) else 0f
                    contPhase += (52f + ht * 22f) / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    val creakSrc = (contPhase * 2f - 1f) * 0.5f + lpWarm * 0.5f
                    val lidGroan = bp1.process(creakSrc, 195f + ht * 55f, 4.2f) * 0.48f + bp2.process(creakSrc, 460f, 3.8f) * 0.22f
                    clasp + lidGroan * hEnv * 0.82f
                }
                SoundEffect.GRAMOPHONE_PLAY -> {
                    val melodyFreq = when {
                        t < 0.55f -> 220.0f
                        t < 1.12f -> 261.63f
                        t < 1.68f -> 246.94f
                        else -> 196.0f
                    }
                    contPhase += twoPi * melodyFreq / sampleRate
                    val horn = sin(contPhase) * 0.38f + sin(contPhase * 1.5f) * 0.18f + sin(contPhase * 2f) * 0.08f
                    val crackle = lpSoft * 0.14f
                    (horn + crackle) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.TRAIN_ESCAPE -> {
                    val horn = sin(twoPi * 110f * t) * 0.32f +
                        sin(twoPi * 146.83f * t) * 0.26f +
                        sin(twoPi * 185f * t) * 0.18f
                    val chugPulse = 0.26f + 0.18f * sin(twoPi * 3.2f * t)
                    val steam = lpWarm * chugPulse
                    (horn * (0.4f + 0.6f * env) + steam) * sin(PI.toFloat() * (t / durationSec)).coerceAtLeast(0f) * 0.80f
                }
                SoundEffect.SHOVE_RESIST -> {
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val thud = sin(twoPi * 82f * t) * exp(-t * 15f)
                    val grunt = sin(twoPi * 135f * t) * exp(-t * 14f) * 0.26f
                    (thud * 0.68f + grunt + lpSoft * 0.45f * exp(-t * 18f)) * atk
                }
                SoundEffect.HEARTBEAT -> {
                    val lubEnv = (t / 0.014f).coerceIn(0f, 1f) * ((0.18f - t) / 0.025f).coerceIn(0f, 1f)
                    val lub = if (t < 0.18f) sin(twoPi * 44f * t) * exp(-t * 18f) * lubEnv else 0f
                    val td = (t - 0.22f).coerceAtLeast(0f)
                    val dubEnv = (td / 0.014f).coerceIn(0f, 1f) * ((0.48f - t) / 0.030f).coerceIn(0f, 1f)
                    val dub = if (t in 0.22f..0.48f) sin(twoPi * 38f * td) * exp(-td * 20f) * dubEnv else 0f
                    lub * 0.88f + dub * 0.74f
                }
                SoundEffect.PICKUP -> {
                    // Subtle tactile grab + soft cloth/pocket rustle (realistic, non-arcade)
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val grip = bp1.process(noise, 460f, 2.4f) * exp(-t * 20f) * 0.40f
                    val chime = (sin(twoPi * 380f * t) * 0.16f + sin(twoPi * 570f * t) * 0.10f) * exp(-t * 14f)
                    (grip + chime) * atk * 0.82f
                }
                SoundEffect.EQUIP_TOOL -> {
                    val atk = (t / 0.006f).coerceIn(0f, 1f)
                    val click = bp1.process(noise, 1100f, 4.0f) * exp(-t * 36f) * 0.34f
                    val leather = bp2.process(noise, 340f, 1.8f) * exp(-t * 22f) * 0.32f
                    (click + leather) * atk
                }
                SoundEffect.LOCK_RATTLE -> {
                    // Realistic locked iron door knob/handle double jiggle
                    fun jiggle(lt: Float, f1: Float): Float {
                        if (lt < 0f || lt > 0.14f) return 0f
                        val a = (lt / 0.004f).coerceIn(0f, 1f)
                        val clink = bp1.process(noise, f1, 6.2f) * exp(-lt * 34f) * 0.42f
                        val body = sin(twoPi * 168f * lt) * exp(-lt * 26f) * 0.34f
                        return (clink + body) * a
                    }
                    (jiggle(t, 1480f) + jiggle(t - 0.13f, 1320f) * 0.85f) * 0.88f
                }
                SoundEffect.SPARK_FUSE -> {
                    val atk = (t / 0.010f).coerceIn(0f, 1f)
                    val hum = sin(twoPi * 100f * t) * 0.26f
                    (hum + lpWarm * 0.38f * exp(-t * 4f)) * env * atk
                }
                SoundEffect.WIRE_CUT -> {
                    val atk = (t / 0.005f).coerceIn(0f, 1f)
                    val snip = bp1.process(noise, 2100f, 4.5f) * exp(-t * 32f) * 0.48f
                    val steel = sin(twoPi * 880f * t) * exp(-t * 36f) * 0.24f
                    (snip + steel) * atk
                }
                SoundEffect.LEVER_CLUNK -> {
                    val atk = (t / 0.006f).coerceIn(0f, 1f)
                    val clank = sin(twoPi * 148f * t) * exp(-t * 12f) * 0.56f
                    val iron = bp1.process(noise, 720f, 5.2f) * exp(-t * 18f) * 0.42f
                    (clank + iron) * atk
                }
                SoundEffect.SKELETON_RATTLE -> {
                    val pulse = 0.55f + 0.45f * sin(twoPi * 9f * t)
                    val clack = bp1.process(noise, 1320f + sin(t * 24f) * 240f, 4.8f) * 0.46f
                    val bone = bp2.process(noise, 540f, 3.6f) * 0.26f
                    (clack + bone) * pulse * sin(PI.toFloat() * (t / durationSec)) * 0.85f
                }
                SoundEffect.BAT_SCREECH -> {
                    val f = 940f - t * 420f + sin(t * 44f) * 110f
                    contPhase += twoPi * f / sampleRate
                    (sin(contPhase) * 0.24f + lpWarm * 0.22f) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.CHASE_STING -> {
                    val c1 = sin(twoPi * 65.4f * t)
                    val c2 = sin(twoPi * 69.3f * t)
                    val c3 = sin(twoPi * 98.0f * t)
                    val strings = sin(twoPi * (340f + t * 90f) * t) * 0.16f
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    (((c1 + c2 + c3) / 3f) * 0.64f + strings + lpSoft * 0.16f) * swell
                }
                SoundEffect.NOSFERATU_HISS -> {
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val breath = bp1.process(noise, 1280f - t * 320f, 1.8f) * 0.36f * swell
                    val snarl = sin(twoPi * (92f - t * 24f + sin(t * 32f) * 10f) * t) * 0.34f * swell
                    breath + snarl
                }
                SoundEffect.SERVANT_ALERT -> {
                    val rasp = sin(twoPi * (162f + sin(t * 26f) * 18f - t * 42f) * t) * 0.40f
                    val breath = bp1.process(noise, 780f, 2.4f) * 0.28f
                    (rasp + breath) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.JUMPSCARE -> {
                    val atk = (t / 0.010f).coerceIn(0f, 1f)
                    val screech = sin(twoPi * (240f - t * 95f + sin(t * 48f) * 24f) * t) * 0.38f
                    val subBoom = sin(twoPi * 48f * t) * exp(-t * 3.5f) * 0.56f
                    val shriek = bp1.process(noise, 940f, 2.0f) * 0.42f * exp(-t * 2.2f)
                    (screech + subBoom + shriek) * env * atk
                }
                SoundEffect.CAPTURE_GRAB -> {
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val thump = sin(twoPi * 64f * t) * exp(-t * 9f) * 0.68f
                    val clothGrab = bp1.process(noise, 480f, 1.8f) * 0.44f * exp(-t * 12f)
                    (thump + clothGrab) * atk
                }
                SoundEffect.WIND_GUST -> {
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val breeze = bp1.process(noise, 260f + sin(t * 1.8f) * 90f, 2.4f) * 0.34f
                    val howl = sin(twoPi * (134f + sin(t * 2.0f) * 22f) * t) * 0.08f
                    (breeze + howl) * swell
                }
                SoundEffect.PEBBLE_TOSS -> {
                    // Realistic airy throw whoosh (sweeping bandpass wind, ZERO synth beep!)
                    val swell = sin(PI.toFloat() * (t / durationSec)).coerceIn(0f, 1f)
                    val sweepFreq = (740f - t * 1850f).coerceAtLeast(220f)
                    val airWhoosh = bp1.process(noise, sweepFreq, 1.8f) * 0.54f * swell
                    val sleeve = bp2.process(noise, 360f, 1.4f) * 0.22f * swell
                    airWhoosh + sleeve
                }
                SoundEffect.ESCAPE_CHIME -> {
                    val note = when {
                        t < 0.40f -> 261.63f
                        t < 0.80f -> 329.63f
                        else -> 392.00f
                    }
                    contPhase += twoPi * note / sampleRate
                    val atk = (t / 0.015f).coerceIn(0f, 1f)
                    (sin(contPhase) * 0.40f + sin(contPhase * 0.5f) * 0.22f) * env * atk
                }
                SoundEffect.FLOOR_CREAK -> {
                    contPhase += (46f + t * 20f) / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    val src = (contPhase * 2f - 1f) * 0.55f + lpWarm * 0.45f
                    val board = bp1.process(src, 180f + sin(t * 8f) * 32f, 4.5f) * 0.52f
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    board * swell * 0.84f
                }
                SoundEffect.GLASS_CRUNCH -> {
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val crisp = bp1.process(noise, 2400f, 2.4f) * 0.48f * exp(-t * 10f)
                    val crunch = bp2.process(noise, 840f, 1.8f) * 0.34f * exp(-t * 12f)
                    (crisp + crunch) * atk * 0.82f
                }
                SoundEffect.ITEM_LAND -> {
                    // Realistic 3-bounce general object drop on stone/wood floor
                    fun bounce(lt: Float, amp: Float): Float {
                        if (lt < 0f) return 0f
                        val a = (lt / 0.004f).coerceIn(0f, 1f)
                        val thud = sin(twoPi * 92f * lt) * exp(-lt * 26f) * 0.44f
                        val clack = bp1.process(noise, 520f, 3.2f) * exp(-lt * 34f) * 0.36f
                        return (thud + clack) * a * amp
                    }
                    (bounce(t, 1.0f) + bounce(t - 0.14f, 0.46f) + bounce(t - 0.26f, 0.22f)) * 0.90f
                }
                SoundEffect.KEY_DROP -> {
                    // Realistic metal skeleton key bouncing on floor with crisp high steel partials
                    fun keyHit(lt: Float, amp: Float, pScale: Float): Float {
                        if (lt < 0f) return 0f
                        val a = (lt / 0.003f).coerceIn(0f, 1f)
                        val ring = (sin(twoPi * (1960f * pScale) * lt) * 0.24f +
                            sin(twoPi * (2890f * pScale) * lt) * 0.18f +
                            sin(twoPi * (4120f * pScale) * lt) * 0.11f) * exp(-lt * 19f)
                        val tap = bp1.process(noise, 1450f, 4.5f) * exp(-lt * 40f) * 0.22f
                        return (ring + tap) * a * amp
                    }
                    (keyHit(t, 1.0f, 1.0f) + keyHit(t - 0.12f, 0.56f, 1.06f) + keyHit(t - 0.24f, 0.30f, 0.98f) + keyHit(t - 0.34f, 0.16f, 1.12f)) * 0.88f
                }
                SoundEffect.METAL_DROP -> {
                    // Heavy metal tool (pliers/handle) landing & rebounding on hard stone floor
                    fun metalHit(lt: Float, amp: Float, pScale: Float): Float {
                        if (lt < 0f) return 0f
                        val a = (lt / 0.004f).coerceIn(0f, 1f)
                        val clang = (sin(twoPi * (295f * pScale) * lt) * 0.34f +
                            sin(twoPi * (685f * pScale) * lt) * 0.24f +
                            sin(twoPi * (1140f * pScale) * lt) * 0.14f) * exp(-lt * 13f)
                        val thud = sin(twoPi * 72f * lt) * exp(-lt * 20f) * 0.42f
                        val grit = bp1.process(noise, 940f, 3.8f) * exp(-lt * 26f) * 0.24f
                        return (clang + thud + grit) * a * amp
                    }
                    (metalHit(t, 1.0f, 1.0f) + metalHit(t - 0.16f, 0.50f, 1.08f) + metalHit(t - 0.31f, 0.24f, 0.95f)) * 0.90f
                }
                SoundEffect.WOOD_DROP -> {
                    // Realistic wooden object (tranq gun / dart) bouncing on floor
                    fun woodHit(lt: Float, amp: Float, pScale: Float): Float {
                        if (lt < 0f) return 0f
                        val a = (lt / 0.004f).coerceIn(0f, 1f)
                        val body = (sin(twoPi * (175f * pScale) * lt) * 0.42f + sin(twoPi * (365f * pScale) * lt) * 0.22f) * exp(-lt * 24f)
                        val knock = bp1.process(noise, 520f, 3.6f) * exp(-lt * 34f) * 0.30f
                        return (body + knock) * a * amp
                    }
                    (woodHit(t, 1.0f, 1.0f) + woodHit(t - 0.13f, 0.48f, 1.07f) + woodHit(t - 0.24f, 0.22f, 0.96f)) * 0.90f
                }
                SoundEffect.SAFE_UNLOCK -> {
                    val t1e = (t / 0.006f).coerceIn(0f, 1f) * ((0.24f - t) / 0.015f).coerceIn(0f, 1f)
                    val tum1 = if (t < 0.24f) bp1.process(noise, 1380f, 6.0f) * exp(-t * 28f) * t1e * 0.44f else 0f
                    val t2 = (t - 0.27f).coerceAtLeast(0f)
                    val t2e = (t2 / 0.006f).coerceIn(0f, 1f) * ((0.50f - t) / 0.015f).coerceIn(0f, 1f)
                    val tum2 = if (t in 0.27f..0.50f) bp2.process(noise, 1680f, 6.0f) * exp(-t2 * 28f) * t2e * 0.46f else 0f
                    val t3 = (t - 0.54f).coerceAtLeast(0f)
                    val t3e = (t3 / 0.006f).coerceIn(0f, 1f)
                    val bolt = if (t > 0.54f) (sin(twoPi * 135f * t3) * 0.56f + bp3.process(noise, 520f, 3.2f) * 0.38f) * exp(-t3 * 11f) * t3e else 0f
                    tum1 + tum2 + bolt
                }
                SoundEffect.MINECART_ROLL -> {
                    val rumble = sin(twoPi * (56f + sin(t * 9f) * 10f) * t) * 0.44f
                    val railClack = bp1.process(noise, 460f, 3.6f) * (0.30f + 0.20f * sin(twoPi * 5.5f * t))
                    val grind = bp2.process(noise, 180f, 2.2f) * 0.36f
                    (rumble + railClack + grind) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.BLAST_EXPLOSION -> {
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val subBoom = sin(twoPi * (44f - t * 14f).coerceAtLeast(18f) * t) * exp(-t * 2.0f) * 0.82f
                    val shock = bp1.process(noise, 240f, 1.2f) * 0.80f * exp(-t * 2.4f)
                    val crack = bp2.process(noise, 920f, 1.4f) * 0.44f * exp(-t * 5.5f)
                    val tr = (t - 0.35f).coerceAtLeast(0f)
                    val rockTumble = if (t > 0.35f) bp3.process(noise, 340f, 1.6f) * 0.48f * exp(-tr * 2.4f) * (tr / 0.020f).coerceIn(0f, 1f) else 0f
                    ((subBoom + shock + crack + rockTumble) * atk).coerceIn(-0.94f, 0.94f)
                }
                SoundEffect.SCIENTIST_SHRIEK -> {
                    val cackle = sin(twoPi * (340f + sin(t * 32f) * 85f - t * 90f) * t) * 0.36f
                    val hiss = bp1.process(noise, 1100f, 2.2f) * 0.28f
                    (cackle + hiss) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.SCIENTIST_LAUGH -> {
                    val burst = (0.5f + 0.5f * sin(twoPi * 5.2f * t)).coerceIn(0f, 1f)
                    val pitch = 250f + sin(twoPi * 5.2f * t) * 58f - t * 36f
                    contPhase += twoPi * pitch / sampleRate
                    val vocal = sin(contPhase) * 0.38f + sin(contPhase * 2.1f) * 0.16f
                    (vocal + bp1.process(noise, 820f, 2.4f) * 0.18f) * burst * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.SCIENTIST_BUBBLE -> {
                    val popPhase = (t * 8.5f) % 1f
                    val smoothPop = (popPhase / 0.08f).coerceIn(0f, 1f) * ((1f - popPhase) / 0.12f).coerceIn(0f, 1f)
                    val bubbleFreq = 260f + popPhase * 420f + sin(t * 17f) * 60f
                    contPhase += twoPi * bubbleFreq / sampleRate
                    val bubble = sin(contPhase) * exp(-popPhase * 5f) * smoothPop * 0.36f
                    val fizz = lpWarm * 0.22f
                    (bubble + fizz) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.GIANT_STOMP -> {
                    val atk = (t / 0.012f).coerceIn(0f, 1f)
                    val bass = sin(twoPi * 34f * t) * exp(-t * 9.0f) * 0.78f
                    val stone = sin(twoPi * 62f * t) * exp(-t * 13f) * 0.38f
                    val gravel = bp1.process(noise, 320f, 1.6f) * 0.36f * exp(-t * 12f)
                    (bass + stone + gravel) * atk
                }
                SoundEffect.GIANT_GROAN -> {
                    val f = 52f - t * 10f + sin(t * 10f) * 4f
                    contPhase += twoPi * f / sampleRate
                    val groan = sin(contPhase) * 0.52f + sin(contPhase * 2.0f) * 0.24f
                    val rasp = bp1.process(noise, 210f, 2.4f) * 0.32f
                    (groan + rasp) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.GIANT_ROAR -> {
                    val f = 74f - t * 22f + sin(t * 26f) * 12f
                    contPhase += twoPi * f / sampleRate
                    val sub = sin(twoPi * 38f * t) * 0.44f
                    val growl = sin(contPhase) * 0.42f + sin(contPhase * 2.2f) * 0.20f
                    val breath = bp1.process(noise, 360f, 2.0f) * 0.44f
                    (sub + growl + breath) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.COOK_GRUNT -> {
                    val f = 94f - t * 24f + sin(t * 16f) * 7f
                    contPhase += twoPi * f / sampleRate
                    val belly = sin(contPhase) * 0.46f + sin(contPhase * 2f) * 0.16f
                    val breath = bp1.process(noise, 340f, 2.0f) * 0.26f
                    (belly + breath) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.COOK_CHOP -> {
                    val atk = (t / 0.005f).coerceIn(0f, 1f)
                    val woodBlock = sin(twoPi * 126f * t) * exp(-t * 24f) * 0.56f
                    val steelRing = bp1.process(noise, 1420f, 5.0f) * exp(-t * 32f) * 0.32f
                    val thwack = bp2.process(noise, 360f, 2.2f) * exp(-t * 26f) * 0.38f
                    (woodBlock + steelRing + thwack) * atk
                }
                SoundEffect.COOK_ROAR -> {
                    val f = 108f - t * 22f + sin(t * 22f) * 11f
                    contPhase += twoPi * f / sampleRate
                    val bellow = sin(contPhase) * 0.46f + sin(contPhase * 2.0f) * 0.22f
                    (bellow + bp1.process(noise, 460f, 2.0f) * 0.34f) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.NOSFERATU_LAUGH -> {
                    val pulse = (0.5f + 0.5f * sin(twoPi * 3.4f * t)).coerceIn(0f, 1f)
                    val f = 88f - t * 14f + sin(t * 19f) * 8f
                    contPhase += twoPi * f / sampleRate
                    val throat = sin(contPhase) * 0.44f + sin(contPhase * 2.1f) * 0.16f
                    val hiss = bp1.process(noise, 480f, 2.2f) * 0.26f
                    (throat + hiss) * (0.35f + 0.65f * pulse) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.NOSFERATU_ROAR -> {
                    val f = 132f - t * 38f + sin(t * 36f) * 18f
                    contPhase += twoPi * f / sampleRate
                    val snarl = sin(contPhase) * 0.46f + sin(contPhase * 2.0f) * 0.24f
                    val sub = sin(twoPi * 54f * t) * 0.36f
                    val breath = bp1.process(noise, 420f, 2.2f) * 0.42f
                    (snarl + sub + breath) * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.NOSFERATU_SPOT_GROAN -> {
                    // Signature sinister low-frequency vocal groan: "وهياااااا..." (deep dark baritone, quiet & eerie!)
                    // Stage 1 (0.00-0.28s): rounded "و" /w-u:/ (F1~300, F2~640)
                    // Stage 2 (0.28-0.50s): breathy aspirated "هـ" /h/ transition
                    // Stage 3 (0.50-1.72s): dark sustained "يـااااا" /i:->a:/ (F1 290->540, F2 1280->880) at ~64-78 Hz!
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val f0 = when {
                        t < 0.30f -> 78f - t * 18f
                        t < 0.55f -> 73f + (t - 0.30f) * 28f
                        else -> (80f - (t - 0.55f) * 14f).coerceAtLeast(58f)
                    } + sin(twoPi * 3.8f * t) * 2.2f

                    contPhase += f0 / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    // Warm glottal pulse (rich in low harmonics, smooth roll-off)
                    val glottal = sin(twoPi * contPhase) * 0.52f +
                        sin(twoPi * contPhase * 2f) * 0.34f +
                        sin(twoPi * contPhase * 3f) * 0.22f +
                        sin(twoPi * contPhase * 4f) * 0.14f +
                        sin(twoPi * contPhase * 5f) * 0.08f
                    // Subtle vocal fry / dark rasp
                    val rasp = lpSub * 0.55f
                    // Breathy "هـ" aspiration peaks around t=0.35s and stays subtly shadowed throughout
                    val hBurst = exp(-((t - 0.34f) * (t - 0.34f)) / 0.018f)
                    val breathSrc = lpWarm * (0.28f + hBurst * 0.65f)
                    val source = glottal * (1f - hBurst * 0.35f) + breathSrc + rasp

                    val form1 = when {
                        t < 0.30f -> 290f
                        t < 0.56f -> 290f + ((t - 0.30f) / 0.26f) * 70f
                        else -> 360f + ((t - 0.56f) / (durationSec - 0.56f)).coerceIn(0f, 1f) * 190f
                    }
                    val form2 = when {
                        t < 0.30f -> 620f
                        t < 0.56f -> 620f + ((t - 0.30f) / 0.26f) * 580f
                        else -> 1200f - ((t - 0.56f) / (durationSec - 0.56f)).coerceIn(0f, 1f) * 340f
                    }
                    val v1 = bp1.process(source, form1, 4.2f) * 0.64f
                    val v2 = bp2.process(source, form2, 4.6f) * 0.26f
                    val chest = sin(twoPi * contPhase) * 0.24f
                    val swell = (t / 0.14f).coerceIn(0f, 1f) * ((1f - u) / 0.28f).coerceIn(0f, 1f)
                    // Intentionally low-volume ominous rumble (user requested low frequency + low voice!)
                    (v1 + v2 + chest) * swell * 0.72f
                }
                SoundEffect.ASSISTANT_MUTTER -> {
                    val syl = (0.55f + 0.45f * sin(twoPi * 4.2f * t))
                    val f = 138f + sin(t * 14f) * 16f
                    contPhase += twoPi * f / sampleRate
                    val voice = sin(contPhase) * 0.34f + bp1.process(noise, 540f, 2.8f) * 0.28f
                    voice * syl * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.SKELETON_CHATTER -> {
                    val step = (t * 14f) % 1f
                    val smoothStep = (step / 0.10f).coerceIn(0f, 1f) * ((1f - step) / 0.12f).coerceIn(0f, 1f)
                    val clack = (bp1.process(noise, 1480f, 5.2f) * 0.42f + bp2.process(noise, 680f, 4.2f) * 0.28f) * exp(-step * 9f) * smoothStep
                    clack * sin(PI.toFloat() * (t / durationSec))
                }
                SoundEffect.TRANQ_SHOOT -> {
                    val atk = (t / 0.006f).coerceIn(0f, 1f)
                    val airPop = bp1.process(noise, 780f, 1.8f) * 0.62f * exp(-t * 16f)
                    val spring = sin(twoPi * (420f - t * 680f).coerceAtLeast(110f) * t) * exp(-t * 18f) * 0.44f
                    val thump = sin(twoPi * 115f * t) * exp(-t * 22f) * 0.42f
                    ((airPop + spring + thump) * atk).coerceIn(-0.92f, 0.92f)
                }
                SoundEffect.TRANQ_RELOAD -> {
                    val c1e = (t / 0.006f).coerceIn(0f, 1f) * ((0.16f - t) / 0.015f).coerceIn(0f, 1f)
                    val c1 = if (t < 0.16f) bp1.process(noise, 1280f, 5.0f) * exp(-t * 28f) * c1e * 0.44f else 0f
                    val sEnv = ((t - 0.14f) / 0.020f).coerceIn(0f, 1f) * ((0.34f - t) / 0.020f).coerceIn(0f, 1f)
                    val slide = if (t in 0.14f..0.34f) bp2.process(noise, 480f, 2.2f) * 0.34f * sEnv else 0f
                    val tl = (t - 0.30f).coerceAtLeast(0f)
                    val latch = if (t > 0.30f) bp3.process(noise, 1620f, 5.4f) * exp(-tl * 26f) * (tl / 0.006f).coerceIn(0f, 1f) * 0.48f else 0f
                    c1 + slide + latch
                }
                SoundEffect.NOSFERATU_DASH -> {
                    val whoosh = bp1.process(noise, 440f + sin(t * 9f) * 120f, 1.5f) * 0.64f * sin(PI.toFloat() * (t / durationSec))
                    val snarl = sin(twoPi * (128f + sin(t * 28f) * 22f) * t) * exp(-t * 4.5f) * (t / 0.012f).coerceIn(0f, 1f) * 0.34f
                    (whoosh + snarl).coerceIn(-0.92f, 0.92f)
                }
                SoundEffect.ENEMY_COLLAPSE -> {
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val drop = sin(twoPi * 54f * t) * exp(-t * 9f) * 0.72f
                    val ts = (t - 0.22f).coerceAtLeast(0f)
                    val settle = if (t > 0.22f) sin(twoPi * 42f * ts) * exp(-ts * 14f) * (ts / 0.010f).coerceIn(0f, 1f) * 0.42f else 0f
                    val cloth = bp1.process(noise, 340f, 1.6f) * 0.38f * exp(-t * 10f)
                    ((drop + settle + cloth) * atk).coerceIn(-0.92f, 0.92f)
                }
                SoundEffect.CAR_ENGINE_ARRIVE -> {
                    // Vintage night delivery car engine cruising then braking on gravel to idle & engine off
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val rpmFreq = when {
                        u < 0.55f -> 48f - u * 10f
                        u < 0.85f -> 42.5f - (u - 0.55f) * 48f
                        else -> (28f - (u - 0.85f) * 90f).coerceAtLeast(14f)
                    }
                    contPhase += rpmFreq / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    contPhase2 += (rpmFreq * 2f) / sampleRate
                    if (contPhase2 >= 1f) contPhase2 -= 1f
                    val motor = (sin(twoPi * contPhase) * 0.44f + sin(twoPi * contPhase2) * 0.28f + sin(twoPi * contPhase * 3f) * 0.14f)
                    val gravelBrake = if (u in 0.48f..0.84f) {
                        val bEnv = sin(PI.toFloat() * ((u - 0.48f) / 0.36f))
                        bp1.process(noise, 680f, 1.6f) * 0.32f * bEnv
                    } else 0f
                    val roadHum = bp2.process(noise, 140f, 1.8f) * 0.24f * (1f - u * 0.7f)
                    val fade = (t / 0.12f).coerceIn(0f, 1f) * ((1f - u) / 0.14f).coerceIn(0f, 1f)
                    (motor * 0.65f + gravelBrake + roadHum) * fade * 0.85f
                }
                SoundEffect.CAR_DOOR_SHUT -> {
                    // Heavy steel car door latch click + muffled cabin bass thump
                    val atk = (t / 0.005f).coerceIn(0f, 1f)
                    val latchClick = bp1.process(noise, 1720f, 5.0f) * exp(-t * 48f) * 0.38f
                    val t2 = (t - 0.045f).coerceAtLeast(0f)
                    val thump = if (t > 0.045f) {
                        val a2 = (t2 / 0.006f).coerceIn(0f, 1f)
                        (sin(twoPi * 62f * t2) * 0.66f + bp2.process(noise, 210f, 2.2f) * 0.44f) * exp(-t2 * 16f) * a2
                    } else 0f
                    (latchClick + thump) * atk * 0.90f
                }
                SoundEffect.BOMB_TICK_FUSE -> {
                    // Accelerating ominous mechanical ticks + sizzling burning fuse hiss
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val tickHz = 3.2f + u * 6.5f
                    contPhase += tickHz / sampleRate
                    val tickFrac = contPhase - kotlin.math.floor(contPhase)
                    val tick = if (tickFrac < 0.08f) {
                        val lt = tickFrac / tickHz
                        (sin(twoPi * 1620f * lt) * 0.28f + bp1.process(noise, 2200f, 6.0f) * 0.36f) * exp(-lt * 65f)
                    } else 0f
                    val fuseHiss = bp2.process(noise, 2800f + sin(t * 21f) * 600f, 1.5f) * (0.20f + u * 0.22f)
                    val swell = (t / 0.08f).coerceIn(0f, 1f) * ((1f - u) / 0.08f).coerceIn(0f, 1f)
                    (tick + fuseHiss) * swell * 0.88f
                }
                SoundEffect.GIANT_SWALLOW -> {
                    // Cavernous low monster inhale/roar -> heavy jaw snap -> deep gullet rumble
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val roar = sin(twoPi * (56f - u * 22f) * t) * 0.56f * sin(PI.toFloat() * u)
                    val jawT = (t - 0.52f).coerceAtLeast(0f)
                    val jawSnap = if (t > 0.52f) {
                        val ja = (jawT / 0.005f).coerceIn(0f, 1f)
                        (sin(twoPi * 78f * jawT) * 0.55f + bp1.process(noise, 540f, 2.6f) * 0.52f) * exp(-jawT * 14f) * ja
                    } else 0f
                    val gulp = bp2.process(noise, 220f + sin(t * 9f) * 55f, 2.4f) * 0.40f * sin(PI.toFloat() * u)
                    (roar + jawSnap + gulp) * 0.90f
                }
                SoundEffect.COOK_CLEAVER_STRIKE -> {
                    // Sharp steel air slash (0..0.28s) -> heavy cleaver butcher-block strike (0.28s+)
                    val slashEnv = if (t < 0.30f) sin(PI.toFloat() * (t / 0.30f)) else 0f
                    val slash = bp1.process(noise, 1100f + t * 1800f, 2.4f) * 0.44f * slashEnv
                    val ts = (t - 0.28f).coerceAtLeast(0f)
                    val strike = if (t >= 0.28f) {
                        val sa = (ts / 0.004f).coerceIn(0f, 1f)
                        val blockThud = sin(twoPi * 96f * ts) * exp(-ts * 14f) * 0.66f
                        val steelRing = (sin(twoPi * 1380f * ts) * 0.24f + bp2.process(noise, 1850f, 5.2f) * 0.38f) * exp(-ts * 18f)
                        (blockThud + steelRing) * sa
                    } else 0f
                    (slash + strike) * 0.92f
                }
                SoundEffect.GENIE_SUMMON -> {
                    // Mystical swirling ethereal shimmer + warm golden lantern resonance
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val swell = sin(PI.toFloat() * u)
                    val sweep = 240f + u * 340f + sin(t * 14f) * 28f
                    contPhase += twoPi * sweep / sampleRate
                    val shimmer = (sin(contPhase) * 0.32f + sin(contPhase * 1.5f) * 0.22f + sin(contPhase * 2.0f) * 0.14f)
                    val swirlWind = bp1.process(noise, 520f + u * 900f, 2.8f) * 0.30f
                    val chime = (sin(twoPi * 523.25f * t) * 0.16f + sin(twoPi * 659.25f * t) * 0.14f + sin(twoPi * 783.99f * t) * 0.12f) * exp(-t * 1.1f)
                    (shimmer + swirlWind + chime) * swell * 0.90f
                }
                SoundEffect.LAMP_PICKUP -> {
                    // Warm brass bell + mystical sparkle chime
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val bell = (sin(twoPi * 587.33f * t) * 0.34f + sin(twoPi * 880f * t) * 0.24f + sin(twoPi * 1174.66f * t) * 0.16f) * exp(-t * 7.5f)
                    val clink = bp1.process(noise, 1850f, 5.2f) * exp(-t * 24f) * 0.22f
                    (bell + clink) * atk * 0.88f
                }
                SoundEffect.SPIDER_SKITTER -> {
                    // Rapid chitinous multi-leg clicks
                    val pulse = (t * 28f) % 1f
                    val click = bp1.process(noise, 1750f + sin(t * 42f) * 320f, 4.8f) * exp(-pulse * 12f) * 0.44f
                    val scrape = bp2.process(noise, 680f, 2.2f) * 0.22f
                    (click + scrape) * sin(PI.toFloat() * (t / durationSec)) * 0.86f
                }
                SoundEffect.SPIDER_HISS -> {
                    // Menacing insectoid chittering hiss
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val hiss = bp1.process(noise, 2100f - t * 650f, 2.2f) * 0.46f
                    val chitter = bp2.process(noise, 940f, 4.5f) * (0.5f + 0.5f * sin(twoPi * 26f * t)) * 0.34f
                    (hiss + chitter) * swell * 0.88f
                }
                SoundEffect.GHOST_WAIL -> {
                    // Spectral hollow haunting wail with eerie vibrato
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val pitch = 390f - u * 165f + sin(t * 19f) * 26f
                    contPhase += twoPi * pitch / sampleRate
                    val voice = (sin(contPhase) * 0.36f + sin(contPhase * 2.02f) * 0.18f)
                    val mist = bp1.process(noise, 920f + sin(t * 7f) * 180f, 2.6f) * 0.30f
                    (voice + mist) * sin(PI.toFloat() * u) * 0.88f
                }
                SoundEffect.KNIFE_SLASH -> {
                    // Crisp fast blade whoosh + metallic glint
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val whoosh = bp1.process(noise, 1400f - t * 2400f, 2.0f) * 0.58f * swell
                    val steel = sin(twoPi * (1620f - t * 1400f).coerceAtLeast(620f) * t) * exp(-t * 14f) * 0.26f
                    (whoosh + steel) * 0.92f
                }
                SoundEffect.PLAYER_HURT -> {
                    // Visceral impact thud + sharp gasp
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val thud = sin(twoPi * 68f * t) * exp(-t * 11f) * 0.68f
                    val sting = bp1.process(noise, 620f, 2.2f) * exp(-t * 9f) * 0.46f
                    (thud + sting) * atk * 0.92f
                }
                SoundEffect.STAIR_DROP_THUD -> {
                    // Heavy landing boots on stone/wooden steps
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val sub = sin(twoPi * 48f * t) * exp(-t * 10f) * 0.72f
                    val impact = bp1.process(noise, 240f, 2.4f) * exp(-t * 15f) * 0.52f
                    val grit = bp2.process(noise, 780f, 2.0f) * exp(-t * 18f) * 0.24f
                    (sub + impact + grit) * atk * 0.92f
                }
                SoundEffect.MENU_CLICK -> {
                    val atk = (t / 0.004f).coerceIn(0f, 1f)
                    val tick = sin(twoPi * 520f * t) * exp(-t * 36f) * 0.36f
                    val crisp = bp1.process(noise, 1420f, 4.8f) * exp(-t * 44f) * 0.28f
                    (tick + crisp) * atk * 0.75f
                }
                SoundEffect.FOREST_OWL -> {
                    // Distant nocturnal dark forest hoot
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val h1 = if (t < 0.34f) sin(twoPi * 365f * t) * sin(PI.toFloat() * (t / 0.34f)) * 0.34f else 0f
                    val t2 = (t - 0.44f).coerceAtLeast(0f)
                    val h2 = if (t > 0.44f) sin(twoPi * (348f - t2 * 32f) * t2) * sin(PI.toFloat() * (t2 / (durationSec - 0.44f)).coerceIn(0f, 1f)) * 0.40f else 0f
                    (h1 + h2 + lpSoft * 0.06f * sin(PI.toFloat() * u)) * 0.76f
                }
                SoundEffect.DISC_INSERT -> {
                    // Vinyl sleeve slide + turntable needle drop + warm crackle
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val drop = sin(twoPi * 130f * t) * exp(-t * 22f) * 0.44f
                    val click = bp1.process(noise, 1280f, 5.2f) * exp(-t * 32f) * 0.36f
                    val vinyl = lpWarm * 0.18f * (1f - t / durationSec)
                    (drop + click + vinyl) * atk * 0.85f
                }
            }
        }

        val isStep = effect == SoundEffect.STEP_PLAYER || effect == SoundEffect.STEP_WOOD ||
            effect == SoundEffect.STEP_GRASS || effect == SoundEffect.STEP_NOSFERATU ||
            effect == SoundEffect.STEP_ASSISTANT || effect == SoundEffect.STEP_COOK ||
            effect == SoundEffect.STEP_SCIENTIST || effect == SoundEffect.STEP_SKELETON ||
            effect == SoundEffect.GIANT_STOMP
        if (isStep) {
            var sLp = 0f
            for (i in 0 until count) {
                sLp = sLp * 0.64f + dry[i] * 0.36f
                dry[i] = sLp
            }
        }

        val reverbDelay = (sampleRate * 0.044f).toInt()
        val addReverb = !isStep
        val fadeInSamples = (sampleRate * 0.010f).toInt().coerceAtLeast(1)
        val fadeOutSamples = (sampleRate * 0.022f).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val echo = if (addReverb && i >= reverbDelay) dry[i - reverbDelay] * 0.22f else 0f
            val fadeIn = if (i < fadeInSamples) {
                0.5f - 0.5f * cos(PI.toFloat() * i / fadeInSamples)
            } else 1f
            val remain = count - 1 - i
            val fadeOut = if (remain < fadeOutSamples) {
                0.5f - 0.5f * cos(PI.toFloat() * remain / fadeOutSamples)
            } else 1f
            val mixed = fastSoftClip((dry[i] + echo) * fadeIn * fadeOut).coerceIn(-0.95f, 0.95f)
            out[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
