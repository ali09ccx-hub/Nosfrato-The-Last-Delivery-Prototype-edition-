package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.SoundPool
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
    DISC_INSERT,
    NOSFERATU_VAMPIRE_SCREAM,
    CROWBAR_PRY,
    SCREWDRIVER_WIRE,
    FUEL_POUR,
    FUSE_SNAP,
    GENERATOR_START,
    MONITOR_BEEP,
    DEAF_DWARF_GRUNT,
    WORKER_ALERT,
    WORKER_MUTTER,
    STEP_DWARF,
    STEP_WORKER
}

/**
 * Rebuilt Click-Free Gothic Horror Audio & Music Engine for NOSFERATO: LAST DELIVERY.
 *
 * Architecture (rebuilt from scratch using the exact same 88 bundled .mp3 assets):
 * 1. Hardware-decoded Android [SoundPool] (maxStreams = 8, USAGE_GAME / SONIFICATION) for all
 *    88 mastered assets/audio/<name>.mp3 clips — with per-category priority routing, per-effect
 *    cooldown gating, headroom scaling (prevents hardware mixer clipping), and pause/resume safety.
 * 2. Dedicated real-time daemon [Thread] running at [Process.THREAD_PRIORITY_AUDIO] (NOT Dispatchers.IO!)
 *    solely for the continuous-phase gothic horror music bed (Menu, Exploration, Chase, Endings) —
 *    zero-allocation synthesis, 4x+ DMA buffer, smooth fade-to-zero ramps on mute/pause/release,
 *    DC blocker, anti-chirp lowpass, soft limiter, and full sleep when paused/muted/idle.
 * 3. Guarded [MediaPlayer] for vintage gramophone vinyl disc tracks with clean pause/resume & fade.
 * 4. Seamless PCM fallback pool for pre-load frames and headless JVM unit tests.
 */
class SoundEngine {
    private val sampleRate = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // --- Hardware-decoded MP3 SoundPool pipeline ---
    private val soundPoolIds = ConcurrentHashMap<SoundEffect, Int>()
    private val soundPoolReady = ConcurrentHashMap<Int, Boolean>()
    private val lastPlayedMs = ConcurrentHashMap<SoundEffect, Long>()
    private val activeStreamRing = IntArray(MAX_SP_STREAMS)
    private var activeStreamCursor = 0
    @Volatile
    private var soundPool: SoundPool? = null
    @Volatile
    private var useSoundPool = false
    @Volatile
    private var assetsInitStarted = false

    // --- Fallback synthesized PCM voice pool (only active before MP3s finish loading or in JVM tests) ---
    private val clips = ConcurrentHashMap<SoundEffect, ShortArray>()
    private val voiceLock = Any()
    private val voices = Array(MAX_FALLBACK_VOICES) { SfxVoice() }
    private var voiceSeq = 0L

    private class SfxVoice {
        @Volatile var active: Boolean = false
        var pcm: ShortArray = EMPTY_PCM
        var pos: Float = 0f
        var rate: Float = 1f
        var gain: Float = 0f
        var startedSeq: Long = 0L
    }

    // --- Gramophone disc MediaPlayer ---
    private val discPlayerLock = Any()
    private var discPlayer: MediaPlayer? = null
    @Volatile
    private var discPausedByLifecycle: Boolean = false

    // --- Public audio controls (thread-safe volatile) ---
    @Volatile
    var isMuted: Boolean = false

    @Volatile
    var musicEnabled: Boolean = true

    @Volatile
    var masterVolume: Float = 0.85f

    @Volatile
    var musicVolume: Float = 0.80f

    @Volatile
    var sfxVolume: Float = 0.92f

    // --- Dynamic music state ---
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

    // --- Engine lifecycle ---
    @Volatile
    private var released: Boolean = false
    @Volatile
    private var appPaused: Boolean = false
    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    private val threadWakeLock = Object()
    @Volatile
    private var musicThread: Thread? = null

    companion object {
        private const val MAX_SP_STREAMS = 16
        private const val MAX_FALLBACK_VOICES = 8
        private const val HEADROOM_SCALE = 0.68f
        private val EMPTY_PCM = ShortArray(0)

        private const val SIN_TABLE_BITS = 11
        private const val SIN_TABLE_SIZE = 1 shl SIN_TABLE_BITS
        private const val SIN_TABLE_MASK = SIN_TABLE_SIZE - 1
        private val SIN_TABLE = FloatArray(SIN_TABLE_SIZE + 1) { i ->
            sin(2.0 * PI * i.toDouble() / SIN_TABLE_SIZE.toDouble()).toFloat()
        }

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
            return x / (1f + ax)
        }

        private fun effectPriority(effect: SoundEffect): Int = when (effect) {
            SoundEffect.JUMPSCARE,
            SoundEffect.NOSFERATU_VAMPIRE_SCREAM,
            SoundEffect.CHASE_STING,
            SoundEffect.CAPTURE_GRAB,
            SoundEffect.ESCAPE_CHIME,
            SoundEffect.BLAST_EXPLOSION,
            SoundEffect.TRAIN_ESCAPE -> 10

            SoundEffect.DOOR_CREAK,
            SoundEffect.DOOR_SLAM,
            SoundEffect.LOCK_RATTLE,
            SoundEffect.SAFE_UNLOCK,
            SoundEffect.FUSE_SNAP,
            SoundEffect.GENERATOR_START,
            SoundEffect.LEVER_CLUNK,
            SoundEffect.CROWBAR_PRY,
            SoundEffect.WIRE_CUT,
            SoundEffect.SCREWDRIVER_WIRE,
            SoundEffect.SPARK_FUSE,
            SoundEffect.SHOVE_RESIST,
            SoundEffect.PLAYER_HURT,
            SoundEffect.STAIR_DROP_THUD,
            SoundEffect.MENU_CLICK -> 7

            SoundEffect.NOSFERATU_SPOT_GROAN,
            SoundEffect.NOSFERATU_ROAR,
            SoundEffect.NOSFERATU_HISS,
            SoundEffect.NOSFERATU_LAUGH,
            SoundEffect.NOSFERATU_DASH,
            SoundEffect.SERVANT_ALERT,
            SoundEffect.COOK_ROAR,
            SoundEffect.COOK_CHOP,
            SoundEffect.COOK_CLEAVER_STRIKE,
            SoundEffect.SCIENTIST_SHRIEK,
            SoundEffect.SCIENTIST_LAUGH,
            SoundEffect.GIANT_ROAR,
            SoundEffect.GIANT_GROAN,
            SoundEffect.GIANT_SWALLOW,
            SoundEffect.WORKER_ALERT,
            SoundEffect.DEAF_DWARF_GRUNT,
            SoundEffect.BAT_SCREECH,
            SoundEffect.GHOST_WAIL,
            SoundEffect.SPIDER_HISS,
            SoundEffect.PICKUP,
            SoundEffect.EQUIP_TOOL,
            SoundEffect.DRAWER_OPEN,
            SoundEffect.CHEST_OPEN,
            SoundEffect.KNOCK_DOOR,
            SoundEffect.DISC_INSERT,
            SoundEffect.FUEL_POUR,
            SoundEffect.GRAMOPHONE_PLAY,
            SoundEffect.GENIE_SUMMON,
            SoundEffect.TRANQ_SHOOT,
            SoundEffect.TRANQ_RELOAD,
            SoundEffect.KNIFE_SLASH,
            SoundEffect.ENEMY_COLLAPSE,
            SoundEffect.HEARTBEAT -> 5

            else -> 2
        }

        private fun defaultCooldownMs(effect: SoundEffect): Long = when (effect) {
            SoundEffect.STEP_PLAYER,
            SoundEffect.STEP_WOOD,
            SoundEffect.STEP_GRASS,
            SoundEffect.STEP_NOSFERATU,
            SoundEffect.STEP_ASSISTANT,
            SoundEffect.STEP_COOK,
            SoundEffect.STEP_SCIENTIST,
            SoundEffect.STEP_SKELETON,
            SoundEffect.STEP_DWARF,
            SoundEffect.STEP_WORKER,
            SoundEffect.GIANT_STOMP -> 140L
            SoundEffect.MENU_CLICK -> 45L
            SoundEffect.SPARK_FUSE,
            SoundEffect.MONITOR_BEEP -> 180L
            SoundEffect.WIND_GUST,
            SoundEffect.FOREST_OWL -> 1200L
            SoundEffect.HEARTBEAT -> 420L
            else -> 80L
        }

