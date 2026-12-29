package com.luokai.luoworldbox.core

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.ObjectInputStream
import java.io.Serializable
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.WeakHashMap

/**
 * Persistent social records stored in a versioned sidecar.
 *
 * World and Creature remain untouched by this feature, preserving compatibility with
 * existing Java-serialized .sav files. The sidecar uses an explicit binary schema so
 * future genealogy/identity additions can be migrated deliberately.
 */
class MetaFamily(
    val id: Int,
    var name: String,
    val speciesId: Int,
    val foundedYear: Int,
    var founderA: Int,
    var founderB: Int
) : Serializable {
    val members = LinkedHashSet<Int>()
    var births: Int = 0
    var deaths: Int = 0
}

class MetaPerson(
    val creatureId: Int,
    var name: String,
    val speciesId: Int,
    var familyId: Int,
    val bornYear: Int,
    var motherId: Int = -1,
    var fatherId: Int = -1,
    var generation: Int = 0
) : Serializable {
    var deathYear: Int = -1
}

private class WorldMetaState : Serializable {
    var nextFamilyId: Int = 1
    val families = LinkedHashMap<Int, MetaFamily>()
    val people = HashMap<Int, MetaPerson>()
}

private class MetaEnvelope(val fingerprint: String, val state: WorldMetaState) : Serializable

object MetaSystems {
    private const val MAGIC = 0x4C57424D // "LWBM"
    private const val VERSION = 3
    private val states = WeakHashMap<World, WorldMetaState>()
    // Kept outside MetaPerson so legacy Java-serialized sidecars retain their class UID.
    private val partnerLinks = WeakHashMap<World, HashMap<Int, Int>>()

    @Synchronized
    private fun partnerMap(world: World): HashMap<Int, Int> =
        partnerLinks.getOrPut(world) { HashMap() }

    private fun restorePartnersFromParentRecords(world: World, s: WorldMetaState) {
        val links = HashMap<Int, Int>()
        for (child in s.people.values) {
            if (child.motherId >= 0 && child.fatherId >= 0) {
                links.putIfAbsent(child.motherId, child.fatherId)
                links.putIfAbsent(child.fatherId, child.motherId)
            }
        }
        partnerLinks[world] = links
    }

    @Synchronized
    private fun state(world: World): WorldMetaState =
        states.getOrPut(world) { WorldMetaState() }

    private fun register(s: WorldMetaState, world: World, creature: Creature): MetaPerson {
        s.people[creature.id]?.let { return it }
        val family = createFamily(s, world, creature, creature.id, -1)
        family.members.add(creature.id)
        val person = MetaPerson(creature.id, displayName(creature), creature.spId, family.id, world.year)
        s.people[creature.id] = person
        return person
    }

    private fun createFamily(
        s: WorldMetaState,
        world: World,
        creature: Creature,
        founderA: Int,
        founderB: Int
    ): MetaFamily {
        val id = s.nextFamilyId++
        val family = MetaFamily(
            id, "House of ${Names.make(world.rnd, 2)}", creature.spId, world.year, founderA, founderB
        )
        s.families[id] = family
        return family
    }

    private fun displayName(creature: Creature): String =
        creature.name.ifBlank { creature.sp.name }

    private fun moveToFamily(s: WorldMetaState, person: MetaPerson, family: MetaFamily) {
        if (person.familyId != family.id) {
            s.families[person.familyId]?.let { old ->
                old.members.remove(person.creatureId)
                if (old.members.isEmpty()) s.families.remove(old.id)
            }
            person.familyId = family.id
            family.members.add(person.creatureId)
        }
    }

    @Synchronized
    fun onSpawn(world: World, creature: Creature) {
        val s = state(world)
        register(s, world, creature)
    }

    /** Bind the original two settlers as the founders of one family. */
    @Synchronized
    fun pairFounders(world: World, first: Creature, second: Creature) {
        val s = state(world)
        val a = register(s, world, first)
        val b = register(s, world, second)
        if (a.familyId != b.familyId) {
            val family = createFamily(s, world, first, first.id, second.id)
            moveToFamily(s, a, family)
            moveToFamily(s, b, family)
        }
        partnerMap(world)[first.id] = second.id
        partnerMap(world)[second.id] = first.id
    }

