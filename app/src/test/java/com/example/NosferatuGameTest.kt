package com.example

import com.example.game.ai.EnemyAiEngine
import com.example.game.ai.GridPathfinder
import com.example.game.model.DifficultyLevel
import com.example.game.model.DoorId
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyType
import com.example.game.model.FurnitureKind
import com.example.game.model.ItemId
import com.example.game.model.MAX_INVENTORY_SIZE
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
        assertEquals(3, ManorMap.DINING_ROOMS.size)
        assertTrue(ManorMap.CHANDELIERS.size >= 14)
        assertTrue(ManorMap.BARRELS.size >= 20)
        assertTrue(ManorMap.PALACE_WINDOWS.size >= 15)
        assertTrue(ManorMap.TORCH_LIGHTS.size >= 15)
    }

    @Test
    fun `all rooms items furniture and both escape exits are reachable from starting cell`() {
        val doorsUnlocked = ManorMap.initialDoors().map { it.copy(isLocked = false, isOpen = true, openProgress = 1f) }
        val visited = mutableSetOf<Pair<Int, Int>>()
        val queue = ArrayDeque<Pair<Int, Int>>()
        val start = ManorMap.PLAYER_SPAWN_TILE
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

        for (item in ManorMap.initialWorldItems()) {
            val tile = ManorMap.worldToTile(item.worldX, item.worldZ)
            assertTrue("Item ${item.uid} at $tile must be reachable", tile in visited)
        }
        for (enemy in ManorMap.initialEnemies()) {
            assertTrue("${enemy.id} spawn must be walkable", ManorMap.isWalkable(enemy.x, enemy.z, 0.34f, doorsUnlocked))
            for (wp in enemy.waypoints) {
                val tile = ManorMap.worldToTile(wp.first, wp.second)
                assertTrue("${enemy.id} waypoint $tile must be reachable", tile in visited)
                assertTrue("${enemy.id} waypoint $tile must be walkable", ManorMap.isWalkable(wp.first, wp.second, 0.34f, doorsUnlocked))
            }
        }
        assertTrue("Back escape exit ${ManorMap.BACK_GATE_EXIT_TILE} must be reachable", ManorMap.BACK_GATE_EXIT_TILE in visited)
        val trainTile = ManorMap.worldToTile(ManorMap.TRAIN_CONSOLE_POS.first, ManorMap.TRAIN_CONSOLE_POS.second)
        assertTrue("Underground train console at $trainTile must be reachable", trainTile in visited)
    }

    @Test
    fun `line of sight is blocked by closed cell door and walls`() {
        val doors = ManorMap.initialDoors()
        val (inCellX, inCellZ) = ManorMap.tileCenter(3, 25)
        val (corridorX, corridorZ) = ManorMap.tileCenter(8, 25)
        assertFalse(ManorMap.hasLineOfSight(corridorX, corridorZ, inCellX, inCellZ, doors))

        val openDoors = doors.map {
            if (it.id == DoorId.CELL_DOOR) it.copy(isLocked = false, isOpen = true, openProgress = 1f) else it
        }
        assertTrue(ManorMap.hasLineOfSight(corridorX, corridorZ, inCellX, inCellZ, openDoors))
    }

    @Test
    fun `skeleton decoy distraction and 2-shove 7-second knockdown limit work accurately`() {
        val doors = ManorMap.initialDoors()
        val enemies = ManorMap.initialEnemies()
        val bats = ManorMap.initialBatSwarms()
        val (px, pz) = ManorMap.tileCenter(12, 20)
        val player = PlayerState(x = px, y = 1.62f, z = pz, yaw = 0f, pitch = 0f, stamina = 80f, shovesRemaining = 2)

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

        // Close contact with shovesRemaining = 2 -> opens quick-time shove opportunity instead of instant catch or auto-shove
        val closePlayer = player.copy(x = sk.x + 0.3f, z = sk.z, shovesRemaining = 2)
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
        assertNotNull(shoveRes.shoveOpportunityEnemy)
        assertEquals(sk.id, shoveRes.shoveOpportunityEnemy?.id)

        // Pressing the quick-time shove button knocks the enemy down for 7 seconds
        val stunnedSk = EnemyAiEngine.executeShoveKnockdown(shoveRes.shoveOpportunityEnemy!!, closePlayer, doors)
        assertEquals(EnemyAiState.STUNNED, stunnedSk.aiState)
        assertEquals(EnemyAiEngine.SHOVE_KNOCKDOWN_SECONDS, stunnedSk.stunTimer, 0.01f)

        // Close contact with shovesRemaining = 0 -> immediate capture
        val exhaustedPlayer = closePlayer.copy(shovesRemaining = 0)
        val caughtRes = EnemyAiEngine.stepEnemies(
            dt = 0.05f,
            enemies = listOf(sk),
            bats = emptyList(),
            player = exhaustedPlayer,
            doors = doors,
            noises = emptyList(),
            hidingSpots = ManorMap.initialHidingSpots()
        )
        assertNotNull(caughtRes.caughtBy)
        assertNull(caughtRes.shoveOpportunityEnemy)
    }

    @Test
    fun `enemy witnessing player enter wardrobe marches to it and forces capture`() {
        val doors = ManorMap.initialDoors()
        val spot = ManorMap.initialHidingSpots().first { it.id == "hide_basement" }
        val nos = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }.copy(
            x = spot.exitX + 0.4f,
            z = spot.exitZ,
            investigatingHideSpotId = spot.id
        )
        val hidingPlayer = PlayerState(
            x = spot.worldX,
            y = 1.62f,
            z = spot.worldZ,
            yaw = spot.lookYaw,
            pitch = 0f,
            isHiding = true,
            hidingSpotId = spot.id,
            spawnGraceTimer = 0f
        )

        val res = EnemyAiEngine.stepEnemies(
            dt = 0.05f,
            enemies = listOf(nos),
            bats = emptyList(),
            player = hidingPlayer,
            doors = doors,
            noises = emptyList(),
            hidingSpots = ManorMap.initialHidingSpots()
        )
        assertEquals(spot.id, res.forcedOpenHideSpotId)
        assertNotNull(res.caughtBy)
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
        val (fromX, fromZ) = ManorMap.tileCenter(16, 12)
        val (toX, toZ) = ManorMap.tileCenter(16, 15)
        val (nextX, nextZ) = GridPathfinder.nextWaypointToward(
            fromX, fromZ, toX, toZ, doors, canOpenUnlockedDoors = true
        )
        assertTrue(ManorMap.isWalkable(nextX, nextZ, 0.34f, doors, allowClosedDoors = true))
    }

    @Test
    fun `only 2 skeletons exist enemies spawn far from cell and chase speed matches player`() {
        val (cellX, cellZ) = ManorMap.tileCenter(ManorMap.PLAYER_SPAWN_TILE.first, ManorMap.PLAYER_SPAWN_TILE.second)
        val enemies = ManorMap.initialEnemies()
        val skeletonCount = enemies.count { it.type == EnemyType.SKELETON }
        assertEquals(2, skeletonCount)

        for (enemy in enemies) {
            val dist = kotlin.math.hypot(enemy.x - cellX, enemy.z - cellZ)
            assertTrue("${enemy.id} must spawn >= 40m from starting cell (was $dist)", dist >= 40f)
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
            difficulty = DifficultyLevel.NORMAL
        )
        assertNull(res.caughtBy)
        assertEquals(EnemyAiState.PATROL, res.enemies.first().aiState)
    }

    @Test
    fun `floor traps are placed on walkable floors and decoy noise attracts nosferatu`() {
        val doors = ManorMap.initialDoors().map { it.copy(isLocked = false, isOpen = true, openProgress = 1f) }
        val traps = ManorMap.initialFloorTraps()
        assertTrue(traps.size >= 10)
        for (trap in traps) {
            assertTrue("Trap ${trap.id} must be walkable", ManorMap.isWalkable(trap.x, trap.z, 0.3f, doors))
        }

        val nos = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }
        val (cellX, cellZ) = ManorMap.tileCenter(3, 25)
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
            difficulty = DifficultyLevel.EASY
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
            difficulty = DifficultyLevel.NORMAL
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
    fun `sculpted head anchored limb and barrel meshes generate valid triangle buffers`() {
        val builder = com.example.game.render.MeshBuilder()
        builder.addSculptedHeadMesh(0.24f, 0.30f, 0.25f, pointedEars = true)
        builder.addAnchoredLimb(0.42f, 0.06f, 0.045f, sides = 10)
        builder.addGramophoneHorn(sides = 10)
        builder.addBarrel(0f, 0f, 0.36f, 0.92f, sides = 12)
        val mesh = builder.build()

        assertTrue("Mesh must contain substantial sculpted vertices", mesh.vertexCount > 450)
        assertEquals("Mesh vertices must form complete triangles", 0, mesh.vertexCount % 3)
    }

    @Test
    fun `expanded palace has 5-slot bag limit new tools wide enemy patrols and smart easy AI`() {
        assertEquals(5, MAX_INVENTORY_SIZE)
        val itemIds = ManorMap.initialWorldItems().map { it.itemId }.toSet()
        assertTrue(ItemId.CROWBAR in itemIds)
        assertTrue(ItemId.GUARD_KEY in itemIds)
        assertTrue(ItemId.CRYPT_KEY in itemIds)
        assertTrue(ItemId.LIBRARY_KEY in itemIds)
        assertTrue(ManorMap.initialFurniture().any { it.kind == FurnitureKind.SEALED_CRATE })

        for (enemy in ManorMap.initialEnemies()) {
            val minX = enemy.waypoints.minOf { it.first }
            val maxX = enemy.waypoints.maxOf { it.first }
            val minZ = enemy.waypoints.minOf { it.second }
            val maxZ = enemy.waypoints.maxOf { it.second }
            val span = kotlin.math.hypot(maxX - minX, maxZ - minZ)
            assertTrue("${enemy.id} patrol span ($span m) should cover wide palace areas", span >= 24f)
        }

        val doors = ManorMap.initialDoors()
        val nos = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }
        val (nx, nz) = ManorMap.tileCenter(14, 9)
        val (px, pz) = ManorMap.tileCenter(14, 11)
        val player = PlayerState(x = px, y = 1.62f, z = pz, yaw = 0f, pitch = 0f, flashlightOn = true, spawnGraceTimer = 0f)
        val res = EnemyAiEngine.stepEnemies(
            dt = 0.08f,
            enemies = listOf(nos.copy(x = nx, z = nz, yaw = kotlin.math.PI.toFloat())),
            bats = emptyList(),
            player = player,
            doors = doors,
            noises = emptyList(),
            hidingSpots = ManorMap.initialHidingSpots(),
            cellUnlocked = true,
            difficulty = DifficultyLevel.EASY
        )
        val updated = res.enemies.first()
        assertEquals(EnemyAiState.DETECTED, updated.aiState)
        assertTrue("Easy AI should still establish chase memory timer", updated.chaseMemoryTimer > 1.5f)
    }

    @Test
    fun `abundant drawers cabinets bind contained items strictly and enemies open unlocked doors smoothly`() {
        val furniture = ManorMap.initialFurniture()
        val items = ManorMap.initialWorldItems()
        val drawersAndCabinets = furniture.filter {
            it.kind == FurnitureKind.DRAWER || it.kind == FurnitureKind.CABINET || it.kind == FurnitureKind.CHEST
        }
        assertTrue("Palace should contain abundant drawers/cabinets/chests", drawersAndCabinets.size >= 24)

        val itemByUid = items.associateBy { it.uid }
        for (furn in furniture) {
            val uid = furn.containedItemUid ?: continue
            val contained = itemByUid[uid]
            assertNotNull("Missing world item $uid for furniture ${furn.id}", contained)
            assertEquals("Contained item $uid must bind to ${furn.id}", furn.id, contained!!.containerFurnitureId)
        }

        // Verify uncontained floor items sit grounded (never floating mid-air)
        for (item in items.filter { it.containerFurnitureId == null }) {
            assertTrue("Floor item ${item.uid} should sit grounded on floor", item.worldY <= 0.10f)
        }

        // Verify enemy approaches an unlocked closed door, opens it, and emits audible creak volume
        val doors = ManorMap.initialDoors()
        val kitchenDoor = doors.first { it.id == DoorId.KITCHEN_DOOR }
        assertTrue("Kitchen side door should start closed and unlocked", !kitchenDoor.isLocked && !kitchenDoor.isOpen)
        val (dx, dz) = ManorMap.tileCenter(kitchenDoor.gridX, kitchenDoor.gridZ)
        val servant = ManorMap.initialEnemies().first { it.type == EnemyType.OLD_SERVANT }.copy(
            x = dx + 0.9f,
            z = dz,
            aiState = EnemyAiState.PATROL,
            targetX = dx - 2.4f,
            targetZ = dz
        )
        val nearbyPlayer = PlayerState(x = dx + 4.0f, y = 1.62f, z = dz + 4.0f, yaw = 0f, pitch = 0f, spawnGraceTimer = 10f)
        val step = EnemyAiEngine.stepEnemies(
            dt = 0.05f,
            enemies = listOf(servant),
            bats = emptyList(),
            player = nearbyPlayer,
            doors = doors,
            noises = emptyList(),
            hidingSpots = ManorMap.initialHidingSpots(),
            cellUnlocked = true,
            difficulty = DifficultyLevel.NORMAL
        )
        val updatedDoor = step.updatedDoors.first { it.id == DoorId.KITCHEN_DOOR }
        assertTrue("Enemy should open closed unlocked door ahead", updatedDoor.isOpen)
        assertTrue("Opening door near player should emit creak volume", step.enemyOpenedDoorVolume > 0.1f)
    }

    @Test
    fun `mesh culling reduces hidden faces and transform baking preserves exact vertex count`() {
        val fullBox = com.example.game.render.MeshBuilder().apply {
            addBox(0f, 0f, 0f, 2f, 3f, 2f)
        }.build()
        val culledWall = com.example.game.render.MeshBuilder().apply {
            addCulledBox(0f, 0f, 0f, 2f, 3f, 2f, posZ = true, negZ = false, negX = false, posX = false)
        }.build()
        assertEquals("Full box has 36 vertices", 36, fullBox.vertexCount)
        assertEquals("Single exposed wall face emits only 6 vertices (83% reduction)", 6, culledWall.vertexCount)

        val bakedBatch = com.example.game.render.MeshBuilder().apply {
            addTransformedMesh(fullBox, tx = 4f, ty = 1f, tz = -2f, rotYDeg = 90f)
            addTransformedMesh(fullBox, tx = 8f, ty = 1f, tz = 3f, rotYDeg = 180f)
        }.build()
        assertEquals("Lossless baking preserves 100% of source geometry", fullBox.vertexCount * 2, bakedBatch.vertexCount)

        assertEquals(3, com.example.game.model.GraphicsQuality.entries.size)
        assertTrue(com.example.game.model.GraphicsQuality.PERFORMANCE.renderScale < com.example.game.model.GraphicsQuality.STANDARD.renderScale)
        assertTrue(com.example.game.model.GraphicsQuality.STANDARD.renderScale < com.example.game.model.GraphicsQuality.HIGH.renderScale)
    }
}
