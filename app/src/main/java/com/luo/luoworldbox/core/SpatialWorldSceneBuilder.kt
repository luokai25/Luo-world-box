package com.luo.luoworldbox.core

/** Minimal immutable island input copied from the world's existing SkyIsland model. */
data class SpatialIslandInput(
    val id: Int,
    val centerX: Float,
    val centerY: Float,
    val radius: Float,
    val altitude: Float
)

data class SpatialIslandSceneObject(
    val id: Int,
    val geometry: SpatialFloatingIslandGeometry
)

data class SpatialWorldScene(
    val terrain: SpatialTerrainFrame,
    val islands: List<SpatialIslandSceneObject>
)

/**
 * Builds one coherent spatial scene from existing world terrain and island data.
 * All geometry shares one camera transform and remains render-only.
 */
object SpatialWorldSceneBuilder {
    fun build(
        worldWidth: Int,
        worldHeight: Int,
        worldSeed: Long,
        camera: Camera3DState,
        viewportWidth: Float,
        viewportHeight: Float,
        timeSeconds: Double,
        islands: List<SpatialIslandInput>,
        cachedTerrain: SpatialTerrainFrame? = null,
        rebuildTerrain: Boolean = true,
        tileAt: (Int, Int) -> Int
    ): SpatialWorldScene {
        val terrain = if (!rebuildTerrain && cachedTerrain != null) cachedTerrain else
            SpatialTerrainViewport.build(
                worldWidth, worldHeight, camera, worldSeed,
                viewportWidth, viewportHeight, tileAt = tileAt
            )
        val transform = SpatialWorldTransform(camera, viewportWidth, viewportHeight)
        val islandGeometry = islands.map { island ->
            val animatedAltitude = island.altitude +
                (kotlin.math.sin(timeSeconds * 0.55 + island.id * 1.7) * 0.22).toFloat()
            SpatialIslandSceneObject(
                island.id,
                SpatialFloatingIslandMesh.build(
                    island.id, island.centerX, island.centerY, island.radius,
                    animatedAltitude, transform
                )
            )
        }.sortedBy { item ->
            (item.geometry.topRing.sumOf { it.y.toDouble() } / item.geometry.topRing.size).toFloat()
        }
        return SpatialWorldScene(terrain, islandGeometry)
    }
}
