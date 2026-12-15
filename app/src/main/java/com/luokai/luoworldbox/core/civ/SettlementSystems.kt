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

    /** Prevents founding settlements from stalling when neither of two founders passes id%4. */
    fun shouldAssignHousingBuilder(creatureId: Int, population: Int, activeBuilders: Int): Boolean {
        val earlyBuilder = population in 1..4 && creatureId % 2 == 0
        val eligible = creatureId % 4 == 0 || earlyBuilder
        return eligible && activeBuilders < maxOf(1, 2 + population.coerceAtLeast(0) / 25)
    }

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

    fun minimumColonyAdults(housingCapacity: Int, settlementLimit: Int): Int {
        val hardCap = villagePopulationLimit(housingCapacity, settlementLimit)
        return if (hardCap <= 0) 0 else minOf(6, hardCap)
    }

    fun shouldFoundColony(population: Int, housingCapacity: Int, settlementLimit: Int): Boolean {
        val hardCap = villagePopulationLimit(housingCapacity, settlementLimit)
        if (hardCap <= 0) return false
        // Small homes may have a hard cap below six; never require more residents
        // than the parent settlement is physically allowed to house.
        return population >= minOf(6, hardCap) &&
            population >= colonyThreshold(housingCapacity, settlementLimit)
    }

    fun kingdomPopulationLimit(villages: Int, cityCount: Int, highestEra: Int): Int =
        (280L + villages.coerceAtLeast(1).toLong() * 190L +
            cityCount.coerceAtLeast(0).toLong() * 100L +
            highestEra.coerceIn(0, 11).toLong() * 18L).coerceAtMost(12000L).toInt()

    fun canGrowKingdom(population: Int, kingdomLimit: Int): Boolean =
        population.coerceAtLeast(0) < kingdomLimit.coerceAtLeast(0)

    /** Perimeter spacing is independent of building count so new homes do not move the wall. */
    fun defensivePerimeterRadius(settlementRadius: Float): Float =
        (settlementRadius + 3.5f).coerceIn(8f, 18f)

    /** The southern opening is reserved for one gate; walls must not occupy its approach. */
    fun isGateApproach(angleRadians: Float): Boolean {
        val twoPi = (Math.PI * 2.0).toFloat()
        val angle = ((angleRadians % twoPi) + twoPi) % twoPi
        val south = (Math.PI / 2.0).toFloat()
        val delta = kotlin.math.abs(angle - south)
        return minOf(delta, twoPi - delta) < 0.20f
    }

    /** Distance floor for a daughter settlement: neither overlaps its parent nor crowds a town. */
    fun minimumSettlementSpacing(originRadius: Float, otherRadius: Float): Float =
        maxOf(22f, originRadius.coerceAtLeast(0f) + 10f, otherRadius.coerceAtLeast(0f) + 10f)

    /** Scores a potential settlement catchment: fertile land and woodland matter, while
     * nearby water is valuable but excessive water means flood-prone or fragmented terrain. */
    fun siteSuitabilityScore(
        fertileTiles: Int,
        woodlandTiles: Int,
        waterTiles: Int,
        stoneTiles: Int,
        hazardTiles: Int,
        fertileCenter: Boolean,
        variation: Float = 0f
    ): Float {
        val fertile = fertileTiles.coerceAtLeast(0)
        val woodland = woodlandTiles.coerceAtLeast(0)
        val water = waterTiles.coerceAtLeast(0)
        val stone = stoneTiles.coerceAtLeast(0)
        val hazards = hazardTiles.coerceAtLeast(0)
        val waterValue = minOf(water, 5) * 0.38f - (water - 5).coerceAtLeast(0) * 0.18f
        return (if (fertileCenter) 2.5f else 0.8f) + fertile * 0.46f +
            woodland * 0.25f + waterValue + stone * 0.18f - hazards * 1.5f +
            variation.coerceIn(0f, 0.35f)
    }

    /** Estimated overland trade cost from sampled terrain along a route corridor. */
    fun tradeRouteCost(
        distance: Float,
        roughTerrainRatio: Float,
        hazardRatio: Float,
        waterRatio: Float,
        canCrossWater: Boolean
    ): Float {
        val length = distance.coerceAtLeast(0f)
        val rough = roughTerrainRatio.coerceIn(0f, 1f)
        val hazards = hazardRatio.coerceIn(0f, 1f)
        val water = waterRatio.coerceIn(0f, 1f)
        val waterPenalty = if (canCrossWater) 0.25f else 1.5f
        return length * (1f + rough * 0.45f + hazards * 2f + water * waterPenalty)
    }

    /** Market pressure rises as a settlement's stock falls below its population-scaled reserve. */
    fun marketNeed(stock: Int, targetReserve: Int): Float {
        val target = targetReserve.coerceAtLeast(1)
        val available = stock.coerceAtLeast(0)
        return ((target - available).toFloat() / target).coerceIn(0f, 1f)
    }

    /** Converts scarcity into a bounded worker-allocation multiplier. */
    fun marketWorkMultiplier(stock: Int, targetReserve: Int): Float =
        0.65f + marketNeed(stock, targetReserve) * 1.35f

    /** Each household is capped by the design capacity of its home, with a safe global ceiling. */
    fun householdCapacity(buildingCapacity: Int): Int = buildingCapacity.coerceIn(1, 24)

    /** Keep a viable founding population in the parent instead of moving an entire village. */
    fun maximumColonyMigrants(totalAdults: Int, migrationCapacity: Int, minimumAdultsToRemain: Int = 4): Int =
        minOf(migrationCapacity.coerceAtLeast(0),
            (totalAdults - minimumAdultsToRemain.coerceAtLeast(0)).coerceAtLeast(0))

    /**
     * Select whole family groups for migration. Preserve the original greedy preference whenever
     * it succeeds. If that choice gets trapped by one unusually large family, use a bounded
     * 25x25 dynamic-programming search to find another valid combination without splitting anyone.
     */
    fun selectMigrationFamilies(
        familyAdultCounts: Map<Int, Int>,
        familyResidentCounts: Map<Int, Int>,
        minimumAdults: Int = 6,
        maximumAdults: Int = 24,
        maximumResidents: Int = 24
    ): Set<Int> {
        // The model is intentionally bounded by the household design ceiling even if
        // an external caller supplies an unexpectedly large limit.
        val maxAdults = maximumAdults.coerceIn(0, 24)
        val maxResidents = maximumResidents.coerceIn(0, 24)
        val minAdults = minimumAdults.coerceIn(1, 24)
        if (maxAdults < minAdults || maxResidents == 0) return emptySet()

        val candidates = familyAdultCounts.keys.sortedWith(
            compareByDescending<Int> { familyAdultCounts[it] ?: 0 }
                .thenBy { familyResidentCounts[it] ?: 0 }
                .thenBy { it }
        ).mapNotNull { id ->
            val adults = (familyAdultCounts[id] ?: 0).coerceAtLeast(0)
            val residents = (familyResidentCounts[id] ?: adults).coerceAtLeast(adults)
            if (adults == 0 || adults > maxAdults || residents > maxResidents) null
            else Triple(id, adults, residents)
        }

        // Keep the established selection order and outcome for all cases it can solve.
        val greedy = LinkedHashSet<Int>()
        var greedyAdults = 0
        var greedyResidents = 0
        for ((id, adults, residents) in candidates) {
            if (greedyAdults + adults > maxAdults || greedyResidents + residents > maxResidents) continue
            greedy.add(id)
            greedyAdults += adults
            greedyResidents += residents
            if (greedyAdults >= minAdults) return greedy
        }

        // A bounded exact fallback: at most 24 adult slots x 24 resident slots, regardless of
        // how many families live in the source settlement.
        val paths = Array(maxAdults + 1) { arrayOfNulls<List<Int>>(maxResidents + 1) }
        paths[0][0] = emptyList()
        for ((id, adults, residents) in candidates) {
            for (adultTotal in maxAdults - adults downTo 0) {
                for (residentTotal in maxResidents - residents downTo 0) {
                    val previous = paths[adultTotal][residentTotal] ?: continue
                    val nextAdults = adultTotal + adults
                    val nextResidents = residentTotal + residents
                    if (paths[nextAdults][nextResidents] == null) {
                        paths[nextAdults][nextResidents] = previous + id
                    }
                }
            }
        }

        var bestAdults = Int.MAX_VALUE
        var bestResidents = Int.MAX_VALUE
        var best: List<Int>? = null
        for (adultTotal in minAdults..maxAdults) {
            for (residentTotal in 1..maxResidents) {
                val selection = paths[adultTotal][residentTotal] ?: continue
                if (adultTotal < bestAdults ||
                    (adultTotal == bestAdults && residentTotal < bestResidents)) {
                    bestAdults = adultTotal
                    bestResidents = residentTotal
                    best = selection
                }
            }
        }
        return best?.toCollection(LinkedHashSet()) ?: emptySet()
    }
}
