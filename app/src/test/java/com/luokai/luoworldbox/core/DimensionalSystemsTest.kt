package com.luokai.luoworldbox.core

import org.junit.Assert.*
import org.junit.Test

class DimensionalSystemsTest {
    @Test fun legacyDimensionalStateSerialUidRemainsStable() {
        assertEquals(1612876068032573844L, java.io.ObjectStreamClass.lookup(DimensionalState::class.java).serialVersionUID)
    }

    @Test fun fourDimensionalCameraRotationsPersistAcrossWorldReload() {
        val dir = createTempDir(prefix = "luo-dim4-camera-")
        try {
            val world = World(64, 64, 109L)
            DimensionalSystems.rotateCamera(world, 0.8f, -0.45f, 0.2f, 0.3f, -0.25f, 0.15f)
            DimensionalSystems.save(dir, "camera", world)
            val restored = World(64, 64, 109L)
            DimensionalSystems.load(dir, "camera", restored)
            assertEquals(0.8f, DimensionalSystems.camera(restored).xw, 0.0001f)
            assertEquals(-0.45f, DimensionalSystems.camera(restored).yw, 0.0001f)
            assertEquals(0.2f, DimensionalSystems.camera(restored).zw, 0.0001f)
            assertEquals(0.3f, DimensionalSystems.camera(restored).xy, 0.0001f)
            assertEquals(-0.25f, DimensionalSystems.camera(restored).xz, 0.0001f)
            assertEquals(0.15f, DimensionalSystems.camera(restored).yz, 0.0001f)
        } finally { dir.deleteRecursively() }
    }

    @Test fun observerMovesIndependentlyAlongFourthAxis() {
        val world = World(64, 64, 101L)
        assertEquals(0f, DimensionalSystems.state(world).observerW, 0.0001f)
        assertEquals(2.5f, DimensionalSystems.moveObserver(world, 2.5f), 0.0001f)
        assertEquals(1.5f, DimensionalSystems.moveObserver(world, -1f), 0.0001f)
        assertEquals(2f, DimensionalSystems.moveObserverZ(world, 2f), 0.0001f)
    }

    @Test fun onlyWGateStructuresCanTransportObserverToTheirFourDimensionalSlice() {
        val world = World(64, 64, 112L)
        val first = DimensionalSystems.create(world, 10f, 10f)!!
        assertEquals("Tesseract Anchor", first.form)
        assertFalse(DimensionalSystems.enterGate(world, first.id))
        val gate = DimensionalSystems.create(world, 14f, 12f)!!
        assertEquals("W-Gate", gate.form)
        DimensionalSystems.moveStructureZ(world, gate.id, 6f)
        DimensionalSystems.moveStructureW(world, gate.id, 9f)
        assertTrue(DimensionalSystems.enterGate(world, gate.id))
        assertEquals(gate.z, DimensionalSystems.state(world).observerZ, 0.0001f)
        assertEquals(gate.w, DimensionalSystems.state(world).observerW, 0.0001f)
    }

    @Test fun playerCanCreateInspectAndMovePersistentFourDimensionalStructures() {
        val world = World(64, 64, 102L)
        DimensionalSystems.setObserverW(world, 4f)
        val item = DimensionalSystems.create(world, 12f, 18f)!!
        assertEquals(4f, item.w, 0.0001f)
        assertSame(item, DimensionalSystems.nearest(world, 12f, 18f, 0f, 4f, 3f))
        assertTrue(DimensionalSystems.moveTo(world, item.id, 22f, 26f))
        assertEquals(22f, item.x, 0.0001f)
        assertEquals(7f, DimensionalSystems.moveStructureW(world, item.id, 3f)!!, 0.0001f)
        assertEquals(2f, DimensionalSystems.moveStructureZ(world, item.id, 2f)!!, 0.0001f)
        assertTrue(DimensionalSystems.delete(world, item.id))
        assertNull(DimensionalSystems.nearest(world, 22f, 26f, 0f, 0f, 1f))
    }

