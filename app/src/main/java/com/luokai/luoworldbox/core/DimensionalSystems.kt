package com.luokai.luoworldbox.core

import java.io.File
import java.io.InputStream
import java.io.ObjectStreamClass
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable
import java.util.WeakHashMap
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

/** A persistent four-spatial-dimensional construction anchored to the existing world. */
data class DimensionalStructure(
    val id: Int, val name: String, val form: String,
    var x: Float, var y: Float, var z: Float, var w: Float, var scale: Float = 1f
) : Serializable

data class DimensionalCell(
    val x: Int, val y: Int, val z: Int, val w: Int, val material: String
) : Serializable

data class DimensionalLifeForm(val id: Int, val species: String, var x: Float, var y: Float, var z: Float, var w: Float, var health: Float = 100f, var energy: Float = 1f, var age: Float = 0f, var adaptation: Float = 0f, var thinkTimer: Float = 0f, var alive: Boolean = true, var reproductionCooldown: Float = 0f, var generation: Int = 0) : Serializable

/** Persistent lifecycle state for a World Seed structure in the four-dimensional habitat. */
data class DimensionalWorldSeed(
    val structureId: Int,
    var maturity: Float = 0f,
    var stability: Float = 0.55f,
    var biomass: Float = 0f,
    var ecosystemAwakened: Boolean = false
) : Serializable {
    val stage: String get() = when {
        maturity >= 1f -> "Self-sustaining"
        maturity >= 0.75f -> "Biosphere"
        maturity >= 0.5f -> "Primordial"
        maturity >= 0.3f -> "Atmosphere"
        maturity >= 0.12f -> "Crystallizing"
        else -> "Dormant"
    }
}

/** Kept byte-for-byte schema-compatible with the first released 4D save class. */
class DimensionalState : Serializable {
    var observerW: Float = 0f
    var observerZ: Float = 0f
    var nextId: Int = 1
    var nextForm: Int = 0
    val structures = ArrayList<DimensionalStructure>()

    companion object { private const val serialVersionUID: Long = 1612876068032573844L }
}

class DimensionalCameraState {
    var xw: Float = 0f
    var yw: Float = 0f
    var zw: Float = 0f
    var xy: Float = 0f
    var xz: Float = 0f
    var yz: Float = 0f
}

/** Compatibility reader for the short-lived intermediate 4D save schema. */
class DimensionalStateIntermediateCompat : Serializable {
    var version: Int = 1
    var observerW: Float = 0f
    var observerZ: Float = 0f
    var nextId: Int = 1
    var nextForm: Int = 0
    var nextMaterial: Int = 0
    val structures = ArrayList<DimensionalStructure>()
    val cells = ArrayList<DimensionalCell>()

    companion object { private const val serialVersionUID: Long = 4232281567495990791L }
}

/** Compatibility reader for the first released 4D save schema. */
class DimensionalStateLegacyCompat : Serializable {
    var observerW: Float = 0f
    var observerZ: Float = 0f
    var nextId: Int = 1
    var nextForm: Int = 0
    val structures = ArrayList<DimensionalStructure>()

    companion object { private const val serialVersionUID: Long = 1612876068032573844L }
}

/** New saves are versioned data envelopes and never serialize DimensionalState as a nested object. */
class DimensionalSaveEnvelope(
    var version: Int = 1,
    var observerW: Float = 0f,
    var observerZ: Float = 0f,
    var nextId: Int = 1,
    var nextForm: Int = 0,
    val structures: ArrayList<DimensionalStructure> = ArrayList(),
    val cells: ArrayList<DimensionalCell> = ArrayList(),
    var nextMaterial: Int = 0,
    var cameraXW: Float = 0f,
    var cameraYW: Float = 0f,
    var cameraZW: Float = 0f,
    var cameraXY: Float = 0f,
    var cameraXZ: Float = 0f,
    var cameraYZ: Float = 0f,
    var lifeForms: ArrayList<DimensionalLifeForm>? = ArrayList(),
    var nextLifeId: Int = 1,
    var worldSeeds: ArrayList<DimensionalWorldSeed>? = ArrayList()
) : Serializable {
    companion object { private const val serialVersionUID: Long = 1L }
}

private class DimensionalObjectInputStream(input: InputStream) : ObjectInputStream(input) {
    override fun readClassDescriptor(): ObjectStreamClass {
        val descriptor = super.readClassDescriptor()
        if (descriptor.name != "com.luokai.luoworldbox.core.DimensionalState") return descriptor
        return when (descriptor.serialVersionUID) {
            1612876068032573844L -> ObjectStreamClass.lookup(DimensionalStateLegacyCompat::class.java)
            4232281567495990791L -> ObjectStreamClass.lookup(DimensionalStateIntermediateCompat::class.java)
            else -> descriptor
        }
    }
}

object DimensionalSystems {
    private val states = WeakHashMap<World, DimensionalState>()
    private val cellsByWorld = WeakHashMap<World, ArrayList<DimensionalCell>>()
    private val nextMaterialByWorld = WeakHashMap<World, Int>()
    private val camerasByWorld = WeakHashMap<World, DimensionalCameraState>()
    private val lifeFormsByWorld = WeakHashMap<World, ArrayList<DimensionalLifeForm>>()
    private val nextLifeIdByWorld = WeakHashMap<World, Int>()
    private val worldSeedsByWorld = WeakHashMap<World, ArrayList<DimensionalWorldSeed>>()
    private val forms = arrayOf(
        "Tesseract Anchor", "W-Gate", "Hyper Habitat", "Axiom Observatory",
        "Dimensional Foundry", "Hyper Garden", "Foldspace Tower", "World Seed"
    )
    private val materials = arrayOf("Axiom Glass", "Voidsilver", "Chronal Crystal", "Lifeweave", "Stellar Bone", "Voidstone", "Memory Crystal")

