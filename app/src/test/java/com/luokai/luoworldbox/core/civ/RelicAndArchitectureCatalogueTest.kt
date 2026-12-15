package com.luokai.luoworldbox.core.civ

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelicAndArchitectureCatalogueTest {
    @Test
    fun expandedRelicsAndSacredBuildingsHaveValidDefinitions() {
        assertTrue(Content.validate().isEmpty())
        listOf(
            "sunbrand", "moonveil_katana", "stormreaver_glaive", "aegis_shield",
            "phoenix_bow", "void_chakram", "crown_of_worlds", "relic_lantern",
            "worldroot_staff", "soul_anchor", "holy_seal"
        ).forEach { assertNotNull("Missing relic: $it", Content.kindById[it]) }

        listOf(
            "sunspire_sanctuary", "reliquary_vault", "worldheart_grove",
            "oathforge", "celestial_gate", "eternal_obelisk"
        ).forEach { assertNotNull("Missing building: $it", Content.buildingById[it]) }
    }

    @Test
    fun everyNewRelicRendersACompleteIcon() {
        val ids = listOf(
            "sunbrand", "moonveil_katana", "stormreaver_glaive", "aegis_shield",
            "phoenix_bow", "void_chakram", "crown_of_worlds", "relic_lantern",
            "worldroot_staff", "soul_anchor", "holy_seal"
        )
        ids.forEach { id ->
            val kind = Content.kindById.getValue(id)
            val code = Items.make(kind.index, Content.matById.getValue(kind.mats.split(',')[0]).index, 6, 0)
            val pixels = ItemGen.icon(code)
            assertEquals("$id icon dimensions", ItemGen.N * ItemGen.N, pixels.size)
            assertTrue("$id icon should contain visible pixels", pixels.any { it != 0 })
        }
    }

    @Test
    fun sacredBuildingsRenderWithTheirDeclaredFootprints() {
        val ids = listOf(
            "sunspire_sanctuary", "reliquary_vault", "worldheart_grove",
            "oathforge", "celestial_gate", "eternal_obelisk"
        )
        ids.forEach { id ->
            val building = Content.buildingById.getValue(id)
            val sprite = BuildingGen.sprite(building, 0, 0xC9A227)
            assertEquals("$id sprite width", building.w * 16, sprite.w)
            assertEquals("$id sprite height", building.h * 16, sprite.h)
            assertEquals("$id pixel count", sprite.w * sprite.h, sprite.px.size)
            assertTrue("$id should render visible pixels", sprite.px.any { it != 0 })
        }
    }
    @Test
    fun placedBuildingVariantsAreDeterministicAndVisuallyDistinct() {
        val building = Content.buildingById.getValue("sunspire_sanctuary")
        val first = BuildingGen.sprite(building, 0, 0xC9A227, 0)
        val repeat = BuildingGen.sprite(building, 0, 0xC9A227, 0)
        assertTrue("same instance seed must produce identical pixels", first.px.contentEquals(repeat.px))

        val variants = (0..127).map { BuildingGen.sprite(building, 0, 0xC9A227, it).px.toList() }.toSet()
        assertTrue("independent facade/roof/window/entry motifs should create broad visual variety", variants.size >= 80)
    }

}
