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
