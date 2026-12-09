package com.example.engine

import com.example.model.GridPos
import com.example.model.TerrainType
import kotlin.math.abs

object MapGenerator {
    const val GRID_W = 72
    const val GRID_H = 64
    const val DEPLOY_COLS = 6

    fun generateSectorMap(seed: Long = System.currentTimeMillis()): Array<Array<TerrainType>> {
        val grid = Array(GRID_H) { Array(GRID_W) { TerrainType.OPEN } }

        fun setTile(x: Int, y: Int, t: TerrainType) {
            if (x in 0 until GRID_W && y in 0 until GRID_H) {
                grid[y][x] = t
            }
        }

        // 1. Central Objective Zone (center of 72x64 board, adjacent to central blast crater)
        listOf(
            GridPos(35, 31), GridPos(36, 31),
            GridPos(35, 32), GridPos(36, 32)
        ).forEach { setTile(it.x, it.y, TerrainType.OBJECTIVE) }

        // 2. Blast Craters (central crater + flanking shell craters — walkable cover)
        listOf(
            // Central crater south of objective
            GridPos(33, 35), GridPos(34, 35), GridPos(35, 35), GridPos(36, 35), GridPos(37, 35), GridPos(38, 35),
            GridPos(33, 36), GridPos(34, 36), GridPos(35, 36), GridPos(36, 36), GridPos(37, 36), GridPos(38, 36),
            GridPos(34, 37), GridPos(35, 37), GridPos(36, 37), GridPos(37, 37),
            // Northern cathedral crater
            GridPos(34, 10), GridPos(35, 10), GridPos(34, 11), GridPos(35, 11),
            // West-north & West-south craters
            GridPos(13, 12), GridPos(14, 12), GridPos(13, 13), GridPos(14, 13),
            GridPos(12, 46), GridPos(13, 46), GridPos(12, 47), GridPos(13, 47),
            GridPos(24, 33), GridPos(25, 33), GridPos(24, 34), GridPos(25, 34),
            // East-mid & South-center craters
            GridPos(52, 34), GridPos(53, 34), GridPos(54, 34), GridPos(52, 35), GridPos(53, 35),
            GridPos(40, 44), GridPos(41, 44), GridPos(42, 44), GridPos(40, 45), GridPos(41, 45)
        ).forEach { setTile(it.x, it.y, TerrainType.CRATER) }

        // 3. Top-Left Sector (x >= 8 so 6-tile West deploy 0..5 + buffer clear; y=5..8 movement corridor clear)
        setTile(8, 10, TerrainType.PILLAR) // Glowing fire & smoke column
        setTile(11, 3, TerrainType.CRATE)
        setTile(12, 3, TerrainType.CRATE)
        setTile(12, 4, TerrainType.CRATE)
        listOf(
            GridPos(16, 3), GridPos(17, 3), GridPos(18, 3), GridPos(19, 3), GridPos(20, 3),
            GridPos(21, 3), GridPos(22, 3)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        listOf(
            GridPos(10, 17), GridPos(11, 17), GridPos(12, 17)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        listOf(
            GridPos(14, 19), GridPos(15, 19), GridPos(16, 19), GridPos(17, 19), GridPos(18, 19),
            GridPos(14, 20), GridPos(14, 21), GridPos(14, 22), GridPos(14, 23)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        setTile(20, 23, TerrainType.CRATE)
        setTile(21, 23, TerrainType.CRATE)
        setTile(22, 15, TerrainType.CRATE)
        setTile(23, 15, TerrainType.CRATE)
        setTile(8, 24, TerrainType.PILLAR) // Left-flank industrial fuel barrel cluster

        // 4. Mid-Left & Bottom-Left Sector (Reactors, Olive Containers, Ruined Walls)
        setTile(8, 30, TerrainType.PILLAR)
        setTile(8, 32, TerrainType.PILLAR)
        setTile(8, 34, TerrainType.PILLAR)

        listOf(
            GridPos(14, 31), GridPos(15, 31), GridPos(16, 31),
            GridPos(16, 32), GridPos(16, 33), GridPos(16, 34)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        setTile(12, 38, TerrainType.CRATE)
        setTile(13, 38, TerrainType.CRATE)

        // Olive-green armored containers (all x >= 8, outside 0..5 deployment zone)
        setTile(8, 42, TerrainType.CONTAINER)
        setTile(9, 42, TerrainType.CONTAINER)
        setTile(10, 42, TerrainType.CONTAINER)
        setTile(8, 48, TerrainType.CONTAINER)
        setTile(8, 49, TerrainType.CONTAINER)
        setTile(8, 50, TerrainType.CONTAINER)
        setTile(8, 51, TerrainType.CONTAINER)
        setTile(12, 58, TerrainType.CONTAINER)
        setTile(13, 58, TerrainType.CONTAINER)
        setTile(14, 58, TerrainType.CONTAINER)
        setTile(15, 58, TerrainType.CONTAINER)

        // Lower-left angled Gothic wall, crates & bottom-left ruin corner
        listOf(
            GridPos(18, 43), GridPos(19, 44), GridPos(20, 45), GridPos(21, 46), GridPos(21, 47), GridPos(21, 48)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }
        setTile(22, 56, TerrainType.CRATE)
        setTile(23, 56, TerrainType.CRATE)
        listOf(
            GridPos(26, 51), GridPos(27, 51), GridPos(28, 51),
            GridPos(28, 52), GridPos(28, 53), GridPos(28, 54)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        // 5. Top-Center & Central Cathedral Ruins District
        setTile(31, 4, TerrainType.CRATE)
        setTile(32, 4, TerrainType.CRATE)
        listOf(
            GridPos(38, 6), GridPos(39, 6), GridPos(40, 6), GridPos(41, 6),
            GridPos(38, 7), GridPos(38, 8)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        listOf(
            GridPos(30, 14), GridPos(30, 15), GridPos(30, 16), GridPos(30, 17),
            GridPos(30, 18), GridPos(30, 19), GridPos(30, 20), GridPos(30, 21),
            GridPos(29, 21), GridPos(28, 21), GridPos(27, 21)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        listOf(
            GridPos(25, 13), GridPos(25, 14), GridPos(25, 15)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        listOf(
            GridPos(34, 14), GridPos(35, 14), GridPos(36, 14), GridPos(37, 14)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }
        setTile(40, 16, TerrainType.PILLAR)

        listOf(
            GridPos(46, 16), GridPos(47, 16), GridPos(48, 16),
            GridPos(48, 17), GridPos(48, 18), GridPos(48, 19), GridPos(48, 20), GridPos(48, 21)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        listOf(
            GridPos(38, 24), GridPos(39, 24), GridPos(40, 24), GridPos(41, 24)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        setTile(26, 27, TerrainType.CRATE)
        setTile(27, 27, TerrainType.CRATE)
        setTile(44, 10, TerrainType.CRATE)
        setTile(45, 10, TerrainType.CRATE)

        listOf(
            GridPos(27, 38), GridPos(28, 38), GridPos(29, 38)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        listOf(
            GridPos(44, 29), GridPos(44, 30), GridPos(44, 31), GridPos(44, 32), GridPos(44, 33), GridPos(44, 34), GridPos(44, 35),
            GridPos(45, 35), GridPos(46, 35), GridPos(47, 35), GridPos(48, 35)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        listOf(
            GridPos(45, 42), GridPos(46, 42)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        // 6. Bottom-Center Sector (Southern Ruins, Container, Crates, Barricades)
        listOf(
            GridPos(30, 44), GridPos(31, 44), GridPos(32, 44), GridPos(32, 45), GridPos(32, 46)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        setTile(42, 40, TerrainType.PILLAR)

        setTile(36, 50, TerrainType.CONTAINER)
        setTile(37, 50, TerrainType.CONTAINER)
        setTile(38, 50, TerrainType.CONTAINER)
        setTile(38, 51, TerrainType.CONTAINER)

        listOf(
            GridPos(34, 56), GridPos(35, 56), GridPos(36, 57), GridPos(37, 57), GridPos(38, 57)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        setTile(44, 46, TerrainType.CRATE)
        setTile(45, 46, TerrainType.CRATE)

        listOf(
            GridPos(44, 54), GridPos(45, 54), GridPos(46, 54),
            GridPos(46, 55), GridPos(47, 55), GridPos(48, 55)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        // 7. Top-Right & East Sector (all x <= 63 so 6-tile East deploy 66..71 + buffer clear)
        listOf(
            GridPos(50, 4), GridPos(51, 4), GridPos(52, 4), GridPos(53, 4)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }
        setTile(54, 6, TerrainType.CRATE)
        setTile(55, 6, TerrainType.CRATE)
        setTile(56, 6, TerrainType.CRATE)
        setTile(60, 10, TerrainType.CRATE)
        setTile(61, 10, TerrainType.CRATE)
        setTile(62, 10, TerrainType.CRATE)
        setTile(62, 11, TerrainType.CRATE)

        listOf(
            GridPos(54, 14), GridPos(54, 15), GridPos(55, 15), GridPos(56, 15), GridPos(56, 16), GridPos(56, 17)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        setTile(62, 20, TerrainType.PILLAR)
        setTile(62, 22, TerrainType.PILLAR)

        setTile(54, 26, TerrainType.CONTAINER)
        setTile(55, 26, TerrainType.CONTAINER)
        setTile(56, 26, TerrainType.CONTAINER)

        listOf(
            GridPos(58, 30), GridPos(59, 30), GridPos(60, 30), GridPos(61, 30), GridPos(62, 30),
            GridPos(62, 31), GridPos(62, 32), GridPos(62, 33), GridPos(62, 34)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        listOf(
            GridPos(52, 42), GridPos(53, 42), GridPos(54, 42), GridPos(55, 41), GridPos(56, 41), GridPos(57, 41)
        ).forEach { setTile(it.x, it.y, TerrainType.BARRICADE) }

        listOf(
            GridPos(58, 50), GridPos(59, 50), GridPos(60, 50), GridPos(60, 51), GridPos(60, 52)
        ).forEach { setTile(it.x, it.y, TerrainType.RUIN_WALL) }

        setTile(54, 56, TerrainType.CONTAINER)
        setTile(55, 56, TerrainType.CONTAINER)
        setTile(56, 56, TerrainType.CONTAINER)
        setTile(57, 56, TerrainType.CONTAINER)
        setTile(62, 56, TerrainType.PILLAR) // Second burning wreckage smoke column in bottom-right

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
     * scaled proportionally across the 72x64 tabletop.
     */
    fun isDirtPatch(gx: Int, gy: Int): Boolean {
        val sx = gx / 2
        val sy = gy / 2
        val jitter = ((gx * 37 + gy * 73) and 3) == 0
        // Top-left scorched earth around burning wreckage
        if (sx in 2..7 && sy in 1..6 && (abs(sx - 4) + abs(sy - 4) <= 3 || jitter)) return true
        // Winding mud trail across bottom-left containers & angled wall
        if (sx in 2..14 && sy in 19..30) {
            val diag = abs((sy - 21) - (sx - 5))
            if (diag <= 2 || (sx <= 9 && sy >= 25)) return true
        }
        // Center earth surround around blast crater & central ruins
        if (sx in 13..23 && sy in 14..22) {
            val d = abs(sx - 17) + abs(sy - 18)
            if (d <= 4 || (sx in 14..16 && sy in 11..15)) return true
        }
        // Upper-right & right-mid dirt trails around ruins, cargo crates & southern wreck
        if (sx in 17..26 && sy in 4..12 && (abs(sx - 22) + abs(sy - 8) <= 3)) return true
        if (sx in 24..32 && sy in 14..29 && (abs(sx - 28) + abs(sy - 21) <= 4 || jitter)) return true
        return false
    }
}
