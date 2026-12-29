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
    var adaptationStrength: Float = 0.12f
    var exposureYears: Float = 0f
    var generations: Int = 0
    var parentGroupId: Int = -1
}

class SubspeciesPerson(val creatureId: Int, var groupId: Int = -1)

private class SubspeciesState {
    var nextId: Int = 1
    var lastUpdateYear: Int = -1
    val groups = LinkedHashMap<Int, SubspeciesGroup>()
    val people = HashMap<Int, SubspeciesPerson>()
    val splitKeys = HashSet<Long>()
    val exposureYearsByHabitat = HashMap<Long, Float>()
    val lastExposureYearByHabitat = HashMap<Long, Int>()
}

/**
 * Terrain-adapted subspecies. Membership, exposure and lineage history are persisted
 * outside the serialized Creature/World graph. Mature adaptations affect movement,
 * traversal of hostile terrain, hazard resistance and cultivation affinity.
 */
object SubspeciesSystems {
    private const val MAGIC = 0x4C574253 // "LWBS"
    private const val VERSION = 3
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
        Tile.SAVANNA -> "Sunfire Savanna"
        Tile.JUNGLE -> "Emerald Rainforest"
        Tile.SWAMP -> "Mirefen Wetlands"
        Tile.PERMAFROST -> "Everfrost"
        Tile.MAPLE -> "Amberleaf Woods"
        Tile.MUSHROOM -> "Mycelium Wilds"
        Tile.ENCHANTED -> "Enchanted Glade"
        Tile.ARCANE_DESERT -> "Runesand Expanse"
        Tile.WASTELAND -> "Ashen Wastes"
        Tile.INFERNAL -> "Infernal Marches"
        Tile.CORRUPTED -> "Blightmoor"
        Tile.CELESTIAL -> "Celestial Bloom"
        Tile.BIRCH -> "Moonbirch Grove"
        Tile.FLOWER -> "Bloomtide Fields"
        Tile.CLOVER -> "Fortune Cloverlands"
        Tile.GARLIC -> "Garlicwood Thicket"
        Tile.LEMON -> "Citrus Sunfields"
        Tile.CANDY -> "Sugarfall Expanse"
        Tile.ROCKLANDS -> "Elderstone Barrens"
        Tile.PARADOX -> "Paradox March"
        Tile.SINGULARITY -> "Singularity Mire"
        Tile.TUMOR -> "Tumor Bloom"
        Tile.BIOMASS -> "Biomass Mire"
        Tile.PUMPKIN -> "Harvest Haunt"
        Tile.CYBER -> "Cybernetic Wastes"
        Tile.SPIRIT_GROVE -> "Spirit Grove"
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
        group.adaptationStrength = 0.2f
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
    fun onSpeciesChanged(world: World, creature: Creature) {
        val s = state(world)
        val person = s.people.getOrPut(creature.id) { SubspeciesPerson(creature.id) }
        val newLineage = defaultGroup(s, world, creature.spId)
        assign(s, person, newLineage.id)
    }

    @Synchronized
    fun onBirth(world: World, child: Creature, mother: Creature, father: Creature) {
        onSpawn(world, child)
        onSpawn(world, mother)
        onSpawn(world, father)
        val s = state(world)
        val maternal = s.people[mother.id] ?: return
        val paternal = s.people[father.id] ?: return
        val baby = s.people[child.id] ?: return
        val maternalGroup = s.groups[maternal.groupId]
        val paternalGroup = s.groups[paternal.groupId]
        val inherited = when {
            maternalGroup == null -> paternalGroup
            paternalGroup == null -> maternalGroup
            maternalGroup.id == paternalGroup.id -> maternalGroup
            // Maternal lineage remains the usual inheritance path; a small
            // paternal contribution allows related populations to exchange traits.
            world.rnd.nextFloat() < 0.15f -> paternalGroup
            else -> maternalGroup
        }
        if (inherited != null) assign(s, baby, inherited.id)
    }

    private fun dominant(residents: List<Creature>, s: SubspeciesState): Int {
        val counts = HashMap<Int, Int>()
        for (creature in residents) {
            val id = s.people[creature.id]?.groupId ?: -1
            if (id >= 0) counts[id] = (counts[id] ?: 0) + 1
        }
        return counts.maxByOrNull { it.value }?.key ?: -1
    }

    private fun habitatKey(villageId: Int, speciesId: Int, terrainId: Int): Long =
        (villageId.toLong() shl 32) or
            ((speciesId.toLong() and 0xFFFFL) shl 16) or (terrainId.toLong() and 0xFFFFL)

