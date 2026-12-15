package com.luokai.luoworldbox.core.civ

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class BSprite(val w: Int, val h: Int, val px: IntArray)

/**
 * Procedural architecture. Every building type names an archetype ("house:brick", "tower:glass", ...);
 * the archetype is composed from walls, roofs, windows, doors and features, and the palette changes with
 * the era of its technology and with the culture (human, elf, orc, dwarf). Footprints are 1..3 tiles.
 */
object BuildingGen {
    private class Pal(
        val wall: Int, val wallDark: Int, val wallLight: Int, val roof: Int, val roofDark: Int,
        val trim: Int, val glass: Int, val door: Int, val accent: Int, val modern: Boolean, val brick: Boolean
    )

    private fun lt(c: Int, f: Float): Int {
        val r = min(255, ((c shr 16 and 255) * f).toInt()); val g = min(255, ((c shr 8 and 255) * f).toInt()); val b = min(255, ((c and 255) * f).toInt())
        return (r shl 16) or (g shl 8) or b
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        val r = ((a shr 16 and 255) * (1 - t) + (b shr 16 and 255) * t).toInt()
        val g = ((a shr 8 and 255) * (1 - t) + (b shr 8 and 255) * t).toInt()
        val bl = ((a and 255) * (1 - t) + (b and 255) * t).toInt()
        return (r shl 16) or (g shl 8) or bl
    }

    private fun palette(era: Int, style: Int, roofCol: Int): Pal {
        var wall: Int; var roof: Int; var trim: Int; var accent: Int; var glass = 0x7AB8E0; var brick = false
        val rc = roofCol and 0xFFFFFF
        when {
            era <= 1 -> { wall = 0xA8794A; roof = 0xC8A858; trim = 0x6A4A2E; accent = rc }
            era <= 3 -> { wall = 0xC8A878; roof = mix(rc, 0x8A4A32, 0.5f); trim = 0x6A4A2E; accent = rc }
            era <= 5 -> { wall = 0xA8A8A0; roof = mix(rc, 0x5A6070, 0.45f); trim = 0x6A4A2E; accent = rc }
            era <= 7 -> { wall = 0xB05A42; roof = 0x5A6070; trim = 0xD8D0C0; accent = rc; brick = true }
            era <= 9 -> { wall = 0xBDBDB8; roof = 0x70747C; trim = 0x8A8E96; accent = rc; glass = 0x6AB8E8 }
            else -> { wall = 0xDDE6EE; roof = 0xF0F4F8; trim = 0x9AA8B8; accent = rc; glass = 0x5AD0F8 }
        }
        val f = if (era >= 8) 0.3f else 1f
        when (style) {
            1 -> { wall = mix(wall, 0xE0D4A8, 0.85f * f + (1 - f) * 0.2f); roof = mix(roof, 0x4C9A3A, 0.85f * f); trim = mix(trim, 0x8A6A3A, 0.6f * f); accent = 0xF0F0C0; brick = false }
            2 -> { wall = mix(wall, 0x5A3E2A, 0.8f * f); roof = mix(roof, 0x3A2A22, 0.8f * f); trim = mix(trim, 0x8A8A8A, 0.6f * f); accent = 0xC83030 }
            3 -> { wall = mix(wall, 0x8A8C9A, 0.8f * f); roof = mix(roof, 0x5A5A68, 0.8f * f); trim = mix(trim, 0xC8A030, 0.7f * f); accent = 0xE87A2A }
        }
        return Pal(wall, lt(wall, 0.72f), lt(wall, 1.18f), roof, lt(roof, 0.72f), trim, glass, lt(trim, 0.7f).let { mix(it, 0x4A2E1A, 0.6f) }, accent, era >= 8, brick)
    }

    private class B(val w: Int, val h: Int, val p: Pal, val era: Int, val style: Int, val seed: Int) {
        val a = IntArray(w * h)
        fun set(x: Int, y: Int, c: Int) { if (x in 0 until w && y in 0 until h) a[y * w + x] = c or (0xFF shl 24) }
        fun rect(x: Int, y: Int, ww: Int, hh: Int, c: Int) { for (yy in y until y + hh) for (xx in x until x + ww) set(xx, yy, c) }
        fun line(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) {
            val n = max(abs(x1 - x0), abs(y1 - y0)).coerceAtLeast(1)
            for (i in 0..n) set(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, c)
        }
        fun disc(cx: Int, cy: Int, r: Int, c: Int) { for (y in cy - r..cy + r) for (x in cx - r..cx + r) if ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r + r / 2) set(x, y, c) }

        /** textured wall block with light from the top-left */
        fun wall(x: Int, y: Int, ww: Int, hh: Int, base: Int = p.wall) {
            for (yy in 0 until hh) for (xx in 0 until ww) {
                var c = base
                if (p.brick && base == p.wall) { val row = yy / 2; val off = if (row % 2 == 0) 0 else 2; if (yy % 2 == 1 || (xx + off) % 4 == 0) c = lt(base, 0.86f) }
                else if (era <= 1 && base == p.wall) { if (xx % 3 == 0) c = lt(base, 0.88f) }
                else if (era in 2..5 && base == p.wall && (yy % 4 == 3 || (xx + (yy / 4) * 3) % 6 == 0)) c = lt(base, 0.9f)
                if (xx == 0) c = lt(base, 1.15f)
                if (xx == ww - 1) c = lt(base, 0.8f)
                if (yy == hh - 1) c = lt(base, 0.78f)
                set(x + xx, y + yy, c)
            }
        }

        fun gable(x: Int, y: Int, ww: Int, hh: Int, c: Int = p.roof) {
            for (r in 0 until hh) {
                val inset = (hh - 1 - r) * (ww / 2) / max(1, hh)
                val x0 = x + inset; val x1 = x + ww - 1 - inset
                for (xx in x0..x1) {
                    var col = if (r % 2 == 0) c else lt(c, 0.88f)
                    if (xx == x0) col = lt(c, 1.2f)
                    if (xx == x1) col = lt(c, 0.75f)
                    if (r == hh - 1) col = lt(c, 0.7f)
                    set(xx, y + r, col)
                }
            }
        }

        fun flat(x: Int, y: Int, ww: Int, c: Int = p.roofDark) { rect(x - 1, y, ww + 2, 2, c); rect(x - 1, y, ww + 2, 1, lt(c, 1.25f)) }

        fun windows(x: Int, y: Int, cols: Int, rows: Int, ww: Int = 2, hh: Int = 3, gx: Int = 4, gy: Int = 5, glass: Int = p.glass) {
            for (r in 0 until rows) for (c in 0 until cols) {
                val wx = x + c * gx; val wy = y + r * gy
                rect(wx, wy, ww, hh, glass); set(wx, wy, 0xFFFFFF); rect(wx - 1, wy - 1, ww + 2, 1, p.trim); rect(wx - 1, wy + hh, ww + 2, 1, lt(p.trim, 0.75f))
            }
        }

        fun door(x: Int, y: Int, ww: Int = 3, hh: Int = 5) { rect(x, y, ww, hh, p.door); rect(x - 1, y - 1, ww + 2, 1, p.trim); set(x + ww - 2, y + hh / 2, 0xE0C060) }
        fun chimney(x: Int, y: Int, hh: Int) { rect(x, y, 3, hh, lt(p.wall, 0.8f)); rect(x - 1, y, 5, 1, lt(p.wall, 0.6f)); rect(x, y, 1, hh, lt(p.wall, 1.0f)) }
        fun column(x: Int, y: Int, hh: Int) { rect(x, y, 2, hh, p.wallLight); rect(x + 1, y, 1, hh, lt(p.wall, 0.85f)); rect(x - 1, y, 4, 1, p.trim); rect(x - 1, y + hh - 1, 4, 1, p.trim) }
        fun flag(x: Int, y: Int, c: Int = p.accent) { rect(x, y, 1, 6, 0x4A3A2A); rect(x + 1, y, 4, 3, c); rect(x + 1, y, 4, 1, lt(c, 1.25f)) }
        fun crenel(x: Int, y: Int, ww: Int) { var i = 0; while (i < ww) { rect(x + i, y, 2, 2, p.wallLight); i += 4 } }
        fun domeShape(cx: Int, cy: Int, r: Int, c: Int) {
            for (y in 0..r) for (x in -r..r) if (x * x + y * y <= r * r) {
                val yy = cy - y
                var col = c
                if (x < -r / 3 && y > r / 3) col = lt(c, 1.2f)
                if (x > r / 3) col = lt(c, 0.8f)
                set(cx + x, yy, col)
            }
        }
        fun glow(x: Int, y: Int, c: Int) { set(x, y, c); set(x + 1, y, lt(c, 0.8f)); set(x, y + 1, lt(c, 0.8f)) }

