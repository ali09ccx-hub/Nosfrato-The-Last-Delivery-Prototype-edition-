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
 * Cohesive architectural, furniture, door, puzzle, and item 3D prop renderer.
 * Every rotatable prop uses -Z as local forward and rotateY(toDegrees(-facingYaw))
 * so handles, lids, lockplates, and doors remain seamlessly attached.
 */
class WorldPropRenderer(
    private val drawCallback: (GpuMesh, TextureKind, FloatArray, Float, Float, Float) -> Unit,
    private val setUnlit: (Boolean) -> Unit,
    private val setSpecPower: (Float) -> Unit
) {
    private val stack = MatrixStack(16)

    val staticBatches = mutableMapOf<TextureKind, GpuMesh>()

    // Door meshes (hinged at X=0, extending X=0..TILE_SIZE, bottom at Y=0)
    private lateinit var woodDoorSlabMesh: GpuMesh
    private lateinit var woodDoorKnobsMesh: GpuMesh
    private lateinit var woodDoorFrameMesh: GpuMesh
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
    private lateinit var drawerBoxMesh: GpuMesh
    private lateinit var drawerKnobMesh: GpuMesh
    private lateinit var chestBodyMesh: GpuMesh
    private lateinit var chestIronBandsMesh: GpuMesh
    private lateinit var chestLockMesh: GpuMesh
    private lateinit var chestLidMesh: GpuMesh
    private lateinit var gramBaseMesh: GpuMesh
    private lateinit var gramPlatterMesh: GpuMesh
    private lateinit var gramBrassMesh: GpuMesh
    private lateinit var gramHornMesh: GpuMesh
    private lateinit var noteStandMesh: GpuMesh
    private lateinit var notePaperMesh: GpuMesh
    private lateinit var noteSealMesh: GpuMesh

    // Reusable primitives for puzzle props, traps, train, and items
    private lateinit var unitBoxMesh: GpuMesh
    private lateinit var cylMesh: GpuMesh
    private lateinit var coneMesh: GpuMesh
    private lateinit var sphereMesh: GpuMesh

    // Detailed collectible item meshes
    private lateinit var keyBowShaftMesh: GpuMesh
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
        buildStaticWorldMeshes()
        buildDoorMeshes()
        buildFurnitureMeshes()
        buildReusableAndItemMeshes()
        buildIntroSceneMeshes()
    }

    private fun buildDoorMeshes() {
        val w = ManorMap.TILE_SIZE
        val h = 2.55f
        woodDoorSlabMesh = MeshBuilder().apply {
            // Hinged along X=0 extending to +w
            addBox(w * 0.5f, h * 0.5f, 0f, w * 0.96f, h - 0.04f, 0.11f, 1f, 1f)
            // Raised central stile molding on both faces
            addBox(w * 0.5f, h * 0.5f, 0f, w * 0.14f, h * 0.86f, 0.14f, 0.2f, 0.8f)
        }.build()
        woodDoorKnobsMesh = MeshBuilder().apply {
            addSphere(w * 0.84f, 1.12f, -0.09f, 0.045f, 0.045f, 0.045f, 6, 8)
            addSphere(w * 0.84f, 1.12f, 0.09f, 0.045f, 0.045f, 0.045f, 6, 8)
            addBox(w * 0.84f, 1.07f, -0.062f, 0.045f, 0.14f, 0.015f)
            addBox(w * 0.84f, 1.07f, 0.062f, 0.045f, 0.14f, 0.015f)
        }.build()
        woodDoorFrameMesh = MeshBuilder().apply {
            addBox(-w * 0.47f, h * 0.5f, 0f, 0.12f, h, 0.28f)
            addBox(w * 0.47f, h * 0.5f, 0f, 0.12f, h, 0.28f)
            addBox(0f, h + 0.05f, 0f, w * 1.02f, 0.14f, 0.30f)
        }.build()

        ironGateBarsMesh = MeshBuilder().apply {
            // 3D wrought-iron vertical bars + 3 horizontal rails + lockplate
            for (i in 0..7) {
                val bx = w * 0.08f + i * (w * 0.84f / 7f)
                addCylinder(bx, h * 0.5f, 0f, 0.028f, 0.028f, h - 0.08f, sides = 8)
                addCylinder(bx, h - 0.04f, 0f, 0.032f, 0.004f, 0.10f, sides = 6)
            }
            addBox(w * 0.5f, 0.22f, 0f, w * 0.94f, 0.09f, 0.09f)
            addBox(w * 0.5f, h * 0.50f, 0f, w * 0.94f, 0.09f, 0.09f)
            addBox(w * 0.5f, h - 0.18f, 0f, w * 0.94f, 0.09f, 0.09f)
            addBox(w * 0.84f, 1.12f, 0f, 0.16f, 0.22f, 0.12f)
        }.build()
        ironGateFrameMesh = MeshBuilder().apply {
            addBox(-w * 0.47f, h * 0.5f, 0f, 0.14f, h, 0.26f)
            addBox(w * 0.47f, h * 0.5f, 0f, 0.14f, h, 0.26f)
            addBox(0f, h + 0.05f, 0f, w * 1.02f, 0.14f, 0.28f)
        }.build()
    }

    private fun buildFurnitureMeshes() {
        // Wardrobe: open front facing -Z, interior recess so player never clips solid cube
        wardrobeBodyMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.08f, 0f, 1.06f, 1.06f, 1.00f, 1.00f, 0.16f) // plinth
            addBox(0f, 1.15f, 0.43f, 0.96f, 2.02f, 0.10f) // back panel
            addBox(-0.44f, 1.15f, 0f, 0.09f, 2.02f, 0.94f) // left panel
            addBox(0.44f, 1.15f, 0f, 0.09f, 2.02f, 0.94f) // right panel
            addFrustumBox(0f, 2.24f, 0f, 1.00f, 1.00f, 1.14f, 1.14f, 0.18f) // gothic cornice crown
        }.build()
        wardrobeDoorMesh = MeshBuilder().apply {
            // Hinged at local X=0 extending to +0.80f
            addBox(0.40f, 0f, 0f, 0.80f, 1.98f, 0.07f)
        }.build()
        wardrobeHandleMesh = MeshBuilder().apply {
            addSphere(0.70f, 0f, -0.055f, 0.042f, 0.042f, 0.042f, 6, 8)
            addBox(0.70f, -0.04f, -0.04f, 0.032f, 0.10f, 0.015f)
        }.build()

        // Kitchen / Study Cabinet facing -Z
        cabinetBodyMesh = MeshBuilder().apply {
            addFrustumBox(0f, -0.68f, 0f, 0.92f, 0.78f, 0.86f, 0.74f, 0.14f)
            addBox(0f, 0f, 0.04f, 0.84f, 1.24f, 0.64f)
            addFrustumBox(0f, 0.68f, 0f, 0.88f, 0.76f, 0.96f, 0.82f, 0.12f)
        }.build()
        cabinetDoorMesh = MeshBuilder().apply {
            addBox(0.38f, 0f, 0f, 0.76f, 1.18f, 0.06f)
        }.build()
        cabinetKnobMesh = MeshBuilder().apply {
            addSphere(0.68f, 0.02f, -0.048f, 0.036f, 0.036f, 0.036f, 6, 8)
        }.build()

        // Slideable Drawer facing -Z
        drawerBoxMesh = MeshBuilder().apply {
            addBox(0f, 0f, 0.04f, 0.72f, 0.22f, 0.48f)
            addBox(0f, 0f, -0.21f, 0.76f, 0.25f, 0.05f) // decorative front face
        }.build()
        drawerKnobMesh = MeshBuilder().apply {
            addSphere(0f, 0f, -0.255f, 0.038f, 0.038f, 0.038f, 6, 8)
        }.build()

        // Iron-bound Storage Chest facing -Z
        chestBodyMesh = MeshBuilder().apply {
            addBox(0f, 0f, 0f, 0.94f, 0.46f, 0.64f)
        }.build()
        chestIronBandsMesh = MeshBuilder().apply {
            addBox(-0.32f, 0f, 0f, 0.08f, 0.48f, 0.67f)
            addBox(0.32f, 0f, 0f, 0.08f, 0.48f, 0.67f)
        }.build()
        chestLockMesh = MeshBuilder().apply {
            // Front lockplate at -Z!
            addBox(0f, 0.08f, -0.335f, 0.15f, 0.17f, 0.04f)
        }.build()
        chestLidMesh = MeshBuilder().apply {
            // Hinged along back edge Z=+0.32f, extending to Z=-0.34f
            addFrustumBox(0f, 0.08f, -0.32f, 0.98f, 0.68f, 0.88f, 0.56f, 0.16f)
        }.build()

        // Gramophone facing -Z with true curved brass horn!
        gramBaseMesh = MeshBuilder().apply {
            addFrustumBox(0f, -0.17f, 0f, 0.60f, 0.60f, 0.56f, 0.56f, 0.06f)
            addBox(0f, 0f, 0f, 0.52f, 0.30f, 0.52f)
            addBox(0f, 0.165f, 0f, 0.56f, 0.04f, 0.56f)
        }.build()
        gramPlatterMesh = MeshBuilder().apply {
            addCylinder(0f, 0f, 0f, 0.19f, 0.19f, 0.025f, sides = 14)
        }.build()
        gramBrassMesh = MeshBuilder().apply {
            addCylinder(0f, 0.21f, 0f, 0.03f, 0.03f, 0.05f, sides = 8) // spindle
            addCylinder(0f, 0.28f, 0.18f, 0.024f, 0.028f, 0.24f, sides = 8) // rear swan neck base
            addBox(0.28f, 0.0f, 0f, 0.10f, 0.025f, 0.025f) // side wind crank
        }.build()
        gramHornMesh = MeshBuilder().apply {
            addGramophoneHorn(sides = 12)
        }.build()

        // Guard Note Lectern & Wax-sealed Parchment facing -Z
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
        sphereMesh = MeshBuilder().apply { addSphere(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, 8, 12) }.build()

        keyBowShaftMesh = MeshBuilder().apply {
            addCylinder(0f, 0f, 0.12f, 0.075f, 0.075f, 0.032f, sides = 10)
            addBox(0f, 0f, -0.04f, 0.032f, 0.026f, 0.24f)
            addBox(0.030f, 0f, -0.13f, 0.048f, 0.024f, 0.034f)
            addBox(0.026f, 0f, -0.08f, 0.036f, 0.024f, 0.028f)
        }.build()
        screwHandleMesh = MeshBuilder().apply {
            addCylinder(0f, 0.08f, 0f, 0.032f, 0.028f, 0.16f, sides = 8)
            addCylinder(0f, -0.01f, 0f, 0.020f, 0.020f, 0.03f, sides = 8)
        }.build()
        screwMetalMesh = MeshBuilder().apply {
            addCylinder(0f, -0.10f, 0f, 0.010f, 0.010f, 0.18f, sides = 8)
        }.build()
        cutterHandlesMesh = MeshBuilder().apply {
            addBox(-0.04f, 0f, 0.05f, 0.035f, 0.032f, 0.18f)
            addBox(0.04f, 0f, 0.05f, 0.035f, 0.032f, 0.18f)
        }.build()
        cutterJawsMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0f, -0.08f, 0.08f, 0.09f, 0.03f, 0.09f, 0.035f)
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
                        builder(TextureKind.STONE_WALL).addBox(cx, h * 0.5f, cz, s, h, s, 1f, 1.4f)
                        builder(TextureKind.DARK_WOOD).addBox(cx, 0.10f, cz, s + 0.04f, 0.20f, s + 0.04f, 1f, 0.1f)
                        builder(TextureKind.DARK_WOOD).addBox(cx, h - 0.10f, cz, s + 0.04f, 0.20f, s + 0.04f, 1f, 0.1f)
                    }
                    'P' -> {
                        val floorKind = if (tz <= 5) TextureKind.GARDEN_GRASS else TextureKind.BASEMENT_FLOOR
                        builder(floorKind).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        val ph = if (tz <= 5) 2.5f else h
                        builder(TextureKind.STONE_WALL).addFrustumBox(cx, 0.22f, cz, s * 0.64f, s * 0.64f, s * 0.52f, s * 0.52f, 0.44f, uScale = 0.6f, vScale = 0.3f)
                        builder(TextureKind.STONE_WALL).addCylinder(cx, ph * 0.5f, cz, s * 0.25f, s * 0.22f, ph, sides = 12, uScale = 2f, vScale = 1.5f)
                        builder(TextureKind.STONE_WALL).addFrustumBox(cx, ph - 0.18f, cz, s * 0.50f, s * 0.50f, s * 0.62f, s * 0.62f, 0.34f, uScale = 0.6f, vScale = 0.25f)
                        if (tz > 5) {
                            builder(TextureKind.CEILING_STONE).addQuad(x0, h, z0, 0f, 1f, x1, h, z0, 1f, 1f, x1, h, z1, 1f, 0f, x0, h, z1, 0f, 0f, 0f, -1f, 0f)
                        }
                    }
                    'F' -> {
                        builder(TextureKind.GARDEN_GRASS).addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, 0f, z0, 1f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        builder(TextureKind.STONE_WALL).addBox(cx, 0.32f, cz, s, 0.64f, s, 1f, 0.4f)
                        for (b in -2..2) {
                            builder(TextureKind.RUSTED_IRON).addCylinder(cx + b * 0.42f, 0.64f + (fh - 0.64f) * 0.5f, cz, 0.032f, 0.025f, fh - 0.64f, sides = 6)
                        }
                        builder(TextureKind.RUSTED_IRON).addBox(cx, fh - 0.15f, cz, s, 0.08f, 0.10f)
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
                        }
                    }
                }
            }
        }

        // Crimson Velvet Carpet Runner in Main Corridor
        val (carpX, _) = ManorMap.tileCenter(10, 9)
        builder(TextureKind.CARPET_CRIMSON).addQuad(
            carpX - 0.90f, 0.015f, 13f * s, 0f, 4f,
            carpX + 0.90f, 0.015f, 13f * s, 1f, 4f,
            carpX + 0.90f, 0.015f, 7f * s, 1f, 0f,
            carpX - 0.90f, 0.015f, 7f * s, 0f, 0f,
            0f, 1f, 0f
        )

        // Carved Gothic Portraits with brass frames
        for (pxTile in listOf(9, 16)) {
            val (px, _) = ManorMap.tileCenter(pxTile, 7)
            builder(TextureKind.GOLD_BRASS).addBox(px, 1.85f, 7f * s + 0.03f, 1.14f, 1.44f, 0.06f, 0.5f, 0.5f)
            builder(TextureKind.GOTHIC_PORTRAIT).addBox(px, 1.85f, 7f * s + 0.06f, 0.96f, 1.26f, 0.04f, 1f, 1f)
        }

        // Cell Iron Bunk Bed in Starting Cell (1, 19)
        val (bedX, bedZ) = ManorMap.tileCenter(1, 19)
        builder(TextureKind.RUSTED_IRON).addBox(bedX - 0.35f, 0.34f, bedZ, 1.15f, 0.07f, 1.85f)
        for (bx in listOf(-0.85f, 0.15f)) {
            for (bz in listOf(-0.85f, 0.85f)) {
                builder(TextureKind.RUSTED_IRON).addCylinder(bedX + bx, 0.35f, bedZ + bz, 0.04f, 0.04f, 0.70f, sides = 8)
            }
        }
        builder(TextureKind.FABRIC_LINEN).addBox(bedX - 0.35f, 0.44f, bedZ, 1.02f, 0.15f, 1.72f)
        builder(TextureKind.FABRIC_LINEN).addBox(bedX - 0.35f, 0.55f, bedZ - 0.62f, 0.72f, 0.10f, 0.36f)

        // Gnarled Dead Trees in Backyard Garden
        for ((tx, tz) in listOf(1 to 4, 20 to 2)) {
            val (wx, wz) = ManorMap.tileCenter(tx, tz)
            builder(TextureKind.DEAD_BARK).addCylinder(wx, 1.45f, wz, 0.30f, 0.11f, 2.9f, sides = 8)
            builder(TextureKind.DEAD_BARK).addCylinder(wx + 0.35f, 2.35f, wz + 0.12f, 0.09f, 0.03f, 1.15f, sides = 6)
            builder(TextureKind.DEAD_BARK).addCylinder(wx - 0.32f, 2.10f, wz - 0.15f, 0.08f, 0.025f, 0.95f, sides = 6)
        }

        // Wall Torch Sconces
        for (tl in ManorMap.TORCH_LIGHTS) {
            builder(TextureKind.RUSTED_IRON).addCylinder(tl.x, tl.y - 0.10f, tl.z, 0.045f, 0.06f, 0.36f, sides = 8)
            builder(TextureKind.GOLD_BRASS).addCylinder(tl.x, tl.y + 0.05f, tl.z, 0.05f, 0.11f, 0.10f, sides = 8)
        }

        // Cohesive Furniture (Tables + Chairs, Stove, Crates, Shelves, Bookshelves, Pedestal, Tombstones, Station Bench)
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(5, 20).first, ManorMap.tileCenter(5, 20).second, 0.92f, 0.72f, 0.72f, addChair = false)
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(2, 8).first, ManorMap.tileCenter(2, 8).second, 1.32f, 0.84f, 0.82f, addChair = true)
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(5, 11).first, ManorMap.tileCenter(5, 11).second, 1.24f, 0.84f, 0.82f, addChair = false)
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(19, 8).first, ManorMap.tileCenter(19, 8).second, 1.22f, 0.84f, 0.82f, addChair = true)

        val (stX, stZ) = ManorMap.tileCenter(1, 8)
        builder(TextureKind.RUSTED_IRON).addFrustumBox(stX - 0.55f, 0.55f, stZ, 0.82f, 1.16f, 0.76f, 1.08f, 1.10f)
        builder(TextureKind.RUSTED_IRON).addCylinder(stX - 0.65f, 2.05f, stZ - 0.25f, 0.14f, 0.14f, 2.1f, sides = 10)
        builder(TextureKind.GOLD_BRASS).addCylinder(stX - 0.45f, 1.22f, stZ + 0.18f, 0.18f, 0.20f, 0.26f, sides = 10)

        for ((ctx, ctz) in listOf(18 to 15, 19 to 19)) {
            val (crx, crz) = ManorMap.tileCenter(ctx, ctz)
            builder(TextureKind.DARK_WOOD).addBox(crx, 0.40f, crz, 0.94f, 0.80f, 0.94f, 1f, 1f)
            builder(TextureKind.RUSTED_IRON).addBox(crx, 0.40f, crz, 0.98f, 0.12f, 0.98f, 1f, 0.2f)
            builder(TextureKind.RUSTED_IRON).addBox(crx, 0.76f, crz, 0.98f, 0.08f, 0.98f, 1f, 0.2f)
        }
        val (shx, shz) = ManorMap.tileCenter(20, 18)
        builder(TextureKind.DARK_WOOD).addBox(shx + 0.45f, 1.10f, shz, 0.70f, 2.20f, 1.50f, 1f, 1.5f)
        val (bkx, bkz) = ManorMap.tileCenter(20, 11)
        builder(TextureKind.DARK_WOOD).addBox(bkx + 0.46f, 1.18f, bkz, 0.66f, 2.36f, 1.36f, 1f, 1.5f)
        builder(TextureKind.BOOKSHELF).addBox(bkx + 0.12f, 1.18f, bkz, 0.06f, 2.18f, 1.24f, 1.2f, 2f)

        val (pedX, pedZ) = ManorMap.tileCenter(2, 2)
        builder(TextureKind.STONE_WALL).addFrustumBox(pedX, 0.16f, pedZ, 0.94f, 0.94f, 0.74f, 0.74f, 0.32f, uScale = 0.8f, vScale = 0.3f)
        builder(TextureKind.STONE_WALL).addCylinder(pedX, 0.58f, pedZ, 0.28f, 0.24f, 0.62f, sides = 10)
        builder(TextureKind.STONE_WALL).addBox(pedX, 0.89f, pedZ, 0.72f, 0.12f, 0.72f, 0.6f, 0.2f)
        for ((ttx, ttz) in listOf(16 to 4, 6 to 4)) {
            val (tbx, tbz) = ManorMap.tileCenter(ttx, ttz)
            builder(TextureKind.STONE_WALL).addBox(tbx, 0.14f, tbz, 0.92f, 0.28f, 0.54f, 0.8f, 0.3f)
            builder(TextureKind.STONE_WALL).addFrustumBox(tbx, 0.72f, tbz, 0.68f, 0.28f, 0.56f, 0.24f, 0.96f, uScale = 0.7f, vScale = 1f)
            builder(TextureKind.STONE_WALL).addBox(tbx, 1.26f, tbz, 0.22f, 0.38f, 0.22f, 0.3f, 0.4f)
            builder(TextureKind.STONE_WALL).addBox(tbx, 1.28f, tbz, 0.48f, 0.14f, 0.22f, 0.4f, 0.2f)
        }
        addDetailedTableWithChair(builder(TextureKind.DARK_WOOD), ManorMap.tileCenter(15, 24).first, ManorMap.tileCenter(15, 24).second, 1.42f, 0.58f, 0.70f, addChair = false)

        staticBatches.clear()
        for ((kind, b) in builders) {
            staticBatches[kind] = b.build()
        }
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

        setSpecPower(if (isIron) 0.60f else 0.28f)
        stack.loadIdentity()
        stack.translate(cx, 0f, cz)
        if (door.isVerticalAxis) stack.rotateY(-90f)

        // 1. Fixed outer jamb frame
        draw(if (isIron) ironGateFrameMesh else woodDoorFrameMesh, if (isIron) TextureKind.RUSTED_IRON else TextureKind.DARK_WOOD)

        // 2. Hinged swinging door leaf + attached handles
        stack.push()
        stack.translate(-ManorMap.TILE_SIZE * 0.5f, 0f, 0f)
        stack.rotateY(-angleDeg)
        if (isIron) {
            draw(ironGateBarsMesh, TextureKind.RUSTED_IRON, redTint, 1f, 1f)
        } else {
            draw(woodDoorSlabMesh, TextureKind.ORNATE_DOOR, redTint, 1f, 1f)
            setSpecPower(0.68f)
            draw(woodDoorKnobsMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        }
        stack.pop()
        setSpecPower(0.25f)
    }

    fun drawHidingWardrobe(spot: HidingSpot) {
        val yawDeg = Math.toDegrees(-spot.lookYaw.toDouble()).toFloat()
        val swingDeg = spot.doorOpenProgress * 78f

        stack.loadIdentity()
        stack.translate(spot.worldX, 0f, spot.worldZ)
        stack.rotateY(yawDeg)

        draw(wardrobeBodyMesh, TextureKind.DARK_WOOD, 0.96f, 0.94f, 0.92f)

        // Front-left hinge at (-0.40, 1.14, -0.45) swinging outward toward -Z
        stack.push()
        stack.translate(-0.40f, 1.14f, -0.45f)
        stack.rotateY(-swingDeg)
        draw(wardrobeDoorMesh, TextureKind.ORNATE_DOOR)
        setSpecPower(0.68f)
        draw(wardrobeHandleMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        setSpecPower(0.25f)
        stack.pop()
    }

    fun drawInteractiveFurniture(furn: InteractiveFurniture, timeSec: Float) {
        val yawDeg = Math.toDegrees(-furn.facingYaw.toDouble()).toFloat()
        stack.loadIdentity()
        stack.translate(furn.worldX, furn.worldY, furn.worldZ)
        stack.rotateY(yawDeg)

        when (furn.kind) {
            FurnitureKind.CABINET -> {
                draw(cabinetBodyMesh, TextureKind.DARK_WOOD)
                stack.push()
                stack.translate(-0.38f, 0f, -0.31f)
                stack.rotateY(-furn.openProgress * 82f)
                draw(cabinetDoorMesh, TextureKind.ORNATE_DOOR, 1.1f, 1.05f, 1f)
                setSpecPower(0.65f)
                draw(cabinetKnobMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
                setSpecPower(0.25f)
                stack.pop()
            }
            FurnitureKind.DRAWER -> {
                stack.push()
                stack.translate(0f, 0f, -furn.openProgress * 0.42f)
                draw(drawerBoxMesh, TextureKind.ORNATE_DOOR, 1.12f, 1.08f, 1f)
                setSpecPower(0.65f)
                draw(drawerKnobMesh, TextureKind.GOLD_BRASS, 1.25f, 1.2f, 1f)
                setSpecPower(0.25f)
                stack.pop()
            }
            FurnitureKind.CHEST -> {
                draw(chestBodyMesh, TextureKind.DARK_WOOD, 0.95f, 0.95f, 0.95f)
                setSpecPower(0.55f)
                draw(chestIronBandsMesh, TextureKind.RUSTED_IRON, 1.1f, 1.1f, 1.1f)
                draw(chestLockMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
                // Hinged lid at back (+Z=0.32, Y=0.23) rotating upward (+rotateX)!
                stack.push()
                stack.translate(0f, 0.23f, 0.32f)
                stack.rotateX(furn.openProgress * 76f)
                draw(chestLidMesh, TextureKind.RUSTED_IRON, 1.08f, 1.08f, 1.08f)
                stack.pop()
                setSpecPower(0.25f)
            }
            FurnitureKind.GRAMOPHONE -> {
                draw(gramBaseMesh, TextureKind.ORNATE_DOOR)
                stack.push()
                stack.translate(0f, 0.20f, 0f)
                if (furn.isOpen) stack.rotateY(timeSec * 180f)
                draw(gramPlatterMesh, TextureKind.VAMPIRE_COAT)
                stack.pop()
                setSpecPower(0.75f)
                draw(gramBrassMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1.05f)
                stack.push()
                stack.translate(0f, 0.34f, 0.18f)
                draw(gramHornMesh, TextureKind.GOLD_BRASS, 1.22f, 1.20f, 1.02f)
                stack.pop()
                setSpecPower(0.25f)
            }
            FurnitureKind.NOTE -> {
                // Grounded standing podium so note sits cleanly at floor level
                stack.loadIdentity()
                stack.translate(furn.worldX, 0.65f, furn.worldZ)
                stack.rotateY(yawDeg)
                draw(noteStandMesh, TextureKind.DARK_WOOD)
                stack.push()
                stack.rotateX(-18f)
                draw(notePaperMesh, TextureKind.FABRIC_LINEN, 1.15f, 1.12f, 1.05f)
                draw(noteSealMesh, TextureKind.ITEM_RED, 1.2f, 0.95f, 0.95f)
                stack.pop()
            }
        }
    }

    fun drawPuzzleObjects(puzzle: PuzzleProgress, timeSec: Float) {
        val (px, pz) = ManorMap.ELECTRICAL_PANEL_POS
        drawScaled(unitBoxMesh, px, 1.45f, pz, 0.72f, 0.88f, 0.18f, 0f, TextureKind.PANEL_METAL)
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

        val (mx, mz) = ManorMap.GATE_MECHANISM_POS
        drawScaled(unitBoxMesh, mx, 1.15f, mz, 0.42f, 0.56f, 0.30f, 0f, TextureKind.RUSTED_IRON)
        drawScaled(cylMesh, mx, 1.25f, mz + 0.16f, 0.26f, 0.06f, 0.26f, 0f, TextureKind.GOLD_BRASS, 1.1f, 1.1f, 1f)
        if (puzzle.leverInstalled) {
            val tilt = if (puzzle.backGateUnlocked) -0.45f else 0.45f
            drawScaled(cylMesh, mx, 1.42f, mz + 0.18f, 0.05f, 0.54f, 0.05f, tilt, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1.2f)
        }
    }

    fun drawFloorTraps(traps: List<NoiseFloorTrap>, timeSec: Float) {
        for (trap in traps) {
            when (trap.kind) {
                FloorTrapKind.CREAKY_PLANKS -> {
                    setSpecPower(0.25f)
                    for (b in -2..2) {
                        val tilt = if (b % 2 == 0) 0.09f else -0.07f
                        val h = 0.036f + if (b == 0) 0.015f else 0f
                        drawScaled(unitBoxMesh, trap.x, h, trap.z + b * 0.26f, 1.48f, 0.045f, 0.18f, tilt, TextureKind.ORNATE_DOOR, 1.2f, 0.92f, 0.65f)
                    }
                    drawScaled(sphereMesh, trap.x - 0.55f, 0.06f, trap.z, 0.03f, 0.02f, 0.03f, 0f, TextureKind.RUSTED_IRON, 1.2f, 1.2f, 1.2f)
                    drawScaled(sphereMesh, trap.x + 0.55f, 0.06f, trap.z, 0.03f, 0.02f, 0.03f, 0f, TextureKind.RUSTED_IRON, 1.2f, 1.2f, 1.2f)
                }
                FloorTrapKind.BROKEN_GLASS -> {
                    setSpecPower(0.95f)
                    val glint = 1.15f + sin(timeSec * 3.5f + trap.x) * 0.22f
                    for (i in 0..6) {
                        val a = i * 0.92f
                        val r = 0.18f + (i % 3) * 0.22f
                        drawScaled(coneMesh, trap.x + cos(a) * r, 0.045f, trap.z + sin(a) * r, 0.14f, 0.07f, 0.09f, a, TextureKind.ITEM_CYAN, glint, glint * 1.1f, glint * 1.25f)
                    }
                    setSpecPower(0.25f)
                }
                FloorTrapKind.METAL_GRATE -> {
                    setSpecPower(0.72f)
                    drawScaled(unitBoxMesh, trap.x, 0.025f, trap.z, 1.56f, 0.035f, 1.56f, 0f, TextureKind.RUSTED_IRON, 1.1f, 0.95f, 0.9f)
                    for (s in -2..2) {
                        drawScaled(unitBoxMesh, trap.x + s * 0.28f, 0.052f, trap.z, 0.07f, 0.03f, 1.44f, 0f, TextureKind.PANEL_METAL, 1.25f, 1.2f, 1.2f)
                    }
                    setSpecPower(0.25f)
                }
            }
        }
    }

    fun drawUndergroundTrainAndConsole(puzzle: PuzzleProgress, timeSec: Float) {
        val (tx, tz) = ManorMap.tileCenter(10, 26)
        for (tieX in -12..12) {
            drawScaled(unitBoxMesh, tx + tieX * 1.1f, 0.03f, tz, 0.24f, 0.06f, 1.9f, 0f, TextureKind.DARK_WOOD, 0.9f, 0.9f, 0.9f)
        }
        drawScaled(unitBoxMesh, tx, 0.09f, tz - 0.72f, 28f, 0.09f, 0.12f, 0f, TextureKind.RUSTED_IRON, 1.1f, 1.1f, 1.15f)
        drawScaled(unitBoxMesh, tx, 0.09f, tz + 0.72f, 28f, 0.09f, 0.12f, 0f, TextureKind.RUSTED_IRON, 1.1f, 1.1f, 1.15f)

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
        drawScaled(unitBoxMesh, cx, 0.65f, cz, 0.78f, 1.30f, 0.56f, 0f, TextureKind.PANEL_METAL)
        drawScaled(cylMesh, cx + 0.18f, 1.34f, cz, 0.04f, 0.24f, 0.04f, 0f, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1f)
        setUnlit(true)
        drawScaled(sphereMesh, cx - 0.12f, 1.38f, cz, 0.10f, 0.10f, 0.10f, 0f, if (puzzle.powerRestored) TextureKind.ITEM_CYAN else TextureKind.ITEM_RED, 1.4f, 1.4f, 1.4f)
        setUnlit(false)
    }

    fun drawThrownProjectile(proj: ThrownProjectile, timeSec: Float) {
        val t = proj.progress.coerceIn(0f, 1f)
        val px = proj.startX + (proj.targetX - proj.startX) * t
        val pz = proj.startZ + (proj.targetZ - proj.startZ) * t
        val py = proj.startY + (proj.targetY - proj.startY) * t + sin(t * PI.toFloat()) * 0.78f
        if (proj.itemId != null) {
            drawWorldItem(WorldItem(proj.id, proj.itemId, px, py, pz, "", collected = false, revealed = true), timeSec * 3.5f)
        } else {
            drawScaled(sphereMesh, px, py, pz, 0.09f, 0.08f, 0.09f, timeSec * 14f, TextureKind.STONE_WALL, 1.3f, 1.25f, 1.2f)
        }
    }

    fun drawWorldItem(item: WorldItem, timeSec: Float) {
        val bob = sin(timeSec * 2.8f + item.worldX) * 0.045f
        val spinDeg = Math.toDegrees((timeSec * 1.6f).toDouble()).toFloat()
        val y = item.worldY + bob

        setSpecPower(0.65f)
        stack.loadIdentity()
        stack.translate(item.worldX, y, item.worldZ)
        stack.rotateY(spinDeg)

        when (item.itemId) {
            ItemId.CELL_KEY, ItemId.STORAGE_KEY, ItemId.GATE_KEY, ItemId.TUNNEL_KEY, ItemId.TRAIN_KEY -> {
                val tex = if (item.itemId == ItemId.TUNNEL_KEY || item.itemId == ItemId.TRAIN_KEY) TextureKind.ITEM_CYAN else TextureKind.GOLD_BRASS
                draw(keyBowShaftMesh, tex, 1.2f, 1.2f, 1.0f)
            }
            ItemId.FLASHLIGHT -> {
                drawScaledLocal(cylMesh, 0f, 0f, 0f, 0.07f, 0.28f, 0.07f, TextureKind.PANEL_METAL, 1.1f, 1.1f, 1.2f)
                drawScaledLocal(coneMesh, 0f, 0.16f, 0f, 0.11f, 0.10f, 0.11f, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1.2f)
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
                setUnlit(true)
                drawScaledLocal(cylMesh, 0f, 0f, 0f, 0.08f, 0.22f, 0.08f, TextureKind.ITEM_CYAN, 1.2f, 1.4f, 1.4f)
                setUnlit(false)
            }
            ItemId.METAL_LEVER -> {
                drawScaledLocal(cylMesh, 0f, 0f, 0f, 0.045f, 0.44f, 0.045f, TextureKind.RUSTED_IRON, 1.3f, 1.3f, 1.3f)
                drawScaledLocal(cylMesh, 0f, 0.20f, 0f, 0.075f, 0.12f, 0.075f, TextureKind.ITEM_RED, 1.2f, 1f, 1f)
            }
            ItemId.BATTERY, ItemId.SPARE_BATTERY -> {
                drawScaledLocal(cylMesh, 0f, 0f, 0f, 0.09f, 0.22f, 0.09f, TextureKind.ITEM_CYAN, 1.2f, 1.3f, 1.3f)
                drawScaledLocal(cylMesh, 0f, 0.12f, 0f, 0.04f, 0.04f, 0.04f, TextureKind.GOLD_BRASS, 1.3f, 1.3f, 1.3f)
            }
        }
        setSpecPower(0.25f)
    }

    fun drawTorchFlamesAndMoon(isGardenOrIntro: Boolean, timeSec: Float) {
        setUnlit(true)
        for ((idx, tLight) in ManorMap.TORCH_LIGHTS.withIndex()) {
            val s = 0.15f + sin(timeSec * 12f + idx) * 0.025f
            drawScaled(coneMesh, tLight.x, tLight.y + 0.17f, tLight.z, s, 0.28f, s, timeSec * 2f, TextureKind.TORCH_FLAME, 1.25f, 1.15f, 1.0f)
            drawScaled(sphereMesh, tLight.x, tLight.y + 0.08f, tLight.z, 0.09f, 0.09f, 0.09f, 0f, TextureKind.TORCH_FLAME, 1.3f, 1.2f, 0.95f)
        }
        if (isGardenOrIntro) {
            drawScaled(sphereMesh, 24f, 15f, -16f, 2.4f, 2.4f, 2.4f, 0f, TextureKind.BONE, 1.35f, 1.38f, 1.55f)
        }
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
        stack.scale(2.2f / ManorMap.TILE_SIZE, 2.95f / 2.55f, 1.4f)
        draw(woodDoorSlabMesh, TextureKind.ORNATE_DOOR)

        stack.loadIdentity()
        stack.translate(-1.1f, 0f, -2.5f)
        stack.rotateY(-innerDoorSlam * 85f)
        stack.scale(2.2f / ManorMap.TILE_SIZE, 2.95f / 2.55f, 1.4f)
        draw(woodDoorSlabMesh, TextureKind.ORNATE_DOOR)

        // Delivery Parcel held in courier's arms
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
