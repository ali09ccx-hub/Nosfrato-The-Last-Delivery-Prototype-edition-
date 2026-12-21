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
 * NOSFERATO: LAST DELIVERY — Beta 0.10 (Blueprint Redesign: Manor + Garden + Detached Horse Stable)
 *
 * Faithful 36x26 2-Floor Blueprint built directly from the 3 reference plans:
 * - Main Floor (FLOOR 1): Storage, Small Closet (LOCKED), Central Staircase B UP, Big Closet,
 *   Surveillance Room (crouch shortcut from Interrogation), Kitchen, Bathroom, Interrogation Room,
 *   Dining Room, Grand Central Main Hall, Living Room, North Garden Door, and South Main Entrance.
 * - Second Floor (FLOOR 2): Guest Bedroom, SMALLEST Player Bedroom (EXCLUSIVELY Bed + Barrel +
 *   Small Drawer — zero other props!), Bathroom, Nosferatu's LOCKED Chamber (sealed red door),
 *   Library & Study (RED_SAFE), Hobbies & Work Room, and Large Storage Room.
 * - Full Outdoor Garden (FLOOR 1 South/North/East): Central Stone Fountain, Garden Gazebo,
 *   Nosferatu Statue, Stone Well, Park Benches, Trees/Bushes, Stone Walkways, Perimeter Fence,
 *   Electric Fence Gate + Main Exit Gate, and the OUTDOOR Giant Electric Generator (23,8).
 * - Detached Horse Stable (FLOOR 1 East, 26..34 x 4..14): Completely separate building containing
 *   EXACTLY 6 stalls — 5 empty stalls and 1 stall holding the single still Skeletal Horse whose
 *   head and glowing eyes smoothly track the player within sight range!
 * - Nosferatu starts on Floor 1 inside the Living Room and can roam BOTH floors AND exit outside
 *   into the Garden! Worker Dwarf guards the Horse Stable; Skeleton patrols the Front Garden.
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
    const val GRAND_DOUBLE_DOOR_WIDTH = 2.08f
    const val GRAND_DOUBLE_DOOR_HEIGHT = 2.68f
    const val FENCE_HEIGHT = 2.45f

    const val FLOOR_BASEMENT = 0
    const val FLOOR_MAIN = 1
    const val FLOOR_KINGS = 2
    const val FLOOR_THIRD = 3
    const val FLOOR_YELLOW_MAZE = 4
    const val FLOOR_DARK_FOREST = 5
    const val FLOOR_SUB_BASEMENT = 6

    // Player starts inside Player's Bedroom on Floor 2 (smallest room on Floor 2!)
    const val PLAYER_SPAWN_FLOOR = FLOOR_KINGS
    val PLAYER_SPAWN_TILE = 3 to 7

    // Single Escape Route — South Front Garden Electric Fence & Main Exit Gate
    val MOUNTAIN_GATE_TILE = 10 to 25
    val ELECTRIC_FENCE_GATE_TILE = 10 to 23
    val MOUNTAIN_MECHANISM_POS: Pair<Float, Float> by lazy {
        val (gx, gz) = tileCenter(10, 23)
        gx to gz
    }
    val MOUNTAIN_ROAD_LOCK_POS: Pair<Float, Float> by lazy {
        val (gx, gz) = tileCenter(11, 23)
        gx to gz + 0.3f
    }

    // Legacy anchors preserved (dormant in Beta 0.10)
    val MINE_WALL_TILE = 2 to 1
    val MINE_EXIT_TILE = 2 to 0
    val MINECART_TILE = 3 to 4
    val MINECART_POS: Pair<Float, Float> by lazy { tileCenter(MINECART_TILE.first, MINECART_TILE.second) }
    val MINE_STONE_WALL_POS: Pair<Float, Float> by lazy { tileCenter(MINE_WALL_TILE.first, MINE_WALL_TILE.second) }
    val RECORD_PLAYER_TILE = 10 to 12
    val LANTERN_TABLE_TILE = 17 to 8
    val GENIE_NPC_TILE = 18 to 8
    val GENIE_ESCAPE_DOOR_TILE = 16 to 8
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

    // Key Landmark Tiles
    val LAB_BENCH_1_TILE = 16 to 4
    val LAB_BENCH_2_TILE = 19 to 7
    val KITCHEN_TABLE_TILE = 2 to 8
    val INTERROGATION_TABLE_TILE = 17 to 8
    val SURVEILLANCE_CONSOLE_TILE = 18 to 4
    const val ITEM_PRESET_COUNT = 4
    val GIANT_GENERATOR_TILE = 23 to 8 // OUTDOOR in East Garden Yard between Manor & Horse Stable!
    val ELECTRIC_BREAKER_TILE = 22 to 8
    val SECOND_GARDEN_FOUNTAIN_TILE = 10 to 19
    val SKELETAL_HORSE_TILE = 32 to 8 // Stall #5 inside Detached Horse Stable
    val LOBBY_CENTER_TILE = 10 to 9
    val BETA_DOOR_1_TILE = 13 to 4 // Nosferatu's Locked Chamber on Floor 2
    val BETA_DOOR_2_TILE = 13 to 4
    val ALPHA2_BLOCKED_TILE = 13 to 4

    // --- DORMANT FLOOR 0 / 3 / 4 / 5 / 6 GRIDS (36x26 padded for safe bounds) ---
    private val SOLID_ROW = "####################################"
    private val DORMANT_GRID: Array<String> = Array(MAP_HEIGHT) { SOLID_ROW }

    // --- FLOOR 1: BLUEPRINT MAIN FLOOR + FULL GARDEN + OUTDOOR GENERATOR + DETACHED HORSE STABLE (36x26) ---
    // Exact column count per row = 36 (indices 0..35)
    private val FLOOR_1_GRID: Array<String> = arrayOf(
        //          1         2         3
        //012345678901234567890123456789012345
        "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF", // 00: Outer North perimeter fence
        "FggggggggggggggggggggggggggggggggggF", // 01: North rear garden strip
        "##########D##########ggggggggggggggF", // 02: Manor North wall | GARDEN_SERVICE_DOOR (10,2)
        "#,,,#,,###,#,,,#,,,,#ggggggggggggggF", // 03: Stor(1-3) SmClos(5-6) TopWall(8-9) Hall(10) BigClos(12-14) Surv(16-19)
        "#,,,#,,#UU,#,,,#,,,,#ggggg#########F", // 04: Stair B UP(8-9,4-6) | Detached Horse Stable North wall(26..34)
        "#,,,#,,#UU,#,,,#,,,,#ggggg#,,,,,,,#F", // 05: Stall #1(27-28,5-6) | Aisle(29-31) | Stall #4(32-33,5-6)
        "###D##D,UU,#D####c###ggggg#,,,,,,,#F", // 06: StorD(3,6) SmClosD(6,6) BigClosD(12,6) c(17,6) Surv<->Interr
        "#,,,#,,#,,,,,,#,,,,,#ggggg###,,,###F", // 07: Kitch(1-3) Bath(5-6) MainHall(8-13) Interr(15-19) | Divider 1
        "#,,,#,,D,,,,,,D,,,,,#ggggg#,,,,,,,#F", // 08: BATH_DOOR(7,8) INTERR_DOOR(14,8) | Stall #2 | Stall #5 (SKELETAL HORSE!)
        "#,,,#,,c,,,,,,#,,,,,#ggggg#,,,,,,,#F", // 09: c(7,9) Bath<->MainHall
        "##D#####,,,,,,#######ggggg###,,,###F", // 10: KITCH_DOOR(2,10) | Divider 2
        "#,,,,,,#,,,,,,#,,,,,#ggggg#,,,,,,,#F", // 11: Dining(1-6) MainHall(8-13) Living(15-19) | Stall #3 | Stall #6
        "#,,,,,,D,,,,,,D,,,,,#ggggg#,,,,,,,#F", // 12: DINING_A_DOOR(7,12) | LIVING_ROOM_DOOR(14,12)
        "#,,,,,,c,,,,,,#,,,,,#ggggg#,,,,,,,#F", // 13: c(7,13) Dining<->MainHall/Wardrobe
        "##########D##########ggggg####D####F", // 14: MAIN_ENTRANCE_DOOR(10,14) | STABLE_FRONT_DOOR(30,14)
        "FggggggggggggggggggggggggggggggggggF", // 15: South Front Garden Courtyard
        "FggggggggggggggggggggggggggggggggggF", // 16: East-West Garden Walkway -> Gazebo & Horse Stable
        "FggggggggggggggggggggggggggggggggggF", // 17: Gazebo(3,18) | Fountain(10,19) | Statue(18,19) | Well(23,21)
        "FggggggggggggggggggggggggggggggggggF", // 18
        "FggggggggggggggggggggggggggggggggggF", // 19
        "FggggggggggggggggggggggggggggggggggF", // 20
        "FggggggggggggggggggggggggggggggggggF", // 21
        "FggggggggggggggggggggggggggggggggggF", // 22
        "FgggggggFFDFFggggggggggggggggggggggF", // 23: Electric Fence Pen | ELECTRIC_FENCE_GATE(10,23)
        "FgggggggFgggFggggggggggggggggggggggF", // 24: Fence Pen interior
        "FFFFFFFFFFGFFFFFFFFFFFFFFFFFFFFFFFFF"  // 25: Outer South Fence | MOUNTAIN_EXIT_GATE(10,25)
    )

    // --- FLOOR 2: BLUEPRINT SECOND FLOOR (SMALLEST PLAYER BEDROOM + LOCKED NOSFERATU CHAMBER) ---
    // Exact column count per row = 36 (indices 0..35)
    private val FLOOR_2_FINAL: Array<String> = arrayOf(
        //          1         2         3
        //012345678901234567890123456789012345
        "####################################", // 00
        "####################################", // 01
        "####################################", // 02: North exterior wall (Upper Balcony view)
        "#,,,,#,,,,,,,#,,,,,,################", // 03: Guest(1-4) | Upper North Landing(6-12) | Nosferatu LOCKED(14-19)
        "#,,,,D,,VV,,,D,,,,,,################", // 04: GuestD(5,4) | Stair B DOWN(8-9,4-6) | NosfD(13,4 betaLocked!)
        "#,,,,#,,VV,,,#,,,,,,################", // 05
        "##c###,,VV,,,#######################", // 06: c(2,6) Guest<->PlayerBed | Solid south wall seals Nosferatu room!
        "#,,,,#,,,,,,,#,,,,,,################", // 07: PlayerBed(1-4,7-8 = 8 tiles SMALLEST!) | Study(14-19,7-9)
        "#,,,,D,,,,,,,D,,,,,,################", // 08: PlayerBedD(5,8) | F2_STUDY_DOOR(13,8)
        "##c###,,,,,,,#,,,,,,################", // 09: c(2,9) PlayerBed<->Bath
        "#,,,,#,##D##,####c##################", // 10: Bath(1-4) | 6=foyer | 9=HobbiesD | 12=foyer | 17=c(Study<->Storage!)
        "#,,,,D,#,,,,##,,,,,,################", // 11: F2_BATHROOM_DOOR(5,11) | Hobbies(8-11) | LargeStorage(14-19)
        "#,,,,#,#,,,,#D,,,,,,################", // 12: F2_LARGE_STORAGE_DOOR(13,12)
        "#,,,,#,#,,,,##,,,,,,################", // 13
        "####################################", // 14: South exterior wall
        "####################################", // 15
        "####################################", // 16
        "####################################", // 17
        "####################################", // 18
        "####################################", // 19
        "####################################", // 20
        "####################################", // 21
        "####################################", // 22
        "####################################", // 23
        "####################################", // 24
        "####################################"  // 25
    )

    val GRIDS: Array<Array<String>> = arrayOf(
        DORMANT_GRID,  // 0: Basement (dormant)
        FLOOR_1_GRID,  // 1: Blueprint Main Floor + Garden + Outdoor Generator + Detached Horse Stable
        FLOOR_2_FINAL, // 2: Blueprint Second Floor (Smallest Player Bedroom + Locked Nosferatu Room)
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

    fun isStairATile(tx: Int, tz: Int): Boolean = false // Dormant
    fun isStairBTile(tx: Int, tz: Int): Boolean = tx in 8..9 && tz in 4..6
    fun isStairCTile(tx: Int, tz: Int): Boolean = false // Dormant
    fun isStairDTile(tx: Int, tz: Int): Boolean = false // Dormant

    fun isStairDropPoint(floor: Int, wx: Float, wz: Float): Boolean = false

    /** Single-source-of-truth cross-floor staircase transition links (Stair B connects Floor 1 <-> Floor 2). */
    fun stairTransitionsFrom(floor: Int, tx: Int, tz: Int): List<FloorWaypoint> = buildList {
        if (tx in 8..9) {
            if (floor == FLOOR_MAIN && tz == 4) add(FloorWaypoint(FLOOR_KINGS, tx, 3))
            if (floor == FLOOR_KINGS && tz == 6) add(FloorWaypoint(FLOOR_MAIN, tx, 7))
        }
    }

    fun isMountainEscapeZone(floor: Int, tx: Int, tz: Int): Boolean =
        floor == FLOOR_MAIN && tz >= 25 && tx in 9..11

    fun isMineEscapeZone(floor: Int, tx: Int, tz: Int): Boolean = false
    fun isGenieEscapeZone(floor: Int, tx: Int, tz: Int): Boolean = false
    fun isForestEscapeZone(floor: Int, tx: Int, tz: Int): Boolean = false

    /** Smooth real 3D ground elevation across Floor 1 <-> Floor 2 Staircase B (South=low, North=high). */
    fun groundElevationAt(floor: Int, wx: Float, wz: Float): Float {
        val (tx, tz) = worldToTile(wx, wz)
        if ((floor == FLOOR_MAIN || floor == FLOOR_KINGS) && isStairBTile(tx, tz)) {
            val t = ((7f * TILE_SIZE - wz) / (3f * TILE_SIZE)).coerceIn(0f, 1f)
            return FLOOR_HEIGHT + t * FLOOR_HEIGHT
        }
        return floorBaseY(floor)
    }

    fun surfaceElevationAt(floor: Int, wx: Float, wz: Float): Float {
        val (tx, tz) = worldToTile(wx, wz)
        if ((floor == FLOOR_MAIN || floor == FLOOR_KINGS) && isStairBTile(tx, tz)) {
            // Match the exact top surface of the 16 stepped carpet treads baked in bakeStaircase
            val t = ((7f * TILE_SIZE - wz) / (3f * TILE_SIZE)).coerceIn(0f, 1f)
            val stepIdx = (t * 16f).toInt().coerceIn(0, 15)
            return FLOOR_HEIGHT + (stepIdx + 1) * (FLOOR_HEIGHT / 16f) + 0.032f
        }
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
            if (wx in (kx - 0.50f)..(kx + 0.50f) && wz in (kz - 0.72f)..(kz + 0.72f)) return floorBaseY(1) + 0.88f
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
                val pull = 0.08f + furn.openProgress * 0.36f
                Triple(
                    furn.worldX + fwdX * pull + rightX * lateral,
                    baseY + if (furn.kind == FurnitureKind.FILING_CABINET) 0.84f else 0.675f,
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
                val pull = 0.08f + furn.openProgress * 0.24f
                Triple(
                    furn.worldX + fwdX * pull + rightX * lateral,
                    baseY + 0.625f,
                    furn.worldZ + fwdZ * pull + rightZ * lateral
                )
            }
            FurnitureKind.CHEST -> {
                Triple(
                    furn.worldX + fwdX * 0.06f + rightX * lateral,
                    baseY + 0.48f + furn.openProgress * 0.08f,
                    furn.worldZ + fwdZ * 0.06f + rightZ * lateral
                )
            }
            else -> Triple(furn.worldX + fwdX * 0.25f, baseY + 0.72f, furn.worldZ + fwdZ * 0.25f)
        }
    }

    /** True if two floor indices and positions share Staircase B sightlines (Floor 1 <-> Floor 2). */
    fun isInSharedStairZone(f1: Int, x1: Float, z1: Float, f2: Int, x2: Float, z2: Float): Boolean {
        val lo = min(f1, f2)
        val hi = max(f1, f2)
        if (lo != FLOOR_MAIN || hi != FLOOR_KINGS) return false
        return x1 in (6.5f * TILE_SIZE)..(11.5f * TILE_SIZE) &&
            x2 in (6.5f * TILE_SIZE)..(11.5f * TILE_SIZE) &&
            z1 in (2.2f * TILE_SIZE)..(9.2f * TILE_SIZE) &&
            z2 in (2.2f * TILE_SIZE)..(9.2f * TILE_SIZE)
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
            DecorKind.STONE_WELL -> 0.72f to 0.72f
            DecorKind.GARDEN_GAZEBO -> 1.15f to 1.15f
            DecorKind.SKELETAL_HORSE -> 0.46f to 1.05f
            DecorKind.STABLE_RAIL_DIVIDER -> 0.14f to 0.86f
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
        if (currentFloor == FLOOR_MAIN && isStairBTile(tx, tz) && wz < 4.45f * TILE_SIZE) return FLOOR_KINGS
        if (currentFloor == FLOOR_KINGS && isStairBTile(tx, tz) && wz > 6.55f * TILE_SIZE) return FLOOR_MAIN
        return currentFloor
    }

    // --- ZONE BOUNDARIES ---
    fun isInMineZone(floor: Int, wx: Float, wz: Float): Boolean = false
    fun isInMineTile(floor: Int, tx: Int, tz: Int): Boolean = false
    fun isInLabZone(floor: Int, wx: Float, wz: Float): Boolean = false
    fun isInCookZone(floor: Int, tx: Int, tz: Int): Boolean = false

    fun isInStableInterior(floor: Int, tx: Int, tz: Int): Boolean =
        floor == FLOOR_MAIN && tx in 26..34 && tz in 4..14

    /**
     * Nosferatu territory: Main Manor (Floors 1 & 2, excluding sealed Nosferatu chamber on F2)
     * PLUS the full Outdoor Garden! He can exit the manor and stalk players outside (never inside the Stable!).
     */
    fun isInManorTile(floor: Int, tx: Int, tz: Int): Boolean = when (floor) {
        FLOOR_MAIN -> tx in 1..34 && tz in 1..24 && !(tx in 26..34 && tz in 4..14)
        FLOOR_KINGS -> tx in 1..19 && tz in 3..13 && !(tx in 14..19 && tz in 3..5)
        else -> false
    }

    /** Front Garden tiles (Skeleton territory — South courtyard + outer path, outside the Stable!). */
    fun isInFrontGardenTile(floor: Int, tx: Int, tz: Int): Boolean =
        floor == FLOOR_MAIN && tx in 1..25 && tz in 15..24

    /** Detached Horse Stable territory (Worker Dwarf guards the Stable and its front porch!). */
    fun isInGuestHouseTile(floor: Int, tx: Int, tz: Int): Boolean =
        floor == FLOOR_MAIN && (
            (tx in 27..33 && tz in 5..14) ||
                (tx in 28..32 && tz in 15..18)
            )

    fun isInGuestHouseZone(floor: Int, wx: Float, wz: Float): Boolean {
        val (tx, tz) = worldToTile(wx, wz)
        return isInGuestHouseTile(floor, tx, tz)
    }

    fun isInOutdoorTile(floor: Int, tx: Int, tz: Int): Boolean =
        floor == FLOOR_MAIN && (
            (tz == 1 && tx in 1..34) ||
                (tz in 15..24 && tx in 1..34) ||
                (tx in 21..25 && tz in 2..14)
            )

    fun isInOutdoorZone(floor: Int, wx: Float, wz: Float): Boolean {
        val (tx, tz) = worldToTile(wx, wz)
        return isInOutdoorTile(floor, tx, tz)
    }

    fun isInGardenZone(floor: Int, wx: Float, wz: Float): Boolean = isInOutdoorZone(floor, wx, wz)

    /** True if tile is part of a paved stone walkway in the garden (Image 3). */
    fun isGardenStonePath(floor: Int, tx: Int, tz: Int): Boolean {
        if (floor != FLOOR_MAIN) return false
        return when {
            tz in 15..25 && tx in 9..11 -> true          // Main Entrance -> Fountain -> Main Gate
            tz in 16..17 && tx in 3..31 -> true          // Cross-garden path: Gazebo <-> Fountain <-> Stable
            tx in 29..31 && tz in 14..17 -> true         // Horse Stable front path
            tz in 18..20 && tx in 17..19 -> true         // Nosferatu Statue plaza
            tx in 22..24 && tz in 7..9 -> true           // Outdoor Generator concrete pad
            tz == 1 && tx in 8..12 -> true               // North rear garden porch
            else -> false
        }
    }

    fun roomKeyAt(floor: Int, wx: Float, wz: Float): String {
        val (tx, tz) = worldToTile(wx, wz)
        return when (floor) {
            FLOOR_MAIN -> when {
                tx in 26..34 && tz in 4..14 -> "horse_stable"
                tx in 21..25 && tz in 6..11 -> "generator_room"
                tz in 15..25 && tx in 1..34 -> "front_garden"
                tz == 1 && tx in 1..34 -> "courtyard"
                tx in 21..25 && tz in 2..14 -> "courtyard"
                tx in 1..3 && tz in 3..5 -> "storage_main"
                tx in 5..6 && tz in 3..5 -> "storage_b"
                tx in 12..14 && tz in 3..5 -> "big_closet"
                tx in 16..19 && tz in 3..5 -> "surveillance_room"
                tx in 1..3 && tz in 7..9 -> "royal_kitchen"
                tx in 5..6 && tz in 7..9 -> "bathroom_f1"
                tx in 15..19 && tz in 7..9 -> "interrogation_room"
                tx in 1..6 && tz in 11..13 -> "dining_a"
                tx in 15..19 && tz in 11..13 -> "living_room"
                else -> "grand_main_hall"
            }
            FLOOR_KINGS -> when {
                tx in 1..4 && tz in 3..5 -> "f2_bedroom_west"
                tx in 1..4 && tz in 7..8 -> "player_bedroom"
                tx in 1..4 && tz in 10..13 -> "bathroom_f2"
                tx in 14..19 && tz in 3..5 -> "nosferatu_chamber"
                tx in 14..19 && tz in 7..9 -> "f2_west_study"
                tx in 8..11 && tz in 11..13 -> "hobbies_room"
                tx in 14..19 && tz in 11..13 -> "large_storage_f2"
                else -> "kings_promenade"
            }
            else -> "grand_main_hall"
        }
    }

    fun roomNameAt(floor: Int, wx: Float, wz: Float): String = when (roomKeyAt(floor, wx, wz)) {
        "horse_stable" -> "اصطبل الأحصنة"
        "generator_room" -> "المولد الكهربائي"
        "front_garden" -> "الحديقة الأمامية"
        "courtyard" -> "ساحة القصر"
        "storage_main" -> "المخزن"
        "storage_b" -> "خزان صغير"
        "big_closet" -> "خزان كبير"
        "surveillance_room" -> "غرفة المراقبة"
        "royal_kitchen" -> "المطبخ"
        "bathroom_f1" -> "الحمام"
        "interrogation_room" -> "غرفة التحقيق"
        "dining_a" -> "غرفة الطعام"
        "living_room" -> "غرفة الجلوس"
        "f2_bedroom_west" -> "غرفة الضيوف"
        "player_bedroom" -> "غرفة نوم اللاعب"
        "bathroom_f2" -> "الحمام"
        "nosferatu_chamber" -> "غرفة نوسفراتو (مقفلة)"
        "f2_west_study" -> "مكتبة وغرفة دراسة"
        "hobbies_room" -> "غرفة الهوايات والعمل"
        "large_storage_f2" -> "غرفة التخزين الكبيرة"
        "kings_promenade" -> "صالة الطابق الثاني"
        else -> "الصالة الرئيسية"
    }

    // --- DOORS (EXACT GRID COORDINATE MATCHING — VERIFIED 1:1) ---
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
            // South Front Garden — Electric Fence & Main Exit Gate
            door(DoorId.MOUNTAIN_EXIT_GATE, FLOOR_MAIN, 10, 25, "البوابة الرئيسية", false, ItemId.MOUNTAIN_GATE_KEY, locked = true, ironBars = true, mountainGate = true),
            door(DoorId.ELECTRIC_FENCE_GATE, FLOOR_MAIN, 10, 23, "السياج الكهربائي", false, ItemId.MECHANICAL_HANDLE, locked = true, ironBars = true, electricFence = true),

            // Floor 1 — Main Manor Blueprint Doors
            door(DoorId.GARDEN_SERVICE_DOOR, FLOOR_MAIN, 10, 2, "باب الحديقة", false),
            door(DoorId.MAIN_STORAGE_DOOR, FLOOR_MAIN, 3, 6, "باب المخزن", false),
            door(DoorId.STORAGE_B_DOOR, FLOOR_MAIN, 6, 6, "باب الخزان الصغير", false, ItemId.STORAGE_B_KEY, locked = true),
            door(DoorId.BIG_CLOSET_DOOR, FLOOR_MAIN, 12, 6, "باب الخزان الكبير", false, ItemId.RUSTED_CROWBAR, locked = true, metalBarred = true),
            door(DoorId.BATHROOM_DOOR, FLOOR_MAIN, 7, 8, "باب الحمام", true),
            door(DoorId.INTERROGATION_DOOR, FLOOR_MAIN, 14, 8, "باب غرفة التحقيق", true),
            door(DoorId.KITCHEN_DOOR, FLOOR_MAIN, 2, 10, "باب المطبخ", false),
            door(DoorId.DINING_A_DOOR, FLOOR_MAIN, 7, 12, "باب غرفة الطعام", true),
            door(DoorId.LIVING_ROOM_DOOR, FLOOR_MAIN, 14, 12, "باب غرفة الجلوس", true),
            door(DoorId.MAIN_ENTRANCE_DOOR, FLOOR_MAIN, 10, 14, "المدخل الرئيسي", false),

            // Floor 1 — Detached Horse Stable Entrance
            door(DoorId.STABLE_FRONT_DOOR, FLOOR_MAIN, 30, 14, "باب اصطبل الأحصنة", false),

            // Floor 2 — Second Floor Blueprint Doors
            door(DoorId.F2_BEDROOM_WEST_DOOR, FLOOR_KINGS, 5, 4, "باب غرفة الضيوف", true),
            door(DoorId.NOSFERATU_CHAMBER_DOOR, FLOOR_KINGS, 13, 4, "غرفة نوسفراتو (مقفلة)", true, betaLocked = true),
            door(DoorId.START_BEDROOM_DOOR, FLOOR_KINGS, 5, 8, "باب غرفة نوم اللاعب", true),
            door(DoorId.F2_STUDY_DOOR, FLOOR_KINGS, 13, 8, "باب المكتبة وغرفة الدراسة", true, ItemId.LIBRARY_KEY, locked = true),
            door(DoorId.F2_BATHROOM_DOOR, FLOOR_KINGS, 5, 11, "باب الحمام", true),
            door(DoorId.F2_HOBBIES_DOOR, FLOOR_KINGS, 9, 10, "باب غرفة الهوايات والعمل", false),
            door(DoorId.F2_LARGE_STORAGE_DOOR, FLOOR_KINGS, 13, 12, "باب غرفة التخزين الكبيرة", true)
        )
    }

    // --- DINING TABLES, BOOKSHELVES & CHANDELIERS ---
    val DINING_TABLES: List<DiningTableSpec> = listOf(
        // Dining Room long banquet table (1..6, 11..13) — generous walkway around all sides!
        DiningTableSpec(FLOOR_MAIN, tileCenter(3, 12).first, tileCenter(3, 12).second, 3.00f, 1.32f, true)
    )

    val BOOKSHELVES: List<BookshelfSpec> = listOf(
        // Floor 1 Interrogation Room East Wall
        BookshelfSpec(FLOOR_MAIN, 19.35f * TILE_SIZE, 8.2f * TILE_SIZE, 0.44f, 1.85f),
        // Floor 1 Living Room East Wall
        BookshelfSpec(FLOOR_MAIN, 19.35f * TILE_SIZE, 12.2f * TILE_SIZE, 0.44f, 1.85f),
        // Floor 2 Library & Study Room (North & East walls, clear of doorway 13,8 and crouch 17,10!)
        BookshelfSpec(FLOOR_KINGS, 15.6f * TILE_SIZE, 7.22f * TILE_SIZE, 1.75f, 0.44f),
        BookshelfSpec(FLOOR_KINGS, 18.2f * TILE_SIZE, 7.22f * TILE_SIZE, 1.75f, 0.44f),
        BookshelfSpec(FLOOR_KINGS, 19.38f * TILE_SIZE, 8.5f * TILE_SIZE, 0.44f, 1.75f)
    )

    val CHANDELIERS: List<ChandelierSpec> = listOf(
        ChandelierSpec(FLOOR_MAIN, tileCenter(10, 9).first, tileCenter(10, 9).second, 1.05f),
        ChandelierSpec(FLOOR_MAIN, tileCenter(3, 12).first, tileCenter(3, 12).second, 0.85f),
        ChandelierSpec(FLOOR_MAIN, tileCenter(17, 12).first, tileCenter(17, 12).second, 0.78f),
        ChandelierSpec(FLOOR_KINGS, tileCenter(10, 7).first, tileCenter(10, 7).second, 0.92f)
    )

    // --- NON-OVERLAPPING, DOOR-CLEAR, BLUEPRINT-FAITHFUL DECOR PROPS ---
    val DECOR_PROPS: List<DecorProp> by lazy {
        val list = mutableListOf<DecorProp>()
        fun prop(id: String, floor: Int, tx: Int, tz: Int, kind: DecorKind, ox: Float = 0f, oz: Float = 0f, yaw: Float = 0f, rad: Float = 0.42f) {
            val (x, z) = tileCenter(tx, tz)
            list += DecorProp(id, floor, kind, x + ox, z + oz, yaw, rad)
        }

        // === FLOOR 1: FRONT & EAST GARDEN (IMAGE 3 EXACT LANDMARKS!) ===
        prop("fg_fountain", FLOOR_MAIN, 10, 19, DecorKind.STONE_FOUNTAIN, rad = 0.98f)
        prop("fg_gazebo", FLOOR_MAIN, 3, 18, DecorKind.GARDEN_GAZEBO, rad = 1.15f)
        prop("fg_statue_nosf", FLOOR_MAIN, 18, 19, DecorKind.NOSFERATU_STATUE_1, yaw = -0.35f, rad = 0.65f)
        prop("fg_well", FLOOR_MAIN, 23, 21, DecorKind.STONE_WELL, rad = 0.72f)
        prop("fg_bench_w", FLOOR_MAIN, 6, 18, DecorKind.PARK_BENCH, yaw = 0f, rad = 0.40f)
        prop("fg_bench_e", FLOOR_MAIN, 15, 22, DecorKind.PARK_BENCH, yaw = 0f, rad = 0.40f)
        prop("fg_bench_s", FLOOR_MAIN, 7, 22, DecorKind.PARK_BENCH, yaw = PI.toFloat() * 0.5f, rad = 0.40f)
        prop("fg_tree_nw", FLOOR_MAIN, 2, 16, DecorKind.WEEPING_TREE, rad = 0.54f)
        prop("fg_tree_sw", FLOOR_MAIN, 2, 22, DecorKind.GARDEN_TREE, rad = 0.54f)
        prop("fg_tree_ne", FLOOR_MAIN, 23, 15, DecorKind.GARDEN_TREE, rad = 0.54f)
        prop("fg_tree_se", FLOOR_MAIN, 29, 22, DecorKind.WEEPING_TREE, rad = 0.54f)
        prop("fg_tree_e", FLOOR_MAIN, 33, 19, DecorKind.GARDEN_TREE, rad = 0.54f)
        prop("fg_tree_back", FLOOR_MAIN, 24, 2, DecorKind.WEEPING_TREE, rad = 0.54f)
        prop("fg_bush_1", FLOOR_MAIN, 5, 21, DecorKind.GARDEN_BUSH, rad = 0.38f)
        prop("fg_bush_2", FLOOR_MAIN, 15, 18, DecorKind.GARDEN_BUSH, rad = 0.38f)
        prop("fg_bush_3", FLOOR_MAIN, 21, 18, DecorKind.GARDEN_BUSH, rad = 0.38f)
        prop("fg_bush_4", FLOOR_MAIN, 27, 20, DecorKind.GARDEN_BUSH, rad = 0.38f)
        prop("fg_bush_5", FLOOR_MAIN, 18, 22, DecorKind.GARDEN_BUSH, rad = 0.38f)
        // Electric power conduit running visibly from OUTDOOR Generator (23,8) -> Electric Fence Gate (10,23)
        prop("fg_conduit_1", FLOOR_MAIN, 23, 13, DecorKind.ELECTRIC_FENCE_CONDUIT, yaw = 0f, rad = 0f)
        prop("fg_conduit_2", FLOOR_MAIN, 23, 18, DecorKind.ELECTRIC_FENCE_CONDUIT, yaw = 0f, rad = 0f)
        prop("fg_conduit_3", FLOOR_MAIN, 16, 23, DecorKind.ELECTRIC_FENCE_CONDUIT, yaw = PI.toFloat() * 0.5f, rad = 0f)

        // === FLOOR 1: DETACHED HORSE STABLE (6 STALLS — 5 EMPTY, 1 SKELETAL HORSE!) ===
        // Flush wall-to-wall timber & iron stall fences (Stall #5 Horse, Stall #2 & Stall #6 100% SEALED; Stalls #1/#3/#4 walk-in framed!)
        prop("st_rail_w1", FLOOR_MAIN, 29, 5, DecorKind.STABLE_RAIL_DIVIDER, ox = -1.08f, oz = 1.20f, yaw = 0f, rad = 0f)
        prop("st_rail_w2", FLOOR_MAIN, 29, 8, DecorKind.STABLE_RAIL_DIVIDER, ox = -1.08f, oz = 1.20f, yaw = 0f, rad = 0f)
        prop("st_rail_w3", FLOOR_MAIN, 29, 12, DecorKind.STABLE_RAIL_DIVIDER, ox = -1.08f, oz = 0f, yaw = 0f, rad = 0f)
        prop("st_rail_e1", FLOOR_MAIN, 31, 5, DecorKind.STABLE_RAIL_DIVIDER, ox = 1.08f, oz = 1.20f, yaw = 0f, rad = 0f)
        prop("st_rail_e2", FLOOR_MAIN, 31, 8, DecorKind.STABLE_RAIL_DIVIDER, ox = 1.08f, oz = 1.20f, yaw = 0f, rad = 0f)
        prop("st_rail_e3", FLOOR_MAIN, 31, 12, DecorKind.STABLE_RAIL_DIVIDER, ox = 1.08f, oz = 0f, yaw = 0f, rad = 0f)
        // THE SINGLE STATIONARY EYE-TRACKING SKELETAL HORSE inside sealed Stall #5 (32..33, 8..9)!
        prop("st_skeletal_horse", FLOOR_MAIN, 32, 8, DecorKind.SKELETAL_HORSE, ox = 0.65f, oz = 1.15f, yaw = -PI.toFloat() * 0.5f, rad = 0.52f)
        // Sparse hay barrels/crates neatly tucked outside blocked stalls (NOT inside Stall #5!)
        prop("st_barrel_n", FLOOR_MAIN, 30, 5, DecorKind.WINE_BARREL, oz = -0.55f, rad = 0.32f)
        prop("st_crate_nw", FLOOR_MAIN, 28, 6, DecorKind.WOOD_CRATE, ox = 0.35f, oz = 0.10f, rad = 0.40f)
        prop("st_barrel_ne", FLOOR_MAIN, 32, 6, DecorKind.WINE_BARREL, ox = 0.45f, oz = 0.20f, rad = 0.32f)
        prop("st_barrel_w", FLOOR_MAIN, 27, 6, DecorKind.WINE_BARREL, ox = -0.45f, oz = 0.45f, rad = 0.32f)
        prop("st_crate_s1", FLOOR_MAIN, 28, 13, DecorKind.WOOD_CRATE, ox = 0.35f, oz = 0.42f, rad = 0.40f)

        // === FLOOR 1: STORAGE (1..3, 3..5) ===
        prop("f1_stor_crate_1", FLOOR_MAIN, 1, 3, DecorKind.WOOD_CRATE, ox = -0.45f, oz = -0.45f, rad = 0.40f)
        prop("f1_stor_crate_2", FLOOR_MAIN, 1, 5, DecorKind.WOOD_CRATE, ox = -0.45f, oz = 0.45f, rad = 0.40f)
        prop("f1_stor_barrel", FLOOR_MAIN, 3, 3, DecorKind.WINE_BARREL, ox = 0.45f, oz = -0.45f, rad = 0.32f)
        prop("f1_stor_rack", FLOOR_MAIN, 1, 4, DecorKind.ARCHIVE_RACK, ox = -0.56f, yaw = PI.toFloat() * 0.5f, rad = 0.36f)
        prop("f1_stor_table", FLOOR_MAIN, 3, 4, DecorKind.SIDE_TABLE, ox = 0.48f, oz = -0.10f, rad = 0.34f)
        prop("f1_stor_candel", FLOOR_MAIN, 2, 5, DecorKind.FLOOR_CANDELABRA, ox = -0.35f, oz = 0.45f, rad = 0.24f)
        prop("f1_stor_barrel_2", FLOOR_MAIN, 1, 5, DecorKind.WINE_BARREL, ox = 0.48f, oz = 0.48f, rad = 0.32f)

        // === FLOOR 1: SMALL CLOSET (5..6, 3..5) ===
        prop("f1_smclos_barrel", FLOOR_MAIN, 5, 3, DecorKind.WINE_BARREL, ox = -0.45f, oz = -0.45f, rad = 0.32f)
        prop("f1_smclos_crate", FLOOR_MAIN, 5, 4, DecorKind.WOOD_CRATE, ox = -0.45f, rad = 0.40f)
        prop("f1_smclos_barrel_2", FLOOR_MAIN, 6, 4, DecorKind.WINE_BARREL, ox = 0.52f, oz = -0.35f, rad = 0.32f)
        prop("f1_smclos_paint", FLOOR_MAIN, 6, 3, DecorKind.WALL_PAINTING, oz = -1.195f, yaw = 0f, rad = 0f)

        // === FLOOR 1: BIG CLOSET (12..14, 3..5) ===
        prop("f1_bigclos_crate_1", FLOOR_MAIN, 14, 3, DecorKind.WOOD_CRATE, ox = 0.45f, oz = -0.45f, rad = 0.40f)
        prop("f1_bigclos_crate_2", FLOOR_MAIN, 14, 5, DecorKind.WOOD_CRATE, ox = 0.45f, oz = 0.45f, rad = 0.40f)
        prop("f1_bigclos_barrel", FLOOR_MAIN, 12, 3, DecorKind.WINE_BARREL, ox = -0.45f, oz = -0.45f, rad = 0.32f)
        prop("f1_bigclos_crate_3", FLOOR_MAIN, 12, 4, DecorKind.WOOD_CRATE, ox = -0.48f, oz = -0.10f, rad = 0.40f)
        prop("f1_bigclos_barrel_2", FLOOR_MAIN, 14, 5, DecorKind.WINE_BARREL, ox = -0.42f, oz = 0.48f, rad = 0.32f)
        prop("f1_bigclos_candel", FLOOR_MAIN, 13, 5, DecorKind.FLOOR_CANDELABRA, ox = 0.45f, oz = 0.45f, rad = 0.24f)

        // === FLOOR 1: SURVEILLANCE ROOM (16..19, 3..5) — keep c(17,6) mouth (17,5) clear! ===
        prop("f1_surv_wall", FLOOR_MAIN, 18, 3, DecorKind.CONTROL_MONITOR_WALL, oz = -0.62f, yaw = 0f, rad = 0.44f)
        prop("f1_surv_chair", FLOOR_MAIN, 18, 4, DecorKind.ARMCHAIR, oz = 0.25f, yaw = PI.toFloat(), rad = 0.34f)
        prop("f1_surv_rack", FLOOR_MAIN, 16, 4, DecorKind.ARCHIVE_RACK, ox = -0.58f, yaw = PI.toFloat() * 0.5f, rad = 0.36f)
        prop("f1_surv_table", FLOOR_MAIN, 16, 5, DecorKind.SIDE_TABLE, ox = -0.48f, oz = 0.35f, rad = 0.34f)
        prop("f1_surv_paint", FLOOR_MAIN, 16, 3, DecorKind.WALL_PAINTING, oz = -1.195f, yaw = 0f, rad = 0f)
        prop("f1_surv_candel", FLOOR_MAIN, 19, 4, DecorKind.FLOOR_CANDELABRA, ox = 0.52f, oz = 0f, rad = 0.24f)

        // === FLOOR 1: KITCHEN (1..3, 7..9) ===
        prop("f1_kitch_stove", FLOOR_MAIN, 1, 8, DecorKind.KITCHEN_STOVE, ox = -0.56f, yaw = PI.toFloat() * 0.5f, rad = 0.42f)
        prop("f1_kitch_crate", FLOOR_MAIN, 3, 9, DecorKind.WOOD_CRATE, ox = 0.40f, oz = 0.40f, rad = 0.40f)
        prop("f1_kitch_table", FLOOR_MAIN, 2, 8, DecorKind.SIDE_TABLE, rad = 0.34f)
        prop("f1_kitch_barrel_1", FLOOR_MAIN, 1, 7, DecorKind.WINE_BARREL, ox = -0.48f, oz = -0.45f, rad = 0.32f)
        prop("f1_kitch_barrel_2", FLOOR_MAIN, 1, 9, DecorKind.WINE_BARREL, ox = -0.48f, oz = 0.45f, rad = 0.32f)
        prop("f1_kitch_rack", FLOOR_MAIN, 3, 7, DecorKind.ARCHIVE_RACK, ox = 0.56f, oz = 0.22f, yaw = -PI.toFloat() * 0.5f, rad = 0.36f)

        // === FLOOR 1: BATHROOM (5..6, 7..9) — keep door(7,8) & c(7,9) clear! ===
        prop("f1_bath_toilet", FLOOR_MAIN, 5, 7, DecorKind.TOILET_PORCELAIN, ox = -0.35f, oz = -0.52f, yaw = 0f, rad = 0.30f)
        prop("f1_bath_sink", FLOOR_MAIN, 5, 9, DecorKind.SINK_VANITY, ox = -0.45f, oz = 0.45f, yaw = PI.toFloat() * 0.5f, rad = 0.30f)
        prop("f1_bath_table", FLOOR_MAIN, 5, 8, DecorKind.SIDE_TABLE, ox = -0.50f, rad = 0.34f)
        prop("f1_bath_paint", FLOOR_MAIN, 6, 9, DecorKind.WALL_PAINTING, oz = 1.195f, yaw = PI.toFloat(), rad = 0f)

        // === FLOOR 1: INTERROGATION ROOM (15..19, 7..9) — keep door(14,8) & c(17,6) clear! ===
        prop("f1_interr_table", FLOOR_MAIN, 17, 8, DecorKind.INTERROGATION_TABLE, yaw = 0f, rad = 0.52f)
        prop("f1_interr_chair", FLOOR_MAIN, 17, 9, DecorKind.ARMCHAIR, oz = 0.15f, yaw = PI.toFloat(), rad = 0.34f)
        prop("f1_interr_chair_e", FLOOR_MAIN, 18, 8, DecorKind.ARMCHAIR, ox = 0.28f, yaw = -PI.toFloat() * 0.5f, rad = 0.34f)
        prop("f1_interr_rack", FLOOR_MAIN, 15, 9, DecorKind.ARCHIVE_RACK, ox = 0.25f, oz = 0.58f, yaw = PI.toFloat(), rad = 0.36f)
        prop("f1_interr_candel", FLOOR_MAIN, 19, 9, DecorKind.FLOOR_CANDELABRA, ox = 0.48f, oz = 0.45f, rad = 0.24f)
        prop("f1_interr_paint", FLOOR_MAIN, 18, 9, DecorKind.WALL_PAINTING, oz = 1.195f, yaw = PI.toFloat(), rad = 0f)

        // === FLOOR 1: GRAND MAIN HALL (8..13, 6..13) — IMAGE 1 EXACT SYMMETRY, CLEAR OF ALL DOORS & SHORTCUTS! ===
        prop("f1_hall_pillar_w", FLOOR_MAIN, 8, 7, DecorKind.GOTHIC_PILLAR, ox = -0.45f, oz = 0.35f, rad = 0.34f)
        prop("f1_hall_pillar_e", FLOOR_MAIN, 13, 7, DecorKind.GOTHIC_PILLAR, ox = 0.45f, oz = 0.35f, rad = 0.34f)
        prop("f1_hall_rug", FLOOR_MAIN, 10, 10, DecorKind.CRIMSON_RUG, ox = 1.15f, rad = 0f)
        prop("f1_hall_sofa_w", FLOOR_MAIN, 9, 10, DecorKind.VELVET_SOFA, ox = -0.35f, yaw = PI.toFloat() * 0.5f, rad = 0.44f)
        prop("f1_hall_sofa_e", FLOOR_MAIN, 12, 10, DecorKind.VELVET_SOFA, ox = 0.35f, yaw = -PI.toFloat() * 0.5f, rad = 0.44f)
        prop("f1_hall_sofa_s", FLOOR_MAIN, 10, 11, DecorKind.VELVET_SOFA, ox = 1.15f, oz = 0.45f, yaw = PI.toFloat(), rad = 0.44f)
        prop("f1_hall_coffee", FLOOR_MAIN, 10, 10, DecorKind.SIDE_TABLE, ox = 1.15f, rad = 0.34f)
        prop("f1_hall_clock", FLOOR_MAIN, 13, 10, DecorKind.GRANDFATHER_CLOCK, ox = 0.58f, yaw = -PI.toFloat() * 0.5f, rad = 0.30f)
        prop("f1_hall_candel", FLOOR_MAIN, 13, 13, DecorKind.FLOOR_CANDELABRA, ox = 0.50f, oz = 0.45f, rad = 0.24f)
        prop("f1_hall_candel_w", FLOOR_MAIN, 8, 10, DecorKind.FLOOR_CANDELABRA, ox = -0.50f, oz = 0.35f, rad = 0.24f)
        prop("f1_hall_candel_n", FLOOR_MAIN, 11, 7, DecorKind.FLOOR_CANDELABRA, ox = 0.10f, oz = -0.45f, rad = 0.24f)
        prop("f1_hall_table_sw", FLOOR_MAIN, 9, 13, DecorKind.SIDE_TABLE, ox = 0.20f, oz = 0.50f, rad = 0.34f)
        prop("f1_hall_paint_w", FLOOR_MAIN, 8, 11, DecorKind.WALL_PAINTING, ox = -1.195f, yaw = PI.toFloat() * 0.5f, rad = 0f)
        prop("f1_hall_paint_e", FLOOR_MAIN, 13, 11, DecorKind.WALL_PAINTING, ox = 1.195f, yaw = -PI.toFloat() * 0.5f, rad = 0f)

        // === FLOOR 1: DINING ROOM (1..6, 11..13) — keep c(7,13) mouth (6,13) & door(7,12) clear! ===
        prop("f1_din_candel", FLOOR_MAIN, 1, 13, DecorKind.FLOOR_CANDELABRA, ox = -0.48f, oz = 0.45f, rad = 0.24f)
        prop("f1_din_candel_e", FLOOR_MAIN, 5, 13, DecorKind.FLOOR_CANDELABRA, ox = -0.15f, oz = 0.48f, rad = 0.24f)
        prop("f1_din_table_w", FLOOR_MAIN, 1, 12, DecorKind.SIDE_TABLE, ox = -0.52f, rad = 0.34f)
        prop("f1_din_paint", FLOOR_MAIN, 4, 13, DecorKind.WALL_PAINTING, oz = 1.195f, yaw = PI.toFloat(), rad = 0f)
        prop("f1_din_paint_2", FLOOR_MAIN, 2, 13, DecorKind.WALL_PAINTING, oz = 1.195f, yaw = PI.toFloat(), rad = 0f)
        prop("f1_din_paint_n", FLOOR_MAIN, 3, 11, DecorKind.WALL_PAINTING, oz = -1.195f, yaw = 0f, rad = 0f)

        // === FLOOR 1: LIVING ROOM (15..19, 11..13) — keep door(14,12) clear! ===
        prop("f1_liv_fireplace", FLOOR_MAIN, 17, 13, DecorKind.GOTHIC_FIREPLACE, oz = 0.56f, yaw = PI.toFloat(), rad = 0.52f)
        prop("f1_liv_sofa", FLOOR_MAIN, 17, 11, DecorKind.VELVET_SOFA, oz = -0.45f, yaw = 0f, rad = 0.44f)
        prop("f1_liv_chair", FLOOR_MAIN, 19, 11, DecorKind.ARMCHAIR, ox = 0.25f, oz = -0.25f, yaw = -PI.toFloat() * 0.7f, rad = 0.34f)
        prop("f1_liv_chair_2", FLOOR_MAIN, 18, 12, DecorKind.ARMCHAIR, ox = 0.35f, oz = 0.30f, yaw = -PI.toFloat() * 0.75f, rad = 0.34f)
        prop("f1_liv_coffee", FLOOR_MAIN, 17, 12, DecorKind.SIDE_TABLE, rad = 0.34f)
        prop("f1_liv_candel", FLOOR_MAIN, 19, 13, DecorKind.FLOOR_CANDELABRA, ox = 0.48f, oz = 0.48f, rad = 0.24f)
        prop("f1_liv_paint_w", FLOOR_MAIN, 15, 11, DecorKind.WALL_PAINTING, oz = -1.195f, yaw = 0f, rad = 0f)
        prop("f1_liv_paint_e", FLOOR_MAIN, 18, 11, DecorKind.WALL_PAINTING, oz = -1.195f, yaw = 0f, rad = 0f)
        prop("f1_liv_rug", FLOOR_MAIN, 17, 12, DecorKind.CRIMSON_RUG, rad = 0f)

        // === FLOOR 2: GUEST BEDROOM (1..4, 3..5) — keep c(2,6) mouth (2,5) & door(5,4) clear! ===
        prop("f2_guest_bed", FLOOR_KINGS, 1, 4, DecorKind.ROYAL_BED, ox = 0.15f, yaw = PI.toFloat() * 0.5f, rad = 0.72f)
        prop("f2_guest_table", FLOOR_KINGS, 1, 3, DecorKind.SIDE_TABLE, ox = -0.45f, oz = -0.45f, rad = 0.34f)
        prop("f2_guest_chair", FLOOR_KINGS, 3, 5, DecorKind.ARMCHAIR, ox = 0.20f, oz = 0.30f, yaw = PI.toFloat(), rad = 0.34f)
        prop("f2_guest_candel", FLOOR_KINGS, 1, 5, DecorKind.FLOOR_CANDELABRA, ox = -0.48f, oz = 0.45f, rad = 0.24f)
        prop("f2_guest_rug", FLOOR_KINGS, 3, 4, DecorKind.CRIMSON_RUG, rad = 0f)
        prop("f2_guest_paint", FLOOR_KINGS, 3, 3, DecorKind.WALL_PAINTING, oz = -1.195f, yaw = 0f, rad = 0f)

        // === FLOOR 2: PLAYER'S BEDROOM (1..4, 7..8 — SMALLEST ROOM ON FLOOR 2!) ===
        // STRICTLY 3 ITEMS ONLY: 1. BED  2. BARREL  3. SMALL DRAWER (in initialFurniture!)
        prop("f2_player_bed", FLOOR_KINGS, 1, 7, DecorKind.PRISON_COT, ox = -0.10f, oz = -0.15f, yaw = 0f, rad = 0.46f)
        prop("f2_player_barrel", FLOOR_KINGS, 1, 8, DecorKind.WINE_BARREL, ox = -0.45f, oz = 0.40f, rad = 0.32f)
        // ZERO rugs, ZERO chairs, ZERO candles, ZERO paintings, ZERO extra items in Player's Bedroom!

        // === FLOOR 2: BATHROOM (1..4, 10..13) — keep c(2,9) mouth (2,10) & door(5,11) clear! ===
        prop("f2_bath_tub", FLOOR_KINGS, 1, 11, DecorKind.BATHTUB, ox = -0.35f, yaw = PI.toFloat() * 0.5f, rad = 0.54f)
        prop("f2_bath_toilet", FLOOR_KINGS, 3, 13, DecorKind.TOILET_PORCELAIN, oz = 0.52f, yaw = PI.toFloat(), rad = 0.30f)
        prop("f2_bath_sink", FLOOR_KINGS, 1, 13, DecorKind.SINK_VANITY, ox = -0.45f, oz = 0.45f, yaw = PI.toFloat() * 0.5f, rad = 0.30f)
        prop("f2_bath_table", FLOOR_KINGS, 4, 13, DecorKind.SIDE_TABLE, ox = 0.48f, oz = 0.45f, rad = 0.34f)
        prop("f2_bath_candel", FLOOR_KINGS, 1, 10, DecorKind.FLOOR_CANDELABRA, ox = -0.48f, oz = -0.45f, rad = 0.24f)
        prop("f2_bath_paint", FLOOR_KINGS, 3, 10, DecorKind.WALL_PAINTING, oz = -1.195f, yaw = 0f, rad = 0f)

        // === FLOOR 2: NOSFERATU'S LOCKED CHAMBER (14..19, 3..5 — ZERO CROSSES, SEALED!) ===
        prop("f2_nosf_coffin", FLOOR_KINGS, 17, 4, DecorKind.NOSFERATU_COFFIN, ox = 0.45f, yaw = -PI.toFloat() * 0.5f, rad = 0.65f)
        prop("f2_nosf_rug", FLOOR_KINGS, 17, 4, DecorKind.CRIMSON_RUG, rad = 0f)
        prop("f2_nosf_candel", FLOOR_KINGS, 19, 3, DecorKind.FLOOR_CANDELABRA, ox = 0.45f, oz = -0.45f, rad = 0.24f)

        // === FLOOR 2: LIBRARY & STUDY (14..19, 7..9) — keep door(13,8) & c(17,10) mouth (17,9) clear! ===
        prop("f2_study_desk", FLOOR_KINGS, 16, 9, DecorKind.STUDY_DESK, oz = 0.30f, yaw = PI.toFloat(), rad = 0.48f)
        prop("f2_study_chair", FLOOR_KINGS, 18, 9, DecorKind.ARMCHAIR, ox = 0.10f, oz = 0.30f, yaw = -PI.toFloat() * 0.8f, rad = 0.34f)
        prop("f2_study_table", FLOOR_KINGS, 15, 8, DecorKind.SIDE_TABLE, ox = -0.10f, oz = -0.25f, rad = 0.34f)
        prop("f2_study_candel", FLOOR_KINGS, 14, 9, DecorKind.FLOOR_CANDELABRA, ox = -0.45f, oz = 0.45f, rad = 0.24f)
        prop("f2_study_paint", FLOOR_KINGS, 14, 9, DecorKind.WALL_PAINTING, oz = 1.195f, yaw = PI.toFloat(), rad = 0f)
        prop("f2_study_rug", FLOOR_KINGS, 16, 8, DecorKind.CRIMSON_RUG, rad = 0f)

        // === FLOOR 2: HOBBIES & WORK ROOM (8..11, 11..13) — keep door(9,10) clear! ===
        prop("f2_hob_piano", FLOOR_KINGS, 9, 13, DecorKind.GRAND_PIANO, ox = 0.0f, oz = 0.10f, yaw = PI.toFloat(), rad = 0.90f)
        prop("f2_hob_rack", FLOOR_KINGS, 11, 11, DecorKind.ARCHIVE_RACK, ox = 0.56f, oz = 0.25f, yaw = -PI.toFloat() * 0.5f, rad = 0.36f)
        prop("f2_hob_table", FLOOR_KINGS, 11, 13, DecorKind.SIDE_TABLE, ox = 0.48f, oz = 0.42f, rad = 0.34f)
        prop("f2_hob_chair", FLOOR_KINGS, 11, 12, DecorKind.ARMCHAIR, ox = 0.32f, oz = 0.05f, yaw = -PI.toFloat() * 0.75f, rad = 0.34f)
        prop("f2_hob_candel", FLOOR_KINGS, 8, 11, DecorKind.FLOOR_CANDELABRA, ox = -0.48f, oz = -0.40f, rad = 0.24f)
        prop("f2_hob_paint", FLOOR_KINGS, 8, 12, DecorKind.WALL_PAINTING, ox = -1.195f, yaw = PI.toFloat() * 0.5f, rad = 0f)
        prop("f2_hob_rug", FLOOR_KINGS, 10, 12, DecorKind.CRIMSON_RUG, rad = 0f)

        // === FLOOR 2: LARGE STORAGE (14..19, 11..13) — keep door(13,12) & c(17,10) mouth (17,11) clear! ===
        prop("f2_lstor_crate_1", FLOOR_KINGS, 19, 11, DecorKind.WOOD_CRATE, ox = 0.45f, oz = -0.40f, rad = 0.40f)
        prop("f2_lstor_crate_2", FLOOR_KINGS, 19, 13, DecorKind.WOOD_CRATE, ox = 0.45f, oz = 0.45f, rad = 0.40f)
        prop("f2_lstor_crate_3", FLOOR_KINGS, 14, 13, DecorKind.WOOD_CRATE, ox = -0.45f, oz = 0.45f, rad = 0.40f)
        prop("f2_lstor_barrel", FLOOR_KINGS, 16, 13, DecorKind.WINE_BARREL, ox = -0.15f, oz = 0.45f, rad = 0.32f)
        prop("f2_lstor_barrel_2", FLOOR_KINGS, 14, 11, DecorKind.WINE_BARREL, ox = -0.45f, oz = -0.45f, rad = 0.32f)
        prop("f2_lstor_rack", FLOOR_KINGS, 17, 13, DecorKind.ARCHIVE_RACK, ox = 0.25f, oz = 0.58f, yaw = PI.toFloat(), rad = 0.36f)
        prop("f2_lstor_rack_n", FLOOR_KINGS, 15, 11, DecorKind.ARCHIVE_RACK, oz = -0.58f, yaw = 0f, rad = 0.36f)
        prop("f2_lstor_barrel_e", FLOOR_KINGS, 19, 12, DecorKind.WINE_BARREL, ox = 0.50f, oz = -0.05f, rad = 0.32f)
        prop("f2_lstor_table", FLOOR_KINGS, 16, 12, DecorKind.SIDE_TABLE, ox = -0.30f, oz = 0.05f, rad = 0.34f)

        // === FLOOR 2: SECOND FLOOR GRAND HALL (6..12, 3..9) ===
        prop("f2_hall_rug", FLOOR_KINGS, 10, 7, DecorKind.CRIMSON_RUG, ox = -0.55f, rad = 0f)
        prop("f2_hall_candel", FLOOR_KINGS, 12, 6, DecorKind.FLOOR_CANDELABRA, ox = 0.45f, oz = -0.45f, rad = 0.24f)
        prop("f2_hall_candel_w", FLOOR_KINGS, 6, 9, DecorKind.FLOOR_CANDELABRA, ox = -0.48f, oz = 0.30f, rad = 0.24f)
        prop("f2_hall_clock", FLOOR_KINGS, 12, 3, DecorKind.GRANDFATHER_CLOCK, ox = 0.45f, oz = -0.55f, yaw = 0f, rad = 0.30f)
        prop("f2_hall_sofa", FLOOR_KINGS, 10, 3, DecorKind.VELVET_SOFA, ox = 0.55f, oz = -0.50f, yaw = 0f, rad = 0.44f)
        prop("f2_hall_table", FLOOR_KINGS, 12, 5, DecorKind.SIDE_TABLE, ox = 0.48f, rad = 0.34f)
        prop("f2_hall_paint_w", FLOOR_KINGS, 6, 6, DecorKind.WALL_PAINTING, ox = -1.195f, yaw = PI.toFloat() * 0.5f, rad = 0f)
        prop("f2_hall_paint_n", FLOOR_KINGS, 10, 3, DecorKind.WALL_PAINTING, oz = -1.195f, yaw = 0f, rad = 0f)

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
        // Outdoor Giant Electric Generator collider
        val (gx, gz) = tileCenter(GIANT_GENERATOR_TILE.first, GIANT_GENERATOR_TILE.second)
        cols += StaticCollider(FLOOR_MAIN, gx - 1.32f, gx + 1.32f, gz - 0.88f, gz + 0.88f)
        // Sealed Horse Stable Stall #5 (Skeletal Horse), Stall #2 & Stall #6 solid wall-to-wall rail colliders (ZERO walkthrough!)
        cols += StaticCollider(FLOOR_MAIN, 32.0f * TILE_SIZE - 0.24f, 32.0f * TILE_SIZE + 0.04f, 8.0f * TILE_SIZE, 10.0f * TILE_SIZE)
        cols += StaticCollider(FLOOR_MAIN, 29.0f * TILE_SIZE - 0.04f, 29.0f * TILE_SIZE + 0.24f, 8.0f * TILE_SIZE, 10.0f * TILE_SIZE)
        cols += StaticCollider(FLOOR_MAIN, 32.0f * TILE_SIZE - 0.24f, 32.0f * TILE_SIZE + 0.04f, 11.0f * TILE_SIZE, 14.0f * TILE_SIZE)
        // Solid non-clippable Staircase B side railings on BOTH Floor 1 & Floor 2 (South entry & North exit stay wide open!)
        if (BETA_010_ACTIVE) {
            val railZMin = 4.0f * TILE_SIZE
            val railZMax = 6.96f * TILE_SIZE
            val westMinX = 8.0f * TILE_SIZE
            val westMaxX = 8.0f * TILE_SIZE + 0.16f
            val eastMinX = 10.0f * TILE_SIZE - 0.16f
            val eastMaxX = 10.0f * TILE_SIZE
            cols += StaticCollider(FLOOR_MAIN, westMinX, westMaxX, railZMin, railZMax)
            cols += StaticCollider(FLOOR_MAIN, eastMinX, eastMaxX, railZMin, railZMax)
            cols += StaticCollider(FLOOR_KINGS, westMinX, westMaxX, railZMin, railZMax)
            cols += StaticCollider(FLOOR_KINGS, eastMinX, eastMaxX, railZMin, railZMax)
        }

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

    // --- INTERACTIVE FURNITURE, 3 COLORED SAFES, OUTDOOR GENERATOR & SURVEILLANCE CONSOLE ---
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
            // Floor 1 — Main Manor Containers
            furn("f1_stor_cab", FLOOR_MAIN, 2, 3, FurnitureKind.CABINET, "خزانة المخزن", oz = -0.56f, yaw = 0f),
            furn("f1_stor_b_drawer", FLOOR_MAIN, 6, 3, FurnitureKind.DRAWER, "درج الخزان الصغير", ox = 0.25f, oz = -0.56f, yaw = 0f),
            furn("f1_bigclos_chest", FLOOR_MAIN, 13, 3, FurnitureKind.CHEST, "صندوق الخزان الكبير", oz = -0.52f, yaw = 0f),
            furn("f1_surv_console", FLOOR_MAIN, 19, 3, FurnitureKind.SECURITY_CONSOLE, "جهاز المراقبة", ox = 0.45f, oz = -0.35f, yaw = -PI.toFloat() * 0.5f, noteAr = "تقرير شاشات المراقبة"),
            furn("f1_surv_drawer", FLOOR_MAIN, 19, 5, FurnitureKind.DRAWER, "درج المراقبة", ox = 0.45f, oz = 0.35f, yaw = -PI.toFloat() * 0.5f),
            furn("f1_kitch_cab", FLOOR_MAIN, 3, 8, FurnitureKind.CABINET, "خزانة المطبخ", ox = 0.45f, yaw = -PI.toFloat() * 0.5f),
            furn("f1_interr_drawer", FLOOR_MAIN, 15, 7, FurnitureKind.DRAWER, "درج غرفة التحقيق", oz = -0.56f, yaw = 0f),
            furn("f1_din_cab", FLOOR_MAIN, 5, 11, FurnitureKind.CABINET, "خزانة غرفة الطعام", oz = -0.56f, yaw = 0f),
            furn("f1_liv_drawer", FLOOR_MAIN, 15, 13, FurnitureKind.DRAWER, "درج غرفة الجلوس", oz = 0.56f, yaw = PI.toFloat()),
            furn("f1_blue_safe", FLOOR_MAIN, 19, 7, FurnitureKind.BLUE_SAFE, "الخزنة الزرقاء", ox = 0.45f, oz = -0.45f, yaw = -PI.toFloat() * 0.5f, reqItem = ItemId.BLUE_KEY),

            // Floor 1 — OUTDOOR Giant Electric Generator (between Manor & Horse Stable!)
            furn("f1_giant_generator", FLOOR_MAIN, 23, 8, FurnitureKind.GIANT_GENERATOR, "المولد الكهربائي الكبير", yaw = 0f),

            // Floor 1 — Detached Horse Stable Container (GREEN_SAFE in Stall #1 NW corner!)
            furn("st_green_safe", FLOOR_MAIN, 27, 5, FurnitureKind.GREEN_SAFE, "الخزنة الخضراء", ox = -0.45f, oz = -0.45f, yaw = 0f, reqItem = ItemId.GREEN_KEY),
            furn("st_tool_chest", FLOOR_MAIN, 33, 5, FurnitureKind.CHEST, "صندوق أدوات الاصطبل", ox = 0.45f, oz = -0.45f, yaw = -PI.toFloat() * 0.5f),
            furn("st_drawer_s", FLOOR_MAIN, 27, 12, FurnitureKind.DRAWER, "درج الاصطبل", ox = -0.56f, oz = 0f, yaw = PI.toFloat() * 0.5f),

            // Floor 2 — Second Floor (PLAYER BEDROOM keeps bed + barrel only, clear of shortcuts!)
            furn("f2_guest_drawer", FLOOR_KINGS, 4, 3, FurnitureKind.DRAWER, "درج غرفة الضيوف", ox = 0.45f, oz = -0.45f, yaw = -PI.toFloat() * 0.5f),
            furn("f2_red_safe", FLOOR_KINGS, 14, 7, FurnitureKind.RED_SAFE, "الخزنة الحمراء", ox = -0.45f, oz = -0.45f, yaw = 0f, reqItem = ItemId.RED_KEY),
            furn("f2_study_drawer", FLOOR_KINGS, 19, 9, FurnitureKind.DRAWER, "درج المكتبة", ox = 0.45f, oz = 0.45f, yaw = -PI.toFloat() * 0.5f),
            furn("f2_hobbies_cab", FLOOR_KINGS, 8, 13, FurnitureKind.CABINET, "خزانة الهوايات", ox = -0.45f, oz = 0.45f, yaw = PI.toFloat()),
            furn("f2_lstor_chest", FLOOR_KINGS, 15, 13, FurnitureKind.CHEST, "صندوق التخزين الكبير", oz = 0.52f, yaw = PI.toFloat())
        )
    }

    // --- HIDING WARDROBES (Logical Placement, Clear of Doors & Hallways!) ---
    fun initialHidingSpots(): List<HidingSpot> {
        fun spot(id: String, floor: Int, tx: Int, tz: Int, nameAr: String, exitOx: Float, exitOz: Float, lookYaw: Float): HidingSpot {
            val (x, z) = tileCenter(tx, tz)
            return HidingSpot(id, floor, nameAr, x, z, x + exitOx, z + exitOz, lookYaw)
        }
        return listOf(
            // Floor 1: Small hiding closet (Small Closet / Storage) + Large Closet + Dining NW corner (clear of c(7,13)!) + Horse Stable
            spot("hide_f1_smclos", FLOOR_MAIN, 5, 5, "خزانة صغيرة للاختباء", 1.15f, -0.35f, PI.toFloat() * 0.5f),
            spot("hide_f1_bigclos", FLOOR_MAIN, 14, 4, "خزانة كبيرة للاختباء", -1.15f, 0f, -PI.toFloat() * 0.5f),
            spot("hide_f1_dining", FLOOR_MAIN, 1, 11, "خزانة ملابس غرفة الطعام", 1.15f, 0f, PI.toFloat() * 0.5f),
            spot("hide_f1_stable", FLOOR_MAIN, 27, 11, "خزانة الاصطبل", 1.15f, 0f, PI.toFloat() * 0.5f),
            // Floor 2: Large Storage Room + Guest Bedroom (NO hiding wardrobe inside Player Bedroom!)
            spot("hide_f2_lstor", FLOOR_KINGS, 18, 11, "خزانة التخزين الكبيرة", -1.15f, 0.25f, -PI.toFloat() * 0.5f),
            spot("hide_f2_guest", FLOOR_KINGS, 4, 5, "خزانة غرفة الضيوف", -1.15f, -0.25f, -PI.toFloat() * 0.5f)
        )
    }

    // --- NOISE FLOOR TRAPS ---
    fun initialFloorTraps(): List<NoiseFloorTrap> {
        fun trap(id: String, floor: Int, tx: Int, tz: Int, kind: FloorTrapKind, room: String): NoiseFloorTrap {
            val (x, z) = tileCenter(tx, tz)
            return NoiseFloorTrap(id, floor, kind, x, z, radius = 0.92f, roomNameAr = room)
        }
        return listOf(
            trap("trap_f1_hall", FLOOR_MAIN, 10, 8, FloorTrapKind.CREAKY_PLANKS, "الصالة الرئيسية"),
            trap("trap_f1_dining", FLOOR_MAIN, 5, 12, FloorTrapKind.BROKEN_GLASS, "غرفة الطعام"),
            trap("trap_f1_garden", FLOOR_MAIN, 10, 17, FloorTrapKind.LOOSE_GRAVEL, "الحديقة الأمامية"),
            trap("trap_f1_stable", FLOOR_MAIN, 30, 9, FloorTrapKind.CREAKY_PLANKS, "اصطبل الأحصنة"),
            trap("trap_f2_hall", FLOOR_KINGS, 10, 8, FloorTrapKind.CREAKY_PLANKS, "صالة الطابق الثاني")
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

        // Front & East Garden — Atmospheric Gothic Blue Moonlight!
        addFixture(FLOOR_MAIN, 10, 19, 3.20f, 0.46f, 0.68f, 1.0f, 18.0f) // Fountain moonbeam
        addFixture(FLOOR_MAIN, 3, 18, 2.75f, 1.0f, 0.72f, 0.36f, 12.0f)  // Gazebo warm lanterns
        addFixture(FLOOR_MAIN, 18, 19, 3.00f, 0.44f, 0.64f, 1.0f, 14.0f) // Nosferatu Statue
        addFixture(FLOOR_MAIN, 23, 8, 2.65f, 0.34f, 0.88f, 1.0f, 14.0f)  // OUTDOOR Generator Cyan!
        addFixture(FLOOR_MAIN, 10, 1, 3.00f, 0.46f, 0.68f, 1.0f, 14.0f)  // North garden rear

        // Detached Horse Stable — Dim eerie amber/cold blue glow highlighting Skeletal Horse!
        addFixture(FLOOR_MAIN, 30, 8, 2.75f, 1.0f, 0.62f, 0.28f, 13.5f)
        addFixture(FLOOR_MAIN, 32, 8, 2.35f, 0.56f, 0.78f, 1.0f, 9.5f)   // Cold moonlight on Skeletal Horse!

        // Floor 1 — Main Manor Interior
        addFixture(FLOOR_MAIN, 10, 9, 2.85f, 1.0f, 0.72f, 0.38f, 15.0f)  // Main Hall
        addFixture(FLOOR_MAIN, 3, 12, 2.75f, 1.0f, 0.68f, 0.36f, 12.5f)  // Dining Room
        addWallTorch(FLOOR_MAIN, 2, 8, -1f, 0f, 1.0f, 0.70f, 0.38f, 11.5f) // Kitchen
        addWallTorch(FLOOR_MAIN, 17, 8, 0f, -1f, 1.0f, 0.66f, 0.32f, 11.5f) // Interrogation
        addFixture(FLOOR_MAIN, 17, 13, 1.25f, 1.0f, 0.52f, 0.20f, 12.5f) // Living Room Fireplace
        addFixture(FLOOR_MAIN, 18, 4, 2.25f, 0.32f, 0.96f, 0.56f, 11.0f) // Surveillance CRT Green

        // Floor 2 — Second Floor Interior
        addFixture(FLOOR_KINGS, 10, 7, 2.85f, 0.62f, 0.74f, 1.0f, 14.5f) // Upper Hall
        addWallTorch(FLOOR_KINGS, 3, 7, -1f, 0f, 1.0f, 0.66f, 0.34f, 10.5f) // Player Bedroom
        addWallTorch(FLOOR_KINGS, 2, 4, -1f, 0f, 1.0f, 0.66f, 0.32f, 11.0f) // Guest Bedroom
        addWallTorch(FLOOR_KINGS, 16, 8, 0f, -1f, 1.0f, 0.56f, 0.32f, 11.5f) // Study & Red Safe
        addWallTorch(FLOOR_KINGS, 10, 12, 0f, 1f, 1.0f, 0.68f, 0.34f, 11.5f) // Hobbies Room
        addWallTorch(FLOOR_KINGS, 16, 12, 0f, 1f, 1.0f, 0.64f, 0.30f, 11.5f) // Large Storage

        list
    }

    // --- 9 ACTIVE TOOLS, ZERO WEAPONS, 4 RANDOMIZED SOFTLOCK-FREE WELL-DISTRIBUTED PRESETS ---
    // The 6 keys/crowbar spawn VISIBLY OUT IN THE OPEN on real tables, desks, barrels & crates
    // across the Manor & Stable (revealed = true, containerFurnitureId = null).
    // The 3 escape parts (Fuse, Handle, Gate Key) stay locked inside the 3 colored safes!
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

        fun addOnSurface(uid: String, itemId: ItemId, floor: Int, tx: Int, tz: Int, ox: Float, oz: Float, yOff: Float, yaw: Float = 0.4f) {
            val (cx, cz) = tileCenter(tx, tz)
            val wx = cx + ox
            val wz = cz + oz
            val wy = floorBaseY(floor) + yOff
            list += WorldItem(
                uid = uid, itemId = itemId, floor = floor,
                worldX = wx, worldY = wy, worldZ = wz,
                restingYaw = yaw,
                roomNameAr = roomNameAt(floor, wx, wz),
                collected = false, revealed = true, containerFurnitureId = null
            )
        }

        when (presetIndex % ITEM_PRESET_COUNT) {
            0 -> {
                addOnSurface("b010_lib_key", ItemId.LIBRARY_KEY, FLOOR_KINGS, 1, 8, -0.45f, 0.40f, 0.90f, 0.6f)            // Player Bedroom barrel
                addOnSurface("b010_storb_key", ItemId.STORAGE_B_KEY, FLOOR_MAIN, 2, 8, 0.14f, 0.14f, 0.72f, 1.1f)         // Kitchen prep table
                addOnSurface("b010_crowbar", ItemId.RUSTED_CROWBAR, FLOOR_KINGS, 11, 13, 0.48f - 0.12f, 0.42f - 0.12f, 0.72f, 0.3f) // Hobbies side table
                addOnSurface("b010_blue_key", ItemId.BLUE_KEY, FLOOR_MAIN, 3, 12, -0.65f, 0.05f, 0.87f, 0.9f)             // Dining banquet table
                addOnSurface("b010_red_key", ItemId.RED_KEY, FLOOR_MAIN, 30, 5, 0f, -0.55f, 0.90f, 0.5f)                  // Horse Stable barrel
                addOnSurface("b010_green_key", ItemId.GREEN_KEY, FLOOR_MAIN, 10, 10, 1.29f, 0.14f, 0.72f, 0.2f)           // Main Hall coffee table
                addInFurniture("b010_fuse", ItemId.HIGH_VOLTAGE_FUSE, "f1_blue_safe")
                addInFurniture("b010_handle", ItemId.MECHANICAL_HANDLE, "st_green_safe")
                addInFurniture("b010_gate_key", ItemId.MOUNTAIN_GATE_KEY, "f2_red_safe")
            }
            1 -> {
                addOnSurface("b010_lib_key", ItemId.LIBRARY_KEY, FLOOR_MAIN, 17, 12, 0.14f, 0.14f, 0.72f, 0.8f)           // Living Room coffee table
                addOnSurface("b010_storb_key", ItemId.STORAGE_B_KEY, FLOOR_KINGS, 1, 3, -0.31f, -0.31f, 0.72f, 0.4f)      // Guest Bedroom side table
                addOnSurface("b010_crowbar", ItemId.RUSTED_CROWBAR, FLOOR_MAIN, 16, 5, -0.36f, 0.47f, 0.72f, 1.4f)        // Surveillance side table
                addOnSurface("b010_blue_key", ItemId.BLUE_KEY, FLOOR_MAIN, 28, 6, 0.35f, 0.10f, 0.79f, 0.7f)              // Horse Stable NW crate
                addOnSurface("b010_red_key", ItemId.RED_KEY, FLOOR_MAIN, 3, 4, 0.60f, 0.02f, 0.72f, 0.2f)                 // Storage side table
                addOnSurface("b010_green_key", ItemId.GREEN_KEY, FLOOR_KINGS, 16, 12, -0.16f, 0.19f, 0.72f, 1.0f)         // F2 Large Storage table
                addInFurniture("b010_fuse", ItemId.HIGH_VOLTAGE_FUSE, "st_green_safe")
                addInFurniture("b010_handle", ItemId.MECHANICAL_HANDLE, "f2_red_safe")
                addInFurniture("b010_gate_key", ItemId.MOUNTAIN_GATE_KEY, "f1_blue_safe")
            }
            2 -> {
                addOnSurface("b010_lib_key", ItemId.LIBRARY_KEY, FLOOR_MAIN, 17, 8, -0.35f, 0.12f, 0.86f, 0.3f)           // Interrogation table
                addOnSurface("b010_storb_key", ItemId.STORAGE_B_KEY, FLOOR_KINGS, 1, 8, -0.45f, 0.40f, 0.90f, 1.2f)       // Player Bedroom barrel
                addOnSurface("b010_crowbar", ItemId.RUSTED_CROWBAR, FLOOR_KINGS, 16, 12, -0.16f, 0.19f, 0.72f, 0.5f)      // F2 Large Storage table
                addOnSurface("b010_blue_key", ItemId.BLUE_KEY, FLOOR_MAIN, 10, 10, 1.29f, 0.14f, 0.72f, 0.9f)             // Main Hall coffee table
                addOnSurface("b010_red_key", ItemId.RED_KEY, FLOOR_MAIN, 2, 8, 0.14f, 0.14f, 0.72f, 0.4f)                 // Kitchen prep table
                addOnSurface("b010_green_key", ItemId.GREEN_KEY, FLOOR_MAIN, 30, 5, 0f, -0.55f, 0.90f, 1.5f)              // Horse Stable barrel
                addInFurniture("b010_fuse", ItemId.HIGH_VOLTAGE_FUSE, "f2_red_safe")
                addInFurniture("b010_handle", ItemId.MECHANICAL_HANDLE, "f1_blue_safe")
                addInFurniture("b010_gate_key", ItemId.MOUNTAIN_GATE_KEY, "st_green_safe")
            }
            else -> {
                addOnSurface("b010_lib_key", ItemId.LIBRARY_KEY, FLOOR_MAIN, 3, 4, 0.60f, 0.02f, 0.72f, 0.6f)             // Storage side table
                addOnSurface("b010_storb_key", ItemId.STORAGE_B_KEY, FLOOR_MAIN, 3, 12, 0.65f, -0.05f, 0.87f, 0.2f)       // Dining banquet table
                addOnSurface("b010_crowbar", ItemId.RUSTED_CROWBAR, FLOOR_KINGS, 1, 3, -0.31f, -0.31f, 0.72f, 1.0f)       // Guest Bedroom side table
                addOnSurface("b010_blue_key", ItemId.BLUE_KEY, FLOOR_MAIN, 17, 12, 0.14f, 0.14f, 0.72f, 0.4f)             // Living Room coffee table
                addOnSurface("b010_red_key", ItemId.RED_KEY, FLOOR_KINGS, 11, 13, 0.36f, 0.30f, 0.72f, 1.3f)              // Hobbies side table
                addOnSurface("b010_green_key", ItemId.GREEN_KEY, FLOOR_MAIN, 16, 5, -0.36f, 0.47f, 0.72f, 0.8f)           // Surveillance side table
                addInFurniture("b010_fuse", ItemId.HIGH_VOLTAGE_FUSE, "f1_blue_safe")
                addInFurniture("b010_handle", ItemId.MECHANICAL_HANDLE, "f2_red_safe")
                addInFurniture("b010_gate_key", ItemId.MOUNTAIN_GATE_KEY, "st_green_safe")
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

    // --- ACTIVE CAST (3 CHARACTERS):
    // 1. NOSFERATU: Starts on FLOOR 1 inside Living Room (17,12). Roams Manor F1, F2, AND OUTSIDE Garden!
    // 2. WORKER DWARF: Guards the Detached Horse Stable & its front stone path.
    // 3. SKELETON: Patrols the South Front Garden courtyard.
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
            // 1. NOSFERATU — Starts inside Floor 1 Living Room, roams Floor 1, Floor 2, AND the Outdoor Garden!
            enemy(
                id = "nosferatu", type = EnemyType.NOSFERATU, floor = FLOOR_MAIN, tx = 17, tz = 12,
                patrolSpd = 2.08f, chaseSpd = 3.26f, sight = 19.0f, hear = 22.0f, minNoise = 0.22f,
                catchR = 1.00f, canChangeFloors = true, manorOnly = true,
                waypoints = listOf(
                    FloorWaypoint(FLOOR_MAIN, 17, 12),
                    FloorWaypoint(FLOOR_MAIN, 10, 10),
                    FloorWaypoint(FLOOR_MAIN, 3, 12),
                    FloorWaypoint(FLOOR_MAIN, 10, 16), // Steps out Main Entrance into Front Garden!
                    FloorWaypoint(FLOOR_MAIN, 15, 19),
                    FloorWaypoint(FLOOR_MAIN, 10, 13),
                    FloorWaypoint(FLOOR_KINGS, 10, 7),
                    FloorWaypoint(FLOOR_KINGS, 10, 9),
                    FloorWaypoint(FLOOR_KINGS, 16, 12)
                )
            ),
            // 2. WORKER DWARF — Detached Horse Stable & Front Porch
            enemy(
                id = "guest_worker", type = EnemyType.GUEST_WORKER, floor = FLOOR_MAIN, tx = 30, tz = 9,
                patrolSpd = 1.94f, chaseSpd = 3.06f, sight = 16.0f, hear = 18.5f, minNoise = 0.24f,
                catchR = 0.94f, canChangeFloors = false, guestHouseOnly = true,
                waypoints = listOf(
                    FloorWaypoint(FLOOR_MAIN, 30, 9),
                    FloorWaypoint(FLOOR_MAIN, 30, 6),
                    FloorWaypoint(FLOOR_MAIN, 30, 12),
                    FloorWaypoint(FLOOR_MAIN, 30, 16)
                )
            ),
            // 3. SKELETON — Front Garden Courtyard
            enemy(
                id = "skeleton_garden", type = EnemyType.SKELETON_GARDEN, floor = FLOOR_MAIN, tx = 14, tz = 19,
                patrolSpd = 1.80f, chaseSpd = 2.66f, sight = 14.5f, hear = 17.5f, minNoise = 0.25f,
                catchR = 0.92f, canChangeFloors = false, frontGardenOnly = true,
                waypoints = listOf(
                    FloorWaypoint(FLOOR_MAIN, 14, 19),
                    FloorWaypoint(FLOOR_MAIN, 6, 20),
                    FloorWaypoint(FLOOR_MAIN, 12, 21),
                    FloorWaypoint(FLOOR_MAIN, 21, 17)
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
            swarm("bats_front_garden", FLOOR_MAIN, 10, 19),
            swarm("bats_stable_yard", FLOOR_MAIN, 23, 12),
            swarm("bats_f2_hall", FLOOR_KINGS, 10, 7)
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
            if (distSq > 1e-6f) {
                val d = kotlin.math.sqrt(distSq)
                val push = radius - d + 0.002f
                x += (dx / d) * push
                z += (dz / d) * push
            } else {
                val penL = x - minX
                val penR = maxX - x
                val penT = z - minZ
                val penB = maxZ - z
                val m = min(min(penL, penR), min(penT, penB))
                when (m) {
                    penL -> x = minX - radius - 0.002f
                    penR -> x = maxX + radius + 0.002f
                    penT -> z = minZ - radius - 0.002f
                    else -> z = maxZ + radius + 0.002f
                }
            }
        }

        repeat(steps) {
            x += stepX
            z += stepZ
            repeat(2) {
                val minTx = ((x - radius - 0.1f) / TILE_SIZE).toInt()
                val maxTx = ((x + radius + 0.1f) / TILE_SIZE).toInt()
                val minTz = ((z - radius - 0.1f) / TILE_SIZE).toInt()
                val maxTz = ((z + radius + 0.1f) / TILE_SIZE).toInt()
                for (tz in minTz..maxTz) {
                    for (tx in minTx..maxTx) {
                        if (isTileBlocking(tx, tz)) {
                            pushOutFromAabb(tx * TILE_SIZE, (tx + 1) * TILE_SIZE, tz * TILE_SIZE, (tz + 1) * TILE_SIZE)
                        }
                    }
                }
                for (i in cols.indices) {
                    val c = cols[i]
                    if (x + radius > c.minX && x - radius < c.maxX && z + radius > c.minZ && z - radius < c.maxZ) {
                        pushOutFromAabb(c.minX, c.maxX, c.minZ, c.maxZ)
                    }
                }
            }
        }

        return if (isWalkable(floor, x, z, radius - 0.02f, doors, puzzle, ignoreUnlockedDoors, isCrouching, isEnemy)) {
            x to z
        } else {
            val tryX = isWalkable(floor, targetX, startZ, radius, doors, puzzle, ignoreUnlockedDoors, isCrouching, isEnemy)
            val tryZ = isWalkable(floor, startX, targetZ, radius, doors, puzzle, ignoreUnlockedDoors, isCrouching, isEnemy)
            when {
                tryX -> targetX to startZ
                tryZ -> startX to targetZ
                else -> startX to startZ
            }
        }
    }

    fun hasLineOfSight(
        floor: Int, x1: Float, z1: Float, x2: Float, z2: Float,
        doors: List<DoorState>, puzzle: PuzzleProgress = PuzzleProgress()
    ): Boolean {
        val dist = hypot(x2 - x1, z2 - z1)
        if (dist < 0.25f) return true
        val steps = (dist / 0.35f).toInt().coerceAtLeast(1)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val wx = x1 + (x2 - x1) * t
            val wz = z1 + (z2 - z1) * t
            val (tx, tz) = worldToTile(wx, wz)
            val ch = tileAt(floor, tx, tz)
            if (isSolidStaticTile(ch) || ch == 'c') return false
            if (ch == 'W' && !puzzle.mineWallBreached) return false
            if (ch == 'D' || ch == 'G') {
                val door = doors.firstOrNull { it.floor == floor && it.gridX == tx && it.gridZ == tz }
                if (door != null && !door.isOpen && door.openProgress < 0.45f) return false
            }
        }
        return true
    }

    fun countWallsBetween(floor: Int, x1: Float, z1: Float, x2: Float, z2: Float): Int {
        val dist = hypot(x2 - x1, z2 - z1)
        if (dist < 0.5f) return 0
        val steps = (dist / 0.45f).toInt().coerceAtLeast(1)
        var walls = 0
        var lastWallTile = -1 to -1
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val (tx, tz) = worldToTile(x1 + (x2 - x1) * t, z1 + (z2 - z1) * t)
            val ch = tileAt(floor, tx, tz)
            if ((ch == '#' || ch == 'F' || ch == 'W') && (tx to tz) != lastWallTile) {
                walls++
                lastWallTile = tx to tz
            }
        }
        return walls
    }

    fun isNearStairEdge(floor: Int, wx: Float, wz: Float): Boolean = false

    fun stairSpawnSafePoint(floor: Int, wx: Float, wz: Float): Pair<Float, Float> = wx to wz
}
