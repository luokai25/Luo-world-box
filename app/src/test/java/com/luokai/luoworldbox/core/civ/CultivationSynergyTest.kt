package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Creature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CultivationSynergyTest {
    private fun creature() = Creature(1, 0, 0f, 0f, true)

    @Test
    fun synergiesRequireEveryTechniqueAndStayBounded() {
        val c = creature()
        val sword = TechniqueSystems.ALL.first { it.id == "sword_intent" }
        val body = TechniqueSystems.ALL.first { it.id == "iron_body" }
        assertTrue(TechniqueSystems.synergies(c).isEmpty())
        TechniqueSystems.learn(c, sword)
        assertTrue(TechniqueSystems.synergies(c).isEmpty())
        TechniqueSystems.learn(c, body)
        assertTrue(TechniqueSystems.synergies(c).any { it.id == "sword_body" })

        for (technique in TechniqueSystems.ALL) TechniqueSystems.learn(c, technique)
        assertTrue(TechniqueSystems.qiMultiplier(c) in 1f..1.38f)
        assertTrue(TechniqueSystems.tribulationMultiplier(c) in 0.58f..1f)
        assertTrue(TechniqueSystems.spellPowerMultiplier(c) in 1f..1.36f)
        assertTrue(TechniqueSystems.manaCostMultiplier(c) in 0.70f..1f)
        assertTrue(TechniqueSystems.attackMultiplier(c) in 1f..1.25f)
        assertTrue(TechniqueSystems.defenseMultiplier(c) in 1f..1.32f)
    }

    @Test
    fun everyNewTechniqueHasResearchAndRealmGates() {
        val ids = setOf("flame_meridian", "tidal_heart", "thunder_pulse", "verdant_vitality",
            "phantom_step", "soul_refinement", "formation_mastery", "cosmic_cycle")
        val added = TechniqueSystems.ALL.filter { it.id in ids }
        assertEquals(ids.size, added.size)
        assertTrue(added.all { it.minRealm >= 2 && Content.techById.containsKey(it.requiredTech) })
        assertTrue(added.all { it.description.isNotBlank() && it.path.isNotBlank() })
    }
}
