package com.luokai.luoworldbox

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.luokai.luoworldbox.core.Building
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Close-zoom architectural pass layered over the existing authored BuildingGen sprites.
 * It adds readable structural depth without changing tile footprints or save data.
 */
object BuildingEvolutionRenderer {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.SQUARE; strokeJoin = Paint.Join.ROUND }
    private val r = RectF()
    private val path = Path()

    private fun color(rgb: Int, alpha: Int) = (alpha.coerceIn(0, 255) shl 24) or (rgb and 0x00FFFFFF)
    private fun line(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, rgb: Int, alpha: Int, width: Float) {
        p.style = Paint.Style.STROKE; p.color = color(rgb, alpha); p.strokeWidth = width
        canvas.drawLine(x1, y1, x2, y2, p)
    }
    private fun fill(canvas: Canvas, rect: RectF, rgb: Int, alpha: Int, radius: Float = 0f) {
        p.style = Paint.Style.FILL; p.color = color(rgb, alpha)
        if (radius > 0f) canvas.drawRoundRect(rect, radius, radius, p) else canvas.drawRect(rect, p)
    }

    fun draw(canvas: Canvas, building: Building, bounds: RectF, culture: Int, era: Int, time: Double, alpha: Int) {
        if (alpha <= 0 || bounds.width() < 10f || bounds.height() < 10f) return
        val arch = building.bt.arch
        val level = building.level.coerceIn(1, 12)
        val unit = min(bounds.width(), bounds.height()) / 16f
        val a = (alpha * 0.72f).toInt()
        val stone = when {
            era >= 9 -> 0xB7C5D2
            era >= 5 -> 0x9B9A91
            else -> 0xA8794A
        }
        val shadow = 0x30251B
        val trim = when (culture) { 1 -> 0xB9D69A; 2 -> 0xA95A43; 3 -> 0xD3B66B; else -> 0xD4C8A8 }
        val doorW = max(2f * unit, bounds.width() * 0.12f)
        val doorH = max(3f * unit, bounds.height() * 0.22f)
        canvas.save()
        // Foundation and load-bearing corners make the building sit on the terrain.
        line(canvas, bounds.left + unit, bounds.bottom - unit, bounds.right - unit, bounds.bottom - unit, shadow, a, max(1f, unit * 0.75f))
        val corners = floatArrayOf(bounds.left + unit, bounds.top + bounds.height() * 0.22f, bounds.right - unit, bounds.top + bounds.height() * 0.22f)
        line(canvas, corners[0], corners[1], corners[0], bounds.bottom - unit, stone, a, max(1f, unit * 0.65f))
        line(canvas, corners[2], corners[1], corners[2], bounds.bottom - unit, stone, a, max(1f, unit * 0.65f))
        // Material language: timber braces, masonry courses, or modern metal mullions.
        if (era <= 2) {
            line(canvas, bounds.left + unit * 2, bounds.top + unit * 3, bounds.right - unit * 2, bounds.bottom - unit * 2, trim, a, max(1f, unit * 0.45f))
            line(canvas, bounds.right - unit * 2, bounds.top + unit * 3, bounds.left + unit * 2, bounds.bottom - unit * 2, trim, a, max(1f, unit * 0.45f))
        } else if (era <= 7) {
            val rows = max(2, (bounds.height() / (unit * 3f)).toInt())
            for (i in 1 until rows) {
                val y = bounds.top + bounds.height() * i / rows
                line(canvas, bounds.left + unit, y, bounds.right - unit, y, shadow, a / 2, max(0.7f, unit * 0.18f))
            }
        } else {
            val cols = max(2, (bounds.width() / (unit * 4f)).toInt())
            for (i in 1 until cols) {
                val x = bounds.left + bounds.width() * i / cols
                line(canvas, x, bounds.top + unit, x, bounds.bottom - unit, 0xD9EDF5, a / 2, max(0.8f, unit * 0.2f))
            }
        }
        // The entrance is a consistent architectural focal point, aligned to the footprint.
        val doorLeft = bounds.centerX() - doorW / 2f
        r.set(doorLeft, bounds.bottom - doorH - unit, doorLeft + doorW, bounds.bottom - unit)
        fill(canvas, r, 0x38291F, a)
        line(canvas, r.left - unit * 0.35f, r.top, r.left - unit * 0.35f, r.bottom, trim, a, max(1f, unit * 0.45f))
        line(canvas, r.right + unit * 0.35f, r.top, r.right + unit * 0.35f, r.bottom, trim, a, max(1f, unit * 0.45f))
        p.style = Paint.Style.FILL; p.color = color(0xE5C879, a); canvas.drawCircle(r.right - unit * 0.65f, r.centerY(), max(0.7f, unit * 0.18f), p)

        // Each built level adds a visible upper tier, roof trim and a stronger silhouette.
        if (level > 1 && (arch.startsWith("house") || arch.startsWith("hall") || arch.startsWith("tower") ||
                arch.startsWith("manor") || arch.startsWith("castle") || arch.startsWith("temple") ||
                arch.startsWith("pagoda") || arch.startsWith("cathedral") || arch.startsWith("block"))) {
            val tiers = min(3, level - 1)
            for (tier in 0 until tiers) {
                val inset = bounds.width() * (0.10f + tier * 0.055f)
                val y = bounds.top + bounds.height() * (0.10f + tier * 0.14f)
                line(canvas, bounds.left + inset, y, bounds.right - inset, y, trim, a, max(1f, unit * 0.48f))
                line(canvas, bounds.left + inset, y, bounds.left + inset, y + unit * 1.2f, stone, a, max(1f, unit * 0.55f))
                line(canvas, bounds.right - inset, y, bounds.right - inset, y + unit * 1.2f, stone, a, max(1f, unit * 0.55f))
            }
        }
        // Culture-specific skyline cues: living eaves, heavy battlements, or carved stone.
        when (culture) {
            1 -> {
                path.reset(); path.moveTo(bounds.left + unit, bounds.top + unit * 2f)
                path.quadTo(bounds.centerX(), bounds.top - unit * 1.2f, bounds.right - unit, bounds.top + unit * 2f)
                p.style = Paint.Style.STROKE; p.color = color(trim, a); p.strokeWidth = max(1f, unit * 0.55f); canvas.drawPath(path, p)
            }
            2 -> {
                val y = bounds.top + unit
                for (i in 0..2) fill(canvas, RectF(bounds.left + unit * (1f + i * 4f), y, bounds.left + unit * (2.5f + i * 4f), y + unit * 1.2f), trim, a)
            }
            3 -> {
                line(canvas, bounds.left + unit * 2f, bounds.top + unit, bounds.left + unit * 2f, bounds.bottom - unit, trim, a, max(1f, unit * 0.8f))
                line(canvas, bounds.right - unit * 2f, bounds.top + unit, bounds.right - unit * 2f, bounds.bottom - unit, trim, a, max(1f, unit * 0.8f))
            }
        }
        // Upgrade glints are slow and deterministic; no flicker or per-frame allocation.
        if (level >= 3) {
            val pulse = (0.55f + 0.25f * sin((time * 1.4 + building.x * 0.3 + building.y * 0.2).toFloat())).toFloat()
            line(canvas, bounds.left + unit, bounds.top + unit, bounds.right - unit, bounds.top + unit, trim, (a * pulse).toInt(), max(1f, unit * 0.28f))
        }
        canvas.restore()
    }

    fun drawConstruction(canvas: Canvas, bounds: RectF, progress: Int, time: Double, alpha: Int) {
        if (alpha <= 0 || bounds.width() < 8f || bounds.height() < 8f) return
        val u = min(bounds.width(), bounds.height()) / 16f
        val top = bounds.top + bounds.height() * (1f - (progress.coerceIn(0, 100) / 100f))
        val a = (alpha * 0.85f).toInt()
        val wood = 0xB7834D
        line(canvas, bounds.left + u, bounds.bottom, bounds.left + u, top, wood, a, max(1f, u * 0.45f))
        line(canvas, bounds.right - u, bounds.bottom, bounds.right - u, top, wood, a, max(1f, u * 0.45f))
        line(canvas, bounds.left + u, top, bounds.right - u, top, wood, a, max(1f, u * 0.45f))
        line(canvas, bounds.left + u, bounds.bottom - u, bounds.right - u, top, wood, a, max(1f, u * 0.35f))
        line(canvas, bounds.right - u, bounds.bottom - u, bounds.left + u, top, wood, a, max(1f, u * 0.35f))
        val phase = (time * 5.0).toFloat()
        p.style = Paint.Style.FILL; p.color = color(0xFFD8B36C.toInt(), a)
        canvas.drawCircle(bounds.centerX() + sin(phase) * u * 2f, top + u * 2f, max(1f, u * 0.42f), p)
    }
}
