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

class WarRecord(
    val id: Int,
    val kingdomAId: Int,
    val kingdomBId: Int,
    val kingdomAName: String,
    val kingdomBName: String,
    val startedYear: Int,
    val startingPopulationA: Int,
    val startingPopulationB: Int
) {
    var endedYear: Int = -1
    var populationLossA: Int = 0
    var populationLossB: Int = 0
    var winnerId: Int = -1
    var result: String = "Ongoing"
}

class ArmyRecord(
    val id: Int,
    val kingdomId: Int,
    var name: String,
    val formedYear: Int
) {
    var captainId: Int = -1
    var targetKingdomId: Int = -1
    var active: Boolean = true
    var disbandedYear: Int = -1
    var warsParticipated: Int = 0
    val soldierIds = LinkedHashSet<Int>()
}

private class PoliticsState {
    var nextWarId: Int = 1
    var nextArmyId: Int = 1
    val wars = ArrayList<WarRecord>()
    val armies = ArrayList<ArmyRecord>()
}

/**
 * Long-lived political history and army organizations. The core World save graph
 * remains unchanged; this state is written to its own versioned sidecar.
 */
object PoliticsSystems {
    private const val MAGIC = 0x4C574250 // "LWBP"
    private const val VERSION = 1
    private val states = WeakHashMap<World, PoliticsState>()

    @Synchronized
    private fun state(world: World): PoliticsState =
        states.getOrPut(world) { PoliticsState() }

    private fun updateWarHistory(world: World, s: PoliticsState) {
        val activeKeys = world.wars.toHashSet()
        for (key in activeKeys) {
            val aId = (key / 100000L).toInt()
            val bId = (key % 100000L).toInt()
            val a = world.kingdomById(aId) ?: continue
            val b = world.kingdomById(bId) ?: continue
            var record = s.wars.lastOrNull {
                it.endedYear < 0 && it.kingdomAId == aId && it.kingdomBId == bId
            }
            if (record == null) {
                record = WarRecord(
                    s.nextWarId++, aId, bId, a.name, b.name, world.year, a.pop, b.pop
                )
                s.wars.add(record)
                s.armies.filter { it.active && (it.kingdomId == aId || it.kingdomId == bId) }
                    .forEach { it.warsParticipated++ }
            }
            record.populationLossA = (record.startingPopulationA - a.pop).coerceAtLeast(0)
            record.populationLossB = (record.startingPopulationB - b.pop).coerceAtLeast(0)
        }

        for (record in s.wars) {
            if (record.endedYear >= 0 || world.wars.contains(world.warKey(record.kingdomAId, record.kingdomBId))) continue
            record.endedYear = world.year
            val a = world.kingdomById(record.kingdomAId)
            val b = world.kingdomById(record.kingdomBId)
            record.populationLossA = (record.startingPopulationA - (a?.pop ?: 0)).coerceAtLeast(0)
            record.populationLossB = (record.startingPopulationB - (b?.pop ?: 0)).coerceAtLeast(0)
            record.winnerId = when {
                a == null && b == null -> -1
                a == null || a.pop <= 0 -> record.kingdomBId
                b == null || b.pop <= 0 -> record.kingdomAId
                else -> -1
            }
            record.result = when {
                a == null && b == null -> "Both kingdoms fell"
                record.winnerId == record.kingdomAId -> "${record.kingdomAName} prevailed"
                record.winnerId == record.kingdomBId -> "${record.kingdomBName} prevailed"
                else -> "Peace treaty"
            }
        }
    }

    private fun updateArmies(world: World, s: PoliticsState) {
        val soldiersByKingdom = HashMap<Int, ArrayList<Creature>>()
        for (c in world.creatures) {
            if (!c.alive || c.job != Job.SOLDIER || c.kingdomId < 0) continue
            soldiersByKingdom.getOrPut(c.kingdomId) { ArrayList() }.add(c)
        }

        for (kingdom in world.kingdoms) {
            val soldiers = soldiersByKingdom[kingdom.id] ?: arrayListOf()
            var army = s.armies.lastOrNull { it.active && it.kingdomId == kingdom.id }
            if (soldiers.size >= 3) {
                if (army == null) {
                    army = ArmyRecord(
                        s.nextArmyId++, kingdom.id, "Host of ${kingdom.name}", world.year
                    )
                    s.armies.add(army)
                    world.log("The Host of ${kingdom.name} assembled")
                }
                army.active = true
                army.disbandedYear = -1
                for (soldier in soldiers) army.soldierIds.add(soldier.id)

                val captain = soldiers.maxByOrNull {
                    it.kills * 8f + it.realm * 500f + it.stage * 25f + it.talent * 100f + it.age * 0.1f
                }
                if (captain != null && army.captainId != captain.id) {
                    army.captainId = captain.id
                    world.log("${captain.name} took command of the Host of ${kingdom.name}")
                }

                val enemy = world.kingdoms
                    .filter { it.id != kingdom.id && world.atWar(kingdom.id, it.id) }
                    .maxByOrNull { it.pop }
                army.targetKingdomId = enemy?.id ?: -1
                if (enemy != null) {
                    val destination = world.villageById(enemy.capitalId)
                    if (destination != null) {
                        for (soldier in soldiers) {
                            val currentTarget = world.villageById(soldier.target)
                            if (currentTarget == null || !world.atWar(kingdom.id, currentTarget.kingdomId)) {
                                soldier.target = destination.id
                            }
                        }
                    }
                }
            } else if (army != null) {
                army.active = false
                army.disbandedYear = world.year
                army.targetKingdomId = -1
                world.log("The Host of ${kingdom.name} disbanded")
            }
        }

        for (army in s.armies) {
            army.warsParticipated = s.wars.count { it.kingdomAId == army.kingdomId || it.kingdomBId == army.kingdomId }
            if (army.active && world.kingdomById(army.kingdomId) == null) {
                army.active = false
                army.disbandedYear = world.year
                army.targetKingdomId = -1
            }
        }
    }

