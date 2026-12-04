package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatialLightingTest {
    @Test fun daylightControlsTerrainAndIslandIllumination() {
        val day = SpatialLighting.sample(100.0, 0f)
        val night = SpatialLighting.sample(100.0, 1f)
        assertEquals(1f, day.terrainTopIntensity, 0.0001f)
        assertEquals(0.55f, night.terrainTopIntensity, 0.0001f)
        assertTrue(day.islandTopIntensity > night.islandTopIntensity)
        assertTrue(day.islandSideIntensity > night.islandSideIntensity)
    }

    @Test fun cliffFacesReceiveDirectionalLighting() {
        val light = SpatialLightingState(daylight = 1f, sunAngleRadians = 0f)
        val east = light.cliffIntensity(SpatialTerrainFace.Direction.EAST)
        val west = light.cliffIntensity(SpatialTerrainFace.Direction.WEST)
        assertTrue(east > west)
        assertTrue(east in 0.24f..0.86f)
        assertTrue(west in 0.24f..0.86f)
    }

    @Test fun lightingIsDeterministicAndBoundedAtNightAndDay() {
        val first = SpatialLighting.sample(123.5, 0.4f)
        val second = SpatialLighting.sample(123.5, 0.4f)
        assertEquals(first, second)
        for (direction in SpatialTerrainFace.Direction.values()) {
            val intensity = first.cliffIntensity(direction)
            assertTrue(intensity in 0.24f..0.86f)
        }
    }
}
