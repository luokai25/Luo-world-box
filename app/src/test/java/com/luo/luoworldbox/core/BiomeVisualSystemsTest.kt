package com.luo.luoworldbox.core

import com.luokai.luoworldbox.core.Tile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BiomeVisualSystemsTest {
    @Test fun materialColourIsStableForSameWorldCoordinate() {
        val a = BiomeVisualSystems.materialColor(0xff4c9a2a.toInt(), Tile.GRASS, 91L, 18, 27,
            Tile.GRASS, Tile.FOREST, Tile.GRASS, Tile.GRASS, 0.2f, 4)
        val b = BiomeVisualSystems.materialColor(0xff4c9a2a.toInt(), Tile.GRASS, 91L, 18, 27,
            Tile.GRASS, Tile.FOREST, Tile.GRASS, Tile.GRASS, 0.2f, 4)
        assertEquals(a, b)
    }

    @Test fun materialGrainChangesAcrossCoordinatesAndBiomes() {
        val base = 0xff4c9a2a.toInt()
        val a = BiomeVisualSystems.materialColor(base, Tile.GRASS, 91L, 18, 27,
            Tile.GRASS, Tile.GRASS, Tile.GRASS, Tile.GRASS)
        val b = BiomeVisualSystems.materialColor(base, Tile.GRASS, 91L, 19, 27,
            Tile.GRASS, Tile.GRASS, Tile.GRASS, Tile.GRASS)
        val sand = BiomeVisualSystems.materialColor(0xffe0c878.toInt(), Tile.SAND, 91L, 18, 27,
            Tile.SAND, Tile.SAND, Tile.SAND, Tile.SAND)
        assertNotEquals(a, b)
        assertNotEquals(a, sand)
    }

    @Test fun biomeEdgesAndFloodingChangeMaterialWithoutChangingAlpha() {
        val base = 0xff4c9a2a.toInt()
        val plain = BiomeVisualSystems.materialColor(base, Tile.GRASS, 7L, 8, 8,
            Tile.GRASS, Tile.GRASS, Tile.GRASS, Tile.GRASS)
        val edge = BiomeVisualSystems.materialColor(base, Tile.GRASS, 7L, 8, 8,
            Tile.FOREST, Tile.GRASS, Tile.GRASS, Tile.SAND)
        val flooded = BiomeVisualSystems.materialColor(base, Tile.GRASS, 7L, 8, 8,
            Tile.GRASS, Tile.GRASS, Tile.GRASS, Tile.GRASS, 3.2f)
        assertNotEquals(plain, edge)
        assertNotEquals(plain, flooded)
        assertEquals(0xff, plain ushr 24)
        assertEquals(0xff, edge ushr 24)
        assertEquals(0xff, flooded ushr 24)
    }

    @Test fun extremeWaterAndInvalidDepthStayBounded() {
        val base = 0xff4c9a2a.toInt()
        val dry = BiomeVisualSystems.materialColor(base, Tile.GRASS, 2L, 1, 1,
            Tile.GRASS, Tile.GRASS, Tile.GRASS, Tile.GRASS, Float.NaN)
        val flooded = BiomeVisualSystems.materialColor(base, Tile.GRASS, 2L, 1, 1,
            Tile.GRASS, Tile.GRASS, Tile.GRASS, Tile.GRASS, 100f)
        assertTrue(dry ushr 24 == 0xff)
        assertTrue(flooded ushr 24 == 0xff)
    }
}