    @Synchronized fun state(world: World): DimensionalState = states.getOrPut(world) { DimensionalState() }
    @Synchronized fun camera(world: World): DimensionalCameraState = camerasByWorld.getOrPut(world) { DimensionalCameraState() }
    @Synchronized fun snapshot(world: World): List<DimensionalStructure> = state(world).structures.map { it.copy() }
    @Synchronized fun cells(world: World): MutableList<DimensionalCell> = cellsByWorld.getOrPut(world) { ArrayList() }
    @Synchronized fun snapshotCells(world: World): List<DimensionalCell> = cells(world).toList()
    @Synchronized fun lifeForms(world: World): MutableList<DimensionalLifeForm> = lifeFormsByWorld.getOrPut(world) { ArrayList() }
    @Synchronized fun snapshotLifeForms(world: World): List<DimensionalLifeForm> = lifeForms(world).map { it.copy() }
    @Synchronized fun worldSeeds(world: World): MutableList<DimensionalWorldSeed> =
        worldSeedsByWorld.getOrPut(world) { ArrayList() }
    @Synchronized fun snapshotWorldSeeds(world: World): List<DimensionalWorldSeed> =
        worldSeeds(world).map { it.copy() }

    @Synchronized fun worldSeed(world: World, structureId: Int): DimensionalWorldSeed? =
        worldSeeds(world).firstOrNull { it.structureId == structureId }

    /** Human-readable status and exact local requirements for one authored World Seed. */
    @Synchronized fun describeWorldSeed(world: World, structureId: Int): String? {
        val seed = worldSeed(world, structureId) ?: return null
        val anchor = state(world).structures.firstOrNull { it.id == structureId && it.form == "World Seed" } ?: return null
        val biome = DimensionalTerrain.biomeAt(world.seed, anchor.x, anchor.y, anchor.z, anchor.w)
        var nearbyLife = 0
        for (life in lifeForms(world)) {
            if (!life.alive) continue
            val dx = life.x - anchor.x
            val dy = life.y - anchor.y
            val dz = (life.z - anchor.z) * 0.45f
            val dw = (life.w - anchor.w) * 0.45f
            if (dx * dx + dy * dy + dz * dz + dw * dw <= 144f) nearbyLife++
        }
        return buildString {
            appendLine("GENESIS STAGE: " + seed.stage)
            appendLine("Maturity: " + "%.1f".format(seed.maturity * 100f) + "%")
            appendLine("Stability: " + "%.1f".format(seed.stability * 100f) + "%")
            appendLine("Biomass: " + "%.1f".format(seed.biomass * 100f) + "%")
            appendLine("4D biome: " + biome.title)
            appendLine("Local hazard: " + biome.hazard)
            val pressure = hazardPressure(biome)
            appendLine("Hazard pressure: " + "%.0f".format(pressure * 100f) + "%")
            appendLine("Nearby life-forms: " + nearbyLife)
            appendLine("Hazard response: " + if (seed.stability < 0.4f) "critical — tend with native resource" else if (pressure >= 0.65f) "high — stability requires active care" else "stable — natural recovery possible")
            appendLine("Native ecosystem: " + if (seed.ecosystemAwakened) "awakened" else "not yet awakened")
            append("Tending requires one " + biome.resource + " cell within the seed's local 4D habitat.")
        }
    }

    /** Consume a matching nearby 4D resource to accelerate and stabilise a World Seed. */
    @Synchronized fun tendWorldSeed(world: World, structureId: Int): Boolean {
        val seed = worldSeed(world, structureId) ?: return false
        val anchor = state(world).structures.firstOrNull { it.id == structureId && it.form == "World Seed" } ?: return false
        val biome = DimensionalTerrain.biomeAt(world.seed, anchor.x, anchor.y, anchor.z, anchor.w)
        val resourceIndex = cells(world).indexOfFirst { cell ->
            if (cell.material != biome.resource) false
            else {
                val dx = cell.x - anchor.x
                val dy = cell.y - anchor.y
                val dz = (cell.z - anchor.z) * 0.45f
                val dw = (cell.w - anchor.w) * 0.45f
                dx * dx + dy * dy + dz * dz + dw * dw <= 100f
            }
        }
        if (resourceIndex < 0) return false
        cells(world).removeAt(resourceIndex)
        seed.maturity = (seed.maturity + 0.04f).coerceAtMost(1f)
        seed.stability = (seed.stability + 0.12f).coerceAtMost(0.98f)
        seed.biomass = (seed.maturity * (0.65f + seed.stability * 0.35f)).coerceIn(0f, 1f)
        if (!seed.ecosystemAwakened && seed.maturity >= 0.75f && seed.stability >= 0.45f &&
            lifeForms(world).size < 500) {
            if (spawnLifeForm(world, anchor.x, anchor.y, anchor.z, anchor.w, "Lifeweave Sylph") != null) {
                seed.ecosystemAwakened = true
                world.log(anchor.name + " awakened its first native life-form")
            }
        }
        world.log(anchor.name + " absorbed " + biome.resource + "; maturity and stability increased")
        return true
    }

