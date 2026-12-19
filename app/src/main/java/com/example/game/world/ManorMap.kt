package com.example.game.world

import com.example.game.model.BETA_010_ACTIVE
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
 * NOSFERATO: LAST DELIVERY — Beta 0.10 («مع نوسفراتو في القصر»)
 *
 * 100% Redesigned Compact 2-Floor Gothic Estate (36x26):
 * - Main Floor (FLOOR 1): Starting Bedroom, Library (KEY), Small Storage B (KEY), Piano Room,
 *   Fireplace Room, Dining Room A (Open), Dining Room B (CROWBAR), Kitchen, Surveillance Room (CRT),
 *   Grand Central Atrium + Staircase B UP, plus 6 crouch-only wall holes ('c') for stealth chase loops.
 * - Second Floor (FLOOR 2): West & East Upper Bedrooms, West Study (RED_SAFE), Reading Nook,
 *   Nosferatu's Chamber (Carved Dark-Wood COFFIN — ZERO crosses!), 2 Beta-locked rooms,
 *   plus 2 crouch-only wall holes ('c').
 * - Front Garden (FLOOR 1 North): Moonlit stone path, statues, trees, Electric Fence enclosure
 *   around the Main Exit Gate — patrolled strictly by the SKELETON ONLY.
 * - Separate Outdoor Annex & Generator Room (FLOOR 1 East): Generator Room (Fuse -> powers Electric Fence),
 *   Enclosed Annex Courtyard Garden, 2 Crowbar-locked Workers' Rooms, 2 Guest Rooms (GREEN_SAFE),
 *   1 Locked Annex Room, and 1 crouch-only shortcut — patrolled strictly by the WORKER DWARF ONLY.
 * - Active Cast (3 ONLY): Nosferatu (Manor F1+F2), Worker Dwarf (Annex only), Skeleton (Front Garden only).
 * - Active Loot (EXACT 9 Tools, ZERO weapons): Library Key, Storage B Key, Gate Key, Crowbar,
 *   Mechanical Handle, Fuse, Blue Key, Red Key, Green Key across 4 randomized softlock-free presets.
 */
object ManorMap {

    const val FLOOR_COUNT = 7
    const val MAP_WIDTH = 36
    const val MAP_HEIGHT = 26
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
    const val FLOOR_SUB_BASEMENT = 6

    const val PLAYER_SPAWN_FLOOR = FLOOR_MAIN
    val PLAYER_SPAWN_TILE = 3 to 21 // Starting Bedroom on Main Floor

    // Single Escape Route — Front Garden Electric Fence & Main Exit Gate
    val MOUNTAIN_GATE_TILE = 9 to 0
    val ELECTRIC_FENCE_GATE_TILE = 9 to 2
    val MOUNTAIN_MECHANISM_POS: Pair<Float, Float> by lazy {
        val (gx, gz) = tileCenter(9, 2)
        gx to gz
    }
    val MOUNTAIN_ROAD_LOCK_POS: Pair<Float, Float> by lazy {
        val (gx, gz) = tileCenter(10, 2)
        gx to gz + 0.3f
    }

    // Legacy anchors preserved (dormant in Beta 0.10)
    val MINE_WALL_TILE = 2 to 1
    val MINE_EXIT_TILE = 2 to 0
    val MINECART_TILE = 3 to 4
    val MINECART_POS: Pair<Float, Float> by lazy { tileCenter(MINECART_TILE.first, MINECART_TILE.second) }
    val MINE_STONE_WALL_POS: Pair<Float, Float> by lazy { tileCenter(MINE_WALL_TILE.first, MINE_WALL_TILE.second) }
    val RECORD_PLAYER_TILE = 10 to 18
    val LANTERN_TABLE_TILE = 17 to 21
    val GENIE_NPC_TILE = 18 to 21
    val GENIE_ESCAPE_DOOR_TILE = 16 to 20
    val MAZE_PORTAL_BASEMENT_TILE = 19 to 22
    val MAZE_SPAWN_TILE = 2 to 16
    val MAZE_RETURN_DOOR_TILE = 2 to 17
    val FOREST_SPAWN_TILE = 14 to 17
    val FOREST_KNIFE_TILE = 14 to 14
    val FOREST_EXIT_TILE = 14 to 1

    // Disabled in Beta 0.10 (no Stair A drop on Main Floor)
    val STAIR_A_DROP_X_MIN = -999f
    val STAIR_A_DROP_X_MAX = -998f
    val STAIR_A_DROP_Z_MIN = -999f
    val STAIR_A_DROP_Z_MAX = -998f

    // Beta 0.10 Key Landmark Tiles
    val LAB_BENCH_1_TILE = 16 to 4
    val LAB_BENCH_2_TILE = 19 to 7
    val KITCHEN_TABLE_TILE = 17 to 8
    val INTERROGATION_TABLE_TILE = 17 to 12
    val SURVEILLANCE_CONSOLE_TILE = 17 to 21
    const val ITEM_PRESET_COUNT = 4
    val GIANT_GENERATOR_TILE = 26 to 8
    val ELECTRIC_BREAKER_TILE = 24 to 7
    val SECOND_GARDEN_FOUNTAIN_TILE = 31 to 9
    val LOBBY_CENTER_TILE = 10 to 8
    val BETA_DOOR_1_TILE = 6 to 21
    val BETA_DOOR_2_TILE = 14 to 21
    val ALPHA2_BLOCKED_TILE = 6 to 11

    // --- DORMANT FLOOR 0 / 3 / 4 / 5 / 6 GRIDS (36x26 padded for safe bounds) ---
    private val SOLID_ROW = "####################################"
    private val DORMANT_GRID: Array<String> = Array(MAP_HEIGHT) { SOLID_ROW }

    // --- FLOOR 1: BETA 0.10 MAIN FLOOR + FRONT GARDEN + GENERATOR SHED + OUTDOOR ANNEX (36x26) ---
    // Exact column count per row = 36 (indices 0..35)
    private val FLOOR_1_GRID: Array<String> = arrayOf(
        //          1         2         3
        //012345678901234567890123456789012345
        "FFFFFFFFFGFFFFFFFFFFFFFFFFFFFFFFFFFF", // 00: MOUNTAIN_EXIT_GATE (9,0)
        "FggggggFgggFgggggggggggggggggggggggF", // 01: Electric Fence Pen (8..10, 1)
        "FggggggFFDFFgggggggggggggggggggggggF", // 02: ELECTRIC_FENCE_GATE (9,2)
        "FggggggggggggggggggggggggggggggggggF", // 03: Front Garden (Skeleton patrol)
        "FggggggggggggggggggggggggggggggggggF", // 04: Front Garden
        "FggggggggggggggggggggggggggggggggggF", // 05: Front Garden
        "#########D##########ggg###D#########", // 06: GARDEN_SERVICE_DOOR (9,6) | GENERATOR_ROOM_DOOR (26,6)
        "#,,,,,#,,,,,,,#kkkkk#gg#,,,,,#ggggg#", // 07: Library(1..5) | Atrium(7..13) | Kitchen(15..19) | Gen(24..28) | AnnexG(30..34)
        "#,,,,,#,,,,,,,Dkkkkk#gg#,,,,,#ggggg#", // 08: KITCHEN_DOOR (14,8)
        "#,,,,,D,,,,,,,#kkkkk#gg#,,,,,#ggggg#", // 09: WEST_LIBRARY_DOOR (6,9)
        "#,,,,,#,,UU,,,#kkkkk#gg#,,,,,#ggggg#", // 10: Stair B UP (9..10, 10..12)
        "#,,,,,#,,UU,,,###c###gg#######ggggg#", // 11: Crouch #1 (17,11) Kitchen <-> Dining A
        "###c###,,UU,,,#,,,,,#gg#,,,,,#ggggg#", // 12: Crouch #2 (3,12) Library <-> Piano | Stair B UP
        "#,,,,,#,,,,,,,D,,,,,Dgg#,,,,,,,,,,,#", // 13: DINING_A_DOOR (14,13) | MANOR_EAST_GARDEN_DOOR (20,13)
        "#,,,,,#,,,,,,,#,,,,,#ggD,,,,,,,,,,,#", // 14: ANNEX_FRONT_DOOR (23,14)
        "#,,,,,D,,,,,,,#,,,,,#gg######,######", // 15: PIANO_ROOM_DOOR (6,15) | Annex Hall entry (29,15)
        "#,,,,,##D###D####c###gg#,,,,#,#,,,,#", // 16: STORAGE_B_DOOR (8,16) | FIREPLACE_ROOM_DOOR (12,16) | Crouch #3 (17,16)
        "#,,,,,#,,,#,,,#,,,,,#gg#,,,,D,D,,,,#", // 17: ANNEX_WORKER_1_DOOR (28,17) | ANNEX_GUEST_1_DOOR (30,17)
        "###c###,,,c,,,D,,,,,#gg#,,,,#,#,,,,#", // 18: Crouch #4 (3,18) Piano<->Start | Crouch #5 (10,18) StorB<->Fire | DINING_B_DOOR (14,18)
        "#,,,,,#,,,#,,,#,,,,,#gg###c##,######", // 19: Crouch #7 (26,19) Worker 1 <-> Worker 2
        "#,,,,,#####,,,###c###gg#,,,,#,D,,,,#", // 20: Crouch #6 (17,20) Dining B <-> Surveillance | ANNEX_GUEST_2_DOOR (30,20, Green Safe)
        "#,,,,,D,,,,,,,#,,,,,#gg#,,,,D,######", // 21: START_BEDROOM_DOOR (6,21) | ANNEX_WORKER_2_DOOR (28,21)
        "#,,,,,#,,,,,,,D,,,,,#gg#,,,,#,#,,,,#", // 22: SURVEILLANCE_DOOR (14,22)
        "#,,,,,#,,,,,,,#,,,,,#gg#,,,,#,D,,,,#", // 23: Fireplace(10,23) | ANNEX_LOCKED_DOOR (30,23)
        "#####################gg#############", // 24: Manor & Annex South Exterior Walls
        "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF"  // 25: Outer Perimeter Fence
    )

