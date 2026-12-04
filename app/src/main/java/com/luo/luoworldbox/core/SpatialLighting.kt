package com.luo.luoworldbox.core

import kotlin.math.PI
import kotlin.math.cos

/** Lightweight deterministic daylight model for spatial terrain and island shading. */
data class SpatialLightingState(
    val daylight: Float,
    val sunAngleRadians: Float
) {
    val terrainTopIntensity: Float
        get() = 0.55f + daylight * 0.45f
    val islandTopIntensity: Float
        get() = 0.62f + daylight * 0.38f
    val islandSideIntensity: Float
        get() = 0.35f + daylight * 0.18f
    val islandUndersideIntensity: Float
        get() = 0.30f + daylight * 0.10f

    fun cliffIntensity(direction: SpatialTerrainFace.Direction?): Float {
        if (direction == null) return terrainTopIntensity
        val normal = when (direction) {
            SpatialTerrainFace.Direction.NORTH -> -PI.toFloat() * 0.5f
            SpatialTerrainFace.Direction.EAST -> 0f
            SpatialTerrainFace.Direction.SOUTH -> PI.toFloat() * 0.5f
            SpatialTerrainFace.Direction.WEST -> PI.toFloat()
        }
        val diffuse = cos(sunAngleRadians - normal).coerceAtLeast(0f)
        return (0.28f + daylight * 0.18f + diffuse * (0.18f + daylight * 0.30f))
            .coerceIn(0.24f, 0.86f)
    }
}

object SpatialLighting {
    fun sample(timeSeconds: Double, nightLevel: Float): SpatialLightingState {
        val daylight = (1f - nightLevel).coerceIn(0f, 1f)
        val sunAngle = ((timeSeconds * 0.035) % (2.0 * PI)).toFloat()
        return SpatialLightingState(daylight, sunAngle)
    }
}
