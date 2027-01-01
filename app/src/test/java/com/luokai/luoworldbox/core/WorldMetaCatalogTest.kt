package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldMetaCatalogTest {
    @Test
    fun catalogUnifiesCoreAndLuoEntitiesWithoutIdCollisions() {
        val world = World(64, 64, 719L)
        val kingdom = Kingdom(1, "Aster Crown", Sp.HUMAN.id, 0xFF4A83B8.toInt(), 1).apply {
            pop = 42
            villages = 1
        }
        world.kingdoms.add(kingdom)
        val settlement = Village(1, "Asterhold", Sp.HUMAN.id, 18f, 21f).apply {
            kingdomId = kingdom.id
            pop = 42
            houses.add(18 * world.w + 21)
        }
        world.villages.add(settlement)
        world.sects.add(Sect(1, "Jade Meridian Sect", settlement.id, 2, 3).apply {
            members = 12
            masterName = "The First Sage"
        })
        world.islands.add(SkyIsland(1, 30f, 12f, 6f, 14f, 24, 6, 36, 18))
        world.divineEntities = arrayListOf(
            DivineBeing(1, "odin", "Odin", "Wisdom and fate", DivineTier.GOD, 30f, 12f)
        )
        DimensionalSystems.create(world, 12f, 14f, 2f)
        DimensionalSystems.spawnLifeForm(world, 12f, 14f, 2f, 3f, "Axiom Grazer")
        val founder = Creature(77, Sp.HUMAN.id, 18f, 21f, true)
        founder.name = "Aster Founder"
        world.creatures.add(founder)
        MetaSystems.onSpawn(world, founder)
        IdentitySystems.onSpawn(world, founder)
        SubspeciesSystems.onSpawn(world, founder)

        val records = WorldMetaCatalog.snapshot(world)
        val kingdomKey = WorldMetaKey(WorldMetaKind.KINGDOM, 1)
        val settlementKey = WorldMetaKey(WorldMetaKind.SETTLEMENT, 1)

        assertNotEquals(kingdomKey, settlementKey)
        assertNotNull(records.firstOrNull { it.key == kingdomKey })
        assertNotNull(records.firstOrNull { it.key == settlementKey })
        assertTrue(records.any { it.key.kind == WorldMetaKind.KINGDOM && it.worldX == 18f && it.worldY == 21f })
        assertTrue(records.any { it.key.kind == WorldMetaKind.FAMILY && it.worldX == 18f && it.worldY == 21f })
        assertTrue(records.any { it.key.kind == WorldMetaKind.CULTURE && it.worldX == 18f && it.worldY == 21f })
        assertTrue(records.any { it.key.kind == WorldMetaKind.SUBSPECIES && it.worldX == 18f && it.worldY == 21f })
        assertTrue(records.any { it.key.kind == WorldMetaKind.SECT && it.name == "Jade Meridian Sect" })
        assertTrue(records.any { it.key.kind == WorldMetaKind.FAMILY })
        assertTrue(records.any { it.key.kind == WorldMetaKind.CULTURE })
        assertTrue(records.any { it.key.kind == WorldMetaKind.LANGUAGE })
        assertTrue(records.any { it.key.kind == WorldMetaKind.SUBSPECIES })
        assertTrue(records.any { it.key.kind == WorldMetaKind.SKY_ISLAND && it.worldX == 30f })
        assertTrue(records.any { it.key.kind == WorldMetaKind.DIVINE_BEING && it.name == "Odin" })
        assertTrue(records.any { it.key.kind == WorldMetaKind.DIMENSIONAL_STRUCTURE && it.name == "Tesseract Anchor #1" })
        assertTrue(records.any { it.key.kind == WorldMetaKind.DIMENSIONAL_LIFEFORM && it.name == "Axiom Grazer" })
        assertEquals(records.size, records.distinctBy { it.key }.size)
    }

    @Test
    fun catalogOrderIsStableAcrossRepeatedSnapshots() {
        val world = World(32, 32, 81L)
        world.kingdoms.add(Kingdom(2, "West", Sp.HUMAN.id, 0xFF447799.toInt(), 1))
        world.kingdoms.add(Kingdom(1, "East", Sp.HUMAN.id, 0xFF779944.toInt(), 1))

        val first = WorldMetaCatalog.snapshot(world).map { it.key }
        val second = WorldMetaCatalog.snapshot(world).map { it.key }
        assertEquals(first, second)
        assertEquals(listOf(1, 2), first.filter { it.kind == WorldMetaKind.KINGDOM }.map { it.id })
    }
}
