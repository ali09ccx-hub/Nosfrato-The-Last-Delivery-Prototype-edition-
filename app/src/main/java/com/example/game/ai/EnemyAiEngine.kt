package com.example.game.ai

import com.example.game.model.BatSwarm
import com.example.game.model.DifficultyLevel
import com.example.game.model.DoorId
import com.example.game.model.DoorState
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.FloorWaypoint
import com.example.game.model.NoiseEvent
import com.example.game.model.PlayerState
import com.example.game.model.PuzzleProgress
import com.example.game.world.ManorMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class AiTickResult(
    val enemies: List<EnemyEntity>,
    val batSwarms: List<BatSwarm>,
    val nearestThreatDistance: Float,
    val nearestThreatType: EnemyType?,
    val anyEnemyChasing: Boolean,
    val nosferatuChasing: Boolean,
    val spottedByEnemy: EnemyType?,
    val caughtByEnemy: EnemyType?,
    val doorsOpenedByEnemies: List<DoorId>,
    val alertSfxEnemies: List<EnemyType>,
    val stepSfxEnemies: List<Pair<EnemyType, Float>>,
    val ambientVoiceSfxEnemies: List<Pair<EnemyType, Float>>,
    val batAmbushTriggered: Boolean,
    val emittedBatNoises: List<NoiseEvent>,
    val ghostDamageHit: Boolean = false,
    val spotSfxEnemies: List<EnemyType> = emptyList()
)

/**
 * NOSFERATO: LAST DELIVERY — ALPHA 1 Multi-Character AI Engine
 *
 * Implements strictly independent brains, difficulty-balanced speeds, tranquilizer knockdowns,
 * strict territory boundaries (Fat Cook -> Kitchen & 3 Dining Rooms; Mine Giant -> Mine Tunnel),
 * active role animations (Cook chopping food, Mad Scientist conducting chemical reactions),
 * and multi-variant inspection animations (look right -> left -> behind over shoulder).
 */
object EnemyAiEngine {

    /**
     * Exact per-character patrol & chase speeds across all 4 difficulty modes.
     * Reference player speeds (no sprint): Walk = 3.45 m/s, Crouch = 1.90 m/s.
     *
     * Rules:
     * - EASY: Player is faster than ALL characters (< 3.45 m/s).
     * - NORMAL: Main threats closely pressure player walk speed (~3.22..3.38 m/s).
     * - HARD: Main threats are slightly faster than player walk (~3.60..3.75 m/s).
     * - IMPOSSIBLE: Main threats are fastest of all modes (~3.90..4.08 m/s).
     * - 3 SKELETONS: Slower than the player in ALL difficulties (< 3.45 m/s).
     * - OLD ASSISTANT & FAT COOK: Identical speed to each other in every difficulty:
     *     EASY: slow (2.10), NORMAL: brisk (2.70), HARD: matches player (3.45),
     *     IMPOSSIBLE: unchanged from HARD (3.45).
     */
    fun resolveEnemySpeeds(type: EnemyType, difficulty: DifficultyLevel): Pair<Float, Float> {
        if (difficulty == DifficultyLevel.GHOST) return 0f to 0f
        return when (type) {
            EnemyType.SKELETON_MAIN,
            EnemyType.SKELETON_SECOND,
            EnemyType.SKELETON_GARDEN -> when (difficulty) {
                DifficultyLevel.GHOST -> 0f to 0f
                DifficultyLevel.EASY -> 1.50f to 2.15f
                DifficultyLevel.NORMAL -> 1.80f to 2.55f
                DifficultyLevel.HARD -> 2.05f to 2.90f
                DifficultyLevel.IMPOSSIBLE -> 2.20f to 3.10f
            }
            EnemyType.OLD_ASSISTANT,
            EnemyType.FAT_COOK -> when (difficulty) {
                DifficultyLevel.GHOST -> 0f to 0f
                DifficultyLevel.EASY -> 1.50f to 2.10f
                DifficultyLevel.NORMAL -> 1.85f to 2.70f
                DifficultyLevel.HARD -> 2.40f to 3.45f
                DifficultyLevel.IMPOSSIBLE -> 2.40f to 3.45f
            }
            EnemyType.NOSFERATU -> when (difficulty) {
                DifficultyLevel.GHOST -> 0f to 0f
                DifficultyLevel.EASY -> 1.80f to 2.75f
                DifficultyLevel.NORMAL -> 2.20f to 3.38f
                DifficultyLevel.HARD -> 2.60f to 3.75f
                DifficultyLevel.IMPOSSIBLE -> 2.95f to 4.08f
            }
            EnemyType.MINE_GIANT -> when (difficulty) {
                DifficultyLevel.GHOST -> 0f to 0f
                DifficultyLevel.EASY -> 1.72f to 2.65f
                DifficultyLevel.NORMAL -> 2.10f to 3.28f
                DifficultyLevel.HARD -> 2.48f to 3.65f
                DifficultyLevel.IMPOSSIBLE -> 2.80f to 3.95f
            }
            EnemyType.MAD_SCIENTIST -> when (difficulty) {
                DifficultyLevel.GHOST -> 0f to 0f
                DifficultyLevel.EASY -> 1.65f to 2.55f
                DifficultyLevel.NORMAL -> 2.00f to 3.22f
                DifficultyLevel.HARD -> 2.38f to 3.60f
                DifficultyLevel.IMPOSSIBLE -> 2.70f to 3.90f
            }
            EnemyType.MAZE_SPIDER -> when (difficulty) {
                DifficultyLevel.GHOST -> 0f to 0f
                DifficultyLevel.EASY -> 1.90f to 2.70f
                DifficultyLevel.NORMAL -> 2.20f to 3.15f
                DifficultyLevel.HARD -> 2.45f to 3.42f
                DifficultyLevel.IMPOSSIBLE -> 2.65f to 3.65f
            }
            EnemyType.NOSFERATU_GHOST -> when (difficulty) {
                DifficultyLevel.GHOST -> 0f to 0f
                DifficultyLevel.EASY -> 2.05f to 2.75f
                DifficultyLevel.NORMAL -> 2.35f to 3.15f
                DifficultyLevel.HARD -> 2.60f to 3.45f
                DifficultyLevel.IMPOSSIBLE -> 2.85f to 3.72f
            }
            EnemyType.GUEST_WORKER -> when (difficulty) {
                DifficultyLevel.GHOST -> 0f to 0f
                DifficultyLevel.EASY -> 1.55f to 2.25f
                DifficultyLevel.NORMAL -> 1.95f to 2.90f
                DifficultyLevel.HARD -> 2.38f to 3.45f
                DifficultyLevel.IMPOSSIBLE -> 2.55f to 3.70f
            }
            EnemyType.DEAF_DWARF -> when (difficulty) {
                DifficultyLevel.GHOST -> 0f to 0f
                DifficultyLevel.EASY -> 1.75f to 2.55f
                DifficultyLevel.NORMAL -> 2.15f to 3.18f
                DifficultyLevel.HARD -> 2.50f to 3.55f
                DifficultyLevel.IMPOSSIBLE -> 2.75f to 3.85f
            }
        }
    }

