package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class WorldPopulationSystemsTest {
    @Test
    fun largeManualSapientSpawnsUseExpandedMapScaledCap() {
        val world = World(64, 64, 17L)
        repeat(1_205) { world.spawn(Sp.HUMAN, 20f, 20f) }
        assertEquals(1_200, world.population())
        world.kill(world.creatures.first { it.alive })
        assertNotNull(world.spawn(Sp.HUMAN, 20f, 20f))
        assertEquals(1_200, world.population())
    }

    @Test
    fun speciesCountCacheTracksDeathsAndNewSpawns() {
        val world = World(64, 64, 18L)
        val first = world.spawn(Sp.HUMAN, 20f, 20f)!!
        world.spawn(Sp.HUMAN, 21f, 20f)
        world.kill(first)
        repeat(1_199) { world.spawn(Sp.HUMAN, 22f, 20f) }
        assertEquals(1_200, world.population())
    }
}
