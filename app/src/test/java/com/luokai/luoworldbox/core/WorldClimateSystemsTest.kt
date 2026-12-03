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
    @Test
    fun regionalPhenomenaAreSeedStableAndUseKnownClimateStates() {
        val a = world(445566L)
        val b = world(445566L)
        a.time = 81.0
        b.time = 81.0
        for (y in 0 until a.h step 4) {
            for (x in 0 until a.w step 4) {
                assertEquals(
                    WorldClimateSystems.phenomenonAt(a, x, y),
                    WorldClimateSystems.phenomenonAt(b, x, y)
                )
            }
        }
        assertTrue(ClimatePhenomenon.values().isNotEmpty())
    }

    @Test
    fun regionalPhenomenaNeverPushHarvestOutsideSafeBounds() {
        val w = world(998877L)
        for (time in listOf(0.0, 36.0, 72.0, 144.0, 360.0)) {
            w.time = time
            for (y in 0 until w.h step 8) {
                for (x in 0 until w.w step 8) {
                    assertTrue(
                        WorldClimateSystems.harvestMultiplier(w, x, y) in 0.5f..1.35f
                    )
                }
            }
        }
    }

    @Test
    fun atlasReportsRegionalPhenomena() {
        val w = world()
        assertTrue(WorldClimateSystems.atlasSummary(w).contains("Regional phenomenon"))
    }

    @Test
    fun volcanicAshSoilProvidesAStableHarvestBonus() {
        assertEquals(1.12f, WorldClimateSystems.volcanicSoilMultiplier(Tile.SOIL, 2), 0f)
        assertEquals(1.12f, WorldClimateSystems.volcanicSoilMultiplier(Tile.SOIL, 8), 0f)
        assertEquals(1f, WorldClimateSystems.volcanicSoilMultiplier(Tile.SOIL, 1), 0f)
        assertEquals(1f, WorldClimateSystems.volcanicSoilMultiplier(Tile.GRASS, 8), 0f)
    }

    @Test
    fun volcanicSoilHarvestRemainsWithinGlobalBounds() {
        val ordinaryWorld = world(556677L)
        val ashWorld = world(556677L)
        ordinaryWorld.time = 36.0
        ashWorld.time = 36.0
        val center = 20 * ashWorld.w + 20
        ordinaryWorld.tiles[center] = Tile.SOIL.toByte()
        ashWorld.tiles[center] = Tile.SOIL.toByte()
        ashWorld.tiles[center - 1] = Tile.ROCKLANDS.toByte()
        ashWorld.tiles[center + 1] = Tile.MOUNTAIN.toByte()
        val ordinary = WorldClimateSystems.harvestMultiplier(ordinaryWorld, 20, 20)
        val ashRich = WorldClimateSystems.harvestMultiplier(ashWorld, 20, 20)
        assertTrue(ashRich > ordinary)
        assertTrue(ashRich in 0.5f..1.35f)
    }

}
