package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransportSystemsTest {
    @Test fun vesselsRequireBothAResearchedTechnologyAndDock() {
        assertEquals(TransportSystems.NONE, TransportSystems.vesselTier(false, true, true, true))
        assertEquals(TransportSystems.NONE, TransportSystems.vesselTier(true, false, true, true))
        assertEquals(TransportSystems.RAFT, TransportSystems.vesselTier(true, true, false, false))
    }

    @Test fun maritimeTechnologyUnlocksProgressivelyBetterVessels() {
        assertEquals(TransportSystems.RAFT, TransportSystems.vesselTier(true, true, false, false))
        assertEquals(TransportSystems.SAILING_BOAT, TransportSystems.vesselTier(true, true, true, false))
        assertEquals(TransportSystems.SHIP, TransportSystems.vesselTier(true, true, true, true))
    }

    @Test fun deepWaterNavigationHonorsSpeciesAndVesselCapabilities() {
        assertTrue(TransportSystems.canNavigateDeepWater(false, false, 0, TransportSystems.RAFT))
        assertTrue(TransportSystems.canNavigateDeepWater(false, false, TransportSystems.SHIP, 0))
        assertTrue(TransportSystems.canNavigateDeepWater(false, true, 0, 0))
        assertTrue(TransportSystems.canNavigateDeepWater(true, false, 0, 0))
        assertFalse(TransportSystems.canNavigateDeepWater(false, false, 0, 0))
    }

    @Test fun embarkationRequiresBeingNearTheDock() {
        assertTrue(TransportSystems.canEmbarkAt(4f, 5f, 0.5f, 0.5f))
        assertFalse(TransportSystems.canEmbarkAt(30f, 30f, 0.5f, 0.5f))
    }

    @Test fun betterShipsImproveTravelSpeed() {
        assertTrue(TransportSystems.speedMultiplier(TransportSystems.SHIP) >
            TransportSystems.speedMultiplier(TransportSystems.SAILING_BOAT))
        assertTrue(TransportSystems.speedMultiplier(TransportSystems.SAILING_BOAT) >
            TransportSystems.speedMultiplier(TransportSystems.RAFT))
        assertEquals("On foot", TransportSystems.vesselName(0))
        assertEquals("Ship", TransportSystems.vesselName(3))
    }
    @Test fun seaTradeRequiresBoatbuildingAndDocksAtBothEnds() {
        assertTrue(TransportSystems.canTradeBySea(true, true, true))
        assertFalse(TransportSystems.canTradeBySea(false, true, true))
        assertFalse(TransportSystems.canTradeBySea(true, false, true))
        assertFalse(TransportSystems.canTradeBySea(true, true, false))
    }

}