    fun update(
        dt: Float,
        enemies: List<EnemyEntity>,
        batSwarms: List<BatSwarm>,
        player: PlayerState,
        doors: List<DoorState>,
        puzzle: PuzzleProgress,
        noises: List<NoiseEvent>,
        difficulty: DifficultyLevel,
        provokeScientistSignal: Boolean,
        playerVelX: Float = 0f,
        playerVelZ: Float = 0f
    ): AiTickResult {
        val doorsOpened = mutableListOf<DoorId>()
        val alertSfx = mutableListOf<EnemyType>()
        val spotSfx = mutableListOf<EnemyType>()
        val stepSfx = mutableListOf<Pair<EnemyType, Float>>()
        val ambientVoiceSfx = mutableListOf<Pair<EnemyType, Float>>()
        val emittedBatNoises = mutableListOf<NoiseEvent>()
        var batAmbushTriggered = false

        // 1. Update Bat Swarms first so their sudden screech emits NoiseEvents for this tick
        val updatedBats = batSwarms.map { swarm ->
            val dist = if (swarm.floor == player.floor) {
                hypot(player.x - swarm.homeX, player.z - swarm.homeZ)
            } else 99f
            var active = swarm.active
            var timer = (swarm.flightTimer - dt).coerceAtLeast(0f)
            var cd = (swarm.cooldown - dt).coerceAtLeast(0f)
            var bx = swarm.x
            var by = swarm.y
            var bz = swarm.z

            if (!active && cd <= 0f && !player.isHiding && dist < 3.65f) {
                active = true
                timer = 3.2f
                cd = 15.0f
                batAmbushTriggered = true
                emittedBatNoises += NoiseEvent(
                    floor = swarm.floor,
                    x = swarm.homeX,
                    z = swarm.homeZ,
                    radius = 16.5f,
                    loudness = 0.92f,
                    inLabZone = ManorMap.isInLabZone(swarm.floor, swarm.homeX, swarm.homeZ)
                )
            }
            if (active) {
                val angle = timer * 7.5f
                bx = swarm.homeX + cos(angle) * 1.45f
                bz = swarm.homeZ + sin(angle) * 1.45f
                by = ManorMap.floorBaseY(swarm.floor) + 1.75f + sin(timer * 11f) * 0.42f
                if (timer <= 0f) {
                    active = false
                    bx = swarm.homeX
                    by = ManorMap.floorBaseY(swarm.floor) + 2.85f
                    bz = swarm.homeZ
                }
            }
            swarm.copy(x = bx, y = by, z = bz, active = active, flightTimer = timer, cooldown = cd)
        }

        val allNoises = if (emittedBatNoises.isEmpty()) noises else noises + emittedBatNoises

        // 2. Update each of the 8 mobile characters with their distinct sensory & movement brains
        var nearestDist = Float.MAX_VALUE
        var nearestType: EnemyType? = null
        var anyChasing = false
        var nosferatuChasing = false
        var spottedBy: EnemyType? = null
        var caughtBy: EnemyType? = null
        var ghostDamageHit = false

        val sightMult = difficulty.sightMultiplier
        val hearMult = difficulty.hearingMultiplier

        val updatedEnemies = enemies.map { e ->
            // Realm isolation for 60 FPS: Maze Spider active only on Floor 4; Forest Ghosts only on Floor 5;
            // Manor enemies sleep while player is in Yellow Maze (Floor 4) or Part 2 Dark Forest (Floor 5).
            if (e.type == EnemyType.MAZE_SPIDER && player.floor != ManorMap.FLOOR_YELLOW_MAZE) {
                return@map e
            }
            if (e.type == EnemyType.NOSFERATU_GHOST && player.floor != ManorMap.FLOOR_DARK_FOREST) {
                return@map e
            }
            if (e.type != EnemyType.MAZE_SPIDER && e.type != EnemyType.NOSFERATU_GHOST &&
                (player.floor == ManorMap.FLOOR_YELLOW_MAZE || player.floor == ManorMap.FLOOR_DARK_FOREST)
            ) {
                return@map e
            }

            // --- SPECIAL FLYING AI: PART 2 GLOWING GREEN NOSFERATU GHOSTS (Floor 5 Dark Forest) ---
            if (e.type == EnemyType.NOSFERATU_GHOST) {
                val (patrolSpd, chaseSpd) = resolveEnemySpeeds(e.type, difficulty)
                val remBanish = (e.ghostBanishTimer - dt).coerceAtLeast(0f)
                val nextPhase = e.animPhase + dt * 4.2f
                val dx = player.x - e.x
                val dz = player.z - e.z
                val dist = hypot(dx, dz).coerceAtLeast(0.01f)
                var gx = e.x
                var gz = e.z
                var gyaw = e.yaw
                var gAlert = (e.alertCooldown - dt).coerceAtLeast(0f)
                var gState = e.aiState
                var gSpotPlayed = e.hasSpottedScreamPlayed
                val hoverY: Float

                if (remBanish > 0f) {
                    // Retreats upward & backward into the forest mist after being slashed with the knife!
                    val retreatSpeed = chaseSpd * 1.45f
                    gx = (gx - (dx / dist) * retreatSpeed * dt).coerceIn(4f, ManorMap.MAP_WIDTH * ManorMap.TILE_SIZE - 4f)
                    gz = (gz - (dz / dist) * retreatSpeed * dt).coerceIn(4f, ManorMap.MAP_HEIGHT * ManorMap.TILE_SIZE - 4f)
                    gyaw = lerpAngle(gyaw, atan2(-dx, -dz), (dt * 6f).coerceAtMost(1f))
                    hoverY = 2.65f + sin(nextPhase * 1.4f) * 0.45f
                    gState = EnemyAiState.STUNNED
                    gSpotPlayed = false
                } else {
                    val aggro = player.spawnGraceTimer <= 0f && dist < 24.0f
                    val moveSpd = if (aggro) chaseSpd else patrolSpd
                    if (aggro) {
                        if (gState != EnemyAiState.CHASE && !gSpotPlayed) {
                            spotSfx += EnemyType.NOSFERATU_GHOST
                            gSpotPlayed = true
                            gAlert = 5.5f
                        }
                        gState = EnemyAiState.CHASE
                        anyChasing = true
                        nosferatuChasing = true
                        // Slight sinusoidal weaving swoop over trees
                        val weave = sin(nextPhase * 0.9f) * 0.35f
                        val dirX = dx / dist - (dz / dist) * weave
                        val dirZ = dz / dist + (dx / dist) * weave
                        val dm = hypot(dirX, dirZ).coerceAtLeast(0.01f)
                        gx = (gx + (dirX / dm) * moveSpd * dt).coerceIn(3f, ManorMap.MAP_WIDTH * ManorMap.TILE_SIZE - 3f)
                        gz = (gz + (dirZ / dm) * moveSpd * dt).coerceIn(3f, ManorMap.MAP_HEIGHT * ManorMap.TILE_SIZE - 3f)
                        gyaw = lerpAngle(gyaw, atan2(dx, dz), (dt * 7.5f).coerceAtMost(1f))
                    } else {
                        gState = EnemyAiState.PATROL
                        gSpotPlayed = false
                        val orbitAng = nextPhase * 0.25f + e.id.hashCode() * 0.7f
                        gx = (gx + cos(orbitAng) * moveSpd * dt).coerceIn(4f, ManorMap.MAP_WIDTH * ManorMap.TILE_SIZE - 4f)
                        gz = (gz + sin(orbitAng) * moveSpd * dt).coerceIn(4f, ManorMap.MAP_HEIGHT * ManorMap.TILE_SIZE - 4f)
                        gyaw = lerpAngle(gyaw, atan2(cos(orbitAng), sin(orbitAng)), (dt * 4f).coerceAtMost(1f))
                    }
                    hoverY = 1.45f + sin(nextPhase) * 0.38f
                    val postDist = hypot(player.x - gx, player.z - gz)
                    if (postDist < nearestDist) {
                        nearestDist = postDist
                        nearestType = EnemyType.NOSFERATU_GHOST
                    }
                    if (player.spawnGraceTimer <= 0f && postDist < e.catchRadius) {
                        ghostDamageHit = true
                    }
                }
                return@map e.copy(
                    x = gx,
                    z = gz,
                    yaw = gyaw,
                    aiState = gState,
                    hoverY = hoverY,
                    ghostBanishTimer = remBanish,
                    alertCooldown = gAlert,
                    animPhase = nextPhase,
                    alertLevel = if (gState == EnemyAiState.CHASE) 1f else 0.25f,
                    hasSpottedScreamPlayed = gSpotPlayed
                )
            }

            val dodgeTimer = (e.dodgeFlashTimer - dt).coerceAtLeast(0f)

            // --- TRANQUILIZED KNOCKOUT (Flat on floor, zero sensing/movement/interaction until timer expires) ---
            if (e.aiState == EnemyAiState.TRANQUILIZED || e.tranquilizedTimer > 0f) {
                val remTranq = (e.tranquilizedTimer - dt).coerceAtLeast(0f)
                return@map if (remTranq > 0f) {
                    e.copy(
                        aiState = EnemyAiState.TRANQUILIZED,
                        tranquilizedTimer = remTranq,
                        dodgeFlashTimer = dodgeTimer,
                        alertLevel = 0f,
                        reactionTimer = 0f,
                        headYaw = 0f,
                        witnessedHidingSpotId = null,
                        checkWardrobeTimer = 0f,
                        path = emptyList(),
                        hasSpottedScreamPlayed = false
                    )
                } else {
                    e.copy(
                        aiState = if (e.requiresProvocation) EnemyAiState.PASSIVE_WORK else EnemyAiState.PATROL,
                        tranquilizedTimer = 0f,
                        nosferatuDartHits = 0,
                        dodgeFlashTimer = 0f,
                        isProvoked = if (e.requiresProvocation) false else e.isProvoked,
                        alertLevel = 0f,
                        reactionTimer = 0f,
                        headYaw = 0f,
                        witnessedHidingSpotId = null,
                        checkWardrobeTimer = 0f,
                        pathRecalcTimer = 0f,
                        hasSpottedScreamPlayed = false
                    )
                }
            }

            // Stunned after player shove resist
            if (e.stunnedTimer > 0f) {
                val remStun = (e.stunnedTimer - dt).coerceAtLeast(0f)
                return@map e.copy(
                    stunnedTimer = remStun,
                    dodgeFlashTimer = dodgeTimer,
                    alertLevel = (e.alertLevel - dt * 0.6f).coerceAtLeast(0.2f),
                    headYaw = e.headYaw * (1f - (dt * 6f).coerceAtMost(1f)),
                    aiState = if (remStun > 0f) EnemyAiState.STUNNED else EnemyAiState.INSPECTING,
                    inspectionTimer = if (remStun <= 0f) 2.6f else e.inspectionTimer
                )
            }

            val sameFloor = e.floor == player.floor
            val onSharedStair = !sameFloor && abs(e.floor - player.floor) == 1 &&
                ManorMap.isInSharedStairZone(e.floor, e.x, e.z, player.floor, player.x, player.z)
            val horizDist = hypot(player.x - e.x, player.z - e.z)
            val effectiveDist = when {
                sameFloor -> horizDist
                onSharedStair -> hypot(horizDist, abs(ManorMap.groundElevationAt(player.floor, player.x, player.z) - ManorMap.groundElevationAt(e.floor, e.x, e.z)))
                else -> horizDist + abs(e.floor - player.floor) * 10f
            }

            if (effectiveDist < nearestDist && !(e.requiresProvocation && !e.isProvoked)) {
                nearestDist = effectiveDist
                nearestType = e.type
            }

            val (patrolSpeed, chaseSpeed) = resolveEnemySpeeds(e.type, difficulty)
            val isCook = e.type == EnemyType.FAT_COOK
            val mineOnly = e.type == EnemyType.MINE_GIANT
            val outdoorOnly = e.outdoorZoneOnly || e.type == EnemyType.DEAF_DWARF
            val guestOnly = e.guestHouseOnly || e.type == EnemyType.GUEST_WORKER
            val frontGardenOnly = e.frontGardenOnly
            val manorOnly = e.manorOnly

            var isProvoked = e.isProvoked
            var aiState = e.aiState
            var targetFloor = e.targetFloor
            var targetX = e.targetX
            var targetZ = e.targetZ
            var lastSeenFloor = e.lastHeardNoiseFloor
            var lastSeenX = e.lastHeardNoiseX
            var lastSeenZ = e.lastHeardNoiseZ
            var memoryTimer = (e.chaseMemoryTimer - dt).coerceAtLeast(0f)
            var reactionTimer = e.reactionTimer
            var searchSweep = e.searchSweepPhase
            var alertLevel = e.alertLevel
            var headYaw = e.headYaw
            var alertCooldown = (e.alertCooldown - dt).coerceAtLeast(0f)
            var waypointIndex = e.waypointIndex
            var path = e.path
            var pathTimer = e.pathRecalcTimer - dt
            var inspectionVariant = e.inspectionVariant
            var inspectionTimer = (e.inspectionTimer - dt).coerceAtLeast(0f)
            var workActivityTimer = (e.workActivityTimer - dt).coerceAtLeast(0f)
            var witnessedHidingSpotId = if (player.isHiding) e.witnessedHidingSpotId else null
            var checkWardrobeTimer = (e.checkWardrobeTimer - dt).coerceAtLeast(0f)
            var hasSpottedScreamPlayed = e.hasSpottedScreamPlayed
            val graceActive = player.spawnGraceTimer > 0f

            // --- SPECIAL RULE: OLD MAD SCIENTIST (Passive conducting chemical reactions until provoked!) ---
            if (e.requiresProvocation && !isProvoked) {
                val playerInLab = ManorMap.isInLabZone(player.floor, player.x, player.z)
                val labNoiseTriggered = allNoises.any {
                    it.floor == 0 && it.inLabZone && it.loudness >= e.minNoiseThreshold
                }
                val closeIntrusion = !graceActive && sameFloor && playerInLab && !player.isHiding && !player.isCrouching && horizDist < 2.55f
                if (provokeScientistSignal || labNoiseTriggered || closeIntrusion) {
                    isProvoked = true
                    aiState = EnemyAiState.CHASE
                    targetFloor = player.floor
                    targetX = player.x
                    targetZ = player.z
                    lastSeenFloor = player.floor
                    lastSeenX = player.x
                    lastSeenZ = player.z
                    memoryTimer = 11.0f
                    reactionTimer = difficulty.reactionDelaySec
                    alertLevel = 1f
                    pathTimer = 0f
                    workActivityTimer = 0f
                    if (!hasSpottedScreamPlayed) {
                        spotSfx += EnemyType.MAD_SCIENTIST
                        hasSpottedScreamPlayed = true
                    }
                    spottedBy = EnemyType.MAD_SCIENTIST
                    alertCooldown = 4.5f
                }
            }

            // --- RELIABLE VISION CHECK (Includes Same-Floor & Shared Staircase A/B/C/D Sightlines!) ---
            var canSeePlayer = false
            if (!graceActive && !e.isBlind && (!e.requiresProvocation || isProvoked) && (sameFloor || onSharedStair) && !player.isHiding) {
                val (ptx, ptz) = ManorMap.worldToTile(player.x, player.z)
                val playerInAllowedZone = (!isCook || ManorMap.isInCookZone(player.floor, ptx, ptz)) &&
                    (!outdoorOnly || ManorMap.isInOutdoorTile(player.floor, ptx, ptz)) &&
                    (!guestOnly || ManorMap.isInGuestHouseTile(player.floor, ptx, ptz)) &&
                    (!frontGardenOnly || ManorMap.isInFrontGardenTile(player.floor, ptx, ptz)) &&
                    (!manorOnly || ManorMap.isInManorTile(player.floor, ptx, ptz))
                if (playerInAllowedZone) {
                    val effectiveSight = e.sightRange * sightMult *
                        (if (player.isCrouching) 0.78f else 1.0f) *
                        (if (player.flashlightOn) 1.20f else 0.92f)
                    if (horizDist <= effectiveSight) {
                        val angleToPlayer = atan2(player.x - e.x, player.z - e.z)
                        // Strict eye-direction vision cone: enemies ONLY see forward along their eye/head gaze,
                        // never behind their backs!
                        val lookYaw = normalizeAngle(e.yaw + e.headYaw)
                        val angleDiffEyes = abs(normalizeAngle(angleToPlayer - lookYaw))
                        val fovLimit = when {
                            aiState == EnemyAiState.CHASE -> 1.38f        // ~158 deg tunnel-locked chase cone
                            aiState == EnemyAiState.SUSPICIOUS ||
                                aiState == EnemyAiState.INVESTIGATE ||
                                aiState == EnemyAiState.INSPECTING -> 1.24f // ~142 deg alert scan cone
                            onSharedStair -> 1.32f
                            else -> 1.12f                                 // ~128 deg natural patrol cone
                        }
                        val tactileBump = !player.isCrouching && horizDist < 0.88f && sameFloor
                        val clearSight = if (sameFloor) {
                            hasReliableLineOfSight(e.floor, e.x, e.z, player.x, player.z, horizDist, doors, puzzle)
                        } else {
                            hasStairLineOfSight(e.floor, e.x, e.z, player.floor, player.x, player.z, doors, puzzle)
                        }
                        if ((angleDiffEyes <= fovLimit || tactileBump) && clearSight) {
                            canSeePlayer = true
                        }
                    }
                }
            }

            // --- HEARING CHECK (Wall-attenuated acoustics; Deaf Dwarf is 100% immune to ALL sounds!) ---
            var heardNoise: NoiseEvent? = null
            if (!e.isDeaf && (!e.requiresProvocation || isProvoked)) {
                var bestScore = -1f
                for (n in allNoises) {
                    if (n.loudness < e.minNoiseThreshold) continue
                    if (mineOnly) {
                        val (ntx, ntz) = ManorMap.worldToTile(n.x, n.z)
                        if (!ManorMap.isInMineTile(n.floor, ntx, ntz)) continue
                    }
                    if (isCook) {
                        val (ntx, ntz) = ManorMap.worldToTile(n.x, n.z)
                        if (!ManorMap.isInCookZone(n.floor, ntx, ntz)) continue
                    }
                    if (guestOnly) {
                        val (ntx, ntz) = ManorMap.worldToTile(n.x, n.z)
                        if (!ManorMap.isInGuestHouseTile(n.floor, ntx, ntz)) continue
                    }
                    if (frontGardenOnly) {
                        val (ntx, ntz) = ManorMap.worldToTile(n.x, n.z)
                        if (!ManorMap.isInFrontGardenTile(n.floor, ntx, ntz)) continue
                    }
                    if (manorOnly) {
                        val (ntx, ntz) = ManorMap.worldToTile(n.x, n.z)
                        if (!ManorMap.isInManorTile(n.floor, ntx, ntz)) continue
                    }
                    val floorGap = abs(n.floor - e.floor)
                    if (!e.canChangeFloors && floorGap > 0) continue
                    if (floorGap > 1) continue

                    val d = hypot(n.x - e.x, n.z - e.z) + floorGap * 7.5f
                    val wallCount = if (floorGap == 0) ManorMap.countWallsBetween(e.floor, e.x, e.z, n.x, n.z) else 1
                    var wallFactor = 1f
                    repeat(wallCount.coerceAtMost(5)) { wallFactor *= if (e.isBlind) 0.90f else 0.78f }
                    val maxHear = minOf(e.hearingRange * hearMult, n.radius * (if (e.isBlind) 1.55f else 1.0f)) * wallFactor
                    if (d <= maxHear) {
                        val decoyBonus = if (n.isDecoy) 6.5f else 0f
                        val score = n.loudness * 20f + decoyBonus - d
                        if (score > bestScore) {
                            bestScore = score
                            heardNoise = n
                        }
                    }
                }
            }

            // --- STATE TRANSITIONS ---
            if (canSeePlayer) {
                val closeSight = horizDist <= 5.6f || aiState == EnemyAiState.CHASE
                reactionTimer = if (closeSight) {
                    difficulty.reactionDelaySec
                } else {
                    (reactionTimer + dt).coerceAtMost(difficulty.reactionDelaySec)
                }

                // Velocity-predicted corner lead: if player is sprinting around a corner, remember 1.35m ahead along their trajectory!
                val pSpeed = hypot(playerVelX, playerVelZ)
                var predX = player.x
                var predZ = player.z
                if (pSpeed > 0.6f) {
                    val candPredX = player.x + (playerVelX / pSpeed) * 1.35f
                    val candPredZ = player.z + (playerVelZ / pSpeed) * 1.35f
                    val zoneOk = run {
                        val (ptx, ptz) = ManorMap.worldToTile(candPredX, candPredZ)
                        (!isCook || ManorMap.isInCookZone(player.floor, ptx, ptz)) &&
                            (!outdoorOnly || ManorMap.isInOutdoorTile(player.floor, ptx, ptz)) &&
                            (!guestOnly || ManorMap.isInGuestHouseTile(player.floor, ptx, ptz)) &&
                            (!frontGardenOnly || ManorMap.isInFrontGardenTile(player.floor, ptx, ptz)) &&
                            (!manorOnly || ManorMap.isInManorTile(player.floor, ptx, ptz))
                    }
                    if (zoneOk && ManorMap.isWalkable(player.floor, candPredX, candPredZ, 0.36f, doors, puzzle, ignoreUnlockedDoors = !mineOnly, isCrouching = false, isEnemy = true)) {
                        predX = candPredX
                        predZ = candPredZ
                    }
                }

                lastSeenFloor = player.floor
                lastSeenX = predX
                lastSeenZ = predZ
                targetFloor = player.floor
                targetX = player.x
                targetZ = player.z
                workActivityTimer = 0f

                if (reactionTimer >= difficulty.reactionDelaySec) {
                    if (aiState != EnemyAiState.CHASE) {
                        if (!hasSpottedScreamPlayed) {
                            spotSfx += e.type
                            hasSpottedScreamPlayed = true
                            alertCooldown = 4.0f
                        }
                        spottedBy = e.type
                        path = emptyList()
                        pathTimer = 0f
                    }
                    aiState = EnemyAiState.CHASE
                    memoryTimer = if (e.type == EnemyType.NOSFERATU) 14.0f else 10.5f
                } else {
                    aiState = EnemyAiState.SUSPICIOUS
                    memoryTimer = 3.2f
                }
            } else {
                reactionTimer = (reactionTimer - dt * 0.85f).coerceAtLeast(0f)

                // Alpha 2 Wardrobe Witness Intelligence:
                // If an enemy actively chasing or within clear sight witnesses the player duck into a wardrobe,
                // they remember THAT wardrobe, march straight up to it, and pull the player out!
                val newlyWitnessed = !graceActive && !e.isBlind && player.isHiding && sameFloor &&
                    (aiState == EnemyAiState.CHASE || aiState == EnemyAiState.SUSPICIOUS) &&
                    memoryTimer > 1.5f && horizDist < 11.5f &&
                    hasReliableLineOfSight(e.floor, e.x, e.z, player.x, player.z, horizDist, doors, puzzle)

                if (newlyWitnessed && player.hidingSpotId != null) {
                    witnessedHidingSpotId = player.hidingSpotId
                    checkWardrobeTimer = 6.0f
                }

                if (player.isHiding && witnessedHidingSpotId != null && witnessedHidingSpotId == player.hidingSpotId && sameFloor) {
                    aiState = EnemyAiState.INVESTIGATE
                    targetFloor = player.floor
                    targetX = player.x
                    targetZ = player.z
                    lastSeenFloor = player.floor
                    lastSeenX = player.x
                    lastSeenZ = player.z
                    memoryTimer = 5.5f
                    if (pathTimer > 0.25f) pathTimer = 0f
                } else if (heardNoise != null) {
                    val wasPassive = aiState == EnemyAiState.PATROL ||
                        aiState == EnemyAiState.PASSIVE_WORK ||
                        aiState == EnemyAiState.INSPECTING
                    workActivityTimer = 0f
                    if (e.isBlind) {
                        aiState = EnemyAiState.INVESTIGATE
                        targetFloor = heardNoise.floor
                        targetX = heardNoise.x
                        targetZ = heardNoise.z
                        memoryTimer = 9.0f
                        pathTimer = 0f
                        if (wasPassive && !hasSpottedScreamPlayed) {
                            spotSfx += e.type
                            hasSpottedScreamPlayed = true
                            alertCooldown = 3.5f
                        }
                    } else if (aiState == EnemyAiState.CHASE) {
                        // Track sprinting footsteps / slamming doors around corners during active chase!
                        if (heardNoise.loudness >= 0.42f) {
                            lastSeenFloor = heardNoise.floor
                            lastSeenX = heardNoise.x
                            lastSeenZ = heardNoise.z
                            targetFloor = heardNoise.floor
                            targetX = heardNoise.x
                            targetZ = heardNoise.z
                            memoryTimer = maxOf(memoryTimer, if (e.type == EnemyType.NOSFERATU) 9.5f else 7.2f)
                            if (pathTimer > 0.16f) pathTimer = 0f
                        }
                    } else {
                        aiState = EnemyAiState.INVESTIGATE
                        targetFloor = heardNoise.floor
                        targetX = heardNoise.x
                        targetZ = heardNoise.z
                        memoryTimer = 8.4f
                        pathTimer = 0f
                        if (wasPassive && alertCooldown <= 0f) {
                            alertSfx += e.type
                            alertCooldown = 4.0f
                        }
                    }
                } else if (aiState == EnemyAiState.CHASE) {
                    targetFloor = lastSeenFloor
                    targetX = lastSeenX
                    targetZ = lastSeenZ
                    val (ttx, ttz) = ManorMap.worldToTile(targetX, targetZ)
                    val zoneTargetOutside = (isCook && !ManorMap.isInCookZone(targetFloor, ttx, ttz)) ||
                        (outdoorOnly && !ManorMap.isInOutdoorTile(targetFloor, ttx, ttz)) ||
                        (guestOnly && !ManorMap.isInGuestHouseTile(targetFloor, ttx, ttz)) ||
                        (frontGardenOnly && !ManorMap.isInFrontGardenTile(targetFloor, ttx, ttz)) ||
                        (manorOnly && !ManorMap.isInManorTile(targetFloor, ttx, ttz))
                    if (zoneTargetOutside || memoryTimer <= 0f || (e.floor == lastSeenFloor && hypot(lastSeenX - e.x, lastSeenZ - e.z) < 0.65f)) {
                        aiState = EnemyAiState.INSPECTING
                        hasSpottedScreamPlayed = false
                        inspectionVariant = (inspectionVariant + 1) % 4
                        inspectionTimer = if (e.type == EnemyType.NOSFERATU) 4.4f else 3.8f
                        searchSweep = 0f
                    }
                } else if (aiState == EnemyAiState.SUSPICIOUS) {
                    if (memoryTimer <= 0f || (e.floor == targetFloor && hypot(targetX - e.x, targetZ - e.z) < 1.0f)) {
                        aiState = EnemyAiState.INSPECTING
                        hasSpottedScreamPlayed = false
                        inspectionVariant = (inspectionVariant + 1) % 4
                        inspectionTimer = 3.0f
                        searchSweep = 0f
                    }
                } else if (aiState == EnemyAiState.INVESTIGATE) {
                    if (memoryTimer <= 0f || (e.floor == targetFloor && hypot(targetX - e.x, targetZ - e.z) < 0.95f)) {
                        // Reached the heard sound -> stop & inspect right, left, and behind!
                        aiState = EnemyAiState.INSPECTING
                        hasSpottedScreamPlayed = false
                        inspectionVariant = (inspectionVariant + 1) % 4
                        inspectionTimer = if (e.type == EnemyType.NOSFERATU) 4.0f else 3.4f
                        searchSweep = 0f
                    }
                } else if (aiState == EnemyAiState.INSPECTING || aiState == EnemyAiState.SEARCH) {
                    // Always exit inspection promptly when inspectionTimer elapses — never freeze waiting for memoryTimer!
                    if (inspectionTimer <= 0f) {
                        hasSpottedScreamPlayed = false
                        memoryTimer = 0f
                        if (e.requiresProvocation) {
                            isProvoked = false
                            aiState = EnemyAiState.PASSIVE_WORK
                        } else {
                            aiState = EnemyAiState.PATROL
                        }
                        if (e.waypoints.isNotEmpty()) {
                            val curWp = e.waypoints[waypointIndex % e.waypoints.size]
                            val (cwx, cwz) = ManorMap.tileCenter(curWp.tx, curWp.tz)
                            if (e.floor == curWp.floor && hypot(cwx - e.x, cwz - e.z) < 1.35f) {
                                waypointIndex = (waypointIndex + 1) % e.waypoints.size
                            }
                        }
                        path = emptyList()
                        pathTimer = 0f
                    }
                } else {
                    hasSpottedScreamPlayed = false
                }
            }

            if (aiState == EnemyAiState.CHASE || (e.isBlind && aiState == EnemyAiState.INVESTIGATE)) {
                anyChasing = true
                if (e.type == EnemyType.NOSFERATU) nosferatuChasing = true
            }

            val desiredAlert = when (aiState) {
                EnemyAiState.CHASE -> 1.0f
                EnemyAiState.SUSPICIOUS, EnemyAiState.INVESTIGATE -> 0.68f
                EnemyAiState.INSPECTING, EnemyAiState.SEARCH -> 0.48f
                else -> 0.0f
            }
            alertLevel += (desiredAlert - alertLevel) * (dt * 4.5f).coerceAtMost(1f)

            // --- TARGET SELECTION FOR PATROL / PASSIVE_WORK ---
            var shouldPauseAtWorkstation = false
            var workstationYaw = e.yaw
            if (aiState == EnemyAiState.PATROL || aiState == EnemyAiState.PASSIVE_WORK) {
                if (workActivityTimer > 0f) {
                    shouldPauseAtWorkstation = true
                    workstationYaw = when (e.type) {
                        EnemyType.FAT_COOK -> 0f // Face South toward kitchen butcher table (3,13)
                        EnemyType.MAD_SCIENTIST -> PI.toFloat()    // Face North toward chemical apparatus (18,3)
                        else -> e.yaw
                    }
                } else {
                    if (isCook && aiState == EnemyAiState.PASSIVE_WORK) {
                        aiState = EnemyAiState.PATROL
                    }
                    val wp = e.waypoints.getOrNull(waypointIndex % e.waypoints.size.coerceAtLeast(1))
                    if (wp != null) {
                        val (wx, wz) = ManorMap.tileCenter(wp.tx, wp.tz)
                        targetFloor = wp.floor
                        targetX = wx
                        targetZ = wz
                        if (e.floor == wp.floor && hypot(wx - e.x, wz - e.z) < 0.95f) {
                            val prevWp = wp
                            waypointIndex = (waypointIndex + 1) % e.waypoints.size
                            val nextWp = e.waypoints[waypointIndex]
                            val (nwx, nwz) = ManorMap.tileCenter(nextWp.tx, nextWp.tz)
                            targetFloor = nextWp.floor
                            targetX = nwx
                            targetZ = nwz
                            pathTimer = 0f

                            // Role-specific workstation pauses & varied patrol inspections!
                            when {
                                isCook && prevWp.tx == 3 && prevWp.tz == 12 && e.animPhase > 0.2f -> {
                                    aiState = EnemyAiState.PASSIVE_WORK
                                    workActivityTimer = 5.5f
                                    shouldPauseAtWorkstation = true
                                    workstationYaw = 0f
                                }
                                e.type == EnemyType.MAD_SCIENTIST && !isProvoked && (prevWp.tx == 18 || prevWp.tx == 16) -> {
                                    aiState = EnemyAiState.PASSIVE_WORK
                                    workActivityTimer = 5.8f
                                    shouldPauseAtWorkstation = true
                                    workstationYaw = PI.toFloat()
                                }
                                e.type == EnemyType.NOSFERATU && (waypointIndex % 2 == 0) -> {
                                    aiState = EnemyAiState.INSPECTING
                                    inspectionVariant = (inspectionVariant + 1) % 4
                                    inspectionTimer = 3.4f
                                    searchSweep = 0f
                                }
                                !isCook && e.type != EnemyType.MAD_SCIENTIST && (waypointIndex % 3 == 0) -> {
                                    aiState = EnemyAiState.INSPECTING
                                    inspectionVariant = (inspectionVariant + 1) % 4
                                    inspectionTimer = 2.8f
                                    searchSweep = 0f
                                }
                            }
                        }
                    }
                }
            }

            // --- COLLIDER-AWARE 2x SUB-TILE PATHFINDING (Routes cleanly AROUND tables, desks, railings & furniture!) ---
            if (!shouldPauseAtWorkstation && aiState != EnemyAiState.INSPECTING && aiState != EnemyAiState.SEARCH) {
                val needsCrossFloorPath = e.floor != targetFloor && path.none { it.floor == targetFloor }
                if (pathTimer <= 0f || path.isEmpty() || needsCrossFloorPath) {
                    path = GridPathfinder.findSubGridPath(
                        startFloor = e.floor, startWorldX = e.x, startWorldZ = e.z,
                        goalFloor = targetFloor, goalWorldX = targetX, goalWorldZ = targetZ,
                        doors = doors, puzzle = puzzle,
                        canChangeFloors = e.canChangeFloors,
                        canOpenUnlockedDoors = !mineOnly && !outdoorOnly && !frontGardenOnly,
                        mineZoneOnly = mineOnly,
                        cookZoneOnly = isCook,
                        outdoorZoneOnly = outdoorOnly,
                        guestHouseOnly = guestOnly,
                        frontGardenOnly = frontGardenOnly,
                        manorOnly = manorOnly
                    )
                    pathTimer = if (aiState == EnemyAiState.CHASE) 0.28f else 0.65f
                }
            }

            val moveSpeed = when (aiState) {
                EnemyAiState.CHASE -> chaseSpeed
                EnemyAiState.SUSPICIOUS -> patrolSpeed * 0.78f
                EnemyAiState.INVESTIGATE -> if (e.isBlind) chaseSpeed * 0.96f else minOf(chaseSpeed * 0.90f, patrolSpeed * 1.24f)
                EnemyAiState.SEARCH, EnemyAiState.INSPECTING -> 0f
                EnemyAiState.PASSIVE_WORK -> patrolSpeed * 0.76f
                else -> patrolSpeed
            }

            var newFloor = e.floor
            var newX = e.x
            var newZ = e.z
            var newYaw = e.yaw
            var walkPhase = e.animPhase
            var stuckTimer = e.stuckTimer

            if (aiState == EnemyAiState.INSPECTING || aiState == EnemyAiState.SEARCH) {
                // Multi-variant Inspection Choreography: Look Right -> Look Left -> Look Behind Over Shoulder!
                searchSweep += dt
                val totalDur = if (e.type == EnemyType.NOSFERATU) 3.6f else 3.1f
                val progress = (searchSweep / totalDur).coerceIn(0f, 1f)
                when (inspectionVariant % 4) {
                    0 -> {
                        // Look Right -> Look Left -> Twist to Check Behind Right Shoulder -> Back Forward
                        val targetHead = when {
                            progress < 0.28f -> 0.88f
                            progress < 0.56f -> -0.88f
                            progress < 0.85f -> 0.95f
                            else -> 0f
                        }
                        val yawRate = when {
                            progress < 0.28f -> 0.55f
                            progress < 0.56f -> -0.75f
                            progress < 0.78f -> 2.15f   // Turn to check behind!
                            progress < 0.92f -> -1.95f  // Turn back
                            else -> 0f
                        }
                        newYaw = normalizeAngle(newYaw + yawRate * dt)
                        headYaw += (targetHead - headYaw) * (dt * 7.5f).coerceAtMost(1f)
                    }
                    1 -> {
                        // Look Left -> Look Right -> Sharp Over-Left-Shoulder Behind Check
                        val targetHead = when {
                            progress < 0.28f -> -0.90f
                            progress < 0.56f -> 0.90f
                            progress < 0.86f -> -0.95f
                            else -> 0f
                        }
                        val yawRate = when {
                            progress < 0.28f -> -0.55f
                            progress < 0.56f -> 0.75f
                            progress < 0.78f -> -2.20f
                            progress < 0.92f -> 2.00f
                            else -> 0f
                        }
                        newYaw = normalizeAngle(newYaw + yawRate * dt)
                        headYaw += (targetHead - headYaw) * (dt * 7.5f).coerceAtMost(1f)
                    }
                    2 -> {
                        // Stalker Crouch-Sniff & 360-degree Slow Predatory Sweep
                        newYaw = normalizeAngle(newYaw + dt * 1.45f)
                        headYaw = sin(searchSweep * 3.4f) * 0.78f
                    }
                    else -> {
                        // Rapid Double-Take Right/Left + Sudden Snap Look Behind
                        val targetHead = when {
                            progress < 0.22f -> 0.82f
                            progress < 0.44f -> -0.82f
                            progress < 0.72f -> 0.92f
                            else -> 0f
                        }
                        val yawRate = if (progress in 0.44f..0.72f) 2.6f else if (progress > 0.72f) -2.2f else 0f
                        newYaw = normalizeAngle(newYaw + yawRate * dt)
                        headYaw += (targetHead - headYaw) * (dt * 9.0f).coerceAtMost(1f)
                    }
                }
            } else if (shouldPauseAtWorkstation) {
                // Active Cook Chopping at Kitchen Table OR Scientist Mixing Chemical Reactions at Lab Bench
                newYaw = lerpAngle(newYaw, workstationYaw, (dt * 5.0f).coerceAtMost(1f))
                headYaw = sin(workActivityTimer * 2.2f) * 0.22f
            } else {
                val directLosChase = aiState == EnemyAiState.CHASE && canSeePlayer && sameFloor &&
                    hasReliableLineOfSight(e.floor, newX, newZ, player.x, player.z, horizDist, doors, puzzle)
                val nextNode: FloorWaypoint? = if (directLosChase) null else path.firstOrNull()
                val steerX: Float
                val steerZ: Float
                if (directLosChase) {
                    steerX = player.x
                    steerZ = player.z
                } else if (nextNode != null) {
                    val (nx, nz) = ManorMap.subCellCenter(nextNode.tx, nextNode.tz)
                    if (nextNode.floor != newFloor) {
                        val dPortal = hypot(nx - newX, nz - newZ)
                        if (dPortal <= 1.25f) {
                            // Cross cleanly once physically at the staircase portal landing (no jarring teleports!)
                            newFloor = nextNode.floor
                            path = path.drop(1)
                            val follow = path.firstOrNull()
                            if (follow != null && follow.floor == newFloor) {
                                val (fx2, fz2) = ManorMap.subCellCenter(follow.tx, follow.tz)
                                steerX = fx2; steerZ = fz2
                            } else {
                                steerX = nx; steerZ = nz
                            }
                        } else {
                            steerX = nx
                            steerZ = nz
                        }
                    } else {
                        steerX = nx
                        steerZ = nz
                    }
                } else if (e.floor == targetFloor) {
                    steerX = targetX
                    steerZ = targetZ
                } else {
                    steerX = newX
                    steerZ = newZ
                }

                // Soft enemy-to-enemy separation (ignoring knocked-out enemies on floor)
                var sepX = 0f
                var sepZ = 0f
                for (other in enemies) {
                    if (other.id == e.id || other.floor != newFloor || other.aiState == EnemyAiState.TRANQUILIZED) continue
                    val ox = newX - other.x
                    val oz = newZ - other.z
                    val od = hypot(ox, oz)
                    if (od > 0.001f && od < 1.12f) {
                        val push = (1.12f - od) / 1.12f
                        sepX += (ox / od) * push * 0.85f
                        sepZ += (oz / od) * push * 0.85f
                    }
                }

                val rawDx = steerX - newX
                val rawDz = steerZ - newZ
                val rawDist = hypot(rawDx, rawDz)
                val dx = if (rawDist > 0.08f) (rawDx / rawDist) + sepX else sepX
                val dz = if (rawDist > 0.08f) (rawDz / rawDist) + sepZ else sepZ
                val dirMag = hypot(dx, dz)

                if (rawDist > 0.08f && dirMag > 0.01f) {
                    val stepDist = (moveSpeed * dt).coerceAtMost(rawDist)
                    val candX = newX + (dx / dirMag) * stepDist
                    val candZ = newZ + (dz / dirMag) * stepDist
                    val radius = if (mineOnly) 0.44f else 0.36f
                    val ignoreUnlocked = !mineOnly && e.type != EnemyType.MAZE_SPIDER

                    // Auto-open unlocked closed doors along enemy's path
                    if (!mineOnly && !outdoorOnly && e.type != EnemyType.MAZE_SPIDER) {
                        val (ctx, ctz) = ManorMap.worldToTile(candX, candZ)
                        val doorAhead = doors.firstOrNull {
                            it.floor == newFloor &&
                                (abs(it.gridX - ctx) <= 1 && abs(it.gridZ - ctz) <= 1) &&
                                !it.isLocked && !it.isMetalBarred && !it.isMountainGate &&
                                !it.isBetaLocked && !it.isMazePortal && !it.isGenieEscapeDoor &&
                                !it.isForestExitGate && !it.isOpen
                        }
                        if (doorAhead != null) {
                            val (dcx, dcz) = ManorMap.tileCenter(doorAhead.gridX, doorAhead.gridZ)
                            if (hypot(dcx - newX, dcz - newZ) < 1.55f) {
                                // Fat Cook stays in Kitchen/Dining; Worker patrols Detached Horse Stable & front porch; Nosferatu roams Floors 1 & 2 AND exits to Garden!
                                val cookAllowed = !isCook || ManorMap.isInCookZone(newFloor, doorAhead.gridX, doorAhead.gridZ)
                                val workerAllowed = !guestOnly || (doorAhead.id != DoorId.ANNEX_FRONT_DOOR &&
                                    doorAhead.id != DoorId.GUESTHOUSE_FRONT_DOOR &&
                                    ManorMap.isInGuestHouseTile(newFloor, doorAhead.gridX, doorAhead.gridZ))
                                val nosfAllowed = !manorOnly || ManorMap.isInManorTile(newFloor, doorAhead.gridX, doorAhead.gridZ)
                                val skelAllowed = !frontGardenOnly || ManorMap.isInFrontGardenTile(newFloor, doorAhead.gridX, doorAhead.gridZ)
                                if (cookAllowed && workerAllowed && nosfAllowed && skelAllowed && !doorAhead.isElectricFence) {
                                    doorsOpened += doorAhead.id
                                }
                            }
                        }
                    }

                    fun isAllowedStep(fx: Float, fz: Float): Boolean {
                        if (isCook) {
                            val (tx, tz) = ManorMap.worldToTile(fx, fz)
                            if (!ManorMap.isInCookZone(newFloor, tx, tz)) return false
                        }
                        if (mineOnly) {
                            val (tx, tz) = ManorMap.worldToTile(fx, fz)
                            if (!ManorMap.isInMineTile(newFloor, tx, tz)) return false
                        }
                        if (outdoorOnly) {
                            val (tx, tz) = ManorMap.worldToTile(fx, fz)
                            if (!ManorMap.isInOutdoorTile(newFloor, tx, tz)) return false
                        }
                        if (guestOnly) {
                            val (tx, tz) = ManorMap.worldToTile(fx, fz)
                            if (!ManorMap.isInGuestHouseTile(newFloor, tx, tz)) return false
                        }
                        if (frontGardenOnly) {
                            val (tx, tz) = ManorMap.worldToTile(fx, fz)
                            if (!ManorMap.isInFrontGardenTile(newFloor, tx, tz)) return false
                        }
                        if (manorOnly) {
                            val (tx, tz) = ManorMap.worldToTile(fx, fz)
                            if (!ManorMap.isInManorTile(newFloor, tx, tz)) return false
                        }
                        return ManorMap.isWalkable(
                            newFloor, fx, fz, radius, doors, puzzle,
                            ignoreUnlockedDoors = ignoreUnlocked,
                            isCrouching = false,
                            isEnemy = true
                        )
                    }

                    // Iterative Circle-vs-Tile+AABB collision sliding first, then angular fallback
                    val (slidX, slidZ) = ManorMap.moveWithSlide(
                        newFloor, newX, newZ, candX, candZ, radius, doors, puzzle,
                        ignoreUnlockedDoors = ignoreUnlocked,
                        isCrouching = false,
                        isEnemy = true
                    )
                    var moved = false
                    if (hypot(slidX - newX, slidZ - newZ) > 0.004f && isAllowedStep(slidX, slidZ)) {
                        newX = slidX; newZ = slidZ; moved = true
                    } else {
                        val ux = dx / dirMag
                        val uz = dz / dirMag
                        val slideAngles = floatArrayOf(0.785f, -0.785f, 1.31f, -1.31f)
                        for (ang in slideAngles) {
                            val ca = cos(ang)
                            val sa = sin(ang)
                            val rx = ux * ca - uz * sa
                            val rz = ux * sa + uz * ca
                            val sx = newX + rx * stepDist
                            val sz = newZ + rz * stepDist
                            if (isAllowedStep(sx, sz)) {
                                newX = sx
                                newZ = sz
                                moved = true
                                break
                            }
                        }
                    }

                    if (moved && hypot(newX - e.x, newZ - e.z) > 0.008f) {
                        stuckTimer = 0f
                        if (e.canChangeFloors) {
                            newFloor = ManorMap.resolveFloorTransition(newFloor, newX, newZ)
                        }
                        val desiredYaw = atan2(rawDx, rawDz)
                        val turnRate = if (aiState == EnemyAiState.CHASE) 12.5f else 9.0f
                        newYaw = lerpAngle(newYaw, desiredYaw, (dt * turnRate).coerceAtMost(1f))
                        val prevHalf = (walkPhase / PI.toFloat()).toInt()
                        walkPhase += stepDist * (if (mineOnly) 2.2f else 3.1f)
                        val curHalf = (walkPhase / PI.toFloat()).toInt()
                        if (curHalf != prevHalf && (sameFloor || onSharedStair) && horizDist < 18f) {
                            val vol = (1f - horizDist / 18f).coerceIn(0.08f, 0.85f)
                            stepSfx += e.type to vol
                        }
                    } else {
                        stuckTimer += dt
                        if (stuckTimer > 0.18f) {
                            pathTimer = 0f
                            val (scx, scz) = ManorMap.worldToSubCell(newX, newZ)
                            val (cx, cz) = ManorMap.subCellCenter(scx, scz)
                            val nX = newX + (cx - newX) * (dt * 4.5f).coerceAtMost(1f)
                            val nZ = newZ + (cz - newZ) * (dt * 4.5f).coerceAtMost(1f)
                            if (isAllowedStep(nX, nZ)) {
                                newX = nX; newZ = nZ
                            }
                        }
                        if (stuckTimer > 0.45f) {
                            // Never freeze in place: skip blocked waypoint and actively reroute!
                            pathTimer = 0f
                            stuckTimer = 0f
                            path = emptyList()
                            if (e.waypoints.isNotEmpty()) {
                                waypointIndex = (waypointIndex + 1) % e.waypoints.size
                            }
                            if (aiState == EnemyAiState.PATROL || aiState == EnemyAiState.INVESTIGATE) {
                                aiState = EnemyAiState.PATROL
                            }
                        }
                    }
                } else if (aiState == EnemyAiState.PATROL && e.waypoints.isNotEmpty()) {
                    // Advance waypoint if already standing on top of it so patrol never stalls
                    stuckTimer += dt
                    if (stuckTimer > 0.35f) {
                        stuckTimer = 0f
                        waypointIndex = (waypointIndex + 1) % e.waypoints.size
                        path = emptyList()
                        pathTimer = 0f
                    }
                }

                // Drive realistic head gaze directly from AI state so rendered 3D eyes match the AI FOV cone 1:1
                val targetHeadYaw = when {
                    canSeePlayer || aiState == EnemyAiState.SUSPICIOUS ->
                        normalizeAngle(atan2(player.x - newX, player.z - newZ) - newYaw).coerceIn(-0.72f, 0.72f)
                    aiState == EnemyAiState.PATROL ->
                        sin(walkPhase * 0.45f) * 0.30f
                    aiState == EnemyAiState.INVESTIGATE ->
                        sin(walkPhase * 0.72f) * 0.42f
                    else -> 0f
                }
                headYaw += (targetHeadYaw - headYaw) * (dt * 6.8f).coerceAtMost(1f)

                if (nextNode != null && nextNode.floor == newFloor) {
                    val (nx, nz) = ManorMap.subCellCenter(nextNode.tx, nextNode.tz)
                    if (hypot(nx - newX, nz - newZ) < 0.42f) {
                        path = path.drop(1)
                    }
                }
            }

            // --- AMBIENT CHARACTER VOICES & WORKSTATION SOUNDS (distance-attenuated) ---
            if ((sameFloor || onSharedStair) && horizDist < 17.5f) {
                val voiceVol = (1f - horizDist / 17.5f).coerceIn(0.10f, 0.85f)
                when {
                    shouldPauseAtWorkstation && e.type == EnemyType.FAT_COOK -> {
                        val prevBeat = (e.workActivityTimer / 0.82f).toInt()
                        val curBeat = (workActivityTimer / 0.82f).toInt()
                        if (curBeat != prevBeat) ambientVoiceSfx += EnemyType.FAT_COOK to voiceVol
                    }
                    shouldPauseAtWorkstation && e.type == EnemyType.MAD_SCIENTIST -> {
                        val prevBeat = (e.workActivityTimer / 2.2f).toInt()
                        val curBeat = (workActivityTimer / 2.2f).toInt()
                        if (curBeat != prevBeat) ambientVoiceSfx += EnemyType.MAD_SCIENTIST to voiceVol
                    }
                    aiState == EnemyAiState.INSPECTING && searchSweep < dt * 2.5f -> {
                        // Emit eerie signature voice cue when stopping to inspect!
                        ambientVoiceSfx += e.type to (voiceVol * 0.92f)
                    }
                }
            }

            // --- CATCH / GRAB CHECK (including shared staircases & pulling player out of a WITNESSED wardrobe!) ---
            val sameOrStairCatchFloor = newFloor == player.floor ||
                (abs(newFloor - player.floor) == 1 &&
                    ManorMap.isInSharedStairZone(newFloor, newX, newZ, player.floor, player.x, player.z) &&
                    abs(ManorMap.groundElevationAt(newFloor, newX, newZ) - ManorMap.groundElevationAt(player.floor, player.x, player.z)) < 1.35f)
            val postDist = if (sameOrStairCatchFloor) hypot(player.x - newX, player.z - newZ) else 99f
            val wardrobePullOut = player.isHiding && witnessedHidingSpotId != null &&
                witnessedHidingSpotId == player.hidingSpotId && postDist < 1.70f
            val canCatch = !graceActive && (!e.requiresProvocation || isProvoked) &&
                ((!player.isHiding && postDist < e.catchRadius) || wardrobePullOut)
            if (canCatch) {
                caughtBy = e.type
            }

            e.copy(
                floor = newFloor,
                x = newX,
                z = newZ,
                yaw = newYaw,
                aiState = aiState,
                isProvoked = isProvoked,
                targetFloor = targetFloor,
                targetX = targetX,
                targetZ = targetZ,
                lastHeardNoiseFloor = lastSeenFloor,
                lastHeardNoiseX = lastSeenX,
                lastHeardNoiseZ = lastSeenZ,
                reactionTimer = reactionTimer,
                searchSweepPhase = searchSweep,
                headYaw = headYaw,
                alertLevel = alertLevel,
                chaseMemoryTimer = memoryTimer,
                alertCooldown = alertCooldown,
                waypointIndex = waypointIndex,
                path = path,
                pathRecalcTimer = pathTimer,
                animPhase = walkPhase,
                stuckTimer = stuckTimer,
                dodgeFlashTimer = dodgeTimer,
                inspectionVariant = inspectionVariant,
                inspectionTimer = inspectionTimer,
                workActivityTimer = workActivityTimer,
                witnessedHidingSpotId = witnessedHidingSpotId,
                checkWardrobeTimer = checkWardrobeTimer,
                hasSpottedScreamPlayed = hasSpottedScreamPlayed
            )
        }

        return AiTickResult(
            enemies = updatedEnemies,
            batSwarms = updatedBats,
            nearestThreatDistance = nearestDist,
            nearestThreatType = nearestType,
            anyEnemyChasing = anyChasing,
            nosferatuChasing = nosferatuChasing,
            spottedByEnemy = spottedBy,
            caughtByEnemy = caughtBy,
            doorsOpenedByEnemies = doorsOpened.distinct(),
            alertSfxEnemies = alertSfx,
            stepSfxEnemies = stepSfx,
            ambientVoiceSfxEnemies = ambientVoiceSfx,
            batAmbushTriggered = batAmbushTriggered,
            emittedBatNoises = emittedBatNoises,
            ghostDamageHit = ghostDamageHit,
            spotSfxEnemies = spotSfx
        )
    }

