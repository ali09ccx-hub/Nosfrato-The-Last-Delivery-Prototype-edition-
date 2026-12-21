package com.example

import com.example.game.ai.EnemyAiEngine
import com.example.game.ai.GridPathfinder
import com.example.game.audio.SoundEffect
import com.example.game.audio.SoundEngine
import com.example.game.i18n.GameStrings
import com.example.game.i18n.GameWorldLocalization
import com.example.game.i18n.ToastKey
import com.example.game.model.BETA_010_ACTIVE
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
import com.example.game.model.MAX_INVENTORY_SIZE
import com.example.game.model.PlayerState
import com.example.game.model.PuzzleProgress
import com.example.game.world.EscapeEndingKind
import com.example.game.world.ManorMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.max
import kotlin.math.sin

class NosferatuGameTest {

    @Test
    fun beta010FlagAndDefaultsMatchUserRequirements() {
        assertTrue("BETA_010_ACTIVE must be enabled", BETA_010_ACTIVE)
        val defaults = com.example.game.model.GameSettings()
        assertEquals("Default graphics must be HIGH", GraphicsQuality.HIGH, defaults.graphicsQuality)
        assertEquals("Default shaderQuality must be High (3)", 3, defaults.shaderQuality)
        assertEquals("Default resolutionIndex must be 1280x720 (1)", 1, defaults.resolutionIndex)
        assertEquals("Default target FPS must be 60", 60, defaults.targetFps)
        assertEquals("Player carry cap must stay 1", 1, MAX_INVENTORY_SIZE)
    }

