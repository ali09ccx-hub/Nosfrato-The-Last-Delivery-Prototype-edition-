package com.example.game.ai

import com.example.game.model.BatSwarm
import com.example.game.model.DifficultyLevel
import com.example.game.model.DoorState
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.HidingSpot
import com.example.game.model.NoiseEvent
import com.example.game.model.PlayerState
import com.example.game.world.ManorMap
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class AiStepResult(
    val enemies: List<EnemyEntity>,
    val bats: List<BatSwarm>,
    val updatedDoors: List<DoorState>,
    val caughtBy: EnemyEntity? = null,
    val forcedOpenHideSpotId: String? = null,
    val shoveOpportunityEnemy: EnemyEntity? = null,
    val triggeredBatScreech: Boolean = false,
    val nosferatuStepVolume: Float = 0f,
    val skeletonRattleVolume: Float = 0f,
    val enemyOpenedDoorVolume: Float = 0f,
    val chaseAlertTriggered: Boolean = false,
    val detectedByType: EnemyType? = null,
    val dangerLevel: Float = 0f,
    val statusAlertAr: String? = null
)

object EnemyAiEngine {

    private const val ENEMY_COLLISION_RADIUS = 0.34f
    const val SHOVE_KNOCKDOWN_SECONDS = 7.0f

