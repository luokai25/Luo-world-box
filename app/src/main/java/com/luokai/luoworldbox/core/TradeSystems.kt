package com.luokai.luoworldbox.core

/**
 * Small deterministic rules for exchanging crafted inventory between settlements.
 * A merchant exports only a category in which its village has a relative surplus.
 */
object TradeSystems {
    fun chooseExportIndex(
        origin: List<Int>,
        destination: List<Int>,
        maxStock: Int = 60,
        jobOf: (Int) -> Int,
        powerOf: (Int) -> Float
    ): Int {
        if (origin.isEmpty() || destination.size >= maxStock) return -1
        val originCounts = origin.groupingBy(jobOf).eachCount()
        val destinationCounts = destination.groupingBy(jobOf).eachCount()
        val surplusJob = originCounts.entries
            .filter { it.value > (destinationCounts[it.key] ?: 0) }
            .maxByOrNull { it.value - (destinationCounts[it.key] ?: 0) }
            ?.key ?: return -1

        var bestIndex = -1
        var bestPower = Float.NEGATIVE_INFINITY
        for (i in origin.indices) {
            val code = origin[i]
            if (jobOf(code) != surplusJob) continue
            val power = powerOf(code)
            if (power > bestPower) {
                bestPower = power
                bestIndex = i
            }
        }
        return bestIndex
    }
}
