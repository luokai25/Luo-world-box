package com.luokai.luoworldbox.core.civ

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TribulationSystemsTest {
    @Test
    fun everyElementHasOneDistinctNamedTrial() {
        assertEquals(Content.ELEMENTS.size, TribulationSystems.ALL.size)
        assertEquals(Content.ELEMENTS.indices.toList(), TribulationSystems.ALL.map { it.element })
        assertEquals(TribulationSystems.ALL.size, TribulationSystems.ALL.map { it.name }.toSet().size)
        assertTrue(TribulationSystems.ALL.all { it.name.isNotBlank() && it.description.isNotBlank() })
        assertTrue(TribulationSystems.validate().isEmpty())
    }

    @Test
    fun invalidAffinityUsesTheSafeThunderTrial() {
        assertEquals("Thunder Trial", TribulationSystems.forElement(-1).name)
        assertEquals("Thunder Trial", TribulationSystems.forElement(99).name)
    }

    @Test
    fun observatoryProtectionIsExactAndDoesNotStack() {
        val trial = TribulationSystems.forElement(4)
        assertEquals(trial.damageMultiplier, TribulationSystems.damageMultiplier(trial, false), 0.0001f)
        assertEquals(trial.damageMultiplier * 0.88f, TribulationSystems.damageMultiplier(trial, true), 0.0001f)
    }

    @Test
    fun abyssalManaDrainPersistsAcrossImpactsWhileOtherTrialsRestoreMana() {
        val abyssal = TribulationSystems.forElement(7)
        assertEquals(92f, TribulationSystems.manaAfterImpact(100f, 100f, abyssal), 0.0001f)
        assertEquals(84f, TribulationSystems.manaAfterImpact(92f, 100f, abyssal), 0.0001f)
        assertEquals(0f, TribulationSystems.manaAfterImpact(4f, 100f, abyssal), 0.0001f)
        assertEquals(100f, TribulationSystems.manaAfterImpact(40f, 100f, TribulationSystems.forElement(0)), 0.0001f)
    }

    @Test
    fun trialSideEffectsStayInsideSimulationBounds() {
        assertTrue(TribulationSystems.ALL.all {
            it.damageMultiplier in 0.5f..1.5f &&
                it.burnSeconds in 0f..8f && it.freezeSeconds in 0f..8f &&
                it.qiDrainFraction in 0f..0.3f && it.manaDrainFraction in 0f..0.3f &&
                it.recoveryFraction in 0f..0.05f
        })
        assertFalse(TribulationSystems.ALL.all { it == TribulationSystems.ALL.first() })
    }
}