    @Test fun allSixIndependentRotationPlanesChangeTheProjectedTesseract() {
        val plain = FloatArray(64)
        val rotated = FloatArray(64)
        DimensionalSystems.projectVertices(0f, 0f, 0f, 0f, 0f, 0f, plain)
        DimensionalSystems.projectVertices(0f, 0f, 0f, 0.7f, -0.4f, 0.3f, rotated)
        assertTrue(plain.indices.any { kotlin.math.abs(plain[it] - rotated[it]) > 0.001f })
        assertTrue(rotated.all { it.isFinite() })
    }

    @Test fun tesseractProjectionProducesSixteenFiniteVertices() {
        val vertices = (0..15).map { DimensionalSystems.projectVertex(it, 0.7f) }
        assertEquals(16, vertices.size)
        assertTrue(vertices.all { it.size == 4 && it.all { value -> value.isFinite() } })
        assertTrue(vertices.distinctBy { it.joinToString(",") }.size > 8)
        val packed = FloatArray(64)
        DimensionalSystems.projectVertices(0.7f, packed)
        for (i in 0..15) {
            val reference = DimensionalSystems.projectVertex(i, 0.7f)
            for (axis in 0..3) assertEquals(reference[axis], packed[i * 4 + axis], 0.00001f)
        }
    }

    @Test fun harvestingExtractsTheResourceOfTheExactFourDimensionalBiome() {
        val world = World(64, 64, 111L)
        val x = 23f; val y = 41f; val z = 3f; val w = 8f
        val expected = DimensionalTerrain.biomeAt(world.seed, x, y, z, w)
        val harvested = DimensionalSystems.harvestResource(world, x, y, z, w)!!
        assertEquals(expected, harvested.biome)
        assertEquals(expected.resource, harvested.cell.material)
        assertEquals(z.toInt(), harvested.cell.z)
        assertEquals(w.toInt(), harvested.cell.w)
        assertEquals(1, DimensionalSystems.snapshotCells(world).size)
    }

    @Test fun fourDimensionalCellsCanBePaintedReplacedAndErasedAtDifferentSlices() {
        val world = World(64, 64, 105L)
        val first = DimensionalSystems.placeCell(world, 12f, 14f, 2f, 5f)!!
        assertEquals(2, first.z)
        assertEquals(5, first.w)
        assertEquals(1, DimensionalSystems.snapshotCells(world).size)
        val replacement = DimensionalSystems.placeCell(world, 12f, 14f, 2f, 5f)!!
        assertEquals(first.x, replacement.x)
        assertEquals(1, DimensionalSystems.snapshotCells(world).size)
        assertNotEquals(first.material, replacement.material)
        assertNotNull(DimensionalSystems.nearestCell(world, 12f, 14f, 2f, 5f, 1f))
        assertNull(DimensionalSystems.nearestCell(world, 12f, 14f, 0f, 0f, 1f))
        assertTrue(DimensionalSystems.removeCell(world, 12f, 14f, 2f, 5f))
        assertTrue(DimensionalSystems.snapshotCells(world).isEmpty())
    }

    @Test fun intermediateFourDimensionalSaveShapeMigrates() {
        val dir = createTempDir(prefix = "luo-dim4-intermediate-")
        try {
            val intermediate = DimensionalStateIntermediateCompat()
            intermediate.observerW = 7.5f
            intermediate.observerZ = 3f
            intermediate.structures.add(DimensionalStructure(11, "Intermediate Gate #11", "W-Gate", 9f, 10f, 3f, 7.5f))
            intermediate.cells.add(DimensionalCell(8, 9, 3, 7, "Axiom Glass"))
            java.io.ObjectOutputStream(java.io.File(dir, "mid.dim4").outputStream().buffered()).use { it.writeObject(intermediate) }
            val restored = World(64, 64, 107L)
            DimensionalSystems.load(dir, "mid", restored)
            assertEquals(7.5f, DimensionalSystems.state(restored).observerW, 0.0001f)
            assertEquals(3f, DimensionalSystems.state(restored).observerZ, 0.0001f)
            assertEquals(1, DimensionalSystems.snapshot(restored).size)
            assertEquals(1, DimensionalSystems.snapshotCells(restored).size)
        } finally { dir.deleteRecursively() }
    }

