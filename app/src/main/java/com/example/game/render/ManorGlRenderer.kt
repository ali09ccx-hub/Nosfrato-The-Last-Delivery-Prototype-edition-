package com.example.game.render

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
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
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
    val floorTraps: List<NoiseFloorTrap> = emptyList(),
    val projectiles: List<ThrownProjectile> = emptyList(),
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
    private var aPos = 0
    private var aUv = 0
    private var aNormal = 0

    private var uMvp = 0
    private var uModel = 0
    private var uTex = 0
    private var uCamPos = 0
    private var uCamDir = 0
    private var uFlashOn = 0
    private var uFlashPower = 0
    private var uFogColor = 0
    private var uFogStart = 0
    private var uFogEnd = 0
    private var uAmbient = 0
    private var uTint = 0
    private var uTorchPos = 0
    private var uTorchColor = 0
    private var uTorchFlicker = 0
    private var uServantLightPos = 0
    private var uServantLightColor = 0
    private var uUnlit = 0
    private var uSpecPower = 0
    private var uRimPower = 0

    private lateinit var textures: Map<TextureKind, Int>
    private lateinit var characterRenderer: CharacterModelRenderer
    private lateinit var worldPropRenderer: WorldPropRenderer

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val mvpMatrix = FloatArray(16)
    private val torchPosArray = FloatArray(8 * 3)
    private val torchColorArray = FloatArray(8 * 3)

    private var surfaceWidth = 1280
    private var surfaceHeight = 720

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.05f, 0.06f, 0.09f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        program = buildShaderProgram()
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aUv = GLES20.glGetAttribLocation(program, "aUv")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")

        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uTex = GLES20.glGetUniformLocation(program, "uTex")
        uCamPos = GLES20.glGetUniformLocation(program, "uCamPos")
        uCamDir = GLES20.glGetUniformLocation(program, "uCamDir")
        uFlashOn = GLES20.glGetUniformLocation(program, "uFlashOn")
        uFlashPower = GLES20.glGetUniformLocation(program, "uFlashPower")
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogStart = GLES20.glGetUniformLocation(program, "uFogStart")
        uFogEnd = GLES20.glGetUniformLocation(program, "uFogEnd")
        uAmbient = GLES20.glGetUniformLocation(program, "uAmbient")
        uTint = GLES20.glGetUniformLocation(program, "uTint")
        uTorchPos = GLES20.glGetUniformLocation(program, "uTorchPos")
        uTorchColor = GLES20.glGetUniformLocation(program, "uTorchColor")
        uTorchFlicker = GLES20.glGetUniformLocation(program, "uTorchFlicker")
        uServantLightPos = GLES20.glGetUniformLocation(program, "uServantLightPos")
        uServantLightColor = GLES20.glGetUniformLocation(program, "uServantLightColor")
        uUnlit = GLES20.glGetUniformLocation(program, "uUnlit")
        uSpecPower = GLES20.glGetUniformLocation(program, "uSpecPower")
        uRimPower = GLES20.glGetUniformLocation(program, "uRimPower")

        textures = Ps1Textures.loadAllTextures()
        initTorchUniformArrays()

        val unlitSetter: (Boolean) -> Unit = { on -> GLES20.glUniform1f(uUnlit, if (on) 1f else 0f) }
        val specSetter: (Float) -> Unit = { spec -> GLES20.glUniform1f(uSpecPower, spec) }

        characterRenderer = CharacterModelRenderer(::drawMesh, unlitSetter, specSetter).apply {
            buildMeshes()
        }
        worldPropRenderer = WorldPropRenderer(::drawMesh, unlitSetter, specSetter).apply {
            buildAllMeshes()
        }
    }

    private fun initTorchUniformArrays() {
        ManorMap.TORCH_LIGHTS.take(8).forEachIndexed { idx, light ->
            torchPosArray[idx * 3] = light.x
            torchPosArray[idx * 3 + 1] = light.y
            torchPosArray[idx * 3 + 2] = light.z
            torchColorArray[idx * 3] = light.r
            torchColorArray[idx * 3 + 1] = light.g
            torchColorArray[idx * 3 + 2] = light.b
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        val aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 72f, aspect, 0.08f, 60f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val scene = snapshotProvider()
        val isGardenOrIntro = scene.mode == GameScreenMode.INTRO ||
            ManorMap.worldToTile(scene.player.x, scene.player.z).second <= 5

        if (isGardenOrIntro) {
            GLES20.glClearColor(0.055f, 0.080f, 0.135f, 1f)
        } else {
            GLES20.glClearColor(0.040f, 0.045f, 0.068f, 1f)
        }
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        if (scene.mode == GameScreenMode.TITLE) return

        GLES20.glUseProgram(program)
        val flicker = 0.92f + sin(scene.timeSec * 10f) * 0.05f + sin(scene.timeSec * 21f) * 0.03f
        GLES20.glUniform3fv(uTorchPos, 8, torchPosArray, 0)
        GLES20.glUniform3fv(uTorchColor, 8, torchColorArray, 0)
        GLES20.glUniform1f(uTorchFlicker, flicker)
        GLES20.glUniform1f(uUnlit, 0f)
        GLES20.glUniform1f(uSpecPower, 0.25f)
        GLES20.glUniform1f(uRimPower, 0f)

        if (scene.mode == GameScreenMode.INTRO) {
            GLES20.glUniform3f(uServantLightPos, 0f, -100f, 0f)
            GLES20.glUniform3f(uServantLightColor, 0f, 0f, 0f)
            renderIntroFrame(scene)
            return
        }

        // Dynamic flickering point light from Old Servant's lantern
        val servant = scene.enemies.firstOrNull { it.type == EnemyType.OLD_SERVANT }
        if (servant != null && scene.settings.graphicsQuality == GraphicsQuality.HIGH) {
            val lx = servant.x - 0.24f * cos(servant.yaw) + 0.36f * sin(servant.yaw)
            val lz = servant.z - 0.24f * sin(servant.yaw) - 0.36f * cos(servant.yaw)
            GLES20.glUniform3f(uServantLightPos, lx, 1.08f, lz)
            GLES20.glUniform3f(uServantLightColor, 1.05f * flicker, 0.78f * flicker, 0.42f * flicker)
        } else {
            GLES20.glUniform3f(uServantLightPos, 0f, -100f, 0f)
            GLES20.glUniform3f(uServantLightColor, 0f, 0f, 0f)
        }

        val p = scene.player
        val cap = if (scene.mode == GameScreenMode.CAPTURED) scene.captureCutscene else null

        val eyeX: Float
        val eyeY: Float
        val eyeZ: Float
        val camYaw: Float
        val camPitch: Float

        if (cap != null) {
            val captor = scene.enemies.firstOrNull { it.id == cap.captorId } ?: scene.enemies.firstOrNull()
            val targetYaw = if (captor != null) atan2(captor.x - p.x, -(captor.z - p.z)) else cap.startYaw
            val blend = (cap.timer / 0.32f).coerceIn(0f, 1f)
            val shakeYaw = sin(scene.timeSec * 42f) * 0.055f
            val shakePitch = cos(scene.timeSec * 36f) * 0.045f
            val targetFaceY = when (cap.captorType) {
                EnemyType.NOSFERATU -> 1.72f
                EnemyType.OLD_SERVANT -> 1.52f
                EnemyType.SKELETON -> 1.58f
            }
            val targetPitch = atan2(targetFaceY - p.y, 1.10f).coerceIn(-0.45f, 0.45f)
            eyeX = p.x
            eyeY = p.y - (cap.timer / cap.duration).coerceIn(0f, 1f) * 0.18f
            eyeZ = p.z
            camYaw = lerpAngle(cap.startYaw, targetYaw, blend) + shakeYaw
            camPitch = cap.startPitch + (targetPitch - cap.startPitch) * blend + shakePitch
        } else {
            val bobOffset = if (p.isHiding) 0f else sin(p.walkBobPhase) * 0.038f
            eyeX = p.x
            eyeY = p.y + bobOffset
            eyeZ = p.z
            camYaw = p.yaw
            camPitch = p.pitch
        }

        val dirX = cos(camPitch) * sin(camYaw)
        val dirY = sin(camPitch)
        val dirZ = -cos(camPitch) * cos(camYaw)

        Matrix.setLookAtM(
            viewMatrix, 0,
            eyeX, eyeY, eyeZ,
            eyeX + dirX, eyeY + dirY, eyeZ + dirZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUniform3f(uCamPos, eyeX, eyeY, eyeZ)
        GLES20.glUniform3f(uCamDir, dirX, dirY, dirZ)

        val batFlicker = if (p.batteryLevel < 15f && ((scene.timeSec * 14f).toInt() % 5 == 0)) 0.45f else 1f
        val flashActive = cap != null || (p.hasFlashlight && p.flashlightOn && p.batteryLevel > 0.1f && !p.isHiding)
        val flashPower = if (cap != null) 1.38f else (0.78f + 0.45f * (p.batteryLevel / 100f)) * batFlicker
        GLES20.glUniform1f(uFlashOn, if (flashActive) 1f else 0f)
        GLES20.glUniform1f(uFlashPower, flashPower)

        if (isGardenOrIntro) {
            GLES20.glUniform3f(uFogColor, 0.055f, 0.080f, 0.135f)
            GLES20.glUniform1f(uFogStart, 10.0f)
            GLES20.glUniform1f(uFogEnd, 38.0f)
            GLES20.glUniform1f(uAmbient, 0.56f)
        } else {
            GLES20.glUniform3f(uFogColor, 0.042f, 0.048f, 0.068f)
            GLES20.glUniform1f(uFogStart, 8.0f)
            GLES20.glUniform1f(uFogEnd, 32.0f)
            GLES20.glUniform1f(uAmbient, 0.48f)
        }

        // 1. Detailed Static Manor Architecture & Fixed Furniture
        for ((kind, mesh) in worldPropRenderer.staticBatches) {
            val spec = when (kind) {
                TextureKind.GOLD_BRASS, TextureKind.RUSTED_IRON, TextureKind.PANEL_METAL, TextureKind.KITCHEN_TILE -> 0.55f
                TextureKind.BASEMENT_FLOOR -> 0.30f
                else -> 0.14f
            }
            GLES20.glUniform1f(uSpecPower, spec)
            drawMesh(mesh, kind, identityMatrix, 1f, 1f, 1f)
        }
        GLES20.glUniform1f(uSpecPower, 0.25f)

        // 2. Torches & Moonlight
        worldPropRenderer.drawTorchFlamesAndMoon(isGardenOrIntro, scene.timeSec)

        // 3. Hiding Wardrobes & Openable Furniture
        for (spot in scene.hidingSpots) {
            worldPropRenderer.drawHidingWardrobe(spot)
        }
        for (furn in scene.furniture) {
            worldPropRenderer.drawInteractiveFurniture(furn, scene.timeSec)
        }

        // 4. Interactive Framed Doors & Wrought-Iron Gates
        for (door in scene.doors) {
            worldPropRenderer.drawDoor(door, scene.puzzle.backGateUnlocked)
        }

        // 5. Puzzle Mechanisms, Floor Noise Traps, & Underground Train
        worldPropRenderer.drawPuzzleObjects(scene.puzzle, scene.timeSec)
        worldPropRenderer.drawFloorTraps(scene.floorTraps, scene.timeSec)
        worldPropRenderer.drawUndergroundTrainAndConsole(scene.puzzle, scene.timeSec)

        // 6. Collectible Items & Flying Thrown Projectiles
        val highRim = if (scene.settings.graphicsQuality == GraphicsQuality.HIGH) 0.28f else 0f
        GLES20.glUniform1f(uRimPower, highRim)
        for (item in scene.items) {
            if (!item.collected && item.revealed) {
                worldPropRenderer.drawWorldItem(item, scene.timeSec)
            }
        }
        for (proj in scene.projectiles) {
            worldPropRenderer.drawThrownProjectile(proj, scene.timeSec)
        }

        // 7. Cohesive Hierarchical Articulated Characters (Nosferatu, Old Servant, Skeletons)
        GLES20.glUniform1f(uRimPower, if (scene.settings.graphicsQuality == GraphicsQuality.HIGH) 0.42f else 0f)
        for (enemy in scene.enemies) {
            val drawEnemy = if (cap != null && enemy.id == cap.captorId) {
                val toCaptorYaw = atan2(enemy.x - p.x, -(enemy.z - p.z))
                val lungeDist = (1.16f - (cap.timer / cap.duration) * 0.24f).coerceAtLeast(0.85f)
                enemy.copy(
                    x = p.x + sin(toCaptorYaw) * lungeDist,
                    z = p.z - cos(toCaptorYaw) * lungeDist,
                    yaw = toCaptorYaw + PI.toFloat(),
                    headYaw = 0f,
                    aiState = EnemyAiState.CHASE,
                    alertLevel = 1f,
                    animPhase = scene.timeSec * 14f
                )
            } else {
                enemy
            }
            characterRenderer.drawEnemy(drawEnemy, scene.timeSec)
        }

        // 8. Flapping Bats
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        for (swarm in scene.bats) {
            characterRenderer.drawBatSwarm(swarm, scene.timeSec)
        }
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glUniform1f(uRimPower, 0f)

        // 9. Sculpted First-Person Courier Hands (hidden during hiding or capture lunge)
        if (!p.isHiding && cap == null) {
            if (p.hasFlashlight) {
                characterRenderer.drawHeldFlashlightViewmodel(eyeX, eyeY, eyeZ, camYaw, camPitch, p.walkBobPhase, p.flashlightOn)
            }
            if (scene.heldItem != null && scene.heldItem != ItemId.FLASHLIGHT) {
                characterRenderer.drawHeldItemInRightHand(eyeX, eyeY, eyeZ, camYaw, camPitch, p.walkBobPhase, p.handSwingTimer, scene.heldItem)
            }
        }
    }

    private fun renderIntroFrame(scene: RenderSceneSnapshot) {
        val intro = scene.intro
        val camX: Float
        val camY: Float
        val camZ: Float

        when (intro.stage) {
            0 -> { camX = 0f; camY = 1.62f; camZ = 4.2f }
            1 -> { camX = 0f; camY = 1.62f; camZ = 4.2f - intro.timer * 0.45f }
            2 -> { camX = 0f; camY = 1.62f + sin(scene.timeSec * 7f) * 0.04f; camZ = 3.2f - intro.timer * 1.45f }
            else -> {
                val shake = if (intro.stage == 3) sin(scene.timeSec * 36f) * 0.07f else 0f
                camX = shake; camY = 1.55f - intro.fadeBlack * 0.55f; camZ = -0.6f
            }
        }

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, camX, camY - 0.05f, camZ - 1f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUniform3f(uCamPos, camX, camY, camZ)
        GLES20.glUniform3f(uCamDir, 0f, -0.05f, -1f)
        GLES20.glUniform1f(uFlashOn, 1f)
        GLES20.glUniform1f(uFlashPower, 1.05f)
        GLES20.glUniform3f(uFogColor, 0.05f, 0.06f, 0.10f)
        GLES20.glUniform1f(uFogStart, 6.0f)
        GLES20.glUniform1f(uFogEnd, 26.0f)
        GLES20.glUniform1f(uAmbient, 0.54f)

        drawMesh(worldPropRenderer.introFloorMesh, TextureKind.GARDEN_GRASS, identityMatrix, 1f, 1f, 1f)
        drawMesh(worldPropRenderer.introManorMesh, TextureKind.STONE_WALL, identityMatrix, 1f, 1f, 1f)
        worldPropRenderer.drawIntroTorchDoorParcel(intro.outerDoorOpen, intro.innerDoorSlam, camX, camY, camZ)

        if (intro.skeletonReveal > 0.05f) {
            val skZ = -1.75f + intro.skeletonReveal * 0.45f
            // yaw = PI rotates local -Z forward to +Z facing straight at the player camera!
            characterRenderer.drawEnemy(
                EnemyEntity(
                    id = "intro_sk",
                    type = EnemyType.SKELETON,
                    x = 0f, z = skZ, yaw = PI.toFloat(),
                    speedPatrol = 0f, speedChase = 0f, sightRange = 0f, hearingRange = 0f, catchRadius = 0f,
                    waypoints = emptyList(),
                    aiState = EnemyAiState.CHASE,
                    alertLevel = 1f,
                    animPhase = scene.timeSec * 8f
                ),
                scene.timeSec
            )
        }
    }

    private fun drawMesh(
        mesh: GpuMesh,
        texKind: TextureKind,
        model: FloatArray,
        tintR: Float,
        tintG: Float,
        tintB: Float
    ) {
        if (mesh.vertexCount == 0) return
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)

        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GLES20.glUniform3f(uTint, tintR, tintG, tintB)

        val texId = textures[texKind] ?: 0
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(uTex, 0)

        val stride = 8 * 4
        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(5)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return a + diff * t
    }

    private fun buildShaderProgram(): Int {
        val vs = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec2 aUv;
            attribute vec3 aNormal;
            varying vec2 vUv;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying float vViewDist;
            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                vWorldPos = world.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vUv = aUv;
                vec4 clip = uMvp * vec4(aPos, 1.0);
                vViewDist = clip.w;
                gl_Position = clip;
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec3 uCamPos;
            uniform vec3 uCamDir;
            uniform float uFlashOn;
            uniform float uFlashPower;
            uniform vec3 uFogColor;
            uniform float uFogStart;
            uniform float uFogEnd;
            uniform float uAmbient;
            uniform vec3 uTint;
            uniform vec3 uTorchPos[8];
            uniform vec3 uTorchColor[8];
            uniform float uTorchFlicker;
            uniform vec3 uServantLightPos;
            uniform vec3 uServantLightColor;
            uniform float uUnlit;
            uniform float uSpecPower;
            uniform float uRimPower;
            varying vec2 vUv;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying float vViewDist;
            void main() {
                vec4 texel = texture2D(uTex, vUv);
                if (texel.a < 0.45) discard;
                if (uUnlit > 0.5) {
                    gl_FragColor = vec4(texel.rgb * uTint, texel.a);
                    return;
                }

                vec3 toFrag = vWorldPos - uCamPos;
                float dist = length(toFrag);
                vec3 toFragDir = toFrag / max(dist, 0.001);
                vec3 viewDir = -toFragDir;
                vec3 norm = normalize(vNormal);

                float hemiFactor = norm.y * 0.5 + 0.5;
                vec3 hemiTint = mix(vec3(0.76, 0.78, 0.88), vec3(1.06, 1.02, 0.96), hemiFactor);
                float dirShade = max(dot(norm, normalize(vec3(0.35, 0.85, 0.4))), 0.0) * 0.28 + 0.72;
                vec3 accumLight = vec3(uAmbient * dirShade) * hemiTint;
                vec3 specAccum = vec3(0.0);

                for (int i = 0; i < 8; i++) {
                    vec3 lVec = uTorchPos[i] - vWorldPos;
                    float lDist = length(lVec);
                    if (lDist < 12.5) {
                        vec3 lDir = lVec / max(lDist, 0.001);
                        float att = clamp(1.0 - lDist / 12.5, 0.0, 1.0);
                        float ndotl = max(dot(norm, lDir), 0.16);
                        accumLight += uTorchColor[i] * (att * att * 0.95 * ndotl * uTorchFlicker);
                        vec3 halfVec = normalize(lDir + viewDir);
                        float spec = pow(max(dot(norm, halfVec), 0.0), 18.0) * uSpecPower;
                        specAccum += uTorchColor[i] * (spec * att * att);
                    }
                }

                vec3 sVec = uServantLightPos - vWorldPos;
                float sDist = length(sVec);
                if (sDist < 9.5) {
                    vec3 sDir = sVec / max(sDist, 0.001);
                    float sAtt = clamp(1.0 - sDist / 9.5, 0.0, 1.0);
                    float sNdotl = max(dot(norm, sDir), 0.18);
                    accumLight += uServantLightColor * (sAtt * sAtt * 1.15 * sNdotl);
                }

                if (uFlashOn > 0.5) {
                    float cosAngle = dot(toFragDir, normalize(uCamDir));
                    float spot = smoothstep(0.70, 0.96, cosAngle);
                    float atten = clamp(1.0 - dist / 19.0, 0.0, 1.0);
                    accumLight += vec3(1.0, 0.96, 0.86) * (spot * atten * atten * 1.45 * uFlashPower);
                    vec3 halfF = normalize(viewDir + normalize(-uCamDir));
                    float specF = pow(max(dot(norm, halfF), 0.0), 22.0) * uSpecPower;
                    specAccum += vec3(0.95, 0.92, 0.85) * (specF * spot * atten * uFlashPower);
                }

                if (uRimPower > 0.01) {
                    float rim = pow(clamp(1.0 - max(dot(norm, viewDir), 0.0), 0.0, 1.0), 2.8) * uRimPower;
                    specAccum += vec3(0.45, 0.52, 0.68) * rim;
                }

                float nearGlow = clamp(1.0 - dist / 4.5, 0.0, 1.0) * 0.24;
                accumLight += vec3(nearGlow);

                vec3 lit = texel.rgb * uTint * accumLight + specAccum;
                float fogFactor = clamp((vViewDist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
                vec3 finalColor = mix(lit, uFogColor, fogFactor);
                gl_FragColor = vec4(finalColor, 1.0);
            }
        """.trimIndent()

        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vShader)
        GLES20.glAttachShader(prog, fShader)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }
}
