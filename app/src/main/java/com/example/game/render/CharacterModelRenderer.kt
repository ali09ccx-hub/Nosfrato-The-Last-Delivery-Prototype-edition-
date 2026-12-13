package com.example.game.render

import com.example.game.model.BatSwarm
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.ItemId
import com.example.game.world.ManorMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Legendary Zero-Allocation Multi-Joint Articulated Character & Viewmodel Renderer
 * for NOSFERATO: LAST DELIVERY — ALPHA 1.
 *
 * Features:
 * - Hierarchical MatrixStack kinematics for all 8 enemies + Bat Swarms
 * - Full flat-on-floor tranquilized collapse pose for all 8 characters
 * - 4 distinct multi-variant INSPECTION animations (look right -> left -> behind over shoulder)
 * - Active role animations:
 *     * Fat Cook: rhythmic butcher-cleaver chopping & food prep at kitchen table
 *     * Mad Scientist: dual glowing chemical flasks pouring & mixing reactions in lab
 *     * Mine Giant: boulder-heaving stomp, blind ear-tilt listening & groping sweeps
 *     * Nosferatu: seamless aristocratic silhouette, 4 inspection stances & sudden left-dash shadow lean
 * - First-person held item viewmodels including the Wooden Tranquilizer Gun with recoil & reload animations
 */
