package com.luokai.luoworldbox.core

import java.util.WeakHashMap
import com.luo.luoworldbox.core.SpatialIslandWorldLayout
import com.luokai.luoworldbox.core.civ.Content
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
    private const val JOURNEY_UPDATE_SECONDS = 0.25f
    private val checkAccumulators = WeakHashMap<World, Float>()
    private val journeyAccumulators = WeakHashMap<World, Float>()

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
        val naturalCrossing = canCrossVoid(creature)
        if (creature.islandTravelCooldown > 0f ||
            (!naturalCrossing && (nearestTransitGate(transitGatePositions(source), creature.x, creature.y) == null ||
                firstTransitGate(destination) == null))) return false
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
        creature.islandTravelling = false
        creature.islandTravelTargetId = -1
        creature.islandTravelProgress = 0f
        creature.islandTravelDuration = 0f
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
    /**
     * Begin a real crossing. The creature remains part of its source world while
     * travelling, but is removed from normal creature AI until it reaches the other box.
     */
    @Synchronized
    fun beginJourney(parent: World, source: World, destination: World, creature: Creature): Boolean {
        if (source === destination || creature.islandTravelling ||
            source.creatures.none { it === creature } ||
            creature.islandTravelCooldown > 0f || TowerSystems.isChallenging(source, creature.id)) return false
        val sourceGate = nearestTransitGate(transitGatePositions(source), creature.x, creature.y)
        val destinationGate = firstTransitGate(destination)
        val naturalCrossing = canCrossVoid(creature)
        if (!naturalCrossing && (sourceGate == null || destinationGate == null)) return false
        val destinationId = if (destination === parent) -1 else
            IslandWorldSystems.allWorlds(parent).firstOrNull { it.second === destination }?.first ?: return false
        val arrival = arrivalPoint(destination, creature)
        val landing = findLanding(destination, creature, arrival.first, arrival.second) ?: return false
        if (!destination.canAcceptTransferredCreature(creature, Int.MIN_VALUE, landing.first, landing.second)) return false

        fun center(world: World): Pair<Float, Float> {
            if (world === parent) return parent.w * 0.5f to parent.h * 0.5f
            val placement = SpatialIslandWorldLayout.placements(
                parent.w, IslandWorldSystems.allWorlds(parent).map { (id, box) -> Triple(id, box.w, box.h) }
            ).firstOrNull { IslandWorldSystems.worldFor(parent, it.islandId) === world }
            return if (placement == null) world.w * 0.5f to world.h * 0.5f
            else SpatialIslandWorldLayout.globalCenter(placement)
        }
        val from = center(source)
        val to = center(destination)
        val distance = kotlin.math.sqrt(
            (to.first - from.first) * (to.first - from.first) +
                (to.second - from.second) * (to.second - from.second)
        )
        val speed = (1f + creature.islandTravelSkill * 2f +
            (if (creature.flies) 1.5f else 0f) + creature.realm * 0.35f).coerceAtLeast(1f)
        val duration = (8f + distance * 0.055f / speed).coerceIn(8f, 90f)
        creature.islandTravelling = true
        creature.islandTravelTargetId = destinationId
        creature.islandTravelDuration = duration
        creature.islandTravelProgress = duration
        source.log("${creature.name.ifBlank { creature.sp.name }} began a dimensional crossing")
        return true
    }

    @Synchronized
    fun step(parent: World, dt: Float) {
        if (dt <= 0f) return
        val worlds = ArrayList<World>(1 + parent.islands.size)
        worlds.add(parent)
        IslandWorldSystems.allWorlds(parent).forEach { worlds.add(it.second) }
        if (worlds.size < 2) return

        // Journey progress is updated four times per simulated second, not every render tick.
        val journeyAccumulated = (journeyAccumulators[parent] ?: 0f) + dt
        if (journeyAccumulated >= JOURNEY_UPDATE_SECONDS) {
            val journeyDt = journeyAccumulated.coerceAtMost(0.5f)
            journeyAccumulators[parent] = (journeyAccumulated - journeyDt).coerceAtLeast(0f)
            for (source in worlds) {
                val travellers = source.creatures.filter { it.alive && it.islandTravelling }
                for (traveller in travellers) {
                    traveller.islandTravelProgress = (traveller.islandTravelProgress - journeyDt).coerceAtLeast(0f)
                    if (traveller.islandTravelProgress > 0f) continue
                    val destination = if (traveller.islandTravelTargetId == -1) parent
                        else IslandWorldSystems.worldFor(parent, traveller.islandTravelTargetId)
                    if (destination != null) {
                        val arrival = arrivalPoint(destination, traveller)
                        if (transferCreature(source, destination, traveller.id, arrival.first, arrival.second)) continue
                    }
                    traveller.islandTravelling = false
                    traveller.islandTravelTargetId = -1
                    traveller.islandTravelProgress = 0f
                    traveller.islandTravelDuration = 0f
                    traveller.islandTravelCooldown = 30f
                    source.log("${traveller.name.ifBlank { traveller.sp.name }} turned back from a failed dimensional crossing")
                }
            }
        }

        val accumulated = (checkAccumulators[parent] ?: 0f) + dt
        if (accumulated < CHECK_INTERVAL) {
            checkAccumulators[parent] = accumulated
            return
        }
        checkAccumulators[parent] = accumulated - CHECK_INTERVAL

        val gatesByWorld = worlds.associateWith { transitGatePositions(it) }
        for (source in worlds) {
            val sourceGates = gatesByWorld[source].orEmpty()
            var candidate: Creature? = null
            var candidateWeightTotal = 0f
            for (creature in source.creatures) {
                if (!creature.alive || creature.inside || creature.islandTravelling ||
                    creature.islandTravelCooldown > 0f) continue
                val affinityGain = when {
                    creature.divineAscended -> 0.0025f
                    creature.realm >= 1 -> 0.0012f
                    creature.talent >= 0.55f -> 0.00055f
                    else -> 0f
                }
                if (affinityGain > 0f) {
                    creature.islandTravelSkill = (creature.islandTravelSkill + affinityGain * CHECK_INTERVAL).coerceAtMost(1f)
                }
                if (!canCrossVoid(creature) && nearestTransitGate(sourceGates, creature.x, creature.y) == null) continue
                val weight = 1f + creature.islandTravelSkill * 3f
                candidateWeightTotal += weight
                if (source.rnd.nextFloat() * candidateWeightTotal < weight) candidate = creature
            }
            val traveller = candidate ?: continue
            val chance = (0.006f + traveller.islandTravelSkill * 0.012f).coerceAtMost(0.02f)
            if (source.rnd.nextFloat() >= chance) continue
            val natural = canCrossVoid(traveller)
            val destinations = worlds.filter {
                it !== source && (natural || !gatesByWorld[it].isNullOrEmpty())
            }
            if (destinations.isEmpty()) continue
            val destination = destinations[source.rnd.nextInt(destinations.size)]
            beginJourney(parent, source, destination, traveller)
        }
    }

    /** Shared landing anchor used by both travel simulation and the visible journey arc. */
    fun arrivalPoint(destination: World, creature: Creature): Pair<Float, Float> {
        val center = destination.w * 0.5f to destination.h * 0.5f
        return if (canCrossVoid(creature)) center else firstTransitGate(destination) ?: center
    }

    /** Civilization-built dimensional infrastructure: portal gates, celestial gates and spaceports. */
    private val transitGateTypes: Set<Int> by lazy {
        setOfNotNull(
            Content.buildingById["portal_gate"]?.index,
            Content.buildingById["celestial_gate"]?.index,
            Content.buildingById["spaceport"]?.index
        )
    }

    private fun transitGatePositions(world: World): List<Pair<Float, Float>> {
        if (transitGateTypes.isEmpty()) return emptyList()
        val result = ArrayList<Pair<Float, Float>>()
        for (village in world.villages) for (building in village.buildings) {
            if (building.type in transitGateTypes) result.add((building.x + 0.5f) to (building.y + 0.5f))
        }
        return result
    }

    private fun nearestTransitGate(gates: List<Pair<Float, Float>>, x: Float, y: Float, radius: Float = 22f): Pair<Float, Float>? {
        val radiusSquared = radius * radius
        var bestDistance = radiusSquared
        var best: Pair<Float, Float>? = null
        for (gate in gates) {
            val dx = gate.first - x
            val dy = gate.second - y
            val distance = dx * dx + dy * dy
            if (distance <= bestDistance) {
                bestDistance = distance
                best = gate
            }
        }
        return best
    }

    private fun firstTransitGate(world: World): Pair<Float, Float>? =
        transitGatePositions(world).firstOrNull()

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
