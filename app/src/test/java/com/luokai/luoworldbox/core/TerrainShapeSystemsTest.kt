package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TerrainShapeSystemsTest {
    @Test
    fun continentOffsetIsCenteredAndBounded() {
        assertEquals(0f, TerrainShapeSystems.continentOffset(0.5f), 0.00001f)
        assertEquals(-0.085f, TerrainShapeSystems.continentOffset(0f), 0.00001f)
        assertEquals(0.085f, TerrainShapeSystems.continentOffset(1f), 0.00001f)
    }

    @Test
    fun ridgeSpinesRaiseHighlandsButLeaveLowlandsAndRidgeGapsAlone() {
        assertEquals(0f, TerrainShapeSystems.ridgeContribution(0.5f, 0.4f), 0.00001f)
        assertEquals(0f, TerrainShapeSystems.ridgeContribution(0f, 0.95f), 0.00001f)
        assertEquals(0f, TerrainShapeSystems.ridgeContribution(1f, 0.95f), 0.00001f)
        val peak = TerrainShapeSystems.ridgeContribution(0.5f, 0.95f)
        assertTrue(peak > 0.08f)
        assertTrue(peak <= 0.085f)
    }
}
