package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyIslandGenerationTest {
    private fun quietConfig(count: Int) = WorldConfig(
        sizeIndex = 2,
        spawnVegetation = false,
        spawnResources = false,
        populate = false,
        skyIslands = count
    )

    @Test fun explicitIslandCountIsGeneratedAndStoredInTheWorld() {
        val world = WorldGen.generate(quietConfig(3), 918273L)
        assertEquals(3, world.islands.size)
        assertTrue(world.islands.all {
            it.cx in 0f..world.w.toFloat() &&
                it.cy in 0f..world.h.toFloat() &&
                it.r >= 4f && it.alt >= 7f &&
                it.x0 <= it.x1 && it.y0 <= it.y1
        })
    }

    @Test fun zeroIslandSettingDisablesSkyIslandGeneration() {
        val world = WorldGen.generate(quietConfig(0), 918273L)
        assertTrue(world.islands.isEmpty())
    }

    @Test fun automaticIslandGenerationIsDeterministicForTheSameSeed() {
        val config = quietConfig(-1)
        val first = WorldGen.generate(config, 771122L)
        val second = WorldGen.generate(config.copyConfig(), 771122L)
        assertTrue(first.islands.isNotEmpty())
        assertEquals(
            first.islands.map { listOf(it.id, it.cx, it.cy, it.r, it.alt, it.x0, it.y0, it.x1, it.y1) },
            second.islands.map { listOf(it.id, it.cx, it.cy, it.r, it.alt, it.x0, it.y0, it.x1, it.y1) }
        )
    }
}
