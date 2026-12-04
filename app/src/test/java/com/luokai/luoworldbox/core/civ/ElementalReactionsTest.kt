package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElementalReactionsTest {
    @Test
    fun reactionTableIsDirectionalAndCompleteForItsDeclaredPairs() {
        assertEquals(10, ElementalReactions.ALL.size)
        assertEquals("Conductive Surge", ElementalReactions.resolve(4, 1)?.name)
        assertNull(ElementalReactions.resolve(1, 4))
        assertNull(ElementalReactions.resolve(-1, 4))
        assertNull(ElementalReactions.resolve(4, 9))
    }

    @Test
    fun reactionsCarryTheirIntendedStatusAndUtilityEffects() {
        val steam = ElementalReactions.resolve(1, 0)!!
        assertTrue(steam.extinguish)
        assertEquals(1.12f, steam.damageMultiplier, 0.0001f)

        val frost = ElementalReactions.resolve(5, 1)!!
        assertEquals(2.2f, frost.freezeSeconds, 0.0001f)

        val dawn = ElementalReactions.resolve(6, 7)!!
        assertTrue(dawn.casterHealRatio > 0f)
    }

    @Test
    fun terrainAffinityIsBoundedAndElementSpecific() {
        assertTrue(ElementalReactions.terrainMultiplier(0, Tile.FOREST) > 1f)
        assertTrue(ElementalReactions.terrainMultiplier(0, Tile.DEEP) < 1f)
        assertTrue(ElementalReactions.terrainMultiplier(4, Tile.SHALLOW) > 1f)
        assertEquals(1f, ElementalReactions.terrainMultiplier(-1, Tile.GRASS), 0.0001f)

        for (element in 0..8) for (tile in 0..Tile.CRYSTAL) {
            val value = ElementalReactions.terrainMultiplier(element, tile)
            assertTrue("terrain multiplier out of bounds: $value", value in 0.80f..1.18f)
        }
    }

    @Test
    fun reactionDurationsExtendWithoutRunaway() {
        assertEquals(6f, ElementalReactions.extendBurn(4f, 2f), 0.0001f)
        assertEquals(12f, ElementalReactions.extendBurn(11f, 2f), 0.0001f)
        assertEquals(4f, ElementalReactions.extendBurn(4f, 0f), 0.0001f)
        assertEquals(2.2f, ElementalReactions.extendFreeze(1.5f, 2.2f), 0.0001f)
    }

    @Test
    fun reactionAndTerrainCompendiaAreReadable() {
        assertEquals(10, ElementalReactions.describe().size)
        assertEquals(9, ElementalReactions.terrainNotes().size)
        assertFalse(ElementalReactions.describe().any { it.isBlank() })
    }
}
