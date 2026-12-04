package com.luo.luoworldbox.core

import kotlin.math.max
import kotlin.math.hypot

/**
 * Stateful gesture adapter for the spatial camera.
 *
 * The host decides when a gesture is allowed to control the camera (for example,
 * only when the player is not painting or operating a dimensional tool). This
 * class owns only camera math and can therefore be tested without Android input.
 */
class SpatialCameraGestureController(initialCamera: Camera3DState) {
    var camera: Camera3DState = initialCamera.normalized()
        private set

    /** User-adjustable orbit response, in degrees per screen pixel. */
    var orbitSensitivity: Float = DEFAULT_ORBIT_SENSITIVITY
        set(value) {
            field = value.coerceIn(MIN_ORBIT_SENSITIVITY, MAX_ORBIT_SENSITIVITY)
        }

    private var dragX = 0f
    private var dragY = 0f
    private var dragOrbit = false
    private var pinchX = 0f
    private var pinchY = 0f
    private var pinchDistance = 1f
    private var pinchWidth = 1f
    private var pinchHeight = 1f

    fun beginDrag(screenX: Float, screenY: Float, orbit: Boolean = false) {
        dragX = screenX
        dragY = screenY
        dragOrbit = orbit
    }

    /** Updates a one-finger drag; orbit rotates, otherwise the camera pans. */
    fun dragTo(screenX: Float, screenY: Float): Camera3DState {
        val dx = screenX - dragX
        val dy = screenY - dragY
        camera = if (dragOrbit) camera.orbit(dx, dy, orbitSensitivity) else camera.panScreen(dx, dy)
        dragX = screenX
        dragY = screenY
        return camera
    }

    fun beginPinch(
        midpointX: Float,
        midpointY: Float,
        pointerDistance: Float,
        viewportWidth: Float,
        viewportHeight: Float
    ) {
        pinchX = midpointX
        pinchY = midpointY
        pinchDistance = max(1f, pointerDistance)
        pinchWidth = viewportWidth.coerceAtLeast(1f)
        pinchHeight = viewportHeight.coerceAtLeast(1f)
    }

    /**
     * Pinch zoom follows the fingers' midpoint while keeping the ground point
     * beneath that midpoint anchored as the zoom changes.
     */
    fun pinchTo(
        midpointX: Float,
        midpointY: Float,
        pointerDistance: Float
    ): Camera3DState {
        val distance = max(1f, pointerDistance)
        camera = camera.panScreen(midpointX - pinchX, midpointY - pinchY)
        camera = camera.zoomAt(
            distance / pinchDistance,
            midpointX,
            midpointY,
            pinchWidth,
            pinchHeight
        )
        pinchX = midpointX
        pinchY = midpointY
        pinchDistance = distance
        return camera
    }

    fun endGesture() {
        dragX = 0f
        dragY = 0f
        dragOrbit = false
        pinchX = 0f
        pinchY = 0f
        pinchDistance = 1f
        pinchWidth = 1f
        pinchHeight = 1f
    }

    companion object {
        const val DEFAULT_ORBIT_SENSITIVITY = 0.35f
        const val MIN_ORBIT_SENSITIVITY = 0.05f
        const val MAX_ORBIT_SENSITIVITY = 1.5f
    }
}
