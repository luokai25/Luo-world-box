package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.ChemicalElements
import com.luokai.luoworldbox.core.civ.Content
import java.io.*
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.abs

data class ScientificElementProgress(val atomicNumber: Int, val progress: Float, val discovered: Boolean)
data class ScientificDiscovery(val villageId: Int, val atomicNumber: Int, val year: Int)

/**
 * Independent, persistent chemistry knowledge for each settlement.
 * Research is local: nearby geology, mining, scholarly population and scientific buildings
 * determine which elements can be investigated. Knowledge can diffuse through trade/kingdoms.
 * Stored in a sidecar so legacy World/Village serialized layouts remain untouched.
 */
object ScientificDiscoverySystems {
    private const val VERSION = 1
    private data class Record(val discovered: BitSetCompat, val progress: FloatArray)
    private class BitSetCompat {
        private val bits = BooleanArray(119)
        operator fun get(n: Int) = n in 1..118 && bits[n]
        operator fun set(n: Int, value: Boolean) { if (n in 1..118) bits[n] = value }
        fun copy() = BitSetCompat().also { for (n in 1..118) it[n] = this[n] }
        fun indices() = (1..118).filter { bits[it] }
    }
    private val state = Collections.synchronizedMap(WeakHashMap<World, HashMap<Int, Record>>())

    private fun records(world: World): HashMap<Int, Record> =
        synchronized(state) { state.getOrPut(world) { HashMap() } }

    private fun record(world: World, village: Village): Record =
        records(world).getOrPut(village.id) { Record(BitSetCompat(), FloatArray(119)) }

    fun hasDiscovered(world: World, villageId: Int, atomicNumber: Int): Boolean {
        if (atomicNumber !in 1..118) return false
        val v = world.villages.firstOrNull { it.id == villageId } ?: return false
        return record(world, v).discovered[atomicNumber]
    }

    fun discoveries(world: World, villageId: Int): List<Int> {
        val v = world.villages.firstOrNull { it.id == villageId } ?: return emptyList()
        return record(world, v).discovered.indices()
    }

    fun progress(world: World, villageId: Int, atomicNumber: Int): Float {
        if (atomicNumber !in 1..118) return 0f
        val v = world.villages.firstOrNull { it.id == villageId } ?: return 0f
        val r = record(world, v)
        return if (r.discovered[atomicNumber]) 1f else r.progress[atomicNumber].coerceIn(0f, 1f)
    }

    /** Called at the existing slow civilization cadence, never once per rendered frame. */
    fun tick(world: World, dt: Float = 8f) {
        if (dt <= 0f || !dt.isFinite()) return
        val all = records(world)
        val byId = world.villages.associateBy { it.id }
        all.keys.retainAll(byId.keys)
        for (village in world.villages) {
            if (village.pop < 3) continue
            val hasLab = village.buildings.any { it.type in ContentBuildingIds.LABS }
            val hasLibrary = village.buildings.any { it.type in ContentBuildingIds.LIBRARIES }
            val hasSchool = village.buildings.any { it.type in ContentBuildingIds.SCHOOLS }
            val scholarly = village.scholarly.coerceIn(0f, 2f)
            val facility = when {
                hasLab -> 2.4f
                hasLibrary || hasSchool -> 1.25f
                else -> 0.32f
            }
            val r = record(world, village)
            val x = village.cx.toInt().coerceIn(0, world.w - 1)
            val y = village.cy.toInt().coerceIn(0, world.h - 1)
            val nearby = ArrayList<Int>(8)
            for (dy in -5..5 step 2) for (dx in -5..5 step 2) {
                val sx = (x + dx).coerceIn(0, world.w - 1)
                val sy = (y + dy).coerceIn(0, world.h - 1)
                for (sample in world.chemicalSampleAt(sx, sy).elements) {
                    if (sample.atomicNumber in 1..118 && sample.concentration > 0.08f &&
                        sample.atomicNumber !in nearby) nearby.add(sample.atomicNumber)
                }
            }
            // Basic elements can be learned from direct observation; rare metals require lab work.
            for (atomicNumber in nearby) {
                if (r.discovered[atomicNumber]) continue
                val isRare = atomicNumber in setOf(29, 30, 47, 58, 60, 64, 74, 78, 79, 90, 92)
                if (isRare && !hasLab && village.ore < 5) continue
                val base = (0.0012f + village.pop.coerceAtMost(120) * 0.000035f) *
                    (0.55f + scholarly * 0.7f) * facility
                val amount = base * dt * (if (isRare) 0.45f else 1f)
                r.progress[atomicNumber] = (r.progress[atomicNumber] + amount).coerceAtMost(1f)
                if (r.progress[atomicNumber] >= 1f) {
                    r.discovered[atomicNumber] = true
                    r.progress[atomicNumber] = 1f
                    val element = ChemicalElements.byAtomicNumber(atomicNumber)
                    val name = element?.name ?: "element $atomicNumber"
                    world.log("${village.name} discovered $name (Z=$atomicNumber)")
                }
            }
        }
        shareWithinKingdom(world)
    }

