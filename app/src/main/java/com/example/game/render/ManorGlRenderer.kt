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
import kotlin.math.PI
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
    private var uTorchPos = 0
    private var uTorchColor = 0
    private var uTorchFlicker = 0
    private var uUnlit = 0
    private var uSpecPower = 0

    private lateinit var textures: Map<TextureKind, Int>
    private val staticBatches = mutableMapOf<TextureKind, GpuMesh>()
    private lateinit var unitBoxMesh: GpuMesh
    private lateinit var octCylinderMesh: GpuMesh
    private lateinit var coneMesh: GpuMesh
    private lateinit var sphereMesh: GpuMesh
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
        uTorchPos = GLES20.glGetUniformLocation(program, "uTorchPos")
        uTorchColor = GLES20.glGetUniformLocation(program, "uTorchColor")
        uTorchFlicker = GLES20.glGetUniformLocation(program, "uTorchFlicker")
        uUnlit = GLES20.glGetUniformLocation(program, "uUnlit")
        uSpecPower = GLES20.glGetUniformLocation(program, "uSpecPower")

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

        if (scene.mode == GameScreenMode.INTRO) {
            renderIntroFrame(scene)
            return
        }

        val p = scene.player
        val bobOffset = if (p.isHiding) 0f else sin(p.walkBobPhase) * 0.038f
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

        GLES20.glUniform3f(uCamPos, eyeX, eyeY, eyeZ)
        GLES20.glUniform3f(uCamDir, dirX, dirY, dirZ)

        val batFlicker = if (p.batteryLevel < 15f && ((scene.timeSec * 14f).toInt() % 5 == 0)) 0.45f else 1f
        val flashActive = p.hasFlashlight && p.flashlightOn && p.batteryLevel > 0.1f && !p.isHiding
        GLES20.glUniform1f(uFlashOn, if (flashActive) 1f else 0f)
        GLES20.glUniform1f(uFlashPower, ((0.78f + 0.45f * (p.batteryLevel / 100f)) * batFlicker))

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

        // 1. Detailed Static Manor Batches (Walls, Floors, Molding, Door Frames, Tables, Bookshelves, Stove, Trees)
        Matrix.setIdentityM(modelMatrix, 0)
        for ((kind, mesh) in staticBatches) {
            val spec = when (kind) {
                TextureKind.GOLD_BRASS, TextureKind.RUSTED_IRON, TextureKind.PANEL_METAL, TextureKind.KITCHEN_TILE -> 0.55f
                TextureKind.BASEMENT_FLOOR -> 0.30f
                else -> 0.14f
            }
            GLES20.glUniform1f(uSpecPower, spec)
            drawMesh(mesh, kind, modelMatrix, 1f, 1f, 1f)
        }
        GLES20.glUniform1f(uSpecPower, 0.25f)

        // 2. Wall Torch Flames & Sconce Embers
        GLES20.glUniform1f(uUnlit, 1f)
        for ((idx, tLight) in ManorMap.TORCH_LIGHTS.withIndex()) {
            val s = 0.15f + sin(scene.timeSec * 12f + idx) * 0.025f
            drawScaledMesh(coneMesh, tLight.x, tLight.y + 0.17f, tLight.z, s, 0.28f, s, scene.timeSec * 2f, TextureKind.TORCH_FLAME, 1.25f, 1.15f, 1.0f)
            drawScaledMesh(sphereMesh, tLight.x, tLight.y + 0.08f, tLight.z, 0.09f, 0.09f, 0.09f, 0f, TextureKind.TORCH_FLAME, 1.3f, 1.2f, 0.95f)
        }
        GLES20.glUniform1f(uUnlit, 0f)

        // 3. Detailed Hiding Wardrobes with Animated Doors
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

            GLES20.glUniform1f(uSpecPower, if (isIron) 0.60f else 0.28f)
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
            val r = if (door.isEscapeGate && !scene.puzzle.backGateUnlocked) 0.96f else 1f
            drawMesh(doorPanelMesh, tex, modelMatrix, r, 1f, 1f)
        }
        GLES20.glEnable(GLES20.GL_CULL_FACE)

        // 6. Puzzle Objects & Underground Train
        drawPuzzleObjects(scene.puzzle, scene.timeSec)
        drawUndergroundTrainAndConsole(scene.puzzle, scene.timeSec)

        // 7. Collectible Items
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

        // 10. Garden Moon & Halo
        if (isGardenOrIntro) {
            GLES20.glUniform1f(uUnlit, 1f)
            drawScaledMesh(sphereMesh, 24f, 15f, -16f, 2.4f, 2.4f, 2.4f, 0f, TextureKind.BONE, 1.35f, 1.38f, 1.55f)
            GLES20.glUniform1f(uUnlit, 0f)
        }

        // 11. Realistic First-Person Human Hands (Left: Flashlight, Right: Equipped Item)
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
        // Sculpted base plinth + wardrobe body + top gothic cornice
        drawScaledMesh(unitBoxMesh, spot.worldX, 0.08f, spot.worldZ, 1.06f, 0.16f, 1.06f, yawRad, TextureKind.DARK_WOOD, 0.85f, 0.85f, 0.85f)
        drawScaledMesh(unitBoxMesh, spot.worldX, 1.15f, spot.worldZ, 0.98f, 2.18f, 0.98f, yawRad, TextureKind.DARK_WOOD, 0.95f, 0.92f, 0.90f)
        drawScaledMesh(unitBoxMesh, spot.worldX, 2.30f, spot.worldZ, 1.12f, 0.16f, 1.12f, yawRad, TextureKind.DARK_WOOD, 0.88f, 0.86f, 0.84f)
        // Animated front wardrobe door + brass handle
        val swing = spot.doorOpenProgress * 1.15f
        val doorOffX = cos(yawRad) * 0.45f + sin(yawRad + swing) * 0.46f
        val doorOffZ = -sin(yawRad) * 0.45f + cos(yawRad + swing) * 0.46f
        val dx = spot.worldX + doorOffX * 0.45f
        val dz = spot.worldZ + doorOffZ * 0.45f
        drawScaledMesh(unitBoxMesh, dx, 1.14f, dz, 0.88f, 2.02f, 0.08f, yawRad + swing, TextureKind.ORNATE_DOOR, 1f, 1f, 1f)
        drawScaledMesh(sphereMesh, dx, 1.12f, dz + 0.06f, 0.045f, 0.045f, 0.045f, yawRad + swing, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
    }

    private fun drawInteractiveFurniture(furn: InteractiveFurniture, timeSec: Float) {
        when (furn.kind) {
            FurnitureKind.CABINET -> {
                drawScaledMesh(unitBoxMesh, furn.worldX, 0.07f, furn.worldZ, 0.92f, 0.14f, 0.78f, furn.facingYaw, TextureKind.DARK_WOOD, 0.9f, 0.9f, 0.9f)
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY, furn.worldZ, 0.85f, 1.44f, 0.72f, furn.facingYaw, TextureKind.DARK_WOOD, 1f, 1f, 1f)
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY + 0.76f, furn.worldZ, 0.94f, 0.10f, 0.80f, furn.facingYaw, TextureKind.DARK_WOOD, 0.92f, 0.92f, 0.92f)
                val swing = furn.openProgress * 1.3f
                val frontX = furn.worldX + sin(furn.facingYaw) * 0.39f
                val frontZ = furn.worldZ + cos(furn.facingYaw) * 0.39f
                drawScaledMesh(unitBoxMesh, frontX, furn.worldY, frontZ, 0.78f, 1.34f, 0.07f, furn.facingYaw + swing, TextureKind.ORNATE_DOOR, 1.1f, 1.05f, 1f)
            }
            FurnitureKind.DRAWER -> {
                val slide = furn.openProgress * 0.42f
                val dx = furn.worldX + sin(furn.facingYaw) * slide
                val dz = furn.worldZ + cos(furn.facingYaw) * slide
                drawScaledMesh(unitBoxMesh, dx, furn.worldY, dz, 0.74f, 0.24f, 0.56f, furn.facingYaw, TextureKind.ORNATE_DOOR, 1.15f, 1.1f, 1f)
                drawScaledMesh(sphereMesh, dx + sin(furn.facingYaw) * 0.31f, furn.worldY, dz + cos(furn.facingYaw) * 0.31f, 0.045f, 0.045f, 0.045f, 0f, TextureKind.GOLD_BRASS, 1.25f, 1.2f, 1f)
            }
            FurnitureKind.CHEST -> {
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY, furn.worldZ, 0.94f, 0.46f, 0.64f, furn.facingYaw, TextureKind.DARK_WOOD, 0.95f, 0.95f, 0.95f)
                // Iron chest bands + brass lockplate
                drawScaledMesh(unitBoxMesh, furn.worldX - 0.32f, furn.worldY, furn.worldZ, 0.08f, 0.48f, 0.67f, furn.facingYaw, TextureKind.RUSTED_IRON, 1.1f, 1.1f, 1.1f)
                drawScaledMesh(unitBoxMesh, furn.worldX + 0.32f, furn.worldY, furn.worldZ, 0.08f, 0.48f, 0.67f, furn.facingYaw, TextureKind.RUSTED_IRON, 1.1f, 1.1f, 1.1f)
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY + 0.08f, furn.worldZ + 0.34f, 0.14f, 0.16f, 0.04f, furn.facingYaw, TextureKind.GOLD_BRASS, 1.15f, 1.15f, 1f)
                val lidTilt = furn.openProgress * 1.1f
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY + 0.28f + furn.openProgress * 0.14f, furn.worldZ - furn.openProgress * 0.18f, 0.98f, 0.16f, 0.68f, furn.facingYaw + lidTilt * 0.2f, TextureKind.RUSTED_IRON, 1.1f, 1.1f, 1.1f)
            }
            FurnitureKind.GRAMOPHONE -> {
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY, furn.worldZ, 0.54f, 0.36f, 0.54f, furn.facingYaw, TextureKind.ORNATE_DOOR, 1f, 1f, 1f)
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY - 0.19f, furn.worldZ, 0.58f, 0.06f, 0.58f, furn.facingYaw, TextureKind.DARK_WOOD, 0.9f, 0.9f, 0.9f)
                val spin = if (furn.isOpen) timeSec * 5f else 0f
                drawScaledMesh(octCylinderMesh, furn.worldX, furn.worldY + 0.20f, furn.worldZ, 0.36f, 0.03f, 0.36f, spin, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f)
                drawScaledMesh(octCylinderMesh, furn.worldX, furn.worldY + 0.22f, furn.worldZ, 0.10f, 0.035f, 0.10f, spin, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
                drawScaledMesh(octCylinderMesh, furn.worldX, furn.worldY + 0.34f, furn.worldZ - 0.18f, 0.05f, 0.28f, 0.05f, furn.facingYaw, TextureKind.GOLD_BRASS, 1.1f, 1.1f, 1f)
                drawScaledMesh(coneMesh, furn.worldX, furn.worldY + 0.52f, furn.worldZ - 0.08f, 0.38f, 0.36f, 0.38f, furn.facingYaw, TextureKind.GOLD_BRASS, 1.25f, 1.25f, 1.0f)
            }
            FurnitureKind.NOTE -> {
                drawScaledMesh(unitBoxMesh, furn.worldX, furn.worldY, furn.worldZ, 0.05f, 0.38f, 0.30f, 0f, TextureKind.BONE, 1.2f, 1.15f, 1.0f)
                drawScaledMesh(sphereMesh, furn.worldX - 0.03f, furn.worldY + 0.14f, furn.worldZ, 0.025f, 0.025f, 0.025f, 0f, TextureKind.ITEM_RED, 1.2f, 1f, 1f)
            }
        }
    }

    private fun drawUndergroundTrainAndConsole(puzzle: PuzzleProgress, timeSec: Float) {
        val (tx, tz) = ManorMap.tileCenter(10, 26)
        // Wooden railway sleepers & twin steel rails
        for (tieX in -12..12) {
            drawScaledMesh(unitBoxMesh, tx + tieX * 1.1f, 0.03f, tz, 0.24f, 0.06f, 1.9f, 0f, TextureKind.DARK_WOOD, 0.9f, 0.9f, 0.9f)
        }
        drawScaledMesh(unitBoxMesh, tx, 0.09f, tz - 0.72f, 28f, 0.09f, 0.12f, 0f, TextureKind.RUSTED_IRON, 1.1f, 1.1f, 1.15f)
        drawScaledMesh(unitBoxMesh, tx, 0.09f, tz + 0.72f, 28f, 0.09f, 0.12f, 0f, TextureKind.RUSTED_IRON, 1.1f, 1.1f, 1.15f)

        val trainMoveOffset = if (puzzle.trainActivated) (timeSec % 3f) * 0.05f else 0f
        val carX = tx + trainMoveOffset
        // Wheel bogies
        for (wx in listOf(-4.2f, -2.8f, 2.8f, 4.2f)) {
            drawScaledMesh(octCylinderMesh, carX + wx, 0.30f, tz - 0.72f, 0.46f, 0.12f, 0.46f, 0f, TextureKind.RUSTED_IRON, 1f, 1f, 1f)
            drawScaledMesh(octCylinderMesh, carX + wx, 0.30f, tz + 0.72f, 0.46f, 0.12f, 0.46f, 0f, TextureKind.RUSTED_IRON, 1f, 1f, 1f)
        }
        // Main steel coach + crimson gothic livery band + curved roof
        drawScaledMesh(unitBoxMesh, carX, 1.38f, tz, 11.6f, 1.85f, 2.15f, 0f, TextureKind.RUSTED_IRON, 0.85f, 0.88f, 0.95f)
        drawScaledMesh(unitBoxMesh, carX, 1.18f, tz - 1.09f, 11.4f, 0.42f, 0.05f, 0f, TextureKind.CARPET_CRIMSON, 1.15f, 1.1f, 1.1f)
        drawScaledMesh(unitBoxMesh, carX, 2.40f, tz, 11.5f, 0.32f, 1.85f, 0f, TextureKind.PANEL_METAL, 0.78f, 0.80f, 0.86f)
        // Brass handrails & windows
        drawScaledMesh(octCylinderMesh, carX - 4.8f, 1.35f, tz - 1.12f, 0.04f, 0.85f, 0.04f, 0f, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        drawScaledMesh(octCylinderMesh, carX + 4.8f, 1.35f, tz - 1.12f, 0.04f, 0.85f, 0.04f, 0f, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        for (wIdx in -4..4 step 2) {
            drawScaledMesh(unitBoxMesh, carX + wIdx * 1.15f, 1.72f, tz - 1.09f, 0.76f, 0.56f, 0.05f, 0f, if (puzzle.powerRestored) TextureKind.TORCH_FLAME else TextureKind.VAMPIRE_COAT, 1f, 1f, 1f)
        }
        if (puzzle.powerRestored) {
            GLES20.glUniform1f(uUnlit, 1f)
            drawScaledMesh(sphereMesh, carX - 5.82f, 1.18f, tz - 0.58f, 0.16f, 0.16f, 0.10f, 0f, TextureKind.TORCH_FLAME, 1.35f, 1.3f, 1f)
            drawScaledMesh(sphereMesh, carX - 5.82f, 1.18f, tz + 0.58f, 0.16f, 0.16f, 0.10f, 0f, TextureKind.TORCH_FLAME, 1.35f, 1.3f, 1f)
            GLES20.glUniform1f(uUnlit, 0f)
        }

        // Detailed Train Control Console at (7, 25)
        val (cx, cz) = ManorMap.TRAIN_CONSOLE_POS
        drawScaledMesh(unitBoxMesh, cx, 0.65f, cz, 0.78f, 1.30f, 0.56f, 0f, TextureKind.PANEL_METAL, 1f, 1f, 1f)
        drawScaledMesh(octCylinderMesh, cx + 0.18f, 1.34f, cz, 0.04f, 0.24f, 0.04f, 0f, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        GLES20.glUniform1f(uUnlit, 1f)
        val lampTex = if (puzzle.powerRestored) TextureKind.ITEM_CYAN else TextureKind.ITEM_RED
        drawScaledMesh(sphereMesh, cx - 0.12f, 1.38f, cz, 0.10f, 0.10f, 0.10f, 0f, lampTex, 1.4f, 1.4f, 1.4f)
        GLES20.glUniform1f(uUnlit, 0f)
    }

    private fun drawHeldFlashlightViewmodel(
        eyeX: Float, eyeY: Float, eyeZ: Float,
        yaw: Float, pitch: Float, bobPhase: Float, flashOn: Boolean
    ) {
        val bobY = sin(bobPhase * 2f) * 0.014f
        val bobX = cos(bobPhase) * 0.010f
        val yawDeg = Math.toDegrees(-yaw.toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(pitch.toDouble()).toFloat()

        fun drawLeftPart(ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, rotXDeg: Float, mesh: GpuMesh, tex: TextureKind, r: Float = 1f, g: Float = 1f, b: Float = 1f) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, -0.25f + bobX + ox, -0.22f + bobY + oy, -0.44f + oz)
            Matrix.rotateM(modelMatrix, 0, rotXDeg, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            drawMesh(mesh, tex, modelMatrix, r, g, b)
        }

        // Courier forearm sleeve + wrist + human hand gripping flashlight (ZERO face texture!)
        drawLeftPart(-0.02f, -0.07f, 0.16f, 0.075f, 0.24f, 0.075f, 78f, octCylinderMesh, TextureKind.PLAYER_SLEEVE, 1f, 1f, 1f)
        drawLeftPart(-0.01f, -0.03f, 0.05f, 0.052f, 0.06f, 0.050f, 0f, sphereMesh, TextureKind.PLAYER_SKIN, 1f, 1f, 1f)
        // Heavy metal flashlight cylinder + knurled grip + brass bezel + power switch
        drawLeftPart(0f, 0f, -0.02f, 0.056f, 0.26f, 0.056f, 88f, octCylinderMesh, TextureKind.PANEL_METAL, 0.9f, 0.92f, 0.95f)
        drawLeftPart(0f, 0.03f, -0.02f, 0.022f, 0.022f, 0.035f, 0f, unitBoxMesh, TextureKind.ITEM_RED, 1.2f, 1f, 1f)
        drawLeftPart(0f, 0f, -0.14f, 0.088f, 0.075f, 0.088f, 88f, octCylinderMesh, TextureKind.GOLD_BRASS, 1.15f, 1.15f, 1.1f)
        if (flashOn) {
            GLES20.glUniform1f(uUnlit, 1f)
            drawLeftPart(0f, 0f, -0.18f, 0.055f, 0.055f, 0.02f, 0f, sphereMesh, TextureKind.TORCH_FLAME, 1.35f, 1.28f, 0.98f)
            GLES20.glUniform1f(uUnlit, 0f)
        }
    }

    private fun drawHeldItemInRightHand(
        eyeX: Float, eyeY: Float, eyeZ: Float,
        yaw: Float, pitch: Float, bobPhase: Float, swingTimer: Float, itemId: ItemId
    ) {
        val bobY = sin(bobPhase * 2f + 1.1f) * 0.014f
        val bobX = cos(bobPhase + 0.5f) * 0.010f
        val swingArc = sin((swingTimer / 0.30f).coerceIn(0f, 1f) * PI.toFloat())
        val yawDeg = Math.toDegrees(-yaw.toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(pitch.toDouble()).toFloat() - swingArc * 35f

        fun drawHandPart(ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, rotX: Float, mesh: GpuMesh, tex: TextureKind, r: Float = 1f, g: Float = 1f, b: Float = 1f) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, 0.25f + bobX + ox, -0.22f + bobY + oy, -0.45f - swingArc * 0.12f + oz)
            Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            drawMesh(mesh, tex, modelMatrix, r, g, b)
        }

        // Clean realistic courier sleeve, wrist, palm, thumb, and 3 curled fingers (ZERO monster face!)
        drawHandPart(0.03f, -0.07f, 0.15f, 0.075f, 0.24f, 0.075f, 75f, octCylinderMesh, TextureKind.PLAYER_SLEEVE, 1f, 1f, 1f)
        drawHandPart(0.01f, -0.03f, 0.04f, 0.048f, 0.042f, 0.056f, 0f, sphereMesh, TextureKind.PLAYER_SKIN, 1f, 1f, 1f)
        // Thumb & curled fingers gripping the held tool
        drawHandPart(-0.025f, 0.005f, 0.01f, 0.020f, 0.045f, 0.020f, 55f, octCylinderMesh, TextureKind.PLAYER_SKIN, 1f, 1f, 1f)
        drawHandPart(0.025f, 0.005f, -0.01f, 0.018f, 0.042f, 0.018f, 45f, octCylinderMesh, TextureKind.PLAYER_SKIN, 0.96f, 0.96f, 0.96f)
        drawHandPart(0.025f, -0.012f, 0.015f, 0.018f, 0.042f, 0.018f, 45f, octCylinderMesh, TextureKind.PLAYER_SKIN, 0.94f, 0.94f, 0.94f)

        when (itemId) {
            ItemId.CELL_KEY, ItemId.STORAGE_KEY, ItemId.GATE_KEY, ItemId.TUNNEL_KEY, ItemId.TRAIN_KEY -> {
                val tex = if (itemId == ItemId.TUNNEL_KEY || itemId == ItemId.TRAIN_KEY) TextureKind.ITEM_CYAN else TextureKind.GOLD_BRASS
                GLES20.glUniform1f(uSpecPower, 0.70f)
                drawHandPart(0f, 0.025f, -0.03f, 0.055f, 0.022f, 0.055f, 20f, octCylinderMesh, tex, 1.15f, 1.15f, 1f)
                drawHandPart(0f, 0.035f, -0.12f, 0.018f, 0.14f, 0.018f, 75f, octCylinderMesh, tex, 1.15f, 1.15f, 1f)
                drawHandPart(0.015f, 0.030f, -0.17f, 0.028f, 0.032f, 0.016f, 0f, unitBoxMesh, tex, 1.15f, 1.15f, 1f)
                drawHandPart(0.015f, 0.020f, -0.14f, 0.024f, 0.024f, 0.016f, 0f, unitBoxMesh, tex, 1.15f, 1.15f, 1f)
            }
            ItemId.SCREWDRIVER -> {
                drawHandPart(0f, 0.01f, -0.02f, 0.042f, 0.12f, 0.042f, 72f, octCylinderMesh, TextureKind.ITEM_RED, 1.15f, 1f, 1f)
                drawHandPart(0f, 0.02f, -0.08f, 0.028f, 0.03f, 0.028f, 72f, octCylinderMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
                drawHandPart(0f, 0.035f, -0.16f, 0.014f, 0.16f, 0.014f, 72f, octCylinderMesh, TextureKind.PANEL_METAL, 1.3f, 1.3f, 1.3f)
            }
            ItemId.WIRE_CUTTERS -> {
                drawHandPart(-0.015f, 0.01f, -0.05f, 0.024f, 0.16f, 0.024f, 72f, octCylinderMesh, TextureKind.ITEM_RED, 1.15f, 1f, 1f)
                drawHandPart(0.015f, 0.01f, -0.05f, 0.024f, 0.16f, 0.024f, 72f, octCylinderMesh, TextureKind.ITEM_RED, 1.15f, 1f, 1f)
                drawHandPart(0f, 0.04f, -0.14f, 0.048f, 0.08f, 0.020f, 72f, unitBoxMesh, TextureKind.PANEL_METAL, 1.3f, 1.3f, 1.3f)
            }
            ItemId.METAL_LEVER -> {
                drawHandPart(0f, 0.02f, -0.08f, 0.032f, 0.28f, 0.032f, 70f, octCylinderMesh, TextureKind.RUSTED_IRON, 1.2f, 1.2f, 1.2f)
                drawHandPart(0f, 0.05f, -0.20f, 0.048f, 0.08f, 0.048f, 70f, octCylinderMesh, TextureKind.ITEM_RED, 1.15f, 1f, 1f)
            }
            ItemId.ELECTRICAL_FUSE -> {
                drawHandPart(0f, 0.02f, -0.04f, 0.045f, 0.025f, 0.045f, 75f, octCylinderMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
                GLES20.glUniform1f(uUnlit, 1f)
                drawHandPart(0f, 0.03f, -0.07f, 0.042f, 0.09f, 0.042f, 75f, octCylinderMesh, TextureKind.ITEM_CYAN, 1.2f, 1.4f, 1.4f)
                GLES20.glUniform1f(uUnlit, 0f)
                drawHandPart(0f, 0.04f, -0.11f, 0.045f, 0.025f, 0.045f, 75f, octCylinderMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
            }
            else -> {
                drawHandPart(0f, 0.02f, -0.06f, 0.05f, 0.12f, 0.05f, 72f, octCylinderMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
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

        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(introFloorMesh, TextureKind.GARDEN_GRASS, modelMatrix, 1f, 1f, 1f)
        drawMesh(introManorMesh, TextureKind.STONE_WALL, modelMatrix, 1f, 1f, 1f)

        GLES20.glUniform1f(uUnlit, 1f)
        drawScaledMesh(sphereMesh, 1.45f, 2.35f, 2.0f, 0.16f, 0.22f, 0.16f, 0f, TextureKind.TORCH_FLAME, 1.25f, 1.15f, 0.9f)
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

        // Delivery Parcel held in courier's arms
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
        drawScaledMesh(unitBoxMesh, px, 1.45f, pz, 0.72f, 0.88f, 0.18f, 0f, TextureKind.PANEL_METAL, 1f, 1f, 1f)
        if (!puzzle.panelCoverRemoved) {
            drawScaledMesh(unitBoxMesh, px, 1.45f, pz + 0.10f, 0.58f, 0.72f, 0.05f, 0f, TextureKind.RUSTED_IRON, 1f, 1f, 1f)
            drawScaledMesh(sphereMesh, px + 0.22f, 1.45f, pz + 0.13f, 0.03f, 0.03f, 0.03f, 0f, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        } else if (!puzzle.powerRestored) {
            val blink = if ((timeSec * 3f).toInt() % 2 == 0) 1.5f else 0.7f
            GLES20.glUniform1f(uUnlit, 1f)
            drawScaledMesh(sphereMesh, px, 1.45f, pz + 0.10f, 0.10f, 0.14f, 0.08f, 0f, TextureKind.ITEM_RED, blink, 0.3f, 0.3f)
            GLES20.glUniform1f(uUnlit, 0f)
        } else {
            GLES20.glUniform1f(uUnlit, 1f)
            drawScaledMesh(octCylinderMesh, px, 1.45f, pz + 0.10f, 0.14f, 0.24f, 0.08f, 0f, TextureKind.ITEM_CYAN, 0.8f, 1.6f, 1.3f)
            GLES20.glUniform1f(uUnlit, 0f)
        }

        if (!puzzle.wiresCut) {
            val (wx, wz) = ManorMap.GATE_WIRES_POS
            val spark = if ((timeSec * 10f).toInt() % 3 == 0) 1.6f else 1.0f
            drawScaledMesh(octCylinderMesh, wx, 1.10f, wz, 0.05f, 2.2f, 0.05f, 1.4f, TextureKind.HAZARD_WIRE, spark, spark, 1f)
            drawScaledMesh(octCylinderMesh, wx, 1.62f, wz, 0.05f, 2.2f, 0.05f, -1.4f, TextureKind.HAZARD_WIRE, spark, spark, 1f)
        }

        val (mx, mz) = ManorMap.GATE_MECHANISM_POS
        drawScaledMesh(unitBoxMesh, mx, 1.15f, mz, 0.42f, 0.56f, 0.30f, 0f, TextureKind.RUSTED_IRON, 1f, 1f, 1f)
        drawScaledMesh(octCylinderMesh, mx, 1.25f, mz + 0.16f, 0.26f, 0.06f, 0.26f, 0f, TextureKind.GOLD_BRASS, 1.1f, 1.1f, 1f)
        if (puzzle.leverInstalled) {
            val tilt = if (puzzle.backGateUnlocked) -0.45f else 0.45f
            drawScaledMesh(octCylinderMesh, mx, 1.42f, mz + 0.18f, 0.05f, 0.54f, 0.05f, tilt, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1.2f)
        }
    }

    private fun drawWorldItem(item: WorldItem, timeSec: Float) {
        val bob = sin(timeSec * 2.8f + item.worldX) * 0.045f
        val spin = timeSec * 1.6f
        val y = item.worldY + bob

        GLES20.glUniform1f(uSpecPower, 0.65f)
        when (item.itemId) {
            ItemId.CELL_KEY, ItemId.STORAGE_KEY, ItemId.GATE_KEY, ItemId.TUNNEL_KEY, ItemId.TRAIN_KEY -> {
                val tex = if (item.itemId == ItemId.TUNNEL_KEY || item.itemId == ItemId.TRAIN_KEY) TextureKind.ITEM_CYAN else TextureKind.GOLD_BRASS
                drawScaledMesh(octCylinderMesh, item.worldX, y, item.worldZ, 0.16f, 0.04f, 0.16f, spin, tex, 1.2f, 1.2f, 1.0f)
                drawScaledMesh(unitBoxMesh, item.worldX + cos(spin) * 0.14f, y, item.worldZ - sin(spin) * 0.14f, 0.24f, 0.04f, 0.05f, spin, tex, 1.2f, 1.2f, 1.0f)
                drawScaledMesh(unitBoxMesh, item.worldX + cos(spin) * 0.22f, y - 0.03f, item.worldZ - sin(spin) * 0.22f, 0.06f, 0.06f, 0.04f, spin, tex, 1.2f, 1.2f, 1.0f)
            }
            ItemId.FLASHLIGHT -> {
                drawScaledMesh(octCylinderMesh, item.worldX, y, item.worldZ, 0.07f, 0.30f, 0.07f, spin, TextureKind.PANEL_METAL, 1.1f, 1.1f, 1.2f)
                drawScaledMesh(coneMesh, item.worldX, y + 0.16f, item.worldZ, 0.11f, 0.10f, 0.11f, spin, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1.2f)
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
                drawScaledMesh(octCylinderMesh, item.worldX, y, item.worldZ, 0.045f, 0.44f, 0.045f, spin, TextureKind.RUSTED_IRON, 1.3f, 1.3f, 1.3f)
                drawScaledMesh(octCylinderMesh, item.worldX, y + 0.20f, item.worldZ, 0.075f, 0.12f, 0.075f, spin, TextureKind.ITEM_RED, 1.2f, 1f, 1f)
            }
            ItemId.BATTERY, ItemId.SPARE_BATTERY -> {
                drawScaledMesh(octCylinderMesh, item.worldX, y, item.worldZ, 0.09f, 0.22f, 0.09f, spin, TextureKind.ITEM_CYAN, 1.2f, 1.3f, 1.3f)
                drawScaledMesh(octCylinderMesh, item.worldX, y + 0.12f, item.worldZ, 0.04f, 0.04f, 0.04f, spin, TextureKind.GOLD_BRASS, 1.3f, 1.3f, 1.3f)
            }
        }
    }

    private fun drawEnemy(enemy: EnemyEntity, timeSec: Float) {
        val walkSwing = sin(enemy.animPhase) * 0.44f
        val staggerTilt = if (enemy.aiState == EnemyAiState.STUNNED) sin(timeSec * 22f) * 16f else 0f
        val chaseLean = if (enemy.aiState == EnemyAiState.CHASE) 0.14f else 0f
        val yawDeg = Math.toDegrees(-enemy.yaw.toDouble()).toFloat() + staggerTilt

        when (enemy.type) {
            EnemyType.NOSFERATU -> {
                // Detailed Gothic Nosferatu: layered flared coat, crimson vest, gold sash, high Dracula collar, spherical skull + cheekbones + pointed ears + glowing crimson eyes + fangs + articulated joints + 4 long claws!
                drawEnemyPart(octCylinderMesh, enemy.x, 0.88f, enemy.z, yawDeg, 0f, 0f, 0f, 0.62f, 1.32f, 0.48f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, chaseLean)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.28f, enemy.z, yawDeg, 0f, 0f, 0.21f, 0.26f, 0.84f, 0.05f, TextureKind.CARPET_CRIMSON, 1.15f, 0.9f, 0.9f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.22f, enemy.z, yawDeg, 0f, 0f, 0f, 0.52f, 0.08f, 0.36f, TextureKind.GOLD_BRASS, 0.85f, 0.78f, 0.45f)
                // Broad chest + sculpted shoulders
                drawEnemyPart(unitBoxMesh, enemy.x, 1.62f, enemy.z, yawDeg, 0f, 0f, 0f, 0.64f, 0.48f, 0.34f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f)
                drawEnemyPart(sphereMesh, enemy.x, 1.78f, enemy.z, yawDeg, -0.34f, 0f, 0f, 0.14f, 0.14f, 0.14f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f)
                drawEnemyPart(sphereMesh, enemy.x, 1.78f, enemy.z, yawDeg, 0.34f, 0f, 0f, 0.14f, 0.14f, 0.14f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f)
                // High pointed collar + neck
                drawEnemyPart(coneMesh, enemy.x, 2.00f, enemy.z, yawDeg, 0f, 0f, -0.15f, 0.58f, 0.44f, 0.24f, TextureKind.CARPET_CRIMSON, 0.9f, 0.85f, 0.9f)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.88f, enemy.z, yawDeg, 0f, 0f, 0.01f, 0.14f, 0.18f, 0.14f, TextureKind.VAMPIRE_SKIN, 1f, 1f, 1f)
                // Spherical sculpted head + sunken brow + pointed bat ears + fangs + glowing red eyes
                drawEnemyPart(sphereMesh, enemy.x, 2.06f, enemy.z, yawDeg, 0f, 0f, 0.03f, 0.26f, 0.34f, 0.28f, TextureKind.VAMPIRE_SKIN, 1.05f, 1.05f, 1.08f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.93f, enemy.z, yawDeg, 0f, 0f, 0.11f, 0.14f, 0.12f, 0.14f, TextureKind.VAMPIRE_SKIN, 1f, 1f, 1f)
                drawEnemyPart(coneMesh, enemy.x, 2.09f, enemy.z, yawDeg, -0.16f, 0f, 0f, 0.06f, 0.18f, 0.06f, TextureKind.VAMPIRE_SKIN, 1f, 1f, 1f)
                drawEnemyPart(coneMesh, enemy.x, 2.09f, enemy.z, yawDeg, 0.16f, 0f, 0f, 0.06f, 0.18f, 0.06f, TextureKind.VAMPIRE_SKIN, 1f, 1f, 1f)
                // Fangs
                drawEnemyPart(coneMesh, enemy.x, 1.94f, enemy.z, yawDeg, -0.03f, 0f, 0.18f, 0.02f, 0.06f, 0.02f, TextureKind.BONE, 1.2f, 1.2f, 1.2f, 3.14f)
                drawEnemyPart(coneMesh, enemy.x, 1.94f, enemy.z, yawDeg, 0.03f, 0f, 0.18f, 0.02f, 0.06f, 0.02f, TextureKind.BONE, 1.2f, 1.2f, 1.2f, 3.14f)
                // Glowing crimson eyes
                GLES20.glUniform1f(uUnlit, 1f)
                drawEnemyPart(sphereMesh, enemy.x, 2.08f, enemy.z, yawDeg, -0.065f, 0f, 0.155f, 0.038f, 0.028f, 0.028f, TextureKind.ITEM_RED, 1.7f, 0.25f, 0.25f)
                drawEnemyPart(sphereMesh, enemy.x, 2.08f, enemy.z, yawDeg, 0.065f, 0f, 0.155f, 0.038f, 0.028f, 0.028f, TextureKind.ITEM_RED, 1.7f, 0.25f, 0.25f)
                GLES20.glUniform1f(uUnlit, 0f)
                // Articulated upper/lower arms + pale clawed hands
                val reachFwd = if (enemy.aiState == EnemyAiState.CHASE) 0.72f else 0.18f
                drawEnemyPart(octCylinderMesh, enemy.x, 1.54f, enemy.z, yawDeg, -0.36f, 0f, 0.05f, 0.12f, 0.44f, 0.12f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, walkSwing + reachFwd)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.54f, enemy.z, yawDeg, 0.36f, 0f, 0.05f, 0.12f, 0.44f, 0.12f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, -walkSwing + reachFwd)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.14f, enemy.z, yawDeg, -0.36f, 0f, 0.14f, 0.10f, 0.42f, 0.10f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, walkSwing + reachFwd * 1.15f)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.14f, enemy.z, yawDeg, 0.36f, 0f, 0.14f, 0.10f, 0.42f, 0.10f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, -walkSwing + reachFwd * 1.15f)
                for (c in -1..1) {
                    drawEnemyPart(coneMesh, enemy.x, 0.90f, enemy.z, yawDeg, -0.36f + c * 0.038f, 0f, 0.23f, 0.025f, 0.24f, 0.025f, TextureKind.VAMPIRE_SKIN, 1.2f, 1.2f, 1.2f, walkSwing + reachFwd)
                    drawEnemyPart(coneMesh, enemy.x, 0.90f, enemy.z, yawDeg, 0.36f + c * 0.038f, 0f, 0.23f, 0.025f, 0.24f, 0.025f, TextureKind.VAMPIRE_SKIN, 1.2f, 1.2f, 1.2f, -walkSwing + reachFwd)
                }
                // Articulated legs + boots
                drawEnemyPart(octCylinderMesh, enemy.x, 0.35f, enemy.z, yawDeg, -0.14f, 0f, 0f, 0.14f, 0.68f, 0.14f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, -walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.35f, enemy.z, yawDeg, 0.14f, 0f, 0f, 0.14f, 0.68f, 0.14f, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f, walkSwing)
            }
            EnemyType.OLD_SERVANT -> {
                // Detailed Old Servant: hunched shoulders, stained butler apron, spherical wrinkled head, white hair wisps, amber eyes, brass-headed cane, wrought-iron hanging lantern
                drawEnemyPart(octCylinderMesh, enemy.x, 0.80f, enemy.z, yawDeg, 0f, 0f, 0.08f, 0.48f, 0.78f, 0.42f, TextureKind.SERVANT_GARB, 1f, 1f, 1f)
                drawEnemyPart(unitBoxMesh, enemy.x, 0.84f, enemy.z, yawDeg, 0f, 0f, 0.26f, 0.32f, 0.62f, 0.06f, TextureKind.BONE, 0.74f, 0.70f, 0.62f)
                drawEnemyPart(sphereMesh, enemy.x, 1.15f, enemy.z, yawDeg, 0f, 0f, -0.06f, 0.36f, 0.28f, 0.32f, TextureKind.SERVANT_GARB, 0.9f, 0.9f, 0.9f)
                drawEnemyPart(sphereMesh, enemy.x, 1.34f, enemy.z, yawDeg, 0f, 0f, 0.21f, 0.24f, 0.26f, 0.24f, TextureKind.SERVANT_SKIN, 1f, 1f, 1f)
                drawEnemyPart(sphereMesh, enemy.x, 1.38f, enemy.z, yawDeg, -0.13f, 0f, 0.17f, 0.08f, 0.10f, 0.10f, TextureKind.BONE, 0.8f, 0.8f, 0.8f)
                drawEnemyPart(sphereMesh, enemy.x, 1.38f, enemy.z, yawDeg, 0.13f, 0f, 0.17f, 0.08f, 0.10f, 0.10f, TextureKind.BONE, 0.8f, 0.8f, 0.8f)
                GLES20.glUniform1f(uUnlit, 1f)
                drawEnemyPart(sphereMesh, enemy.x, 1.36f, enemy.z, yawDeg, -0.055f, 0f, 0.33f, 0.03f, 0.025f, 0.02f, TextureKind.TORCH_FLAME, 1.2f, 1.0f, 0.4f)
                drawEnemyPart(sphereMesh, enemy.x, 1.36f, enemy.z, yawDeg, 0.055f, 0f, 0.33f, 0.03f, 0.025f, 0.02f, TextureKind.TORCH_FLAME, 1.2f, 1.0f, 0.4f)
                GLES20.glUniform1f(uUnlit, 0f)
                // Arms + cane + iron lantern
                drawEnemyPart(octCylinderMesh, enemy.x, 0.78f, enemy.z, yawDeg, -0.29f, 0f, 0.10f, 0.12f, 0.56f, 0.12f, TextureKind.SERVANT_GARB, 1f, 1f, 1f, walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.78f, enemy.z, yawDeg, 0.29f, 0f, 0.14f, 0.12f, 0.56f, 0.12f, TextureKind.SERVANT_GARB, 1f, 1f, 1f, -walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.46f, enemy.z, yawDeg, 0.31f, 0f, 0.28f, 0.045f, 0.92f, 0.045f, TextureKind.DARK_WOOD, 1f, 1f, 1f)
                drawEnemyPart(sphereMesh, enemy.x, 0.93f, enemy.z, yawDeg, 0.31f, 0f, 0.28f, 0.05f, 0.04f, 0.05f, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
                drawEnemyPart(unitBoxMesh, enemy.x, 0.70f, enemy.z, yawDeg, -0.32f, 0f, 0.28f, 0.14f, 0.04f, 0.14f, TextureKind.RUSTED_IRON, 1f, 1f, 1f)
                GLES20.glUniform1f(uUnlit, 1f)
                drawEnemyPart(sphereMesh, enemy.x, 0.60f, enemy.z, yawDeg, -0.32f, 0f, 0.28f, 0.08f, 0.11f, 0.08f, TextureKind.TORCH_FLAME, 1.15f, 0.95f, 0.55f)
                GLES20.glUniform1f(uUnlit, 0f)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.28f, enemy.z, yawDeg, -0.12f, 0f, 0f, 0.14f, 0.56f, 0.14f, TextureKind.SERVANT_GARB, 1f, 1f, 1f, -walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.28f, enemy.z, yawDeg, 0.12f, 0f, 0f, 0.14f, 0.56f, 0.14f, TextureKind.SERVANT_GARB, 1f, 1f, 1f, walkSwing)
            }
            EnemyType.SKELETON -> {
                // Detailed Anatomical Skeleton: spherical skull + jaw + hollow eye sockets + faint ember pinpoints + spine + 4 rib tiers + pelvis + ball joints + rusted halberd!
                drawEnemyPart(octCylinderMesh, enemy.x, 1.08f, enemy.z, yawDeg, 0f, 0f, -0.05f, 0.075f, 0.68f, 0.075f, TextureKind.BONE, 1f, 1f, 1f)
                for (rIdx in 0..3) {
                    val ry = 1.32f - rIdx * 0.10f
                    val rw = 0.38f - rIdx * 0.03f
                    drawEnemyPart(unitBoxMesh, enemy.x, ry, enemy.z, yawDeg, 0f, 0f, 0.02f, rw, 0.055f, 0.21f, TextureKind.BONE, 1f - rIdx * 0.03f, 1f - rIdx * 0.03f, 1f - rIdx * 0.03f)
                }
                drawEnemyPart(unitBoxMesh, enemy.x, 0.78f, enemy.z, yawDeg, 0f, 0f, 0f, 0.32f, 0.12f, 0.18f, TextureKind.BONE, 0.95f, 0.95f, 0.95f)
                drawEnemyPart(sphereMesh, enemy.x, 1.60f, enemy.z, yawDeg, 0f, 0f, 0.02f, 0.23f, 0.24f, 0.24f, TextureKind.BONE, 1.05f, 1.05f, 1f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.44f, enemy.z, yawDeg, 0f, 0f, 0.08f, 0.14f, 0.09f, 0.15f, TextureKind.BONE, 0.9f, 0.9f, 0.9f)
                drawEnemyPart(sphereMesh, enemy.x, 1.60f, enemy.z, yawDeg, -0.055f, 0f, 0.13f, 0.05f, 0.05f, 0.03f, TextureKind.VAMPIRE_COAT, 0.2f, 0.15f, 0.15f)
                drawEnemyPart(sphereMesh, enemy.x, 1.60f, enemy.z, yawDeg, 0.055f, 0f, 0.13f, 0.05f, 0.05f, 0.03f, TextureKind.VAMPIRE_COAT, 0.2f, 0.15f, 0.15f)
                // Joints + arms + rusted halberd
                drawEnemyPart(sphereMesh, enemy.x, 1.34f, enemy.z, yawDeg, -0.25f, 0f, 0.02f, 0.065f, 0.065f, 0.065f, TextureKind.BONE, 1f, 1f, 1f)
                drawEnemyPart(sphereMesh, enemy.x, 1.34f, enemy.z, yawDeg, 0.25f, 0f, 0.02f, 0.065f, 0.065f, 0.065f, TextureKind.BONE, 1f, 1f, 1f)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.06f, enemy.z, yawDeg, -0.25f, 0f, 0.05f, 0.07f, 0.58f, 0.07f, TextureKind.BONE, 1f, 1f, 1f, walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.06f, enemy.z, yawDeg, 0.25f, 0f, 0.07f, 0.07f, 0.58f, 0.07f, TextureKind.BONE, 1f, 1f, 1f, -walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 1.02f, enemy.z, yawDeg, 0.28f, 0f, 0.18f, 0.04f, 1.85f, 0.04f, TextureKind.DARK_WOOD, 1f, 1f, 1f)
                drawEnemyPart(coneMesh, enemy.x, 1.98f, enemy.z, yawDeg, 0.28f, 0f, 0.18f, 0.14f, 0.30f, 0.04f, TextureKind.RUSTED_IRON, 1.1f, 1.05f, 1.05f)
                drawEnemyPart(unitBoxMesh, enemy.x, 1.88f, enemy.z, yawDeg, 0.33f, 0f, 0.18f, 0.16f, 0.18f, 0.03f, TextureKind.RUSTED_IRON, 1.1f, 1.05f, 1.05f)
                // Legs
                drawEnemyPart(octCylinderMesh, enemy.x, 0.38f, enemy.z, yawDeg, -0.11f, 0f, 0f, 0.08f, 0.72f, 0.08f, TextureKind.BONE, 1f, 1f, 1f, -walkSwing)
                drawEnemyPart(octCylinderMesh, enemy.x, 0.38f, enemy.z, yawDeg, 0.11f, 0f, 0f, 0.08f, 0.72f, 0.08f, TextureKind.BONE, 1f, 1f, 1f, walkSwing)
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

            drawScaledMesh(sphereMesh, bx, by, bz, 0.10f, 0.10f, 0.16f, angle, TextureKind.VAMPIRE_COAT, 1f, 1f, 1f)
            GLES20.glUniform1f(uUnlit, 1f)
            drawScaledMesh(sphereMesh, bx, by + 0.03f, bz, 0.04f, 0.025f, 0.04f, angle, TextureKind.ITEM_RED, 1.4f, 0.3f, 0.3f)
            GLES20.glUniform1f(uUnlit, 0f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, bx, by, bz)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(angle.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, flap, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.32f, 0.02f, 0.15f)
            Matrix.translateM(modelMatrix, 0, -0.65f, 0f, 0f)
            drawMesh(unitBoxMesh, TextureKind.VAMPIRE_COAT, modelMatrix, 1f, 1f, 1f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, bx, by, bz)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(angle.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, -flap, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.32f, 0.02f, 0.15f)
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
        cyl.addCylinder(0f, 0f, 0f, 0.5f, 0.5f, 1f, sides = 12)
        octCylinderMesh = cyl.build()

        val cone = MeshBuilder()
        cone.addCylinder(0f, 0f, 0f, 0.5f, 0.04f, 1f, sides = 12)
        coneMesh = cone.build()

        val sph = MeshBuilder()
        sph.addSphere(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, stacks = 8, slices = 12)
        sphereMesh = sph.build()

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
        manor.addCylinder(-1.35f, 1.7f, 2.1f, 0.24f, 0.22f, 3.4f, sides = 12)
        manor.addCylinder(1.35f, 1.7f, 2.1f, 0.24f, 0.22f, 3.4f, sides = 12)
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
                        builder(TextureKind.STONE_WALL).addBox(cx, h * 0.5f, cz, s, h, s, 1f, 1.4f)
                        // Baseboard & crown cornice molding
                        builder(TextureKind.DARK_WOOD).addBox(cx, 0.10f, cz, s + 0.04f, 0.20f, s + 0.04f, 1f, 0.1f)
                        builder(TextureKind.DARK_WOOD).addBox(cx, h - 0.10f, cz, s + 0.04f, 0.20f, s + 0.04f, 1f, 0.1f)
                    }
                    'P' -> {
                        val floorKind = if (tz <= 5) TextureKind.GARDEN_GRASS else TextureKind.BASEMENT_FLOOR
                        builder(floorKind).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        val ph = if (tz <= 5) 2.5f else h
                        builder(TextureKind.STONE_WALL).addBox(cx, 0.22f, cz, s * 0.62f, 0.44f, s * 0.62f, 0.6f, 0.3f)
                        builder(TextureKind.STONE_WALL).addCylinder(cx, ph * 0.5f, cz, s * 0.25f, s * 0.22f, ph, sides = 12, uScale = 2f, vScale = 1.5f)
                        builder(TextureKind.STONE_WALL).addBox(cx, ph - 0.18f, cz, s * 0.58f, 0.32f, s * 0.58f, 0.6f, 0.25f)
                        if (tz > 5) {
                            builder(TextureKind.CEILING_STONE).addQuad(x0, h, z0, 0f, 1f, x1, h, z0, 1f, 1f, x1, h, z1, 1f, 0f, x0, h, z1, 0f, 0f, 0f, -1f, 0f)
                        }
                    }
                    'F' -> {
                        builder(TextureKind.GARDEN_GRASS).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        builder(TextureKind.STONE_WALL).addBox(cx, 0.32f, cz, s, 0.64f, s, 1f, 0.4f)
                        builder(TextureKind.IRON_BARS).addBox(cx, 0.64f + (fh - 0.64f) * 0.5f, cz, s * 0.92f, fh - 0.64f, s * 0.2f, 1f, 1f)
                    }
                    'T' -> {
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
                            val frameTex = if (ch == 'G' || tz == 17 || tz == 22) TextureKind.RUSTED_IRON else TextureKind.DARK_WOOD
                            builder(frameTex).addBox(cx, 2.58f, cz, s * 0.98f, 0.14f, 0.28f, 1f, 0.2f)
                        }
                    }
                }
            }
        }

        // Crimson Velvet Runner Carpet through Main Corridor
        val (carpX, _) = ManorMap.tileCenter(10, 9)
        builder(TextureKind.CARPET_CRIMSON).addQuad(
            carpX - 0.90f, 0.015f, 13f * s, 0f, 4f,
            carpX + 0.90f, 0.015f, 13f * s, 1f, 4f,
            carpX + 0.90f, 0.015f, 7f * s, 1f, 0f,
            carpX - 0.90f, 0.015f, 7f * s, 0f, 0f,
            0f, 1f, 0f
        )

        // Framed Gothic Oil Portraits
        val (p1x, _) = ManorMap.tileCenter(9, 7)
        builder(TextureKind.GOTHIC_PORTRAIT).addBox(p1x, 1.85f, 7f * s + 0.05f, 1.05f, 1.35f, 0.08f, 1f, 1f)
        val (p2x, _) = ManorMap.tileCenter(16, 7)
        builder(TextureKind.GOTHIC_PORTRAIT).addBox(p2x, 1.85f, 7f * s + 0.05f, 1.05f, 1.35f, 0.08f, 1f, 1f)

        // Gnarled Dead Trees with branching limbs in Backyard Garden
        for ((tx, tz) in listOf(1 to 4, 20 to 2)) {
            val (wx, wz) = ManorMap.tileCenter(tx, tz)
            builder(TextureKind.DEAD_BARK).addCylinder(wx, 1.45f, wz, 0.28f, 0.11f, 2.9f, sides = 8)
            builder(TextureKind.DEAD_BARK).addCylinder(wx + 0.35f, 2.35f, wz + 0.12f, 0.09f, 0.03f, 1.15f, sides = 6)
            builder(TextureKind.DEAD_BARK).addCylinder(wx - 0.32f, 2.10f, wz - 0.15f, 0.08f, 0.025f, 0.95f, sides = 6)
        }

        // Wall Torch Sconces (iron bracket + brass flame cup)
        for (tl in ManorMap.TORCH_LIGHTS) {
            builder(TextureKind.RUSTED_IRON).addCylinder(tl.x, tl.y - 0.10f, tl.z, 0.045f, 0.06f, 0.36f, sides = 8)
            builder(TextureKind.GOLD_BRASS).addCylinder(tl.x, tl.y + 0.05f, tl.z, 0.05f, 0.11f, 0.10f, sides = 8)
        }

        // Detailed Multi-Part Architectural Furniture
        // 1. Cell Table (5, 20)
        addDetailedTable(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(5, 20).first, ManorMap.tileCenter(5, 20).second, 0.92f, 0.72f, 0.72f)
        // 2. Kitchen Table (2, 8) & Counter (5, 11)
        addDetailedTable(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(2, 8).first, ManorMap.tileCenter(2, 8).second, 1.32f, 0.84f, 0.82f)
        addDetailedTable(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(5, 11).first, ManorMap.tileCenter(5, 11).second, 1.24f, 0.84f, 0.82f)
        // 3. Kitchen Cast-Iron Stove + Chimney Pipe + Pot (1, 8)
        val (stX, stZ) = ManorMap.tileCenter(1, 8)
        builder(TextureKind.RUSTED_IRON).addBox(stX - 0.55f, 0.55f, stZ, 0.78f, 1.10f, 1.12f, 1f, 1f)
        builder(TextureKind.RUSTED_IRON).addCylinder(stX - 0.65f, 2.05f, stZ - 0.25f, 0.14f, 0.14f, 2.1f, sides = 10)
        builder(TextureKind.GOLD_BRASS).addCylinder(stX - 0.45f, 1.22f, stZ + 0.18f, 0.18f, 0.20f, 0.26f, sides = 10)
        // 4. Storage Crates with iron corner bands (18, 15) & (19, 19)
        for ((ctx, ctz) in listOf(18 to 15, 19 to 19)) {
            val (crx, crz) = ManorMap.tileCenter(ctx, ctz)
            builder(TextureKind.DARK_WOOD).addBox(crx, 0.40f, crz, 0.94f, 0.80f, 0.94f, 1f, 1f)
            builder(TextureKind.RUSTED_IRON).addBox(crx, 0.40f, crz, 0.98f, 0.12f, 0.98f, 1f, 0.2f)
            builder(TextureKind.RUSTED_IRON).addBox(crx, 0.76f, crz, 0.98f, 0.08f, 0.98f, 1f, 0.2f)
        }
        // 5. Storage Shelf (20, 18) & East Study Bookshelf (20, 11)
        val (shx, shz) = ManorMap.tileCenter(20, 18)
        builder(TextureKind.DARK_WOOD).addBox(shx + 0.45f, 1.10f, shz, 0.70f, 2.20f, 1.50f, 1f, 1.5f)
        val (bkx, bkz) = ManorMap.tileCenter(20, 11)
        builder(TextureKind.DARK_WOOD).addBox(bkx + 0.46f, 1.18f, bkz, 0.66f, 2.36f, 1.36f, 1f, 1.5f)
        builder(TextureKind.BOOKSHELF).addBox(bkx + 0.12f, 1.18f, bkz, 0.06f, 2.18f, 1.24f, 1.2f, 2f)
        // 6. East Study Desk (19, 8)
        addDetailedTable(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(19, 8).first, ManorMap.tileCenter(19, 8).second, 1.22f, 0.84f, 0.82f)
        // 7. Garden Key Pedestal (2, 2) & Tombstones (16, 4), (6, 4)
        val (pedX, pedZ) = ManorMap.tileCenter(2, 2)
        builder(TextureKind.STONE_WALL).addBox(pedX, 0.14f, pedZ, 0.92f, 0.28f, 0.92f, 0.8f, 0.3f)
        builder(TextureKind.STONE_WALL).addCylinder(pedX, 0.56f, pedZ, 0.28f, 0.24f, 0.62f, sides = 8)
        builder(TextureKind.STONE_WALL).addBox(pedX, 0.88f, pedZ, 0.72f, 0.12f, 0.72f, 0.6f, 0.2f)
        for ((ttx, ttz) in listOf(16 to 4, 6 to 4)) {
            val (tbx, tbz) = ManorMap.tileCenter(ttx, ttz)
            builder(TextureKind.STONE_WALL).addBox(tbx, 0.14f, tbz, 0.92f, 0.28f, 0.54f, 0.8f, 0.3f)
            builder(TextureKind.STONE_WALL).addBox(tbx, 0.72f, tbz, 0.68f, 0.96f, 0.28f, 0.7f, 1f)
            builder(TextureKind.STONE_WALL).addBox(tbx, 1.26f, tbz, 0.22f, 0.38f, 0.22f, 0.3f, 0.4f)
            builder(TextureKind.STONE_WALL).addBox(tbx, 1.28f, tbz, 0.48f, 0.14f, 0.22f, 0.4f, 0.2f)
        }
        // 8. Underground Station Bench (15, 24)
        addDetailedTable(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(15, 24).first, ManorMap.tileCenter(15, 24).second, 1.42f, 0.58f, 0.70f)

        staticBatches.clear()
        for ((kind, b) in builders) {
            staticBatches[kind] = b.build()
        }
    }

    private fun addDetailedTable(b: MeshBuilder, cx: Float, cz: Float, sx: Float, height: Float, sz: Float) {
        val topH = 0.10f
        b.addBox(cx, height - topH * 0.5f, cz, sx, topH, sz, 1f, 0.2f)
        val legH = height - topH
        val lx = sx * 0.41f
        val lz = sz * 0.41f
        b.addBox(cx - lx, legH * 0.5f, cz - lz, 0.10f, legH, 0.10f, 0.2f, 1f)
        b.addBox(cx + lx, legH * 0.5f, cz - lz, 0.10f, legH, 0.10f, 0.2f, 1f)
        b.addBox(cx - lx, legH * 0.5f, cz + lz, 0.10f, legH, 0.10f, 0.2f, 1f)
        b.addBox(cx + lx, legH * 0.5f, cz + lz, 0.10f, legH, 0.10f, 0.2f, 1f)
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
            uniform float uUnlit;
            uniform float uSpecPower;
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

                float dirShade = max(dot(norm, normalize(vec3(0.35, 0.85, 0.4))), 0.0) * 0.28 + 0.72;
                vec3 accumLight = vec3(uAmbient * dirShade);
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

                if (uFlashOn > 0.5) {
                    float cosAngle = dot(toFragDir, normalize(uCamDir));
                    float spot = smoothstep(0.70, 0.96, cosAngle);
                    float atten = clamp(1.0 - dist / 19.0, 0.0, 1.0);
                    accumLight += vec3(1.0, 0.96, 0.86) * (spot * atten * atten * 1.45 * uFlashPower);
                    vec3 halfF = normalize(viewDir + normalize(-uCamDir));
                    float specF = pow(max(dot(norm, halfF), 0.0), 22.0) * uSpecPower;
                    specAccum += vec3(0.95, 0.92, 0.85) * (specF * spot * atten * uFlashPower);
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
