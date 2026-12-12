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

class ManorGlRenderer(
    private val snapshotProvider: () -> RenderSceneSnapshot
) : GLSurfaceView.Renderer {

    private var program = 0
    private var aPosition = 0
    private var aTexCoord = 0
    private var aNormal = 0

    private var uMvpMatrix = 0
    private var uModelMatrix = 0
    private var uTexture = 0
    private var uTint = 0
    private var uAlpha = 0
    private var uBlendMode = 0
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

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.04f, 0.045f, 0.08f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        Matrix.setIdentityM(identityMatrix, 0)

        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPosition = GLES20.glGetAttribLocation(program, "aPosition")
        aTexCoord = GLES20.glGetAttribLocation(program, "aTexCoord")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")

        uMvpMatrix = GLES20.glGetUniformLocation(program, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(program, "uModelMatrix")
        uTexture = GLES20.glGetUniformLocation(program, "uTexture")
        uTint = GLES20.glGetUniformLocation(program, "uTint")
        uAlpha = GLES20.glGetUniformLocation(program, "uAlpha")
        uBlendMode = GLES20.glGetUniformLocation(program, "uBlendMode")
        uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
        uFlashPos = GLES20.glGetUniformLocation(program, "uFlashPos")
        uFlashDir = GLES20.glGetUniformLocation(program, "uFlashDir")
        uFlashIntensity = GLES20.glGetUniformLocation(program, "uFlashIntensity")
        uUnlit = GLES20.glGetUniformLocation(program, "uUnlit")
        uAmbientBoost = GLES20.glGetUniformLocation(program, "uAmbientBoost")
        uSpecPower = GLES20.glGetUniformLocation(program, "uSpecPower")
        uMoonDir = GLES20.glGetUniformLocation(program, "uMoonDir")
        uPointLightPos0 = GLES20.glGetUniformLocation(program, "uPointLightPos0")
        uPointLightCol0 = GLES20.glGetUniformLocation(program, "uPointLightCol0")
        uPointLightPos1 = GLES20.glGetUniformLocation(program, "uPointLightPos1")
        uPointLightCol1 = GLES20.glGetUniformLocation(program, "uPointLightCol1")

        textures = Ps1Textures.loadAllTextures()

        propRenderer = WorldPropRenderer(
            drawCallback = { mesh, tex, modelMat, r, g, b ->
                drawMeshMatrix(mesh, tex, modelMat, r, g, b, alpha = 1f)
            },
            drawAlphaCallback = { mesh, tex, modelMat, r, g, b, alpha ->
                drawMeshTransparent(mesh, tex, modelMat, r, g, b, alpha)
            },
            setUnlit = { unlit ->
                GLES20.glUniform1f(uUnlit, if (unlit) 1f else 0f)
            },
            setSpecPower = { spec ->
                GLES20.glUniform1f(uSpecPower, spec)
            }
        )
        propRenderer.buildAllMeshes()

        characterRenderer = CharacterModelRenderer(
            drawCallback = { mesh, tex, modelMat, r, g, b ->
                drawMeshMatrix(mesh, tex, modelMat, r, g, b, alpha = 1f)
            },
            setUnlit = { unlit ->
                GLES20.glUniform1f(uUnlit, if (unlit) 1f else 0f)
            },
            setSpecPower = { spec ->
                GLES20.glUniform1f(uSpecPower, spec)
            }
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
        GLES20.glUseProgram(program)
        GLES20.glUniform1f(uAlpha, 1.0f)
        GLES20.glUniform1f(uBlendMode, 0.0f)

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
        GLES20.glUniform3f(uFlashDir, 0f, -0.05f, -1f)
        GLES20.glUniform1f(uFlashIntensity, 0.85f)
        GLES20.glUniform1f(uAmbientBoost, 0.36f)
        GLES20.glUniform1f(uSpecPower, 0.30f)
        GLES20.glUniform3f(uMoonDir, 0.42f, 0.72f, -0.55f)
        GLES20.glUniform3f(uPointLightPos0, 1.45f, 2.35f, 2.0f)
        GLES20.glUniform3f(uPointLightCol0, 1.12f, 0.82f, 0.50f)
        GLES20.glUniform3f(uPointLightPos1, 0f, 2.4f, -3.5f)
        GLES20.glUniform3f(uPointLightCol1, 0.78f, 0.72f, 0.95f)
        GLES20.glUniform1f(uUnlit, 0f)

        propRenderer.drawSkyboxDome(0f, camZ, snap.timeSec)
        propRenderer.drawMoonAndHalo(0f, camZ, snap.timeSec)
        drawMeshMatrix(propRenderer.introFloorMesh, TextureKind.GARDEN_GRASS, identityMatrix)
        drawMeshMatrix(propRenderer.introManorMesh, TextureKind.STONE_WALL, identityMatrix)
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
        val isHigh = snap.settings.graphicsQuality == GraphicsQuality.HIGH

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

        val dirX = sin(yaw) * cos(pitch)
        val dirY = sin(pitch)
        val dirZ = -cos(yaw) * cos(pitch)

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

        val nearestLights = ManorMap.TORCH_LIGHTS.sortedBy {
            val dx = it.x - eyeX; val dz = it.z - eyeZ
            dx * dx + dz * dz
        }
        val l0 = nearestLights.getOrNull(0)
        val l1 = nearestLights.getOrNull(1)

        GLES20.glUniform3f(uCameraPos, eyeX, eyeY, eyeZ)
        GLES20.glUniform3f(uFlashPos, eyeX, eyeY - 0.08f, eyeZ)
        GLES20.glUniform3f(uFlashDir, dirX, dirY, dirZ)
        GLES20.glUniform1f(uFlashIntensity, flashLevel)
        GLES20.glUniform3f(uMoonDir, 0.35f, 0.72f, -0.58f)

        if (isGarden) {
            GLES20.glUniform1f(uAmbientBoost, if (isHigh) 0.44f else 0.40f)
        } else {
            GLES20.glUniform1f(uAmbientBoost, if (isHigh) 0.36f else 0.33f)
        }
        GLES20.glUniform1f(uSpecPower, 0.32f)
        GLES20.glUniform1f(uUnlit, 0f)

        if (l0 != null) {
            GLES20.glUniform3f(uPointLightPos0, l0.x, l0.y, l0.z)
            GLES20.glUniform3f(uPointLightCol0, l0.r * flicker * 1.15f, l0.g * flicker * 1.12f, l0.b * flicker * 1.10f)
        }
        if (l1 != null) {
            GLES20.glUniform3f(uPointLightPos1, l1.x, l1.y, l1.z)
            GLES20.glUniform3f(uPointLightCol1, l1.r * flicker * 1.05f, l1.g * flicker * 1.02f, l1.b * flicker * 1.02f)
        }

        // 1. Night Skybox Dome, Drifting Clouds & Realistic 3D Moon + Halo
        if (isGarden) {
            propRenderer.drawSkyboxDome(eyeX, eyeZ, snap.timeSec)
            propRenderer.drawMoonAndHalo(eyeX, eyeZ, snap.timeSec)
        }

        // 2. Static Palace Architecture, Mountains, Fixed Fence, 3 Dining Rooms, King Chairs, Chandeliers, Barrels, Wall Torches
        for ((texKind, mesh) in propRenderer.staticBatches) {
            val spec = when (texKind) {
                TextureKind.GOLD_BRASS, TextureKind.RUSTED_IRON -> 0.65f
                TextureKind.WOOD_FLOOR, TextureKind.KITCHEN_TILE -> 0.44f
                TextureKind.CARPET_CRIMSON -> 0.22f
                else -> 0.26f
            }
            GLES20.glUniform1f(uSpecPower, spec)
            drawMeshMatrix(mesh, texKind, identityMatrix)
        }
        GLES20.glUniform1f(uSpecPower, 0.30f)

        // 3. Tall Rectangular Palace Doors
        for (door in snap.doors) {
            propRenderer.drawDoor(door, snap.puzzle.backGateUnlocked)
        }

        // 4. Wall-Flush Hiding Wardrobes
        for (spot in snap.hidingSpots) {
            propRenderer.drawHidingWardrobe(spot)
        }

        // 5. Interactive Furniture
        for (furn in snap.furniture) {
            propRenderer.drawInteractiveFurniture(furn, snap.timeSec)
        }

        // 6. Escape Puzzles, Floor Traps, Underground Train, Items & Thrown Projectiles
        propRenderer.drawPuzzleObjects(snap.puzzle, snap.timeSec)
        propRenderer.drawFloorTraps(snap.floorTraps, snap.timeSec)
        propRenderer.drawUndergroundTrainAndConsole(snap.puzzle, snap.timeSec)

        for (item in snap.items) {
            if (!item.collected && item.revealed) {
                propRenderer.drawWorldItem(item, snap.timeSec)
            }
        }
        for (proj in snap.projectiles) {
            propRenderer.drawThrownProjectile(proj, snap.timeSec)
        }

        // 7. Articulated Hierarchical Enemies & Bat Swarms
        for (enemy in snap.enemies) {
            val drawTarget = if (captorOverride != null && enemy.id == captorOverride.id) captorOverride else enemy
            characterRenderer.drawEnemy(drawTarget, snap.timeSec)
        }
        for (swarm in snap.bats) {
            characterRenderer.drawBatSwarm(swarm, snap.timeSec)
        }

        // 8. Luminous Stained-Glass Windows, Translucent Moonlight Shafts, Wall Torch Flames & Chandelier Candles
        propRenderer.drawStainedGlassAndMoonlight(snap.timeSec)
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

    private fun drawMeshMatrix(
        mesh: GpuMesh,
        texKind: TextureKind,
        modelMat: FloatArray,
        tintR: Float = 1f,
        tintG: Float = 1f,
        tintB: Float = 1f,
        alpha: Float = 1f
    ) {
        if (mesh.vertexCount == 0) return
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMat, 0)
        GLES20.glUniformMatrix4fv(uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelMatrix, 1, false, modelMat, 0)
        GLES20.glUniform3f(uTint, tintR, tintG, tintB)
        GLES20.glUniform1f(uAlpha, alpha)
        GLES20.glUniform1f(uBlendMode, 0f)

        val texId = textures[texKind] ?: return
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(uTexture, 0)

        val stride = 8 * 4
        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(5)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, buf)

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
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMat, 0)
        GLES20.glUniformMatrix4fv(uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelMatrix, 1, false, modelMat, 0)
        GLES20.glUniform3f(uTint, tintR, tintG, tintB)
        GLES20.glUniform1f(uAlpha, alpha)
        GLES20.glUniform1f(uBlendMode, 1f)

        val texId = textures[texKind] ?: return
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(uTexture, 0)

        val stride = 8 * 4
        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(5)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glUniform1f(uBlendMode, 0f)
        GLES20.glUniform1f(uAlpha, 1f)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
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
        private const val VERTEX_SHADER = """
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
                vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
                vTexCoord = aTexCoord;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform vec3 uTint;
            uniform float uAlpha;
            uniform float uBlendMode;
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
                vec4 texel = texture2D(uTexture, vTexCoord);
                if (uBlendMode < 0.5) {
                    if (texel.a < 0.45) discard;
                } else {
                    if (texel.a * uAlpha < 0.015) discard;
                }

                vec3 baseColor = texel.rgb * uTint;
                if (uUnlit > 0.5) {
                    if (uBlendMode > 0.5) {
                        gl_FragColor = vec4(baseColor, texel.a * uAlpha);
                    } else {
                        gl_FragColor = vec4(baseColor, 1.0);
                    }
                    return;
                }

                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);

                // Upgraded gothic hemisphere ambient + directional silver-violet moonlight fill
                float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 skyAmb = vec3(0.46, 0.45, 0.64) * uAmbientBoost;
                vec3 groundAmb = vec3(0.24, 0.21, 0.26) * uAmbientBoost;
                vec3 lightSum = mix(groundAmb, skyAmb, hemi);

                vec3 moonL = normalize(uMoonDir);
                float moonDiff = max(dot(N, moonL), 0.0);
                lightSum += vec3(0.20, 0.19, 0.34) * moonDiff * (0.45 + uAmbientBoost);

                // Focused player flashlight spotlight + smooth specular glint
                vec3 toFrag = vWorldPos - uFlashPos;
                float distFlash = length(toFrag);
                vec3 fDir = toFrag / max(distFlash, 0.001);
                float spot = dot(fDir, normalize(uFlashDir));
                float cone = smoothstep(0.70, 0.965, spot);
                float atten = 1.0 / (1.0 + 0.082 * distFlash + 0.014 * distFlash * distFlash);
                float ndotl = max(dot(N, -fDir), 0.22);
                vec3 Hflash = normalize(-fDir + V);
                float specFlash = pow(max(dot(N, Hflash), 0.0), 22.0) * uSpecPower * cone * atten;
                lightSum += vec3(1.00, 0.95, 0.85) * (uFlashIntensity * cone * atten * ndotl * 1.48);
                lightSum += vec3(0.95, 0.94, 1.0) * specFlash * uFlashIntensity;

                // Dual dynamic flickering warm torch/chandelier point lights
                vec3 l0 = uPointLightPos0 - vWorldPos;
                float d0 = length(l0);
                vec3 l0Dir = l0 / max(d0, 0.001);
                float a0 = 1.0 / (1.0 + 0.14 * d0 + 0.036 * d0 * d0);
                float diff0 = max(dot(N, l0Dir), 0.24);
                vec3 H0 = normalize(l0Dir + V);
                float spec0 = pow(max(dot(N, H0), 0.0), 18.0) * uSpecPower * a0 * 0.72;
                lightSum += uPointLightCol0 * (a0 * diff0 * 1.24 + spec0);

                vec3 l1 = uPointLightPos1 - vWorldPos;
                float d1 = length(l1);
                vec3 l1Dir = l1 / max(d1, 0.001);
                float a1 = 1.0 / (1.0 + 0.15 * d1 + 0.042 * d1 * d1);
                float diff1 = max(dot(N, l1Dir), 0.22);
                vec3 H1 = normalize(l1Dir + V);
                float spec1 = pow(max(dot(N, H1), 0.0), 18.0) * uSpecPower * a1 * 0.56;
                lightSum += uPointLightCol1 * (a1 * diff1 * 1.02 + spec1);

                // Subtle cool moonlit Fresnel rim light for gothic silhouette separation
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.4);
                lightSum += vec3(0.18, 0.19, 0.34) * fresnel * 0.55;

                // Filmic tone compression for rich contrast and crisp fog-free visibility
                vec3 litColor = baseColor * (lightSum / (vec3(1.0) + lightSum * 0.22));
                gl_FragColor = vec4(litColor, uBlendMode > 0.5 ? texel.a * uAlpha : 1.0);
            }
        """
    }
}
