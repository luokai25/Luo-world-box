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

class AllianceRecord(val id: Int, var name: String, val foundedYear: Int) {
    val memberIds = LinkedHashSet<Int>()
    var renown: Int = 0
    var warsWon: Int = 0
    var dissolvedYear: Int = -1
}

class KingdomRelation(
    val kingdomAId: Int,
    val kingdomBId: Int,
    var lastYear: Int
) {
    var opinion: Float = 0f
    var trust: Float = 55f
    var grievance: Float = 0f
    var peaceYears: Int = 0
    var allianceId: Int = -1
}

class PoliticalPlan(
    val id: Int,
    val type: Int,
    val actorId: Int,
    val targetId: Int,
    val startedYear: Int,
    val durationYears: Int,
    val reason: String
) {
    var status: Int = 0 // 0 active, 1 completed, 2 cancelled
    var completedYear: Int = -1
    var progress: Float = 0f
    var outcome: String = ""
}

class ClanRecord(
    val id: Int,
    var name: String,
    val kingdomId: Int,
    val speciesId: Int,
    val homeVillageId: Int,
    val foundedYear: Int
) {
    val familyIds = LinkedHashSet<Int>()
    var chiefId: Int = -1
    var influence: Float = 0f
    var renown: Int = 0
    var dissolvedYear: Int = -1
}

private class PoliticsState {
    var nextWarId: Int = 1
    var nextArmyId: Int = 1
    var nextAllianceId: Int = 1
    var nextPlanId: Int = 1
    var nextClanId: Int = 1
    var lastClanYear: Int = -1
    val wars = ArrayList<WarRecord>()
    val armies = ArrayList<ArmyRecord>()
    val alliances = ArrayList<AllianceRecord>()
    val relations = HashMap<Long, KingdomRelation>()
    val plans = ArrayList<PoliticalPlan>()
    val clans = ArrayList<ClanRecord>()
}

/**
 * Long-lived political history and army organizations. The core World save graph
 * remains unchanged; this state is written to its own versioned sidecar.
 */
