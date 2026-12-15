package com.luokai.luoworldbox.core

import java.io.*
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Collections
import java.util.WeakHashMap
import com.luokai.luoworldbox.core.civ.Content

/**
 * Civilization medical supply chains. Medicines are produced and consumed by settlements;
 * this deliberately does not expose a player crafting or treatment interface.
 *
 * Inventory is stored in a sidecar to preserve Java-serialized World/Village compatibility.
 */
object MedicalSystems {
    private const val VERSION = 1
    private const val MAX_STOCK = 80.0
    private data class Stock(var herbal: Double = 0.0, var advanced: Double = 0.0)
    private val state = Collections.synchronizedMap(WeakHashMap<World, HashMap<Int, Stock>>())

    private fun stocks(world: World) = synchronized(state) { state.getOrPut(world) { HashMap() } }
    private fun stock(world: World, villageId: Int) = stocks(world).getOrPut(villageId) { Stock() }

    fun herbalMedicine(world: World, villageId: Int): Double =
        stock(world, villageId).herbal.coerceIn(0.0, MAX_STOCK)

    fun advancedMedicine(world: World, villageId: Int): Double =
        stock(world, villageId).advanced.coerceIn(0.0, MAX_STOCK)

    fun addHerbalMedicine(world: World, villageId: Int, amount: Double) {
        if (villageId <= 0 || !amount.isFinite() || amount <= 0.0) return
        val s = stock(world, villageId)
        s.herbal = (s.herbal + amount).coerceAtMost(MAX_STOCK)
    }

    fun addAdvancedMedicine(world: World, villageId: Int, amount: Double) {
        if (villageId <= 0 || !amount.isFinite() || amount <= 0.0) return
        val s = stock(world, villageId)
        s.advanced = (s.advanced + amount).coerceAtMost(MAX_STOCK)
    }

    private fun hasBuilding(village: Village, id: String): Boolean {
        val index = Content.buildingById[id]?.index ?: return false
        return village.buildings.any { it.type == index }
    }

    /** Eight-second cadence: sustainable herbal production, then finite sulfur-based medicine. */
    fun tick(world: World, dt: Float = 8f) {
        if (!dt.isFinite() || dt <= 0f) return
        val batches = (dt / 8f).toInt().coerceIn(0, 4)
        if (batches == 0) return
        for (village in world.villages) {
            val clinic = hasBuilding(village, "clinic")
            val apothecary = hasBuilding(village, "apothecary")
            val hospital = hasBuilding(village, "hospital")
            val medicineTech = village.knows("medicine")
            val advancedTech = village.knows("advanced_medicine") || village.knows("antibiotics")

            repeat(batches) {
                val s = stock(world, village.id)
                if ((clinic || apothecary) && medicineTech && s.herbal < MAX_STOCK &&
                    village.food >= 0.12f && village.wood >= 1) {
                    village.food -= 0.12f
                    village.wood -= 1
                    s.herbal = (s.herbal + 0.45).coerceAtMost(MAX_STOCK)
                }
                if ((apothecary || hospital) && advancedTech && s.advanced < MAX_STOCK &&
                    s.herbal >= 0.8 && MetallurgySystems.consumeRawOre(world, village.id, 16, 0.1)) {
                    s.herbal -= 0.8
                    s.advanced = (s.advanced + 0.35).coerceAtMost(MAX_STOCK)
                }
            }
        }

        // Group in one pass: O(creatures + villages), with a strict per-settlement treatment cap.
        val patients = HashMap<Int, MutableList<Creature>>()
        for (creature in world.creatures) {
            if (!creature.alive || creature.inside || creature.sp.kind != Kind.SAPIENT ||
                creature.villageId <= 0 || creature.infected >= 0f || creature.burning > 0f) continue
            if (creature.hp < creature.maxHp * 0.92f) {
                patients.getOrPut(creature.villageId) { ArrayList() }.add(creature)
            }
        }
        for (village in world.villages) {
            val list = patients[village.id] ?: continue
            val clinic = hasBuilding(village, "clinic")
            val hospital = hasBuilding(village, "hospital")
            val s = stock(world, village.id)
            if (!clinic && !hospital) continue
            var treated = 0
            // Lowest health ratio first; never instantly restore full health.
            list.sortBy { it.hp / it.maxHp.coerceAtLeast(1f) }
            for (patient in list) {
                if (treated >= 12) break
                if (hospital && village.knows("antibiotics") && s.advanced >= 0.2) {
                    s.advanced -= 0.2
                    patient.hp = (patient.hp + patient.maxHp * 0.18f).coerceAtMost(patient.maxHp)
                    treated++
                } else if (clinic && village.knows("medicine") && s.herbal >= 0.25) {
                    s.herbal -= 0.25
                    patient.hp = (patient.hp + minOf(6f, patient.maxHp * 0.12f)).coerceAtMost(patient.maxHp)
                    treated++
                }
            }
        }
    }

    fun save(dir: File, slot: String, world: World) {
        val snapshot = synchronized(state) { state[world]?.mapValues { (_, s) -> Stock(s.herbal, s.advanced) } ?: emptyMap() }
        val target = File(dir, "$slot.medical-v1")
        if (snapshot.isEmpty()) { target.delete(); return }
        val temp = File(dir, "$slot.medical-v1.tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(temp))).use { out ->
            out.writeInt(VERSION)
            out.writeInt(snapshot.size)
            for ((id, s) in snapshot) {
                out.writeInt(id)
                out.writeDouble(s.herbal)
                out.writeDouble(s.advanced)
            }
        }
        try { Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
        catch (_: Exception) {
            if (!temp.renameTo(target)) {
                temp.delete()
                throw IOException("Could not save medical inventory")
            }
        }
    }

    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.medical-v1")
        if (!file.isFile) return
        runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { input ->
                require(input.readInt() == VERSION)
                val count = input.readInt()
                require(count in 0..10000)
                val restored = HashMap<Int, Stock>()
                repeat(count) {
                    val id = input.readInt()
                    val herbal = input.readDouble()
                    val advanced = input.readDouble()
                    require(id > 0 && herbal.isFinite() && herbal in 0.0..MAX_STOCK &&
                        advanced.isFinite() && advanced in 0.0..MAX_STOCK)
                    restored[id] = Stock(herbal, advanced)
                }
                synchronized(state) { state[world] = restored }
            }
        }.onFailure { file.delete() }
    }
}