    @Test fun compatibilityDescriptorsKeepTheirReleasedSerialUids() {
        assertEquals(1612876068032573844L, java.io.ObjectStreamClass.lookup(DimensionalState::class.java).serialVersionUID)
        assertEquals(1612876068032573844L, java.io.ObjectStreamClass.lookup(DimensionalStateLegacyCompat::class.java).serialVersionUID)
        assertEquals(4232281567495990791L, java.io.ObjectStreamClass.lookup(DimensionalStateIntermediateCompat::class.java).serialVersionUID)
    }

    @Test fun firstFourDimensionalReleaseSaveStillLoads() {
        val dir = createTempDir(prefix = "luo-dim4-legacy-")
        try {
            val legacy = DimensionalState()
            legacy.observerW = 12.5f
            legacy.observerZ = -2f
            legacy.structures.add(DimensionalStructure(7, "Legacy Tesseract #7", "Tesseract Anchor", 4f, 5f, 0f, 12.5f))
            java.io.ObjectOutputStream(java.io.File(dir, "legacy.dim4").outputStream().buffered()).use { it.writeObject(legacy) }
            val restored = World(64, 64, 106L)
            DimensionalSystems.load(dir, "legacy", restored)
            assertEquals(12.5f, DimensionalSystems.state(restored).observerW, 0.0001f)
            assertEquals(-2f, DimensionalSystems.state(restored).observerZ, 0.0001f)
            assertEquals(1, DimensionalSystems.snapshot(restored).size)
            assertTrue(DimensionalSystems.snapshotCells(restored).isEmpty())
        } finally { dir.deleteRecursively() }
    }

    @Test fun corruptPrimaryFallsBackToLastKnownGoodBackup() {
        val dir = createTempDir(prefix = "luo-dim4-backup-")
        try {
            val world = World(64, 64, 104L)
            DimensionalSystems.setObserverW(world, 1f)
            DimensionalSystems.save(dir, "slot2", world)
            DimensionalSystems.setObserverW(world, 9f)
            DimensionalSystems.save(dir, "slot2", world)
            java.io.File(dir, "slot2.dim4").writeText("corrupt")
            val restored = World(64, 64, 104L)
            DimensionalSystems.load(dir, "slot2", restored)
            assertEquals(1f, DimensionalSystems.state(restored).observerW, 0.0001f)
        } finally { dir.deleteRecursively() }
    }

    @Test fun dimensionalStateSurvivesIndependentSaveAndLoad() {
        val dir = createTempDir(prefix = "luo-dim4-")
        try {
            val world = World(64, 64, 103L)
            DimensionalSystems.setObserverW(world, -3.25f)
            DimensionalSystems.moveObserverZ(world, 6.5f)
            DimensionalSystems.create(world, 8f, 9f)
            DimensionalSystems.placeCell(world, 7f, 8f, 3f, -2f)
            DimensionalSystems.save(dir, "slot1", world)
            val restored = World(64, 64, 103L)
            DimensionalSystems.load(dir, "slot1", restored)
            assertEquals(-3.25f, DimensionalSystems.state(restored).observerW, 0.0001f)
            assertEquals(6.5f, DimensionalSystems.state(restored).observerZ, 0.0001f)
            assertEquals(1, DimensionalSystems.state(restored).structures.size)
            assertEquals(1, DimensionalSystems.snapshotCells(restored).size)
        } finally { dir.deleteRecursively() }
    }

    @Test fun fourDimensionalLifeMovesAdaptsAndPersistsAcrossReload() {
        val dir = createTempDir(prefix = "luo-dim4-life-")
        try {
            val world = World(64, 64, 118L)
            val biome = DimensionalTerrain.biomeAt(world.seed, 21f, 29f, 4f, 8f)
            val life = DimensionalSystems.spawnLifeForm(world, 21f, 29f, 4f, 8f)!!
            val names = listOf("Axiom Grazer", "Void Ray", "Chronal Moth", "Stellar Carapace", "Lifeweave Sylph", "Foldspace Stalker", "Gravity Koi", "Memory Wisp")
            assertEquals(names[biome.ordinal], life.species)
            val oldX = life.x
            repeat(30) { DimensionalSystems.stepLifeForms(world, 1f) }
            assertTrue(life.age > 0f)
            assertTrue(life.adaptation > 0f)
            assertTrue(life.x != oldX || life.y != 29f || life.z != 4f || life.w != 8f)
            DimensionalSystems.save(dir, "life", world)
            val restored = World(64, 64, 118L)
            DimensionalSystems.load(dir, "life", restored)
            val saved = DimensionalSystems.snapshotLifeForms(restored).single()
            assertEquals(life.id, saved.id)
            assertEquals(life.species, saved.species)
            assertEquals(life.x, saved.x, 0.0001f)
            assertEquals(life.w, saved.w, 0.0001f)
        } finally { dir.deleteRecursively() }
    }

