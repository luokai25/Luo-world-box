package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeologySystemsTest {
    @Test
    fun tectonicFieldIsStableForTheSameSeedAndCoordinates() {
        val a = GeologySystems.sampleAt(8123L, 256, 192, 117, 83)
        val b = GeologySystems.sampleAt(8123L, 256, 192, 117, 83)
        assertEquals(a, b)
    }

    @Test
    fun tectonicFieldChangesWhenTheWorldSeedChanges() {
        val a = GeologySystems.sampleAt(8123L, 256, 192, 117, 83)
        val b = GeologySystems.sampleAt(8124L, 256, 192, 117, 83)
        assertTrue(a != b)
    }

    @Test
    fun samplesExposeBoundedStressAndValidPlateIds() {
        for (y in 0 until 192 step 5) {
            for (x in 0 until 256 step 5) {
                val sample = GeologySystems.sampleAt(44L, 256, 192, x, y)
                assertTrue(sample.primaryPlate in 0..8)
                assertTrue(sample.secondaryPlate in -1..8)
                assertTrue(sample.stress in 0f..1f)
                assertTrue(sample.uplift in 0f..1f)
                assertTrue(GeologySystems.earthquakePotential(sample) in 0f..1f)
            }
        }
    }

    @Test
    fun invalidCoordinatesReturnNeutralGeology() {
        val sample = GeologySystems.sampleAt(1L, 64, 64, -1, 20)
        assertEquals(PlateBoundary.NONE, sample.boundary)
        assertEquals(0f, sample.stress, 0f)
        assertEquals(0f, GeologySystems.earthquakePotential(sample), 0f)
    }

    @Test
    fun convergentBoundariesAreTheOnlySourceOfUplift() {
        var found = false
        for (y in 0 until 128) {
            for (x in 0 until 128) {
                val sample = GeologySystems.sampleAt(99L, 128, 128, x, y)
                if (sample.boundary == PlateBoundary.CONVERGENT) {
                    found = true
                    assertEquals(sample.stress, sample.uplift, 0f)
                } else {
                    assertEquals(0f, sample.uplift, 0f)
                }
            }
        }
        assertTrue(found)
    }
    @Test
    fun mineralRichnessIsBoundedAndFaultsConcentrateDeposits() {
        val quiet = TectonicSample(0, 1, PlateBoundary.NONE, 0f, 0f)
        val transform = TectonicSample(0, 1, PlateBoundary.TRANSFORM, 1f, 0f)
        val divergent = TectonicSample(0, 1, PlateBoundary.DIVERGENT, 1f, 0f)
        val convergent = TectonicSample(0, 1, PlateBoundary.CONVERGENT, 1f, 1f)
        val base = GeologySystems.mineralRichnessMultiplier(quiet)
        assertEquals(1f, base, 0f)
        assertTrue(GeologySystems.mineralRichnessMultiplier(transform) > base)
        assertTrue(GeologySystems.mineralRichnessMultiplier(divergent) > base)
        assertTrue(GeologySystems.mineralRichnessMultiplier(convergent) >
            GeologySystems.mineralRichnessMultiplier(divergent))
        for (sample in listOf(quiet, transform, divergent, convergent)) {
            assertTrue(GeologySystems.mineralRichnessMultiplier(sample) in 1f..1.35f)
        }
    }

    @Test
    fun volcanicPotentialFollowsConvergentAndRiftBoundaries() {
        val convergent = TectonicSample(0, 1, PlateBoundary.CONVERGENT, 0.8f, 0.8f)
        val divergent = TectonicSample(0, 1, PlateBoundary.DIVERGENT, 0.8f, 0f)
        val transform = TectonicSample(0, 1, PlateBoundary.TRANSFORM, 1f, 0f)
        val quiet = TectonicSample(0, 1, PlateBoundary.NONE, 1f, 0f)
        assertTrue(GeologySystems.volcanicPotential(convergent) >
            GeologySystems.volcanicPotential(divergent))
        assertTrue(GeologySystems.volcanicPotential(divergent) > 0f)
        assertEquals(0f, GeologySystems.volcanicPotential(transform), 0f)
        assertEquals(0f, GeologySystems.volcanicPotential(quiet), 0f)
        assertTrue(GeologySystems.volcanicPotential(convergent) in 0f..1f)
    }

    @Test
    fun convergentUpliftGraduallyBuildsHillsAndMountains() {
        val strongUplift = TectonicSample(0, 1, PlateBoundary.CONVERGENT, 0.96f, 0.96f)
        assertEquals(Tile.HILLS, GeologySystems.evolveTerrain(Tile.GRASS, strongUplift, 0f, 0f))
        assertEquals(Tile.MOUNTAIN, GeologySystems.evolveTerrain(Tile.HILLS, strongUplift, 0f, 0f))
        assertEquals(Tile.GRASS, GeologySystems.evolveTerrain(Tile.GRASS, strongUplift, 0f, 0.9f))
    }

    @Test
    fun erosionWearsMountainsIntoHillsAndHillsIntoSoil() {
        val quiet = TectonicSample(0, 1, PlateBoundary.NONE, 0f, 0f)
        assertEquals(Tile.HILLS, GeologySystems.evolveTerrain(Tile.MOUNTAIN, quiet, 1f, 0f))
        assertEquals(Tile.SOIL, GeologySystems.evolveTerrain(Tile.HILLS, quiet, 1f, 0f))
        assertEquals(Tile.SAND, GeologySystems.evolveTerrain(Tile.SOIL, quiet, 1f, 0f))
        assertEquals(Tile.MOUNTAIN, GeologySystems.evolveTerrain(Tile.MOUNTAIN, quiet, 0f, 0f))
    }

    @Test
    fun nearbyWaterIncreasesSlopeErosionPressure() {
        val dryMountain = GeologySystems.erosionPressure(Tile.MOUNTAIN, 0)
        val coastalMountain = GeologySystems.erosionPressure(Tile.MOUNTAIN, 6)
        val flatGrass = GeologySystems.erosionPressure(Tile.GRASS, 6)
        assertTrue(coastalMountain > dryMountain)
        assertTrue(dryMountain > flatGrass)
        assertTrue(coastalMountain in 0f..1f)
    }

    @Test
    fun runoffIncreasesWithDownhillRelief() {
        val flat = GeologySystems.runoffPressure(Tile.HILLS, 2, 0)
        val steep = GeologySystems.runoffPressure(Tile.HILLS, 2, 6)
        assertTrue(steep > flat)
    }

    @Test
    fun runoffIsMaterialAwareAndBounded() {
        val rock = GeologySystems.runoffPressure(Tile.MOUNTAIN, 4, 8)
        val sand = GeologySystems.runoffPressure(Tile.SAND, 4, 8)
        assertTrue(rock > sand)
        assertTrue(GeologySystems.runoffPressure(Tile.GRASS, 8, 8) <= 1f)
    }


    @Test
    fun rainfallIncreasesRunoffOnSlopes() {
        val dry = GeologySystems.runoffPressure(Tile.HILLS, 0, 6)
        val rainy = GeologySystems.runoffPressure(Tile.HILLS, 0, 6, precipitation = 0.8f)
        assertTrue(rainy > dry)
    }

    @Test
    fun snowmeltAddsRunoffWithoutExceedingPhysicalBounds() {
        val dry = GeologySystems.runoffPressure(Tile.MOUNTAIN, 0, 8)
        val melt = GeologySystems.runoffPressure(Tile.MOUNTAIN, 0, 8, snowmelt = 0.9f)
        assertTrue(melt > dry)
        assertTrue(melt <= 1f)
    }

    @Test
    fun precipitationHasNoEffectOnFlatNonErodibleTerrain() {
        val dry = GeologySystems.runoffPressure(Tile.GRASS, 0, 0)
        val wet = GeologySystems.runoffPressure(Tile.GRASS, 0, 0, precipitation = 1f, snowmelt = 1f)
        assertEquals(dry, wet, 0.0001f)
    }

    @Test
    fun downhillReliefUsesSteepestGradientRatherThanNeighborCount() {
        val neighborhood = IntArray(9) { 5 }
        neighborhood[5] = 3
        neighborhood[7] = 1
        assertEquals(7, HydrologySystems.downstreamIndex(neighborhood))
        assertTrue(HydrologySystems.steepestSlope(neighborhood) > 0.6f)
    }

    @Test
    fun flatAndUphillNeighborhoodsHaveNoDownstreamRoute() {
        val flat = IntArray(9) { 4 }
        val uphillOnly = IntArray(9) { 5 }.also { it[4] = 3 }
        assertEquals(-1, HydrologySystems.downstreamIndex(flat))
        assertEquals(-1, HydrologySystems.downstreamIndex(uphillOnly))
        assertEquals(0f, HydrologySystems.steepestSlope(flat), 0f)
    }

    @Test
    fun strongerDownhillGradientRaisesRainfallRunoff() {
        val weak = GeologySystems.runoffPressure(
            Tile.HILLS, 0, 1, precipitation = 0.7f, downhillSlope = 0.2f
        )
        val steep = GeologySystems.runoffPressure(
            Tile.HILLS, 0, 1, precipitation = 0.7f, downhillSlope = 0.9f
        )
        assertTrue(steep > weak)
    }
}
