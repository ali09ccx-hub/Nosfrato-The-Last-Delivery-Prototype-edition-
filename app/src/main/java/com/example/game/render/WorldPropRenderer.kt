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
    private lateinit var unitBeveledCube: Mesh
    private lateinit var unitCylinder: Mesh
    private lateinit var skyDome: Mesh
    private lateinit var skyCloudDome: Mesh
    private lateinit var moonQuad: Mesh
    private lateinit var doorWoodLeaf: Mesh
    private lateinit var doorWoodHardware: Mesh
    private lateinit var doorWoodHandle: Mesh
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
    private lateinit var safeWheelMesh: Mesh
    private lateinit var gramophoneHornMesh: Mesh
    private lateinit var paintingCanvasMeshes: Array<Mesh>
    private lateinit var cluePaintingFrameMesh: Mesh
    private lateinit var steeringWheelMesh: Mesh
    private lateinit var minecartMesh: Mesh
    private lateinit var alpha2SignMesh: Mesh
    private lateinit var torchFlameQuad: Mesh
    private lateinit var contactShadowMesh: Mesh

    private val turnedTableLegProfile = arrayOf(
        floatArrayOf(0.00f, 0.048f),
        floatArrayOf(0.08f, 0.060f),
        floatArrayOf(0.16f, 0.036f),
        floatArrayOf(0.32f, 0.052f),
        floatArrayOf(0.55f, 0.068f),
        floatArrayOf(0.76f, 0.046f),
        floatArrayOf(0.88f, 0.064f),
        floatArrayOf(1.00f, 0.072f)
    )
    private val turnedPostProfile = arrayOf(
        floatArrayOf(0.00f, 0.058f),
        floatArrayOf(0.07f, 0.070f),
        floatArrayOf(0.15f, 0.046f),
        floatArrayOf(0.45f, 0.048f),
        floatArrayOf(0.72f, 0.058f),
        floatArrayOf(0.86f, 0.042f),
        floatArrayOf(1.00f, 0.050f)
    )
    private val turnedBunFootProfile = arrayOf(
        floatArrayOf(0.00f, 0.030f),
        floatArrayOf(0.45f, 0.058f),
        floatArrayOf(0.78f, 0.044f),
        floatArrayOf(1.00f, 0.052f)
    )

    fun buildAllMeshes() {
        val c = MeshBuilder(); c.addBox(0f, 0f, 0f, 1f, 1f, 1f); unitCube = c.build()
        val bc = MeshBuilder(); bc.addChamferedBox(0f, 0f, 0f, 1f, 1f, 1f, bevel = 0.065f); unitBeveledCube = bc.build()
        val cy = MeshBuilder(); cy.addCylinder(0f, 0f, 0f, 0.5f, 0.5f, 1f, 14); unitCylinder = cy.build()
        val csh = MeshBuilder(); csh.addFloorShadowQuad(); contactShadowMesh = csh.build()

        // Ultra-smooth inverted night skybox dome for real-time procedural horror sky shader
        val sd = MeshBuilder(); sd.addInvertedSkyDome(92f, 20, 36); skyDome = sd.build()
        val scd = MeshBuilder(); scd.addInvertedSkyDome(74f, 10, 22); skyCloudDome = scd.build()
        val mq = MeshBuilder()
        mq.addSimpleQuad(
            -0.5f, -0.5f, 0f, 0.5f, -0.5f, 0f,
            0.5f, 0.5f, 0f, -0.5f, 0.5f, 0f,
            0f, 0f, 1f, 1f, 1f
        )
        moonQuad = mq.build()

        // Carved Chamfered Wooden Palace Door Leaf (inset smoothly to eliminate all doorframe z-fighting & gaps!)
        val dw = MeshBuilder()
        val w = ManorMap.DOOR_LEAF_WIDTH
        val h = ManorMap.DOOR_HEIGHT
        val leafW = w - 0.024f
        val leafH = h - 0.018f
        val leafCx = w * 0.5f
        val leafCy = leafH * 0.5f + 0.009f
        dw.addChamferedBox(leafCx, leafCy, 0f, leafW, leafH, 0.094f, bevel = 0.012f)
        // Raised chamfered gothic upper & lower coffered panels on both sides + arch crown molding
        dw.addFrustumBox(leafCx, h * 0.72f, 0.052f, leafW * 0.74f, 0.018f, leafW * 0.66f, 0.010f, h * 0.34f)
        dw.addFrustumBox(leafCx, h * 0.72f, -0.052f, leafW * 0.74f, 0.018f, leafW * 0.66f, 0.010f, h * 0.34f)
        dw.addFrustumBox(leafCx, h * 0.28f, 0.052f, leafW * 0.74f, 0.018f, leafW * 0.66f, 0.010f, h * 0.30f)
        dw.addFrustumBox(leafCx, h * 0.28f, -0.052f, leafW * 0.74f, 0.018f, leafW * 0.66f, 0.010f, h * 0.30f)
        // Center lock rail molding & stile trim
        dw.addChamferedBox(leafCx, h * 0.49f, 0f, leafW - 0.02f, 0.12f, 0.106f, bevel = 0.012f)
        doorWoodLeaf = dw.build()

        // Separate static brass door hardware (escutcheon plates, keyhole bezel, kickplate & cylindrical hinge knuckles)
        val dwh = MeshBuilder()
        for (sz in listOf(1f, -1f)) {
            dwh.addChamferedBox(w - 0.14f, 1.04f, sz * 0.054f, 0.078f, 0.24f, 0.018f, bevel = 0.005f)
            dwh.addCylinder(w - 0.14f, 1.07f, sz * 0.068f, 0.024f, 0.020f, 0.022f, 10)
            dwh.addChamferedBox(leafCx, 0.11f, sz * 0.050f, leafW * 0.90f, 0.16f, 0.012f, bevel = 0.003f)
        }
        for (hy in listOf(0.32f, 1.15f, 1.96f)) {
            dwh.addCylinder(0.016f, hy, 0.044f, 0.019f, 0.019f, 0.14f, 10)
            dwh.addSphere(0.016f, hy + 0.075f, 0.044f, 0.022f, 0.022f, 0.022f, 4, 8)
        }
        doorWoodHardware = dwh.build()

        // Animated sculpted brass lever handle anchored at spindle pivot (0, 0, 0) for unlatch rotation!
        val dhl = MeshBuilder()
        for (sz in listOf(1f, -1f)) {
            dhl.addCylinder(0f, 0f, sz * 0.082f, 0.014f, 0.014f, 0.046f, 8)
            dhl.addChamferedBox(-0.065f, 0f, sz * 0.104f, 0.145f, 0.026f, 0.024f, bevel = 0.006f)
            dhl.addSphere(-0.132f, 0f, sz * 0.104f, 0.016f, 0.016f, 0.016f, 4, 6)
        }
        doorWoodHandle = dhl.build()

        // Heavy Iron Barred Cell / Gate Door Leaf (chamfered vertical frame + solid vertical prison bars — ZERO crossbar!)
        val di = MeshBuilder()
        di.addChamferedBox(leafCx, 0.10f, 0f, leafW, 0.18f, 0.094f, bevel = 0.010f)
        di.addChamferedBox(leafCx, leafH - 0.08f, 0f, leafW, 0.16f, 0.094f, bevel = 0.010f)
        di.addChamferedBox(w - 0.14f, leafH * 0.46f, 0f, 0.21f, 0.30f, 0.112f, bevel = 0.012f)
        di.addChamferedBox(0.055f, leafCy, 0f, 0.090f, leafH, 0.094f, bevel = 0.010f)
        di.addChamferedBox(w - 0.055f, leafCy, 0f, 0.090f, leafH, 0.094f, bevel = 0.010f)
        for (i in 1..6) {
            val bx = 0.08f + i * ((w - 0.16f) / 7f)
            di.addCylinder(bx, leafCy, 0f, 0.026f, 0.026f, leafH - 0.16f, 10)
            di.addSphere(bx, leafH - 0.16f, 0f, 0.032f, 0.032f, 0.032f, 4, 8)
            di.addSphere(bx, 0.18f, 0f, 0.032f, 0.032f, 0.032f, 4, 8)
        }
        doorIronLeaf = di.build()

        // Detailed Gothic Hiding Wardrobe (turned walnut bun feet, carved arch pediment, chamfered double doors)
        val wm = MeshBuilder()
        for (fx in listOf(-0.48f, 0.48f)) {
            for (fz in listOf(-0.26f, 0.26f)) {
                wm.addTurnedSpindle(fx, 0f, fz, 0.11f, turnedBunFootProfile, sides = 10)
            }
        }
        wm.addChamferedBox(0f, 1.07f, 0f, 1.08f, 1.92f, 0.66f, bevel = 0.020f)
        wm.addChamferedBox(0f, 2.08f, 0.02f, 1.18f, 0.10f, 0.74f, bevel = 0.018f)
        wm.addChamferedBox(0f, 2.16f, 0.03f, 1.24f, 0.07f, 0.78f, bevel = 0.015f)
        wm.addGothicArchFrame(0f, 2.18f, 0.02f, halfSpan = 0.48f, archRise = 0.20f, frameThick = 0.10f, depth = 0.22f, segsPerSide = 4)
        wm.addChamferedBox(-0.25f, 1.06f, 0.34f, 0.44f, 1.72f, 0.036f, bevel = 0.010f)
        wm.addChamferedBox(0.25f, 1.06f, 0.34f, 0.44f, 1.72f, 0.036f, bevel = 0.010f)
        wardrobeMesh = wm.build()

        val wt = MeshBuilder()
        wt.addChamferedBox(-0.075f, 1.05f, 0.370f, 0.042f, 0.19f, 0.024f, bevel = 0.006f)
        wt.addChamferedBox(0.075f, 1.05f, 0.370f, 0.042f, 0.19f, 0.024f, bevel = 0.006f)
        wt.addSphere(-0.075f, 1.05f, 0.398f, 0.030f, 0.030f, 0.030f, 5, 8)
        wt.addSphere(0.075f, 1.05f, 0.398f, 0.030f, 0.030f, 0.030f, 5, 8)
        wt.addSphere(0f, 2.40f, 0.02f, 0.056f, 0.068f, 0.056f, 5, 8)
        wardrobeTrimMesh = wt.build()

        // Realistic Waist-Low Gothic Dresser (0.72m total height, chamfered top, turned legs & hollow recess)
        val dcs = MeshBuilder()
        for (fx in listOf(-0.34f, 0.34f)) {
            for (fz in listOf(-0.18f, 0.18f)) {
                dcs.addTurnedSpindle(fx, 0f, fz, 0.096f, turnedBunFootProfile, sides = 10)
            }
        }
        dcs.addChamferedBox(0f, 0.235f, 0f, 0.78f, 0.29f, 0.44f, bevel = 0.016f)
        dcs.addChamferedBox(0f, 0.235f, 0.228f, 0.68f, 0.21f, 0.028f, bevel = 0.008f)
        dcs.addChamferedBox(-0.36f, 0.52f, 0f, 0.06f, 0.28f, 0.44f, bevel = 0.010f)
        dcs.addChamferedBox(0.36f, 0.52f, 0f, 0.06f, 0.28f, 0.44f, bevel = 0.010f)
        dcs.addChamferedBox(0f, 0.52f, -0.19f, 0.72f, 0.28f, 0.06f, bevel = 0.010f)
        dcs.addChamferedBox(0f, 0.69f, 0f, 0.88f, 0.064f, 0.52f, bevel = 0.016f)
        dcs.addChamferedBox(0f, 0.39f, 0.21f, 0.78f, 0.028f, 0.044f, bevel = 0.006f)
        drawerCabinetShell = dcs.build()

        // Hollow Sliding Upper Drawer Tray with chamfered front fascia
        val dtm = MeshBuilder()
        dtm.addBox(0f, -0.095f, 0f, 0.64f, 0.025f, 0.38f)
        dtm.addChamferedBox(0f, 0f, 0.20f, 0.68f, 0.22f, 0.040f, bevel = 0.010f)
        dtm.addBox(0f, -0.01f, -0.18f, 0.64f, 0.18f, 0.025f)
        dtm.addBox(-0.31f, -0.01f, 0f, 0.025f, 0.18f, 0.38f)
        dtm.addBox(0.31f, -0.01f, 0f, 0.025f, 0.18f, 0.38f)
        drawerTrayMesh = dtm.build()

        // Sculpted antique brass bail pull handle
        val dk = MeshBuilder()
        dk.addChamferedBox(0f, 0f, 0.224f, 0.17f, 0.046f, 0.014f, bevel = 0.004f)
        dk.addCylinder(-0.055f, 0f, 0.242f, 0.010f, 0.010f, 0.032f, 8)
        dk.addCylinder(0.055f, 0f, 0.242f, 0.010f, 0.010f, 0.032f, 8)
        dk.addChamferedBox(0f, 0f, 0.256f, 0.135f, 0.022f, 0.020f, bevel = 0.005f)
        drawerBrassKnob = dk.build()

        // Refined Hollow Standing Cabinet (1.36m tall) + Turned Legs + Outward-Swinging Door Leaf
        val cs = MeshBuilder()
        for (fx in listOf(-0.37f, 0.37f)) {
            for (fz in listOf(-0.19f, 0.19f)) {
                cs.addTurnedSpindle(fx, 0f, fz, 0.096f, turnedBunFootProfile, sides = 10)
            }
        }
        cs.addChamferedBox(0f, 0.11f, 0f, 0.86f, 0.06f, 0.50f, bevel = 0.014f)
        cs.addChamferedBox(0f, 1.33f, 0.01f, 0.92f, 0.07f, 0.54f, bevel = 0.016f)
        cs.addChamferedBox(0f, 1.38f, 0.02f, 0.96f, 0.04f, 0.56f, bevel = 0.012f)
        cs.addChamferedBox(-0.39f, 0.72f, 0f, 0.06f, 1.18f, 0.48f, bevel = 0.010f)
        cs.addChamferedBox(0.39f, 0.72f, 0f, 0.06f, 1.18f, 0.48f, bevel = 0.010f)
        cs.addChamferedBox(0f, 0.72f, -0.21f, 0.80f, 1.18f, 0.06f, bevel = 0.010f)
        cs.addBox(0f, 0.68f, 0f, 0.74f, 0.04f, 0.42f)
        cabinetShell = cs.build()

        val cdl = MeshBuilder()
        cdl.addChamferedBox(0.38f, 0.72f, 0f, 0.75f, 1.15f, 0.044f, bevel = 0.010f)
        cdl.addChamferedBox(0.38f, 0.72f, 0.026f, 0.58f, 0.94f, 0.022f, bevel = 0.008f)
        cabinetDoorLeaf = cdl.build()

        val cdk = MeshBuilder()
        cdk.addChamferedBox(0.67f, 0.72f, 0.036f, 0.046f, 0.18f, 0.018f, bevel = 0.004f)
        cdk.addSphere(0.67f, 0.72f, 0.064f, 0.028f, 0.028f, 0.028f, 5, 8)
        cabinetDoorKnob = cdk.build()

        // Hollow Iron-Banded Gothic Treasure Chest + Real Curved Barrel-Vaulted Lid!
        val cb = MeshBuilder()
        cb.addChamferedBox(0f, 0.04f, 0f, 0.86f, 0.08f, 0.50f, bevel = 0.014f)
        cb.addChamferedBox(-0.40f, 0.22f, 0f, 0.06f, 0.30f, 0.48f, bevel = 0.008f)
        cb.addChamferedBox(0.40f, 0.22f, 0f, 0.06f, 0.30f, 0.48f, bevel = 0.008f)
        cb.addChamferedBox(0f, 0.22f, -0.22f, 0.80f, 0.30f, 0.06f, bevel = 0.008f)
        cb.addChamferedBox(0f, 0.22f, 0.22f, 0.80f, 0.30f, 0.06f, bevel = 0.008f)
        chestBaseMesh = cb.build()

        val ct = MeshBuilder()
        for (bx in listOf(-0.34f, 0.34f)) {
            ct.addChamferedBox(bx, 0.20f, 0f, 0.056f, 0.35f, 0.528f, bevel = 0.008f)
        }
        ct.addChamferedBox(0f, 0.30f, 0.264f, 0.11f, 0.14f, 0.036f, bevel = 0.008f)
        chestIronTrimMesh = ct.build()

        val clSrc = MeshBuilder()
        clSrc.addArchedLidMesh(width = 0.88f, archHeight = 0.18f, depth = 0.52f, segs = 12)
        val cl = MeshBuilder()
        cl.addTransformedMesh(clSrc.build(), 0f, 0f, 0.25f)
        chestLidMesh = cl.build()

        // Heavy Riveted Steel Office Safe + Chamfered Door + Animated Rotating Spoked Brass Vault Wheel!
        val sb = MeshBuilder()
        sb.addChamferedBox(0f, 0.06f, 0f, 0.88f, 0.12f, 0.66f, bevel = 0.018f)
        sb.addChamferedBox(0f, 1.00f, 0f, 0.88f, 0.12f, 0.66f, bevel = 0.018f)
        sb.addChamferedBox(-0.38f, 0.53f, 0f, 0.10f, 0.86f, 0.62f, bevel = 0.014f)
        sb.addChamferedBox(0.38f, 0.53f, 0f, 0.10f, 0.86f, 0.62f, bevel = 0.014f)
        sb.addChamferedBox(0f, 0.53f, -0.27f, 0.76f, 0.86f, 0.10f, bevel = 0.014f)
        sb.addBox(0f, 0.58f, 0f, 0.68f, 0.045f, 0.50f)
        safeBodyMesh = sb.build()

        val sdr = MeshBuilder()
        sdr.addChamferedBox(0.36f, 0.53f, 0f, 0.72f, 0.82f, 0.084f, bevel = 0.014f)
        sdr.addChamferedBox(0.36f, 0.53f, 0.046f, 0.58f, 0.68f, 0.024f, bevel = 0.008f)
        sdr.addCylinder(0.02f, 0.28f, 0.05f, 0.028f, 0.028f, 0.15f, 10)
        sdr.addCylinder(0.02f, 0.78f, 0.05f, 0.028f, 0.028f, 0.15f, 10)
        safeDoorMesh = sdr.build()

        val sdi = MeshBuilder()
        sdi.addCylinder(0.44f, 0.47f, 0.068f, 0.032f, 0.032f, 0.05f, 10)
        sdi.addChamferedBox(0.44f, 0.70f, 0.070f, 0.115f, 0.115f, 0.034f, bevel = 0.008f)
        sdi.addSphere(0.44f, 0.70f, 0.092f, 0.044f, 0.044f, 0.024f, 5, 10)
        safeDialMesh = sdi.build()

        val wheelSrc = MeshBuilder()
        wheelSrc.addSpokedWheelMesh(radius = 0.140f, rimThick = 0.025f, width = 0.030f, spokes = 5, segs = 16)
        safeWheelMesh = wheelSrc.build()

        // Gramophone Horn Mesh + 4 Multi-Variant Oil Painting Canvas Meshes + Carved Frame + Steering Wheel
        val ghm = MeshBuilder()
        ghm.addGramophoneHorn(sides = 16)
        gramophoneHornMesh = ghm.build()

        paintingCanvasMeshes = Array(4) { idx ->
            val col = idx % 2
            val row = idx / 2
            val u0 = col * 0.5f + 0.006f
            val u1 = (col + 1) * 0.5f - 0.006f
            val v0 = row * 0.5f + 0.006f
            val v1 = (row + 1) * 0.5f - 0.006f
            val pb = MeshBuilder()
            pb.addBoxUV(0f, 0f, 0f, 1f, 1f, 1f, u0, v0, u1, v1)
            pb.build()
        }

        val cpf = MeshBuilder()
        cpf.addChamferedBox(0f, 1.54f, 0.056f, 1.06f, 1.22f, 0.068f, bevel = 0.018f)
        cpf.addChamferedBox(0f, 1.54f, 0.082f, 0.94f, 1.10f, 0.028f, bevel = 0.008f)
        cluePaintingFrameMesh = cpf.build()

        val sw = MeshBuilder()
        sw.addSpokedWheelMesh(radius = 0.18f, rimThick = 0.026f, width = 0.034f, spokes = 3, segs = 14)
        steeringWheelMesh = sw.build()

        // Realistic Heavy Iron Minecart with Sloped Ore Hopper, Coal Mound & 4 Round Spoked Steel Wheels!
        val mc = MeshBuilder()
        mc.addChamferedBox(0f, 0.26f, 0f, 1.18f, 0.12f, 1.56f, bevel = 0.020f)
        mc.addBox(0f, 0.16f, -0.50f, 1.24f, 0.06f, 0.06f)
        mc.addBox(0f, 0.16f, 0.50f, 1.24f, 0.06f, 0.06f)
        mc.addFrustumBox(-0.56f, 0.68f, 0f, 0.09f, 1.48f, 0.09f, 1.64f, 0.74f)
        mc.addFrustumBox(0.56f, 0.68f, 0f, 0.09f, 1.48f, 0.09f, 1.64f, 0.74f)
        mc.addFrustumBox(0f, 0.68f, -0.74f, 1.16f, 0.09f, 1.28f, 0.09f, 0.74f)
        mc.addFrustumBox(0f, 0.68f, 0.74f, 1.16f, 0.09f, 1.28f, 0.09f, 0.74f)
        mc.addChamferedBox(0f, 1.06f, -0.76f, 1.32f, 0.06f, 0.10f, bevel = 0.014f)
        mc.addChamferedBox(0f, 1.06f, 0.76f, 1.32f, 0.06f, 0.10f, bevel = 0.014f)
        mc.addSphere(0f, 0.86f, 0f, 0.50f, 0.24f, 0.64f, stacks = 5, slices = 10)
        val mcWheelSrc = MeshBuilder()
        mcWheelSrc.addSpokedWheelMesh(radius = 0.16f, rimThick = 0.034f, width = 0.085f, spokes = 6, segs = 14)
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

        // Torch flame quad
        val tf = MeshBuilder()
        tf.addSimpleQuad(-0.14f, 0f, 0f, 0.14f, 0f, 0f, 0.14f, 0.34f, 0f, -0.14f, 0.34f, 0f, 0f, 0f, 1f, 1f, 1f)
        tf.addSimpleQuad(0f, 0f, -0.14f, 0f, 0f, 0.14f, 0f, 0.34f, 0.14f, 0f, 0.34f, -0.14f, 1f, 0f, 0f, 1f, 1f)
        torchFlameQuad = tf.build()

        // Bake all floors into super-fast GPU VBO static batches!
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
                // Open-sky tiles: Garden grass/fence tiles on Floor 1 (tz <= 4 or East Statue Grove tx >= 24, NEVER indoor Sitting Lounge!)
                val isGardenTile = floor == 1 && (ch == 'g' || ch == 'G' || ch == 'F')
                val isGardenWallCap = floor == 1 && ch == '#' && (tz <= 5 || tx >= 23)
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
                        posY = isGardenWallCap,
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

                    // Ceiling surface (strictly open sky ONLY on exterior Garden tiles, Dark Forest, & outside Mine Canyon Exit; NEVER inside Sitting Lounge!)
                    val openSky = isGardenTile || isDarkForest || (floor == 0 && ch == 'g')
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
                            // 3D Carved Chamfered Doorframe Posts, Lintel Crown & Hardwood Threshold Sill (zero gaps!)
                            val fDepth = wallThick * 0.32f
                            b(frameTex).addChamferedBox(cx - doorW * 0.5f - 0.045f, baseY + doorH * 0.5f, cz, 0.12f, doorH + 0.04f, fDepth, bevel = 0.014f)
                            b(frameTex).addChamferedBox(cx + doorW * 0.5f + 0.045f, baseY + doorH * 0.5f, cz, 0.12f, doorH + 0.04f, fDepth, bevel = 0.014f)
                            b(frameTex).addChamferedBox(cx, baseY + doorH + 0.055f, cz, doorW + 0.24f, 0.13f, fDepth + 0.04f, bevel = 0.016f)
                            b(frameTex).addBox(cx, baseY + 0.008f, cz, doorW + 0.08f, 0.018f, fDepth * 0.92f)
                        } else {
                            // Vertical wall (North-South — e.g. Cell #1 & Cell #2 Doors!): north & south side walls + full-depth header lintel
                            val northZ = cz - s * 0.5f + sideW * 0.5f
                            val southZ = cz + s * 0.5f - sideW * 0.5f
                            b(wallTex).addBox(cx, baseY + wallH * 0.5f, northZ, wallThick, wallH, sideW + 0.01f, uScale = 0.25f)
                            b(wallTex).addBox(cx, baseY + wallH * 0.5f, southZ, wallThick, wallH, sideW + 0.01f, uScale = 0.25f)
                            if (lintelH > 0.05f) {
                                b(wallTex).addBox(cx, baseY + doorH + lintelH * 0.5f, cz, wallThick, lintelH, doorW + 0.02f, uScale = 0.6f, vScale = 0.35f)
                            }
                            // 3D Carved Chamfered Doorframe Posts, Lintel Crown & Hardwood Threshold Sill
                            val fDepth = wallThick * 0.32f
                            b(frameTex).addChamferedBox(cx, baseY + doorH * 0.5f, cz - doorW * 0.5f - 0.045f, fDepth, doorH + 0.04f, 0.12f, bevel = 0.014f)
                            b(frameTex).addChamferedBox(cx, baseY + doorH * 0.5f, cz + doorW * 0.5f + 0.045f, fDepth, doorH + 0.04f, 0.12f, bevel = 0.014f)
                            b(frameTex).addChamferedBox(cx, baseY + doorH + 0.055f, cz, fDepth + 0.04f, 0.13f, doorW + 0.24f, bevel = 0.016f)
                            b(frameTex).addBox(cx, baseY + 0.008f, cz, fDepth * 0.92f, 0.018f, doorW + 0.08f)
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
            bakeExteriorManorUpperFacade(builders, baseY, s, wallH)
        }
        if (floor == 2) {
            bakeStaircase(
                b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS),
                minX = 10f * s, maxX = 12f * s, startZ = 10f * s, endZ = 13f * s,
                startY = ManorMap.FLOOR_HEIGHT * 2f, endY = ManorMap.FLOOR_HEIGHT * 3f, steps = 16
            )
        }
        if (floor in 1..3) {
            bakePalaceWindowsAndLuxury(builders, floor, baseY, s, wallH)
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
                // Opulent gothic four-poster canopy bed with turned columns, ogive headboard, tufted velvet blanket & chamfered pillows
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.22f, 0f, 1.48f, 0.26f, 1.88f, bevel = 0.020f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.78f, -0.90f, 1.54f, 1.18f, 0.12f, bevel = 0.018f)
                lb(TextureKind.DARK_WOOD).addGothicArchFrame(0f, 1.32f, -0.90f, halfSpan = 0.62f, archRise = 0.26f, frameThick = 0.09f, depth = 0.11f, segsPerSide = 4)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.44f, 0.90f, 1.52f, 0.56f, 0.10f, bevel = 0.016f)
                for (px in listOf(-0.70f, 0.70f)) {
                    for (pz in listOf(-0.88f, 0.88f)) {
                        lb(TextureKind.DARK_WOOD).addTurnedSpindle(px, 0f, pz, 2.10f, turnedPostProfile, sides = 10)
                        lb(TextureKind.GOLD_BRASS).addSphere(px, 2.16f, pz, 0.072f, 0.072f, 0.072f, 5, 8)
                    }
                }
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 2.04f, -0.88f, 1.44f, 0.085f, 0.085f, bevel = 0.012f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 2.04f, 0.88f, 1.44f, 0.085f, 0.085f, bevel = 0.012f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(-0.70f, 2.04f, 0f, 0.085f, 0.085f, 1.80f, bevel = 0.012f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0.70f, 2.04f, 0f, 0.085f, 0.085f, 1.80f, bevel = 0.012f)
                lb(TextureKind.CARPET_CRIMSON).addBox(0f, 2.08f, 0f, 1.44f, 0.045f, 1.76f)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0f, 1.38f, -0.89f, 0.62f, 0.10f, 0.06f, bevel = 0.012f)
                lb(TextureKind.FABRIC_LINEN).addTuftedCushion(0f, 0.42f, 0f, 1.38f, 0.18f, 1.72f)
                lb(TextureKind.CARPET_CRIMSON).addTuftedCushion(0f, 0.48f, 0.20f, 1.42f, 0.14f, 1.24f)
                lb(TextureKind.FABRIC_LINEN).addSphere(-0.34f, 0.56f, -0.62f, 0.29f, 0.10f, 0.20f, 6, 12)
                lb(TextureKind.FABRIC_LINEN).addSphere(0.34f, 0.56f, -0.62f, 0.29f, 0.10f, 0.20f, 6, 12)
            }
            DecorKind.PRISON_COT -> {
                for (px in listOf(-0.42f, 0.42f)) {
                    for (pz in listOf(-0.78f, 0.78f)) {
                        lb(TextureKind.RUSTED_IRON).addCylinder(px, 0.24f, pz, 0.032f, 0.032f, 0.48f, 8)
                    }
                }
                lb(TextureKind.RUSTED_IRON).addChamferedBox(0f, 0.34f, 0f, 0.90f, 0.07f, 1.62f, bevel = 0.012f)
                lb(TextureKind.RUSTED_IRON).addChamferedBox(0f, 0.56f, -0.78f, 0.90f, 0.44f, 0.05f, bevel = 0.010f)
                lb(TextureKind.FABRIC_LINEN).addTuftedCushion(0f, 0.44f, 0.02f, 0.82f, 0.14f, 1.50f)
                lb(TextureKind.SERVANT_GARB).addChamferedBox(0f, 0.52f, 0.26f, 0.84f, 0.06f, 0.86f, bevel = 0.014f)
                lb(TextureKind.FABRIC_LINEN).addSphere(0f, 0.55f, -0.56f, 0.30f, 0.08f, 0.16f, 5, 10)
            }
            DecorKind.VELVET_SOFA -> {
                // Carved Victorian mahogany & crimson velvet 2-seater settee with turned walnut legs & tufted cushions (front +Z)
                for (px in listOf(-0.68f, 0.68f)) {
                    for (pz in listOf(-0.28f, 0.28f)) {
                        lb(TextureKind.DARK_WOOD).addTurnedSpindle(px, 0f, pz, 0.18f, turnedBunFootProfile, sides = 10)
                    }
                }
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.22f, 0f, 1.50f, 0.12f, 0.68f, bevel = 0.018f)
                lb(TextureKind.CARPET_CRIMSON).addTuftedCushion(-0.34f, 0.35f, 0.04f, 0.68f, 0.16f, 0.54f)
                lb(TextureKind.CARPET_CRIMSON).addTuftedCushion(0.34f, 0.35f, 0.04f, 0.68f, 0.16f, 0.54f)
                lb(TextureKind.CARPET_CRIMSON).addTuftedCushion(0f, 0.68f, -0.24f, 1.40f, 0.52f, 0.16f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.96f, -0.27f, 1.48f, 0.08f, 0.10f, bevel = 0.016f)
                lb(TextureKind.CARPET_CRIMSON).addChamferedBox(-0.70f, 0.48f, 0.02f, 0.14f, 0.28f, 0.62f, bevel = 0.020f)
                lb(TextureKind.CARPET_CRIMSON).addChamferedBox(0.70f, 0.48f, 0.02f, 0.14f, 0.28f, 0.62f, bevel = 0.020f)
                lb(TextureKind.CARPET_CRIMSON).addSphere(-0.70f, 0.62f, 0.02f, 0.095f, 0.095f, 0.32f, 6, 10)
                lb(TextureKind.CARPET_CRIMSON).addSphere(0.70f, 0.62f, 0.02f, 0.095f, 0.095f, 0.32f, 6, 10)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0f, 0.98f, -0.24f, 0.38f, 0.07f, 0.05f, bevel = 0.010f)
            }
            DecorKind.ARMCHAIR -> {
                for (px in listOf(-0.30f, 0.30f)) {
                    for (pz in listOf(-0.26f, 0.26f)) {
                        lb(TextureKind.DARK_WOOD).addTurnedSpindle(px, 0f, pz, 0.18f, turnedBunFootProfile, sides = 10)
                    }
                }
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.22f, 0f, 0.72f, 0.10f, 0.66f, bevel = 0.016f)
                lb(TextureKind.CARPET_CRIMSON).addTuftedCushion(0f, 0.35f, 0.04f, 0.60f, 0.16f, 0.52f)
                lb(TextureKind.CARPET_CRIMSON).addTuftedCushion(0f, 0.66f, -0.24f, 0.64f, 0.50f, 0.14f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(-0.34f, 0.48f, 0.02f, 0.09f, 0.28f, 0.58f, bevel = 0.014f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0.34f, 0.48f, 0.02f, 0.09f, 0.28f, 0.58f, bevel = 0.014f)
                lb(TextureKind.CARPET_CRIMSON).addSphere(-0.34f, 0.62f, 0.02f, 0.068f, 0.062f, 0.30f, 5, 8)
                lb(TextureKind.CARPET_CRIMSON).addSphere(0.34f, 0.62f, 0.02f, 0.068f, 0.062f, 0.30f, 5, 8)
            }
            DecorKind.SIDE_TABLE -> {
                lb(TextureKind.DARK_WOOD).addTurnedSpindle(0f, 0.04f, 0f, 0.62f, turnedTableLegProfile, sides = 12)
                lb(TextureKind.DARK_WOOD).addCylinder(0f, 0.04f, 0f, 0.26f, 0.18f, 0.08f, 12)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.68f, 0f, 0.64f, 0.06f, 0.64f, bevel = 0.014f)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.77f, 0f, 0.08f, 0.04f, 0.14f, 10)
                lb(TextureKind.FABRIC_LINEN).addCylinder(0f, 0.89f, 0f, 0.026f, 0.024f, 0.14f, 8)
            }
            DecorKind.GRANDFATHER_CLOCK -> {
                // Tall antique gothic pendulum grandfather clock with ogive hood, hands & turned brass finials (front +Z)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.18f, 0f, 0.62f, 0.36f, 0.44f, bevel = 0.018f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 1.04f, 0f, 0.48f, 1.38f, 0.34f, bevel = 0.016f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 1.94f, 0.01f, 0.62f, 0.46f, 0.40f, bevel = 0.016f)
                lb(TextureKind.DARK_WOOD).addGothicArchFrame(0f, 2.15f, 0.02f, halfSpan = 0.32f, archRise = 0.20f, frameThick = 0.08f, depth = 0.36f, segsPerSide = 4)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 2.40f, 0.02f, 0.036f, 0.016f, 0.12f, 10)
                lb(TextureKind.GOLD_BRASS).addSphere(0f, 2.48f, 0.02f, 0.044f, 0.044f, 0.044f, 5, 8)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0f, 1.94f, 0.215f, 0.38f, 0.34f, 0.032f, bevel = 0.008f)
                lb(TextureKind.FABRIC_LINEN).addSphere(0f, 1.94f, 0.232f, 0.145f, 0.145f, 0.014f, 5, 14)
                lb(TextureKind.VAMPIRE_HAIR).addBox(0f, 1.98f, 0.246f, 0.018f, 0.09f, 0.010f)
                lb(TextureKind.VAMPIRE_HAIR).addBox(0.04f, 1.94f, 0.246f, 0.08f, 0.016f, 0.010f)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 1.02f, 0.18f, 0.032f, 0.78f, 0.02f)
                lb(TextureKind.GOLD_BRASS).addSphere(0f, 0.68f, 0.19f, 0.094f, 0.094f, 0.028f, 6, 12)
            }
            DecorKind.WALL_PAINTING -> {
                // Multi-variant ornate gold-framed gothic oil painting hung cleanly at eye level (ZERO crosses!)
                val variant = abs(dp.id.hashCode()) % 4
                val col = variant % 2
                val row = variant / 2
                val u0 = col * 0.5f + 0.006f
                val u1 = (col + 1) * 0.5f - 0.006f
                val v0 = row * 0.5f + 0.006f
                val v1 = (row + 1) * 0.5f - 0.006f
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 1.72f, 0.022f, 1.24f, 1.42f, 0.045f, bevel = 0.014f)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0f, 1.72f, 0.042f, 1.16f, 1.34f, 0.045f, bevel = 0.014f)
                lb(TextureKind.GOTHIC_PORTRAIT).addBoxUV(0f, 1.72f, 0.068f, 1.00f, 1.18f, 0.022f, u0, v0, u1, v1)
            }
            DecorKind.CRIMSON_RUG -> {
                lb(TextureKind.CARPET_CRIMSON).addChamferedBox(0f, 0.012f, 0f, 1.78f, 0.024f, 2.50f, bevel = 0.008f)
            }
            DecorKind.WINE_BARREL -> {
                lb(TextureKind.BARREL_WOOD).addBarrel(0f, 0f, radius = 0.34f, height = 0.88f, sides = 12)
                lb(TextureKind.RUSTED_IRON).addCylinder(0f, 0.16f, 0f, 0.335f, 0.345f, 0.045f, 12)
                lb(TextureKind.RUSTED_IRON).addCylinder(0f, 0.72f, 0f, 0.345f, 0.335f, 0.045f, 12)
            }
            DecorKind.WOOD_CRATE -> {
                lb(TextureKind.BARREL_WOOD).addChamferedBox(0f, 0.38f, 0f, 0.76f, 0.76f, 0.76f, bevel = 0.022f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.38f, 0.39f, 0.78f, 0.12f, 0.032f, bevel = 0.008f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.38f, -0.39f, 0.78f, 0.12f, 0.032f, bevel = 0.008f)
                lb(TextureKind.RUSTED_IRON).addChamferedBox(0f, 0.74f, 0f, 0.79f, 0.06f, 0.79f, bevel = 0.014f)
            }
            DecorKind.KITCHEN_STOVE -> {
                lb(TextureKind.RUSTED_IRON).addChamferedBox(0f, 0.44f, 0f, 1.32f, 0.88f, 0.72f, bevel = 0.018f)
                lb(TextureKind.SAFE_METAL).addChamferedBox(0f, 0.90f, 0f, 1.38f, 0.06f, 0.76f, bevel = 0.014f)
                for (bx in listOf(-0.34f, 0.28f)) {
                    for (bz in listOf(-0.16f, 0.16f)) {
                        lb(TextureKind.RUSTED_IRON).addCylinder(bx, 0.945f, bz, 0.13f, 0.12f, 0.028f, 12)
                    }
                }
                lb(TextureKind.GOLD_BRASS).addChamferedBox(-0.28f, 0.44f, 0.38f, 0.44f, 0.36f, 0.042f, bevel = 0.008f)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0.32f, 0.44f, 0.38f, 0.38f, 0.36f, 0.042f, bevel = 0.008f)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 0.86f, 0.41f, 1.26f, 0.035f, 0.035f)
                lb(TextureKind.RUSTED_IRON).addCylinder(-0.42f, 1.95f, -0.22f, 0.11f, 0.11f, 2.10f, 12)
                lb(TextureKind.GOLD_BRASS).addCylinder(0.28f, 1.09f, 0.14f, 0.21f, 0.17f, 0.28f, 12)
                lb(TextureKind.GOLD_BRASS).addSphere(0.28f, 1.24f, 0.14f, 0.17f, 0.055f, 0.17f, 5, 10)
            }
            DecorKind.FLOOR_CANDELABRA -> {
                lb(TextureKind.GOLD_BRASS).addTurnedSpindle(0f, 0f, 0f, 1.54f, turnedTableLegProfile, sides = 10)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.06f, 0f, 0.25f, 0.13f, 0.12f, 12)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 1.54f, 0f, 0.08f, 0.23f, 0.10f, 12)
                for (k in 0 until 3) {
                    val ang = k * (2f * PI.toFloat() / 3f)
                    val cx = cos(ang) * 0.11f
                    val cz = sin(ang) * 0.11f
                    lb(TextureKind.FABRIC_LINEN).addCylinder(cx, 1.68f, cz, 0.026f, 0.024f, 0.22f, 8)
                }
            }
            DecorKind.STUDY_DESK -> {
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.74f, 0f, 1.38f, 0.08f, 0.72f, bevel = 0.016f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(-0.48f, 0.36f, 0f, 0.36f, 0.72f, 0.64f, bevel = 0.014f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0.48f, 0.36f, 0f, 0.36f, 0.72f, 0.64f, bevel = 0.014f)
                lb(TextureKind.DARK_WOOD).addBox(0f, 0.44f, -0.28f, 0.66f, 0.56f, 0.06f)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(-0.48f, 0.52f, 0.34f, 0.14f, 0.032f, 0.04f, bevel = 0.006f)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0.48f, 0.52f, 0.34f, 0.14f, 0.032f, 0.04f, bevel = 0.006f)
                lb(TextureKind.FABRIC_LINEN).addChamferedBox(-0.08f, 0.79f, 0.04f, 0.34f, 0.022f, 0.26f, bevel = 0.005f)
                lb(TextureKind.GOLD_BRASS).addCylinder(0.36f, 0.84f, -0.14f, 0.06f, 0.05f, 0.12f, 8)
            }
            DecorKind.BATHTUB -> {
                lb(TextureKind.FABRIC_LINEN).addChamferedBox(0f, 0.12f, 0f, 0.78f, 0.12f, 1.48f, bevel = 0.020f)
                lb(TextureKind.FABRIC_LINEN).addChamferedBox(-0.36f, 0.36f, 0f, 0.09f, 0.46f, 1.50f, bevel = 0.020f)
                lb(TextureKind.FABRIC_LINEN).addChamferedBox(0.36f, 0.36f, 0f, 0.09f, 0.46f, 1.50f, bevel = 0.020f)
                lb(TextureKind.FABRIC_LINEN).addChamferedBox(0f, 0.36f, -0.71f, 0.80f, 0.46f, 0.09f, bevel = 0.020f)
                lb(TextureKind.FABRIC_LINEN).addChamferedBox(0f, 0.36f, 0.71f, 0.80f, 0.46f, 0.09f, bevel = 0.020f)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.66f, -0.68f, 0.036f, 0.036f, 0.22f, 8)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0f, 0.74f, -0.58f, 0.06f, 0.05f, 0.18f, bevel = 0.010f)
            }
            DecorKind.GOTHIC_PILLAR -> {
                // True Fluted Gothic Stone Column with stepped chamfered plinth, brass ring & capital!
                lb(TextureKind.STONE_WALL).addChamferedBox(0f, 0.14f, 0f, 0.64f, 0.28f, 0.64f, bevel = 0.024f)
                lb(TextureKind.STONE_WALL).addFlutedColumn(0f, 1.65f, 0f, 0.24f, 0.21f, 2.74f, flutes = 10)
                lb(TextureKind.STONE_WALL).addChamferedBox(0f, 3.16f, 0f, 0.66f, 0.28f, 0.66f, bevel = 0.024f)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0f, 3.00f, 0f, 0.56f, 0.06f, 0.56f, bevel = 0.012f)
            }
            DecorKind.NOSFERATU_STATUE_1, DecorKind.NOSFERATU_STATUE_2, DecorKind.NOSFERATU_STATUE_3 -> {
                // True Sculpted Gothic Vampire Statues atop stepped stone pedestals (ZERO crosses!)
                val stone = lb(TextureKind.STATUE_STONE)
                stone.addChamferedBox(0f, 0.16f, 0f, 1.18f, 0.32f, 1.18f, bevel = 0.028f)
                stone.addFrustumBox(0f, 0.62f, 0f, 0.94f, 0.94f, 0.78f, 0.78f, 0.62f)
                stone.addChamferedBox(0f, 0.96f, 0f, 0.98f, 0.09f, 0.98f, bevel = 0.018f)

                val coatSrc = MeshBuilder().apply { addNosferatuCoatTorsoMesh() }.build()
                val collarSrc = MeshBuilder().apply { addNosferatuCollarMesh(10) }.build()
                val capeSrc = MeshBuilder().apply { addSculptedCapeMesh(0.50f, 0.92f, 1.16f, 10, 6) }.build()
                val headSrc = MeshBuilder().apply { addSculptedHeadMesh(0.30f, 0.38f, 0.32f, pointedEars = true, sides = 16) }.build()
                val armSrc = MeshBuilder().apply { addAnchoredLimb(0.36f, 0.072f, 0.056f, sides = 10) }.build()
                val clawSrc = MeshBuilder().apply { addSculptedHandMesh(clawed = true) }.build()

                when (dp.kind) {
                    DecorKind.NOSFERATU_STATUE_1 -> {
                        // Stoic Aristocrat Nosferatu gripping folded cloak
                        stone.addTransformedMesh(coatSrc, 0f, 1.56f, 0f)
                        stone.addTransformedMesh(collarSrc, 0f, 2.20f, -0.02f)
                        stone.addTransformedMesh(capeSrc, 0f, 2.18f, -0.06f, rotXDeg = 6f)
                        stone.addTransformedMesh(headSrc, 0f, 2.24f, 0.03f)
                        stone.addTransformedMesh(armSrc, -0.27f, 2.10f, 0.02f, rotXDeg = -32f, rotZDeg = 18f)
                        stone.addTransformedMesh(armSrc, 0.27f, 2.10f, 0.02f, rotXDeg = -32f, rotZDeg = -18f)
                    }
                    DecorKind.NOSFERATU_STATUE_2 -> {
                        // Hunting Nosferatu lunging forward with outstretched vampire talons
                        stone.addTransformedMesh(coatSrc, 0f, 1.54f, 0f, rotXDeg = 8f)
                        stone.addTransformedMesh(collarSrc, 0f, 2.18f, 0.02f, rotXDeg = 8f)
                        stone.addTransformedMesh(capeSrc, 0f, 2.16f, -0.05f, rotXDeg = 18f)
                        stone.addTransformedMesh(headSrc, 0f, 2.22f, 0.08f, rotXDeg = -8f)
                        stone.addTransformedMesh(armSrc, -0.26f, 2.08f, 0.08f, rotXDeg = -76f, rotZDeg = 12f)
                        stone.addTransformedMesh(armSrc, 0.26f, 2.08f, 0.08f, rotXDeg = -76f, rotZDeg = -12f)
                        stone.addTransformedMesh(clawSrc, -0.185f, 1.995f, 0.421f, rotXDeg = -78f, rotZDeg = 12f)
                        stone.addTransformedMesh(clawSrc, 0.185f, 1.995f, 0.421f, rotXDeg = -78f, rotZDeg = -12f)
                    }
                    else -> {
                        // Gargoyle-Crouching Nosferatu with roaring head & wide flared wing-cloak
                        stone.addTransformedMesh(coatSrc, 0f, 1.38f, 0.04f, rotXDeg = 20f)
                        stone.addTransformedMesh(collarSrc, 0f, 1.98f, 0.14f, rotXDeg = 14f)
                        stone.addTransformedMesh(capeSrc, 0f, 1.96f, 0.04f, rotXDeg = 32f)
                        stone.addTransformedMesh(headSrc, 0f, 2.02f, 0.22f, rotXDeg = -18f)
                        stone.addTransformedMesh(armSrc, -0.28f, 1.88f, 0.14f, rotXDeg = -46f, rotZDeg = 22f)
                        stone.addTransformedMesh(armSrc, 0.28f, 1.88f, 0.14f, rotXDeg = -46f, rotZDeg = -22f)
                    }
                }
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

    /**
     * Bakes an opulent 2nd-story Gothic Palace exterior upper wall & crenellated stone parapet
     * above the Floor 1 North & East Garden boundary so the Manor looms grandly under the moonlit skybox!
     */
    private fun bakeExteriorManorUpperFacade(
        builders: MutableMap<TextureKind, MeshBuilder>,
        baseY: Float,
        s: Float,
        wallH: Float
    ) {
        fun b(tex: TextureKind): MeshBuilder = builders.getOrPut(tex) { MeshBuilder() }
        val upperH = 3.75f
        val upperCy = baseY + wallH + upperH * 0.5f

        // North Garden-facing second-story mansion wall (tz = 5, tx in 0..23)
        val northWallW = 24f * s
        val northCx = 12f * s
        val northCz = 5.5f * s
        b(TextureKind.STONE_WALL).addBox(northCx, upperCy, northCz, northWallW, upperH, s)
        // Carved stone belt course between 1st and 2nd floors + roof cornice
        b(TextureKind.STONE_WALL).addBox(northCx, baseY + wallH + 0.08f, 5.0f * s - 0.08f, northWallW + 0.16f, 0.20f, 0.22f)
        b(TextureKind.STONE_WALL).addBox(northCx, baseY + wallH + upperH + 0.08f, northCz, northWallW + 0.24f, 0.24f, s + 0.22f)
        for (tx in 0..23) {
            val wx = (tx + 0.5f) * s
            // Battlement merlons along the roofline
            b(TextureKind.STONE_WALL).addBox(wx, baseY + wallH + upperH + 0.42f, 5.0f * s + 0.14f, s * 0.54f, 0.48f, 0.34f)
            // Exterior 1st-floor & 2nd-floor large Gothic windows overlooking the Backyard Garden
            if (tx in listOf(2, 4, 8, 10, 12, 14, 18, 20)) {
                bakeGothicWindow(builders, wx, baseY, 5.0f * s, rotYDeg = 180f, hasDrapes = false)
                bakeGothicWindow(builders, wx, baseY + wallH + 0.08f, 5.0f * s, rotYDeg = 180f, hasDrapes = false)
            }
        }

        // East Statue-Grove-facing Manor wing wall (tx = 23, tz in 5..9)
        val eastWallL = 5f * s
        val eastCx = 23.5f * s
        val eastCz = 7.5f * s
        b(TextureKind.STONE_WALL).addBox(eastCx, upperCy, eastCz, s, upperH, eastWallL)
        b(TextureKind.STONE_WALL).addBox(24.0f * s + 0.08f, baseY + wallH + 0.08f, eastCz, 0.22f, 0.20f, eastWallL + 0.16f)
        b(TextureKind.STONE_WALL).addBox(eastCx, baseY + wallH + upperH + 0.08f, eastCz, s + 0.22f, 0.24f, eastWallL + 0.24f)
        for (tz in 5..9) {
            val wz = (tz + 0.5f) * s
            b(TextureKind.STONE_WALL).addBox(24.0f * s - 0.14f, baseY + wallH + upperH + 0.42f, wz, 0.34f, 0.48f, s * 0.54f)
            if (tz == 7 || tz == 9) {
                bakeGothicWindow(builders, 24.0f * s, baseY, wz, rotYDeg = 90f, hasDrapes = false)
                bakeGothicWindow(builders, 24.0f * s, baseY + wallH + 0.08f, wz, rotYDeg = 90f, hasDrapes = false)
            }
        }
    }

    /**
     * Bakes a grand 2.02m wide x 2.38m tall arched Gothic palace window with carved mahogany casing,
     * golden arch keystone, luminous diamond-lattice moonlit stained glass, and (indoors) velvet drapes.
     * Local +Z faces outward from the mounted wall surface into the room/garden.
     */
    private fun bakeGothicWindow(
        builders: MutableMap<TextureKind, MeshBuilder>,
        wallX: Float,
        baseY: Float,
        wallZ: Float,
        rotYDeg: Float,
        hasDrapes: Boolean = true
    ) {
        val local = mutableMapOf<TextureKind, MeshBuilder>()
        fun lb(tex: TextureKind): MeshBuilder = local.getOrPut(tex) { MeshBuilder() }

        val centerY = 1.90f
        // Main towering stained-glass bay (width 1.66m x height 2.16m -> y = 0.82 .. 2.98m)
        lb(TextureKind.STAINED_GLASS_WINDOW).addBox(0f, centerY, 0.045f, 1.66f, 2.16f, 0.04f)
        lb(TextureKind.STAINED_GLASS_WINDOW).addBox(0f, 3.04f, 0.045f, 1.08f, 0.24f, 0.04f)
        // Carved mahogany jamb casing, sill ledge, and stepped gothic pediment arch
        lb(TextureKind.DARK_WOOD).addBox(-0.90f, centerY, 0.075f, 0.14f, 2.26f, 0.09f)
        lb(TextureKind.DARK_WOOD).addBox(0.90f, centerY, 0.075f, 0.14f, 2.26f, 0.09f)
        lb(TextureKind.DARK_WOOD).addBox(0f, 0.74f, 0.11f, 2.12f, 0.14f, 0.18f) // Sill shelf
        lb(TextureKind.DARK_WOOD).addBox(0f, 3.02f, 0.085f, 1.96f, 0.13f, 0.11f)
        lb(TextureKind.DARK_WOOD).addBox(0f, 3.16f, 0.085f, 1.32f, 0.12f, 0.11f)
        // Golden brass cresting, arch boss & sill trim
        lb(TextureKind.GOLD_BRASS).addBox(0f, 0.79f, 0.13f, 2.02f, 0.04f, 0.14f)
        lb(TextureKind.GOLD_BRASS).addSphere(0f, 3.16f, 0.14f, 0.08f, 0.08f, 0.06f, 4, 8)
        lb(TextureKind.GOLD_BRASS).addSphere(-0.90f, 3.04f, 0.13f, 0.055f, 0.055f, 0.055f, 4, 6)
        lb(TextureKind.GOLD_BRASS).addSphere(0.90f, 3.04f, 0.13f, 0.055f, 0.055f, 0.055f, 4, 6)

        if (hasDrapes) {
            // Luxurious royal crimson velvet side curtains & valance held by brass tiebacks
            lb(TextureKind.CARPET_CRIMSON).addBox(0f, 2.94f, 0.135f, 2.02f, 0.24f, 0.10f)
            lb(TextureKind.CARPET_CRIMSON).addBox(-0.84f, 1.88f, 0.125f, 0.28f, 2.02f, 0.09f)
            lb(TextureKind.CARPET_CRIMSON).addBox(0.84f, 1.88f, 0.125f, 0.28f, 2.02f, 0.09f)
            lb(TextureKind.GOLD_BRASS).addBox(-0.84f, 1.56f, 0.155f, 0.30f, 0.06f, 0.08f)
            lb(TextureKind.GOLD_BRASS).addBox(0.84f, 1.56f, 0.155f, 0.30f, 0.06f, 0.08f)
        }

        for ((tex, sub) in local) {
            val mesh = sub.build()
            builders.getOrPut(tex) { MeshBuilder() }
                .addTransformedMesh(mesh, wallX, baseY, wallZ, rotYDeg = rotYDeg)
        }
    }

    /**
     * Bakes tall Gothic palace windows on unobstructed interior wall bays, royal crimson carpet runners,
     * golden ceiling crown moldings, and carved timber wainscoting/pilasters across Floors 1, 2, and 3!
     */
    private fun bakePalaceWindowsAndLuxury(
        builders: MutableMap<TextureKind, MeshBuilder>,
        floor: Int,
        baseY: Float,
        s: Float,
        wallH: Float
    ) {
        fun b(tex: TextureKind): MeshBuilder = builders.getOrPut(tex) { MeshBuilder() }
        fun wx(tx: Int) = (tx + 0.5f) * s
        fun wz(tz: Int) = (tz + 0.5f) * s

        when (floor) {
            1 -> {
                // Tall moonlit Gothic Windows in Library, Grand Main Hall, Sitting Lounge & Manager's Office
                bakeGothicWindow(builders, wx(2), baseY, 6.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(10), baseY, 6.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(12), baseY, 6.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(18), baseY, 6.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, 23.0f * s, baseY, wz(7), rotYDeg = -90f)
                bakeGothicWindow(builders, wx(17), baseY, 13.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, 23.0f * s, baseY, wz(14), rotYDeg = -90f)

                // Plush Royal Crimson Carpet Runners along the Grand Main Hall (center aisle tx = 11)
                b(TextureKind.CARPET_CRIMSON).addBox(wx(11), baseY + 0.012f, 7.6f * s, 1.56f, 0.022f, 4.2f * s)
                b(TextureKind.GOLD_BRASS).addBox(wx(11) - 0.80f, baseY + 0.014f, 7.6f * s, 0.05f, 0.024f, 4.2f * s)
                b(TextureKind.GOLD_BRASS).addBox(wx(11) + 0.80f, baseY + 0.014f, 7.6f * s, 0.05f, 0.024f, 4.2f * s)

                // Carved Dark Wood Crown Molding & Golden Cornice Trim around Grand Main Hall perimeter
                b(TextureKind.DARK_WOOD).addBox(wx(11), baseY + wallH - 0.09f, 6.04f * s, 7.0f * s, 0.16f, 0.10f)
                b(TextureKind.GOLD_BRASS).addBox(wx(11), baseY + wallH - 0.19f, 6.04f * s, 7.0f * s, 0.05f, 0.12f)
                b(TextureKind.DARK_WOOD).addBox(8.04f * s, baseY + wallH - 0.09f, 8.0f * s, 0.10f, 0.16f, 4.0f * s)
                b(TextureKind.DARK_WOOD).addBox(14.96f * s, baseY + wallH - 0.09f, 8.0f * s, 0.10f, 0.16f, 4.0f * s)
            }
            2 -> {
                // Tall Gothic Windows across the 3 Royal Dining Halls + Nosferatu's Master Chamber
                bakeGothicWindow(builders, wx(3), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(5), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(10), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(12), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(17), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(19), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(18), baseY, 9.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, 22.0f * s, baseY, wz(10), rotYDeg = -90f)
                bakeGothicWindow(builders, 22.0f * s, baseY, wz(12), rotYDeg = -90f)

                // Golden ceiling trim & wainscot rails along Kings' Promenade (tz = 7)
                b(TextureKind.GOLD_BRASS).addBox(11.5f * s, baseY + wallH - 0.14f, 6.96f * s, 18.8f * s, 0.06f, 0.10f)
                b(TextureKind.GOLD_BRASS).addBox(11.5f * s, baseY + wallH - 0.14f, 8.04f * s, 18.8f * s, 0.06f, 0.10f)
                // Fluted mahogany pilasters framing the Royal Banquet Hall bay
                for (px in listOf(8.12f * s, 14.88f * s)) {
                    b(TextureKind.DARK_WOOD).addBox(px, baseY + wallH * 0.5f, 4.0f * s, 0.18f, wallH, 0.22f)
                    b(TextureKind.GOLD_BRASS).addBox(px, baseY + 0.14f, 4.0f * s, 0.24f, 0.28f, 0.28f)
                    b(TextureKind.GOLD_BRASS).addBox(px, baseY + wallH - 0.14f, 4.0f * s, 0.24f, 0.26f, 0.28f)
                }
            }
            3 -> {
                // Grand Third Floor Gallery & Royal Music Hall Gothic Windows
                bakeGothicWindow(builders, wx(9), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(13), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, 8.0f * s, baseY, wz(5), rotYDeg = 90f)
                bakeGothicWindow(builders, 8.0f * s, baseY, wz(8), rotYDeg = 90f)
                bakeGothicWindow(builders, 16.0f * s, baseY, wz(5), rotYDeg = -90f)
                bakeGothicWindow(builders, 16.0f * s, baseY, wz(7), rotYDeg = -90f)
                bakeGothicWindow(builders, wx(11), baseY, 18.0f * s, rotYDeg = 180f)
                bakeGothicWindow(builders, 7.0f * s, baseY, wz(15), rotYDeg = 90f)
                bakeGothicWindow(builders, 17.0f * s, baseY, wz(15), rotYDeg = -90f)

                // Grand Crimson & Gold Ceremonial Carpet Runner down Floor 3 Hall & Music Stage
                b(TextureKind.CARPET_CRIMSON).addBox(wx(11), baseY + 0.012f, 6.2f * s, 1.80f, 0.022f, 6.8f * s)
                b(TextureKind.GOLD_BRASS).addBox(wx(11) - 0.92f, baseY + 0.014f, 6.2f * s, 0.06f, 0.024f, 6.8f * s)
                b(TextureKind.GOLD_BRASS).addBox(wx(11) + 0.92f, baseY + 0.014f, 6.2f * s, 0.06f, 0.024f, 6.8f * s)
                b(TextureKind.CARPET_CRIMSON).addBox(12.0f * s, baseY + 0.012f, 15.5f * s, 5.4f * s, 0.022f, 3.6f * s)
                b(TextureKind.GOLD_BRASS).addBox(12.0f * s, baseY + wallH - 0.14f, 13.05f * s, 9.8f * s, 0.07f, 0.12f)
                b(TextureKind.GOLD_BRASS).addBox(12.0f * s, baseY + wallH - 0.14f, 17.95f * s, 9.8f * s, 0.07f, 0.12f)
                // Ornate carved pilasters along Floor 3 Music Hall side walls
                for (px in listOf(7.08f * s, 16.92f * s)) {
                    for (pz in listOf(14.0f * s, 17.0f * s)) {
                        b(TextureKind.DARK_WOOD).addBox(px, baseY + wallH * 0.5f, pz, 0.18f, wallH, 0.24f)
                        b(TextureKind.GOLD_BRASS).addBox(px, baseY + 0.14f, pz, 0.24f, 0.28f, 0.30f)
                        b(TextureKind.GOLD_BRASS).addBox(px, baseY + wallH - 0.14f, pz, 0.24f, 0.26f, 0.30f)
                    }
                }
            }
        }
    }

    private fun bakeDiningTable(
        wood: MeshBuilder, runner: MeshBuilder, brass: MeshBuilder, linen: MeshBuilder,
        dt: ManorMap.DiningTableSpec, baseY: Float
    ) {
        // Beveled royal oak banquet tabletop + chamfered apron skirt
        wood.addFrustumBox(dt.cx, baseY + 0.87f, dt.cz, dt.width - 0.08f, dt.length - 0.08f, dt.width, dt.length, 0.11f)
        wood.addChamferedBox(dt.cx, baseY + 0.77f, dt.cz, dt.width - 0.18f, 0.10f, dt.length - 0.18f, bevel = 0.016f)
        runner.addChamferedBox(dt.cx, baseY + 0.935f, dt.cz, dt.width * 0.42f, 0.024f, dt.length * 0.94f, bevel = 0.006f)
        // Turned oak table legs with brass foot collars
        val legOffX = dt.width * 0.40f
        val legOffZ = dt.length * 0.42f
        for (sx in listOf(-legOffX, legOffX)) {
            for (sz in listOf(-legOffZ, legOffZ)) {
                wood.addTurnedSpindle(dt.cx + sx, baseY, dt.cz + sz, 0.82f, turnedTableLegProfile, sides = 10)
                brass.addCylinder(dt.cx + sx, baseY + 0.04f, dt.cz + sz, 0.072f, 0.068f, 0.08f, 10)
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
                linen.addCylinder(cx, baseY + 1.10f + h * 0.5f, cz, 0.022f, 0.020f, h, 8)
            }
        }
        // Carved high-back dining chairs (turned legs, tufted velvet seat, tall gothic backrest) + place settings!
        val chairCount = if (dt.isCenterRoyal) 4 else 3
        for (i in 0 until chairCount) {
            val zPos = dt.cz - dt.length * 0.36f + i * (dt.length * 0.72f / (chairCount - 1).coerceAtLeast(1))
            for (side in listOf(-1f, 1f)) {
                val cx = dt.cx + side * (dt.width * 0.5f + 0.38f)
                wood.addChamferedBox(cx, baseY + 0.46f, zPos, 0.44f, 0.06f, 0.44f, bevel = 0.012f)
                runner.addTuftedCushion(cx, baseY + 0.505f, zPos, 0.38f, 0.048f, 0.38f)
                for (lx in listOf(-0.18f, 0.18f)) {
                    for (lz in listOf(-0.18f, 0.18f)) {
                        wood.addCylinder(cx + lx, baseY + 0.23f, zPos + lz, 0.024f, 0.030f, 0.46f, 8)
                    }
                }
                wood.addChamferedBox(cx + side * 0.20f, baseY + 0.88f, zPos - 0.18f, 0.052f, 0.84f, 0.052f, bevel = 0.008f)
                wood.addChamferedBox(cx + side * 0.20f, baseY + 0.88f, zPos + 0.18f, 0.052f, 0.84f, 0.052f, bevel = 0.008f)
                wood.addChamferedBox(cx + side * 0.20f, baseY + 1.28f, zPos, 0.06f, 0.10f, 0.44f, bevel = 0.012f)
                runner.addChamferedBox(cx + side * 0.19f, baseY + 0.92f, zPos, 0.055f, 0.56f, 0.28f, bevel = 0.010f)
                val plateX = dt.cx + side * (dt.width * 0.32f)
                linen.addCylinder(plateX, baseY + 0.945f, zPos, 0.13f, 0.14f, 0.022f, 12)
                brass.addCylinder(plateX - side * 0.06f, baseY + 1.01f, zPos + 0.13f, 0.035f, 0.052f, 0.14f, 10)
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

    fun getSkyDomeMesh(): Mesh = skyDome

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
        val p = door.openProgress
        val eased = p * p * (3f - 2f * p)
        val swingAngle = eased * 88f

        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, cx, baseY, cz)
        if (door.isVerticalAxis) {
            Matrix.rotateM(mMat, 0, 90f, 0f, 1f, 0f)
        }
        Matrix.translateM(mMat, 0, -ManorMap.DOOR_LEAF_WIDTH * 0.5f, 0f, 0f)
        Matrix.rotateM(mMat, 0, swingAngle, 0f, 1f, 0f)

        setSpecPower(if (door.isIronBars || door.isForestExitGate) 0.55f else 0.28f)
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
            setSpecPower(0.90f)
            drawCallback(doorWoodHardware, TextureKind.GOLD_BRASS, mMat, 1f, 0.92f, 0.56f)
            // Animated brass door lever depressing smoothly during initial unlatching
            val latchDeg = sin(minOf(p * 3.8f, 1f) * PI.toFloat()) * 28f
            Matrix.setIdentityM(tmpMat, 0)
            Matrix.translateM(tmpMat, 0, ManorMap.DOOR_LEAF_WIDTH - 0.14f, 1.07f, 0f)
            Matrix.rotateM(tmpMat, 0, latchDeg, 0f, 0f, 1f)
            Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
            drawCallback(doorWoodHandle, TextureKind.GOLD_BRASS, subMat, 1f, 0.92f, 0.56f)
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

        val fp = furn.openProgress
        val eased = fp * fp * (3f - 2f * fp)
        when (furn.kind) {
            FurnitureKind.DRAWER -> {
                drawCallback(drawerCabinetShell, TextureKind.DARK_WOOD, mMat, 1f, 1f, 1f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 0.235f, 0.02f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                setSpecPower(0.78f)
                drawCallback(drawerBrassKnob, TextureKind.GOLD_BRASS, subMat, 1f, 0.92f, 0.60f)
                setSpecPower(0.24f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 0.515f, eased * 0.36f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(drawerTrayMesh, TextureKind.ORNATE_DOOR, subMat, 0.98f, 0.92f, 0.85f)
                setSpecPower(0.78f)
                drawCallback(drawerBrassKnob, TextureKind.GOLD_BRASS, subMat, 1f, 0.92f, 0.60f)
            }
            FurnitureKind.CABINET -> {
                drawCallback(cabinetShell, TextureKind.DARK_WOOD, mMat, 1f, 1f, 1f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.38f, 0f, 0.24f)
                Matrix.rotateM(tmpMat, 0, -eased * 105f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(cabinetDoorLeaf, TextureKind.ORNATE_DOOR, subMat, 0.96f, 0.91f, 0.86f)
                setSpecPower(0.78f)
                drawCallback(cabinetDoorKnob, TextureKind.GOLD_BRASS, subMat, 1f, 0.90f, 0.52f)
            }
            FurnitureKind.CHEST -> {
                drawCallback(chestBaseMesh, TextureKind.BARREL_WOOD, mMat, 1f, 1f, 1f)
                setSpecPower(0.65f)
                drawCallback(chestIronTrimMesh, TextureKind.RUSTED_IRON, mMat, 0.86f, 0.82f, 0.80f)
                setSpecPower(0.26f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 0.37f, -0.25f)
                Matrix.rotateM(tmpMat, 0, -eased * 88f, 1f, 0f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(chestLidMesh, TextureKind.BARREL_WOOD, subMat, 1f, 0.95f, 0.90f)
            }
            FurnitureKind.SAFE -> {
                setSpecPower(0.62f)
                drawCallback(safeBodyMesh, TextureKind.SAFE_METAL, mMat, 0.95f, 0.98f, 1.0f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.36f, 0f, 0.31f)
                Matrix.rotateM(tmpMat, 0, -eased * 108f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(safeDoorMesh, TextureKind.SAFE_METAL, subMat, 1.0f, 1.0f, 1.0f)
                drawCallback(safeDialMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.90f, 0.52f)
                Matrix.translateM(subMat, 0, 0.44f, 0.47f, 0.092f)
                Matrix.rotateM(subMat, 0, -eased * 360f, 0f, 0f, 1f)
                drawCallback(safeWheelMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.92f, 0.56f)
            }
            FurnitureKind.RED_SAFE -> {
                setSpecPower(0.66f)
                drawCallback(safeBodyMesh, TextureKind.ITEM_RED, mMat, 0.92f, 0.18f, 0.18f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.36f, 0f, 0.31f)
                Matrix.rotateM(tmpMat, 0, -eased * 108f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(safeDoorMesh, TextureKind.ITEM_RED, subMat, 0.98f, 0.22f, 0.22f)
                drawCallback(safeDialMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.88f, 0.42f)
                Matrix.translateM(subMat, 0, 0.44f, 0.47f, 0.092f)
                Matrix.rotateM(subMat, 0, -eased * 360f, 0f, 0f, 1f)
                drawCallback(safeWheelMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.88f, 0.42f)
            }
            FurnitureKind.LAB_SAFE -> {
                setSpecPower(0.66f)
                drawCallback(safeBodyMesh, TextureKind.SAFE_METAL, mMat, 0.32f, 0.78f, 0.64f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.36f, 0f, 0.31f)
                Matrix.rotateM(tmpMat, 0, -eased * 108f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(safeDoorMesh, TextureKind.SAFE_METAL, subMat, 0.36f, 0.86f, 0.70f)
                drawCallback(safeDialMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.88f, 0.42f)
                Matrix.translateM(subMat, 0, 0.44f, 0.47f, 0.092f)
                Matrix.rotateM(subMat, 0, -eased * 360f, 0f, 0f, 1f)
                drawCallback(safeWheelMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.88f, 0.42f)
            }
            FurnitureKind.BOOKSHELF_SECRET -> {
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, eased * 0.72f, 1.35f, 0f)
                Matrix.scaleM(tmpMat, 0, 1.25f, 2.70f, 0.54f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(unitBeveledCube, TextureKind.BOOKSHELF, subMat, 1.0f, 0.94f, 0.88f)
            }
            FurnitureKind.CLUE_PAINTING -> {
                val slideX = eased * 0.74f
                val variant = abs(furn.id.hashCode()) % 4
                drawSubBox(mMat, TextureKind.DARK_WOOD, 0f, 1.52f, 0.01f, 0.52f, 0.52f, 0.04f, 0.32f, 0.24f, 0.20f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, slideX, 0f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                setSpecPower(0.75f)
                drawCallback(cluePaintingFrameMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.88f, 0.48f)
                setSpecPower(0.18f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, slideX, 1.54f, 0.102f)
                Matrix.scaleM(tmpMat, 0, 0.84f, 1.00f, 0.024f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(paintingCanvasMeshes[variant], TextureKind.GOTHIC_PORTRAIT, subMat, 0.96f, 0.92f, 0.88f)
            }
            FurnitureKind.RECORD_PLAYER -> {
                drawSubBeveledBox(mMat, TextureKind.DARK_WOOD, 0f, 0.42f, 0f, 0.86f, 0.84f, 0.68f, 0.94f, 0.88f, 0.82f)
                drawSubBeveledBox(mMat, TextureKind.GOLD_BRASS, 0f, 0.86f, 0f, 0.88f, 0.05f, 0.70f, 1.0f, 0.88f, 0.46f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.08f, 0.91f, 0f)
                Matrix.rotateM(tmpMat, 0, (timeSec * (if (puzzle.discsPlacedCount > 0) 95f else 10f)) % 360f, 0f, 1f, 0f)
                Matrix.scaleM(tmpMat, 0, 0.42f, 0.03f, 0.42f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(unitCylinder, TextureKind.VAMPIRE_HAIR, subMat, 0.16f, 0.16f, 0.20f)
                // Curved antique brass gramophone horn + tonearm elbow
                setSpecPower(0.90f)
                drawSubCyl(mMat, TextureKind.GOLD_BRASS, 0.24f, 1.02f, -0.14f, 0.07f, 0.30f, 0.07f, 1.0f, 0.88f, 0.42f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0.24f, 1.15f, -0.14f)
                Matrix.rotateM(tmpMat, 0, 180f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(gramophoneHornMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.90f, 0.46f)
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
                    drawSubBeveledBox(mMat, TextureKind.ITEM_GOLD, -0.24f + i * 0.16f, 0.74f, 0.36f, 0.08f, 0.08f, 0.04f, lr * mult, lg * mult, lb * mult)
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
        setSpecPower(0.48f)

        // 4 rubber wheels with alloy hubs
        for (wx in listOf(-0.92f, 0.92f)) {
            for (wz in listOf(-1.25f, 1.25f)) {
                Matrix.setIdentityM(mMat, 0)
                Matrix.translateM(mMat, 0, cx + wx, baseY + 0.30f, cz + wz)
                Matrix.rotateM(mMat, 0, 90f, 0f, 0f, 1f)
                Matrix.scaleM(mMat, 0, 0.60f, 0.28f, 0.60f)
                drawCallback(unitCylinder, TextureKind.DARK_WOOD, mMat, 0.14f, 0.14f, 0.16f)
                drawBoxWorld(TextureKind.SAFE_METAL, cx + wx * 1.03f, baseY + 0.30f, cz + wz, 0.24f, 0.28f, 0.28f, 0.62f, 0.66f, 0.72f)
            }
        }

        // Chamfered midnight blue-grey delivery sedan body
        drawBeveledBoxWorld(TextureKind.SAFE_METAL, cx, vibY + 0.36f, cz, 1.84f, 0.14f, 3.85f, 0.18f, 0.21f, 0.26f)
        drawBeveledBoxWorld(TextureKind.SAFE_METAL, cx - 0.89f, vibY + 0.72f, cz - 0.05f, 0.10f, 0.66f, 2.05f, 0.22f, 0.26f, 0.32f)
        drawBeveledBoxWorld(TextureKind.SAFE_METAL, cx + 0.89f, vibY + 0.72f, cz - 0.05f, 0.10f, 0.66f, 2.05f, 0.22f, 0.26f, 0.32f)
        drawBeveledBoxWorld(TextureKind.SAFE_METAL, cx, vibY + 0.78f, cz + 1.42f, 1.82f, 0.52f, 1.22f, 0.21f, 0.25f, 0.31f)
        drawBeveledBoxWorld(TextureKind.RUSTED_IRON, cx, vibY + 0.68f, cz + 2.05f, 1.22f, 0.32f, 0.08f, 0.20f, 0.22f, 0.25f)
        drawBeveledBoxWorld(TextureKind.SAFE_METAL, cx, vibY + 0.48f, cz + 2.10f, 1.88f, 0.14f, 0.14f, 0.68f, 0.72f, 0.76f)
        drawBeveledBoxWorld(TextureKind.SAFE_METAL, cx, vibY + 1.05f, cz - 1.42f, 1.84f, 1.08f, 1.08f, 0.19f, 0.22f, 0.28f)
        drawBeveledBoxWorld(TextureKind.SAFE_METAL, cx, vibY + 1.66f, cz - 0.28f, 1.76f, 0.10f, 2.10f, 0.18f, 0.22f, 0.27f)
        drawBoxWorld(TextureKind.RUSTED_IRON, cx - 0.85f, vibY + 1.34f, cz + 0.72f, 0.09f, 0.64f, 0.11f, 0.16f, 0.18f, 0.22f)
        drawBoxWorld(TextureKind.RUSTED_IRON, cx + 0.85f, vibY + 1.34f, cz + 0.72f, 0.09f, 0.64f, 0.11f, 0.16f, 0.18f, 0.22f)
        drawBoxWorld(TextureKind.RUSTED_IRON, cx, vibY + 1.56f, cz + 0.75f, 1.72f, 0.08f, 0.09f, 0.16f, 0.18f, 0.22f)

        // Cabin interior dashboard + round spoked steering wheel
        drawBeveledBoxWorld(TextureKind.DARK_WOOD, cx, vibY + 0.96f, cz + 0.68f, 1.66f, 0.28f, 0.42f, 0.20f, 0.18f, 0.17f)
        drawBoxWorld(TextureKind.RUSTED_IRON, cx + 0.36f, vibY + 1.04f, cz + 0.48f, 0.07f, 0.07f, 0.28f, 0.24f, 0.24f, 0.26f)
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, cx + 0.36f, vibY + 1.03f, cz + 0.34f)
        Matrix.rotateM(mMat, 0, 22f, 1f, 0f, 0f)
        drawCallback(steeringWheelMesh, TextureKind.DARK_WOOD, mMat, 0.18f, 0.16f, 0.16f)

        drawBeveledBoxWorld(TextureKind.BARREL_WOOD, cx - 0.42f, vibY + 0.88f, cz + 0.18f, 0.42f, 0.32f, 0.38f, 0.86f, 0.72f, 0.52f)
        drawBoxWorld(TextureKind.ITEM_RED, cx - 0.42f, vibY + 1.05f, cz + 0.18f, 0.44f, 0.03f, 0.08f, 0.78f, 0.18f, 0.18f)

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
        drawBeveledBoxWorld(TextureKind.ITEM_RED, x, baseY + 0.16f, z, 0.44f, 0.26f, 0.34f, 0.94f, 0.18f, 0.15f)
        drawBoxWorld(TextureKind.RUSTED_IRON, x - 0.13f, baseY + 0.17f, z, 0.06f, 0.29f, 0.36f, 0.28f, 0.30f, 0.34f)
        drawBoxWorld(TextureKind.RUSTED_IRON, x + 0.13f, baseY + 0.17f, z, 0.06f, 0.29f, 0.36f, 0.28f, 0.30f, 0.34f)
        drawBeveledBoxWorld(TextureKind.SAFE_METAL, x, baseY + 0.32f, z, 0.22f, 0.08f, 0.20f, 0.62f, 0.65f, 0.70f)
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

    private fun drawBeveledBoxWorld(
        tex: TextureKind, x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, x, y, z)
        Matrix.scaleM(mMat, 0, sx, sy, sz)
        drawCallback(unitBeveledCube, tex, mMat, r, g, b)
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

    private fun drawSubBeveledBox(
        parent: FloatArray, tex: TextureKind,
        ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        System.arraycopy(parent, 0, subMat, 0, 16)
        Matrix.translateM(subMat, 0, ox, oy, oz)
        Matrix.scaleM(subMat, 0, sx, sy, sz)
        drawCallback(unitBeveledCube, tex, subMat, r, g, b)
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
