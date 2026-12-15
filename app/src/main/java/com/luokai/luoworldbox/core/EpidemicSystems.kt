package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.Content
import java.io.*
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.floor

/**
 * Lightweight civilization-scale epidemiology.
 *
 * Respiratory and waterborne illnesses are independent of the fantasy zombie curse
 * (Creature.infected). Disease state is persisted in a sidecar so legacy World and
 * Creature serialization layouts remain untouched.
 */
object EpidemicSystems {
    private const val VERSION = 1
    private const val CELL_SIZE = 4f
    private const val RESPIRATORY = 1
    private const val WATERBORNE = 2

    private data class Case(
        var type: Int,
        var incubation: Float,
        var remaining: Float,
        var severity: Float,
        var immunity: Float = 0f
    )

    private val cases = Collections.synchronizedMap(WeakHashMap<World, HashMap<Int, Case>>())

    private fun state(world: World) = synchronized(cases) { cases.getOrPut(world) { HashMap() } }
    private fun keyCell(x: Int, y: Int): Long = (x.toLong() shl 32) xor (y.toLong() and 0xffffffffL)

    private fun building(village: Village, id: String): Boolean {
        val index = Content.buildingById[id]?.index ?: return false
        return village.buildings.any { it.type == index }
    }

    /** Lower values mean better public-health protection. */
    fun sanitationRisk(world: World, village: Village, waterborne: Boolean = false): Float {
        var risk = when {
            village.knows("sanitation") -> 0.42f
            village.knows("sanitation_early") -> 0.72f
            else -> 1f
        }
        if (building(village, "public_baths")) risk *= if (waterborne) 0.72f else 0.86f
        if (building(village, "well")) risk *= if (waterborne) 0.72f else 0.94f
        if (building(village, "aqueduct_arch")) risk *= if (waterborne) 0.68f else 0.9f
        if (building(village, "hospital")) risk *= 0.88f
        if (village.knows("public_health")) risk *= 0.78f
        return risk.coerceIn(0.12f, 1f)
    }

    /** Internal state inspection is useful for deterministic simulation tests and diagnostics. */
    fun isSick(world: World, creatureId: Int): Boolean =
        synchronized(cases) { cases[world]?.get(creatureId)?.let { it.remaining > 0f } ?: false }

    fun immunityRemaining(world: World, creatureId: Int): Float =
        synchronized(cases) { cases[world]?.get(creatureId)?.immunity ?: 0f }

    fun healthStatus(world: World, creatureId: Int): String =
        synchronized(cases) {
            val c = cases[world]?.get(creatureId) ?: return@synchronized "Healthy"
            when {
                c.remaining > 0f && c.incubation > 0f ->
                    "Incubating ${if (c.type == WATERBORNE) "waterborne" else "respiratory"} illness"
                c.remaining > 0f ->
                    "Infectious ${if (c.type == WATERBORNE) "waterborne" else "respiratory"} illness"
                c.immunity > 0f -> "Recovered · temporary immunity"
                else -> "Healthy"
            }
        }

    fun activeCaseCount(world: World): Int =
        synchronized(cases) { cases[world]?.values?.count { it.remaining > 0f } ?: 0 }

    internal fun seedCase(world: World, creature: Creature, waterborne: Boolean = false,
                          incubation: Float = 0f, duration: Float = 64f, severity: Float = 0.65f) {
        if (!creature.alive || creature.sp.kind != Kind.SAPIENT || creature.infected >= 0f) return
        state(world)[creature.id] = Case(
            if (waterborne) WATERBORNE else RESPIRATORY,
            incubation.coerceIn(0f, 120f),
            duration.coerceIn(8f, 240f),
            severity.coerceIn(0.1f, 1f)
        )
    }

