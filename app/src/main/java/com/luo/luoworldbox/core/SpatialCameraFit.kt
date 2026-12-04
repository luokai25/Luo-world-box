package com.luo.luoworldbox.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Calculates a camera zoom that contains the complete projected world bounds. */
object SpatialCameraFit {
    fun zoomForWorld(
        worldWidth: Int,
        worldHeight: Int,
        yawDegrees: Float,
        pitchDegrees: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        paddingPx: Float = 16f,
        elevationRange: Float = 4.5f
    ): Float {
        require(worldWidth > 0 && worldHeight > 0)
        require(viewportWidth > 0f && viewportHeight > 0f)
        val yaw = Math.toRadians(yawDegrees.toDouble())
        val pitch = Math.toRadians(
            pitchDegrees.coerceIn(Camera3DState.MIN_PITCH, Camera3DState.MAX_PITCH).toDouble()
        )
        val width = worldWidth.toFloat()
        val height = worldHeight.toFloat()
        val projectedWidth = abs(cos(yaw)).toFloat() * width +
            abs(sin(yaw)).toFloat() * height
        val projectedGroundHeight = abs(sin(yaw)).toFloat() * width +
            abs(cos(yaw)).toFloat() * height
        val projectedHeight = projectedGroundHeight * sin(pitch).toFloat() +
            elevationRange.coerceAtLeast(0f) * cos(pitch).toFloat()
        val availableWidth = (viewportWidth - paddingPx.coerceAtLeast(0f) * 2f).coerceAtLeast(1f)
        val availableHeight = (viewportHeight - paddingPx.coerceAtLeast(0f) * 2f).coerceAtLeast(1f)
        return min(
            availableWidth / projectedWidth.coerceAtLeast(0.001f),
            availableHeight / projectedHeight.coerceAtLeast(0.001f)
        ).coerceIn(Camera3DState.MIN_ZOOM, Camera3DState.MAX_ZOOM)
    }
}
