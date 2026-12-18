package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.Content
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EpidemicSystemsTest {
    private fun village(world: World): Village {
        val species = Sp.all.first { it.kind == Kind.SAPIENT }
        val result = Village(1, "Settlement", species.id, 10f, 10f)
        world.villages.add(result)
        return result
    }

    private fun addBuilding(village: Village, id: String) {
        val definition = Content.buildingById[id]!!
        village.buildings.add(Building(definition.index, 10, 10))
    }

    @Test fun illnessSpreadsToNearbySapientsAndUsesIncubation() {
        val world = World(32, 32, 32L)
        val village = village(world)
        val species = Sp.all.first { it.kind == Kind.SAPIENT }
        val source = world.spawn(species, 10f, 10f)!!
        val nearby = (0 until 100).map { index ->
            world.spawn(species, 10.2f + (index % 10) * 0.12f, 10.2f + (index / 10) * 0.12f)!!
        }
        source.villageId = village.id
        nearby.forEach { it.villageId = village.id }
        EpidemicSystems.seedCase(world, source, incubation = 0f, duration = 240f, severity = 0.3f)
        var observedTransmission = false
        repeat(30) {
            world.time += 8.0
            EpidemicSystems.tick(world, 8f)
            // Capture transmission during the simulation. A secondary case may incubate,
            // become infectious, and recover before the final observation.
            if (nearby.any { EpidemicSystems.isSick(world, it.id) }) {
                observedTransmission = true
            }
        }
        assertTrue("An infectious source should transmit to at least one close resident during the observation window", observedTransmission)
    }

    @Test fun recoveredCreaturesGainTemporaryImmunity() {
        val world = World(32, 32, 2L)
        val village = village(world)
        val species = Sp.all.first { it.kind == Kind.SAPIENT }
        val patient = world.spawn(species, 10f, 10f)!!
        patient.villageId = village.id
        val originalHp = patient.hp
        EpidemicSystems.seedCase(world, patient, incubation = 0f, duration = 8f, severity = 1f)
        EpidemicSystems.tick(world, 8f)
        assertTrue(patient.hp < originalHp)
        assertFalse(EpidemicSystems.isSick(world, patient.id))
        assertTrue(EpidemicSystems.immunityRemaining(world, patient.id) > 0f)
    }

    @Test fun sanitationInfrastructureReducesWaterborneRisk() {
        val world = World(32, 32, 3L)
        val village = village(world)
        val baseline = EpidemicSystems.sanitationRisk(world, village, waterborne = true)
        village.setTech(Content.techById["sanitation"]!!.index)
        addBuilding(village, "public_baths")
        addBuilding(village, "well")
        addBuilding(village, "aqueduct_arch")
        val improved = EpidemicSystems.sanitationRisk(world, village, waterborne = true)
        assertTrue(improved < baseline)
        assertTrue(improved >= 0.12f)
    }

    @Test fun epidemicStateSurvivesSidecarSaveAndLoad() {
        val directory = createTempDir()
        try {
            val first = World(32, 32, 4L)
            val species = Sp.all.first { it.kind == Kind.SAPIENT }
            val patient = first.spawn(species, 10f, 10f)!!
            EpidemicSystems.seedCase(first, patient, waterborne = true, incubation = 12f, duration = 80f, severity = 0.7f)
            EpidemicSystems.save(directory, "health", first)

            val restored = World(32, 32, 4L)
            restored.spawn(species, 10f, 10f)!!
            EpidemicSystems.load(directory, "health", restored)
            assertTrue(EpidemicSystems.isSick(restored, patient.id))
            EpidemicSystems.tick(restored, 8f)
            assertTrue(EpidemicSystems.isSick(restored, patient.id))
        } finally {
            directory.deleteRecursively()
        }
    }
}
