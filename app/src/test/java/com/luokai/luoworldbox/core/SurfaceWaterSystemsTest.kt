package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SurfaceWaterSystemsTest {
    @Test
    fun downstreamRoutingUsesSteepestGradientAndMapBounds() {
        val heights = IntArray(9) { 5 }
        heights[1] = 4
        heights[5] = 2
        assertEquals(5, SurfaceWaterSystems.downstreamCell(3, 3, 4, heights))
        assertEquals(-1, SurfaceWaterSystems.downstreamCell(1, 1, 0, heights))
    }

    @Test
    fun hydraulicHeadRoutesPooledWaterAcrossFlatGround() {
        val elevations = IntArray(9) { 1 }
        val depths = FloatArray(9)
        depths[4] = 1.4f
        assertEquals(1, SurfaceWaterSystems.downstreamSurfaceCell(3, 3, 4, elevations, depths))
    }

    @Test
    fun hydraulicTransferUsesTerrainAndWaterHeadTogether() {
        // Equal water depths still flow downhill when the destination terrain is lower.
        assertEquals(0.18f, SurfaceWaterSystems.hydraulicTransferAmount(2, 0, 1f, 1f), 0.0001f)
        // A pooled source also spreads over flat terrain toward a lower water surface.
        assertEquals(0.18f, SurfaceWaterSystems.hydraulicTransferAmount(1, 1, 1.5f, 0f), 0.0001f)
    }

    @Test
    fun hydraulicTransferIsConservativeAndPreservesWaterBodyFloor() {
        assertEquals(0f, SurfaceWaterSystems.hydraulicTransferAmount(0, 2, 1f, 0f), 0.0001f)
        assertEquals(0f, SurfaceWaterSystems.hydraulicTransferAmount(2, 0, 1f, 1f, 1f), 0.0001f)
        assertEquals(0.05f, SurfaceWaterSystems.hydraulicTransferAmount(2, 0, 0.05f, 0f), 0.0001f)
        assertEquals(0f, SurfaceWaterSystems.hydraulicTransferAmount(2, 0, Float.NaN, 0f), 0.0001f)
    }

    @Test
    fun hydraulicRoutingRejectsInvalidOrNonFiniteDepths() {
        val heights = IntArray(9) { 1 }
        val depths = FloatArray(9)
        depths[4] = Float.NaN
        assertEquals(-1, SurfaceWaterSystems.downstreamSurfaceCell(3, 3, 4, heights, depths))
        assertEquals(-1, SurfaceWaterSystems.downstreamSurfaceCell(3, 3, 4, heights, FloatArray(2)))
    }

    @Test
    fun flatAndUphillCellsHaveNoDownstreamRoute() {
        assertEquals(-1, SurfaceWaterSystems.downstreamCell(3, 3, 4, IntArray(9) { 3 }))
        val uphill = IntArray(9) { 5 }.also { it[4] = 2 }
        assertEquals(-1, SurfaceWaterSystems.downstreamCell(3, 3, 4, uphill))
    }

    @Test
    fun invalidIndicesAndNeighborhoodsAreRejected() {
        assertEquals(-1, SurfaceWaterSystems.downstreamCell(3, 3, -1, IntArray(9)))
        assertEquals(-1, SurfaceWaterSystems.downstreamCell(3, 3, 4, IntArray(4)))
    }
    @Test
    fun surfaceOverlayColorRespondsToDepthWithoutChangingTerrainColorAtZeroDepth() {
        val base = 0xFF779955.toInt()
        assertEquals(base, TileRender.surfaceWaterTint(base, 0f, 0))
        val wet = TileRender.surfaceWaterTint(base, 2f, 0)
        assertEquals(0xFF, wet ushr 24 and 0xFF)
        assert(wet != base)
    }

    @Test
    fun cropYieldFallsDuringDroughtAndWaterlogging() {
        val dry = SurfaceWaterSystems.cropYieldMultiplier(0.05f)
        val healthy = SurfaceWaterSystems.cropYieldMultiplier(0.62f)
        val waterlogged = SurfaceWaterSystems.cropYieldMultiplier(0.98f)
        assert(dry < healthy)
        assert(waterlogged < healthy)
        assert(healthy in 0.9f..1.12f)
    }

    @Test
    fun cropYieldMultiplierIsBoundedForInvalidExtremes() {
        assertEquals(0.48f, SurfaceWaterSystems.cropYieldMultiplier(-5f), 0.0001f)
        assertEquals(0.903f, SurfaceWaterSystems.cropYieldMultiplier(5f), 0.0001f)
    }

    @Test
    fun biomeSpreadRespondsToLocalSoilMoisture() {
        val dryJungle = SurfaceWaterSystems.biomeSpreadMultiplier(Tile.JUNGLE, 0.05f)
        val wetJungle = SurfaceWaterSystems.biomeSpreadMultiplier(Tile.JUNGLE, 0.9f)
        val dryDesert = SurfaceWaterSystems.biomeSpreadMultiplier(Tile.SAND, 0.05f)
        val wetDesert = SurfaceWaterSystems.biomeSpreadMultiplier(Tile.SAND, 0.9f)
        assert(wetJungle > dryJungle)
        assert(dryDesert > wetDesert)
    }

    @Test
    fun biomeSpreadMultiplierRemainsBounded() {
        for (tile in listOf(Tile.JUNGLE, Tile.FOREST, Tile.GRASS, Tile.SAND)) {
            for (moisture in listOf(-1f, 0f, 0.5f, 1f, 2f)) {
                val factor = SurfaceWaterSystems.biomeSpreadMultiplier(tile, moisture)
                assert(factor in 0.22f..1.18f)
            }
        }
    }

    @Test
    fun surfaceWaterCoolsLavaIntoRock() {
        assertEquals(Tile.LAVA, SurfaceWaterSystems.lavaCoolingTarget(Tile.LAVA, 0.2f))
        assertEquals(Tile.HILLS, SurfaceWaterSystems.lavaCoolingTarget(Tile.LAVA, 0.6f))
        assertEquals(Tile.ROCKLANDS, SurfaceWaterSystems.lavaCoolingTarget(Tile.LAVA, 1.2f))
        assertEquals(Tile.LAVA, SurfaceWaterSystems.lavaCoolingTarget(Tile.LAVA, Float.NaN))
        assertEquals(Tile.GRASS, SurfaceWaterSystems.lavaCoolingTarget(Tile.GRASS, 2f))
    }

    @Test
    fun persistentFloodingCreatesWetlandsOnlyOnSuitableGround() {
        assertEquals(Tile.SWAMP, SurfaceWaterSystems.wetlandConversionTarget(Tile.GRASS, 1.8f, 0.9f))
        assertEquals(Tile.SWAMP, SurfaceWaterSystems.wetlandConversionTarget(Tile.SOIL, 1.6f, 0.85f))
        assertEquals(Tile.FIELD, SurfaceWaterSystems.wetlandConversionTarget(Tile.FIELD, 2f, 1f))
        assertEquals(Tile.FOREST, SurfaceWaterSystems.wetlandConversionTarget(Tile.FOREST, 2f, 1f))
        assertEquals(Tile.GRASS, SurfaceWaterSystems.wetlandConversionTarget(Tile.GRASS, 0.8f, 1f))
        assertEquals(Tile.GRASS, SurfaceWaterSystems.wetlandConversionTarget(Tile.GRASS, 2f, 0.5f))
    }

    @Test
    fun floodwaterSlowsGroundMovementWithinSafeBounds() {
        assertEquals(1f, SurfaceWaterSystems.movementMultiplier(0f), 0.0001f)
        assert(SurfaceWaterSystems.movementMultiplier(0.5f) < 1f)
        assert(SurfaceWaterSystems.movementMultiplier(2f) < SurfaceWaterSystems.movementMultiplier(0.5f))
        assert(SurfaceWaterSystems.movementMultiplier(Float.NaN) == 1f)
        assert(SurfaceWaterSystems.movementMultiplier(100f) >= 0.48f)
    }

}
