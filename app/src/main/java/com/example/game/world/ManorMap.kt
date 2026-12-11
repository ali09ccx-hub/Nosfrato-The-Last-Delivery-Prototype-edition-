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
    const val WALL_HEIGHT = 3.2f
    const val FENCE_HEIGHT = 2.2f
    const val MAP_WIDTH = 22
    const val MAP_HEIGHT = 28

    // Legend:
    // '#' = Interior gothic stone wall
    // 'F' = Backyard stone & iron fence wall
    // 'P' = Interior / garden pillar
    // 'g' = Open-sky backyard garden ground
    // 'k' = Kitchen tiled floor
    // ',' = Main corridor & east study wood floor
    // '.' = Basement, starting cell, & underground tunnel stone floor
    // 's' = Storage room floor
    // 'D' = Interactive Door
    // 'G' = Back Escape Gate
    // 'T' = Underground Train & Rails
    val GRID: Array<String> = arrayOf(
        "FFFFFFFFFFgFFFFFFFFFFF", // 00: Back Gate exit tile at (10, 0)
        "Fgggggggg#G#gggggggggF", // 01: Back Escape Gate at (10, 1)
        "FggggggggggggggggggggF", // 02: Backyard Garden North
        "FggPggggggggggggggPggF", // 03: Garden with stone pillars
        "FggggggggggggggggggggF", // 04: Backyard Garden Mid
        "FggggggggggggggggggggF", // 05: Backyard Garden South
        "##########D###########", // 06: Garden Door at (10, 6)
        "#kkkkkk#,,,,,,,,,,,,,#", // 07: Kitchen (1..6) | Main Corridor + East Study (8..20)
        "#kkkkkk#,,,,,,#,,,,,,#", // 08
        "#kkkkkkD,,,,,,D,,,,,,#", // 09: Kitchen Door (7,9) | Study Door (14,9)
        "#kkkkkk#,,,,,,#,,,,,,#", // 10
        "#kkkkkk#,,,,,,#,,,,,,#", // 11
        "#kkkkkk#,,,,,,#,,,,,,#", // 12
        "###D######D###########", // 13: Service Door (3,13) | Basement North Door (10,13)
        "#.............#ssssss#", // 14: Basement Corridor (1..13) | Storage Room (15..20)
        "#.............#ssssss#", // 15
        "#.............#ssssss#", // 16
        "####D##...P...Dssssss#", // 17: Cell Door (4,17) | Pillar (10,17) | Storage Door (14,17)
        "#.....#.......#ssssss#", // 18: Starting Cell (1..5) | Basement (7..13) | Storage (15..20)
        "#.....#.......#ssssss#", // 19
        "#.....#.......#ssssss#", // 20
        "#.....#.......#ssssss#", // 21
        "##########D###########", // 22: Underground Tunnel Gate at (10, 22)
        "########......########", // 23: Underground Tunnel Entry
        "####..............####", // 24: Underground Station Platform
        "####..............####", // 25: Underground Station Platform
        "####TTTTTTTTTTTTTT####", // 26: Underground Train & Rails
        "######################"  // 27: South Tunnel Wall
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
                    val isPassable = door != null && (door.isOpen || door.openProgress > 0.72f || allowClosedDoors)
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
            tz <= 1 && tx == 10 -> "بوابة الهروب الخلفية"
            tz in 1..5 -> "الحديقة الخلفية"
            tz in 7..12 && tx in 1..6 -> "المطبخ الصغير"
            tz in 7..12 && tx in 15..20 -> "الجناح الشرقي"
            tz in 7..12 && tx in 8..14 -> "الممر الرئيسي"
            tz in 18..21 && tx in 1..5 -> "زنزانة البداية"
            tz in 14..21 && tx in 15..20 -> "غرفة التخزين"
            tz in 14..21 -> "ممر القبو"
            tz >= 23 -> "محطة القطار تحت الأرض"
            else -> "قصر نوسفراتو"
        }
    }

    val ELECTRICAL_PANEL_POS: Pair<Float, Float> by lazy {
        val (cx, _) = tileCenter(12, 7)
        cx to (7 * TILE_SIZE + 0.16f)
    }

    val GATE_WIRES_POS: Pair<Float, Float> by lazy {
        val (cx, _) = tileCenter(10, 1)
        cx to (2 * TILE_SIZE - 0.15f)
    }

    val GATE_MECHANISM_POS: Pair<Float, Float> by lazy {
        val (cx, _) = tileCenter(11, 2)
        (cx - 0.4f) to (2 * TILE_SIZE + 0.22f)
    }

    val TRAIN_CONSOLE_POS: Pair<Float, Float> by lazy {
        val (cx, cz) = tileCenter(7, 25)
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

    data class TorchLight(val x: Float, val y: Float, val z: Float, val r: Float, val g: Float, val b: Float)

    val TORCH_LIGHTS: List<TorchLight> by lazy {
        fun pt(tx: Int, tz: Int) = tileCenter(tx, tz)
        val (t1x, t1z) = pt(4, 16)
        val (t2x, t2z) = pt(10, 15)
        val (t3x, t3z) = pt(17, 17)
        val (t4x, t4z) = pt(3, 9)
        val (t5x, t5z) = pt(10, 9)
        val (t6x, t6z) = pt(17, 9)
        val (t7x, t7z) = pt(10, 2)
        val (t8x, t8z) = pt(10, 24)
        listOf(
            TorchLight(t1x, 2.25f, t1z, 1.0f, 0.72f, 0.42f),
            TorchLight(t2x, 2.25f, t2z, 1.0f, 0.70f, 0.40f),
            TorchLight(t3x, 2.25f, t3z, 0.95f, 0.72f, 0.45f),
            TorchLight(t4x, 2.25f, t4z, 1.0f, 0.78f, 0.52f),
            TorchLight(t5x, 2.40f, t5z, 1.05f, 0.76f, 0.46f),
            TorchLight(t6x, 2.25f, t6z, 1.0f, 0.72f, 0.44f),
            TorchLight(t7x, 2.55f, t7z, 0.72f, 0.85f, 1.10f),
            TorchLight(t8x, 2.35f, t8z, 0.95f, 0.82f, 0.55f)
        )
    }

    val STATIC_PROPS: List<PropBox> by lazy {
        val list = mutableListOf<PropBox>()
        val (cellTableX, cellTableZ) = tileCenter(5, 20)
        list += PropBox(cellTableX, 0.35f, cellTableZ, 0.9f, 0.7f, 0.7f, 1)
        val (kTableX, kTableZ) = tileCenter(2, 8)
        list += PropBox(kTableX, 0.42f, kTableZ, 1.3f, 0.84f, 0.8f, 1)
        val (kCounterX, kCounterZ) = tileCenter(5, 11)
        list += PropBox(kCounterX, 0.42f, kCounterZ, 1.2f, 0.84f, 0.8f, 1)
        val (stoveX, stoveZ) = tileCenter(1, 8)
        list += PropBox(stoveX - 0.55f, 0.65f, stoveZ, 0.75f, 1.3f, 1.1f, 0)
        val (sCrate1X, sCrate1Z) = tileCenter(18, 15)
        list += PropBox(sCrate1X, 0.4f, sCrate1Z, 0.95f, 0.8f, 0.95f, 1)
        val (sCrate2X, sCrate2Z) = tileCenter(19, 19)
        list += PropBox(sCrate2X, 0.4f, sCrate2Z, 0.95f, 0.8f, 0.95f, 1)
        val (shelfX, shelfZ) = tileCenter(20, 18)
        list += PropBox(shelfX + 0.45f, 1.1f, shelfZ, 0.7f, 2.2f, 1.5f, 1)
        val (deskX, deskZ) = tileCenter(19, 8)
        list += PropBox(deskX, 0.42f, deskZ, 1.2f, 0.84f, 0.8f, 1)
        val (bookX, bookZ) = tileCenter(20, 11)
        list += PropBox(bookX + 0.45f, 1.15f, bookZ, 0.65f, 2.3f, 1.3f, 1)
        val (pedX, pedZ) = tileCenter(2, 2)
        list += PropBox(pedX, 0.45f, pedZ, 0.8f, 0.9f, 0.8f, 0)
        val (tomb1X, tomb1Z) = tileCenter(16, 4)
        list += PropBox(tomb1X, 0.55f, tomb1Z, 0.7f, 1.1f, 0.35f, 0)
        val (tomb2X, tomb2Z) = tileCenter(6, 4)
        list += PropBox(tomb2X, 0.55f, tomb2Z, 0.7f, 1.1f, 0.35f, 0)
        // Station bench
        val (stBenchX, stBenchZ) = tileCenter(15, 24)
        list += PropBox(stBenchX, 0.35f, stBenchZ, 1.4f, 0.6f, 0.7f, 1)
        list
    }

    val STATIC_COLLIDERS: List<StaticCollider> by lazy {
        STATIC_PROPS.map { StaticCollider(it.x, it.z, maxOf(it.sx, it.sz) * 0.42f) }
    }

    fun initialDoors(): List<DoorState> = listOf(
        DoorState(DoorId.CELL_DOOR, 4, 17, "باب الزنزانة", isVerticalAxis = false, requiredKey = ItemId.CELL_KEY, isLocked = true),
        DoorState(DoorId.BASEMENT_NORTH_DOOR, 10, 13, "باب القبو الرئيسي", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.SERVICE_DOOR, 3, 13, "باب المطبخ الخدمي", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.KITCHEN_DOOR, 7, 9, "باب المطبخ", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.STORAGE_DOOR, 14, 17, "باب غرفة التخزين", isVerticalAxis = true, requiredKey = ItemId.STORAGE_KEY, isLocked = true),
        DoorState(DoorId.STUDY_DOOR, 14, 9, "باب الجناح الشرقي", isVerticalAxis = true, requiredKey = null, isLocked = false),
        DoorState(DoorId.GARDEN_DOOR, 10, 6, "باب الحديقة الخلفية", isVerticalAxis = false, requiredKey = null, isLocked = false),
        DoorState(DoorId.BACK_ESCAPE_GATE, 10, 1, "بوابة الهروب الخلفية", isVerticalAxis = false, requiredKey = ItemId.GATE_KEY, isLocked = true, isEscapeGate = true),
        DoorState(DoorId.TUNNEL_GATE, 10, 22, "بوابة نفق القطار", isVerticalAxis = false, requiredKey = ItemId.TUNNEL_KEY, isLocked = true)
    )

    fun initialWorldItems(): List<WorldItem> {
        fun itemAt(uid: String, id: ItemId, tx: Int, tz: Int, y: Float, room: String, revealed: Boolean = true): WorldItem {
            val (wx, wz) = tileCenter(tx, tz)
            return WorldItem(uid, id, wx, y, wz, room, collected = false, revealed = revealed)
        }
        return listOf(
            // Starting Cell
            itemAt("flashlight_cell", ItemId.FLASHLIGHT, 2, 19, 0.25f, "زنزانة البداية"),
            itemAt("battery_cell", ItemId.BATTERY, 5, 19, 0.25f, "زنزانة البداية"),
            itemAt("cell_key", ItemId.CELL_KEY, 5, 20, 0.78f, "زنزانة البداية"),
            // Kitchen
            itemAt("storage_key", ItemId.STORAGE_KEY, 2, 8, 0.92f, "المطبخ الصغير"),
            itemAt("screwdriver", ItemId.SCREWDRIVER, 5, 11, 0.95f, "المطبخ الصغير", revealed = false),
            itemAt("spare_battery_kitchen", ItemId.SPARE_BATTERY, 1, 9, 0.85f, "المطبخ الصغير", revealed = false),
            // Storage Room
            itemAt("wire_cutters", ItemId.WIRE_CUTTERS, 18, 15, 0.88f, "غرفة التخزين"),
            itemAt("electrical_fuse", ItemId.ELECTRICAL_FUSE, 19, 19, 0.88f, "غرفة التخزين"),
            itemAt("train_key", ItemId.TRAIN_KEY, 17, 20, 0.65f, "غرفة التخزين", revealed = false),
            // East Study
            itemAt("metal_lever", ItemId.METAL_LEVER, 19, 8, 0.92f, "الجناح الشرقي"),
            itemAt("tunnel_key", ItemId.TUNNEL_KEY, 19, 11, 0.85f, "الجناح الشرقي", revealed = false),
            itemAt("spare_battery_study", ItemId.SPARE_BATTERY, 16, 8, 0.25f, "الجناح الشرقي"),
            // Garden & Station
            itemAt("gate_key", ItemId.GATE_KEY, 2, 2, 0.98f, "الحديقة الخلفية"),
            itemAt("spare_battery_station", ItemId.SPARE_BATTERY, 15, 24, 0.72f, "محطة القطار تحت الأرض")
        )
    }

    fun initialFurniture(): List<InteractiveFurniture> {
        fun pt(tx: Int, tz: Int) = tileCenter(tx, tz)
        val (ckX, ckZ) = pt(1, 9)
        val (dkX, dkZ) = pt(5, 11)
        val (dsX, dsZ) = pt(19, 11)
        val (csX, csZ) = pt(17, 20)
        val (grX, grZ) = pt(9, 11)
        val (ntX, ntZ) = pt(7, 17)
        return listOf(
            InteractiveFurniture(
                id = "cabinet_kitchen",
                nameAr = "خزانة المطبخ",
                kind = FurnitureKind.CABINET,
                worldX = ckX - 0.55f, worldY = 0.75f, worldZ = ckZ,
                facingYaw = PI.toFloat() / 2f,
                containedItemUid = "spare_battery_kitchen"
            ),
            InteractiveFurniture(
                id = "drawer_kitchen",
                nameAr = "درج طاولة المطبخ",
                kind = FurnitureKind.DRAWER,
                worldX = dkX, worldY = 0.68f, worldZ = dkZ,
                facingYaw = 0f,
                containedItemUid = "screwdriver"
            ),
            InteractiveFurniture(
                id = "drawer_study",
                nameAr = "خزانة الجناح الشرقي",
                kind = FurnitureKind.CABINET,
                worldX = dsX + 0.3f, worldY = 0.75f, worldZ = dsZ,
                facingYaw = -PI.toFloat() / 2f,
                containedItemUid = "tunnel_key"
            ),
            InteractiveFurniture(
                id = "chest_storage",
                nameAr = "صندوق التخزين الحديدي",
                kind = FurnitureKind.CHEST,
                worldX = csX, worldY = 0.32f, worldZ = csZ,
                facingYaw = 0f,
                containedItemUid = "train_key"
            ),
            InteractiveFurniture(
                id = "gramophone_hall",
                nameAr = "حاكي القصر القديم (لتشتيت الأعداء)",
                kind = FurnitureKind.GRAMOPHONE,
                worldX = grX, worldY = 0.65f, worldZ = grZ,
                facingYaw = 0f
            ),
            InteractiveFurniture(
                id = "note_basement",
                nameAr = "مذكرة الحارس المفقودة",
                kind = FurnitureKind.NOTE,
                worldX = ntX, worldY = 1.25f, worldZ = ntZ,
                facingYaw = PI.toFloat() / 2f,
                noteTextAr = "طريقان للهرب: البوابة الخلفية (تحتاج مفكاً ومصهراً وقاطع أسلاك وذراعاً ومفتاح البوابة)، أو القطار تحت الأرض (مفتاح النفق + الكهرباء + مفتاح القطار)."
            )
        )
    }

    fun initialHidingSpots(): List<HidingSpot> = listOf(
        HidingSpot("hide_basement", "خزانة القبو المظلمة", 7, 20, 7 * TILE_SIZE + 0.55f, (20 + 0.5f) * TILE_SIZE, (7 + 0.8f) * TILE_SIZE, (20 + 0.5f) * TILE_SIZE, 0f),
        HidingSpot("hide_kitchen", "خزانة المطبخ الخشبية", 1, 11, 1 * TILE_SIZE + 0.55f, (11 + 0.5f) * TILE_SIZE, (1 + 0.8f) * TILE_SIZE, (11 + 0.5f) * TILE_SIZE, 0f),
        HidingSpot("hide_main", "دولاب الممر الرئيسي", 8, 8, 8 * TILE_SIZE + 0.55f, (8 + 0.5f) * TILE_SIZE, (8 + 0.8f) * TILE_SIZE, (8 + 0.5f) * TILE_SIZE, 0f),
        HidingSpot("hide_storage", "خزانة غرفة التخزين", 20, 15, 21 * TILE_SIZE - 0.55f, (15 + 0.5f) * TILE_SIZE, (20 + 0.2f) * TILE_SIZE, (15 + 0.5f) * TILE_SIZE, PI.toFloat()),
        HidingSpot("hide_study", "خزانة المكتب الشرقية", 16, 12, (16 + 0.5f) * TILE_SIZE, 13 * TILE_SIZE - 0.55f, (16 + 0.5f) * TILE_SIZE, 12 * TILE_SIZE + 0.1f, 0f),
        HidingSpot("hide_station", "كشك محطة القطار", 5, 24, 4 * TILE_SIZE + 0.65f, (24 + 0.5f) * TILE_SIZE, 5 * TILE_SIZE + 0.4f, (24 + 0.5f) * TILE_SIZE, PI.toFloat() / 2f)
    )

    fun initialEnemies(): List<EnemyEntity> {
        fun pt(tx: Int, tz: Int) = tileCenter(tx, tz)
        val (nx, nz) = pt(19, 2)
        val (sx, sz) = pt(19, 9)
        val (skStudyX, skStudyZ) = pt(17, 11)
        val (skGardenX, skGardenZ) = pt(5, 3)

        return listOf(
            EnemyEntity(
                id = "nosferatu",
                type = EnemyType.NOSFERATU,
                x = nx, z = nz, yaw = PI.toFloat(),
                speedPatrol = 1.95f, speedChase = 3.45f,
                sightRange = 13.0f, hearingRange = 16.0f, catchRadius = 1.02f,
                waypoints = listOf(pt(19, 2), pt(14, 2), pt(9, 4), pt(16, 4), pt(17, 8), pt(11, 8))
            ),
            EnemyEntity(
                id = "old_servant",
                type = EnemyType.OLD_SERVANT,
                x = sx, z = sz, yaw = -PI.toFloat() / 2f,
                speedPatrol = 1.65f, speedChase = 3.15f,
                sightRange = 10.5f, hearingRange = 14.0f, catchRadius = 0.95f,
                waypoints = listOf(pt(19, 9), pt(16, 11), pt(11, 9), pt(8, 11), pt(16, 8))
            ),
            EnemyEntity(
                id = "skeleton_study",
                type = EnemyType.SKELETON,
                x = skStudyX, z = skStudyZ, yaw = 0f,
                speedPatrol = 1.20f, speedChase = 2.65f,
                sightRange = 6.0f, hearingRange = 12.0f, catchRadius = 0.92f,
                waypoints = listOf(pt(17, 11), pt(16, 8), pt(19, 10))
            ),
            EnemyEntity(
                id = "skeleton_garden",
                type = EnemyType.SKELETON,
                x = skGardenX, z = skGardenZ, yaw = PI.toFloat(),
                speedPatrol = 1.25f, speedChase = 2.75f,
                sightRange = 6.5f, hearingRange = 12.5f, catchRadius = 0.92f,
                waypoints = listOf(pt(5, 3), pt(4, 2), pt(10, 3), pt(13, 3))
            )
        )
    }

    fun initialFloorTraps(): List<NoiseFloorTrap> {
        fun trap(id: String, tx: Int, tz: Int, kind: FloorTrapKind, room: String, radius: Float = 0.92f): NoiseFloorTrap {
            val (wx, wz) = tileCenter(tx, tz)
            return NoiseFloorTrap(id, wx, wz, radius, kind, room)
        }
        return listOf(
            trap("trap_basement_glass", 9, 16, FloorTrapKind.BROKEN_GLASS, "ممر القبو"),
            trap("trap_basement_planks", 10, 14, FloorTrapKind.CREAKY_PLANKS, "ممر القبو"),
            trap("trap_kitchen_glass", 4, 10, FloorTrapKind.BROKEN_GLASS, "المطبخ الصغير"),
            trap("trap_hall_planks", 11, 10, FloorTrapKind.CREAKY_PLANKS, "الممر الرئيسي"),
            trap("trap_study_planks", 16, 10, FloorTrapKind.CREAKY_PLANKS, "الجناح الشرقي"),
            trap("trap_storage_grate", 17, 17, FloorTrapKind.METAL_GRATE, "غرفة التخزين"),
            trap("trap_garden_glass", 10, 4, FloorTrapKind.BROKEN_GLASS, "الحديقة الخلفية"),
            trap("trap_station_grate", 10, 24, FloorTrapKind.METAL_GRATE, "محطة القطار تحت الأرض")
        )
    }

    fun initialBatSwarms(): List<BatSwarm> {
        val (b1x, b1z) = tileCenter(6, 15)
        val (b2x, b2z) = tileCenter(10, 4)
        val (b3x, b3z) = tileCenter(10, 24)
        return listOf(
            BatSwarm("bat_basement", b1x, b1z, b1x, 1.95f, b1z, 0f),
            BatSwarm("bat_garden", b2x, b2z, b2x, 2.05f, b2z, 2.1f),
            BatSwarm("bat_station", b3x, b3z, b3x, 2.0f, b3z, 4.2f)
        )
    }
}
