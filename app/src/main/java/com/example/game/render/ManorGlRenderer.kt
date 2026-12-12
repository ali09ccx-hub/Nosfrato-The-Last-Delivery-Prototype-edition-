package com.example.game.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.BatSwarm
import com.example.game.model.CaptureCutsceneState
import com.example.game.model.DoorState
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
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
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
 * High-performance 60 FPS OpenGL ES 2.0 renderer featuring:
 * - Hardware GPU VBOs (zero per-frame CPU->GPU vertex uploads)
 * - Dedicated Early-Z Opaque Shader (zero discard!) + lightweight Alpha Shader
 * - Fast squaring-chain Blinn-Phong specular + pre-normalized directional lights
 * - Per-frame GL state caching (texture, VBO, specPower, unlit)
 * - 2D View-Frustum + Distance Culling for all dynamic props & enemies
 * - Zero per-frame heap allocations during nearest-light selection
 */
class ManorGlRenderer(
    private val snapshotProvider: () -> RenderSceneSnapshot
) : GLSurfaceView.Renderer {

    // Main opaque Early-Z program (no discard -> hardware HSR / Early-Z active!)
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
    private var uPointLightPos0 = 0
    private var uPointLightCol0 = 0
    private var uPointLightPos1 = 0
    private var uPointLightCol1 = 0

    // Lightweight translucent shader (used only for sky clouds, lunar halo, and moonlight shafts)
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

    private var textures: Map<TextureKind, Int> = emptyMap()
    private lateinit var propRenderer: WorldPropRenderer
    private lateinit var characterRenderer: CharacterModelRenderer

    private var cachedAspect = 1.6f
    private var cachedFov = 68f

    // Per-frame GL state cache to eliminate redundant driver calls
    private var boundTexId = -1
    private var boundVboId = -1
    private var cachedUnlit = false
    private var cachedSpec = -1f

    // Per-frame camera frustum culling parameters
    private var cullCamX = 0f
    private var cullCamZ = 0f
    private var cullFwdX = 0f
    private var cullFwdZ = -1f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.04f, 0.045f, 0.08f, 1.0f)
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
        uPointLightPos0 = GLES20.glGetUniformLocation(opaqueProgram, "uPointLightPos0")
        uPointLightCol0 = GLES20.glGetUniformLocation(opaqueProgram, "uPointLightCol0")
        uPointLightPos1 = GLES20.glGetUniformLocation(opaqueProgram, "uPointLightPos1")
        uPointLightCol1 = GLES20.glGetUniformLocation(opaqueProgram, "uPointLightCol1")

        alphaProgram = buildProgram(ALPHA_VERTEX_SHADER, ALPHA_FRAGMENT_SHADER)
        aAlphaPos = GLES20.glGetAttribLocation(alphaProgram, "aPosition")
        aAlphaTex = GLES20.glGetAttribLocation(alphaProgram, "aTexCoord")
        uAlphaMvp = GLES20.glGetUniformLocation(alphaProgram, "uMvpMatrix")
        uAlphaTexture = GLES20.glGetUniformLocation(alphaProgram, "uTexture")
        uAlphaTint = GLES20.glGetUniformLocation(alphaProgram, "uTint")
        uAlphaVal = GLES20.glGetUniformLocation(alphaProgram, "uAlpha")

        textures = Ps1Textures.loadAllTextures()

        propRenderer = WorldPropRenderer(
            drawCallback = { mesh, tex, modelMat, r, g, b ->
                drawMeshOpaque(mesh, tex, modelMat, r, g, b)
            },
            drawAlphaCallback = { mesh, tex, modelMat, r, g, b, alpha ->
                drawMeshTransparent(mesh, tex, modelMat, r, g, b, alpha)
            },
            setUnlit = { unlit -> setUnlitCached(unlit) },
            setSpecPower = { spec -> setSpecCached(spec) }
        )
        propRenderer.buildAllMeshes()

        characterRenderer = CharacterModelRenderer(
            drawCallback = { mesh, tex, modelMat, r, g, b ->
                drawMeshOpaque(mesh, tex, modelMat, r, g, b)
            },
            setUnlit = { unlit -> setUnlitCached(unlit) },
            setSpecPower = { spec -> setSpecCached(spec) }
        )
        characterRenderer.buildMeshes()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        cachedAspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        cachedFov = 68f
        Matrix.perspectiveM(projectionMatrix, 0, cachedFov, cachedAspect, 0.08f, 190f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val snap = snapshotProvider()
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Reset per-frame GL state caches & bind main opaque Early-Z program
        boundTexId = -1
        boundVboId = -1
        cachedUnlit = false
        cachedSpec = -1f
        activateOpaqueProgram()

        val targetFov = if (snap.mode == GameScreenMode.CAPTURED && snap.captureCutscene != null) {
            val p = (snap.captureCutscene.timer / snap.captureCutscene.duration).coerceIn(0f, 1f)
            68f - p * 16f
        } else 68f
        if (kotlin.math.abs(targetFov - cachedFov) > 0.2f) {
            cachedFov = targetFov
            Matrix.perspectiveM(projectionMatrix, 0, cachedFov, cachedAspect, 0.08f, 190f)
        }

        if (snap.mode == GameScreenMode.INTRO) {
            renderIntroScene(snap)
        } else {
            renderManorScene(snap)
        }

        if (boundVboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            boundVboId = 0
        }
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
        if (kotlin.math.abs(cachedSpec - spec) > 0.01f) {
            cachedSpec = spec
            GLES20.glUniform1f(uSpecPower, spec)
        }
    }

    /**
     * Fast horizontal view-frustum + distance culling check.
     * Objects behind the camera or beyond maxDist are skipped before touching OpenGL.
     */
    private fun isVisible(wx: Float, wz: Float, radius: Float, maxDistSq: Float): Boolean {
        val dx = wx - cullCamX
        val dz = wz - cullCamZ
        val distSq = dx * dx + dz * dz
        if (distSq > maxDistSq) return false
        val nearR = radius + 2.2f
        if (distSq <= nearR * nearR) return true
        val dot = dx * cullFwdX + dz * cullFwdZ
        // cos(halfHorizontalFov + margin) ~ 0.42 -> dot >= -radius - 0.15*dist keeps generous FOV with zero pop-in
        return dot >= -radius - 0.12f * sqrt(distSq)
    }

    private fun renderIntroScene(snap: RenderSceneSnapshot) {
        val intro = snap.intro
        val camZ = when (intro.stage) {
            0 -> 5.8f
            1 -> 5.8f - intro.timer * 0.9f
            2 -> 4.2f - intro.timer * 1.9f
            else -> 0.5f
        }
        val camY = 1.62f + sin(snap.timeSec * 3.5f) * 0.03f
        val shake = if (intro.stage == 3) sin(snap.timeSec * 45f) * 0.11f else 0f
        Matrix.setLookAtM(viewMatrix, 0, shake, camY, camZ, 0f, 1.50f, camZ - 5f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)

        GLES20.glUniform3f(uCameraPos, shake, camY, camZ)
        GLES20.glUniform3f(uFlashPos, shake, camY - 0.1f, camZ)
        GLES20.glUniform3f(uFlashDir, 0f, -0.0499f, -0.9987f)
        GLES20.glUniform1f(uFlashIntensity, 0.85f)
        GLES20.glUniform1f(uAmbientBoost, 0.36f)
        setSpecCached(0.30f)
        GLES20.glUniform3f(uMoonDir, 0.421f, 0.722f, -0.551f)
        GLES20.glUniform3f(uPointLightPos0, 1.45f, 2.35f, 2.0f)
        GLES20.glUniform3f(uPointLightCol0, 1.12f, 0.82f, 0.50f)
        GLES20.glUniform3f(uPointLightPos1, 0f, 2.4f, -3.5f)
        GLES20.glUniform3f(uPointLightCol1, 0.78f, 0.72f, 0.95f)
        setUnlitCached(false)

        propRenderer.drawSkyboxDome(0f, camZ, snap.timeSec)
        propRenderer.drawMoonAndHalo(0f, camZ, snap.timeSec)
        drawMeshOpaque(propRenderer.introFloorMesh, TextureKind.GARDEN_GRASS, identityMatrix)
        drawMeshOpaque(propRenderer.introManorMesh, TextureKind.STONE_WALL, identityMatrix)
        propRenderer.drawIntroTorchDoorParcel(intro.outerDoorOpen, intro.innerDoorSlam, shake, camY, camZ)

        if (intro.skeletonReveal > 0.05f) {
            val skIntro = EnemyEntity(
                id = "intro_sk",
                type = EnemyType.SKELETON,
                x = 0f, z = -3.7f, yaw = PI.toFloat(),
                speedPatrol = 0f, speedChase = 0f, sightRange = 0f, hearingRange = 0f, catchRadius = 0f,
                waypoints = emptyList(), animPhase = snap.timeSec * 3.5f, alertLevel = 1f
            )
            characterRenderer.drawEnemy(skIntro, snap.timeSec)
        }
    }

    private fun renderManorScene(snap: RenderSceneSnapshot) {
        val p = snap.player
        val cap = snap.captureCutscene
        val quality = snap.settings.graphicsQuality
        val isHigh = quality == GraphicsQuality.HIGH

        var eyeX = p.x
        var eyeY = p.y + (if (!p.isHiding) sin(p.walkBobPhase * 2f) * 0.025f else 0f)
        var eyeZ = p.z
        var yaw = p.yaw
        var pitch = p.pitch

        var captorOverride: EnemyEntity? = null
        if (snap.mode == GameScreenMode.CAPTURED && cap != null) {
            val progress = (cap.timer / cap.duration).coerceIn(0f, 1f)
            val ease = 1f - (1f - progress) * (1f - progress)
            val realCaptor = snap.enemies.firstOrNull { it.id == cap.captorId }
            val capX = realCaptor?.x ?: (p.x + sin(p.yaw) * 1.15f)
            val capZ = realCaptor?.z ?: (p.z - cos(p.yaw) * 1.15f)

            val toCaptorYaw = atan2(capX - p.x, -(capZ - p.z))
            var dYaw = (toCaptorYaw - cap.startYaw) % (2f * PI.toFloat())
            if (dYaw > PI) dYaw -= 2f * PI.toFloat()
            if (dYaw < -PI) dYaw += 2f * PI.toFloat()
            yaw = cap.startYaw + dYaw * ease

            val captorEyeH = when (cap.captorType) {
                EnemyType.NOSFERATU -> 1.88f
                EnemyType.OLD_SERVANT -> 1.56f
                EnemyType.SKELETON -> 1.62f
            }
            val distNow = hypot(capX - p.x, capZ - p.z).coerceAtLeast(0.45f)
            val targetPitch = atan2(captorEyeH - eyeY, distNow).coerceIn(-0.45f, 0.45f)
            pitch = cap.startPitch + (targetPitch - cap.startPitch) * ease

            val shakeAmp = 0.032f + progress * 0.055f
            eyeX += sin(snap.timeSec * 44f) * shakeAmp
            eyeY += cos(snap.timeSec * 38f) * shakeAmp * 0.8f - progress * 0.18f

            val lungeDist = (1.15f - ease * 0.56f).coerceAtLeast(0.56f)
            val lungeX = p.x + sin(toCaptorYaw) * lungeDist
            val lungeZ = p.z - cos(toCaptorYaw) * lungeDist
            val facingPlayerYaw = atan2(p.x - lungeX, -(p.z - lungeZ))
            captorOverride = (realCaptor ?: EnemyEntity(
                id = cap.captorId, type = cap.captorType, x = lungeX, z = lungeZ, yaw = facingPlayerYaw,
                speedPatrol = 0f, speedChase = 0f, sightRange = 0f, hearingRange = 0f, catchRadius = 0f,
                waypoints = emptyList()
            )).copy(
                x = lungeX,
                z = lungeZ,
                yaw = facingPlayerYaw,
                headYaw = 0f,
                alertLevel = 1f,
                aiState = com.example.game.model.EnemyAiState.CHASE,
                animPhase = snap.timeSec * 12f
            )
        } else {
            val batShake = if (p.batDisruptionTimer > 0f) sin(snap.timeSec * 34f) * 0.06f else 0f
            eyeX += batShake
            eyeY += batShake * 0.5f
        }

        val sinYaw = sin(yaw)
        val cosYaw = cos(yaw)
        val cosPitch = cos(pitch)
        val dirX = sinYaw * cosPitch
        val dirY = sin(pitch)
        val dirZ = -cosYaw * cosPitch

        cullCamX = eyeX
        cullCamZ = eyeZ
        cullFwdX = sinYaw
        cullFwdZ = -cosYaw

        Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, eyeX + dirX, eyeY + dirY, eyeZ + dirZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)

        val (_, playerTz) = ManorMap.worldToTile(p.x, p.z)
        val isGarden = playerTz <= 7

        val flicker = 0.94f + sin(snap.timeSec * 14f) * 0.05f + cos(snap.timeSec * 23f) * 0.025f
        val flashLevel = when {
            snap.mode == GameScreenMode.CAPTURED -> 1.15f
            p.hasFlashlight && p.flashlightOn && !p.isHiding && p.batteryLevel > 0.5f -> {
                val lowFlicker = if (p.batteryLevel < 15f && ((snap.timeSec * 12f).toInt() % 3 == 0)) 0.45f else 1f
                1.34f * lowFlicker
            }
            else -> 0.24f
        }

        // Zero-allocation linear scan for the 2 closest active torch lights
        val lights = ManorMap.TORCH_LIGHTS
        var l0: ManorMap.TorchLight? = null
        var l1: ManorMap.TorchLight? = null
        var bestD0 = Float.MAX_VALUE
        var bestD1 = Float.MAX_VALUE
        for (i in lights.indices) {
            val tl = lights[i]
            val dx = tl.x - eyeX
            val dz = tl.z - eyeZ
            val dSq = dx * dx + dz * dz
            if (dSq < bestD0) {
                bestD1 = bestD0; l1 = l0
                bestD0 = dSq; l0 = tl
            } else if (dSq < bestD1) {
                bestD1 = dSq; l1 = tl
            }
        }

        // dirX, dirY, dirZ is already unit-length (sin^2*cos^2 + sin^2 + cos^2*cos^2 == 1)
        GLES20.glUniform3f(uCameraPos, eyeX, eyeY, eyeZ)
        GLES20.glUniform3f(uFlashPos, eyeX, eyeY - 0.08f, eyeZ)
        GLES20.glUniform3f(uFlashDir, dirX, dirY, dirZ)
        GLES20.glUniform1f(uFlashIntensity, flashLevel)
        // Pre-normalized moon direction: normalize(0.35, 0.72, -0.58)
        GLES20.glUniform3f(uMoonDir, 0.354f, 0.729f, -0.587f)

        if (isGarden) {
            GLES20.glUniform1f(uAmbientBoost, if (isHigh) 0.44f else 0.41f)
        } else {
            GLES20.glUniform1f(uAmbientBoost, if (isHigh) 0.36f else 0.34f)
        }
        setSpecCached(0.32f)
        setUnlitCached(false)

        if (l0 != null) {
            GLES20.glUniform3f(uPointLightPos0, l0.x, l0.y, l0.z)
            GLES20.glUniform3f(uPointLightCol0, l0.r * flicker * 1.15f, l0.g * flicker * 1.12f, l0.b * flicker * 1.10f)
        }
        if (l1 != null) {
            GLES20.glUniform3f(uPointLightPos1, l1.x, l1.y, l1.z)
            GLES20.glUniform3f(uPointLightCol1, l1.r * flicker * 1.05f, l1.g * flicker * 1.02f, l1.b * flicker * 1.02f)
        }

        // 1. Night Skybox Dome, Drifting Clouds & Realistic 3D Moon + Halo (only when in/near Garden)
        if (isGarden) {
            propRenderer.drawSkyboxDome(eyeX, eyeZ, snap.timeSec)
            propRenderer.drawMoonAndHalo(eyeX, eyeZ, snap.timeSec)
        }

        // 2. Single-Pass Static GPU VBO Batches:
        //    Palace Architecture (face-culled) + Baked Furniture Housings + Door/Wardrobe/Window Frames + Floor Traps + Train Rails
        for ((texKind, mesh) in propRenderer.staticBatches) {
            val spec = when (texKind) {
                TextureKind.GOLD_BRASS, TextureKind.RUSTED_IRON -> 0.65f
                TextureKind.WOOD_FLOOR, TextureKind.KITCHEN_TILE -> 0.44f
                TextureKind.CARPET_CRIMSON -> 0.22f
                else -> 0.26f
            }
            setSpecCached(spec)
            drawMeshOpaque(mesh, texKind, identityMatrix)
        }
        setSpecCached(0.30f)

        // Quality-tuned culling radii (still generous so nothing ever pops in visibly!)
        val doorMaxDistSq = if (quality == GraphicsQuality.PERFORMANCE) 22f * 22f else 28f * 28f
        val furnMaxDistSq = if (quality == GraphicsQuality.PERFORMANCE) 17f * 17f else 22f * 22f
        val itemMaxDistSq = if (quality == GraphicsQuality.PERFORMANCE) 15f * 15f else 20f * 20f
        val enemyMaxDistSq = 34f * 34f

        // 3. Articulated Palace Door Leaves (frustum + distance culled; frames already baked!)
        for (i in snap.doors.indices) {
            val door = snap.doors[i]
            val dcx = (door.gridX + 0.5f) * ManorMap.TILE_SIZE
            val dcz = (door.gridZ + 0.5f) * ManorMap.TILE_SIZE
            if (isVisible(dcx, dcz, 1.4f, doorMaxDistSq)) {
                propRenderer.drawDoor(door, snap.puzzle.backGateUnlocked)
            }
        }

        // 4. Articulated Hiding Wardrobe Doors (frustum + distance culled; bodies already baked!)
        for (i in snap.hidingSpots.indices) {
            val spot = snap.hidingSpots[i]
            if (isVisible(spot.worldX, spot.worldZ, 1.1f, furnMaxDistSq)) {
                propRenderer.drawHidingWardrobe(spot)
            }
        }

        // 5. Articulated Moving Furniture Parts ONLY (sliding drawers, cabinet doors, chest lids, gramophone platters)
        for (i in snap.furniture.indices) {
            val furn = snap.furniture[i]
            if (isVisible(furn.worldX, furn.worldZ, 1.0f, furnMaxDistSq)) {
                propRenderer.drawInteractiveFurniture(furn, snap.timeSec)
            }
        }

        // 6. Dynamic Escape Puzzles, Underground Train (only near South Basement/Station!), Items & Thrown Projectiles
        propRenderer.drawPuzzleObjects(snap.puzzle, snap.timeSec)
        if (playerTz >= 21) {
            propRenderer.drawUndergroundTrainAndConsole(snap.puzzle, snap.timeSec)
        }

        for (i in snap.items.indices) {
            val item = snap.items[i]
            if (!item.collected && item.revealed && isVisible(item.worldX, item.worldZ, 0.5f, itemMaxDistSq)) {
                propRenderer.drawWorldItem(item, snap.timeSec)
            }
        }
        for (i in snap.projectiles.indices) {
            propRenderer.drawThrownProjectile(snap.projectiles[i], snap.timeSec)
        }

        // 7. Articulated Hierarchical Enemies & Bat Swarms (frustum + distance culled)
        for (i in snap.enemies.indices) {
            val enemy = snap.enemies[i]
            val drawTarget = if (captorOverride != null && enemy.id == captorOverride.id) captorOverride else enemy
            if (drawTarget === captorOverride || isVisible(drawTarget.x, drawTarget.z, 1.3f, enemyMaxDistSq)) {
                characterRenderer.drawEnemy(drawTarget, snap.timeSec)
            }
        }
        for (i in snap.bats.indices) {
            val swarm = snap.bats[i]
            if (isVisible(swarm.x, swarm.z, 1.8f, 24f * 24f)) {
                characterRenderer.drawBatSwarm(swarm, snap.timeSec)
            }
        }

        // 8. Batched Stained-Glass Windows, Translucent Moonlight Shafts, & Single-Batch Torch/Candle Flames (3 draws total!)
        propRenderer.drawStainedGlassAndMoonlight(snap.timeSec, drawShafts = quality.drawMoonlightShafts)
        propRenderer.drawTorchAndChandelierFlames(snap.timeSec)

        // 9. First-Person Viewmodels (Left Hand Flashlight + Right Hand Equipped Tool)
        if (!p.isHiding && snap.mode == GameScreenMode.PLAYING) {
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            if (p.hasFlashlight) {
                characterRenderer.drawHeldFlashlightViewmodel(
                    eyeX, eyeY, eyeZ, yaw, pitch, p.walkBobPhase, p.flashlightOn && p.batteryLevel > 0.5f
                )
            }
            val held = snap.heldItem
            if (held != null && held != ItemId.FLASHLIGHT) {
                characterRenderer.drawHeldItemInRightHand(
                    eyeX, eyeY, eyeZ, yaw, pitch, p.walkBobPhase, p.handSwingTimer, held
                )
            }
        }
    }

    private fun bindMeshVboOpaque(mesh: GpuMesh) {
        val vboId = mesh.ensureUploaded()
        if (vboId != 0) {
            if (boundVboId != vboId) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
                GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE, 0)
                GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, VERTEX_STRIDE, 12)
                GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE, 20)
                boundVboId = vboId
            }
        } else {
            if (boundVboId != 0) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                boundVboId = 0
            }
            val buf = mesh.buffer
            buf.position(0)
            GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE, buf)
            buf.position(3)
            GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, VERTEX_STRIDE, buf)
            buf.position(5)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE, buf)
        }
    }

    private fun drawMeshOpaque(
        mesh: GpuMesh,
        texKind: TextureKind,
        modelMat: FloatArray,
        tintR: Float = 1f,
        tintG: Float = 1f,
        tintB: Float = 1f
    ) {
        if (mesh.vertexCount == 0) return
        val texId = textures[texKind] ?: return

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMat, 0)
        GLES20.glUniformMatrix4fv(uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelMatrix, 1, false, modelMat, 0)
        GLES20.glUniform3f(uTint, tintR, tintG, tintB)

        if (boundTexId != texId) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            boundTexId = texId
        }

        bindMeshVboOpaque(mesh)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawMeshTransparent(
        mesh: GpuMesh,
        texKind: TextureKind,
        modelMat: FloatArray,
        tintR: Float,
        tintG: Float,
        tintB: Float,
        alpha: Float
    ) {
        if (mesh.vertexCount == 0) return
        val texId = textures[texKind] ?: return

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        // Switch to dedicated ultra-light translucent program
        GLES20.glUseProgram(alphaProgram)
        GLES20.glUniform1i(uAlphaTexture, 0)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMat, 0)
        GLES20.glUniformMatrix4fv(uAlphaMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(uAlphaTint, tintR, tintG, tintB)
        GLES20.glUniform1f(uAlphaVal, alpha)

        if (boundTexId != texId) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            boundTexId = texId
        }

        val vboId = mesh.ensureUploaded()
        GLES20.glEnableVertexAttribArray(aAlphaPos)
        GLES20.glEnableVertexAttribArray(aAlphaTex)
        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glVertexAttribPointer(aAlphaPos, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE, 0)
            GLES20.glVertexAttribPointer(aAlphaTex, 2, GLES20.GL_FLOAT, false, VERTEX_STRIDE, 12)
            boundVboId = vboId
        } else {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            boundVboId = 0
            val buf = mesh.buffer
            buf.position(0)
            GLES20.glVertexAttribPointer(aAlphaPos, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE, buf)
            buf.position(3)
            GLES20.glVertexAttribPointer(aAlphaTex, 2, GLES20.GL_FLOAT, false, VERTEX_STRIDE, buf)
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)

        // Restore main opaque Early-Z program
        activateOpaqueProgram()
    }

    private fun buildProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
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
        private const val VERTEX_STRIDE = 8 * 4

        private const val OPAQUE_VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            attribute vec3 aNormal;
            varying vec2 vTexCoord;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = mat3(uModelMatrix) * aNormal;
                vTexCoord = aTexCoord;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        // Pure opaque shader with ZERO discard -> enables hardware Early-Z rejection on mobile GPUs!
        // Uses fast squaring chains instead of expensive transcendental pow() calls.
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
            uniform vec3 uPointLightPos0;
            uniform vec3 uPointLightCol0;
            uniform vec3 uPointLightPos1;
            uniform vec3 uPointLightCol1;

            varying vec2 vTexCoord;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;

            void main() {
                vec3 baseColor = texture2D(uTexture, vTexCoord).rgb * uTint;
                if (uUnlit > 0.5) {
                    gl_FragColor = vec4(baseColor, 1.0);
                    return;
                }

                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);

                // Gothic hemisphere ambient + directional silver-violet moonlight fill (uMoonDir pre-normalized)
                float hemi = N.y * 0.5 + 0.5;
                vec3 skyAmb = vec3(0.46, 0.45, 0.64) * uAmbientBoost;
                vec3 groundAmb = vec3(0.24, 0.21, 0.26) * uAmbientBoost;
                vec3 lightSum = mix(groundAmb, skyAmb, hemi);

                float moonDiff = max(dot(N, uMoonDir), 0.0);
                lightSum += vec3(0.20, 0.19, 0.34) * moonDiff * (0.45 + uAmbientBoost);

                // Player flashlight spotlight + fast squaring-chain specular (x^16)
                vec3 toFrag = vWorldPos - uFlashPos;
                float distFlashSq = dot(toFrag, toFrag);
                float distFlash = sqrt(distFlashSq);
                vec3 fDir = toFrag / max(distFlash, 0.001);
                float spot = dot(fDir, uFlashDir);
                float cone = smoothstep(0.70, 0.965, spot);
                if (cone > 0.001) {
                    float atten = 1.0 / (1.0 + 0.082 * distFlash + 0.014 * distFlashSq);
                    float ndotl = max(dot(N, -fDir), 0.22);
                    vec3 Hflash = normalize(-fDir + V);
                    float sf = max(dot(N, Hflash), 0.0);
                    sf *= sf; sf *= sf; sf *= sf; sf *= sf;
                    float specFlash = sf * uSpecPower * cone * atten;
                    lightSum += vec3(1.00, 0.95, 0.85) * (uFlashIntensity * cone * atten * ndotl * 1.48);
                    lightSum += vec3(0.95, 0.94, 1.0) * (specFlash * uFlashIntensity);
                }

                // Dual flickering warm torch/chandelier point lights (fast x^16 specular)
                vec3 l0 = uPointLightPos0 - vWorldPos;
                float d0Sq = dot(l0, l0);
                float d0 = sqrt(d0Sq);
                vec3 l0Dir = l0 / max(d0, 0.001);
                float a0 = 1.0 / (1.0 + 0.14 * d0 + 0.036 * d0Sq);
                float diff0 = max(dot(N, l0Dir), 0.24);
                vec3 H0 = normalize(l0Dir + V);
                float s0 = max(dot(N, H0), 0.0);
                s0 *= s0; s0 *= s0; s0 *= s0; s0 *= s0;
                lightSum += uPointLightCol0 * (a0 * diff0 * 1.24 + s0 * uSpecPower * a0 * 0.72);

                vec3 l1 = uPointLightPos1 - vWorldPos;
                float d1Sq = dot(l1, l1);
                float d1 = sqrt(d1Sq);
                vec3 l1Dir = l1 / max(d1, 0.001);
                float a1 = 1.0 / (1.0 + 0.15 * d1 + 0.042 * d1Sq);
                float diff1 = max(dot(N, l1Dir), 0.22);
                lightSum += uPointLightCol1 * (a1 * diff1 * 1.02);

                // Subtle cool moonlit Fresnel rim (fast cubic approximation)
                float ndotv = 1.0 - max(dot(N, V), 0.0);
                float fresnel = ndotv * ndotv * ndotv;
                lightSum += vec3(0.18, 0.19, 0.34) * (fresnel * 0.55);

                // Filmic tone compression
                vec3 litColor = baseColor * (lightSum / (vec3(1.0) + lightSum * 0.22));
                gl_FragColor = vec4(litColor, 1.0);
            }
        """

        private const val ALPHA_VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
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
                float a = texel.a * uAlpha;
                if (a < 0.015) discard;
                gl_FragColor = vec4(texel.rgb * uTint, a);
            }
        """
    }
}