    @Test
    fun gridDimensionsAndDoorsMatchMarkersExactly() {
        assertEquals(36, ManorMap.MAP_WIDTH)
        assertEquals(26, ManorMap.MAP_HEIGHT)
        for (f in 0 until ManorMap.FLOOR_COUNT) {
            assertEquals("Floor $f row count must equal MAP_HEIGHT", ManorMap.MAP_HEIGHT, ManorMap.GRIDS[f].size)
            for (z in 0 until ManorMap.MAP_HEIGHT) {
                assertEquals(
                    "Floor $f row $z length must equal MAP_WIDTH",
                    ManorMap.MAP_WIDTH,
                    ManorMap.GRIDS[f][z].length
                )
            }
        }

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
    fun exactNineToolsZeroWeaponsAcrossAllFourPresetsAndBfsSolvableGateEnding() {
        val expectedTools = setOf(
            ItemId.LIBRARY_KEY,
            ItemId.STORAGE_B_KEY,
            ItemId.MOUNTAIN_GATE_KEY,
            ItemId.RUSTED_CROWBAR,
            ItemId.MECHANICAL_HANDLE,
            ItemId.HIGH_VOLTAGE_FUSE,
            ItemId.BLUE_KEY,
            ItemId.RED_KEY,
            ItemId.GREEN_KEY
        )
        val forbiddenWeapons = setOf(
            ItemId.WOODEN_TRANQ_GUN,
            ItemId.WOODEN_DART,
            ItemId.FOREST_KNIFE
        )

        assertEquals(4, ManorMap.ITEM_PRESET_COUNT)
        val layouts = mutableSetOf<Map<ItemId, String?>>()

        for (preset in 0 until ManorMap.ITEM_PRESET_COUNT) {
            val items = ManorMap.initialWorldItems(preset)
            assertEquals("Preset $preset must spawn exact 9 tools", 9, items.size)
            assertEquals("Preset $preset tool set mismatch", expectedTools, items.map { it.itemId }.toSet())
            assertTrue("Preset $preset must contain ZERO weapons", items.none { it.itemId in forbiddenWeapons })
            layouts += items.associate { it.itemId to it.containerFurnitureId }

            var doors = ManorMap.initialDoors()
            var puzzle = PuzzleProgress()
            val furniture = ManorMap.initialFurniture(preset)
            val ownedItems = mutableSetOf<ItemId>()

            fun reachableTiles(): Set<FloorWaypoint> {
                val start = FloorWaypoint(
                    ManorMap.PLAYER_SPAWN_FLOOR,
                    ManorMap.PLAYER_SPAWN_TILE.first,
                    ManorMap.PLAYER_SPAWN_TILE.second
                )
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
                        if (GridPathfinder.isTilePassable(
                                cur.floor, nx, nz, doors, puzzle,
                                canOpenUnlockedDoors = true, mineZoneOnly = false,
                                allowCrouchHoles = true
                            )
                        ) {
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

            fun isAdjacentToReach(reach: Set<FloorWaypoint>, floor: Int, tx: Int, tz: Int): Boolean =
                listOf(0 to 0, 1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dz) ->
                    FloorWaypoint(floor, tx + dx, tz + dz) in reach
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
                    if (canOpenFurn && isAdjacentToReach(reach, item.floor, itx, itz)) {
                        ownedItems += item.itemId
                        when (furn?.kind) {
                            FurnitureKind.BLUE_SAFE -> puzzle = puzzle.copy(blueSafeOpened = true)
                            FurnitureKind.RED_SAFE -> puzzle = puzzle.copy(redSafeOpened = true)
                            FurnitureKind.GREEN_SAFE -> puzzle = puzzle.copy(greenSafeOpened = true)
                            else -> Unit
                        }
                        progressed = true
                    }
                }

                // Fuse -> Generator -> fencePowered
                val (gx, gz) = ManorMap.GIANT_GENERATOR_TILE
                if (!puzzle.fencePowered &&
                    ItemId.HIGH_VOLTAGE_FUSE in ownedItems &&
                    isAdjacentToReach(reach, ManorMap.FLOOR_MAIN, gx, gz)
                ) {
                    puzzle = puzzle.copy(generatorFuseInserted = true, fencePowered = true)
                    progressed = true
                }

                doors = doors.map { d ->
                    if (d.isBetaLocked) return@map d
                    if (!isAdjacentToReach(reach, d.floor, d.gridX, d.gridZ)) return@map d
                    when {
                        d.isElectricFence && d.isLocked -> {
                            if (puzzle.fencePowered && ItemId.MECHANICAL_HANDLE in ownedItems) {
                                puzzle = puzzle.copy(fenceOpened = true, mountainHandleInstalled = true)
                                progressed = true
                                d.copy(isLocked = false, isOpen = true)
                            } else d
                        }
                        d.isMountainGate && d.isLocked -> {
                            if (puzzle.fencePowered && puzzle.fenceOpened && ItemId.MOUNTAIN_GATE_KEY in ownedItems) {
                                puzzle = puzzle.copy(gateUnlocked = true, mountainGateUnlocked = true)
                                progressed = true
                                d.copy(isLocked = false, isOpen = true)
                            } else d
                        }
                        (d.isLocked || d.isMetalBarred) && (d.requiredKey == null || d.requiredKey in ownedItems) -> {
                            progressed = true
                            d.copy(isLocked = false, isMetalBarred = false, isOpen = true)
                        }
                        else -> d
                    }
                }
            }

            val finalReach = reachableTiles()
            val (mgx, mgz) = ManorMap.MOUNTAIN_GATE_TILE
            assertTrue("Preset $preset: Electric Fence must be powered", puzzle.fencePowered)
            assertTrue("Preset $preset: Electric Fence gate must open", puzzle.fenceOpened)
            assertTrue("Preset $preset: Main Exit Gate must unlock", puzzle.gateUnlocked)
            assertTrue("Preset $preset: Main Exit Gate tile must be reachable", FloorWaypoint(ManorMap.FLOOR_MAIN, mgx, mgz) in finalReach)
            assertTrue("Preset $preset: All 3 colored safes must be openable", puzzle.blueSafeOpened && puzzle.redSafeOpened && puzzle.greenSafeOpened)
            assertEquals("Preset $preset: All 9 tools must be obtainable", expectedTools, ownedItems)
        }

        assertEquals("All 4 item presets must have distinct layouts", 4, layouts.size)
    }

    @Test
    fun exactThreeActiveEnemiesAreStrictlyZoneIsolated() {
        val enemies = ManorMap.initialEnemies()
        assertEquals("Beta 0.10 must have exact 3 active enemies", 3, enemies.size)
        assertEquals(
            setOf(EnemyType.NOSFERATU, EnemyType.GUEST_WORKER, EnemyType.SKELETON_GARDEN),
            enemies.map { it.type }.toSet()
        )

        val nosf = enemies.first { it.type == EnemyType.NOSFERATU }
        val worker = enemies.first { it.type == EnemyType.GUEST_WORKER }
        val skel = enemies.first { it.type == EnemyType.SKELETON_GARDEN }

        assertTrue("Nosferatu must have manorOnly = true", nosf.manorOnly)
        assertTrue("Worker Dwarf must have guestHouseOnly = true", worker.guestHouseOnly)
        assertTrue("Skeleton must have frontGardenOnly = true", skel.frontGardenOnly)

        for (wp in nosf.waypoints) {
            assertTrue("Nosferatu wp $wp must stay inside Manor", ManorMap.isInManorTile(wp.floor, wp.tx, wp.tz))
        }
        for (wp in worker.waypoints) {
            assertTrue("Worker Dwarf wp $wp must stay inside Annex", ManorMap.isInGuestHouseTile(wp.floor, wp.tx, wp.tz))
        }
        for (wp in skel.waypoints) {
            assertTrue("Skeleton wp $wp must stay inside Front Garden", ManorMap.isInFrontGardenTile(wp.floor, wp.tx, wp.tz))
        }

        // Open all unlocked connecting doors and verify strict pathfinder isolation
        val openDoors = ManorMap.initialDoors().map { d ->
            if (!d.isBetaLocked && !d.isElectricFence && !d.isMountainGate) {
                d.copy(isLocked = false, isMetalBarred = false, isOpen = true, openProgress = 1f)
            } else d
        }
        // Nosferatu CAN exit the manor into the Front Garden, but NEVER enter Horse Stable or locked F2 chamber!
        assertTrue(
            "Nosferatu MUST be able to exit Manor into Front Garden",
            GridPathfinder.findPath(
                ManorMap.FLOOR_MAIN, 10, 8, ManorMap.FLOOR_MAIN, 10, 18,
                openDoors, PuzzleProgress(), canChangeFloors = true, canOpenUnlockedDoors = true, manorOnly = true
            ).isNotEmpty()
        )
        assertTrue(
            "Nosferatu must NEVER pathfind inside Detached Horse Stable",
            GridPathfinder.findPath(
                ManorMap.FLOOR_MAIN, 10, 8, ManorMap.FLOOR_MAIN, 30, 9,
                openDoors, PuzzleProgress(), canChangeFloors = true, canOpenUnlockedDoors = true, manorOnly = true
            ).isEmpty()
        )
        assertTrue(
            "Worker Dwarf must NEVER pathfind out of Horse Stable zone into Manor",
            GridPathfinder.findPath(
                ManorMap.FLOOR_MAIN, 30, 10, ManorMap.FLOOR_MAIN, 17, 12,
                openDoors, PuzzleProgress(), canChangeFloors = false, canOpenUnlockedDoors = true, guestHouseOnly = true
            ).isEmpty()
        )
        assertTrue(
            "Skeleton must NEVER pathfind inside Manor",
            GridPathfinder.findPath(
                ManorMap.FLOOR_MAIN, 10, 18, ManorMap.FLOOR_MAIN, 10, 8,
                openDoors, PuzzleProgress(), canChangeFloors = false, canOpenUnlockedDoors = true, frontGardenOnly = true
            ).isEmpty()
        )
    }

    @Test
    fun allSixCrouchHolesPassableOnlyWhenCrouchingAndBlockedForEnemies() {
        val doors = ManorMap.initialDoors()
        val crouchTiles = mutableListOf<Triple<Int, Int, Int>>()
        for (f in 0 until ManorMap.FLOOR_COUNT) {
            for (z in 0 until ManorMap.MAP_HEIGHT) {
                for (x in 0 until ManorMap.MAP_WIDTH) {
                    if (ManorMap.tileAt(f, x, z) == 'c') crouchTiles += Triple(f, x, z)
                }
            }
        }
        assertEquals("Beta 0.10 blueprint must have exact 6 crouch-only crawlholes", 6, crouchTiles.size)

        for ((f, tx, tz) in crouchTiles) {
            val (wx, wz) = ManorMap.tileCenter(tx, tz)
            assertFalse("Standing player must NOT pass ($f,$tx,$tz)", ManorMap.isWalkable(f, wx, wz, 0.25f, doors, isCrouching = false, isEnemy = false))
            assertTrue("Crouching player MUST pass ($f,$tx,$tz)", ManorMap.isWalkable(f, wx, wz, 0.25f, doors, isCrouching = true, isEnemy = false))
            assertFalse("Enemy must NOT pass ($f,$tx,$tz)", ManorMap.isWalkable(f, wx, wz, 0.25f, doors, isCrouching = true, isEnemy = true))
            assertFalse(
                "Pathfinder must NEVER route enemy through crawlhole ($f,$tx,$tz)",
                GridPathfinder.isTilePassable(f, tx, tz, doors, PuzzleProgress(), canOpenUnlockedDoors = true, mineZoneOnly = false)
            )
        }
    }

    @Test
    fun staircaseBConnectsFloorsAndNosferatuCoffinChamberIsSealedAndClearDoor() {
        assertTrue(
            "Staircase B must connect Floor 1 -> Floor 2",
            ManorMap.stairTransitionsFrom(ManorMap.FLOOR_MAIN, 8, 4).any { it.floor == ManorMap.FLOOR_KINGS }
        )
        assertTrue(
            "Staircase B must connect Floor 2 -> Floor 1",
            ManorMap.stairTransitionsFrom(ManorMap.FLOOR_KINGS, 8, 6).any { it.floor == ManorMap.FLOOR_MAIN }
        )

        val coffin = ManorMap.DECOR_PROPS.firstOrNull { it.kind == DecorKind.NOSFERATU_COFFIN }
        assertTrue("Nosferatu Chamber must contain NOSFERATU_COFFIN on Floor 2", coffin != null && coffin.floor == ManorMap.FLOOR_KINGS)
        assertTrue("Floor 2 Hobbies must contain GRAND_PIANO", ManorMap.DECOR_PROPS.any { it.kind == DecorKind.GRAND_PIANO && it.floor == ManorMap.FLOOR_KINGS })
        assertTrue("Main Floor Living Room must contain GOTHIC_FIREPLACE", ManorMap.DECOR_PROPS.any { it.kind == DecorKind.GOTHIC_FIREPLACE && it.floor == ManorMap.FLOOR_MAIN })

        val chamberDoor = ManorMap.initialDoors().first { it.id == DoorId.NOSFERATU_CHAMBER_DOOR }
        assertTrue("Nosferatu Chamber door MUST be sealed (betaLocked = true)", chamberDoor.isBetaLocked)
        val openNonBetaDoors = ManorMap.initialDoors().map { d ->
            if (!d.isBetaLocked) d.copy(isLocked = false, isMetalBarred = false, isOpen = true, openProgress = 1f) else d
        }
        assertTrue(
            "Nosferatu Chamber interior (16,4) must remain completely unreachable",
            GridPathfinder.findPath(
                ManorMap.FLOOR_KINGS, 8, 7, ManorMap.FLOOR_KINGS, 16, 4,
                openNonBetaDoors, PuzzleProgress(), canChangeFloors = false, canOpenUnlockedDoors = true, allowCrouchHoles = true
            ).isEmpty()
        )
        val (dx, dz) = ManorMap.tileCenter(chamberDoor.gridX, chamberDoor.gridZ)
        for (dp in ManorMap.DECOR_PROPS) {
            if (dp.floor != ManorMap.FLOOR_KINGS) continue
            val dist = hypot(dp.x - dx, dp.z - dz)
            if (dp.kind == DecorKind.CRIMSON_RUG) continue
            assertTrue("Floor 2 decor ${dp.id} sits too close ($dist m) to Nosferatu door", dist > 2.0f)
        }
    }

    @Test
    fun furnitureDecorAndWardrobesHaveZeroOverlapsAndValidFacing() {
        val furniture = ManorMap.initialFurniture()
        val hidingSpots = ManorMap.initialHidingSpots()
        val decor = ManorMap.DECOR_PROPS

        data class LabeledBox(val label: String, val floor: Int, val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)
        val boxes = mutableListOf<LabeledBox>()

        for (dt in ManorMap.DINING_TABLES) {
            boxes += LabeledBox("dining_${dt.floor}_${dt.cx}", dt.floor, dt.cx - dt.width * 0.46f, dt.cx + dt.width * 0.46f, dt.cz - dt.length * 0.46f, dt.cz + dt.length * 0.46f)
        }
        for ((idx, sh) in ManorMap.BOOKSHELVES.withIndex()) {
            boxes += LabeledBox("bookshelf_$idx", sh.floor, sh.x - sh.sx * 0.48f, sh.x + sh.sx * 0.48f, sh.z - sh.sz * 0.48f, sh.z + sh.sz * 0.48f)
        }
        for (f in furniture) {
            val (fx, fz) = ManorMap.worldToTile(f.worldX, f.worldZ)
            val ch = ManorMap.tileAt(f.floor, fx, fz)
            assertFalse("Furniture ${f.id} sits inside solid tile '$ch' at ($fx,$fz)", ManorMap.isSolidStaticTile(ch))

            if (f.kind == FurnitureKind.DRAWER || f.kind == FurnitureKind.CABINET ||
                f.kind == FurnitureKind.SAFE || f.kind == FurnitureKind.RED_SAFE ||
                f.kind == FurnitureKind.BLUE_SAFE || f.kind == FurnitureKind.GREEN_SAFE
            ) {
                val frontX = f.worldX + sin(f.facingYaw) * 0.85f
                val frontZ = f.worldZ + cos(f.facingYaw) * 0.85f
                val (ftx, ftz) = ManorMap.worldToTile(frontX, frontZ)
                assertFalse(
                    "Furniture ${f.id} front faces solid wall at ($ftx,$ftz)",
                    ManorMap.isSolidStaticTile(ManorMap.tileAt(f.floor, ftx, ftz))
                )
            }
            if (f.kind == FurnitureKind.GIANT_GENERATOR) continue
            val r = when (f.kind) {
                FurnitureKind.CABINET, FurnitureKind.SECURITY_CONSOLE -> 0.42f
                FurnitureKind.SAFE, FurnitureKind.RED_SAFE, FurnitureKind.BLUE_SAFE, FurnitureKind.GREEN_SAFE -> 0.40f
                else -> 0.34f
            }
            boxes += LabeledBox("furn:${f.id}", f.floor, f.worldX - r, f.worldX + r, f.worldZ - r, f.worldZ + r)
        }
        for (h in hidingSpots) {
            val frontX = h.worldX + sin(h.lookYaw) * 0.85f
            val frontZ = h.worldZ + cos(h.lookYaw) * 0.85f
            val (ftx, ftz) = ManorMap.worldToTile(frontX, frontZ)
            assertFalse("HidingSpot ${h.id} front faces wall at ($ftx,$ftz)", ManorMap.isSolidStaticTile(ManorMap.tileAt(h.floor, ftx, ftz)))
            boxes += LabeledBox("wardrobe:${h.id}", h.floor, h.worldX - 0.46f, h.worldX + 0.46f, h.worldZ - 0.46f, h.worldZ + 0.46f)
        }
        for (dp in decor) {
            val (dx, dz) = ManorMap.worldToTile(dp.x, dp.z)
            assertFalse("DecorProp ${dp.id} sits inside solid tile at ($dx,$dz)", ManorMap.isSolidStaticTile(ManorMap.tileAt(dp.floor, dx, dz)))
            if (dp.colliderRadius <= 0.05f) continue
            val (hx, hz) = ManorMap.decorHalfExtents(dp.kind, dp.yaw, dp.colliderRadius)
            if (hx <= 0.01f || hz <= 0.01f) continue
            boxes += LabeledBox("decor:${dp.id}", dp.floor, dp.x - hx, dp.x + hx, dp.z - hz, dp.z + hz)
        }

        for (i in boxes.indices) {
            for (j in i + 1 until boxes.size) {
                val a = boxes[i]
                val b = boxes[j]
                if (a.floor != b.floor) continue
                val ox = min(a.maxX, b.maxX) - max(a.minX, b.minX)
                val oz = min(a.maxZ, b.maxZ) - max(a.minZ, b.minZ)
                assertFalse(
                    "Overlap on floor ${a.floor}: ${a.label} overlaps ${b.label} (ox=$ox, oz=$oz)",
                    ox > 0.05f && oz > 0.05f
                )
            }
        }
    }

    @Test
    fun nosferatuSpawnsSafelyAwayFromPlayerAndEmitsOneShotSpotScream() {
        val (px, pz) = ManorMap.tileCenter(ManorMap.PLAYER_SPAWN_TILE.first, ManorMap.PLAYER_SPAWN_TILE.second)
        for (enemy in ManorMap.initialEnemies()) {
            if (enemy.floor == ManorMap.PLAYER_SPAWN_FLOOR) {
                assertTrue("Enemy ${enemy.type} spawns too close to player", hypot(enemy.x - px, enemy.z - pz) > 12f)
            }
        }

        val doors = ManorMap.initialDoors()
        val (nx, nz) = ManorMap.tileCenter(10, 8)
        val (vx, vz) = ManorMap.tileCenter(10, 11)
        var nosf = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }.copy(
            floor = ManorMap.FLOOR_MAIN, x = nx, z = nz, yaw = 0f, headYaw = 0f,
            aiState = EnemyAiState.PATROL, hasSpottedScreamPlayed = false, reactionTimer = 0f, chaseMemoryTimer = 0f
        )
        val visiblePlayer = PlayerState(floor = ManorMap.FLOOR_MAIN, x = vx, z = vz, isHiding = false, spawnGraceTimer = 0f)
        var screamCount = 0
        var reachedChase = false
        for (tick in 0 until 20) {
            val res = EnemyAiEngine.update(
                dt = 0.05f, enemies = listOf(nosf), batSwarms = emptyList(), player = visiblePlayer,
                doors = doors, puzzle = PuzzleProgress(), noises = emptyList(),
                difficulty = DifficultyLevel.NORMAL, provokeScientistSignal = false
            )
            nosf = res.enemies.first()
            if (EnemyType.NOSFERATU in res.spotSfxEnemies) screamCount++
            if (nosf.aiState == EnemyAiState.CHASE) {
                reachedChase = true
                break
            }
        }
        assertTrue("Nosferatu must escalate from SUSPICIOUS to CHASE on sustained sight", reachedChase)
        assertEquals("Nosferatu must emit spot scream EXACTLY ONCE on spotting player", 1, screamCount)

        val followTick = EnemyAiEngine.update(
            dt = 0.05f, enemies = listOf(nosf), batSwarms = emptyList(), player = visiblePlayer,
            doors = doors, puzzle = PuzzleProgress(), noises = emptyList(),
            difficulty = DifficultyLevel.NORMAL, provokeScientistSignal = false
        )
        assertTrue("Mid-chase must NEVER repeat spot scream", followTick.spotSfxEnemies.isEmpty())
    }

