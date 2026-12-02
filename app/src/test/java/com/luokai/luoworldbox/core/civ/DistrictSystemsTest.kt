package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Building
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DistrictSystemsTest {
    private fun building(id: String, x: Int, y: Int): Building =
        Building(Content.buildingById.getValue(id).index, x, y)

    @Test
    fun knowledgeInstitutionsCreateResearchAndInsightLinks() {
        val effects = FloatArray(12)
        DistrictSystems.apply(listOf(building("library", 0, 0), building("university", 3, 0)), effects)
        assertEquals(0.45f, effects[FX_SCI], 0.0001f)
        assertEquals(0.20f, effects[FX_INSIGHT], 0.0001f)
    }

    @Test
    fun magicAndCultivationInstitutionsCreateSpiritConvergence() {
        val effects = FloatArray(12)
        DistrictSystems.apply(listOf(building("mage_tower", 0, 0), building("qi_pavilion", 2, 1)), effects)
        assertEquals(0.45f, effects[FX_QI], 0.0001f)
        assertEquals(0.45f, effects[FX_MANA], 0.0001f)
    }

    @Test
    fun diagonalAndDistantBuildingsDoNotCreateDistricts() {
        val diagonal = FloatArray(12)
        DistrictSystems.apply(listOf(building("library", 0, 0), building("university", 3, 2)), diagonal)
        assertTrue(diagonal.all { it == 0f })
        val distant = FloatArray(12)
        DistrictSystems.apply(listOf(building("library", 0, 0), building("university", 4, 0)), distant)
        assertTrue(distant.all { it == 0f })
    }

    @Test
    fun industryAndTradeCreateGuildQuarter() {
        val effects = FloatArray(12)
        DistrictSystems.apply(listOf(building("master_foundry", 0, 0), building("caravanserai", 3, 0)), effects)
        assertEquals(0.35f, effects[FX_TRADE], 0.0001f)
        assertEquals(0.35f, effects[FX_CRAFT], 0.0001f)
    }

    @Test
    fun districtBonusesAreCappedInLargeSettlements() {
        val libraries = (0 until 20).map { building("library", it * 3, 0) }
        val effects = FloatArray(12)
        DistrictSystems.apply(libraries, effects)
        assertEquals(6f, effects[FX_SCI], 0.0001f)
        assertEquals(3f, effects[FX_INSIGHT], 0.0001f)
    }

    @Test
    fun placementScoringPrefersCompatibleInstitutions() {
        val existing = listOf(building("library", 0, 0))
        val library = Content.buildingById.getValue("library")
        assertTrue(DistrictSystems.placementScore(library, 3, 0, existing) > 0f)
        assertEquals(0f, DistrictSystems.placementScore(library, 4, 0, existing), 0.0001f)
    }

    @Test
    fun unsupportedBuildingCategoriesDoNotCreateLinks() {
        val effects = FloatArray(12)
        DistrictSystems.apply(listOf(building("cottage", 0, 0), building("library", 2, 0)), effects)
        assertTrue(effects.all { it == 0f })
    }

    @Test
    fun overlappingFootprintsDoNotCreateDistrictLinks() {
        val effects = FloatArray(12)
        DistrictSystems.apply(listOf(building("library", 0, 0), building("university", 1, 0)), effects)
        assertTrue(effects.all { it == 0f })
    }

    @Test
    fun districtBonusesAccumulateOnTopOfExistingBuildingEffects() {
        val effects = FloatArray(12)
        effects[FX_SCI] = 1f
        DistrictSystems.apply(listOf(building("library", 0, 0), building("university", 3, 0)), effects)
        assertEquals(1.45f, effects[FX_SCI], 0.0001f)
    }

    @Test
    fun elevenSlotEffectArraysRemainSupported() {
        val effects = FloatArray(11)
        DistrictSystems.apply(listOf(building("library", 0, 0), building("university", 3, 0)), effects)
        assertEquals(0.45f, effects[FX_SCI], 0.0001f)
    }

    @Test
    fun districtMultipliersAreNeutralWithoutLinksAndBoundedWithLargeNetworks() {
        assertEquals(1f, DistrictSystems.researchMultiplier(0f), 0.0001f)
        assertEquals(1f, DistrictSystems.cultivationMultiplier(0f, 0f), 0.0001f)
        assertEquals(1f, DistrictSystems.spellPowerMultiplier(0f, 0f), 0.0001f)
        assertEquals(1f, DistrictSystems.manaCostMultiplier(0f), 0.0001f)
        assertEquals(1.25f, DistrictSystems.researchMultiplier(100f), 0.0001f)
        assertEquals(1.28f, DistrictSystems.cultivationMultiplier(100f, 100f), 0.0001f)
        assertEquals(1.35f, DistrictSystems.spellPowerMultiplier(100f, 100f), 0.0001f)
        assertEquals(0.85f, DistrictSystems.manaCostMultiplier(100f), 0.0001f)
        assertEquals(0.15f, DistrictSystems.insightTrainingBonus(100f), 0.0001f)
    }

    @Test
    fun atlasSummaryNamesActiveDistrictFamilies() {
        val links = DistrictSystems.describe(listOf(building("library", 0, 0), building("university", 3, 0)))
        assertEquals(listOf("Knowledge campus: 1 link"), links)
    }
}
