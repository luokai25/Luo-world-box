package com.luokai.luoworldbox.core.civ

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettlementSystemsTest {
    @Test fun settlementTiersGrowWithInfrastructureAndEra() {
        assertEquals("Hamlet", SettlementSystems.tier(0, 2).name)
        assertEquals(96, SettlementSystems.populationLimit(0, 4))
        assertEquals("Town", SettlementSystems.tier(2, 9).name)
        assertEquals("City", SettlementSystems.tier(5, 18).name)
        assertEquals("Metropolis", SettlementSystems.tier(8, 30).name)
    }
    @Test fun footprintLimitsGrowButRemainFinite() {
        assertTrue(SettlementSystems.footprintLimit(0, 2) < SettlementSystems.footprintLimit(5, 18))
        assertTrue(SettlementSystems.footprintLimit(8, 30) <= 42f)
    }
    @Test fun kingdomCapacityScalesWithSettlementsAndUrbanCenters() {
        assertTrue(SettlementSystems.kingdomPopulationLimit(5, 2, 8) >
            SettlementSystems.kingdomPopulationLimit(1, 0, 0))
    }
    @Test fun householdCapacityIsBoundedByBuildingDesign() {
        assertEquals(1, SettlementSystems.householdCapacity(0))
        assertEquals(6, SettlementSystems.householdCapacity(6))
        assertEquals(24, SettlementSystems.householdCapacity(40))
    }
}
