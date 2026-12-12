package com.example.game.render

import android.opengl.GLES20
import com.example.game.model.BatSwarm
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.ItemId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cohesive hierarchical 3D character, bat, and first-person hand/item renderer.
 * Convention across every model:
 *   Local forward = -Z, Right = +X, Up = +Y.
 *   Root rotation rotateY(toDegrees(-yaw)) maps local -Z directly to AI forward (sin(yaw), 0, -cos(yaw)).
 */
class CharacterModelRenderer(
    private val drawCallback: (GpuMesh, TextureKind, FloatArray, Float, Float, Float) -> Unit,
    private val setUnlit: (Boolean) -> Unit,
    private val setSpecPower: (Float) -> Unit
) {
    private val stack = MatrixStack(16)

    // Shared eye & facial feature meshes (almond eye, iris, brow, fang) facing -Z
    private lateinit var scleraBoxMesh: GpuMesh
    private lateinit var irisQuadMesh: GpuMesh
    private lateinit var browMesh: GpuMesh
    private lateinit var mouthSlitMesh: GpuMesh
    private lateinit var fangMesh: GpuMesh

    // Authentic Count Orlok / Nosferatu meshes (bald domed skull, tall dark Victorian frock coat & capelet)
    private lateinit var nosCoatMesh: GpuMesh
    private lateinit var nosCapeletMesh: GpuMesh
    private lateinit var nosCollarMesh: GpuMesh
    private lateinit var nosTrimButtonsMesh: GpuMesh
    private lateinit var nosHeadMesh: GpuMesh
    private lateinit var nosSocketMesh: GpuMesh
    private lateinit var nosArmUpperMesh: GpuMesh
    private lateinit var nosArmForeMesh: GpuMesh
    private lateinit var nosClawHandMesh: GpuMesh
    private lateinit var nosLegThighMesh: GpuMesh
    private lateinit var nosLegShinMesh: GpuMesh
    private lateinit var nosBootMesh: GpuMesh

    // Old Servant meshes
    private lateinit var srvCoatMesh: GpuMesh
    private lateinit var srvApronMesh: GpuMesh
    private lateinit var srvHeadMesh: GpuMesh
    private lateinit var srvHairMesh: GpuMesh
    private lateinit var srvArmUpperMesh: GpuMesh
    private lateinit var srvArmForeMesh: GpuMesh
    private lateinit var srvHandMesh: GpuMesh
    private lateinit var srvLegThighMesh: GpuMesh
    private lateinit var srvLegShinMesh: GpuMesh
    private lateinit var srvShoeMesh: GpuMesh
    private lateinit var caneShaftMesh: GpuMesh
    private lateinit var caneHandleMesh: GpuMesh
    private lateinit var lanternCageMesh: GpuMesh
    private lateinit var lanternGlassMesh: GpuMesh

    // Skeleton meshes
    private lateinit var skSpinePelvisMesh: GpuMesh
    private lateinit var skRibcageMesh: GpuMesh
    private lateinit var skSkullMesh: GpuMesh
    private lateinit var skJawMesh: GpuMesh
    private lateinit var skBoneUpperMesh: GpuMesh
    private lateinit var skBoneForeMesh: GpuMesh
    private lateinit var skBoneHandMesh: GpuMesh
    private lateinit var skBoneThighMesh: GpuMesh
    private lateinit var skBoneShinMesh: GpuMesh
    private lateinit var skBoneFootMesh: GpuMesh
    private lateinit var halberdShaftMesh: GpuMesh
    private lateinit var halberdSteelMesh: GpuMesh

    // Bat & First-person Courier Arm/Hand + Tools
    private lateinit var batBodyMesh: GpuMesh
    private lateinit var batWingMesh: GpuMesh
    private lateinit var fpSleeveMesh: GpuMesh
    private lateinit var fpCuffMesh: GpuMesh
    private lateinit var fpLeftHandPalmMesh: GpuMesh
    private lateinit var fpHandPalmMesh: GpuMesh
    private lateinit var fpFingersCurlMesh: GpuMesh
    private lateinit var flashlightBodyMesh: GpuMesh
    private lateinit var flashlightHeadMesh: GpuMesh
    private lateinit var flashlightLensMesh: GpuMesh
    private lateinit var keyMesh: GpuMesh
    private lateinit var fpCrowbarMesh: GpuMesh
    private lateinit var screwHandleMesh: GpuMesh
    private lateinit var screwMetalMesh: GpuMesh
    private lateinit var cutterHandlesMesh: GpuMesh
    private lateinit var cutterJawsMesh: GpuMesh
    private lateinit var leverBarMesh: GpuMesh
    private lateinit var leverGripMesh: GpuMesh
    private lateinit var fuseCapsMesh: GpuMesh
    private lateinit var fuseCoreMesh: GpuMesh
    private lateinit var batteryCellMesh: GpuMesh

    fun buildMeshes() {
        buildFacialMeshes()
        buildNosferatuMeshes()
        buildServantMeshes()
        buildSkeletonMeshes()
        buildBatAndFirstPersonMeshes()
    }

    private fun buildFacialMeshes() {
        // Flattened almond sclera facing -Z (NOT a spherical ball!)
        scleraBoxMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0f, 0f, 0.056f, 0.020f, 0.050f, 0.020f, 0.028f)
        }.build()
        irisQuadMesh = MeshBuilder().apply {
            addBox(0f, 0f, 0f, 0.026f, 0.024f, 0.010f)
        }.build()
        browMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0f, 0f, 0.068f, 0.024f, 0.064f, 0.024f, 0.016f)
        }.build()
        mouthSlitMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0f, 0f, 0.092f, 0.022f, 0.082f, 0.020f, 0.020f)
        }.build()
        fangMesh = MeshBuilder().apply {
            // Iconic razor-sharp downward-pointing front Count Orlok vampire fang (tip at -Y, base at +Y)
            addCylinder(0f, 0f, 0f, 0.002f, 0.0115f, 0.052f, sides = 6)
        }.build()
    }

    private fun buildNosferatuMeshes() {
        // Authentic Count Orlok tall gaunt Victorian double-breasted long frock coat anchored at hip y=0..0.76
        nosCoatMesh = MeshBuilder().apply {
            // Tall slender double-breasted chest tapering to gaunt waist
            addFrustumBox(0f, 0.50f, 0f, 0.34f, 0.22f, 0.54f, 0.28f, 0.48f)
            // Lower cinched waist
            addFrustumBox(0f, 0.16f, 0f, 0.38f, 0.24f, 0.34f, 0.22f, 0.28f)
            // Long sweeping gothic frock coat tails (flared rear + side panels, open at front -Z for striding legs)
            addFrustumBox(0f, -0.30f, 0.11f, 0.52f, 0.11f, 0.38f, 0.10f, 0.64f)
            addFrustumBox(-0.20f, -0.28f, -0.02f, 0.12f, 0.24f, 0.09f, 0.22f, 0.60f)
            addFrustumBox(0.20f, -0.28f, -0.02f, 0.12f, 0.24f, 0.09f, 0.22f, 0.60f)
            // High sharp tailored Victorian shoulders
            addSphere(-0.27f, 0.70f, 0f, 0.105f, 0.095f, 0.115f, stacks = 6, slices = 10)
            addSphere(0.27f, 0.70f, 0f, 0.105f, 0.095f, 0.115f, stacks = 6, slices = 10)
            // Gaunt elongated pale/shadowed neck column rising seamlessly to skull
            addCylinder(0f, 0.80f, -0.01f, 0.072f, 0.066f, 0.17f, sides = 10)
        }.build()

        // Layered Victorian gothic shoulder capelet / mantle draped over upper shoulders & back
        nosCapeletMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.62f, 0.04f, 0.64f, 0.32f, 0.50f, 0.26f, 0.22f, topZOffset = -0.02f)
            // Front angled coat lapels framing chest (-Z)
            addFrustumBox(-0.10f, 0.55f, -0.145f, 0.09f, 0.035f, 0.13f, 0.040f, 0.34f)
            addFrustumBox(0.10f, 0.55f, -0.145f, 0.09f, 0.035f, 0.13f, 0.040f, 0.34f)
            // Heavy draped back mantle tail
            addFrustumBox(0f, 0.36f, 0.17f, 0.54f, 0.06f, 0.44f, 0.05f, 0.46f)
        }.build()

        // Dramatic tall upturned dark charcoal Victorian collar framing his gaunt bald skull
        nosCollarMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.89f, 0.12f, 0.36f, 0.06f, 0.48f, 0.06f, 0.34f, topZOffset = 0.05f)
            addFrustumBox(-0.17f, 0.86f, 0.01f, 0.055f, 0.20f, 0.055f, 0.26f, 0.30f)
            addFrustumBox(0.17f, 0.86f, 0.01f, 0.055f, 0.20f, 0.055f, 0.26f, 0.30f)
        }.build()

        // Antique tarnished brass/silver double-breasted coat buttons, collar clasp, & waist belt buckle
        nosTrimButtonsMesh = MeshBuilder().apply {
            for (row in 0..3) {
                val by = 0.62f - row * 0.115f
                addSphere(-0.075f, by, -0.158f, 0.018f, 0.018f, 0.014f, stacks = 4, slices = 6)
                addSphere(0.075f, by, -0.158f, 0.018f, 0.018f, 0.014f, stacks = 4, slices = 6)
            }
            // Ornate Gothic throat clasp & cinched belt buckle
            addBox(0f, 0.72f, -0.155f, 0.11f, 0.038f, 0.025f)
            addBox(0f, 0.11f, -0.132f, 0.095f, 0.065f, 0.032f)
        }.build()

        // Completely BALD Count Orlok sculpted skull with gaunt cheeks, hooked nose, and large pointed bat-like ears!
        nosHeadMesh = MeshBuilder().apply {
            addSculptedHeadMesh(width = 0.24f, height = 0.35f, depth = 0.26f, pointedEars = true)
        }.build()

        // Deep shadowed dark orbital rings around eyes + sunken cheek hollows (classic 1922 Nosferatu look)
        nosSocketMesh = MeshBuilder().apply {
            addSphere(-0.055f, 0.165f, -0.112f, 0.042f, 0.030f, 0.022f, stacks = 5, slices = 8)
            addSphere(0.055f, 0.165f, -0.112f, 0.042f, 0.030f, 0.022f, stacks = 5, slices = 8)
            // Subtle gaunt cheek shadow hollows
            addBox(-0.088f, 0.105f, -0.072f, 0.028f, 0.048f, 0.042f)
            addBox(0.088f, 0.105f, -0.072f, 0.028f, 0.048f, 0.042f)
        }.build()

        nosArmUpperMesh = MeshBuilder().apply { addAnchoredLimb(0.38f, 0.068f, 0.054f, 10) }.build()
        nosArmForeMesh = MeshBuilder().apply {
            addAnchoredLimb(0.37f, 0.052f, 0.042f, 10)
            // Tailored flared dark cuff at wrist
            addCylinder(0f, -0.34f, 0f, 0.056f, 0.046f, 0.07f, sides = 10)
        }.build()
        nosClawHandMesh = MeshBuilder().apply {
            // Elongated gaunt corpse-pale palm extending 0..-0.11 + 4 famously long bony curved Nosferatu talons!
            addFrustumBox(0f, -0.055f, 0f, 0.068f, 0.038f, 0.074f, 0.044f, 0.115f)
            for (c in -1..2) {
                val fx = -0.026f + c * 0.0175f
                val fLen = if (c == 0 || c == 1) 0.175f else 0.145f
                addCylinder(fx, -0.165f, -0.022f, 0.002f, 0.0095f, fLen, sides = 6)
            }
            // Long curved thumb claw
            addCylinder(-0.042f, -0.095f, -0.028f, 0.002f, 0.010f, 0.095f, sides = 6)
        }.build()

        nosLegThighMesh = MeshBuilder().apply { addAnchoredLimb(0.43f, 0.086f, 0.068f, 10) }.build()
        nosLegShinMesh = MeshBuilder().apply { addAnchoredLimb(0.41f, 0.066f, 0.052f, 10) }.build()
        nosBootMesh = MeshBuilder().apply {
            // Tall Victorian leather boot extending forward toward -Z
            addCylinder(0f, -0.04f, 0f, 0.056f, 0.054f, 0.09f, sides = 10)
            addFrustumBox(0f, -0.085f, -0.058f, 0.102f, 0.23f, 0.082f, 0.165f, 0.08f, topZOffset = 0.02f)
        }.build()
    }

    private fun buildServantMeshes() {
        // Slightly hunched elderly butler coat anchored at waist y=0 up to y=0.66
        srvCoatMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.44f, 0f, 0.36f, 0.25f, 0.48f, 0.28f, 0.38f, topZOffset = -0.04f)
            addFrustumBox(0f, 0.15f, 0.01f, 0.38f, 0.26f, 0.36f, 0.25f, 0.26f)
            // Hunched upper back bump
            addSphere(0f, 0.52f, 0.09f, 0.18f, 0.14f, 0.11f, stacks = 5, slices = 8)
            addSphere(-0.23f, 0.59f, -0.03f, 0.088f, 0.08f, 0.09f, stacks = 5, slices = 8)
            addSphere(0.23f, 0.59f, -0.03f, 0.088f, 0.08f, 0.09f, stacks = 5, slices = 8)
            addCylinder(0f, 0.69f, -0.06f, 0.078f, 0.072f, 0.12f, sides = 10)
        }.build()

        srvApronMesh = MeshBuilder().apply {
            // Stained butler apron hanging cleanly at front (-Z) down past hips + white shirt collar
            addFrustumBox(0f, 0.04f, -0.145f, 0.34f, 0.045f, 0.28f, 0.045f, 0.64f)
            addFrustumBox(0f, 0.61f, -0.11f, 0.14f, 0.04f, 0.16f, 0.05f, 0.12f)
        }.build()

        srvHeadMesh = MeshBuilder().apply {
            addSculptedHeadMesh(width = 0.23f, height = 0.29f, depth = 0.24f, pointedEars = false)
        }.build()

        srvHairMesh = MeshBuilder().apply {
            // Thinning silver hair around temples & back crown (leaving pale forehead exposed)
            addFrustumBox(-0.115f, 0.20f, 0.02f, 0.035f, 0.15f, 0.03f, 0.14f, 0.12f)
            addFrustumBox(0.115f, 0.20f, 0.02f, 0.035f, 0.15f, 0.03f, 0.14f, 0.12f)
            addFrustumBox(0f, 0.21f, 0.10f, 0.23f, 0.09f, 0.20f, 0.08f, 0.14f)
            // Bushy white mustache below nose (-Z)
            addFrustumBox(0f, 0.085f, -0.125f, 0.105f, 0.032f, 0.085f, 0.028f, 0.035f)
        }.build()

        srvArmUpperMesh = MeshBuilder().apply { addAnchoredLimb(0.31f, 0.066f, 0.054f, 10) }.build()
        srvArmForeMesh = MeshBuilder().apply { addAnchoredLimb(0.30f, 0.052f, 0.042f, 10) }.build()
        srvHandMesh = MeshBuilder().apply {
            addFrustumBox(0f, -0.045f, 0f, 0.065f, 0.040f, 0.068f, 0.044f, 0.095f)
            addFrustumBox(0f, -0.105f, -0.012f, 0.058f, 0.035f, 0.064f, 0.038f, 0.045f)
        }.build()

        srvLegThighMesh = MeshBuilder().apply { addAnchoredLimb(0.38f, 0.082f, 0.065f, 10) }.build()
        srvLegShinMesh = MeshBuilder().apply { addAnchoredLimb(0.36f, 0.062f, 0.048f, 10) }.build()
        srvShoeMesh = MeshBuilder().apply {
            addFrustumBox(0f, -0.055f, -0.045f, 0.098f, 0.20f, 0.082f, 0.14f, 0.075f, topZOffset = 0.02f)
        }.build()

        caneShaftMesh = MeshBuilder().apply {
            // Anchored at top grip y=0 extending down 0.88m
            addCylinder(0f, -0.44f, 0f, 0.018f, 0.024f, 0.88f, sides = 8)
        }.build()
        caneHandleMesh = MeshBuilder().apply {
            addBox(0f, 0.01f, -0.02f, 0.042f, 0.040f, 0.13f)
        }.build()

        lanternCageMesh = MeshBuilder().apply {
            // Hanging bail + cap + base anchored at hook y=0 down to y=-0.34
            addCylinder(0f, -0.04f, 0f, 0.010f, 0.010f, 0.08f, sides = 6)
            addCylinder(0f, -0.10f, 0f, 0.10f, 0.03f, 0.07f, sides = 8)
            addBox(0f, -0.32f, 0f, 0.17f, 0.035f, 0.17f)
            for (cx in listOf(-0.065f, 0.065f)) {
                for (cz in listOf(-0.065f, 0.065f)) {
                    addBox(cx, -0.21f, cz, 0.018f, 0.19f, 0.018f)
                }
            }
        }.build()
        lanternGlassMesh = MeshBuilder().apply {
            addCylinder(0f, -0.21f, 0f, 0.058f, 0.062f, 0.17f, sides = 8)
        }.build()
    }

    private fun buildSkeletonMeshes() {
        // Unified vertebral column + iliac pelvis + collarbones (ONE continuous skeleton frame!)
        skSpinePelvisMesh = MeshBuilder().apply {
            // Lumbar & thoracic spine column (y=0 to y=0.72)
            addCylinder(0f, 0.36f, 0.06f, 0.040f, 0.036f, 0.72f, sides = 8)
            // Pelvis hip crest & sacrum
            addFrustumBox(0f, 0.02f, 0f, 0.24f, 0.14f, 0.34f, 0.17f, 0.14f)
            // Collarbones (clavicles) connecting sternum to shoulder sockets
            addBox(0f, 0.62f, -0.02f, 0.44f, 0.042f, 0.045f)
            // Shoulder blades (scapulae)
            addBox(-0.11f, 0.56f, 0.08f, 0.11f, 0.15f, 0.035f)
            addBox(0.11f, 0.56f, 0.08f, 0.11f, 0.15f, 0.035f)
        }.build()

        // Anatomical curved ribcage: sternum + 4 pairs of wraparound ribs connecting spine (+Z) to sternum (-Z)
        skRibcageMesh = MeshBuilder().apply {
            // Central sternum breastbone (-Z)
            addFrustumBox(0f, 0.48f, -0.105f, 0.055f, 0.03f, 0.075f, 0.035f, 0.28f)
            for (r in 0..3) {
                val ry = 0.59f - r * 0.068f
                val rw = 0.165f - r * 0.012f
                // Left & right lateral rib curves connecting spine (z=0.06) to front (z=-0.10)
                addBox(-rw, ry, -0.015f, 0.032f, 0.028f, 0.17f)
                addBox(rw, ry, -0.015f, 0.032f, 0.028f, 0.17f)
                addBox(-rw * 0.55f, ry, -0.095f, rw * 0.92f, 0.028f, 0.028f)
                addBox(rw * 0.55f, ry, -0.095f, rw * 0.92f, 0.028f, 0.028f)
                addBox(-rw * 0.55f, ry, 0.065f, rw * 0.92f, 0.028f, 0.028f)
                addBox(rw * 0.55f, ry, 0.065f, rw * 0.92f, 0.028f, 0.028f)
            }
        }.build()

        skSkullMesh = MeshBuilder().apply {
            addSculptedHeadMesh(width = 0.22f, height = 0.26f, depth = 0.24f, pointedEars = false)
            // Upper teeth arch protruding cleanly at -Z below nose
            addBox(0f, 0.055f, -0.115f, 0.095f, 0.025f, 0.022f)
        }.build()

        skJawMesh = MeshBuilder().apply {
            // Lower mandible + chin + lower teeth anchored at TMJ hinge (y=0, z=0) extending forward (-Z)
            addFrustumBox(0f, -0.045f, -0.065f, 0.09f, 0.12f, 0.13f, 0.14f, 0.055f)
            addBox(0f, -0.012f, -0.115f, 0.088f, 0.024f, 0.022f)
        }.build()

        skBoneUpperMesh = MeshBuilder().apply { addAnchoredLimb(0.32f, 0.038f, 0.030f, 8) }.build()
        skBoneForeMesh = MeshBuilder().apply { addAnchoredLimb(0.30f, 0.030f, 0.024f, 8) }.build()
        skBoneHandMesh = MeshBuilder().apply {
            addBox(0f, -0.045f, 0f, 0.055f, 0.085f, 0.032f)
        }.build()

        skBoneThighMesh = MeshBuilder().apply { addAnchoredLimb(0.41f, 0.046f, 0.036f, 8) }.build()
        skBoneShinMesh = MeshBuilder().apply { addAnchoredLimb(0.39f, 0.035f, 0.028f, 8) }.build()
        skBoneFootMesh = MeshBuilder().apply {
            addFrustumBox(0f, -0.035f, -0.048f, 0.085f, 0.18f, 0.065f, 0.13f, 0.05f, topZOffset = 0.02f)
        }.build()

        halberdShaftMesh = MeshBuilder().apply {
            // Long polearm held vertically inside skeleton's right hand (y=-0.65..+1.15)
            addCylinder(0f, 0.25f, 0f, 0.022f, 0.022f, 1.80f, sides = 8)
        }.build()
        halberdSteelMesh = MeshBuilder().apply {
            // Crescent axe blade facing forward (-Z!) + top spear spike
            addFrustumBox(0f, 1.05f, -0.11f, 0.026f, 0.18f, 0.020f, 0.24f, 0.28f)
            addCylinder(0f, 1.28f, 0f, 0.036f, 0.003f, 0.28f, sides = 6)
            addBox(0f, 1.05f, 0.06f, 0.022f, 0.045f, 0.09f)
        }.build()
    }

    private fun buildBatAndFirstPersonMeshes() {
        batBodyMesh = MeshBuilder().apply {
            addSphere(0f, 0f, 0f, 0.07f, 0.065f, 0.11f, stacks = 5, slices = 8)
            addCylinder(-0.04f, 0.07f, -0.05f, 0.02f, 0.003f, 0.06f, sides = 5)
            addCylinder(0.04f, 0.07f, -0.05f, 0.02f, 0.003f, 0.06f, sides = 5)
        }.build()
        batWingMesh = MeshBuilder().apply {
            // Anchored at wing root x=0 extending along +X (mirror via rotateY or scale)
            addBox(0.16f, 0f, 0f, 0.30f, 0.015f, 0.14f)
            addBox(0.32f, -0.01f, 0.02f, 0.14f, 0.012f, 0.09f)
        }.build()

        // First-person Courier Forearm (anchored at wrist y=0, z=0 extending back toward +Z)
        fpSleeveMesh = MeshBuilder().apply {
            addFrustumBox(0f, -0.022f, 0.19f, 0.092f, 0.34f, 0.082f, 0.34f, 0.084f)
            addFrustumBox(0f, -0.018f, 0.20f, 0.098f, 0.30f, 0.090f, 0.30f, 0.068f)
        }.build()
        fpCuffMesh = MeshBuilder().apply {
            addFrustumBox(0f, -0.010f, 0.025f, 0.082f, 0.048f, 0.078f, 0.048f, 0.072f)
        }.build()
        // Anatomical LEFT hand palm (thumb points inward +X)
        fpLeftHandPalmMesh = MeshBuilder().apply {
            addFrustumBox(0f, -0.005f, -0.045f, 0.074f, 0.092f, 0.070f, 0.086f, 0.036f)
            addFrustumBox(0.038f, 0.008f, -0.042f, 0.024f, 0.048f, 0.020f, 0.042f, 0.024f)
            addFrustumBox(0.034f, 0.018f, -0.072f, 0.020f, 0.038f, 0.016f, 0.034f, 0.020f)
        }.build()
        // Sculpted natural RIGHT hand palm + thumb anchored at wrist (0,0,0), pointing toward -Z
        fpHandPalmMesh = MeshBuilder().apply {
            // Dorsal palm metacarpal box
            addFrustumBox(0f, -0.005f, -0.045f, 0.074f, 0.092f, 0.070f, 0.086f, 0.036f)
            // Thumb wrapping gently inward (-X)
            addFrustumBox(-0.038f, 0.008f, -0.042f, 0.024f, 0.048f, 0.020f, 0.042f, 0.024f)
            addFrustumBox(-0.034f, 0.018f, -0.072f, 0.020f, 0.038f, 0.016f, 0.034f, 0.020f)
        }.build()
        fpFingersCurlMesh = MeshBuilder().apply {
            // 4 articulated curled fingers (index, middle, ring, pinky) gripping tools/flashlight
            for (f in 0..3) {
                val fx = -0.024f + f * 0.017f
                val fLen = 0.046f - (if (f == 3) 0.010f else 0f)
                addFrustumBox(fx, 0.004f, -0.095f, 0.015f, 0.026f, 0.014f, 0.022f, 0.022f)
                addFrustumBox(fx, -0.018f, -0.105f, 0.014f, 0.022f, 0.013f, 0.020f, fLen)
            }
        }.build()

        // First-person tools (oriented forward toward -Z out of the hand grip!)
        flashlightBodyMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.015f, -0.07f, 0.048f, 0.22f, 0.046f, 0.22f, 0.048f)
        }.build()
        flashlightHeadMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.015f, -0.20f, 0.078f, 0.065f, 0.078f, 0.065f, 0.078f)
        }.build()
        flashlightLensMesh = MeshBuilder().apply {
            addBox(0f, 0.015f, -0.234f, 0.058f, 0.058f, 0.014f)
        }.build()

        keyMesh = MeshBuilder().apply {
            // Ornate Victorian key pointing forward along -Z
            addFrustumBox(0f, 0.025f, -0.03f, 0.052f, 0.052f, 0.048f, 0.048f, 0.018f)
            addBox(0f, 0.025f, -0.115f, 0.016f, 0.014f, 0.14f)
            addBox(0.016f, 0.016f, -0.165f, 0.026f, 0.026f, 0.016f)
            addBox(0.014f, 0.018f, -0.140f, 0.020f, 0.020f, 0.014f)
        }.build()

        fpCrowbarMesh = MeshBuilder().apply {
            // Heavy forged crowbar pointing forward along -Z out of right hand grip
            addBox(0f, 0.022f, -0.13f, 0.022f, 0.022f, 0.28f)
            addFrustumBox(0f, 0.038f, -0.27f, 0.024f, 0.024f, 0.038f, 0.058f, 0.052f, topZOffset = -0.025f)
            addBox(0f, 0.016f, 0.01f, 0.028f, 0.024f, 0.05f)
        }.build()

        screwHandleMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.020f, -0.04f, 0.038f, 0.11f, 0.034f, 0.11f, 0.038f)
        }.build()
        screwMetalMesh = MeshBuilder().apply {
            addBox(0f, 0.020f, -0.155f, 0.012f, 0.012f, 0.14f)
            addBox(0f, 0.020f, -0.225f, 0.022f, 0.008f, 0.022f)
        }.build()

        cutterHandlesMesh = MeshBuilder().apply {
            addBox(-0.014f, 0.016f, -0.05f, 0.018f, 0.020f, 0.13f)
            addBox(0.014f, 0.016f, -0.05f, 0.018f, 0.020f, 0.13f)
        }.build()
        cutterJawsMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.018f, -0.14f, 0.048f, 0.068f, 0.018f, 0.068f, 0.022f)
        }.build()

        leverBarMesh = MeshBuilder().apply {
            addBox(0f, 0.024f, -0.14f, 0.024f, 0.024f, 0.28f)
        }.build()
        leverGripMesh = MeshBuilder().apply {
            addFrustumBox(0f, 0.024f, -0.26f, 0.042f, 0.085f, 0.038f, 0.085f, 0.042f)
        }.build()

        fuseCapsMesh = MeshBuilder().apply {
            addBox(0f, 0.022f, -0.04f, 0.036f, 0.036f, 0.024f)
            addBox(0f, 0.022f, -0.12f, 0.036f, 0.036f, 0.024f)
        }.build()
        fuseCoreMesh = MeshBuilder().apply {
            addBox(0f, 0.022f, -0.08f, 0.030f, 0.030f, 0.062f)
        }.build()

        batteryCellMesh = MeshBuilder().apply {
            addBox(0f, 0.022f, -0.075f, 0.044f, 0.044f, 0.095f)
        }.build()
    }

    fun drawEnemy(enemy: EnemyEntity, timeSec: Float) {
        val isStunned = enemy.aiState == EnemyAiState.STUNNED
        val walkAmp = when (enemy.aiState) {
            EnemyAiState.CHASE -> 34f
            EnemyAiState.DETECTED -> 10f
            EnemyAiState.STUNNED -> 8f
            else -> 24f
        }
        val stride = sin(enemy.animPhase)
        val strideCos = cos(enemy.animPhase)
        val hipBob = if (isStunned) 0f else abs(stride) * 0.045f
        val yawDeg = Math.toDegrees(-enemy.yaw.toDouble()).toFloat()
        val headTurnDeg = Math.toDegrees(-enemy.headYaw.toDouble()).toFloat()

        // Subtle eerie breathing
        val breath = sin(timeSec * 2.4f + enemy.x) * 0.012f

        stack.loadIdentity()
        if (isStunned) {
            // Grounded knocked-down pose: shoved enemy lies slumped on their back struggling on the floor
            val struggleRoll = sin(timeSec * 7.5f + enemy.x) * 8.5f
            stack.translate(enemy.x, 0.24f, enemy.z)
            stack.rotateY(yawDeg)
            stack.rotateZ(struggleRoll)
            stack.rotateX(82f)
            stack.translate(0f, -0.68f, 0f)
        } else {
            stack.translate(enemy.x, hipBob, enemy.z)
            stack.rotateY(yawDeg)
        }

        when (enemy.type) {
            EnemyType.NOSFERATU -> drawNosferatuRig(enemy, stride, strideCos, walkAmp, headTurnDeg, breath, timeSec)
            EnemyType.OLD_SERVANT -> drawServantRig(enemy, stride, strideCos, walkAmp, headTurnDeg, breath, timeSec)
            EnemyType.SKELETON -> drawSkeletonRig(enemy, stride, strideCos, walkAmp, headTurnDeg, timeSec)
        }
    }

    private fun drawNosferatuRig(
        enemy: EnemyEntity,
        stride: Float,
        strideCos: Float,
        walkAmp: Float,
        headTurnDeg: Float,
        breath: Float,
        timeSec: Float
    ) {
        val isChasing = enemy.aiState == EnemyAiState.CHASE
        val isDetected = enemy.aiState == EnemyAiState.DETECTED
        val isSearching = enemy.aiState == EnemyAiState.SEARCHING || enemy.aiState == EnemyAiState.HEARD_SOUND
        // Predatory forward stalk lean characteristic of Count Orlok
        val torsoLean = when {
            isChasing -> -20f + sin(timeSec * 6.5f) * 2.8f
            isDetected -> -12f
            isSearching -> -9f
            else -> -6f
        }
        val torsoTwist = stride * (if (isChasing) 8.5f else 5.5f)
        val shoulderRoll = if (isChasing) strideCos * 5.5f else strideCos * 1.8f

        // Hips at y = 0.86m (tall looming Count Orlok stature)
        stack.push()
        stack.translate(0f, 0.86f, 0f)

        // Left & Right Legs anchored at hips (x = +/-0.125)
        for (side in listOf(-1f, 1f)) {
            val thighSwing = stride * walkAmp * (-side)
            val kneeFlex = (-abs(strideCos) * 28f - 8f).coerceAtMost(0f) // negative = natural backward knee bend
            stack.push()
            stack.translate(side * 0.125f, 0f, 0f)
            stack.rotateX(thighSwing)
            draw(nosLegThighMesh, TextureKind.VAMPIRE_COAT, 0.86f, 0.86f, 0.90f)
            stack.translate(0f, -0.43f, 0f)
            stack.rotateX(kneeFlex)
            draw(nosLegShinMesh, TextureKind.VAMPIRE_COAT, 0.84f, 0.84f, 0.88f)
            stack.translate(0f, -0.41f, 0f)
            stack.rotateX(-thighSwing * 0.35f)
            draw(nosBootMesh, TextureKind.VAMPIRE_COAT, 0.62f, 0.60f, 0.62f)
            stack.pop()
        }

        // Upper Torso + Dark Victorian Frock Coat + Layered Capelet + High Upturned Collar + Tarnished Buttons
        stack.push()
        stack.rotateY(torsoTwist)
        stack.rotateZ(shoulderRoll)
        stack.rotateX(torsoLean)
        stack.translate(0f, breath, 0f)
        draw(nosCoatMesh, TextureKind.VAMPIRE_COAT, 1.0f, 1.0f, 1.04f)
        draw(nosCapeletMesh, TextureKind.VAMPIRE_COAT, 0.84f, 0.85f, 0.90f)
        draw(nosCollarMesh, TextureKind.VAMPIRE_COAT, 0.78f, 0.80f, 0.86f)
        setSpecPower(0.75f)
        draw(nosTrimButtonsMesh, TextureKind.GOLD_BRASS, 0.92f, 0.90f, 0.82f)
        setSpecPower(0.25f)

        // Completely BALD Count Orlok Head & Neck Pivot at y = 0.83f
        stack.push()
        stack.translate(0f, 0.83f, -0.01f)
        stack.rotateX(-torsoLean * 0.68f + (if (isChasing) -7f else 0f))
        stack.rotateY(headTurnDeg)
        // Corpse-ash greenish-pale parchment skin tone (authentic Nosferatu)
        draw(nosHeadMesh, TextureKind.VAMPIRE_SKIN, 1.02f, 1.04f, 1.00f)
        // Shadowed sunken eye sockets & hollow cheekbones
        draw(nosSocketMesh, TextureKind.VAMPIRE_HAIR, 0.62f, 0.62f, 0.66f)
        drawDetailedEyesAndMouth(
            eyeY = 0.165f,
            eyeZ = -0.124f,
            eyeSpacing = 0.055f,
            irisKind = TextureKind.EYE_CRIMSON,
            browKind = TextureKind.VAMPIRE_HAIR,
            angryFactor = 0.65f + enemy.alertLevel * 0.35f,
            hasFangs = true,
            mouthY = 0.068f,
            mouthZ = -0.118f,
            eyeGlow = isChasing || isDetected
        )
        stack.pop()

        // Left & Right Gaunt Arms + Long Curved Nosferatu Claws from shoulders (+/-0.28, 0.69, 0)
        for (side in listOf(-1f, 1f)) {
            val baseReach = when {
                isChasing -> 72f + sin(timeSec * 9.5f + side * 1.4f) * 15f
                isDetected -> 44f
                isSearching -> 26f + sin(timeSec * 3.8f + side) * 7f
                else -> 16f
            }
            val swing = stride * (walkAmp * 0.82f) * side + baseReach
            val elbow = if (isChasing) 42f + cos(timeSec * 9.5f + side) * 11f else 28f
            stack.push()
            stack.translate(side * 0.28f, 0.69f, 0f)
            stack.rotateZ(side * (if (isChasing) 11f else 5f))
            stack.rotateX(swing)
            draw(nosArmUpperMesh, TextureKind.VAMPIRE_COAT)
            stack.translate(0f, -0.38f, 0f)
            stack.rotateX(elbow)
            draw(nosArmForeMesh, TextureKind.VAMPIRE_COAT)
            stack.translate(0f, -0.37f, 0f)
            // Subtle predatory claw twitch
            stack.rotateX(sin(timeSec * 5.2f + side * 2f) * (if (isChasing) 14f else 5f))
            draw(nosClawHandMesh, TextureKind.VAMPIRE_SKIN, 1.02f, 1.04f, 1.00f)
            stack.pop()
        }

        stack.pop() // torso
        stack.pop() // hip
    }

    private fun drawServantRig(
        enemy: EnemyEntity,
        stride: Float,
        strideCos: Float,
        walkAmp: Float,
        headTurnDeg: Float,
        breath: Float,
        timeSec: Float
    ) {
        val isAlert = enemy.aiState == EnemyAiState.CHASE || enemy.aiState == EnemyAiState.DETECTED
        val limpDip = (sin(enemy.animPhase).coerceAtLeast(0f)) * 0.035f
        val torsoLean = if (isAlert) -22f else -14f
        val torsoTwist = stride * 4.5f

        stack.push()
        stack.translate(0f, 0.76f - limpDip, 0f)

        // Legs
        for (side in listOf(-1f, 1f)) {
            val thighSwing = stride * (walkAmp * 0.80f) * (-side)
            val kneeFlex = (-abs(strideCos) * 24f - 10f).coerceAtMost(0f)
            stack.push()
            stack.translate(side * 0.11f, 0f, 0f)
            stack.rotateX(thighSwing)
            draw(srvLegThighMesh, TextureKind.SERVANT_GARB, 0.85f, 0.85f, 0.85f)
            stack.translate(0f, -0.38f, 0f)
            stack.rotateX(kneeFlex)
            draw(srvLegShinMesh, TextureKind.SERVANT_GARB, 0.85f, 0.85f, 0.85f)
            stack.translate(0f, -0.36f, 0f)
            stack.rotateX(-thighSwing * 0.3f)
            draw(srvShoeMesh, TextureKind.VAMPIRE_COAT, 0.8f, 0.75f, 0.72f)
            stack.pop()
        }

        // Torso + Butler Coat + Stained Apron
        stack.push()
        stack.rotateY(torsoTwist)
        stack.rotateX(torsoLean)
        stack.translate(0f, breath, 0f)
        draw(srvCoatMesh, TextureKind.SERVANT_GARB)
        draw(srvApronMesh, TextureKind.FABRIC_LINEN, 0.92f, 0.90f, 0.85f)

        // Head at top of hunched neck
        stack.push()
        stack.translate(0f, 0.72f, -0.07f)
        stack.rotateX(-torsoLean * 0.75f)
        stack.rotateY(headTurnDeg)
        draw(srvHeadMesh, TextureKind.SERVANT_SKIN, 1f, 1f, 1f)
        draw(srvHairMesh, TextureKind.SERVANT_HAIR, 1f, 1f, 1f)
        drawDetailedEyesAndMouth(
            eyeY = 0.145f,
            eyeZ = -0.112f,
            eyeSpacing = 0.052f,
            irisKind = TextureKind.EYE_AMBER,
            browKind = TextureKind.SERVANT_HAIR,
            angryFactor = 0.35f + enemy.alertLevel * 0.55f,
            hasFangs = false,
            mouthY = 0.055f,
            mouthZ = -0.108f,
            eyeGlow = isAlert
        )
        stack.pop()

        // Left Arm (holds glowing swinging iron lantern!)
        stack.push()
        stack.translate(-0.24f, 0.58f, -0.03f)
        stack.rotateX(if (isAlert) 56f else 28f + stride * 14f)
        draw(srvArmUpperMesh, TextureKind.SERVANT_GARB)
        stack.translate(0f, -0.31f, 0f)
        stack.rotateX(if (isAlert) 48f else 36f)
        draw(srvArmForeMesh, TextureKind.SERVANT_GARB)
        stack.translate(0f, -0.30f, 0f)
        draw(srvHandMesh, TextureKind.SERVANT_SKIN)
        // Lantern hangs vertically downward cleanly in hand
        stack.translate(0f, -0.09f, -0.02f)
        stack.rotateX(-(if (isAlert) 75f else 54f) + sin(timeSec * 4.5f) * 8f)
        draw(lanternCageMesh, TextureKind.RUSTED_IRON)
        setUnlit(true)
        val glowPulse = 1.15f + sin(timeSec * 14f) * 0.14f
        draw(lanternGlassMesh, TextureKind.TORCH_FLAME, glowPulse, glowPulse * 0.92f, 0.58f)
        setUnlit(false)
        stack.pop()

        // Right Arm (grips brass-headed mahogany cane!)
        stack.push()
        stack.translate(0.24f, 0.58f, -0.03f)
        stack.rotateX(if (isAlert) 42f - stride * 20f else 18f - stride * 18f)
        draw(srvArmUpperMesh, TextureKind.SERVANT_GARB)
        stack.translate(0f, -0.31f, 0f)
        stack.rotateX(28f)
        draw(srvArmForeMesh, TextureKind.SERVANT_GARB)
        stack.translate(0f, -0.30f, 0f)
        draw(srvHandMesh, TextureKind.SERVANT_SKIN)
        stack.translate(0f, -0.07f, -0.02f)
        stack.rotateX(-36f)
        setSpecPower(0.65f)
        draw(caneHandleMesh, TextureKind.GOLD_BRASS, 1.2f, 1.2f, 1.0f)
        setSpecPower(0.25f)
        draw(caneShaftMesh, TextureKind.DARK_WOOD)
        stack.pop()

        stack.pop() // torso
        stack.pop() // hip
    }

    private fun drawSkeletonRig(
        enemy: EnemyEntity,
        stride: Float,
        strideCos: Float,
        walkAmp: Float,
        headTurnDeg: Float,
        timeSec: Float
    ) {
        val isAlert = enemy.aiState == EnemyAiState.CHASE || enemy.aiState == EnemyAiState.DETECTED
        val jawSnap = if (isAlert) abs(sin(timeSec * 12f)) * 18f else 4f
        val torsoTwist = stride * 6.5f
        val torsoLean = if (isAlert) -12f else -3f

        stack.push()
        stack.translate(0f, 0.80f, 0f)

        // Bone Legs
        for (side in listOf(-1f, 1f)) {
            val thighSwing = stride * walkAmp * (-side)
            val kneeFlex = (-abs(strideCos) * 28f - 8f).coerceAtMost(0f)
            stack.push()
            stack.translate(side * 0.105f, 0f, 0f)
            stack.rotateX(thighSwing)
            draw(skBoneThighMesh, TextureKind.BONE)
            stack.translate(0f, -0.41f, 0f)
            stack.rotateX(kneeFlex)
            draw(skBoneShinMesh, TextureKind.BONE)
            stack.translate(0f, -0.39f, 0f)
            stack.rotateX(-thighSwing * 0.35f)
            draw(skBoneFootMesh, TextureKind.BONE)
            stack.pop()
        }

        // Connected Spine + Ribcage + Pelvis
        stack.push()
        stack.rotateY(torsoTwist)
        stack.rotateX(torsoLean)
        draw(skSpinePelvisMesh, TextureKind.BONE)
        draw(skRibcageMesh, TextureKind.BONE)

        // Skull + Hinged Jaw + Deep Eye Sockets + Glowing Pinpoint Embers
        stack.push()
        stack.translate(0f, 0.72f, 0.02f)
        stack.rotateX(-torsoLean * 0.5f)
        stack.rotateY(headTurnDeg)
        draw(skSkullMesh, TextureKind.BONE)
        // Hollow eye sockets
        drawDetailedEyesAndMouth(
            eyeY = 0.132f,
            eyeZ = -0.112f,
            eyeSpacing = 0.048f,
            irisKind = if (isAlert) TextureKind.ITEM_RED else TextureKind.VAMPIRE_COAT,
            browKind = TextureKind.BONE,
            angryFactor = 0.65f,
            hasFangs = false,
            mouthY = 0f,
            mouthZ = 0f,
            eyeGlow = isAlert,
            drawMouth = false
        )
        // Hinged lower mandible (negative rotateX swings forward -Z jaw cleanly DOWNWARD!)
        stack.push()
        stack.translate(0f, 0.065f, -0.02f)
        stack.rotateX(-jawSnap)
        draw(skJawMesh, TextureKind.BONE)
        stack.pop()
        stack.pop()

        // Left Bone Arm
        stack.push()
        stack.translate(-0.22f, 0.62f, -0.02f)
        stack.rotateX(stride * (walkAmp * 0.9f) + if (isAlert) 35f else 8f)
        draw(skBoneUpperMesh, TextureKind.BONE)
        stack.translate(0f, -0.32f, 0f)
        stack.rotateX(22f)
        draw(skBoneForeMesh, TextureKind.BONE)
        stack.translate(0f, -0.30f, 0f)
        draw(skBoneHandMesh, TextureKind.BONE)
        stack.pop()

        // Right Bone Arm + Rusted Polearm Halberd
        stack.push()
        stack.translate(0.22f, 0.62f, -0.02f)
        val halberdArmSwing = if (isAlert) 52f + sin(timeSec * 9f) * 14f else 18f - stride * 12f
        stack.rotateX(halberdArmSwing)
        draw(skBoneUpperMesh, TextureKind.BONE)
        stack.translate(0f, -0.32f, 0f)
        stack.rotateX(if (isAlert) 38f else 28f)
        draw(skBoneForeMesh, TextureKind.BONE)
        stack.translate(0f, -0.30f, 0f)
        draw(skBoneHandMesh, TextureKind.BONE)
        stack.translate(0f, -0.05f, -0.02f)
        stack.rotateX(-35f)
        draw(halberdShaftMesh, TextureKind.DARK_WOOD)
        setSpecPower(0.65f)
        draw(halberdSteelMesh, TextureKind.RUSTED_IRON, 1.15f, 1.08f, 1.05f)
        setSpecPower(0.25f)
        stack.pop()

        stack.pop() // torso
        stack.pop() // hip
    }

    private fun drawDetailedEyesAndMouth(
        eyeY: Float,
        eyeZ: Float,
        eyeSpacing: Float,
        irisKind: TextureKind,
        browKind: TextureKind,
        angryFactor: Float,
        hasFangs: Boolean,
        mouthY: Float,
        mouthZ: Float,
        eyeGlow: Boolean,
        drawMouth: Boolean = true
    ) {
        for (side in listOf(-1f, 1f)) {
            // Almond eye sclera recessed naturally under brow
            stack.push()
            stack.translate(side * eyeSpacing, eyeY, eyeZ)
            draw(scleraBoxMesh, TextureKind.EYE_SCLERA)
            if (eyeGlow) setUnlit(true)
            stack.translate(0f, 0f, -0.008f)
            draw(irisKindMeshPlaceholder(irisKind), irisKind, if (eyeGlow) 1.55f else 1.05f, 1.0f, 1.0f)
            if (eyeGlow) setUnlit(false)
            stack.pop()

            // Furrowed expressive eyebrow above each eye (+side tilts inner brow DOWNWARD for menacing \ / scowl!)
            stack.push()
            stack.translate(side * eyeSpacing, eyeY + 0.028f, eyeZ - 0.006f)
            stack.rotateZ(side * (8f + angryFactor * 16f))
            draw(browMesh, browKind, 0.85f, 0.85f, 0.85f)
            stack.pop()
        }

        if (drawMouth) {
            stack.push()
            stack.translate(0f, mouthY, mouthZ)
            draw(mouthSlitMesh, TextureKind.VAMPIRE_COAT, 0.55f, 0.22f, 0.22f)
            if (hasFangs) {
                // Iconic twin front Count Orlok vampire fangs close together at upper front teeth
                stack.push()
                stack.translate(-0.017f, -0.014f, -0.009f)
                draw(fangMesh, TextureKind.BONE, 1.28f, 1.28f, 1.22f)
                stack.pop()
                stack.push()
                stack.translate(0.017f, -0.014f, -0.009f)
                draw(fangMesh, TextureKind.BONE, 1.28f, 1.28f, 1.22f)
                stack.pop()
            }
            stack.pop()
        }
    }

    private fun irisKindMeshPlaceholder(kind: TextureKind): GpuMesh {
        // Dedicated iris quad mesh so TextureKind determines crimson slit / amber / hollow dark
        return irisQuadMesh
    }

    fun drawBatSwarm(swarm: BatSwarm, timeSec: Float) {
        for (i in 0..2) {
            val angle = timeSec * 4.5f + i * 2.1f + swarm.phase
            val bx = swarm.x + cos(angle) * 0.45f
            val by = swarm.y + sin(angle * 2.2f) * 0.18f
            val bz = swarm.z + sin(angle) * 0.45f
            val flapDeg = sin(timeSec * 19f + i * 1.3f) * 42f
            val yawDeg = Math.toDegrees(-angle.toDouble()).toFloat()

            stack.loadIdentity()
            stack.translate(bx, by, bz)
            stack.rotateY(yawDeg)
            draw(batBodyMesh, TextureKind.VAMPIRE_COAT)

            stack.push()
            stack.rotateZ(flapDeg)
            draw(batWingMesh, TextureKind.VAMPIRE_COAT)
            stack.pop()

            stack.push()
            stack.rotateY(180f)
            stack.rotateZ(-flapDeg)
            draw(batWingMesh, TextureKind.VAMPIRE_COAT)
            stack.pop()
        }
    }

    fun drawHeldFlashlightViewmodel(
        eyeX: Float, eyeY: Float, eyeZ: Float,
        yaw: Float, pitch: Float, bobPhase: Float, flashOn: Boolean
    ) {
        val bobY = sin(bobPhase * 2f) * 0.014f
        val bobX = cos(bobPhase) * 0.010f
        val yawDeg = Math.toDegrees(-yaw.toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(pitch.toDouble()).toFloat()

        stack.loadIdentity()
        stack.translate(eyeX, eyeY, eyeZ)
        stack.rotateY(yawDeg)
        stack.rotateX(pitchDeg)
        stack.translate(-0.24f + bobX, -0.22f + bobY, -0.34f)
        stack.rotateY(-6f)
        stack.rotateX(4f)

        // Cohesive forearm sleeve -> shirt cuff -> anatomical skin palm & curled fingers gripping flashlight
        draw(fpSleeveMesh, TextureKind.PLAYER_SLEEVE)
        draw(fpCuffMesh, TextureKind.FABRIC_LINEN, 0.9f, 0.9f, 0.92f)
        draw(fpLeftHandPalmMesh, TextureKind.PLAYER_SKIN)
        draw(fpFingersCurlMesh, TextureKind.PLAYER_SKIN, 0.96f, 0.95f, 0.95f)

        setSpecPower(0.65f)
        draw(flashlightBodyMesh, TextureKind.PANEL_METAL, 0.9f, 0.94f, 0.98f)
        draw(flashlightHeadMesh, TextureKind.GOLD_BRASS, 1.15f, 1.15f, 1.08f)
        setSpecPower(0.25f)

        if (flashOn) {
            setUnlit(true)
            draw(flashlightLensMesh, TextureKind.TORCH_FLAME, 1.35f, 1.30f, 1.05f)
            setUnlit(false)
        }
    }

    fun drawHeldItemInRightHand(
        eyeX: Float, eyeY: Float, eyeZ: Float,
        yaw: Float, pitch: Float, bobPhase: Float, swingTimer: Float, itemId: ItemId
    ) {
        val bobY = sin(bobPhase * 2f + 1.1f) * 0.014f
        val bobX = cos(bobPhase + 0.5f) * 0.010f
        val swingArc = sin((swingTimer / 0.30f).coerceIn(0f, 1f) * PI.toFloat())
        val yawDeg = Math.toDegrees(-yaw.toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(pitch.toDouble()).toFloat() - swingArc * 34f

        stack.loadIdentity()
        stack.translate(eyeX, eyeY, eyeZ)
        stack.rotateY(yawDeg)
        stack.rotateX(pitchDeg)
        stack.translate(0.24f + bobX, -0.22f + bobY, -0.36f - swingArc * 0.12f)
        stack.rotateY(7f)
        stack.rotateX(3f)

        // Natural human courier hand (mirrored X slightly so thumb points inward -X cleanly!)
        draw(fpSleeveMesh, TextureKind.PLAYER_SLEEVE)
        draw(fpCuffMesh, TextureKind.FABRIC_LINEN, 0.9f, 0.9f, 0.92f)
        draw(fpHandPalmMesh, TextureKind.PLAYER_SKIN)
        draw(fpFingersCurlMesh, TextureKind.PLAYER_SKIN, 0.96f, 0.95f, 0.95f)

        setSpecPower(0.70f)
        when (itemId) {
            ItemId.CELL_KEY, ItemId.GUARD_KEY, ItemId.CRYPT_KEY, ItemId.LIBRARY_KEY, ItemId.STORAGE_KEY, ItemId.GATE_KEY, ItemId.TUNNEL_KEY, ItemId.TRAIN_KEY -> {
                val tex = when (itemId) {
                    ItemId.TUNNEL_KEY, ItemId.TRAIN_KEY, ItemId.CRYPT_KEY -> TextureKind.ITEM_CYAN
                    ItemId.GUARD_KEY -> TextureKind.PANEL_METAL
                    else -> TextureKind.GOLD_BRASS
                }
                draw(keyMesh, tex, 1.22f, 1.22f, 1.05f)
            }
            ItemId.CROWBAR -> {
                setSpecPower(0.65f)
                draw(fpCrowbarMesh, TextureKind.RUSTED_IRON, 1.22f, 1.08f, 1.08f)
            }
            ItemId.SCREWDRIVER -> {
                draw(screwHandleMesh, TextureKind.ITEM_RED, 1.18f, 1f, 1f)
                draw(screwMetalMesh, TextureKind.PANEL_METAL, 1.3f, 1.3f, 1.35f)
            }
            ItemId.WIRE_CUTTERS -> {
                draw(cutterHandlesMesh, TextureKind.ITEM_RED, 1.15f, 1f, 1f)
                draw(cutterJawsMesh, TextureKind.PANEL_METAL, 1.3f, 1.3f, 1.35f)
            }
            ItemId.METAL_LEVER -> {
                draw(leverBarMesh, TextureKind.RUSTED_IRON, 1.2f, 1.2f, 1.25f)
                draw(leverGripMesh, TextureKind.ITEM_RED, 1.18f, 1f, 1f)
            }
            ItemId.ELECTRICAL_FUSE -> {
                draw(fuseCapsMesh, TextureKind.GOLD_BRASS, 1.25f, 1.25f, 1.0f)
                setUnlit(true)
                draw(fuseCoreMesh, TextureKind.ITEM_CYAN, 1.25f, 1.45f, 1.45f)
                setUnlit(false)
            }
            ItemId.BATTERY, ItemId.SPARE_BATTERY -> {
                draw(batteryCellMesh, TextureKind.ITEM_CYAN, 1.2f, 1.3f, 1.3f)
            }
            ItemId.FLASHLIGHT -> Unit
        }
        setSpecPower(0.25f)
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