    /** Samples the settlement's immediate surroundings, not just the exact tile under each resident. */
    private fun livingTerrain(world: World, residents: List<Creature>): Int {
        val counts = HashMap<Int, Int>()
        for (creature in residents) {
            val cx = creature.x.toInt().coerceIn(0, world.w - 1)
            val cy = creature.y.toInt().coerceIn(0, world.h - 1)
            for (dy in -2..2) for (dx in -2..2) {
                val x = cx + dx
                val y = cy + dy
                if (x !in 0 until world.w || y !in 0 until world.h) continue
                val weight = 3 - maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                val terrain = world.tileAt(x, y)
                counts[terrain] = (counts[terrain] ?: 0) + weight
            }
        }
        return counts.maxByOrNull { it.value }?.key ?: -1
    }

    private fun recruitToAdaptedLineage(
        world: World,
        residents: List<Creature>,
        group: SubspeciesGroup,
        s: SubspeciesState
    ) {
        val candidates = residents.filter { creature ->
            val x = creature.x.toInt().coerceIn(0, world.w - 1)
            val y = creature.y.toInt().coerceIn(0, world.h - 1)
            world.tileAt(x, y) == group.terrainId &&
                s.people[creature.id]?.groupId != group.id
        }
        if (candidates.isEmpty()) return
        val fraction = (0.02f + group.adaptationStrength * 0.035f).coerceAtMost(0.055f)
        val moves = maxOf(1, (candidates.size * fraction).toInt())
        candidates.shuffled(world.rnd).take(moves).forEach { creature ->
            val person = s.people[creature.id] ?: return@forEach
            assign(s, person, group.id)
        }
    }

    @Synchronized
    fun tick(world: World) {
        val s = state(world)
        if (s.lastUpdateYear == world.year) return
        s.lastUpdateYear = world.year

        val strengthenedGroups = HashSet<Int>()
        val byVillage = HashMap<Int, ArrayList<Creature>>()
        for (creature in world.creatures) {
            if (!creature.alive || creature.villageId < 0) continue
            if (!s.people.containsKey(creature.id)) onSpawn(world, creature)
            byVillage.getOrPut(creature.villageId) { ArrayList() }.add(creature)
        }

        for (village in world.villages) {
            val residents = byVillage[village.id] ?: continue
            if (residents.size < 12) continue
            val terrain = livingTerrain(world, residents)
            if (terrain < 0) continue

            val baseId = dominant(residents, s)
            val base = s.groups[baseId] ?: continue
            val matching = s.groups.values
                .filter { it.speciesId == village.speciesId && it.terrainId == terrain }
                .maxByOrNull { it.adaptationStrength * 1000f + it.members.size }

            if (matching != null) {
                if (strengthenedGroups.add(matching.id)) {
                    matching.exposureYears += 1f
                    matching.adaptationStrength = (matching.adaptationStrength + 0.025f).coerceAtMost(1f)
                }
                recruitToAdaptedLineage(world, residents, matching, s)
                continue
            }

            if (base.terrainId < 0) {
                base.terrainId = terrain
                if (strengthenedGroups.add(base.id)) {
                    base.exposureYears += 1f
                    base.adaptationStrength = (base.adaptationStrength + 0.025f).coerceAtMost(1f)
                }
                continue
            }

            if (base.terrainId == terrain) {
                if (strengthenedGroups.add(base.id)) {
                    base.exposureYears += 1f
                    base.adaptationStrength = (base.adaptationStrength + 0.025f).coerceAtMost(1f)
                }
                continue
            }

            val key = habitatKey(village.id, village.speciesId, terrain)
            val lastYear = s.lastExposureYearByHabitat[key] ?: (world.year - 1)
            val previousExposure = if (lastYear == world.year - 1) s.exposureYearsByHabitat[key] ?: 0f else 0f
            val exposure = previousExposure + 1f
            s.exposureYearsByHabitat[key] = exposure
            s.lastExposureYearByHabitat[key] = world.year
            // A sustained, populated habitat creates a new lineage; no random one-shot roll.
            if (exposure < 12f || key in s.splitKeys) continue

            val variant = createGroup(s, world, village.speciesId, terrain, village.id)
            variant.parentGroupId = base.id
            variant.generations = base.generations + 1
            variant.exposureYears = exposure
            variant.adaptationStrength = (0.2f + exposure / 100f).coerceAtMost(0.55f)

            val candidates = residents.filter { creature ->
                s.people[creature.id]?.groupId == base.id
            }.shuffled(world.rnd)
            val moveCount = (candidates.size / 3).coerceAtLeast(2).coerceAtMost(candidates.size)
            candidates.take(moveCount).forEach { creature ->
                val person = s.people[creature.id] ?: return@forEach
                assign(s, person, variant.id)
            }
            base.splits++
            variant.splits++
            s.splitKeys.add(key)
            world.log("A new subspecies, ${variant.name}, emerged after ${exposure.toInt()} years in ${village.name}")
        }

        // Adaptation is inherited through family membership; this keeps lineages stable
        // while allowing a new habitat to gradually recruit compatible residents.
        for (group in s.groups.values) {
            if (group.terrainId >= 0 && group.members.isEmpty()) {
                group.adaptationStrength = (group.adaptationStrength - 0.002f).coerceAtLeast(0.05f)
            }
        }
    }

