package com.luokai.luoworldbox.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Render-only movement state derived from the live simulation; never serialized. */
enum class CreatureMotionMode { IDLE, WALK, RUN, SPRINT, JUMP, CLIMB, SWIM, FLY, CRAWL, WORK, ATTACK, CAST, MEDITATE, SLEEP, FALL }

data class CreatureMotionPose(
    val mode: CreatureMotionMode,
    val phase: Float,
    val stride: Float,
    val bob: Float,
    val lean: Float,
    val armSwing: Float,
    val legSwing: Float,
    val wingFlap: Float,
    val tailSway: Float,
    val jumpLift: Float,
    val impact: Float
)

/**
 * Converts simulation state into a continuous, deterministic motion-capture-style pose.
 * Uses no per-frame allocations and no saved fields, so legacy world files remain compatible.
 */
object CreatureMotion {
    fun sample(c: Creature, time: Double, terrain: Int): CreatureMotionPose {
        val vx = if (c.velocityX.isFinite()) c.velocityX else 0f
        val vy = if (c.velocityY.isFinite()) c.velocityY else 0f
        val speed = hypot(vx, vy)
        val moving = c.hasTarget || c.chase != null || speed > 0.12f
        val mode = when {
            !c.alive || c.hp <= 0f -> CreatureMotionMode.FALL
            c.sleeping -> CreatureMotionMode.SLEEP
            c.meditating -> CreatureMotionMode.MEDITATE
            c.chase != null -> CreatureMotionMode.ATTACK
            !c.hasTarget && c.chase == null && speed > maxOf(c.sp.speed * 2.5f, 3f) -> CreatureMotionMode.FALL
            c.act == Act.WORK -> if (c.job == Job.MAGE || c.job == Job.PRIEST || c.job == Job.CULTIVATOR) CreatureMotionMode.CAST else CreatureMotionMode.WORK
            c.flies && (moving || c.sp.flies) -> CreatureMotionMode.FLY
            Tile.isWater(terrain) && c.sp.swims && c.vesselType == 0 -> CreatureMotionMode.SWIM
            c.sp.climbs && terrain in Tile.HILLS..Tile.MOUNTAIN -> CreatureMotionMode.CLIMB
            c.sp.key == "snake" || c.sp.key == "scorpion" || c.sp.key == "crab" -> if (moving) CreatureMotionMode.CRAWL else CreatureMotionMode.IDLE
            (c.sp.key == "frog" || c.sp.key == "rabbit") && moving -> CreatureMotionMode.JUMP
            speed > c.sp.speed * 2.15f -> CreatureMotionMode.SPRINT
            speed > c.sp.speed * 0.72f -> CreatureMotionMode.RUN
            moving -> CreatureMotionMode.WALK
            else -> CreatureMotionMode.IDLE
        }
        val frequency = when (mode) {
            CreatureMotionMode.SPRINT -> 13f
            CreatureMotionMode.RUN -> 9.5f
            CreatureMotionMode.WALK, CreatureMotionMode.CLIMB -> 6f
            CreatureMotionMode.JUMP -> 4.8f
            CreatureMotionMode.SWIM -> 5.5f
            CreatureMotionMode.FLY -> 7.2f
            CreatureMotionMode.CRAWL -> 4.5f
            CreatureMotionMode.WORK -> 4.2f
            CreatureMotionMode.ATTACK -> 8.5f
            CreatureMotionMode.CAST -> 2.8f
            else -> 1.8f
        }
        val mastery = (c.skill.getOrNull(c.job) ?: 0f).coerceIn(0f, 250f) / 250f
        val skilledFrequency = frequency * (1f + mastery * 0.16f)
        val phase = (time * skilledFrequency + c.id * 0.713).toFloat()
        val wave = sin(phase)
        val active = mode != CreatureMotionMode.IDLE && mode != CreatureMotionMode.SLEEP && mode != CreatureMotionMode.MEDITATE
        val stride = if (active) wave else sin((time * 1.4 + c.id * 0.31).toFloat()) * 0.045f
        val bob = when (mode) {
            CreatureMotionMode.JUMP -> abs(cos(phase)) * 0.25f
            CreatureMotionMode.FLY -> sin(phase * 2f) * 0.055f
            CreatureMotionMode.SWIM -> sin(phase * 2f) * 0.075f
            CreatureMotionMode.WORK -> abs(sin(phase * 1.3f)) * 0.045f
            CreatureMotionMode.ATTACK -> sin(phase * 2f) * 0.07f
            CreatureMotionMode.MEDITATE, CreatureMotionMode.SLEEP, CreatureMotionMode.IDLE -> sin((time * 1.7 + c.id).toFloat()) * 0.025f
            else -> abs(cos(phase * 2f)) * 0.075f
        }
        val lean = when (mode) {
            CreatureMotionMode.SPRINT -> 0.24f
            CreatureMotionMode.RUN -> 0.16f
            CreatureMotionMode.WALK -> 0.07f
            CreatureMotionMode.ATTACK -> 0.28f
            CreatureMotionMode.FALL -> 0.48f
            else -> 0f
        }
        val arm = when (mode) {
            CreatureMotionMode.WORK -> sin(phase * 1.3f) * (0.9f + mastery * 0.16f)
            CreatureMotionMode.ATTACK -> sin(phase * 1.7f) * 1.25f
            CreatureMotionMode.CAST -> sin(phase * 0.8f) * 0.45f
            CreatureMotionMode.MEDITATE -> sin(phase * 0.5f) * 0.08f
            else -> stride * if (mode == CreatureMotionMode.SPRINT) 0.95f else 0.72f
        }
        val leg = when (mode) {
            CreatureMotionMode.JUMP -> sin(phase * 2f) * 0.75f
            CreatureMotionMode.SWIM -> sin(phase) * 0.8f
            CreatureMotionMode.FLY -> sin(phase) * 0.24f
            CreatureMotionMode.FALL -> 0.9f
            else -> stride * if (mode == CreatureMotionMode.SPRINT) 1.1f else 0.82f
        }
        val wing = if (mode == CreatureMotionMode.FLY) sin(phase * 1.45f) * 0.95f else sin(phase) * 0.08f
        val tail = sin(phase * 0.72f + 0.6f) * if (moving) 0.34f else 0.12f
        val jumpLift = when (mode) {
            CreatureMotionMode.JUMP -> abs(cos(phase)) * 0.24f
            CreatureMotionMode.FALL -> -0.10f
            CreatureMotionMode.FLY -> 0.08f
            else -> 0f
        }
        val impact = if (mode == CreatureMotionMode.FALL) (speed / (c.sp.speed * 3f).coerceAtLeast(1f)).coerceIn(0f, 1f) else 0f
        return CreatureMotionPose(mode, phase, stride, bob, lean, arm, leg, wing, tail, jumpLift, impact)
    }

    /** Stable facing angle in radians, with a saved facing fallback while stationary. */
    fun facingRadians(c: Creature): Float {
        val vx = c.velocityX
        val vy = c.velocityY
        return if (hypot(vx, vy) > 0.08f) atan2(vy, vx) else if (c.faceRight) 0f else Math.PI.toFloat()
    }
}
