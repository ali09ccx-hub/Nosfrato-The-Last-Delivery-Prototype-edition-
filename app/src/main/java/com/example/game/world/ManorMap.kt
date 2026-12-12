package com.example.game.world

import com.example.game.model.BatSwarm
import com.example.game.model.DoorId
import com.example.game.model.DoorState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.FloorTrapKind
import com.example.game.model.FurnitureKind
import com.example.game.model.HidingSpot
import com.example.game.model.InteractiveFurniture
import com.example.game.model.ItemId
import com.example.game.model.NoiseFloorTrap
import com.example.game.model.WorldItem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

object ManorMap {
    const val TILE_SIZE = 2.4f
    const val WALL_HEIGHT = 3.6f
    const val DOOR_HEIGHT = 2.95f
    const val DOOR_LEAF_WIDTH = 1.48f
    const val FENCE_HEIGHT = 2.45f
    const val MAP_WIDTH = 32
    const val MAP_HEIGHT = 34

    val PLAYER_SPAWN_TILE = 3 to 25
    val BACK_GATE_EXIT_TILE = 15 to 0
    val TRAIN_CAR_TILE = 15 to 32
    val CELL_BOUNDS_MAX_X = 6.5f * TILE_SIZE
    val CELL_BOUNDS_MIN_Z = 23.5f * TILE_SIZE

    // Grand Reorganized 32x34 Palace Layout:
    // '#' = Interior gothic stone wall
    // 'F' = Backyard stone & iron fence (auto-oriented N/S vs E/W)
    // 'P' = Carved gothic pillar
    // 'g' = Open-sky backyard garden
    // 'k' = Royal Kitchen tiled floor
    // ',' = Upper Palace & Promenade wood floor (3 Dining Rooms, Library, Royal Promenade)
    // '.' = Basement, Starting Cell, West Crypt & Underground Station stone floor
    // 's' = Guard Armory & Storage Room dark wood floor
    // 'D' = Tall Rectangular Palace Door
    // 'G' = Back Escape Gate
    // 'T' = Underground Train & Rails
    val GRID: Array<String> = arrayOf(
        "FFFFFFFFFFFFFFFgFFFFFFFFFFFFFFFF", // 00: Back Escape exit at (15, 0)
        "Fggggggggggggg#G#ggggggggggggggF", // 01: Back Escape Gate at (15, 1)
        "FggggggggggggggggggggggggggggggF", // 02: Backyard Garden North
        "FgggPggggggggggggggggggggggPgggF", // 03: Garden Stone Pillars (4,3) & (27,3)
        "FggggggggggggggggggggggggggggggF", // 04: Backyard Garden Mid
        "FggggggggggggggggggggggggggggggF", // 05: Backyard Garden South
        "FggggggggggggggggggggggggggggggF", // 06: Garden Terrace
        "###############D################", // 07: Garden Palace Door at (15, 7) + Stained-Glass Windows
        "#kkkkk#,,,,,#,,,,,,#,,,,,#,,,,,#", // 08: Kitchen(1..5) | West Dining(7..11) | Royal Center Dining(13..18) | East Dining(20..24) | Library(26..30)
        "#kkkkk#,,,,,#,,,,,,#,,,,,#,,,,,#", // 09
        "#kkkkkD,,,,,D,,,,,,D,,,,,D,,,,,#", // 10: Doors (6,10) Kitchen, (12,10) West-Center, (19,10) Center-East, (25,10) Library
        "#kkkkk#,,,,,#,,,,,,#,,,,,#,,,,,#", // 11
        "#kkkkk#,,,,,#,,,,,,#,,,,,#,,,,,#", // 12
        "###D#####D######D#####D#########", // 13: Doors (3,13) Service, (9,13) West Dining, (16,13) Royal Center, (22,13) East Dining
        "#,,,,,,,,,,,,,,,,,,,,,,,#ssssss#", // 14: Grand Middle Promenade(1..23) | Guard Armory(25..30)
        "#,,,,,P,,,,,P,,,,,P,,,,,Dssssss#", // 15: Pillars(6,15),(12,15),(18,15) | Guard Door(24,15)
        "#,,,,,,,,,,,,,,,,,,,,,,,#ssssss#", // 16
        "########................########", // 17: Grand Archway to Basement Hall (8..23)
        "#......#................#ssssss#", // 18: West Crypt(1..6) | Basement Hall(8..23) | Storage Room(25..30)
        "#......#................#ssssss#", // 19
        "#......D........P.......Dssssss#", // 20: Crypt Door(7,20), Center Pillar(16,20), Storage Door(24,20)
        "#......#................#ssssss#", // 21
        "#......#................#ssssss#", // 22
        "########................#ssssss#", // 23: Wall separating Crypt & Cell
        "#.....#.................#ssssss#", // 24: Starting Cell(1..5) | Basement Hall(7..23) | Storage(25..30)
        "#.....D.................#ssssss#", // 25: Cell Door(6,25)
        "#.....#.................#ssssss#", // 26
        "#.....#.................#ssssss#", // 27
        "##############D#################", // 28: Underground Tunnel Gate(14,28)
        "##########............##########", // 29: Tunnel Entry(10..21)
        "#####......................#####", // 30: Underground Station Platform(5..26)
        "#####......................#####", // 31: Underground Station Platform
        "#####TTTTTTTTTTTTTTTTTTTTTT#####", // 32: Underground Train & Rails
        "################################"  // 33: South Tunnel Wall
    )

    fun tileAt(tx: Int, tz: Int): Char {
        if (tx !in 0 until MAP_WIDTH || tz !in 0 until MAP_HEIGHT) return '#'
        return GRID[tz][tx]
    }

    fun tileCenter(tx: Int, tz: Int): Pair<Float, Float> {
        return (tx + 0.5f) * TILE_SIZE to (tz + 0.5f) * TILE_SIZE
    }

    fun worldToTile(x: Float, z: Float): Pair<Int, Int> {
        return floor(x / TILE_SIZE).toInt() to floor(z / TILE_SIZE).toInt()
    }

    fun isSolidStaticTile(ch: Char): Boolean {
        return ch == '#' || ch == 'F' || ch == 'P' || ch == 'T'
    }

    fun isWalkable(
        x: Float,
        z: Float,
        radius: Float,
        doors: List<DoorState>,
        allowClosedDoors: Boolean = false
    ): Boolean {
        val minTx = floor((x - radius) / TILE_SIZE).toInt()
        val maxTx = floor((x + radius) / TILE_SIZE).toInt()
        val minTz = floor((z - radius) / TILE_SIZE).toInt()
        val maxTz = floor((z + radius) / TILE_SIZE).toInt()

        for (tz in minTz..maxTz) {
            for (tx in minTx..maxTx) {
                val ch = tileAt(tx, tz)
                if (isSolidStaticTile(ch)) {
                    if (circleIntersectsTile(x, z, radius, tx, tz)) return false
                } else if (ch == 'D' || ch == 'G') {
                    val door = doors.firstOrNull { it.gridX == tx && it.gridZ == tz }
                    val isPassable = door != null && (door.isOpen || door.openProgress > 0.55f || allowClosedDoors)
                    if (!isPassable && circleIntersectsDoorSlab(x, z, radius, tx, tz, door?.isVerticalAxis == true)) {
                        return false
                    }
                }
            }
        }
        for (prop in STATIC_COLLIDERS) {
            if (hypot(x - prop.x, z - prop.z) < (radius + prop.radius)) {
                return false
            }
        }
        return true
    }

