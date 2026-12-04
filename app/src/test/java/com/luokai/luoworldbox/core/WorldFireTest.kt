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
}
