package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WorldViewTransformTest {
    @Test fun legacyProjectionExactlyPreservesTheOriginalTopDownMapping() {
        val transform = WorldViewTransform.legacy(24f, 18f, 6f, 400f, 800f)
        val point = transform.project(30f, 20f)
        assertEquals(236f, point.x, 0.0001f)
        assertEquals(412f, point.y, 0.0001f)
        val ground = transform.unprojectGround(point.x, point.y)
        assertEquals(30f, ground.x, 0.0001f)
        assertEquals(20f, ground.y, 0.0001f)
    }

    @Test fun legacyScreenToTileUsesFloorForNegativeCoordinates() {
        val transform = WorldViewTransform.legacy(0f, 0f, 10f, 200f, 200f)
        assertEquals(SpatialTileHit(-1, -1), transform.tileAtScreen(99f, 99f))
    }

    @Test fun spatialFactoryUsesTheFreeOrbitProjectionAndPicking() {
        val camera = Camera3DState(31f, 17f, yawDegrees = 42f, pitchDegrees = 34f, zoom = 9f)
        val transform = WorldViewTransform.spatial(camera, 720f, 1280f)
        val screen = transform.project(45.5f, 29.25f, 0f)
        assertEquals(SpatialTileHit(45, 29), transform.tileAtScreen(screen.x, screen.y))
    }
}
