package com.luokai.luoworldbox.core

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.WeakHashMap
import kotlin.math.abs

/** Persistent culture, language and religion groups. */
class IdentityGroup(
    val id: Int,
    val kind: Int,
    var name: String,
    val speciesId: Int,
    val foundedYear: Int,
    val founderVillageId: Int,
    var element: Int = -1
) {
    val members = LinkedHashSet<Int>()
    var warlike: Float = 0.5f
    var scholarly: Float = 0.5f
    var spiritual: Float = 0.5f
    var mercantile: Float = 0.5f
    var conversions: Int = 0
    var splits: Int = 0
}

class IdentityPerson(
    val creatureId: Int,
    var name: String,
    var cultureId: Int = -1,
    var languageId: Int = -1,
    var religionId: Int = -1
)

private class IdentityState {
    var nextGroupId: Int = 1
    val groups = LinkedHashMap<Int, IdentityGroup>()
    val people = HashMap<Int, IdentityPerson>()
    val cultureSplitVillages = HashSet<Int>()
    val languageSplitVillages = HashSet<Int>()
}

/**
 * Identities are independent of the serialized World/Creature graph.
 * New identities spread through settlement life and are stored in a versioned sidecar.
 */
object IdentitySystems {
    const val CULTURE = 0
    const val LANGUAGE = 1
    const val RELIGION = 2
    private const val MAGIC = 0x4C574249 // "LWBI"
    private const val VERSION = 1
    private val states = WeakHashMap<World, IdentityState>()

    @Synchronized
    private fun state(world: World): IdentityState =
        states.getOrPut(world) { IdentityState() }

    private fun newGroup(
        s: IdentityState,
        world: World,
        kind: Int,
        speciesId: Int,
        village: Village? = null,
        element: Int = -1
    ): IdentityGroup {
        val id = s.nextGroupId++
        val word = Names.make(world.rnd, 2)
        val name = when (kind) {
            CULTURE -> "$word Culture"
            LANGUAGE -> "$word Tongue"
            else -> "$word Faith"
        }
        val g = IdentityGroup(id, kind, name, speciesId, world.year, village?.id ?: -1, element)
        if (village != null) {
            g.warlike = village.warlike
            g.scholarly = village.scholarly
            g.spiritual = village.spiritual
            g.mercantile = village.mercantile
        }
        s.groups[id] = g
        return g
    }

    private fun defaultGroup(s: IdentityState, world: World, kind: Int, speciesId: Int): IdentityGroup =
        s.groups.values.firstOrNull {
            it.kind == kind && it.speciesId == speciesId && it.founderVillageId < 0
        } ?: newGroup(s, world, kind, speciesId)

    private fun identityId(p: IdentityPerson, kind: Int): Int = when (kind) {
        CULTURE -> p.cultureId
        LANGUAGE -> p.languageId
        else -> p.religionId
    }

    private fun assign(s: IdentityState, p: IdentityPerson, kind: Int, newId: Int) {
        val oldId = identityId(p, kind)
        if (oldId == newId) return
        s.groups[oldId]?.members?.remove(p.creatureId)
        when (kind) {
            CULTURE -> p.cultureId = newId
            LANGUAGE -> p.languageId = newId
            else -> p.religionId = newId
        }
        if (newId >= 0) s.groups[newId]?.members?.add(p.creatureId)
    }

    private fun ensurePerson(s: IdentityState, creature: Creature): IdentityPerson =
        s.people.getOrPut(creature.id) {
            IdentityPerson(creature.id, creature.name.ifBlank { creature.sp.name })
        }