    /** Children inherit their mother's house while retaining both parent links. */
    @Synchronized
    fun onBirth(world: World, child: Creature, mother: Creature, father: Creature) {
        val s = state(world)
        val childRecord = register(s, world, child)
        val motherRecord = register(s, world, mother)
        val fatherRecord = register(s, world, father)
        val family = s.families[motherRecord.familyId] ?: return
        moveToFamily(s, childRecord, family)
        childRecord.motherId = mother.id
        childRecord.fatherId = father.id
        partnerMap(world)[mother.id] = father.id
        partnerMap(world)[father.id] = mother.id
        childRecord.generation = maxOf(motherRecord.generation, fatherRecord.generation) + 1
        family.births++
    }

    @Synchronized
    fun onDeath(world: World, creature: Creature) {
        val s = state(world)
        val person = s.people[creature.id] ?: register(s, world, creature)
        if (person.deathYear >= 0) return
        person.deathYear = world.year
        val family = s.families[person.familyId]
        if (family != null) family.deaths++
    }

    @Synchronized
    fun families(world: World): List<MetaFamily> =
        state(world).families.values.sortedByDescending { it.members.size }.toList()

    @Synchronized
    fun family(world: World, id: Int): MetaFamily? = state(world).families[id]

    @Synchronized
    fun person(world: World, id: Int): MetaPerson? = state(world).people[id]

    /** Returns only an explicitly recorded partner; no relationship is guessed from proximity. */
    @Synchronized
    fun partner(world: World, creatureId: Int): MetaPerson? {
        val s = state(world)
        val partnerId = partnerMap(world)[creatureId] ?: -1
        return s.people[partnerId]
    }

    @Synchronized
    fun people(world: World, familyId: Int): List<MetaPerson> {
        val s = state(world)
        val family = s.families[familyId] ?: return emptyList()
        return family.members.mapNotNull { s.people[it] }.sortedWith(
            compareBy<MetaPerson> { it.generation }.thenBy { it.bornYear }.thenBy { it.name }
        )
    }

    /** Preserve the migrant's recorded name, family and generation across world boundaries. */
    @Synchronized
    fun transferCreature(source: World, destination: World, oldId: Int, newId: Int, creature: Creature) {
        if (source === destination) return
        val from = state(source)
        val original = from.people[oldId] ?: register(from, source, creature)
        val originalFamily = from.families[original.familyId]
        val to = state(destination)
        val family = if (originalFamily == null) {
            createFamily(to, destination, creature, newId, -1)
        } else {
            to.families.values.firstOrNull {
                it.name == originalFamily.name && it.speciesId == originalFamily.speciesId
            } ?: MetaFamily(
                to.nextFamilyId++, originalFamily.name, originalFamily.speciesId,
                originalFamily.foundedYear, newId, -1
            ).also { copy ->
                copy.births = originalFamily.births
                copy.deaths = originalFamily.deaths
                to.families[copy.id] = copy
            }
        }
        family.members.add(newId)
        // Parent IDs are world-local; never bind them to an unrelated resident
        // who happens to have the same numeric ID in the destination.
        val imported = MetaPerson(
            newId, original.name, original.speciesId, family.id,
            original.bornYear, -1, -1, original.generation
        )
        imported.deathYear = original.deathYear
        to.people[newId] = imported
        from.people.remove(oldId)
        from.families.values.forEach { it.members.remove(oldId) }
        val sourcePartners = partnerMap(source)
        val formerPartner = sourcePartners.remove(oldId)
        if (formerPartner != null) sourcePartners.remove(formerPartner)
    }

    private fun fingerprint(world: World): String = listOf(
        world.seed, world.w, world.h, world.year, world.time.toBits(),
        world.totalDeaths, world.creatures.size, world.villages.size, world.kingdoms.size
    ).joinToString(":")