    private fun shareWithinKingdom(world: World) {
        // Spatial buckets avoid an O(villages²) scan on worlds with many settlements.
        val buckets = HashMap<Triple<Int, Int, Int>, MutableList<Village>>()
        for (v in world.villages) {
            if (v.kingdomId < 0) continue
            val cellX = (v.cx / 90f).toInt()
            val cellY = (v.cy / 90f).toInt()
            buckets.getOrPut(Triple(v.kingdomId, cellX, cellY)) { ArrayList() }.add(v)
        }
        for (a in world.villages) {
            if (a.kingdomId < 0) continue
            val ax = (a.cx / 90f).toInt()
            val ay = (a.cy / 90f).toInt()
            val ar = record(world, a)
            for (dy in -1..1) for (dx in -1..1) {
                val nearby = buckets[Triple(a.kingdomId, ax + dx, ay + dy)] ?: continue
                for (b in nearby) {
                    if (b.id <= a.id) continue
                    val distance = abs(a.cx - b.cx) + abs(a.cy - b.cy)
                    if (distance > 90f) continue
                    val br = record(world, b)
                    for (n in 1..118) {
                        if (ar.discovered[n] && !br.discovered[n]) {
                            br.progress[n] = (br.progress[n] + 0.025f).coerceAtMost(1f)
                            if (br.progress[n] >= 1f) br.discovered[n] = true
                        } else if (br.discovered[n] && !ar.discovered[n]) {
                            ar.progress[n] = (ar.progress[n] + 0.025f).coerceAtMost(1f)
                            if (ar.progress[n] >= 1f) ar.discovered[n] = true
                        }
                    }
                }
            }
        }
    }

    fun save(dir: File, slot: String, world: World) {
        val snapshot = synchronized(state) { state[world]?.mapValues { (_, r) -> r.discovered.copy() to r.progress.copyOf() } ?: emptyMap() }
        val file = File(dir, "$slot.chem-knowledge-v1")
        if (snapshot.isEmpty()) { file.delete(); return }
        val tmp = File(dir, "$slot.chem-knowledge-v1.tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { out ->
            out.writeInt(VERSION); out.writeInt(snapshot.size)
            for ((id, pair) in snapshot) {
                out.writeInt(id)
                for (n in 1..118) out.writeBoolean(pair.first[n])
                for (n in 1..118) out.writeFloat(pair.second[n])
            }
        }
        try { Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
        catch (_: Exception) { if (!tmp.renameTo(file)) { tmp.delete(); throw IOException("Could not save chemistry knowledge") } }
    }

    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.chem-knowledge-v1")
        if (!file.isFile) return
        runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { input ->
                require(input.readInt() == VERSION)
                val count = input.readInt()
                require(count in 0..10000)
                val restored = HashMap<Int, Record>()
                repeat(count) {
                    val id = input.readInt()
                    require(id > 0)
                    val bits = BitSetCompat()
                    for (n in 1..118) bits[n] = input.readBoolean()
                    val progress = FloatArray(119)
                    for (n in 1..118) {
                        progress[n] = input.readFloat()
                        require(progress[n].isFinite() && progress[n] in 0f..1f)
                    }
                    restored[id] = Record(bits, progress)
                }
                synchronized(state) { state[world] = restored }
            }
        }.onFailure { file.delete() }
    }

    private object ContentBuildingIds {
        val LABS = setOf(
            Content.buildingById["laboratory"]?.index ?: -1,
            Content.buildingById["research_campus"]?.index ?: -1,
            Content.buildingById["quantum_lab"]?.index ?: -1
        )
        val LIBRARIES = setOf(Content.buildingById["library"]?.index ?: -1,
            Content.buildingById["scriptorium"]?.index ?: -1)
        val SCHOOLS = setOf(Content.buildingById["school"]?.index ?: -1,
            Content.buildingById["university"]?.index ?: -1)
    }
}
