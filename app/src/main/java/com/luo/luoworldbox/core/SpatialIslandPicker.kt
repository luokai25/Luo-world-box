package com.luo.luoworldbox.core

import kotlin.math.max
import kotlin.math.sin

data class SpatialIslandHit(
    val island: SpatialIslandInput,
    val normalizedDistance: Float
)

/** Screen-space picking for floating-island tops, including their animated altitude. */
object SpatialIslandPicker {
    fun pick(
        islands: List<SpatialIslandInput>,
        camera: Camera3DState,
        viewportWidth: Float,
        viewportHeight: Float,
        screenX: Float,
        screenY: Float,
        timeSeconds: Double
    ): SpatialIslandHit? {
        if (islands.isEmpty()) return null
        val transform = SpatialWorldTransform(camera, viewportWidth, viewportHeight)
        return islands.mapNotNull { island ->
            val altitude = island.altitude +
                (sin(timeSeconds * 0.55 + island.id * 1.7) * 0.22).toFloat()
            val center = transform.project(island.centerX, island.centerY, altitude)

            // Match SpatialFloatingIslandMesh's elliptical top footprint (Y radius = 0.78X).
            // Project its actual world axes so the hit region rotates with camera yaw/pitch.
            val hitRadius = max(island.radius, 12f / camera.zoom.coerceAtLeast(0.01f)) * 1.08f
            val axisX = transform.project(island.centerX + hitRadius, island.centerY, altitude)
            val axisY = transform.project(island.centerX, island.centerY + hitRadius * 0.78f, altitude)
            val ux = axisX.x - center.x
            val uy = axisX.y - center.y
            val vx = axisY.x - center.x
            val vy = axisY.y - center.y
            val determinant = ux * vy - uy * vx
            if (kotlin.math.abs(determinant) < 0.0001f) return@mapNotNull null
            val dx = screenX - center.x
            val dy = screenY - center.y
            val localX = (dx * vy - dy * vx) / determinant
            val localY = (ux * dy - uy * dx) / determinant
            val distance = localX * localX + localY * localY
            if (distance <= 1f) SpatialIslandHit(island, distance) else null
        }.minByOrNull { it.normalizedDistance }
    }
}