    @Test fun dimensionalLifePopulationIsCappedAndCoordinatesAreClamped() {
        val world = World(64, 64, 119L)
        val life = DimensionalSystems.spawnLifeForm(world, -10f, 80f, 0f, 0f, "unknown")!!
        assertEquals(0f, life.x, 0.0001f)
        assertEquals(63f, life.y, 0.0001f)
        assertNotEquals("unknown", life.species)
        repeat(501) { DimensionalSystems.spawnLifeForm(world, 10f, 10f, 0f, it.toFloat()) }
        assertEquals(500, DimensionalSystems.snapshotLifeForms(world).size)
    }


    @Test fun fourDimensionalSpeciesReproduceAndPassTheirLineageForward() {
        val world = World(64, 64, 120L)
        val first = DimensionalSystems.spawnLifeForm(world, 24f, 24f, 0f, 0f, "Axiom Grazer")!!
        val second = DimensionalSystems.spawnLifeForm(world, 24f, 24f, 0f, 0f, "Axiom Grazer")!!
        first.age = 1f
        second.age = 1f
        first.thinkTimer = 0f
        second.thinkTimer = 100f
        DimensionalSystems.stepLifeForms(world, 0.25f)
        val population = DimensionalSystems.snapshotLifeForms(world)
        assertEquals(3, population.size)
        val child = population.first { it.id != first.id && it.id != second.id }
        assertEquals("Axiom Grazer", child.species)
        assertEquals(1, child.generation)
        assertEquals(85f, child.health, 0.001f)
        assertTrue(first.reproductionCooldown > 0f)
        assertTrue(second.reproductionCooldown > 0f)
    }

    @Test fun worldSeedsMatureIntoPersistentSelfGrowingHabitats() {
        val dir = createTempDir(prefix = "luo-world-seed-")
        try {
            val world = World(64, 64, 122L)
            var seedStructure: DimensionalStructure? = null
            repeat(8) { seedStructure = DimensionalSystems.create(world, 20f, 22f) }
            val structure = seedStructure!!
            assertEquals("World Seed", structure.form)
            val seed = DimensionalSystems.worldSeeds(world).single()
            assertEquals(structure.id, seed.structureId)
            assertEquals("Dormant", seed.stage)

            seed.maturity = 0.74999f
            seed.stability = 0.70f
            DimensionalSystems.stepWorldSeeds(world, 2f)
            assertTrue(seed.maturity > 0.74f)
            assertEquals("Biosphere", seed.stage)
            assertTrue(seed.ecosystemAwakened)
            assertEquals(1, DimensionalSystems.snapshotLifeForms(world).size)
            assertEquals("Lifeweave Sylph", DimensionalSystems.snapshotLifeForms(world).single().species)

            DimensionalSystems.save(dir, "seed", world)
            val restored = World(64, 64, 122L)
            DimensionalSystems.load(dir, "seed", restored)
            val saved = DimensionalSystems.snapshotWorldSeeds(restored).single()
            assertEquals(structure.id, saved.structureId)
            assertEquals(seed.maturity, saved.maturity, 0.0001f)
            assertEquals(seed.stability, saved.stability, 0.0001f)
            assertTrue(saved.ecosystemAwakened)
            assertEquals(1, DimensionalSystems.snapshotLifeForms(restored).size)

            assertTrue(DimensionalSystems.delete(restored, structure.id))
            assertTrue(DimensionalSystems.snapshotWorldSeeds(restored).isEmpty())
        } finally { dir.deleteRecursively() }
    }

