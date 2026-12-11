package com.example.game.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.BatSwarm
import com.example.game.model.DoorId
import com.example.game.model.DoorState
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.FurnitureKind
import com.example.game.model.GameScreenMode
import com.example.game.model.HidingSpot
import com.example.game.model.InteractiveFurniture
import com.example.game.model.IntroState
import com.example.game.model.ItemId
import com.example.game.model.PlayerState
import com.example.game.model.PuzzleProgress
import com.example.game.model.WorldItem
import com.example.game.world.ManorMap
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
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
    val puzzle: PuzzleProgress,
    val intro: IntroState,
    val heldItem: ItemId?,
    val timeSec: Float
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
    private var uSnapGrid = 0
    private var uTorchPos = 0
    private var uTorchColor = 0
    private var uTorchFlicker = 0
    private var uUnlit = 0

    private lateinit var textures: Map<TextureKind, Int>
    private val staticBatches = mutableMapOf<TextureKind, GpuMesh>()
    private lateinit var unitBoxMesh: GpuMesh
    private lateinit var octCylinderMesh: GpuMesh
    private lateinit var coneMesh: GpuMesh
    private lateinit var doorPanelMesh: GpuMesh
    private lateinit var introManorMesh: GpuMesh
    private lateinit var introFloorMesh: GpuMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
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
        uSnapGrid = GLES20.glGetUniformLocation(program, "uSnapGrid")
        uTorchPos = GLES20.glGetUniformLocation(program, "uTorchPos")
        uTorchColor = GLES20.glGetUniformLocation(program, "uTorchColor")
        uTorchFlicker = GLES20.glGetUniformLocation(program, "uTorchFlicker")
        uUnlit = GLES20.glGetUniformLocation(program, "uUnlit")

        textures = Ps1Textures.loadAllTextures()
        initTorchUniformArrays()
        buildStaticWorldMeshes()
        buildReusableMeshes()
        buildIntroSceneMeshes()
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
        Matrix.perspectiveM(projMatrix, 0, 70f, aspect, 0.10f, 54f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val scene = snapshotProvider()
        val isGardenOrIntro = scene.mode == GameScreenMode.INTRO ||
            ManorMap.worldToTile(scene.player.x, scene.player.z).second <= 5

        if (isGardenOrIntro) {
            GLES20.glClearColor(0.055f, 0.075f, 0.125f, 1f)
        } else {
            GLES20.glClearColor(0.04f, 0.045f, 0.065f, 1f)
        }
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        if (scene.mode == GameScreenMode.TITLE) return

        GLES20.glUseProgram(program)
        val flicker = 0.90f + sin(scene.timeSec * 11f) * 0.06f + sin(scene.timeSec * 23f) * 0.04f
        GLES20.glUniform3fv(uTorchPos, 8, torchPosArray, 0)
        GLES20.glUniform3fv(uTorchColor, 8, torchColorArray, 0)
        GLES20.glUniform1f(uTorchFlicker, flicker)
        GLES20.glUniform1f(uUnlit, 0f)

        if (scene.mode == GameScreenMode.INTRO) {
            renderIntroFrame(scene)
            return
        }

        val p = scene.player
        val bobOffset = if (p.isHiding) 0f else sin(p.walkBobPhase) * 0.04f
        val eyeX = p.x
        val eyeY = p.y + bobOffset
        val eyeZ = p.z

        val dirX = cos(p.pitch) * sin(p.yaw)
        val dirY = sin(p.pitch)
        val dirZ = -cos(p.pitch) * cos(p.yaw)

        Matrix.setLookAtM(
            viewMatrix, 0,
            eyeX, eyeY, eyeZ,
            eyeX + dirX, eyeY + dirY, eyeZ + dirZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUniform2f(uSnapGrid, 320f, 200f)
        GLES20.glUniform3f(uCamPos, eyeX, eyeY, eyeZ)
        GLES20.glUniform3f(uCamDir, dirX, dirY, dirZ)

        val batFlicker = if (p.batteryLevel < 15f && ((scene.timeSec * 14f).toInt() % 5 == 0)) 0.45f else 1f
        val flashActive = p.hasFlashlight && p.flashlightOn && p.batteryLevel > 0.1f && !p.isHiding
        GLES20.glUniform1f(uFlashOn, if (flashActive) 1f else 0f)
        GLES20.glUniform1f(uFlashPower, ((0.70f + 0.45f * (p.batteryLevel / 100f)) * batFlicker))

        if (isGardenOrIntro) {
            GLES20.glUniform3f(uFogColor, 0.06f, 0.08f, 0.13f)
            GLES20.glUniform1f(uFogStart, 8.5f)
            GLES20.glUniform1f(uFogEnd, 34.0f)
            GLES20.glUniform1f(uAmbient, 0.56f)
        } else {
            GLES20.glUniform3f(uFogColor, 0.045f, 0.05f, 0.07f)
            GLES20.glUniform1f(uFogStart, 6.5f)
            GLES20.glUniform1f(uFogEnd, 28.0f)
            GLES20.glUniform1f(uAmbient, 0.46f)
        }

        // 1. Static Manor Batches
        Matrix.setIdentityM(modelMatrix, 0)
        for ((kind, mesh) in staticBatches) {
            drawMesh(mesh, kind, modelMatrix, 1f, 1f, 1f)
        }

        // 2. Wall Torch Flames
        GLES20.glUniform1f(uUnlit, 1f)
        for ((idx, tLight) in ManorMap.TORCH_LIGHTS.withIndex()) {
            val s = 0.16f + sin(scene.timeSec * 12f + idx) * 0.025f
            drawScaledMesh(coneMesh, tLight.x, tLight.y + 0.16f, tLight.z, s, 0.28f, s, scene.timeSec * 2f, TextureKind.TORCH_FLAME, 1.15f, 1.1f, 1.0f)
        }
        GLES20.glUniform1f(uUnlit, 0f)

        // 3. Hiding Wardrobes with Animated Swinging Doors
        for (spot in scene.hidingSpots) {
            drawHidingWardrobe(spot)
        }

        // 4. Openable Cabinets, Drawers, Chests, Gramophone, & Guard Note
        for (furn in scene.furniture) {
            drawInteractiveFurniture(furn, scene.timeSec)
        }

        // 5. Interactive Doors, Escape Gate, & Tunnel Gate
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        for (door in scene.doors) {
            val isIron = door.id == DoorId.CELL_DOOR || door.id == DoorId.TUNNEL_GATE || door.isEscapeGate
            val tex = if (isIron) TextureKind.IRON_BARS else TextureKind.ORNATE_DOOR
            val cx = (door.gridX + 0.5f) * ManorMap.TILE_SIZE
            val cz = (door.gridZ + 0.5f) * ManorMap.TILE_SIZE
            val height = 2.55f
            val angleDeg = door.openProgress * 88f

            Matrix.setIdentityM(modelMatrix, 0)
            if (door.isVerticalAxis) {
                val hingeZ = door.gridZ * ManorMap.TILE_SIZE
                Matrix.translateM(modelMatrix, 0, cx, 0f, hingeZ)
                Matrix.rotateM(modelMatrix, 0, angleDeg, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, -90f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, ManorMap.TILE_SIZE, height, 0.14f)
            } else {
                val hingeX = door.gridX * ManorMap.TILE_SIZE
                Matrix.translateM(modelMatrix, 0, hingeX, 0f, cz)
                Matrix.rotateM(modelMatrix, 0, -angleDeg, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, ManorMap.TILE_SIZE, height, 0.14f)
            }
            val r = if (door.isEscapeGate && !scene.puzzle.backGateUnlocked) 0.95f else 1f
            drawMesh(doorPanelMesh, tex, modelMatrix, r, 1f, 1f)
        }
        GLES20.glEnable(GLES20.GL_CULL_FACE)

        // 6. Puzzle Objects & Underground Train
        drawPuzzleObjects(scene.puzzle, scene.timeSec)
        drawUndergroundTrainAndConsole(scene.puzzle, scene.timeSec)

        // 7. Collectible Items (only those revealed & uncollected!)
        for (item in scene.items) {
            if (!item.collected && item.revealed) {
                drawWorldItem(item, scene.timeSec)
            }
        }

        // 8. Detailed Articulated Enemies
        for (enemy in scene.enemies) {
            drawEnemy(enemy, scene.timeSec)
        }

        // 9. Flapping Bats
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        for (swarm in scene.bats) {
            drawBatSwarm(swarm, scene.timeSec)
        }
        GLES20.glEnable(GLES20.GL_CULL_FACE)

        // 10. Garden Moon
        if (isGardenOrIntro) {
            GLES20.glUniform1f(uUnlit, 1f)
            drawScaledMesh(octCylinderMesh, 24f, 14f, -15f, 3.0f, 3.0f, 0.4f, 0f, TextureKind.BONE, 1.35f, 1.38f, 1.55f)
            GLES20.glUniform1f(uUnlit, 0f)
        }

        // 11. First-Person Viewmodels (Left Hand: Flashlight, Right Hand: Equipped / Held Item!)
        if (!p.isHiding) {
            if (p.hasFlashlight) {
                drawHeldFlashlightViewmodel(eyeX, eyeY, eyeZ, p.yaw, p.pitch, p.walkBobPhase, p.flashlightOn)
            }
            if (scene.heldItem != null && scene.heldItem != ItemId.FLASHLIGHT) {
                drawHeldItemInRightHand(eyeX, eyeY, eyeZ, p.yaw, p.pitch, p.walkBobPhase, p.handSwingTimer, scene.heldItem)
            }
        }
    }

    private fun drawHidingWardrobe(spot: HidingSpot) {
        val yawRad = spot.lookYaw
        // Outer cabinet body + top cornice
        drawScaledMesh(unitBoxMesh, spot.worldX, 1.12f, spot.worldZ, 0.98f, 2.24f, 0.98f, yawRad, TextureKind.DARK_WOOD, 0.92f, 0.90f, 0.88f)
        drawScaledMesh(unitBoxMesh, spot.worldX, 2.28f, spot.worldZ, 1.08f, 0.14f, 1.08f, yawRad, TextureKind.DARK_WOOD, 0.85f, 0.85f, 0.85f)
        // Animated front wardrobe door leaf
        val swing = spot.doorOpenProgress * 1.1f
        val doorOffX = cos(yawRad) * 0.45f + sin(yawRad + swing) * 0.46f
        val doorOffZ = -sin(yawRad) * 0.45f + cos(yawRad + swing) * 0.46f
        drawScaledMesh(unitBoxMesh, spot.worldX + doorOffX * 0.45f, 1.10f, spot.worldZ + doorOffZ * 0.45f, 0.86f, 2.04f, 0.08f, yawRad + swing, TextureKind.ORNATE_DOOR, 1f, 1f, 1f)
    }

    private fun drawInteractiveFurniture(furn: InteractiveFurniture, timeSec: Float) {
        when (furn.kind) {
            FurnitureKind.CABINET -> {
                // Cabinet box + hinged door that swings open!
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY, furn.worldZ, 0.85f, 1.50f, 0.72f, furn.facingYaw, TextureKind.DARK_WOOD, 1f, 1f, 1f)
                val swing = furn.openProgress * 1.3f
                val frontX = furn.worldX + sin(furn.facingYaw) * 0.39f
                val frontZ = furn.worldZ + cos(furn.facingYaw) * 0.39f
                drawScaledMesh(unitBoxMesh, frontX, furn.worldY, frontZ, 0.78f, 1.38f, 0.07f, furn.facingYaw + swing, TextureKind.ORNATE_DOOR, 1.1f, 1.05f, 1f)
            }
            FurnitureKind.DRAWER -> {
                // Sliding drawer protruding out of table/desk when opened
                val slide = furn.openProgress * 0.42f
                val dx = furn.worldX + sin(furn.facingYaw) * slide
                val dz = furn.worldZ + cos(furn.facingYaw) * slide
                drawScaledMesh(unitBoxMesh, dx, furn.worldY, dz, 0.72f, 0.24f, 0.56f, furn.facingYaw, TextureKind.ORNATE_DOOR, 1.15f, 1.1f, 1f)
                drawScaledMesh(octCylinderMesh, dx + sin(furn.facingYaw) * 0.30f, furn.worldY, dz + cos(furn.facingYaw) * 0.30f, 0.06f, 0.06f, 0.06f, 0f, TextureKind.ITEM_GOLD, 1.2f, 1.2f, 1f)
            }
            FurnitureKind.CHEST -> {
                // Iron-trimmed treasure chest + animated hinged lid
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY, furn.worldZ, 0.90f, 0.46f, 0.62f, furn.facingYaw, TextureKind.DARK_WOOD, 0.95f, 0.95f, 0.95f)
                val lidTilt = furn.openProgress * 1.1f
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY + 0.28f + furn.openProgress * 0.14f, furn.worldZ - furn.openProgress * 0.18f, 0.94f, 0.16f, 0.66f, furn.facingYaw + lidTilt * 0.2f, TextureKind.PANEL_METAL, 1.1f, 1.1f, 1.1f)
            }
            FurnitureKind.GRAMOPHONE -> {
                // Wooden base + spinning vinyl disc + brass horn!
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY, furn.worldZ, 0.50f, 0.36f, 0.50f, furn.facingYaw, TextureKind.ORNATE_DOOR, 1f, 1f, 1f)
                val spin = if (furn.isOpen) timeSec * 5f else 0f
                drawScaledMesh(octCylinderMesh, furn.worldX, furn.worldY + 0.20f, furn.worldZ, 0.32f, 0.32f, 0.04f, spin, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f)
                drawScaledMesh(coneMesh, furn.worldX, furn.worldY + 0.46f, furn.worldZ - 0.08f, 0.34f, 0.34f, 0.34f, furn.facingYaw, TextureKind.ITEM_GOLD, 1.2f, 1.2f, 1.0f)
            }
            FurnitureKind.NOTE -> {
                // Parchment note pinned on wall / crate
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY, furn.worldZ, 0.05f, 0.36f, 0.28f, 0f, TextureKind.BONE, 1.2f, 1.15f, 1.0f)
            }
        }
    }

    private fun drawUndergroundTrainAndConsole(puzzle: PuzzleProgress, timeSec: Float) {
        val (tx, tz) = ManorMap.tileCenter(10, 26)
        // Iron rails & sleepers along z=26
        drawScaledMesh(unitBoxMesh, tx, 0.08f, tz - 0.7f, 28f, 0.08f, 0.12f, 0f, TextureKind.PANEL_METAL, 0.9f, 0.9f, 0.95f)
        drawScaledMesh(unitBoxMesh, tx, 0.08f, tz + 0.7f, 28f, 0.08f, 0.12f, 0f, TextureKind.PANEL_METAL, 0.9f, 0.9f, 0.95f)

        // Retro Steel & Crimson Underground Train Car
        val trainMoveOffset = if (puzzle.trainActivated) (timeSec % 3f) * 0.05f else 0f
        val carX = tx + trainMoveOffset
        drawScaledMesh(unitBoxMesh, carX, 1.25f, tz, 11.5f, 2.2f, 2.1f, 0f, TextureKind.PANEL_METAL, 0.78f, 0.80f, 0.86f)
        drawScaledMesh(unitBoxMesh, carX, 1.15f, tz - 1.06f, 11.2f, 0.45f, 0.06f, 0f, TextureKind.CARPET_CRIMSON, 1.1f, 1.1f, 1.1f)
        // Curved train roof
        drawScaledMesh(octCylinderMesh, carX, 2.40f, tz, 1.1f, 11.4f, 0.7f, 0f, TextureKind.PANEL_METAL, 0.72f, 0.74f, 0.80f)
        // Train windows
        for (wIdx in -4..4 step 2) {
            drawScaledMesh(unitBoxMesh, carX + wIdx * 1.15f, 1.65f, tz - 1.06f, 0.75f, 0.55f, 0.05f, 0f, if (puzzle.powerRestored) TextureKind.TORCH_FLAME else TextureKind.VAMPIRE_COAT, 1f, 1f, 1f)
        }
        // Train twin headlights when power is restored
        if (puzzle.powerRestored) {
            GLES20.glUniform1f(uUnlit, 1f)
            drawScaledMesh(octCylinderMesh, carX - 5.76f, 1.1f, tz - 0.55f, 0.25f, 0.10f, 0.25f, 0f, TextureKind.TORCH_FLAME, 1.3f, 1.25f, 1f)
            drawScaledMesh(octCylinderMesh, carX - 5.76f, 1.1f, tz + 0.55f, 0.25f, 0.10f, 0.25f, 0f, TextureKind.TORCH_FLAME, 1.3f, 1.25f, 1f)
            GLES20.glUniform1f(uUnlit, 0f)
        }

        // Train Control Console on the platform at (7, 25)
        val (cx, cz) = ManorMap.TRAIN_CONSOLE_POS
        drawScaledMesh(unitBoxMesh, cx, 0.65f, cz, 0.72f, 1.30f, 0.52f, 0f, TextureKind.PANEL_METAL, 1f, 1f, 1f)
        GLES20.glUniform1f(uUnlit, 1f)
        val lampTex = if (puzzle.powerRestored) TextureKind.ITEM_CYAN else TextureKind.ITEM_RED
        drawScaledMesh(octCylinderMesh, cx, 1.35f, cz, 0.16f, 0.12f, 0.16f, 0f, lampTex, 1.4f, 1.4f, 1.4f)
        GLES20.glUniform1f(uUnlit, 0f)
    }

    private fun drawHeldFlashlightViewmodel(
        eyeX: Float, eyeY: Float, eyeZ: Float,
        yaw: Float, pitch: Float, bobPhase: Float, flashOn: Boolean
    ) {
        val bobY = sin(bobPhase * 2f) * 0.015f
        val bobX = cos(bobPhase) * 0.012f
        val yawDeg = Math.toDegrees(-yaw.toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(pitch.toDouble()).toFloat()

        // Left-hand flashlight
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, -0.24f + bobX, -0.22f + bobY, -0.44f)
        Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, 0.055f, 0.26f, 0.055f)
        drawMesh(octCylinderMesh, TextureKind.PANEL_METAL, modelMatrix, 0.85f, 0.88f, 0.92f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, -0.24f + bobX, -0.22f + bobY, -0.58f)
        Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, 0.085f, 0.07f, 0.085f)
        drawMesh(octCylinderMesh, TextureKind.IRON_BARS, modelMatrix, 1f, 1f, 1f)

        if (flashOn) {
            GLES20.glUniform1f(uUnlit, 1f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, -0.24f + bobX, -0.22f + bobY, -0.62f)
            Matrix.scaleM(modelMatrix, 0, 0.06f, 0.06f, 0.01f)
            drawMesh(unitBoxMesh, TextureKind.TORCH_FLAME, modelMatrix, 1.3f, 1.2f, 0.9f)
            GLES20.glUniform1f(uUnlit, 0f)
        }
    }

    private fun drawHeldItemInRightHand(
        eyeX: Float, eyeY: Float, eyeZ: Float,
        yaw: Float, pitch: Float, bobPhase: Float, swingTimer: Float, itemId: ItemId
    ) {
        val bobY = sin(bobPhase * 2f + 1.1f) * 0.016f
        val bobX = cos(bobPhase + 0.5f) * 0.012f
        val swingArc = sin((swingTimer / 0.30f).coerceIn(0f, 1f) * Math.PI.toFloat())
        val yawDeg = Math.toDegrees(-yaw.toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(pitch.toDouble()).toFloat() - swingArc * 38f

        fun drawHandPart(ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, mesh: GpuMesh, tex: TextureKind, r: Float = 1f, g: Float = 1f, b: Float = 1f) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, 0.25f + bobX + ox, -0.22f + bobY + oy, -0.46f - swingArc * 0.12f + oz)
            Matrix.rotateM(modelMatrix, 0, 70f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            drawMesh(mesh, tex, modelMatrix, r, g, b)
        }

        // Gloved / courier forearm & fingers holding the item
        drawHandPart(0.03f, -0.07f, 0.14f, 0.07f, 0.22f, 0.07f, octCylinderMesh, TextureKind.SERVANT_GARB, 0.9f, 0.9f, 0.9f)
        drawHandPart(0.0f, -0.02f, 0.05f, 0.075f, 0.08f, 0.075f, unitBoxMesh, TextureKind.VAMPIRE_SKIN, 0.95f, 0.85f, 0.78f)

        when (itemId) {
            ItemId.CELL_KEY, ItemId.STORAGE_KEY, ItemId.GATE_KEY, ItemId.TUNNEL_KEY, ItemId.TRAIN_KEY -> {
                val tex = if (itemId == ItemId.TUNNEL_KEY || itemId == ItemId.TRAIN_KEY) TextureKind.ITEM_CYAN else TextureKind.ITEM_GOLD
                drawHandPart(0f, 0.02f, -0.05f, 0.08f, 0.02f, 0.08f, octCylinderMesh, tex, 1.2f, 1.2f, 1f)
                drawHandPart(0f, 0.02f, -0.14f, 0.025f, 0.14f, 0.025f, unitBoxMesh, tex, 1.2f, 1.2f, 1f)
                drawHandPart(0.02f, 0.02f, -0.19f, 0.04f, 0.04f, 0.025f, unitBoxMesh, tex, 1.2f, 1.2f, 1f)
            }
            ItemId.SCREWDRIVER -> {
                drawHandPart(0f, 0f, -0.02f, 0.045f, 0.12f, 0.045f, octCylinderMesh, TextureKind.ITEM_RED, 1.2f, 1f, 1f)
                drawHandPart(0f, 0f, -0.14f, 0.015f, 0.16f, 0.015f, octCylinderMesh, TextureKind.PANEL_METAL, 1.3f, 1.3f, 1.3f)
            }
            ItemId.WIRE_CUTTERS -> {
                drawHandPart(-0.02f, 0f, -0.06f, 0.03f, 0.18f, 0.03f, unitBoxMesh, TextureKind.ITEM_RED, 1.2f, 1f, 1f)
                drawHandPart(0.02f, 0f, -0.06f, 0.03f, 0.18f, 0.03f, unitBoxMesh, TextureKind.PANEL_METAL, 1.3f, 1.3f, 1.3f)
            }
            ItemId.METAL_LEVER -> {
                drawHandPart(0f, 0.02f, -0.10f, 0.035f, 0.30f, 0.035f, octCylinderMesh, TextureKind.PANEL_METAL, 1.3f, 1.3f, 1.3f)
                drawHandPart(0f, 0.02f, -0.22f, 0.055f, 0.08f, 0.055f, octCylinderMesh, TextureKind.ITEM_RED, 1.2f, 1f, 1f)
            }
            ItemId.ELECTRICAL_FUSE -> {
                GLES20.glUniform1f(uUnlit, 1f)
                drawHandPart(0f, 0.02f, -0.06f, 0.055f, 0.14f, 0.055f, octCylinderMesh, TextureKind.ITEM_CYAN, 1.2f, 1.4f, 1.4f)
                GLES20.glUniform1f(uUnlit, 0f)
            }
            else -> {
                drawHandPart(0f, 0.02f, -0.06f, 0.06f, 0.14f, 0.06f, octCylinderMesh, TextureKind.ITEM_CYAN, 1.2f, 1.3f, 1.3f)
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

        GLES20.glUniform2f(uSnapGrid, 320f, 200f)
        GLES20.glUniform3f(uCamPos, camX, camY, camZ)
        GLES20.glUniform3f(uCamDir, 0f, -0.05f, -1f)
        GLES20.glUniform1f(uFlashOn, 1f)
        GLES20.glUniform1f(uFlashPower, 1.0f)
        GLES20.glUniform3f(uFogColor, 0.05f, 0.06f, 0.10f)
        GLES20.glUniform1f(uFogStart, 5.0f)
        GLES20.glUniform1f(uFogEnd, 24.0f)
        GLES20.glUniform1f(uAmbient, 0.52f)

        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(introFloorMesh, TextureKind.GARDEN_GRASS, modelMatrix, 1f, 1f, 1f)
        drawMesh(introManorMesh, TextureKind.STONE_WALL, modelMatrix, 1f, 1f, 1f)

        GLES20.glUniform1f(uUnlit, 1f)
        drawScaledMesh(unitBoxMesh, 1.45f, 2.35f, 2.0f, 0.22f, 0.30f, 0.22f, 0f, TextureKind.TORCH_FLAME, 1.2f, 1.1f, 0.9f)
        GLES20.glUniform1f(uUnlit, 0f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -1.1f, 0f, 1.5f)
        Matrix.rotateM(modelMatrix, 0, -intro.outerDoorOpen * 85f, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, 2.2f, 2.95f, 0.2f)
        drawMesh(doorPanelMesh, TextureKind.ORNATE_DOOR, modelMatrix, 1f, 1f, 1f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -1.1f, 0f, -2.5f)
        Matrix.rotateM(modelMatrix, 0, -intro.innerDoorSlam * 85f, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, 2.2f, 2.95f, 0.2f)
        drawMesh(doorPanelMesh, TextureKind.ORNATE_DOOR, modelMatrix, 1f, 1f, 1f)

        // Courier holding the Delivery Parcel in hands!
        drawScaledMesh(unitBoxMesh, camX + 0.26f, camY - 0.32f, camZ - 0.50f, 0.32f, 0.22f, 0.32f, 0.22f, TextureKind.PARCEL_BOX, 1f, 1f, 1f)

        if (intro.skeletonReveal > 0.05f) {
            val skZ = -1.75f + intro.skeletonReveal * 0.45f
            drawEnemy(
                EnemyEntity(
                    id = "intro_sk",
                    type = EnemyType.SKELETON,
                    x = 0f, z = skZ, yaw = 0f,
                    speedPatrol = 0f, speedChase = 0f, sightRange = 0f, hearingRange = 0f, catchRadius = 0f,
                    waypoints = emptyList(),
                    animPhase = scene.timeSec * 8f
                ),
                scene.timeSec
            )
        }
    }

    private fun drawPuzzleObjects(puzzle: PuzzleProgress, timeSec: Float) {
        val (px, pz) = ManorMap.ELECTRICAL_PANEL_POS
        drawScaledMesh(unitBoxMesh, px, 1.45f, pz, 0.68f, 0.84f, 0.16f, 0f, TextureKind.PANEL_METAL, 1f, 1f, 1f)
        if (!puzzle.panelCoverRemoved) {
            drawScaledMesh(unitBoxMesh, px, 1.45f, pz + 0.09f, 0.56f, 0.70f, 0.05f, 0f, TextureKind.DARK_WOOD, 0.9f, 0.95f, 1f)
        } else if (!puzzle.powerRestored) {
            val blink = if ((timeSec * 3f).toInt() % 2 == 0) 1.5f else 0.7f
            GLES20.glUniform1f(uUnlit, 1f)
            drawScaledMesh(octCylinderMesh, px, 1.45f, pz + 0.09f, 0.16f, 0.24f, 0.08f, 0f, TextureKind.ITEM_RED, blink, 0.3f, 0.3f)
            GLES20.glUniform1f(uUnlit, 0f)
        } else {
            GLES20.glUniform1f(uUnlit, 1f)
            drawScaledMesh(octCylinderMesh, px, 1.45f, pz + 0.09f, 0.16f, 0.24f, 0.08f, 0f, TextureKind.ITEM_CYAN, 0.8f, 1.6f, 1.3f)
            GLES20.glUniform1f(uUnlit, 0f)
        }

        if (!puzzle.wiresCut) {
            val (wx, wz) = ManorMap.GATE_WIRES_POS
            val spark = if ((timeSec * 10f).toInt() % 3 == 0) 1.6f else 1.0f
            drawScaledMesh(octCylinderMesh, wx, 1.10f, wz, 0.05f, 2.2f, 0.05f, 1.4f, TextureKind.HAZARD_WIRE, spark, spark, 1f)
            drawScaledMesh(octCylinderMesh, wx, 1.62f, wz, 0.05f, 2.2f, 0.05f, -1.4f, TextureKind.HAZARD_WIRE, spark, spark, 1f)
        }

        val (mx, mz) = ManorMap.GATE_MECHANISM_POS
        drawScaledMesh(unitBoxMesh, mx, 1.15f, mz, 0.38f, 0.54f, 0.28f, 0f, TextureKind.PANEL_METAL, 1f, 1f, 1f)
        if (puzzle.leverInstalled) {
            val tilt = if (puzzle.backGateUnlocked) -0.45f else 0.45f
            drawScaledMesh(octCylinderMesh, mx, 1.40f, mz + 0.18f, 0.05f, 0.54f, 0.05f, tilt, TextureKind.ITEM_GOLD, 1.2f, 1.2f, 1.2f)
        }
    }

    private fun drawWorldItem(item: WorldItem, timeSec: Float) {
        val bob = sin(timeSec * 2.8f + item.worldX) * 0.045f
        val spin = timeSec * 1.6f
        val y = item.worldY + bob

        when (item.itemId) {
            ItemId.CELL_KEY, ItemId.STORAGE_KEY, ItemId.GATE_KEY, ItemId.TUNNEL_KEY, ItemId.TRAIN_KEY -> {
                val tex = if (item.itemId == ItemId.TUNNEL_KEY || item.itemId == ItemId.TRAIN_KEY) TextureKind.ITEM_CYAN else TextureKind.ITEM_GOLD
                drawScaledMesh(octCylinderMesh, item.worldX, y, item.worldZ, 0.16f, 0.04f, 0.16f, spin, tex, 1.1f, 1.2f, 1.0f)
                drawScaledMesh(unitBoxMesh, item.worldX + cos(spin) * 0.14f, y, item.worldZ - sin(spin) * 0.14f, 0.24f, 0.04f, 0.05f, spin, tex, 1.1f, 1.2f, 1.0f)
                drawScaledMesh(unitBoxMesh, item.worldX + cos(spin) * 0.22f, y - 0.03f, item.worldZ - sin(spin) * 0.22f, 0.06f, 0.06f, 0.04f, spin, tex, 1.1f, 1.2f, 1.0f)
            }
            ItemId.FLASHLIGHT -> {
                drawScaledMesh(octCylinderMesh, item.worldX, y, item.worldZ, 0.07f, 0.30f, 0.07f, spin, TextureKind.PANEL_METAL, 1.1f, 1.1f, 1.2f)
                drawScaledMesh(coneMesh, item.worldX, y + 0.16f, item.worldZ, 0.11f, 0.10f, 0.11f, spin, TextureKind.ITEM_GOLD, 1.2f, 1.2f, 1.2f)
            }
            ItemId.SCREWDRIVER -> {
                drawScaledMesh(octCylinderMesh, item.worldX, y + 0.06f, item.worldZ, 0.06f, 0.18f, 0.06f, spin, TextureKind.ITEM_RED, 1.2f, 1.0f, 1.0f)
                drawScaledMesh(octCylinderMesh, item.worldX, y - 0.09f, item.worldZ, 0.02f, 0.20f, 0.02f, spin, TextureKind.PANEL_METAL, 1.3f, 1.3f, 1.3f)
            }
            ItemId.WIRE_CUTTERS -> {
                drawScaledMesh(unitBoxMesh, item.worldX, y, item.worldZ, 0.28f, 0.06f, 0.08f, spin + 0.3f, TextureKind.ITEM_RED, 1.2f, 1.1f, 1.1f)
                drawScaledMesh(unitBoxMesh, item.worldX, y, item.worldZ, 0.28f, 0.06f, 0.08f, spin - 0.3f, TextureKind.PANEL_METAL, 1.2f, 1.2f, 1.2f)
            }
            ItemId.ELECTRICAL_FUSE -> {
                GLES20.glUniform1f(uUnlit, 1f)
                drawScaledMesh(octCylinderMesh, item.worldX, y, item.worldZ, 0.08f, 0.22f, 0.08f, spin, TextureKind.ITEM_CYAN, 1.2f, 1.4f, 1.4f)
                GLES20.glUniform1f(uUnlit, 0f)
            }
            ItemId.METAL_LEVER -> {
                drawScaledMesh(octCylinderMesh, item.worldX, y, item.worldZ, 0.045f, 0.44f, 0.045f, spin, TextureKind.PANEL_METAL, 1.3f, 1.3f, 1.3f)
                drawScaledMesh(octCylinderMesh, item.worldX, y + 0.20f, item.worldZ, 0.075f, 0.12f, 0.075f, spin, TextureKind.ITEM_RED, 1.2f, 1f, 1f)
            }
            ItemId.BATTERY, ItemId.SPARE_BATTERY -> {
                drawScaledMesh(octCylinderMesh, item.worldX, y, item.worldZ, 0.09f, 0.22f, 0.09f, spin, TextureKind.ITEM_CYAN, 1.2f, 1.3f, 1.3f)
                drawScaledMesh(octCylinderMesh, item.worldX, y + 0.12f, item.worldZ, 0.04f, 0.04f, 0.04f, spin, TextureKind.ITEM_GOLD, 1.3f, 1.3f, 1.3f)
            }
        }
    }

    private fun drawEnemy(enemy: EnemyEntity, timeSec: Float) {
        val walkSwing = sin(enemy.animPhase) * 0.42f
        val staggerTilt = if (enemy.aiState == EnemyAiState.STUNNED) sin(timeSec * 22f) * 14f else 0f
        val chaseLean = if (enemy.aiState == EnemyAiState.CHASE) 10f else 0f
        val yawDeg = Math.toDegrees(-enemy.yaw.toDouble()).toFloat() + staggerTilt

        when (enemy.type) {
            EnemyType.NOSFERATU -> {
                // Detailed Nosferatu: layered flared coat + crimson lining + belt + high collar + sculpted bald skull + glowing red eyes + 3-claw hands!
                drawEnemyPart(octCylinderMesh, enemy.x, 0.90f, enemy.z, yawDeg, 0f, 0f, 0f, 0.58f, 1.36f, 0.44f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, chaseLean * 0.01f)
                // Crimson inner lining & belt sash
                drawEnemyPart(unitBoxMesh, enemy.x, 1.28f, enemy.z, yawDeg, 0f, 0f, 0.19f, 0.24f, 0.85f, 0.05f, TextureKind.CARPET_CRIMSON, 1.1f, 0.9f, 0.9f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.25f, enemy.z, yawDeg, 0f, 0f, 0f, 0.50f, 0.09f, 0.34f, TextureKind.ITEM_GOLD, 0.7f, 0.6f, 0.3f)
                // Broad gaunt chest + shoulders
                drawEnemyPart(unitBoxMesh, enemy.x, 1.62f, enemy.z, yawDeg, 0f, 0f, 0f, 0.62f, 0.48f, 0.32f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f)
                // High pointed gothic collar wrapping neck
                drawEnemyPart(coneMesh, enemy.x, 1.98f, enemy.z, yawDeg, 0f, 0f, -0.15f, 0.54f, 0.42f, 0.22f, TextureKind.VAMPIRE_COAT, 1.2f, 0.85f, 0.95f)
                // Bald sculpted pale skull + cheekbones + pointed ears + glowing crimson eyes!
                drawEnemyPart(octCylinderMesh, enemy.x, 2.04f, enemy.z, yawDeg, 0f, 0f, 0.02f, 0.28f, 0.36f, 0.31f, TextureKind.VAMPIRE_SKIN, 1.05f, 1.05f, 1.1f)
                drawEnemyPart(coneMesh, enemy.x, 2.08f, enemy.z, yawDeg, -0.17f, 0f, 0f, 0.07f, 0.16f, 0.07f, TextureKind.VAMPIRE_SKIN, 1f, 1f, 1f)
                drawEnemyPart(coneMesh, enemy.x, 2.08f, enemy.z, yawDeg, 0.17f, 0f, 0f, 0.07f, 0.16f, 0.07f, TextureKind.VAMPIRE_SKIN, 1f, 1f, 1f)
                GLES20.glUniform1f(uUnlit, 1f)
                drawEnemyPart(unitBoxMesh, enemy.x, 2.07f, enemy.z, yawDeg, -0.065f, 0f, 0.16f, 0.045f, 0.03f, 0.03f, TextureKind.ITEM_RED, 1.6f, 0.2f, 0.2f)
                drawEnemyPart(unitBoxMesh, enemy.x, 2.07f, enemy.z, yawDeg, 0.065f, 0f, 0.16f, 0.045f, 0.03f, 0.03f, TextureKind.ITEM_RED, 1.6f, 0.2f, 0.2f)
                GLES20.glUniform1f(uUnlit, 0f)
                // Two-segment articulated arms + 3 distinct long pale claws per hand
                val reachFwd = if (enemy.aiState == EnemyAiState.CHASE) 0.7f else 0.15f
                drawEnemyPart(octCylinderMesh, enemy.x, 1.56f, enemy.z, yawDeg, -0.35f, 0f, 0.06f, 0.12f, 0.44f, 0.12f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, walkSwing + reachFwd)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.56f, enemy.z, yawDeg, 0.35f, 0f, 0.06f, 0.12f, 0.44f, 0.12f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, -walkSwing + reachFwd)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.16f, enemy.z, yawDeg, -0.35f, 0f, 0.14f, 0.10f, 0.42f, 0.10f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, walkSwing + reachFwd * 1.1f)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.16f, enemy.z, yawDeg, 0.35f, 0f, 0.14f, 0.10f, 0.42f, 0.10f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, -walkSwing + reachFwd * 1.1f)
                // 3 long claws left & right
                for (c in -1..1) {
                    drawEnemyPart(coneMesh, enemy.x, 0.92f, enemy.z, yawDeg, -0.35f + c * 0.04f, 0f, 0.22f, 0.028f, 0.22f, 0.028f, TextureKind.VAMPIRE_SKIN, 1.2f, 1.2f, 1.2f, walkSwing + reachFwd)
                    drawEnemyPart(coneMesh, enemy.x, 0.92f, enemy.z, yawDeg, 0.35f + c * 0.04f, 0f, 0.22f, 0.028f, 0.22f, 0.028f, TextureKind.VAMPIRE_SKIN, 1.2f, 1.2f, 1.2f, -walkSwing + reachFwd)
                }
                // Articulated legs + boots
                drawEnemyPart(octCylinderMesh, enemy.x, 0.34f, enemy.z, yawDeg, -0.14f, 0f, 0f, 0.14f, 0.68f, 0.14f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, -walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.34f, enemy.z, yawDeg, 0.14f, 0f, 0f, 0.14f, 0.68f, 0.14f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, walkSwing)
            }
            EnemyType.OLD_SERVANT -> {
                // Detailed Old Servant: hunched patched coat, apron, belt, crooked head, glowing eyes, walking cane + swinging dim lantern!
                drawEnemyPart(octCylinderMesh, enemy.x, 0.80f, enemy.z, yawDeg, 0f, 0f, 0.08f, 0.48f, 0.78f, 0.42f, TextureKind.SERVANT_GARB, 1f, 1f, 1f)
                drawEnemyPart(unitBoxMesh, enemy.x, 0.84f, enemy.z, yawDeg, 0f, 0f, 0.26f, 0.32f, 0.62f, 0.06f, TextureKind.BONE, 0.72f, 0.68f, 0.60f)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.15f, enemy.z, yawDeg, 0f, 0f, -0.07f, 0.44f, 0.34f, 0.38f, TextureKind.SERVANT_GARB, 0.88f, 0.88f, 0.88f)
                // Wrinkled hunched head + side wisps + yellow eyes
                drawEnemyPart(octCylinderMesh, enemy.x, 1.34f, enemy.z, yawDeg, 0f, 0f, 0.21f, 0.28f, 0.30f, 0.28f, TextureKind.SERVANT_SKIN, 1f, 1f, 1f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.38f, enemy.z, yawDeg, -0.15f, 0f, 0.18f, 0.06f, 0.14f, 0.12f, TextureKind.BONE, 0.8f, 0.8f, 0.8f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.38f, enemy.z, yawDeg, 0.15f, 0f, 0.18f, 0.06f, 0.14f, 0.12f, TextureKind.BONE, 0.8f, 0.8f, 0.8f)
                // Arms + cane + lantern
                drawEnemyPart(octCylinderMesh, enemy.x, 0.78f, enemy.z, yawDeg, -0.29f, 0f, 0.10f, 0.12f, 0.56f, 0.12f, TextureKind.SERVANT_GARB, 1f, 1f, 1f, walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.78f, enemy.z, yawDeg, 0.29f, 0f, 0.14f, 0.12f, 0.56f, 0.12f, TextureKind.SERVANT_GARB, 1f, 1f, 1f, -walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.46f, enemy.z, yawDeg, 0.31f, 0f, 0.28f, 0.045f, 0.92f, 0.045f, TextureKind.DARK_WOOD, 1f, 1f, 1f)
                GLES20.glUniform1f(uUnlit, 1f)
                drawEnemyPart(unitBoxMesh, enemy.x, 0.60f, enemy.z, yawDeg, -0.32f, 0f, 0.28f, 0.10f, 0.16f, 0.10f, TextureKind.TORCH_FLAME, 1.1f, 0.95f, 0.55f)
                GLES20.glUniform1f(uUnlit, 0f)
                // Legs
                drawEnemyPart(octCylinderMesh, enemy.x, 0.28f, enemy.z, yawDeg, -0.12f, 0f, 0f, 0.14f, 0.56f, 0.14f, TextureKind.SERVANT_GARB, 1f, 1f, 1f, -walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.28f, enemy.z, yawDeg, 0.12f, 0f, 0f, 0.14f, 0.56f, 0.14f, TextureKind.SERVANT_GARB, 1f, 1f, 1f, walkSwing)
            }
            EnemyType.SKELETON -> {
                // Detailed anatomical Skeleton with 3 rib tiers, spine, cranium, jaw, dark eye sockets, & rusted guard halberd!
                drawEnemyPart(octCylinderMesh, enemy.x, 1.08f, enemy.z, yawDeg, 0f, 0f, -0.05f, 0.08f, 0.66f, 0.08f, TextureKind.BONE, 1f, 1f, 1f)
                // 3 distinct ribcage rings + sternum
                drawEnemyPart(unitBoxMesh, enemy.x, 1.29f, enemy.z, yawDeg, 0f, 0f, 0.02f, 0.38f, 0.07f, 0.22f, TextureKind.BONE, 1f, 1f, 1f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.16f, enemy.z, yawDeg, 0f, 0f, 0.02f, 0.34f, 0.07f, 0.21f, TextureKind.BONE, 0.96f, 0.96f, 0.96f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.03f, enemy.z, yawDeg, 0f, 0f, 0.02f, 0.28f, 0.07f, 0.18f, TextureKind.BONE, 0.92f, 0.92f, 0.92f)
                // Pelvis
                drawEnemyPart(unitBoxMesh, enemy.x, 0.78f, enemy.z, yawDeg, 0f, 0f, 0f, 0.32f, 0.12f, 0.18f, TextureKind.BONE, 0.95f, 0.95f, 0.95f)
                // Cranium + cheekbones + jaw + hollow eye sockets
                drawEnemyPart(octCylinderMesh, enemy.x, 1.59f, enemy.z, yawDeg, 0f, 0f, 0.02f, 0.25f, 0.26f, 0.26f, TextureKind.BONE, 1.05f, 1.05f, 1f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.44f, enemy.z, yawDeg, 0f, 0f, 0.07f, 0.15f, 0.09f, 0.16f, TextureKind.BONE, 0.9f, 0.9f, 0.9f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.59f, enemy.z, yawDeg, -0.055f, 0f, 0.14f, 0.06f, 0.06f, 0.03f, TextureKind.VAMPIRE_COAT, 0.4f, 0.3f, 0.3f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.59f, enemy.z, yawDeg, 0.055f, 0f, 0.14f, 0.06f, 0.06f, 0.03f, TextureKind.VAMPIRE_COAT, 0.4f, 0.3f, 0.3f)
                // Arms + Rusted Iron Halberd Spear
                drawEnemyPart(octCylinderMesh, enemy.x, 1.06f, enemy.z, yawDeg, -0.25f, 0f, 0.05f, 0.075f, 0.58f, 0.075f, TextureKind.BONE, 1f, 1f, 1f, walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.06f, enemy.z, yawDeg, 0.25f, 0f, 0.07f, 0.075f, 0.58f, 0.075f, TextureKind.BONE, 1f, 1f, 1f, -walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.02f, enemy.z, yawDeg, 0.28f, 0f, 0.18f, 0.04f, 1.85f, 0.04f, TextureKind.DARK_WOOD, 1f, 1f, 1f)
                drawEnemyPart(coneMesh, enemy.x, 1.98f, enemy.z, yawDeg, 0.28f, 0f, 0.18f, 0.12f, 0.28f, 0.04f, TextureKind.PANEL_METAL, 1.1f, 1.0f, 1.0f)
                // Legs
                drawEnemyPart(octCylinderMesh, enemy.x, 0.38f, enemy.z, yawDeg, -0.11f, 0f, 0f, 0.085f, 0.72f, 0.085f, TextureKind.BONE, 1f, 1f, 1f, -walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.38f, enemy.z, yawDeg, 0.11f, 0f, 0f, 0.085f, 0.72f, 0.085f, TextureKind.BONE, 1f, 1f, 1f, walkSwing)
            }
        }
    }

    private fun drawEnemyPart(
        mesh: GpuMesh,
        ex: Float, ey: Float, ez: Float,
        yawDeg: Float,
        ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        tex: TextureKind,
        r: Float, g: Float, b: Float,
        swingPitchRad: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, ex, ey, ez)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, ox, oy, oz)
        if (swingPitchRad != 0f) {
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(swingPitchRad.toDouble()).toFloat(), 1f, 0f, 0f)
        }
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(mesh, tex, modelMatrix, r, g, b)
    }

    private fun drawBatSwarm(swarm: BatSwarm, timeSec: Float) {
        for (i in 0..2) {
            val angle = timeSec * 4.5f + i * 2.1f + swarm.phase
            val bx = swarm.x + cos(angle) * 0.45f
            val by = swarm.y + sin(angle * 2.2f) * 0.18f
            val bz = swarm.z + sin(angle) * 0.45f
            val flap = sin(timeSec * 19f + i * 1.3f) * 42f

            drawScaledMesh(octCylinderMesh, bx, by, bz, 0.11f, 0.11f, 0.18f, angle, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f)
            GLES20.glUniform1f(uUnlit, 1f)
            drawScaledMesh(unitBoxMesh, bx, by + 0.03f, bz, 0.06f, 0.03f, 0.06f, angle, TextureKind.ITEM_RED, 1.4f, 0.3f, 0.3f)
            GLES20.glUniform1f(uUnlit, 0f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, bx, by, bz)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(angle.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, flap, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.30f, 0.02f, 0.14f)
            Matrix.translateM(modelMatrix, 0, -0.65f, 0f, 0f)
            drawMesh(unitBoxMesh, TextureKind.VAMPIRE_COAT, modelMatrix, 1f, 1f, 1f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, bx, by, bz)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(angle.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, -flap, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.30f, 0.02f, 0.14f)
            Matrix.translateM(modelMatrix, 0, 0.65f, 0f, 0f)
            drawMesh(unitBoxMesh, TextureKind.VAMPIRE_COAT, modelMatrix, 1f, 1f, 1f)
        }
    }

    private fun drawScaledMesh(
        mesh: GpuMesh,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        yawRad: Float,
        tex: TextureKind,
        r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawRad != 0f) {
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yawRad.toDouble()).toFloat(), 0f, 1f, 0f)
        }
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(mesh, tex, modelMatrix, r, g, b)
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

    private fun buildReusableMeshes() {
        val box = MeshBuilder()
        box.addBox(0f, 0f, 0f, 1f, 1f, 1f)
        unitBoxMesh = box.build()

        val cyl = MeshBuilder()
        cyl.addCylinder(0f, 0f, 0f, 0.5f, 0.5f, 1f, sides = 8)
        octCylinderMesh = cyl.build()

        val cone = MeshBuilder()
        cone.addCylinder(0f, 0f, 0f, 0.5f, 0.04f, 1f, sides = 8)
        coneMesh = cone.build()

        val door = MeshBuilder()
        door.addBox(0.5f, 0.5f, 0f, 1f, 1f, 1f)
        doorPanelMesh = door.build()
    }

    private fun buildIntroSceneMeshes() {
        val floor = MeshBuilder()
        floor.addQuad(-9f, 0f, 9f, 0f, 6f, 9f, 0f, 9f, 6f, 6f, 9f, 0f, -9f, 6f, 0f, -9f, 0f, -9f, 0f, 0f, 0f, 1f, 0f)
        introFloorMesh = floor.build()

        val manor = MeshBuilder()
        manor.addBox(-4.5f, 2.3f, 1.5f, 6.8f, 4.6f, 0.8f, 3f, 2f)
        manor.addBox(4.5f, 2.3f, 1.5f, 6.8f, 4.6f, 0.8f, 3f, 2f)
        manor.addBox(0f, 3.75f, 1.5f, 2.4f, 1.5f, 0.8f, 1f, 1f)
        manor.addCylinder(-1.35f, 1.7f, 2.1f, 0.24f, 0.22f, 3.4f, sides = 8)
        manor.addCylinder(1.35f, 1.7f, 2.1f, 0.24f, 0.22f, 3.4f, sides = 8)
        manor.addBox(-2.4f, 1.8f, -1.5f, 0.6f, 3.6f, 6.0f, 3f, 2f)
        manor.addBox(2.4f, 1.8f, -1.5f, 0.6f, 3.6f, 6.0f, 3f, 2f)
        manor.addBox(0f, 3.5f, -1.5f, 5.2f, 0.4f, 6.0f, 2f, 2f)
        manor.addBox(-1.8f, 1.8f, -2.5f, 1.4f, 3.6f, 0.4f, 1f, 2f)
        manor.addBox(1.8f, 1.8f, -2.5f, 1.4f, 3.6f, 0.4f, 1f, 2f)
        manor.addBox(0f, 3.3f, -2.5f, 2.2f, 0.8f, 0.4f, 1f, 1f)
        manor.addBox(0f, 1.8f, -5.0f, 5.2f, 3.6f, 0.6f, 2f, 2f)
        introManorMesh = manor.build()
    }

    private fun buildStaticWorldMeshes() {
        val builders = mutableMapOf<TextureKind, MeshBuilder>()
        fun builder(kind: TextureKind) = builders.getOrPut(kind) { MeshBuilder() }

        val s = ManorMap.TILE_SIZE
        val h = ManorMap.WALL_HEIGHT
        val fh = ManorMap.FENCE_HEIGHT

        for (tz in 0 until ManorMap.MAP_HEIGHT) {
            for (tx in 0 until ManorMap.MAP_WIDTH) {
                val ch = ManorMap.tileAt(tx, tz)
                val x0 = tx * s
                val x1 = (tx + 1) * s
                val z0 = tz * s
                val z1 = (tz + 1) * s
                val cx = (x0 + x1) * 0.5f
                val cz = (z0 + z1) * 0.5f

                when (ch) {
                    '#' -> {
                        builder(TextureKind.STONE_WALL).addBox(cx, h * 0.5f, cz, s, h, s, 1f, 1.5f)
                    }
                    'P' -> {
                        val floorKind = if (tz <= 5) TextureKind.GARDEN_GRASS else TextureKind.BASEMENT_FLOOR
                        builder(floorKind).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        val ph = if (tz <= 5) 2.4f else h
                        builder(TextureKind.STONE_WALL).addBox(cx, 0.18f, cz, s * 0.6f, 0.36f, s * 0.6f, 0.6f, 0.3f)
                        builder(TextureKind.STONE_WALL).addCylinder(cx, ph * 0.5f, cz, s * 0.25f, s * 0.22f, ph, sides = 8, uScale = 2f, vScale = 1.5f)
                        if (tz > 5) {
                            builder(TextureKind.CEILING_STONE).addQuad(x0, h, z0, 0f, 1f, x1, h, z0, 1f, 1f, x1, h, z1, 1f, 0f, x0, h, z1, 0f, 0f, 0f, -1f, 0f)
                        }
                    }
                    'F' -> {
                        builder(TextureKind.GARDEN_GRASS).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        builder(TextureKind.STONE_WALL).addBox(cx, 0.32f, cz, s, 0.64f, s, 1f, 0.4f)
                        builder(TextureKind.IRON_BARS).addBox(cx, 0.64f + (fh - 0.64f) * 0.5f, cz, s * 0.9f, fh - 0.64f, s * 0.2f, 1f, 1f)
                    }
                    'T' -> {
                        // Track bed floor & ceiling for Underground Train
                        builder(TextureKind.BASEMENT_FLOOR).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        builder(TextureKind.CEILING_STONE).addQuad(x0, h, z0, 0f, 1f, x1, h, z0, 1f, 1f, x1, h, z1, 1f, 0f, x0, h, z1, 0f, 0f, 0f, -1f, 0f)
                    }
                    else -> {
                        val floorKind = when (ch) {
                            'g', 'G' -> TextureKind.GARDEN_GRASS
                            'k' -> TextureKind.KITCHEN_TILE
                            ',' -> TextureKind.WOOD_FLOOR
                            's' -> TextureKind.DARK_WOOD
                            'D' -> if (tz == 6) TextureKind.WOOD_FLOOR else TextureKind.BASEMENT_FLOOR
                            else -> TextureKind.BASEMENT_FLOOR
                        }
                        builder(floorKind).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        if (ch != 'g' && ch != 'G') {
                            builder(TextureKind.CEILING_STONE).addQuad(x0, h, z0, 0f, 1f, x1, h, z0, 1f, 1f, x1, h, z1, 1f, 0f, x0, h, z1, 0f, 0f, 0f, -1f, 0f)
                        }
                        if (ch == 'D' || ch == 'G') {
                            val lintelH = h - 2.55f
                            builder(TextureKind.STONE_WALL).addBox(cx, 2.55f + lintelH * 0.5f, cz, s, lintelH, s, 1f, 0.35f)
                        }
                    }
                }
            }
        }

        val (carpX, _) = ManorMap.tileCenter(10, 9)
        builder(TextureKind.CARPET_CRIMSON).addQuad(
            carpX - 0.85f, 0.015f, 13f * s, 0f, 4f,
            carpX + 0.85f, 0.015f, 13f * s, 1f, 4f,
            carpX + 0.85f, 0.015f, 7f * s, 1f, 0f,
            carpX - 0.85f, 0.015f, 7f * s, 0f, 0f,
            0f, 1f, 0f
        )

        val (p1x, _) = ManorMap.tileCenter(9, 7)
        builder(TextureKind.GOTHIC_PORTRAIT).addBox(p1x, 1.85f, 7f * s + 0.05f, 0.95f, 1.25f, 0.08f, 1f, 1f)
        val (p2x, _) = ManorMap.tileCenter(16, 7)
        builder(TextureKind.GOTHIC_PORTRAIT).addBox(p2x, 1.85f, 7f * s + 0.05f, 0.95f, 1.25f, 0.08f, 1f, 1f)

        for ((tx, tz) in listOf(1 to 4, 20 to 2)) {
            val (wx, wz) = ManorMap.tileCenter(tx, tz)
            builder(TextureKind.DEAD_BARK).addCylinder(wx, 1.4f, wz, 0.24f, 0.10f, 2.8f, sides = 6)
            builder(TextureKind.DEAD_BARK).addCylinder(wx + 0.3f, 2.3f, wz, 0.08f, 0.02f, 1.1f, sides = 5)
        }

        for (tl in ManorMap.TORCH_LIGHTS) {
            builder(TextureKind.DARK_WOOD).addCylinder(tl.x, tl.y - 0.08f, tl.z, 0.06f, 0.08f, 0.34f, sides = 6)
        }

        for (prop in ManorMap.STATIC_PROPS) {
            val kind = if (prop.texKind == 1) TextureKind.DARK_WOOD else TextureKind.STONE_WALL
            builder(kind).addBox(prop.x, prop.y, prop.z, prop.sx, prop.sy, prop.sz, 1f, 1f)
        }

        staticBatches.clear()
        for ((kind, b) in builders) {
            staticBatches[kind] = b.build()
        }
    }

    private fun buildShaderProgram(): Int {
        val vs = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform vec2 uSnapGrid;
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
                if (clip.w > 0.08) {
                    vec3 ndc = clip.xyz / clip.w;
                    ndc.x = floor(ndc.x * uSnapGrid.x + 0.5) / uSnapGrid.x;
                    ndc.y = floor(ndc.y * uSnapGrid.y + 0.5) / uSnapGrid.y;
                    clip.xyz = ndc * clip.w;
                }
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
            uniform float uUnlit;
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
                vec3 norm = normalize(vNormal);

                float dirShade = max(dot(norm, normalize(vec3(0.35, 0.85, 0.4))), 0.0) * 0.25 + 0.75;
                vec3 accumLight = vec3(uAmbient * dirShade);

                for (int i = 0; i < 8; i++) {
                    vec3 lVec = uTorchPos[i] - vWorldPos;
                    float lDist = length(lVec);
                    if (lDist < 12.0) {
                        float att = clamp(1.0 - lDist / 12.0, 0.0, 1.0);
                        float ndotl = max(dot(norm, lVec / max(lDist, 0.001)), 0.18);
                        accumLight += uTorchColor[i] * (att * att * 0.98 * ndotl * uTorchFlicker);
                    }
                }

                if (uFlashOn > 0.5) {
                    float cosAngle = dot(toFragDir, normalize(uCamDir));
                    float spot = smoothstep(0.72, 0.95, cosAngle);
                    float atten = clamp(1.0 - dist / 18.0, 0.0, 1.0);
                    accumLight += vec3(1.0, 0.96, 0.86) * (spot * atten * atten * 1.45 * uFlashPower);
                }

                float nearGlow = clamp(1.0 - dist / 4.4, 0.0, 1.0) * 0.26;
                accumLight += vec3(nearGlow);

                vec3 lit = texel.rgb * uTint * accumLight;
                lit = floor(lit * 31.0 + 0.5) / 31.0;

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
