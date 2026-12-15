package com.luokai.luoworldbox.core

import java.util.concurrent.atomic.AtomicIntegerArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParallelSimulationSystemsTest {
    @Test
    fun parallelThresholdAvoidsSmallWorkloadsAndLowCoreDevices() {
        assertFalse(ParallelSimulationSystems.shouldParallelize(100, 8))
        assertFalse(ParallelSimulationSystems.shouldParallelize(1000, 2))
        assertTrue(ParallelSimulationSystems.shouldParallelize(1000, 8))
    }

    @Test
    fun indexedParallelWorkVisitsEveryItemExactlyOnce() {
        val hits = AtomicIntegerArray(1024)
        ParallelSimulationSystems.forEach(1024, true) { index ->
            hits.incrementAndGet(index)
        }
        for (index in 0 until hits.length()) assertEquals(1, hits.get(index))
    }

    @Test
    fun sequentialFallbackVisitsEveryItemExactlyOnce() {
        val hits = IntArray(32)
        ParallelSimulationSystems.forEach(hits.size, false) { index -> hits[index]++ }
        assertTrue(hits.all { it == 1 })
    }
}
