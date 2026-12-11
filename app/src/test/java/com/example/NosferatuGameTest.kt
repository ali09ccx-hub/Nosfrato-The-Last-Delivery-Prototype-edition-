package com.example

import com.example.game.ai.EnemyAiEngine
import com.example.game.ai.GridPathfinder
import com.example.game.model.DoorId
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyType
import com.example.game.model.NoiseEvent
import com.example.game.model.PlayerState
import com.example.game.model.PuzzleProgress
import com.example.game.world.EscapeRouteRegistry
import com.example.game.world.EscapeRouteType
import com.example.game.world.ManorMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.ArrayDeque

class NosferatuGameTest {

    @Test
    fun `map grid dimensions are exact and consistent`() {
        assertEquals(ManorMap.MAP_HEIGHT, ManorMap.GRID.size)
        ManorMap.GRID.forEachIndexed { idx, row ->
            assertEquals("Row $idx length mismatch", ManorMap.MAP_WIDTH, row.length)
        }
    }

    @Test
    fun `all rooms items furniture and both escape exits are reachable from starting cell`() {
        val doorsUnlocked = ManorMap.initialDoors().map { it.copy(isLocked = false, isOpen = true, openProgress = 1f) }
        val visited = mutableSetOf<Pair<Int, Int>>()
        val queue = ArrayDeque<Pair<Int, Int>>()
        val start = 3 to 20
        queue.add(start)
        visited.add(start)

        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        while (queue.isNotEmpty()) {
            val (tx, tz) = queue.removeFirst()
            for ((dx, dz) in dirs) {
                val nx = tx + dx
                val nz = tz + dz
                if (nx in 0 until ManorMap.MAP_WIDTH && nz in 0 until ManorMap.MAP_HEIGHT && (nx to nz) !in visited) {
                    val ch = ManorMap.tileAt(nx, nz)
                    if (!ManorMap.isSolidStaticTile(ch)) {
                        visited.add(nx to nz)
                        queue.add(nx to nz)
                    }
                }
            }
        }

        // Verify all collectible items (both open and inside furniture) are on reachable tiles
        for (item in ManorMap.initialWorldItems()) {
            val tile = ManorMap.worldToTile(item.worldX, item.worldZ)
            assertTrue("Item ${item.uid} at $tile must be reachable", tile in visited)
        }
        // Verify all enemy spawns and waypoints are walkable and reachable
        for (enemy in ManorMap.initialEnemies()) {
            assertTrue("${enemy.id} spawn must be walkable", ManorMap.isWalkable(enemy.x, enemy.z, 0.4f, doorsUnlocked))
            for (wp in enemy.waypoints) {
                val tile = ManorMap.worldToTile(wp.first, wp.second)
                assertTrue("${enemy.id} waypoint $tile must be reachable", tile in visited)
            }
        }
        // Verify Back Escape Gate exit tile (10, 0) & Underground Train Console tile (7, 25) are reachable
        assertTrue("Back escape exit (10,0) must be reachable", (10 to 0) in visited)
        val trainTile = ManorMap.worldToTile(ManorMap.TRAIN_CONSOLE_POS.first, ManorMap.TRAIN_CONSOLE_POS.second)
        assertTrue("Underground train console at $trainTile must be reachable", trainTile in visited)
    }

    @Test
    fun `line of sight is blocked by closed cell door and walls`() {
        val doors = ManorMap.initialDoors()
        val (inCellX, inCellZ) = ManorMap.tileCenter(4, 19)
        val (corridorX, corridorZ) = ManorMap.tileCenter(4, 15)
        assertFalse(ManorMap.hasLineOfSight(corridorX, corridorZ, inCellX, inCellZ, doors))

        val openDoors = doors.map {
            if (it.id == DoorId.CELL_DOOR) it.copy(isLocked = false, isOpen = true, openProgress = 1f) else it
        }
        assertTrue(ManorMap.hasLineOfSight(corridorX, corridorZ, inCellX, inCellZ, openDoors))
    }