    @Test fun worldSeedsExposeStatusAndConsumeTheirNativeLocalResourceWhenTended() {
        val world = World(64, 64, 123L)
        var seedStructure: DimensionalStructure? = null
        repeat(8) { seedStructure = DimensionalSystems.create(world, 20f, 22f) }
        val structure = seedStructure!!
        val seed = DimensionalSystems.worldSeeds(world).single()
        val details = DimensionalSystems.describeWorldSeed(world, structure.id)!!
        assertTrue(details.contains("GENESIS STAGE: Dormant"))
        assertTrue(details.contains("Local hazard:"))
        assertTrue(details.contains("Tending requires one"))
        assertFalse(DimensionalSystems.tendWorldSeed(world, structure.id))

        val harvested = DimensionalSystems.harvestResource(world, structure.x, structure.y, structure.z, structure.w)!!
        assertEquals(harvested.biome.resource, harvested.cell.material)
        assertTrue(DimensionalSystems.tendWorldSeed(world, structure.id))
        assertTrue(seed.maturity > 0f)
        assertTrue(seed.stability > 0.55f)
        assertTrue(seed.biomass > 0f)
        assertTrue(DimensionalSystems.snapshotCells(world).isEmpty())
        assertFalse(DimensionalSystems.tendWorldSeed(world, structure.id))
    }

    @Test fun worldSeedStabilityRespondsToBiomeHazardsAndCanRecoverInSafeBiomes() {
        val world = World(64, 64, 124L)
        var harshX = -1f
        var harshY = -1f
        var safeX = -1f
        var safeY = -1f
        loop@ for (x in 0..63) {
            for (y in 0..63) {
                when (DimensionalTerrain.biomeAt(world.seed, x.toFloat(), y.toFloat(), 0f, 0f)) {
                    DimensionalBiome.FOLDSPACE_RIFT -> { harshX = x.toFloat(); harshY = y.toFloat() }
                    DimensionalBiome.LIFEWEAVE_BASIN -> { safeX = x.toFloat(); safeY = y.toFloat() }
                    else -> Unit
                }
                if (harshX >= 0f && safeX >= 0f) break@loop
            }
        }
        assertTrue(harshX >= 0f && safeX >= 0f)
        var structure: DimensionalStructure? = null
        repeat(8) { structure = DimensionalSystems.create(world, harshX, harshY) }
        val seed = DimensionalSystems.worldSeeds(world).single()
        seed.maturity = 0.8f
        seed.stability = 0.7f
        val beforeHarsh = seed.stability
        DimensionalSystems.stepWorldSeeds(world, 2f)
        assertTrue("rift hazard should erode stability", seed.stability < beforeHarsh)

        assertTrue(DimensionalSystems.delete(world, structure!!.id))
        repeat(8) { structure = DimensionalSystems.create(world, safeX, safeY) }
        val safeSeed = DimensionalSystems.worldSeeds(world).single()
        safeSeed.maturity = 0.8f
        safeSeed.stability = 0.7f
        val beforeSafe = safeSeed.stability
        DimensionalSystems.stepWorldSeeds(world, 2f)
        assertTrue("lifeweave basin should support recovery", safeSeed.stability > beforeSafe)
    }

    @Test fun worldSeedStagesAdvanceThroughTheFullGenesisLifecycle() {
        val seed = DimensionalWorldSeed(77)
        assertEquals("Dormant", seed.stage)
        seed.maturity = 0.12f
        assertEquals("Crystallizing", seed.stage)
        seed.maturity = 0.30f
        assertEquals("Atmosphere", seed.stage)
        seed.maturity = 0.50f
        assertEquals("Primordial", seed.stage)
        seed.maturity = 0.75f
        assertEquals("Biosphere", seed.stage)
        seed.maturity = 1f
        assertEquals("Self-sustaining", seed.stage)
    }

    @Test fun fourDimensionalPredatorsFeedAcrossAllFourCoordinates() {
        val world = World(64, 64, 121L)
        val predator = DimensionalSystems.spawnLifeForm(world, 30f, 30f, 2f, 3f, "Void Ray")!!
        val prey = DimensionalSystems.spawnLifeForm(world, 30f, 30f, 2f, 3f, "Axiom Grazer")!!
        predator.energy = 0.2f
        predator.thinkTimer = 0f
        prey.health = 50f
        prey.thinkTimer = 100f
        DimensionalSystems.stepLifeForms(world, 0.25f)
        assertTrue(predator.energy > 0.2f)
        assertFalse(prey.alive)
    }

}
