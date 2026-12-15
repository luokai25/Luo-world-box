package com.luokai.luoworldbox.core

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.max

/**
 * Roads are persistent ground-surface materials, not sprite overlays.
 * Their tile materials are saved in a sidecar so older Java-serialized World saves remain compatible.
 */
object RoadSystems {
    const val NONE = 0
    const val DIRT = 1
    const val STONE = 2
    const val ASPHALT = 3
    private const val FORMAT_VERSION = 1
    private val surfaces = Collections.synchronizedMap(WeakHashMap<World, ByteArray>())
    // Hot-path cache: TileRender asks for a surface for every visible tile.
    @Volatile private var cachedWorld: World? = null
    @Volatile private var cachedSurfaces: ByteArray? = null

    private fun surfaceArray(world: World): ByteArray = synchronized(surfaces) {
        val data = surfaces[world] ?: ByteArray(world.w * world.h).also { surfaces[world] = it }
        cachedSurfaces = data
        cachedWorld = world
        data
    }

    fun surfaceAt(world: World, index: Int): Int {
        if (cachedWorld !== world) {
            synchronized(surfaces) {
                val data = surfaces[world]
                cachedSurfaces = data
                cachedWorld = world
            }
        }
        return cachedSurfaces?.getOrNull(index)?.toInt()?.and(0xFF) ?: NONE
    }

    fun surfaceForEra(era: Int): Int = when {
        era >= 8 -> ASPHALT
        era >= 4 -> STONE
        else -> DIRT
    }

    fun speedMultiplier(surface: Int): Float = when (surface) {
        DIRT -> 1.12f
        STONE -> 1.24f
        ASPHALT -> 1.38f
        else -> 1f
    }

    /** Orthogonal cells create deliberate streets instead of noisy diagonal zigzags. */
    fun orthogonalPath(x0: Int, y0: Int, x1: Int, y1: Int, horizontalFirst: Boolean): List<Int> {
        val result = ArrayList<Int>(abs(x1 - x0) + abs(y1 - y0) + 1)
        var x = x0
        var y = y0
        result.add(pack(x, y))
        if (horizontalFirst) {
            while (x != x1) { x += if (x1 > x) 1 else -1; result.add(pack(x, y)) }
            while (y != y1) { y += if (y1 > y) 1 else -1; result.add(pack(x, y)) }
        } else {
            while (y != y1) { y += if (y1 > y) 1 else -1; result.add(pack(x, y)) }
            while (x != x1) { x += if (x1 > x) 1 else -1; result.add(pack(x, y)) }
        }
        return result
    }

    fun pack(x: Int, y: Int): Int = (y shl 16) or (x and 0xFFFF)
    fun unpackX(point: Int): Int = point and 0xFFFF
    fun unpackY(point: Int): Int = point ushr 16

    /** Ground material is blended into the terrain pixel itself, with restrained natural texture. */
    fun groundColor(base: Int, surface: Int, x: Int, y: Int): Int {
        val material = when (surface) {
            DIRT -> 0xFF92704A.toInt()
            STONE -> 0xFF9B9A91.toInt()
            ASPHALT -> 0xFF34383D.toInt()
            else -> return base
        }
        val noise = ((x * 73) xor (y * 151) xor (x * y * 19)) and 15
        val textured = when (surface) {
            DIRT -> TileRender.mix(material, 0xFF60472F.toInt(), noise / 110f)
            STONE -> TileRender.mix(material, 0xFF5F625F.toInt(), noise / 145f)
            else -> TileRender.mix(material, 0xFF171A1E.toInt(), noise / 180f)
        }
        val blend = when (surface) {
            DIRT -> 0.84f
            STONE -> 0.9f
            ASPHALT -> 0.94f
            else -> 0f
        }
        return TileRender.mix(base, textured, blend)
    }

    fun routeTileCost(terrain: Int, existingSurface: Int): Float {
        if (Tile.isWater(terrain) || terrain == Tile.LAVA || terrain == Tile.MOUNTAIN ||
            terrain == Tile.CRYSTAL) return Float.POSITIVE_INFINITY
        val base = when (terrain) {
            Tile.HILLS, Tile.ROCKLANDS -> 2.2f
            Tile.FOREST, Tile.JUNGLE, Tile.MAPLE, Tile.BIRCH -> 1.8f
            Tile.SWAMP, Tile.SINGULARITY -> 2.8f
            Tile.SNOW, Tile.PERMAFROST -> 1.7f
            else -> 1f
        }
        return if (existingSurface != NONE) 0.25f else base
    }

    fun onTerrainChanged(world: World, index: Int, terrain: Int) {
        if (terrain != Tile.DEEP && terrain != Tile.SHALLOW && terrain != Tile.LAVA &&
            terrain != Tile.MOUNTAIN && terrain != Tile.CRYSTAL) return
        synchronized(surfaces) {
            val data = surfaces[world] ?: return
            if (index !in data.indices || data[index].toInt() == NONE) return
            data[index] = NONE.toByte()
        }
        world.dirtyRow(index / world.w)
    }

    private fun roadable(world: World, x: Int, y: Int): Boolean {
        if (!world.inBounds(x, y)) return false
        val index = y * world.w + x
        val terrain = world.tiles[index].toInt()
        return world.bld[index] == 0 && world.fire[index].toInt() == 0 &&
            routeTileCost(terrain, surfaceAt(world, index)).isFinite()
    }

