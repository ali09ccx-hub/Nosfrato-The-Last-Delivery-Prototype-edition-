package com.example.game.render

import android.opengl.GLES20
import com.example.game.model.DoorId
import com.example.game.model.DoorState
import com.example.game.model.FloorTrapKind
import com.example.game.model.FurnitureKind
import com.example.game.model.HidingSpot
import com.example.game.model.InteractiveFurniture
import com.example.game.model.ItemId
import com.example.game.model.NoiseFloorTrap
import com.example.game.model.PuzzleProgress
import com.example.game.model.ThrownProjectile
import com.example.game.model.WorldItem
import com.example.game.world.ManorMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cohesive architectural, furniture, door, puzzle, skybox, stained-glass, and item 3D prop renderer
 * aligned with the reorganized 32x34 Grand Palace layout.
 * Every rotatable prop uses -Z as local forward and rotateY(toDegrees(-facingYaw))
 * so handles, lids, lockplates, and doors remain seamlessly attached.
 */
class WorldPropRenderer(
    private val drawCallback: (GpuMesh, TextureKind, FloatArray, Float, Float, Float) -> Unit,
    private val drawAlphaCallback: (GpuMesh, TextureKind, FloatArray, Float, Float, Float, Float) -> Unit,
    private val setUnlit: (Boolean) -> Unit,
    private val setSpecPower: (Float) -> Unit
) {
    private val stack = MatrixStack(16)

    val staticBatches = mutableMapOf<TextureKind, GpuMesh>()

    // Merged unlit/transparent architectural batches (collapses ~180 draw calls into 3 VBO draws!)
    private lateinit var stainedGlassBatch: GpuMesh
    private lateinit var moonlightShaftBatch: GpuMesh
    private lateinit var allFlamesBatch: GpuMesh

    // Skybox dome & drifting clouds meshes
    private lateinit var skyboxDomeMesh: GpuMesh
    private lateinit var skyCloudsMesh: GpuMesh
    private lateinit var moonlightShaftMesh: GpuMesh
    private lateinit var windowQuadMesh: GpuMesh
    private lateinit var windowFrameMesh: GpuMesh
    private lateinit var haloQuadMesh: GpuMesh

    // Tall rectangular palace door meshes (hinged at X=0, extending X=0..DOOR_LEAF_WIDTH, bottom at Y=0)
    private lateinit var woodDoorSlabMesh: GpuMesh
    private lateinit var woodDoorBraceMesh: GpuMesh
    private lateinit var woodDoorKnobsMesh: GpuMesh
    private lateinit var woodDoorFrameMesh: GpuMesh
    private lateinit var doorSidePierMesh: GpuMesh
    private lateinit var ironGateBarsMesh: GpuMesh
    private lateinit var ironGateFrameMesh: GpuMesh

    // Wardrobe meshes (local forward = -Z)
    private lateinit var wardrobeBodyMesh: GpuMesh
    private lateinit var wardrobeDoorMesh: GpuMesh
    private lateinit var wardrobeHandleMesh: GpuMesh

    // Interactive furniture meshes (local forward = -Z)
    private lateinit var cabinetBodyMesh: GpuMesh
    private lateinit var cabinetDoorMesh: GpuMesh
    private lateinit var cabinetKnobMesh: GpuMesh
    private lateinit var drawerHousingMesh: GpuMesh
    private lateinit var drawerBoxMesh: GpuMesh
    private lateinit var drawerKnobMesh: GpuMesh
    private lateinit var chestBodyMesh: GpuMesh
    private lateinit var chestIronBandsMesh: GpuMesh
    private lateinit var chestLockMesh: GpuMesh
    private lateinit var chestLidMesh: GpuMesh
    private lateinit var crateBodyMesh: GpuMesh
    private lateinit var crateNailedLidMesh: GpuMesh
    private lateinit var gramBaseMesh: GpuMesh
    private lateinit var gramPlatterMesh: GpuMesh
    private lateinit var gramBrassMesh: GpuMesh
    private lateinit var gramHornMesh: GpuMesh
    private lateinit var noteStandMesh: GpuMesh
    private lateinit var notePaperMesh: GpuMesh
    private lateinit var noteSealMesh: GpuMesh

    // Reusable primitives for puzzle props, traps, train, flames, moon, and items
    private lateinit var unitBoxMesh: GpuMesh
    private lateinit var cylMesh: GpuMesh
    private lateinit var coneMesh: GpuMesh
    private lateinit var sphereMesh: GpuMesh

    // Detailed collectible item meshes
    private lateinit var keyBowShaftMesh: GpuMesh
    private lateinit var crowbarMesh: GpuMesh
    private lateinit var screwHandleMesh: GpuMesh
    private lateinit var screwMetalMesh: GpuMesh
    private lateinit var cutterHandlesMesh: GpuMesh
    private lateinit var cutterJawsMesh: GpuMesh

    // Intro manor geometry
    lateinit var introManorMesh: GpuMesh
        private set
    lateinit var introFloorMesh: GpuMesh
        private set

    fun buildAllMeshes() {
        skyboxDomeMesh = MeshBuilder().apply {
            addInvertedSkyDome(radius = 86f, stacks = 12, slices = 20)
        }.build()
        skyCloudsMesh = MeshBuilder().apply {
            addInvertedSkyDome(radius = 74f, stacks = 10, slices = 18)
        }.build()
        windowQuadMesh = MeshBuilder().apply {
            addQuad(
                -0.5f, -0.5f, 0f, 0f, 1f,
                0.5f, -0.5f, 0f, 1f, 1f,
                0.5f, 0.5f, 0f, 1f, 0f,
                -0.5f, 0.5f, 0f, 0f, 0f,
                0f, 0f, 1f
            )
        }.build()
        windowFrameMesh = MeshBuilder().apply {
            addBox(-0.52f, 0f, 0f, 0.08f, 1.04f, 0.10f)
            addBox(0.52f, 0f, 0f, 0.08f, 1.04f, 0.10f)
            addBox(0f, 0.52f, 0f, 1.12f, 0.08f, 0.12f)
            addBox(0f, -0.52f, 0f, 1.16f, 0.10f, 0.16f)
        }.build()
        moonlightShaftMesh = MeshBuilder().apply {
            // Slanted translucent volumetric light beam falling forward (+Z) and downward (-Y) from window
            addQuad(
                -0.46f, 0.5f, 0.02f, 0f, 0f,
                0.46f, 0.5f, 0.02f, 1f, 0f,
                0.76f, -0.5f, 1.85f, 1f, 1f,
                -0.76f, -0.5f, 1.85f, 0f, 1f,
                0f, 0.6f, 0.8f
            )
        }.build()
        haloQuadMesh = MeshBuilder().apply {
            addQuad(
                -0.5f, -0.5f, 0f, 0f, 1f,
                0.5f, -0.5f, 0f, 1f, 1f,
                0.5f, 0.5f, 0f, 1f, 0f,
                -0.5f, 0.5f, 0f, 0f, 0f,
                0f, 0f, 1f
            )
        }.build()

        // Build reusable sub-meshes FIRST so buildStaticWorldMeshes() can bake all non-moving
        // furniture housings, door/wardrobe/window frames, floor traps, and rails into 1 GPU VBO per material!
        buildDoorMeshes()
        buildFurnitureMeshes()
        buildReusableAndItemMeshes()
        buildStaticWorldMeshes()
        buildIntroSceneMeshes()
    }

    private fun buildDoorMeshes() {
        val tileW = ManorMap.TILE_SIZE
        val leafW = ManorMap.DOOR_LEAF_WIDTH
        val h = ManorMap.DOOR_HEIGHT
        val pierW = ((tileW - leafW) * 0.5f).coerceAtLeast(0.18f)

        // Stone flanking side piers that fill the doorway width cleanly around the tall rectangular leaf
        doorSidePierMesh = MeshBuilder().apply {
            addBox(-tileW * 0.5f + pierW * 0.5f, h * 0.5f, 0f, pierW, h, 0.42f, 0.35f, 1.1f)
            addBox(tileW * 0.5f - pierW * 0.5f, h * 0.5f, 0f, pierW, h, 0.42f, 0.35f, 1.1f)
        }.build()

        woodDoorSlabMesh = MeshBuilder().apply {
            // Tall rectangular palace door hinged at X=0 extending to +leafW
            addBox(leafW * 0.5f, h * 0.5f, 0f, leafW - 0.03f, h - 0.04f, 0.11f, 1f, 1f)
            // Raised gothic vertical stile & ornate cross-rails
            addBox(leafW * 0.5f, h * 0.5f, 0f, leafW * 0.16f, h * 0.88f, 0.145f, 0.2f, 0.9f)
            addBox(leafW * 0.5f, h * 0.84f, 0f, leafW * 0.86f, 0.12f, 0.14f, 0.8f, 0.2f)
            addBox(leafW * 0.5f, h * 0.48f, 0f, leafW * 0.86f, 0.12f, 0.14f, 0.8f, 0.2f)
            addBox(leafW * 0.5f, h * 0.16f, 0f, leafW * 0.86f, 0.12f, 0.14f, 0.8f, 0.2f)
        }.build()
        woodDoorBraceMesh = MeshBuilder().apply {
            addBox(leafW * 0.26f, h * 0.74f, 0f, leafW * 0.46f, 0.07f, 0.155f)
            addBox(leafW * 0.26f, h * 0.24f, 0f, leafW * 0.46f, 0.07f, 0.155f)
            addBox(leafW * 0.5f, 1.12f, 0f, leafW * 0.86f, 0.055f, 0.15f)
        }.build()
        woodDoorKnobsMesh = MeshBuilder().apply {
            addSphere(leafW * 0.84f, 1.14f, -0.095f, 0.046f, 0.046f, 0.046f, 6, 8)
            addSphere(leafW * 0.84f, 1.14f, 0.095f, 0.046f, 0.046f, 0.046f, 6, 8)
            addBox(leafW * 0.84f, 1.09f, -0.068f, 0.055f, 0.17f, 0.018f)
            addBox(leafW * 0.84f, 1.09f, 0.068f, 0.055f, 0.17f, 0.018f)
        }.build()
        woodDoorFrameMesh = MeshBuilder().apply {
            addBox(-leafW * 0.5f - 0.05f, h * 0.5f, 0f, 0.12f, h, 0.34f)
            addBox(leafW * 0.5f + 0.05f, h * 0.5f, 0f, 0.12f, h, 0.34f)
            addBox(0f, h + 0.06f, 0f, leafW + 0.30f, 0.16f, 0.38f)
            addFrustumBox(0f, h + 0.20f, 0f, 0.46f, 0.36f, 0.30f, 0.30f, 0.16f)
        }.build()

        ironGateBarsMesh = MeshBuilder().apply {
            // Tall wrought-iron bars for cell door, tunnel gate, and escape gate
            for (i in 0..6) {
                val bx = leafW * 0.08f + i * (leafW * 0.84f / 6f)
                addCylinder(bx, h * 0.5f, 0f, 0.026f, 0.026f, h - 0.08f, sides = 8)
                addCylinder(bx, h - 0.04f, 0f, 0.030f, 0.004f, 0.10f, sides = 6)
            }
            addBox(leafW * 0.5f, 0.24f, 0f, leafW * 0.94f, 0.09f, 0.09f)
            addBox(leafW * 0.5f, h * 0.50f, 0f, leafW * 0.94f, 0.09f, 0.09f)
            addBox(leafW * 0.5f, h - 0.20f, 0f, leafW * 0.94f, 0.09f, 0.09f)
            addBox(leafW * 0.84f, 1.14f, 0f, 0.16f, 0.22f, 0.12f)
        }.build()
        ironGateFrameMesh = MeshBuilder().apply {
            addBox(-leafW * 0.5f - 0.05f, h * 0.5f, 0f, 0.14f, h, 0.32f)
            addBox(leafW * 0.5f + 0.05f, h * 0.5f, 0f, 0.14f, h, 0.32f)
            addBox(0f, h + 0.06f, 0f, leafW + 0.30f, 0.16f, 0.36f)
        }.build()
    }

    private fun buildFurnitureMeshes() {
        // Wardrobe: open front facing -Z, interior shelf & louvered gothic doors
        wardrobeBodyMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.08f, 0f, 1.08f, 1.08f, 1.00f, 1.00f, 0.16f)
            addBox(0f, 1.15f, 0.43f, 0.96f, 2.02f, 0.10f)
            addBox(-0.44f, 1.15f, 0f, 0.09f, 2.02f, 0.94f)
            addBox(0.44f, 1.15f, 0f, 0.09f, 2.02f, 0.94f)
            addBox(0f, 1.88f, 0.06f, 0.80f, 0.05f, 0.72f)
            addFrustumBox(0f, 2.24f, 0f, 1.00f, 1.00f, 1.16f, 1.16f, 0.18f)
            addFrustumBox(0f, 2.38f, -0.35f, 0.22f, 0.12f, 0.06f, 0.06f, 0.16f)
        }.build()
        wardrobeDoorMesh = MeshBuilder().apply {
            addBox(0.40f, 0f, 0f, 0.80f, 1.98f, 0.06f)
            addBox(0.40f, 0.90f, -0.025f, 0.72f, 0.10f, 0.04f)
            addBox(0.40f, -0.90f, -0.025f, 0.72f, 0.10f, 0.04f)
            addBox(0.06f, 0f, -0.025f, 0.08f, 1.90f, 0.04f)
            addBox(0.74f, 0f, -0.025f, 0.08f, 1.90f, 0.04f)
            for (s in -3..4) {
                addBox(0.40f, s * 0.16f, -0.032f, 0.60f, 0.045f, 0.025f)
            }
        }.build()
        wardrobeHandleMesh = MeshBuilder().apply {
            addSphere(0.70f, 0f, -0.055f, 0.042f, 0.042f, 0.042f, 6, 8)
            addBox(0.70f, -0.04f, -0.04f, 0.032f, 0.10f, 0.015f)
        }.build()

        // True HOLLOW wooden cabinet with interior middle shelf so items sit visibly inside without clipping!
        cabinetBodyMesh = MeshBuilder().apply {
            // Base plinth (floor at -0.75)
            addFrustumBox(0f, -0.68f, 0f, 0.92f, 0.78f, 0.86f, 0.74f, 0.14f)
            // Back panel (+Z)
            addBox(0f, 0f, 0.30f, 0.84f, 1.24f, 0.06f)
            // Left & right side walls
            addBox(-0.39f, 0f, 0.02f, 0.06f, 1.24f, 0.62f)
            addBox(0.39f, 0f, 0.02f, 0.06f, 1.24f, 0.62f)
            // Bottom interior floor & middle display shelf (shelf top surface at y = -0.0375)
            addBox(0f, -0.58f, 0.02f, 0.76f, 0.06f, 0.56f)
            addBox(0f, -0.06f, 0.04f, 0.74f, 0.045f, 0.52f)
            // Crown top cornice
            addFrustumBox(0f, 0.68f, 0f, 0.88f, 0.76f, 0.96f, 0.82f, 0.12f)
        }.build()
        cabinetDoorMesh = MeshBuilder().apply {
            addBox(0.38f, 0f, 0f, 0.76f, 1.18f, 0.055f)
            // Raised gothic door frame molding
            addBox(0.38f, 0.50f, -0.025f, 0.66f, 0.07f, 0.03f)
            addBox(0.38f, -0.50f, -0.025f, 0.66f, 0.07f, 0.03f)
        }.build()
        cabinetKnobMesh = MeshBuilder().apply {
            addSphere(0.68f, 0.02f, -0.052f, 0.036f, 0.036f, 0.036f, 6, 8)
        }.build()

        // Elegant Victorian nightstand/dresser frame housing the sliding drawer (floor at y = -0.68)
        drawerHousingMesh = MeshBuilder().apply {
            // 4 carved corner legs extending down to floor (-0.68)
            for (lx in listOf(-0.36f, 0.36f)) {
                for (lz in listOf(-0.20f, 0.24f)) {
                    addBox(lx, -0.44f, lz, 0.07f, 0.48f, 0.07f)
                }
            }
            // Lower shelf between legs
            addBox(0f, -0.50f, 0.02f, 0.74f, 0.04f, 0.46f)
            // Hollow drawer bay housing: bottom rail, back panel, left/right side panels, and overhanging tabletop!
            addBox(0f, -0.16f, 0.02f, 0.78f, 0.06f, 0.54f)
            addBox(0f, 0.01f, 0.27f, 0.78f, 0.30f, 0.05f)
            addBox(-0.38f, 0.01f, 0.02f, 0.05f, 0.30f, 0.54f)
            addBox(0.38f, 0.01f, 0.02f, 0.05f, 0.30f, 0.54f)
            addFrustumBox(0f, 0.18f, 0.02f, 0.84f, 0.60f, 0.88f, 0.64f, 0.07f)
        }.build()

        // True HOLLOW open-top sliding drawer tray (inner floor top surface at y = -0.07)
        drawerBoxMesh = MeshBuilder().apply {
            // Inner tray wooden bottom floor
            addBox(0f, -0.085f, 0.03f, 0.64f, 0.03f, 0.44f)
            // Back & thin side tray walls
            addBox(0f, 0.005f, 0.235f, 0.64f, 0.17f, 0.03f)
            addBox(-0.305f, 0.005f, 0.03f, 0.03f, 0.17f, 0.44f)
            addBox(0.305f, 0.005f, 0.03f, 0.03f, 0.17f, 0.44f)
            // Ornate front panel face
            addBox(0f, 0.005f, -0.205f, 0.72f, 0.21f, 0.042f)
        }.build()
        drawerKnobMesh = MeshBuilder().apply {
            addSphere(0f, 0.005f, -0.250f, 0.036f, 0.036f, 0.036f, 6, 8)
            addBox(0f, 0.005f, -0.230f, 0.14f, 0.045f, 0.015f)
        }.build()

        // True HOLLOW open-top iron-bound chest (inner floor top at y = -0.17)
        chestBodyMesh = MeshBuilder().apply {
            addBox(0f, -0.20f, 0f, 0.90f, 0.06f, 0.60f)
            addBox(0f, 0.01f, 0.29f, 0.94f, 0.44f, 0.06f)
            addBox(0f, 0.01f, -0.29f, 0.94f, 0.44f, 0.06f)
            addBox(-0.44f, 0.01f, 0f, 0.06f, 0.44f, 0.56f)
            addBox(0.44f, 0.01f, 0f, 0.06f, 0.44f, 0.56f)
        }.build()
        chestIronBandsMesh = MeshBuilder().apply {
            addBox(-0.32f, 0f, 0.31f, 0.08f, 0.46f, 0.03f)
            addBox(0.32f, 0f, 0.31f, 0.08f, 0.46f, 0.03f)
            addBox(-0.32f, 0f, -0.31f, 0.08f, 0.46f, 0.03f)
            addBox(0.32f, 0f, -0.31f, 0.08f, 0.46f, 0.03f)
        }.build()
        chestLockMesh = MeshBuilder().apply {
            addBox(0f, 0.08f, -0.335f, 0.15f, 0.17f, 0.04f)
        }.build()
        chestLidMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.08f, -0.32f, 0.98f, 0.68f, 0.88f, 0.56f, 0.16f)
        }.build()

        // True HOLLOW open-top wooden crate (inner floor top at y = -0.25)
        crateBodyMesh = MeshBuilder().apply {
            addBox(0f, -0.28f, 0f, 0.86f, 0.06f, 0.86f)
            addBox(0f, 0.01f, 0.42f, 0.90f, 0.60f, 0.06f)
            addBox(0f, 0.01f, -0.42f, 0.90f, 0.60f, 0.06f)
            addBox(-0.42f, 0.01f, 0f, 0.06f, 0.60f, 0.84f)
            addBox(0.42f, 0.01f, 0f, 0.06f, 0.60f, 0.84f)
            addBox(0f, 0.24f, 0.46f, 0.94f, 0.10f, 0.04f)
            addBox(0f, 0.24f, -0.46f, 0.94f, 0.10f, 0.04f)
            addBox(-0.46f, 0.24f, 0f, 0.04f, 0.10f, 0.94f)
            addBox(0.46f, 0.24f, 0f, 0.04f, 0.10f, 0.94f)
        }.build()
        crateNailedLidMesh = MeshBuilder().apply {
            addBox(0f, 0.34f, -0.26f, 0.96f, 0.06f, 0.18f)
            addBox(0f, 0.34f, 0.0f, 0.96f, 0.06f, 0.18f)
            addBox(0f, 0.34f, 0.26f, 0.96f, 0.06f, 0.18f)
            addBox(0f, 0.39f, 0f, 0.18f, 0.05f, 0.94f)
        }.build()

        gramBaseMesh = MeshBuilder().apply {
            addFrustumBox(0f, -0.17f, 0f, 0.60f, 0.60f, 0.56f, 0.56f, 0.06f)
            addBox(0f, 0f, 0f, 0.52f, 0.30f, 0.52f)
            addBox(0f, 0.165f, 0f, 0.56f, 0.04f, 0.56f)
        }.build()
        gramPlatterMesh = MeshBuilder().apply {
            addCylinder(0f, 0f, 0f, 0.19f, 0.19f, 0.025f, sides = 14)
        }.build()
        gramBrassMesh = MeshBuilder().apply {
            addCylinder(0f, 0.21f, 0f, 0.03f, 0.03f, 0.05f, sides = 8)
            addCylinder(0f, 0.28f, 0.18f, 0.024f, 0.028f, 0.24f, sides = 8)
            addBox(0.28f, 0.0f, 0f, 0.10f, 0.025f, 0.025f)
        }.build()
        gramHornMesh = MeshBuilder().apply {
            addGramophoneHorn(sides = 12)
        }.build()

        noteStandMesh = MeshBuilder().apply {
            addFrustumBox(0f, -0.58f, 0f, 0.42f, 0.42f, 0.32f, 0.32f, 0.10f)
            addCylinder(0f, -0.26f, 0.04f, 0.06f, 0.05f, 0.62f, sides = 8)
            addFrustumBox(0f, 0.05f, 0f, 0.44f, 0.34f, 0.44f, 0.34f, 0.06f)
        }.build()
        notePaperMesh = MeshBuilder().apply {
            addBox(0f, 0.09f, -0.01f, 0.32f, 0.018f, 0.26f)
        }.build()
        noteSealMesh = MeshBuilder().apply {
            addCylinder(0.08f, 0.105f, -0.07f, 0.028f, 0.028f, 0.014f, sides = 8)
        }.build()
    }

    private fun buildReusableAndItemMeshes() {
        unitBoxMesh = MeshBuilder().apply { addBox(0f, 0f, 0f, 1f, 1f, 1f) }.build()
        cylMesh = MeshBuilder().apply { addCylinder(0f, 0f, 0f, 0.5f, 0.5f, 1f, sides = 12) }.build()
        coneMesh = MeshBuilder().apply { addCylinder(0f, 0f, 0f, 0.5f, 0.04f, 1f, sides = 12) }.build()
        sphereMesh = MeshBuilder().apply { addSphere(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, 10, 14) }.build()

        // Detailed HORIZONTAL flat world tool meshes so every tool rests naturally flat on floors/tables/drawers
        keyBowShaftMesh = MeshBuilder().apply {
            // Ornate gothic key bow (4-sided ring frame) + collared shaft + notched ward teeth
            addBox(-0.045f, 0f, 0.115f, 0.026f, 0.022f, 0.095f)
            addBox(0.045f, 0f, 0.115f, 0.026f, 0.022f, 0.095f)
            addBox(0f, 0f, 0.155f, 0.095f, 0.022f, 0.024f)
            addBox(0f, 0f, 0.075f, 0.095f, 0.022f, 0.024f)
            addBox(0f, 0f, -0.04f, 0.028f, 0.022f, 0.22f)
            addBox(0.028f, 0f, -0.125f, 0.044f, 0.020f, 0.032f)
            addBox(0.024f, 0f, -0.080f, 0.034f, 0.020f, 0.024f)
        }.build()
        crowbarMesh = MeshBuilder().apply {
            // Forged iron crowbar resting flat along Z axis
            addBox(0f, 0f, 0f, 0.032f, 0.028f, 0.42f)
            // Curved prying hook claw at -Z end
            addBox(0.028f, 0.008f, -0.215f, 0.072f, 0.024f, 0.042f)
            addBox(0.058f, 0.012f, -0.195f, 0.026f, 0.018f, 0.055f)
            // Flat chisel pry wedge at +Z end
            addFrustumBox(0f, 0f, 0.225f, 0.046f, 0.065f, 0.032f, 0.040f, 0.022f)
        }.build()
        screwHandleMesh = MeshBuilder().apply {
            // Fluted screwdriver handle lying flat along +Z
            addBox(0f, 0f, 0.08f, 0.044f, 0.040f, 0.14f)
            addBox(0f, 0f, 0.005f, 0.032f, 0.030f, 0.024f)
        }.build()
        screwMetalMesh = MeshBuilder().apply {
            // Steel shaft + flathead tip extending flat along -Z
            addBox(0f, 0f, -0.095f, 0.014f, 0.014f, 0.17f)
            addBox(0f, 0f, -0.188f, 0.024f, 0.008f, 0.026f)
        }.build()
        cutterHandlesMesh = MeshBuilder().apply {
            addBox(-0.036f, 0f, 0.06f, 0.030f, 0.028f, 0.17f)
            addBox(0.036f, 0f, 0.06f, 0.030f, 0.028f, 0.17f)
        }.build()
        cutterJawsMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0f, -0.065f, 0.078f, 0.088f, 0.028f, 0.088f, 0.030f)
        }.build()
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
        val dh = ManorMap.DOOR_HEIGHT
        val fh = ManorMap.FENCE_HEIGHT

        for (tz in 0 until ManorMap.MAP_HEIGHT) {
            for (tx in 0 until ManorMap.MAP_WIDTH) {
                val ch = ManorMap.tileAt(tx, tz)
                val x0 = tx * s; val x1 = (tx + 1) * s
                val z0 = tz * s; val z1 = (tz + 1) * s
                val cx = (x0 + x1) * 0.5f
                val cz = (z0 + z1) * 0.5f

                when (ch) {
                    '#' -> {
                        // Hidden-face wall culling: only emit wall geometry on faces bordering non-wall tiles (~70% fewer triangles!)
                        val openPosZ = ManorMap.tileAt(tx, tz + 1) != '#'
                        val openNegZ = ManorMap.tileAt(tx, tz - 1) != '#'
                        val openNegX = ManorMap.tileAt(tx - 1, tz) != '#'
                        val openPosX = ManorMap.tileAt(tx + 1, tz) != '#'
                        if (openPosZ || openNegZ || openNegX || openPosX) {
                            builder(TextureKind.STONE_WALL).addCulledBox(
                                cx, h * 0.5f, cz, s, h, s, 1f, 1.4f,
                                posZ = openPosZ, negZ = openNegZ, negX = openNegX, posX = openPosX
                            )
                            builder(TextureKind.DARK_WOOD).addCulledBox(
                                cx, 0.10f, cz, s + 0.04f, 0.20f, s + 0.04f, 1f, 0.1f,
                                posZ = openPosZ, negZ = openNegZ, negX = openNegX, posX = openPosX, posY = true
                            )
                            builder(TextureKind.DARK_WOOD).addCulledBox(
                                cx, h - 0.10f, cz, s + 0.04f, 0.20f, s + 0.04f, 1f, 0.1f,
                                posZ = openPosZ, negZ = openNegZ, negX = openNegX, posX = openPosX, negY = true
                            )
                            if ((tx + tz) % 2 == 0) {
                                if (openNegX || openPosX) {
                                    builder(TextureKind.STONE_WALL).addCulledBox(
                                        cx, h * 0.5f, cz, s + 0.045f, h - 0.36f, s * 0.24f, 0.2f, 1.2f,
                                        posZ = true, negZ = true, negX = openNegX, posX = openPosX
                                    )
                                }
                                if (openPosZ || openNegZ) {
                                    builder(TextureKind.STONE_WALL).addCulledBox(
                                        cx, h * 0.5f, cz, s * 0.24f, h - 0.36f, s + 0.045f, 0.2f, 1.2f,
                                        posZ = openPosZ, negZ = openNegZ, negX = true, posX = true
                                    )
                                }
                            }
                        }
                    }
                    'P' -> {
                        val floorKind = when {
                            tz <= 6 -> TextureKind.GARDEN_GRASS
                            tz in 14..16 -> TextureKind.WOOD_FLOOR
                            else -> TextureKind.BASEMENT_FLOOR
                        }
                        builder(floorKind).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        val ph = if (tz <= 6) 2.55f else h
                        builder(TextureKind.STONE_WALL).addFrustumBox(cx, 0.22f, cz, s * 0.64f, s * 0.64f, s * 0.52f, s * 0.52f, 0.44f, uScale = 0.6f, vScale = 0.3f)
                        builder(TextureKind.STONE_WALL).addCylinder(cx, ph * 0.5f, cz, s * 0.25f, s * 0.22f, ph, sides = 12, uScale = 2f, vScale = 1.5f)
                        builder(TextureKind.STONE_WALL).addFrustumBox(cx, ph - 0.18f, cz, s * 0.50f, s * 0.50f, s * 0.62f, s * 0.62f, 0.34f, uScale = 0.6f, vScale = 0.25f)
                        if (tz > 6) {
                            builder(TextureKind.CEILING_STONE).addQuad(x0, h, z0, 0f, 1f, x1, h, z0, 1f, 1f, x1, h, z1, 1f, 0f, x0, h, z1, 0f, 0f, 0f, -1f, 0f)
                        }
                    }
                    'F' -> {
                        builder(TextureKind.GARDEN_GRASS).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        val runsNorthSouth = (tx == 0 || tx == ManorMap.MAP_WIDTH - 1) && tz > 0
                        if (runsNorthSouth) {
                            builder(TextureKind.STONE_WALL).addBox(cx, 0.32f, cz, 0.64f, 0.64f, s, 0.4f, 1f)
                            for (b in -2..2) {
                                builder(TextureKind.RUSTED_IRON).addCylinder(cx, 0.64f + (fh - 0.64f) * 0.5f, cz + b * 0.44f, 0.032f, 0.024f, fh - 0.64f, sides = 6)
                                builder(TextureKind.RUSTED_IRON).addCylinder(cx, fh + 0.04f, cz + b * 0.44f, 0.038f, 0.004f, 0.12f, sides = 6)
                            }
                            builder(TextureKind.RUSTED_IRON).addBox(cx, fh - 0.14f, cz, 0.10f, 0.08f, s)
                            builder(TextureKind.RUSTED_IRON).addBox(cx, 1.30f, cz, 0.09f, 0.07f, s)
                        } else {
                            builder(TextureKind.STONE_WALL).addBox(cx, 0.32f, cz, s, 0.64f, 0.64f, 1f, 0.4f)
                            for (b in -2..2) {
                                builder(TextureKind.RUSTED_IRON).addCylinder(cx + b * 0.44f, 0.64f + (fh - 0.64f) * 0.5f, cz, 0.032f, 0.024f, fh - 0.64f, sides = 6)
                                builder(TextureKind.RUSTED_IRON).addCylinder(cx + b * 0.44f, fh + 0.04f, cz, 0.038f, 0.004f, 0.12f, sides = 6)
                            }
                            builder(TextureKind.RUSTED_IRON).addBox(cx, fh - 0.14f, cz, s, 0.08f, 0.10f)
                            builder(TextureKind.RUSTED_IRON).addBox(cx, 1.30f, cz, s, 0.07f, 0.09f)
                        }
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
                            'D' -> when {
                                tz == 10 && tx == 6 -> TextureKind.KITCHEN_TILE
                                tz in 7..13 -> TextureKind.WOOD_FLOOR
                                else -> TextureKind.BASEMENT_FLOOR
                            }
                            else -> TextureKind.BASEMENT_FLOOR
                        }
                        builder(floorKind).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        if (ch != 'g' && ch != 'G') {
                            builder(TextureKind.CEILING_STONE).addQuad(x0, h, z0, 0f, 1f, x1, h, z0, 1f, 1f, x1, h, z1, 1f, 0f, x0, h, z1, 0f, 0f, 0f, -1f, 0f)
                        }
                        if (ch == 'D' || ch == 'G') {
                            val lintelH = (h - dh).coerceAtLeast(0.25f)
                            builder(TextureKind.STONE_WALL).addBox(cx, dh + lintelH * 0.5f, cz, s, lintelH, s, 1f, 0.35f)
                        }
                    }
                }
            }
        }

        // Grand Palace Roofline Parapet & Twin Gothic Spires visible from Backyard Garden
        val roofCenter = ManorMap.MAP_WIDTH * s * 0.5f
        builder(TextureKind.STONE_WALL).addBox(roofCenter, h + 1.1f, 7.5f * s, ManorMap.MAP_WIDTH * s, 2.2f, s, 12f, 1f)
        builder(TextureKind.STONE_WALL).addFrustumBox(6f * s, h + 3.6f, 8f * s, 3.6f, 3.6f, 1.1f, 1.1f, 5.2f, uScale = 1.5f, vScale = 2f)
        builder(TextureKind.STONE_WALL).addFrustumBox(16f * s, h + 4.4f, 8f * s, 4.2f, 4.2f, 1.0f, 1.0f, 6.4f, uScale = 1.8f, vScale = 2.4f)
        builder(TextureKind.STONE_WALL).addFrustumBox(26f * s, h + 3.6f, 8f * s, 3.6f, 3.6f, 1.1f, 1.1f, 5.2f, uScale = 1.5f, vScale = 2f)

        // Dramatic Moonlit Gothic Alpine Mountain Range surrounding the exterior horizon
        val mountainPeaks = listOf(
            Triple(-14f, -24f, 19f),
            Triple(6f, -30f, 24f),
            Triple(28f, -34f, 29f),
            Triple(52f, -32f, 26f),
            Triple(74f, -28f, 22f),
            Triple(92f, -18f, 18f),
            Triple(-18f, 4f, 17f),
            Triple(96f, 6f, 18f)
        )
        for ((mx, mz, mh) in mountainPeaks) {
            val baseR = mh * 0.78f
            builder(TextureKind.MOUNTAIN_ROCK).addCylinder(mx, mh * 0.5f, mz, baseR, 0.45f, mh, sides = 7, uScale = 2.5f, vScale = 1.5f)
            builder(TextureKind.MOUNTAIN_ROCK).addCylinder(mx + baseR * 0.42f, mh * 0.34f, mz + 2.5f, baseR * 0.62f, 0.35f, mh * 0.68f, sides = 6, uScale = 1.8f, vScale = 1.2f)
        }

        // Distant Haunted Pine Forest Silhouettes outside the garden fence
        for ((ptx, ptz) in listOf(-3 to 2, 34 to 2, 4 to -4, 11 to -5, 20 to -5, 28 to -4, -2 to -3, 33 to -3)) {
            val (px, pz) = ManorMap.tileCenter(ptx, ptz)
            builder(TextureKind.DEAD_BARK).addCylinder(px, 2.2f, pz, 0.36f, 0.16f, 4.4f, sides = 7)
            builder(TextureKind.GARDEN_GRASS).addCylinder(px, 3.8f, pz, 1.6f, 0.12f, 2.8f, sides = 7)
            builder(TextureKind.GARDEN_GRASS).addCylinder(px, 5.4f, pz, 1.2f, 0.08f, 2.4f, sides = 7)
        }

        // Royal Promenade Crimson Velvet Carpet Runner (row 15, cols 2..22)
        val (_, promZ) = ManorMap.tileCenter(12, 15)
        builder(TextureKind.CARPET_CRIMSON).addQuad(
            2.2f * s, 0.016f, promZ + 0.95f, 0f, 1f,
            22.6f * s, 0.016f, promZ + 0.95f, 8f, 1f,
            22.6f * s, 0.016f, promZ - 0.95f, 8f, 0f,
            2.2f * s, 0.016f, promZ - 0.95f, 0f, 0f,
            0f, 1f, 0f
        )

        // Grand Library Velvet Rug (cols 26..30, rows 8..12)
        val (libRugX, libRugZ) = ManorMap.tileCenter(28, 10)
        builder(TextureKind.CARPET_CRIMSON).addQuad(
            libRugX - 1.75f, 0.016f, libRugZ + 2.4f, 0f, 3f,
            libRugX + 1.75f, 0.016f, libRugZ + 2.4f, 1f, 3f,
            libRugX + 1.75f, 0.016f, libRugZ - 2.4f, 1f, 0f,
            libRugX - 1.75f, 0.016f, libRugZ - 2.4f, 0f, 0f,
            0f, 1f, 0f
        )

        // 3 Grand Dining Rooms: Velvet Carpets + Banquet Tables + Royal King Chairs + Brass Candelabras
        for (dr in ManorMap.DINING_ROOMS) {
            val rugW = dr.tableWidth * 0.5f + 1.55f
            val rugL = dr.tableLength * 0.5f + 1.45f
            builder(TextureKind.CARPET_CRIMSON).addQuad(
                dr.centerX - rugW, 0.016f, dr.centerZ + rugL, 0f, 3f,
                dr.centerX + rugW, 0.016f, dr.centerZ + rugL, 1f, 3f,
                dr.centerX + rugW, 0.016f, dr.centerZ - rugL, 1f, 0f,
                dr.centerX - rugW, 0.016f, dr.centerZ - rugL, 0f, 0f,
                0f, 1f, 0f
            )
            addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), dr.centerX, dr.centerZ, dr.tableWidth, 0.86f, dr.tableLength, addChair = false)
            // Table runner
            builder(TextureKind.CARPET_CRIMSON).addBox(dr.centerX, 0.875f, dr.centerZ, dr.tableWidth * 0.34f, 0.018f, dr.tableLength * 0.92f, 0.5f, 2f)

            // Side chairs along east/west flanks
            val seatOffsetX = dr.tableWidth * 0.5f + 0.38f
            val seatZOffsets = if (dr.isRoyalCenter) listOf(-1.25f, 0f, 1.25f) else listOf(-0.92f, 0.92f)
            for (sideSign in listOf(-1f, 1f)) {
                for (oz in seatZOffsets) {
                    addRoyalKingChair(
                        wood = builder(TextureKind.DARK_WOOD),
                        velvet = builder(TextureKind.CARPET_CRIMSON),
                        brass = builder(TextureKind.GOLD_BRASS),
                        cx = dr.centerX + sideSign * seatOffsetX,
                        cz = dr.centerZ + oz,
                        backDx = sideSign,
                        backDz = 0f,
                        isThrone = false
                    )
                }
            }
            // Ornate King Head Thrones at north/south ends of the Royal Central Dining Hall
            if (dr.isRoyalCenter) {
                val headOffsetZ = dr.tableLength * 0.5f + 0.44f
                addRoyalKingChair(
                    wood = builder(TextureKind.DARK_WOOD),
                    velvet = builder(TextureKind.CARPET_CRIMSON),
                    brass = builder(TextureKind.GOLD_BRASS),
                    cx = dr.centerX,
                    cz = dr.centerZ - headOffsetZ,
                    backDx = 0f,
                    backDz = -1f,
                    isThrone = true
                )
                addRoyalKingChair(
                    wood = builder(TextureKind.DARK_WOOD),
                    velvet = builder(TextureKind.CARPET_CRIMSON),
                    brass = builder(TextureKind.GOLD_BRASS),
                    cx = dr.centerX,
                    cz = dr.centerZ + headOffsetZ,
                    backDx = 0f,
                    backDz = 1f,
                    isThrone = true
                )
            }
            // Brass candelabras + wax candles along dining table center
            val candelOffsets = if (dr.isRoyalCenter) listOf(-1.15f, 0f, 1.15f) else listOf(-0.80f, 0.80f)
            for (oz in candelOffsets) {
                builder(TextureKind.GOLD_BRASS).addCylinder(dr.centerX, 1.06f, dr.centerZ + oz, 0.12f, 0.04f, 0.38f, sides = 8)
                builder(TextureKind.GOLD_BRASS).addBox(dr.centerX, 1.22f, dr.centerZ + oz, 0.36f, 0.04f, 0.04f)
                builder(TextureKind.FABRIC_LINEN).addCylinder(dr.centerX - 0.15f, 1.32f, dr.centerZ + oz, 0.024f, 0.024f, 0.18f, sides = 6)
                builder(TextureKind.FABRIC_LINEN).addCylinder(dr.centerX, 1.35f, dr.centerZ + oz, 0.026f, 0.026f, 0.22f, sides = 6)
                builder(TextureKind.FABRIC_LINEN).addCylinder(dr.centerX + 0.15f, 1.32f, dr.centerZ + oz, 0.024f, 0.024f, 0.18f, sides = 6)
            }
        }

        // Hanging Gothic Chandeliers across all palace halls & rooms
        for (chSpec in ManorMap.CHANDELIERS) {
            val ringY = if (chSpec.isGrand) 2.68f else 2.78f
            val chainH = (h - ringY).coerceAtLeast(0.4f)
            builder(TextureKind.RUSTED_IRON).addCylinder(chSpec.x, ringY + chainH * 0.5f, chSpec.z, 0.028f, 0.028f, chainH, sides = 8)
            builder(TextureKind.GOLD_BRASS).addCylinder(chSpec.x, h - 0.06f, chSpec.z, 0.18f, 0.24f, 0.12f, sides = 10)
            builder(TextureKind.GOLD_BRASS).addSphere(chSpec.x, ringY, chSpec.z, 0.14f, 0.16f, 0.14f, stacks = 6, slices = 8)
            val candleCount = if (chSpec.isGrand) 8 else 6
            for (i in 0 until candleCount) {
                val a = (i.toFloat() / candleCount) * 2f * PI.toFloat()
                val bx = chSpec.x + cos(a) * chSpec.radius
                val bz = chSpec.z + sin(a) * chSpec.radius
                val midX = (chSpec.x + bx) * 0.5f
                val midZ = (chSpec.z + bz) * 0.5f
                builder(TextureKind.GOLD_BRASS).addBox(midX, ringY, midZ, if (kotlin.math.abs(cos(a)) > 0.5f) chSpec.radius else 0.045f, 0.045f, if (kotlin.math.abs(sin(a)) > 0.5f) chSpec.radius else 0.045f)
                builder(TextureKind.GOLD_BRASS).addCylinder(bx, ringY + 0.04f, bz, 0.06f, 0.08f, 0.06f, sides = 8)
                builder(TextureKind.FABRIC_LINEN).addCylinder(bx, ringY + 0.15f, bz, 0.026f, 0.024f, 0.18f, sides = 6)
            }
        }

        // 3-Tier Bulged Oak Barrels
        for (barrel in ManorMap.BARRELS) {
            builder(TextureKind.BARREL_WOOD).addBarrel(barrel.x, barrel.z, barrel.radius, barrel.height, sides = 12)
        }

        // Wall-Anchored Torch Sconces (bracket firmly joins wall surface to sconce cup)
        for (tl in ManorMap.TORCH_LIGHTS) {
            val bracketX = tl.x - tl.wallDx * 0.11f
            val bracketZ = tl.z - tl.wallDz * 0.11f
            val plateX = tl.x - tl.wallDx * 0.20f
            val plateZ = tl.z - tl.wallDz * 0.20f
            val isXWall = kotlin.math.abs(tl.wallDx) > 0.5f
            builder(TextureKind.RUSTED_IRON).addBox(plateX, tl.y - 0.12f, plateZ, if (isXWall) 0.05f else 0.18f, 0.34f, if (isXWall) 0.18f else 0.05f)
            builder(TextureKind.RUSTED_IRON).addBox(bracketX, tl.y - 0.10f, bracketZ, if (isXWall) 0.22f else 0.05f, 0.05f, if (isXWall) 0.05f else 0.22f)
            builder(TextureKind.RUSTED_IRON).addCylinder(tl.x, tl.y - 0.08f, tl.z, 0.042f, 0.058f, 0.32f, sides = 8)
            builder(TextureKind.GOLD_BRASS).addCylinder(tl.x, tl.y + 0.06f, tl.z, 0.05f, 0.11f, 0.10f, sides = 8)
        }

        // Carved Gothic Portraits anchored flush against solid palace walls (Royal Promenade & Library)
        for (pxTile in listOf(6, 13, 19)) {
            val (px, _) = ManorMap.tileCenter(pxTile, 14)
            builder(TextureKind.GOLD_BRASS).addBox(px, 1.92f, 14f * s + 0.03f, 1.18f, 1.48f, 0.06f, 0.5f, 0.5f)
            builder(TextureKind.GOTHIC_PORTRAIT).addBox(px, 1.92f, 14f * s + 0.06f, 0.98f, 1.28f, 0.04f, 1f, 1f)
        }
        val (libPortX, _) = ManorMap.tileCenter(27, 12)
        builder(TextureKind.GOLD_BRASS).addBox(libPortX, 1.92f, 13f * s - 0.03f, 1.18f, 1.48f, 0.06f, 0.5f, 0.5f)
        builder(TextureKind.GOTHIC_PORTRAIT).addBox(libPortX, 1.92f, 13f * s - 0.06f, 0.98f, 1.28f, 0.04f, 1f, 1f)

        // Starting Cell Iron Bunk Bed in (1, 24)
        val (bedX, bedZ) = ManorMap.tileCenter(1, 24)
        builder(TextureKind.RUSTED_IRON).addBox(bedX - 0.35f, 0.34f, bedZ, 1.15f, 0.07f, 1.85f)
        for (bx in listOf(-0.85f, 0.15f)) {
            for (bz in listOf(-0.85f, 0.85f)) {
                builder(TextureKind.RUSTED_IRON).addCylinder(bedX + bx, 0.35f, bedZ + bz, 0.04f, 0.04f, 0.70f, sides = 8)
            }
        }
        builder(TextureKind.FABRIC_LINEN).addBox(bedX - 0.35f, 0.44f, bedZ, 1.02f, 0.15f, 1.72f)
        builder(TextureKind.FABRIC_LINEN).addBox(bedX - 0.35f, 0.55f, bedZ - 0.62f, 0.72f, 0.10f, 0.36f)

        // Gnarled Dead Trees in open Backyard Garden corners
        for ((tx, tz) in listOf(2 to 5, 29 to 2, 29 to 5)) {
            val (wx, wz) = ManorMap.tileCenter(tx, tz)
            builder(TextureKind.DEAD_BARK).addCylinder(wx, 1.50f, wz, 0.30f, 0.11f, 3.0f, sides = 8)
            builder(TextureKind.DEAD_BARK).addCylinder(wx + 0.35f, 2.38f, wz + 0.12f, 0.09f, 0.03f, 1.15f, sides = 6)
            builder(TextureKind.DEAD_BARK).addCylinder(wx - 0.32f, 2.12f, wz - 0.15f, 0.08f, 0.025f, 0.95f, sides = 6)
        }

        // Static Furniture strictly aligned with ManorMap.STATIC_PROPS (32x34 map)
        // Cell table (5, 27)
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(5, 27).first, ManorMap.tileCenter(5, 27).second, 0.92f, 0.72f, 0.72f, addChair = false)
        // Kitchen worktables (2, 9) & (4, 12) + Iron stove (1, 8)
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(2, 9).first, ManorMap.tileCenter(2, 9).second, 1.30f, 0.84f, 0.80f, addChair = true)
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(4, 12).first, ManorMap.tileCenter(4, 12).second, 1.24f, 0.84f, 0.80f, addChair = false)
        val (stX, stZ) = ManorMap.tileCenter(1, 8)
        builder(TextureKind.RUSTED_IRON).addFrustumBox(stX - 0.45f, 0.65f, stZ - 0.35f, 0.82f, 1.05f, 0.76f, 0.96f, 1.30f)
        builder(TextureKind.RUSTED_IRON).addCylinder(stX - 0.55f, 2.15f, stZ - 0.45f, 0.14f, 0.14f, 2.0f, sides = 10)
        builder(TextureKind.GOLD_BRASS).addCylinder(stX - 0.35f, 1.38f, stZ - 0.20f, 0.18f, 0.20f, 0.24f, sides = 10)

        // Grand Library bookshelves (30, 12) & (26, 12) + reading desk (28, 9)
        val (libBk1X, libBk1Z) = ManorMap.tileCenter(30, 12)
        builder(TextureKind.DARK_WOOD).addBox(libBk1X + 0.48f, 1.20f, libBk1Z, 0.66f, 2.40f, 1.44f, 1f, 1.5f)
        builder(TextureKind.BOOKSHELF).addBox(libBk1X + 0.14f, 1.20f, libBk1Z, 0.06f, 2.20f, 1.30f, 1.2f, 2f)
        val (libBk2X, libBk2Z) = ManorMap.tileCenter(26, 12)
        builder(TextureKind.DARK_WOOD).addBox(libBk2X - 0.48f, 1.20f, libBk2Z, 0.66f, 2.40f, 1.44f, 1f, 1.5f)
        builder(TextureKind.BOOKSHELF).addBox(libBk2X - 0.14f, 1.20f, libBk2Z, 0.06f, 2.20f, 1.30f, 1.2f, 2f)
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(28, 9).first, ManorMap.tileCenter(28, 9).second, 1.24f, 0.84f, 0.84f, addChair = true)

        // Royal Promenade display table (15, 16)
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(15, 16).first, ManorMap.tileCenter(15, 16).second, 1.16f, 0.78f, 0.76f, addChair = false)

        // Guard Armory weapon rack (29, 14) & supply table (26, 16)
        val (armRackX, armRackZ) = ManorMap.tileCenter(29, 14)
        builder(TextureKind.DARK_WOOD).addBox(armRackX + 0.35f, 1.05f, armRackZ - 0.35f, 0.68f, 2.10f, 1.28f, 1f, 1.5f)
        for (sp in -2..2) {
            builder(TextureKind.RUSTED_IRON).addCylinder(armRackX - 0.02f, 1.12f, armRackZ - 0.35f + sp * 0.22f, 0.026f, 0.015f, 1.75f, sides = 6)
        }
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(26, 16).first, ManorMap.tileCenter(26, 16).second + 0.25f, 0.96f, 0.80f, 0.86f, addChair = false)

        // West Crypt carved stone sarcophagi (1, 18) & (1, 22)
        for ((sxTile, szTile) in listOf(1 to 18, 1 to 22)) {
            val (sarX, sarZ) = ManorMap.tileCenter(sxTile, szTile)
            builder(TextureKind.STONE_WALL).addFrustumBox(sarX - 0.25f, 0.34f, sarZ, 0.95f, 1.85f, 0.84f, 1.72f, 0.68f, uScale = 1f, vScale = 0.8f)
            builder(TextureKind.STONE_WALL).addFrustumBox(sarX - 0.25f, 0.78f, sarZ, 0.88f, 1.76f, 0.56f, 1.44f, 0.22f, uScale = 0.8f, vScale = 0.4f)
            builder(TextureKind.GOLD_BRASS).addBox(sarX - 0.25f, 0.90f, sarZ, 0.34f, 0.03f, 0.06f)
            builder(TextureKind.GOLD_BRASS).addBox(sarX - 0.25f, 0.90f, sarZ - 0.14f, 0.06f, 0.03f, 0.58f)
        }

        // Storage Room heavy crates (27, 20) & (28, 25) + wall shelving (30, 23)
        for ((ctx, ctz) in listOf(27 to 20, 28 to 25)) {
            val (crx, crz) = ManorMap.tileCenter(ctx, ctz)
            builder(TextureKind.DARK_WOOD).addBox(crx, 0.40f, crz, 0.94f, 0.80f, 0.94f, 1f, 1f)
            builder(TextureKind.RUSTED_IRON).addBox(crx, 0.40f, crz, 0.98f, 0.12f, 0.98f, 1f, 0.2f)
            builder(TextureKind.RUSTED_IRON).addBox(crx, 0.76f, crz, 0.98f, 0.08f, 0.98f, 1f, 0.2f)
        }
        val (shx, shz) = ManorMap.tileCenter(30, 23)
        builder(TextureKind.DARK_WOOD).addBox(shx + 0.48f, 1.10f, shz, 0.68f, 2.20f, 1.50f, 1f, 1.5f)

        // Backyard Garden pedestal (3, 2) & tombstones (22, 4), (9, 4)
        val (pedX, pedZ) = ManorMap.tileCenter(3, 2)
        builder(TextureKind.STONE_WALL).addFrustumBox(pedX, 0.16f, pedZ, 0.90f, 0.90f, 0.72f, 0.72f, 0.32f, uScale = 0.8f, vScale = 0.3f)
        builder(TextureKind.STONE_WALL).addCylinder(pedX, 0.58f, pedZ, 0.28f, 0.24f, 0.62f, sides = 10)
        builder(TextureKind.STONE_WALL).addBox(pedX, 0.89f, pedZ, 0.74f, 0.12f, 0.74f, 0.6f, 0.2f)
        for ((ttx, ttz) in listOf(22 to 4, 9 to 4)) {
            val (tbx, tbz) = ManorMap.tileCenter(ttx, ttz)
            builder(TextureKind.STONE_WALL).addBox(tbx, 0.14f, tbz, 0.92f, 0.28f, 0.54f, 0.8f, 0.3f)
            builder(TextureKind.STONE_WALL).addFrustumBox(tbx, 0.72f, tbz, 0.68f, 0.28f, 0.56f, 0.24f, 0.96f, uScale = 0.7f, vScale = 1f)
            builder(TextureKind.STONE_WALL).addBox(tbx, 1.26f, tbz, 0.22f, 0.38f, 0.22f, 0.3f, 0.4f)
            builder(TextureKind.STONE_WALL).addBox(tbx, 1.28f, tbz, 0.48f, 0.14f, 0.22f, 0.4f, 0.2f)
        }

        // Underground Station bench (21, 30)
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(21, 30).first, ManorMap.tileCenter(21, 30).second, 1.44f, 0.60f, 0.70f, addChair = false)

        // =========================================================================
        // 60 FPS LOSSLESS STATIC BATCHING:
        // Bake ALL non-moving detailed furniture housings, door frames/piers,
        // wardrobe frames, window frames, floor traps, and train tracks into single
        // GPU VBO batches per texture — 100% identical carved geometry, ~10x fewer draw calls!
        // =========================================================================

        // 1. All 15 Palace Door Side Piers & Door Frames
        for (door in ManorMap.initialDoors()) {
            val isIron = door.id == DoorId.CELL_DOOR || door.id == DoorId.TUNNEL_GATE || door.isEscapeGate
            val dcx = (door.gridX + 0.5f) * s
            val dcz = (door.gridZ + 0.5f) * s
            val rotY = if (door.isVerticalAxis) -90f else 0f
            builder(TextureKind.STONE_WALL).addTransformedMesh(doorSidePierMesh, dcx, 0f, dcz, rotYDeg = rotY)
            if (isIron) {
                builder(TextureKind.RUSTED_IRON).addTransformedMesh(ironGateFrameMesh, dcx, 0f, dcz, rotYDeg = rotY)
            } else {
                builder(TextureKind.DARK_WOOD).addTransformedMesh(woodDoorFrameMesh, dcx, 0f, dcz, rotYDeg = rotY)
            }
        }

        // 2. All Wall-Flush Hiding Wardrobe Bodies (doors stay articulated)
        for (spot in ManorMap.initialHidingSpots()) {
            val yawDeg = Math.toDegrees(-spot.lookYaw.toDouble()).toFloat()
            builder(TextureKind.DARK_WOOD).addTransformedMesh(wardrobeBodyMesh, spot.worldX, 0f, spot.worldZ, rotYDeg = yawDeg)
        }

        // 3. All 34 Interactive Furniture Static Housings (sliding drawers, doors, chest lids, vinyl platters stay dynamic!)
        for (furn in ManorMap.initialFurniture()) {
            val yawDeg = Math.toDegrees(-furn.facingYaw.toDouble()).toFloat()
            when (furn.kind) {
                FurnitureKind.CABINET -> {
                    builder(TextureKind.DARK_WOOD).addTransformedMesh(cabinetBodyMesh, furn.worldX, furn.worldY, furn.worldZ, rotYDeg = yawDeg)
                }
                FurnitureKind.DRAWER -> {
                    builder(TextureKind.DARK_WOOD).addTransformedMesh(drawerHousingMesh, furn.worldX, furn.worldY, furn.worldZ, rotYDeg = yawDeg)
                }
                FurnitureKind.CHEST -> {
                    builder(TextureKind.DARK_WOOD).addTransformedMesh(chestBodyMesh, furn.worldX, furn.worldY, furn.worldZ, rotYDeg = yawDeg)
                    builder(TextureKind.RUSTED_IRON).addTransformedMesh(chestIronBandsMesh, furn.worldX, furn.worldY, furn.worldZ, rotYDeg = yawDeg)
                    builder(TextureKind.GOLD_BRASS).addTransformedMesh(chestLockMesh, furn.worldX, furn.worldY, furn.worldZ, rotYDeg = yawDeg)
                }
                FurnitureKind.SEALED_CRATE -> {
                    builder(TextureKind.DARK_WOOD).addTransformedMesh(crateBodyMesh, furn.worldX, furn.worldY, furn.worldZ, rotYDeg = yawDeg)
                }
                FurnitureKind.GRAMOPHONE -> {
                    builder(TextureKind.ORNATE_DOOR).addTransformedMesh(gramBaseMesh, furn.worldX, furn.worldY, furn.worldZ, rotYDeg = yawDeg)
                    builder(TextureKind.GOLD_BRASS).addTransformedMesh(gramBrassMesh, furn.worldX, furn.worldY, furn.worldZ, rotYDeg = yawDeg)
                    val ry = yawDeg * (PI.toFloat() / 180f)
                    val hornX = furn.worldX + 0.18f * sin(ry)
                    val hornZ = furn.worldZ + 0.18f * cos(ry)
                    builder(TextureKind.GOLD_BRASS).addTransformedMesh(gramHornMesh, hornX, furn.worldY + 0.34f, hornZ, rotYDeg = yawDeg)
                }
                FurnitureKind.NOTE -> {
                    builder(TextureKind.DARK_WOOD).addTransformedMesh(noteStandMesh, furn.worldX, 0.65f, furn.worldZ, rotYDeg = yawDeg)
                    builder(TextureKind.FABRIC_LINEN).addTransformedMesh(notePaperMesh, furn.worldX, 0.65f, furn.worldZ, rotYDeg = yawDeg, rotXDeg = -18f)
                    builder(TextureKind.ITEM_RED).addTransformedMesh(noteSealMesh, furn.worldX, 0.65f, furn.worldZ, rotYDeg = yawDeg, rotXDeg = -18f)
                }
            }
        }

        // 4. All Static Noise Floor Traps (Creaky Planks, Broken Glass Shards, Metal Grates)
        for (trap in ManorMap.initialFloorTraps()) {
            when (trap.kind) {
                FloorTrapKind.CREAKY_PLANKS -> {
                    for (b in -2..2) {
                        val tiltDeg = Math.toDegrees(if (b % 2 == 0) 0.09 else -0.07).toFloat()
                        val th = 0.036f + if (b == 0) 0.015f else 0f
                        builder(TextureKind.ORNATE_DOOR).addTransformedMesh(
                            unitBoxMesh, trap.x, th, trap.z + b * 0.26f,
                            rotYDeg = tiltDeg, sx = 1.48f, sy = 0.045f, sz = 0.18f
                        )
                    }
                    builder(TextureKind.RUSTED_IRON).addSphere(trap.x - 0.55f, 0.06f, trap.z, 0.025f, 0.015f, 0.025f, 5, 6)
                    builder(TextureKind.RUSTED_IRON).addSphere(trap.x + 0.55f, 0.06f, trap.z, 0.025f, 0.015f, 0.025f, 5, 6)
                }
                FloorTrapKind.BROKEN_GLASS -> {
                    for (i in 0..6) {
                        val a = i * 0.92f
                        val r = 0.18f + (i % 3) * 0.22f
                        builder(TextureKind.ITEM_CYAN).addTransformedMesh(
                            coneMesh, trap.x + cos(a) * r, 0.045f, trap.z + sin(a) * r,
                            rotYDeg = Math.toDegrees(a.toDouble()).toFloat(),
                            sx = 0.14f, sy = 0.07f, sz = 0.09f
                        )
                    }
                }
                FloorTrapKind.METAL_GRATE -> {
                    builder(TextureKind.RUSTED_IRON).addBox(trap.x, 0.025f, trap.z, 1.56f, 0.035f, 1.56f)
                    for (bar in -2..2) {
                        builder(TextureKind.PANEL_METAL).addBox(trap.x + bar * 0.28f, 0.052f, trap.z, 0.07f, 0.03f, 1.44f)
                    }
                }
            }
        }

        // 5. Underground Train Railroad Ties & Steel Rails + Static Train Console & Puzzle Housings
        val (trX, trZ) = ManorMap.tileCenter(ManorMap.TRAIN_CAR_TILE.first, ManorMap.TRAIN_CAR_TILE.second)
        for (tieX in -12..12) {
            builder(TextureKind.DARK_WOOD).addBox(trX + tieX * 1.1f, 0.03f, trZ, 0.24f, 0.06f, 1.9f)
        }
        builder(TextureKind.RUSTED_IRON).addBox(trX, 0.09f, trZ - 0.72f, 28f, 0.09f, 0.12f)
        builder(TextureKind.RUSTED_IRON).addBox(trX, 0.09f, trZ + 0.72f, 28f, 0.09f, 0.12f)

        val (tcx, tcz) = ManorMap.TRAIN_CONSOLE_POS
        builder(TextureKind.PANEL_METAL).addBox(tcx, 0.65f, tcz, 0.78f, 1.30f, 0.56f)
        builder(TextureKind.GOLD_BRASS).addCylinder(tcx + 0.18f, 1.34f, tcz, 0.02f, 0.02f, 0.24f, sides = 8)

        val (epx, epz) = ManorMap.ELECTRICAL_PANEL_POS
        builder(TextureKind.PANEL_METAL).addBox(epx, 1.45f, epz, 0.72f, 0.88f, 0.18f)
        val (gmx, gmz) = ManorMap.GATE_MECHANISM_POS
        builder(TextureKind.RUSTED_IRON).addBox(gmx, 1.15f, gmz, 0.42f, 0.56f, 0.30f)
        builder(TextureKind.GOLD_BRASS).addCylinder(gmx, 1.25f, gmz + 0.16f, 0.13f, 0.13f, 0.06f, sides = 10)

        // 6. Palace Window Stone Frames + Batched Stained-Glass Panes + Batched Moonlight Shafts
        val glassBuilder = MeshBuilder()
        val shaftBuilder = MeshBuilder()
        for (win in ManorMap.PALACE_WINDOWS) {
            val rotDeg = when {
                win.wallDx > 0.5f -> 90f
                win.wallDx < -0.5f -> -90f
                win.wallDz < -0.5f -> 180f
                else -> 0f
            }
            val winY = 2.02f
            builder(TextureKind.STONE_WALL).addTransformedMesh(
                windowFrameMesh, win.x, winY, win.z,
                rotYDeg = rotDeg, sx = win.width, sy = win.height, sz = 1f
            )
            glassBuilder.addTransformedMesh(
                windowQuadMesh, win.x + win.wallDx * 0.02f, winY, win.z + win.wallDz * 0.02f,
                rotYDeg = rotDeg, sx = win.width, sy = win.height, sz = 1f
            )
            val isInteriorFacing = win.wallDz > 0.5f || kotlin.math.abs(win.wallDx) > 0.5f
            if (isInteriorFacing) {
                shaftBuilder.addTransformedMesh(
                    moonlightShaftMesh, win.x + win.wallDx * 0.04f, winY * 0.56f, win.z + win.wallDz * 0.04f,
                    rotYDeg = rotDeg, sx = win.width * 0.92f, sy = win.height * 0.95f, sz = 1f
                )
            }
        }
        stainedGlassBatch = glassBuilder.build()
        moonlightShaftBatch = shaftBuilder.build()

        // 7. Single Merged Batch for ALL Wall Torch Flames & Chandelier Candle Flames (1 draw call instead of ~140!)
        val flameBuilder = MeshBuilder()
        for (tLight in ManorMap.TORCH_LIGHTS) {
            flameBuilder.addCylinder(tLight.x, tLight.y + 0.18f, tLight.z, 0.07f, 0.008f, 0.26f, sides = 7)
            flameBuilder.addSphere(tLight.x, tLight.y + 0.09f, tLight.z, 0.048f, 0.048f, 0.048f, 5, 6)
        }
        for (chSpec in ManorMap.CHANDELIERS) {
            val ringY = if (chSpec.isGrand) 2.68f else 2.78f
            val candleCount = if (chSpec.isGrand) 8 else 6
            for (i in 0 until candleCount) {
                val a = (i.toFloat() / candleCount) * 2f * PI.toFloat()
                val bx = chSpec.x + cos(a) * chSpec.radius
                val bz = chSpec.z + sin(a) * chSpec.radius
                flameBuilder.addCylinder(bx, ringY + 0.28f, bz, 0.030f, 0.004f, 0.11f, sides = 6)
            }
        }
        allFlamesBatch = flameBuilder.build()

        staticBatches.clear()
        for ((kind, b) in builders) {
            staticBatches[kind] = b.build()
        }
    }

    private fun addRoyalKingChair(
        wood: MeshBuilder,
        velvet: MeshBuilder,
        brass: MeshBuilder,
        cx: Float,
        cz: Float,
        backDx: Float,
        backDz: Float,
        isThrone: Boolean
    ) {
        val seatW = if (isThrone) 0.56f else 0.46f
        val seatD = if (isThrone) 0.54f else 0.46f
        val backH = if (isThrone) 1.02f else 0.76f
        wood.addBox(cx, 0.44f, cz, seatW, 0.06f, seatD, 0.5f, 0.1f)
        velvet.addBox(cx, 0.49f, cz, seatW * 0.86f, 0.05f, seatD * 0.86f, 0.5f, 0.5f)
        for (lx in listOf(-seatW * 0.40f, seatW * 0.40f)) {
            for (lz in listOf(-seatD * 0.40f, seatD * 0.40f)) {
                wood.addBox(cx + lx, 0.22f, cz + lz, 0.055f, 0.44f, 0.055f, 0.1f, 0.5f)
            }
        }
        val bx = cx + backDx * (seatW * 0.45f)
        val bz = cz + backDz * (seatD * 0.45f)
        val backAlongZ = kotlin.math.abs(backDx) > 0.5f
        val bw = if (backAlongZ) 0.07f else seatW * 0.94f
        val bd = if (backAlongZ) seatD * 0.94f else 0.07f
        wood.addBox(bx, 0.46f + backH * 0.5f, bz, bw, backH, bd, 0.6f, 0.8f)
        velvet.addBox(
            bx - backDx * 0.025f, 0.48f + backH * 0.48f, bz - backDz * 0.025f,
            if (backAlongZ) 0.04f else seatW * 0.72f, backH * 0.78f, if (backAlongZ) seatD * 0.72f else 0.04f,
            0.5f, 0.6f
        )
        // Brass crown finial atop king chair backrest
        brass.addFrustumBox(bx, 0.48f + backH + 0.07f, bz, if (backAlongZ) 0.06f else 0.22f, if (backAlongZ) 0.22f else 0.06f, 0.05f, 0.05f, 0.14f)
    }

    private fun addDetailedTableWithChair(b: MeshBuilder, cx: Float, cz: Float, sx: Float, height: Float, sz: Float, addChair: Boolean) {
        val topH = 0.09f
        b.addFrustumBox(cx, height - topH * 0.5f, cz, sx * 0.96f, sz * 0.96f, sx, sz, topH, uScale = 1f, vScale = 0.2f)
        b.addBox(cx, height - 0.14f, cz, sx * 0.84f, 0.07f, sz * 0.84f, 0.8f, 0.15f)
        val legH = height - topH
        val lx = sx * 0.41f
        val lz = sz * 0.41f
        b.addBox(cx - lx, legH * 0.5f, cz - lz, 0.09f, legH, 0.09f, 0.2f, 1f)
        b.addBox(cx + lx, legH * 0.5f, cz - lz, 0.09f, legH, 0.09f, 0.2f, 1f)
        b.addBox(cx - lx, legH * 0.5f, cz + lz, 0.09f, legH, 0.09f, 0.2f, 1f)
        b.addBox(cx + lx, legH * 0.5f, cz + lz, 0.09f, legH, 0.09f, 0.2f, 1f)
        if (addChair) {
            val chZ = cz - sz * 0.72f
            b.addBox(cx, 0.44f, chZ, 0.44f, 0.06f, 0.44f, 0.5f, 0.1f)
            b.addBox(cx, 0.74f, chZ - 0.19f, 0.42f, 0.56f, 0.05f, 0.5f, 0.5f)
            for (dx in listOf(-0.17f, 0.17f)) {
                for (dz in listOf(-0.17f, 0.17f)) {
                    b.addBox(cx + dx, 0.22f, chZ + dz, 0.05f, 0.44f, 0.05f, 0.1f, 0.5f)
                }
            }
        }
    }

    fun drawDoor(door: DoorState, backGateUnlocked: Boolean) {
        val isIron = door.id == DoorId.CELL_DOOR || door.id == DoorId.TUNNEL_GATE || door.isEscapeGate
        val cx = (door.gridX + 0.5f) * ManorMap.TILE_SIZE
        val cz = (door.gridZ + 0.5f) * ManorMap.TILE_SIZE
        val angleDeg = door.openProgress * 88f
        val redTint = if (door.isEscapeGate && !backGateUnlocked) 0.96f else 1f
        val leafW = ManorMap.DOOR_LEAF_WIDTH

        setSpecPower(if (isIron) 0.62f else 0.34f)
        stack.loadIdentity()
        stack.translate(cx, 0f, cz)
        if (door.isVerticalAxis) stack.rotateY(-90f)

        // Note: Flanking stone piers & outer door frames are baked into staticBatches VBO!
        // Only draw the articulated hinged door leaf & lock gems:
        stack.translate(-leafW * 0.5f, 0f, 0f)
        stack.rotateY(-angleDeg)
        if (isIron) {
            draw(ironGateBarsMesh, TextureKind.RUSTED_IRON, redTint, 1f, 1f)
        } else {
            draw(woodDoorSlabMesh, TextureKind.ORNATE_DOOR, redTint, 1f, 1f)
            setSpecPower(0.60f)
            draw(woodDoorBraceMesh, TextureKind.RUSTED_IRON, 1.08f, 1.05f, 1.05f)
            setSpecPower(0.70f)
            draw(woodDoorKnobsMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        }
        if (door.requiredKey != null) {
            val lockTex = if (door.isLocked) TextureKind.ITEM_RED else TextureKind.ITEM_CYAN
            setUnlit(true)
            drawScaledLocal(sphereMesh, leafW * 0.84f, 1.28f, -0.09f, 0.048f, 0.048f, 0.048f, lockTex, 1.3f, 1.3f, 1.3f)
            drawScaledLocal(sphereMesh, leafW * 0.84f, 1.28f, 0.09f, 0.048f, 0.048f, 0.048f, lockTex, 1.3f, 1.3f, 1.3f)
            setUnlit(false)
        }
        setSpecPower(0.25f)
    }

    fun drawHidingWardrobe(spot: HidingSpot) {
        val yawDeg = Math.toDegrees(-spot.lookYaw.toDouble()).toFloat()
        val swingDeg = spot.doorOpenProgress * 78f

        // Note: wardrobeBodyMesh is baked into staticBatches VBO! Draw only the swinging door & brass handle:
        stack.loadIdentity()
        stack.translate(spot.worldX, 0f, spot.worldZ)
        stack.rotateY(yawDeg)
        stack.translate(-0.40f, 1.14f, -0.45f)
        stack.rotateY(-swingDeg)
        draw(wardrobeDoorMesh, TextureKind.ORNATE_DOOR)
        setSpecPower(0.68f)
        draw(wardrobeHandleMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        setSpecPower(0.25f)
    }

    fun drawInteractiveFurniture(furn: InteractiveFurniture, timeSec: Float) {
        // Static housings/bodies/legs/iron bands/lecterns are baked into staticBatches VBO!
        // Only animate & draw the moving part (sliding tray, swinging door, hinged lid, spinning platter).
        if (furn.kind == FurnitureKind.NOTE) return

        val yawDeg = Math.toDegrees(-furn.facingYaw.toDouble()).toFloat()
        stack.loadIdentity()
        stack.translate(furn.worldX, furn.worldY, furn.worldZ)
        stack.rotateY(yawDeg)

        when (furn.kind) {
            FurnitureKind.CABINET -> {
                stack.translate(-0.38f, 0f, -0.31f)
                stack.rotateY(-furn.openProgress * 82f)
                draw(cabinetDoorMesh, TextureKind.ORNATE_DOOR, 1.1f, 1.05f, 1f)
                setSpecPower(0.65f)
                draw(cabinetKnobMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
                setSpecPower(0.25f)
            }
            FurnitureKind.DRAWER -> {
                stack.translate(0f, 0f, -furn.openProgress * 0.42f)
                draw(drawerBoxMesh, TextureKind.ORNATE_DOOR, 1.12f, 1.08f, 1f)
                setSpecPower(0.65f)
                draw(drawerKnobMesh, TextureKind.GOLD_BRASS, 1.25f, 1.2f, 1f)
                setSpecPower(0.25f)
            }
            FurnitureKind.CHEST -> {
                setSpecPower(0.55f)
                stack.translate(0f, 0.23f, 0.32f)
                stack.rotateX(furn.openProgress * 76f)
                draw(chestLidMesh, TextureKind.RUSTED_IRON, 1.08f, 1.08f, 1.08f)
                setSpecPower(0.25f)
            }
            FurnitureKind.SEALED_CRATE -> {
                stack.translate(0f, furn.openProgress * 0.34f, furn.openProgress * 0.52f)
                stack.rotateX(-furn.openProgress * 44f)
                draw(crateNailedLidMesh, TextureKind.ORNATE_DOOR, 1.08f, 1.04f, 0.98f)
            }
            FurnitureKind.GRAMOPHONE -> {
                stack.translate(0f, 0.20f, 0f)
                if (furn.isOpen) stack.rotateY(timeSec * 180f)
                draw(gramPlatterMesh, TextureKind.VAMPIRE_COAT)
            }
            FurnitureKind.NOTE -> Unit
        }
    }

    fun drawPuzzleObjects(puzzle: PuzzleProgress, timeSec: Float) {
        // Panel & gate mechanism housings are baked into staticBatches VBO; draw only dynamic puzzle states
        val (px, pz) = ManorMap.ELECTRICAL_PANEL_POS
        if (!puzzle.panelCoverRemoved) {
            drawScaled(unitBoxMesh, px, 1.45f, pz + 0.10f, 0.58f, 0.72f, 0.05f, 0f, TextureKind.RUSTED_IRON)
            drawScaled(sphereMesh, px + 0.22f, 1.45f, pz + 0.13f, 0.035f, 0.035f, 0.035f, 0f, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        } else if (!puzzle.powerRestored) {
            val blink = if ((timeSec * 3f).toInt() % 2 == 0) 1.5f else 0.7f
            setUnlit(true)
            drawScaled(sphereMesh, px, 1.45f, pz + 0.10f, 0.10f, 0.14f, 0.08f, 0f, TextureKind.ITEM_RED, blink, 0.3f, 0.3f)
            setUnlit(false)
        } else {
            setUnlit(true)
            drawScaled(cylMesh, px, 1.45f, pz + 0.10f, 0.14f, 0.24f, 0.08f, 0f, TextureKind.ITEM_CYAN, 0.8f, 1.6f, 1.3f)
            setUnlit(false)
        }

        if (!puzzle.wiresCut) {
            val (wx, wz) = ManorMap.GATE_WIRES_POS
            val spark = if ((timeSec * 10f).toInt() % 3 == 0) 1.6f else 1.0f
            drawScaled(cylMesh, wx, 1.10f, wz, 0.05f, 2.2f, 0.05f, 1.4f, TextureKind.HAZARD_WIRE, spark, spark, 1f)
            drawScaled(cylMesh, wx, 1.62f, wz, 0.05f, 2.2f, 0.05f, -1.4f, TextureKind.HAZARD_WIRE, spark, spark, 1f)
        }

        if (puzzle.leverInstalled) {
            val (mx, mz) = ManorMap.GATE_MECHANISM_POS
            val tilt = if (puzzle.backGateUnlocked) -0.45f else 0.45f
            drawScaled(cylMesh, mx, 1.42f, mz + 0.18f, 0.05f, 0.54f, 0.05f, tilt, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1.2f)
        }
    }

    fun drawUndergroundTrainAndConsole(puzzle: PuzzleProgress, timeSec: Float) {
        // Track ties, steel rails, and train console base are baked into staticBatches VBO!
        val (tx, tz) = ManorMap.tileCenter(ManorMap.TRAIN_CAR_TILE.first, ManorMap.TRAIN_CAR_TILE.second)
        val carX = tx + if (puzzle.trainActivated) (timeSec % 3f) * 0.05f else 0f
        for (wx in listOf(-4.2f, -2.8f, 2.8f, 4.2f)) {
            drawScaled(cylMesh, carX + wx, 0.30f, tz - 0.72f, 0.46f, 0.12f, 0.46f, 0f, TextureKind.RUSTED_IRON)
            drawScaled(cylMesh, carX + wx, 0.30f, tz + 0.72f, 0.46f, 0.12f, 0.46f, 0f, TextureKind.RUSTED_IRON)
        }
        drawScaled(unitBoxMesh, carX, 1.38f, tz, 11.6f, 1.85f, 2.15f, 0f, TextureKind.RUSTED_IRON, 0.85f, 0.88f, 0.95f)
        drawScaled(unitBoxMesh, carX, 1.18f, tz - 1.09f, 11.4f, 0.42f, 0.05f, 0f, TextureKind.CARPET_CRIMSON, 1.15f, 1.1f, 1.1f)
        drawScaled(unitBoxMesh, carX, 2.40f, tz, 11.5f, 0.32f, 1.85f, 0f, TextureKind.PANEL_METAL, 0.78f, 0.80f, 0.86f)
        drawScaled(cylMesh, carX - 4.8f, 1.35f, tz - 1.12f, 0.04f, 0.85f, 0.04f, 0f, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        drawScaled(cylMesh, carX + 4.8f, 1.35f, tz - 1.12f, 0.04f, 0.85f, 0.04f, 0f, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        for (wIdx in -4..4 step 2) {
            drawScaled(unitBoxMesh, carX + wIdx * 1.15f, 1.72f, tz - 1.09f, 0.76f, 0.56f, 0.05f, 0f, if (puzzle.powerRestored) TextureKind.TORCH_FLAME else TextureKind.VAMPIRE_COAT)
        }
        if (puzzle.powerRestored) {
            setUnlit(true)
            drawScaled(sphereMesh, carX - 5.82f, 1.18f, tz - 0.58f, 0.16f, 0.16f, 0.10f, 0f, TextureKind.TORCH_FLAME, 1.35f, 1.3f, 1f)
            drawScaled(sphereMesh, carX - 5.82f, 1.18f, tz + 0.58f, 0.16f, 0.16f, 0.10f, 0f, TextureKind.TORCH_FLAME, 1.35f, 1.3f, 1f)
            setUnlit(false)
        }

        val (cx, cz) = ManorMap.TRAIN_CONSOLE_POS
        setUnlit(true)
        drawScaled(sphereMesh, cx - 0.12f, 1.38f, cz, 0.10f, 0.10f, 0.10f, 0f, if (puzzle.powerRestored) TextureKind.ITEM_CYAN else TextureKind.ITEM_RED, 1.4f, 1.4f, 1.4f)
        setUnlit(false)
    }

    fun drawThrownProjectile(proj: ThrownProjectile, timeSec: Float) {
        val rotYDeg = Math.toDegrees(proj.rotY.toDouble()).toFloat()
        val rotXDeg = Math.toDegrees(proj.rotX.toDouble()).toFloat()
        if (proj.itemId != null) {
            setSpecPower(0.68f)
            stack.loadIdentity()
            stack.translate(proj.x, proj.y, proj.z)
            stack.rotateY(rotYDeg)
            stack.rotateX(rotXDeg)
            drawToolGeometry(proj.itemId)
            setSpecPower(0.25f)
        } else {
            drawScaled(sphereMesh, proj.x, proj.y, proj.z, 0.09f, 0.08f, 0.09f, proj.rotY, TextureKind.STONE_WALL, 1.3f, 1.25f, 1.2f)
        }
    }

    fun drawWorldItem(item: WorldItem, @Suppress("UNUSED_PARAMETER") timeSec: Float) {
        // Realistic grounded resting physics: NO floating bob and NO spinning!
        val restYawDeg = Math.toDegrees(item.restingYaw.toDouble()).toFloat()
        setSpecPower(0.68f)
        stack.loadIdentity()
        stack.translate(item.worldX, item.worldY, item.worldZ)
        stack.rotateY(restYawDeg)
        drawToolGeometry(item.itemId)
        setSpecPower(0.25f)
    }

    private fun drawToolGeometry(itemId: ItemId) {
        when (itemId) {
            ItemId.CELL_KEY, ItemId.GUARD_KEY, ItemId.CRYPT_KEY, ItemId.LIBRARY_KEY, ItemId.STORAGE_KEY, ItemId.GATE_KEY, ItemId.TUNNEL_KEY, ItemId.TRAIN_KEY -> {
                val tex = when (itemId) {
                    ItemId.TUNNEL_KEY, ItemId.TRAIN_KEY, ItemId.CRYPT_KEY -> TextureKind.ITEM_CYAN
                    ItemId.GUARD_KEY -> TextureKind.PANEL_METAL
                    else -> TextureKind.GOLD_BRASS
                }
                draw(keyBowShaftMesh, tex, 1.22f, 1.22f, 1.05f)
            }
            ItemId.CROWBAR -> {
                draw(crowbarMesh, TextureKind.RUSTED_IRON, 1.25f, 1.08f, 1.08f)
            }
            ItemId.FLASHLIGHT -> {
                // Horizontal brass-headed tactical lantern lying flat along Z
                drawScaledLocal(unitBoxMesh, 0f, 0f, 0.03f, 0.068f, 0.060f, 0.22f, TextureKind.PANEL_METAL, 1.08f, 1.10f, 1.18f)
                drawScaledLocal(unitBoxMesh, 0f, 0f, -0.105f, 0.096f, 0.088f, 0.065f, TextureKind.GOLD_BRASS, 1.22f, 1.20f, 1.08f)
                drawScaledLocal(unitBoxMesh, 0f, 0f, -0.140f, 0.072f, 0.066f, 0.012f, TextureKind.TORCH_FLAME, 1.15f, 1.12f, 0.95f)
            }
            ItemId.SCREWDRIVER -> {
                draw(screwHandleMesh, TextureKind.ITEM_RED, 1.2f, 1f, 1f)
                draw(screwMetalMesh, TextureKind.PANEL_METAL, 1.3f, 1.3f, 1.3f)
            }
            ItemId.WIRE_CUTTERS -> {
                draw(cutterHandlesMesh, TextureKind.ITEM_RED, 1.2f, 1.05f, 1.05f)
                draw(cutterJawsMesh, TextureKind.PANEL_METAL, 1.25f, 1.25f, 1.25f)
            }
            ItemId.ELECTRICAL_FUSE -> {
                // Horizontal glass cartridge fuse with brass end caps
                drawScaledLocal(unitBoxMesh, 0f, 0f, -0.085f, 0.062f, 0.056f, 0.042f, TextureKind.GOLD_BRASS, 1.25f, 1.22f, 1.0f)
                drawScaledLocal(unitBoxMesh, 0f, 0f, 0.085f, 0.062f, 0.056f, 0.042f, TextureKind.GOLD_BRASS, 1.25f, 1.22f, 1.0f)
                setUnlit(true)
                drawScaledLocal(unitBoxMesh, 0f, 0f, 0f, 0.052f, 0.048f, 0.13f, TextureKind.ITEM_CYAN, 1.2f, 1.45f, 1.45f)
                setUnlit(false)
            }
            ItemId.METAL_LEVER -> {
                // Heavy iron lever bar + crimson grip resting flat along Z
                drawScaledLocal(unitBoxMesh, 0f, 0f, 0f, 0.036f, 0.034f, 0.42f, TextureKind.RUSTED_IRON, 1.28f, 1.26f, 1.30f)
                drawScaledLocal(unitBoxMesh, 0f, 0f, -0.17f, 0.058f, 0.054f, 0.12f, TextureKind.ITEM_RED, 1.22f, 1f, 1f)
            }
            ItemId.BATTERY, ItemId.SPARE_BATTERY -> {
                // Horizontal cylindrical-style power cell with brass terminal cap
                drawScaledLocal(unitBoxMesh, 0f, 0f, 0.01f, 0.068f, 0.062f, 0.15f, TextureKind.ITEM_CYAN, 1.18f, 1.28f, 1.32f)
                drawScaledLocal(unitBoxMesh, 0f, 0f, -0.075f, 0.036f, 0.034f, 0.025f, TextureKind.GOLD_BRASS, 1.32f, 1.30f, 1.10f)
            }
        }
    }

    fun drawSkyboxDome(camX: Float, camZ: Float, timeSec: Float) {
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        setUnlit(true)

        // 1. Starry gothic night sky dome
        stack.loadIdentity()
        stack.translate(camX, -3.5f, camZ)
        stack.rotateY(timeSec * 0.28f)
        draw(skyboxDomeMesh, TextureKind.SKYBOX_NIGHT, 1.14f, 1.14f, 1.22f)

        // 2. Drifting translucent moonlit cloud layer
        stack.loadIdentity()
        stack.translate(camX, -2.0f, camZ)
        stack.rotateY(-timeSec * 0.85f)
        drawAlphaCallback(skyCloudsMesh, TextureKind.SKY_CLOUDS, stack.current(), 0.95f, 0.96f, 1.08f, 0.62f)

        setUnlit(false)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
    }

    fun drawMoonAndHalo(camX: Float, camZ: Float, timeSec: Float) {
        val moonX = camX + 18f
        val moonY = 26f
        val moonZ = camZ - 52f
        val pulse = 1.0f + sin(timeSec * 0.7f) * 0.04f

        setUnlit(true)
        // Soft luminous lunar halo behind the cratered moon
        stack.loadIdentity()
        stack.translate(moonX, moonY, moonZ - 1.2f)
        stack.scale(14.5f * pulse, 14.5f * pulse, 1f)
        drawAlphaCallback(haloQuadMesh, TextureKind.MOONLIGHT_BEAM, stack.current(), 0.85f, 0.86f, 1.08f, 0.42f)

        // Realistic 3D cratered Full Moon sphere
        stack.loadIdentity()
        stack.translate(moonX, moonY, moonZ)
        stack.rotateY(timeSec * 0.4f)
        stack.scale(6.4f, 6.4f, 6.4f)
        draw(sphereMesh, TextureKind.MOON_REALISTIC, 1.18f, 1.18f, 1.24f)
        setUnlit(false)
    }

    fun drawStainedGlassAndMoonlight(timeSec: Float, drawShafts: Boolean = true) {
        val shimmer = 0.96f + sin(timeSec * 1.4f) * 0.04f
        stack.loadIdentity()
        setUnlit(true)
        // Single VBO draw for ALL stained-glass windows across the entire palace
        draw(stainedGlassBatch, TextureKind.STAINED_GLASS_WINDOW, 1.08f * shimmer, 1.04f * shimmer, 1.18f * shimmer)
        if (drawShafts) {
            // Single VBO draw for ALL translucent moonlight shafts
            drawAlphaCallback(moonlightShaftBatch, TextureKind.MOONLIGHT_BEAM, stack.current(), 0.92f, 0.88f, 1.12f, 0.28f)
        }
        setUnlit(false)
    }

    fun drawTorchAndChandelierFlames(timeSec: Float) {
        val flicker = 1.22f + sin(timeSec * 14f) * 0.09f + cos(timeSec * 21f) * 0.05f
        stack.loadIdentity()
        setUnlit(true)
        // Single VBO draw for ALL wall torch flames & chandelier candle flames (1 draw call instead of ~140!)
        draw(allFlamesBatch, TextureKind.TORCH_FLAME, flicker, flicker * 0.92f, flicker * 0.78f)
        setUnlit(false)
    }

    fun drawIntroTorchDoorParcel(
        outerDoorOpen: Float,
        innerDoorSlam: Float,
        camX: Float,
        camY: Float,
        camZ: Float
    ) {
        setUnlit(true)
        drawScaled(sphereMesh, 1.45f, 2.35f, 2.0f, 0.16f, 0.22f, 0.16f, 0f, TextureKind.TORCH_FLAME, 1.25f, 1.15f, 0.9f)
        setUnlit(false)

        stack.loadIdentity()
        stack.translate(-1.1f, 0f, 1.5f)
        stack.rotateY(-outerDoorOpen * 85f)
        stack.scale(2.2f / ManorMap.DOOR_LEAF_WIDTH, 2.95f / ManorMap.DOOR_HEIGHT, 1.4f)
        draw(woodDoorSlabMesh, TextureKind.ORNATE_DOOR)

        stack.loadIdentity()
        stack.translate(-1.1f, 0f, -2.5f)
        stack.rotateY(-innerDoorSlam * 85f)
        stack.scale(2.2f / ManorMap.DOOR_LEAF_WIDTH, 2.95f / ManorMap.DOOR_HEIGHT, 1.4f)
        draw(woodDoorSlabMesh, TextureKind.ORNATE_DOOR)

        drawScaled(unitBoxMesh, camX + 0.26f, camY - 0.32f, camZ - 0.50f, 0.32f, 0.22f, 0.32f, 0.22f, TextureKind.PARCEL_BOX)
    }

    private fun drawScaledLocal(
        mesh: GpuMesh,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        tex: TextureKind,
        r: Float = 1f, g: Float = 1f, b: Float = 1f
    ) {
        stack.push()
        stack.translate(x, y, z)
        stack.scale(sx, sy, sz)
        draw(mesh, tex, r, g, b)
        stack.pop()
    }

    private fun drawScaled(
        mesh: GpuMesh,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        yawRad: Float,
        tex: TextureKind,
        r: Float = 1f, g: Float = 1f, b: Float = 1f
    ) {
        stack.loadIdentity()
        stack.translate(x, y, z)
        if (yawRad != 0f) stack.rotateY(Math.toDegrees(yawRad.toDouble()).toFloat())
        stack.scale(sx, sy, sz)
        draw(mesh, tex, r, g, b)
    }

    private fun draw(
        mesh: GpuMesh,
        tex: TextureKind,
        r: Float = 1f,
        g: Float = 1f,
        b: Float = 1f
    ) {
        drawCallback(mesh, tex, stack.current(), r, g, b)
    }
}