    @Test
    fun `skeleton is distracted by decoy noise and shoved when player has resistance stamina`() {
        val doors = ManorMap.initialDoors()
        val enemies = ManorMap.initialEnemies()
        val bats = ManorMap.initialBatSwarms()
        val (px, pz) = ManorMap.tileCenter(3, 20)
        val player = PlayerState(x = px, y = 1.62f, z = pz, yaw = 0f, pitch = 0f, stamina = 80f)

        val sk = enemies.first { it.type == EnemyType.SKELETON }
        val decoy = NoiseEvent(sk.x + 2.0f, sk.z, radius = 12f, isDecoy = true)

        val res = EnemyAiEngine.stepEnemies(
            dt = 0.05f,
            enemies = enemies,
            bats = bats,
            player = player,
            doors = doors,
            noises = listOf(decoy),
            hidingSpots = ManorMap.initialHidingSpots()
        )
        val updatedSk = res.enemies.first { it.id == sk.id }
        assertEquals(EnemyAiState.INVESTIGATE, updatedSk.aiState)
        assertTrue(updatedSk.distractedTimer > 0f)

        // Close-range contact with Skeleton while stamina >= 40 triggers shove & stun instead of capture
        val closePlayer = player.copy(x = sk.x + 0.3f, z = sk.z)
        val shoveRes = EnemyAiEngine.stepEnemies(
            dt = 0.05f,
            enemies = listOf(sk),
            bats = emptyList(),
            player = closePlayer,
            doors = doors,
            noises = emptyList(),
            hidingSpots = ManorMap.initialHidingSpots()
        )
        assertNull(shoveRes.caughtBy)
        assertNotNull(shoveRes.shovedEnemyId)
        val stunnedSk = shoveRes.enemies.first()
        assertEquals(EnemyAiState.STUNNED, stunnedSk.aiState)
        assertTrue(stunnedSk.stunTimer > 1f)
    }

    @Test
    fun `both escape endings back gate and underground train are completable`() {
        val backGate = EscapeRouteRegistry.activeEscapeRoute()
        assertEquals(EscapeRouteType.BACK_GATE, backGate.routeType)
        assertFalse(backGate.isReadyToEscape(PuzzleProgress()))

        val completeBackGate = PuzzleProgress(
            cellUnlocked = true,
            storageUnlocked = true,
            panelCoverRemoved = true,
            powerRestored = true,
            wiresCut = true,
            leverInstalled = true,
            backGateUnlocked = true
        )
        assertTrue(backGate.isReadyToEscape(completeBackGate))

        val trainRoute = EscapeRouteRegistry.trainEscapeRoute()
        assertTrue(trainRoute.routeType.isImplementedInCurrentVersion)
        assertFalse(trainRoute.isReadyToEscape(completeBackGate))

        val completeTrain = PuzzleProgress(
            cellUnlocked = true,
            storageUnlocked = true,
            panelCoverRemoved = true,
            powerRestored = true,
            tunnelUnlocked = true,
            trainActivated = true
        )
        assertTrue(trainRoute.isReadyToEscape(completeTrain))
    }

    @Test
    fun `grid pathfinder routes through unlocked doorway between rooms`() {
        val doors = ManorMap.initialDoors()
        val (fromX, fromZ) = ManorMap.tileCenter(12, 9)
        val (toX, toZ) = ManorMap.tileCenter(10, 15)
        val (nextX, nextZ) = GridPathfinder.nextWaypointToward(
            fromX, fromZ, toX, toZ, doors, canOpenUnlockedDoors = true
        )
        assertTrue(ManorMap.isWalkable(nextX, nextZ, 0.35f, doors, allowClosedDoors = true))
    }

    @Test
    fun `only 2 skeletons exist enemies spawn far from cell and chase speed matches player`() {
        val (cellX, cellZ) = ManorMap.tileCenter(3, 20)
        val enemies = ManorMap.initialEnemies()
        val skeletonCount = enemies.count { it.type == EnemyType.SKELETON }
        assertEquals(2, skeletonCount)

        for (enemy in enemies) {
            val dist = kotlin.math.hypot(enemy.x - cellX, enemy.z - cellZ)
            assertTrue("${enemy.id} must spawn >= 35m from starting cell (was $dist)", dist >= 35f)
            assertTrue("${enemy.id} chase speed (${enemy.speedChase}) must not exceed player walk (3.45f)", enemy.speedChase <= 3.45f)
        }

        val nos = enemies.first { it.type == EnemyType.NOSFERATU }
        val gracePlayer = PlayerState(
            x = nos.x,
            y = 1.62f,
            z = nos.z - 1.0f,
            yaw = 0f,
            pitch = 0f,
            spawnGraceTimer = 5.0f
        )
        val res = EnemyAiEngine.stepEnemies(
            dt = 0.05f,
            enemies = listOf(nos),
            bats = emptyList(),
            player = gracePlayer,
            doors = ManorMap.initialDoors(),
            noises = listOf(NoiseEvent(gracePlayer.x, gracePlayer.z, 12f)),
            hidingSpots = ManorMap.initialHidingSpots(),
            cellUnlocked = false,
            difficulty = com.example.game.model.DifficultyLevel.NORMAL
        )
        assertNull(res.caughtBy)
        assertEquals(EnemyAiState.PATROL, res.enemies.first().aiState)
    }