    @Synchronized
    fun movementMultiplier(world: World, creatureId: Int, terrainId: Int): Float {
        val s = state(world)
        val person = s.people[creatureId] ?: return 1f
        val group = s.groups[person.groupId] ?: return 1f
        if (group.terrainId < 0 || group.adaptationStrength <= 0f) return 1f
        val strength = group.adaptationStrength.coerceIn(0f, 1f)
        return if (group.terrainId == terrainId) 1f + 0.12f * strength
        else 1f - 0.025f * strength
    }

    /** Mature lineages can cross terrain that their ancestral species could not. */
    @Synchronized
    fun canTraverse(world: World, creatureId: Int, terrainId: Int): Boolean {
        val s = state(world)
        val person = s.people[creatureId] ?: return false
        val group = s.groups[person.groupId] ?: return false
        if (group.terrainId != terrainId) return false
        val threshold = when (terrainId) {
            Tile.LAVA -> 0.72f
            Tile.DEEP -> 0.58f
            Tile.MOUNTAIN -> 0.52f
            Tile.CRYSTAL -> 0.58f
            Tile.PERMAFROST, Tile.SWAMP -> 0.48f
            Tile.JUNGLE, Tile.WASTELAND, Tile.ARCANE_DESERT -> 0.52f
            Tile.INFERNAL, Tile.TUMOR, Tile.BIOMASS -> 0.72f
            Tile.SINGULARITY -> 0.78f
            Tile.CYBER -> 0.65f
            else -> 1.1f
        }
        return group.adaptationStrength >= threshold
    }

    /** Damage multiplier for terrain hazards; adaptation mitigates but never removes danger. */
    @Synchronized
    fun hazardMultiplier(world: World, creatureId: Int, terrainId: Int): Float {
        val s = state(world)
        val person = s.people[creatureId] ?: return 1f
        val group = s.groups[person.groupId] ?: return 1f
        val strength = group.adaptationStrength.coerceIn(0f, 1f)
        if (group.terrainId != terrainId) return 1f
        val resistance = when (terrainId) {
            Tile.LAVA -> 0.95f
            Tile.DEEP -> 0.90f
            Tile.WASTE, Tile.WASTELAND, Tile.ARCANE_DESERT -> 0.45f
            Tile.SNOW, Tile.PERMAFROST -> 0.55f
            Tile.SWAMP, Tile.JUNGLE -> 0.5f
            Tile.INFERNAL -> 0.85f
            Tile.CORRUPTED, Tile.TUMOR, Tile.BIOMASS -> 0.75f
            Tile.SINGULARITY -> 0.8f
            Tile.CYBER -> 0.65f
            else -> 0.15f
        }
        return 1f - resistance * strength
    }

    /** Spirit and crystal lineages become more efficient at absorbing local qi. */
    @Synchronized
    fun qiMultiplier(world: World, creatureId: Int, terrainId: Int): Float {
        val s = state(world)
        val person = s.people[creatureId] ?: return 1f
        val group = s.groups[person.groupId] ?: return 1f
        if (group.terrainId != terrainId) return 1f
        val affinity = when (terrainId) {
            Tile.SPIRIT, Tile.CRYSTAL, Tile.CELESTIAL, Tile.SPIRIT_GROVE -> 0.45f
            Tile.ENCHANTED, Tile.SINGULARITY, Tile.PARADOX, Tile.CYBER -> 0.38f
            Tile.ARCANE_DESERT, Tile.INFERNAL, Tile.CORRUPTED -> 0.3f
            Tile.MOUNTAIN, Tile.ROCKLANDS -> 0.25f
            Tile.HILLS, Tile.FOREST, Tile.JUNGLE, Tile.MUSHROOM -> 0.15f
            else -> 0.05f
        }
        return 1f + affinity * group.adaptationStrength.coerceIn(0f, 1f)
    }

    @Synchronized
    fun adaptationSummary(group: SubspeciesGroup): String {
        if (group.terrainId < 0) return "Unadapted"
        val level = when {
            group.adaptationStrength >= 0.8f -> "Highly adapted"
            group.adaptationStrength >= 0.5f -> "Established adaptation"
            group.adaptationStrength >= 0.25f -> "Developing adaptation"
            else -> "Early adaptation"
        }
        return "$level • ${(group.adaptationStrength * 100).toInt()}% strength"
    }

