package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class SkyIslandSaveMigrationTest {
    @Test fun legacyEmptyIslandSaveReceivesSeededIslandsOnceAndPersistsThem() {
        val directory = Files.createTempDirectory("luo-sky-island-migration").toFile()
        try {
            val original = World(128, 128, 440122L)
            SaveStore.save(directory, "legacy", original)
            val marker = java.io.File(directory, "legacy.sky-islands-v1")
            assertTrue(marker.exists())
            marker.delete()

            val migrated = SaveStore.load(directory, "legacy")
            assertNotNull(migrated)
            assertTrue(migrated!!.islands.isNotEmpty())
            val firstLayout = migrated.islands.map { listOf(it.id, it.cx, it.cy, it.r, it.alt) }

            val reloaded = SaveStore.load(directory, "legacy")
            assertNotNull(reloaded)
            assertEquals(firstLayout, reloaded!!.islands.map { listOf(it.id, it.cx, it.cy, it.r, it.alt) })
            assertTrue(marker.exists())
        } finally {
            directory.deleteRecursively()
        }
    }
}
