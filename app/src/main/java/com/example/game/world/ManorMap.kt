package com.example.game.world

import com.example.game.model.BatSwarm
import com.example.game.model.DecorKind
import com.example.game.model.DecorProp
import com.example.game.model.DoorId
import com.example.game.model.DoorState
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.FloorTrapKind
import com.example.game.model.FloorWaypoint
import com.example.game.model.FurnitureKind
import com.example.game.model.HidingSpot
import com.example.game.model.InteractiveFurniture
import com.example.game.model.ItemId
import com.example.game.model.NoiseFloorTrap
import com.example.game.model.PuzzleProgress
import com.example.game.model.WorldItem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot

/**
 * NOSFERATO: LAST DELIVERY — ALPHA 1 Multi-Floor Palace World
 * 3 stacked playable floors (30x24 tiles each, 4.0m floor-to-floor height):
 * - Floor 0 (BASEMENT, y=0.0m): Prisons, Workers' Quarters, Secondary Rooms, Mad Scientist Lab,
 *   Iron Storage, Mine Control Room, and full Rocky Mine Tunnel with Minecart & Stone Wall.
 * - Floor 1 (MAIN FLOOR, y=4.0m): Grand Hall, Sitting Lounge, Guest Rooms, Bathroom, Storage,
 *   Offices + Safe, Two Giant Libraries, Service Door, and Large Moonlit Backyard Garden + Mountain Gate.
 * - Floor 2 (KINGS' FLOOR, y=8.0m): Nosferatu Chamber, Old Assistant Chamber, Royal Kitchen,
 *   3 Grand Dining Rooms (each with central banquet table), and Blocked Upper Staircase ("مستقبلاً في Alpha 2").
 */
object ManorMap {
    const val TILE_SIZE = 2.4f
    const val FLOOR_HEIGHT = 4.0f
    const val WALL_HEIGHT = 3.55f
    const val DOOR_HEIGHT = 2.45f
    const val DOOR_LEAF_WIDTH = 1.38f
    const val FENCE_HEIGHT = 2.35f

    const val FLOOR_COUNT = 3
    const val MAP_WIDTH = 30
    const val MAP_HEIGHT = 24

    // Floor 0 — Basement + Mine Tunnel (each row strictly 30 chars)
    private val FLOOR_0_GRID = arrayOf(
        "##g###########################", // 00: Outside canyon exit (2,0) behind Mine Stone Wall
        "##W########..#......#llllllll#", // 01: (2,1)=Mine Stone Wall, (14..19,1..5)=Mine Control Room, (21..28,1..8)=Mad Scientist Lab
        "#mmmmmmmmmm#.#......#llllllll#", // 02: Mine Tunnel (1..10, 2..7)
        "#mmm#mmmmmm#.#......#llllllll#", // 03: Mine rock pillar (4,3)
        "#mmmmmmmmmm#.#......#llllllll#", // 04: Minecart sits at (6,4)
        "#mmmmmmmmmmD.#......#llllllll#", // 05: (11,5)=MINE_ENTRANCE_GATE
        "#mmm#mmmmmm#.###D####llllllll#", // 06: (12,6)=corridor to Mine Gate, (16,6)=MINE_CONTROL_DOOR
        "#mmmmmmmmmm#........Dllllllll#", // 07: (20,7)=LAB_DOOR
        "############........#llllllll#", // 08:
        "#...................##########", // 09: Side corridor (1..19, 9) — holds Minecart Handle
        "######.....#........#........#", // 10: Secondary Characters' Quarters (21..28, 10..15)
        "#....#.....#........#........#", // 11: Cell #2 (1..4, 11..15)
        "#....#.....#.####............#", // 12: Open archway (20,12) into Secondary Quarters; Staircase A north wall (13..16,12)
        "#....#.....#.#UU#...#........#", // 13: Staircase A UP (14..15, 13..15) -> Floor 1
        "#....D.....#.#UU#...#........#", // 14: (5,14)=CELL_2_DOOR
        "#....#.....#.#UU#...#........#", // 15:
        "######..............##########", // 16: South Basement Hall (6..19, 16..17)
        "######..............#........#", // 17: Iron Storage (21..28, 17..22)
        "#....#....####D####.#........#", // 18: (14,18)=WORKERS_DOOR; Cell #1 (1..4, 18..22)
        "#....#....#.......#.D........#", // 19: (20,19)=BASEMENT_IRON_STORAGE_DOOR
        "#....D....#.......#.#........#", // 20: (5,20)=CELL_1_DOOR (Starting Prison Cell!)
        "#....#....#.......#.#........#", // 21: Workers' Room (11..17, 19..22)
        "#....#....#.......#.#........#", // 22:
        "##############################"  // 23:
    )

    // Floor 1 — Main Floor + Backyard Garden (strictly 30 chars per row)
    private val FLOOR_1_GRID = arrayOf(
        "FFFFFFFFFFFFFFGFFFFFFFFFFFFFFF", // 00: (14,0)=MOUNTAIN_EXIT_GATE
        "FggggggggggggggggggggggggggggF", // 01: Large Moonlit Backyard Garden (1..28, 1..6)
        "FggggggggggggggggggggggggggggF", // 02
        "FggggggggggggggggggggggggggggF", // 03
        "FggggggggggggggggggggggggggggF", // 04
        "FggggggggggggggggggggggggggggF", // 05
        "FggggggggggggggggggggggggggggF", // 06
        "##############D###############", // 07: (14,7)=GARDEN_SERVICE_DOOR (metal-barred -> needs Pliers!)
        "#,,,,,,,#,,,,#,,,#,,,,#,,,,,,#", // 08: WestLib(1..7), Lounge(9..12), NorthHall(14..16), GuestEast(18..21), EastLib(23..28)
        "#,,,,,,,#,,,,#,,,#,,,,#,,,,,,#", // 09
        "#,,,,,,,#,,,,#,,,##D###,,,,,,#", // 10: (19,10)=GUEST_EAST_DOOR (horizontal!)
        "#,,,,,,,D,,,,,,,,,,,,,D,,,,,,#", // 11: (8,11)=WEST_LIBRARY_DOOR, (22,11)=EAST_LIBRARY_DOOR
        "#,,,,,,,#,,,,,,,,,,,,,#,,,,,,#", // 12: North Central Promenade (9..21, 11..12)
        "#,,,,,,,#,,,,#VV#,,,,,#,,,,,,#", // 13: Staircase A DOWN (14..15, 13..15) -> Floor 0
        "#,,,,,,,#,,,,#VV#,,,,,#,,,,,,#", // 14
        "#,,,,,,,#,,,,#VV#,,,,,#,,,,,,#", // 15
        "####D####,,,,####,,,,,########", // 16: (4,16)=MAIN_STORAGE_DOOR -> Main Storage (1..7, 17..22)
        "#,,,,,,,#,,,,,,,,,,,,,#,,,,,,#", // 17: South Central Promenade (9..21, 17); East Office (23..28, 17..19)
        "#,,,,,,,##D###UU##D##,D,,,,,,#", // 18: (10,18)=GUEST_WEST_DOOR, (14..15,18..20)=Staircase B UP, (18,18)=BATHROOM_DOOR, (22,18)=EAST_OFFICE_DOOR
        "#,,,,,,,#,,,,#UU##kk#,#,,,,,,#", // 19: GuestWest(9..12,19..22), Bathroom(18..19,19..22), EastCorridor(21,17..22)
        "#,,,,,,,#,,,,#UU##kk#,########", // 20
        "#,,,,,,,#,,,,#####kk#,D,,,,,,#", // 21: (22,21)=MANAGER_OFFICE_DOOR -> Manager Office (23..28, 21..22)
        "#,,,,,,,#,,,,#####kk#,#,,,,,,#", // 22
        "##############################"  // 23
    )

    // Floor 2 — Kings' Floor + Blocked Alpha 2 Staircase (strictly 30 chars per row)
    private val FLOOR_2_GRID = arrayOf(
        "##############################", // 00
        "#,,,,,,,,#,,,,,,,,,,#,,,,,,,,#", // 01: Dining West (1..8,1..8), Dining Center (10..19,1..8), Dining East (21..28,1..8)
        "#,,,,,,,,#,,,,,,,,,,#,,,,,,,,#", // 02
        "#,,,,,,,,#,,,,,,,,,,#,,,,,,,,#", // 03
        "#,,,,,,,,#,,,,,,,,,,#,,,,,,,,#", // 04
        "#,,,,,,,,#,,,,,,,,,,#,,,,,,,,#", // 05
        "#,,,,,,,,#,,,,,,,,,,#,,,,,,,,#", // 06
        "#,,,,,,,,#,,,,,,,,,,#,,,,,,,,#", // 07
        "#,,,,,,,,#,,,,,,,,,,#,,,,,,,,#", // 08
        "#####D########D##########D####", // 09: (5,9)=DINING_WEST_DOOR, (14,9)=DINING_CENTER_DOOR, (25,9)=DINING_EAST_DOOR
        "#,,,,,,,,,,,,,,,,,,,,,,,,,,,,#", // 10: Kings' Grand Promenade (1..28, 10)
        "#########,,,,####,,,,#########", // 11: Royal Kitchen (1..8,12..16), Nosferatu Chamber (21..28,12..16)
        "#kkkkkkk#,,,,#XX#,,,,#,,,,,,,#", // 12: Blocked Alpha 2 Staircase (14..15, 12..14)
        "#kkkkkkkD,,,,#XX#,,,,D,,,,,,,#", // 13: (8,13)=KITCHEN_DOOR, (21,13)=NOSFERATU_CHAMBER_DOOR
        "#kkkkkkk#,,,,#XX#,,,,#,,,,,,,#", // 14: Alpha 2 Sign stands right in front at (14.5, 15.2)
        "#kkkkkkk#,,,,,,,,,,,,#,,,,,,,#", // 15
        "#kkkkkkk#,,,,,,,,,,,,#,,,,,,,#", // 16
        "#########,,,,####,,,,#########", // 17: Kitchen south wall & Defense Room/Gallery north wall + Staircase B cap
        "#,,,#,,,#,,,,#VV#,,,,#,,,,,,,#", // 18: Defense Room (1..3,18..22), SW Gallery (5..7,18..22), Staircase B DOWN, Assistant Chamber
        "#,,,#,,,#,,,,#VV#,,,,#,,,,,,,#", // 19
        "#,,,D,,,.,,,,#VV#,,,,D,,,,,,,#", // 20: (4,20)=DEFENSE_ROOM_DOOR, (8,20)=open archway, (21,20)=ASSISTANT_CHAMBER_DOOR
        "#,,,#,,,#,,,,,,,,,,,,#,,,,,,,#", // 21: South Landing for Staircase B (10..19, 21..22)
        "#,,,#,,,#,,,,,,,,,,,,#,,,,,,,#", // 22
        "##############################"  // 23
    )

