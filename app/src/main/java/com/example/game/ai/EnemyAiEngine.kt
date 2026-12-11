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
    val shovedEnemyId: String? = null,
    val triggeredBatScreech: Boolean = false,
    val nosferatuStepVolume: Float = 0f,
    val skeletonRattleVolume: Float = 0f,
    val chaseAlertTriggered: Boolean = false,
    val detectedByType: EnemyType? = null,
    val dangerLevel: Float = 0f,
    val statusAlertAr: String? = null
)

object EnemyAiEngine {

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
        var shovedEnemyId: String? = null
        var nosferatuStepVol = 0f
        var skeletonRattleVol = 0f
        var chaseAlert = false
        var detectedBy: EnemyType? = null
        var statusAlert: String? = null
        var maxDanger = 0f

        val inLockedCell = !cellUnlocked && player.x < 6f * ManorMap.TILE_SIZE && player.z >= 17f * ManorMap.TILE_SIZE
        val suppressPlayerAggro = player.spawnGraceTimer > 0f || inLockedCell

        val updatedEnemies = enemies.map { enemy ->
            var e = enemy
            if (e.distractedTimer > 0f) {
                e = e.copy(distractedTimer = (e.distractedTimer - dt).coerceAtLeast(0f))
            }

            // Handle Stunned state (after player resistance shove)
            if (e.aiState == EnemyAiState.STUNNED) {
                val remStun = (e.stunTimer - dt).coerceAtLeast(0f)
                if (remStun > 0f) {
                    return@map e.copy(
                        stunTimer = remStun,
                        yaw = e.yaw + sin(remStun * 11f) * dt * 0.9f
                    )
                } else {
                    e = e.copy(
                        aiState = EnemyAiState.SEARCHING,
                        stunTimer = 0f,
                        stateTimer = 2.6f,
                        targetX = player.x,
                        targetZ = player.z,
                        stuckTimer = 0f
                    )
                }
            }

            val distToPlayer = hypot(player.x - e.x, player.z - e.z)
            val crouchSightScale = if (player.isCrouching) 0.70f else 1.0f
            val effectiveSight = e.sightRange * difficulty.sightMultiplier * crouchSightScale
            val canSeePlayer = !suppressPlayerAggro &&
                !player.isHiding &&
                distToPlayer <= effectiveSight &&
                ManorMap.hasLineOfSight(e.x, e.z, player.x, player.z, mutableDoors) &&
                isWithinFovOrClose(e, player.x, player.z, distToPlayer)

            val enemyDanger = if (player.spawnGraceTimer > 0f) {
                0f
            } else {
                when {
                    e.aiState == EnemyAiState.CHASE -> (1.0f - (distToPlayer / 15f)).coerceIn(0.4f, 1f)
                    e.aiState == EnemyAiState.DETECTED -> (0.85f - (distToPlayer / 16f)).coerceIn(0.35f, 0.85f)
                    distToPlayer < 9.5f -> (1.0f - (distToPlayer / 9.5f)) * 0.65f
                    else -> 0f
                }
            }
            if (enemyDanger > maxDanger) maxDanger = enemyDanger

            val heardNoise = noises.firstOrNull { noise ->
                if (suppressPlayerAggro && !noise.isDecoy) {
                    false
                } else {
                    val d = hypot(noise.x - e.x, noise.z - e.z)
                    val baseHear = e.hearingRange * difficulty.hearingMultiplier
                    val effectiveHearing = if (noise.isDecoy) maxOf(baseHear, noise.radius) else minOf(baseHear, noise.radius)
                    d <= effectiveHearing
                }
            }

            val prevState = e.aiState
            e = when {
                e.type == EnemyType.SKELETON && e.distractedTimer > 0f -> e

                canSeePlayer -> {
                    if (prevState == EnemyAiState.DETECTED) {
                        val remDetect = e.stateTimer - dt
                        if (remDetect <= 0f || distToPlayer < 3.0f) {
                            e.copy(
                                aiState = EnemyAiState.CHASE,
                                targetX = player.x,
                                targetZ = player.z,
                                stateTimer = 5.4f,
                                stuckTimer = 0f
                            )
                        } else {
                            e.copy(
                                targetX = player.x,
                                targetZ = player.z,
                                stateTimer = remDetect
                            )
                        }
                    } else if (prevState == EnemyAiState.CHASE) {
                        e.copy(
                            aiState = EnemyAiState.CHASE,
                            targetX = player.x,
                            targetZ = player.z,
                            stateTimer = 5.4f
                        )
                    } else {
                        if (e.type == EnemyType.NOSFERATU || e.type == EnemyType.OLD_SERVANT || e.type == EnemyType.SKELETON) {
                            chaseAlert = true
                            if (detectedBy == null) detectedBy = e.type
                            statusAlert = when (e.type) {
                                EnemyType.NOSFERATU -> "نوسفراتو رآك! اهرب أو اختبئ!"
                                EnemyType.OLD_SERVANT -> "المساعد العجوز رآك!"
                                EnemyType.SKELETON -> "الهيكل العظمي رصدك!"
                            }
                        }
                        e.copy(
                            aiState = EnemyAiState.DETECTED,
                            targetX = player.x,
                            targetZ = player.z,
                            stateTimer = difficulty.reactionDelaySec,
                            stuckTimer = 0f
                        )
                    }
                }

                heardNoise != null && (e.aiState != EnemyAiState.CHASE || heardNoise.isDecoy) -> {
                    if (heardNoise.isDecoy) {
                        if (statusAlert == null && e.type == EnemyType.NOSFERATU) {
                            statusAlert = "توجّه الأعداء نحو مصدر الصوت!"
                        }
                        e.copy(
                            aiState = if (e.type == EnemyType.SKELETON) EnemyAiState.INVESTIGATE else EnemyAiState.HEARD_SOUND,
                            targetX = heardNoise.x,
                            targetZ = heardNoise.z,
                            stateTimer = 7.2f,
                            distractedTimer = if (e.type == EnemyType.SKELETON) 6.8f else 0f,
                            stuckTimer = 0f
                        )
                    } else {
                        e.copy(
                            aiState = EnemyAiState.HEARD_SOUND,
                            targetX = heardNoise.x,
                            targetZ = heardNoise.z,
                            stateTimer = 6.2f,
                            stuckTimer = 0f
                        )
                    }
                }

                e.aiState == EnemyAiState.DETECTED -> {
                    val remDetect = e.stateTimer - dt
                    if (remDetect <= 0f) {
                        e.copy(aiState = EnemyAiState.SEARCHING, stateTimer = 3.2f, stuckTimer = 0f)
                    } else {
                        e.copy(stateTimer = remDetect)
                    }
                }

                e.aiState == EnemyAiState.CHASE -> {
                    val nearestHide = if (e.type == EnemyType.NOSFERATU) {
                        hidingSpots.minByOrNull { hypot(it.worldX - e.targetX, it.worldZ - e.targetZ) }
                    } else null

                    if (!suppressPlayerAggro && player.isHiding && distToPlayer < 2.6f && e.type == EnemyType.NOSFERATU) {
                        caughtBy = e
                        e
                    } else if (nearestHide != null && hypot(nearestHide.worldX - e.targetX, nearestHide.worldZ - e.targetZ) < 3.6f) {
                        e.copy(
                            aiState = EnemyAiState.SEARCHING,
                            targetX = nearestHide.exitX,
                            targetZ = nearestHide.exitZ,
                            stateTimer = 3.5f,
                            stuckTimer = 0f
                        )
                    } else {
                        e.copy(aiState = EnemyAiState.SEARCHING, stateTimer = 3.5f, stuckTimer = 0f)
                    }
                }

                e.aiState == EnemyAiState.HEARD_SOUND -> {
                    val rem = e.stateTimer - dt
                    if (hypot(e.targetX - e.x, e.targetZ - e.z) < 0.75f || rem <= 0f) {
                        e.copy(aiState = EnemyAiState.INVESTIGATE, stateTimer = 2.8f, stuckTimer = 0f)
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
                    if (hypot(wp.first - e.x, wp.second - e.z) < 0.7f) {
                        e.copy(aiState = EnemyAiState.PATROL, stuckTimer = 0f)
                    } else {
                        e.copy(targetX = wp.first, targetZ = wp.second)
                    }
                }

                else -> {
                    if (e.waypoints.isNotEmpty()) {
                        val wp = e.waypoints[e.currentWaypointIndex]
                        if (hypot(wp.first - e.x, wp.second - e.z) < 0.7f) {
                            val nextIdx = (e.currentWaypointIndex + 1) % e.waypoints.size
                            val nextWp = e.waypoints[nextIdx]
                            e.copy(currentWaypointIndex = nextIdx, targetX = nextWp.first, targetZ = nextWp.second, stuckTimer = 0f)
                        } else {
                            e.copy(targetX = wp.first, targetZ = wp.second)
                        }
                    } else e
                }
            }

            // Corridor navigation using BFS GridPathfinder for ALL enemies
            val baseSpeed = when (e.aiState) {
                EnemyAiState.CHASE -> e.speedChase
                EnemyAiState.DETECTED -> e.speedPatrol * 0.45f
                EnemyAiState.HEARD_SOUND, EnemyAiState.SEARCHING -> e.speedPatrol * 1.25f
                else -> e.speedPatrol
            }
            val moveSpeed = baseSpeed * difficulty.speedMultiplier

            val distGoal = hypot(e.targetX - e.x, e.targetZ - e.z)
            var moved = false

            if (distGoal > 0.22f && (e.aiState != EnemyAiState.SEARCHING || distGoal > 0.7f)) {
                val canOpenDoors = e.type == EnemyType.NOSFERATU || e.type == EnemyType.OLD_SERVANT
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
                    val step = moveSpeed * dt
                    val desiredYaw = atan2(dirX, -dirZ)

                    if (canOpenDoors) {
                        val (aheadTx, aheadTz) = ManorMap.worldToTile(e.x + dirX * 0.95f, e.z + dirZ * 0.95f)
                        val doorIdx = mutableDoors.indexOfFirst {
                            it.gridX == aheadTx && it.gridZ == aheadTz && !it.isLocked && !it.isOpen
                        }
                        if (doorIdx >= 0) {
                            mutableDoors[doorIdx] = mutableDoors[doorIdx].copy(isOpen = true)
                        }
                    }

                    var nextX = e.x
                    var nextZ = e.z
                    val tryBothX = e.x + dirX * step
                    val tryBothZ = e.z + dirZ * step

                    if (ManorMap.isWalkable(tryBothX, tryBothZ, 0.40f, mutableDoors)) {
                        nextX = tryBothX
                        nextZ = tryBothZ
                        moved = true
                    } else if (ManorMap.isWalkable(tryBothX, e.z, 0.40f, mutableDoors)) {
                        nextX = tryBothX
                        moved = true
                    } else if (ManorMap.isWalkable(e.x, tryBothZ, 0.40f, mutableDoors)) {
                        nextZ = tryBothZ
                        moved = true
                    } else {
                        // Try perpendicular corner-slide nudges to avoid catching on props/pillars
                        val slideSpeed = step * 0.85f
                        val perp1X = e.x - dirZ * slideSpeed
                        val perp1Z = e.z + dirX * slideSpeed
                        val perp2X = e.x + dirZ * slideSpeed
                        val perp2Z = e.z - dirX * slideSpeed
                        if (ManorMap.isWalkable(perp1X, perp1Z, 0.40f, mutableDoors)) {
                            nextX = perp1X
                            nextZ = perp1Z
                            moved = true
                        } else if (ManorMap.isWalkable(perp2X, perp2Z, 0.40f, mutableDoors)) {
                            nextX = perp2X
                            nextZ = perp2Z
                            moved = true
                        }
                    }

                    val actualMove = hypot(nextX - e.x, nextZ - e.z)
                    val nextStuck = if (actualMove < step * 0.25f) e.stuckTimer + dt else 0f

                    e = e.copy(
                        x = nextX,
                        z = nextZ,
                        yaw = lerpAngle(e.yaw, desiredYaw, (dt * 8.5f).coerceAtMost(1f)),
                        animPhase = if (moved) e.animPhase + dt * moveSpeed * 4.4f else e.animPhase,
                        stuckTimer = nextStuck
                    )

                    if (nextStuck > 0.75f) {
                        e = if ((e.aiState == EnemyAiState.PATROL || e.aiState == EnemyAiState.RETURNING) && e.waypoints.isNotEmpty()) {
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

            // Catch vs Resistance/Struggle shove
            if (!suppressPlayerAggro && !player.isHiding && caughtBy == null && shovedEnemyId == null) {
                val finalDist = hypot(player.x - e.x, player.z - e.z)
                if (finalDist <= e.catchRadius && ManorMap.hasLineOfSight(e.x, e.z, player.x, player.z, mutableDoors)) {
                    if ((e.type == EnemyType.SKELETON || e.type == EnemyType.OLD_SERVANT) && player.stamina >= 40f) {
                        // Player uses resistance stamina to shove Skeleton / Old Servant back!
                        val awayDx = e.x - player.x
                        val awayDz = e.z - player.z
                        val awayLen = hypot(awayDx, awayDz).coerceAtLeast(0.01f)
                        val ux = awayDx / awayLen
                        val uz = awayDz / awayLen
                        var pushX = e.x
                        var pushZ = e.z
                        for (sIdx in 1..4) {
                            val candX = e.x + ux * (sIdx * 0.42f)
                            val candZ = e.z + uz * (sIdx * 0.42f)
                            if (ManorMap.isWalkable(candX, candZ, 0.40f, mutableDoors)) {
                                pushX = candX
                                pushZ = candZ
                            } else break
                        }
                        shovedEnemyId = e.id
                        statusAlert = "قاومت ودفعت ${e.type.nameAr} بعيداً!"
                        e = e.copy(
                            x = pushX,
                            z = pushZ,
                            aiState = EnemyAiState.STUNNED,
                            stunTimer = 3.4f,
                            stuckTimer = 0f
                        )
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
                EnemyAiState.STUNNED -> sin(e.stunTimer * 12f) * 0.50f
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
            shovedEnemyId = shovedEnemyId,
            triggeredBatScreech = triggeredBat,
            nosferatuStepVolume = nosferatuStepVol,
            skeletonRattleVolume = skeletonRattleVol,
            chaseAlertTriggered = chaseAlert,
            detectedByType = detectedBy,
            dangerLevel = maxDanger,
            statusAlertAr = statusAlert
        )
    }

    private fun shortestAngleDiff(from: Float, to: Float): Float {
        var diff = (to - from) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return diff
    }

    private fun isWithinFovOrClose(enemy: EnemyEntity, px: Float, pz: Float, dist: Float): Boolean {
        if (dist < 2.3f) return true
        val toPlayerX = (px - enemy.x) / dist
        val toPlayerZ = (pz - enemy.z) / dist
        val forwardX = sin(enemy.yaw)
        val forwardZ = -cos(enemy.yaw)
        val dot = toPlayerX * forwardX + toPlayerZ * forwardZ
        val minCos = if (enemy.type == EnemyType.SKELETON) 0.45f else 0.15f
        return dot >= minCos
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return a + diff * t
    }
}
