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
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * NOSFERATO: LAST DELIVERY — ALPHA 1 (Redesigned 3-Floor Palace Architecture)
 *
 * Strict Floor Size Hierarchy:
 * - Floor 0 (Basement — SMALL): Cell #1, compact 1-tile corridors, Iron Storage, Mine Tunnel + Control,
 *   and the LARGE Mad Scientist's Lab (7x7).
 * - Floor 1 (Main Floor — LARGEST): Grand Main Hall, Grand Library, Sitting Lounge, Manager's Office (Safe),
 *   Main Storage, and the Moonlit Backyard Garden -> Mountain Exit Gate (Ending 1).
 * - Floor 2 (Second / Kings' Floor — MEDIUM: bigger than Basement, smaller than Main Floor):
 *   3 LARGE Grand Dining Rooms (West, Royal Central, East), Royal Kitchen, LARGE Nosferatu's Chamber (7x6),
 *   Small Defense Room (Red Safe + Wooden Tranq Gun), and Blocked Upper Staircase (Alpha 2).
 *
 * All corridors & doorways are realistic (1–2 tiles wide) and 100% obstacle-free for smooth AI & player navigation.
 * Every room is richly furnished with non-overlapping, properly oriented furniture and decor.
 */
object ManorMap {

    const val FLOOR_COUNT = 6
    const val MAP_WIDTH = 30
    const val MAP_HEIGHT = 20
    const val TILE_SIZE = 2.4f
    const val FLOOR_HEIGHT = 4.0f
    const val WALL_HEIGHT = 3.3f
    const val DOOR_HEIGHT = 2.20f
    const val DOOR_LEAF_WIDTH = 1.38f
    const val FENCE_HEIGHT = 2.45f

    const val FLOOR_BASEMENT = 0
    const val FLOOR_MAIN = 1
    const val FLOOR_KINGS = 2
    const val FLOOR_THIRD = 3
    const val FLOOR_YELLOW_MAZE = 4
    const val FLOOR_DARK_FOREST = 5

    const val PLAYER_SPAWN_FLOOR = 0
    val PLAYER_SPAWN_TILE = 5 to 14 // Prison Cell #1

    // Ending 2 — Mine Tunnel key coordinates
    val MINE_WALL_TILE = 2 to 1
    val MINE_EXIT_TILE = 2 to 0
    val MINECART_TILE = 3 to 4

    // Ending 1 — Backyard Garden Mountain Exit Gate
    val MOUNTAIN_GATE_TILE = 11 to 0
    val MOUNTAIN_MECHANISM_POS: Pair<Float, Float> by lazy {
        val (gx, gz) = tileCenter(10, 1)
        gx + 0.15f to gz - 0.55f
    }
    val MOUNTAIN_ROAD_LOCK_POS: Pair<Float, Float> by lazy {
        val (gx, gz) = tileCenter(12, 1)
        gx - 0.15f to gz - 0.55f
    }
    val MINECART_POS: Pair<Float, Float> by lazy { tileCenter(MINECART_TILE.first, MINECART_TILE.second) }
    val MINE_STONE_WALL_POS: Pair<Float, Float> by lazy { tileCenter(MINE_WALL_TILE.first, MINE_WALL_TILE.second) }

    // Alpha 2 — Ending 3 (Genie Quest), Yellow Maze, and Part 2 Dark Forest Anchors
    val RECORD_PLAYER_TILE = 11 to 16
    val LANTERN_TABLE_TILE = 13 to 17
    val GENIE_NPC_TILE = 14 to 17
    val GENIE_ESCAPE_DOOR_TILE = 13 to 19
    val MAZE_PORTAL_BASEMENT_TILE = 19 to 17
    val MAZE_SPAWN_TILE = 2 to 16
    val MAZE_RETURN_DOOR_TILE = 2 to 17
    val FOREST_SPAWN_TILE = 14 to 17
    val FOREST_KNIFE_TILE = 14 to 14
    val FOREST_EXIT_TILE = 14 to 1

    // Floor 1 Staircase A Intentional Drop Point (single safe gap in east stair railing!)
    val STAIR_A_DROP_X_MIN = 11.75f * TILE_SIZE
    val STAIR_A_DROP_X_MAX = 12.25f * TILE_SIZE
    val STAIR_A_DROP_Z_MIN = 11.18f * TILE_SIZE
    val STAIR_A_DROP_Z_MAX = 11.82f * TILE_SIZE

    // Workstations & Showcase anchors (single source of truth for Renderer, AI & Tests!)
    val LAB_BENCH_1_TILE = 16 to 4
    val LAB_BENCH_2_TILE = 19 to 6
    val KITCHEN_TABLE_TILE = 3 to 11
    val ALPHA2_BLOCKED_TILE = 10 to 10 // Now Staircase C UP to Floor 3 in Alpha 2!
    val BETA_DOOR_1_TILE = 7 to 6
    val BETA_DOOR_2_TILE = 16 to 6
    val LOBBY_CENTER_TILE = 11 to 7

    /**
     * Tile Legend:
     * '#' = Solid stone/palace wall
     * 'Y' = Yellow Maze solid wall (Floor 4)
     * '.' = Basement stone floor
     * ',' = Palace hardwood / carpet floor
     * 'k' = Kitchen vintage tile
     * 'l' = Mad Scientist Lab tile
     * 'm' = Dark Mine Tunnel rock floor
     * 'g' = Backyard Garden grass / outdoor Mine canyon exit
     * 'y' = Yellow Lamp Maze floor (Floor 4)
     * 'f' = Dark Forest mossy ground (Floor 5 - Part 2)
     * 'c' = Secret crouch-only wall crawlhole (walkable ONLY when crouching, ALWAYS blocked for enemies!)
     * 'F' = Iron perimeter fence / dense forest wall (impassable)
     * 'D' = Palace / Iron / Portal / Beta Door
     * 'G' = Mountain Exit Iron Gate (Ending 1)
     * 'W' = Mine Outer Stone Wall (breached with Blast Charge + Detonator for Ending 2)
     * 'U' = Walkable Staircase UP (Stair A Floor 0->1, Stair B Floor 1->2, Stair C Floor 2->3)
     * 'V' = Walkable Staircase DOWN cutout (Stair A Floor 1->0, Stair B Floor 2->1, Stair C Floor 3->2)
     */

    // --- FLOOR 0: BASEMENT (Alpha 1 preserved + NEW Lower Genie Corridor rows 15..19!) ---
    private val FLOOR_0_GRID: Array<String> = arrayOf(
        "##g###########################", // 00: Mine Canyon Exit (2,0)
        "##W###########################", // 01: Outer Stone Wall (2,1)
        "#mm#####...###################", // 02: Mine Inner (1..2) | Mine Control (8..10)
        "#mm#mmm#...###lllllll#########", // 03: Mine Cavern (4..6) | Control | LARGE Mad Scientist Lab (14..20, 3..9)
        "#mmmmmm##D####lllllll#########", // 04: Minecart at (3,4) | Control Door (9,4) | Lab
        "####mmmD.....#lllllll#########", // 05: Mine Gate (7,5) | North Basement Hall (8..12) | Lab
        "####mmm#.###.#lllllll#########", // 06: Mine Cavern | West Hall (8) | East Lab Branch (12) | Lab
        "########.###.Dlllllll#########", // 07: West Hall (8) | Lab Door (13,7) | Lab
        "########.#####lllllll#########", // 08: West Hall (8) | Lab
        "########.#####lllllll#########", // 09: West Hall (8) | Lab (ends z=9)
        "########.#UU##################", // 10: West Hall (8) | Stair A UP (10..11, 10..12)
        "########.#UU##################", // 11: West Hall (8) | Stair A UP
        "########.#UU##################", // 12: West Hall (8) | Stair A UP
        "####...#....##....############", // 13: Cell #1 (4..6, 13..15) | Stair A Landing (8..11) | Iron Storage (14..17, 13..15)
        "####...D.....D....############", // 14: Cell #1 Door (7,14) | South Hall (8..12) | Iron Storage Door (13,14)
        "####...###D###....############", // 15: Lower Corridor Locked Door (10,15)
        "########...........###########", // 16: New Lower Genie Corridor & Ritual Chamber (8..18, 16..18)
        "########...........D##########", // 17: Lantern Table (13,17) | Genie (14,17) | Yellow Maze Portal (19,17)
        "########...........###########", // 18: Lower Genie Chamber
        "#############D################"  // 19: Third Escape Door (13,19) right beside Genie!
    )

    // --- FLOOR 1: MAIN FLOOR + EXPANDED BACKYARD GARDEN & STATUE GROVE (tx 1..28!) ---
    private val FLOOR_1_GRID: Array<String> = arrayOf(
        "FFFFFFFFFFFGFFFFFFFFFFFFFFFFFF", // 00: Mountain Exit Gate (11,0)
        "FggggggggggggggggggggggggggggF", // 01: Expanded Moonlit Backyard Garden (1..28, 1..4)
        "FggggggggggggggggggggggggggggF", // 02
        "FggggggggggggggggggggggggggggF", // 03
        "FggggggggggggggggggggggggggggF", // 04
        "###########D############gggggF", // 05: Garden Service Door (11,5) | East Statue Grove Wing (24..28, 5..9)
        "#,,,,,,#,,,,,,,#,,,,,,,#gggggF", // 06: Grand Library (1..6) | Grand Main Hall (8..14) | Lounge (16..22) | Statue Grove
        "#,,,,,,#,,,,,,,#,,,,,,,#gggggF", // 07
        "#,,,,,,#,,,,,,,D,,,,,,,#gggggF", // 08: Sitting Lounge Door (15,8)
        "#,,,,,,D,,,,,,,#,,,,,,,#gggggF", // 09: Grand Library Door (7,9) | Stair A North Entry (10..11, 9)
        "#,,,,,,#,,VV,,,#,,,,,,,#FFFFF#", // 10: Stair A Overlook (9 & 12 open with safety railing + drop gap at 12,11!)
        "#,,,,,,#,,VV,,,#,,,,,,,#######", // 11: Intentional Drop Point at east stair edge (12,11)
        "#,,,,,,#,,VV,,,###############", // 12: South Stair A Safety Railing along z=13 edge
        "########,,,,,,,#,,,,,,,#######", // 13: Central Main Hall Landing (8..14, 13) | Manager's Office (16..22, 13..18)
        "#,,,,,,#,#UU#,,#,,,,,,,#######", // 14: Main Storage (1..6, 14..18) | Stair B UP (10..11, 14..16)
        "#,,,,,,#,#UU#,,D,,,,,,,#######", // 15: Manager's Office Door (15,15)
        "#,,,,,,D,#UU#,,#,,,,,,,#######", // 16: Main Storage Door (7,16)
        "#,,,,,,#,####,,#,,,,,,,#######", // 17: Solid block under Stair B top landing
        "#,,,,,,#,,,,,,,#,,,,,,,#######", // 18: South Main Foyer (8..14, 18)
        "##############################"  // 19
    )

    // --- FLOOR 2: SECOND / KINGS' FLOOR (Stair C UP to Floor 3 + 2 Secret Crouch-Only Crawlholes!) ---
    private val FLOOR_2_GRID: Array<String> = arrayOf(
        "##############################", // 00
        "##############################", // 01
        "##,,,,,#,,,,,,,#,,,,,#########", // 02: LARGE West Dining (2..6) | Royal Dining (8..14) | East Dining (16..20)
        "##,,,,,c,,,,,,,#,,,,,#########", // 03: SECRET CROUCH-ONLY CRAWLHOLE (7,3) in Dining Room wall!
        "##,,,,,#,,,,,,,#,,,,,#########", // 04
        "##,,,,,#,,,,,,,#,,,,,#########", // 05
        "####D######D######D###########", // 06: 3 Dining Doors: (4,6), (11,6), (18,6)
        "##,,,,,,,,,,,,,,,,,,,#########", // 07: Kings' Promenade (2..20, 7)
        "####D###,,,,,,####D###########", // 08: Kitchen Door (4,8) | Stair C North Approach (8..13) | Nosferatu Door (18,8)
        "##kkkkk#,,,,,,#,,,,,,,########", // 09: Royal Kitchen (2..6, 9..12) | Stair C Landing | Nosferatu Chamber (15..21, 9..14)
        "##kkkkkc,#UU#,#,,,,,,,########", // 10: SECRET CROUCH-ONLY CRAWLHOLE (7,10) | Stair C UP to Floor 3 (10..11, 10..12)!
        "##kkkkk#,#UU#,#,,,,,,,########", // 11: Stair C UP
        "##kkkkk#,#UU#,#,,,,,,,########", // 12: Stair C UP
        "########,####,#,,,,,,,########", // 13: Solid divider between Stair C and Stair B
        "###,,,,#,#VV#,#,,,,,,,########", // 14: Defense Room (3..6, 14..16) | Stair B DOWN (10..11, 14..16)
        "###,,,,#,#VV#,################", // 15
        "###,,,,D,#VV#,################", // 16: Defense Room Door (7,16)
        "########,,,,,,################", // 17: Stair B South Landing (8..13, 17)
        "##############################", // 18
        "##############################"  // 19
    )

    // --- FLOOR 3: LARGE THIRD FLOOR (Alpha 2 Music Hall + Record Player + Beta Locked Wings!) ---
    private val FLOOR_3_GRID: Array<String> = arrayOf(
        "##############################", // 00
        "##############################", // 01
        "########,,,,,,,,##############", // 02: North Grand Balcony (8..15, 2..9) — Disc #4 Painting at (11,2)
        "##,,,,,#,,,,,,,,#,,,,,########", // 03: West Beta Wing (2..6) | North Gallery | East Beta Wing (17..21)
        "##,,,,,#,,,,,,,,#,,,,,########", // 04
        "##,,,,,#,,,,,,,,#,,,,,########", // 05
        "##,,,,,D,,,,,,,,D,,,,,########", // 06: BETA_DOOR_1 (7,6) & BETA_DOOR_2 (16,6) -> "قادمة في إصدارات البيتا"
        "##,,,,,#,,,,,,,,#,,,,,########", // 07
        "##,,,,,#,,,,,,,,#,,,,,########", // 08
        "##,,,,,#,,,,,,,,#,,,,,########", // 09
        "########,,VV,,,,##############", // 10: Stair C DOWN (10..11, 10..12) + side galleries (8..9, 12..15)
        "########,,VV,,,,##############", // 11
        "########,,VV,,,,##############", // 12
        "#######,,,,,,,,,,#############", // 13: Grand Third Floor Music Hall (7..16, 13..17)
        "#######,,,,,,,,,,#############", // 14
        "#######,,,,,,,,,,#############", // 15
        "#######,,,,,,,,,,#############", // 16: Record / Song Player at (11,16) + 4 Colored Clue Plaques!
        "#######,,,,,,,,,,#############", // 17
        "##############################", // 18
        "##############################"  // 19
    )

    // --- FLOOR 4: YELLOW LAMP MAZE (8 Small Lamps + Giant Spider!) ---
    private val FLOOR_4_GRID: Array<String> = arrayOf(
        "YYYYYYYYYYYYYYYYYYYYYYYYYYYYYY", // 00
        "YyyyyyyYyyyyyYyyyyyyyyyYyyyyyY", // 01
        "YyYYYYyYyyyYyYyyyYYYYYyYyyyYyY", // 02
        "YyyyyyyYyyyYyyyyyyyyyyyYyyyYyY", // 03
        "YYYYyYYYyyyYYYYYyyyYYYYYyyyYyY", // 04
        "YyyyyyyyyyyyyyyYyyyyyyyyyyyYyY", // 05
        "YyYYYYYYyYYYYYyYyyYYYYYYyYYY#Y", // 06
        "YyyyyyyYyYyyyYyYyyYyyyyyYyyyyY", // 07
        "YyYYYYyYyYyyyYyyyyYyYYYyYyYYyY", // 08
        "YyyyyyYyyyyyyYYYYyYyyyYyYyyyyY", // 09
        "YYYYyYYyYYYYyYyyyyYyYYyYYyYYYY", // 10
        "YyyyyyyyyyyYyYyyyyYyyyyyyyyyyY", // 11
        "YyYYYYYYYYyYyYYYYYYyYYYYYYYYyY", // 12
        "YyyyyyyyyyyYyyyyyyyyYyyyyyyyyY", // 13
        "YyYYYYyYYYYYYYYyYYYYYyYYYYYyYY", // 14
        "YyyyyyYyyyyyyyyYyyyyyyYyyyyyyY", // 15
        "YyyyyyYyyyYYYYyYyyyyyyYyyyyyyY", // 16: Maze Spawn (2,16)
        "YYDyyyyyyyyyyyyyyyyyyyyyyyyyyY", // 17: Maze Return Portal (2,17)
        "YYYYYYYYYYYYYYYYYYYYYYYYYYYYYY", // 18
        "YYYYYYYYYYYYYYYYYYYYYYYYYYYYYY"  // 19
    )

    // --- FLOOR 5: PART 2 — THE DARK FOREST (Flying Green Nosferatu Ghosts + Knife + Exit!) ---
    private val FLOOR_5_GRID: Array<String> = arrayOf(
        "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFF", // 00
        "FFFFFFFFFFFFFFDFFFFFFFFFFFFFFF", // 01: Forest Sanctuary Exit Gate (14,1)
        "FffffffffffffffffffffffffffffF", // 02: Open Dark Forest (1..28, 2..17)
        "FffffffffffffffffffffffffffffF", // 03
        "FffffffffffffffffffffffffffffF", // 04
        "FffffffffffffffffffffffffffffF", // 05
        "FffffffffffffffffffffffffffffF", // 06
        "FffffffffffffffffffffffffffffF", // 07
        "FffffffffffffffffffffffffffffF", // 08
        "FffffffffffffffffffffffffffffF", // 09
        "FffffffffffffffffffffffffffffF", // 10
        "FffffffffffffffffffffffffffffF", // 11
        "FffffffffffffffffffffffffffffF", // 12
        "FffffffffffffffffffffffffffffF", // 13
        "FffffffffffffffffffffffffffffF", // 14: Forest Knife on ground at (14,14)
        "FffffffffffffffffffffffffffffF", // 15
        "FffffffffffffffffffffffffffffF", // 16
        "FffffffffffffffffffffffffffffF", // 17: Part 2 Spawn at (14,17)
        "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFF", // 18
        "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFF"  // 19
    )

    val GRIDS: Array<Array<String>> = arrayOf(
        FLOOR_0_GRID, FLOOR_1_GRID, FLOOR_2_GRID,
        FLOOR_3_GRID, FLOOR_4_GRID, FLOOR_5_GRID
    )

    data class StaticCollider(val floor: Int, val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)
    data class DiningTableSpec(val floor: Int, val cx: Float, val cz: Float, val width: Float, val length: Float, val isCenterRoyal: Boolean)
    data class BookshelfSpec(val floor: Int, val x: Float, val z: Float, val sx: Float, val sz: Float)
    data class ChandelierSpec(val floor: Int, val x: Float, val z: Float, val radius: Float)
    data class TorchLight(
        val floor: Int, val x: Float, val y: Float, val z: Float,
        val r: Float, val g: Float, val b: Float, val range: Float,
        val wallDx: Float = 0f, val wallDz: Float = 0f
    )

    fun floorBaseY(floor: Int): Float = floor * FLOOR_HEIGHT

    fun tileAt(floor: Int, tx: Int, tz: Int): Char {
        if (floor !in 0 until FLOOR_COUNT || tx !in 0 until MAP_WIDTH || tz !in 0 until MAP_HEIGHT) return '#'
        return GRIDS[floor][tz][tx]
    }

    fun tileCenter(tx: Int, tz: Int): Pair<Float, Float> =
        ((tx + 0.5f) * TILE_SIZE) to ((tz + 0.5f) * TILE_SIZE)

    const val SUB_GRID_SCALE = 2
    const val SUB_CELL_SIZE = TILE_SIZE / SUB_GRID_SCALE
    const val SUB_WIDTH = MAP_WIDTH * SUB_GRID_SCALE
    const val SUB_HEIGHT = MAP_HEIGHT * SUB_GRID_SCALE

    fun worldToTile(wx: Float, wz: Float): Pair<Int, Int> =
        (wx / TILE_SIZE).toInt() to (wz / TILE_SIZE).toInt()

    fun worldToSubCell(wx: Float, wz: Float): Pair<Int, Int> =
        (wx / SUB_CELL_SIZE).toInt().coerceIn(0, SUB_WIDTH - 1) to
            (wz / SUB_CELL_SIZE).toInt().coerceIn(0, SUB_HEIGHT - 1)

    fun subCellCenter(sx: Int, sz: Int): Pair<Float, Float> =
        ((sx + 0.5f) * SUB_CELL_SIZE) to ((sz + 0.5f) * SUB_CELL_SIZE)

    /** Count of walkable tiles on a floor (used for architectural verification & tests). */
    fun walkableTileCount(floor: Int, includeGarden: Boolean = true): Int {
        var count = 0
        for (tz in 0 until MAP_HEIGHT) {
            for (tx in 0 until MAP_WIDTH) {
                val ch = tileAt(floor, tx, tz)
                if (ch == '#' || ch == 'F' || ch == 'X' || ch == 'W') continue
                if (!includeGarden && floor == 1 && (ch == 'g' || ch == 'G')) continue
                count++
            }
        }
        return count
    }

    fun isStairATile(tx: Int, tz: Int): Boolean = tx in 10..11 && tz in 10..12
    fun isStairBTile(tx: Int, tz: Int): Boolean = tx in 10..11 && tz in 14..16
    fun isStairCTile(tx: Int, tz: Int): Boolean = tx in 10..11 && tz in 10..12

    fun isStairDropPoint(floor: Int, wx: Float, wz: Float): Boolean =
        floor == 1 && wx in STAIR_A_DROP_X_MIN..STAIR_A_DROP_X_MAX && wz in STAIR_A_DROP_Z_MIN..STAIR_A_DROP_Z_MAX

    /** Single-source-of-truth cross-floor staircase transition links for AI Pathfinder & tests. */
    fun stairTransitionsFrom(floor: Int, tx: Int, tz: Int): List<FloorWaypoint> {
        if (tx !in 10..11) return emptyList()
        return buildList {
            if (floor == 0 && tz == 10) add(FloorWaypoint(1, tx, 9))
            if (floor == 1 && tz == 12) add(FloorWaypoint(0, tx, 13))
            if (floor == 1 && tz == 16) add(FloorWaypoint(2, tx, 17))
            if (floor == 2 && tz == 14) add(FloorWaypoint(1, tx, 13))
            if (floor == 2 && tz == 12) add(FloorWaypoint(3, tx, 13))
            if (floor == 3 && tz == 10) add(FloorWaypoint(2, tx, 9))
        }
    }

    fun isMountainEscapeZone(floor: Int, tx: Int, tz: Int): Boolean =
        floor == 1 && tz <= 0 && tx in 10..12

    fun isMineEscapeZone(floor: Int, tx: Int, tz: Int): Boolean =
        floor == 0 && tz <= 0 && tx in 1..3

    fun isGenieEscapeZone(floor: Int, tx: Int, tz: Int): Boolean =
        floor == 0 && tz >= 19 && tx in 12..14

    fun isForestEscapeZone(floor: Int, tx: Int, tz: Int): Boolean =
        floor == FLOOR_DARK_FOREST && tz <= 1 && tx in 13..15

    /** Smooth real 3D ground elevation across floors & real walkable staircases (Stair A, B, C). */
    fun groundElevationAt(floor: Int, wx: Float, wz: Float): Float {
        val (tx, tz) = worldToTile(wx, wz)
        if ((floor == 0 || floor == 1) && isStairATile(tx, tz)) {
            val t = ((13f * TILE_SIZE - wz) / (3f * TILE_SIZE)).coerceIn(0f, 1f)
            return t * FLOOR_HEIGHT
        }
        if ((floor == 1 || floor == 2) && isStairBTile(tx, tz)) {
            val t = ((wz - 14f * TILE_SIZE) / (3f * TILE_SIZE)).coerceIn(0f, 1f)
            return FLOOR_HEIGHT + t * FLOOR_HEIGHT
        }
        if ((floor == 2 || floor == 3) && isStairCTile(tx, tz)) {
            val t = ((wz - 10f * TILE_SIZE) / (3f * TILE_SIZE)).coerceIn(0f, 1f)
            return 2f * FLOOR_HEIGHT + t * FLOOR_HEIGHT
        }
        return floorBaseY(floor)
    }

    /** Surface elevation for dropped/thrown items so they rest cleanly on tables/benches/floor without clipping! */
    fun surfaceElevationAt(floor: Int, wx: Float, wz: Float): Float {
        val base = groundElevationAt(floor, wx, wz)
        for (dt in DINING_TABLES) {
            if (dt.floor == floor &&
                wx in (dt.cx - dt.width * 0.50f)..(dt.cx + dt.width * 0.50f) &&
                wz in (dt.cz - dt.length * 0.50f)..(dt.cz + dt.length * 0.50f)
            ) {
                return floorBaseY(floor) + 0.86f
            }
        }
        if (floor == 0) {
            val (lx1, lz1) = tileCenter(LAB_BENCH_1_TILE.first, LAB_BENCH_1_TILE.second)
            if (wx in (lx1 - 1.0f)..(lx1 + 1.0f) && wz in (lz1 - 0.48f)..(lz1 + 0.48f)) return floorBaseY(0) + 0.90f
            val (lx2, lz2) = tileCenter(LAB_BENCH_2_TILE.first, LAB_BENCH_2_TILE.second)
            if (wx in (lx2 - 0.82f)..(lx2 + 0.82f) && wz in (lz2 - 0.45f)..(lz2 + 0.45f)) return floorBaseY(0) + 0.90f
        }
        if (floor == 2) {
            val (kx, kz) = tileCenter(KITCHEN_TABLE_TILE.first, KITCHEN_TABLE_TILE.second)
            if (wx in (kx - 0.50f)..(kx + 0.50f) && wz in (kz - 0.86f)..(kz + 0.86f)) return floorBaseY(2) + 0.88f
        }
        for (dp in DECOR_PROPS) {
            if (dp.floor == floor && (dp.kind == DecorKind.SIDE_TABLE || dp.kind == DecorKind.STUDY_DESK)) {
                val r = if (dp.kind == DecorKind.STUDY_DESK) 0.50f else 0.34f
                if (wx in (dp.x - r)..(dp.x + r) && wz in (dp.z - r)..(dp.z + r)) {
                    return floorBaseY(floor) + if (dp.kind == DecorKind.STUDY_DESK) 0.80f else 0.68f
                }
            }
        }
        return base + 0.04f
    }

    /** Exact tray-anchored world position for an item resting inside a drawer/cabinet/safe/chest/painting. */
    fun containerItemWorldPos(furn: InteractiveFurniture, slotIndex: Int = 0): Triple<Float, Float, Float> {
        val fwdX = sin(furn.facingYaw)
        val fwdZ = cos(furn.facingYaw)
        val rightX = cos(furn.facingYaw)
        val rightZ = -sin(furn.facingYaw)
        val lateral = if (slotIndex == 0) 0f else if (slotIndex % 2 == 1) 0.16f else -0.16f
        val baseY = floorBaseY(furn.floor)
        return when (furn.kind) {
            FurnitureKind.DRAWER -> {
                // Moves smoothly INSIDE the sliding drawer tray — never floats above or clips through walls!
                val pull = 0.06f + furn.openProgress * 0.38f
                Triple(
                    furn.worldX + fwdX * pull + rightX * lateral,
                    baseY + 0.66f,
                    furn.worldZ + fwdZ * pull + rightZ * lateral
                )
            }
            FurnitureKind.CABINET, FurnitureKind.BOOKSHELF_SECRET -> {
                val pull = 0.08f + furn.openProgress * 0.24f
                Triple(
                    furn.worldX + fwdX * pull + rightX * lateral,
                    baseY + 0.72f,
                    furn.worldZ + fwdZ * pull + rightZ * lateral
                )
            }
            FurnitureKind.SAFE, FurnitureKind.RED_SAFE, FurnitureKind.LAB_SAFE -> {
                val pull = 0.06f + furn.openProgress * 0.22f
                Triple(
                    furn.worldX + fwdX * pull + rightX * lateral,
                    baseY + 0.44f,
                    furn.worldZ + fwdZ * pull + rightZ * lateral
                )
            }
            FurnitureKind.CHEST -> {
                Triple(
                    furn.worldX + fwdX * 0.06f + rightX * lateral,
                    baseY + 0.46f + furn.openProgress * 0.08f,
                    furn.worldZ + fwdZ * 0.06f + rightZ * lateral
                )
            }
            FurnitureKind.CLUE_PAINTING -> {
                // Hidden neatly behind painting frame; steps forward cleanly once painting is slid aside!
                Triple(
                    furn.worldX + fwdX * (0.14f + furn.openProgress * 0.12f),
                    baseY + 1.48f,
                    furn.worldZ + fwdZ * (0.14f + furn.openProgress * 0.12f)
                )
            }
            else -> Triple(furn.worldX + fwdX * 0.25f, baseY + 0.72f, furn.worldZ + fwdZ * 0.25f)
        }
    }

    /** True if two floor indices and positions lie in/near the same connecting staircase corridor (A, B, or C). */
    fun isInSharedStairZone(f1: Int, x1: Float, z1: Float, f2: Int, x2: Float, z2: Float): Boolean {
        val lo = min(f1, f2)
        val hi = max(f1, f2)
        if (hi - lo != 1) return false
        val minX = 9.0f * TILE_SIZE
        val maxX = 13.0f * TILE_SIZE
        if (x1 !in minX..maxX || x2 !in minX..maxX) return false
        return when (lo) {
            0 -> z1 in (8.5f * TILE_SIZE)..(13.8f * TILE_SIZE) && z2 in (8.5f * TILE_SIZE)..(13.8f * TILE_SIZE)
            1 -> z1 in (12.6f * TILE_SIZE)..(18.0f * TILE_SIZE) && z2 in (12.6f * TILE_SIZE)..(18.0f * TILE_SIZE)
            2 -> z1 in (8.5f * TILE_SIZE)..(13.8f * TILE_SIZE) && z2 in (8.5f * TILE_SIZE)..(13.8f * TILE_SIZE)
            else -> false
        }
    }

    /** Exact half-extents (hx, hz) for solid decorative props taking rotation yaw into account. */
    fun decorHalfExtents(kind: DecorKind, yaw: Float, fallbackRadius: Float): Pair<Float, Float> {
        val (baseHx, baseHz) = when (kind) {
            DecorKind.ROYAL_BED -> 0.72f to 0.94f
            DecorKind.VELVET_SOFA -> 0.76f to 0.36f
            DecorKind.STUDY_DESK -> 0.68f to 0.36f
            DecorKind.KITCHEN_STOVE -> 0.64f to 0.36f
            DecorKind.PRISON_COT -> 0.44f to 0.78f
            DecorKind.ARMCHAIR -> 0.38f to 0.38f
            DecorKind.GRANDFATHER_CLOCK -> 0.36f to 0.28f
            DecorKind.SIDE_TABLE -> 0.34f to 0.34f
            DecorKind.WOOD_CRATE -> 0.42f to 0.42f
            DecorKind.WINE_BARREL -> 0.34f to 0.34f
            DecorKind.FLOOR_CANDELABRA -> 0.28f to 0.28f
            DecorKind.GOTHIC_PILLAR -> 0.34f to 0.34f
            else -> fallbackRadius to fallbackRadius
        }
        val swap = kotlin.math.abs(sin(yaw)) > 0.7f
        return if (swap) (baseHz to baseHx) else (baseHx to baseHz)
    }

    /** Automatically resolves floor handoff when walking across Staircase A, B, or C. */
    fun resolveFloorTransition(currentFloor: Int, wx: Float, wz: Float): Int {
        val (tx, tz) = worldToTile(wx, wz)
        if (currentFloor == 0 && isStairATile(tx, tz) && wz < 10.45f * TILE_SIZE) return 1
        if (currentFloor == 1 && isStairATile(tx, tz) && wz > 12.25f * TILE_SIZE) return 0
        if (currentFloor == 1 && isStairBTile(tx, tz) && wz > 16.55f * TILE_SIZE) return 2
        if (currentFloor == 2 && isStairBTile(tx, tz) && wz < 14.45f * TILE_SIZE) return 1
        if (currentFloor == 2 && isStairCTile(tx, tz) && wz > 12.55f * TILE_SIZE) return 3
        if (currentFloor == 3 && isStairCTile(tx, tz) && wz < 10.45f * TILE_SIZE) return 2
        return currentFloor
    }

    fun isInMineZone(floor: Int, wx: Float, wz: Float): Boolean {
        if (floor != 0) return false
        val (tx, tz) = worldToTile(wx, wz)
        return tx in 1..6 && tz in 0..6
    }

    fun isInMineTile(floor: Int, tx: Int, tz: Int): Boolean =
        floor == 0 && tx in 1..6 && tz in 0..6

    fun isSolidStaticTile(ch: Char): Boolean =
        ch == '#' || ch == 'F' || ch == 'R' || ch == 'X' || ch == 'Y'

    fun isCrouchOnlyTile(ch: Char): Boolean = ch == 'c'

    fun isInLabZone(floor: Int, wx: Float, wz: Float): Boolean {
        if (floor != 0) return false
        val (tx, tz) = worldToTile(wx, wz)
        return tx in 14..20 && tz in 3..9
    }

    fun isInGardenZone(floor: Int, wx: Float, wz: Float): Boolean {
        if (floor != 1) return false
        val (tx, tz) = worldToTile(wx, wz)
        return tz <= 4 || (tx >= 24 && tz <= 9)
    }

    /** Strict Fat Cook patrol territory: ONLY Royal Kitchen + Kings' Promenade access + the 3 Large Dining Rooms! */
    fun isInCookZone(floor: Int, tx: Int, tz: Int): Boolean {
        if (floor != 2) return false
        return (tz in 2..7 && tx in 2..20) || (tx in 2..6 && tz in 8..12)
    }

    fun roomKeyAt(floor: Int, wx: Float, wz: Float): String {
        val (tx, tz) = worldToTile(wx, wz)
        return when (floor) {
            0 -> when {
                tx in 1..6 && tz in 0..6 -> "mine_tunnel"
                tx in 8..10 && tz in 2..3 -> "mine_control"
                tx in 14..20 && tz in 3..9 -> "scientist_lab"
                tx in 4..6 && tz in 13..15 -> "cell_1"
                tx in 14..17 && tz in 13..15 -> "iron_storage"
                tz >= 16 -> "lower_genie_corridor"
                isStairATile(tx, tz) -> "stairs_main"
                else -> "basement_hall"
            }
            1 -> when {
                tx >= 24 && tz <= 9 -> "garden_statues"
                tz <= 4 -> "garden"
                tx in 1..6 && tz in 6..12 -> "west_library"
                tx in 1..6 && tz in 14..18 -> "main_storage"
                tx in 16..22 && tz in 6..11 -> "lounge"
                tx in 16..22 && tz in 13..18 -> "manager_office"
                isStairBTile(tx, tz) -> "stairs_kings"
                isStairATile(tx, tz) -> "stairs_main"
                else -> "main_hall"
            }
            2 -> when {
                tx in 2..6 && tz in 2..5 -> "dining_west"
                tx in 8..14 && tz in 2..5 -> "dining_center"
                tx in 16..20 && tz in 2..5 -> "dining_east"
                tx in 2..6 && tz in 9..12 -> "royal_kitchen"
                tx in 15..21 && tz in 9..14 -> "nosferatu_room"
                tx in 3..6 && tz in 14..16 -> "defense_room"
                isStairCTile(tx, tz) -> "alpha2_stairs"
                isStairBTile(tx, tz) -> "stairs_kings"
                else -> "kings_hall"
            }
            3 -> "third_floor_hall"
            4 -> "yellow_maze"
            else -> "dark_forest"
        }
    }

    fun roomNameAt(floor: Int, wx: Float, wz: Float): String =
        com.example.game.i18n.GameWorldLocalization.roomName(
            com.example.game.model.GameLanguage.AR,
            roomKeyAt(floor, wx, wz)
        )

    // --- FLOOR 2: 3 LARGE BANQUET TABLES (ample 2.6m+ navigable aisles around every table!) ---
    val DINING_TABLES: List<DiningTableSpec> by lazy {
        listOf(
            DiningTableSpec(2, 4.5f * TILE_SIZE, 4.0f * TILE_SIZE, 1.40f, 3.80f, false),
            DiningTableSpec(2, 11.5f * TILE_SIZE, 4.0f * TILE_SIZE, 1.72f, 4.10f, true),
            DiningTableSpec(2, 18.5f * TILE_SIZE, 4.0f * TILE_SIZE, 1.40f, 3.80f, false)
        )
    }

    // --- FLOOR 1: GRAND LIBRARY MAHOGANY BOOKSHELVES (clean wide aisles!) ---
    val LIBRARY_SHELVES: List<BookshelfSpec> by lazy {
        listOf(
            BookshelfSpec(1, 2.5f * TILE_SIZE, 7.6f * TILE_SIZE, 0.56f, 2.60f),
            BookshelfSpec(1, 4.5f * TILE_SIZE, 7.6f * TILE_SIZE, 0.56f, 2.60f),
            BookshelfSpec(1, 2.5f * TILE_SIZE, 10.9f * TILE_SIZE, 0.56f, 2.60f)
        )
    }

    // --- RICH, NON-OVERLAPPING PALACE FURNITURE & DECOR (ZERO corridor obstructions!) ---
    val DECOR_PROPS: List<DecorProp> by lazy {
        val list = mutableListOf<DecorProp>()
        val pi = PI.toFloat()
        val halfPi = pi * 0.5f

        fun addProp(id: String, floor: Int, kind: DecorKind, tx: Int, tz: Int, offX: Float = 0f, offZ: Float = 0f, yaw: Float = 0f, radius: Float = 0f) {
            val (cx, cz) = tileCenter(tx, tz)
            list += DecorProp(id, floor, kind, cx + offX, cz + offZ, yaw, radius)
        }

        // ==================== FLOOR 0: BASEMENT ====================
        // Prison Cell #1 (4..6, 13..15) — cozy furnished cell!
        addProp("cot_cell_1", 0, DecorKind.PRISON_COT, 4, 13, offX = -0.35f, offZ = 0.20f, yaw = 0f, radius = 0.48f)
        addProp("barrel_cell_1", 0, DecorKind.WINE_BARREL, 6, 15, offX = 0.30f, offZ = 0.30f, yaw = 0f, radius = 0.34f)
        addProp("side_cell_1", 0, DecorKind.SIDE_TABLE, 5, 13, offX = 0.0f, offZ = -0.55f, yaw = 0f, radius = 0.32f)

        // Iron Cellar Storage (14..17, 13..15) — packed cellar!
        addProp("crate_iron_1", 0, DecorKind.WOOD_CRATE, 17, 13, offX = 0.35f, offZ = -0.35f, yaw = 0f, radius = 0.42f)
        addProp("barrel_iron_1", 0, DecorKind.WINE_BARREL, 17, 14, offX = 0.40f, offZ = 0.0f, yaw = 0f, radius = 0.35f)
        addProp("crate_iron_2", 0, DecorKind.WOOD_CRATE, 16, 15, offX = 0.0f, offZ = 0.40f, yaw = 0.15f, radius = 0.42f)
        addProp("barrel_iron_2", 0, DecorKind.WINE_BARREL, 14, 15, offX = -0.35f, offZ = 0.35f, yaw = 0f, radius = 0.34f)

        // Mine Control Room (8..10, 2..3)
        addProp("desk_mine_ctrl", 0, DecorKind.STUDY_DESK, 8, 2, offX = -0.20f, offZ = -0.35f, yaw = 0f, radius = 0.50f)
        addProp("crate_mine_ctrl", 0, DecorKind.WOOD_CRATE, 10, 3, offX = 0.35f, offZ = 0.30f, yaw = 0f, radius = 0.38f)

        // Mine Cavern (4..6, 3..6) — atmospheric mining supplies along walls
        addProp("crate_mine_1", 0, DecorKind.WOOD_CRATE, 6, 3, offX = 0.35f, offZ = -0.35f, yaw = 0.2f, radius = 0.40f)
        addProp("barrel_mine_1", 0, DecorKind.WINE_BARREL, 4, 6, offX = -0.35f, offZ = 0.35f, yaw = 0f, radius = 0.34f)

        // LARGE Mad Scientist's Lab (14..20, 3..9) — richly outfitted gothic laboratory!
        addProp("desk_lab_1", 0, DecorKind.STUDY_DESK, 14, 5, offX = -0.42f, offZ = 0f, yaw = halfPi, radius = 0.50f)
        addProp("chair_lab_1", 0, DecorKind.ARMCHAIR, 17, 9, offX = 0f, offZ = 0.40f, yaw = pi, radius = 0.38f)
        addProp("side_lab_1", 0, DecorKind.SIDE_TABLE, 19, 9, offX = 0.10f, offZ = 0.40f, yaw = pi, radius = 0.32f)
        addProp("crate_lab_1", 0, DecorKind.WOOD_CRATE, 14, 3, offX = -0.35f, offZ = -0.35f, yaw = 0f, radius = 0.40f)
        addProp("barrel_lab_1", 0, DecorKind.WINE_BARREL, 20, 3, offX = 0.38f, offZ = -0.38f, yaw = 0f, radius = 0.35f)
        addProp("barrel_lab_2", 0, DecorKind.WINE_BARREL, 20, 9, offX = 0.38f, offZ = 0.38f, yaw = 0f, radius = 0.35f)
        addProp("candelabra_lab_1", 0, DecorKind.FLOOR_CANDELABRA, 17, 3, offX = 0f, offZ = -0.60f, yaw = 0f, radius = 0.28f)
        addProp("clock_lab_1", 0, DecorKind.GRANDFATHER_CLOCK, 14, 9, offX = -0.50f, offZ = 0.30f, yaw = halfPi, radius = 0.36f)
        addProp("painting_lab_1", 0, DecorKind.WALL_PAINTING, 16, 3, offZ = -1.14f, yaw = 0f)
        addProp("painting_lab_2", 0, DecorKind.WALL_PAINTING, 20, 6, offX = 1.14f, yaw = -halfPi)
        addProp("rug_lab_center", 0, DecorKind.CRIMSON_RUG, 17, 6, yaw = 0f)

        // ==================== FLOOR 1: MAIN FLOOR (LARGEST) ====================
        // Grand Main Hall (8..14, 6..9 & 13 & 18) — regal rugs, pillars tucked cleanly at corners, paintings, clocks!
        addProp("rug_main_north", 1, DecorKind.CRIMSON_RUG, 11, 7, yaw = 0f)
        addProp("rug_main_center", 1, DecorKind.CRIMSON_RUG, 11, 13, yaw = halfPi)
        addProp("pillar_main_nw", 1, DecorKind.GOTHIC_PILLAR, 8, 6, offX = -0.45f, offZ = -0.45f, radius = 0.34f)
        addProp("pillar_main_ne", 1, DecorKind.GOTHIC_PILLAR, 14, 6, offX = 0.45f, offZ = -0.45f, radius = 0.34f)
        addProp("clock_main_hall", 1, DecorKind.GRANDFATHER_CLOCK, 8, 7, offX = -0.68f, offZ = 0f, yaw = halfPi, radius = 0.36f)
        addProp("candelabra_main_w", 1, DecorKind.FLOOR_CANDELABRA, 8, 13, offX = -0.45f, offZ = 0.45f, radius = 0.28f)
        addProp("candelabra_main_e", 1, DecorKind.FLOOR_CANDELABRA, 14, 9, offX = 0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("painting_main_n1", 1, DecorKind.WALL_PAINTING, 8, 8, offX = -1.14f, yaw = halfPi)
        addProp("painting_main_n2", 1, DecorKind.WALL_PAINTING, 14, 12, offX = 1.14f, yaw = -halfPi)
        addProp("sofa_south_foyer", 1, DecorKind.VELVET_SOFA, 11, 18, offX = 0f, offZ = 0.48f, yaw = pi, radius = 0.50f)
        addProp("candelabra_south_foyer", 1, DecorKind.FLOOR_CANDELABRA, 9, 18, offX = -0.35f, offZ = 0.45f, radius = 0.28f)
        addProp("painting_south_foyer", 1, DecorKind.WALL_PAINTING, 13, 18, offZ = 1.14f, yaw = pi)

        // Grand Library (1..6, 6..12) — plush reading room + study corner
        addProp("rug_library", 1, DecorKind.CRIMSON_RUG, 5, 9, yaw = 0f)
        addProp("desk_library", 1, DecorKind.STUDY_DESK, 6, 7, offX = 0.42f, offZ = 0f, yaw = -halfPi, radius = 0.50f)
        addProp("chair_library_1", 1, DecorKind.ARMCHAIR, 4, 11, offX = 0f, offZ = 0.15f, yaw = pi, radius = 0.40f)
        addProp("side_library_1", 1, DecorKind.SIDE_TABLE, 5, 11, offX = 0.25f, offZ = 0.10f, radius = 0.32f)
        addProp("candelabra_library", 1, DecorKind.FLOOR_CANDELABRA, 1, 6, offX = -0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("clock_library", 1, DecorKind.GRANDFATHER_CLOCK, 1, 12, offX = -0.55f, offZ = 0.35f, yaw = halfPi, radius = 0.36f)
        addProp("painting_library_1", 1, DecorKind.WALL_PAINTING, 5, 6, offZ = -1.14f, yaw = 0f)
        addProp("painting_library_2", 1, DecorKind.WALL_PAINTING, 4, 12, offZ = 1.14f, yaw = pi)

        // Sitting Lounge / Parlor (16..22, 6..11) — cozy aristocratic parlor!
        addProp("rug_lounge", 1, DecorKind.CRIMSON_RUG, 19, 8, yaw = halfPi)
        addProp("sofa_lounge_n", 1, DecorKind.VELVET_SOFA, 19, 6, offX = 0f, offZ = -0.48f, yaw = 0f, radius = 0.52f)
        addProp("sofa_lounge_e", 1, DecorKind.VELVET_SOFA, 22, 8, offX = 0.48f, offZ = 0f, yaw = -halfPi, radius = 0.52f)
        addProp("chair_lounge_1", 1, DecorKind.ARMCHAIR, 17, 11, offX = 0f, offZ = 0.42f, yaw = pi, radius = 0.40f)
        addProp("chair_lounge_2", 1, DecorKind.ARMCHAIR, 20, 11, offX = 0f, offZ = 0.42f, yaw = pi, radius = 0.40f)
        addProp("side_lounge_center", 1, DecorKind.SIDE_TABLE, 19, 8, offX = 0f, offZ = 0f, radius = 0.34f)
        addProp("clock_lounge", 1, DecorKind.GRANDFATHER_CLOCK, 22, 6, offX = 0.52f, offZ = -0.35f, yaw = -halfPi, radius = 0.36f)
        addProp("candelabra_lounge", 1, DecorKind.FLOOR_CANDELABRA, 16, 6, offX = -0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("painting_lounge_1", 1, DecorKind.WALL_PAINTING, 16, 10, offX = -1.14f, yaw = halfPi)
        addProp("painting_lounge_2", 1, DecorKind.WALL_PAINTING, 22, 9, offX = 1.14f, yaw = -halfPi)
        addProp("painting_lounge_3", 1, DecorKind.WALL_PAINTING, 19, 11, offZ = 1.14f, yaw = pi)

        // Main Storage Room (1..6, 14..18) — richly stocked supply warehouse
        addProp("crate_main_st_1", 1, DecorKind.WOOD_CRATE, 1, 14, offX = -0.35f, offZ = -0.35f, radius = 0.42f)
        addProp("crate_main_st_2", 1, DecorKind.WOOD_CRATE, 2, 14, offX = 0.15f, offZ = -0.40f, yaw = 0.12f, radius = 0.42f)
        addProp("barrel_main_st_1", 1, DecorKind.WINE_BARREL, 1, 16, offX = -0.40f, offZ = 0f, radius = 0.35f)
        addProp("barrel_main_st_2", 1, DecorKind.WINE_BARREL, 1, 18, offX = -0.35f, offZ = 0.35f, radius = 0.35f)
        addProp("crate_main_st_3", 1, DecorKind.WOOD_CRATE, 4, 18, offX = 0f, offZ = 0.42f, radius = 0.42f)
        addProp("side_main_st", 1, DecorKind.SIDE_TABLE, 6, 14, offX = 0.45f, offZ = -0.45f, radius = 0.34f)

        // Manager's Office (16..22, 13..18) — dignified executive office with Iron Safe!
        addProp("rug_manager", 1, DecorKind.CRIMSON_RUG, 19, 15, yaw = halfPi)
        addProp("desk_manager", 1, DecorKind.STUDY_DESK, 19, 15, offX = 0f, offZ = 0f, yaw = -halfPi, radius = 0.54f)
        addProp("chair_manager", 1, DecorKind.ARMCHAIR, 21, 15, offX = -0.10f, offZ = 0f, yaw = -halfPi, radius = 0.40f)
        addProp("sofa_manager", 1, DecorKind.VELVET_SOFA, 19, 18, offX = 0f, offZ = 0.48f, yaw = pi, radius = 0.52f)
        addProp("clock_manager", 1, DecorKind.GRANDFATHER_CLOCK, 16, 13, offX = -0.52f, offZ = -0.35f, yaw = halfPi, radius = 0.36f)
        addProp("candelabra_manager", 1, DecorKind.FLOOR_CANDELABRA, 22, 13, offX = 0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("side_manager", 1, DecorKind.SIDE_TABLE, 17, 18, offX = -0.25f, offZ = 0.45f, radius = 0.32f)
        addProp("painting_manager_1", 1, DecorKind.WALL_PAINTING, 19, 13, offZ = -1.14f, yaw = 0f)
        addProp("painting_manager_2", 1, DecorKind.WALL_PAINTING, 22, 16, offX = 1.14f, yaw = -halfPi)

        // ==================== FLOOR 2: SECOND / KINGS' FLOOR ====================
        // LARGE West Dining Hall (2..6, 2..5)
        addProp("candelabra_dw_1", 2, DecorKind.FLOOR_CANDELABRA, 2, 2, offX = -0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("candelabra_dw_2", 2, DecorKind.FLOOR_CANDELABRA, 6, 2, offX = 0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("side_dw_1", 2, DecorKind.SIDE_TABLE, 2, 5, offX = -0.45f, offZ = 0.45f, radius = 0.34f)
        addProp("clock_dw", 2, DecorKind.GRANDFATHER_CLOCK, 6, 5, offX = 0.50f, offZ = 0.35f, yaw = -halfPi, radius = 0.36f)
        addProp("painting_dw_1", 2, DecorKind.WALL_PAINTING, 6, 4, offX = 1.14f, yaw = -halfPi)
        addProp("painting_dw_2", 2, DecorKind.WALL_PAINTING, 2, 4, offX = -1.14f, yaw = halfPi)

        // LARGE Royal Central Banquet Hall (8..14, 2..5)
        addProp("candelabra_dc_1", 2, DecorKind.FLOOR_CANDELABRA, 8, 2, offX = -0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("candelabra_dc_2", 2, DecorKind.FLOOR_CANDELABRA, 14, 2, offX = 0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("pillar_dc_w", 2, DecorKind.GOTHIC_PILLAR, 8, 5, offX = -0.42f, offZ = 0.42f, radius = 0.34f)
        addProp("pillar_dc_e", 2, DecorKind.GOTHIC_PILLAR, 14, 5, offX = 0.42f, offZ = 0.42f, radius = 0.34f)
        addProp("painting_dc_1", 2, DecorKind.WALL_PAINTING, 12, 5, offZ = 1.14f, yaw = pi)
        addProp("painting_dc_2", 2, DecorKind.WALL_PAINTING, 8, 3, offX = -1.14f, yaw = halfPi)
        addProp("painting_dc_3", 2, DecorKind.WALL_PAINTING, 14, 3, offX = 1.14f, yaw = -halfPi)

        // LARGE East Dining Hall (16..20, 2..5)
        addProp("candelabra_de_1", 2, DecorKind.FLOOR_CANDELABRA, 16, 2, offX = -0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("candelabra_de_2", 2, DecorKind.FLOOR_CANDELABRA, 20, 2, offX = 0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("clock_de", 2, DecorKind.GRANDFATHER_CLOCK, 16, 5, offX = -0.50f, offZ = 0.35f, yaw = halfPi, radius = 0.36f)
        addProp("side_de_1", 2, DecorKind.SIDE_TABLE, 20, 5, offX = 0.45f, offZ = 0.45f, radius = 0.34f)
        addProp("painting_de_1", 2, DecorKind.WALL_PAINTING, 18, 2, offZ = -1.14f, yaw = 0f)
        addProp("painting_de_2", 2, DecorKind.WALL_PAINTING, 20, 4, offX = 1.14f, yaw = -halfPi)

        // Royal Kitchen (2..6, 9..12) — stove, pantry barrels, crates, prep table (3,11)
        addProp("stove_kitchen", 2, DecorKind.KITCHEN_STOVE, 2, 9, offX = -0.35f, offZ = -0.45f, yaw = 0f, radius = 0.50f)
        addProp("barrel_kitchen_1", 2, DecorKind.WINE_BARREL, 6, 9, offX = 0.42f, offZ = -0.40f, radius = 0.35f)
        addProp("barrel_kitchen_2", 2, DecorKind.WINE_BARREL, 2, 11, offX = -0.42f, offZ = 0f, radius = 0.35f)
        addProp("crate_kitchen_1", 2, DecorKind.WOOD_CRATE, 2, 12, offX = -0.35f, offZ = 0.40f, radius = 0.42f)

        // LARGE Nosferatu's Chamber (15..21, 9..14) — opulent master bedroom suite!
        addProp("bed_nosferatu", 2, DecorKind.ROYAL_BED, 20, 11, offX = 0.35f, offZ = 0.10f, yaw = -halfPi, radius = 0.72f)
        addProp("rug_nosferatu", 2, DecorKind.CRIMSON_RUG, 18, 12, yaw = halfPi)
        addProp("sofa_nosferatu", 2, DecorKind.VELVET_SOFA, 18, 14, offX = 0f, offZ = 0.48f, yaw = pi, radius = 0.52f)
        addProp("desk_nosferatu", 2, DecorKind.STUDY_DESK, 16, 9, offX = 0f, offZ = -0.45f, yaw = 0f, radius = 0.52f)
        addProp("chair_nosferatu_1", 2, DecorKind.ARMCHAIR, 16, 11, offX = 0f, offZ = 0f, yaw = halfPi, radius = 0.40f)
        addProp("side_nosferatu_1", 2, DecorKind.SIDE_TABLE, 21, 13, offX = 0.38f, offZ = 0.25f, radius = 0.34f)
        addProp("clock_nosferatu", 2, DecorKind.GRANDFATHER_CLOCK, 21, 9, offX = 0.50f, offZ = -0.35f, yaw = -halfPi, radius = 0.36f)
        addProp("candelabra_nosf_1", 2, DecorKind.FLOOR_CANDELABRA, 15, 9, offX = -0.45f, offZ = -0.45f, radius = 0.28f)
        addProp("candelabra_nosf_2", 2, DecorKind.FLOOR_CANDELABRA, 21, 14, offX = 0.45f, offZ = 0.45f, radius = 0.28f)
        addProp("painting_nosf_1", 2, DecorKind.WALL_PAINTING, 20, 9, offZ = -1.14f, yaw = 0f)
        addProp("painting_nosf_2", 2, DecorKind.WALL_PAINTING, 15, 10, offX = -1.14f, yaw = halfPi)
        addProp("painting_nosf_3", 2, DecorKind.WALL_PAINTING, 17, 14, offZ = 1.14f, yaw = pi)

        // Small Defense Room (3..6, 14..16) — weapon armory feel
        addProp("crate_defense_1", 2, DecorKind.WOOD_CRATE, 3, 16, offX = -0.35f, offZ = 0.35f, radius = 0.40f)
        addProp("side_defense_1", 2, DecorKind.SIDE_TABLE, 5, 14, offX = 0f, offZ = -0.50f, radius = 0.32f)
        addProp("painting_defense", 2, DecorKind.WALL_PAINTING, 4, 14, offZ = -1.14f, yaw = 0f)

        // Kings' Promenade wall portraits (zero collision!)
        addProp("painting_prom_1", 2, DecorKind.WALL_PAINTING, 7, 7, offZ = -1.14f, yaw = 0f)
        addProp("painting_prom_2", 2, DecorKind.WALL_PAINTING, 15, 7, offZ = -1.14f, yaw = 0f)

        // ==================== ALPHA 2: STAIRCASE A SAFETY RAILING + DROP MARKER ====================
        // West Stair A railing (solid barrier along x = 9.95*TILE_SIZE)
        addProp("rail_stairA_w1", 1, DecorKind.STAIR_RAILING, 9, 10, offX = 1.08f, offZ = 0f, yaw = halfPi, radius = 0f)
        addProp("rail_stairA_w2", 1, DecorKind.STAIR_RAILING, 9, 11, offX = 1.08f, offZ = 0f, yaw = halfPi, radius = 0f)
        addProp("rail_stairA_w3", 1, DecorKind.STAIR_RAILING, 9, 12, offX = 1.08f, offZ = 0f, yaw = halfPi, radius = 0f)
        // East Stair A railing (solid at tz=10 and tz=12, INTENTIONAL DROP GAP at tz=11!)
        addProp("rail_stairA_e1", 1, DecorKind.STAIR_RAILING, 12, 10, offX = -1.08f, offZ = 0f, yaw = halfPi, radius = 0f)
        addProp("rail_stairA_e3", 1, DecorKind.STAIR_RAILING, 12, 12, offX = -1.08f, offZ = 0f, yaw = halfPi, radius = 0f)
        addProp("stairA_drop_marker", 1, DecorKind.STAIR_DROP_MARKER, 12, 11, offX = -0.85f, offZ = 0f, yaw = -halfPi, radius = 0f)
        // South Stair A railing (solid barrier at tz=13 north lip)
        addProp("rail_stairA_s1", 1, DecorKind.STAIR_RAILING, 10, 13, offX = 0f, offZ = -1.12f, yaw = 0f, radius = 0f)
        addProp("rail_stairA_s2", 1, DecorKind.STAIR_RAILING, 11, 13, offX = 0f, offZ = -1.12f, yaw = 0f, radius = 0f)

        // ==================== ALPHA 2: EXPANDED BACKYARD GARDEN & GOTHIC NOSFERATU STATUES ====================
        // 3 Dramatic Static Stone Statues of Nosferatu (ZERO CROSSES!)
        addProp("statue_nosferatu_west", 1, DecorKind.NOSFERATU_STATUE_1, 5, 2, offX = 0f, offZ = -0.25f, yaw = 0.25f, radius = 0.62f)
        addProp("statue_nosferatu_east", 1, DecorKind.NOSFERATU_STATUE_2, 21, 2, offX = 0f, offZ = -0.20f, yaw = -0.40f, radius = 0.62f)
        addProp("statue_nosferatu_grove", 1, DecorKind.NOSFERATU_STATUE_3, 26, 6, offX = 0f, offZ = 0f, yaw = -halfPi, radius = 0.68f)

        // Expanded Garden Lush Gothic Trees & Bushes (clear sightlines & wide walkable paths!)
        addProp("gtree_1", 1, DecorKind.GARDEN_TREE, 2, 1, offX = -0.2f, offZ = -0.2f, radius = 0.48f)
        addProp("gtree_2", 1, DecorKind.GARDEN_TREE, 8, 1, offX = 0f, offZ = -0.35f, radius = 0.48f)
        addProp("gtree_3", 1, DecorKind.GARDEN_TREE, 15, 1, offX = 0f, offZ = -0.35f, radius = 0.48f)
        addProp("gtree_4", 1, DecorKind.GARDEN_TREE, 24, 1, offX = 0f, offZ = -0.2f, radius = 0.48f)
        addProp("gtree_5", 1, DecorKind.GARDEN_TREE, 28, 2, offX = 0.2f, offZ = 0f, radius = 0.48f)
        addProp("gtree_6", 1, DecorKind.GARDEN_TREE, 28, 8, offX = 0.2f, offZ = 0.2f, radius = 0.48f)
        addProp("gtree_7", 1, DecorKind.GARDEN_TREE, 2, 4, offX = -0.25f, offZ = 0.25f, radius = 0.48f)
        addProp("gtree_8", 1, DecorKind.GARDEN_TREE, 25, 9, offX = -0.1f, offZ = 0.2f, radius = 0.48f)
        addProp("gbush_1", 1, DecorKind.GARDEN_BUSH, 6, 4, offX = 0f, offZ = 0.3f, radius = 0.38f)
        addProp("gbush_2", 1, DecorKind.GARDEN_BUSH, 16, 4, offX = 0f, offZ = 0.3f, radius = 0.38f)
        addProp("gbush_3", 1, DecorKind.GARDEN_BUSH, 23, 4, offX = 0f, offZ = 0.2f, radius = 0.38f)
        addProp("gbush_4", 1, DecorKind.GARDEN_BUSH, 25, 4, offX = 0f, offZ = 0f, radius = 0.38f)
        addProp("gbush_5", 1, DecorKind.GARDEN_BUSH, 27, 5, offX = 0.2f, offZ = 0f, radius = 0.38f)
        addProp("gbush_6", 1, DecorKind.GARDEN_BUSH, 24, 8, offX = -0.2f, offZ = 0f, radius = 0.38f)

        // ==================== ALPHA 2: SECRET CROUCH-ONLY WALL ARCHES (FLOOR 2) ====================
        addProp("crouch_arch_dining", 2, DecorKind.CROUCH_TUNNEL_ARCH, 7, 3, offX = 0f, offZ = 0f, yaw = halfPi, radius = 0f)
        addProp("crouch_arch_kitchen", 2, DecorKind.CROUCH_TUNNEL_ARCH, 7, 10, offX = 0f, offZ = 0f, yaw = halfPi, radius = 0f)

        // ==================== ALPHA 2: COLORED DISC CLUE PLAQUES (ORDER 1 RED, 2 BLUE, 3 GREEN, 4 GOLD) ====================
        addProp("clue_sign_1_red", 1, DecorKind.WALL_CLUE_SIGN, 3, 6, offX = 0f, offZ = -1.12f, yaw = 0f, radius = 0f)
        addProp("clue_sign_2_blue", 2, DecorKind.WALL_CLUE_SIGN, 9, 2, offX = 0f, offZ = -1.12f, yaw = 0f, radius = 0f)
        addProp("clue_sign_3_green", 3, DecorKind.WALL_CLUE_SIGN, 9, 17, offX = 0f, offZ = 1.12f, yaw = pi, radius = 0f)
        addProp("clue_sign_4_gold", 3, DecorKind.WALL_CLUE_SIGN, 13, 17, offX = 0f, offZ = 1.12f, yaw = pi, radius = 0f)

        // ==================== ALPHA 2: FLOOR 3 GRAND MUSIC HALL DECOR ====================
        addProp("rug_f3_music", 3, DecorKind.CRIMSON_RUG, 11, 15, yaw = 0f)
        addProp("rug_f3_north", 3, DecorKind.CRIMSON_RUG, 11, 6, yaw = 0f)
        addProp("pillar_f3_1", 3, DecorKind.GOTHIC_PILLAR, 8, 14, offX = -0.35f, offZ = -0.35f, radius = 0.34f)
        addProp("pillar_f3_2", 3, DecorKind.GOTHIC_PILLAR, 15, 14, offX = 0.35f, offZ = -0.35f, radius = 0.34f)
        addProp("candelabra_f3_1", 3, DecorKind.FLOOR_CANDELABRA, 7, 17, offX = -0.40f, offZ = 0.40f, radius = 0.28f)
        addProp("candelabra_f3_2", 3, DecorKind.FLOOR_CANDELABRA, 16, 17, offX = 0.40f, offZ = 0.40f, radius = 0.28f)
        addProp("sofa_f3_1", 3, DecorKind.VELVET_SOFA, 15, 8, offX = 0.42f, offZ = 0f, yaw = -halfPi, radius = 0.50f)
        addProp("clock_f3_1", 3, DecorKind.GRANDFATHER_CLOCK, 8, 2, offX = -0.45f, offZ = -0.40f, yaw = halfPi, radius = 0.36f)

        // ==================== ALPHA 2: FLOOR 0 LOWER GENIE CORRIDOR DECOR ====================
        addProp("candelabra_genie_1", 0, DecorKind.FLOOR_CANDELABRA, 11, 16, offX = 0f, offZ = -0.45f, radius = 0.28f)
        addProp("candelabra_genie_2", 0, DecorKind.FLOOR_CANDELABRA, 15, 16, offX = 0f, offZ = -0.45f, radius = 0.28f)
        addProp("rug_genie_chamber", 0, DecorKind.CRIMSON_RUG, 13, 17, yaw = 0f)

        // ==================== ALPHA 2: PART 2 DARK FOREST TREES (FLOOR 5) ====================
        val forestTrees = listOf(
            3 to 3, 7 to 3, 11 to 3, 18 to 3, 22 to 3, 26 to 3,
            5 to 5, 9 to 5, 16 to 5, 20 to 5, 25 to 5,
            3 to 7, 8 to 7, 12 to 7, 17 to 7, 23 to 7, 27 to 7,
            4 to 9, 10 to 9, 15 to 9, 19 to 9, 25 to 9,
            2 to 11, 7 to 11, 12 to 11, 18 to 11, 22 to 11, 27 to 11,
            5 to 13, 9 to 13, 17 to 13, 21 to 13, 25 to 13,
            3 to 15, 8 to 15, 11 to 15, 18 to 15, 23 to 15, 27 to 15,
            6 to 17, 10 to 17, 19 to 17, 24 to 17
        )
        forestTrees.forEachIndexed { idx, (tx, tz) ->
            val jitterX = ((idx * 37 % 7) - 3) * 0.12f
            val jitterZ = ((idx * 53 % 7) - 3) * 0.12f
            addProp("ftree_$idx", FLOOR_DARK_FOREST, DecorKind.FOREST_TREE, tx, tz, offX = jitterX, offZ = jitterZ, yaw = idx * 0.7f, radius = 0.46f)
        }

        list
    }

    // --- STATIC COLLIDERS (Tables, Shelves, Lab Benches, Kitchen Table, Furniture, Wardrobes, Railings, Solid Decor) ---
    val STATIC_COLLIDERS: List<StaticCollider> by lazy {
        val list = mutableListOf<StaticCollider>()
        for (dt in DINING_TABLES) {
            // Includes dining chair rows along the east & west sides so characters route around chairs smoothly!
            val hx = dt.width * 0.5f + 0.44f
            val hz = dt.length * 0.5f + 0.14f
            list += StaticCollider(dt.floor, dt.cx - hx, dt.cx + hx, dt.cz - hz, dt.cz + hz)
        }
        for (sh in LIBRARY_SHELVES) {
            list += StaticCollider(sh.floor, sh.x - sh.sx * 0.5f, sh.x + sh.sx * 0.5f, sh.z - sh.sz * 0.5f, sh.z + sh.sz * 0.5f)
        }
        // Floor 0 Mad Scientist Lab benches
        val (lx1, lz1) = tileCenter(LAB_BENCH_1_TILE.first, LAB_BENCH_1_TILE.second)
        list += StaticCollider(0, lx1 - 1.05f, lx1 + 1.05f, lz1 - 0.50f, lz1 + 0.50f)
        val (lx2, lz2) = tileCenter(LAB_BENCH_2_TILE.first, LAB_BENCH_2_TILE.second)
        list += StaticCollider(0, lx2 - 0.85f, lx2 + 0.85f, lz2 - 0.48f, lz2 + 0.48f)

        // Floor 2 Kitchen butcher prep table
        val (kx, kz) = tileCenter(KITCHEN_TABLE_TILE.first, KITCHEN_TABLE_TILE.second)
        list += StaticCollider(2, kx - 0.52f, kx + 0.52f, kz - 0.90f, kz + 0.90f)

        // Floor 1 Staircase A Safety Railings (SOLID barriers preventing accidental falls, with ONE intentional drop gap!)
        // West railing along x = 9.95*TILE_SIZE across z = 10..13
        list += StaticCollider(1, 9.88f * TILE_SIZE, 10.02f * TILE_SIZE, 10.0f * TILE_SIZE, 13.0f * TILE_SIZE)
        // East railing north half (z = 10.0 .. 11.16)
        list += StaticCollider(1, 11.98f * TILE_SIZE, 12.12f * TILE_SIZE, 10.0f * TILE_SIZE, STAIR_A_DROP_Z_MIN)
        // East railing south half (z = 11.84 .. 13.0)
        list += StaticCollider(1, 11.98f * TILE_SIZE, 12.12f * TILE_SIZE, STAIR_A_DROP_Z_MAX, 13.0f * TILE_SIZE)
        // South railing along z = 12.96..13.10*TILE_SIZE (blocks walking off from South Hall tz=13 without blocking Stair A descent!)
        list += StaticCollider(1, 10.0f * TILE_SIZE, 12.0f * TILE_SIZE, 12.96f * TILE_SIZE, 13.10f * TILE_SIZE)

        // Solid Interactive Furniture colliders
        for (f in initialFurniture()) {
            if (f.kind == FurnitureKind.CLUE_PAINTING || f.kind == FurnitureKind.GENIE_NPC || f.kind == FurnitureKind.BETA_DOOR_SIGN) {
                continue
            }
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
            val swap = kotlin.math.abs(sin(f.facingYaw)) > 0.7f
            val rx = if (swap) hz else hx
            val rz = if (swap) hx else hz
            list += StaticCollider(f.floor, f.worldX - rx, f.worldX + rx, f.worldZ - rz, f.worldZ + rz)
        }

        // Hiding Wardrobes
        for (h in initialHidingSpots()) {
            val swap = kotlin.math.abs(sin(h.lookYaw)) > 0.7f
            val rx = if (swap) 0.34f else 0.54f
            val rz = if (swap) 0.54f else 0.34f
            list += StaticCollider(h.floor, h.worldX - rx, h.worldX + rx, h.worldZ - rz, h.worldZ + rz)
        }

        // Solid Decorative Props (using accurate rotated rectangular footprints so corners/edges never clip!)
        for (dp in DECOR_PROPS) {
            if (dp.colliderRadius > 0.05f) {
                val (hx, hz) = decorHalfExtents(dp.kind, dp.yaw, dp.colliderRadius)
                list += StaticCollider(dp.floor, dp.x - hx, dp.x + hx, dp.z - hz, dp.z + hz)
            }
        }
        list
    }

    val CHANDELIERS: List<ChandelierSpec> by lazy {
        listOf(
            ChandelierSpec(0, tileCenter(17, 6).first, tileCenter(17, 6).second, 0.90f),
            ChandelierSpec(1, tileCenter(11, 7).first, tileCenter(11, 7).second, 1.05f),
            ChandelierSpec(1, tileCenter(4, 9).first, tileCenter(4, 9).second, 0.85f),
            ChandelierSpec(1, tileCenter(19, 8).first, tileCenter(19, 8).second, 0.88f),
            ChandelierSpec(1, tileCenter(19, 15).first, tileCenter(19, 15).second, 0.82f),
            ChandelierSpec(2, tileCenter(4, 3).first, tileCenter(4, 3).second, 0.88f),
            ChandelierSpec(2, tileCenter(11, 3).first, tileCenter(11, 3).second, 1.15f),
            ChandelierSpec(2, tileCenter(18, 3).first, tileCenter(18, 3).second, 0.88f),
            ChandelierSpec(2, tileCenter(18, 12).first, tileCenter(18, 12).second, 0.96f),
            ChandelierSpec(3, tileCenter(11, 15).first, tileCenter(11, 15).second, 1.12f),
            ChandelierSpec(3, tileCenter(11, 6).first, tileCenter(11, 6).second, 0.96f)
        )
    }

    val TORCH_LIGHTS: List<TorchLight> by lazy {
        val list = mutableListOf<TorchLight>()
        // Pure invisible hidden evening ambient room lights (wallDx = 0f, wallDz = 0f -> ZERO floating torches or flames!)
        fun addHiddenGlow(floor: Int, tx: Int, tz: Int, r: Float, g: Float, b: Float, range: Float = 13.5f, yOff: Float = 2.68f) {
            val (cx, cz) = tileCenter(tx, tz)
            list += TorchLight(floor, cx, floorBaseY(floor) + yOff, cz, r, g, b, range, wallDx = 0f, wallDz = 0f)
        }

        // Floor 0 — Basement (Hidden evening dusk ambient lights — readable with ZERO flashlight & ZERO floating torches!)
        addHiddenGlow(0, 5, 14, 0.68f, 0.62f, 0.72f, 13.5f)        // Cell #1
        addHiddenGlow(0, 8, 13, 0.78f, 0.66f, 0.58f, 13.5f)        // South basement hall
        addHiddenGlow(0, 8, 9, 0.74f, 0.64f, 0.62f, 14.0f)         // Mid basement corridor
        addHiddenGlow(0, 10, 5, 0.78f, 0.66f, 0.56f, 13.5f)        // North basement junction
        addHiddenGlow(0, 9, 2, 0.54f, 0.64f, 0.84f, 12.5f)         // Mine Control room
        addHiddenGlow(0, 15, 14, 0.72f, 0.60f, 0.58f, 12.5f)       // Iron Storage cellar
        addHiddenGlow(0, 17, 3, 0.38f, 0.96f, 0.70f, 13.5f)        // Mad Scientist Lab north glow
        addHiddenGlow(0, 17, 7, 0.44f, 0.92f, 0.76f, 14.5f)        // Mad Scientist Lab main glow
        addHiddenGlow(0, 5, 5, 0.68f, 0.56f, 0.50f, 12.0f)         // Mine Cavern entrance
        addHiddenGlow(0, 5, 3, 0.46f, 0.54f, 0.72f, 12.5f)         // Mine Cavern deep
        addHiddenGlow(0, 2, 2, 0.44f, 0.52f, 0.70f, 11.5f)         // North Mine escape tunnel

        // Floor 1 — Main Floor & Evening Moonlit Garden
        addHiddenGlow(1, 11, 7, 1.02f, 0.86f, 0.72f, 16.5f)        // Grand Main Hall north
        addHiddenGlow(1, 11, 13, 0.96f, 0.82f, 0.70f, 15.0f)       // Grand Main Hall south
        addHiddenGlow(1, 11, 18, 0.86f, 0.74f, 0.62f, 13.5f)       // South Foyer
        addHiddenGlow(1, 4, 9, 0.96f, 0.80f, 0.66f, 15.0f)         // Grand Library
        addHiddenGlow(1, 4, 16, 0.74f, 0.68f, 0.74f, 14.0f)        // Main Storage Room
        addHiddenGlow(1, 19, 8, 1.00f, 0.84f, 0.68f, 15.0f)        // Sitting Lounge
        addHiddenGlow(1, 19, 15, 0.98f, 0.82f, 0.68f, 15.0f)       // Manager's Office
        addHiddenGlow(1, 11, 2, 0.64f, 0.76f, 1.10f, 20.0f)        // Silvery evening moonlight in Garden
        addHiddenGlow(1, 4, 2, 0.56f, 0.68f, 1.00f, 16.0f)         // West Garden twilight glow
        addHiddenGlow(1, 18, 2, 0.56f, 0.68f, 1.00f, 16.0f)        // East Garden twilight glow

        // Floor 2 — Kings' Floor
        addHiddenGlow(2, 4, 3, 1.04f, 0.82f, 0.62f, 15.0f)         // West Dining Hall
        addHiddenGlow(2, 11, 3, 1.12f, 0.88f, 0.64f, 16.5f)        // Royal Central Banquet Hall
        addHiddenGlow(2, 18, 3, 1.04f, 0.82f, 0.62f, 15.0f)        // East Dining Hall
        addHiddenGlow(2, 7, 7, 0.86f, 0.72f, 0.64f, 14.0f)         // West Kings' Promenade
        addHiddenGlow(2, 11, 7, 0.74f, 0.70f, 0.82f, 15.0f)        // Center Kings' Promenade
        addHiddenGlow(2, 15, 7, 0.86f, 0.72f, 0.64f, 14.0f)        // East Kings' Promenade
        addHiddenGlow(2, 4, 11, 0.86f, 0.76f, 0.72f, 13.5f)        // Royal Kitchen
        addHiddenGlow(2, 18, 12, 1.02f, 0.76f, 0.62f, 15.5f)       // Nosferatu's Chamber
        addHiddenGlow(2, 5, 15, 0.88f, 0.58f, 0.64f, 12.0f)        // Defense Room crimson evening glow
        addHiddenGlow(2, 11, 17, 0.86f, 0.72f, 0.64f, 13.5f)       // South Upper Landing

        // Alpha 2 — Floor 0 Lower Genie Corridor (warm mystic cyan-gold glow)
        addHiddenGlow(0, 10, 17, 0.65f, 0.76f, 0.92f, 14.0f)
        addHiddenGlow(0, 14, 17, 0.55f, 0.95f, 0.88f, 15.0f)
        addHiddenGlow(0, 18, 17, 0.98f, 0.86f, 0.36f, 12.0f)

        // Alpha 2 — Floor 1 Expanded East Garden & Nosferatu Statue Grove
        addHiddenGlow(1, 25, 2, 0.58f, 0.72f, 1.08f, 18.0f)
        addHiddenGlow(1, 26, 7, 0.56f, 0.70f, 1.06f, 18.0f)

        // Alpha 2 — Floor 3 Large Third Floor Music Hall
        addHiddenGlow(3, 11, 15, 1.05f, 0.86f, 0.66f, 18.0f)
        addHiddenGlow(3, 11, 6, 0.88f, 0.78f, 0.74f, 17.0f)
        addHiddenGlow(3, 8, 11, 0.84f, 0.72f, 0.66f, 14.0f)
        addHiddenGlow(3, 14, 11, 0.84f, 0.72f, 0.66f, 14.0f)

        // Alpha 2 — Floor 4 Yellow Lamp Maze (eerie Backrooms-horror amber-yellow lighting!)
        addHiddenGlow(4, 5, 5, 1.08f, 0.96f, 0.42f, 19.0f)
        addHiddenGlow(4, 15, 5, 1.08f, 0.96f, 0.42f, 19.0f)
        addHiddenGlow(4, 24, 5, 1.08f, 0.96f, 0.42f, 19.0f)
        addHiddenGlow(4, 5, 14, 1.08f, 0.96f, 0.42f, 19.0f)
        addHiddenGlow(4, 15, 14, 1.08f, 0.96f, 0.42f, 19.0f)
        addHiddenGlow(4, 24, 14, 1.08f, 0.96f, 0.42f, 19.0f)

        // Alpha 2 — Floor 5 Part 2 Dark Forest (eerie moonlit green-blue woodland mist)
        addHiddenGlow(5, 14, 16, 0.52f, 0.74f, 0.84f, 22.0f)
        addHiddenGlow(5, 14, 9, 0.46f, 0.70f, 0.78f, 22.0f)
        addHiddenGlow(5, 14, 2, 0.56f, 0.96f, 0.74f, 22.0f)
        addHiddenGlow(5, 5, 10, 0.42f, 0.62f, 0.76f, 20.0f)
        addHiddenGlow(5, 23, 10, 0.42f, 0.62f, 0.76f, 20.0f)
        list
    }

    // --- ALL DOORS ACROSS ALL 6 ZONES (100% matched to 'D' & 'G' markers!) ---
    fun initialDoors(): List<DoorState> = listOf(
        // Floor 0 — Basement (Alpha 1 + Alpha 2 Lower Genie Corridor)
        DoorState(DoorId.CELL_1_DOOR, 0, 7, 14, "باب الزنزانة الأولى", isVerticalAxis = true, requiredKey = ItemId.CELL_KEY, isLocked = true, isIronBars = true),
        DoorState(DoorId.BASEMENT_IRON_STORAGE_DOOR, 0, 13, 14, "باب مخزن القبو الحديدي", isVerticalAxis = true, requiredKey = ItemId.RUSTY_KEY, isLocked = true, isIronBars = true),
        DoorState(DoorId.LAB_DOOR, 0, 13, 7, "باب معمل العالم المجنون", isVerticalAxis = true, isLocked = false),
        DoorState(DoorId.MINE_CONTROL_DOOR, 0, 9, 4, "باب غرفة تحكم المنجم", isVerticalAxis = false, requiredKey = ItemId.MINE_CONTROL_KEY, isLocked = true),
        DoorState(DoorId.MINE_ENTRANCE_GATE, 0, 7, 5, "بوابة مدخل المنجم", isVerticalAxis = true, requiredKey = ItemId.MINE_KEY, isLocked = true, isIronBars = true),
        DoorState(DoorId.LOWER_CORRIDOR_DOOR, 0, 10, 15, "باب الممر السفلي السري", isVerticalAxis = false, requiredKey = ItemId.LOWER_CORRIDOR_KEY, isLocked = true),
        DoorState(DoorId.GENIE_MAZE_PORTAL_DOOR, 0, 19, 17, "بوابة المتاهة الصفراء", isVerticalAxis = true, isLocked = true, isMazePortal = true),
        DoorState(DoorId.GENIE_ESCAPE_DOOR, 0, 13, 19, "باب الهروب الثالث (المارد)", isVerticalAxis = false, requiredKey = ItemId.GENIE_ESCAPE_KEY, isLocked = true, isGenieEscapeDoor = true),

        // Floor 1 — Main Floor & Backyard Garden (6 doors)
        DoorState(DoorId.WEST_LIBRARY_DOOR, 1, 7, 9, "باب المكتبة الغربية", isVerticalAxis = true, isLocked = false),
        DoorState(DoorId.MAIN_STORAGE_DOOR, 1, 7, 16, "باب مخزن الطابق الرئيسي", isVerticalAxis = true, isLocked = false),
        DoorState(DoorId.GUEST_EAST_DOOR, 1, 15, 8, "باب جلسة الاستراحة", isVerticalAxis = true, isLocked = false),
        DoorState(DoorId.MANAGER_OFFICE_DOOR, 1, 15, 15, "باب مكتب الإدارة", isVerticalAxis = true, requiredKey = ItemId.OFFICE_KEY, isLocked = true),
        DoorState(DoorId.GARDEN_SERVICE_DOOR, 1, 11, 5, "باب الخدمة للحديقة", isVerticalAxis = false, requiredKey = ItemId.PLIERS, isLocked = true, isMetalBarred = true),
        DoorState(DoorId.MOUNTAIN_EXIT_GATE, 1, 11, 0, "بوابة طريق الجبل", isVerticalAxis = false, requiredKey = ItemId.MOUNTAIN_GATE_KEY, isLocked = true, isIronBars = true, isMountainGate = true),

        // Floor 2 — Kings' Floor (6 doors)
        DoorState(DoorId.DINING_WEST_DOOR, 2, 4, 6, "باب قاعة الطعام الغربية", isVerticalAxis = false, isLocked = false),
        DoorState(DoorId.DINING_CENTER_DOOR, 2, 11, 6, "باب قاعة الطعام الوسطى", isVerticalAxis = false, isLocked = false),
        DoorState(DoorId.DINING_EAST_DOOR, 2, 18, 6, "باب قاعة الطعام الشرقية", isVerticalAxis = false, isLocked = false),
        DoorState(DoorId.KITCHEN_DOOR, 2, 4, 8, "باب المطبخ الملكي", isVerticalAxis = false, isLocked = false),
        DoorState(DoorId.NOSFERATU_CHAMBER_DOOR, 2, 18, 8, "باب غرفة نوسفراتو", isVerticalAxis = false, isLocked = false),
        DoorState(DoorId.DEFENSE_ROOM_DOOR, 2, 7, 16, "باب غرفة الدفاع", isVerticalAxis = true, isLocked = false),

        // Floor 3 — Beta Sealed Doors ("قادمة في إصدارات البيتا")
        DoorState(DoorId.BETA_DOOR_1, 3, 7, 6, "بوابة الجناح العلوي الغربي", isVerticalAxis = true, isLocked = true, isBetaLocked = true),
        DoorState(DoorId.BETA_DOOR_2, 3, 16, 6, "بوابة الجناح العلوي الشرقي", isVerticalAxis = true, isLocked = true, isBetaLocked = true),

        // Floor 4 — Yellow Maze Return Portal Door
        DoorState(DoorId.GENIE_MAZE_PORTAL_DOOR, 4, 2, 17, "بوابة العودة إلى المارد", isVerticalAxis = false, isLocked = false, isOpen = true, openProgress = 1f, isMazePortal = true),

        // Floor 5 — Part 2 Dark Forest Sanctuary Exit Gate
        DoorState(DoorId.FOREST_EXIT_GATE, 5, 14, 1, "بوابة الخروج من الغابة", isVerticalAxis = false, isLocked = false, isIronBars = true, isForestExitGate = true)
    )

    // --- 4 CURATED, 100% SOFTLOCK-FREE RANDOMIZED ITEM LAYOUT PRESETS (BOTH ENDINGS + RED SAFE!) ---
    const val ITEM_PRESET_COUNT = 4

    private data class ItemPlacementSpec(
        val uid: String,
        val itemId: ItemId,
        val containerId: String? = null,
        val floor: Int = 0,
        val tx: Int = 0,
        val tz: Int = 0,
        val offX: Float = 0f,
        val offZ: Float = 0f,
        val yOff: Float = 0.04f
    )

    private fun baseFurnitureTemplates(): List<InteractiveFurniture> {
        val pi = PI.toFloat()
        val halfPi = pi * 0.5f

        fun f(
            id: String, floor: Int, kind: FurnitureKind, name: String,
            tx: Int, tz: Int, offX: Float = 0f, offZ: Float = 0f, yaw: Float = 0f,
            req: ItemId? = null, note: String = "", provokes: Boolean = false
        ): InteractiveFurniture {
            val (cx, cz) = tileCenter(tx, tz)
            return InteractiveFurniture(
                id = id, floor = floor, kind = kind, nameAr = name,
                worldX = cx + offX, worldY = floorBaseY(floor) + 0.72f, worldZ = cz + offZ,
                facingYaw = yaw, requiredItem = req, containedItemUids = emptyList(),
                noteTextAr = note, provokesScientist = provokes
            )
        }

        return listOf(
            // Floor 0 — Basement
            f("drawer_cell_1", 0, FurnitureKind.DRAWER, "درج الزنزانة", 4, 15, offX = 0f, offZ = 0.76f, yaw = pi),
            f("chest_iron_storage", 0, FurnitureKind.CHEST, "صندوق مخزن القبو", 15, 13, offX = 0f, offZ = -0.76f, yaw = 0f),
            f("cabinet_iron_storage", 0, FurnitureKind.CABINET, "خزانة مخزن القبو", 15, 15, offX = 0f, offZ = 0.76f, yaw = pi),
            f("cabinet_mine_control", 0, FurnitureKind.CABINET, "خزانة غرفة التحكم", 10, 2, offX = 0.65f, offZ = 0f, yaw = -halfPi),
            f("cabinet_lab_1", 0, FurnitureKind.CABINET, "خزانة المعمل", 15, 3, offX = 0f, offZ = -0.76f, yaw = 0f, provokes = true),
            f("drawer_lab_1", 0, FurnitureKind.DRAWER, "درج المعمل", 20, 8, offX = 0.76f, offZ = 0f, yaw = -halfPi, provokes = true),
            f("chest_lab_1", 0, FurnitureKind.CHEST, "صندوق تجارب المعمل", 15, 9, offX = 0f, offZ = 0.76f, yaw = pi, provokes = true),
            f("lab_apparatus_1", 0, FurnitureKind.LAB_APPARATUS, "أجهزة التفاعلات الكيميائية", 18, 3, offX = 0f, offZ = -0.60f, yaw = 0f, note = "lab_apparatus_1", provokes = true),

            // Floor 1 — Main Floor
            f("drawer_main_hall", 1, FurnitureKind.DRAWER, "درج البهو الرئيسي", 9, 6, offX = 0f, offZ = -0.76f, yaw = 0f),
            f("cabinet_main_hall", 1, FurnitureKind.CABINET, "خزانة البهو الرئيسي", 13, 6, offX = 0f, offZ = -0.76f, yaw = 0f),
            f("note_main_hall", 1, FurnitureKind.NOTE_STAND, "سجل القصر", 14, 7, offX = 0.55f, offZ = 0f, yaw = -halfPi, note = "note_main_hall"),
            f("bookshelf_secret_lib", 1, FurnitureKind.BOOKSHELF_SECRET, "رف الكتب السري", 1, 9, offX = -0.72f, offZ = 0f, yaw = halfPi),
            f("drawer_library", 1, FurnitureKind.DRAWER, "درج المكتبة", 5, 12, offX = 0f, offZ = 0.76f, yaw = pi),
            f("drawer_lounge", 1, FurnitureKind.DRAWER, "درج الاستراحة", 17, 6, offX = 0f, offZ = -0.76f, yaw = 0f),
            f("cabinet_lounge", 1, FurnitureKind.CABINET, "خزانة الاستراحة", 22, 10, offX = 0.76f, offZ = 0f, yaw = -halfPi),
            f("chest_main_storage", 1, FurnitureKind.CHEST, "صندوق المخزن الرئيسي", 4, 14, offX = 0f, offZ = -0.76f, yaw = 0f),
            f("cabinet_main_storage", 1, FurnitureKind.CABINET, "خزانة المخزن الرئيسي", 6, 18, offX = 0.55f, offZ = 0.55f, yaw = pi),
            f("safe_manager_office", 1, FurnitureKind.SAFE, "الخزنة الحديدية", 20, 13, offX = 0f, offZ = -0.72f, yaw = 0f, req = ItemId.SAFE_KEY, note = "safe_manager_office"),
            f("drawer_manager_1", 1, FurnitureKind.DRAWER, "درج مكتب الإدارة", 22, 17, offX = 0.76f, offZ = 0f, yaw = -halfPi),

            // Floor 2 — Kings' Floor
            f("cabinet_dining_west", 2, FurnitureKind.CABINET, "خزانة قاعة الطعام الغربية", 4, 2, offX = 0f, offZ = -0.76f, yaw = 0f),
            f("cabinet_dining_center", 2, FurnitureKind.CABINET, "خزانة القاعة الملكية", 11, 2, offX = 0f, offZ = -0.76f, yaw = 0f),
            f("chest_dining_east", 2, FurnitureKind.CHEST, "صندوق قاعة الطعام الشرقية", 18, 2, offX = 0f, offZ = -0.76f, yaw = 0f),
            f("drawer_kitchen", 2, FurnitureKind.DRAWER, "درج المطبخ الملكي", 4, 12, offX = 0f, offZ = 0.76f, yaw = pi),
            f("cabinet_kitchen", 2, FurnitureKind.CABINET, "خزانة المطبخ الملكي", 6, 12, offX = 0.55f, offZ = 0.55f, yaw = pi),
            f("chest_nosferatu", 2, FurnitureKind.CHEST, "صندوق نوسفراتو", 20, 14, offX = 0f, offZ = 0.76f, yaw = pi),
            f("drawer_nosferatu", 2, FurnitureKind.DRAWER, "درج غرفة نوسفراتو", 15, 12, offX = -0.76f, offZ = 0f, yaw = halfPi),
            f("note_nosferatu_room", 2, FurnitureKind.NOTE_STAND, "يوميات نوسفراتو", 17, 10, offX = 0f, offZ = 0f, yaw = 0f, note = "note_nosferatu_room"),
            f("safe_defense_red", 2, FurnitureKind.RED_SAFE, "الخزنة الحمراء (سلاح الدفاع)", 3, 14, offX = -0.42f, offZ = -0.45f, yaw = 0f, req = ItemId.DEFENSE_KEY, note = "safe_defense_red"),
            f("drawer_defense_room", 2, FurnitureKind.DRAWER, "درج غرفة الدفاع", 6, 14, offX = 0.55f, offZ = -0.55f, yaw = 0f),

            // ==================== ALPHA 2: ENDING 3 (GENIE OF THE LANTERN) INTERACTIVE FURNITURE ====================
            // Floor 0: Mad Scientist Lab Safe (holds Ancient Lantern!) + Lower Corridor Lantern Altar + Genie NPC
            f("safe_lab_ancient", 0, FurnitureKind.LAB_SAFE, "خزنة معمل العالم", 19, 3, offX = 0f, offZ = -0.68f, yaw = 0f, req = ItemId.LAB_SAFE_KEY, provokes = true),
            f("table_lantern_altar", 0, FurnitureKind.LANTERN_TABLE, "طاولة استدعاء الفانوس", LANTERN_TABLE_TILE.first, LANTERN_TABLE_TILE.second, offX = 0f, offZ = 0f, yaw = pi),
            f("genie_npc_anchor", 0, FurnitureKind.GENIE_NPC, "مارد الفانوس", GENIE_NPC_TILE.first, GENIE_NPC_TILE.second, offX = 0f, offZ = 0f, yaw = -halfPi),

            // Floor 3: Grand Music Hall Record Player + Chest + 4 Interactive Wall Paintings hiding the 4 Music Discs!
            f("record_player_f3", 3, FurnitureKind.RECORD_PLAYER, "جهاز تشغيل الأغاني", RECORD_PLAYER_TILE.first, RECORD_PLAYER_TILE.second, offX = 0f, offZ = 0f, yaw = pi),
            f("chest_third_floor", 3, FurnitureKind.CHEST, "صندوق الطابق الثالث", 15, 16, offX = 0.55f, offZ = 0f, yaw = -halfPi),
            f("drawer_third_floor", 3, FurnitureKind.DRAWER, "درج الطابق الثالث", 8, 16, offX = -0.55f, offZ = 0f, yaw = halfPi),

            // 4 Interactive Wall Paintings concealing the 4 Musical Discs (Red #1, Blue #2, Green #3, Gold #4)!
            // Placed on wide unobstructed interior wall bays — ZERO doors, ZERO cabinets behind!
            f("painting_disc_1", 1, FurnitureKind.CLUE_PAINTING, "لوحة الجدار الحمراء", 14, 10, offX = 1.06f, offZ = 0f, yaw = -halfPi),
            f("painting_disc_2", 1, FurnitureKind.CLUE_PAINTING, "لوحة الجدار الزرقاء", 21, 6, offX = 0f, offZ = -1.06f, yaw = 0f),
            f("painting_disc_3", 2, FurnitureKind.CLUE_PAINTING, "لوحة الجدار الخضراء", 13, 2, offX = 0f, offZ = -1.06f, yaw = 0f),
            f("painting_disc_4", 3, FurnitureKind.CLUE_PAINTING, "لوحة الجدار الذهبية", 11, 2, offX = 0f, offZ = -1.06f, yaw = 0f)
        )
    }

    private fun presetPlacements(presetIndex: Int): List<ItemPlacementSpec> {
        fun inBox(uid: String, id: ItemId, boxId: String) = ItemPlacementSpec(uid, id, containerId = boxId)
        fun onFloor(uid: String, id: ItemId, floor: Int, tx: Int, tz: Int, offX: Float = 0f, offZ: Float = 0f) =
            ItemPlacementSpec(uid, id, containerId = null, floor = floor, tx = tx, tz = tz, offX = offX, offZ = offZ, yOff = 0.04f)

        return when (((presetIndex % ITEM_PRESET_COUNT) + ITEM_PRESET_COUNT) % ITEM_PRESET_COUNT) {
            // PRESET 0 — Classic Manor Layout
            0 -> listOf(
                inBox("cell_key", ItemId.CELL_KEY, "drawer_cell_1"),
                inBox("mine_key", ItemId.MINE_KEY, "chest_iron_storage"),
                inBox("dart_2", ItemId.WOODEN_DART, "cabinet_iron_storage"),
                inBox("blast_charge", ItemId.BLAST_CHARGE, "cabinet_lab_1"),
                inBox("dart_1", ItemId.WOODEN_DART, "drawer_lab_1"),
                inBox("detonator_trigger", ItemId.DETONATOR_TRIGGER, "cabinet_mine_control"),
                onFloor("dart_3", ItemId.WOODEN_DART, 0, 9, 2, 0f, -0.35f),
                onFloor("dart_4", ItemId.WOODEN_DART, 0, 5, 6, 0.20f, 0.25f),

                inBox("rusty_key", ItemId.RUSTY_KEY, "drawer_main_hall"),
                inBox("dart_5", ItemId.WOODEN_DART, "cabinet_main_hall"),
                inBox("safe_key", ItemId.SAFE_KEY, "bookshelf_secret_lib"),
                inBox("dart_6", ItemId.WOODEN_DART, "drawer_library"),
                inBox("office_key", ItemId.OFFICE_KEY, "drawer_lounge"),
                inBox("road_key", ItemId.ROAD_KEY, "cabinet_lounge"),
                inBox("pliers", ItemId.PLIERS, "chest_main_storage"),
                inBox("mechanical_handle", ItemId.MECHANICAL_HANDLE, "cabinet_main_storage"),
                inBox("mountain_gate_key", ItemId.MOUNTAIN_GATE_KEY, "safe_manager_office"),
                inBox("mine_control_key", ItemId.MINE_CONTROL_KEY, "safe_manager_office"),
                onFloor("dart_7", ItemId.WOODEN_DART, 1, 18, 2, 0f, 0f),

                inBox("minecart_handle", ItemId.MINECART_HANDLE, "cabinet_dining_west"),
                onFloor("dart_8", ItemId.WOODEN_DART, 2, 5, 5, 0.25f, 0.25f),
                inBox("defense_key", ItemId.DEFENSE_KEY, "cabinet_dining_center"),
                onFloor("dart_9", ItemId.WOODEN_DART, 2, 13, 5, 0.10f, 0.20f),
                onFloor("dart_10", ItemId.WOODEN_DART, 2, 17, 5, -0.20f, 0.25f),
                inBox("dart_11", ItemId.WOODEN_DART, "drawer_kitchen"),
                inBox("dart_12", ItemId.WOODEN_DART, "cabinet_kitchen"),
                inBox("dart_13", ItemId.WOODEN_DART, "drawer_nosferatu"),
                inBox("wooden_tranq_gun", ItemId.WOODEN_TRANQ_GUN, "safe_defense_red"),
                inBox("dart_14", ItemId.WOODEN_DART, "drawer_defense_room")
            )

            // PRESET 1 — Royal Shift (Keys rotated between Library, Banquet Wing, Lab & Storage!)
            1 -> listOf(
                onFloor("cell_key", ItemId.CELL_KEY, 0, 6, 15, 0.18f, 0.22f),
                inBox("mine_key", ItemId.MINE_KEY, "cabinet_iron_storage"),
                inBox("dart_2", ItemId.WOODEN_DART, "chest_iron_storage"),
                inBox("pliers", ItemId.PLIERS, "chest_lab_1"),
                inBox("dart_1", ItemId.WOODEN_DART, "cabinet_lab_1"),
                onFloor("detonator_trigger", ItemId.DETONATOR_TRIGGER, 0, 9, 2, -0.15f, -0.25f),
                inBox("dart_3", ItemId.WOODEN_DART, "cabinet_mine_control"),
                onFloor("dart_4", ItemId.WOODEN_DART, 0, 4, 3, 0.15f, 0.15f),

                inBox("office_key", ItemId.OFFICE_KEY, "cabinet_main_hall"),
                inBox("dart_5", ItemId.WOODEN_DART, "drawer_main_hall"),
                inBox("rusty_key", ItemId.RUSTY_KEY, "drawer_library"),
                inBox("dart_6", ItemId.WOODEN_DART, "bookshelf_secret_lib"),
                inBox("defense_key", ItemId.DEFENSE_KEY, "drawer_lounge"),
                inBox("dart_13", ItemId.WOODEN_DART, "cabinet_lounge"),
                inBox("minecart_handle", ItemId.MINECART_HANDLE, "chest_main_storage"),
                inBox("blast_charge", ItemId.BLAST_CHARGE, "cabinet_main_storage"),
                inBox("mountain_gate_key", ItemId.MOUNTAIN_GATE_KEY, "safe_manager_office"),
                inBox("mine_control_key", ItemId.MINE_CONTROL_KEY, "safe_manager_office"),
                onFloor("dart_7", ItemId.WOODEN_DART, 1, 4, 2, 0.10f, 0.10f),

                inBox("road_key", ItemId.ROAD_KEY, "cabinet_dining_west"),
                onFloor("dart_8", ItemId.WOODEN_DART, 2, 3, 5, -0.15f, 0.20f),
                inBox("dart_9", ItemId.WOODEN_DART, "cabinet_dining_center"),
                inBox("safe_key", ItemId.SAFE_KEY, "chest_dining_east"),
                onFloor("dart_10", ItemId.WOODEN_DART, 2, 19, 5, 0.10f, 0.15f),
                inBox("dart_11", ItemId.WOODEN_DART, "drawer_kitchen"),
                inBox("dart_12", ItemId.WOODEN_DART, "cabinet_kitchen"),
                inBox("mechanical_handle", ItemId.MECHANICAL_HANDLE, "drawer_nosferatu"),
                inBox("wooden_tranq_gun", ItemId.WOODEN_TRANQ_GUN, "safe_defense_red"),
                inBox("dart_14", ItemId.WOODEN_DART, "drawer_defense_room")
            )

            // PRESET 2 — Basement Twist (Nosferatu Chamber & Kitchen hold primary keys!)
            2 -> listOf(
                onFloor("cell_key", ItemId.CELL_KEY, 0, 6, 13, -0.22f, -0.18f),
                inBox("mine_key", ItemId.MINE_KEY, "chest_iron_storage"),
                inBox("dart_2", ItemId.WOODEN_DART, "cabinet_iron_storage"),
                inBox("blast_charge", ItemId.BLAST_CHARGE, "cabinet_lab_1"),
                inBox("minecart_handle", ItemId.MINECART_HANDLE, "chest_lab_1"),
                inBox("detonator_trigger", ItemId.DETONATOR_TRIGGER, "cabinet_mine_control"),
                onFloor("dart_3", ItemId.WOODEN_DART, 0, 8, 2, 0.15f, -0.20f),
                onFloor("dart_4", ItemId.WOODEN_DART, 0, 6, 4, -0.10f, 0.15f),

                inBox("mechanical_handle", ItemId.MECHANICAL_HANDLE, "cabinet_main_hall"),
                inBox("dart_5", ItemId.WOODEN_DART, "drawer_main_hall"),
                inBox("defense_key", ItemId.DEFENSE_KEY, "bookshelf_secret_lib"),
                inBox("dart_6", ItemId.WOODEN_DART, "drawer_library"),
                inBox("safe_key", ItemId.SAFE_KEY, "drawer_lounge"),
                inBox("dart_1", ItemId.WOODEN_DART, "cabinet_lounge"),
                inBox("road_key", ItemId.ROAD_KEY, "chest_main_storage"),
                inBox("dart_11", ItemId.WOODEN_DART, "cabinet_main_storage"),
                inBox("mountain_gate_key", ItemId.MOUNTAIN_GATE_KEY, "safe_manager_office"),
                inBox("mine_control_key", ItemId.MINE_CONTROL_KEY, "safe_manager_office"),
                onFloor("dart_7", ItemId.WOODEN_DART, 1, 16, 3, 0f, 0.15f),

                inBox("pliers", ItemId.PLIERS, "cabinet_dining_west"),
                onFloor("dart_8", ItemId.WOODEN_DART, 2, 5, 4, 0.20f, 0f),
                inBox("dart_9", ItemId.WOODEN_DART, "cabinet_dining_center"),
                inBox("dart_10", ItemId.WOODEN_DART, "chest_dining_east"),
                inBox("office_key", ItemId.OFFICE_KEY, "drawer_kitchen"),
                inBox("dart_12", ItemId.WOODEN_DART, "cabinet_kitchen"),
                inBox("rusty_key", ItemId.RUSTY_KEY, "chest_nosferatu"),
                inBox("dart_13", ItemId.WOODEN_DART, "drawer_nosferatu"),
                inBox("wooden_tranq_gun", ItemId.WOODEN_TRANQ_GUN, "safe_defense_red"),
                inBox("dart_14", ItemId.WOODEN_DART, "drawer_defense_room")
            )

            // PRESET 3 — Shadow Shuffle (Deep cross-floor key swap for high replayability!)
            else -> listOf(
                inBox("cell_key", ItemId.CELL_KEY, "drawer_cell_1"),
                inBox("mine_key", ItemId.MINE_KEY, "cabinet_iron_storage"),
                inBox("dart_2", ItemId.WOODEN_DART, "chest_iron_storage"),
                inBox("blast_charge", ItemId.BLAST_CHARGE, "chest_lab_1"),
                inBox("dart_1", ItemId.WOODEN_DART, "drawer_lab_1"),
                onFloor("detonator_trigger", ItemId.DETONATOR_TRIGGER, 0, 9, 2, 0.20f, -0.25f),
                inBox("dart_3", ItemId.WOODEN_DART, "cabinet_mine_control"),
                onFloor("dart_4", ItemId.WOODEN_DART, 0, 5, 6, -0.18f, 0.22f),

                inBox("pliers", ItemId.PLIERS, "drawer_main_hall"),
                inBox("dart_5", ItemId.WOODEN_DART, "cabinet_main_hall"),
                inBox("office_key", ItemId.OFFICE_KEY, "bookshelf_secret_lib"),
                inBox("road_key", ItemId.ROAD_KEY, "drawer_library"),
                inBox("dart_6", ItemId.WOODEN_DART, "drawer_lounge"),
                inBox("minecart_handle", ItemId.MINECART_HANDLE, "cabinet_lounge"),
                inBox("dart_11", ItemId.WOODEN_DART, "chest_main_storage"),
                inBox("defense_key", ItemId.DEFENSE_KEY, "cabinet_main_storage"),
                inBox("mountain_gate_key", ItemId.MOUNTAIN_GATE_KEY, "safe_manager_office"),
                inBox("mine_control_key", ItemId.MINE_CONTROL_KEY, "safe_manager_office"),
                onFloor("dart_7", ItemId.WOODEN_DART, 1, 14, 2, 0.15f, -0.10f),

                inBox("dart_8", ItemId.WOODEN_DART, "cabinet_dining_west"),
                inBox("dart_9", ItemId.WOODEN_DART, "cabinet_dining_center"),
                inBox("mechanical_handle", ItemId.MECHANICAL_HANDLE, "chest_dining_east"),
                onFloor("dart_10", ItemId.WOODEN_DART, 2, 17, 5, -0.10f, 0.18f),
                inBox("rusty_key", ItemId.RUSTY_KEY, "drawer_kitchen"),
                inBox("dart_12", ItemId.WOODEN_DART, "cabinet_kitchen"),
                inBox("safe_key", ItemId.SAFE_KEY, "chest_nosferatu"),
                inBox("dart_13", ItemId.WOODEN_DART, "drawer_nosferatu"),
                inBox("wooden_tranq_gun", ItemId.WOODEN_TRANQ_GUN, "safe_defense_red"),
                inBox("dart_14", ItemId.WOODEN_DART, "drawer_defense_room")
            )
        }
    }

    private fun alpha2SharedPlacements(): List<ItemPlacementSpec> {
        fun inBox(uid: String, id: ItemId, boxId: String) = ItemPlacementSpec(uid, id, containerId = boxId)
        fun onFloor(uid: String, id: ItemId, floor: Int, tx: Int, tz: Int, offX: Float = 0f, offZ: Float = 0f) =
            ItemPlacementSpec(uid, id, containerId = null, floor = floor, tx = tx, tz = tz, offX = offX, offZ = offZ, yOff = 0.08f)

        return listOf(
            // 4 Musical Discs hidden behind 4 interactive wall paintings!
            inBox("music_disc_1", ItemId.MUSIC_DISC_1, "painting_disc_1"),
            inBox("music_disc_2", ItemId.MUSIC_DISC_2, "painting_disc_2"),
            inBox("music_disc_3", ItemId.MUSIC_DISC_3, "painting_disc_3"),
            inBox("music_disc_4", ItemId.MUSIC_DISC_4, "painting_disc_4"),

            // Lower Corridor Key (in Floor 3 Chest) & Ancient Lantern (inside Mad Scientist Lab Safe!)
            inBox("lower_corridor_key", ItemId.LOWER_CORRIDOR_KEY, "chest_third_floor"),
            inBox("ancient_lantern", ItemId.ANCIENT_LANTERN, "safe_lab_ancient"),
            inBox("dart_f3_extra", ItemId.WOODEN_DART, "drawer_third_floor"),

            // 8 Small Lamps inside Floor 4 Yellow Lamp Maze (all 100% reachable!)
            onFloor("small_lamp_1", ItemId.SMALL_LAMP, FLOOR_YELLOW_MAZE, 1, 1),
            onFloor("small_lamp_2", ItemId.SMALL_LAMP, FLOOR_YELLOW_MAZE, 12, 1),
            onFloor("small_lamp_3", ItemId.SMALL_LAMP, FLOOR_YELLOW_MAZE, 28, 1),
            onFloor("small_lamp_4", ItemId.SMALL_LAMP, FLOOR_YELLOW_MAZE, 1, 7),
            onFloor("small_lamp_5", ItemId.SMALL_LAMP, FLOOR_YELLOW_MAZE, 16, 7),
            onFloor("small_lamp_6", ItemId.SMALL_LAMP, FLOOR_YELLOW_MAZE, 28, 9),
            onFloor("small_lamp_7", ItemId.SMALL_LAMP, FLOOR_YELLOW_MAZE, 1, 15),
            onFloor("small_lamp_8", ItemId.SMALL_LAMP, FLOOR_YELLOW_MAZE, 28, 16),

            // Part 2 Dark Forest Ground Knife (gleaming near start clearing!)
            onFloor("forest_knife", ItemId.FOREST_KNIFE, FLOOR_DARK_FOREST, FOREST_KNIFE_TILE.first, FOREST_KNIFE_TILE.second)
        )
    }

    // --- INTERACTIVE FURNITURE (synchronized with chosen item preset + Alpha 2 items; ZERO overlaps!) ---
    fun initialFurniture(presetIndex: Int = 0): List<InteractiveFurniture> {
        val placements = presetPlacements(presetIndex) + alpha2SharedPlacements()
        val byContainer = placements.filter { it.containerId != null }.groupBy { it.containerId!! }
        return baseFurnitureTemplates().map { furn ->
            val contained = byContainer[furn.id]?.map { it.uid }.orEmpty()
            furn.copy(containedItemUids = contained)
        }
    }

    // --- ALL WORLD ITEMS (container-anchored tray positions — zero floating or drawer clipping!) ---
    fun initialWorldItems(presetIndex: Int = 0): List<WorldItem> {
        val furnById = baseFurnitureTemplates().associateBy { it.id }
        val slotCounter = HashMap<String, Int>()
        return (presetPlacements(presetIndex) + alpha2SharedPlacements()).map { spec ->
            if (spec.containerId != null) {
                val furn = furnById.getValue(spec.containerId)
                val slotIdx = slotCounter.getOrDefault(furn.id, 0)
                slotCounter[furn.id] = slotIdx + 1
                val (ix, iy, iz) = containerItemWorldPos(furn, slotIdx)
                WorldItem(
                    uid = spec.uid,
                    itemId = spec.itemId,
                    floor = furn.floor,
                    worldX = ix,
                    worldY = iy,
                    worldZ = iz,
                    roomNameAr = roomNameAt(furn.floor, furn.worldX, furn.worldZ),
                    revealed = false,
                    containerFurnitureId = furn.id
                )
            } else {
                val (cx, cz) = tileCenter(spec.tx, spec.tz)
                val wx = cx + spec.offX
                val wz = cz + spec.offZ
                WorldItem(
                    uid = spec.uid,
                    itemId = spec.itemId,
                    floor = spec.floor,
                    worldX = wx,
                    worldY = floorBaseY(spec.floor) + spec.yOff,
                    worldZ = wz,
                    roomNameAr = roomNameAt(spec.floor, wx, wz),
                    revealed = true,
                    containerFurnitureId = null
                )
            }
        }
    }

    // --- HIDING WARDROBES (placed cleanly against room walls, facing interior!) ---
    fun initialHidingSpots(): List<HidingSpot> {
        val pi = PI.toFloat()
        val halfPi = pi * 0.5f
        fun spot(id: String, floor: Int, name: String, tx: Int, tz: Int, offX: Float, offZ: Float, lookYaw: Float): HidingSpot {
            val (cx, cz) = tileCenter(tx, tz)
            val wx = cx + offX
            val wz = cz + offZ
            val ex = wx + sin(lookYaw) * 1.15f
            val ez = wz + cos(lookYaw) * 1.15f
            return HidingSpot(id, floor, name, wx, wz, ex, ez, lookYaw)
        }
        return listOf(
            spot("wardrobe_lab", 0, "خزانة المعمل", 20, 4, 0.78f, 0f, -halfPi),
            spot("wardrobe_library", 1, "خزانة المكتبة", 6, 6, 0.45f, -0.68f, 0f),
            spot("wardrobe_lounge", 1, "خزانة الاستراحة", 16, 11, -0.50f, 0.65f, pi),
            spot("wardrobe_storage", 1, "خزانة المخزن", 3, 18, 0f, 0.74f, pi),
            spot("wardrobe_manager", 1, "خزانة مكتب الإدارة", 16, 17, -0.74f, 0f, halfPi),
            spot("wardrobe_nosferatu", 2, "خزانة غرفة نوسفراتو", 15, 14, -0.70f, 0.25f, halfPi),
            spot("wardrobe_dining_e", 2, "خزانة قاعة الطعام", 20, 3, 0.74f, 0f, -halfPi),
            spot("wardrobe_third_floor", 3, "خزانة الطابق الثالث", 8, 4, -0.72f, 0f, halfPi)
        )
    }

    // --- FLOOR NOISE TRAPS (Disabled per Alpha 1 polish — zero unwanted step-on trap sounds) ---
    fun initialFloorTraps(): List<NoiseFloorTrap> = emptyList()

    // --- 8 DISTINCT MOBILE ENEMIES (all spawn FAR from Cell #1; smooth obstacle-free patrols!) ---
    fun initialEnemies(): List<EnemyEntity> {
        fun enemy(
            id: String, type: EnemyType, floor: Int, tx: Int, tz: Int,
            patrolSpd: Float, chaseSpd: Float, sight: Float, hear: Float, minNoise: Float,
            catchR: Float, canChangeFloors: Boolean, isBlind: Boolean = false,
            requiresProvocation: Boolean = false,
            aiState: EnemyAiState = EnemyAiState.PATROL,
            waypoints: List<FloorWaypoint>
        ): EnemyEntity {
            val (wx, wz) = tileCenter(tx, tz)
            return EnemyEntity(
                id = id, type = type, floor = floor, x = wx, z = wz, yaw = 0f,
                speedPatrol = patrolSpd, speedChase = chaseSpd,
                sightRange = sight, hearingRange = hear, minNoiseThreshold = minNoise,
                catchRadius = catchR, canChangeFloors = canChangeFloors,
                isBlind = isBlind, requiresProvocation = requiresProvocation,
                homeFloor = floor, waypoints = waypoints, aiState = aiState
            )
        }

        return listOf(
            // 1. NOSFERATU — Roams ALL 4 manor floors (0, 1, 2, AND Floor 3!) smoothly via Staircases A, B, and C!
            enemy(
                id = "nosferatu", type = EnemyType.NOSFERATU, floor = 2, tx = 18, tz = 11,
                patrolSpd = 2.20f, chaseSpd = 3.38f, sight = 16.5f, hear = 20.0f, minNoise = 0.22f,
                catchR = 1.05f, canChangeFloors = true,
                waypoints = listOf(
                    FloorWaypoint(2, 18, 11), FloorWaypoint(2, 15, 7), FloorWaypoint(2, 11, 9),
                    FloorWaypoint(3, 11, 13), FloorWaypoint(3, 11, 15), FloorWaypoint(3, 10, 6),
                    FloorWaypoint(3, 13, 6), FloorWaypoint(2, 8, 7), FloorWaypoint(2, 11, 17),
                    FloorWaypoint(1, 11, 13), FloorWaypoint(1, 11, 8), FloorWaypoint(1, 18, 9),
                    FloorWaypoint(1, 5, 9), FloorWaypoint(0, 10, 13), FloorWaypoint(0, 8, 7),
                    FloorWaypoint(0, 10, 5), FloorWaypoint(1, 13, 13)
                )
            ),
            // 2. OLD ASSISTANT — Patrols Main Floor, Kings' Floor, AND Floor 3 Balcony/Music Hall!
            enemy(
                id = "old_assistant", type = EnemyType.OLD_ASSISTANT, floor = 1, tx = 13, tz = 13,
                patrolSpd = 1.85f, chaseSpd = 2.70f, sight = 13.5f, hear = 16.5f, minNoise = 0.25f,
                catchR = 0.96f, canChangeFloors = true,
                waypoints = listOf(
                    FloorWaypoint(1, 13, 13), FloorWaypoint(1, 11, 7), FloorWaypoint(1, 18, 9),
                    FloorWaypoint(1, 5, 16), FloorWaypoint(2, 11, 17), FloorWaypoint(2, 13, 8),
                    FloorWaypoint(3, 11, 14), FloorWaypoint(3, 13, 15), FloorWaypoint(3, 11, 5),
                    FloorWaypoint(2, 18, 7), FloorWaypoint(1, 8, 13)
                )
            ),
            // 3. SKELETON #1 — Main Floor Guard
            enemy(
                id = "skeleton_main", type = EnemyType.SKELETON_MAIN, floor = 1, tx = 5, tz = 10,
                patrolSpd = 1.80f, chaseSpd = 2.55f, sight = 12.0f, hear = 13.0f, minNoise = 0.30f,
                catchR = 0.92f, canChangeFloors = false,
                waypoints = listOf(
                    FloorWaypoint(1, 5, 10), FloorWaypoint(1, 8, 9), FloorWaypoint(1, 13, 8),
                    FloorWaypoint(1, 13, 15), FloorWaypoint(1, 8, 16)
                )
            ),
            // 4. SKELETON #2 — Moonlit Backyard Garden Guard
            enemy(
                id = "skeleton_garden", type = EnemyType.SKELETON_GARDEN, floor = 1, tx = 17, tz = 2,
                patrolSpd = 1.80f, chaseSpd = 2.55f, sight = 13.5f, hear = 14.0f, minNoise = 0.28f,
                catchR = 0.92f, canChangeFloors = false,
                waypoints = listOf(
                    FloorWaypoint(1, 17, 2), FloorWaypoint(1, 11, 2), FloorWaypoint(1, 4, 2),
                    FloorWaypoint(1, 4, 4), FloorWaypoint(1, 18, 4)
                )
            ),
            // 6. FAT COOK — STRICTLY Kitchen & 3 Large Dining Rooms! Chops at kitchen table (4,11)!
            enemy(
                id = "fat_cook", type = EnemyType.FAT_COOK, floor = 2, tx = 4, tz = 11,
                patrolSpd = 1.85f, chaseSpd = 2.70f, sight = 12.0f, hear = 9.0f, minNoise = 0.68f,
                catchR = 1.05f, canChangeFloors = false,
                waypoints = listOf(
                    FloorWaypoint(2, 4, 11), FloorWaypoint(2, 4, 9), FloorWaypoint(2, 4, 5),
                    FloorWaypoint(2, 11, 5), FloorWaypoint(2, 18, 5), FloorWaypoint(2, 11, 7),
                    FloorWaypoint(2, 4, 7)
                )
            ),
            // 7. OLD MAD SCIENTIST — Passive in his LARGE Lab (14..20, 3..9) conducting chemical experiments until provoked!
            enemy(
                id = "mad_scientist", type = EnemyType.MAD_SCIENTIST, floor = 0, tx = 18, tz = 4,
                patrolSpd = 2.00f, chaseSpd = 3.22f, sight = 14.5f, hear = 17.0f, minNoise = 0.35f,
                catchR = 0.98f, canChangeFloors = false, requiresProvocation = true,
                aiState = EnemyAiState.PASSIVE_WORK,
                waypoints = listOf(
                    FloorWaypoint(0, 18, 4), FloorWaypoint(0, 16, 6), FloorWaypoint(0, 19, 8),
                    FloorWaypoint(0, 16, 8)
                )
            ),
            // 8. MINE GIANT — 100% BLIND! Hunts strictly by sound inside Dark Mine Tunnel!
            enemy(
                id = "mine_giant", type = EnemyType.MINE_GIANT, floor = 0, tx = 5, tz = 5,
                patrolSpd = 2.10f, chaseSpd = 3.28f, sight = 0f, hear = 28.0f, minNoise = 0.06f,
                catchR = 1.18f, canChangeFloors = false, isBlind = true,
                waypoints = listOf(
                    FloorWaypoint(0, 5, 5), FloorWaypoint(0, 4, 3), FloorWaypoint(0, 6, 4),
                    FloorWaypoint(0, 5, 6)
                )
            ),
            // 9. ALPHA 2: GIANT SPIDER — Hunts inside the Yellow Lamp Maze (Floor 4)!
            enemy(
                id = "maze_spider", type = EnemyType.MAZE_SPIDER, floor = FLOOR_YELLOW_MAZE, tx = 20, tz = 5,
                patrolSpd = 2.45f, chaseSpd = 3.35f, sight = 18.0f, hear = 22.0f, minNoise = 0.16f,
                catchR = 1.05f, canChangeFloors = false,
                waypoints = listOf(
                    FloorWaypoint(FLOOR_YELLOW_MAZE, 20, 5), FloorWaypoint(FLOOR_YELLOW_MAZE, 11, 5),
                    FloorWaypoint(FLOOR_YELLOW_MAZE, 5, 11), FloorWaypoint(FLOOR_YELLOW_MAZE, 15, 13),
                    FloorWaypoint(FLOOR_YELLOW_MAZE, 26, 13), FloorWaypoint(FLOOR_YELLOW_MAZE, 26, 5)
                )
            ),
            // 10-12. ALPHA 2 PART 2: FLYING GLOWING GREEN NOSFERATU GHOSTS (Floor 5 Dark Forest!)
            enemy(
                id = "forest_ghost_1", type = EnemyType.NOSFERATU_GHOST, floor = FLOOR_DARK_FOREST, tx = 8, tz = 6,
                patrolSpd = 2.55f, chaseSpd = 3.45f, sight = 24.0f, hear = 24.0f, minNoise = 0.15f,
                catchR = 1.15f, canChangeFloors = false,
                waypoints = listOf(
                    FloorWaypoint(FLOOR_DARK_FOREST, 8, 6), FloorWaypoint(FLOOR_DARK_FOREST, 14, 10),
                    FloorWaypoint(FLOOR_DARK_FOREST, 22, 6), FloorWaypoint(FLOOR_DARK_FOREST, 14, 4)
                )
            ).copy(isFlying = true, hoverY = 1.65f),
            enemy(
                id = "forest_ghost_2", type = EnemyType.NOSFERATU_GHOST, floor = FLOOR_DARK_FOREST, tx = 22, tz = 10,
                patrolSpd = 2.45f, chaseSpd = 3.35f, sight = 24.0f, hear = 24.0f, minNoise = 0.15f,
                catchR = 1.15f, canChangeFloors = false,
                waypoints = listOf(
                    FloorWaypoint(FLOOR_DARK_FOREST, 22, 10), FloorWaypoint(FLOOR_DARK_FOREST, 14, 12),
                    FloorWaypoint(FLOOR_DARK_FOREST, 6, 10), FloorWaypoint(FLOOR_DARK_FOREST, 14, 6)
                )
            ).copy(isFlying = true, hoverY = 1.85f),
            enemy(
                id = "forest_ghost_3", type = EnemyType.NOSFERATU_GHOST, floor = FLOOR_DARK_FOREST, tx = 14, tz = 3,
                patrolSpd = 2.60f, chaseSpd = 3.55f, sight = 26.0f, hear = 26.0f, minNoise = 0.15f,
                catchR = 1.15f, canChangeFloors = false,
                waypoints = listOf(
                    FloorWaypoint(FLOOR_DARK_FOREST, 14, 3), FloorWaypoint(FLOOR_DARK_FOREST, 10, 8),
                    FloorWaypoint(FLOOR_DARK_FOREST, 18, 8), FloorWaypoint(FLOOR_DARK_FOREST, 14, 2)
                )
            ).copy(isFlying = true, hoverY = 1.75f)
        )
    }

    // --- 4 BAT SWARM AMBUSH ZONES ---
    fun initialBatSwarms(): List<BatSwarm> {
        fun swarm(id: String, floor: Int, tx: Int, tz: Int): BatSwarm {
            val (x, z) = tileCenter(tx, tz)
            return BatSwarm(id, floor, x, z, x, floorBaseY(floor) + 2.85f, z)
        }
        return listOf(
            swarm("bats_basement_north", 0, 11, 5),
            swarm("bats_mine", 0, 5, 4),
            swarm("bats_library", 1, 3, 9),
            swarm("bats_kings_hall", 2, 13, 7)
        )
    }

    val STATIC_COLLIDERS_BY_FLOOR: Array<Array<StaticCollider>> by lazy {
        Array(FLOOR_COUNT) { f ->
            STATIC_COLLIDERS.filter { it.floor == f }.toTypedArray()
        }
    }

    /**
     * Precomputed 2x sub-tile (1.2m resolution) static obstacle grid per floor.
     * Marks walls, fences, blocked stairs, AND every static furniture/table/bench/bookshelf collider
     * padded by enemy radius so AI pathfinding routes smoothly AROUND tables instead of pushing into them!
     */
    val STATIC_BLOCKED_SUBCELLS: Array<BooleanArray> by lazy {
        val enemyPad = 0.36f
        val padSq = enemyPad * enemyPad
        Array(FLOOR_COUNT) { floor ->
            val grid = BooleanArray(SUB_WIDTH * SUB_HEIGHT)
            val cols = STATIC_COLLIDERS_BY_FLOOR[floor]
            for (sz in 0 until SUB_HEIGHT) {
                val tz = sz / SUB_GRID_SCALE
                val wz = (sz + 0.5f) * SUB_CELL_SIZE
                for (sx in 0 until SUB_WIDTH) {
                    val tx = sx / SUB_GRID_SCALE
                    val ch = tileAt(floor, tx, tz)
                    if (isSolidStaticTile(ch) || isCrouchOnlyTile(ch)) {
                        grid[sz * SUB_WIDTH + sx] = true
                        continue
                    }
                    val wx = (sx + 0.5f) * SUB_CELL_SIZE
                    var blocked = false
                    for (i in cols.indices) {
                        val col = cols[i]
                        val closestX = max(col.minX, min(wx, col.maxX))
                        val closestZ = max(col.minZ, min(wz, col.maxZ))
                        val dx = wx - closestX
                        val dz = wz - closestZ
                        if (dx * dx + dz * dz < padSq) {
                            blocked = true
                            break
                        }
                    }
                    grid[sz * SUB_WIDTH + sx] = blocked
                }
            }
            grid
        }
    }

    fun isSubCellBlockedStatic(floor: Int, sx: Int, sz: Int): Boolean {
        if (floor !in 0 until FLOOR_COUNT || sx !in 0 until SUB_WIDTH || sz !in 0 until SUB_HEIGHT) return true
        return STATIC_BLOCKED_SUBCELLS[floor][sz * SUB_WIDTH + sx]
    }

    // --- SOLID COLLISION & LINE-OF-SIGHT QUERIES ---
    fun isWalkable(
        floor: Int,
        wx: Float,
        wz: Float,
        radius: Float,
        doors: List<DoorState>,
        puzzle: PuzzleProgress = PuzzleProgress(),
        ignoreUnlockedDoors: Boolean = false,
        isCrouching: Boolean = false,
        isEnemy: Boolean = false
    ): Boolean {
        if (floor !in 0 until FLOOR_COUNT) return false
        val minTx = ((wx - radius) / TILE_SIZE).toInt()
        val maxTx = ((wx + radius) / TILE_SIZE).toInt()
        val minTz = ((wz - radius) / TILE_SIZE).toInt()
        val maxTz = ((wz + radius) / TILE_SIZE).toInt()

        for (tz in minTz..maxTz) {
            for (tx in minTx..maxTx) {
                val ch = tileAt(floor, tx, tz)
                if (isSolidStaticTile(ch)) return false
                // Secret crouch-only wall crawlholes: ONLY a crouching player can pass — NEVER enemies or standing player!
                if (isCrouchOnlyTile(ch) && (isEnemy || !isCrouching)) return false
                if (ch == 'W' && !puzzle.mineWallBreached) return false
                if (floor == 0 && !puzzle.minecartMoved && tx == MINECART_TILE.first && tz == MINECART_TILE.second) {
                    return false
                }
                if (ch == 'D' || ch == 'G') {
                    val door = doors.firstOrNull { it.floor == floor && it.gridX == tx && it.gridZ == tz }
                    if (door != null) {
                        if (door.isBetaLocked) return false
                        val passableDoor = door.isOpen || door.openProgress > 0.55f ||
                            (ignoreUnlockedDoors && !door.isLocked && !door.isMetalBarred && !door.isMountainGate && !door.isMazePortal && !door.isGenieEscapeDoor)
                        if (!passableDoor) return false
                    }
                }
            }
        }

        val cols = STATIC_COLLIDERS_BY_FLOOR[floor]
        val rSq = radius * radius
        for (i in cols.indices) {
            val col = cols[i]
            val closestX = max(col.minX, min(wx, col.maxX))
            val closestZ = max(col.minZ, min(wz, col.maxZ))
            val dx = wx - closestX
            val dz = wz - closestZ
            if (dx * dx + dz * dz < rSq) return false
        }
        return true
    }

    /**
     * Smooth iterative Circle-vs-Tile+AABB collision push-out solver.
     * Sub-steps large displacements and slides effortlessly along wall edges, door jambs, stair railings,
     * and rounded furniture corners without snagging or clipping.
     */
    fun moveWithSlide(
        floor: Int,
        startX: Float,
        startZ: Float,
        targetX: Float,
        targetZ: Float,
        radius: Float,
        doors: List<DoorState>,
        puzzle: PuzzleProgress = PuzzleProgress(),
        ignoreUnlockedDoors: Boolean = false,
        isCrouching: Boolean = false,
        isEnemy: Boolean = false
    ): Pair<Float, Float> {
        if (floor !in 0 until FLOOR_COUNT) return startX to startZ
        val totalDx = targetX - startX
        val totalDz = targetZ - startZ
        val totalDist = hypot(totalDx, totalDz)
        if (totalDist < 1e-5f) return startX to startZ

        val steps = ((totalDist / 0.14f).toInt() + 1).coerceIn(1, 4)
        var x = startX
        var z = startZ
        val cols = STATIC_COLLIDERS_BY_FLOOR[floor]
        val stepX = totalDx / steps
        val stepZ = totalDz / steps

        fun isTileBlocking(tx: Int, tz: Int): Boolean {
            val ch = tileAt(floor, tx, tz)
            if (isSolidStaticTile(ch)) return true
            if (isCrouchOnlyTile(ch) && (isEnemy || !isCrouching)) return true
            if (ch == 'W' && !puzzle.mineWallBreached) return true
            if (floor == 0 && !puzzle.minecartMoved && tx == MINECART_TILE.first && tz == MINECART_TILE.second) return true
            if (ch == 'D' || ch == 'G') {
                val door = doors.firstOrNull { it.floor == floor && it.gridX == tx && it.gridZ == tz }
                if (door != null) {
                    if (door.isBetaLocked) return true
                    val passable = door.isOpen || door.openProgress > 0.55f ||
                        (ignoreUnlockedDoors && !door.isLocked && !door.isMetalBarred && !door.isMountainGate && !door.isMazePortal && !door.isGenieEscapeDoor)
                    if (!passable) return true
                }
            }
            return false
        }

        fun pushOutFromAabb(minX: Float, maxX: Float, minZ: Float, maxZ: Float) {
            val closestX = max(minX, min(x, maxX))
            val closestZ = max(minZ, min(z, maxZ))
            val dx = x - closestX
            val dz = z - closestZ
            val distSq = dx * dx + dz * dz
            if (distSq >= radius * radius) return
            if (distSq > 1e-7f) {
                val d = kotlin.math.sqrt(distSq)
                val push = radius - d + 0.001f
                x += (dx / d) * push
                z += (dz / d) * push
            } else {
                val leftPen = x - minX
                val rightPen = maxX - x
                val topPen = z - minZ
                val botPen = maxZ - z
                val minPen = minOf(leftPen, rightPen, topPen, botPen)
                when (minPen) {
                    leftPen -> x = minX - radius - 0.001f
                    rightPen -> x = maxX + radius + 0.001f
                    topPen -> z = minZ - radius - 0.001f
                    else -> z = maxZ + radius + 0.001f
                }
            }
        }

        for (step in 0 until steps) {
            val prevX = x
            val prevZ = z
            x += stepX
            z += stepZ

            // Two relaxation passes against nearby blocking tiles + furniture AABBs
            repeat(2) {
                val minTx = ((x - radius - 0.05f) / TILE_SIZE).toInt()
                val maxTx = ((x + radius + 0.05f) / TILE_SIZE).toInt()
                val minTz = ((z - radius - 0.05f) / TILE_SIZE).toInt()
                val maxTz = ((z + radius + 0.05f) / TILE_SIZE).toInt()
                for (tz in minTz..maxTz) {
                    for (tx in minTx..maxTx) {
                        if (isTileBlocking(tx, tz)) {
                            pushOutFromAabb(tx * TILE_SIZE, (tx + 1) * TILE_SIZE, tz * TILE_SIZE, (tz + 1) * TILE_SIZE)
                        }
                    }
                }
                for (i in cols.indices) {
                    val c = cols[i]
                    if (x + radius < c.minX || x - radius > c.maxX || z + radius < c.minZ || z - radius > c.maxZ) continue
                    pushOutFromAabb(c.minX, c.maxX, c.minZ, c.maxZ)
                }
            }

            if (!isWalkable(floor, x, z, radius - 0.004f, doors, puzzle, ignoreUnlockedDoors, isCrouching, isEnemy)) {
                x = prevX
                z = prevZ
                // Crisp fallback axis slide
                if (isWalkable(floor, prevX + stepX, prevZ, radius, doors, puzzle, ignoreUnlockedDoors, isCrouching, isEnemy)) {
                    x = prevX + stepX
                } else if (isWalkable(floor, prevX, prevZ + stepZ, radius, doors, puzzle, ignoreUnlockedDoors, isCrouching, isEnemy)) {
                    z = prevZ + stepZ
                }
                break
            }
        }
        return x to z
    }

    /** Counts wall tiles intersecting segment (x1,z1)->(x2,z2) for realistic sound attenuation through walls! */
    fun countWallsBetween(floor: Int, x1: Float, z1: Float, x2: Float, z2: Float): Int {
        val dist = hypot(x2 - x1, z2 - z1)
        if (dist < 0.4f) return 0
        val steps = (dist / 0.65f).toInt().coerceIn(2, 40)
        var walls = 0
        var prevTx = -1
        var prevTz = -1
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val (tx, tz) = worldToTile(x1 + (x2 - x1) * t, z1 + (z2 - z1) * t)
            if (tx == prevTx && tz == prevTz) continue
            prevTx = tx
            prevTz = tz
            val ch = tileAt(floor, tx, tz)
            if (isSolidStaticTile(ch)) walls++
        }
        return walls
    }

    fun hasLineOfSight(
        floor: Int,
        x1: Float, z1: Float,
        x2: Float, z2: Float,
        doors: List<DoorState>,
        puzzle: PuzzleProgress = PuzzleProgress()
    ): Boolean {
        val dist = hypot(x2 - x1, z2 - z1)
        if (dist < 0.2f) return true
        val steps = (dist / 0.40f).toInt().coerceIn(2, 64)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val sx = x1 + (x2 - x1) * t
            val sz = z1 + (z2 - z1) * t
            val (tx, tz) = worldToTile(sx, sz)
            val ch = tileAt(floor, tx, tz)
            if (isSolidStaticTile(ch)) return false
            if (ch == 'W' && !puzzle.mineWallBreached) return false
            if (ch == 'D') {
                val door = doors.firstOrNull { it.floor == floor && it.gridX == tx && it.gridZ == tz }
                if (door != null && !door.isIronBars && door.openProgress < 0.45f) return false
            }
        }
        return true
    }
}
