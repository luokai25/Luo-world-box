package com.luokai.luoworldbox.core.civ

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettlementSystemsTest {
    @Test fun defensivePerimeterHasStableRadiusAndReservedGateApproach() {
        assertEquals(11.5f, SettlementSystems.defensivePerimeterRadius(8f), 0.001f)
        assertEquals(18f, SettlementSystems.defensivePerimeterRadius(30f), 0.001f)
        assertTrue(SettlementSystems.isGateApproach((Math.PI / 2.0).toFloat()))
        assertTrue(!SettlementSystems.isGateApproach(0f))
    }

    @Test fun settlementSpacingAccountsForBothVillageFootprints() {
        assertEquals(30f, SettlementSystems.minimumSettlementSpacing(20f, 12f), 0.001f)
        assertEquals(42f, SettlementSystems.minimumSettlementSpacing(10f, 32f), 0.001f)
        assertEquals(22f, SettlementSystems.minimumSettlementSpacing(2f, 3f), 0.001f)
    }

    @Test fun colonyMigrationAlwaysLeavesAdultsInTheParentVillage() {
        assertEquals(0, SettlementSystems.maximumColonyMigrants(4, 24))
        assertEquals(2, SettlementSystems.maximumColonyMigrants(6, 24))
        assertEquals(6, SettlementSystems.maximumColonyMigrants(10, 24))
        assertEquals(3, SettlementSystems.maximumColonyMigrants(20, 3))
    }

    @Test fun settlementTiersGrowWithInfrastructureAndEra() {
        assertEquals("Hamlet", SettlementSystems.tier(0, 2).name)
        assertEquals(96, SettlementSystems.populationLimit(0, 4))
        assertEquals("Town", SettlementSystems.tier(2, 9).name)
        assertEquals("City", SettlementSystems.tier(5, 18).name)
        assertEquals("Metropolis", SettlementSystems.tier(8, 30).name)
        assertTrue(SettlementSystems.isCity(SettlementSystems.tier(5, 18)))
        assertFalse(SettlementSystems.isCity(SettlementSystems.tier(2, 9)))
    }

    @Test fun foundingVillageAlwaysHasAnEligibleHousingBuilder() {
        assertFalse(SettlementSystems.shouldAssignHousingBuilder(1, 2, 0))
        assertTrue(SettlementSystems.shouldAssignHousingBuilder(2, 2, 0))
        assertTrue(SettlementSystems.shouldAssignHousingBuilder(4, 2, 0))
        assertFalse(SettlementSystems.shouldAssignHousingBuilder(4, 2, 2))
        assertTrue(SettlementSystems.shouldAssignHousingBuilder(8, 25, 0))
    }

    @Test fun footprintLimitsGrowButRemainFinite() {
        assertTrue(SettlementSystems.footprintLimit(0, 2) < SettlementSystems.footprintLimit(5, 18))
        assertTrue(SettlementSystems.footprintLimit(8, 30) <= 42f)
    }

    @Test fun villageCannotExceedHousingOrSettlementTier() {
        assertEquals(8, SettlementSystems.villagePopulationLimit(8, 96))
        assertEquals(24, SettlementSystems.villagePopulationLimit(40, 24))
        assertTrue(SettlementSystems.canGrowVillage(7, 8, 96))
        assertFalse(SettlementSystems.canGrowVillage(8, 8, 96))
    }

    @Test fun colonyPlanningStartsBeforeTheHardPopulationCap() {
        assertEquals(8, SettlementSystems.colonyThreshold(10, 96))
        assertTrue(SettlementSystems.shouldFoundColony(8, 10, 96))
        assertFalse(SettlementSystems.shouldFoundColony(7, 10, 96))
    }

    @Test fun smallSettlementCanFoundAColonyWithoutExceedingItsHousingCap() {
        assertFalse(SettlementSystems.shouldFoundColony(3, 4, 96))
        assertTrue(SettlementSystems.shouldFoundColony(4, 4, 96))
        assertFalse(SettlementSystems.shouldFoundColony(4, 0, 96))
    }

    @Test fun colonyAdultRequirementAdaptsToSmallHousingCaps() {
        assertEquals(4, SettlementSystems.minimumColonyAdults(4, 96))
        assertEquals(6, SettlementSystems.minimumColonyAdults(24, 96))
        assertEquals(0, SettlementSystems.minimumColonyAdults(0, 96))
    }

    @Test fun kingdomCapacityScalesWithSettlementsAndUrbanCenters() {
        assertTrue(SettlementSystems.kingdomPopulationLimit(5, 2, 8) >
            SettlementSystems.kingdomPopulationLimit(1, 0, 0))
        assertTrue(SettlementSystems.canGrowKingdom(10, 11))
        assertFalse(SettlementSystems.canGrowKingdom(11, 11))
    }

    @Test fun kingdomCapacityDoesNotOverflowForExtremeSettlementCounts() {
        assertEquals(12000, SettlementSystems.kingdomPopulationLimit(Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE))
    }

    @Test fun householdCapacityIsBoundedByBuildingDesign() {
        assertEquals(1, SettlementSystems.householdCapacity(0))
        assertEquals(6, SettlementSystems.householdCapacity(6))
        assertEquals(24, SettlementSystems.householdCapacity(40))
    }

    @Test fun migrationSelectsWholeFamilyGroupsWithoutExceedingCapacity() {
        val selected = SettlementSystems.selectMigrationFamilies(
            familyAdultCounts = linkedMapOf(1 to 3, 2 to 4, 3 to 5),
            familyResidentCounts = linkedMapOf(1 to 5, 2 to 6, 3 to 7)
        )
        assertEquals(setOf(3, 2), selected)
        assertEquals(13, selected.sumOf { mapOf(1 to 5, 2 to 6, 3 to 7)[it] ?: 0 })
    }

    @Test fun oversizedFamilyIsNeverSplitToForceAColony() {
        val selected = SettlementSystems.selectMigrationFamilies(
            familyAdultCounts = mapOf(1 to 8, 2 to 2),
            familyResidentCounts = mapOf(1 to 27, 2 to 4)
        )
        assertTrue(selected.isEmpty())
    }

    @Test fun migrationFailsSafelyWhenThereAreNotEnoughAdults() {
        val selected = SettlementSystems.selectMigrationFamilies(
            familyAdultCounts = mapOf(1 to 3, 2 to 2),
            familyResidentCounts = mapOf(1 to 4, 2 to 3)
        )
        assertTrue(selected.isEmpty())
    }

    @Test fun migrationSearchRemainsBoundedWhenCallersSupplyExtremeLimits() {
        val adults = (1..30).associateWith { 1 }
        val residents = (1..30).associateWith { 1 }
        val selected = SettlementSystems.selectMigrationFamilies(
            familyAdultCounts = adults,
            familyResidentCounts = residents,
            minimumAdults = Int.MAX_VALUE,
            maximumAdults = Int.MAX_VALUE,
            maximumResidents = Int.MAX_VALUE
        )
        assertEquals(24, selected.size)
        assertTrue(selected.all { it in adults.keys })
    }
    @Test fun migrationFindsAValidCombinationWhenGreedyChoiceGetsTrapped() {
        val selected = SettlementSystems.selectMigrationFamilies(
            familyAdultCounts = linkedMapOf(1 to 5, 2 to 3, 3 to 3),
            familyResidentCounts = linkedMapOf(1 to 20, 2 to 5, 3 to 5)
        )
        assertEquals(setOf(2, 3), selected)
        assertEquals(6, selected.sumOf { mapOf(1 to 5, 2 to 3, 3 to 3)[it] ?: 0 })
        assertEquals(10, selected.sumOf { mapOf(1 to 20, 2 to 5, 3 to 5)[it] ?: 0 })
    }

    @Test fun migrationFallbackStillHonorsBothHardLimits() {
        val selected = SettlementSystems.selectMigrationFamilies(
            familyAdultCounts = mapOf(1 to 5, 2 to 3, 3 to 3, 4 to 30),
            familyResidentCounts = mapOf(1 to 20, 2 to 5, 3 to 5, 4 to 30),
            minimumAdults = 6,
            maximumAdults = 8,
            maximumResidents = 12
        )
        assertEquals(setOf(2, 3), selected)
        assertTrue(selected.sumOf { mapOf(1 to 5, 2 to 3, 3 to 3, 4 to 30)[it] ?: 0 } <= 8)
        assertTrue(selected.sumOf { mapOf(1 to 20, 2 to 5, 3 to 5, 4 to 30)[it] ?: 0 } <= 12)
    }

    @Test fun settlementSitesFavorFertileLandWithBalancedWaterAccess() {
        val balanced = SettlementSystems.siteSuitabilityScore(8, 4, 3, 2, 0, true)
        val dry = SettlementSystems.siteSuitabilityScore(8, 4, 0, 2, 0, true)
        val flooded = SettlementSystems.siteSuitabilityScore(8, 4, 14, 2, 0, true)
        assertTrue(balanced > dry)
        assertTrue(balanced > flooded)
    }

    @Test fun settlementSiteScoringPenalizesHazardsAndRewardsUsefulResources() {
        val safe = SettlementSystems.siteSuitabilityScore(6, 3, 3, 2, 0, true)
        val hazardous = SettlementSystems.siteSuitabilityScore(6, 3, 3, 2, 3, true)
        val resourceRich = SettlementSystems.siteSuitabilityScore(6, 5, 3, 4, 0, true)
        assertTrue(safe > hazardous)
        assertTrue(resourceRich > safe)
    }

    @Test fun settlementSiteScoringHandlesNegativeCountsAndBoundsRandomVariation() {
        val baseline = SettlementSystems.siteSuitabilityScore(0, 0, 0, 0, 0, false)
        val sanitized = SettlementSystems.siteSuitabilityScore(-4, -2, -9, -1, -3, false, 99f)
        assertTrue(sanitized > baseline)
        assertEquals(baseline + 0.35f, sanitized, 0.0001f)
    }

    @Test fun marketNeedAndWorkPriorityRespondToScarcity() {
        assertEquals(1f, SettlementSystems.marketNeed(0, 100), 0.0001f)
        assertEquals(0f, SettlementSystems.marketNeed(120, 100), 0.0001f)
        assertEquals(1f, SettlementSystems.marketNeed(-10, 0), 0.0001f)
        assertTrue(SettlementSystems.marketWorkMultiplier(0, 100) >
            SettlementSystems.marketWorkMultiplier(80, 100))
        assertTrue(SettlementSystems.marketWorkMultiplier(100, 100) <
            SettlementSystems.marketWorkMultiplier(0, 100))
    }

    @Test fun tradeRoutesPreferSaferAndMorePassableTerrain() {
        val clear = SettlementSystems.tradeRouteCost(40f, 0f, 0f, 0f, false)
        val rough = SettlementSystems.tradeRouteCost(40f, 0.6f, 0f, 0f, false)
        val dangerous = SettlementSystems.tradeRouteCost(40f, 0f, 0.2f, 0f, false)
        val waterBlocked = SettlementSystems.tradeRouteCost(40f, 0f, 0f, 0.5f, false)
        val waterborne = SettlementSystems.tradeRouteCost(40f, 0f, 0f, 0.5f, true)
        assertTrue(clear < rough)
        assertTrue(rough < dangerous)
        assertTrue(clear < waterBlocked)
        assertTrue(waterborne < waterBlocked)
    }

    @Test fun tradeRouteCostSanitizesInvalidTerrainRatios() {
        val baseline = SettlementSystems.tradeRouteCost(20f, 0f, 0f, 0f, false)
        assertEquals(0f, SettlementSystems.tradeRouteCost(-20f, -1f, -1f, -1f, false), 0.0001f)
        assertEquals(20f * (1f + 0.45f + 2f + 1.5f),
            SettlementSystems.tradeRouteCost(20f, 2f, 2f, 2f, false), 0.0001f)
    }

}
