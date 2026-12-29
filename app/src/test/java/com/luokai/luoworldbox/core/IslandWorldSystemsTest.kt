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

    @Test fun islandWorldsContinueSimulatingAwayFromTheMainWorld() {
        val parent = parentWorld()
        val islandWorld = IslandWorldSystems.worldFor(parent, parent.islands.single().id)!!
        val before = islandWorld.time
        IslandWorldSystems.step(parent, 0.30f)
        assertTrue(islandWorld.time > before)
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
            islandWorld.tiles[0] = (islandWorld.tiles[0].toInt() xor 1).toByte()

            SaveStore.save(directory, "island-test", parent)
            assertTrue(java.io.File(directory, "island-test.island-worlds-v1").exists())

            val restoredParent = SaveStore.load(directory, "island-test")
            assertNotNull(restoredParent)
            val restoredIsland = IslandWorldSystems.worldFor(restoredParent!!, islandId)
            assertNotNull(restoredIsland)
            assertEquals(123.5, restoredIsland!!.time, 0.0001)
            assertEquals(islandWorld.tiles[0], restoredIsland.tiles[0])
            assertNotSame(restoredParent.tiles, restoredIsland.tiles)
        } finally {
            directory.deleteRecursively()
        }
    }
}
