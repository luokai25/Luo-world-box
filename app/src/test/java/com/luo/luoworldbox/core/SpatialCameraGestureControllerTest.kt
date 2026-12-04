package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatialCameraGestureControllerTest {
    @Test fun dragPansTheCameraWithoutChangingItsOrientation() {
        val controller = SpatialCameraGestureController(Camera3DState(20f, 30f, zoom = 10f))
        controller.beginDrag(100f, 100f)
        val next = controller.dragTo(120f, 110f)
        assertEquals(18f, next.centerX, 0.0001f)
        assertEquals(29f, next.centerY, 0.0001f)
        assertEquals(0f, next.yawDegrees, 0.0001f)
        assertEquals(90f, next.pitchDegrees, 0.0001f)
    }

    @Test fun orbitDragChangesYawAndPitchWithinCameraLimits() {
        val controller = SpatialCameraGestureController(Camera3DState(0f, 0f))
        controller.beginDrag(0f, 0f, orbit = true)
        val next = controller.dragTo(100f, 1000f)
        assertEquals(35f, next.yawDegrees, 0.0001f)
        assertEquals(Camera3DState.MIN_PITCH, next.pitchDegrees, 0.0001f)
    }

    @Test fun pinchZoomKeepsTheGroundAnchorUnderTheMovingMidpoint() {
        val initial = Camera3DState(50f, 40f, yawDegrees = 24f, pitchDegrees = 48f, zoom = 8f)
        val controller = SpatialCameraGestureController(initial)
        controller.beginPinch(300f, 400f, 100f, 800f, 1000f)
        val before = controller.camera.unprojectGround(300f, 400f, 800f, 1000f)
        val next = controller.pinchTo(320f, 410f, 150f)
        val after = next.unprojectGround(320f, 410f, 800f, 1000f)
        assertEquals(before.x, after.x, 0.0002f)
        assertEquals(before.y, after.y, 0.0002f)
        assertEquals(12f, next.zoom, 0.0001f)
        assertTrue(next.pitchDegrees in Camera3DState.MIN_PITCH..Camera3DState.MAX_PITCH)
    }

    @Test fun anchoredPinchRemainsStableAtLowestPitchAndZoomLimit() {
        val initial = Camera3DState(
            100f, 70f, yawDegrees = 215f,
            pitchDegrees = Camera3DState.MIN_PITCH, zoom = 2f
        )
        val controller = SpatialCameraGestureController(initial)
        controller.beginPinch(180f, 220f, 100f, 600f, 500f)
        val anchor = initial.unprojectGround(180f, 220f, 600f, 500f)
        val next = controller.pinchTo(205f, 245f, 10f)
        val recovered = next.unprojectGround(205f, 245f, 600f, 500f)
        assertEquals(Camera3DState.MIN_ZOOM, next.zoom, 0.0001f)
        assertEquals(anchor.x, recovered.x, 0.0005f)
        assertEquals(anchor.y, recovered.y, 0.0005f)
    }

    @Test fun orbitSensitivityCanBeAdjustedAndIsClampedToSafeBounds() {
        val controller = SpatialCameraGestureController(Camera3DState(0f, 0f))
        controller.orbitSensitivity = 0.1f
        controller.beginDrag(0f, 0f, orbit = true)
        assertEquals(10f, controller.dragTo(100f, 0f).yawDegrees, 0.0001f)

        controller.orbitSensitivity = 100f
        assertEquals(SpatialCameraGestureController.MAX_ORBIT_SENSITIVITY, controller.orbitSensitivity, 0f)
        controller.orbitSensitivity = -10f
        assertEquals(SpatialCameraGestureController.MIN_ORBIT_SENSITIVITY, controller.orbitSensitivity, 0f)
    }

    @Test fun endingGestureResetsDragAndPinchState() {
        val controller = SpatialCameraGestureController(Camera3DState(0f, 0f))
        controller.beginDrag(10f, 10f, orbit = true)
        controller.endGesture()
        controller.beginDrag(20f, 20f)
        val next = controller.dragTo(30f, 20f)
        assertEquals(90f, next.pitchDegrees, 0.0001f)
        assertEquals(0f, next.yawDegrees, 0.0001f)
        controller.endGesture()
    }

    @Test fun pinchZoomClampsAtMaximumWithoutProducingInvalidCameraState() {
        val controller = SpatialCameraGestureController(Camera3DState(0f, 0f, zoom = 90f))
        controller.beginPinch(200f, 200f, 10f, 400f, 400f)
        val next = controller.pinchTo(200f, 200f, 100f)
        assertEquals(Camera3DState.MAX_ZOOM, next.zoom, 0.0001f)
    }
}
