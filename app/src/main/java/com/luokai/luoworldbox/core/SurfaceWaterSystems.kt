package com.luokai.luoworldbox.core

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.util.WeakHashMap
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Bounded, tile-based surface water. Water is an overlay: it never replaces terrain.
 * A sidecar keeps this evolving quantity out of World Java serialization, preserving
 * compatibility with existing .sav files and their generated serialVersionUID.
 */
object SurfaceWaterSystems {
    private const val MAGIC_V1 = 0x4C575431 // LWT1
    private const val MAGIC_V2 = 0x4C575432 // LWT2: water + soil moisture
    private const val MAX_DEPTH = 4f
    private const val RESERVOIR_FLOOR = 1.2f
    private const val MAX_TRANSFER = 0.18f
    private val states = WeakHashMap<World, FloatArray>()
    private val soilMoisture = WeakHashMap<World, FloatArray>()
    // Renderer reads the same world's array for thousands of pixels per frame. Cache the
    // reference per render thread so pixel sampling does not lock the shared weak map.
    private val renderCache = ThreadLocal<Pair<World, FloatArray>?>()

    @Synchronized
    private fun state(world: World): FloatArray {
        return states.getOrPut(world) {
            FloatArray(world.w * world.h) { i ->
                when (world.tiles[i].toInt()) {
                    Tile.DEEP -> 1.8f
                    Tile.SHALLOW -> 1.1f
                    else -> 0f
                }
            }
        }
    }

    /**
     * Render-only non-initializing lookup. Unlike depthAt, this never allocates a world-sized
     * water array just because a terrain bitmap is being drawn before hydrology has started.
     */
    fun peekDepthAt(world: World, index: Int): Float {
        if (index !in 0 until world.w * world.h) return 0f
        val cached = renderCache.get()
        val values = if (cached != null && cached.first === world) cached.second else
            synchronized(this) { states[world] }?.also { renderCache.set(world to it) }
        return values?.get(index) ?: 0f
    }

    /** Current overlay depth in abstract water units (0..4). */
    fun depthAt(world: World, index: Int): Float {
        if (index !in 0 until world.w * world.h) return 0f
        val cached = renderCache.get()
        val values = if (cached != null && cached.first === world) cached.second
            else state(world).also { renderCache.set(world to it) }
        return values[index]
    }

    /** Water quenches exposed lava into new rock; deeper contact creates harder rock. */
    fun lavaCoolingTarget(tile: Int, waterDepth: Float): Int =
        if (tile == Tile.LAVA && waterDepth.isFinite() && waterDepth >= 0.35f) {
            if (waterDepth >= 1.1f) Tile.ROCKLANDS else Tile.HILLS
        } else tile

    /** Gradually turns persistently flooded soft ground into wetland terrain. */
    fun wetlandConversionTarget(tile: Int, depth: Float, moisture: Float): Int =
        if ((tile == Tile.SOIL || tile == Tile.GRASS || tile == Tile.SAVANNA ||
                tile == Tile.FLOWER || tile == Tile.CLOVER) &&
            depth.isFinite() && moisture.isFinite() && depth >= 1.55f && moisture >= 0.82f
        ) Tile.SWAMP else tile

    /** Shallow floodwater slows walkers; deep water is costly to cross. */
    fun movementMultiplier(depth: Float): Float {
        val d = if (depth.isFinite()) depth.coerceAtLeast(0f) else 0f
        return when {
            d <= 0.18f -> 1f
            d < 0.8f -> 1f - (d - 0.18f) * 0.22f
            d < 1.6f -> 0.864f - (d - 0.8f) * 0.30f
            else -> 0.624f
        }.coerceIn(0.48f, 1f)
    }

    /** Soil moisture at one cell, normalized to 0..1. */
    @Synchronized
    fun soilMoistureAt(world: World, index: Int): Float {
        if (index !in 0 until world.w * world.h) return 0f
        return soilMoisture.getOrPut(world) { initialMoisture(world) }[index]
    }

    @Synchronized
    fun villageCropMultiplier(world: World, fields: List<Int>): Float {
        if (fields.isEmpty()) return 1f
        val moisture = soilMoisture.getOrPut(world) { initialMoisture(world) }
        var total = 0f
        var valid = 0
        for (index in fields) if (index in moisture.indices) {
            total += moisture[index]
            valid++
        }
        if (valid == 0) return 1f
        return cropYieldMultiplier(total / valid)
    }

