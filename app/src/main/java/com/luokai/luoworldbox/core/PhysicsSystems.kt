package com.luokai.luoworldbox.core

import kotlin.math.sqrt

/**
 * Small deterministic movement-physics primitives shared by the world simulation.
 * Velocities are measured in world tiles per simulated second.
 */
object PhysicsSystems {
    /**
     * Accelerates toward a desired velocity without instant direction changes.
     * The vector delta is capped, preserving the desired speed ceiling.
     */
    fun steer(
        velocityX: Float,
        velocityY: Float,
        desiredX: Float,
        desiredY: Float,
        acceleration: Float,
        dt: Float
    ): Pair<Float, Float> {
        val safeDt = dt.coerceIn(0f, 0.25f)
        val dx = desiredX - velocityX
        val dy = desiredY - velocityY
        val delta = sqrt(dx * dx + dy * dy)
        val maxDelta = acceleration.coerceAtLeast(0f) * safeDt
        if (delta <= maxDelta || delta <= 0.0001f) return desiredX to desiredY
        val scale = maxDelta / delta
        return (velocityX + dx * scale) to (velocityY + dy * scale)
    }

    /** Mass-aware environmental wind impulse; returns a bounded velocity delta. */
    fun windImpulse(
        windX: Float, windY: Float, massKg: Float, dt: Float, exposure: Float
    ): Pair<Float, Float> {
        if (!windX.isFinite() || !windY.isFinite()) return 0f to 0f
        val safeDt = dt.coerceIn(0f, 0.25f)
        val massScale = 1f / sqrt(massKg.coerceAtLeast(0.1f) / 20f)
        val scale = safeDt * exposure.coerceIn(0f, 1.5f) * massScale * 1.8f
        var dx = windX * scale
        var dy = windY * scale
        val magnitude = sqrt(dx * dx + dy * dy)
        if (!magnitude.isFinite()) return 0f to 0f
        if (magnitude > 0.35f) {
            val clamp = 0.35f / magnitude
            dx *= clamp
            dy *= clamp
        }
        return dx to dy
    }

    /** Contact-impact impulse from a hit, scaled by damage and inverse body mass. */
    fun impactImpulse(damage: Float, massKg: Float): Float {
        val energy = damage.coerceAtLeast(0f)
        val mass = massKg.coerceAtLeast(0.1f)
        return (sqrt(energy / mass) * 0.7f).coerceIn(0f, 1.8f)
    }

    /**
     * Continuous tangential wind from a rotating vortex. dx/dy point from the vortex
     * centre to the body; the small inward component models the low-pressure core.
     * Returns a velocity delta, not a position teleport.
     */
    fun vortexImpulse(
        dx: Float, dy: Float, radius: Float, massKg: Float, dt: Float, strength: Float
    ): Pair<Float, Float> {
        val distance = sqrt(dx * dx + dy * dy)
        if (!distance.isFinite() || distance <= 0.0001f || radius <= 0f) return 0f to 0f
        val falloff = (1f - distance / radius).coerceIn(0f, 1f)
        if (falloff <= 0f) return 0f to 0f
        val massScale = 1f / sqrt(massKg.coerceAtLeast(0.1f) / 20f)
        val magnitude = (strength.coerceAtLeast(0f) * falloff * massScale *
            dt.coerceIn(0f, 0.25f) * 4f).coerceIn(0f, 1.25f)
        val nx = dx / distance
        val ny = dy / distance
        // Counter-clockwise tangential flow plus a modest inward suction.
        return ((-ny - nx * 0.22f) * magnitude) to
            ((nx - ny * 0.22f) * magnitude)
    }

    /** Continuous inward pull used by gravity wells; output is a bounded velocity delta. */
    fun radialPullImpulse(
        dx: Float, dy: Float, radius: Float, massKg: Float, dt: Float, strength: Float
    ): Pair<Float, Float> {
        val distance = sqrt(dx * dx + dy * dy)
        if (!distance.isFinite() || distance <= 0.0001f || radius <= 0f) return 0f to 0f
        val falloff = (1f - distance / radius).coerceIn(0f, 1f)
        if (falloff <= 0f) return 0f to 0f
        val massScale = 1f / sqrt(massKg.coerceAtLeast(0.1f) / 20f)
        val magnitude = (strength.coerceAtLeast(0f) * falloff * massScale *
            dt.coerceIn(0f, 0.25f) * 3f).coerceIn(0f, 0.9f)
        return (-dx / distance * magnitude) to (-dy / distance * magnitude)
    }

    /** A mass-aware radial blast impulse. Light bodies are displaced more than heavy ones. */
    fun radialImpulse(falloff: Float, massKg: Float): Float {
        val strength = falloff.coerceIn(0f, 1f)
        val mass = massKg.coerceAtLeast(0.1f)
        return (strength * 8f / sqrt(mass / 20f)).coerceIn(0f, 5f)
    }
}
