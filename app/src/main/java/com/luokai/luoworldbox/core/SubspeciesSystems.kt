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

class SubspeciesGroup(
    val id: Int,
    val speciesId: Int,
    var name: String,
    var terrainId: Int,
    val foundedYear: Int,
    val founderVillageId: Int
) {
    val members = LinkedHashSet<Int>()
    var splits: Int = 0
}

class SubspeciesPerson(val creatureId: Int, var groupId: Int = -1)

private class SubspeciesState {
    var nextId: Int = 1
    var lastUpdateYear: Int = -1
    val groups = LinkedHashMap<Int, SubspeciesGroup>()
    val people = HashMap<Int, SubspeciesPerson>()
    val splitKeys = HashSet<Long>()
}

/**
 * Terrain-adapted subspecies. Membership is inherited and persisted outside the
 * serialized Creature/World graph; adaptation gives a small movement advantage
 * on the terrain where a lineage developed.
 */
object SubspeciesSystems {
    private const val MAGIC = 0x4C574253 // "LWBS"
    private const val VERSION = 1
    private val states = WeakHashMap<World, SubspeciesState>()

    @Synchronized
    private fun state(world: World): SubspeciesState =
        states.getOrPut(world) { SubspeciesState() }

    fun terrainName(id: Int): String = when (id) {
        Tile.DEEP -> "Deep Water"
        Tile.SHALLOW -> "Shallows"
        Tile.SAND -> "Sand"
        Tile.SOIL -> "Soil"
        Tile.GRASS -> "Grasslands"
        Tile.FOREST -> "Forest"
        Tile.HILLS -> "Highlands"
        Tile.MOUNTAIN -> "Mountains"
        Tile.SNOW -> "Snowfields"
        Tile.LAVA -> "Volcanic Lands"
        Tile.WASTE -> "Wastelands"
        Tile.FIELD -> "Farmlands"
        Tile.SPIRIT -> "Spirit Fields"
        Tile.CRYSTAL -> "Crystal Beds"
        else -> "Unknown Terrain"
    }

    private fun createGroup(
        s: SubspeciesState,
        world: World,
        speciesId: Int,
        terrainId: Int,
        villageId: Int
    ): SubspeciesGroup {
        val speciesName = Sp.all[speciesId.coerceIn(0, Sp.all.lastIndex)].name
        val terrain = terrainName(terrainId)
        val group = SubspeciesGroup(
            s.nextId++, speciesId, "$speciesName of the $terrain",
            terrainId, world.year, villageId
        )
        s.groups[group.id] = group
        return group
    }

    private fun defaultGroup(s: SubspeciesState, world: World, speciesId: Int): SubspeciesGroup =
        s.groups.values.firstOrNull { it.speciesId == speciesId && it.terrainId < 0 }
            ?: run {
                val name = Sp.all[speciesId.coerceIn(0, Sp.all.lastIndex)].name
                val group = SubspeciesGroup(s.nextId++, speciesId, name, -1, world.year, -1)
                s.groups[group.id] = group
                group
            }

    private fun assign(s: SubspeciesState, person: SubspeciesPerson, groupId: Int) {
        if (person.groupId == groupId) return
        s.groups[person.groupId]?.members?.remove(person.creatureId)
        person.groupId = groupId
        if (groupId >= 0) s.groups[groupId]?.members?.add(person.creatureId)
    }

    @Synchronized
    fun onSpawn(world: World, creature: Creature) {
        val s = state(world)
        val person = s.people.getOrPut(creature.id) { SubspeciesPerson(creature.id) }
        if (person.groupId < 0) assign(s, person, defaultGroup(s, world, creature.spId).id)
    }

    @Synchronized
    fun onBirth(world: World, child: Creature, mother: Creature) {
        onSpawn(world, child)
        onSpawn(world, mother)
        val s = state(world)
        val parent = s.people[mother.id] ?: return
        val baby = s.people[child.id] ?: return
        if (parent.groupId >= 0) assign(s, baby, parent.groupId)
    }

    private fun dominant(residents: List<Creature>, s: SubspeciesState): Int {
        val counts = HashMap<Int, Int>()
        for (creature in residents) {
            val id = s.people[creature.id]?.groupId ?: -1
            if (id >= 0) counts[id] = (counts[id] ?: 0) + 1
        }
        return counts.maxByOrNull { it.value }?.key ?: -1
    }