class CharacterModelRenderer(
    private val drawCallback: (Mesh, TextureKind, FloatArray, Float, Float, Float) -> Unit,
    private val setUnlit: (Boolean) -> Unit,
    private val setSpecPower: (Float) -> Unit
) {
    private val ms = MatrixStack(16)

    private lateinit var unitCube: Mesh
    private lateinit var unitSphere: Mesh
    private lateinit var unitCylinder: Mesh
    private lateinit var anchoredLimb: Mesh
    private lateinit var coatSkirtFlared: Mesh
    private lateinit var taperedTorso: Mesh
    private lateinit var nosferatuHeadMesh: Mesh
    private lateinit var humanHeadMesh: Mesh
    private lateinit var nosferatuCollar: Mesh
    private lateinit var batWing: Mesh
    private lateinit var handFlashlightMesh: Mesh

    fun buildMeshes() {
        val c = MeshBuilder(); c.addBox(0f, 0f, 0f, 1f, 1f, 1f); unitCube = c.build()
        val sp = MeshBuilder(); sp.addSphere(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, stacks = 7, slices = 10); unitSphere = sp.build()
        val cy = MeshBuilder(); cy.addCylinder(0f, 0f, 0f, 0.5f, 0.5f, 1f, 10); unitCylinder = cy.build()

        val lm = MeshBuilder(); lm.addAnchoredLimb(length = 1.0f, rTop = 0.085f, rBot = 0.068f, sides = 8); anchoredLimb = lm.build()
        val sk = MeshBuilder(); sk.addCylinder(0f, 0f, 0f, radiusBottom = 0.35f, radiusTop = 0.21f, height = 0.86f, sides = 12); coatSkirtFlared = sk.build()

        val tt = MeshBuilder()
        tt.addFrustumBox(0f, 0.33f, 0f, botW = 0.36f, botD = 0.22f, topW = 0.48f, topD = 0.26f, height = 0.66f)
        tt.addSphere(0f, 0.62f, 0f, 0.25f, 0.11f, 0.145f, stacks = 5, slices = 10)
        taperedTorso = tt.build()

        val nhSrc = MeshBuilder()
        nhSrc.addSculptedHeadMesh(width = 0.27f, height = 0.36f, depth = 0.29f, pointedEars = true)
        val nh = MeshBuilder()
        nh.addTransformedMesh(nhSrc.build(), 0f, 0f, 0f, rotYDeg = 180f)
        nosferatuHeadMesh = nh.build()

        val hhSrc = MeshBuilder()
        hhSrc.addSculptedHeadMesh(width = 0.26f, height = 0.32f, depth = 0.27f, pointedEars = false)
        val hh = MeshBuilder()
        hh.addTransformedMesh(hhSrc.build(), 0f, 0f, 0f, rotYDeg = 180f)
        humanHeadMesh = hh.build()

        val col = MeshBuilder()
        col.addFrustumBox(0f, 0.10f, -0.095f, botW = 0.26f, botD = 0.045f, topW = 0.32f, topD = 0.04f, height = 0.20f, topZOffset = -0.015f)
        col.addFrustumBox(-0.14f, 0.09f, -0.02f, botW = 0.045f, botD = 0.16f, topW = 0.04f, topD = 0.14f, height = 0.18f)
        col.addFrustumBox(0.14f, 0.09f, -0.02f, botW = 0.045f, botD = 0.16f, topW = 0.04f, topD = 0.14f, height = 0.18f)
        nosferatuCollar = col.build()

        val bw = MeshBuilder()
        bw.addBox(0.12f, 0f, 0f, 0.24f, 0.018f, 0.14f)
        bw.addFrustumBox(0.28f, 0.015f, -0.02f, 0.16f, 0.12f, 0.04f, 0.05f, 0.018f)
        batWing = bw.build()

        val fl = MeshBuilder()
        fl.addCylinder(0f, 0f, 0f, 0.030f, 0.032f, 0.24f, 10)
        fl.addCylinder(0f, 0.14f, 0f, 0.035f, 0.050f, 0.065f, 10)
        handFlashlightMesh = fl.build()
    }

    fun drawEnemy(enemy: EnemyEntity, timeSec: Float) {
        val baseY = ManorMap.groundElevationAt(enemy.floor, enemy.x, enemy.z)
        when (enemy.type) {
            EnemyType.NOSFERATU -> drawNosferatu(enemy, baseY, timeSec)
            EnemyType.OLD_ASSISTANT -> drawOldAssistant(enemy, baseY, timeSec)
            EnemyType.SKELETON_MAIN,
            EnemyType.SKELETON_SECOND,
            EnemyType.SKELETON_GARDEN -> drawSkeleton(enemy, baseY, timeSec)
            EnemyType.FAT_COOK -> drawFatCook(enemy, baseY, timeSec)
            EnemyType.MAD_SCIENTIST -> drawMadScientist(enemy, baseY, timeSec)
            EnemyType.MINE_GIANT -> drawMineGiant(enemy, baseY, timeSec)
        }
    }

    private fun applyRootTransform(e: EnemyEntity, baseY: Float, bob: Float, extraY: Float = 0f, timeSec: Float = 0f) {
        val yawDeg = e.yaw * (180f / PI.toFloat())
        ms.loadIdentity()
        if (e.aiState == EnemyAiState.TRANQUILIZED) {
            // Knocked flat onto the floor, completely incapacitated until timer expires
            ms.translate(e.x, baseY + 0.17f, e.z)
            ms.rotateY(yawDeg)
            ms.rotateX(-88f)
            ms.translate(0f, -0.82f, 0f)
        } else {
            ms.translate(e.x, baseY + bob + extraY, e.z)
            ms.rotateY(yawDeg)
            if (e.aiState == EnemyAiState.STUNNED) {
                ms.rotateZ(sin(timeSec * 18f) * 6f)
            }
        }
    }

    /**
     * 1. COUNT ORLOK / NOSFERATU
     * Seamless aristocratic silhouette, 4 distinct inspection stances (look right/left/behind, crouch-sniff,
     * raised-claw threat scan), sudden shadow-evasion left dash pose, and tranquilized collapse pose!
     */
    private fun drawNosferatu(e: EnemyEntity, baseY: Float, timeSec: Float) {
        val isTranq = e.aiState == EnemyAiState.TRANQUILIZED
        val isChasing = e.aiState == EnemyAiState.CHASE
        val isStunned = e.aiState == EnemyAiState.STUNNED
        val isInspecting = e.aiState == EnemyAiState.INSPECTING || e.aiState == EnemyAiState.SEARCH
        val variant = e.inspectionVariant % 4

        val stride = if (isTranq || isInspecting) 0f else sin(e.animPhase)
        val strideCos = if (isTranq || isInspecting) 1f else cos(e.animPhase)
        val bob = if (isTranq || isInspecting) 0f else abs(stride) * (if (isChasing) 0.055f else 0.032f)
        val crouchDrop = if (isInspecting && variant == 2) -0.14f else 0f
        val breath = sin(timeSec * (if (isTranq) 1.2f else 2.4f)) * 0.015f

        val spineLean = when {
            isTranq -> 0f
            isStunned -> -16f
            isChasing -> 10f + sin(timeSec * 8f) * 2.5f
            isInspecting && variant == 2 -> 18f + sin(timeSec * 2.8f) * 2.5f
            isInspecting && variant == 3 -> -5f
            isInspecting -> 4f + sin(timeSec * 2.2f) * 2f
            else -> 2.5f
        }

        applyRootTransform(e, baseY, bob, crouchDrop, timeSec)
        if (!isTranq && e.dodgeFlashTimer > 0f) {
            // Sudden shadow-evasion lean when Nosferatu sidesteps the 1st wooden dart!
            ms.rotateZ(-18f * (e.dodgeFlashTimer / 0.55f).coerceIn(0f, 1f))
        }

        setSpecPower(0.28f)
        val legAmp = if (isChasing) 30f else 20f
        val inspectKnee = if (isInspecting && variant == 2) 26f else 0f
        drawTwoSegmentLeg(-0.13f, 0.90f, stride * legAmp - inspectKnee * 0.5f, maxOf(0f, -strideCos) * 28f + inspectKnee, 0.44f, 0.44f, 0.95f, TextureKind.VAMPIRE_COAT, 0.78f, 0.78f, 0.85f)
        drawTwoSegmentLeg(0.13f, 0.90f, -stride * legAmp - inspectKnee * 0.5f, maxOf(0f, strideCos) * 28f + inspectKnee, 0.44f, 0.44f, 0.95f, TextureKind.VAMPIRE_COAT, 0.78f, 0.78f, 0.85f)

        ms.push()
        ms.translate(0f, 0.49f, 0f)
        ms.rotateX(spineLean * 0.35f)
        ms.scale(1.02f, 1.04f, 0.88f)
        drawCallback(coatSkirtFlared, TextureKind.VAMPIRE_COAT, ms.current(), 0.90f, 0.90f, 0.96f)
        ms.pop()

        ms.push()
        ms.translate(0f, 0.88f, 0f)
        ms.rotateX(spineLean)
        val torsoTwist = if (isInspecting) e.headYaw * 24f else stride * (if (isChasing) 5f else 2.5f)
        ms.rotateY(torsoTwist)

        ms.push()
        ms.scale(1f + breath, 1.04f, 1f + breath)
        drawCallback(taperedTorso, TextureKind.VAMPIRE_COAT, ms.current(), 0.95f, 0.95f, 1.0f)
        ms.pop()

        drawLocalBox(TextureKind.CARPET_CRIMSON, 0f, 0.35f, 0.125f, 0.15f, 0.46f, 0.03f, 0.92f, 0.22f, 0.26f)
        setSpecPower(0.65f)
        for (btn in 0..3) {
            drawLocalBox(TextureKind.SAFE_METAL, 0f, 0.18f + btn * 0.10f, 0.145f, 0.022f, 0.022f, 0.015f, 0.96f, 0.92f, 0.75f)
        }
        setSpecPower(0.26f)

        ms.push()
        ms.translate(0f, 0.65f, 0f)
        drawCallback(nosferatuCollar, TextureKind.VAMPIRE_COAT, ms.current(), 0.88f, 0.86f, 0.94f)
        ms.pop()

        val shL: Float
        val shR: Float
        val elbL: Float
        val elbR: Float
        val rollOut: Float
        when {
            isTranq -> { shL = 6f; shR = -4f; elbL = -10f; elbR = -14f; rollOut = 18f }
            e.dodgeFlashTimer > 0f -> { shL = -72f; shR = -42f; elbL = -44f; elbR = -35f; rollOut = 28f }
            isChasing -> {
                shL = -58f + sin(timeSec * 9f) * 10f
                shR = -58f - sin(timeSec * 9f) * 10f
                elbL = -38f + cos(timeSec * 9f) * 10f
                elbR = -38f - cos(timeSec * 9f) * 10f
                rollOut = 10f
            }
            isInspecting && variant == 1 -> {
                // Raises clawed hands suspiciously while scanning left & right
                shL = -42f + sin(timeSec * 3.0f) * 8f
                shR = -36f - sin(timeSec * 3.0f) * 8f
                elbL = -58f; elbR = -52f; rollOut = 16f
            }
            isInspecting && variant == 2 -> {
                // Predatory crouch-sniff arms hanging forward low
                shL = -34f; shR = -34f; elbL = -26f; elbR = -26f; rollOut = 12f
            }
            isInspecting && variant == 3 -> {
                // Menacing aristocrat cloak-flare pose checking behind
                shL = -22f; shR = -22f; elbL = -40f; elbR = -40f; rollOut = 24f
            }
            else -> {
                shL = -10f + stride * 16f
                shR = -10f - stride * 16f
                elbL = -24f; elbR = -24f; rollOut = 7f
            }
        }
        drawNosferatuClawedArm(-0.26f, 0.61f, shL, elbL, -rollOut)
        drawNosferatuClawedArm(0.26f, 0.61f, shR, elbR, rollOut)

        ms.push()
        ms.translate(0f, 0.68f, 0.02f)
        ms.rotateX(-spineLean * 0.55f)
        val headDeg = if (isTranq) 10f else (e.headYaw * (180f / PI.toFloat())).coerceIn(-68f, 68f) +
            (if (!isInspecting) sin(timeSec * 1.4f) * 4f else 0f)
        ms.rotateY(headDeg)
        if (isInspecting && variant == 2) ms.rotateZ(sin(timeSec * 2.5f) * 9f)
        setSpecPower(0.18f)
        drawLocalCyl(TextureKind.VAMPIRE_SKIN, 0f, 0.04f, 0f, 0.09f, 0.12f, 0.09f, 0.96f, 0.98f, 0.92f)
        ms.translate(0f, 0.06f, 0.01f)
        drawCallback(nosferatuHeadMesh, TextureKind.VAMPIRE_SKIN, ms.current(), 1.0f, 1.02f, 0.96f)
        drawLocalBox(TextureKind.VAMPIRE_COAT, -0.052f, 0.175f, 0.128f, 0.058f, 0.042f, 0.028f, 0.18f, 0.16f, 0.22f)
        drawLocalBox(TextureKind.VAMPIRE_COAT, 0.052f, 0.175f, 0.128f, 0.058f, 0.042f, 0.028f, 0.18f, 0.16f, 0.22f)
        if (!isTranq) {
            setUnlit(true)
            drawLocalBox(TextureKind.EYE_CRIMSON, -0.052f, 0.175f, 0.144f, 0.028f, 0.022f, 0.016f, 1.0f, 0.16f, 0.16f)
            drawLocalBox(TextureKind.EYE_CRIMSON, 0.052f, 0.175f, 0.144f, 0.028f, 0.022f, 0.016f, 1.0f, 0.16f, 0.16f)
            setUnlit(false)
        }
        val mouthOpen = when {
            isChasing || e.dodgeFlashTimer > 0f -> 0.056f
            isInspecting && variant == 3 -> 0.046f
            else -> 0.036f
        }
        drawLocalBox(TextureKind.VAMPIRE_COAT, 0f, 0.072f, 0.125f, 0.088f, mouthOpen, 0.025f, 0.14f, 0.03f, 0.04f)
        drawLocalBox(TextureKind.BONE, -0.024f, 0.076f, 0.140f, 0.014f, 0.038f, 0.014f, 1.0f, 1.0f, 0.96f)
        drawLocalBox(TextureKind.BONE, 0.024f, 0.076f, 0.140f, 0.014f, 0.038f, 0.014f, 1.0f, 1.0f, 0.96f)
        ms.pop()

        ms.pop()
    }

    private fun drawNosferatuClawedArm(ox: Float, oy: Float, shoulderPitch: Float, elbowPitch: Float, rollDeg: Float) {
        ms.push()
        ms.translate(ox, oy, 0f)
        ms.rotateZ(rollDeg)
        ms.rotateX(shoulderPitch)
        ms.push()
        ms.scale(0.88f, 0.34f, 0.88f)
        drawCallback(anchoredLimb, TextureKind.VAMPIRE_COAT, ms.current(), 0.92f, 0.92f, 0.98f)
        ms.pop()
        ms.translate(0f, -0.34f, 0f)
        ms.rotateX(elbowPitch)
        ms.push()
        ms.scale(0.76f, 0.32f, 0.76f)
        drawCallback(anchoredLimb, TextureKind.VAMPIRE_COAT, ms.current(), 0.90f, 0.90f, 0.96f)
        ms.pop()
        drawLocalBox(TextureKind.VAMPIRE_SKIN, 0f, -0.36f, 0.02f, 0.075f, 0.11f, 0.08f, 0.98f, 1.0f, 0.94f)
        for (c in -1..1) {
            drawLocalBox(TextureKind.BONE, c * 0.024f, -0.45f, 0.045f, 0.012f, 0.105f, 0.016f, 0.94f, 0.92f, 0.84f)
        }
        ms.pop()
    }

    /**
     * 2. OLD ASSISTANT — Raises his glowing brass lantern high when inspecting corridors!
     */
    private fun drawOldAssistant(e: EnemyEntity, baseY: Float, timeSec: Float) {
        val isTranq = e.aiState == EnemyAiState.TRANQUILIZED
        val isChasing = e.aiState == EnemyAiState.CHASE
        val isInspecting = e.aiState == EnemyAiState.INSPECTING || e.aiState == EnemyAiState.SEARCH
        val stride = if (isTranq || isInspecting) 0f else sin(e.animPhase)
        val strideCos = if (isTranq || isInspecting) 1f else cos(e.animPhase)
        val bob = if (isTranq || isInspecting) 0f else abs(stride) * 0.036f

        applyRootTransform(e, baseY, bob, 0f, timeSec)

        setSpecPower(0.18f)
        drawTwoSegmentLeg(-0.12f, 0.82f, stride * 22f, maxOf(0f, -strideCos) * 24f, 0.40f, 0.40f, 0.90f, TextureKind.SERVANT_GARB, 0.84f, 0.80f, 0.76f)
        drawTwoSegmentLeg(0.12f, 0.82f, -stride * 22f, maxOf(0f, strideCos) * 24f, 0.40f, 0.40f, 0.90f, TextureKind.SERVANT_GARB, 0.84f, 0.80f, 0.76f)

        ms.push()
        ms.translate(0f, 0.80f, 0.02f)
        ms.rotateX(if (isTranq) 0f else if (isChasing) 16f else if (isInspecting) 10f else 13f)
        if (isInspecting) ms.rotateY(e.headYaw * 20f)
        ms.push()
        ms.scale(0.92f, 0.90f, 0.96f)
        drawCallback(taperedTorso, TextureKind.SERVANT_GARB, ms.current(), 0.92f, 0.88f, 0.82f)
        ms.pop()
        drawLocalBox(TextureKind.FABRIC_LINEN, 0f, 0.44f, 0.125f, 0.11f, 0.22f, 0.025f, 0.90f, 0.88f, 0.80f)

        val armL = if (isTranq) 5f else if (isChasing) -44f + sin(timeSec * 8f) * 10f else if (isInspecting) -18f else stride * 18f
        drawSimpleTwoSegmentArm(-0.23f, 0.54f, armL, -22f, 0.30f, 0.28f, 0.82f, TextureKind.SERVANT_GARB, TextureKind.SERVANT_SKIN, 0.88f, 0.84f, 0.80f)

        // Right arm holding brass lantern — RAISES IT HIGH when inspecting shadows!
        val lanternLift = if (isTranq) 10f else if (isInspecting) -72f + sin(timeSec * 2.5f) * 6f else -36f + stride * 6f
        ms.push()
        ms.translate(0.23f, 0.54f, 0f)
        ms.rotateX(lanternLift)
        ms.push(); ms.scale(0.82f, 0.30f, 0.82f); drawCallback(anchoredLimb, TextureKind.SERVANT_GARB, ms.current(), 0.88f, 0.84f, 0.80f); ms.pop()
        ms.translate(0f, -0.30f, 0f)
        ms.rotateX(if (isInspecting) -32f else -44f)
        ms.push(); ms.scale(0.74f, 0.26f, 0.74f); drawCallback(anchoredLimb, TextureKind.SERVANT_GARB, ms.current(), 0.88f, 0.84f, 0.80f); ms.pop()
        ms.translate(0f, -0.28f, 0.04f)
        ms.rotateX(80f + sin(timeSec * 4.5f) * 8f)
        setSpecPower(0.60f)
        drawLocalBox(TextureKind.GOLD_BRASS, 0f, -0.06f, 0f, 0.12f, 0.03f, 0.12f, 0.95f, 0.82f, 0.45f)
        drawLocalBox(TextureKind.GOLD_BRASS, 0f, -0.22f, 0f, 0.13f, 0.03f, 0.13f, 0.95f, 0.82f, 0.45f)
        setUnlit(true)
        drawLocalBox(TextureKind.ITEM_GOLD, 0f, -0.14f, 0f, 0.09f, 0.13f, 0.09f, 1.0f, 0.84f, 0.42f)
        setUnlit(false)
        setSpecPower(0.18f)
        ms.pop()

        ms.push()
        ms.translate(0f, 0.62f, 0.04f)
        ms.rotateX(-10f)
        val headDeg = if (isTranq) 8f else (e.headYaw * (180f / PI.toFloat())).coerceIn(-64f, 64f) +
            (if (!isInspecting) sin(timeSec * 1.9f) * 5f else 0f)
        ms.rotateY(headDeg)
        drawCallback(humanHeadMesh, TextureKind.SERVANT_SKIN, ms.current(), 0.96f, 0.90f, 0.82f)
        drawLocalBox(TextureKind.SERVANT_HAIR, -0.125f, 0.18f, -0.02f, 0.06f, 0.13f, 0.15f, 0.84f, 0.84f, 0.88f)
        drawLocalBox(TextureKind.SERVANT_HAIR, 0.125f, 0.18f, -0.02f, 0.06f, 0.13f, 0.15f, 0.84f, 0.84f, 0.88f)
        drawLocalBox(TextureKind.SERVANT_HAIR, 0f, 0.19f, -0.11f, 0.22f, 0.12f, 0.07f, 0.84f, 0.84f, 0.88f)
        if (!isTranq) {
            setUnlit(true)
            drawLocalBox(TextureKind.EYE_AMBER, -0.048f, 0.165f, 0.126f, 0.026f, 0.020f, 0.014f, 1.0f, 0.82f, 0.32f)
            drawLocalBox(TextureKind.EYE_AMBER, 0.048f, 0.165f, 0.126f, 0.026f, 0.020f, 0.014f, 1.0f, 0.82f, 0.32f)
            setUnlit(false)
        }
        ms.pop()

        ms.pop()
    }

    /**
     * 3, 4, 5. ARTICULATED SKELETONS — Eerie skull-tilt & jaw chatter during inspections!
     */
    private fun drawSkeleton(e: EnemyEntity, baseY: Float, timeSec: Float) {
        val isTranq = e.aiState == EnemyAiState.TRANQUILIZED
        val isChasing = e.aiState == EnemyAiState.CHASE
        val isInspecting = e.aiState == EnemyAiState.INSPECTING || e.aiState == EnemyAiState.SEARCH
        val stride = if (isTranq || isInspecting) 0f else sin(e.animPhase)
        val strideCos = if (isTranq || isInspecting) 1f else cos(e.animPhase)
        val bob = if (isTranq || isInspecting) 0f else abs(stride) * 0.04f
        val (br, bg, bb) = when (e.type) {
            EnemyType.SKELETON_GARDEN -> Triple(0.84f, 0.94f, 0.80f)
            EnemyType.SKELETON_SECOND -> Triple(0.98f, 0.92f, 0.82f)
            else -> Triple(0.95f, 0.93f, 0.88f)
        }

        applyRootTransform(e, baseY, bob, 0f, timeSec)

        setSpecPower(0.24f)
        drawTwoSegmentLeg(-0.11f, 0.88f, stride * 28f, maxOf(0f, -strideCos) * 32f, 0.43f, 0.43f, 0.54f, TextureKind.BONE, br, bg, bb)
        drawTwoSegmentLeg(0.11f, 0.88f, -stride * 28f, maxOf(0f, strideCos) * 32f, 0.43f, 0.43f, 0.54f, TextureKind.BONE, br, bg, bb)

        ms.push()
        ms.translate(0f, 0.88f, 0f)
        ms.rotateX(if (isTranq) 0f else if (isChasing) 10f else 3f)
        if (isInspecting) ms.rotateY(e.headYaw * 18f)
        drawLocalBox(TextureKind.BONE, 0f, 0.03f, 0f, 0.28f, 0.11f, 0.15f, br, bg, bb)
        drawLocalCyl(TextureKind.BONE, 0f, 0.34f, -0.03f, 0.065f, 0.58f, 0.065f, br, bg, bb)
        for (r in 0..3) {
            val ry = 0.18f + r * 0.105f
            val rw = 0.31f - abs(r - 1.5f) * 0.03f
            drawLocalBox(TextureKind.BONE, 0f, ry, 0.02f, rw, 0.036f, 0.15f, br, bg, bb)
        }
        drawLocalBox(TextureKind.BONE, 0f, 0.36f, 0.09f, 0.055f, 0.26f, 0.03f, br, bg, bb)
        drawLocalBox(TextureKind.BONE, 0f, 0.58f, 0f, 0.42f, 0.055f, 0.08f, br, bg, bb)

        val armL = if (isTranq) 6f else if (isChasing) -58f + sin(timeSec * 10f) * 12f else if (isInspecting) -26f + sin(timeSec * 4f) * 8f else stride * 24f
        val armR = if (isTranq) -4f else if (isChasing) -58f - sin(timeSec * 10f) * 12f else if (isInspecting) -18f - sin(timeSec * 4f) * 8f else -stride * 24f
        drawSimpleTwoSegmentArm(-0.22f, 0.56f, armL, -30f, 0.31f, 0.29f, 0.48f, TextureKind.BONE, TextureKind.BONE, br, bg, bb)
        drawSimpleTwoSegmentArm(0.22f, 0.56f, armR, -30f, 0.31f, 0.29f, 0.48f, TextureKind.BONE, TextureKind.BONE, br, bg, bb)

        ms.push()
        ms.translate(0f, 0.66f, 0.02f)
        val headDeg = if (isTranq) 0f else (e.headYaw * (180f / PI.toFloat())).coerceIn(-68f, 68f) +
            (if (!isInspecting) sin(timeSec * 2.5f) * 6f else 0f)
        ms.rotateY(headDeg)
        if (isInspecting) ms.rotateZ(sin(timeSec * 3.5f) * 14f)
        drawCallback(humanHeadMesh, TextureKind.BONE, ms.current(), br, bg, bb)
        val jawDrop = if (isTranq) 0f else if (isChasing || isInspecting) abs(sin(timeSec * 13f)) * 0.038f else abs(sin(timeSec * 3f)) * 0.01f
        drawLocalBox(TextureKind.BONE, 0f, 0.02f - jawDrop, 0.055f, 0.12f, 0.055f, 0.11f, br * 0.90f, bg * 0.90f, bb * 0.88f)
        if (!isTranq) {
            setUnlit(true)
            drawLocalBox(TextureKind.EYE_AMBER, -0.052f, 0.165f, 0.126f, 0.042f, 0.036f, 0.020f, 1.0f, 0.62f, 0.14f)
            drawLocalBox(TextureKind.EYE_AMBER, 0.052f, 0.165f, 0.126f, 0.042f, 0.036f, 0.020f, 1.0f, 0.62f, 0.14f)
            setUnlit(false)
        }
        ms.pop()

        ms.pop()
    }

    /**
     * 6. FAT COOK — Actively chops & prepares food at kitchen butcher table (PASSIVE_WORK),
     *    wipes cleaver & glances around during INSPECTING, and NEVER leaves Kitchen & 3 Dining Rooms!
     */
    private fun drawFatCook(e: EnemyEntity, baseY: Float, timeSec: Float) {
        val isTranq = e.aiState == EnemyAiState.TRANQUILIZED
        val isChasing = e.aiState == EnemyAiState.CHASE
        val isCooking = e.aiState == EnemyAiState.PASSIVE_WORK
        val isInspecting = e.aiState == EnemyAiState.INSPECTING || e.aiState == EnemyAiState.SEARCH
        val stride = if (isTranq || isCooking || isInspecting) 0f else sin(e.animPhase)
        val strideCos = if (isTranq || isCooking || isInspecting) 1f else cos(e.animPhase)
        val waddleRoll = if (isCooking) sin(timeSec * 9.5f) * 2.5f else stride * (if (isChasing) 7f else 4.5f)
        val bellyBreath = 1f + sin(timeSec * (if (isTranq) 1.3f else 2.8f)) * 0.025f

        applyRootTransform(e, baseY, abs(stride) * 0.038f, 0f, timeSec)
        if (!isTranq) ms.rotateZ(waddleRoll)

        setSpecPower(0.16f)
        drawTwoSegmentLeg(-0.18f, 0.72f, stride * 18f, maxOf(0f, -strideCos) * 18f, 0.35f, 0.35f, 1.38f, TextureKind.VAMPIRE_COAT, 0.52f, 0.50f, 0.48f)
        drawTwoSegmentLeg(0.18f, 0.72f, -stride * 18f, maxOf(0f, strideCos) * 18f, 0.35f, 0.35f, 1.38f, TextureKind.VAMPIRE_COAT, 0.52f, 0.50f, 0.48f)

        // Rotund breathing belly & stained butcher apron
        ms.push()
        ms.translate(0f, 0.72f, 0f)
        if (isCooking) ms.rotateX(11f) // Leans forward over kitchen butcher table while chopping!
        if (isInspecting) ms.rotateY(e.headYaw * 16f)

        ms.push()
        ms.translate(0f, 0.30f, 0.05f)
        ms.scale(0.84f * bellyBreath, 0.88f, 0.72f * bellyBreath)
        drawCallback(unitSphere, TextureKind.COOK_APRON, ms.current(), 1.0f, 0.98f, 0.94f)
        ms.pop()
        drawLocalBox(TextureKind.COOK_APRON, 0f, 0.56f, 0.02f, 0.72f, 0.38f, 0.50f, 0.98f, 0.96f, 0.92f)
        drawLocalBox(TextureKind.COOK_APRON, 0f, -0.10f, 0.08f, 0.68f, 0.34f, 0.48f, 0.95f, 0.92f, 0.88f)

        // Left arm — holds ingredients steady on butcher board when cooking!
        val leftArmPitch = when {
            isTranq -> 5f
            isCooking -> -52f + sin(timeSec * 4.5f) * 6f
            isInspecting -> -22f
            else -> stride * 16f
        }
        val leftElbow = if (isCooking) -44f else -20f
        drawSimpleTwoSegmentArm(-0.42f, 0.64f, leftArmPitch, leftElbow, 0.32f, 0.28f, 1.18f, TextureKind.COOK_APRON, TextureKind.SERVANT_SKIN, 0.96f, 0.94f, 0.90f)

        // Right arm — active rhythmic meat-cleaver chopping when cooking at kitchen table!
        val chopPitch = when {
            isTranq -> 8f
            isCooking -> -38f - abs(sin(timeSec * 9.5f)) * 46f
            isChasing -> -78f + sin(timeSec * 10f) * 26f
            isInspecting -> -46f + sin(timeSec * 3.0f) * 10f
            else -> -24f - stride * 14f
        }
        val chopElbow = if (isCooking) -22f - abs(sin(timeSec * 9.5f)) * 28f else -34f
        ms.push()
        ms.translate(0.42f, 0.64f, 0f)
        ms.rotateX(chopPitch)
        if (isCooking) ms.rotateZ(12f) // Angled inward over cutting board
        ms.push(); ms.scale(1.18f, 0.32f, 1.18f); drawCallback(anchoredLimb, TextureKind.COOK_APRON, ms.current(), 0.96f, 0.94f, 0.90f); ms.pop()
        ms.translate(0f, -0.32f, 0f)
        ms.rotateX(chopElbow)
        ms.push(); ms.scale(1.02f, 0.26f, 1.02f); drawCallback(anchoredLimb, TextureKind.SERVANT_SKIN, ms.current(), 0.96f, 0.86f, 0.78f); ms.pop()
        setSpecPower(0.70f)
        drawLocalBox(TextureKind.DARK_WOOD, 0f, -0.28f, 0.08f, 0.042f, 0.055f, 0.16f, 0.9f, 0.8f, 0.7f)
        drawLocalBox(TextureKind.SAFE_METAL, 0f, -0.30f, 0.28f, 0.024f, 0.16f, 0.29f, 1.0f, 1.0f, 1.06f)
        setSpecPower(0.16f)
        ms.pop()

        // Round chef head + tall pleated white toque hat
        ms.push()
        ms.translate(0f, 0.82f, 0.04f)
        if (isCooking) ms.rotateX(16f) // Looks down at chopping board
        val headDeg = if (isTranq) 6f else (e.headYaw * (180f / PI.toFloat())).coerceIn(-60f, 60f) +
            (if (!isInspecting) sin(timeSec * 2.0f) * 5f else 0f)
        ms.rotateY(headDeg)
        ms.push(); ms.scale(1.15f, 1.02f, 1.12f); drawCallback(humanHeadMesh, TextureKind.SERVANT_SKIN, ms.current(), 0.96f, 0.84f, 0.76f); ms.pop()
        drawLocalCyl(TextureKind.FABRIC_LINEN, 0f, 0.38f, 0f, 0.30f, 0.22f, 0.30f, 1.0f, 1.0f, 0.98f)
        drawLocalSphere(TextureKind.FABRIC_LINEN, 0f, 0.54f, 0f, 0.42f, 0.24f, 0.42f, 1.0f, 1.0f, 0.98f)
        if (!isTranq) {
            setUnlit(true)
            drawLocalBox(TextureKind.EYE_AMBER, -0.062f, 0.17f, 0.155f, 0.028f, 0.022f, 0.016f, 0.98f, 0.78f, 0.32f)
            drawLocalBox(TextureKind.EYE_AMBER, 0.062f, 0.17f, 0.155f, 0.028f, 0.022f, 0.016f, 0.98f, 0.78f, 0.32f)
            setUnlit(false)
        }
        ms.pop()

        ms.pop() // cook torso
    }

    /**
     * 7. OLD MAD SCIENTIST — Actively prepares chemical reactions using TWO glowing flasks
     *    (emerald beaker in left hand + amber/crimson flask in right hand, pouring & swirling while calm!).
     */
    private fun drawMadScientist(e: EnemyEntity, baseY: Float, timeSec: Float) {
        val isTranq = e.aiState == EnemyAiState.TRANQUILIZED
        val provoked = e.isProvoked
        val isMixing = !provoked && !isTranq && e.aiState == EnemyAiState.PASSIVE_WORK
        val isInspecting = e.aiState == EnemyAiState.INSPECTING || e.aiState == EnemyAiState.SEARCH
        val stride = if (isTranq || isInspecting || e.workActivityTimer > 0f) 0f else sin(e.animPhase)
        val strideCos = if (isTranq || isInspecting || e.workActivityTimer > 0f) 1f else cos(e.animPhase)

        applyRootTransform(e, baseY, abs(stride) * 0.036f, 0f, timeSec)

        setSpecPower(0.22f)
        drawTwoSegmentLeg(-0.12f, 0.82f, stride * 24f, maxOf(0f, -strideCos) * 24f, 0.40f, 0.40f, 0.85f, TextureKind.VAMPIRE_COAT, 0.58f, 0.58f, 0.64f)
        drawTwoSegmentLeg(0.12f, 0.82f, -stride * 24f, maxOf(0f, strideCos) * 24f, 0.40f, 0.40f, 0.85f, TextureKind.VAMPIRE_COAT, 0.58f, 0.58f, 0.64f)
        ms.push()
        ms.translate(0f, 0.46f, 0f)
        ms.scale(0.92f, 0.92f, 0.86f)
        drawCallback(coatSkirtFlared, TextureKind.SCIENTIST_COAT, ms.current(), 0.94f, 1.0f, 0.92f)
        ms.pop()

        ms.push()
        ms.translate(0f, 0.84f, 0.02f)
        ms.rotateX(if (isTranq) 0f else if (provoked) 14f else if (isMixing) 15f else 9f)
        if (isInspecting) ms.rotateY(e.headYaw * 18f)
        ms.push(); ms.scale(0.90f, 0.92f, 0.92f); drawCallback(taperedTorso, TextureKind.SCIENTIST_COAT, ms.current(), 0.96f, 1.0f, 0.94f); ms.pop()

        // Chemical reaction phase: pours & swirls both flasks together!
        val mixPhase = sin(timeSec * 3.4f)
        val pourWave = sin(timeSec * 1.7f)

        // Left arm holding glowing emerald reagent flask
        val armL = when {
            isTranq -> 5f
            provoked -> -62f + sin(timeSec * 12f) * 16f
            isMixing -> -54f + pourWave * 16f
            else -> -36f + sin(timeSec * 2.5f) * 8f
        }
        ms.push()
        ms.translate(-0.23f, 0.56f, 0f)
        ms.rotateX(armL)
        if (isMixing) ms.rotateZ(-18f - pourWave * 10f) // Angled inward toward center mixing zone
        ms.push(); ms.scale(0.80f, 0.30f, 0.80f); drawCallback(anchoredLimb, TextureKind.SCIENTIST_COAT, ms.current(), 0.94f, 1.0f, 0.92f); ms.pop()
        ms.translate(0f, -0.30f, 0f)
        ms.rotateX(if (isMixing) -48f else -38f)
        ms.push(); ms.scale(0.72f, 0.26f, 0.72f); drawCallback(anchoredLimb, TextureKind.SERVANT_SKIN, ms.current(), 0.96f, 0.92f, 0.86f); ms.pop()
        setUnlit(true)
        val flaskGlow = 0.78f + abs(mixPhase) * 0.22f
        drawLocalCyl(TextureKind.ITEM_CYAN, 0f, -0.28f, 0.04f, 0.075f, 0.19f, 0.075f, if (provoked) 1.0f else 0.24f, if (provoked) 0.42f else flaskGlow, 0.58f)
        setUnlit(false)
        ms.pop()

        // Right arm holding glowing amber/crimson catalyst flask (pours & swirls chemical reaction!)
        val armR = when {
            isTranq -> -5f
            provoked -> -62f - sin(timeSec * 12f) * 16f
            isMixing -> -48f - pourWave * 14f
            else -> -28f - sin(timeSec * 2.5f) * 8f
        }
        ms.push()
        ms.translate(0.23f, 0.56f, 0f)
        ms.rotateX(armR)
        if (isMixing) ms.rotateZ(18f + mixPhase * 8f)
        ms.push(); ms.scale(0.80f, 0.30f, 0.80f); drawCallback(anchoredLimb, TextureKind.SCIENTIST_COAT, ms.current(), 0.94f, 1.0f, 0.92f); ms.pop()
        ms.translate(0f, -0.30f, 0f)
        ms.rotateX(if (isMixing) -52f + mixPhase * 12f else -32f)
        ms.push(); ms.scale(0.72f, 0.26f, 0.72f); drawCallback(anchoredLimb, TextureKind.SERVANT_SKIN, ms.current(), 0.96f, 0.92f, 0.86f); ms.pop()
        setUnlit(true)
        drawLocalCyl(TextureKind.ITEM_GOLD, 0f, -0.27f, 0.04f, 0.068f, 0.17f, 0.068f, 1.0f, 0.55f + abs(pourWave) * 0.35f, 0.22f)
        setUnlit(false)
        ms.pop()

        // Head + wild white hair + glowing goggles
        ms.push()
        ms.translate(0f, 0.62f, 0.03f)
        ms.rotateX(if (isMixing) 10f else -8f) // Peers closely into bubbling flasks!
        val headDeg = if (isTranq) 0f else (e.headYaw * (180f / PI.toFloat())).coerceIn(-64f, 64f) +
            (if (!isInspecting) sin(timeSec * (if (provoked) 7.5f else 2.8f)) * (if (provoked) 10f else 6f) else 0f)
        ms.rotateY(headDeg)
        drawCallback(humanHeadMesh, TextureKind.SERVANT_SKIN, ms.current(), 0.98f, 0.92f, 0.86f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, -0.17f, 0.20f, -0.01f, 0.16f, 0.18f, 0.18f, 0.96f, 0.96f, 1.0f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, 0.17f, 0.20f, -0.01f, 0.16f, 0.18f, 0.18f, 0.96f, 0.96f, 1.0f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, 0f, 0.24f, -0.12f, 0.28f, 0.18f, 0.15f, 0.96f, 0.96f, 1.0f)
        drawLocalBox(TextureKind.RUSTED_IRON, 0f, 0.17f, 0.12f, 0.22f, 0.072f, 0.05f, 0.42f, 0.44f, 0.48f)
        if (!isTranq) {
            setUnlit(true)
            val gr = if (provoked) 1.0f else 0.32f
            val gg = if (provoked) 0.40f else 1.0f
            val gb = if (provoked) 0.18f else 0.58f
            drawLocalCyl(TextureKind.ITEM_CYAN, -0.056f, 0.17f, 0.152f, 0.056f, 0.056f, 0.032f, gr, gg, gb)
            drawLocalCyl(TextureKind.ITEM_CYAN, 0.056f, 0.17f, 0.152f, 0.056f, 0.056f, 0.032f, gr, gg, gb)
            setUnlit(false)
        }
        ms.pop()

        ms.pop()
    }

    /**
     * 8. MINE GIANT — Upgraded lumbering subterranean brute: heavy shoulder-heaving ground stomps,
     *    dramatic blind listening head tilts, groping arm sweeps when inspecting sounds, and roaring lunge!
     */
    private fun drawMineGiant(e: EnemyEntity, baseY: Float, timeSec: Float) {
        val isTranq = e.aiState == EnemyAiState.TRANQUILIZED
        val alert = e.aiState == EnemyAiState.INVESTIGATE || e.aiState == EnemyAiState.CHASE
        val isInspecting = e.aiState == EnemyAiState.INSPECTING || e.aiState == EnemyAiState.SEARCH
        val stride = if (isTranq || isInspecting) 0f else sin(e.animPhase)
        val strideCos = if (isTranq || isInspecting) 1f else cos(e.animPhase)
        val stomp = if (isTranq || isInspecting) 0f else abs(stride) * 0.092f

        applyRootTransform(e, baseY, stomp, 0f, timeSec)
        if (!isTranq) ms.rotateZ(stride * (if (alert) 6.5f else 4.2f))
        ms.scale(1.36f, 1.36f, 1.36f)

        setSpecPower(0.14f)
        drawTwoSegmentLeg(-0.20f, 0.86f, stride * 24f, maxOf(0f, -strideCos) * 28f, 0.42f, 0.42f, 1.52f, TextureKind.GIANT_SKIN, 0.88f, 0.86f, 0.84f)
        drawTwoSegmentLeg(0.20f, 0.86f, -stride * 24f, maxOf(0f, strideCos) * 28f, 0.42f, 0.42f, 1.52f, TextureKind.GIANT_SKIN, 0.88f, 0.86f, 0.84f)
        drawLocalBox(TextureKind.SERVANT_GARB, 0f, 0.78f, 0f, 0.58f, 0.32f, 0.42f, 0.46f, 0.40f, 0.34f)

        ms.push()
        ms.translate(0f, 0.88f, 0.04f)
        val torsoPitch = when {
            isTranq -> 0f
            alert -> 18f + sin(timeSec * 8f) * 3.5f
            isInspecting -> 14f + sin(timeSec * 2.6f) * 4f
            else -> 11f
        }
        ms.rotateX(torsoPitch)
        ms.rotateY(if (isInspecting) e.headYaw * 24f else stride * 7f)
        ms.push(); ms.scale(1.52f, 1.12f, 1.62f); drawCallback(taperedTorso, TextureKind.GIANT_SKIN, ms.current(), 0.94f, 0.92f, 0.88f); ms.pop()
        drawLocalSphere(TextureKind.MINE_ROCK, -0.32f, 0.66f, -0.02f, 0.34f, 0.28f, 0.34f, 0.84f, 0.82f, 0.80f)
        drawLocalSphere(TextureKind.MINE_ROCK, 0.32f, 0.66f, -0.02f, 0.34f, 0.28f, 0.34f, 0.84f, 0.82f, 0.80f)

        // Blind groping sweeps when inspecting, ferocious overhead slams when charging sounds!
        val armL: Float
        val armR: Float
        val elb: Float
        when {
            isTranq -> { armL = 8f; armR = -6f; elb = -14f }
            alert -> {
                armL = -72f + sin(timeSec * 9f) * 24f
                armR = -72f - sin(timeSec * 9f) * 24f
                elb = -34f
            }
            isInspecting -> {
                // Reaches blindly outward sweeping air for sound sources!
                armL = -58f + sin(timeSec * 3.2f) * 18f
                armR = -48f - cos(timeSec * 3.2f) * 18f
                elb = -22f
            }
            else -> {
                armL = -12f + stride * 22f
                armR = -12f - stride * 22f
                elb = -28f
            }
        }
        drawSimpleTwoSegmentArm(-0.44f, 0.62f, armL, elb, 0.40f, 0.38f, 1.38f, TextureKind.GIANT_SKIN, TextureKind.MINE_ROCK, 0.92f, 0.90f, 0.86f)
        drawSimpleTwoSegmentArm(0.44f, 0.62f, armR, elb, 0.40f, 0.38f, 1.38f, TextureKind.GIANT_SKIN, TextureKind.MINE_ROCK, 0.92f, 0.90f, 0.86f)

        // Bandaged eyeless head cocking sharply side-to-side listening for vibrations!
        val listenTilt = when {
            isTranq -> 0f
            isInspecting -> (e.headYaw * (180f / PI.toFloat())).coerceIn(-62f, 62f)
            alert -> sin(timeSec * 5.8f) * 20f
            else -> sin(timeSec * 1.9f) * 12f
        }
        ms.push()
        ms.translate(0f, 0.72f, 0.08f)
        ms.rotateX(if (alert) -14f else -8f)
        ms.rotateY(listenTilt)
        ms.rotateZ(listenTilt * 0.48f)
        ms.push(); ms.scale(1.18f, 1.08f, 1.16f); drawCallback(humanHeadMesh, TextureKind.GIANT_SKIN, ms.current(), 0.94f, 0.92f, 0.88f); ms.pop()
        drawLocalCyl(TextureKind.FABRIC_LINEN, 0f, 0.20f, 0.01f, 0.34f, 0.14f, 0.34f, 0.74f, 0.70f, 0.60f)
        val roar = if (isTranq) 0f else if (alert) abs(sin(timeSec * 8f)) * 0.055f else if (isInspecting) 0.022f else 0f
        drawLocalBox(TextureKind.VAMPIRE_COAT, 0f, 0.06f, 0.155f, 0.16f, 0.065f + roar, 0.04f, 0.16f, 0.03f, 0.04f)
        ms.pop()

        ms.pop()
    }

    /**
     * 9. BAT SWARMS
     */
    fun drawBatSwarm(swarm: BatSwarm, timeSec: Float) {
        val count = if (swarm.active) 5 else 3
        for (i in 0 until count) {
            val ang = timeSec * (if (swarm.active) 6.5f else 1.2f) + i * 1.26f
            val rad = if (swarm.active) 0.55f + (i % 2) * 0.28f else 0.22f
            val bx = swarm.x + cos(ang) * rad
            val by = swarm.y + sin(ang * 1.7f) * (if (swarm.active) 0.28f else 0.05f)
            val bz = swarm.z + sin(ang) * rad
            val flap = if (swarm.active) sin(timeSec * 24f + i * 1.7f) * 44f else -65f

            ms.loadIdentity()
            ms.translate(bx, by, bz)
            ms.rotateY(-ang * (180f / PI.toFloat()))
            drawLocalSphere(TextureKind.VAMPIRE_COAT, 0f, 0f, 0f, 0.09f, 0.08f, 0.15f, 0.22f, 0.20f, 0.26f)
            ms.push(); ms.translate(0.04f, 0f, 0f); ms.rotateZ(flap); ms.scale(0.78f, 0.78f, 0.78f); drawCallback(batWing, TextureKind.VAMPIRE_COAT, ms.current(), 0.24f, 0.22f, 0.28f); ms.pop()
            ms.push(); ms.translate(-0.04f, 0f, 0f); ms.rotateY(180f); ms.rotateZ(flap); ms.scale(0.78f, 0.78f, 0.78f); drawCallback(batWing, TextureKind.VAMPIRE_COAT, ms.current(), 0.24f, 0.22f, 0.28f); ms.pop()
        }
    }

    /**
     * First-Person Left Hand (Flashlight) + Right Hand (Equipped Item / Wooden Tranquilizer Gun)
     * with smooth walking sway, recoil kick, and reload tilt animations!
     */
    fun drawFirstPersonHands(
        camX: Float, camY: Float, camZ: Float,
        yawRad: Float, pitchRad: Float,
        bobPhase: Float,
        timeSec: Float,
        hasFlashlight: Boolean,
        flashlightOn: Boolean,
        heldItem: ItemId?,
        gunRecoil: Float = 0f,
        gunReload: Float = 0f,
        loadedDarts: Int = 0
    ) {
        val idleBreath = sin(timeSec * 2.2f) * 0.005f
        val bobX = cos(bobPhase) * 0.011f
        val bobY = abs(sin(bobPhase)) * 0.013f + idleBreath
        val yawDeg = -yawRad * (180f / PI.toFloat())
        val pitchDeg = pitchRad * (180f / PI.toFloat())

        ms.loadIdentity()
        ms.translate(camX, camY, camZ)
        ms.rotateY(yawDeg)
        ms.rotateX(pitchDeg)

        if (hasFlashlight) {
            ms.push()
            ms.translate(-0.27f + bobX, -0.24f - bobY, -0.42f)
            ms.rotateY(6f)
            ms.rotateX(-82f)
            setSpecPower(0.38f)
            drawLocalCyl(TextureKind.PLAYER_SLEEVE, 0f, -0.18f, 0f, 0.095f, 0.24f, 0.095f, 0.85f, 0.85f, 0.90f)
            drawLocalSphere(TextureKind.PLAYER_SKIN, 0f, -0.02f, 0.01f, 0.088f, 0.105f, 0.088f, 1.0f, 0.96f, 0.92f)
            ms.push()
            ms.translate(0f, 0.04f, 0f)
            drawCallback(handFlashlightMesh, TextureKind.RUSTED_IRON, ms.current(), 0.88f, 0.88f, 0.94f)
            ms.pop()
            if (flashlightOn) {
                setUnlit(true)
                drawLocalCyl(TextureKind.ITEM_GOLD, 0f, 0.175f, 0f, 0.076f, 0.014f, 0.076f, 1.0f, 0.96f, 0.82f)
                setUnlit(false)
            }
            ms.pop()
        }

        if (heldItem != null && heldItem != ItemId.FLASHLIGHT) {
            val isGun = heldItem == ItemId.WOODEN_TRANQ_GUN
            val recoilFrac = (gunRecoil / 0.28f).coerceIn(0f, 1f)
            val reloadWave = if (gunReload > 0f) sin(PI.toFloat() * (gunReload / 0.95f).coerceIn(0f, 1f)) else 0f

            ms.push()
            val posX = if (isGun) 0.24f - bobX * 0.7f else 0.28f - bobX
            val posY = if (isGun) -0.20f - bobY * 0.7f - reloadWave * 0.12f else -0.24f - bobY
            val posZ = if (isGun) -0.42f + recoilFrac * 0.07f else -0.44f
            ms.translate(posX, posY, posZ)
            ms.rotateY(if (isGun) -5f + reloadWave * 28f else -12f)
            ms.rotateX(if (isGun) recoilFrac * 18f - reloadWave * 30f else -12f)
            setSpecPower(0.45f)
            drawLocalBox(TextureKind.PLAYER_SLEEVE, 0.04f, -0.14f, 0.14f, 0.09f, 0.09f, 0.26f, 0.85f, 0.85f, 0.90f)
            drawLocalSphere(TextureKind.PLAYER_SKIN, 0f, -0.04f, 0.02f, 0.092f, 0.090f, 0.108f, 1.0f, 0.96f, 0.92f)
            drawHeldItemProp(heldItem, loadedDarts, gunRecoil)
            ms.pop()
        }
    }

    private fun drawHeldItemProp(item: ItemId, loadedDarts: Int, gunRecoil: Float = 0f) {
        when (item) {
            ItemId.WOODEN_TRANQ_GUN -> {
                // Masterwork Carved-Walnut & Brass Pneumatic Wooden-Dart Tranquilizer Pistol (2-dart breech)
                // Ergonomic contoured walnut pistol grip + brass pommel cap
                drawLocalBox(TextureKind.DARK_WOOD, 0f, -0.025f, 0.015f, 0.052f, 0.125f, 0.068f, 0.86f, 0.72f, 0.58f)
                setSpecPower(0.72f)
                drawLocalBox(TextureKind.GOLD_BRASS, 0f, -0.092f, 0.018f, 0.056f, 0.018f, 0.072f, 1.0f, 0.88f, 0.46f)
                // Brass trigger guard & curved trigger
                drawLocalBox(TextureKind.GOLD_BRASS, 0f, 0.008f, -0.055f, 0.016f, 0.044f, 0.070f, 0.96f, 0.82f, 0.42f)
                drawLocalBox(TextureKind.SAFE_METAL, 0f, 0.020f, -0.046f, 0.010f, 0.032f, 0.014f, 0.92f, 0.94f, 0.98f)
                // Engraved brass breech & receiver frame + rear iron sight
                drawLocalBox(TextureKind.GOLD_BRASS, 0f, 0.058f, -0.055f, 0.066f, 0.072f, 0.175f, 0.98f, 0.86f, 0.44f)
                drawLocalBox(TextureKind.SAFE_METAL, 0f, 0.102f, 0.012f, 0.042f, 0.018f, 0.018f, 0.92f, 0.94f, 0.98f)
                // Side brass pressure gauge dial (left side of receiver)
                ms.push()
                ms.translate(-0.038f, 0.064f, -0.055f)
                ms.rotateZ(90f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0f, 0f, 0f, 0.028f, 0.016f, 0.028f, 1.0f, 0.88f, 0.45f)
                ms.pop()
                // Twin over-under steel pneumatic barrel tubes + brass barrel clamp band
                ms.push()
                ms.translate(0f, 0.076f, -0.195f)
                ms.rotateX(90f)
                drawLocalCyl(TextureKind.SAFE_METAL, 0f, 0f, 0f, 0.034f, 0.25f, 0.034f, 0.84f, 0.88f, 0.94f)
                ms.pop()
                ms.push()
                ms.translate(0f, 0.042f, -0.185f)
                ms.rotateX(90f)
                drawLocalCyl(TextureKind.RUSTED_IRON, 0f, 0f, 0f, 0.028f, 0.23f, 0.028f, 0.72f, 0.76f, 0.82f)
                ms.pop()
                // Carved walnut forearm guard + brass barrel collar
                drawLocalBox(TextureKind.BARREL_WOOD, 0f, 0.022f, -0.165f, 0.048f, 0.032f, 0.17f, 0.92f, 0.76f, 0.56f)
                drawLocalBox(TextureKind.GOLD_BRASS, 0f, 0.056f, -0.255f, 0.052f, 0.078f, 0.024f, 1.0f, 0.88f, 0.46f)
                // Crisp front iron sight blade
                drawLocalBox(TextureKind.SAFE_METAL, 0f, 0.108f, -0.305f, 0.012f, 0.028f, 0.018f, 0.96f, 0.98f, 1.0f)
                // Visible wooden tranquilizer darts loaded in the chamber (up to 2!)
                if (loadedDarts >= 1) {
                    drawLocalBox(TextureKind.BARREL_WOOD, 0f, 0.076f, -0.345f, 0.018f, 0.018f, 0.11f, 0.98f, 0.84f, 0.56f)
                    setUnlit(true)
                    drawLocalBox(TextureKind.ITEM_CYAN, 0f, 0.076f, -0.41f, 0.015f, 0.015f, 0.034f, 0.24f, 1.0f, 0.54f)
                    setUnlit(false)
                }
                if (loadedDarts >= 2) {
                    // Second ready dart seated in right side-feed brass rack
                    drawLocalBox(TextureKind.BARREL_WOOD, 0.042f, 0.072f, -0.12f, 0.017f, 0.017f, 0.14f, 0.98f, 0.84f, 0.56f)
                    setUnlit(true)
                    drawLocalBox(TextureKind.ITEM_CYAN, 0.042f, 0.072f, -0.195f, 0.014f, 0.014f, 0.030f, 0.24f, 1.0f, 0.54f)
                    setUnlit(false)
                }
                // Brief pneumatic emerald-white firing flash at muzzle when firing!
                if (gunRecoil > 0.16f) {
                    val flashScale = ((gunRecoil - 0.16f) / 0.12f).coerceIn(0.2f, 1f)
                    setUnlit(true)
                    drawLocalSphere(TextureKind.ITEM_CYAN, 0f, 0.076f, -0.36f, 0.055f * flashScale, 0.055f * flashScale, 0.08f * flashScale, 0.55f, 1.0f, 0.82f)
                    setUnlit(false)
                }
            }
            ItemId.WOODEN_DART -> {
                drawLocalBox(TextureKind.BARREL_WOOD, 0f, 0.04f, -0.07f, 0.022f, 0.022f, 0.22f, 0.96f, 0.82f, 0.56f)
                drawLocalBox(TextureKind.ITEM_RED, 0f, 0.04f, 0.04f, 0.048f, 0.014f, 0.045f, 0.96f, 0.22f, 0.22f)
                setUnlit(true)
                drawLocalBox(TextureKind.ITEM_CYAN, 0f, 0.04f, -0.19f, 0.016f, 0.016f, 0.045f, 0.26f, 1.0f, 0.54f)
                setUnlit(false)
            }
            ItemId.CELL_KEY, ItemId.RUSTY_KEY, ItemId.OFFICE_KEY,
            ItemId.SAFE_KEY, ItemId.ROAD_KEY, ItemId.MOUNTAIN_GATE_KEY,
            ItemId.MINE_KEY, ItemId.MINE_CONTROL_KEY, ItemId.DEFENSE_KEY -> {
                val (tex, r, g, b) = keyVisual(item)
                drawLocalBox(tex, 0f, 0.04f, -0.06f, 0.024f, 0.024f, 0.18f, r, g, b)
                drawLocalCyl(tex, 0f, 0.04f, 0.035f, 0.072f, 0.024f, 0.072f, r, g, b)
                drawLocalBox(tex, 0f, 0.01f, -0.13f, 0.02f, 0.055f, 0.028f, r, g, b)
                drawLocalBox(tex, 0f, 0.016f, -0.095f, 0.02f, 0.042f, 0.024f, r, g, b)
            }
            ItemId.PLIERS -> {
                drawLocalBox(TextureKind.ITEM_RED, -0.025f, 0.01f, 0.02f, 0.024f, 0.024f, 0.16f, 0.95f, 0.22f, 0.20f)
                drawLocalBox(TextureKind.ITEM_RED, 0.025f, 0.01f, 0.02f, 0.024f, 0.024f, 0.16f, 0.95f, 0.22f, 0.20f)
                drawLocalCyl(TextureKind.SAFE_METAL, 0f, 0.02f, -0.055f, 0.052f, 0.032f, 0.052f, 0.95f, 0.96f, 1.0f)
                drawLocalBox(TextureKind.SAFE_METAL, -0.015f, 0.02f, -0.115f, 0.024f, 0.028f, 0.085f, 0.95f, 0.96f, 1.0f)
                drawLocalBox(TextureKind.SAFE_METAL, 0.015f, 0.02f, -0.115f, 0.024f, 0.028f, 0.085f, 0.95f, 0.96f, 1.0f)
            }
            ItemId.MECHANICAL_HANDLE, ItemId.MINECART_HANDLE -> {
                drawLocalBox(TextureKind.RUSTED_IRON, 0f, 0.05f, -0.04f, 0.035f, 0.035f, 0.24f, 0.9f, 0.85f, 0.8f)
                drawLocalBox(TextureKind.GOLD_BRASS, 0f, 0.05f, -0.16f, 0.14f, 0.036f, 0.036f, 1.0f, 0.86f, 0.45f)
            }
            ItemId.BLAST_CHARGE -> {
                drawLocalBox(TextureKind.ITEM_RED, 0f, 0.05f, -0.06f, 0.11f, 0.08f, 0.14f, 0.95f, 0.22f, 0.18f)
                drawLocalBox(TextureKind.RUSTED_IRON, 0f, 0.095f, -0.06f, 0.08f, 0.02f, 0.08f, 0.8f, 0.82f, 0.86f)
                setUnlit(true)
                drawLocalBox(TextureKind.EYE_CRIMSON, 0f, 0.11f, -0.08f, 0.025f, 0.02f, 0.025f, 1.0f, 0.3f, 0.15f)
                setUnlit(false)
            }
            ItemId.DETONATOR_TRIGGER -> {
                drawLocalBox(TextureKind.SAFE_METAL, 0f, 0.04f, -0.05f, 0.09f, 0.12f, 0.07f, 0.82f, 0.86f, 0.92f)
                drawLocalCyl(TextureKind.RUSTED_IRON, -0.035f, 0.13f, -0.06f, 0.012f, 0.10f, 0.012f, 0.78f, 0.80f, 0.85f)
                setUnlit(true)
                drawLocalBox(TextureKind.ITEM_CYAN, 0.01f, 0.115f, -0.05f, 0.04f, 0.035f, 0.04f, 0.25f, 1.0f, 0.62f)
                setUnlit(false)
            }
            ItemId.BATTERY -> {
                drawLocalCyl(TextureKind.ITEM_CYAN, 0f, 0.04f, -0.05f, 0.052f, 0.09f, 0.052f, 0.28f, 0.88f, 0.95f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0f, 0.092f, -0.05f, 0.028f, 0.02f, 0.028f, 1.0f, 0.88f, 0.4f)
            }
            ItemId.FLASHLIGHT -> {}
        }
    }

    // --- ZERO-ALLOCATION HIERARCHICAL JOINT HELPERS ---

    private fun drawTwoSegmentLeg(
        hipX: Float, hipY: Float, hipPitch: Float, kneeFlex: Float,
        thighLen: Float, shinLen: Float, thick: Float,
        tex: TextureKind, r: Float, g: Float, b: Float
    ) {
        ms.push()
        ms.translate(hipX, hipY, 0f)
        ms.rotateX(hipPitch)
        ms.push()
        ms.scale(thick, thighLen, thick)
        drawCallback(anchoredLimb, tex, ms.current(), r, g, b)
        ms.pop()
        ms.translate(0f, -thighLen, 0f)
        ms.rotateX(kneeFlex)
        ms.push()
        ms.scale(thick * 0.86f, shinLen, thick * 0.86f)
        drawCallback(anchoredLimb, tex, ms.current(), r * 0.95f, g * 0.95f, b * 0.95f)
        ms.pop()
        drawLocalBox(tex, 0f, -shinLen + 0.02f, 0.045f, 0.11f * thick.coerceAtMost(1.25f), 0.07f, 0.20f, r * 0.78f, g * 0.78f, b * 0.80f)
        ms.pop()
    }

    private fun drawSimpleTwoSegmentArm(
        shX: Float, shY: Float, shPitch: Float, elbowPitch: Float,
        upperLen: Float, foreLen: Float, thick: Float,
        sleeveTex: TextureKind, handTex: TextureKind,
        r: Float, g: Float, b: Float
    ) {
        ms.push()
        ms.translate(shX, shY, 0f)
        ms.rotateX(shPitch)
        ms.push()
        ms.scale(thick, upperLen, thick)
        drawCallback(anchoredLimb, sleeveTex, ms.current(), r, g, b)
        ms.pop()
        ms.translate(0f, -upperLen, 0f)
        ms.rotateX(elbowPitch)
        ms.push()
        ms.scale(thick * 0.86f, foreLen, thick * 0.86f)
        drawCallback(anchoredLimb, sleeveTex, ms.current(), r * 0.96f, g * 0.96f, b * 0.96f)
        ms.pop()
        drawLocalSphere(handTex, 0f, -foreLen - 0.02f, 0.01f, 0.095f * thick, 0.105f * thick, 0.095f * thick, 0.96f, 0.92f, 0.86f)
        ms.pop()
    }

    private fun drawLocalBox(tex: TextureKind, ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        ms.push()
        ms.translate(ox, oy, oz)
        ms.scale(sx, sy, sz)
        drawCallback(unitCube, tex, ms.current(), r, g, b)
        ms.pop()
    }

    private fun drawLocalSphere(tex: TextureKind, ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        ms.push()
        ms.translate(ox, oy, oz)
        ms.scale(sx, sy, sz)
        drawCallback(unitSphere, tex, ms.current(), r, g, b)
        ms.pop()
    }

    private fun drawLocalCyl(tex: TextureKind, ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        ms.push()
        ms.translate(ox, oy, oz)
        ms.scale(sx, sy, sz)
        drawCallback(unitCylinder, tex, ms.current(), r, g, b)
        ms.pop()
    }

    private fun keyVisual(item: ItemId): QuadTex = when (item) {
        ItemId.DEFENSE_KEY -> QuadTex(TextureKind.ITEM_RED, 1.0f, 0.24f, 0.22f)
        ItemId.MOUNTAIN_GATE_KEY -> QuadTex(TextureKind.GOLD_BRASS, 1.0f, 0.88f, 0.35f)
        ItemId.MINE_CONTROL_KEY -> QuadTex(TextureKind.ITEM_CYAN, 0.35f, 0.92f, 1.0f)
        ItemId.MINE_KEY -> QuadTex(TextureKind.RUSTED_IRON, 0.88f, 0.62f, 0.42f)
        ItemId.SAFE_KEY -> QuadTex(TextureKind.ITEM_GOLD, 1.0f, 0.78f, 0.28f)
        ItemId.ROAD_KEY -> QuadTex(TextureKind.SAFE_METAL, 0.92f, 0.94f, 1.0f)
        else -> QuadTex(TextureKind.GOLD_BRASS, 0.96f, 0.84f, 0.50f)
    }

    private data class QuadTex(val tex: TextureKind, val r: Float, val g: Float, val b: Float)
}
