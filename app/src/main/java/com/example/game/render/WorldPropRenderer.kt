package com.example.game.render

import android.opengl.Matrix
import com.example.game.model.BETA_010_ACTIVE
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
    private lateinit var doorDoubleLeaf: Mesh
    private lateinit var doorDoubleHardware: Mesh
    private lateinit var doorDoubleHandle: Mesh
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

        // Grand Ornate Palace Double-Door Leaf (1.04m wide x 2.68m tall — twin leaves swing symmetrically!)
        val gdw = ManorMap.GRAND_DOUBLE_DOOR_WIDTH * 0.5f
        val gdh = ManorMap.GRAND_DOUBLE_DOOR_HEIGHT
        val gdLeafW = gdw - 0.016f
        val gdLeafH = gdh - 0.020f
        val gdCx = gdw * 0.5f
        val gdCy = gdLeafH * 0.5f + 0.010f
        val ddl = MeshBuilder()
        ddl.addChamferedBox(gdCx, gdCy, 0f, gdLeafW, gdLeafH, 0.118f, bevel = 0.015f)
        // Deep sculpted upper, middle & lower coffered gothic relief panels on BOTH front & back faces
        for (sz in listOf(1f, -1f)) {
            ddl.addFrustumBox(gdCx, gdh * 0.76f, sz * 0.066f, gdLeafW * 0.74f, 0.022f, gdLeafW * 0.62f, 0.010f, gdh * 0.28f)
            ddl.addFrustumBox(gdCx, gdh * 0.48f, sz * 0.066f, gdLeafW * 0.74f, 0.020f, gdLeafW * 0.64f, 0.010f, gdh * 0.16f)
            ddl.addFrustumBox(gdCx, gdh * 0.21f, sz * 0.066f, gdLeafW * 0.74f, 0.022f, gdLeafW * 0.62f, 0.010f, gdh * 0.24f)
            // Carved dark oak vertical stile ribs framing each leaf
            ddl.addChamferedBox(0.06f, gdCy, sz * 0.062f, 0.09f, gdLeafH - 0.06f, 0.018f, bevel = 0.006f)
            ddl.addChamferedBox(gdw - 0.06f, gdCy, sz * 0.062f, 0.09f, gdLeafH - 0.06f, 0.018f, bevel = 0.006f)
        }
        // Heavy meeting astragal rib & cross-rail moldings
        ddl.addChamferedBox(gdw - 0.014f, gdCy, 0f, 0.056f, gdLeafH, 0.132f, bevel = 0.008f)
        ddl.addChamferedBox(gdCx, gdh * 0.59f, 0f, gdLeafW, 0.11f, 0.130f, bevel = 0.012f)
        ddl.addChamferedBox(gdCx, gdh * 0.36f, 0f, gdLeafW, 0.11f, 0.130f, bevel = 0.012f)
        doorDoubleLeaf = ddl.build()

        // Grand brass double-door hardware: escutcheons, tall kickplate, 4 heavy hinge knuckles & twin lion-ring knockers!
        val ddh = MeshBuilder()
        for (sz in listOf(1f, -1f)) {
            ddh.addChamferedBox(gdw - 0.14f, 1.12f, sz * 0.068f, 0.092f, 0.34f, 0.022f, bevel = 0.006f)
            ddh.addChamferedBox(gdCx, 0.14f, sz * 0.064f, gdLeafW * 0.88f, 0.22f, 0.014f, bevel = 0.004f)
            // Ornate upper-panel brass medallion & hanging ring knocker
            ddh.addCylinder(gdCx, gdh * 0.62f, sz * 0.072f, 0.075f, 0.068f, 0.024f, 12)
            ddh.addSphere(gdCx, gdh * 0.62f, sz * 0.088f, 0.036f, 0.036f, 0.030f, 6, 10)
            ddh.addCylinder(gdCx, gdh * 0.545f, sz * 0.088f, 0.068f, 0.068f, 0.018f, 12)
            // Brass corner boss studs along kickplate & lock rail
            for (bx in listOf(0.14f, gdCx, gdw - 0.14f)) {
                ddh.addSphere(bx, gdh * 0.59f, sz * 0.070f, 0.022f, 0.022f, 0.018f, 4, 6)
                ddh.addSphere(bx, gdh * 0.36f, sz * 0.070f, 0.022f, 0.022f, 0.018f, 4, 6)
            }
        }
        for (hy in listOf(0.30f, 1.02f, 1.76f, 2.40f)) {
            ddh.addCylinder(0.018f, hy, 0.056f, 0.024f, 0.024f, 0.17f, 10)
            ddh.addSphere(0.018f, hy + 0.09f, 0.056f, 0.028f, 0.028f, 0.028f, 4, 8)
        }
        doorDoubleHardware = ddh.build()

        val ddhl = MeshBuilder()
        for (sz in listOf(1f, -1f)) {
            ddhl.addCylinder(0f, 0f, sz * 0.092f, 0.016f, 0.016f, 0.056f, 8)
            ddhl.addChamferedBox(-0.075f, 0f, sz * 0.120f, 0.165f, 0.030f, 0.026f, bevel = 0.007f)
            ddhl.addSphere(-0.150f, 0f, sz * 0.120f, 0.020f, 0.020f, 0.020f, 4, 6)
        }
        doorDoubleHandle = ddhl.build()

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
            tx <= 6 && tz <= 5 -> TextureKind.MINE_ROCK
            tx in 14..20 && tz <= 8 -> TextureKind.LAB_TILE
            tx in 14..20 && tz in 9..15 -> TextureKind.PANEL_METAL
            tx <= 5 && tz >= 12 -> TextureKind.PRISON_WALL
            else -> TextureKind.STONE_WALL
        }
        1 -> if (BETA_010_ACTIVE) {
            when {
                tx in 26..34 && tz in 4..14 -> TextureKind.GUESTHOUSE_WALL
                tx in 1..3 && tz in 7..9 -> TextureKind.KITCHEN_WALL
                tx in 5..6 && tz in 7..9 -> TextureKind.PORCELAIN_TILE
                tx in 16..19 && tz in 3..5 -> TextureKind.PANEL_METAL
                tx in 1..3 && tz in 3..5 -> TextureKind.ARCHIVE_WOOD
                tx in 5..6 && tz in 3..5 -> TextureKind.ARCHIVE_WOOD
                tx in 12..14 && tz in 3..5 -> TextureKind.ARCHIVE_WOOD
                tx in 15..19 && tz in 7..9 -> TextureKind.PANEL_METAL
                tx in 1..6 && tz in 11..13 -> TextureKind.LIBRARY_WALL
                tx in 15..19 && tz in 11..13 -> TextureKind.ROYAL_WALL
                else -> TextureKind.PALACE_WALLPAPER
            }
        } else {
            when {
                tx <= 7 && tz in 6..14 -> TextureKind.LIBRARY_WALL
                tx <= 7 && tz >= 15 -> TextureKind.ARCHIVE_WOOD
                tx in 13..21 && tz in 14..20 -> TextureKind.PANEL_METAL
                tx >= 30 && tz in 8..13 -> TextureKind.GENERATOR_STEEL
                tx >= 31 && tz >= 22 -> TextureKind.PORCELAIN_TILE
                tx >= 24 && tz >= 15 -> TextureKind.GUESTHOUSE_WALL
                else -> TextureKind.PALACE_WALLPAPER
            }
        }
        2 -> if (BETA_010_ACTIVE) {
            when {
                tx in 14..19 && tz in 3..5 -> TextureKind.ROYAL_WALL
                tx in 14..19 && tz in 7..9 -> TextureKind.LIBRARY_WALL
                tx in 1..4 && tz in 7..8 -> TextureKind.ARCHIVE_WOOD
                tx in 1..4 && tz in 10..13 -> TextureKind.PORCELAIN_TILE
                tx in 14..19 && tz in 11..13 -> TextureKind.ARCHIVE_WOOD
                tx in 8..11 && tz in 11..13 -> TextureKind.PALACE_WALLPAPER
                else -> TextureKind.ROYAL_WALL
            }
        } else {
            when {
                tx <= 6 && tz in 10..15 -> TextureKind.KITCHEN_WALL
                else -> TextureKind.ROYAL_WALL
            }
        }
        3 -> TextureKind.ROYAL_WALL
        4 -> TextureKind.YELLOW_MAZE_WALL
        ManorMap.FLOOR_SUB_BASEMENT -> TextureKind.CRYPT_STONE
        else -> TextureKind.DEAD_BARK
    }

    /**
     * GOLDEN RULE: Every wall face takes the texture of the EXACT room/space that face LOOKS INTO!
     * For example, the Horse Stable uses weathered GUESTHOUSE_WALL inside and STONE_WALL on its
     * exterior garden-facing facade; Bathrooms use PORCELAIN_TILE inside and hallway wallpaper outside.
     */
    private fun wallTextureForFace(floor: Int, adjTx: Int, adjTz: Int, fallbackTx: Int, fallbackTz: Int): TextureKind {
        if (adjTx !in 0 until ManorMap.MAP_WIDTH || adjTz !in 0 until ManorMap.MAP_HEIGHT) {
            return if (floor == 1) TextureKind.STONE_WALL else wallTextureFor(floor, fallbackTx, fallbackTz)
        }
        val adjCh = ManorMap.tileAt(floor, adjTx, adjTz)
        if (floor == 1 && (adjCh == 'g' || adjCh == 'G' || adjCh == 'F')) {
            return TextureKind.STONE_WALL
        }
        if (BETA_010_ACTIVE) {
            return when (floor) {
                1 -> when {
                    adjTx in 26..34 && adjTz in 4..14 -> TextureKind.GUESTHOUSE_WALL
                    adjTx in 1..3 && adjTz in 7..9 -> TextureKind.KITCHEN_WALL
                    adjTx in 5..6 && adjTz in 7..9 -> TextureKind.PORCELAIN_TILE
                    adjTx in 16..19 && adjTz in 3..5 -> TextureKind.PANEL_METAL
                    adjTx in 1..3 && adjTz in 3..5 -> TextureKind.ARCHIVE_WOOD
                    adjTx in 5..6 && adjTz in 3..5 -> TextureKind.ARCHIVE_WOOD
                    adjTx in 12..14 && adjTz in 3..5 -> TextureKind.ARCHIVE_WOOD
                    adjTx in 15..19 && adjTz in 7..9 -> TextureKind.PANEL_METAL
                    adjTx in 1..6 && adjTz in 11..13 -> TextureKind.LIBRARY_WALL
                    adjTx in 15..19 && adjTz in 11..13 -> TextureKind.ROYAL_WALL
                    else -> TextureKind.PALACE_WALLPAPER
                }
                2 -> when {
                    adjTx in 14..19 && adjTz in 3..5 -> TextureKind.ROYAL_WALL
                    adjTx in 14..19 && adjTz in 7..9 -> TextureKind.LIBRARY_WALL
                    adjTx in 1..4 && adjTz in 7..8 -> TextureKind.ARCHIVE_WOOD
                    adjTx in 1..4 && adjTz in 10..13 -> TextureKind.PORCELAIN_TILE
                    adjTx in 14..19 && adjTz in 11..13 -> TextureKind.ARCHIVE_WOOD
                    adjTx in 8..11 && adjTz in 11..13 -> TextureKind.PALACE_WALLPAPER
                    adjTx in 1..4 && adjTz in 3..5 -> TextureKind.PALACE_WALLPAPER
                    else -> TextureKind.ROYAL_WALL
                }
                else -> wallTextureFor(floor, fallbackTx, fallbackTz)
            }
        }
        return wallTextureFor(floor, adjTx, adjTz)
    }

    private fun emitPerFaceCulledBox(
        b: (TextureKind) -> MeshBuilder,
        floor: Int,
        tx: Int,
        tz: Int,
        cx: Float,
        cy: Float,
        cz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        posY: Boolean,
        negY: Boolean,
        negZ: Boolean,
        posZ: Boolean,
        posX: Boolean,
        negX: Boolean,
        uScale: Float = 1f,
        vScale: Float = 1f
    ) {
        if (negZ) {
            val t = wallTextureForFace(floor, tx, tz - 1, tx, tz)
            b(t).addCulledBox(cx, cy, cz, sx, sy, sz, uScale, vScale, posZ = false, negZ = true, negX = false, posX = false, posY = false, negY = false)
        }
        if (posZ) {
            val t = wallTextureForFace(floor, tx, tz + 1, tx, tz)
            b(t).addCulledBox(cx, cy, cz, sx, sy, sz, uScale, vScale, posZ = true, negZ = false, negX = false, posX = false, posY = false, negY = false)
        }
        if (posX) {
            val t = wallTextureForFace(floor, tx + 1, tz, tx, tz)
            b(t).addCulledBox(cx, cy, cz, sx, sy, sz, uScale, vScale, posZ = false, negZ = false, negX = false, posX = true, posY = false, negY = false)
        }
        if (negX) {
            val t = wallTextureForFace(floor, tx - 1, tz, tx, tz)
            b(t).addCulledBox(cx, cy, cz, sx, sy, sz, uScale, vScale, posZ = false, negZ = false, negX = true, posX = false, posY = false, negY = false)
        }
        if (posY || negY) {
            val capTex = if (floor == 1) TextureKind.STONE_WALL else wallTextureFor(floor, tx, tz)
            b(capTex).addCulledBox(cx, cy, cz, sx, sy, sz, uScale, vScale, posZ = false, negZ = false, negX = false, posX = false, posY = posY, negY = negY)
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
                // Open-sky tiles: Garden grass/fence tiles on Floor 1
                val isGardenTile = floor == 1 && (ch == 'g' || ch == 'G' || ch == 'F')
                val isGardenWallCap = floor == 1 && ch == '#'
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
                    if (ch == 'Y') {
                        b(TextureKind.YELLOW_MAZE_WALL).addCulledBox(
                            cx, baseY + wallH * 0.5f, cz, s, wallH, s,
                            posY = isGardenWallCap,
                            negY = false,
                            negZ = !nSolid,
                            posZ = !sSolid,
                            posX = !eSolid,
                            negX = !wSolid
                        )
                    } else {
                        emitPerFaceCulledBox(
                            ::b, floor, tx, tz,
                            cx, baseY + wallH * 0.5f, cz, s, wallH, s,
                            posY = isGardenWallCap,
                            negY = false,
                            negZ = !nSolid,
                            posZ = !sSolid,
                            posX = !eSolid,
                            negX = !wSolid
                        )
                    }
                } else if (ch == 'F' && isDarkForest) {
                    // Dark Forest outer perimeter: dense pine border trees instead of garden iron fence!
                    b(TextureKind.FOREST_GROUND).addFloorQuad(cx, baseY, cz, s, s)
                    b(TextureKind.DEAD_BARK).addCylinder(cx, baseY + 2.2f, cz, 0.34f, 0.20f, 4.4f, 7)
                    b(TextureKind.FOREST_GROUND).addCylinder(cx, baseY + 3.1f, cz, 1.35f, 0.22f, 2.2f, 7)
                    b(TextureKind.FOREST_GROUND).addCylinder(cx, baseY + 4.4f, cz, 1.05f, 0.14f, 1.8f, 7)
                } else if (ch == 'F') {
                    // Garden iron perimeter fence: seamless E-W, N-S, and 90-degree corner piers joining F, G, D (Electric Fence Gate!) & #
                    b(TextureKind.GARDEN_GRASS).addFloorQuad(cx, baseY, cz, s, s)
                    val fh = ManorMap.FENCE_HEIGHT
                    fun isFenceJoin(ntx: Int, ntz: Int): Boolean {
                        val nc = ManorMap.tileAt(floor, ntx, ntz)
                        return nc == 'F' || nc == 'G' || nc == 'D' || nc == '#'
                    }
                    fun isGateAdjacent(ntx: Int, ntz: Int): Boolean {
                        val nc = ManorMap.tileAt(floor, ntx, ntz)
                        return nc == 'G' || nc == 'D'
                    }
                    val connE = isFenceJoin(tx + 1, tz)
                    val connW = isFenceJoin(tx - 1, tz)
                    val connN = isFenceJoin(tx, tz - 1)
                    val connS = isFenceJoin(tx, tz + 1)
                    val hasEW = connE || connW
                    val hasNS = connN || connS
                    val railLen = s + 0.06f // Slight overlap seals tile-to-tile seams 100%

                    if (hasEW && !hasNS) {
                        // Straight East-West fence run — curb + bottom/mid/top rails + 7 tight bars (ZERO gaps!)
                        b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.24f, cz, railLen, 0.48f, 0.36f)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 0.56f, cz, railLen, 0.10f, 0.14f)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 1.36f, cz, railLen, 0.10f, 0.14f)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh - 0.08f, cz, railLen, 0.14f, 0.16f)
                        for (p in -3..3) {
                            val px = cx + p * 0.36f
                            b(TextureKind.RUSTED_IRON).addBox(px, baseY + fh * 0.5f, cz, 0.085f, fh, 0.085f)
                            b(TextureKind.RUSTED_IRON).addBox(px, baseY + fh + 0.09f, cz, 0.055f, 0.18f, 0.055f)
                        }
                        // Flush flanking stone gate piers next to Main Exit Gate ('G') OR Electric Fence Gate ('D')
                        if (isGateAdjacent(tx + 1, tz)) {
                            b(TextureKind.STONE_WALL).addBox(cx + s * 0.46f, baseY + fh * 0.52f, cz, 0.48f, fh + 0.20f, 0.48f)
                            b(TextureKind.STONE_WALL).addBox(cx + s * 0.46f, baseY + fh + 0.17f, cz, 0.58f, 0.13f, 0.58f)
                        }
                        if (isGateAdjacent(tx - 1, tz)) {
                            b(TextureKind.STONE_WALL).addBox(cx - s * 0.46f, baseY + fh * 0.52f, cz, 0.48f, fh + 0.20f, 0.48f)
                            b(TextureKind.STONE_WALL).addBox(cx - s * 0.46f, baseY + fh + 0.17f, cz, 0.58f, 0.13f, 0.58f)
                        }
                    } else if (hasNS && !hasEW) {
                        // Straight North-South fence run — rotated cleanly along Z with full-seam rails & 7 tight bars!
                        b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.24f, cz, 0.36f, 0.48f, railLen)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 0.56f, cz, 0.14f, 0.10f, railLen)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 1.36f, cz, 0.14f, 0.10f, railLen)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh - 0.08f, cz, 0.16f, 0.14f, railLen)
                        for (p in -3..3) {
                            val pz = cz + p * 0.36f
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh * 0.5f, pz, 0.085f, fh, 0.085f)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh + 0.09f, pz, 0.055f, 0.18f, 0.055f)
                        }
                    } else {
                        // Solid 90-degree stone corner/junction pier with flush overlapping half-runs to every connected side
                        b(TextureKind.STONE_WALL).addBox(cx, baseY + fh * 0.52f, cz, 0.56f, fh + 0.20f, 0.56f)
                        b(TextureKind.STONE_WALL).addBox(cx, baseY + fh + 0.17f, cz, 0.66f, 0.13f, 0.66f)
                        val halfLen = s * 0.5f + 0.05f
                        if (connE) {
                            b(TextureKind.STONE_WALL).addBox(cx + halfLen * 0.5f, baseY + 0.24f, cz, halfLen, 0.48f, 0.36f)
                            b(TextureKind.RUSTED_IRON).addBox(cx + halfLen * 0.5f, baseY + 0.56f, cz, halfLen, 0.10f, 0.14f)
                            b(TextureKind.RUSTED_IRON).addBox(cx + halfLen * 0.5f, baseY + 1.36f, cz, halfLen, 0.10f, 0.14f)
                            b(TextureKind.RUSTED_IRON).addBox(cx + halfLen * 0.5f, baseY + fh - 0.08f, cz, halfLen, 0.14f, 0.16f)
                            for (p in 1..3) {
                                b(TextureKind.RUSTED_IRON).addBox(cx + p * 0.36f, baseY + fh * 0.5f, cz, 0.085f, fh, 0.085f)
                            }
                        }
                        if (connW) {
                            b(TextureKind.STONE_WALL).addBox(cx - halfLen * 0.5f, baseY + 0.24f, cz, halfLen, 0.48f, 0.36f)
                            b(TextureKind.RUSTED_IRON).addBox(cx - halfLen * 0.5f, baseY + 0.56f, cz, halfLen, 0.10f, 0.14f)
                            b(TextureKind.RUSTED_IRON).addBox(cx - halfLen * 0.5f, baseY + 1.36f, cz, halfLen, 0.10f, 0.14f)
                            b(TextureKind.RUSTED_IRON).addBox(cx - halfLen * 0.5f, baseY + fh - 0.08f, cz, halfLen, 0.14f, 0.16f)
                            for (p in 1..3) {
                                b(TextureKind.RUSTED_IRON).addBox(cx - p * 0.36f, baseY + fh * 0.5f, cz, 0.085f, fh, 0.085f)
                            }
                        }
                        if (connS) {
                            b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.24f, cz + halfLen * 0.5f, 0.36f, 0.48f, halfLen)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 0.56f, cz + halfLen * 0.5f, 0.14f, 0.10f, halfLen)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 1.36f, cz + halfLen * 0.5f, 0.14f, 0.10f, halfLen)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh - 0.08f, cz + halfLen * 0.5f, 0.16f, 0.14f, halfLen)
                            for (p in 1..3) {
                                b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh * 0.5f, cz + p * 0.36f, 0.085f, fh, 0.085f)
                            }
                        }
                        if (connN) {
                            b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.24f, cz - halfLen * 0.5f, 0.36f, 0.48f, halfLen)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 0.56f, cz - halfLen * 0.5f, 0.14f, 0.10f, halfLen)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + 1.36f, cz - halfLen * 0.5f, 0.14f, 0.10f, halfLen)
                            b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh - 0.08f, cz - halfLen * 0.5f, 0.16f, 0.14f, halfLen)
                            for (p in 1..3) {
                                b(TextureKind.RUSTED_IRON).addBox(cx, baseY + fh * 0.5f, cz - p * 0.36f, 0.085f, fh, 0.085f)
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
                    // Walkable floor surface (skip flat floor on 'V' down-stair cutout, and SEAL the 0.66m inter-floor slab skirt!)
                    if (ch != 'V') {
                        val floorTex = when {
                            ch == 'y' || isYellowMaze -> TextureKind.YELLOW_MAZE_FLOOR
                            ch == 'f' || isDarkForest -> TextureKind.FOREST_GROUND
                            (ch == 'g' || ch == 'G') && ManorMap.isGardenStonePath(floor, tx, tz) -> TextureKind.BASEMENT_FLOOR
                            ch == 'g' || ch == 'G' -> TextureKind.GARDEN_GRASS
                            isMine -> TextureKind.MINE_ROCK
                            isLab -> TextureKind.LAB_TILE
                            BETA_010_ACTIVE && floor == 1 && tx in 1..3 && tz in 7..9 -> TextureKind.KITCHEN_TILE
                            BETA_010_ACTIVE && floor == 1 && tx in 5..6 && tz in 7..9 -> TextureKind.PORCELAIN_TILE
                            BETA_010_ACTIVE && floor == 1 && tx in 26..34 && tz in 4..14 -> TextureKind.BARREL_WOOD
                            BETA_010_ACTIVE && floor == 2 && tx in 1..4 && tz in 10..13 -> TextureKind.PORCELAIN_TILE
                            BETA_010_ACTIVE && floor == 2 && tx in 14..19 && tz in 3..5 -> TextureKind.CARPET_CRIMSON
                            !BETA_010_ACTIVE && floor == 1 && tx in 32..35 && tz in 23..25 -> TextureKind.PORCELAIN_TILE
                            floor == ManorMap.FLOOR_SUB_BASEMENT -> TextureKind.CRYPT_STONE
                            ch == 'k' -> TextureKind.KITCHEN_TILE
                            ch == ',' -> if (floor == 2 && tx in 8..11 && tz in 7..8) TextureKind.CARPET_CRIMSON else TextureKind.WOOD_FLOOR
                            else -> TextureKind.BASEMENT_FLOOR
                        }
                        b(floorTex).addFloorQuad(cx, baseY, cz, s, s)
                    } else if (floor != ManorMap.FLOOR_SUB_BASEMENT) {
                        // Airtight inter-floor stairwell masonry fascia walls around 'V' cutout matching interior hall wallpaper
                        val slabH = ManorMap.FLOOR_HEIGHT - ManorMap.WALL_HEIGHT + 0.16f
                        val slabY = baseY - slabH * 0.5f + 0.04f
                        val fasciaThick = 0.16f
                        val fasciaTex = if (BETA_010_ACTIVE && floor == 2) TextureKind.PALACE_WALLPAPER else TextureKind.STONE_WALL
                        if (ManorMap.tileAt(floor, tx - 1, tz) != 'V') {
                            b(fasciaTex).addBox(cx - s * 0.5f - fasciaThick * 0.45f, slabY, cz, fasciaThick, slabH, s + 0.08f)
                        }
                        if (ManorMap.tileAt(floor, tx + 1, tz) != 'V') {
                            b(fasciaTex).addBox(cx + s * 0.5f + fasciaThick * 0.45f, slabY, cz, fasciaThick, slabH, s + 0.08f)
                        }
                        if (ManorMap.tileAt(floor, tx, tz - 1) != 'V') {
                            b(fasciaTex).addBox(cx, slabY, cz - s * 0.5f - fasciaThick * 0.45f, s + 0.08f, slabH, fasciaThick)
                        }
                        if (ManorMap.tileAt(floor, tx, tz + 1) != 'V') {
                            b(fasciaTex).addBox(cx, slabY, cz + s * 0.5f + fasciaThick * 0.45f, s + 0.08f, slabH, fasciaThick)
                        }
                    }

                    // Secret Crouch-Only Wall Crawlhole ('c'): orientation-aware 1.24m tunnel opening with solid masonry above & timber lintel!
                    if (ch == 'c') {
                        val crawlH = 1.24f
                        val topH = wallH - crawlH
                        val isHorizontalWall =
                            ManorMap.tileAt(floor, tx - 1, tz) == '#' || ManorMap.tileAt(floor, tx + 1, tz) == '#'
                        if (isHorizontalWall) {
                            emitPerFaceCulledBox(::b, floor, tx, tz, cx, baseY + crawlH + topH * 0.5f, cz, s - 0.01f, topH, s - 0.01f, posY = false, negY = true, negZ = true, posZ = true, posX = false, negX = false, uScale = 1f, vScale = 0.65f)
                            emitPerFaceCulledBox(::b, floor, tx, tz, cx - s * 0.40f, baseY + crawlH * 0.5f, cz, s * 0.20f, crawlH, s - 0.01f, posY = false, negY = false, negZ = true, posZ = true, posX = true, negX = false, uScale = 0.25f, vScale = 0.45f)
                            emitPerFaceCulledBox(::b, floor, tx, tz, cx + s * 0.40f, baseY + crawlH * 0.5f, cz, s * 0.20f, crawlH, s - 0.01f, posY = false, negY = false, negZ = true, posZ = true, posX = false, negX = true, uScale = 0.25f, vScale = 0.45f)
                            b(TextureKind.DARK_WOOD).addBox(cx, baseY + crawlH + 0.04f, cz, s * 0.64f, 0.10f, s + 0.04f)
                        } else {
                            emitPerFaceCulledBox(::b, floor, tx, tz, cx, baseY + crawlH + topH * 0.5f, cz, s - 0.01f, topH, s - 0.01f, posY = false, negY = true, negZ = false, posZ = false, posX = true, negX = true, uScale = 1f, vScale = 0.65f)
                            emitPerFaceCulledBox(::b, floor, tx, tz, cx, baseY + crawlH * 0.5f, cz - s * 0.40f, s - 0.01f, crawlH, s * 0.20f, posY = false, negY = false, negZ = false, posZ = true, posX = true, negX = true, uScale = 0.25f, vScale = 0.45f)
                            emitPerFaceCulledBox(::b, floor, tx, tz, cx, baseY + crawlH * 0.5f, cz + s * 0.40f, s - 0.01f, crawlH, s * 0.20f, posY = false, negY = false, negZ = true, posZ = false, posX = true, negX = true, uScale = 0.25f, vScale = 0.45f)
                            b(TextureKind.DARK_WOOD).addBox(cx, baseY + crawlH + 0.04f, cz, s + 0.04f, 0.10f, s * 0.64f)
                        }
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
                        val isGrandDouble = doorInfo != null && isGrandDoubleDoor(doorInfo)
                        val isFenceGate = doorInfo?.isElectricFence == true
                        val openW = if (isGrandDouble) ManorMap.GRAND_DOUBLE_DOOR_WIDTH else doorW
                        val openH = if (isGrandDouble) ManorMap.GRAND_DOUBLE_DOOR_HEIGHT else doorH
                        val frameTex = if (doorInfo?.isIronBars == true || isFenceGate) TextureKind.RUSTED_IRON else TextureKind.DARK_WOOD
                        val sideW = (s - openW) * 0.5f
                        val wallThick = if (isFenceGate) 0.58f else s + 0.02f
                        val lintelH = wallH - openH

                        if (!isVertical) {
                            val leftX = cx - s * 0.5f + sideW * 0.5f
                            val rightX = cx + s * 0.5f - sideW * 0.5f
                            val pierW = sideW + 0.06f // Flush overlap into adjacent '#' / 'F' eliminates ALL daylight hairline seams!
                            if (isFenceGate) {
                                // Stone flanking gate piers flush with adjacent iron fence ('F') + overhead iron transom
                                b(TextureKind.STONE_WALL).addBox(leftX - 0.02f, baseY + wallH * 0.5f, cz, pierW, wallH, wallThick)
                                b(TextureKind.STONE_WALL).addBox(rightX + 0.02f, baseY + wallH * 0.5f, cz, pierW, wallH, wallThick)
                                b(TextureKind.STONE_WALL).addBox(leftX - 0.02f, baseY + wallH + 0.08f, cz, pierW + 0.12f, 0.16f, wallThick + 0.12f)
                                b(TextureKind.STONE_WALL).addBox(rightX + 0.02f, baseY + wallH + 0.08f, cz, pierW + 0.12f, 0.16f, wallThick + 0.12f)
                                b(TextureKind.RUSTED_IRON).addBox(cx, baseY + openH + 0.24f, cz, openW + 0.42f, 0.26f, 0.28f)
                                b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.012f, cz, openW + 0.16f, 0.024f, 0.42f)
                            } else {
                                emitPerFaceCulledBox(::b, floor, tx, tz, leftX, baseY + wallH * 0.5f, cz, pierW, wallH, wallThick, posY = false, negY = false, negZ = true, posZ = true, posX = true, negX = false, uScale = 0.25f)
                                emitPerFaceCulledBox(::b, floor, tx, tz, rightX, baseY + wallH * 0.5f, cz, pierW, wallH, wallThick, posY = false, negY = false, negZ = true, posZ = true, posX = false, negX = true, uScale = 0.25f)
                                if (lintelH > 0.05f) {
                                    emitPerFaceCulledBox(::b, floor, tx, tz, cx, baseY + openH + lintelH * 0.5f, cz, openW + 0.08f, lintelH, wallThick, posY = false, negY = true, negZ = true, posZ = true, posX = false, negX = false, uScale = 0.72f, vScale = 0.30f)
                                }
                                if (isGrandDouble) {
                                    // Grand carved palace portal: heavy stone/mahogany pilasters, stepped crown pediment, brass bosses & stone sill!
                                    val pDepth = wallThick + 0.24f
                                    b(TextureKind.STONE_WALL).addChamferedBox(cx - openW * 0.5f - 0.10f, baseY + openH * 0.5f, cz, 0.24f, openH + 0.08f, pDepth, bevel = 0.022f)
                                    b(TextureKind.STONE_WALL).addChamferedBox(cx + openW * 0.5f + 0.10f, baseY + openH * 0.5f, cz, 0.24f, openH + 0.08f, pDepth, bevel = 0.022f)
                                    b(TextureKind.DARK_WOOD).addChamferedBox(cx - openW * 0.5f - 0.02f, baseY + openH * 0.5f, cz, 0.12f, openH + 0.04f, wallThick + 0.08f, bevel = 0.014f)
                                    b(TextureKind.DARK_WOOD).addChamferedBox(cx + openW * 0.5f + 0.02f, baseY + openH * 0.5f, cz, 0.12f, openH + 0.04f, wallThick + 0.08f, bevel = 0.014f)
                                    // Stepped ornate entablature & triangular-feel palace crown lintel
                                    b(TextureKind.DARK_WOOD).addChamferedBox(cx, baseY + openH + 0.09f, cz, openW + 0.54f, 0.18f, pDepth + 0.06f, bevel = 0.018f)
                                    b(TextureKind.STONE_WALL).addChamferedBox(cx, baseY + openH + 0.27f, cz, openW + 0.68f, 0.20f, pDepth + 0.16f, bevel = 0.022f)
                                    b(TextureKind.STONE_WALL).addChamferedBox(cx, baseY + openH + 0.44f, cz, openW * 0.68f, 0.18f, pDepth + 0.08f, bevel = 0.020f)
                                    b(TextureKind.GOLD_BRASS).addSphere(cx, baseY + openH + 0.27f, cz + pDepth * 0.5f + 0.09f, 0.085f, 0.085f, 0.048f, 6, 10)
                                    b(TextureKind.GOLD_BRASS).addSphere(cx, baseY + openH + 0.27f, cz - pDepth * 0.5f - 0.09f, 0.085f, 0.085f, 0.048f, 6, 10)
                                    b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.016f, cz, openW + 0.36f, 0.032f, pDepth * 0.96f)
                                } else {
                                    val fDepth = wallThick * 0.36f
                                    b(frameTex).addChamferedBox(cx - openW * 0.5f - 0.045f, baseY + openH * 0.5f, cz, 0.13f, openH + 0.04f, fDepth, bevel = 0.014f)
                                    b(frameTex).addChamferedBox(cx + openW * 0.5f + 0.045f, baseY + openH * 0.5f, cz, 0.13f, openH + 0.04f, fDepth, bevel = 0.014f)
                                    b(frameTex).addChamferedBox(cx, baseY + openH + 0.055f, cz, openW + 0.26f, 0.14f, fDepth + 0.05f, bevel = 0.016f)
                                    b(frameTex).addBox(cx, baseY + 0.008f, cz, openW + 0.10f, 0.018f, fDepth * 0.94f)
                                }
                            }
                        } else {
                            val northZ = cz - s * 0.5f + sideW * 0.5f
                            val southZ = cz + s * 0.5f - sideW * 0.5f
                            val pierW = sideW + 0.06f
                            emitPerFaceCulledBox(::b, floor, tx, tz, cx, baseY + wallH * 0.5f, northZ, wallThick, wallH, pierW, posY = false, negY = false, negZ = false, posZ = true, posX = true, negX = true, uScale = 0.25f)
                            emitPerFaceCulledBox(::b, floor, tx, tz, cx, baseY + wallH * 0.5f, southZ, wallThick, wallH, pierW, posY = false, negY = false, negZ = true, posZ = false, posX = true, negX = true, uScale = 0.25f)
                            if (lintelH > 0.05f) {
                                emitPerFaceCulledBox(::b, floor, tx, tz, cx, baseY + openH + lintelH * 0.5f, cz, wallThick, lintelH, openW + 0.08f, posY = false, negY = true, negZ = false, posZ = false, posX = true, negX = true, uScale = 0.6f, vScale = 0.35f)
                            }
                            val fDepth = wallThick * 0.36f
                            b(frameTex).addChamferedBox(cx, baseY + openH * 0.5f, cz - openW * 0.5f - 0.045f, fDepth, openH + 0.04f, 0.13f, bevel = 0.014f)
                            b(frameTex).addChamferedBox(cx, baseY + openH * 0.5f, cz + openW * 0.5f + 0.045f, fDepth, openH + 0.04f, 0.13f, bevel = 0.014f)
                            b(frameTex).addChamferedBox(cx, baseY + openH + 0.055f, cz, fDepth + 0.05f, 0.14f, openW + 0.26f, bevel = 0.016f)
                            b(frameTex).addBox(cx, baseY + 0.008f, cz, fDepth * 0.94f, 0.018f, openW + 0.10f)
                        }
                    }

                    // --- MOUNTAIN EXIT GATE STONE PILLARS & IRON ARCH ('G') — ZERO GAPS! ---
                    if (ch == 'G') {
                        val sideW = (s - doorW) * 0.5f
                        val pillarH = ManorMap.FENCE_HEIGHT + 0.72f
                        val leftX = cx - s * 0.5f + sideW * 0.5f
                        val rightX = cx + s * 0.5f - sideW * 0.5f
                        b(TextureKind.STONE_WALL).addBox(leftX - 0.02f, baseY + pillarH * 0.5f, cz, sideW + 0.12f, pillarH, 0.68f)
                        b(TextureKind.STONE_WALL).addBox(rightX + 0.02f, baseY + pillarH * 0.5f, cz, sideW + 0.12f, pillarH, 0.68f)
                        b(TextureKind.STONE_WALL).addBox(leftX - 0.02f, baseY + pillarH + 0.09f, cz, sideW + 0.24f, 0.18f, 0.80f)
                        b(TextureKind.STONE_WALL).addBox(rightX + 0.02f, baseY + pillarH + 0.09f, cz, sideW + 0.24f, 0.18f, 0.80f)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + doorH + 0.26f, cz, doorW + 0.60f, 0.30f, 0.32f)
                        b(TextureKind.RUSTED_IRON).addBox(cx, baseY + doorH + 0.58f, cz, doorW * 0.84f, 0.18f, 0.24f)
                        b(TextureKind.STONE_WALL).addBox(cx, baseY + 0.016f, cz, doorW + 0.22f, 0.032f, 0.58f)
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

        // --- REAL 3D WALKABLE STAIRCASES ---
        if (!BETA_010_ACTIVE && floor == 0) {
            bakeStaircase(
                b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS),
                minX = 8f * s, maxX = 10f * s, startZ = 19f * s, endZ = 16f * s,
                startY = 0f, endY = ManorMap.FLOOR_HEIGHT, steps = 16
            )
        }
        if (floor == 1) {
            if (BETA_010_ACTIVE) {
                // Beta 0.10 Blueprint Staircase B (tx 8..9, tz 4..6 climbing South -> North to Floor 2!)
                bakeStaircase(
                    b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS),
                    minX = 8f * s, maxX = 10f * s, startZ = 7f * s, endZ = 4f * s,
                    startY = ManorMap.FLOOR_HEIGHT, endY = ManorMap.FLOOR_HEIGHT * 2f, steps = 16
                )
            } else {
                bakeStaircase(
                    b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS),
                    minX = 14f * s, maxX = 16f * s, startZ = 11f * s, endZ = 14f * s,
                    startY = ManorMap.FLOOR_HEIGHT, endY = ManorMap.FLOOR_HEIGHT * 2f, steps = 16
                )
            }
            bakeGardenTreesAndMountains(b(TextureKind.DEAD_BARK), b(TextureKind.GARDEN_GRASS), b(TextureKind.MOUNTAIN_ROCK), baseY)
            bakeExteriorManorUpperFacade(builders, baseY, s, wallH)
        }
        if (!BETA_010_ACTIVE && floor == 2) {
            bakeStaircase(
                b(TextureKind.DARK_WOOD), b(TextureKind.CARPET_CRIMSON), b(TextureKind.GOLD_BRASS),
                minX = 6f * s, maxX = 8f * s, startZ = 11f * s, endZ = 14f * s,
                startY = ManorMap.FLOOR_HEIGHT * 2f, endY = ManorMap.FLOOR_HEIGHT * 3f, steps = 16
            )
        }
        if (!BETA_010_ACTIVE && floor == ManorMap.FLOOR_SUB_BASEMENT) {
            bakeStaircase(
                b(TextureKind.CRYPT_STONE), b(TextureKind.CARPET_CRIMSON), b(TextureKind.RUSTED_IRON),
                minX = 12f * s, maxX = 14f * s, startZ = 24f * s, endZ = 21f * s,
                startY = -ManorMap.FLOOR_HEIGHT, endY = 0f, steps = 16
            )
        }
        if (BETA_010_ACTIVE && floor == ManorMap.FLOOR_KINGS) {
            // Matching solid Floor 2 stairwell landing guardrail along West & East edges of Staircase B (North exit stays wide open!)
            val railWood = b(TextureKind.DARK_WOOD)
            val railBrass = b(TextureKind.GOLD_BRASS)
            val minX = 8f * s + 0.09f
            val maxX = 10f * s - 0.09f
            val zStart = 4f * s
            val zEnd = 7f * s
            val zMid = (zStart + zEnd) * 0.5f
            val zLen = zEnd - zStart
            for (rx in listOf(minX, maxX)) {
                railWood.addBox(rx, baseY + 0.14f, zMid, 0.14f, 0.28f, zLen)
                railWood.addBox(rx, baseY + 0.58f, zMid, 0.08f, 0.08f, zLen)
                railWood.addBox(rx, baseY + 1.06f, zMid, 0.14f, 0.10f, zLen + 0.08f)
                val posts = 8
                for (i in 0..posts) {
                    val pz = zStart + (zLen * i / posts)
                    railBrass.addCylinder(rx, baseY + 0.58f, pz, 0.040f, 0.034f, 0.96f, 8)
                    if (i == 0 || i == posts || i == posts / 2) {
                        railWood.addBox(rx, baseY + 0.56f, pz, 0.18f, 1.12f, 0.18f)
                        railBrass.addSphere(rx, baseY + 1.18f, pz, 0.095f, 0.095f, 0.095f, 6, 8)
                    }
                }
            }
        }
        if ((BETA_010_ACTIVE && floor in 1..2) || (!BETA_010_ACTIVE && floor in 1..3)) {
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

        // --- FLOOR 1 & FLOOR 3: BOOKSHELF ROWS ---
        for (sh in ManorMap.BOOKSHELVES) {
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
            DecorKind.TOILET_PORCELAIN -> {
                lb(TextureKind.PORCELAIN_TILE).addCylinder(0f, 0.16f, 0.04f, 0.18f, 0.24f, 0.32f, 10)
                lb(TextureKind.PORCELAIN_TILE).addChamferedBox(0f, 0.36f, 0.06f, 0.44f, 0.10f, 0.50f, bevel = 0.016f)
                lb(TextureKind.PORCELAIN_TILE).addChamferedBox(0f, 0.62f, -0.18f, 0.44f, 0.44f, 0.20f, bevel = 0.016f)
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.42f, 0.08f, 0.40f, 0.036f, 0.44f, bevel = 0.008f)
                lb(TextureKind.GOLD_BRASS).addBox(-0.18f, 0.78f, -0.10f, 0.07f, 0.035f, 0.05f)
            }
            DecorKind.SINK_VANITY -> {
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.38f, 0f, 0.82f, 0.74f, 0.48f, bevel = 0.014f)
                lb(TextureKind.PORCELAIN_TILE).addChamferedBox(0f, 0.78f, 0f, 0.86f, 0.09f, 0.52f, bevel = 0.014f)
                lb(TextureKind.PORCELAIN_TILE).addCylinder(0f, 0.84f, 0.02f, 0.24f, 0.18f, 0.08f, 10)
                lb(TextureKind.GOLD_BRASS).addCylinder(0f, 0.94f, -0.16f, 0.028f, 0.026f, 0.18f, 8)
                lb(TextureKind.GOLD_BRASS).addBox(0f, 1.02f, -0.10f, 0.045f, 0.04f, 0.14f)
                // Oval brass-framed mirror above sink
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0f, 1.54f, -0.22f, 0.66f, 0.82f, 0.045f, bevel = 0.012f)
                lb(TextureKind.PORCELAIN_TILE).addBox(0f, 1.54f, -0.19f, 0.56f, 0.72f, 0.02f)
            }
            DecorKind.INTERROGATION_TABLE -> {
                for (lx in listOf(-0.66f, 0.66f)) {
                    for (lz in listOf(-0.34f, 0.34f)) {
                        lb(TextureKind.RUSTED_IRON).addBox(lx, 0.39f, lz, 0.08f, 0.78f, 0.08f)
                    }
                }
                lb(TextureKind.SAFE_METAL).addChamferedBox(0f, 0.80f, 0f, 1.52f, 0.08f, 0.86f, bevel = 0.014f)
                lb(TextureKind.FABRIC_LINEN).addBox(-0.22f, 0.855f, 0.05f, 0.36f, 0.025f, 0.26f)
                // Bolted desk lamp & steel handcuffs
                lb(TextureKind.GOLD_BRASS).addCylinder(0.46f, 0.86f, -0.18f, 0.11f, 0.09f, 0.05f, 10)
                lb(TextureKind.RUSTED_IRON).addCylinder(0.46f, 1.06f, -0.18f, 0.024f, 0.020f, 0.38f, 8)
                lb(TextureKind.ITEM_GOLD).addSphere(0.40f, 1.24f, -0.12f, 0.13f, 0.09f, 0.13f, 5, 8)
                lb(TextureKind.RUSTED_IRON).addCylinder(-0.56f, 0.855f, 0.22f, 0.07f, 0.07f, 0.025f, 10)
            }
            DecorKind.BUNK_BED -> {
                for (px in listOf(-0.42f, 0.42f)) {
                    for (pz in listOf(-0.82f, 0.82f)) {
                        lb(TextureKind.DARK_WOOD).addBox(px, 0.94f, pz, 0.085f, 1.88f, 0.085f)
                    }
                }
                // Lower bunk + upper bunk
                for (by in listOf(0.36f, 1.28f)) {
                    lb(TextureKind.DARK_WOOD).addChamferedBox(0f, by, 0f, 0.90f, 0.07f, 1.72f, bevel = 0.010f)
                    lb(TextureKind.FABRIC_LINEN).addTuftedCushion(0f, by + 0.09f, 0f, 0.82f, 0.12f, 1.60f)
                    lb(TextureKind.SERVANT_GARB).addChamferedBox(0f, by + 0.16f, 0.22f, 0.84f, 0.05f, 0.92f, bevel = 0.012f)
                    lb(TextureKind.FABRIC_LINEN).addSphere(0f, by + 0.19f, -0.58f, 0.28f, 0.07f, 0.16f, 5, 10)
                }
                // Side climbing ladder
                lb(TextureKind.RUSTED_IRON).addBox(0.46f, 0.90f, 0.42f, 0.04f, 1.38f, 0.04f)
                lb(TextureKind.RUSTED_IRON).addBox(0.46f, 0.90f, 0.72f, 0.04f, 1.38f, 0.04f)
                for (ry in listOf(0.46f, 0.82f, 1.18f)) {
                    lb(TextureKind.RUSTED_IRON).addBox(0.46f, ry, 0.57f, 0.04f, 0.04f, 0.34f)
                }
            }
            DecorKind.STONE_FOUNTAIN -> {
                val st = lb(TextureKind.STATUE_STONE)
                st.addCylinder(0f, 0.24f, 0f, 1.18f, 1.14f, 0.48f, 12)
                st.addCylinder(0f, 0.86f, 0f, 0.28f, 0.22f, 1.15f, 10)
                st.addCylinder(0f, 1.34f, 0f, 0.42f, 0.72f, 0.22f, 12)
                st.addCylinder(0f, 1.68f, 0f, 0.16f, 0.10f, 0.52f, 10)
                st.addSphere(0f, 1.98f, 0f, 0.16f, 0.18f, 0.16f, 5, 8)
                lb(TextureKind.GENIE_AURA).addCylinder(0f, 0.42f, 0f, 0.98f, 0.98f, 0.06f, 12)
                lb(TextureKind.GENIE_AURA).addCylinder(0f, 1.44f, 0f, 0.58f, 0.58f, 0.04f, 12)
            }
            DecorKind.PARK_BENCH -> {
                for (lx in listOf(-0.64f, 0.64f)) {
                    lb(TextureKind.RUSTED_IRON).addBox(lx, 0.24f, 0f, 0.07f, 0.48f, 0.54f)
                    lb(TextureKind.RUSTED_IRON).addBox(lx, 0.68f, -0.22f, 0.06f, 0.48f, 0.06f)
                }
                lb(TextureKind.BARREL_WOOD).addChamferedBox(0f, 0.48f, 0.02f, 1.46f, 0.065f, 0.52f, bevel = 0.010f)
                lb(TextureKind.BARREL_WOOD).addChamferedBox(0f, 0.80f, -0.22f, 1.46f, 0.34f, 0.06f, bevel = 0.010f)
            }
            DecorKind.GARGOYLE_STATUE -> {
                val st = lb(TextureKind.STATUE_STONE)
                st.addChamferedBox(0f, 0.48f, 0f, 0.84f, 0.96f, 0.84f, bevel = 0.022f)
                st.addChamferedBox(0f, 1.00f, 0f, 0.92f, 0.09f, 0.92f, bevel = 0.016f)
                st.addSphere(0f, 1.32f, 0.04f, 0.28f, 0.34f, 0.30f, 6, 10)
                st.addSphere(0f, 1.66f, 0.14f, 0.19f, 0.22f, 0.22f, 6, 10)
                // Folded jagged gargoyle wings & horns
                st.addFrustumBox(-0.34f, 1.54f, -0.14f, 0.10f, 0.24f, 0.08f, 0.42f, 0.62f)
                st.addFrustumBox(0.34f, 1.54f, -0.14f, 0.10f, 0.24f, 0.08f, 0.42f, 0.62f)
                st.addCylinder(-0.10f, 1.84f, 0.12f, 0.036f, 0.010f, 0.22f, 6)
                st.addCylinder(0.10f, 1.84f, 0.12f, 0.036f, 0.010f, 0.22f, 6)
            }
            DecorKind.WEEPING_TREE -> {
                lb(TextureKind.DEAD_BARK).addCylinder(0f, 1.65f, 0f, 0.30f, 0.18f, 3.3f, 8)
                lb(TextureKind.DEAD_BARK).addBox(0.50f, 2.75f, 0.12f, 1.10f, 0.18f, 0.18f)
                lb(TextureKind.DEAD_BARK).addBox(-0.48f, 2.60f, -0.14f, 1.02f, 0.18f, 0.18f)
                lb(TextureKind.FOREST_GROUND).addSphere(0f, 3.35f, 0f, 1.55f, 0.96f, 1.55f, 5, 8)
                // Hanging willow moss tendrils
                for (k in 0 until 6) {
                    val ang = k * (2f * PI.toFloat() / 6f)
                    val vx = cos(ang) * 0.95f
                    val vz = sin(ang) * 0.95f
                    lb(TextureKind.GARDEN_GRASS).addCylinder(vx, 2.35f, vz, 0.11f, 0.16f, 1.55f, 6)
                }
            }
            DecorKind.CONTROL_MONITOR_WALL -> {
                lb(TextureKind.PANEL_METAL).addChamferedBox(0f, 0.44f, 0f, 2.10f, 0.88f, 0.64f, bevel = 0.016f)
                lb(TextureKind.GENERATOR_STEEL).addChamferedBox(0f, 1.48f, -0.14f, 2.02f, 1.24f, 0.34f, bevel = 0.016f)
                // 3 recessed glowing green phosphor CCTV screens across upper monitor bank with clean bezel clearance
                for (mx in listOf(-0.64f, 0f, 0.64f)) {
                    lb(TextureKind.DARK_WOOD).addBox(mx, 1.56f, 0.055f, 0.58f, 0.48f, 0.05f)
                    lb(TextureKind.CRT_MONITOR_SCREEN).addBox(mx, 1.56f, 0.095f, 0.50f, 0.40f, 0.04f)
                    lb(TextureKind.DARK_WOOD).addBox(mx, 1.08f, 0.055f, 0.58f, 0.38f, 0.05f)
                    lb(TextureKind.CRT_MONITOR_SCREEN).addBox(mx, 1.08f, 0.095f, 0.50f, 0.30f, 0.04f)
                }
            }
            DecorKind.ARCHIVE_RACK -> {
                // Open-front bookcase frame so zero faces are coplanar with shelves or folders
                val wood = lb(TextureKind.ARCHIVE_WOOD)
                val shelfWood = lb(TextureKind.DARK_WOOD)
                wood.addBox(0f, 1.22f, -0.25f, 1.42f, 2.44f, 0.06f)        // Back panel (front at -0.22)
                wood.addBox(-0.68f, 1.22f, 0f, 0.06f, 2.44f, 0.56f)        // Left upright
                wood.addBox(0.68f, 1.22f, 0f, 0.06f, 2.44f, 0.56f)         // Right upright
                wood.addBox(0f, 2.41f, 0f, 1.42f, 0.06f, 0.56f)            // Top cap
                wood.addBox(0f, 0.04f, 0f, 1.42f, 0.08f, 0.56f)            // Bottom plinth
                for (sy in listOf(0.48f, 0.98f, 1.48f, 1.98f)) {
                    shelfWood.addBox(0f, sy, 0.01f, 1.30f, 0.05f, 0.44f)   // Recessed shelf (front at +0.23, back at -0.21)
                    lb(TextureKind.FABRIC_LINEN).addBox(-0.32f, sy + 0.165f, -0.02f, 0.44f, 0.28f, 0.30f)
                    lb(TextureKind.CARPET_CRIMSON).addBox(0.28f, sy + 0.165f, -0.02f, 0.40f, 0.28f, 0.30f)
                }
            }
            DecorKind.RECEPTION_COUNTER -> {
                lb(TextureKind.DARK_WOOD).addChamferedBox(0f, 0.50f, 0f, 1.76f, 1.00f, 0.68f, bevel = 0.018f)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0f, 1.03f, 0f, 1.84f, 0.07f, 0.76f, bevel = 0.014f)
                lb(TextureKind.FABRIC_LINEN).addBox(-0.28f, 1.08f, 0f, 0.44f, 0.03f, 0.32f)
                lb(TextureKind.GOLD_BRASS).addSphere(0.45f, 1.11f, 0.14f, 0.09f, 0.06f, 0.09f, 4, 8)
            }
            DecorKind.CRYPT_SARCOPHAGUS -> {
                val st = lb(TextureKind.CRYPT_STONE)
                st.addChamferedBox(0f, 0.12f, 0f, 1.02f, 0.24f, 1.92f, bevel = 0.022f)
                st.addFrustumBox(0f, 0.46f, 0f, 0.88f, 1.76f, 0.80f, 1.66f, 0.46f)
                st.addChamferedBox(0f, 0.76f, 0f, 0.86f, 0.14f, 1.72f, bevel = 0.024f)
                lb(TextureKind.GOLD_BRASS).addChamferedBox(0f, 0.84f, -0.32f, 0.44f, 0.04f, 0.56f, bevel = 0.010f)
            }
            DecorKind.NOSFERATU_COFFIN -> {
                // Sculpted Gothic Dark-Wood Vampire Coffin (hexagonal silhouette, brass handles & velvet interior — ZERO crosses!)
                val wood = lb(TextureKind.DARK_WOOD)
                val brass = lb(TextureKind.GOLD_BRASS)
                val velvet = lb(TextureKind.CARPET_CRIMSON)
                // Stepped obsidian/wood bier plinth
                wood.addChamferedBox(0f, 0.09f, 0f, 1.18f, 0.18f, 2.18f, bevel = 0.020f)
                brass.addChamferedBox(0f, 0.18f, 0f, 1.14f, 0.03f, 2.12f, bevel = 0.008f)
                // Tapered coffin body (wider at shoulders z = -0.35, tapering cleanly toward head & foot)
                wood.addFrustumBox(0f, 0.44f, 0.0f, 0.96f, 1.96f, 1.02f, 2.02f, 0.50f)
                wood.addChamferedBox(0f, 0.44f, -0.36f, 1.08f, 0.48f, 0.72f, bevel = 0.022f)
                // Plush crimson velvet lining peeking inside
                velvet.addChamferedBox(0f, 0.67f, 0f, 0.84f, 0.06f, 1.82f, bevel = 0.012f)
                // Slightly shifted beveled wooden lid (ajar edge, ornamental brass rim & ZERO cross bars)
                wood.addChamferedBox(0.06f, 0.75f, 0f, 0.96f, 0.11f, 1.96f, bevel = 0.024f)
                wood.addFrustumBox(0.06f, 0.83f, 0f, 0.82f, 1.72f, 0.66f, 1.44f, 0.08f)
                // Ornate brass corner clasps & side carry handles
                for (hx in listOf(-0.54f, 0.54f)) {
                    for (hz in listOf(-0.55f, 0.05f, 0.62f)) {
                        brass.addChamferedBox(hx, 0.48f, hz, 0.06f, 0.06f, 0.18f, bevel = 0.010f)
                    }
                }
                brass.addChamferedBox(0.06f, 0.875f, -0.32f, 0.34f, 0.024f, 0.34f, bevel = 0.008f)
                brass.addChamferedBox(0.06f, 0.875f, 0.36f, 0.24f, 0.024f, 0.24f, bevel = 0.008f)
            }
            DecorKind.GRAND_PIANO -> {
                // Detailed Gothic Grand Piano with curved case, ivory/ebony keys, open propped lid, 3 turned legs & bench!
                val ebony = lb(TextureKind.DARK_WOOD)
                val brass = lb(TextureKind.GOLD_BRASS)
                val ivory = lb(TextureKind.FABRIC_LINEN)
                val velvet = lb(TextureKind.CARPET_CRIMSON)
                // 3 turned legs + brass casters
                for ((lx, lz) in listOf(-0.62f to 0.36f, 0.62f to 0.36f, 0.0f to -0.82f)) {
                    ebony.addTurnedSpindle(lx, 0f, lz, 0.72f, turnedTableLegProfile, sides = 10)
                    brass.addCylinder(lx, 0.04f, lz, 0.062f, 0.062f, 0.08f, 10)
                }
                // Main body case & tapered rear harp wing
                ebony.addChamferedBox(0f, 0.86f, 0.08f, 1.48f, 0.30f, 0.92f, bevel = 0.022f)
                ebony.addFrustumBox(-0.18f, 0.86f, -0.58f, 1.06f, 0.84f, 0.86f, 0.74f, 0.30f)
                // Brass harp interior frame visible under open lid
                brass.addChamferedBox(-0.08f, 0.99f, -0.14f, 1.16f, 0.04f, 1.24f, bevel = 0.010f)
                // Propped open lid (angled upward at ~30 deg using transformed mesh) + brass prop stick
                val lidMesh = MeshBuilder().apply {
                    addChamferedBox(0.68f, 0f, -0.14f, 1.42f, 0.05f, 1.66f, bevel = 0.014f)
                }.build()
                ebony.addTransformedMesh(lidMesh, -0.70f, 1.02f, 0f, rotZDeg = 28f)
                brass.addCylinder(0.46f, 1.32f, 0.24f, 0.022f, 0.018f, 0.68f, 8)
                // Keyboard bed, ivory naturals & ebony sharps
                ebony.addChamferedBox(0f, 0.76f, 0.60f, 1.44f, 0.12f, 0.30f, bevel = 0.014f)
                ivory.addBox(0f, 0.835f, 0.63f, 1.28f, 0.032f, 0.18f)
                for (k in -5..5) {
                    if (k != -2 && k != 2 && k != 5) {
                        ebony.addBox(k * 0.10f, 0.858f, 0.58f, 0.046f, 0.032f, 0.10f)
                    }
                }
                // Music rack + sheet page
                ebony.addBox(0f, 1.06f, 0.44f, 0.76f, 0.24f, 0.03f)
                ivory.addBox(0f, 1.08f, 0.465f, 0.44f, 0.19f, 0.015f)
                // Pedal lyre & 3 brass pedals
                ebony.addBox(-0.18f, 0.36f, 0.34f, 0.06f, 0.70f, 0.06f)
                ebony.addBox(0.18f, 0.36f, 0.34f, 0.06f, 0.70f, 0.06f)
                ebony.addBox(0f, 0.10f, 0.34f, 0.44f, 0.08f, 0.14f)
                for (px in listOf(-0.11f, 0f, 0.11f)) {
                    brass.addBox(px, 0.12f, 0.43f, 0.04f, 0.025f, 0.14f)
                }
                // Matching crimson velvet piano bench in front of keys
                ebony.addChamferedBox(0f, 0.48f, 1.08f, 0.78f, 0.09f, 0.38f, bevel = 0.014f)
                velvet.addChamferedBox(0f, 0.54f, 1.08f, 0.72f, 0.06f, 0.32f, bevel = 0.012f)
                for ((bx, bz) in listOf(-0.32f to 0.94f, 0.32f to 0.94f, -0.32f to 1.22f, 0.32f to 1.22f)) {
                    ebony.addBox(bx, 0.22f, bz, 0.06f, 0.44f, 0.06f)
                }
            }
            DecorKind.GOTHIC_FIREPLACE -> {
                // Carved stone hearth, arched firebox recess, mantel shelf, candlesticks, logs & glowing embers!
                val stone = lb(TextureKind.CRYPT_STONE)
                val iron = lb(TextureKind.RUSTED_IRON)
                val wood = lb(TextureKind.DEAD_BARK)
                val brass = lb(TextureKind.GOLD_BRASS)
                val ember = lb(TextureKind.EYE_AMBER)
                val wax = lb(TextureKind.FABRIC_LINEN)
                // Raised hearth slab
                stone.addChamferedBox(0f, 0.08f, 0.16f, 2.04f, 0.16f, 1.06f, bevel = 0.020f)
                // Side piers + lintel + chimney breast
                stone.addChamferedBox(-0.78f, 0.88f, -0.02f, 0.46f, 1.48f, 0.68f, bevel = 0.020f)
                stone.addChamferedBox(0.78f, 0.88f, -0.02f, 0.46f, 1.48f, 0.68f, bevel = 0.020f)
                stone.addChamferedBox(0f, 1.42f, -0.02f, 1.98f, 0.38f, 0.72f, bevel = 0.022f)
                stone.addChamferedBox(0f, 2.52f, -0.10f, 1.56f, 1.84f, 0.56f, bevel = 0.024f)
                // Deep firebox back & iron grate
                iron.addBox(0f, 0.72f, -0.24f, 1.12f, 1.12f, 0.12f)
                for (gx in listOf(-0.34f, -0.12f, 0.12f, 0.34f)) {
                    iron.addCylinder(gx, 0.30f, 0.04f, 0.022f, 0.022f, 0.28f, 8)
                }
                // Mantel shelf + pair of brass candlesticks
                stone.addChamferedBox(0f, 1.65f, 0.06f, 2.18f, 0.12f, 0.84f, bevel = 0.018f)
                for (cx in listOf(-0.76f, 0.76f)) {
                    brass.addCylinder(cx, 1.78f, 0.16f, 0.075f, 0.045f, 0.14f, 8)
                    wax.addCylinder(cx, 1.94f, 0.16f, 0.028f, 0.024f, 0.20f, 8)
                }
                // Charred firewood logs & warm glowing ember bed
                val log1 = MeshBuilder().apply { addCylinder(0f, 0f, 0f, 0.085f, 0.075f, 0.74f, 8) }.build()
                wood.addTransformedMesh(log1, -0.06f, 0.24f, -0.02f, rotZDeg = 82f, rotYDeg = 14f)
                wood.addTransformedMesh(log1, 0.08f, 0.29f, 0.02f, rotZDeg = -74f, rotYDeg = -18f)
                ember.addSphere(0f, 0.28f, 0f, 0.30f, 0.16f, 0.18f, 5, 8)
                lb(TextureKind.EYE_CRIMSON).addSphere(0f, 0.24f, 0.02f, 0.22f, 0.12f, 0.14f, 4, 8)
            }
            DecorKind.ELECTRIC_FENCE_CONDUIT -> {
                // Grounded high-voltage power conduit linking Outdoor Generator (23,8) to Front Garden Electric Fence (10,23)
                lb(TextureKind.RUSTED_IRON).addCylinder(0f, 0.07f, 0f, 0.065f, 0.065f, 3.6f, 8)
                lb(TextureKind.HAZARD_WIRE).addChamferedBox(0f, 0.08f, -1.2f, 0.16f, 0.14f, 0.18f, bevel = 0.012f)
                lb(TextureKind.HAZARD_WIRE).addChamferedBox(0f, 0.08f, 0.0f, 0.16f, 0.14f, 0.18f, bevel = 0.012f)
                lb(TextureKind.HAZARD_WIRE).addChamferedBox(0f, 0.08f, 1.2f, 0.16f, 0.14f, 0.18f, bevel = 0.012f)
            }
            DecorKind.STONE_WELL -> {
                // Old PS1 gothic stone wishing well with circular curb, timber canopy posts, crossbar & pitched roof
                val st = lb(TextureKind.STONE_WALL)
                val wd = lb(TextureKind.DARK_WOOD)
                val rf = lb(TextureKind.CEILING_STONE)
                val ir = lb(TextureKind.RUSTED_IRON)
                st.addCylinder(0f, 0.42f, 0f, 0.72f, 0.70f, 0.84f, 12)
                st.addCylinder(0f, 0.88f, 0f, 0.78f, 0.78f, 0.10f, 12)
                lb(TextureKind.CRYPT_STONE).addCylinder(0f, 0.46f, 0f, 0.50f, 0.50f, 0.80f, 10)
                wd.addBox(-0.62f, 1.56f, 0f, 0.12f, 1.48f, 0.12f)
                wd.addBox(0.62f, 1.56f, 0f, 0.12f, 1.48f, 0.12f)
                ir.addCylinder(0f, 1.66f, 0f, 0.04f, 0.04f, 1.32f, 8)
                wd.addBox(0.18f, 1.32f, 0f, 0.06f, 0.72f, 0.06f) // Rope down into well
                rf.addFrustumBox(0f, 2.52f, 0f, 1.68f, 1.24f, 0.18f, 1.24f, 0.56f)
            }
            DecorKind.GARDEN_GAZEBO -> {
                // Hexagonal moonlit Victorian garden gazebo with stone base, 6 columns, railing & domed slate roof
                val st = lb(TextureKind.STATUE_STONE)
                val wd = lb(TextureKind.DARK_WOOD)
                val br = lb(TextureKind.GOLD_BRASS)
                val rf = lb(TextureKind.CEILING_STONE)
                st.addCylinder(0f, 0.16f, 0f, 1.36f, 1.32f, 0.32f, 6)
                for (k in 0 until 6) {
                    val ang = k * (PI.toFloat() / 3f)
                    val px = cos(ang) * 1.12f
                    val pz = sin(ang) * 1.12f
                    st.addCylinder(px, 1.42f, pz, 0.10f, 0.09f, 2.24f, 8)
                    br.addSphere(px, 2.56f, pz, 0.11f, 0.10f, 0.11f, 4, 6)
                }
                // Low perimeter balustrade rail (leaving South & East openings clear)
                wd.addBox(0f, 0.68f, -0.98f, 1.18f, 0.08f, 0.08f)
                wd.addBox(-0.88f, 0.68f, -0.48f, 0.08f, 0.08f, 1.05f)
                rf.addCylinder(0f, 3.05f, 0f, 1.62f, 0.16f, 1.12f, 6)
                br.addSphere(0f, 3.68f, 0f, 0.14f, 0.18f, 0.14f, 5, 8)
            }
            DecorKind.STABLE_RAIL_DIVIDER -> {
                // Wall-to-wall seamless timber & iron stall fence (ZERO gaps on the Skeletal Horse stall #5 and empty stalls!)
                val wd = lb(TextureKind.BARREL_WOOD)
                val ir = lb(TextureKind.RUSTED_IRON)
                val isSealedHorseStall = dp.id == "st_rail_e2" || dp.id == "st_rail_w2"
                val isLongSouthSealed = dp.id == "st_rail_e3"
                val isLongSouthGated = dp.id == "st_rail_w3"
                val span = if (isLongSouthSealed || isLongSouthGated) 7.26f else 4.86f
                val half = span * 0.5f

                // Heavy end posts embedded flush into the North & South stone stall walls
                wd.addBox(0f, 0.80f, -half + 0.07f, 0.18f, 1.60f, 0.18f)
                wd.addBox(0f, 0.80f, half - 0.07f, 0.18f, 1.60f, 0.18f)
                if (isSealedHorseStall || isLongSouthSealed) {
                    // 100% SEALED continuous enclosure: bottom kickboard + 4 horizontal rails + tight iron bars (clear sightline to Skeletal Horse!)
                    wd.addBox(0f, 0.14f, 0f, 0.14f, 0.28f, span)
                    wd.addBox(0f, 0.56f, 0f, 0.10f, 0.12f, span)
                    wd.addBox(0f, 0.94f, 0f, 0.10f, 0.12f, span)
                    wd.addBox(0f, 1.38f, 0f, 0.12f, 0.14f, span)
                    val step = 0.42f
                    var z = -half + step
                    while (z < half - 0.18f) {
                        ir.addBox(0f, 0.82f, z, 0.055f, 1.44f, 0.055f)
                        z += step
                    }
                    // Extra mid timber brace post(s)
                    wd.addBox(0f, 0.80f, 0f, 0.16f, 1.60f, 0.16f)
                    if (isLongSouthSealed) {
                        wd.addBox(0f, 0.80f, -1.80f, 0.15f, 1.60f, 0.15f)
                        wd.addBox(0f, 0.80f, 1.80f, 0.15f, 1.60f, 0.15f)
                    }
                } else {
                    // Walk-in interactive container stalls (#1, #3, #4): flush wall-to-wall wings + crisp framed 1.56m doorway
                    val wingHalf = (half - 0.78f).coerceAtLeast(0.8f)
                    val wingLen = wingHalf
                    for (side in -1..1 step 2) {
                        val wzCenter = side * (0.78f + wingLen * 0.5f)
                        val jambZ = side * 0.78f
                        wd.addBox(0f, 0.14f, wzCenter, 0.13f, 0.28f, wingLen)
                        wd.addBox(0f, 0.56f, wzCenter, 0.10f, 0.12f, wingLen)
                        wd.addBox(0f, 0.94f, wzCenter, 0.10f, 0.12f, wingLen)
                        wd.addBox(0f, 1.38f, wzCenter, 0.12f, 0.14f, wingLen)
                        wd.addBox(0f, 0.82f, jambZ, 0.16f, 1.64f, 0.16f)
                        val startZ = wzCenter - wingLen * 0.5f + 0.32f
                        val endZ = wzCenter + wingLen * 0.5f - 0.20f
                        var z = startZ
                        while (z <= endZ) {
                            ir.addBox(0f, 0.80f, z, 0.05f, 1.38f, 0.05f)
                            z += 0.42f
                        }
                    }
                    // Overhead timber lintel tying the walk-in stall frame seamlessly together
                    wd.addBox(0f, 1.56f, 0f, 0.16f, 0.14f, 1.72f)
                }
            }
            DecorKind.SKELETAL_HORSE -> {
                // Rendered dynamically in drawSkeletalHorse() so head/neck & glowing eyes smoothly track the player!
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
        val railLx = minX + 0.09f
        val railRx = maxX - 0.09f
        for (i in 0 until steps) {
            val topY = startY + (i + 1) * dy
            val sz = startZ + (i + 0.5f) * dz
            // Solid full-depth riser block down to startY (prevents ANY seeing under or between stair steps!)
            val stepH = (topY - startY).coerceAtLeast(dy)
            wood.addBox(midX, startY + stepH * 0.5f, sz, width - 0.06f, stepH, absDz + 0.04f)
            // Carved overhanging wooden step nosing + plush crimson carpet runner
            wood.addBox(midX, topY - 0.03f, sz, width - 0.02f, 0.06f, absDz + 0.07f)
            carpet.addBox(midX, topY + 0.015f, sz, width * 0.58f, 0.028f, absDz + 0.04f)
            // Solid side stringer curbs + tight brass balusters + mid safety rail + heavy carved oak handrail
            wood.addBox(railLx, topY + 0.14f, sz, 0.13f, 0.28f, absDz + 0.08f)
            wood.addBox(railRx, topY + 0.14f, sz, 0.13f, 0.28f, absDz + 0.08f)
            wood.addBox(railLx, topY + 0.56f, sz, 0.07f, 0.07f, absDz + 0.08f)
            wood.addBox(railRx, topY + 0.56f, sz, 0.07f, 0.07f, absDz + 0.08f)
            wood.addBox(railLx, topY + 1.04f, sz, 0.13f, 0.095f, absDz + 0.10f)
            wood.addBox(railRx, topY + 1.04f, sz, 0.13f, 0.095f, absDz + 0.10f)
            if (i % 2 == 0 || i == steps - 1) {
                brass.addCylinder(railLx, topY + 0.56f, sz, 0.040f, 0.032f, 0.96f, 8)
                brass.addCylinder(railRx, topY + 0.56f, sz, 0.040f, 0.032f, 0.96f, 8)
                brass.addSphere(railLx, topY + 1.12f, sz, 0.056f, 0.056f, 0.056f, 5, 8)
                brass.addSphere(railRx, topY + 1.12f, sz, 0.056f, 0.056f, 0.056f, 5, 8)
            }
            // Grand carved bottom & top newel posts
            if (i == 0 || i == steps - 1) {
                wood.addBox(railLx, topY + 0.58f, sz, 0.19f, 1.16f, 0.19f)
                wood.addBox(railRx, topY + 0.58f, sz, 0.19f, 1.16f, 0.19f)
                brass.addSphere(railLx, topY + 1.22f, sz, 0.098f, 0.098f, 0.098f, 6, 8)
                brass.addSphere(railRx, topY + 1.22f, sz, 0.098f, 0.098f, 0.098f, 6, 8)
            }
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
        val upperH = ManorMap.FLOOR_HEIGHT
        val beltH = (ManorMap.FLOOR_HEIGHT - wallH).coerceAtLeast(0.05f)
        val beltCy = baseY + wallH + beltH * 0.5f
        val upperCy = baseY + wallH + upperH * 0.5f

        if (BETA_010_ACTIVE) {
            // 1. Blueprint Manor 2nd-story exterior facade over South Front Garden (tz = 14, tx = 0..20)
            // Floor 2 already renders its own solid '#' walls (y = 8.0..11.3), so ONLY bake the thin
            // inter-floor masonry belt band (y = 7.3..8.0) here to eliminate duplicate Z-fighting walls!
            val manorW = 21f * s
            val manorCx = 10.5f * s
            val southCz = 14.5f * s
            b(TextureKind.STONE_WALL).addBox(manorCx, beltCy, southCz, manorW, beltH, s)
            b(TextureKind.STONE_WALL).addBox(manorCx, baseY + wallH + 0.08f, 15.0f * s + 0.08f, manorW + 0.20f, 0.20f, 0.22f)
            b(TextureKind.STONE_WALL).addBox(manorCx, baseY + wallH + upperH + 0.08f, southCz, manorW + 0.24f, 0.24f, s + 0.22f)
            for (tx in 0..20) {
                val wx = (tx + 0.5f) * s
                b(TextureKind.STONE_WALL).addBox(wx, baseY + wallH + upperH + 0.42f, 15.0f * s - 0.14f, s * 0.54f, 0.48f, 0.34f)
                if (tx in listOf(3, 6, 10, 14, 17)) {
                    bakeGothicWindow(builders, wx, baseY + wallH + 0.08f, 15.0f * s, rotYDeg = 0f, hasDrapes = false)
                }
            }
            // Classic Gothic vampire-movie multi-tiered slate roof crowning the Main Manor
            val eaveY = baseY + wallH + upperH + 0.18f
            val roofCz = 8.7f * s
            val roofD = 12.9f * s
            val mainBotH = 2.65f
            val mainTopH = 2.75f
            // Heavy dark stone eaves overhang cornice
            b(TextureKind.DARK_WOOD).addBox(manorCx, eaveY - 0.08f, roofCz, manorW + 1.15f, 0.24f, roofD + 0.95f)
            // Lower flared slate roof skirt
            b(TextureKind.CEILING_STONE).addFrustumBox(
                manorCx, eaveY + mainBotH * 0.5f, roofCz,
                manorW + 1.05f, roofD + 0.85f,
                manorW * 0.88f, roofD * 0.54f,
                mainBotH, uScale = 6f, vScale = 2f
            )
            // Upper steep pitched slate peak running East-West
            b(TextureKind.CEILING_STONE).addFrustumBox(
                manorCx, eaveY + mainBotH + mainTopH * 0.5f, roofCz,
                manorW * 0.88f, roofD * 0.54f,
                manorW * 0.72f, 0.48f,
                mainTopH, uScale = 5f, vScale = 2f
            )
            // Dark iron ridge beam + Gothic wrought-iron cresting spikes
            val ridgeY = eaveY + mainBotH + mainTopH
            b(TextureKind.RUSTED_IRON).addBox(manorCx, ridgeY + 0.08f, roofCz, manorW * 0.74f, 0.18f, 0.28f)
            val crestCount = 15
            val crestSpan = manorW * 0.70f
            for (ci in 0 until crestCount) {
                val fx = manorCx - crestSpan * 0.5f + crestSpan * (ci.toFloat() / (crestCount - 1))
                b(TextureKind.RUSTED_IRON).addCylinder(fx, ridgeY + 0.48f, roofCz, 0.06f, 0.015f, 0.68f, sides = 6)
            }

            // Dramatic Central Cross-Gable rising proudly over the Main Entrance Door (10.5 * s, southCz)
            val gableW = 5.4f * s
            val gableFrontZ = 15.1f * s
            val gableMidZ = 11.9f * s
            val gableD = 6.6f * s
            b(TextureKind.STONE_WALL).addBox(manorCx, eaveY + 1.65f, gableFrontZ - 0.65f, gableW - 0.45f, 3.2f, 1.3f)
            b(TextureKind.CEILING_STONE).addFrustumBox(
                manorCx, eaveY + 1.65f, gableMidZ,
                gableW + 0.55f, gableD,
                0.52f, gableD * 0.96f,
                3.35f, uScale = 3f, vScale = 2f
            )
            // Steep peak turret pediment & upper gable window facing South
            b(TextureKind.CEILING_STONE).addFrustumBox(
                manorCx, eaveY + 4.35f, gableFrontZ - 2.3f,
                gableW * 0.58f, 4.4f * s,
                0.30f, 3.2f * s,
                2.55f, uScale = 2f, vScale = 2f
            )
            b(TextureKind.DARK_WOOD).addBox(manorCx, eaveY + 0.14f, gableFrontZ + 0.08f, gableW + 0.65f, 0.24f, 0.45f)
            bakeGothicWindow(builders, manorCx, eaveY + 0.12f, gableFrontZ + 0.06f, rotYDeg = 0f, hasDrapes = false)
            // Central grand wrought-iron finial spire crowning the front gable
            val centerSpireZ = gableFrontZ - 0.65f
            b(TextureKind.RUSTED_IRON).addCylinder(manorCx, eaveY + 5.95f, centerSpireZ, 0.14f, 0.025f, 2.2f, sides = 8)
            b(TextureKind.GOLD_BRASS).addSphere(manorCx, eaveY + 5.10f, centerSpireZ, 0.18f, 0.18f, 0.18f, 6, 8)
            // Portico entry canopy ledge & twin Gothic lantern pillars flanking the Main Entrance (10, 14)
            val porchY = baseY + wallH - 0.15f
            val porchZ = 15.65f * s
            b(TextureKind.DARK_WOOD).addBox(manorCx, porchY, porchZ - 0.55f, 4.6f * s, 0.30f, 1.55f * s)
            b(TextureKind.CEILING_STONE).addFrustumBox(manorCx, porchY + 0.72f, porchZ - 0.55f, 4.85f * s, 1.75f * s, 3.8f * s, 0.35f, 1.25f, uScale = 2f, vScale = 1f)
            for (side in listOf(-1f, 1f)) {
                val px = manorCx + side * 1.95f * s
                b(TextureKind.STONE_WALL).addBox(px, baseY + wallH * 0.5f, porchZ - 0.08f, 0.48f, wallH, 0.48f)
                b(TextureKind.STONE_WALL).addBox(px, baseY + 0.25f, porchZ - 0.08f, 0.68f, 0.50f, 0.68f)
                b(TextureKind.STONE_WALL).addBox(px, porchY - 0.22f, porchZ - 0.08f, 0.64f, 0.26f, 0.64f)
            }

            // Twin Front Gothic Dormer Gables flanking the central entrance
            for (dtx in listOf(5.0f, 16.0f)) {
                val dx = dtx * s
                val dz = 13.8f * s
                b(TextureKind.STONE_WALL).addBox(dx, eaveY + 1.05f, dz, 2.35f, 2.05f, 2.25f)
                b(TextureKind.CEILING_STONE).addFrustumBox(dx, eaveY + 2.85f, dz - 0.12f, 2.75f, 2.75f, 0.26f, 2.55f, 1.75f, uScale = 1.5f, vScale = 1.5f)
                b(TextureKind.RUSTED_IRON).addCylinder(dx, eaveY + 4.10f, dz + 0.95f, 0.06f, 0.015f, 0.95f, sides = 6)
                bakeGothicWindow(builders, dx, eaveY - 0.05f, dz + 1.15f, rotYDeg = 0f, hasDrapes = false)
            }

            // 4 Iconic Corner Gothic Turrets with Tall Conical Slate Spires & Iron Finials
            val cornerTurrets = listOf(
                Pair(0.55f * s, 14.55f * s),
                Pair(20.45f * s, 14.55f * s),
                Pair(0.85f * s, 3.15f * s),
                Pair(20.15f * s, 3.15f * s)
            )
            for ((txPos, tzPos) in cornerTurrets) {
                val towerH = 2.65f
                val spireH = 5.45f
                // Corbeled circular stone turret base rising past the roofline
                b(TextureKind.STONE_WALL).addCylinder(txPos, eaveY + towerH * 0.5f, tzPos, 1.85f, 1.98f, towerH, sides = 12, uScale = 3f, vScale = 1f)
                b(TextureKind.STONE_WALL).addCylinder(txPos, eaveY + towerH + 0.14f, tzPos, 2.18f, 2.18f, 0.30f, sides = 12)
                // Steep conical vampire-castle slate spire
                b(TextureKind.CEILING_STONE).addCylinder(txPos, eaveY + towerH + 0.28f + spireH * 0.5f, tzPos, 2.38f, 0.08f, spireH, sides = 12, uScale = 3f, vScale = 2f)
                // Iron weathervane finial
                val tipY = eaveY + towerH + 0.28f + spireH
                b(TextureKind.RUSTED_IRON).addCylinder(txPos, tipY + 0.85f, tzPos, 0.07f, 0.015f, 1.85f, sides = 6)
                b(TextureKind.GOLD_BRASS).addSphere(txPos, tipY + 0.12f, tzPos, 0.16f, 0.16f, 0.16f, 6, 8)
            }

            // Twin Tall Gothic Stone Chimneys with Corbel Caps & Flue Pots
            for (ctx in listOf(3.1f, 17.9f)) {
                val cx = ctx * s
                val cz = 6.2f * s
                b(TextureKind.STONE_WALL).addBox(cx, eaveY + 3.4f, cz, 1.45f, 6.8f, 1.45f)
                b(TextureKind.STONE_WALL).addBox(cx, eaveY + 6.95f, cz, 1.82f, 0.34f, 1.82f)
                b(TextureKind.RUSTED_IRON).addCylinder(cx - 0.34f, eaveY + 7.45f, cz, 0.20f, 0.17f, 0.72f, sides = 8)
                b(TextureKind.RUSTED_IRON).addCylinder(cx + 0.34f, eaveY + 7.45f, cz, 0.20f, 0.17f, 0.72f, sides = 8)
            }

            // 2. East Garden-facing Manor 2nd-story exterior facade (tx = 20, tz = 2..14)
            // Only bake the thin inter-floor masonry belt band (y = 7.3..8.0); Floor 2 owns y = 8.0..11.3!
            val eastWallL = 13f * s
            val eastCx = 20.5f * s
            val eastCz = 8.5f * s
            b(TextureKind.STONE_WALL).addBox(eastCx, beltCy, eastCz, s, beltH, eastWallL)
            b(TextureKind.STONE_WALL).addBox(21.0f * s + 0.08f, baseY + wallH + 0.08f, eastCz, 0.22f, 0.20f, eastWallL + 0.16f)
            b(TextureKind.STONE_WALL).addBox(eastCx, baseY + wallH + upperH + 0.08f, eastCz, s + 0.22f, 0.24f, eastWallL + 0.24f)
            for (tz in listOf(4, 8, 12)) {
                val wz = (tz + 0.5f) * s
                bakeGothicWindow(builders, 21.0f * s, baseY, wz, rotYDeg = 90f, hasDrapes = false)
                bakeGothicWindow(builders, 21.0f * s, baseY + wallH + 0.08f, wz, rotYDeg = 90f, hasDrapes = false)
            }

            // 3. Detached Horse Stable pitched weathered timber roof (tx = 26..34, tz = 4..14) — Outdoor Generator (23,8) stays OPEN-SKY!
            val stCx = 30.5f * s
            val stCz = 9.5f * s
            val stW = 9.0f * s
            val stL = 11.0f * s
            b(TextureKind.DARK_WOOD).addBox(stCx, baseY + wallH + 0.10f, stCz, stW + 0.5f, 0.22f, stL + 0.5f)
            b(TextureKind.BARREL_WOOD).addFrustumBox(stCx, baseY + wallH + 1.25f, stCz, stW + 0.7f, stL + 0.7f, 2.2f, stL * 0.84f, 2.3f)
            for (tz in listOf(6, 9, 12)) {
                bakeGothicWindow(builders, 26.0f * s, baseY, (tz + 0.5f) * s, rotYDeg = -90f, hasDrapes = false)
            }
            for (tx in listOf(28, 32)) {
                bakeGothicWindow(builders, (tx + 0.5f) * s, baseY, 15.0f * s, rotYDeg = 0f, hasDrapes = false)
            }
            return
        }

        // 1. North Backyard Garden-facing Manor 2nd-story wall (row tz = 6, tx in 0..21)
        val northWallW = 22f * s
        val northCx = 11f * s
        val northCz = 6.5f * s
        b(TextureKind.STONE_WALL).addBox(northCx, upperCy, northCz, northWallW, upperH, s)
        b(TextureKind.STONE_WALL).addBox(northCx, baseY + wallH + 0.08f, 6.0f * s - 0.08f, northWallW + 0.16f, 0.20f, 0.22f)
        b(TextureKind.STONE_WALL).addBox(northCx, baseY + wallH + upperH + 0.08f, northCz, northWallW + 0.24f, 0.24f, s + 0.22f)
        for (tx in 0..21) {
            val wx = (tx + 0.5f) * s
            b(TextureKind.STONE_WALL).addBox(wx, baseY + wallH + upperH + 0.42f, 6.0f * s + 0.14f, s * 0.54f, 0.48f, 0.34f)
            if (tx in listOf(2, 4, 8, 12, 18, 20)) {
                bakeGothicWindow(builders, wx, baseY, 6.0f * s, rotYDeg = 180f, hasDrapes = false)
                bakeGothicWindow(builders, wx, baseY + wallH + 0.08f, 6.0f * s, rotYDeg = 180f, hasDrapes = false)
            }
        }

        // 2. East Second-Garden-facing Manor Wing (col tx = 21, tz in 6..14)
        val eastWallL = 9f * s
        val eastCx = 21.5f * s
        val eastCz = 10.5f * s
        b(TextureKind.STONE_WALL).addBox(eastCx, upperCy, eastCz, s, upperH, eastWallL)
        b(TextureKind.STONE_WALL).addBox(22.0f * s + 0.08f, baseY + wallH + 0.08f, eastCz, 0.22f, 0.20f, eastWallL + 0.16f)
        b(TextureKind.STONE_WALL).addBox(eastCx, baseY + wallH + upperH + 0.08f, eastCz, s + 0.22f, 0.24f, eastWallL + 0.24f)
        for (tz in 6..14) {
            val wz = (tz + 0.5f) * s
            b(TextureKind.STONE_WALL).addBox(22.0f * s - 0.14f, baseY + wallH + upperH + 0.42f, wz, 0.34f, 0.48f, s * 0.54f)
            if (tz in listOf(7, 10, 13)) {
                bakeGothicWindow(builders, 22.0f * s, baseY, wz, rotYDeg = 90f, hasDrapes = false)
                bakeGothicWindow(builders, 22.0f * s, baseY + wallH + 0.08f, wz, rotYDeg = 90f, hasDrapes = false)
            }
        }

        // 3. Separate Old Guest House Pitched Slate Roof & Vintage Facade (tx in 24..36, tz in 15..26)
        val ghCx = 30.5f * s
        val ghCz = 21.0f * s
        val ghW = 13.0f * s
        val ghL = 12.0f * s
        b(TextureKind.DARK_WOOD).addBox(ghCx, baseY + wallH + 0.10f, ghCz, ghW + 0.5f, 0.22f, ghL + 0.5f)
        b(TextureKind.CEILING_STONE).addFrustumBox(ghCx, baseY + wallH + 1.35f, ghCz, ghW + 0.6f, ghL + 0.6f, 4.2f, 4.2f, 2.4f)
        b(TextureKind.GOLD_BRASS).addBox(ghCx, baseY + wallH + 2.60f, ghCz, 4.4f, 0.18f, 4.4f)
        for (tz in listOf(16, 22)) {
            bakeGothicWindow(builders, 24.0f * s, baseY, (tz + 0.5f) * s, rotYDeg = -90f, hasDrapes = false)
        }
        for (tx in listOf(26, 30, 34)) {
            bakeGothicWindow(builders, (tx + 0.5f) * s, baseY, 15.0f * s, rotYDeg = 180f, hasDrapes = false)
        }

        // 4. Massive Outdoor Generator Room Industrial Roof & Twin Smokestacks (tx in 30..36, tz in 8..13)
        val genCx = 33.5f * s
        val genCz = 11.0f * s
        val genW = 7.0f * s
        val genL = 6.0f * s
        b(TextureKind.GENERATOR_STEEL).addFrustumBox(genCx, baseY + wallH + 0.72f, genCz, genW + 0.4f, genL + 0.4f, genW * 0.72f, genL * 0.72f, 1.44f)
        b(TextureKind.RUSTED_IRON).addCylinder(34.5f * s, baseY + wallH + 2.4f, 9.5f * s, 0.34f, 0.28f, 3.2f, 10)
        b(TextureKind.RUSTED_IRON).addCylinder(34.5f * s, baseY + wallH + 2.2f, 12.2f * s, 0.34f, 0.28f, 2.8f, 10)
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

        if (BETA_010_ACTIVE) {
            when (floor) {
                1 -> {
                    // Blueprint Floor 1 Gothic stained-glass windows (clear of doors, paintings, shelves & central fireplace!)
                    bakeGothicWindow(builders, wx(3), baseY, 14.0f * s, rotYDeg = 180f)
                    bakeGothicWindow(builders, wx(15), baseY, 14.0f * s, rotYDeg = 180f)
                    bakeGothicWindow(builders, wx(19), baseY, 14.0f * s, rotYDeg = 180f)
                    bakeGothicWindow(builders, wx(17), baseY, 3.0f * s, rotYDeg = 0f)
                    bakeGothicWindow(builders, 1.0f * s, baseY, wz(12), rotYDeg = 90f)
                    // Royal crimson carpet runner leading North from Main Entrance into Grand Main Hall
                    b(TextureKind.CARPET_CRIMSON).addBox(wx(10) + 1.15f, baseY + 0.012f, 11.2f * s, 1.62f, 0.022f, 4.6f * s)
                    b(TextureKind.GOLD_BRASS).addBox(wx(10) + 0.32f, baseY + 0.014f, 11.2f * s, 0.05f, 0.024f, 4.6f * s)
                    b(TextureKind.GOLD_BRASS).addBox(wx(10) + 1.98f, baseY + 0.014f, 11.2f * s, 0.05f, 0.024f, 4.6f * s)
                    b(TextureKind.DARK_WOOD).addBox(10.5f * s, baseY + wallH - 0.09f, 3.04f * s, 5.2f * s, 0.16f, 0.10f)
                    b(TextureKind.GOLD_BRASS).addBox(10.5f * s, baseY + wallH - 0.19f, 3.04f * s, 5.2f * s, 0.05f, 0.12f)
                }
                2 -> {
                    // Blueprint Floor 2 Gothic windows (Guest Bed, Nosferatu Chamber, Study, Storage — ZERO in Player Bed!)
                    bakeGothicWindow(builders, wx(2), baseY, 3.0f * s, rotYDeg = 0f)
                    bakeGothicWindow(builders, wx(17), baseY, 3.0f * s, rotYDeg = 0f)
                    bakeGothicWindow(builders, 20.0f * s, baseY, wz(8), rotYDeg = -90f)
                    bakeGothicWindow(builders, wx(10), baseY, 14.0f * s, rotYDeg = 180f)
                    bakeGothicWindow(builders, wx(17), baseY, 14.0f * s, rotYDeg = 180f)
                    // Second Floor Hall brass cornice trim
                    b(TextureKind.GOLD_BRASS).addBox(9.5f * s, baseY + wallH - 0.14f, 3.06f * s, 7.2f * s, 0.06f, 0.10f)
                }
            }
            return
        }

        when (floor) {
            1 -> {
                // Tall moonlit Gothic Windows in Library, Grand Atrium & East Foyer (all clear of doors/shelves/paintings)
                bakeGothicWindow(builders, wx(4), baseY, 7.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(8), baseY, 7.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(12), baseY, 7.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(18), baseY, 7.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, 21.0f * s, baseY, wz(7), rotYDeg = -90f)
                bakeGothicWindow(builders, 21.0f * s, baseY, wz(9), rotYDeg = -90f)

                // Plush Royal Crimson Carpet Runner along Grand Atrium
                b(TextureKind.CARPET_CRIMSON).addBox(wx(10) + 1.2f, baseY + 0.012f, 9.2f * s, 1.56f, 0.022f, 4.6f * s)
                b(TextureKind.GOLD_BRASS).addBox(wx(10) + 0.40f, baseY + 0.014f, 9.2f * s, 0.05f, 0.024f, 4.6f * s)
                b(TextureKind.GOLD_BRASS).addBox(wx(10) + 2.00f, baseY + 0.014f, 9.2f * s, 0.05f, 0.024f, 4.6f * s)

                // Carved Dark Wood Crown Molding & Golden Cornice Trim around Grand Atrium
                b(TextureKind.DARK_WOOD).addBox(12.0f * s, baseY + wallH - 0.09f, 7.04f * s, 8.0f * s, 0.16f, 0.10f)
                b(TextureKind.GOLD_BRASS).addBox(12.0f * s, baseY + wallH - 0.19f, 7.04f * s, 8.0f * s, 0.05f, 0.12f)
            }
            2 -> {
                // Tall Gothic Windows across the 3 Royal Dining Halls + Nosferatu's Master Chamber
                bakeGothicWindow(builders, wx(3), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(5), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(9), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(13), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(17), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(19), baseY, 2.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, 21.0f * s, baseY, wz(12), rotYDeg = -90f)
                bakeGothicWindow(builders, 21.0f * s, baseY, wz(14), rotYDeg = -90f)

                // Golden ceiling trim & wainscot rails along Kings' Promenade (tz = 8..9)
                b(TextureKind.GOLD_BRASS).addBox(11.5f * s, baseY + wallH - 0.14f, 7.96f * s, 18.8f * s, 0.06f, 0.10f)
                b(TextureKind.GOLD_BRASS).addBox(11.5f * s, baseY + wallH - 0.14f, 10.04f * s, 18.8f * s, 0.06f, 0.10f)
                for (px in listOf(8.12f * s, 14.88f * s)) {
                    b(TextureKind.DARK_WOOD).addBox(px, baseY + wallH * 0.5f, 4.0f * s, 0.18f, wallH, 0.22f)
                    b(TextureKind.GOLD_BRASS).addBox(px, baseY + 0.14f, 4.0f * s, 0.24f, 0.28f, 0.28f)
                    b(TextureKind.GOLD_BRASS).addBox(px, baseY + wallH - 0.14f, 4.0f * s, 0.24f, 0.26f, 0.28f)
                }
            }
            3 -> {
                // Grand Third Floor Gallery Gothic Windows (clear of bookshelves & Beta doors!)
                bakeGothicWindow(builders, wx(9), baseY, 14.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(11), baseY, 14.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(13), baseY, 14.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(15), baseY, 14.0f * s, rotYDeg = 0f)
                bakeGothicWindow(builders, wx(9), baseY, 21.0f * s, rotYDeg = 180f)
                bakeGothicWindow(builders, wx(11), baseY, 21.0f * s, rotYDeg = 180f)
                bakeGothicWindow(builders, wx(13), baseY, 21.0f * s, rotYDeg = 180f)

                // Grand Crimson & Gold Ceremonial Carpet Runner in Floor 3 Gallery
                b(TextureKind.CARPET_CRIMSON).addBox(11.0f * s, baseY + 0.012f, 17.5f * s, 5.4f * s, 0.022f, 3.8f * s)
                b(TextureKind.GOLD_BRASS).addBox(11.0f * s, baseY + wallH - 0.14f, 14.05f * s, 10.6f * s, 0.07f, 0.12f)
                b(TextureKind.GOLD_BRASS).addBox(11.0f * s, baseY + wallH - 0.14f, 20.95f * s, 10.6f * s, 0.07f, 0.12f)
                for (px in listOf(5.08f * s, 16.92f * s)) {
                    for (pz in listOf(15.0f * s, 19.5f * s)) {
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
        for (i in 0..9) {
            val mx = -10f + i * 12.2f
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

    private fun isGrandDoubleDoor(door: DoorState): Boolean =
        door.id == com.example.game.model.DoorId.MAIN_ENTRANCE_DOOR ||
            door.id == com.example.game.model.DoorId.GARDEN_SERVICE_DOOR

    fun drawDoor(door: DoorState) {
        val (cx, cz) = ManorMap.tileCenter(door.gridX, door.gridZ)
        val baseY = ManorMap.floorBaseY(door.floor)
        val p = door.openProgress
        val eased = p * p * (3f - 2f * p)
        val swingAngle = eased * 88f

        if (isGrandDoubleDoor(door)) {
            // Grand ornate double-leaf palace doors: twin 1.04m carved leaves swinging symmetrically!
            val halfSpan = ManorMap.GRAND_DOUBLE_DOOR_WIDTH * 0.5f
            val latchDeg = sin(minOf(p * 3.8f, 1f) * PI.toFloat()) * 26f
            val (tintR, tintG, tintB) = Triple(0.46f, 0.30f, 0.18f)
            for (side in -1..1 step 2) {
                val isLeft = side < 0
                Matrix.setIdentityM(mMat, 0)
                Matrix.translateM(mMat, 0, cx, baseY, cz)
                if (door.isVerticalAxis) Matrix.rotateM(mMat, 0, 90f, 0f, 1f, 0f)
                Matrix.translateM(mMat, 0, side * halfSpan, 0f, 0f)
                Matrix.rotateM(mMat, 0, if (isLeft) -swingAngle else swingAngle, 0f, 1f, 0f)
                if (!isLeft) {
                    // Mirror right leaf around its hinge so astragal, brass knockers & handles meet cleanly at center!
                    Matrix.scaleM(mMat, 0, -1f, 1f, 1f)
                }
                setSpecPower(0.32f)
                drawCallback(doorDoubleLeaf, TextureKind.ORNATE_DOOR, mMat, tintR, tintG, tintB)
                setSpecPower(0.92f)
                drawCallback(doorDoubleHardware, TextureKind.GOLD_BRASS, mMat, 1f, 0.90f, 0.52f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, halfSpan - 0.14f, 1.14f, 0f)
                Matrix.rotateM(tmpMat, 0, latchDeg, 0f, 0f, 1f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(doorDoubleHandle, TextureKind.GOLD_BRASS, subMat, 1f, 0.90f, 0.52f)
            }
            if (door.isMetalBarred) {
                Matrix.setIdentityM(subMat, 0)
                Matrix.translateM(subMat, 0, cx, baseY + 1.32f, cz + 0.22f)
                Matrix.scaleM(subMat, 0, ManorMap.GRAND_DOUBLE_DOOR_WIDTH + 0.14f, 0.14f, 0.12f)
                drawCallback(unitCube, TextureKind.HAZARD_WIRE, subMat, 1f, 0.72f, 0.32f)
            }
            return
        }

        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, cx, baseY, cz)
        if (door.isVerticalAxis) {
            Matrix.rotateM(mMat, 0, 90f, 0f, 1f, 0f)
        }
        Matrix.translateM(mMat, 0, -ManorMap.DOOR_LEAF_WIDTH * 0.5f, 0f, 0f)
        Matrix.rotateM(mMat, 0, swingAngle, 0f, 1f, 0f)

        setSpecPower(if (door.isIronBars || door.isForestExitGate || door.id == com.example.game.model.DoorId.GENERATOR_ROOM_DOOR) 0.55f else 0.26f)
        val mesh = if (door.isIronBars || door.isForestExitGate) doorIronLeaf else doorWoodLeaf
        val tex = when {
            door.isMazePortal -> TextureKind.YELLOW_MAZE_WALL
            door.isForestExitGate || door.isMountainGate || door.isIronBars -> TextureKind.RUSTED_IRON
            door.id == com.example.game.model.DoorId.GENERATOR_ROOM_DOOR -> TextureKind.SAFE_METAL
            else -> TextureKind.ORNATE_DOOR
        }
        // Dedicated clean color-coding per door purpose (ZERO stretched/painted door graphics!)
        val (tintR, tintG, tintB) = when {
            door.isMazePortal -> Triple(1.0f, 0.92f, 0.48f)
            door.id == com.example.game.model.DoorId.NOSFERATU_CHAMBER_DOOR -> Triple(0.46f, 0.11f, 0.13f) // Locked crimson-charcoal seal
            door.isBetaLocked -> Triple(0.26f, 0.26f, 0.30f)
            door.isElectricFence -> Triple(0.36f, 0.48f, 0.56f)
            door.isMountainGate -> Triple(0.28f, 0.30f, 0.36f)
            door.isMetalBarred || door.id == com.example.game.model.DoorId.BIG_CLOSET_DOOR -> Triple(0.72f, 0.24f, 0.20f)
            door.id == com.example.game.model.DoorId.WEST_LIBRARY_DOOR ||
                door.id == com.example.game.model.DoorId.F2_STUDY_DOOR -> Triple(0.26f, 0.42f, 0.72f)
            door.id == com.example.game.model.DoorId.STORAGE_B_DOOR -> Triple(0.78f, 0.58f, 0.26f)
            door.id == com.example.game.model.DoorId.GENERATOR_ROOM_DOOR -> Triple(0.36f, 0.50f, 0.60f)
            door.id == com.example.game.model.DoorId.STABLE_FRONT_DOOR ||
                door.id == com.example.game.model.DoorId.ANNEX_FRONT_DOOR ||
                door.id == com.example.game.model.DoorId.ANNEX_GUEST_1_DOOR ||
                door.id == com.example.game.model.DoorId.ANNEX_GUEST_2_DOOR -> Triple(0.34f, 0.46f, 0.32f)
            door.id == com.example.game.model.DoorId.BATHROOM_DOOR ||
                door.id == com.example.game.model.DoorId.F2_BATHROOM_DOOR -> Triple(0.46f, 0.58f, 0.64f)
            door.id == com.example.game.model.DoorId.LIVING_ROOM_DOOR -> Triple(0.56f, 0.28f, 0.22f)
            door.id == com.example.game.model.DoorId.F2_HOBBIES_DOOR -> Triple(0.52f, 0.42f, 0.32f)
            door.id == com.example.game.model.DoorId.F2_LARGE_STORAGE_DOOR -> Triple(0.50f, 0.36f, 0.24f)
            else -> Triple(0.58f, 0.40f, 0.26f)
        }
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

    private val fenceWireYs = floatArrayOf(0.88f, 1.44f, 1.98f)
    private val horseRootMat = FloatArray(16)
    private val horseNeckMat = FloatArray(16)
    private val horseHeadMat = FloatArray(16)
    private val horseLegsX = floatArrayOf(-0.20f, 0.20f, -0.22f, 0.22f)
    private val horseLegsZ = floatArrayOf(0.54f, 0.54f, -0.62f, -0.62f)
    private var lastHorseTimeSec = -1f

    /** Beta 0.10: Animated electric fence high-voltage cyan/amber status beacons & flush energized wire bars! */
    fun drawElectricFenceDynamics(puzzle: PuzzleProgress, timeSec: Float) {
        val baseY = ManorMap.floorBaseY(1)
        val s = ManorMap.TILE_SIZE
        val (fx, fz) = ManorMap.tileCenter(ManorMap.ELECTRIC_FENCE_GATE_TILE.first, ManorMap.ELECTRIC_FENCE_GATE_TILE.second)
        val powered = puzzle.fencePowered
        val opened = puzzle.fenceOpened
        val pulse = 0.68f + 0.32f * sin(timeSec * (if (powered && !opened) 12f else 3f))

        setUnlit(true)
        // Twin flanking fence pier beacons (zero allocations)
        val beaconOffset = s * 0.56f
        val tex = when {
            opened -> TextureKind.GHOST_GREEN
            powered -> TextureKind.ITEM_CYAN
            else -> TextureKind.EYE_CRIMSON
        }
        val cr = when {
            opened -> 0.28f
            powered -> 0.26f * pulse
            else -> 0.95f * pulse
        }
        val cg = when {
            opened -> 1.0f
            powered -> 0.92f * pulse
            else -> 0.20f * pulse
        }
        val cb = when {
            opened -> 0.56f
            powered -> 1.0f
            else -> 0.18f * pulse
        }
        drawBoxWorld(tex, fx - beaconOffset, baseY + 2.38f, fz, 0.18f, 0.20f, 0.18f, cr, cg, cb)
        drawBoxWorld(tex, fx + beaconOffset, baseY + 2.38f, fz, 0.18f, 0.20f, 0.18f, cr, cg, cb)
        // Horizontal glowing high-voltage wires spanning strictly across the Electric Fence pen (tx = 8..12)
        if (powered && !opened) {
            for (wy in fenceWireYs) {
                drawBoxWorld(TextureKind.ITEM_CYAN, fx - 1.50f * s, baseY + wy, fz, 1.98f * s, 0.048f, 0.048f, 0.28f * pulse, 0.92f * pulse, 1.0f)
                drawBoxWorld(TextureKind.ITEM_CYAN, fx + 1.50f * s, baseY + wy, fz, 1.98f * s, 0.048f, 0.048f, 0.28f * pulse, 0.92f * pulse, 1.0f)
            }
        }
        setUnlit(false)
    }

    fun drawMountainExitMechanisms(puzzle: PuzzleProgress) {
        val baseY = ManorMap.floorBaseY(1)
        val (mx, mz) = ManorMap.MOUNTAIN_MECHANISM_POS
        setSpecPower(0.45f)
        drawBoxWorld(TextureKind.PANEL_METAL, mx, baseY + 1.05f, mz, 0.56f, 0.72f, 0.38f, 0.85f, 0.88f, 0.92f)
        if (puzzle.mountainHandleInstalled) {
            Matrix.setIdentityM(mMat, 0)
            Matrix.translateM(mMat, 0, mx, baseY + 1.12f, mz + 0.26f)
            Matrix.rotateM(mMat, 0, 90f, 1f, 0f, 0f)
            Matrix.scaleM(mMat, 0, 0.34f, 0.06f, 0.34f)
            drawCallback(unitCylinder, TextureKind.GOLD_BRASS, mMat, 1.0f, 0.86f, 0.38f)
        }
        val (rx, rz) = ManorMap.MOUNTAIN_ROAD_LOCK_POS
        drawBoxWorld(
            TextureKind.GENERATOR_STEEL, rx, baseY + 1.05f, rz, 0.46f, 0.60f, 0.34f,
            if (puzzle.generatorPowered) 0.42f else 0.95f,
            if (puzzle.generatorPowered) 0.96f else 0.46f,
            0.42f
        )
        setUnlit(true)
        drawBoxWorld(
            if (puzzle.generatorPowered) TextureKind.GHOST_GREEN else TextureKind.EYE_CRIMSON,
            rx, baseY + 1.38f, rz + 0.14f, 0.14f, 0.10f, 0.10f,
            if (puzzle.generatorPowered) 0.32f else 1.0f,
            if (puzzle.generatorPowered) 1.0f else 0.24f,
            if (puzzle.generatorPowered) 0.60f else 0.20f
        )
        setUnlit(false)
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
            furn.kind != FurnitureKind.GENIE_NPC &&
            furn.kind != FurnitureKind.ELECTRIC_BREAKER_BOX
        ) {
            val sx = when (furn.kind) {
                FurnitureKind.GIANT_GENERATOR -> 2.85f
                FurnitureKind.SECURITY_CONSOLE -> 2.10f
                FurnitureKind.LAB_APPARATUS -> 1.65f
                else -> 1.25f
            }
            val sz = when (furn.kind) {
                FurnitureKind.GIANT_GENERATOR -> 2.00f
                FurnitureKind.LAB_APPARATUS -> 1.05f
                else -> 0.92f
            }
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
            FurnitureKind.BLUE_SAFE -> {
                setSpecPower(0.68f)
                drawCallback(safeBodyMesh, TextureKind.SAFE_METAL, mMat, 0.18f, 0.42f, 0.96f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.36f, 0f, 0.31f)
                Matrix.rotateM(tmpMat, 0, -eased * 108f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(safeDoorMesh, TextureKind.SAFE_METAL, subMat, 0.22f, 0.48f, 1.0f)
                drawCallback(safeDialMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.90f, 0.46f)
                Matrix.translateM(subMat, 0, 0.44f, 0.47f, 0.092f)
                Matrix.rotateM(subMat, 0, -eased * 360f, 0f, 0f, 1f)
                drawCallback(safeWheelMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.90f, 0.46f)
            }
            FurnitureKind.GREEN_SAFE -> {
                setSpecPower(0.68f)
                drawCallback(safeBodyMesh, TextureKind.SAFE_METAL, mMat, 0.18f, 0.78f, 0.44f)
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.36f, 0f, 0.31f)
                Matrix.rotateM(tmpMat, 0, -eased * 108f, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(safeDoorMesh, TextureKind.SAFE_METAL, subMat, 0.22f, 0.88f, 0.50f)
                drawCallback(safeDialMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.90f, 0.46f)
                Matrix.translateM(subMat, 0, 0.44f, 0.47f, 0.092f)
                Matrix.rotateM(subMat, 0, -eased * 360f, 0f, 0f, 1f)
                drawCallback(safeWheelMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.90f, 0.46f)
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
            FurnitureKind.SECURITY_CONSOLE -> {
                drawSubBeveledBox(mMat, TextureKind.GENERATOR_STEEL, 0f, 0.42f, 0f, 1.65f, 0.84f, 0.62f, 0.84f, 0.88f, 0.94f)
                drawSubBeveledBox(mMat, TextureKind.PANEL_METAL, 0f, 0.96f, -0.06f, 1.56f, 0.24f, 0.42f, 0.88f, 0.92f, 0.96f)
                setUnlit(true)
                val pulse = if (puzzle.surveillanceChecked) 1.0f else 0.76f + 0.18f * sin(timeSec * 3.5f)
                for (mx in listOf(-0.46f, 0f, 0.46f)) {
                    drawSubBeveledBox(mMat, TextureKind.CRT_MONITOR_SCREEN, mx, 1.26f, -0.10f, 0.40f, 0.36f, 0.18f, pulse, pulse, pulse)
                }
                setUnlit(false)
            }
            FurnitureKind.ELECTRIC_BREAKER_BOX -> {
                setSpecPower(0.65f)
                drawSubBeveledBox(mMat, TextureKind.GENERATOR_STEEL, 0f, 1.48f, 0f, 0.76f, 0.96f, 0.18f, 0.86f, 0.90f, 0.94f)
                // Copper busbars & switches inside cabinet
                drawSubBox(mMat, TextureKind.GOLD_BRASS, -0.16f, 1.50f, 0.08f, 0.06f, 0.54f, 0.04f, 1.0f, 0.80f, 0.30f)
                drawSubBox(mMat, TextureKind.GOLD_BRASS, 0.16f, 1.50f, 0.08f, 0.06f, 0.54f, 0.04f, 1.0f, 0.80f, 0.30f)
                // Hinged metal panel door
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, -0.36f, 1.48f, 0.11f)
                Matrix.rotateM(tmpMat, 0, -eased * 105f, 0f, 1f, 0f)
                Matrix.translateM(tmpMat, 0, 0.36f, 0f, 0f)
                Matrix.scaleM(tmpMat, 0, 0.72f, 0.90f, 0.04f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(unitBeveledCube, TextureKind.PANEL_METAL, subMat, 0.88f, 0.92f, 0.96f)
                setUnlit(true)
                drawSubBox(
                    mMat,
                    if (puzzle.breakerWired) TextureKind.GHOST_GREEN else TextureKind.EYE_CRIMSON,
                    0f, 1.88f, 0.11f, 0.14f, 0.07f, 0.04f,
                    if (puzzle.breakerWired) 0.35f else 1.0f,
                    if (puzzle.breakerWired) 1.0f else 0.25f,
                    if (puzzle.breakerWired) 0.65f else 0.20f
                )
                setUnlit(false)
            }
            FurnitureKind.GIANT_GENERATOR -> {
                setSpecPower(0.60f)
                // Massive industrial cast-iron turbine frame + V-cylinders + fuel reservoir
                drawSubBeveledBox(mMat, TextureKind.GENERATOR_STEEL, 0f, 0.22f, 0f, 1.66f, 0.44f, 2.52f, 0.82f, 0.86f, 0.92f)
                drawSubBeveledBox(mMat, TextureKind.PANEL_METAL, 0f, 0.92f, -0.18f, 1.24f, 0.98f, 1.78f, 0.88f, 0.90f, 0.94f)
                drawSubCyl(mMat, TextureKind.RUSTED_IRON, 0f, 1.05f, 0.76f, 0.96f, 0.78f, 0.96f, 0.68f, 0.72f, 0.78f)
                drawSubBeveledBox(mMat, TextureKind.ITEM_RED, -0.52f, 0.96f, 0.46f, 0.34f, 0.48f, 0.66f, 0.90f, 0.24f, 0.20f)
                // Overhead exhaust stack & golden manifold gauges
                drawSubCyl(mMat, TextureKind.RUSTED_IRON, 0f, 1.88f, -0.68f, 0.34f, 1.25f, 0.34f, 0.64f, 0.68f, 0.74f)
                // Spinning turbine flywheel when powered!
                val spinAngle = if (puzzle.generatorPowered) (timeSec * 340f) % 360f else 0f
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 1.02f, 1.24f)
                Matrix.rotateM(tmpMat, 0, 90f, 1f, 0f, 0f)
                Matrix.rotateM(tmpMat, 0, spinAngle, 0f, 1f, 0f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(safeWheelMesh, TextureKind.GOLD_BRASS, subMat, 1.0f, 0.88f, 0.38f)
                setUnlit(true)
                drawSubBox(
                    mMat,
                    if (puzzle.generatorPowered) TextureKind.GHOST_GREEN else if (puzzle.generatorFueled) TextureKind.EYE_AMBER else TextureKind.EYE_CRIMSON,
                    0.56f, 1.38f, 0.44f, 0.14f, 0.16f, 0.12f,
                    if (puzzle.generatorPowered) 0.32f else 1.0f,
                    if (puzzle.generatorPowered) 1.0f else if (puzzle.generatorFueled) 0.78f else 0.22f,
                    if (puzzle.generatorPowered) 0.62f else 0.20f
                )
                setUnlit(false)
            }
            FurnitureKind.FILING_CABINET -> {
                setSpecPower(0.50f)
                drawSubBeveledBox(mMat, TextureKind.GENERATOR_STEEL, 0f, 0.68f, 0f, 0.68f, 1.36f, 0.56f, 0.82f, 0.86f, 0.90f)
                // Lower two fixed drawers
                for (dy in listOf(0.24f, 0.62f)) {
                    drawSubBeveledBox(mMat, TextureKind.PANEL_METAL, 0f, dy, 0.28f, 0.58f, 0.30f, 0.04f, 0.92f, 0.94f, 0.96f)
                    drawSubBox(mMat, TextureKind.GOLD_BRASS, 0f, dy + 0.02f, 0.31f, 0.18f, 0.04f, 0.03f, 1.0f, 0.86f, 0.44f)
                }
                // Sliding top drawer tray
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, 0f, 1.04f, eased * 0.36f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(drawerTrayMesh, TextureKind.PANEL_METAL, subMat, 0.92f, 0.94f, 0.98f)
                setSpecPower(0.78f)
                drawCallback(drawerBrassKnob, TextureKind.GOLD_BRASS, subMat, 1f, 0.92f, 0.60f)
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

    fun drawWorldItem(item: WorldItem, timeSec: Float = 0f) {
        if (item.collected || !item.revealed) return
        drawContactShadow(item.worldX, item.worldY - 0.01f, item.worldZ, 0.34f, 0.34f, 0.42f)
        // Keep the physical 3D item completely still, flat, and grounded
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, item.worldX, item.worldY, item.worldZ)
        Matrix.rotateM(mMat, 0, item.restingYaw * (180f / PI.toFloat()), 0f, 1f, 0f)
        Matrix.scaleM(mMat, 0, 1.52f, 1.52f, 1.52f)
        drawItemMesh(item.itemId, mMat)

        // Subtle pulsing unlit glint halo above revealed items so they remain easy to spot from afar
        val pulse = 0.55f + 0.45f * sin(timeSec * 3.8f + item.worldX * 1.7f + item.worldZ * 1.3f)
        val haloScale = 0.38f + pulse * 0.16f
        setUnlit(true)
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, item.worldX, item.worldY + 0.18f, item.worldZ)
        Matrix.scaleM(mMat, 0, haloScale, haloScale * 1.15f, haloScale)
        drawAlphaCallback(moonQuad, TextureKind.MOONLIGHT_BEAM, mMat, 1.0f, 0.94f, 0.62f, 0.28f + pulse * 0.28f)
        Matrix.rotateM(mMat, 0, 90f, 0f, 1f, 0f)
        drawAlphaCallback(moonQuad, TextureKind.MOONLIGHT_BEAM, mMat, 1.0f, 0.94f, 0.62f, 0.24f + pulse * 0.24f)

        val starScale = 0.045f + pulse * 0.028f
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, item.worldX, item.worldY + 0.17f, item.worldZ)
        Matrix.rotateM(mMat, 0, 45f, 0f, 0f, 1f)
        Matrix.rotateM(mMat, 0, 45f, 1f, 0f, 0f)
        Matrix.scaleM(mMat, 0, starScale, starScale, starScale)
        drawCallback(unitCube, TextureKind.ITEM_GOLD, mMat, 1.0f, 0.96f, 0.70f)
        setUnlit(false)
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
                setUnlit(true)
                drawSubBox(mat, TextureKind.RUSTED_IRON, 0f, 0.042f, 0f, 0.055f, 0.055f, 0.32f, 0.92f, 0.88f, 0.84f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, 0.085f, 0.042f, 0.15f, 0.16f, 0.052f, 0.052f, 1.0f, 0.86f, 0.44f)
                drawSubCyl(mat, TextureKind.GOLD_BRASS, 0.16f, 0.085f, 0.15f, 0.055f, 0.11f, 0.055f, 1.0f, 0.88f, 0.48f)
                drawSubCyl(mat, TextureKind.SAFE_METAL, 0f, 0.042f, -0.16f, 0.095f, 0.075f, 0.095f, 0.90f, 0.92f, 0.96f)
                setUnlit(false)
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
            ItemId.SURVEILLANCE_KEYCARD -> {
                drawSubBox(mat, TextureKind.PORCELAIN_TILE, 0f, 0.020f, 0f, 0.18f, 0.018f, 0.26f, 0.96f, 0.98f, 1.0f)
                drawSubBox(mat, TextureKind.ITEM_CYAN, 0.055f, 0.032f, 0f, 0.034f, 0.006f, 0.24f, 0.24f, 0.92f, 1.0f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, -0.035f, 0.032f, -0.05f, 0.048f, 0.006f, 0.055f, 1.0f, 0.86f, 0.36f)
            }
            ItemId.RUSTED_CROWBAR -> {
                setUnlit(true)
                drawSubBox(mat, TextureKind.RUSTED_IRON, 0f, 0.035f, 0f, 0.050f, 0.042f, 0.38f, 0.78f, 0.80f, 0.86f)
                drawSubBox(mat, TextureKind.ITEM_RED, 0f, 0.035f, -0.04f, 0.056f, 0.048f, 0.16f, 0.94f, 0.24f, 0.20f)
                drawSubBox(mat, TextureKind.SAFE_METAL, 0f, 0.068f, 0.20f, 0.060f, 0.032f, 0.095f, 0.92f, 0.95f, 1.0f)
                setUnlit(false)
            }
            ItemId.INSULATED_SCREWDRIVER -> {
                drawSubCyl(mat, TextureKind.ITEM_GOLD, 0f, 0.035f, -0.08f, 0.065f, 0.065f, 0.15f, 1.0f, 0.80f, 0.18f)
                drawSubBox(mat, TextureKind.SAFE_METAL, 0f, 0.035f, 0.09f, 0.022f, 0.022f, 0.19f, 0.92f, 0.95f, 1.0f)
            }
            ItemId.GENERATOR_FUEL -> {
                drawSubBox(mat, TextureKind.ITEM_RED, 0f, 0.11f, 0f, 0.22f, 0.22f, 0.16f, 0.92f, 0.20f, 0.18f)
                drawSubBox(mat, TextureKind.ITEM_GOLD, 0f, 0.24f, 0.03f, 0.06f, 0.05f, 0.10f, 1.0f, 0.84f, 0.24f)
                drawSubCyl(mat, TextureKind.RUSTED_IRON, 0f, 0.23f, -0.07f, 0.045f, 0.06f, 0.045f, 0.75f, 0.78f, 0.82f)
            }
            ItemId.HIGH_VOLTAGE_FUSE -> {
                drawSubCyl(mat, TextureKind.PORCELAIN_TILE, 0f, 0.05f, 0f, 0.09f, 0.09f, 0.22f, 0.96f, 0.98f, 1.0f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, 0f, 0.05f, -0.10f, 0.10f, 0.10f, 0.045f, 1.0f, 0.84f, 0.34f)
                drawSubBox(mat, TextureKind.GOLD_BRASS, 0f, 0.05f, 0.10f, 0.10f, 0.10f, 0.045f, 1.0f, 0.84f, 0.34f)
                setUnlit(true)
                drawSubBox(mat, TextureKind.ITEM_CYAN, 0f, 0.09f, 0f, 0.04f, 0.03f, 0.10f, 0.26f, 1.0f, 0.92f)
                setUnlit(false)
            }
            ItemId.GATE_CRANK_WHEEL -> {
                drawSubCyl(mat, TextureKind.GOLD_BRASS, 0f, 0.04f, 0f, 0.28f, 0.045f, 0.28f, 0.98f, 0.84f, 0.38f)
                drawSubCyl(mat, TextureKind.RUSTED_IRON, 0f, 0.045f, 0f, 0.18f, 0.050f, 0.18f, 0.42f, 0.46f, 0.52f)
                drawSubCyl(mat, TextureKind.GOLD_BRASS, 0f, 0.06f, 0f, 0.07f, 0.08f, 0.07f, 1.0f, 0.88f, 0.42f)
            }
            else -> {
                // Sculpted gothic skeleton keys with bow ring, shaft & double-bit teeth
                val (tex, r, g, b) = when (id) {
                    ItemId.DEFENSE_KEY, ItemId.RED_KEY -> Quad(TextureKind.ITEM_RED, 1.0f, 0.24f, 0.22f)
                    ItemId.BLUE_KEY -> Quad(TextureKind.ITEM_CYAN, 0.24f, 0.56f, 1.0f)
                    ItemId.GREEN_KEY -> Quad(TextureKind.GHOST_GREEN, 0.22f, 0.94f, 0.44f)
                    ItemId.LIBRARY_KEY -> Quad(TextureKind.ITEM_GOLD, 0.96f, 0.70f, 0.28f)
                    ItemId.STORAGE_B_KEY -> Quad(TextureKind.RUSTED_IRON, 0.88f, 0.58f, 0.34f)
                    ItemId.MOUNTAIN_GATE_KEY -> Quad(TextureKind.GOLD_BRASS, 1.0f, 0.88f, 0.32f)
                    ItemId.MINE_CONTROL_KEY -> Quad(TextureKind.ITEM_CYAN, 0.36f, 0.92f, 1.0f)
                    ItemId.MINE_KEY -> Quad(TextureKind.RUSTED_IRON, 0.92f, 0.66f, 0.44f)
                    ItemId.SAFE_KEY -> Quad(TextureKind.ITEM_GOLD, 1.0f, 0.80f, 0.26f)
                    ItemId.ROAD_KEY -> Quad(TextureKind.SAFE_METAL, 0.92f, 0.94f, 1.0f)
                    ItemId.LAB_SAFE_KEY -> Quad(TextureKind.GHOST_GREEN, 0.32f, 0.96f, 0.62f)
                    ItemId.LOWER_CORRIDOR_KEY -> Quad(TextureKind.GENIE_AURA, 0.42f, 0.84f, 1.0f)
                    ItemId.GENIE_ESCAPE_KEY -> Quad(TextureKind.ITEM_GOLD, 1.0f, 0.94f, 0.42f)
                    ItemId.RECORDS_KEY -> Quad(TextureKind.GOLD_BRASS, 0.94f, 0.72f, 0.36f)
                    ItemId.INTERROGATION_KEY -> Quad(TextureKind.ITEM_RED, 0.96f, 0.36f, 0.28f)
                    ItemId.EVIDENCE_SAFE_KEY -> Quad(TextureKind.ITEM_GOLD, 1.0f, 0.86f, 0.30f)
                    ItemId.GUESTHOUSE_PASS -> Quad(TextureKind.GHOST_GREEN, 0.36f, 0.94f, 0.62f)
                    ItemId.GENERATOR_ROOM_KEY -> Quad(TextureKind.ITEM_CYAN, 0.32f, 0.88f, 1.0f)
                    else -> Quad(TextureKind.GOLD_BRASS, 0.98f, 0.86f, 0.52f)
                }
                setUnlit(true)
                drawSubBox(mat, tex, 0f, 0.026f, 0.01f, 0.038f, 0.030f, 0.24f, r, g, b)
                drawSubCyl(mat, tex, 0f, 0.026f, -0.11f, 0.12f, 0.030f, 0.12f, r, g, b)
                drawSubBox(mat, tex, 0.040f, 0.026f, 0.10f, 0.078f, 0.030f, 0.034f, r, g, b)
                drawSubBox(mat, tex, 0.032f, 0.026f, 0.052f, 0.060f, 0.030f, 0.030f, r, g, b)
                setUnlit(false)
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
     * Renders the first-person delivery parcel carried by the player during the opening story cutscene,
     * bobbing as the courier walks up to the grand manor doors and tumbling downward during the ambush!
     */
    fun drawHeldIntroParcel(
        camX: Float, eyeY: Float, camZ: Float,
        lookX: Float, lookY: Float, lookZ: Float,
        timeSec: Float, stage: Int, dropProgress: Float
    ) {
        val fx = lookX - camX
        val fy = lookY - eyeY
        val fz = lookZ - camZ
        val fLen = kotlin.math.sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(0.001f)
        val nfx = fx / fLen
        val nfy = fy / fLen
        val nfz = fz / fLen
        // Right vector = normalize(cross(forward, up(0,1,0))) = (-nfz, 0, nfx)
        val rLen = kotlin.math.hypot(nfz, nfx).coerceAtLeast(0.001f)
        val nrx = -nfz / rLen
        val nrz = nfx / rLen

        val bobY = if (stage == 2 || stage == 4) sin(timeSec * 6.2f) * 0.020f else if (stage == 3) sin(timeSec * 2.4f) * 0.008f else 0f
        val swayX = if (stage == 2 || stage == 4) cos(timeSec * 3.1f) * 0.014f else 0f
        val dropY = dropProgress * dropProgress * 1.15f
        val dropFwd = dropProgress * 0.55f
        val tiltX = -8f + dropProgress * 68f
        val tiltZ = swayX * 110f + dropProgress * 32f
        val fwdDist = 0.62f + dropFwd
        val downOff = -0.34f + bobY - dropY
        val px = camX + nfx * fwdDist + nrx * (0.04f + swayX)
        val py = eyeY + nfy * fwdDist + downOff
        val pz = camZ + nfz * fwdDist + nrz * (0.04f + swayX)
        val yawDeg = kotlin.math.atan2(nfx, nfz) * (180f / PI.toFloat())

        setSpecPower(0.18f)
        Matrix.setIdentityM(mMat, 0)
        Matrix.translateM(mMat, 0, px, py, pz)
        Matrix.rotateM(mMat, 0, yawDeg + tiltZ * 0.4f, 0f, 1f, 0f)
        Matrix.rotateM(mMat, 0, tiltX, 1f, 0f, 0f)
        Matrix.rotateM(mMat, 0, tiltZ, 0f, 0f, 1f)

        // Beveled kraft delivery parcel wrapped with crimson wax seal & twine
        Matrix.multiplyMM(subMat, 0, mMat, 0, identity, 0)
        Matrix.scaleM(subMat, 0, 0.36f, 0.25f, 0.28f)
        drawCallback(unitBeveledCube, TextureKind.PARCEL_BOX, subMat, 1.0f, 0.94f, 0.84f)

        // Both courier sleeves & hands gripping the parcel box sides firmly until ambushed
        if (dropProgress < 0.35f) {
            for (side in listOf(-1f, 1f)) {
                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, side * 0.195f, -0.02f, -0.02f)
                Matrix.scaleM(tmpMat, 0, 0.085f, 0.078f, 0.115f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(unitBeveledCube, TextureKind.PLAYER_SKIN, subMat, 0.98f, 0.92f, 0.86f)

                Matrix.setIdentityM(tmpMat, 0)
                Matrix.translateM(tmpMat, 0, side * 0.23f, -0.08f, -0.18f)
                Matrix.rotateM(tmpMat, 0, 20f, 1f, 0f, 0f)
                Matrix.scaleM(tmpMat, 0, 0.095f, 0.090f, 0.24f)
                Matrix.multiplyMM(subMat, 0, mMat, 0, tmpMat, 0)
                drawCallback(unitBeveledCube, TextureKind.PLAYER_SLEEVE, subMat, 0.92f, 0.94f, 0.98f)
            }
        }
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

    /**
     * Renders the single stationary PS1-style Skeletal Horse inside Horse Stable Stall #5.
     * Its body, ribcage, spine, pelvis, and 4 bony legs NEVER move from their stall, while
     * its articulated neck, skull, and glowing ice-blue eyes smoothly turn to stare directly
     * at the player whenever the player enters its 14m sight range!
     */
    private var horseNeckYawCurrent = 0f
    private var horseNeckPitchCurrent = 0f

    fun drawSkeletalHorse(playerX: Float, playerZ: Float, playerFloor: Int, timeSec: Float) {
        val dp = ManorMap.DECOR_PROPS.firstOrNull { it.kind == DecorKind.SKELETAL_HORSE } ?: return
        val baseY = ManorMap.floorBaseY(dp.floor)
        val dx = playerX - dp.x
        val dz = playerZ - dp.z
        val dist = kotlin.math.hypot(dx, dz)

        var targetYawRel = 0f
        var targetPitch = 0.06f
        if (playerFloor == dp.floor && dist in 0.4f..14.0f) {
            val worldToPlayer = kotlin.math.atan2(dx, dz)
            var rel = worldToPlayer - dp.yaw
            while (rel > PI.toFloat()) rel -= 2f * PI.toFloat()
            while (rel < -PI.toFloat()) rel += 2f * PI.toFloat()
            targetYawRel = rel.coerceIn(-1.25f, 1.25f)
            targetPitch = ((1.4f - 1.55f) / dist.coerceAtLeast(1.8f)).coerceIn(-0.35f, 0.30f)
        } else {
            targetYawRel = sin(timeSec * 0.45f) * 0.14f
        }
        val dt = if (lastHorseTimeSec < 0f) 0.016f else (timeSec - lastHorseTimeSec).coerceIn(0.001f, 0.05f)
        lastHorseTimeSec = timeSec
        val smooth = 1f - kotlin.math.exp(-dt * 6.5f)
        horseNeckYawCurrent += (targetYawRel - horseNeckYawCurrent) * smooth
        horseNeckPitchCurrent += (targetPitch - horseNeckPitchCurrent) * smooth

        Matrix.setIdentityM(horseRootMat, 0)
        Matrix.translateM(horseRootMat, 0, dp.x, baseY, dp.z)
        Matrix.rotateM(horseRootMat, 0, dp.yaw * (180f / PI.toFloat()), 0f, 1f, 0f)

        setSpecPower(0.32f)
        // Stationary Spine, Sternum & Pelvis (zero allocations!)
        drawSubBeveledBox(horseRootMat, TextureKind.BONE, 0f, 1.28f, -0.05f, 0.18f, 0.16f, 1.44f, 0.90f, 0.88f, 0.80f)
        drawSubBeveledBox(horseRootMat, TextureKind.BONE, 0f, 1.18f, -0.68f, 0.46f, 0.24f, 0.30f, 0.86f, 0.84f, 0.76f)
        drawSubBeveledBox(horseRootMat, TextureKind.BONE, 0f, 1.14f, 0.56f, 0.40f, 0.26f, 0.24f, 0.88f, 0.86f, 0.78f)
        drawSubBox(horseRootMat, TextureKind.BONE, 0f, 0.86f, 0.28f, 0.16f, 0.10f, 0.58f, 0.84f, 0.82f, 0.74f)

        // Subtle eerie phantom ribcage expansion
        val ribBreath = sin(timeSec * 1.4f) * 0.012f
        for (i in 0..4) {
            val rz = 0.48f - i * 0.21f
            val rWidth = (0.26f + (if (i in 1..3) 0.06f else 0f)) + ribBreath
            drawSubBox(horseRootMat, TextureKind.BONE, -rWidth, 1.07f, rz, 0.065f, 0.42f, 0.065f, 0.92f, 0.90f, 0.82f)
            drawSubBox(horseRootMat, TextureKind.BONE, -rWidth * 0.52f, 0.87f, rz, rWidth, 0.055f, 0.06f, 0.82f, 0.80f, 0.72f)
            drawSubBox(horseRootMat, TextureKind.BONE, rWidth, 1.07f, rz, 0.065f, 0.42f, 0.065f, 0.92f, 0.90f, 0.82f)
            drawSubBox(horseRootMat, TextureKind.BONE, rWidth * 0.52f, 0.87f, rz, rWidth, 0.055f, 0.06f, 0.82f, 0.80f, 0.72f)
        }
        // Stationary Tail Bones
        drawSubCyl(horseRootMat, TextureKind.BONE, 0f, 1.08f, -0.90f, 0.08f, 0.34f, 0.08f, 0.84f, 0.82f, 0.74f)
        drawSubCyl(horseRootMat, TextureKind.BONE, 0f, 0.78f, -0.96f, 0.06f, 0.32f, 0.06f, 0.80f, 0.78f, 0.70f)

        // 4 Stationary Bony Legs + Dark Hooves planted firmly on the stable floor
        for (i in 0 until 4) {
            val lx = horseLegsX[i]
            val lz = horseLegsZ[i]
            drawSubCyl(horseRootMat, TextureKind.BONE, lx, 0.82f, lz, 0.085f, 0.56f, 0.085f, 0.88f, 0.86f, 0.78f)
            drawSubBox(horseRootMat, TextureKind.BONE, lx, 0.52f, lz, 0.11f, 0.11f, 0.11f, 0.92f, 0.90f, 0.82f)
            drawSubCyl(horseRootMat, TextureKind.BONE, lx, 0.28f, lz, 0.07f, 0.44f, 0.07f, 0.86f, 0.84f, 0.76f)
            drawSubBox(horseRootMat, TextureKind.RUSTED_IRON, lx, 0.06f, lz + 0.03f, 0.13f, 0.12f, 0.16f, 0.26f, 0.25f, 0.24f)
        }

        // Articulated Neck + Skull + Jaw + Glowing Pale-Ice Eyes that smoothly track the player!
        System.arraycopy(horseRootMat, 0, horseNeckMat, 0, 16)
        Matrix.translateM(horseNeckMat, 0, 0f, 1.30f, 0.64f)
        Matrix.rotateM(horseNeckMat, 0, horseNeckYawCurrent * (180f / PI.toFloat()) * 0.45f, 0f, 1f, 0f)
        drawSubCyl(horseNeckMat, TextureKind.BONE, 0f, 0.28f, 0.14f, 0.16f, 0.58f, 0.18f, 0.90f, 0.88f, 0.80f)

        System.arraycopy(horseNeckMat, 0, horseHeadMat, 0, 16)
        Matrix.translateM(horseHeadMat, 0, 0f, 0.56f, 0.24f)
        Matrix.rotateM(horseHeadMat, 0, horseNeckYawCurrent * (180f / PI.toFloat()) * 0.55f, 0f, 1f, 0f)
        Matrix.rotateM(horseHeadMat, 0, horseNeckPitchCurrent * (180f / PI.toFloat()), 1f, 0f, 0f)

        drawSubBeveledBox(horseHeadMat, TextureKind.BONE, 0f, 0.04f, 0.06f, 0.26f, 0.26f, 0.34f, 0.94f, 0.92f, 0.85f)
        drawSubBeveledBox(horseHeadMat, TextureKind.BONE, 0f, -0.02f, 0.34f, 0.16f, 0.15f, 0.38f, 0.92f, 0.90f, 0.82f)
        drawSubBox(horseHeadMat, TextureKind.BONE, 0f, -0.14f, 0.26f, 0.13f, 0.06f, 0.30f, 0.82f, 0.80f, 0.72f)
        drawSubBox(horseHeadMat, TextureKind.RUSTED_IRON, -0.125f, 0.06f, 0.14f, 0.045f, 0.09f, 0.10f, 0.10f, 0.10f, 0.12f)
        drawSubBox(horseHeadMat, TextureKind.RUSTED_IRON, 0.125f, 0.06f, 0.14f, 0.045f, 0.09f, 0.10f, 0.10f, 0.10f, 0.12f)

        val eyePulse = 0.78f + 0.22f * sin(timeSec * 3.8f)
        setUnlit(true)
        drawSubBox(horseHeadMat, TextureKind.ITEM_CYAN, -0.142f, 0.06f, 0.16f, 0.032f, 0.055f, 0.065f, 0.42f * eyePulse, 0.90f * eyePulse, 1.0f)
        drawSubBox(horseHeadMat, TextureKind.ITEM_CYAN, 0.142f, 0.06f, 0.16f, 0.032f, 0.055f, 0.065f, 0.42f * eyePulse, 0.90f * eyePulse, 1.0f)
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