    // --- FLOOR 2: BETA 0.10 SECOND FLOOR (BEDROOMS + NOSFERATU COFFIN CHAMBER — ZERO CROSSES!) ---
    private val FLOOR_2_FINAL: Array<String> = arrayOf(
        //          1         2         3
        //012345678901234567890123456789012345
        "####################################", // 00
        "####################################", // 01
        "####################################", // 02
        "####################################", // 03
        "####################################", // 04
        "####################################", // 05
        "#####################" + "###############", // 06: North exterior wall
        "#,,,,,#,,,,,,,#,,,,,#" + "###############", // 07: West Bed(1..5) | Promenade(7..13) | Nosferatu(15..19)
        "#,,,,,#,,,,,,,#,,,,,#" + "###############", // 08
        "#,,,,,D,,,,,,,#,,,,,#" + "###############", // 09: F2_BEDROOM_WEST_DOOR (6,9)
        "#,,,,,#,,VV,,,D,,,,,#" + "###############", // 10: Stair B DOWN (9..10,10..12) | NOSFERATU_CHAMBER_DOOR (14,10)
        "#,,,,,#,,VV,,,#,,,,,#" + "###############", // 11
        "#,,,,,#,,VV,,,#,,,,,#" + "###############", // 12
        "###c###,,,,,,,###c###" + "###############", // 13: Crouch F2-1 (3,13) | Crouch F2-2 (17,13) Nosferatu<->EastBed
        "#,,,,,#,,,,,,,#,,,,,#" + "###############", // 14: West Study/RED_SAFE (1..5) | Center Hall(7..13) | East Bed(15..19)
        "#,,,,,#,,,,,,,#,,,,,#" + "###############", // 15
        "#,,,,,D,,,,,,,D,,,,,#" + "###############", // 16: ASSISTANT_CHAMBER_DOOR (6,16) | F2_BEDROOM_EAST_DOOR (14,16)
        "#,,,,,#,,,,,,,#,,,,,#" + "###############", // 17
        "#,,,,,#,,,,,,,#,,,,,#" + "###############", // 18
        "#######,,,,,,,#######" + "###############", // 19: South Reading Nook (7..13, 19..23)
        "#,,,,,#,,,,,,,#,,,,,#" + "###############", // 20: West Sealed(1..5) | East Sealed(15..19)
        "#,,,,,D,,,,,,,D,,,,,#" + "###############", // 21: BETA_DOOR_1 (6,21) | BETA_DOOR_2 (14,21)
        "#,,,,,#,,,,,,,#,,,,,#" + "###############", // 22
        "#,,,,,#,,,,,,,#,,,,,#" + "###############", // 23
        "####################################", // 24
        "####################################"  // 25
    )

    val GRIDS: Array<Array<String>> = arrayOf(
        DORMANT_GRID,  // 0: Basement (dormant)
        FLOOR_1_GRID,  // 1: Main Floor + Front Garden + Generator + Outdoor Annex
        FLOOR_2_FINAL, // 2: Second Floor (Bedrooms + Nosferatu Coffin Chamber)
        DORMANT_GRID,  // 3: Third Floor (dormant)
        DORMANT_GRID,  // 4: Yellow Maze (dormant)
        DORMANT_GRID,  // 5: Dark Forest (dormant)
        DORMANT_GRID   // 6: Sub-Basement (dormant)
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

    fun floorBaseY(floor: Int): Float =
        if (floor == FLOOR_SUB_BASEMENT) -FLOOR_HEIGHT else floor * FLOOR_HEIGHT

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

    fun walkableTileCount(floor: Int, includeGarden: Boolean = true): Int {
        var count = 0
        for (tz in 0 until MAP_HEIGHT) {
            for (tx in 0 until MAP_WIDTH) {
                val ch = tileAt(floor, tx, tz)
                if (ch == '#' || ch == 'F' || ch == 'X' || ch == 'W' || ch == 'Y') continue
                if (!includeGarden && floor == 1 && (ch == 'g' || ch == 'G')) continue
                count++
            }
        }
        return count
    }

    fun isStairATile(tx: Int, tz: Int): Boolean = false // Dormant in Beta 0.10
    fun isStairBTile(tx: Int, tz: Int): Boolean = tx in 9..10 && tz in 10..12
    fun isStairCTile(tx: Int, tz: Int): Boolean = false // Dormant in Beta 0.10
    fun isStairDTile(tx: Int, tz: Int): Boolean = false // Dormant in Beta 0.10

    fun isStairDropPoint(floor: Int, wx: Float, wz: Float): Boolean = false

    /** Single-source-of-truth cross-floor staircase transition links (Stair B connects Floor 1 <-> Floor 2). */
    fun stairTransitionsFrom(floor: Int, tx: Int, tz: Int): List<FloorWaypoint> = buildList {
        if (tx in 9..10) {
            if (floor == FLOOR_MAIN && tz == 10) add(FloorWaypoint(FLOOR_KINGS, tx, 9))
            if (floor == FLOOR_KINGS && tz == 12) add(FloorWaypoint(FLOOR_MAIN, tx, 13))
        }
    }

    fun isMountainEscapeZone(floor: Int, tx: Int, tz: Int): Boolean =
        floor == FLOOR_MAIN && tz <= 0 && tx in 8..10

    fun isMineEscapeZone(floor: Int, tx: Int, tz: Int): Boolean = false
    fun isGenieEscapeZone(floor: Int, tx: Int, tz: Int): Boolean = false
    fun isForestEscapeZone(floor: Int, tx: Int, tz: Int): Boolean = false

    /** Smooth real 3D ground elevation across Floor 1 <-> Floor 2 Staircase B. */
    fun groundElevationAt(floor: Int, wx: Float, wz: Float): Float {
        val (tx, tz) = worldToTile(wx, wz)
        if ((floor == FLOOR_MAIN || floor == FLOOR_KINGS) && isStairBTile(tx, tz)) {
            val t = ((13f * TILE_SIZE - wz) / (3f * TILE_SIZE)).coerceIn(0f, 1f)
            return FLOOR_HEIGHT + t * FLOOR_HEIGHT
        }
        return floorBaseY(floor)
    }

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
        if (floor == FLOOR_MAIN) {
            val (kx, kz) = tileCenter(KITCHEN_TABLE_TILE.first, KITCHEN_TABLE_TILE.second)
            if (wx in (kx - 0.50f)..(kx + 0.50f) && wz in (kz - 0.86f)..(kz + 0.86f)) return floorBaseY(1) + 0.88f
        }
        for (dp in DECOR_PROPS) {
            if (dp.floor == floor && (dp.kind == DecorKind.SIDE_TABLE || dp.kind == DecorKind.STUDY_DESK ||
                    dp.kind == DecorKind.RECEPTION_COUNTER)
            ) {
                val r = if (dp.kind == DecorKind.STUDY_DESK) 0.56f else 0.36f
                if (wx in (dp.x - r)..(dp.x + r) && wz in (dp.z - r)..(dp.z + r)) {
                    return floorBaseY(floor) + if (dp.kind == DecorKind.STUDY_DESK) 0.82f else 0.68f
                }
            }
        }
        return base + 0.04f
    }

