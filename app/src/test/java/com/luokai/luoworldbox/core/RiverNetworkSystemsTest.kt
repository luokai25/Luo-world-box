package com.luokai.luoworldbox.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class RiverNetworkSystemsTest {
    private fun radialBasin(seed: Long): World {
        val world = World(64, 64, seed)
        val center = 31.5f
        for (y in 0 until world.h) for (x in 0 until world.w) {
            val dx = x - center
            val dy = y - center
            val radius = sqrt(dx * dx + dy * dy)
            val tile = when {
                radius < 8f -> Tile.MOUNTAIN
                radius < 14f -> Tile.HILLS
                radius < 20f -> Tile.GRASS
                radius < 26f -> Tile.SAND
                radius < 32f -> Tile.SHALLOW
                else -> Tile.DEEP
            }
            world.tiles[y * world.w + x] = tile.toByte()
        }
        return world
    }

    @Test
    fun traceProducesConnectedDownhillChannelToWater() {
        val world = radialBasin(17L)
        val source = 31 * world.w + 31
        val path = RiverNetworkSystems.traceRiver(world, source)

        assertTrue("river path should leave the mountain headwaters", path.size > 8)
        assertTrue("river path should reach an existing water body", Tile.isWater(world.tiles[path.last()].toInt()))
        for (i in 1 until path.size) {
            val x0 = path[i - 1] % world.w
            val y0 = path[i - 1] / world.w
            val x1 = path[i] % world.w
            val y1 = path[i] / world.w
            assertEquals("river cells must be four-neighbour connected", 1, kotlin.math.abs(x1 - x0) + kotlin.math.abs(y1 - y0))
        }
    }

    @Test
    fun generationIsSeededAndCarvesRealWaterTiles() {
        val first = radialBasin(91L)
        val second = radialBasin(91L)

        val firstCount = RiverNetworkSystems.generate(first, 9123L, requestedRivers = 2)
        val secondCount = RiverNetworkSystems.generate(second, 9123L, requestedRivers = 2)

        assertTrue("at least one river should be carved in a clear radial basin", firstCount > 0)
        assertEquals(firstCount, secondCount)
        assertArrayEquals(first.tiles, second.tiles)
        assertTrue(first.tiles.count { it.toInt() == Tile.SHALLOW } > 0)
    }

    @Test
    fun liveHydrologyAndRiverGenerationShareTerrainHeights() {
        assertTrue(HydrologySystems.terrainElevation(Tile.DEEP) < HydrologySystems.terrainElevation(Tile.SHALLOW))
        assertTrue(HydrologySystems.terrainElevation(Tile.SHALLOW) < HydrologySystems.terrainElevation(Tile.SAND))
        assertTrue(HydrologySystems.terrainElevation(Tile.SAND) < HydrologySystems.terrainElevation(Tile.GRASS))
        assertTrue(HydrologySystems.terrainElevation(Tile.GRASS) < HydrologySystems.terrainElevation(Tile.HILLS))
        assertTrue(HydrologySystems.terrainElevation(Tile.HILLS) < HydrologySystems.terrainElevation(Tile.MOUNTAIN))
    }
}