    val GRIDS: Array<Array<String>> = arrayOf(FLOOR_0_GRID, FLOOR_1_GRID, FLOOR_2_GRID)

    init {
        for (f in 0 until FLOOR_COUNT) {
            require(GRIDS[f].size == MAP_HEIGHT) { "Floor $f height mismatch" }
            for (z in 0 until MAP_HEIGHT) {
                require(GRIDS[f][z].length == MAP_WIDTH) { "Floor $f row $z length=${GRIDS[f][z].length}" }
            }
        }
    }

    // Spawn tile inside Starting Cell #1 (Floor 0)
    val PLAYER_SPAWN_FLOOR = 0
    val PLAYER_SPAWN_TILE = 2 to 20

    // Escape & Special Puzzle World Positions
    val MINE_WALL_TILE = 2 to 1
    val MINE_EXIT_TILE = 2 to 0
    val MINECART_TILE = 6 to 4
    val MOUNTAIN_GATE_TILE = 14 to 0

    val MOUNTAIN_MECHANISM_POS: Pair<Float, Float> by lazy {
        val (cx, cz) = tileCenter(13, 1)
        cx to (cz - 0.55f)
    }
    val MOUNTAIN_ROAD_LOCK_POS: Pair<Float, Float> by lazy {
        val (cx, cz) = tileCenter(15, 1)
        cx to (cz - 0.55f)
    }
    val MINECART_POS: Pair<Float, Float> by lazy { tileCenter(MINECART_TILE.first, MINECART_TILE.second) }
    val MINE_STONE_WALL_POS: Pair<Float, Float> by lazy { tileCenter(MINE_WALL_TILE.first, MINE_WALL_TILE.second) }

    // Staircase portal definitions
    // Staircase A: Floor 0 (14..15, 13..15) 'U' <-> Floor 1 (14..15, 13..15) 'V'
    // Staircase B: Floor 1 (14..15, 18..20) 'U' <-> Floor 2 (14..15, 18..20) 'V'
    fun isStairATile(tx: Int, tz: Int): Boolean = tx in 14..15 && tz in 13..15
    fun isStairBTile(tx: Int, tz: Int): Boolean = tx in 14..15 && tz in 18..20

    fun floorBaseY(floor: Int): Float = floor * FLOOR_HEIGHT

    /**
     * Smoothly computes real 3D ground elevation including ascending/descending walkable staircases.
     */
    fun groundElevationAt(floor: Int, wx: Float, wz: Float): Float {
        val (tx, tz) = worldToTile(wx, wz)
        // Staircase A (Floor 0 <-> Floor 1): walking north (z decreasing from 16*S to 13*S) rises 0.0 -> 4.0
        if ((floor == 0 || floor == 1) && isStairATile(tx, tz)) {
            val zBottom = 16f * TILE_SIZE
            val zTop = 13f * TILE_SIZE
            val t = ((zBottom - wz) / (zBottom - zTop)).coerceIn(0f, 1f)
            return t * FLOOR_HEIGHT
        }
        // Staircase B (Floor 1 <-> Floor 2): walking south (z increasing from 18*S to 21*S) rises 4.0 -> 8.0
        if ((floor == 1 || floor == 2) && isStairBTile(tx, tz)) {
            val zBottom = 18f * TILE_SIZE
            val zTop = 21f * TILE_SIZE
            val t = ((wz - zBottom) / (zTop - zBottom)).coerceIn(0f, 1f)
            return FLOOR_HEIGHT + t * FLOOR_HEIGHT
        }
        return floorBaseY(floor)
    }

    /**
     * Checks if walking across a staircase seamlessly transitions the entity to the upper/lower floor.
     */
    fun resolveFloorTransition(currentFloor: Int, wx: Float, wz: Float): Int {
        val (tx, _) = worldToTile(wx, wz)
        if (tx in 14..15) {
            if (currentFloor == 0 && wz <= 13.35f * TILE_SIZE && wz >= 11.5f * TILE_SIZE) return 1
            if (currentFloor == 1 && wz >= 15.65f * TILE_SIZE && wz <= 17.0f * TILE_SIZE) return 0
            if (currentFloor == 1 && wz >= 20.65f * TILE_SIZE && wz <= 22.0f * TILE_SIZE) return 2
            if (currentFloor == 2 && wz <= 18.35f * TILE_SIZE && wz >= 16.5f * TILE_SIZE) return 1
        }
        return currentFloor
    }

    fun tileAt(floor: Int, tx: Int, tz: Int): Char {
        if (floor !in 0 until FLOOR_COUNT || tx !in 0 until MAP_WIDTH || tz !in 0 until MAP_HEIGHT) return '#'
        return GRIDS[floor][tz][tx]
    }

    fun worldToTile(wx: Float, wz: Float): Pair<Int, Int> {
        val tx = kotlin.math.floor(wx / TILE_SIZE).toInt()
        val tz = kotlin.math.floor(wz / TILE_SIZE).toInt()
        return tx to tz
    }

    fun tileCenter(tx: Int, tz: Int): Pair<Float, Float> =
        ((tx + 0.5f) * TILE_SIZE) to ((tz + 0.5f) * TILE_SIZE)

    fun isSolidStaticTile(ch: Char): Boolean = ch == '#' || ch == 'P' || ch == 'F' || ch == 'X'

    fun isInMineZone(floor: Int, wx: Float, wz: Float): Boolean {
        if (floor != 0) return false
        val (tx, tz) = worldToTile(wx, wz)
        return tx in 1..10 && tz in 0..7
    }

    fun isInLabZone(floor: Int, wx: Float, wz: Float): Boolean {
        if (floor != 0) return false
        val (tx, tz) = worldToTile(wx, wz)
        return tx in 21..28 && tz in 1..8
    }

    fun isInGardenZone(floor: Int, wx: Float, wz: Float): Boolean {
        if (floor != 1) return false
        val (_, tz) = worldToTile(wx, wz)
        return tz <= 6
    }

    /**
     * Strict territory for the Fat Cook: Royal Kitchen + bridge + all 3 Grand Dining Rooms on Floor 2.
     */
    fun isInCookZone(floor: Int, tx: Int, tz: Int): Boolean {
        if (floor != 2) return false
        val inKitchen = tx in 1..8 && tz in 12..16
        val inBridge = tx in 9..12 && tz in 10..14
        val inDiningWing = tx in 1..28 && tz in 1..10
        return inKitchen || inBridge || inDiningWing
    }

    fun isWalkable(
        floor: Int,
        wx: Float,
        wz: Float,
        radius: Float,
        doors: List<DoorState>,
        puzzle: PuzzleProgress = PuzzleProgress(),
        ignoreUnlockedDoors: Boolean = false
    ): Boolean {
        val minTx = kotlin.math.floor((wx - radius) / TILE_SIZE).toInt()
        val maxTx = kotlin.math.floor((wx + radius) / TILE_SIZE).toInt()
        val minTz = kotlin.math.floor((wz - radius) / TILE_SIZE).toInt()
        val maxTz = kotlin.math.floor((wz + radius) / TILE_SIZE).toInt()

        for (tz in minTz..maxTz) {
            for (tx in minTx..maxTx) {
                val ch = tileAt(floor, tx, tz)
                if (isSolidStaticTile(ch)) {
                    if (circleIntersectsTile(wx, wz, radius, tx, tz)) return false
                }
                if (ch == 'W' && !puzzle.mineWallBreached) {
                    if (circleIntersectsTile(wx, wz, radius, tx, tz)) return false
                }
                if (ch == 'D' || ch == 'G') {
                    val door = doors.firstOrNull { it.floor == floor && it.gridX == tx && it.gridZ == tz }
                    val blocked = if (door == null) {
                        true
                    } else if (ignoreUnlockedDoors && !door.isLocked && !door.isMetalBarred) {
                        false
                    } else {
                        !door.isOpen && door.openProgress < 0.60f
                    }
                    if (blocked && circleIntersectsDoorSlab(wx, wz, radius, tx, tz, door?.isVerticalAxis == true)) {
                        return false
                    }
                }
            }
        }

        // Minecart choke obstruction in Mine Tunnel until rolled aside with Minecart Handle
        if (floor == 0 && !puzzle.minecartMoved) {
            val (mcx, mcz) = MINECART_POS
            if (hypot(wx - mcx, wz - mcz) < radius + 0.95f) return false
        }

        // Static dining tables & large props on this floor
        for (c in STATIC_COLLIDERS) {
            if (c.floor == floor) {
                val dx = wx - c.x
                val dz = wz - c.z
                val minD = radius + c.radius
                if (dx * dx + dz * dz < minD * minD) return false
            }
        }
        return true
    }

    private fun circleIntersectsTile(cx: Float, cz: Float, r: Float, tx: Int, tz: Int): Boolean {
        val minX = tx * TILE_SIZE; val maxX = (tx + 1) * TILE_SIZE
        val minZ = tz * TILE_SIZE; val maxZ = (tz + 1) * TILE_SIZE
        val closestX = cx.coerceIn(minX, maxX)
        val closestZ = cz.coerceIn(minZ, maxZ)
        val dx = cx - closestX; val dz = cz - closestZ
        return dx * dx + dz * dz < r * r
    }

    private fun circleIntersectsDoorSlab(
        cx: Float, cz: Float, r: Float,
        tx: Int, tz: Int, isVerticalAxis: Boolean
    ): Boolean {
        val halfThick = 0.16f
        val minX: Float; val maxX: Float; val minZ: Float; val maxZ: Float
        if (isVerticalAxis) {
            val midX = (tx + 0.5f) * TILE_SIZE
            minX = midX - halfThick; maxX = midX + halfThick
            minZ = tz * TILE_SIZE; maxZ = (tz + 1) * TILE_SIZE
        } else {
            val midZ = (tz + 0.5f) * TILE_SIZE
            minX = tx * TILE_SIZE; maxX = (tx + 1) * TILE_SIZE
            minZ = midZ - halfThick; maxZ = midZ + halfThick
        }
        val closestX = cx.coerceIn(minX, maxX)
        val closestZ = cz.coerceIn(minZ, maxZ)
        val dx = cx - closestX; val dz = cz - closestZ
        return dx * dx + dz * dz < r * r
    }