    private fun pathCost(world: World, path: List<Int>): Float {
        var cost = 0f
        for (point in path) {
            val x = unpackX(point)
            val y = unpackY(point)
            if (!roadable(world, x, y)) return Float.POSITIVE_INFINITY
            val index = y * world.w + x
            cost += routeTileCost(world.tiles[index].toInt(), surfaceAt(world, index))
        }
        return cost
    }

    private fun findHub(world: World, village: Village): Pair<Int, Int>? {
        val cx = village.cx.toInt()
        val cy = village.cy.toInt()
        var best: Pair<Int, Int>? = null
        var bestDistance = Int.MAX_VALUE
        for (y in max(0, cy - 28)..minOf(world.h - 1, cy + 28)) {
            for (x in max(0, cx - 28)..minOf(world.w - 1, cx + 28)) {
                val i = y * world.w + x
                if (surfaceAt(world, i) == NONE || !roadable(world, x, y)) continue
                val d = (x - cx) * (x - cx) + (y - cy) * (y - cy)
                if (d < bestDistance) { bestDistance = d; best = x to y }
            }
        }
        if (best != null) return best
        for (radius in 0..4) {
            for (y in cy - radius..cy + radius) for (x in cx - radius..cx + radius) {
                if (max(kotlin.math.abs(x - cx), kotlin.math.abs(y - cy)) != radius) continue
                if (roadable(world, x, y)) return x to y
            }
        }
        return null
    }

    private fun findEntrance(world: World, building: Building, hub: Pair<Int, Int>): Pair<Int, Int>? {
        val x0 = building.x
        val y0 = building.y
        val x1 = x0 + building.bt.w - 1
        val y1 = y0 + building.bt.h - 1
        var best: Pair<Int, Int>? = null
        var bestDistance = Int.MAX_VALUE
        for (y in y0 - 1..y1 + 1) for (x in x0 - 1..x1 + 1) {
            val perimeter = x == x0 - 1 || x == x1 + 1 || y == y0 - 1 || y == y1 + 1
            if (!perimeter || !roadable(world, x, y)) continue
            val d = (x - hub.first) * (x - hub.first) + (y - hub.second) * (y - hub.second)
            if (d < bestDistance) { bestDistance = d; best = x to y }
        }
        return best
    }

    /** Applies a real ground material to one valid land tile. */
    fun setSurface(world: World, x: Int, y: Int, surface: Int): Boolean {
        if (surface !in DIRT..ASPHALT || !roadable(world, x, y)) return false
        val data = surfaceArray(world)
        val index = y * world.w + x
        if (surface <= data[index].toInt()) return false
        data[index] = surface.toByte()
        world.dirtyRow(y)
        return true
    }

    private fun applyPath(world: World, path: List<Int>, surface: Int): Boolean {
        for (point in path) {
            if (!roadable(world, unpackX(point), unpackY(point))) return false
        }
        var changed = false
        for (point in path) {
            if (setSurface(world, unpackX(point), unpackY(point), surface)) changed = true
        }
        return changed
    }

    /** Adds one building connection per settlement per call; the work is bounded and incremental. */
    fun advance(world: World) {
        if (world.villages.isEmpty()) return
        for (village in world.villages) {
            if (village.buildings.size < 3) continue
            val hub = findHub(world, village) ?: continue
            val count = village.buildings.size
            val ordinal = ((world.time / 8.0).toInt() % count).coerceIn(0, count - 1)
            val building = village.buildings[ordinal]
            val entrance = findEntrance(world, building, hub) ?: continue
            if (entrance == hub) continue
            val horizontal = orthogonalPath(entrance.first, entrance.second, hub.first, hub.second, true)
            val vertical = orthogonalPath(entrance.first, entrance.second, hub.first, hub.second, false)
            val horizontalCost = pathCost(world, horizontal)
            val verticalCost = pathCost(world, vertical)
            val chosen = if (horizontalCost <= verticalCost) horizontal else vertical
            if (chosen.isNotEmpty() && chosen.size <= 96 && pathCost(world, chosen).isFinite()) {
                applyPath(world, chosen, surfaceForEra(village.era))
            }
        }
    }

    /** Store road materials separately so old World serialization layouts are untouched. */
    fun save(dir: File, slot: String, world: World) {
        val data = synchronized(surfaces) { surfaces[world]?.copyOf() } ?: run {
            File(dir, "$slot.roads-v1").delete()
            return
        }
        if (data.none { it.toInt() != NONE }) {
            File(dir, "$slot.roads-v1").delete()
            return
        }
        val target = File(dir, "$slot.roads-v1")
        val temp = File(dir, "$slot.roads-v1.tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(temp))).use {
            it.writeInt(FORMAT_VERSION)
            it.writeInt(world.w)
            it.writeInt(world.h)
            it.writeInt(data.size)
            it.write(data)
        }
        try {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            if (!temp.renameTo(target)) {
                temp.delete()
                throw java.io.IOException("Could not publish road data")
            }
        }
    }

    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.roads-v1")
        if (!file.isFile) return
        runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use {
                val version = it.readInt()
                val width = it.readInt()
                val height = it.readInt()
                val size = it.readInt()
                require(version == FORMAT_VERSION && width == world.w && height == world.h &&
                    size == world.w * world.h && size >= 0)
                val data = ByteArray(size)
                it.readFully(data)
                synchronized(surfaces) { surfaces[world] = data }
                cachedSurfaces = data
                cachedWorld = world
            }
        }.onFailure { file.delete() }
    }
}