    @Synchronized
    fun groups(world: World): List<SubspeciesGroup> =
        state(world).groups.values.sortedByDescending { it.members.size }.toList()

    @Synchronized
    fun group(world: World, id: Int): SubspeciesGroup? = state(world).groups[id]

    /** Resolve the living creature's persisted subspecies lineage without scanning all groups. */
    @Synchronized
    fun groupForCreature(world: World, creatureId: Int): SubspeciesGroup? {
        val s = state(world)
        val groupId = s.people[creatureId]?.groupId ?: return null
        return s.groups[groupId]
    }

    @Synchronized
    fun people(world: World, groupId: Int): List<SubspeciesPerson> {
        val s = state(world)
        val group = s.groups[groupId] ?: return emptyList()
        return group.members.mapNotNull { s.people[it] }.toList()
    }

    /** Keep evolved habitat lineage and adaptation strength when a creature migrates. */
    @Synchronized
    fun transferCreature(source: World, destination: World, oldId: Int, newId: Int, creature: Creature) {
        if (source === destination) return
        val from = state(source)
        val original = from.people[oldId] ?: return
        val originalGroup = from.groups[original.groupId] ?: return
        val to = state(destination)
        val group = to.groups.values.firstOrNull {
            it.speciesId == originalGroup.speciesId &&
                it.terrainId == originalGroup.terrainId && it.name == originalGroup.name
        } ?: SubspeciesGroup(
            to.nextId++, originalGroup.speciesId, originalGroup.name,
            originalGroup.terrainId, originalGroup.foundedYear, -1
        ).also { copy ->
            copy.splits = originalGroup.splits
            copy.adaptationStrength = originalGroup.adaptationStrength
            copy.exposureYears = originalGroup.exposureYears
            copy.generations = originalGroup.generations
            copy.parentGroupId = -1
            to.groups[copy.id] = copy
        }
        to.people[newId] = SubspeciesPerson(newId, group.id)
        group.members.add(newId)
        from.people.remove(oldId)
        from.groups.values.forEach { it.members.remove(oldId) }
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
                    out.writeFloat(group.adaptationStrength); out.writeFloat(group.exposureYears)
                    out.writeInt(group.generations); out.writeInt(group.parentGroupId)
                }
                out.writeInt(s.people.size)
                for (person in s.people.values) {
                    out.writeInt(person.creatureId); out.writeInt(person.groupId)
                }
                out.writeInt(s.splitKeys.size)
                for (key in s.splitKeys) out.writeLong(key)
                out.writeInt(s.exposureYearsByHabitat.size)
                for ((key, years) in s.exposureYearsByHabitat) { out.writeLong(key); out.writeFloat(years) }
                out.writeInt(s.lastExposureYearByHabitat.size)
                for ((key, year) in s.lastExposureYearByHabitat) { out.writeLong(key); out.writeInt(year) }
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
            if (input.readInt() != MAGIC) return@use null
            val version = input.readInt()
            if (version !in 1..VERSION) return@use null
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
                if (version >= 2) {
                    group.adaptationStrength = input.readFloat().coerceIn(0f, 1f)
                    group.exposureYears = input.readFloat().coerceAtLeast(0f)
                    group.generations = input.readInt().coerceAtLeast(0)
                    group.parentGroupId = input.readInt()
                } else {
                    group.adaptationStrength = if (group.terrainId >= 0) 0.35f else 0.05f
                }
                s.groups[group.id] = group
            }
            val personCount = input.readInt().coerceIn(0, 1000000)
            repeat(personCount) {
                val person = SubspeciesPerson(input.readInt(), input.readInt())
                s.people[person.creatureId] = person
            }
            val splitCount = input.readInt().coerceIn(0, 100000)
            repeat(splitCount) { s.splitKeys.add(input.readLong()) }
            if (version >= 2) {
                val exposureCount = input.readInt().coerceIn(0, 1000000)
                repeat(exposureCount) {
                    val key = input.readLong()
                    val years = input.readFloat().coerceAtLeast(0f)
                    s.exposureYearsByHabitat[key] = years
                }
            }
            if (version >= 3) {
                val lastYearCount = input.readInt().coerceIn(0, 1000000)
                repeat(lastYearCount) {
                    s.lastExposureYearByHabitat[input.readLong()] = input.readInt()
                }
            } else if (version == 2) {
                // Existing v2 exposure was cumulative; require a fresh uninterrupted run
                // rather than treating old accumulated exposure as consecutive years.
                s.exposureYearsByHabitat.clear()
            }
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