    fun hasLineOfSight(
        floor: Int,
        x1: Float, z1: Float,
        x2: Float, z2: Float,
        doors: List<DoorState>,
        puzzle: PuzzleProgress = PuzzleProgress()
    ): Boolean {
        val dist = hypot(x2 - x1, z2 - z1)
        if (dist < 0.05f) return true
        val steps = (dist / 0.28f).toInt().coerceAtLeast(2)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val sx = x1 + (x2 - x1) * t
            val sz = z1 + (z2 - z1) * t
            val (tx, tz) = worldToTile(sx, sz)
            val ch = tileAt(floor, tx, tz)
            if (isSolidStaticTile(ch)) return false
            if (ch == 'W' && !puzzle.mineWallBreached) return false
            if (ch == 'D' || ch == 'G') {
                val door = doors.firstOrNull { it.floor == floor && it.gridX == tx && it.gridZ == tz }
                if (door == null || (!door.isOpen && door.openProgress < 0.55f)) {
                    val center = tileCenter(tx, tz)
                    if (door?.isVerticalAxis == true) {
                        if (abs(sx - center.first) < 0.25f) return false
                    } else {
                        if (abs(sz - center.second) < 0.25f) return false
                    }
                }
            }
        }
        return true
    }

    fun roomKeyAt(floor: Int, x: Float, z: Float): String {
        val (tx, tz) = worldToTile(x, z)
        return when (floor) {
            0 -> when {
                tx in 1..10 && tz <= 7 -> "mine_tunnel"
                tx in 14..19 && tz in 1..5 -> "mine_control"
                tx in 21..28 && tz in 1..8 -> "scientist_lab"
                tx in 1..4 && tz in 18..22 -> "cell_1"
                tx in 1..4 && tz in 11..15 -> "cell_2"
                tx in 11..17 && tz in 19..22 -> "workers_room"
                tx in 21..28 && tz in 10..15 -> "secondary_quarters"
                tx in 21..28 && tz in 17..22 -> "iron_storage"
                tx in 14..15 && tz in 13..15 -> "stairs_main"
                else -> "basement_hall"
            }
            1 -> when {
                tz <= 6 -> "garden"
                tx in 1..7 && tz in 8..15 -> "west_library"
                tx in 23..28 && tz in 8..15 -> "east_library"
                tx in 9..12 && tz in 8..10 -> "lounge"
                tx in 18..21 && tz in 8..10 -> "guest_east"
                tx in 1..7 && tz in 17..22 -> "main_storage"
                tx in 9..12 && tz in 19..22 -> "guest_west"
                tx in 18..19 && tz in 19..22 -> "bathroom"
                tx in 23..28 && tz in 17..19 -> "east_office"
                tx in 23..28 && tz in 21..22 -> "manager_office"
                tx in 14..15 && tz in 18..20 -> "stairs_kings"
                else -> "main_hall"
            }
            else -> when {
                tx in 1..8 && tz in 1..8 -> "dining_west"
                tx in 10..19 && tz in 1..8 -> "dining_center"
                tx in 21..28 && tz in 1..8 -> "dining_east"
                tx in 1..7 && tz in 12..16 -> "royal_kitchen"
                tx in 22..28 && tz in 12..16 -> "nosferatu_room"
                tx in 22..28 && tz in 18..22 -> "assistant_room"
                tx in 1..3 && tz in 18..22 -> "defense_room"
                tx in 5..7 && tz in 18..22 -> "kings_gallery"
                tx in 13..16 && tz in 12..15 -> "alpha2_stairs"
                else -> "kings_promenade"
            }
        }
    }

    fun roomNameAt(floor: Int, x: Float, z: Float): String =
        com.example.game.i18n.GameWorldLocalization.roomName(
            com.example.game.model.GameLanguage.AR,
            roomKeyAt(floor, x, z)
        )

    data class StaticCollider(val floor: Int, val x: Float, val z: Float, val radius: Float)
    data class DiningTableSpec(val floor: Int, val cx: Float, val cz: Float, val width: Float, val length: Float, val isCenterRoyal: Boolean)
    data class TorchLight(val floor: Int, val x: Float, val y: Float, val z: Float, val r: Float, val g: Float, val b: Float, val wallDx: Float, val wallDz: Float)
    data class ChandelierSpec(val floor: Int, val x: Float, val z: Float, val radius: Float, val isGrand: Boolean)
    data class BookshelfRow(val floor: Int, val x: Float, val z: Float, val sx: Float, val sz: Float)

    // 3 Grand Dining Rooms on Floor 2 — each with a massive central dining table!
    val DINING_TABLES: List<DiningTableSpec> by lazy {
        val (wX, wZ) = tileCenter(4, 4)
        val (cX, cZ) = tileCenter(14, 4)
        val (eX, eZ) = tileCenter(24, 4)
        listOf(
            DiningTableSpec(2, wX + 0.5f, wZ, 2.0f, 5.2f, false),
            DiningTableSpec(2, cX + 1.0f, cZ, 2.5f, 6.2f, true),
            DiningTableSpec(2, eX + 0.5f, eZ, 2.0f, 5.2f, false)
        )
    }

    // Two Giant Libraries on Floor 1 filled with tall bookshelf rows!
    val LIBRARY_SHELVES: List<BookshelfRow> by lazy {
        val list = mutableListOf<BookshelfRow>()
        // West Giant Library (tx 1..7, tz 8..15)
        for (rowZ in listOf(9, 11, 13)) {
            val (lx, lz) = tileCenter(3, rowZ)
            list += BookshelfRow(1, lx, lz, 3.6f, 0.62f)
        }
        // East Giant Library (tx 23..28, tz 8..15)
        for (rowZ in listOf(9, 11, 13)) {
            val (rx, rz) = tileCenter(26, rowZ)
            list += BookshelfRow(1, rx, rz, 3.4f, 0.62f)
        }
        list
    }

    // Kitchen butcher prep table on Floor 2 where Fat Cook actively chops & prepares food!
    val KITCHEN_TABLE_TILE = 3 to 14

    // Rich, carefully arranged palace decorative furniture across all 3 floors (zero overlaps, baked into floor VBOs!)
    val DECOR_PROPS: List<DecorProp> by lazy {
        val list = mutableListOf<DecorProp>()
        val pi = PI.toFloat()
        val halfPi = pi * 0.5f
        fun prop(
            id: String, floor: Int, kind: DecorKind, tx: Int, tz: Int,
            offX: Float = 0f, offZ: Float = 0f, yaw: Float = 0f, radius: Float = 0f
        ) {
            val (cx, cz) = tileCenter(tx, tz)
            list += DecorProp(id, floor, kind, cx + offX, cz + offZ, yaw, radius)
        }

        // === FLOOR 0: BASEMENT & PRISON ===
        prop("cot_cell1", 0, DecorKind.PRISON_COT, 1, 18, -0.45f, -0.35f, halfPi, 0.52f)
        prop("cot_cell2", 0, DecorKind.PRISON_COT, 1, 15, -0.45f, 0.35f, halfPi, 0.52f)
        prop("barrel_workers_1", 0, DecorKind.WINE_BARREL, 16, 22, 0.4f, 0.45f, 0f, 0.38f)
        prop("crate_workers_1", 0, DecorKind.WOOD_CRATE, 11, 22, -0.45f, 0.45f, 0.2f, 0.42f)
        prop("crate_iron_1", 0, DecorKind.WOOD_CRATE, 22, 22, -0.4f, 0.45f, 0.1f, 0.42f)
        prop("crate_iron_2", 0, DecorKind.WOOD_CRATE, 27, 17, 0.45f, -0.45f, -0.15f, 0.42f)
        prop("barrel_iron_1", 0, DecorKind.WINE_BARREL, 24, 22, 0f, 0.48f, 0f, 0.38f)
        prop("cot_servants_1", 0, DecorKind.PRISON_COT, 22, 10, -0.35f, -0.45f, 0f, 0.52f)
        prop("side_servants", 0, DecorKind.SIDE_TABLE, 26, 10, 0f, -0.68f, 0f, 0.34f)
        prop("crate_mine_ctrl", 0, DecorKind.WOOD_CRATE, 14, 1, -0.45f, -0.45f, 0f, 0.42f)
        prop("candelabra_base_1", 0, DecorKind.FLOOR_CANDELABRA, 18, 16, 0.45f, -0.35f, 0f, 0.24f)
        prop("paint_base_1", 0, DecorKind.WALL_PAINTING, 16, 17, 0f, 1.12f, pi, 0f)
        prop("paint_base_2", 0, DecorKind.WALL_PAINTING, 25, 10, 0f, -1.12f, 0f, 0f)

        // === FLOOR 1: MAIN FLOOR ===
        // Plush crimson rugs (no collider)
        prop("rug_main_hall_1", 1, DecorKind.CRIMSON_RUG, 15, 11, 0f, 0f, 0f, 0f)
        prop("rug_main_hall_2", 1, DecorKind.CRIMSON_RUG, 11, 12, 0f, 0f, halfPi, 0f)
        prop("rug_main_hall_3", 1, DecorKind.CRIMSON_RUG, 19, 12, 0f, 0f, halfPi, 0f)
        prop("rug_lounge", 1, DecorKind.CRIMSON_RUG, 10, 9, 0f, 0f, 0f, 0f)
        prop("rug_guest_west", 1, DecorKind.CRIMSON_RUG, 11, 20, 0f, 0f, 0f, 0f)
        prop("rug_guest_east", 1, DecorKind.CRIMSON_RUG, 19, 9, 0f, 0f, 0f, 0f)
        // Sitting Lounge sofa, armchair & side table
        prop("sofa_lounge", 1, DecorKind.VELVET_SOFA, 9, 9, -0.62f, 0f, halfPi, 0.56f)
        prop("chair_lounge", 1, DecorKind.ARMCHAIR, 12, 9, 0.52f, 0.2f, -halfPi, 0.42f)
        prop("table_lounge", 1, DecorKind.SIDE_TABLE, 10, 8, 0f, -0.65f, 0f, 0.34f)
        // Grandfather Clocks in Grand Main Hall & Promenade
        prop("clock_north_hall", 1, DecorKind.GRANDFATHER_CLOCK, 16, 8, 0.78f, -0.72f, 0f, 0.36f)
        prop("clock_south_hall", 1, DecorKind.GRANDFATHER_CLOCK, 12, 17, 0f, 0.78f, pi, 0.36f)
        // Royal Guest Beds
        prop("bed_guest_west", 1, DecorKind.ROYAL_BED, 12, 20, 0.32f, 0f, -halfPi, 0.72f)
        prop("bed_guest_east", 1, DecorKind.ROYAL_BED, 18, 8, -0.25f, -0.28f, halfPi, 0.68f)
        // Bathroom Clawfoot Tub
        prop("tub_bathroom", 1, DecorKind.BATHTUB, 18, 22, -0.25f, 0.40f, pi, 0.50f)
        // Offices — Mahogany Study Desks
        prop("desk_east_office", 1, DecorKind.STUDY_DESK, 25, 18, 0f, 0f, 0f, 0.56f)
        prop("desk_manager", 1, DecorKind.STUDY_DESK, 26, 21, 0f, -0.25f, 0f, 0.54f)
        // Main Storage Barrels & Crates
        prop("crate_main_st_1", 1, DecorKind.WOOD_CRATE, 1, 22, -0.45f, 0.45f, 0.1f, 0.42f)
        prop("barrel_main_st_1", 1, DecorKind.WINE_BARREL, 3, 22, 0f, 0.48f, 0f, 0.38f)
        prop("barrel_main_st_2", 1, DecorKind.WINE_BARREL, 7, 17, 0.45f, -0.45f, 0f, 0.38f)
        // Floor Candelabras & Wall Portraits across Floor 1
        prop("cand_hall_1", 1, DecorKind.FLOOR_CANDELABRA, 13, 12, -0.4f, -0.4f, 0f, 0.24f)
        prop("cand_hall_2", 1, DecorKind.FLOOR_CANDELABRA, 17, 12, 0.4f, -0.4f, 0f, 0.24f)
        prop("cand_lib_w", 1, DecorKind.FLOOR_CANDELABRA, 7, 8, 0.45f, -0.45f, 0f, 0.24f)
        prop("cand_lib_e", 1, DecorKind.FLOOR_CANDELABRA, 23, 8, -0.45f, -0.45f, 0f, 0.24f)
        prop("paint_main_1", 1, DecorKind.WALL_PAINTING, 15, 8, 0f, -1.12f, 0f, 0f)
        prop("paint_main_2", 1, DecorKind.WALL_PAINTING, 10, 8, 0f, -1.12f, 0f, 0f)
        prop("paint_main_3", 1, DecorKind.WALL_PAINTING, 25, 17, 0f, -1.12f, 0f, 0f)
        prop("paint_main_4", 1, DecorKind.WALL_PAINTING, 11, 19, 0f, -1.12f, 0f, 0f)
        // Gothic stone pillars in Main Hall corners
        prop("pillar_hall_1", 1, DecorKind.GOTHIC_PILLAR, 13, 11, -0.72f, -0.72f, 0f, 0.32f)
        prop("pillar_hall_2", 1, DecorKind.GOTHIC_PILLAR, 17, 11, 0.72f, -0.72f, 0f, 0.32f)

        // === FLOOR 2: KINGS' FLOOR ===
        // Nosferatu's Royal Four-Poster Bed, Crimson Rug & Velvet Armchair
        prop("bed_nosferatu", 2, DecorKind.ROYAL_BED, 27, 14, 0.25f, 0f, -halfPi, 0.74f)
        prop("rug_nosferatu", 2, DecorKind.CRIMSON_RUG, 25, 14, 0f, 0f, 0f, 0f)
        prop("chair_nosferatu", 2, DecorKind.ARMCHAIR, 23, 12, 0f, -0.55f, 0f, 0.42f)
        // Old Assistant's Bed & Side Table
        prop("bed_assistant", 2, DecorKind.ROYAL_BED, 27, 20, 0.25f, 0f, -halfPi, 0.72f)
        prop("table_assistant", 2, DecorKind.SIDE_TABLE, 23, 18, 0f, -0.65f, 0f, 0.34f)
        // Royal Kitchen Cast-Iron Stove & Provision Barrels
        prop("stove_kitchen", 2, DecorKind.KITCHEN_STOVE, 1, 12, -0.52f, -0.42f, halfPi, 0.56f)
        prop("barrel_kitchen_1", 2, DecorKind.WINE_BARREL, 1, 16, -0.45f, 0.45f, 0f, 0.38f)
        prop("crate_kitchen_1", 2, DecorKind.WOOD_CRATE, 6, 16, 0.4f, 0.45f, 0.1f, 0.42f)
        // South Royal Gallery Furniture (right outside Defense Room)
        prop("rug_gallery", 2, DecorKind.CRIMSON_RUG, 6, 20, 0f, 0f, 0f, 0f)
        prop("sofa_gallery", 2, DecorKind.VELVET_SOFA, 5, 18, 0f, -0.62f, 0f, 0.54f)
        prop("cand_defense", 2, DecorKind.FLOOR_CANDELABRA, 3, 18, 0.45f, -0.45f, 0f, 0.24f)
        // Kings' Promenade Clocks, Candelabras & Royal Portraits
        prop("clock_kings_1", 2, DecorKind.GRANDFATHER_CLOCK, 11, 10, 0f, -0.78f, 0f, 0.36f)
        prop("clock_kings_2", 2, DecorKind.GRANDFATHER_CLOCK, 20, 10, 0f, -0.78f, 0f, 0.36f)
        prop("cand_dining_w", 2, DecorKind.FLOOR_CANDELABRA, 1, 1, -0.45f, -0.45f, 0f, 0.24f)
        prop("cand_dining_c1", 2, DecorKind.FLOOR_CANDELABRA, 10, 1, -0.45f, -0.45f, 0f, 0.24f)
        prop("cand_dining_c2", 2, DecorKind.FLOOR_CANDELABRA, 19, 1, 0.45f, -0.45f, 0f, 0.24f)
        prop("cand_dining_e", 2, DecorKind.FLOOR_CANDELABRA, 28, 1, 0.45f, -0.45f, 0f, 0.24f)
        prop("paint_kings_1", 2, DecorKind.WALL_PAINTING, 15, 1, 0f, -1.12f, 0f, 0f)
        prop("paint_kings_2", 2, DecorKind.WALL_PAINTING, 5, 1, 0f, -1.12f, 0f, 0f)
        prop("paint_kings_3", 2, DecorKind.WALL_PAINTING, 25, 1, 0f, -1.12f, 0f, 0f)
        prop("paint_kings_4", 2, DecorKind.WALL_PAINTING, 25, 12, 0f, -1.12f, 0f, 0f)
        list
    }

    val STATIC_COLLIDERS: List<StaticCollider> by lazy {
        val list = mutableListOf<StaticCollider>()
        // 3 Grand Dining Tables — full 3-circle coverage so nobody can clip through any table!
        for (dt in DINING_TABLES) {
            val r = dt.width * 0.46f
            val off = dt.length * 0.34f
            list += StaticCollider(dt.floor, dt.cx, dt.cz - off, r)
            list += StaticCollider(dt.floor, dt.cx, dt.cz, r)
            list += StaticCollider(dt.floor, dt.cx, dt.cz + off, r)
        }
        // Library giant bookshelves
        for (sh in LIBRARY_SHELVES) {
            list += StaticCollider(sh.floor, sh.x - 1.15f, sh.z, 0.42f)
            list += StaticCollider(sh.floor, sh.x, sh.z, 0.42f)
            list += StaticCollider(sh.floor, sh.x + 1.15f, sh.z, 0.42f)
        }
        // Static lab benches on Floor 0 so player & Mad Scientist walk around them cleanly
        val (lx1, lz1) = tileCenter(23, 2)
        val (lx2, lz2) = tileCenter(27, 5)
        list += StaticCollider(0, lx1 - 0.48f, lz1, 0.46f)
        list += StaticCollider(0, lx1 + 0.48f, lz1, 0.46f)
        list += StaticCollider(0, lx2 - 0.36f, lz2, 0.44f)
        list += StaticCollider(0, lx2 + 0.36f, lz2, 0.44f)
        // Royal Kitchen butcher preparation table on Floor 2
        val (kx, kz) = tileCenter(KITCHEN_TABLE_TILE.first, KITCHEN_TABLE_TILE.second)
        list += StaticCollider(2, kx - 0.20f, kz - 0.28f, 0.46f)
        list += StaticCollider(2, kx - 0.20f, kz + 0.28f, 0.46f)
        // Solid collision for EVERY decorative furniture prop with colliderRadius > 0
        for (dp in DECOR_PROPS) {
            if (dp.colliderRadius > 0.05f) {
                list += StaticCollider(dp.floor, dp.x, dp.z, dp.colliderRadius)
            }
        }
        // Solid collision for EVERY drawer, cabinet, chest, safe, red safe, lab apparatus, stand & sign!
        for (f in initialFurniture()) {
            val r = when (f.kind) {
                FurnitureKind.DRAWER -> 0.34f
                FurnitureKind.CABINET -> 0.36f
                FurnitureKind.CHEST -> 0.36f
                FurnitureKind.SAFE, FurnitureKind.RED_SAFE -> 0.38f
                FurnitureKind.BOOKSHELF_SECRET -> 0.32f
                FurnitureKind.LAB_APPARATUS -> 0.44f
                FurnitureKind.NOTE_STAND -> 0.28f
                FurnitureKind.ALPHA2_SIGN -> 0.38f
            }
            list += StaticCollider(f.floor, f.worldX, f.worldZ, r)
        }
        // Solid collision for all hiding wardrobes so enemies & walking players never clip through them
        for (h in initialHidingSpots()) {
            list += StaticCollider(h.floor, h.worldX, h.worldZ, 0.36f)
        }
        list
    }

    val CHANDELIERS: List<ChandelierSpec> by lazy {
        fun ch(f: Int, tx: Int, tz: Int, r: Float, grand: Boolean = false): ChandelierSpec {
            val (cx, cz) = tileCenter(tx, tz)
            return ChandelierSpec(f, cx, cz, r, grand)
        }
        listOf(
            // Floor 1 Grand Hall & Giant Libraries
            ch(1, 15, 11, 1.05f, true),
            ch(1, 4, 12, 0.85f),
            ch(1, 25, 12, 0.85f),
            // Floor 2 Three Dining Rooms & Nosferatu Chamber
            ch(2, 5, 4, 0.95f),
            ch(2, 15, 4, 1.25f, true),
            ch(2, 25, 4, 0.95f),
            ch(2, 25, 14, 0.90f),
            ch(2, 15, 10, 0.85f)
        )
    }

    val TORCH_LIGHTS: List<TorchLight> by lazy {
        val list = mutableListOf<TorchLight>()
        // wallDx/wallDz points FROM the wall INTO the room so every torch sits flush on a real solid wall!
        fun addTorch(floor: Int, tx: Int, tz: Int, wallDx: Float, wallDz: Float, r: Float, g: Float, b: Float) {
            val (cx, cz) = tileCenter(tx, tz)
            val off = TILE_SIZE * 0.44f
            list += TorchLight(floor, cx - wallDx * off, floorBaseY(floor) + 2.25f, cz - wallDz * off, r, g, b, wallDx, wallDz)
        }
        // Floor 0 — Atmospheric dungeon sconces mounted strictly on solid '#' walls (Mine stays pitch-dark!)
        addTorch(0, 3, 18, 0f, 1f, 0.92f, 0.62f, 0.36f)   // Cell #1 warm sconce on north wall
        addTorch(0, 6, 17, 1f, 0f, 0.96f, 0.64f, 0.36f)   // Prison corridor west wall
        addTorch(0, 13, 17, 0f, -1f, 0.94f, 0.62f, 0.34f) // South basement hall
        addTorch(0, 10, 9, 0f, 1f, 0.88f, 0.60f, 0.35f)   // North basement corridor
        addTorch(0, 15, 19, 0f, 1f, 0.95f, 0.68f, 0.42f)  // Workers' room
        addTorch(0, 17, 1, 0f, 1f, 0.90f, 0.66f, 0.42f)   // Mine control room
        addTorch(0, 24, 1, 0f, 1f, 0.52f, 0.95f, 0.72f)   // Eerie emerald Mad Scientist lab lamp
        addTorch(0, 24, 10, 0f, 1f, 0.90f, 0.62f, 0.36f)  // Secondary quarters
        addTorch(0, 24, 17, 0f, 1f, 0.88f, 0.60f, 0.36f)  // Iron storage

        // Floor 1 — Warm Victorian palace sconces + moonlit garden
        addTorch(1, 15, 8, 0f, 1f, 1.05f, 0.76f, 0.44f)   // Grand North Hall
        addTorch(1, 11, 8, 0f, 1f, 0.98f, 0.72f, 0.42f)   // Sitting lounge
        addTorch(1, 19, 8, 0f, 1f, 0.96f, 0.70f, 0.40f)   // East Guest room
        addTorch(1, 4, 8, 0f, 1f, 0.98f, 0.72f, 0.42f)    // West Giant Library
        addTorch(1, 26, 8, 0f, 1f, 0.98f, 0.72f, 0.42f)   // East Giant Library
        addTorch(1, 11, 17, 0f, -1f, 1.00f, 0.72f, 0.42f) // South Promenade
        addTorch(1, 3, 17, 0f, 1f, 0.92f, 0.68f, 0.40f)   // Main Storage
        addTorch(1, 25, 17, 0f, 1f, 1.00f, 0.75f, 0.45f)  // East Office
        addTorch(1, 25, 21, 0f, 1f, 1.00f, 0.74f, 0.44f)  // Manager Office (Safe)
        // Cool moonlit garden ambient light (wallDx=0, wallDz=0 marks no wall bracket needed)
        val (gx, gz) = tileCenter(14, 3)
        list += TorchLight(1, gx, floorBaseY(1) + 3.2f, gz, 0.46f, 0.54f, 0.92f, 0f, 0f)

        // Floor 2 — Kings' Floor golden & crimson royal sconces
        addTorch(2, 5, 1, 0f, 1f, 1.02f, 0.74f, 0.42f)    // Dining West
        addTorch(2, 15, 1, 0f, 1f, 1.06f, 0.76f, 0.44f)   // Dining Center
        addTorch(2, 25, 1, 0f, 1f, 1.02f, 0.74f, 0.42f)   // Dining East
        addTorch(2, 3, 10, 0f, 1f, 1.00f, 0.72f, 0.40f)   // Kings' Promenade West
        addTorch(2, 15, 10, 0f, 1f, 1.06f, 0.74f, 0.42f)  // Kings' Promenade Center
        addTorch(2, 23, 10, 0f, 1f, 1.00f, 0.72f, 0.40f)  // Kings' Promenade East
        addTorch(2, 4, 12, 0f, 1f, 1.02f, 0.78f, 0.48f)   // Royal Kitchen
        addTorch(2, 25, 12, 0f, 1f, 0.98f, 0.34f, 0.38f)  // Crimson glow in Nosferatu Chamber
        addTorch(2, 25, 18, 0f, 1f, 0.95f, 0.68f, 0.40f)  // Old Assistant Chamber
        addTorch(2, 6, 18, 0f, 1f, 0.96f, 0.70f, 0.40f)   // Royal Gallery SW
        addTorch(2, 2, 18, 0f, 1f, 1.00f, 0.28f, 0.26f)   // Crimson sconce inside Small Defense Room
        list
    }

    fun initialDoors(): List<DoorState> = listOf(
        // Floor 0 — Basement
        DoorState(DoorId.CELL_1_DOOR, 0, 5, 20, "باب الزنزانة الأولى", isVerticalAxis = true, requiredKey = ItemId.CELL_KEY, isLocked = true, isIronBars = true),
        DoorState(DoorId.CELL_2_DOOR, 0, 5, 14, "باب الزنزانة الثانية", isVerticalAxis = true, requiredKey = null, isLocked = false, isIronBars = true),
        DoorState(DoorId.WORKERS_DOOR, 0, 14, 18, "باب غرفة العمال", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.LAB_DOOR, 0, 20, 7, "باب معمل العالم المجنون", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.BASEMENT_IRON_STORAGE_DOOR, 0, 20, 19, "باب مخزن القبو الحديدي", isVerticalAxis = true, requiredKey = ItemId.RUSTY_KEY, isLocked = true, isIronBars = true),
        DoorState(DoorId.MINE_CONTROL_DOOR, 0, 16, 6, "باب غرفة تحكم المنجم", isVerticalAxis = false, requiredKey = ItemId.MINE_CONTROL_KEY, isLocked = true, isIronBars = true),
        DoorState(DoorId.MINE_ENTRANCE_GATE, 0, 11, 5, "بوابة مدخل المنجم", isVerticalAxis = true, requiredKey = ItemId.MINE_KEY, isLocked = true, isIronBars = true),

        // Floor 1 — Main Floor & Backyard Garden
        DoorState(DoorId.WEST_LIBRARY_DOOR, 1, 8, 11, "باب المكتبة الغربية", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.EAST_LIBRARY_DOOR, 1, 22, 11, "باب المكتبة الشرقية", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.GUEST_EAST_DOOR, 1, 19, 10, "باب غرفة الضيوف الشرقية", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.MAIN_STORAGE_DOOR, 1, 4, 16, "باب مخزن الطابق الرئيسي", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.GUEST_WEST_DOOR, 1, 10, 18, "باب غرفة الضيوف الغربية", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.BATHROOM_DOOR, 1, 18, 18, "باب الحمام", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.EAST_OFFICE_DOOR, 1, 22, 18, "باب المكتب الشرقي", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.MANAGER_OFFICE_DOOR, 1, 22, 21, "باب مكتب الإدارة", isVerticalAxis = true, requiredKey = ItemId.OFFICE_KEY, isLocked = true),
        DoorState(DoorId.GARDEN_SERVICE_DOOR, 1, 14, 7, "باب الخدمة للحديقة", isVerticalAxis = false, requiredKey = ItemId.PLIERS, isLocked = true, isMetalBarred = true),
        DoorState(DoorId.MOUNTAIN_EXIT_GATE, 1, 14, 0, "بوابة طريق الجبل", isVerticalAxis = false, requiredKey = ItemId.MOUNTAIN_GATE_KEY, isLocked = true, isIronBars = true, isMountainGate = true),

        // Floor 2 — Kings' Floor
        DoorState(DoorId.DINING_WEST_DOOR, 2, 5, 9, "باب قاعة الطعام الغربية", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.DINING_CENTER_DOOR, 2, 14, 9, "باب قاعة الطعام الوسطى", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.DINING_EAST_DOOR, 2, 25, 9, "باب قاعة الطعام الشرقية", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.KITCHEN_DOOR, 2, 8, 13, "باب المطبخ الملكي", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.NOSFERATU_CHAMBER_DOOR, 2, 21, 13, "باب غرفة نوسفراتو", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.ASSISTANT_CHAMBER_DOOR, 2, 21, 20, "باب غرفة مساعد نوسفراتو", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.DEFENSE_ROOM_DOOR, 2, 4, 20, "باب غرفة الدفاع", isVerticalAxis = true, requiredKey = null, isLocked = false)
    )

    fun initialFurniture(): List<InteractiveFurniture> {
        fun pt(tx: Int, tz: Int) = tileCenter(tx, tz)
        val list = mutableListOf<InteractiveFurniture>()
        fun addFurn(
            id: String, floor: Int, kind: FurnitureKind, nameAr: String,
            tx: Int, tz: Int, offX: Float, offZ: Float, facingYaw: Float,
            requiredItem: ItemId? = null,
            containedItemUids: List<String> = emptyList(),
            noteTextAr: String = "",
            provokesScientist: Boolean = false
        ) {
            val (cx, cz) = pt(tx, tz)
            val baseY = floorBaseY(floor)
            val wy = baseY + when (kind) {
                FurnitureKind.DRAWER -> 0.54f
                FurnitureKind.CABINET -> 0.72f
                FurnitureKind.CHEST -> 0.34f
                FurnitureKind.SAFE, FurnitureKind.RED_SAFE -> 0.64f
                FurnitureKind.BOOKSHELF_SECRET -> 1.15f
                FurnitureKind.LAB_APPARATUS -> 0.86f
                FurnitureKind.NOTE_STAND -> 0.74f
                FurnitureKind.ALPHA2_SIGN -> 1.35f
            }
            list += InteractiveFurniture(
                id = id, floor = floor, kind = kind, nameAr = nameAr,
                worldX = cx + offX, worldY = wy, worldZ = cz + offZ,
                facingYaw = facingYaw, requiredItem = requiredItem,
                containedItemUids = containedItemUids,
                noteTextAr = noteTextAr,
                provokesScientist = provokesScientist
            )
        }

        val pi = PI.toFloat()
        val halfPi = pi * 0.5f
        // Local +Z is the front of every furniture piece:
        // North wall (offZ < 0) -> facingYaw = 0f (faces South +Z into room)
        // South wall (offZ > 0) -> facingYaw = pi (faces North -Z into room)
        // West wall  (offX < 0) -> facingYaw = halfPi (faces East +X into room)
        // East wall  (offX > 0) -> facingYaw = -halfPi (faces West -X into room)

        // --- FLOOR 0: BASEMENT ---
        // Cell #1 low dresser holding CELL_KEY (1 item)
        addFurn("drawer_cell1", 0, FurnitureKind.DRAWER, "درج الزنزانة", 4, 22, 0f, 0.88f, pi, containedItemUids = listOf("cell_key"))
        // Cell #2 prisoner dresser holding WOODEN_DART (1 item)
        addFurn("drawer_cell2", 0, FurnitureKind.DRAWER, "درج السجين القديم", 2, 11, 0f, -0.88f, 0f, containedItemUids = listOf("dart_cell2"))
        // Workers' Room dresser & cabinet holding RUSTY_KEY & FLASHLIGHT (2 items)
        addFurn("drawer_workers", 0, FurnitureKind.DRAWER, "درج غرفة العمال", 12, 22, 0f, 0.88f, pi, containedItemUids = listOf("rusty_key"))
        addFurn("cabinet_workers", 0, FurnitureKind.CABINET, "خزانة معدات العمال", 17, 21, 0.86f, 0f, -halfPi, containedItemUids = listOf("flashlight_workers"))
        // Secondary Quarters cabinet + dresser holding BATTERY & WOODEN_DART (2 items, well spaced)
        addFurn("cabinet_secondary", 0, FurnitureKind.CABINET, "خزانة العمال الثانوية", 28, 11, 0.86f, 0f, -halfPi, containedItemUids = listOf("dart_secondary"))
        addFurn("drawer_secondary", 0, FurnitureKind.DRAWER, "درج غرفة الخدم", 23, 15, 0f, 0.88f, pi, containedItemUids = listOf("battery_sec"))
        // Iron Storage chest holding MINE_KEY (1 item)
        addFurn("chest_iron_storage", 0, FurnitureKind.CHEST, "صندوق المخزن الحديدي", 28, 21, 0.78f, 0f, -halfPi, containedItemUids = listOf("mine_key"))
        // Mine Supply Cabinet tucked flush against north dead-end wall of corridor (1 item)
        addFurn("cabinet_mine_supply", 0, FurnitureKind.CABINET, "خزانة معدات المنجم", 12, 1, 0f, -0.84f, 0f, containedItemUids = listOf("blast_charge"))
        // Mine Control Room cabinet holding DETONATOR_TRIGGER (1 item)
        addFurn("cabinet_mine_control", 0, FurnitureKind.CABINET, "خزانة جهاز التفعيل", 19, 2, 0.86f, 0f, -halfPi, containedItemUids = listOf("detonator_trigger"))
        // Mad Scientist Lab interactive experiment apparatus + drawer holding WOODEN_DART (1 item)
        addFurn(
            "lab_apparatus_1", 0, FurnitureKind.LAB_APPARATUS, "أجهزة تجارب العالم المجنون", 25, 2, 0f, -0.55f, 0f,
            noteTextAr = "مذكرة العالم المجنون:\n«لا تقترب من تجاربي! مارد المنجم أعمى تماماً، لا يراك لكنه يسمع حتى همس الخطوات — انحنِ داخل المنجم وإلا سيسحقك!»",
            provokesScientist = true
        )
        addFurn("drawer_lab", 0, FurnitureKind.DRAWER, "درج أدوات المعمل", 28, 7, 0.88f, 0f, -halfPi, containedItemUids = listOf("dart_lab"), provokesScientist = true)

        // --- FLOOR 1: MAIN FLOOR & GARDEN ---
        // Main Storage cabinet & chest holding PLIERS & MECHANICAL_HANDLE (2 items)
        addFurn("cabinet_main_storage_1", 1, FurnitureKind.CABINET, "خزانة المخزن الغربي", 1, 19, -0.86f, 0f, halfPi, containedItemUids = listOf("pliers"))
        addFurn("chest_main_storage_2", 1, FurnitureKind.CHEST, "صندوق المعدات الميكانيكية", 6, 22, 0f, 0.82f, pi, containedItemUids = listOf("mechanical_handle"))
        // East Office desk dresser holding OFFICE_KEY (1 item)
        addFurn("drawer_east_office", 1, FurnitureKind.DRAWER, "درج المكتب الشرقي", 28, 18, 0.88f, 0f, -halfPi, containedItemUids = listOf("office_key"))
        // Manager's Locked Office: Dresser (empty) + IRON SAFE holding MOUNTAIN_GATE_KEY & MINE_CONTROL_KEY (2 items total in room!)
        addFurn("drawer_manager_office", 1, FurnitureKind.DRAWER, "درج مكتب الإدارة", 24, 22, 0f, 0.88f, pi)
        addFurn(
            "safe_manager_office", 1, FurnitureKind.SAFE, "الخزنة الحديدية", 28, 21, 0.80f, 0f, -halfPi,
            requiredItem = ItemId.SAFE_KEY,
            containedItemUids = listOf("mountain_gate_key", "mine_control_key"),
            noteTextAr = "ورقة الدليل (من داخل الخزنة):\n• نهاية الجبل: افتح باب الحديقة بالكماشة، ركّب المقبض الميكانيكي، فك السلسلة بمفتاح الطريق وافتح البوابة بمفتاح بوابة الجبل.\n• نهاية المنجم: افتح المنجم من الطابق السفلي، حرّك العربة بالمقبض، ضع عبوة التفجير على الجدار الحجري وفعّلها بجهاز غرفة التحكم."
        )
        // West Giant Library Secret Bookshelf holding SAFE_KEY
        addFurn("bookshelf_secret_west", 1, FurnitureKind.BOOKSHELF_SECRET, "رف كتب غريب (المكتبة الغربية)", 1, 10, -0.86f, 0f, halfPi, containedItemUids = listOf("safe_key"))
        // East Giant Library cabinet & lectern stand
        addFurn("cabinet_east_lib", 1, FurnitureKind.CABINET, "خزانة المخطوطات", 28, 14, 0.86f, 0f, -halfPi, containedItemUids = listOf("battery_lib"))
        addFurn(
            "note_east_lib", 1, FurnitureKind.NOTE_STAND, "مخطوطة القصر", 24, 14, -0.45f, 0.25f, halfPi,
            noteTextAr = "سجل قصر نوسفراتو:\nيضم القصر طريقين مستقلين للهروب:\n١) طريق الجبل خلف الحديقة الخلفية.\n٢) نفق المنجم أسفل الطابق السفلي.\nتلميح: في الطابق الثالث غرفة دفاع صغيرة بها خزنة حمراء تحتوي سلاح التخدير الخشبي!"
        )
        // Guest Rooms & Bathroom dressers/cabinets (strictly 1 item each!)
        addFurn("drawer_guest_west", 1, FurnitureKind.DRAWER, "درج غرفة الضيوف الغربية", 11, 22, 0f, 0.88f, pi, containedItemUids = listOf("dart_guest_west"))
        addFurn("drawer_guest_east", 1, FurnitureKind.DRAWER, "درج غرفة الضيوف الشرقية", 20, 8, 0f, -0.88f, 0f, containedItemUids = listOf("road_key"))
        addFurn("cabinet_bathroom", 1, FurnitureKind.CABINET, "خزانة الحمام", 19, 22, 0f, 0.86f, pi, containedItemUids = listOf("battery_bath"))

        // --- FLOOR 2: KINGS' FLOOR (الطابق الثالث) ---
        // Blocked Alpha 2 Upper Staircase Sign
        addFurn(
            "sign_alpha2_blocked", 2, FurnitureKind.ALPHA2_SIGN, "لافتة الدرج العلوي", 14, 15, 1.2f, -0.55f, 0f,
            noteTextAr = "مستقبلاً في Alpha 2\n\nهذا الطابق العلوي مغلق حالياً في إصدار Alpha 1 وسيتم فتحه في التحديث القادم Alpha 2."
        )
        // Nosferatu Chamber note stand & cabinet (1 item)
        addFurn(
            "note_nosferatu_room", 2, FurnitureKind.NOTE_STAND, "يوميات الكونت نوسفراتو", 28, 13, 0.72f, 0f, -halfPi,
            noteTextAr = "يوميات نوسفراتو:\n«كل عامل توصيل يدخل قصري يظن أنه سيهرب عبر الجبل أو المنجم... لكن خطواتهم تفضحهم في كل طابق!»"
        )
        addFurn("cabinet_nosferatu", 2, FurnitureKind.CABINET, "خزانة غرفة نوسفراتو", 26, 16, 0f, 0.86f, pi, containedItemUids = listOf("battery_kings"))
        // Old Assistant Chamber dresser (1 item)
        addFurn("drawer_assistant", 2, FurnitureKind.DRAWER, "درج مساعد نوسفراتو", 26, 22, 0f, 0.88f, pi, containedItemUids = listOf("dart_assistant"))
        // Royal Kitchen dresser (1 item) & Dining Center cabinet holding DEFENSE_KEY (1 item)
        addFurn("drawer_kitchen", 2, FurnitureKind.DRAWER, "درج المطبخ الملكي", 3, 16, 0f, 0.88f, pi, containedItemUids = listOf("dart_kitchen"))
        addFurn("cabinet_dining_center", 2, FurnitureKind.CABINET, "خزانة قاعة الطعام", 19, 3, 0.86f, 0f, -halfPi, containedItemUids = listOf("defense_key"))
        // NEW SMALL DEFENSE ROOM (Floor 2 SW) — RED SAFE unlocked with DEFENSE_KEY holding WOODEN_TRANQ_GUN!
        addFurn(
            "safe_defense_red", 2, FurnitureKind.RED_SAFE, "الخزنة الحمراء", 1, 20, -0.78f, 0f, halfPi,
            requiredItem = ItemId.DEFENSE_KEY,
            containedItemUids = listOf("wooden_tranq_gun"),
            noteTextAr = "مسدس التخدير الخشبي (خزنة الدفاع الحمراء):\nيتسع لطقتين فقط من الإبر الخشبية المخدرة.\n• جميع الشخصيات تسقط بإبرة واحدة.\n• نوسفراتو يراوغ فجأة لليسار عند الإبرة الأولى ويحتاج إبرة ثانية لإسقاطه!"
        )

        // Additional searchable atmospheric cabinets & drawers (strictly flush against walls, zero overlap!)
        addFurn("drawer_lounge", 1, FurnitureKind.DRAWER, "درج الاستراحة", 12, 8, 0f, -0.88f, 0f)
        addFurn("cabinet_dining_west", 2, FurnitureKind.CABINET, "خزانة قاعة الطعام الغربية", 1, 5, -0.86f, 0f, halfPi)
        addFurn("cabinet_dining_east", 2, FurnitureKind.CABINET, "خزانة قاعة الطعام الشرقية", 28, 5, 0.86f, 0f, -halfPi)
        addFurn("drawer_kings_hall", 2, FurnitureKind.DRAWER, "درج رواق الملوك", 18, 22, 0f, 0.88f, pi)

        return list
    }

    fun initialWorldItems(): List<WorldItem> {
        fun item(
            uid: String, id: ItemId, floor: Int, tx: Int, tz: Int,
            room: String, revealed: Boolean = true, yaw: Float = 0.4f,
            containerId: String? = null
        ): WorldItem {
            val (wx, wz) = tileCenter(tx, tz)
            return WorldItem(
                uid = uid, itemId = id, floor = floor,
                worldX = wx, worldY = floorBaseY(floor) + 0.045f, worldZ = wz,
                roomNameAr = room, collected = false, revealed = revealed,
                restingYaw = yaw, containerFurnitureId = containerId
            )
        }
        // Carefully balanced distribution: 1 item per room (rarely 2), plus 14 abundant wooden darts across the palace!
        return listOf(
            // Floor 0 — Basement
            item("cell_key", ItemId.CELL_KEY, 0, 4, 22, "الزنزانة الأولى", revealed = false, containerId = "drawer_cell1"),
            item("dart_cell2", ItemId.WOODEN_DART, 0, 2, 11, "الزنزانة الثانية", revealed = false, containerId = "drawer_cell2"),
            item("rusty_key", ItemId.RUSTY_KEY, 0, 12, 22, "غرفة العمال والمعدات", revealed = false, containerId = "drawer_workers"),
            item("flashlight_workers", ItemId.FLASHLIGHT, 0, 17, 21, "غرفة العمال والمعدات", revealed = false, containerId = "cabinet_workers"),
            item("battery_sec", ItemId.BATTERY, 0, 23, 15, "غرف الشخصيات الثانوية", revealed = false, containerId = "drawer_secondary"),
            item("dart_secondary", ItemId.WOODEN_DART, 0, 28, 11, "غرف الشخصيات الثانوية", revealed = false, containerId = "cabinet_secondary"),
            item("mine_key", ItemId.MINE_KEY, 0, 28, 21, "مخزن القبو الحديدي", revealed = false, containerId = "chest_iron_storage"),
            item("minecart_handle", ItemId.MINECART_HANDLE, 0, 3, 9, "ممرات الطابق السفلي", revealed = true, yaw = 0.7f),
            item("blast_charge", ItemId.BLAST_CHARGE, 0, 12, 1, "قرب مدخل المنجم", revealed = false, containerId = "cabinet_mine_supply"),
            item("detonator_trigger", ItemId.DETONATOR_TRIGGER, 0, 19, 2, "غرفة تحكم المنجم", revealed = false, containerId = "cabinet_mine_control"),
            item("dart_lab", ItemId.WOODEN_DART, 0, 28, 7, "معمل العالم المجنون", revealed = false, containerId = "drawer_lab"),
            item("dart_mine", ItemId.WOODEN_DART, 0, 9, 2, "نفق المنجم المظلم", revealed = true, yaw = 1.1f),

            // Floor 1 — Main Floor & Backyard Garden
            item("pliers", ItemId.PLIERS, 1, 1, 19, "مخزن الطابق الرئيسي", revealed = false, containerId = "cabinet_main_storage_1"),
            item("mechanical_handle", ItemId.MECHANICAL_HANDLE, 1, 6, 22, "مخزن الطابق الرئيسي", revealed = false, containerId = "chest_main_storage_2"),
            item("office_key", ItemId.OFFICE_KEY, 1, 28, 18, "المكتب الشرقي", revealed = false, containerId = "drawer_east_office"),
            item("safe_key", ItemId.SAFE_KEY, 1, 1, 10, "المكتبة الغربية الضخمة", revealed = false, containerId = "bookshelf_secret_west"),
            item("dart_west_lib", ItemId.WOODEN_DART, 1, 6, 14, "المكتبة الغربية الضخمة", revealed = true, yaw = 0.3f),
            item("road_key", ItemId.ROAD_KEY, 1, 20, 8, "غرفة الضيوف الشرقية", revealed = false, containerId = "drawer_guest_east"),
            item("dart_guest_west", ItemId.WOODEN_DART, 1, 11, 22, "غرفة الضيوف الغربية", revealed = false, containerId = "drawer_guest_west"),
            item("dart_lounge", ItemId.WOODEN_DART, 1, 11, 9, "جلسة الاستراحة", revealed = true, yaw = 0.9f),
            item("mountain_gate_key", ItemId.MOUNTAIN_GATE_KEY, 1, 28, 21, "خزنة مكتب الإدارة", revealed = false, yaw = 0.2f, containerId = "safe_manager_office"),
            item("mine_control_key", ItemId.MINE_CONTROL_KEY, 1, 28, 21, "خزنة مكتب الإدارة", revealed = false, yaw = 1.4f, containerId = "safe_manager_office"),
            item("battery_lib", ItemId.BATTERY, 1, 28, 14, "المكتبة الشرقية الضخمة", revealed = false, containerId = "cabinet_east_lib"),
            item("dart_east_lib", ItemId.WOODEN_DART, 1, 24, 15, "المكتبة الشرقية الضخمة", revealed = true, yaw = 1.6f),
            item("battery_bath", ItemId.BATTERY, 1, 19, 22, "الحمام", revealed = false, containerId = "cabinet_bathroom"),
            item("dart_garden", ItemId.WOODEN_DART, 1, 25, 4, "الحديقة الخلفية الكبيرة", revealed = true, yaw = 0.5f),

            // Floor 2 — Kings' Floor (الطابق الثالث)
            item("battery_kings", ItemId.BATTERY, 2, 26, 16, "غرفة نوسفراتو", revealed = false, containerId = "cabinet_nosferatu"),
            item("dart_assistant", ItemId.WOODEN_DART, 2, 26, 22, "غرفة مساعد نوسفراتو", revealed = false, containerId = "drawer_assistant"),
            item("dart_kitchen", ItemId.WOODEN_DART, 2, 3, 16, "المطبخ الملكي", revealed = false, containerId = "drawer_kitchen"),
            item("defense_key", ItemId.DEFENSE_KEY, 2, 19, 3, "قاعة الطعام الوسطى", revealed = false, containerId = "cabinet_dining_center"),
            item("dart_dining_west", ItemId.WOODEN_DART, 2, 2, 2, "قاعة الطعام الغربية", revealed = true, yaw = 0.6f),
            item("dart_dining_east", ItemId.WOODEN_DART, 2, 27, 2, "قاعة الطعام الشرقية", revealed = true, yaw = 1.2f),
            item("dart_gallery_sw", ItemId.WOODEN_DART, 2, 7, 19, "رواق الملوك الجنوبي", revealed = true, yaw = 0.4f),
            item("wooden_tranq_gun", ItemId.WOODEN_TRANQ_GUN, 2, 1, 20, "غرفة الدفاع (الخزنة الحمراء)", revealed = false, yaw = 0.0f, containerId = "safe_defense_red")
        )
    }

    fun initialHidingSpots(): List<HidingSpot> {
        fun ward(id: String, floor: Int, name: String, tx: Int, tz: Int, offX: Float, offZ: Float, exitDx: Float, exitDz: Float, yaw: Float): HidingSpot {
            val (cx, cz) = tileCenter(tx, tz)
            return HidingSpot(id, floor, name, cx + offX, cz + offZ, cx + exitDx, cz + exitDz, yaw)
        }
        val pi = PI.toFloat(); val halfPi = pi * 0.5f
        return listOf(
            // Floor 0 — flush against walls, facing INTO rooms
            ward("hide_cell_hall", 0, "خزانة ممر السجن", 9, 22, 0f, 0.80f, 0f, -0.85f, pi),
            ward("hide_workers", 0, "خزانة العمال", 11, 20, -0.80f, 0f, 0.85f, 0f, halfPi),
            ward("hide_secondary", 0, "خزانة غرفة الخدم", 28, 14, 0.80f, 0f, -0.85f, 0f, -halfPi),
            // Floor 1
            ward("hide_west_lib", 1, "خزانة المكتبة الغربية", 6, 8, 0f, -0.80f, 0f, 0.85f, 0f),
            ward("hide_east_lib", 1, "خزانة المكتبة الشرقية", 24, 8, 0f, -0.80f, 0f, 0.85f, 0f),
            ward("hide_guest_west", 1, "خزانة غرفة الضيوف", 9, 21, -0.80f, 0f, 0.85f, 0f, halfPi),
            // Floor 2
            ward("hide_kings_gallery", 2, "خزانة رواق الملوك", 6, 22, 0f, 0.80f, 0f, -0.85f, pi),
            ward("hide_nosferatu", 2, "خزانة غرفة نوسفراتو", 23, 16, 0f, 0.80f, 0f, -0.85f, pi)
        )
    }

    fun initialFloorTraps(): List<NoiseFloorTrap> {
        fun trap(id: String, floor: Int, kind: FloorTrapKind, tx: Int, tz: Int, room: String): NoiseFloorTrap {
            val (cx, cz) = tileCenter(tx, tz)
            return NoiseFloorTrap(id, floor, kind, cx, cz, 1.05f, 0f, room)
        }
        return listOf(
            // Floor 0 — Loose gravel inside Mine (triggers Blind Mine Giant!) + creaky planks & glass in Basement
            trap("trap_mine_1", 0, FloorTrapKind.LOOSE_GRAVEL, 8, 5, "mine_tunnel"),
            trap("trap_mine_2", 0, FloorTrapKind.LOOSE_GRAVEL, 4, 4, "mine_tunnel"),
            trap("trap_mine_3", 0, FloorTrapKind.LOOSE_GRAVEL, 7, 2, "mine_tunnel"),
            trap("trap_base_1", 0, FloorTrapKind.CREAKY_PLANKS, 12, 16, "basement_hall"),
            trap("trap_base_2", 0, FloorTrapKind.BROKEN_GLASS, 9, 17, "basement_hall"),
            trap("trap_base_3", 0, FloorTrapKind.CREAKY_PLANKS, 17, 9, "basement_hall"),
            // Floor 1 — Broken glass & creaky floorboards across Main Hall, Libraries & Garden
            trap("trap_main_1", 1, FloorTrapKind.BROKEN_GLASS, 12, 12, "main_hall"),
            trap("trap_main_2", 1, FloorTrapKind.CREAKY_PLANKS, 19, 17, "main_hall"),
            trap("trap_main_3", 1, FloorTrapKind.CREAKY_PLANKS, 5, 12, "west_library"),
            trap("trap_main_4", 1, FloorTrapKind.BROKEN_GLASS, 24, 12, "east_library"),
            trap("trap_garden_1", 1, FloorTrapKind.LOOSE_GRAVEL, 14, 4, "garden"),
            trap("trap_garden_2", 1, FloorTrapKind.LOOSE_GRAVEL, 21, 5, "garden"),
            // Floor 2 — Kings' Floor creaky floorboards & shattered glass
            trap("trap_kings_1", 2, FloorTrapKind.CREAKY_PLANKS, 14, 10, "kings_promenade"),
            trap("trap_kings_2", 2, FloorTrapKind.BROKEN_GLASS, 19, 10, "kings_promenade"),
            trap("trap_kings_3", 2, FloorTrapKind.CREAKY_PLANKS, 7, 10, "kings_promenade"),
            trap("trap_kings_4", 2, FloorTrapKind.BROKEN_GLASS, 16, 16, "kings_promenade")
        )
    }

    /**
     * All 8 mobile AI characters (plus Bat Swarms below = 9 total entity types) with strictly distinct
     * speeds, hearing radii, vision rules, floor assignments, and behaviors per Alpha 1 spec!
     */
    fun initialEnemies(): List<EnemyEntity> {
        fun spawn(floor: Int, tx: Int, tz: Int) = tileCenter(tx, tz)

        // 1. NOSFERATU — Main villain, hunts across ALL 3 FLOORS via staircases! Starts far away on Floor 2!
        val (nx, nz) = spawn(2, 25, 14)
        val nosferatu = EnemyEntity(
            id = "nosferatu",
            type = EnemyType.NOSFERATU,
            floor = 2, x = nx, z = nz, yaw = PI.toFloat(),
            speedPatrol = 2.55f, speedChase = 3.95f,
            sightRange = 14.5f, hearingRange = 18.5f, minNoiseThreshold = 0.28f,
            catchRadius = 1.05f, canChangeFloors = true, homeFloor = 2,
            waypoints = listOf(
                FloorWaypoint(2, 25, 14), FloorWaypoint(2, 15, 10), FloorWaypoint(2, 14, 5),
                FloorWaypoint(1, 15, 12), FloorWaypoint(1, 11, 17), FloorWaypoint(1, 21, 17),
                FloorWaypoint(0, 15, 16), FloorWaypoint(0, 14, 9), FloorWaypoint(1, 15, 12)
            )
        )

        // 2. OLD ASSISTANT — Independent patrol across Floor 2 & Floor 1
        val (ax, az) = spawn(2, 24, 20)
        val assistant = EnemyEntity(
            id = "old_assistant",
            type = EnemyType.OLD_ASSISTANT,
            floor = 2, x = ax, z = az, yaw = -PI.toFloat() * 0.5f,
            speedPatrol = 2.25f, speedChase = 3.55f,
            sightRange = 12.5f, hearingRange = 15.0f, minNoiseThreshold = 0.30f,
            catchRadius = 1.0f, canChangeFloors = true, homeFloor = 2,
            waypoints = listOf(
                FloorWaypoint(2, 24, 20), FloorWaypoint(2, 14, 21), FloorWaypoint(2, 10, 10),
                FloorWaypoint(1, 18, 17), FloorWaypoint(1, 11, 12), FloorWaypoint(1, 19, 12)
            )
        )

        // 3. MAIN FLOOR SKELETON — Patrols Main Floor corridors & libraries independently
        val (smx, smz) = spawn(1, 11, 12)
        val skeletonMain = EnemyEntity(
            id = "skeleton_main",
            type = EnemyType.SKELETON_MAIN,
            floor = 1, x = smx, z = smz, yaw = 0f,
            speedPatrol = 2.35f, speedChase = 3.60f,
            sightRange = 12.0f, hearingRange = 14.5f, minNoiseThreshold = 0.28f,
            catchRadius = 0.98f, canChangeFloors = false, homeFloor = 1,
            waypoints = listOf(
                FloorWaypoint(1, 11, 12), FloorWaypoint(1, 19, 12), FloorWaypoint(1, 20, 17),
                FloorWaypoint(1, 11, 17), FloorWaypoint(1, 5, 12), FloorWaypoint(1, 11, 12)
            )
        )

        // 4. SECOND FLOOR SKELETON — Patrols Kings' Floor corridors & dining rooms
        val (ssx, ssz) = spawn(2, 11, 10)
        val skeletonSecond = EnemyEntity(
            id = "skeleton_second",
            type = EnemyType.SKELETON_SECOND,
            floor = 2, x = ssx, z = ssz, yaw = PI.toFloat() * 0.5f,
            speedPatrol = 2.15f, speedChase = 3.45f,
            sightRange = 11.5f, hearingRange = 13.5f, minNoiseThreshold = 0.32f,
            catchRadius = 0.96f, canChangeFloors = false, homeFloor = 2,
            waypoints = listOf(
                FloorWaypoint(2, 11, 10), FloorWaypoint(2, 24, 10), FloorWaypoint(2, 25, 6),
                FloorWaypoint(2, 18, 16), FloorWaypoint(2, 5, 20)
            )
        )

        // 5. BACKYARD GARDEN SKELETON — Patrols the exterior Garden on Floor 1
        val (sgx, sgz) = spawn(1, 20, 3)
        val skeletonGarden = EnemyEntity(
            id = "skeleton_garden",
            type = EnemyType.SKELETON_GARDEN,
            floor = 1, x = sgx, z = sgz, yaw = -PI.toFloat() * 0.5f,
            speedPatrol = 2.30f, speedChase = 3.55f,
            sightRange = 13.5f, hearingRange = 14.0f, minNoiseThreshold = 0.28f,
            catchRadius = 0.98f, canChangeFloors = false, homeFloor = 1,
            waypoints = listOf(
                FloorWaypoint(1, 20, 3), FloorWaypoint(1, 8, 3), FloorWaypoint(1, 5, 5),
                FloorWaypoint(1, 14, 2), FloorWaypoint(1, 24, 5)
            )
        )

        // 6. FAT COOK — Strictly stays inside Kitchen & 3 Dining Rooms (Floor 2), WEAK HEARING, prepares food!
        val (fcx, fcz) = spawn(2, 4, 14)
        val fatCook = EnemyEntity(
            id = "fat_cook",
            type = EnemyType.FAT_COOK,
            floor = 2, x = fcx, z = fcz, yaw = -PI.toFloat() * 0.5f, // Facing West toward butcher prep table at (3,14)!
            speedPatrol = 1.70f, speedChase = 2.45f,
            sightRange = 10.5f,
            hearingRange = 5.5f,       // WEAK HEARING per Alpha 1 spec!
            minNoiseThreshold = 0.68f, // Ignores quiet sounds & soft footsteps!
            catchRadius = 1.05f, canChangeFloors = false, homeFloor = 2,
            aiState = EnemyAiState.PATROL,
            waypoints = listOf(
                FloorWaypoint(2, 4, 14), // Kitchen butcher table (chops & preps food!)
                FloorWaypoint(2, 6, 13), // Kitchen exit
                FloorWaypoint(2, 3, 6),  // Dining Room West
                FloorWaypoint(2, 12, 6), // Dining Room Center
                FloorWaypoint(2, 26, 6), // Dining Room East
                FloorWaypoint(2, 12, 10),
                FloorWaypoint(2, 4, 14)
            )
        )

        // 7. OLD MAD SCIENTIST — Lives in Basement Lab (Floor 0); PASSIVE chemical reactions until provoked!
        val (msx, msz) = spawn(0, 25, 4)
        val madScientist = EnemyEntity(
            id = "mad_scientist",
            type = EnemyType.MAD_SCIENTIST,
            floor = 0, x = msx, z = msz, yaw = 0f,
            speedPatrol = 1.55f, speedChase = 3.45f,
            sightRange = 9.5f, hearingRange = 11.0f, minNoiseThreshold = 0.45f,
            catchRadius = 0.98f, canChangeFloors = false,
            requiresProvocation = true, isProvoked = false, homeFloor = 0,
            aiState = EnemyAiState.PASSIVE_WORK,
            waypoints = listOf(
                FloorWaypoint(0, 25, 4), FloorWaypoint(0, 23, 4), FloorWaypoint(0, 26, 6)
            )
        )

        // 8. MINE GIANT — Lives strictly inside the Mine (Floor 0); 100% BLIND, EXTREME HEARING ONLY!
        val (mgx, mgz) = spawn(0, 3, 5)
        val mineGiant = EnemyEntity(
            id = "mine_giant",
            type = EnemyType.MINE_GIANT,
            floor = 0, x = mgx, z = mgz, yaw = PI.toFloat() * 0.5f,
            speedPatrol = 2.05f, speedChase = 3.85f,
            sightRange = 0f,           // 100% BLIND — ZERO vision!
            hearingRange = 28.0f,      // HYPER-SENSITIVE hearing across the entire mine!
            minNoiseThreshold = 0.06f, // Detects even normal walking or soft bumps!
            catchRadius = 1.15f, canChangeFloors = false,
            isBlind = true, homeFloor = 0,
            waypoints = listOf(
                FloorWaypoint(0, 3, 5), FloorWaypoint(0, 9, 4), FloorWaypoint(0, 8, 2),
                FloorWaypoint(0, 2, 2), FloorWaypoint(0, 6, 6)
            )
        )

        return listOf(
            nosferatu,
            assistant,
            skeletonMain,
            skeletonSecond,
            skeletonGarden,
            fatCook,
            madScientist,
            mineGiant
        )
    }

    // 9. BAT SWARMS — Ambush dark corridors, screech to startle player & alert nearby enemies!
    fun initialBatSwarms(): List<BatSwarm> {
        fun swarm(id: String, floor: Int, tx: Int, tz: Int): BatSwarm {
            val (cx, cz) = tileCenter(tx, tz)
            return BatSwarm(id, floor, cx, cz, cx, floorBaseY(floor) + 2.85f, cz)
        }
        return listOf(
            swarm("bats_basement_corr", 0, 14, 9),
            swarm("bats_mine_entry", 0, 9, 4),
            swarm("bats_west_library", 1, 5, 13),
            swarm("bats_garden_west", 1, 7, 3),
            swarm("bats_kings_hall", 2, 18, 10)
        )
    }
}
