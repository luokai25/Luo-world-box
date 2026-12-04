package com.luokai.luoworldbox.core.civ

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicroVerseTechnologyTest {
    @Test fun everyFrontierTechnologyHasACompleteAuthoredProfile() {
        assertEquals(21, MicroVerseTechnology.profiles.size)
        assertTrue(MicroVerseTechnology.validate().toString(), MicroVerseTechnology.validate().isEmpty())
        for (profile in MicroVerseTechnology.profiles) {
            assertTrue(Content.techById.containsKey(profile.technologyId))
            assertNotNull(MicroVerseTechnology.profile(profile.technologyId))
            assertTrue(profile.users.isNotBlank())
            assertTrue(profile.applications.isNotBlank())
            assertTrue(profile.limitations.isNotBlank())
            assertTrue(profile.risks.isNotBlank())
        }
    }
    @Test fun frontierLevelsAreAuthoredAndHaveIncreasingResearchCosts() {
        assertEquals(120, Content.techById.getValue("powered_exoskeletons").level)
        assertEquals(1000, Content.techById.getValue("law_sculpting").level)
        assertTrue(Content.techById.getValue("law_sculpting").cost >
            Content.techById.getValue("powered_exoskeletons").cost)
        assertTrue(Content.TECHS.maxOf { it.level } >= 1000)
    }

    @Test fun frontierDisciplinesUseTheExistingResearchEngine() {
        assertEquals(ResearchField.COMPUTATION, KnowledgeSystems.fieldOf("quantum_computing"))
        assertEquals(ResearchField.LIFE_SCIENCE, KnowledgeSystems.fieldOf("stellar_biology"))
        assertEquals(ResearchField.REALITY, KnowledgeSystems.fieldOf("law_sculpting"))
        assertEquals(ResearchField.DIMENSIONAL, KnowledgeSystems.fieldOf("void_mining"))
        assertEquals(ResearchField.TEMPORAL, KnowledgeSystems.fieldOf("chronal_navigation"))
        assertEquals(ResearchField.ENGINEERING, KnowledgeSystems.fieldOf("powered_exoskeletons"))
        assertEquals(ResearchField.SOCIETY, KnowledgeSystems.fieldOf("universal_language"))
        assertTrue(KnowledgeSystems.validateTechGraph().toString(), KnowledgeSystems.validateTechGraph().isEmpty())
    }
}
