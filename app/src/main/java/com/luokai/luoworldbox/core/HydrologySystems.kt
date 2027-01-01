package com.luokai.luoworldbox.core

import kotlin.math.sqrt

/**
 * Small, allocation-free helpers for local surface-water routing.
 *
 * A neighborhood is a row-major 3x3 elevation window. Index 4 is the centre;
 * the returned downstream index is the selected neighbor's 0..8 index.
 * A negative result means the cell is a local sink or perfectly level.
 */
object HydrologySystems {
    /** One terrain-height scale shared by river generation and live surface-water routing. */
    fun terrainElevation(tile: Int): Int = when (tile) {
        Tile.DEEP -> -3
        Tile.SHALLOW -> -2
        Tile.SAND, Tile.SWAMP -> 0
        Tile.SOIL, Tile.GRASS, Tile.FOREST, Tile.FIELD, Tile.SAVANNA,
        Tile.JUNGLE, Tile.MAPLE, Tile.BIRCH, Tile.FLOWER, Tile.CLOVER -> 1
        Tile.HILLS, Tile.ROCKLANDS -> 2
        Tile.MOUNTAIN, Tile.SNOW, Tile.PERMAFROST -> 3
        Tile.LAVA, Tile.INFERNAL -> 2
        else -> 1
    }

    fun downstreamIndex(elevations: IntArray): Int {
        if (elevations.size != 9) return -1
        val center = elevations[4]
        var bestIndex = -1
        var bestGradient = 0f
        for (index in 0 until 9) {
            if (index == 4) continue
            val drop = center - elevations[index]
            if (drop <= 0) continue
            val dx = index % 3 - 1
            val dy = index / 3 - 1
            val distance = if (dx != 0 && dy != 0) 1.41421356f else 1f
            val gradient = drop / distance
            if (gradient > bestGradient) {
                bestGradient = gradient
                bestIndex = index
            }
        }
        return bestIndex
    }

    /** Maximum normalized downhill gradient, bounded for stable erosion calculations. */
    fun steepestSlope(elevations: IntArray): Float {
        if (elevations.size != 9) return 0f
        val center = elevations[4]
        var steepest = 0f
        for (index in 0 until 9) {
            if (index == 4) continue
            val drop = center - elevations[index]
            if (drop <= 0) continue
            val dx = index % 3 - 1
            val dy = index / 3 - 1
            val distance = if (dx != 0 && dy != 0) 1.41421356f else 1f
            steepest = maxOf(steepest, drop / distance / 6f)
        }
        return steepest.coerceIn(0f, 1f)
    }
}
