package com.luokai.luoworldbox

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.luokai.luoworldbox.core.Creature
import com.luokai.luoworldbox.core.CreatureMotion
import com.luokai.luoworldbox.core.CreatureMotionMode
import com.luokai.luoworldbox.core.CreatureMotionPose
import com.luokai.luoworldbox.core.Kind
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * High-zoom articulated creature renderer. The low-zoom cached pixel atlas remains in use
 * for crowds; close inspection gets jointed anatomy, contact shadows and continuous poses.
 */
object CreatureMotionRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val oval = RectF()
    private val path = Path()

    private fun color(rgb: Int, alpha: Int): Int = (alpha.coerceIn(0, 255) shl 24) or (rgb and 0x00FFFFFF)
    private fun fill(rgb: Int, alpha: Int) { paint.style = Paint.Style.FILL; paint.color = color(rgb, alpha) }
    private fun stroke(rgb: Int, alpha: Int, width: Float) { paint.style = Paint.Style.STROKE; paint.color = color(rgb, alpha); paint.strokeWidth = width }
    private fun ellipse(canvas: Canvas, x: Float, y: Float, rx: Float, ry: Float, rgb: Int, alpha: Int) {
        fill(rgb, alpha); oval.set(x-rx, y-ry, x+rx, y+ry); canvas.drawOval(oval, paint)
    }
    private fun limb(canvas: Canvas, ax: Float, ay: Float, ex: Float, ey: Float, hx: Float, hy: Float,
                     upper: Int, lower: Int, radius: Float, alpha: Int) {
        stroke(upper, alpha, radius * 0.72f); canvas.drawLine(ax, ay, ex, ey, paint)
        ellipse(canvas, ex, ey, radius * 0.42f, radius * 0.42f, lower, alpha)
        stroke(lower, alpha, radius * 0.48f); canvas.drawLine(ex, ey, hx, hy, paint)
        ellipse(canvas, hx, hy, radius * 0.48f, radius * 0.38f, lower, alpha)
    }

    fun draw(canvas: Canvas, c: Creature, cx: Float, cy: Float, size: Float, time: Double, terrain: Int, alpha: Int = 255) {
        if (size <= 1f || alpha <= 0) return
        val pose = CreatureMotion.sample(c, time, terrain)
        val unit = (size / 2.25f).coerceAtLeast(1f)
        val age = (c.age / c.sp.adultAge.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val juvenile = 1f - age
        val body = c.sp.color and 0x00FFFFFF
        val dark = com.luokai.luoworldbox.core.CreatureGen.lighten(body, 0.66f)
        val light = com.luokai.luoworldbox.core.CreatureGen.lighten(body, 1.22f)
        val sapient = c.sp.kind == Kind.SAPIENT
        val bird = c.sp.key == "chicken" || c.sp.key == "penguin"
        val quadruped = (c.sp.kind == Kind.HERBIVORE || c.sp.kind == Kind.CARNIVORE) && !c.sp.flies && !bird
        val flying = pose.mode == CreatureMotionMode.FLY
        val bob = pose.bob * (0.65f + 0.35f * pose.transition) * unit
        val lift = pose.jumpLift * unit
        val angle = CreatureMotion.facingRadians(c) * 180f / Math.PI.toFloat()
        val a = alpha.coerceIn(0, 255)

        canvas.save()
        canvas.translate(cx, cy - lift - bob)
        canvas.rotate(angle + pose.flightBank * 10f)
        canvas.scale(unit * (0.88f + age * 0.12f), unit * (0.84f + age * 0.16f))
        // Contact shadow stays on the ground while the body rises or jumps.
        val contact = pose.footContact.coerceIn(0f, 1f)
        val shadowStrength = if (flying || pose.mode == CreatureMotionMode.JUMP || pose.mode == CreatureMotionMode.FALL) 0.22f else 0.24f + contact * 0.34f
        fill(0x30251D, (a * shadowStrength).toInt())
        val shadowWidth = 0.40f + contact * 0.20f
        oval.set(-shadowWidth, 0.31f, shadowWidth, 0.53f); canvas.drawOval(oval, paint)

        if (sapient) {
            drawHumanoid(canvas, c, pose, body, dark, light, a)
        } else if (c.sp.key == "snake") {
            drawSnake(canvas, pose, body, dark, light, a)
        } else if (bird) {
            drawBird(canvas, pose, body, dark, light, a)
        } else if (c.sp.key == "crab") {
            drawCrab(canvas, pose, body, dark, light, a)
        } else if (quadruped || c.sp.key == "scorpion") {
            drawQuadruped(canvas, c, pose, body, dark, light, a)
        } else {
            drawMonster(canvas, c, pose, body, dark, light, a)
        }
        if (c.burning > 0f) {
            fill(0xFFFF8A24.toInt(), (a * 0.9f).toInt())
            canvas.drawCircle(0.05f, -0.56f, 0.12f + abs(sin(pose.phase * 2f)) * 0.06f, paint)
            fill(0xFFFFD45C.toInt(), (a * 0.8f).toInt()); canvas.drawCircle(0.08f, -0.64f, 0.055f, paint)
        }
        if (c.infected >= 0f) {
            fill(0xFF68D76A.toInt(), a); canvas.drawCircle(0.45f, -0.42f, 0.055f, paint)
        }
        canvas.restore()
    }

    private fun drawHumanoid(canvas: Canvas, c: Creature, p: CreatureMotionPose, body: Int, dark: Int, light: Int, a: Int) {
        val torso = if (c.armor > 0) 0x66717F else when (c.sp.key) {
            "elf" -> 0x397C55
            "orc" -> 0x79503B
            "dwarf" -> 0x8A653E
            else -> 0x466A9A
        }
        val pants = if (c.armor > 0) 0x343B49 else 0x4B3B32
        val boot = 0x33271F
        val sway = p.legSwing * p.transition + p.stride * (1f - p.transition) * 0.35f
        val hip = -0.10f
        val legSpan = if (c.sp.key == "dwarf") 0.29f else 0.38f
        // Far limbs first, so the torso naturally occludes their joints.
        limb(canvas, -0.10f, hip, -0.24f + sway * 0.12f, 0.20f, -0.34f + sway * 0.20f, 0.34f, pants, boot, 0.17f, (a*0.78f).toInt())
        limb(canvas, -0.10f, hip, -0.18f - sway * 0.12f, 0.21f, -0.26f - sway * 0.20f, 0.34f, pants, boot, 0.17f, a)
        // Feet are broad enough to read as feet, not single-pixel stubs.
        ellipse(canvas, -0.36f + sway*0.20f, 0.34f, 0.15f, 0.075f, boot, a)
        ellipse(canvas, -0.27f - sway*0.20f, 0.34f, 0.15f, 0.075f, boot, a)
        // Rear arm, torso and shoulder mass.
        limb(canvas, 0.02f, -0.18f, 0.02f - p.armSwing*0.12f, 0.03f, 0.10f - p.armSwing*0.18f, 0.19f, dark, body, 0.15f, (a*0.82f).toInt())
        fill(torso, a); oval.set(-0.23f-p.lean*0.15f, -0.34f, 0.25f, 0.18f); canvas.drawRoundRect(oval, 0.16f, 0.16f, paint)
        fill(com.luokai.luoworldbox.core.CreatureGen.lighten(torso, 1.2f), a)
        canvas.drawRoundRect(-0.16f, -0.29f, 0.14f, -0.23f, 0.045f, 0.045f, paint)
        // Belt, armor plates and shoulder guards.
        fill(0x493528, a); canvas.drawRect(-0.22f, 0.06f, 0.24f, 0.12f, paint)
        if (c.armor > 0) {
            fill(0xAAB8C8, a); canvas.drawRoundRect(-0.25f, -0.28f, -0.11f, -0.10f, 0.05f, 0.05f, paint)
            fill(0x718096, a); canvas.drawRoundRect(-0.06f, -0.15f, 0.22f, 0.13f, 0.08f, 0.08f, paint)
            stroke(0xD5E0EC, a, 0.035f); canvas.drawLine(-0.04f, -0.13f, 0.15f, 0.08f, paint)
        }
        // Near arm swings with the gait or performs the selected job / attack / spell.
        val action = if (p.mode == CreatureMotionMode.CAST || p.mode == CreatureMotionMode.MEDITATE) -0.45f else p.armSwing
        val handX = 0.13f + action*0.16f
        val strike = when (p.mode) {
            CreatureMotionMode.SWORD, CreatureMotionMode.ATTACK -> sin(p.phase * 1.7f).coerceAtLeast(0f)
            CreatureMotionMode.MINE, CreatureMotionMode.BUILD, CreatureMotionMode.WORK -> abs(sin(p.phase * 1.3f))
            else -> 0f
        }
        val handY = 0.15f + if (p.mode == CreatureMotionMode.WORK || p.mode == CreatureMotionMode.MINE || p.mode == CreatureMotionMode.BUILD) -abs(action)*0.24f else action*0.08f
        limb(canvas, 0.18f, -0.20f, 0.25f+action*0.10f, -0.01f, handX, handY, torso, body, 0.16f, a)
        // Tools are not generic props: each profession visibly performs its craft.
        if (c.tool > 0 || c.weapon > 0 || p.mode == CreatureMotionMode.WORK || p.mode == CreatureMotionMode.CHOP ||
            p.mode == CreatureMotionMode.FARM || p.mode == CreatureMotionMode.HUNT || p.mode == CreatureMotionMode.SMITH ||
            p.mode == CreatureMotionMode.STUDY || p.mode == CreatureMotionMode.TRADE || p.mode == CreatureMotionMode.MINE ||
            p.mode == CreatureMotionMode.BUILD || p.mode == CreatureMotionMode.ATTACK || p.mode == CreatureMotionMode.SWORD ||
            p.mode == CreatureMotionMode.ARCHERY || p.mode == CreatureMotionMode.CAST || p.mode == CreatureMotionMode.CULTIVATE) {
            val tipX = handX + if (c.weapon > 0 || p.mode == CreatureMotionMode.ATTACK) 0.35f else 0.24f
            val tipY = handY - if (p.mode == CreatureMotionMode.WORK || p.mode == CreatureMotionMode.MINE || p.mode == CreatureMotionMode.BUILD) 0.18f + strike*0.34f else 0.18f
            stroke(0x63452D, a, 0.055f); canvas.drawLine(handX, handY, tipX, tipY, paint)
            when {
                c.weapon > 0 || p.mode == CreatureMotionMode.ATTACK || p.mode == CreatureMotionMode.SWORD -> {
                    stroke(0xD5DCE5, a, 0.075f); canvas.drawLine(tipX-0.04f, tipY-0.10f, tipX+0.10f, tipY+0.10f, paint)
                    stroke(0xF0D28A, a, 0.09f); canvas.drawLine(handX-0.04f, handY+0.02f, handX+0.08f, handY-0.08f, paint)
                }
                c.job == com.luokai.luoworldbox.core.Job.WOOD || p.mode == CreatureMotionMode.CHOP -> {
                    stroke(0xAAB5C1, a, 0.12f); canvas.drawLine(tipX-0.10f,tipY-0.10f,tipX+0.06f,tipY+0.08f,paint)
                    ellipse(canvas,tipX+0.04f,tipY-0.03f,0.10f,0.15f,0xAEB8C2,a)
                }
                c.job == com.luokai.luoworldbox.core.Job.MINE || p.mode == CreatureMotionMode.MINE -> {
                    stroke(0xB9C3CE,a,0.075f); canvas.drawLine(tipX-0.15f,tipY-0.09f,tipX+0.15f,tipY+0.03f,paint)
                    stroke(0xD7E0E8,a,0.065f); canvas.drawLine(tipX-0.13f,tipY-0.11f,tipX+0.13f,tipY+0.01f,paint)
                }
                c.job == com.luokai.luoworldbox.core.Job.FARM || p.mode == CreatureMotionMode.FARM -> {
                    stroke(0xD5DCE5,a,0.045f); canvas.drawLine(tipX,tipY,tipX+0.22f,tipY-0.10f,paint)
                    canvas.drawArc(tipX+0.08f,tipY-0.20f,tipX+0.30f,tipY+0.04f,190f,150f,false,paint)
                }
                c.job == com.luokai.luoworldbox.core.Job.SMITH || p.mode == CreatureMotionMode.SMITH -> {
                    stroke(0x805638, a, 0.06f); canvas.drawLine(tipX, tipY, tipX + 0.18f, tipY - 0.12f, paint)
                    stroke(0xC6D0DA, a, 0.12f); canvas.drawLine(tipX + 0.12f, tipY - 0.16f, tipX + 0.28f, tipY - 0.08f, paint)
                    fill(0xFFC27A, (a * (0.35f + abs(sin(p.phase)) * 0.55f)).toInt())
                    canvas.drawCircle(tipX + 0.27f, tipY - 0.12f, 0.045f, paint)
                }
                c.job == com.luokai.luoworldbox.core.Job.SCHOLAR || p.mode == CreatureMotionMode.STUDY -> {
                    fill(0xE5D8B5, a); canvas.drawRoundRect(tipX - 0.12f, tipY - 0.10f, tipX + 0.12f, tipY + 0.10f, 0.025f, 0.025f, paint)
                    stroke(0x80613E, a, 0.018f); canvas.drawLine(tipX - 0.06f, tipY - 0.04f, tipX + 0.06f, tipY - 0.04f, paint)
                }
                c.job == com.luokai.luoworldbox.core.Job.MERCHANT || p.mode == CreatureMotionMode.TRADE -> {
                    fill(0xA87943, a); canvas.drawRoundRect(tipX - 0.09f, tipY - 0.07f, tipX + 0.11f, tipY + 0.10f, 0.04f, 0.04f, paint)
                    stroke(0xE3C88E, a, 0.025f); canvas.drawLine(tipX - 0.04f, tipY - 0.07f, tipX + 0.05f, tipY - 0.14f, paint)
                }
                c.job == com.luokai.luoworldbox.core.Job.MAGE || c.job == com.luokai.luoworldbox.core.Job.PRIEST || c.job == com.luokai.luoworldbox.core.Job.CULTIVATOR -> {
                    stroke(0xB99AE8,a,0.06f); canvas.drawLine(tipX,tipY,tipX+0.08f,tipY-0.15f,paint)
                    fill(0xA9D9FF,a); canvas.drawCircle(tipX+0.08f,tipY-0.18f,0.09f+abs(sin(p.phase))*0.025f,paint)
                    fill(0xE5F4FF,(a*0.8f).toInt()); canvas.drawCircle(tipX+0.08f,tipY-0.18f,0.035f,paint)
                }
                else -> {
                    stroke(0xAAB5C1, a, 0.11f); canvas.drawLine(tipX-0.09f, tipY-0.05f, tipX+0.09f, tipY+0.05f, paint)
                }
            }
        }
        // Neck and detailed head silhouette.
        fill(body, a); canvas.drawRoundRect(0.12f, -0.43f, 0.32f, -0.27f, 0.07f, 0.07f, paint)
        ellipse(canvas, 0.31f, -0.48f, 0.23f, 0.23f, body, a)
        ellipse(canvas, 0.43f, -0.49f, 0.13f, 0.10f, light, a)
        ellipse(canvas, 0.40f, -0.54f, 0.035f, 0.035f, 0x171411, a)
        ellipse(canvas, 0.49f, -0.45f, 0.035f, 0.025f, 0xE7C6A5, a)
        if (c.sp.key == "elf") {
            path.reset(); path.moveTo(0.16f,-0.49f); path.lineTo(-0.04f,-0.58f); path.lineTo(0.19f,-0.40f); path.close()
            fill(body, a); canvas.drawPath(path, paint)
        }
        if (c.sp.key == "orc" || c.sp.key == "unicorn" || c.sp.key == "buffalo") {
            fill(0xE8D9B5, a)
            path.reset(); path.moveTo(0.20f,-0.64f); path.lineTo(0.15f,-0.91f); path.lineTo(0.30f,-0.65f); path.close(); canvas.drawPath(path, paint)
            path.reset(); path.moveTo(0.34f,-0.65f); path.lineTo(0.43f,-0.88f); path.lineTo(0.42f,-0.60f); path.close(); canvas.drawPath(path, paint)
        }
        // Hair / beard and species-specific ornament.
        if (c.sp.key == "dwarf" || c.sp.key == "orc") {
            fill(if (c.sp.key == "dwarf") 0xA66A36 else 0x302820, a)
            canvas.drawOval(0.22f,-0.42f,0.46f,-0.26f,paint)
        }
        if (p.mode == CreatureMotionMode.ARCHERY) {
            stroke(0x795A3C, a, 0.045f); canvas.drawLine(0.28f, -0.20f, 0.52f, 0.16f, paint)
            stroke(0xD7DDE5, a, 0.018f); canvas.drawLine(0.28f, -0.20f, 0.30f, 0.16f, paint)
            stroke(0xC8D4E0, a, 0.035f); canvas.drawLine(0.30f, -0.02f, 0.62f, -0.20f - p.recoil, paint)
        }
        if (p.mode == CreatureMotionMode.CULTIVATE) {
            val pulse = 0.07f + abs(sin(p.phase * 0.5f)) * 0.055f
            fill(0x9BCBFF, (a * 0.72f).toInt()); canvas.drawCircle(0.02f, 0.03f, pulse, paint)
            stroke(0xB6E4FF, (a * 0.55f).toInt(), 0.025f); canvas.drawArc(-0.32f, -0.38f, 0.34f, 0.30f, p.phase * 18f, 210f, false, paint)
        }
        if (c.armor > 0) {
            fill(0xAEBAC8, a); canvas.drawArc(0.12f,-0.72f,0.52f,-0.43f,180f,180f,true,paint)
            fill(0xD9E2EC, a); canvas.drawCircle(0.32f,-0.67f,0.035f,paint)
        }
    }

    private fun drawQuadruped(canvas: Canvas, c: Creature, p: CreatureMotionPose, body: Int, dark: Int, light: Int, a: Int) {
        val s = p.legSwing
        // Tail is animated independently from the hips.
        stroke(dark, a, 0.13f); canvas.drawLine(-0.38f, -0.08f, -0.63f, -0.20f + p.tailSway*0.45f, paint)
        ellipse(canvas, -0.65f, -0.20f + p.tailSway*0.45f, 0.09f, 0.07f, light, a)
        // Four limbs have offset phases and visible knee / hock joints.
        for (i in 0..3) {
            val front = i < 2
            val side = if (i % 2 == 0) -1f else 1f
            val phase = s * if (front) 1f else -1f
            val x = if (front) 0.20f else -0.25f
            val y = side * 0.13f
            val kneeX = x + phase * 0.12f
            val footX = x + phase * 0.22f
            limb(canvas, x, 0.02f, kneeX, 0.22f + abs(phase)*0.035f, footX, 0.37f, dark, body, 0.13f, if (i % 2 == 0) (a*0.78f).toInt() else a)
            ellipse(canvas, footX+0.025f, 0.38f, 0.11f, 0.06f, if (c.sp.key == "deer" || c.sp.key == "goat" || c.sp.key == "buffalo") 0x3C3028 else dark, a)
        }
        ellipse(canvas, -0.02f, -0.05f, 0.43f, 0.29f, body, a)
        ellipse(canvas, -0.02f, 0.06f, 0.28f, 0.13f, light, (a*0.75f).toInt())
        ellipse(canvas, 0.34f, -0.18f, 0.22f, 0.20f, body, a)
        ellipse(canvas, 0.49f, -0.13f, 0.13f, 0.09f, light, a)
        ellipse(canvas, 0.40f, -0.24f, 0.035f, 0.035f, 0x171411, a)
        if (c.sp.key == "deer" || c.sp.key == "buffalo" || c.sp.key == "goat" || c.sp.key == "unicorn") {
            stroke(0xE8D9B5, a, 0.065f); canvas.drawLine(0.28f,-0.32f,0.20f,-0.57f,paint); canvas.drawLine(0.20f,-0.57f,0.09f,-0.64f,paint)
            canvas.drawLine(0.36f,-0.32f,0.43f,-0.56f,paint); canvas.drawLine(0.43f,-0.56f,0.55f,-0.62f,paint)
        }
        if (c.sp.key == "buffalo" || c.sp.key == "goat") {
            stroke(0xE8D9B5, a, 0.07f); canvas.drawLine(0.25f,-0.28f,0.13f,-0.48f,paint); canvas.drawLine(0.39f,-0.28f,0.52f,-0.48f,paint)
        }
    }

    private fun drawBird(canvas: Canvas, p: CreatureMotionPose, body: Int, dark: Int, light: Int, a: Int) {
        val flap = p.wingFlap
        path.reset(); path.moveTo(-0.02f,-0.06f); path.cubicTo(-0.22f,-0.24f-flap*0.22f,-0.38f,-0.52f-flap*0.30f,-0.04f,-0.48f-flap*0.26f); path.close()
        fill(light,a); canvas.drawPath(path,paint)
        stroke(dark,a,0.045f); canvas.drawLine(-0.04f,-0.08f,-0.27f,-0.40f-flap*0.25f,paint)
        ellipse(canvas,-0.02f,0.02f,0.30f,0.24f,body,a)
        ellipse(canvas,0.27f,-0.18f,0.18f,0.16f,light,a)
        path.reset(); path.moveTo(0.39f,-0.19f); path.lineTo(0.60f,-0.13f); path.lineTo(0.40f,-0.08f); path.close()
        fill(0xE5A33A,a); canvas.drawPath(path,paint)
        ellipse(canvas,0.31f,-0.23f,0.025f,0.025f,0x171411,a)
        stroke(0xB97835,a,0.045f); canvas.drawLine(-0.10f,0.20f,-0.12f,0.35f,paint); canvas.drawLine(0.08f,0.20f,0.12f,0.35f,paint)
        canvas.drawLine(-0.12f,0.35f,-0.20f,0.37f,paint); canvas.drawLine(0.12f,0.35f,0.20f,0.37f,paint)
        ellipse(canvas,-0.30f,-0.02f,0.12f,0.10f,dark,a)
    }

    private fun drawSnake(canvas: Canvas, p: CreatureMotionPose, body: Int, dark: Int, light: Int, a: Int) {
        path.reset()
        path.moveTo(-0.62f, 0.13f)
        path.cubicTo(-0.35f, -0.30f + p.tailSway*0.35f, -0.02f, 0.35f - p.tailSway*0.3f, 0.24f, -0.02f)
        path.cubicTo(0.38f, -0.18f, 0.46f, -0.24f, 0.55f, -0.19f)
        stroke(dark, a, 0.27f); canvas.drawPath(path, paint)
        stroke(body, a, 0.19f); canvas.drawPath(path, paint)
        ellipse(canvas, 0.52f, -0.19f, 0.16f, 0.12f, light, a)
        ellipse(canvas, 0.58f, -0.22f, 0.025f, 0.025f, 0x16120E, a)
        stroke(0xE8D5A0, a, 0.025f); canvas.drawLine(-0.35f,0.02f,0.35f,0.02f,paint)
    }

    private fun drawCrab(canvas: Canvas, p: CreatureMotionPose, body: Int, dark: Int, light: Int, a: Int) {
        for (side in -1..1) for (i in 0..2) {
            val y = (side * (0.10f + i*0.08f))
            val reach = 0.28f + sin(p.phase + i*0.9f + side)*0.08f
            stroke(dark, a, 0.075f); canvas.drawLine(-0.12f,y, -0.28f-reach,y+side*0.12f,paint)
            canvas.drawLine(-0.28f-reach,y+side*0.12f, -0.35f-reach,y+side*0.23f,paint)
            stroke(light,a,0.035f); canvas.drawLine(-0.35f-reach,y+side*0.23f,-0.39f-reach,y+side*0.24f,paint)
        }
        ellipse(canvas, 0f, 0f, 0.36f, 0.27f, dark, a)
        ellipse(canvas, 0.02f, -0.04f, 0.29f, 0.20f, body, a)
        ellipse(canvas, 0.20f, -0.28f, 0.06f, 0.10f, light, a); ellipse(canvas, 0.34f,-0.25f,0.06f,0.10f,light,a)
        ellipse(canvas, 0.21f,-0.29f,0.025f,0.025f,0x171411,a); ellipse(canvas,0.35f,-0.26f,0.025f,0.025f,0x171411,a)
        stroke(light,a,0.09f); canvas.drawLine(0.25f,0.12f,0.48f,0.23f+sin(p.phase)*0.08f,paint)
        canvas.drawLine(0.48f,0.23f,0.55f,0.12f,paint)
    }

    private fun drawMonster(canvas: Canvas, c: Creature, p: CreatureMotionPose, body: Int, dark: Int, light: Int, a: Int) {
        val winged = c.sp.flies || c.sp.key == "dragon" || c.sp.key == "fairy"
        // Heavy creature legs, with a distinct shoulder and foot silhouette.
        for (side in -1..1 step 2) {
            limb(canvas,-0.12f,0.02f,-0.24f+p.legSwing*0.10f,0.22f,-0.34f+p.legSwing*0.16f,0.37f,dark,body,0.20f,a)
        }
        ellipse(canvas,-0.02f,0.02f,0.43f,0.34f,body,a)
        ellipse(canvas,0.36f,-0.16f,0.24f,0.22f,light,a)
        ellipse(canvas,0.48f,-0.17f,0.045f,0.04f,0xFF4B35,a)
        // Horns and dorsal spikes are keyed to species, never random per frame.
        if (c.sp.key == "dragon" || c.sp.key == "unicorn" || c.sp.key == "scorpion" || c.sp.key == "bear") {
            stroke(0xE8D9B5,a,0.09f); canvas.drawLine(0.22f,-0.30f,0.10f,-0.57f,paint); canvas.drawLine(0.40f,-0.31f,0.52f,-0.55f,paint)
        }
        if (winged) {
            val flap = p.wingFlap
            path.reset(); path.moveTo(-0.10f,-0.12f); path.cubicTo(-0.40f,-0.35f-flap*0.24f,-0.58f,-0.75f-flap*0.18f,-0.12f,-0.70f-flap*0.20f); path.close()
            fill(com.luokai.luoworldbox.core.CreatureGen.lighten(body,1.10f), (a*0.86f).toInt()); canvas.drawPath(path,paint)
            stroke(dark,a,0.045f); canvas.drawLine(-0.10f,-0.12f,-0.45f,-0.55f-flap*0.2f,paint)
        }
        stroke(dark,a,0.14f); canvas.drawLine(-0.36f,0.02f,-0.65f,0.14f+p.tailSway*0.35f,paint)
        if (c.sp.key == "dragon") {
            for (i in 0..3) {
                fill(0xE5B65A,a); path.reset(); path.moveTo(-0.20f+i*0.14f,-0.24f); path.lineTo(-0.27f+i*0.14f,-0.43f); path.lineTo(-0.08f+i*0.14f,-0.27f); path.close(); canvas.drawPath(path,paint)
            }
        }
    }
}
