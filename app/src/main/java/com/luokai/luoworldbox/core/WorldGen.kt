package com.luokai.luoworldbox.core

import java.util.Random
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class Climate { TEMPERATE, FROZEN, DESERT, LUSH }

class WorldConfig(
    var sizeIndex: Int = 9,
    var randomShapes: Boolean = true,
    var noiseMain: Int = 5,
    var noiseDetails: Int = 5,
    var noiseBonus: Int = 5,
    var randomBiomes: Boolean = true,
    var mountainEdges: Boolean = false,
    var spawnVegetation: Boolean = true,
    var spawnResources: Boolean = true,
    var centerLake: Boolean = false,
    var centerLand: Boolean = true,
    var roundEdges: Boolean = true,
    var squareEdges: Boolean = false,
    var treeRing: Boolean = false,
    var lowGround: Boolean = false,
    var highGround: Boolean = false,
    var removeMountains: Boolean = false,
    var climate: Climate = Climate.TEMPERATE,
    var populate: Boolean = true,
    var seaBias: Float = 0f,
    var skyIslands: Int = -1       // -1 = automatic from world size, 0 = none
) {
    fun copyConfig() = WorldConfig(
        sizeIndex, randomShapes, noiseMain, noiseDetails, noiseBonus, randomBiomes, mountainEdges,
        spawnVegetation, spawnResources, centerLake, centerLand, roundEdges, squareEdges, treeRing,
        lowGround, highGround, removeMountains, climate, populate, seaBias, skyIslands
    )

    companion object {
        val SIZES = intArrayOf(64, 96, 128, 192, 256, 384, 512, 704, 1280, 2224)
        val SIZE_NAMES = arrayOf("Tiny", "Small", "Standard", "Large", "Huge", "Giant", "Colossal", "Titan", "Gargantuan", "Cosmic")
    }
}

class Template(val name: String, val cfg: WorldConfig)

object Templates {
    val ALL: List<Template> = listOf(
        Template("Continent", WorldConfig()),
        Template("Islands", WorldConfig(centerLand = false, noiseMain = 8, noiseDetails = 6, lowGround = true, seaBias = 0.04f)),
        Template("Archipelago", WorldConfig(centerLand = false, noiseMain = 9, noiseDetails = 8, lowGround = true, roundEdges = false, seaBias = 0.03f)),
        Template("Pangaea", WorldConfig(centerLand = true, noiseMain = 3, roundEdges = false, squareEdges = false)),
        Template("Atoll", WorldConfig(centerLand = false, centerLake = true, noiseMain = 4, treeRing = true)),
        Template("Highlands", WorldConfig(highGround = true, noiseMain = 6, noiseBonus = 8)),
        Template("Lowlands", WorldConfig(removeMountains = true, noiseMain = 4, noiseDetails = 3)),
        Template("Square Land", WorldConfig(roundEdges = false, squareEdges = true, centerLand = false, mountainEdges = true)),
        Template("Frozen North", WorldConfig(climate = Climate.FROZEN)),
        Template("Desert", WorldConfig(climate = Climate.DESERT, spawnVegetation = false)),
        Template("Jungle", WorldConfig(climate = Climate.LUSH, noiseDetails = 7)),
        Template("Open Sea", WorldConfig(centerLand = false, lowGround = true, noiseMain = 3, noiseDetails = 2, noiseBonus = 0, seaBias = 0.16f))
    )
}

/** Smooth value noise. */
class Noise(private val seed: Long) {
    private fun hash(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed.toInt() * 1442695041 + (seed shr 32).toInt() * 747796405
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777215f
    }

    fun value(x: Float, y: Float): Float {
        val xi = Math.floor(x.toDouble()).toInt()
        val yi = Math.floor(y.toDouble()).toInt()
        val fx = x - xi
        val fy = y - yi
        val sx = fx * fx * (3 - 2 * fx)
        val sy = fy * fy * (3 - 2 * fy)
        val a = hash(xi, yi)
        val b = hash(xi + 1, yi)
        val c = hash(xi, yi + 1)
        val d = hash(xi + 1, yi + 1)
        val top = a + (b - a) * sx
        val bot = c + (d - c) * sx
        return top + (bot - top) * sy
    }

    fun fbm(x: Float, y: Float, octaves: Int): Float {
        var amp = 0.5f
        var freq = 1f
        var sum = 0f
        var norm = 0f
        for (i in 0 until octaves) {
            sum += value(x * freq, y * freq) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2f
        }
        return sum / norm
    }
}

