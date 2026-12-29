package com.luokai.luoworldbox.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Render-only action state. Nothing here is serialized, preserving old world saves. */
enum class CreatureMotionMode { IDLE, WALK, RUN, SPRINT, JUMP, CLIMB, SWIM, FLY, CRAWL, WORK, CHOP, FARM, HUNT, SMITH, STUDY, TRADE, ATTACK, SWORD, ARCHERY, MINE, BUILD, CAST, CULTIVATE, MEDITATE, SLEEP, FALL }

data class CreatureMotionPose(
    val mode: CreatureMotionMode, val phase: Float, val stride: Float, val bob: Float, val lean: Float,
    val armSwing: Float, val legSwing: Float, val wingFlap: Float, val tailSway: Float,
    val jumpLift: Float, val impact: Float, val actionPhase: Float = 0f, val transition: Float = 1f,
    val footContact: Float = 1f, val personality: Float = 0f, val facingOctant: Int = 0,
    val recoil: Float = 0f, val breath: Float = 0f, val flightBank: Float = 0f,
    val ageScale: Float = 1f, val ageProportion: Float = 1f
)

/** Deterministic procedural rig driver: eight-way facing, individual gait signatures,
 * life-stage proportions, physical skill actions and eased action envelopes. */
object CreatureMotion {
    private fun clamp01(v: Float) = v.coerceIn(0f, 1f)
    private fun smooth(v: Float): Float { val x = clamp01(v); return x * x * (3f - 2f * x) }

