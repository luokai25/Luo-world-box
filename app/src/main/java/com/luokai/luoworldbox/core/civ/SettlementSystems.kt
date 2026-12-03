package com.luokai.luoworldbox.core.civ

/** Population and land-use rules for settlements. */
object SettlementSystems {
    data class Tier(val name: String, val populationLimit: Int, val footprintRadius: Float)

    fun tier(era: Int, buildingCount: Int): Tier = when {
        era >= 8 && buildingCount >= 30 -> Tier("Metropolis", 1200, 42f)
        era >= 5 && buildingCount >= 18 -> Tier("City", 620, 32f)
        era >= 2 && buildingCount >= 9 -> Tier("Town", 240, 24f)
        buildingCount >= 4 -> Tier("Village", 96, 17f)
        else -> Tier("Hamlet", 24, 10f)
    }
    fun populationLimit(era: Int, buildingCount: Int) = tier(era, buildingCount).populationLimit
    fun footprintLimit(era: Int, buildingCount: Int) = tier(era, buildingCount).footprintRadius
    fun kingdomPopulationLimit(villages: Int, cityCount: Int, highestEra: Int): Int =
        (280 + villages.coerceAtLeast(1) * 190 + cityCount.coerceAtLeast(0) * 100 +
            highestEra.coerceIn(0, 11) * 18).coerceAtMost(12000)
    fun colonyThreshold(population: Int, housingCapacity: Int, settlementLimit: Int): Int =
        maxOf(8, minOf((settlementLimit * 0.84f).toInt(), housingCapacity + 1))
    fun householdCapacity(buildingCapacity: Int): Int = buildingCapacity.coerceIn(1, 24)
}
