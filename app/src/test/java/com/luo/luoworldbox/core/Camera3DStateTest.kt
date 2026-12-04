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

    @Test fun namedPresetsChangeViewWithoutMovingTargetOrChangingZoom() {
        val camera = Camera3DState(12f, 18f, 130f, 33f, 12f)
        val isometric = camera.withPreset(SpatialCameraPreset.ISOMETRIC)
        assertEquals(12f, isometric.centerX, 0f)
        assertEquals(18f, isometric.centerY, 0f)
        assertEquals(12f, isometric.zoom, 0f)
        assertEquals(45f, isometric.yawDegrees, 0f)
        assertEquals(55f, isometric.pitchDegrees, 0f)

        val horizon = camera.withPreset(SpatialCameraPreset.HORIZON)
        assertEquals(28f, horizon.pitchDegrees, 0f)
    }

    @Test fun focusMovesTargetAndClampsInspectionZoom() {
        val focused = Camera3DState(1f, 2f, zoom = 8f).focusOn(80f, 45f, 200f)
        assertEquals(80f, focused.centerX, 0f)
        assertEquals(45f, focused.centerY, 0f)
        assertEquals(Camera3DState.MAX_ZOOM, focused.zoom, 0f)
    }

    @Test fun interpolationUsesShortestYawArcAndClampsFraction() {
        val start = Camera3DState(0f, 0f, yawDegrees = 359f, pitchDegrees = 90f, zoom = 4f)
        val end = Camera3DState(10f, 20f, yawDegrees = 1f, pitchDegrees = 30f, zoom = 8f)
        val halfway = start.interpolateTo(end, 0.5f)
        assertEquals(5f, halfway.centerX, 0f)
        assertEquals(10f, halfway.centerY, 0f)
        assertEquals(0f, halfway.yawDegrees, 0.001f)
        assertEquals(60f, halfway.pitchDegrees, 0f)
        assertEquals(6f, halfway.zoom, 0f)
        assertEquals(end, start.interpolateTo(end, 2f))
    }

    @Test fun topDownResetKeepsWorldTargetAndZoom() {
        val camera = Camera3DState(12f, 18f, 130f, 33f, 12f).topDown()
        assertEquals(12f, camera.centerX, 0f)
        assertEquals(18f, camera.centerY, 0f)
        assertEquals(12f, camera.zoom, 0f)
        assertEquals(0f, camera.yawDegrees, 0f)
        assertEquals(90f, camera.pitchDegrees, 0f)
    }
}
