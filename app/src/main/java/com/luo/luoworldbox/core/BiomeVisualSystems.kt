package com.luo.luoworldbox.core

import com.luokai.luoworldbox.core.Tile

import kotlin.math.abs

/**
 * Deterministic terrain material shading shared by the top-down map and spatial terrain.
 * It adds biome-specific surface character without changing saved tile IDs or world state.
 * The hot-path method is allocation-free and uses only primitive arithmetic.
 */
object BiomeVisualSystems {
    private fun hash(seed: Long, x: Int, y: Int, salt: Int): Int {
        var z = seed + x.toLong() * -7046029254386353131L +
            y.toLong() * -4658895280553007687L + salt.toLong() * -7723592293110705685L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return (z xor (z ushr 31)).toInt() and 0x7fffffff
    }

    private fun height(tile: Int): Int = when (tile) {
        Tile.DEEP -> -3
        Tile.SHALLOW -> -2
        Tile.SAND, Tile.SWAMP -> 0
        Tile.HILLS, Tile.ROCKLANDS, Tile.CRYSTAL -> 2
        Tile.MOUNTAIN, Tile.SNOW, Tile.PERMAFROST -> 3
        Tile.LAVA, Tile.INFERNAL -> 2
        else -> 1
    }

    private fun channel(color: Int, shift: Int): Int = color ushr shift and 255

    private fun blend(a: Int, b: Int, amount: Int): Int {
        val t = amount.coerceIn(0, 255)
        val inv = 255 - t
        val r = (channel(a, 16) * inv + channel(b, 16) * t) / 255
        val g = (channel(a, 8) * inv + channel(b, 8) * t) / 255
        val bl = (channel(a, 0) * inv + channel(b, 0) * t) / 255
        return (0xff shl 24) or (r shl 16) or (g shl 8) or bl
    }

    private fun scale(color: Int, factor: Float): Int {
        val f = factor.coerceIn(0.68f, 1.28f)
        val r = (channel(color, 16) * f).toInt().coerceIn(0, 255)
        val g = (channel(color, 8) * f).toInt().coerceIn(0, 255)
        val b = (channel(color, 0) * f).toInt().coerceIn(0, 255)
        return (0xff shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Adds restrained material grain, biome-edge transitions, relief shading and flood tint.
     * Neighbour order is north/east/south/west. `waterDepth` is the live surface-water overlay.
     */
    fun materialColor(
        baseColor: Int, tile: Int, seed: Long, x: Int, y: Int,
        north: Int, east: Int, south: Int, west: Int,
        waterDepth: Float = 0f, frame: Int = 0
    ): Int {
        val grain = (hash(seed, x, y, tile * 17 + 3) % 1001) / 1000f - 0.5f
        val grainStrength = when (tile) {
            Tile.SAND, Tile.WASTELAND, Tile.ARCANE_DESERT -> 0.105f
            Tile.ROCKLANDS, Tile.MOUNTAIN, Tile.HILLS, Tile.CRYSTAL -> 0.09f
            Tile.SNOW, Tile.PERMAFROST -> 0.055f
            Tile.DEEP, Tile.SHALLOW -> 0.035f
            Tile.JUNGLE, Tile.FOREST, Tile.MAPLE, Tile.BIRCH, Tile.SWAMP -> 0.075f
            else -> 0.065f
        }
        var result = scale(baseColor, 1f + grain * grainStrength)

        // Four-neighbour boundaries form natural, irregular biome transitions instead of
        // perfectly flat paint blocks. Strong transitions are intentionally subtle at low zoom.
        var different = 0
        if (north != tile) different++
        if (east != tile) different++
        if (south != tile) different++
        if (west != tile) different++
        if (different > 0 && !Tile.isWater(tile)) {
            val edgeTone = when {
                tile == Tile.SAND || tile == Tile.ARCANE_DESERT -> 0xffd9bd7a.toInt()
                tile == Tile.SNOW || tile == Tile.PERMAFROST -> 0xffd8e6ec.toInt()
                tile == Tile.MOUNTAIN || tile == Tile.ROCKLANDS || tile == Tile.HILLS -> 0xffa39b8d.toInt()
                else -> 0xff82956a.toInt()
            }
            result = blend(result, edgeTone, (different * 5).coerceAtMost(18))
        }

        // Height discontinuities add a directional-looking bevel on the lower side of ridges.
        val centerHeight = height(tile)
        val relief = abs(centerHeight - height(north)) + abs(centerHeight - height(east)) +
            abs(centerHeight - height(south)) + abs(centerHeight - height(west))
        if (relief > 0) {
            val shade = (relief.coerceAtMost(8) * 0.012f)
            result = scale(result, 1f - shade + if (centerHeight > 1) 0.025f else 0f)
        }

        // Wet ground darkens and cools gradually; standing water receives a visible blue sheen.
        val wet = if (waterDepth.isFinite()) waterDepth.coerceIn(0f, 4f) else 0f
        if (wet > 0.12f && !Tile.isWater(tile)) {
            val amount = ((wet / 4f) * 52f).toInt().coerceIn(0, 52)
            result = blend(result, 0xff477f9b.toInt(), amount)
            result = scale(result, 1f - wet * 0.018f)
        }

        // Biome signatures: tiny flecks, not noisy checkerboards. Their frequency is fixed
        // in world coordinates, so zooming and frame rate never change the material pattern.
        val fleck = hash(seed xor 0x51ed2705L, x, y, tile * 31 + 11) % 97
        val accent = when (tile) {
            Tile.GRASS, Tile.SAVANNA, Tile.CLOVER, Tile.FLOWER -> 0xffd5d98a.toInt()
            Tile.FOREST, Tile.JUNGLE, Tile.MAPLE, Tile.BIRCH -> 0xffa4bd78.toInt()
            Tile.SWAMP, Tile.MUSHROOM, Tile.BIOMASS -> 0xffb2a17a.toInt()
            Tile.SNOW, Tile.PERMAFROST -> 0xffffffff.toInt()
            Tile.SAND, Tile.ARCANE_DESERT -> 0xffffe3a0.toInt()
            Tile.ROCKLANDS, Tile.MOUNTAIN, Tile.CRYSTAL -> 0xffc4c0b8.toInt()
            Tile.INFERNAL, Tile.LAVA -> 0xffffa04a.toInt()
            Tile.CELESTIAL, Tile.ENCHANTED, Tile.SPIRIT_GROVE -> 0xffd4f5dc.toInt()
            Tile.CORRUPTED, Tile.TUMOR, Tile.SINGULARITY -> 0xffb17ab4.toInt()
            Tile.CYBER -> 0xffa4d8ed.toInt()
            else -> 0xffd8d4bd.toInt()
        }
        val threshold = when (tile) {
            Tile.SAND, Tile.SNOW, Tile.PERMAFROST, Tile.ROCKLANDS, Tile.MOUNTAIN -> 12
            Tile.GRASS, Tile.FOREST, Tile.JUNGLE, Tile.MAPLE, Tile.BIRCH, Tile.FLOWER -> 8
            else -> 5
        }
        if (fleck < threshold) result = blend(result, accent, if (fleck < 3) 24 else 13)
        return result
    }
}