    @Synchronized
    fun save(dir: File, slot: String, world: World) {
        if (!dir.exists() && !dir.mkdirs()) throw java.io.IOException("Could not create save directory")
        val s = state(world)
        // Repair any missing records once at save time without scanning on every UI query.
        for (creature in world.creatures) if (creature.alive && !s.people.containsKey(creature.id)) register(s, world, creature)
        val tmp = File(dir, "$slot.meta.tmp")
        val dst = File(dir, "$slot.meta")
        try {
            DataOutputStream(BufferedOutputStream(tmp.outputStream())).use { out ->
                out.writeInt(MAGIC)
                out.writeInt(VERSION)
                out.writeUTF(fingerprint(world))
                out.writeInt(s.nextFamilyId)
                out.writeInt(s.families.size)
                for (family in s.families.values) {
                    out.writeInt(family.id)
                    out.writeUTF(family.name)
                    out.writeInt(family.speciesId)
                    out.writeInt(family.foundedYear)
                    out.writeInt(family.founderA)
                    out.writeInt(family.founderB)
                    out.writeInt(family.births)
                    out.writeInt(family.deaths)
                    out.writeInt(family.members.size)
                    for (member in family.members) out.writeInt(member)
                }
                out.writeInt(s.people.size)
                for (person in s.people.values) {
                    out.writeInt(person.creatureId)
                    out.writeUTF(person.name)
                    out.writeInt(person.speciesId)
                    out.writeInt(person.familyId)
                    out.writeInt(person.bornYear)
                    out.writeInt(person.motherId)
                    out.writeInt(person.fatherId)
                    out.writeInt(person.generation)
                    out.writeInt(person.deathYear)
                }
                val links = partnerMap(world).filter { (id, partnerId) ->
                    s.people.containsKey(id) && s.people.containsKey(partnerId)
                }
                out.writeInt(links.size)
                for ((id, partnerId) in links) {
                    out.writeInt(id)
                    out.writeInt(partnerId)
                }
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

    private fun readBinary(file: File, world: World): WorldMetaState? = try {
        DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
            if (input.readInt() != MAGIC) return@use null
            val version = input.readInt()
            if (version !in 1..VERSION) return@use null
            if (input.readUTF() != fingerprint(world)) return@use null
            val s = WorldMetaState()
            s.nextFamilyId = input.readInt().coerceAtLeast(1)
            val familyCount = input.readInt().coerceIn(0, 100000)
            repeat(familyCount) {
                val family = MetaFamily(
                    input.readInt(), input.readUTF(), input.readInt(), input.readInt(),
                    input.readInt(), input.readInt()
                )
                family.births = input.readInt()
                family.deaths = input.readInt()
                val memberCount = input.readInt().coerceIn(0, 1000000)
                repeat(memberCount) { family.members.add(input.readInt()) }
                s.families[family.id] = family
            }
            val peopleCount = input.readInt().coerceIn(0, 1000000)
            repeat(peopleCount) {
                val person = MetaPerson(
                    input.readInt(), input.readUTF(), input.readInt(), input.readInt(),
                    input.readInt(), input.readInt(), input.readInt(), input.readInt()
                )
                person.deathYear = input.readInt()
                if (version == 2) {
                    val legacyPartnerId = input.readInt()
                    if (legacyPartnerId >= 0) partnerMap(world)[person.creatureId] = legacyPartnerId
                }
                s.people[person.creatureId] = person
            }
            if (version >= 3) {
                val linkCount = input.readInt().coerceIn(0, 1000000)
                val links = HashMap<Int, Int>(linkCount)
                repeat(linkCount) { links[input.readInt()] = input.readInt() }
                partnerLinks[world] = links
            } else if (version == 1) {
                restorePartnersFromParentRecords(world, s)
            }
            s
        }
    } catch (_: Exception) { null }

    /** v0.1.11 wrote a Java-serialized sidecar; migrate it on the next save. */
    private fun readLegacy(file: File, world: World): WorldMetaState? = try {
        ObjectInputStream(BufferedInputStream(file.inputStream())).use { input ->
            val envelope = input.readObject() as? MetaEnvelope ?: return@use null
            if (envelope.fingerprint == fingerprint(world)) envelope.state else null
        }
    } catch (_: Exception) { null }

    @Synchronized
    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.meta")
        partnerLinks.remove(world)
        val restored = if (file.exists()) {
            readBinary(file, world) ?: run {
                partnerLinks.remove(world)
                readLegacy(file, world)
            }
        } else null
        val s = restored ?: WorldMetaState()
        states[world] = s
        if (restored == null) {
            partnerLinks[world] = HashMap()
        } else if (partnerLinks[world] == null) {
            restorePartnersFromParentRecords(world, s)
        }
        // Legacy .sav worlds receive honest single-person records; no invented ancestry.
        if (restored == null) {
            for (creature in world.creatures) if (creature.alive) register(s, world, creature)
        }
    }
}