object WorldGen {
    private fun smooth(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    /** Pseudo-random 0..1 from a tile position; thread safe, so generation can run on every core. */
    private fun rand01(x: Int, y: Int, salt: Int): Float = TileRender.hash(x + salt * 7919, y * 31 + salt) / 255f

    /** One-time migration helper for legacy saves that predate sky-island generation. */
    fun ensureSkyIslands(world: World): Boolean {
        if (world.islands.isNotEmpty()) return false
        generateSkyIslands(world, WorldConfig(skyIslands = -1), world.seed)
        if (world.islands.isNotEmpty()) world.markAllDirty()
        return world.islands.isNotEmpty()
    }

    /** Creates persistent, seed-stable sky islands without modifying ground tiles. */
    private fun generateSkyIslands(world: World, cfg: WorldConfig, seed: Long) {
        val automaticCount = (sqrt(world.w.toDouble() * world.h.toDouble() / 16384.0) * 1.5)
            .toInt().coerceIn(1, 24)
        val requestedCount = if (cfg.skyIslands < 0) automaticCount else cfg.skyIslands.coerceIn(0, 64)
        if (requestedCount == 0) return

        val islandRandom = Random(seed xor 0x6A09E667F3BCC909L)
        val maxRadius = (5f + sqrt(world.w / 128f) * 1.3f).coerceIn(5.5f, 12f)
        var nextId = 1
        repeat(requestedCount) {
            var placed = false
            for (attempt in 0 until 90) {
                if (placed) break
                val radius = (4f + islandRandom.nextFloat() * (maxRadius - 4f)).coerceIn(4f, 12f)
                val margin = radius + 2f
                val usableWidth = (world.w - margin * 2f).coerceAtLeast(1f)
                val usableHeight = (world.h - margin * 2f).coerceAtLeast(1f)
                val cx = margin + islandRandom.nextFloat() * usableWidth
                val cy = margin + islandRandom.nextFloat() * usableHeight
                val separated = world.islands.all { other ->
                    val dx = cx - other.cx
                    val dy = cy - other.cy
                    val required = (radius + other.r) * 1.35f
                    dx * dx + dy * dy >= required * required
                }
                if (!separated) continue

                val x0 = floor(cx - radius).toInt().coerceAtLeast(0)
                val y0 = floor(cy - radius).toInt().coerceAtLeast(0)
                val x1 = ceil(cx + radius).toInt().coerceAtMost(world.w - 1)
                val y1 = ceil(cy + radius).toInt().coerceAtMost(world.h - 1)
                val altitude = 7f + islandRandom.nextFloat() * 19f
                world.islands.add(SkyIsland(nextId, cx, cy, radius, altitude, x0, y0, x1, y1))
                nextId++
                placed = true
            }
        }
    }

    fun generate(cfg: WorldConfig, seed: Long, progress: (String) -> Unit = {}): World {
        val size = WorldConfig.SIZES[cfg.sizeIndex.coerceIn(0, WorldConfig.SIZES.size - 1)]
        val w = size
        val h = size
        val world = World(w, h, seed)
        val rnd = Random(seed)
        val nMain = Noise(seed)
        val nDet = Noise(seed * 31 + 7)
        val nBonus = Noise(seed * 17 + 3)
        val nBio = Noise(seed + 99)
        val nVeg = Noise(seed + 1234)
        val nWarp = Noise(seed * 13 + 5)
        val nContinent = Noise(seed + 0x434F4E54494E454EL)
        val nRidge = Noise(seed + 0x5249444745535049L)

        // bigger worlds get more continents and mountain ranges, not just bigger ones
        val sc = sqrt(size / 128f).coerceIn(1f, 4.5f)
        val fm = (1.5f + cfg.noiseMain * 0.35f) * sc
        val ox = rnd.nextFloat() * 200f
        val oy = rnd.nextFloat() * 200f
        val vegThr = when (cfg.climate) {
            Climate.LUSH -> 0.38f
            Climate.FROZEN -> 0.62f
            else -> 0.52f
        }

        progress("Raising mountains and filling oceans...")
        // One pass per row, rows run in parallel. Nothing is stored except the final tile, so a
        // 5 million tile world needs no temporary arrays.
        java.util.stream.IntStream.range(0, h).parallel().forEach { y ->
            for (x in 0 until w) {
                val i = y * w + x
                var u = x / w.toFloat()
                var v = y / h.toFloat()
                if (cfg.randomShapes) {
                    u += (nWarp.fbm(u * 3f * sc + 40f, v * 3f * sc, 2) - 0.5f) * 0.25f
                    v += (nWarp.fbm(u * 3f * sc, v * 3f * sc + 80f, 2) - 0.5f) * 0.25f
                }
                var e = nMain.fbm(u * fm + ox, v * fm + oy, 4)
                e = (e - 0.5f) * 2.1f + 0.56f
                e += (nDet.fbm(u * fm * 4f + ox, v * fm * 4f + oy, 2) - 0.5f) * cfg.noiseDetails * 0.05f
                e += (nBonus.value(u * 9f * sc, v * 9f * sc) - 0.5f) * cfg.noiseBonus * 0.04f
                // A broad independent field shapes continent masses; a narrow ridge field
                // raises connected mountain spines only where the base terrain is already high.
                val continent = nContinent.value(u * 1.15f * sc + ox * 0.13f, v * 1.15f * sc + oy * 0.13f)
                e += TerrainShapeSystems.continentOffset(continent)
                val ridge = nRidge.value(u * fm * 1.05f + ox * 0.31f, v * fm * 1.05f + oy * 0.31f)
                e += TerrainShapeSystems.ridgeContribution(ridge, e)

                val u0 = x / w.toFloat()
                val v0 = y / h.toFloat()
                val dx = (u0 - 0.5f) * 2f
                val dy = (v0 - 0.5f) * 2f
                val r = sqrt(dx * dx + dy * dy)
                val sq = max(abs(dx), abs(dy))
                if (cfg.roundEdges) e -= smooth(0.62f, 1.05f, r) * 0.62f
                if (cfg.squareEdges) e -= smooth(0.78f, 1.0f, sq) * 0.7f
                if (cfg.centerLand) e += (1f - smooth(0f, 0.6f, r)) * 0.22f
                if (cfg.centerLake) e -= (1f - smooth(0f, 0.28f, r)) * 0.6f
                if (cfg.lowGround) e -= 0.10f
                e -= cfg.seaBias
                if (cfg.highGround) e += 0.12f
                if (cfg.removeMountains) e = min(e, 0.70f)
                if (cfg.mountainEdges && sq > 0.93f) e = 0.9f

                val moisture = if (cfg.randomBiomes) nBio.fbm(u0 * 4f * sc + 10f, v0 * 4f * sc + 10f, 3) else 0.5f
                var temp = 0.62f + (nBio.fbm(u0 * 2f * sc + 70f, v0 * 2f * sc + 70f, 2) - 0.5f) * 0.4f - (e - 0.45f) * 0.6f
                val polar = min(v0, 1f - v0)
                if (polar < 0.07f) temp -= (0.07f - polar) * 6f
                when (cfg.climate) {
                    Climate.FROZEN -> temp -= 0.45f
                    Climate.DESERT -> temp += 0.1f
                    else -> {}
                }

                var t: Int = when {
                    e < 0.30f -> Tile.DEEP
                    e < 0.40f -> Tile.SHALLOW
                    e < 0.44f -> Tile.SAND
                    e < 0.76f -> {
                        if (temp < 0.22f) Tile.SNOW
                        else if (cfg.climate == Climate.DESERT && moisture < 0.62f) Tile.SAND
                        else if (cfg.randomBiomes && moisture < 0.38f) Tile.SOIL
                        else if (cfg.randomBiomes && moisture < 0.43f && cfg.climate == Climate.TEMPERATE) Tile.SAND
                        else Tile.GRASS
                    }
                    e < 0.85f -> if (temp < 0.18f) Tile.SNOW else Tile.HILLS
                    else -> if (e > 0.99f || temp < 0.30f) Tile.SNOW else Tile.MOUNTAIN
                }
                if (cfg.treeRing && (t == Tile.GRASS || t == Tile.SOIL) && r in 0.62f..0.72f) t = Tile.FOREST
                if (t == Tile.GRASS && cfg.spawnVegetation) {
                    val vv = nVeg.fbm(u0 * 7f * sc, v0 * 7f * sc, 3)
                    if ((vv > vegThr && rand01(x, y, 1) < 0.85f) || rand01(x, y, 2) < 0.01f) t = Tile.FOREST
                }
                // Fantasy biomes are ecological regions, not just paint: the same seeded
                // climate fields drive their distribution on every device and world size.
                if (cfg.randomBiomes && (t == Tile.GRASS || t == Tile.FOREST || t == Tile.SOIL || t == Tile.SAND)) {
                    val rare = nBonus.value(u0 * 17f * sc + 31f, v0 * 17f * sc + 73f)
                    val flora = nVeg.value(u0 * 13f * sc + 9f, v0 * 13f * sc + 27f)
                    val biome = BiomeSystems.classify(temp, moisture, rare, flora)
                    if (biome >= 0) t = biome
                }
                world.tiles[i] = t.toByte()
                if (cfg.spawnResources) {
                    val baseChance = when (t) {
                        Tile.CRYSTAL -> 0.28f
                        Tile.ARCANE_DESERT, Tile.ENCHANTED, Tile.CELESTIAL -> 0.12f
                        Tile.INFERNAL -> 0.09f
                        Tile.MOUNTAIN -> 0.07f
                        Tile.HILLS, Tile.ROCKLANDS -> 0.05f
                        else -> 0f
                    }
                    if (baseChance > 0f) {
                        val tectonics = GeologySystems.sampleAt(seed, w, h, x, y)
                        val chance = (baseChance * GeologySystems.mineralRichnessMultiplier(tectonics)).coerceAtMost(0.38f)
                        if (rand01(x, y, 3) < chance) world.ore[i] = 1
                    }
                }
            }
        }
        progress("Carving river networks and drainage valleys...")
        RiverNetworkSystems.generate(world, seed)
        progress("Suspending sky islands...")
        generateSkyIslands(world, cfg, seed)
        progress("Planting trees...")
        if (cfg.populate) {
            progress("Breeding animals and tribes...")
            populate(world, Random(seed * 7 + 1))
        }
        world.markAllDirty()
        // Every visible sky island now owns a separate, fully generated simulation world.
        IslandWorldSystems.ensureWorlds(world)
        progress("Splitting atoms...")
        return world
    }

    /** Scatters herds, predators and a few starting tribes so a new world is alive straight away. */
    fun populate(world: World, rnd: Random) {
        val area = world.w * world.h
        fun spot(pred: (Int) -> Boolean): Pair<Float, Float>? {
            repeat(80) {
                val x = rnd.nextInt(world.w)
                val y = rnd.nextInt(world.h)
                if (pred(world.tileAt(x, y))) return Pair(x + 0.5f, y + 0.5f)
            }
            return null
        }
        repeat(min(area / 4500, 700)) {
            val p = spot { tile ->
                val capacity = BiomeSystems.wildlifeSuitability(tile)
                capacity > 0f && rnd.nextFloat() < capacity
            } ?: return@repeat
            val habitat = world.tileAt(p.first.toInt(), p.second.toInt())
            val fauna = BiomeSystems.herbivores(habitat)
            val key = fauna[rnd.nextInt(fauna.size)]
            repeat(3 + rnd.nextInt(4)) { world.spawnAt(key, p.first, p.second, 3) }
        }
        repeat(min(area / 25000, 140)) {
            val p = spot { tile ->
                val capacity = BiomeSystems.wildlifeSuitability(tile)
                capacity >= 0.35f && rnd.nextFloat() < capacity
            } ?: return@repeat
            val habitat = world.tileAt(p.first.toInt(), p.second.toInt())
            val fauna = BiomeSystems.predators(habitat)
            val key = fauna[rnd.nextInt(fauna.size)]
            repeat(1 + rnd.nextInt(3)) { world.spawnAt(key, p.first, p.second, 3) }
        }
        repeat(min(area / 40000, 80)) {
            val p = spot { it == Tile.SAND } ?: return@repeat
            repeat(2 + rnd.nextInt(3)) { world.spawnAt("crab", p.first, p.second, 3) }
        }
        val tribes = min(area / 30000, 110)
        val taken = ArrayList<Pair<Float, Float>>()
        var tries = 0
        while (taken.size < tribes && tries < tribes * 12) {
            tries++
            val p = spot { BiomeSystems.isFertile(it) || it == Tile.SOIL } ?: continue
            if (taken.any { (it.first - p.first) * (it.first - p.first) + (it.second - p.second) * (it.second - p.second) < 40f * 40f }) continue
            val r = rnd.nextInt(10)
            val sp = when { r < 7 -> Sp.HUMAN; r == 7 -> Sp.ELF; r == 8 -> Sp.ORC; else -> Sp.DWARF }
            world.spawnTribe(sp, p.first, p.second)
            taken.add(p)
        }
        world.drainSounds()
        world.drainToasts()
        world.fxs().clear()
        world.history.clear()
    }
}
