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
    private lateinit var unitBeveledCube: Mesh
    private lateinit var unitSphere: Mesh
    private lateinit var unitCylinder: Mesh
    private lateinit var anchoredLimb: Mesh
    private lateinit var coatSkirtFlared: Mesh
    private lateinit var taperedTorso: Mesh
    private lateinit var broadTorso: Mesh
    private lateinit var nosferatuCoatTorso: Mesh
    private lateinit var sculptedBoot: Mesh
    private lateinit var sculptedHand: Mesh
    private lateinit var firstPersonRightHand: Mesh
    private lateinit var clawedHand: Mesh
    private lateinit var nosferatuHeadMesh: Mesh
    private lateinit var humanHeadMesh: Mesh
    private lateinit var sculptedJawMesh: Mesh
    private lateinit var nosferatuCollar: Mesh
    private lateinit var sculptedCape: Mesh
    private lateinit var sculptedToque: Mesh
    private lateinit var sculptedCleaverBlade: Mesh
    private lateinit var skeletonRibcageMesh: Mesh
    private lateinit var skeletonPelvisMesh: Mesh
    private lateinit var skeletonSkullMesh: Mesh
    private lateinit var batWing: Mesh
    private lateinit var contactShadowMesh: Mesh

    // Pre-allocated zero-GC animation scratchpad reused per character draw call
    private class AnimRig {
        var speedNorm = 0f
        var stride = 0f
        var bob = 0f
        var breathChest = 0f
        var breathShoulder = 0f
        var hipShiftX = 0f
        var pelvisTiltZ = 0f
        var torsoPitch = 0f
        var torsoYaw = 0f
        var torsoRoll = 0f
        var headYaw = 0f
        var headPitch = 0f
        var headTilt = 0f
        var jawOpenDeg = 0f
        var jawScaleY = 0.018f
        var armPitchL = 0f
        var armPitchR = 0f
        var armRollL = -7f
        var armRollR = 7f
        var elbowPitchL = -30f
        var elbowPitchR = -30f
        var wristFlexL = 0f
        var wristFlexR = 0f
        var anklePitchL = 0f
        var anklePitchR = 0f
        var capeBillow = -6f
        var dashTilt = 0f
        var stunSwayZ = 0f
        var fidgetL = 0f
        var fidgetR = 0f
    }

    private val rig = AnimRig()

    fun buildMeshes() {
        val c = MeshBuilder(); c.addBox(0f, 0f, 0f, 1f, 1f, 1f); unitCube = c.build()
        val bc = MeshBuilder(); bc.addChamferedBox(0f, 0f, 0f, 1f, 1f, 1f, 0.10f); unitBeveledCube = bc.build()
        val sp = MeshBuilder(); sp.addSphere(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, stacks = 8, slices = 12); unitSphere = sp.build()
        val cy = MeshBuilder(); cy.addCylinder(0f, 0f, 0f, 0.5f, 0.5f, 1f, 12); unitCylinder = cy.build()

        val lm = MeshBuilder(); lm.addAnchoredLimb(length = 1.0f, rTop = 0.090f, rBot = 0.068f, sides = 12); anchoredLimb = lm.build()
        val sk = MeshBuilder(); sk.addCylinder(0f, 0f, 0f, radiusBottom = 0.36f, radiusTop = 0.22f, height = 0.90f, sides = 14); coatSkirtFlared = sk.build()

        val tt = MeshBuilder()
        tt.addSculptedTorsoMesh(chestW = 0.50f, waistW = 0.35f, height = 0.68f, chestD = 0.29f, waistD = 0.24f, sides = 16)
        taperedTorso = tt.build()

        val bt = MeshBuilder()
        bt.addSculptedTorsoMesh(chestW = 0.72f, waistW = 0.76f, height = 0.74f, chestD = 0.48f, waistD = 0.54f, sides = 16)
        broadTorso = bt.build()

        val nct = MeshBuilder()
        nct.addNosferatuCoatTorsoMesh()
        nosferatuCoatTorso = nct.build()

        val boot = MeshBuilder(); boot.addSculptedBootMesh(); sculptedBoot = boot.build()
        val hand = MeshBuilder(); hand.addSculptedHandMesh(clawed = false); sculptedHand = hand.build()
        val fpHand = MeshBuilder(); fpHand.addFirstPersonRightHandMesh(); firstPersonRightHand = fpHand.build()
        val claw = MeshBuilder(); claw.addSculptedHandMesh(clawed = true); clawedHand = claw.build()

        val nh = MeshBuilder()
        nh.addSculptedHeadMesh(width = 0.28f, height = 0.37f, depth = 0.30f, pointedEars = true, sides = 20)
        nosferatuHeadMesh = nh.build()

        val hh = MeshBuilder()
        hh.addSculptedHeadMesh(width = 0.27f, height = 0.33f, depth = 0.28f, pointedEars = false, sides = 18)
        humanHeadMesh = hh.build()

        val jaw = MeshBuilder()
        jaw.addSculptedJawMesh(width = 0.145f, height = 0.088f, depth = 0.135f)
        sculptedJawMesh = jaw.build()

        val col = MeshBuilder()
        col.addNosferatuCollarMesh(cols = 12)
        nosferatuCollar = col.build()

        val cape = MeshBuilder()
        cape.addSculptedCapeMesh(topWidth = 0.54f, bottomWidth = 0.96f, length = 1.24f, cols = 12, rows = 7)
        sculptedCape = cape.build()

        val toque = MeshBuilder(); toque.addSculptedToqueMesh(sides = 16); sculptedToque = toque.build()
        val cleaver = MeshBuilder(); cleaver.addSculptedCleaverBladeMesh(); sculptedCleaverBlade = cleaver.build()

        val sRib = MeshBuilder(); sRib.addSkeletonRibcageMesh(sides = 16); skeletonRibcageMesh = sRib.build()
        val sPel = MeshBuilder(); sPel.addSkeletonPelvisMesh(); skeletonPelvisMesh = sPel.build()
        val sSku = MeshBuilder(); sSku.addSkeletonSkullMesh(sides = 18); skeletonSkullMesh = sSku.build()

        val bw = MeshBuilder(); bw.addBatWingMesh(span = 0.29f, chord = 0.15f); batWing = bw.build()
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
            EnemyType.GUEST_WORKER -> drawGuestWorker(enemy, baseY, scale, timeSec)
            EnemyType.DEAF_DWARF -> drawDeafDwarf(enemy, baseY, scale, timeSec)
        }
    }

    fun drawEnemyShadow(enemy: EnemyEntity) {
        val baseY = ManorMap.groundElevationAt(enemy.floor, enemy.x, enemy.z)
        val scale = characterScale(enemy.type)
        drawCharacterContactShadow(enemy, baseY, scale)
    }

    private fun characterScale(type: EnemyType): Float = when (type) {
        EnemyType.NOSFERATU -> 1.18f
        EnemyType.OLD_ASSISTANT -> 1.12f
        EnemyType.SKELETON_MAIN,
        EnemyType.SKELETON_SECOND,
        EnemyType.SKELETON_GARDEN -> 1.12f
        EnemyType.FAT_COOK -> 1.16f
        EnemyType.MAD_SCIENTIST -> 1.12f
        EnemyType.MINE_GIANT -> 1.54f
        EnemyType.MAZE_SPIDER -> 1.10f
        EnemyType.NOSFERATU_GHOST -> 1.18f
        EnemyType.GUEST_WORKER -> 1.12f
        EnemyType.DEAF_DWARF -> 0.84f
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
            val faintBreath = sin(timeSec * 1.4f + (e.id.hashCode() and 7)) * 0.008f
            ms.translate(e.x, baseY + (0.16f + faintBreath) * scale, e.z)
            ms.rotateY(yawDeg)
            ms.rotateX(-88f)
            ms.scale(scale, scale, scale)
            ms.translate(0f, -0.82f, 0f)
        } else {
            ms.translate(e.x + rig.hipShiftX * scale, baseY + (bob + extraY) * scale, e.z)
            ms.rotateY(yawDeg)
            if (rig.stunSwayZ != 0f) ms.rotateZ(rig.stunSwayZ)
            if (rig.dashTilt > 0.1f) ms.rotateZ(rig.dashTilt)
            ms.scale(scale, scale, scale)
        }
    }

    /**
     * Populates the zero-allocation [AnimRig] with >20 layered kinetic channels driven by AI state,
     * speed, timers, and per-character seed phase offsets so every character breathes, shifts weight,
     * scans peripherally, articulates heels/toes/wrists/jaws, crouches, lunges, dodges, and reels dynamically.
     */
    private fun computeCharacterAnim(e: EnemyEntity, timeSec: Float, maxStrideDeg: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        val attacking = e.aiState == EnemyAiState.DETECTED
        val inspecting = e.aiState == EnemyAiState.INSPECTING
        val investigating = e.aiState == EnemyAiState.INVESTIGATE
        val searching = e.aiState == EnemyAiState.SEARCH
        val stunned = e.aiState == EnemyAiState.STUNNED
        val working = e.aiState == EnemyAiState.PASSIVE_WORK
        val seed = (e.id.hashCode() and 31) * 0.37f
        val t = timeSec + seed

        rig.dashTilt = if (asleep) 0f else (e.dodgeFlashTimer / 0.45f).coerceIn(0f, 1f) * 26f
        rig.stunSwayZ = if (stunned) sin(timeSec * 19f + seed) * 9.5f else 0f

        if (asleep) {
            rig.speedNorm = 0f
            rig.stride = 0f
            rig.bob = 0f
            rig.breathChest = sin(t * 1.4f) * 0.008f
            rig.breathShoulder = 0f
            rig.hipShiftX = 0f
            rig.pelvisTiltZ = 0f
            rig.torsoPitch = 0f
            rig.torsoYaw = 0f
            rig.torsoRoll = 0f
            rig.headYaw = 16f
            rig.headPitch = 12f
            rig.headTilt = 8f
            rig.jawOpenDeg = 4f
            rig.jawScaleY = 0.014f
            rig.armPitchL = 12f
            rig.armPitchR = -8f
            rig.armRollL = -10f
            rig.armRollR = 10f
            rig.elbowPitchL = -16f
            rig.elbowPitchR = -14f
            rig.wristFlexL = 10f
            rig.wristFlexR = -8f
            rig.anklePitchL = 22f
            rig.anklePitchR = 18f
            rig.capeBillow = -2f
            rig.fidgetL = 0f
            rig.fidgetR = 0f
            return
        }

        val speedNorm = when {
            working || inspecting || stunned -> 0f
            attacking -> 0.85f
            chasing -> 1.0f
            investigating -> 0.68f
            searching -> 0.64f
            e.aiState == EnemyAiState.PATROL -> 0.58f
            else -> 0f
        }
        rig.speedNorm = speedNorm
        val stride = sin(e.animPhase) * (if (chasing || attacking) maxStrideDeg else maxStrideDeg * 0.62f) * speedNorm
        rig.stride = stride
        rig.bob = abs(sin(e.animPhase)) * (if (chasing) 0.052f else 0.036f) * speedNorm

        // Breathing & weight shifting (channels 1-4)
        val breathRate = if (chasing || attacking) 5.8f else if (stunned) 7.4f else 2.3f
        rig.breathChest = sin(t * breathRate) * (if (chasing) 0.034f else 0.024f)
        rig.breathShoulder = sin(t * breathRate - 0.5f) * 2.4f
        rig.hipShiftX = if (speedNorm < 0.05f) sin(t * 0.85f) * 0.018f else sin(e.animPhase) * 0.012f * speedNorm
        rig.pelvisTiltZ = if (speedNorm < 0.05f) sin(t * 0.85f) * 2.2f else -sin(e.animPhase) * 3.0f * speedNorm

        // Foot ankle heel-to-toe articulation (channels 5-6)
        rig.anklePitchL = if (speedNorm > 0.05f) -cos(e.animPhase) * 18f * speedNorm else 0f
        rig.anklePitchR = if (speedNorm > 0.05f) cos(e.animPhase) * 18f * speedNorm else 0f

        // Inspection 4-variant kinematics & search/investigate/stun postures (channels 7-14)
        var inspHeadYaw = e.headYaw * (180f / PI.toFloat())
        var inspHeadPitch = 0f
        var inspTorsoYaw = 0f
        var inspTorsoLean = 0f
        var inspArmRaise = 0f

        if (inspecting) {
            val it = timeSec * 1.55f + (e.id.hashCode() and 7) * 0.4f
            val phase = (it % 4.0f) / 4.0f
            when (e.inspectionVariant % 4) {
                0 -> {
                    inspHeadYaw = when {
                        phase < 0.28f -> sin(phase / 0.28f * PI.toFloat() * 0.5f) * 64f
                        phase < 0.58f -> cos((phase - 0.28f) / 0.30f * PI.toFloat()) * 64f
                        phase < 0.84f -> -64f + ((phase - 0.58f) / 0.26f) * 150f
                        else -> (1f - (phase - 0.84f) / 0.16f) * 86f
                    }
                    inspHeadPitch = sin(it * 2.4f) * 7f
                    inspTorsoYaw = inspHeadYaw * 0.36f
                    inspTorsoLean = 5f
                    inspArmRaise = 18f
                }
                1 -> {
                    inspHeadYaw = when {
                        phase < 0.30f -> -sin(phase / 0.30f * PI.toFloat() * 0.5f) * 68f
                        phase < 0.65f -> -68f - sin((phase - 0.30f) / 0.35f * PI.toFloat()) * 32f
                        else -> -68f * (1f - (phase - 0.65f) / 0.35f)
                    }
                    inspHeadPitch = 9f + sin(it * 1.8f) * 6f
                    inspTorsoYaw = inspHeadYaw * 0.40f
                    inspTorsoLean = 12f
                    inspArmRaise = 24f
                }
                2 -> {
                    inspHeadYaw = sin(it * 3.1f) * 58f
                    inspHeadPitch = -11f + sin(it * 2.2f) * 8f
                    inspTorsoYaw = inspHeadYaw * 0.28f
                    inspTorsoLean = -3f
                    inspArmRaise = 12f
                }
                else -> {
                    inspHeadYaw = sin(it * 1.4f) * 84f
                    inspHeadPitch = 11f
                    inspTorsoYaw = inspHeadYaw * 0.44f
                    inspTorsoLean = 14f
                    inspArmRaise = 28f
                }
            }
        } else if (searching) {
            inspHeadYaw += sin(t * 4.2f) * 44f
            inspHeadPitch = sin(t * 2.8f) * 9f
            inspTorsoLean = 9f
            inspArmRaise = 22f
        } else if (investigating) {
            inspHeadYaw += sin(t * 2.1f) * 26f
            inspHeadPitch = 6f
            inspTorsoLean = 11f
            inspArmRaise = 16f
        } else if (!chasing && !attacking && !stunned) {
            // Subtle eerie idle/patrol look glances
            inspHeadYaw += sin(t * 1.25f) * 14f + sin(t * 0.53f) * 8f
            inspHeadPitch = sin(t * 1.7f) * 4f
        }

        rig.headYaw = inspHeadYaw
        rig.headPitch = when {
            stunned -> -24f + sin(timeSec * 14f) * 12f
            attacking -> -12f
            chasing -> -7f
            else -> inspHeadPitch
        }
        rig.headTilt = when {
            stunned -> sin(timeSec * 12f) * 18f
            investigating -> sin(t * 2.3f) * 14f
            inspecting -> sin(t * 1.9f) * 10f
            chasing -> sin(e.animPhase) * 5f
            else -> sin(t * 0.9f) * 6f
        }

        rig.torsoPitch = when {
            stunned -> -16f + sin(timeSec * 13f) * 7f
            attacking -> 24f
            chasing -> 16f + abs(sin(e.animPhase)) * 4f
            else -> 4f + inspTorsoLean
        }
        rig.torsoYaw = when {
            stunned -> sin(timeSec * 10f) * 22f
            else -> inspTorsoYaw - stride * 0.34f
        }
        rig.torsoRoll = sin(e.animPhase) * 3.2f * speedNorm + rig.pelvisTiltZ * 0.6f

        // Jaw articulation & hand fidgets (channels 15-21)
        val roarWave = abs(sin(timeSec * 10.5f + seed))
        rig.jawOpenDeg = when {
            attacking -> 28f + roarWave * 10f
            chasing -> 16f + roarWave * 12f
            stunned -> 22f + abs(sin(timeSec * 16f)) * 8f
            investigating || inspecting -> 5f + abs(sin(t * 4.5f)) * 5f
            else -> 1.5f + (sin(t * breathRate) + 1f) * 1.5f
        }
        rig.jawScaleY = 0.014f + (rig.jawOpenDeg / 38f) * 0.048f

        rig.fidgetL = sin(t * 2.6f) * 9f
        rig.fidgetR = cos(t * 2.9f) * 9f

        when {
            stunned -> {
                rig.armPitchL = -108f + sin(timeSec * 15f) * 18f
                rig.armPitchR = -104f - sin(timeSec * 15f) * 18f
                rig.armRollL = -26f
                rig.armRollR = 26f
                rig.elbowPitchL = -68f
                rig.elbowPitchR = -68f
                rig.wristFlexL = sin(timeSec * 18f) * 22f
                rig.wristFlexR = -sin(timeSec * 18f) * 22f
            }
            attacking -> {
                val pounce = sin(timeSec * 14f) * 16f
                rig.armPitchL = -92f + pounce
                rig.armPitchR = -92f - pounce
                rig.armRollL = -24f
                rig.armRollR = 24f
                rig.elbowPitchL = -22f
                rig.elbowPitchR = -22f
                rig.wristFlexL = -24f + sin(timeSec * 18f) * 14f
                rig.wristFlexR = -24f - sin(timeSec * 18f) * 14f
            }
            chasing -> {
                val pump = sin(e.animPhase * 1.15f) * 22f
                rig.armPitchL = -66f + pump
                rig.armPitchR = -66f - pump
                rig.armRollL = -15f
                rig.armRollR = 15f
                rig.elbowPitchL = -34f + abs(sin(e.animPhase)) * 12f
                rig.elbowPitchR = -34f + abs(cos(e.animPhase)) * 12f
                rig.wristFlexL = -14f + sin(e.animPhase) * 16f
                rig.wristFlexR = -14f - sin(e.animPhase) * 16f
            }
            else -> {
                rig.armPitchL = -14f - stride * 0.78f - inspArmRaise + sin(t * breathRate) * 2.5f
                rig.armPitchR = -14f + stride * 0.78f - inspArmRaise * 0.55f + cos(t * breathRate) * 2.5f
                rig.armRollL = -7f - rig.breathShoulder * 0.4f
                rig.armRollR = 7f + rig.breathShoulder * 0.4f
                rig.elbowPitchL = -38f - inspArmRaise * 0.35f + sin(e.animPhase) * 6f * speedNorm
                rig.elbowPitchR = -38f - inspArmRaise * 0.25f - sin(e.animPhase) * 6f * speedNorm
                rig.wristFlexL = rig.fidgetL
                rig.wristFlexR = rig.fidgetR
            }
        }

        rig.capeBillow = -6f - speedNorm * 20f - rig.dashTilt * 0.55f +
            sin(timeSec * 6.4f + e.animPhase) * (3.0f + speedNorm * 6.5f) +
            (if (attacking) -14f else 0f)
    }

    // =========================================================================
    // 1. NOSFERATU — Towering 2.28m Aristocratic Vampire (Count Orlok Sculpt)
    // =========================================================================
    private fun drawNosferatu(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        computeCharacterAnim(e, timeSec, maxStrideDeg = 34f)

        applyRootTransform(e, baseY, scale, rig.bob, timeSec = timeSec)
        setSpecPower(0.36f)

        val lHip = if (asleep) 6f else rig.stride
        val rHip = if (asleep) -4f else -rig.stride
        val lKnee = if (asleep) 10f else (-rig.stride).coerceAtLeast(0f) * 0.78f
        val rKnee = if (asleep) 8f else rig.stride.coerceAtLeast(0f) * 0.78f
        drawTwoSegmentLeg(-0.12f, 0.90f, lHip, lKnee, 0.44f, 0.41f, 0.88f, TextureKind.VAMPIRE_COAT, 0.78f, 0.78f, 0.86f, anklePitch = rig.anklePitchL)
        drawTwoSegmentLeg(0.12f, 0.90f, rHip, rKnee, 0.44f, 0.41f, 0.88f, TextureKind.VAMPIRE_COAT, 0.78f, 0.78f, 0.86f, anklePitch = rig.anklePitchR)

        // Pelvis seal
        drawLocalSphere(TextureKind.VAMPIRE_COAT, 0f, 0.88f, 0f, 0.39f, 0.22f, 0.27f, 0.84f, 0.84f, 0.92f)

        // Spine & Tailored Victorian Frock Coat Torso (chest + integrated open-front pleated coattails)
        ms.push()
        ms.translate(0f, 0.88f + rig.breathChest * 0.22f, 0f)
        ms.rotateX(rig.torsoPitch)
        ms.rotateY(rig.torsoYaw)
        ms.rotateZ(rig.torsoRoll)

        ms.push()
        ms.scale(1.03f + rig.breathChest * 0.45f, 1.01f + rig.breathChest * 0.32f, 1.02f + rig.breathChest * 0.6f)
        drawCallback(nosferatuCoatTorso, TextureKind.VAMPIRE_COAT, ms.current(), 0.90f, 0.90f, 0.98f)
        ms.pop()
        // Sculpted crimson silk waistcoat lining visible inside the open frock coat V
        drawLocalBeveledBox(TextureKind.CARPET_CRIMSON, 0f, 0.31f, 0.124f, 0.135f, 0.44f, 0.045f, 0.68f, 0.12f, 0.18f)
        // Carved Victorian lapel folds & crimson cravat
        drawLocalBeveledBox(TextureKind.VAMPIRE_COAT, -0.088f, 0.42f, 0.136f, 0.070f, 0.32f, 0.028f, 0.82f, 0.82f, 0.90f)
        drawLocalBeveledBox(TextureKind.VAMPIRE_COAT, 0.088f, 0.42f, 0.136f, 0.070f, 0.32f, 0.028f, 0.82f, 0.82f, 0.90f)
        drawLocalBeveledBox(TextureKind.DARK_WOOD, 0f, 0.05f, 0f, 0.37f, 0.068f, 0.25f, 0.40f, 0.32f, 0.28f)
        setSpecPower(0.88f)
        drawLocalBeveledBox(TextureKind.GOLD_BRASS, 0f, 0.05f, 0.126f, 0.068f, 0.054f, 0.026f, 0.90f, 0.78f, 0.48f)
        drawLocalSphere(TextureKind.GOLD_BRASS, 0f, 0.52f, 0.145f, 0.038f, 0.044f, 0.022f, 0.94f, 0.80f, 0.42f)
        for (row in 0..2) {
            val by = 0.20f + row * 0.115f
            drawLocalSphere(TextureKind.GOLD_BRASS, -0.052f, by, 0.146f, 0.022f, 0.022f, 0.018f, 0.88f, 0.76f, 0.46f)
            drawLocalSphere(TextureKind.GOLD_BRASS, 0.052f, by, 0.146f, 0.022f, 0.022f, 0.018f, 0.88f, 0.76f, 0.46f)
        }
        setSpecPower(0.36f)

        // Billowing pleated velvet cape + inner crimson-tinted underside
        ms.push()
        ms.translate(0f, 0.59f, -0.10f)
        ms.rotateX(rig.capeBillow)
        ms.scale(1.04f, 1.02f, 1.0f)
        drawCallback(sculptedCape, TextureKind.VAMPIRE_COAT, ms.current(), 0.74f, 0.70f, 0.82f)
        ms.pop()

        // Continuous curved gothic bat-wing collar
        ms.push()
        ms.translate(0f, 0.58f, -0.01f)
        drawCallback(nosferatuCollar, TextureKind.VAMPIRE_COAT, ms.current(), 0.86f, 0.84f, 0.94f)
        ms.pop()

        // Deeply seated aristocratic clawed arms with animated wrist/talon articulation
        for (side in -1..1 step 2) {
            val isLeft = side < 0
            drawAnatomicalArm(
                shX = side * 0.220f,
                shY = 0.555f + rig.breathShoulder * 0.004f,
                shZ = 0.0f,
                shPitch = if (isLeft) rig.armPitchL else rig.armPitchR,
                shRollOut = if (isLeft) rig.armRollL else rig.armRollR,
                elbowPitch = if (isLeft) rig.elbowPitchL else rig.elbowPitchR,
                upperLen = 0.35f,
                foreLen = 0.34f,
                thick = 0.88f,
                shoulderRadius = 0.106f,
                sleeveTex = TextureKind.VAMPIRE_COAT,
                handTex = TextureKind.VAMPIRE_SKIN,
                sleeveR = 0.88f, sleeveG = 0.88f, sleeveB = 0.96f,
                handR = 0.92f, handG = 0.94f, handB = 0.88f,
                useClaws = true,
                cuffTex = TextureKind.VAMPIRE_HAIR,
                wristPitch = if (isLeft) rig.wristFlexL else rig.wristFlexR
            )
        }

        // Pale gaunt neck & continuous sculpted Count Orlok head + hinged fang jaw
        drawLocalCyl(TextureKind.VAMPIRE_SKIN, 0f, 0.69f, 0.01f, 0.125f, 0.24f, 0.125f, 0.88f, 0.90f, 0.85f)
        ms.push()
        ms.translate(0f, 0.73f, 0.018f)
        ms.rotateY(rig.headYaw)
        ms.rotateX(rig.headPitch)
        ms.rotateZ(rig.headTilt)

        drawCallback(nosferatuHeadMesh, TextureKind.VAMPIRE_SKIN, ms.current(), 0.94f, 0.96f, 0.90f)
        // Sunken shadow brow & orbital hollows
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, -0.056f, 0.188f, 0.114f, 0.078f, 0.058f, 0.048f, 0.16f, 0.14f, 0.18f)
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, 0.056f, 0.188f, 0.114f, 0.078f, 0.058f, 0.048f, 0.16f, 0.14f, 0.18f)
        if (!asleep) {
            setUnlit(true)
            val glare = if (chasing || e.aiState == EnemyAiState.DETECTED) 1.0f else 0.84f
            drawLocalSphere(TextureKind.EYE_CRIMSON, -0.056f, 0.188f, 0.138f, 0.026f, 0.022f, 0.018f, glare, 0.78f, 0.78f)
            drawLocalSphere(TextureKind.EYE_CRIMSON, 0.056f, 0.188f, 0.138f, 0.026f, 0.022f, 0.018f, glare, 0.78f, 0.78f)
            setUnlit(false)
        }
        // Dark mouth cavity + twin protruding upper fangs + hinged pale mandible jaw!
        drawLocalBox(TextureKind.VAMPIRE_HAIR, 0f, 0.088f - rig.jawScaleY * 0.14f, 0.122f, 0.104f, rig.jawScaleY, 0.032f, 0.18f, 0.03f, 0.05f)
        drawLocalCyl(TextureKind.BONE, -0.027f, 0.094f, 0.136f, 0.012f, 0.040f, 0.012f, 1.0f, 0.98f, 0.94f)
        drawLocalCyl(TextureKind.BONE, 0.027f, 0.094f, 0.136f, 0.012f, 0.040f, 0.012f, 1.0f, 0.98f, 0.94f)
        ms.push()
        ms.translate(0f, 0.072f, 0.025f)
        ms.rotateX(rig.jawOpenDeg)
        drawCallback(sculptedJawMesh, TextureKind.VAMPIRE_SKIN, ms.current(), 0.90f, 0.92f, 0.86f)
        drawLocalCyl(TextureKind.BONE, -0.022f, -0.015f, 0.106f, 0.010f, 0.026f, 0.010f, 0.98f, 0.96f, 0.92f)
        drawLocalCyl(TextureKind.BONE, 0.022f, -0.015f, 0.106f, 0.010f, 0.026f, 0.010f, 0.98f, 0.96f, 0.92f)
        ms.pop()

        ms.pop() // head
        ms.pop() // torso
    }

    // =========================================================================
    // 2. OLD ASSISTANT — 1.98m Hunched Caretaker with Victorian Coat & Brass Lantern
    // =========================================================================
    private fun drawOldAssistant(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        computeCharacterAnim(e, timeSec, maxStrideDeg = 27f)

        applyRootTransform(e, baseY, scale, rig.bob, timeSec = timeSec)
        setSpecPower(0.26f)

        drawTwoSegmentLeg(-0.115f, 0.84f, if (asleep) 5f else rig.stride, if (asleep) 8f else (-rig.stride).coerceAtLeast(0f) * 0.68f, 0.41f, 0.39f, 0.85f, TextureKind.SERVANT_GARB, 0.72f, 0.68f, 0.65f, anklePitch = rig.anklePitchL)
        drawTwoSegmentLeg(0.115f, 0.84f, if (asleep) -5f else -rig.stride, if (asleep) 6f else rig.stride.coerceAtLeast(0f) * 0.68f, 0.41f, 0.39f, 0.85f, TextureKind.SERVANT_GARB, 0.72f, 0.68f, 0.65f, anklePitch = rig.anklePitchR)

        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0.83f, 0f, 0.38f, 0.20f, 0.26f, 0.84f, 0.80f, 0.74f)
        ms.push()
        ms.translate(0f, 0.54f, 0f)
        ms.scale(0.90f, 0.76f, 0.78f)
        drawCallback(coatSkirtFlared, TextureKind.SERVANT_GARB, ms.current(), 0.84f, 0.80f, 0.74f)
        ms.pop()

        ms.push()
        ms.translate(0f, 0.83f + rig.breathChest * 0.2f, 0f)
        ms.rotateX(if (asleep) 0f else (if (chasing) 20f else 12f) + rig.torsoPitch * 0.65f)
        ms.rotateY(rig.torsoYaw)
        ms.rotateZ(rig.torsoRoll * 0.85f)

        ms.push()
        ms.scale(0.98f + rig.breathChest * 0.4f, 0.96f + rig.breathChest * 0.3f, 1.02f + rig.breathChest * 0.5f)
        drawCallback(taperedTorso, TextureKind.SERVANT_GARB, ms.current(), 0.88f, 0.84f, 0.78f)
        ms.pop()
        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0.54f, -0.05f, 0.50f, 0.26f, 0.30f, 0.76f, 0.72f, 0.68f)
        drawLocalBeveledBox(TextureKind.FABRIC_LINEN, 0f, 0.54f, 0.125f, 0.105f, 0.145f, 0.032f, 0.86f, 0.84f, 0.78f)
        drawLocalBeveledBox(TextureKind.DARK_WOOD, 0f, 0.08f, 0f, 0.35f, 0.062f, 0.23f, 0.40f, 0.30f, 0.22f)

        drawAnatomicalArm(
            shX = -0.205f, shY = 0.53f + rig.breathShoulder * 0.003f, shZ = 0.01f,
            shPitch = if (asleep) 10f else rig.armPitchL,
            shRollOut = rig.armRollL,
            elbowPitch = rig.elbowPitchL,
            upperLen = 0.32f, foreLen = 0.30f, thick = 0.85f, shoulderRadius = 0.098f,
            sleeveTex = TextureKind.SERVANT_GARB, handTex = TextureKind.SERVANT_SKIN,
            sleeveR = 0.86f, sleeveG = 0.82f, sleeveB = 0.78f,
            handR = 0.90f, handG = 0.82f, handB = 0.74f,
            wristPitch = rig.wristFlexL
        )

        // Right arm holding ornate brass cage oil lantern with weighted inertia swing
        ms.push()
        ms.translate(0.205f, 0.53f + rig.breathShoulder * 0.003f, 0.01f)
        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0f, 0f, 0.195f, 0.195f, 0.185f, 0.86f, 0.82f, 0.78f)
        val lanPitch = if (asleep) 14f else if (e.aiState == EnemyAiState.INSPECTING || e.aiState == EnemyAiState.SEARCH) -74f + sin(timeSec * 2.8f) * 10f else if (chasing) -62f else -50f + rig.fidgetR * 0.3f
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
        ms.translate(0f, -0.37f, 0.04f)
        val lanPendulum = if (asleep) 0f else sin(e.animPhase) * 16f * rig.speedNorm + sin(timeSec * 2.3f) * 4.0f
        ms.rotateX(-lanPitch + 42f + lanPendulum)
        ms.rotateZ(if (asleep) 0f else cos(e.animPhase) * 8f * rig.speedNorm)
        setSpecPower(0.85f)
        drawLocalCyl(TextureKind.GOLD_BRASS, 0f, 0.05f, 0f, 0.055f, 0.06f, 0.055f, 0.88f, 0.74f, 0.40f)
        drawLocalCyl(TextureKind.RUSTED_IRON, 0f, -0.02f, 0f, 0.145f, 0.045f, 0.145f, 0.68f, 0.64f, 0.62f)
        drawLocalCyl(TextureKind.RUSTED_IRON, 0f, -0.22f, 0f, 0.135f, 0.045f, 0.135f, 0.68f, 0.64f, 0.62f)
        drawLocalCyl(TextureKind.RUSTED_IRON, -0.062f, -0.12f, 0f, 0.015f, 0.18f, 0.015f, 0.52f, 0.48f, 0.46f)
        drawLocalCyl(TextureKind.RUSTED_IRON, 0.062f, -0.12f, 0f, 0.015f, 0.18f, 0.015f, 0.52f, 0.48f, 0.46f)
        setSpecPower(0.26f)
        setUnlit(true)
        val glow = if (asleep) 0.35f else 0.90f + sin(timeSec * 12f) * 0.10f
        drawLocalCyl(TextureKind.EYE_AMBER, 0f, -0.12f, 0f, 0.095f, 0.16f, 0.095f, 1.0f * glow, 0.82f * glow, 0.35f * glow)
        setUnlit(false)
        ms.pop() // lantern arm

        drawLocalCyl(TextureKind.SERVANT_SKIN, 0f, 0.63f, 0.025f, 0.120f, 0.22f, 0.120f, 0.86f, 0.78f, 0.70f)
        ms.push()
        ms.translate(0f, 0.66f, 0.042f)
        ms.rotateY(rig.headYaw)
        ms.rotateX(if (asleep) 10f else -10f + rig.headPitch)
        ms.rotateZ(rig.headTilt)
        drawCallback(humanHeadMesh, TextureKind.SERVANT_SKIN, ms.current(), 0.92f, 0.86f, 0.80f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, 0f, 0.21f, -0.055f, 0.25f, 0.17f, 0.21f, 0.86f, 0.86f, 0.90f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, -0.125f, 0.17f, -0.01f, 0.06f, 0.11f, 0.14f, 0.84f, 0.84f, 0.88f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, 0.125f, 0.17f, -0.01f, 0.06f, 0.11f, 0.14f, 0.84f, 0.84f, 0.88f)
        drawLocalBeveledBox(TextureKind.SERVANT_HAIR, -0.052f, 0.195f, 0.132f, 0.065f, 0.022f, 0.025f, 0.86f, 0.86f, 0.90f)
        drawLocalBeveledBox(TextureKind.SERVANT_HAIR, 0.052f, 0.195f, 0.132f, 0.065f, 0.022f, 0.025f, 0.86f, 0.86f, 0.90f)
        drawLocalBeveledBox(TextureKind.SERVANT_HAIR, 0f, 0.095f, 0.136f, 0.10f, 0.026f, 0.028f, 0.82f, 0.82f, 0.86f)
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
        computeCharacterAnim(e, timeSec, maxStrideDeg = 32f)
        val rattle = if (asleep) 0f else sin(timeSec * 16f + e.x) * (if (chasing) 4.4f else 1.5f)
        val isRoyal = e.type == EnemyType.SKELETON_SECOND
        val isGarden = e.type == EnemyType.SKELETON_GARDEN

        val br = if (isGarden) 0.82f else if (isRoyal) 1.0f else 0.95f
        val bg = if (isGarden) 0.90f else if (isRoyal) 0.94f else 0.92f
        val bb = if (isGarden) 0.78f else if (isRoyal) 0.80f else 0.85f

        applyRootTransform(e, baseY, scale, rig.bob, timeSec = timeSec)
        setSpecPower(0.45f)

        drawSkeletonLeg(-0.115f, 0.88f, if (asleep) 8f else rig.stride, if (asleep) 12f else (-rig.stride).coerceAtLeast(0f) * 0.72f, br, bg, bb, rig.anklePitchL)
        drawSkeletonLeg(0.115f, 0.88f, if (asleep) -6f else -rig.stride, if (asleep) 10f else rig.stride.coerceAtLeast(0f) * 0.72f, br, bg, bb, rig.anklePitchR)

        // Sculpted Pelvic Iliac Girdle + tattered crypt burial shroud
        ms.push()
        ms.translate(0f, 0.84f, 0f)
        drawCallback(skeletonPelvisMesh, TextureKind.BONE, ms.current(), br * 0.96f, bg * 0.96f, bb * 0.96f)
        ms.pop()
        ms.push()
        ms.translate(0f, 0.64f, 0f)
        ms.scale(0.66f, 0.56f, 0.58f)
        drawCallback(coatSkirtFlared, TextureKind.VAMPIRE_COAT, ms.current(), 0.42f, 0.40f, 0.44f)
        ms.pop()

        ms.push()
        ms.translate(0f, 0.88f, 0f)
        ms.rotateX(rig.torsoPitch)
        ms.rotateY(rig.torsoYaw)
        ms.rotateZ(rig.torsoRoll + rattle * 0.5f)

        drawCallback(skeletonRibcageMesh, TextureKind.BONE, ms.current(), br, bg, bb)
        drawLocalSphere(TextureKind.VAMPIRE_COAT, 0f, 0.57f, -0.025f, 0.48f, 0.19f, 0.27f, 0.38f, 0.36f, 0.42f)

        for (side in -1..1 step 2) {
            val isLeft = side < 0
            ms.push()
            ms.translate(side * 0.205f, 0.585f + rig.breathShoulder * 0.003f, 0.008f)
            drawLocalSphere(TextureKind.BONE, 0f, 0f, 0f, 0.125f, 0.125f, 0.125f, br, bg, bb)
            ms.rotateX(if (isLeft) rig.armPitchL else rig.armPitchR)
            ms.rotateZ(if (isLeft) rig.armRollL else rig.armRollR)
            ms.push()
            ms.scale(0.58f, 0.34f, 0.58f)
            drawCallback(anchoredLimb, TextureKind.BONE, ms.current(), br, bg, bb)
            ms.pop()
            ms.translate(0f, -0.34f, 0f)
            drawLocalSphere(TextureKind.BONE, 0f, 0f, 0f, 0.095f, 0.095f, 0.095f, br, bg, bb)
            ms.rotateX(if (isLeft) rig.elbowPitchL else rig.elbowPitchR)
            ms.push()
            ms.scale(0.50f, 0.32f, 0.50f)
            drawCallback(anchoredLimb, TextureKind.BONE, ms.current(), br, bg, bb)
            ms.pop()
            ms.push()
            ms.translate(0f, -0.32f, 0f)
            ms.rotateX(if (isLeft) rig.wristFlexL else rig.wristFlexR)
            ms.scale(if (side < 0) -0.92f else 0.92f, 0.96f, 0.78f)
            drawCallback(clawedHand, TextureKind.BONE, ms.current(), br, bg, bb)
            ms.pop()
            ms.pop()
        }

        ms.push()
        ms.translate(0f, 0.65f, 0.01f)
        ms.rotateY(rig.headYaw)
        ms.rotateX(rig.headPitch)
        ms.rotateZ(rig.headTilt + rattle)
        drawCallback(skeletonSkullMesh, TextureKind.BONE, ms.current(), br, bg, bb)
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, 0f, 0.115f, 0.132f, 0.036f, 0.044f, 0.024f, 0.06f, 0.06f, 0.08f)
        drawLocalBox(TextureKind.VAMPIRE_HAIR, 0f, 0.065f - rig.jawScaleY * 0.2f, 0.125f, 0.105f, 0.020f + rig.jawScaleY * 0.8f, 0.024f, 0.06f, 0.06f, 0.08f)
        // Hinged articulated lower bone jawbone!
        ms.push()
        ms.translate(0f, 0.056f, 0.018f)
        ms.rotateX(rig.jawOpenDeg * 0.85f)
        drawCallback(sculptedJawMesh, TextureKind.BONE, ms.current(), br * 0.92f, bg * 0.92f, bb * 0.92f)
        ms.pop()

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
                drawLocalBeveledBox(TextureKind.GOLD_BRASS, cos(a) * 0.095f, 0.365f, -0.01f + sin(a) * 0.095f, 0.032f, 0.055f, 0.032f, 1.0f, 0.90f, 0.42f)
            }
            setSpecPower(0.45f)
        }
        ms.pop() // skull
        ms.pop() // spine
    }

    private fun drawSkeletonLeg(
        hipX: Float, hipY: Float, hipPitch: Float, kneeFlex: Float,
        br: Float, bg: Float, bb: Float, anklePitch: Float = 0f
    ) {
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
        ms.rotateX(anklePitch)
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
        computeCharacterAnim(e, timeSec, maxStrideDeg = 24f)
        val waddle = if (asleep || working) 0f else sin(e.animPhase) * 5.2f * rig.speedNorm
        val chopCycle = sin(timeSec * 7.6f)
        val chopDown = chopCycle.coerceAtLeast(0f)

        applyRootTransform(e, baseY, scale, rig.bob, timeSec = timeSec)
        setSpecPower(0.24f)

        drawTwoSegmentLeg(-0.18f, 0.78f, if (asleep) 5f else rig.stride, if (asleep) 8f else (-rig.stride).coerceAtLeast(0f) * 0.55f, 0.38f, 0.36f, 1.32f, TextureKind.SERVANT_GARB, 0.42f, 0.40f, 0.44f, anklePitch = rig.anklePitchL)
        drawTwoSegmentLeg(0.18f, 0.78f, if (asleep) -5f else -rig.stride, if (asleep) 6f else rig.stride.coerceAtLeast(0f) * 0.55f, 0.38f, 0.36f, 1.32f, TextureKind.SERVANT_GARB, 0.42f, 0.40f, 0.44f, anklePitch = rig.anklePitchR)

        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0.78f, 0f, 0.68f, 0.28f, 0.48f, 0.42f, 0.40f, 0.44f)

        ms.push()
        ms.translate(0f, 0.77f + rig.breathChest * 0.22f, 0f)
        ms.rotateZ(waddle + rig.torsoRoll * 0.5f)
        ms.rotateX(if (asleep) 0f else if (working) 12f + chopDown * 6f else rig.torsoPitch * 0.65f)
        ms.rotateY(if (asleep) 0f else if (working) sin(timeSec * 1.4f) * 8f else rig.torsoYaw)

        ms.push()
        ms.scale(1.06f + rig.breathChest * 0.45f, 1.04f + rig.breathChest * 0.35f, 1.06f + rig.breathChest * 0.6f)
        drawCallback(broadTorso, TextureKind.COOK_APRON, ms.current(), 0.92f, 0.90f, 0.86f)
        ms.pop()
        drawLocalSphere(TextureKind.COOK_APRON, 0f, 0.28f, 0.14f, 0.66f + rig.breathChest * 0.6f, 0.54f, 0.44f + rig.breathChest * 0.8f, 0.94f, 0.92f, 0.88f)
        drawLocalBeveledBox(TextureKind.COOK_APRON, 0f, -0.06f, 0.21f, 0.54f, 0.36f, 0.08f, 0.90f, 0.88f, 0.84f)
        drawLocalSphere(TextureKind.ITEM_RED, -0.10f, 0.30f, 0.34f, 0.16f, 0.18f, 0.06f, 0.48f, 0.06f, 0.06f)
        drawLocalSphere(TextureKind.ITEM_RED, 0.12f, 0.18f, 0.33f, 0.14f, 0.15f, 0.06f, 0.42f, 0.05f, 0.05f)
        drawLocalCyl(TextureKind.DARK_WOOD, 0f, 0.10f, 0.02f, 0.76f, 0.07f, 0.58f, 0.38f, 0.25f, 0.18f)
        drawLocalCyl(TextureKind.ITEM_RED, 0f, 0.73f, 0.02f, 0.28f, 0.14f, 0.28f, 0.62f, 0.10f, 0.10f)

        val leftShPitch = if (asleep) 12f else if (working) -52f + sin(timeSec * 3.8f) * 7f else rig.armPitchL
        val leftElbPitch = if (asleep) -16f else if (working) -42f else rig.elbowPitchL
        drawAnatomicalArm(
            shX = -0.325f, shY = 0.61f + rig.breathShoulder * 0.003f, shZ = 0.01f,
            shPitch = leftShPitch, shRollOut = -10f, elbowPitch = leftElbPitch,
            upperLen = 0.34f, foreLen = 0.31f, thick = 1.24f, shoulderRadius = 0.138f,
            sleeveTex = TextureKind.COOK_APRON, handTex = TextureKind.SERVANT_SKIN,
            sleeveR = 0.92f, sleeveG = 0.90f, sleeveB = 0.86f,
            handR = 0.94f, handG = 0.80f, handB = 0.70f,
            wristPitch = rig.wristFlexL
        )

        ms.push()
        ms.translate(0.325f, 0.61f + rig.breathShoulder * 0.003f, 0.01f)
        drawLocalSphere(TextureKind.COOK_APRON, 0f, 0f, 0f, 0.28f, 0.28f, 0.26f, 0.92f, 0.90f, 0.86f)
        val cleaverSwing = when {
            asleep -> 12f
            working -> -92f + chopDown * 62f
            chasing -> -82f + sin(timeSec * 10.5f) * 34f
            else -> rig.armPitchR - 14f
        }
        ms.rotateX(cleaverSwing)
        ms.rotateZ(10f)
        ms.push()
        ms.scale(1.24f, 0.34f, 1.24f)
        drawCallback(anchoredLimb, TextureKind.COOK_APRON, ms.current(), 0.92f, 0.90f, 0.86f)
        ms.pop()
        ms.translate(0f, -0.34f, 0f)
        drawLocalSphere(TextureKind.SERVANT_SKIN, 0f, 0f, 0f, 0.20f, 0.20f, 0.20f, 0.92f, 0.78f, 0.68f)
        ms.rotateX(if (asleep) -10f else if (working) -28f + chopDown * 20f else rig.elbowPitchR)
        ms.push()
        ms.scale(1.08f, 0.30f, 1.08f)
        drawCallback(anchoredLimb, TextureKind.SERVANT_SKIN, ms.current(), 0.92f, 0.78f, 0.68f)
        ms.pop()
        ms.push()
        ms.translate(0f, -0.30f, 0f)
        ms.rotateX(if (working) chopDown * 18f else rig.wristFlexR)
        ms.scale(1.18f, 1.10f, 1.18f)
        drawCallback(sculptedHand, TextureKind.SERVANT_SKIN, ms.current(), 0.92f, 0.78f, 0.68f)
        ms.pop()
        ms.translate(0f, -0.34f, 0.08f)
        ms.rotateX(if (working) chopDown * 14f else 0f)
        drawLocalBeveledBox(TextureKind.DARK_WOOD, 0f, 0f, 0f, 0.048f, 0.050f, 0.19f, 0.62f, 0.38f, 0.24f)
        setSpecPower(1.0f)
        ms.push()
        ms.translate(0f, 0.04f, 0.06f)
        drawCallback(sculptedCleaverBlade, TextureKind.SAFE_METAL, ms.current(), 0.92f, 0.95f, 0.98f)
        ms.pop()
        drawLocalBox(TextureKind.ITEM_RED, 0f, -0.105f, 0.22f, 0.016f, 0.022f, 0.25f, 0.62f, 0.06f, 0.06f)
        setSpecPower(0.24f)
        ms.pop()

        drawLocalCyl(TextureKind.SERVANT_SKIN, 0f, 0.75f, 0.025f, 0.20f, 0.18f, 0.20f, 0.92f, 0.76f, 0.68f)
        ms.push()
        ms.translate(0f, 0.75f, 0.03f)
        ms.rotateY(if (asleep) 14f else if (working) sin(timeSec * 1.4f) * 14f else rig.headYaw)
        ms.rotateX(if (asleep) 10f else if (working) 18f + chopDown * 5f else rig.headPitch)
        ms.rotateZ(rig.headTilt)
        ms.push()
        ms.scale(1.18f, 1.04f, 1.14f)
        drawCallback(humanHeadMesh, TextureKind.SERVANT_SKIN, ms.current(), 0.94f, 0.78f, 0.70f)
        ms.pop()
        drawLocalSphere(TextureKind.SERVANT_SKIN, 0f, 0.04f, 0.04f, 0.24f, 0.10f, 0.20f, 0.90f, 0.74f, 0.66f)
        drawLocalBeveledBox(TextureKind.VAMPIRE_HAIR, -0.06f, 0.205f, 0.148f, 0.075f, 0.026f, 0.025f, 0.24f, 0.18f, 0.16f)
        drawLocalBeveledBox(TextureKind.VAMPIRE_HAIR, 0.06f, 0.205f, 0.148f, 0.075f, 0.026f, 0.025f, 0.24f, 0.18f, 0.16f)
        drawLocalBeveledBox(TextureKind.VAMPIRE_HAIR, 0f, 0.098f, 0.155f, 0.13f, 0.032f, 0.035f, 0.22f, 0.16f, 0.14f)
        if (!asleep && (chasing || e.aiState == EnemyAiState.DETECTED)) {
            drawLocalBox(TextureKind.VAMPIRE_HAIR, 0f, 0.068f, 0.148f, 0.11f, rig.jawScaleY, 0.028f, 0.24f, 0.05f, 0.06f)
        }
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, -0.060f, 0.175f, 0.130f, 0.068f, 0.046f, 0.042f, 0.14f, 0.12f, 0.14f)
        drawLocalSphere(TextureKind.VAMPIRE_HAIR, 0.060f, 0.175f, 0.130f, 0.068f, 0.046f, 0.042f, 0.14f, 0.12f, 0.14f)
        if (!asleep) {
            setUnlit(true)
            drawLocalSphere(TextureKind.EYE_AMBER, -0.060f, 0.175f, 0.146f, 0.022f, 0.020f, 0.016f, 1.0f, 0.88f, 0.66f)
            drawLocalSphere(TextureKind.EYE_AMBER, 0.060f, 0.175f, 0.146f, 0.022f, 0.020f, 0.016f, 1.0f, 0.88f, 0.66f)
            setUnlit(false)
        }
        ms.push()
        ms.translate(0f, 0.27f, -0.01f)
        ms.rotateX(-4f)
        drawCallback(sculptedToque, TextureKind.FABRIC_LINEN, ms.current(), 0.94f, 0.94f, 0.90f)
        ms.pop()
        ms.pop()
        ms.pop()
    }

    // =========================================================================
    // 5. MAD SCIENTIST — 1.98m Lab Coat, Glowing Brass Goggles & Dual Flasks
    // =========================================================================
    private fun drawMadScientist(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        val working = e.aiState == EnemyAiState.PASSIVE_WORK
        computeCharacterAnim(e, timeSec, maxStrideDeg = 28f)
        val pourWave = sin(timeSec * 2.5f)
        val swirlWave = cos(timeSec * 5.0f)

        applyRootTransform(e, baseY, scale, rig.bob, timeSec = timeSec)
        setSpecPower(0.32f)

        drawTwoSegmentLeg(-0.115f, 0.85f, if (asleep) 4f else rig.stride, if (asleep) 10f else (-rig.stride).coerceAtLeast(0f) * 0.65f, 0.41f, 0.40f, 0.84f, TextureKind.SERVANT_GARB, 0.42f, 0.46f, 0.44f, anklePitch = rig.anklePitchL)
        drawTwoSegmentLeg(0.115f, 0.85f, if (asleep) -4f else -rig.stride, if (asleep) 8f else rig.stride.coerceAtLeast(0f) * 0.65f, 0.41f, 0.40f, 0.84f, TextureKind.SERVANT_GARB, 0.42f, 0.46f, 0.44f, anklePitch = rig.anklePitchR)

        drawLocalSphere(TextureKind.SCIENTIST_COAT, 0f, 0.84f, 0f, 0.38f, 0.20f, 0.26f, 0.92f, 0.95f, 0.91f)
        ms.push()
        ms.translate(0f, 0.56f, 0f)
        ms.scale(0.88f, 0.76f, 0.76f)
        drawCallback(coatSkirtFlared, TextureKind.SCIENTIST_COAT, ms.current(), 0.92f, 0.96f, 0.92f)
        ms.pop()

        ms.push()
        ms.translate(0f, 0.84f + rig.breathChest * 0.2f, 0f)
        ms.rotateX(if (asleep) 0f else if (working) 11f else rig.torsoPitch * 0.75f)
        ms.rotateY(if (asleep) 0f else if (working) pourWave * 10f else rig.torsoYaw)
        ms.rotateZ(rig.torsoRoll)

        ms.push()
        ms.scale(0.98f + rig.breathChest * 0.4f, 0.98f + rig.breathChest * 0.3f, 0.98f + rig.breathChest * 0.5f)
        drawCallback(taperedTorso, TextureKind.SCIENTIST_COAT, ms.current(), 0.93f, 0.97f, 0.92f)
        ms.pop()
        drawLocalBeveledBox(TextureKind.DARK_WOOD, 0f, 0.09f, 0f, 0.35f, 0.062f, 0.24f, 0.40f, 0.28f, 0.20f)
        setUnlit(true)
        drawLocalCyl(TextureKind.ITEM_CYAN, -0.14f, 0.09f, 0.11f, 0.032f, 0.095f, 0.032f, 0.25f, 0.95f, 0.75f)
        drawLocalCyl(TextureKind.EYE_AMBER, 0.14f, 0.09f, 0.11f, 0.032f, 0.095f, 0.032f, 0.95f, 0.65f, 0.20f)
        setUnlit(false)

        ms.push()
        ms.translate(-0.205f, 0.54f + rig.breathShoulder * 0.003f, 0f)
        drawLocalSphere(TextureKind.SCIENTIST_COAT, 0f, 0f, 0f, 0.195f, 0.195f, 0.185f, 0.93f, 0.97f, 0.92f)
        ms.rotateX(if (asleep) 12f else if (working) -62f - pourWave * 14f else rig.armPitchL)
        ms.rotateZ(if (working) 18f else rig.armRollL)
        ms.push()
        ms.scale(0.84f, 0.32f, 0.84f)
        drawCallback(anchoredLimb, TextureKind.SCIENTIST_COAT, ms.current(), 0.93f, 0.97f, 0.92f)
        ms.pop()
        ms.translate(0f, -0.32f, 0f)
        drawLocalSphere(TextureKind.SCIENTIST_COAT, 0f, 0f, 0f, 0.148f, 0.148f, 0.148f, 0.91f, 0.95f, 0.90f)
        ms.rotateX(if (asleep) -10f else if (working) -42f else rig.elbowPitchL)
        ms.push()
        ms.scale(0.75f, 0.29f, 0.75f)
        drawCallback(anchoredLimb, TextureKind.SCIENTIST_COAT, ms.current(), 0.91f, 0.95f, 0.90f)
        ms.pop()
        ms.push()
        ms.translate(0f, -0.29f, 0f)
        ms.rotateX(rig.wristFlexL)
        drawCallback(sculptedHand, TextureKind.VAMPIRE_HAIR, ms.current(), 0.26f, 0.30f, 0.28f)
        ms.pop()
        if (working && !asleep) {
            setUnlit(true)
            drawLocalCyl(TextureKind.ITEM_CYAN, 0f, -0.34f, 0.06f, 0.105f, 0.11f, 0.105f, 0.22f, 0.98f, 0.66f)
            drawLocalCyl(TextureKind.SAFE_METAL, 0f, -0.26f, 0.06f, 0.042f, 0.075f, 0.042f, 0.85f, 0.95f, 0.95f)
            setUnlit(false)
        }
        ms.pop()

        ms.push()
        ms.translate(0.205f, 0.54f + rig.breathShoulder * 0.003f, 0f)
        drawLocalSphere(TextureKind.SCIENTIST_COAT, 0f, 0f, 0f, 0.195f, 0.195f, 0.185f, 0.93f, 0.97f, 0.92f)
        ms.rotateX(if (asleep) -8f else if (working) -56f + pourWave * 18f else rig.armPitchR)
        ms.rotateZ(if (working) -22f + swirlWave * 10f else rig.armRollR)
        ms.push()
        ms.scale(0.84f, 0.32f, 0.84f)
        drawCallback(anchoredLimb, TextureKind.SCIENTIST_COAT, ms.current(), 0.93f, 0.97f, 0.92f)
        ms.pop()
        ms.translate(0f, -0.32f, 0f)
        drawLocalSphere(TextureKind.SCIENTIST_COAT, 0f, 0f, 0f, 0.148f, 0.148f, 0.148f, 0.91f, 0.95f, 0.90f)
        ms.rotateX(if (asleep) -10f else if (working) -48f else rig.elbowPitchR)
        ms.push()
        ms.scale(0.75f, 0.29f, 0.75f)
        drawCallback(anchoredLimb, TextureKind.SCIENTIST_COAT, ms.current(), 0.91f, 0.95f, 0.90f)
        ms.pop()
        ms.push()
        ms.translate(0f, -0.29f, 0f)
        ms.rotateX(rig.wristFlexR)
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

        drawLocalCyl(TextureKind.SERVANT_SKIN, 0f, 0.64f, 0.01f, 0.118f, 0.22f, 0.118f, 0.88f, 0.82f, 0.76f)
        ms.push()
        ms.translate(0f, 0.67f, 0.018f)
        ms.rotateY(if (asleep) -15f else if (working) pourWave * 16f else rig.headYaw)
        ms.rotateX(if (asleep) 12f else if (working) 18f else rig.headPitch)
        ms.rotateZ(rig.headTilt)
        drawCallback(humanHeadMesh, TextureKind.SERVANT_SKIN, ms.current(), 0.92f, 0.88f, 0.82f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, -0.145f, 0.23f, -0.02f, 0.13f, 0.15f, 0.17f, 0.94f, 0.94f, 0.98f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, 0.145f, 0.23f, -0.02f, 0.13f, 0.15f, 0.17f, 0.94f, 0.94f, 0.98f)
        drawLocalSphere(TextureKind.SERVANT_HAIR, 0f, 0.27f, -0.075f, 0.24f, 0.14f, 0.18f, 0.94f, 0.94f, 0.98f)
        setSpecPower(0.88f)
        drawLocalBeveledBox(TextureKind.DARK_WOOD, 0f, 0.18f, 0f, 0.295f, 0.042f, 0.27f, 0.40f, 0.28f, 0.18f)
        drawLocalCyl(TextureKind.GOLD_BRASS, -0.058f, 0.18f, 0.132f, 0.088f, 0.048f, 0.088f, 0.90f, 0.76f, 0.38f)
        drawLocalCyl(TextureKind.GOLD_BRASS, 0.058f, 0.18f, 0.132f, 0.088f, 0.048f, 0.088f, 0.90f, 0.76f, 0.38f)
        setSpecPower(0.32f)
        if (!asleep) {
            setUnlit(true)
            drawLocalSphere(TextureKind.ITEM_CYAN, -0.058f, 0.18f, 0.148f, 0.054f, 0.054f, 0.024f, 0.28f, 0.96f, 0.82f)
            drawLocalSphere(TextureKind.ITEM_CYAN, 0.058f, 0.18f, 0.148f, 0.054f, 0.054f, 0.024f, 0.28f, 0.96f, 0.82f)
            setUnlit(false)
        }
        ms.pop()
        ms.pop()
    }

    // =========================================================================
    // 6. MINE GIANT — 2.78m Towering Blind Subterranean Colossus
    // =========================================================================
    private fun drawMineGiant(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        val investigating = e.aiState == EnemyAiState.INVESTIGATE
        computeCharacterAnim(e, timeSec, maxStrideDeg = 28f)
        val stompBob = if (asleep) 0f else abs(sin(e.animPhase)) * 0.068f * rig.speedNorm
        val listenTilt = if (asleep) 0f else if (e.aiState == EnemyAiState.INSPECTING) sin(timeSec * 2.2f) * 20f else if (investigating) sin(timeSec * 3.8f) * 15f else rig.headTilt

        applyRootTransform(e, baseY, scale, stompBob, timeSec = timeSec)
        setSpecPower(0.20f)

        drawTwoSegmentLeg(-0.185f, 0.84f, if (asleep) 4f else rig.stride, if (asleep) 10f else (-rig.stride).coerceAtLeast(0f) * 0.58f, 0.42f, 0.38f, 1.38f, TextureKind.GIANT_SKIN, 0.80f, 0.78f, 0.74f, anklePitch = rig.anklePitchL)
        drawTwoSegmentLeg(0.185f, 0.84f, if (asleep) -4f else -rig.stride, if (asleep) 8f else rig.stride.coerceAtLeast(0f) * 0.58f, 0.42f, 0.38f, 1.38f, TextureKind.GIANT_SKIN, 0.80f, 0.78f, 0.74f, anklePitch = rig.anklePitchR)

        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0.83f, 0f, 0.66f, 0.28f, 0.46f, 0.48f, 0.42f, 0.38f)
        drawLocalBeveledBox(TextureKind.SERVANT_GARB, 0f, 0.77f, 0f, 0.56f, 0.24f, 0.38f, 0.48f, 0.42f, 0.36f)
        drawLocalBeveledBox(TextureKind.RUSTED_IRON, 0f, 0.86f, 0f, 0.58f, 0.072f, 0.40f, 0.58f, 0.56f, 0.60f)

        ms.push()
        ms.translate(0f, 0.84f + rig.breathChest * 0.28f, 0f)
        ms.rotateX(if (asleep) 0f else (if (chasing) 18f else 10f) + rig.torsoPitch * 0.5f)
        ms.rotateY(rig.torsoYaw * 0.75f)
        ms.rotateZ(sin(e.animPhase) * 4.2f * rig.speedNorm + rig.pelvisTiltZ)

        ms.push()
        ms.scale(1.08f + rig.breathChest * 0.5f, 1.06f + rig.breathChest * 0.4f, 0.98f + rig.breathChest * 0.7f)
        drawCallback(broadTorso, TextureKind.GIANT_SKIN, ms.current(), 0.86f, 0.84f, 0.80f)
        ms.pop()
        drawLocalSphere(TextureKind.GIANT_SKIN, 0f, 0.66f, -0.05f, 0.60f, 0.30f, 0.38f, 0.80f, 0.78f, 0.74f)
        drawLocalSphere(TextureKind.GIANT_SKIN, -0.15f, 0.50f, 0.14f, 0.24f, 0.22f, 0.18f, 0.88f, 0.86f, 0.82f)
        drawLocalSphere(TextureKind.GIANT_SKIN, 0.15f, 0.50f, 0.14f, 0.24f, 0.22f, 0.18f, 0.88f, 0.86f, 0.82f)
        setSpecPower(0.75f)
        drawLocalCyl(TextureKind.RUSTED_IRON, 0f, 0.74f, 0.02f, 0.30f, 0.10f, 0.30f, 0.58f, 0.56f, 0.60f)
        setSpecPower(0.20f)

        val sweepL = if (asleep) 12f else if (e.aiState == EnemyAiState.INSPECTING) -56f + sin(timeSec * 2.4f) * 22f else rig.armPitchL - 6f
        val sweepR = if (asleep) -10f else if (e.aiState == EnemyAiState.INSPECTING) -56f - sin(timeSec * 2.4f) * 22f else rig.armPitchR - 6f
        for (side in -1..1 step 2) {
            val isLeft = side < 0
            ms.push()
            ms.translate(side * 0.335f, 0.61f + rig.breathShoulder * 0.004f, 0.01f)
            drawLocalSphere(TextureKind.GIANT_SKIN, 0f, 0f, 0f, 0.30f, 0.29f, 0.27f, 0.86f, 0.84f, 0.80f)
            ms.rotateX(if (isLeft) sweepL else sweepR)
            ms.rotateZ(side * 12f)
            ms.push()
            ms.scale(1.32f, 0.42f, 1.32f)
            drawCallback(anchoredLimb, TextureKind.GIANT_SKIN, ms.current(), 0.86f, 0.84f, 0.80f)
            ms.pop()
            ms.translate(0f, -0.42f, 0f)
            drawLocalSphere(TextureKind.GIANT_SKIN, 0f, 0f, 0f, 0.22f, 0.22f, 0.22f, 0.84f, 0.82f, 0.78f)
            ms.rotateX(if (isLeft) rig.elbowPitchL else rig.elbowPitchR)
            ms.push()
            ms.scale(1.18f, 0.39f, 1.18f)
            drawCallback(anchoredLimb, TextureKind.GIANT_SKIN, ms.current(), 0.84f, 0.82f, 0.78f)
            ms.pop()
            setSpecPower(0.75f)
            drawLocalCyl(TextureKind.RUSTED_IRON, 0f, -0.34f, 0f, 0.19f, 0.075f, 0.19f, 0.64f, 0.62f, 0.66f)
            setSpecPower(0.20f)
            ms.push()
            ms.translate(0f, -0.39f, 0.01f)
            ms.rotateX(if (isLeft) rig.wristFlexL else rig.wristFlexR)
            ms.scale(if (side < 0) -1.65f else 1.65f, 1.55f, 1.65f)
            drawCallback(clawedHand, TextureKind.GIANT_SKIN, ms.current(), 0.82f, 0.80f, 0.76f)
            ms.pop()
            ms.pop()
        }

        drawLocalCyl(TextureKind.GIANT_SKIN, 0f, 0.76f, 0.03f, 0.22f, 0.22f, 0.22f, 0.84f, 0.82f, 0.78f)
        ms.push()
        ms.translate(0f, 0.76f, 0.04f)
        ms.rotateY(rig.headYaw * 0.65f)
        ms.rotateX(rig.headPitch * 0.7f)
        ms.rotateZ(listenTilt)
        ms.push()
        ms.scale(1.16f, 1.08f, 1.14f)
        drawCallback(humanHeadMesh, TextureKind.GIANT_SKIN, ms.current(), 0.84f, 0.82f, 0.78f)
        ms.pop()
        drawLocalCyl(TextureKind.FABRIC_LINEN, 0f, 0.19f, 0.01f, 0.32f, 0.095f, 0.32f, 0.78f, 0.74f, 0.66f)
        val giantRoar = if (!asleep && (chasing || investigating || e.aiState == EnemyAiState.DETECTED)) 0.056f + rig.jawScaleY * 0.8f else 0.024f
        drawLocalBox(TextureKind.VAMPIRE_HAIR, 0f, 0.078f, 0.145f, 0.14f, giantRoar, 0.03f, 0.20f, 0.06f, 0.06f)
        ms.push()
        ms.translate(0f, 0.070f, 0.035f)
        ms.rotateX(rig.jawOpenDeg * 0.9f)
        ms.scale(1.25f, 1.15f, 1.18f)
        drawCallback(sculptedJawMesh, TextureKind.GIANT_SKIN, ms.current(), 0.80f, 0.78f, 0.74f)
        ms.pop()
        ms.pop() // head
        ms.pop() // torso
    }

    // =========================================================================
    // 6B. GUEST HOUSE WORKER — Rugged Coveralls, Peaked Cap & Heavy Pipe Wrench
    // =========================================================================
    private fun drawGuestWorker(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        computeCharacterAnim(e, timeSec, maxStrideDeg = 30f)

        applyRootTransform(e, baseY, scale, rig.bob, timeSec = timeSec)
        setSpecPower(0.28f)

        drawTwoSegmentLeg(-0.12f, 0.84f, if (asleep) 5f else rig.stride, if (asleep) 8f else (-rig.stride).coerceAtLeast(0f) * 0.65f, 0.41f, 0.39f, 0.94f, TextureKind.GENERATOR_STEEL, 0.42f, 0.50f, 0.66f, anklePitch = rig.anklePitchL)
        drawTwoSegmentLeg(0.12f, 0.84f, if (asleep) -5f else -rig.stride, if (asleep) 6f else rig.stride.coerceAtLeast(0f) * 0.65f, 0.41f, 0.39f, 0.94f, TextureKind.GENERATOR_STEEL, 0.42f, 0.50f, 0.66f, anklePitch = rig.anklePitchR)

        drawLocalSphere(TextureKind.GENERATOR_STEEL, 0f, 0.84f, 0f, 0.42f, 0.22f, 0.28f, 0.44f, 0.52f, 0.68f)

        ms.push()
        ms.translate(0f, 0.84f + rig.breathChest * 0.22f, 0f)
        ms.rotateX(if (asleep) 0f else (if (chasing) 18f else 6f) + rig.torsoPitch * 0.7f)
        ms.rotateY(rig.torsoYaw)
        ms.rotateZ(rig.torsoRoll)

        ms.push()
        ms.scale(1.04f + rig.breathChest * 0.4f, 1.0f + rig.breathChest * 0.3f, 1.02f + rig.breathChest * 0.5f)
        drawCallback(taperedTorso, TextureKind.GENERATOR_STEEL, ms.current(), 0.44f, 0.52f, 0.68f)
        ms.pop()
        // Heavy utility leather tool belt + brass buckle + red neckerchief
        drawLocalBeveledBox(TextureKind.DARK_WOOD, 0f, 0.08f, 0f, 0.40f, 0.075f, 0.27f, 0.46f, 0.30f, 0.20f)
        drawLocalBeveledBox(TextureKind.GOLD_BRASS, 0f, 0.08f, 0.145f, 0.085f, 0.070f, 0.025f, 1.0f, 0.86f, 0.40f)
        drawLocalBeveledBox(TextureKind.ITEM_RED, 0f, 0.56f, 0.11f, 0.18f, 0.12f, 0.045f, 0.84f, 0.24f, 0.22f)

        drawAnatomicalArm(
            shX = -0.215f, shY = 0.55f + rig.breathShoulder * 0.003f, shZ = 0.01f,
            shPitch = if (asleep) 12f else rig.armPitchL,
            shRollOut = rig.armRollL,
            elbowPitch = rig.elbowPitchL,
            upperLen = 0.33f, foreLen = 0.31f, thick = 0.96f, shoulderRadius = 0.106f,
            sleeveTex = TextureKind.SERVANT_GARB, handTex = TextureKind.SERVANT_SKIN,
            sleeveR = 0.68f, sleeveG = 0.64f, sleeveB = 0.58f,
            handR = 0.88f, handG = 0.74f, handB = 0.64f,
            wristPitch = rig.wristFlexL
        )

        // Right arm gripping heavy crimson-steel pipe wrench
        ms.push()
        ms.translate(0.215f, 0.55f + rig.breathShoulder * 0.003f, 0.01f)
        drawLocalSphere(TextureKind.SERVANT_GARB, 0f, 0f, 0f, 0.21f, 0.21f, 0.19f, 0.68f, 0.64f, 0.58f)
        val wrenchSwing = when {
            asleep -> 10f
            chasing -> -86f + sin(timeSec * 11.2f) * 32f
            else -> rig.armPitchR - 18f
        }
        ms.rotateX(wrenchSwing)
        ms.rotateZ(8f)
        ms.push()
        ms.scale(0.96f, 0.33f, 0.96f)
        drawCallback(anchoredLimb, TextureKind.SERVANT_GARB, ms.current(), 0.68f, 0.64f, 0.58f)
        ms.pop()
        ms.translate(0f, -0.33f, 0f)
        drawLocalSphere(TextureKind.SERVANT_SKIN, 0f, 0f, 0f, 0.16f, 0.16f, 0.16f, 0.88f, 0.74f, 0.64f)
        ms.rotateX(if (asleep) -10f else rig.elbowPitchR - 16f)
        ms.push()
        ms.scale(0.86f, 0.31f, 0.86f)
        drawCallback(anchoredLimb, TextureKind.SERVANT_SKIN, ms.current(), 0.88f, 0.74f, 0.64f)
        ms.pop()
        ms.push()
        ms.translate(0f, -0.31f, 0f)
        ms.rotateX(rig.wristFlexR)
        drawCallback(sculptedHand, TextureKind.SERVANT_SKIN, ms.current(), 0.88f, 0.74f, 0.64f)
        ms.pop()
        // Pipe wrench mesh
        ms.translate(0f, -0.34f, 0.12f)
        setSpecPower(0.82f)
        drawLocalBeveledBox(TextureKind.ITEM_RED, 0f, 0f, 0.10f, 0.045f, 0.048f, 0.44f, 0.82f, 0.22f, 0.18f)
        drawLocalBeveledBox(TextureKind.SAFE_METAL, 0f, 0.03f, 0.34f, 0.056f, 0.125f, 0.10f, 0.88f, 0.92f, 0.96f)
        setSpecPower(0.28f)
        ms.pop()

        // Head + rugged moustache + flat caretaker peaked cap
        drawLocalCyl(TextureKind.SERVANT_SKIN, 0f, 0.66f, 0.02f, 0.135f, 0.21f, 0.135f, 0.88f, 0.74f, 0.64f)
        ms.push()
        ms.translate(0f, 0.69f, 0.03f)
        ms.rotateY(rig.headYaw)
        ms.rotateX(if (asleep) 10f else rig.headPitch)
        ms.rotateZ(rig.headTilt)
        drawCallback(humanHeadMesh, TextureKind.SERVANT_SKIN, ms.current(), 0.90f, 0.76f, 0.66f)
        drawLocalBeveledBox(TextureKind.VAMPIRE_HAIR, -0.054f, 0.195f, 0.138f, 0.068f, 0.024f, 0.022f, 0.26f, 0.20f, 0.18f)
        drawLocalBeveledBox(TextureKind.VAMPIRE_HAIR, 0.054f, 0.195f, 0.138f, 0.068f, 0.024f, 0.022f, 0.26f, 0.20f, 0.18f)
        drawLocalBeveledBox(TextureKind.VAMPIRE_HAIR, 0f, 0.092f, 0.146f, 0.12f, 0.030f, 0.030f, 0.24f, 0.18f, 0.16f)
        if (!asleep) {
            setUnlit(true)
            val glow = if (chasing || e.aiState == EnemyAiState.DETECTED) 1.0f else 0.78f
            drawLocalSphere(TextureKind.EYE_AMBER, -0.054f, 0.168f, 0.136f, 0.022f, 0.020f, 0.016f, glow, 0.74f * glow, 0.42f * glow)
            drawLocalSphere(TextureKind.EYE_AMBER, 0.054f, 0.168f, 0.136f, 0.022f, 0.020f, 0.016f, glow, 0.74f * glow, 0.42f * glow)
            setUnlit(false)
        }
        // Peaked wool caretaker cap
        drawLocalCyl(TextureKind.GENERATOR_STEEL, 0f, 0.27f, -0.01f, 0.27f, 0.10f, 0.29f, 0.32f, 0.38f, 0.48f)
        drawLocalBeveledBox(TextureKind.VAMPIRE_HAIR, 0f, 0.23f, 0.14f, 0.22f, 0.026f, 0.14f, 0.18f, 0.18f, 0.20f)
        ms.pop() // head
        ms.pop() // torso
    }

    // =========================================================================
    // 6C. THE DEAF DWARF — Stocky Outdoor Warden with Leather Ear-Hood & Heavy Mallet
    // =========================================================================
    private fun drawDeafDwarf(e: EnemyEntity, baseY: Float, scale: Float, timeSec: Float) {
        val asleep = e.aiState == EnemyAiState.TRANQUILIZED
        val chasing = e.aiState == EnemyAiState.CHASE
        computeCharacterAnim(e, timeSec, maxStrideDeg = 32f)
        val stockyBob = if (asleep) 0f else abs(sin(e.animPhase)) * 0.055f * rig.speedNorm

        applyRootTransform(e, baseY, scale, stockyBob, timeSec = timeSec)
        setSpecPower(0.24f)

        // Broad compact legs
        drawTwoSegmentLeg(-0.155f, 0.68f, if (asleep) 5f else rig.stride, if (asleep) 8f else (-rig.stride).coerceAtLeast(0f) * 0.6f, 0.34f, 0.32f, 1.24f, TextureKind.BARREL_WOOD, 0.44f, 0.36f, 0.30f, anklePitch = rig.anklePitchL)
        drawTwoSegmentLeg(0.155f, 0.68f, if (asleep) -5f else -rig.stride, if (asleep) 6f else rig.stride.coerceAtLeast(0f) * 0.6f, 0.34f, 0.32f, 1.24f, TextureKind.BARREL_WOOD, 0.44f, 0.36f, 0.30f, anklePitch = rig.anklePitchR)

        drawLocalSphere(TextureKind.BARREL_WOOD, 0f, 0.68f, 0f, 0.56f, 0.26f, 0.40f, 0.46f, 0.38f, 0.32f)

        ms.push()
        ms.translate(0f, 0.68f + rig.breathChest * 0.20f, 0f)
        ms.rotateX(if (asleep) 0f else (if (chasing) 16f else 8f) + rig.torsoPitch * 0.6f)
        ms.rotateY(rig.torsoYaw)
        ms.rotateZ(sin(e.animPhase) * 4.5f * rig.speedNorm + rig.torsoRoll)

        ms.push()
        ms.scale(1.06f + rig.breathChest * 0.45f, 0.94f, 1.02f + rig.breathChest * 0.5f)
        drawCallback(broadTorso, TextureKind.BARREL_WOOD, ms.current(), 0.56f, 0.42f, 0.32f)
        ms.pop()
        // Studded iron shoulder plates & thick apron belt
        drawLocalBeveledBox(TextureKind.RUSTED_IRON, 0f, 0.08f, 0f, 0.56f, 0.09f, 0.38f, 0.54f, 0.56f, 0.62f)
        drawLocalSphere(TextureKind.RUSTED_IRON, -0.27f, 0.55f, 0f, 0.24f, 0.18f, 0.24f, 0.56f, 0.58f, 0.64f)
        drawLocalSphere(TextureKind.RUSTED_IRON, 0.27f, 0.55f, 0f, 0.24f, 0.18f, 0.24f, 0.56f, 0.58f, 0.64f)

        drawAnatomicalArm(
            shX = -0.295f, shY = 0.54f + rig.breathShoulder * 0.003f, shZ = 0.01f,
            shPitch = if (asleep) 12f else rig.armPitchL,
            shRollOut = -12f,
            elbowPitch = rig.elbowPitchL,
            upperLen = 0.31f, foreLen = 0.29f, thick = 1.18f, shoulderRadius = 0.125f,
            sleeveTex = TextureKind.BARREL_WOOD, handTex = TextureKind.GIANT_SKIN,
            sleeveR = 0.54f, sleeveG = 0.40f, sleeveB = 0.30f,
            handR = 0.88f, handG = 0.72f, handB = 0.62f,
            wristPitch = rig.wristFlexL
        )

        // Right arm hoisting heavy outdoor iron garden mallet
        ms.push()
        ms.translate(0.295f, 0.54f + rig.breathShoulder * 0.003f, 0.01f)
        drawLocalSphere(TextureKind.BARREL_WOOD, 0f, 0f, 0f, 0.26f, 0.25f, 0.24f, 0.54f, 0.40f, 0.30f)
        val malletPitch = when {
            asleep -> 12f
            chasing -> -84f + sin(timeSec * 10.2f) * 38f
            else -> rig.armPitchR - 22f
        }
        ms.rotateX(malletPitch)
        ms.rotateZ(12f)
        ms.push()
        ms.scale(1.18f, 0.31f, 1.18f)
        drawCallback(anchoredLimb, TextureKind.BARREL_WOOD, ms.current(), 0.54f, 0.40f, 0.30f)
        ms.pop()
        ms.translate(0f, -0.31f, 0f)
        drawLocalSphere(TextureKind.GIANT_SKIN, 0f, 0f, 0f, 0.18f, 0.18f, 0.18f, 0.88f, 0.72f, 0.62f)
        ms.rotateX(if (asleep) -10f else rig.elbowPitchR - 14f)
        ms.push()
        ms.scale(1.06f, 0.29f, 1.06f)
        drawCallback(anchoredLimb, TextureKind.GIANT_SKIN, ms.current(), 0.88f, 0.72f, 0.62f)
        ms.pop()
        ms.push()
        ms.translate(0f, -0.29f, 0f)
        drawCallback(sculptedHand, TextureKind.GIANT_SKIN, ms.current(), 0.88f, 0.72f, 0.62f)
        ms.pop()
        // Heavy oak & iron mallet
        ms.translate(0f, -0.32f, 0.18f)
        drawLocalCyl(TextureKind.DARK_WOOD, 0f, 0f, 0.14f, 0.055f, 0.055f, 0.56f, 0.64f, 0.42f, 0.26f)
        setSpecPower(0.75f)
        drawLocalBeveledBox(TextureKind.RUSTED_IRON, 0f, 0.02f, 0.42f, 0.24f, 0.16f, 0.16f, 0.62f, 0.64f, 0.70f)
        setSpecPower(0.24f)
        ms.pop()

        // Head + thick leather ear-muffling hood + rugged beard + glowing amber eyes (scans constantly because deaf!)
        drawLocalCyl(TextureKind.GIANT_SKIN, 0f, 0.66f, 0.02f, 0.18f, 0.16f, 0.18f, 0.88f, 0.72f, 0.62f)
        ms.push()
        ms.translate(0f, 0.68f, 0.03f)
        val scanLook = if (!asleep && e.aiState == EnemyAiState.PATROL) sin(timeSec * 2.4f) * 24f else rig.headYaw
        ms.rotateY(scanLook)
        ms.rotateX(if (asleep) 10f else rig.headPitch)
        ms.rotateZ(rig.headTilt)
        ms.push()
        ms.scale(1.12f, 1.04f, 1.12f)
        drawCallback(humanHeadMesh, TextureKind.GIANT_SKIN, ms.current(), 0.90f, 0.74f, 0.64f)
        ms.pop()
        // Heavy stitched leather hood / ear guards emphasizing deafness
        drawLocalSphere(TextureKind.DARK_WOOD, 0f, 0.18f, -0.04f, 0.31f, 0.26f, 0.30f, 0.38f, 0.26f, 0.18f)
        drawLocalCyl(TextureKind.RUSTED_IRON, -0.145f, 0.14f, 0f, 0.08f, 0.12f, 0.12f, 0.48f, 0.46f, 0.44f)
        drawLocalCyl(TextureKind.RUSTED_IRON, 0.145f, 0.14f, 0f, 0.08f, 0.12f, 0.12f, 0.48f, 0.46f, 0.44f)
        // Thick braided beard
        drawLocalBeveledBox(TextureKind.VAMPIRE_HAIR, 0f, 0.01f, 0.125f, 0.21f, 0.18f, 0.10f, 0.28f, 0.20f, 0.16f)
        if (!asleep) {
            setUnlit(true)
            val glare = if (chasing || e.aiState == EnemyAiState.DETECTED) 1.0f else 0.85f
            drawLocalSphere(TextureKind.EYE_AMBER, -0.056f, 0.168f, 0.142f, 0.025f, 0.022f, 0.018f, glare, 0.76f * glare, 0.22f)
            drawLocalSphere(TextureKind.EYE_AMBER, 0.056f, 0.168f, 0.142f, 0.025f, 0.022f, 0.018f, glare, 0.76f * glare, 0.22f)
            setUnlit(false)
        }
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
            // CUTE SPIDER MODE — adorable round pastel plush spider with big sparkling eyes, bouncy pedipalps & pink bow!
            setSpecPower(0.32f)
            drawLocalSphere(TextureKind.SPIDER_CUTE, 0f, 0.06f, -0.34f, 0.74f, 0.62f, 0.76f, 1.0f, 0.88f, 0.96f)
            drawLocalSphere(TextureKind.SPIDER_CUTE, 0f, 0.04f, 0.22f, 0.58f, 0.52f, 0.56f, 1.0f, 0.92f, 0.98f)
            // Cute bouncy pedipalps
            val palp = sin(timeSec * 6.5f) * 12f
            ms.push()
            ms.translate(-0.14f, -0.06f, 0.44f)
            ms.rotateX(22f + palp)
            drawLocalSphere(TextureKind.SPIDER_CUTE, 0f, 0f, 0.07f, 0.09f, 0.09f, 0.14f, 1.0f, 0.84f, 0.94f)
            ms.pop()
            ms.push()
            ms.translate(0.14f, -0.06f, 0.44f)
            ms.rotateX(22f - palp)
            drawLocalSphere(TextureKind.SPIDER_CUTE, 0f, 0f, 0.07f, 0.09f, 0.09f, 0.14f, 1.0f, 0.84f, 0.94f)
            ms.pop()
            // Tiny crimson-pink hair bow on top of head (ribbon loops, zero cross!)
            drawLocalBeveledBox(TextureKind.ITEM_RED, -0.10f, 0.32f, 0.20f, 0.14f, 0.08f, 0.06f, 1.0f, 0.45f, 0.68f)
            drawLocalBeveledBox(TextureKind.ITEM_RED, 0.10f, 0.32f, 0.20f, 0.14f, 0.08f, 0.06f, 1.0f, 0.45f, 0.68f)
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
            // 8 bouncy stubby plush legs with round paw tips
            for (side in -1..1 step 2) {
                for (idx in 0 until 4) {
                    val phase = e.animPhase + idx * 1.15f + (if (side > 0) 1.5f else 0f)
                    val lift = if (asleep) 0f else sin(phase) * (if (chasing) 20f else 11f)
                    ms.push()
                    ms.translate(side * 0.26f, -0.04f, 0.20f - idx * 0.16f)
                    ms.rotateY(side * (26f - idx * 18f))
                    ms.rotateZ(side * (35f + lift))
                    drawLocalCyl(TextureKind.SPIDER_CUTE, side * 0.16f, -0.14f, 0f, 0.12f, 0.42f, 0.12f, 0.96f, 0.78f, 0.94f)
                    drawLocalSphere(TextureKind.SPIDER_CUTE, side * 0.16f, -0.34f, 0f, 0.14f, 0.12f, 0.14f, 1.0f, 0.86f, 0.96f)
                    ms.pop()
                }
            }
        } else {
            // HORROR MODE — terrifying giant dark chitinous spider with articulated pedipalps, 8 spherical-jointed legs & crimson eyes!
            setSpecPower(0.68f)
            drawLocalSphere(TextureKind.SPIDER_DARK, 0f, 0.14f, -0.44f, 0.88f, 0.66f, 0.98f, 0.85f, 0.82f, 0.90f)
            drawLocalSphere(TextureKind.SPIDER_DARK, 0f, 0.16f, -0.50f, 0.56f, 0.48f, 0.76f, 0.72f, 0.66f, 0.78f)
            drawLocalSphere(TextureKind.SPIDER_DARK, 0f, 0.04f, 0.20f, 0.56f, 0.44f, 0.62f, 0.90f, 0.86f, 0.94f)
            // Articulated twitching pedipalps & venomous curved chelicera fangs
            val twitch = if (asleep) 0f else sin(timeSec * (if (chasing) 14f else 6f)) * 14f
            for (side in -1..1 step 2) {
                ms.push()
                ms.translate(side * 0.18f, -0.02f, 0.44f)
                ms.rotateY(side * (16f + twitch * 0.5f))
                ms.rotateX(26f + twitch)
                drawLocalCyl(TextureKind.SPIDER_DARK, 0f, 0f, 0.10f, 0.065f, 0.20f, 0.065f, 0.88f, 0.82f, 0.90f)
                drawLocalCyl(TextureKind.BONE, -side * 0.06f, -0.10f, 0.08f, 0.055f, 0.22f, 0.055f, 0.92f, 0.86f, 0.76f)
                ms.pop()
            }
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
            // 8 long 2-segment jointed spider legs with spherical knee caps & sharp tarsus tips
            for (side in -1..1 step 2) {
                for (idx in 0 until 4) {
                    val phase = e.animPhase * 1.4f + idx * 1.4f + (if (side > 0) 1.57f else 0f)
                    val lift = if (asleep) 0f else sin(phase) * (if (chasing) 26f else 14f)
                    val yawSwing = if (asleep) 0f else cos(phase) * (if (chasing) 10f else 5f)
                    ms.push()
                    ms.translate(side * 0.26f, 0.04f, 0.24f - idx * 0.18f)
                    ms.rotateY(side * (36f - idx * 24f) + yawSwing)
                    ms.rotateZ(side * (-28f + lift))
                    drawLocalSphere(TextureKind.SPIDER_DARK, 0f, 0f, 0f, 0.11f, 0.11f, 0.11f, 0.85f, 0.80f, 0.88f)
                    drawLocalCyl(TextureKind.SPIDER_DARK, side * 0.22f, 0.14f, 0f, 0.075f, 0.56f, 0.075f, 0.88f, 0.84f, 0.92f)
                    ms.translate(side * 0.44f, 0.26f, 0f)
                    drawLocalSphere(TextureKind.SPIDER_DARK, 0f, 0f, 0f, 0.095f, 0.095f, 0.095f, 0.84f, 0.78f, 0.86f)
                    ms.rotateZ(side * 78f)
                    drawLocalCyl(TextureKind.SPIDER_DARK, 0f, -0.44f, 0f, 0.056f, 0.88f, 0.056f, 0.82f, 0.78f, 0.86f)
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
        computeCharacterAnim(e, timeSec, maxStrideDeg = 18f)
        val hover = e.hoverY + sin(timeSec * 3.4f + e.x) * 0.18f
        val sway = sin(timeSec * 2.2f + e.z) * 8f
        val yawDeg = e.yaw * (180f / PI.toFloat())

        ms.loadIdentity()
        ms.translate(e.x, baseY + hover, e.z)
        ms.rotateY(yawDeg)
        ms.rotateX(rig.torsoPitch * 0.6f)
        ms.rotateZ(sway * 0.5f + rig.pelvisTiltZ)
        ms.scale(scale, scale, scale)

        val pulse = 0.84f + 0.16f * sin(timeSec * 6.5f + e.x)
        setUnlit(true)
        // Floating tattered ectoplasmic vampire shroud & sculpted Nosferatu coat
        ms.push()
        ms.translate(0f, 0.90f, 0f)
        drawCallback(nosferatuCoatTorso, TextureKind.GHOST_GREEN, ms.current(), 0.30f * pulse, 1.0f * pulse, 0.50f * pulse)
        // High curved spectral Nosferatu collar & billowing phantom cape
        ms.push()
        ms.translate(0f, 0.64f, -0.02f)
        drawCallback(nosferatuCollar, TextureKind.GHOST_GREEN, ms.current(), 0.22f * pulse, 0.96f * pulse, 0.44f * pulse)
        ms.pop()
        ms.push()
        ms.translate(0f, 0.62f, -0.14f)
        ms.rotateX(16f + sin(timeSec * 5.2f) * 11f + rig.capeBillow * 0.5f)
        drawCallback(sculptedCape, TextureKind.GHOST_GREEN, ms.current(), 0.18f * pulse, 0.88f * pulse, 0.40f * pulse)
        ms.pop()
        // Outstretched spectral claws lunging forward
        drawAnatomicalArm(
            -0.25f, 0.58f, 0.04f, -72f + sin(timeSec * 4.8f) * 14f, -18f, -26f,
            0.34f, 0.32f, 0.86f, 0.11f,
            TextureKind.GHOST_GREEN, TextureKind.GHOST_GREEN,
            0.28f * pulse, 1.0f * pulse, 0.50f * pulse,
            0.48f * pulse, 1.0f * pulse, 0.68f * pulse,
            useClaws = true,
            wristPitch = rig.wristFlexL
        )
        drawAnatomicalArm(
            0.25f, 0.58f, 0.04f, -72f - sin(timeSec * 4.8f) * 14f, 18f, -26f,
            0.34f, 0.32f, 0.86f, 0.11f,
            TextureKind.GHOST_GREEN, TextureKind.GHOST_GREEN,
            0.28f * pulse, 1.0f * pulse, 0.50f * pulse,
            0.48f * pulse, 1.0f * pulse, 0.68f * pulse,
            useClaws = true,
            wristPitch = rig.wristFlexR
        )
        // Glowing spectral Nosferatu head, snarling mandible & piercing neon-emerald eyes
        ms.push()
        ms.translate(0f, 0.68f, 0.02f)
        ms.rotateY(rig.headYaw * 0.5f)
        ms.rotateX(rig.headPitch * 0.5f)
        ms.rotateZ(rig.headTilt)
        drawCallback(nosferatuHeadMesh, TextureKind.GHOST_GREEN, ms.current(), 0.45f * pulse, 1.0f * pulse, 0.62f * pulse)
        ms.push()
        ms.translate(0f, 0.072f, 0.032f)
        ms.rotateX(rig.jawOpenDeg + 6f + sin(timeSec * 5f) * 5f)
        drawCallback(sculptedJawMesh, TextureKind.GHOST_GREEN, ms.current(), 0.38f * pulse, 0.96f * pulse, 0.56f * pulse)
        ms.pop()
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
        ms.rotateY(sin(timeSec * 1.4f) * 8f)
        ms.rotateZ(sin(timeSec * 1.9f) * 4f)
        drawCallback(humanHeadMesh, TextureKind.GENIE_AURA, ms.current(), 0.45f * pulse, 0.95f * pulse, 1.0f * pulse)
        drawLocalSphere(TextureKind.GOLD_BRASS, 0f, 0.28f, -0.01f, 0.34f, 0.19f, 0.34f, 1.0f, 0.88f, 0.42f)
        drawLocalBeveledBox(TextureKind.GOLD_BRASS, 0f, 0.34f, 0.12f, 0.08f, 0.12f, 0.04f, 1.0f, 0.90f, 0.44f)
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

            val idleBreathYaw = sin(timeSec * 1.4f) * 1.2f
            val walkRoll = cos(bobPhase) * 2.2f
            ms.loadIdentity()
            ms.translate(camX, camY, camZ)
            ms.rotateY(yawDeg)
            ms.rotateX(pitchDeg)
            ms.rotateY(swayYawDeg + idleBreathYaw)
            ms.rotateX(swayPitchDeg)
            ms.translate(
                0.26f - bobX - swingPhase * 0.24f,
                -0.22f - bobY - reloadDip + breathe - swingPhase * 0.06f,
                -0.44f + recoilBack - swingPhase * 0.16f
            )
            ms.rotateX(6f + recoilKickDeg + reloadTiltDeg - swingPhase * 42f)
            ms.rotateY(-8f + swingPhase * 52f)
            ms.rotateZ(walkRoll + swingPhase * 34f)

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
            ItemId.LAB_SAFE_KEY, ItemId.LOWER_CORRIDOR_KEY, ItemId.GENIE_ESCAPE_KEY,
            ItemId.RECORDS_KEY, ItemId.INTERROGATION_KEY, ItemId.EVIDENCE_SAFE_KEY,
            ItemId.GUESTHOUSE_PASS, ItemId.GENERATOR_ROOM_KEY,
            ItemId.LIBRARY_KEY, ItemId.STORAGE_B_KEY,
            ItemId.BLUE_KEY, ItemId.RED_KEY, ItemId.GREEN_KEY -> {
                val (tex, r, g, b) = keyVisual(item)
                setSpecPower(0.92f)
                // Key bow held securely between thumb & index finger, blade extending forward (-Z)
                drawLocalCyl(tex, 0.005f, 0.012f, -0.012f, 0.068f, 0.016f, 0.068f, r, g, b)
                drawLocalBox(tex, 0.005f, 0.012f, -0.115f, 0.020f, 0.016f, 0.175f, r, g, b)
                drawLocalBox(tex, 0.026f, 0.012f, -0.178f, 0.030f, 0.016f, 0.020f, r, g, b)
                drawLocalBox(tex, 0.022f, 0.012f, -0.145f, 0.022f, 0.016f, 0.018f, r, g, b)
                setSpecPower(0.38f)
            }
            ItemId.SURVEILLANCE_KEYCARD -> {
                drawLocalBeveledBox(TextureKind.PORCELAIN_TILE, 0.004f, 0.012f, -0.082f, 0.125f, 0.012f, 0.185f, 0.96f, 0.98f, 1.0f)
                drawLocalBox(TextureKind.ITEM_CYAN, 0.035f, 0.020f, -0.082f, 0.022f, 0.004f, 0.175f, 0.24f, 0.92f, 1.0f)
                drawLocalBox(TextureKind.GOLD_BRASS, -0.020f, 0.020f, -0.048f, 0.034f, 0.004f, 0.040f, 1.0f, 0.86f, 0.36f)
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
                drawLocalBeveledBox(TextureKind.GOLD_BRASS, 0.0f, 0.06f, -0.19f, 0.05f, 0.05f, 0.12f, 1.0f, 0.86f, 0.36f)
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
                // Sleek Part 2 Hunting Knife with beveled walnut handle & compact brass bolster (ZERO cross silhouette!)
                drawLocalBeveledBox(TextureKind.DARK_WOOD, 0.004f, -0.005f, -0.015f, 0.036f, 0.115f, 0.042f, 0.54f, 0.34f, 0.20f)
                setSpecPower(0.95f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0.004f, 0.058f, -0.022f, 0.056f, 0.026f, 0.060f, 1.0f, 0.86f, 0.40f)
                setUnlit(true)
                drawLocalBeveledBox(TextureKind.SAFE_METAL, 0.004f, 0.175f, -0.055f, 0.016f, 0.24f, 0.054f, 0.86f, 0.98f, 0.94f)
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
                drawLocalBeveledBox(TextureKind.RUSTED_IRON, 0.005f, 0.008f, -0.065f, 0.034f, 0.034f, 0.24f, 0.9f, 0.85f, 0.8f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0.005f, 0.012f, -0.185f, 0.045f, 0.095f, 0.045f, 1.0f, 0.86f, 0.45f)
                setSpecPower(0.38f)
            }
            ItemId.BLAST_CHARGE -> {
                drawLocalBeveledBox(TextureKind.ITEM_RED, -0.005f, 0.016f, -0.052f, 0.105f, 0.076f, 0.132f, 0.95f, 0.22f, 0.18f)
                drawLocalBeveledBox(TextureKind.RUSTED_IRON, -0.005f, 0.058f, -0.052f, 0.076f, 0.020f, 0.076f, 0.8f, 0.82f, 0.86f)
                setUnlit(true)
                drawLocalBox(TextureKind.EYE_CRIMSON, -0.005f, 0.072f, -0.070f, 0.024f, 0.020f, 0.024f, 1.0f, 0.3f, 0.15f)
                setUnlit(false)
            }
            ItemId.DETONATOR_TRIGGER -> {
                drawLocalBeveledBox(TextureKind.SAFE_METAL, 0.002f, 0.018f, -0.045f, 0.084f, 0.112f, 0.066f, 0.82f, 0.86f, 0.92f)
                drawLocalCyl(TextureKind.RUSTED_IRON, -0.030f, 0.105f, -0.052f, 0.012f, 0.095f, 0.012f, 0.78f, 0.80f, 0.85f)
                setUnlit(true)
                drawLocalBox(TextureKind.ITEM_CYAN, 0.012f, 0.088f, -0.045f, 0.038f, 0.032f, 0.038f, 0.25f, 1.0f, 0.62f)
                setUnlit(false)
            }
            ItemId.BATTERY -> {
                drawLocalCyl(TextureKind.ITEM_CYAN, 0.002f, 0.010f, -0.040f, 0.050f, 0.086f, 0.050f, 0.28f, 0.88f, 0.95f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0.002f, 0.058f, -0.040f, 0.026f, 0.020f, 0.026f, 1.0f, 0.88f, 0.4f)
            }
            ItemId.RUSTED_CROWBAR -> {
                setSpecPower(0.75f)
                drawLocalBeveledBox(TextureKind.RUSTED_IRON, 0.005f, 0.010f, -0.110f, 0.034f, 0.028f, 0.295f, 0.66f, 0.68f, 0.74f)
                drawLocalBeveledBox(TextureKind.ITEM_RED, 0.005f, 0.010f, -0.060f, 0.038f, 0.032f, 0.125f, 0.82f, 0.20f, 0.18f)
                ms.push()
                ms.translate(0.005f, 0.030f, -0.265f)
                ms.rotateX(-42f)
                drawLocalBeveledBox(TextureKind.SAFE_METAL, 0f, 0f, -0.035f, 0.042f, 0.020f, 0.085f, 0.86f, 0.90f, 0.95f)
                ms.pop()
                setSpecPower(0.38f)
            }
            ItemId.INSULATED_SCREWDRIVER -> {
                drawLocalCyl(TextureKind.ITEM_GOLD, 0.004f, 0.008f, -0.035f, 0.044f, 0.044f, 0.120f, 1.0f, 0.80f, 0.18f)
                drawLocalCyl(TextureKind.ITEM_RED, 0.004f, 0.008f, -0.105f, 0.032f, 0.032f, 0.032f, 0.94f, 0.22f, 0.20f)
                setSpecPower(0.92f)
                ms.push()
                ms.translate(0.004f, 0.008f, -0.185f)
                ms.rotateX(90f)
                drawLocalCyl(TextureKind.SAFE_METAL, 0f, 0f, 0f, 0.014f, 0.145f, 0.014f, 0.92f, 0.95f, 1.0f)
                ms.pop()
                setSpecPower(0.38f)
            }
            ItemId.GENERATOR_FUEL -> {
                drawLocalBeveledBox(TextureKind.ITEM_RED, 0.006f, -0.035f, -0.115f, 0.135f, 0.185f, 0.115f, 0.90f, 0.20f, 0.18f)
                drawLocalBeveledBox(TextureKind.ITEM_GOLD, 0.006f, 0.072f, -0.082f, 0.036f, 0.034f, 0.072f, 1.0f, 0.84f, 0.24f)
                drawLocalCyl(TextureKind.RUSTED_IRON, 0.006f, 0.070f, -0.155f, 0.028f, 0.042f, 0.028f, 0.72f, 0.76f, 0.80f)
            }
            ItemId.HIGH_VOLTAGE_FUSE -> {
                setSpecPower(0.88f)
                drawLocalCyl(TextureKind.PORCELAIN_TILE, 0.004f, 0.012f, -0.085f, 0.056f, 0.145f, 0.056f, 0.95f, 0.98f, 1.0f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0.004f, -0.048f, -0.085f, 0.064f, 0.034f, 0.064f, 1.0f, 0.84f, 0.32f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0.004f, 0.072f, -0.085f, 0.064f, 0.034f, 0.064f, 1.0f, 0.84f, 0.32f)
                setUnlit(true)
                drawLocalBox(TextureKind.ITEM_CYAN, 0.004f, 0.012f, -0.056f, 0.024f, 0.070f, 0.024f, 0.26f, 1.0f, 0.92f)
                setUnlit(false)
                setSpecPower(0.38f)
            }
            ItemId.GATE_CRANK_WHEEL -> {
                setSpecPower(0.86f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0.004f, 0.022f, -0.095f, 0.175f, 0.026f, 0.175f, 0.98f, 0.84f, 0.38f)
                drawLocalCyl(TextureKind.RUSTED_IRON, 0.004f, 0.026f, -0.095f, 0.115f, 0.030f, 0.115f, 0.42f, 0.46f, 0.52f)
                drawLocalCyl(TextureKind.GOLD_BRASS, 0.004f, 0.036f, -0.095f, 0.044f, 0.050f, 0.044f, 1.0f, 0.88f, 0.42f)
                setSpecPower(0.38f)
            }
            ItemId.FLASHLIGHT -> {}
        }
    }

    // =========================================================================
    // ZERO-ALLOCATION ANATOMICAL JOINT HELPERS (WITH SPHERICAL SHOULDER/KNEE/ANKLE JOINTS!)
    // =========================================================================

    private fun drawTwoSegmentLeg(
        hipX: Float, hipY: Float, hipPitch: Float, kneeFlex: Float,
        thighLen: Float, shinLen: Float, thick: Float,
        tex: TextureKind, r: Float, g: Float, b: Float,
        anklePitch: Float = 0f
    ) {
        ms.push()
        ms.translate(hipX, hipY, 0f)
        val hipD = 0.165f * thick
        drawLocalSphere(tex, 0f, 0f, 0f, hipD, hipD, hipD, r, g, b)
        ms.rotateX(hipPitch)
        ms.push()
        ms.scale(thick, thighLen, thick)
        drawCallback(anchoredLimb, tex, ms.current(), r, g, b)
        ms.pop()
        ms.translate(0f, -thighLen, 0f)
        val kneeD = 0.142f * thick
        drawLocalSphere(tex, 0f, 0f, 0f, kneeD, kneeD, kneeD, r * 0.96f, g * 0.96f, b * 0.96f)
        ms.rotateX(kneeFlex)
        ms.push()
        ms.scale(thick * 0.84f, shinLen, thick * 0.84f)
        drawCallback(anchoredLimb, tex, ms.current(), r * 0.94f, g * 0.94f, b * 0.94f)
        ms.pop()
        ms.push()
        ms.translate(0f, -shinLen + 0.042f, 0f)
        ms.rotateX(anklePitch)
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
        cuffTex: TextureKind? = null,
        wristPitch: Float = 0f
    ) {
        ms.push()
        ms.translate(shX, shY, shZ)
        val shDiam = shoulderRadius * 2f
        drawLocalSphere(sleeveTex, 0f, 0f, 0f, shDiam, shDiam * 1.02f, shDiam * 0.96f, sleeveR, sleeveG, sleeveB)
        ms.rotateX(shPitch)
        ms.rotateZ(shRollOut)
        ms.push()
        ms.scale(thick, upperLen, thick)
        drawCallback(anchoredLimb, sleeveTex, ms.current(), sleeveR, sleeveG, sleeveB)
        ms.pop()
        ms.translate(0f, -upperLen, 0f)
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
        ms.push()
        ms.translate(0f, -foreLen, 0f)
        ms.rotateX(wristPitch)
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

    private fun drawLocalBeveledBox(tex: TextureKind, ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        ms.push()
        ms.translate(ox, oy, oz)
        ms.scale(sx, sy, sz)
        drawCallback(unitBeveledCube, tex, ms.current(), r, g, b)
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
        ItemId.RECORDS_KEY -> QuadTex(TextureKind.GOLD_BRASS, 0.94f, 0.72f, 0.36f)
        ItemId.INTERROGATION_KEY -> QuadTex(TextureKind.ITEM_RED, 0.96f, 0.36f, 0.28f)
        ItemId.EVIDENCE_SAFE_KEY -> QuadTex(TextureKind.ITEM_GOLD, 1.0f, 0.86f, 0.30f)
        ItemId.GUESTHOUSE_PASS -> QuadTex(TextureKind.GHOST_GREEN, 0.36f, 0.94f, 0.62f)
        ItemId.GENERATOR_ROOM_KEY -> QuadTex(TextureKind.ITEM_CYAN, 0.32f, 0.88f, 1.0f)
        ItemId.LIBRARY_KEY -> QuadTex(TextureKind.GOLD_BRASS, 0.94f, 0.72f, 0.34f)
        ItemId.STORAGE_B_KEY -> QuadTex(TextureKind.RUSTED_IRON, 0.84f, 0.74f, 0.62f)
        ItemId.BLUE_KEY -> QuadTex(TextureKind.ITEM_CYAN, 0.24f, 0.56f, 1.0f)
        ItemId.RED_KEY -> QuadTex(TextureKind.ITEM_RED, 1.0f, 0.20f, 0.20f)
        ItemId.GREEN_KEY -> QuadTex(TextureKind.GHOST_GREEN, 0.24f, 0.92f, 0.46f)
        else -> QuadTex(TextureKind.GOLD_BRASS, 0.96f, 0.84f, 0.50f)
    }

    private data class QuadTex(val tex: TextureKind, val r: Float, val g: Float, val b: Float)
}
