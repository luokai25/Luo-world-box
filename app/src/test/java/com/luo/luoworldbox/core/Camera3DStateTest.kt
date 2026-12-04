package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Camera3DStateTest {
    @Test fun topDownProjectionMatchesExistingFlatMapCoordinates() {
        val camera = Camera3DState(40f, 25f, zoom = 4f)
        val p = camera.project(42f, 28f, 9f, 800f, 600f)
        assertEquals(408f, p.x, 0.0001f)
        assertEquals(312f, p.y, 0.0001f)
    }

    @Test fun lowerPitchRevealsElevationAsVerticalScreenDisplacement() {
        val top = Camera3DState(0f, 0f, pitchDegrees = 90f, zoom = 10f)
        val angled = top.copy(pitchDegrees = 30f)
        val topGround = top.project(0f, 5f, 0f, 400f, 400f)
        val angledGround = angled.project(0f, 5f, 0f, 400f, 400f)
        val elevated = angled.project(0f, 5f, 4f, 400f, 400f)
        assertTrue(angledGround.y < topGround.y)
        assertTrue(elevated.y < angledGround.y)
    }

    @Test fun projectionAndGroundUnprojectionRoundTripAcrossYawAndPitch() {
        val camera = Camera3DState(71.25f, 32.5f, 137f, 38f, 6.5f)
        val screen = camera.project(82.5f, 49.25f, 0f, 1080f, 1920f)
        val world = camera.unprojectGround(screen.x, screen.y, 1080f, 1920f)
        assertEquals(82.5f, world.x, 0.0002f)
        assertEquals(49.25f, world.y, 0.0002f)
    }

    @Test fun orbitClampsPitchAndWrapsYaw() {
        val camera = Camera3DState(0f, 0f, 359f, 89f, 5f).orbit(20f, 300f)
        assertTrue(camera.yawDegrees in 0f..360f)
        assertEquals(Camera3DState.MIN_PITCH, camera.pitchDegrees, 0.0001f)
    }

    @Test fun anchoredZoomPreservesTheGroundPointUnderThePinch() {
        val camera = Camera3DState(30f, 40f, 45f, 55f, 5f)
        val x = 610f
        val y = 730f
        val before = camera.unprojectGround(x, y, 1080f, 1920f)
        val zoomed = camera.zoomAt(2.2f, x, y, 1080f, 1920f)
        val after = zoomed.unprojectGround(x, y, 1080f, 1920f)
        assertEquals(before.x, after.x, 0.0002f)
        assertEquals(before.y, after.y, 0.0002f)
    }

    @Test fun topDownResetKeepsWorldTargetAndZoom() {
        val camera = Camera3DState(12f, 18f, 130f, 33f, 12f).topDown()
        assertEquals(12f, camera.centerX, 0f)
        assertEquals(18f, camera.centerY, 0f)
        assertEquals(12f, camera.zoom, 0f)
        assertEquals(0f, camera.yawDegrees, 0f)
        assertEquals(90f, camera.pitchDegrees, 0f)
    }

    @Test fun projectionRoundTripsAtMinimumZoomAndShallowPitch() {
        val camera = Camera3DState(
            100f, 120f, yawDegrees = 213f,
            pitchDegrees = Camera3DState.MIN_PITCH,
            zoom = Camera3DState.MIN_ZOOM
        )
        val screen = camera.project(147f, 89f, 0f, 400f, 800f)
        val world = camera.unprojectGround(screen.x, screen.y, 400f, 800f)
        assertEquals(147f, world.x, 0.002f)
        assertEquals(89f, world.y, 0.002f)
    }

    @Test fun elevationProjectionAndInverseProjectionRoundTrip() {
        val camera = Camera3DState(40f, 70f, yawDegrees = 119f, pitchDegrees = 23f, zoom = 7f)
        val screen = camera.project(53.25f, 81.5f, 2.85f, 720f, 1280f)
        val world = camera.unprojectAtElevation(screen.x, screen.y, 2.85f, 720f, 1280f)
        assertEquals(53.25f, world.x, 0.0002f)
        assertEquals(81.5f, world.y, 0.0002f)
    }

    @Test fun wholeWorldFitCanZoomOutBelowOneTilePerPixel() {
        val zoom = SpatialCameraFit.zoomToFit(
            worldWidth = 2224,
            worldHeight = 2224,
            yawDegrees = 45f,
            pitchDegrees = 58f,
            viewportWidth = 393f,
            viewportHeight = 780f
        )
        assertTrue(zoom in Camera3DState.MIN_ZOOM..1f)
    }

    @Test fun wholeWorldFitAccountsForRotatedWorldBounds() {
        val axisAligned = SpatialCameraFit.zoomToFit(
            1000, 1000, 0f, 90f, 400f, 800f
        )
        val rotated = SpatialCameraFit.zoomToFit(
            1000, 1000, 45f, 90f, 400f, 800f
        )
        assertTrue(rotated < axisAligned)
    }
}