        private fun shouldVaryPitch(effect: SoundEffect): Boolean = when (effect) {
            SoundEffect.STEP_PLAYER,
            SoundEffect.STEP_WOOD,
            SoundEffect.STEP_GRASS,
            SoundEffect.STEP_NOSFERATU,
            SoundEffect.STEP_ASSISTANT,
            SoundEffect.STEP_COOK,
            SoundEffect.STEP_SCIENTIST,
            SoundEffect.STEP_SKELETON,
            SoundEffect.STEP_DWARF,
            SoundEffect.STEP_WORKER,
            SoundEffect.GIANT_STOMP,
            SoundEffect.ITEM_LAND,
            SoundEffect.KEY_DROP,
            SoundEffect.METAL_DROP,
            SoundEffect.WOOD_DROP,
            SoundEffect.COOK_CHOP,
            SoundEffect.SKELETON_CHATTER,
            SoundEffect.DOOR_CREAK -> true
            else -> false
        }
    }

    init {
        startRealtimeMusicThread()
        // Pre-warm only a tiny set of instant UI fallback clips in case a click arrives before SoundPool loads
        scope.launch(Dispatchers.Default) {
            val quick = listOf(
                SoundEffect.MENU_CLICK,
                SoundEffect.DOOR_CREAK,
                SoundEffect.LOCK_RATTLE,
                SoundEffect.PICKUP,
                SoundEffect.STEP_WOOD,
                SoundEffect.STEP_PLAYER
            )
            for (effect in quick) {
                if (released || useSoundPool) break
                clips.computeIfAbsent(effect) { synthesize(it) }
            }
        }
    }

    /**
     * Loads all 88 mastered MP3 sound effects from `assets/audio/<name>.mp3` into hardware-decoded
     * Android [SoundPool] for crystal-clear, zero-crackle, zero-lag playback.
     */
    fun initAudioAssets(context: Context) {
        if (assetsInitStarted || released) return
        assetsInitStarted = true
        val appCtx = context.applicationContext
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(MAX_SP_STREAMS)
                .setAudioAttributes(attrs)
                .build()
            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    soundPoolReady[sampleId] = true
                }
            }
            soundPool = pool
            useSoundPool = true
            scope.launch(Dispatchers.IO) {
                val am = appCtx.assets
                val priorityOrder = listOf(
                    SoundEffect.MENU_CLICK,
                    SoundEffect.DOOR_CREAK,
                    SoundEffect.DOOR_SLAM,
                    SoundEffect.LOCK_RATTLE,
                    SoundEffect.PICKUP,
                    SoundEffect.KNOCK_DOOR,
                    SoundEffect.NOSFERATU_VAMPIRE_SCREAM,
                    SoundEffect.NOSFERATU_SPOT_GROAN,
                    SoundEffect.CHASE_STING,
                    SoundEffect.HEARTBEAT,
                    SoundEffect.STEP_WOOD,
                    SoundEffect.STEP_PLAYER,
                    SoundEffect.STEP_GRASS,
                    SoundEffect.STEP_NOSFERATU,
                    SoundEffect.STEP_WORKER,
                    SoundEffect.JUMPSCARE
                )
                val ordered = priorityOrder + SoundEffect.entries.filter { it !in priorityOrder }
                for (effect in ordered) {
                    if (released) break
                    val path = "audio/${effect.name.lowercase()}.mp3"
                    runCatching {
                        am.openFd(path).use { afd ->
                            val sid = pool.load(afd, effectPriority(effect))
                            if (sid > 0) soundPoolIds[effect] = sid
                        }
                    }
                }
            }
        }.onFailure {
            useSoundPool = false
            soundPool = null
        }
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
        wakeMusicThread()
    }

    /** Cleanly pauses all active audio streams on Activity.onPause() to prevent hardware pops. */
    fun pauseAll() {
        appPaused = true
        runCatching { soundPool?.autoPause() }
        synchronized(voiceLock) {
            for (v in voices) v.active = false
        }
        synchronized(discPlayerLock) {
            val mp = discPlayer
            if (mp != null) {
                runCatching {
                    if (mp.isPlaying) {
                        mp.pause()
                        discPausedByLifecycle = true
                    }
                }
            }
        }
        wakeMusicThread()
    }

    /** Cleanly resumes active audio streams on Activity.onResume(). */
    fun resumeAll() {
        if (released) return
        appPaused = false
        runCatching { soundPool?.autoResume() }
        synchronized(discPlayerLock) {
            if (discPausedByLifecycle && !isMuted && masterVolume > 0.01f) {
                discPausedByLifecycle = false
                runCatching { discPlayer?.start() }
            }
        }
        wakeMusicThread()
    }

    fun playDiscTrack(context: Context, discNumber: Int) {
        play(SoundEffect.DISC_INSERT, 0.88f, minIntervalMs = 0L)
        if (released || isMuted || masterVolume <= 0.01f) return
        val resId = when (discNumber) {
            1, 3 -> R.raw.disc_track_1
            else -> R.raw.disc_track_2
        }
        runCatching {
            synchronized(discPlayerLock) {
                discPausedByLifecycle = false
                discPlayer?.runCatching {
                    setVolume(0f, 0f)
                    if (isPlaying) stop()
                    release()
                }
                discPlayer = null
                val mp = MediaPlayer.create(context.applicationContext, resId) ?: return@synchronized
                val vol = if (isMuted || masterVolume <= 0.01f) 0f
                else (masterVolume * maxOf(musicVolume, 0.35f) * HEADROOM_SCALE).coerceIn(0f, 0.92f)
                mp.isLooping = true
                mp.setVolume(vol, vol)
                if (!appPaused) mp.start() else discPausedByLifecycle = true
                discPlayer = mp
            }
        }.onFailure {
            play(SoundEffect.GRAMOPHONE_PLAY, 0.82f, minIntervalMs = 120L)
        }
    }

    fun updateDiscVolume() {
        runCatching {
            synchronized(discPlayerLock) {
                val mp = discPlayer ?: return
                val vol = if (isMuted || masterVolume <= 0.01f) 0f
                else (masterVolume * maxOf(musicVolume, 0.25f) * HEADROOM_SCALE).coerceIn(0f, 0.92f)
                mp.setVolume(vol, vol)
            }
        }
        wakeMusicThread()
    }

    fun stopDiscTrack() {
        runCatching {
            synchronized(discPlayerLock) {
                discPausedByLifecycle = false
                discPlayer?.runCatching {
                    setVolume(0f, 0f)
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
        synchronized(voiceLock) {
            for (v in voices) v.active = false
        }
        runCatching {
            soundPool?.autoPause()
            soundPool?.release()
        }
        soundPool = null
        useSoundPool = false
        soundPoolIds.clear()
        soundPoolReady.clear()
        wakeMusicThread()
        runCatching { musicThread?.join(250L) }
        musicThread = null
        scope.cancel()
    }

    fun play(effect: SoundEffect, volume: Float = 0.85f, minIntervalMs: Long = 90L) {
        if (released || appPaused || isMuted || masterVolume <= 0.01f || sfxVolume <= 0.01f) return
        val effMinGap = maxOf(minIntervalMs, defaultCooldownMs(effect))
        val now = System.currentTimeMillis()
        val prev = lastPlayedMs[effect] ?: 0L
        if (now - prev < effMinGap) return
        lastPlayedMs[effect] = now

        val vol = (volume * masterVolume * sfxVolume * HEADROOM_SCALE).coerceIn(0.02f, 0.94f)
        val rateMult = if (shouldVaryPitch(effect)) {
            0.94f + Random.nextFloat() * 0.12f
        } else {
            1.0f
        }
        val priority = effectPriority(effect)

        // Primary path: hardware-decoded bundled .mp3 asset via Android SoundPool
        val pool = soundPool
        val sid = soundPoolIds[effect]
        if (useSoundPool && pool != null && sid != null && soundPoolReady[sid] == true) {
            runCatching {
                val streamId = pool.play(sid, vol, vol, priority, 0, rateMult)
                if (streamId > 0) {
                    activeStreamRing[activeStreamCursor] = streamId
                    activeStreamCursor = (activeStreamCursor + 1) % MAX_SP_STREAMS
                }
            }
            return
        }

        // Secondary path: pre-load window / headless JVM fallback voice
        val pcm = clips[effect] ?: return
        if (pcm.isEmpty()) return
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
        wakeMusicThread()
    }

    private fun wakeMusicThread() {
        synchronized(threadWakeLock) {
            threadWakeLock.notifyAll()
        }
    }

    // =========================================================================
    // DEDICATED REAL-TIME AUDIO THREAD (Process.THREAD_PRIORITY_AUDIO)
    // Zero-allocation gothic horror music engine with generous DMA buffer & fade-to-zero ramps.
    // Sleeps cleanly when paused/muted/idle so zero CPU is wasted and zero pops occur!
    // =========================================================================
    private fun startRealtimeMusicThread() {
        val thread = Thread({
            runCatching {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)
            }
            while (!released) {
                var track: AudioTrack? = null
                try {
                    val nativeSr = runCatching {
                        AudioTrack.getNativeOutputSampleRate(android.media.AudioManager.STREAM_MUSIC)
                    }.getOrDefault(sampleRate)
                    val trackRate = if (nativeSr == 48000 || nativeSr == 44100) nativeSr else sampleRate
                    val minBuf = AudioTrack.getMinBufferSize(
                        trackRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    )
                    if (minBuf <= 0) return@Thread

                    val chunkSamples = 2048
                    val bufferBytes = maxOf(minBuf * 6, chunkSamples * 24)

                    track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setSampleRate(trackRate)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(bufferBytes)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                    runCatching { track.setVolume(1.0f) }

                val pcm = ShortArray(chunkSamples)
                val activeVoices = arrayOfNulls<SfxVoice>(MAX_FALLBACK_VOICES)
                var isPlayingTrack = false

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
                var rngState = 19220304

                var dcPrevIn = 0f
                var dcPrevOut = 0f
                var lpAntiChirp = 0f

                val windBpLow = BandpassFilter(trackRate.toFloat())
                val chaseWindBp = BandpassFilter(trackRate.toFloat())
                var lpSubRumble = 0f
                var lpPink = 0f
                var heartPh = 0f
                var lubOscPh = 0f
                var dubOscPh = 0f

                var padRootPh = 0f
                var padFifthPh = 0f
                var padThirdPh = 0f
                var bellPh = 0f
                var bellH2Ph = 0f
                var exploreBassPh = 0f
                var exploreLeadPh = 0f
                var chaseOstPh = 0f
                var chaseStab1Ph = 0f
                var chaseStab2Ph = 0f
                var chasePadPh = 0f

                val invSr = 1f / trackRate
                val sfxRateScale = sampleRate.toFloat() / trackRate.toFloat()
                val blockSize = 64
                val blockDt = blockSize * invSr
                val invBlock = 1f / blockSize
                val invShortMax = 1f / Short.MAX_VALUE

                var prevWindLowFreq = 150f
                var prevSwell = 0.5f
                var prevLubEnv = 0f
                var prevDubEnv = 0f
                var prevSmoothGain = 0f
                var prevPadFreq = 73.42f
                var prevThirdFreq = 174.61f
                var prevBellFreq = 293.66f
                var prevBellEnv = 0f
                var prevChaseOstFreq = 73.42f
                var prevChaseOstEnv = 0f
                var prevChaseStabEnv = 0f

                val menuRoots = floatArrayOf(73.42f, 58.27f, 65.41f, 55.00f)
                val menuThirds = floatArrayOf(174.61f, 146.83f, 155.56f, 138.59f)
                val menuBellSeq = floatArrayOf(
                    293.66f, 349.23f, 440.00f, 466.16f,
                    440.00f, 392.00f, 349.23f, 329.63f,
                    293.66f, 349.23f, 440.00f, 554.37f,
                    587.33f, 466.16f, 440.00f, 277.18f
                )
                val exploreLeadSeq = floatArrayOf(
                    220.00f, 261.63f, 329.63f, 349.23f,
                    329.63f, 261.63f, 246.94f, 207.65f
                )
                val chaseBassSeq = floatArrayOf(
                    73.42f, 73.42f, 87.31f, 73.42f,
                    58.27f, 73.42f, 69.30f, 82.41f
                )

                while (!released) {
                    val pausedNow = appPaused
                    val mutedNow = isMuted || masterVolume <= 0.01f
                    val mode = musicMode
                    val fl = musicFloor
                    val musicVolNow = musicVolume.coerceIn(0f, 1f)
                    val musicAllowed = !pausedNow && !mutedNow && musicEnabled &&
                        musicVolNow > 0.01f

                    var activeVoiceCount = 0
                    if (!pausedNow && !mutedNow) {
                        synchronized(voiceLock) {
                            for (v in voices) {
                                if (v.active && activeVoiceCount < MAX_FALLBACK_VOICES) {
                                    activeVoices[activeVoiceCount++] = v
                                }
                            }
                        }
                    }

                    // Smoothly sleep AudioTrack when idle/paused/muted so zero clicks or CPU burn occur
                    if (!musicAllowed && smoothGain < 0.0005f && activeVoiceCount == 0) {
                        if (isPlayingTrack) {
                            // Write one short silent tail to prevent end-of-stream pop before pausing
                            pcm.fill(0)
                            track.write(pcm, 0, chunkSamples)
                            runCatching { track.flush() }
                            runCatching { track.pause() }
                            isPlayingTrack = false
                            dcPrevIn = 0f
                            dcPrevOut = 0f
                            lpAntiChirp = 0f
                        }
                        synchronized(threadWakeLock) {
                            if (!released && (appPaused || isMuted || masterVolume <= 0.01f || !musicEnabled)) {
                                runCatching { threadWakeLock.wait(220L) }
                            }
                        }
                        continue
                    }

                    if (!isPlayingTrack) {
                        pcm.fill(0)
                        runCatching { track.write(pcm, 0, chunkSamples, AudioTrack.WRITE_BLOCKING) }
                        runCatching { track.play() }
                        isPlayingTrack = true
                    }

                    val chasing = musicAllowed && musicChasing && mode == GameScreenMode.PLAYING
                    val nosfChase = musicNosferatuChasing && chasing
                    val danger = if (mode == GameScreenMode.PLAYING) musicDanger else 0f
                    val baseVol = masterVolume * musicVolNow * HEADROOM_SCALE
                    val targetGain = if (!musicAllowed) 0f else when (mode) {
                        GameScreenMode.PAUSED -> baseVol * 0.16f
                        GameScreenMode.LOADING -> baseVol * 0.18f
                        GameScreenMode.INTRO, GameScreenMode.PART2_INTRO -> baseVol * 0.34f
                        GameScreenMode.DEATH_CUTSCENE -> baseVol * 0.40f
                        else -> baseVol * 0.44f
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

                    var idx = 0
                    while (idx < chunkSamples) {
                        val end = minOf(idx + blockSize, chunkSamples)
                        val tBlock = (sampleIndex + idx).toDouble() / trackRate.toDouble()
                        val tfB = tBlock.toFloat()

                        chaseMix += (wantChase - chaseMix) * (if (wantChase > chaseMix) 3.4f else 0.75f) * blockDt
                        nosfMix += (wantNosf - nosfMix) * (if (wantNosf > nosfMix) 2.6f else 0.70f) * blockDt
                        titleMix += (wantTitle - titleMix) * 2.0f * blockDt
                        f0Mix += (wantF0 - f0Mix) * 1.5f * blockDt
                        f1Mix += (wantF1 - f1Mix) * 1.5f * blockDt
                        f2Mix += (wantF2 - f2Mix) * 1.5f * blockDt
                        endMix += (wantEnd - endMix) * 1.8f * blockDt
                        failMix += (wantFail - failMix) * 2.0f * blockDt
                        prevSmoothGain = smoothGain
                        val gainRate = if (targetGain < smoothGain) 9.5f else 4.8f
                        smoothGain += (targetGain - smoothGain) * (gainRate * blockDt).coerceAtMost(1f)
                        if (!musicAllowed && smoothGain < 0.0004f) smoothGain = 0f

                        val gustWave = 0.50f + 0.35f * fastSin01(0.09f * tfB)
                        val windLowFreq = 125f + 55f * fastSin01(0.06f * tfB) + f2Mix * 45f
                        val windSwell = gustWave * (0.48f + danger * 0.25f + failMix * 0.40f)

                        val barIdx = ((tBlock / 4.0).toInt()) and 3
                        val padRootFreq = when {
                            endMix > 0.5f -> 98.00f
                            failMix > 0.5f -> 55.00f
                            f0Mix > 0.5f -> 65.41f
                            f2Mix > 0.5f -> 82.41f
                            else -> menuRoots[barIdx]
                        }
                        val thirdFreq = when {
                            endMix > 0.5f -> 246.94f
                            failMix > 0.5f -> 130.81f
                            f0Mix > 0.5f -> 155.56f
                            f2Mix > 0.5f -> 196.00f
                            else -> menuThirds[barIdx]
                        }

                        val stepDur = if (titleMix > 0.35f) 0.75 else 1.15
                        val stepPos = tBlock / stepDur
                        val stepIdx = stepPos.toInt()
                        val stepFrac = (stepPos - stepIdx).toFloat()
                        val bellFreq = if (titleMix > 0.35f) {
                            menuBellSeq[stepIdx and 15]
                        } else {
                            exploreLeadSeq[stepIdx and 7]
                        }
                        val bellAtk = (stepFrac / 0.045f).coerceIn(0f, 1f)
                        val bellTail = ((1f - stepFrac) / 0.09f).coerceIn(0f, 1f)
                        val bellEnv = bellAtk * bellTail * exp(-stepFrac * 3.1f) *
                            (titleMix * 0.90f + f1Mix * 0.52f + f2Mix * 0.45f + endMix * 0.55f)

                        val chaseTempo = 2.95 + (danger * 0.65) + (nosfMix * 0.45)
                        val chasePos = tBlock * chaseTempo
                        val chaseIdx = chasePos.toInt()
                        val chaseFrac = (chasePos - chaseIdx).toFloat()
                        val chaseOstFreq = chaseBassSeq[chaseIdx and 7] * (1f + nosfMix * 0.06f)
                        val chaseOstEnv = (chaseFrac / 0.055f).coerceIn(0f, 1f) *
                            ((1f - chaseFrac) / 0.09f).coerceIn(0f, 1f) * exp(-chaseFrac * 2.4f)
                        val stabBeat = (chaseIdx and 1) == 0 || nosfMix > 0.45f
                        val chaseStabEnv = if (stabBeat) {
                            (chaseFrac / 0.045f).coerceIn(0f, 1f) *
                                ((1f - chaseFrac) / 0.11f).coerceIn(0f, 1f) * exp(-chaseFrac * 4.0f) *
                                (0.45f + nosfMix * 0.55f)
                        } else 0f

                        val heartRateHz = 1.45f + danger * 0.65f + chaseMix * 0.35f
                        heartPh += heartRateHz * blockDt
                        if (heartPh >= 1f) heartPh -= 1f
                        val lubEnv = if (heartPh < 0.16f) {
                            val u = heartPh / 0.16f
                            exp(-u * 4.2f) * (u / 0.14f).coerceIn(0f, 1f)
                        } else 0f
                        val dubEnv = if (heartPh in 0.22f..0.40f) {
                            val u = (heartPh - 0.22f) / 0.18f
                            exp(-u * 4.8f) * (u / 0.14f).coerceIn(0f, 1f) * 0.78f
                        } else 0f

                        val ambientDuck = 1f - chaseMix * 0.78f

                        val dWindLow = (windLowFreq - prevWindLowFreq) * invBlock
                        val dSwell = (windSwell - prevSwell) * invBlock
                        val dLub = (lubEnv - prevLubEnv) * invBlock
                        val dDub = (dubEnv - prevDubEnv) * invBlock
                        val dGain = (smoothGain - prevSmoothGain) * invBlock
                        val dPadFreq = (padRootFreq - prevPadFreq) * invBlock
                        val dThirdFreq = (thirdFreq - prevThirdFreq) * invBlock
                        val dBellFreq = (bellFreq - prevBellFreq) * invBlock
                        val dBellEnv = (bellEnv - prevBellEnv) * invBlock
                        val dChaseOstFreq = (chaseOstFreq - prevChaseOstFreq) * invBlock
                        val dChaseOstEnv = (chaseOstEnv - prevChaseOstEnv) * invBlock
                        val dChaseStabEnv = (chaseStabEnv - prevChaseStabEnv) * invBlock

                        var sWindLow = prevWindLowFreq
                        var sSwell = prevSwell
                        var sLub = prevLubEnv
                        var sDub = prevDubEnv
                        var sGain = prevSmoothGain
                        var sPadFreq = prevPadFreq
                        var sThirdFreq = prevThirdFreq
                        var sBellFreq = prevBellFreq
                        var sBellEnv = prevBellEnv
                        var sChaseOstFreq = prevChaseOstFreq
                        var sChaseOstEnv = prevChaseOstEnv
                        var sChaseStabEnv = prevChaseStabEnv

                        for (i in idx until end) {
                            sWindLow += dWindLow
                            sSwell += dSwell
                            sLub += dLub
                            sDub += dDub
                            sGain += dGain
                            sPadFreq += dPadFreq
                            sThirdFreq += dThirdFreq
                            sBellFreq += dBellFreq
                            sBellEnv += dBellEnv
                            sChaseOstFreq += dChaseOstFreq
                            sChaseOstEnv += dChaseOstEnv
                            sChaseStabEnv += dChaseStabEnv

                            rngState = rngState * 1664525 + 1013904223
                            val whiteN = ((rngState ushr 16) and 0xFFFF) * (1f / 32768f) - 1f
                            lpPink = lpPink * 0.92f + whiteN * 0.08f
                            lpSubRumble = lpSubRumble * 0.994f + whiteN * 0.006f

                            val airLow = windBpLow.process(lpPink, sWindLow, 1.5f)

                            padRootPh += sPadFreq * invSr; if (padRootPh >= 1f) padRootPh -= 1f
                            padFifthPh += (sPadFreq * 1.4983f) * invSr; if (padFifthPh >= 1f) padFifthPh -= 1f
                            padThirdPh += sThirdFreq * invSr; if (padThirdPh >= 1f) padThirdPh -= 1f

                            val organRoot = fastSin01(padRootPh) * 0.44f + fastSin01(padRootPh * 2f) * 0.20f
                            val organFifth = fastSin01(padFifthPh) * 0.24f
                            val organThird = fastSin01(padThirdPh) * 0.22f + fastSin01(padThirdPh * 2f) * 0.08f
                            val cathedralPad = organRoot + organFifth + organThird

                            bellPh += sBellFreq * invSr; if (bellPh >= 1f) bellPh -= 1f
                            bellH2Ph += (sBellFreq * 2f) * invSr; if (bellH2Ph >= 1f) bellH2Ph -= 1f
                            val bellTone = (fastSin01(bellPh) * 0.78f + fastSin01(bellH2Ph) * 0.22f) * sBellEnv * 0.34f

                            var musicSample = 0f
                            if (titleMix > 0.004f) {
                                val titleWind = (airLow * 0.22f + lpSubRumble * 0.95f) * sSwell
                                musicSample += (cathedralPad * 0.46f + bellTone * 1.05f + titleWind * 0.55f) * titleMix
                            }
                            if (f0Mix > 0.004f) {
                                exploreBassPh += 55.0f * invSr; if (exploreBassPh >= 1f) exploreBassPh -= 1f
                                val mineDrone = fastSin01(exploreBassPh) * 0.38f + fastSin01(exploreBassPh * 1.5f) * 0.16f
                                musicSample += (mineDrone * 0.50f + cathedralPad * 0.25f + (lpSubRumble * 1.2f + airLow * 0.25f) * sSwell) * f0Mix
                            }
                            if (f1Mix > 0.004f) {
                                exploreLeadPh += (sThirdFreq * 0.5f) * invSr; if (exploreLeadPh >= 1f) exploreLeadPh -= 1f
                                val manorStrings = fastSin01(exploreLeadPh) * 0.22f + cathedralPad * 0.32f
                                musicSample += (manorStrings + bellTone * 0.85f + airLow * 0.16f * sSwell) * f1Mix
                            }
                            if (f2Mix > 0.004f) {
                                musicSample += (cathedralPad * 0.36f + bellTone * 0.72f + (airLow * 0.30f + lpSubRumble * 0.85f) * sSwell) * f2Mix
                            }
                            if (endMix > 0.004f) {
                                musicSample += (cathedralPad * 0.48f + bellTone * 0.95f + airLow * 0.14f) * endMix
                            }
                            if (failMix > 0.004f) {
                                musicSample += (cathedralPad * 0.54f + (airLow * 0.34f + lpSubRumble * 1.5f) * sSwell) * failMix
                            }

                            var chaseSample = 0f
                            if (chaseMix > 0.004f) {
                                // Driving cello/bass pulse with rich band-limited harmonics & sub-octave weight
                                chaseOstPh += sChaseOstFreq * invSr; if (chaseOstPh >= 1f) chaseOstPh -= 1f
                                val bowVibrato = 1f + 0.006f * fastSin01(tfB * 6.5f)
                                val subBass = fastSin01(chaseOstPh * 0.5f) * 0.42f
                                val celloBody = fastSin01(chaseOstPh * bowVibrato) * 0.56f +
                                    fastSin01(chaseOstPh * 2f) * 0.34f +
                                    fastSin01(chaseOstPh * 3f) * 0.20f +
                                    fastSin01(chaseOstPh * 4f) * 0.10f
                                val ost = (subBass + celloBody) * sChaseOstEnv * 0.68f

                                // Dissonant minor-2nd & tritone tremolo string stabs (tense Gothic chase climax)
                                val trem = 0.72f + 0.28f * fastSin01(tfB * (9.5f + nosfMix * 5.0f))
                                chaseStab1Ph += (293.66f + nosfMix * 17.46f) * invSr; if (chaseStab1Ph >= 1f) chaseStab1Ph -= 1f
                                chaseStab2Ph += (311.13f + nosfMix * 20.0f) * invSr; if (chaseStab2Ph >= 1f) chaseStab2Ph -= 1f
                                val tritone = fastSin01(chaseStab1Ph * 1.4142f) * 0.36f
                                val stabs = (fastSin01(chaseStab1Ph) * 0.46f + fastSin01(chaseStab2Ph) * 0.40f + tritone) *
                                    sChaseStabEnv * trem * 0.40f

                                // Deep brassy chase drone + subtle tension swell
                                chasePadPh += 146.83f * invSr; if (chasePadPh >= 1f) chasePadPh -= 1f
                                val chaseDrone = (fastSin01(chasePadPh) * 0.28f +
                                    fastSin01(chasePadPh * 1.4142f) * (0.14f + nosfMix * 0.18f) +
                                    fastSin01(chasePadPh * 0.5f) * 0.22f)

                                // Punchy sub-bass heartbeat & tom pulse driving chase urgency
                                lubOscPh += 52f * invSr; if (lubOscPh >= 1f) lubOscPh -= 1f
                                dubOscPh += 42f * invSr; if (dubOscPh >= 1f) dubOscPh -= 1f
                                val heart = fastSin01(lubOscPh) * sLub * 0.74f +
                                    fastSin01(dubOscPh) * sDub * 0.62f +
                                    fastSin01(chaseOstPh) * sChaseStabEnv * 0.16f
                                val rushWind = chaseWindBp.process(lpPink, 300f + nosfMix * 280f + danger * 180f, 1.5f) *
                                    (0.18f + nosfMix * 0.20f)

                                chaseSample = (ost + stabs + chaseDrone + heart + rushWind) * chaseMix
                            }

                            var sfxSum = 0f
                            if (activeVoiceCount > 0 && !mutedNow && !pausedNow) {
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
                                        v.pos = p + v.rate * sfxRateScale
                                    }
                                }
                            }

                            val rawMix = (musicSample * ambientDuck + chaseSample * 0.96f) * sGain + sfxSum * 0.78f
                            val dcBlocked = rawMix - dcPrevIn + 0.996f * dcPrevOut
                            dcPrevIn = rawMix
                            dcPrevOut = dcBlocked
                            lpAntiChirp = lpAntiChirp * 0.50f + dcBlocked * 0.50f
                            val softLimited = fastSoftClip(lpAntiChirp).coerceIn(-0.92f, 0.92f)
                            pcm[i] = (softLimited * Short.MAX_VALUE).toInt().toShort()
                        }

                        prevWindLowFreq = windLowFreq
                        prevSwell = windSwell
                        prevLubEnv = lubEnv
                        prevDubEnv = dubEnv
                        prevPadFreq = padRootFreq
                        prevThirdFreq = thirdFreq
                        prevBellFreq = bellFreq
                        prevBellEnv = bellEnv
                        prevChaseOstFreq = chaseOstFreq
                        prevChaseOstEnv = chaseOstEnv
                        prevChaseStabEnv = chaseStabEnv
                        idx = end
                    }
                    sampleIndex += chunkSamples
                    var off = 0
                    var writeErr = false
                    while (off < chunkSamples && !released) {
                        val written = track.write(pcm, off, chunkSamples - off, AudioTrack.WRITE_BLOCKING)
                        if (written < 0) {
                            writeErr = true
                            break
                        }
                        if (written == 0) break
                        off += written
                    }
                    if (writeErr) {
                        // Break out to cleanly rebuild the AudioTrack on route/buffer errors
                        break
                    }
                }

                // Graceful fade-to-zero tail on shutdown
                if (isPlayingTrack && released) {
                    pcm.fill(0)
                    runCatching { track.write(pcm, 0, chunkSamples) }
                }
                } catch (_: Throwable) {
                    // Safe no-op in headless JVM / unit tests
                    break
                } finally {
                    runCatching {
                        track?.pause()
                        track?.flush()
                        track?.release()
                    }
                }
                if (!released) {
                    runCatching { Thread.sleep(220L) }
                }
            }
        }, "NosferatoAudioMusic")
        thread.isDaemon = true
        musicThread = thread
        thread.start()
    }

    /** Stable 2-pole resonant bandpass filter (Chamberlin SVF) clamped safely to prevent ringing. */
    private class BandpassFilter(private val sr: Float) {
        private var low = 0f
        private var band = 0f
        fun process(input: Float, freqHz: Float, q: Float): Float {
            val f = (2f * sin(PI.toFloat() * (freqHz / sr).coerceIn(0.002f, 0.24f)))
            val damp = (1f / q.coerceIn(0.6f, 3.6f)).coerceIn(0.28f, 1.8f)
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
            SoundEffect.KNOCK_DOOR -> 0.72f
            SoundEffect.DOOR_CREAK -> 1.24f
            SoundEffect.DOOR_SLAM -> 0.76f
            SoundEffect.DRAWER_OPEN -> 0.62f
            SoundEffect.CHEST_OPEN -> 0.88f
            SoundEffect.GRAMOPHONE_PLAY -> 2.30f
            SoundEffect.TRAIN_ESCAPE -> 2.15f
            SoundEffect.SHOVE_RESIST -> 0.40f
            SoundEffect.HEARTBEAT -> 0.68f
            SoundEffect.PICKUP -> 0.26f
            SoundEffect.EQUIP_TOOL -> 0.18f
            SoundEffect.LOCK_RATTLE -> 0.42f
            SoundEffect.SPARK_FUSE -> 0.48f
            SoundEffect.WIRE_CUT -> 0.26f
            SoundEffect.LEVER_CLUNK -> 0.44f
            SoundEffect.SKELETON_RATTLE -> 0.52f
            SoundEffect.BAT_SCREECH -> 0.54f
            SoundEffect.CHASE_STING -> 1.25f
            SoundEffect.NOSFERATU_HISS -> 0.96f
            SoundEffect.SERVANT_ALERT -> 0.96f
            SoundEffect.JUMPSCARE -> 1.15f
            SoundEffect.CAPTURE_GRAB -> 0.85f
            SoundEffect.WIND_GUST -> 3.00f
            SoundEffect.PEBBLE_TOSS -> 0.30f
            SoundEffect.ESCAPE_CHIME -> 1.45f
            SoundEffect.FLOOR_CREAK -> 0.74f
            SoundEffect.GLASS_CRUNCH -> 0.48f
            SoundEffect.ITEM_LAND -> 0.46f
            SoundEffect.KEY_DROP -> 0.56f
            SoundEffect.METAL_DROP -> 0.58f
            SoundEffect.WOOD_DROP -> 0.42f
            SoundEffect.SAFE_UNLOCK -> 0.88f
            SoundEffect.MINECART_ROLL -> 1.10f
            SoundEffect.BLAST_EXPLOSION -> 1.85f
            SoundEffect.SCIENTIST_SHRIEK -> 1.04f
            SoundEffect.SCIENTIST_LAUGH -> 1.05f
            SoundEffect.SCIENTIST_BUBBLE -> 0.88f
            SoundEffect.GIANT_STOMP -> 0.38f
            SoundEffect.GIANT_GROAN -> 1.18f
            SoundEffect.GIANT_ROAR -> 1.42f
            SoundEffect.COOK_GRUNT -> 0.66f
            SoundEffect.COOK_CHOP -> 0.28f
            SoundEffect.COOK_ROAR -> 1.12f
            SoundEffect.NOSFERATU_LAUGH -> 1.22f
            SoundEffect.NOSFERATU_ROAR -> 1.14f
            SoundEffect.NOSFERATU_SPOT_GROAN -> 1.72f
            SoundEffect.ASSISTANT_MUTTER -> 0.92f
            SoundEffect.SKELETON_CHATTER -> 0.84f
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
            SoundEffect.SPIDER_HISS -> 0.86f
            SoundEffect.GHOST_WAIL -> 1.28f
            SoundEffect.KNIFE_SLASH -> 0.30f
            SoundEffect.PLAYER_HURT -> 0.48f
            SoundEffect.STAIR_DROP_THUD -> 0.44f
            SoundEffect.MENU_CLICK -> 0.11f
            SoundEffect.FOREST_OWL -> 1.25f
            SoundEffect.DISC_INSERT -> 0.48f
            SoundEffect.NOSFERATU_VAMPIRE_SCREAM -> 1.38f
            SoundEffect.CROWBAR_PRY -> 0.56f
            SoundEffect.SCREWDRIVER_WIRE -> 0.42f
            SoundEffect.FUEL_POUR -> 1.15f
            SoundEffect.FUSE_SNAP -> 0.34f
            SoundEffect.GENERATOR_START -> 2.10f
            SoundEffect.MONITOR_BEEP -> 0.24f
            SoundEffect.DEAF_DWARF_GRUNT -> 0.62f
            SoundEffect.WORKER_ALERT -> 0.88f
            SoundEffect.WORKER_MUTTER -> 0.86f
            SoundEffect.STEP_DWARF -> 0.14f
            SoundEffect.STEP_WORKER -> 0.16f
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
                    // Authentic 3-knuckle knock on heavy hollow oak manor door with deep hallway thump
                    fun knockHit(localT: Float, pitchScale: Float): Float {
                        if (localT < 0f || localT > 0.22f) return 0f
                        val a = (localT / 0.004f).coerceIn(0f, 1f)
                        val body = sin(twoPi * (104f * pitchScale) * localT) * exp(-localT * 21f) * 0.54f
                        val panel = sin(twoPi * (224f * pitchScale) * localT) * exp(-localT * 36f) * 0.26f
                        val knuckle = bp2.process(noise, 460f, 2.6f) * exp(-localT * 42f) * 0.38f
                        return (body + panel + knuckle) * a
                    }
                    val k1 = knockHit(t, 1.00f)
                    val k2 = knockHit(t - 0.21f, 0.96f)
                    val k3 = knockHit(t - 0.42f, 0.92f) * 0.88f
                    (k1 + k2 + k3) * 0.92f
                }
                SoundEffect.DOOR_CREAK -> {
                    // Ultra-realistic heavy gothic oak door: iron latch lift -> multi-band stick-slip hinge groan -> oak leaf creak
                    val latch = if (t < 0.10f) {
                        val la = (t / 0.004f).coerceIn(0f, 1f)
                        (bp3.process(noise, 1620f, 5.4f) * 0.36f + sin(twoPi * 240f * t) * 0.28f) * exp(-t * 38f) * la
                    } else 0f

                    val ht = (t - 0.06f).coerceAtLeast(0f)
                    val hDur = (durationSec - 0.08f).coerceAtLeast(0.1f)
                    val hEnv = if (t >= 0.06f && t <= durationSec - 0.02f) {
                        sin(PI.toFloat() * (ht / hDur)).coerceIn(0f, 1f)
                    } else 0f
                    val slipRate = 44f + 18f * sin(ht * 5.6f) + 14f * sin(ht * 14.3f) + ht * 24f
                    contPhase += slipRate / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    val excitation = (contPhase * 2f - 1f) * 0.58f + lpWarm * 0.42f
                    val woodFormant = bp1.process(excitation, 205f + sin(ht * 4.8f) * 48f, 4.8f) * 0.62f
                    val ironFormant = bp2.process(excitation, 590f + sin(ht * 7.8f) * 95f, 5.6f) * 0.34f
                    val oakBody = sin(twoPi * 76f * ht) * 0.16f
                    val creak = (woodFormant + ironFormant + oakBody) * hEnv * 0.88f
                    latch + creak
                }
                SoundEffect.DOOR_SLAM -> {
                    // Heavy solid oak manor slab slam with stone jamb thud & iron bolt rattle
                    val atk = (t / 0.005f).coerceIn(0f, 1f)
                    val subImpact = sin(twoPi * (48f - t * 22f).coerceAtLeast(26f) * t) * exp(-t * 9f) * 0.76f
                    val woodBody = bp1.process(noise, 172f, 2.8f) * exp(-t * 13f) * 0.68f
                    val frameSmack = bp2.process(noise, 660f, 2.4f) * exp(-t * 24f) * 0.36f
                    val tr = (t - 0.11f).coerceAtLeast(0f)
                    val latchSettle = if (t > 0.11f) bp3.process(noise, 1520f, 5.2f) * exp(-tr * 32f) * (tr / 0.004f).coerceIn(0f, 1f) * 0.28f else 0f
                    (subImpact + woodBody + frameSmack + latchSettle) * atk * 0.94f
                }
                SoundEffect.DRAWER_OPEN -> {
                    // Authentic antique wood drawer sliding + muffled backstop bump
                    val slideEnv = sin(PI.toFloat() * (t / durationSec)).coerceIn(0f, 1f)
                    val frictionMod = 0.70f + 0.30f * sin(twoPi * 8.2f * t)
                    val runnerScrape = bp1.process(noise, 330f + t * 130f, 2.8f) * 0.52f * frictionMod * slideEnv
                    val hollowBox = bp2.process(noise, 142f, 3.4f) * 0.40f * slideEnv
                    val ts = (t - 0.42f).coerceAtLeast(0f)
                    val stopAtk = (ts / 0.005f).coerceIn(0f, 1f)
                    val woodStop = if (t > 0.42f) {
                        (sin(twoPi * 116f * ts) * 0.42f + bp3.process(noise, 295f, 2.6f) * 0.30f) * exp(-ts * 22f) * stopAtk
                    } else 0f
                    (runnerScrape + hollowBox + woodStop) * 0.90f
                }
                SoundEffect.CHEST_OPEN -> {
                    val lEnv = (t / 0.005f).coerceIn(0f, 1f) * ((0.12f - t) / 0.012f).coerceIn(0f, 1f)
                    val clasp = if (t < 0.12f) bp3.process(noise, 1740f, 6.2f) * exp(-t * 32f) * lEnv * 0.46f else 0f
                    val ht = (t - 0.08f).coerceAtLeast(0f)
                    val hEnv = if (t > 0.08f) sin(PI.toFloat() * (ht / (durationSec - 0.08f))).coerceIn(0f, 1f) else 0f
                    contPhase += (50f + ht * 24f) / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    val creakSrc = (contPhase * 2f - 1f) * 0.52f + lpWarm * 0.48f
                    val lidGroan = bp1.process(creakSrc, 190f + ht * 60f, 4.4f) * 0.52f + bp2.process(creakSrc, 480f, 4.0f) * 0.24f
                    clasp + lidGroan * hEnv * 0.86f
                }
                SoundEffect.GRAMOPHONE_PLAY -> {
                    // Haunted antique clockwork whirring + vinyl surface crackle + spectral horn wind (NO tarab melody!)
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val clockFreq = 6.5f - u * 1.4f
                    val tickPulse = ((t * clockFreq) % 1f)
                    val gearClick = if (tickPulse < 0.08f) bp3.process(noise, 1520f, 5.5f) * exp(-tickPulse * 60f) * 0.24f else 0f
                    val crackle = if (rng.nextFloat() > 0.985f) noise * 0.35f else lpWarm * 0.20f
                    val hornWind = bp1.process(noise, 310f + sin(t * 2.1f) * 75f, 3.6f) * 0.42f
                    val needleHiss = bp2.process(noise, 1450f, 1.4f) * 0.14f
                    (gearClick + crackle + hornWind + needleHiss) * sin(PI.toFloat() * u) * 0.88f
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
                    // Sudden non-musical atmospheric dread burst: sub thud + icy stone corridor wind whip
                    val atk = (t / 0.014f).coerceIn(0f, 1f)
                    val subImpact = sin(twoPi * (48f - t * 14f).coerceAtLeast(24f) * t) * exp(-t * 2.8f) * 0.72f
                    val whipWind = bp1.process(noise, 540f - t * 210f, 2.2f) * 0.52f * exp(-t * 2.2f)
                    val breath = lpSoft * 0.28f * exp(-t * 1.8f)
                    (subImpact + whipWind + breath) * atk * 0.90f
                }
                SoundEffect.NOSFERATU_HISS -> {
                    val swell = sin(PI.toFloat() * (t / durationSec))
                    val breath = bp1.process(noise, 1360f - t * 340f, 1.9f) * 0.40f * swell
                    val snarl = sin(twoPi * (90f - t * 24f + sin(t * 32f) * 10f) * t) * 0.36f * swell
                    breath + snarl
                }
                SoundEffect.SERVANT_ALERT -> {
                    // Urgent panicked elderly shout + sharp breath gasp on spotting intruder
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val f = 235f + sin(PI.toFloat() * u) * 155f + sin(t * 38f) * 24f
                    contPhase += twoPi * f / sampleRate
                    val rasp = (sin(contPhase) * 0.44f + sin(contPhase * 2.04f) * 0.22f)
                    val breath = bp1.process(noise, 920f, 2.4f) * 0.36f
                    val atk = (t / 0.018f).coerceIn(0f, 1f)
                    (rasp + breath) * atk * sin(PI.toFloat() * u) * 0.94f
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
                    val breeze = bp1.process(noise, 260f + sin(t * 1.8f) * 90f, 2.4f) * 0.38f
                    val sub = lpSub * 0.85f
                    (breeze + sub) * swell
                }
                SoundEffect.PEBBLE_TOSS -> {
                    // Realistic airy throw whoosh + cloth cuff flick
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val swell = sin(PI.toFloat() * u)
                    val sweepFreq = (820f - t * 1850f).coerceAtLeast(210f)
                    val airWhoosh = bp1.process(noise, sweepFreq, 1.8f) * 0.60f * swell
                    val sleeve = bp2.process(noise, 390f, 1.5f) * 0.28f * swell
                    (airWhoosh + sleeve) * 0.94f
                }
                SoundEffect.ESCAPE_CHIME -> {
                    // Fresh open night air rush + heavy iron exterior freedom latch release (NO musical chord!)
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val latch = if (t < 0.22f) bp3.process(noise, 1180f, 4.5f) * exp(-t * 20f) * 0.42f else 0f
                    val openAir = bp1.process(noise, 420f + u * 260f, 2.0f) * 0.44f * sin(PI.toFloat() * u)
                    val lowBreeze = bp2.process(noise, 160f, 1.8f) * 0.28f * sin(PI.toFloat() * u)
                    (latch + openAir + lowBreeze) * 0.88f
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
                    // Realistic metal skeleton key bouncing on floor with crisp damped steel partials
                    fun keyHit(lt: Float, amp: Float, pScale: Float): Float {
                        if (lt < 0f) return 0f
                        val a = (lt / 0.004f).coerceIn(0f, 1f)
                        val ring = (sin(twoPi * (1120f * pScale) * lt) * 0.24f +
                            sin(twoPi * (1680f * pScale) * lt) * 0.16f +
                            sin(twoPi * (2240f * pScale) * lt) * 0.09f) * exp(-lt * 20f)
                        val tap = bp1.process(noise, 980f, 2.8f) * exp(-lt * 38f) * 0.24f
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
                    // Shrill crazed scientist spot scream with jagged vocal tremor
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val freq = 420f + sin(PI.toFloat() * u) * 195f - u * 110f + sin(t * 42f) * 48f
                    contPhase += twoPi * freq / sampleRate
                    val voice = sin(contPhase) * 0.44f + sin(contPhase * 2.03f) * 0.22f
                    val hiss = bp1.process(noise, 1320f, 2.3f) * 0.36f
                    val atk = (t / 0.016f).coerceIn(0f, 1f)
                    (voice + hiss) * atk * sin(PI.toFloat() * u) * 0.94f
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
                    // Cavernous blind Mine Giant roar on detecting noise
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val f = 82f + sin(PI.toFloat() * u) * 24f - u * 30f + sin(t * 28f) * 14f
                    contPhase += twoPi * f / sampleRate
                    val sub = sin(twoPi * 38f * t) * 0.52f
                    val growl = sin(contPhase) * 0.48f + sin(contPhase * 2.15f) * 0.24f
                    val breath = bp1.process(noise, 380f, 2.1f) * 0.48f
                    val atk = (t / 0.022f).coerceIn(0f, 1f)
                    (sub + growl + breath) * atk * sin(PI.toFloat() * u) * 0.96f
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
                    // Furious Fat Cook butcher scream-roar when spotting player
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val f = 114f + sin(PI.toFloat() * u) * 34f - u * 36f + sin(t * 26f) * 14f
                    contPhase += twoPi * f / sampleRate
                    val bellow = sin(contPhase) * 0.50f + sin(contPhase * 2.05f) * 0.26f
                    val breath = bp1.process(noise, 520f, 2.2f) * 0.42f
                    val atk = (t / 0.018f).coerceIn(0f, 1f)
                    (bellow + breath) * atk * sin(PI.toFloat() * u) * 0.94f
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
                    // Mystical swirling wind vortex + resonant brass lamp boom (non-musical atmospheric!)
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val swell = sin(PI.toFloat() * u)
                    val sweep = 180f + u * 260f + sin(t * 12f) * 24f
                    contPhase += twoPi * sweep / sampleRate
                    val shimmer = sin(contPhase) * 0.24f + lpSub * 0.85f
                    val swirlWind = bp1.process(noise, 420f + u * 980f, 2.8f) * 0.46f
                    val vortexAir = bp2.process(noise, 1120f - u * 400f, 2.2f) * 0.28f
                    (shimmer + swirlWind + vortexAir) * swell * 0.90f
                }
                SoundEffect.LAMP_PICKUP -> {
                    // Heavy antique brass vessel clink + sand-grain shift inside
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val brassClank = bp2.process(noise, 920f, 6.0f) * exp(-t * 14f) * 0.44f
                    val hollowBody = sin(twoPi * 240f * t) * exp(-t * 12f) * 0.30f
                    val clink = bp1.process(noise, 1950f, 5.4f) * exp(-t * 24f) * 0.26f
                    (brassClank + hollowBody + clink) * atk * 0.88f
                }
                SoundEffect.SPIDER_SKITTER -> {
                    // Rapid chitinous multi-leg clicks
                    val pulse = (t * 28f) % 1f
                    val click = bp1.process(noise, 1750f + sin(t * 42f) * 320f, 4.8f) * exp(-pulse * 12f) * 0.44f
                    val scrape = bp2.process(noise, 680f, 2.2f) * 0.22f
                    (click + scrape) * sin(PI.toFloat() * (t / durationSec)) * 0.86f
                }
                SoundEffect.SPIDER_HISS -> {
                    // Menacing insectoid chittering spot shriek-hiss
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val swell = sin(PI.toFloat() * u)
                    val hiss = bp1.process(noise, 2450f - u * 1150f, 2.3f) * 0.54f
                    val chitter = bp2.process(noise, 980f, 4.8f) * (0.5f + 0.5f * sin(twoPi * 28f * t)) * 0.38f
                    (hiss + chitter) * swell * 0.92f
                }
                SoundEffect.GHOST_WAIL -> {
                    // Spectral hollow haunting phantom scream-wail
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val pitch = 460f - u * 230f + sin(t * 21f) * 30f
                    contPhase += twoPi * pitch / sampleRate
                    val voice = (sin(contPhase) * 0.42f + sin(contPhase * 2.02f) * 0.22f)
                    val mist = bp1.process(noise, 1020f + sin(t * 8f) * 220f, 2.6f) * 0.36f
                    val atk = (t / 0.025f).coerceIn(0f, 1f)
                    (voice + mist) * atk * sin(PI.toFloat() * u) * 0.92f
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
                SoundEffect.NOSFERATU_VAMPIRE_SCREAM -> {
                    // Piercing layered vampire spot scream once at chase start: feral rasp -> shrieking formant -> predator hissing echo
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val pitch = when {
                        t < 0.10f -> 360f + (t / 0.10f) * 320f
                        t < 0.52f -> 680f - ((t - 0.10f) / 0.42f) * 185f + sin(t * 58f) * 36f
                        else -> (495f - ((t - 0.52f) / (durationSec - 0.52f)) * 265f + sin(t * 42f) * 24f).coerceAtLeast(180f)
                    }
                    contPhase += pitch / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    contPhase2 += (pitch * 0.51f) / sampleRate
                    if (contPhase2 >= 1f) contPhase2 -= 1f
                    val shriekHarm = sin(twoPi * contPhase) * 0.44f +
                        sin(twoPi * contPhase * 2f) * 0.30f +
                        sin(twoPi * contPhase * 3f) * 0.18f +
                        sin(twoPi * contPhase2) * 0.28f
                    val vocalRasp = bp1.process(noise + shriekHarm * 0.55f, 1180f + (1f - u) * 760f, 3.4f) * 0.54f
                    val feralHiss = bp2.process(noise, 2150f - u * 720f, 2.0f) * 0.40f
                    val chestSnarl = bp3.process(shriekHarm + lpWarm * 0.45f, 290f, 2.6f) * 0.32f
                    val atk = (t / 0.014f).coerceIn(0f, 1f)
                    val tail = ((1f - u) / 0.24f).coerceIn(0f, 1f)
                    (shriekHarm * 0.46f + vocalRasp + feralHiss + chestSnarl) * atk * tail * 0.96f
                }
                SoundEffect.CROWBAR_PRY -> {
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val ironClang = sin(twoPi * 240f * t) * exp(-t * 14f) * 0.44f
                    val crackT = (t - 0.18f).coerceAtLeast(0f)
                    val plankSnap = if (t > 0.18f) bp1.process(noise, 720f - crackT * 420f, 2.2f) * exp(-crackT * 12f) * 0.62f else 0f
                    val nailRip = bp2.process(noise, 1450f, 4.4f) * exp(-t * 11f) * 0.28f
                    (ironClang + plankSnap + nailRip) * atk * 0.92f
                }
                SoundEffect.SCREWDRIVER_WIRE -> {
                    val atk = (t / 0.005f).coerceIn(0f, 1f)
                    val screwClick = bp1.process(noise, 1850f, 5.4f) * exp(-t * 32f) * 0.42f
                    val t2 = (t - 0.15f).coerceAtLeast(0f)
                    val spark = if (t > 0.15f) (sin(twoPi * 120f * t2) * 0.28f + bp2.process(noise, 2400f, 2.4f) * 0.44f) * exp(-t2 * 14f) else 0f
                    (screwClick + spark) * atk * 0.88f
                }
                SoundEffect.FUEL_POUR -> {
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val glugPhase = (t * 7.2f) % 1f
                    val glugPitch = 165f + glugPhase * 210f + sin(t * 19f) * 28f
                    contPhase += glugPitch / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    val bubble = sin(twoPi * contPhase) * 0.34f * exp(-glugPhase * 3.5f)
                    val liquid = bp1.process(noise, 480f + u * 220f, 1.8f) * 0.46f
                    (bubble + liquid) * sin(PI.toFloat() * u) * 0.88f
                }
                SoundEffect.FUSE_SNAP -> {
                    val atk = (t / 0.005f).coerceIn(0f, 1f)
                    val snap = bp1.process(noise, 1560f, 5.0f) * exp(-t * 34f) * 0.56f
                    val surge = sin(twoPi * 100f * t) * exp(-t * 7.5f) * 0.38f
                    (snap + surge) * atk * 0.90f
                }
                SoundEffect.GENERATOR_START -> {
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val crankHz = when {
                        u < 0.32f -> 18f + u * 45f
                        u < 0.52f -> 32f + (u - 0.32f) * 90f
                        else -> 52f
                    }
                    contPhase += crankHz / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    val diesel = sin(twoPi * contPhase) * 0.46f + sin(twoPi * contPhase * 2f) * 0.28f + sin(twoPi * contPhase * 3f) * 0.14f
                    val chug = bp1.process(noise, 190f + u * 140f, 2.2f) * 0.40f
                    val fade = (t / 0.05f).coerceIn(0f, 1f) * ((1f - u) / 0.15f).coerceIn(0f, 1f)
                    (diesel + chug) * fade * 0.90f
                }
                SoundEffect.MONITOR_BEEP -> {
                    val atk = (t / 0.005f).coerceIn(0f, 1f)
                    val beep = sin(twoPi * 1040f * t) * exp(-t * 16f) * 0.42f
                    val staticBurst = bp1.process(noise, 2100f, 1.8f) * exp(-t * 18f) * 0.22f
                    (beep + staticBurst) * atk * 0.84f
                }
                SoundEffect.DEAF_DWARF_GRUNT -> {
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val f = 108f - u * 26f + sin(t * 24f) * 11f
                    contPhase += f / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    val throat = sin(twoPi * contPhase) * 0.48f + sin(twoPi * contPhase * 2.1f) * 0.22f
                    val snort = bp1.process(noise, 460f, 2.4f) * 0.36f
                    (throat + snort) * sin(PI.toFloat() * u) * 0.88f
                }
                SoundEffect.WORKER_ALERT -> {
                    val u = (t / durationSec).coerceIn(0f, 1f)
                    val f = 185f + sin(PI.toFloat() * u) * 85f + sin(t * 22f) * 16f
                    contPhase += f / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    val shout = sin(twoPi * contPhase) * 0.44f + sin(twoPi * contPhase * 2.02f) * 0.24f
                    val grit = bp1.process(noise, 740f, 2.2f) * 0.32f
                    (shout + grit) * (t / 0.014f).coerceIn(0f, 1f) * sin(PI.toFloat() * u) * 0.92f
                }
                SoundEffect.WORKER_MUTTER -> {
                    val syl = 0.55f + 0.45f * sin(twoPi * 5.0f * t)
                    val f = 118f + sin(t * 11f) * 14f
                    contPhase += f / sampleRate
                    if (contPhase >= 1f) contPhase -= 1f
                    val voice = sin(twoPi * contPhase) * 0.36f + bp1.process(noise, 420f, 2.6f) * 0.28f
                    voice * syl * sin(PI.toFloat() * (t / durationSec)) * 0.84f
                }
                SoundEffect.STEP_DWARF -> {
                    val atk = (t / 0.008f).coerceIn(0f, 1f)
                    val boot = sin(twoPi * 68f * t) * exp(-t * 18f) * 0.54f
                    val gravel = bp1.process(noise, 460f, 2.0f) * exp(-t * 26f) * 0.34f
                    (boot + gravel) * atk * 0.88f
                }
                SoundEffect.STEP_WORKER -> {
                    val atk = (t / 0.010f).coerceIn(0f, 1f)
                    val boot = sin(twoPi * 62f * t) * exp(-t * 17f) * 0.52f
                    val woodTap = bp1.process(noise, 280f, 2.8f) * exp(-t * 24f) * 0.36f
                    (boot + woodTap) * atk * 0.86f
                }
            }
        }

        val isStep = effect == SoundEffect.STEP_PLAYER || effect == SoundEffect.STEP_WOOD ||
            effect == SoundEffect.STEP_GRASS || effect == SoundEffect.STEP_NOSFERATU ||
            effect == SoundEffect.STEP_ASSISTANT || effect == SoundEffect.STEP_COOK ||
            effect == SoundEffect.STEP_SCIENTIST || effect == SoundEffect.STEP_SKELETON ||
            effect == SoundEffect.STEP_DWARF || effect == SoundEffect.STEP_WORKER ||
            effect == SoundEffect.GIANT_STOMP
        var sLp = 0f
        val lpPrevWeight = if (isStep) 0.72f else 0.36f
        val lpCurWeight = 1f - lpPrevWeight
        for (i in 0 until count) {
            sLp = sLp * lpPrevWeight + dry[i] * lpCurWeight
            dry[i] = sLp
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
