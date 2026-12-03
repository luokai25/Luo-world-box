package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.ensureQi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldCreatorSystemsTest {
    private fun world() = World(64, 64, 1234L)

    @Test
    fun playerCanSetAnyWorldAgeAndInvalidIndexesAreSafelyClamped() {
        val w = world()
        for (index in WorldAges.ALL.indices) {
            assertEquals(index, WorldCreatorSystems.setAge(w, index))
            assertEquals(index, w.ageIdx)
        }
        assertEquals(0, WorldCreatorSystems.setAge(w, -99))
        assertEquals(6, WorldCreatorSystems.setAge(w, 999))
    }

    @Test
    fun civilizationFocusDirectlyChangesEveryVillagePriority() {
        val w = world()
        w.villages.add(Village(1, "North", 0, 12f, 12f))
        w.villages.add(Village(2, "South", 0, 42f, 42f))
        for (focus in CivilizationFocus.values()) {
            assertEquals(2, WorldCreatorSystems.setCivilizationFocus(w, focus))
            assertTrue(w.villages.all {
                it.warlike in 0f..1f && it.scholarly in 0f..1f &&
                    it.spiritual in 0f..1f && it.mercantile in 0f..1f
            })
            when (focus) {
                CivilizationFocus.BALANCED -> assertTrue(w.villages.all {
                    it.warlike == 0.5f && it.scholarly == 0.5f &&
                        it.spiritual == 0.5f && it.mercantile == 0.5f
                })
                CivilizationFocus.SCHOLARLY -> assertTrue(w.villages.all { it.scholarly > it.warlike })
                CivilizationFocus.SPIRITUAL -> assertTrue(w.villages.all { it.spiritual > it.mercantile })
                CivilizationFocus.MARTIAL -> assertTrue(w.villages.all { it.warlike > it.scholarly })
                CivilizationFocus.MERCANTILE -> assertTrue(w.villages.all { it.mercantile > it.warlike })
            }
        }
    }

    @Test
    fun spiritTideReplenishesTheLeyNetworkAndCultivators() {
        val w = world()
        w.ensureQi()
        w.qi.fill(0f)
        val cultivator = Creature(41, 0, 10f, 10f, true).also {
            it.realm = 2
            it.qi = 0f
        }
        val nonCultivator = Creature(42, 0, 12f, 10f, true).also { it.realm = 0 }
        w.creatures.add(cultivator)
        w.creatures.add(nonCultivator)

        assertEquals(1, WorldCreatorSystems.spiritTide(w))
        assertTrue(w.qi.indices.all { w.qi[it] >= w.qiMax[it] * 0.87f })
        assertTrue(cultivator.qi > 0f)
        assertEquals(0f, nonCultivator.qi, 0.0001f)
    }

    @Test
    fun evolutionSurgeAwakensAndStrengthensLivingCreaturesOnly() {
        val w = world()
        val living = Creature(31, 0, 10f, 10f, true).also {
            it.talent = 0.22f
            it.hp = 1f
            it.element = -1
        }
        val dead = Creature(32, 0, 11f, 10f, true).also { it.alive = false }
        w.creatures.add(living)
        w.creatures.add(dead)

        assertEquals(1, WorldCreatorSystems.evolutionSurge(w))
        assertTrue(living.talent > 0.22f)
        assertTrue(living.element in 0..8)
        assertTrue(living.qi > 0f)
        assertTrue(living.mana > 0f)
        assertTrue(living.hp > 1f && living.hp <= living.maxHp)
        assertEquals(0f, dead.talent, 0.0001f)
        assertEquals(0f, dead.qi, 0.0001f)
    }
}