    private fun circleIntersectsTile(cx: Float, cz: Float, r: Float, tx: Int, tz: Int): Boolean {
        val minX = tx * TILE_SIZE
        val maxX = (tx + 1) * TILE_SIZE
        val minZ = tz * TILE_SIZE
        val maxZ = (tz + 1) * TILE_SIZE
        val closestX = cx.coerceIn(minX, maxX)
        val closestZ = cz.coerceIn(minZ, maxZ)
        val dx = cx - closestX
        val dz = cz - closestZ
        return dx * dx + dz * dz < r * r
    }

    private fun circleIntersectsDoorSlab(
        cx: Float,
        cz: Float,
        r: Float,
        tx: Int,
        tz: Int,
        isVerticalAxis: Boolean
    ): Boolean {
        val halfThick = 0.16f
        val minX: Float
        val maxX: Float
        val minZ: Float
        val maxZ: Float
        if (isVerticalAxis) {
            val midX = (tx + 0.5f) * TILE_SIZE
            minX = midX - halfThick
            maxX = midX + halfThick
            minZ = tz * TILE_SIZE
            maxZ = (tz + 1) * TILE_SIZE
        } else {
            val midZ = (tz + 0.5f) * TILE_SIZE
            minX = tx * TILE_SIZE
            maxX = (tx + 1) * TILE_SIZE
            minZ = midZ - halfThick
            maxZ = midZ + halfThick
        }
        val closestX = cx.coerceIn(minX, maxX)
        val closestZ = cz.coerceIn(minZ, maxZ)
        val dx = cx - closestX
        val dz = cz - closestZ
        return dx * dx + dz * dz < r * r
    }