    private fun mix(value: Long): Long {
        var z = value
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    private fun roll(world: World, sourceId: Int, targetId: Int, tick: Long): Float {
        val bits = mix(world.seed xor (sourceId.toLong() shl 32) xor targetId.toLong() xor tick)
        return ((bits ushr 40) and 0xFFFFFFL).toFloat() / 16777216f
    }

    /** Advances cases, transmission and natural outbreaks in bounded O(creatures + contacts). */
    fun tick(world: World, dt: Float = 8f) {
        if (!dt.isFinite() || dt <= 0f) return
        val records = state(world)
        val aliveIds = HashSet<Int>(world.creatures.size)
        val villagePopulation = HashMap<Int, Int>()
        val villageById = world.villages.associateBy { it.id }
        val sapientsByVillage = HashMap<Int, MutableList<Creature>>()
        val creatureById = HashMap<Int, Creature>()
        val sapients = ArrayList<Creature>()
        for (creature in world.creatures) {
            if (!creature.alive || creature.sp.kind != Kind.SAPIENT || creature.infected >= 0f) continue
            aliveIds.add(creature.id)
            sapients.add(creature)
            creatureById[creature.id] = creature
            if (creature.villageId > 0) {
                villagePopulation[creature.villageId] = (villagePopulation[creature.villageId] ?: 0) + 1
                sapientsByVillage.getOrPut(creature.villageId) { ArrayList() }.add(creature)
            }
        }

        // Expire old records and progress existing illnesses. Immunity remains after recovery.
        val iterator = records.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in aliveIds) {
                iterator.remove()
                continue
            }
            val c = entry.value
            if (c.immunity > 0f) c.immunity = (c.immunity - dt).coerceAtLeast(0f)
            if (c.remaining > 0f) {
                if (c.incubation > 0f) {
                    c.incubation = (c.incubation - dt).coerceAtLeast(0f)
                } else {
                    val creature = creatureById[entry.key]
                    if (creature != null) {
                        val vulnerability = (1.15f - creature.hp / creature.maxHp.coerceAtLeast(1f) * 0.3f)
                            .coerceIn(0.8f, 1.15f)
                        val sanitation = villageById[creature.villageId]?.let {
                            sanitationRisk(world, it, c.type == WATERBORNE)
                        } ?: 1f
                        val damage = creature.maxHp * 0.0032f * c.severity * vulnerability *
                            (0.82f + sanitation * 0.18f) * dt
                        creature.hp = (creature.hp - damage).coerceAtLeast(0f)
                        if (creature.hp <= 0f) world.kill(creature)
                    }
                    c.remaining = (c.remaining - dt).coerceAtLeast(0f)
                    if (c.remaining <= 0f && c.immunity <= 0f) c.immunity = 96f
                }
            } else if (c.immunity <= 0f) {
                iterator.remove()
            }
        }

        // Build a spatial hash once. Each contagious creature only checks adjacent cells.
        val buckets = HashMap<Long, MutableList<Creature>>()
        for (creature in sapients) {
            if (!creature.alive) continue
            val cx = floor(creature.x / CELL_SIZE).toInt()
            val cy = floor(creature.y / CELL_SIZE).toInt()
            buckets.getOrPut(keyCell(cx, cy)) { ArrayList() }.add(creature)
        }
        val tickIndex = (world.time / dt.coerceAtLeast(1f)).toLong()
        for (source in sapients) {
            if (!source.alive) continue
            val infection = records[source.id] ?: continue
            if (infection.remaining <= 0f || infection.incubation > 0f) continue
            val sx = floor(source.x / CELL_SIZE).toInt()
            val sy = floor(source.y / CELL_SIZE).toInt()
            for (oy in -1..1) for (ox in -1..1) {
                val nearby = buckets[keyCell(sx + ox, sy + oy)] ?: continue
                for (target in nearby) {
                    if (target.id == source.id || !target.alive) continue
                    val dx = target.x - source.x
                    val dy = target.y - source.y
                    if (dx * dx + dy * dy > 16f) continue
                    val existing = records[target.id]
                    if (existing != null && (existing.remaining > 0f || existing.immunity > 0f)) continue
                    val village = villageById[target.villageId]
                    val risk = village?.let { sanitationRisk(world, it, infection.type == WATERBORNE) } ?: 1f
                    val diseaseFactor = if (infection.type == WATERBORNE) 0.72f else 1f
                    val chance = (0.045f * (dt / 8f).coerceIn(0f, 2f) * risk * diseaseFactor)
                        .coerceIn(0f, 0.18f)
                    if (roll(world, source.id, target.id, tickIndex) < chance) {
                        records[target.id] = Case(
                            infection.type,
                            8f + roll(world, target.id, source.id, tickIndex + 17L) * 24f,
                            48f + roll(world, source.id, target.id, tickIndex + 31L) * 48f,
                            (0.3f + roll(world, target.id, source.id, tickIndex + 47L) * 0.55f)
                        )
                    }
                }
            }
        }

