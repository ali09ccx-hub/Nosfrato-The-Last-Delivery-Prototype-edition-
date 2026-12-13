package com.example.game.render

import android.opengl.Matrix
import com.example.game.model.DecorKind
import com.example.game.model.DecorProp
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
import kotlin.math.abs
import kotlin.math.sin

/**
 * 60 FPS Hardware-VBO World & Prop Renderer for NOSFERATO: LAST DELIVERY — ALPHA 1.
 * Features:
 * - 8 distinct architectural wall styles (Dungeon Prison, Victorian Wainscot Wallpaper, Royal Gold-Crimson,
 *   Library Mahogany, Vintage Ceramic Tile, Cellar Stone, Mine Rock, Clinical Lab Tile)
 * - Airtight full-thickness door jamb walls & carved lintel frames on EVERY door (zero gaps!)
 * - Realistic furniture proportions (waist-low 0.72m dressers, outward-opening cabinets & safes,
 *   iron-banded chests, gothic armoires) with safe non-aliased matrix transforms
 * - Per-floor static GPU VBO batching (~14 draw calls total per floor for locked 60 FPS!)
 */
class WorldPropRenderer(
    private val drawCallback: (Mesh, TextureKind, FloatArray, Float, Float, Float) -> Unit,
    private val drawAlphaCallback: (Mesh, TextureKind, FloatArray, Float, Float, Float, Float) -> Unit,
    private val setUnlit: (Boolean) -> Unit,
    private val setSpecPower: (Float) -> Unit
) {
    private val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val mMat = FloatArray(16)
    private val tmpMat = FloatArray(16)
    private val subMat = FloatArray(16)

    // Per-floor baked static geometry (1 VBO per TextureKind per floor!)
    private val floorStaticBatches: Array<Map<TextureKind, Mesh>> = Array(ManorMap.FLOOR_COUNT) { emptyMap() }

    // Reusable dynamic GPU VBO primitives
    private lateinit var unitCube: Mesh
    private lateinit var unitCylinder: Mesh
    private lateinit var skyDome: Mesh
    private lateinit var skyCloudDome: Mesh
    private lateinit var moonQuad: Mesh
    private lateinit var doorWoodLeaf: Mesh
    private lateinit var doorIronLeaf: Mesh
    private lateinit var wardrobeMesh: Mesh
    private lateinit var wardrobeTrimMesh: Mesh
    private lateinit var drawerCabinetShell: Mesh
    private lateinit var drawerTrayMesh: Mesh
    private lateinit var drawerBrassKnob: Mesh
    private lateinit var cabinetShell: Mesh
    private lateinit var cabinetDoorLeaf: Mesh
    private lateinit var cabinetDoorKnob: Mesh
    private lateinit var chestBaseMesh: Mesh
    private lateinit var chestLidMesh: Mesh
    private lateinit var safeBodyMesh: Mesh
    private lateinit var safeDoorMesh: Mesh
    private lateinit var safeDialMesh: Mesh
    private lateinit var minecartMesh: Mesh
    private lateinit var alpha2SignMesh: Mesh
    private lateinit var torchFlameQuad: Mesh

    fun buildAllMeshes() {
        val c = MeshBuilder(); c.addBox(0f, 0f, 0f, 1f, 1f, 1f); unitCube = c.build()
        val cy = MeshBuilder(); cy.addCylinder(0f, 0f, 0f, 0.5f, 0.5f, 1f, 10); unitCylinder = cy.build()

        // Ultra-realistic full-moon night skybox dome + drifting volumetric cloud dome
        val sd = MeshBuilder(); sd.addInvertedSkyDome(86f, 12, 24); skyDome = sd.build()
        val scd = MeshBuilder(); scd.addInvertedSkyDome(74f, 8, 18); skyCloudDome = scd.build()
        val mq = MeshBuilder()
        mq.addSimpleQuad(
            -5.5f, -5.5f, 0f, 5.5f, -5.5f, 0f,
            5.5f, 5.5f, 0f, -5.5f, 5.5f, 0f,
            0f, 0f, 1f, 1f, 1f
        )
        moonQuad = mq.build()

        // Detailed Wooden Palace Door Leaf (hinge at X=0, extends to +DOOR_LEAF_WIDTH)
        val dw = MeshBuilder()
        val w = ManorMap.DOOR_LEAF_WIDTH
        val h = ManorMap.DOOR_HEIGHT
        dw.addBox(w * 0.5f, h * 0.5f, 0f, w, h, 0.10f)
        // Recessed decorative panel rails & stiles
        dw.addBox(w * 0.5f, h * 0.72f, 0.056f, w * 0.72f, h * 0.34f, 0.02f)
        dw.addBox(w * 0.5f, h * 0.72f, -0.056f, w * 0.72f, h * 0.34f, 0.02f)
        dw.addBox(w * 0.5f, h * 0.28f, 0.056f, w * 0.72f, h * 0.32f, 0.02f)
        dw.addBox(w * 0.5f, h * 0.28f, -0.056f, w * 0.72f, h * 0.32f, 0.02f)
        // Front & back brass door handles
        dw.addBox(w - 0.14f, 1.06f, 0.09f, 0.11f, 0.05f, 0.08f)
        dw.addBox(w - 0.14f, 1.06f, -0.09f, 0.11f, 0.05f, 0.08f)
        doorWoodLeaf = dw.build()

        // Heavy Iron Barred Cell / Gate Door Leaf (hinge at X=0, extends to +DOOR_LEAF_WIDTH)
        val di = MeshBuilder()
        di.addBox(w * 0.5f, 0.10f, 0f, w, 0.20f, 0.10f)
        di.addBox(w * 0.5f, h - 0.09f, 0f, w, 0.18f, 0.10f)
        di.addBox(w * 0.5f, h * 0.50f, 0f, w, 0.12f, 0.09f)
        // Lockplate box on latch edge
        di.addBox(w - 0.16f, h * 0.46f, 0f, 0.24f, 0.30f, 0.11f)
        // Side vertical frame rails
        di.addBox(0.05f, h * 0.5f, 0f, 0.10f, h, 0.10f)
        di.addBox(w - 0.05f, h * 0.5f, 0f, 0.10f, h, 0.10f)
        // Round prison bars
        for (i in 1..6) {
            val bx = 0.08f + i * ((w - 0.16f) / 7f)
            di.addCylinder(bx, h * 0.5f, 0f, 0.026f, 0.026f, h - 0.16f, 8)
        }
        doorIronLeaf = di.build()

        // Detailed Gothic Hiding Wardrobe (front faces +Z)
        val wm = MeshBuilder()
        // 4 corner feet
        for (fx in listOf(-0.48f, 0.48f)) {
            for (fz in listOf(-0.26f, 0.26f)) {
                wm.addBox(fx, 0.05f, fz, 0.10f, 0.10f, 0.10f)
            }
        }
        // Main armoire body
        wm.addBox(0f, 1.06f, 0f, 1.08f, 1.94f, 0.66f)
        // Stepped gothic crown molding
        wm.addBox(0f, 2.08f, 0.02f, 1.18f, 0.10f, 0.74f)
        wm.addBox(0f, 2.16f, 0.03f, 1.24f, 0.07f, 0.78f)
        // Raised double door panels on front (+Z)
        wm.addBox(-0.25f, 1.06f, 0.34f, 0.44f, 1.72f, 0.03f)
        wm.addBox(0.25f, 1.06f, 0.34f, 0.44f, 1.72f, 0.03f)
        wardrobeMesh = wm.build()

        val wt = MeshBuilder()
        // Dual brass handles & keyhole plate on front (+Z)
        wt.addBox(-0.07f, 1.05f, 0.37f, 0.035f, 0.16f, 0.04f)
        wt.addBox(0.07f, 1.05f, 0.37f, 0.035f, 0.16f, 0.04f)
        wardrobeTrimMesh = wt.build()

        // Realistic Waist-Low Gothic Dresser (0.72m total height so crouched player sees cleanly over it!)
        val dcs = MeshBuilder()
        // 4 carved corner legs
        for (fx in listOf(-0.34f, 0.34f)) {
            for (fz in listOf(-0.18f, 0.18f)) {
                dcs.addBox(fx, 0.045f, fz, 0.07f, 0.09f, 0.07f)
            }
        }
        // Lower closed drawer body (y: 0.09..0.38)
        dcs.addBox(0f, 0.235f, 0f, 0.78f, 0.29f, 0.44f)
        // Lower decorative drawer face on +Z
        dcs.addBox(0f, 0.235f, 0.228f, 0.68f, 0.21f, 0.02f)
        // Hollow upper drawer bay walls (y: 0.38..0.66)
        dcs.addBox(-0.36f, 0.52f, 0f, 0.06f, 0.28f, 0.44f)
        dcs.addBox(0.36f, 0.52f, 0f, 0.06f, 0.28f, 0.44f)
        dcs.addBox(0f, 0.52f, -0.19f, 0.72f, 0.28f, 0.06f)
        // Beveled overhanging oak tabletop + base plinth trim (y: 0.66..0.72)
        dcs.addBox(0f, 0.69f, 0f, 0.86f, 0.06f, 0.50f)
        dcs.addBox(0f, 0.39f, 0.21f, 0.78f, 0.028f, 0.04f)
        drawerCabinetShell = dcs.build()

        // Hollow Sliding Upper Drawer Tray (centered at local y=0 -> mounted at y=0.51m; slides outward +Z)
        val dtm = MeshBuilder()
        dtm.addBox(0f, -0.095f, 0f, 0.64f, 0.025f, 0.38f)  // Tray floor (world y = 0.425m)
        dtm.addBox(0f, 0f, 0.20f, 0.68f, 0.22f, 0.035f)    // Front face (+Z)
        dtm.addBox(0f, -0.01f, -0.18f, 0.64f, 0.18f, 0.025f) // Back wall
        dtm.addBox(-0.31f, -0.01f, 0f, 0.025f, 0.18f, 0.38f) // Left wall
        dtm.addBox(0.31f, -0.01f, 0f, 0.025f, 0.18f, 0.38f)  // Right wall
        drawerTrayMesh = dtm.build()

        // Brass drawer pull handles (for lower front & sliding upper tray)
        val dk = MeshBuilder()
        dk.addBox(0f, 0f, 0.23f, 0.14f, 0.032f, 0.045f)
        drawerBrassKnob = dk.build()

        // Refined Hollow Standing Cabinet (1.36m tall) + Outward-Swinging Door Leaf
        val cs = MeshBuilder()
        for (fx in listOf(-0.37f, 0.37f)) {
            for (fz in listOf(-0.19f, 0.19f)) {
                cs.addBox(fx, 0.045f, fz, 0.08f, 0.09f, 0.08f)
            }
        }
        cs.addBox(0f, 0.11f, 0f, 0.86f, 0.06f, 0.50f)    // Bottom floor plinth
        cs.addBox(0f, 1.33f, 0.01f, 0.92f, 0.07f, 0.54f) // Molded cornice top
        cs.addBox(0f, 1.38f, 0.02f, 0.96f, 0.04f, 0.56f) // Crown trim lip
        cs.addBox(-0.39f, 0.72f, 0f, 0.06f, 1.18f, 0.48f) // Left side
        cs.addBox(0.39f, 0.72f, 0f, 0.06f, 1.18f, 0.48f)  // Right side
        cs.addBox(0f, 0.72f, -0.21f, 0.80f, 1.18f, 0.06f) // Back wall
        cs.addBox(0f, 0.68f, 0f, 0.74f, 0.04f, 0.42f)     // Interior shelf (world y = 0.70m)
        cabinetShell = cs.build()

        // Cabinet door leaf hinged at x=0 (left edge) extending to +0.76m, swings OUTWARD (+Z) via negative Y angle!
        val cdl = MeshBuilder()
        cdl.addBox(0.38f, 0.72f, 0f, 0.76f, 1.16f, 0.04f)
        cdl.addBox(0.38f, 0.72f, 0.025f, 0.60f, 0.96f, 0.02f) // Raised gothic panel on front
        cabinetDoorLeaf = cdl.build()

        val cdk = MeshBuilder()
        cdk.addBox(0.67f, 0.72f, 0.048f, 0.036f, 0.14f, 0.042f) // Brass vertical pull on right front
        cabinetDoorKnob = cdk.build()

        // Hollow Iron-Banded Chest (0.86m x 0.46m x 0.50m) + Upward-Opening Lid
        val cb = MeshBuilder()
        cb.addBox(0f, 0.04f, 0f, 0.86f, 0.08f, 0.50f)
        cb.addBox(-0.40f, 0.22f, 0f, 0.06f, 0.30f, 0.48f)
        cb.addBox(0.40f, 0.22f, 0f, 0.06f, 0.30f, 0.48f)
        cb.addBox(0f, 0.22f, -0.22f, 0.80f, 0.30f, 0.06f)
        cb.addBox(0f, 0.22f, 0.22f, 0.80f, 0.30f, 0.06f)
        chestBaseMesh = cb.build()

        // Lid pivoted at back hinge (y=0, z=0) extending forward +Z to +0.50m
        val cl = MeshBuilder()
        cl.addBox(0f, 0.055f, 0.25f, 0.88f, 0.11f, 0.52f)
        cl.addBox(0f, 0.115f, 0.25f, 0.82f, 0.04f, 0.40f) // Arched lid crown
        chestLidMesh = cl.build()

        // Heavy Riveted Steel Office Safe (0.86m x 1.06m x 0.64m) + Outward-Swinging Door + Brass Dial
        val sb = MeshBuilder()
        sb.addBox(0f, 0.06f, 0f, 0.86f, 0.12f, 0.64f)
        sb.addBox(0f, 1.00f, 0f, 0.86f, 0.12f, 0.64f)
        sb.addBox(-0.38f, 0.53f, 0f, 0.10f, 0.86f, 0.62f)
        sb.addBox(0.38f, 0.53f, 0f, 0.10f, 0.86f, 0.62f)
        sb.addBox(0f, 0.53f, -0.27f, 0.76f, 0.86f, 0.10f)
        sb.addBox(0f, 0.58f, 0f, 0.68f, 0.045f, 0.50f) // Interior shelf (top at y=0.60m)
        safeBodyMesh = sb.build()

        // Safe door hinged at x=0 extending to +0.72m, swings OUTWARD (+Z) via negative Y angle!
        val sdr = MeshBuilder()
        sdr.addBox(0.36f, 0.53f, 0f, 0.72f, 0.82f, 0.08f)
        sdr.addBox(0.36f, 0.53f, 0.045f, 0.58f, 0.68f, 0.02f)
        safeDoorMesh = sdr.build()

        val sdi = MeshBuilder()
        // Brass combination dial & spoked wheel handle on +Z face of safe door
        sdi.addBox(0.52f, 0.58f, 0.075f, 0.14f, 0.14f, 0.04f)
        sdi.addBox(0.52f, 0.42f, 0.08f, 0.18f, 0.035f, 0.035f)
        sdi.addBox(0.52f, 0.42f, 0.08f, 0.035f, 0.18f, 0.035f)
        safeDialMesh = sdi.build()

        // Heavy Iron Minecart on rails
        val mc = MeshBuilder()
        mc.addBox(0f, 0.26f, 0f, 1.24f, 0.14f, 1.62f)
        mc.addBox(-0.58f, 0.68f, 0f, 0.10f, 0.72f, 1.58f)
        mc.addBox(0.58f, 0.68f, 0f, 0.10f, 0.72f, 1.58f)
        mc.addBox(0f, 0.68f, -0.76f, 1.24f, 0.72f, 0.10f)
        mc.addBox(0f, 0.68f, 0.76f, 1.24f, 0.72f, 0.10f)
        // Reinforced corner ribs
        for (rx in listOf(-0.62f, 0.62f)) {
            for (rz in listOf(-0.45f, 0.45f)) {
                mc.addBox(rx, 0.68f, rz, 0.05f, 0.74f, 0.08f)
            }
        }
        // 4 flanged steel wheels
        for (wx in listOf(-0.54f, 0.54f)) {
            for (wz in listOf(-0.52f, 0.52f)) {
                mc.addBox(wx, 0.14f, wz, 0.12f, 0.26f, 0.26f)
            }
        }
        minecartMesh = mc.build()

        // Alpha 2 Wooden Signboard (crisp front +Z & back -Z quads)
        val sg = MeshBuilder()
        sg.addSimpleQuad(-0.78f, -0.52f, 0.045f, 0.78f, -0.52f, 0.045f, 0.78f, 0.52f, 0.045f, -0.78f, 0.52f, 0.045f, 0f, 0f, 1f, 1f, 1f)
        sg.addSimpleQuad(0.78f, -0.52f, -0.045f, -0.78f, -0.52f, -0.045f, -0.78f, 0.52f, -0.045f, 0.78f, 0.52f, -0.045f, 0f, 0f, -1f, 1f, 1f)
        alpha2SignMesh = sg.build()

        // Crossed torch flame quad
        val tf = MeshBuilder()
        tf.addSimpleQuad(-0.14f, 0f, 0f, 0.14f, 0f, 0f, 0.14f, 0.34f, 0f, -0.14f, 0.34f, 0f, 0f, 0f, 1f, 1f, 1f)
        tf.addSimpleQuad(0f, 0f, -0.14f, 0f, 0f, 0.14f, 0f, 0.34f, 0.14f, 0f, 0.34f, -0.14f, 1f, 0f, 0f, 1f, 1f)
        torchFlameQuad = tf.build()

        // Bake all 3 floors into super-fast GPU VBO static batches!
        for (floor in 0 until ManorMap.FLOOR_COUNT) {
            floorStaticBatches[floor] = bakeFloorStaticGeometry(floor)
        }
    }

    /**
     * Selects varied architectural wall textures per wing/room so the palace never looks monotonous!
     */
    private fun wallTextureFor(floor: Int, tx: Int, tz: Int): TextureKind = when (floor) {
        0 -> when {
            tx <= 11 && tz <= 8 -> TextureKind.MINE_ROCK
            tx >= 20 && tz <= 8 -> TextureKind.LAB_TILE
            tx <= 10 && tz >= 10 -> TextureKind.PRISON_WALL
            else -> TextureKind.STONE_WALL
        }
        1 -> when {
            (tx <= 8 || tx >= 22) && tz in 7..16 -> TextureKind.LIBRARY_WALL
            tx in 17..20 && tz >= 18 -> TextureKind.KITCHEN_WALL
            else -> TextureKind.PALACE_WALLPAPER
        }
        else -> when {
            tx <= 8 && tz in 11..17 -> TextureKind.KITCHEN_WALL
            else -> TextureKind.ROYAL_WALL
        }
    }

    private fun bakeFloorStaticGeometry(floor: Int): Map<TextureKind, Mesh> {
        val builders = mutableMapOf<TextureKind, MeshBuilder>()
        fun b(tex: TextureKind): MeshBuilder = builders.getOrPut(tex) { MeshBuilder() }

        val s = ManorMap.TILE_SIZE
        val baseY = ManorMap.floorBaseY(floor)
        val wallH = ManorMap.WALL_HEIGHT
        val doorH = ManorMap.DOOR_HEIGHT
        val doorW = ManorMap.DOOR_LEAF_WIDTH
        val grid = ManorMap.GRIDS[floor]
        val floorDoors = ManorMap.initialDoors().filter { it.floor == floor }

        for (tz in 0 until ManorMap.MAP_HEIGHT) {
            for (tx in 0 until ManorMap.MAP_WIDTH) {
                val ch = grid[tz][tx]
                val cx = (tx + 0.5f) * s
                val cz = (tz + 0.5f) * s
                val isGarden = floor == 1 && tz <= 6
                val isMine = floor == 0 && (ch == 'm' || ch == 'W' || ch == 'g')
                val isLab = floor == 0 && ch == 'l'

                if (ch == '#') {
                    // Hidden-face culled solid masonry wall with varied architectural styles!
                    val nSolid = ManorMap.tileAt(floor, tx, tz - 1) == '#'
                    val sSolid = ManorMap.tileAt(floor, tx, tz + 1) == '#'
                    val eSolid = ManorMap.tileAt(floor, tx + 1, tz) == '#'
                    val wSolid = ManorMap.tileAt(floor, tx - 1, tz) == '#'
                    val wallTex = wallTextureFor(floor, tx, tz)
                    b(wallTex).addCulledBox(
                        cx, baseY + wallH * 0.5f, cz, s, wallH, s,
                        posY = isGarden,
                        negY = false,
                        negZ = !nSolid,
                        posZ = !sSolid,
                        posX = !eSolid,
                        negX = !wSolid
                    )
                } else if (ch == 'F') {
                    // Garden iron perimeter fence + stone curb + ground grass
                    b(TextureKind.GARDEN_GRASS).addFloorQuad(cx, baseY, cz, s, s)
                    b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.24f, cz, s, 0.48f, 0.34f)
                    b(TextureKind.RUSTED_IRON).addBox(cx, baseY + ManorMap.FENCE_HEIGHT - 0.12f, cz, s, 0.14f, 0.14f)
                    b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 1.25f, cz, s, 0.10f, 0.10f)
                    for (p in -2..2) {
                        val px = if (tz == 0) cx + p * 0.46f else cx
                        val pz = if (tz == 0) cz else cz + p * 0.46f
                        b(TextureKind.RUSTED_IRON).addBox(px, baseY + ManorMap.FENCE_HEIGHT * 0.5f, pz, 0.08f, ManorMap.FENCE_HEIGHT, 0.08f)
                    }
                } else if (ch == 'X') {
                    // Permanently Blocked Alpha 2 Upper Staircase
                    b(TextureKind.WOOD_FLOOR).addFloorQuad(cx, baseY, cz, s, s)
                    b(TextureKind.CEILING_STONE).addCeilingQuad(cx, baseY + wallH, cz, s, s)
                    val stepIdx = (14 - tz).coerceIn(0, 2)
                    for (k in 0..3) {
                        val sy = baseY + (stepIdx * 4 + k + 1) * 0.24f
                        val sz = (tz + 1f - (k + 0.5f) * 0.25f) * s
                        b(TextureKind.DARK_WOOD).addBox(cx, sy - 0.12f, sz, s * 0.94f, 0.24f, s * 0.26f)
                    }
                    if (tz == 14) {
                        val frontZ = (tz + 0.96f) * s
                        b(TextureKind.BARREL_WOOD).addBox(cx, baseY + 0.82f, frontZ, s * 0.98f, 0.24f, 0.14f)
                        b(TextureKind.BARREL_WOOD).addBox(cx, baseY + 1.56f, frontZ, s * 0.98f, 0.24f, 0.14f)
                        b(TextureKind.BARREL_WOOD).addBox(cx, baseY + 2.26f, frontZ, s * 0.98f, 0.22f, 0.14f)
                        b(TextureKind.RUSTED_IRON).addBox(cx - 0.75f, baseY + 1.45f, frontZ + 0.04f, 0.14f, 2.8f, 0.14f)
                        b(TextureKind.RUSTED_IRON).addBox(cx + 0.75f, baseY + 1.45f, frontZ + 0.04f, 0.14f, 2.8f, 0.14f)
                    }
                } else {
                    // Walkable floor surface (skip flat floor on 'V' down-stair cutout)
                    if (ch != 'V') {
                        val floorTex = when {
                            ch == 'g' || ch == 'G' -> TextureKind.GARDEN_GRASS
                            isMine -> TextureKind.MINE_ROCK
                            isLab -> TextureKind.LAB_TILE
                            ch == 'k' -> TextureKind.KITCHEN_TILE
                            ch == ',' -> if (floor == 2 && tz == 10) TextureKind.CARPET_CRIMSON else TextureKind.WOOD_FLOOR
                            else -> TextureKind.BASEMENT_FLOOR
                        }
                        b(floorTex).addFloorQuad(cx, baseY, cz, s, s)
                    }

                    // Ceiling surface (open sky in Garden & outside Mine Canyon Exit; open ceiling above 'U' up-stairs!)
                    val openSky = isGarden || (floor == 0 && ch == 'g')
                    if (!openSky && ch != 'U') {
                        val ceilTex = if (isMine) TextureKind.MINE_ROCK else TextureKind.CEILING_STONE
                        b(ceilTex).addCeilingQuad(cx, baseY + wallH, cz, s, s)
                    }

                    // --- AIRTIGHT FULL-THICKNESS DOOR SURROUND WALLS + CARVED FRAME (ZERO GAPS!) ---
                    if (ch == 'D') {
                        val doorInfo = floorDoors.firstOrNull { it.gridX == tx && it.gridZ == tz }
                        val isVertical = doorInfo?.isVerticalAxis
                            ?: (ManorMap.tileAt(floor, tx, tz - 1) == '#' || ManorMap.tileAt(floor, tx, tz + 1) == '#')
                        val wallTex = wallTextureFor(floor, tx, tz)
                        val frameTex = if (doorInfo?.isIronBars == true) TextureKind.RUSTED_IRON else TextureKind.DARK_WOOD
                        val sideW = (s - doorW) * 0.5f // 0.51m solid wall wing on EACH side of door!
                        val wallThick = s - 0.006f     // Full tile wall thickness flush with neighboring '#' blocks!
                        val lintelH = wallH - doorH    // 1.10m solid wall header above door!

                        if (!isVertical) {
                            // Horizontal wall (East-West): left & right side walls + full-depth header lintel
                            val leftX = cx - s * 0.5f + sideW * 0.5f
                            val rightX = cx + s * 0.5f - sideW * 0.5f
                            b(wallTex).addBox(leftX, baseY + wallH * 0.5f, cz, sideW + 0.01f, wallH, wallThick, uScale = 0.25f)
                            b(wallTex).addBox(rightX, baseY + wallH * 0.5f, cz, sideW + 0.01f, wallH, wallThick, uScale = 0.25f)
                            if (lintelH > 0.05f) {
                                b(wallTex).addBox(cx, baseY + doorH + lintelH * 0.5f, cz, doorW + 0.02f, lintelH, wallThick, uScale = 0.6f, vScale = 0.35f)
                            }
                            // 3D Carved Doorframe Posts & Lintel Beam
                            val fDepth = wallThick * 0.30f
                            b(frameTex).addBox(cx - doorW * 0.5f - 0.045f, baseY + doorH * 0.5f, cz, 0.11f, doorH + 0.04f, fDepth)
                            b(frameTex).addBox(cx + doorW * 0.5f + 0.045f, baseY + doorH * 0.5f, cz, 0.11f, doorH + 0.04f, fDepth)
                            b(frameTex).addBox(cx, baseY + doorH + 0.055f, cz, doorW + 0.22f, 0.12f, fDepth + 0.04f)
                        } else {
                            // Vertical wall (North-South — e.g. Cell #1 & Cell #2 Doors!): north & south side walls + full-depth header lintel
                            val northZ = cz - s * 0.5f + sideW * 0.5f
                            val southZ = cz + s * 0.5f - sideW * 0.5f
                            b(wallTex).addBox(cx, baseY + wallH * 0.5f, northZ, wallThick, wallH, sideW + 0.01f, uScale = 0.25f)
                            b(wallTex).addBox(cx, baseY + wallH * 0.5f, southZ, wallThick, wallH, sideW + 0.01f, uScale = 0.25f)
                            if (lintelH > 0.05f) {
                                b(wallTex).addBox(cx, baseY + doorH + lintelH * 0.5f, cz, wallThick, lintelH, doorW + 0.02f, uScale = 0.6f, vScale = 0.35f)
                            }
                            // 3D Carved Doorframe Posts & Lintel Beam
                            val fDepth = wallThick * 0.30f
                            b(frameTex).addBox(cx, baseY + doorH * 0.5f, cz - doorW * 0.5f - 0.045f, fDepth, doorH + 0.04f, 0.11f)
                            b(frameTex).addBox(cx, baseY + doorH * 0.5f, cz + doorW * 0.5f + 0.045f, fDepth, doorH + 0.04f, 0.11f)
                            b(frameTex).addBox(cx, baseY + doorH + 0.055f, cz, fDepth + 0.04f, 0.12f, doorW + 0.22f)
                        }
                    }

                    // --- MOUNTAIN EXIT GATE STONE PILLARS & IRON ARCH ('G') ---
                    if (ch == 'G') {
                        val sideW = (s - doorW) * 0.5f
                        val pillarH = ManorMap.FENCE_HEIGHT + 0.65f
                        val leftX = cx - s * 0.5f + sideW * 0.5f
                        val rightX = cx + s * 0.5f - sideW * 0.5f
                        b(TextureKind.STONE_WALL).addBox(leftX, baseY + pillarH * 0.5f, cz, sideW + 0.04f, pillarH, 0.62f)
                        b(TextureKind.STONE_WALL).addBox(rightX, baseY + pillarH * 0.5f, cz, sideW + 0.04f, pillarH, 0.62f)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + doorH + 0.22f, cz, doorW + 0.50f, 0.22f, 0.26f)
                    }

                    // Mine Tunnel timber support frames + steel rails
                    if (isMine && ch == 'm') {
                        if (tz == 4 && tx in 2..10) {
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 0.03f, cz - 0.52f, s, 0.05f, 0.09f)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 0.03f, cz + 0.52f, s, 0.05f, 0.09f)
                            b(TextureKind.DARK_WOOD).addBox(cx - 0.6f, baseY + 0.015f, cz, 0.22f, 0.03f, 1.45f)
                            b(TextureKind.DARK_WOOD).addBox(cx + 0.6f, baseY + 0.015f, cz, 0.22f, 0.03f, 1.45f)
                        }
                        if (tx % 3 == 0 && (tz == 2 || tz == 5)) {
                            b(TextureKind.DARK_WOOD).addBox(cx, baseY + wallH - 0.22f, cz, 0.26f, 0.26f, s)
                        }
                    }
                }
            }
        }

        // --- REAL 3D WALKABLE STAIRCASES ---
        if (floor == 0) {
            bakeStaircase(
                b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS),
                minX = 14f * s, maxX = 16f * s, startZ = 16f * s, endZ = 13f * s,
                startY = 0f, endY = ManorMap.FLOOR_HEIGHT, steps = 16
            )
        }
        if (floor == 1) {
            bakeStaircase(
                b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS),
                minX = 14f * s, maxX = 16f * s, startZ = 18f * s, endZ = 21f * s,
                startY = ManorMap.FLOOR_HEIGHT, endY = ManorMap.FLOOR_HEIGHT * 2f, steps = 16
            )
            bakeGardenTreesAndMountains(b(TextureKind.DEAD_BARK), b(TextureKind.GARDEN_GRASS), b(TextureKind.MOUNTAIN_ROCK), baseY)
        }

        // --- FLOOR 2: 3 GRAND DINING TABLES WITH CANDELABRAS & CHAIRS ---
        for (dt in ManorMap.DINING_TABLES) {
            if (dt.floor == floor) {
                bakeDiningTable(b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS), dt, baseY)
            }
        }

        // --- FLOOR 1: TWO GIANT LIBRARIES BOOKSHELF ROWS ---
        for (sh in ManorMap.LIBRARY_SHELVES) {
            if (sh.floor == floor) {
                b(TextureKind.BOOKSHELF).addBox(sh.x, baseY + 1.48f, sh.z, sh.sx, 2.96f, sh.sz)
                b(TextureKind.DARK_WOOD).addBox(sh.x, baseY + 3.00f, sh.z, sh.sx + 0.14f, 0.10f, sh.sz + 0.10f)
                b(TextureKind.DARK_WOOD).addBox(sh.x, baseY + 0.06f, sh.z, sh.sx + 0.10f, 0.12f, sh.sz + 0.08f)
            }
        }

        // --- FLOOR 0: MAD SCIENTIST LAB TABLES & SPECIMEN JARS ---
        if (floor == 0) {
            val (lx1, lz1) = ManorMap.tileCenter(23, 2)
            val (lx2, lz2) = ManorMap.tileCenter(27, 5)
            b(TextureKind.DARK_WOOD).addBox(lx1, baseY + 0.82f, lz1, 2.2f, 0.10f, 1.0f)
            b(TextureKind.RUSTED_IRON).addBox(lx1 - 0.9f, baseY + 0.41f, lz1, 0.12f, 0.82f, 0.86f)
            b(TextureKind.RUSTED_IRON).addBox(lx1 + 0.9f, baseY + 0.41f, lz1, 0.12f, 0.82f, 0.86f)
            b(TextureKind.ITEM_CYAN).addCylinder(lx1 - 0.4f, baseY + 1.07f, lz1, 0.12f, 0.12f, 0.40f, 8)
            b(TextureKind.ITEM_CYAN).addCylinder(lx1 + 0.35f, baseY + 1.02f, lz1, 0.10f, 0.10f, 0.30f, 8)
            b(TextureKind.DARK_WOOD).addBox(lx2, baseY + 0.82f, lz2, 1.8f, 0.10f, 0.95f)
            b(TextureKind.RUSTED_IRON).addBox(lx2 - 0.7f, baseY + 0.41f, lz2, 0.12f, 0.82f, 0.80f)
            b(TextureKind.RUSTED_IRON).addBox(lx2 + 0.7f, baseY + 0.41f, lz2, 0.12f, 0.82f, 0.80f)
        }

        // --- FLOOR 2: ROYAL KITCHEN BUTCHER PREP TABLE (where Fat Cook chops & prepares food!) ---
        if (floor == 2) {
            val (ktx, ktz) = ManorMap.KITCHEN_TABLE_TILE
            val (kx, kz) = ManorMap.tileCenter(ktx, ktz)
            // Heavy oak butcher block table (1.05m x 0.86m x 1.85m)
            b(TextureKind.DARK_WOOD).addBox(kx, baseY + 0.84f, kz, 1.04f, 0.14f, 1.84f)
            for (lx in listOf(-0.42f, 0.42f)) {
                for (lz in listOf(-0.78f, 0.78f)) {
                    b(TextureKind.DARK_WOOD).addBox(kx + lx, baseY + 0.40f, kz + lz, 0.12f, 0.80f, 0.12f)
                }
            }
            // Pale wooden chopping board + food ingredients + copper pot
            b(TextureKind.BARREL_WOOD).addBox(kx + 0.12f, baseY + 0.93f, kz, 0.52f, 0.04f, 0.74f)
            b(TextureKind.ITEM_RED).addBox(kx + 0.14f, baseY + 0.98f, kz - 0.08f, 0.24f, 0.08f, 0.30f)
            b(TextureKind.GOLD_BRASS).addCylinder(kx - 0.12f, baseY + 1.04f, kz + 0.56f, 0.22f, 0.20f, 0.28f, 10)
            b(TextureKind.RUSTED_IRON).addCylinder(kx - 0.10f, baseY + 0.99f, kz - 0.58f, 0.18f, 0.18f, 0.16f, 8)
        }

        // --- CHANDELIERS & FLUSH WALL-MOUNTED TORCH SCONCES ---
        for (ch in ManorMap.CHANDELIERS) {
            if (ch.floor == floor) {
                val cy = baseY + wallH - 0.65f
                b(TextureKind.GOLD_BRASS).addCylinder(ch.x, baseY + wallH - 0.32f, ch.z, 0.04f, 0.04f, 0.64f, 8)
                b(TextureKind.GOLD_BRASS).addBox(ch.x, cy, ch.z, ch.radius * 1.4f, 0.09f, 0.14f)
                b(TextureKind.GOLD_BRASS).addBox(ch.x, cy, ch.z, 0.14f, 0.09f, ch.radius * 1.4f)
            }
        }
        for (t in ManorMap.TORCH_LIGHTS) {
            if (t.floor == floor && (t.wallDx != 0f || t.wallDz != 0f)) {
                // Wall mounting backplate + angled iron sconce bracket flush with wall!
                val plateX = t.x - t.wallDx * 0.12f
                val plateZ = t.z - t.wallDz * 0.12f
                b(TextureKind.RUSTED_IRON).addBox(plateX, t.y - 0.24f, plateZ, 0.16f, 0.34f, 0.16f)
                b(TextureKind.RUSTED_IRON).addCylinder(t.x, t.y - 0.16f, t.z, 0.035f, 0.07f, 0.34f, 8)
            }
        }

        // --- 50+ BAKED PALACE DECORATIVE FURNITURE PROPS (ZERO EXTRA DRAW CALLS -> 60 FPS!) ---
        for (dp in ManorMap.DECOR_PROPS) {
            if (dp.floor == floor) {
                bakeDecorProp(builders, dp, baseY)
            }
        }

        return builders.mapValues { (_, builder) -> builder.build() }
    }

    private fun bakeDecorProp(
        targetBuilders: MutableMap<TextureKind, MeshBuilder>,
        dp: DecorProp,
        baseY: Float
    ) {
        val local = mutableMapOf<TextureKind, MeshBuilder>()
        fun lb(tex: TextureKind): MeshBuilder = local.getOrPut(tex) { MeshBuilder() }

        when (dp.kind) {
            DecorKind.ROYAL_BED -> {
                // Opulent gothic four-poster canopy bed with crimson velvet blanket & linen pillows
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.22f, 0f, 1.48f, 0.26f, 1.88f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.78f, -0.90f, 1.54f, 1.18f, 0.12f) // Carved headboard
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.44f, 0.90f, 1.52f, 0.56f, 0.10f)  // Footboard
                for (px in listOf(-0.70f, 0.70f)) {
                    for (pz in listOf(-0.88f, 0.88f)) {
                        lb(TextureKind.DARK_WOOD).addCylinder(px, 1.06f, pz, 0.055f, 0.045f, 2.12f, 8)
                        lb(TextureKind.GOLD_BRASS).addSphere(px, 2.16f, pz, 0.07f, 0.07f, 0.07f, 4, 6)
                    }
                }
                // Canopy rails & draped crimson top
                lb(TextureKind.DARK_WOOD).addBox(0f, 2.04f, -0.88f, 1.44f, 0.08f, 0.08f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 2.04f, 0.88f, 1.44f, 0.08f, 0.08f)
                lb(TextureKind.DARK_WOOD).addBox(-0.70f, 2.04f, 0f, 0.08f, 0.08f, 1.80f)
                lb(TextureKind.DARK_WOOD).addBox(0.70f, 2.04f, 0f, 0.08f, 0.08f, 1.80f)
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 2.08f, 0f, 1.44f, 0.04f, 1.76f)
                // Mattress, velvet coverlet & twin pillows
                lb(TextureKind.FABRIC_LINEN).addBox(0f, 0.42f, 0f, 1.38f, 0.18f, 1.72f)
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 0.48f, 0.20f, 1.42f, 0.14f, 1.24f)
                lb(TextureKind.FABRIC_LINEN).addBox(-0.34f, 0.56f, -0.62f, 0.52f, 0.14f, 0.34f)
                lb(TextureKind.FABRIC_LINEN).addBox(0.34f, 0.56f, -0.62f, 0.52f, 0.14f, 0.34f)
            }
            DecorKind.PRISON_COT -> {
                // Rusted iron dungeon bunk cot with worn linen mattress & folded blanket
                for (px in listOf(-0.42f, 0.42f)) {
                    for (pz in listOf(-0.78f, 0.78f)) {
                        lb(TextureKind.RUSTED_IRON).addBox(px, 0.24f, pz, 0.06f, 0.48f, 0.06f)
                    }
                }
                lb(TextureKind.RUSTED_IRON).addBox(0f, 0.34f, 0f, 0.90f, 0.07f, 1.62f)
                lb(TextureKind.RUSTED_IRON).addBox(0f, 0.56f, -0.78f, 0.90f, 0.44f, 0.05f)
                lb(TextureKind.FABRIC_LINEN).addBox(0f, 0.44f, 0.02f, 0.82f, 0.14f, 1.50f)
                lb(TextureKind.SERVANT_GARB).addBox(0f, 0.52f, 0.26f, 0.84f, 0.06f, 0.86f)
                lb(TextureKind.FABRIC_LINEN).addBox(0f, 0.54f, -0.56f, 0.62f, 0.10f, 0.28f)
            }
            DecorKind.VELVET_SOFA -> {
                // Carved Victorian mahogany & crimson velvet 2-seater settee (front +Z)
                for (px in listOf(-0.68f, 0.68f)) {
                    for (pz in listOf(-0.28f, 0.28f)) {
                        lb(TextureKind.DARK_WOOD).addBox(px, 0.09f, pz, 0.08f, 0.18f, 0.08f)
                    }
                }
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.22f, 0f, 1.50f, 0.12f, 0.68f)
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 0.36f, 0.04f, 1.38f, 0.18f, 0.58f)
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 0.68f, -0.25f, 1.42f, 0.54f, 0.16f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.96f, -0.27f, 1.48f, 0.08f, 0.10f)
                lb(TextureKind.CARPET_CRIMSON).addBox(-0.70f, 0.52f, 0.02f, 0.16f, 0.34f, 0.64f)
                lb(TextureKind.CARPET_CRIMSON).addBox(0.70f, 0.52f, 0.02f, 0.16f, 0.34f, 0.64f)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 0.98f, -0.24f, 0.36f, 0.06f, 0.05f)
            }
            DecorKind.ARMCHAIR -> {
                // Plush gothic reading armchair (front +Z)
                for (px in listOf(-0.30f, 0.30f)) {
                    for (pz in listOf(-0.26f, 0.26f)) {
                        lb(TextureKind.DARK_WOOD).addBox(px, 0.09f, pz, 0.07f, 0.18f, 0.07f)
                    }
                }
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.22f, 0f, 0.72f, 0.10f, 0.66f)
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 0.35f, 0.04f, 0.62f, 0.18f, 0.56f)
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 0.66f, -0.24f, 0.66f, 0.52f, 0.14f)
                lb(TextureKind.DARK_WOOD).addBox(-0.34f, 0.50f, 0.02f, 0.10f, 0.32f, 0.60f)
                lb(TextureKind.DARK_WOOD).addBox(0.34f, 0.50f, 0.02f, 0.10f, 0.32f, 0.60f)
            }
            DecorKind.SIDE_TABLE -> {
                // Carved round/square mahogany accent table with brass candle holder
                lb(TextureKind.DARK_WOOD).addCylinder(0f, 0.34f, 0f, 0.08f, 0.06f, 0.66f, 8)
                lb(TextureKind.DARK_WOOD).addCylinder(0f, 0.04f, 0f, 0.26f, 0.18f, 0.08f, 8)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.68f, 0f, 0.64f, 0.06f, 0.64f)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.77f, 0f, 0.08f, 0.04f, 0.14f, 8)
                lb(TextureKind.FABRIC_LINEN).addCylinder(0f, 0.89f, 0f, 0.026f, 0.024f, 0.14f, 6)
            }
            DecorKind.GRANDFATHER_CLOCK -> {
                // Tall antique gothic pendulum grandfather clock (front +Z)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.18f, 0f, 0.62f, 0.36f, 0.42f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 1.04f, 0f, 0.48f, 1.38f, 0.34f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 1.94f, 0.01f, 0.62f, 0.46f, 0.40f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 2.22f, 0.02f, 0.68f, 0.10f, 0.44f)
                // Brass clock face & swinging pendulum bar behind glass
                lb(TextureKind.GOLD_BRASS).addBox(0f, 1.94f, 0.215f, 0.38f, 0.34f, 0.03f)
                lb(TextureKind.FABRIC_LINEN).addBox(0f, 1.94f, 0.232f, 0.28f, 0.28f, 0.015f)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 1.02f, 0.18f, 0.04f, 0.78f, 0.02f)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.68f, 0.19f, 0.09f, 0.09f, 0.03f, 8)
            }
            DecorKind.WALL_PAINTING -> {
                // Ornate gold-framed gothic portrait hung at eye level (front +Z)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 1.72f, 0.03f, 1.18f, 1.36f, 0.06f)
                lb(TextureKind.GOTHIC_PORTRAIT).addBox(0f, 1.72f, 0.065f, 1.00f, 1.18f, 0.02f)
            }
            DecorKind.CRIMSON_RUG -> {
                // Plush woven crimson & gold palace carpet runner flush on floor
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 0.012f, 0f, 1.78f, 0.024f, 2.50f)
            }
            DecorKind.WINE_BARREL -> {
                // Classic bulged oak wine/supply barrel with iron hoops
                lb(TextureKind.BARREL_WOOD).addBarrel(0f, 0f, radius = 0.34f, height = 0.88f, sides = 10)
            }
            DecorKind.WOOD_CRATE -> {
                // Heavy iron-bound wooden supply crate
                lb(TextureKind.BARREL_WOOD).addBox(0f, 0.38f, 0f, 0.76f, 0.76f, 0.76f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.38f, 0.39f, 0.78f, 0.12f, 0.03f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.38f, -0.39f, 0.78f, 0.12f, 0.03f)
                lb(TextureKind.RUSTED_IRON).addBox(0f, 0.74f, 0f, 0.79f, 0.06f, 0.79f)
            }
            DecorKind.KITCHEN_STOVE -> {
                // Cast-iron Victorian manor cooking range with stovepipe & copper cauldron (front +Z)
                lb(TextureKind.RUSTED_IRON).addBox(0f, 0.44f, 0f, 1.32f, 0.88f, 0.72f)
                lb(TextureKind.SAFE_METAL).addBox(0f, 0.90f, 0f, 1.38f, 0.06f, 0.76f)
                lb(TextureKind.GOLD_BRASS).addBox(-0.28f, 0.44f, 0.38f, 0.44f, 0.36f, 0.04f)
                lb(TextureKind.GOLD_BRASS).addBox(0.32f, 0.44f, 0.38f, 0.38f, 0.36f, 0.04f)
                lb(TextureKind.RUSTED_IRON).addCylinder(-0.42f, 1.95f, -0.22f, 0.11f, 0.11f, 2.10f, 8)
                lb(TextureKind.GOLD_BRASS).addCylinder(0.24f, 1.08f, 0.04f, 0.22f, 0.18f, 0.28f, 10)
            }
            DecorKind.FLOOR_CANDELABRA -> {
                // Tall wrought-brass gothic standing candelabra
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.06f, 0f, 0.24f, 0.12f, 0.12f, 8)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.82f, 0f, 0.045f, 0.035f, 1.48f, 8)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 1.54f, 0f, 0.48f, 0.04f, 0.05f)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 1.54f, 0f, 0.05f, 0.04f, 0.48f)
                for (cx in listOf(-0.21f, 0f, 0.21f)) {
                    lb(TextureKind.FABRIC_LINEN).addCylinder(cx, 1.66f, 0f, 0.025f, 0.022f, 0.20f, 6)
                }
            }
            DecorKind.STUDY_DESK -> {
                // Executive mahogany writing desk with side pedestals & inkwell (front +Z)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.74f, 0f, 1.38f, 0.08f, 0.72f)
                lb(TextureKind.DARK_WOOD).addBox(-0.48f, 0.36f, 0f, 0.36f, 0.72f, 0.64f)
                lb(TextureKind.DARK_WOOD).addBox(0.48f, 0.36f, 0f, 0.36f, 0.72f, 0.64f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.44f, -0.28f, 0.66f, 0.56f, 0.06f)
                lb(TextureKind.GOLD_BRASS).addBox(-0.48f, 0.52f, 0.34f, 0.14f, 0.03f, 0.04f)
                lb(TextureKind.GOLD_BRASS).addBox(0.48f, 0.52f, 0.34f, 0.14f, 0.03f, 0.04f)
                lb(TextureKind.FABRIC_LINEN).addBox(-0.08f, 0.79f, 0.04f, 0.34f, 0.018f, 0.26f)
                lb(TextureKind.GOLD_BRASS).addCylinder(0.36f, 0.84f, -0.14f, 0.06f, 0.05f, 0.12f, 6)
            }
            DecorKind.BATHTUB -> {
                // Victorian clawfoot porcelain bathtub with brass faucet
                lb(TextureKind.FABRIC_LINEN).addBox(0f, 0.12f, 0f, 0.78f, 0.12f, 1.48f)
                lb(TextureKind.FABRIC_LINEN).addBox(-0.36f, 0.36f, 0f, 0.09f, 0.46f, 1.50f)
                lb(TextureKind.FABRIC_LINEN).addBox(0.36f, 0.36f, 0f, 0.09f, 0.46f, 1.50f)
                lb(TextureKind.FABRIC_LINEN).addBox(0f, 0.36f, -0.71f, 0.80f, 0.46f, 0.09f)
                lb(TextureKind.FABRIC_LINEN).addBox(0f, 0.36f, 0.71f, 0.80f, 0.46f, 0.09f)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.66f, -0.68f, 0.035f, 0.035f, 0.22f, 6)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 0.74f, -0.58f, 0.06f, 0.05f, 0.18f)
            }
            DecorKind.GOTHIC_PILLAR -> {
                // Tall fluted gothic stone column with plinth & capital
                lb(TextureKind.STONE_WALL).addBox(0f, 0.14f, 0f, 0.64f, 0.28f, 0.64f)
                lb(TextureKind.STONE_WALL).addCylinder(0f, 1.65f, 0f, 0.22f, 0.20f, 2.74f, 10)
                lb(TextureKind.STONE_WALL).addBox(0f, 3.16f, 0f, 0.66f, 0.28f, 0.66f)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 3.00f, 0f, 0.56f, 0.06f, 0.56f)
            }
        }

        val rotYDeg = dp.yaw * (180f / PI.toFloat())
        for ((tex, subBuilder) in local) {
            val mesh = subBuilder.build()
            targetBuilders.getOrPut(tex) { MeshBuilder() }
                .addTransformedMesh(mesh, dp.x, baseY, dp.z, rotYDeg = rotYDeg)
        }
    }

    private fun bakeStaircase(
        wood: MeshBuilder, carpet: MeshBuilder, brass: MeshBuilder,
        minX: Float, maxX: Float, startZ: Float, endZ: Float,
        startY: Float, endY: Float, steps: Int
    ) {
        val midX = (minX + maxX) * 0.5f
        val width = maxX - minX
        val dz = (endZ - startZ) / steps
        val dy = (endY - startY) / steps
        val absDz = abs(dz)
        for (i in 0 until steps) {
            val sy = startY + (i + 0.5f) * dy
            val sz = startZ + (i + 0.5f) * dz
            wood.addBox(midX, sy, sz, width - 0.10f, dy + 0.08f, absDz + 0.04f)
            carpet.addBox(midX, sy + dy * 0.5f + 0.02f, sz, width * 0.58f, 0.03f, absDz + 0.03f)
            if (i % 4 == 0) {
                brass.addCylinder(minX + 0.12f, sy + 0.55f, sz, 0.045f, 0.045f, 1.05f, 6)
                brass.addCylinder(maxX - 0.12f, sy + 0.55f, sz, 0.045f, 0.045f, 1.05f, 6)
            }
        }
    }

    private fun bakeDiningTable(
        wood: MeshBuilder, runner: MeshBuilder, brass: MeshBuilder,
        dt: ManorMap.DiningTableSpec, baseY: Float
    ) {
        wood.addBox(dt.cx, baseY + 0.86f, dt.cz, dt.width, 0.12f, dt.length)
        runner.addBox(dt.cx, baseY + 0.93f, dt.cz, dt.width * 0.42f, 0.02f, dt.length * 0.94f)
        val legOffX = dt.width * 0.40f
        val legOffZ = dt.length * 0.42f
        for (sx in listOf(-legOffX, legOffX)) {
            for (sz in listOf(-legOffZ, legOffZ)) {
                wood.addBox(dt.cx + sx, baseY + 0.42f, dt.cz + sz, 0.16f, 0.84f, 0.16f)
            }
        }
        for (czOff in listOf(-dt.length * 0.25f, 0f, dt.length * 0.25f)) {
            brass.addCylinder(dt.cx, baseY + 1.15f, dt.cz + czOff, 0.06f, 0.04f, 0.42f, 8)
            brass.addBox(dt.cx, baseY + 1.32f, dt.cz + czOff, 0.42f, 0.05f, 0.05f)
        }
        val chairCount = if (dt.isCenterRoyal) 4 else 3
        for (i in 0 until chairCount) {
            val zPos = dt.cz - dt.length * 0.36f + i * (dt.length * 0.72f / (chairCount - 1).coerceAtLeast(1))
            for (side in listOf(-1f, 1f)) {
                val cx = dt.cx + side * (dt.width * 0.5f + 0.38f)
                wood.addBox(cx, baseY + 0.48f, zPos, 0.44f, 0.08f, 0.44f)
                wood.addBox(cx + side * 0.20f, baseY + 0.88f, zPos, 0.08f, 0.82f, 0.44f)
                wood.addBox(cx, baseY + 0.24f, zPos, 0.36f, 0.48f, 0.36f)
            }
        }
    }

    private fun bakeGardenTreesAndMountains(bark: MeshBuilder, grass: MeshBuilder, mountain: MeshBuilder, baseY: Float) {
        val treeTiles = listOf(4 to 2, 9 to 4, 19 to 4, 24 to 2, 26 to 5, 3 to 5)
        for ((tx, tz) in treeTiles) {
            val (txw, tzw) = ManorMap.tileCenter(tx, tz)
            bark.addCylinder(txw, baseY + 1.85f, tzw, 0.28f, 0.18f, 3.7f, 8)
            bark.addBox(txw + 0.55f, baseY + 3.2f, tzw, 1.3f, 0.20f, 0.20f)
            bark.addBox(txw - 0.55f, baseY + 2.9f, tzw + 0.3f, 1.1f, 0.18f, 0.18f)
            grass.addSphere(txw, baseY + 3.9f, tzw, 1.45f, 0.95f, 1.45f, stacks = 5, slices = 8)
        }
        for (i in 0..8) {
            val mx = -12f + i * 12.5f
            val mh = 22f + (i % 3) * 9f
            mountain.addFrustumBox(mx, baseY + mh * 0.45f, -18f - (i % 2) * 8f, 16f, 15f, 2.5f, 2.5f, mh)
        }
    }

    fun drawFloorStatic(floor: Int) {
        val batch = floorStaticBatches.getOrNull(floor) ?: return
        setSpecPower(0.20f)
        for ((tex, mesh) in batch) {
            drawCallback(mesh, tex, identity, 1f, 1f, 1f)
        }
    }

    fun drawSkyAndMoon(
        camX: Float,
        camY: Float,
        camZ: Float,
        timeSec: Float = 0f,
        shaderQuality: Int = 2
    ) {
        setUnlit(true)
        // Photorealistic full-moon starry storm-cloud night skybox dome
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, camX, camY - 10f, camZ)
        Matrix.rotateM(mMat, 0, -90f, 0f, 1f, 0f)
        drawCallback(skyDome, TextureKind.SKYBOX_NIGHT, mMat, 1f, 1f, 1f)

        // Drifting moonlit volumetric cloud layer on Medium/High shader quality
        if (shaderQuality >= 1) {
            Matrix.setIdentityM(mMat, 0)
            Matrix.translateM(mMat, 0, camX, camY - 8f, camZ)
            Matrix.rotateM(mMat, 0, (timeSec * 0.55f) % 360f, 0f, 1f, 0f)
            drawAlphaCallback(skyCloudDome, TextureKind.SKY_CLOUDS, mMat, 0.88f, 0.92f, 1.0f, 0.32f)
        }
        setUnlit(false)
    }

    fun drawTorchFlames(floor: Int, timeSec: Float) {
        setUnlit(true)
        for (t in ManorMap.TORCH_LIGHTS) {
            if (t.floor != floor || (t.wallDx == 0f && t.wallDz == 0f)) continue
            val flicker = 0.90f + sin(timeSec * 14f + t.x * 3f) * 0.14f
            Matrix.setIdentityM(mMat, 0)
            Matrix.translateM(mMat, 0, t.x, t.y - 0.04f, t.z)
            Matrix.scaleM(mMat, 0, flicker, flicker, flicker)
            drawAlphaCallback(torchFlameQuad, TextureKind.TORCH_FLAME, mMat, t.r, t.g, t.b, 0.92f)
        }
        setUnlit(false)
    }

    fun drawDoor(door: DoorState) {
        val (cx, cz) = ManorMap.tileCenter(door.gridX, door.gridZ)
        val baseY = ManorMap.floorBaseY(door.floor)
        val swingAngle = door.openProgress * 88f

        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, cx, baseY, cz)
        if (door.isVerticalAxis) {
            Matrix.rotateM(mMat, 0, 90f, 0f, 1f, 0f)
        }
        Matrix.translateM(mMat, 0, -ManorMap.DOOR_LEAF_WIDTH * 0.5f, 0f, 0f)
        Matrix.rotateM(mMat, 0, swingAngle, 0f, 1f, 0f)

        setSpecPower(if (door.isIronBars) 0.48f else 0.24f)
        val mesh = if (door.isIronBars) doorIronLeaf else doorWoodLeaf
        val tex = when {
            door.isMountainGate -> TextureKind.RUSTED_IRON
            door.isIronBars -> TextureKind.RUSTED_IRON
            else -> TextureKind.ORNATE_DOOR
        }
        drawCallback(mesh, tex, mMat, 1f, 1f, 1f)

        // Metal barrier bars bolted across the Garden Service Door until cut with PLIERS!
        if (door.isMetalBarred) {
            Matrix.setIdentityM(subMat, 0)
            Matrix.translateM(subMat, 0, cx, baseY + 1.25f, cz + 0.18f)
            Matrix.scaleM(subMat, 0, 1.48f, 0.14f, 0.10f)
            drawCallback(unitCube, TextureKind.HAZARD_WIRE, subMat, 1f, 0.72f, 0.32f)
        }
    }

    fun drawMountainExitMechanisms(puzzle: PuzzleProgress) {
        val baseY = ManorMap.floorBaseY(1)
        val (mx, mz) = ManorMap.MOUNTAIN_MECHANISM_POS
        setSpecPower(0.45f)
        drawBoxWorld(TextureKind.PANEL_METAL, mx, baseY + 1.05f, mz, 0.52f, 0.68f, 0.36f, 0.85f, 0.88f, 0.92f)
        if (puzzle.mountainHandleInstalled) {
            drawBoxWorld(TextureKind.GOLD_BRASS, mx, baseY + 1.15f, mz + 0.24f, 0.46f, 0.10f, 0.10f, 1.0f, 0.88f, 0.45f)
        }
        val (rx, rz) = ManorMap.MOUNTAIN_ROAD_LOCK_POS
        drawBoxWorld(
            TextureKind.RUSTED_IRON, rx, baseY + 1.05f, rz, 0.44f, 0.56f, 0.32f,
            if (puzzle.mountainRoadUnlocked) 0.45f else 0.95f,
            if (puzzle.mountainRoadUnlocked) 0.95f else 0.52f,
            0.42f
        )
    }

    fun drawMineTunnelDynamics(puzzle: PuzzleProgress, timeSec: Float) {
        val baseY = ManorMap.floorBaseY(0)
        val (mcx, mcz) = ManorMap.MINECART_POS
        val cartShiftX = if (puzzle.minecartMoved) 3.4f else 0f
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, mcx + cartShiftX, baseY, mcz)
        setSpecPower(0.42f)
        drawCallback(minecartMesh, TextureKind.RUSTED_IRON, mMat, 0.92f, 0.88f, 0.86f)

        if (!puzzle.mineWallBreached) {
            val (wx, wz) = ManorMap.MINE_STONE_WALL_POS
            val s = ManorMap.TILE_SIZE
            drawBoxWorld(TextureKind.MINE_ROCK, wx, baseY + ManorMap.WALL_HEIGHT * 0.5f, wz, s, ManorMap.WALL_HEIGHT, s, 0.92f, 0.86f, 0.82f)
            if (puzzle.blastChargePlaced) {
                drawBoxWorld(TextureKind.ITEM_RED, wx, baseY + 1.25f, wz + s * 0.52f, 0.34f, 0.24f, 0.14f, 0.95f, 0.24f, 0.20f)
                val pulse = 0.55f + 0.45f * sin(timeSec * 10f)
                setUnlit(true)
                drawBoxWorld(TextureKind.EYE_CRIMSON, wx, baseY + 1.28f, wz + s * 0.60f, 0.10f, 0.10f, 0.06f, 1.0f, pulse * 0.3f, 0.12f)
                setUnlit(false)
            }
        }
    }

    fun drawFurniture(furn: InteractiveFurniture, timeSec: Float) {
        val baseY = ManorMap.floorBaseY(furn.floor)
        val yawDeg = furn.facingYaw * (180f / PI.toFloat())

        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, furn.worldX, baseY, furn.worldZ)
        Matrix.rotateM(mMat, 0, yawDeg, 0f, 1f, 0f)
        setSpecPower(0.26f)

        when (furn.kind) {
            FurnitureKind.DRAWER -> {
                // Waist-low gothic dresser (0.72m tall) + brass handles + outward-sliding upper tray!
                drawCallback(drawerCabinetShell, TextureKind.DARK_WOOD, mMat, 1f, 1f, 1f)
                // Lower drawer brass knob
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 0.235f, 0.02f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                setSpecPower(0.55f)
                drawCallback(drawerBrassKnob, TextureKind.GOLD_BRASS, subMat, 1f, 0.92f, 0.65f)
                // Upper hollow sliding drawer tray (slides cleanly OUTWARD along +Z into the room!)
                setSpecPower(0.24f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 0.515f, furn.openProgress * 0.36f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(drawerTrayMesh, TextureKind.ORNATE_DOOR, subMat, 0.98f, 0.92f, 0.85f)
                setSpecPower(0.55f)
                drawCallback(drawerBrassKnob, TextureKind.GOLD_BRASS, subMat, 1f, 0.92f, 0.65f)
            }
            FurnitureKind.CABINET -> {
                // Standing cabinet + door swinging cleanly OUTWARD into the room (+Z)!
                drawCallback(cabinetShell, TextureKind.DARK_WOOD, mMat, 1f, 1f, 1f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.38f, 0f, 0.24f)
                // Negative Y rotation swings +X door leaf OUTWARD along +Z into the room (never inward!)
                Matrix.rotateM(tmpMat, 0, -furn.openProgress * 105f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(cabinetDoorLeaf, TextureKind.ORNATE_DOOR, subMat, 0.96f, 0.91f, 0.86f)
                setSpecPower(0.55f)
                drawCallback(cabinetDoorKnob, TextureKind.GOLD_BRASS, subMat, 1f, 0.90f, 0.55f)
            }
            FurnitureKind.CHEST -> {
                // Iron-banded wooden chest + lid lifting UPWARD cleanly from back hinge!
                drawCallback(chestBaseMesh, TextureKind.BARREL_WOOD, mMat, 1f, 1f, 1f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 0.37f, -0.25f)
                Matrix.rotateM(tmpMat, 0, -furn.openProgress * 88f, 1f, 0f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(chestLidMesh, TextureKind.BARREL_WOOD, subMat, 1f, 0.95f, 0.90f)
            }
            FurnitureKind.SAFE -> {
                // Heavy steel office safe + steel door & brass combination dial swinging OUTWARD (+Z)!
                setSpecPower(0.58f)
                drawCallback(safeBodyMesh, TextureKind.SAFE_METAL, mMat, 0.95f, 0.98f, 1.0f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.36f, 0f, 0.31f)
                Matrix.rotateM(tmpMat, 0, -furn.openProgress * 108f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(safeDoorMesh, TextureKind.SAFE_METAL, subMat, 1.0f, 1.0f, 1.0f)
                drawCallback(safeDialMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.90f, 0.52f)
            }
            FurnitureKind.RED_SAFE -> {
                // Floor 2 Defense Room Crimson-Red Armored Weapon Safe (unlocked with Defense Key!)
                setSpecPower(0.62f)
                drawCallback(safeBodyMesh, TextureKind.ITEM_RED, mMat, 0.92f, 0.18f, 0.18f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.36f, 0f, 0.31f)
                Matrix.rotateM(tmpMat, 0, -furn.openProgress * 108f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(safeDoorMesh, TextureKind.ITEM_RED, subMat, 0.98f, 0.22f, 0.22f)
                drawCallback(safeDialMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.88f, 0.42f)
            }
            FurnitureKind.BOOKSHELF_SECRET -> {
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, furn.openProgress * 0.72f, 1.35f, 0f)
                Matrix.scaleM(tmpMat, 0, 1.25f, 2.70f, 0.54f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(unitCube, TextureKind.BOOKSHELF, subMat, 1.0f, 0.94f, 0.88f)
            }
            FurnitureKind.LAB_APPARATUS -> {
                drawSubBox(mMat, TextureKind.DARK_WOOD, 0f, 0.44f, 0f, 1.30f, 0.88f, 0.74f, 0.88f, 0.90f, 0.86f)
                drawSubBox(mMat, TextureKind.RUSTED_IRON, 0f, 0.90f, 0f, 1.18f, 0.05f, 0.62f, 0.75f, 0.80f, 0.78f)
                setUnlit(true)
                val glow = 0.80f + sin(timeSec * 5f) * 0.20f
                drawSubCyl(mMat, TextureKind.ITEM_CYAN, -0.26f, 1.18f, 0f, 0.26f, 0.52f, 0.26f, 0.28f, glow, 0.58f)
                drawSubCyl(mMat, TextureKind.ITEM_CYAN, 0.26f, 1.12f, 0f, 0.20f, 0.38f, 0.20f, 0.32f, glow, 0.74f)
                setUnlit(false)
            }
            FurnitureKind.NOTE_STAND -> {
                drawSubBox(mMat, TextureKind.DARK_WOOD, 0f, 0.04f, 0f, 0.48f, 0.08f, 0.42f, 0.90f, 0.84f, 0.78f)
                drawSubBox(mMat, TextureKind.DARK_WOOD, 0f, 0.54f, 0f, 0.16f, 0.92f, 0.16f, 0.88f, 0.82f, 0.76f)
                drawSubBox(mMat, TextureKind.DARK_WOOD, 0f, 1.04f, 0.02f, 0.56f, 0.08f, 0.44f, 0.92f, 0.86f, 0.78f)
                drawSubBox(mMat, TextureKind.FABRIC_LINEN, 0f, 1.095f, 0.03f, 0.42f, 0.03f, 0.32f, 1.0f, 0.96f, 0.85f)
            }
            FurnitureKind.ALPHA2_SIGN -> {
                drawSubBox(mMat, TextureKind.DARK_WOOD, -0.62f, 0.85f, 0f, 0.12f, 1.70f, 0.12f, 0.85f, 0.80f, 0.76f)
                drawSubBox(mMat, TextureKind.DARK_WOOD, 0.62f, 0.85f, 0f, 0.12f, 1.70f, 0.12f, 0.85f, 0.80f, 0.76f)
                setUnlit(true)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 1.48f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(alpha2SignMesh, TextureKind.ALPHA2_SIGN_TEX, subMat, 1f, 1f, 1f)
                setUnlit(false)
            }
        }
    }

    fun drawHidingSpot(spot: HidingSpot) {
        val baseY = ManorMap.floorBaseY(spot.floor)
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, spot.worldX, baseY, spot.worldZ)
        Matrix.rotateM(mMat, 0, spot.lookYaw * (180f / PI.toFloat()), 0f, 1f, 0f)
        setSpecPower(0.24f)
        drawCallback(wardrobeMesh, TextureKind.DARK_WOOD, mMat, 0.95f, 0.90f, 0.86f)
        setSpecPower(0.55f)
        drawCallback(wardrobeTrimMesh, TextureKind.GOLD_BRASS, mMat, 1.0f, 0.90f, 0.54f)
    }

    fun drawFloorTrap(trap: NoiseFloorTrap) {
        val baseY = ManorMap.floorBaseY(trap.floor)
        val (tex, r, g, b) = when (trap.kind) {
            FloorTrapKind.BROKEN_GLASS -> Quad(TextureKind.ITEM_CYAN, 0.72f, 0.88f, 0.98f)
            FloorTrapKind.CREAKY_PLANKS -> Quad(TextureKind.BARREL_WOOD, 0.76f, 0.62f, 0.48f)
            FloorTrapKind.LOOSE_GRAVEL -> Quad(TextureKind.MINE_ROCK, 0.74f, 0.70f, 0.66f)
        }
        drawBoxWorld(tex, trap.x, baseY + 0.02f, trap.z, 1.25f, 0.032f, 1.25f, r, g, b)
    }

    fun drawWorldItem(item: WorldItem) {
        if (item.collected || !item.revealed) return
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, item.worldX, item.worldY, item.worldZ)
        Matrix.rotateM(mMat, 0, item.restingYaw * (180f / PI.toFloat()), 0f, 1f, 0f)
        drawItemMesh(item.itemId, mMat)
    }

    fun drawProjectile(p: ThrownProjectile) {
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, p.x, p.y, p.z)
        Matrix.rotateM(mMat, 0, p.rotY * (180f / PI.toFloat()), 0f, 1f, 0f)
        Matrix.rotateM(mMat, 0, p.rotX, 1f, 0f, 0f)
        drawItemMesh(p.itemId, mMat)
    }

    private fun drawItemMesh(id: ItemId, mat: FloatArray) {
        setSpecPower(0.62f)
        when (id) {
            ItemId.FLASHLIGHT -> {
                // Cylindrical ridged steel flashlight with brass reflector bezel & lens
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 0.045f, 0f)
                Matrix.rotateM(tmpMat, 0, 90f, 1f, 0f, 0f)
                Matrix.scaleM(tmpMat, 0, 0.075f, 0.28f, 0.075f)
                Matrix.multiplyMM(subMat, 0, mat, 0, tmpMat, 0)
                drawCallback(unitCylinder, TextureKind.RUSTED_IRON, subMat, 0.86f, 0.90f, 0.96f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, 0f, 0.045f, 0.145f, 0.105f, 0.105f, 0.055f, 1.0f, 0.90f, 0.48f)
                drawSubBox(mat, TextureKind.ITEM_GOLD, 0f, 0.045f, 0.175f, 0.082f, 0.082f, 0.015f, 1.0f, 0.98f, 0.82f)
            }
            ItemId.BATTERY -> {
                drawSubCyl(mat, TextureKind.ITEM_CYAN, 0f, 0.055f, 0f, 0.082f, 0.11f, 0.082f, 0.25f, 0.88f, 0.98f)
                drawSubCyl(mat, TextureKind.GOLD_BRASS, 0f, 0.118f, 0f, 0.042f, 0.024f, 0.042f, 1.0f, 0.88f, 0.42f)
            }
            ItemId.PLIERS -> {
                drawSubBox(mat, TextureKind.ITEM_RED, -0.042f, 0.025f, -0.06f, 0.036f, 0.032f, 0.20f, 0.96f, 0.20f, 0.18f)
                drawSubBox(mat, TextureKind.ITEM_RED, 0.042f, 0.025f, -0.06f, 0.036f, 0.032f, 0.20f, 0.96f, 0.20f, 0.18f)
                drawSubCyl(mat, TextureKind.SAFE_METAL, 0f, 0.032f, 0.04f, 0.07f, 0.042f, 0.07f, 0.94f, 0.96f, 1.0f)
                drawSubBox(mat, TextureKind.SAFE_METAL, -0.022f, 0.030f, 0.12f, 0.032f, 0.034f, 0.11f, 0.94f, 0.96f, 1.0f)
                drawSubBox(mat, TextureKind.SAFE_METAL, 0.022f, 0.030f, 0.12f, 0.032f, 0.034f, 0.11f, 0.94f, 0.96f, 1.0f)
            }
            ItemId.MECHANICAL_HANDLE, ItemId.MINECART_HANDLE -> {
                drawSubBox(mat, TextureKind.RUSTED_IRON, 0f, 0.042f, 0f, 0.055f, 0.055f, 0.34f, 0.88f, 0.82f, 0.78f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, 0f, 0.042f, 0.17f, 0.24f, 0.058f, 0.058f, 1.0f, 0.84f, 0.40f)
                drawSubBox(mat, TextureKind.SAFE_METAL, 0f, 0.042f, -0.17f, 0.09f, 0.075f, 0.06f, 0.86f, 0.88f, 0.92f)
            }
            ItemId.BLAST_CHARGE -> {
                drawSubBox(mat, TextureKind.ITEM_RED, 0f, 0.07f, 0f, 0.22f, 0.14f, 0.26f, 0.96f, 0.22f, 0.18f)
                drawSubBox(mat, TextureKind.RUSTED_IRON, -0.07f, 0.075f, 0f, 0.035f, 0.155f, 0.27f, 0.36f, 0.38f, 0.42f)
                drawSubBox(mat, TextureKind.RUSTED_IRON, 0.07f, 0.075f, 0f, 0.035f, 0.155f, 0.27f, 0.36f, 0.38f, 0.42f)
                drawSubBox(mat, TextureKind.SAFE_METAL, 0f, 0.155f, 0f, 0.12f, 0.035f, 0.12f, 0.85f, 0.88f, 0.94f)
            }
            ItemId.DETONATOR_TRIGGER -> {
                drawSubBox(mat, TextureKind.SAFE_METAL, 0f, 0.07f, 0f, 0.17f, 0.14f, 0.13f, 0.84f, 0.88f, 0.94f)
                drawSubCyl(mat, TextureKind.RUSTED_IRON, -0.06f, 0.19f, -0.03f, 0.018f, 0.14f, 0.018f, 0.75f, 0.78f, 0.82f)
                drawSubBox(mat, TextureKind.ITEM_CYAN, 0.02f, 0.155f, 0f, 0.075f, 0.045f, 0.075f, 0.28f, 1.0f, 0.65f)
            }
            ItemId.WOODEN_TRANQ_GUN -> {
                // Wooden Tranquilizer Pistol resting neatly on shelf / floor
                drawSubBox(mat, TextureKind.DARK_WOOD, 0f, 0.045f, -0.09f, 0.072f, 0.082f, 0.11f, 0.90f, 0.78f, 0.64f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, 0f, 0.068f, 0.01f, 0.082f, 0.085f, 0.18f, 1.0f, 0.88f, 0.44f)
                drawSubBox(mat, TextureKind.RUSTED_IRON, 0f, 0.078f, 0.16f, 0.056f, 0.056f, 0.22f, 0.82f, 0.86f, 0.92f)
                drawSubBox(mat, TextureKind.BARREL_WOOD, 0f, 0.044f, 0.14f, 0.052f, 0.042f, 0.18f, 0.96f, 0.82f, 0.58f)
                drawSubBox(mat, TextureKind.ITEM_CYAN, 0f, 0.078f, 0.29f, 0.026f, 0.026f, 0.055f, 0.26f, 1.0f, 0.54f)
            }
            ItemId.WOODEN_DART -> {
                // Wooden Tranquilizer Dart pickup with bright emerald needle tip & red tail fins
                drawSubBox(mat, TextureKind.BARREL_WOOD, 0f, 0.030f, 0f, 0.032f, 0.032f, 0.28f, 0.98f, 0.84f, 0.56f)
                drawSubBox(mat, TextureKind.ITEM_RED, 0f, 0.030f, -0.13f, 0.078f, 0.022f, 0.065f, 0.98f, 0.24f, 0.22f)
                setUnlit(true)
                drawSubBox(mat, TextureKind.ITEM_CYAN, 0f, 0.030f, 0.16f, 0.024f, 0.024f, 0.068f, 0.26f, 1.0f, 0.54f)
                setUnlit(false)
            }
            else -> {
                // Sculpted gothic skeleton keys with bow ring, shaft & double-bit teeth
                val (tex, r, g, b) = when (id) {
                    ItemId.DEFENSE_KEY -> Quad(TextureKind.ITEM_RED, 1.0f, 0.24f, 0.22f)
                    ItemId.MOUNTAIN_GATE_KEY -> Quad(TextureKind.GOLD_BRASS, 1.0f, 0.88f, 0.32f)
                    ItemId.MINE_CONTROL_KEY -> Quad(TextureKind.ITEM_CYAN, 0.36f, 0.92f, 1.0f)
                    ItemId.MINE_KEY -> Quad(TextureKind.RUSTED_IRON, 0.92f, 0.66f, 0.44f)
                    ItemId.SAFE_KEY -> Quad(TextureKind.ITEM_GOLD, 1.0f, 0.80f, 0.26f)
                    ItemId.ROAD_KEY -> Quad(TextureKind.SAFE_METAL, 0.92f, 0.94f, 1.0f)
                    else -> Quad(TextureKind.GOLD_BRASS, 0.98f, 0.86f, 0.52f)
                }
                drawSubBox(mat, tex, 0f, 0.026f, 0.01f, 0.036f, 0.028f, 0.22f, r, g, b)
                drawSubCyl(mat, tex, 0f, 0.026f, -0.10f, 0.11f, 0.028f, 0.11f, r, g, b)
                drawSubBox(mat, tex, 0.038f, 0.026f, 0.095f, 0.072f, 0.028f, 0.032f, r, g, b)
                drawSubBox(mat, tex, 0.030f, 0.026f, 0.048f, 0.056f, 0.028f, 0.028f, r, g, b)
            }
        }
    }

    private fun drawBoxWorld(
        tex: TextureKind, x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, x, y, z)
        Matrix.scaleM(mMat, 0, sx, sy, sz)
        drawCallback(unitCube, tex, mMat, r, g, b)
    }

    private fun drawSubBox(
        parent: FloatArray, tex: TextureKind,
        ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        System.arraycopy(parent, 0, subMat, 0, 16)
        Matrix.translateM(subMat, 0, ox, oy, oz)
        Matrix.scaleM(subMat, 0, sx, sy, sz)
        drawCallback(unitCube, tex, subMat, r, g, b)
    }

    private fun drawSubCyl(
        parent: FloatArray, tex: TextureKind,
        ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        System.arraycopy(parent, 0, subMat, 0, 16)
        Matrix.translateM(subMat, 0, ox, oy, oz)
        Matrix.scaleM(subMat, 0, sx, sy, sz)
        drawCallback(unitCylinder, tex, subMat, r, g, b)
    }

    private data class Quad(val tex: TextureKind, val r: Float, val g: Float, val b: Float)
}
