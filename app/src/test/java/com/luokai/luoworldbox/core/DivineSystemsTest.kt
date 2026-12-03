package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.Powers
import com.luokai.luoworldbox.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DivineSystemsTest {
    @Test
    fun everyDivinePowerHasUniqueDesignedCatalogEntry() {
        val catalogIds = DivineSystems.ALL.map { it.id }
        val buttonIds = Powers.ALL.filter { it.tab == Tab.DIVINE }.map { it.id }
        val cultivationIds = Powers.ALL.filter { it.tab == Tab.CIVIL }.map { it.id }
        assertEquals(catalogIds.size, catalogIds.distinct().size)
        assertEquals(catalogIds.toSet(), buttonIds.toSet())
        assertTrue("Tower belongs in the cultivation/worldcraft category", "tower_99" in cultivationIds)
        assertEquals(25, catalogIds.size)
        assertTrue(DivineSystems.schools().size >= 8)
        for (skill in DivineSystems.ALL) {
            assertTrue(skill.rank in 1..3)
            assertTrue(skill.description.isNotBlank())
            assertNotNull(DivineSystems.get(skill.id))
        }
    }

    @Test
    fun pantheonSummonsMythicGodsAndSimulatesTheirPresence() {
        val world = World(96, 96, 201L)
        world.tiles.fill(Tile.GRASS.toByte())
        assertEquals(8, GodSystems.awakenPantheon(world, 48f, 48f))
        assertTrue(GodSystems.beings(world).any { it.name == "Odin" })
        assertTrue(GodSystems.beings(world).any { it.name == "Thor" })
        repeat(10) { GodSystems.tick(world, 8f) }
        assertTrue(GodSystems.beings(world).all { it.hp > 0f && it.energy >= 0f })
    }

    @Test
    fun promisingMortalsCanBecomeNearDemigodsAndThenDemigods() {
        val world = World(64, 64, 202L)
        world.tiles.fill(Tile.GRASS.toByte())
        val mortal = world.spawn(Sp.HUMAN, 32f, 32f)!!
        mortal.name = "Astra"
        mortal.realm = 2
        mortal.talent = 0.5f
        assertEquals(1, GodSystems.ascendNearby(world, 32f, 32f, 3, DivineTier.NEAR_DEMIGOD))
        assertEquals(DivineTier.NEAR_DEMIGOD, GodSystems.beings(world).single().tier)
        assertEquals(1, GodSystems.ascendNearby(world, 32f, 32f, 3, DivineTier.DEMIGOD))
        assertEquals(DivineTier.DEMIGOD, GodSystems.beings(world).single().tier)
    }

    @Test
    fun divineCouncilGathersTheLivingPantheon() {
        val world = World(96, 96, 203L)
        world.tiles.fill(Tile.GRASS.toByte())
        GodSystems.summon(world, "odin", 12f, 12f)
        GodSystems.summon(world, "thor", 80f, 80f)
        assertEquals(2, GodSystems.council(world, 48f, 48f))
        assertTrue(GodSystems.beings(world).all { kotlin.math.hypot(it.x - 48f, it.y - 48f) < 30f })
    }

    @Test
    fun godsGainWorshipFromSettlementsAndMortalAscendantsRecordLineage() {
        val world = World(64, 64, 204L)
        world.tiles.fill(Tile.GRASS.toByte())
        val god = GodSystems.summon(world, "odin", 32f, 32f)!!
        val village = Village(1, "Runestone", Sp.HUMAN.id, 32f, 32f)
        village.pop = 12
        world.villages.add(village)
        repeat(4) { GodSystems.tick(world, 8f) }
        assertEquals(god.id, village.patronDeityId)
        assertTrue(village.faith > 0f)
        val mortal = world.spawn(Sp.HUMAN, 32f, 32f)!!
        mortal.name = "Runeborn"
        mortal.realm = 1
        assertEquals(1, GodSystems.ascendNearby(world, 32f, 32f, 2, DivineTier.NEAR_DEMIGOD))
        val ascendant = GodSystems.beings(world).first { it.linkedCreatureId == mortal.id }
        assertEquals(god.id, ascendant.parentGodId)
    }

    @Test
    fun unawakenedCiviliansCannotBePromotedByTheNearDemigodRite() {
        val world = World(64, 64, 205L)
        world.tiles.fill(Tile.GRASS.toByte())
        val civilian = world.spawn(Sp.HUMAN, 32f, 32f)!!
        civilian.realm = 0
        civilian.talent = 0f
        civilian.towerPower = 0f
        civilian.kills = 0
        assertEquals(0, GodSystems.ascendNearby(world, 32f, 32f, 3, DivineTier.NEAR_DEMIGOD))
        assertTrue(GodSystems.beings(world).isEmpty())
    }

    @Test
    fun mythicGodsHaveDifferentDivineRanks() {
        val world = World(64, 64, 206L)
        world.tiles.fill(Tile.GRASS.toByte())
        val odin = GodSystems.summon(world, "odin", 20f, 20f)!!
        val thor = GodSystems.summon(world, "thor", 30f, 30f)!!
        val aetherion = GodSystems.summon(world, "aetherion", 40f, 40f)!!
        assertEquals(5, odin.divineRank)
        assertEquals(4, thor.divineRank)
        assertEquals(6, aetherion.divineRank)
    }

    @Test
    fun rivalGodsDuelAndAlliedGodsStrengthenEachOther() {
        val world = World(64, 64, 207L)
        world.tiles.fill(Tile.GRASS.toByte())
        val thor = GodSystems.summon(world, "thor", 32f, 32f)!!
        val loki = GodSystems.summon(world, "loki", 32f, 32f)!!
        val thorHp = thor.hp
        val lokiHp = loki.hp
        GodSystems.tick(world, 8f)
        assertTrue(thor.hp < thorHp)
        assertTrue(loki.hp < lokiHp)
        assertTrue(thor.duelCooldown > 0f && loki.duelCooldown > 0f)
        val odin = GodSystems.summon(world, "odin", 10f, 10f)!!
        val ally = GodSystems.summon(world, "thor", 10f, 10f)!!
        val influence = odin.influence
        GodSystems.tick(world, 8f)
        assertTrue(odin.influence > influence)
        assertTrue(ally.energy > 0f)
    }

    @Test
    fun provenDemigodsCanAchieveMortalApotheosis() {
        val world = World(64, 64, 208L)
        world.tiles.fill(Tile.GRASS.toByte())
        val mortal = world.spawn(Sp.HUMAN, 32f, 32f)!!
        mortal.name = "Astra"
        mortal.realm = 6
        mortal.talent = 0.85f
        mortal.towerWins = 6
        assertEquals(1, GodSystems.ascendNearby(world, 32f, 32f, 3, DivineTier.NEAR_DEMIGOD))
        assertEquals(1, GodSystems.ascendNearby(world, 32f, 32f, 3, DivineTier.DEMIGOD))
        assertEquals(1, GodSystems.ascendNearby(world, 32f, 32f, 3, DivineTier.GOD))
        val god = GodSystems.beings(world).single()
        assertEquals(DivineTier.GOD, god.tier)
        assertEquals(3, god.divineRank)
        assertTrue(god.archetypeId != "mortal_ascendant")
    }

    @Test
    fun mortalApotheosisCannotSkipTheDemigodStage() {
        val world = World(64, 64, 209L)
        world.tiles.fill(Tile.GRASS.toByte())
        val mortal = world.spawn(Sp.HUMAN, 32f, 32f)!!
        mortal.realm = 8
        mortal.talent = 1f
        mortal.towerWins = 10
        assertEquals(0, GodSystems.ascendNearby(world, 32f, 32f, 3, DivineTier.GOD))
        assertTrue(GodSystems.beings(world).isEmpty())
    }

    @Test
    fun starfallAndStormCrownCreateDistinctWorldEvents() {
        val world = World(64, 64, 101L)
        world.tiles.fill(Tile.GRASS.toByte())
        world.applyPower("starfall", 32f, 32f, 3)
        assertEquals(5, world.zones.count { it.type == Zone.METEOR })
        world.applyPower("storm_crown", 32f, 32f, 3)
        assertTrue(world.zones.any { it.type == Zone.RAIN })
        assertTrue(world.fxs().any { it.type == Fx.LIGHTNING })
    }

    @Test
    fun divineAegisCleansesAndShieldsNearbyLife() {
        val world = World(64, 64, 102L)
        world.tiles.fill(Tile.GRASS.toByte())
        val creature = world.spawn(Sp.HUMAN, 32f, 32f)!!
        creature.hp = creature.maxHp * 0.5f
        creature.burning = 5f
        creature.infected = 5f
        creature.frozen = 5f
        creature.mad = 5f
        world.applyPower("divine_aegis", 32f, 32f, 2)
        assertTrue(creature.shield >= creature.maxHp * 0.7f)
        assertEquals(0f, creature.burning, 0.001f)
        assertEquals(-1f, creature.infected, 0.001f)
        assertEquals(0f, creature.frozen, 0.001f)
        assertTrue(creature.hp > creature.maxHp * 0.5f)
    }

    @Test
    fun arcaneConvergenceAndSoulAwakeningDevelopSapientMagic() {
        val world = World(64, 64, 103L)
        world.tiles.fill(Tile.GRASS.toByte())
        val creature = world.spawn(Sp.HUMAN, 32f, 32f)!!
        world.applyPower("arcane_convergence", 32f, 32f, 3)
        assertTrue(creature.talent > 0f)
        assertTrue(creature.mana > 0f)
        assertTrue(creature.element in 0..8)
        world.applyPower("soul_awakening", 32f, 32f, 3)
        assertTrue(creature.talent >= 0.3f)
        assertTrue(world.tiles.any { it.toInt() == Tile.CRYSTAL || it.toInt() == Tile.ENCHANTED })
    }

    @Test
    fun migrationTectonicsAndAgeMiraclesChangeTheWorld() {
        val world = World(64, 64, 104L)
        world.tiles.fill(Tile.GRASS.toByte())
        world.applyPower("great_migration", 32f, 32f, 3)
        assertTrue(world.creatures.size >= 8)
        world.applyPower("tectonic_rift", 32f, 32f, 3)
        assertTrue(world.tiles.any { it.toInt() == Tile.LAVA })
        world.applyPower("age_of_miracles", 32f, 32f, 3)
        assertEquals(1, world.ageIdx)
    }
}
