package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.Content
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class IndustrialChemistrySystemsTest {
    @Test fun fertilizerPlantConsumesPhosphateAndPotashOre() {
        val world = World(24, 24, 91L)
        val village = Village(11, "Greenfield", 0, 10f, 10f)
        world.villages.add(village)
        village.setTech(Content.techById["industrial_chemistry"]!!.index)
        village.buildings.add(Building(Content.buildingById["fertilizer_plant"]!!.index, 10, 10))
        MetallurgySystems.addRawOre(world, village.id, 15, 3.0)
        MetallurgySystems.addRawOre(world, village.id, 19, 2.0)

        IndustrialChemistrySystems.tick(world, 8f)

        assertEquals(1.5, IndustrialChemistrySystems.fertilizer(world, village.id), 1e-9)
        val remaining = MetallurgySystems.inventory(world, village.id).rawOre
        assertEquals(2.0, remaining[15]!!, 1e-9)
        assertEquals(1.0, remaining[19]!!, 1e-9)
    }

    @Test fun fertilizerBoostIsCappedAndConsumedByCultivatedArea() {
        val world = World(24, 24, 92L)
        val village = Village(12, "Harvest", 0, 10f, 10f)
        world.villages.add(village)
        IndustrialChemistrySystems.addFertilizer(world, village.id, 20.0)

        val multiplier = IndustrialChemistrySystems.cropYieldMultiplier(world, village.id, 10)

        assertEquals(1.35f, multiplier, 1e-6f)
        assertEquals(19.9, IndustrialChemistrySystems.fertilizer(world, village.id), 1e-9)
        assertEquals(1f, IndustrialChemistrySystems.cropYieldMultiplier(world, village.id, 0))
    }

    @Test fun fertilizerInventoryPersistsInSidecar() {
        val world = World(24, 24, 93L)
        world.villages.add(Village(13, "Storehouse", 0, 10f, 10f))
        IndustrialChemistrySystems.addFertilizer(world, 13, 7.25)
        val dir = Files.createTempDirectory("luo-fertilizer").toFile()
        try {
            IndustrialChemistrySystems.save(dir, "slot", world)
            val restored = World(24, 24, 93L)
            restored.villages.add(Village(13, "Storehouse", 0, 10f, 10f))
            IndustrialChemistrySystems.load(dir, "slot", restored)
            assertEquals(7.25, IndustrialChemistrySystems.fertilizer(restored, 13), 1e-9)
        } finally {
            dir.deleteRecursively()
        }
    }
}
