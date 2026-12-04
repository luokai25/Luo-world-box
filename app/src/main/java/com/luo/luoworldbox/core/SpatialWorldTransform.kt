package com.luo.luoworldbox.core

import kotlin.math.floor

/** Integer tile selected by projecting a screen-space point onto the ground plane. */
data class SpatialTileHit(val x: Int, val y: Int)

/** Shared coordinate bridge for spatial rendering and input. */
class SpatialWorldTransform(
    val camera: Camera3DState,
    val viewportWidth: Float,
    val viewportHeight: Float
) {
    init { require(viewportWidth > 0f && viewportHeight > 0f) }

    fun project(worldX: Float, worldY: Float, elevation: Float = 0f): Camera3DPoint =
        camera.project(worldX, worldY, elevation, viewportWidth, viewportHeight)

    fun unprojectGround(screenX: Float, screenY: Float): Camera3DGroundPoint =
        camera.unprojectGround(screenX, screenY, viewportWidth, viewportHeight)

    fun tileAtScreen(screenX: Float, screenY: Float): SpatialTileHit {
        val point = unprojectGround(screenX, screenY)
        return SpatialTileHit(floor(point.x).toInt(), floor(point.y).toInt())
    }

    fun tileCorners(tileX: Int, tileY: Int, elevation: Float = 0f): List<Camera3DPoint> =
        listOf(
            project(tileX.toFloat(), tileY.toFloat(), elevation),
            project(tileX + 1f, tileY.toFloat(), elevation),
            project(tileX + 1f, tileY + 1f, elevation),
            project(tileX.toFloat(), tileY + 1f, elevation)
        )
}
