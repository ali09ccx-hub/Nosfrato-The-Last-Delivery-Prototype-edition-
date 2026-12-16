package com.example.game.render

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.BatSwarm
import com.example.game.model.CaptureCutsceneState
import com.example.game.model.DeathCutsceneKind
import com.example.game.model.DeathCutsceneState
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
    val deathCutscene: DeathCutsceneState? = null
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
    private val uPointLightPos = IntArray(4)
    private val uPointLightCol = IntArray(4)

    private var alphaProgram = 0
    private var aAlphaPos = 0
    private var aAlphaTex = 0
    private var uAlphaMvp = 0
    private var uAlphaTexture = 0
    private var uAlphaTint = 0
    private var uAlphaVal = 0

    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16)

    // Pre-allocated light selection buffers (zero per-frame allocations)
    private val bestLights = arrayOfNulls<ManorMap.TorchLight>(4)
    private val bestLightDists = FloatArray(4)

    private var textures: Map<TextureKind, Int> = emptyMap()
    private lateinit var propRenderer: WorldPropRenderer
    private lateinit var characterRenderer: CharacterModelRenderer

    private var cachedAspect = 1.6f
    private var cachedFov = 68f

    // Per-frame GL state caches
    private var boundTexId = -1
    private var boundVboId = -1
    private var cachedUnlit = false
    private var cachedSpec = -1f

    // Horizontal frustum culling state
    private var cullCamX = 0f
    private var cullCamZ = 0f
    private var cullFwdX = 0f
    private var cullFwdZ = -1f

    // Shader quality specular multiplier, FPS pacer & smooth FPS hand camera-sway state
    private var currentSpecScale = 1.0f
    private var lastFrameNs = 0L
    private var swayInitialized = false
    private var prevPlayerYaw = 0f
    private var prevPlayerPitch = 0f
    private var handSwayYaw = 0f
    private var handSwayPitch = 0f

    // Dedicated Lobby character showcase entities (zero per-frame allocation)
    private val lobbyShowcaseBase: List<EnemyEntity> by lazy {
        val (hx, hz) = ManorMap.tileCenter(ManorMap.LOBBY_CENTER_TILE.first, ManorMap.LOBBY_CENTER_TILE.second)
        fun showcase(id: String, type: EnemyType, x: Float, z: Float, yaw: Float, variant: Int) = EnemyEntity(
            id = id,
            type = type,
            floor = 1,
            x = x,
            z = z,
            yaw = yaw,
            speedPatrol = 0f,
            speedChase = 0f,
            sightRange = 0f,
            hearingRange = 0f,
            catchRadius = 0f,
            aiState = EnemyAiState.INSPECTING,
            inspectionVariant = variant
        )
        listOf(
            showcase("lobby_nosferatu", EnemyType.NOSFERATU, hx, hz - 1.15f, 0f, 0),
            showcase("lobby_assistant", EnemyType.OLD_ASSISTANT, hx - 1.58f, hz - 1.65f, 0.24f, 1),
            showcase("lobby_cook", EnemyType.FAT_COOK, hx + 1.58f, hz - 1.65f, -0.24f, 0),
            showcase("lobby_scientist", EnemyType.MAD_SCIENTIST, hx - 2.95f, hz - 2.30f, 0.40f, 2),
            showcase("lobby_skeleton", EnemyType.SKELETON_MAIN, hx + 2.95f, hz - 2.30f, -0.40f, 1),
            showcase("lobby_giant", EnemyType.MINE_GIANT, hx, hz - 3.05f, 0f, 3)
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

        textures = Ps1Textures.loadAllTextures(context)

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

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        cachedAspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        cachedFov = 68f
        Matrix.perspectiveM(projectionMatrix, 0, cachedFov, cachedAspect, 0.065f, 165f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val snap = snapshotProvider()

        // Smooth FPS cap pacing when user chooses 30 or 45 FPS
        val targetFps = snap.settings.targetFps.coerceIn(30, 60)
        if (targetFps < 60 && lastFrameNs != 0L) {
            val minFrameNs = 1_000_000_000L / targetFps
            val elapsedNs = System.nanoTime() - lastFrameNs
            if (elapsedNs < minFrameNs) {
                val sleepMs = (minFrameNs - elapsedNs) / 1_000_000L
                if (sleepMs > 0L) {
                    try { Thread.sleep(sleepMs) } catch (_: InterruptedException) {}
                }
            }
        }
        lastFrameNs = System.nanoTime()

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
        currentSpecScale = when (snap.settings.shaderQuality) {
            0 -> 0.35f
            1 -> 0.70f
            else -> 1.0f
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
            snap.mode == GameScreenMode.LOBBY -> 56f
            snap.mode == GameScreenMode.TITLE || snap.mode == GameScreenMode.FIRST_LAUNCH_SETUP -> 62f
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

        if (snap.mode == GameScreenMode.FIRST_LAUNCH_SETUP) {
            // Subtle atmospheric dark gothic backdrop behind First-Launch Setup (zero spoilers, zero audio!)
            activeFloor = 1
            showTitleSky = true
            val (gx, gz) = ManorMap.tileCenter(11, 3)
            val fy = ManorMap.floorBaseY(1)
            camX = gx
            camZ = gz + 0.5f
            eyeY = fy + 1.80f
            lookX = gx
            lookY = fy + 3.20f
            lookZ = gz - 8.0f
        } else if (snap.mode == GameScreenMode.TITLE) {
            // 5-Stop Cinematic Live Palace Camera Tour gliding slowly through REAL palace rooms!
            val segmentDuration = 8.5f
            val totalCycle = segmentDuration * 5f
            val cycleTime = ((snap.timeSec % totalCycle) + totalCycle) % totalCycle
            val seg = (cycleTime / segmentDuration).toInt().coerceIn(0, 4)
            val u = ((cycleTime - seg * segmentDuration) / segmentDuration).coerceIn(0f, 1f)
            val smoothU = u * u * (3f - 2f * u)

            when (seg) {
                0 -> {
                    // Stop 0: Floor 1 Grand Main Hall slow pan past crimson carpet & gothic pillars
                    activeFloor = 1
                    val (hx, hz) = ManorMap.tileCenter(ManorMap.LOBBY_CENTER_TILE.first, ManorMap.LOBBY_CENTER_TILE.second)
                    val fy = ManorMap.floorBaseY(1)
                    camX = hx - 2.4f + smoothU * 4.8f
                    camZ = hz + 2.4f - sin(smoothU * 3.14f) * 0.6f
                    eyeY = fy + 1.88f
                    lookX = hx + (smoothU - 0.5f) * 1.4f
                    lookY = fy + 1.55f
                    lookZ = hz - 3.6f
                }
                1 -> {
                    // Stop 1: Floor 1 Moonlit Backyard Garden showcasing ultra-realistic night skybox & mountains!
                    activeFloor = 1
                    showTitleSky = true
                    val (gx, gz) = ManorMap.tileCenter(11, 3)
                    val fy = ManorMap.floorBaseY(1)
                    camX = gx - 2.8f + smoothU * 5.6f
                    camZ = gz + 0.8f
                    eyeY = fy + 1.72f
                    lookX = gx + (smoothU - 0.5f) * 3.5f
                    lookY = fy + 3.45f // Tilted gracefully toward the photorealistic moonlit sky & clouds
                    lookZ = gz - 8.5f
                }
                2 -> {
                    // Stop 2: Floor 2 Royal Banquet Hall & dining table
                    activeFloor = 2
                    val (bx, bz) = ManorMap.tileCenter(11, 4)
                    val fy = ManorMap.floorBaseY(2)
                    camX = bx - 2.6f + smoothU * 5.2f
                    camZ = bz + 0.6f
                    eyeY = fy + 1.92f
                    lookX = bx + (smoothU - 0.5f) * 3.6f
                    lookY = fy + 1.42f
                    lookZ = bz - 4.4f
                }
                3 -> {
                    // Stop 3: Floor 1 Grand Library gliding between towering mahogany bookshelves
                    activeFloor = 1
                    val (lx, lz) = ManorMap.tileCenter(4, 9)
                    val fy = ManorMap.floorBaseY(1)
                    camX = lx - 1.0f + smoothU * 2.0f
                    camZ = lz + 1.8f - smoothU * 2.2f
                    eyeY = fy + 1.78f
                    lookX = lx + 1.2f
                    lookY = fy + 1.62f
                    lookZ = lz - 3.0f
                }
                else -> {
                    // Stop 4: Floor 0 Large Mad Scientist's Laboratory
                    activeFloor = 0
                    val (dx, dz) = ManorMap.tileCenter(17, 6)
                    val fy = ManorMap.floorBaseY(0)
                    camX = dx - 1.8f + smoothU * 3.6f
                    camZ = dz + 1.6f
                    eyeY = fy + 1.72f
                    lookX = dx + (smoothU - 0.5f) * 2.2f
                    lookY = fy + 1.48f
                    lookZ = dz - 3.2f
                }
            }
        } else if (snap.mode == GameScreenMode.LOBBY) {
            // Live 3D Character Showcase in the Real Floor 1 Grand Main Hall!
            activeFloor = 1
            val (hx, hz) = ManorMap.tileCenter(ManorMap.LOBBY_CENTER_TILE.first, ManorMap.LOBBY_CENTER_TILE.second)
            val fy = ManorMap.floorBaseY(1)
            val sway = sin(snap.timeSec * 0.35f) * 0.38f
            camX = hx + sway
            camZ = hz + 3.65f
            eyeY = fy + 1.72f
            lookX = hx + sway * 0.25f
            lookY = fy + 1.50f
            lookZ = hz - 2.0f
        } else if (snap.mode == GameScreenMode.INTRO) {
            // 6-Stage PS1 Horror Opening Cutscene on Floor 1:
            // Car Drive -> Stop & Exit -> Walk to Manor Door (11,5) -> Knock & Wait -> Door Opens & Enter -> Ambush!
            activeFloor = 1
            showTitleSky = true
            val fy = ManorMap.floorBaseY(1)
            val (doorX, doorZ) = ManorMap.tileCenter(11, 5)
            val t = snap.intro.timer

            when {
                t < 3.2f -> {
                    // Stage 0: Inside delivery car driving along moonlit approach toward manor entrance
                    val u = (t / 3.2f).coerceIn(0f, 1f)
                    val eased = 1f - (1f - u) * (1f - u)
                    val carZ = (doorZ - 10.6f) + eased * 3.8f
                    val rumble = sin(t * 28f) * 0.012f * (1f - u * 0.7f)
                    camX = doorX + 0.34f
                    camZ = carZ + 0.05f
                    eyeY = fy + 1.30f + rumble
                    lookX = doorX + sin(t * 0.6f) * 0.25f
                    lookY = fy + 1.56f
                    lookZ = doorZ + 1.2f
                }
                t < 5.0f -> {
                    // Stage 1: Car parked — player opens car door & steps out onto moonlit garden path
                    val u = ((t - 3.2f) / 1.8f).coerceIn(0f, 1f)
                    val smooth = u * u * (3f - 2f * u)
                    val carZ = doorZ - 6.8f
                    camX = doorX + 0.34f + smooth * 0.92f
                    camZ = carZ + 0.05f + smooth * 1.15f
                    eyeY = fy + 1.30f + smooth * 0.34f
                    lookX = doorX + (1f - smooth) * 0.3f
                    lookY = fy + 1.58f + sin(smooth * 3.14f) * 0.14f
                    lookZ = doorZ
                }
                t < 7.8f -> {
                    // Stage 2: Walking up the moonlit garden walkway toward the heavy oak manor door
                    val u = ((t - 5.0f) / 2.8f).coerceIn(0f, 1f)
                    val startX = doorX + 1.26f
                    val startZ = doorZ - 5.60f
                    val endZ = doorZ - 1.32f
                    val bob = abs(sin(t * 6.4f)) * 0.045f
                    camX = startX + (doorX - startX) * (u * 1.35f).coerceAtMost(1f)
                    camZ = startZ + (endZ - startZ) * u
                    eyeY = fy + 1.64f + bob
                    lookX = doorX + sin(t * 1.5f) * 0.14f
                    lookY = fy + 1.68f + sin(u * 3.14f) * 0.22f
                    lookZ = doorZ + 0.5f
                }
                t < 9.8f -> {
                    // Stage 3: Standing before the manor door — knocking and waiting in silence
                    val lt = t - 7.8f
                    val knockNudge = if (lt < 0.7f) sin(lt * 24f) * 0.025f else 0f
                    val glance = if (lt > 0.8f) sin((lt - 0.8f) * 2.4f) * 0.55f else 0f
                    camX = doorX
                    camZ = doorZ - 1.32f
                    eyeY = fy + 1.64f + knockNudge
                    lookX = doorX + glance
                    lookY = fy + 1.56f
                    lookZ = doorZ + 1.2f
                }
                t < 12.0f -> {
                    // Stage 4: Door creaks open & player cautiously steps inside the dark Grand Main Hall
                    val u = ((t - 9.8f) / 2.2f).coerceIn(0f, 1f)
                    val bob = abs(sin(t * 5.2f)) * 0.036f
                    camX = doorX
                    camZ = (doorZ - 1.32f) + u * 3.85f
                    eyeY = fy + 1.64f + bob
                    lookX = doorX + sin(u * 4.2f) * 0.45f
                    lookY = fy + 1.58f
                    lookZ = doorZ + 6.5f
                }
                else -> {
                    // Stage 5: Ambush! Nosferatu & inhabitants lunge from the dark hall -> recoil & blackout!
                    val u = ((t - 12.0f) / 2.8f).coerceIn(0f, 1f)
                    val shake = sin(t * 48f) * (0.04f + u * 0.08f)
                    camX = doorX + shake
                    camZ = (doorZ + 2.53f) - u * 0.45f
                    eyeY = fy + 1.62f - u * 0.55f
                    lookX = doorX + sin(t * 22f) * 0.14f
                    lookY = fy + 1.72f - u * 0.25f
                    lookZ = doorZ + 5.2f
                }
            }
        } else if (snap.mode == GameScreenMode.DEATH_CUTSCENE && snap.deathCutscene != null) {
            val dc = snap.deathCutscene
            val p = (dc.timer / dc.duration).coerceIn(0f, 1f)
            when (dc.kind) {
                DeathCutsceneKind.BOMB_EXECUTION -> {
                    // Basement Corridor (9, 14): player bound low on stone floor facing ticking bomb & captor!
                    activeFloor = 0
                    val fy = ManorMap.floorBaseY(0)
                    val (bx, bz) = ManorMap.tileCenter(9, 14)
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

            camX = player.x + shake
            camZ = player.z
            eyeY = groundY + baseEye + bobY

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

        // Atmospheric lighting across all 6 realms (Basement, Main Hall/Garden, Upper, Third Floor, Yellow Maze, Dark Forest!)
        val inMine = ManorMap.isInMineZone(activeFloor, camX, camZ)
        val inGarden = ManorMap.isInGardenZone(activeFloor, camX, camZ)
        val inYellowMaze = activeFloor == ManorMap.FLOOR_YELLOW_MAZE
        val inDarkForest = activeFloor == ManorMap.FLOOR_DARK_FOREST
        val ambientBoost = when {
            inDarkForest -> 0.28f + snap.settings.brightness * 0.20f
            inYellowMaze -> 0.42f + snap.settings.brightness * 0.18f
            inMine -> 0.25f + snap.settings.brightness * 0.18f
            inGarden -> 0.36f + snap.settings.brightness * 0.18f
            activeFloor == 0 -> 0.30f + snap.settings.brightness * 0.18f
            else -> 0.34f + snap.settings.brightness * 0.18f
        }
        when {
            inDarkForest -> GLES20.glUniform3f(uFogColor, 0.025f, 0.075f, 0.055f)
            inYellowMaze -> GLES20.glUniform3f(uFogColor, 0.165f, 0.135f, 0.042f)
            inMine -> GLES20.glUniform3f(uFogColor, 0.032f, 0.038f, 0.058f)
            inGarden -> GLES20.glUniform3f(uFogColor, 0.056f, 0.072f, 0.125f)
            activeFloor == 3 -> GLES20.glUniform3f(uFogColor, 0.062f, 0.046f, 0.088f)
            activeFloor == 2 -> GLES20.glUniform3f(uFogColor, 0.058f, 0.044f, 0.074f)
            activeFloor == 1 -> GLES20.glUniform3f(uFogColor, 0.052f, 0.052f, 0.086f)
            else -> GLES20.glUniform3f(uFogColor, 0.040f, 0.048f, 0.074f)
        }

        GLES20.glUniform3f(uCameraPos, camX, eyeY, camZ)
        GLES20.glUniform1f(uAmbientBoost, ambientBoost)
        GLES20.glUniform3f(uMoonDir, -0.18f, 0.72f, -0.66f)

        val maxLights = when (snap.settings.shaderQuality) {
            0 -> 2
            1 -> 2
            else -> 4
        }
        uploadNearestFloorLights(activeFloor, camX, camZ, snap.timeSec, maxLights)

        if ((activeFloor == 1 && (inGarden || showTitleSky)) ||
            inDarkForest ||
            (activeFloor == 0 && snap.puzzle.mineWallBreached && inMine)
        ) {
            propRenderer.drawSkyAndMoon(camX, eyeY, camZ, snap.timeSec, snap.settings.shaderQuality)
        }

        val (ptx, ptz) = ManorMap.worldToTile(camX, camZ)
        val nearStairA = ptx in 8..13 && ptz in 8..14
        val nearStairB = ptx in 8..13 && ptz in 12..18
        val nearStairC = ptx in 8..13 && ptz in 8..14

        val visibleFloors = IntArray(3)
        var visCount = 0
        visibleFloors[visCount++] = activeFloor
        if (activeFloor == 0 && nearStairA) visibleFloors[visCount++] = 1
        if (activeFloor == 1 && nearStairA) visibleFloors[visCount++] = 0
        if (activeFloor == 1 && nearStairB) visibleFloors[visCount++] = 2
        if (activeFloor == 2 && nearStairB) visibleFloors[visCount++] = 1
        if (activeFloor == 2 && nearStairC) visibleFloors[visCount++] = 3
        if (activeFloor == 3 && nearStairC) visibleFloors[visCount++] = 2

        val maxPropDist = when (snap.settings.graphicsQuality) {
            GraphicsQuality.HIGH -> 28f
            GraphicsQuality.STANDARD -> 20f
            GraphicsQuality.PERFORMANCE -> 15f
        }

        // 1. Static Per-Floor GPU VBO Batches
        for (i in 0 until visCount) {
            propRenderer.drawFloorStatic(visibleFloors[i])
        }

        // 2. Floor-specific dynamic puzzle structures
        if (containsFloor(visibleFloors, visCount, 0)) {
            propRenderer.drawMineTunnelDynamics(snap.puzzle, snap.timeSec)
        }
        if (containsFloor(visibleFloors, visCount, 1)) {
            propRenderer.drawMountainExitMechanisms(snap.puzzle)
        }

        // 3. Doors (animate main entrance door smoothly open during Opening Cutscene!)
        for (door in snap.doors) {
            if (!containsFloor(visibleFloors, visCount, door.floor)) continue
            val (dx, dz) = ManorMap.tileCenter(door.gridX, door.gridZ)
            if (!isVisibleHoriz(dx, dz, maxPropDist, 2.2f)) continue
            val effectiveDoor = if (snap.mode == GameScreenMode.INTRO && door.id == DoorId.GARDEN_SERVICE_DOOR) {
                door.copy(isMetalBarred = false, isOpen = snap.intro.outerDoorOpen > 0.05f, openProgress = snap.intro.outerDoorOpen)
            } else door
            propRenderer.drawDoor(effectiveDoor)
        }

        // 4. Interactive Furniture
        for (f in snap.furniture) {
            if (!containsFloor(visibleFloors, visCount, f.floor)) continue
            if (!isVisibleHoriz(f.worldX, f.worldZ, maxPropDist, 2.0f)) continue
            propRenderer.drawFurniture(f, snap.timeSec, snap.puzzle)
        }
        // Friendly Genie of the Lantern NPC floating gently above the Floor 0 Lantern Altar!
        if (snap.puzzle.genieSummoned && containsFloor(visibleFloors, visCount, 0)) {
            val genieAnchor = snap.furniture.firstOrNull { it.kind == FurnitureKind.GENIE_NPC }
            if (genieAnchor != null && isVisibleHoriz(genieAnchor.worldX, genieAnchor.worldZ, maxPropDist, 2.4f)) {
                characterRenderer.drawGenieNpc(genieAnchor.worldX, ManorMap.floorBaseY(0), genieAnchor.worldZ, genieAnchor.facingYaw, snap.timeSec)
            }
        }

        // 5. Hiding Wardrobes
        for (spot in snap.hidingSpots) {
            if (!containsFloor(visibleFloors, visCount, spot.floor)) continue
            if (!isVisibleHoriz(spot.worldX, spot.worldZ, maxPropDist, 1.8f)) continue
            propRenderer.drawHidingSpot(spot)
        }

        // 6. Noise Floor Traps
        for (trap in snap.floorTraps) {
            if (!containsFloor(visibleFloors, visCount, trap.floor)) continue
            if (!isVisibleHoriz(trap.x, trap.z, maxPropDist * 0.75f, 1.6f)) continue
            propRenderer.drawFloorTrap(trap)
        }

        // 7. World Items & Thrown Projectiles
        for (item in snap.items) {
            if (item.collected || !item.revealed) continue
            if (!containsFloor(visibleFloors, visCount, item.floor)) continue
            if (!isVisibleHoriz(item.worldX, item.worldZ, maxPropDist * 0.8f, 1.4f)) continue
            propRenderer.drawWorldItem(item)
        }
        for (proj in snap.projectiles) {
            if (!containsFloor(visibleFloors, visCount, proj.floor)) continue
            propRenderer.drawProjectile(proj)
        }

        // 8. Characters & Cutscene Props (Opaque pass first, then batched Contact Shadows)
        if (snap.mode == GameScreenMode.INTRO) {
            val fy = ManorMap.floorBaseY(1)
            val (doorX, doorZ) = ManorMap.tileCenter(11, 5)
            val t = snap.intro.timer
            // Draw PS1 Delivery Car outside manor gate (driving up in 0..3.2s, parked afterwards)
            val driveU = (t / 3.2f).coerceIn(0f, 1f)
            val easedDrive = 1f - (1f - driveU) * (1f - driveU)
            val carZ = (doorZ - 10.6f) + easedDrive * 3.8f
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
                    z = (doorZ + 6.4f) - lungeU * 2.95f,
                    yaw = PI.toFloat(),
                    speedPatrol = 2.0f,
                    speedChase = 3.2f,
                    sightRange = 0f,
                    hearingRange = 0f,
                    catchRadius = 1.0f,
                    aiState = if (lungeU > 0.05f) EnemyAiState.CHASE else EnemyAiState.PATROL,
                    animPhase = t * 7.5f
                )
                val assist = EnemyEntity(
                    id = "intro_assist",
                    type = EnemyType.OLD_ASSISTANT,
                    floor = 1,
                    x = doorX - 1.45f + lungeU * 0.45f,
                    z = (doorZ + 5.8f) - lungeU * 2.20f,
                    yaw = PI.toFloat() - 0.28f,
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
                    type = EnemyType.SKELETON_MAIN,
                    floor = 1,
                    x = doorX + 1.45f - lungeU * 0.45f,
                    z = (doorZ + 5.9f) - lungeU * 2.15f,
                    yaw = PI.toFloat() + 0.28f,
                    speedPatrol = 1.6f,
                    speedChase = 2.4f,
                    sightRange = 0f,
                    hearingRange = 0f,
                    catchRadius = 1.0f,
                    aiState = if (lungeU > 0.05f) EnemyAiState.CHASE else EnemyAiState.PATROL,
                    animPhase = t * 7.0f
                )
                characterRenderer.drawEnemyOpaque(nosf, t)
                characterRenderer.drawEnemyOpaque(assist, t)
                characterRenderer.drawEnemyOpaque(skel, t)
                characterRenderer.drawEnemyShadow(nosf)
                characterRenderer.drawEnemyShadow(assist)
                characterRenderer.drawEnemyShadow(skel)
            }
        } else if (snap.mode == GameScreenMode.DEATH_CUTSCENE && snap.deathCutscene != null) {
            val dc = snap.deathCutscene
            val t = dc.timer
            when (dc.kind) {
                DeathCutsceneKind.BOMB_EXECUTION -> {
                    val fy = ManorMap.floorBaseY(0)
                    val (bx, bz) = ManorMap.tileCenter(9, 14)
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
            val t = snap.timeSec
            for ((idx, baseEnemy) in lobbyShowcaseBase.withIndex()) {
                val lookSweep = sin(t * 0.78f + idx * 1.15f) * 0.72f
                val animated = baseEnemy.copy(
                    headYaw = lookSweep,
                    inspectionVariant = (idx + ((t / 6f).toInt())) % 4
                )
                characterRenderer.drawEnemyOpaque(animated, t)
            }
            for (baseEnemy in lobbyShowcaseBase) {
                characterRenderer.drawEnemyShadow(baseEnemy)
            }
        } else if (snap.mode != GameScreenMode.FIRST_LAUNCH_SETUP) {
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

    private fun uploadNearestFloorLights(floor: Int, camX: Float, camZ: Float, timeSec: Float, maxActiveLights: Int = 4) {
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
        for (i in 0 until 4) {
            val l = if (i < maxActiveLights) bestLights[i] else null
            if (l != null) {
                val flick = if (l.wallDx == 0f && l.wallDz == 0f) 1.0f else {
                    0.92f + sin(timeSec * (8.2f + i * 1.3f) + l.x * 0.7f) * 0.08f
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

    private fun activateOpaqueProgram() {
        GLES20.glUseProgram(opaqueProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(uTexture, 0)
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glUniform1f(uUnlit, if (cachedUnlit) 1f else 0f)
        if (cachedSpec >= 0f) GLES20.glUniform1f(uSpecPower, cachedSpec)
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
        GLES20.glUniform3f(uTint, r, g, b)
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
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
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
            varying float vFogFactor;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vec3 wp = worldPos.xyz;
                vec3 N = normalize(mat3(uModelMatrix) * aNormal);
                vec3 toCam = uCameraPos - wp;
                float camDist = length(toCam);
                vec3 V = toCam / max(camDist, 0.001);

                // Floor & Ceiling Contact Ambient Occlusion computed at vertex rate (60 FPS)
                float localY = mod(max(wp.y, 0.0), 4.0);
                float baseAo = mix(0.62, 1.0, smoothstep(0.0, 0.36, localY));
                float ceilAo = 1.0 - smoothstep(3.05, 3.42, localY) * 0.24;
                float contactAo = mix(baseAo * ceilAo, 1.0, max(N.y, 0.0) * 0.52);

                // Hemisphere + moonlight + twilight rim + soft player ambient bounce
                float hemi = N.y * 0.5 + 0.5;
                vec3 skyFill = vec3(uAmbientBoost * 0.90, uAmbientBoost * 1.00, uAmbientBoost * 1.32);
                vec3 groundFill = vec3(uAmbientBoost * 0.56, uAmbientBoost * 0.54, uAmbientBoost * 0.66);
                float moonDiff = max(dot(N, uMoonDir), 0.0);
                float fresnel = 1.0 - max(dot(N, V), 0.0);
                float rim = fresnel * fresnel * fresnel * 0.19 * (0.4 + 0.6 * hemi);
                float eyeBounce = 1.0 / (1.0 + 0.18 * camDist + 0.045 * camDist * camDist);
                float viewDiff = max(dot(N, V), 0.0);

                vec3 baseL = (mix(groundFill, skyFill, hemi) + vec3(0.22, 0.26, 0.42) * moonDiff) * contactAo;
                baseL += vec3(0.58, 0.68, 0.96) * rim;
                baseL += vec3(0.24, 0.27, 0.38) * (0.58 + 0.42 * viewDiff) * eyeBounce * (0.65 + 0.35 * contactAo);

                vWorldPos = wp;
                vNormal = N;
                vViewDir = V;
                vTexCoord = aTexCoord;
                vBaseLight = baseL;
                vAoScale = 0.76 + 0.24 * contactAo;
                vFogFactor = clamp((camDist - 10.5) / 31.0, 0.0, 0.84);
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val OPAQUE_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform vec3 uTint;
            uniform float uUnlit;
            uniform float uSpecPower;
            uniform vec3 uFogColor;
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
            varying float vFogFactor;

            vec3 evalPointLight(vec3 lPos, vec3 lCol, vec3 N, vec3 V, float specP) {
                vec3 d = lPos - vWorldPos;
                float dist2 = dot(d, d);
                if (dist2 > 225.0) return vec3(0.0);
                float invDist = inversesqrt(max(dist2, 0.0001));
                float dist = dist2 * invDist;
                vec3 L = d * invDist;
                float att = 1.0 / (1.0 + 0.11 * dist + 0.036 * dist2);
                float rawNdl = dot(N, L);
                float ndl = max(rawNdl, 0.0);
                float spec = 0.0;
                if (specP > 0.05 && ndl > 0.0) {
                    vec3 H = normalize(L + V);
                    float s2 = max(dot(N, H), 0.0);
                    float s4 = s2 * s2;
                    spec = s4 * s4 * specP * 0.48;
                }
                return lCol * (ndl * 1.06 + spec + 0.04) * att;
            }

            void main() {
                vec4 texel = texture2D(uTexture, vTexCoord);
                vec3 baseColor = texel.rgb * uTint;
                if (uUnlit > 0.5) {
                    gl_FragColor = vec4(baseColor, 1.0);
                    return;
                }

                vec3 N = normalize(vNormal);
                vec3 V = normalize(vViewDir);
                vec3 ptLight = vec3(0.0);
                if (uPointLightCol0.r + uPointLightCol0.g + uPointLightCol0.b > 0.002) {
                    ptLight += evalPointLight(uPointLightPos0, uPointLightCol0, N, V, uSpecPower);
                }
                if (uPointLightCol1.r + uPointLightCol1.g + uPointLightCol1.b > 0.002) {
                    ptLight += evalPointLight(uPointLightPos1, uPointLightCol1, N, V, uSpecPower);
                }
                if (uPointLightCol2.r + uPointLightCol2.g + uPointLightCol2.b > 0.002) {
                    ptLight += evalPointLight(uPointLightPos2, uPointLightCol2, N, V, uSpecPower);
                }
                if (uPointLightCol3.r + uPointLightCol3.g + uPointLightCol3.b > 0.002) {
                    ptLight += evalPointLight(uPointLightPos3, uPointLightCol3, N, V, uSpecPower);
                }

                vec3 litColor = baseColor * (vBaseLight + ptLight * vAoScale);
                gl_FragColor = vec4(mix(litColor, uFogColor, vFogFactor), 1.0);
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
            varying vec2 vTexCoord;
            void main() {
                vec4 texel = texture2D(uTexture, vTexCoord);
                gl_FragColor = vec4(texel.rgb * uTint, texel.a * uAlpha);
            }
        """
    }
}
