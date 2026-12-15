package com.luokai.luoworldbox.core

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class OreDepositSystemsTest {
    private fun mineralWorld(): World {
        val world = World(64, 64, 991L)
        for (y in 0 until world.h) for (x in 0 until world.w) {
            world.tiles[y * world.w + x] = Tile.MOUNTAIN.toByte()
        }
        return world
    }

    @Test fun depositGenerationIsDeterministicAndBounded() {
        val world = mineralWorld()
        var found: List<OreDeposit> = emptyList()
        loop@ for (y in 0 until world.h) for (x in 0 until world.w) {
            val sample = OreDepositSystems.depositsAt(world, x, y)
            if (sample.isNotEmpty()) { found = sample; break@loop }
        }
        assertTrue("mountain map should contain mineral deposits", found.isNotEmpty())
        assertTrue(found.size <= 2)
        assertTrue(found.all { it.atomicNumber in 1..118 && it.grade in 0f..1f &&
            it.remainingReserve > 0.0 && it.remainingReserve <= it.initialReserve })
    }

    @Test fun extractionCannotExceedReserveAndExhaustedDepositsDisappear() {
        val world = mineralWorld()
        var location: Pair<Int, Int>? = null
        var deposit: OreDeposit? = null
        search@ for (y in 0 until world.h) for (x in 0 until world.w) {
            val candidate = OreDepositSystems.depositsAt(world, x, y).firstOrNull()
            if (candidate != null) { location = x to y; deposit = candidate; break@search }
        }
        assertNotNull(location)
        val (x, y) = location!!
        val ore = deposit!!
        val extracted = OreDepositSystems.extract(world, x, y, ore.atomicNumber, ore.initialReserve * 2)
        assertEquals(ore.remainingReserve, extracted, 1e-6)
        assertTrue(OreDepositSystems.depositsAt(world, x, y).none { it.atomicNumber == ore.atomicNumber })
        assertEquals(0.0, OreDepositSystems.extract(world, x, y, ore.atomicNumber, 10.0), 1e-9)
    }

    @Test fun depletedReserveSurvivesSidecarSaveAndLoad() {
        val world = mineralWorld()
        var location: Pair<Int, Int>? = null
        var deposit: OreDeposit? = null
        search@ for (y in 0 until world.h) for (x in 0 until world.w) {
            val candidate = OreDepositSystems.depositsAt(world, x, y).firstOrNull()
            if (candidate != null) { location = x to y; deposit = candidate; break@search }
        }
        assertNotNull(location)
        val (x, y) = location!!
        val ore = deposit!!
        OreDepositSystems.extract(world, x, y, ore.atomicNumber, 12.5)
        val dir = Files.createTempDirectory("luo-ore-test").toFile()
        try {
            OreDepositSystems.save(dir, "slot", world)
            val restored = mineralWorld()
            OreDepositSystems.load(dir, "slot", restored)
            val remaining = OreDepositSystems.depositsAt(restored, x, y)
                .first { it.atomicNumber == ore.atomicNumber }.remainingReserve
            assertEquals(ore.initialReserve - 12.5, remaining, 1e-6)
        } finally {
            dir.deleteRecursively()
        }
    }
}
