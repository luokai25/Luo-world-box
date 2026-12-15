package com.luokai.luoworldbox.core

/** Tuned wildfire and civilian response rules; probabilities are per simulation tick. */
object FireControlSystems {
    fun spreadChance(tile: Int, ageMultiplier: Float): Float {
        val fuel = if (tile == Tile.FOREST) 0.012f else 0.006f
        return (fuel * ageMultiplier.coerceIn(0.2f, 2f)).coerceIn(0.001f, 0.024f)
    }

    fun extinguishChance(responders: Int, hasNearbyWater: Boolean): Float {
        if (responders <= 0) return 0f
        val crew = (responders.coerceAtMost(8) * 0.035f)
        val waterBonus = if (hasNearbyWater) 0.24f else 0.04f
        return (crew + waterBonus).coerceIn(0f, 0.58f)
    }

    fun shouldProtectEmptySettlement(emptySeconds: Float): Boolean = emptySeconds <= 240f
}
