package com.luokai.luoworldbox.core

import java.io.File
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

/** Stored beside legacy world saves, preserving compatibility with old World serialization. */
class DimensionalState : Serializable {
    var observerW: Float = 0f
    var observerZ: Float = 0f
    var nextId: Int = 1
    var nextForm: Int = 0
    val structures = ArrayList<DimensionalStructure>()
}

/** New envelope keeps the original DimensionalState binary schema intact for existing saves. */
class DimensionalSaveEnvelope(
    var version: Int = 1,
    val state: DimensionalState = DimensionalState(),
    val cells: ArrayList<DimensionalCell> = ArrayList(),
    var nextMaterial: Int = 0
) : Serializable

object DimensionalSystems {
    private val states = WeakHashMap<World, DimensionalState>()
    private val cellsByWorld = WeakHashMap<World, ArrayList<DimensionalCell>>()
    private val nextMaterialByWorld = WeakHashMap<World, Int>()
    private val forms = arrayOf(
        "Tesseract Anchor", "W-Gate", "Hyper Habitat", "Axiom Observatory",
        "Dimensional Foundry", "Hyper Garden", "Foldspace Tower", "World Seed"
    )
    private val materials = arrayOf("Axiom Glass", "Voidsilver", "Chronal Crystal", "Lifeweave", "Stellar Bone", "Voidstone")

    @Synchronized fun state(world: World): DimensionalState = states.getOrPut(world) { DimensionalState() }
    @Synchronized fun snapshot(world: World): List<DimensionalStructure> = state(world).structures.map { it.copy() }
    @Synchronized fun cells(world: World): MutableList<DimensionalCell> = cellsByWorld.getOrPut(world) { ArrayList() }
    @Synchronized fun snapshotCells(world: World): List<DimensionalCell> = cells(world).toList()
    fun forms(): List<String> = forms.toList()
    fun materials(): List<String> = materials.toList()
    @Synchronized fun snapshotCells(world: World): List<DimensionalCell> = state(world).cells.toList()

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

    @Synchronized fun create(world: World, x: Float, y: Float, z: Float = 0f): DimensionalStructure? {
        val s = state(world)
        if (s.structures.size >= 2000) return null
        val id = s.nextId++
        val form = forms[Math.floorMod(s.nextForm++, forms.size)]
        val item = DimensionalStructure(
            id, form + " #" + id, form,
            x.coerceIn(0f, (world.w - 1).toFloat()),
            y.coerceIn(0f, (world.h - 1).toFloat()),
            z.coerceIn(-10000f, 10000f), s.observerW,
            if (form == "World Seed") 1.35f else 1f
        )
        s.structures.add(item)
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

    @Synchronized fun moveStructureZ(world: World, id: Int, deltaZ: Float): Float? {
        val item = state(world).structures.firstOrNull { it.id == id } ?: return null
        item.z = (item.z + deltaZ.coerceIn(-8f, 8f)).coerceIn(-100000f, 100000f)
        return item.z
    }

    @Synchronized fun delete(world: World, id: Int): Boolean = state(world).structures.removeAll { it.id == id }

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
            appendLine("Independent spatial axes: X, Y, Z, W")
            appendLine("Constructed 4D objects: " + s.structures.size + " / 2000")
            appendLine("Authored 4D hypervoxels: " + cells(world).size + " / 10000")
            appendLine("The view projects four-dimensional geometry into a navigable cross-section.")
            appendLine("Moving along W changes the observed slice; structures retain independent W coordinates.")
            appendLine()
            if (s.structures.isEmpty()) appendLine("No dimensional structures have been created yet.")
            for (item in s.structures.takeLast(80).asReversed()) {
                appendLine("#" + item.id + " " + item.name)
                appendLine("X=" + "%.1f".format(item.x) + " Y=" + "%.1f".format(item.y) +
                    " Z=" + "%.1f".format(item.z) + " W=" + "%.2f".format(item.w))
            }
        }
    }

    /** Perspective projection of one tesseract vertex into a 3D view volume. */
    fun projectVertex(index: Int, angle: Float): FloatArray {
        require(index in 0..15)
        val result = FloatArray(4)
        projectVertexInto(index, angle, result, 0)
        return result
    }

    fun projectVertices(angle: Float, output: FloatArray) {
        require(output.size >= 64)
        for (index in 0..15) projectVertexInto(index, angle, output, index * 4)
    }

    private fun projectVertexInto(index: Int, angle: Float, output: FloatArray, offset: Int) {
        var x = if (index and 1 == 0) -1f else 1f
        var y = if (index and 2 == 0) -1f else 1f
        var z = if (index and 4 == 0) -1f else 1f
        var w = if (index and 8 == 0) -1f else 1f
        var nx = x * cos(angle) - w * sin(angle)
        var nw = x * sin(angle) + w * cos(angle)
        x = nx; w = nw
        nx = y * cos(angle * 0.73f) - w * sin(angle * 0.73f)
        nw = y * sin(angle * 0.73f) + w * cos(angle * 0.73f)
        y = nx; w = nw
        val nz = z * cos(angle * 0.51f) - w * sin(angle * 0.51f)
        nw = z * sin(angle * 0.51f) + w * cos(angle * 0.51f)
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
            val envelope = DimensionalSaveEnvelope(
                1, state(world), ArrayList(cells(world)), nextMaterialByWorld[world] ?: 0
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
                val raw = ObjectInputStream(source.inputStream().buffered()).use { it.readObject() }
                val envelope = when (raw) {
                    is DimensionalSaveEnvelope -> if (raw.version == 1) raw else continue
                    // First 4D release wrote DimensionalState directly; keep loading that exact schema.
                    is DimensionalState -> DimensionalSaveEnvelope(1, raw, ArrayList(), 0)
                    else -> continue
                }
                val loaded = envelope.state
                if (!loaded.observerZ.isFinite() || !loaded.observerW.isFinite()) continue
                loaded.structures.removeAll { item ->
                    !item.x.isFinite() || !item.y.isFinite() || !item.z.isFinite() || !item.w.isFinite() ||
                        !item.scale.isFinite() || item.scale <= 0f || item.name.isBlank() || item.form !in forms
                }
                if (loaded.structures.size > 2000) loaded.structures.subList(2000, loaded.structures.size).clear()
                envelope.cells.removeAll { it.x !in 0 until world.w || it.y !in 0 until world.h || it.material !in materials }
                if (envelope.cells.size > 10000) envelope.cells.subList(10000, envelope.cells.size).clear()
                loaded.nextId = maxOf(1, loaded.nextId, (loaded.structures.maxOfOrNull { it.id } ?: 0) + 1)
                states[world] = loaded
                cellsByWorld[world] = envelope.cells
                nextMaterialByWorld[world] = Math.floorMod(envelope.nextMaterial, materials.size)
                return
            } catch (_: Exception) { /* Try the last known-good backup. */ }
        }
        states[world] = DimensionalState()
        cellsByWorld[world] = ArrayList()
        nextMaterialByWorld[world] = 0
    }

}
