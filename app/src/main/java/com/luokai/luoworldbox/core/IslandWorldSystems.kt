package com.luokai.luoworldbox.core

import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.WeakHashMap
import com.luokai.luoworldbox.core.civ.civRecompute

/**
 * Owns the independent simulation worlds attached to sky-island IDs.
 *
 * This registry deliberately lives outside World/SkyIsland so existing Java-serialized
 * save classes keep their historical serialVersionUIDs. The island worlds are persisted
 * in a versioned sidecar next to the parent save.
 */
object IslandWorldSystems {
    const val MINI_WORLD_SIZE_INDEX = 2 // 128x128: enough room for a small ecosystem.
    private const val SIDEcar_VERSION = 1
    private val worldsByParent = WeakHashMap<World, LinkedHashMap<Int, World>>()
    private val backgroundAccumulators = WeakHashMap<World, HashMap<Int, Float>>()

    @Synchronized
    fun ensureWorlds(parent: World): Boolean {
        if (parent.islands.isEmpty()) {
            val removed = worldsByParent.remove(parent) != null
            backgroundAccumulators.remove(parent)
            return removed
        }
        val worlds = worldsByParent.getOrPut(parent) { LinkedHashMap() }
        var changed = false
        for (island in parent.islands) {
            if (worlds.containsKey(island.id)) continue
            val seed = parent.seed xor (island.id.toLong() * -7046029254386353131L) xor 0x4F1BBCDCBFA54001L
            val climate = when (Math.floorMod(island.id, 4)) {
                0 -> Climate.TEMPERATE
                1 -> Climate.LUSH
                2 -> Climate.FROZEN
                else -> Climate.DESERT
            }
            val config = WorldConfig(
                sizeIndex = MINI_WORLD_SIZE_INDEX,
                randomShapes = true,
                noiseMain = 6,
                noiseDetails = 6,
                noiseBonus = 4,
                randomBiomes = true,
                spawnVegetation = true,
                spawnResources = true,
                climate = climate,
                populate = true,
                skyIslands = 0
            )
            worlds[island.id] = WorldGen.generate(config, seed)
            changed = true
        }
        // Remove worlds whose parent island was deleted by a future island-management tool.
        val validIds = parent.islands.mapTo(HashSet()) { it.id }
        if (worlds.keys.removeAll { it !in validIds }) changed = true
        backgroundAccumulators[parent]?.keys?.removeAll { it !in validIds }
        return changed
    }

    @Synchronized
    fun worldFor(parent: World, islandId: Int): World? {
        ensureWorlds(parent)
        return worldsByParent[parent]?.get(islandId)
    }

    @Synchronized
    fun allWorlds(parent: World): List<Pair<Int, World>> {
        ensureWorlds(parent)
        return worldsByParent[parent]?.entries?.map { it.key to it.value } ?: emptyList()
    }

