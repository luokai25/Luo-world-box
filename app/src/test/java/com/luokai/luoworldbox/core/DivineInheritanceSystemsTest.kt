package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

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
        w.creatures.add(disciple)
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
        w.creatures.add(first)
        w.creatures.add(second)
        assertTrue(DivineInheritanceSystems.pledge(w, first, god.id))
        assertTrue(DivineInheritanceSystems.claimSuccessorship(w, first))
        assertTrue(first.divineSuccessor)
        assertTrue(DivineInheritanceSystems.pledge(w, second, god.id))
        assertFalse(DivineInheritanceSystems.claimSuccessorship(w, second))
    }

    @Test
    fun chosenSuccessorInheritsPatronsGodhoodAndVillageFaithAfterDeath() {
        val w = world()
        val god = GodSystems.summon(w, "thor", 20f, 20f)!!
        val village = Village(1, "Stormhaven", Sp.HUMAN.id, 20f, 20f)
        village.patronDeityId = god.id
        w.villages.add(village)
        val heir = Creature(411, Sp.HUMAN.id, 21f, 20f, true).also {
            it.realm = 6; it.talent = 0.9f; it.towerWins = 30; it.divineFavor = 5f
            it.divineDiscipline = 100f; it.divineDisciplineRank = 3
        }
        w.creatures.add(heir)
        assertTrue(DivineInheritanceSystems.pledge(w, heir, god.id))
        assertTrue(DivineInheritanceSystems.claimSuccessorship(w, heir))
        god.alive = false
        GodSystems.tick(w, 1f)
        assertTrue(heir.divineAscended)
        val inherited = GodSystems.beings(w).firstOrNull { it.alive && it.linkedCreatureId == heir.id }
        assertTrue(inherited != null)
        assertEquals(DivineTier.GOD, inherited!!.tier)
        assertEquals("thor", inherited.archetypeId)
        assertEquals(inherited.id, village.patronDeityId)
        assertEquals(inherited.id, heir.divinePatronId)
    }

    @Test
    fun discipleTrainingStopsWhenPatronDiesOrLeavesTheSanctuary() {
        val w = world()
        val god = GodSystems.summon(w, "odin", 20f, 20f)!!
        val disciple = Creature(409, Sp.HUMAN.id, 21f, 20f, true).also { it.realm = 1 }
        w.creatures.add(disciple)
        assertTrue(DivineInheritanceSystems.pledge(w, disciple, god.id))
        DivineInheritanceSystems.tick(w, 80f)
        val earned = disciple.divineDiscipline
        god.x = 60f
        DivineInheritanceSystems.tick(w, 80f)
        assertEquals(earned, disciple.divineDiscipline, 0.001f)
        god.alive = false
        god.x = disciple.x
        DivineInheritanceSystems.tick(w, 80f)
        assertEquals(earned, disciple.divineDiscipline, 0.001f)
    }

    @Test
    fun divineInheritanceProgressSurvivesCreatureSaveSerialization() {
        val creature = Creature(410, Sp.HUMAN.id, 12f, 12f, true).also {
            it.divinePatronId = 7
            it.divinePatronArchetype = "thor"
            it.divineDiscipline = 48.5f
            it.divineDisciplineRank = 2
            it.divineTechniques = (1L shl 3) or (1L shl 4)
            it.divineSuccessor = true
        }
        val bytes = ByteArrayOutputStream().also { buffer ->
            ObjectOutputStream(buffer).use { it.writeObject(creature) }
        }.toByteArray()
        val restored = ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() as Creature }
        assertEquals(creature.divinePatronId, restored.divinePatronId)
        assertEquals(creature.divinePatronArchetype, restored.divinePatronArchetype)
        assertEquals(creature.divineDiscipline, restored.divineDiscipline, 0.001f)
        assertEquals(creature.divineDisciplineRank, restored.divineDisciplineRank)
        assertEquals(creature.divineTechniques, restored.divineTechniques)
        assertTrue(restored.divineSuccessor)
    }

    @Test
    fun creatureReportShowsDivineDisciplineAndTechniqueProgress() {
        val w = world()
        val god = GodSystems.summon(w, "athena", 20f, 20f)!!
        val disciple = Creature(408, Sp.HUMAN.id, 21f, 20f, true).also { it.realm = 1 }
        w.creatures.add(disciple)
        assertTrue(DivineInheritanceSystems.pledge(w, disciple, god.id))
        DivineInheritanceSystems.tick(w, 200f)
        val report = Report.creature(w, disciple)
        assertTrue(report.contains("Divine disciple: Athena"))
        assertTrue(report.contains("Discipline rank:"))
    }
}