    fun containerItemWorldPos(furn: InteractiveFurniture, slotIndex: Int = 0): Triple<Float, Float, Float> {
        val fwdX = sin(furn.facingYaw)
        val fwdZ = cos(furn.facingYaw)
        val rightX = cos(furn.facingYaw)
        val rightZ = -sin(furn.facingYaw)
        val lateral = if (slotIndex == 0) 0f else if (slotIndex % 2 == 1) 0.16f else -0.16f
        val baseY = floorBaseY(furn.floor)
        return when (furn.kind) {
            FurnitureKind.DRAWER, FurnitureKind.FILING_CABINET -> {
                val pull = 0.06f + furn.openProgress * 0.38f
                Triple(
                    furn.worldX + fwdX * pull + rightX * lateral,
                    baseY + if (furn.kind == FurnitureKind.FILING_CABINET) 0.82f else 0.66f,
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
            FurnitureKind.SAFE, FurnitureKind.RED_SAFE, FurnitureKind.BLUE_SAFE,
            FurnitureKind.GREEN_SAFE, FurnitureKind.LAB_SAFE -> {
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
            else -> Triple(furn.worldX + fwdX * 0.25f, baseY + 0.72f, furn.worldZ + fwdZ * 0.25f)
        }
    }

    /** True if two floor indices and positions share Staircase B (Floor 1 <-> Floor 2). */
    fun isInSharedStairZone(f1: Int, x1: Float, z1: Float, f2: Int, x2: Float, z2: Float): Boolean {
        val lo = min(f1, f2)
        val hi = max(f1, f2)
        if (lo != FLOOR_MAIN || hi != FLOOR_KINGS) return false
        return x1 in (8.2f * TILE_SIZE)..(11.8f * TILE_SIZE) &&
            x2 in (8.2f * TILE_SIZE)..(11.8f * TILE_SIZE) &&
            z1 in (8.5f * TILE_SIZE)..(14.5f * TILE_SIZE) &&
            z2 in (8.5f * TILE_SIZE)..(14.5f * TILE_SIZE)
    }

    fun decorHalfExtents(kind: DecorKind, yaw: Float, fallbackRadius: Float): Pair<Float, Float> {
        val (baseHx, baseHz) = when (kind) {
            DecorKind.ROYAL_BED -> 0.72f to 0.94f
            DecorKind.BUNK_BED -> 0.48f to 0.90f
            DecorKind.NOSFERATU_COFFIN -> 0.56f to 1.08f
            DecorKind.GRAND_PIANO -> 0.92f to 1.05f
            DecorKind.GOTHIC_FIREPLACE -> 1.05f to 0.52f
            DecorKind.ELECTRIC_FENCE_CONDUIT -> 0.0f to 0.0f
            DecorKind.VELVET_SOFA -> 0.76f to 0.36f
            DecorKind.STUDY_DESK -> 0.68f to 0.36f
            DecorKind.INTERROGATION_TABLE -> 0.78f to 0.46f
            DecorKind.RECEPTION_COUNTER -> 0.92f to 0.40f
            DecorKind.CONTROL_MONITOR_WALL -> 1.10f to 0.34f
            DecorKind.ARCHIVE_RACK -> 0.76f to 0.32f
            DecorKind.CRYPT_SARCOPHAGUS -> 0.48f to 0.92f
            DecorKind.TOILET_PORCELAIN -> 0.28f to 0.34f
            DecorKind.SINK_VANITY -> 0.44f to 0.28f
            DecorKind.BATHTUB -> 0.84f to 0.44f
            DecorKind.STONE_FOUNTAIN -> 0.98f to 0.98f
            DecorKind.PARK_BENCH -> 0.76f to 0.32f
            DecorKind.GARGOYLE_STATUE -> 0.46f to 0.46f
            DecorKind.WEEPING_TREE -> 0.54f to 0.54f
            DecorKind.KITCHEN_STOVE -> 0.64f to 0.36f
            DecorKind.PRISON_COT -> 0.44f to 0.78f
            DecorKind.ARMCHAIR -> 0.38f to 0.38f
            DecorKind.GRANDFATHER_CLOCK -> 0.36f to 0.28f
            DecorKind.SIDE_TABLE -> 0.34f to 0.34f
            DecorKind.WOOD_CRATE -> 0.42f to 0.42f
            DecorKind.WINE_BARREL -> 0.34f to 0.34f
            DecorKind.FLOOR_CANDELABRA -> 0.26f to 0.26f
            DecorKind.GOTHIC_PILLAR -> 0.34f to 0.34f
            else -> fallbackRadius to fallbackRadius
        }
        val swap = kotlin.math.abs(sin(yaw)) > 0.7f
        return if (swap) (baseHz to baseHx) else (baseHx to baseHz)
    }

    /** Automatically resolves floor handoff when walking across Staircase B (Floor 1 <-> Floor 2). */
    fun resolveFloorTransition(currentFloor: Int, wx: Float, wz: Float): Int {
        val (tx, tz) = worldToTile(wx, wz)
        if (currentFloor == FLOOR_MAIN && isStairBTile(tx, tz) && wz < 10.45f * TILE_SIZE) return FLOOR_KINGS
        if (currentFloor == FLOOR_KINGS && isStairBTile(tx, tz) && wz > 12.55f * TILE_SIZE) return FLOOR_MAIN
        return currentFloor
    }

    // --- STRICT ZONE BOUNDARIES FOR THE 3 BETA 0.10 CHARACTERS ---
    fun isInMineZone(floor: Int, wx: Float, wz: Float): Boolean = false
    fun isInMineTile(floor: Int, tx: Int, tz: Int): Boolean = false
    fun isInLabZone(floor: Int, wx: Float, wz: Float): Boolean = false
    fun isInCookZone(floor: Int, tx: Int, tz: Int): Boolean = false

    /** Main Manor interior tiles (Nosferatu territory — Floors 1 & 2, NEVER Front Garden or Annex!). */
    fun isInManorTile(floor: Int, tx: Int, tz: Int): Boolean = when (floor) {
        FLOOR_MAIN -> tx in 1..19 && tz in 7..23
        FLOOR_KINGS -> tx in 1..19 && tz in 7..23
        else -> false
    }

    /** Front Garden tiles (Skeleton territory ONLY — north exterior yard). */
    fun isInFrontGardenTile(floor: Int, tx: Int, tz: Int): Boolean =
        floor == FLOOR_MAIN && tx in 1..22 && tz in 1..5

    /** Separate Outdoor Annex Building + Annex Courtyard Garden (Worker Dwarf territory ONLY!). */
    fun isInGuestHouseTile(floor: Int, tx: Int, tz: Int): Boolean =
        floor == FLOOR_MAIN && (
            (tx in 24..33 && tz in 13..23) ||
                (tx in 30..34 && tz in 7..12)
            )

    fun isInGuestHouseZone(floor: Int, wx: Float, wz: Float): Boolean {
        val (tx, tz) = worldToTile(wx, wz)
        return isInGuestHouseTile(floor, tx, tz)
    }

    fun isInOutdoorTile(floor: Int, tx: Int, tz: Int): Boolean =
        floor == FLOOR_MAIN && (
            (tz in 1..5 && tx in 1..34) ||
                (tz in 6..24 && tx in 21..22) ||
                (tz in 7..12 && tx in 30..34)
            )

    fun isInOutdoorZone(floor: Int, wx: Float, wz: Float): Boolean {
        val (tx, tz) = worldToTile(wx, wz)
        return isInOutdoorTile(floor, tx, tz)
    }

    fun isInGardenZone(floor: Int, wx: Float, wz: Float): Boolean = isInOutdoorZone(floor, wx, wz)

    fun roomKeyAt(floor: Int, wx: Float, wz: Float): String {
        val (tx, tz) = worldToTile(wx, wz)
        return when (floor) {
            FLOOR_MAIN -> when {
                tx in 1..22 && tz in 0..5 -> "front_garden"
                tx in 24..28 && tz in 6..10 -> "generator_room"
                tx in 29..34 && tz in 1..12 -> "annex_garden"
                tx in 21..22 && tz in 6..24 -> "courtyard"
                tx in 24..27 && tz in 16..18 -> "annex_worker_1"
                tx in 24..27 && tz in 20..23 -> "annex_worker_2"
                tx in 31..33 && tz in 16..18 -> "annex_guest_1"
                tx in 31..33 && tz in 20..20 -> "annex_guest_2"
                tx in 31..33 && tz in 22..23 -> "annex_locked"
                tx in 24..33 && tz in 13..23 -> "annex_hall"
                tx in 1..5 && tz in 7..11 -> "grand_library"
                tx in 1..5 && tz in 13..17 -> "piano_room"
                tx in 1..5 && tz in 19..23 -> "start_bedroom"
                tx in 7..9 && tz in 17..19 -> "storage_b"
                tx in 7..13 && tz in 17..23 -> "fireplace_room"
                tx in 15..19 && tz in 7..10 -> "royal_kitchen"
                tx in 15..19 && tz in 12..15 -> "dining_a"
                tx in 15..19 && tz in 17..19 -> "dining_b"
                tx in 15..19 && tz in 21..23 -> "surveillance_room"
                else -> "grand_main_hall"
            }
            FLOOR_KINGS -> when {
                tx in 1..5 && tz in 7..12 -> "f2_bedroom_west"
                tx in 1..5 && tz in 14..18 -> "f2_west_study"
                tx in 1..5 && tz in 20..23 -> "beta_west_wing"
                tx in 15..19 && tz in 7..12 -> "nosferatu_chamber"
                tx in 15..19 && tz in 14..18 -> "f2_bedroom_east"
                tx in 15..19 && tz in 20..23 -> "beta_east_wing"
                tx in 7..13 && tz in 19..23 -> "f2_reading_nook"
                else -> "kings_promenade"
            }
            else -> "grand_main_hall"
        }
    }

    fun roomNameAt(floor: Int, wx: Float, wz: Float): String = when (roomKeyAt(floor, wx, wz)) {
        "front_garden" -> "الحديقة الأمامية"
        "generator_room" -> "غرفة المولد"
        "annex_garden" -> "حديقة المبنى الخارجي"
        "courtyard" -> "ساحة المبنى الخارجي"
        "annex_worker_1" -> "غرفة العمال #1"
        "annex_worker_2" -> "غرفة العمال #2"
        "annex_guest_1" -> "غرفة الضيوف #1"
        "annex_guest_2" -> "غرفة الضيوف #2"
        "annex_locked" -> "غرفة مغلقة"
        "annex_hall" -> "ممر المبنى الخارجي"
        "grand_library" -> "المكتبة"
        "piano_room" -> "غرفة البيانو"
        "start_bedroom" -> "غرفة النوم"
        "storage_b" -> "المخزن الصغير B"
        "fireplace_room" -> "غرفة المدفأة"
        "royal_kitchen" -> "المطبخ"
        "dining_a" -> "غرفة الطعام #1"
        "dining_b" -> "غرفة الطعام #2"
        "surveillance_room" -> "غرفة المراقبة"
        "f2_bedroom_west" -> "غرفة نوم غربية"
        "f2_west_study" -> "مكتب الطابق الثاني"
        "nosferatu_chamber" -> "غرفة نوسفراتو"
        "f2_bedroom_east" -> "غرفة نوم شرقية"
        "f2_reading_nook" -> "رواق القراءة"
        "kings_promenade" -> "ممر الطابق الثاني"
        "beta_west_wing", "beta_east_wing" -> "غرفة مغلقة"
        else -> "القاعة الرئيسية"
    }

    // --- DOORS (EXACT GRID COORDINATE MATCHING) ---
    fun initialDoors(): List<DoorState> {
        fun door(
            id: DoorId, floor: Int, gx: Int, gz: Int, nameAr: String,
            vertical: Boolean, key: ItemId? = null, locked: Boolean = false,
            ironBars: Boolean = false, metalBarred: Boolean = false,
            mountainGate: Boolean = false, betaLocked: Boolean = false,
            electricFence: Boolean = false
        ) = DoorState(
            id = id, floor = floor, gridX = gx, gridZ = gz, nameAr = nameAr,
            isVerticalAxis = vertical, requiredKey = key, isLocked = locked,
            isIronBars = ironBars, isMetalBarred = metalBarred,
            isMountainGate = mountainGate, isBetaLocked = betaLocked,
            isElectricFence = electricFence
        )

        return listOf(
            // Escape Gate + Electric Fence (Front Garden)
            door(DoorId.MOUNTAIN_EXIT_GATE, FLOOR_MAIN, 9, 0, "بوابة الهروب الرئيسية", false, ItemId.MOUNTAIN_GATE_KEY, locked = true, ironBars = true, mountainGate = true),
            door(DoorId.ELECTRIC_FENCE_GATE, FLOOR_MAIN, 9, 2, "السياج الكهربائي", false, ItemId.MECHANICAL_HANDLE, locked = true, ironBars = true, electricFence = true),

            // Floor 1 — Main Manor Doors
            door(DoorId.GARDEN_SERVICE_DOOR, FLOOR_MAIN, 9, 6, "الباب الأمامي للحديقة", false),
            door(DoorId.WEST_LIBRARY_DOOR, FLOOR_MAIN, 6, 9, "باب المكتبة", true, ItemId.LIBRARY_KEY, locked = true),
            door(DoorId.PIANO_ROOM_DOOR, FLOOR_MAIN, 6, 15, "باب غرفة البيانو", true),
            door(DoorId.START_BEDROOM_DOOR, FLOOR_MAIN, 6, 21, "باب غرفة البداية", true),
            door(DoorId.STORAGE_B_DOOR, FLOOR_MAIN, 8, 16, "باب المخزن الصغير B", false, ItemId.STORAGE_B_KEY, locked = true),
            door(DoorId.FIREPLACE_ROOM_DOOR, FLOOR_MAIN, 12, 16, "باب غرفة المدفأة", false),
            door(DoorId.KITCHEN_DOOR, FLOOR_MAIN, 14, 8, "باب المطبخ", true),
            door(DoorId.DINING_A_DOOR, FLOOR_MAIN, 14, 13, "باب غرفة الطعام #1", true),
            door(DoorId.DINING_B_DOOR, FLOOR_MAIN, 14, 18, "باب غرفة الطعام #2", true, ItemId.RUSTED_CROWBAR, locked = true, metalBarred = true),
            door(DoorId.SURVEILLANCE_DOOR, FLOOR_MAIN, 14, 22, "باب غرفة المراقبة", true),
            door(DoorId.MANOR_EAST_GARDEN_DOOR, FLOOR_MAIN, 20, 13, "باب ساحة المبنى الخارجي", true),

            // Floor 1 — Generator Room & Separate Outdoor Annex Building
            door(DoorId.GENERATOR_ROOM_DOOR, FLOOR_MAIN, 26, 6, "باب غرفة المولد", false),
            door(DoorId.ANNEX_FRONT_DOOR, FLOOR_MAIN, 23, 14, "مدخل المبنى الخارجي", true),
            door(DoorId.ANNEX_WORKER_1_DOOR, FLOOR_MAIN, 28, 17, "باب غرفة العمال #1", true, ItemId.RUSTED_CROWBAR, locked = true, metalBarred = true),
            door(DoorId.ANNEX_WORKER_2_DOOR, FLOOR_MAIN, 28, 21, "باب غرفة العمال #2", true, ItemId.RUSTED_CROWBAR, locked = true, metalBarred = true),
            door(DoorId.ANNEX_GUEST_1_DOOR, FLOOR_MAIN, 30, 17, "باب غرفة الضيوف #1", true),
            door(DoorId.ANNEX_GUEST_2_DOOR, FLOOR_MAIN, 30, 20, "باب غرفة الضيوف #2", true),
            door(DoorId.ANNEX_LOCKED_DOOR, FLOOR_MAIN, 30, 23, "غرفة مغلقة", true, betaLocked = true),

            // Floor 2 — Second Floor (Bedrooms, Nosferatu Chamber, 2 Locked Rooms)
            door(DoorId.F2_BEDROOM_WEST_DOOR, FLOOR_KINGS, 6, 9, "باب غرفة النوم الغربية", true),
            door(DoorId.ASSISTANT_CHAMBER_DOOR, FLOOR_KINGS, 6, 16, "باب مكتب الطابق الثاني", true),
            door(DoorId.BETA_DOOR_1, FLOOR_KINGS, 6, 21, "غرفة مغلقة", true, betaLocked = true),
            door(DoorId.NOSFERATU_CHAMBER_DOOR, FLOOR_KINGS, 14, 10, "باب غرفة نوسفراتو", true),
            door(DoorId.F2_BEDROOM_EAST_DOOR, FLOOR_KINGS, 14, 16, "باب غرفة النوم الشرقية", true),
            door(DoorId.BETA_DOOR_2, FLOOR_KINGS, 14, 21, "غرفة مغلقة", true, betaLocked = true)
        )
    }

    // --- DINING TABLES, BOOKSHELVES & CHANDELIERS ---
    val DINING_TABLES: List<DiningTableSpec> = listOf(
        DiningTableSpec(FLOOR_MAIN, tileCenter(17, 13).first + 0.15f, tileCenter(17, 13).second + 0.15f, 1.45f, 2.75f, true),
        DiningTableSpec(FLOOR_MAIN, tileCenter(17, 18).first + 0.15f, tileCenter(17, 18).second, 1.40f, 2.30f, false)
    )

    val BOOKSHELVES: List<BookshelfSpec> = listOf(
        BookshelfSpec(FLOOR_MAIN, 1.25f * TILE_SIZE, 8.6f * TILE_SIZE, 0.44f, 1.90f),
        BookshelfSpec(FLOOR_MAIN, 1.25f * TILE_SIZE, 10.6f * TILE_SIZE, 0.44f, 1.70f),
        BookshelfSpec(FLOOR_MAIN, 4.8f * TILE_SIZE, 7.25f * TILE_SIZE, 1.65f, 0.44f),
        BookshelfSpec(FLOOR_KINGS, 1.25f * TILE_SIZE, 16.5f * TILE_SIZE, 0.44f, 1.85f)
    )

    val CHANDELIERS: List<ChandelierSpec> = listOf(
        ChandelierSpec(FLOOR_MAIN, tileCenter(10, 8).first, tileCenter(10, 8).second, 1.05f),
        ChandelierSpec(FLOOR_MAIN, tileCenter(10, 21).first, tileCenter(10, 21).second, 0.78f),
        ChandelierSpec(FLOOR_MAIN, tileCenter(17, 13).first, tileCenter(17, 13).second, 0.85f),
        ChandelierSpec(FLOOR_KINGS, tileCenter(10, 15).first, tileCenter(10, 15).second, 0.92f),
        ChandelierSpec(FLOOR_KINGS, tileCenter(17, 10).first, tileCenter(17, 10).second, 0.78f)
    )

    // --- NON-OVERLAPPING, ZERO-CROSS, WALL-FLUSH DECOR PROPS ---
    val DECOR_PROPS: List<DecorProp> by lazy {
        val list = mutableListOf<DecorProp>()
        fun prop(id: String, floor: Int, tx: Int, tz: Int, kind: DecorKind, ox: Float = 0f, oz: Float = 0f, yaw: Float = 0f, rad: Float = 0.42f) {
            val (x, z) = tileCenter(tx, tz)
            list += DecorProp(id, floor, kind, x + ox, z + oz, yaw, rad)
        }

        // === FLOOR 1: FRONT GARDEN (Electric Fence Conduit + Statues + Trees) ===
        prop("fg_statue_l", FLOOR_MAIN, 5, 4, DecorKind.NOSFERATU_STATUE_1, yaw = 0.35f, rad = 0.65f)
        prop("fg_statue_r", FLOOR_MAIN, 14, 4, DecorKind.NOSFERATU_STATUE_3, yaw = -0.35f, rad = 0.65f)
        prop("fg_tree_1", FLOOR_MAIN, 2, 2, DecorKind.WEEPING_TREE, rad = 0.54f)
        prop("fg_tree_2", FLOOR_MAIN, 17, 2, DecorKind.GARDEN_TREE, rad = 0.54f)
        prop("fg_tree_3", FLOOR_MAIN, 21, 2, DecorKind.WEEPING_TREE, rad = 0.54f)
        prop("fg_bush_1", FLOOR_MAIN, 4, 5, DecorKind.GARDEN_BUSH, rad = 0.38f)
        prop("fg_bush_2", FLOOR_MAIN, 16, 5, DecorKind.GARDEN_BUSH, rad = 0.38f)
        prop("fg_bench_1", FLOOR_MAIN, 13, 2, DecorKind.PARK_BENCH, yaw = 0f, rad = 0.40f)
        // Electric power conduit running along the north garden from Generator (26,6) -> Fence Gate (9,2)
        prop("fg_conduit_1", FLOOR_MAIN, 18, 2, DecorKind.ELECTRIC_FENCE_CONDUIT, yaw = PI.toFloat() * 0.5f, rad = 0f)
        prop("fg_conduit_2", FLOOR_MAIN, 25, 4, DecorKind.ELECTRIC_FENCE_CONDUIT, yaw = 0f, rad = 0f)

        // === FLOOR 1: STARTING BEDROOM (1..5, 19..23) ===
        prop("f1_start_bed", FLOOR_MAIN, 1, 22, DecorKind.ROYAL_BED, ox = 0.15f, oz = -0.15f, yaw = PI.toFloat() * 0.5f, rad = 0.72f)
        prop("f1_start_rug", FLOOR_MAIN, 3, 21, DecorKind.CRIMSON_RUG, rad = 0f)
        prop("f1_start_clock", FLOOR_MAIN, 1, 19, DecorKind.GRANDFATHER_CLOCK, ox = -0.62f, yaw = PI.toFloat() * 0.5f, rad = 0.30f)

        // === FLOOR 1: PIANO ROOM (1..5, 13..17) — GRAND PIANO SETPIECE! ===
        prop("f1_grand_piano", FLOOR_MAIN, 3, 15, DecorKind.GRAND_PIANO, ox = -0.35f, oz = -0.10f, yaw = PI.toFloat() * 0.5f, rad = 0.90f)
        prop("f1_piano_sofa", FLOOR_MAIN, 1, 16, DecorKind.VELVET_SOFA, ox = -0.45f, oz = 0.35f, yaw = PI.toFloat() * 0.5f, rad = 0.44f)
        prop("f1_piano_candel", FLOOR_MAIN, 5, 13, DecorKind.FLOOR_CANDELABRA, ox = 0.45f, oz = -0.45f, rad = 0.24f)
        prop("f1_piano_rug", FLOOR_MAIN, 3, 15, DecorKind.CRIMSON_RUG, rad = 0f)

        // === FLOOR 1: LIBRARY (1..5, 7..11) ===
        prop("f1_lib_desk", FLOOR_MAIN, 3, 9, DecorKind.STUDY_DESK, yaw = 0f, rad = 0.50f)
        prop("f1_lib_chair", FLOOR_MAIN, 3, 10, DecorKind.ARMCHAIR, oz = -0.25f, yaw = PI.toFloat(), rad = 0.34f)
        prop("f1_lib_rug", FLOOR_MAIN, 3, 9, DecorKind.CRIMSON_RUG, rad = 0f)

        // === FLOOR 1: GRAND ATRIUM (7..13, 7..15) ===
        prop("f1_atrium_rug", FLOOR_MAIN, 10, 8, DecorKind.CRIMSON_RUG, rad = 0f)
        prop("f1_pillar_nw", FLOOR_MAIN, 7, 7, DecorKind.GOTHIC_PILLAR, ox = -0.45f, oz = -0.45f, rad = 0.34f)
        prop("f1_pillar_ne", FLOOR_MAIN, 13, 7, DecorKind.GOTHIC_PILLAR, ox = 0.45f, oz = -0.45f, rad = 0.34f)
        prop("f1_clock_atrium", FLOOR_MAIN, 13, 11, DecorKind.GRANDFATHER_CLOCK, ox = 0.62f, yaw = -PI.toFloat() * 0.5f, rad = 0.30f)
        prop("f1_candel_atrium", FLOOR_MAIN, 7, 13, DecorKind.FLOOR_CANDELABRA, ox = -0.50f, rad = 0.24f)

        // === FLOOR 1: STORAGE B (7..9, 17..19) ===
        prop("f1_stor_crate", FLOOR_MAIN, 7, 19, DecorKind.WOOD_CRATE, ox = -0.35f, oz = 0.35f, rad = 0.40f)
        prop("f1_stor_barrel", FLOOR_MAIN, 9, 17, DecorKind.WINE_BARREL, ox = 0.35f, oz = -0.35f, rad = 0.32f)

        // === FLOOR 1: FIREPLACE ROOM (11..13, 17..23 + 7..10, 20..23) — GOTHIC HEARTH! ===
        prop("f1_fireplace", FLOOR_MAIN, 10, 23, DecorKind.GOTHIC_FIREPLACE, oz = 0.56f, yaw = PI.toFloat(), rad = 0.54f)
        prop("f1_fire_sofa", FLOOR_MAIN, 10, 21, DecorKind.VELVET_SOFA, oz = -0.10f, yaw = 0f, rad = 0.44f)
        prop("f1_fire_chair_l", FLOOR_MAIN, 8, 22, DecorKind.ARMCHAIR, ox = -0.2f, yaw = PI.toFloat() * 0.5f, rad = 0.34f)
        prop("f1_fire_chair_r", FLOOR_MAIN, 12, 22, DecorKind.ARMCHAIR, ox = 0.2f, yaw = -PI.toFloat() * 0.5f, rad = 0.34f)
        prop("f1_fire_rug", FLOOR_MAIN, 10, 22, DecorKind.CRIMSON_RUG, rad = 0f)
        prop("f1_fire_paint", FLOOR_MAIN, 13, 21, DecorKind.WALL_PAINTING, ox = 0.96f, yaw = -PI.toFloat() * 0.5f, rad = 0f)

        // === FLOOR 1: KITCHEN (15..19, 7..10) ===
        prop("f1_kitch_stove", FLOOR_MAIN, 19, 8, DecorKind.KITCHEN_STOVE, ox = 0.55f, yaw = -PI.toFloat() * 0.5f, rad = 0.42f)
        prop("f1_kitch_barrel", FLOOR_MAIN, 19, 10, DecorKind.WINE_BARREL, ox = 0.40f, oz = 0.35f, rad = 0.32f)
        prop("f1_kitch_crate", FLOOR_MAIN, 15, 10, DecorKind.WOOD_CRATE, ox = -0.35f, oz = 0.35f, rad = 0.40f)

        // === FLOOR 1: DINING A & B ===
        prop("f1_dina_paint", FLOOR_MAIN, 17, 12, DecorKind.WALL_PAINTING, oz = -0.96f, yaw = 0f, rad = 0f)
        prop("f1_dina_candel", FLOOR_MAIN, 19, 15, DecorKind.FLOOR_CANDELABRA, ox = 0.48f, oz = 0.40f, rad = 0.24f)
        prop("f1_dinb_candel", FLOOR_MAIN, 19, 17, DecorKind.FLOOR_CANDELABRA, ox = 0.48f, oz = -0.40f, rad = 0.24f)

        // === FLOOR 1: SURVEILLANCE ROOM (15..19, 21..23) ===
        prop("f1_surv_wall", FLOOR_MAIN, 17, 23, DecorKind.CONTROL_MONITOR_WALL, oz = 0.62f, yaw = PI.toFloat(), rad = 0.44f)
        prop("f1_surv_chair", FLOOR_MAIN, 17, 22, DecorKind.ARMCHAIR, oz = -0.15f, yaw = 0f, rad = 0.34f)
        prop("f1_surv_rack", FLOOR_MAIN, 19, 21, DecorKind.ARCHIVE_RACK, ox = 0.56f, yaw = -PI.toFloat() * 0.5f, rad = 0.36f)

        // === FLOOR 1: ANNEX ENCLOSED GARDEN (30..34, 7..12) ===
        prop("ag_fountain", FLOOR_MAIN, 32, 9, DecorKind.STONE_FOUNTAIN, rad = 0.98f)
        prop("ag_tree_1", FLOOR_MAIN, 34, 7, DecorKind.WEEPING_TREE, ox = -0.2f, rad = 0.50f)
        prop("ag_bench_1", FLOOR_MAIN, 30, 11, DecorKind.PARK_BENCH, ox = 0.3f, yaw = 0.6f, rad = 0.36f)
        prop("ag_garg_1", FLOOR_MAIN, 30, 7, DecorKind.GARGOYLE_STATUE, yaw = 0.4f, rad = 0.42f)

        // === FLOOR 1: ANNEX ROOMS (Workers & Guests) ===
        prop("ax_w1_bunk", FLOOR_MAIN, 24, 17, DecorKind.BUNK_BED, ox = -0.35f, yaw = 0f, rad = 0.46f)
        prop("ax_w2_bunk", FLOOR_MAIN, 24, 22, DecorKind.BUNK_BED, ox = -0.35f, yaw = 0f, rad = 0.46f)
        prop("ax_w2_crate", FLOOR_MAIN, 27, 23, DecorKind.WOOD_CRATE, ox = 0.30f, oz = 0.35f, rad = 0.40f)
        prop("ax_g1_bed", FLOOR_MAIN, 33, 17, DecorKind.ROYAL_BED, ox = 0.05f, yaw = -PI.toFloat() * 0.5f, rad = 0.72f)
        prop("ax_g1_rug", FLOOR_MAIN, 31, 17, DecorKind.CRIMSON_RUG, rad = 0f)
        prop("ax_g2_rug", FLOOR_MAIN, 32, 20, DecorKind.CRIMSON_RUG, rad = 0f)
        prop("ax_hall_desk", FLOOR_MAIN, 26, 13, DecorKind.RECEPTION_COUNTER, oz = -0.45f, yaw = 0f, rad = 0.46f)

        // === FLOOR 2: NOSFERATU'S CHAMBER (15..19, 7..12) — DARK-WOOD COFFIN (ZERO CROSSES!) ===
        prop("f2_nosf_coffin", FLOOR_KINGS, 18, 9, DecorKind.NOSFERATU_COFFIN, ox = 0.55f, oz = 0.0f, yaw = -PI.toFloat() * 0.5f, rad = 0.65f)
        prop("f2_nosf_rug", FLOOR_KINGS, 17, 10, DecorKind.CRIMSON_RUG, rad = 0f)
        prop("f2_nosf_candel_1", FLOOR_KINGS, 19, 7, DecorKind.FLOOR_CANDELABRA, ox = 0.45f, oz = -0.45f, rad = 0.24f)
        prop("f2_nosf_candel_2", FLOOR_KINGS, 19, 12, DecorKind.FLOOR_CANDELABRA, ox = 0.45f, oz = 0.45f, rad = 0.24f)
        prop("f2_nosf_chair", FLOOR_KINGS, 16, 7, DecorKind.ARMCHAIR, oz = -0.42f, yaw = 0f, rad = 0.34f)
        // Strictly NO painting near doorway (14,10) and strictly ZERO crosses in chamber!

        // === FLOOR 2: WEST BEDROOM (1..5, 7..12) ===
        prop("f2_wbed_bed", FLOOR_KINGS, 2, 8, DecorKind.ROYAL_BED, ox = -0.25f, oz = -0.15f, yaw = 0f, rad = 0.72f)
        prop("f2_wbed_rug", FLOOR_KINGS, 3, 10, DecorKind.CRIMSON_RUG, rad = 0f)
        prop("f2_wbed_paint", FLOOR_KINGS, 3, 7, DecorKind.WALL_PAINTING, oz = -0.96f, yaw = 0f, rad = 0f)

        // === FLOOR 2: WEST STUDY (1..5, 14..18 — RED SAFE ROOM) ===
        prop("f2_study_desk", FLOOR_KINGS, 3, 16, DecorKind.STUDY_DESK, yaw = 0f, rad = 0.48f)
        prop("f2_study_rug", FLOOR_KINGS, 3, 16, DecorKind.CRIMSON_RUG, rad = 0f)

        // === FLOOR 2: EAST BEDROOM (15..19, 14..18) ===
        prop("f2_ebed_bed", FLOOR_KINGS, 18, 17, DecorKind.ROYAL_BED, ox = 0.25f, yaw = -PI.toFloat() * 0.5f, rad = 0.72f)
        prop("f2_ebed_rug", FLOOR_KINGS, 17, 16, DecorKind.CRIMSON_RUG, rad = 0f)

        // === FLOOR 2: SOUTH READING NOOK (7..13, 19..23) ===
        prop("f2_nook_sofa", FLOOR_KINGS, 10, 22, DecorKind.VELVET_SOFA, oz = 0.35f, yaw = PI.toFloat(), rad = 0.44f)
        prop("f2_nook_clock", FLOOR_KINGS, 13, 20, DecorKind.GRANDFATHER_CLOCK, ox = 0.62f, yaw = -PI.toFloat() * 0.5f, rad = 0.30f)
        prop("f2_nook_candel", FLOOR_KINGS, 7, 23, DecorKind.FLOOR_CANDELABRA, ox = -0.45f, oz = 0.45f, rad = 0.24f)
        prop("f2_nook_rug", FLOOR_KINGS, 10, 21, DecorKind.CRIMSON_RUG, rad = 0f)

        list
    }

    val STATIC_COLLIDERS: List<StaticCollider> by lazy {
        val cols = mutableListOf<StaticCollider>()
        for (dt in DINING_TABLES) {
            cols += StaticCollider(dt.floor, dt.cx - dt.width * 0.46f, dt.cx + dt.width * 0.46f, dt.cz - dt.length * 0.46f, dt.cz + dt.length * 0.46f)
        }
        for (b in BOOKSHELVES) {
            cols += StaticCollider(b.floor, b.x - b.sx * 0.48f, b.x + b.sx * 0.48f, b.z - b.sz * 0.48f, b.z + b.sz * 0.48f)
        }
        val (gx, gz) = tileCenter(GIANT_GENERATOR_TILE.first, GIANT_GENERATOR_TILE.second)
        cols += StaticCollider(FLOOR_MAIN, gx - 1.32f, gx + 1.32f, gz - 0.88f, gz + 0.88f)

        for (dp in DECOR_PROPS) {
            if (dp.colliderRadius <= 0.01f) continue
            val (hx, hz) = decorHalfExtents(dp.kind, dp.yaw, dp.colliderRadius)
            if (hx <= 0.01f || hz <= 0.01f) continue
            cols += StaticCollider(dp.floor, dp.x - hx, dp.x + hx, dp.z - hz, dp.z + hz)
        }
        for (f in initialFurniture()) {
            if (f.kind == FurnitureKind.CLUE_PAINTING || f.kind == FurnitureKind.BETA_DOOR_SIGN ||
                f.kind == FurnitureKind.NOTE_STAND || f.kind == FurnitureKind.ALPHA2_SIGN ||
                f.kind == FurnitureKind.GIANT_GENERATOR
            ) continue
            val r = when (f.kind) {
                FurnitureKind.CABINET, FurnitureKind.BOOKSHELF_SECRET, FurnitureKind.SECURITY_CONSOLE -> 0.42f
                FurnitureKind.SAFE, FurnitureKind.RED_SAFE, FurnitureKind.BLUE_SAFE,
                FurnitureKind.GREEN_SAFE, FurnitureKind.LAB_SAFE -> 0.40f
                FurnitureKind.FILING_CABINET -> 0.36f
                else -> 0.34f
            }
            cols += StaticCollider(f.floor, f.worldX - r, f.worldX + r, f.worldZ - r, f.worldZ + r)
        }
        for (h in initialHidingSpots()) {
            cols += StaticCollider(h.floor, h.worldX - 0.46f, h.worldX + 0.46f, h.worldZ - 0.46f, h.worldZ + 0.46f)
        }
        cols
    }

    // --- INTERACTIVE FURNITURE, 3 COLORED SAFES & SURVEILLANCE CONSOLE ---
    fun initialFurniture(): List<InteractiveFurniture> {
        fun furn(
            id: String, floor: Int, tx: Int, tz: Int, kind: FurnitureKind, nameAr: String,
            ox: Float = 0f, oz: Float = 0f, yaw: Float = 0f,
            reqItem: ItemId? = null, noteAr: String = ""
        ): InteractiveFurniture {
            val (x, z) = tileCenter(tx, tz)
            val baseY = floorBaseY(floor)
            val itemY = when (kind) {
                FurnitureKind.NOTE_STAND -> baseY + 1.05f
                else -> baseY + 0.85f
            }
            return InteractiveFurniture(
                id = id, floor = floor, kind = kind, nameAr = nameAr,
                worldX = x + ox, worldY = itemY, worldZ = z + oz, facingYaw = yaw,
                requiredItem = reqItem, noteTextAr = noteAr
            )
        }

        return listOf(
            // Floor 1 — Main Manor
            furn("f1_start_drawer", FLOOR_MAIN, 5, 23, FurnitureKind.DRAWER, "درج غرفة البداية", oz = 0.56f, yaw = PI.toFloat()),
            furn("f1_lib_safe_blue", FLOOR_MAIN, 2, 7, FurnitureKind.BLUE_SAFE, "الخزنة الزرقاء", oz = -0.56f, yaw = 0f, reqItem = ItemId.BLUE_KEY),
            furn("f1_lib_drawer", FLOOR_MAIN, 5, 11, FurnitureKind.DRAWER, "درج المكتبة", ox = 0.54f, oz = 0.35f, yaw = -PI.toFloat() * 0.5f),
            furn("f1_storage_b_cab", FLOOR_MAIN, 7, 17, FurnitureKind.CABINET, "خزانة المخزن B", ox = -0.45f, oz = -0.35f, yaw = PI.toFloat() * 0.5f),
            furn("f1_storage_b_drawer", FLOOR_MAIN, 8, 19, FurnitureKind.DRAWER, "درج المخزن B", oz = 0.56f, yaw = PI.toFloat()),
            furn("f1_fire_drawer", FLOOR_MAIN, 7, 23, FurnitureKind.DRAWER, "درج غرفة المدفأة", ox = -0.52f, oz = 0.45f, yaw = PI.toFloat()),
            furn("f1_kitchen_cab", FLOOR_MAIN, 15, 7, FurnitureKind.CABINET, "خزانة المطبخ", oz = -0.56f, yaw = 0f),
            furn("f1_dining_a_cab", FLOOR_MAIN, 19, 12, FurnitureKind.CABINET, "خزانة غرفة الطعام #1", ox = 0.54f, oz = -0.38f, yaw = -PI.toFloat() * 0.5f),
            furn("f1_dining_b_chest", FLOOR_MAIN, 15, 19, FurnitureKind.CHEST, "صندوق غرفة الطعام #2", ox = -0.40f, oz = 0.45f, yaw = PI.toFloat() * 0.5f),

            // Floor 1 — Surveillance Room (Alpha 2 plans CRT console)
            furn("f1_surv_console", FLOOR_MAIN, 15, 23, FurnitureKind.SECURITY_CONSOLE, "جهاز المراقبة", oz = 0.45f, yaw = PI.toFloat(), noteAr = "تقرير شاشات المراقبة"),
            furn("f1_surv_drawer", FLOOR_MAIN, 15, 21, FurnitureKind.DRAWER, "درج المراقبة", oz = -0.54f, yaw = 0f),
            furn("f1_surv_cab", FLOOR_MAIN, 19, 23, FurnitureKind.CABINET, "خزانة المراقبة", ox = 0.48f, oz = 0.45f, yaw = -PI.toFloat() * 0.5f),

            // Floor 1 — Outdoor Generator Engine (Fuse -> Powers Electric Fence!)
            furn("f1_giant_generator", FLOOR_MAIN, 26, 8, FurnitureKind.GIANT_GENERATOR, "محرك المولد الكهربائي", yaw = 0f),

            // Floor 1 — Separate Outdoor Annex Building (GREEN_SAFE + Workers' & Guests' containers)
            furn("annex_guest1_drawer", FLOOR_MAIN, 32, 16, FurnitureKind.DRAWER, "درج غرفة الضيوف #1", oz = -0.56f, yaw = 0f),
            furn("annex_safe_green", FLOOR_MAIN, 33, 20, FurnitureKind.GREEN_SAFE, "الخزنة الخضراء", ox = 0.50f, yaw = -PI.toFloat() * 0.5f, reqItem = ItemId.GREEN_KEY),
            furn("annex_worker1_cab", FLOOR_MAIN, 27, 16, FurnitureKind.CABINET, "خزانة العمال #1", ox = 0.45f, oz = -0.35f, yaw = -PI.toFloat() * 0.5f),
            furn("annex_worker2_chest", FLOOR_MAIN, 25, 23, FurnitureKind.CHEST, "صندوق العمال #2", oz = 0.45f, yaw = PI.toFloat()),

            // Floor 2 — Second Floor (Nosferatu Chamber + RED_SAFE + Upper Bedrooms)
            furn("f2_nosf_drawer", FLOOR_KINGS, 15, 12, FurnitureKind.DRAWER, "درج غرفة نوسفراتو", oz = 0.56f, yaw = PI.toFloat()),
            furn("f2_west_bed_drawer", FLOOR_KINGS, 5, 7, FurnitureKind.DRAWER, "درج النوم الغربية", ox = 0.48f, oz = -0.45f, yaw = -PI.toFloat() * 0.5f),
            furn("f2_red_safe", FLOOR_KINGS, 4, 14, FurnitureKind.RED_SAFE, "الخزنة الحمراء", oz = -0.56f, yaw = 0f, reqItem = ItemId.RED_KEY),
            furn("f2_east_bed_drawer", FLOOR_KINGS, 19, 14, FurnitureKind.DRAWER, "درج النوم الشرقية", ox = 0.45f, oz = -0.45f, yaw = -PI.toFloat() * 0.5f),
            furn("f2_nook_chest", FLOOR_KINGS, 9, 23, FurnitureKind.CHEST, "صندوق رواق القراءة", oz = 0.45f, yaw = PI.toFloat())
        )
    }

    // --- HIDING WARDROBES ---
    fun initialHidingSpots(): List<HidingSpot> {
        fun spot(id: String, floor: Int, tx: Int, tz: Int, nameAr: String, exitOx: Float, exitOz: Float, lookYaw: Float): HidingSpot {
            val (x, z) = tileCenter(tx, tz)
            return HidingSpot(id, floor, nameAr, x, z, x + exitOx, z + exitOz, lookYaw)
        }
        return listOf(
            spot("hide_f1_start", FLOOR_MAIN, 1, 23, "خزانة غرفة البداية", 1.15f, -0.35f, PI.toFloat() * 0.5f),
            spot("hide_f1_fire", FLOOR_MAIN, 13, 18, "خزانة غرفة المدفأة", -1.15f, 0f, -PI.toFloat() * 0.5f),
            spot("hide_f1_kitchen", FLOOR_MAIN, 17, 7, "خزانة المطبخ", 0f, 1.15f, 0f),
            spot("hide_f1_annex", FLOOR_MAIN, 24, 13, "خزانة المبنى الخارجي", 1.15f, 0f, PI.toFloat() * 0.5f),
            spot("hide_f2_nosf", FLOOR_KINGS, 15, 7, "خزانة نوسفراتو", 1.15f, 0.35f, PI.toFloat() * 0.5f),
            spot("hide_f2_west", FLOOR_KINGS, 1, 12, "خزانة النوم الغربية", 1.15f, -0.25f, PI.toFloat() * 0.5f),
            spot("hide_f2_east", FLOOR_KINGS, 15, 18, "خزانة النوم الشرقية", 1.15f, -0.25f, PI.toFloat() * 0.5f)
        )
    }

    // --- NOISE FLOOR TRAPS ---
    fun initialFloorTraps(): List<NoiseFloorTrap> {
        fun trap(id: String, floor: Int, tx: Int, tz: Int, kind: FloorTrapKind, room: String): NoiseFloorTrap {
            val (x, z) = tileCenter(tx, tz)
            return NoiseFloorTrap(id, floor, kind, x, z, radius = 0.92f, roomNameAr = room)
        }
        return listOf(
            trap("trap_f1_atrium", FLOOR_MAIN, 11, 9, FloorTrapKind.CREAKY_PLANKS, "القاعة الرئيسية"),
            trap("trap_f1_dining", FLOOR_MAIN, 16, 14, FloorTrapKind.BROKEN_GLASS, "غرفة الطعام #1"),
            trap("trap_f1_garden", FLOOR_MAIN, 9, 4, FloorTrapKind.LOOSE_GRAVEL, "الحديقة الأمامية"),
            trap("trap_f1_annex", FLOOR_MAIN, 29, 18, FloorTrapKind.CREAKY_PLANKS, "ممر المبنى الخارجي"),
            trap("trap_f2_prom", FLOOR_KINGS, 10, 14, FloorTrapKind.CREAKY_PLANKS, "ممر الطابق الثاني")
        )
    }

    // --- GOTHIC BLUE MOONLIGHT + WARM CANDLELIGHT & HEARTH LIGHTING ---
    val TORCH_LIGHTS: List<TorchLight> by lazy {
        val list = mutableListOf<TorchLight>()
        fun addWallTorch(floor: Int, tx: Int, tz: Int, dx: Float, dz: Float, r: Float = 1.0f, g: Float = 0.62f, b: Float = 0.28f, range: Float = 11.5f) {
            val (x, z) = tileCenter(tx, tz)
            val baseY = floorBaseY(floor)
            list += TorchLight(floor, x + dx * 0.88f, baseY + 2.35f, z + dz * 0.88f, r, g, b, range, dx, dz)
        }
        fun addFixture(floor: Int, tx: Int, tz: Int, yOff: Float, r: Float, g: Float, b: Float, range: Float) {
            val (x, z) = tileCenter(tx, tz)
            list += TorchLight(floor, x, floorBaseY(floor) + yOff, z, r, g, b, range, 0f, 0f)
        }

        // Front Garden — Dramatic Gothic Blue Moonlight!
        addFixture(FLOOR_MAIN, 9, 3, 3.20f, 0.46f, 0.68f, 1.0f, 18.0f)
        addFixture(FLOOR_MAIN, 18, 3, 3.00f, 0.42f, 0.64f, 1.0f, 16.0f)
        addFixture(FLOOR_MAIN, 26, 8, 2.55f, 0.34f, 0.86f, 1.0f, 12.5f) // Generator Cyan/Electric
        addFixture(FLOOR_MAIN, 32, 9, 3.00f, 0.48f, 0.72f, 1.0f, 14.5f) // Annex Garden Moonbeam

        // Main Floor — Warm Amber Candles contrasting Gothic Blue Shadows
        addFixture(FLOOR_MAIN, 10, 8, 2.85f, 1.0f, 0.72f, 0.38f, 14.5f) // Grand Atrium
        addWallTorch(FLOOR_MAIN, 3, 21, -1f, 0f, 1.0f, 0.66f, 0.32f, 11.5f) // Starting Bedroom
        addWallTorch(FLOOR_MAIN, 3, 15, -1f, 0f, 1.0f, 0.68f, 0.34f, 11.5f) // Piano Room
        addWallTorch(FLOOR_MAIN, 3, 9, -1f, 0f, 1.0f, 0.62f, 0.28f, 11.5f)  // Library
        addFixture(FLOOR_MAIN, 10, 23, 1.15f, 1.0f, 0.54f, 0.20f, 12.5f) // Fireplace Hearth Glow!
        addFixture(FLOOR_MAIN, 17, 13, 2.75f, 1.0f, 0.68f, 0.36f, 12.0f) // Dining A
        addWallTorch(FLOOR_MAIN, 17, 8, 0f, -1f, 1.0f, 0.70f, 0.38f, 11.5f) // Kitchen
        addFixture(FLOOR_MAIN, 17, 22, 2.25f, 0.32f, 0.96f, 0.56f, 11.0f) // Surveillance CRT Green!

        // Separate Outdoor Annex Building
        addFixture(FLOOR_MAIN, 29, 14, 2.65f, 1.0f, 0.72f, 0.40f, 12.0f)
        addWallTorch(FLOOR_MAIN, 26, 17, -1f, 0f, 1.0f, 0.66f, 0.32f, 10.5f)
        addWallTorch(FLOOR_MAIN, 32, 17, 1f, 0f, 1.0f, 0.68f, 0.36f, 10.5f)
        addWallTorch(FLOOR_MAIN, 32, 20, 1f, 0f, 0.52f, 0.92f, 0.64f, 10.0f) // Green Safe subtle sheen

        // Second Floor — Deep Gothic Blue + Crimson/Amber Candle Accents
        addFixture(FLOOR_KINGS, 10, 15, 2.85f, 0.62f, 0.74f, 1.0f, 14.0f)
        addFixture(FLOOR_KINGS, 18, 9, 2.55f, 1.0f, 0.44f, 0.28f, 12.5f) // Nosferatu Coffin Chamber
        addWallTorch(FLOOR_KINGS, 3, 9, -1f, 0f, 1.0f, 0.66f, 0.32f, 11.5f)
        addWallTorch(FLOOR_KINGS, 3, 16, -1f, 0f, 1.0f, 0.52f, 0.30f, 11.0f) // Red Safe Study
        addWallTorch(FLOOR_KINGS, 17, 16, 1f, 0f, 1.0f, 0.66f, 0.32f, 11.0f)
        addWallTorch(FLOOR_KINGS, 10, 22, 0f, 1f, 1.0f, 0.68f, 0.34f, 11.5f)

        list
    }

    // --- BETA 0.10: EXACT 9 TOOLS, ZERO WEAPONS, 4 RANDOMIZED SOFTLOCK-FREE PRESETS ---
    fun presetPlacements(presetIndex: Int): List<WorldItem> {
        val list = mutableListOf<WorldItem>()
        val furnitureMap = initialFurniture().associateBy { it.id }

        fun addInFurniture(uid: String, itemId: ItemId, furnId: String, slotIndex: Int = 0) {
            val f = furnitureMap[furnId] ?: error("Missing container furniture $furnId")
            val (ix, iy, iz) = containerItemWorldPos(f, slotIndex)
            list += WorldItem(
                uid = uid, itemId = itemId, floor = f.floor,
                worldX = ix, worldY = iy, worldZ = iz,
                roomNameAr = roomNameAt(f.floor, f.worldX, f.worldZ),
                collected = false, revealed = false, containerFurnitureId = furnId
            )
        }

        // Exact 9-tool set: LIBRARY_KEY, STORAGE_B_KEY, MOUNTAIN_GATE_KEY, RUSTED_CROWBAR,
        // MECHANICAL_HANDLE, HIGH_VOLTAGE_FUSE, BLUE_KEY, RED_KEY, GREEN_KEY
        when (presetIndex % ITEM_PRESET_COUNT) {
            0 -> {
                addInFurniture("b010_lib_key", ItemId.LIBRARY_KEY, "f1_start_drawer")
                addInFurniture("b010_storb_key", ItemId.STORAGE_B_KEY, "f1_kitchen_cab")
                addInFurniture("b010_crowbar", ItemId.RUSTED_CROWBAR, "f2_nosf_drawer")
                addInFurniture("b010_blue_key", ItemId.BLUE_KEY, "f1_dining_b_chest")
                addInFurniture("b010_red_key", ItemId.RED_KEY, "annex_guest1_drawer")
                addInFurniture("b010_green_key", ItemId.GREEN_KEY, "f1_storage_b_cab")
                addInFurniture("b010_fuse", ItemId.HIGH_VOLTAGE_FUSE, "f1_lib_safe_blue")
                addInFurniture("b010_handle", ItemId.MECHANICAL_HANDLE, "annex_safe_green")
                addInFurniture("b010_gate_key", ItemId.MOUNTAIN_GATE_KEY, "f2_red_safe")
            }
            1 -> {
                addInFurniture("b010_lib_key", ItemId.LIBRARY_KEY, "f1_fire_drawer")
                addInFurniture("b010_storb_key", ItemId.STORAGE_B_KEY, "f2_west_bed_drawer")
                addInFurniture("b010_crowbar", ItemId.RUSTED_CROWBAR, "f1_surv_cab")
                addInFurniture("b010_blue_key", ItemId.BLUE_KEY, "annex_worker1_cab")
                addInFurniture("b010_red_key", ItemId.RED_KEY, "f1_storage_b_drawer")
                addInFurniture("b010_green_key", ItemId.GREEN_KEY, "f1_dining_a_cab")
                addInFurniture("b010_fuse", ItemId.HIGH_VOLTAGE_FUSE, "annex_safe_green")
                addInFurniture("b010_handle", ItemId.MECHANICAL_HANDLE, "f2_red_safe")
                addInFurniture("b010_gate_key", ItemId.MOUNTAIN_GATE_KEY, "f1_lib_safe_blue")
            }
            2 -> {
                addInFurniture("b010_lib_key", ItemId.LIBRARY_KEY, "f2_east_bed_drawer")
                addInFurniture("b010_storb_key", ItemId.STORAGE_B_KEY, "f1_start_drawer")
                addInFurniture("b010_crowbar", ItemId.RUSTED_CROWBAR, "annex_guest1_drawer")
                addInFurniture("b010_blue_key", ItemId.BLUE_KEY, "f1_storage_b_cab")
                addInFurniture("b010_red_key", ItemId.RED_KEY, "f1_dining_b_chest")
                addInFurniture("b010_green_key", ItemId.GREEN_KEY, "f2_nosf_drawer")
                addInFurniture("b010_fuse", ItemId.HIGH_VOLTAGE_FUSE, "f2_red_safe")
                addInFurniture("b010_handle", ItemId.MECHANICAL_HANDLE, "f1_lib_safe_blue")
                addInFurniture("b010_gate_key", ItemId.MOUNTAIN_GATE_KEY, "annex_safe_green")
            }
            else -> {
                addInFurniture("b010_lib_key", ItemId.LIBRARY_KEY, "f1_surv_drawer")
                addInFurniture("b010_storb_key", ItemId.STORAGE_B_KEY, "f1_dining_a_cab")
                addInFurniture("b010_crowbar", ItemId.RUSTED_CROWBAR, "f2_nook_chest")
                addInFurniture("b010_blue_key", ItemId.BLUE_KEY, "annex_worker2_chest")
                addInFurniture("b010_red_key", ItemId.RED_KEY, "f1_fire_drawer")
                addInFurniture("b010_green_key", ItemId.GREEN_KEY, "f1_kitchen_cab")
                addInFurniture("b010_fuse", ItemId.HIGH_VOLTAGE_FUSE, "f1_lib_safe_blue")
                addInFurniture("b010_handle", ItemId.MECHANICAL_HANDLE, "f2_red_safe")
                addInFurniture("b010_gate_key", ItemId.MOUNTAIN_GATE_KEY, "annex_safe_green")
            }
        }

        return list
    }

    fun initialWorldItems(presetIndex: Int = 0): List<WorldItem> =
        presetPlacements(presetIndex)

    fun initialFurniture(presetIndex: Int): List<InteractiveFurniture> =
        initialFurnitureSyncedWithItems(presetPlacements(presetIndex))

    fun initialFurnitureSyncedWithItems(items: List<WorldItem>): List<InteractiveFurniture> {
        val grouped = items.filter { it.containerFurnitureId != null }
            .groupBy { it.containerFurnitureId!! }
            .mapValues { (_, list) -> list.map { it.uid } }
        return initialFurniture().map { f ->
            f.copy(containedItemUids = grouped[f.id] ?: emptyList())
        }
    }

    // --- BETA 0.10 CAST: EXACTLY 3 CHARACTERS WITH STRICT TERRITORIES ---
    // 1. NOSFERATU: Manor Floors 1 & 2 ONLY (cannot pass crouch holes 'c', never exits to garden/annex)
    // 2. WORKER DWARF: Separate Outdoor Annex Building ONLY
    // 3. SKELETON: Front Garden ONLY
    fun initialEnemies(): List<EnemyEntity> {
        fun enemy(
            id: String, type: EnemyType, floor: Int, tx: Int, tz: Int,
            patrolSpd: Float, chaseSpd: Float, sight: Float, hear: Float,
            minNoise: Float, catchR: Float, canChangeFloors: Boolean,
            guestHouseOnly: Boolean = false, frontGardenOnly: Boolean = false,
            manorOnly: Boolean = false,
            waypoints: List<FloorWaypoint>
        ): EnemyEntity {
            val (x, z) = tileCenter(tx, tz)
            return EnemyEntity(
                id = id, type = type, floor = floor, x = x, z = z, yaw = 0f,
                speedPatrol = patrolSpd, speedChase = chaseSpd,
                sightRange = sight, hearingRange = hear, minNoiseThreshold = minNoise,
                catchRadius = catchR, canChangeFloors = canChangeFloors,
                aiState = EnemyAiState.PATROL, homeFloor = floor,
                guestHouseOnly = guestHouseOnly, frontGardenOnly = frontGardenOnly,
                manorOnly = manorOnly,
                waypoints = waypoints
            )
        }

        return listOf(
            // 1. NOSFERATU — Stalks Manor Main Floor & Second Floor
            enemy(
                id = "nosferatu", type = EnemyType.NOSFERATU, floor = FLOOR_MAIN, tx = 10, tz = 8,
                patrolSpd = 2.08f, chaseSpd = 3.26f, sight = 19.0f, hear = 22.0f, minNoise = 0.22f,
                catchR = 1.00f, canChangeFloors = true, manorOnly = true,
                waypoints = listOf(
                    FloorWaypoint(FLOOR_MAIN, 10, 8),
                    FloorWaypoint(FLOOR_MAIN, 10, 14),
                    FloorWaypoint(FLOOR_MAIN, 17, 13),
                    FloorWaypoint(FLOOR_MAIN, 11, 21),
                    FloorWaypoint(FLOOR_MAIN, 4, 15),
                    FloorWaypoint(FLOOR_KINGS, 10, 14),
                    FloorWaypoint(FLOOR_KINGS, 17, 10),
                    FloorWaypoint(FLOOR_KINGS, 3, 10),
                    FloorWaypoint(FLOOR_KINGS, 10, 21)
                )
            ),
            // 2. WORKER DWARF — Separate Outdoor Annex Building ONLY
            enemy(
                id = "guest_worker", type = EnemyType.GUEST_WORKER, floor = FLOOR_MAIN, tx = 29, tz = 14,
                patrolSpd = 1.94f, chaseSpd = 3.06f, sight = 16.0f, hear = 18.5f, minNoise = 0.24f,
                catchR = 0.94f, canChangeFloors = false, guestHouseOnly = true,
                waypoints = listOf(
                    FloorWaypoint(FLOOR_MAIN, 29, 14),
                    FloorWaypoint(FLOOR_MAIN, 29, 19),
                    FloorWaypoint(FLOOR_MAIN, 29, 22),
                    FloorWaypoint(FLOOR_MAIN, 32, 17),
                    FloorWaypoint(FLOOR_MAIN, 31, 11)
                )
            ),
            // 3. SKELETON — Front Garden ONLY
            enemy(
                id = "skeleton_garden", type = EnemyType.SKELETON_GARDEN, floor = FLOOR_MAIN, tx = 13, tz = 4,
                patrolSpd = 1.80f, chaseSpd = 2.66f, sight = 14.5f, hear = 17.5f, minNoise = 0.25f,
                catchR = 0.92f, canChangeFloors = false, frontGardenOnly = true,
                waypoints = listOf(
                    FloorWaypoint(FLOOR_MAIN, 13, 4),
                    FloorWaypoint(FLOOR_MAIN, 5, 3),
                    FloorWaypoint(FLOOR_MAIN, 18, 4),
                    FloorWaypoint(FLOOR_MAIN, 10, 4)
                )
            )
        )
    }

    // --- ATMOSPHERIC BAT SWARMS ---
    fun initialBatSwarms(): List<BatSwarm> {
        fun swarm(id: String, floor: Int, tx: Int, tz: Int): BatSwarm {
            val (x, z) = tileCenter(tx, tz)
            return BatSwarm(id, floor, x, z, x, floorBaseY(floor) + 2.85f, z)
        }
        return listOf(
            swarm("bats_front_garden", FLOOR_MAIN, 9, 4),
            swarm("bats_annex_garden", FLOOR_MAIN, 32, 9),
            swarm("bats_f2_prom", FLOOR_KINGS, 10, 14)
        )
    }

    val STATIC_COLLIDERS_BY_FLOOR: Array<Array<StaticCollider>> by lazy {
        Array(FLOOR_COUNT) { f -> STATIC_COLLIDERS.filter { it.floor == f }.toTypedArray() }
    }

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

    fun isSolidStaticTile(ch: Char): Boolean =
        ch == '#' || ch == 'F' || ch == 'X' || ch == 'Y'

    fun isCrouchOnlyTile(ch: Char): Boolean = ch == 'c'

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
                if (isCrouchOnlyTile(ch) && (isEnemy || !isCrouching)) return false
                if (ch == 'W' && !puzzle.mineWallBreached) return false
                if (ch == 'D' || ch == 'G') {
                    val door = doors.firstOrNull { it.floor == floor && it.gridX == tx && it.gridZ == tz }
                    if (door != null) {
                        if (door.isBetaLocked) return false
                        val passableDoor = door.isOpen || door.openProgress > 0.55f ||
                            (ignoreUnlockedDoors && !door.isLocked && !door.isMetalBarred && !door.isMountainGate && !door.isElectricFence)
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
            if (ch == 'D' || ch == 'G') {
                val door = doors.firstOrNull { it.floor == floor && it.gridX == tx && it.gridZ == tz }
                if (door != null) {
                    if (door.isBetaLocked) return true
                    val passable = door.isOpen || door.openProgress > 0.55f ||
                        (ignoreUnlockedDoors && !door.isLocked && !door.isMetalBarred && !door.isMountainGate && !door.isElectricFence)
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

    @Suppress("unused")
    fun isBeta010Enabled(): Boolean = BETA_010_ACTIVE
}