    @Synchronized
    fun onSpawn(world: World, creature: Creature) {
        if (creature.sp.kind != Kind.SAPIENT) return
        val s = state(world)
        val p = ensurePerson(s, creature)
        if (p.cultureId >= 0 && p.languageId >= 0) return

        // A new arrival near an established population inherits its local identity.
        val nearby = world.creatures.asSequence()
            .filter { it.alive && it.id != creature.id && it.spId == creature.spId }
            .minByOrNull { other ->
                val dx = other.x - creature.x
                val dy = other.y - creature.y
                dx * dx + dy * dy
            }?.takeIf { other ->
                val dx = other.x - creature.x
                val dy = other.y - creature.y
                dx * dx + dy * dy <= 50f * 50f
            }
        val source = nearby?.let { s.people[it.id] }
        if (p.cultureId < 0) {
            val id = source?.cultureId?.takeIf { it >= 0 }
                ?: defaultGroup(s, world, CULTURE, creature.spId).id
            assign(s, p, CULTURE, id)
        }
        if (p.languageId < 0) {
            val id = source?.languageId?.takeIf { it >= 0 }
                ?: defaultGroup(s, world, LANGUAGE, creature.spId).id
            assign(s, p, LANGUAGE, id)
        }
        if (p.religionId < 0 && source?.religionId != null && source.religionId >= 0) {
            assign(s, p, RELIGION, source.religionId)
        }
    }

    @Synchronized
    fun onBirth(world: World, child: Creature, mother: Creature, father: Creature) {
        onSpawn(world, child)
        onSpawn(world, mother)
        onSpawn(world, father)
        val s = state(world)
        val baby = ensurePerson(s, child)
        val m = s.people[mother.id] ?: return
        val f = s.people[father.id]
        assign(s, baby, CULTURE, if (m.cultureId >= 0) m.cultureId else f?.cultureId ?: -1)
        assign(s, baby, LANGUAGE, if (m.languageId >= 0) m.languageId else f?.languageId ?: -1)
        val religion = if (m.religionId >= 0) m.religionId else f?.religionId ?: -1
        assign(s, baby, RELIGION, religion)
    }

    private fun dominant(residents: List<Creature>, s: IdentityState, kind: Int): Int {
        val counts = HashMap<Int, Int>()
        for (c in residents) {
            val p = s.people[c.id] ?: continue
            val id = identityId(p, kind)
            if (id >= 0) counts[id] = (counts[id] ?: 0) + 1
        }
        return counts.maxByOrNull { it.value }?.key ?: -1
    }

    private fun moveFraction(
        residents: List<Creature>,
        s: IdentityState,
        kind: Int,
        groupId: Int,
        count: Int
    ) {
        var moved = 0
        for (c in residents) {
            if (moved >= count) break
            val p = s.people[c.id] ?: continue
            if (identityId(p, kind) != groupId) {
                assign(s, p, kind, groupId)
                moved++
            }
        }
    }