    /**
     * Multi-ray close-range line-of-sight check so doorway edges never blind an adjacent enemy
     * while solid walls and closed doors still strictly block vision.
     */
    private fun hasReliableLineOfSight(
        floor: Int,
        ex: Float,
        ez: Float,
        px: Float,
        pz: Float,
        dist: Float,
        doors: List<DoorState>,
        puzzle: PuzzleProgress
    ): Boolean {
        if (ManorMap.hasLineOfSight(floor, ex, ez, px, pz, doors, puzzle)) return true
        if (dist > 6.0f) return false
        // Slight shoulder offset rays prevent narrow doorway frames from blinding an enemy looking straight inside
        val perpX = -(pz - ez) / dist.coerceAtLeast(0.01f) * 0.24f
        val perpZ = (px - ex) / dist.coerceAtLeast(0.01f) * 0.24f
        return ManorMap.hasLineOfSight(floor, ex + perpX, ez + perpZ, px, pz, doors, puzzle) ||
            ManorMap.hasLineOfSight(floor, ex - perpX, ez - perpZ, px, pz, doors, puzzle)
    }

    /**
     * Cross-floor stairwell sightline check: succeeds when the vertical elevation difference between the
     * enemy and player lies within open stairwell headroom (<= 4.35m) and every segment sample is open
     * (walkable or stairwell tile, not solid masonry on both floors or a closed opaque door).
     */
    private fun hasStairLineOfSight(
        eFloor: Int,
        ex: Float,
        ez: Float,
        pFloor: Int,
        px: Float,
        pz: Float,
        doors: List<DoorState>,
        puzzle: PuzzleProgress
    ): Boolean {
        val eY = ManorMap.groundElevationAt(eFloor, ex, ez)
        val pY = ManorMap.groundElevationAt(pFloor, px, pz)
        if (abs(pY - eY) > 4.35f) return false
        val dist = hypot(px - ex, pz - ez)
        if (dist < 0.25f) return true
        val steps = (dist / 0.40f).toInt().coerceIn(2, 32)

        fun isFloorTransparent(f: Int, tx: Int, tz: Int): Boolean {
            val ch = ManorMap.tileAt(f, tx, tz)
            if (ManorMap.isSolidStaticTile(ch)) return false
            if (ch == 'W' && !puzzle.mineWallBreached) return false
            if (ch == 'D') {
                val door = doors.firstOrNull { it.floor == f && it.gridX == tx && it.gridZ == tz }
                if (door != null && !door.isIronBars && door.openProgress < 0.45f) return false
            }
            return true
        }

        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val (tx, tz) = ManorMap.worldToTile(ex + (px - ex) * t, ez + (pz - ez) * t)
            if (!isFloorTransparent(eFloor, tx, tz) && !isFloorTransparent(pFloor, tx, tz)) {
                return false
            }
        }
        return true
    }

    private fun normalizeAngle(a: Float): Float {
        var r = a
        val twoPi = (2.0 * PI).toFloat()
        while (r > PI.toFloat()) r -= twoPi
        while (r < -PI.toFloat()) r += twoPi
        return r
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        val diff = normalizeAngle(b - a)
        return normalizeAngle(a + diff * t)
    }
}