    /** Normalised hazard pressure used by seed growth and recovery (0 = benign, 1 = extreme). */
    private fun hazardPressure(biome: DimensionalBiome): Float = when (biome) {
        DimensionalBiome.LIFEWEAVE_BASIN -> 0.34f
        DimensionalBiome.AXIOM_PLAINS -> 0.22f
        DimensionalBiome.GRAVITY_GARDEN -> 0.42f
        DimensionalBiome.CHRONAL_FOREST -> 0.46f
        DimensionalBiome.MEMORY_EXPANSE -> 0.48f
        DimensionalBiome.STELLAR_CRAGS -> 0.66f
        DimensionalBiome.VOID_OCEAN -> 0.58f
        DimensionalBiome.FOLDSPACE_RIFT -> 0.82f
    }

    /** Advance seeded habitats slowly; local 4D ecology and nearby life determine their growth. */
    @Synchronized fun stepWorldSeeds(world: World, deltaSeconds: Float) {
        val dt = deltaSeconds.coerceIn(0f, 2f)
        if (dt <= 0f) return
        val structures = state(world).structures.associateBy { it.id }
        val seeds = worldSeeds(world)
        val inhabitants = lifeForms(world)
        seeds.removeAll { it.structureId !in structures || structures[it.structureId]?.form != "World Seed" }
        for (seed in seeds) {
            val anchor = structures[seed.structureId] ?: continue
            val biome = DimensionalTerrain.biomeAt(world.seed, anchor.x, anchor.y, anchor.z, anchor.w)
            val suitability = when (biome) {
                DimensionalBiome.LIFEWEAVE_BASIN -> 1.35f
                DimensionalBiome.AXIOM_PLAINS -> 1.08f
                DimensionalBiome.GRAVITY_GARDEN -> 0.96f
                DimensionalBiome.CHRONAL_FOREST -> 0.92f
                DimensionalBiome.MEMORY_EXPANSE -> 0.86f
                DimensionalBiome.STELLAR_CRAGS -> 0.72f
                DimensionalBiome.VOID_OCEAN -> 0.64f
                DimensionalBiome.FOLDSPACE_RIFT -> 0.38f
            }
            var nearbyLife = 0
            for (life in inhabitants) {
                if (!life.alive) continue
                val dx = life.x - anchor.x
                val dy = life.y - anchor.y
                val dz = (life.z - anchor.z) * 0.45f
                val dw = (life.w - anchor.w) * 0.45f
                if (dx * dx + dy * dy + dz * dz + dw * dw <= 144f) nearbyLife++
            }
            val pressure = hazardPressure(biome)
            val localSupport = nearbyLife.coerceAtMost(8) * 0.0000015f
            val growth = (0.000025f + suitability * 0.000035f) *
                (0.55f + seed.stability * 0.45f) * (1f - pressure * 0.35f) +
                nearbyLife.coerceAtMost(8) * 0.000002f
            seed.maturity = (seed.maturity + dt * growth).coerceAtMost(1f)
            // Harsh dimensional hazards erode stability; suitable biomes and living neighbours
            // help the seed recover. This is deliberately gradual so a seed never fails in one tick.
            val stabilityDelta = ((suitability - 0.62f) * 0.000012f -
                pressure * 0.000008f + localSupport) * dt
            seed.stability = (seed.stability + stabilityDelta).coerceIn(0.05f, 0.98f)
            seed.biomass = (seed.maturity * (0.65f + seed.stability * 0.35f)).coerceIn(0f, 1f)
            if (!seed.ecosystemAwakened && seed.maturity >= 0.75f && seed.stability >= 0.45f &&
                inhabitants.size < 500) {
                val awakened = spawnLifeForm(world, anchor.x, anchor.y, anchor.z, anchor.w, "Lifeweave Sylph")
                if (awakened != null) {
                    seed.ecosystemAwakened = true
                    world.log(anchor.name + " awakened its first native life-form")
                }
            }
        }
    }
    private val lifeSpecies = arrayOf("Axiom Grazer", "Void Ray", "Chronal Moth", "Stellar Carapace", "Lifeweave Sylph", "Foldspace Stalker", "Gravity Koi", "Memory Wisp")

    @Synchronized fun spawnLifeForm(world: World, x: Float, y: Float, z: Float, w: Float, species: String? = null): DimensionalLifeForm? {
        val inhabitants = lifeForms(world)
        if (inhabitants.size >= 500) return null
        val px = x.coerceIn(0f, (world.w - 1).toFloat())
        val py = y.coerceIn(0f, (world.h - 1).toFloat())
        val pz = z.coerceIn(-100000f, 100000f)
        val pw = w.coerceIn(-100000f, 100000f)
        val biome = DimensionalTerrain.biomeAt(world.seed, px, py, pz, pw)
        val chosen = species?.takeIf { it in lifeSpecies } ?: lifeSpecies[biome.ordinal]
        val id = nextLifeIdByWorld[world] ?: 1
        nextLifeIdByWorld[world] = id + 1
        val form = DimensionalLifeForm(id, chosen, px, py, pz, pw)
        inhabitants.add(form)
        world.log(chosen + " emerged in " + biome.title + " at Z=" + pz.toInt() + " W=" + pw.toInt())
        return form
    }

