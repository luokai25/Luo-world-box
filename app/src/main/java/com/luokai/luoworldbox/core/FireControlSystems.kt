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
    /** Start moving before a nearby flame ignites the creature; burning always overrides distance. */
    fun shouldEvacuate(activelyBurning: Boolean, nearestFireDistance: Float): Boolean =
        activelyBurning || nearestFireDistance.isFinite() && nearestFireDistance <= 2.5f

    /** A fleeing creature may cross shallow water, but must avoid lethal terrain. */
    fun isSafeEscapeTerrain(tile: Int, swims: Boolean, flies: Boolean): Boolean =
        flies || (tile != Tile.LAVA && (tile != Tile.DEEP || swims))

    /** Lower scores are safer; nearby flames dominate distance and minor terrain preferences. */
    fun escapeTileScore(
        nearbyFireCount: Int,
        environmentalHazard: Float,
        distance: Float,
        shallowWater: Boolean
    ): Float =
        nearbyFireCount.coerceAtLeast(0) * 12f +
            environmentalHazard.coerceAtLeast(0f) * 18f +
            distance.coerceAtLeast(0f) * 0.08f -
            if (shallowWater) 2.5f else 0f

}
