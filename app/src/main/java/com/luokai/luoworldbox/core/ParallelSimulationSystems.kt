package com.luokai.luoworldbox.core

import java.util.stream.IntStream

/**
 * Executes independent indexed work in parallel only when the workload and device
 * can justify the scheduling overhead. Callers must provide race-free tasks.
 */
object ParallelSimulationSystems {
    private const val MIN_PARALLEL_WORK = 384
    private const val MIN_PARALLEL_PROCESSORS = 4

    fun shouldParallelize(
        workItems: Int,
        processors: Int = Runtime.getRuntime().availableProcessors()
    ): Boolean = workItems >= MIN_PARALLEL_WORK && processors >= MIN_PARALLEL_PROCESSORS

    fun forEach(workItems: Int, parallel: Boolean, action: (Int) -> Unit) {
        if (workItems <= 0) return
        if (parallel) {
            IntStream.range(0, workItems).parallel().forEach { action(it) }
        } else {
            for (index in 0 until workItems) action(index)
        }
    }
}
