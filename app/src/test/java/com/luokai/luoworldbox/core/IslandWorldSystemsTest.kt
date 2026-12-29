package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class IslandWorldSystemsTest {
    private fun parentWorld(): World = WorldGen.generate(
        WorldConfig(
            sizeIndex = 2,
            spawnVegetation = false,
            spawnResources = false,
            populate = false,
            skyIslands = 1
        ),
        818181L
    )

    @Test fun everyIslandGetsItsOwnBoundedPlayableWorld() {
        val parent = parentWorld()
        assertEquals(1, parent.islands.size)
        val islandWorld = IslandWorldSystems.worldFor(parent, parent.islands.single().id)
        assertNotNull(islandWorld)
        assertEquals(128, islandWorld!!.w)
        assertEquals(128, islandWorld.h)
        assertTrue(islandWorld.islands.isEmpty())
        assertNotSame(parent.tiles, islandWorld.tiles)
        assertTrue(islandWorld.seed != parent.seed)
    }

    @Test fun removingTheLastIslandReleasesItsIndependentWorld() {
        val parent = parentWorld()
        assertEquals(1, IslandWorldSystems.allWorlds(parent).size)
        parent.islands.clear()
        assertTrue(IslandWorldSystems.allWorlds(parent).isEmpty())
    }

    @Test fun islandWorldsContinueSimulatingAwayFromTheMainWorld() {
        val parent = parentWorld()
        val islandWorld = IslandWorldSystems.worldFor(parent, parent.islands.single().id)!!
        val before = islandWorld.time
        IslandWorldSystems.step(parent, 0.30f)
        assertEquals(before, islandWorld.time, 0.0001)
        IslandWorldSystems.step(parent, 0.30f)
        assertTrue(islandWorld.time > before)
    }

    @Test fun advancedCreaturesCanCrossWorldBoxesWithTheirIdentityAndProgression() {
        val parent = parentWorld()
        val islandId = parent.islands.single().id
        val islandWorld = IslandWorldSystems.worldFor(parent, islandId)!!
        val species = Sp.all.first { it.kind == Kind.SAPIENT }
        val traveller = parent.spawn(species, 24f, 24f, true)!!
        traveller.name = "Astra"
        traveller.realm = 2
        traveller.skill[3] = 47.5f
        traveller.towerPower = 12f
        val oldId = traveller.id
        if (islandWorld.creatures.none { it.id == oldId }) {
            val resident = islandWorld.creatures.firstOrNull()
                ?: islandWorld.spawn(species, 30f, 30f, true)!!
            resident.id = oldId
        }
        val sourceIdentity = IdentitySystems.person(parent, oldId)!!
        val sourceFamily = MetaSystems.family(parent, MetaSystems.person(parent, oldId)!!.familyId)!!
        val sourceLineage = SubspeciesSystems.groupForCreature(parent, oldId)!!

        assertTrue(IslandWorldTravelSystems.canCrossVoid(traveller))
        assertTrue(IslandWorldTravelSystems.transferCreature(parent, islandWorld, oldId))
        assertTrue(parent.creatures.none { it === traveller })
        assertTrue(islandWorld.creatures.any { it === traveller })
        assertTrue(traveller.id != oldId)
        assertEquals("Astra", traveller.name)
        assertEquals(47.5f, traveller.skill[3], 0.0001f)
        assertEquals(12f, traveller.towerPower, 0.0001f)
        assertEquals(sourceIdentity.name, IdentitySystems.person(islandWorld, traveller.id)!!.name)
        assertEquals(
            sourceFamily.name,
            MetaSystems.family(islandWorld, MetaSystems.person(islandWorld, traveller.id)!!.familyId)!!.name
        )
        assertEquals(
            sourceLineage.name,
            SubspeciesSystems.groupForCreature(islandWorld, traveller.id)!!.name
        )
        assertTrue(traveller.islandTravelCooldown > 0f)
        assertTrue(!IslandWorldTravelSystems.transferCreature(parent, islandWorld, oldId))
    }

    @Test fun advancedCreaturesCanCrossWorldBoxesWithTheirIdentityAndProgression() {
        val parent = parentWorld()
        val islandId = parent.islands.single().id
        val islandWorld = IslandWorldSystems.worldFor(parent, islandId)!!
        val species = Sp.all.first { it.kind == Kind.SAPIENT }
        val traveller = parent.spawn(species, 24f, 24f, true)!!
        traveller.name = "Astra"
        traveller.realm = 2
        traveller.skill[3] = 47.5f
        traveller.towerPower = 12f
        val oldId = traveller.id
        val sourceIdentity = IdentitySystems.person(parent, oldId)!!
        val sourceFamily = MetaSystems.person(parent, oldId)!!
        val sourceLineage = SubspeciesSystems.groupForCreature(parent, oldId)!!

        assertTrue(IslandWorldTravelSystems.canCrossVoid(traveller))
        assertTrue(IslandWorldTravelSystems.transferCreature(parent, islandWorld, oldId))
        assertTrue(parent.creatures.none { it === traveller })
        assertTrue(islandWorld.creatures.any { it === traveller })
        assertTrue(traveller.id != oldId)
        assertEquals("Astra", traveller.name)
        assertEquals(47.5f, traveller.skill[3], 0.0001f)
        assertEquals(12f, traveller.towerPower, 0.0001f)
        assertEquals(sourceIdentity.name, IdentitySystems.person(islandWorld, traveller.id)!!.name)
        assertEquals(
            sourceFamily.name,
            MetaSystems.family(islandWorld, MetaSystems.person(islandWorld, traveller.id)!!.familyId)!!.name
        )
        assertEquals(
            sourceLineage.name,
            SubspeciesSystems.groupForCreature(islandWorld, traveller.id)!!.name
        )
        assertTrue(traveller.islandTravelCooldown > 0f)
        assertTrue(!IslandWorldTravelSystems.transferCreature(parent, islandWorld, oldId))
    }

    @Test fun editingIslandTerrainCannotChangeMainWorldTerrain() {
        val parent = parentWorld()
        val islandWorld = IslandWorldSystems.worldFor(parent, parent.islands.single().id)!!
        val mainBefore = parent.tiles[0]
        val islandBefore = islandWorld.tiles[0]
        islandWorld.tiles[0] = (islandBefore.toInt() xor 1).toByte()
        assertEquals(mainBefore, parent.tiles[0])
        assertTrue(islandWorld.tiles[0] != islandBefore)
    }

    @Test fun islandWorldsSurviveSaveAndLoadAsIndependentSimulations() {
        val directory = Files.createTempDirectory("luo-island-worlds").toFile()
        try {
            val parent = parentWorld()
            val islandId = parent.islands.single().id
            val islandWorld = IslandWorldSystems.worldFor(parent, islandId)!!
            islandWorld.time = 123.5
            val sapient = Sp.all.first { it.kind == Kind.SAPIENT }
            val traveller = islandWorld.spawn(sapient, 20f, 20f, true)!!
            val identityBefore = IdentitySystems.person(islandWorld, traveller.id)!!
            val familyBefore = MetaSystems.person(islandWorld, traveller.id)!!
            val subspeciesBefore = SubspeciesSystems.groupForCreature(islandWorld, traveller.id)!!
            islandWorld.tiles[0] = (islandWorld.tiles[0].toInt() xor 1).toByte()

            SaveStore.save(directory, "island-test", parent)
            assertTrue(java.io.File(directory, "island-test.island-worlds-v1").exists())

            val restoredParent = SaveStore.load(directory, "island-test")
            assertNotNull(restoredParent)
            val restoredIsland = IslandWorldSystems.worldFor(restoredParent!!, islandId)
            assertNotNull(restoredIsland)
            assertEquals(123.5, restoredIsland!!.time, 0.0001)
            assertEquals(islandWorld.tiles[0], restoredIsland.tiles[0])
            val restoredIdentity = IdentitySystems.person(restoredIsland, traveller.id)
            val restoredFamily = MetaSystems.person(restoredIsland, traveller.id)
            val restoredSubspecies = SubspeciesSystems.groupForCreature(restoredIsland, traveller.id)
            assertNotNull(restoredIdentity)
            assertNotNull(restoredFamily)
            assertNotNull(restoredSubspecies)
            assertEquals(identityBefore.cultureId, restoredIdentity!!.cultureId)
            assertEquals(familyBefore.familyId, restoredFamily!!.familyId)
            assertEquals(subspeciesBefore.id, restoredSubspecies!!.id)
            assertNotSame(restoredParent.tiles, restoredIsland.tiles)
        } finally {
            directory.deleteRecursively()
        }
    }
}
