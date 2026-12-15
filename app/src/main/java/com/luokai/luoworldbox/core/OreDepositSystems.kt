package com.luokai.luoworldbox.core

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Collections
import java.util.WeakHashMap

data class OreDeposit(
    val atomicNumber: Int,
    val grade: Float,
    val initialReserve: Double,
    val remainingReserve: Double,
    val miningDifficulty: Float
)

/**
 * Seed-derived mineral deposits with separately persisted depletion.
 * Deposit geometry is deterministic and costs no per-world map allocation; only mined-out
 * reserve deltas are stored, preserving the serialized World layout for old saves.
 */
object OreDepositSystems {
    private const val FORMAT_VERSION = 1
    private val mineralElements = setOf(3, 12, 13, 15, 16, 19, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30,
        31, 32, 37, 38, 39, 40, 41, 42, 44, 45, 46, 47, 48, 49, 50, 55, 56, 57, 58,
        59, 60, 62, 63, 64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78,
        79, 80, 81, 82, 83, 90, 92)
    private val depletion = Collections.synchronizedMap(WeakHashMap<World, HashMap<Long, Double>>())

    private fun key(index: Int, atomicNumber: Int): Long =
        (index.toLong() shl 8) or (atomicNumber.toLong() and 0xFFL)

    private fun hash(seed: Long, x: Int, y: Int, atomicNumber: Int): Long {
        var z = seed xor (x.toLong() * -7046029254386353131L) xor
            (y.toLong() * -4658895280553007687L) xor atomicNumber.toLong()
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return (z xor (z ushr 31)) and Long.MAX_VALUE
    }

    fun depositsAt(world: World, x: Int, y: Int): List<OreDeposit> {
        if (!world.inBounds(x, y)) return emptyList()
        val tile = world.tileAt(x, y)
        if (tile == Tile.DEEP || tile == Tile.SHALLOW || tile == Tile.LAVA ||
            tile == Tile.CRYSTAL || tile == Tile.SPIRIT) return emptyList()
        val sample = world.chemicalSampleAt(x, y)
        val index = y * world.w + x
        val depleted = synchronized(depletion) { depletion[world]?.toMap() ?: emptyMap() }
        val result = ArrayList<OreDeposit>(2)
        for (element in sample.elements) {
            val number = element.atomicNumber
            if (number !in mineralElements || element.concentration < 0.12f) continue
            val roll = hash(world.seed, x, y, number) % 1000L
            val terrainFactor = when (tile) {
                Tile.MOUNTAIN, Tile.ROCKLANDS -> 0.72f
                Tile.HILLS -> 0.48f
                Tile.WASTE, Tile.SAND -> 0.24f
                else -> 0.12f
            }
            val tectonic = GeologySystems.mineralRichnessMultiplier(
                GeologySystems.sampleAt(world.seed, world.w, world.h, x, y)
            )
            val chance = (terrainFactor * tectonic * element.concentration).coerceIn(0f, 0.9f)
            if (roll >= (chance * 1000f).toLong()) continue
            val grade = (element.concentration * (0.45f + (roll % 100L) / 180f)).coerceIn(0.03f, 0.82f)
            val reserve = 180.0 + (hash(world.seed xor 0x0A11L, x, y, number) % 1821L).toDouble()
            val remaining = depleted[key(index, number)] ?: reserve
            if (remaining <= 1e-6) continue
            result.add(OreDeposit(number, grade, reserve, remaining,
                (0.25f + (1f - grade) * 0.65f).coerceIn(0.2f, 0.95f)))
            if (result.size == 2) break
        }
        return result
    }

    /** Extracts a requested amount of elemental-equivalent ore reserve; returns actual yield. */
    fun extract(world: World, x: Int, y: Int, atomicNumber: Int, requested: Double): Double {
        if (!requested.isFinite() || requested <= 0.0 || atomicNumber !in 1..118 ||
            !world.inBounds(x, y)) return 0.0
        val deposit = depositsAt(world, x, y).firstOrNull { it.atomicNumber == atomicNumber } ?: return 0.0
        val amount = minOf(requested, deposit.remainingReserve)
        if (amount <= 0.0) return 0.0
        val index = y * world.w + x
        synchronized(depletion) {
            val map = depletion.getOrPut(world) { HashMap() }
            map[key(index, atomicNumber)] = deposit.remainingReserve - amount
        }
        return amount
    }

    fun save(dir: File, slot: String, world: World) {
        val changes = synchronized(depletion) { depletion[world]?.toMap() ?: emptyMap() }
        val target = File(dir, "$slot.ores-v1")
        if (changes.isEmpty()) { target.delete(); return }
        val temp = File(dir, "$slot.ores-v1.tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(temp))).use { out ->
            out.writeInt(FORMAT_VERSION)
            out.writeInt(world.w)
            out.writeInt(world.h)
            out.writeInt(changes.size)
            for ((packed, remaining) in changes) {
                out.writeLong(packed)
                out.writeDouble(remaining)
            }
        }
        try {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            if (!temp.renameTo(target)) {
                temp.delete()
                throw java.io.IOException("Could not publish ore depletion data")
            }
        }
    }

    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.ores-v1")
        if (!file.isFile) return
        runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { input ->
                val version = input.readInt()
                val width = input.readInt()
                val height = input.readInt()
                val count = input.readInt()
                require(version == FORMAT_VERSION && width == world.w && height == world.h &&
                    count in 0..(world.w * world.h * 2))
                val restored = HashMap<Long, Double>(count)
                repeat(count) {
                    val packed = input.readLong()
                    val remaining = input.readDouble()
                    val index = (packed ushr 8).toInt()
                    val atomicNumber = (packed and 0xFFL).toInt()
                    require(index in 0 until world.w * world.h && atomicNumber in 1..118)
                    require(remaining.isFinite() && remaining >= 0.0)
                    restored[packed] = remaining
                }
                synchronized(depletion) { depletion[world] = restored }
            }
        }.onFailure { file.delete() }
    }
}