    fun hasLineOfSight(
        x1: Float,
        z1: Float,
        x2: Float,
        z2: Float,
        doors: List<DoorState>
    ): Boolean {
        val dist = hypot(x2 - x1, z2 - z1)
        if (dist < 0.05f) return true
        val steps = (dist / 0.25f).toInt().coerceAtLeast(2)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val sx = x1 + (x2 - x1) * t
            val sz = z1 + (z2 - z1) * t
            val (tx, tz) = worldToTile(sx, sz)
            val ch = tileAt(tx, tz)
            if (isSolidStaticTile(ch)) return false
            if (ch == 'D' || ch == 'G') {
                val door = doors.firstOrNull { it.gridX == tx && it.gridZ == tz }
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

    fun roomNameAt(x: Float, z: Float): String {
        val (tx, tz) = worldToTile(x, z)
        return when {
            tz <= 1 && tx == 15 -> "بوابة الهروب الخلفية"
            tz in 1..6 -> "الحديقة الملكية الخلفية"
            tz in 8..12 && tx in 1..5 -> "المطبخ الملكي"
            tz in 8..12 && tx in 7..11 -> "قاعة الطعام الغربية"
            tz in 8..12 && tx in 13..18 -> "قاعة الطعام الملكية الوسطى"
            tz in 8..12 && tx in 20..24 -> "قاعة الطعام الشرقية"
            tz in 8..12 && tx in 26..30 -> "المكتبة الأثرية"
            tz in 14..16 && tx in 1..23 -> "الرواق الملكي الأوسط"
            tz in 14..16 && tx in 25..30 -> "غرفة الحارس"
            tz in 18..22 && tx in 1..6 -> "القبو الغربي والتحنيط"
            tz in 18..27 && tx in 25..30 -> "غرفة التخزين"
            tz in 24..27 && tx in 1..5 -> "زنزانة البداية"
            tz in 17..27 -> "ممر القبو الرئيسي"
            tz >= 29 -> "محطة القطار تحت الأرض"
            else -> "قصر نوسفراتو"
        }
    }

    val ELECTRICAL_PANEL_POS: Pair<Float, Float> by lazy {
        val (cx, _) = tileCenter(14, 14)
        cx to (14 * TILE_SIZE + 0.16f)
    }

    val GATE_WIRES_POS: Pair<Float, Float> by lazy {
        val (cx, _) = tileCenter(15, 1)
        cx to (2 * TILE_SIZE - 0.15f)
    }

    val GATE_MECHANISM_POS: Pair<Float, Float> by lazy {
        val (cx, _) = tileCenter(16, 2)
        (cx - 0.35f) to (2 * TILE_SIZE + 0.22f)
    }

    val TRAIN_CONSOLE_POS: Pair<Float, Float> by lazy {
        val (cx, cz) = tileCenter(9, 31)
        cx to (cz + 0.45f)
    }

    data class StaticCollider(val x: Float, val z: Float, val radius: Float)
    data class PropBox(
        val x: Float,
        val y: Float,
        val z: Float,
        val sx: Float,
        val sy: Float,
        val sz: Float,
        val texKind: Int
    )

    /**
     * Wall-anchored torch sconce: (wallDx, wallDz) is the unit normal pointing OUTWARD from the solid '#' wall into the room!
     */
    data class TorchLight(
        val x: Float,
        val y: Float,
        val z: Float,
        val wallDx: Float,
        val wallDz: Float,
        val r: Float,
        val g: Float,
        val b: Float
    )

    data class PalaceWindow(
        val x: Float,
        val z: Float,
        val wallDx: Float,
        val wallDz: Float,
        val width: Float = 1.72f,
        val height: Float = 2.40f
    )

    data class DiningRoomSpec(
        val nameAr: String,
        val centerX: Float,
        val centerZ: Float,
        val tableWidth: Float,
        val tableLength: Float,
        val isRoyalCenter: Boolean
    )

    data class ChandelierSpec(
        val x: Float,
        val z: Float,
        val radius: Float,
        val isGrand: Boolean
    )

    data class BarrelSpec(
        val x: Float,
        val z: Float,
        val radius: Float = 0.36f,
        val height: Float = 0.92f
    )

    val DINING_ROOMS: List<DiningRoomSpec> by lazy {
        listOf(
            // 1. West Dining Room (tiles 7..11, rows 8..12) -> center at tile (9, 10)
            DiningRoomSpec(
                nameAr = "قاعة الطعام الغربية",
                centerX = tileCenter(9, 10).first,
                centerZ = tileCenter(9, 10).second,
                tableWidth = 1.56f,
                tableLength = 3.20f,
                isRoyalCenter = false
            ),
            // 2. Royal Central Dining Hall (tiles 13..18, rows 8..12) -> center between 15 & 16
            DiningRoomSpec(
                nameAr = "قاعة الطعام الملكية الوسطى",
                centerX = 16.0f * TILE_SIZE,
                centerZ = tileCenter(15, 10).second,
                tableWidth = 1.85f,
                tableLength = 3.80f,
                isRoyalCenter = true
            ),
            // 3. East Dining Room (tiles 20..24, rows 8..12) -> center at tile (22, 10)
            DiningRoomSpec(
                nameAr = "قاعة الطعام الشرقية",
                centerX = tileCenter(22, 10).first,
                centerZ = tileCenter(22, 10).second,
                tableWidth = 1.56f,
                tableLength = 3.20f,
                isRoyalCenter = false
            )
        )
    }

    val CHANDELIERS: List<ChandelierSpec> by lazy {
        val list = mutableListOf<ChandelierSpec>()
        // Directly over the center of all 3 Dining Room tables!
        for (dr in DINING_ROOMS) {
            list += ChandelierSpec(dr.centerX, dr.centerZ, radius = if (dr.isRoyalCenter) 1.05f else 0.85f, isGrand = dr.isRoyalCenter)
        }
        // Chandeliers in every other major palace room & hall!
        fun addCh(tx: Int, tz: Int, r: Float = 0.72f, grand: Boolean = false) {
            val (cx, cz) = tileCenter(tx, tz)
            list += ChandelierSpec(cx, cz, r, grand)
        }
        addCh(3, 10, 0.70f, false)      // Kitchen
        addCh(28, 10, 0.86f, true)      // Grand Library
        addCh(9, 15, 0.84f, true)       // Royal Promenade West
        addCh(15, 15, 0.90f, true)      // Royal Promenade Center
        addCh(21, 15, 0.84f, true)      // Royal Promenade East
        addCh(27, 15, 0.68f, false)     // Guard Armory
        addCh(3, 20, 0.68f, false)      // West Crypt
        addCh(12, 20, 0.78f, false)     // Basement Hall West
        addCh(20, 20, 0.78f, false)     // Basement Hall East
        addCh(15, 25, 0.76f, false)     // Basement Hall South
        addCh(27, 22, 0.66f, false)     // Storage Room
        addCh(3, 25, 0.56f, false)      // Starting Cell
        addCh(15, 30, 0.80f, false)     // Underground Station
        list
    }

    val PALACE_WINDOWS: List<PalaceWindow> by lazy {
        val list = mutableListOf<PalaceWindow>()
        // Helper: places window flush against wall face facing INTO open room tile (tx, tz)
        // wallDx/wallDz points from solid wall INTO the room!
        fun addWin(tx: Int, tz: Int, wallDx: Int, wallDz: Int, w: Float = 1.72f, h: Float = 2.40f) {
            val (cx, cz) = tileCenter(tx, tz)
            val wallX = cx - wallDx * (TILE_SIZE * 0.5f - 0.04f)
            val wallZ = cz - wallDz * (TILE_SIZE * 0.5f - 0.04f)
            list += PalaceWindow(wallX, wallZ, wallDx.toFloat(), wallDz.toFloat(), w, h)
        }
        // North Palace Wall (row 7 facing south into rooms at row 8 — moonlight pouring in from garden!)
        addWin(2, 8, 0, 1)
        addWin(4, 8, 0, 1)
        addWin(8, 8, 0, 1)
        addWin(10, 8, 0, 1)
        addWin(13, 8, 0, 1, 1.85f, 2.55f)
        addWin(17, 8, 0, 1, 1.85f, 2.55f)
        addWin(21, 8, 0, 1)
        addWin(23, 8, 0, 1)
        addWin(27, 8, 0, 1)
        addWin(29, 8, 0, 1)
        // Outer West Palace Wall (col 0 facing east into rooms at col 1)
        addWin(1, 9, 1, 0)
        addWin(1, 15, 1, 0)
        // Outer East Palace Wall (col 31 facing west into rooms at col 30)
        addWin(30, 9, -1, 0)
        addWin(30, 11, -1, 0)
        addWin(30, 15, -1, 0)
        // Exterior garden-side view of north palace stained glass (row 7 facing north into garden row 6!)
        addWin(8, 6, 0, -1)
        addWin(13, 6, 0, -1, 1.85f, 2.55f)
        addWin(17, 6, 0, -1, 1.85f, 2.55f)
        addWin(22, 6, 0, -1)
        addWin(28, 6, 0, -1)
        list
    }

    val TORCH_LIGHTS: List<TorchLight> by lazy {
        val list = mutableListOf<TorchLight>()
        /**
         * Mounts a torch physically onto an adjacent solid '#' wall!
         * (tx, tz) is the open room tile; (wallDx, wallDz) points OUTWARD from the wall into (tx, tz).
         * Therefore the solid wall is strictly at (tx - wallDx, tz - wallDz).
         */
        fun wallTorch(tx: Int, tz: Int, wallDx: Int, wallDz: Int, r: Float, g: Float, b: Float) {
            val wallTx = tx - wallDx
            val wallTz = tz - wallDz
            val wallChar = tileAt(wallTx, wallTz)
            require(wallChar == '#' || wallChar == 'F') {
                "Torch at ($tx,$tz) must attach to solid wall at ($wallTx,$wallTz), found '$wallChar'"
            }
            val (cx, cz) = tileCenter(tx, tz)
            // Mount sconce cup 0.22m out from wall surface (bracket anchors cleanly at 0.0m flush on wall!)
            val mountOffset = TILE_SIZE * 0.5f - 0.22f
            val wx = cx - wallDx * mountOffset
            val wz = cz - wallDz * mountOffset
            list += TorchLight(wx, 2.25f, wz, wallDx.toFloat(), wallDz.toFloat(), r, g, b)
        }

        // Starting Cell (north wall row 23)
        wallTorch(3, 24, 0, 1, 0.96f, 0.70f, 0.42f)
        // Basement Hall (anchored on walls around basement corridor)
        wallTorch(9, 27, 0, -1, 1.02f, 0.72f, 0.42f)    // South wall row 28
        wallTorch(19, 27, 0, -1, 1.02f, 0.72f, 0.42f)   // South wall row 28
        wallTorch(8, 21, 1, 0, 0.98f, 0.70f, 0.42f)     // Crypt east wall col 7
        wallTorch(23, 22, -1, 0, 0.98f, 0.70f, 0.42f)   // Storage west wall col 24
        // West Crypt (north wall row 17)
        wallTorch(4, 18, 0, 1, 0.78f, 0.86f, 1.02f)
        // Storage Room (east wall col 31)
        wallTorch(30, 21, -1, 0, 1.00f, 0.74f, 0.44f)
        // Royal Promenade (south wall row 17 & north wall row 13)
        wallTorch(5, 16, 0, -1, 1.04f, 0.76f, 0.46f)
        wallTorch(13, 14, 0, 1, 1.06f, 0.78f, 0.48f)
        wallTorch(19, 14, 0, 1, 1.06f, 0.78f, 0.48f)
        // Guard Armory (north wall row 13)
        wallTorch(27, 14, 0, 1, 1.02f, 0.74f, 0.44f)
        // Kitchen (south wall row 13)
        wallTorch(5, 12, 0, -1, 1.02f, 0.78f, 0.50f)
        // 3 Dining Rooms (wall sconces flanking walls)
        wallTorch(7, 11, 1, 0, 1.06f, 0.78f, 0.46f)     // West Dining west wall col 6
        wallTorch(13, 11, 1, 0, 1.08f, 0.80f, 0.48f)    // Royal Central west wall col 12
        wallTorch(18, 11, -1, 0, 1.08f, 0.80f, 0.48f)   // Royal Central east wall col 19
        wallTorch(24, 11, -1, 0, 1.06f, 0.78f, 0.46f)   // East Dining east wall col 25
        // Grand Library (south wall row 13)
        wallTorch(28, 12, 0, -1, 1.02f, 0.76f, 0.46f)
        // Backyard Gate Pillars (mounted on gate masonry col 14 & 16 row 1)
        wallTorch(14, 2, 0, 1, 0.76f, 0.88f, 1.16f)
        wallTorch(16, 2, 0, 1, 0.76f, 0.88f, 1.16f)
        // Underground Train Station (north wall row 29)
        wallTorch(8, 30, 0, 1, 0.96f, 0.82f, 0.54f)
        wallTorch(22, 30, 0, 1, 0.96f, 0.82f, 0.54f)
        list
    }

    val BARRELS: List<BarrelSpec> by lazy {
        val list = mutableListOf<BarrelSpec>()
        fun addBarrel(tx: Int, tz: Int, ox: Float = 0f, oz: Float = 0f, r: Float = 0.36f, h: Float = 0.92f) {
            val (cx, cz) = tileCenter(tx, tz)
            list += BarrelSpec(cx + ox, cz + oz, r, h)
        }
        // Starting Cell corner barrels
        addBarrel(1, 27, -0.55f, 0.55f)
        addBarrel(2, 27, -0.45f, 0.62f, 0.34f, 0.86f)
        // Basement Hall tidy wall-side clusters
        addBarrel(8, 27, -0.45f, 0.55f)
        addBarrel(8, 26, -0.58f, 0.15f, 0.34f, 0.88f)
        addBarrel(23, 27, 0.52f, 0.52f)
        addBarrel(22, 27, 0.45f, 0.60f, 0.33f, 0.84f)
        addBarrel(23, 18, 0.55f, -0.55f)
        addBarrel(8, 18, -0.52f, -0.55f)
        // West Crypt corner barrels
        addBarrel(6, 18, 0.50f, -0.52f)
        addBarrel(6, 22, 0.50f, 0.52f)
        // Storage Room barrel depot
        addBarrel(25, 27, -0.48f, 0.55f)
        addBarrel(26, 27, -0.30f, 0.60f, 0.34f, 0.86f)
        addBarrel(25, 18, -0.50f, -0.50f)
        addBarrel(30, 18, 0.52f, -0.50f)
        // Guard Armory barrels
        addBarrel(25, 14, -0.50f, -0.50f)
        addBarrel(30, 14, 0.52f, -0.50f)
        // Royal Promenade corner alcoves
        addBarrel(1, 16, -0.52f, 0.52f)
        addBarrel(23, 16, 0.52f, 0.52f)
        // Kitchen wine & provision barrels
        addBarrel(5, 8, 0.52f, -0.52f)
        addBarrel(1, 12, -0.52f, 0.52f)
        // 3 Dining Rooms vintage wine barrels neatly in corners
        addBarrel(7, 8, -0.55f, -0.55f)
        addBarrel(18, 8, 0.55f, -0.55f)
        addBarrel(24, 12, 0.55f, 0.55f)
        // Underground Train Station cargo barrels
        addBarrel(5, 31, -0.50f, 0.45f)
        addBarrel(26, 30, 0.50f, -0.45f)
        addBarrel(26, 31, 0.52f, 0.42f, 0.34f, 0.88f)
        list
    }

    val STATIC_PROPS: List<PropBox> by lazy {
        val list = mutableListOf<PropBox>()
        fun addProp(tx: Int, tz: Int, ox: Float, y: Float, oz: Float, sx: Float, sy: Float, sz: Float, kind: Int) {
            val (px, pz) = tileCenter(tx, tz)
            list += PropBox(px + ox, y, pz + oz, sx, sy, sz, kind)
        }
        // Cell table
        addProp(5, 27, 0f, 0.36f, 0f, 0.92f, 0.72f, 0.72f, 1)
        // Kitchen worktables & iron stove
        addProp(2, 9, 0f, 0.42f, 0f, 1.30f, 0.84f, 0.80f, 1)
        addProp(4, 12, 0f, 0.42f, 0f, 1.24f, 0.84f, 0.80f, 1)
        addProp(1, 8, -0.45f, 0.65f, -0.35f, 0.82f, 1.30f, 1.05f, 0)
        // Grand Library bookshelves & reading desk
        addProp(30, 12, 0.48f, 1.20f, 0f, 0.66f, 2.40f, 1.44f, 1)
        addProp(26, 12, -0.48f, 1.20f, 0f, 0.66f, 2.40f, 1.44f, 1)
        addProp(28, 9, 0f, 0.42f, 0f, 1.24f, 0.84f, 0.84f, 1)
        // Royal Promenade display table
        addProp(15, 16, 0f, 0.39f, 0f, 1.16f, 0.78f, 0.76f, 1)
        // Guard Armory weapon rack & supply table
        addProp(29, 14, 0.35f, 1.05f, -0.35f, 0.68f, 2.10f, 1.28f, 1)
        addProp(26, 16, 0f, 0.40f, 0.25f, 0.96f, 0.80f, 0.86f, 1)
        // West Crypt carved stone sarcophagi
        addProp(1, 18, -0.25f, 0.46f, 0f, 0.95f, 0.92f, 1.85f, 0)
        addProp(1, 22, -0.25f, 0.46f, 0f, 0.95f, 0.92f, 1.85f, 0)
        // Storage Room heavy crates & wall shelving
        addProp(27, 20, 0f, 0.40f, 0f, 0.94f, 0.80f, 0.94f, 1)
        addProp(28, 25, 0f, 0.40f, 0f, 0.94f, 0.80f, 0.94f, 1)
        addProp(30, 23, 0.48f, 1.10f, 0f, 0.68f, 2.20f, 1.50f, 1)
        // Backyard Garden pedestal & gothic tombstones
        addProp(3, 2, 0f, 0.45f, 0f, 0.84f, 0.90f, 0.84f, 0)
        addProp(22, 4, 0f, 0.55f, 0f, 0.74f, 1.10f, 0.36f, 0)
        addProp(9, 4, 0f, 0.55f, 0f, 0.74f, 1.10f, 0.36f, 0)
        // Underground Station bench
        addProp(21, 30, 0f, 0.35f, 0f, 1.44f, 0.60f, 0.70f, 1)
        list
    }

    val STATIC_COLLIDERS: List<StaticCollider> by lazy {
        val list = mutableListOf<StaticCollider>()
        STATIC_PROPS.forEach { list += StaticCollider(it.x, it.z, maxOf(it.sx, it.sz) * 0.38f) }
        // Dining tables (two circle colliders along length so players/enemies walk smoothly around the whole table!)
        for (dr in DINING_ROOMS) {
            val r = dr.tableWidth * 0.48f
            val off = dr.tableLength * 0.28f
            list += StaticCollider(dr.centerX, dr.centerZ - off, r)
            list += StaticCollider(dr.centerX, dr.centerZ + off, r)
        }
        // Barrels
        BARRELS.forEach { list += StaticCollider(it.x, it.z, it.radius * 0.92f) }
        list
    }

    fun initialDoors(): List<DoorState> = listOf(
        DoorState(DoorId.CELL_DOOR, 6, 25, "باب الزنزانة", isVerticalAxis = true, requiredKey = ItemId.CELL_KEY, isLocked = true),
        DoorState(DoorId.CRYPT_DOOR, 7, 20, "باب القبو الغربي", isVerticalAxis = true, requiredKey = ItemId.CRYPT_KEY, isLocked = true),
        DoorState(DoorId.GUARD_DOOR, 24, 15, "باب غرفة الحارس", isVerticalAxis = true, requiredKey = ItemId.GUARD_KEY, isLocked = true),
        DoorState(DoorId.STORAGE_DOOR, 24, 20, "باب غرفة التخزين", isVerticalAxis = true, requiredKey = ItemId.STORAGE_KEY, isLocked = true),
        DoorState(DoorId.SERVICE_DOOR, 3, 13, "باب المطبخ الملكي", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.DINING_WEST_DOOR, 9, 13, "باب قاعة الطعام الغربية", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.BASEMENT_NORTH_DOOR, 16, 13, "باب قاعة الطعام الملكية", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.DINING_EAST_DOOR, 22, 13, "باب قاعة الطعام الشرقية", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.KITCHEN_DOOR, 6, 10, "باب المطبخ الجانبي", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.DINING_WC_DOOR, 12, 10, "باب القاعة الملكية الغربي", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.DINING_CE_DOOR, 19, 10, "باب القاعة الملكية الشرقي", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.LIBRARY_DOOR, 25, 10, "باب المكتبة الأثرية", isVerticalAxis = true, requiredKey = ItemId.LIBRARY_KEY, isLocked = true),
        DoorState(DoorId.GARDEN_DOOR, 15, 7, "باب الحديقة الملكية", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.BACK_ESCAPE_GATE, 15, 1, "بوابة الهروب الخلفية", isVerticalAxis = false, requiredKey = ItemId.GATE_KEY, isLocked = true, isEscapeGate = true),
        DoorState(DoorId.TUNNEL_GATE, 14, 28, "بوابة نفق القطار", isVerticalAxis = false, requiredKey = ItemId.TUNNEL_KEY, isLocked = true)
    )

    fun initialWorldItems(): List<WorldItem> {
        fun itemAt(
            uid: String,
            id: ItemId,
            tx: Int,
            tz: Int,
            y: Float,
            room: String,
            revealed: Boolean = true,
            restingYaw: Float = 0.35f,
            containerFurnitureId: String? = null
        ): WorldItem {
            val (wx, wz) = tileCenter(tx, tz)
            return WorldItem(
                uid = uid,
                itemId = id,
                worldX = wx,
                worldY = y,
                worldZ = wz,
                roomNameAr = room,
                collected = false,
                revealed = revealed,
                restingYaw = restingYaw,
                containerFurnitureId = containerFurnitureId
            )
        }
        return listOf(
            // Starting Cell (grounded cleanly on stone floor & cell drawer/table)
            itemAt("flashlight_cell", ItemId.FLASHLIGHT, 2, 24, 0.045f, "زنزانة البداية", restingYaw = 0.55f),
            itemAt("battery_cell", ItemId.BATTERY, 5, 24, 0.045f, "زنزانة البداية", restingYaw = 1.2f),
            itemAt("cell_key", ItemId.CELL_KEY, 5, 27, 0.72f, "زنزانة البداية", revealed = false, restingYaw = 0.4f, containerFurnitureId = "drawer_cell"),
            // Royal Promenade & Basement Hall
            itemAt("guard_key", ItemId.GUARD_KEY, 15, 16, 0.72f, "الرواق الملكي الأوسط", revealed = false, restingYaw = 0.8f, containerFurnitureId = "drawer_promenade_center"),
            itemAt("spare_battery_hall", ItemId.SPARE_BATTERY, 20, 23, 0.045f, "ممر القبو الرئيسي", restingYaw = 2.1f),
            // Kitchen
            itemAt("crypt_key", ItemId.CRYPT_KEY, 1, 10, 0.74f, "المطبخ الملكي", revealed = false, restingYaw = 0.2f, containerFurnitureId = "cabinet_kitchen"),
            itemAt("screwdriver", ItemId.SCREWDRIVER, 4, 12, 0.64f, "المطبخ الملكي", revealed = false, restingYaw = 0.6f, containerFurnitureId = "drawer_kitchen"),
            itemAt("spare_battery_kitchen", ItemId.SPARE_BATTERY, 2, 9, 0.64f, "المطبخ الملكي", revealed = false, restingYaw = 1.4f, containerFurnitureId = "drawer_kitchen_north"),
            // 3 Dining Rooms
            itemAt("storage_key", ItemId.STORAGE_KEY, 11, 12, 0.74f, "قاعة الطعام الغربية", revealed = false, restingYaw = 0.5f, containerFurnitureId = "cabinet_dining_west"),
            itemAt("library_key", ItemId.LIBRARY_KEY, 14, 12, 0.18f, "قاعة الطعام الملكية الوسطى", revealed = false, restingYaw = 0.9f, containerFurnitureId = "crate_dining"),
            itemAt("tunnel_key", ItemId.TUNNEL_KEY, 24, 8, 0.74f, "قاعة الطعام الشرقية", revealed = false, restingYaw = 1.1f, containerFurnitureId = "cabinet_dining_east"),
            // Guard Armory
            itemAt("crowbar", ItemId.CROWBAR, 29, 16, 0.19f, "غرفة الحارس", revealed = false, restingYaw = 0.25f, containerFurnitureId = "chest_guard"),
            itemAt("spare_battery_guard", ItemId.BATTERY, 26, 16, 0.64f, "غرفة الحارس", revealed = false, restingYaw = 0.7f, containerFurnitureId = "drawer_guard_west"),
            // West Crypt
            itemAt("wire_cutters", ItemId.WIRE_CUTTERS, 4, 20, 0.19f, "القبو الغربي والتحنيط", revealed = false, restingYaw = 0.45f, containerFurnitureId = "chest_crypt"),
            itemAt("spare_battery_crypt", ItemId.SPARE_BATTERY, 5, 22, 0.045f, "القبو الغربي والتحنيط", restingYaw = 1.9f),
            // Storage Room
            itemAt("electrical_fuse", ItemId.ELECTRICAL_FUSE, 28, 25, 0.74f, "غرفة التخزين", revealed = false, restingYaw = 0.3f, containerFurnitureId = "cabinet_storage_south"),
            itemAt("train_key", ItemId.TRAIN_KEY, 26, 21, 0.19f, "غرفة التخزين", revealed = false, restingYaw = 0.65f, containerFurnitureId = "chest_storage"),
            // Grand Library
            itemAt("metal_lever", ItemId.METAL_LEVER, 28, 9, 0.74f, "المكتبة الأثرية", revealed = false, restingYaw = 0.15f, containerFurnitureId = "cabinet_library_north"),
            itemAt("spare_battery_library", ItemId.BATTERY, 28, 12, 0.74f, "المكتبة الأثرية", revealed = false, restingYaw = 1.3f, containerFurnitureId = "cabinet_library"),
            // Garden & Station
            itemAt("gate_key", ItemId.GATE_KEY, 3, 2, 0.19f, "الحديقة الملكية الخلفية", revealed = false, restingYaw = 0.4f, containerFurnitureId = "chest_garden"),
            itemAt("spare_battery_station", ItemId.SPARE_BATTERY, 21, 30, 0.64f, "محطة القطار تحت الأرض", revealed = false, restingYaw = 0.85f, containerFurnitureId = "drawer_station")
        )
    }

    fun initialFurniture(): List<InteractiveFurniture> {
        fun pt(tx: Int, tz: Int) = tileCenter(tx, tz)
        // Core item containers + abundant palace drawers, cabinets, and chests flush along room walls!
        val (cellDrX, cellDrZ) = pt(5, 27)
        val (cellCbX, cellCbZ) = pt(1, 27)
        val (ckX, ckZ) = pt(1, 10)
        val (dkX, dkZ) = pt(4, 12)
        val (dkNX, dkNZ) = pt(2, 8)
        val (kCb2X, kCb2Z) = pt(5, 8)
        val (cdX, cdZ) = pt(11, 12)
        val (wdDrX, wdDrZ) = pt(7, 8)
        val (crX, crZ) = pt(14, 12)
        val (mdDrX, mdDrZ) = pt(13, 8)
        val (mdCbX, mdCbZ) = pt(18, 8)
        val (edX, edZ) = pt(24, 8)
        val (edDrX, edDrZ) = pt(20, 12)
        val (prDrX, prDrZ) = pt(15, 16)
        val (prCbX, prCbZ) = pt(2, 16)
        val (prDr2X, prDr2Z) = pt(21, 14)
        val (cgX, cgZ) = pt(29, 16)
        val (gdDrX, gdDrZ) = pt(26, 16)
        val (gdCbX, gdCbZ) = pt(30, 14)
        val (wcX, wcZ) = pt(4, 20)
        val (wcDrX, wcDrZ) = pt(1, 18)
        val (bhCb1X, bhCb1Z) = pt(8, 27)
        val (bhDr1X, bhDr1Z) = pt(18, 27)
        val (clX, clZ) = pt(28, 12)
        val (clNX, clNZ) = pt(28, 8)
        val (clDrX, clDrZ) = pt(30, 10)
        val (csX, csZ) = pt(26, 21)
        val (stCbX, stCbZ) = pt(30, 25)
        val (stDrX, stDrZ) = pt(30, 19)
        val (gnChX, gnChZ) = pt(3, 2)
        val (sttnDrX, sttnDrZ) = pt(21, 30)
        val (grX, grZ) = pt(18, 12)
        val (gr2X, gr2Z) = pt(11, 20)
        val (ntX, ntZ) = pt(9, 25)

        return listOf(
            // Starting Cell: drawer containing Cell Key + empty cell cabinet
            InteractiveFurniture(
                id = "drawer_cell",
                nameAr = "درج طاولة الزنزانة",
                kind = FurnitureKind.DRAWER,
                worldX = cellDrX, worldY = 0.68f, worldZ = cellDrZ + 0.56f,
                facingYaw = 0f,
                containedItemUid = "cell_key"
            ),
            InteractiveFurniture(
                id = "cabinet_cell",
                nameAr = "خزانة الزنزانة القديمة",
                kind = FurnitureKind.CABINET,
                worldX = cellCbX - 0.58f, worldY = 0.75f, worldZ = cellCbZ,
                facingYaw = PI.toFloat() / 2f
            ),
            // Royal Kitchen: 2 cabinets + 2 drawers
            InteractiveFurniture(
                id = "cabinet_kitchen",
                nameAr = "خزانة المطبخ",
                kind = FurnitureKind.CABINET,
                worldX = ckX - 0.58f, worldY = 0.75f, worldZ = ckZ,
                facingYaw = PI.toFloat() / 2f,
                containedItemUid = "crypt_key"
            ),
            InteractiveFurniture(
                id = "drawer_kitchen",
                nameAr = "درج طاولة المطبخ",
                kind = FurnitureKind.DRAWER,
                worldX = dkX, worldY = 0.68f, worldZ = dkZ + 0.54f,
                facingYaw = 0f,
                containedItemUid = "screwdriver"
            ),
            InteractiveFurniture(
                id = "drawer_kitchen_north",
                nameAr = "درج التوابل الشمالي",
                kind = FurnitureKind.DRAWER,
                worldX = dkNX, worldY = 0.68f, worldZ = dkNZ - 0.54f,
                facingYaw = PI.toFloat(),
                containedItemUid = "spare_battery_kitchen"
            ),
            InteractiveFurniture(
                id = "cabinet_kitchen_east",
                nameAr = "خزانة أواني المطبخ",
                kind = FurnitureKind.CABINET,
                worldX = kCb2X + 0.58f, worldY = 0.75f, worldZ = kCb2Z,
                facingYaw = -PI.toFloat() / 2f
            ),
            // 3 Dining Rooms: abundant sideboards, cabinets, drawers, and royal crate
            InteractiveFurniture(
                id = "cabinet_dining_west",
                nameAr = "خزانة قاعة الطعام الغربية",
                kind = FurnitureKind.CABINET,
                worldX = cdX + 0.56f, worldY = 0.75f, worldZ = cdZ,
                facingYaw = -PI.toFloat() / 2f,
                containedItemUid = "storage_key"
            ),
            InteractiveFurniture(
                id = "drawer_dining_west",
                nameAr = "درج فضيات القاعة الغربية",
                kind = FurnitureKind.DRAWER,
                worldX = wdDrX - 0.54f, worldY = 0.68f, worldZ = wdDrZ,
                facingYaw = PI.toFloat() / 2f
            ),
            InteractiveFurniture(
                id = "crate_dining",
                nameAr = "صندوق القاعة الملكية المسمّر",
                kind = FurnitureKind.SEALED_CRATE,
                worldX = crX, worldY = 0.38f, worldZ = crZ + 0.35f,
                facingYaw = 0f,
                containedItemUid = "library_key"
            ),
            InteractiveFurniture(
                id = "drawer_dining_center",
                nameAr = "درج القاعة الملكية",
                kind = FurnitureKind.DRAWER,
                worldX = mdDrX, worldY = 0.68f, worldZ = mdDrZ - 0.54f,
                facingYaw = PI.toFloat()
            ),
            InteractiveFurniture(
                id = "cabinet_dining_center",
                nameAr = "خزانة الشمعدان الملكي",
                kind = FurnitureKind.CABINET,
                worldX = mdCbX + 0.56f, worldY = 0.75f, worldZ = mdCbZ,
                facingYaw = -PI.toFloat() / 2f
            ),
            InteractiveFurniture(
                id = "cabinet_dining_east",
                nameAr = "خزانة قاعة الطعام الشرقية",
                kind = FurnitureKind.CABINET,
                worldX = edX + 0.56f, worldY = 0.75f, worldZ = edZ,
                facingYaw = -PI.toFloat() / 2f,
                containedItemUid = "tunnel_key"
            ),
            InteractiveFurniture(
                id = "drawer_dining_east",
                nameAr = "درج قاعة الطعام الشرقية",
                kind = FurnitureKind.DRAWER,
                worldX = edDrX, worldY = 0.68f, worldZ = edDrZ + 0.54f,
                facingYaw = 0f
            ),
            // Royal Promenade: sideboard drawers & wall cabinet
            InteractiveFurniture(
                id = "drawer_promenade_center",
                nameAr = "درج الرواق الملكي",
                kind = FurnitureKind.DRAWER,
                worldX = prDrX, worldY = 0.68f, worldZ = prDrZ + 0.52f,
                facingYaw = 0f,
                containedItemUid = "guard_key"
            ),
            InteractiveFurniture(
                id = "cabinet_promenade_west",
                nameAr = "خزانة الرواق الغربية",
                kind = FurnitureKind.CABINET,
                worldX = prCbX, worldY = 0.75f, worldZ = prCbZ + 0.56f,
                facingYaw = 0f
            ),
            InteractiveFurniture(
                id = "drawer_promenade_east",
                nameAr = "درج الرواق الشرقي",
                kind = FurnitureKind.DRAWER,
                worldX = prDr2X, worldY = 0.68f, worldZ = prDr2Z - 0.54f,
                facingYaw = PI.toFloat()
            ),
            // Guard Armory: chest, drawer, and weapons cabinet
            InteractiveFurniture(
                id = "chest_guard",
                nameAr = "صندوق غرفة الحارس",
                kind = FurnitureKind.CHEST,
                worldX = cgX, worldY = 0.32f, worldZ = cgZ + 0.34f,
                facingYaw = 0f,
                containedItemUid = "crowbar"
            ),
            InteractiveFurniture(
                id = "drawer_guard_west",
                nameAr = "درج مكتب الحارس",
                kind = FurnitureKind.DRAWER,
                worldX = gdDrX, worldY = 0.68f, worldZ = gdDrZ + 0.54f,
                facingYaw = 0f,
                containedItemUid = "spare_battery_guard"
            ),
            InteractiveFurniture(
                id = "cabinet_guard_east",
                nameAr = "خزانة أسلحة الحارس",
                kind = FurnitureKind.CABINET,
                worldX = gdCbX + 0.56f, worldY = 0.75f, worldZ = gdCbZ,
                facingYaw = -PI.toFloat() / 2f
            ),
            // West Crypt: iron chest & embalming drawer
            InteractiveFurniture(
                id = "chest_crypt",
                nameAr = "صندوق القبو الحديدي",
                kind = FurnitureKind.CHEST,
                worldX = wcX, worldY = 0.32f, worldZ = wcZ,
                facingYaw = PI.toFloat() / 2f,
                containedItemUid = "wire_cutters"
            ),
            InteractiveFurniture(
                id = "drawer_crypt",
                nameAr = "درج طاولة التحنيط",
                kind = FurnitureKind.DRAWER,
                worldX = wcDrX - 0.54f, worldY = 0.68f, worldZ = wcDrZ,
                facingYaw = PI.toFloat() / 2f
            ),
            // Basement Hall: wall cabinet & hallway drawer
            InteractiveFurniture(
                id = "cabinet_basement_south",
                nameAr = "خزانة ممر القبو",
                kind = FurnitureKind.CABINET,
                worldX = bhCb1X, worldY = 0.75f, worldZ = bhCb1Z + 0.56f,
                facingYaw = 0f
            ),
            InteractiveFurniture(
                id = "drawer_basement_south",
                nameAr = "درج ممر القبو الجنوبي",
                kind = FurnitureKind.DRAWER,
                worldX = bhDr1X, worldY = 0.68f, worldZ = bhDr1Z + 0.54f,
                facingYaw = 0f
            ),
            // Grand Library: 2 archival cabinets & desk drawer
            InteractiveFurniture(
                id = "cabinet_library",
                nameAr = "خزانة المكتبة الجنوبية",
                kind = FurnitureKind.CABINET,
                worldX = clX, worldY = 0.75f, worldZ = clZ + 0.56f,
                facingYaw = 0f,
                containedItemUid = "spare_battery_library"
            ),
            InteractiveFurniture(
                id = "cabinet_library_north",
                nameAr = "خزانة المخطوطات الشمالية",
                kind = FurnitureKind.CABINET,
                worldX = clNX, worldY = 0.75f, worldZ = clNZ - 0.56f,
                facingYaw = PI.toFloat(),
                containedItemUid = "metal_lever"
            ),
            InteractiveFurniture(
                id = "drawer_library_east",
                nameAr = "درج مكتب المكتبة",
                kind = FurnitureKind.DRAWER,
                worldX = clDrX + 0.54f, worldY = 0.68f, worldZ = clDrZ,
                facingYaw = -PI.toFloat() / 2f
            ),
            // Storage Room: chest, cabinet, and supply drawer
            InteractiveFurniture(
                id = "chest_storage",
                nameAr = "صندوق التخزين الحديدي",
                kind = FurnitureKind.CHEST,
                worldX = csX, worldY = 0.32f, worldZ = csZ,
                facingYaw = 0f,
                containedItemUid = "train_key"
            ),
            InteractiveFurniture(
                id = "cabinet_storage_south",
                nameAr = "خزانة الصيانة والكهرباء",
                kind = FurnitureKind.CABINET,
                worldX = stCbX + 0.56f, worldY = 0.75f, worldZ = stCbZ,
                facingYaw = -PI.toFloat() / 2f,
                containedItemUid = "electrical_fuse"
            ),
            InteractiveFurniture(
                id = "drawer_storage_east",
                nameAr = "درج أدوات التخزين",
                kind = FurnitureKind.DRAWER,
                worldX = stDrX + 0.54f, worldY = 0.68f, worldZ = stDrZ,
                facingYaw = -PI.toFloat() / 2f
            ),
            // Backyard Garden Chest & Underground Station Drawer
            InteractiveFurniture(
                id = "chest_garden",
                nameAr = "صندوق الحديقة الحجري",
                kind = FurnitureKind.CHEST,
                worldX = gnChX, worldY = 0.32f, worldZ = gnChZ,
                facingYaw = PI.toFloat(),
                containedItemUid = "gate_key"
            ),
            InteractiveFurniture(
                id = "drawer_station",
                nameAr = "درج محطة القطار",
                kind = FurnitureKind.DRAWER,
                worldX = sttnDrX, worldY = 0.68f, worldZ = sttnDrZ - 0.54f,
                facingYaw = PI.toFloat(),
                containedItemUid = "spare_battery_station"
            ),
            // Gramophones & Guard Note
            InteractiveFurniture(
                id = "gramophone_hall",
                nameAr = "حاكي القاعة الملكية",
                kind = FurnitureKind.GRAMOPHONE,
                worldX = grX + 0.45f, worldY = 0.65f, worldZ = grZ + 0.35f,
                facingYaw = 0f
            ),
            InteractiveFurniture(
                id = "gramophone_basement",
                nameAr = "حاكي ممر القبو",
                kind = FurnitureKind.GRAMOPHONE,
                worldX = gr2X, worldY = 0.65f, worldZ = gr2Z,
                facingYaw = PI.toFloat() / 2f
            ),
            InteractiveFurniture(
                id = "note_basement",
                nameAr = "مذكرة الحارس المفقودة",
                kind = FurnitureKind.NOTE,
                worldX = ntX, worldY = 1.25f, worldZ = ntZ,
                facingYaw = PI.toFloat() / 2f,
                noteTextAr = "احذر! إذا رآك الأعداء وأنت تدخل الخزانة سيفتحونها ويمسكونك! ولا يمكنك دفعهم أكثر من مرتين فقط (تمنحك كل دفعة ٧ ثوانٍ للهرب). ابحث في الأدراج والخزائن المنتشرة في القصر للهروب عبر البوابة أو القطار."
            )
        )
    }

    /**
     * Neat palace wardrobes flush against solid '#' walls (back panel touching wall, front door facing room!).
     */
    fun initialHidingSpots(): List<HidingSpot> {
        fun wallWardrobe(id: String, name: String, tx: Int, tz: Int, wallDx: Int, wallDz: Int): HidingSpot {
            val (cx, cz) = tileCenter(tx, tz)
            // Back of wardrobe sits flush against solid wall at (tx - wallDx, tz - wallDz)
            val offset = TILE_SIZE * 0.5f - 0.52f
            val wx = cx - wallDx * offset
            val wz = cz - wallDz * offset
            val exitX = wx + wallDx * 1.10f
            val exitZ = wz + wallDz * 1.10f
            // lookYaw so local -Z faces outward along (wallDx, wallDz):
            // forward = (sin(yaw), -cos(yaw)) = (wallDx, wallDz)
            val lookYaw = when {
                wallDx == 1 -> PI.toFloat() / 2f
                wallDx == -1 -> -PI.toFloat() / 2f
                wallDz == 1 -> PI.toFloat()
                else -> 0f
            }
            return HidingSpot(id, name, tx, tz, wx, wz, exitX, exitZ, lookYaw)
        }
        return listOf(
            wallWardrobe("hide_basement", "خزانة ممر القبو", 7, 26, 1, 0),              // against cell wall col 6
            wallWardrobe("hide_crypt", "خزانة القبو الغربي", 5, 22, 0, -1),            // against south wall row 23
            wallWardrobe("hide_kitchen", "خزانة المطبخ الملكي", 1, 11, 1, 0),          // against west wall col 0
            wallWardrobe("hide_dining_west", "خزانة قاعة الطعام الغربية", 7, 12, 0, -1), // against south wall row 13
            wallWardrobe("hide_dining_center", "خزانة القاعة الملكية", 13, 12, 0, -1), // against south wall row 13
            wallWardrobe("hide_dining_east", "خزانة قاعة الطعام الشرقية", 20, 12, 0, -1), // against south wall row 13
            wallWardrobe("hide_library", "خزانة المكتبة السرية", 26, 8, 0, 1),         // against north wall row 7
            wallWardrobe("hide_promenade", "دولاب الرواق الملكي", 2, 14, 0, 1),        // against north wall row 13
            wallWardrobe("hide_guard", "خزانة غرفة الحارس", 30, 16, -1, 0),            // against east wall col 31
            wallWardrobe("hide_storage", "خزانة غرفة التخزين", 30, 26, -1, 0),         // against east wall col 31
            wallWardrobe("hide_station", "كشك محطة القطار", 5, 30, 1, 0)               // against west wall col 4
        )
    }

    fun initialEnemies(): List<EnemyEntity> {
        fun pt(tx: Int, tz: Int) = tileCenter(tx, tz)
        val (nx, nz) = pt(26, 2)
        val (sx, sz) = pt(23, 10)
        val (skEastX, skEastZ) = pt(20, 11)
        val (skGardenX, skGardenZ) = pt(10, 3)

        // All 4 creatures start far from Starting Cell (3,25) and patrol the entire reorganized palace through doors!
        // Sight ranges tuned for realistic distance-aware visibility (cannot spot you across giant halls).
        return listOf(
            EnemyEntity(
                id = "nosferatu",
                type = EnemyType.NOSFERATU,
                x = nx, z = nz, yaw = PI.toFloat(),
                speedPatrol = 2.05f, speedChase = 3.45f,
                sightRange = 11.5f, hearingRange = 19.0f, catchRadius = 1.04f,
                waypoints = listOf(
                    pt(26, 2), pt(15, 3), pt(6, 3), pt(15, 6),
                    pt(15, 8), pt(17, 10), pt(21, 10), pt(22, 14),
                    pt(16, 14), pt(10, 14), pt(10, 19), pt(12, 25),
                    pt(20, 25), pt(20, 19), pt(16, 14), pt(16, 12),
                    pt(11, 10), pt(4, 10), pt(3, 15), pt(9, 14),
                    pt(15, 8), pt(15, 4)
                )
            ),
            EnemyEntity(
                id = "old_servant",
                type = EnemyType.OLD_SERVANT,
                x = sx, z = sz, yaw = -PI.toFloat() / 2f,
                speedPatrol = 1.78f, speedChase = 3.22f,
                sightRange = 9.5f, hearingRange = 17.5f, catchRadius = 0.96f,
                waypoints = listOf(
                    pt(23, 10), pt(22, 14), pt(16, 14), pt(9, 14),
                    pt(9, 12), pt(7, 10), pt(4, 10), pt(3, 15),
                    pt(9, 16), pt(11, 22), pt(18, 22), pt(21, 16),
                    pt(22, 12), pt(23, 9)
                )
            ),
            EnemyEntity(
                id = "skeleton_east",
                type = EnemyType.SKELETON,
                x = skEastX, z = skEastZ, yaw = 0f,
                speedPatrol = 1.35f, speedChase = 2.88f,
                sightRange = 7.5f, hearingRange = 15.0f, catchRadius = 0.94f,
                waypoints = listOf(
                    pt(20, 11), pt(22, 14), pt(20, 20), pt(19, 26),
                    pt(11, 26), pt(10, 19), pt(9, 14), pt(4, 14),
                    pt(3, 10), pt(11, 10), pt(14, 10), pt(21, 10)
                )
            ),
            EnemyEntity(
                id = "skeleton_garden",
                type = EnemyType.SKELETON,
                x = skGardenX, z = skGardenZ, yaw = PI.toFloat(),
                speedPatrol = 1.38f, speedChase = 2.92f,
                sightRange = 7.8f, hearingRange = 15.5f, catchRadius = 0.94f,
                waypoints = listOf(
                    pt(10, 3), pt(6, 5), pt(15, 5), pt(22, 3),
                    pt(15, 6), pt(15, 8), pt(13, 10), pt(16, 14),
                    pt(10, 14), pt(9, 11), pt(15, 8), pt(15, 4)
                )
            )
        )
    }

    fun initialFloorTraps(): List<NoiseFloorTrap> {
        fun trap(id: String, tx: Int, tz: Int, kind: FloorTrapKind, room: String, radius: Float = 0.95f): NoiseFloorTrap {
            val (wx, wz) = tileCenter(tx, tz)
            return NoiseFloorTrap(id, wx, wz, radius, kind, room)
        }
        return listOf(
            trap("trap_basement_glass", 12, 22, FloorTrapKind.BROKEN_GLASS, "ممر القبو الرئيسي"),
            trap("trap_basement_planks", 19, 19, FloorTrapKind.CREAKY_PLANKS, "ممر القبو الرئيسي"),
            trap("trap_promenade_planks", 10, 15, FloorTrapKind.CREAKY_PLANKS, "الرواق الملكي الأوسط"),
            trap("trap_kitchen_glass", 3, 10, FloorTrapKind.BROKEN_GLASS, "المطبخ الملكي"),
            trap("trap_dining_w_planks", 8, 11, FloorTrapKind.CREAKY_PLANKS, "قاعة الطعام الغربية"),
            trap("trap_dining_c_planks", 14, 9, FloorTrapKind.CREAKY_PLANKS, "قاعة الطعام الملكية الوسطى"),
            trap("trap_dining_e_planks", 21, 11, FloorTrapKind.CREAKY_PLANKS, "قاعة الطعام الشرقية"),
            trap("trap_library_planks", 27, 10, FloorTrapKind.CREAKY_PLANKS, "المكتبة الأثرية"),
            trap("trap_guard_grate", 27, 15, FloorTrapKind.METAL_GRATE, "غرفة الحارس"),
            trap("trap_crypt_glass", 4, 19, FloorTrapKind.BROKEN_GLASS, "القبو الغربي والتحنيط"),
            trap("trap_storage_grate", 26, 23, FloorTrapKind.METAL_GRATE, "غرفة التخزين"),
            trap("trap_garden_glass", 15, 4, FloorTrapKind.BROKEN_GLASS, "الحديقة الملكية الخلفية"),
            trap("trap_station_grate", 15, 30, FloorTrapKind.METAL_GRATE, "محطة القطار تحت الأرض")
        )
    }

    fun initialBatSwarms(): List<BatSwarm> {
        val (b1x, b1z) = tileCenter(14, 15)
        val (b2x, b2z) = tileCenter(15, 4)
        val (b3x, b3z) = tileCenter(15, 30)
        val (b4x, b4z) = tileCenter(4, 21)
        return listOf(
            BatSwarm("bat_promenade", b1x, b1z, b1x, 2.25f, b1z, 0f),
            BatSwarm("bat_garden", b2x, b2z, b2x, 2.20f, b2z, 2.1f),
            BatSwarm("bat_station", b3x, b3z, b3x, 2.20f, b3z, 4.2f),
            BatSwarm("bat_crypt", b4x, b4z, b4x, 2.20f, b4z, 1.1f)
        )
    }
}
