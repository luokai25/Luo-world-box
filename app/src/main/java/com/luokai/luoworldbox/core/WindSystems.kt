package com.luokai.luoworldbox.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class WindSample(val x: Float, val y: Float) {
    val strength: Float get() = sqrt(x * x + y * y)
}

/**
 * Seed-stable regional wind. Direction changes gradually by climate epoch and
 * terrain sheltering keeps forests and valleys from behaving like exposed peaks.
 */
object WindSystems {
    fun sampleAt(world: World, x: Int, y: Int): WindSample {
        if (world.w <= 0 || world.h <= 0) return WindSample(0f, 0f)
        val cx = x.coerceIn(0, world.w - 1)
        val cy = y.coerceIn(0, world.h - 1)
        val epoch = (world.time / 12.0).toInt()
        val chunkX = cx / 32
        val chunkY = cy / 32
        val prevailing = random01(world.seed, 0, 0, epoch).toDouble() * (2.0 * PI)
        val local = (random01(world.seed xor -3335678366873096957L, chunkX, chunkY, epoch).toDouble() - 0.5) * 0.7
        val angle = prevailing + local
        val climate = WorldClimateSystems.sampleAt(world, cx, cy)
        val tile = world.tiles[cy * world.w + cx].toInt()
        val base = when (climate.weather) {
            WorldWeather.CLEAR -> 0.10f
            WorldWeather.RAIN -> 0.34f
            WorldWeather.STORM -> 0.95f
            WorldWeather.SNOW -> 0.28f
            WorldWeather.MIST -> 0.08f
            WorldWeather.DROUGHT -> 0.62f
        }
        val shelter = when (tile) {
            Tile.FOREST, Tile.JUNGLE, Tile.MAPLE, Tile.BIRCH -> 0.72f
            Tile.MOUNTAIN, Tile.HILLS, Tile.ROCKLANDS -> 1.12f
            Tile.DEEP, Tile.SHALLOW -> 1.06f
            else -> 1f
        }
        val gust = 0.75f + random01(world.seed xor 0x4F1BBCDCBFA54001L, chunkX, chunkY, epoch) * 0.5f
        val magnitude = (base * shelter * gust).coerceIn(0f, 1.15f)
        return WindSample(
            (cos(angle) * magnitude.toDouble()).toFloat(),
            (sin(angle) * magnitude.toDouble()).toFloat()
        )
    }

    /** Downwind fire spread rises; upwind spread is suppressed without being impossible. */
    fun fireSpreadMultiplier(wind: WindSample, directionX: Int, directionY: Int): Float {
        val strength = wind.strength
        if (!strength.isFinite() || strength <= 0.0001f) return 1f
        val directionLength = sqrt((directionX * directionX + directionY * directionY).toFloat())
        if (directionLength <= 0f) return 1f
        val alignment = (wind.x * directionX + wind.y * directionY) / (strength * directionLength)
        return (1f + alignment * strength * 1.55f).coerceIn(0.18f, 2.55f)
    }

    private fun random01(seed: Long, x: Int, y: Int, epoch: Int): Float {
        var z = seed xor (x.toLong() * -7046029254386353131L) xor
            (y.toLong() * -4658895280553007687L) xor (epoch.toLong() * -7723592293110705685L)
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        z = z xor (z ushr 31)
        return ((z ushr 40) and 0xFFFFFFL).toFloat() / 16777215f
    }
}
