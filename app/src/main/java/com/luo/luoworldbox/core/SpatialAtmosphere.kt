package com.luo.luoworldbox.core

/** Deterministic screen-space cloud layer descriptors for the spatial sky renderer. */
data class SpatialCloud(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val alpha: Int,
    val layer: Int
)

object SpatialAtmosphere {
    fun clouds(
        worldSeed: Long,
        timeSeconds: Double,
        viewportWidth: Float,
        viewportHeight: Float,
        yawDegrees: Float,
        pitchDegrees: Float,
        count: Int = 14
    ): List<SpatialCloud> {
        require(viewportWidth > 0f && viewportHeight > 0f)
        require(count >= 0)
        return (0 until count).map { index ->
            val layer = index % 3
            val width = viewportWidth * (0.055f + unit(worldSeed, index, 1) * 0.065f) *
                (1f + layer * 0.22f)
            val height = width * (0.18f + unit(worldSeed, index, 2) * 0.12f)
            val travel = timeSeconds * (2.0 + layer * 1.35) +
                yawDegrees * (0.12 + layer * 0.19)
            val cycleWidth = viewportWidth + width
            val startX = unit(worldSeed, index, 3) * cycleWidth
            val x = ((startX + travel) % cycleWidth).toFloat() - width * 0.5f
            val baseY = viewportHeight * (0.07f + unit(worldSeed, index, 4) * 0.39f)
            val parallax = (90f - pitchDegrees.coerceIn(12f, 90f)) * (0.22f + layer * 0.38f)
            SpatialCloud(
                x = x,
                y = baseY + parallax,
                width = width,
                height = height,
                alpha = (18 + unit(worldSeed, index, 5) * (layer + 1) * 12f).toInt().coerceIn(12, 58),
                layer = layer
            )
        }.sortedBy { it.layer }
    }

    private fun unit(seed: Long, index: Int, salt: Int): Float {
        var value = seed xor (index.toLong() * -7046029254386353131L) xor (salt.toLong() * -4658895280553007687L)
        value = java.lang.Long.rotateLeft(value, 23)
        value = (value xor (value ushr 30)) * -4658895280553007687L
        value = (value xor (value ushr 27)) * -7723592293110705685L
        val positive = (value xor (value ushr 31)) ushr 1
        return (positive % 10000L).toFloat() / 10000f
    }
}
