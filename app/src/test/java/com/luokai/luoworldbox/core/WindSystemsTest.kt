package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WindSystemsTest {
    @Test
    fun fireSpreadFollowsWindDirection() {
        val wind = WindSample(0.8f, 0f)
        val downwind = WindSystems.fireSpreadMultiplier(wind, 1, 0)
        val upwind = WindSystems.fireSpreadMultiplier(wind, -1, 0)
        val crosswind = WindSystems.fireSpreadMultiplier(wind, 0, 1)
        assertTrue(downwind > crosswind)
        assertTrue(crosswind > upwind)
        assertTrue(downwind <= 2.55f && upwind >= 0.18f)
    }

    @Test
    fun calmWindDoesNotBiasFireSpread() {
        assertEquals(1f, WindSystems.fireSpreadMultiplier(WindSample(0f, 0f), 1, 0), 0.0001f)
    }
}
