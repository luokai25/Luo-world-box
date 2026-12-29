package com.luo.luoworldbox.core

/**
 * Places each independently simulated island world in a deterministic grid outside
 * the parent world rectangle. Coordinates are virtual world coordinates, not pixels.
 */
data class SpatialIslandWorldPlacement(
    val islandId: Int,
    val offsetX: Float,
    val offsetY: Float,
    val width: Int,
    val height: Int
)

data class SpatialWorldGroupBounds(
    val width: Int,
    val height: Int
)

object SpatialIslandWorldLayout {
    const val GAP_TILES = 18
    const val MAX_COLUMNS = 3

    fun placements(
        parentWidth: Int,
        worlds: List<Triple<Int, Int, Int>>,
        gapTiles: Int = GAP_TILES,
        maxColumns: Int = MAX_COLUMNS
    ): List<SpatialIslandWorldPlacement> {
        require(parentWidth > 0)
        require(gapTiles >= 1)
        require(maxColumns >= 1)
        if (worlds.isEmpty()) return emptyList()
        val ordered = worlds.sortedBy { it.first }
        require(ordered.all { it.second > 0 && it.third > 0 })
        val columns = minOf(maxColumns, ordered.size)
        val cellWidth = ordered.maxOf { it.second }
        val cellHeight = ordered.maxOf { it.third }
        return ordered.mapIndexed { index, world ->
            val column = index % columns
            val row = index / columns
            SpatialIslandWorldPlacement(
                islandId = world.first,
                offsetX = (parentWidth + gapTiles + column * (cellWidth + gapTiles)).toFloat(),
                offsetY = (row * (cellHeight + gapTiles)).toFloat(),
                width = world.second,
                height = world.third
            )
        }
    }

    fun bounds(parentWidth: Int, parentHeight: Int, placements: List<SpatialIslandWorldPlacement>): SpatialWorldGroupBounds {
        require(parentWidth > 0 && parentHeight > 0)
        if (placements.isEmpty()) return SpatialWorldGroupBounds(parentWidth, parentHeight)
        return SpatialWorldGroupBounds(
            width = maxOf(parentWidth, placements.maxOf { it.offsetX.toInt() + it.width }),
            height = maxOf(parentHeight, placements.maxOf { it.offsetY.toInt() + it.height })
        )
    }

    /** A local mini-world camera whose projection is identical to its virtual placement. */
    fun localCamera(camera: Camera3DState, placement: SpatialIslandWorldPlacement): Camera3DState =
        camera.copy(
            centerX = camera.centerX - placement.offsetX,
            centerY = camera.centerY - placement.offsetY
        )

    fun globalCenter(placement: SpatialIslandWorldPlacement): Pair<Float, Float> =
        (placement.offsetX + placement.width * 0.5f) to
            (placement.offsetY + placement.height * 0.5f)
}