    /** Moisture suitability gates biome-front growth without making it deterministic. */
    fun biomeSpreadMultiplier(tile: Int, moisture: Float): Float {
        val m = moisture.coerceIn(0f, 1f)
        return when (tile) {
            Tile.JUNGLE, Tile.SWAMP, Tile.MUSHROOM, Tile.SPIRIT_GROVE ->
                (0.22f + m * 1.05f).coerceIn(0.22f, 1.18f)
            Tile.FOREST, Tile.MAPLE, Tile.BIRCH, Tile.FLOWER ->
                (0.38f + m * 0.78f).coerceIn(0.38f, 1.16f)
            Tile.GRASS, Tile.CLOVER, Tile.SAVANNA ->
                (0.72f + (0.48f - kotlin.math.abs(m - 0.48f)) * 0.45f).coerceIn(0.72f, 0.94f)
            Tile.SAND, Tile.ARCANE_DESERT, Tile.WASTELAND ->
                (1.12f - m * 0.68f).coerceIn(0.42f, 1.12f)
            else -> 1f
        }
    }

    fun cropYieldMultiplier(moisture: Float): Float {
        val m = moisture.coerceIn(0f, 1f)
        return when {
            m < 0.18f -> 0.48f + m * 0.8f
            m < 0.42f -> 0.62f + (m - 0.18f) * 1.35f
            m <= 0.78f -> 0.94f + (m - 0.42f) * 0.42f
            else -> (1.09f - (m - 0.78f) * 0.85f).coerceAtLeast(0.78f)
        }.coerceIn(0.48f, 1.12f)
    }

    private fun initialMoisture(world: World): FloatArray = FloatArray(world.w * world.h) { i ->
        when (world.tiles[i].toInt()) {
            Tile.DEEP, Tile.SHALLOW, Tile.SWAMP -> 0.88f
            Tile.SOIL, Tile.FIELD, Tile.GRASS, Tile.FOREST, Tile.JUNGLE,
            Tile.FLOWER, Tile.CLOVER, Tile.MAPLE, Tile.BIRCH -> 0.54f
            Tile.SAND, Tile.SAVANNA, Tile.ARCANE_DESERT -> 0.24f
            Tile.SNOW, Tile.PERMAFROST -> 0.46f
            else -> 0.38f
        }
    }

    /** Advances a rotating, bounded subset of cells; cost is O(cellBudget), not O(map size). */
    fun advance(world: World, cellBudget: Int) {
        val count = world.w * world.h
        if (count <= 0 || cellBudget <= 0) return
        val water = state(world)
        val moisture = synchronized(this) { soilMoisture.getOrPut(world) { initialMoisture(world) } }
        val steps = cellBudget.coerceAtMost(count)
        var cursor = cursors[world] ?: 0
        repeat(steps) {
            val index = cursor
            val x = index % world.w
            val y = index / world.w
            val tile = world.tiles[index].toInt()
            val depthBefore = water[index]
            val climate = WorldClimateSystems.sampleAt(world, x, y)
            val rain = when (climate.weather) {
                WorldWeather.RAIN -> 0.035f
                WorldWeather.STORM -> 0.075f
                WorldWeather.SNOW -> 0.008f
                else -> 0f
            }
            val melt = if (climate.temperature > 0.48f &&
                (climate.season == WorldSeason.SPRING || climate.season == WorldSeason.SUMMER) &&
                (tile == Tile.SNOW || tile == Tile.PERMAFROST)) 0.025f else 0f
            water[index] = (water[index] + rain + melt).coerceAtMost(MAX_DEPTH)

            // Small deterministic losses prevent unlimited accumulation. Infiltration is
            // stronger in permeable soils and weaker on rock, sand and frozen ground.
            val infiltration = when (tile) {
                Tile.SOIL, Tile.GRASS, Tile.FOREST, Tile.FIELD, Tile.FLOWER,
                Tile.CLOVER, Tile.JUNGLE, Tile.MAPLE, Tile.BIRCH -> 0.0045f
                Tile.SAND, Tile.SAVANNA -> 0.0022f
                Tile.HILLS, Tile.ROCKLANDS, Tile.MOUNTAIN -> 0.0008f
                Tile.SNOW, Tile.PERMAFROST, Tile.DEEP, Tile.SHALLOW -> 0f
                else -> 0.0015f
            }
            val evaporation = if (climate.temperature > 0.62f) 0.0028f else 0.0007f
            val loss = if (Tile.isWater(tile)) evaporation * 0.2f else infiltration + evaporation
            water[index] = (water[index] - loss).coerceAtLeast(0f)

            // Rain and infiltrating runoff recharge the soil reservoir; heat dries it out.
            val soilEvaporation = if (climate.temperature > 0.62f) 0.0022f else 0.00065f
            val recharge = (rain + melt) * 0.22f + infiltration * 0.72f
            moisture[index] = (moisture[index] + recharge - soilEvaporation).coerceIn(0f, 1f)

            val downstream = downstreamSurfaceCell(world, index, water)
            if (downstream >= 0) {
                val floor = if (Tile.isWater(tile)) RESERVOIR_FLOOR else 0f
                val moved = hydraulicTransferAmount(
                    elevation(tile), elevation(world.tiles[downstream].toInt()),
                    water[index], water[downstream], floor
                )
                if (moved > 0f) {
                    val accepted = minOf(moved, MAX_DEPTH - water[downstream])
                    water[index] -= accepted
                    water[downstream] += accepted
                }
            }
            if (Tile.isWater(tile)) water[index] = maxOf(water[index], RESERVOIR_FLOOR)
            var evolvedTile = lavaCoolingTarget(tile, water[index])
            if (evolvedTile != tile) {
                water[index] = (water[index] - if (evolvedTile == Tile.ROCKLANDS) 0.8f else 0.4f)
                    .coerceAtLeast(0f)
            }
            val wetland = wetlandConversionTarget(evolvedTile, water[index], moisture[index])
            if (wetland != evolvedTile) evolvedTile = wetland
            if (evolvedTile != tile) world.setTile(index, evolvedTile)
            if (kotlin.math.abs(water[index] - depthBefore) > 0.002f) {
                // Cached terrain bitmaps redraw only dirty rows; water changes must invalidate them.
                world.dirtyRow(y)
            }
            cursor++
            if (cursor == count) cursor = 0
        }
        cursors[world] = cursor
    }

