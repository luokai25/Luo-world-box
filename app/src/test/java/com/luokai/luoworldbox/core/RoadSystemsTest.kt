package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class RoadSystemsTest {
    @Test fun roadMaterialsUpgradeWithCivilizationEra() {
        assertEquals(RoadSystems.DIRT, RoadSystems.surfaceForEra(0))
        assertEquals(RoadSystems.STONE, RoadSystems.surfaceForEra(4))
        assertEquals(RoadSystems.ASPHALT, RoadSystems.surfaceForEra(8))
    }

    @Test fun betterRoadSurfacesImproveTravelSpeed() {
        assertTrue(RoadSystems.speedMultiplier(RoadSystems.DIRT) > 1f)
        assertTrue(RoadSystems.speedMultiplier(RoadSystems.STONE) > RoadSystems.speedMultiplier(RoadSystems.DIRT))
        assertTrue(RoadSystems.speedMultiplier(RoadSystems.ASPHALT) > RoadSystems.speedMultiplier(RoadSystems.STONE))
    }

    @Test fun streetPathsAreContinuousAndOrthogonal() {
        val path = RoadSystems.orthogonalPath(2, 3, 7, 8, true)
        assertEquals(11, path.size)
        for (i in 1 until path.size) {
            val dx = kotlin.math.abs(RoadSystems.unpackX(path[i]) - RoadSystems.unpackX(path[i - 1]))
            val dy = kotlin.math.abs(RoadSystems.unpackY(path[i]) - RoadSystems.unpackY(path[i - 1]))
            assertEquals(1, dx + dy)
        }
        assertEquals(2, RoadSystems.unpackX(path.first()))
        assertEquals(3, RoadSystems.unpackY(path.first()))
        assertEquals(7, RoadSystems.unpackX(path.last()))
        assertEquals(8, RoadSystems.unpackY(path.last()))
    }

    @Test fun roadsAvoidWaterLavaMountainsAndCrystals() {
        assertTrue(RoadSystems.routeTileCost(Tile.GRASS, RoadSystems.NONE).isFinite())
        assertTrue(RoadSystems.routeTileCost(Tile.DEEP, RoadSystems.NONE).isInfinite())
        assertTrue(RoadSystems.routeTileCost(Tile.LAVA, RoadSystems.NONE).isInfinite())
        assertTrue(RoadSystems.routeTileCost(Tile.MOUNTAIN, RoadSystems.NONE).isInfinite())
        assertTrue(RoadSystems.routeTileCost(Tile.CRYSTAL, RoadSystems.NONE).isInfinite())
    }

    @Test fun eachMaterialChangesTheGroundColor() {
        val base = Tile.COLORS[Tile.GRASS]
        val dirt = RoadSystems.groundColor(base, RoadSystems.DIRT, 5, 7)
        val stone = RoadSystems.groundColor(base, RoadSystems.STONE, 5, 7)
        val asphalt = RoadSystems.groundColor(base, RoadSystems.ASPHALT, 5, 7)
        assertNotEquals(dirt, stone)
        assertNotEquals(stone, asphalt)
        assertNotEquals(base, dirt)
    }

    @Test fun terrainChangesRemoveRoadsWhenTheLandBecomesImpassable() {
        val world = World(12, 12, 3L)
        world.setTile(5 * world.w + 5, Tile.GRASS)
        assertTrue(RoadSystems.setSurface(world, 5, 5, RoadSystems.DIRT))
        world.setTile(5 * world.w + 5, Tile.DEEP)
        assertEquals(RoadSystems.NONE, RoadSystems.surfaceAt(world, 5 * world.w + 5))
    }

    @Test fun roadSurfacesPersistInASidecar() {
        val directory = Files.createTempDirectory("luo-roads").toFile()
        try {
            val original = World(12, 12, 7L)
            original.setTile(6 * original.w + 4, Tile.GRASS)
            assertTrue(RoadSystems.setSurface(original, 4, 6, RoadSystems.STONE))
            RoadSystems.save(directory, "test", original)

            val loaded = World(12, 12, 7L)
            RoadSystems.load(directory, "test", loaded)
            assertEquals(RoadSystems.STONE, RoadSystems.surfaceAt(loaded, 6 * loaded.w + 4))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun roadsCannotBePlacedOnWaterOrBuildings() {
        val world = World(12, 12, 9L)
        assertFalse(RoadSystems.setSurface(world, 2, 2, RoadSystems.DIRT))
        world.setTile(2 * world.w + 2, Tile.GRASS)
        world.bld[2 * world.w + 2] = 1
        assertFalse(RoadSystems.setSurface(world, 2, 2, RoadSystems.DIRT))
    }
}
