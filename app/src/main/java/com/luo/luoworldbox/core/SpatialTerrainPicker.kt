package com.luo.luoworldbox.core

import kotlin.math.abs
import kotlin.math.floor

data class SpatialTerrainHit(
    val tileX: Int,
    val tileY: Int,
    val worldX: Float,
    val worldY: Float,
    val elevation: Float
)

/**
 * Picks visible terrain tops using the same elevation projection as the mesh.
 * Candidate elevation planes locate nearby tiles; projected tile quads confirm
 * the hit so shallow-angle taps do not fall back to a distant ground coordinate.
 */
object SpatialTerrainPicker {
    private val candidateElevations = floatArrayOf(
        -1.6f, -0.35f, 0.05f, 0.25f, 0.35f, 0.9f, 1.35f, 2.8f
    )

    fun pick(
        camera: Camera3DState,
        worldWidth: Int,
        worldHeight: Int,
        worldSeed: Long,
        viewportWidth: Float,
        viewportHeight: Float,
        screenX: Float,
        screenY: Float,
        tileAt: (Int, Int) -> Int
    ): SpatialTerrainHit? {
        if (worldWidth <= 0 || worldHeight <= 0 ||
            viewportWidth <= 0f || viewportHeight <= 0f
        ) return null

        val candidates = LinkedHashSet<Long>()
        fun addNeighborhood(point: Camera3DGroundPoint) {
            val centerX = floor(point.x).toInt()
            val centerY = floor(point.y).toInt()
            for (dy in -1..1) for (dx in -1..1) {
                val x = centerX + dx
                val y = centerY + dy
                if (x in 0 until worldWidth && y in 0 until worldHeight) {
                    candidates.add((y.toLong() shl 32) xor (x.toLong() and 0xffffffffL))
                }
            }
        }

        for (elevation in candidateElevations) {
            addNeighborhood(camera.unprojectAtElevation(
                screenX, screenY, elevation, viewportWidth, viewportHeight
            ))
        }
        addNeighborhood(camera.unprojectGround(screenX, screenY, viewportWidth, viewportHeight))

        var best: SpatialTerrainHit? = null
        for (key in candidates) {
            val x = key.toInt()
            val y = (key shr 32).toInt()
            val sample = SpatialTerrain.sample(x, y, tileAt(x, y), worldSeed)
            val a = camera.project(x.toFloat(), y.toFloat(), sample.elevation, viewportWidth, viewportHeight)
            val b = camera.project(x + 1f, y.toFloat(), sample.elevation, viewportWidth, viewportHeight)
            val c = camera.project(x + 1f, y + 1f, sample.elevation, viewportWidth, viewportHeight)
            val d = camera.project(x.toFloat(), y + 1f, sample.elevation, viewportWidth, viewportHeight)
            if (!inside(screenX, screenY, a.x, a.y, b.x, b.y, c.x, c.y, d.x, d.y)) continue

            val world = camera.unprojectAtElevation(
                screenX, screenY, sample.elevation, viewportWidth, viewportHeight
            )
            val hit = SpatialTerrainHit(x, y, world.x, world.y, sample.elevation)
            val current = best
            if (current == null || hit.elevation > current.elevation ||
                (abs(hit.elevation - current.elevation) < 0.0001f &&
                    distanceToTileCenter(hit) < distanceToTileCenter(current))
            ) best = hit
        }
        return best
    }

    private fun distanceToTileCenter(hit: SpatialTerrainHit): Float {
        val dx = hit.worldX - (hit.tileX + 0.5f)
        val dy = hit.worldY - (hit.tileY + 0.5f)
        return dx * dx + dy * dy
    }

    private fun inside(
        px: Float, py: Float,
        ax: Float, ay: Float, bx: Float, by: Float,
        cx: Float, cy: Float, dx: Float, dy: Float
    ): Boolean {
        var positive = false
        var negative = false
        val xs = floatArrayOf(ax, bx, cx, dx)
        val ys = floatArrayOf(ay, by, cy, dy)
        for (i in 0..3) {
            val next = (i + 1) % 4
            val cross = (xs[next] - xs[i]) * (py - ys[i]) -
                (ys[next] - ys[i]) * (px - xs[i])
            // The projected tile can be sub-pixel at whole-world zoom levels.
            // Keep the edge tolerance small enough that tiny quads remain pickable.
            if (cross > 0.00001f) positive = true
            if (cross < -0.00001f) negative = true
            if (positive && negative) return false
        }
        return true
    }
}
