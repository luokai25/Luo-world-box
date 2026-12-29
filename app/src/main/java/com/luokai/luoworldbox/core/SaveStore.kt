package com.luokai.luoworldbox.core

import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.GZIPInputStream
import java.util.zip.Deflater
import java.util.zip.GZIPOutputStream
import com.luokai.luoworldbox.core.civ.civRecompute

class SaveHeader(val year: Int, val pop: Int, val size: Int, val savedAt: Long) : Serializable

object SaveStore {
    const val AUTO = "autosave"

    private val validSlotName = Regex("[A-Za-z0-9_-]{1,40}")

    private fun validateSlot(slot: String) {
        require(validSlotName.matches(slot)) { "Invalid save slot name" }
    }

    private fun file(dir: File, slot: String): File {
        validateSlot(slot)
        return File(dir, "$slot.sav")
    }

    private fun skyIslandMigrationMarker(dir: File, slot: String): File {
        validateSlot(slot)
        return File(dir, "$slot.sky-islands-v1")
    }

    fun save(dir: File, slot: String, world: World) {
        validateSlot(slot)
        if (!dir.exists() && !dir.mkdirs()) throw IOException("Could not create save directory")
        val tmp = File(dir, "$slot.tmp")
        val dst = file(dir, slot)
        try {
            val gz = object : GZIPOutputStream(tmp.outputStream().buffered(), 1 shl 16) {
                init { def.setLevel(Deflater.BEST_SPEED) }
            }
            ObjectOutputStream(gz).use {
                it.writeObject(SaveHeader(world.year, world.population(), world.w, System.currentTimeMillis()))
                it.writeObject(world)
                it.flush()
            }
            try {
                Files.move(tmp.toPath(), dst.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            SurfaceWaterSystems.save(dir, slot, world)
            MetaSystems.save(dir, slot, world)
            IdentitySystems.save(dir, slot, world)
            PoliticsSystems.save(dir, slot, world)
            SubspeciesSystems.save(dir, slot, world)
            TowerSystems.save(dir, slot, world)
            DimensionalSystems.save(dir, slot, world)
            RoadSystems.save(dir, slot, world)
            OreDepositSystems.save(dir, slot, world)
            ScientificDiscoverySystems.save(dir, slot, world)
            MetallurgySystems.save(dir, slot, world)
            IndustrialChemistrySystems.save(dir, slot, world)
            MedicalSystems.save(dir, slot, world)
            EpidemicSystems.save(dir, slot, world)
            IslandWorldSystems.save(dir, slot, world)
            runCatching { skyIslandMigrationMarker(dir, slot).writeText("1") }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }

    fun load(dir: File, slot: String): World? {
        val f = file(dir, slot)
        if (!f.exists()) return null
        return try {
            val marker = skyIslandMigrationMarker(dir, slot)
            val loadedWorld = ObjectInputStream(GZIPInputStream(f.inputStream().buffered())).use {
                it.readObject() // header
                val w = it.readObject() as World
                MetaSystems.load(dir, slot, w)
                IdentitySystems.load(dir, slot, w)
                PoliticsSystems.load(dir, slot, w)
                SubspeciesSystems.load(dir, slot, w)
                TowerSystems.load(dir, slot, w)
                DimensionalSystems.load(dir, slot, w)
                SurfaceWaterSystems.load(dir, slot, w)
                RoadSystems.load(dir, slot, w)
                OreDepositSystems.load(dir, slot, w)
                ScientificDiscoverySystems.load(dir, slot, w)
                MetallurgySystems.load(dir, slot, w)
                IndustrialChemistrySystems.load(dir, slot, w)
                MedicalSystems.load(dir, slot, w)
                EpidemicSystems.load(dir, slot, w)
                IslandWorldSystems.load(dir, slot, w)
                // Legacy worlds are upgraded once; the sidecar marker preserves intentional zero-island saves.
                if (!marker.exists() && w.islands.isEmpty()) WorldGen.ensureSkyIslands(w)
                // Rebuild derived building and district effects for old and new saves.
                for (v in w.villages) w.civRecompute(v)
                w.markAllDirty()
                w
            }
            if (!marker.exists()) {
                if (loadedWorld.islands.isEmpty()) runCatching { marker.writeText("1") }
                else runCatching { save(dir, slot, loadedWorld) }
            }
            loadedWorld
        } catch (e: Exception) {
            null
        }
    }

    fun header(dir: File, slot: String): SaveHeader? {
        val f = file(dir, slot)
        if (!f.exists()) return null
        return try {
            ObjectInputStream(GZIPInputStream(f.inputStream().buffered())).use { it.readObject() as SaveHeader }
        } catch (e: Exception) {
            null
        }
    }

    fun exists(dir: File, slot: String) = file(dir, slot).exists()
}
