package com.luokai.luoworldbox.core

import java.util.WeakHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real migration between the main world and its independent island worlds.
 * Travel is earned through flight, advanced cultivation, divine ascension or
 * gradually mastered dimensional affinity; it is never a player-only chemistry stat.
 */
object IslandWorldTravelSystems {
    private const val CHECK_INTERVAL = 3f
    private const val ARRIVAL_COOLDOWN = 180f
    private val checkAccumulators = WeakHashMap<World, Float>()

    fun canCrossVoid(creature: Creature): Boolean =
        creature.alive && (
            creature.flies ||
            creature.realm >= 2 ||
            creature.divineAscended ||
            creature.towerBestFloor >= 80 ||
            (creature.talent >= 0.82f && creature.mana >= creature.maxMana * 0.65f) ||
            creature.islandTravelSkill >= 1f
        )

    /** Transfers the actual creature object and its persistent identity into another box. */
    @Synchronized
    fun transferCreature(
        source: World,
        destination: World,
        creatureId: Int,
        preferredX: Float = destination.w * 0.5f,
        preferredY: Float = destination.h * 0.5f
    ): Boolean {
        if (source === destination) return false
        val creature = source.creatures.firstOrNull { it.id == creatureId && it.alive } ?: return false
        if (!canCrossVoid(creature) || creature.islandTravelCooldown > 0f) return false
        // A creature cannot leave while a live 99-Tower trial owns its simulation state.
        if (TowerSystems.isChallenging(source, creatureId)) return false
        val landing = findLanding(destination, creature, preferredX, preferredY) ?: return false

        // Ensure source-side lineage records exist before changing the creature's world-local ID.
        MetaSystems.onSpawn(source, creature)
        IdentitySystems.onSpawn(source, creature)
        SubspeciesSystems.onSpawn(source, creature)
        val oldId = creature.id
        val newId = destination.allocateTransferCreatureId()
        if (!destination.canAcceptTransferredCreature(creature, newId, landing.first, landing.second)) return false
        if (!source.removeTransferredCreature(creature)) return false

        creature.id = newId
        creature.x = landing.first
        creature.y = landing.second
        creature.tx = landing.first
        creature.ty = landing.second
        creature.hasTarget = false
        creature.chase = null
        creature.target = -1
        creature.kingdomId = -1
        creature.villageId = -1
        creature.homeIdx = -1
        creature.workTile = -1
        creature.inside = false
        creature.sleeping = false
        creature.act = Act.IDLE
        creature.actTimer = 0f
        creature.vesselType = 0
        creature.sectId = -1
        creature.divinePatronId = -1
        creature.islandTravelCooldown = ARRIVAL_COOLDOWN

        if (!destination.addTransferredCreature(creature)) {
            creature.id = oldId
            source.addTransferredCreature(creature)
            return false
        }

        PoliticsSystems.onCreatureMigrated(source, oldId)
        GodSystems.onCreatureMigrated(source, oldId)
        MetaSystems.transferCreature(source, destination, oldId, newId, creature)
        IdentitySystems.transferCreature(source, destination, oldId, newId, creature)
        SubspeciesSystems.transferCreature(source, destination, oldId, newId, creature)
        source.log("${creature.name.ifBlank { creature.sp.name }} crossed the dimensional void")
        destination.log("${creature.name.ifBlank { creature.sp.name }} arrived from another world")
        source.markAllDirty()
        destination.markAllDirty()
        return true
    }

    /** Called by the parent-world clock; at most one migrant leaves each box per check. */
    @Synchronized
    fun step(parent: World, dt: Float) {
        if (dt <= 0f) return
        val accumulated = (checkAccumulators[parent] ?: 0f) + dt
        if (accumulated < CHECK_INTERVAL) {
            checkAccumulators[parent] = accumulated
            return
        }
        checkAccumulators[parent] = accumulated - CHECK_INTERVAL
        val worlds = ArrayList<World>(1 + parent.islands.size)
        worlds.add(parent)
        IslandWorldSystems.allWorlds(parent).forEach { worlds.add(it.second) }
        if (worlds.size < 2) return

        for (source in worlds) {
            var candidate: Creature? = null
            var candidateWeightTotal = 0f
            for (creature in source.creatures) {
                if (!creature.alive || creature.inside || creature.islandTravelCooldown > 0f) continue
                val affinityGain = when {
                    creature.divineAscended -> 0.0025f
                    creature.realm >= 1 -> 0.0012f
                    creature.talent >= 0.55f -> 0.00055f
                    else -> 0f
                }
                if (affinityGain > 0f) {
                    creature.islandTravelSkill = (creature.islandTravelSkill + affinityGain * CHECK_INTERVAL).coerceAtMost(1f)
                }
                if (!canCrossVoid(creature)) continue
                // Weighted reservoir selection lets every capable resident get a chance;
                // it avoids one early list entry monopolizing all migration attempts.
                val weight = 1f + creature.islandTravelSkill * 3f
                candidateWeightTotal += weight
                if (source.rnd.nextFloat() * candidateWeightTotal < weight) candidate = creature
            }
            val traveller = candidate ?: continue
            val chance = (0.006f + traveller.islandTravelSkill * 0.012f).coerceAtMost(0.02f)
            if (source.rnd.nextFloat() >= chance) continue
            val destinations = worlds.filter { it !== source }
            if (destinations.isEmpty()) continue
            val destination = destinations[source.rnd.nextInt(destinations.size)]
            transferCreature(source, destination, traveller.id)
        }
    }

    private fun findLanding(
        world: World,
        creature: Creature,
        originX: Float,
        originY: Float
    ): Pair<Float, Float>? {
        val centerX = originX.coerceIn(1f, (world.w - 2).toFloat())
        val centerY = originY.coerceIn(1f, (world.h - 2).toFloat())
        if (safeLanding(world, creature, centerX, centerY)) return centerX to centerY
        for (radius in 1..48) {
            for (sample in 0 until 24) {
                val angle = sample * (2.0 * PI / 24.0)
                val x = (centerX + cos(angle).toFloat() * radius).coerceIn(0.5f, world.w - 1.5f)
                val y = (centerY + sin(angle).toFloat() * radius).coerceIn(0.5f, world.h - 1.5f)
                if (safeLanding(world, creature, x, y)) return x to y
            }
        }
        if (creature.flies) return centerX to centerY
        return null
    }

    private fun safeLanding(world: World, creature: Creature, x: Float, y: Float): Boolean {
        val tx = x.toInt()
        val ty = y.toInt()
        if (!world.inBounds(tx, ty)) return false
        val index = ty * world.w + tx
        if (world.fire[index].toInt() > 0 || world.bld[index] != 0) return false
        val tile = world.tiles[index].toInt()
        if (!creature.flies && tile in setOf(Tile.DEEP, Tile.LAVA, Tile.MOUNTAIN, Tile.CRYSTAL)) return false
        return true
    }
}
