package com.example

import com.example.game.ai.EnemyAiEngine
import com.example.game.ai.GridPathfinder
import com.example.game.audio.SoundEffect
import com.example.game.audio.SoundEngine
import com.example.game.i18n.GameStrings
import com.example.game.i18n.GameWorldLocalization
import com.example.game.i18n.ToastKey
import com.example.game.model.DeathCutsceneKind
import com.example.game.model.DecorKind
import com.example.game.model.DifficultyLevel
import com.example.game.model.DoorId
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyType
import com.example.game.model.FloorLevel
import com.example.game.model.FloorWaypoint
import com.example.game.model.FurnitureKind
import com.example.game.model.GameLanguage
import com.example.game.model.GraphicsQuality
import com.example.game.model.ItemId
import com.example.game.model.NoiseEvent
import com.example.game.model.PlayerState
import com.example.game.model.PuzzleProgress
import com.example.game.world.EscapeEndingKind
import com.example.game.world.ManorMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class NosferatuGameTest {

    @Test
    fun allThreeFloorsDoorsMatchGridMarkersExactly() {
        val doors = ManorMap.initialDoors()
        for (door in doors) {
            val ch = ManorMap.tileAt(door.floor, door.gridX, door.gridZ)
            assertTrue(
                "Door ${door.id} at (${door.floor}, ${door.gridX}, ${door.gridZ}) must sit on 'D' or 'G', found '$ch'",
                ch == 'D' || ch == 'G'
            )
        }
        val doorCoords = doors.map { Triple(it.floor, it.gridX, it.gridZ) }.toSet()
        for (f in 0 until ManorMap.FLOOR_COUNT) {
            for (z in 0 until ManorMap.MAP_HEIGHT) {
                for (x in 0 until ManorMap.MAP_WIDTH) {
                    val ch = ManorMap.tileAt(f, x, z)
                    if (ch == 'D' || ch == 'G') {
                        assertTrue(
                            "Grid marker '$ch' at ($f, $x, $z) has no DoorState entry",
                            Triple(f, x, z) in doorCoords
                        )
                    }
                }
            }
        }
    }

    @Test
    fun thirdFloorStaircaseCIsUnlockedAndBetaDoorsArePermanentlyLocked() {
        val doors = ManorMap.initialDoors()
        val (sx, sz) = ManorMap.ALPHA2_BLOCKED_TILE // Staircase C UP to Floor 3 in Alpha 2
        val (wx, wz) = ManorMap.tileCenter(sx, sz)
        assertTrue(
            "Staircase C on Floor 2 must now be walkable in Alpha 2",
            ManorMap.isWalkable(2, wx, wz, 0.25f, doors)
        )
        assertTrue(
            "Staircase C must transition from Floor 2 up to Floor 3",
            ManorMap.stairTransitionsFrom(2, 10, 12).any { it.floor == ManorMap.FLOOR_THIRD }
        )

        val betaDoors = doors.filter { it.isBetaLocked }
        assertEquals("Floor 3 must contain exactly 2 Beta Locked Doors", 2, betaDoors.size)
        for (bd in betaDoors) {
            assertTrue("Beta door ${bd.id} must sit on Floor 3", bd.floor == ManorMap.FLOOR_THIRD)
            assertTrue("Beta door ${bd.id} must remain locked", bd.isLocked)
            assertFalse(
                "Pathfinder must never traverse Beta door ${bd.id}",
                GridPathfinder.isTilePassable(bd.floor, bd.gridX, bd.gridZ, doors, PuzzleProgress(), canOpenUnlockedDoors = true, mineZoneOnly = false)
            )
        }
        assertEquals("قادمة في إصدارات البيتا", GameWorldLocalization.betaComingMessage(GameLanguage.AR))
        assertEquals("Coming in Beta versions", GameWorldLocalization.betaComingMessage(GameLanguage.EN))
    }

    @Test
    fun bothIndependentEndingsAreCompletelyReachableAcrossAllItemPresets() {
        assertTrue("Must have at least 4 randomized item layout presets", ManorMap.ITEM_PRESET_COUNT >= 4)
        val keyPositionsByPreset = mutableListOf<Map<String, Pair<Int, String>>>()

        for (preset in 0 until ManorMap.ITEM_PRESET_COUNT) {
            var doors = ManorMap.initialDoors()
            var puzzle = PuzzleProgress()
            val items = ManorMap.initialWorldItems(preset)
            val furniture = ManorMap.initialFurniture(preset)
            val ownedItems = mutableSetOf<ItemId>()

            keyPositionsByPreset += items.associate { it.uid to (it.floor to it.roomNameAr) }

            fun reachableTiles(): Set<FloorWaypoint> {
                val start = FloorWaypoint(ManorMap.PLAYER_SPAWN_FLOOR, ManorMap.PLAYER_SPAWN_TILE.first, ManorMap.PLAYER_SPAWN_TILE.second)
                val visited = HashSet<FloorWaypoint>()
                val queue = ArrayDeque<FloorWaypoint>()
                visited.add(start)
                queue.add(start)

                val cardinals = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    for ((dx, dz) in cardinals) {
                        val nx = cur.tx + dx
                        val nz = cur.tz + dz
                        if (GridPathfinder.isTilePassable(cur.floor, nx, nz, doors, puzzle, canOpenUnlockedDoors = true, mineZoneOnly = false)) {
                            val next = FloorWaypoint(cur.floor, nx, nz)
                            if (visited.add(next)) queue.add(next)
                        }
                    }
                    for (link in ManorMap.stairTransitionsFrom(cur.floor, cur.tx, cur.tz)) {
                        if (visited.add(link)) queue.add(link)
                    }
                }
                return visited
            }

            var progressed = true
            while (progressed) {
                progressed = false
                val reach = reachableTiles()

                for (item in items) {
                    if (item.itemId in ownedItems) continue
                    val (itx, itz) = ManorMap.worldToTile(item.worldX, item.worldZ)
                    val furn = item.containerFurnitureId?.let { cid -> furniture.firstOrNull { it.id == cid } }
                    val canOpenFurn = furn == null || furn.requiredItem == null || furn.requiredItem in ownedItems
                    if (canOpenFurn && FloorWaypoint(item.floor, itx, itz) in reach) {
                        ownedItems += item.itemId
                        if (furn?.id == "safe_manager_office") puzzle = puzzle.copy(safeOpened = true)
                        progressed = true
                    }
                }

                val updatedDoors = doors.map { d ->
                    val adjReachable = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dz) ->
                        FloorWaypoint(d.floor, d.gridX + dx, d.gridZ + dz) in reach
                    }
                    if (!adjReachable) return@map d
                    if (d.isMountainGate && d.isLocked) {
                        if (ItemId.MECHANICAL_HANDLE in ownedItems && ItemId.ROAD_KEY in ownedItems && ItemId.MOUNTAIN_GATE_KEY in ownedItems) {
                            puzzle = puzzle.copy(mountainHandleInstalled = true, mountainRoadUnlocked = true, mountainGateUnlocked = true)
                            progressed = true
                            d.copy(isLocked = false, isOpen = true)
                        } else d
                    } else if ((d.isLocked || d.isMetalBarred) && (d.requiredKey == null || d.requiredKey in ownedItems)) {
                        progressed = true
                        d.copy(isLocked = false, isMetalBarred = false, isOpen = true)
                    } else d
                }
                doors = updatedDoors

                val cartAdj = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dz) ->
                    FloorWaypoint(0, ManorMap.MINECART_TILE.first + dx, ManorMap.MINECART_TILE.second + dz) in reach
                }
                if (!puzzle.minecartMoved && cartAdj && ItemId.MINECART_HANDLE in ownedItems) {
                    puzzle = puzzle.copy(minecartMoved = true)
                    progressed = true
                }
                val wallAdj = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dz) ->
                    FloorWaypoint(0, ManorMap.MINE_WALL_TILE.first + dx, ManorMap.MINE_WALL_TILE.second + dz) in reach
                }
                if (!puzzle.mineWallBreached && wallAdj && ItemId.BLAST_CHARGE in ownedItems && ItemId.DETONATOR_TRIGGER in ownedItems) {
                    puzzle = puzzle.copy(blastChargePlaced = true, mineWallBreached = true)
                    progressed = true
                }
            }

            val finalReach = reachableTiles()
            val (mgx, mgz) = ManorMap.MOUNTAIN_GATE_TILE
            val (mex, mez) = ManorMap.MINE_EXIT_TILE
            assertTrue("Preset $preset: Ending 1 (Mountain Exit Gate) must be reachable", FloorWaypoint(1, mgx, mgz) in finalReach)
            assertTrue("Preset $preset: Ending 2 (Mine Canyon Exit) must be reachable", FloorWaypoint(0, mex, mez) in finalReach)
            assertTrue("Preset $preset: Kings' Floor (Floor 2) must be reachable", FloorWaypoint(2, 11, 7) in finalReach)
            assertTrue("Preset $preset: Third Floor (Floor 3) must be reachable", FloorWaypoint(3, 14, 8) in finalReach)
            assertTrue("Preset $preset: Mad Scientist Lab (Floor 0) must be reachable", FloorWaypoint(0, 17, 6) in finalReach)
            assertTrue("Preset $preset: Wooden Tranquilizer Gun in Red Safe must be reachable", ItemId.WOODEN_TRANQ_GUN in ownedItems)
            assertTrue("Preset $preset: All 4 Musical Discs must be reachable", ItemId.MUSIC_DISC_1 in ownedItems && ItemId.MUSIC_DISC_2 in ownedItems && ItemId.MUSIC_DISC_3 in ownedItems && ItemId.MUSIC_DISC_4 in ownedItems)
            assertTrue("Preset $preset: Lower Corridor Key must be reachable on Floor 3", ItemId.LOWER_CORRIDOR_KEY in ownedItems)
        }

        // Verify randomized presets genuinely vary item placements!
        val distinctMaps = keyPositionsByPreset.toSet()
        assertEquals("All 4 item layout presets must have distinct item placements", ManorMap.ITEM_PRESET_COUNT, distinctMaps.size)
    }

    @Test
    fun singleItemCarryCapAndZeroFloatingWallTorchesAreEnforced() {
        assertEquals("Player must carry only 1 item at a time (no bag)", 1, com.example.game.model.MAX_INVENTORY_SIZE)
        for (light in ManorMap.TORCH_LIGHTS) {
            assertEquals("Hidden ambient light must have zero floating wall torch offset X", 0f, light.wallDx, 0.0001f)
            assertEquals("Hidden ambient light must have zero floating wall torch offset Z", 0f, light.wallDz, 0.0001f)
        }
    }

    @Test
    fun fatCookHasWeakHearingAndIgnoresQuietWalkingNoise() {
        val cook = ManorMap.initialEnemies().first { it.type == EnemyType.FAT_COOK }
        val (px, pz) = ManorMap.tileCenter(11, 7) // Out of sight on Kings' Promenade
        val player = PlayerState(floor = 2, x = px, z = pz)
        val quietWalkNoise = NoiseEvent(floor = 2, x = cook.x + 2.0f, z = cook.z, radius = 9.0f, loudness = 0.30f)

        val res = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(cook),
            batSwarms = emptyList(),
            player = player,
            doors = ManorMap.initialDoors(),
            puzzle = PuzzleProgress(),
            noises = listOf(quietWalkNoise),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        assertEquals(
            "Fat Cook must ignore quiet walking sound (loudness 0.30 < threshold 0.68)",
            EnemyAiState.PATROL,
            res.enemies.first().aiState
        )
    }

    @Test
    fun madScientistStaysPassiveUntilProvoked() {
        val scientist = ManorMap.initialEnemies().first { it.type == EnemyType.MAD_SCIENTIST }
        // Player standing quietly in Basement corridor outside Lab -> Scientist remains PASSIVE_WORK!
        val (outX, outZ) = ManorMap.tileCenter(11, 7)
        val playerOutside = PlayerState(floor = 0, x = outX, z = outZ)

        val passiveRes = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(scientist),
            batSwarms = emptyList(),
            player = playerOutside,
            doors = ManorMap.initialDoors(),
            puzzle = PuzzleProgress(),
            noises = emptyList(),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        assertFalse("Mad Scientist must not be provoked by passive passerby", passiveRes.enemies.first().isProvoked)
        assertEquals(EnemyAiState.PASSIVE_WORK, passiveRes.enemies.first().aiState)

        // Now player disturbs his lab apparatus (provokeScientistSignal = true) -> immediately attacks!
        val provokedRes = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = passiveRes.enemies,
            batSwarms = emptyList(),
            player = playerOutside,
            doors = ManorMap.initialDoors(),
            puzzle = PuzzleProgress(),
            noises = emptyList(),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = true
        )
        assertTrue("Mad Scientist must become provoked when lab is disturbed", provokedRes.enemies.first().isProvoked)
        assertEquals(EnemyAiState.CHASE, provokedRes.enemies.first().aiState)
    }

    @Test
    fun mineGiantIs100PercentBlindAndReactsStrictlyToSoundSource() {
        val giant = ManorMap.initialEnemies().first { it.type == EnemyType.MINE_GIANT }
            .copy(yaw = 0f)
        // Crouched silent player standing 1.8m directly in front of Mine Giant (+Z) with ZERO noise!
        val silentPlayer = PlayerState(
            floor = 0,
            x = giant.x,
            z = giant.z + 1.8f,
            isCrouching = true,
            flashlightOn = true
        )

        val blindCheck = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(giant),
            batSwarms = emptyList(),
            player = silentPlayer,
            doors = ManorMap.initialDoors(),
            puzzle = PuzzleProgress(),
            noises = emptyList(),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        assertEquals(
            "Mine Giant is 100% blind — must NEVER see a crouched silent player even with flashlight on!",
            EnemyAiState.PATROL,
            blindCheck.enemies.first().aiState
        )

        // Now emit a distraction sound at a DIFFERENT tile in the Mine (tile 6, 3)
        val (noiseX, noiseZ) = ManorMap.tileCenter(6, 3)
        val mineNoise = NoiseEvent(floor = 0, x = noiseX, z = noiseZ, radius = 19.0f, loudness = 0.85f)
        val hearCheck = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = blindCheck.enemies,
            batSwarms = emptyList(),
            player = silentPlayer,
            doors = ManorMap.initialDoors(),
            puzzle = PuzzleProgress(),
            noises = listOf(mineNoise),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        val updatedGiant = hearCheck.enemies.first()
        assertEquals("Mine Giant must immediately investigate mine sound", EnemyAiState.INVESTIGATE, updatedGiant.aiState)
        assertTrue("Mine Giant must target exact sound X origin, not player", abs(updatedGiant.targetX - noiseX) < 0.01f)
        assertTrue("Mine Giant must target exact sound Z origin, not player", abs(updatedGiant.targetZ - noiseZ) < 0.01f)
        assertNotEquals("Target must not cheat to silent player position", silentPlayer.z, updatedGiant.targetZ, 0.5f)
    }

    @Test
    fun batSwarmAmbushEmitsNoiseAlertingNearbyEnemy() {
        val swarm = ManorMap.initialBatSwarms().first { it.id == "bats_kings_hall" }
        val playerAtSwarm = PlayerState(floor = swarm.floor, x = swarm.homeX + 0.5f, z = swarm.homeZ)
        val nearbyEnemy = ManorMap.initialEnemies().first { it.type == EnemyType.OLD_ASSISTANT }
            .copy(floor = swarm.floor, x = swarm.homeX - 4.0f, z = swarm.homeZ, yaw = PI.toFloat()) // Facing away so only hears bats!

        val res = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(nearbyEnemy),
            batSwarms = listOf(swarm),
            player = playerAtSwarm,
            doors = ManorMap.initialDoors(),
            puzzle = PuzzleProgress(),
            noises = emptyList(),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        assertTrue("Bat swarm must trigger ambush when player enters dark trigger zone", res.batAmbushTriggered)
        assertTrue("Bat swarm must emit loud NoiseEvent", res.emittedBatNoises.isNotEmpty())
        assertEquals(
            "Nearby enemy must hear bat screech and investigate",
            EnemyAiState.INVESTIGATE,
            res.enemies.first().aiState
        )
    }

    @Test
    fun nosferatuCanPathfindAcrossAllThreeFloorsViaStaircases() {
        val doors = ManorMap.initialDoors().map { d ->
            if (d.id == DoorId.CELL_1_DOOR) d.copy(isLocked = false, isOpen = true) else d
        }
        val path = GridPathfinder.findPath(
            startFloor = 2, startX = 18, startZ = 11,
            goalFloor = 0, goalX = 10, goalZ = 14,
            doors = doors,
            puzzle = PuzzleProgress(),
            canChangeFloors = true,
            canOpenUnlockedDoors = true
        )
        assertTrue("Nosferatu must find valid 3-floor path from Floor 2 down to Floor 0", path.isNotEmpty())
        assertTrue("Path must pass through Floor 1", path.any { it.floor == 1 })
        assertEquals("Path must arrive on Floor 0", 0, path.last().floor)
    }

    @Test
    fun defenseRoomRedSafeAndWoodenTranquilizerGunAreConfiguredAndReachable() {
        val doors = ManorMap.initialDoors()
        assertTrue("Defense Room door must exist on Floor 2", doors.any { it.id == DoorId.DEFENSE_ROOM_DOOR && it.floor == 2 })

        val redSafe = ManorMap.initialFurniture().firstOrNull { it.id == "safe_defense_red" }
        assertTrue("Red Safe must exist on Floor 2 Defense Room", redSafe != null && redSafe.floor == 2)
        assertEquals("Red Safe must require DEFENSE_KEY", ItemId.DEFENSE_KEY, redSafe?.requiredItem)

        val gun = ManorMap.initialWorldItems().firstOrNull { it.itemId == ItemId.WOODEN_TRANQ_GUN }
        assertTrue("Wooden Tranquilizer Gun must reside inside Red Safe", gun != null && gun.containerFurnitureId == "safe_defense_red")

        val darts = ManorMap.initialWorldItems().filter { it.itemId == ItemId.WOODEN_DART }
        assertTrue("Wooden tranquilizer darts must be abundantly placed (>= 12)", darts.size >= 12)
    }

    @Test
    fun tranquilizerKnockoutTimersMatchAllFourDifficultiesExactly() {
        assertEquals(120f, DifficultyLevel.EASY.tranquilizeDurationSec, 0.01f)
        assertEquals(90f, DifficultyLevel.NORMAL.tranquilizeDurationSec, 0.01f)
        assertEquals(45f, DifficultyLevel.HARD.tranquilizeDurationSec, 0.01f)
        assertEquals(20f, DifficultyLevel.IMPOSSIBLE.tranquilizeDurationSec, 0.01f)

        val nosf = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }
            .copy(aiState = EnemyAiState.TRANQUILIZED, tranquilizedTimer = 10f)
        val adjacentPlayer = PlayerState(floor = nosf.floor, x = nosf.x + 0.4f, z = nosf.z, spawnGraceTimer = 0f)
        val res = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(nosf),
            batSwarms = emptyList(),
            player = adjacentPlayer,
            doors = ManorMap.initialDoors(),
            puzzle = PuzzleProgress(),
            noises = emptyList(),
            difficulty = DifficultyLevel.HARD,
            provokeScientistSignal = false
        )
        assertEquals("Tranquilized enemy must stay knocked out", EnemyAiState.TRANQUILIZED, res.enemies.first().aiState)
        assertEquals("Tranquilized enemy must never catch player", null, res.caughtByEnemy)
    }

    @Test
    fun enemySpeedsStrictlyObeyAllDifficultyBalanceRules() {
        val playerWalk = 3.45f

        // 1. EASY: Player is faster than ALL characters
        for (type in EnemyType.entries) {
            val (_, chase) = EnemyAiEngine.resolveEnemySpeeds(type, DifficultyLevel.EASY)
            assertTrue("In EASY, player ($playerWalk) must be faster than $type ($chase)", chase < playerWalk)
        }

        // 2. Main threats scale: EASY < NORMAL (close to player) < HARD (>player) < IMPOSSIBLE (fastest)
        for (type in listOf(EnemyType.NOSFERATU, EnemyType.MINE_GIANT, EnemyType.MAD_SCIENTIST)) {
            val (_, easyC) = EnemyAiEngine.resolveEnemySpeeds(type, DifficultyLevel.EASY)
            val (_, normC) = EnemyAiEngine.resolveEnemySpeeds(type, DifficultyLevel.NORMAL)
            val (_, hardC) = EnemyAiEngine.resolveEnemySpeeds(type, DifficultyLevel.HARD)
            val (_, impC) = EnemyAiEngine.resolveEnemySpeeds(type, DifficultyLevel.IMPOSSIBLE)
            assertTrue("$type NORMAL ($normC) must exceed EASY ($easyC)", normC > easyC)
            assertTrue("$type NORMAL ($normC) must stay slightly below ideal player walk ($playerWalk)", normC < playerWalk)
            assertTrue("$type HARD ($hardC) must be slightly faster than player walk ($playerWalk)", hardC > playerWalk)
            assertTrue("$type IMPOSSIBLE ($impC) must be fastest of all modes", impC > hardC)
        }

        // 3. All 3 Skeletons are ALWAYS slower than player walk speed across ALL 4 difficulties
        val skeletons = listOf(EnemyType.SKELETON_MAIN, EnemyType.SKELETON_SECOND, EnemyType.SKELETON_GARDEN)
        for (diff in DifficultyLevel.entries) {
            for (sk in skeletons) {
                val (_, chase) = EnemyAiEngine.resolveEnemySpeeds(sk, diff)
                assertTrue("$sk in $diff ($chase) must be slower than player ($playerWalk)", chase < playerWalk)
            }
        }

        // 4. Old Assistant & Fat Cook share identical speeds in every mode, and IMPOSSIBLE == HARD
        for (diff in DifficultyLevel.entries) {
            assertEquals(
                "Old Assistant & Fat Cook must have identical speed in $diff",
                EnemyAiEngine.resolveEnemySpeeds(EnemyType.OLD_ASSISTANT, diff),
                EnemyAiEngine.resolveEnemySpeeds(EnemyType.FAT_COOK, diff)
            )
        }
        val (_, cookEasy) = EnemyAiEngine.resolveEnemySpeeds(EnemyType.FAT_COOK, DifficultyLevel.EASY)
        val (_, cookNorm) = EnemyAiEngine.resolveEnemySpeeds(EnemyType.FAT_COOK, DifficultyLevel.NORMAL)
        val (_, cookHard) = EnemyAiEngine.resolveEnemySpeeds(EnemyType.FAT_COOK, DifficultyLevel.HARD)
        val (_, cookImp) = EnemyAiEngine.resolveEnemySpeeds(EnemyType.FAT_COOK, DifficultyLevel.IMPOSSIBLE)
        assertTrue("Cook/Assistant NORMAL > EASY", cookNorm > cookEasy)
        assertTrue("Cook/Assistant HARD > NORMAL", cookHard > cookNorm)
        assertEquals("Cook/Assistant IMPOSSIBLE speed must remain unchanged from HARD", cookHard, cookImp, 0.001f)
    }

    @Test
    fun fatCookStrictlyStaysInsideKitchenAndThreeDiningRooms() {
        val cook = ManorMap.initialEnemies().first { it.type == EnemyType.FAT_COOK }
        for (wp in cook.waypoints) {
            assertTrue(
                "Fat Cook waypoint (${wp.floor}, ${wp.tx}, ${wp.tz}) must stay inside Kitchen & 3 Dining Rooms",
                ManorMap.isInCookZone(wp.floor, wp.tx, wp.tz)
            )
        }
        // Pathfinding to Nosferatu's bedroom (outside cook zone) must be rejected when cookZoneOnly=true!
        val illegalPath = GridPathfinder.findPath(
            startFloor = 2, startX = 4, startZ = 11,
            goalFloor = 2, goalX = 18, goalZ = 11,
            doors = ManorMap.initialDoors(),
            puzzle = PuzzleProgress(),
            canChangeFloors = false,
            canOpenUnlockedDoors = true,
            cookZoneOnly = true
        )
        assertTrue("Fat Cook must never pathfind outside Kitchen & 3 Dining Rooms", illegalPath.isEmpty())
    }

    @Test
    fun enemiesDoNotStartNearPlayerAndItemDistributionIsBalanced() {
        val (px, pz) = ManorMap.tileCenter(ManorMap.PLAYER_SPAWN_TILE.first, ManorMap.PLAYER_SPAWN_TILE.second)
        for (enemy in ManorMap.initialEnemies()) {
            if (enemy.floor == ManorMap.PLAYER_SPAWN_FLOOR) {
                val dist = kotlin.math.hypot(enemy.x - px, enemy.z - pz)
                assertTrue("Enemy ${enemy.type} spawns too close to player ($dist m)", dist > 12f)
            }
        }
        val itemsByRoom = ManorMap.initialWorldItems()
            .filter { it.floor in 0..2 && it.itemId != ItemId.SMALL_LAMP && it.itemId != ItemId.MUSIC_DISC_1 && it.itemId != ItemId.MUSIC_DISC_2 && it.itemId != ItemId.MUSIC_DISC_3 && it.itemId != ItemId.MUSIC_DISC_4 }
            .groupBy { it.floor to it.roomNameAr }
        for ((roomKey, roomItems) in itemsByRoom) {
            assertTrue(
                "Room $roomKey has too many items (${roomItems.size}); must have 1-3 items max",
                roomItems.size <= 3
            )
        }
    }

    @Test
    fun allSixteenLanguagesAreCompleteAndEnglishHasZeroArabicCharacters() {
        assertEquals("Must support 16 global languages", 16, GameLanguage.entries.size)
        val arabicRegex = Regex("[\u0600-\u06FF]")
        val allRoomKeys = listOf(
            "mine_tunnel", "mine_control", "scientist_lab", "cell_1", "cell_2",
            "workers_room", "secondary_quarters", "iron_storage", "stairs_main", "basement_hall",
            "garden", "west_library", "east_library", "lounge", "guest_east", "main_storage",
            "guest_west", "bathroom", "east_office", "manager_office", "stairs_kings", "main_hall",
            "dining_west", "dining_center", "dining_east", "royal_kitchen", "nosferatu_room",
            "assistant_room", "defense_room", "kings_gallery", "alpha2_stairs", "kings_hall"
        )
        val allNoteIds = listOf(
            "sign_alpha2_blocked", "lab_apparatus_1", "safe_manager_office",
            "safe_defense_red", "note_nosferatu_room", "note_main_hall"
        )

        for (lang in GameLanguage.entries) {
            val ui = GameStrings.of(lang)
            val uiFields = listOf(
                ui.play, ui.getOut, ui.startPlaying, ui.continueSaved, ui.theLanguage,
                ui.chooseLanguage, ui.difficultyLabel, ui.settingsTitle, ui.volume,
                ui.sensitivity, ui.brightness, ui.shaders, ui.framesFps, ui.graphics,
                ui.loading, ui.loadingTip, ui.back, ui.close, ui.resume, ui.returnTitle,
                ui.pauseTitle, ui.gameOverTitle, ui.tryAgain, ui.victoryTitle, ui.playAgain,
                ui.inventoryTitle, ui.emptyBag, ui.skipIntro, ui.stamina, ui.light, ui.sound,
                ui.silent, ui.sprint, ui.crouch, ui.fire, ui.reload, ui.bag, ui.pause,
                ui.flashlight, ui.exitWardrobe, ui.alpha2Prompt, ui.installHandlePrompt,
                ui.unlockRoadPrompt, ui.moveMinecartPrompt, ui.placeChargePrompt, ui.activateDetonatorPrompt
            )
            for (txt in uiFields) {
                assertTrue("Blank UI string in $lang", txt.isNotBlank())
                if (lang == GameLanguage.EN) {
                    assertFalse("Arabic leaked into EN UI: $txt", arabicRegex.containsMatchIn(txt))
                }
            }
            for (d in DifficultyLevel.entries) {
                val n = GameWorldLocalization.difficultyName(lang, d)
                val sub = GameWorldLocalization.difficultySubtitle(lang, d)
                assertTrue(n.isNotBlank() && sub.isNotBlank())
                if (lang == GameLanguage.EN) {
                    assertFalse("Arabic leaked into EN difficulty: $n / $sub", arabicRegex.containsMatchIn("$n $sub"))
                }
            }
            for (f in FloorLevel.entries) {
                val fn = GameWorldLocalization.floorName(lang, f)
                assertTrue(fn.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse(arabicRegex.containsMatchIn(fn))
            }
            for (q in GraphicsQuality.entries) {
                val gn = GameWorldLocalization.graphicsName(lang, q)
                assertTrue(gn.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse(arabicRegex.containsMatchIn(gn))
            }
            for (e in EnemyType.entries) {
                val en = GameWorldLocalization.enemyName(lang, e)
                assertTrue(en.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse(arabicRegex.containsMatchIn(en))
            }
            for (it in ItemId.entries) {
                val n = GameWorldLocalization.itemName(lang, it)
                val sh = GameWorldLocalization.itemShortLabel(lang, it)
                assertTrue(n.isNotBlank() && sh.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse("Arabic leaked into EN item $it", arabicRegex.containsMatchIn("$n $sh"))
            }
            for (door in DoorId.entries) {
                val dn = GameWorldLocalization.doorName(lang, door)
                assertTrue(dn.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse(arabicRegex.containsMatchIn(dn))
            }
            for (fk in FurnitureKind.entries) {
                val fn = GameWorldLocalization.furnitureKindName(lang, fk)
                assertTrue(fn.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse(arabicRegex.containsMatchIn(fn))
            }
            for (rk in allRoomKeys) {
                val rn = GameWorldLocalization.roomName(lang, rk)
                assertTrue(rn.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse("Arabic leaked into EN room $rk: $rn", arabicRegex.containsMatchIn(rn))
            }
            for (nid in allNoteIds) {
                val (t, b) = GameWorldLocalization.noteContent(lang, nid)
                assertTrue(t.isNotBlank() && b.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse("Arabic leaked into EN note $nid", arabicRegex.containsMatchIn("$t $b"))
            }
            for (tk in ToastKey.entries) {
                val msg = GameWorldLocalization.toast(lang, tk, "TestA", "TestB")
                assertTrue(msg.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse("Arabic leaked into EN toast $tk: $msg", arabicRegex.containsMatchIn(msg))
            }
            for (ek in EscapeEndingKind.entries) {
                val title = GameWorldLocalization.escapeEndingTitle(lang, ek)
                val milestones = GameWorldLocalization.escapeRouteMilestones(lang, ek, PuzzleProgress())
                assertTrue(title.isNotBlank() && milestones.isNotEmpty())
                if (lang == GameLanguage.EN) {
                    assertFalse(arabicRegex.containsMatchIn(title))
                    for ((m, _) in milestones) assertFalse(arabicRegex.containsMatchIn(m))
                }
            }
            for (day in 1..5) {
                val badge = GameWorldLocalization.dayShortBadge(lang, day)
                val heading = GameWorldLocalization.dayHeading(lang, day)
                val sub = GameWorldLocalization.dayTransitionSubtitle(lang, day, "Nosferatu")
                val hint = GameWorldLocalization.dayContinueHint(lang)
                assertTrue(badge.isNotBlank() && heading.isNotBlank() && sub.isNotBlank() && hint.isNotBlank())
                if (lang == GameLanguage.EN) {
                    assertFalse("Arabic leaked into EN 5-day strings", arabicRegex.containsMatchIn("$badge $heading $sub $hint"))
                }
            }
        }
    }

    @Test
    fun allFurnitureAndDecorPropsHaveZeroOverlapsAndProperInteriorFacing() {
        val furniture = ManorMap.initialFurniture()
        val hidingSpots = ManorMap.initialHidingSpots()
        val decor = ManorMap.DECOR_PROPS

        assertTrue("Palace must be richly furnished with >= 45 decorative props", decor.size >= 45)
        assertTrue("Palace must have >= 24 interactive containers/notes", furniture.size >= 24)

        // Verify all decorative props sit on valid non-wall tiles and no two SOLID floor props overlap each other
        for (i in decor.indices) {
            val a = decor[i]
            val (ax, az) = ManorMap.worldToTile(a.x, a.z)
            val ch = ManorMap.tileAt(a.floor, ax, az)
            assertTrue(
                "DecorProp ${a.id} at (${a.floor}, $ax, $az) sits inside solid wall '$ch'",
                ch != '#' && ch != 'W' && ch != 'R' && ch != 'X'
            )
            if (a.colliderRadius <= 0f) continue
            for (j in i + 1 until decor.size) {
                val b = decor[j]
                if (b.colliderRadius <= 0f || a.floor != b.floor) continue
                val dist = kotlin.math.hypot(a.x - b.x, a.z - b.z)
                assertTrue(
                    "Solid DecorProps ${a.id} and ${b.id} overlap on floor ${a.floor} (dist=$dist)",
                    dist >= 0.65f
                )
            }
        }

        // Verify no interactive furniture overlaps hiding spots, solid decor props, or other furniture
        for (i in furniture.indices) {
            val a = furniture[i]
            val (ax, az) = ManorMap.worldToTile(a.worldX, a.worldZ)
            val ch = ManorMap.tileAt(a.floor, ax, az)
            assertTrue("Furniture ${a.id} sits inside wall '$ch'", ch != '#' && ch != 'W' && ch != 'R')

            // Every drawer/cabinet/safe/red_safe front (+sin(yaw), +cos(yaw)) must open into open room space (NEVER into a wall!)
            if (a.kind == FurnitureKind.DRAWER || a.kind == FurnitureKind.CABINET ||
                a.kind == FurnitureKind.SAFE || a.kind == FurnitureKind.RED_SAFE
            ) {
                val frontX = a.worldX + sin(a.facingYaw) * 0.85f
                val frontZ = a.worldZ + cos(a.facingYaw) * 0.85f
                val (ftx, ftz) = ManorMap.worldToTile(frontX, frontZ)
                val frontCh = ManorMap.tileAt(a.floor, ftx, ftz)
                assertTrue(
                    "Furniture ${a.id} appears REVERSED — front opens into wall '$frontCh' at ($ftx,$ftz)",
                    frontCh != '#' && frontCh != 'W' && frontCh != 'R' && frontCh != 'X'
                )
            }

            for (j in i + 1 until furniture.size) {
                val b = furniture[j]
                if (a.floor != b.floor) continue
                val dist = kotlin.math.hypot(a.worldX - b.worldX, a.worldZ - b.worldZ)
                assertTrue("Furniture ${a.id} and ${b.id} overlap on floor ${a.floor} (dist=$dist)", dist >= 0.65f)
            }
            for (d in decor) {
                if (d.colliderRadius <= 0f || a.floor != d.floor) continue
                val dist = kotlin.math.hypot(a.worldX - d.x, a.worldZ - d.z)
                assertTrue("Furniture ${a.id} overlaps solid DecorProp ${d.id} on floor ${a.floor} (dist=$dist)", dist >= 0.65f)
            }
            for (h in hidingSpots) {
                if (a.floor != h.floor) continue
                val dist = kotlin.math.hypot(a.worldX - h.worldX, a.worldZ - h.worldZ)
                assertTrue("Furniture ${a.id} overlaps HidingSpot ${h.id} on floor ${a.floor} (dist=$dist)", dist >= 0.65f)
            }
        }

        for (h in hidingSpots) {
            val frontX = h.worldX + sin(h.lookYaw) * 0.85f
            val frontZ = h.worldZ + cos(h.lookYaw) * 0.85f
            val (ftx, ftz) = ManorMap.worldToTile(frontX, frontZ)
            val frontCh = ManorMap.tileAt(h.floor, ftx, ftz)
            assertTrue(
                "HidingSpot ${h.id} appears REVERSED — front faces wall '$frontCh'",
                frontCh != '#' && frontCh != 'W' && frontCh != 'R' && frontCh != 'X'
            )
        }
    }

    @Test
    fun floorNoiseTrapsAndSecondFloorSkeletonAreRemovedWhileOtherEnemiesRemain() {
        assertTrue("All unwanted floor sound traps must be removed", ManorMap.initialFloorTraps().isEmpty())
        val enemies = ManorMap.initialEnemies()
        assertFalse(
            "Floor 2 wandering skeleton (SKELETON_SECOND) must be removed",
            enemies.any { it.type == EnemyType.SKELETON_SECOND }
        )
        assertEquals(
            "All 7 Alpha 1 palace enemies plus Alpha 2 Giant Spider and Flying Nosferatu Ghosts must be present",
            setOf(
                EnemyType.NOSFERATU,
                EnemyType.OLD_ASSISTANT,
                EnemyType.SKELETON_MAIN,
                EnemyType.SKELETON_GARDEN,
                EnemyType.FAT_COOK,
                EnemyType.MAD_SCIENTIST,
                EnemyType.MINE_GIANT,
                EnemyType.MAZE_SPIDER,
                EnemyType.NOSFERATU_GHOST
            ),
            enemies.map { it.type }.toSet()
        )
        assertEquals(
            "Part 2 Dark Forest must contain exactly 3 flying glowing green Nosferatu Ghosts",
            3,
            enemies.count { it.type == EnemyType.NOSFERATU_GHOST && it.floor == ManorMap.FLOOR_DARK_FOREST }
        )
    }

    @Test
    fun redesignedPalaceRespectsThreeFloorSizeHierarchyAndUnobstructedCorridors() {
        val basementTiles = ManorMap.walkableTileCount(0, includeGarden = false)
        val secondFloorTiles = ManorMap.walkableTileCount(2, includeGarden = false)
        val mainInteriorTiles = ManorMap.walkableTileCount(1, includeGarden = false)
        val mainTotalTiles = ManorMap.walkableTileCount(1, includeGarden = true)

        assertTrue(
            "Basement ($basementTiles) must be smaller than Second/Kings' Floor ($secondFloorTiles)",
            basementTiles < secondFloorTiles
        )
        assertTrue(
            "Second/Kings' Floor ($secondFloorTiles) must be smaller than Main Floor interior ($mainInteriorTiles)",
            secondFloorTiles < mainInteriorTiles
        )
        assertTrue("Main Floor total ($mainTotalTiles) must exceed interior ($mainInteriorTiles)", mainTotalTiles > mainInteriorTiles)

        val doors = ManorMap.initialDoors()
        // Kings' Promenade (Floor 2, z = 7, x = 2..20) must be 100% walkable with ZERO furniture/prop blockers!
        for (tx in 2..20) {
            val (wx, wz) = ManorMap.tileCenter(tx, 7)
            assertTrue(
                "Kings' Promenade tile (2, $tx, 7) must be unobstructed for characters & player",
                ManorMap.isWalkable(2, wx, wz, 0.36f, doors)
            )
        }
        // Basement West Corridor (Floor 0, x = 8, z = 5..14) must be 100% walkable with ZERO blockers!
        for (tz in 5..14) {
            val (wx, wz) = ManorMap.tileCenter(8, tz)
            assertTrue(
                "Basement corridor tile (0, 8, $tz) must be unobstructed",
                ManorMap.isWalkable(0, wx, wz, 0.36f, doors)
            )
        }
    }

    @Test
    fun enemyPathfindingAndChaseRoutesCleanlyAroundDiningTables() {
        val doors = ManorMap.initialDoors()
        val puzzle = PuzzleProgress()
        val table = ManorMap.DINING_TABLES[1] // Floor 2 Royal Central Dining Table
        val startX = table.cx - table.width * 0.5f - 1.35f
        val startZ = table.cz
        val goalX = table.cx + table.width * 0.5f + 1.35f
        val goalZ = table.cz

        // 1. Sub-grid A* path must exist and route cleanly around the table's north or south end
        val subPath = GridPathfinder.findSubGridPath(
            startFloor = 2, startWorldX = startX, startWorldZ = startZ,
            goalFloor = 2, goalWorldX = goalX, goalWorldZ = goalZ,
            doors = doors, puzzle = puzzle,
            canChangeFloors = false, canOpenUnlockedDoors = true
        )
        assertTrue("Sub-grid A* must find a path around Royal Central Dining Table", subPath.size >= 4)

        val tableMinZ = table.cz - table.length * 0.5f
        val tableMaxZ = table.cz + table.length * 0.5f
        var wentAroundEnd = false
        for (wp in subPath) {
            val (wx, wz) = ManorMap.subCellCenter(wp.tx, wp.tz)
            assertTrue(
                "Every sub-grid waypoint ($wx, $wz) must be walkable and clear of the table collider",
                ManorMap.isWalkable(2, wx, wz, 0.36f, doors, puzzle, ignoreUnlockedDoors = true)
            )
            if (wz < tableMinZ || wz > tableMaxZ) {
                wentAroundEnd = true
            }
        }
        assertTrue("Sub-grid path must curve around north or south end of the dining table", wentAroundEnd)

        // 2. Simulate an enemy chasing a player standing directly on the opposite side of the dining table
        var cook = ManorMap.initialEnemies().first { it.type == EnemyType.FAT_COOK }.copy(
            floor = 2,
            x = startX,
            z = startZ,
            yaw = (PI * 0.5).toFloat(),
            aiState = EnemyAiState.CHASE,
            targetFloor = 2,
            targetX = goalX,
            targetZ = goalZ,
            path = emptyList(),
            pathRecalcTimer = 0f,
            chaseMemoryTimer = 10f
        )
        val player = PlayerState(floor = 2, x = goalX, z = goalZ, spawnGraceTimer = 0f)
        var crossedToPlayerSide = false
        var minDistToPlayer = Float.MAX_VALUE

        for (step in 0 until 260) { // ~13 seconds at 20Hz
            val res = EnemyAiEngine.update(
                dt = 0.05f,
                enemies = listOf(cook),
                batSwarms = emptyList(),
                player = player,
                doors = doors,
                puzzle = puzzle,
                noises = emptyList(),
                difficulty = DifficultyLevel.NORMAL,
                provokeScientistSignal = false
            )
            cook = res.enemies.first()
            val d = kotlin.math.hypot(cook.x - goalX, cook.z - goalZ)
            if (d < minDistToPlayer) minDistToPlayer = d
            if (cook.x > table.cx + table.width * 0.5f) {
                crossedToPlayerSide = true
            }
            if (res.caughtByEnemy != null || d < 1.3f) {
                crossedToPlayerSide = true
                break
            }
        }
        assertTrue(
            "Chasing enemy must navigate around the dining table to the player's side instead of getting stuck (minDist=$minDistToPlayer, finalPos=(${cook.x}, ${cook.z}))",
            crossedToPlayerSide && minDistToPlayer < 2.2f
        )
    }

    @Test
    fun needItemMessageIsLocalizedAcrossAllSixteenLanguages() {
        val arabicRegex = Regex("[\u0600-\u06FF]")
        assertEquals(
            "أحتاج إلى مفتاح الزنزانة",
            GameWorldLocalization.needItemMessage(GameLanguage.AR, GameWorldLocalization.itemName(GameLanguage.AR, ItemId.CELL_KEY))
        )
        assertEquals(
            "I need Cell Key",
            GameWorldLocalization.needItemMessage(GameLanguage.EN, GameWorldLocalization.itemName(GameLanguage.EN, ItemId.CELL_KEY))
        )
        for (lang in GameLanguage.entries) {
            val itemName = GameWorldLocalization.itemName(lang, ItemId.MOUNTAIN_GATE_KEY)
            val msg = GameWorldLocalization.needItemMessage(lang, itemName)
            assertTrue("needItemMessage must be non-blank and include item name in $lang", msg.isNotBlank() && msg.contains(itemName))
            if (lang == GameLanguage.EN) {
                assertFalse("Arabic leaked into EN needItemMessage: $msg", arabicRegex.containsMatchIn(msg))
            }
        }
    }

    @Test
    fun deathCutsceneKindRoutesEachEnemyToItsDedicatedEndingScene() {
        assertEquals(DeathCutsceneKind.GIANT_SWALLOW, DeathCutsceneKind.forEnemy(EnemyType.MINE_GIANT))
        assertEquals(DeathCutsceneKind.COOK_FEAST, DeathCutsceneKind.forEnemy(EnemyType.FAT_COOK))
        assertEquals(DeathCutsceneKind.BOMB_EXECUTION, DeathCutsceneKind.forEnemy(EnemyType.NOSFERATU))
        assertEquals(DeathCutsceneKind.BOMB_EXECUTION, DeathCutsceneKind.forEnemy(EnemyType.OLD_ASSISTANT))
        assertEquals(DeathCutsceneKind.BOMB_EXECUTION, DeathCutsceneKind.forEnemy(EnemyType.MAD_SCIENTIST))
        assertEquals(DeathCutsceneKind.BOMB_EXECUTION, DeathCutsceneKind.forEnemy(EnemyType.SKELETON_MAIN))
        assertEquals(DeathCutsceneKind.BOMB_EXECUTION, DeathCutsceneKind.forEnemy(EnemyType.SKELETON_GARDEN))
    }

    @Test
    fun firstLaunchSetupOpeningAndDeathCutscenesAreLocalizedInAllSixteenLanguages() {
        val arabicRegex = Regex("[\u0600-\u06FF]")
        for (lang in GameLanguage.entries) {
            val setupStrings = listOf(
                GameWorldLocalization.initialSetupTitle(lang),
                GameWorldLocalization.initialSetupSubtitle(lang),
                GameWorldLocalization.musicSettingLabel(lang),
                GameWorldLocalization.musicOnLabel(lang),
                GameWorldLocalization.musicOffLabel(lang),
                GameWorldLocalization.musicSfxPreservedHint(lang),
                GameWorldLocalization.confirmAndContinue(lang)
            )
            for (txt in setupStrings) {
                assertTrue("Setup string blank in $lang", txt.isNotBlank())
                if (lang == GameLanguage.EN) {
                    assertFalse("Arabic leaked into EN setup string: $txt", arabicRegex.containsMatchIn(txt))
                }
            }
            for (stage in 0..5) {
                val sub = GameWorldLocalization.introSubtitle(lang, stage)
                assertTrue("Opening cutscene stage $stage blank in $lang", sub.isNotBlank())
                if (lang == GameLanguage.EN) {
                    assertFalse("Arabic leaked into EN intro stage $stage: $sub", arabicRegex.containsMatchIn(sub))
                }
            }
            for (kind in DeathCutsceneKind.entries) {
                for (stage in 0..2) {
                    val sub = GameWorldLocalization.deathCutsceneSubtitle(lang, kind, stage)
                    assertTrue("Death cutscene $kind stage $stage blank in $lang", sub.isNotBlank())
                    if (lang == GameLanguage.EN) {
                        assertFalse("Arabic leaked into EN death cutscene $kind/$stage: $sub", arabicRegex.containsMatchIn(sub))
                    }
                }
            }
        }
    }

    @Test
    fun soundEngineStartsWithMusicDisabledAndSynthesizesAllEffectsCleanly() {
        val engine = SoundEngine()
        try {
            assertFalse(
                "SoundEngine must initialize with musicEnabled=false so ZERO music plays before first-launch setup",
                engine.musicEnabled
            )
            for (effect in SoundEffect.entries) {
                val pcm = engine.synthesize(effect)
                assertTrue("SoundEffect $effect must synthesize non-empty PCM", pcm.size >= 1000)
                val peak = pcm.maxOf { abs(it.toInt()) }
                assertTrue("SoundEffect $effect must have audible energy (peak=$peak)", peak >= 800)
                // Edge fade check ensures zero harsh start/end click artifacts
                assertTrue("SoundEffect $effect first sample must start near zero", abs(pcm.first().toInt()) < 450)
                assertTrue("SoundEffect $effect last sample must end near zero", abs(pcm.last().toInt()) < 450)
            }
        } finally {
            engine.release()
        }
    }

    @Test
    fun crouchOnlyShortcutsAllowCrouchingPlayerAndStrictlyBlockStandingAndEnemies() {
        val doors = ManorMap.initialDoors()
        val shortcuts = listOf(7 to 3, 7 to 10)
        for ((tx, tz) in shortcuts) {
            assertEquals("Floor 2 shortcut ($tx,$tz) must be marked 'c'", 'c', ManorMap.tileAt(2, tx, tz))
            val (wx, wz) = ManorMap.tileCenter(tx, tz)
            assertFalse(
                "Standing player must NOT pass through crouch-only wall shortcut ($tx,$tz)",
                ManorMap.isWalkable(2, wx, wz, 0.25f, doors, isCrouching = false)
            )
            assertTrue(
                "Crouching player MUST pass through crouch-only wall shortcut ($tx,$tz)",
                ManorMap.isWalkable(2, wx, wz, 0.25f, doors, isCrouching = true)
            )
            assertFalse(
                "Enemy pathfinder must NEVER traverse crouch-only wall shortcut ($tx,$tz)",
                GridPathfinder.isTilePassable(2, tx, tz, doors, PuzzleProgress(), canOpenUnlockedDoors = true, mineZoneOnly = false)
            )
        }
    }

    @Test
    fun expandedBackyardGardenHasThreeGothicNosferatuStatuesAndStaircaseARailingWithSingleDropGap() {
        val statueKinds = setOf(
            com.example.game.model.DecorKind.NOSFERATU_STATUE_1,
            com.example.game.model.DecorKind.NOSFERATU_STATUE_2,
            com.example.game.model.DecorKind.NOSFERATU_STATUE_3
        )
        val statues = ManorMap.DECOR_PROPS.filter { it.kind in statueKinds }
        assertEquals("Expanded garden must contain 3 gothic Nosferatu statues", 3, statues.size)
        assertTrue("All 3 statues must stand in Floor 1 expanded garden", statues.all { it.floor == 1 })
        assertTrue(
            "Expanded garden must reach East Statue Grove (tx=26, tz=6)",
            ManorMap.tileAt(1, 26, 6) == 'g' && ManorMap.tileAt(1, 27, 4) == 'g'
        )
        // Verify Staircase A safety railing blocks unsafe falls on the west rim while leaving ONE intentional east drop gap
        val dropCenterX = (ManorMap.STAIR_A_DROP_X_MIN + ManorMap.STAIR_A_DROP_X_MAX) * 0.5f
        val dropCenterZ = (ManorMap.STAIR_A_DROP_Z_MIN + ManorMap.STAIR_A_DROP_Z_MAX) * 0.5f
        assertTrue(
            "Intentional Staircase A drop gap must be detected at designated east gap",
            ManorMap.isStairDropPoint(1, dropCenterX, dropCenterZ)
        )
        assertTrue(
            "Intentional Staircase A drop gap must allow walking across at designated east gap",
            ManorMap.isWalkable(1, dropCenterX, dropCenterZ, 0.25f, ManorMap.initialDoors())
        )
        assertFalse(
            "Protected west side of Staircase A railing must block accidental falls",
            ManorMap.isWalkable(1, 9.95f * ManorMap.TILE_SIZE, 11.45f * ManorMap.TILE_SIZE, 0.28f, ManorMap.initialDoors())
        )
    }

    @Test
    fun ending3GenieQuestYellowMazeAndPart2DarkForestAreCompletelyReachableAndPlayable() {
        // 1. Verify Floor 3 Record Player, Lab Ancient Safe, Lower Genie Corridor, Lantern Altar, and 8 Yellow Maze Small Lamps
        val furniture = ManorMap.initialFurniture(0)
        assertTrue("Record Player must exist on Floor 3", furniture.any { it.id == "record_player_f3" && it.floor == 3 })
        assertTrue("Ancient Lab Safe must exist on Floor 0", furniture.any { it.id == "safe_lab_ancient" && it.floor == 0 })
        assertTrue("Lantern Altar Table must exist in Floor 0 Lower Corridor", furniture.any { it.id == "table_lantern_altar" && it.floor == 0 })
        assertEquals("4 hidden Clue Paintings must exist", 4, furniture.count { it.kind == FurnitureKind.CLUE_PAINTING })

        val items = ManorMap.initialWorldItems(0)
        val mazeLamps = items.filter { it.itemId == ItemId.SMALL_LAMP && it.floor == ManorMap.FLOOR_YELLOW_MAZE }
        assertEquals("Yellow Lamp Maze must contain exactly 8 Small Lamps", 8, mazeLamps.size)

        // Verify all 8 Small Lamps are reachable from Yellow Maze entry via BFS!
        val doors = ManorMap.initialDoors()
        val visited = HashSet<Pair<Int, Int>>()
        val q = ArrayDeque<Pair<Int, Int>>()
        val startMaze = ManorMap.MAZE_SPAWN_TILE
        visited.add(startMaze)
        q.add(startMaze)
        val dirs = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        while (q.isNotEmpty()) {
            val (cx, cz) = q.removeFirst()
            for ((dx, dz) in dirs) {
                val nx = cx + dx
                val nz = cz + dz
                if (ManorMap.tileAt(ManorMap.FLOOR_YELLOW_MAZE, nx, nz) in setOf('y', 'D', 'G')) {
                    if (visited.add(nx to nz)) q.add(nx to nz)
                }
            }
        }
        for (lamp in mazeLamps) {
            val tile = ManorMap.worldToTile(lamp.worldX, lamp.worldZ)
            assertTrue("Yellow Maze Small Lamp ${lamp.uid} at $tile must be reachable from maze entrance", tile in visited)
        }

        // 2. Verify Part 2 Dark Forest has Forest Knife, Exit Gate, and 3 Flying Ghosts that deal HP damage instead of instant capture
        assertTrue(
            "Forest Knife must spawn in Floor 5 Dark Forest",
            items.any { it.itemId == ItemId.FOREST_KNIFE && it.floor == ManorMap.FLOOR_DARK_FOREST }
        )
        assertTrue(
            "Forest Exit Gate must exist in Floor 5 Dark Forest",
            doors.any { it.id == DoorId.FOREST_EXIT_GATE && it.floor == ManorMap.FLOOR_DARK_FOREST }
        )
        val ghost = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU_GHOST }
        val forestPlayer = PlayerState(
            floor = ManorMap.FLOOR_DARK_FOREST,
            x = ghost.x + 0.5f,
            z = ghost.z,
            inPart2Forest = true,
            health = 100f,
            maxHealth = 100f,
            spawnGraceTimer = 0f
        )
        val ghostAttack = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(ghost),
            batSwarms = emptyList(),
            player = forestPlayer,
            doors = doors,
            puzzle = PuzzleProgress(),
            noises = emptyList(),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        assertTrue("Flying Nosferatu Ghost must deal HP damage hit in Part 2", ghostAttack.ghostDamageHit)
        assertEquals("Flying Nosferatu Ghost must NOT trigger instant manor capture", null, ghostAttack.caughtByEnemy)
    }

    @Test
    fun containerItemPhysicsAndAlpha2LocalizationHaveZeroLeaks() {
        // Container item world coordinates move cleanly with drawer openProgress
        val drawer = ManorMap.initialFurniture().first { it.kind == FurnitureKind.DRAWER }
        val (closedX, closedY, closedZ) = ManorMap.containerItemWorldPos(drawer.copy(openProgress = 0f))
        val (openX, openY, openZ) = ManorMap.containerItemWorldPos(drawer.copy(openProgress = 1f))
        val slideDist = kotlin.math.hypot(openX - closedX, openZ - closedZ)
        assertTrue("Opening drawer must smoothly carry contained item forward (slide=$slideDist)", slideDist > 0.25f)
        assertEquals("Contained item elevation stays seated cleanly on tray", closedY, openY, 0.001f)

        // Surface elevation rests cleanly on dining tables vs open floor
        val table = ManorMap.DINING_TABLES.first()
        assertTrue(
            "Dropped item over dining table must rest on tabletop (> 0.65m)",
            ManorMap.surfaceElevationAt(table.floor, table.cx, table.cz) >= 0.70f
        )
        val (openFloorX, openFloorZ) = ManorMap.tileCenter(11, 7)
        assertEquals(
            "Dropped item over clear floor must rest on floorBaseY + 0.04m",
            ManorMap.floorBaseY(2) + 0.04f,
            ManorMap.surfaceElevationAt(2, openFloorX, openFloorZ),
            0.01f
        )

        // Alpha 2 localization completeness across all 16 languages with zero Arabic leaks in EN
        val arabicRegex = Regex("[\u0600-\u06FF]")
        for (lang in GameLanguage.entries) {
            val alpha2Strings = listOf(
                GameWorldLocalization.betaComingMessage(lang),
                GameWorldLocalization.musicVolumeLabel(lang),
                GameWorldLocalization.sfxVolumeLabel(lang),
                GameWorldLocalization.cuteSpiderLabel(lang),
                GameWorldLocalization.cuteSpiderHint(lang),
                GameWorldLocalization.part2Title(lang),
                GameWorldLocalization.part2IntroSubtitle(lang),
                GameWorldLocalization.healthLabel(lang),
                GameWorldLocalization.slashLabel(lang),
                GameWorldLocalization.lampsCounterLabel(lang, 5),
                GameWorldLocalization.genieDialogue(lang, 3, false),
                GameWorldLocalization.genieDialogue(lang, 8, false),
                GameWorldLocalization.genieDialogue(lang, 8, true),
                GameWorldLocalization.part2GameOverTitle(lang),
                GameWorldLocalization.genieEscapeDesc(lang),
                GameWorldLocalization.part2VictoryDesc(lang)
            )
            for (txt in alpha2Strings) {
                assertTrue("Alpha 2 string blank in $lang", txt.isNotBlank())
                if (lang == GameLanguage.EN) {
                    assertFalse("Arabic leaked into EN Alpha 2 string: $txt", arabicRegex.containsMatchIn(txt))
                }
            }
        }
    }

    @Test
    fun allPaintingsAndSignsAreClearOfDoorsAndBlockingFurniture() {
        data class WallArtEntry(val id: String, val floor: Int, val x: Float, val z: Float)

        val wallArt = mutableListOf<WallArtEntry>()
        for (f in ManorMap.initialFurniture()) {
            if (f.kind == FurnitureKind.CLUE_PAINTING) {
                wallArt += WallArtEntry(f.id, f.floor, f.worldX, f.worldZ)
            }
        }
        for (dp in ManorMap.DECOR_PROPS) {
            if (dp.kind == DecorKind.WALL_PAINTING || dp.kind == DecorKind.WALL_CLUE_SIGN) {
                wallArt += WallArtEntry(dp.id, dp.floor, dp.x, dp.z)
            }
        }

        val doors = ManorMap.initialDoors()
        val tallFurnitureKinds = setOf(
            FurnitureKind.CABINET,
            FurnitureKind.SAFE,
            FurnitureKind.RED_SAFE,
            FurnitureKind.LAB_SAFE,
            FurnitureKind.BOOKSHELF_SECRET,
            FurnitureKind.ALPHA2_SIGN
        )
        val tallDecorKinds = setOf(
            DecorKind.ROYAL_BED,
            DecorKind.VELVET_SOFA,
            DecorKind.GRANDFATHER_CLOCK,
            DecorKind.GOTHIC_PILLAR,
            DecorKind.FLOOR_CANDELABRA,
            DecorKind.KITCHEN_STOVE
        )
        val furniture = ManorMap.initialFurniture()
        val wardrobes = ManorMap.initialHidingSpots()

        for (art in wallArt) {
            val tile = ManorMap.worldToTile(art.x, art.z)
            val tileCh = ManorMap.tileAt(art.floor, tile.first, tile.second)
            assertFalse(
                "Wall art ${art.id} sits on door/gate tile ($tileCh) at (${art.floor}, ${tile.first}, ${tile.second})",
                tileCh == 'D' || tileCh == 'G'
            )
            for (door in doors) {
                if (door.floor != art.floor) continue
                val (dx, dz) = ManorMap.tileCenter(door.gridX, door.gridZ)
                val dist = kotlin.math.hypot(art.x - dx, art.z - dz)
                assertTrue(
                    "Wall art ${art.id} is too close ($dist m) to door ${door.id}",
                    dist > 1.25f
                )
            }
            for (w in wardrobes) {
                if (w.floor != art.floor) continue
                val dist = kotlin.math.hypot(art.x - w.worldX, art.z - w.worldZ)
                assertTrue(
                    "Wall art ${art.id} overlaps wardrobe ${w.id} (dist=$dist)",
                    dist > 1.15f
                )
            }
            for (furn in furniture) {
                if (furn.floor != art.floor || furn.kind !in tallFurnitureKinds) continue
                val dist = kotlin.math.hypot(art.x - furn.worldX, art.z - furn.worldZ)
                assertTrue(
                    "Wall art ${art.id} overlaps tall furniture ${furn.id} (dist=$dist)",
                    dist > 1.05f
                )
            }
            for (dp in ManorMap.DECOR_PROPS) {
                if (dp.floor != art.floor || dp.kind !in tallDecorKinds) continue
                val dist = kotlin.math.hypot(art.x - dp.x, art.z - dp.z)
                assertTrue(
                    "Wall art ${art.id} overlaps decor ${dp.id} (dist=$dist)",
                    dist > 1.00f
                )
            }
            for (shelf in ManorMap.LIBRARY_SHELVES) {
                if (shelf.floor != art.floor) continue
                val dx = kotlin.math.max(0f, abs(art.x - shelf.x) - shelf.sx * 0.5f)
                val dz = kotlin.math.max(0f, abs(art.z - shelf.z) - shelf.sz * 0.5f)
                val dist = kotlin.math.hypot(dx, dz)
                assertTrue(
                    "Wall art ${art.id} is blocked behind library shelf (dist=$dist)",
                    dist > 0.35f
                )
            }
        }

        // No two paintings / wall clue signs collide with each other
        for (i in wallArt.indices) {
            for (j in i + 1 until wallArt.size) {
                val a = wallArt[i]
                val b = wallArt[j]
                if (a.floor != b.floor) continue
                val dist = kotlin.math.hypot(a.x - b.x, a.z - b.z)
                assertTrue(
                    "Wall arts ${a.id} and ${b.id} overlap on floor ${a.floor} (dist=$dist)",
                    dist > 1.35f
                )
            }
        }
    }

    @Test
    fun noUnwantedFurnitureOrPropColliderOverlaps() {
        data class LabeledBox(
            val label: String,
            val floor: Int,
            val minX: Float,
            val maxX: Float,
            val minZ: Float,
            val maxZ: Float
        )

        val boxes = mutableListOf<LabeledBox>()
        for (dt in ManorMap.DINING_TABLES) {
            val hx = dt.width * 0.5f + 0.44f
            val hz = dt.length * 0.5f + 0.14f
            boxes += LabeledBox("dining_table_${dt.floor}", dt.floor, dt.cx - hx, dt.cx + hx, dt.cz - hz, dt.cz + hz)
        }
        for ((idx, sh) in ManorMap.LIBRARY_SHELVES.withIndex()) {
            boxes += LabeledBox("library_shelf_$idx", sh.floor, sh.x - sh.sx * 0.5f, sh.x + sh.sx * 0.5f, sh.z - sh.sz * 0.5f, sh.z + sh.sz * 0.5f)
        }
        for (f in ManorMap.initialFurniture()) {
            if (f.kind == FurnitureKind.CLUE_PAINTING || f.kind == FurnitureKind.GENIE_NPC || f.kind == FurnitureKind.BETA_DOOR_SIGN) continue
            val (hx, hz) = when (f.kind) {
                FurnitureKind.DRAWER -> 0.40f to 0.25f
                FurnitureKind.CABINET -> 0.44f to 0.27f
                FurnitureKind.CHEST -> 0.44f to 0.26f
                FurnitureKind.SAFE, FurnitureKind.RED_SAFE, FurnitureKind.LAB_SAFE -> 0.44f to 0.34f
                FurnitureKind.BOOKSHELF_SECRET -> 0.58f to 0.28f
                FurnitureKind.LAB_APPARATUS -> 0.62f to 0.38f
                FurnitureKind.NOTE_STAND -> 0.26f to 0.24f
                FurnitureKind.ALPHA2_SIGN -> 0.60f to 0.16f
                FurnitureKind.RECORD_PLAYER -> 0.48f to 0.48f
                FurnitureKind.LANTERN_TABLE -> 0.52f to 0.42f
                else -> 0.30f to 0.30f
            }
            val swap = abs(sin(f.facingYaw)) > 0.7f
            val rx = if (swap) hz else hx
            val rz = if (swap) hx else hz
            boxes += LabeledBox("furn:${f.id}", f.floor, f.worldX - rx, f.worldX + rx, f.worldZ - rz, f.worldZ + rz)
        }
        for (h in ManorMap.initialHidingSpots()) {
            val swap = abs(sin(h.lookYaw)) > 0.7f
            val rx = if (swap) 0.34f else 0.54f
            val rz = if (swap) 0.54f else 0.34f
            boxes += LabeledBox("wardrobe:${h.id}", h.floor, h.worldX - rx, h.worldX + rx, h.worldZ - rz, h.worldZ + rz)
        }
        for (dp in ManorMap.DECOR_PROPS) {
            if (dp.colliderRadius <= 0.05f) continue
            val (hx, hz) = ManorMap.decorHalfExtents(dp.kind, dp.yaw, dp.colliderRadius)
            boxes += LabeledBox("decor:${dp.id}", dp.floor, dp.x - hx, dp.x + hx, dp.z - hz, dp.z + hz)
        }

        for (i in boxes.indices) {
            for (j in i + 1 until boxes.size) {
                val a = boxes[i]
                val b = boxes[j]
                if (a.floor != b.floor) continue
                val ox = kotlin.math.min(a.maxX, b.maxX) - kotlin.math.max(a.minX, b.minX)
                val oz = kotlin.math.min(a.maxZ, b.maxZ) - kotlin.math.max(a.minZ, b.minZ)
                assertFalse(
                    "Collider overlap on floor ${a.floor}: ${a.label} overlaps ${b.label} (ox=$ox, oz=$oz)",
                    ox > 0.05f && oz > 0.05f
                )
            }
        }

        // Critical crawlholes & Floor 3 Beta Door 2 must be unobstructed
        val criticalClearPoints = listOf(
            Triple(2, 7, 3),
            Triple(2, 7, 10),
            Triple(3, 16, 6)
        )
        for ((f, tx, tz) in criticalClearPoints) {
            val (cx, cz) = ManorMap.tileCenter(tx, tz)
            for (b in boxes) {
                if (b.floor != f) continue
                val dx = kotlin.math.max(0f, kotlin.math.max(b.minX - cx, cx - b.maxX))
                val dz = kotlin.math.max(0f, kotlin.math.max(b.minZ - cz, cz - b.maxZ))
                val dist = kotlin.math.hypot(dx, dz)
                assertTrue(
                    "Obstacle ${b.label} blocks critical passage ($f, $tx, $tz) (dist=$dist)",
                    dist > 0.35f
                )
            }
        }
    }

    @Test
    fun enemiesSeeAcrossStaircasesAndPatrolThirdFloor() {
        val doors = ManorMap.initialDoors()
        val enemies = ManorMap.initialEnemies()
        val nosferatu = enemies.first { it.id == "nosferatu" }
        val assistant = enemies.first { it.id == "old_assistant" }

        assertTrue(
            "Nosferatu patrol must include Floor 3 waypoints",
            nosferatu.waypoints.any { it.floor == ManorMap.FLOOR_THIRD }
        )
        assertTrue(
            "Old Assistant patrol must include Floor 3 waypoints",
            assistant.waypoints.any { it.floor == ManorMap.FLOOR_THIRD }
        )

        // Sub-grid A* routes cleanly from Floor 2 corridor across Stair C onto Floor 3
        val (f2Sx, f2Sz) = ManorMap.tileCenter(11, 8)
        val (f3Gx, f3Gz) = ManorMap.tileCenter(11, 15)
        val f2ToF3 = GridPathfinder.findSubGridPath(
            startFloor = 2, startWorldX = f2Sx, startWorldZ = f2Sz,
            goalFloor = ManorMap.FLOOR_THIRD, goalWorldX = f3Gx, goalWorldZ = f3Gz,
            doors = doors,
            puzzle = PuzzleProgress(),
            canChangeFloors = true,
            canOpenUnlockedDoors = true
        )
        assertTrue("Pathfinder must route from Floor 2 to Floor 3 via Stair C", f2ToF3.size >= 4)
        assertEquals(ManorMap.FLOOR_THIRD, f2ToF3.last().floor)

        // Cross-floor vision on Staircase A: enemy at (1, 11, 13) looking north sees player on Stair A at (0, 10, 11)
        val (ex1, ez1) = ManorMap.tileCenter(11, 13)
        val (px1, pz1) = ManorMap.tileCenter(10, 11)
        val stairAWatcher = nosferatu.copy(
            floor = 1, x = ex1, z = ez1, yaw = 0f,
            aiState = EnemyAiState.PATROL, alertLevel = 0f,
            chaseMemoryTimer = 0f
        )
        val stairAPlayer = PlayerState(
            floor = 0, x = px1, z = pz1, isHiding = false, spawnGraceTimer = 0f
        )
        val stairARes = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(stairAWatcher),
            batSwarms = emptyList(),
            player = stairAPlayer,
            doors = doors,
            puzzle = PuzzleProgress(),
            noises = emptyList(),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        assertEquals(
            "Enemy near Stair A on Floor 1 must spot player on Stair A (Floor 0)",
            EnemyAiState.CHASE,
            stairARes.enemies.first().aiState
        )

        // Cross-floor vision on Staircase C: Nosferatu on Floor 3 (3, 11, 13) looking north sees player ascending Stair C at (2, 11, 12)
        val (ex3, ez3) = ManorMap.tileCenter(11, 13)
        val (px3, pz3) = ManorMap.tileCenter(11, 12)
        val stairCWatcher = nosferatu.copy(
            floor = ManorMap.FLOOR_THIRD, x = ex3, z = ez3, yaw = 0f,
            aiState = EnemyAiState.PATROL, alertLevel = 0f,
            chaseMemoryTimer = 0f
        )
        val stairCPlayer = PlayerState(
            floor = 2, x = px3, z = pz3, isHiding = false, spawnGraceTimer = 0f
        )
        val stairCRes = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(stairCWatcher),
            batSwarms = emptyList(),
            player = stairCPlayer,
            doors = doors,
            puzzle = PuzzleProgress(),
            noises = emptyList(),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        assertEquals(
            "Nosferatu on Floor 3 must spot player climbing Stair C (Floor 2)",
            EnemyAiState.CHASE,
            stairCRes.enemies.first().aiState
        )
    }

    @Test
    fun nosferatuAndAllCreaturesPlayOneShotSpotScreamAndRearmOnlyAfterLosingPlayer() {
        val doors = ManorMap.initialDoors()
        val puzzle = PuzzleProgress()

        val (nx, nz) = ManorMap.tileCenter(11, 7)
        val (px, pz) = ManorMap.tileCenter(13, 7)
        var nosf = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }.copy(
            floor = 2,
            x = nx,
            z = nz,
            yaw = (PI * 0.5).toFloat(),
            headYaw = 0f,
            aiState = EnemyAiState.PATROL,
            hasSpottedScreamPlayed = false,
            reactionTimer = 0f,
            chaseMemoryTimer = 0f
        )
        val visiblePlayer = PlayerState(floor = 2, x = px, z = pz, isHiding = false, spawnGraceTimer = 0f)

        // 1. First sight -> emits EnemyType.NOSFERATU ONCE and sets hasSpottedScreamPlayed = true
        val firstSight = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(nosf),
            batSwarms = emptyList(),
            player = visiblePlayer,
            doors = doors,
            puzzle = puzzle,
            noises = emptyList(),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        nosf = firstSight.enemies.first()
        assertEquals(EnemyAiState.CHASE, nosf.aiState)
        assertTrue("Nosferatu must emit spot scream ONCE on spotting player", EnemyType.NOSFERATU in firstSight.spotSfxEnemies)
        assertTrue("hasSpottedScreamPlayed flag must latch true", nosf.hasSpottedScreamPlayed)

        // 2. Subsequent ticks mid-chase -> spotSfxEnemies MUST remain empty
        for (tick in 0 until 20) {
            val followTick = EnemyAiEngine.update(
                dt = 0.05f,
                enemies = listOf(nosf),
                batSwarms = emptyList(),
                player = visiblePlayer,
                doors = doors,
                puzzle = puzzle,
                noises = emptyList(),
                difficulty = DifficultyLevel.NORMAL,
                provokeScientistSignal = false
            )
            nosf = followTick.enemies.first()
            assertTrue("Mid-chase tick $tick must NEVER repeat spot scream", followTick.spotSfxEnemies.isEmpty())
            assertEquals(EnemyAiState.CHASE, nosf.aiState)
        }

        // 3. Player disappears to Floor 1 so Nosferatu loses the player -> exits CHASE & re-arms
        val hiddenOnFloor1 = PlayerState(floor = 1, x = px, z = pz, isHiding = false, spawnGraceTimer = 0f)
        for (step in 0 until 260) {
            val lostRes = EnemyAiEngine.update(
                dt = 0.05f,
                enemies = listOf(nosf),
                batSwarms = emptyList(),
                player = hiddenOnFloor1,
                doors = doors,
                puzzle = puzzle,
                noises = emptyList(),
                difficulty = DifficultyLevel.NORMAL,
                provokeScientistSignal = false
            )
            nosf = lostRes.enemies.first()
            if (nosf.aiState != EnemyAiState.CHASE && !nosf.hasSpottedScreamPlayed) break
        }
        assertFalse("After losing player, hasSpottedScreamPlayed must reset to false", nosf.hasSpottedScreamPlayed)
        assertNotEquals(EnemyAiState.CHASE, nosf.aiState)

        // 4. Nosferatu spots player again -> screams ONCE again
        nosf = nosf.copy(floor = 2, x = nx, z = nz, yaw = (PI * 0.5).toFloat(), headYaw = 0f)
        val respot = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(nosf),
            batSwarms = emptyList(),
            player = visiblePlayer,
            doors = doors,
            puzzle = puzzle,
            noises = emptyList(),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        assertTrue("Re-spotting player after losing him must emit spot scream ONCE again", EnemyType.NOSFERATU in respot.spotSfxEnemies)

        // 5. Verify Mine Giant emits one-shot scream on initial sound alert without repeating
        val giant = ManorMap.initialEnemies().first { it.type == EnemyType.MINE_GIANT }
        val (gnx, gnz) = ManorMap.tileCenter(6, 3)
        val giantAlert = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = listOf(giant),
            batSwarms = emptyList(),
            player = PlayerState(floor = 0, x = gnx, z = gnz, isCrouching = true),
            doors = doors,
            puzzle = puzzle,
            noises = listOf(NoiseEvent(floor = 0, x = gnx, z = gnz, radius = 19f, loudness = 0.85f)),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        assertTrue("Mine Giant must emit one-shot roar when alerted from patrol", EnemyType.MINE_GIANT in giantAlert.spotSfxEnemies)
        val giantFollow = EnemyAiEngine.update(
            dt = 0.05f,
            enemies = giantAlert.enemies,
            batSwarms = emptyList(),
            player = PlayerState(floor = 0, x = gnx, z = gnz, isCrouching = true),
            doors = doors,
            puzzle = puzzle,
            noises = listOf(NoiseEvent(floor = 0, x = gnx, z = gnz, radius = 19f, loudness = 0.85f)),
            difficulty = DifficultyLevel.NORMAL,
            provokeScientistSignal = false
        )
        assertTrue("Mine Giant must NOT repeat scream on subsequent investigation ticks", giantFollow.spotSfxEnemies.isEmpty())
    }

    @Test
    fun upgradedDoorDrawerThrowAndVampireScreamSfxSynthesizeCleanly() {
        val engine = SoundEngine()
        try {
            val prioritySfx = listOf(
                SoundEffect.NOSFERATU_VAMPIRE_SCREAM,
                SoundEffect.DOOR_CREAK,
                SoundEffect.DOOR_SLAM,
                SoundEffect.DRAWER_OPEN,
                SoundEffect.CHEST_OPEN,
                SoundEffect.PEBBLE_TOSS,
                SoundEffect.GRAMOPHONE_PLAY
            )
            for (sfx in prioritySfx) {
                val pcm = engine.synthesize(sfx)
                assertTrue("$sfx must synthesize substantial waveform", pcm.size >= 4000)
                val peak = pcm.maxOf { abs(it.toInt()) }
                assertTrue("$sfx peak ($peak) must be crisp and audible", peak >= 3000)
                assertTrue("$sfx must fade in without click", abs(pcm.first().toInt()) < 450)
                assertTrue("$sfx must fade out without click", abs(pcm.last().toInt()) < 450)
            }
        } finally {
            engine.release()
        }
    }

    @Test
    fun nosferatuChamberDoorApproachesAndWallPaintingsAreCompletelyClear() {
        val doors = ManorMap.initialDoors()
        val chamberDoor = doors.first { it.id == DoorId.NOSFERATU_CHAMBER_DOOR }
        assertEquals(2, chamberDoor.floor)
        assertEquals(18, chamberDoor.gridX)
        assertEquals(8, chamberDoor.gridZ)

        // Both sides of Nosferatu's Chamber Door ((18,7) promenade & (18,9) inside chamber) must be walkable
        val openDoors = doors.map { if (it.id == DoorId.NOSFERATU_CHAMBER_DOOR) it.copy(isOpen = true, openProgress = 1f) else it }
        val (frontX, frontZ) = ManorMap.tileCenter(18, 7)
        val (doorX, doorZ) = ManorMap.tileCenter(18, 8)
        val (insideX, insideZ) = ManorMap.tileCenter(18, 9)
        assertTrue("Promenade side before Nosferatu chamber door must be walkable", ManorMap.isWalkable(2, frontX, frontZ, 0.25f, openDoors))
        assertTrue("Opened Nosferatu chamber door doorway must be walkable", ManorMap.isWalkable(2, doorX, doorZ, 0.25f, openDoors))
        assertTrue("Chamber side immediately inside Nosferatu door must be walkable", ManorMap.isWalkable(2, insideX, insideZ, 0.25f, openDoors))

        // No Floor 2 painting or blocking furniture prop may overlap the doorway tile (18, 8)
        for (dp in ManorMap.DECOR_PROPS) {
            if (dp.floor != 2) continue
            val dist = kotlin.math.hypot(dp.x - doorX, dp.z - doorZ)
            assertTrue("Floor 2 decor ${dp.id} sits too close ($dist m) to Nosferatu chamber door", dist > 2.4f)
        }
    }

    @Test
    fun restoredMusicEngineSynthesizesCleanlyAt44100HzWithZeroChirpingSpikes() {
        val engine = SoundEngine()
        try {
            engine.musicEnabled = true
            engine.musicVolume = 0.85f
            engine.sfxVolume = 0.90f
            // Drive main menu music, exploration, and chase state transitions without throwing
            engine.updateMusicState(
                mode = com.example.game.model.GameScreenMode.TITLE,
                floor = 2,
                isChasing = false,
                nosferatuChasing = false,
                danger = 0f
            )
            engine.updateMusicState(
                mode = com.example.game.model.GameScreenMode.PLAYING,
                floor = 2,
                isChasing = true,
                nosferatuChasing = true,
                danger = 0.95f
            )

            // High-frequency metallic drop / water / wind SFX must remain slew-bounded (no 44.1 kHz ultrasonic chirp/ringing)
            val checkedEffects = listOf(
                SoundEffect.KEY_DROP,
                SoundEffect.WIND_GUST,
                SoundEffect.DOOR_CREAK,
                SoundEffect.DOOR_SLAM,
                SoundEffect.NOSFERATU_VAMPIRE_SCREAM,
                SoundEffect.GRAMOPHONE_PLAY
            )
            for (sfx in checkedEffects) {
                val pcm = engine.synthesize(sfx)
                assertTrue("$sfx at 44.1kHz must produce crisp waveform", pcm.size >= 4000)
                var maxStepDelta = 0
                for (i in 1 until pcm.size) {
                    val d = abs(pcm[i].toInt() - pcm[i - 1].toInt())
                    if (d > maxStepDelta) maxStepDelta = d
                }
                assertTrue(
                    "$sfx step delta ($maxStepDelta) exceeded anti-chirp limit",
                    maxStepDelta < 22000
                )
            }
        } finally {
            engine.release()
        }
    }
}




