package com.example.game.render

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.BatSwarm
import com.example.game.model.CaptureCutsceneState
import com.example.game.model.DeathCutsceneKind
import com.example.game.model.DeathCutsceneState
import com.example.game.model.DifficultyLevel
import com.example.game.model.DoorId
import com.example.game.model.DoorState
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.FurnitureKind
import com.example.game.model.GameScreenMode
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.HidingSpot
import com.example.game.model.InteractiveFurniture
import com.example.game.model.IntroState
import com.example.game.model.ItemId
import com.example.game.model.NoiseFloorTrap
import com.example.game.model.PlayerState
import com.example.game.model.PuzzleProgress
import com.example.game.model.ThrownProjectile
import com.example.game.model.WorldItem
import com.example.game.world.ManorMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import java.util.concurrent.ConcurrentLinkedQueue
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class RenderSceneSnapshot(
    val mode: GameScreenMode,
    val player: PlayerState,
    val doors: List<DoorState>,
    val items: List<WorldItem>,
    val furniture: List<InteractiveFurniture>,
    val hidingSpots: List<HidingSpot>,
    val enemies: List<EnemyEntity>,
    val bats: List<BatSwarm>,
    val floorTraps: List<NoiseFloorTrap>,
    val projectiles: List<ThrownProjectile>,
    val puzzle: PuzzleProgress,
    val intro: IntroState,
    val heldItem: ItemId?,
    val timeSec: Float,
    val settings: GameSettings = GameSettings(),
    val captureCutscene: CaptureCutsceneState? = null,
    val deathCutscene: DeathCutsceneState? = null,
    val difficulty: DifficultyLevel = DifficultyLevel.NORMAL,
    val lobbyDoorRevealActive: Boolean = false,
    val lobbyDoorRevealTimer: Float = 0f
)

/**
 * 60 FPS Multi-Floor OpenGL ES 2.0 Renderer for NOSFERATO: LAST DELIVERY — ALPHA 1.
 * Features:
 * - Hardware GPU VBOs + per-floor static batching (~14 draw calls per floor!)
 * - Dedicated Early-Z Opaque Shader (zero discard) with 4 nearest dynamic point lights + specular + zone fog
 * - Per-frame GL state caching (texture, VBO, specPower, unlit)
 * - Horizontal View-Frustum + Distance Culling + Floor Visibility Culling
 */
