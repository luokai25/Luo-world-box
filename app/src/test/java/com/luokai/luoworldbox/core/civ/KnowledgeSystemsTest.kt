package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Building
import com.luokai.luoworldbox.core.Creature
import com.luokai.luoworldbox.core.Job
import com.luokai.luoworldbox.core.Village
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeSystemsTest {
    private fun village() = Village(1, "Test", 0, 10f, 10f)
    private fun creature() = Creature(1, 0, 10f, 10f, true)

    @Test
    fun insightIsARealBuildingEffect() {
        assertEquals(12, Content.buildingById.getValue("university").fxv.size)
        assertEquals(1f, Content.buildingById.getValue("library").effect('i'), 0.0001f)
        assertEquals(2f, Content.buildingById.getValue("university").effect('i'), 0.0001f)
        assertEquals(4f, Content.buildingById.getValue("cosmic_archive").effect('i'), 0.0001f)
    }

    @Test
    fun knowledgeBranchesAndTheirNewInstitutionsAreConnected() {
        val ids = listOf(
            "natural_history", "field_botany", "arcane_scholarship", "spirit_linguistics",
            "ley_line_cartography", "dimensional_cartography", "cosmic_archives", "universal_synthesis"
        )
        for (id in ids) assertTrue("missing technology $id", Content.techById.containsKey(id))
        val buildings = listOf(
            "natural_history_museum", "botanical_conservatory", "arcane_scholarium",
            "spirit_archive", "ley_observatory", "dimensional_atlas", "cosmic_archive",
            "universal_synthesis_lab"
        )
        for (id in buildings) {
            val building = Content.buildingById[id]
            assertTrue("missing building $id", building != null)
            assertTrue("building $id needs insight", building!!.effect('i') > 0f)
            assertTrue("building $id has missing tech", Content.techById.containsKey(building.tech))
        }
        assertTrue(Content.TECHS.size >= 195)
        assertTrue(Content.validate().isEmpty())
        assertTrue(KnowledgeSystems.validateTechGraph().isEmpty())
        val frontierBuildings = listOf("quantum_cognition_lab", "axiom_observatory", "reality_foundry",
            "dimensional_foundry", "world_seed_vault", "stellar_biogenesis_lab", "causality_observatory",
            "possibility_engine_plant")
        for (id in frontierBuildings) assertTrue("missing frontier building $id", Content.buildingById.containsKey(id))
        val frontierMaterials = listOf("axiom_glass", "voidsilver", "chronal_crystal", "stellar_bone", "lifeweave")
        for (id in frontierMaterials) assertTrue("missing frontier material $id", Content.matById.containsKey(id))
        val frontierItems = listOf("powered_exoskeleton", "axiom_compass", "chronal_lens", "void_harvester",
            "starforge_hammer", "soul_archive", "worldseed_vial", "possibility_console")
        for (id in frontierItems) assertTrue("missing frontier equipment $id", Content.kindById.containsKey(id))
    }

    @Test
    fun disciplinesReflectTheirActualResearchFields() {
        assertEquals(ResearchField.DAO, KnowledgeSystems.fieldOf("qi_cultivation"))
        assertEquals(ResearchField.ARCANE, KnowledgeSystems.fieldOf("arcane_scholarship"))
        assertEquals(ResearchField.ECOLOGY, KnowledgeSystems.fieldOf("natural_history"))
        assertEquals(ResearchField.COSMIC, KnowledgeSystems.fieldOf("star_magic"))
        assertEquals(ResearchField.MILITARY, KnowledgeSystems.fieldOf("siegecraft"))
        assertEquals(ResearchField.SOCIETY, KnowledgeSystems.fieldOf("language"))
    }

    @Test
    fun researchFieldPriorityFollowsCivilizationPersonality() {
        val v = village()
        v.warlike = 1f
        v.atWar = true
        assertTrue(KnowledgeSystems.priorityWeight(v, "siegecraft") >
            KnowledgeSystems.priorityWeight(v, "natural_history"))

        v.warlike = 0f
        v.atWar = false
        v.spiritual = 1f
        assertTrue(KnowledgeSystems.priorityWeight(v, "qi_cultivation") >
            KnowledgeSystems.priorityWeight(v, "siegecraft"))

        v.spiritual = 0f
        v.scholarly = 1f
        assertTrue(KnowledgeSystems.priorityWeight(v, "arcane_scholarship") >
            KnowledgeSystems.priorityWeight(v, "siegecraft"))
    }

    @Test
    fun specialistInstitutionsIncreaseOnlyTheirRelevantResearchAffinity() {
        val v = village()
        v.buildings.add(Building(Content.buildingById.getValue("arcane_scholarium").index, 0, 0))
        val arcane = KnowledgeSystems.buildingAffinity(v, "arcane_scholarship")
        val dao = KnowledgeSystems.buildingAffinity(v, "qi_cultivation")
        assertTrue(arcane > dao)
        assertTrue(arcane <= 1.35f)
        assertEquals(1f, dao, 0.0001f)
    }

    @Test
    fun scholarResearchBonusIsUsefulButBounded() {
        val v = village()
        val c = creature()
        assertEquals(1f, KnowledgeSystems.scholarOutputMultiplier(v, c, "arcane_scholarship"), 0.0001f)
        c.skill[Job.SCHOLAR] = 300f
        c.skill[SkillTracks.ARCANE_CONTROL] = 300f
        v.effects[FX_INSIGHT] = 10f
        v.buildings.add(Building(Content.buildingById.getValue("arcane_scholarium").index, 0, 0))
        val multiplier = KnowledgeSystems.scholarOutputMultiplier(v, c, "arcane_scholarship")
        assertTrue(multiplier > 1f)
        assertTrue(multiplier <= 1.65f)
    }

    @Test
    fun specialistInstitutionsImprovePassiveResearchWithoutUnboundedStacking() {
        val v = village()
        assertEquals(1f, KnowledgeSystems.institutionalResearchMultiplier(v), 0.0001f)
        v.buildings.add(Building(Content.buildingById.getValue("library").index, 0, 0))
        v.buildings.add(Building(Content.buildingById.getValue("university").index, 3, 0))
        assertTrue(KnowledgeSystems.institutionalResearchMultiplier(v) > 1f)
        assertTrue(KnowledgeSystems.institutionalResearchMultiplier(v) <= 1.18f)
    }

    @Test
    fun scholarsDevelopTheDisciplineTheyActuallyStudy() {
        val c = creature()
        val v = village()
        KnowledgeSystems.study(c, v, "arcane_scholarship")
        assertTrue(c.skill[SkillTracks.ARCANE_CONTROL] > 0f)
        assertEquals(0f, c.skill[SkillTracks.DAO_INSIGHT], 0.0001f)

        KnowledgeSystems.study(c, v, "qi_cultivation")
        assertTrue(c.skill[SkillTracks.DAO_INSIGHT] > 0f)
        assertTrue(c.skill[SkillTracks.ARCANE_CONTROL] > 0f)
    }
}