    fun stepEnemies(
        dt: Float,
        enemies: List<EnemyEntity>,
        bats: List<BatSwarm>,
        player: PlayerState,
        doors: List<DoorState>,
        noises: List<NoiseEvent>,
        hidingSpots: List<HidingSpot>,
        cellUnlocked: Boolean = true,
        difficulty: DifficultyLevel = DifficultyLevel.NORMAL
    ): AiStepResult {
        val mutableDoors = doors.toMutableList()
        var caughtBy: EnemyEntity? = null
        var forcedOpenHideSpotId: String? = null
        var shoveOpportunityEnemy: EnemyEntity? = null
        var nosferatuStepVol = 0f
        var skeletonRattleVol = 0f
        var enemyOpenedDoorVol = 0f
        var chaseAlert = false
        var detectedBy: EnemyType? = null
        var statusAlert: String? = null
        var maxDanger = 0f

        val inLockedCell = !cellUnlocked && player.x < ManorMap.CELL_BOUNDS_MAX_X && player.z >= ManorMap.CELL_BOUNDS_MIN_Z
        val suppressPlayerAggro = player.spawnGraceTimer > 0f || inLockedCell
        var allyAlertPos: Pair<Float, Float>? = null

        val updatedEnemies = enemies.map { enemy ->
            var e = enemy
            if (e.distractedTimer > 0f) {
                e = e.copy(distractedTimer = (e.distractedTimer - dt).coerceAtLeast(0f))
            }

            // Clear wardrobe tracking if the player already exited hiding
            if (!player.isHiding && e.investigatingHideSpotId != null) {
                e = e.copy(investigatingHideSpotId = null)
            }

            // Handle Knocked-Down / Stunned state (7-second escape window after player shove)
            if (e.aiState == EnemyAiState.STUNNED) {
                val remStun = (e.stunTimer - dt).coerceAtLeast(0f)
                if (remStun > 0f) {
                    return@map e.copy(
                        stunTimer = remStun,
                        investigatingHideSpotId = null,
                        headYaw = 0f,
                        alertLevel = 0f
                    )
                } else {
                    e = e.copy(
                        aiState = EnemyAiState.SEARCHING,
                        stunTimer = 0f,
                        stateTimer = 6.0f,
                        targetX = player.x,
                        targetZ = player.z,
                        stuckTimer = 0f
                    )
                }
            }

            val distToPlayer = hypot(player.x - e.x, player.z - e.z)
            val crouchSightScale = if (player.isCrouching) 0.72f else 1.0f
            val flashSightScale = if (player.flashlightOn && !player.isHiding) 1.20f else 1.0f
            // Distance-aware sight: far away = unseen; close/mid = sharp detection
            val effectiveSightMul = maxOf(difficulty.sightMultiplier, 0.90f)
            val effectiveHearingMul = maxOf(difficulty.hearingMultiplier, 1.05f)
            val effectiveSight = e.sightRange * effectiveSightMul * crouchSightScale * flashSightScale

            val canSeePlayer = !suppressPlayerAggro &&
                !player.isHiding &&
                distToPlayer <= effectiveSight &&
                ManorMap.hasLineOfSight(e.x, e.z, player.x, player.z, mutableDoors) &&
                isWithinDistanceAwareFov(e, player.x, player.z, distToPlayer, effectiveSight)

            // Check if this enemy SAW the player enter their current hiding wardrobe!
            val activeHideSpot = if (!suppressPlayerAggro && player.isHiding && e.investigatingHideSpotId != null && e.investigatingHideSpotId == player.hidingSpotId) {
                hidingSpots.firstOrNull { it.id == player.hidingSpotId }
            } else null

            val enemyDanger = if (player.spawnGraceTimer > 0f) {
                0f
            } else {
                when {
                    activeHideSpot != null -> (1.0f - (distToPlayer / 14f)).coerceIn(0.65f, 1f)
                    e.aiState == EnemyAiState.CHASE -> (1.0f - (distToPlayer / 15f)).coerceIn(0.45f, 1f)
                    e.aiState == EnemyAiState.DETECTED -> (0.85f - (distToPlayer / 16f)).coerceIn(0.35f, 0.85f)
                    distToPlayer < 10.0f -> (1.0f - (distToPlayer / 10.0f)) * 0.65f
                    else -> 0f
                }
            }
            if (enemyDanger > maxDanger) maxDanger = enemyDanger

            val heardNoise = noises.firstOrNull { noise ->
                if (suppressPlayerAggro && !noise.isDecoy) {
                    false
                } else {
                    val d = hypot(noise.x - e.x, noise.z - e.z)
                    val baseHear = e.hearingRange * effectiveHearingMul
                    val effectiveHearing = if (noise.isDecoy) maxOf(baseHear, noise.radius) else minOf(baseHear, noise.radius)
                    d <= effectiveHearing
                }
            }

            // Compute player movement direction when actively tracked so enemies predict corners
            var nextDirX = e.lastKnownDirX
            var nextDirZ = e.lastKnownDirZ
            if (canSeePlayer && (e.aiState == EnemyAiState.CHASE || e.aiState == EnemyAiState.DETECTED)) {
                val mdx = player.x - e.targetX
                val mdz = player.z - e.targetZ
                val mlen = hypot(mdx, mdz)
                if (mlen > 0.004f) {
                    nextDirX = mdx / mlen
                    nextDirZ = mdz / mlen
                }
            }

            val prevState = e.aiState
            e = when {
                activeHideSpot != null -> {
                    // Enemy witnessed player hiding inside this wardrobe -> march straight to it!
                    e.copy(
                        aiState = EnemyAiState.CHASE,
                        targetX = activeHideSpot.exitX,
                        targetZ = activeHideSpot.exitZ,
                        stateTimer = 10.0f,
                        chaseMemoryTimer = 4.0f,
                        stuckTimer = 0f
                    )
                }

                e.type == EnemyType.SKELETON && e.distractedTimer > 0f -> e

                canSeePlayer -> {
                    // Close distance triggers faster reaction than medium distance
                    val closeFactor = if (distToPlayer <= 4.5f) 0.45f else 1.0f
                    if (prevState == EnemyAiState.DETECTED) {
                        val remDetect = e.stateTimer - dt
                        if (remDetect <= 0f || distToPlayer < 3.6f) {
                            allyAlertPos = player.x to player.z
                            e.copy(
                                aiState = EnemyAiState.CHASE,
                                targetX = player.x,
                                targetZ = player.z,
                                stateTimer = 8.5f,
                                lastKnownDirX = nextDirX,
                                lastKnownDirZ = nextDirZ,
                                chaseMemoryTimer = 3.4f,
                                stuckTimer = 0f
                            )
                        } else {
                            e.copy(
                                targetX = player.x,
                                targetZ = player.z,
                                lastKnownDirX = nextDirX,
                                lastKnownDirZ = nextDirZ,
                                stateTimer = remDetect
                            )
                        }
                    } else if (prevState == EnemyAiState.CHASE) {
                        e.copy(
                            aiState = EnemyAiState.CHASE,
                            targetX = player.x,
                            targetZ = player.z,
                            stateTimer = 8.5f,
                            lastKnownDirX = nextDirX,
                            lastKnownDirZ = nextDirZ,
                            chaseMemoryTimer = 3.4f
                        )
                    } else {
                        chaseAlert = true
                        allyAlertPos = player.x to player.z
                        if (detectedBy == null) detectedBy = e.type
                        statusAlert = when (e.type) {
                            EnemyType.NOSFERATU -> "نوسفراتو رآك! اهرب أو اختبئ بعيداً عن أنظاره!"
                            EnemyType.OLD_SERVANT -> "المساعد العجوز رآك!"
                            EnemyType.SKELETON -> "الهيكل العظمي رصدك!"
                        }
                        e.copy(
                            aiState = EnemyAiState.DETECTED,
                            targetX = player.x,
                            targetZ = player.z,
                            stateTimer = difficulty.reactionDelaySec * closeFactor,
                            lastKnownDirX = nextDirX,
                            lastKnownDirZ = nextDirZ,
                            chaseMemoryTimer = 2.8f,
                            stuckTimer = 0f
                        )
                    }
                }

                heardNoise != null && (e.aiState != EnemyAiState.CHASE || heardNoise.isDecoy) -> {
                    if (heardNoise.isDecoy) {
                        if (statusAlert == null && e.type == EnemyType.NOSFERATU) {
                            statusAlert = "سمع الأعداء الصوت ويتجهون إليه!"
                        }
                        e.copy(
                            aiState = if (e.type == EnemyType.SKELETON) EnemyAiState.INVESTIGATE else EnemyAiState.HEARD_SOUND,
                            targetX = heardNoise.x,
                            targetZ = heardNoise.z,
                            stateTimer = 8.5f,
                            distractedTimer = if (e.type == EnemyType.SKELETON) 6.5f else 0f,
                            stuckTimer = 0f
                        )
                    } else {
                        e.copy(
                            aiState = EnemyAiState.HEARD_SOUND,
                            targetX = heardNoise.x,
                            targetZ = heardNoise.z,
                            stateTimer = 8.2f,
                            stuckTimer = 0f
                        )
                    }
                }

                e.aiState == EnemyAiState.DETECTED -> {
                    val remDetect = e.stateTimer - dt
                    if (remDetect <= 0f) {
                        e.copy(aiState = EnemyAiState.SEARCHING, stateTimer = 6.5f, stuckTimer = 0f)
                    } else {
                        e.copy(stateTimer = remDetect)
                    }
                }

                e.aiState == EnemyAiState.CHASE -> {
                    val nearestHide = hidingSpots.minByOrNull { hypot(it.worldX - e.targetX, it.worldZ - e.targetZ) }
                    if (e.chaseMemoryTimer > 0f) {
                        val remMem = (e.chaseMemoryTimer - dt).coerceAtLeast(0f)
                        val stepPred = dt * 2.0f
                        val predX = e.targetX + e.lastKnownDirX * stepPred
                        val predZ = e.targetZ + e.lastKnownDirZ * stepPred
                        val usePred = ManorMap.isWalkable(predX, predZ, ENEMY_COLLISION_RADIUS, mutableDoors, allowClosedDoors = true)
                        e.copy(
                            aiState = EnemyAiState.CHASE,
                            targetX = if (usePred) predX else e.targetX,
                            targetZ = if (usePred) predZ else e.targetZ,
                            chaseMemoryTimer = remMem
                        )
                    } else if (nearestHide != null && hypot(nearestHide.worldX - e.targetX, nearestHide.worldZ - e.targetZ) < 3.4f) {
                        e.copy(
                            aiState = EnemyAiState.SEARCHING,
                            targetX = nearestHide.exitX,
                            targetZ = nearestHide.exitZ,
                            stateTimer = 7.5f,
                            stuckTimer = 0f
                        )
                    } else {
                        e.copy(aiState = EnemyAiState.SEARCHING, stateTimer = 7.5f, stuckTimer = 0f)
                    }
                }

                e.aiState == EnemyAiState.HEARD_SOUND -> {
                    val rem = e.stateTimer - dt
                    if (hypot(e.targetX - e.x, e.targetZ - e.z) < 0.75f || rem <= 0f) {
                        e.copy(aiState = EnemyAiState.INVESTIGATE, stateTimer = 4.8f, stuckTimer = 0f)
                    } else {
                        e.copy(stateTimer = rem)
                    }
                }

                e.aiState == EnemyAiState.INVESTIGATE || e.aiState == EnemyAiState.SEARCHING -> {
                    val rem = e.stateTimer - dt
                    if (rem <= 0f) {
                        val wp = e.waypoints.getOrNull(e.currentWaypointIndex) ?: (e.x to e.z)
                        e.copy(aiState = EnemyAiState.RETURNING, targetX = wp.first, targetZ = wp.second, stateTimer = 0f, stuckTimer = 0f)
                    } else {
                        e.copy(stateTimer = rem)
                    }
                }

                e.aiState == EnemyAiState.RETURNING -> {
                    val wp = e.waypoints.getOrNull(e.currentWaypointIndex) ?: (e.x to e.z)
                    if (hypot(wp.first - e.x, wp.second - e.z) < 0.75f) {
                        e.copy(aiState = EnemyAiState.PATROL, stuckTimer = 0f)
                    } else {
                        e.copy(targetX = wp.first, targetZ = wp.second)
                    }
                }

                else -> {
                    if (e.waypoints.isNotEmpty()) {
                        val wp = e.waypoints[e.currentWaypointIndex]
                        if (hypot(wp.first - e.x, wp.second - e.z) < 0.75f) {
                            val nextIdx = (e.currentWaypointIndex + 1) % e.waypoints.size
                            val nextWp = e.waypoints[nextIdx]
                            e.copy(currentWaypointIndex = nextIdx, targetX = nextWp.first, targetZ = nextWp.second, stuckTimer = 0f)
                        } else {
                            e.copy(targetX = wp.first, targetZ = wp.second)
                        }
                    } else e
                }
            }

            // Corridor & Doorway Navigation via BFS GridPathfinder
            val baseSpeed = when (e.aiState) {
                EnemyAiState.CHASE -> e.speedChase
                EnemyAiState.DETECTED -> e.speedPatrol * 0.55f
                EnemyAiState.HEARD_SOUND, EnemyAiState.SEARCHING -> e.speedPatrol * 1.28f
                else -> e.speedPatrol
            }
            val moveSpeed = baseSpeed * difficulty.speedMultiplier

            val distGoal = hypot(e.targetX - e.x, e.targetZ - e.z)
            var moved = false

            if (distGoal > 0.22f && (e.aiState != EnemyAiState.SEARCHING || distGoal > 0.7f)) {
                val canOpenDoors = true
                val (steerX, steerZ) = if (!ManorMap.hasLineOfSight(e.x, e.z, e.targetX, e.targetZ, mutableDoors)) {
                    GridPathfinder.nextWaypointToward(e.x, e.z, e.targetX, e.targetZ, mutableDoors, canOpenDoors)
                } else {
                    e.targetX to e.targetZ
                }

                val dx = steerX - e.x
                val dz = steerZ - e.z
                val distSteer = hypot(dx, dz)

                if (distSteer > 0.05f) {
                    val dirX = dx / distSteer
                    val dirZ = dz / distSteer
                    val desiredYaw = atan2(dirX, -dirZ)

                    // Realistic door-opening physics: reach out and open any unlocked door ahead, play creak audio,
                    // and slow down briefly while the door swings past 55% so enemies NEVER clip through closed doors!
                    var openedAnyDoor = false
                    if (canOpenDoors) {
                        if (openUnlockedDoorAtWorld(mutableDoors, e.x, e.z)) openedAnyDoor = true
                        if (openUnlockedDoorAtWorld(mutableDoors, e.x + dirX * 0.85f, e.z + dirZ * 0.85f)) openedAnyDoor = true
                        if (openUnlockedDoorAtWorld(mutableDoors, e.x + dirX * 1.45f, e.z + dirZ * 1.45f)) openedAnyDoor = true
                        if (openUnlockedDoorAtWorld(mutableDoors, steerX, steerZ)) openedAnyDoor = true
                    }
                    if (openedAnyDoor && distToPlayer < 18.5f) {
                        val vol = ((1f - distToPlayer / 18.5f) * 0.78f).coerceIn(0f, 0.78f)
                        if (vol > enemyOpenedDoorVol) enemyOpenedDoorVol = vol
                    }

                    val waitingForDoorSwing = isDoorStillSwingingAhead(mutableDoors, e.x + dirX * 0.72f, e.z + dirZ * 0.72f)
                    val effectiveSpeed = if (waitingForDoorSwing) moveSpeed * 0.16f else moveSpeed

                    // Smooth physical velocity inertia (natural acceleration & corner momentum)
                    val targetVx = dirX * effectiveSpeed
                    val targetVz = dirZ * effectiveSpeed
                    val accel = (dt * 7.5f).coerceAtMost(1f)
                    val blendedVx = e.velX + (targetVx - e.velX) * accel
                    val blendedVz = e.velZ + (targetVz - e.velZ) * accel
                    val step = hypot(blendedVx, blendedVz) * dt

                    var nextX = e.x
                    var nextZ = e.z
                    val tryBothX = e.x + blendedVx * dt
                    val tryBothZ = e.z + blendedVz * dt

                    if (ManorMap.isWalkable(tryBothX, tryBothZ, ENEMY_COLLISION_RADIUS, mutableDoors)) {
                        nextX = tryBothX
                        nextZ = tryBothZ
                        moved = true
                    } else if (ManorMap.isWalkable(tryBothX, e.z, ENEMY_COLLISION_RADIUS, mutableDoors)) {
                        nextX = tryBothX
                        moved = true
                    } else if (ManorMap.isWalkable(e.x, tryBothZ, ENEMY_COLLISION_RADIUS, mutableDoors)) {
                        nextZ = tryBothZ
                        moved = true
                    } else if (!waitingForDoorSwing) {
                        // Gentle doorway centering & corner-slide so enemies never snag on door jambs
                        val slideSpeed = (moveSpeed * dt) * 0.90f
                        val perp1X = e.x - dirZ * slideSpeed
                        val perp1Z = e.z + dirX * slideSpeed
                        val perp2X = e.x + dirZ * slideSpeed
                        val perp2Z = e.z - dirX * slideSpeed
                        if (ManorMap.isWalkable(perp1X, perp1Z, ENEMY_COLLISION_RADIUS, mutableDoors)) {
                            nextX = perp1X
                            nextZ = perp1Z
                            moved = true
                        } else if (ManorMap.isWalkable(perp2X, perp2Z, ENEMY_COLLISION_RADIUS, mutableDoors)) {
                            nextX = perp2X
                            nextZ = perp2Z
                            moved = true
                        }
                    }

                    val actualMove = hypot(nextX - e.x, nextZ - e.z)
                    val nextStuck = if (!waitingForDoorSwing && actualMove < step * 0.22f) e.stuckTimer + dt else 0f
                    val actualSpeed = if (dt > 0.0001f) actualMove / dt else 0f

                    e = e.copy(
                        x = nextX,
                        z = nextZ,
                        velX = if (moved) blendedVx else blendedVx * 0.35f,
                        velZ = if (moved) blendedVz else blendedVz * 0.35f,
                        yaw = lerpAngle(e.yaw, desiredYaw, (dt * 8.5f).coerceAtMost(1f)),
                        animPhase = if (moved && actualSpeed > 0.15f) e.animPhase + dt * actualSpeed * 4.4f else e.animPhase,
                        stuckTimer = nextStuck
                    )

                    if (nextStuck > 0.70f) {
                        e = if (activeHideSpot != null) {
                            e.copy(stuckTimer = 0f)
                        } else if ((e.aiState == EnemyAiState.PATROL || e.aiState == EnemyAiState.RETURNING) && e.waypoints.isNotEmpty()) {
                            val nextIdx = (e.currentWaypointIndex + 1) % e.waypoints.size
                            val nextWp = e.waypoints[nextIdx]
                            e.copy(
                                currentWaypointIndex = nextIdx,
                                targetX = nextWp.first,
                                targetZ = nextWp.second,
                                aiState = EnemyAiState.PATROL,
                                stuckTimer = 0f
                            )
                        } else if (e.waypoints.isNotEmpty()) {
                            val wp = e.waypoints[e.currentWaypointIndex]
                            e.copy(
                                aiState = EnemyAiState.RETURNING,
                                targetX = wp.first,
                                targetZ = wp.second,
                                stuckTimer = 0f
                            )
                        } else {
                            e.copy(stuckTimer = 0f)
                        }
                    }
                }
            } else if (e.aiState == EnemyAiState.SEARCHING || e.aiState == EnemyAiState.DETECTED) {
                val lookYaw = if (e.aiState == EnemyAiState.DETECTED) {
                    atan2(player.x - e.x, -(player.z - e.z))
                } else {
                    e.yaw + sin(e.stateTimer * 3f) * dt * 1.4f
                }
                e = e.copy(yaw = lerpAngle(e.yaw, lookYaw, (dt * 9f).coerceAtMost(1f)), stuckTimer = 0f)
            }

            if (moved) {
                val acc = e.stepAudioAccumulator + dt * moveSpeed
                if (acc >= 1.15f) {
                    e = e.copy(stepAudioAccumulator = 0f)
                    if (e.type == EnemyType.NOSFERATU && distToPlayer < 17f) {
                        val v = (1f - distToPlayer / 17f).coerceIn(0f, 1f) * 0.9f
                        if (v > nosferatuStepVol) nosferatuStepVol = v
                    } else if (e.type == EnemyType.SKELETON && distToPlayer < 11f) {
                        val v = (1f - distToPlayer / 11f).coerceIn(0f, 1f) * 0.65f
                        if (v > skeletonRattleVol) skeletonRattleVol = v
                    }
                } else {
                    e = e.copy(stepAudioAccumulator = acc)
                }
            }

            // Smart Wardrobe Capture: if enemy saw the player enter this wardrobe and reaches it -> opens door & catches player!
            if (activeHideSpot != null && caughtBy == null) {
                val distToExit = hypot(activeHideSpot.exitX - e.x, activeHideSpot.exitZ - e.z)
                val distToWardrobe = hypot(activeHideSpot.worldX - e.x, activeHideSpot.worldZ - e.z)
                if (distToExit <= 1.65f || distToWardrobe <= 1.95f) {
                    forcedOpenHideSpotId = activeHideSpot.id
                    caughtBy = e
                    statusAlert = "فتح ${e.type.nameAr} الخزانة وأمسك بك!"
                }
            }

            // Open-Floor Contact: Trigger Quick-Time Shove Prompt (Old Servant / Skeleton if shoves remain) vs Instant Capture
            if (!suppressPlayerAggro && !player.isHiding && caughtBy == null && shoveOpportunityEnemy == null) {
                val finalDist = hypot(player.x - e.x, player.z - e.z)
                if (finalDist <= e.catchRadius && ManorMap.hasLineOfSight(e.x, e.z, player.x, player.z, mutableDoors)) {
                    if ((e.type == EnemyType.SKELETON || e.type == EnemyType.OLD_SERVANT) && player.shovesRemaining > 0) {
                        shoveOpportunityEnemy = e
                    } else {
                        caughtBy = e
                    }
                }
            }

            // Update realistic head turn ("المراجعة") & alert intensity
            val targetHeadYaw = when (e.aiState) {
                EnemyAiState.DETECTED, EnemyAiState.CHASE -> {
                    val toPlayerYaw = atan2(player.x - e.x, -(player.z - e.z))
                    shortestAngleDiff(e.yaw, toPlayerYaw).coerceIn(-0.85f, 0.85f)
                }
                EnemyAiState.SEARCHING, EnemyAiState.INVESTIGATE -> {
                    sin(e.stateTimer * 2.8f) * 0.62f
                }
                EnemyAiState.HEARD_SOUND -> {
                    val toSoundYaw = atan2(e.targetX - e.x, -(e.targetZ - e.z))
                    shortestAngleDiff(e.yaw, toSoundYaw).coerceIn(-0.65f, 0.65f)
                }
                EnemyAiState.STUNNED -> 0f
                else -> sin(e.animPhase * 0.35f) * 0.22f
            }
            val targetAlert = when (e.aiState) {
                EnemyAiState.CHASE -> 1.0f
                EnemyAiState.DETECTED -> 0.88f
                EnemyAiState.HEARD_SOUND, EnemyAiState.INVESTIGATE, EnemyAiState.SEARCHING -> 0.48f
                else -> 0.0f
            }
            e = e.copy(
                headYaw = e.headYaw + (targetHeadYaw - e.headYaw) * (dt * 9.5f).coerceAtMost(1f),
                alertLevel = e.alertLevel + (targetAlert - e.alertLevel) * (dt * 7.5f).coerceAtMost(1f)
            )
            e
        }.let { list ->
            val alert = allyAlertPos
            if (alert != null && !suppressPlayerAggro) {
                list.map { ally ->
                    val dAlert = hypot(alert.first - ally.x, alert.second - ally.z)
                    if ((ally.aiState == EnemyAiState.PATROL || ally.aiState == EnemyAiState.RETURNING) &&
                        dAlert <= 15.0f &&
                        !(ally.type == EnemyType.SKELETON && ally.distractedTimer > 0f)
                    ) {
                        ally.copy(
                            aiState = EnemyAiState.HEARD_SOUND,
                            targetX = alert.first,
                            targetZ = alert.second,
                            stateTimer = 7.2f,
                            stuckTimer = 0f
                        )
                    } else ally
                }
            } else list
        }.let { list ->
            // Physical entity-to-entity separation so enemies never clip or overlap inside each other
            val separated = list.toMutableList()
            val minSep = 0.82f
            for (i in separated.indices) {
                for (j in i + 1 until separated.size) {
                    val a = separated[i]
                    val b = separated[j]
                    val sdx = b.x - a.x
                    val sdz = b.z - a.z
                    val dist = hypot(sdx, sdz)
                    if (dist in 0.001f..minSep) {
                        val push = (minSep - dist) * 0.45f
                        val ux = sdx / dist
                        val uz = sdz / dist
                        val candAx = a.x - ux * push
                        val candAz = a.z - uz * push
                        val candBx = b.x + ux * push
                        val candBz = b.z + uz * push
                        if (ManorMap.isWalkable(candAx, candAz, ENEMY_COLLISION_RADIUS, mutableDoors)) {
                            separated[i] = a.copy(x = candAx, z = candAz)
                        }
                        if (ManorMap.isWalkable(candBx, candBz, ENEMY_COLLISION_RADIUS, mutableDoors)) {
                            separated[j] = b.copy(x = candBx, z = candBz)
                        }
                    }
                }
            }
            separated
        }

        var triggeredBat = false
        val updatedBats = bats.map { swarm ->
            val newPhase = swarm.phase + dt * 2.5f
            val cool = (swarm.cooldownTimer - dt).coerceAtLeast(0f)
            val distPlayer = hypot(player.x - swarm.homeX, player.z - swarm.homeZ)

            val targetX: Float
            val targetZ: Float
            var nextCool = cool
            if (!suppressPlayerAggro && !player.isHiding && distPlayer < 3.0f && cool <= 0f) {
                targetX = player.x + cos(newPhase * 2f) * 0.7f
                targetZ = player.z + sin(newPhase * 2f) * 0.7f
                if (hypot(player.x - swarm.x, player.z - swarm.z) < 1.55f) {
                    triggeredBat = true
                    nextCool = 9.0f
                }
            } else {
                targetX = swarm.homeX + cos(newPhase) * 1.15f
                targetZ = swarm.homeZ + sin(newPhase) * 1.15f
            }

            swarm.copy(
                x = swarm.x + (targetX - swarm.x) * (dt * 3.5f).coerceAtMost(1f),
                z = swarm.z + (targetZ - swarm.z) * (dt * 3.5f).coerceAtMost(1f),
                phase = newPhase,
                cooldownTimer = nextCool
            )
        }

        return AiStepResult(
            enemies = updatedEnemies,
            bats = updatedBats,
            updatedDoors = mutableDoors,
            caughtBy = caughtBy,
            forcedOpenHideSpotId = forcedOpenHideSpotId,
            shoveOpportunityEnemy = shoveOpportunityEnemy,
            triggeredBatScreech = triggeredBat,
            nosferatuStepVolume = nosferatuStepVol,
            skeletonRattleVolume = skeletonRattleVol,
            enemyOpenedDoorVolume = enemyOpenedDoorVol,
            chaseAlertTriggered = chaseAlert,
            detectedByType = detectedBy,
            dangerLevel = maxDanger,
            statusAlertAr = statusAlert
        )
    }

