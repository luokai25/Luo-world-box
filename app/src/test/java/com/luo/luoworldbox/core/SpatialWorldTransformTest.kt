package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SpatialWorldTransformTest {
    @Test fun topDownCenterProjectsToViewportCenterAndPicksSameTile() {
        val transform = SpatialWorldTransform(Camera3DState(16f, 12f, zoom = 10f), 320f, 240f)
        val point = transform.project(16f, 12f)
        assertEquals(160f, point.x, 0.0001f)
        assertEquals(120f, point.y, 0.0001f)
        assertEquals(SpatialTileHit(16, 12), transform.tileAtScreen(point.x, point.y))
    }

    @Test fun angledYawAndPitchStillRoundTripToTheCorrectTile() {
        val transform = SpatialWorldTransform(Camera3DState(41.5f, 22.25f, 127f, 37f, 8f), 1080f, 1920f)
        val point = transform.project(53.25f, 39.75f)
        assertEquals(SpatialTileHit(53, 39), transform.tileAtScreen(point.x, point.y))
    }

    @Test fun tileCornersHaveStableGroundFootprintAtDifferentElevations() {
        val transform = SpatialWorldTransform(Camera3DState(0f, 0f, pitchDegrees = 35f, zoom = 12f), 500f, 500f)
        val high = transform.tileCorners(2, 3, 1.5f)
        val ground = transform.tileCorners(2, 3, 0f)
        assertEquals(4, high.size)
        for (i in high.indices) assertEquals(high[i].x, ground[i].x, 0.0001f)
    }
}
