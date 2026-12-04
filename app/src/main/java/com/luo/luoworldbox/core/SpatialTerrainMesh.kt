package com.luo.luoworldbox.core

/** A projected vertex in the spatial terrain mesh. */
data class SpatialMeshVertex(val x: Float, val y: Float)

/** A projected quad: the first is the tile's top surface; the rest are exposed cliff faces. */
data class SpatialMeshQuad(
    val tileX: Int,
    val tileY: Int,
    val isVerticalFace: Boolean,
    val direction: SpatialTerrainFace.Direction?,
    val a: SpatialMeshVertex,
    val b: SpatialMeshVertex,
    val c: SpatialMeshVertex,
    val d: SpatialMeshVertex
)

/**
 * Builds camera-projected tile geometry without touching simulation or save data.
 * The renderer can draw these quads back-to-front using Android Canvas or a GPU backend.
 */
object SpatialTerrainMesh {
    fun buildTile(
        sample: SpatialTerrainSample,
        neighbors: List<SpatialTerrainSample>,
        camera: Camera3DState,
        viewportWidth: Float,
        viewportHeight: Float
    ): List<SpatialMeshQuad> {
        val x = sample.tileX.toFloat()
        val y = sample.tileY.toFloat()
        val top = SpatialMeshQuad(
            sample.tileX, sample.tileY, false, null,
            vertex(camera, x, y, sample.elevation, viewportWidth, viewportHeight),
            vertex(camera, x + 1f, y, sample.elevation, viewportWidth, viewportHeight),
            vertex(camera, x + 1f, y + 1f, sample.elevation, viewportWidth, viewportHeight),
            vertex(camera, x, y + 1f, sample.elevation, viewportWidth, viewportHeight)
        )
        val sides = SpatialTerrain.exposedFaces(sample.tileX, sample.tileY, sample, neighbors).map { face ->
            val (ax, ay, bx, by) = when (face.direction) {
                SpatialTerrainFace.Direction.NORTH -> floatArrayOf(x, y, x + 1f, y)
                SpatialTerrainFace.Direction.EAST -> floatArrayOf(x + 1f, y, x + 1f, y + 1f)
                SpatialTerrainFace.Direction.SOUTH -> floatArrayOf(x + 1f, y + 1f, x, y + 1f)
                SpatialTerrainFace.Direction.WEST -> floatArrayOf(x, y + 1f, x, y)
            }
            SpatialMeshQuad(
                sample.tileX, sample.tileY, true, face.direction,
                vertex(camera, ax, ay, face.topElevation, viewportWidth, viewportHeight),
                vertex(camera, bx, by, face.topElevation, viewportWidth, viewportHeight),
                vertex(camera, bx, by, face.bottomElevation, viewportWidth, viewportHeight),
                vertex(camera, ax, ay, face.bottomElevation, viewportWidth, viewportHeight)
            )
        }
        return listOf(top) + sides
    }

    private fun vertex(
        camera: Camera3DState,
        x: Float,
        y: Float,
        elevation: Float,
        width: Float,
        height: Float
    ): SpatialMeshVertex {
        val point = camera.project(x, y, elevation, width, height)
        return SpatialMeshVertex(point.x, point.y)
    }
}
