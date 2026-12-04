package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatialWorldSceneBuilderTest {
    @Test fun sceneCombinesVisibleTerrainAndFloatingIslandsInOneCameraSpace() {
        val camera = Camera3DState(8f, 8f, pitchDegrees = 42f, zoom = 12f)
        val scene = SpatialWorldSceneBuilder.build(
            worldWidth = 16, worldHeight = 16, worldSeed = 1234L,
            camera = camera, viewportWidth = 800f, viewportHeight = 600f,
            timeSeconds = 4.0,
            islands = listOf(SpatialIslandInput(3, 8f, 6f, 3f, 9f))
        ) { x, y -> if (x in 0..15 && y in 0..15) 3 else 0 }

        assertTrue(scene.terrain.quads.isNotEmpty())
        assertEquals(1, scene.islands.size)
        assertEquals(3, scene.islands.single().id)
        assertEquals(24, scene.islands.single().geometry.topRing.size)
    }

    @Test fun islandAltitudeAnimationChangesOnlyIslandGeometryNotTerrainSamples() {
        val args = Triple(9f, 9f, 8f)
        fun build(time: Double) = SpatialWorldSceneBuilder.build(
            18, 18, 55L, Camera3DState(9f, 9f, pitchDegrees = 40f, zoom = 10f),
            600f, 600f, time,
            listOf(SpatialIslandInput(5, args.first, args.second, 3f, args.third))
        ) { _, _ -> 3 }

        val early = build(0.0)
        val later = build(2.0)
        assertEquals(early.terrain, later.terrain)
        assertNotEquals(
            early.islands.single().geometry.topRing,
            later.islands.single().geometry.topRing
        )
    }
}