    // Cursor is derived runtime state. It intentionally resets after load.
    private val cursors = WeakHashMap<World, Int>()

    private fun elevation(tile: Int): Int = when (tile) {
        Tile.DEEP -> -3
        Tile.SHALLOW -> -2
        Tile.SAND, Tile.SWAMP -> 0
        Tile.SOIL, Tile.GRASS, Tile.FOREST, Tile.FIELD, Tile.SAVANNA,
        Tile.JUNGLE, Tile.MAPLE, Tile.BIRCH, Tile.FLOWER, Tile.CLOVER -> 1
        Tile.HILLS, Tile.ROCKLANDS -> 2
        Tile.MOUNTAIN, Tile.SNOW, Tile.PERMAFROST -> 3
        Tile.LAVA, Tile.INFERNAL -> 2
        else -> 1
    }

    /**
     * Conservative transfer based on the complete hydraulic head (terrain + water).
     * Terrain drops therefore drive runoff even when the destination already has
     * the same water depth as the source.
     */
    fun hydraulicTransferAmount(
        sourceElevation: Int,
        destinationElevation: Int,
        sourceDepth: Float,
        destinationDepth: Float,
        minimumSourceDepth: Float = 0f
    ): Float {
        if (!sourceDepth.isFinite() || !destinationDepth.isFinite()) return 0f
        val available = (sourceDepth - minimumSourceDepth.coerceAtLeast(0f)).coerceAtLeast(0f)
        val head = (sourceElevation.toFloat() + sourceDepth.coerceAtLeast(0f) -
            destinationElevation.toFloat() - destinationDepth.coerceAtLeast(0f)).coerceAtLeast(0f)
        return minOf(MAX_TRANSFER, available, head * 0.32f).coerceAtLeast(0f)
    }

    /** Allocation-free routing for the hot, rotating surface-water update. */
    private fun downstreamSurfaceCell(world: World, index: Int, depths: FloatArray): Int {
        val width = world.w
        val height = world.h
        if (width <= 0 || height <= 0 || index !in 0 until width * height ||
            depths.size != width * height || !depths[index].isFinite()) return -1
        val x = index % width
        val y = index / width
        val centerHead = elevation(world.tiles[index].toInt()).toFloat() +
            depths[index].coerceAtLeast(0f)
        var best = -1
        var bestGradient = 0f
        for (oy in -1..1) for (ox in -1..1) {
            if (ox == 0 && oy == 0) continue
            val nx = x + ox
            val ny = y + oy
            if (nx !in 0 until width || ny !in 0 until height) continue
            val neighbour = ny * width + nx
            val neighbourDepth = depths[neighbour]
            if (!neighbourDepth.isFinite()) continue
            val neighbourHead = elevation(world.tiles[neighbour].toInt()).toFloat() +
                neighbourDepth.coerceAtLeast(0f)
            val drop = centerHead - neighbourHead
            if (drop <= 0.0001f) continue
            val gradient = drop / if (ox != 0 && oy != 0) 1.41421356f else 1f
            if (gradient > bestGradient) {
                bestGradient = gradient
                best = neighbour
            }
        }
        return best
    }