    /**
     * Executes a successful player quick-time shove against an Old Servant or Skeleton,
     * pushing them safely backward and stunning them on the ground for 7 seconds.
     */
    fun executeShoveKnockdown(
        enemy: EnemyEntity,
        player: PlayerState,
        doors: List<DoorState>
    ): EnemyEntity {
        val awayDx = enemy.x - player.x
        val awayDz = enemy.z - player.z
        val awayLen = hypot(awayDx, awayDz).coerceAtLeast(0.01f)
        val ux = awayDx / awayLen
        val uz = awayDz / awayLen
        var pushX = enemy.x
        var pushZ = enemy.z
        for (sIdx in 1..4) {
            val candX = enemy.x + ux * (sIdx * 0.44f)
            val candZ = enemy.z + uz * (sIdx * 0.44f)
            if (ManorMap.isWalkable(candX, candZ, ENEMY_COLLISION_RADIUS, doors)) {
                pushX = candX
                pushZ = candZ
            } else break
        }
        return enemy.copy(
            x = pushX,
            z = pushZ,
            aiState = EnemyAiState.STUNNED,
            stunTimer = SHOVE_KNOCKDOWN_SECONDS,
            investigatingHideSpotId = null,
            stuckTimer = 0f,
            headYaw = 0f,
            alertLevel = 0f
        )
    }

