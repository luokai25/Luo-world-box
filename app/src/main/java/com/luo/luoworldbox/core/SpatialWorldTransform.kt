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

    /**
     * Affine map for legacy screen-space overlays, so existing world layers
     * land on exactly the same projected ground coordinates as the new mesh.
     */
    fun overlayTransform(): SpatialOverlayTransform {
        val yaw = Math.toRadians(camera.yawDegrees.toDouble())
        val pitch = Math.toRadians(camera.pitchDegrees.toDouble())
        val c = kotlin.math.cos(yaw).toFloat()
        val s = kotlin.math.sin(yaw).toFloat()
        val p = kotlin.math.sin(pitch).toFloat()
        val cx = viewportWidth * 0.5f
        val cy = viewportHeight * 0.5f
        return SpatialOverlayTransform(
            scaleX = c,
            skewX = -s,
            translateX = cx - c * cx + s * cy,
            skewY = s * p,
            scaleY = c * p,
            translateY = cy - s * p * cx - c * p * cy
        )
    }
}

data class SpatialOverlayTransform(
    val scaleX: Float,
    val skewX: Float,
    val translateX: Float,
    val skewY: Float,
    val scaleY: Float,
    val translateY: Float
) {
    fun project(screenX: Float, screenY: Float): Camera3DPoint = Camera3DPoint(
        scaleX * screenX + skewX * screenY + translateX,
        skewY * screenX + scaleY * screenY + translateY
    )
}