    @Synchronized
    fun save(directory: File, slot: String, parent: World) {
        ensureWorlds(parent)
        if (!directory.exists() && !directory.mkdirs()) {
            throw java.io.IOException("Could not create island-world save directory")
        }
        val destination = sidecar(directory, slot)
        val temporary = File(directory, "${slot}.island-worlds.tmp")
        val worlds = worldsByParent[parent] ?: LinkedHashMap()
        for ((id, islandWorld) in worlds) saveWorldSidecars(directory, slot, id, islandWorld)
        val payload = IslandWorldSavePayload(SIDEcar_VERSION, worlds)
        try {
            ObjectOutputStream(temporary.outputStream().buffered()).use { it.writeObject(payload) }
            try {
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (error: Exception) {
            temporary.delete()
            throw error
        }
    }

    @Synchronized
    fun load(directory: File, slot: String, parent: World) {
        val file = sidecar(directory, slot)
        if (file.exists()) {
            runCatching {
                val payload = ObjectInputStream(file.inputStream().buffered()).use {
                    it.readObject() as IslandWorldSavePayload
                }
                require(payload.version in 1..SIDEcar_VERSION) { "Unsupported island-world save version" }
                val restored = LinkedHashMap<Int, World>()
                for (island in parent.islands) {
                    payload.worlds[island.id]?.let { restored[island.id] = it }
                }
                worldsByParent[parent] = restored
                for ((id, islandWorld) in restored) loadWorldSidecars(directory, slot, id, islandWorld)
            }
        }
        // Missing/corrupt sidecars and newly-added islands are safely regenerated from stable seeds.
        ensureWorlds(parent)
    }

    /**
     * Island worlds remain alive when the player is elsewhere. The active box receives
     * normal fixed-step updates; remote boxes receive a coarser 4 Hz simulation budget.
     */
    @Synchronized
    fun step(parent: World, dt: Float, activeIslandId: Int = -1) {
        if (dt <= 0f) return
        ensureWorlds(parent)
        val worlds = worldsByParent[parent] ?: return
        val accumulators = backgroundAccumulators.getOrPut(parent) { HashMap() }
        for ((id, islandWorld) in worlds) {
            if (id == activeIslandId) {
                accumulators[id] = 0f
                islandWorld.step(dt)
            } else {
                // Stagger remote worlds so a large archipelago does not produce one
                // expensive frame where every mini-world runs its simulation together.
                val phase = ((id * 37L) % 100L).toFloat() / 100f * BACKGROUND_STEP_SECONDS
                val accumulated = (accumulators[id] ?: phase) + dt
                if (accumulated >= BACKGROUND_STEP_SECONDS) {
                    val stepDt = BACKGROUND_STEP_SECONDS
                    islandWorld.step(stepDt)
                    accumulators[id] = (accumulated - stepDt).coerceAtMost(BACKGROUND_STEP_SECONDS)
                } else {
                    accumulators[id] = accumulated
                }
            }
        }
        IslandWorldTravelSystems.step(parent, dt)
    }

    @Synchronized
    fun forget(parent: World) {
        worldsByParent.remove(parent)
        backgroundAccumulators.remove(parent)
    }

    private const val BACKGROUND_STEP_SECONDS = 0.5f

    /** Per-world systems keep state in their own versioned sidecars, outside World serialization. */
    private fun saveWorldSidecars(directory: File, parentSlot: String, islandId: Int, world: World) {
        val slot = islandSlot(parentSlot, islandId)
        SurfaceWaterSystems.save(directory, slot, world)
        MetaSystems.save(directory, slot, world)
        IdentitySystems.save(directory, slot, world)
        PoliticsSystems.save(directory, slot, world)
        SubspeciesSystems.save(directory, slot, world)
        TowerSystems.save(directory, slot, world)
        DimensionalSystems.save(directory, slot, world)
        RoadSystems.save(directory, slot, world)
        OreDepositSystems.save(directory, slot, world)
        ScientificDiscoverySystems.save(directory, slot, world)
        MetallurgySystems.save(directory, slot, world)
        IndustrialChemistrySystems.save(directory, slot, world)
        MedicalSystems.save(directory, slot, world)
        EpidemicSystems.save(directory, slot, world)
    }

    private fun loadWorldSidecars(directory: File, parentSlot: String, islandId: Int, world: World) {
        val slot = islandSlot(parentSlot, islandId)
        MetaSystems.load(directory, slot, world)
        IdentitySystems.load(directory, slot, world)
        PoliticsSystems.load(directory, slot, world)
        SubspeciesSystems.load(directory, slot, world)
        TowerSystems.load(directory, slot, world)
        DimensionalSystems.load(directory, slot, world)
        SurfaceWaterSystems.load(directory, slot, world)
        RoadSystems.load(directory, slot, world)
        OreDepositSystems.load(directory, slot, world)
        ScientificDiscoverySystems.load(directory, slot, world)
        MetallurgySystems.load(directory, slot, world)
        IndustrialChemistrySystems.load(directory, slot, world)
        MedicalSystems.load(directory, slot, world)
        EpidemicSystems.load(directory, slot, world)
        for (village in world.villages) world.civRecompute(village)
        world.markAllDirty()
    }

    private fun islandSlot(parentSlot: String, islandId: Int): String = "$parentSlot-island-$islandId"

    private fun sidecar(directory: File, slot: String): File =
        File(directory, "$slot.island-worlds-v1")
}

private class IslandWorldSavePayload(
    val version: Int,
    val worlds: LinkedHashMap<Int, World>
) : Serializable {
    companion object { private const val serialVersionUID: Long = 1L }
}