    @Synchronized fun stepLifeForms(world: World, deltaSeconds: Float) {
        val dt = deltaSeconds.coerceIn(0f, 2f)
        if (dt <= 0f) return
        stepWorldSeeds(world, dt)
        val inhabitants = lifeForms(world)
        val offspring = ArrayList<DimensionalLifeForm>()
        for (life in inhabitants) {
            if (!life.alive) continue
            life.age += dt / 60f
            life.reproductionCooldown = (life.reproductionCooldown - dt).coerceAtLeast(0f)
            life.energy = (life.energy - dt * 0.00055f).coerceIn(0f, 1f)
            life.thinkTimer -= dt
            val biome = DimensionalTerrain.biomeAt(world.seed, life.x, life.y, life.z, life.w)
            val native = lifeSpecies.getOrNull(biome.ordinal) == life.species
            val suitability = if (native) 1f else if (biome == DimensionalBiome.LIFEWEAVE_BASIN) 0.72f else 0.42f
            life.adaptation = (life.adaptation + dt * (if (suitability > 0.7f) 0.002f else 0.00035f)).coerceIn(0f, 1f)
            if (suitability > 0.7f) {
                life.health = (life.health + dt * 0.025f).coerceAtMost(100f)
                life.energy = (life.energy + dt * 0.00085f).coerceAtMost(1f)
            } else {
                val hazardExposure = (1f - life.adaptation) * (1f - suitability)
                life.health = (life.health - dt * (0.006f + hazardExposure * 0.012f)).coerceAtLeast(0f)
            }
            if (life.energy <= 0.02f) life.health = (life.health - dt * 0.018f).coerceAtLeast(0f)

            if (life.thinkTimer <= 0f) {
                val predator = life.species == "Void Ray" || life.species == "Foldspace Stalker"
                val preySpecies = setOf("Axiom Grazer", "Chronal Moth", "Lifeweave Sylph", "Memory Wisp")
                var nearestPrey: DimensionalLifeForm? = null
                var nearestPreyDistance = 9f
                var nearestMate: DimensionalLifeForm? = null
                var nearestMateDistance = 4f
                for (other in inhabitants) {
                    if (other === life || !other.alive) continue
                    val dx = other.x - life.x
                    val dy = other.y - life.y
                    val dz = other.z - life.z
                    val dw = other.w - life.w
                    val distance4 = dx * dx + dy * dy + dz * dz + dw * dw
                    if (predator && other.species in preySpecies && distance4 < nearestPreyDistance) {
                        nearestPrey = other
                        nearestPreyDistance = distance4
                    }
                    if (other.species == life.species && other.id > life.id && distance4 < nearestMateDistance &&
                        life.age >= 0.5f && other.age >= 0.5f && life.health >= 70f && other.health >= 70f &&
                        life.energy >= 0.65f && other.energy >= 0.65f && life.reproductionCooldown <= 0f &&
                        other.reproductionCooldown <= 0f && offspring.size + inhabitants.size < 500) {
                        nearestMate = other
                        nearestMateDistance = distance4
                    }
                }
                if (nearestPrey != null) {
                    val prey = nearestPrey
                    prey.health = (prey.health - 65f).coerceAtLeast(0f)
                    if (prey.health <= 0f) {
                        prey.alive = false
                        world.log(life.species + " consumed a " + prey.species + " across the 4D habitat")
                    }
                    life.energy = (life.energy + 0.32f).coerceAtMost(1f)
                    life.health = (life.health + 2f).coerceAtMost(100f)
                }
                if (nearestMate != null && inhabitants.size + offspring.size < 500) {
                    val mate = nearestMate
                    val child = DimensionalLifeForm(
                        nextLifeIdByWorld[world] ?: 1, life.species,
                        (life.x + mate.x) * 0.5f, (life.y + mate.y) * 0.5f,
                        (life.z + mate.z) * 0.5f, (life.w + mate.w) * 0.5f,
                        health = 85f, energy = 0.8f, generation = maxOf(life.generation, mate.generation) + 1
                    )
                    nextLifeIdByWorld[world] = child.id + 1
                    offspring.add(child)
                    life.energy = (life.energy - 0.22f).coerceAtLeast(0f)
                    mate.energy = (mate.energy - 0.22f).coerceAtLeast(0f)
                    life.reproductionCooldown = 45f
                    mate.reproductionCooldown = 45f
                    world.log(life.species + " lineage reproduced in four-dimensional space")
                }
                val phase = life.age * 1.73f + life.id * 0.618f
                val drift = 0.35f + life.adaptation * 0.65f
                life.x = (life.x + kotlin.math.sin(phase) * drift).coerceIn(0f, (world.w - 1).toFloat())
                life.y = (life.y + kotlin.math.cos(phase * 0.83f) * drift).coerceIn(0f, (world.h - 1).toFloat())
                val dimensionalDrift = if (life.species == "Void Ray" || life.species == "Gravity Koi") 0.85f else 0.45f
                life.z = (life.z + kotlin.math.sin(phase * 0.47f) * drift * dimensionalDrift).coerceIn(-100000f, 100000f)
                life.w = (life.w + kotlin.math.cos(phase * 0.39f) * drift * dimensionalDrift).coerceIn(-100000f, 100000f)
                life.thinkTimer = 1.25f + (life.id % 7) * 0.17f
            }
            if (life.health <= 0f) {
                life.alive = false
                world.log(life.species + " faded from its four-dimensional habitat")
            }
        }
        if (offspring.isNotEmpty()) inhabitants.addAll(offspring)
    }
    fun forms(): List<String> = forms.toList()
    fun materials(): List<String> = materials.toList()

