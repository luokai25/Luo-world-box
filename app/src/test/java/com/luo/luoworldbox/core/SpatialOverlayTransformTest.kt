package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SpatialOverlayTransformTest {
    @Test fun legacyOverlayCoordinatesMatchSpatialGroundProjection() {
        val camera = Camera3DState(
            centerX = 41f, centerY = 27f, yawDegrees = 37f, pitchDegrees = 49f, zoom = 11f
        )
        val transform = SpatialWorldTransform(camera, 900f, 700f)
        val affine = transform.overlayTransform()
        val worldPoints = listOf(0f to 0f, 41f to 27f, 63.5f to 18.25f, 120f to 95f)

        for ((worldX, worldY) in worldPoints) {
            val legacyScreenX = 450f + (worldX - camera.centerX) * camera.zoom
            val legacyScreenY = 350f + (worldY - camera.centerY) * camera.zoom
            val overlayPoint = affine.project(legacyScreenX, legacyScreenY)
            val expected = transform.project(worldX, worldY)
            assertEquals(expected.x, overlayPoint.x, 0.0002f)
            assertEquals(expected.y, overlayPoint.y, 0.0002f)
        }
    }

    @Test fun topDownOverlayTransformIsIdentity() {
        val transform = SpatialWorldTransform(Camera3DState(0f, 0f), 600f, 800f)
        val point = transform.overlayTransform().project(172f, 293f)
        assertEquals(172f, point.x, 0.0001f)
        assertEquals(293f, point.y, 0.0001f)
    }
}
