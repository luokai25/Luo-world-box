package com.luokai.luoworldbox.core

import java.util.Random
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Seeded river channels routed through the same terrain-height model as live hydrology. */
object RiverNetworkSystems {
    private fun isSource(tile: Int): Boolean = tile == Tile.MOUNTAIN || tile == Tile.HILLS ||
        tile == Tile.ROCKLANDS || tile == Tile.SNOW || tile == Tile.PERMAFROST

    private fun canCarve(tile: Int): Boolean = when (tile) {
        Tile.DEEP, Tile.SHALLOW, Tile.SAND, Tile.SOIL, Tile.GRASS, Tile.FOREST,
        Tile.HILLS, Tile.MOUNTAIN, Tile.SNOW, Tile.FIELD, Tile.SAVANNA, Tile.JUNGLE,
        Tile.SWAMP, Tile.PERMAFROST, Tile.MAPLE, Tile.BIRCH, Tile.FLOWER,
        Tile.CLOVER, Tile.ROCKLANDS -> true
        else -> false
    }

    private fun edgeDistance(x: Int, y: Int, width: Int, height: Int): Int =
        min(min(x, y), min(width - 1 - x, height - 1 - y))

    /**
     * Trace a single downhill path. Diagonal steps receive an orthogonal bridge tile so the
     * resulting visible channel is connected in four-neighbour tile space.
     */
    fun traceRiver(world: World, sourceIndex: Int, maxSteps: Int = max(world.w, world.h) * 6): IntArray {
        val width = world.w
        val height = world.h
        val count = width * height
        if (sourceIndex !in 0 until count || maxSteps <= 0) return IntArray(0)
        val path = ArrayList<Int>(min(maxSteps, 512))
        val visited = HashSet<Int>(min(maxSteps * 2, 16384))
        val elevations = IntArray(9)
        var current = sourceIndex

        repeat(maxSteps) {
            if (current !in 0 until count || !visited.add(current)) return path.toIntArray()
            path.add(current)
            if (Tile.isWater(world.tiles[current].toInt())) return path.toIntArray()

            val x = current % width
            val y = current / width
            var slot = 0
            for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx
                val ny = y + dy
                elevations[slot++] = if (nx !in 0 until width || ny !in 0 until height) -4
                    else HydrologySystems.terrainElevation(world.tiles[ny * width + nx].toInt())
            }

            var next = HydrologySystems.downstreamIndex(elevations)
            if (next < 0) {
                // On broad plains, keep drainage moving toward the nearest outlet without
                // climbing: choose an equal-height neighbour that is strictly closer to an edge.
                val currentElevation = elevations[4]
                val currentEdge = edgeDistance(x, y, width, height)
                var bestEdge = currentEdge
                for (candidate in 0 until 9) {
                    if (candidate == 4) continue
                    val dx = candidate % 3 - 1
                    val dy = candidate / 3 - 1
                    val nx = x + dx
                    val ny = y + dy
                    if (nx !in 0 until width || ny !in 0 until height) continue
                    if (elevations[candidate] != currentElevation) continue
                    val candidateEdge = edgeDistance(nx, ny, width, height)
                    if (candidateEdge < bestEdge) {
                        bestEdge = candidateEdge
                        next = candidate
                    }
                }
            }
            if (next < 0) return path.toIntArray()

            val dx = next % 3 - 1
            val dy = next / 3 - 1
            val nx = x + dx
            val ny = y + dy
            if (nx !in 0 until width || ny !in 0 until height) return path.toIntArray()

            if (dx != 0 && dy != 0) {
                val horizontal = y * width + nx
                val vertical = ny * width + x
                val first = if (HydrologySystems.terrainElevation(world.tiles[horizontal].toInt()) <=
                    HydrologySystems.terrainElevation(world.tiles[vertical].toInt())) horizontal else vertical
                val second = if (first == horizontal) vertical else horizontal
                val bridge = when {
                    !visited.contains(first) -> first
                    !visited.contains(second) -> second
                    else -> return path.toIntArray()
                }
                visited.add(bridge)
                path.add(bridge)
            }
            current = ny * width + nx
        }
        return path.toIntArray()
    }

    /** Carves a deterministic set of headwater-to-outlet channels into a generated world. */
    fun generate(world: World, seed: Long, requestedRivers: Int = (min(world.w, world.h) / 160).coerceIn(2, 12)): Int {
        val width = world.w
        val height = world.h
        if (width < 8 || height < 8 || requestedRivers <= 0) return 0
        val target = requestedRivers.coerceAtMost(16)
        val minLength = max(8, min(width, height) / 24)
        val maxSteps = max(width, height) * 6
        val random = Random(seed xor 0x52495645524e4554L)
        val occupied = HashSet<Int>()
        val sourcePoints = ArrayList<Pair<Int, Int>>()
        var created = 0

        repeat(target * 100) {
            if (created >= target) return@repeat
            val x = 1 + random.nextInt(width - 2)
            val y = 1 + random.nextInt(height - 2)
            val source = y * width + x
            if (!isSource(world.tiles[source].toInt())) return@repeat
            val spacing = max(6, min(width, height) / 12)
            if (sourcePoints.any { (sx, sy) -> abs(sx - x) < spacing && abs(sy - y) < spacing }) return@repeat

            val path = traceRiver(world, source, maxSteps)
            if (path.size < minLength) return@repeat
            val end = path.last()
            val endX = end % width
            val endY = end / width
            val reachesOutlet = Tile.isWater(world.tiles[end].toInt()) ||
                endX == 0 || endY == 0 || endX == width - 1 || endY == height - 1
            if (!reachesOutlet || path.any { !canCarve(world.tiles[it].toInt()) }) return@repeat
            val overlap = path.count { it in occupied }
            if (overlap > path.size / 3) return@repeat

            for (index in path) {
                if (!Tile.isWater(world.tiles[index].toInt())) {
                    world.setTile(index, Tile.SHALLOW)
                    world.ore[index] = 0
                }
                occupied.add(index)
            }
            sourcePoints.add(x to y)
            created++
        }
        return created
    }
}
