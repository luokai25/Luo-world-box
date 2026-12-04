package com.luo.luoworldbox.core

/**
 * One coordinate contract shared by world rendering and touch interaction.
 *
 * The legacy factory preserves the existing top-down camera exactly. The
 * spatial factory delegates to the free-orbit camera without changing callers'
 * screen-to-world API.
 */
class WorldViewTransform private constructor(
    private val legacyCenterX: Float,
    private val legacyCenterY: Float,
    private val legacyZoom: Float,
    private val viewportWidth: Float,
    private val viewportHeight: Float,
    private val spatial: SpatialWorldTransform?
) {
    fun project(worldX: Float, worldY: Float, elevation: Float = 0f): Camera3DPoint {
        val active = spatial
        return if (active != null) active.project(worldX, worldY, elevation)
        else Camera3DPoint(
            viewportWidth * 0.5f + (worldX - legacyCenterX) * legacyZoom,
            viewportHeight * 0.5f + (worldY - legacyCenterY) * legacyZoom
        )
    }

    fun unprojectGround(screenX: Float, screenY: Float): Camera3DGroundPoint {
        val active = spatial
        return if (active != null) active.unprojectGround(screenX, screenY)
        else Camera3DGroundPoint(
            legacyCenterX + (screenX - viewportWidth * 0.5f) / legacyZoom,
            legacyCenterY + (screenY - viewportHeight * 0.5f) / legacyZoom
        )
    }

    fun tileAtScreen(screenX: Float, screenY: Float): SpatialTileHit {
        val point = unprojectGround(screenX, screenY)
        return SpatialTileHit(kotlin.math.floor(point.x).toInt(), kotlin.math.floor(point.y).toInt())
    }

    companion object {
        fun legacy(
            centerX: Float, centerY: Float, zoom: Float,
            viewportWidth: Float, viewportHeight: Float
        ): WorldViewTransform {
            require(zoom > 0f)
            require(viewportWidth > 0f && viewportHeight > 0f)
            return WorldViewTransform(
                centerX, centerY, zoom, viewportWidth, viewportHeight, null
            )
        }

        fun spatial(
            camera: Camera3DState,
            viewportWidth: Float,
            viewportHeight: Float
        ): WorldViewTransform {
            val transform = SpatialWorldTransform(camera, viewportWidth, viewportHeight)
            return WorldViewTransform(
                camera.centerX, camera.centerY, camera.zoom,
                viewportWidth, viewportHeight, transform
            )
        }
    }
}
