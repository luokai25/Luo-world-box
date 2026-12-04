package com.luokai.luoworldbox.core

import kotlin.math.floor

enum class DimensionalBiome(
    val title: String,
    val color: Int,
    val resource: String,
    val hazard: String
) {
    AXIOM_PLAINS("Axiom Plains", 0xFF79BFA0.toInt(), "Axiom Glass", "Reality shear"),
    VOID_OCEAN("Void Ocean", 0xFF416DAA.toInt(), "Voidsilver", "Spatial undertow"),
    CHRONAL_FOREST("Chronal Forest", 0xFF6D9A67.toInt(), "Chronal Crystal", "Temporal loops"),
    STELLAR_CRAGS("Stellar Crags", 0xFFB87957.toInt(), "Stellar Bone", "Radiation storms"),
    LIFEWEAVE_BASIN("Lifeweave Basin", 0xFF45AFA0.toInt(), "Lifeweave", "Uncontrolled adaptation"),
    FOLDSPACE_RIFT("Foldspace Rift", 0xFF9864C7.toInt(), "Voidstone", "Topology shear"),
    GRAVITY_GARDEN("Gravity Garden", 0xFFB99B4F.toInt(), "Axiom Glass", "Variable gravity"),
    MEMORY_EXPANSE("Memory Expanse", 0xFFB66E9A.toInt(), "Memory Crystal", "Memory echoes")
}

/** Deterministic four-coordinate terrain. The same seed and X/Y/Z/W always produce the same biome. */
object DimensionalTerrain {
    private val biomes = DimensionalBiome.values()

    fun biomeAt(seed: Long, x: Float, y: Float, z: Float, w: Float): DimensionalBiome {
        val continental = valueNoise4(seed, x / 44.0, y / 44.0, z / 9.0, w / 9.0)
        val detail = valueNoise4(seed xor -7046029254386353131L,
            x / 17.0, y / 17.0, z / 3.5, w / 3.5)
        val value = (continental * 0.68 + detail * 0.32).coerceIn(0.0, 0.999999999)
        return biomes[(value * biomes.size).toInt()]
    }

    private fun valueNoise4(seed: Long, x: Double, y: Double, z: Double, w: Double): Double {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val iz = floor(z).toInt()
        val iw = floor(w).toInt()
        val tx = smooth(x - ix); val ty = smooth(y - iy)
        val tz = smooth(z - iz); val tw = smooth(w - iw)

        val a0000 = hash(seed, ix, iy, iz, iw)
        val a1000 = hash(seed, ix + 1, iy, iz, iw)
        val a0100 = hash(seed, ix, iy + 1, iz, iw)
        val a1100 = hash(seed, ix + 1, iy + 1, iz, iw)
        val a0010 = hash(seed, ix, iy, iz + 1, iw)
        val a1010 = hash(seed, ix + 1, iy, iz + 1, iw)
        val a0110 = hash(seed, ix, iy + 1, iz + 1, iw)
        val a1110 = hash(seed, ix + 1, iy + 1, iz + 1, iw)
        val a0001 = hash(seed, ix, iy, iz, iw + 1)
        val a1001 = hash(seed, ix + 1, iy, iz, iw + 1)
        val a0101 = hash(seed, ix, iy + 1, iz, iw + 1)
        val a1101 = hash(seed, ix + 1, iy + 1, iz, iw + 1)
        val a0011 = hash(seed, ix, iy, iz + 1, iw + 1)
        val a1011 = hash(seed, ix + 1, iy, iz + 1, iw + 1)
        val a0111 = hash(seed, ix, iy + 1, iz + 1, iw + 1)
        val a1111 = hash(seed, ix + 1, iy + 1, iz + 1, iw + 1)

        val x000 = lerp(a0000, a1000, tx)
        val x010 = lerp(a0100, a1100, tx)
        val x001 = lerp(a0010, a1010, tx)
        val x011 = lerp(a0110, a1110, tx)
        val x100 = lerp(a0001, a1001, tx)
        val x110 = lerp(a0101, a1101, tx)
        val x101 = lerp(a0011, a1011, tx)
        val x111 = lerp(a0111, a1111, tx)
        val y00 = lerp(x000, x010, ty)
        val y01 = lerp(x001, x011, ty)
        val y10 = lerp(x100, x110, ty)
        val y11 = lerp(x101, x111, ty)
        val z0 = lerp(y00, y01, tz)
        val z1 = lerp(y10, y11, tz)
        return lerp(z0, z1, tw)
    }

    private fun hash(seed: Long, x: Int, y: Int, z: Int, w: Int): Double {
        var value = seed xor (x.toLong() * -7046029254386353131L)
        value = java.lang.Long.rotateLeft(value, 13) xor (y.toLong() * -4658895280553007687L)
        value = java.lang.Long.rotateLeft(value, 17) xor (z.toLong() * -7723592293110705685L)
        value = java.lang.Long.rotateLeft(value, 23) xor (w.toLong() * -7046029254386353131L)
        value = (value xor (value ushr 30)) * -4658895280553007687L
        value = (value xor (value ushr 27)) * -7723592293110705685L
        value = value xor (value ushr 31)
        return (value ushr 11).toDouble() * (1.0 / 9007199254740992.0)
    }

    private fun smooth(value: Double): Double = value * value * (3.0 - 2.0 * value)
    private fun lerp(a: Double, b: Double, amount: Double): Double = a + (b - a) * amount
}
