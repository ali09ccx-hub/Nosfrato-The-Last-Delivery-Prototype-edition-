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
        assertEquals("Default shaderQuality must be High (2)", 2, defaults.shaderQuality)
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
                                canOpenUnlockedDoors = true, mineZoneOnly = false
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
        assertTrue(
            "Nosferatu must NEVER pathfind to Front Garden",
            GridPathfinder.findPath(
                ManorMap.FLOOR_MAIN, 10, 8, ManorMap.FLOOR_MAIN, 10, 4,
                openDoors, PuzzleProgress(), canChangeFloors = true, canOpenUnlockedDoors = true, manorOnly = true
            ).isEmpty()
        )
        assertTrue(
            "Worker Dwarf must NEVER pathfind out of Annex into Manor",
            GridPathfinder.findPath(
                ManorMap.FLOOR_MAIN, 29, 14, ManorMap.FLOOR_MAIN, 17, 13,
                openDoors, PuzzleProgress(), canChangeFloors = false, canOpenUnlockedDoors = true, guestHouseOnly = true
            ).isEmpty()
        )
        assertTrue(
            "Skeleton must NEVER pathfind inside Manor",
            GridPathfinder.findPath(
                ManorMap.FLOOR_MAIN, 10, 4, ManorMap.FLOOR_MAIN, 10, 8,
                openDoors, PuzzleProgress(), canChangeFloors = false, canOpenUnlockedDoors = true, frontGardenOnly = true
            ).isEmpty()
        )
    }

    @Test
    fun allNineCrouchHolesPassableOnlyWhenCrouchingAndBlockedForEnemies() {
        val doors = ManorMap.initialDoors()
        val crouchTiles = mutableListOf<Triple<Int, Int, Int>>()
        for (f in 0 until ManorMap.FLOOR_COUNT) {
            for (z in 0 until ManorMap.MAP_HEIGHT) {
                for (x in 0 until ManorMap.MAP_WIDTH) {
                    if (ManorMap.tileAt(f, x, z) == 'c') crouchTiles += Triple(f, x, z)
                }
            }
        }
        assertEquals("Beta 0.10 must have exact 9 crouch-only crawlholes", 9, crouchTiles.size)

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
    fun staircaseBConnectsFloorsAndNosferatuCoffinChamberHasZeroCrossesAndClearDoor() {
        assertTrue(
            "Staircase B must connect Floor 1 -> Floor 2",
            ManorMap.stairTransitionsFrom(ManorMap.FLOOR_MAIN, 9, 10).any { it.floor == ManorMap.FLOOR_KINGS }
        )
        assertTrue(
            "Staircase B must connect Floor 2 -> Floor 1",
            ManorMap.stairTransitionsFrom(ManorMap.FLOOR_KINGS, 9, 12).any { it.floor == ManorMap.FLOOR_MAIN }
        )

        val coffin = ManorMap.DECOR_PROPS.firstOrNull { it.kind == DecorKind.NOSFERATU_COFFIN }
        assertTrue("Nosferatu Chamber must contain NOSFERATU_COFFIN on Floor 2", coffin != null && coffin.floor == ManorMap.FLOOR_KINGS)
        assertTrue("Main Floor must contain GRAND_PIANO", ManorMap.DECOR_PROPS.any { it.kind == DecorKind.GRAND_PIANO && it.floor == ManorMap.FLOOR_MAIN })
        assertTrue("Main Floor must contain GOTHIC_FIREPLACE", ManorMap.DECOR_PROPS.any { it.kind == DecorKind.GOTHIC_FIREPLACE && it.floor == ManorMap.FLOOR_MAIN })

        val chamberDoor = ManorMap.initialDoors().first { it.id == DoorId.NOSFERATU_CHAMBER_DOOR }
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
            "front_garden", "generator_room", "annex_garden", "courtyard",
            "annex_worker_1", "annex_worker_2", "annex_guest_1", "annex_guest_2",
            "annex_locked", "annex_hall", "grand_library", "piano_room",
            "start_bedroom", "storage_b", "fireplace_room", "royal_kitchen",
            "dining_a", "dining_b", "surveillance_room", "f2_bedroom_west",
            "f2_west_study", "nosferatu_chamber", "f2_bedroom_east",
            "f2_reading_nook", "kings_promenade", "beta_west_wing", "beta_east_wing",
            "grand_main_hall"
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
            assertFalse("SoundEngine must start with musicEnabled=false", engine.musicEnabled)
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

        // Move player around corner out of LOS; Nosferatu must keep chasing cleanly without clipping walls
        val (hx, hz) = ManorMap.tileCenter(12, 14)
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
}
