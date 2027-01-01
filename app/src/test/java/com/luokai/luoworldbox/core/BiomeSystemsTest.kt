package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BiomeSystemsTest {
    @Test
    fun allFantasyBiomesHaveSafeTileColorsAndBoundedEcology() {
        assertEquals(31, BiomeSystems.ALL.size)
        assertEquals(Tile.COLORS.size, Tile.SPIRIT_GROVE + 1)
        for (biome in BiomeSystems.ALL) {
            assertTrue("invalid tile for ${biome.name}", biome.tile in Tile.COLORS.indices)
            assertTrue(biome.fertility in 0f..1.5f)
            assertTrue(biome.movement in 0f..1.2f)
            assertTrue(biome.qi in 0f..1f)
            assertTrue(biome.hazard in 0f..0.1f)
        }
        assertEquals(Tile.JUNGLE, BiomeSystems.classify(0.6f, 0.9f, 0.5f, 0.8f))
        assertEquals(Tile.SWAMP, BiomeSystems.classify(0.6f, 0.9f, 0.5f, 0.2f))
        assertEquals(Tile.PERMAFROST, BiomeSystems.classify(0.05f, 0.5f, 0.5f, 0.5f))
        assertEquals(Tile.ARCANE_DESERT, BiomeSystems.classify(0.9f, 0.1f, 0.5f, 0.5f))
        assertEquals(Tile.SAVANNA, BiomeSystems.classify(0.75f, 0.3f, 0.5f, 0.5f))
        assertEquals(Tile.MUSHROOM, BiomeSystems.classify(0.6f, 0.7f, 0.5f, 0.2f))
        assertEquals(Tile.ENCHANTED, BiomeSystems.classify(0.6f, 0.7f, 0.5f, 0.8f))
        assertEquals(Tile.MAPLE, BiomeSystems.classify(0.45f, 0.6f, 0.5f, 0.5f))
        assertEquals(Tile.CELESTIAL, BiomeSystems.classify(0.5f, 0.5f, 0.005f, 0.5f))
        assertEquals(Tile.INFERNAL, BiomeSystems.classify(0.7f, 0.2f, 0.02f, 0.5f))
        assertEquals(Tile.CORRUPTED, BiomeSystems.classify(0.5f, 0.2f, 0.04f, 0.5f))
        assertEquals(Tile.CRYSTAL, BiomeSystems.classify(0.6f, 0.5f, 0.07f, 0.5f))
        assertEquals(Tile.WASTELAND, BiomeSystems.classify(0.74f, 0.3f, 0.95f, 0.5f))
        assertEquals(Tile.BIRCH, BiomeSystems.classify(0.3f, 0.6f, 0.5f, 0.5f))
        assertEquals(Tile.FLOWER, BiomeSystems.classify(0.65f, 0.6f, 0.5f, 0.95f))
        assertEquals(Tile.CLOVER, BiomeSystems.classify(0.6f, 0.5f, 0.9f, 0.5f))
        assertEquals(Tile.GARLIC, BiomeSystems.classify(0.45f, 0.4f, 0.5f, 0.05f))
        assertEquals(Tile.LEMON, BiomeSystems.classify(0.72f, 0.6f, 0.5f, 0.5f))
        assertEquals(Tile.CANDY, BiomeSystems.classify(0.6f, 0.75f, 0.5f, 0.5f))
        assertEquals(Tile.ROCKLANDS, BiomeSystems.classify(0.25f, 0.3f, 0.5f, 0.5f))
        assertEquals(Tile.PARADOX, BiomeSystems.classify(0.5f, 0.5f, 0.015f, 0.5f))
        assertEquals(Tile.SINGULARITY, BiomeSystems.classify(0.5f, 0.8f, 0.02f, 0.5f))
    }

    @Test
    fun biomeEcologyChangesMovementFertilityAndQiAffinity() {
        assertTrue(BiomeSystems.isFertile(Tile.JUNGLE))
        assertTrue(BiomeSystems.isFertile(Tile.MAPLE))
        assertTrue(!BiomeSystems.isFertile(Tile.WASTELAND))
        assertTrue(BiomeSystems.movementMultiplier(Tile.SWAMP) < BiomeSystems.movementMultiplier(Tile.GRASS))
        assertTrue(BiomeSystems.qiAffinity(Tile.CELESTIAL) > BiomeSystems.qiAffinity(Tile.GRASS))
        assertTrue(BiomeSystems.environmentalHazard(Tile.INFERNAL) > BiomeSystems.environmentalHazard(Tile.PERMAFROST))
        assertTrue(BiomeSystems.hazardMultiplier(Tile.SWAMP, "crocodile") < BiomeSystems.hazardMultiplier(Tile.SWAMP, "deer"))
        assertTrue(BiomeSystems.hazardMultiplier(Tile.INFERNAL, "dragon") < BiomeSystems.hazardMultiplier(Tile.INFERNAL, "deer"))
        assertTrue(BiomeSystems.hazardMultiplier(Tile.TUMOR, "tumor") < BiomeSystems.hazardMultiplier(Tile.TUMOR, "deer"))
        assertEquals("Emerald Rainforest", SubspeciesSystems.terrainName(Tile.JUNGLE))
        assertEquals("Spirit Grove", SubspeciesSystems.terrainName(Tile.SPIRIT_GROVE))
        assertTrue(BiomeSystems.treeKind(Tile.JUNGLE) >= 0)
    }

    @Test
    fun biomeSpreadUsesGrowthStrengthAndRareEqualStrengthFronts() {
        assertTrue(BiomeSystems.winsSpread(Tile.JUNGLE, Tile.GRASS, 6, 4, 0.9f))
        assertTrue(!BiomeSystems.winsSpread(Tile.JUNGLE, Tile.GRASS, 1, 5, 0.01f))
        assertTrue(BiomeSystems.winsSpread(Tile.MAPLE, Tile.GRASS, 2, 2, 0.04f))
        assertTrue(!BiomeSystems.winsSpread(Tile.MAPLE, Tile.GRASS, 2, 2, 0.5f))
        assertTrue(!BiomeSystems.winsSpread(Tile.JUNGLE, Tile.DEEP, 6, 4, 0f))
        assertTrue(!BiomeSystems.winsSpread(Tile.JUNGLE, Tile.MOUNTAIN, 6, 4, 0f))
        assertTrue(!BiomeSystems.winsSpread(Tile.TUMOR, Tile.GRASS, 6, 4, 0f))
        assertTrue(!BiomeSystems.winsSpread(Tile.SAND, Tile.GRASS, 6, 4, 0f))
        assertTrue(!BiomeSystems.winsSpread(Tile.HILLS, Tile.GRASS, 6, 4, 0f))
    }

    @Test
    fun everyBiomeFaunaReferenceExistsAndLegacySpeciesIdsRemainStable() {
        assertEquals(0, Sp.HUMAN.id)
        assertEquals(18, Sp.DRAGON.id)
        assertEquals(Sp.DRAGON.id + 1, Sp.MONKEY.id)
        assertEquals(Sp.CROCODILE.id + 1, Sp.TUMOR.id)
        assertEquals("tumor", BiomeSystems.spawnerCreature(Tile.TUMOR))
        assertEquals("biomass", BiomeSystems.spawnerCreature(Tile.BIOMASS))
        assertEquals("pumpkin", BiomeSystems.spawnerCreature(Tile.PUMPKIN))
        assertEquals("cyborg", BiomeSystems.spawnerCreature(Tile.CYBER))
        assertEquals("wisp", BiomeSystems.spawnerCreature(Tile.SPIRIT_GROVE))
        for (biome in BiomeSystems.ALL) {
            for (key in BiomeSystems.herbivores(biome.tile) + BiomeSystems.predators(biome.tile)) {
                assertTrue("unknown fauna $key in ${biome.name}", Sp.byKey(key) != null)
            }
        }
    }

    @Test
    fun newFaunaHaveDistinctGeneratedPixelSprites() {
        val newFauna = listOf(Sp.MONKEY, Sp.SNAKE, Sp.FROG, Sp.BUFFALO, Sp.HYENA,
            Sp.PENGUIN, Sp.UNICORN, Sp.FAIRY, Sp.SCORPION, Sp.CROCODILE,
            Sp.TUMOR, Sp.BIOMASS, Sp.PUMPKIN, Sp.CYBORG, Sp.WISP)
        for (species in newFauna) {
            val sprite = CreatureGen.creature(species, 0, true)
            assertEquals(CreatureGen.N * CreatureGen.N, sprite.size)
            assertTrue("${species.key} sprite is empty", sprite.count { it != 0 } > 20)
        }
    }

    @Test
    fun worldGenerationIsSeededAndProducesMoreThanBaseTerrain() {
        val cfg = WorldConfig(sizeIndex = 0, populate = false)
        val a = WorldGen.generate(cfg.copyConfig(), 9137L)
        val b = WorldGen.generate(cfg.copyConfig(), 9137L)
        val c = WorldGen.generate(cfg.copyConfig(), 9138L)
        assertTrue(a.tiles.contentEquals(b.tiles))
        assertTrue(!a.tiles.contentEquals(c.tiles))
        assertTrue(a.tiles.any { it.toInt() >= Tile.SAVANNA })
    }

    @Test
    fun nativeSpeciesMoveMoreEfficientlyThroughTheirAdaptedBiomes() {
        assertTrue(BiomeSystems.speciesMovementMultiplier(Tile.JUNGLE, "monkey") >
            BiomeSystems.speciesMovementMultiplier(Tile.JUNGLE, "deer"))
        assertTrue(BiomeSystems.speciesMovementMultiplier(Tile.SWAMP, "crocodile") >
            BiomeSystems.speciesMovementMultiplier(Tile.SWAMP, "rabbit"))
        assertTrue(BiomeSystems.speciesMovementMultiplier(Tile.PERMAFROST, "penguin") >
            BiomeSystems.speciesMovementMultiplier(Tile.PERMAFROST, "deer"))
        assertTrue(BiomeSystems.speciesMovementMultiplier(Tile.INFERNAL, "dragon") >
            BiomeSystems.speciesMovementMultiplier(Tile.INFERNAL, "rabbit"))
        assertTrue(BiomeSystems.speciesMovementMultiplier(Tile.GRASS, "deer") in 0.9f..1.1f)
        assertTrue(BiomeSystems.speciesMovementMultiplier(Tile.JUNGLE, "deer") > 0f)
        assertTrue(BiomeSystems.speciesMovementMultiplier(Tile.INFERNAL, "rabbit") > 0f)
    }

    @Test
    fun wildlifeCarryingCapacityIncludesHarshNativeHabitatsAndExcludesSpawnerTiles() {
        assertTrue(BiomeSystems.wildlifeSuitability(Tile.PERMAFROST) > 0.5f)
        assertTrue(BiomeSystems.wildlifeSuitability(Tile.ARCANE_DESERT) > 0.5f)
        assertTrue(BiomeSystems.wildlifeSuitability(Tile.ROCKLANDS) > 0.5f)
        assertTrue(BiomeSystems.wildlifeSuitability(Tile.JUNGLE) > BiomeSystems.wildlifeSuitability(Tile.WASTELAND))
        assertEquals(0f, BiomeSystems.wildlifeSuitability(Tile.TUMOR), 0f)
        assertEquals(0f, BiomeSystems.wildlifeSuitability(Tile.CYBER), 0f)
        assertEquals(0f, BiomeSystems.wildlifeSuitability(Tile.DEEP), 0f)
    }
}
