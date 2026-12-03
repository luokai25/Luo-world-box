package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.Powers
import com.luokai.luoworldbox.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DivineSystemsTest {
    @Test
    fun everyDivinePowerHasUniqueDesignedCatalogEntry() {
        val catalogIds = DivineSystems.ALL.map { it.id }
        val buttonIds = Powers.ALL.filter { it.tab == Tab.DIVINE }.map { it.id }
        val cultivationIds = Powers.ALL.filter { it.tab == Tab.CIVIL }.map { it.id }
        assertEquals(catalogIds.size, catalogIds.distinct().size)
        assertEquals(catalogIds.toSet(), buttonIds.toSet())
        assertTrue("Tower belongs in the cultivation/worldcraft category", "tower_99" in cultivationIds)
        assertEquals(17, catalogIds.size)
        assertTrue(DivineSystems.schools().size >= 8)
        for (skill in DivineSystems.ALL) {
            assertTrue(skill.rank in 1..3)
            assertTrue(skill.description.isNotBlank())
            assertNotNull(DivineSystems.get(skill.id))
        }
    }

    @Test
    fun starfallAndStormCrownCreateDistinctWorldEvents() {
        val world = World(64, 64, 101L)
        world.tiles.fill(Tile.GRASS.toByte())
        world.applyPower("starfall", 32f, 32f, 3)
        assertEquals(5, world.zones.count { it.type == Zone.METEOR })
        world.applyPower("storm_crown", 32f, 32f, 3)
        assertTrue(world.zones.any { it.type == Zone.RAIN })
        assertTrue(world.fxs().any { it.type == Fx.LIGHTNING })
    }

    @Test
    fun divineAegisCleansesAndShieldsNearbyLife() {
        val world = World(64, 64, 102L)
        world.tiles.fill(Tile.GRASS.toByte())
        val creature = world.spawn(Sp.HUMAN, 32f, 32f)!!
        creature.hp = creature.maxHp * 0.5f
        creature.burning = 5f
        creature.infected = 5f
        creature.frozen = 5f
        creature.mad = 5f
        world.applyPower("divine_aegis", 32f, 32f, 2)
        assertTrue(creature.shield >= creature.maxHp * 0.7f)
        assertEquals(0f, creature.burning, 0.001f)
        assertEquals(-1f, creature.infected, 0.001f)
        assertEquals(0f, creature.frozen, 0.001f)
        assertTrue(creature.hp > creature.maxHp * 0.5f)
    }

    @Test
    fun arcaneConvergenceAndSoulAwakeningDevelopSapientMagic() {
        val world = World(64, 64, 103L)
        world.tiles.fill(Tile.GRASS.toByte())
        val creature = world.spawn(Sp.HUMAN, 32f, 32f)!!
        world.applyPower("arcane_convergence", 32f, 32f, 3)
        assertTrue(creature.talent > 0f)
        assertTrue(creature.mana > 0f)
        assertTrue(creature.element in 0..8)
        world.applyPower("soul_awakening", 32f, 32f, 3)
        assertTrue(creature.talent >= 0.3f)
        assertTrue(world.tiles.any { it.toInt() == Tile.CRYSTAL || it.toInt() == Tile.ENCHANTED })
    }

    @Test
    fun migrationTectonicsAndAgeMiraclesChangeTheWorld() {
        val world = World(64, 64, 104L)
        world.tiles.fill(Tile.GRASS.toByte())
        world.applyPower("great_migration", 32f, 32f, 3)
        assertTrue(world.creatures.size >= 8)
        world.applyPower("tectonic_rift", 32f, 32f, 3)
        assertTrue(world.tiles.any { it.toInt() == Tile.LAVA })
        world.applyPower("age_of_miracles", 32f, 32f, 3)
        assertEquals(1, world.ageIdx)
    }
}