    @Synchronized
    fun tick(world: World) {
        val s = state(world)
        updateWarHistory(world, s)
        updateArmies(world, s)
    }

    @Synchronized
    fun wars(world: World): List<WarRecord> =
        state(world).wars.sortedByDescending { it.startedYear }.toList()

    @Synchronized
    fun armies(world: World): List<ArmyRecord> =
        state(world).armies.sortedWith(compareByDescending<ArmyRecord> { it.active }.thenByDescending { it.formedYear }).toList()

    @Synchronized
    fun army(world: World, id: Int): ArmyRecord? = state(world).armies.firstOrNull { it.id == id }

    private fun fingerprint(world: World): String = listOf(
        world.seed, world.w, world.h, world.year, world.time.toBits(),
        world.totalDeaths, world.creatures.size, world.villages.size, world.kingdoms.size
    ).joinToString(":")

    @Synchronized
    fun save(dir: File, slot: String, world: World) {
        if (!dir.exists() && !dir.mkdirs()) throw java.io.IOException("Could not create save directory")
        val s = state(world)
        val tmp = File(dir, "$slot.politics.tmp")
        val dst = File(dir, "$slot.politics")
        try {
            DataOutputStream(BufferedOutputStream(tmp.outputStream())).use { out ->
                out.writeInt(MAGIC)
                out.writeInt(VERSION)
                out.writeUTF(fingerprint(world))
                out.writeInt(s.nextWarId)
                out.writeInt(s.nextArmyId)
                out.writeInt(s.wars.size)
                for (war in s.wars) {
                    out.writeInt(war.id); out.writeInt(war.kingdomAId); out.writeInt(war.kingdomBId)
                    out.writeUTF(war.kingdomAName); out.writeUTF(war.kingdomBName)
                    out.writeInt(war.startedYear); out.writeInt(war.startingPopulationA); out.writeInt(war.startingPopulationB)
                    out.writeInt(war.endedYear); out.writeInt(war.populationLossA); out.writeInt(war.populationLossB)
                    out.writeInt(war.winnerId); out.writeUTF(war.result)
                }
                out.writeInt(s.armies.size)
                for (army in s.armies) {
                    out.writeInt(army.id); out.writeInt(army.kingdomId); out.writeUTF(army.name)
                    out.writeInt(army.formedYear); out.writeInt(army.captainId); out.writeInt(army.targetKingdomId)
                    out.writeBoolean(army.active); out.writeInt(army.disbandedYear); out.writeInt(army.warsParticipated)
                    out.writeInt(army.soldierIds.size)
                    for (id in army.soldierIds) out.writeInt(id)
                }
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

    private fun read(file: File, world: World): PoliticsState? = try {
        DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
            if (input.readInt() != MAGIC || input.readInt() != VERSION) return@use null
            if (input.readUTF() != fingerprint(world)) return@use null
            val s = PoliticsState()
            s.nextWarId = input.readInt().coerceAtLeast(1)
            s.nextArmyId = input.readInt().coerceAtLeast(1)
            val warCount = input.readInt().coerceIn(0, 100000)
            repeat(warCount) {
                val war = WarRecord(
                    input.readInt(), input.readInt(), input.readInt(), input.readUTF(), input.readUTF(),
                    input.readInt(), input.readInt(), input.readInt()
                )
                war.endedYear = input.readInt()
                war.populationLossA = input.readInt()
                war.populationLossB = input.readInt()
                war.winnerId = input.readInt()
                war.result = input.readUTF()
                s.wars.add(war)
            }
            val armyCount = input.readInt().coerceIn(0, 100000)
            repeat(armyCount) {
                val army = ArmyRecord(input.readInt(), input.readInt(), input.readUTF(), input.readInt())
                army.captainId = input.readInt()
                army.targetKingdomId = input.readInt()
                army.active = input.readBoolean()
                army.disbandedYear = input.readInt()
                army.warsParticipated = input.readInt()
                val memberCount = input.readInt().coerceIn(0, 1000000)
                repeat(memberCount) { army.soldierIds.add(input.readInt()) }
                s.armies.add(army)
            }
            s
        }
    } catch (_: Exception) { null }

    @Synchronized
    fun load(dir: File, slot: String, world: World) {
        val file = File(dir, "$slot.politics")
        states[world] = if (file.exists()) read(file, world) ?: PoliticsState() else PoliticsState()
    }
}
