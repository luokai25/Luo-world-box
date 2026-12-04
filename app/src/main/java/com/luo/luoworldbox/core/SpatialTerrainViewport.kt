package com.luo.luoworldbox.core

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Visible terrain geometry for one frame, already culled and painter-sorted. */
data class SpatialTerrainFrame(
    val minTileX: Int,
    val minTileY: Int,
    val maxTileX: Int,
    val maxTileY: Int,
    val quads: List<SpatialMeshQuad>
)

/**
 * CPU-side viewport mesher. It samples only the ground footprint around the camera,
 * includes a small elevation margin, culls projected quads, and orders geometry
 * back-to-front. The callback reads existing world tile IDs; no simulation state is changed.
 */
object SpatialTerrainViewport {
    fun build(
        worldWidth: Int,
        worldHeight: Int,
        camera: Camera3DState,
        worldSeed: Long,
        viewportWidth: Float,
        viewportHeight: Float,
        elevationMarginTiles: Int = 6,
        tileAt: (Int, Int) -> Int
    ): SpatialTerrainFrame {
        require(worldWidth > 0 && worldHeight > 0)
        require(viewportWidth > 0f && viewportHeight > 0f)
        val corners = listOf(
            camera.unprojectGround(0f, 0f, viewportWidth, viewportHeight),
            camera.unprojectGround(viewportWidth, 0f, viewportWidth, viewportHeight),
            camera.unprojectGround(viewportWidth, viewportHeight, viewportWidth, viewportHeight),
            camera.unprojectGround(0f, viewportHeight, viewportWidth, viewportHeight)
        )
        val margin = max(2, elevationMarginTiles)
        val minX = max(0, floor(corners.minOf { it.x }).toInt() - margin)
        val minY = max(0, floor(corners.minOf { it.y }).toInt() - margin)
        val maxX = min(worldWidth - 1, ceil(corners.maxOf { it.x }).toInt() + margin)
        val maxY = min(worldHeight - 1, ceil(corners.maxOf { it.y }).toInt() + margin)
        val samples = HashMap<Long, SpatialTerrainSample>()
        fun key(x: Int, y: Int) = (y.toLong() shl 32) xor (x.toLong() and 0xffffffffL)
        fun sample(x: Int, y: Int): SpatialTerrainSample? {
            if (x !in 0 until worldWidth || y !in 0 until worldHeight) return null
            return samples.getOrPut(key(x, y)) {
                SpatialTerrain.sample(x, y, tileAt(x, y), worldSeed)
            }
        }
        val quads = ArrayList<SpatialMeshQuad>()
        for (y in minY..maxY) for (x in minX..maxX) {
            val center = sample(x, y) ?: continue
            val neighbors = listOfNotNull(sample(x, y - 1), sample(x + 1, y), sample(x, y + 1), sample(x - 1, y))
            val tileQuads = SpatialTerrainMesh.buildTile(center, neighbors, camera, viewportWidth, viewportHeight)
            for (quad in tileQuads) {
                val left = min(min(quad.a.x, quad.b.x), min(quad.c.x, quad.d.x))
                val right = max(max(quad.a.x, quad.b.x), max(quad.c.x, quad.d.x))
                val top = min(min(quad.a.y, quad.b.y), min(quad.c.y, quad.d.y))
                val bottom = max(max(quad.a.y, quad.b.y), max(quad.c.y, quad.d.y))
                if (right >= 0f && left <= viewportWidth && bottom >= 0f && top <= viewportHeight) quads.add(quad)
            }
        }
        return SpatialTerrainFrame(
            minX, minY, maxX, maxY,
            quads.sortedBy { (it.a.y + it.b.y + it.c.y + it.d.y) * 0.25f }
        )
    }
}
