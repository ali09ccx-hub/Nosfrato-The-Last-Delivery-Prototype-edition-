package com.example.game.ai

import com.example.game.model.DoorState
import com.example.game.model.FloorWaypoint
import com.example.game.model.PuzzleProgress
import com.example.game.world.ManorMap
import java.util.PriorityQueue
import kotlin.math.abs

/**
 * Fast 3-Floor A* Grid Pathfinder for NOSFERATO: LAST DELIVERY — ALPHA 1.
 * Supports seamless multi-floor routing via Staircase A (Floor 0 <-> 1) and Staircase B (Floor 1 <-> 2),
 * while strictly respecting locked doors, barred doors, the minecart choke, unbreached mine wall,
 * and the permanently blocked Alpha 2 upper staircase ('X').
 */
object GridPathfinder {

    private data class Node(
        val floor: Int,
        val x: Int,
        val z: Int,
        val g: Int,
        val f: Int
    ) : Comparable<Node> {
        override fun compareTo(other: Node): Int = f - other.f
    }

    private fun pack(floor: Int, x: Int, z: Int): Int =
        (floor shl 14) or (z shl 7) or x

    private fun unpack(code: Int): FloorWaypoint =
        FloorWaypoint(
            floor = (code ushr 14) and 0xF,
            tx = code and 0x7F,
            tz = (code ushr 7) and 0x7F
        )

    private val DIRS = arrayOf(
        intArrayOf(1, 0, 10),
        intArrayOf(-1, 0, 10),
        intArrayOf(0, 1, 10),
        intArrayOf(0, -1, 10),
        intArrayOf(1, 1, 14),
        intArrayOf(1, -1, 14),
        intArrayOf(-1, 1, 14),
        intArrayOf(-1, -1, 14)
    )

    fun findPath(
        startFloor: Int,
        startX: Int,
        startZ: Int,
        goalFloor: Int,
        goalX: Int,
        goalZ: Int,
        doors: List<DoorState>,
        puzzle: PuzzleProgress = PuzzleProgress(),
        canChangeFloors: Boolean = false,
        canOpenUnlockedDoors: Boolean = true,
        mineZoneOnly: Boolean = false,
        cookZoneOnly: Boolean = false,
        outdoorZoneOnly: Boolean = false,
        guestHouseOnly: Boolean = false,
        frontGardenOnly: Boolean = false,
        manorOnly: Boolean = false,
        maxVisited: Int = 1200,
        allowCrouchHoles: Boolean = false
    ): List<FloorWaypoint> {
        if (!canChangeFloors && startFloor != goalFloor) return emptyList()
        if (startFloor == goalFloor && startX == goalX && startZ == goalZ) return emptyList()
        if (goalFloor !in 0 until ManorMap.FLOOR_COUNT ||
            goalX !in 0 until ManorMap.MAP_WIDTH ||
            goalZ !in 0 until ManorMap.MAP_HEIGHT
        ) return emptyList()

        val startCode = pack(startFloor, startX, startZ)
        val goalCode = pack(goalFloor, goalX, goalZ)

        val open = PriorityQueue<Node>()
        val gScore = HashMap<Int, Int>(128)
        val cameFrom = HashMap<Int, Int>(128)
        val closed = HashSet<Int>(128)

        fun heuristic(f: Int, x: Int, z: Int): Int {
            val floorPenalty = abs(f - goalFloor) * 90
            return (abs(x - goalX) + abs(z - goalZ)) * 10 + floorPenalty
        }

        gScore[startCode] = 0
        open.add(Node(startFloor, startX, startZ, 0, heuristic(startFloor, startX, startZ)))

        var visited = 0
        while (open.isNotEmpty() && visited < maxVisited) {
            val cur = open.poll() ?: break
            val curCode = pack(cur.floor, cur.x, cur.z)
            if (curCode == goalCode) {
                return reconstruct(cameFrom, goalCode, startCode)
            }
            if (!closed.add(curCode)) continue
            visited++

            // Same-floor neighbors
            for (d in DIRS) {
                val nx = cur.x + d[0]
                val nz = cur.z + d[1]
                if (!isTilePassable(cur.floor, nx, nz, doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly, allowCrouchHoles)) continue
                if (d[0] != 0 && d[1] != 0) {
                    if (!isTilePassable(cur.floor, cur.x + d[0], cur.z, doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly, allowCrouchHoles) ||
                        !isTilePassable(cur.floor, cur.x, cur.z + d[1], doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly, allowCrouchHoles)
                    ) continue
                }
                val nCode = pack(cur.floor, nx, nz)
                if (nCode in closed) continue
                val tentativeG = cur.g + d[2]
                val prevG = gScore[nCode]
                if (prevG == null || tentativeG < prevG) {
                    cameFrom[nCode] = curCode
                    gScore[nCode] = tentativeG
                    open.add(Node(cur.floor, nx, nz, tentativeG, tentativeG + heuristic(cur.floor, nx, nz)))
                }
            }

            // Cross-floor staircase portal neighbors (only for multi-floor hunters!)
            if (canChangeFloors) {
                addStairTransitions(cur, curCode, open, gScore, cameFrom, closed, ::heuristic)
            }
        }
        return emptyList()
    }

