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
import kotlin.math.cos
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
    private lateinit var doorWoodHardware: Mesh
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
    private lateinit var chestIronTrimMesh: Mesh
    private lateinit var safeBodyMesh: Mesh
    private lateinit var safeDoorMesh: Mesh
    private lateinit var safeDialMesh: Mesh
    private lateinit var minecartMesh: Mesh
    private lateinit var alpha2SignMesh: Mesh
    private lateinit var torchFlameQuad: Mesh
    private lateinit var contactShadowMesh: Mesh

    fun buildAllMeshes() {
        val c = MeshBuilder(); c.addBox(0f, 0f, 0f, 1f, 1f, 1f); unitCube = c.build()
        val cy = MeshBuilder(); cy.addCylinder(0f, 0f, 0f, 0.5f, 0.5f, 1f, 12); unitCylinder = cy.build()
        val csh = MeshBuilder(); csh.addFloorShadowQuad(); contactShadowMesh = csh.build()

        // Ultra-realistic full-moon night skybox dome + drifting volumetric cloud dome
        val sd = MeshBuilder(); sd.addInvertedSkyDome(86f, 12, 24); skyDome = sd.build()
        val scd = MeshBuilder(); scd.addInvertedSkyDome(74f, 8, 18); skyCloudDome = scd.build()
        val mq = MeshBuilder()
        mq.addSimpleQuad(
            -0.5f, -0.5f, 0f, 0.5f, -0.5f, 0f,
            0.5f, 0.5f, 0f, -0.5f, 0.5f, 0f,
            0f, 0f, 1f, 1f, 1f
        )
        moonQuad = mq.build()

        // Detailed Wooden Palace Door Leaf (inset 1.4cm from jambs & floor to eliminate all doorframe z-fighting!)
        val dw = MeshBuilder()
        val w = ManorMap.DOOR_LEAF_WIDTH
        val h = ManorMap.DOOR_HEIGHT
        val leafW = w - 0.028f
        val leafH = h - 0.020f
        val leafCx = w * 0.5f
        val leafCy = leafH * 0.5f + 0.010f
        dw.addBox(leafCx, leafCy, 0f, leafW, leafH, 0.092f)
        // Raised beveled gothic upper & lower panels on both sides
        dw.addFrustumBox(leafCx, h * 0.72f, 0.052f, leafW * 0.72f, 0.018f, leafW * 0.66f, 0.010f, h * 0.34f)
        dw.addFrustumBox(leafCx, h * 0.72f, -0.052f, leafW * 0.72f, 0.018f, leafW * 0.66f, 0.010f, h * 0.34f)
        dw.addFrustumBox(leafCx, h * 0.28f, 0.052f, leafW * 0.72f, 0.018f, leafW * 0.66f, 0.010f, h * 0.30f)
        dw.addFrustumBox(leafCx, h * 0.28f, -0.052f, leafW * 0.72f, 0.018f, leafW * 0.66f, 0.010f, h * 0.30f)
        // Center lock rail molding
        dw.addBox(leafCx, h * 0.49f, 0f, leafW - 0.04f, 0.11f, 0.104f)
        doorWoodLeaf = dw.build()

        // Separate gleaming brass door hardware (escutcheon plates, curved lever handles, kickplate & hinge barrels)
        val dwh = MeshBuilder()
        for (sz in listOf(1f, -1f)) {
            // Ornate vertical escutcheon plate
            dwh.addBox(w - 0.14f, 1.04f, sz * 0.054f, 0.075f, 0.22f, 0.016f)
            // Handle spindle & curved brass lever
            dwh.addCylinder(w - 0.14f, 1.07f, sz * 0.078f, 0.018f, 0.018f, 0.045f, 8)
            dwh.addBox(w - 0.20f, 1.07f, sz * 0.102f, 0.14f, 0.028f, 0.024f)
            // Bottom brass kickplate
            dwh.addBox(leafCx, 0.11f, sz * 0.050f, leafW * 0.90f, 0.16f, 0.010f)
        }
        // 3 cylindrical hinge knuckles along the pivot edge
        for (hy in listOf(0.32f, 1.15f, 1.96f)) {
            dwh.addCylinder(0.016f, hy, 0.044f, 0.018f, 0.018f, 0.13f, 8)
        }
        doorWoodHardware = dwh.build()

        // Heavy Iron Barred Cell / Gate Door Leaf (vertical bars only — ZERO middle crossbar!)
        val di = MeshBuilder()
        di.addBox(leafCx, 0.10f, 0f, leafW, 0.18f, 0.092f)
        di.addBox(leafCx, leafH - 0.08f, 0f, leafW, 0.16f, 0.092f)
        // Lockplate box on latch edge
        di.addBox(w - 0.14f, leafH * 0.46f, 0f, 0.20f, 0.28f, 0.106f)
        // Side vertical frame rails
        di.addBox(0.055f, leafCy, 0f, 0.088f, leafH, 0.092f)
        di.addBox(w - 0.055f, leafCy, 0f, 0.088f, leafH, 0.092f)
        // Round vertical prison bars
        for (i in 1..6) {
            val bx = 0.08f + i * ((w - 0.16f) / 7f)
            di.addCylinder(bx, leafCy, 0f, 0.025f, 0.025f, leafH - 0.16f, 10)
        }
        doorIronLeaf = di.build()

        // Detailed Gothic Hiding Wardrobe (turned feet, carved arch pediment, beveled double doors)
        val wm = MeshBuilder()
        for (fx in listOf(-0.48f, 0.48f)) {
            for (fz in listOf(-0.26f, 0.26f)) {
                wm.addCylinder(fx, 0.055f, fz, 0.042f, 0.062f, 0.11f, 8)
            }
        }
        wm.addBox(0f, 1.07f, 0f, 1.08f, 1.92f, 0.66f)
        wm.addBox(0f, 2.08f, 0.02f, 1.18f, 0.10f, 0.74f)
        wm.addBox(0f, 2.16f, 0.03f, 1.24f, 0.07f, 0.78f)
        wm.addFrustumBox(0f, 2.26f, 0.02f, 0.96f, 0.54f, 0.44f, 0.30f, 0.14f) // Carved crown pediment
        wm.addBox(-0.25f, 1.06f, 0.34f, 0.44f, 1.72f, 0.03f)
        wm.addBox(0.25f, 1.06f, 0.34f, 0.44f, 1.72f, 0.03f)
        wardrobeMesh = wm.build()

        val wt = MeshBuilder()
        wt.addBox(-0.075f, 1.05f, 0.368f, 0.038f, 0.18f, 0.022f)
        wt.addBox(0.075f, 1.05f, 0.368f, 0.038f, 0.18f, 0.022f)
        wt.addSphere(-0.075f, 1.05f, 0.395f, 0.028f, 0.028f, 0.028f, 5, 8)
        wt.addSphere(0.075f, 1.05f, 0.395f, 0.028f, 0.028f, 0.028f, 5, 8)
        wt.addSphere(0f, 2.35f, 0.02f, 0.055f, 0.065f, 0.055f, 5, 8) // Brass crown finial
        wardrobeTrimMesh = wt.build()

        // Realistic Waist-Low Gothic Dresser (0.72m total height so crouched player sees cleanly over it!)
        val dcs = MeshBuilder()
        for (fx in listOf(-0.34f, 0.34f)) {
            for (fz in listOf(-0.18f, 0.18f)) {
                dcs.addCylinder(fx, 0.048f, fz, 0.028f, 0.044f, 0.096f, 8)
            }
        }
        dcs.addBox(0f, 0.235f, 0f, 0.78f, 0.29f, 0.44f)
        dcs.addBox(0f, 0.235f, 0.228f, 0.68f, 0.21f, 0.02f)
        dcs.addBox(-0.36f, 0.52f, 0f, 0.06f, 0.28f, 0.44f)
        dcs.addBox(0.36f, 0.52f, 0f, 0.06f, 0.28f, 0.44f)
        dcs.addBox(0f, 0.52f, -0.19f, 0.72f, 0.28f, 0.06f)
        dcs.addFrustumBox(0f, 0.69f, 0f, 0.84f, 0.48f, 0.88f, 0.52f, 0.06f)
        dcs.addBox(0f, 0.39f, 0.21f, 0.78f, 0.028f, 0.04f)
        drawerCabinetShell = dcs.build()

        // Hollow Sliding Upper Drawer Tray (slides cleanly outward along +Z)
        val dtm = MeshBuilder()
        dtm.addBox(0f, -0.095f, 0f, 0.64f, 0.025f, 0.38f)
        dtm.addBox(0f, 0f, 0.20f, 0.68f, 0.22f, 0.035f)
        dtm.addBox(0f, -0.01f, -0.18f, 0.64f, 0.18f, 0.025f)
        dtm.addBox(-0.31f, -0.01f, 0f, 0.025f, 0.18f, 0.38f)
        dtm.addBox(0.31f, -0.01f, 0f, 0.025f, 0.18f, 0.38f)
        drawerTrayMesh = dtm.build()

        // Sculpted antique brass bail pull handle
        val dk = MeshBuilder()
        dk.addBox(0f, 0f, 0.224f, 0.16f, 0.042f, 0.012f)
        dk.addBox(-0.055f, 0f, 0.242f, 0.018f, 0.018f, 0.032f)
        dk.addBox(0.055f, 0f, 0.242f, 0.018f, 0.018f, 0.032f)
        dk.addBox(0f, 0f, 0.256f, 0.13f, 0.020f, 0.018f)
        drawerBrassKnob = dk.build()

        // Refined Hollow Standing Cabinet (1.36m tall) + Outward-Swinging Door Leaf
        val cs = MeshBuilder()
        for (fx in listOf(-0.37f, 0.37f)) {
            for (fz in listOf(-0.19f, 0.19f)) {
                cs.addCylinder(fx, 0.048f, fz, 0.034f, 0.048f, 0.096f, 8)
            }
        }
        cs.addBox(0f, 0.11f, 0f, 0.86f, 0.06f, 0.50f)
        cs.addBox(0f, 1.33f, 0.01f, 0.92f, 0.07f, 0.54f)
        cs.addBox(0f, 1.38f, 0.02f, 0.96f, 0.04f, 0.56f)
        cs.addBox(-0.39f, 0.72f, 0f, 0.06f, 1.18f, 0.48f)
        cs.addBox(0.39f, 0.72f, 0f, 0.06f, 1.18f, 0.48f)
        cs.addBox(0f, 0.72f, -0.21f, 0.80f, 1.18f, 0.06f)
        cs.addBox(0f, 0.68f, 0f, 0.74f, 0.04f, 0.42f)
        cabinetShell = cs.build()

        val cdl = MeshBuilder()
        cdl.addBox(0.38f, 0.72f, 0f, 0.75f, 1.15f, 0.04f)
        cdl.addBox(0.38f, 0.72f, 0.025f, 0.58f, 0.94f, 0.02f)
        cabinetDoorLeaf = cdl.build()

        val cdk = MeshBuilder()
        cdk.addBox(0.67f, 0.72f, 0.036f, 0.042f, 0.17f, 0.016f)
        cdk.addSphere(0.67f, 0.72f, 0.064f, 0.026f, 0.026f, 0.026f, 5, 8)
        cabinetDoorKnob = cdk.build()

        // Hollow Iron-Banded Gothic Treasure Chest + Real Curved Barrel-Vaulted Lid!
        val cb = MeshBuilder()
        cb.addBox(0f, 0.04f, 0f, 0.86f, 0.08f, 0.50f)
        cb.addBox(-0.40f, 0.22f, 0f, 0.06f, 0.30f, 0.48f)
        cb.addBox(0.40f, 0.22f, 0f, 0.06f, 0.30f, 0.48f)
        cb.addBox(0f, 0.22f, -0.22f, 0.80f, 0.30f, 0.06f)
        cb.addBox(0f, 0.22f, 0.22f, 0.80f, 0.30f, 0.06f)
        chestBaseMesh = cb.build()

        val ct = MeshBuilder()
        // Forged iron banding straps & brass front padlock clasp on chest base
        for (bx in listOf(-0.34f, 0.34f)) {
            ct.addBox(bx, 0.20f, 0f, 0.055f, 0.35f, 0.525f)
        }
        ct.addBox(0f, 0.30f, 0.262f, 0.10f, 0.13f, 0.032f)
        chestIronTrimMesh = ct.build()

        // Curved barrel-vaulted lid pivoted at back hinge (y=0, z=0) extending forward +Z to +0.50m
        val clSrc = MeshBuilder()
        clSrc.addArchedLidMesh(width = 0.88f, archHeight = 0.17f, depth = 0.52f, segs = 10)
        val cl = MeshBuilder()
        cl.addTransformedMesh(clSrc.build(), 0f, 0f, 0.25f)
        chestLidMesh = cl.build()

        // Heavy Riveted Steel Office Safe (0.86m x 1.06m x 0.64m) + Outward-Swinging Door + Spoked Brass Vault Wheel!
        val sb = MeshBuilder()
        sb.addBox(0f, 0.06f, 0f, 0.88f, 0.12f, 0.66f)
        sb.addBox(0f, 1.00f, 0f, 0.88f, 0.12f, 0.66f)
        sb.addBox(-0.38f, 0.53f, 0f, 0.10f, 0.86f, 0.62f)
        sb.addBox(0.38f, 0.53f, 0f, 0.10f, 0.86f, 0.62f)
        sb.addBox(0f, 0.53f, -0.27f, 0.76f, 0.86f, 0.10f)
        sb.addBox(0f, 0.58f, 0f, 0.68f, 0.045f, 0.50f)
        safeBodyMesh = sb.build()

        val sdr = MeshBuilder()
        sdr.addBox(0.36f, 0.53f, 0f, 0.72f, 0.82f, 0.08f)
        sdr.addBox(0.36f, 0.53f, 0.046f, 0.58f, 0.68f, 0.022f)
        // Heavy exterior steel vault hinges on left edge
        sdr.addCylinder(0.02f, 0.28f, 0.05f, 0.026f, 0.026f, 0.14f, 8)
        sdr.addCylinder(0.02f, 0.78f, 0.05f, 0.026f, 0.026f, 0.14f, 8)
        safeDoorMesh = sdr.build()

        val wheelSrc = MeshBuilder()
        wheelSrc.addSpokedWheelMesh(radius = 0.135f, rimThick = 0.024f, width = 0.028f, spokes = 5, segs = 14)
        val sdi = MeshBuilder()
        // Round combination dial + real spoked brass vault wheel!
        sdi.addTransformedMesh(wheelSrc.build(), 0.44f, 0.47f, 0.092f)
        sdi.addCylinder(0.44f, 0.47f, 0.068f, 0.028f, 0.028f, 0.05f, 8)
        sdi.addBox(0.44f, 0.70f, 0.070f, 0.11f, 0.11f, 0.032f)
        sdi.addSphere(0.44f, 0.70f, 0.090f, 0.042f, 0.042f, 0.022f, 5, 10)
        safeDialMesh = sdi.build()

        // Realistic Heavy Iron Minecart with Sloped Ore Hopper, Coal Mound & 4 Round Spoked Steel Wheels!
        val mc = MeshBuilder()
        // Undercarriage chassis & axles
        mc.addBox(0f, 0.26f, 0f, 1.18f, 0.12f, 1.56f)
        mc.addBox(0f, 0.16f, -0.50f, 1.24f, 0.06f, 0.06f)
        mc.addBox(0f, 0.16f, 0.50f, 1.24f, 0.06f, 0.06f)
        // Tapered trapezoidal iron minecart tub walls
        mc.addFrustumBox(-0.56f, 0.68f, 0f, 0.09f, 1.48f, 0.09f, 1.64f, 0.74f)
        mc.addFrustumBox(0.56f, 0.68f, 0f, 0.09f, 1.48f, 0.09f, 1.64f, 0.74f)
        mc.addFrustumBox(0f, 0.68f, -0.74f, 1.16f, 0.09f, 1.28f, 0.09f, 0.74f)
        mc.addFrustumBox(0f, 0.68f, 0.74f, 1.16f, 0.09f, 1.28f, 0.09f, 0.74f)
        // Rolled top iron rim lip + dark heaped ore mound inside
        mc.addBox(0f, 1.06f, -0.76f, 1.32f, 0.06f, 0.10f)
        mc.addBox(0f, 1.06f, 0.76f, 1.32f, 0.06f, 0.10f)
        mc.addSphere(0f, 0.86f, 0f, 0.50f, 0.24f, 0.64f, stacks = 5, slices = 10)
        // 4 real circular spoked flanged steel wheels (rotated 90° around Y to roll along Z/X rails!)
        val mcWheelSrc = MeshBuilder()
        mcWheelSrc.addSpokedWheelMesh(radius = 0.16f, rimThick = 0.034f, width = 0.085f, spokes = 6, segs = 12)
        val mcWheelMesh = mcWheelSrc.build()
        for (wx in listOf(-0.54f, 0.54f)) {
            for (wz in listOf(-0.50f, 0.50f)) {
                mc.addTransformedMesh(mcWheelMesh, wx, 0.16f, wz, rotYDeg = 90f)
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
            tx <= 7 && tz <= 6 -> TextureKind.MINE_ROCK
            tx >= 13 && tz <= 9 -> TextureKind.LAB_TILE
            tx <= 7 && tz >= 12 -> TextureKind.PRISON_WALL
            else -> TextureKind.STONE_WALL
        }
        1 -> when {
            tx <= 7 && tz in 6..12 -> TextureKind.LIBRARY_WALL
            else -> TextureKind.PALACE_WALLPAPER
        }
        2 -> when {
            tx <= 7 && tz in 8..12 -> TextureKind.KITCHEN_WALL
            else -> TextureKind.ROYAL_WALL
        }
        3 -> TextureKind.ROYAL_WALL
        4 -> TextureKind.YELLOW_MAZE_WALL
        else -> TextureKind.DEAD_BARK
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
                val isGarden = floor == 1 && (tz <= 4 || (tx >= 22 && tz <= 8))
                val isMine = floor == 0 && (ch == 'm' || ch == 'W' || ch == 'g')
                val isLab = floor == 0 && ch == 'l'
                val isYellowMaze = floor == ManorMap.FLOOR_YELLOW_MAZE
                val isDarkForest = floor == ManorMap.FLOOR_DARK_FOREST

                if (ch == '#' || ch == 'Y') {
                    // Hidden-face culled solid masonry / Yellow Maze wall!
                    fun isSolidTile(ntx: Int, ntz: Int): Boolean {
                        val nc = ManorMap.tileAt(floor, ntx, ntz)
                        return nc == '#' || nc == 'Y'
                    }
                    val nSolid = isSolidTile(tx, tz - 1)
                    val sSolid = isSolidTile(tx, tz + 1)
                    val eSolid = isSolidTile(tx + 1, tz)
                    val wSolid = isSolidTile(tx - 1, tz)
                    val wallTex = if (ch == 'Y') TextureKind.YELLOW_MAZE_WALL else wallTextureFor(floor, tx, tz)
                    b(wallTex).addCulledBox(
                        cx, baseY + wallH * 0.5f, cz, s, wallH, s,
                        posY = isGarden,
                        negY = false,
                        negZ = !nSolid,
                        posZ = !sSolid,
                        posX = !eSolid,
                        negX = !wSolid
                    )
                } else if (ch == 'F' && isDarkForest) {
                    // Dark Forest outer perimeter: dense pine border trees instead of garden iron fence!
                    b(TextureKind.FOREST_GROUND).addFloorQuad(cx, baseY, cz, s, s)
                    b(TextureKind.DEAD_BARK).addCylinder(cx, baseY + 2.2f, cz, 0.34f, 0.20f, 4.4f, 7)
                    b(TextureKind.FOREST_GROUND).addCylinder(cx, baseY + 3.1f, cz, 1.35f, 0.22f, 2.2f, 7)
                    b(TextureKind.FOREST_GROUND).addCylinder(cx, baseY + 4.4f, cz, 1.05f, 0.14f, 1.8f, 7)
                } else if (ch == 'F') {
                    // Garden iron perimeter fence: properly aligned E-W, N-S, and 90-degree corner piers (ZERO flipped pieces!)
                    b(TextureKind.GARDEN_GRASS).addFloorQuad(cx, baseY, cz, s, s)
                    val fh = ManorMap.FENCE_HEIGHT
                    fun isFenceJoin(ntx: Int, ntz: Int): Boolean {
                        val nc = ManorMap.tileAt(floor, ntx, ntz)
                        return nc == 'F' || nc == 'G' || nc == '#'
                    }
                    val connE = isFenceJoin(tx + 1, tz)
                    val connW = isFenceJoin(tx - 1, tz)
                    val connN = isFenceJoin(tx, tz - 1)
                    val connS = isFenceJoin(tx, tz + 1)
                    val hasEW = connE || connW
                    val hasNS = connN || connS

                    if (hasEW && !hasNS) {
                        // Straight East-West fence run (Front/North garden boundary)
                        b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.24f, cz, s, 0.48f, 0.34f)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh - 0.08f, cz, s, 0.14f, 0.14f)
                        for (p in -2..2) {
                            val px = cx + p * 0.46f
                            b(TextureKind.RUSTED_IRON).addBox(px, baseY + fh * 0.5f, cz, 0.08f, fh, 0.08f)
                            b(TextureKind.RUSTED_IRON).addBox(px, baseY + fh + 0.09f, cz, 0.05f, 0.18f, 0.05f)
                        }
                        // Flanking stone gate piers next to Mountain Exit Gate ('G')
                        if (ManorMap.tileAt(floor, tx + 1, tz) == 'G') {
                            b(TextureKind.STONE_WALL).addBox(cx + s * 0.42f, baseY + fh * 0.52f, cz, 0.44f, fh + 0.18f, 0.44f)
                            b(TextureKind.STONE_WALL).addBox(cx + s * 0.42f, baseY + fh + 0.16f, cz, 0.54f, 0.12f, 0.54f)
                        }
                        if (ManorMap.tileAt(floor, tx - 1, tz) == 'G') {
                            b(TextureKind.STONE_WALL).addBox(cx - s * 0.42f, baseY + fh * 0.52f, cz, 0.44f, fh + 0.18f, 0.44f)
                            b(TextureKind.STONE_WALL).addBox(cx - s * 0.42f, baseY + fh + 0.16f, cz, 0.54f, 0.12f, 0.54f)
                        }
                    } else if (hasNS && !hasEW) {
                        // Straight North-South fence run (West & East garden boundaries — rotated 90 deg along Z!)
                        b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.24f, cz, 0.34f, 0.48f, s)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh - 0.08f, cz, 0.14f, 0.14f, s)
                        for (p in -2..2) {
                            val pz = cz + p * 0.46f
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh * 0.5f, pz, 0.08f, fh, 0.08f)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh + 0.09f, pz, 0.05f, 0.18f, 0.05f)
                        }
                    } else {
                        // Clean 90-degree stone corner pier with flush half-runs only toward connected sides
                        b(TextureKind.STONE_WALL).addBox(cx, baseY + fh * 0.52f, cz, 0.52f, fh + 0.18f, 0.52f)
                        b(TextureKind.STONE_WALL).addBox(cx, baseY + fh + 0.16f, cz, 0.62f, 0.12f, 0.62f)
                        val halfLen = s * 0.5f
                        if (connE) {
                            b(TextureKind.STONE_WALL).addBox(cx + halfLen * 0.5f, baseY + 0.24f, cz, halfLen, 0.48f, 0.34f)
                            b(TextureKind.RUSTED_IRON).addBox(cx + halfLen * 0.5f, baseY + fh - 0.08f, cz, halfLen, 0.14f, 0.14f)
                            for (p in 1..2) {
                                b(TextureKind.RUSTED_IRON).addBox(cx + p * 0.46f, baseY + fh * 0.5f, cz, 0.08f, fh, 0.08f)
                            }
                        }
                        if (connW) {
                            b(TextureKind.STONE_WALL).addBox(cx - halfLen * 0.5f, baseY + 0.24f, cz, halfLen, 0.48f, 0.34f)
                            b(TextureKind.RUSTED_IRON).addBox(cx - halfLen * 0.5f, baseY + fh - 0.08f, cz, halfLen, 0.14f, 0.14f)
                            for (p in 1..2) {
                                b(TextureKind.RUSTED_IRON).addBox(cx - p * 0.46f, baseY + fh * 0.5f, cz, 0.08f, fh, 0.08f)
                            }
                        }
                        if (connS) {
                            b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.24f, cz + halfLen * 0.5f, 0.34f, 0.48f, halfLen)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh - 0.08f, cz + halfLen * 0.5f, 0.14f, 0.14f, halfLen)
                            for (p in 1..2) {
                                b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh * 0.5f, cz + p * 0.46f, 0.08f, fh, 0.08f)
                            }
                        }
                        if (connN) {
                            b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.24f, cz - halfLen * 0.5f, 0.34f, 0.48f, halfLen)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh - 0.08f, cz - halfLen * 0.5f, 0.14f, 0.14f, halfLen)
                            for (p in 1..2) {
                                b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh * 0.5f, cz - p * 0.46f, 0.08f, fh, 0.08f)
                            }
                        }
                    }
                } else if (ch == 'X') {
                    // Permanently Blocked Alpha 2 Upper Staircase (x=10..11, z=10..11 facing North)
                    b(TextureKind.WOOD_FLOOR).addFloorQuad(cx, baseY, cz, s, s)
                    b(TextureKind.CEILING_STONE).addCeilingQuad(cx, baseY + wallH, cz, s, s)
                    val stepIdx = (tz - 10).coerceIn(0, 1)
                    for (k in 0..3) {
                        val sy = baseY + (stepIdx * 4 + k + 1) * 0.26f
                        val sz = (tz + (k + 0.5f) * 0.25f) * s
                        b(TextureKind.DARK_WOOD).addBox(cx, sy - 0.13f, sz, s * 0.94f, 0.26f, s * 0.26f)
                    }
                    if (tz == 10) {
                        val frontZ = (tz + 0.04f) * s
                        b(TextureKind.BARREL_WOOD).addBox(cx, baseY + 0.82f, frontZ, s * 0.98f, 0.24f, 0.14f)
                        b(TextureKind.BARREL_WOOD).addBox(cx, baseY + 1.56f, frontZ, s * 0.98f, 0.24f, 0.14f)
                        b(TextureKind.BARREL_WOOD).addBox(cx, baseY + 2.26f, frontZ, s * 0.98f, 0.22f, 0.14f)
                        b(TextureKind.RUSTED_IRON).addBox(cx - 0.75f, baseY + 1.45f, frontZ - 0.04f, 0.14f, 2.8f, 0.14f)
                        b(TextureKind.RUSTED_IRON).addBox(cx + 0.75f, baseY + 1.45f, frontZ - 0.04f, 0.14f, 2.8f, 0.14f)
                    }
                } else {
                    // Walkable floor surface (skip flat floor on 'V' down-stair cutout, and SEAL the 0.60m inter-floor slab skirt!)
                    if (ch != 'V') {
                        val floorTex = when {
                            ch == 'y' || isYellowMaze -> TextureKind.YELLOW_MAZE_FLOOR
                            ch == 'f' || isDarkForest -> TextureKind.FOREST_GROUND
                            ch == 'g' || ch == 'G' -> TextureKind.GARDEN_GRASS
                            isMine -> TextureKind.MINE_ROCK
                            isLab -> TextureKind.LAB_TILE
                            ch == 'k' -> TextureKind.KITCHEN_TILE
                            ch == ',' -> if (floor == 2 && tz == 7) TextureKind.CARPET_CRIMSON else TextureKind.WOOD_FLOOR
                            else -> TextureKind.BASEMENT_FLOOR
                        }
                        b(floorTex).addFloorQuad(cx, baseY, cz, s, s)
                    } else if (floor > 0) {
                        // Airtight 0.66m inter-floor stairwell masonry fascia walls around 'V' cutout — ZERO seeing under the floor!
                        val slabH = ManorMap.FLOOR_HEIGHT - ManorMap.WALL_HEIGHT + 0.06f
                        val slabY = baseY - slabH * 0.5f + 0.02f
                        val fasciaThick = 0.14f
                        if (ManorMap.tileAt(floor, tx - 1, tz) != 'V') {
                            b(TextureKind.STONE_WALL).addBox(cx - s * 0.5f - fasciaThick * 0.45f, slabY, cz, fasciaThick, slabH, s + 0.04f)
                        }
                        if (ManorMap.tileAt(floor, tx + 1, tz) != 'V') {
                            b(TextureKind.STONE_WALL).addBox(cx + s * 0.5f + fasciaThick * 0.45f, slabY, cz, fasciaThick, slabH, s + 0.04f)
                        }
                        if (ManorMap.tileAt(floor, tx, tz - 1) != 'V') {
                            b(TextureKind.STONE_WALL).addBox(cx, slabY, cz - s * 0.5f - fasciaThick * 0.45f, s + 0.04f, slabH, fasciaThick)
                        }
                        if (ManorMap.tileAt(floor, tx, tz + 1) != 'V') {
                            b(TextureKind.STONE_WALL).addBox(cx, slabY, cz + s * 0.5f + fasciaThick * 0.45f, s + 0.04f, slabH, fasciaThick)
                        }
                    }

                    // Secret Crouch-Only Wall Crawlhole ('c'): low 1.24m tunnel opening with solid masonry above & timber jambs!
                    if (ch == 'c') {
                        val crawlH = 1.24f
                        val topH = wallH - crawlH
                        val wallTex = wallTextureFor(floor, tx, tz)
                        b(wallTex).addBox(cx, baseY + crawlH + topH * 0.5f, cz, s - 0.01f, topH, s - 0.01f, uScale = 0.7f, vScale = 0.6f)
                        // North/South flanking masonry pillars leaving a 1.32m wide crawl opening along X
                        b(wallTex).addBox(cx, baseY + crawlH * 0.5f, cz - s * 0.40f, s - 0.01f, crawlH, s * 0.20f)
                        b(wallTex).addBox(cx, baseY + crawlH * 0.5f, cz + s * 0.40f, s - 0.01f, crawlH, s * 0.20f)
                        b(TextureKind.DARK_WOOD).addBox(cx, baseY + crawlH + 0.04f, cz, s + 0.04f, 0.10f, s * 0.64f)
                    }

                    // Ceiling surface (open sky in Garden, Dark Forest & outside Mine Canyon Exit; open ceiling above 'U' up-stairs!)
                    val openSky = isGarden || isDarkForest || (floor == 0 && ch == 'g')
                    if (!openSky && ch != 'U') {
                        val ceilTex = when {
                            isYellowMaze -> TextureKind.YELLOW_MAZE_WALL
                            isMine -> TextureKind.MINE_ROCK
                            else -> TextureKind.CEILING_STONE
                        }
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
                        if (tz == 4 && tx in 1..6) {
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 0.03f, cz - 0.52f, s, 0.05f, 0.09f)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 0.03f, cz + 0.52f, s, 0.05f, 0.09f)
                            b(TextureKind.DARK_WOOD).addBox(cx - 0.6f, baseY + 0.015f, cz, 0.22f, 0.03f, 1.45f)
                            b(TextureKind.DARK_WOOD).addBox(cx + 0.6f, baseY + 0.015f, cz, 0.22f, 0.03f, 1.45f)
                        }
                        if (tx % 2 == 0 && (tz == 3 || tz == 5)) {
                            b(TextureKind.DARK_WOOD).addBox(cx, baseY + wallH - 0.22f, cz, 0.26f, 0.26f, s)
                        }
                    }
                }
            }
        }

        // --- REAL 3D WALKABLE STAIRCASES (A, B, and newly unlocked Alpha 2 Staircase C!) ---
        if (floor == 0) {
            bakeStaircase(
                b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS),
                minX = 10f * s, maxX = 12f * s, startZ = 13f * s, endZ = 10f * s,
                startY = 0f, endY = ManorMap.FLOOR_HEIGHT, steps = 16
            )
        }
        if (floor == 1) {
            bakeStaircase(
                b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS),
                minX = 10f * s, maxX = 12f * s, startZ = 14f * s, endZ = 17f * s,
                startY = ManorMap.FLOOR_HEIGHT, endY = ManorMap.FLOOR_HEIGHT * 2f, steps = 16
            )
            bakeGardenTreesAndMountains(b(TextureKind.DEAD_BARK), b(TextureKind.GARDEN_GRASS), b(TextureKind.MOUNTAIN_ROCK), baseY)
        }
        if (floor == 2) {
            bakeStaircase(
                b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS),
                minX = 10f * s, maxX = 12f * s, startZ = 10f * s, endZ = 13f * s,
                startY = ManorMap.FLOOR_HEIGHT * 2f, endY = ManorMap.FLOOR_HEIGHT * 3f, steps = 16
            )
        }

        // --- FLOOR 2: 3 GRAND DINING TABLES WITH CANDELABRAS, GOBLETS, PLATES & CARVED CHAIRS ---
        for (dt in ManorMap.DINING_TABLES) {
            if (dt.floor == floor) {
                bakeDiningTable(
                    b(TextureKind.DARK_WOOD),
                    b(TextureKind.CARPET_CRIMSON),
                    b(TextureKind.GOLD_BRASS),
                    b(TextureKind.FABRIC_LINEN),
                    dt,
                    baseY
                )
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
            val (lx1, lz1) = ManorMap.tileCenter(ManorMap.LAB_BENCH_1_TILE.first, ManorMap.LAB_BENCH_1_TILE.second)
            val (lx2, lz2) = ManorMap.tileCenter(ManorMap.LAB_BENCH_2_TILE.first, ManorMap.LAB_BENCH_2_TILE.second)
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

        // --- ORNATE CIRCULAR GOTHIC RING CHANDELIERS (Firmly Ceiling-Anchored Brass Hoop — ZERO Cross Arms, ZERO Floating!) ---
        for (ch in ManorMap.CHANDELIERS) {
            if (ch.floor == floor) {
                val cy = baseY + wallH - 0.64f
                val rRing = ch.radius * 0.72f
                // Solid ceiling rosette dome + central vertical anchor rod down to ornate lower medallion
                b(TextureKind.GOLD_BRASS).addCylinder(ch.x, baseY + wallH - 0.05f, ch.z, 0.18f, 0.14f, 0.10f, 10)
                b(TextureKind.GOLD_BRASS).addCylinder(ch.x, baseY + wallH - 0.34f, ch.z, 0.036f, 0.032f, 0.64f, 8)
                b(TextureKind.GOLD_BRASS).addSphere(ch.x, cy, ch.z, 0.11f, 0.09f, 0.11f, 6, 10)
                // 3 evenly spaced (120°) outer suspension chains anchored flush into ceiling + radial struts
                for (k in 0 until 3) {
                    val ang = k * (2f * PI.toFloat() / 3f)
                    val rx = ch.x + cos(ang) * rRing
                    val rz = ch.z + sin(ang) * rRing
                    val mx = ch.x + cos(ang) * (rRing * 0.50f)
                    val mz = ch.z + sin(ang) * (rRing * 0.50f)
                    b(TextureKind.GOLD_BRASS).addCylinder(rx, baseY + wallH - 0.32f, rz, 0.020f, 0.020f, 0.64f, 6)
                    b(TextureKind.GOLD_BRASS).addSphere(mx, cy, mz, 0.06f, 0.035f, 0.06f, 4, 6)
                }
                // Continuous 12-segment wrought-brass circular hoop + 6 wax tapers
                val segs = 12
                for (i in 0 until segs) {
                    val ang = i * (2f * PI.toFloat() / segs)
                    val rx = ch.x + cos(ang) * rRing
                    val rz = ch.z + sin(ang) * rRing
                    b(TextureKind.GOLD_BRASS).addSphere(rx, cy, rz, 0.12f, 0.048f, 0.12f, 4, 8)
                }
                for (k in 0 until 6) {
                    val ang = k * (2f * PI.toFloat() / 6f)
                    val px = ch.x + cos(ang) * rRing
                    val pz = ch.z + sin(ang) * rRing
                    b(TextureKind.GOLD_BRASS).addCylinder(px, cy + 0.05f, pz, 0.055f, 0.075f, 0.04f, 8)
                    b(TextureKind.FABRIC_LINEN).addCylinder(px, cy + 0.16f, pz, 0.024f, 0.022f, 0.18f, 6)
                }
            }
        }
        // Floating wall torches & sconces completely removed — all palace lighting uses invisible hidden ambient lights!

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
                // Mattress, velvet coverlet, carved crest & plump rounded linen pillows
                lb(TextureKind.GOLD_BRASS).addBox(0f, 1.38f, -0.89f, 0.62f, 0.10f, 0.06f)
                lb(TextureKind.FABRIC_LINEN).addBox(0f, 0.42f, 0f, 1.38f, 0.18f, 1.72f)
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 0.48f, 0.20f, 1.42f, 0.14f, 1.24f)
                lb(TextureKind.FABRIC_LINEN).addSphere(-0.34f, 0.56f, -0.62f, 0.28f, 0.095f, 0.19f, 6, 10)
                lb(TextureKind.FABRIC_LINEN).addSphere(0.34f, 0.56f, -0.62f, 0.28f, 0.095f, 0.19f, 6, 10)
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
                // Carved Victorian mahogany & crimson velvet 2-seater settee with turned legs & plush cushions (front +Z)
                for (px in listOf(-0.68f, 0.68f)) {
                    for (pz in listOf(-0.28f, 0.28f)) {
                        lb(TextureKind.DARK_WOOD).addCylinder(px, 0.09f, pz, 0.036f, 0.048f, 0.18f, 8)
                    }
                }
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.22f, 0f, 1.50f, 0.12f, 0.68f)
                lb(TextureKind.CARPET_CRIMSON).addSphere(-0.33f, 0.36f, 0.04f, 0.35f, 0.11f, 0.29f, 6, 10)
                lb(TextureKind.CARPET_CRIMSON).addSphere(0.33f, 0.36f, 0.04f, 0.35f, 0.11f, 0.29f, 6, 10)
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 0.68f, -0.25f, 1.42f, 0.54f, 0.16f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.96f, -0.27f, 1.48f, 0.08f, 0.10f)
                // Rolled padded armrests
                lb(TextureKind.CARPET_CRIMSON).addBox(-0.70f, 0.48f, 0.02f, 0.14f, 0.28f, 0.62f)
                lb(TextureKind.CARPET_CRIMSON).addBox(0.70f, 0.48f, 0.02f, 0.14f, 0.28f, 0.62f)
                lb(TextureKind.CARPET_CRIMSON).addSphere(-0.70f, 0.62f, 0.02f, 0.095f, 0.095f, 0.32f, 6, 8)
                lb(TextureKind.CARPET_CRIMSON).addSphere(0.70f, 0.62f, 0.02f, 0.095f, 0.095f, 0.32f, 6, 8)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 0.98f, -0.24f, 0.38f, 0.07f, 0.05f)
            }
            DecorKind.ARMCHAIR -> {
                // Plush gothic reading armchair with turned legs & sculpted cushion (front +Z)
                for (px in listOf(-0.30f, 0.30f)) {
                    for (pz in listOf(-0.26f, 0.26f)) {
                        lb(TextureKind.DARK_WOOD).addCylinder(px, 0.09f, pz, 0.032f, 0.042f, 0.18f, 8)
                    }
                }
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.22f, 0f, 0.72f, 0.10f, 0.66f)
                lb(TextureKind.CARPET_CRIMSON).addSphere(0f, 0.36f, 0.04f, 0.31f, 0.11f, 0.28f, 6, 10)
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 0.66f, -0.24f, 0.66f, 0.52f, 0.14f)
                lb(TextureKind.DARK_WOOD).addBox(-0.34f, 0.48f, 0.02f, 0.09f, 0.28f, 0.58f)
                lb(TextureKind.DARK_WOOD).addBox(0.34f, 0.48f, 0.02f, 0.09f, 0.28f, 0.58f)
                lb(TextureKind.CARPET_CRIMSON).addSphere(-0.34f, 0.62f, 0.02f, 0.068f, 0.062f, 0.30f, 5, 8)
                lb(TextureKind.CARPET_CRIMSON).addSphere(0.34f, 0.62f, 0.02f, 0.068f, 0.062f, 0.30f, 5, 8)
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
                // Tall antique gothic pendulum grandfather clock with carved pediment & brass finial (front +Z)
                lb(TextureKind.DARK_WOOD).addFrustumBox(0f, 0.18f, 0f, 0.66f, 0.44f, 0.58f, 0.40f, 0.36f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 1.04f, 0f, 0.48f, 1.38f, 0.34f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 1.94f, 0.01f, 0.62f, 0.46f, 0.40f)
                lb(TextureKind.DARK_WOOD).addFrustumBox(0f, 2.24f, 0.02f, 0.70f, 0.44f, 0.42f, 0.32f, 0.18f)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 2.38f, 0.02f, 0.036f, 0.016f, 0.12f, 8)
                lb(TextureKind.GOLD_BRASS).addSphere(0f, 2.46f, 0.02f, 0.044f, 0.044f, 0.044f, 5, 8)
                // Brass clock face bezel, ivory dial, hands & swinging pendulum bob
                lb(TextureKind.GOLD_BRASS).addBox(0f, 1.94f, 0.215f, 0.38f, 0.34f, 0.03f)
                lb(TextureKind.FABRIC_LINEN).addSphere(0f, 1.94f, 0.232f, 0.145f, 0.145f, 0.014f, 5, 12)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 1.02f, 0.18f, 0.035f, 0.78f, 0.02f)
                lb(TextureKind.GOLD_BRASS).addSphere(0f, 0.68f, 0.19f, 0.092f, 0.092f, 0.028f, 6, 10)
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
                // Cast-iron Victorian manor cooking range with 4 iron burners, brass towel rail, stovepipe & copper cauldron (front +Z)
                lb(TextureKind.RUSTED_IRON).addBox(0f, 0.44f, 0f, 1.32f, 0.88f, 0.72f)
                lb(TextureKind.SAFE_METAL).addBox(0f, 0.90f, 0f, 1.38f, 0.06f, 0.76f)
                // Four circular cast-iron stove burner grates
                for (bx in listOf(-0.34f, 0.28f)) {
                    for (bz in listOf(-0.16f, 0.16f)) {
                        lb(TextureKind.RUSTED_IRON).addCylinder(bx, 0.945f, bz, 0.13f, 0.12f, 0.026f, 10)
                    }
                }
                lb(TextureKind.GOLD_BRASS).addBox(-0.28f, 0.44f, 0.38f, 0.44f, 0.36f, 0.04f)
                lb(TextureKind.GOLD_BRASS).addBox(0.32f, 0.44f, 0.38f, 0.38f, 0.36f, 0.04f)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 0.86f, 0.41f, 1.26f, 0.035f, 0.035f)
                lb(TextureKind.RUSTED_IRON).addCylinder(-0.42f, 1.95f, -0.22f, 0.11f, 0.11f, 2.10f, 10)
                lb(TextureKind.GOLD_BRASS).addCylinder(0.28f, 1.09f, 0.14f, 0.21f, 0.17f, 0.28f, 12)
                lb(TextureKind.GOLD_BRASS).addSphere(0.28f, 1.24f, 0.14f, 0.17f, 0.055f, 0.17f, 5, 10)
            }
            DecorKind.FLOOR_CANDELABRA -> {
                // Tall wrought-brass gothic standing candle bowl (circular dish + 3 triangular candles — ZERO cross!)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.06f, 0f, 0.24f, 0.12f, 0.12f, 10)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.80f, 0f, 0.046f, 0.036f, 1.44f, 8)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 1.54f, 0f, 0.08f, 0.22f, 0.10f, 12)
                for (k in 0 until 3) {
                    val ang = k * (2f * PI.toFloat() / 3f)
                    val cx = cos(ang) * 0.11f
                    val cz = sin(ang) * 0.11f
                    lb(TextureKind.FABRIC_LINEN).addCylinder(cx, 1.68f, cz, 0.026f, 0.024f, 0.22f, 6)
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
            DecorKind.NOSFERATU_STATUE_1 -> {
                // Gothic Stone Pedestal + Nosferatu gripping high billowing cloak (ZERO CROSSES!)
                lb(TextureKind.STATUE_STONE).addBox(0f, 0.16f, 0f, 1.18f, 0.32f, 1.18f)
                lb(TextureKind.STATUE_STONE).addFrustumBox(0f, 0.62f, 0f, 0.94f, 0.94f, 0.78f, 0.78f, 0.62f)
                lb(TextureKind.STATUE_STONE).addBox(0f, 0.96f, 0f, 0.96f, 0.08f, 0.96f)
                // Cloak body, tall collar, stoic vampire head & folded gripping hands
                lb(TextureKind.STATUE_STONE).addCylinder(0f, 1.56f, 0f, 0.38f, 0.24f, 1.12f, 10)
                lb(TextureKind.STATUE_STONE).addFrustumBox(0f, 2.26f, -0.06f, 0.42f, 0.16f, 0.54f, 0.14f, 0.34f)
                lb(TextureKind.STATUE_STONE).addSphere(0f, 2.38f, 0.04f, 0.15f, 0.21f, 0.16f, 6, 10)
                lb(TextureKind.STATUE_STONE).addBox(-0.22f, 1.88f, 0.12f, 0.14f, 0.36f, 0.16f)
                lb(TextureKind.STATUE_STONE).addBox(0.22f, 1.88f, 0.12f, 0.14f, 0.36f, 0.16f)
            }
            DecorKind.NOSFERATU_STATUE_2 -> {
                // Gothic Stone Pedestal + Nosferatu reaching forward with menacing vampire claws (ZERO CROSSES!)
                lb(TextureKind.STATUE_STONE).addBox(0f, 0.16f, 0f, 1.18f, 0.32f, 1.18f)
                lb(TextureKind.STATUE_STONE).addCylinder(0f, 0.62f, 0f, 0.48f, 0.42f, 0.64f, 8)
                lb(TextureKind.STATUE_STONE).addBox(0f, 0.96f, 0f, 0.94f, 0.08f, 0.94f)
                lb(TextureKind.STATUE_STONE).addCylinder(0f, 1.54f, 0f, 0.34f, 0.25f, 1.08f, 10)
                lb(TextureKind.STATUE_STONE).addFrustumBox(0f, 2.20f, -0.14f, 0.56f, 0.10f, 0.72f, 0.10f, 0.88f)
                lb(TextureKind.STATUE_STONE).addSphere(0f, 2.34f, 0.08f, 0.15f, 0.20f, 0.16f, 6, 10)
                // Outstretched menacing arms reaching toward +Z
                lb(TextureKind.STATUE_STONE).addBox(-0.28f, 2.02f, 0.30f, 0.13f, 0.14f, 0.58f)
                lb(TextureKind.STATUE_STONE).addBox(0.28f, 2.02f, 0.30f, 0.13f, 0.14f, 0.58f)
            }
            DecorKind.NOSFERATU_STATUE_3 -> {
                // Gothic Pedestal + Crouching Gargoyle-Pose Nosferatu with flared bat-cloak wings (ZERO CROSSES!)
                lb(TextureKind.STATUE_STONE).addBox(0f, 0.18f, 0f, 1.12f, 0.36f, 1.12f)
                lb(TextureKind.STATUE_STONE).addFrustumBox(0f, 0.74f, 0f, 0.88f, 0.88f, 0.72f, 0.72f, 0.78f)
                // Crouched stone torso & head leaning forward
                lb(TextureKind.STATUE_STONE).addBox(0f, 1.48f, 0.06f, 0.44f, 0.52f, 0.36f)
                lb(TextureKind.STATUE_STONE).addSphere(0f, 1.94f, 0.18f, 0.16f, 0.20f, 0.17f, 6, 10)
                // Swept sculptural cloak wings curving behind
                lb(TextureKind.STATUE_STONE).addFrustumBox(-0.46f, 1.72f, -0.16f, 0.48f, 0.10f, 0.18f, 0.08f, 0.86f)
                lb(TextureKind.STATUE_STONE).addFrustumBox(0.46f, 1.72f, -0.16f, 0.48f, 0.10f, 0.18f, 0.08f, 0.86f)
                lb(TextureKind.STATUE_STONE).addBox(-0.24f, 1.24f, 0.24f, 0.14f, 0.34f, 0.14f)
                lb(TextureKind.STATUE_STONE).addBox(0.24f, 1.24f, 0.24f, 0.14f, 0.34f, 0.14f)
            }
            DecorKind.GARDEN_TREE -> {
                lb(TextureKind.DEAD_BARK).addCylinder(0f, 1.75f, 0f, 0.26f, 0.16f, 3.5f, 8)
                lb(TextureKind.DEAD_BARK).addBox(0.42f, 2.85f, 0.12f, 0.95f, 0.16f, 0.16f)
                lb(TextureKind.DEAD_BARK).addBox(-0.40f, 2.65f, -0.10f, 0.88f, 0.15f, 0.15f)
                lb(TextureKind.GARDEN_GRASS).addSphere(0f, 3.55f, 0f, 1.35f, 0.90f, 1.35f, 5, 8)
            }
            DecorKind.GARDEN_BUSH -> {
                lb(TextureKind.GARDEN_GRASS).addSphere(0f, 0.42f, 0f, 0.72f, 0.50f, 0.72f, 5, 8)
                lb(TextureKind.GARDEN_GRASS).addSphere(0.38f, 0.34f, 0.18f, 0.48f, 0.38f, 0.48f, 4, 7)
                lb(TextureKind.GARDEN_GRASS).addSphere(-0.34f, 0.32f, -0.16f, 0.46f, 0.36f, 0.46f, 4, 7)
            }
            DecorKind.FOREST_TREE -> {
                // Towering dark nocturnal spruce/pine tree for Part 2 Dark Forest
                lb(TextureKind.DEAD_BARK).addCylinder(0f, 2.1f, 0f, 0.28f, 0.16f, 4.2f, 7)
                lb(TextureKind.FOREST_GROUND).addCylinder(0f, 2.35f, 0f, 1.48f, 0.26f, 1.95f, 8)
                lb(TextureKind.FOREST_GROUND).addCylinder(0f, 3.60f, 0f, 1.18f, 0.20f, 1.75f, 8)
                lb(TextureKind.FOREST_GROUND).addCylinder(0f, 4.75f, 0f, 0.82f, 0.08f, 1.45f, 8)
            }
            DecorKind.STAIR_RAILING -> {
                // Solid carved oak & iron safety railing guarding Floor 1 Staircase A opening (prevents accidental falls!)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.96f, 0f, 2.18f, 0.10f, 0.12f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.12f, 0f, 2.18f, 0.16f, 0.14f)
                for (bx in listOf(-0.98f, -0.50f, 0f, 0.50f, 0.98f)) {
                    lb(TextureKind.RUSTED_IRON).addCylinder(bx, 0.54f, 0f, 0.04f, 0.036f, 0.84f, 6)
                }
                lb(TextureKind.GOLD_BRASS).addSphere(-0.98f, 1.06f, 0f, 0.065f, 0.065f, 0.065f, 4, 6)
                lb(TextureKind.GOLD_BRASS).addSphere(0.98f, 1.06f, 0f, 0.065f, 0.065f, 0.065f, 4, 6)
            }
            DecorKind.STAIR_DROP_MARKER -> {
                // Deliberate marked drop-down gap onto Staircase A (flanking brass posts + amber floor edge threshold)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 0.03f, 0f, 1.10f, 0.05f, 0.22f)
                lb(TextureKind.DARK_WOOD).addCylinder(-0.56f, 0.52f, 0f, 0.06f, 0.055f, 1.04f, 6)
                lb(TextureKind.DARK_WOOD).addCylinder(0.56f, 0.52f, 0f, 0.06f, 0.055f, 1.04f, 6)
                lb(TextureKind.ITEM_GOLD).addSphere(-0.56f, 1.08f, 0f, 0.07f, 0.07f, 0.07f, 4, 6)
                lb(TextureKind.ITEM_GOLD).addSphere(0.56f, 1.08f, 0f, 0.07f, 0.07f, 0.07f, 4, 6)
            }
            DecorKind.WALL_CLUE_SIGN -> {
                // Color-coded Disc Sequence Clue Plaque (Red #1, Blue #2, Green #3, Gold #4)
                val (clueTex, count) = when {
                    dp.id.endsWith("1") -> TextureKind.ITEM_RED to 1
                    dp.id.endsWith("2") -> TextureKind.ITEM_CYAN to 2
                    dp.id.endsWith("3") -> TextureKind.GHOST_GREEN to 3
                    else -> TextureKind.ITEM_GOLD to 4
                }
                lb(TextureKind.DARK_WOOD).addBox(0f, 1.62f, 0.04f, 0.92f, 0.58f, 0.06f)
                lb(clueTex).addBox(0f, 1.62f, 0.08f, 0.78f, 0.44f, 0.03f)
                // Raised brass tally numerals (1, 2, 3, or 4 vertical bars) so players can visually read the disc order!
                val startX = -((count - 1) * 0.14f) * 0.5f
                for (k in 0 until count) {
                    lb(TextureKind.GOLD_BRASS).addBox(startX + k * 0.14f, 1.62f, 0.105f, 0.055f, 0.26f, 0.025f)
                }
            }
            DecorKind.CROUCH_TUNNEL_ARCH -> {
                lb(TextureKind.DARK_WOOD).addBox(0f, 1.26f, 0f, 1.46f, 0.10f, 0.24f)
                lb(TextureKind.DARK_WOOD).addBox(-0.68f, 0.62f, 0f, 0.12f, 1.24f, 0.22f)
                lb(TextureKind.DARK_WOOD).addBox(0.68f, 0.62f, 0f, 0.12f, 1.24f, 0.22f)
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
            val topY = startY + (i + 1) * dy
            val sz = startZ + (i + 0.5f) * dz
            // Solid full-depth riser block down to startY (prevents ANY seeing under or between stair steps!)
            val stepH = (topY - startY).coerceAtLeast(dy)
            wood.addBox(midX, startY + stepH * 0.5f, sz, width - 0.06f, stepH, absDz + 0.04f)
            // Carved overhanging wooden step nosing + plush crimson carpet runner
            wood.addBox(midX, topY - 0.03f, sz, width - 0.02f, 0.06f, absDz + 0.07f)
            carpet.addBox(midX, topY + 0.015f, sz, width * 0.58f, 0.028f, absDz + 0.04f)
            // Brass banister balusters & handrail blocks
            if (i % 3 == 0 || i == steps - 1) {
                brass.addCylinder(minX + 0.12f, topY + 0.50f, sz, 0.040f, 0.032f, 1.00f, 8)
                brass.addCylinder(maxX - 0.12f, topY + 0.50f, sz, 0.040f, 0.032f, 1.00f, 8)
                brass.addSphere(minX + 0.12f, topY + 1.02f, sz, 0.052f, 0.052f, 0.052f, 5, 8)
                brass.addSphere(maxX - 0.12f, topY + 1.02f, sz, 0.052f, 0.052f, 0.052f, 5, 8)
            }
            wood.addBox(minX + 0.12f, topY + 0.96f, sz, 0.09f, 0.07f, absDz + 0.08f)
            wood.addBox(maxX - 0.12f, topY + 0.96f, sz, 0.09f, 0.07f, absDz + 0.08f)
        }
    }

    private fun bakeDiningTable(
        wood: MeshBuilder, runner: MeshBuilder, brass: MeshBuilder, linen: MeshBuilder,
        dt: ManorMap.DiningTableSpec, baseY: Float
    ) {
        // Beveled royal oak banquet tabletop + lower apron skirt
        wood.addFrustumBox(dt.cx, baseY + 0.87f, dt.cz, dt.width - 0.08f, dt.length - 0.08f, dt.width, dt.length, 0.11f)
        wood.addBox(dt.cx, baseY + 0.77f, dt.cz, dt.width - 0.18f, 0.10f, dt.length - 0.18f)
        runner.addBox(dt.cx, baseY + 0.935f, dt.cz, dt.width * 0.42f, 0.022f, dt.length * 0.94f)
        // Turned cylindrical oak table legs with brass foot collars
        val legOffX = dt.width * 0.40f
        val legOffZ = dt.length * 0.42f
        for (sx in listOf(-legOffX, legOffX)) {
            for (sz in listOf(-legOffZ, legOffZ)) {
                wood.addCylinder(dt.cx + sx, baseY + 0.41f, dt.cz + sz, 0.062f, 0.082f, 0.82f, 10)
                brass.addCylinder(dt.cx + sx, baseY + 0.04f, dt.cz + sz, 0.072f, 0.068f, 0.08f, 8)
            }
        }
        // Ornate circular brass candle bowls with triangular clusters of wax tapers (ZERO cross/T bars!)
        for (czOff in listOf(-dt.length * 0.25f, 0f, dt.length * 0.25f)) {
            brass.addCylinder(dt.cx, baseY + 0.99f, dt.cz + czOff, 0.12f, 0.07f, 0.09f, 10)
            brass.addCylinder(dt.cx, baseY + 1.07f, dt.cz + czOff, 0.07f, 0.18f, 0.08f, 12)
            for (k in 0 until 3) {
                val ang = k * (2f * PI.toFloat() / 3f)
                val cx = dt.cx + cos(ang) * 0.085f
                val cz = dt.cz + czOff + sin(ang) * 0.085f
                val h = if (k == 0) 0.26f else 0.19f
                linen.addCylinder(cx, baseY + 1.10f + h * 0.5f, cz, 0.022f, 0.020f, h, 6)
            }
        }
        // Carved high-back dining chairs (4 slender legs, upholstered seat, tall slatted backrest) + place settings!
        val chairCount = if (dt.isCenterRoyal) 4 else 3
        for (i in 0 until chairCount) {
            val zPos = dt.cz - dt.length * 0.36f + i * (dt.length * 0.72f / (chairCount - 1).coerceAtLeast(1))
            for (side in listOf(-1f, 1f)) {
                val cx = dt.cx + side * (dt.width * 0.5f + 0.38f)
                // Seat frame & crimson velvet cushion
                wood.addBox(cx, baseY + 0.46f, zPos, 0.44f, 0.06f, 0.44f)
                runner.addBox(cx, baseY + 0.505f, zPos, 0.38f, 0.04f, 0.38f)
                // 4 turned slender chair legs
                for (lx in listOf(-0.18f, 0.18f)) {
                    for (lz in listOf(-0.18f, 0.18f)) {
                        wood.addCylinder(cx + lx, baseY + 0.23f, zPos + lz, 0.024f, 0.028f, 0.46f, 6)
                    }
                }
                // Carved tall gothic backrest uprights + top rail + velvet center pad
                wood.addBox(cx + side * 0.20f, baseY + 0.88f, zPos - 0.18f, 0.05f, 0.84f, 0.05f)
                wood.addBox(cx + side * 0.20f, baseY + 0.88f, zPos + 0.18f, 0.05f, 0.84f, 0.05f)
                wood.addBox(cx + side * 0.20f, baseY + 1.28f, zPos, 0.06f, 0.10f, 0.44f)
                runner.addBox(cx + side * 0.19f, baseY + 0.92f, zPos, 0.055f, 0.56f, 0.28f)
                // Table place setting: porcelain plate & brass wine goblet!
                val plateX = dt.cx + side * (dt.width * 0.32f)
                linen.addCylinder(plateX, baseY + 0.945f, zPos, 0.13f, 0.14f, 0.022f, 10)
                brass.addCylinder(plateX - side * 0.06f, baseY + 1.01f, zPos + 0.13f, 0.035f, 0.048f, 0.13f, 8)
            }
        }
    }

    private fun bakeGardenTreesAndMountains(bark: MeshBuilder, grass: MeshBuilder, mountain: MeshBuilder, baseY: Float) {
        val treeTiles = listOf(2 to 1, 7 to 3, 15 to 3, 21 to 1, 20 to 4, 3 to 4)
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
        // Photorealistic starry storm-cloud night skybox dome
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, camX, camY - 10f, camZ)
        Matrix.rotateM(mMat, 0, -90f, 0f, 1f, 0f)
        drawCallback(skyDome, TextureKind.SKYBOX_NIGHT, mMat, 1f, 1f, 1f)

        // Properly proportioned, distortion-free gothic full moon with subtle silver-blue halo
        // Placed high in the northern moonlit sky (~5.2 deg lunar disc diameter — atmospheric & realistic!)
        val moonDist = 68f
        val dirX = -0.22f
        val dirY = 0.44f
        val dirZ = -0.87f
        val yawToCam = kotlin.math.atan2(-dirX, -dirZ) * (180f / PI.toFloat())
        val pitchToCam = kotlin.math.asin(dirY.coerceIn(-0.98f, 0.98f)) * (180f / PI.toFloat())
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, camX + dirX * moonDist, camY + dirY * moonDist, camZ + dirZ * moonDist)
        Matrix.rotateM(mMat, 0, yawToCam, 0f, 1f, 0f)
        Matrix.rotateM(mMat, 0, pitchToCam, 1f, 0f, 0f)
        Matrix.scaleM(mMat, 0, 10.6f, 10.6f, 1f)
        drawAlphaCallback(moonQuad, TextureKind.MOON_REALISTIC, mMat, 0.96f, 0.97f, 1.0f, 1.0f)

        // Drifting moonlit volumetric cloud layer on Medium/High shader quality
        if (shaderQuality >= 1) {
            Matrix.setIdentityM(mMat, 0)
            Matrix.translateM(mMat, 0, camX, camY - 8f, camZ)
            Matrix.rotateM(mMat, 0, (timeSec * 0.55f) % 360f, 0f, 1f, 0f)
            drawAlphaCallback(skyCloudDome, TextureKind.SKY_CLOUDS, mMat, 0.88f, 0.92f, 1.0f, 0.30f)
        }
        setUnlit(false)
    }

    fun drawTorchFlames(floor: Int, timeSec: Float) {
        // Floating torch flames intentionally removed — palace uses pure grounded props & invisible hidden lights.
        @Suppress("UNUSED_EXPRESSION")
        floor
        @Suppress("UNUSED_EXPRESSION")
        timeSec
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

        setSpecPower(if (door.isIronBars || door.isForestExitGate) 0.52f else 0.24f)
        val mesh = if (door.isIronBars || door.isForestExitGate) doorIronLeaf else doorWoodLeaf
        val tex = when {
            door.isMazePortal -> TextureKind.YELLOW_MAZE_WALL
            door.isForestExitGate -> TextureKind.RUSTED_IRON
            door.isMountainGate -> TextureKind.RUSTED_IRON
            door.isIronBars -> TextureKind.RUSTED_IRON
            else -> TextureKind.ORNATE_DOOR
        }
        val tintR = if (door.isMazePortal) 1.0f else if (door.isBetaLocked) 0.72f else 1f
        val tintG = if (door.isMazePortal) 0.92f else if (door.isBetaLocked) 0.64f else 1f
        val tintB = if (door.isMazePortal) 0.48f else if (door.isBetaLocked) 0.66f else 1f
        drawCallback(mesh, tex, mMat, tintR, tintG, tintB)
        if (!door.isIronBars && !door.isForestExitGate) {
            setSpecPower(0.88f)
            drawCallback(doorWoodHardware, TextureKind.GOLD_BRASS, mMat, 1f, 0.92f, 0.56f)
        }

        // Metal barrier bars bolted across Garden Service Door until cut with PLIERS!
        if (door.isMetalBarred) {
            Matrix.setIdentityM(subMat, 0)
            Matrix.translateM(subMat, 0, cx, baseY + 1.25f, cz + 0.18f)
            Matrix.scaleM(subMat, 0, 1.48f, 0.14f, 0.10f)
            drawCallback(unitCube, TextureKind.HAZARD_WIRE, subMat, 1f, 0.72f, 0.32f)
        }
        // Horizontal iron lock bands on Beta Sealed Doors (ZERO cross shapes!)
        if (door.isBetaLocked) {
            for (barY in listOf(0.82f, 1.56f)) {
                Matrix.setIdentityM(subMat, 0)
                Matrix.translateM(subMat, 0, cx, baseY + barY, cz)
                if (door.isVerticalAxis) Matrix.rotateM(subMat, 0, 90f, 0f, 1f, 0f)
                Matrix.scaleM(subMat, 0, 1.42f, 0.12f, 0.24f)
                drawCallback(unitCube, TextureKind.RUSTED_IRON, subMat, 0.84f, 0.74f, 0.66f)
            }
        }
        // Glowing emerald moonlit beacons atop Part 2 Forest Exit Gate
        if (door.isForestExitGate) {
            setUnlit(true)
            drawBoxWorld(TextureKind.GHOST_GREEN, cx - 0.65f, baseY + 2.42f, cz, 0.22f, 0.22f, 0.22f, 0.45f, 1.0f, 0.72f)
            drawBoxWorld(TextureKind.GHOST_GREEN, cx + 0.65f, baseY + 2.42f, cz, 0.22f, 0.22f, 0.22f, 0.45f, 1.0f, 0.72f)
            setUnlit(false)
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
        val cartShiftX = if (puzzle.minecartMoved) 2.6f else 0f
        drawContactShadow(mcx + cartShiftX, baseY, mcz, 1.75f, 2.05f, 0.56f)
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, mcx + cartShiftX, baseY, mcz)
        setSpecPower(0.48f)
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

    fun drawFurniture(furn: InteractiveFurniture, timeSec: Float, puzzle: PuzzleProgress = PuzzleProgress()) {
        val baseY = ManorMap.floorBaseY(furn.floor)
        val yawDeg = furn.facingYaw * (180f / PI.toFloat())

        // Grounded soft contact shadow under interactive furniture
        if (furn.kind != FurnitureKind.ALPHA2_SIGN &&
            furn.kind != FurnitureKind.BETA_DOOR_SIGN &&
            furn.kind != FurnitureKind.BOOKSHELF_SECRET &&
            furn.kind != FurnitureKind.CLUE_PAINTING &&
            furn.kind != FurnitureKind.GENIE_NPC
        ) {
            val sx = if (furn.kind == FurnitureKind.LAB_APPARATUS) 1.65f else 1.25f
            val sz = if (furn.kind == FurnitureKind.LAB_APPARATUS) 1.05f else 0.92f
            drawContactShadow(furn.worldX, baseY, furn.worldZ, sx, sz, 0.48f)
        }

        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, furn.worldX, baseY, furn.worldZ)
        Matrix.rotateM(mMat, 0, yawDeg, 0f, 1f, 0f)
        setSpecPower(0.26f)

        when (furn.kind) {
            FurnitureKind.DRAWER -> {
                // Waist-low gothic dresser (0.72m tall) + brass handles + outward-sliding upper tray!
                drawCallback(drawerCabinetShell, TextureKind.DARK_WOOD, mMat, 1f, 1f, 1f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 0.235f, 0.02f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                setSpecPower(0.75f)
                drawCallback(drawerBrassKnob, TextureKind.GOLD_BRASS, subMat, 1f, 0.92f, 0.60f)
                setSpecPower(0.24f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 0.515f, furn.openProgress * 0.36f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(drawerTrayMesh, TextureKind.ORNATE_DOOR, subMat, 0.98f, 0.92f, 0.85f)
                setSpecPower(0.75f)
                drawCallback(drawerBrassKnob, TextureKind.GOLD_BRASS, subMat, 1f, 0.92f, 0.60f)
            }
            FurnitureKind.CABINET -> {
                drawCallback(cabinetShell, TextureKind.DARK_WOOD, mMat, 1f, 1f, 1f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.38f, 0f, 0.24f)
                Matrix.rotateM(tmpMat, 0, -furn.openProgress * 105f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(cabinetDoorLeaf, TextureKind.ORNATE_DOOR, subMat, 0.96f, 0.91f, 0.86f)
                setSpecPower(0.75f)
                drawCallback(cabinetDoorKnob, TextureKind.GOLD_BRASS, subMat, 1f, 0.90f, 0.52f)
            }
            FurnitureKind.CHEST -> {
                // Iron-banded gothic chest + curved barrel-vaulted lid lifting cleanly!
                drawCallback(chestBaseMesh, TextureKind.BARREL_WOOD, mMat, 1f, 1f, 1f)
                setSpecPower(0.65f)
                drawCallback(chestIronTrimMesh, TextureKind.RUSTED_IRON, mMat, 0.86f, 0.82f, 0.80f)
                setSpecPower(0.26f)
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
            FurnitureKind.LAB_SAFE -> {
                // Floor 0 Ancient Laboratory Emerald-Armored Safe (unlocked with Lab Safe Key from Record Player!)
                setSpecPower(0.62f)
                drawCallback(safeBodyMesh, TextureKind.SAFE_METAL, mMat, 0.32f, 0.78f, 0.64f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.36f, 0f, 0.31f)
                Matrix.rotateM(tmpMat, 0, -furn.openProgress * 108f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(safeDoorMesh, TextureKind.SAFE_METAL, subMat, 0.36f, 0.86f, 0.70f)
                drawCallback(safeDialMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.88f, 0.42f)
            }
            FurnitureKind.BOOKSHELF_SECRET -> {
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, furn.openProgress * 0.72f, 1.35f, 0f)
                Matrix.scaleM(tmpMat, 0, 1.25f, 2.70f, 0.54f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(unitCube, TextureKind.BOOKSHELF, subMat, 1.0f, 0.94f, 0.88f)
            }
            FurnitureKind.CLUE_PAINTING -> {
                // Ornate gothic wall portrait that slides smoothly aside to expose hidden Musical Disc!
                val slideX = furn.openProgress * 0.74f
                drawSubBox(mMat, TextureKind.DARK_WOOD, 0f, 1.52f, 0.01f, 0.52f, 0.52f, 0.04f, 0.32f, 0.24f, 0.20f)
                drawSubBox(mMat, TextureKind.GOLD_BRASS, slideX, 1.54f, 0.06f, 1.02f, 1.18f, 0.06f, 1.0f, 0.88f, 0.48f)
                drawSubBox(mMat, TextureKind.GOTHIC_PORTRAIT, slideX, 1.54f, 0.10f, 0.84f, 1.00f, 0.025f, 0.95f, 0.90f, 0.86f)
            }
            FurnitureKind.RECORD_PLAYER -> {
                // Antique Floor 3 Mahogany Gramophone & Spinning Vinyl Turntable + 4 Progress Lights!
                drawSubBox(mMat, TextureKind.DARK_WOOD, 0f, 0.42f, 0f, 0.86f, 0.84f, 0.68f, 0.94f, 0.88f, 0.82f)
                drawSubBox(mMat, TextureKind.GOLD_BRASS, 0f, 0.86f, 0f, 0.88f, 0.05f, 0.70f, 1.0f, 0.88f, 0.46f)
                // Spinning vinyl platter
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.08f, 0.91f, 0f)
                Matrix.rotateM(tmpMat, 0, (timeSec * (if (puzzle.discsPlacedCount > 0) 95f else 10f)) % 360f, 0f, 1f, 0f)
                Matrix.scaleM(tmpMat, 0, 0.42f, 0.03f, 0.42f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(unitCylinder, TextureKind.VAMPIRE_HAIR, subMat, 0.16f, 0.16f, 0.20f)
                // Brass gramophone horn & tonearm
                setSpecPower(0.88f)
                drawSubCyl(mMat, TextureKind.GOLD_BRASS, 0.24f, 1.04f, -0.14f, 0.07f, 0.34f, 0.07f, 1.0f, 0.88f, 0.42f)
                drawSubCyl(mMat, TextureKind.GOLD_BRASS, 0.22f, 1.28f, -0.02f, 0.36f, 0.34f, 0.36f, 1.0f, 0.90f, 0.46f)
                // 4 color-coded progress lamps (Red #1, Blue #2, Green #3, Gold #4)
                setUnlit(true)
                val lampColors = listOf(
                    Triple(1.0f, 0.24f, 0.22f),
                    Triple(0.24f, 0.76f, 1.0f),
                    Triple(0.26f, 0.96f, 0.44f),
                    Triple(1.0f, 0.84f, 0.22f)
                )
                for (i in 0 until 4) {
                    val lit = i < puzzle.discsPlacedCount
                    val (lr, lg, lb) = lampColors[i]
                    val mult = if (lit) 1.0f else 0.20f
                    drawSubBox(mMat, TextureKind.ITEM_GOLD, -0.24f + i * 0.16f, 0.74f, 0.36f, 0.08f, 0.08f, 0.04f, lr * mult, lg * mult, lb * mult)
                }
                setUnlit(false)
            }
            FurnitureKind.LANTERN_TABLE -> {
                // Ornate Lower Genie Corridor Altar Table + Glowing Ancient Lantern once placed!
                drawSubBox(mMat, TextureKind.DARK_WOOD, 0f, 0.44f, 0f, 1.08f, 0.88f, 0.78f, 0.90f, 0.84f, 0.78f)
                drawSubBox(mMat, TextureKind.CARPET_CRIMSON, 0f, 0.90f, 0f, 0.92f, 0.04f, 0.64f, 0.92f, 0.24f, 0.30f)
                drawSubBox(mMat, TextureKind.GOLD_BRASS, 0f, 0.88f, 0f, 1.12f, 0.05f, 0.82f, 1.0f, 0.86f, 0.42f)
                if (puzzle.lanternPlaced) {
                    val pulse = 0.85f + 0.15f * sin(timeSec * 5.2f)
                    setSpecPower(0.92f)
                    drawSubCyl(mMat, TextureKind.GOLD_BRASS, 0f, 1.02f, 0f, 0.26f, 0.18f, 0.26f, 1.0f, 0.88f, 0.36f)
                    drawSubBox(mMat, TextureKind.GOLD_BRASS, 0.18f, 1.06f, 0f, 0.18f, 0.07f, 0.07f, 1.0f, 0.88f, 0.36f)
                    setUnlit(true)
                    drawSubCyl(mMat, TextureKind.GENIE_AURA, 0f, 1.24f, 0f, 0.14f, 0.28f, 0.14f, 0.35f * pulse, 0.96f * pulse, 1.0f * pulse)
                    setUnlit(false)
                }
            }
            FurnitureKind.GENIE_NPC -> {
                // Animated 3D Friendly Genie is rendered by CharacterModelRenderer.drawGenieNpc when summoned!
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
            FurnitureKind.ALPHA2_SIGN, FurnitureKind.BETA_DOOR_SIGN -> {
                drawSubBox(mMat, TextureKind.DARK_WOOD, -0.62f, 0.85f, 0f, 0.12f, 1.70f, 0.12f, 0.85f, 0.80f, 0.76f)
                drawSubBox(mMat, TextureKind.DARK_WOOD, 0.62f, 0.85f, 0f, 0.12f, 1.70f, 0.12f, 0.85f, 0.80f, 0.76f)
                setUnlit(true)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 1.48f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(alpha2SignMesh, TextureKind.BETA_SIGN_TEX, subMat, 1f, 1f, 1f)
                setUnlit(false)
            }
        }
    }

    fun drawHidingSpot(spot: HidingSpot) {
        val baseY = ManorMap.floorBaseY(spot.floor)
        drawContactShadow(spot.worldX, baseY, spot.worldZ, 1.50f, 1.15f, 0.54f)
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, spot.worldX, baseY, spot.worldZ)
        Matrix.rotateM(mMat, 0, spot.lookYaw * (180f / PI.toFloat()), 0f, 1f, 0f)
        setSpecPower(0.24f)
        drawCallback(wardrobeMesh, TextureKind.DARK_WOOD, mMat, 0.95f, 0.90f, 0.86f)
        setSpecPower(0.72f)
        drawCallback(wardrobeTrimMesh, TextureKind.GOLD_BRASS, mMat, 1.0f, 0.90f, 0.52f)
    }

    private fun drawContactShadow(x: Float, baseY: Float, z: Float, sx: Float, sz: Float, alpha: Float) {
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, x, baseY + 0.012f, z)
        Matrix.scaleM(mMat, 0, sx, 1f, sz)
        drawAlphaCallback(contactShadowMesh, TextureKind.CONTACT_SHADOW, mMat, 0.02f, 0.02f, 0.04f, alpha)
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
                // Realistic L-shaped industrial iron crank lever with offset brass knob (ZERO T-cross!)
                drawSubBox(mat, TextureKind.RUSTED_IRON, 0f, 0.042f, 0f, 0.055f, 0.055f, 0.32f, 0.88f, 0.82f, 0.78f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, 0.085f, 0.042f, 0.15f, 0.16f, 0.052f, 0.052f, 1.0f, 0.84f, 0.40f)
                drawSubCyl(mat, TextureKind.GOLD_BRASS, 0.16f, 0.085f, 0.15f, 0.055f, 0.11f, 0.055f, 1.0f, 0.86f, 0.44f)
                drawSubCyl(mat, TextureKind.SAFE_METAL, 0f, 0.042f, -0.16f, 0.095f, 0.075f, 0.095f, 0.86f, 0.88f, 0.92f)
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
            ItemId.MUSIC_DISC_1, ItemId.MUSIC_DISC_2, ItemId.MUSIC_DISC_3, ItemId.MUSIC_DISC_4 -> {
                // Glossy black gramophone vinyl disc with bright color-coded center label
                val (labelTex, lr, lg, lb) = when (id) {
                    ItemId.MUSIC_DISC_1 -> Quad(TextureKind.ITEM_RED, 1.0f, 0.24f, 0.22f)
                    ItemId.MUSIC_DISC_2 -> Quad(TextureKind.ITEM_CYAN, 0.26f, 0.76f, 1.0f)
                    ItemId.MUSIC_DISC_3 -> Quad(TextureKind.GHOST_GREEN, 0.26f, 0.96f, 0.44f)
                    else -> Quad(TextureKind.ITEM_GOLD, 1.0f, 0.84f, 0.22f)
                }
                drawSubCyl(mat, TextureKind.VAMPIRE_HAIR, 0f, 0.025f, 0f, 0.30f, 0.024f, 0.30f, 0.16f, 0.16f, 0.20f)
                setUnlit(true)
                drawSubCyl(mat, labelTex, 0f, 0.032f, 0f, 0.12f, 0.026f, 0.12f, lr, lg, lb)
                setUnlit(false)
            }
            ItemId.ANCIENT_LANTERN -> {
                // Ornate golden Genie Oil Lantern with curved spout & mystical cyan-gold flame
                setSpecPower(0.92f)
                drawSubCyl(mat, TextureKind.GOLD_BRASS, 0f, 0.08f, 0f, 0.24f, 0.16f, 0.24f, 1.0f, 0.86f, 0.36f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, 0.16f, 0.11f, 0f, 0.16f, 0.06f, 0.06f, 1.0f, 0.86f, 0.36f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, -0.14f, 0.11f, 0f, 0.08f, 0.10f, 0.04f, 1.0f, 0.86f, 0.36f)
                setUnlit(true)
                drawSubCyl(mat, TextureKind.GENIE_AURA, 0f, 0.21f, 0f, 0.09f, 0.12f, 0.09f, 0.38f, 0.96f, 1.0f)
                setUnlit(false)
            }
            ItemId.SMALL_LAMP -> {
                // Warm glowing golden brass mini-lamp collectible inside the Yellow Lamp Maze
                drawSubCyl(mat, TextureKind.GOLD_BRASS, 0f, 0.04f, 0f, 0.16f, 0.06f, 0.16f, 1.0f, 0.86f, 0.38f)
                setUnlit(true)
                drawSubCyl(mat, TextureKind.ITEM_GOLD, 0f, 0.15f, 0f, 0.13f, 0.18f, 0.13f, 1.0f, 0.90f, 0.36f)
                setUnlit(false)
                drawSubCyl(mat, TextureKind.GOLD_BRASS, 0f, 0.26f, 0f, 0.17f, 0.05f, 0.17f, 1.0f, 0.84f, 0.34f)
            }
            ItemId.FOREST_KNIFE -> {
                // Gleaming Part 2 steel hunting knife with leather hilt & luminous edge
                drawSubBox(mat, TextureKind.DARK_WOOD, 0f, 0.032f, -0.11f, 0.046f, 0.040f, 0.15f, 0.56f, 0.36f, 0.22f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, 0f, 0.036f, -0.02f, 0.105f, 0.042f, 0.028f, 1.0f, 0.86f, 0.42f)
                setSpecPower(0.95f)
                setUnlit(true)
                drawSubBox(mat, TextureKind.SAFE_METAL, 0f, 0.036f, 0.12f, 0.052f, 0.016f, 0.26f, 0.84f, 0.98f, 0.92f)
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
                    ItemId.LAB_SAFE_KEY -> Quad(TextureKind.GHOST_GREEN, 0.32f, 0.96f, 0.62f)
                    ItemId.LOWER_CORRIDOR_KEY -> Quad(TextureKind.GENIE_AURA, 0.42f, 0.84f, 1.0f)
                    ItemId.GENIE_ESCAPE_KEY -> Quad(TextureKind.ITEM_GOLD, 1.0f, 0.94f, 0.42f)
                    else -> Quad(TextureKind.GOLD_BRASS, 0.98f, 0.86f, 0.52f)
                }
                drawSubBox(mat, tex, 0f, 0.026f, 0.01f, 0.036f, 0.028f, 0.22f, r, g, b)
                drawSubCyl(mat, tex, 0f, 0.026f, -0.10f, 0.11f, 0.028f, 0.11f, r, g, b)
                drawSubBox(mat, tex, 0.038f, 0.026f, 0.095f, 0.072f, 0.028f, 0.032f, r, g, b)
                drawSubBox(mat, tex, 0.030f, 0.026f, 0.048f, 0.056f, 0.028f, 0.028f, r, g, b)
            }
        }
    }

    /**
     * PS1-style 3D Delivery Car (exterior body + open-windshield interior dashboard, steering wheel,
     * headlights, and parcel box) used in the Opening Cutscene outside Nosferatu's Manor.
     */
    fun drawDeliveryCar(cx: Float, baseY: Float, cz: Float, engineVib: Float, headlightsOn: Boolean) {
        val vibY = baseY + engineVib
        setSpecPower(0.38f)

        // 4 rubber wheels
        for (wx in listOf(-0.92f, 0.92f)) {
            for (wz in listOf(-1.25f, 1.25f)) {
                drawBoxWorld(TextureKind.DARK_WOOD, cx + wx, baseY + 0.30f, cz + wz, 0.28f, 0.60f, 0.60f, 0.14f, 0.14f, 0.16f)
                drawBoxWorld(TextureKind.SAFE_METAL, cx + wx * 1.03f, baseY + 0.30f, cz + wz, 0.24f, 0.28f, 0.28f, 0.55f, 0.58f, 0.62f)
            }
        }

        // Lower chassis floor & side rocker panels (dark midnight blue-grey delivery sedan)
        drawBoxWorld(TextureKind.SAFE_METAL, cx, vibY + 0.36f, cz, 1.84f, 0.14f, 3.85f, 0.18f, 0.21f, 0.26f)
        // Left & right doors (lower half)
        drawBoxWorld(TextureKind.SAFE_METAL, cx - 0.89f, vibY + 0.72f, cz - 0.05f, 0.10f, 0.66f, 2.05f, 0.22f, 0.26f, 0.32f)
        drawBoxWorld(TextureKind.SAFE_METAL, cx + 0.89f, vibY + 0.72f, cz - 0.05f, 0.10f, 0.66f, 2.05f, 0.22f, 0.26f, 0.32f)

        // Front hood extending toward +Z (toward manor door)
        drawBoxWorld(TextureKind.SAFE_METAL, cx, vibY + 0.78f, cz + 1.42f, 1.82f, 0.52f, 1.22f, 0.21f, 0.25f, 0.31f)
        // Front radiator grille & chrome bumper
        drawBoxWorld(TextureKind.RUSTED_IRON, cx, vibY + 0.68f, cz + 2.05f, 1.22f, 0.32f, 0.08f, 0.20f, 0.22f, 0.25f)
        drawBoxWorld(TextureKind.SAFE_METAL, cx, vibY + 0.48f, cz + 2.10f, 1.88f, 0.14f, 0.14f, 0.64f, 0.68f, 0.72f)

        // Rear trunk / delivery box behind driver
        drawBoxWorld(TextureKind.SAFE_METAL, cx, vibY + 1.05f, cz - 1.42f, 1.84f, 1.08f, 1.08f, 0.19f, 0.22f, 0.28f)

        // Roof & thin windshield A-pillars (leaving wide open front & side view for driver camera!)
        drawBoxWorld(TextureKind.SAFE_METAL, cx, vibY + 1.66f, cz - 0.28f, 1.76f, 0.10f, 2.10f, 0.18f, 0.22f, 0.27f)
        drawBoxWorld(TextureKind.RUSTED_IRON, cx - 0.85f, vibY + 1.34f, cz + 0.72f, 0.09f, 0.64f, 0.11f, 0.16f, 0.18f, 0.22f)
        drawBoxWorld(TextureKind.RUSTED_IRON, cx + 0.85f, vibY + 1.34f, cz + 0.72f, 0.09f, 0.64f, 0.11f, 0.16f, 0.18f, 0.22f)
        drawBoxWorld(TextureKind.RUSTED_IRON, cx, vibY + 1.56f, cz + 0.75f, 1.72f, 0.08f, 0.09f, 0.16f, 0.18f, 0.22f)

        // Cabin interior dashboard + softly glowing amber speedometer cluster
        drawBoxWorld(TextureKind.DARK_WOOD, cx, vibY + 0.96f, cz + 0.68f, 1.66f, 0.28f, 0.42f, 0.20f, 0.18f, 0.17f)
        // Steering wheel column & rim on driver's left side (x = cx + 0.36 since car faces +Z)
        drawBoxWorld(TextureKind.RUSTED_IRON, cx + 0.36f, vibY + 1.04f, cz + 0.48f, 0.07f, 0.07f, 0.28f, 0.24f, 0.24f, 0.26f)
        drawBoxWorld(TextureKind.DARK_WOOD, cx + 0.36f, vibY + 1.16f, cz + 0.34f, 0.34f, 0.05f, 0.05f, 0.16f, 0.14f, 0.14f)
        drawBoxWorld(TextureKind.DARK_WOOD, cx + 0.36f, vibY + 0.90f, cz + 0.34f, 0.34f, 0.05f, 0.05f, 0.16f, 0.14f, 0.14f)
        drawBoxWorld(TextureKind.DARK_WOOD, cx + 0.51f, vibY + 1.03f, cz + 0.34f, 0.05f, 0.26f, 0.05f, 0.16f, 0.14f, 0.14f)
        drawBoxWorld(TextureKind.DARK_WOOD, cx + 0.21f, vibY + 1.03f, cz + 0.34f, 0.05f, 0.26f, 0.05f, 0.16f, 0.14f, 0.14f)

        // Delivery parcel box sitting on passenger seat (x = cx - 0.40)
        drawBoxWorld(TextureKind.BARREL_WOOD, cx - 0.42f, vibY + 0.88f, cz + 0.18f, 0.42f, 0.32f, 0.38f, 0.86f, 0.72f, 0.52f)
        drawBoxWorld(TextureKind.ITEM_RED, cx - 0.42f, vibY + 1.05f, cz + 0.18f, 0.44f, 0.03f, 0.08f, 0.78f, 0.18f, 0.18f)

        // Unlit warm gauge glow & headlights
        setUnlit(true)
        drawBoxWorld(TextureKind.ITEM_GOLD, cx + 0.36f, vibY + 1.03f, cz + 0.46f, 0.22f, 0.07f, 0.02f, 0.85f, 0.62f, 0.24f)
        if (headlightsOn) {
            drawBoxWorld(TextureKind.ITEM_GOLD, cx - 0.64f, vibY + 0.72f, cz + 2.06f, 0.26f, 0.18f, 0.06f, 1.0f, 0.94f, 0.72f)
            drawBoxWorld(TextureKind.ITEM_GOLD, cx + 0.64f, vibY + 0.72f, cz + 2.06f, 0.26f, 0.18f, 0.06f, 1.0f, 0.94f, 0.72f)
        }
        setUnlit(false)
    }

    /**
     * Ticking red Blast Charge with iron straps, blinking crimson LED & sizzling fuse spark
     * used in Death Cutscene #1 (Bomb Execution).
     */
    fun drawCutsceneBomb(x: Float, baseY: Float, z: Float, timeSec: Float, urgency: Float) {
        setSpecPower(0.55f)
        // Red explosive blocks strapped tightly together
        drawBoxWorld(TextureKind.ITEM_RED, x, baseY + 0.16f, z, 0.44f, 0.26f, 0.34f, 0.94f, 0.18f, 0.15f)
        drawBoxWorld(TextureKind.RUSTED_IRON, x - 0.13f, baseY + 0.17f, z, 0.06f, 0.29f, 0.36f, 0.28f, 0.30f, 0.34f)
        drawBoxWorld(TextureKind.RUSTED_IRON, x + 0.13f, baseY + 0.17f, z, 0.06f, 0.29f, 0.36f, 0.28f, 0.30f, 0.34f)
        // Timer housing box
        drawBoxWorld(TextureKind.SAFE_METAL, x, baseY + 0.32f, z, 0.22f, 0.08f, 0.20f, 0.62f, 0.65f, 0.70f)
        // Blinking LED + sizzling spark tip (faster blink as urgency increases)
        val blinkRate = 6f + urgency * 18f
        val blinkOn = sin(timeSec * blinkRate) > 0f
        setUnlit(true)
        if (blinkOn) {
            drawBoxWorld(TextureKind.ITEM_RED, x + 0.05f, baseY + 0.38f, z + 0.04f, 0.06f, 0.05f, 0.06f, 1.0f, 0.15f, 0.12f)
        }
        val sparkScale = 0.05f + abs(sin(timeSec * 29f)) * 0.05f
        drawBoxWorld(TextureKind.ITEM_GOLD, x - 0.08f, baseY + 0.42f, z, sparkScale, sparkScale, sparkScale, 1.0f, 0.82f, 0.28f)
        setUnlit(false)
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
