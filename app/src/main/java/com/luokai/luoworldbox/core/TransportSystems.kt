package com.luokai.luoworldbox.core

/**
 * Technology-gated maritime transport rules. Vessel state lives on the travelling creature,
 * so it remains compatible with the existing movement and save model.
 */
object TransportSystems {
    const val NONE = 0
    const val RAFT = 1
    const val SAILING_BOAT = 2
    const val SHIP = 3

    fun vesselTier(
        hasDock: Boolean,
        boatbuilding: Boolean,
        sailing: Boolean,
        shipbuilding: Boolean
    ): Int {
        if (!hasDock || !boatbuilding) return NONE
        return when {
            shipbuilding && sailing -> SHIP
            sailing -> SAILING_BOAT
            else -> RAFT
        }
    }

    fun canNavigateDeepWater(
        flies: Boolean,
        swims: Boolean,
        vesselType: Int,
        availableVesselType: Int
    ): Boolean = flies || swims || vesselType in RAFT..SHIP || availableVesselType in RAFT..SHIP

    /** Embarkation is only allowed beside a real coastal dock, not anywhere on the map. */
    fun canEmbarkAt(x: Float, y: Float, dockX: Float, dockY: Float, range: Float = 8f): Boolean {
        val dx = x - dockX
        val dy = y - dockY
        return dx * dx + dy * dy <= range * range
    }

    /** Merchant sea routes need researched boatbuilding and usable docks at both ends. */
    fun canTradeBySea(originDockNearby: Boolean, destinationHasDock: Boolean, boatbuilding: Boolean): Boolean =
        originDockNearby && destinationHasDock && boatbuilding

    fun speedMultiplier(vesselType: Int): Float = when (vesselType) {
        RAFT -> 0.82f
        SAILING_BOAT -> 1.08f
        SHIP -> 1.28f
        else -> 1f
    }

    fun vesselName(vesselType: Int): String = when (vesselType) {
        RAFT -> "Raft"
        SAILING_BOAT -> "Sailing boat"
        SHIP -> "Ship"
        else -> "On foot"
    }
}
