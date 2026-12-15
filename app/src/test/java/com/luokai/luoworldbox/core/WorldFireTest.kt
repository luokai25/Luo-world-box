package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldFireTest {
    @Test fun aTileCannotBeQueuedTwiceBeforeTheFireListIsCompacted() {
        val world = World(64, 64, 123L)
        val index = 12 * world.w + 12
        world.setTile(index, Tile.FOREST)
        world.ignite(index)
        assertEquals(1, world.burningTiles().count { it == index })

        // Simulate rain extinguishing a tile after its entry was queued but
        // before the active-fire list reaches its compaction pass.
        world.fire[index] = 0
        world.ignite(index)
        assertEquals(1, world.burningTiles().count { it == index })

        val stepFire = World::class.java.getDeclaredMethod("stepFire").apply {
            isAccessible = true
        }
        stepFire.invoke(world)
        assertTrue(world.burningTiles().isEmpty())

        world.ignite(index)
        assertEquals(1, world.burningTiles().count { it == index })
    }

    @Test fun wildfireSpreadIsBoundedAndForestOnlyHasAModestFuelBonus() {
        val grass = FireControlSystems.spreadChance(Tile.GRASS, 1f)
        val forest = FireControlSystems.spreadChance(Tile.FOREST, 1f)
        assertTrue(grass in 0.001f..0.01f)
        assertTrue(forest > grass)
        assertTrue(FireControlSystems.spreadChance(Tile.FOREST, 1.7f) <= 0.024f)
    }

    @Test fun organizedVillagersCanExtinguishFireAndWaterImprovesResponse() {
        assertEquals(0f, FireControlSystems.extinguishChance(0, true), 0.0001f)
        assertTrue(FireControlSystems.extinguishChance(4, true) >
            FireControlSystems.extinguishChance(4, false))
    }

    @Test fun anEmptySettlementIsNotImmediatelyDeleted() {
        assertTrue(FireControlSystems.shouldProtectEmptySettlement(40f))
        assertTrue(!FireControlSystems.shouldProtectEmptySettlement(241f))
    }
    @Test fun fireEvacuationStartsBeforeAFlameReachesTheCreature() {
        assertTrue(FireControlSystems.shouldEvacuate(false, 2f))
        assertTrue(!FireControlSystems.shouldEvacuate(false, 3f))
        assertTrue(FireControlSystems.shouldEvacuate(true, 20f))
    }

    @Test fun fireEscapePrefersSafeGroundAndShallowWater() {
        assertTrue(FireControlSystems.isSafeEscapeTerrain(Tile.SHALLOW, false, false))
        assertTrue(!FireControlSystems.isSafeEscapeTerrain(Tile.LAVA, false, false))
        assertTrue(!FireControlSystems.isSafeEscapeTerrain(Tile.DEEP, false, false))
        assertTrue(FireControlSystems.isSafeEscapeTerrain(Tile.DEEP, true, false))
        assertTrue(FireControlSystems.escapeTileScore(0, 0f, 5f, true) <
            FireControlSystems.escapeTileScore(1, 0f, 5f, false))
    }

}