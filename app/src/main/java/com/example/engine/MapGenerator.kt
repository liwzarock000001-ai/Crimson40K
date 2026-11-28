package com.example.engine

import com.example.model.GridPos
import com.example.model.TerrainType
import kotlin.math.abs

object MapGenerator {
    const val GRID_W = 36
    const val GRID_H = 32

    fun generateSectorMap(seed: Long = System.currentTimeMillis()): Array<Array<TerrainType>> {
        val grid = Array(GRID_H) { Array(GRID_W) { TerrainType.OPEN } }

        fun setTile(x: Int, y: Int, t: TerrainType) {
            if (x in 0 until GRID_W && y in 0 until GRID_H) {
                grid[y][x] = t
            }
        }

        // 1. Central Objective Zone (center of 36x32 board, adjacent to central blast crater)
        listOf(
            GridPos(17, 14), GridPos(18, 14),
            GridPos(17, 15), GridPos(18, 15)
        ).forEach { setTile(it.x, it.y, TerrainType.OBJECTIVE) }

        // 2. Blast Craters (central crater + flanking shell craters — walkable cover)
        listOf(
            GridPos(16, 17), GridPos(17, 17), GridPos(18, 17),
            GridPos(16, 18), GridPos(17, 18), GridPos(18, 18),
            GridPos(6, 23), GridPos(7, 23),
            GridPos(12, 16), GridPos(12, 17),
            GridPos(26, 17), GridPos(27, 17),
            GridPos(20, 22), GridPos(21, 22)
        ).forEach { setTile(it.x, it.y, TerrainType.CRATER) }

        // 3. Top-Left Sector (leaves y=5..8 test/movement corridors clear)
        setTile(4, 4, TerrainType.PILLAR) // Glowing fire & smoke column
        setTile(6, 2, TerrainType.CRATE)
        setTile(7, 2, TerrainType.CRATE)
        listOf(
            GridPos(9, 2), GridPos(10, 2), GridPos(11, 2), GridPos(12, 2), GridPos(13, 2)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        listOf(
            GridPos(5, 9), GridPos(6, 9)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        listOf(
            GridPos(7, 10), GridPos(8, 10), GridPos(9, 10),
            GridPos(7, 11), GridPos(7, 12)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        setTile(10, 12, TerrainType.CRATE)
        setTile(11, 12, TerrainType.CRATE)
        setTile(4, 12, TerrainType.PILLAR) // Left-flank industrial fuel barrel cluster

        // 4. Mid-Left & Bottom-Left Sector (Yellow Reactor, Olive Containers, Ruined Walls)
        setTile(4, 15, TerrainType.PILLAR)
        setTile(4, 16, TerrainType.PILLAR)
        setTile(4, 17, TerrainType.PILLAR)

        listOf(
            GridPos(7, 16), GridPos(8, 16), GridPos(8, 17)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        setTile(6, 19, TerrainType.CRATE)
        setTile(7, 19, TerrainType.CRATE)

        // Olive-green armored containers
        setTile(4, 21, TerrainType.CONTAINER)
        setTile(5, 21, TerrainType.CONTAINER)
        setTile(4, 24, TerrainType.CONTAINER)
        setTile(4, 25, TerrainType.CONTAINER)
        setTile(4, 26, TerrainType.CONTAINER)
        setTile(6, 29, TerrainType.CONTAINER)
        setTile(7, 29, TerrainType.CONTAINER)
        setTile(8, 29, TerrainType.CONTAINER)

        // Lower-left angled Gothic wall, crates & bottom-left ruin corner
        listOf(
            GridPos(9, 22), GridPos(10, 23), GridPos(11, 24), GridPos(11, 25)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }
        setTile(11, 28, TerrainType.CRATE)
        setTile(12, 28, TerrainType.CRATE)
        listOf(
            GridPos(13, 26), GridPos(14, 26), GridPos(14, 27)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        // 5. Top-Center & Central Cathedral Ruins District
        setTile(16, 2, TerrainType.CRATE)
        setTile(17, 2, TerrainType.CRATE)
        listOf(
            GridPos(19, 3), GridPos(20, 3), GridPos(21, 3), GridPos(19, 4)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        listOf(
            GridPos(15, 7), GridPos(15, 8), GridPos(15, 9), GridPos(15, 10), GridPos(15, 11),
            GridPos(14, 11), GridPos(13, 11)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        listOf(GridPos(17, 7), GridPos(18, 7)).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }
        setTile(20, 8, TerrainType.PILLAR)

        listOf(
            GridPos(23, 8), GridPos(24, 8), GridPos(24, 9), GridPos(24, 10), GridPos(24, 11)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        listOf(GridPos(19, 12), GridPos(20, 12)).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        listOf(
            GridPos(22, 15), GridPos(22, 16), GridPos(22, 17), GridPos(22, 18),
            GridPos(23, 18), GridPos(24, 18)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        // 6. Bottom-Center Sector (Southern Ruins, Container, Crates, Barricades)
        listOf(
            GridPos(15, 22), GridPos(16, 22), GridPos(16, 23)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        setTile(21, 20, TerrainType.PILLAR)

        setTile(18, 25, TerrainType.CONTAINER)
        setTile(19, 25, TerrainType.CONTAINER)
        setTile(19, 26, TerrainType.CONTAINER)

        listOf(
            GridPos(17, 28), GridPos(18, 28), GridPos(19, 29), GridPos(20, 29)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        setTile(22, 23, TerrainType.CRATE)
        setTile(23, 23, TerrainType.CRATE)

        listOf(
            GridPos(22, 27), GridPos(23, 27), GridPos(23, 28), GridPos(24, 28)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        // 7. Top-Right & East Sector (Cargo Crates, Ruins, Reactors, Container, Fences, Smoke Wreckage)
        listOf(GridPos(25, 2), GridPos(26, 2)).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }
        setTile(27, 3, TerrainType.CRATE)
        setTile(28, 3, TerrainType.CRATE)
        setTile(29, 3, TerrainType.CRATE)
        setTile(30, 5, TerrainType.CRATE)
        setTile(31, 5, TerrainType.CRATE)
        setTile(31, 6, TerrainType.CRATE)

        listOf(
            GridPos(27, 7), GridPos(27, 8), GridPos(28, 8), GridPos(28, 9)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        setTile(31, 10, TerrainType.PILLAR)
        setTile(31, 11, TerrainType.PILLAR)

        setTile(27, 13, TerrainType.CONTAINER)
        setTile(28, 13, TerrainType.CONTAINER)

        listOf(
            GridPos(29, 15), GridPos(30, 15), GridPos(31, 15), GridPos(31, 16), GridPos(31, 17)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        listOf(
            GridPos(26, 21), GridPos(26, 22), GridPos(27, 22), GridPos(28, 21), GridPos(29, 21)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        listOf(
            GridPos(29, 25), GridPos(30, 25), GridPos(30, 26)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        setTile(27, 28, TerrainType.CONTAINER)
        setTile(28, 28, TerrainType.CONTAINER)
        setTile(29, 28, TerrainType.CONTAINER)
        setTile(31, 28, TerrainType.PILLAR) // Second burning wreckage smoke column in bottom-right

        @Suppress("UNUSED_VARIABLE")
        val unusedSeed = seed

        return grid
    }

    /**
     * All solid standing tabletop props ("Pop") cannot be walked through and block Line of Sight.
     */
    fun isProp(terrain: TerrainType): Boolean = when (terrain) {
        TerrainType.RUIN_WALL,
        TerrainType.PILLAR,
        TerrainType.BARRICADE,
        TerrainType.CONTAINER,
        TerrainType.CRATE -> true
        else -> false
    }

    fun isWalkable(terrain: TerrainType): Boolean = !isProp(terrain)

    fun blocksLos(terrain: TerrainType): Boolean = isProp(terrain)

    fun moveCost(terrain: TerrainType): Int = when (terrain) {
        TerrainType.CRATER -> 2
        else -> 1
    }

    /**
     * Deterministic organic brown cracked-earth / mud patches intersecting the urban concrete board,
     * modeled directly after the tabletop photo.
     */
    fun isDirtPatch(gx: Int, gy: Int): Boolean {
        val jitter = ((gx * 37 + gy * 73) and 3) == 0
        // Top-left scorched earth around burning wreckage
        if (gx in 2..7 && gy in 1..6 && (abs(gx - 4) + abs(gy - 4) <= 3 || jitter)) return true
        // Winding mud trail across bottom-left containers & angled wall
        if (gx in 2..14 && gy in 19..30) {
            val diag = abs((gy - 21) - (gx - 5))
            if (diag <= 2 || (gx <= 9 && gy >= 25)) return true
        }
        // Center earth surround around blast crater & central ruins
        if (gx in 13..23 && gy in 14..22) {
            val d = abs(gx - 17) + abs(gy - 18)
            if (d <= 4 || (gx in 14..16 && gy in 11..15)) return true
        }
        // Upper-right & right-mid dirt trails around ruins, cargo crates & southern wreck
        if (gx in 17..26 && gy in 4..12 && (abs(gx - 22) + abs(gy - 8) <= 3)) return true
        if (gx in 24..32 && gy in 14..29 && (abs(gx - 28) + abs(gy - 21) <= 4 || jitter)) return true
        return false
    }
}
