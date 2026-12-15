package com.luokai.luoworldbox.core

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class ScientificDiscoverySystemsTest {
    @Test fun discoveryKnowledgeIsIndependentPerVillage() {
        val world = World(48, 48, 73L)
        world.villages.add(Village(1, "A", 0, 20f, 20f))
        world.villages.add(Village(2, "B", 0, 35f, 35f))
        assertFalse(ScientificDiscoverySystems.hasDiscovered(world, 1, 26))
        assertEquals(emptyList<Int>(), ScientificDiscoverySystems.discoveries(world, 2))
    }

    @Test fun progressRejectsInvalidAtomicNumbers() {
        val world = World(24, 24, 1L)
        world.villages.add(Village(1, "Test", 0, 10f, 10f))
        assertEquals(0f, ScientificDiscoverySystems.progress(world, 1, 0))
        assertEquals(0f, ScientificDiscoverySystems.progress(world, 1, 119))
    }

    @Test fun knowledgePersistsInSidecar() {
        val world = World(32, 32, 2L)
        world.villages.add(Village(7, "Test", 0, 10f, 10f))
        val dir = Files.createTempDirectory("chem-knowledge").toFile()
        try {
            ScientificDiscoverySystems.save(dir, "slot", world)
            val restored = World(32, 32, 2L)
            restored.villages.add(Village(7, "Test", 0, 10f, 10f))
            ScientificDiscoverySystems.load(dir, "slot", restored)
            assertEquals(0, ScientificDiscoverySystems.discoveries(restored, 7).size)
        } finally { dir.deleteRecursively() }
    }
}
