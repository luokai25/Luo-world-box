package com.luo.luoworldbox.core

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

data class SpatialTerrainFrame(
    val minTileX: Int, val minTileY: Int, val maxTileX: Int, val maxTileY: Int,
    val quads: List<SpatialMeshQuad>,
    val sampleStep: Int = 1
)

/** CPU viewport mesher with bounded sampling, screen culling and painter ordering. */
object SpatialTerrainViewport {
    fun build(
        worldWidth: Int, worldHeight: Int, camera: Camera3DState, worldSeed: Long,
        viewportWidth: Float, viewportHeight: Float, elevationMarginTiles: Int = 6,
        maxTerrainSamples: Int = MAX_TERRAIN_SAMPLES,
        tileAt: (Int, Int) -> Int
    ): SpatialTerrainFrame {
        require(worldWidth > 0 && worldHeight > 0)
        require(viewportWidth > 0f && viewportHeight > 0f)
        val transform = SpatialWorldTransform(camera, viewportWidth, viewportHeight)
        val corners = listOf(
            transform.unprojectGround(0f, 0f),
            transform.unprojectGround(viewportWidth, 0f),
            transform.unprojectGround(viewportWidth, viewportHeight),
            transform.unprojectGround(0f, viewportHeight)
        )
        // Elevated mountain tops can enter the viewport even when their ground
        // coordinates lie well beyond the ground-plane corner bounds. Convert the
        // highest terrain elevation into its equivalent ground-plane reach at this
        // pitch; a fixed six-tile margin clipped visible terrain at shallow angles.
        val pitch = Math.toRadians(camera.pitchDegrees.coerceIn(Camera3DState.MIN_PITCH, Camera3DState.MAX_PITCH).toDouble())
        val elevationReach = ceil(3.0 * kotlin.math.abs(kotlin.math.cos(pitch)) /
            kotlin.math.sin(pitch).coerceAtLeast(0.08)).toInt()
        val margin = max(max(2, elevationMarginTiles), elevationReach + 2)
        val minX = max(0, floor(corners.minOf { it.x }).toInt() - margin)
        val minY = max(0, floor(corners.minOf { it.y }).toInt() - margin)
        val maxX = min(worldWidth - 1, ceil(corners.maxOf { it.x }).toInt() + margin)
        val maxY = min(worldHeight - 1, ceil(corners.maxOf { it.y }).toInt() + margin)
        if (minX > maxX || minY > maxY) return SpatialTerrainFrame(minX, minY, maxX, maxY, emptyList())

        val visibleWidth = (maxX - minX + 1).coerceAtLeast(0)
        val visibleHeight = (maxY - minY + 1).coerceAtLeast(0)
        val visibleSamples = visibleWidth.toLong() * visibleHeight.toLong()
        val sampleBudget = maxTerrainSamples.coerceAtLeast(256)
        val sampleStep = if (visibleSamples <= sampleBudget) 1 else
            ceil(kotlin.math.sqrt(visibleSamples.toDouble() / sampleBudget)).toInt().coerceAtLeast(1)

        val samples = HashMap<Long, SpatialTerrainSample>()
        fun key(x: Int, y: Int) = (y.toLong() shl 32) xor (x.toLong() and 0xffffffffL)
        fun sample(x: Int, y: Int): SpatialTerrainSample? {
            if (x !in 0 until worldWidth || y !in 0 until worldHeight) return null
            return samples.getOrPut(key(x, y)) { SpatialTerrain.sample(x, y, tileAt(x, y), worldSeed) }
        }
        val quads = ArrayList<SpatialMeshQuad>()
        for (y in minY..maxY step sampleStep) for (x in minX..maxX step sampleStep) {
            val center = sample(x, y) ?: continue
            val neighbors = listOfNotNull(
                sample(x, y - sampleStep),
                sample(x + sampleStep, y),
                sample(x, y + sampleStep),
                sample(x - sampleStep, y)
            )
            val blockWidth = min(sampleStep, worldWidth - x)
            val blockHeight = min(sampleStep, worldHeight - y)
            for (quad in SpatialTerrainMesh.buildTile(center, neighbors, transform, blockWidth, blockHeight)) {
                val left = min(min(quad.a.x, quad.b.x), min(quad.c.x, quad.d.x))
                val right = max(max(quad.a.x, quad.b.x), max(quad.c.x, quad.d.x))
                val top = min(min(quad.a.y, quad.b.y), min(quad.c.y, quad.d.y))
                val bottom = max(max(quad.a.y, quad.b.y), max(quad.c.y, quad.d.y))
                if (right >= 0f && left <= viewportWidth && bottom >= 0f && top <= viewportHeight) quads.add(quad)
            }
        }
        return SpatialTerrainFrame(
            minX, minY, maxX, maxY,
            quads.sortedBy { (it.a.y + it.b.y + it.c.y + it.d.y) * 0.25f },
            sampleStep
        )
    }

    const val MAX_TERRAIN_SAMPLES = 24000
}
