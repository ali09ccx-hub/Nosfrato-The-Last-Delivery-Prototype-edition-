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
        (floor shl 12) or (z shl 6) or x

    private fun unpack(code: Int): FloorWaypoint =
        FloorWaypoint(
            floor = (code ushr 12) and 0x7,
            tx = code and 0x3F,
            tz = (code ushr 6) and 0x3F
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
        maxVisited: Int = 520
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
                if (!isTilePassable(cur.floor, nx, nz, doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly)) continue
                if (d[0] != 0 && d[1] != 0) {
                    if (!isTilePassable(cur.floor, cur.x + d[0], cur.z, doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly) ||
                        !isTilePassable(cur.floor, cur.x, cur.z + d[1], doors, puzzle, canOpenUnlockedDoors, mineZoneOnly, cookZoneOnly)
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
        if (cur.x !in 14..15) return
        val portalTarget: FloorWaypoint? = when {
            // Staircase A: Floor 0 top (14..15, 13) -> Floor 1 North Promenade (14..15, 12)
            cur.floor == 0 && cur.z == 13 -> FloorWaypoint(1, cur.x, 12)
            // Staircase A: Floor 1 bottom (14..15, 15) -> Floor 0 South Hall (14..15, 16)
            cur.floor == 1 && cur.z == 15 -> FloorWaypoint(0, cur.x, 16)
            // Staircase B: Floor 1 top (14..15, 20) -> Floor 2 South Landing (14..15, 21)
            cur.floor == 1 && cur.z == 20 -> FloorWaypoint(2, cur.x, 21)
            // Staircase B: Floor 2 bottom (14..15, 18) -> Floor 1 South Promenade (14..15, 17)
            cur.floor == 2 && cur.z == 18 -> FloorWaypoint(1, cur.x, 17)
            else -> null
        }
        if (portalTarget != null) {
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
        cookZoneOnly: Boolean = false
    ): Boolean {
        if (floor !in 0 until ManorMap.FLOOR_COUNT || tx !in 0 until ManorMap.MAP_WIDTH || tz !in 0 until ManorMap.MAP_HEIGHT) {
            return false
        }
        if (mineZoneOnly && (floor != 0 || tx !in 1..10 || tz !in 1..7)) return false
        if (cookZoneOnly && !ManorMap.isInCookZone(floor, tx, tz)) return false
        val ch = ManorMap.tileAt(floor, tx, tz)
        if (ManorMap.isSolidStaticTile(ch)) return false
        if (ch == 'W' && !puzzle.mineWallBreached) return false
        if (floor == 0 && !puzzle.minecartMoved && tx == ManorMap.MINECART_TILE.first && tz == ManorMap.MINECART_TILE.second) {
            return false
        }
        if (ch == 'D' || ch == 'G') {
            val door = doors.firstOrNull { it.floor == floor && it.gridX == tx && it.gridZ == tz } ?: return false
            if (door.isOpen || door.openProgress >= 0.65f) return true
            if (door.isLocked || door.isMetalBarred || door.isMountainGate) return false
            return canOpenUnlockedDoors
        }
        return true
    }

    private fun reconstruct(
        cameFrom: Map<Int, Int>,
        goalCode: Int,
        startCode: Int
    ): List<FloorWaypoint> {
        val result = ArrayList<FloorWaypoint>()
        var cur = goalCode
        var guard = 0
        while (cur != startCode && guard < 180) {
            result.add(unpack(cur))
            cur = cameFrom[cur] ?: break
            guard++
        }
        result.reverse()
        return result
    }
}
