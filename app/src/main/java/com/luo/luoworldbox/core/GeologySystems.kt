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
