package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.Content
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MedicalSystemsTest {
    private fun villageWith(world: World, buildingId: String): Village {
        val species = Sp.all.first { it.kind == Kind.SAPIENT }
        val village = Village(1, "Test settlement", species.id, 10f, 10f)
        val building = Content.buildingById[buildingId]!!
        village.buildings.add(Building(building.index, 10, 10))
        world.villages.add(village)
        return village
    }

    private fun unlock(village: Village, vararg ids: String) {
        ids.forEach { village.setTech(Content.techById[it]!!.index) }
    }

    @Test fun clinicProducesHerbalMedicineFromVillageSupplies() {
        val world = World(32, 32, 5L)
        val village = villageWith(world, "clinic")
        unlock(village, "medicine")
        village.food = 10f
        village.wood = 5
        MedicalSystems.tick(world, 8f)
        assertTrue(MedicalSystems.herbalMedicine(world, village.id) > 0.0)
        assertEquals(9.88f, village.food, 0.001f)
        assertEquals(4, village.wood)
    }

    @Test fun clinicTreatsWoundedVillagersWithoutCuringZombieInfection() {
        val world = World(32, 32, 6L)
        val village = villageWith(world, "clinic")
        unlock(village, "medicine")
        val species = Sp.all.first { it.kind == Kind.SAPIENT }
        val patient = world.spawn(species, 10f, 10f)!!
        patient.villageId = village.id
        patient.inside = true
        patient.hp = patient.maxHp * 0.4f
        MedicalSystems.addHerbalMedicine(world, village.id, 1.0)
        val infected = world.spawn(species, 11f, 10f)!!
        infected.villageId = village.id
        infected.hp = infected.maxHp * 0.4f
        infected.infected = 30f
        MedicalSystems.addHerbalMedicine(world, village.id, 1.0)
        MedicalSystems.tick(world, 8f)
        assertTrue(patient.hp > patient.maxHp * 0.4f)
        assertEquals(infected.maxHp * 0.4f, infected.hp, 0.001f)
    }

    @Test fun apothecaryUsesMinedSulfurForAdvancedMedicine() {
        val world = World(32, 32, 7L)
        val village = villageWith(world, "apothecary")
        village.food = 20f
        village.wood = 5
        unlock(village, "medicine", "antibiotics", "advanced_medicine")
        MetallurgySystems.addRawOre(world, village.id, 16, 1.0)
        MedicalSystems.tick(world, 8f)
        assertTrue(MedicalSystems.advancedMedicine(world, village.id) > 0.0)
        assertTrue(MetallurgySystems.inventory(world, village.id).rawOre[16]!! < 1.0)
    }

    @Test fun medicalInventorySurvivesSidecarSaveLoad() {
        val dir = createTempDir()
        try {
            val first = World(16, 16, 8L)
            MedicalSystems.addHerbalMedicine(first, 3, 2.5)
            MedicalSystems.addAdvancedMedicine(first, 3, 1.25)
            MedicalSystems.save(dir, "medical", first)
            val restored = World(16, 16, 8L)
            MedicalSystems.load(dir, "medical", restored)
            assertEquals(2.5, MedicalSystems.herbalMedicine(restored, 3), 0.0001)
            assertEquals(1.25, MedicalSystems.advancedMedicine(restored, 3), 0.0001)
        } finally {
            dir.deleteRecursively()
        }
    }
}
