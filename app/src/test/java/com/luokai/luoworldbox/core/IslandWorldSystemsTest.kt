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
        assertTrue(!IslandWorldTravelSystems.transferCreature(islandWorld, parent, traveller.id))
    }

    @Test fun dimensionalCrossingTakesTimeAndTransfersOnlyOnArrival() {
        val parent = parentWorld()
        val islandWorld = IslandWorldSystems.worldFor(parent, parent.islands.single().id)!!
        val species = Sp.all.first { it.kind == Kind.SAPIENT }
        val traveller = parent.spawn(species, 24f, 24f, true)!!
        traveller.name = "Wayfarer"
        traveller.realm = 2

        assertTrue(IslandWorldTravelSystems.beginJourney(parent, parent, islandWorld, traveller))
        assertTrue(traveller.islandTravelling)
        assertTrue(traveller.islandTravelProgress > 0f)
        assertTrue(parent.creatures.any { it === traveller })
        assertTrue(islandWorld.creatures.none { it === traveller })

        val initialProgress = traveller.islandTravelProgress
        IslandWorldTravelSystems.step(parent, 0.5f)
        assertTrue(traveller.islandTravelProgress < initialProgress)
        assertTrue(parent.creatures.any { it === traveller })

        var safety = 0
        while (traveller.islandTravelling && safety++ < 200) {
            IslandWorldTravelSystems.step(parent, 0.5f)
        }
        assertTrue("journey should complete within the bounded test window", !traveller.islandTravelling)
        assertTrue(parent.creatures.none { it === traveller })
        assertTrue(islandWorld.creatures.any { it === traveller })
        assertEquals("Wayfarer", traveller.name)
        assertTrue(traveller.islandTravelCooldown > 0f)
    }

    @Test fun civilizationsCanUseBuiltPortalGatesToCrossTheVoid() {
        val parent = parentWorld()
        val islandWorld = IslandWorldSystems.worldFor(parent, parent.islands.single().id)!!
        val species = Sp.all.first { it.kind == Kind.SAPIENT }
        val portalType = com.luokai.luoworldbox.core.civ.Content.buildingById["portal_gate"]!!.index
        val sourceVillage = Village(701, "Gatehold", species.id, 24f, 24f)
        sourceVillage.buildings.add(Building(portalType, 24, 24))
        parent.villages.add(sourceVillage)
        val destinationVillage = Village(702, "Farhaven", species.id, 60f, 60f)
        destinationVillage.buildings.add(Building(portalType, 60, 60))
        islandWorld.villages.add(destinationVillage)

        val traveller = parent.spawn(species, 24.5f, 24.5f, true)!!
        traveller.realm = 0
        traveller.talent = 0f
        assertTrue(!IslandWorldTravelSystems.canCrossVoid(traveller))
        assertTrue(IslandWorldTravelSystems.beginJourney(parent, parent, islandWorld, traveller))
        assertTrue(traveller.islandTravelling)

        var safety = 0
        while (traveller.islandTravelling && safety++ < 200) {
            IslandWorldTravelSystems.step(parent, 0.5f)
        }
        assertTrue("portal journey should complete", !traveller.islandTravelling)
        assertTrue(parent.creatures.none { it === traveller })
        assertTrue(islandWorld.creatures.any { it === traveller })
        val dx = traveller.x - 60.5f
        val dy = traveller.y - 60.5f
        assertTrue("portal arrival should land near the destination gate", dx * dx + dy * dy <= 48f * 48f)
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
            traveller.islandTravelling = true
            traveller.islandTravelTargetId = -1
            traveller.islandTravelProgress = 12.5f
            traveller.islandTravelDuration = 20f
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
            val restoredTraveller = restoredIsland.creatures.first { it.name == traveller.name }
            assertTrue(restoredTraveller.islandTravelling)
            assertEquals(-1, restoredTraveller.islandTravelTargetId)
            assertEquals(12.5f, restoredTraveller.islandTravelProgress, 0.0001f)
            assertEquals(20f, restoredTraveller.islandTravelDuration, 0.0001f)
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
