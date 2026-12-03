package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldClimateSystemsTest {
    private fun world(seed: Long = 731L): World =
        World(64, 64, seed).also { it.tiles.fill(Tile.GRASS.toByte()) }

    @Test
    fun northernAndSouthernHemispheresHaveOppositeSeasons() {
        val w = world()
        w.time = 0.0
        assertEquals(WorldSeason.SPRING, WorldClimateSystems.seasonAt(w, 8))
        assertEquals(WorldSeason.AUTUMN, WorldClimateSystems.seasonAt(w, 56))
        w.time = 3.0
        assertEquals(WorldSeason.SUMMER, WorldClimateSystems.seasonAt(w, 8))
        assertEquals(WorldSeason.WINTER, WorldClimateSystems.seasonAt(w, 56))
        w.time = 9.0
        assertEquals(WorldSeason.WINTER, WorldClimateSystems.seasonAt(w, 8))
        assertEquals(WorldSeason.SUMMER, WorldClimateSystems.seasonAt(w, 56))
    }

    @Test
    fun regionalWeatherIsSeedStableAndBounded() {
        val a = world(9123L)
        val b = world(9123L)
        a.time = 45.0
        b.time = 45.0
        assertEquals(WorldClimateSystems.sampleAt(a, 19, 27), WorldClimateSystems.sampleAt(b, 19, 27))
        val sample = WorldClimateSystems.sampleAt(a, 19, 27)
        assertTrue(sample.temperature in 0f..1f)
        assertTrue(sample.moisture in 0f..1f)
    }

    @Test
    fun harvestAndGrowthRespondToSeasonAndWeatherWithoutExtremeMultipliers() {
        val w = world()
        w.time = 0.0
        val spring = WorldClimateSystems.harvestMultiplier(w, 10, 10)
        w.time = 9.0
        val winter = WorldClimateSystems.harvestMultiplier(w, 10, 10)
        assertTrue(spring > winter)
        assertTrue(spring in 0.5f..1.35f)
        assertTrue(winter in 0.5f..1.35f)
        assertTrue(WorldClimateSystems.growthMultiplier(w) in 0.65f..1.2f)
    }

    @Test
    fun seasonalAndExtremeWeatherHazardsRespectSpeciesAdaptation() {
        val w = world()
        w.time = 9.0
        assertTrue(WorldClimateSystems.creatureHazard(w, Tile.GRASS, "deer", 8, 8) > 0f)
        assertEquals(0f, WorldClimateSystems.creatureHazard(w, Tile.GRASS, "wolf", 8, 8), 0.000001f)
        w.tiles[8 * w.w + 8] = Tile.SAND.toByte()
        w.time = 3.0
        assertTrue(WorldClimateSystems.creatureHazard(w, Tile.SAND, "deer", 8, 8) >= 0f)
    }

    @Test
    fun atlasClimateReportContainsSeasonAndWorldImpact() {
        val w = world()
        val text = WorldClimateSystems.atlasSummary(w)
        assertTrue(text.contains("Local season"))
        assertTrue(text.contains("Current weather"))
        assertTrue(text.contains("save/load"))
    }
}
