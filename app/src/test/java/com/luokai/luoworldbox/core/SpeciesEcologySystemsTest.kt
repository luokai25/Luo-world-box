package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeciesEcologySystemsTest {
    @Test
    fun sharedProfilesCoverEveryRegisteredSpeciesAndBiomeFauna() {
        val keys = SpeciesEcologySystems.allProfiles().map { it.speciesKey }.toSet()
        assertEquals(Sp.all.map { it.key }.toSet(), keys)
        for (biome in BiomeSystems.ALL) {
            val fauna = BiomeSystems.herbivores(biome.tile) + BiomeSystems.predators(biome.tile)
            assertTrue("unknown fauna key in ${biome.name}", fauna.all { key -> Sp.all.any { species -> species.key == key } && key in keys })
        }
    }

    @Test
    fun movementAffinityPreservesNativeAndHarshTerrainRules() {
        assertEquals(1.12f, SpeciesEcologySystems.movementAffinity(Tile.JUNGLE, "monkey"), 0.0001f)
        assertEquals(1.12f, SpeciesEcologySystems.movementAffinity(Tile.FOREST, "monkey"), 0.0001f)
        assertEquals(0.9f, SpeciesEcologySystems.movementAffinity(Tile.JUNGLE, "cow"), 0.0001f)
        assertEquals(0.97f, SpeciesEcologySystems.movementAffinity(Tile.GRASS, "cow"), 0.0001f)
        assertEquals(
            BiomeSystems.movementMultiplier(Tile.JUNGLE) * 1.12f,
            BiomeSystems.speciesMovementMultiplier(Tile.JUNGLE, "monkey"),
            0.0001f
        )
    }

    @Test
    fun environmentalResistanceAndGaitComeFromTheSameProfile() {
        assertEquals(0.25f, BiomeSystems.hazardMultiplier(Tile.JUNGLE, "monkey"), 0.0001f)
        assertEquals(0.2f, BiomeSystems.hazardMultiplier(Tile.SWAMP, "frog"), 0.0001f)
        assertEquals(0.7f, BiomeSystems.hazardMultiplier(Tile.PERMAFROST, "wolf"), 0.0001f)
        assertEquals(SpeciesGait.CRAWL, SpeciesEcologySystems.profile("snake").gait)
        assertEquals(SpeciesGait.HOP, SpeciesEcologySystems.profile("frog").gait)
        assertEquals(0.82f, SpeciesEcologySystems.profile("snake").cadence, 0.0001f)
        assertEquals(1.08f, SpeciesEcologySystems.profile("dragon").cadence, 0.0001f)
    }
}