class ManorGlRenderer(
    private val context: Context,
    private val snapshotProvider: () -> RenderSceneSnapshot
) : GLSurfaceView.Renderer {

    private var opaqueProgram = 0
    private var aPosition = 0
    private var aTexCoord = 0
    private var aNormal = 0

    private var uMvpMatrix = 0
    private var uModelMatrix = 0
    private var uTexture = 0
    private var uTint = 0
    private var uCameraPos = 0
    private var uUnlit = 0
    private var uAmbientBoost = 0
    private var uSpecPower = 0
    private var uMoonDir = 0
    private var uFogColor = 0
    private var uTime = 0
    private var uShaderQuality = 0
    private var uFogDensity = 0
    private var uRimColor = 0
    private var uMistColor = 0
    private var uMistStrength = 0
    private var uExposure = 0
    private val uPointLightPos = IntArray(4)
    private val uPointLightCol = IntArray(4)

    private var alphaProgram = 0
    private var aAlphaPos = 0
    private var aAlphaTex = 0
    private var uAlphaMvp = 0
    private var uAlphaTexture = 0
    private var uAlphaTint = 0
    private var uAlphaVal = 0
    private var uAlphaExposure = 0

    // Dedicated real-time Procedural Horror Skybox shader program (1 draw call @ 60 FPS!)
    private var skyProgram = 0
    private var aSkyPos = 0
    private var uSkyMvp = 0
    private var uSkyTime = 0
    private var uSkyMoonDir = 0
    private var uSkyForestMix = 0
    private var uSkyQuality = 0
    private var uSkyExposure = 0

    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16)
    private val skyModelMatrix = FloatArray(16)

    // Pre-allocated buffers (strictly zero per-frame heap allocations for locked 60 FPS!)
    private val bestLights = arrayOfNulls<ManorMap.TorchLight>(4)
    private val bestLightDists = FloatArray(4)
    private val visibleFloors = IntArray(4)

    private var textures: Map<TextureKind, Int> = emptyMap()
    private val pendingTextureUpgrades = ConcurrentLinkedQueue<Pair<TextureKind, android.graphics.Bitmap>>()
    private val textureScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var textureUpgradeJob: Job? = null
    private lateinit var propRenderer: WorldPropRenderer
    private lateinit var characterRenderer: CharacterModelRenderer

    private var cachedAspect = 1.6f
    private var cachedFov = 68f

    // Per-frame GL state caches
    private var boundTexId = -1
    private var boundVboId = -1
    private var cachedUnlit = false
    private var cachedSpec = -1f
    private var cachedTintR = -1f
    private var cachedTintG = -1f
    private var cachedTintB = -1f

    // Horizontal frustum culling state
    private var cullCamX = 0f
    private var cullCamZ = 0f
    private var cullFwdX = 0f
    private var cullFwdZ = -1f

    // Shader quality, silky GL-thread 60 FPS clock, exposure fade & smooth FPS hand camera-sway state
    private var currentSpecScale = 1.0f
    private var currentExposure = 1.0f
    private var lastPacingNs = 0L
    private var lastGlFrameNs = 0L
    private var glClockStartNs = 0L
    private var swayInitialized = false
    private var prevPlayerYaw = 0f
    private var prevPlayerPitch = 0f
    private var handSwayYaw = 0f
    private var handSwayPitch = 0f
    private var smoothedEyeYInitialized = false
    private var smoothedPlayerEyeY = 0f

    // 3 Dedicated stationary Lobby gate characters (Nosferatu & Skeleton inside doorway, Worker outside)
    private val lobbyShowcaseBase: List<EnemyEntity> by lazy {
        val (doorX, doorZ) = ManorMap.tileCenter(10, 14)
        fun stationary(id: String, type: EnemyType, x: Float, z: Float, yaw: Float) = EnemyEntity(
            id = id,
            type = type,
            floor = 1,
            x = x,
            z = z,
            yaw = yaw,
            headYaw = 0f,
            speedPatrol = 0f,
            speedChase = 0f,
            sightRange = 0f,
            hearingRange = 0f,
            catchRadius = 0f,
            animPhase = 0f,
            aiState = EnemyAiState.INSPECTING,
            inspectionVariant = 0
        )
        listOf(
            stationary("lobby_nosferatu", EnemyType.NOSFERATU, doorX, doorZ - 0.45f, 0f),
            stationary("lobby_skeleton", EnemyType.SKELETON_MAIN, doorX + 1.28f, doorZ + 1.45f, -0.14f),
            stationary("lobby_worker", EnemyType.GUEST_WORKER, doorX - 1.28f, doorZ + 1.45f, 0.14f)
        )
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.03f, 0.035f, 0.055f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        Matrix.setIdentityM(identityMatrix, 0)

        opaqueProgram = buildProgram(OPAQUE_VERTEX_SHADER, OPAQUE_FRAGMENT_SHADER)
        aPosition = GLES20.glGetAttribLocation(opaqueProgram, "aPosition")
        aTexCoord = GLES20.glGetAttribLocation(opaqueProgram, "aTexCoord")
        aNormal = GLES20.glGetAttribLocation(opaqueProgram, "aNormal")

        uMvpMatrix = GLES20.glGetUniformLocation(opaqueProgram, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(opaqueProgram, "uModelMatrix")
        uTexture = GLES20.glGetUniformLocation(opaqueProgram, "uTexture")
        uTint = GLES20.glGetUniformLocation(opaqueProgram, "uTint")
        uCameraPos = GLES20.glGetUniformLocation(opaqueProgram, "uCameraPos")
        uUnlit = GLES20.glGetUniformLocation(opaqueProgram, "uUnlit")
        uAmbientBoost = GLES20.glGetUniformLocation(opaqueProgram, "uAmbientBoost")
        uSpecPower = GLES20.glGetUniformLocation(opaqueProgram, "uSpecPower")
        uMoonDir = GLES20.glGetUniformLocation(opaqueProgram, "uMoonDir")
        uFogColor = GLES20.glGetUniformLocation(opaqueProgram, "uFogColor")
        uTime = GLES20.glGetUniformLocation(opaqueProgram, "uTime")
        uShaderQuality = GLES20.glGetUniformLocation(opaqueProgram, "uShaderQuality")
        uFogDensity = GLES20.glGetUniformLocation(opaqueProgram, "uFogDensity")
        uRimColor = GLES20.glGetUniformLocation(opaqueProgram, "uRimColor")
        uMistColor = GLES20.glGetUniformLocation(opaqueProgram, "uMistColor")
        uMistStrength = GLES20.glGetUniformLocation(opaqueProgram, "uMistStrength")
        uExposure = GLES20.glGetUniformLocation(opaqueProgram, "uExposure")
        for (i in 0 until 4) {
            uPointLightPos[i] = GLES20.glGetUniformLocation(opaqueProgram, "uPointLightPos$i")
            uPointLightCol[i] = GLES20.glGetUniformLocation(opaqueProgram, "uPointLightCol$i")
        }

        alphaProgram = buildProgram(ALPHA_VERTEX_SHADER, ALPHA_FRAGMENT_SHADER)
        aAlphaPos = GLES20.glGetAttribLocation(alphaProgram, "aPosition")
        aAlphaTex = GLES20.glGetAttribLocation(alphaProgram, "aTexCoord")
        uAlphaMvp = GLES20.glGetUniformLocation(alphaProgram, "uMvpMatrix")
        uAlphaTexture = GLES20.glGetUniformLocation(alphaProgram, "uTexture")
        uAlphaTint = GLES20.glGetUniformLocation(alphaProgram, "uTint")
        uAlphaVal = GLES20.glGetUniformLocation(alphaProgram, "uAlpha")
        uAlphaExposure = GLES20.glGetUniformLocation(alphaProgram, "uExposure")

        skyProgram = buildProgram(SKY_VERTEX_SHADER, SKY_FRAGMENT_SHADER)
        aSkyPos = GLES20.glGetAttribLocation(skyProgram, "aPosition")
        uSkyMvp = GLES20.glGetUniformLocation(skyProgram, "uMvpMatrix")
        uSkyTime = GLES20.glGetUniformLocation(skyProgram, "uTime")
        uSkyMoonDir = GLES20.glGetUniformLocation(skyProgram, "uMoonDir")
        uSkyForestMix = GLES20.glGetUniformLocation(skyProgram, "uForestMix")
        uSkyQuality = GLES20.glGetUniformLocation(skyProgram, "uShaderQuality")
        uSkyExposure = GLES20.glGetUniformLocation(skyProgram, "uExposure")

        glClockStartNs = System.nanoTime()

        textureUpgradeJob?.cancel()
        while (true) {
            val leftover = pendingTextureUpgrades.poll() ?: break
            leftover.second.recycle()
        }
        textures = Ps1Textures.loadFastInitialTextures()
        textureUpgradeJob = textureScope.launch {
            for (kind in Ps1Textures.prioritizeUpgradeOrder()) {
                if (!isActive) break
                val bmp = Ps1Textures.generateFullResBitmap(context, kind)
                if (!isActive) {
                    bmp.recycle()
                    break
                }
                pendingTextureUpgrades.offer(kind to bmp)
                yield()
            }
        }

        propRenderer = WorldPropRenderer(
            drawCallback = { mesh, tex, modelMat, r, g, b -> drawMeshOpaque(mesh, tex, modelMat, r, g, b) },
            drawAlphaCallback = { mesh, tex, modelMat, r, g, b, alpha -> drawMeshTransparent(mesh, tex, modelMat, r, g, b, alpha) },
            setUnlit = { setUnlitCached(it) },
            setSpecPower = { setSpecCached(it) }
        )
        propRenderer.buildAllMeshes()

        characterRenderer = CharacterModelRenderer(
            drawCallback = { mesh, tex, modelMat, r, g, b -> drawMeshOpaque(mesh, tex, modelMat, r, g, b) },
            drawAlphaCallback = { mesh, tex, modelMat, r, g, b, alpha -> drawMeshTransparent(mesh, tex, modelMat, r, g, b, alpha) },
            setUnlit = { setUnlitCached(it) },
            setSpecPower = { setSpecCached(it) }
        )
        characterRenderer.buildMeshes()
    }

    fun release() {
        textureUpgradeJob?.cancel()
        textureUpgradeJob = null
        while (true) {
            val leftover = pendingTextureUpgrades.poll() ?: break
            leftover.second.recycle()
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        cachedAspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        cachedFov = 68f
        Matrix.perspectiveM(projectionMatrix, 0, cachedFov, cachedAspect, 0.14f, 120f)
    }

    override fun onDrawFrame(gl: GL10?) {
        // Incrementally upgrade up to 2 full-resolution textures per frame without hitching 60 FPS
        for (i in 0 until 2) {
            val next = pendingTextureUpgrades.poll() ?: break
            val texId = textures[next.first]
            if (texId != null) {
                Ps1Textures.upgradeTextureData(texId, next.first, next.second)
            } else {
                next.second.recycle()
            }
        }

        val snap = snapshotProvider()

        // Smooth FPS cap pacing when user chooses 30 or 45 FPS
        val targetFps = snap.settings.targetFps.coerceIn(30, 60)
        if (targetFps < 60 && lastPacingNs != 0L) {
            val minFrameNs = 1_000_000_000L / targetFps
            val elapsedNs = System.nanoTime() - lastPacingNs
            if (elapsedNs < minFrameNs) {
                val sleepMs = (minFrameNs - elapsedNs) / 1_000_000L
                if (sleepMs > 0L) {
                    try { Thread.sleep(sleepMs) } catch (_: InterruptedException) {}
                }
            }
        }
        lastPacingNs = System.nanoTime()

        // Solid pure-black clear during Loading and Day Transition screens
        if (snap.mode == GameScreenMode.LOADING || snap.mode == GameScreenMode.DAY_TRANSITION) {
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            return
        }

        GLES20.glClearColor(0.03f, 0.035f, 0.055f, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        boundTexId = -1
        boundVboId = -1
        cachedUnlit = false
        cachedSpec = -1f
        cachedTintR = -1f
        cachedTintG = -1f
        cachedTintB = -1f
        currentExposure = 1.0f
        currentSpecScale = when (snap.settings.shaderQuality.coerceIn(0, 3)) {
            0 -> 0.0f   // Off (No Shader)
            1 -> 0.45f  // Low
            2 -> 0.85f  // Medium
            else -> 1.18f // High
        }
        activateOpaqueProgram()

        val targetFov = when {
            snap.mode == GameScreenMode.CAPTURED && snap.captureCutscene != null -> {
                val p = (snap.captureCutscene.timer / snap.captureCutscene.duration).coerceIn(0f, 1f)
                68f - p * 15f
            }
            snap.mode == GameScreenMode.DEATH_CUTSCENE && snap.deathCutscene != null -> {
                val p = (snap.deathCutscene.timer / snap.deathCutscene.duration).coerceIn(0f, 1f)
                when (snap.deathCutscene.kind) {
                    DeathCutsceneKind.GIANT_SWALLOW -> 66f - p * 14f
                    DeathCutsceneKind.COOK_FEAST -> 62f - p * 10f
                    DeathCutsceneKind.BOMB_EXECUTION -> 64f - p * 8f
                }
            }
            snap.mode == GameScreenMode.INTRO -> {
                if (snap.intro.timer < 3.4f) 66f else 62f
            }
            snap.mode == GameScreenMode.PART2_INTRO -> 64f
            snap.mode == GameScreenMode.LOBBY -> 54f
            snap.mode == GameScreenMode.TITLE -> 62f
            else -> 68f
        }
        if (abs(targetFov - cachedFov) > 0.2f) {
            cachedFov = targetFov
            Matrix.perspectiveM(projectionMatrix, 0, cachedFov, cachedAspect, 0.08f, 165f)
        }

        renderPalaceScene(snap)

        if (boundVboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            boundVboId = 0
        }
    }

    private fun renderPalaceScene(snap: RenderSceneSnapshot) {
        val player = snap.player
        val eyeY: Float
        val camX: Float
        val camZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float
        val activeFloor: Int

        var showTitleSky = false
        var showTitleGenieShowcase = false

        // Silky native 60 FPS GL-thread clock for menu camera tour, clouds, stars & vertical eye damping
        val nowNs = System.nanoTime()
        val dtGl = if (lastGlFrameNs == 0L) 0.0166f else ((nowNs - lastGlFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastGlFrameNs = nowNs
        if (glClockStartNs == 0L) glClockStartNs = nowNs
        val glTimeSec = (nowNs - glClockStartNs) / 1_000_000_000f
        val menuTimeSec = if (
            snap.mode == GameScreenMode.TITLE ||
            snap.mode == GameScreenMode.LOBBY
        ) glTimeSec else snap.timeSec

        if (snap.mode != GameScreenMode.PLAYING && snap.mode != GameScreenMode.CAPTURED) {
            smoothedEyeYInitialized = false
        }

        if (snap.mode == GameScreenMode.TITLE) {
            // 8-Stop Cinematic Beta 0.10 Live World Camera Tour across the 2-Floor Gothic Manor, Front Garden, Generator & Annex!
            val segmentCount = 8
            val segmentDuration = 7.0f
            val totalCycle = segmentDuration * segmentCount
            val cycleTime = ((menuTimeSec % totalCycle) + totalCycle) % totalCycle
            val seg = (cycleTime / segmentDuration).toInt().coerceIn(0, segmentCount - 1)
            val localT = cycleTime - seg * segmentDuration
            val u = (localT / segmentDuration).coerceIn(0f, 1f)
            val smoothU = u * u * (3f - 2f * u)
            val breathY = sin(menuTimeSec * 0.85f) * 0.045f

            val fadeDur = 0.62f
            val fadeIn = (localT / fadeDur).coerceIn(0f, 1f)
            val fadeOut = ((segmentDuration - localT) / fadeDur).coerceIn(0f, 1f)
            val rawFade = minOf(fadeIn, fadeOut)
            currentExposure = rawFade * rawFade * (3f - 2f * rawFade)

            when (seg) {
                0 -> {
                    // Stop 0: Front Garden Fountain, Electric Fence Gate & Manor South Facade under Blue Moonlight
                    activeFloor = 1
                    showTitleSky = true
                    val (gx, gz) = ManorMap.tileCenter(10, 21)
                    val fy = ManorMap.floorBaseY(1)
                    camX = gx + 3.2f - smoothU * 6.4f
                    camZ = gz + 0.6f - sin(smoothU * 3.14159f) * 0.7f
                    eyeY = fy + 1.82f + breathY
                    lookX = gx + (0.5f - smoothU) * 1.4f
                    lookY = fy + 3.15f
                    lookZ = gz - 10.5f
                }
                1 -> {
                    // Stop 1: Front Garden Gazebo & Nosferatu Statue Courtyard under Blue Moonlight
                    activeFloor = 1
                    showTitleSky = true
                    val (px0, pz0) = ManorMap.tileCenter(12, 18)
                    val fy = ManorMap.floorBaseY(1)
                    camX = px0 + 2.8f - smoothU * 5.6f
                    camZ = pz0 + 2.4f - smoothU * 1.8f
                    eyeY = fy + 1.78f + breathY
                    lookX = px0 + 1.2f
                    lookY = fy + 1.60f
                    lookZ = pz0 + 1.0f
                }
                2 -> {
                    // Stop 2: Living Room Gothic Fireplace (Floor 1)
                    activeFloor = 1
                    val (fx0, fz0) = ManorMap.tileCenter(17, 12)
                    val fy = ManorMap.floorBaseY(1)
                    camX = fx0 - 1.8f + smoothU * 3.6f
                    camZ = fz0 - 1.2f
                    eyeY = fy + 1.65f + breathY
                    lookX = fx0 + (0.5f - smoothU) * 0.8f
                    lookY = fy + 1.22f
                    lookZ = fz0 + 3.4f
                }
                3 -> {
                    // Stop 3: Detached Horse Stable Stall #5 — Stationary Skeletal Horse
                    activeFloor = 1
                    val (ax0, az0) = ManorMap.tileCenter(30, 8)
                    val fy = ManorMap.floorBaseY(1)
                    camX = ax0 - 0.8f + smoothU * 1.6f
                    camZ = az0 + 1.8f - smoothU * 2.2f
                    eyeY = fy + 1.58f + breathY
                    lookX = ax0 + 4.4f
                    lookY = fy + 1.25f
                    lookZ = az0 + 0.4f
                }
                4 -> {
                    // Stop 4: Outdoor Giant Electric Generator (between Manor & Horse Stable)
                    activeFloor = 1
                    showTitleSky = true
                    val (gx, gz) = ManorMap.tileCenter(23, 8)
                    val fy = ManorMap.floorBaseY(1)
                    camX = gx - 2.6f + smoothU * 2.2f
                    camZ = gz + 2.8f - smoothU * 1.4f
                    eyeY = fy + 1.72f + breathY
                    lookX = gx
                    lookY = fy + 1.35f
                    lookZ = gz
                }
                5 -> {
                    // Stop 5: Surveillance Room CRT Wall (Floor 1)
                    activeFloor = 1
                    val (sx, sz) = ManorMap.tileCenter(18, 4)
                    val fy = ManorMap.floorBaseY(1)
                    camX = sx - 1.4f + smoothU * 2.6f
                    camZ = sz + 1.6f
                    eyeY = fy + 1.66f + breathY
                    lookX = sx + (smoothU - 0.5f) * 0.8f
                    lookY = fy + 1.38f
                    lookZ = sz - 2.6f
                }
                6 -> {
                    // Stop 6: Floor 2 — Upper Hall, Player Bedroom Door & Locked Crimson Seal
                    activeFloor = 2
                    val (nx, nz) = ManorMap.tileCenter(10, 7)
                    val fy = ManorMap.floorBaseY(2)
                    camX = nx - 1.2f + smoothU * 2.4f
                    camZ = nz + 1.8f - smoothU * 2.0f
                    eyeY = fy + 1.72f + breathY
                    lookX = nx + 3.2f
                    lookY = fy + 1.35f
                    lookZ = nz - 2.8f
                }
                else -> {
                    // Stop 7: Grand Central Main Hall & Staircase B (Floor 1)
                    activeFloor = 1
                    val (hx, hz) = ManorMap.tileCenter(ManorMap.LOBBY_CENTER_TILE.first, ManorMap.LOBBY_CENTER_TILE.second)
                    val fy = ManorMap.floorBaseY(1)
                    camX = hx - 2.2f + smoothU * 4.4f
                    camZ = hz + 2.2f - sin(smoothU * 3.14159f) * 0.6f
                    eyeY = fy + 1.84f + breathY
                    lookX = hx + (smoothU - 0.5f) * 1.2f
                    lookY = fy + 1.56f
                    lookZ = hz - 6.0f
                }
            }
        } else if (snap.mode == GameScreenMode.LOBBY) {
            // Eye-level straight-on showcase in front of the wide-open Main Entrance Door (10,14), framed cleanly left-of-center away from right settings controls
            activeFloor = 1
            showTitleSky = true
            val (doorX, doorZ) = ManorMap.tileCenter(10, 14)
            val fy = ManorMap.floorBaseY(1)
            val swayX = sin(menuTimeSec * 0.45f) * 0.14f
            val swayY = sin(menuTimeSec * 0.72f) * 0.025f
            val baseCamX = doorX + 0.95f + swayX
            val baseCamY = fy + 1.66f + swayY
            val baseCamZ = doorZ + 6.45f
            val baseLookX = doorX + 0.65f
            val baseLookY = fy + 1.38f
            val baseLookZ = doorZ - 0.45f

            if (snap.lobbyDoorRevealActive) {
                val u = (snap.lobbyDoorRevealTimer / 2.25f).coerceIn(0f, 1f)
                val smooth = u * u * (3f - 2f * u)
                val targetCamX = doorX
                val targetCamY = fy + 1.60f
                val targetCamZ = doorZ + 4.10f
                val targetLookX = doorX
                val targetLookY = fy + 1.48f
                val targetLookZ = doorZ - 0.65f
                camX = baseCamX + (targetCamX - baseCamX) * smooth
                eyeY = baseCamY + (targetCamY - baseCamY) * smooth
                camZ = baseCamZ + (targetCamZ - baseCamZ) * smooth
                lookX = baseLookX + (targetLookX - baseLookX) * smooth
                lookY = baseLookY + (targetLookY - baseLookY) * smooth
                lookZ = baseLookZ + (targetLookZ - baseLookZ) * smooth
            } else {
                camX = baseCamX
                eyeY = baseCamY
                camZ = baseCamZ
                lookX = baseLookX
                lookY = baseLookY
                lookZ = baseLookZ
            }
        } else if (snap.mode == GameScreenMode.INTRO) {
            // 6-Stage PS1 Horror Opening Cutscene on Floor 1:
            // Car Drive -> Stop & Exit -> Walk North to Main Entrance (10,14) -> Knock -> Enter -> Ambush!
            activeFloor = 1
            showTitleSky = true
            val fy = ManorMap.floorBaseY(1)
            val (doorX, doorZ) = ManorMap.tileCenter(10, 14)
            val t = snap.intro.timer

            when {
                t < 3.2f -> {
                    // Stage 0: Inside delivery car driving North along moonlit approach toward manor entrance
                    val u = (t / 3.2f).coerceIn(0f, 1f)
                    val eased = 1f - (1f - u) * (1f - u)
                    val carZ = (doorZ + 10.6f) - eased * 3.8f
                    val rumble = sin(t * 28f) * 0.012f * (1f - u * 0.7f)
                    camX = doorX + 0.34f
                    camZ = carZ - 0.05f
                    eyeY = fy + 1.30f + rumble
                    lookX = doorX + sin(t * 0.6f) * 0.25f
                    lookY = fy + 1.56f
                    lookZ = doorZ - 1.2f
                }
                t < 5.0f -> {
                    // Stage 1: Car parked — player opens car door & steps out onto moonlit garden path
                    val u = ((t - 3.2f) / 1.8f).coerceIn(0f, 1f)
                    val smooth = u * u * (3f - 2f * u)
                    val carZ = doorZ + 6.8f
                    camX = doorX + 0.34f + smooth * 0.92f
                    camZ = carZ - 0.05f - smooth * 1.15f
                    eyeY = fy + 1.30f + smooth * 0.34f
                    lookX = doorX + (1f - smooth) * 0.3f
                    lookY = fy + 1.58f + sin(smooth * 3.14f) * 0.14f
                    lookZ = doorZ
                }
                t < 7.8f -> {
                    // Stage 2: Walking up the moonlit garden walkway toward the heavy oak manor door
                    val u = ((t - 5.0f) / 2.8f).coerceIn(0f, 1f)
                    val startX = doorX + 1.26f
                    val startZ = doorZ + 5.60f
                    val endZ = doorZ + 1.32f
                    val bob = abs(sin(t * 6.4f)) * 0.045f
                    camX = startX + (doorX - startX) * (u * 1.35f).coerceAtMost(1f)
                    camZ = startZ + (endZ - startZ) * u
                    eyeY = fy + 1.64f + bob
                    lookX = doorX + sin(t * 1.5f) * 0.14f
                    lookY = fy + 1.68f + sin(u * 3.14f) * 0.22f
                    lookZ = doorZ - 0.5f
                }
                t < 9.8f -> {
                    // Stage 3: Standing before the manor door — knocking and waiting in silence
                    val lt = t - 7.8f
                    val knockNudge = if (lt < 0.7f) sin(lt * 24f) * 0.025f else 0f
                    val glance = if (lt > 0.8f) sin((lt - 0.8f) * 2.4f) * 0.55f else 0f
                    camX = doorX
                    camZ = doorZ + 1.32f
                    eyeY = fy + 1.64f + knockNudge
                    lookX = doorX + glance
                    lookY = fy + 1.56f
                    lookZ = doorZ - 1.2f
                }
                t < 12.0f -> {
                    // Stage 4: Door creaks open & player cautiously steps inside the dark Grand Main Hall
                    val u = ((t - 9.8f) / 2.2f).coerceIn(0f, 1f)
                    val bob = abs(sin(t * 5.2f)) * 0.036f
                    camX = doorX
                    camZ = (doorZ + 1.32f) - u * 3.85f
                    eyeY = fy + 1.64f + bob
                    lookX = doorX + sin(u * 4.2f) * 0.45f
                    lookY = fy + 1.58f
                    lookZ = doorZ - 6.5f
                }
                else -> {
                    // Stage 5: Ambush! Nosferatu & inhabitants lunge from the dark hall -> recoil & blackout!
                    val u = ((t - 12.0f) / 2.8f).coerceIn(0f, 1f)
                    val shake = sin(t * 48f) * (0.04f + u * 0.08f)
                    camX = doorX + shake
                    camZ = (doorZ - 2.53f) + u * 0.45f
                    eyeY = fy + 1.62f - u * 0.55f
                    lookX = doorX + sin(t * 22f) * 0.14f
                    lookY = fy + 1.72f - u * 0.25f
                    lookZ = doorZ - 5.2f
                }
            }
        } else if (snap.mode == GameScreenMode.DEATH_CUTSCENE && snap.deathCutscene != null) {
            val dc = snap.deathCutscene
            val p = (dc.timer / dc.duration).coerceIn(0f, 1f)
            when (dc.kind) {
                DeathCutsceneKind.BOMB_EXECUTION -> {
                    // Basement Corridor (10, 14): player bound low on stone floor facing ticking bomb & captor!
                    activeFloor = 0
                    val fy = ManorMap.floorBaseY(0)
                    val (bx, bz) = ManorMap.tileCenter(10, 14)
                    val blastShake = if (dc.timer > 3.45f) sin(dc.timer * 70f) * 0.14f else sin(dc.timer * 10f) * 0.012f
                    camX = bx + blastShake
                    camZ = bz + 1.45f
                    eyeY = fy + 0.56f + if (dc.timer > 3.45f) sin(dc.timer * 55f) * 0.08f else 0f
                    lookX = bx
                    lookY = fy + 0.62f + (1f - p) * 0.55f
                    lookZ = bz - 0.8f
                }
                DeathCutsceneKind.GIANT_SWALLOW -> {
                    // Mine Cavern (5, 4): player hoisted straight up into the towering blind Mine Giant's jaws!
                    activeFloor = 0
                    val fy = ManorMap.floorBaseY(0)
                    val (mx, mz) = ManorMap.tileCenter(5, 4)
                    val liftU = ((dc.timer - 1.4f) / 2.4f).coerceIn(0f, 1f)
                    val smoothLift = liftU * liftU * (3f - 2f * liftU)
                    val shake = sin(dc.timer * 34f) * (0.02f + smoothLift * 0.07f)
                    camX = mx + shake
                    camZ = mz + 1.85f - smoothLift * 1.42f
                    eyeY = fy + 0.72f + smoothLift * 1.56f
                    lookX = mx + sin(dc.timer * 18f) * 0.05f
                    lookY = fy + 2.22f
                    lookZ = mz - 0.25f
                }
                DeathCutsceneKind.COOK_FEAST -> {
                    // Royal Kitchen (3, 11): player bound on chopping table looking up at Fat Cook swinging cleaver!
                    activeFloor = 2
                    val fy = ManorMap.floorBaseY(2)
                    val (kx, kz) = ManorMap.tileCenter(ManorMap.KITCHEN_TABLE_TILE.first, ManorMap.KITCHEN_TABLE_TILE.second)
                    val strikeShake = if (dc.timer > 2.75f) sin(dc.timer * 58f) * 0.09f else sin(dc.timer * 14f) * 0.012f
                    camX = kx + 0.12f + strikeShake
                    camZ = kz + 0.18f
                    eyeY = fy + 1.02f
                    lookX = kx + 1.05f
                    lookY = fy + 1.82f - ((dc.timer - 2.4f) / 1.2f).coerceIn(0f, 1f) * 0.55f
                    lookZ = kz - 0.15f
                }
            }
        } else if (snap.mode == GameScreenMode.PART2_INTRO) {
            // Dramatic moonlit Part 2: The Dark Forest panning shot!
            activeFloor = ManorMap.FLOOR_DARK_FOREST
            showTitleSky = true
            val fy = ManorMap.floorBaseY(ManorMap.FLOOR_DARK_FOREST)
            val (fx0, fz0) = ManorMap.tileCenter(14, 16)
            val t = snap.timeSec
            camX = fx0 + sin(t * 0.45f) * 3.2f
            camZ = fz0 + 1.4f - (t % 5.5f) * 0.45f
            eyeY = fy + 2.15f
            lookX = fx0
            lookY = fy + 1.85f
            lookZ = fz0 - 10.5f
        } else {
            activeFloor = player.floor
            val groundY = ManorMap.groundElevationAt(player.floor, player.x, player.z)
            // Crouched eye 1.06m cleanly clears waist-low 0.72m dressers!
            val baseEye = if (player.isCrouching) 1.06f else 1.62f
            val bobY = if (player.isHiding) 0f else abs(sin(player.walkBobPhase)) * (if (player.isCrouching) 0.022f else 0.048f)
            val shake = if (snap.mode == GameScreenMode.CAPTURED) sin(snap.timeSec * 42f) * 0.06f else 0f

            val targetEyeY = groundY + baseEye + bobY
            if (!smoothedEyeYInitialized || abs(targetEyeY - smoothedPlayerEyeY) > 4.5f) {
                smoothedPlayerEyeY = targetEyeY
                smoothedEyeYInitialized = true
            } else {
                smoothedPlayerEyeY += (targetEyeY - smoothedPlayerEyeY) * (dtGl * 18f).coerceIn(0f, 1f)
            }

            camX = player.x + shake
            camZ = player.z
            eyeY = smoothedPlayerEyeY

            val fx = -sin(player.yaw) * cos(player.pitch)
            val fy = sin(player.pitch)
            val fz = -cos(player.yaw) * cos(player.pitch)
            lookX = camX + fx
            lookY = eyeY + fy
            lookZ = camZ + fz
        }

        val dirX = lookX - camX
        val dirY = lookY - eyeY
        val dirZ = lookZ - camZ
        val dirLen = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(0.001f)
        val ndx = dirX / dirLen
        val ndy = dirY / dirLen
        val ndz = dirZ / dirLen

        cullCamX = camX
        cullCamZ = camZ
        val hLen = sqrt(ndx * ndx + ndz * ndz).coerceAtLeast(0.001f)
        cullFwdX = ndx / hLen
        cullFwdZ = ndz / hLen

        Matrix.setLookAtM(viewMatrix, 0, camX, eyeY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)

        // Atmospheric lighting, volumetric mist & per-realm Fresnel rim across all 6 realms!
        val inMine = ManorMap.isInMineZone(activeFloor, camX, camZ)
        val inGarden = ManorMap.isInGardenZone(activeFloor, camX, camZ)
        val inGuestHouse = ManorMap.isInGuestHouseZone(activeFloor, camX, camZ)
        val inSubBasement = activeFloor == ManorMap.FLOOR_SUB_BASEMENT
        val inYellowMaze = activeFloor == ManorMap.FLOOR_YELLOW_MAZE
        val inDarkForest = activeFloor == ManorMap.FLOOR_DARK_FOREST
        val shaderQualityInt = snap.settings.shaderQuality.coerceIn(0, 3)
        val baseAmbientBoost = when {
            inDarkForest -> 0.30f + snap.settings.brightness * 0.22f
            inYellowMaze -> 0.44f + snap.settings.brightness * 0.18f
            inSubBasement -> 0.28f + snap.settings.brightness * 0.20f
            inMine -> 0.26f + snap.settings.brightness * 0.20f
            inGarden -> 0.38f + snap.settings.brightness * 0.20f
            inGuestHouse -> 0.36f + snap.settings.brightness * 0.18f
            activeFloor == 3 -> 0.36f + snap.settings.brightness * 0.18f
            activeFloor == 0 -> 0.31f + snap.settings.brightness * 0.19f
            else -> 0.35f + snap.settings.brightness * 0.19f
        }
        val ambientBoost = if (snap.mode == GameScreenMode.LOBBY) {
            maxOf(baseAmbientBoost, 0.56f)
        } else {
            baseAmbientBoost
        }
        when {
            inDarkForest -> {
                GLES20.glUniform3f(uFogColor, 0.022f, 0.088f, 0.068f)
                GLES20.glUniform1f(uFogDensity, 0.046f)
                GLES20.glUniform3f(uRimColor, 0.28f, 0.96f, 0.68f)
                GLES20.glUniform3f(uMistColor, 0.06f, 0.24f, 0.17f)
                GLES20.glUniform1f(uMistStrength, 0.46f)
            }
            inYellowMaze -> {
                GLES20.glUniform3f(uFogColor, 0.19f, 0.145f, 0.038f)
                GLES20.glUniform1f(uFogDensity, 0.044f)
                GLES20.glUniform3f(uRimColor, 1.0f, 0.84f, 0.34f)
                GLES20.glUniform3f(uMistColor, 0.24f, 0.18f, 0.05f)
                GLES20.glUniform1f(uMistStrength, 0.26f)
            }
            inSubBasement -> {
                GLES20.glUniform3f(uFogColor, 0.022f, 0.034f, 0.068f)
                GLES20.glUniform1f(uFogDensity, 0.050f)
                GLES20.glUniform3f(uRimColor, 0.46f, 0.68f, 0.98f)
                GLES20.glUniform3f(uMistColor, 0.05f, 0.08f, 0.16f)
                GLES20.glUniform1f(uMistStrength, 0.36f)
            }
            inMine -> {
                GLES20.glUniform3f(uFogColor, 0.026f, 0.036f, 0.062f)
                GLES20.glUniform1f(uFogDensity, 0.052f)
                GLES20.glUniform3f(uRimColor, 0.42f, 0.64f, 0.94f)
                GLES20.glUniform3f(uMistColor, 0.05f, 0.08f, 0.14f)
                GLES20.glUniform1f(uMistStrength, 0.34f)
            }
            inGarden -> {
                GLES20.glUniform3f(uFogColor, 0.048f, 0.068f, 0.132f)
                GLES20.glUniform1f(uFogDensity, 0.032f)
                GLES20.glUniform3f(uRimColor, 0.56f, 0.74f, 1.0f)
                GLES20.glUniform3f(uMistColor, 0.09f, 0.13f, 0.24f)
                GLES20.glUniform1f(uMistStrength, 0.42f)
            }
            inGuestHouse -> {
                GLES20.glUniform3f(uFogColor, 0.058f, 0.048f, 0.062f)
                GLES20.glUniform1f(uFogDensity, 0.034f)
                GLES20.glUniform3f(uRimColor, 0.88f, 0.74f, 0.56f)
                GLES20.glUniform3f(uMistColor, 0.10f, 0.09f, 0.11f)
                GLES20.glUniform1f(uMistStrength, 0.20f)
            }
            activeFloor == 3 -> {
                GLES20.glUniform3f(uFogColor, 0.058f, 0.040f, 0.088f)
                GLES20.glUniform1f(uFogDensity, 0.036f)
                GLES20.glUniform3f(uRimColor, 0.74f, 0.56f, 1.0f)
                GLES20.glUniform3f(uMistColor, 0.11f, 0.08f, 0.17f)
                GLES20.glUniform1f(uMistStrength, 0.20f)
            }
            activeFloor == 2 -> {
                if (com.example.game.model.BETA_010_ACTIVE) {
                    GLES20.glUniform3f(uFogColor, 0.032f, 0.044f, 0.092f)
                    GLES20.glUniform1f(uFogDensity, 0.034f)
                    GLES20.glUniform3f(uRimColor, 0.56f, 0.74f, 1.0f)
                    GLES20.glUniform3f(uMistColor, 0.06f, 0.09f, 0.19f)
                    GLES20.glUniform1f(uMistStrength, 0.22f)
                } else {
                    GLES20.glUniform3f(uFogColor, 0.056f, 0.038f, 0.068f)
                    GLES20.glUniform1f(uFogDensity, 0.036f)
                    GLES20.glUniform3f(uRimColor, 0.92f, 0.64f, 0.52f)
                    GLES20.glUniform3f(uMistColor, 0.10f, 0.07f, 0.12f)
                    GLES20.glUniform1f(uMistStrength, 0.18f)
                }
            }
            activeFloor == 1 -> {
                if (com.example.game.model.BETA_010_ACTIVE) {
                    GLES20.glUniform3f(uFogColor, 0.030f, 0.046f, 0.098f)
                    GLES20.glUniform1f(uFogDensity, 0.032f)
                    GLES20.glUniform3f(uRimColor, 0.58f, 0.78f, 1.0f)
                    GLES20.glUniform3f(uMistColor, 0.06f, 0.10f, 0.21f)
                    GLES20.glUniform1f(uMistStrength, 0.24f)
                } else {
                    GLES20.glUniform3f(uFogColor, 0.046f, 0.048f, 0.084f)
                    GLES20.glUniform1f(uFogDensity, 0.034f)
                    GLES20.glUniform3f(uRimColor, 0.64f, 0.74f, 1.0f)
                    GLES20.glUniform3f(uMistColor, 0.08f, 0.09f, 0.16f)
                    GLES20.glUniform1f(uMistStrength, 0.20f)
                }
            }
            else -> {
                GLES20.glUniform3f(uFogColor, 0.034f, 0.044f, 0.074f)
                GLES20.glUniform1f(uFogDensity, 0.042f)
                GLES20.glUniform3f(uRimColor, 0.44f, 0.72f, 0.96f)
                GLES20.glUniform3f(uMistColor, 0.06f, 0.10f, 0.16f)
                GLES20.glUniform1f(uMistStrength, 0.30f)
            }
        }

        // Normalized high northern moon direction shared between Procedural Skybox & World Lighting!
        val moonX = -0.2201f
        val moonY = 0.4402f
        val moonZ = -0.8705f

        GLES20.glUniform3f(uCameraPos, camX, eyeY, camZ)
        GLES20.glUniform1f(uAmbientBoost, ambientBoost)
        GLES20.glUniform3f(uMoonDir, moonX, moonY, moonZ)
        GLES20.glUniform1f(uTime, menuTimeSec)
        GLES20.glUniform1f(uShaderQuality, shaderQualityInt.toFloat())
        GLES20.glUniform1f(uExposure, currentExposure)

        val maxLights = when (shaderQualityInt) {
            0 -> 1
            1 -> 2
            2 -> 3
            else -> 4
        }
        uploadNearestFloorLights(activeFloor, camX, camZ, menuTimeSec, maxLights, snap.puzzle, isLobbyShowcase = snap.mode == GameScreenMode.LOBBY)

        if ((activeFloor == 1 && (inGarden || showTitleSky)) ||
            inDarkForest ||
            (activeFloor == 0 && snap.puzzle.mineWallBreached && inMine)
        ) {
            drawProceduralHorrorSky(
                camX = camX,
                camY = eyeY,
                camZ = camZ,
                timeSec = menuTimeSec,
                moonX = moonX,
                moonY = moonY,
                moonZ = moonZ,
                forestMix = if (inDarkForest) 1.0f else 0.0f,
                shaderQuality = shaderQualityInt,
                exposure = currentExposure
            )
        }

        val (ptx, ptz) = ManorMap.worldToTile(camX, camZ)
        val nearStairA = !com.example.game.model.BETA_010_ACTIVE && ptx in 7..10 && ptz in 15..19
        val nearStairB = if (com.example.game.model.BETA_010_ACTIVE) {
            ptx in 7..11 && ptz in 3..8
        } else {
            ptx in 13..16 && ptz in 10..14
        }
        val nearStairC = !com.example.game.model.BETA_010_ACTIVE && ptx in 5..8 && ptz in 10..14
        val nearStairD = !com.example.game.model.BETA_010_ACTIVE && ptx in 11..14 && ptz in 20..24

        var visCount = 0
        visibleFloors[visCount++] = activeFloor
        if (activeFloor == 0 && nearStairA) visibleFloors[visCount++] = 1
        if (activeFloor == 1 && nearStairA) visibleFloors[visCount++] = 0
        if (activeFloor == 1 && nearStairB) visibleFloors[visCount++] = 2
        if (activeFloor == 2 && nearStairB) visibleFloors[visCount++] = 1
        if (activeFloor == 2 && nearStairC) visibleFloors[visCount++] = 3
        if (activeFloor == 3 && nearStairC) visibleFloors[visCount++] = 2
        if (activeFloor == 0 && nearStairD) visibleFloors[visCount++] = ManorMap.FLOOR_SUB_BASEMENT
        if (activeFloor == ManorMap.FLOOR_SUB_BASEMENT && nearStairD) visibleFloors[visCount++] = 0

        val cullSetting = snap.settings.cullDistanceMeters
        val cullingOff = cullSetting <= 0
        val maxPropDist = when {
            cullingOff -> 999f
            snap.mode == GameScreenMode.LOBBY -> maxOf(36f, cullSetting.toFloat())
            else -> cullSetting.toFloat()
        }

        // 1. Static Per-Floor GPU VBO Batches
        for (i in 0 until visCount) {
            propRenderer.drawFloorStatic(visibleFloors[i])
        }

        // 2. Floor-specific dynamic puzzle structures
        if (!com.example.game.model.BETA_010_ACTIVE && containsFloor(visibleFloors, visCount, 0)) {
            propRenderer.drawMineTunnelDynamics(snap.puzzle, snap.timeSec)
        }
        if (containsFloor(visibleFloors, visCount, 1)) {
            if (com.example.game.model.BETA_010_ACTIVE) {
                propRenderer.drawElectricFenceDynamics(snap.puzzle, snap.timeSec)
            } else {
                propRenderer.drawMountainExitMechanisms(snap.puzzle)
            }
        }

        // 3. Doors (animate main entrance door smoothly open during Opening Cutscene!)
        for (door in snap.doors) {
            if (!containsFloor(visibleFloors, visCount, door.floor)) continue
            val (dx, dz) = ManorMap.tileCenter(door.gridX, door.gridZ)
            if (!isVisibleHoriz(dx, dz, maxPropDist, 2.2f)) continue
            val effectiveDoor = when {
                snap.mode == GameScreenMode.INTRO && door.id == DoorId.MAIN_ENTRANCE_DOOR -> {
                    door.copy(isMetalBarred = false, isOpen = snap.intro.outerDoorOpen > 0.05f, openProgress = snap.intro.outerDoorOpen)
                }
                snap.mode == GameScreenMode.LOBBY && door.id == DoorId.MAIN_ENTRANCE_DOOR -> {
                    door.copy(isMetalBarred = false, isOpen = true, openProgress = 1.0f)
                }
                else -> door
            }
            propRenderer.drawDoor(effectiveDoor)
        }

        // 3b. Stationary Eye-Tracking Skeletal Horse inside Detached Horse Stable Stall #5
        if (com.example.game.model.BETA_010_ACTIVE && containsFloor(visibleFloors, visCount, 1)) {
            val (hx, hz) = ManorMap.tileCenter(ManorMap.SKELETAL_HORSE_TILE.first, ManorMap.SKELETAL_HORSE_TILE.second)
            if (isVisibleHoriz(hx, hz, maxPropDist + 4f, 2.2f)) {
                propRenderer.drawSkeletalHorse(camX, camZ, activeFloor, snap.timeSec)
            }
        }

        // 4. Interactive Furniture
        for (f in snap.furniture) {
            if (!containsFloor(visibleFloors, visCount, f.floor)) continue
            if (!isVisibleHoriz(f.worldX, f.worldZ, maxPropDist, 2.0f)) continue
            propRenderer.drawFurniture(f, snap.timeSec, snap.puzzle)
        }
        // Friendly Genie of the Lantern NPC floating gently above the Floor 0 Lantern Altar!
        if ((snap.puzzle.genieSummoned || showTitleGenieShowcase) && containsFloor(visibleFloors, visCount, 0)) {
            val genieAnchor = snap.furniture.firstOrNull { it.kind == FurnitureKind.GENIE_NPC }
            if (genieAnchor != null && isVisibleHoriz(genieAnchor.worldX, genieAnchor.worldZ, maxPropDist, 2.4f)) {
                characterRenderer.drawGenieNpc(genieAnchor.worldX, ManorMap.floorBaseY(0), genieAnchor.worldZ, genieAnchor.facingYaw, menuTimeSec)
            }
        }

        // 5. Hiding Wardrobes
        for (spot in snap.hidingSpots) {
            if (!containsFloor(visibleFloors, visCount, spot.floor)) continue
            if (!isVisibleHoriz(spot.worldX, spot.worldZ, maxPropDist, 1.8f)) continue
            propRenderer.drawHidingSpot(spot)
        }

        // 6. Noise Floor Traps
        val trapDist = if (cullingOff) 999f else maxPropDist * 0.78f
        for (trap in snap.floorTraps) {
            if (!containsFloor(visibleFloors, visCount, trap.floor)) continue
            if (!isVisibleHoriz(trap.x, trap.z, trapDist, 1.6f)) continue
            propRenderer.drawFloorTrap(trap)
        }

        // 7. World Items & Thrown Projectiles (keep Staircase B items visible from both Floor 1 and Floor 2!)
        val itemDist = if (cullingOff) 999f else maxPropDist * 0.90f
        val stairBVisible = containsFloor(visibleFloors, visCount, 1) || containsFloor(visibleFloors, visCount, 2)
        for (item in snap.items) {
            if (item.collected || !item.revealed) continue
            val (itx, itz) = ManorMap.worldToTile(item.worldX, item.worldZ)
            val onStairB = (item.floor == 1 || item.floor == 2) && ManorMap.isStairBTile(itx, itz)
            if (!containsFloor(visibleFloors, visCount, item.floor) && !(onStairB && stairBVisible)) continue
            if (!isVisibleHoriz(item.worldX, item.worldZ, itemDist, 1.4f)) continue
            propRenderer.drawWorldItem(item, snap.timeSec)
        }
        for (proj in snap.projectiles) {
            val (ptx, ptz) = ManorMap.worldToTile(proj.x, proj.z)
            val onStairB = (proj.floor == 1 || proj.floor == 2) && ManorMap.isStairBTile(ptx, ptz)
            if (!containsFloor(visibleFloors, visCount, proj.floor) && !(onStairB && stairBVisible)) continue
            propRenderer.drawProjectile(proj)
        }

        // 8. Characters & Cutscene Props (Opaque pass first, then batched Contact Shadows)
        if (snap.mode == GameScreenMode.INTRO) {
            val fy = ManorMap.floorBaseY(1)
            val (doorX, doorZ) = ManorMap.tileCenter(10, 14)
            val t = snap.intro.timer
            // Draw PS1 Delivery Car outside South manor entrance (driving North in 0..3.2s, parked afterwards)
            val driveU = (t / 3.2f).coerceIn(0f, 1f)
            val easedDrive = 1f - (1f - driveU) * (1f - driveU)
            val carZ = (doorZ + 10.6f) - easedDrive * 3.8f
            val engVib = if (t < 3.25f) sin(t * 36f) * 0.008f else 0f
            propRenderer.drawDeliveryCar(doorX, fy, carZ, engVib, headlightsOn = t < 5.5f)

            // Ambush inhabitants inside the dark Grand Main Hall (visible once door opens at t >= 9.6s!)
            if (t >= 9.4f) {
                val lungeU = ((t - 11.8f) / 2.2f).coerceIn(0f, 1f)
                val nosf = EnemyEntity(
                    id = "intro_nosf",
                    type = EnemyType.NOSFERATU,
                    floor = 1,
                    x = doorX,
                    z = (doorZ - 6.4f) + lungeU * 2.95f,
                    yaw = 0f,
                    speedPatrol = 2.0f,
                    speedChase = 3.2f,
                    sightRange = 0f,
                    hearingRange = 0f,
                    catchRadius = 1.0f,
                    aiState = if (lungeU > 0.05f) EnemyAiState.CHASE else EnemyAiState.PATROL,
                    animPhase = t * 7.5f
                )
                val worker = EnemyEntity(
                    id = "intro_worker",
                    type = EnemyType.GUEST_WORKER,
                    floor = 1,
                    x = doorX - 1.45f + lungeU * 0.45f,
                    z = (doorZ - 5.8f) + lungeU * 2.20f,
                    yaw = 0.28f,
                    speedPatrol = 1.8f,
                    speedChase = 2.8f,
                    sightRange = 0f,
                    hearingRange = 0f,
                    catchRadius = 1.0f,
                    aiState = if (lungeU > 0.05f) EnemyAiState.CHASE else EnemyAiState.PATROL,
                    animPhase = t * 6.5f
                )
                val skel = EnemyEntity(
                    id = "intro_skel",
                    type = EnemyType.SKELETON_GARDEN,
                    floor = 1,
                    x = doorX + 1.45f - lungeU * 0.45f,
                    z = (doorZ - 5.9f) + lungeU * 2.15f,
                    yaw = -0.28f,
                    speedPatrol = 1.6f,
                    speedChase = 2.4f,
                    sightRange = 0f,
                    hearingRange = 0f,
                    catchRadius = 1.0f,
                    aiState = if (lungeU > 0.05f) EnemyAiState.CHASE else EnemyAiState.PATROL,
                    animPhase = t * 7.0f
                )
                characterRenderer.drawEnemyOpaque(nosf, t)
                characterRenderer.drawEnemyOpaque(worker, t)
                characterRenderer.drawEnemyOpaque(skel, t)
                characterRenderer.drawEnemyShadow(nosf)
                characterRenderer.drawEnemyShadow(worker)
                characterRenderer.drawEnemyShadow(skel)
            }
            // Held courier delivery parcel carried from the car up into the grand manor hall and dropped on ambush!
            if (t >= 3.25f) {
                val dropProgress = ((t - 12.05f) / 0.85f).coerceIn(0f, 1f)
                propRenderer.drawHeldIntroParcel(
                    camX = camX,
                    eyeY = eyeY,
                    camZ = camZ,
                    lookX = lookX,
                    lookY = lookY,
                    lookZ = lookZ,
                    timeSec = t,
                    stage = snap.intro.stage,
                    dropProgress = dropProgress
                )
            }
        } else if (snap.mode == GameScreenMode.DEATH_CUTSCENE && snap.deathCutscene != null) {
            val dc = snap.deathCutscene
            val t = dc.timer
            when (dc.kind) {
                DeathCutsceneKind.BOMB_EXECUTION -> {
                    val fy = ManorMap.floorBaseY(0)
                    val (bx, bz) = ManorMap.tileCenter(10, 14)
                    val urgency = (t / 3.55f).coerceIn(0f, 1f)
                    propRenderer.drawCutsceneBomb(bx, fy, bz + 0.36f, t, urgency)
                    // Captor steps back ominously into shadow as fuse burns down!
                    val backOff = (t / 2.6f).coerceIn(0f, 1f)
                    val captor = EnemyEntity(
                        id = "death_captor",
                        type = dc.killerType,
                        floor = 0,
                        x = bx + 0.15f,
                        z = bz - 0.55f - backOff * 1.15f,
                        yaw = 0f,
                        speedPatrol = 1.8f,
                        speedChase = 2.8f,
                        sightRange = 0f,
                        hearingRange = 0f,
                        catchRadius = 1.0f,
                        aiState = EnemyAiState.INSPECTING,
                        animPhase = t * 4.5f
                    )
                    characterRenderer.drawEnemyOpaque(captor, t)
                    characterRenderer.drawEnemyShadow(captor)
                }
                DeathCutsceneKind.GIANT_SWALLOW -> {
                    val (mx, mz) = ManorMap.tileCenter(5, 4)
                    val giant = EnemyEntity(
                        id = "death_giant",
                        type = EnemyType.MINE_GIANT,
                        floor = 0,
                        x = mx,
                        z = mz - 0.20f,
                        yaw = 0f,
                        speedPatrol = 2.0f,
                        speedChase = 3.2f,
                        sightRange = 0f,
                        hearingRange = 0f,
                        catchRadius = 1.2f,
                        aiState = EnemyAiState.CHASE,
                        animPhase = t * 5.2f
                    )
                    characterRenderer.drawEnemyOpaque(giant, t)
                    characterRenderer.drawEnemyShadow(giant)
                }
                DeathCutsceneKind.COOK_FEAST -> {
                    val (kx, kz) = ManorMap.tileCenter(ManorMap.KITCHEN_TABLE_TILE.first, ManorMap.KITCHEN_TABLE_TILE.second)
                    val cook = EnemyEntity(
                        id = "death_cook",
                        type = EnemyType.FAT_COOK,
                        floor = 2,
                        x = kx + 1.15f,
                        z = kz - 0.08f,
                        yaw = -PI.toFloat() * 0.5f,
                        speedPatrol = 1.8f,
                        speedChase = 2.8f,
                        sightRange = 0f,
                        hearingRange = 0f,
                        catchRadius = 1.0f,
                        aiState = if (t < 2.3f) EnemyAiState.PASSIVE_WORK else EnemyAiState.CHASE,
                        animPhase = t * 8.5f
                    )
                    characterRenderer.drawEnemyOpaque(cook, t)
                    characterRenderer.drawEnemyShadow(cook)
                }
            }
        } else if (snap.mode == GameScreenMode.LOBBY) {
            if (snap.difficulty != DifficultyLevel.GHOST) {
                val t = menuTimeSec
                for (baseEnemy in lobbyShowcaseBase) {
                    val visible = when (baseEnemy.type) {
                        EnemyType.NOSFERATU -> snap.settings.enemyNosferatuEnabled
                        EnemyType.SKELETON_MAIN -> snap.settings.enemySkeletonEnabled
                        EnemyType.GUEST_WORKER -> snap.settings.enemyWorkerEnabled
                        else -> false
                    }
                    if (!visible) continue
                    // Completely stationary pose — subtle breathing only, zero walking or head roaming
                    characterRenderer.drawEnemyOpaque(baseEnemy, t)
                }
                for (baseEnemy in lobbyShowcaseBase) {
                    val visible = when (baseEnemy.type) {
                        EnemyType.NOSFERATU -> snap.settings.enemyNosferatuEnabled
                        EnemyType.SKELETON_MAIN -> snap.settings.enemySkeletonEnabled
                        EnemyType.GUEST_WORKER -> snap.settings.enemyWorkerEnabled
                        else -> false
                    }
                    if (!visible) continue
                    characterRenderer.drawEnemyShadow(baseEnemy)
                }
            }
        } else {
            for (enemy in snap.enemies) {
                if (!containsFloor(visibleFloors, visCount, enemy.floor)) continue
                if (!isVisibleHoriz(enemy.x, enemy.z, maxPropDist + 6f, 2.6f)) continue
                characterRenderer.drawEnemyOpaque(enemy, snap.timeSec, snap.settings.cuteSpiderMode)
            }
            for (swarm in snap.bats) {
                if (!containsFloor(visibleFloors, visCount, swarm.floor)) continue
                if (!isVisibleHoriz(swarm.x, swarm.z, maxPropDist, 2.0f)) continue
                characterRenderer.drawBatSwarm(swarm, snap.timeSec)
            }
            // Batched translucent shadows after all opaque character draws
            for (enemy in snap.enemies) {
                if (!containsFloor(visibleFloors, visCount, enemy.floor)) continue
                if (!isVisibleHoriz(enemy.x, enemy.z, maxPropDist + 2f, 2.2f)) continue
                characterRenderer.drawEnemyShadow(enemy)
            }
        }

        // 9. Translucent Torch Flames
        propRenderer.drawTorchFlames(activeFloor, snap.timeSec)

        // 10. First-Person Hands (100% locked to camera yaw/pitch with smooth responsive inertia sway)
        if (snap.mode == GameScreenMode.PLAYING && !player.isHiding) {
            if (!swayInitialized) {
                swayInitialized = true
                prevPlayerYaw = player.yaw
                prevPlayerPitch = player.pitch
                handSwayYaw = 0f
                handSwayPitch = 0f
            } else {
                var dYaw = player.yaw - prevPlayerYaw
                while (dYaw > 3.1415927f) dYaw -= 6.2831855f
                while (dYaw < -3.1415927f) dYaw += 6.2831855f
                val dPitch = player.pitch - prevPlayerPitch
                prevPlayerYaw = player.yaw
                prevPlayerPitch = player.pitch
                handSwayYaw = (handSwayYaw * 0.80f - dYaw * 16f).coerceIn(-5.5f, 5.5f)
                handSwayPitch = (handSwayPitch * 0.80f - dPitch * 14f).coerceIn(-4.0f, 4.0f)
            }
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            characterRenderer.drawFirstPersonHands(
                camX = camX, camY = eyeY, camZ = camZ,
                yawRad = player.yaw, pitchRad = player.pitch,
                bobPhase = player.walkBobPhase,
                timeSec = snap.timeSec,
                hasFlashlight = false,
                flashlightOn = false,
                heldItem = snap.heldItem,
                gunRecoil = player.gunRecoilTimer,
                gunReload = player.gunReloadTimer,
                loadedDarts = player.gunLoadedDarts,
                swayYawDeg = handSwayYaw,
                swayPitchDeg = handSwayPitch,
                knifeSwingTimer = player.knifeSwingTimer
            )
        } else {
            swayInitialized = false
        }
    }

    private fun containsFloor(arr: IntArray, count: Int, floor: Int): Boolean {
        for (i in 0 until count) if (arr[i] == floor) return true
        return false
    }

    private fun uploadNearestFloorLights(
        floor: Int,
        camX: Float,
        camZ: Float,
        timeSec: Float,
        maxActiveLights: Int = 4,
        puzzle: com.example.game.model.PuzzleProgress = com.example.game.model.PuzzleProgress(),
        isLobbyShowcase: Boolean = false
    ) {
        for (i in 0 until 4) {
            bestLights[i] = null
            bestLightDists[i] = Float.MAX_VALUE
        }

        for (t in ManorMap.TORCH_LIGHTS) {
            if (t.floor != floor) continue
            val dx = t.x - camX
            val dz = t.z - camZ
            val d2 = dx * dx + dz * dz
            for (slot in 0 until 4) {
                if (d2 < bestLightDists[slot]) {
                    for (shift in 3 downTo slot + 1) {
                        bestLightDists[shift] = bestLightDists[shift - 1]
                        bestLights[shift] = bestLights[shift - 1]
                    }
                    bestLightDists[slot] = d2
                    bestLights[slot] = t
                    break
                }
            }
        }

        val fallbackY = ManorMap.floorBaseY(floor) + 2.2f
        val (efx, efz) = ManorMap.tileCenter(ManorMap.ELECTRIC_FENCE_GATE_TILE.first, ManorMap.ELECTRIC_FENCE_GATE_TILE.second)
        val fenceNear = com.example.game.model.BETA_010_ACTIVE && floor == 1 && puzzle.fencePowered && !puzzle.fenceOpened &&
            ((efx - camX) * (efx - camX) + (efz - camZ) * (efz - camZ) < 16f * 16f)
        val (doorX, doorZ) = ManorMap.tileCenter(10, 14)
        for (i in 0 until 4) {
            if (isLobbyShowcase && i == 0) {
                // Dedicated warm front-porch key light so all active lobby characters are crystal-clear
                GLES20.glUniform3f(uPointLightPos[i], doorX + 0.15f, ManorMap.floorBaseY(1) + 2.75f, doorZ + 3.25f)
                GLES20.glUniform3f(uPointLightCol[i], 1.18f, 1.04f, 0.88f)
                continue
            }
            if (fenceNear && i == maxActiveLights - 1) {
                val arc = 0.72f + 0.28f * sin(timeSec * 14.5f)
                GLES20.glUniform3f(uPointLightPos[i], efx, ManorMap.floorBaseY(1) + 1.65f, efz)
                GLES20.glUniform3f(uPointLightCol[i], 0.24f * arc, 0.92f * arc, 1.35f * arc)
                continue
            }
            val l = if (i < maxActiveLights) bestLights[i] else null
            if (l != null) {
                val flick = if (l.wallDx == 0f && l.wallDz == 0f) {
                    if (com.example.game.model.BETA_010_ACTIVE) 0.95f + sin(timeSec * (6.0f + i * 1.1f) + l.x * 0.5f) * 0.05f else 1.0f
                } else {
                    0.88f + sin(timeSec * (8.6f + i * 1.4f) + l.x * 0.7f) * 0.12f
                }
                GLES20.glUniform3f(uPointLightPos[i], l.x, l.y, l.z)
                GLES20.glUniform3f(uPointLightCol[i], l.r * flick, l.g * flick, l.b * flick)
            } else {
                GLES20.glUniform3f(uPointLightPos[i], camX, fallbackY, camZ)
                GLES20.glUniform3f(uPointLightCol[i], 0f, 0f, 0f)
            }
        }
    }

    private fun isVisibleHoriz(wx: Float, wz: Float, maxDist: Float, pad: Float): Boolean {
        val dx = wx - cullCamX
        val dz = wz - cullCamZ
        val d2 = dx * dx + dz * dz
        val maxR = maxDist + pad
        if (d2 > maxR * maxR) return false
        val nearR = pad + 2.4f
        if (d2 < nearR * nearR) return true
        val forwardDot = dx * cullFwdX + dz * cullFwdZ
        if (forwardDot <= -pad) return false
        // Tight horizontal view-cone cull (~130 deg cone) skips unseen side rooms & props
        return forwardDot + pad > sqrt(d2) * 0.40f
    }

    private fun drawProceduralHorrorSky(
        camX: Float,
        camY: Float,
        camZ: Float,
        timeSec: Float,
        moonX: Float,
        moonY: Float,
        moonZ: Float,
        forestMix: Float,
        shaderQuality: Int,
        exposure: Float
    ) {
        val dome = propRenderer.getSkyDomeMesh()
        if (dome.vertexCount <= 0) return

        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(skyProgram)

        Matrix.setIdentityM(skyModelMatrix, 0)
        Matrix.translateM(skyModelMatrix, 0, camX, camY - 6.0f, camZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, skyModelMatrix, 0)

        GLES20.glUniformMatrix4fv(uSkyMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(uSkyTime, timeSec)
        GLES20.glUniform3f(uSkyMoonDir, moonX, moonY, moonZ)
        GLES20.glUniform1f(uSkyForestMix, forestMix)
        GLES20.glUniform1f(uSkyQuality, shaderQuality.toFloat())
        GLES20.glUniform1f(uSkyExposure, exposure)

        val vbo = dome.ensureUploaded()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glEnableVertexAttribArray(aSkyPos)
        GLES20.glVertexAttribPointer(aSkyPos, 3, GLES20.GL_FLOAT, false, 32, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, dome.vertexCount)

        GLES20.glDisableVertexAttribArray(aSkyPos)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)

        boundTexId = -1
        boundVboId = -1
        activateOpaqueProgram()
    }

    private fun activateOpaqueProgram() {
        GLES20.glUseProgram(opaqueProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(uTexture, 0)
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glUniform1f(uUnlit, if (cachedUnlit) 1f else 0f)
        if (cachedSpec >= 0f) GLES20.glUniform1f(uSpecPower, cachedSpec)
        cachedTintR = -1f
        boundVboId = -1
    }

    private fun setUnlitCached(unlit: Boolean) {
        if (cachedUnlit != unlit) {
            cachedUnlit = unlit
            GLES20.glUniform1f(uUnlit, if (unlit) 1f else 0f)
        }
    }

    private fun setSpecCached(spec: Float) {
        val scaled = spec * currentSpecScale
        if (abs(cachedSpec - scaled) > 0.01f) {
            cachedSpec = scaled
            GLES20.glUniform1f(uSpecPower, scaled)
        }
    }

    private fun drawMeshOpaque(mesh: Mesh, texKind: TextureKind, modelMatrix: FloatArray, r: Float, g: Float, b: Float) {
        if (mesh.vertexCount <= 0) return
        val texId = textures[texKind] ?: return
        if (boundTexId != texId) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            boundTexId = texId
        }
        val vbo = mesh.ensureUploaded()
        if (boundVboId != vbo) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, 32, 0)
            GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 32, 12)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 32, 20)
            boundVboId = vbo
        }
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelMatrix, 1, false, modelMatrix, 0)
        if (cachedTintR != r || cachedTintG != g || cachedTintB != b) {
            cachedTintR = r
            cachedTintG = g
            cachedTintB = b
            GLES20.glUniform3f(uTint, r, g, b)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawMeshTransparent(
        mesh: Mesh, texKind: TextureKind, modelMatrix: FloatArray,
        r: Float, g: Float, b: Float, alpha: Float
    ) {
        if (mesh.vertexCount <= 0) return
        val texId = textures[texKind] ?: return

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        GLES20.glUseProgram(alphaProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(uAlphaTexture, 0)

        val vbo = mesh.ensureUploaded()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glEnableVertexAttribArray(aAlphaPos)
        GLES20.glEnableVertexAttribArray(aAlphaTex)
        GLES20.glVertexAttribPointer(aAlphaPos, 3, GLES20.GL_FLOAT, false, 32, 0)
        GLES20.glVertexAttribPointer(aAlphaTex, 2, GLES20.GL_FLOAT, false, 32, 12)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uAlphaMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(uAlphaTint, r, g, b)
        GLES20.glUniform1f(uAlphaVal, alpha)
        GLES20.glUniform1f(uAlphaExposure, currentExposure)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glDisableVertexAttribArray(aAlphaPos)
        GLES20.glDisableVertexAttribArray(aAlphaTex)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)

        boundTexId = -1
        boundVboId = -1
        activateOpaqueProgram()
    }

    private fun buildProgram(vsSource: String, fsSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSource)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            android.util.Log.e("ManorGlRenderer", "Program link failed: ${GLES20.glGetProgramInfoLog(prog)}")
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compileStatus = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compileStatus, 0)
        if (compileStatus[0] == 0) {
            android.util.Log.e("ManorGlRenderer", "Shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    companion object {
        private const val OPAQUE_VERTEX_SHADER = """
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            attribute vec3 aNormal;
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            uniform vec3 uCameraPos;
            uniform float uAmbientBoost;
            uniform vec3 uMoonDir;
            varying vec2 vTexCoord;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vViewDir;
            varying vec3 vBaseLight;
            varying float vAoScale;
            varying float vCamDist;
            varying float vLocalY;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vec3 wp = worldPos.xyz;
                vec3 N = normalize(mat3(uModelMatrix) * aNormal);
                vec3 toCam = uCameraPos - wp;
                float camDist = length(toCam);
                vec3 V = toCam / max(camDist, 0.001);

                // Floor & Ceiling Contact Ambient Occlusion (sculpted gothic depth @ 60 FPS across all Y including Sub-Basement!)
                float localY = mod(wp.y + 40.0, 4.0);
                float baseAo = mix(0.54, 1.0, smoothstep(0.0, 0.42, localY));
                float ceilAo = 1.0 - smoothstep(2.96, 3.40, localY) * 0.28;
                float contactAo = mix(baseAo * ceilAo, 1.0, max(N.y, 0.0) * 0.48);

                // Rich hemisphere sky/ground bounce + directional moonlight + subtle near-eye fill
                float hemi = N.y * 0.5 + 0.5;
                vec3 skyFill = vec3(uAmbientBoost * 0.86, uAmbientBoost * 0.98, uAmbientBoost * 1.38);
                vec3 groundFill = vec3(uAmbientBoost * 0.48, uAmbientBoost * 0.46, uAmbientBoost * 0.58);
                float moonDiff = max(dot(N, uMoonDir), 0.0);
                float eyeBounce = 1.0 / (1.0 + 0.16 * camDist + 0.042 * camDist * camDist);
                float viewDiff = max(dot(N, V), 0.0);

                vec3 baseL = (mix(groundFill, skyFill, hemi) + vec3(0.24, 0.30, 0.48) * moonDiff) * contactAo;
                baseL += vec3(0.24, 0.27, 0.38) * (0.52 + 0.48 * viewDiff) * eyeBounce * (0.60 + 0.40 * contactAo);

                vWorldPos = wp;
                vNormal = N;
                vViewDir = V;
                vTexCoord = aTexCoord;
                vBaseLight = baseL;
                vAoScale = 0.72 + 0.28 * contactAo;
                vCamDist = camDist;
                vLocalY = localY;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val OPAQUE_FRAGMENT_SHADER = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexture;
            uniform vec3 uTint;
            uniform float uUnlit;
            uniform float uSpecPower;
            uniform vec3 uMoonDir;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uRimColor;
            uniform vec3 uMistColor;
            uniform float uMistStrength;
            uniform float uTime;
            uniform float uShaderQuality;
            uniform float uExposure;
            uniform vec3 uPointLightPos0;
            uniform vec3 uPointLightCol0;
            uniform vec3 uPointLightPos1;
            uniform vec3 uPointLightCol1;
            uniform vec3 uPointLightPos2;
            uniform vec3 uPointLightCol2;
            uniform vec3 uPointLightPos3;
            uniform vec3 uPointLightCol3;
            varying vec2 vTexCoord;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vViewDir;
            varying vec3 vBaseLight;
            varying float vAoScale;
            varying float vCamDist;
            varying float vLocalY;

            vec3 evalPointLight(vec3 lPos, vec3 lCol, vec3 N, vec3 V, float specP, float floorGloss) {
                vec3 d = lPos - vWorldPos;
                float dist2 = dot(d, d);
                if (dist2 > 196.0) return vec3(0.0);
                float invDist = inversesqrt(max(dist2, 0.0001));
                float dist = dist2 * invDist;
                vec3 L = d * invDist;
                float att = 1.0 / (1.0 + 0.088 * dist + 0.028 * dist2);
                float rawNdl = dot(N, L);
                // Smooth warm candle wrap lighting for rich gothic architectural relief
                float wrapDiff = max((rawNdl + 0.18) / 1.18, 0.0);
                float ndl = max(rawNdl, 0.0);
                vec3 specCol = vec3(0.0);
                float effSpec = max(specP, floorGloss);
                if (effSpec > 0.03 && ndl > 0.0) {
                    vec3 H = normalize(L + V);
                    float ndh = max(dot(N, H), 0.0);
                    float s2 = ndh * ndh;
                    float s4 = s2 * s2;
                    float s16 = s4 * s4 * s4 * s4;
                    float s32 = s16 * s16;
                    // Dual-lobe specular: crisp brass/wax highlight + broad satin wood/stone sheen
                    float specAmt = (s32 * 0.78 + s16 * 0.42 + s4 * 0.16) * effSpec;
                    specCol = mix(lCol, vec3(1.0, 0.96, 0.88), 0.36) * specAmt;
                }
                return (lCol * (wrapDiff * 1.16 + 0.04) + specCol) * att;
            }

            vec3 acesFilmic(vec3 x) {
                vec3 v = max(x, vec3(0.0));
                return clamp((v * (2.51 * v + 0.03)) / (v * (2.43 * v + 0.59) + 0.14), 0.0, 1.0);
            }

            void main() {
                vec4 texel = texture2D(uTexture, vTexCoord);
                vec3 baseColor = texel.rgb * uTint;
                if (uUnlit > 0.5) {
                    vec3 unlitCol = acesFilmic(baseColor * 1.20) * uExposure;
                    gl_FragColor = vec4(unlitCol, 1.0);
                    return;
                }

                vec3 geomN = normalize(vNormal);
                vec3 V = normalize(vViewDir);
                vec3 N = geomN;

                // 3-Tap Micro-Bump Relief Normal Perturbation + Crevice AO (0=Off, 1=Low, 2=Medium, 3=High)
                float detailFade = clamp(1.0 - vCamDist / 10.5, 0.0, 1.0);
                float bumpAmt = (uShaderQuality > 2.5 ? 1.80 : (uShaderQuality > 1.5 ? 1.05 : 0.0)) * detailFade;
                float microCrevice = 1.0;
                float lumC = dot(texel.rgb, vec3(0.299, 0.587, 0.114));
                if (bumpAmt > 0.02) {
                    vec3 texR = texture2D(uTexture, vTexCoord + vec2(0.0038, 0.0)).rgb;
                    vec3 texU = texture2D(uTexture, vTexCoord + vec2(0.0, 0.0038)).rgb;
                    float lumR = dot(texR, vec3(0.299, 0.587, 0.114));
                    float lumU = dot(texU, vec3(0.299, 0.587, 0.114));
                    float dX = (lumR - lumC) * bumpAmt;
                    float dY = (lumU - lumC) * bumpAmt;
                    vec3 upRef = abs(geomN.y) < 0.90 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
                    vec3 T = normalize(cross(upRef, geomN));
                    vec3 B = cross(geomN, T);
                    N = normalize(geomN - T * dX - B * dY);
                    microCrevice = clamp(0.82 + lumC * 0.30, 0.76, 1.10);
                }

                // Subtle damp stone / waxed hardwood floor sheen on High shader
                float floorGloss = (uShaderQuality > 2.5 && geomN.y > 0.75) ? (0.18 + lumC * 0.14) : 0.0;

                vec3 ptLight = vec3(0.0);
                if (uPointLightCol0.r + uPointLightCol0.g + uPointLightCol0.b > 0.002) {
                    ptLight += evalPointLight(uPointLightPos0, uPointLightCol0, N, V, uSpecPower, floorGloss);
                }
                if (uPointLightCol1.r + uPointLightCol1.g + uPointLightCol1.b > 0.002) {
                    ptLight += evalPointLight(uPointLightPos1, uPointLightCol1, N, V, uSpecPower, floorGloss);
                }
                if (uPointLightCol2.r + uPointLightCol2.g + uPointLightCol2.b > 0.002) {
                    ptLight += evalPointLight(uPointLightPos2, uPointLightCol2, N, V, uSpecPower, floorGloss);
                }
                if (uPointLightCol3.r + uPointLightCol3.g + uPointLightCol3.b > 0.002) {
                    ptLight += evalPointLight(uPointLightPos3, uPointLightCol3, N, V, uSpecPower, floorGloss);
                }

                // Per-pixel directional moonlight relief & sculpted specular glint (disabled when Shader = Off)
                float moonNdl = max(dot(N, uMoonDir), 0.0);
                vec3 moonH = normalize(uMoonDir + V);
                float mSpec = max(dot(N, moonH), 0.0);
                float mSpec4 = mSpec * mSpec * mSpec * mSpec;
                float mSpec16 = mSpec4 * mSpec4 * mSpec4 * mSpec4;
                vec3 moonHighlight = (uShaderQuality > 0.5)
                    ? uRimColor * ((mSpec16 * 0.70 + mSpec4 * 0.16) * (uSpecPower * 0.58 + floorGloss * 0.45) + moonNdl * 0.11)
                    : vec3(0.0);

                // Dramatic per-pixel Fresnel Rim Lighting (disabled when Shader = Off)
                float fresnel = 1.0 - max(dot(N, V), 0.0);
                float rimPower = fresnel * fresnel * fresnel;
                float rimScale = (uShaderQuality > 2.5 ? 0.38 : (uShaderQuality > 1.5 ? 0.24 : (uShaderQuality > 0.5 ? 0.12 : 0.0)));
                float rimFactor = rimPower * rimScale * (0.45 + 0.55 * (N.y * 0.5 + 0.5));
                vec3 rimGlow = uRimColor * rimFactor * vAoScale;

                vec3 litColor = baseColor * (vBaseLight * microCrevice + ptLight * vAoScale) + (moonHighlight + rimGlow) * (0.34 + 0.66 * baseColor);

                // Height-aware Exponential Volumetric Distance Fog + Drifting Ground Mist
                float expFog = clamp(1.0 - exp(-max(vCamDist - 4.2, 0.0) * uFogDensity), 0.0, 0.88);
                vec3 col = mix(litColor, uFogColor, expFog);

                if (uShaderQuality > 1.5 && uMistStrength > 0.01) {
                    float heightMask = 1.0 - smoothstep(0.04, 1.50, vLocalY);
                    float distMask = smoothstep(2.0, 15.5, vCamDist);
                    float wave = 0.60 + 0.40 * sin(vWorldPos.x * 0.52 + uTime * 0.48) * cos(vWorldPos.z * 0.50 - uTime * 0.38);
                    float mistFactor = clamp(heightMask * distMask * wave * uMistStrength, 0.0, 0.56);
                    col = mix(col, uMistColor, mistFactor);
                }

                // ACES Filmic Tone Mapping + Gothic Color Harmony + Smooth Exposure
                vec3 graded = acesFilmic(col * 1.19);
                float luma = dot(graded, vec3(0.299, 0.587, 0.114));
                graded = mix(graded * vec3(0.93, 0.96, 1.05), graded * vec3(1.05, 1.01, 0.96), smoothstep(0.16, 0.74, luma));
                gl_FragColor = vec4(clamp(graded * uExposure, 0.0, 1.0), 1.0);
            }
        """

        private const val SKY_VERTEX_SHADER = """
            attribute vec3 aPosition;
            uniform mat4 uMvpMatrix;
            varying vec3 vLocalDir;
            void main() {
                vLocalDir = aPosition;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val SKY_FRAGMENT_SHADER = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform float uTime;
            uniform vec3 uMoonDir;
            uniform float uForestMix;
            uniform float uShaderQuality;
            uniform float uExposure;
            varying vec3 vLocalDir;

            float hash21(vec2 p) {
                vec3 p3 = fract(vec3(p.xyx) * 0.1031);
                p3 += dot(p3, p3.yzx + 33.33);
                return fract((p3.x + p3.y) * p3.z);
            }

            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
            }

            float fbm3(vec2 p) {
                float v = 0.0;
                float a = 0.52;
                v += a * vnoise(p); p = p * 2.04 + vec2(17.1, 31.7); a *= 0.5;
                v += a * vnoise(p); p = p * 2.03 + vec2(43.2, 11.4); a *= 0.5;
                v += a * vnoise(p);
                return v;
            }

            void main() {
                vec3 dir = normalize(vLocalDir);
                vec3 mDir = normalize(uMoonDir);
                float y = clamp(dir.y, -0.25, 1.0);

                // 1. Deep Atmospheric Gothic Night Dome Gradient (Manor Indigo-Crimson vs Forest Abyssal Emerald)
                vec3 zenithManor = vec3(0.008, 0.011, 0.036);
                vec3 midManor = vec3(0.032, 0.052, 0.128);
                vec3 horizManor = vec3(0.115, 0.078, 0.156);

                vec3 zenithForest = vec3(0.006, 0.018, 0.024);
                vec3 midForest = vec3(0.020, 0.078, 0.076);
                vec3 horizForest = vec3(0.044, 0.172, 0.128);

                vec3 zenithCol = mix(zenithManor, zenithForest, uForestMix);
                vec3 midCol = mix(midManor, midForest, uForestMix);
                vec3 horizCol = mix(horizManor, horizForest, uForestMix);

                float lowBand = smoothstep(-0.04, 0.25, y);
                float highBand = smoothstep(0.18, 0.86, y);
                vec3 sky = mix(horizCol, midCol, lowBand);
                sky = mix(sky, zenithCol, highBand);

                // Subtle nocturnal horizon glow
                float horizGlow = exp(-abs(y - 0.025) * 13.0);
                sky += mix(vec3(0.13, 0.035, 0.085), vec3(0.02, 0.15, 0.10), uForestMix) * horizGlow * 0.62;

                // 2. Diagonal Milky Way Dust Rift & Deep Nebula Glow
                if (y > 0.06 && uShaderQuality > 1.5) {
                    vec2 spM = dir.xz / (max(y, 0.0) + 0.42);
                    float galacticPlane = 1.0 - smoothstep(0.0, 0.62, abs(dir.y * 0.48 - dir.x * 0.68 + dir.z * 0.46));
                    float dust = fbm3(spM * 1.45 + vec2(3.1, 7.4));
                    float darkRift = smoothstep(0.38, 0.70, fbm3(spM * 3.10 + vec2(11.2, 4.9)));
                    vec3 mwCol = mix(vec3(0.055, 0.072, 0.145), vec3(0.032, 0.118, 0.095), uForestMix);
                    sky += mwCol * galacticPlane * smoothstep(0.32, 0.82, dust) * (1.0 - darkRift * 0.55) * smoothstep(0.08, 0.35, y) * 0.85;
                }

                // 3. Multi-Ring Atmospheric Moonlight Scattering & Rayleigh Moonbow Corona (strictly radial!)
                float moonDot = dot(dir, mDir);
                float moonClamped = max(moonDot, 0.0001);
                float broadScatter = pow(moonClamped, 5.5);
                float midHalo = pow(moonClamped, 36.0);
                float tightCorona = pow(moonClamped, 195.0);
                float ringD = (moonDot - 0.968) * 44.0;
                float outerRing = exp(-(ringD * ringD)) * 0.14;
                vec3 moonTint = mix(vec3(0.66, 0.80, 1.0), vec3(0.56, 1.0, 0.84), uForestMix);
                vec3 warmRing = mix(vec3(0.58, 0.54, 0.88), vec3(0.36, 0.84, 0.72), uForestMix);
                sky += moonTint * (broadScatter * 0.25 + midHalo * 0.44 + tightCorona * 0.82) + warmRing * outerRing;

                // 4. Spectral Aurora Curtains in Part 2 Dark Forest & High Twilight Airglow in Manor
                if (y > 0.05 && uShaderQuality > 1.5) {
                    vec2 aurUv = dir.xz / (y + 0.26);
                    float wave1 = sin(aurUv.x * 2.3 + uTime * 0.26 + sin(aurUv.y * 1.8 - uTime * 0.17));
                    float wave2 = sin(aurUv.x * 4.7 - uTime * 0.19 + aurUv.y * 2.2);
                    float curtain = smoothstep(0.38, 0.96, wave1 * 0.68 + wave2 * 0.32);
                    float vertFade = smoothstep(0.06, 0.26, y) * (1.0 - smoothstep(0.50, 0.90, y));
                    vec3 aurCol = mix(vec3(0.11, 0.15, 0.36) * 0.28, vec3(0.10, 0.64, 0.42) * 0.52, uForestMix);
                    sky += aurCol * curtain * vertFade;
                }

                // 5. Multi-Magnitude Pinpoint Twinkling Starfield (strictly circular dots — ZERO crosses!)
                float starMask = smoothstep(0.05, 0.25, y);
                if (starMask > 0.01) {
                    vec2 sp = dir.xz / (max(y, 0.0) + 0.36);
                    // Tier 1: Bright navigational stars with colored blackbody tint
                    vec2 cell1 = floor(sp * 38.0);
                    vec2 f1 = fract(sp * 38.0) - 0.5;
                    float h1 = hash21(cell1);
                    if (h1 > 0.952) {
                        vec2 off1 = (vec2(hash21(cell1 + 3.1), hash21(cell1 + 7.7)) - 0.5) * 0.52;
                        float dist1 = length(f1 - off1);
                        float pt1 = smoothstep(0.18, 0.015, dist1);
                        float glow1 = exp(-dist1 * 12.0) * 0.36;
                        float twinkle1 = 0.60 + 0.40 * sin(uTime * (2.1 + h1 * 4.4) + h1 * 62.0);
                        vec3 sCol1 = mix(vec3(0.74, 0.86, 1.0), vec3(1.0, 0.90, 0.74), fract(h1 * 19.0));
                        sky += sCol1 * (pt1 + glow1) * twinkle1 * starMask * 1.25;
                    }
                    // Tier 2: Crisp secondary stars
                    vec2 cell2 = floor(sp * 78.0);
                    vec2 f2 = fract(sp * 78.0) - 0.5;
                    float h2 = hash21(cell2 + 19.3);
                    if (h2 > 0.942) {
                        float dist2 = length(f2);
                        float pt2 = smoothstep(0.22, 0.03, dist2);
                        float twinkle2 = 0.55 + 0.45 * sin(uTime * 3.0 + h2 * 91.0);
                        sky += vec3(0.72, 0.82, 0.99) * pt2 * twinkle2 * starMask * 0.62;
                    }
                    // Tier 3: Ultra-fine celestial stardust on Standard/Ultra
                    if (uShaderQuality > 0.5) {
                        vec2 cell3 = floor(sp * 136.0);
                        vec2 f3 = fract(sp * 136.0) - 0.5;
                        float h3 = hash21(cell3 + 47.9);
                        if (h3 > 0.955) {
                            float pt3 = smoothstep(0.28, 0.05, length(f3));
                            sky += vec3(0.62, 0.72, 0.90) * pt3 * starMask * 0.32;
                        }
                    }
                }

                // 6. High-Detail Sculpted Cratered Gothic Full Moon (proportional ~4.6 deg disc!)
                float moonDisc = smoothstep(0.9961, 0.9968, moonDot);
                if (moonDisc > 0.001) {
                    vec3 mRight = normalize(cross(vec3(0.0, 1.0, 0.0), mDir));
                    vec3 mUp = cross(mDir, mRight);
                    vec3 delta = dir - mDir * moonDot;
                    vec2 mUv = vec2(dot(delta, mRight), dot(delta, mUp)) * 12.4;
                    float r2 = clamp(dot(mUv, mUv), 0.0, 0.995);
                    vec3 lunarN = normalize(vec3(mUv.x, mUv.y, sqrt(max(1.0 - r2, 0.005))));
                    // Subtle oblique solar illumination reveals crater depth & sunlit eastern rim!
                    vec3 sunDir = normalize(vec3(0.46, 0.28, 0.84));
                    float solar = 0.56 + 0.44 * max(dot(lunarN, sunDir), 0.0);
                    float maria = fbm3(mUv * 2.5 + vec2(2.4, 1.3));
                    float mareDark = mix(0.62, 1.06, smoothstep(0.28, 0.70, maria));
                    // Circular impact crater rims & bright ejecta
                    float dC1 = length(mUv - vec2(-0.28, 0.22));
                    float c1 = smoothstep(0.18, 0.14, dC1) * 0.16;
                    float c1r = (dC1 - 0.17) * 26.0;
                    float c1Ring = exp(-(c1r * c1r)) * 0.22;
                    float dC2 = length(mUv - vec2(0.32, -0.26));
                    float c2 = smoothstep(0.13, 0.09, dC2) * 0.14;
                    float c2r = (dC2 - 0.12) * 30.0;
                    float c2Ring = exp(-(c2r * c2r)) * 0.20;
                    float limb = smoothstep(1.02, 0.65, r2) * 0.28 + 0.72;
                    vec3 moonBase = mix(vec3(0.95, 0.97, 1.0), vec3(0.84, 1.0, 0.92), uForestMix);
                    vec3 moonSurface = moonBase * (mareDark - c1 - c2 + c1Ring + c2Ring) * solar * limb * 1.18;
                    sky = mix(sky, moonSurface, moonDisc);
                }

                // 7. Dual-Layer Parallax Storm Clouds with Silver-Lining Scattering & Rare Sheet Lightning
                float cloudMask = smoothstep(0.015, 0.23, y);
                if (cloudMask > 0.01) {
                    vec2 cUv = dir.xz / (max(y, 0.03) + 0.20);
                    float n1 = fbm3(cUv * 0.92 + vec2(uTime * 0.017, -uTime * 0.010));
                    float n2 = (uShaderQuality > 0.5)
                        ? fbm3(cUv * 1.95 + vec2(-uTime * 0.025, uTime * 0.014) + vec2(n1 * 0.48))
                        : n1;
                    float density = smoothstep(0.40, 0.80, n1 * 0.60 + n2 * 0.40) * cloudMask;
                    vec3 darkBelly = mix(vec3(0.022, 0.030, 0.062), vec3(0.016, 0.048, 0.046), uForestMix);
                    vec3 silverEdge = mix(vec3(0.34, 0.42, 0.64), vec3(0.22, 0.56, 0.44), uForestMix);
                    float rimLight = smoothstep(0.18, 0.74, 1.0 - density) * (0.30 + 0.70 * broadScatter);
                    vec3 cloudCol = mix(darkBelly, silverEdge, rimLight) + moonTint * midHalo * 0.55;

                    // Realistic storm-cloud sheet & forked lightning pulses on Medium/High shader quality
                    if (uShaderQuality > 0.5) {
                        float cycle = fract(uTime * 0.11);
                        float fl1 = (cycle - 0.16) * 32.0;
                        float fl2 = (cycle - 0.21) * 44.0;
                        float fl3 = (cycle - 0.62) * 38.0;
                        float flash = exp(-(fl1 * fl1)) + exp(-(fl2 * fl2)) * 0.72 + exp(-(fl3 * fl3)) * 0.65;
                        float cellLight = smoothstep(0.42, 0.88, sin(cUv.x * 0.52 + 1.4) * cos(cUv.y * 0.46 - uTime * 0.05));
                        float boltCore = smoothstep(0.96, 0.998, sin(cUv.x * 5.2 + sin(cUv.y * 6.4) * 0.9)) * flash;
                        vec3 lTint = mix(vec3(0.62, 0.74, 1.0), vec3(0.44, 0.90, 0.76), uForestMix);
                        cloudCol += lTint * (flash * cellLight * 0.72 + boltCore * 0.90);
                    }

                    sky = mix(sky, cloudCol, density * (0.78 - moonDisc * 0.36));
                }

                // 8. Layered Moonlit Alpine Mountain Ranges & Drifting Valley Mist
                if (y < 0.15) {
                    float az = atan(dir.x, -dir.z);
                    float farRidge = 0.062 + 0.048 * sin(az * 3.0 + 0.4) * cos(az * 1.4 + 1.1) + 0.022 * sin(az * 7.0);
                    float nearRidge = 0.030 + 0.032 * cos(az * 4.0 - 0.8) + 0.018 * sin(az * 11.0);
                    float farMask = 1.0 - smoothstep(farRidge - 0.005, farRidge + 0.006, y);
                    float nearMask = 1.0 - smoothstep(nearRidge - 0.004, nearRidge + 0.005, y);

                    vec3 farMtnCol = mix(vec3(0.032, 0.040, 0.078), vec3(0.024, 0.068, 0.060), uForestMix);
                    vec3 nearMtnCol = mix(vec3(0.012, 0.016, 0.034), vec3(0.010, 0.032, 0.028), uForestMix);
                    float valleyMist = smoothstep(farRidge + 0.025, -0.01, y);
                    farMtnCol = mix(farMtnCol, horizCol * 0.78, valleyMist * 0.52);
                    sky = mix(sky, farMtnCol, farMask * 0.82);
                    sky = mix(sky, nearMtnCol, nearMask);
                }

                // Smooth ACES Filmic Highlight Rolloff + Exposure Fade
                vec3 v = max(sky, vec3(0.0));
                vec3 mapped = (v * (2.51 * v + 0.03)) / (v * (2.43 * v + 0.59) + 0.14);
                gl_FragColor = vec4(clamp(mapped * uExposure, 0.0, 1.0), 1.0);
            }
        """

        private const val ALPHA_VERTEX_SHADER = """
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            uniform mat4 uMvpMatrix;
            varying vec2 vTexCoord;
            void main() {
                vTexCoord = aTexCoord;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val ALPHA_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform vec3 uTint;
            uniform float uAlpha;
            uniform float uExposure;
            varying vec2 vTexCoord;
            void main() {
                vec4 texel = texture2D(uTexture, vTexCoord);
                gl_FragColor = vec4(texel.rgb * uTint * uExposure, texel.a * uAlpha);
            }
        """
    }
}
