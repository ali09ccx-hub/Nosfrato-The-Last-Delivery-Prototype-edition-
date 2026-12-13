package com.example.game.render

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.BatSwarm
import com.example.game.model.CaptureCutsceneState
import com.example.game.model.DoorState
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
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
    val captureCutscene: CaptureCutsceneState? = null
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
    private var uFlashPos = 0
    private var uFlashDir = 0
    private var uFlashIntensity = 0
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

    // Shader quality specular multiplier & FPS frame pacer
    private var currentSpecScale = 1.0f
    private var lastFrameNs = 0L

    // Dedicated Lobby character showcase entities (zero per-frame allocation)
    private val lobbyShowcaseBase: List<EnemyEntity> by lazy {
        val (hx, hz) = ManorMap.tileCenter(15, 11)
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
            showcase("lobby_nosferatu", EnemyType.NOSFERATU, hx, hz - 1.55f, 0f, 0),
            showcase("lobby_assistant", EnemyType.OLD_ASSISTANT, hx - 1.50f, hz - 1.95f, 0.24f, 1),
            showcase("lobby_cook", EnemyType.FAT_COOK, hx + 1.55f, hz - 1.95f, -0.24f, 0),
            showcase("lobby_scientist", EnemyType.MAD_SCIENTIST, hx - 2.85f, hz - 2.65f, 0.40f, 2),
            showcase("lobby_skeleton", EnemyType.SKELETON_MAIN, hx + 2.85f, hz - 2.65f, -0.40f, 1),
            showcase("lobby_giant", EnemyType.MINE_GIANT, hx, hz - 3.60f, 0f, 3)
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
        uFlashPos = GLES20.glGetUniformLocation(opaqueProgram, "uFlashPos")
        uFlashDir = GLES20.glGetUniformLocation(opaqueProgram, "uFlashDir")
        uFlashIntensity = GLES20.glGetUniformLocation(opaqueProgram, "uFlashIntensity")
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
            setUnlit = { setUnlitCached(it) },
            setSpecPower = { setSpecCached(it) }
        )
        characterRenderer.buildMeshes()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        cachedAspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        cachedFov = 68f
        Matrix.perspectiveM(projectionMatrix, 0, cachedFov, cachedAspect, 0.08f, 165f)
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

        // Solid pure-black clear during Loading screen
        if (snap.mode == GameScreenMode.LOADING) {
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
            snap.mode == GameScreenMode.LOBBY -> 56f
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

        if (snap.mode == GameScreenMode.TITLE) {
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
                    val (hx, hz) = ManorMap.tileCenter(15, 11)
                    val fy = ManorMap.floorBaseY(1)
                    camX = hx - 2.6f + smoothU * 5.2f
                    camZ = hz + 2.8f - sin(smoothU * 3.14f) * 0.8f
                    eyeY = fy + 1.88f
                    lookX = hx + (smoothU - 0.5f) * 1.4f
                    lookY = fy + 1.55f
                    lookZ = hz - 4.8f
                }
                1 -> {
                    // Stop 1: Floor 1 Moonlit Backyard Garden showcasing ultra-realistic night skybox & mountains!
                    activeFloor = 1
                    showTitleSky = true
                    val (gx, gz) = ManorMap.tileCenter(14, 4)
                    val fy = ManorMap.floorBaseY(1)
                    camX = gx - 3.0f + smoothU * 6.0f
                    camZ = gz + 1.6f
                    eyeY = fy + 1.72f
                    lookX = gx + (smoothU - 0.5f) * 3.5f
                    lookY = fy + 3.45f // Tilted gracefully toward the photorealistic moonlit sky & clouds
                    lookZ = gz - 9.0f
                }
                2 -> {
                    // Stop 2: Floor 2 Kings' Floor Grand Banquet Hall & dining tables
                    activeFloor = 2
                    val (bx, bz) = ManorMap.tileCenter(15, 10)
                    val fy = ManorMap.floorBaseY(2)
                    camX = bx - 3.6f + smoothU * 7.2f
                    camZ = bz + 0.4f
                    eyeY = fy + 1.92f
                    lookX = bx + (smoothU - 0.5f) * 4.0f
                    lookY = fy + 1.42f
                    lookZ = bz - 5.2f
                }
                3 -> {
                    // Stop 3: Floor 1 West Great Library gliding between towering mahogany bookshelves
                    activeFloor = 1
                    val (lx, lz) = ManorMap.tileCenter(5, 12)
                    val fy = ManorMap.floorBaseY(1)
                    camX = lx - 1.2f + smoothU * 2.4f
                    camZ = lz + 2.2f - smoothU * 2.6f
                    eyeY = fy + 1.78f
                    lookX = lx + 1.4f
                    lookY = fy + 1.62f
                    lookZ = lz - 3.5f
                }
                else -> {
                    // Stop 4: Floor 0 Torchlit Basement Dungeon Corridor
                    activeFloor = 0
                    val (dx, dz) = ManorMap.tileCenter(12, 11)
                    val fy = ManorMap.floorBaseY(0)
                    camX = dx - 2.4f + smoothU * 4.8f
                    camZ = dz + 0.2f
                    eyeY = fy + 1.68f
                    lookX = dx + 4.5f
                    lookY = fy + 1.48f
                    lookZ = dz - 1.8f
                }
            }
        } else if (snap.mode == GameScreenMode.LOBBY) {
            // Live 3D Character Showcase in the Real Floor 1 Grand Main Hall!
            activeFloor = 1
            val (hx, hz) = ManorMap.tileCenter(15, 11)
            val fy = ManorMap.floorBaseY(1)
            val sway = sin(snap.timeSec * 0.35f) * 0.35f
            camX = hx + sway
            camZ = hz + 2.75f
            eyeY = fy + 1.56f
            lookX = hx + sway * 0.25f
            lookY = fy + 1.38f
            lookZ = hz - 2.2f
        } else if (snap.mode == GameScreenMode.INTRO) {
            activeFloor = 0
            val p = (snap.intro.timer / 3.8f).coerceIn(0f, 1f)
            camX = player.x
            camZ = player.z
            eyeY = ManorMap.floorBaseY(0) + 0.68f + p * 0.94f
            lookX = camX + 4.5f
            lookY = eyeY + (p - 0.5f) * 0.15f
            lookZ = camZ + sin(p * 3.1f) * 0.6f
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

        // Zone-tailored cinematic lighting & fog
        val inMine = ManorMap.isInMineZone(activeFloor, camX, camZ)
        val inGarden = ManorMap.isInGardenZone(activeFloor, camX, camZ)
        val ambientBoost = when {
            inMine -> 0.08f + snap.settings.brightness * 0.13f
            inGarden -> 0.25f + snap.settings.brightness * 0.16f
            activeFloor == 0 -> 0.18f + snap.settings.brightness * 0.18f
            else -> 0.21f + snap.settings.brightness * 0.18f
        }
        when {
            inMine -> GLES20.glUniform3f(uFogColor, 0.018f, 0.020f, 0.026f)
            inGarden -> GLES20.glUniform3f(uFogColor, 0.036f, 0.048f, 0.082f)
            activeFloor == 2 -> GLES20.glUniform3f(uFogColor, 0.042f, 0.026f, 0.038f)
            activeFloor == 1 -> GLES20.glUniform3f(uFogColor, 0.036f, 0.032f, 0.046f)
            else -> GLES20.glUniform3f(uFogColor, 0.026f, 0.030f, 0.042f)
        }

        val battNorm = (player.batteryLevel / 100f).coerceIn(0f, 1f)
        val flashActive = snap.mode == GameScreenMode.PLAYING && player.hasFlashlight && player.flashlightOn && battNorm > 0.01f
        val flashPower = if (flashActive) (0.75f + 0.28f * battNorm) * (if (battNorm < 0.15f && sin(snap.timeSec * 28f) > 0.4f) 0.45f else 1.0f) else 0f

        GLES20.glUniform3f(uCameraPos, camX, eyeY, camZ)
        GLES20.glUniform3f(uFlashPos, camX, eyeY - 0.10f, camZ)
        GLES20.glUniform3f(uFlashDir, ndx, ndy, ndz)
        GLES20.glUniform1f(uFlashIntensity, flashPower)
        GLES20.glUniform1f(uAmbientBoost, ambientBoost)
        GLES20.glUniform3f(uMoonDir, -0.18f, 0.72f, -0.66f)

        val maxLights = when (snap.settings.shaderQuality) {
            0 -> 2
            1 -> 3
            else -> 4
        }
        uploadNearestFloorLights(activeFloor, camX, camZ, snap.timeSec, maxLights)

        if ((activeFloor == 1 && (inGarden || showTitleSky)) ||
            (activeFloor == 0 && snap.puzzle.mineWallBreached && inMine)
        ) {
            propRenderer.drawSkyAndMoon(camX, eyeY, camZ, snap.timeSec, snap.settings.shaderQuality)
        }

        val (ptx, ptz) = ManorMap.worldToTile(camX, camZ)
        val nearStairA = ptx in 12..17 && ptz in 11..17
        val nearStairB = ptx in 12..17 && ptz in 16..22

        val visibleFloors = IntArray(3)
        var visCount = 0
        visibleFloors[visCount++] = activeFloor
        if (activeFloor == 0 && nearStairA) visibleFloors[visCount++] = 1
        if (activeFloor == 1 && nearStairA) visibleFloors[visCount++] = 0
        if (activeFloor == 1 && nearStairB) visibleFloors[visCount++] = 2
        if (activeFloor == 2 && nearStairB) visibleFloors[visCount++] = 1

        val maxPropDist = when (snap.settings.graphicsQuality) {
            GraphicsQuality.HIGH -> 32f
            GraphicsQuality.STANDARD -> 24f
            GraphicsQuality.PERFORMANCE -> 18f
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

        // 3. Doors
        for (door in snap.doors) {
            if (!containsFloor(visibleFloors, visCount, door.floor)) continue
            val (dx, dz) = ManorMap.tileCenter(door.gridX, door.gridZ)
            if (!isVisibleHoriz(dx, dz, maxPropDist, 2.2f)) continue
            propRenderer.drawDoor(door)
        }

        // 4. Interactive Furniture
        for (f in snap.furniture) {
            if (!containsFloor(visibleFloors, visCount, f.floor)) continue
            if (!isVisibleHoriz(f.worldX, f.worldZ, maxPropDist, 2.0f)) continue
            propRenderer.drawFurniture(f, snap.timeSec)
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

        // 8. Characters: Live Lobby Lineup Inspection OR Active Palace Enemies + Bat Swarms
        if (snap.mode == GameScreenMode.LOBBY) {
            val t = snap.timeSec
            for ((idx, baseEnemy) in lobbyShowcaseBase.withIndex()) {
                val lookSweep = sin(t * 0.78f + idx * 1.15f) * 0.72f
                val animated = baseEnemy.copy(
                    headYaw = lookSweep,
                    inspectionVariant = (idx + ((t / 6f).toInt())) % 4
                )
                characterRenderer.drawEnemy(animated, t)
            }
        } else {
            for (enemy in snap.enemies) {
                if (!containsFloor(visibleFloors, visCount, enemy.floor)) continue
                if (!isVisibleHoriz(enemy.x, enemy.z, maxPropDist + 6f, 2.6f)) continue
                characterRenderer.drawEnemy(enemy, snap.timeSec)
            }
            for (swarm in snap.bats) {
                if (!containsFloor(visibleFloors, visCount, swarm.floor)) continue
                if (!isVisibleHoriz(swarm.x, swarm.z, maxPropDist, 2.0f)) continue
                characterRenderer.drawBatSwarm(swarm, snap.timeSec)
            }
        }

        // 9. Translucent Torch Flames
        propRenderer.drawTorchFlames(activeFloor, snap.timeSec)

        // 10. First-Person Hands
        if (snap.mode == GameScreenMode.PLAYING && !player.isHiding) {
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            characterRenderer.drawFirstPersonHands(
                camX = camX, camY = eyeY, camZ = camZ,
                yawRad = player.yaw, pitchRad = player.pitch,
                bobPhase = player.walkBobPhase,
                timeSec = snap.timeSec,
                hasFlashlight = player.hasFlashlight,
                flashlightOn = flashActive,
                heldItem = snap.heldItem,
                gunRecoil = player.gunRecoilTimer,
                gunReload = player.gunReloadTimer,
                loadedDarts = player.gunLoadedDarts
            )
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
        if (d2 > (maxDist + pad) * (maxDist + pad)) return false
        if (d2 < (pad + 2.4f) * (pad + 2.4f)) return true
        val forwardDot = dx * cullFwdX + dz * cullFwdZ
        return forwardDot > -pad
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
            varying vec2 vTexCoord;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize(mat3(uModelMatrix) * aNormal);
                vTexCoord = aTexCoord;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val OPAQUE_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform vec3 uTint;
            uniform vec3 uCameraPos;
            uniform vec3 uFlashPos;
            uniform vec3 uFlashDir;
            uniform float uFlashIntensity;
            uniform float uUnlit;
            uniform float uAmbientBoost;
            uniform float uSpecPower;
            uniform vec3 uMoonDir;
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

            vec3 evalPointLight(vec3 lPos, vec3 lCol, vec3 N, vec3 V, float specP) {
                vec3 d = lPos - vWorldPos;
                float dist = length(d);
                vec3 L = d / max(dist, 0.001);
                float att = 1.0 / (1.0 + 0.12 * dist + 0.038 * dist * dist);
                float ndl = max(dot(N, L), 0.0);
                vec3 H = normalize(L + V);
                float s2 = max(dot(N, H), 0.0);
                float s4 = s2 * s2;
                float spec = s4 * s4 * specP * 0.45;
                return lCol * (ndl * 0.92 + spec + 0.16) * att;
            }

            void main() {
                vec4 texel = texture2D(uTexture, vTexCoord);
                vec3 baseColor = texel.rgb * uTint;
                if (uUnlit > 0.5) {
                    gl_FragColor = vec4(baseColor, 1.0);
                    return;
                }

                vec3 N = normalize(vNormal);
                vec3 toCam = uCameraPos - vWorldPos;
                float camDist = length(toCam);
                vec3 V = toCam / max(camDist, 0.001);

                // Hemisphere sky/ground gothic fill + directional moonlight
                float hemi = N.y * 0.5 + 0.5;
                vec3 skyFill = vec3(uAmbientBoost * 0.90, uAmbientBoost * 0.96, uAmbientBoost * 1.18);
                vec3 groundFill = vec3(uAmbientBoost * 0.78, uAmbientBoost * 0.68, uAmbientBoost * 0.62);
                float moonDiff = max(dot(N, uMoonDir), 0.0);
                vec3 light = mix(groundFill, skyFill, hemi) + vec3(0.15, 0.17, 0.26) * moonDiff;

                // Nearest 4 dynamic palace wall torches / sconces
                light += evalPointLight(uPointLightPos0, uPointLightCol0, N, V, uSpecPower);
                light += evalPointLight(uPointLightPos1, uPointLightCol1, N, V, uSpecPower);
                light += evalPointLight(uPointLightPos2, uPointLightCol2, N, V, uSpecPower);
                light += evalPointLight(uPointLightPos3, uPointLightCol3, N, V, uSpecPower);

                // Focused player flashlight spotlight + crisp metallic specular highlight
                if (uFlashIntensity > 0.01) {
                    vec3 toFrag = vWorldPos - uFlashPos;
                    float fDist = length(toFrag);
                    vec3 L = -toFrag / max(fDist, 0.001);
                    float spotCos = dot(-L, normalize(uFlashDir));
                    float spot = smoothstep(0.75, 0.94, spotCos);
                    float fAtt = 1.0 / (1.0 + 0.075 * fDist + 0.022 * fDist * fDist);
                    float fDiff = max(dot(N, L), 0.0);
                    vec3 H = normalize(L + V);
                    float s2 = max(dot(N, H), 0.0);
                    float s4 = s2 * s2;
                    float spec = s4 * s4 * uSpecPower;
                    light += vec3(1.22, 1.14, 0.96) * (fDiff * 1.18 + spec + 0.14) * spot * fAtt * uFlashIntensity;
                }

                // Zone-matched gothic atmospheric distance fog
                float fogFactor = clamp((camDist - 9.0) / 29.0, 0.0, 0.86);
                vec3 litColor = baseColor * light;
                gl_FragColor = vec4(mix(litColor, uFogColor, fogFactor), 1.0);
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