        // Rare natural introductions: crowded, unsanitary settlements face higher risk.
        for (village in world.villages) {
            val population = villagePopulation[village.id] ?: 0
            if (population < 12) continue
            val residents = sapientsByVillage[village.id] ?: continue
            val hasActiveCase = residents.any { c ->
                records[c.id]?.let { it.remaining > 0f } == true
            }
            if (hasActiveCase) continue
            val risk = sanitationRisk(world, village, waterborne = true)
            val chance = (0.000018f * dt * (population / 12f).coerceAtMost(8f) * risk)
                .coerceAtMost(0.002f)
            val candidate = residents.firstOrNull { records[it.id]?.immunity?.let { v -> v > 0f } != true }
                ?: continue
            if (roll(world, village.id, candidate.id, tickIndex xor 0x5A5AL) < chance) {
                val waterborne = !village.knows("sanitation") && !building(village, "well")
                seedCase(world, candidate, waterborne, 12f, 64f, 0.55f)
                world.log(if (waterborne) {
                    "${village.name} is facing a waterborne illness. Clean water and sanitation can limit its spread."
                } else {
                    "${village.name} is facing a respiratory illness. Clinics and public health measures can help."
                })
            }
        }
    }

    fun save(dir: File, slot: String, world: World) {
        val snapshot = synchronized(cases) {
            cases[world]?.mapValues { (_, c) -> c.copy() } ?: emptyMap()
        }
        val target = File(dir, "$slot.epidemics-v1")
        if (snapshot.isEmpty()) { target.delete(); return }
        val temp = File(dir, "$slot.epidemics-v1.tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(temp))).use { out ->
            out.writeInt(VERSION)
            out.writeInt(snapshot.size)
            for ((id, c) in snapshot) {
                out.writeInt(id)
                out.writeInt(c.type)
                out.writeFloat(c.incubation)
                out.writeFloat(c.remaining)
                out.writeFloat(c.severity)
                out.writeFloat(c.immunity)
            }
        }
        try { Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
        catch (_: Exception) {
            if (!temp.renameTo(target)) {
                temp.delete()
                throw IOException("Could not save epidemic state")
            }
        }
    }

    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.epidemics-v1")
        if (!file.isFile) return
        runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { input ->
                require(input.readInt() == VERSION)
                val count = input.readInt()
                require(count in 0..200000)
                val restored = HashMap<Int, Case>(count)
                repeat(count) {
                    val id = input.readInt()
                    val type = input.readInt()
                    val incubation = input.readFloat()
                    val remaining = input.readFloat()
                    val severity = input.readFloat()
                    val immunity = input.readFloat()
                    require(id > 0 && type in RESPIRATORY..WATERBORNE &&
                        incubation.isFinite() && incubation in 0f..120f &&
                        remaining.isFinite() && remaining in 0f..240f &&
                        severity.isFinite() && severity in 0.1f..1f &&
                        immunity.isFinite() && immunity in 0f..240f)
                    restored[id] = Case(type, incubation, remaining, severity, immunity)
                }
                synchronized(cases) { cases[world] = restored }
            }
        }.onFailure { file.delete() }
    }
}
