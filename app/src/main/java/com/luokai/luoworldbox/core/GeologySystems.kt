package com.luokai.luoworldbox.core

import kotlin.math.sqrt

enum class PlateBoundary { NONE, CONVERGENT, DIVERGENT, TRANSFORM }

data class TectonicSample(
    val primaryPlate: Int,
    val secondaryPlate: Int,
    val boundary: PlateBoundary,
    val stress: Float,
    val uplift: Float
)

/**
 * Lightweight, seed-stable tectonic plate field.
 *
 * Nine irregular plates are generated from the world seed. Sampling is pure and does not
 * allocate map-sized arrays, so it is safe for large worlds and can be recomputed after load.
 */
object GeologySystems {
    private const val PLATES_PER_AXIS = 3

    fun sampleAt(seed: Long, width: Int, height: Int, x: Int, y: Int): TectonicSample {
        if (width <= 0 || height <= 0 || x !in 0 until width || y !in 0 until height) {
            return TectonicSample(-1, -1, PlateBoundary.NONE, 0f, 0f)
        }

        val nx = if (width <= 1) 0.5f else x.toFloat() / (width - 1)
        val ny = if (height <= 1) 0.5f else y.toFloat() / (height - 1)
        var firstId = -1
        var secondId = -1
        var first = Float.MAX_VALUE
        var second = Float.MAX_VALUE

        for (py in 0 until PLATES_PER_AXIS) {
            for (px in 0 until PLATES_PER_AXIS) {
                val id = py * PLATES_PER_AXIS + px
                val cx = (px + 0.5f + jitter(seed, id * 2) * 0.42f) / PLATES_PER_AXIS
                val cy = (py + 0.5f + jitter(seed, id * 2 + 1) * 0.42f) / PLATES_PER_AXIS
                val dx = nx - cx
                val dy = ny - cy
                val distanceSquared = dx * dx + dy * dy
                if (distanceSquared < first) {
                    second = first
                    secondId = firstId
                    first = distanceSquared
                    firstId = id
                } else if (distanceSquared < second) {
                    second = distanceSquared
                    secondId = id
                }
            }
        }

        // Only the two nearest plate centres need square roots; avoid nine sqrt calls per sample.
        val gap = (sqrt(second) - sqrt(first)).coerceAtLeast(0f)
        val stress = (1f - gap / 0.19f).coerceIn(0f, 1f)
        if (stress < 0.02f || secondId < 0) {
            return TectonicSample(firstId, secondId, PlateBoundary.NONE, stress, 0f)
        }

        val pair = minOf(firstId, secondId) * 31 + maxOf(firstId, secondId)
        val boundary = when ((positiveHash(seed, pair) % 3).toInt()) {
            0 -> PlateBoundary.CONVERGENT
            1 -> PlateBoundary.DIVERGENT
            else -> PlateBoundary.TRANSFORM
        }
        val uplift = if (boundary == PlateBoundary.CONVERGENT) stress else 0f
        return TectonicSample(firstId, secondId, boundary, stress, uplift)
    }

    /** Probability pressure used by the slow simulation tick, not a per-frame random roll. */
    fun earthquakePotential(sample: TectonicSample): Float {
        if (sample.boundary == PlateBoundary.NONE) return 0f
        return ((sample.stress - 0.68f) / 0.32f).coerceIn(0f, 1f)
    }

    /** Magma pathways favor convergent subduction belts, with weaker rifting volcanism. */
    fun volcanicPotential(sample: TectonicSample): Float {
        val boundaryFactor = when (sample.boundary) {
            PlateBoundary.CONVERGENT -> 1f
            PlateBoundary.DIVERGENT -> 0.42f
            PlateBoundary.TRANSFORM, PlateBoundary.NONE -> 0f
        }
        return (sample.stress * boundaryFactor).coerceIn(0f, 1f)
    }

