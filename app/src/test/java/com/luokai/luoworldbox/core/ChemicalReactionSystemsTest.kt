package com.luokai.luoworldbox.core

import org.junit.Assert.*
import org.junit.Test

class ChemicalReactionSystemsTest {
    @Test fun allDefinedReactionsConserveEveryElement() {
        assertTrue(ChemicalReactionSystems.validateDefinitions().joinToString(), ChemicalReactionSystems.validateDefinitions().isEmpty())
    }

    @Test fun limitingReagentDeterminesReactionExtentAndProducts() {
        val result = ChemicalReactionSystems.run(
            "synthesize_water",
            mapOf("H2" to 10.0, "O2" to 2.0),
            ReactionConditions(temperatureC = 120f)
        )!!
        assertEquals(2.0, result.extent, 1e-9)
        assertEquals(4.0, result.consumed["H2"]!!, 1e-9)
        assertEquals(2.0, result.consumed["O2"]!!, 1e-9)
        assertEquals(4.0, result.produced["H2O"]!!, 1e-9)
        assertEquals(6.0, result.remaining["H2"]!!, 1e-9)
    }

    @Test fun reactionDoesNotRunBelowRequiredTemperature() {
        assertNull(ChemicalReactionSystems.run("limestone_calcination", mapOf("CaCO3" to 1.0)))
    }

    @Test fun missingReagentsAndInvalidInventoryAreRejected() {
        assertNull(ChemicalReactionSystems.run("carbon_combustion", mapOf("C" to 1.0), ReactionConditions(400f)))
        assertNull(ChemicalReactionSystems.run("carbon_combustion", mapOf("C" to -1.0, "O2" to 1.0), ReactionConditions(400f)))
    }

    @Test fun neutralizationProducesSaltAndWater() {
        val result = ChemicalReactionSystems.run(
            "acid_base_neutralization",
            mapOf("HCl" to 3.0, "NaOH" to 2.0)
        )!!
        assertEquals(2.0, result.produced["NaCl"]!!, 1e-9)
        assertEquals(2.0, result.produced["H2O"]!!, 1e-9)
        assertEquals(1.0, result.remaining["HCl"]!!, 1e-9)
    }
}
