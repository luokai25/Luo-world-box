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
            val radiusX = max(12f, island.radius * camera.zoom)
            val radiusY = radiusX * 0.78f
            val dx = (screenX - center.x) / radiusX
            val dy = (screenY - center.y) / radiusY
            val distance = dx * dx + dy * dy
            if (distance <= 1f) SpatialIslandHit(island, distance) else null
        }.minByOrNull { it.normalizedDistance }
    }
}
