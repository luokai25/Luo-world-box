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

    /** Contact-impact impulse from a hit, scaled by damage and inverse body mass. */
    fun impactImpulse(damage: Float, massKg: Float): Float {
        val energy = damage.coerceAtLeast(0f)
        val mass = massKg.coerceAtLeast(0.1f)
        return (sqrt(energy / mass) * 0.7f).coerceIn(0f, 1.8f)
    }

    /** A mass-aware radial blast impulse. Light bodies are displaced more than heavy ones. */
    fun radialImpulse(falloff: Float, massKg: Float): Float {
        val strength = falloff.coerceIn(0f, 1f)
        val mass = massKg.coerceAtLeast(0.1f)
        return (strength * 8f / sqrt(mass / 20f)).coerceIn(0f, 5f)
    }
}