    @Synchronized fun placeCell(world: World, x: Float, y: Float, z: Float, w: Float): DimensionalCell? {
        val s = state(world)
        val cx = x.roundToInt().coerceIn(0, world.w - 1)
        val cy = y.roundToInt().coerceIn(0, world.h - 1)
        val cz = z.roundToInt().coerceIn(-100000, 100000)
        val cw = w.roundToInt().coerceIn(-100000, 100000)
        val nextMaterial = nextMaterialByWorld[world] ?: 0
        nextMaterialByWorld[world] = nextMaterial + 1
        val material = materials[Math.floorMod(nextMaterial, materials.size)]
        val cell = DimensionalCell(cx, cy, cz, cw, material)
        val cellList = cells(world)
        val old = cellList.indexOfFirst { it.x == cx && it.y == cy && it.z == cz && it.w == cw }
        if (old >= 0) cellList[old] = cell
        else {
            if (cellList.size >= 10000) return null
            cellList.add(cell)
        }
        return cell
    }

    data class HarvestResult(val biome: DimensionalBiome, val cell: DimensionalCell)

    /** Extracts the resource native to the exact four-dimensional biome slice. */
    @Synchronized fun harvestResource(world: World, x: Float, y: Float, z: Float, w: Float): HarvestResult? {
        val cx = x.roundToInt().coerceIn(0, world.w - 1)
        val cy = y.roundToInt().coerceIn(0, world.h - 1)
        val cz = z.roundToInt().coerceIn(-100000, 100000)
        val cw = w.roundToInt().coerceIn(-100000, 100000)
        val biome = DimensionalTerrain.biomeAt(world.seed, cx.toFloat(), cy.toFloat(), cz.toFloat(), cw.toFloat())
        val resource = biome.resource
        if (resource !in materials) return null
        val cell = DimensionalCell(cx, cy, cz, cw, resource)
        val cellList = cells(world)
        val old = cellList.indexOfFirst { it.x == cx && it.y == cy && it.z == cz && it.w == cw }
        if (old >= 0) cellList[old] = cell
        else {
            if (cellList.size >= 10000) return null
            cellList.add(cell)
        }
        world.log("Harvested $resource from ${biome.title} at Z=$cz W=$cw")
        return HarvestResult(biome, cell)
    }

    @Synchronized fun removeCell(world: World, x: Float, y: Float, z: Float, w: Float): Boolean {
        val cx = x.roundToInt(); val cy = y.roundToInt(); val cz = z.roundToInt(); val cw = w.roundToInt()
        return cells(world).removeAll { it.x == cx && it.y == cy && it.z == cz && it.w == cw }
    }

    @Synchronized fun nearestCell(world: World, x: Float, y: Float, z: Float, w: Float, radius: Float): DimensionalCell? =
        cells(world).asSequence().map { cell -> cell to (
            (cell.x - x) * (cell.x - x) + (cell.y - y) * (cell.y - y) +
                (cell.z - z) * (cell.z - z) * 0.18f + (cell.w - w) * (cell.w - w) * 0.18f
            ) }.filter { it.second <= radius * radius }.minByOrNull { it.second }?.first

    @Synchronized fun moveObserver(world: World, deltaW: Float): Float {
        val s = state(world)
        s.observerW = (s.observerW + deltaW.coerceIn(-8f, 8f)).coerceIn(-100000f, 100000f)
        return s.observerW
    }

    @Synchronized fun setObserverW(world: World, w: Float): Float {
        state(world).observerW = w.coerceIn(-100000f, 100000f)
        return state(world).observerW
    }

    @Synchronized fun moveObserverZ(world: World, deltaZ: Float): Float {
        val s = state(world)
        s.observerZ = (s.observerZ + deltaZ.coerceIn(-8f, 8f)).coerceIn(-100000f, 100000f)
        return s.observerZ
    }

    @Synchronized fun rotateCamera(
        world: World, deltaXW: Float, deltaYW: Float, deltaZW: Float,
        deltaXY: Float = 0f, deltaXZ: Float = 0f, deltaYZ: Float = 0f
    ) {
        val c = camera(world)
        val fullTurn = (Math.PI * 2.0).toFloat()
        val halfTurn = (Math.PI).toFloat()
        fun wrap(value: Float): Float {
            var result = value % fullTurn
            if (result > halfTurn) result -= fullTurn
            if (result < -halfTurn) result += fullTurn
            return result
        }
        c.xw = wrap(c.xw + deltaXW.coerceIn(-1f, 1f))
        c.yw = wrap(c.yw + deltaYW.coerceIn(-1f, 1f))
        c.zw = wrap(c.zw + deltaZW.coerceIn(-1f, 1f))
        c.xy = wrap(c.xy + deltaXY.coerceIn(-1f, 1f))
        c.xz = wrap(c.xz + deltaXZ.coerceIn(-1f, 1f))
        c.yz = wrap(c.yz + deltaYZ.coerceIn(-1f, 1f))
    }

