package com.luokai.luoworldbox.core

/** Pure-Kotlin tile colouring (no Android imports) so it can be previewed and tested headless. */
object TileRender {
    private fun rank(t: Int): Int = when (t) {
        Tile.DEEP -> 0
        Tile.SHALLOW -> 1
        Tile.SAND -> 2
        Tile.HILLS -> 4
        Tile.MOUNTAIN, Tile.SNOW -> 5
        else -> 3
    }

    private fun rankAt(w: World, x: Int, y: Int): Int {
        val cx = x.coerceIn(0, w.w - 1)
        val cy = y.coerceIn(0, w.h - 1)
        return rank(w.tiles[cy * w.w + cx].toInt())
    }

    fun hash(x: Int, y: Int): Int = (((x * 73856093) xor (y * 19349663)) * 2654435761L.toInt() ushr 8) and 0xFF

    fun scale(c: Int, f: Float): Int {
        val r = minOf(255, maxOf(0, ((c shr 16 and 255) * f).toInt()))
        val g = minOf(255, maxOf(0, ((c shr 8 and 255) * f).toInt()))
        val b = minOf(255, maxOf(0, ((c and 255) * f).toInt()))
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun mix(a: Int, b: Int, t: Float): Int {
        val r = ((a shr 16 and 255) * (1 - t) + (b shr 16 and 255) * t).toInt()
        val g = ((a shr 8 and 255) * (1 - t) + (b shr 8 and 255) * t).toInt()
        val bl = ((a and 255) * (1 - t) + (b and 255) * t).toInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }

    /** Pure water tint helper, kept testable without constructing an Android renderer. */
    fun surfaceWaterTint(base: Int, depth: Float, phase: Int): Int {
        if (!depth.isFinite() || depth <= 0.18f) return base
        val coverage = ((depth - 0.12f) / 1.6f).coerceIn(0.08f, 0.68f)
        val ripple = if ((phase and 15) == 0) 0.10f else 0f
        val tint = if (depth > 1.65f) 0xFF398FAD.toInt() else 0xFF63B9C9.toInt()
        return mix(base, tint, (coverage + ripple).coerceAtMost(0.74f))
    }

    fun color(w: World, i: Int, x: Int, y: Int, frame: Int = 0): Int {
        val t = w.tiles[i].toInt()
        val hsh = hash(x, y)
        var c = Tile.COLORS[t]
        var f = 0.95f + hsh / 255f * 0.10f

        when (t) {
            Tile.GRASS -> if (hsh < 22) f *= 1.12f else if (hsh > 235) f *= 0.88f
            Tile.FOREST -> f *= if (hsh and 1 == 0) 0.92f else 1.06f
            Tile.FIELD -> c = if (y and 1 == 0) 0xFFC9B24A.toInt() else 0xFFA8923A.toInt()
            Tile.LAVA, Tile.INFERNAL -> f = 0.82f + ((hsh + frame * 5) and 63) / 63f * 0.5f
            Tile.SAVANNA -> if (hsh % 5 == 0) c = mix(c, 0xFFE8D17A.toInt(), 0.24f)
            Tile.JUNGLE -> if (hsh % 4 == 0) c = mix(c, 0xFF0B482C.toInt(), 0.3f)
            Tile.SWAMP -> if (hsh % 6 == 0) c = mix(c, 0xFF243E35.toInt(), 0.28f)
            Tile.PERMAFROST -> if (hsh % 7 == 0) c = mix(c, 0xFFFFFFFF.toInt(), 0.34f)
            Tile.MAPLE -> if (hsh % 4 == 0) c = mix(c, 0xFFE78B3D.toInt(), 0.25f)
            Tile.MUSHROOM -> if (hsh % 5 == 0) c = mix(c, 0xFFB58ACD.toInt(), 0.28f)
            Tile.ENCHANTED, Tile.CELESTIAL -> {
                val pulse = if (t == Tile.CELESTIAL) 0.06f else 0.035f
                f += pulse * (0.5f + 0.5f * kotlin.math.sin((frame + hsh) * 0.08f))
                if (hsh % 9 == 0) c = mix(c, 0xFFFFFFFF.toInt(), 0.18f)
            }
            Tile.ARCANE_DESERT -> if (hsh % 8 == 0) c = mix(c, 0xFFFFE3A0.toInt(), 0.26f)
            Tile.WASTELAND, Tile.CORRUPTED -> if (hsh % 5 == 0) c = mix(c, 0xFF251D2A.toInt(), 0.25f)
            Tile.CRYSTAL -> if (hsh % 3 == 0) c = mix(c, 0xFFE8D9FF.toInt(), 0.24f)
            Tile.BIRCH -> if (hsh % 4 == 0) c = mix(c, 0xFFEAF0DF.toInt(), 0.28f)
            Tile.FLOWER -> if (hsh % 3 == 0) c = mix(c, 0xFFFFD0E8.toInt(), 0.32f)
            Tile.CLOVER -> if (hsh % 5 == 0) c = mix(c, 0xFFB8D878.toInt(), 0.28f)
            Tile.GARLIC -> if (hsh % 6 == 0) c = mix(c, 0xFFC6C9A2.toInt(), 0.24f)
            Tile.LEMON -> if (hsh % 4 == 0) c = mix(c, 0xFFF2E96A.toInt(), 0.28f)
            Tile.CANDY -> if (hsh % 4 == 0) c = mix(c, 0xFFFFB7D0.toInt(), 0.3f)
            Tile.ROCKLANDS -> if (hsh % 3 == 0) c = mix(c, 0xFF4B4847.toInt(), 0.25f)
            Tile.PARADOX -> if (hsh % 5 == 0) c = mix(c, 0xFFE2B7F4.toInt(), 0.26f)
            Tile.SINGULARITY -> if (hsh % 4 == 0) c = mix(c, 0xFF171022.toInt(), 0.35f)
            Tile.TUMOR -> if (hsh % 3 == 0) c = mix(c, 0xFFE45A88.toInt(), 0.3f)
            Tile.BIOMASS -> if (hsh % 4 == 0) c = mix(c, 0xFF9DBB54.toInt(), 0.3f)
            Tile.PUMPKIN -> if (hsh % 5 == 0) c = mix(c, 0xFFFFB34E.toInt(), 0.3f)
            Tile.CYBER -> if (hsh % 3 == 0) c = mix(c, 0xFF9BE8F2.toInt(), 0.28f)
            Tile.SPIRIT_GROVE -> {
                f += 0.05f * (0.5f + 0.5f * kotlin.math.sin((frame + hsh) * 0.08f))
                if (hsh % 7 == 0) c = mix(c, 0xFFFFFFFF.toInt(), 0.22f)
            }
            Tile.DEEP -> {
                val calm = rankAt(w, x - 1, y) == 0 && rankAt(w, x + 1, y) == 0 && rankAt(w, x, y - 1) == 0 && rankAt(w, x, y + 1) == 0
                if (calm) f *= 0.9f
                if (hsh > 246) f *= 1.25f
            }
        }

        val r = rank(t)
        if (r >= 2) {
            // light from the north-west: slopes rising to the south-east face the light
            val d = rankAt(w, x + 1, y + 1) - rankAt(w, x - 1, y - 1)
            f += (d * 0.10f).coerceIn(-0.22f, 0.22f)
        }
        if (t == Tile.SHALLOW) {
            val shore = rankAt(w, x - 1, y) >= 2 || rankAt(w, x + 1, y) >= 2 || rankAt(w, x, y - 1) >= 2 || rankAt(w, x, y + 1) >= 2
            if (shore) c = mix(c, 0xFFFFFFFF.toInt(), 0.38f)
            else if (rankAt(w, x - 1, y) == 0 || rankAt(w, x, y - 1) == 0) f *= 0.93f
        }
        c = scale(c, f)

        // Surface water is a translucent overlay; the underlying biome remains intact.
        val surfaceDepth = SurfaceWaterSystems.depthAt(w, i)
        if (surfaceDepth > 0.18f && t != Tile.DEEP && t != Tile.SHALLOW && t != Tile.LAVA && t != Tile.INFERNAL) {
            c = surfaceWaterTint(c, surfaceDepth, x * 3 + y * 5 + frame / 3)
        }

        val road = RoadSystems.surfaceAt(w, i)
        if (road != RoadSystems.NONE) c = RoadSystems.groundColor(c, road, x, y)

        val fire = w.fire[i].toInt() and 0xFF
        if (fire != 0) {
            c = if (((hsh + frame) and 3) < 2) 0xFFFF8A1F.toInt() else 0xFFE03A0A.toInt()
        } else if (w.ore[i].toInt() != 0 && (t == Tile.MOUNTAIN || t == Tile.HILLS)) {
            c = scale(c, 1.5f)
        }
        return c
    }
}
