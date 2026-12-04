package com.luo.luoworldbox.core

import kotlin.math.cos
import kotlin.math.sin

/** Screen-space point produced by the free-orbit world camera. */
data class Camera3DPoint(val x: Float, val y: Float)

/** Ground-plane coordinate recovered from a screen touch. */
data class Camera3DGroundPoint(val x: Float, val y: Float)

/**
 * Free-orbit camera for Luo's spatial island world.
 *
 * Pitch is measured upward from the horizon: 90° is a true top-down view and
 * lower values reveal terrain height and island undersides. This is deliberately
 * separate from the legacy four-axis dimensional observer.
 *
 * The projection is orthographic for predictable god-game controls. A later
 * renderer can supply real terrain elevation to project() without changing the
 * camera gesture contract or save format.
 */
data class Camera3DState(
    val centerX: Float,
    val centerY: Float,
    val yawDegrees: Float = 0f,
    val pitchDegrees: Float = 90f,
    val zoom: Float = 5f
) {
    fun normalized(): Camera3DState = copy(
        yawDegrees = wrapDegrees(yawDegrees),
        pitchDegrees = pitchDegrees.coerceIn(MIN_PITCH, MAX_PITCH),
        zoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
    )

    /** Rotate the viewing direction with a one-finger orbit drag. */
    fun orbit(deltaX: Float, deltaY: Float, sensitivity: Float = 0.35f): Camera3DState =
        copy(
            yawDegrees = yawDegrees + deltaX * sensitivity,
            pitchDegrees = pitchDegrees - deltaY * sensitivity
        ).normalized()

    /** Move the camera target in the ground plane. */
    fun panScreen(deltaX: Float, deltaY: Float): Camera3DState {
        val radians = Math.toRadians(yawDegrees.toDouble())
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()
        val safeZoom = zoom.coerceAtLeast(MIN_ZOOM)
        val pitch = Math.toRadians(pitchDegrees.coerceIn(MIN_PITCH, MAX_PITCH).toDouble())
        val groundY = deltaY / (safeZoom * sin(pitch).toFloat())
        val groundX = deltaX / safeZoom
        val dx = groundX * c + groundY * s
        val dy = -groundX * s + groundY * c
        return copy(centerX = centerX - dx, centerY = centerY - dy)
    }

    /** Orthographic projection; elevation is measured in world tile-height units. */
    fun project(
        worldX: Float,
        worldY: Float,
        elevation: Float,
        viewportWidth: Float,
        viewportHeight: Float
    ): Camera3DPoint {
        val yaw = Math.toRadians(yawDegrees.toDouble())
        val pitch = Math.toRadians(pitchDegrees.coerceIn(MIN_PITCH, MAX_PITCH).toDouble())
        val dx = worldX - centerX
        val dy = worldY - centerY
        val rotatedX = dx * cos(yaw).toFloat() - dy * sin(yaw).toFloat()
        val rotatedY = dx * sin(yaw).toFloat() + dy * cos(yaw).toFloat()
        val screenX = viewportWidth * 0.5f + rotatedX * zoom
        val screenY = viewportHeight * 0.5f +
            (rotatedY * sin(pitch).toFloat() - elevation * cos(pitch).toFloat()) * zoom
        return Camera3DPoint(screenX, screenY)
    }

    /** Invert a screen point onto a known horizontal elevation plane. */
    fun unprojectAtElevation(
        screenX: Float,
        screenY: Float,
        elevation: Float,
        viewportWidth: Float,
        viewportHeight: Float
    ): Camera3DGroundPoint {
        val pitch = Math.toRadians(pitchDegrees.coerceIn(MIN_PITCH, MAX_PITCH).toDouble())
        val groundScreenY = screenY + elevation * cos(pitch).toFloat() * zoom
        return unprojectGround(screenX, groundScreenY, viewportWidth, viewportHeight)
    }

    /** Invert a screen point onto the ground plane (elevation zero). */
    fun unprojectGround(
        screenX: Float,
        screenY: Float,
        viewportWidth: Float,
        viewportHeight: Float
    ): Camera3DGroundPoint {
        val pitch = Math.toRadians(pitchDegrees.coerceIn(MIN_PITCH, MAX_PITCH).toDouble())
        val rotatedX = (screenX - viewportWidth * 0.5f) / zoom.coerceAtLeast(MIN_ZOOM)
        val rotatedY = (screenY - viewportHeight * 0.5f) /
            (zoom.coerceAtLeast(MIN_ZOOM) * sin(pitch).toFloat())
        val yaw = Math.toRadians(yawDegrees.toDouble())
        val worldDx = rotatedX * cos(yaw).toFloat() + rotatedY * sin(yaw).toFloat()
        val worldDy = -rotatedX * sin(yaw).toFloat() + rotatedY * cos(yaw).toFloat()
        return Camera3DGroundPoint(centerX + worldDx, centerY + worldDy)
    }

    /** Pinch zoom anchored at a screen location, so the point under the fingers stays put. */
    fun zoomAt(factor: Float, screenX: Float, screenY: Float, viewportWidth: Float, viewportHeight: Float): Camera3DState {
        val anchor = unprojectGround(screenX, screenY, viewportWidth, viewportHeight)
        val nextZoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val provisional = copy(zoom = nextZoom)
        val after = provisional.unprojectGround(screenX, screenY, viewportWidth, viewportHeight)
        return provisional.copy(
            centerX = centerX + (anchor.x - after.x),
            centerY = centerY + (anchor.y - after.y)
        )
    }

    fun topDown(): Camera3DState = copy(pitchDegrees = 90f, yawDegrees = 0f)

    companion object {
        const val MIN_PITCH = 12f
        const val MAX_PITCH = 90f
        const val MIN_ZOOM = 0.05f
        const val MAX_ZOOM = 96f

        private fun wrapDegrees(value: Float): Float {
            var result = value % 360f
            if (result < 0f) result += 360f
            return result
        }
    }
}

/** Computes a true whole-world fit for yaw, pitch and the terrain's vertical relief. */
object SpatialCameraFit {
    fun zoomToFit(
        worldWidth: Int,
        worldHeight: Int,
        yawDegrees: Float,
        pitchDegrees: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        terrainElevationSpan: Float = 4.6f,
        margin: Float = 0.86f
    ): Float {
        require(worldWidth > 0 && worldHeight > 0)
        require(viewportWidth > 0f && viewportHeight > 0f)
        require(terrainElevationSpan >= 0f)
        require(margin > 0f && margin <= 1f)

        val yaw = Math.toRadians(yawDegrees.toDouble())
        val pitch = Math.toRadians(pitchDegrees.coerceIn(
            Camera3DState.MIN_PITCH, Camera3DState.MAX_PITCH
        ).toDouble())
        val projectedWidth = worldWidth * kotlin.math.abs(kotlin.math.cos(yaw)) +
            worldHeight * kotlin.math.abs(kotlin.math.sin(yaw))
        val projectedHeight =
            (worldWidth * kotlin.math.abs(kotlin.math.sin(yaw)) +
                worldHeight * kotlin.math.abs(kotlin.math.cos(yaw))) *
                kotlin.math.sin(pitch) +
                terrainElevationSpan * kotlin.math.abs(kotlin.math.cos(pitch))
        val fit = minOf(
            viewportWidth / projectedWidth.toFloat(),
            viewportHeight / projectedHeight.toFloat()
        ) * margin
        return fit.coerceIn(Camera3DState.MIN_ZOOM, Camera3DState.MAX_ZOOM)
    }
}