object PoliticsSystems {
    const val WAR_PREPARATION = 0
    private const val MAGIC = 0x4C574250 // "LWBP"
    private const val VERSION = 5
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
            if (record.winnerId >= 0) {
                val winningAlliance = s.alliances.firstOrNull {
                    it.dissolvedYear < 0 && record.winnerId in it.memberIds
                }
                if (winningAlliance != null) {
                    winningAlliance.warsWon++
                    winningAlliance.renown += 10 + record.populationLossA + record.populationLossB
                }
                for (clan in s.clans) {
                    if (clan.dissolvedYear < 0 && clan.kingdomId == record.winnerId) {
                        clan.renown += 1 + (record.populationLossA + record.populationLossB) / 10
                    }
                }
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

    private fun inActiveAlliance(s: PoliticsState, kingdomId: Int): Boolean =
        s.alliances.any { it.dissolvedYear < 0 && kingdomId in it.memberIds }

    private fun updateRelations(world: World, s: PoliticsState) {
        val kingdoms = world.kingdoms
        for (i in 0 until kingdoms.size) for (j in i + 1 until kingdoms.size) {
            val a = kingdoms[i]
            val b = kingdoms[j]
            val key = world.warKey(a.id, b.id)
            val relation = s.relations.getOrPut(key) {
                KingdomRelation(minOf(a.id, b.id), maxOf(a.id, b.id), world.year)
            }
            val atWar = world.atWar(a.id, b.id)
            if (atWar) {
                relation.opinion = (relation.opinion - 2.5f).coerceAtLeast(-100f)
                relation.trust = (relation.trust - 3f).coerceAtLeast(0f)
                relation.grievance = (relation.grievance + 1.5f).coerceAtMost(100f)
                relation.peaceYears = 0
            } else {
                relation.peaceYears += (world.year - relation.lastYear).coerceAtLeast(0)
                val sameSpecies = a.speciesId == b.speciesId
                val sharedEnemy = kingdoms.any {
                    it.id != a.id && it.id != b.id && world.atWar(a.id, it.id) && world.atWar(b.id, it.id)
                }
                relation.trust = (relation.trust + 0.12f + (if (sameSpecies) 0.16f else 0f) +
                    (if (sharedEnemy) 0.45f else 0f)).coerceAtMost(100f)
                relation.opinion = (relation.opinion + 0.08f + (if (sameSpecies) 0.12f else 0f) +
                    (if (sharedEnemy) 0.3f else 0f) - relation.grievance * 0.001f).coerceIn(-100f, 100f)
                relation.grievance = (relation.grievance - 0.05f).coerceAtLeast(0f)
            }
            relation.lastYear = world.year

            if (!atWar && relation.trust >= 76f && relation.opinion >= 8f && relation.peaceYears >= 2 &&
                !inActiveAlliance(s, a.id) && !inActiveAlliance(s, b.id)) {
                val alliance = AllianceRecord(
                    s.nextAllianceId++, "${Names.make(world.rnd, 2)} Accord", world.year
                )
                alliance.memberIds.add(a.id)
                alliance.memberIds.add(b.id)
                s.alliances.add(alliance)
                relation.allianceId = alliance.id
                world.log("${a.name} and ${b.name} formed the ${alliance.name}")
            }
        }

        // A third kingdom may join an existing accord after building trust with every member.
        for (alliance in s.alliances.filter { it.dissolvedYear < 0 }) {
            for (candidate in kingdoms) {
                if (candidate.id in alliance.memberIds || inActiveAlliance(s, candidate.id)) continue
                val links = alliance.memberIds.mapNotNull { memberId ->
                    s.relations[world.warKey(candidate.id, memberId)]
                }
                if (links.size != alliance.memberIds.size || links.isEmpty()) continue
                if (links.all { it.trust >= 72f && it.peaceYears >= 2 } &&
                    alliance.memberIds.none { world.atWar(candidate.id, it) }) {
                    alliance.memberIds.add(candidate.id)
                    for (memberId in alliance.memberIds) {
                        s.relations[world.warKey(candidate.id, memberId)]?.allianceId = alliance.id
                    }
                    world.log("${candidate.name} joined the ${alliance.name}")
                }
            }
        }
    }

    private fun updateAlliances(world: World, s: PoliticsState) {
        for (alliance in s.alliances) {
            if (alliance.dissolvedYear >= 0) continue
            alliance.memberIds.removeAll { world.kingdomById(it) == null }
            val members = alliance.memberIds.toList()
            val internalWar = members.indices.any { i ->
                (i + 1 until members.size).any { j -> world.atWar(members[i], members[j]) }
            }
            if (members.size < 2 || internalWar) {
                alliance.dissolvedYear = world.year
                for (relation in s.relations.values) if (relation.allianceId == alliance.id) relation.allianceId = -1
                world.log("The ${alliance.name} dissolved")
                continue
            }

            val activeWars = s.wars.filter { it.endedYear < 0 }
            for (war in activeWars) {
                val alliedSide = when {
                    war.kingdomAId in alliance.memberIds -> war.kingdomAId
                    war.kingdomBId in alliance.memberIds -> war.kingdomBId
                    else -> -1
                }
                if (alliedSide < 0) continue
                val enemyId = if (alliedSide == war.kingdomAId) war.kingdomBId else war.kingdomAId
                if (enemyId in alliance.memberIds) continue
                for (allyId in alliance.memberIds) {
                    if (allyId == alliedSide || world.kingdomById(allyId) == null || world.atWar(allyId, enemyId)) continue
                    val ally = world.kingdomById(allyId) ?: continue
                    val enemy = world.kingdomById(enemyId) ?: continue
                    world.wars.add(world.warKey(allyId, enemyId))
                    world.log("${ally.name} joined ${war.kingdomAName} and ${war.kingdomBName} through the ${alliance.name}")
                }
            }
        }
    }

    private fun advancePlans(world: World, s: PoliticsState) {
        for (plan in s.plans) {
            if (plan.status != 0) continue
            val actor = world.kingdomById(plan.actorId)
            val target = world.kingdomById(plan.targetId)
            if (actor == null || target == null) {
                plan.status = 2
                plan.completedYear = world.year
                plan.outcome = "Cancelled: a kingdom no longer exists"
                continue
            }
            if (!world.laws.wars) {
                plan.status = 2
                plan.completedYear = world.year
                plan.outcome = "Cancelled: war is forbidden by world law"
                continue
            }
            if (world.atWar(plan.actorId, plan.targetId)) {
                plan.status = 1
                plan.completedYear = world.year
                plan.progress = 1f
                plan.outcome = "The conflict began through another event"
                continue
            }
            if (areAllied(world, plan.actorId, plan.targetId)) {
                plan.status = 2
                plan.completedYear = world.year
                plan.outcome = "Cancelled: the kingdoms formed an alliance"
                continue
            }
            val elapsed = (world.year - plan.startedYear).coerceAtLeast(0)
            plan.progress = (elapsed.toFloat() / plan.durationYears.coerceAtLeast(1)).coerceIn(0f, 1f)
            if (elapsed >= plan.durationYears) {
                world.wars.add(world.warKey(plan.actorId, plan.targetId))
                plan.status = 1
                plan.completedYear = world.year
                plan.progress = 1f
                plan.outcome = "War declared after preparations"
                world.log("${actor.name} declared war on ${target.name} after a political plan")
            }
        }
    }

    private fun updateClans(world: World, s: PoliticsState) {
        val livingById = world.creatures.filter { it.alive }.associateBy { it.id }
        val familiesByPolity = HashMap<Pair<Int, Int>, ArrayList<MetaFamily>>()
        val homeCounts = HashMap<Pair<Int, Int>, HashMap<Int, Int>>()

        for (family in MetaSystems.families(world)) {
            val locations = HashMap<Pair<Int, Int>, Int>()
            for (person in MetaSystems.people(world, family.id)) {
                val creature = livingById[person.creatureId] ?: continue
                if (creature.kingdomId < 0 || creature.villageId < 0) continue
                val key = Pair(creature.kingdomId, creature.villageId)
                locations[key] = (locations[key] ?: 0) + 1
            }
            val home = locations.maxByOrNull { it.value }?.key ?: continue
            val polity = Pair(home.first, family.speciesId)
            familiesByPolity.getOrPut(polity) { ArrayList() }.add(family)
            val byVillage = homeCounts.getOrPut(polity) { HashMap() }
            byVillage[home.second] = (byVillage[home.second] ?: 0) + 1
        }

        val validPolities = HashSet<Pair<Int, Int>>()
        for ((polity, families) in familiesByPolity) {
            if (families.size < 2) continue
            val kingdom = world.kingdomById(polity.first) ?: continue
            val homeVillageId = homeCounts[polity]?.maxByOrNull { it.value }?.key ?: -1
            val homeVillage = world.villageById(homeVillageId) ?: continue
            validPolities.add(polity)
            var clan = s.clans.firstOrNull {
                it.dissolvedYear < 0 && it.kingdomId == polity.first && it.speciesId == polity.second
            }
            if (clan == null) {
                val speciesName = Sp.all[polity.second.coerceIn(0, Sp.all.lastIndex)].name
                clan = ClanRecord(
                    s.nextClanId++, "$speciesName Clan of ${kingdom.name}",
                    kingdom.id, polity.second, homeVillage.id, world.year
                )
                s.clans.add(clan)
                world.log("${clan.name} emerged within ${kingdom.name}")
            }
            for (family in families) clan.familyIds.add(family.id)

            val members = clan.familyIds.asSequence()
                .flatMap { MetaSystems.people(world, it).asSequence() }
                .mapNotNull { livingById[it.creatureId] }
                .filter { it.kingdomId == clan.kingdomId && it.spId == clan.speciesId }
                .distinctBy { it.id }
                .toList()
            val chief = members.filter { it.isAdult }.maxByOrNull {
                it.kills * 8f + it.realm * 500f + it.stage * 25f + it.talent * 100f + it.age * 0.1f
            }
            if (chief != null && clan.chiefId != chief.id) {
                clan.chiefId = chief.id
                world.log("${chief.name} became chief of ${clan.name}")
            }
            clan.influence = (members.size.toFloat() / kingdom.pop.coerceAtLeast(1)).coerceIn(0f, 1f)
        }

        for (clan in s.clans) {
            if (clan.dissolvedYear >= 0) continue
            val polity = Pair(clan.kingdomId, clan.speciesId)
            if (world.kingdomById(clan.kingdomId) == null || polity !in validPolities) {
                clan.dissolvedYear = world.year
                world.log("${clan.name} dissolved")
            }
        }
    }

    @Synchronized
    fun tick(world: World) {
        val s = state(world)
        advancePlans(world, s)
        updateWarHistory(world, s)
        updateRelations(world, s)
        updateAlliances(world, s)
        updateArmies(world, s)
        if (s.lastClanYear != world.year) {
            updateClans(world, s)
            s.lastClanYear = world.year
        }
    }

    /** Remove a migrant from source-world military rosters without recording a death. */
    @Synchronized
    fun onCreatureMigrated(world: World, creatureId: Int) {
        val s = state(world)
        for (army in s.armies) {
            army.soldierIds.remove(creatureId)
            if (army.captainId == creatureId) army.captainId = -1
        }
        for (clan in s.clans) if (clan.chiefId == creatureId) clan.chiefId = -1
    }

    @Synchronized
    fun hasActiveWarPlan(world: World, aId: Int, bId: Int): Boolean =
        state(world).plans.any {
            it.status == 0 && it.type == WAR_PREPARATION &&
                ((it.actorId == aId && it.targetId == bId) || (it.actorId == bId && it.targetId == aId))
        }

    @Synchronized
    fun proposeWar(world: World, actorId: Int, targetId: Int, reason: String) {
        val s = state(world)
        if (world.atWar(actorId, targetId) || hasActiveWarPlan(world, actorId, targetId) ||
            areAllied(world, actorId, targetId)) return
        val actor = world.kingdomById(actorId) ?: return
        val target = world.kingdomById(targetId) ?: return
        val duration = 1 + world.rnd.nextInt(2)
        s.plans.add(PoliticalPlan(
            s.nextPlanId++, WAR_PREPARATION, actorId, targetId, world.year, duration, reason
        ))
        world.log("${actor.name} began preparations against ${target.name}")
    }

    @Synchronized
    fun plans(world: World): List<PoliticalPlan> =
        state(world).plans.sortedWith(compareBy<PoliticalPlan> { it.status }.thenByDescending { it.startedYear }).toList()

    @Synchronized
    fun plan(world: World, id: Int): PoliticalPlan? = state(world).plans.firstOrNull { it.id == id }

    @Synchronized
    fun clans(world: World): List<ClanRecord> =
        state(world).clans.sortedWith(compareBy<ClanRecord> { it.dissolvedYear >= 0 }.thenByDescending { it.renown }).toList()

    @Synchronized
    fun clan(world: World, id: Int): ClanRecord? = state(world).clans.firstOrNull { it.id == id }


    @Synchronized
    fun areAllied(world: World, aId: Int, bId: Int): Boolean {
        if (aId == bId) return false
        val s = state(world)
        return s.alliances.any {
            it.dissolvedYear < 0 && aId in it.memberIds && bId in it.memberIds
        }
    }

    @Synchronized
    fun alliances(world: World): List<AllianceRecord> =
        state(world).alliances.sortedWith(compareBy<AllianceRecord> { it.dissolvedYear >= 0 }.thenByDescending { it.renown }).toList()

    @Synchronized
    fun alliance(world: World, id: Int): AllianceRecord? = state(world).alliances.firstOrNull { it.id == id }

    @Synchronized
    fun relation(world: World, aId: Int, bId: Int): KingdomRelation? =
        state(world).relations[world.warKey(aId, bId)]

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
                out.writeInt(s.nextAllianceId)
                out.writeInt(s.alliances.size)
                for (alliance in s.alliances) {
                    out.writeInt(alliance.id); out.writeUTF(alliance.name); out.writeInt(alliance.foundedYear)
                    out.writeInt(alliance.renown); out.writeInt(alliance.warsWon); out.writeInt(alliance.dissolvedYear)
                    out.writeInt(alliance.memberIds.size)
                    for (memberId in alliance.memberIds) out.writeInt(memberId)
                }
                out.writeInt(s.relations.size)
                for (relation in s.relations.values) {
                    out.writeInt(relation.kingdomAId); out.writeInt(relation.kingdomBId); out.writeInt(relation.lastYear)
                    out.writeFloat(relation.opinion); out.writeFloat(relation.trust); out.writeFloat(relation.grievance)
                    out.writeInt(relation.peaceYears); out.writeInt(relation.allianceId)
                }
                out.writeInt(s.nextPlanId)
                out.writeInt(s.plans.size)
                for (plan in s.plans) {
                    out.writeInt(plan.id); out.writeInt(plan.type); out.writeInt(plan.actorId); out.writeInt(plan.targetId)
                    out.writeInt(plan.startedYear); out.writeInt(plan.durationYears); out.writeUTF(plan.reason)
                    out.writeInt(plan.status); out.writeInt(plan.completedYear); out.writeFloat(plan.progress); out.writeUTF(plan.outcome)
                }
                out.writeInt(s.nextClanId)
                out.writeInt(s.lastClanYear)
                out.writeInt(s.clans.size)
                for (clan in s.clans) {
                    out.writeInt(clan.id); out.writeUTF(clan.name); out.writeInt(clan.kingdomId); out.writeInt(clan.speciesId)
                    out.writeInt(clan.homeVillageId); out.writeInt(clan.foundedYear); out.writeInt(clan.chiefId)
                    out.writeFloat(clan.influence); out.writeInt(clan.renown); out.writeInt(clan.dissolvedYear)
                    out.writeInt(clan.familyIds.size)
                    for (familyId in clan.familyIds) out.writeInt(familyId)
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
            val magic = input.readInt()
            val version = input.readInt()
            if (magic != MAGIC || version !in 1..VERSION) return@use null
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
            if (version >= 2) {
                s.nextAllianceId = input.readInt().coerceAtLeast(1)
                val allianceCount = input.readInt().coerceIn(0, 100000)
                repeat(allianceCount) {
                    val alliance = AllianceRecord(input.readInt(), input.readUTF(), input.readInt())
                    alliance.renown = input.readInt()
                    alliance.warsWon = input.readInt()
                    alliance.dissolvedYear = input.readInt()
                    val memberCount = input.readInt().coerceIn(0, 100000)
                    repeat(memberCount) { alliance.memberIds.add(input.readInt()) }
                    s.alliances.add(alliance)
                }
                val relationCount = input.readInt().coerceIn(0, 1000000)
                repeat(relationCount) {
                    val relation = KingdomRelation(input.readInt(), input.readInt(), input.readInt())
                    relation.opinion = input.readFloat()
                    relation.trust = input.readFloat()
                    relation.grievance = input.readFloat()
                    relation.peaceYears = input.readInt()
                    relation.allianceId = input.readInt()
                    s.relations[world.warKey(relation.kingdomAId, relation.kingdomBId)] = relation
                }
            }
            if (version >= 3) {
                s.nextPlanId = input.readInt().coerceAtLeast(1)
                val planCount = input.readInt().coerceIn(0, 100000)
                repeat(planCount) {
                    val plan = PoliticalPlan(
                        input.readInt(), input.readInt(), input.readInt(), input.readInt(),
                        input.readInt(), input.readInt(), input.readUTF()
                    )
                    plan.status = input.readInt()
                    plan.completedYear = input.readInt()
                    plan.progress = input.readFloat()
                    plan.outcome = input.readUTF()
                    s.plans.add(plan)
                }
            }
            if (version >= 4) {
                s.nextClanId = input.readInt().coerceAtLeast(1)
                if (version >= 5) s.lastClanYear = input.readInt()
                val clanCount = input.readInt().coerceIn(0, 100000)
                repeat(clanCount) {
                    val clan = ClanRecord(
                        input.readInt(), input.readUTF(), input.readInt(), input.readInt(), input.readInt(), input.readInt()
                    )
                    clan.chiefId = input.readInt()
                    clan.influence = input.readFloat()
                    clan.renown = input.readInt()
                    clan.dissolvedYear = input.readInt()
                    val familyCount = input.readInt().coerceIn(0, 1000000)
                    repeat(familyCount) { clan.familyIds.add(input.readInt()) }
                    s.clans.add(clan)
                }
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
