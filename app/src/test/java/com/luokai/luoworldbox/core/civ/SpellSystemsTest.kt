package com.luokai.luoworldbox.core.civ

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpellSystemsTest {
    @Test
    fun advancedSpellCatalogueFitsCreatureOwnershipBitmask() {
        assertEquals(60, Content.SPELLS.size)
        assertTrue(Content.SPELLS.all { it.index in 0..63 })
        assertTrue(Content.spellById.containsKey("firestorm"))
        assertTrue(Content.spellById.containsKey("tidal_prison"))
        assertTrue(Content.spellById.containsKey("astral_convergence"))
        assertTrue(Content.validate().isEmpty())
    }

    @Test
    fun everySpellKindHasAnImplementationAndCombatRouting() {
        assertTrue(Content.SPELLS.all { SpellSystems.isSupported(it.kind) })
        assertTrue(SpellSystems.isCombatKind("ignite"))
        assertTrue(SpellSystems.isCombatKind("aoe"))
        assertFalse(SpellSystems.isCombatKind("heal"))
        assertTrue(SpellSystems.isSupported("ignite"))
        assertFalse(SpellSystems.isSupported("unknown"))
    }
}