    /** Tectonic faults concentrate ore; convergent belts are strongest mineral provinces. */
    fun mineralRichnessMultiplier(sample: TectonicSample): Float {
        val boundaryBonus = when (sample.boundary) {
            PlateBoundary.CONVERGENT -> 0.35f
            PlateBoundary.DIVERGENT -> 0.18f
            PlateBoundary.TRANSFORM -> 0.12f
            PlateBoundary.NONE -> 0f
        }
        return (1f + sample.stress * boundaryBonus).coerceIn(1f, 1.35f)
    }

    /**
     * Estimates surface runoff from nearby water and downhill relief.
     * lowerNeighbors is the number of adjacent cells with lower elevation.
     * This is a slow-tick landscape model, not a per-frame fluid solver.
     */
    fun runoffPressure(
        tile: Int,
        adjacentWaterTiles: Int,
        lowerNeighbors: Int,
        precipitation: Float = 0f,
        snowmelt: Float = 0f,
        downhillSlope: Float = 0f
    ): Float {
        val base = erosionPressure(tile, adjacentWaterTiles)
        val neighborCountSlope = lowerNeighbors.coerceIn(0, 8) / 8f
        val slope = maxOf(neighborCountSlope, downhillSlope.coerceIn(0f, 1f))
        val materialFactor = when (tile) {
            Tile.MOUNTAIN -> 0.85f
            Tile.HILLS -> 0.72f
            Tile.SOIL -> 0.48f
            Tile.SAND -> 0.22f
            else -> 0f
        }
        val waterInput = (precipitation.coerceIn(0f, 1f) +
            snowmelt.coerceIn(0f, 1f) * 0.7f).coerceIn(0f, 1f)
        val rainRunoff = waterInput * slope * materialFactor
        return (base + slope * materialFactor * (0.35f + base * 0.65f) +
            rainRunoff * (0.45f + base * 0.55f)).coerceIn(0f, 1f)
    }

    /**
     * Long-term terrain change. Returns the original tile when no geological transition occurs.
     * The caller supplies a deterministic simulation roll so save/replay behavior stays stable.
     */
    fun evolveTerrain(tile: Int, sample: TectonicSample, erosionPressure: Float, roll: Float): Int {
        val chance = roll.coerceIn(0f, 1f)
        val erosion = erosionPressure.coerceIn(0f, 1f)
        if (sample.uplift >= 0.82f) {
            if ((tile == Tile.GRASS || tile == Tile.SOIL || tile == Tile.SAND) &&
                chance < sample.uplift * 0.018f) return Tile.HILLS
            if (tile == Tile.HILLS && sample.uplift >= 0.92f &&
                chance < sample.uplift * 0.006f) return Tile.MOUNTAIN
        }
        if (erosion > 0f) {
            if (tile == Tile.MOUNTAIN && chance < erosion * 0.012f) return Tile.HILLS
            if (tile == Tile.HILLS && chance < erosion * 0.02f) return Tile.SOIL
            if (tile == Tile.SOIL && erosion >= 0.7f && chance < erosion * 0.008f) return Tile.SAND
        }
        return tile
    }

    /** Slope and nearby water increase erosion; flat fertile ground changes very slowly. */
    fun erosionPressure(tile: Int, adjacentWaterTiles: Int): Float {
        val water = adjacentWaterTiles.coerceIn(0, 8) / 8f
        val base = when (tile) {
            Tile.MOUNTAIN -> 0.34f
            Tile.HILLS -> 0.24f
            Tile.SOIL -> 0.06f
            else -> 0f
        }
        return (base + water * if (tile == Tile.MOUNTAIN || tile == Tile.HILLS) 0.5f else 0.18f)
            .coerceIn(0f, 1f)
    }

    private fun jitter(seed: Long, index: Int): Float {
        val value = positiveHash(seed, index)
        return ((value ushr 8) and 0xFFFF).toFloat() / 32767.5f - 1f
    }

    private fun positiveHash(seed: Long, value: Int): Long {
        var z = seed + value.toLong() * -7046029254386353131L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return (z xor (z ushr 31)) and Long.MAX_VALUE
    }
}
