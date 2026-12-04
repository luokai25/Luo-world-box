package com.luokai.luoworldbox.core.civ

/** 16x16 item icons drawn upright, handle at the bottom centre, so they can be rotated in a hand and swung. */
object ItemGen {
    const val N = 16
    private const val OUT = 0x16100C
    private const val HANDLE = 0x8A5A2A
    private const val HANDLE_L = 0xB07C44

    private class P {
        val a = IntArray(N * N)
        fun set(x: Int, y: Int, c: Int) { if (x in 0 until N && y in 0 until N) a[y * N + x] = c or (0xFF shl 24) }
        fun rect(x: Int, y: Int, w: Int, h: Int, c: Int) { for (yy in y until y + h) for (xx in x until x + w) set(xx, yy, c) }
        fun line(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) {
            val n = maxOf(Math.abs(x1 - x0), Math.abs(y1 - y0)).coerceAtLeast(1)
            for (i in 0..n) set(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, c)
        }
        fun disc(cx: Int, cy: Int, r: Int, c: Int) { for (y in cy - r..cy + r) for (x in cx - r..cx + r) if ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r + r / 2) set(x, y, c) }
        fun outline() {
            val s = a.copyOf()
            for (y in 0 until N) for (x in 0 until N) {
                if (s[y * N + x] != 0) continue
                if ((x > 0 && s[y * N + x - 1] != 0) || (x < N - 1 && s[y * N + x + 1] != 0) || (y > 0 && s[(y - 1) * N + x] != 0) || (y < N - 1 && s[(y + 1) * N + x] != 0))
                    a[y * N + x] = OUT or (0xFF shl 24)
            }
        }
    }

    private fun handle(p: P, y0: Int, y1: Int, x: Int = 7, w: Int = 2) { p.rect(x, y0, w, y1 - y0 + 1, HANDLE); p.rect(x, y0, 1, y1 - y0 + 1, HANDLE_L) }

    fun icon(code: Int): IntArray {
        val p = P()
        val k = Items.kindOf(code)
        val m = Items.matOf(code)
        val M = m.main and 0xFFFFFF
        val L = m.light and 0xFFFFFF
        when (k.shape) {
            "axe" -> { handle(p, 4, 14); p.rect(8, 2, 5, 5, M); p.rect(8, 2, 5, 1, L); p.rect(12, 3, 1, 3, L); p.set(13, 4, L) }
            "saw" -> { handle(p, 10, 14); p.rect(4, 3, 8, 6, M); for (i in 0 until 8 step 2) p.set(4 + i, 9, L); p.rect(4, 3, 8, 1, L) }
            "chainsaw" -> { p.rect(5, 9, 6, 5, 0x3A3E46); p.rect(5, 9, 6, 1, 0x6A7080); p.rect(7, 2, 3, 8, M); for (i in 2 until 10 step 2) p.set(7, i, L); p.set(10, 4, L); p.set(10, 8, L); p.rect(10, 11, 2, 2, 0xE05A2A) }
            "laser" -> { p.rect(6, 8, 4, 6, 0x4A4E5A); p.rect(6, 8, 4, 1, 0x8A90A0); p.rect(7, 2, 2, 7, M); p.rect(7, 1, 2, 2, 0xFFFFFF); p.set(6, 4, L); p.set(9, 4, L); p.rect(7, 10, 2, 2, L) }
            "stick" -> { p.line(7, 14, 8, 3, HANDLE); p.line(8, 14, 9, 3, HANDLE_L); p.set(8, 2, M) }
            "hoe" -> { handle(p, 3, 14); p.rect(8, 3, 5, 2, M); p.rect(12, 3, 1, 4, M); p.rect(8, 3, 5, 1, L) }
            "plough" -> { handle(p, 5, 14, 5); p.rect(6, 11, 6, 2, HANDLE); p.rect(10, 9, 3, 5, M); p.rect(10, 9, 1, 5, L); p.rect(4, 5, 4, 1, HANDLE) }
            "scythe" -> { handle(p, 3, 14); p.line(8, 3, 12, 2, M); p.line(8, 4, 13, 4, M); p.line(12, 4, 13, 7, M); p.line(8, 3, 12, 3, L) }
            "drill" -> { p.rect(5, 9, 6, 5, 0x4A4E5A); p.rect(5, 9, 6, 1, 0x8A90A0); p.rect(7, 4, 2, 6, M); p.set(7, 3, L); p.set(8, 2, L); for (i in 5 until 9 step 2) p.set(6, i, L); p.rect(10, 11, 2, 2, 0xE0B02A) }
            "pick" -> { handle(p, 4, 14); p.line(3, 4, 7, 2, M); p.line(8, 2, 12, 4, M); p.rect(5, 2, 6, 2, M); p.rect(5, 2, 6, 1, L) }
            "dynamite" -> { p.rect(5, 6, 3, 8, 0xC83030); p.rect(8, 6, 3, 8, 0xA82828); p.rect(5, 6, 6, 1, 0xE85A5A); p.line(8, 5, 9, 2, 0x6A5A3A); p.set(9, 1, 0xFFC040) }
            "hammer" -> { handle(p, 5, 14); p.rect(4, 2, 8, 4, M); p.rect(4, 2, 8, 1, L); p.rect(4, 2, 1, 4, L) }
            "trowel" -> { handle(p, 10, 14); p.rect(6, 4, 5, 6, M); p.rect(7, 3, 3, 1, M); p.rect(6, 4, 1, 6, L) }
            "transit" -> { p.rect(6, 4, 5, 5, M); p.rect(6, 4, 5, 1, L); p.set(8, 6, 0x6AC8F0); p.set(9, 6, 0x6AC8F0); p.line(8, 9, 5, 14, 0x5A4630); p.line(8, 9, 11, 14, 0x5A4630); p.line(8, 9, 8, 14, 0x5A4630) }
            "spear" -> { handle(p, 4, 15, 7, 1); p.rect(7, 1, 1, 1, L); p.rect(6, 2, 3, 3, M); p.rect(7, 1, 1, 2, L); p.set(7, 5, M) }
            "sling" -> { p.line(4, 12, 7, 6, 0xB89A6A); p.line(11, 12, 8, 6, 0xB89A6A); p.rect(6, 5, 4, 3, 0x7A6A5A); p.set(7, 4, M) }
            "bow" -> { p.line(10, 2, 6, 7, HANDLE); p.line(6, 7, 10, 14, HANDLE); p.line(10, 2, 10, 14, 0xE8E0C8); p.set(5, 8, HANDLE_L); p.set(8, 8, L); p.line(10, 8, 6, 8, 0x8A6A3A) }
            "crossbow" -> { p.rect(7, 3, 2, 11, HANDLE); p.line(3, 5, 7, 4, M); p.line(12, 5, 8, 4, M); p.line(3, 5, 12, 5, 0xE8E0C8); p.rect(7, 2, 2, 2, L) }
            "gun" -> { p.rect(5, 9, 8, 3, HANDLE); p.rect(3, 7, 9, 2, 0x3A3E46); p.rect(3, 7, 9, 1, M); p.rect(2, 6, 2, 3, 0x2A2E36); p.set(12, 8, 0x6A6A70) }
            "rifle" -> { p.rect(7, 2, 2, 12, 0x3A3E46); p.rect(7, 2, 1, 12, M); p.rect(6, 10, 4, 4, HANDLE); p.rect(9, 7, 2, 3, 0x2A2E36); p.set(7, 1, L) }
            "club" -> { p.rect(7, 8, 2, 7, HANDLE); p.rect(6, 2, 4, 7, M); p.rect(6, 2, 1, 7, L); p.rect(9, 3, 1, 5, 0x00000000 or 0x5A4630) }
            "sword" -> { p.rect(7, 1, 2, 9, M); p.rect(7, 1, 1, 9, L); p.rect(5, 10, 6, 1, 0xC9A227); p.rect(7, 11, 2, 3, HANDLE); p.set(7, 14, 0xC9A227); p.set(8, 0, L); p.set(8, 4, 0xFFFFFF); p.set(7, 6, L) }
            "greatsword" -> { p.rect(6, 1, 4, 9, M); p.rect(7, 1, 1, 8, L); p.set(8, 2, 0xFFFFFF); p.rect(4, 10, 8, 2, 0xC9A227); p.rect(7, 12, 2, 2, HANDLE); p.rect(6, 14, 4, 1, 0xC9A227); p.set(8, 0, L) }
            "katana" -> { p.line(5, 13, 10, 2, M); p.line(6, 13, 11, 2, L); p.set(11, 1, 0xFFFFFF); p.rect(5, 12, 5, 1, 0xC9A227); p.rect(6, 13, 2, 2, HANDLE); p.set(8, 11, 0xE8D8A0) }
            "glaive" -> { handle(p, 5, 15, 7, 1); p.line(7, 2, 10, 0, M); p.line(8, 3, 12, 2, M); p.line(7, 2, 8, 6, L); p.set(10, 1, 0xFFFFFF); p.rect(6, 7, 3, 1, 0xC9A227) }
            "shield" -> { p.rect(4, 2, 8, 2, M); p.rect(3, 4, 10, 6, M); p.rect(4, 10, 8, 2, M); p.rect(6, 12, 4, 2, M); p.line(4, 4, 8, 12, L); p.line(11, 4, 8, 12, L); p.disc(8, 7, 2, 0xC9A227); p.set(8, 7, 0xFFFFFF) }
            "astral_bow" -> { p.line(10, 1, 5, 7, M); p.line(5, 7, 10, 14, M); p.line(10, 1, 10, 14, 0xE8E0C8); p.line(9, 7, 3, 7, L); p.set(10, 1, 0xFFFFFF); p.set(4, 6, L); p.set(4, 8, L); p.set(11, 7, 0xC9A227) }
            "chakram" -> { for (y in 2..13) for (x in 2..13) { val d=(x-8)*(x-8)+(y-8)*(y-8); if(d in 22..40) p.set(x,y,M) }; p.disc(8,8,2,L); p.set(8,8,0xFFFFFF); p.set(8,1,0xFFFFFF); p.set(8,14,L); p.set(1,8,L); p.set(14,8,L) }
            "crown" -> { p.rect(3, 8, 10, 4, M); p.line(3, 8, 2, 3, L); p.line(2, 3, 6, 7, M); p.line(6, 7, 8, 2, L); p.line(8, 2, 10, 7, M); p.line(10, 7, 13, 3, L); p.line(13, 3, 12, 8, M); p.rect(4, 10, 8, 1, 0xFFFFFF); p.set(8, 5, 0xFFFFFF); p.set(5, 8, 0xC9A227); p.set(11, 8, 0xC9A227) }
            "lantern" -> { p.rect(5, 3, 6, 9, M); p.rect(6, 4, 4, 7, 0x5AD8F0); p.rect(4, 2, 8, 1, L); p.rect(4, 12, 8, 1, L); p.line(6, 2, 6, 0, 0xC9A227); p.line(10, 2, 10, 0, 0xC9A227); p.disc(8, 7, 2, 0xFFFFFF); p.rect(7, 13, 2, 2, 0xC9A227) }
            "worldroot_staff" -> { handle(p, 5, 15); p.line(8, 7, 4, 3, M); p.line(8, 7, 12, 3, M); p.disc(8, 3, 3, L); p.disc(8, 3, 1, 0xFFFFFF); p.set(4, 2, 0x7AF0A8); p.set(12, 2, 0x7AF0A8); p.set(8, 0, 0xFFFFFF) }
            "soul_anchor" -> { p.rect(7, 3, 2, 10, M); p.rect(4, 4, 8, 2, M); p.line(4, 5, 2, 9, L); p.line(12, 5, 14, 9, L); p.line(2, 9, 5, 12, M); p.line(14, 9, 11, 12, M); p.disc(8, 5, 2, 0xFFFFFF); p.rect(6, 13, 4, 1, 0xC9A227) }
            "holy_seal" -> { p.rect(4, 2, 8, 12, 0xE8D890); p.rect(5, 3, 6, 10, M); p.line(8, 4, 8, 11, L); p.line(5, 7, 11, 7, L); p.disc(8, 7, 2, 0xFFFFFF); p.rect(6, 13, 4, 1, 0xC9A227) }
            "mace" -> { handle(p, 6, 14); p.disc(8, 4, 3, M); p.set(8, 0, L); p.set(5, 1, L); p.set(11, 1, L); p.set(8, 4, L) }
            "halberd" -> { handle(p, 3, 15, 7, 1); p.rect(5, 2, 3, 5, M); p.rect(8, 1, 1, 3, L); p.set(7, 0, L); p.rect(5, 2, 1, 5, L) }
            "armor" -> { p.rect(4, 3, 8, 10, M); p.rect(2, 3, 3, 4, L); p.rect(11, 3, 3, 4, L); p.rect(6, 2, 4, 2, 0x16100C); p.rect(4, 3, 8, 1, L); p.rect(7, 5, 2, 8, L); p.rect(4, 12, 8, 1, 0x3A3A44) }
            "quill" -> { p.line(11, 2, 5, 13, 0xE8E0D0); p.line(10, 3, 5, 13, 0xC8C0B0); p.set(5, 14, 0x1A1A30); p.set(4, 14, 0x1A1A30) }
            "terminal" -> { p.rect(3, 3, 10, 7, 0x2A2E36); p.rect(4, 4, 8, 5, 0x4AC8E0); p.rect(5, 5, 3, 1, 0xFFFFFF); p.rect(6, 10, 4, 2, 0x5A5E66); p.rect(3, 12, 10, 2, M) }
            "tongs" -> { p.line(6, 14, 8, 6, M); p.line(10, 14, 8, 6, M); p.line(8, 6, 6, 2, L); p.line(8, 6, 10, 2, L); p.rect(5, 12, 1, 2, HANDLE); p.rect(10, 12, 1, 2, HANDLE) }
            "book" -> { p.rect(3, 3, 10, 11, if (m.res == 'R') M else 0x7A3A2A); p.rect(4, 4, 8, 9, 0xE8DCB8); p.rect(3, 3, 2, 11, 0x5A2A1E); p.rect(6, 6, 5, 1, 0x7A6A5A); p.rect(6, 8, 5, 1, 0x7A6A5A); p.set(7, 10, L) }
            "censer" -> { p.rect(5, 7, 6, 5, M); p.rect(5, 7, 6, 1, L); p.rect(6, 12, 4, 2, M); p.line(8, 6, 8, 1, 0xC8C8C8); p.set(7, 3, 0xD8D8D8); p.set(9, 2, 0xD8D8D8) }
            "beads" -> { for (i in 0 until 8) { val a = i * 0.785; p.disc((8 + 4 * Math.cos(a)).toInt(), (8 + 4 * Math.sin(a)).toInt(), 1, if (i % 2 == 0) M else L) } ; p.rect(7, 12, 2, 3, 0xC83030) }
            "staff" -> { handle(p, 4, 15); p.disc(8, 3, 3, M); p.disc(8, 3, 2, L); p.set(8, 3, 0xFFFFFF); p.set(6, 1, M); p.set(10, 1, M); p.set(8, 7, 0xC9A227); p.set(8, 10, L) }
            "wand" -> { p.line(5, 14, 10, 4, HANDLE); p.line(6, 14, 11, 4, HANDLE_L); p.disc(11, 3, 1, L); p.set(11, 2, 0xFFFFFF); p.set(13, 1, L); p.set(9, 1, L) }
            "orb" -> { p.disc(8, 7, 4, M); p.disc(7, 6, 2, L); p.set(6, 5, 0xFFFFFF); p.rect(5, 12, 6, 2, 0x5A4630) }
            "mat" -> { p.rect(2, 9, 12, 4, 0xB89A5A); p.rect(2, 9, 12, 1, 0xD8BA7A); for (i in 3 until 13 step 3) p.set(i, 11, 0x7A6A3A) }
            "talisman" -> { p.rect(5, 2, 6, 11, 0xE8D890); p.rect(5, 2, 6, 1, 0xC83030); p.rect(5, 12, 6, 1, 0xC83030); p.rect(7, 4, 2, 1, 0xC83030); p.rect(6, 6, 4, 1, 0xC83030); p.rect(7, 8, 2, 3, 0xC83030); p.set(8, 5, 0xFFFFFF); p.set(8, 9, 0xFFD86A) }
            "fan" -> { for (i in 0 until 7) p.line(8, 14, 2 + i * 2, 3 + Math.abs(i - 3), if (i % 2 == 0) M else L); p.rect(7, 13, 2, 2, HANDLE) }
            "cauldron" -> { p.rect(4, 7, 8, 6, M); p.rect(3, 6, 10, 2, L); p.rect(5, 13, 2, 2, M); p.rect(9, 13, 2, 2, M); p.rect(5, 4, 6, 2, 0x7AF0B8); p.set(7, 2, 0xB8FFE0); p.set(9, 3, 0xB8FFE0) }
            "gourd" -> { p.disc(8, 10, 3, M); p.disc(8, 5, 2, M); p.rect(7, 2, 2, 2, HANDLE); p.set(7, 9, L); p.set(7, 4, L); p.rect(8, 12, 1, 1, 0x5AD8B8) }
            "pill" -> { p.disc(8, 8, 3, if (k.id == "qi_pill") 0xA8D8FF else if (k.id == "foundation_pill") 0x7AF0C8 else if (k.id == "core_pill") 0xFFD86A else if (k.id == "nascent_pill") 0xFF9A5A else 0xFFF0A0); p.set(7, 7, 0xFFFFFF); p.set(8, 7, 0xFFFFFF) }
            else -> p.rect(6, 6, 4, 4, M)
        }
        // quality shows as a sparkle, affix as a coloured glint in the corner
        if (Items.quality(code) >= 4) { p.set(1, 1, 0xFFF4A0); p.set(2, 1, 0xFFE060); p.set(1, 2, 0xFFE060) }
        val e = Items.elementOf(code)
        if (e >= 0) { val c = Content.ELEMENT_COLORS[e]; p.set(13, 1, c); p.set(14, 1, c); p.set(13, 2, c); p.set(14, 2, c) }
        p.outline()
        return p.a
    }
}