    @Synchronized fun create(world: World, x: Float, y: Float, z: Float = 0f): DimensionalStructure? {
        val s = state(world)
        if (s.structures.size >= 2000) return null
        val id = s.nextId++
        val form = forms[Math.floorMod(s.nextForm++, forms.size)]
        if (form == "World Seed" && worldSeeds(world).size >= 128) return null
        val item = DimensionalStructure(
            id, form + " #" + id, form,
            x.coerceIn(0f, (world.w - 1).toFloat()),
            y.coerceIn(0f, (world.h - 1).toFloat()),
            z.coerceIn(-10000f, 10000f), s.observerW,
            if (form == "World Seed") 1.35f else 1f
        )
        s.structures.add(item)
        if (form == "World Seed") worldSeeds(world).add(DimensionalWorldSeed(id))
        world.log("A fourth-dimensional " + form + " was authored at W=" + "%.2f".format(item.w))
        return item
    }

    @Synchronized fun moveTo(world: World, id: Int, x: Float, y: Float): Boolean {
        val item = state(world).structures.firstOrNull { it.id == id } ?: return false
        item.x = x.coerceIn(0f, (world.w - 1).toFloat())
        item.y = y.coerceIn(0f, (world.h - 1).toFloat())
        return true
    }

    @Synchronized fun moveStructureW(world: World, id: Int, deltaW: Float): Float? {
        val item = state(world).structures.firstOrNull { it.id == id } ?: return null
        item.w = (item.w + deltaW.coerceIn(-8f, 8f)).coerceIn(-100000f, 100000f)
        return item.w
    }

    @Synchronized fun enterGate(world: World, id: Int): Boolean {
        val gate = state(world).structures.firstOrNull { it.id == id && it.form == "W-Gate" } ?: return false
        state(world).observerZ = gate.z.coerceIn(-100000f, 100000f)
        state(world).observerW = gate.w.coerceIn(-100000f, 100000f)
        world.log("Entered ${gate.name}; observer shifted to Z=" + gate.z + " W=" + gate.w)
        return true
    }

    @Synchronized fun moveStructureZ(world: World, id: Int, deltaZ: Float): Float? {
        val item = state(world).structures.firstOrNull { it.id == id } ?: return null
        item.z = (item.z + deltaZ.coerceIn(-8f, 8f)).coerceIn(-100000f, 100000f)
        return item.z
    }

    @Synchronized fun delete(world: World, id: Int): Boolean {
        val removed = state(world).structures.removeAll { it.id == id }
        if (removed) worldSeeds(world).removeAll { it.structureId == id }
        return removed
    }

    @Synchronized fun nearest(world: World, x: Float, y: Float, observerZ: Float, observerW: Float, radius: Float): DimensionalStructure? =
        state(world).structures.asSequence()
            .map { item -> item to ((item.x - x) * (item.x - x) + (item.y - y) * (item.y - y) +
                (item.z - observerZ) * (item.z - observerZ) * 0.18f +
                (item.w - observerW) * (item.w - observerW) * 0.18f) }
            .filter { it.second <= radius * radius }
            .minByOrNull { it.second }?.first

    fun describe(world: World): String {
        val s = state(world)
        return buildString {
            appendLine("FOUR-SPATIAL-DIMENSIONAL OBSERVATION")
            appendLine("Observer Z-coordinate: " + "%.2f".format(s.observerZ))
            appendLine("Observer W-coordinate: " + "%.2f".format(s.observerW))
            val camera = camera(world)
            appendLine("4D camera XW/YW/ZW: " + "%.2f".format(camera.xw) + " / " + "%.2f".format(camera.yw) + " / " + "%.2f".format(camera.zw))
            appendLine("Independent spatial axes: X, Y, Z, W")
            appendLine("Constructed 4D objects: " + s.structures.size + " / 2000")
            appendLine("Authored 4D hypervoxels: " + cells(world).size + " / 10000")
            appendLine("Living 4D organisms: " + lifeForms(world).count { it.alive } + " / 500")
            appendLine("World Seeds: " + worldSeeds(world).size + " / 128")
            val biome = DimensionalTerrain.biomeAt(world.seed, world.w * 0.5f, world.h * 0.5f, s.observerZ, s.observerW)
            appendLine("Current 4D biome: " + biome.title)
            appendLine("Resource signature: " + biome.resource)
            appendLine("Dimensional hazard: " + biome.hazard)
            appendLine("The view projects four-dimensional geometry into a navigable cross-section.")
            appendLine("Moving along W changes the observed slice; structures retain independent W coordinates.")
            appendLine()
            if (s.structures.isEmpty()) appendLine("No dimensional structures have been created yet.")
            for (item in s.structures.takeLast(80).asReversed()) {
                appendLine("#" + item.id + " " + item.name)
                appendLine("X=" + "%.1f".format(item.x) + " Y=" + "%.1f".format(item.y) +
                    " Z=" + "%.1f".format(item.z) + " W=" + "%.2f".format(item.w))
            }
            for (seed in worldSeeds(world).takeLast(20).asReversed()) {
                val anchor = s.structures.firstOrNull { it.id == seed.structureId } ?: continue
                appendLine("WORLD SEED #" + seed.structureId + " — " + seed.stage)
                appendLine("Maturity=" + "%.1f".format(seed.maturity * 100f) + "% Stability=" +
                    "%.1f".format(seed.stability * 100f) + "% Biomass=" + "%.1f".format(seed.biomass * 100f) + "%")
                appendLine("Native ecosystem: " + if (seed.ecosystemAwakened) "awakened" else "forming")
                appendLine("Anchor: X=" + anchor.x.toInt() + " Y=" + anchor.y.toInt() +
                    " Z=" + anchor.z.toInt() + " W=" + anchor.w.toInt())
            }
        }
    }

