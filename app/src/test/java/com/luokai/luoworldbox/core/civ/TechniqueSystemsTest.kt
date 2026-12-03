package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Creature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TechniqueSystemsTest {
    private fun creature() = Creature(1, 0, 0f, 0f, true)

    @Test
    fun techniqueCatalogueHasStableValidResearchGates() {
        assertEquals(23, TechniqueSystems.ALL.size)
        assertEquals(TechniqueSystems.ALL.indices.toList(), TechniqueSystems.ALL.map { it.index })
        assertTrue(TechniqueSystems.ALL.all { Content.techById.containsKey(it.requiredTech) })
        val reader = TechniqueSystems.ALL.last()
        assertEquals("heavenly_trial_reader", reader.id)
        assertEquals(3, reader.minRealm)
        assertEquals("heavenly_tribulation", reader.requiredTech)
    }

    @Test
    fun techniqueBitsAreSeparateFromSpellOwnership() {
        val c = creature()
        c.spells = 1L shl Content.SPELLS.first().index
        assertTrue(TechniqueSystems.learn(c, TechniqueSystems.ALL[0]))
        assertTrue(TechniqueSystems.has(c, TechniqueSystems.ALL[0]))
        assertFalse(TechniqueSystems.learn(c, TechniqueSystems.ALL[0]))
        assertTrue(c.knowsSpell(Content.SPELLS.first()))
        assertEquals(1, TechniqueSystems.count(c))
    }

    @Test
    fun techniqueBitmaskSupportsBit63AndRejectsOverflow() {
        val c = creature()
        val lastBit = CultivationTechnique(63, "test_63", "Test 63", "Test", "", "qi_cultivation", 0)
        val overflow = CultivationTechnique(64, "test_64", "Test 64", "Test", "", "qi_cultivation", 0)
        assertTrue(TechniqueSystems.learn(c, lastBit))
        assertTrue(TechniqueSystems.has(c, lastBit))
        assertFalse(TechniqueSystems.learn(c, overflow))
        assertFalse(TechniqueSystems.has(c, overflow))
    }

    @Test
    fun learningRequiresResearchRealmAndBothSkillGates() {
        val technique = TechniqueSystems.ALL.first { it.id == "elemental_heart" }
        assertFalse(TechniqueSystems.canLearn(technique, 2, 60f, 25f, false))
        assertFalse(TechniqueSystems.canLearn(technique, 1, 60f, 25f, true))
        assertFalse(TechniqueSystems.canLearn(technique, 2, 59f, 25f, true))
        assertFalse(TechniqueSystems.canLearn(technique, 2, 60f, 24f, true))
        assertTrue(TechniqueSystems.canLearn(technique, 2, 60f, 25f, true))
    }

    @Test
    fun learnedTechniquesProduceBoundedPassiveBonuses() {
        val c = creature()
        assertEquals(1f, TechniqueSystems.qiMultiplier(c), 0.0001f)
        assertEquals(1f, TechniqueSystems.tribulationMultiplier(c), 0.0001f)
        assertEquals(1f, TechniqueSystems.spellPowerMultiplier(c), 0.0001f)
        assertEquals(1f, TechniqueSystems.manaCostMultiplier(c), 0.0001f)
        assertEquals(1f, TechniqueSystems.attackMultiplier(c), 0.0001f)
        assertEquals(1f, TechniqueSystems.defenseMultiplier(c), 0.0001f)

        for (technique in TechniqueSystems.ALL) TechniqueSystems.learn(c, technique)
        assertEquals(1.38f, TechniqueSystems.qiMultiplier(c), 0.0001f)
        assertEquals(0.58f, TechniqueSystems.tribulationMultiplier(c), 0.0001f)
        assertEquals(1.36f, TechniqueSystems.spellPowerMultiplier(c), 0.0001f)
        assertEquals(0.70f, TechniqueSystems.manaCostMultiplier(c), 0.0001f)
        assertEquals(1.25f, TechniqueSystems.attackMultiplier(c), 0.0001f)
        assertEquals(1.32f, TechniqueSystems.defenseMultiplier(c), 0.0001f)
    }

    @Test
    fun mastersCanTeachOnlyArtsTheyKnowToQualifiedDisciples() {
        val master = creature()
        val disciple = creature()
        val technique = TechniqueSystems.ALL.first { it.id == "elemental_heart" }
        disciple.realm = 2
        disciple.skill[SkillTracks.DAO_INSIGHT] = 60f
        disciple.skill[SkillTracks.ARCANE_CONTROL] = 25f

        assertFalse(TechniqueSystems.canTeach(master, disciple, technique, true))
        TechniqueSystems.learn(master, technique)
        assertTrue(TechniqueSystems.canTeach(master, disciple, technique, true))
        assertFalse(TechniqueSystems.canTeach(master, disciple, technique, false))

        disciple.realm = 1
        assertFalse(TechniqueSystems.canTeach(master, disciple, technique, true))
        disciple.realm = 2
        disciple.skill[SkillTracks.DAO_INSIGHT] = 59f
        assertFalse(TechniqueSystems.canTeach(master, disciple, technique, true))
    }

    @Test
    fun eightPathSynergiesActivateOnlyWhenBothArtsAreKnown() {
        assertEquals(8, TechniqueSystems.SYNERGIES.size)
        val c = creature()
        assertTrue(TechniqueSystems.synergies(c).isEmpty())
        val required = setOf("rooted_foundation", "flowing_meridians", "elemental_heart", "formation_heart")
        for (technique in TechniqueSystems.ALL.filter { it.id in required }) TechniqueSystems.learn(c, technique)
        assertEquals(setOf("meridian_harmony", "formation_resonance"),
            TechniqueSystems.synergies(c).map { it.id }.toSet())
    }

    @Test
    fun teachingAndDiscoveryChancesAreBounded() {
        assertTrue(TechniqueSystems.teachingChance(300f, 100f) in 0f..0.14f)
        assertTrue(TechniqueSystems.discoveryChance(300f, 1f, 100f) in 0f..0.02f)
        assertTrue(TechniqueSystems.teachingChance(300f, 100f) > TechniqueSystems.teachingChance(0f, 0f))
        assertTrue(TechniqueSystems.discoveryChance(300f, 1f, 100f) > TechniqueSystems.discoveryChance(0f, 0f, 0f))
    }
}
