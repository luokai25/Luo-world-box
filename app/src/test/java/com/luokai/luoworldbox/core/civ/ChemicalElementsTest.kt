package com.luokai.luoworldbox.core.civ

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChemicalElementsTest {
    @Test fun catalogueContainsAll118ElementsInAtomicNumberOrder() {
        assertEquals(118, ChemicalElements.all.size)
        assertEquals((1..118).toList(), ChemicalElements.all.map { it.atomicNumber })
        assertTrue(ChemicalElements.validate().joinToString(), ChemicalElements.validate().isEmpty())
    }

    @Test fun importantElementLookupsAreStable() {
        assertEquals("H", ChemicalElements.byAtomicNumber(1)?.symbol)
        assertEquals("O", ChemicalElements.byAtomicNumber(8)?.symbol)
        assertEquals("Fe", ChemicalElements.byAtomicNumber(26)?.symbol)
        assertEquals("Og", ChemicalElements.byAtomicNumber(118)?.symbol)
        assertEquals("Gold", ChemicalElements.bySymbol("Au")?.name)
        assertNull(ChemicalElements.bySymbol("Xx"))
        assertNull(ChemicalElements.byAtomicNumber(0))
    }

    @Test fun rareAndSyntheticElementsAreNotMisrepresentedAsCommonNaturalDeposits() {
        assertEquals("trace_natural", ChemicalElements.bySymbol("Tc")?.occurrence)
        assertEquals("trace_natural", ChemicalElements.bySymbol("Np")?.occurrence)
        assertEquals("synthetic", ChemicalElements.bySymbol("Og")?.occurrence)
        assertEquals("unknown", ChemicalElements.bySymbol("Og")?.standardPhase)
        assertNotNull(ChemicalElements.bySymbol("Hg"))
    }
}