    /** Perspective projection of one tesseract vertex into a 3D view volume. */
    fun projectVertex(index: Int, angle: Float): FloatArray {
        require(index in 0..15)
        val result = FloatArray(4)
        projectVertexInto(index, angle, angle * 0.73f, angle * 0.51f, 0f, 0f, 0f, result, 0)
        return result
    }

    fun projectVertices(angle: Float, output: FloatArray) =
        projectVertices(angle, angle * 0.73f, angle * 0.51f, output)

    fun projectVertices(angleXW: Float, angleYW: Float, angleZW: Float, output: FloatArray) =
        projectVertices(angleXW, angleYW, angleZW, 0f, 0f, 0f, output)

    fun projectVertices(
        angleXW: Float, angleYW: Float, angleZW: Float,
        angleXY: Float, angleXZ: Float, angleYZ: Float, output: FloatArray
    ) {
        require(output.size >= 64)
        for (index in 0..15) projectVertexInto(index, angleXW, angleYW, angleZW, angleXY, angleXZ, angleYZ, output, index * 4)
    }

    private fun projectVertexInto(
        index: Int, angleXW: Float, angleYW: Float, angleZW: Float,
        angleXY: Float, angleXZ: Float, angleYZ: Float, output: FloatArray, offset: Int
    ) {
        var x = if (index and 1 == 0) -1f else 1f
        var y = if (index and 2 == 0) -1f else 1f
        var z = if (index and 4 == 0) -1f else 1f
        var w = if (index and 8 == 0) -1f else 1f
        var nx = x * cos(angleXY) - y * sin(angleXY)
        var ny = x * sin(angleXY) + y * cos(angleXY)
        x = nx; y = ny
        nx = x * cos(angleXZ) - z * sin(angleXZ)
        val nz0 = x * sin(angleXZ) + z * cos(angleXZ)
        x = nx; z = nz0
        ny = y * cos(angleYZ) - z * sin(angleYZ)
        val nz1 = y * sin(angleYZ) + z * cos(angleYZ)
        y = ny; z = nz1
        nx = x * cos(angleXW) - w * sin(angleXW)
        var nw = x * sin(angleXW) + w * cos(angleXW)
        x = nx; w = nw
        nx = y * cos(angleYW) - w * sin(angleYW)
        nw = y * sin(angleYW) + w * cos(angleYW)
        y = nx; w = nw
        val nz = z * cos(angleZW) - w * sin(angleZW)
        nw = z * sin(angleZW) + w * cos(angleZW)
        z = nz; w = nw
        val perspective = 3.6f / (3.6f - w * 0.62f).coerceAtLeast(0.8f)
        output[offset] = x * perspective
        output[offset + 1] = y * perspective
        output[offset + 2] = z * perspective
        output[offset + 3] = w
    }

    @Synchronized fun save(dir: File, slot: String, world: World) {
        if (!dir.exists() && !dir.mkdirs()) return
        val target = File(dir, "$slot.dim4")
        val backup = File(dir, "$slot.dim4.bak")
        val temp = File(dir, "$slot.dim4.tmp")
        try {
            val current = state(world)
            val camera = camera(world)
            val envelope = DimensionalSaveEnvelope(
                5, current.observerW, current.observerZ, current.nextId, current.nextForm,
                ArrayList(current.structures), ArrayList(cells(world)), nextMaterialByWorld[world] ?: 0,
                camera.xw, camera.yw, camera.zw, camera.xy, camera.xz, camera.yz,
                ArrayList(lifeForms(world)), nextLifeIdByWorld[world] ?: 1,
                ArrayList(worldSeeds(world))
            )
            ObjectOutputStream(temp.outputStream().buffered()).use { it.writeObject(envelope) }
            if (target.exists()) {
                backup.delete()
                if (!target.renameTo(backup)) throw IllegalStateException("Could not preserve previous dimensional save")
            }
            if (!temp.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                throw IllegalStateException("Could not install dimensional save")
            }
        } catch (_: Exception) {
            temp.delete()
            if (!target.exists() && backup.exists()) backup.renameTo(target)
        }
    }

