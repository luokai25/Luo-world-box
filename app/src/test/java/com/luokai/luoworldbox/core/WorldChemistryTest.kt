package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldChemistryTest {
    @Test fun terrainProducesDistinctStableElementSignatures() {
        val geology = GeologySystems.sampleAt(42L, 128, 128, 40, 40)
        val a = WorldChemistry.sampleAt(42L, 128, 128, 40, 40, Tile.MOUNTAIN, geology)
        val b = WorldChemistry.sampleAt(42L, 128, 128, 40, 40, Tile.MOUNTAIN, geology)
        assertEquals(a, b)
        assertTrue(a.environment == "mountain_ore")
        assertTrue(a.concentrationOf("Fe") > 0f)
        assertTrue(a.concentrationOf("P") > 0f)
        assertTrue(a.concentrationOf("K") > 0f)
        assertTrue(WorldChemistry.sampleAt(42L, 128, 128, 40, 40, Tile.DEEP, geology).environment == "ocean")
    }

    @Test fun concentrationsAndAccessibilityStayWithinBounds() {
        for (tile in 0..39) {
            val sample = WorldChemistry.sampleAt(9L, 64, 64, 20, 20, tile)
            for (element in sample.elements) {
                assertTrue(element.atomicNumber in 1..118)
                assertTrue(element.concentration in 0f..1f)
                assertTrue(element.accessibility in 0f..1f)
            }
        }
    }

    @Test fun invalidCoordinatesReturnAnEmptySample() {
        assertTrue(WorldChemistry.sampleAt(1L, 10, 10, -1, 2, Tile.SOIL).elements.isEmpty())
    }

    @Test fun atmosphereContainsMajorGasesAndChangesByAltitude() {
        val surface = WorldChemistry.atmosphereAt(0).associateBy { it.atomicNumber }
        val upper = WorldChemistry.atmosphereAt(3).associateBy { it.atomicNumber }
        assertTrue(surface.containsKey(7))
        assertTrue(surface.containsKey(8))
        assertTrue(upper.containsKey(1))
        assertTrue(upper.containsKey(2))
    }
}
