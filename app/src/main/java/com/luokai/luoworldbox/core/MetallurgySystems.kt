package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.Content
import java.io.*
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Collections
import java.util.WeakHashMap

data class MetallurgyInventory(val rawOre: Map<Int, Double>, val refinedMetals: Map<String, Double>, val alloys: Map<String, Double>, val charcoal: Double)

object MetallurgySystems {
    private const val VERSION = 1
    private data class Stock(val raw: MutableMap<Int, Double> = HashMap(), val refined: MutableMap<String, Double> = HashMap(), val alloys: MutableMap<String, Double> = HashMap(), var charcoal: Double = 0.0)
    private val state = Collections.synchronizedMap(WeakHashMap<World, HashMap<Int, Stock>>())
    private fun stocks(world: World) = synchronized(state) { state.getOrPut(world) { HashMap() } }
    private fun stock(world: World, villageId: Int) = stocks(world).getOrPut(villageId) { Stock() }

    fun addRawOre(world: World, villageId: Int, atomicNumber: Int, quantity: Double) {
        if (villageId <= 0 || atomicNumber !in 1..118 || !quantity.isFinite() || quantity <= 0.0) return
        val s = stock(world, villageId)
        s.raw[atomicNumber] = (s.raw[atomicNumber] ?: 0.0) + quantity
    }

    /** Consume elemental ore for another civilization industry without exposing player crafting. */
    fun consumeRawOre(world: World, villageId: Int, atomicNumber: Int, quantity: Double): Boolean {
        if (villageId <= 0 || atomicNumber !in 1..118 || !quantity.isFinite() || quantity <= 0.0) return false
        val s = stock(world, villageId)
        val have = s.raw[atomicNumber] ?: 0.0
        if (have + 1e-9 < quantity) return false
        val left = have - quantity
        if (left <= 1e-9) s.raw.remove(atomicNumber) else s.raw[atomicNumber] = left
        return true
    }

    fun inventory(world: World, villageId: Int): MetallurgyInventory {
        val s = stock(world, villageId)
        return MetallurgyInventory(s.raw.toMap(), s.refined.toMap(), s.alloys.toMap(), s.charcoal)
    }

    fun consumeAlloyForCrafting(world: World, villageId: Int): String? {
        val s = stock(world, villageId)
        for (alloy in listOf("steel", "bronze")) {
            val have = s.alloys[alloy] ?: 0.0
            if (have >= 1.0) {
                if (have <= 1.0) s.alloys.remove(alloy) else s.alloys[alloy] = have - 1.0
                return alloy
            }
        }
        return null
    }

    private fun building(village: Village, id: String): Boolean {
        val index = Content.buildingById[id]?.index ?: return false
        return village.buildings.any { it.type == index }
    }
    private fun consume(map: MutableMap<String, Double>, id: String, amount: Double): Boolean {
        val have = map[id] ?: 0.0
        if (have + 1e-9 < amount) return false
        val left = have - amount
        if (left <= 1e-9) map.remove(id) else map[id] = left
        return true
    }
    private fun add(map: MutableMap<String, Double>, id: String, amount: Double) {
        if (amount > 0.0 && amount.isFinite()) map[id] = (map[id] ?: 0.0) + amount
    }