    @Test
    fun allSixteenLanguagesCompleteWithZeroArabicInEnglishAndDynamicSurveillanceNote() {
        assertEquals(16, GameLanguage.entries.size)
        val arabicRegex = Regex("[\u0600-\u06FF]")
        val beta010Rooms = listOf(
            "horse_stable", "front_garden", "generator_room", "courtyard",
            "storage_main", "storage_b", "big_closet", "surveillance_room",
            "royal_kitchen", "bathroom_f1", "interrogation_room", "dining_a",
            "living_room", "grand_main_hall", "f2_bedroom_west", "player_bedroom",
            "bathroom_f2", "nosferatu_chamber", "f2_west_study", "hobbies_room",
            "large_storage_f2", "kings_promenade"
        )

        for (lang in GameLanguage.entries) {
            val subtitle = GameWorldLocalization.beta010Subtitle(lang)
            assertTrue("beta010Subtitle blank in $lang", subtitle.isNotBlank())
            if (lang == GameLanguage.EN) assertFalse("Arabic leaked in EN subtitle: $subtitle", arabicRegex.containsMatchIn(subtitle))

            val (noteTitle0, noteBody0) = GameWorldLocalization.surveillanceLiveNote(lang, PuzzleProgress())
            val (_, noteBody1) = GameWorldLocalization.surveillanceLiveNote(lang, PuzzleProgress(fencePowered = true))
            val (_, noteBody2) = GameWorldLocalization.surveillanceLiveNote(lang, PuzzleProgress(fencePowered = true, fenceOpened = true))
            assertTrue(noteTitle0.isNotBlank() && noteBody0.isNotBlank() && noteBody1 != noteBody0 && noteBody2 != noteBody1)
            if (lang == GameLanguage.EN) {
                assertFalse("Arabic leaked in EN surveillance note", arabicRegex.containsMatchIn("$noteTitle0 $noteBody0 $noteBody1 $noteBody2"))
            }

            val ui = GameStrings.of(lang)
            assertTrue(ui.play.isNotBlank() && ui.startPlaying.isNotBlank() && ui.settingsTitle.isNotBlank())
            for (it in ItemId.entries) {
                val n = GameWorldLocalization.itemName(lang, it)
                val sh = GameWorldLocalization.itemShortLabel(lang, it)
                assertTrue("Item $it blank in $lang", n.isNotBlank() && sh.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse("Arabic leaked in EN item $it: $n / $sh", arabicRegex.containsMatchIn("$n $sh"))
            }
            for (door in DoorId.entries) {
                val dn = GameWorldLocalization.doorName(lang, door)
                assertTrue("Door $door blank in $lang", dn.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse("Arabic leaked in EN door $door: $dn", arabicRegex.containsMatchIn(dn))
            }
            for (fk in FurnitureKind.entries) {
                val fn = GameWorldLocalization.furnitureKindName(lang, fk)
                assertTrue("Furniture $fk blank in $lang", fn.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse("Arabic leaked in EN furniture $fk: $fn", arabicRegex.containsMatchIn(fn))
            }
            for (rk in beta010Rooms) {
                val rn = GameWorldLocalization.roomName(lang, rk)
                assertTrue("Room $rk blank in $lang", rn.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse("Arabic leaked in EN room $rk: $rn", arabicRegex.containsMatchIn(rn))
            }
            for (tk in ToastKey.entries) {
                val msg = GameWorldLocalization.toast(lang, tk, "TestA", "TestB")
                assertTrue("Toast $tk blank in $lang", msg.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse("Arabic leaked in EN toast $tk: $msg", arabicRegex.containsMatchIn(msg))
            }
            for (f in FloorLevel.entries) {
                val fn = GameWorldLocalization.floorName(lang, f)
                assertTrue(fn.isNotBlank())
                if (lang == GameLanguage.EN) assertFalse(arabicRegex.containsMatchIn(fn))
            }
            for (kind in DeathCutsceneKind.entries) {
                for (stage in 0..2) {
                    val sub = GameWorldLocalization.deathCutsceneSubtitle(lang, kind, stage)
                    assertTrue(sub.isNotBlank())
                    if (lang == GameLanguage.EN) assertFalse(arabicRegex.containsMatchIn(sub))
                }
            }
        }
        assertEquals("مع نوسفراتو في القصر", GameWorldLocalization.beta010Subtitle(GameLanguage.AR))
        assertEquals(EscapeEndingKind.MOUNTAIN, EscapeEndingKind.MOUNTAIN)
    }

    @Test
    fun soundEngineSynthesizesAllEffectsCleanlyWithoutChirping() {
        val engine = SoundEngine()
        try {
            assertTrue("SoundEngine must start with musicEnabled=true", engine.musicEnabled)
            for (effect in SoundEffect.entries) {
                val pcm = engine.synthesize(effect)
                assertTrue("SoundEffect $effect must synthesize non-empty PCM", pcm.size >= 1000)
                val peak = pcm.maxOf { abs(it.toInt()) }
                assertTrue("SoundEffect $effect peak ($peak) must be audible", peak >= 800)
                assertTrue("SoundEffect $effect must fade in cleanly", abs(pcm.first().toInt()) < 450)
                assertTrue("SoundEffect $effect must fade out cleanly", abs(pcm.last().toInt()) < 450)
                var maxStepDelta = 0
                for (i in 1 until pcm.size) {
                    val d = abs(pcm[i].toInt() - pcm[i - 1].toInt())
                    if (d > maxStepDelta) maxStepDelta = d
                }
                assertTrue("$effect step delta ($maxStepDelta) exceeded anti-chirp limit", maxStepDelta < 22000)
            }
        } finally {
            engine.release()
        }
    }

    @Test
    fun noSolidFurnitureDecorOrWardrobeBlocksAnyDoorway() {
        val doors = ManorMap.initialDoors()
        val furniture = ManorMap.initialFurniture()
        val hidingSpots = ManorMap.initialHidingSpots()
        val decor = ManorMap.DECOR_PROPS

        data class SolidBox(val label: String, val floor: Int, val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)
        val solids = mutableListOf<SolidBox>()

        for (dt in ManorMap.DINING_TABLES) {
            solids += SolidBox("dining_${dt.floor}_${dt.cx}", dt.floor, dt.cx - dt.width * 0.46f, dt.cx + dt.width * 0.46f, dt.cz - dt.length * 0.46f, dt.cz + dt.length * 0.46f)
        }
        for ((idx, sh) in ManorMap.BOOKSHELVES.withIndex()) {
            solids += SolidBox("bookshelf_$idx", sh.floor, sh.x - sh.sx * 0.48f, sh.x + sh.sx * 0.48f, sh.z - sh.sz * 0.48f, sh.z + sh.sz * 0.48f)
        }
        for (f in furniture) {
            if (f.kind == FurnitureKind.GIANT_GENERATOR) continue
            val r = when (f.kind) {
                FurnitureKind.CABINET, FurnitureKind.SECURITY_CONSOLE -> 0.42f
                FurnitureKind.SAFE, FurnitureKind.RED_SAFE, FurnitureKind.BLUE_SAFE, FurnitureKind.GREEN_SAFE -> 0.40f
                else -> 0.34f
            }
            solids += SolidBox("furn:${f.id}(${f.kind})", f.floor, f.worldX - r, f.worldX + r, f.worldZ - r, f.worldZ + r)
        }
        for (h in hidingSpots) {
            solids += SolidBox("wardrobe:${h.id}", h.floor, h.worldX - 0.46f, h.worldX + 0.46f, h.worldZ - 0.46f, h.worldZ + 0.46f)
        }
        for (dp in decor) {
            if (dp.colliderRadius <= 0.05f) continue
            val (hx, hz) = ManorMap.decorHalfExtents(dp.kind, dp.yaw, dp.colliderRadius)
            if (hx <= 0.01f || hz <= 0.01f) continue
            solids += SolidBox("decor:${dp.id}(${dp.kind})", dp.floor, dp.x - hx, dp.x + hx, dp.z - hz, dp.z + hz)
        }

        val violations = mutableListOf<String>()
        for (door in doors) {
            if (door.isBetaLocked) continue
            val (dcx, dcz) = ManorMap.tileCenter(door.gridX, door.gridZ)
            // Keep a clean clearance box across the doorway opening and both swing sides
            val halfW = if (door.isVerticalAxis) 1.55f else 0.56f
            val halfD = if (door.isVerticalAxis) 0.56f else 1.55f
            val dMinX = dcx - halfW
            val dMaxX = dcx + halfW
            val dMinZ = dcz - halfD
            val dMaxZ = dcz + halfD
            for (s in solids) {
                if (s.floor != door.floor) continue
                val ox = min(s.maxX, dMaxX) - max(s.minX, dMinX)
                val oz = min(s.maxZ, dMaxZ) - max(s.minZ, dMinZ)
                if (ox > 0.05f && oz > 0.05f) {
                    val dist = hypot((s.minX + s.maxX) * 0.5f - dcx, (s.minZ + s.maxZ) * 0.5f - dcz)
                    violations += "Door ${door.id} (f=${door.floor}, ${door.gridX},${door.gridZ}, v=${door.isVerticalAxis}) blocked by ${s.label} (dist=${"%.2f".format(dist)}, ox=${"%.2f".format(ox)}, oz=${"%.2f".format(oz)})"
                }
            }
        }
        assertTrue("Doorway clearance violations:\n" + violations.joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun itemPresetsAreWellDistributedWithoutClustering() {
        for (preset in 0 until ManorMap.ITEM_PRESET_COUNT) {
            val items = ManorMap.initialWorldItems(preset)
            val byRoom = items.groupBy { ManorMap.roomKeyAt(it.floor, it.worldX, it.worldZ) }
            assertTrue(
                "Preset $preset clusters items in too few rooms (${byRoom.size}): $byRoom",
                byRoom.size >= 6
            )
            for ((room, roomItems) in byRoom) {
                assertTrue(
                    "Preset $preset puts ${roomItems.size} items in room '$room': ${roomItems.map { it.itemId }}",
                    roomItems.size <= 2
                )
            }
        }
    }

    @Test
    fun enemiesNeverClipIntoWallsOrClosedLockedDoorsAndSustainChase() {
        val doors = ManorMap.initialDoors()
        val (nx, nz) = ManorMap.tileCenter(10, 8)
        val (px, pz) = ManorMap.tileCenter(10, 11)
        var nosf = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }.copy(
            floor = ManorMap.FLOOR_MAIN, x = nx, z = nz, yaw = 0f,
            aiState = EnemyAiState.PATROL, hasSpottedScreamPlayed = false, reactionTimer = 0f, chaseMemoryTimer = 0f
        )
        val seenPlayer = PlayerState(floor = ManorMap.FLOOR_MAIN, x = px, z = pz, isHiding = false, spawnGraceTimer = 0f)
        // Acquire chase
        repeat(20) {
            val res = EnemyAiEngine.update(
                0.05f, listOf(nosf), emptyList(), seenPlayer, doors, PuzzleProgress(),
                emptyList(), DifficultyLevel.NORMAL, false
            )
            nosf = res.enemies.first()
        }
        assertEquals("Nosferatu must enter CHASE", EnemyAiState.CHASE, nosf.aiState)
        assertTrue("Nosferatu chase memory must be generous (>= 12s)", nosf.chaseMemoryTimer >= 12.0f)

        // Move player around corner into Living Room out of LOS; Nosferatu must keep chasing cleanly without clipping walls
        val (hx, hz) = ManorMap.tileCenter(16, 12)
        val hiddenPlayer = PlayerState(floor = ManorMap.FLOOR_MAIN, x = hx, z = hz, isHiding = false, spawnGraceTimer = 0f)
        repeat(60) {
            val res = EnemyAiEngine.update(
                0.05f, listOf(nosf), emptyList(), hiddenPlayer, doors, PuzzleProgress(),
                emptyList(), DifficultyLevel.NORMAL, false
            )
            nosf = res.enemies.first()
            val (etx, etz) = ManorMap.worldToTile(nosf.x, nosf.z)
            val ch = ManorMap.tileAt(nosf.floor, etx, etz)
            assertFalse("Nosferatu clipped into solid tile '$ch' at ($etx,$etz)", ManorMap.isSolidStaticTile(ch))
            assertTrue("Nosferatu left Manor zone to ($etx,$etz)", ManorMap.isInManorTile(nosf.floor, etx, etz))
            val onLockedDoor = doors.any { it.floor == nosf.floor && it.gridX == etx && it.gridZ == etz && (it.isLocked || it.isBetaLocked || it.isMetalBarred) }
            assertFalse("Nosferatu walked onto locked door at ($etx,$etz)", onLockedDoor)
        }
        assertTrue(
            "Nosferatu must still be actively chasing or inspecting last seen (state=${nosf.aiState})",
            nosf.aiState == EnemyAiState.CHASE || nosf.aiState == EnemyAiState.INSPECTING
        )
    }

    @Test
    fun bundledMp3AudioAssetsExistAndAreNonEmpty() {
        val candidates = listOf(
            java.io.File("src/main/assets/audio"),
            java.io.File("app/src/main/assets/audio")
        )
        val dir = candidates.firstOrNull { it.isDirectory }
        assertTrue("app/src/main/assets/audio directory must exist", dir != null)
        for (effect in SoundEffect.entries) {
            val f = java.io.File(dir, "${effect.name.lowercase()}.mp3")
            assertTrue("Missing MP3 asset for $effect: ${f.path}", f.isFile && f.length() > 200L)
        }
    }

    @Test
    fun playerBedroomIsSmallestOnFloorTwoAndHasStrictlyThreeItems() {
        val f2Rooms = mapOf(
            "f2_bedroom_west" to (1..4 to 3..5),
            "player_bedroom" to (1..4 to 7..8),
            "bathroom_f2" to (1..4 to 10..13),
            "nosferatu_chamber" to (14..19 to 3..5),
            "f2_west_study" to (14..19 to 7..9),
            "hobbies_room" to (8..11 to 11..13),
            "large_storage_f2" to (14..19 to 11..13)
        )
        val roomSizes = f2Rooms.mapValues { (_, range) ->
            var count = 0
            for (tz in range.second) for (tx in range.first) {
                if (!ManorMap.isSolidStaticTile(ManorMap.tileAt(ManorMap.FLOOR_KINGS, tx, tz))) count++
            }
            count
        }
        val playerSize = roomSizes.getValue("player_bedroom")
        assertEquals("Player bedroom must be 8 tiles (4x2)", 8, playerSize)
        for ((name, size) in roomSizes) {
            if (name != "player_bedroom") {
                assertTrue("Player bedroom ($playerSize) must be strictly smaller than $name ($size)", playerSize < size)
            }
        }

        val bedroomFurn = ManorMap.initialFurniture().filter {
            it.floor == ManorMap.FLOOR_KINGS &&
                ManorMap.worldToTile(it.worldX, it.worldZ).let { (tx, tz) -> tx in 1..4 && tz in 7..8 }
        }
        val bedroomDecor = ManorMap.DECOR_PROPS.filter {
            it.floor == ManorMap.FLOOR_KINGS &&
                ManorMap.worldToTile(it.x, it.z).let { (tx, tz) -> tx in 1..4 && tz in 7..8 }
        }
        assertTrue("Player bedroom drawer near shortcuts must be removed", bedroomFurn.isEmpty())
        assertEquals("Player bedroom must have ONLY 2 decor items (Bed + Barrel)", setOf(DecorKind.PRISON_COT, DecorKind.WINE_BARREL), bedroomDecor.map { it.kind }.toSet())
        assertEquals("Player bedroom decor count must be 2", 2, bedroomDecor.size)
        assertTrue("Player bedroom must have ZERO wardrobes/hiding spots", ManorMap.initialHidingSpots().none {
            it.floor == ManorMap.FLOOR_KINGS && ManorMap.worldToTile(it.worldX, it.worldZ).let { (tx, tz) -> tx in 1..4 && tz in 7..8 }
        })
    }

    @Test
    fun detachedHorseStableHasSixStallsSingleSkeletalHorseAndOutdoorGenerator() {
        val stableInterior = ManorMap.tileAt(ManorMap.FLOOR_MAIN, 30, 9)
        assertEquals(',', stableInterior)
        assertTrue("Horse Stable must be separated from Manor by outdoor grass", ManorMap.isInOutdoorTile(ManorMap.FLOOR_MAIN, 23, 8))
        assertFalse("Manor zone must NOT include Horse Stable", ManorMap.isInManorTile(ManorMap.FLOOR_MAIN, 30, 9))

        val stableDividers = ManorMap.DECOR_PROPS.filter {
            it.floor == ManorMap.FLOOR_MAIN && it.kind == DecorKind.STABLE_RAIL_DIVIDER
        }
        assertEquals("Detached Horse Stable must have 6 stall rail dividers (6 stalls total)", 6, stableDividers.size)

        val horses = ManorMap.DECOR_PROPS.filter { it.kind == DecorKind.SKELETAL_HORSE }
        assertEquals("There must be EXACTLY 1 Skeletal Horse in Stall #5", 1, horses.size)
        val (htx, htz) = ManorMap.worldToTile(horses.first().x, horses.first().z)
        assertTrue("Skeletal Horse must stand in Stall #5 (32..33, 8..9), found ($htx,$htz)", htx in 32..33 && htz in 8..9)

        val gen = ManorMap.initialFurniture().first { it.kind == FurnitureKind.GIANT_GENERATOR }
        val (gx, gz) = ManorMap.worldToTile(gen.worldX, gen.worldZ)
        assertTrue("Giant Generator must be OUTDOORS in Garden", ManorMap.isInOutdoorTile(ManorMap.FLOOR_MAIN, gx, gz))
        assertFalse("Giant Generator must NOT be inside Horse Stable", ManorMap.isInStableInterior(ManorMap.FLOOR_MAIN, gx, gz))
    }

    @Test
    fun enemiesSeeStrictlyFromEyeDirectionAndNeverBehindBack() {
        val doors = ManorMap.initialDoors()
        val (nx, nz) = ManorMap.tileCenter(10, 10)
        // Enemy facing South (+Z, yaw = 0f)
        val nosfBase = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }.copy(
            floor = ManorMap.FLOOR_MAIN, x = nx, z = nz, yaw = 0f, headYaw = 0f,
            aiState = EnemyAiState.PATROL, hasSpottedScreamPlayed = false,
            reactionTimer = 0f, chaseMemoryTimer = 0f, path = emptyList()
        )

        // 1. Player standing directly BEHIND Nosferatu at 1.8m (North, -Z) -> must NOT enter CHASE
        val behindStand = PlayerState(floor = ManorMap.FLOOR_MAIN, x = nx, z = nz - 1.8f, isHiding = false, isCrouching = false, spawnGraceTimer = 0f)
        val resBehindStand = EnemyAiEngine.update(0.05f, listOf(nosfBase), emptyList(), behindStand, doors, PuzzleProgress(), emptyList(), DifficultyLevel.NORMAL, false)
        assertFalse(
            "Enemy must NOT spot player standing behind its back (state=${resBehindStand.enemies.first().aiState})",
            resBehindStand.enemies.first().aiState == EnemyAiState.CHASE || resBehindStand.enemies.first().aiState == EnemyAiState.SUSPICIOUS
        )

        // 2. Player crouching directly BEHIND Nosferatu at 0.75m -> still invisible (tactile bump requires standing)
        val behindCrouch = PlayerState(floor = ManorMap.FLOOR_MAIN, x = nx, z = nz - 0.75f, isHiding = false, isCrouching = true, spawnGraceTimer = 0f)
        val resBehindCrouch = EnemyAiEngine.update(0.05f, listOf(nosfBase), emptyList(), behindCrouch, doors, PuzzleProgress(), emptyList(), DifficultyLevel.NORMAL, false)
        assertFalse(
            "Enemy must NOT spot crouching player behind its back",
            resBehindCrouch.enemies.first().aiState == EnemyAiState.CHASE || resBehindCrouch.enemies.first().aiState == EnemyAiState.SUSPICIOUS
        )

        // 3. Player standing in FRONT of Nosferatu's eyes (South, +Z, 3.0m) -> MUST spot and enter CHASE
        val inFront = PlayerState(floor = ManorMap.FLOOR_MAIN, x = nx, z = nz + 3.0f, isHiding = false, spawnGraceTimer = 0f)
        var tracked = nosfBase
        repeat(8) {
            tracked = EnemyAiEngine.update(0.05f, listOf(tracked), emptyList(), inFront, doors, PuzzleProgress(), emptyList(), DifficultyLevel.NORMAL, false).enemies.first()
        }
        assertEquals("Enemy must spot player directly in front of its eyes", EnemyAiState.CHASE, tracked.aiState)
    }

    @Test
    fun enemiesNeverFreezeInInspectingWhenMemoryTimerRemains() {
        val doors = ManorMap.initialDoors()
        val (nx, nz) = ManorMap.tileCenter(10, 10)
        // Simulate lingering chaseMemoryTimer = 10f while inspectionTimer is about to finish
        val stuckEnemy = ManorMap.initialEnemies().first { it.type == EnemyType.NOSFERATU }.copy(
            floor = ManorMap.FLOOR_MAIN, x = nx, z = nz, yaw = 0f,
            aiState = EnemyAiState.INSPECTING,
            inspectionTimer = 0.04f,
            chaseMemoryTimer = 10.0f,
            path = emptyList()
        )
        // Far player out of sight/hearing
        val (px, pz) = ManorMap.tileCenter(30, 12)
        val farPlayer = PlayerState(floor = ManorMap.FLOOR_MAIN, x = px, z = pz, isHiding = false, spawnGraceTimer = 0f)
        val res = EnemyAiEngine.update(0.08f, listOf(stuckEnemy), emptyList(), farPlayer, doors, PuzzleProgress(), emptyList(), DifficultyLevel.NORMAL, false)
        val after = res.enemies.first()
        assertEquals("Enemy must exit INSPECTING immediately when inspectionTimer elapses", EnemyAiState.PATROL, after.aiState)
        assertEquals("memoryTimer must reset cleanly when leaving INSPECTING", 0f, after.chaseMemoryTimer, 0.001f)
    }

    @Test
    fun sealedHorseStallAndOuterElectricFenceHaveZeroWalkthroughGaps() {
        val doors = ManorMap.initialDoors()
        val puzzle = PuzzleProgress()
        val s = ManorMap.TILE_SIZE

        // 1. Sealed Stall #5 (Skeletal Horse) fence along x = 32*s - 0.10, spanning entire Z opening (8*s .. 10*s)
        var z = 8.1f * s
        while (z <= 9.9f * s) {
            assertFalse(
                "Stall #5 fence has walkthrough gap at z=$z",
                ManorMap.isWalkable(ManorMap.FLOOR_MAIN, 32f * s - 0.10f, z, 0.18f, doors, puzzle, ignoreUnlockedDoors = false, isCrouching = true)
            )
            z += 0.25f
        }

        // 2. Sealed Stall #2 & Stall #6 fences must also block walkthrough
        assertFalse(
            "Stall #2 fence must block walkthrough",
            ManorMap.isWalkable(ManorMap.FLOOR_MAIN, 29f * s + 0.10f, 9.0f * s, 0.18f, doors, puzzle, ignoreUnlockedDoors = false, isCrouching = true)
        )
        assertFalse(
            "Stall #6 fence must block walkthrough",
            ManorMap.isWalkable(ManorMap.FLOOR_MAIN, 32f * s - 0.10f, 12.5f * s, 0.18f, doors, puzzle, ignoreUnlockedDoors = false, isCrouching = true)
        )

        // 3. Outer electric fence tiles flanking gate (10,23) must be solid 'F' and unwalkable
        for (tx in listOf(8, 9, 11, 12)) {
            assertEquals('F', ManorMap.tileAt(ManorMap.FLOOR_MAIN, tx, 23))
            val (fx, fz) = ManorMap.tileCenter(tx, 23)
            assertFalse(
                "Electric fence tile ($tx,23) must be unwalkable",
                ManorMap.isWalkable(ManorMap.FLOOR_MAIN, fx, fz, 0.20f, doors, puzzle, ignoreUnlockedDoors = false, isCrouching = true)
            )
        }
        // Closed Electric Fence gate (10,23) must block until powered & opened
        val (gx, gz) = ManorMap.tileCenter(10, 23)
        assertFalse(
            "Closed electric fence gate must block exit",
            ManorMap.isWalkable(ManorMap.FLOOR_MAIN, gx, gz, 0.20f, doors, puzzle, ignoreUnlockedDoors = false, isCrouching = true)
        )
    }

    @Test
    fun lobbyEnemyTogglesAndGhostModeFilterProperly() {
        val base = ManorMap.initialEnemies()
        val allOn = com.example.game.model.GameSettings(
            enemyNosferatuEnabled = true,
            enemySkeletonEnabled = true,
            enemyWorkerEnabled = true
        )
        // Ghost mode always removes every enemy and sets speed to 0
        assertTrue(com.example.game.state.GameViewModel.filterEnemiesForSettings(base, DifficultyLevel.GHOST, allOn).isEmpty())
        for (t in EnemyType.entries) {
            assertEquals(0f to 0f, EnemyAiEngine.resolveEnemySpeeds(t, DifficultyLevel.GHOST))
        }

        // Only Nosferatu enabled
        val onlyNosf = allOn.copy(enemySkeletonEnabled = false, enemyWorkerEnabled = false)
        val filteredNosf = com.example.game.state.GameViewModel.filterEnemiesForSettings(base, DifficultyLevel.NORMAL, onlyNosf)
        assertTrue(filteredNosf.any { it.type == EnemyType.NOSFERATU })
        assertFalse(filteredNosf.any { it.type == EnemyType.SKELETON_MAIN || it.type == EnemyType.SKELETON_SECOND || it.type == EnemyType.SKELETON_GARDEN })
        assertFalse(filteredNosf.any { it.type == EnemyType.GUEST_WORKER })

        // Only Skeleton enabled
        val onlySkel = allOn.copy(enemyNosferatuEnabled = false, enemyWorkerEnabled = false)
        val filteredSkel = com.example.game.state.GameViewModel.filterEnemiesForSettings(base, DifficultyLevel.HARD, onlySkel)
        assertFalse(filteredSkel.any { it.type == EnemyType.NOSFERATU })
        assertTrue(filteredSkel.any { it.type == EnemyType.SKELETON_MAIN || it.type == EnemyType.SKELETON_SECOND || it.type == EnemyType.SKELETON_GARDEN })
        assertFalse(filteredSkel.any { it.type == EnemyType.GUEST_WORKER })

        // Only Worker enabled
        val onlyWorker = allOn.copy(enemyNosferatuEnabled = false, enemySkeletonEnabled = false)
        val filteredWorker = com.example.game.state.GameViewModel.filterEnemiesForSettings(base, DifficultyLevel.EASY, onlyWorker)
        assertFalse(filteredWorker.any { it.type == EnemyType.NOSFERATU })
        assertFalse(filteredWorker.any { it.type == EnemyType.SKELETON_MAIN || it.type == EnemyType.SKELETON_SECOND || it.type == EnemyType.SKELETON_GARDEN })
        assertTrue(filteredWorker.any { it.type == EnemyType.GUEST_WORKER })
    }

    @Test
    fun allNewLobbyLabelsTranslatedAcrossAll16Languages() {
        val arabicChar = Regex("[\\u0600-\\u06FF]")
        for (lang in GameLanguage.entries) {
            val all = mutableListOf(
                GameWorldLocalization.lobbyDifficultyLabel(lang),
                GameWorldLocalization.enemiesLabel(lang),
                GameWorldLocalization.lobbyEnemyNosferatu(lang),
                GameWorldLocalization.lobbyEnemySkeleton(lang),
                GameWorldLocalization.lobbyEnemyWorker(lang),
                GameWorldLocalization.musicLabel(lang),
                GameWorldLocalization.lobbyVolumeLabel(lang),
                GameWorldLocalization.lobbySensitivityLabel(lang),
                GameWorldLocalization.lobbyBrightnessLabel(lang),
                GameWorldLocalization.resolutionLabel(lang),
                GameWorldLocalization.shaderLabel(lang),
                GameWorldLocalization.fpsLabel(lang)
            )
            for (lvl in DifficultyLevel.entries) {
                all += GameWorldLocalization.difficultyName(lang, lvl)
                all += GameWorldLocalization.difficultySubtitle(lang, lvl)
            }
            for (sq in 0..3) {
                all += GameWorldLocalization.shaderOptionLabel(lang, sq)
            }
            for (text in all) {
                assertTrue("Blank label for language $lang", text.isNotBlank())
                if (!lang.isRtl) {
                    assertFalse("Arabic leaked into $lang string: '$text'", arabicChar.containsMatchIn(text))
                }
            }
        }
        assertEquals("الشبح", GameWorldLocalization.difficultyName(GameLanguage.AR, DifficultyLevel.GHOST))
        assertEquals("Ghost", GameWorldLocalization.difficultyName(GameLanguage.EN, DifficultyLevel.GHOST))
        assertEquals("بدون شادر", GameWorldLocalization.shaderOptionLabel(GameLanguage.AR, 0))
        assertEquals("No Shader", GameWorldLocalization.shaderOptionLabel(GameLanguage.EN, 0))
    }

    @Test
    fun noSolidFurnitureDecorOrWardrobeBlocksAnyCrouchShortcutMouth() {
        val furniture = ManorMap.initialFurniture()
        val hidingSpots = ManorMap.initialHidingSpots()
        val decor = ManorMap.DECOR_PROPS

        data class SolidBox(val label: String, val floor: Int, val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)
        val solids = mutableListOf<SolidBox>()

        for (dt in ManorMap.DINING_TABLES) {
            solids += SolidBox("dining_${dt.floor}_${dt.cx}", dt.floor, dt.cx - dt.width * 0.46f, dt.cx + dt.width * 0.46f, dt.cz - dt.length * 0.46f, dt.cz + dt.length * 0.46f)
        }
        for ((idx, sh) in ManorMap.BOOKSHELVES.withIndex()) {
            solids += SolidBox("bookshelf_$idx", sh.floor, sh.x - sh.sx * 0.48f, sh.x + sh.sx * 0.48f, sh.z - sh.sz * 0.48f, sh.z + sh.sz * 0.48f)
        }
        for (f in furniture) {
            if (f.kind == FurnitureKind.GIANT_GENERATOR) continue
            val r = when (f.kind) {
                FurnitureKind.CABINET, FurnitureKind.SECURITY_CONSOLE -> 0.42f
                FurnitureKind.SAFE, FurnitureKind.RED_SAFE, FurnitureKind.BLUE_SAFE, FurnitureKind.GREEN_SAFE -> 0.40f
                else -> 0.34f
            }
            solids += SolidBox("furn:${f.id}(${f.kind})", f.floor, f.worldX - r, f.worldX + r, f.worldZ - r, f.worldZ + r)
        }
        for (h in hidingSpots) {
            solids += SolidBox("wardrobe:${h.id}", h.floor, h.worldX - 0.46f, h.worldX + 0.46f, h.worldZ - 0.46f, h.worldZ + 0.46f)
        }
        for (dp in decor) {
            if (dp.colliderRadius <= 0.05f) continue
            val (hx, hz) = ManorMap.decorHalfExtents(dp.kind, dp.yaw, dp.colliderRadius)
            if (hx <= 0.01f || hz <= 0.01f) continue
            solids += SolidBox("decor:${dp.id}(${dp.kind})", dp.floor, dp.x - hx, dp.x + hx, dp.z - hz, dp.z + hz)
        }

        val violations = mutableListOf<String>()
        var shortcutCount = 0
        for (f in 0 until ManorMap.FLOOR_COUNT) {
            for (tz in 0 until ManorMap.MAP_HEIGHT) {
                for (tx in 0 until ManorMap.MAP_WIDTH) {
                    if (ManorMap.tileAt(f, tx, tz) != 'c') continue
                    shortcutCount++
                    val nsOpen = !ManorMap.isSolidStaticTile(ManorMap.tileAt(f, tx, tz - 1)) &&
                        !ManorMap.isSolidStaticTile(ManorMap.tileAt(f, tx, tz + 1))
                    val (cx, cz) = ManorMap.tileCenter(tx, tz)
                    // Clear generous passage corridor through the crawlhole and both entry mouths
                    val halfW = if (nsOpen) 0.56f else 1.75f
                    val halfD = if (nsOpen) 1.75f else 0.56f
                    val sMinX = cx - halfW
                    val sMaxX = cx + halfW
                    val sMinZ = cz - halfD
                    val sMaxZ = cz + halfD
                    for (s in solids) {
                        if (s.floor != f) continue
                        val ox = min(s.maxX, sMaxX) - max(s.minX, sMinX)
                        val oz = min(s.maxZ, sMaxZ) - max(s.minZ, sMinZ)
                        if (ox > 0.05f && oz > 0.05f) {
                            violations += "Shortcut c(f=$f, $tx,$tz, nsOpen=$nsOpen) blocked by ${s.label} (ox=${"%.2f".format(ox)}, oz=${"%.2f".format(oz)})"
                        }
                    }
                }
            }
        }
        assertEquals("Expected exact 6 crouch shortcuts", 6, shortcutCount)
        assertTrue("Shortcut mouth clearance violations:\n" + violations.joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun allPresetsExposeSixVisibleOpenWorldToolsAndThreeSafeParts() {
        val safeIds = setOf("f1_blue_safe", "st_green_safe", "f2_red_safe")
        val endgameTools = setOf(ItemId.HIGH_VOLTAGE_FUSE, ItemId.MECHANICAL_HANDLE, ItemId.MOUNTAIN_GATE_KEY)

        for (preset in 0 until ManorMap.ITEM_PRESET_COUNT) {
            val items = ManorMap.initialWorldItems(preset)
            val openVisible = items.filter { it.revealed && it.containerFurnitureId == null }
            val inSafes = items.filter { it.containerFurnitureId in safeIds }
            assertEquals("Preset $preset must show 6 visible open-world pickups", 6, openVisible.size)
            assertTrue("Preset $preset open-world items must not include safe endgame parts", openVisible.none { it.itemId in endgameTools })
            assertEquals("Preset $preset must keep 3 endgame parts in the 3 colored safes", 3, inSafes.size)
            assertEquals("Preset $preset safe item set mismatch", endgameTools, inSafes.map { it.itemId }.toSet())
        }
    }

    @Test
    fun manorAndStableInteriorRoomsAreRichlyFurnished() {
        assertTrue("Expected richly furnished Beta 0.10 decor (>= 95 props), got ${ManorMap.DECOR_PROPS.size}", ManorMap.DECOR_PROPS.size >= 95)
        val requiredRooms = listOf(
            "storage_main", "big_closet", "surveillance_room", "royal_kitchen",
            "interrogation_room", "grand_main_hall", "dining_a", "living_room",
            "f2_bedroom_west", "bathroom_f2", "f2_west_study", "hobbies_room",
            "large_storage_f2", "kings_promenade", "horse_stable"
        )
        for (room in requiredRooms) {
            val count = ManorMap.DECOR_PROPS.count { ManorMap.roomKeyAt(it.floor, it.x, it.z) == room } +
                ManorMap.initialFurniture().count { ManorMap.roomKeyAt(it.floor, it.worldX, it.worldZ) == room }
            assertTrue("Room '$room' is too sparse ($count items)", count >= 4)
        }
    }

    @Test
    fun staircaseBSideRailingsBlockLateralClippingWhileNorthSouthRemainsPassable() {
        val s = ManorMap.TILE_SIZE
        val doors = ManorMap.initialDoors()
        val puzzle = PuzzleProgress()
        val midZ = 5.5f * s
        val centerX = 9.0f * s

        for (floor in listOf(ManorMap.FLOOR_MAIN, ManorMap.FLOOR_KINGS)) {
            assertTrue(
                "Center of Staircase B on floor $floor must stay walkable",
                ManorMap.isWalkable(floor, centerX, midZ, 0.34f, doors, puzzle)
            )
            // West and East side railings must block attempting to walk sideways through them
            assertFalse(
                "West railing on Staircase B (floor $floor) must block clipping",
                ManorMap.isWalkable(floor, 8.08f * s, midZ, 0.34f, doors, puzzle)
            )
            assertFalse(
                "East railing on Staircase B (floor $floor) must block clipping",
                ManorMap.isWalkable(floor, 9.92f * s, midZ, 0.34f, doors, puzzle)
            )
        }
        // Straight climb North from bottom landing (FLOOR_MAIN tz=7) to top landing (FLOOR_KINGS tz=3) must pass
        val (slidX, slidZ) = ManorMap.moveWithSlide(
            ManorMap.FLOOR_MAIN,
            centerX, 6.7f * s,
            centerX, 4.2f * s,
            0.34f, doors, puzzle
        )
        assertTrue("Player must walk straight up Staircase B without blockage (slidZ=$slidZ)", slidZ < 4.5f * s)
        assertTrue("Player should stay centered inside railings (slidX=$slidX)", abs(slidX - centerX) < 0.05f)
    }

    @Test
    fun sharedStairZoneCoversTopOfStairsToBottomLandingForCrossFloorVision() {
        val s = ManorMap.TILE_SIZE
        // Enemy standing at top of Staircase B (Floor 2 Upper Hall, tz=3)
        val enemyX = 9.0f * s
        val enemyZ = 3.2f * s
        // Player on mid-stairs or bottom landing (Floor 1)
        val midStairZ = 5.5f * s
        val botLandingZ = 7.5f * s
        assertTrue(
            "Enemy at top of Staircase B must share stair zone with mid-stairs",
            ManorMap.isInSharedStairZone(ManorMap.FLOOR_KINGS, enemyX, enemyZ, ManorMap.FLOOR_MAIN, enemyX, midStairZ)
        )
        assertTrue(
            "Enemy at top of Staircase B must share stair zone with bottom landing",
            ManorMap.isInSharedStairZone(ManorMap.FLOOR_KINGS, enemyX, enemyZ, ManorMap.FLOOR_MAIN, enemyX, botLandingZ)
        )
    }

    @Test
    fun allSixteenLanguagesHaveCompleteIntroSubtitlesAndGrandDoubleDoorSpecs() {
        assertTrue("Grand double doors must be wider than single doors", ManorMap.GRAND_DOUBLE_DOOR_WIDTH > 1.9f)
        assertTrue("Grand double doors must be taller than single doors", ManorMap.GRAND_DOUBLE_DOOR_HEIGHT > 2.5f)
        val arabicRange = Regex("[\u0600-\u06FF]")
        for (lang in GameLanguage.entries) {
            for (stage in 0..5) {
                val sub = GameWorldLocalization.introSubtitle(lang, stage)
                assertTrue("introSubtitle($lang, $stage) must not be blank", sub.isNotBlank())
                if (!lang.isRtl) {
                    assertFalse("Non-RTL language $lang leaked Arabic in intro stage $stage: $sub", arabicRange.containsMatchIn(sub))
                }
            }
        }
    }

    @Test
    fun fiveDayEscapeSystemAndGateZoneAreCompleteAcrossAllLanguages() {
        assertEquals(5, com.example.game.state.GameViewModel.MAX_SURVIVAL_DAYS)
        // Standing on the open main exit gate (10, 25) must trigger the escape victory zone immediately
        assertTrue(
            "MOUNTAIN_EXIT_GATE (10, 25) must lie inside isMountainEscapeZone",
            ManorMap.isMountainEscapeZone(ManorMap.FLOOR_MAIN, 10, 25)
        )
        assertFalse(
            "Electric fence gate (10, 23) must not prematurely win before reaching exit gate",
            ManorMap.isMountainEscapeZone(ManorMap.FLOOR_MAIN, 10, 23)
        )
        val arabicRange = Regex("[\u0600-\u06FF]")
        for (lang in GameLanguage.entries) {
            assertTrue("dayContinueHint($lang) must not be blank", GameWorldLocalization.dayContinueHint(lang).isNotBlank())
            for (day in 1..5) {
                val heading = GameWorldLocalization.dayHeading(lang, day)
                val badge = GameWorldLocalization.dayShortBadge(lang, day)
                val sub = GameWorldLocalization.dayTransitionSubtitle(lang, day, "Nosferatu")
                assertTrue("dayHeading($lang, $day) must not be blank", heading.isNotBlank())
                assertTrue("dayShortBadge($lang, $day) must not be blank", badge.isNotBlank())
                assertTrue("dayTransitionSubtitle($lang, $day) must not be blank", sub.isNotBlank())
                if (!lang.isRtl) {
                    assertFalse("Non-RTL $lang leaked Arabic in dayHeading: $heading", arabicRange.containsMatchIn(heading))
                    assertFalse("Non-RTL $lang leaked Arabic in dayShortBadge: $badge", arabicRange.containsMatchIn(badge))
                    assertFalse("Non-RTL $lang leaked Arabic in dayTransitionSubtitle: $sub", arabicRange.containsMatchIn(sub))
                }
            }
        }
    }

    @Test
    fun wallPaintingsFlushOnSolidWallsAndClearOfDoorsAndWindows() {
        val paintings = ManorMap.DECOR_PROPS.filter { it.kind == DecorKind.WALL_PAINTING }
        assertTrue("Expected wall paintings in manor", paintings.isNotEmpty())
        for (p in paintings) {
            val cellX = kotlin.math.floor(p.x / ManorMap.TILE_SIZE).toInt()
            val cellZ = kotlin.math.floor(p.z / ManorMap.TILE_SIZE).toInt()
            val cx = (cellX + 0.5f) * ManorMap.TILE_SIZE
            val cz = (cellZ + 0.5f) * ManorMap.TILE_SIZE
            val ox = p.x - cx
            val oz = p.z - cz
            val flushOffset = max(abs(ox), abs(oz))
            assertTrue(
                "Painting ${p.id} must be flush against wall (~1.195f), was $flushOffset",
                flushOffset >= 1.18f && flushOffset <= 1.22f
            )
            // Step into the backing wall tile along the painting's outward-into-wall normal
            val backX = cellX + if (abs(ox) >= abs(oz)) (if (ox > 0f) 1 else -1) else 0
            val backZ = cellZ + if (abs(oz) > abs(ox)) (if (oz > 0f) 1 else -1) else 0
            val backing = ManorMap.tileAt(p.floor, backX, backZ)
            assertEquals(
                "Painting ${p.id} at (${p.floor}, $cellX, $cellZ) must back onto solid wall '#', not '$backing' at ($backX, $backZ)",
                '#',
                backing
            )
            assertFalse("Painting ${p.id} must not overlap door or window tile", backing == 'D' || backing == 'G' || backing == 'W')
        }
        val bathPaint = paintings.first { it.id == "f1_bath_paint" }
        assertFalse(
            "f1_bath_paint must not sit on door cell (6,6)",
            kotlin.math.floor(bathPaint.x / ManorMap.TILE_SIZE).toInt() == 6 &&
                kotlin.math.floor(bathPaint.z / ManorMap.TILE_SIZE).toInt() == 6
        )
        val hobPaint = paintings.first { it.id == "f2_hob_paint" }
        assertFalse(
            "f2_hob_paint must not sit on window cell (10,14)",
            kotlin.math.floor(hobPaint.x / ManorMap.TILE_SIZE).toInt() == 10 &&
                kotlin.math.floor(hobPaint.z / ManorMap.TILE_SIZE).toInt() == 14
        )
    }

    @Test
    fun backGardenStatueRemovedAndSafeItemsSitOnShelf() {
        assertTrue(
            "Back garden gargoyle statue fg_garg_n must be removed so Nosferatu is unblocked",
            ManorMap.DECOR_PROPS.none { it.id == "fg_garg_n" }
        )
        val furniture = ManorMap.initialFurniture()
        val safeIds = listOf("f1_blue_safe", "st_green_safe", "f2_red_safe")
        for (id in safeIds) {
            val safe = furniture.first { it.id == id }
            val (_, itemY, _) = ManorMap.containerItemWorldPos(safe)
            val localY = itemY - ManorMap.floorBaseY(safe.floor)
            assertTrue(
                "Safe $id item must sit on top of the 0.58m steel shelf (>= 0.61f), got localY=$localY",
                localY >= 0.61f
            )
        }
    }

    @Test
    fun enemyPathRoutesAroundStaircaseBRailingBetweenFloors() {
        val doors = ManorMap.initialDoors()
        val s = ManorMap.TILE_SIZE
        val startX = 10.5f * s
        val startZ = 5.5f * s
        val goalX = 10.5f * s
        val goalZ = 7.5f * s
        val path = GridPathfinder.findSubGridPath(
            startFloor = ManorMap.FLOOR_MAIN,
            startWorldX = startX,
            startWorldZ = startZ,
            goalFloor = ManorMap.FLOOR_KINGS,
            goalWorldX = goalX,
            goalWorldZ = goalZ,
            doors = doors,
            canChangeFloors = true,
            canOpenUnlockedDoors = true
        )
        assertTrue("Path from Floor 1 (10,5) to Floor 2 (10,7) must be non-empty", path.isNotEmpty())
        assertEquals("Path must reach FLOOR_KINGS", ManorMap.FLOOR_KINGS, path.last().floor)
        for (i in 1 until path.size) {
            val prev = path[i - 1]
            val curr = path[i]
            if (prev.floor != curr.floor) continue
            val tx0 = prev.tx / 2
            val tx1 = curr.tx / 2
            val tz0 = prev.tz / 2
            val tz1 = curr.tz / 2
            val crossesEastRailing = ((tx0 == 9 && tx1 == 10) || (tx0 == 10 && tx1 == 9)) && (tz0 in 4..6 || tz1 in 4..6)
            assertFalse(
                "Enemy path must not cross Staircase B East railing: ($prev -> $curr)",
                crossesEastRailing
            )
        }
    }

    @Test
    fun distanceCullingDefaultsOffAndLocalizesAllLanguages() {
        assertEquals("Distance culling must default to Off (0)", 0, com.example.game.model.GameSettings().cullDistanceMeters)
        val arabicRange = Regex("[\u0600-\u06FF]")
        val validOptions = listOf(0, 12, 18, 24, 32, 42)
        for (lang in GameLanguage.entries) {
            val label = GameWorldLocalization.distanceCullingLabel(lang)
            assertTrue("distanceCullingLabel($lang) must not be blank", label.isNotBlank())
            if (!lang.isRtl) {
                assertFalse("Non-RTL $lang leaked Arabic in distanceCullingLabel: $label", arabicRange.containsMatchIn(label))
            }
            for (meters in validOptions) {
                val opt = GameWorldLocalization.distanceCullingOptionLabel(lang, meters)
                assertTrue("distanceCullingOptionLabel($lang, $meters) must not be blank", opt.isNotBlank())
                if (!lang.isRtl) {
                    assertFalse("Non-RTL $lang leaked Arabic in distanceCullingOptionLabel($meters): $opt", arabicRange.containsMatchIn(opt))
                }
            }
        }
    }
    @Test
    fun stableDrawerFacesEastAndPlayerBedroomDrawerIsRemoved() {
        val furniture = ManorMap.initialFurniture()
        assertTrue("f2_player_drawer must be removed", furniture.none { it.id == "f2_player_drawer" })
        val stDrawer = furniture.first { it.id == "st_drawer_s" }
        assertTrue("st_drawer_s must face East (+PI/2)", abs(stDrawer.facingYaw - (kotlin.math.PI.toFloat() * 0.5f)) < 0.01f)
    }

    @Test
    fun defaultLanguageIsEnglish() {
        assertEquals(GameLanguage.EN, com.example.game.model.GameSettings().language)
    }

    @Test
    fun staircaseBSurfaceElevationMatchesSteppedTreadsAboveLinearRamp() {
        val s = ManorMap.TILE_SIZE
        val stairX = 9.0f * s
        val stairZ = 5.45f * s
        val linearY = ManorMap.groundElevationAt(ManorMap.FLOOR_MAIN, stairX, stairZ)
        val surfY = ManorMap.surfaceElevationAt(ManorMap.FLOOR_MAIN, stairX, stairZ)
        assertTrue(
            "Stepped Staircase B drop elevation ($surfY) must sit cleanly above linear ramp ($linearY)",
            surfY > linearY + 0.05f
        )
        assertEquals(
            "Floor 1 and Floor 2 must agree on Staircase B tread elevation",
            surfY,
            ManorMap.surfaceElevationAt(ManorMap.FLOOR_KINGS, stairX, stairZ),
            0.001f
        )
    }

    @Test
    fun unopenedContainerItemsStayHiddenWhileOpenWorldItemsStayRevealed() {
        for (preset in 0 until ManorMap.ITEM_PRESET_COUNT) {
            val items = ManorMap.initialWorldItems(preset)
            assertTrue(
                "Preset $preset: every item inside an unopened container must stay hidden",
                items.filter { it.containerFurnitureId != null }.none { it.revealed }
            )
            assertTrue(
                "Preset $preset: open-world items must stay revealed",
                items.filter { it.containerFurnitureId == null }.all { it.revealed }
            )
        }
    }
}