    fun sample(c: Creature, time: Double, terrain: Int): CreatureMotionPose {
        val vx = if (c.velocityX.isFinite()) c.velocityX else 0f
        val vy = if (c.velocityY.isFinite()) c.velocityY else 0f
        val speed = hypot(vx, vy)
        val moving = c.hasTarget || c.chase != null || speed > 0.12f
        val job = c.job
        val action = when {
            c.meditating -> CreatureMotionMode.CULTIVATE
            c.chase != null && job == Job.HUNT -> CreatureMotionMode.ARCHERY
            c.chase != null && job == Job.SOLDIER -> CreatureMotionMode.SWORD
            c.chase != null -> CreatureMotionMode.ATTACK
            c.act == Act.WORK && job == Job.WOOD -> CreatureMotionMode.CHOP
            c.act == Act.WORK && job == Job.FARM -> CreatureMotionMode.FARM
            c.act == Act.WORK && job == Job.MINE -> CreatureMotionMode.MINE
            c.act == Act.WORK && job == Job.BUILD -> CreatureMotionMode.BUILD
            c.act == Act.WORK && job == Job.HUNT -> CreatureMotionMode.HUNT
            c.act == Act.WORK && job == Job.SMITH -> CreatureMotionMode.SMITH
            c.act == Act.WORK && job == Job.SCHOLAR -> CreatureMotionMode.STUDY
            c.act == Act.WORK && job == Job.MERCHANT -> CreatureMotionMode.TRADE
            c.act == Act.WORK && (job == Job.MAGE || job == Job.PRIEST) -> CreatureMotionMode.CAST
            c.act == Act.WORK && job == Job.CULTIVATOR -> CreatureMotionMode.CULTIVATE
            c.act == Act.WORK -> CreatureMotionMode.WORK
            else -> null
        }
        val mode = when {
            !c.alive || c.hp <= 0f -> CreatureMotionMode.FALL
            c.sleeping -> CreatureMotionMode.SLEEP
            action != null -> action
            c.flies && (moving || c.sp.flies) -> CreatureMotionMode.FLY
            Tile.isWater(terrain) && c.sp.swims && c.vesselType == 0 -> CreatureMotionMode.SWIM
            c.sp.climbs && terrain in Tile.HILLS..Tile.MOUNTAIN -> CreatureMotionMode.CLIMB
            c.sp.key == "snake" || c.sp.key == "scorpion" || c.sp.key == "crab" -> if (moving) CreatureMotionMode.CRAWL else CreatureMotionMode.IDLE
            (c.sp.key == "frog" || c.sp.key == "rabbit") && moving -> CreatureMotionMode.JUMP
            !c.hasTarget && speed > maxOf(c.sp.speed * 2.5f, 3f) -> CreatureMotionMode.FALL
            speed > c.sp.speed * 2.15f -> CreatureMotionMode.SPRINT
            speed > c.sp.speed * 0.72f -> CreatureMotionMode.RUN
            moving -> CreatureMotionMode.WALK
            else -> CreatureMotionMode.IDLE
        }
        val maturity = if (c.sp.adultAge > 0f) clamp01(c.age / c.sp.adultAge) else 1f
        val ageScale = (0.52f + 0.48f * kotlin.math.sqrt(maturity)).coerceIn(0.52f, 1f)
        val ageProportion = (0.72f + 0.28f * maturity).coerceIn(0.72f, 1f)
        val seed = ((c.id * 37 + c.spId * 19) and 1023) / 1023f
        val personality = seed * 2f - 1f
        val cadence = when (c.sp.key) {
            "rabbit", "frog", "deer" -> 1.22f
            "turtle", "bear", "buffalo" -> 0.72f
            "snake", "scorpion", "crab" -> 0.82f
            "chicken", "penguin", "bird" -> 1.34f
            "dragon", "fairy", "unicorn" -> 1.08f
            else -> 1f
        }
        val base = when (mode) {
            CreatureMotionMode.SPRINT -> 13f
            CreatureMotionMode.RUN -> 9.5f
            CreatureMotionMode.WALK, CreatureMotionMode.CLIMB -> 6f
            CreatureMotionMode.JUMP -> 4.8f
            CreatureMotionMode.SWIM -> 5.5f
            CreatureMotionMode.FLY -> 7.2f
            CreatureMotionMode.CRAWL -> 4.5f
            CreatureMotionMode.WORK, CreatureMotionMode.MINE, CreatureMotionMode.BUILD, CreatureMotionMode.CHOP, CreatureMotionMode.FARM, CreatureMotionMode.SMITH -> 4.2f
            CreatureMotionMode.HUNT -> 3.6f
            CreatureMotionMode.STUDY, CreatureMotionMode.TRADE -> 1.9f
            CreatureMotionMode.SWORD, CreatureMotionMode.ATTACK, CreatureMotionMode.ARCHERY -> 8.5f
            CreatureMotionMode.CAST, CreatureMotionMode.CULTIVATE -> 2.8f
            else -> 1.8f
        }
        val mastery = (c.skill.getOrNull(job) ?: 0f).coerceIn(0f, 250f) / 250f
        val phase = (time * base * cadence * (1f + mastery * 0.16f) * (1f + personality * 0.045f) + c.id * 0.713 + seed * 0.9).toFloat()
        val actionPhase = ((time * (if (mode == CreatureMotionMode.CULTIVATE) 0.75 else 1.35) + c.id * 0.41) % 1.0).toFloat()
        val wave = sin(phase)
        val breath = sin((time * (if (mode == CreatureMotionMode.SLEEP) 1.1 else 1.7) + c.id).toFloat())
        val active = mode != CreatureMotionMode.IDLE && mode != CreatureMotionMode.SLEEP && mode != CreatureMotionMode.CULTIVATE
        val stride = if (active) wave else sin((time * 1.4 + c.id * 0.31).toFloat()) * 0.045f
        val bob = when (mode) {
            CreatureMotionMode.JUMP -> abs(cos(phase)) * 0.25f
            CreatureMotionMode.FLY -> sin(phase * 2f) * 0.055f
            CreatureMotionMode.SWIM -> sin(phase * 2f) * 0.075f
            CreatureMotionMode.WORK, CreatureMotionMode.MINE, CreatureMotionMode.BUILD -> abs(sin(phase * 1.3f)) * 0.045f
            CreatureMotionMode.SWORD, CreatureMotionMode.ATTACK -> sin(phase * 2f) * 0.07f
            CreatureMotionMode.CULTIVATE, CreatureMotionMode.SLEEP, CreatureMotionMode.IDLE -> breath * 0.025f
            else -> abs(cos(phase * 2f)) * 0.075f
        }
        val lean = when (mode) {
            CreatureMotionMode.SPRINT -> 0.24f
            CreatureMotionMode.RUN -> 0.16f
            CreatureMotionMode.WALK -> 0.07f
            CreatureMotionMode.SWORD, CreatureMotionMode.ATTACK -> 0.28f
            CreatureMotionMode.BUILD, CreatureMotionMode.MINE -> 0.12f
            CreatureMotionMode.FALL -> 0.48f
            else -> 0f
        }
        val arm = when (mode) {
            CreatureMotionMode.MINE -> sin(phase * 1.3f) * (1.05f + mastery * 0.16f)
            CreatureMotionMode.CHOP -> sin(phase * 1.42f) * (1.15f + mastery * 0.12f)
            CreatureMotionMode.FARM -> sin(phase * 1.15f) * 0.82f
            CreatureMotionMode.BUILD -> sin(phase * 1.55f) * 0.9f
            CreatureMotionMode.SMITH -> sin(phase * 1.65f) * 1.12f
            CreatureMotionMode.HUNT -> -0.62f + sin(phase * 0.4f) * 0.08f
            CreatureMotionMode.STUDY -> sin(phase * 0.45f) * 0.12f
            CreatureMotionMode.TRADE -> sin(phase * 0.8f) * 0.32f
            CreatureMotionMode.WORK -> sin(phase * 1.3f) * (0.9f + mastery * 0.16f)
            CreatureMotionMode.SWORD, CreatureMotionMode.ATTACK -> sin(phase * 1.7f) * 1.25f
            CreatureMotionMode.ARCHERY -> -0.72f + sin(phase * 0.25f) * 0.08f
            CreatureMotionMode.CAST -> sin(phase * 0.8f) * 0.45f
            CreatureMotionMode.CULTIVATE -> sin(phase * 0.5f) * 0.08f
            else -> stride * if (mode == CreatureMotionMode.SPRINT) 0.95f else 0.72f
        }
        val leg = when (mode) {
            CreatureMotionMode.JUMP -> sin(phase * 2f) * 0.75f
            CreatureMotionMode.SWIM -> sin(phase) * 0.8f
            CreatureMotionMode.FLY -> sin(phase) * 0.24f
            CreatureMotionMode.FALL -> 0.9f
            CreatureMotionMode.SWORD -> sin(phase * 1.7f) * 1.05f
            else -> stride * if (mode == CreatureMotionMode.SPRINT) 1.1f else 0.82f
        }
        val wing = if (mode == CreatureMotionMode.FLY) sin(phase * 1.45f) * 0.95f else sin(phase) * 0.08f
        val tail = sin(phase * 0.72f + 0.6f) * if (moving) 0.34f else 0.12f
        val lift = when (mode) {
            CreatureMotionMode.JUMP -> abs(cos(phase)) * 0.24f
            CreatureMotionMode.FALL -> -0.10f
            CreatureMotionMode.FLY -> 0.08f
            else -> 0f
        }
        val impact = if (mode == CreatureMotionMode.FALL) (speed / (c.sp.speed * 3f).coerceAtLeast(1f)).coerceIn(0f, 1f) else 0f
        val transition = smooth((c.actTimer * 2.5f).coerceIn(0f, 1f))
        val contact = if (mode == CreatureMotionMode.JUMP || mode == CreatureMotionMode.FLY || mode == CreatureMotionMode.FALL) 0f else (1f - abs(sin(phase))).coerceIn(0.12f, 1f)
        val recoil = when (mode) {
            CreatureMotionMode.SWORD, CreatureMotionMode.ATTACK -> maxOf(0f, sin(phase * 1.7f - 0.7f)) * 0.22f
            CreatureMotionMode.MINE -> maxOf(0f, sin(phase * 1.3f - 0.8f)) * 0.18f
            else -> 0f
        }
        val bank = (vx * 0.035f).coerceIn(-0.28f, 0.28f)
        return CreatureMotionPose(mode, phase, stride, bob, lean, arm, leg, wing, tail, lift, impact,
            actionPhase, transition, contact, personality, facingOctant(c), recoil, breath, bank, ageScale, ageProportion)
    }

    fun facingOctant(c: Creature): Int {
        if (hypot(c.velocityX, c.velocityY) <= 0.08f) return if (c.faceRight) 0 else 4
        return ((atan2(c.velocityY, c.velocityX) / (Math.PI / 4.0)).roundToInt() + 8) and 7
    }

    fun facingRadians(c: Creature): Float = (facingOctant(c) * (Math.PI / 4.0)).toFloat()
}