        fun outline() {
            val s = a.copyOf()
            for (y in 0 until h) for (x in 0 until w) {
                if (s[y * w + x] != 0) continue
                if ((x > 0 && s[y * w + x - 1] != 0) || (x < w - 1 && s[y * w + x + 1] != 0) || (y > 0 && s[(y - 1) * w + x] != 0) || (y < h - 1 && s[(y + 1) * w + x] != 0))
                    a[y * w + x] = 0x1A120E or (0xFF shl 24)
            }
        }
    }

    fun sprite(bt: BType, style: Int, roofColor: Int, variant: Int = 0): BSprite {
        val era = Content.techById[bt.tech]?.era ?: 0
        val p = palette(era, style, roofColor)
        val W = 16 * bt.w; val H = 16 * bt.h
        val b = B(W, H, p, era, style, bt.index * 31 + style)
        val parts = bt.arch.split(':')
        val v = if (parts.size > 1) parts[1] else ""
        when (parts[0]) {
            "hut" -> hut(b, v)
            "long" -> longHouse(b, v)
            "house" -> house(b, v)
            "block" -> block(b, v)
            "tower" -> tower(b, v)
            "manor" -> manor(b)
            "row" -> rowHouses(b)
            "circle" -> circle(b, v)
            "totem" -> totem(b)
            "barn" -> barn(b, v)
            "mill" -> mill(b, v)
            "dock" -> dock(b, v)
            "factory" -> factory(b, v)
            "glass" -> glassHouse(b, v)
            "shed" -> shed(b, v)
            "mine" -> mine(b)
            "forge" -> forge(b, v)
            "hall" -> hall(b, v)
            "wall" -> wallPiece(b, v)
            "range" -> archery(b)
            "castle" -> castle(b, v)
            "bunker" -> bunker(b)
            "silo" -> silo(b)
            "dish" -> dish(b, v)
            "reactor" -> reactor(b, v)
            "lab" -> lab(b, v)
            "solar" -> solar(b)
            "temple" -> temple(b, v)
            "pagoda" -> pagoda(b, v)
            "shrine" -> shrine(b)
            "cathedral" -> cathedral(b)
            "stall" -> stall(b)
            "market" -> market(b)
            "airport" -> airport(b)
            "rocket" -> rocket(b, v)
            "well" -> well(b)
            "antenna" -> antenna(b)
            "portal" -> portal(b)
            "dome" -> dome(b, v)
            "worldtree" -> worldTree(b, v)
            "citadel" -> citadel(b, v)
            "observatory" -> observatory(b, v)
            "skyforge" -> skyForge(b, v)
            "sanctum" -> sanctum(b, v)
            "obelisk" -> obelisk(b, v)
            "reliquary" -> reliquary(b, v)
            "celestial_gate" -> celestialGate(b, v)
            "sanctuary" -> sanctuary(b, v)
            else -> { b.wall(2, H - 10, W - 4, 10); b.gable(1, H - 15, W - 2, 6) }
        }
        // Deterministic instance-level ornamentation creates distinct regional buildings
        // without storing thousands of hand-authored duplicate sprites.
        proceduralFinish(b, bt.arch, variant)
        // Culture-specific finishing makes the same civic purpose read differently
        // across peoples, without replacing the authored archetype or its era palette.
        culturalFinish(b, bt.arch)
        b.outline()
        return BSprite(W, H, b.a)
    }

    /**
     * Adds a reproducible architectural identity per placed building. The variant is
     * an instance seed, not a catalogue index: the same building can have many distinct
     * facades while retaining its authored silhouette, footprint and cultural language.
     */
    private fun proceduralFinish(b: B, arch: String, variant: Int) {
        val v = variant and 0x7fffffff
        val w = b.w
        val h = b.h
        val center = w / 2
        val facadeY = (h * 0.62f).toInt().coerceIn(5, h - 2)
        val accent = b.p.accent
        val trim = b.p.trim
        val glass = b.p.glass
        when (v % 8) {
            0 -> {
                // Carved lintel and a small heraldic crest.
                b.rect(max(1, center - 3), facadeY, 7.coerceAtMost(w - 2), 1, trim)
                b.set(center, max(0, facadeY - 2), accent)
            }
            1 -> {
                // Paired vertical timber/stone ribs.
                if (w >= 16) {
                    b.rect(2, facadeY - 3, 1, min(5, h - facadeY + 2), trim)
                    b.rect(w - 3, facadeY - 3, 1, min(5, h - facadeY + 2), trim)
                }
            }
            2 -> {
                // Coloured upper windows; lit at night by the renderer's palette.
                b.set(max(1, center - 3), max(2, facadeY - 3), glass)
                b.set(min(w - 2, center + 3), max(2, facadeY - 3), glass)
                b.set(center, max(1, facadeY - 5), accent)
            }
            3 -> {
                // Small roof pennant, scaled to avoid overhanging the sprite.
                if (h >= 16) {
                    b.rect(center, 1, 1, 4, trim)
                    b.rect(min(w - 2, center + 1), 1, 3.coerceAtMost(w - center - 2), 2, accent)
                }
            }
            4 -> {
                // Stone course and corner quoins.
                b.rect(1, facadeY, w - 2, 1, lt(b.p.wall, 0.78f))
                b.rect(1, facadeY - 2, 2, 2, b.p.wallLight)
                b.rect(w - 3, facadeY - 2, 2, 2, b.p.wallLight)
            }
            5 -> {
                // Arcane/royal inlay, kept subtle on ordinary homes.
                if (arch.startsWith("temple") || arch.startsWith("tower") || arch.startsWith("hall") ||
                    arch.startsWith("shrine") || arch.startsWith("portal") || arch.startsWith("sanctuary")) {
                    b.glow(center, max(1, facadeY - 4), accent)
                    b.set(center, max(1, facadeY - 6), 0xFFFFFF)
                } else {
                    b.rect(max(1, center - 2), facadeY - 1, 5.coerceAtMost(w - 2), 1, trim)
                }
            }
            6 -> {
                // Decorative roof-edge pattern.
                val roofY = max(0, facadeY - 6)
                for (x in 2 until w - 2 step 4) b.set(x, roofY, if ((x / 4) % 2 == 0) accent else trim)
            }
            else -> {
                // Twin entrance lamps or carved posts.
                b.set(max(1, center - 4), facadeY, accent)
                b.set(min(w - 2, center + 4), facadeY, accent)
                if (h >= 24) {
                    b.rect(max(1, center - 5), facadeY + 1, 1, 2, trim)
                    b.rect(min(w - 2, center + 5), facadeY + 1, 1, 2, trim)
                }
            }
        }

        // Four independently selected 4-bit motif channels multiply the original
        // eight crest styles into a large, deterministic family of regional designs.
        // Every primitive clips to the sprite bounds, so tiny huts remain safe.
        val facadePattern = (v ushr 3) and 15
        val roofPattern = (v ushr 7) and 15
        val windowPattern = (v ushr 11) and 15
        val entryPattern = (v ushr 15) and 15
        val left = 2.coerceAtMost(w - 1)
        val right = (w - 3).coerceAtLeast(left)
        val top = (facadeY - 5).coerceAtLeast(1)
        val span = (right - left + 1).coerceAtLeast(1)

        when (facadePattern) {
            1 -> for (x in left until w - 2 step 3) b.rect(x, facadeY - 1, 1, 3.coerceAtMost(h - facadeY), trim)
            2 -> { b.rect(left, top, span, 1, trim); b.rect(left, facadeY - 2, span, 1, trim) }
            3 -> { b.line(left, facadeY - 3, w / 2, top, accent); b.line(right, facadeY - 3, w / 2, top, accent) }
            4 -> for (y in top..facadeY step 3) b.rect(left, y, span, 1, lt(b.p.wall, 0.82f))
            5 -> { b.rect(left, top, 2, facadeY - top, b.p.wallLight); b.rect(right - 1, top, 2, facadeY - top, b.p.wallLight) }
            6 -> { b.set(w / 2, top, accent); b.set(w / 2 - 1, top + 1, accent); b.set(w / 2 + 1, top + 1, accent) }
            7 -> for (x in left until w - 2 step 4) b.set(x, facadeY - 2, if ((x / 4) % 2 == 0) trim else accent)
            8 -> { b.line(left, facadeY - 1, w / 2, top, trim); b.line(right, facadeY - 1, w / 2, top, trim) }
            9 -> { b.rect(left, facadeY - 3, span, 1, accent); b.rect(left, facadeY - 1, span, 1, trim) }
            10 -> for (x in left..right step 2) b.set(x, top + ((x - left) % 3), accent)
            11 -> { b.rect(w / 2 - 1, top, 3, 2, trim); b.rect(w / 2 - 2, top + 2, 5, 1, accent) }
            12 -> { b.rect(left, top, 1, facadeY - top, accent); b.rect(right, top, 1, facadeY - top, accent) }
            13 -> for (y in top..facadeY step 2) b.set(w / 2, y, accent)
            14 -> { b.line(left, facadeY - 2, w / 2, top, trim); b.line(w / 2, top, right, facadeY - 2, trim) }
            15 -> { b.rect(left, top, span, 1, accent); b.set(w / 2, top + 1, 0xFFFFFF) }
        }
        when (roofPattern) {
            1 -> for (x in 1 until w - 1 step 3) b.set(x, 1, accent)
            2 -> { b.rect(left, 2, span, 1, trim); b.rect(left + 2, 3, (span - 4).coerceAtLeast(1), 1, accent) }
            3 -> { b.set(w / 2, 0, accent); b.set(w / 2 - 1, 1, trim); b.set(w / 2 + 1, 1, trim) }
            4 -> for (x in 2 until w - 2 step 4) b.rect(x, 0, 2, 2, trim)
            5 -> { b.line(1, 4, w / 2, 0, accent); b.line(w / 2, 0, w - 2, 4, accent) }
            6 -> b.rect(left, 0, span, 1, accent)
            7 -> for (x in 2 until w - 2 step 3) b.set(x, 3, if (x % 2 == 0) accent else trim)
            8 -> { b.set(1, 2, accent); b.set(w - 2, 2, accent); b.set(w / 2, 0, accent) }
            9 -> { b.rect(w / 2 - 2, 1, 5, 1, accent); b.set(w / 2, 0, 0xFFFFFF) }
            10 -> for (x in 1 until w - 1 step 5) b.rect(x, 1, 1, 3, trim)
            11 -> { b.line(2, 2, w / 2, 0, trim); b.line(w / 2, 0, w - 3, 2, trim) }
            12 -> for (x in 2 until w - 2 step 2) b.set(x, 0, if (x % 4 == 0) accent else trim)
            13 -> { b.rect(1, 1, 3, 1, accent); b.rect(w - 4, 1, 3, 1, accent) }
            14 -> { b.set(w / 2 - 1, 0, accent); b.set(w / 2, 0, 0xFFFFFF); b.set(w / 2 + 1, 0, accent) }
            15 -> { b.rect(left, 3, span, 1, accent); b.rect(left + 2, 1, (span - 4).coerceAtLeast(1), 1, trim) }
        }
        when (windowPattern) {
            1 -> for (x in left..right step 4) b.rect(x, top + 1, 2, 2, glass)
            2 -> { b.rect(left, top + 1, 2, 3, glass); b.rect(right - 1, top + 1, 2, 3, glass) }
            3 -> { b.set(w / 2 - 2, top + 1, glass); b.set(w / 2, top, accent); b.set(w / 2 + 2, top + 1, glass) }
            4 -> for (x in left..right step 3) b.set(x, top + 2, glass)
            5 -> { b.rect(w / 2 - 1, top + 1, 3, 2, glass); b.rect(w / 2, top + 1, 1, 2, trim) }
            6 -> { b.rect(left, top + 1, 1, 3, accent); b.rect(right, top + 1, 1, 3, accent) }
            7 -> for (x in left..right step 4) { b.set(x, top + 1, glass); b.set(x + 1, top + 2, glass) }
            8 -> { b.rect(left, top + 1, span, 1, glass); b.rect(left, top + 3, span, 1, trim) }
            9 -> for (x in left..right step 5) b.rect(x, top + 1, 2, 3, accent)
            10 -> { b.set(w / 2 - 1, top + 1, glass); b.set(w / 2 + 1, top + 1, glass); b.set(w / 2, top + 2, accent) }
            11 -> for (x in left..right step 3) b.rect(x, top + 1, 1, 3, glass)
            12 -> { b.rect(left, top + 1, 2, 2, glass); b.rect(right - 1, top + 1, 2, 2, glass); b.set(w / 2, top + 2, accent) }
            13 -> for (x in left..right step 4) b.set(x, top + 1, if (x % 2 == 0) glass else accent)
            14 -> { b.rect(w / 2 - 2, top + 1, 5, 1, glass); b.rect(w / 2 - 1, top + 2, 3, 1, trim) }
            15 -> { b.set(left, top + 1, accent); b.set(w / 2, top + 1, glass); b.set(right, top + 1, accent) }
        }
        when (entryPattern) {
            1 -> { b.rect(w / 2 - 2, facadeY - 2, 1, 4, trim); b.rect(w / 2 + 2, facadeY - 2, 1, 4, trim) }
            2 -> { b.rect(w / 2 - 2, facadeY - 1, 5, 1, accent); b.set(w / 2, facadeY - 2, accent) }
            3 -> { b.set(w / 2 - 3, facadeY, accent); b.set(w / 2 + 3, facadeY, accent) }
            4 -> { b.rect(w / 2 - 1, facadeY - 3, 3, 1, trim); b.rect(w / 2 - 2, facadeY - 2, 5, 1, trim) }
            5 -> { b.line(w / 2 - 3, facadeY, w / 2, facadeY - 3, accent); b.line(w / 2 + 3, facadeY, w / 2, facadeY - 3, accent) }
            6 -> { b.rect(w / 2 - 3, facadeY + 1, 1, 2, trim); b.rect(w / 2 + 3, facadeY + 1, 1, 2, trim) }
            7 -> { b.set(w / 2, facadeY - 3, 0xFFFFFF); b.set(w / 2, facadeY - 2, accent) }
            8 -> { b.rect(w / 2 - 2, facadeY, 5, 1, trim); b.set(w / 2, facadeY - 1, accent) }
            9 -> { b.set(w / 2 - 2, facadeY - 1, accent); b.set(w / 2 + 2, facadeY - 1, accent) }
            10 -> { b.rect(w / 2 - 1, facadeY - 2, 3, 3, accent); b.set(w / 2, facadeY - 1, 0xFFFFFF) }
            11 -> { b.rect(w / 2 - 3, facadeY - 1, 1, 3, trim); b.rect(w / 2 + 3, facadeY - 1, 1, 3, trim) }
            12 -> { b.line(w / 2 - 2, facadeY - 2, w / 2, facadeY - 4, trim); b.line(w / 2, facadeY - 4, w / 2 + 2, facadeY - 2, trim) }
            13 -> { b.set(w / 2, facadeY - 4, accent); b.set(w / 2 - 1, facadeY - 3, trim); b.set(w / 2 + 1, facadeY - 3, trim) }
            14 -> { b.rect(w / 2 - 2, facadeY + 1, 1, 2, accent); b.rect(w / 2 + 2, facadeY + 1, 1, 2, accent) }
            15 -> { b.rect(w / 2 - 1, facadeY - 1, 3, 1, 0xFFFFFF); b.set(w / 2, facadeY - 2, accent) }
        }
    }

    /**
     * Small, bounded pixel-art motifs that give each civilization a recognizable
     * architectural signature. The base archetype remains responsible for function;
     * this pass adds regional craft traditions and scales naturally with the footprint.
     */
    private fun culturalFinish(b: B, arch: String) {
        val w = b.w
        val h = b.h
        if (w < 16 || h < 16) return

        val center = w / 2
        val upper = (h * 0.22f).toInt().coerceAtLeast(1)
        val lower = (h * 0.72f).toInt().coerceAtMost(h - 1)
        val civic = arch.startsWith("hall") || arch.startsWith("castle") ||
            arch.startsWith("temple") || arch.startsWith("cathedral") ||
            arch.startsWith("manor") || arch.startsWith("tower") ||
            arch.startsWith("obelisk") || arch.startsWith("reliquary") ||
            arch.startsWith("sanctuary") || arch.startsWith("celestial_gate")
        val arcane = arch.startsWith("temple") || arch.startsWith("pagoda") ||
            arch.startsWith("shrine") || arch.startsWith("portal") ||
            arch.startsWith("circle") || arch.startsWith("tower") ||
            arch.startsWith("obelisk") || arch.startsWith("reliquary") ||
            arch.startsWith("sanctuary") || arch.startsWith("celestial_gate")

        when (b.style) {
            0 -> {
                // Human builders favor readable timber framing, heraldic roof crests
                // and balanced civic facades.
                if (arch.startsWith("house") || arch.startsWith("long") || arch.startsWith("hall")) {
                    val wood = lt(b.p.trim, 0.88f)
                    b.line(2, lower, center, upper, wood)
                    b.line(w - 3, lower, center, upper, wood)
                    if (w >= 24) b.line(center, upper, center, lower, b.p.trim)
                }
                if (civic) {
                    b.rect(center, 0, 1, (h * 0.12f).toInt().coerceAtLeast(2), b.p.trim)
                    b.set(center, 0, b.p.accent)
                    if (w >= 32) {
                        b.set(center - 2, 2, b.p.accent)
                        b.set(center + 2, 2, b.p.accent)
                    }
                }
            }
            1 -> {
                // Elven structures carry living-wood tracery and leaf-like roof tips.
                val leaf = if (b.era >= 8) 0x5AD8B8 else 0x4A9A58
                b.line(1, lower, center, upper, leaf)
                b.line(w - 2, lower, center, upper, leaf)
                b.set(1, lower - 1, 0x9AE8A0)
                b.set(w - 2, lower - 1, 0x9AE8A0)
                if (civic || arcane) {
                    b.set(center, 0, 0xB8F0C8)
                    b.set(center - 1, 1, leaf)
                    b.set(center + 1, 1, leaf)
                }
                if (w >= 32) {
                    b.line(3, lower - 2, 6, lower - 5, leaf)
                    b.line(w - 4, lower - 2, w - 7, lower - 5, leaf)
                }
            }
            2 -> {
                // Orcish construction emphasizes heavy iron straps, angular braces
                // and visible clan colors rather than delicate ornament.
                val iron = if (b.era >= 8) 0x65717D else 0x51433B
                if (h >= 24) {
                    b.rect(1, lower, w - 2, 2, iron)
                    b.rect(2, lower - 3, 2, 4, b.p.wallLight)
                    b.rect(w - 4, lower - 3, 2, 4, b.p.wallLight)
                }
                b.line(2, upper, (w * 0.28f).toInt(), upper + 4, iron)
                b.line(w - 3, upper, (w * 0.72f).toInt(), upper + 4, iron)
                if (civic || arch.startsWith("wall") || arch.startsWith("range")) {
                    b.rect(center - 1, 0, 3, 4, b.p.accent)
                    b.set(center, 1, 0xF0D080)
                }
            }
            3 -> {
                // Dwarven craft uses stone ribs, copper rivets and rune-lit keystones.
                val rib = if (b.era >= 8) 0x788895 else lt(b.p.trim, 0.9f)
                if (h >= 24) {
                    b.rect(1, upper, 2, lower - upper, rib)
                    b.rect(w - 3, upper, 2, lower - upper, rib)
                    for (y in upper + 4 until lower step 6) {
                        b.set(2, y, 0xD0A85A)
                        b.set(w - 3, y, 0xD0A85A)
                    }
                }
                if (arcane) {
                    val rune = if (b.era >= 8) 0x65D8F0 else 0xE0B85A
                    b.set(center, upper, rune)
                    b.set(center - 1, upper + 1, rune)
                    b.set(center + 1, upper + 1, rune)
                }
            }
        }

        // Later eras expose a restrained energy seam on large civic and research
        // structures; it is deliberately pixel-sparse to preserve the sprite silhouette.
        if (b.era >= 9 && w >= 24 && (civic || arcane || arch.startsWith("lab") ||
                arch.startsWith("reactor") || arch.startsWith("factory"))) {
            val seam = if (b.style == 1) 0x62E8C8 else if (b.style == 2) 0xFF8058 else 0x70D8F0
            b.set(center, upper + 3, seam)
            if (h >= 32) {
                b.set(center, upper + 6, seam)
                b.set(center, upper + 9, seam)
            }
        }
    }

    // ------------------------------------------------------------------ monumental and high-fantasy architecture

    private fun worldTree(b: B, v: String) {
        val w = b.w; val h = b.h; val cx = w / 2
        val bark = if (b.era >= 8) 0x6A8A78 else 0x765236
        val leaf = if (b.style == 1) 0x55B86A else 0x3E9858
        b.rect(cx - 3, h / 2, 6, h / 2 - 3, bark)
        b.rect(cx - 1, h / 2, 2, h / 2 - 3, 0xB08A56)
        b.line(cx - 1, h - 5, cx - w / 4, h - 1, bark)
        b.line(cx + 1, h - 5, cx + w / 4, h - 1, bark)
        b.line(cx, h / 2 + 4, cx - w / 4, h / 3, bark)
        b.line(cx, h / 2 + 4, cx + w / 4, h / 3, bark)
        val crownY = h / 3
        b.disc(cx, crownY, min(w, h) / 3, leaf)
        b.disc(cx - w / 5, crownY + 3, min(w, h) / 6, lt(leaf, 1.16f))
        b.disc(cx + w / 5, crownY + 3, min(w, h) / 6, lt(leaf, 0.88f))
        for (i in 0 until 7) {
            val x = 4 + ((i * 17 + b.seed) and 31) % (w - 8)
            val y = crownY - 4 + (i % 3) * 5
            b.glow(x, y, if (i % 2 == 0) 0xE8D878 else 0x8AE8C0)
        }
        b.rect(2, h - 4, w - 4, 3, 0x6A5940)
        b.rect(4, h - 5, w - 8, 1, 0xB8A070)
        if (v == "ancient") {
            b.disc(cx, crownY - 2, 3, 0xFFE880)
            b.set(cx, crownY - 2, 0xFFFFFF)
        }
    }

    private fun citadel(b: B, v: String) {
        val w = b.w; val h = b.h; val p = b.p
        val stone = if (v == "crystal") 0x9AB8C8 else if (v == "black") 0x555B68 else 0x969A9C
        val tower = max(7, w / 5)
        b.wall(tower, h / 3, w - tower * 2, h * 2 / 3, stone)
        b.wall(1, h / 4, tower, h * 3 / 4, lt(stone, 0.92f))
        b.wall(w - tower - 1, h / 4, tower, h * 3 / 4, lt(stone, 0.92f))
        b.crenel(1, h / 4 - 2, tower)
        b.crenel(w - tower - 1, h / 4 - 2, tower)
        b.wall(w / 2 - tower / 2, 3, tower, h - 3, lt(stone, 1.08f))
        b.crenel(w / 2 - tower / 2, 1, tower)
        b.gable(w / 2 - tower / 2 - 1, 0, tower + 2, 5, p.roof)
        b.rect(w / 2 - 3, h - 12, 6, 12, p.door)
        b.rect(w / 2 - 4, h - 13, 8, 1, p.trim)
        b.flag(w / 2 - 1, 5, if (v == "crystal") 0x75DDF0 else p.accent)
        for (x in intArrayOf(tower / 2, w - tower / 2 - 1)) {
            b.rect(x - 1, h / 2, 2, 4, 0x222A38)
            b.set(x, h / 2 + 1, 0xF0D080)
        }
        if (v == "crystal") {
            b.glow(w / 2, h / 3, 0xA8F0FF)
            b.glow(w / 2 - 2, h / 3 + 3, 0x65C8F0)
            b.glow(w / 2 + 2, h / 3 + 3, 0x65C8F0)
        }
    }

    private fun observatory(b: B, v: String) {
        val w = b.w; val h = b.h; val cx = w / 2
        val baseY = h - 10
        b.wall(4, baseY, w - 8, 10, 0xA6AAB0)
        for (x in 7 until w - 5 step 8) b.column(x, baseY + 1, 8)
        b.rect(1, h - 2, w - 2, 2, 0x626A78)
        val domeR = min(w / 3, h / 2 - 2).coerceAtLeast(5)
        b.domeShape(cx, baseY + 1, domeR, if (v == "astral") 0x465A8A else 0x7D8795)
        b.rect(cx - 1, baseY - domeR, 2, domeR / 2, 0x404A5C)
        b.line(cx, baseY - domeR / 2, cx + w / 3, baseY - domeR - 4, 0xAEBAC8)
        b.line(cx + w / 3 - 2, baseY - domeR - 4, cx + w / 3 + 2, baseY - domeR - 4, 0xE8F0FF)
        b.glow(cx, baseY - domeR + 2, if (v == "astral") 0xC888FF else 0x75DDF0)
        for (i in 0 until 5) b.set(5 + i * ((w - 10) / 5), h - 5, 0xE8C878)
    }

    private fun skyForge(b: B, v: String) {
        val w = b.w; val h = b.h; val cx = w / 2
        val metal = if (v == "star") 0x596A82 else 0x73777F
        b.wall(3, h / 3, w - 6, h * 2 / 3, 0x777C86)
        b.rect(2, h / 3 - 2, w - 4, 3, metal)
        b.gable(3, h / 3 - 9, w - 6, 8, 0x424D60)
        for (x in intArrayOf(7, w - 12)) {
            b.rect(x, 1, 5, h / 2, metal)
            b.rect(x - 1, 1, 7, 2, 0x343D4B)
            b.glow(x + 2, 0, if (v == "star") 0xA8E8FF else 0xFF9A40)
        }
        b.rect(cx - 7, h / 2, 14, h / 2 - 2, 0x242A38)
        b.rect(cx - 5, h / 2 + 2, 10, h / 2 - 5, 0x3A4660)
        b.disc(cx, h - 9, 6, if (v == "star") 0x5A78C8 else 0xC87838)
        b.disc(cx, h - 9, 3, if (v == "star") 0xA8F0FF else 0xFFE070)
        b.disc(cx, h - 9, 1, 0xFFFFFF)
        for (x in 4 until w - 4 step 6) b.rect(x, h - 3, 3, 1, 0xE0B85A)
    }

    private fun sanctum(b: B, v: String) {
        val w = b.w; val h = b.h; val cx = w / 2
        val glow = if (v == "levitating") 0x9A78FF else 0x70D8F0
        b.rect(5, h - 9, w - 10, 5, 0x858A9A)
        b.rect(2, h - 4, w - 4, 2, 0x4A5264)
        for (x in 7 until w - 5 step 8) b.column(x, h - 18, 9)
        b.rect(4, h - 19, w - 8, 2, 0xC0B8D8)
        b.gable(cx - 8, h - 27, 16, 9, 0x6654A0)
        b.disc(cx, h / 3, 5, glow)
        b.disc(cx, h / 3, 2, 0xF0F8FF)
        b.line(cx, h / 3 + 5, cx, h - 20, glow)
        for (i in 0 until 4) {
            val side = if (i % 2 == 0) -1 else 1
            val x = cx + side * (w / 3 + (i / 2) * 3)
            val y = h / 3 + (i / 2) * 9
            b.disc(x, y, 3, 0x777D9A)
            b.set(x, y - 1, 0xD8E8F8)
            b.line(x, y + 3, x - side * 2, y + 6, 0xA8B8D0)
        }
        for (i in 0 until 6) {
            val x = 4 + ((i * 11 + b.seed) and 31) % (w - 8)
            b.set(x, h / 3 - 5 - (i % 3) * 3, if (i % 2 == 0) 0xE8D8FF else 0x8AE8F0)
        }
    }


    /** Monumental rune-carved spires with a distinct silhouette at every culture scale. */
    private fun obelisk(b: B, v: String) {
        val w=b.w; val h=b.h; val cx=w/2
        val stone=if(v=="eternal") 0x655A86 else b.p.wall
        b.rect(cx-w/5,h-5,w*2/5,3,0x4A4658)
        b.rect(cx-w/7,h/3,w*2/7,h*2/3-4,stone)
        b.gable(cx-w/7-2,2,w*2/7+4,h/3,if(v=="eternal") 0x8B78C8 else b.p.trim)
        b.rect(cx-1,h/3,2,h*2/3-7,0xC9A85A)
        b.line(cx,h/3+3,cx-w/9,h-9,0xA8E8FF)
        b.line(cx,h/3+3,cx+w/9,h-9,0xA8E8FF)
        b.disc(cx,h/3+2,3,if(v=="eternal") 0xD8C8FF else 0x70D8F0)
        b.disc(cx,h/3+2,1,0xFFFFFF)
        for(y in h/2 until h-7 step 6){b.set(cx-2,y,0xE8D080);b.set(cx+2,y,0xE8D080)}
        b.glow(cx,2,0xFFFFFF)
    }

    /** A guarded reliquary whose central relic is visible through a luminous glass case. */
    private fun reliquary(b: B, v: String) {
        val w=b.w; val h=b.h; val cx=w/2
        b.wall(3,h/2,w-6,h/2-2,0x777C8A)
        b.rect(4,h/2-2,w-8,2,b.p.trim)
        b.rect(cx-w/4,4,w/2,h/2,0x343C58)
        b.rect(cx-w/4+2,6,w/2-4,h/2-4,if(v=="soul") 0x526A9A else 0x4A8A8A)
        b.gable(cx-w/4,1,w/2,5,b.p.roof)
        b.disc(cx,h/2-3,max(2,w/9),if(v=="soul") 0xB88AFF else 0xFFD86A)
        b.disc(cx,h/2-3,2,0xFFFFFF)
        b.column(5,h/2,w/7); b.column(w-7,h/2,w/7)
        b.door(cx-3,h-8,6,8)
        for(x in 4 until w-4 step 5)b.set(x,h-2,0xC9A227)
    }

    /** A traversable-looking dimensional arch with a bright portal aperture. */
    private fun celestialGate(b: B, v: String) {
        val w=b.w; val h=b.h
        val cx=w/2; val portal=if(v=="portal") 0x9A78FF else 0x70D8F0
        b.rect(2,h-5,w-4,4,0x626A78)
        b.rect(4,h/3,4,h*2/3-4,b.p.wall)
        b.rect(w-8,h/3,4,h*2/3-4,b.p.wall)
        b.gable(2,1,w-4,h/3+2,b.p.roof)
        b.rect(cx-1,h/3+2,2,h*2/3-7,b.p.trim)
        b.rect(8,h/2,w-16,h/2-5,0x22243A)
        b.disc(cx,h/2+2,max(3,w/7),portal)
        b.disc(cx,h/2+2,max(1,w/14),0xE8F8FF)
        for(y in h/2-4 until h-5 step 4){b.set(5,y,0xE8D080);b.set(w-6,y,0xE8D080)}
        b.glow(cx,2,0xFFFFFF)
    }

    /** A grand sacred hall crowned by a sun-disc and layered luminous roof. */
    private fun sanctuary(b: B, v: String) {
        val w=b.w; val h=b.h; val cx=w/2
        b.rect(2,h-4,w-4,3,0x777C86)
        b.wall(5,h/2,w-10,h/2-3,0xC2B99F)
        for(x in 8 until w-7 step 8)b.column(x,h/2-1,h/2-3)
        b.gable(2,h/2-7,w-4,8,if(v=="solar") 0xC9A64A else b.p.roof)
        b.disc(cx,h/3, min(7,w/5),if(v=="solar") 0xFFD86A else 0x9A78FF)
        b.disc(cx,h/3, max(2,min(4,w/8)),0xFFFFFF)
        b.line(cx,h/3+7,cx,h-8,0xE8D080)
        for(i in 0 until 8){
            val x=cx + (if(i%2==0) -1 else 1)*(w/4 + (i/2)*2)
            val y=h/3 + (i/4)*4
            b.set(x,y,if(i%2==0) 0xFFF0A0 else 0xA8E8FF)
        }
        b.door(cx-3,h-8,6,8)
    }

    // ------------------------------------------------------------------ housing
    private fun hut(b: B, v: String) {
        val p = b.p
        when (v) {
            "hide" -> { for (r in 0 until 11) { val half = r * 5 / 10 + 1; b.rect(8 - half, 4 + r, half * 2, 1, if (r % 3 == 0) 0xA88A5A else 0xC0A070) }; b.rect(7, 11, 3, 4, 0x3A2A1E); b.rect(7, 1, 1, 4, 0x6A4A2E); b.set(8, 0, p.accent) }
            "mat" -> { b.rect(3, 6, 1, 9, p.trim); b.rect(12, 6, 1, 9, p.trim); b.gable(1, 2, 14, 5, p.roof); b.rect(4, 13, 8, 2, 0xB89A5A); b.rect(5, 11, 6, 2, 0xE8D890) ; b.set(8, 10, 0xE8C8A0) }
            else -> {
                b.wall(3, 9, 10, 6)
                b.gable(1, 3, 14, 7, if (b.era <= 1) 0xC8A858 else b.p.roof)
                b.door(7, 11, 3, 4)
                b.rect(10, 10, 2, 2, b.p.glass)
                if (v == "totem") { b.rect(13, 3, 2, 12, 0x7A5A32); b.rect(13, 4, 2, 2, 0xC83030); b.rect(13, 8, 2, 2, 0xE8C840); b.set(12, 5, 0x3A8A3A); b.set(15, 5, 0x3A8A3A) }
            }
        }
    }

    private fun longHouse(b: B, v: String) {
        val W = b.w
        b.wall(2, 8, W - 4, 8)
        b.gable(0, 2, W, 7, b.p.roof)
        b.chimney(W - 8, 0, 4)
        b.door(W / 2 - 1, 11, 3, 5)
        b.windows(5, 10, 2, 1)
        b.windows(W - 12, 10, 2, 1)
        if (v == "inn") { b.rect(W - 4, 6, 1, 8, 0x4A3A2A); b.rect(W - 6, 5, 5, 3, b.p.accent); b.set(W - 4, 6, 0xFFFFFF) }
    }

    private fun house(b: B, v: String) {
        val p = b.p
        b.wall(2, 8, 12, 8)
        b.gable(0, 2, 16, 7, if (v == "brick" || v == "stone" || v == "") p.roof else p.roof)
        b.chimney(11, 0, 5)
        b.windows(4, 10, 1, 1); b.door(8, 11, 3, 5)
        when (v) {
            "oven" -> { b.rect(12, 3, 3, 12, lt(p.wall, 0.7f)); b.glow(13, 12, 0xFFA030); b.set(13, 1, 0xC8C8C8); b.set(14, 0, 0xB0B0B0) }
            "loom" -> { b.rect(0, 9, 1, 7, 0x6A4A2E); b.rect(0, 9, 3, 1, 0x6A4A2E); for (i in 10 until 15 step 2) b.rect(1, i, 2, 1, p.accent) }
            "post" -> b.flag(14, 0)
            "cross" -> { b.rect(7, 4, 2, 5, 0xE02A2A); b.rect(5, 6, 6, 2, 0xE02A2A) }
            "wire" -> { b.rect(14, 3, 1, 13, 0x5A4630); b.line(14, 4, 4, 5, 0x1A1A1A); b.line(14, 6, 4, 7, 0x1A1A1A) }
            "enchant" -> { b.glow(6, 5, 0xC888FF); b.glow(9, 4, 0xFFE880); b.glow(11, 6, 0x88E8FF) }
        }
    }

    private fun block(b: B, v: String) {
        val p = b.p
        val W = b.w; val H = b.h
        b.wall(1, 5, W - 2, H - 5)
        b.flat(2, 3, W - 4, if (b.era >= 8) 0x6A6E76 else p.roofDark)
        b.rect(1, 2, W - 2, 1, p.trim)
        val cols = (W - 6) / 5; val rows = (H - 10) / 6
        b.windows(4, 8, max(2, cols), max(1, rows), 2, 3, 5, 6)
        b.door(W / 2 - 1, H - 5, 3, 5)
        if (v == "hospital") { b.rect(W / 2 - 1, 3, 3, 7, 0xE02A2A); b.rect(W / 2 - 3, 5, 7, 3, 0xE02A2A); b.rect(W / 2 - 1, 4, 3, 5, 0xFFFFFF); b.rect(W / 2 - 2, 5, 5, 3, 0xFFFFFF); b.rect(W / 2, 3, 1, 7, 0xE02A2A) }
        if (v == "brick") { b.chimney(W - 6, 0, 4) }
    }

    private fun tower(b: B, v: String) {
        val p = b.p
        val W = b.w; val H = b.h
        when (v) {
            "wood" -> {
                b.rect(4, 8, 8, H - 8, p.trim); b.rect(5, 9, 6, H - 9, 0x8A5A2A); b.rect(3, 4, 10, 4, 0x6A4A2E); b.gable(2, 0, 12, 5, p.roof)
                b.rect(4, 5, 2, 2, 0x201810); b.rect(10, 5, 2, 2, 0x201810); b.line(4, 14, 11, 8, 0x6A4A2E); b.door(7, H - 4, 3, 4)
            }
            "glass" -> {
                b.wall(2, 3, W - 4, H - 3, 0xB8C8D8)
                for (yy in 5 until H - 4 step 3) for (xx in 3 until W - 3 step 3) { b.rect(xx, yy, 2, 2, b.p.glass); b.set(xx, yy, 0xFFFFFF) }
                b.rect(W / 2, 0, 1, 4, 0x4A4E56); b.set(W / 2, 0, 0xFF3030); b.door(W / 2 - 1, H - 3, 3, 3)
            }
            "white" -> {
                b.wall(2, 4, W - 4, H - 4, 0xF0F4F8)
                for (yy in 6 until H - 6 step 5) { b.rect(0, yy, W, 2, 0x5ACA6A); b.rect(1, yy - 1, W - 2, 1, 0x7AE08A) }
                for (yy in 8 until H - 4 step 5) for (xx in 5 until W - 5 step 4) b.rect(xx, yy, 2, 2, 0x5AD0F8)
                b.rect(W / 2 - 1, 1, 3, 3, 0x7AE0F0)
            }
            "green" -> {
                b.wall(4, 4, 8, H - 4, 0xDDE6EE)
                for (yy in 6 until H - 3 step 4) { b.rect(5, yy, 6, 1, 0x4ACA5A); b.rect(5, yy + 1, 6, 1, 0xB8F0C0) }
                b.rect(6, 1, 4, 3, 0x7AE0F0); b.door(7, H - 3, 3, 3)
            }
            "light" -> {
                for (yy in 6 until H step 1) { val inset = (yy - 6) / 6; b.rect(4 + inset / 2, yy, 8 - inset, 1, if ((yy / 3) % 2 == 0) 0xF0F0F0 else 0xC83030) }
                b.rect(4, 3, 8, 3, 0x3A3E46); b.rect(5, 3, 6, 2, 0xFFE880); b.gable(3, 0, 10, 3, 0xC83030); b.door(7, H - 4, 3, 4)
            }
            "magic" -> {
                b.wall(4, 8, 8, H - 8, lt(0x7A6AA8, 1f)); for (yy in 10 until H - 4 step 5) b.rect(7, yy, 2, 3, 0xFFE880)
                b.gable(2, 2, 12, 7, 0x5A3AA8); b.rect(7, 0, 2, 3, 0x5A3AA8); b.disc(8, 0, 2, 0xC888FF); b.set(8, 0, 0xFFFFFF)
                b.door(7, H - 4, 3, 4); b.glow(4, 12, 0x88E8FF); b.glow(11, 17, 0xFF88E8)
            }
            else -> { b.wall(4, 4, 8, H - 4); b.gable(2, 0, 12, 5); b.door(7, H - 4, 3, 4) }
        }
    }

    private fun manor(b: B) {
        val p = b.p
        b.wall(1, 14, 30, 18); b.wall(8, 8, 16, 24)
        b.gable(6, 2, 20, 8, p.roof); b.gable(0, 10, 10, 5, p.roof); b.gable(22, 10, 10, 5, p.roof)
        b.windows(3, 18, 2, 2, 2, 3, 4, 6); b.windows(21, 18, 2, 2, 2, 3, 4, 6); b.windows(11, 12, 3, 1, 2, 3, 4, 5)
        b.door(14, 25, 4, 7); b.rect(12, 31, 8, 1, p.trim); b.chimney(20, 0, 5); b.flag(8, 0)
    }

    private fun rowHouses(b: B) {
        val cols = intArrayOf(b.p.roof, lt(b.p.roof, 1.2f), mix(b.p.roof, b.p.accent, 0.6f), b.p.roofDark)
        for (i in 0 until 4) {
            val x = i * 8
            b.wall(x, 8, 8, 8); b.gable(x, 3, 8, 6, cols[i]); b.rect(x + 2, 10, 2, 2, b.p.glass); b.rect(x + 4, 12, 2, 4, b.p.door)
        }
    }

    // ------------------------------------------------------------------ ritual and cultivation grounds
    private fun circle(b: B, v: String) {
        val W = b.w; val H = b.h
        val cx = W / 2; val cy = H - H / 3 - 1
        val rx = W / 2 - 2; val ry = H / 4
        fun ring(r: Float, c: Int) { for (i in 0 until 90) { val a = i * 0.0698; b.set((cx + rx * r * cos(a)).toInt(), (cy + ry * r * sin(a)).toInt(), c) } }
        when (v) {
            "stone" -> { b.disc(8, 12, 5, 0x6A6A60); for (i in 0 until 6) { val a = i * 1.047; val x = (8 + 5 * cos(a)).toInt(); val y = (12 + 3 * sin(a)).toInt(); b.rect(x, y - 3, 2, 4, 0x9A9A92); b.rect(x, y - 3, 1, 4, 0xB8B8B0) }; b.glow(8, 12, 0xFF8A30) }
            "array", "summon", "ley", "ascend" -> {
                val col = when (v) { "array" -> 0x5AF0E0; "summon" -> 0xB868FF; "ley" -> 0x6AF08A; else -> 0xFFE070 }
                b.rect(2, cy - ry + 1, W - 4, ry * 2 + 2, 0x2A2A38)
                ring(1.0f, col); ring(0.72f, lt(col, 0.8f)); ring(0.42f, col)
                for (i in 0 until 8) { val a = i * 0.785; val x = (cx + rx * 0.86 * cos(a)).toInt(); val y = (cy + ry * 0.86 * sin(a)).toInt(); b.rect(x - 1, y - 1, 2, 2, 0xFFFFFF) }
                for (i in 0 until 4) { val a = i * 1.571 + 0.785; b.line(cx, cy, (cx + rx * 0.9 * cos(a)).toInt(), (cy + ry * 0.9 * sin(a)).toInt(), lt(col, 0.7f)) }
                b.disc(cx, cy, 2, 0xFFFFFF); b.disc(cx, cy, 1, col)
                if (v == "ascend") for (i in 0 until 4) { val x = if (i % 2 == 0) 3 else W - 6; val y = if (i < 2) cy - ry else cy + ry - 1; b.rect(x, y - 8, 3, 9, 0xE8E0C8); b.rect(x, y - 8, 3, 1, 0xFFE070) }
                if (v == "ley") b.rect(cx - 1, cy - 10, 2, 10, 0xC8FFD8)
            }
            else -> b.disc(8, 12, 5, 0x6A6A60)
        }
    }

    private fun totem(b: B) {
        b.rect(6, 2, 4, 13, 0x7A5A32); b.rect(6, 2, 1, 13, 0x9A7A4A)
        b.rect(6, 3, 4, 3, 0xC83030); b.set(7, 4, 0xFFFFFF); b.set(9, 4, 0xFFFFFF)
        b.rect(6, 7, 4, 3, 0xE8C840); b.set(7, 8, 0x201810); b.set(9, 8, 0x201810)
        b.rect(6, 11, 4, 3, 0x3A8A5A); b.rect(3, 6, 3, 1, 0x5AAA5A); b.rect(10, 6, 3, 1, 0x5AAA5A); b.set(7, 0, b.p.accent); b.set(8, 1, b.p.accent)
    }

    // ------------------------------------------------------------------ farm, food, industry
    private fun barn(b: B, v: String) {
        val W = b.w; val p = b.p
        val roofC = if (v == "red") 0xB03A2E else if (v == "big") p.roofDark else p.roof
        b.wall(1, 7, W - 2, 9, if (v == "red") 0xA8402E else p.wall)
        b.gable(0, 1, W, 7, roofC)
        b.rect(W / 2 - 3, 9, 6, 7, p.door); b.line(W / 2 - 3, 9, W / 2 + 2, 15, p.trim); b.line(W / 2 + 2, 9, W / 2 - 3, 15, p.trim)
        if (v == "stable") { b.rect(W - 7, 9, 4, 3, 0xA86A3A); b.rect(W - 6, 8, 2, 2, 0xC88A4A) }
        if (v == "wood") b.windows(3, 8, 1, 1)
        if (v == "big") { b.rect(2, 8, 4, 7, p.door); b.rect(W - 6, 8, 4, 7, p.door) }
    }

    private fun mill(b: B, v: String) {
        val p = b.p
        when (v) {
            "wind" -> {
                b.wall(3, 18, 10, 14); b.gable(2, 12, 12, 7, p.roof); b.door(7, 27, 3, 5)
                val cx = 8; val cy = 13
                for (k in 0 until 4) { val a = k * 1.571 + 0.4; val x = (cx + 12 * cos(a)).toInt(); val y = (cy + 12 * sin(a)).toInt(); b.line(cx, cy, x, y, 0x8A6A3A); b.line(cx + 1, cy, x + 1, y, 0xE8DCB8) }
                b.disc(cx, cy, 1, 0x4A3A2A)
            }
            "water" -> {
                b.wall(1, 7, 18, 9); b.gable(0, 1, 20, 7, p.roof); b.door(8, 10, 3, 6); b.windows(3, 9, 1, 1)
                b.disc(26, 12, 5, 0x6A4A2E); b.disc(26, 12, 4, 0x3A8AD8); for (k in 0 until 8) { val a = k * 0.785; b.line(26, 12, (26 + 5 * cos(a)).toInt(), (12 + 5 * sin(a)).toInt(), 0x8A6A3A) }; b.rect(20, 14, 12, 2, 0x3A8AD8)
            }
            else -> {
                b.wall(1, 7, 18, 9); b.gable(0, 1, 20, 7, p.roof); b.door(8, 10, 3, 6)
                b.rect(22, 11, 8, 5, 0x8A5A2A); b.rect(22, 11, 8, 1, 0xB07C44); b.line(21, 4, 27, 10, 0xC8C8D0); b.disc(27, 10, 2, 0xC8C8D0); b.rect(24, 8, 1, 3, 0x6A4A2E)
            }
        }
    }

    private fun dock(b: B, v: String) {
        val W = b.w; val H = b.h
        b.rect(0, 4, W, H - 4, 0x3A86D6); for (i in 0 until W step 4) b.rect(i, 8 + (i / 4) % 3 * 2, 2, 1, 0x7AB8F0)
        b.rect(0, 5, W, 3, 0x9A6A3A); b.rect(0, 5, W, 1, 0xC89A5A)
        for (i in 2 until W step 6) { b.rect(i, 5, 2, 9, 0x5A3E22) }
        if (v == "pier" || v == "small") { b.rect(W - 12, 9, 9, 3, 0x7A4A2A); b.rect(W - 11, 8, 7, 1, 0xA86A3A); b.rect(W - 8, 2, 1, 6, 0xE8E0C8); b.rect(W - 8, 2, 4, 3, 0xF0F0F0) }
    }

    private fun factory(b: B, v: String) {
        val p = b.p; val W = b.w; val H = b.h
        val clean = v == "clean" || v == "nano" || v == "assembly"
        b.wall(1, H - 12, W - 2, 12, if (clean) 0xE8EEF4 else if (b.era <= 7) 0x8A5A48 else 0xB8BCC4)
        // sawtooth roof
        var x = 1; while (x < W - 6) { b.rect(x, H - 16, 6, 5, p.roofDark); b.rect(x, H - 16, 1, 5, p.roof); b.rect(x + 1, H - 16, 4, 2, b.p.glass); x += 6 }
        b.windows(3, H - 9, (W - 8) / 5, 1, 2, 2, 5, 5)
        b.door(W - 8, H - 6, 4, 6)
        when (v) {
            "small" -> { b.chimney(3, H - 22, 7) }
            "steam", "big", "foundry", "refinery" -> {
                val n = if (v == "big") 3 else 2
                for (i in 0 until n) { b.rect(4 + i * 8, 2, 4, H - 16, 0x6A4A42); b.rect(4 + i * 8, 2, 4, 1, 0x3A2A26); b.rect(4 + i * 8, 2, 1, H - 16, 0x8A6A5A) }
                b.set(5, 0, 0xB0B0B0); b.set(6, 1, 0xC8C8C8)
                if (v == "foundry") { b.rect(W - 12, H - 6, 5, 6, 0xFF8A20); b.rect(W - 11, H - 5, 3, 4, 0xFFE070) }
                if (v == "refinery") { for (i in 0 until 3) { b.rect(W - 26 + i * 8, H - 22, 6, 10, 0xC8CCD4); b.rect(W - 26 + i * 8, H - 22, 6, 2, 0x8A8E96) }; b.rect(W - 4, 0, 2, 10, 0x8A8E96); b.glow(W - 4, 0, 0xFF8A30) }
            }
            "plant" -> { for (i in 0 until 2) { val cx = 9 + i * 17; for (yy in 0 until 14) { val half = 5 + abs(yy - 8) / 2; b.rect(cx - half, 2 + yy, half * 2, 1, if (i == 0) 0xC8C8CC else 0xB8B8BC) } ; b.set(cx, 0, 0xE8E8E8) } }
            "assembly" -> { b.rect(3, H - 4, W - 6, 2, 0x4A4E56); for (i in 4 until W - 4 step 4) b.rect(i, H - 5, 2, 1, 0xE0B02A); b.rect(W / 2, 4, 2, 8, 0x4A4E56); b.rect(W / 2 - 3, 4, 8, 2, 0x4A4E56) }
            "clean" -> { b.rect(2, H - 2, W - 4, 1, 0x5AD0F8); b.disc(W / 2, 6, 3, 0x5AD0F8); b.disc(W / 2, 6, 1, 0xFFFFFF) }
            "nano" -> { b.disc(W / 2, 6, 5, 0x3A4A8A); b.disc(W / 2, 6, 3, 0x5AF0E0); b.disc(W / 2, 6, 1, 0xFFFFFF); for (i in 0 until 6) { val a = i * 1.047; b.set((W / 2 + 7 * cos(a)).toInt(), (6 + 7 * sin(a)).toInt(), 0x5AF0E0) } }
        }
    }

    private fun glassHouse(b: B, v: String) {
        val W = b.w; val H = b.h; val p = b.p
        if (v == "greenhouse") {
            b.rect(1, H - 4, W - 2, 4, 0xC8D0D8)
            for (yy in 0 until H - 5) { val inset = if (yy < 5) (5 - yy) else 0; b.rect(1 + inset, 4 + yy, W - 2 - inset * 2, 1, if ((yy + 1) % 3 == 0) 0xE8F4FF else 0x9AD8F0) }
            for (i in 3 until W - 3 step 4) { b.rect(i, H - 9, 2, 5, 0x3AAA4A); b.set(i, H - 10, 0xE0503A) }
        } else {
            b.wall(1, 6, W - 2, H - 6, 0xC8D0D8); for (yy in 8 until H - 4 step 4) b.rect(2, yy, W - 4, 3, p.glass); b.rect(1, 2, W - 2, 4, p.accent); b.rect(W / 2 - 4, 3, 8, 2, 0xFFFFFF); b.door(W / 2 - 2, H - 5, 4, 5)
        }
    }

    private fun shed(b: B, v: String) {
        val p = b.p
        b.rect(2, 6, 1, 10, p.trim); b.rect(12, 6, 1, 10, p.trim); b.gable(0, 3, 15, 4, p.roof); b.rect(3, 8, 9, 7, lt(p.wall, 0.7f))
        when (v) {
            "wood" -> for (i in 0 until 3) { b.rect(3, 9 + i * 2, 9, 2, 0x8A5A2A); b.rect(3, 9 + i * 2, 9, 1, 0xB07C44); b.disc(11, 10 + i * 2, 1, 0xE8C080) }
            "stone" -> for (i in 0 until 3) { b.rect(3 + i * 3, 11, 3, 4, 0x9A9AA0); b.rect(3 + i * 3, 11, 3, 1, 0xC0C0C6) }
            else -> for (i in 0 until 3) { b.rect(3 + i * 3, 8, 2, 7, 0xB89A6A) }
        }
    }

    private fun mine(b: B) {
        b.disc(8, 16, 8, 0x7A7A70); b.rect(1, 12, 14, 4, 0x6A6A60)
        b.rect(4, 8, 8, 8, 0x1A1410); b.rect(3, 7, 10, 2, 0x8A5A2A); b.rect(3, 7, 2, 9, 0x8A5A2A); b.rect(11, 7, 2, 9, 0x8A5A2A)
        b.rect(1, 13, 4, 2, 0x5A5E66); b.disc(2, 15, 1, 0x3A3E46); b.disc(4, 15, 1, 0x3A3E46); b.rect(1, 12, 4, 1, 0xC8A050)
    }

    private fun forge(b: B, v: String) {
        val p = b.p
        if (v == "clay") { b.disc(8, 15, 6, 0xC8774A); b.rect(2, 10, 12, 6, 0xC8774A); b.rect(5, 11, 5, 4, 0x2A1A14); b.glow(6, 13, 0xFF9A30); b.rect(7, 4, 3, 4, 0xA8603A) }
        else {
            b.wall(2, 8, 12, 8); b.gable(0, 3, 16, 6, p.roof); b.chimney(11, 0, 5); b.rect(4, 10, 5, 6, 0x2A1A14)
            b.glow(5, 12, if (v == "alchemy") 0x5AF0B8 else 0xFF9A30); b.glow(7, 14, if (v == "alchemy") 0xB8FFE0 else 0xFFE070)
            if (v == "iron") { b.rect(11, 12, 4, 2, 0x4A4E56); b.rect(12, 14, 2, 2, 0x4A4E56) }
            if (v == "alchemy") { b.disc(13, 13, 2, 0x5A4A6A); b.rect(12, 9, 2, 2, 0xB8FFE0); b.set(13, 8, 0xE8FFF4) }
        }
    }

    // ------------------------------------------------------------------ civic
    private fun hall(b: B, v: String) {
        val p = b.p; val W = b.w
        b.wall(1, 7, W - 2, 9); b.gable(0, 1, W, 7, if (v == "arcane") 0x5A3AA8 else p.roof)
        b.door(W / 2 - 2, 10, 4, 6)
        var x = 4; while (x < W - 5) { if (abs(x - W / 2) > 4) b.rect(x, 9, 2, 3, if (v == "arcane") 0xE0B0FF else p.glass); x += 5 }
        when (v) {
            "barracks" -> { b.flag(2, 0, 0xC83030); b.flag(W - 7, 0, 0xC83030); b.rect(W / 2 + 3, 12, 1, 4, 0x8A5A2A); b.rect(W / 2 + 4, 12, 1, 4, 0xC8CCD4) }
            "books" -> { for (i in 4 until W - 4 step 5) { b.rect(i, 9, 2, 3, 0x7A3A2A); b.set(i, 9, 0xE8C060) } }
            "scroll" -> { b.rect(W / 2 - 1, 2, 2, 4, 0xE8DCB8); b.rect(W / 2 - 2, 2, 4, 1, 0x8A5A2A) }
            "school" -> { b.rect(W / 2 - 1, 0, 3, 3, 0x8A5A2A); b.disc(W / 2, 3, 1, 0xE8C040) }
            "uni" -> { b.rect(W / 2 - 3, 0, 6, 8, p.wallLight); b.disc(W / 2, 4, 2, 0xE8E0C8); b.set(W / 2, 4, 0x201810); for (i in 0 until 4) b.column(4 + i * 5, 8, 6) }
            "iron" -> { b.flag(2, 0, 0x8A8E96); b.rect(W / 2 + 3, 12, 5, 1, 0xC8CCD4) }
            "arcane" -> { b.glow(4, 3, 0xC888FF); b.glow(W - 6, 3, 0x88E8FF); b.glow(W / 2, 1, 0xFFE880) }
        }
    }

    private fun wallPiece(b: B, v: String) {
        val p = b.p
        when (v) {
            "wood" -> { for (i in 0 until 8) { b.rect(i * 2, 6 + (i % 2), 2, 10 - (i % 2), 0x8A5A2A); b.set(i * 2, 6 + (i % 2), 0xE8C080); b.rect(i * 2, 6 + (i % 2), 1, 10, 0xB07C44) } }
            "stone" -> { b.wall(0, 7, 16, 9, 0x9A9A92); b.crenel(0, 5, 16); b.rect(0, 7, 16, 1, 0xC0C0B8) }
            "gate" -> {
                b.wall(0, 5, 16, 11, 0xA8A89E)
                b.rect(3, 5, 3, 11, 0x6A5540)
                b.rect(10, 5, 3, 11, 0x6A5540)
                b.rect(6, 8, 4, 8, 0x241C18)
                b.rect(2, 4, 12, 2, 0xD0C0A0)
                b.rect(7, 9, 2, 1, 0xD8B86A)
            }
            else -> { b.wall(0, 4, 16, 4, 0xB8A888); for (i in 0 until 3) { b.rect(i * 6, 8, 4, 8, 0xB8A888); b.rect(i * 6 + 1, 11, 2, 5, 0x1A1410) }; b.rect(0, 3, 16, 1, 0x8A7A5A) }
        }
    }

    private fun archery(b: B) {
        val W = b.w; val p = b.p
        b.gable(0, 2, W, 5, p.roof); b.rect(2, 7, 1, 8, p.trim); b.rect(W - 3, 7, 1, 8, p.trim)
        for (i in 0 until 3) { val x = 5 + i * 8; b.disc(x + 1, 12, 2, 0xF0E8D0); b.disc(x + 1, 12, 1, 0xC83030); b.rect(x + 1, 14, 1, 2, 0x6A4A2E) }
    }

    private fun castle(b: B, v: String) {
        val W = b.w; val H = b.h; val p = b.p
        val stone = if (v == "sky") 0xE8E4F0 else if (v == "fort") 0x8A8A90 else 0xA8A8A0
        b.wall(6, 14, W - 12, H - 14, stone)
        b.wall(0, 8, 10, H - 8, lt(stone, 0.92f)); b.wall(W - 10, 8, 10, H - 8, lt(stone, 0.92f))
        b.crenel(0, 6, 10); b.crenel(W - 10, 6, 10); b.crenel(8, 12, W - 16)
        b.rect(2, 12, 2, 3, 0x201810); b.rect(W - 4, 12, 2, 3, 0x201810)
        b.wall(W / 2 - 6, 6, 12, 10, lt(stone, 1.04f)); b.crenel(W / 2 - 6, 4, 12); b.flag(W / 2 - 1, 0, if (v == "sky") 0xFFD86A else p.accent)
        b.rect(W / 2 - 3, H - 11, 6, 11, p.door); b.rect(W / 2 - 3, H - 12, 6, 1, 0x3A3A40)
        for (i in 0 until 5) b.rect(W / 2 - 2 + i - 1, H - 12 + 1, 1, 10, 0x3A2A1E)
        if (v == "sky") { b.glow(3, 3, 0xFFD86A); b.glow(W - 5, 3, 0xFFD86A); b.disc(W / 2, 9, 2, 0xFFD86A) }
    }

    private fun bunker(b: B) { b.disc(16, 15, 12, 0x9A9A98); b.rect(2, 8, 28, 8, 0xA8A8A6); b.rect(8, 8, 16, 2, 0x201A18); b.rect(13, 11, 6, 5, 0x3A3E46) }
    private fun silo(b: B) { b.rect(2, 20, 28, 12, 0xA8A8A6); b.rect(8, 22, 16, 8, 0x3A3E46); b.rect(14, 4, 4, 18, 0xE8E8EC); b.rect(14, 4, 4, 2, 0xC83030); b.rect(13, 20, 6, 2, 0x6A6E76); b.set(16, 2, 0xE8E8EC) }

    private fun dish(b: B, v: String) {
        val big = v == "big"
        val H = b.h; val cx = b.w / 2
        b.rect(cx - 1, H / 2, 3, H / 2, 0x6A6E76); b.rect(cx - 4, H - 3, 9, 3, 0x8A8E96)
        val r = if (big) 11 else 6
        for (y in -r / 2..r / 2) for (x in -r..r) if (x * x / (r * r).toFloat() + y * y / ((r / 2f) * (r / 2f)) <= 1f) b.set(cx + x, H / 2 - 2 + y - (x / 4), if (x < 0) 0xE8ECF0 else 0xB0B4BC)
        b.rect(cx, H / 2 - r / 2 - 5, 1, 4, 0x6A6E76); b.set(cx, H / 2 - r / 2 - 6, 0xFF3030)
    }

    private fun reactor(b: B, v: String) {
        val W = b.w; val H = b.h
        b.rect(1, H - 8, W - 2, 8, 0xB8BCC4); b.rect(1, H - 8, W - 2, 1, 0xE0E4EC)
        when (v) {
            "core" -> { b.domeShape(W / 2, H - 8, 11, 0xD0D4DC); b.disc(W / 2, H - 14, 3, 0x5AD0F8); b.rect(W - 8, 2, 6, H - 10, 0xE8E8EC); b.set(W - 6, 0, 0xD0D0D0) }
            "fusion" -> { for (i in 0 until 60) { val a = i * 0.1047; b.set((W / 2 + 10 * cos(a)).toInt(), (H - 17 + 6 * sin(a)).toInt(), 0xFF8AE8) }; b.disc(W / 2, H - 17, 4, 0xFFE8FF); b.disc(W / 2, H - 17, 2, 0xFFFFFF) }
            "shield" -> { for (y in 0..13) for (x in -13..13) if (x * x + y * y in 150..169) b.set(W / 2 + x, H - 8 - y, 0x5AD0F8); b.disc(W / 2, H - 12, 2, 0x5AF0E0); b.rect(W / 2 - 1, H - 12, 2, 4, 0x4A4E56) }
            else -> { b.domeShape(W / 2, H - 8, 9, 0x3A2A5A); b.rect(W / 2 - 2, 2, 4, 12, 0xB868FF); b.disc(W / 2, 3, 3, 0xE0B0FF); b.disc(W / 2, 3, 1, 0xFFFFFF) }
        }
    }

    private fun lab(b: B, v: String) {
        val W = b.w; val H = b.h; val p = b.p
        b.wall(1, 6, W - 2, H - 6, 0xE4EAF0); b.rect(1, 4, W - 2, 2, 0xB8C0C8)
        for (xx in 3 until W - 3 step 5) b.rect(xx, 9, 3, 4, p.glass)
        b.door(W / 2 - 1, H - 4, 3, 4)
        when (v) {
            "glass" -> { b.rect(W - 7, 1, 1, 5, 0xC8D0D8); b.disc(W - 6, 1, 2, 0x7AD8F0) }
            "server" -> { for (xx in 3 until W - 3 step 4) { b.rect(xx, 9, 3, 5, 0x2A2E36); b.set(xx + 1, 10, 0x5AFF7A); b.set(xx + 1, 12, 0xFFB040) } }
            "campus" -> { b.rect(4, 2, 8, 4, 0xE4EAF0); b.rect(W - 12, 0, 8, 6, 0xE4EAF0); b.rect(6, 3, 4, 2, p.glass) }
            "quantum" -> { b.disc(W / 2, 8, 6, 0x2A3A6A); b.disc(W / 2, 8, 4, 0x5A8AF0); b.disc(W / 2, 8, 2, 0xE0F0FF) }
        }
    }

    private fun solar(b: B) {
        val W = b.w
        for (i in 0 until 5) { val x = 1 + i * 9; for (yy in 0 until 8) for (xx in 0 until 8) b.set(x + xx, 5 + yy + (xx / 4), if ((xx + yy) % 4 == 0) 0x6A9AF0 else 0x2A4A9A); b.rect(x + 3, 14, 2, 2, 0x6A6E76) }
        b.rect(0, 15, W, 1, 0x6A6E76)
    }

    private fun temple(b: B, v: String) {
        val W = b.w; val H = b.h; val p = b.p
        when (v) {
            "pagoda" -> {
                b.wall(5, H - 9, W - 10, 9); b.door(W / 2 - 2, H - 6, 4, 6)
                for (t in 0 until 2) { val y = H - 14 - t * 7; b.rect(1 + t * 3, y, W - 2 - t * 6, 3, p.roof); b.rect(0 + t * 3, y + 2, W - t * 6, 1, p.roofDark); b.set(1 + t * 3, y - 1, p.roof); b.set(W - 2 - t * 3, y - 1, p.roof) }
                b.rect(W / 2 - 1, 0, 2, 6, p.roof); b.glow(W / 2 - 1, 0, 0xFFE070)
            }
            "bank" -> { b.wall(1, 12, W - 2, H - 12); b.gable(0, 4, W, 9, p.roofDark); b.rect(W / 2 - 4, 6, 8, 5, 0xE8D890); b.disc(W / 2, 8, 2, 0xC9A227); for (i in 0 until 5) b.column(3 + i * 6, 14, H - 14); b.door(W / 2 - 1, H - 6, 3, 6) }
            else -> { b.rect(2, H - 3, W - 4, 3, 0xA8A8A0); b.gable(0, 4, W, 8, p.roof); b.rect(2, 11, W - 4, 2, p.wallLight); for (i in 0 until 5) b.column(4 + i * ((W - 10) / 4), 13, H - 16); b.rect(W / 2 - 1, 0, 2, 4, p.accent) }
        }
    }

    private fun pagoda(b: B, v: String) {
        val p = b.p
        val tiers = if (v == "small") 2 else 3
        b.wall(4, 18 - 7, 8, 7)
        for (t in 0 until tiers) { val y = 14 - t * 5; val inset = t * 2; b.rect(1 + inset, y, 14 - inset * 2, 2, p.roof); b.rect(0 + inset, y + 1, 16 - inset * 2, 1, p.roofDark); b.set(inset, y, p.roof); b.set(15 - inset, y, p.roof) }
        b.rect(7, 0, 2, 4, p.trim); b.glow(7, 0, 0xFFE070)
        if (v == "sword") { b.rect(7, 0, 2, 8, 0xE0ECF8); b.rect(5, 6, 6, 1, 0xC9A227) }
        b.door(7, 12, 2, 4)
    }

    private fun shrine(b: B) { b.rect(5, 12, 6, 4, 0x9A9A92); b.rect(4, 15, 8, 1, 0x7A7A72); b.rect(4, 6, 8, 2, b.p.roof); b.rect(5, 8, 1, 4, 0xC83030); b.rect(10, 8, 1, 4, 0xC83030); b.glow(7, 10, 0xFFC040) }

    private fun cathedral(b: B) {
        val W = b.w; val H = b.h; val p = b.p
        b.wall(8, 18, W - 16, H - 18, 0xB8B8B0); b.wall(0, 10, 12, H - 10, 0xA8A8A0); b.wall(W - 12, 10, 12, H - 10, 0xA8A8A0)
        b.gable(1, 2, 10, 9, p.roof); b.gable(W - 11, 2, 10, 9, p.roof)
        b.gable(12, 12, W - 24, 7, p.roofDark)
        b.disc(W / 2, 22, 4, 0x5A7AD8); b.disc(W / 2, 22, 2, 0xE8A040); b.set(W / 2, 22, 0xFFFFFF)
        b.rect(3, 14, 2, 5, 0x5A7AD8); b.rect(W - 5, 14, 2, 5, 0x5A7AD8); b.rect(5, 0, 1, 3, 0xE8E0C8); b.rect(W - 6, 0, 1, 3, 0xE8E0C8)
        b.door(W / 2 - 3, H - 10, 6, 10); b.rect(W / 2 - 3, H - 11, 6, 1, 0x3A3A40)
    }

    // ------------------------------------------------------------------ trade and infrastructure
    private fun stall(b: B) {
        val p = b.p
        b.rect(3, 8, 1, 8, p.trim); b.rect(12, 8, 1, 8, p.trim)
        for (i in 0 until 6) b.rect(2 + i * 2, 4, 2, 5, if (i % 2 == 0) p.accent else 0xF0F0E8)
        b.rect(3, 12, 10, 3, 0x8A5A2A); b.rect(4, 11, 2, 1, 0xE0503A); b.rect(7, 11, 2, 1, 0xE8C840); b.rect(10, 11, 2, 1, 0x5AAA4A)
    }

    private fun market(b: B) {
        val cols = intArrayOf(0xC83030, 0x3A6AC8, 0xE8C040, 0x3AAA5A)
        b.rect(0, 20, 32, 12, 0xC8B890); for (i in 0 until 32 step 4) b.rect(i, 20 + (i / 4) % 2, 2, 1, 0xB8A880)
        for (k in 0 until 4) { val x = 1 + (k % 2) * 15; val y = if (k < 2) 3 else 15; for (i in 0 until 6) b.rect(x + i * 2, y, 2, 4, if (i % 2 == 0) cols[k] else 0xF0F0E8); b.rect(x + 1, y + 4, 1, 6, 0x6A4A2E); b.rect(x + 10, y + 4, 1, 6, 0x6A4A2E); b.rect(x + 2, y + 8, 8, 2, 0x8A5A2A) }
    }

    private fun airport(b: B) {
        b.rect(0, 20, 48, 12, 0x5A5E66); for (i in 2 until 46 step 6) b.rect(i, 26, 3, 1, 0xF0F0F0)
        b.rect(34, 6, 6, 14, 0xE4EAF0); b.rect(33, 4, 8, 3, 0x6AC8F0); b.rect(36, 1, 2, 3, 0x6A6E76)
        b.rect(6, 17, 16, 3, 0xF0F0F0); b.rect(14, 14, 2, 4, 0xD8D8DC); b.rect(8, 18, 12, 1, 0xC83030); b.rect(21, 17, 3, 2, 0xD8D8DC)
    }

    private fun rocket(b: B, v: String) {
        val W = b.w; val H = b.h
        if (v == "gantry") { b.rect(5, 4, 4, H - 4, 0xC83030); for (i in 6 until H step 5) b.line(5, i, 9, i + 4, 0x8A2020); b.rect(9, 8, 5, 2, 0xC83030); b.rect(10, 6, 3, H - 8, 0xE8E8EC); b.rect(10, 4, 3, 2, 0xC83030) }
        else {
            b.rect(0, H - 6, W, 6, 0x6A6E76); b.rect(W / 2 - 3, 4, 6, H - 12, 0xF0F0F4); b.rect(W / 2 - 3, 4, 6, 3, 0xC83030); b.rect(W / 2 - 6, H - 14, 3, 6, 0xC83030); b.rect(W / 2 + 3, H - 14, 3, 6, 0xC83030); b.disc(W / 2, 12, 2, 0x6AC8F0)
            b.rect(4, 6, 3, H - 10, 0x8A8E96); b.rect(7, 12, 5, 2, 0x8A8E96)
        }
    }

    private fun well(b: B) { b.rect(4, 10, 8, 6, 0x9A9A92); b.rect(5, 11, 6, 2, 0x2A5A9A); b.rect(4, 10, 8, 1, 0xC0C0B8); b.rect(3, 3, 1, 8, 0x6A4A2E); b.rect(12, 3, 1, 8, 0x6A4A2E); b.gable(2, 0, 12, 4, b.p.roof); b.rect(8, 5, 1, 5, 0xC8B080); b.rect(7, 9, 3, 2, 0x8A5A2A) }
    private fun antenna(b: B) { val H = b.h; b.rect(7, 4, 2, H - 4, 0x8A8E96); for (i in 6 until H - 2 step 5) { b.line(7, i, 4, i + 5, 0x8A8E96); b.line(8, i, 11, i + 5, 0x8A8E96) }; b.rect(5, H - 3, 6, 3, 0x6A6E76); b.set(7, 2, 0xFF3030); b.set(8, 3, 0xFF3030); b.rect(5, 8, 6, 1, 0xC8CCD4) }

    private fun portal(b: B) {
        val W = b.w; val H = b.h
        b.rect(2, H - 3, W - 4, 3, 0x7A7A82)
        for (y in 4 until H - 3) { b.rect(3, y, 4, 1, 0x9A9AA2); b.rect(W - 7, y, 4, 1, 0x9A9AA2) }
        b.rect(3, 3, W - 6, 4, 0x9A9AA2)
        for (y in 7 until H - 3) for (x in 7 until W - 7) { val d = abs(x - W / 2) + abs(y - H / 2); b.set(x, y, if ((d + y) % 4 < 2) 0x6A3AE0 else 0x3AA8F0) }
        b.glow(W / 2 - 1, H / 2 - 1, 0xFFFFFF); b.disc(W / 2, 5, 1, 0xE0B0FF)
    }

    private fun dome(b: B, v: String) {
        val W = b.w; val H = b.h; val p = b.p
        val c = if (v == "obs") 0xD8D8D0 else 0xF0F4F8
        b.rect(1, H - 6, W - 2, 6, if (v == "obs") 0xA8A8A0 else 0xDDE6EE)
        b.domeShape(W / 2, H - 6, W / 2 - 2, c)
        if (v == "obs") { b.rect(W / 2 - 1, H - 6 - (W / 2 - 3), 2, W / 2 - 3, 0x1A2A4A); b.line(W / 2 + 1, H - 18, W / 2 + 5, H - 24, 0x8A8E96) }
        else { for (i in 0 until 5) b.line(W / 2 - 8 + i * 4, H - 6, W / 2 - 4 + i * 2, H - 6 - (W / 2 - 4), 0xB8C4D0); b.rect(W / 2 - 2, H - 5, 4, 5, p.glass) }
    }
}