    @Test
    fun `floor traps are placed on walkable floors and decoy noise attracts nosferatu`() {
        val doors = ManorMap.initialDoors().map { it.copy(isLocked = false, isOpen = true, openProgress = 1f) }
        val traps = ManorMap.initialFloorTraps()
        assertTrue(traps.size >= 6)
        for (trap in traps) {
            assertTrue("Trap ${trap.id} must be walkable", ManorMap.isWalkable(trap.x, trap.z, 0.3f, doors))
        }

        val nos = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }
        val (cellX, cellZ) = ManorMap.tileCenter(3, 20)
        val player = PlayerState(x = cellX, y = 1.62f, z = cellZ, yaw = 0f, pitch = 0f)
        val decoy = NoiseEvent(nos.x - 4.0f, nos.z, radius = 24f, isDecoy = true)

        val res = EnemyAiEngine.stepEnemies(
            dt = 0.05f,
            enemies = listOf(nos),
            bats = emptyList(),
            player = player,
            doors = ManorMap.initialDoors(),
            noises = listOf(decoy),
            hidingSpots = ManorMap.initialHidingSpots(),
            cellUnlocked = true,
            difficulty = com.example.game.model.DifficultyLevel.EASY
        )
        val updated = res.enemies.first()
        assertEquals(EnemyAiState.HEARD_SOUND, updated.aiState)
        assertEquals(decoy.x, updated.targetX, 0.01f)
    }

    @Test
    fun `enemy detection turns head toward player sets alertLevel and reports detectedByType`() {
        val doors = ManorMap.initialDoors()
        val nos = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }
        val (nx, nz) = ManorMap.tileCenter(16, 2)
        val (px, pz) = ManorMap.tileCenter(15, 4)
        // Yaw = PI faces south (+Z) into the open backyard garden toward (15, 4)
        val alignedNos = nos.copy(x = nx, z = nz, yaw = kotlin.math.PI.toFloat())
        val player = PlayerState(
            x = px,
            y = 1.62f,
            z = pz,
            yaw = 0f,
            pitch = 0f,
            spawnGraceTimer = 0f
        )

        val res = EnemyAiEngine.stepEnemies(
            dt = 0.08f,
            enemies = listOf(alignedNos),
            bats = emptyList(),
            player = player,
            doors = doors,
            noises = emptyList(),
            hidingSpots = ManorMap.initialHidingSpots(),
            cellUnlocked = true,
            difficulty = com.example.game.model.DifficultyLevel.NORMAL
        )

        assertEquals(EnemyType.NOSFERATU, res.detectedByType)
        assertTrue(res.chaseAlertTriggered)
        val updated = res.enemies.first()
        assertEquals(EnemyAiState.DETECTED, updated.aiState)
        assertTrue("Alert level should rise on detection", updated.alertLevel > 0.1f)
        assertTrue("Head yaw should turn toward off-axis player", kotlin.math.abs(updated.headYaw) > 0.02f)
    }

    @Test
    fun `settings and capture cutscene models have valid defaults`() {
        val settings = com.example.game.model.GameSettings()
        assertEquals(1.0f, settings.lookSensitivity, 0.001f)
        assertEquals(0.85f, settings.masterVolume, 0.001f)
        assertEquals(com.example.game.model.GraphicsQuality.HIGH, settings.graphicsQuality)
        assertTrue(settings.showObjectiveHint)

        val cutscene = com.example.game.model.CaptureCutsceneState(
            captorId = "nosferatu",
            captorType = EnemyType.NOSFERATU,
            captorNameAr = EnemyType.NOSFERATU.nameAr
        )
        assertEquals(0f, cutscene.timer, 0.001f)
        assertTrue(cutscene.duration >= 1.5f)
    }

    @Test
    fun `sculpted head and anchored limb meshes generate valid triangle buffers`() {
        val builder = com.example.game.render.MeshBuilder()
        builder.addSculptedHeadMesh(0.24f, 0.30f, 0.25f, pointedEars = true)
        builder.addAnchoredLimb(0.42f, 0.06f, 0.045f, sides = 10)
        builder.addGramophoneHorn(sides = 10)
        val mesh = builder.build()

        assertTrue("Mesh must contain substantial sculpted vertices", mesh.vertexCount > 300)
        assertEquals("Mesh vertices must form complete triangles", 0, mesh.vertexCount % 3)
    }
}

