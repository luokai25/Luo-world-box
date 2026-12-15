package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.Content
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class MetallurgySystemsTest {
    @Test fun rawOreIsSeparateFromRefinedMetalAndAlloy() {
        val world = World(24, 24, 10L)
        val v = Village(1, "Founders", 0, 10f, 10f)
        world.villages.add(v)
        MetallurgySystems.addRawOre(world, v.id, 26, 12.5)
        val stock = MetallurgySystems.inventory(world, v.id)
        assertEquals(12.5, stock.rawOre[26]!!, 1e-9)
        assertTrue(stock.refinedMetals.isEmpty())
        assertTrue(stock.alloys.isEmpty())
    }
    @Test fun ironOreNeedsForgeAndIronWorkingToBecomeRefinedMetal() {
        val world = World(24, 24, 13L)
        val v = Village(4, "Ironhold", 0, 10f, 10f)
        world.villages.add(v)
        v.buildings.add(Building(Content.buildingById["forge"]!!.index, 10, 10))
        v.setTech(Content.techById["iron_working"]!!.index)
        MetallurgySystems.addRawOre(world, v.id, 26, 8.0)
        MetallurgySystems.tick(world, 8f)
        MetallurgySystems.tick(world, 8f)
        val stock = MetallurgySystems.inventory(world, v.id)
        assertTrue((stock.refinedMetals["iron"] ?: 0.0) > 5.0)
        assertTrue(v.metal > 0)
        assertTrue(stock.rawOre[26] == null)
    }
    @Test fun invalidOreInputsAreIgnored() {
        val world = World(24, 24, 11L)
        MetallurgySystems.addRawOre(world, 1, 0, 5.0)
        MetallurgySystems.addRawOre(world, 1, 26, Double.NaN)
        assertTrue(MetallurgySystems.inventory(world, 1).rawOre.isEmpty())
    }
    @Test fun rawAndProcessedStocksPersist() {
        val world = World(24, 24, 12L)
        world.villages.add(Village(3, "Smiths", 0, 10f, 10f))
        MetallurgySystems.addRawOre(world, 3, 26, 17.0)
        val dir = Files.createTempDirectory("luo-metallurgy").toFile()
        try {
            MetallurgySystems.save(dir, "slot", world)
            val restored = World(24, 24, 12L)
            restored.villages.add(Village(3, "Smiths", 0, 10f, 10f))
            MetallurgySystems.load(dir, "slot", restored)
            assertEquals(17.0, MetallurgySystems.inventory(restored, 3).rawOre[26]!!, 1e-9)
        } finally { dir.deleteRecursively() }
    }
}