    fun tick(world: World, dt: Float = 8f) {
        if (!dt.isFinite() || dt <= 0f) return
        for (village in world.villages) {
            val s = stock(world, village.id)
            val smelter = building(village, "smelter") || building(village, "master_foundry")
            val forge = building(village, "forge") || building(village, "foundry") || building(village, "master_foundry")
            val foundry = building(village, "foundry") || building(village, "master_foundry")

            if (smelter && village.knows("bronze_working")) {
                refine(s, village, 29, "copper", 0.68)
                refine(s, village, 50, "tin", 0.62)
            }
            if (forge && village.knows("iron_working")) refine(s, village, 26, "iron", 0.72)
            if (foundry && village.knows("metallurgy_mastery")) {
                refine(s, village, 13, "aluminium", 0.52)
                refine(s, village, 28, "nickel", 0.60)
            }

            if (forge && village.wood >= 2 && s.charcoal < 8.0) {
                val batch = minOf(2.0, village.wood.toDouble(), dt / 8.0)
                village.wood -= batch.toInt()
                s.charcoal += batch * 0.5
            }

            if (smelter && village.knows("bronze_working")) {
                while ((s.refined["copper"] ?: 0.0) >= 3.0 && (s.refined["tin"] ?: 0.0) >= 1.0 && village.metal >= 4) {
                    consume(s.refined, "copper", 3.0); consume(s.refined, "tin", 1.0)
                    village.metal -= 4
                    add(s.alloys, "bronze", 4.0)
                }
            }
            if (foundry && village.knows("steel_working")) {
                while ((s.refined["iron"] ?: 0.0) >= 4.0 && s.charcoal >= 1.0 && village.metal >= 4) {
                    consume(s.refined, "iron", 4.0)
                    s.charcoal -= 1.0
                    village.metal -= 4
                    add(s.alloys, "steel", 3.5)
                }
            }
        }
    }

    private fun refine(s: Stock, village: Village, atomicNumber: Int, output: String, yield: Double) {
        val raw = s.raw[atomicNumber] ?: return
        if (raw < 1.0) return
        val batch = minOf(raw, 4.0)
        val left = raw - batch
        if (left <= 1e-9) s.raw.remove(atomicNumber) else s.raw[atomicNumber] = left
        val amount = batch * yield
        add(s.refined, output, amount)
        village.metal += amount.toInt()
    }

    fun save(dir: File, slot: String, world: World) {
        val snapshot = synchronized(state) { state[world]?.mapValues { (_, s) -> Stock(s.raw.toMutableMap(), s.refined.toMutableMap(), s.alloys.toMutableMap(), s.charcoal) } ?: emptyMap() }
        val target = File(dir, "$slot.metallurgy-v1")
        if (snapshot.isEmpty()) { target.delete(); return }
        val temp = File(dir, "$slot.metallurgy-v1.tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(temp))).use { out ->
            out.writeInt(VERSION); out.writeInt(snapshot.size)
            for ((id, s) in snapshot) {
                out.writeInt(id); out.writeDouble(s.charcoal)
                out.writeInt(s.raw.size); for ((z, amount) in s.raw) { out.writeInt(z); out.writeDouble(amount) }
                out.writeInt(s.refined.size); for ((name, amount) in s.refined) { out.writeUTF(name); out.writeDouble(amount) }
                out.writeInt(s.alloys.size); for ((name, amount) in s.alloys) { out.writeUTF(name); out.writeDouble(amount) }
            }
        }
        try { Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
        catch (_: Exception) { if (!temp.renameTo(target)) { temp.delete(); throw IOException("Could not save metallurgy data") } }
    }

    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.metallurgy-v1")
        if (!file.isFile) return
        runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { input ->
                require(input.readInt() == VERSION)
                val count = input.readInt(); require(count in 0..10000)
                val restored = HashMap<Int, Stock>()
                repeat(count) {
                    val id = input.readInt(); val charcoal = input.readDouble()
                    require(id > 0 && charcoal.isFinite() && charcoal >= 0.0)
                    val rawCount = input.readInt(); require(rawCount in 0..118)
                    val raw = HashMap<Int, Double>()
                    repeat(rawCount) { val z=input.readInt(); val n=input.readDouble(); require(z in 1..118 && n.isFinite() && n >= 0.0); raw[z]=n }
                    fun readNamed(): MutableMap<String, Double> {
                        val n = input.readInt(); require(n in 0..128)
                        val map = HashMap<String, Double>()
                        repeat(n) { val key=input.readUTF(); val amount=input.readDouble(); require(key.isNotBlank() && amount.isFinite() && amount >= 0.0); map[key]=amount }
                        return map
                    }
                    restored[id] = Stock(raw, readNamed(), readNamed(), charcoal)
                }
                synchronized(state) { state[world] = restored }
            }
        }.onFailure { file.delete() }
    }
}
