package com.luokai.luoworldbox.core

import kotlin.math.abs

/** Small, deterministic terrain-shape functions shared by procedural world generation. */
object TerrainShapeSystems {
    fun continentOffset(sample: Float, amplitude: Float = 0.17f): Float =
        (sample.coerceIn(0f, 1f) - 0.5f) * amplitude.coerceAtLeast(0f)

    /** A narrow ridge signal that only raises already-elevated terrain. */
    fun ridgeContribution(sample: Float, elevation: Float, amplitude: Float = 0.085f): Float {
        val ridge = 1f - abs(sample.coerceIn(0f, 1f) * 2f - 1f)
        val t = ((elevation - 0.58f) / (0.84f - 0.58f)).coerceIn(0f, 1f)
        val highland = t * t * (3f - 2f * t)
        return ridge * ridge * highland * amplitude.coerceAtLeast(0f)
    }
}