    @Synchronized
    @Synchronized
    fun tick(world: World) {
        val s = state(world)
        val byVillage = HashMap<Int, ArrayList<Creature>>()
        for (c in world.creatures) {
            if (!c.alive || c.sp.kind != Kind.SAPIENT || c.villageId < 0) continue
            if (!s.people.containsKey(c.id)) onSpawn(world, c)
            byVillage.getOrPut(c.villageId) { ArrayList() }.add(c)
        }

        for (v in world.villages) {
            val residents = byVillage[v.id] ?: continue
            if (residents.size < 2) continue

            val cultureId = dominant(residents, s, CULTURE)
            val culture = s.groups[cultureId]
            if (culture != null) {
                culture.warlike += (v.warlike - culture.warlike) * 0.012f
                culture.scholarly += (v.scholarly - culture.scholarly) * 0.012f
                culture.spiritual += (v.spiritual - culture.spiritual) * 0.012f
                culture.mercantile += (v.mercantile - culture.mercantile) * 0.012f
                val conversionChance = 0.0025f + v.scholarly.coerceIn(0f, 1f) * 0.004f
                for (c in residents) {
                    val p = s.people[c.id] ?: continue
                    if (p.cultureId != cultureId && world.rnd.nextFloat() < conversionChance) {
                        assign(s, p, CULTURE, cultureId)
                        culture.conversions++
                    }
                }

                val divergence = abs(v.warlike - culture.warlike) +
                    abs(v.scholarly - culture.scholarly) +
                    abs(v.spiritual - culture.spiritual) +
                    abs(v.mercantile - culture.mercantile)
                if (residents.size >= 30 && v.id !in s.cultureSplitVillages &&
                    divergence > 0.9f && world.rnd.nextFloat() < 0.08f) {
                    val split = newGroup(s, world, CULTURE, v.speciesId, v)
                    moveFraction(residents, s, CULTURE, split.id, maxOf(2, residents.size / 4))
                    culture.splits++
                    split.splits++
                    s.cultureSplitVillages.add(v.id)
                    world.log("A distinct culture, ${split.name}, emerged in ${v.name}")
                }
            }

            val languageId = dominant(residents, s, LANGUAGE)
            val language = s.groups[languageId]
            if (language != null) {
                val conversionChance = 0.002f + v.mercantile.coerceIn(0f, 1f) * 0.005f
                for (c in residents) {
                    val p = s.people[c.id] ?: continue
                    if (p.languageId != languageId && world.rnd.nextFloat() < conversionChance) {
                        assign(s, p, LANGUAGE, languageId)
                        language.conversions++
                    }
                }
                if (residents.size >= 30 && v.id !in s.languageSplitVillages && world.year - language.foundedYear >= 40) {
                    var nearest = Float.MAX_VALUE
                    for (other in world.villages) {
                        if (other.id == v.id || other.speciesId != v.speciesId) continue
                        val dx = other.cx - v.cx
                        val dy = other.cy - v.cy
                        nearest = minOf(nearest, dx * dx + dy * dy)
                    }
                    if (nearest > 80f * 80f && world.rnd.nextFloat() < 0.04f) {
                        val split = newGroup(s, world, LANGUAGE, v.speciesId, v)
                        moveFraction(residents, s, LANGUAGE, split.id, maxOf(2, residents.size / 4))
                        language.splits++
                        split.splits++
                        s.languageSplitVillages.add(v.id)
                        world.log("A distinct language, ${split.name}, developed in ${v.name}")
                    }
                }
            }

            val religionId = dominant(residents, s, RELIGION)
            val priests = residents.filter { it.job == Job.PRIEST }
            if (religionId < 0 && v.faith >= 24f && (priests.isNotEmpty() || v.spiritual >= 0.8f)) {
                val sectElement = world.sects.firstOrNull { it.id == v.sectId }?.element ?: -1
                val element = if (sectElement in 0..8) sectElement else
                    residents.map { it.element }.filter { it in 0..8 }.groupingBy { it }.eachCount()
                        .maxByOrNull { it.value }?.key ?: world.rnd.nextInt(9)
                val religion = newGroup(s, world, RELIGION, v.speciesId, v, element)
                val founders = if (priests.isNotEmpty()) priests else residents.take(maxOf(1, residents.size / 4))
                for (c in founders) {
                    val p = s.people[c.id] ?: continue
                    assign(s, p, RELIGION, religion.id)
                }
                world.log("A new faith, ${religion.name}, arose in ${v.name}")
            } else if (religionId >= 0 && priests.isNotEmpty()) {
                val religion = s.groups[religionId]
                val conversionChance = 0.004f + v.spiritual.coerceIn(0f, 1f) * 0.012f
                for (c in residents) {
                    val p = s.people[c.id] ?: continue
                    if (p.religionId != religionId && world.rnd.nextFloat() < conversionChance) {
                        assign(s, p, RELIGION, religionId)
                        if (religion != null) religion.conversions++
                    }
                }
            }
        }
    }

    @Synchronized
    fun kingdomWarlike(world: World, kingdomId: Int): Float? {
        val s = state(world)
        var total = 0f
        var count = 0
        for (c in world.creatures) {
            if (!c.alive || c.sp.kind != Kind.SAPIENT || c.kingdomId != kingdomId) continue
            val person = s.people[c.id] ?: continue
            val culture = s.groups[person.cultureId] ?: continue
            total += culture.warlike
            count++
        }
        return if (count == 0) null else total / count
    }

    @Synchronized
    fun groups(world: World, kind: Int): List<IdentityGroup> =
        state(world).groups.values.filter { it.kind == kind }.sortedByDescending { it.members.size }.toList()

    @Synchronized
    fun group(world: World, id: Int): IdentityGroup? = state(world).groups[id]

    @Synchronized
    fun people(world: World, groupId: Int): List<IdentityPerson> {
        val s = state(world)
        val group = s.groups[groupId] ?: return emptyList()
        return group.members.mapNotNull { s.people[it] }.toList()
    }

