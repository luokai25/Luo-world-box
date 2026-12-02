package com.luokai.luoworldbox.core

import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.WeakHashMap

/**
 * Persistent social records kept outside World/Creature serialization.
 *
 * This sidecar design deliberately leaves the serial form of existing world saves untouched,
 * so older .sav files can still load without a Java serialVersionUID migration.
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
    private val states = WeakHashMap<World, WorldMetaState>()

    @Synchronized
    private fun state(world: World): WorldMetaState {
        val result = states.getOrPut(world) { WorldMetaState() }
        for (creature in world.creatures) {
            if (creature.alive && !result.people.containsKey(creature.id)) register(result, world, creature)
        }
        return result
    }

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
        val stem = Names.make(world.rnd, 2)
        val family = MetaFamily(
            id, "House of $stem", creature.spId, world.year, founderA, founderB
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
        if (a.familyId == b.familyId) return
        val family = createFamily(s, world, first, first.id, second.id)
        moveToFamily(s, a, family)
        moveToFamily(s, b, family)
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
        childRecord.generation = maxOf(motherRecord.generation, fatherRecord.generation) + 1
        family.births++
    }

    @Synchronized
    fun onDeath(world: World, creature: Creature) {
        val s = state(world)
        val person = s.people[creature.id] ?: register(s, world, creature)
        if (person.deathYear >= 0) return
        person.deathYear = world.year
        s.families[person.familyId]?.deaths = (s.families[person.familyId]?.deaths ?: 0) + 1
    }

    @Synchronized
    fun families(world: World): List<MetaFamily> =
        state(world).families.values.sortedByDescending { it.members.size }.toList()

    @Synchronized
    fun family(world: World, id: Int): MetaFamily? = state(world).families[id]

    @Synchronized
    fun people(world: World, familyId: Int): List<MetaPerson> {
        val s = state(world)
        val family = s.families[familyId] ?: return emptyList()
        return family.members.mapNotNull { s.people[it] }.sortedWith(
            compareBy<MetaPerson> { it.generation }.thenBy { it.bornYear }.thenBy { it.name }
        )
    }

    private fun fingerprint(world: World): String = listOf(
        world.seed, world.w, world.h, world.year, world.time.toBits(),
        world.totalDeaths, world.creatures.size, world.villages.size, world.kingdoms.size
    ).joinToString(":")

    @Synchronized
    fun save(dir: File, slot: String, world: World) {
        if (!dir.exists() && !dir.mkdirs()) throw java.io.IOException("Could not create save directory")
        val s = state(world)
        val tmp = File(dir, "$slot.meta.tmp")
        val dst = File(dir, "$slot.meta")
        try {
            ObjectOutputStream(tmp.outputStream().buffered()).use {
                it.writeObject(MetaEnvelope(fingerprint(world), s))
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

    @Synchronized
    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.meta")
        val restored = if (file.exists()) {
            try {
                ObjectInputStream(file.inputStream().buffered()).use {
                    val envelope = it.readObject() as MetaEnvelope
                    if (envelope.fingerprint == fingerprint(world)) envelope.state else null
                }
            } catch (_: Exception) { null }
        } else null
        states[world] = restored ?: WorldMetaState()
        // Legacy worlds receive honest single-person starting records; no invented ancestry.
        state(world)
    }
}