    private fun addStairTransitions(
        cur: Node,
        curCode: Int,
        open: PriorityQueue<Node>,
        gScore: HashMap<Int, Int>,
        cameFrom: HashMap<Int, Int>,
        closed: HashSet<Int>,
        heuristic: (Int, Int, Int) -> Int
    ) {
        for (portalTarget in ManorMap.stairTransitionsFrom(cur.floor, cur.x, cur.z)) {
            val nCode = pack(portalTarget.floor, portalTarget.tx, portalTarget.tz)
            if (nCode !in closed) {
                val tentativeG = cur.g + 16
                val prevG = gScore[nCode]
                if (prevG == null || tentativeG < prevG) {
                    cameFrom[nCode] = curCode
                    gScore[nCode] = tentativeG
                    open.add(
                        Node(
                            portalTarget.floor,
                            portalTarget.tx,
                            portalTarget.tz,
                            tentativeG,
                            tentativeG + heuristic(portalTarget.floor, portalTarget.tx, portalTarget.tz)
                        )
                    )
                }
            }
        }
    }

    fun isTilePassable(
        floor: Int,
        tx: Int,
        tz: Int,
        doors: List<DoorState>,
        puzzle: PuzzleProgress,
        canOpenUnlockedDoors: Boolean,
        mineZoneOnly: Boolean,
        cookZoneOnly: Boolean = false,
        outdoorZoneOnly: Boolean = false,
        guestHouseOnly: Boolean = false,
        frontGardenOnly: Boolean = false,
        manorOnly: Boolean = false,
        allowCrouchHoles: Boolean = false
    ): Boolean {
        if (floor !in 0 until ManorMap.FLOOR_COUNT || tx !in 0 until ManorMap.MAP_WIDTH || tz !in 0 until ManorMap.MAP_HEIGHT) {
            return false
        }
        if (mineZoneOnly && !ManorMap.isInMineTile(floor, tx, tz)) return false
        if (cookZoneOnly && !ManorMap.isInCookZone(floor, tx, tz)) return false
        if (outdoorZoneOnly && !ManorMap.isInOutdoorTile(floor, tx, tz)) return false
        if (guestHouseOnly && !ManorMap.isInGuestHouseTile(floor, tx, tz)) return false
        if (frontGardenOnly && !ManorMap.isInFrontGardenTile(floor, tx, tz)) return false
        if (manorOnly && !ManorMap.isInManorTile(floor, tx, tz)) return false
        val ch = ManorMap.tileAt(floor, tx, tz)
        if (ManorMap.isSolidStaticTile(ch)) return false
        if (!allowCrouchHoles && ManorMap.isCrouchOnlyTile(ch)) return false
        if (ch == 'W' && !puzzle.mineWallBreached) return false
        if (ch == 'D' || ch == 'G') {
            val door = doors.firstOrNull { it.floor == floor && it.gridX == tx && it.gridZ == tz } ?: return false
            if (door.isBetaLocked || door.isMazePortal || door.isGenieEscapeDoor) return false
            if (door.isOpen || door.openProgress >= 0.65f) return true
            if (door.isLocked || door.isMetalBarred || door.isMountainGate || door.isElectricFence) return false
            return canOpenUnlockedDoors
        }
        return true
    }

