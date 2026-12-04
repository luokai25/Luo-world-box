package com.luo.luoworldbox.core

data class SpatialMeshVertex(val x: Float, val y: Float)
data class SpatialMeshQuad(
    val tileX: Int, val tileY: Int, val isVerticalFace: Boolean,
    val direction: SpatialTerrainFace.Direction?,
    val a: SpatialMeshVertex, val b: SpatialMeshVertex,
    val c: SpatialMeshVertex, val d: SpatialMeshVertex
)

/** Camera-projected terrain geometry; it never mutates simulation or save data. */
object SpatialTerrainMesh {
    fun buildTile(
        sample: SpatialTerrainSample, neighbors: List<SpatialTerrainSample>,
        camera: Camera3DState, viewportWidth: Float, viewportHeight: Float
    ): List<SpatialMeshQuad> = buildTile(
        sample, neighbors, SpatialWorldTransform(camera, viewportWidth, viewportHeight)
    )

    /** Reuse one frame transform so terrain and entity layers cannot drift apart. */
    fun buildTile(
        sample: SpatialTerrainSample, neighbors: List<SpatialTerrainSample>,
        transform: SpatialWorldTransform, tileWidth: Int = 1, tileHeight: Int = 1
    ): List<SpatialMeshQuad> {
        require(tileWidth > 0 && tileHeight > 0)
        val x = sample.tileX.toFloat()
        val y = sample.tileY.toFloat()
        val right = x + tileWidth
        val bottom = y + tileHeight
        val corners = listOf(
            transform.project(x, y, sample.elevation),
            transform.project(right, y, sample.elevation),
            transform.project(right, bottom, sample.elevation),
            transform.project(x, bottom, sample.elevation)
        )
        val top = SpatialMeshQuad(
            sample.tileX, sample.tileY, false, null,
            vertex(corners[0]), vertex(corners[1]), vertex(corners[2]), vertex(corners[3])
        )
        val sides = SpatialTerrain.exposedFaces(
            sample.tileX, sample.tileY, sample, neighbors, tileWidth, tileHeight
        ).map { face ->
            val (ax, ay, bx, by) = when (face.direction) {
                SpatialTerrainFace.Direction.NORTH -> floatArrayOf(x, y, right, y)
                SpatialTerrainFace.Direction.EAST -> floatArrayOf(right, y, right, bottom)
                SpatialTerrainFace.Direction.SOUTH -> floatArrayOf(right, bottom, x, bottom)
                SpatialTerrainFace.Direction.WEST -> floatArrayOf(x, bottom, x, y)
            }
            SpatialMeshQuad(
                sample.tileX, sample.tileY, true, face.direction,
                vertex(transform.project(ax, ay, face.topElevation)),
                vertex(transform.project(bx, by, face.topElevation)),
                vertex(transform.project(bx, by, face.bottomElevation)),
                vertex(transform.project(ax, ay, face.bottomElevation))
            )
        }
        return listOf(top) + sides
    }

    private fun vertex(point: Camera3DPoint) = SpatialMeshVertex(point.x, point.y)
}
