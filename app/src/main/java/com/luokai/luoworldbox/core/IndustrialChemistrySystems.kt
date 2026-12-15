package com.luokai.luoworldbox.core

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Collections
import java.util.WeakHashMap
import com.luokai.luoworldbox.core.civ.Content

/**
 * Industrial fertilizer production is a civilization supply chain, not a player crafting feature.
 * Phosphate and potash are mined as elemental deposits; atmospheric nitrogen is fixed by industry.
 * Stocks live in a sidecar so the serialized World/Village layouts remain backward compatible.
 */
object IndustrialChemistrySystems {
    private const val VERSION = 1
    private const val MAX_FERTILIZER = 100.0
    private val stocks = Collections.synchronizedMap(WeakHashMap<World, HashMap<Int, Double>>())

    private fun stockMap(world: World): HashMap<Int, Double> =
        synchronized(stocks) { stocks.getOrPut(world) { HashMap() } }

    fun fertilizer(world: World, villageId: Int): Double =
        stockMap(world)[villageId]?.coerceIn(0.0, MAX_FERTILIZER) ?: 0.0

    fun addFertilizer(world: World, villageId: Int, amount: Double) {
        if (villageId <= 0 || !amount.isFinite() || amount <= 0.0) return
        val map = stockMap(world)
        map[villageId] = ((map[villageId] ?: 0.0) + amount).coerceAtMost(MAX_FERTILIZER)
    }

    private fun hasBuilding(village: Village, id: String): Boolean {
        val index = Content.buildingById[id]?.index ?: return false
        return village.buildings.any { it.type == index }
    }

    /** Runs at the eight-second civilization cadence, never per rendered frame. */
    fun tick(world: World, dt: Float = 8f) {
        if (!dt.isFinite() || dt <= 0f) return
        val batches = (dt / 8f).toInt().coerceIn(0, 4)
        if (batches == 0) return
        for (village in world.villages) {
            if (!village.knows("industrial_chemistry") ||
                !hasBuilding(village, "fertilizer_plant")) continue
            repeat(batches) {
                if (fertilizer(world, village.id) >= MAX_FERTILIZER) return@repeat
                // Nitrate nitrogen is fixed from the atmosphere; phosphorus and potassium
                // remain finite and must be supplied by real mined deposits.
                val inventory = MetallurgySystems.inventory(world, village.id).rawOre
                if ((inventory[15] ?: 0.0) < 1.0 || (inventory[19] ?: 0.0) < 1.0) return@repeat
                if (!MetallurgySystems.consumeRawOre(world, village.id, 15, 1.0)) return@repeat
                if (!MetallurgySystems.consumeRawOre(world, village.id, 19, 1.0)) {
                    MetallurgySystems.addRawOre(world, village.id, 15, 1.0)
                    return@repeat
                }
                addFertilizer(world, village.id, 1.5)
            }
        }
    }

    /**
     * Fertilizer is consumed in proportion to cultivated area. The boost is capped,
     * so industrial farming cannot create runaway exponential food production.
     */
    fun cropYieldMultiplier(world: World, villageId: Int, fieldCount: Int): Float {
        if (fieldCount <= 0) return 1f
        val map = stockMap(world)
        val available = map[villageId] ?: 0.0
        if (available <= 0.0) return 1f
        val used = minOf(available, (fieldCount * 0.01).coerceIn(0.02, 0.25))
        val left = available - used
        if (left <= 1e-9) map.remove(villageId) else map[villageId] = left
        return (1f + minOf(0.35, available * 0.07).toFloat()).coerceAtMost(1.35f)
    }

    fun save(dir: File, slot: String, world: World) {
        val snapshot = synchronized(stocks) { stocks[world]?.toMap() ?: emptyMap() }
        val target = File(dir, "$slot.fertilizer-v1")
        if (snapshot.isEmpty()) { target.delete(); return }
        val temp = File(dir, "$slot.fertilizer-v1.tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(temp))).use { out ->
            out.writeInt(VERSION)
            out.writeInt(snapshot.size)
            for ((id, amount) in snapshot) {
                out.writeInt(id)
                out.writeDouble(amount)
            }
        }
        try {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            if (!temp.renameTo(target)) {
                temp.delete()
                throw IOException("Could not save industrial fertilizer data")
            }
        }
    }

    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.fertilizer-v1")
        if (!file.isFile) return
        runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { input ->
                require(input.readInt() == VERSION)
                val count = input.readInt()
                require(count in 0..10000)
                val restored = HashMap<Int, Double>()
                repeat(count) {
                    val id = input.readInt()
                    val amount = input.readDouble()
                    require(id > 0 && amount.isFinite() && amount in 0.0..MAX_FERTILIZER)
                    restored[id] = amount
                }
                synchronized(stocks) { stocks[world] = restored }
            }
        }.onFailure { file.delete() }
    }
}
