package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DimensionalTerrainTest {
    @Test fun sameFourCoordinatesAndSeedAlwaysProduceSameBiome() {
        val first = DimensionalTerrain.biomeAt(123456L, 37.5f, 81.25f, 4f, -7f)
        val second = DimensionalTerrain.biomeAt(123456L, 37.5f, 81.25f, 4f, -7f)
        assertEquals(first, second)
    }

    @Test fun movingAlongFourthAxisCanRevealDifferentBiomeCrossSections() {
        val slices = (0..72).map {
            DimensionalTerrain.biomeAt(98765L, 23f, 49f, 0f, it.toFloat())
        }.distinct()
        assertTrue("W movement should expose multiple deterministic biomes", slices.size > 1)
    }

    @Test fun biomeProfilesExposeResourcesAndEnvironmentalHazards() {
        for (biome in DimensionalBiome.values()) {
            assertTrue(biome.title.isNotBlank())
            assertTrue(biome.resource.isNotBlank())
            assertTrue(biome.hazard.isNotBlank())
        }
        assertNotEquals(DimensionalBiome.AXIOM_PLAINS.color, DimensionalBiome.VOID_OCEAN.color)
    }
}
