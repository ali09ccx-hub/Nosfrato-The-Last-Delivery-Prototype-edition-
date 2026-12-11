package com.example.game.ai

import com.example.game.model.DoorState
import com.example.game.world.ManorMap
import java.util.ArrayDeque

/**
 * Fast 2D grid BFS pathfinder so Nosferatu & Old Servant navigate corridors,
 * corners, and unlocked doorways smoothly without getting stuck on walls.
 */
object GridPathfinder {

    fun nextWaypointToward(
        fromX: Float,
        fromZ: Float,
        toX: Float,
        toZ: Float,
        doors: List<DoorState>,
        canOpenUnlockedDoors: Boolean
    ): Pair<Float, Float> {
        val (sx, sz) = ManorMap.worldToTile(fromX, fromZ)
        val (gx, gz) = ManorMap.worldToTile(toX, toZ)

        if (sx == gx && sz == gz) return toX to toZ

        val w = ManorMap.MAP_WIDTH
        val h = ManorMap.MAP_HEIGHT
        val visited = BooleanArray(w * h)
        val parent = IntArray(w * h) { -1 }
        val queue = ArrayDeque<Int>(128)

        val startIdx = sz * w + sx
        val goalIdx = gz * w + gx
        visited[startIdx] = true
        queue.add(startIdx)

        val dirs = intArrayOf(1, 0, -1, 0, 0, 1, 0, -1)
        var found = false

        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == goalIdx) {
                found = true
                break
            }
            val cx = cur % w
            val cz = cur / w

            for (i in 0 until 4) {
                val nx = cx + dirs[i * 2]
                val nz = cz + dirs[i * 2 + 1]
                if (nx !in 0 until w || nz !in 0 until h) continue
                val nIdx = nz * w + nx
                if (visited[nIdx]) continue

                if (isTilePassableForAi(nx, nz, doors, canOpenUnlockedDoors)) {
                    visited[nIdx] = true
                    parent[nIdx] = cur
                    queue.add(nIdx)
                }
            }
        }

        if (!found) return toX to toZ

        // Backtrack from goal to find the immediate next tile after startIdx
        var step = goalIdx
        while (parent[step] != -1 && parent[step] != startIdx) {
            step = parent[step]
        }
        val nextTx = step % w
        val nextTz = step / w
        return ManorMap.tileCenter(nextTx, nextTz)
    }

    private fun isTilePassableForAi(
        tx: Int,
        tz: Int,
        doors: List<DoorState>,
        canOpenUnlockedDoors: Boolean
    ): Boolean {
        val ch = ManorMap.tileAt(tx, tz)
        if (ManorMap.isSolidStaticTile(ch)) return false
        if (ch == 'D' || ch == 'G') {
            val door = doors.firstOrNull { it.gridX == tx && it.gridZ == tz } ?: return false
            if (door.isOpen || door.openProgress > 0.72f) return true
            return canOpenUnlockedDoors && !door.isLocked && !door.isEscapeGate
        }
        return true
    }
}