    /**
     * Collider-aware 2x sub-tile (1.2m) 3-Floor A* pathfinder.
     * Routes cleanly around dining tables, lab benches, bookshelves, sofas, and all static colliders!
     * Returns waypoints in sub-grid coordinates (convert with ManorMap.subCellCenter(wp.tx, wp.tz)).
     */
    fun findSubGridPath(
        startFloor: Int,
        startWorldX: Float,
        startWorldZ: Float,
        goalFloor: Int,
        goalWorldX: Float,
        goalWorldZ: Float,
        doors: List<DoorState>,
        puzzle: PuzzleProgress = PuzzleProgress(),
        canChangeFloors: Boolean = false,
        canOpenUnlockedDoors: Boolean = true,
        mineZoneOnly: Boolean = false,
        cookZoneOnly: Boolean = false,
        outdoorZoneOnly: Boolean = false,
        guestHouseOnly: Boolean = false,
        frontGardenOnly: Boolean = false,
        manorOnly: Boolean = false,
        maxVisited: Int = 2800
    ): List<FloorWaypoint> {
        if (!canChangeFloors && startFloor != goalFloor) return emptyList()
        if (startFloor !in 0 until ManorMap.FLOOR_COUNT || goalFloor !in 0 until ManorMap.FLOOR_COUNT) return emptyList()

        val (rawSx, rawSz) = ManorMap.worldToSubCell(startWorldX, startWorldZ)
        val (rawGx, rawGz) = ManorMap.worldToSubCell(goalWorldX, goalWorldZ)

        val (sx, sz) = nearestPassableSubCell(
            startFloor, rawSx, rawSz, startWorldX, startWorldZ,
            doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly
        ) ?: (rawSx to rawSz)

        val (gx, gz) = nearestPassableSubCell(
            goalFloor, rawGx, rawGz, goalWorldX, goalWorldZ,
            doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly
        ) ?: return emptyList()

        if (startFloor == goalFloor && sx == gx && sz == gz) return emptyList()

        val startCode = pack(startFloor, sx, sz)
        val goalCode = pack(goalFloor, gx, gz)

        val open = PriorityQueue<Node>()
        val gScore = HashMap<Int, Int>(256)
        val cameFrom = HashMap<Int, Int>(256)
        val closed = HashSet<Int>(256)

        fun heuristic(f: Int, x: Int, z: Int): Int {
            val floorPenalty = abs(f - goalFloor) * 140
            return (abs(x - gx) + abs(z - gz)) * 10 + floorPenalty
        }

        gScore[startCode] = 0
        open.add(Node(startFloor, sx, sz, 0, heuristic(startFloor, sx, sz)))

        var visited = 0
        while (open.isNotEmpty() && visited < maxVisited) {
            val cur = open.poll() ?: break
            val curCode = pack(cur.floor, cur.x, cur.z)
            if (curCode == goalCode) {
                return reconstruct(cameFrom, goalCode, startCode)
            }
            if (!closed.add(curCode)) continue
            visited++

            for (d in DIRS) {
                val nx = cur.x + d[0]
                val nz = cur.z + d[1]
                if (crossesThinDivider(cur.floor, cur.x, cur.z, nx, nz)) continue
                if (!isSubCellPassable(cur.floor, nx, nz, doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly)) continue
                if (d[0] != 0 && d[1] != 0) {
                    if (crossesThinDivider(cur.floor, cur.x, cur.z, cur.x + d[0], cur.z) ||
                        crossesThinDivider(cur.floor, cur.x, cur.z, cur.x, cur.z + d[1]) ||
                        !isSubCellPassable(cur.floor, cur.x + d[0], cur.z, doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly) ||
                        !isSubCellPassable(cur.floor, cur.x, cur.z + d[1], doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly)
                    ) continue
                }
                val nCode = pack(cur.floor, nx, nz)
                if (nCode in closed) continue
                val tentativeG = cur.g + d[2]
                val prevG = gScore[nCode]
                if (prevG == null || tentativeG < prevG) {
                    cameFrom[nCode] = curCode
                    gScore[nCode] = tentativeG
                    open.add(Node(cur.floor, nx, nz, tentativeG, tentativeG + heuristic(cur.floor, nx, nz)))
                }
            }

            if (canChangeFloors) {
                val tx = cur.x / ManorMap.SUB_GRID_SCALE
                val tz = cur.z / ManorMap.SUB_GRID_SCALE
                val transitions = ManorMap.stairTransitionsFrom(cur.floor, tx, tz)
                for (portalTarget in transitions) {
                    val psx = (portalTarget.tx * ManorMap.SUB_GRID_SCALE + (cur.x and 1)).coerceIn(0, ManorMap.SUB_WIDTH - 1)
                    val psz = (portalTarget.tz * ManorMap.SUB_GRID_SCALE + (cur.z and 1)).coerceIn(0, ManorMap.SUB_HEIGHT - 1)
                    if (!isSubCellPassable(portalTarget.floor, psx, psz, doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly)) continue
                    val nCode = pack(portalTarget.floor, psx, psz)
                    if (nCode !in closed) {
                        val tentativeG = cur.g + 24
                        val prevG = gScore[nCode]
                        if (prevG == null || tentativeG < prevG) {
                            cameFrom[nCode] = curCode
                            gScore[nCode] = tentativeG
                            open.add(Node(portalTarget.floor, psx, psz, tentativeG, tentativeG + heuristic(portalTarget.floor, psx, psz)))
                        }
                    }
                }
            }
        }
        return emptyList()
    }

