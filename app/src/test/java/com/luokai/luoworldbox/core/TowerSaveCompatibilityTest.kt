package com.luokai.luoworldbox.core

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TowerSaveCompatibilityTest {
    private fun world(seed: Long) =
        World(64, 64, seed).also { it.tiles.fill(Tile.GRASS.toByte()) }

    @Test
    fun towerSidecarRoundTripsWithoutSerializingWorldReferences() {
        val dir = Files.createTempDirectory("luo-tower-save").toFile()
        try {
            val original = world(9191L)
            assertTrue(TowerSystems.plant(original, 24f, 24f))
            TowerSystems.tick(original, 7f)
            TowerSystems.save(dir, "slot1", original)

            val restored = world(9191L)
            TowerSystems.load(dir, "slot1", restored)
            assertEquals(1, TowerSystems.towers(restored).size)
            assertEquals(0.5f, TowerSystems.towers(restored).single().riseProgress, 0.001f)
            assertEquals(0, TowerSystems.runs(restored).size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun oldSaveWithoutTowerSidecarLoadsAnEmptyTowerState() {
        val dir = Files.createTempDirectory("luo-tower-empty").toFile()
        try {
            val restored = world(9192L)
            TowerSystems.load(dir, "autosave", restored)
            assertTrue(TowerSystems.towers(restored).isEmpty())
            assertTrue(TowerSystems.runs(restored).isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
}