    /** Pure routing primitive used by tests and the incremental world update. */
    /**
     * Chooses the steepest downhill neighbour using hydraulic head: terrain elevation
     * plus local water depth. Pooled water can spread across flat terrain while respecting ridges.
     */
    fun downstreamSurfaceCell(
        width: Int, height: Int, index: Int, elevations: IntArray, depths: FloatArray
    ): Int {
        if (width <= 0 || height <= 0 || index !in 0 until width * height ||
            elevations.size != 9 || depths.size != width * height) return -1
        val x = index % width
        val y = index / width
        val centerDepth = depths[index]
        if (!centerDepth.isFinite()) return -1
        val centerSurface = elevations[4].toFloat() + centerDepth.coerceAtLeast(0f)
        var best = -1
        var bestGradient = 0f
        for (slot in 0 until 9) {
            if (slot == 4) continue
            val nx = x + slot % 3 - 1
            val ny = y + slot / 3 - 1
            if (nx !in 0 until width || ny !in 0 until height) continue
            val neighbourDepth = depths[ny * width + nx]
            if (!neighbourDepth.isFinite()) continue
            val neighbourSurface = elevations[slot].toFloat() + neighbourDepth.coerceAtLeast(0f)
            val drop = centerSurface - neighbourSurface
            if (drop <= 0.0001f) continue
            val diagonal = slot % 3 != 1 && slot / 3 != 1
            val gradient = drop / if (diagonal) 1.41421356f else 1f
            if (gradient > bestGradient) {
                bestGradient = gradient
                best = ny * width + nx
            }
        }
        return best
    }

    fun downstreamCell(width: Int, height: Int, index: Int, elevations: IntArray): Int {
        if (width <= 0 || height <= 0 || index !in 0 until width * height ||
            elevations.size != 9) return -1
        val center = elevations[4]
        val x = index % width
        val y = index / width
        var best = -1
        var bestGradient = 0f
        for (slot in 0 until 9) {
            if (slot == 4) continue
            val nx = x + slot % 3 - 1
            val ny = y + slot / 3 - 1
            if (nx !in 0 until width || ny !in 0 until height) continue
            val drop = center - elevations[slot]
            if (drop <= 0) continue
            val diagonal = slot % 3 != 1 && slot / 3 != 1
            val gradient = drop / if (diagonal) 1.41421356f else 1f
            if (gradient > bestGradient) {
                bestGradient = gradient
                best = ny * width + nx
            }
        }
        return best
    }

    /** Atomically persists the water overlay beside the regular save. */
    fun save(dir: File, slot: String, world: World) {
        val water = state(world)
        val target = File(dir, "$slot.water-v1")
        val temp = File(dir, "$slot.water-v1.tmp")
        try {
            DataOutputStream(BufferedOutputStream(temp.outputStream())).use { out ->
                out.writeInt(MAGIC_V2)
                out.writeInt(world.w)
                out.writeInt(world.h)
                for (depth in water) out.writeFloat(depth.coerceIn(0f, MAX_DEPTH))
                val moisture = synchronized(this) { soilMoisture.getOrPut(world) { initialMoisture(world) } }
                for (value in moisture) out.writeFloat(value.coerceIn(0f, 1f))
            }
            try {
                Files.move(temp.toPath(), target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            temp.delete()
            throw IOException("Could not persist surface-water data", e)
        }
    }

    /** Old saves without a water sidecar are safely initialized from their water terrain tiles. */
    @Synchronized
    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.water-v1")
        val count = world.w * world.h
        val restored = runCatching {
            if (!file.isFile) return@runCatching null
            DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
                val version = input.readInt()
                if ((version != MAGIC_V1 && version != MAGIC_V2) ||
                    input.readInt() != world.w || input.readInt() != world.h) return@use null
                val depths = FloatArray(count) {
                    val value = input.readFloat()
                    if (!value.isFinite() || value < 0f || value > MAX_DEPTH) {
                        throw IOException("Invalid water depth")
                    }
                    value
                }
                val moisture = if (version == MAGIC_V2) FloatArray(count) {
                    val value = input.readFloat()
                    if (!value.isFinite() || value < 0f || value > 1f) {
                        throw IOException("Invalid soil moisture")
                    }
                    value
                } else null
                if (input.read() != -1) return@use null
                depths to moisture
            }
        }.getOrNull()
        states[world] = restored?.first ?: FloatArray(count) { i ->
            when (world.tiles[i].toInt()) {
                Tile.DEEP -> 1.8f
                Tile.SHALLOW -> 1.1f
                else -> 0f
            }
        }
        soilMoisture[world] = restored?.second ?: initialMoisture(world)
        cursors.remove(world)
        renderCache.remove()
    }
}