    fun isSubCellPassable(
        floor: Int,
        sx: Int,
        sz: Int,
        doors: List<DoorState>,
        puzzle: PuzzleProgress,
        canOpenUnlockedDoors: Boolean,
        mineZoneOnly: Boolean,
        cookZoneOnly: Boolean = false,
        outdoorZoneOnly: Boolean = false,
        guestHouseOnly: Boolean = false,
        frontGardenOnly: Boolean = false,
        manorOnly: Boolean = false
    ): Boolean {
        if (floor !in 0 until ManorMap.FLOOR_COUNT || sx !in 0 until ManorMap.SUB_WIDTH || sz !in 0 until ManorMap.SUB_HEIGHT) {
            return false
        }
        if (ManorMap.isSubCellBlockedStatic(floor, sx, sz)) return false
        val tx = sx / ManorMap.SUB_GRID_SCALE
        val tz = sz / ManorMap.SUB_GRID_SCALE
        return isTilePassable(floor, tx, tz, doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly)
    }

    /**
     * Thin railing/divider colliders sit strictly on tile edges between two passable sub-cells
     * (whose centers are > 0.36m from the edge). Block stepping directly across those edges
     * so enemies always route around Staircase B railings and sealed Horse Stable stalls!
     */
    private fun crossesThinDivider(floor: Int, sx0: Int, sz0: Int, sx1: Int, sz1: Int): Boolean {
        if (sx0 == sx1) return false
        val minSx = minOf(sx0, sx1)
        val maxSx = maxOf(sx0, sx1)
        val tz0 = sz0 / ManorMap.SUB_GRID_SCALE
        val tz1 = sz1 / ManorMap.SUB_GRID_SCALE
        // Staircase B West railing (between tx=7 and tx=8, tz=4..6) & East railing (between tx=9 and tx=10, tz=4..6)
        if ((floor == ManorMap.FLOOR_MAIN || floor == ManorMap.FLOOR_KINGS) && (tz0 in 4..6 || tz1 in 4..6)) {
            if (minSx == 15 && maxSx == 16) return true
            if (minSx == 19 && maxSx == 20) return true
        }
        // Sealed Horse Stable Stall #2 (between tx=28 and tx=29, tz=8..9), Stall #5 (31<->32, 8..9), Stall #6 (31<->32, 11..13)
        if (floor == ManorMap.FLOOR_MAIN) {
            if ((tz0 in 8..9 || tz1 in 8..9) && ((minSx == 57 && maxSx == 58) || (minSx == 63 && maxSx == 64))) {
                return true
            }
            if ((tz0 in 11..13 || tz1 in 11..13) && (minSx == 63 && maxSx == 64)) {
                return true
            }
        }
        return false
    }

    private fun nearestPassableSubCell(
        floor: Int,
        sx: Int,
        sz: Int,
        worldX: Float,
        worldZ: Float,
        doors: List<DoorState>,
        puzzle: PuzzleProgress,
        canOpenUnlockedDoors: Boolean,
        mineZoneOnly: Boolean,
        cookZoneOnly: Boolean,
        outdoorZoneOnly: Boolean,
        guestHouseOnly: Boolean,
        frontGardenOnly: Boolean,
        manorOnly: Boolean
    ): Pair<Int, Int>? {
        if (isSubCellPassable(floor, sx, sz, doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly)) {
            return sx to sz
        }
        var bestX = -1
        var bestZ = -1
        var bestDistSq = Float.MAX_VALUE
        for (rad in 1..3) {
            for (dz in -rad..rad) {
                for (dx in -rad..rad) {
                    if (abs(dx) != rad && abs(dz) != rad) continue
                    val cx = sx + dx
                    val cz = sz + dz
                    if (!isSubCellPassable(floor, cx, cz, doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly, outdoorZoneOnly, guestHouseOnly, frontGardenOnly, manorOnly)) continue
                    val (wx, wz) = ManorMap.subCellCenter(cx, cz)
                    val dSq = (wx - worldX) * (wx - worldX) + (wz - worldZ) * (wz - worldZ)
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq
                        bestX = cx
                        bestZ = cz
                    }
                }
            }
            if (bestX >= 0) return bestX to bestZ
        }
        return null
    }

    private fun reconstruct(
        cameFrom: Map<Int, Int>,
        goalCode: Int,
        startCode: Int
    ): List<FloorWaypoint> {
        val result = ArrayList<FloorWaypoint>()
        var cur = goalCode
        var guard = 0
        while (cur != startCode && guard < 520) {
            result.add(unpack(cur))
            cur = cameFrom[cur] ?: break
            guard++
        }
        result.reverse()
        return result
    }
}