    private fun openUnlockedDoorAtWorld(mutableDoors: MutableList<DoorState>, wx: Float, wz: Float): Boolean {
        val (tx, tz) = ManorMap.worldToTile(wx, wz)
        val doorIdx = mutableDoors.indexOfFirst {
            it.gridX == tx && it.gridZ == tz && !it.isLocked && !it.isOpen
        }
        if (doorIdx >= 0) {
            mutableDoors[doorIdx] = mutableDoors[doorIdx].copy(isOpen = true)
            return true
        }
        return false
    }

    private fun isDoorStillSwingingAhead(doors: List<DoorState>, wx: Float, wz: Float): Boolean {
        val (tx, tz) = ManorMap.worldToTile(wx, wz)
        val door = doors.firstOrNull { it.gridX == tx && it.gridZ == tz } ?: return false
        return door.isOpen && door.openProgress < 0.55f
    }

    private fun shortestAngleDiff(from: Float, to: Float): Float {
        var diff = (to - from) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return diff
    }

    /**
     * Distance-aware vision cone:
     * - Beyond effectiveSight -> caller already blocks detection (far away = unseen).
     * - Very close (< 3.0m) -> 360-degree awareness (spots player easily).
     * - Close (< 4.8m) -> wide peripheral cone.
     * - Medium/Far (4.8m .. effectiveSight) -> narrower focused forward cone.
     */
    private fun isWithinDistanceAwareFov(
        enemy: EnemyEntity,
        px: Float,
        pz: Float,
        dist: Float,
        effectiveSight: Float
    ): Boolean {
        if (dist > effectiveSight) return false
        if (dist <= 3.0f) return true
        val toPlayerX = (px - enemy.x) / dist
        val toPlayerZ = (pz - enemy.z) / dist
        val forwardX = sin(enemy.yaw)
        val forwardZ = -cos(enemy.yaw)
        val dot = toPlayerX * forwardX + toPlayerZ * forwardZ
        val minCos = when {
            dist <= 4.8f -> if (enemy.type == EnemyType.SKELETON) 0.15f else -0.05f
            else -> if (enemy.type == EnemyType.SKELETON) 0.44f else 0.26f
        }
        return dot >= minCos
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return a + diff * t
    }
}