    @Synchronized
    fun tick(world: World) {
        val s = state(world)
        if (s.lastUpdateYear == world.year) return
        s.lastUpdateYear = world.year

        val byVillage = HashMap<Int, ArrayList<Creature>>()
        for (creature in world.creatures) {
            if (!creature.alive || creature.villageId < 0) continue
            if (!s.people.containsKey(creature.id)) onSpawn(world, creature)
            byVillage.getOrPut(creature.villageId) { ArrayList() }.add(creature)
        }

        for (village in world.villages) {
            val residents = byVillage[village.id] ?: continue
            if (residents.size < 30) continue
            val x = village.cx.toInt().coerceIn(0, world.w - 1)
            val y = village.cy.toInt().coerceIn(0, world.h - 1)
            val terrain = world.tileAt(x, y)
            val baseId = dominant(residents, s)
            val base = s.groups[baseId] ?: continue
            val adapted = s.groups.values
                .filter { it.speciesId == village.speciesId && it.terrainId == terrain }
                .maxByOrNull { it.members.size }
            if (adapted != null) {
                // A lineage already adapted to this terrain gradually attracts local members.
                for (creature in residents) {
                    val person = s.people[creature.id] ?: continue
                    if (person.groupId != adapted.id && world.rnd.nextFloat() < 0.015f) {
                        assign(s, person, adapted.id)
                    }
                }
                continue
            }
            if (base.terrainId < 0) {
                base.terrainId = terrain
                continue
            }

            val splitKey = village.id.toLong() * 100000L + village.speciesId
            if (base.terrainId != terrain && splitKey !in s.splitKeys &&
                world.year - base.foundedYear >= 25 && world.rnd.nextFloat() < 0.08f) {
                val variant = createGroup(s, world, village.speciesId, terrain, village.id)
                val moved = residents.take(maxOf(2, residents.size / 3))
                for (creature in moved) {
                    val person = s.people[creature.id] ?: continue
                    assign(s, person, variant.id)
                }
                base.splits++
                variant.splits++
                s.splitKeys.add(splitKey)
                world.log("A new subspecies, ${variant.name}, adapted in ${village.name}")
            } else if (base.terrainId == terrain) {
                for (creature in residents) {
                    val person = s.people[creature.id] ?: continue
                    if (person.groupId != base.id && world.rnd.nextFloat() < 0.015f) {
                        assign(s, person, base.id)
                    }
                }
            }
        }
    }

    @Synchronized
    fun movementMultiplier(world: World, creatureId: Int, terrainId: Int): Float {
        val s = state(world)
        val person = s.people[creatureId] ?: return 1f
        val group = s.groups[person.groupId] ?: return 1f
        if (group.terrainId < 0) return 1f
        return if (group.terrainId == terrainId) 1.06f else 0.96f
    }

    @Synchronized
    fun groups(world: World): List<SubspeciesGroup> =
        state(world).groups.values.sortedByDescending { it.members.size }.toList()

    @Synchronized
    fun group(world: World, id: Int): SubspeciesGroup? = state(world).groups[id]

    @Synchronized
    fun people(world: World, groupId: Int): List<SubspeciesPerson> {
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
        for (creature in world.creatures) if (creature.alive && !s.people.containsKey(creature.id)) onSpawn(world, creature)
        val tmp = File(dir, "$slot.subspecies.tmp")
        val dst = File(dir, "$slot.subspecies")
        try {
            DataOutputStream(BufferedOutputStream(tmp.outputStream())).use { out ->
                out.writeInt(MAGIC); out.writeInt(VERSION); out.writeUTF(fingerprint(world))
                out.writeInt(s.nextId); out.writeInt(s.lastUpdateYear)
                out.writeInt(s.groups.size)
                for (group in s.groups.values) {
                    out.writeInt(group.id); out.writeInt(group.speciesId); out.writeUTF(group.name)
                    out.writeInt(group.terrainId); out.writeInt(group.foundedYear); out.writeInt(group.founderVillageId)
                    out.writeInt(group.splits); out.writeInt(group.members.size)
                    for (member in group.members) out.writeInt(member)
                }
                out.writeInt(s.people.size)
                for (person in s.people.values) {
                    out.writeInt(person.creatureId); out.writeInt(person.groupId)
                }
                out.writeInt(s.splitKeys.size)
                for (key in s.splitKeys) out.writeLong(key)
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

    private fun read(file: File, world: World): SubspeciesState? = try {
        DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
            if (input.readInt() != MAGIC || input.readInt() != VERSION) return@use null
            if (input.readUTF() != fingerprint(world)) return@use null
            val s = SubspeciesState()
            s.nextId = input.readInt().coerceAtLeast(1)
            s.lastUpdateYear = input.readInt()
            val groupCount = input.readInt().coerceIn(0, 100000)
            repeat(groupCount) {
                val group = SubspeciesGroup(
                    input.readInt(), input.readInt(), input.readUTF(),
                    input.readInt(), input.readInt(), input.readInt()
                )
                group.splits = input.readInt()
                val memberCount = input.readInt().coerceIn(0, 1000000)
                repeat(memberCount) { group.members.add(input.readInt()) }
                s.groups[group.id] = group
            }
            val personCount = input.readInt().coerceIn(0, 1000000)
            repeat(personCount) {
                val person = SubspeciesPerson(input.readInt(), input.readInt())
                s.people[person.creatureId] = person
            }
            val splitCount = input.readInt().coerceIn(0, 100000)
            repeat(splitCount) { s.splitKeys.add(input.readLong()) }
            s
        }
    } catch (_: Exception) { null }

    @Synchronized
    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.subspecies")
        val s = if (file.exists()) read(file, world) ?: SubspeciesState() else SubspeciesState()
        states[world] = s
        for (creature in world.creatures) if (creature.alive && !s.people.containsKey(creature.id)) onSpawn(world, creature)
    }
}
