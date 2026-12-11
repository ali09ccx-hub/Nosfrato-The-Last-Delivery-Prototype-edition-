package com.example.game.ai

import com.example.game.model.BatSwarm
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
        hidingSpots: List<HidingSpot>
    ): AiStepResult {
        val mutableDoors = doors.toMutableList()
        var caughtBy: EnemyEntity? = null
        var shovedEnemyId: String? = null
        var nosferatuStepVol = 0f
        var skeletonRattleVol = 0f
        var chaseAlert = false
        var statusAlert: String? = null
        var maxDanger = 0f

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
                        targetZ = player.z
                    )
                }
            }

            val distToPlayer = hypot(player.x - e.x, player.z - e.z)
            val canSeePlayer = !player.isHiding &&
                distToPlayer <= e.sightRange &&
                ManorMap.hasLineOfSight(e.x, e.z, player.x, player.z, mutableDoors) &&
                isWithinFovOrClose(e, player.x, player.z, distToPlayer)

            val enemyDanger = when {
                e.aiState == EnemyAiState.CHASE -> (1.0f - (distToPlayer / 15f)).coerceIn(0.4f, 1f)
                distToPlayer < 9.5f -> (1.0f - (distToPlayer / 9.5f)) * 0.65f
                else -> 0f
            }
            if (enemyDanger > maxDanger) maxDanger = enemyDanger

            val heardNoise = noises.firstOrNull { noise ->
                val d = hypot(noise.x - e.x, noise.z - e.z)
                val effectiveHearing = if (noise.isDecoy) maxOf(e.hearingRange, noise.radius) else minOf(e.hearingRange, noise.radius)
                d <= effectiveHearing
            }

            val prevState = e.aiState
            e = when {
                e.type == EnemyType.SKELETON && e.distractedTimer > 0f -> e

                canSeePlayer -> {
                    if (prevState != EnemyAiState.CHASE && prevState != EnemyAiState.DETECTED &&
                        (e.type == EnemyType.NOSFERATU || e.type == EnemyType.OLD_SERVANT)
                    ) {
                        chaseAlert = true
                        statusAlert = if (e.type == EnemyType.NOSFERATU) {
                            "نوسفراتو رآك! اهرب أو اختبئ!"
                        } else {
                            "المساعد العجوز رآك!"
                        }
                    }
                    e.copy(
                        aiState = EnemyAiState.CHASE,
                        targetX = player.x,
                        targetZ = player.z,
                        stateTimer = 5.2f
                    )
                }

                heardNoise != null && (e.aiState != EnemyAiState.CHASE || heardNoise.isDecoy) -> {
                    if (heardNoise.isDecoy && e.type == EnemyType.SKELETON) {
                        e.copy(
                            aiState = EnemyAiState.INVESTIGATE,
                            targetX = heardNoise.x,
                            targetZ = heardNoise.z,
                            stateTimer = 6.8f,
                            distractedTimer = 6.8f
                        )
                    } else {
                        e.copy(
                            aiState = EnemyAiState.HEARD_SOUND,
                            targetX = heardNoise.x,
                            targetZ = heardNoise.z,
                            stateTimer = 5.2f
                        )
                    }
                }

                e.aiState == EnemyAiState.CHASE -> {
                    val nearestHide = if (e.type == EnemyType.NOSFERATU) {
                        hidingSpots.minByOrNull { hypot(it.worldX - e.targetX, it.worldZ - e.targetZ) }
                    } else null

                    if (player.isHiding && distToPlayer < 2.6f && e.type == EnemyType.NOSFERATU) {
                        caughtBy = e
                        e
                    } else if (nearestHide != null && hypot(nearestHide.worldX - e.targetX, nearestHide.worldZ - e.targetZ) < 3.6f) {
                        e.copy(
                            aiState = EnemyAiState.SEARCHING,
                            targetX = nearestHide.exitX,
                            targetZ = nearestHide.exitZ,
                            stateTimer = 3.5f
                        )
                    } else {
                        e.copy(aiState = EnemyAiState.SEARCHING, stateTimer = 3.5f)
                    }
                }

                e.aiState == EnemyAiState.HEARD_SOUND -> {
                    if (hypot(e.targetX - e.x, e.targetZ - e.z) < 0.75f) {
                        e.copy(aiState = EnemyAiState.INVESTIGATE, stateTimer = 2.8f)
                    } else e
                }

                e.aiState == EnemyAiState.INVESTIGATE || e.aiState == EnemyAiState.SEARCHING -> {
                    val rem = e.stateTimer - dt
                    if (rem <= 0f) {
                        val wp = e.waypoints.getOrNull(e.currentWaypointIndex) ?: (e.x to e.z)
                        e.copy(aiState = EnemyAiState.RETURNING, targetX = wp.first, targetZ = wp.second, stateTimer = 0f)
                    } else {
                        e.copy(stateTimer = rem)
                    }
                }

                e.aiState == EnemyAiState.RETURNING -> {
                    val wp = e.waypoints.getOrNull(e.currentWaypointIndex) ?: (e.x to e.z)
                    if (hypot(wp.first - e.x, wp.second - e.z) < 0.7f) {
                        e.copy(aiState = EnemyAiState.PATROL)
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
                            e.copy(currentWaypointIndex = nextIdx, targetX = nextWp.first, targetZ = nextWp.second)
                        } else {
                            e.copy(targetX = wp.first, targetZ = wp.second)
                        }
                    } else e
                }
            }

            // Corridor navigation using BFS GridPathfinder
            val moveSpeed = when (e.aiState) {
                EnemyAiState.CHASE, EnemyAiState.DETECTED -> e.speedChase
                EnemyAiState.HEARD_SOUND, EnemyAiState.SEARCHING -> e.speedPatrol * 1.15f
                else -> e.speedPatrol
            }

            val distGoal = hypot(e.targetX - e.x, e.targetZ - e.z)
            var moved = false

            if (distGoal > 0.22f && (e.aiState != EnemyAiState.SEARCHING || distGoal > 0.7f)) {
                val canOpenDoors = e.type == EnemyType.NOSFERATU || e.type == EnemyType.OLD_SERVANT
                val (steerX, steerZ) = if (canOpenDoors && !ManorMap.hasLineOfSight(e.x, e.z, e.targetX, e.targetZ, mutableDoors)) {
                    GridPathfinder.nextWaypointToward(e.x, e.z, e.targetX, e.targetZ, mutableDoors, true)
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
                    } else if (e.aiState == EnemyAiState.PATROL || e.aiState == EnemyAiState.RETURNING) {
                        if (e.waypoints.isNotEmpty()) {
                            val nextIdx = (e.currentWaypointIndex + 1) % e.waypoints.size
                            val nextWp = e.waypoints[nextIdx]
                            e = e.copy(
                                currentWaypointIndex = nextIdx,
                                targetX = nextWp.first,
                                targetZ = nextWp.second,
                                aiState = EnemyAiState.PATROL
                            )
                        }
                    }

                    e = e.copy(
                        x = nextX,
                        z = nextZ,
                        yaw = lerpAngle(e.yaw, desiredYaw, (dt * 7.8f).coerceAtMost(1f)),
                        animPhase = if (moved) e.animPhase + dt * moveSpeed * 4.4f else e.animPhase
                    )
                }
            } else if (e.aiState == EnemyAiState.SEARCHING) {
                e = e.copy(yaw = e.yaw + sin(e.stateTimer * 3f) * dt * 1.4f)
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
            if (!player.isHiding && caughtBy == null && shovedEnemyId == null) {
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
                            stunTimer = 3.4f
                        )
                    } else {
                        caughtBy = e
                    }
                }
            }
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
            if (!player.isHiding && distPlayer < 3.0f && cool <= 0f) {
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
            dangerLevel = maxDanger,
            statusAlertAr = statusAlert
        )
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
