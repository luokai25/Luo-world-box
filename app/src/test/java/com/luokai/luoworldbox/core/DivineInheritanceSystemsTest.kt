package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DivineInheritanceSystemsTest {
    private fun world() = World(64, 64, 441L).also { it.tiles.fill(Tile.GRASS.toByte()) }

    @Test
    fun discipleshipRequiresALivingSapientAndANearbyLivingGod() {
        val w = world()
        val god = GodSystems.summon(w, "odin", 20f, 20f)!!
        val mortal = Creature(401, Sp.HUMAN.id, 22f, 20f, true).also { it.realm = 1 }
        val beast = Creature(402, Sp.WOLF.id, 22f, 20f, true)
        val distant = Creature(403, Sp.HUMAN.id, 55f, 55f, true).also { it.realm = 1 }
        assertTrue(DivineInheritanceSystems.pledge(w, mortal, god.id))
        assertFalse(DivineInheritanceSystems.pledge(w, beast, god.id))
        assertFalse(DivineInheritanceSystems.pledge(w, distant, god.id))
        assertEquals(god.id, mortal.divinePatronId)
    }

    @Test
    fun disciplesTrainNearTheirPatronAndUnlockRankedTechniques() {
        val w = world()
        val god = GodSystems.summon(w, "thor", 20f, 20f)!!
        val disciple = Creature(404, Sp.HUMAN.id, 21f, 20f, true).also {
            it.realm = 1
            it.skill[Job.SOLDIER] = 80f
        }
        assertTrue(DivineInheritanceSystems.pledge(w, disciple, god.id))
        DivineInheritanceSystems.tick(w, 300f)
        assertTrue(disciple.divineDiscipline >= 10f)
        assertTrue(disciple.divineDisciplineRank >= 1)
        assertTrue(disciple.divineTechniques != 0L)
        assertTrue(DivineInheritanceSystems.summary(w, disciple).contains("Thor"))
    }

    @Test
    fun towerVictoriesAdvanceOnlyTheMatchingDivineDiscipline() {
        val w = world()
        val thor = GodSystems.summon(w, "thor", 20f, 20f)!!
        val odin = GodSystems.summon(w, "odin", 25f, 20f)!!
        val disciple = Creature(405, Sp.HUMAN.id, 21f, 20f, true).also { it.realm = 1 }
        assertTrue(DivineInheritanceSystems.pledge(w, disciple, thor.id))
        val before = disciple.divineDiscipline
        DivineInheritanceSystems.recordTowerVictory(w, disciple, TowerSystems.floor(18)!!, odin)
        assertEquals(before, disciple.divineDiscipline, 0.001f)
        DivineInheritanceSystems.recordTowerVictory(w, disciple, TowerSystems.floor(18)!!, thor)
        assertTrue(disciple.divineDiscipline > before)
    }

    @Test
    fun successorRequiresMasteryAndOnlyOneSuccessorPerGod() {
        val w = world()
        val god = GodSystems.summon(w, "odin", 20f, 20f)!!
        val first = Creature(406, Sp.HUMAN.id, 21f, 20f, true).also {
            it.realm = 6; it.talent = 0.9f; it.towerWins = 30; it.divineFavor = 5f
            it.divineDiscipline = 100f; it.divineDisciplineRank = 3
        }
        val second = Creature(407, Sp.HUMAN.id, 22f, 20f, true).also {
            it.realm = 6; it.talent = 0.9f; it.towerWins = 30; it.divineFavor = 5f
            it.divineDiscipline = 100f; it.divineDisciplineRank = 3
        }
        assertTrue(DivineInheritanceSystems.pledge(w, first, god.id))
        assertTrue(DivineInheritanceSystems.claimSuccessorship(w, first))
        assertTrue(first.divineSuccessor)
        assertTrue(DivineInheritanceSystems.pledge(w, second, god.id))
        assertFalse(DivineInheritanceSystems.claimSuccessorship(w, second))
    }

    @Test
    fun creatureReportShowsDivineDisciplineAndTechniqueProgress() {
        val w = world()
        val god = GodSystems.summon(w, "athena", 20f, 20f)!!
        val disciple = Creature(408, Sp.HUMAN.id, 21f, 20f, true).also { it.realm = 1 }
        assertTrue(DivineInheritanceSystems.pledge(w, disciple, god.id))
        DivineInheritanceSystems.tick(w, 200f)
        val report = Report.creature(w, disciple)
        assertTrue(report.contains("Divine disciple: Athena"))
        assertTrue(report.contains("Discipline rank:"))
    }
}
