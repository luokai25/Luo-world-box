package com.luokai.luoworldbox.core.civ

/** Population, household, migration and land-use rules shared by the world simulation. */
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

    fun isCity(tier: Tier): Boolean = tier.populationLimit >= 600

    /** A settlement cannot exceed either its developed housing or its era/infrastructure tier. */
    fun villagePopulationLimit(housingCapacity: Int, settlementLimit: Int): Int =
        minOf(housingCapacity.coerceAtLeast(0), settlementLimit.coerceAtLeast(0))

    fun canGrowVillage(population: Int, housingCapacity: Int, settlementLimit: Int): Boolean =
        population.coerceAtLeast(0) < villagePopulationLimit(housingCapacity, settlementLimit)

    /** Start planning a daughter settlement before the parent reaches its hard cap. */
    fun colonyThreshold(housingCapacity: Int, settlementLimit: Int): Int {
        val hardCap = villagePopulationLimit(housingCapacity, settlementLimit)
        if (hardCap <= 0) return Int.MAX_VALUE
        return (hardCap * 0.82f).toInt().coerceIn(1, hardCap)
    }

    fun shouldFoundColony(population: Int, housingCapacity: Int, settlementLimit: Int): Boolean =
        population >= 6 && population >= colonyThreshold(housingCapacity, settlementLimit)

    fun kingdomPopulationLimit(villages: Int, cityCount: Int, highestEra: Int): Int =
        (280 + villages.coerceAtLeast(1) * 190 + cityCount.coerceAtLeast(0) * 100 +
            highestEra.coerceIn(0, 11) * 18).coerceAtMost(12000)

    fun canGrowKingdom(population: Int, kingdomLimit: Int): Boolean =
        population.coerceAtLeast(0) < kingdomLimit.coerceAtLeast(0)

    /** Each household is capped by the design capacity of its home, with a safe global ceiling. */
    fun householdCapacity(buildingCapacity: Int): Int = buildingCapacity.coerceIn(1, 24)

    /**
     * Select whole family groups for migration. Never truncate the final list with take(),
     * because that can split parents from children after the selection has been made.
     * Families too large to move together are left in place for a later expansion attempt.
     */
    fun selectMigrationFamilies(
        familyAdultCounts: Map<Int, Int>,
        familyResidentCounts: Map<Int, Int>,
        minimumAdults: Int = 6,
        maximumAdults: Int = 24,
        maximumResidents: Int = 24
    ): Set<Int> {
        val candidates = familyAdultCounts.keys.sortedWith(
            compareByDescending<Int> { familyAdultCounts[it] ?: 0 }
                .thenBy { familyResidentCounts[it] ?: 0 }
                .thenBy { it }
        )
        val selected = LinkedHashSet<Int>()
        var adults = 0
        var residents = 0
        for (familyId in candidates) {
            val familyAdults = (familyAdultCounts[familyId] ?: 0).coerceAtLeast(0)
            val familyResidents = (familyResidentCounts[familyId] ?: familyAdults).coerceAtLeast(familyAdults)
            if (familyAdults == 0 || familyResidents > maximumResidents) continue
            if (adults + familyAdults > maximumAdults || residents + familyResidents > maximumResidents) continue
            selected.add(familyId)
            adults += familyAdults
            residents += familyResidents
            if (adults >= minimumAdults) break
        }
        return if (adults >= minimumAdults) selected else emptySet()
    }
}