    private fun fingerprint(world: World): String = listOf(
        world.seed, world.w, world.h, world.year, world.time.toBits(),
        world.totalDeaths, world.creatures.size, world.villages.size, world.kingdoms.size
    ).joinToString(":")

    @Synchronized
    fun save(dir: File, slot: String, world: World) {
        if (!dir.exists() && !dir.mkdirs()) throw java.io.IOException("Could not create save directory")
        val s = state(world)
        for (c in world.creatures) if (c.alive && c.sp.kind == Kind.SAPIENT && !s.people.containsKey(c.id)) onSpawn(world, c)
        val tmp = File(dir, "$slot.identity.tmp")
        val dst = File(dir, "$slot.identity")
        try {
            DataOutputStream(BufferedOutputStream(tmp.outputStream())).use { out ->
                out.writeInt(MAGIC)
                out.writeInt(VERSION)
                out.writeUTF(fingerprint(world))
                out.writeInt(s.nextGroupId)
                out.writeInt(s.groups.size)
                for (g in s.groups.values) {
                    out.writeInt(g.id); out.writeInt(g.kind); out.writeUTF(g.name)
                    out.writeInt(g.speciesId); out.writeInt(g.foundedYear); out.writeInt(g.founderVillageId)
                    out.writeInt(g.element)
                    out.writeFloat(g.warlike); out.writeFloat(g.scholarly)
                    out.writeFloat(g.spiritual); out.writeFloat(g.mercantile)
                    out.writeInt(g.conversions); out.writeInt(g.splits)
                    out.writeInt(g.members.size)
                    for (member in g.members) out.writeInt(member)
                }
                out.writeInt(s.people.size)
                for (p in s.people.values) {
                    out.writeInt(p.creatureId); out.writeUTF(p.name); out.writeInt(p.cultureId)
                    out.writeInt(p.languageId); out.writeInt(p.religionId)
                }
                out.writeInt(s.cultureSplitVillages.size)
                for (id in s.cultureSplitVillages) out.writeInt(id)
                out.writeInt(s.languageSplitVillages.size)
                for (id in s.languageSplitVillages) out.writeInt(id)
            }
            try {
                Files.move(tmp.toPath(), dst.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }

    private fun read(file: File, world: World): IdentityState? = try {
        DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
            if (input.readInt() != MAGIC || input.readInt() != VERSION) return@use null
            if (input.readUTF() != fingerprint(world)) return@use null
            val s = IdentityState()
            s.nextGroupId = input.readInt().coerceAtLeast(1)
            val groupCount = input.readInt().coerceIn(0, 100000)
            repeat(groupCount) {
                val g = IdentityGroup(
                    input.readInt(), input.readInt(), input.readUTF(), input.readInt(),
                    input.readInt(), input.readInt(), input.readInt()
                )
                g.warlike = input.readFloat(); g.scholarly = input.readFloat()
                g.spiritual = input.readFloat(); g.mercantile = input.readFloat()
                g.conversions = input.readInt(); g.splits = input.readInt()
                val members = input.readInt().coerceIn(0, 1000000)
                repeat(members) { g.members.add(input.readInt()) }
                s.groups[g.id] = g
            }
            val peopleCount = input.readInt().coerceIn(0, 1000000)
            repeat(peopleCount) {
                val p = IdentityPerson(input.readInt(), input.readUTF(), input.readInt(), input.readInt(), input.readInt())
                s.people[p.creatureId] = p
            }
            val cultureSplits = input.readInt().coerceIn(0, 100000)
            repeat(cultureSplits) { s.cultureSplitVillages.add(input.readInt()) }
            val languageSplits = input.readInt().coerceIn(0, 100000)
            repeat(languageSplits) { s.languageSplitVillages.add(input.readInt()) }
            s
        }
    } catch (_: Exception) { null }

    @Synchronized
    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.identity")
        val s = if (file.exists()) read(file, world) ?: IdentityState() else IdentityState()
        states[world] = s
        for (c in world.creatures) if (c.alive && c.sp.kind == Kind.SAPIENT && !s.people.containsKey(c.id)) onSpawn(world, c)
    }
}
