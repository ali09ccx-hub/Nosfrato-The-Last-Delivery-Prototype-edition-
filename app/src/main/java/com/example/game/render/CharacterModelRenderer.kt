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
 * High-Detail Zero-Allocation Articulated Character & Viewmodel Renderer
 * for NOSFERATO: LAST DELIVERY — ALPHA 1.
 *
 * Features:
 * - Imposing, realistic horror character scales (1.96m–2.78m) towering over the player
 * - Anatomically sculpted multi-ring torsos, organic heads, rounded deltoid shoulder caps,
 *   spherical elbow/knee joints, sculpted boots, and articulated hands (ZERO shoulder detachment!)
 * - Grounded soft radial contact drop shadows beneath every standing & tranquilized character
 * - Full flat-on-floor tranquilized collapse pose + 4-variant inspection & role animations
 * - Camera-locked first-person hands with smooth responsive look sway & detailed held tools/weapon
 */
class CharacterModelRenderer(
    private val drawCallback: (Mesh, TextureKind, FloatArray, Float, Float, Float) -> Unit,
    private val drawAlphaCallback: (Mesh, TextureKind, FloatArray, Float, Float, Float, Float) -> Unit,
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
    private lateinit var broadTorso: Mesh
    private lateinit var sculptedBoot: Mesh
    private lateinit var sculptedHand: Mesh
    private lateinit var firstPersonRightHand: Mesh
    private lateinit var clawedHand: Mesh
    private lateinit var nosferatuHeadMesh: Mesh
    private lateinit var humanHeadMesh: Mesh
    private lateinit var nosferatuCollar: Mesh
    private lateinit var sculptedCape: Mesh
    private lateinit var sculptedToque: Mesh
    private lateinit var sculptedCleaverBlade: Mesh
    private lateinit var skeletonRibcageMesh: Mesh
    private lateinit var skeletonSkullMesh: Mesh
    private lateinit var batWing: Mesh
    private lateinit var contactShadowMesh: Mesh

    fun buildMeshes() {
        val c = MeshBuilder(); c.addBox(0f, 0f, 0f, 1f, 1f, 1f); unitCube = c.build()
        val sp = MeshBuilder(); sp.addSphere(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, stacks = 6, slices = 8); unitSphere = sp.build()
        val cy = MeshBuilder(); cy.addCylinder(0f, 0f, 0f, 0.5f, 0.5f, 1f, 8); unitCylinder = cy.build()

        val lm = MeshBuilder(); lm.addAnchoredLimb(length = 1.0f, rTop = 0.088f, rBot = 0.068f, sides = 8); anchoredLimb = lm.build()
        val sk = MeshBuilder(); sk.addCylinder(0f, 0f, 0f, radiusBottom = 0.36f, radiusTop = 0.22f, height = 0.90f, sides = 10); coatSkirtFlared = sk.build()

        // Smooth anatomically sculpted multi-ring torsos facing +Z with rounded shoulders & pectoral/dorsal relief
        val tt = MeshBuilder()
        tt.addSculptedTorsoMesh(chestW = 0.50f, waistW = 0.35f, height = 0.68f, chestD = 0.29f, waistD = 0.24f, sides = 12)
        taperedTorso = tt.build()

        val bt = MeshBuilder()
        bt.addSculptedTorsoMesh(chestW = 0.72f, waistW = 0.76f, height = 0.74f, chestD = 0.48f, waistD = 0.54f, sides = 12)
        broadTorso = bt.build()

        val boot = MeshBuilder(); boot.addSculptedBootMesh(); sculptedBoot = boot.build()
        val hand = MeshBuilder(); hand.addSculptedHandMesh(clawed = false); sculptedHand = hand.build()
        val fpHand = MeshBuilder(); fpHand.addFirstPersonRightHandMesh(); firstPersonRightHand = fpHand.build()
        val claw = MeshBuilder(); claw.addSculptedHandMesh(clawed = true); clawedHand = claw.build()

        // Continuous multi-ring lofted organic heads built natively facing +Z (ZERO 180-deg flip or inversion!)
        val nh = MeshBuilder()
        nh.addSculptedHeadMesh(width = 0.28f, height = 0.37f, depth = 0.30f, pointedEars = true, sides = 14)
        nosferatuHeadMesh = nh.build()

        val hh = MeshBuilder()
        hh.addSculptedHeadMesh(width = 0.27f, height = 0.33f, depth = 0.28f, pointedEars = false, sides = 14)
        humanHeadMesh = hh.build()

        // High aristocratic standing gothic cloak collar + sculpted draped billowing vampire cape
        val col = MeshBuilder()
        col.addFrustumBox(0f, 0.11f, -0.10f, botW = 0.28f, botD = 0.048f, topW = 0.38f, topD = 0.042f, height = 0.24f, topZOffset = -0.025f)
        col.addFrustumBox(-0.16f, 0.095f, -0.015f, botW = 0.048f, botD = 0.18f, topW = 0.042f, topD = 0.16f, height = 0.21f)
        col.addFrustumBox(0.16f, 0.095f, -0.015f, botW = 0.048f, botD = 0.18f, topW = 0.042f, topD = 0.16f, height = 0.21f)
        nosferatuCollar = col.build()

        val cape = MeshBuilder(); cape.addSculptedCapeMesh(cols = 7, rows = 4); sculptedCape = cape.build()
        val toque = MeshBuilder(); toque.addSculptedToqueMesh(sides = 12); sculptedToque = toque.build()
        val cleaver = MeshBuilder(); cleaver.addSculptedCleaverBladeMesh(); sculptedCleaverBlade = cleaver.build()

        // Unified sculpted Skeleton Ribcage + continuous lofted Gothic Skull (facing +Z)
        val sRib = MeshBuilder(); sRib.addSkeletonRibcageMesh(sides = 12); skeletonRibcageMesh = sRib.build()
        val sSku = MeshBuilder(); sSku.addSkeletonSkullMesh(sides = 14); skeletonSkullMesh = sSku.build()

        val bw = MeshBuilder()
        bw.addBox(0.12f, 0f, 0f, 0.24f, 0.018f, 0.14f)
        bw.addFrustumBox(0.28f, 0.015f, -0.02f, 0.16f, 0.12f, 0.04f, 0.05f, 0.018f)
        batWing = bw.build()

        val sh = MeshBuilder(); sh.addFloorShadowQuad(); contactShadowMesh = sh.build()
    }

    fun drawEnemy(enemy: EnemyEntity, timeSec: Float, cuteSpiderMode: Boolean = false) {
        drawEnemyShadow(enemy)
        drawEnemyOpaque(enemy, timeSec, cuteSpiderMode)
    }

    fun drawEnemyOpaque(enemy: EnemyEntity, timeSec: Float, cuteSpiderMode: Boolean = false) {
        val baseY = ManorMap.groundElevationAt(enemy.floor, enemy.x, enemy.z)
        val scale = characterScale(enemy.type)
        when (enemy.type) {
            EnemyType.NOSFERATU -> drawNosferatu(enemy, baseY, scale, timeSec)
            EnemyType.OLD_ASSISTANT -> drawOldAssistant(enemy, baseY, scale, timeSec)
            EnemyType.SKELETON_MAIN,
            EnemyType.SKELETON_SECOND,
            EnemyType.SKELETON_GARDEN -> drawSkeleton(enemy, baseY, scale, timeSec)
            EnemyType.FAT_COOK -> drawFatCook(enemy, baseY, scale, timeSec)
            EnemyType.MAD_SCIENTIST -> drawMadScientist(enemy, baseY, scale, timeSec)
            EnemyType.MINE_GIANT -> drawMineGiant(enemy, baseY, scale, timeSec)
            EnemyType.MAZE_SPIDER -> drawMazeSpider(enemy, baseY, scale, timeSec, cuteSpiderMode)
            EnemyType.NOSFERATU_GHOST -> drawNosferatuGhost(enemy, baseY, scale, timeSec)
        }
    }

    fun drawEnemyShadow(enemy: EnemyEntity) {
        val baseY = ManorMap.groundElevationAt(enemy.floor, enemy.x, enemy.z)
        val scale = characterScale(enemy.type)
        drawCharacterContactShadow(enemy, baseY, scale)
    }

    private fun characterScale(type: EnemyType): Float = when (type) {
        EnemyType.NOSFERATU -> 1.18f       // ~2.28m towering aristocrat
        EnemyType.OLD_ASSISTANT -> 1.12f   // ~1.98m hunched caretaker
        EnemyType.SKELETON_MAIN,
        EnemyType.SKELETON_SECOND,
        EnemyType.SKELETON_GARDEN -> 1.12f // ~2.06m tall eerie skeleton
        EnemyType.FAT_COOK -> 1.16f        // ~2.14m broad imposing butcher
        EnemyType.MAD_SCIENTIST -> 1.12f   // ~1.98m lanky manic scientist
        EnemyType.MINE_GIANT -> 1.54f      // ~2.78m colossal mine horror
        EnemyType.MAZE_SPIDER -> 1.10f     // Wide menacing Yellow Maze spider
        EnemyType.NOSFERATU_GHOST -> 1.18f // Flying glowing emerald ghost
    }

    private fun drawCharacterContactShadow(e: EnemyEntity, baseY: Float, scale: Float) {
        ms.loadIdentity()
        if (e.aiState == EnemyAiState.TRANQUILIZED) {
            val yawDeg = e.yaw * (180f / PI.toFloat())
            ms.translate(e.x, baseY + 0.014f, e.z)
            ms.rotateY(yawDeg)
            ms.translate(0f, 0f, -0.35f * scale)
            ms.scale(0.95f * scale, 1f, 1.85f * scale)
            drawAlphaCallback(contactShadowMesh, TextureKind.CONTACT_SHADOW, ms.current(), 0.02f, 0.02f, 0.04f, 0.62f)
        } else {
            val spread = if (e.type == EnemyType.FAT_COOK || e.type == EnemyType.MINE_GIANT) 1.05f else 0.84f
            ms.translate(e.x, baseY + 0.014f, e.z)
            ms.scale(spread * scale, 1f, spread * scale)
            drawAlphaCallback(contactShadowMesh, TextureKind.CONTACT_SHADOW, ms.current(), 0.02f, 0.02f, 0.04f, 0.66f)
        }
    }

    private fun applyRootTransform(
        e: EnemyEntity,
        baseY: Float,
        scale: Float,
        bob: Float,
        extraY: Float = 0f,
        timeSec: Float = 0f
    ) {
        val yawDeg = e.yaw * (180f / PI.toFloat())
        ms.loadIdentity()
        if (e.aiState == EnemyAiState.TRANQUILIZED) {
            // Collapsed flat onto the floor until tranquilizer wears off
            ms.translate(e.x, baseY + 0.16f * scale, e.z)
            ms.rotateY(yawDeg)
            ms.rotateX(-88f)
            ms.scale(scale, scale, scale)
            ms.translate(0f, -0.82f, 0f)
        } else {
            ms.translate(e.x, baseY + (bob + extraY) * scale, e.z)
            ms.rotateY(yawDeg)
            if (e.aiState == EnemyAiState.STUNNED) {
                ms.rotateZ(sin(timeSec * 18f) * 6f)
            }
            ms.scale(scale, scale, scale)
        }
    }

    /**
     * Computes distinct multi-variant INSPECTION head/torso/arm choreography:
     * Variant 0: Sharp look right -> left -> glance over right shoulder
     * Variant 1: Slow wary lean forward -> sweep left -> behind over left shoulder
     * Variant 2: High alert chin-up sniff/listen -> rapid double check left/right
     * Variant 3: Stalker crouch-hunch peer -> wide 180 over-shoulder sweep
     */
    private fun inspectionKinematics(
        e: EnemyEntity,
        timeSec: Float
    ): InspectionPose {
        if (e.aiState != EnemyAiState.INSPECTING) {
            return InspectionPose(
                headYawDeg = e.headYaw * (180f / PI.toFloat()),
                headPitchDeg = 0f,
                torsoYawDeg = 0f,
                torsoLeanDeg = 0f,
                armRaiseDeg = 0f
            )
        }
        val t = timeSec * 1.45f + (e.id.hashCode() and 7) * 0.4f
        val phase = (t % 4.0f) / 4.0f
        return when (e.inspectionVariant % 4) {
            0 -> {
                val hYaw = when {
                    phase < 0.28f -> sin(phase / 0.28f * PI.toFloat() * 0.5f) * 60f
                    phase < 0.58f -> cos((phase - 0.28f) / 0.30f * PI.toFloat()) * 60f
                    phase < 0.84f -> -60f + ((phase - 0.58f) / 0.26f) * 145f
                    else -> (1f - (phase - 0.84f) / 0.16f) * 85f
                }
                InspectionPose(hYaw, sin(t * 2f) * 6f, hYaw * 0.34f, 4f, 16f)
            }
            1 -> {
                val hYaw = when {
                    phase < 0.30f -> -sin(phase / 0.30f * PI.toFloat() * 0.5f) * 66f
                    phase < 0.65f -> -66f - sin((phase - 0.30f) / 0.35f * PI.toFloat()) * 32f
                    else -> -66f * (1f - (phase - 0.65f) / 0.35f)
                }
                InspectionPose(hYaw, 8f + sin(t * 1.6f) * 5f, hYaw * 0.38f, 10f, 22f)
            }
            2 -> {
                val hYaw = sin(t * 2.8f) * 56f
                InspectionPose(hYaw, -10f + sin(t * 1.9f) * 7f, hYaw * 0.26f, -3f, 10f)
            }
            else -> {
                val hYaw = sin(t * 1.3f) * 80f
                InspectionPose(hYaw, 10f, hYaw * 0.42f, 12f, 26f)
            }
        }
    }

    private data class InspectionPose(
        val headYawDeg: Float,
        val headPitchDeg: Float,
        val torsoYawDeg: Float,
        val torsoLeanDeg: Float,
        val armRaiseDeg: Float
    )

    // =========================================================================
    // 1. NOSFERATU — Towering 2.28m Aristocratic Vampire (Count Orlok silhouette)
    // =========================================================================
    private fun drawNosferatu(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        val attacking = e.aiState == EnemyAiState.DETECTED
        val speedNorm = if (asleep) 0f else if (chasing) 1f else if (e.aiState == EnemyAiState.PATROL || e.aiState == EnemyAiState.INVESTIGATE || e.aiState == EnemyAiState.SEARCH) 0.58f else 0f
        val stride = sin(e.animPhase) * (if (chasing) 32f else 18f) * speedNorm
        val bob = if (asleep) 0f else abs(sin(e.animPhase)) * 0.042f * speedNorm
        val insp = inspectionKinematics(e, timeSec)
        val dashTilt = (e.dodgeFlashTimer / 0.45f).coerceIn(0f, 1f) * 24f

        applyRootTransform(e, baseY, scale, bob, timeSec = timeSec)
        if (!asleep && dashTilt > 0.1f) {
            ms.rotateZ(dashTilt)
        }
        setSpecPower(0.32f)

        // Long dark wool legs + realistic gothic leather boots
        val lHip = if (asleep) 6f else stride
        val rHip = if (asleep) -4f else -stride
        val lKnee = if (asleep) 10f else (-stride).coerceAtLeast(0f) * 0.72f
        val rKnee = if (asleep) 8f else stride.coerceAtLeast(0f) * 0.72f
        drawTwoSegmentLeg(-0.12f, 0.90f, lHip, lKnee, 0.44f, 0.41f, 0.88f, TextureKind.VAMPIRE_COAT, 0.78f, 0.78f, 0.86f)
        drawTwoSegmentLeg(0.12f, 0.90f, rHip, rKnee, 0.44f, 0.41f, 0.88f, TextureKind.VAMPIRE_COAT, 0.78f, 0.78f, 0.86f)

        // Continuous pelvis bridge + flared Victorian coat skirt (zero waist seam when leaning!)
        drawLocalSphere(TextureKind.VAMPIRE_COAT, 0f, 0.88f, 0f, 0.40f, 0.22f, 0.28f, 0.86f, 0.86f, 0.94f)
        ms.push()
        ms.translate(0f, 0.56f, 0f)
        ms.scale(0.98f, 0.98f, 0.84f)
        drawCallback(coatSkirtFlared, TextureKind.VAMPIRE_COAT, ms.current(), 0.88f, 0.88f, 0.96f)
        ms.pop()

        // Smooth anatomically sculpted upper torso (broad rounded shoulders, tapered waist, live breathing + spine twist)
        val breath = if (asleep) 0f else sin(timeSec * 2.4f + e.x) * 0.026f
        ms.push()
        ms.translate(0f, 0.88f + breath * 0.22f, 0f)
        val torsoLean = if (asleep) 0f else (if (chasing) 14f else 5f) + insp.torsoLeanDeg
        ms.rotateX(torsoLean)
        ms.rotateY(if (asleep) 0f else insp.torsoYawDeg - stride * 0.28f)
        ms.rotateZ(if (asleep) 0f else sin(e.animPhase) * 2.6f * speedNorm)

        // Sculpted main frock coat chest & sloped trapezius + draped nocturnal shoulder mantle
        ms.push()
        ms.scale(1.06f + breath * 0.45f, 1.02f + breath * 0.35f, 1.02f + breath * 0.6f)
        drawCallback(taperedTorso, TextureKind.VAMPIRE_COAT, ms.current(), 0.90f, 0.90f, 0.98f)
        ms.pop()
        drawLocalSphere(TextureKind.VAMPIRE_COAT, 0f, 0.57f, -0.02f, 0.54f, 0.22f, 0.30f, 0.82f, 0.82f, 0.90f)
        // Draped sculpted billowing vampire cape anchored at shoulders with dynamic speed/dash flow
        ms.push()
        ms.translate(0f, 0.58f, -0.10f)
        val capeBillow = if (asleep) -3f else (-6f - speedNorm * 16f - dashTilt * 0.45f + sin(timeSec * 5.8f + e.animPhase) * (2.5f + speedNorm * 4.5f))
        ms.rotateX(capeBillow)
        ms.scale(1.06f, 1.04f, 1.0f)
        drawCallback(sculptedCape, TextureKind.VAMPIRE_COAT, ms.current(), 0.72f, 0.72f, 0.82f)
        ms.pop()

        // Tailored Victorian coat lapels, inner crimson-black waistcoat & antique brass buttons
        drawLocalBox(TextureKind.VAMPIRE_HAIR, 0f, 0.34f, 0.132f, 0.11f, 0.46f, 0.03f, 0.38f, 0.08f, 0.12f)
        drawLocalBox(TextureKind.VAMPIRE_COAT, -0.09f, 0.42f, 0.138f, 0.075f, 0.32f, 0.025f, 0.82f, 0.82f, 0.90f)
        drawLocalBox(TextureKind.VAMPIRE_COAT, 0.09f, 0.42f, 0.138f, 0.075f, 0.32f, 0.025f, 0.82f, 0.82f, 0.90f)
        drawLocalBox(TextureKind.DARK_WOOD, 0f, 0.06f, 0f, 0.36f, 0.065f, 0.24f, 0.42f, 0.34f, 0.30f)
        setSpecPower(0.85f)
        drawLocalBox(TextureKind.GOLD_BRASS, 0f, 0.06f, 0.124f, 0.065f, 0.052f, 0.025f, 0.88f, 0.78f, 0.50f)
        for (row in 0..2) {
            val by = 0.22f + row * 0.12f
            drawLocalSphere(TextureKind.GOLD_BRASS, -0.055f, by, 0.145f, 0.022f, 0.022f, 0.018f, 0.86f, 0.76f, 0.50f)
            drawLocalSphere(TextureKind.GOLD_BRASS, 0.055f, by, 0.145f, 0.022f, 0.022f, 0.018f, 0.86f, 0.76f, 0.50f)
        }
        setSpecPower(0.32f)

        // Regal high flared collar hugging the neck seamlessly
        ms.push()
        ms.translate(0f, 0.60f, -0.01f)
        drawCallback(nosferatuCollar, TextureKind.VAMPIRE_COAT, ms.current(), 0.84f, 0.84f, 0.94f)
        ms.pop()

        // Anatomically deeply-seated arms with large overlapping deltoid shoulder caps (ZERO separation at any angle!)
        val armLBase = if (asleep) 12f else if (attacking) -82f else if (chasing) -62f + sin(timeSec * 8f) * 14f else -14f - stride * 0.65f - insp.armRaiseDeg
        val armRBase = if (asleep) -8f else if (attacking) -82f else if (chasing) -60f - sin(timeSec * 8f) * 14f else -14f + stride * 0.65f - insp.armRaiseDeg * 0.5f
        val elbowBend = if (asleep) -16f else if (attacking) -26f else if (chasing) -32f else -46f - insp.armRaiseDeg * 0.3f

        for (side in -1..1 step 2) {
            val isLeft = side < 0
            drawAnatomicalArm(
                shX = side * 0.215f,
                shY = 0.555f,
                shZ = 0.0f,
                shPitch = if (isLeft) armLBase else armRBase,
                shRollOut = side * (if (chasing) 14f else if (attacking) 22f else 7f),
                elbowPitch = elbowBend,
                upperLen = 0.35f,
                foreLen = 0.34f,
                thick = 0.88f,
                shoulderRadius = 0.105f,
                sleeveTex = TextureKind.VAMPIRE_COAT,
                handTex = TextureKind.VAMPIRE_SKIN,
                sleeveR = 0.88f, sleeveG = 0.88f, sleeveB = 0.96f,
                handR = 0.92f, handG = 0.94f, handB = 0.88f,
                useClaws = true,
                cuffTex = TextureKind.VAMPIRE_HAIR
            )
        }

        // Deeply seated pale cadaverous neck & sculpted organic Count Orlok head (zero neck gap!)
        drawLocalCyl(TextureKind.VAMPIRE_SKIN, 0f, 0.70f, 0.01f, 0.125f, 0.24f, 0.125f, 0.88f, 0.90f, 0.85f)
        ms.push()
        ms.translate(0f, 0.73f, 0.018f)
        ms.rotateY(if (asleep) 16f else insp.headYawDeg)
        ms.rotateX(if (asleep) 12f else (if (chasing) -6f else 3f) + insp.headPitchDeg)

        drawCallback(nosferatuHeadMesh, TextureKind.VAMPIRE_SKIN, ms.current(), 0.94f, 0.96f, 0.90f)

        // Deep blackened skeletal eye hollows + sinister narrow crimson glints
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, -0.056f, 0.188f, 0.114f, 0.078f, 0.058f, 0.048f, 0.16f, 0.14f, 0.18f)
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, 0.056f, 0.188f, 0.114f, 0.078f, 0.058f, 0.048f, 0.16f, 0.14f, 0.18f)
        if (!asleep) {
            setUnlit(true)
            drawLocalSphere(TextureKind.EYE_CRIMSON, -0.056f, 0.188f, 0.138f, 0.026f, 0.022f, 0.018f, 1.0f, 0.82f, 0.82f)
            drawLocalSphere(TextureKind.EYE_CRIMSON, 0.056f, 0.188f, 0.138f, 0.026f, 0.022f, 0.018f, 1.0f, 0.82f, 0.82f)
            setUnlit(false)
        }
        // Snarling animated mouth cavity & twin razor-sharp fangs (roars open during chase/attack!)
        val snarlPulse = if (attacking || chasing) abs(sin(timeSec * 9.5f)) * 0.024f else 0f
        val mouthOpen = if (attacking) 0.062f + snarlPulse else if (chasing) 0.044f + snarlPulse else 0.018f
        drawLocalBox(TextureKind.VAMPIRE_HAIR, 0f, 0.088f - mouthOpen * 0.15f, 0.125f, 0.108f, mouthOpen, 0.032f, 0.24f, 0.04f, 0.06f)
        drawLocalCyl(TextureKind.BONE, -0.027f, 0.092f, 0.135f, 0.012f, 0.038f, 0.012f, 1.0f, 0.98f, 0.94f)
        drawLocalCyl(TextureKind.BONE, 0.027f, 0.092f, 0.135f, 0.012f, 0.038f, 0.012f, 1.0f, 0.98f, 0.94f)
        ms.pop() // head
        ms.pop() // torso
    }

    // =========================================================================
    // 2. OLD ASSISTANT — 1.98m Hunched Caretaker with Victorian Coat & Brass Lantern
    // =========================================================================
    private fun drawOldAssistant(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        val speedNorm = if (asleep) 0f else if (chasing) 1f else if (e.aiState == EnemyAiState.PATROL || e.aiState == EnemyAiState.INVESTIGATE || e.aiState == EnemyAiState.SEARCH) 0.58f else 0f
        val stride = sin(e.animPhase) * (if (chasing) 26f else 15f) * speedNorm
        val bob = if (asleep) 0f else abs(sin(e.animPhase)) * 0.036f * speedNorm
        val insp = inspectionKinematics(e, timeSec)

        applyRootTransform(e, baseY, scale, bob, timeSec = timeSec)
        setSpecPower(0.24f)

        drawTwoSegmentLeg(-0.115f, 0.84f, if (asleep) 5f else stride, if (asleep) 8f else (-stride).coerceAtLeast(0f) * 0.65f, 0.41f, 0.39f, 0.85f, TextureKind.SERVANT_GARB, 0.72f, 0.68f, 0.65f)
        drawTwoSegmentLeg(0.115f, 0.84f, if (asleep) -5f else -stride, if (asleep) 6f else stride.coerceAtLeast(0f) * 0.65f, 0.41f, 0.39f, 0.85f, TextureKind.SERVANT_GARB, 0.72f, 0.68f, 0.65f)

        // Continuous pelvis bridge + tailored long caretaker coat skirt
        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0.83f, 0f, 0.38f, 0.20f, 0.26f, 0.84f, 0.80f, 0.74f)
        ms.push()
        ms.translate(0f, 0.54f, 0f)
        ms.scale(0.90f, 0.76f, 0.78f)
        drawCallback(coatSkirtFlared, TextureKind.SERVANT_GARB, ms.current(), 0.84f, 0.80f, 0.74f)
        ms.pop()

        val breathA = if (asleep) 0f else sin(timeSec * 2.2f + e.z) * 0.022f
        ms.push()
        ms.translate(0f, 0.83f + breathA * 0.2f, 0f)
        ms.rotateX(if (asleep) 0f else (if (chasing) 24f else 16f) + insp.torsoLeanDeg * 0.65f)
        ms.rotateY(if (asleep) 0f else insp.torsoYawDeg - stride * 0.26f)
        ms.rotateZ(if (asleep) 0f else sin(e.animPhase) * 2.4f * speedNorm)

        // Hunched sculpted caretaker torso + shawl collar + buttoned waistcoat
        ms.push()
        ms.scale(0.98f + breathA * 0.4f, 0.96f + breathA * 0.3f, 1.02f + breathA * 0.5f)
        drawCallback(taperedTorso, TextureKind.SERVANT_GARB, ms.current(), 0.88f, 0.84f, 0.78f)
        ms.pop()
        // Hunched elderly upper-back shoulder mantle
        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0.54f, -0.05f, 0.50f, 0.26f, 0.30f, 0.76f, 0.72f, 0.68f)
        // White linen cravat & buttoned waistcoat front
        drawLocalBox(TextureKind.FABRIC_LINEN, 0f, 0.54f, 0.125f, 0.10f, 0.14f, 0.03f, 0.86f, 0.84f, 0.78f)
        drawLocalBox(TextureKind.DARK_WOOD, 0f, 0.08f, 0f, 0.35f, 0.06f, 0.23f, 0.40f, 0.30f, 0.22f)

        // Left arm seated deeply INSIDE sculpted shoulder (shX = -0.205f)
        drawAnatomicalArm(
            shX = -0.205f, shY = 0.53f, shZ = 0.01f,
            shPitch = if (asleep) 10f else -stride * 0.75f - insp.armRaiseDeg * 0.4f,
            shRollOut = -8f,
            elbowPitch = if (asleep) -15f else -28f,
            upperLen = 0.32f, foreLen = 0.30f, thick = 0.85f, shoulderRadius = 0.098f,
            sleeveTex = TextureKind.SERVANT_GARB, handTex = TextureKind.SERVANT_SKIN,
            sleeveR = 0.86f, sleeveG = 0.82f, sleeveB = 0.78f,
            handR = 0.90f, handG = 0.82f, handB = 0.74f
        )

        // Right arm seated deeply INSIDE shoulder (shX = +0.205f) holding rusted brass cage oil lantern
        ms.push()
        ms.translate(0.205f, 0.53f, 0.01f)
        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0f, 0f, 0.195f, 0.195f, 0.185f, 0.86f, 0.82f, 0.78f)
        val lanPitch = if (asleep) 14f else if (e.aiState == EnemyAiState.INSPECTING) -68f + sin(timeSec * 2.4f) * 8f else if (chasing) -60f else -50f
        ms.rotateX(lanPitch)
        ms.rotateZ(7f)
        ms.push()
        ms.scale(0.85f, 0.32f, 0.85f)
        drawCallback(anchoredLimb, TextureKind.SERVANT_GARB, ms.current(), 0.86f, 0.82f, 0.78f)
        ms.pop()
        ms.translate(0f, -0.32f, 0f)
        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0f, 0f, 0.148f, 0.148f, 0.148f, 0.84f, 0.80f, 0.76f)
        ms.rotateX(if (asleep) -12f else -42f)
        ms.push()
        ms.scale(0.76f, 0.30f, 0.76f)
        drawCallback(anchoredLimb, TextureKind.SERVANT_GARB, ms.current(), 0.84f, 0.80f, 0.76f)
        ms.pop()
        ms.push()
        ms.translate(0f, -0.30f, 0f)
        drawCallback(sculptedHand, TextureKind.SERVANT_SKIN, ms.current(), 0.90f, 0.82f, 0.74f)
        ms.pop()
        // Detailed Brass Oil Lantern with realistic pendulum inertia swing
        ms.translate(0f, -0.37f, 0.04f)
        val lanPendulum = if (asleep) 0f else sin(e.animPhase) * 14f * speedNorm + sin(timeSec * 2.2f) * 3.5f
        ms.rotateX(-lanPitch + 42f + lanPendulum)
        ms.rotateZ(if (asleep) 0f else cos(e.animPhase) * 7f * speedNorm)
        setSpecPower(0.85f)
        drawLocalCyl(TextureKind.GOLD_BRASS, 0f, 0.05f, 0f, 0.055f, 0.06f, 0.055f, 0.88f, 0.74f, 0.40f)
        drawLocalCyl(TextureKind.RUSTED_IRON, 0f, -0.02f, 0f, 0.145f, 0.045f, 0.145f, 0.68f, 0.64f, 0.62f)
        drawLocalCyl(TextureKind.RUSTED_IRON, 0f, -0.22f, 0f, 0.135f, 0.045f, 0.135f, 0.68f, 0.64f, 0.62f)
        drawLocalCyl(TextureKind.RUSTED_IRON, -0.062f, -0.12f, 0f, 0.015f, 0.18f, 0.015f, 0.52f, 0.48f, 0.46f)
        drawLocalCyl(TextureKind.RUSTED_IRON, 0.062f, -0.12f, 0f, 0.015f, 0.18f, 0.015f, 0.52f, 0.48f, 0.46f)
        setSpecPower(0.24f)
        setUnlit(true)
        val glow = if (asleep) 0.35f else 0.90f + sin(timeSec * 12f) * 0.10f
        drawLocalCyl(TextureKind.EYE_AMBER, 0f, -0.12f, 0f, 0.095f, 0.16f, 0.095f, 1.0f * glow, 0.82f * glow, 0.35f * glow)
        setUnlit(false)
        ms.pop() // lantern arm

        // Deeply seated neck & aged gaunt horror caretaker head
        drawLocalCyl(TextureKind.SERVANT_SKIN, 0f, 0.63f, 0.025f, 0.120f, 0.22f, 0.120f, 0.86f, 0.78f, 0.70f)
        ms.push()
        ms.translate(0f, 0.66f, 0.042f)
        ms.rotateY(if (asleep) -18f else insp.headYawDeg)
        ms.rotateX(if (asleep) 10f else -10f + insp.headPitchDeg)
        drawCallback(humanHeadMesh, TextureKind.SERVANT_SKIN, ms.current(), 0.92f, 0.86f, 0.80f)
        // Thinning silver hair wreath + furrowed brows + sunken eye hollows + pale cataract eyes
        drawLocalSphere(TextureKind.SERVANT_HAIR, 0f, 0.21f, -0.055f, 0.25f, 0.17f, 0.21f, 0.86f, 0.86f, 0.90f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, -0.125f, 0.17f, -0.01f, 0.06f, 0.11f, 0.14f, 0.84f, 0.84f, 0.88f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, 0.125f, 0.17f, -0.01f, 0.06f, 0.11f, 0.14f, 0.84f, 0.84f, 0.88f)
        drawLocalBox(TextureKind.SERVANT_HAIR, -0.052f, 0.195f, 0.132f, 0.065f, 0.022f, 0.025f, 0.86f, 0.86f, 0.90f)
        drawLocalBox(TextureKind.SERVANT_HAIR, 0.052f, 0.195f, 0.132f, 0.065f, 0.022f, 0.025f, 0.86f, 0.86f, 0.90f)
        drawLocalBox(TextureKind.SERVANT_HAIR, 0f, 0.095f, 0.136f, 0.10f, 0.026f, 0.028f, 0.82f, 0.82f, 0.86f)
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, -0.052f, 0.168f, 0.116f, 0.064f, 0.048f, 0.042f, 0.18f, 0.16f, 0.18f)
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, 0.052f, 0.168f, 0.116f, 0.064f, 0.048f, 0.042f, 0.18f, 0.16f, 0.18f)
        if (!asleep) {
            setUnlit(true)
            drawLocalSphere(TextureKind.EYE_AMBER, -0.052f, 0.168f, 0.132f, 0.022f, 0.020f, 0.016f, 0.95f, 0.90f, 0.72f)
            drawLocalSphere(TextureKind.EYE_AMBER, 0.052f, 0.168f, 0.132f, 0.022f, 0.020f, 0.016f, 0.95f, 0.90f, 0.72f)
            setUnlit(false)
        }
        ms.pop() // head
        ms.pop() // torso
    }

    // =========================================================================
    // 3. SKELETONS (3 Variants) — 2.06m Anatomically Articulated Bone Guardians
    // =========================================================================
    private fun drawSkeleton(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        val speedNorm = if (asleep) 0f else if (chasing) 1f else if (e.aiState == EnemyAiState.PATROL || e.aiState == EnemyAiState.INVESTIGATE || e.aiState == EnemyAiState.SEARCH) 0.62f else 0f
        val stride = sin(e.animPhase) * (if (chasing) 30f else 18f) * speedNorm
        val rattle = if (asleep) 0f else sin(timeSec * 16f + e.x) * (if (chasing) 4.2f else 1.4f)
        val bob = if (asleep) 0f else abs(sin(e.animPhase)) * 0.038f * speedNorm
        val insp = inspectionKinematics(e, timeSec)
        val isRoyal = e.type == EnemyType.SKELETON_SECOND
        val isGarden = e.type == EnemyType.SKELETON_GARDEN

        val br = if (isGarden) 0.82f else if (isRoyal) 1.0f else 0.95f
        val bg = if (isGarden) 0.90f else if (isRoyal) 0.94f else 0.92f
        val bb = if (isGarden) 0.78f else if (isRoyal) 0.80f else 0.85f

        applyRootTransform(e, baseY, scale, bob, timeSec = timeSec)
        setSpecPower(0.45f)

        // Bony femur & tibia legs with spherical hip/knee/ankle condyles
        drawSkeletonLeg(-0.115f, 0.88f, if (asleep) 8f else stride, if (asleep) 12f else (-stride).coerceAtLeast(0f) * 0.7f, br, bg, bb)
        drawSkeletonLeg(0.115f, 0.88f, if (asleep) -6f else -stride, if (asleep) 10f else stride.coerceAtLeast(0f) * 0.7f, br, bg, bb)

        // Continuous Sculpted Pelvic Iliac Girdle + tattered crypt loin shroud (zero hip gaps!)
        drawLocalSphere(TextureKind.BONE, 0f, 0.88f, 0f, 0.34f, 0.18f, 0.22f, br * 0.94f, bg * 0.94f, bb * 0.94f)
        drawLocalSphere(TextureKind.BONE, -0.115f, 0.87f, 0.01f, 0.13f, 0.14f, 0.14f, br, bg, bb)
        drawLocalSphere(TextureKind.BONE, 0.115f, 0.87f, 0.01f, 0.13f, 0.14f, 0.14f, br, bg, bb)
        ms.push()
        ms.translate(0f, 0.64f, 0f)
        ms.scale(0.66f, 0.56f, 0.58f)
        drawCallback(coatSkirtFlared, TextureKind.VAMPIRE_COAT, ms.current(), 0.42f, 0.40f, 0.44f)
        ms.pop()

        // Unified Sculpted Ribcage & Spine (SINGLE continuous mesh with spine counter-twist!)
        ms.push()
        ms.translate(0f, 0.88f, 0f)
        ms.rotateX(if (asleep) 0f else (if (chasing) 16f else 6f) + insp.torsoLeanDeg)
        ms.rotateY(if (asleep) 0f else insp.torsoYawDeg - stride * 0.30f)
        ms.rotateZ(rattle * 0.5f)

        drawCallback(skeletonRibcageMesh, TextureKind.BONE, ms.current(), br, bg, bb)
        // Tattered crypt burial shoulder mantle wrapping seamlessly around upper torso & sockets
        drawLocalSphere(TextureKind.VAMPIRE_COAT, 0f, 0.57f, -0.025f, 0.48f, 0.19f, 0.27f, 0.38f, 0.36f, 0.42f)

        val reach = if (asleep) 10f else if (chasing) -78f + sin(timeSec * 9f) * 14f else -18f - insp.armRaiseDeg
        for (side in -1..1 step 2) {
            ms.push()
            ms.translate(side * 0.205f, 0.585f, 0.008f)
            // Rounded humeral shoulder head fused directly inside clavicle socket
            drawLocalSphere(TextureKind.BONE, 0f, 0f, 0f, 0.125f, 0.125f, 0.125f, br, bg, bb)
            ms.rotateX(reach + side * stride * 0.48f)
            ms.rotateZ(side * 6f)
            ms.push()
            ms.scale(0.58f, 0.34f, 0.58f)
            drawCallback(anchoredLimb, TextureKind.BONE, ms.current(), br, bg, bb)
            ms.pop()
            ms.translate(0f, -0.34f, 0f)
            drawLocalSphere(TextureKind.BONE, 0f, 0f, 0f, 0.095f, 0.095f, 0.095f, br, bg, bb)
            ms.rotateX(if (asleep) -10f else -36f)
            ms.push()
            ms.scale(0.50f, 0.32f, 0.50f)
            drawCallback(anchoredLimb, TextureKind.BONE, ms.current(), br, bg, bb)
            ms.pop()
            ms.push()
            ms.translate(0f, -0.32f, 0f)
            ms.scale(if (side < 0) -0.92f else 0.92f, 0.96f, 0.78f)
            drawCallback(clawedHand, TextureKind.BONE, ms.current(), br, bg, bb)
            ms.pop()
            ms.pop()
        }

        // Unified Sculpted Continuous Gothic Skull facing +Z with animated jaw chatter!
        ms.push()
        ms.translate(0f, 0.65f, 0.01f)
        ms.rotateY(if (asleep) 20f else insp.headYawDeg)
        ms.rotateX(if (asleep) 14f else insp.headPitchDeg)
        ms.rotateZ(rattle)
        drawCallback(skeletonSkullMesh, TextureKind.BONE, ms.current(), br, bg, bb)
        // Hollow nasal cavity & chattering grimacing teeth slit embedded directly into skull mesh
        val jawChatter = if (!asleep && (chasing || e.aiState == EnemyAiState.INVESTIGATE)) abs(sin(timeSec * 16f)) * 0.024f else 0f
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, 0f, 0.115f, 0.132f, 0.036f, 0.044f, 0.024f, 0.06f, 0.06f, 0.08f)
        drawLocalBox(TextureKind.VAMPIRE_HAIR, 0f, 0.065f - jawChatter * 0.3f, 0.128f, 0.105f, 0.022f + jawChatter, 0.024f, 0.06f, 0.06f, 0.08f)
        // Deep blackened hollow eye orbits + tiny haunting glowing sparks
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, -0.056f, 0.175f, 0.114f, 0.072f, 0.062f, 0.048f, 0.05f, 0.05f, 0.07f)
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, 0.056f, 0.175f, 0.114f, 0.072f, 0.062f, 0.048f, 0.05f, 0.05f, 0.07f)
        if (!asleep) {
            setUnlit(true)
            val eyeTex = if (isRoyal) TextureKind.EYE_CRIMSON else TextureKind.EYE_AMBER
            drawLocalSphere(eyeTex, -0.056f, 0.175f, 0.136f, 0.020f, 0.020f, 0.018f, 1.0f, 0.82f, 0.40f)
            drawLocalSphere(eyeTex, 0.056f, 0.175f, 0.136f, 0.020f, 0.020f, 0.018f, 1.0f, 0.82f, 0.40f)
            setUnlit(false)
        }
        if (isRoyal) {
            setSpecPower(0.90f)
            drawLocalCyl(TextureKind.GOLD_BRASS, 0f, 0.315f, -0.01f, 0.22f, 0.075f, 0.22f, 1.0f, 0.88f, 0.38f)
            for (pt in 0..3) {
                val a = pt * PI.toFloat() * 0.5f
                drawLocalBox(TextureKind.GOLD_BRASS, cos(a) * 0.095f, 0.365f, -0.01f + sin(a) * 0.095f, 0.032f, 0.055f, 0.032f, 1.0f, 0.90f, 0.42f)
            }
            setSpecPower(0.45f)
        }
        ms.pop() // skull
        ms.pop() // spine
    }

    private fun drawSkeletonLeg(hipX: Float, hipY: Float, hipPitch: Float, kneeFlex: Float, br: Float, bg: Float, bb: Float) {
        ms.push()
        ms.translate(hipX, hipY, 0f)
        drawLocalSphere(TextureKind.BONE, 0f, 0f, 0f, 0.115f, 0.115f, 0.115f, br, bg, bb)
        ms.rotateX(hipPitch)
        ms.push()
        ms.scale(0.60f, 0.44f, 0.60f)
        drawCallback(anchoredLimb, TextureKind.BONE, ms.current(), br, bg, bb)
        ms.pop()
        ms.translate(0f, -0.44f, 0f)
        drawLocalSphere(TextureKind.BONE, 0f, 0f, 0f, 0.102f, 0.102f, 0.102f, br, bg, bb)
        ms.rotateX(kneeFlex)
        ms.push()
        ms.scale(0.52f, 0.42f, 0.52f)
        drawCallback(anchoredLimb, TextureKind.BONE, ms.current(), br, bg, bb)
        ms.pop()
        ms.push()
        ms.translate(0f, -0.42f + 0.042f, 0f)
        ms.scale(0.84f, 0.90f, 0.92f)
        drawCallback(sculptedBoot, TextureKind.BONE, ms.current(), br * 0.88f, bg * 0.88f, bb * 0.88f)
        ms.pop()
        ms.pop()
    }

    // =========================================================================
    // 4. FAT COOK — 2.14m Broad Butcher with Apron, Pleated Toque & Steel Cleaver
    // =========================================================================
    private fun drawFatCook(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        val working = e.aiState == EnemyAiState.PASSIVE_WORK
        val speedNorm = if (asleep || working) 0f else if (chasing) 1f else if (e.aiState == EnemyAiState.PATROL || e.aiState == EnemyAiState.INVESTIGATE || e.aiState == EnemyAiState.SEARCH) 0.55f else 0f
        val stride = sin(e.animPhase) * (if (chasing) 24f else 14f) * speedNorm
        val waddle = if (asleep) 0f else sin(e.animPhase) * 5.2f * speedNorm
        val bob = if (asleep) 0f else abs(sin(e.animPhase)) * 0.034f * speedNorm
        val insp = inspectionKinematics(e, timeSec)
        val chopCycle = sin(timeSec * 7.6f)
        val chopDown = chopCycle.coerceAtLeast(0f)

        applyRootTransform(e, baseY, scale, bob, timeSec = timeSec)
        setSpecPower(0.24f)

        // Heavy sturdy butcher legs & thick leather boots
        drawTwoSegmentLeg(-0.18f, 0.78f, if (asleep) 5f else stride, if (asleep) 8f else (-stride).coerceAtLeast(0f) * 0.55f, 0.38f, 0.36f, 1.32f, TextureKind.SERVANT_GARB, 0.42f, 0.40f, 0.44f)
        drawTwoSegmentLeg(0.18f, 0.78f, if (asleep) -5f else -stride, if (asleep) 6f else stride.coerceAtLeast(0f) * 0.55f, 0.38f, 0.36f, 1.32f, TextureKind.SERVANT_GARB, 0.42f, 0.40f, 0.44f)

        // Continuous broad pelvis bridge so hips fuse seamlessly into heavy butcher torso
        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0.78f, 0f, 0.68f, 0.28f, 0.48f, 0.42f, 0.40f, 0.44f)

        val breathCook = if (asleep) 0f else sin(timeSec * 2.8f + e.x) * 0.028f
        ms.push()
        ms.translate(0f, 0.77f + breathCook * 0.2f, 0f)
        ms.rotateZ(waddle)
        ms.rotateX(if (asleep) 0f else if (working) 12f + chopDown * 6f else (if (chasing) 10f else 3f) + insp.torsoLeanDeg * 0.6f)
        ms.rotateY(if (asleep) 0f else if (working) sin(timeSec * 1.4f) * 8f else insp.torsoYawDeg - stride * 0.24f)

        // Smooth broad sculpted chef torso with live heavy breathing
        ms.push()
        ms.scale(1.06f + breathCook * 0.45f, 1.04f + breathCook * 0.35f, 1.06f + breathCook * 0.6f)
        drawCallback(broadTorso, TextureKind.COOK_APRON, ms.current(), 0.92f, 0.90f, 0.86f)
        ms.pop()
        // Round protruding stained butcher apron belly & lower stained apron skirt
        drawLocalSphere(TextureKind.COOK_APRON, 0f, 0.28f, 0.14f, 0.66f + breathCook * 0.6f, 0.54f, 0.44f + breathCook * 0.8f, 0.94f, 0.92f, 0.88f)
        drawLocalBox(TextureKind.COOK_APRON, 0f, -0.06f, 0.21f, 0.54f, 0.36f, 0.08f, 0.90f, 0.88f, 0.84f)
        // Dark crimson butcher stains on apron front
        drawLocalSphere(TextureKind.ITEM_RED, -0.10f, 0.30f, 0.34f, 0.16f, 0.18f, 0.06f, 0.48f, 0.06f, 0.06f)
        drawLocalSphere(TextureKind.ITEM_RED, 0.12f, 0.18f, 0.33f, 0.14f, 0.15f, 0.06f, 0.42f, 0.05f, 0.05f)
        // Dark leather butcher belt + thick continuous neck collar
        drawLocalCyl(TextureKind.DARK_WOOD, 0f, 0.10f, 0.02f, 0.76f, 0.07f, 0.58f, 0.38f, 0.25f, 0.18f)
        drawLocalCyl(TextureKind.ITEM_RED, 0f, 0.73f, 0.02f, 0.28f, 0.14f, 0.28f, 0.62f, 0.10f, 0.10f)

        // Left arm seated deeply INSIDE the broad torso shoulder edge (shX = -0.325f)
        val leftShPitch = if (asleep) 12f else if (working) -52f + sin(timeSec * 3.8f) * 7f else -stride * 0.65f - insp.armRaiseDeg * 0.5f
        val leftElbPitch = if (asleep) -16f else if (working) -42f else -28f
        drawAnatomicalArm(
            shX = -0.325f, shY = 0.61f, shZ = 0.01f,
            shPitch = leftShPitch, shRollOut = -10f, elbowPitch = leftElbPitch,
            upperLen = 0.34f, foreLen = 0.31f, thick = 1.24f, shoulderRadius = 0.138f,
            sleeveTex = TextureKind.COOK_APRON, handTex = TextureKind.SERVANT_SKIN,
            sleeveR = 0.92f, sleeveG = 0.90f, sleeveB = 0.86f,
            handR = 0.94f, handG = 0.80f, handB = 0.70f
        )

        // Right arm seated deeply INSIDE the broad torso shoulder edge (shX = +0.325f) wielding beveled steel cleaver!
        ms.push()
        ms.translate(0.325f, 0.61f, 0.01f)
        drawLocalSphere(TextureKind.COOK_APRON, 0f, 0f, 0f, 0.28f, 0.28f, 0.26f, 0.92f, 0.90f, 0.86f)
        val cleaverSwing = when {
            asleep -> 12f
            working -> -92f + chopDown * 62f
            chasing -> -82f + sin(timeSec * 10.5f) * 34f
            else -> -28f - insp.armRaiseDeg
        }
        ms.rotateX(cleaverSwing)
        ms.rotateZ(10f)
        ms.push()
        ms.scale(1.24f, 0.34f, 1.24f)
        drawCallback(anchoredLimb, TextureKind.COOK_APRON, ms.current(), 0.92f, 0.90f, 0.86f)
        ms.pop()
        ms.translate(0f, -0.34f, 0f)
        drawLocalSphere(TextureKind.SERVANT_SKIN, 0f, 0f, 0f, 0.20f, 0.20f, 0.20f, 0.92f, 0.78f, 0.68f)
        ms.rotateX(if (asleep) -10f else if (working) -28f + chopDown * 20f else -32f)
        ms.push()
        ms.scale(1.08f, 0.30f, 1.08f)
        drawCallback(anchoredLimb, TextureKind.SERVANT_SKIN, ms.current(), 0.92f, 0.78f, 0.68f)
        ms.pop()
        ms.push()
        ms.translate(0f, -0.30f, 0f)
        ms.scale(1.18f, 1.10f, 1.18f)
        drawCallback(sculptedHand, TextureKind.SERVANT_SKIN, ms.current(), 0.92f, 0.78f, 0.68f)
        ms.pop()
        // Sculpted Beveled Heavy Butcher Cleaver
        ms.translate(0f, -0.34f, 0.08f)
        drawLocalBox(TextureKind.DARK_WOOD, 0f, 0f, 0f, 0.048f, 0.050f, 0.19f, 0.62f, 0.38f, 0.24f)
        setSpecPower(1.0f)
        ms.push()
        ms.translate(0f, 0.04f, 0.06f)
        drawCallback(sculptedCleaverBlade, TextureKind.SAFE_METAL, ms.current(), 0.92f, 0.95f, 0.98f)
        ms.pop()
        drawLocalBox(TextureKind.ITEM_RED, 0f, -0.105f, 0.22f, 0.016f, 0.022f, 0.25f, 0.62f, 0.06f, 0.06f)
        setSpecPower(0.24f)
        ms.pop() // cleaver arm

        // Deeply-seated Broad Butcher Head + Sunken Horror Eyes + Sculpted Pleated Chef Toque
        drawLocalCyl(TextureKind.SERVANT_SKIN, 0f, 0.75f, 0.025f, 0.20f, 0.18f, 0.20f, 0.92f, 0.76f, 0.68f)
        ms.push()
        ms.translate(0f, 0.75f, 0.03f)
        ms.rotateY(if (asleep) 14f else if (working) sin(timeSec * 1.4f) * 14f else insp.headYawDeg)
        ms.rotateX(if (asleep) 10f else if (working) 18f + chopDown * 5f else insp.headPitchDeg)
        ms.push()
        ms.scale(1.18f, 1.04f, 1.14f)
        drawCallback(humanHeadMesh, TextureKind.SERVANT_SKIN, ms.current(), 0.94f, 0.78f, 0.70f)
        ms.pop()
        drawLocalSphere(TextureKind.SERVANT_SKIN, 0f, 0.04f, 0.04f, 0.24f, 0.10f, 0.20f, 0.90f, 0.74f, 0.66f)
        drawLocalBox(TextureKind.VAMPIRE_HAIR, -0.06f, 0.205f, 0.148f, 0.075f, 0.026f, 0.025f, 0.24f, 0.18f, 0.16f)
        drawLocalBox(TextureKind.VAMPIRE_HAIR, 0.06f, 0.205f, 0.148f, 0.075f, 0.026f, 0.025f, 0.24f, 0.18f, 0.16f)
        drawLocalBox(TextureKind.VAMPIRE_HAIR, 0f, 0.098f, 0.155f, 0.13f, 0.032f, 0.035f, 0.22f, 0.16f, 0.14f)
        if (chasing && !asleep) {
            val roarOpen = 0.036f + abs(sin(timeSec * 8f)) * 0.024f
            drawLocalBox(TextureKind.VAMPIRE_HAIR, 0f, 0.068f, 0.148f, 0.11f, roarOpen, 0.028f, 0.24f, 0.05f, 0.06f)
        }
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, -0.060f, 0.175f, 0.130f, 0.068f, 0.046f, 0.042f, 0.14f, 0.12f, 0.14f)
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, 0.060f, 0.175f, 0.130f, 0.068f, 0.046f, 0.042f, 0.14f, 0.12f, 0.14f)
        if (!asleep) {
            setUnlit(true)
            drawLocalSphere(TextureKind.EYE_AMBER, -0.060f, 0.175f, 0.146f, 0.022f, 0.020f, 0.016f, 1.0f, 0.88f, 0.66f)
            drawLocalSphere(TextureKind.EYE_AMBER, 0.060f, 0.175f, 0.146f, 0.022f, 0.020f, 0.016f, 1.0f, 0.88f, 0.66f)
            setUnlit(false)
        }
        // Sculpted pleated lofted chef toque hat (ZERO stacked balls!)
        ms.push()
        ms.translate(0f, 0.27f, -0.01f)
        ms.rotateX(-4f)
        drawCallback(sculptedToque, TextureKind.FABRIC_LINEN, ms.current(), 0.94f, 0.94f, 0.90f)
        ms.pop()
        ms.pop() // head
        ms.pop() // torso
    }

    // =========================================================================
    // 5. MAD SCIENTIST — 1.98m Lab Coat, Glowing Brass Goggles & Dual Flasks
    // =========================================================================
    private fun drawMadScientist(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        val working = e.aiState == EnemyAiState.PASSIVE_WORK
        val speedNorm = if (asleep || working) 0f else if (chasing) 1f else if (e.aiState == EnemyAiState.PATROL || e.aiState == EnemyAiState.INVESTIGATE || e.aiState == EnemyAiState.SEARCH) 0.56f else 0f
        val stride = sin(e.animPhase) * (if (chasing) 28f else 16f) * speedNorm
        val bob = if (asleep) 0f else abs(sin(e.animPhase)) * 0.036f * speedNorm
        val insp = inspectionKinematics(e, timeSec)
        val pourWave = sin(timeSec * 2.5f)
        val swirlWave = cos(timeSec * 5.0f)

        applyRootTransform(e, baseY, scale, bob, timeSec = timeSec)
        setSpecPower(0.32f)

        // Dark laboratory trousers & tall protective rubber boots
        drawTwoSegmentLeg(-0.115f, 0.85f, if (asleep) 4f else stride, if (asleep) 10f else (-stride).coerceAtLeast(0f) * 0.65f, 0.41f, 0.40f, 0.84f, TextureKind.SERVANT_GARB, 0.42f, 0.46f, 0.44f)
        drawTwoSegmentLeg(0.115f, 0.85f, if (asleep) -4f else -stride, if (asleep) 8f else stride.coerceAtLeast(0f) * 0.65f, 0.41f, 0.40f, 0.84f, TextureKind.SERVANT_GARB, 0.42f, 0.46f, 0.44f)

        // Continuous pelvis bridge + billowing Victorian lab coat skirt
        drawLocalSphere(TextureKind.SCIENTIST_COAT, 0f, 0.84f, 0f, 0.38f, 0.20f, 0.26f, 0.92f, 0.95f, 0.91f)
        ms.push()
        ms.translate(0f, 0.56f, 0f)
        ms.scale(0.88f, 0.76f, 0.76f)
        drawCallback(coatSkirtFlared, TextureKind.SCIENTIST_COAT, ms.current(), 0.92f, 0.96f, 0.92f)
        ms.pop()

        val breathSci = if (asleep) 0f else sin(timeSec * 3.4f + e.z) * 0.024f
        ms.push()
        ms.translate(0f, 0.84f + breathSci * 0.2f, 0f)
        ms.rotateX(if (asleep) 0f else if (working) 11f else (if (chasing) 16f else 6f) + insp.torsoLeanDeg * 0.7f)
        ms.rotateY(if (asleep) 0f else if (working) pourWave * 10f else insp.torsoYawDeg - stride * 0.26f)

        // Smooth sculpted lab coat torso + folded lapel + chemical reagent belt
        ms.push()
        ms.scale(0.98f + breathSci * 0.4f, 0.98f + breathSci * 0.3f, 0.98f + breathSci * 0.5f)
        drawCallback(taperedTorso, TextureKind.SCIENTIST_COAT, ms.current(), 0.93f, 0.97f, 0.92f)
        ms.pop()
        drawLocalBox(TextureKind.DARK_WOOD, 0f, 0.09f, 0f, 0.35f, 0.06f, 0.24f, 0.40f, 0.28f, 0.20f)
        setUnlit(true)
        drawLocalCyl(TextureKind.ITEM_CYAN, -0.14f, 0.09f, 0.11f, 0.032f, 0.095f, 0.032f, 0.25f, 0.95f, 0.75f)
        drawLocalCyl(TextureKind.EYE_AMBER, 0.14f, 0.09f, 0.11f, 0.032f, 0.095f, 0.032f, 0.95f, 0.65f, 0.20f)
        setUnlit(false)

        // Left arm seated deeply inside shoulder socket (shX = -0.205f) — holds glowing emerald conical flask
        ms.push()
        ms.translate(-0.205f, 0.54f, 0f)
        drawLocalSphere(TextureKind.SCIENTIST_COAT, 0f, 0f, 0f, 0.195f, 0.195f, 0.185f, 0.93f, 0.97f, 0.92f)
        ms.rotateX(if (asleep) 12f else if (working) -62f - pourWave * 14f else if (chasing) -72f else -22f - insp.armRaiseDeg * 0.6f)
        ms.rotateZ(if (working) 18f else -8f)
        ms.push()
        ms.scale(0.84f, 0.32f, 0.84f)
        drawCallback(anchoredLimb, TextureKind.SCIENTIST_COAT, ms.current(), 0.93f, 0.97f, 0.92f)
        ms.pop()
        ms.translate(0f, -0.32f, 0f)
        drawLocalSphere(TextureKind.SCIENTIST_COAT, 0f, 0f, 0f, 0.148f, 0.148f, 0.148f, 0.91f, 0.95f, 0.90f)
        ms.rotateX(if (asleep) -10f else if (working) -42f else -28f)
        ms.push()
        ms.scale(0.75f, 0.29f, 0.75f)
        drawCallback(anchoredLimb, TextureKind.SCIENTIST_COAT, ms.current(), 0.91f, 0.95f, 0.90f)
        ms.pop()
        ms.push()
        ms.translate(0f, -0.29f, 0f)
        drawCallback(sculptedHand, TextureKind.VAMPIRE_HAIR, ms.current(), 0.26f, 0.30f, 0.28f)
        ms.pop()
        if (working && !asleep) {
            setUnlit(true)
            drawLocalCyl(TextureKind.ITEM_CYAN, 0f, -0.34f, 0.06f, 0.105f, 0.11f, 0.105f, 0.22f, 0.98f, 0.66f)
            drawLocalCyl(TextureKind.SAFE_METAL, 0f, -0.26f, 0.06f, 0.042f, 0.075f, 0.042f, 0.85f, 0.95f, 0.95f)
            setUnlit(false)
        }
        ms.pop()

        // Right arm seated deeply inside shoulder socket (shX = +0.205f) — holds glowing violet-amber flask
        ms.push()
        ms.translate(0.205f, 0.54f, 0f)
        drawLocalSphere(TextureKind.SCIENTIST_COAT, 0f, 0f, 0f, 0.195f, 0.195f, 0.185f, 0.93f, 0.97f, 0.92f)
        ms.rotateX(if (asleep) -8f else if (working) -56f + pourWave * 18f else if (chasing) -72f else -24f - insp.armRaiseDeg * 0.5f)
        ms.rotateZ(if (working) -22f + swirlWave * 10f else 8f)
        ms.push()
        ms.scale(0.84f, 0.32f, 0.84f)
        drawCallback(anchoredLimb, TextureKind.SCIENTIST_COAT, ms.current(), 0.93f, 0.97f, 0.92f)
        ms.pop()
        ms.translate(0f, -0.32f, 0f)
        drawLocalSphere(TextureKind.SCIENTIST_COAT, 0f, 0f, 0f, 0.148f, 0.148f, 0.148f, 0.91f, 0.95f, 0.90f)
        ms.rotateX(if (asleep) -10f else if (working) -48f else -28f)
        ms.push()
        ms.scale(0.75f, 0.29f, 0.75f)
        drawCallback(anchoredLimb, TextureKind.SCIENTIST_COAT, ms.current(), 0.91f, 0.95f, 0.90f)
        ms.pop()
        ms.push()
        ms.translate(0f, -0.29f, 0f)
        drawCallback(sculptedHand, TextureKind.VAMPIRE_HAIR, ms.current(), 0.26f, 0.30f, 0.28f)
        ms.pop()
        if (!asleep) {
            setUnlit(true)
            val reactPulse = 0.78f + abs(sin(timeSec * 6f)) * 0.22f
            drawLocalCyl(TextureKind.EYE_AMBER, 0f, -0.34f, 0.06f, 0.095f, 0.12f, 0.095f, 0.88f * reactPulse, 0.32f, 0.98f * reactPulse)
            drawLocalCyl(TextureKind.SAFE_METAL, 0f, -0.25f, 0.06f, 0.040f, 0.07f, 0.040f, 0.85f, 0.95f, 0.95f)
            setUnlit(false)
        }
        ms.pop()

        // Deeply seated neck + Sculpted Head + Wild Shock-White Hair + Brass-Rimmed Glowing Lab Goggles
        drawLocalCyl(TextureKind.SERVANT_SKIN, 0f, 0.64f, 0.01f, 0.118f, 0.22f, 0.118f, 0.88f, 0.82f, 0.76f)
        ms.push()
        ms.translate(0f, 0.67f, 0.018f)
        ms.rotateY(if (asleep) -15f else if (working) pourWave * 16f else insp.headYawDeg)
        ms.rotateX(if (asleep) 12f else if (working) 18f else insp.headPitchDeg)
        drawCallback(humanHeadMesh, TextureKind.SERVANT_SKIN, ms.current(), 0.92f, 0.88f, 0.82f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, -0.145f, 0.23f, -0.02f, 0.13f, 0.15f, 0.17f, 0.94f, 0.94f, 0.98f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, 0.145f, 0.23f, -0.02f, 0.13f, 0.15f, 0.17f, 0.94f, 0.94f, 0.98f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, 0f, 0.27f, -0.075f, 0.24f, 0.14f, 0.18f, 0.94f, 0.94f, 0.98f)
        setSpecPower(0.88f)
        drawLocalBox(TextureKind.DARK_WOOD, 0f, 0.18f, 0f, 0.295f, 0.042f, 0.27f, 0.40f, 0.28f, 0.18f)
        drawLocalCyl(TextureKind.GOLD_BRASS, -0.058f, 0.18f, 0.132f, 0.088f, 0.048f, 0.088f, 0.90f, 0.76f, 0.38f)
        drawLocalCyl(TextureKind.GOLD_BRASS, 0.058f, 0.18f, 0.132f, 0.088f, 0.048f, 0.088f, 0.90f, 0.76f, 0.38f)
        setSpecPower(0.32f)
        if (!asleep) {
            setUnlit(true)
            drawLocalSphere(TextureKind.ITEM_CYAN, -0.058f, 0.18f, 0.148f, 0.054f, 0.054f, 0.024f, 0.28f, 0.96f, 0.82f)
            drawLocalSphere(TextureKind.ITEM_CYAN, 0.058f, 0.18f, 0.148f, 0.054f, 0.054f, 0.024f, 0.28f, 0.96f, 0.82f)
            setUnlit(false)
        }
        ms.pop() // head
        ms.pop() // torso
    }

    // =========================================================================
    // 6. MINE GIANT — 2.78m Towering Blind Subterranean Colossus
    // =========================================================================
    private fun drawMineGiant(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        val investigating = e.aiState == EnemyAiState.INVESTIGATE
        val speedNorm = if (asleep) 0f else if (chasing) 1f else if (e.aiState == EnemyAiState.PATROL || investigating || e.aiState == EnemyAiState.SEARCH) 0.56f else 0f
        val stride = sin(e.animPhase) * (if (chasing) 28f else 15f) * speedNorm
        val stompBob = if (asleep) 0f else abs(sin(e.animPhase)) * 0.068f * speedNorm
        val insp = inspectionKinematics(e, timeSec)
        val listenTilt = if (asleep) 0f else if (e.aiState == EnemyAiState.INSPECTING) sin(timeSec * 2.2f) * 20f else if (investigating) sin(timeSec * 3.8f) * 15f else 0f

        applyRootTransform(e, baseY, scale, stompBob, timeSec = timeSec)
        setSpecPower(0.20f)

        // Massive pillar legs with tattered chain wraps & heavy boots
        drawTwoSegmentLeg(-0.185f, 0.84f, if (asleep) 4f else stride, if (asleep) 10f else (-stride).coerceAtLeast(0f) * 0.58f, 0.42f, 0.38f, 1.38f, TextureKind.GIANT_SKIN, 0.80f, 0.78f, 0.74f)
        drawTwoSegmentLeg(0.185f, 0.84f, if (asleep) -4f else -stride, if (asleep) 8f else stride.coerceAtLeast(0f) * 0.58f, 0.42f, 0.38f, 1.38f, TextureKind.GIANT_SKIN, 0.80f, 0.78f, 0.74f)

        // Continuous broad pelvis + tattered mining loincloth & iron chain belt
        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0.83f, 0f, 0.66f, 0.28f, 0.46f, 0.48f, 0.42f, 0.38f)
        drawLocalBox(TextureKind.SERVANT_GARB, 0f, 0.77f, 0f, 0.56f, 0.24f, 0.38f, 0.48f, 0.42f, 0.36f)
        drawLocalBox(TextureKind.RUSTED_IRON, 0f, 0.86f, 0f, 0.58f, 0.072f, 0.40f, 0.58f, 0.56f, 0.60f)

        val breathGiant = if (asleep) 0f else sin(timeSec * 1.9f + e.x) * 0.032f
        ms.push()
        ms.translate(0f, 0.84f + breathGiant * 0.25f, 0f)
        ms.rotateX(if (asleep) 0f else (if (chasing) 18f else 10f) + insp.torsoLeanDeg * 0.5f)
        ms.rotateY(if (asleep) 0f else insp.torsoYawDeg * 0.75f - stride * 0.30f)
        ms.rotateZ(if (asleep) 0f else sin(e.animPhase) * 4.2f * speedNorm)

        // Colossal sculpted muscular torso with deep subterranean breathing
        ms.push()
        ms.scale(1.08f + breathGiant * 0.5f, 1.06f + breathGiant * 0.4f, 0.98f + breathGiant * 0.7f)
        drawCallback(broadTorso, TextureKind.GIANT_SKIN, ms.current(), 0.86f, 0.84f, 0.80f)
        ms.pop()
        drawLocalSphere(TextureKind.GIANT_SKIN, 0f, 0.66f, -0.05f, 0.60f, 0.30f, 0.38f, 0.80f, 0.78f, 0.74f)
        drawLocalSphere(TextureKind.GIANT_SKIN, -0.15f, 0.50f, 0.14f, 0.24f, 0.22f, 0.18f, 0.88f, 0.86f, 0.82f)
        drawLocalSphere(TextureKind.GIANT_SKIN, 0.15f, 0.50f, 0.14f, 0.24f, 0.22f, 0.18f, 0.88f, 0.86f, 0.82f)
        setSpecPower(0.75f)
        drawLocalCyl(TextureKind.RUSTED_IRON, 0f, 0.74f, 0.02f, 0.30f, 0.10f, 0.30f, 0.58f, 0.56f, 0.60f)
        setSpecPower(0.20f)

        // Massive boulder-deltoid arms seated DEEPLY INSIDE the muscular shoulders (shX = ±0.335f)
        val sweepL = when {
            asleep -> 12f
            chasing -> -76f + sin(timeSec * 8.5f) * 28f
            e.aiState == EnemyAiState.INSPECTING -> -56f + sin(timeSec * 2.4f) * 22f
            else -> -20f - stride * 0.65f
        }
        val sweepR = when {
            asleep -> -10f
            chasing -> -76f - sin(timeSec * 8.5f) * 28f
            e.aiState == EnemyAiState.INSPECTING -> -56f - sin(timeSec * 2.4f) * 22f
            else -> -20f + stride * 0.65f
        }
        for (side in -1..1 step 2) {
            ms.push()
            ms.translate(side * 0.335f, 0.61f, 0.01f)
            drawLocalSphere(TextureKind.GIANT_SKIN, 0f, 0f, 0f, 0.30f, 0.29f, 0.27f, 0.86f, 0.84f, 0.80f)
            ms.rotateX(if (side < 0) sweepL else sweepR)
            ms.rotateZ(side * 12f)
            ms.push()
            ms.scale(1.32f, 0.42f, 1.32f)
            drawCallback(anchoredLimb, TextureKind.GIANT_SKIN, ms.current(), 0.86f, 0.84f, 0.80f)
            ms.pop()
            ms.translate(0f, -0.42f, 0f)
            drawLocalSphere(TextureKind.GIANT_SKIN, 0f, 0f, 0f, 0.22f, 0.22f, 0.22f, 0.84f, 0.82f, 0.78f)
            ms.rotateX(if (asleep) -10f else -30f)
            ms.push()
            ms.scale(1.18f, 0.39f, 1.18f)
            drawCallback(anchoredLimb, TextureKind.GIANT_SKIN, ms.current(), 0.84f, 0.82f, 0.78f)
            ms.pop()
            setSpecPower(0.75f)
            drawLocalCyl(TextureKind.RUSTED_IRON, 0f, -0.34f, 0f, 0.19f, 0.075f, 0.19f, 0.64f, 0.62f, 0.66f)
            setSpecPower(0.20f)
            // Huge sculpted clawed giant hands (NOT primitive ball fists!)
            ms.push()
            ms.translate(0f, -0.39f, 0.01f)
            ms.scale(if (side < 0) -1.65f else 1.65f, 1.55f, 1.65f)
            drawCallback(clawedHand, TextureKind.GIANT_SKIN, ms.current(), 0.82f, 0.80f, 0.76f)
            ms.pop()
            ms.pop()
        }

        // Deeply seated thick muscular neck + Scarred Blindfolded Head + animated roaring jaw
        drawLocalCyl(TextureKind.GIANT_SKIN, 0f, 0.76f, 0.03f, 0.22f, 0.22f, 0.22f, 0.84f, 0.82f, 0.78f)
        ms.push()
        ms.translate(0f, 0.76f, 0.04f)
        ms.rotateY(if (asleep) 12f else insp.headYawDeg * 0.65f)
        ms.rotateZ(listenTilt)
        ms.push()
        ms.scale(1.16f, 1.08f, 1.14f)
        drawCallback(humanHeadMesh, TextureKind.GIANT_SKIN, ms.current(), 0.84f, 0.82f, 0.78f)
        ms.pop()
        drawLocalCyl(TextureKind.FABRIC_LINEN, 0f, 0.19f, 0.01f, 0.32f, 0.095f, 0.32f, 0.78f, 0.74f, 0.66f)
        val giantRoar = if (!asleep && (chasing || investigating)) 0.068f + abs(sin(timeSec * 7.5f)) * 0.028f else 0.026f
        drawLocalBox(TextureKind.VAMPIRE_HAIR, 0f, 0.078f, 0.145f, 0.14f, giantRoar, 0.03f, 0.20f, 0.06f, 0.06f)
        ms.pop() // head
        ms.pop() // torso
    }

    // =========================================================================
    // 7. GIANT MAZE SPIDER — Yellow Lamp Maze (Horror Mode + Cute Spider Mode!)
    // =========================================================================
    private fun drawMazeSpider(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float, cuteMode: Boolean) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        val bob = if (asleep) 0f else abs(sin(e.animPhase)) * (if (cuteMode) 0.08f else 0.045f)
        val yawDeg = e.yaw * (180f / PI.toFloat())

        ms.loadIdentity()
        ms.translate(e.x, baseY + if (asleep) 0.20f else 0.56f + bob, e.z)
        ms.rotateY(yawDeg)
        if (asleep) ms.rotateZ(180f)
        ms.scale(scale, scale, scale)

        if (cuteMode) {
            // CUTE SPIDER MODE — adorable round pastel plush spider with big sparkling eyes & pink bow!
            setSpecPower(0.32f)
            drawLocalSphere(TextureKind.SPIDER_CUTE, 0f, 0.06f, -0.34f, 0.72f, 0.62f, 0.74f, 1.0f, 0.88f, 0.96f)
            drawLocalSphere(TextureKind.SPIDER_CUTE, 0f, 0.04f, 0.22f, 0.58f, 0.52f, 0.56f, 1.0f, 0.92f, 0.98f)
            // Tiny crimson-pink hair bow on top of head
            drawLocalBox(TextureKind.ITEM_RED, -0.10f, 0.32f, 0.20f, 0.14f, 0.08f, 0.06f, 1.0f, 0.45f, 0.68f)
            drawLocalBox(TextureKind.ITEM_RED, 0.10f, 0.32f, 0.20f, 0.14f, 0.08f, 0.06f, 1.0f, 0.45f, 0.68f)
            drawLocalSphere(TextureKind.ITEM_GOLD, 0f, 0.32f, 0.21f, 0.08f, 0.08f, 0.08f, 1.0f, 0.82f, 0.42f)
            // Big glossy cartoon eyes + white catchlights
            setUnlit(true)
            drawLocalSphere(TextureKind.VAMPIRE_HAIR, -0.12f, 0.10f, 0.47f, 0.15f, 0.17f, 0.08f, 0.08f, 0.06f, 0.12f)
            drawLocalSphere(TextureKind.VAMPIRE_HAIR, 0.12f, 0.10f, 0.47f, 0.15f, 0.17f, 0.08f, 0.08f, 0.06f, 0.12f)
            drawLocalSphere(TextureKind.EYE_SCLERA, -0.14f, 0.13f, 0.51f, 0.06f, 0.06f, 0.04f, 1f, 1f, 1f)
            drawLocalSphere(TextureKind.EYE_SCLERA, 0.10f, 0.13f, 0.51f, 0.06f, 0.06f, 0.04f, 1f, 1f, 1f)
            // Rosy cheeks
            drawLocalSphere(TextureKind.ITEM_RED, -0.22f, 0.01f, 0.43f, 0.09f, 0.06f, 0.05f, 1.0f, 0.58f, 0.72f)
            drawLocalSphere(TextureKind.ITEM_RED, 0.22f, 0.01f, 0.43f, 0.09f, 0.06f, 0.05f, 1.0f, 0.58f, 0.72f)
            setUnlit(false)
            // 8 bouncy stubby plush legs
            for (side in listOf(-1f, 1f)) {
                for (idx in 0 until 4) {
                    val phase = e.animPhase + idx * 1.15f + (if (side > 0f) 1.5f else 0f)
                    val lift = if (asleep) 0f else sin(phase) * (if (chasing) 18f else 10f)
                    ms.push()
                    ms.translate(side * 0.26f, -0.04f, 0.20f - idx * 0.16f)
                    ms.rotateY(side * (26f - idx * 18f))
                    ms.rotateZ(side * (35f + lift))
                    drawLocalCyl(TextureKind.SPIDER_CUTE, side * 0.16f, -0.14f, 0f, 0.12f, 0.42f, 0.12f, 0.96f, 0.78f, 0.94f)
                    ms.pop()
                }
            }
        } else {
            // HORROR MODE — terrifying giant dark chitinous spider with 8 articulated legs & glowing red eye cluster!
            setSpecPower(0.62f)
            drawLocalSphere(TextureKind.SPIDER_DARK, 0f, 0.14f, -0.44f, 0.86f, 0.64f, 0.96f, 0.85f, 0.82f, 0.90f)
            drawLocalSphere(TextureKind.SPIDER_DARK, 0f, 0.04f, 0.20f, 0.56f, 0.44f, 0.62f, 0.90f, 0.86f, 0.94f)
            // Venomous fangs
            drawLocalCyl(TextureKind.BONE, -0.10f, -0.10f, 0.52f, 0.06f, 0.22f, 0.06f, 0.92f, 0.86f, 0.76f)
            drawLocalCyl(TextureKind.BONE, 0.10f, -0.10f, 0.52f, 0.06f, 0.22f, 0.06f, 0.92f, 0.86f, 0.76f)
            // 6 glowing crimson arachnid eyes
            if (!asleep) {
                setUnlit(true)
                for (ex in listOf(-0.14f, -0.05f, 0.05f, 0.14f)) {
                    drawLocalSphere(TextureKind.EYE_CRIMSON, ex, 0.08f, 0.49f, 0.065f, 0.065f, 0.04f, 1.0f, 0.14f, 0.14f)
                }
                drawLocalSphere(TextureKind.EYE_CRIMSON, -0.09f, 0.16f, 0.46f, 0.05f, 0.05f, 0.04f, 1.0f, 0.22f, 0.12f)
                drawLocalSphere(TextureKind.EYE_CRIMSON, 0.09f, 0.16f, 0.46f, 0.05f, 0.05f, 0.04f, 1.0f, 0.22f, 0.12f)
                setUnlit(false)
            }
            // 8 long 2-segment jointed spider legs
            for (side in listOf(-1f, 1f)) {
                for (idx in 0 until 4) {
                    val phase = e.animPhase * 1.4f + idx * 1.4f + (if (side > 0f) 1.57f else 0f)
                    val lift = if (asleep) 0f else sin(phase) * (if (chasing) 24f else 13f)
                    ms.push()
                    ms.translate(side * 0.26f, 0.04f, 0.24f - idx * 0.18f)
                    ms.rotateY(side * (36f - idx * 24f))
                    ms.rotateZ(side * (-28f + lift))
                    drawLocalCyl(TextureKind.SPIDER_DARK, side * 0.22f, 0.14f, 0f, 0.075f, 0.56f, 0.075f, 0.88f, 0.84f, 0.92f)
                    ms.translate(side * 0.44f, 0.26f, 0f)
                    ms.rotateZ(side * 78f)
                    drawLocalCyl(TextureKind.SPIDER_DARK, 0f, -0.44f, 0f, 0.058f, 0.88f, 0.058f, 0.82f, 0.78f, 0.86f)
                    ms.pop()
                }
            }
        }
    }

    // =========================================================================
    // 8. FLYING GLOWING GREEN NOSFERATU GHOST — Part 2: The Dark Forest!
    // =========================================================================
    private fun drawNosferatuGhost(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        if (e.aiState == EnemyAiState.TRANQUILIZED) return // Banished by the Forest Knife!
        val hover = e.hoverY + sin(timeSec * 3.4f + e.x) * 0.18f
        val sway = sin(timeSec * 2.2f + e.z) * 7f
        val yawDeg = e.yaw * (180f / PI.toFloat())

        ms.loadIdentity()
        ms.translate(e.x, baseY + hover, e.z)
        ms.rotateY(yawDeg)
        ms.rotateZ(sway * 0.5f)
        ms.scale(scale, scale, scale)

        val pulse = 0.84f + 0.16f * sin(timeSec * 6.5f + e.x)
        setUnlit(true)
        // Floating tattered ectoplasmic vampire shroud & ethereal tail
        ms.push()
        ms.translate(0f, 0.52f, 0f)
        drawCallback(coatSkirtFlared, TextureKind.GHOST_GREEN, ms.current(), 0.25f * pulse, 1.0f * pulse, 0.46f * pulse)
        ms.pop()
        ms.push()
        ms.translate(0f, 0.96f, 0f)
        drawCallback(taperedTorso, TextureKind.GHOST_GREEN, ms.current(), 0.34f * pulse, 1.0f * pulse, 0.52f * pulse)
        // High spectral Nosferatu collar & billowing phantom cape
        ms.push()
        ms.translate(0f, 0.62f, -0.02f)
        drawCallback(nosferatuCollar, TextureKind.GHOST_GREEN, ms.current(), 0.22f * pulse, 0.96f * pulse, 0.44f * pulse)
        ms.pop()
        ms.push()
        ms.translate(0f, 0.62f, -0.14f)
        ms.rotateX(16f + sin(timeSec * 5.2f) * 10f)
        drawCallback(sculptedCape, TextureKind.GHOST_GREEN, ms.current(), 0.18f * pulse, 0.88f * pulse, 0.40f * pulse)
        ms.pop()
        // Outstretched spectral claws lunging forward
        drawAnatomicalArm(
            -0.25f, 0.58f, 0.04f, -72f + sin(timeSec * 4.8f) * 14f, -18f, -26f,
            0.34f, 0.32f, 0.86f, 0.11f,
            TextureKind.GHOST_GREEN, TextureKind.GHOST_GREEN,
            0.28f * pulse, 1.0f * pulse, 0.50f * pulse,
            0.48f * pulse, 1.0f * pulse, 0.68f * pulse,
            useClaws = true
        )
        drawAnatomicalArm(
            0.25f, 0.58f, 0.04f, -72f - sin(timeSec * 4.8f) * 14f, 18f, -26f,
            0.34f, 0.32f, 0.86f, 0.11f,
            TextureKind.GHOST_GREEN, TextureKind.GHOST_GREEN,
            0.28f * pulse, 1.0f * pulse, 0.50f * pulse,
            0.48f * pulse, 1.0f * pulse, 0.68f * pulse,
            useClaws = true
        )
        // Glowing spectral Nosferatu head & piercing bright neon-emerald eyes
        ms.push()
        ms.translate(0f, 0.68f, 0.02f)
        drawCallback(nosferatuHeadMesh, TextureKind.GHOST_GREEN, ms.current(), 0.45f * pulse, 1.0f * pulse, 0.62f * pulse)
        drawLocalSphere(TextureKind.EYE_SCLERA, -0.055f, 0.19f, 0.14f, 0.052f, 0.042f, 0.03f, 0.88f, 1.0f, 0.88f)
        drawLocalSphere(TextureKind.EYE_SCLERA, 0.055f, 0.19f, 0.14f, 0.052f, 0.042f, 0.03f, 0.88f, 1.0f, 0.88f)
        ms.pop()
        ms.pop()
        setUnlit(false)
    }

    // =========================================================================
    // 9. FRIENDLY GENIE OF THE LANTERN NPC (Ending 3 Quest Guide!)
    // =========================================================================
    fun drawGenieNpc(wx: Float, baseY: Float, wz: Float, yaw: Float, timeSec: Float) {
        val hover = 1.10f + sin(timeSec * 2.6f) * 0.14f
        val pulse = 0.88f + 0.12f * sin(timeSec * 4.2f)
        ms.loadIdentity()
        ms.translate(wx, baseY + hover, wz)
        ms.rotateY(yaw * (180f / PI.toFloat()))

        setUnlit(true)
        // Swirling luminous turquoise mist tail descending into the Ancient Lantern
        drawLocalCyl(TextureKind.GENIE_AURA, 0f, -0.32f, 0f, 0.18f, 0.56f, 0.18f, 0.30f * pulse, 0.92f * pulse, 1.0f * pulse)
        drawLocalCyl(TextureKind.GENIE_AURA, 0f, 0.12f, 0f, 0.34f, 0.42f, 0.34f, 0.36f * pulse, 0.94f * pulse, 1.0f * pulse)
        // Golden sash & ornate bracers
        drawLocalCyl(TextureKind.GOLD_BRASS, 0f, 0.28f, 0f, 0.40f, 0.14f, 0.36f, 1.0f, 0.86f, 0.36f)
        // Broad mystical Genie upper torso
        ms.push()
        ms.translate(0f, 0.34f, 0f)
        drawCallback(taperedTorso, TextureKind.GENIE_AURA, ms.current(), 0.38f * pulse, 0.94f * pulse, 1.0f * pulse)
        // Welcoming hovering arms with golden cuffs
        val gesture = sin(timeSec * 2.4f) * 10f
        drawAnatomicalArm(
            -0.27f, 0.56f, 0.02f, -38f + gesture, -22f, -34f,
            0.30f, 0.28f, 0.95f, 0.12f,
            TextureKind.GENIE_AURA, TextureKind.GENIE_AURA,
            0.38f * pulse, 0.94f * pulse, 1.0f * pulse,
            0.52f * pulse, 0.96f * pulse, 1.0f * pulse,
            cuffTex = TextureKind.GOLD_BRASS
        )
        drawAnatomicalArm(
            0.27f, 0.56f, 0.02f, -38f - gesture, 22f, -34f,
            0.30f, 0.28f, 0.95f, 0.12f,
            TextureKind.GENIE_AURA, TextureKind.GENIE_AURA,
            0.38f * pulse, 0.94f * pulse, 1.0f * pulse,
            0.52f * pulse, 0.96f * pulse, 1.0f * pulse,
            cuffTex = TextureKind.GOLD_BRASS
        )
        // Friendly sculpted Genie head + ornate golden-silk turban & glowing warm golden eyes
        ms.push()
        ms.translate(0f, 0.66f, 0.02f)
        drawCallback(humanHeadMesh, TextureKind.GENIE_AURA, ms.current(), 0.45f * pulse, 0.95f * pulse, 1.0f * pulse)
        drawLocalSphere(TextureKind.GOLD_BRASS, 0f, 0.28f, -0.01f, 0.34f, 0.19f, 0.34f, 1.0f, 0.88f, 0.42f)
        drawLocalSphere(TextureKind.ITEM_RED, 0f, 0.30f, 0.14f, 0.08f, 0.10f, 0.06f, 1.0f, 0.30f, 0.36f)
        drawLocalSphere(TextureKind.ITEM_GOLD, -0.052f, 0.18f, 0.138f, 0.046f, 0.040f, 0.025f, 1.0f, 0.94f, 0.52f)
        drawLocalSphere(TextureKind.ITEM_GOLD, 0.052f, 0.18f, 0.138f, 0.046f, 0.040f, 0.025f, 1.0f, 0.94f, 0.52f)
        ms.pop()
        ms.pop()
        setUnlit(false)
    }

    // =========================================================================
    // BAT SWARMS
    // =========================================================================
    fun drawBatSwarm(swarm: BatSwarm, timeSec: Float) {
        val baseY = ManorMap.groundElevationAt(swarm.floor, swarm.x, swarm.z)
        setSpecPower(0.18f)
        val count = if (swarm.active) 7 else 4
        for (i in 0 until count) {
            val ang = timeSec * (4.2f + (i % 3)) + i * 1.1f
            val rad = if (swarm.active) 0.55f + (i % 3) * 0.28f else 0.26f + (i % 2) * 0.15f
            val bx = swarm.x + cos(ang) * rad
            val bz = swarm.z + sin(ang) * rad
            val by = baseY + (if (swarm.active) 1.55f + sin(timeSec * 5f + i) * 0.38f else 2.85f + sin(timeSec * 2f + i) * 0.08f)
            val flap = sin(timeSec * 20f + i * 1.4f) * 44f

            ms.loadIdentity()
            ms.translate(bx, by, bz)
            ms.rotateY((-ang * (180f / PI.toFloat())) + 90f)

            drawLocalSphere(TextureKind.VAMPIRE_HAIR, 0f, 0f, 0f, 0.10f, 0.075f, 0.14f, 0.35f, 0.30f, 0.38f)
            setUnlit(true)
            drawLocalSphere(TextureKind.EYE_CRIMSON, -0.025f, 0.01f, 0.06f, 0.018f, 0.018f, 0.018f, 1f, 0.25f, 0.25f)
            drawLocalSphere(TextureKind.EYE_CRIMSON, 0.025f, 0.01f, 0.06f, 0.018f, 0.018f, 0.018f, 1f, 0.25f, 0.25f)
            setUnlit(false)

            ms.push()
            ms.rotateZ(flap)
            drawCallback(batWing, TextureKind.VAMPIRE_COAT, ms.current(), 0.40f, 0.35f, 0.44f)
            ms.pop()
            ms.push()
            ms.scale(-1f, 1f, 1f)
            ms.rotateZ(flap)
            drawCallback(batWing, TextureKind.VAMPIRE_COAT, ms.current(), 0.40f, 0.35f, 0.44f)
            ms.pop()
        }
    }

    // =========================================================================
    // FIRST-PERSON PLAYER HANDS — 100% LOCKED TO CAMERA YAW/PITCH + SMOOTH SWAY
    // =========================================================================
    fun drawFirstPersonHands(
        camX: Float,
        camY: Float,
        camZ: Float,
        yawRad: Float,
        pitchRad: Float,
        bobPhase: Float,
        timeSec: Float,
        hasFlashlight: Boolean,
        flashlightOn: Boolean,
        heldItem: ItemId?,
        gunRecoil: Float = 0f,
        gunReload: Float = 0f,
        loadedDarts: Int = 2,
        swayYawDeg: Float = 0f,
        swayPitchDeg: Float = 0f,
        knifeSwingTimer: Float = 0f
    ) {
        // POSITIVE +yawRad matches OpenGL camera forward (-sin(yaw), +sin(pitch), -cos(yaw)) 100% accurately!
        val yawDeg = yawRad * (180f / PI.toFloat())
        val pitchDeg = pitchRad * (180f / PI.toFloat())
        val bobX = cos(bobPhase) * 0.016f
        val bobY = abs(sin(bobPhase)) * 0.018f
        val breathe = sin(timeSec * 2.1f) * 0.005f

        setSpecPower(0.38f)

        // Flashlight removed — right hand holds equipped tools/keys/wooden tranquilizer gun/forest knife cleanly!
        @Suppress("UNUSED_EXPRESSION")
        hasFlashlight
        @Suppress("UNUSED_EXPRESSION")
        flashlightOn

        // RIGHT HAND + SLEEVE + HELD TOOL / WOODEN TRANQUILIZER GUN / PART 2 FOREST KNIFE
        if (heldItem != null) {
            val recoilBack = gunRecoil * 0.14f
            val recoilKickDeg = gunRecoil * 24f
            val reloadDip = sin(gunReload * PI.toFloat()) * 0.16f
            val reloadTiltDeg = sin(gunReload * PI.toFloat()) * -36f
            val swingPhase = if (heldItem == ItemId.FOREST_KNIFE && knifeSwingTimer > 0f) {
                sin(((0.32f - knifeSwingTimer) / 0.32f).coerceIn(0f, 1f) * PI.toFloat())
            } else 0f

            ms.loadIdentity()
            ms.translate(camX, camY, camZ)
            ms.rotateY(yawDeg)
            ms.rotateX(pitchDeg)
            ms.rotateY(swayYawDeg)
            ms.rotateX(swayPitchDeg)
            ms.translate(
                0.26f - bobX - swingPhase * 0.24f,
                -0.22f - bobY - reloadDip + breathe - swingPhase * 0.06f,
                -0.44f + recoilBack - swingPhase * 0.16f
            )
            ms.rotateX(6f + recoilKickDeg + reloadTiltDeg - swingPhase * 42f)
            ms.rotateY(-8f + swingPhase * 52f)
            ms.rotateZ(swingPhase * 34f)

            // Properly oriented horizontal forearm sleeve & cuff extending forward from right shoulder to wrist
            ms.push()
            ms.translate(0.055f, -0.042f, 0.225f)
            ms.rotateY(-10f)
            ms.rotateX(82f)
            drawLocalCyl(TextureKind.PLAYER_SLEEVE, 0f, 0f, 0f, 0.088f, 0.34f, 0.088f, 0.90f, 0.92f, 0.96f)
            ms.pop()

            ms.push()
            ms.translate(0.036f, -0.014f, 0.072f)
            ms.rotateY(-10f)
            ms.rotateX(82f)
            drawLocalCyl(TextureKind.DARK_WOOD, 0f, 0f, 0f, 0.082f, 0.044f, 0.082f, 0.45f, 0.36f, 0.30f)
            ms.pop()

            // Anatomically upright, forward-facing RIGHT HAND gripping the held item naturally!
            ms.push()
            ms.translate(0.0f, 0.0f, 0.0f)
            drawCallback(firstPersonRightHand, TextureKind.PLAYER_SKIN, ms.current(), 0.96f, 0.90f, 0.85f)
            ms.pop()

            drawHeldItemModel(heldItem, loadedDarts)
        }
    }

    private fun drawHeldItemModel(item: ItemId, loadedDarts: Int) {
        when (item) {
            ItemId.WOODEN_TRANQ_GUN -> {
                // Detailed gothic mahogany & brass double-barrel Wooden Tranquilizer Pistol seated cleanly in right palm
                drawLocalBox(TextureKind.DARK_WOOD, 0.005f, -0.010f, -0.020f, 0.044f, 0.125f, 0.062f, 0.82f, 0.54f, 0.34f)
                setSpecPower(0.88f)
                drawLocalBox(TextureKind.SAFE_METAL, 0.005f, 0.064f, -0.105f, 0.058f, 0.054f, 0.245f, 0.86f, 0.90f, 0.95f)
                // Brass breach block, trigger guard & rear iron sight
                drawLocalBox(TextureKind.GOLD_BRASS, 0.005f, 0.056f, -0.015f, 0.064f, 0.046f, 0.072f, 0.98f, 0.84f, 0.42f)
                drawLocalBox(TextureKind.GOLD_BRASS, 0.005f, 0.012f, -0.068f, 0.016f, 0.038f, 0.056f, 0.95f, 0.80f, 0.38f)
                drawLocalBox(TextureKind.GOLD_BRASS, 0.005f, 0.098f, -0.215f, 0.016f, 0.024f, 0.016f, 1.0f, 0.88f, 0.45f)
                // Twin tranquilizer barrels
                ms.push()
                ms.translate(-0.011f, 0.074f, -0.165f)
                ms.rotateX(90f)
                drawLocalCyl(TextureKind.RUSTED_IRON, 0f, 0f, 0f, 0.022f, 0.24f, 0.022f, 0.78f, 0.82f, 0.88f)
                ms.pop()
                ms.push()
                ms.translate(0.021f, 0.074f, -0.165f)
                ms.rotateX(90f)
                drawLocalCyl(TextureKind.RUSTED_IRON, 0f, 0f, 0f, 0.022f, 0.24f, 0.022f, 0.78f, 0.82f, 0.88f)
                ms.pop()
                setSpecPower(0.38f)
                // Visible wooden sedative darts tipped in glowing cyan inside chambers
                if (loadedDarts >= 1) {
                    ms.push()
                    ms.translate(-0.011f, 0.074f, -0.290f)
                    ms.rotateX(90f)
                    drawLocalCyl(TextureKind.DARK_WOOD, 0f, 0f, 0f, 0.014f, 0.085f, 0.014f, 0.98f, 0.74f, 0.42f)
                    setUnlit(true)
                    drawLocalSphere(TextureKind.ITEM_CYAN, 0f, -0.042f, 0f, 0.018f, 0.022f, 0.018f, 0.25f, 1.0f, 0.72f)
                    setUnlit(false)
                    ms.pop()
                }
                if (loadedDarts >= 2) {
                    ms.push()
                    ms.translate(0.021f, 0.074f, -0.290f)
                    ms.rotateX(90f)
                    drawLocalCyl(TextureKind.DARK_WOOD, 0f, 0f, 0f, 0.014f, 0.085f, 0.014f, 0.98f, 0.74f, 0.42f)
                    setUnlit(true)
                    drawLocalSphere(TextureKind.ITEM_CYAN, 0f, -0.042f, 0f, 0.018f, 0.022f, 0.018f, 0.25f, 1.0f, 0.72f)
                    setUnlit(false)
                    ms.pop()
                }
            }
            ItemId.WOODEN_DART -> {
                ms.push()
                ms.translate(0.004f, 0.008f, -0.075f)
                ms.rotateX(90f)
                drawLocalCyl(TextureKind.DARK_WOOD, 0f, 0f, 0f, 0.018f, 0.24f, 0.018f, 0.96f, 0.72f, 0.38f)
                setUnlit(true)
                drawLocalSphere(TextureKind.ITEM_CYAN, 0f, -0.12f, 0f, 0.024f, 0.034f, 0.024f, 0.25f, 1.0f, 0.72f)
                setUnlit(false)
                drawLocalBox(TextureKind.ITEM_RED, 0f, 0.11f, 0f, 0.050f, 0.040f, 0.010f, 0.96f, 0.24f, 0.24f)
                ms.pop()
            }
            ItemId.CELL_KEY, ItemId.RUSTY_KEY, ItemId.OFFICE_KEY, ItemId.SAFE_KEY,
            ItemId.MOUNTAIN_GATE_KEY, ItemId.ROAD_KEY, ItemId.MINE_KEY,
            ItemId.MINE_CONTROL_KEY, ItemId.DEFENSE_KEY,
            ItemId.LAB_SAFE_KEY, ItemId.LOWER_CORRIDOR_KEY, ItemId.GENIE_ESCAPE_KEY -> {
                val (tex, r, g, b) = keyVisual(item)
                setSpecPower(0.92f)
                // Key bow held securely between thumb & index finger, blade extending forward (-Z)
                drawLocalCyl(tex, 0.005f, 0.012f, -0.012f, 0.068f, 0.016f, 0.068f, r, g, b)
                drawLocalBox(tex, 0.005f, 0.012f, -0.115f, 0.020f, 0.016f, 0.175f, r, g, b)
                drawLocalBox(tex, 0.026f, 0.012f, -0.178f, 0.030f, 0.016f, 0.020f, r, g, b)
                drawLocalBox(tex, 0.022f, 0.012f, -0.145f, 0.022f, 0.016f, 0.018f, r, g, b)
                setSpecPower(0.38f)
            }
            ItemId.MUSIC_DISC_1, ItemId.MUSIC_DISC_2, ItemId.MUSIC_DISC_3, ItemId.MUSIC_DISC_4 -> {
                val (lTex, lr, lg, lb) = when (item) {
                    ItemId.MUSIC_DISC_1 -> QuadTex(TextureKind.ITEM_RED, 1.0f, 0.24f, 0.22f)
                    ItemId.MUSIC_DISC_2 -> QuadTex(TextureKind.ITEM_CYAN, 0.26f, 0.76f, 1.0f)
                    ItemId.MUSIC_DISC_3 -> QuadTex(TextureKind.GHOST_GREEN, 0.26f, 0.96f, 0.44f)
                    else -> QuadTex(TextureKind.ITEM_GOLD, 1.0f, 0.84f, 0.22f)
                }
                drawLocalCyl(TextureKind.VAMPIRE_HAIR, 0.0f, 0.012f, -0.105f, 0.22f, 0.016f, 0.22f, 0.16f, 0.16f, 0.20f)
                setUnlit(true)
                drawLocalCyl(lTex, 0.0f, 0.016f, -0.105f, 0.09f, 0.018f, 0.09f, lr, lg, lb)
                setUnlit(false)
            }
            ItemId.ANCIENT_LANTERN -> {
                setSpecPower(0.92f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0.0f, 0.04f, -0.10f, 0.16f, 0.11f, 0.16f, 1.0f, 0.86f, 0.36f)
                drawLocalBox(TextureKind.GOLD_BRASS, 0.0f, 0.06f, -0.19f, 0.05f, 0.05f, 0.12f, 1.0f, 0.86f, 0.36f)
                setUnlit(true)
                drawLocalCyl(TextureKind.GENIE_AURA, 0.0f, 0.13f, -0.10f, 0.06f, 0.09f, 0.06f, 0.38f, 0.96f, 1.0f)
                setUnlit(false)
            }
            ItemId.SMALL_LAMP -> {
                drawLocalCyl(TextureKind.GOLD_BRASS, 0.0f, 0.01f, -0.08f, 0.11f, 0.04f, 0.11f, 1.0f, 0.86f, 0.38f)
                setUnlit(true)
                drawLocalCyl(TextureKind.ITEM_GOLD, 0.0f, 0.08f, -0.08f, 0.09f, 0.12f, 0.09f, 1.0f, 0.90f, 0.36f)
                setUnlit(false)
            }
            ItemId.FOREST_KNIFE -> {
                // Gleaming Part 2 Hunting Knife gripped upright in right hand ready to slash ghosts!
                drawLocalBox(TextureKind.DARK_WOOD, 0.004f, -0.005f, -0.015f, 0.036f, 0.115f, 0.042f, 0.54f, 0.34f, 0.20f)
                setSpecPower(0.95f)
                drawLocalBox(TextureKind.GOLD_BRASS, 0.004f, 0.058f, -0.022f, 0.088f, 0.022f, 0.044f, 1.0f, 0.86f, 0.40f)
                setUnlit(true)
                drawLocalBox(TextureKind.SAFE_METAL, 0.004f, 0.175f, -0.065f, 0.018f, 0.24f, 0.058f, 0.86f, 0.98f, 0.94f)
                setUnlit(false)
                setSpecPower(0.38f)
            }
            ItemId.PLIERS -> {
                drawLocalBox(TextureKind.ITEM_RED, -0.014f, 0.004f, -0.012f, 0.022f, 0.022f, 0.145f, 0.95f, 0.22f, 0.20f)
                drawLocalBox(TextureKind.ITEM_RED, 0.024f, 0.004f, -0.012f, 0.022f, 0.022f, 0.145f, 0.95f, 0.22f, 0.20f)
                setSpecPower(0.88f)
                drawLocalCyl(TextureKind.SAFE_METAL, 0.005f, 0.008f, -0.088f, 0.050f, 0.030f, 0.050f, 0.95f, 0.96f, 1.0f)
                drawLocalBox(TextureKind.SAFE_METAL, -0.009f, 0.008f, -0.145f, 0.022f, 0.026f, 0.082f, 0.95f, 0.96f, 1.0f)
                drawLocalBox(TextureKind.SAFE_METAL, 0.019f, 0.008f, -0.145f, 0.022f, 0.026f, 0.082f, 0.95f, 0.96f, 1.0f)
                setSpecPower(0.38f)
            }
            ItemId.MECHANICAL_HANDLE, ItemId.MINECART_HANDLE -> {
                setSpecPower(0.82f)
                drawLocalBox(TextureKind.RUSTED_IRON, 0.005f, 0.008f, -0.065f, 0.034f, 0.034f, 0.24f, 0.9f, 0.85f, 0.8f)
                drawLocalBox(TextureKind.GOLD_BRASS, 0.005f, 0.008f, -0.185f, 0.15f, 0.036f, 0.036f, 1.0f, 0.86f, 0.45f)
                setSpecPower(0.38f)
            }
            ItemId.BLAST_CHARGE -> {
                drawLocalBox(TextureKind.ITEM_RED, -0.005f, 0.016f, -0.052f, 0.105f, 0.076f, 0.132f, 0.95f, 0.22f, 0.18f)
                drawLocalBox(TextureKind.RUSTED_IRON, -0.005f, 0.058f, -0.052f, 0.076f, 0.020f, 0.076f, 0.8f, 0.82f, 0.86f)
                setUnlit(true)
                drawLocalBox(TextureKind.EYE_CRIMSON, -0.005f, 0.072f, -0.070f, 0.024f, 0.020f, 0.024f, 1.0f, 0.3f, 0.15f)
                setUnlit(false)
            }
            ItemId.DETONATOR_TRIGGER -> {
                drawLocalBox(TextureKind.SAFE_METAL, 0.002f, 0.018f, -0.045f, 0.084f, 0.112f, 0.066f, 0.82f, 0.86f, 0.92f)
                drawLocalCyl(TextureKind.RUSTED_IRON, -0.030f, 0.105f, -0.052f, 0.012f, 0.095f, 0.012f, 0.78f, 0.80f, 0.85f)
                setUnlit(true)
                drawLocalBox(TextureKind.ITEM_CYAN, 0.012f, 0.088f, -0.045f, 0.038f, 0.032f, 0.038f, 0.25f, 1.0f, 0.62f)
                setUnlit(false)
            }
            ItemId.BATTERY -> {
                drawLocalCyl(TextureKind.ITEM_CYAN, 0.002f, 0.010f, -0.040f, 0.050f, 0.086f, 0.050f, 0.28f, 0.88f, 0.95f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0.002f, 0.058f, -0.040f, 0.026f, 0.020f, 0.026f, 1.0f, 0.88f, 0.4f)
            }
            ItemId.FLASHLIGHT -> {}
        }
    }

    // =========================================================================
    // ZERO-ALLOCATION ANATOMICAL JOINT HELPERS (WITH SPHERICAL SHOULDER/KNEE CAPS!)
    // =========================================================================

    private fun drawTwoSegmentLeg(
        hipX: Float, hipY: Float, hipPitch: Float, kneeFlex: Float,
        thighLen: Float, shinLen: Float, thick: Float,
        tex: TextureKind, r: Float, g: Float, b: Float
    ) {
        ms.push()
        ms.translate(hipX, hipY, 0f)
        // Un-squashed hip joint sphere
        val hipD = 0.165f * thick
        drawLocalSphere(tex, 0f, 0f, 0f, hipD, hipD, hipD, r, g, b)
        ms.rotateX(hipPitch)
        ms.push()
        ms.scale(thick, thighLen, thick)
        drawCallback(anchoredLimb, tex, ms.current(), r, g, b)
        ms.pop()
        ms.translate(0f, -thighLen, 0f)
        // Un-squashed knee joint sphere
        val kneeD = 0.142f * thick
        drawLocalSphere(tex, 0f, 0f, 0f, kneeD, kneeD, kneeD, r * 0.96f, g * 0.96f, b * 0.96f)
        ms.rotateX(kneeFlex)
        ms.push()
        ms.scale(thick * 0.84f, shinLen, thick * 0.84f)
        drawCallback(anchoredLimb, tex, ms.current(), r * 0.94f, g * 0.94f, b * 0.94f)
        ms.pop()
        // Sculpted gothic leather boot pointing forward (+Z)
        ms.push()
        ms.translate(0f, -shinLen + 0.042f, 0f)
        val bootScale = thick.coerceIn(0.85f, 1.32f)
        ms.scale(bootScale, 0.95f, bootScale)
        drawCallback(sculptedBoot, TextureKind.VAMPIRE_HAIR, ms.current(), 0.48f, 0.44f, 0.46f)
        ms.pop()
        ms.pop()
    }

    private fun drawAnatomicalArm(
        shX: Float, shY: Float, shZ: Float,
        shPitch: Float, shRollOut: Float, elbowPitch: Float,
        upperLen: Float, foreLen: Float, thick: Float, shoulderRadius: Float,
        sleeveTex: TextureKind, handTex: TextureKind,
        sleeveR: Float, sleeveG: Float, sleeveB: Float,
        handR: Float, handG: Float, handB: Float,
        useClaws: Boolean = false,
        cuffTex: TextureKind? = null
    ) {
        ms.push()
        ms.translate(shX, shY, shZ)
        // Un-squashed 1:1 rounded deltoid shoulder cap seated inside the torso — ZERO shoulder gap at ANY angle!
        val shDiam = shoulderRadius * 2f
        drawLocalSphere(sleeveTex, 0f, 0f, 0f, shDiam, shDiam * 1.02f, shDiam * 0.96f, sleeveR, sleeveG, sleeveB)
        ms.rotateX(shPitch)
        ms.rotateZ(shRollOut)
        ms.push()
        ms.scale(thick, upperLen, thick)
        drawCallback(anchoredLimb, sleeveTex, ms.current(), sleeveR, sleeveG, sleeveB)
        ms.pop()
        ms.translate(0f, -upperLen, 0f)
        // Un-squashed elbow joint sphere
        val elbD = 0.140f * thick
        drawLocalSphere(sleeveTex, 0f, 0f, 0f, elbD, elbD, elbD, sleeveR * 0.96f, sleeveG * 0.96f, sleeveB * 0.96f)
        ms.rotateX(elbowPitch)
        ms.push()
        ms.scale(thick * 0.85f, foreLen, thick * 0.85f)
        drawCallback(anchoredLimb, sleeveTex, ms.current(), sleeveR * 0.95f, sleeveG * 0.95f, sleeveB * 0.95f)
        ms.pop()
        if (cuffTex != null) {
            drawLocalCyl(cuffTex, 0f, -foreLen + 0.025f, 0f, 0.135f * thick, 0.045f, 0.135f * thick, 0.85f, 0.85f, 0.90f)
        }
        // Sculpted articulated hand (or elongated vampire talons)
        ms.push()
        ms.translate(0f, -foreLen, 0f)
        val hs = thick.coerceIn(0.85f, 1.25f)
        ms.scale(if (shX < 0f) -hs else hs, hs, hs)
        drawCallback(if (useClaws) clawedHand else sculptedHand, handTex, ms.current(), handR, handG, handB)
        ms.pop()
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
        ItemId.LAB_SAFE_KEY -> QuadTex(TextureKind.GHOST_GREEN, 0.32f, 0.96f, 0.62f)
        ItemId.LOWER_CORRIDOR_KEY -> QuadTex(TextureKind.GENIE_AURA, 0.42f, 0.84f, 1.0f)
        ItemId.GENIE_ESCAPE_KEY -> QuadTex(TextureKind.ITEM_GOLD, 1.0f, 0.94f, 0.42f)
        else -> QuadTex(TextureKind.GOLD_BRASS, 0.96f, 0.84f, 0.50f)
    }

    private data class QuadTex(val tex: TextureKind, val r: Float, val g: Float, val b: Float)
}
