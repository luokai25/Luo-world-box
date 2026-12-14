package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HydrologySystemsTest {
    @Test
    fun routesWaterTowardTheSteepestLowerNeighbor() {
        val heights = IntArray(9) { 5 }
        heights[1] = 4
        heights[5] = 3
        assertEquals(5, HydrologySystems.downstreamIndex(heights))
    }

    @Test
    fun diagonalDistanceIsIncludedWhenComparingGradients() {
        val heights = IntArray(9) { 5 }
        heights[5] = 3
        heights[0] = 2
        assertEquals(0, HydrologySystems.downstreamIndex(heights))
    }

    @Test
    fun localSinksAndInvalidNeighborhoodsDoNotInventAFlowRoute() {
        assertEquals(-1, HydrologySystems.downstreamIndex(IntArray(9) { 5 }))
        assertEquals(-1, HydrologySystems.downstreamIndex(intArrayOf(1, 2, 3)))
        assertEquals(0f, HydrologySystems.steepestSlope(IntArray(9) { 5 }), 0f)
    }
}
