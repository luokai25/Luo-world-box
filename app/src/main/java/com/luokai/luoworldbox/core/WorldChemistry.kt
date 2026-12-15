package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.ChemicalElements

/** A derived, seed-stable estimate of an element's local concentration (0..1). */
data class ElementConcentration(
    val atomicNumber: Int,
    val concentration: Float,
    val accessibility: Float
)

/**
 * A compact surface chemistry sample. Values are derived from terrain and tectonic geology,
 * not stored per tile, so this adds no serialized World fields or map-sized arrays.
 */
data class WorldChemicalSample(
    val environment: String,
    val elements: List<ElementConcentration>
) {
    fun concentrationOf(symbol: String): Float {
        val number = ChemicalElements.bySymbol(symbol)?.atomicNumber ?: return 0f
        return elements.firstOrNull { it.atomicNumber == number }?.concentration ?: 0f
    }

    companion object {
        val EMPTY = WorldChemicalSample("unknown", emptyList())
    }
}

/** First world-connected chemistry layer: plausible elemental signatures by biome. */
object WorldChemistry {
    private data class Profile(val environment: String, val ids: IntArray, val base: Float)

    // Atomic numbers: H=1, C=6, N=7, O=8, Na=11, Mg=12, Al=13, Si=14,
    // P=15, S=16, Cl=17, K=19, Ca=20, Fe=26, Cu=29, Zn=30, Au=79.
    private val profiles = mapOf(
        Tile.DEEP to Profile("ocean", intArrayOf(1,8,11,12,17,20,16), 0.68f),
        Tile.SHALLOW to Profile("coastal_water", intArrayOf(1,8,11,12,17,20,6), 0.62f),
        Tile.SAND to Profile("sedimentary", intArrayOf(8,14,13,20,26,22,79), 0.28f),
        Tile.SOIL to Profile("soil", intArrayOf(8,14,13,26,20,19,15,6,7), 0.52f),
        Tile.GRASS to Profile("grassland", intArrayOf(8,14,13,26,20,19,15,6,7), 0.48f),
        Tile.FOREST to Profile("forest_biomass", intArrayOf(6,1,8,7,15,19,16,20), 0.56f),
        Tile.HILLS to Profile("upland_rock", intArrayOf(8,14,13,26,12,20,22,24,29,50), 0.44f),
        Tile.MOUNTAIN to Profile("mountain_ore", intArrayOf(8,14,13,15,16,19,26,12,22,24,28,29,50,79), 0.58f),
        Tile.SNOW to Profile("cryosphere", intArrayOf(1,8,7,16,11), 0.22f),
        Tile.PERMAFROST to Profile("permafrost", intArrayOf(1,8,6,7,16,11), 0.24f),
        Tile.LAVA to Profile("volcanic", intArrayOf(8,14,26,12,16,22,28,29), 0.72f),
        Tile.WASTE to Profile("weathered_mineral", intArrayOf(8,14,26,16,11,20,30), 0.34f),
        Tile.SWAMP to Profile("wetland", intArrayOf(1,6,7,8,15,16,20), 0.50f),
        Tile.CRYSTAL to Profile("crystalline", intArrayOf(8,14,13,12,26,29,30,58,60), 0.66f),
        Tile.SPIRIT to Profile("aether_touched", intArrayOf(1,6,8,14,26,60,64), 0.30f)
    )
    private val fallback = Profile("mixed_terrain", intArrayOf(1,6,7,8,11,14,20,26), 0.30f)

    fun sampleAt(
        seed: Long, width: Int, height: Int, x: Int, y: Int, tile: Int,
        geology: TectonicSample = GeologySystems.sampleAt(seed, width, height, x, y)
    ): WorldChemicalSample {
        if (width <= 0 || height <= 0 || x !in 0 until width || y !in 0 until height) {
            return WorldChemicalSample.EMPTY
        }
        val profile = profiles[tile] ?: fallback
        val tectonicMultiplier = GeologySystems.mineralRichnessMultiplier(geology)
        val result = ArrayList<ElementConcentration>(6)
        val rotation = (hash(seed, x, y, tile) % profile.ids.size).toInt()
        val count = minOf(6, profile.ids.size)
        val selected = ArrayList<Int>(count)
        // Keep the key mountain industry minerals represented in every sample. Add them
        // first, then fill remaining slots from the deterministic terrain rotation. This
        // avoids replacing an essential mineral that was inserted earlier in the same loop.
        if (tile == Tile.MOUNTAIN) selected.addAll(listOf(26, 15, 19))
        for (offset in 0 until profile.ids.size) {
            val id = profile.ids[(rotation + offset) % profile.ids.size]
            if (id !in selected && selected.size < count) selected.add(id)
        }
        for (offset in selected.indices) {
            val atomicNumber = selected[offset]
            val jitter = (hash(seed xor 0x51EDL, x + offset * 13, y - offset * 7, atomicNumber) % 1000L) / 1000f
            val mineral = atomicNumber in intArrayOf(13,14,22,24,26,28,29,30,50,58,60,64,79)
            val tectonic = if (mineral) tectonicMultiplier else 1f
            val concentration = (profile.base * (0.58f + jitter * 0.72f) * tectonic)
                .coerceIn(0.01f, 0.98f)
            val accessibility = when {
                tile == Tile.DEEP || tile == Tile.LAVA -> 0.12f
                tile == Tile.MOUNTAIN || tile == Tile.CRYSTAL -> 0.28f
                tile == Tile.SAND || tile == Tile.SOIL || tile == Tile.GRASS -> 0.72f
                else -> 0.48f
            }
            result.add(ElementConcentration(atomicNumber, concentration, accessibility))
        }
        return WorldChemicalSample(profile.environment, result)
    }

    /** Simplified atmospheric composition by altitude band; fractions are relative, not percentages of all matter. */
    fun atmosphereAt(altitude: Int): List<ElementConcentration> {
        val upper = altitude >= 2
        val middle = altitude == 1
        val values = if (upper) listOf(1 to 0.74f, 2 to 0.24f, 8 to 0.02f)
        else if (middle) listOf(7 to 0.77f, 8 to 0.22f, 18 to 0.01f)
        else listOf(7 to 0.78f, 8 to 0.21f, 18 to 0.01f)
        return values.map { (number, amount) -> ElementConcentration(number, amount, 1f) }
    }

    private fun hash(seed: Long, x: Int, y: Int, salt: Int): Long {
        var z = seed xor (x.toLong() * -7046029254386353131L) xor
            (y.toLong() * -4658895280553007687L) xor salt.toLong()
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return (z xor (z ushr 31)) and Long.MAX_VALUE
    }
}