    @Synchronized fun load(dir: File, slot: String, world: World) {
        val candidates = listOf(File(dir, "$slot.dim4"), File(dir, "$slot.dim4.bak"))
        for (source in candidates) {
            if (!source.exists()) continue
            try {
                val raw = DimensionalObjectInputStream(source.inputStream().buffered()).use { it.readObject() }
                val loaded: DimensionalState
                val loadedCells: ArrayList<DimensionalCell>
                val loadedCamera: DimensionalCameraState
                val nextMaterial: Int
                lifeFormsByWorld[world] = ArrayList()
                nextLifeIdByWorld[world] = 1
                worldSeedsByWorld[world] = ArrayList()
                when (raw) {
                    is DimensionalSaveEnvelope -> {
                        if (raw.version !in 1..5) continue
                        loaded = DimensionalState().apply {
                            observerW = raw.observerW
                            observerZ = raw.observerZ
                            nextId = raw.nextId
                            nextForm = raw.nextForm
                            structures.addAll(raw.structures)
                        }
                        loadedCells = raw.cells
                        nextMaterial = raw.nextMaterial
                        loadedCamera = DimensionalCameraState().apply { xw = raw.cameraXW; yw = raw.cameraYW; zw = raw.cameraZW; xy = raw.cameraXY; xz = raw.cameraXZ; yz = raw.cameraYZ }
                        val savedLife = raw.lifeForms ?: ArrayList()
                        savedLife.removeAll { !it.x.isFinite() || !it.y.isFinite() || !it.z.isFinite() || !it.w.isFinite() || !it.health.isFinite() || !it.energy.isFinite() || !it.age.isFinite() || !it.adaptation.isFinite() || !it.reproductionCooldown.isFinite() || it.species !in lifeSpecies }
                        if (savedLife.size > 500) savedLife.subList(500, savedLife.size).clear()
                        lifeFormsByWorld[world] = savedLife
                        nextLifeIdByWorld[world] = maxOf(1, raw.nextLifeId, (savedLife.maxOfOrNull { it.id } ?: 0) + 1)
                        val savedSeeds = raw.worldSeeds ?: ArrayList()
                        val validSeedStructures = loaded.structures.filter { it.form == "World Seed" }.map { it.id }.toHashSet()
                        savedSeeds.removeAll {
                            it.structureId <= 0 || it.structureId !in validSeedStructures ||
                                !it.maturity.isFinite() || !it.stability.isFinite() || !it.biomass.isFinite()
                        }
                        val uniqueSeedIds = HashSet<Int>()
                        savedSeeds.removeAll { !uniqueSeedIds.add(it.structureId) }
                        for (seed in savedSeeds) {
                            seed.maturity = seed.maturity.coerceIn(0f, 1f)
                            seed.stability = seed.stability.coerceIn(0.05f, 0.98f)
                            seed.biomass = seed.biomass.coerceIn(0f, 1f)
                        }
                        if (savedSeeds.size > 128) savedSeeds.subList(128, savedSeeds.size).clear()
                        worldSeedsByWorld[world] = savedSeeds
                    }
                    is DimensionalStateLegacyCompat -> {
                        loaded = DimensionalState().apply {
                            observerW = raw.observerW
                            observerZ = raw.observerZ
                            nextId = raw.nextId
                            nextForm = raw.nextForm
                            structures.addAll(raw.structures)
                        }
                        loadedCells = ArrayList()
                        nextMaterial = 0
                        loadedCamera = DimensionalCameraState()
                    }
                    is DimensionalStateIntermediateCompat -> {
                        if (raw.version !in 0..1) continue
                        loaded = DimensionalState().apply {
                            observerW = raw.observerW
                            observerZ = raw.observerZ
                            nextId = raw.nextId
                            nextForm = raw.nextForm
                            structures.addAll(raw.structures)
                        }
                        loadedCells = raw.cells
                        nextMaterial = raw.nextMaterial
                        loadedCamera = DimensionalCameraState()
                    }
                    else -> continue
                }
                if (!loaded.observerZ.isFinite() || !loaded.observerW.isFinite()) continue
                loaded.structures.removeAll { item ->
                    !item.x.isFinite() || !item.y.isFinite() || !item.z.isFinite() || !item.w.isFinite() ||
                        !item.scale.isFinite() || item.scale <= 0f || item.name.isBlank() || item.form !in forms
                }
                if (loaded.structures.size > 2000) loaded.structures.subList(2000, loaded.structures.size).clear()
                loadedCells.removeAll { it.x !in 0 until world.w || it.y !in 0 until world.h || it.material !in materials }
                if (loadedCells.size > 10000) loadedCells.subList(10000, loadedCells.size).clear()
                loaded.nextId = maxOf(1, loaded.nextId, (loaded.structures.maxOfOrNull { it.id } ?: 0) + 1)
                val loadedWorldSeeds = worldSeedsByWorld[world] ?: ArrayList()
                val savedSeedIds = loadedWorldSeeds.map { it.structureId }.toHashSet()
                for (structure in loaded.structures) {
                    if (structure.form == "World Seed" && structure.id !in savedSeedIds && loadedWorldSeeds.size < 128) {
                        loadedWorldSeeds.add(DimensionalWorldSeed(structure.id))
                    }
                }
                worldSeedsByWorld[world] = loadedWorldSeeds
                states[world] = loaded
                cellsByWorld[world] = loadedCells
                nextMaterialByWorld[world] = Math.floorMod(nextMaterial, materials.size)
                camerasByWorld[world] = loadedCamera
                return
            } catch (_: Exception) { /* Try the last known-good backup. */ }
        }
        states[world] = DimensionalState()
        cellsByWorld[world] = ArrayList()
        lifeFormsByWorld[world] = ArrayList()
        nextLifeIdByWorld[world] = 1
        worldSeedsByWorld[world] = ArrayList()
        nextMaterialByWorld[world] = 0
        camerasByWorld[world] = DimensionalCameraState()
    }

}
