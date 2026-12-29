package com.luokai.luoworldbox.core

import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Random
import java.util.WeakHashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import com.luokai.luoworldbox.core.civ.Items

enum class TowerTrialKind {
    BODY, SPIRIT, ELEMENTAL, BEAST, ILLUSION, DAO, SURVIVAL, GUARDIAN, ASCENSION
}

data class TowerFloor(
    val number: Int,
    val arc: Int,
    val arcName: String,
    val title: String,
    val description: String,
    val guardianName: String,
    val kind: TowerTrialKind,
    val element: Int,
    val threat: Float
)

data class TowerTrialOutcome(
    val success: Boolean,
    val damageFraction: Float,
    val masteryReward: Float,
    val margin: Float
)

class TrialTower(
    val id: Int,
    val x: Float,
    val y: Float,
    val seed: Long,
    val createdAt: Double
) : Serializable {
    @Volatile var riseProgress: Float = 0f
    var floorsCleared: Int = 0
    var deaths: Int = 0
    var ascensions: Int = 0

    companion object { private const val serialVersionUID: Long = 1L }
}

class TowerRun(
    val towerId: Int,
    val creatureId: Int,
    val seed: Long,
    var floor: Int = 1,
    var phase: Int = 0,
    var attempt: Int = 1,
    var elapsed: Float = 0f,
    var divinePatronId: Int = -1
) : Serializable {
    companion object { private const val serialVersionUID: Long = 1L }
}

class TowerRecord(
    val creatureName: String,
    val speciesName: String,
    val floor: Int,
    val ascended: Boolean,
    val died: Boolean,
    val year: Int
) : Serializable {
    companion object { private const val serialVersionUID: Long = 1L }
}

/** Plain data only: never stores a World or Creature reference. */
class TowerState : Serializable {
    var version: Int = 1
    val towers = ArrayList<TrialTower>()
    val runs = ArrayList<TowerRun>()
    val records = ArrayList<TowerRecord>()
    val activeCreatureIds = HashSet<Int>()
    var nextTowerId: Int = 1
    var scanClock: Float = 0f

    companion object { private const val serialVersionUID: Long = 1L }
}

object TowerSystems {
    const val MAX_TOWER_POWER = 40f
    const val MAX_TOWERS = 12
    const val MAX_ACTIVE_PER_TOWER = 8
    const val MAX_ATTEMPTS = 3
    const val PHASES_PER_FLOOR = 3
    const val FLOOR_DURATION_SECONDS = 3.2f
    const val RISE_DURATION_SECONDS = 14f
    const val GATE_RADIUS = 5.5f
    /** The tower occupies a compact, fixed world footprint like an ordinary building. */
    const val WORLD_FOOTPRINT_WIDTH = 4f
    const val WORLD_FOOTPRINT_HEIGHT = 6f
    const val MIN_TOWER_SPACING = 7f
    private const val STATE_VERSION = 1
    private const val OVERLAP_RADIUS = MIN_TOWER_SPACING

    private val states = WeakHashMap<World, TowerState>()

    private val arcNames = listOf(
        "Mortal Foundation", "Beast Frontier", "Elemental Crucible",
        "Phantom Labyrinth", "Spirit Sea", "Ancient Battlefield",
        "Dao Mountain", "Celestial Furnace", "Demon Abyss",
        "Void Frontier", "Heavenly Summit"
    )
    private val trialNames = listOf(
        "Trial of the Iron Body", "Trial of the Unbroken Spirit",
        "Trial of Nine Elements", "Trial of the Sovereign Beast",
        "Trial of the Thousand Illusions", "Trial of Dao Insight",
        "Trial of Endless Survival", "Trial of the Gate Guardian",
        "Trial of Ascension"
    )
    private val trialDescriptions = listOf(
        "Endure crushing force, collapsing stone and a body-forging ordeal.",
        "Resist soul pressure, fear and attacks against spiritual resolve.",
        "Master an elemental hazard whose affinity changes with the floor.",
        "Face a predator whose strength is tuned to this floor's realm.",
        "See through false paths, mirrored enemies and deceptive rewards.",
        "Prove cultivation, insight and control of gathered qi.",
        "Survive a hostile arena that steadily drains health and reserves.",
        "Defeat the guardian sealing the next heavenly gate.",
        "Overcome the arc's final law and claim a step toward the summit."
    )
    private val kinds = TowerTrialKind.values().toList()
    private val arcLore = listOf(
        "The first gate strips away borrowed strength; only discipline and sound foundations survive.",
        "Predators rule these wilds, and every path is contested by creatures that evolved to kill.",
        "Nine primal forces twist the arena; careless cultivators are consumed by unstable elements.",
        "The labyrinth rewrites distance, memory and identity, turning certainty into a weapon.",
        "A sea of condensed qi presses against the soul and tests the purity of every breath.",
        "Echoes of fallen armies reenact ancient wars, and the ground remembers every betrayal.",
        "The mountain measures insight rather than brute force; each step reveals a harsher law of the Dao.",
        "Heavenly fire tempers body, spirit and intent beneath a sky split by tribulation.",
        "The abyss corrupts familiar rules and rewards only those who keep their will intact.",
        "Space folds into impossible routes where gravity, direction and time lose their promises.",
        "The summit rejects all incomplete paths; only a truly integrated cultivator may approach the final law."
    )
    private val guardianTitles = listOf(
        "Iron Bastion", "Soul Lantern", "Prism Warden", "Apex Predator",
        "Mirror Sovereign", "Dao Arbiter", "Abyss Stalker", "Gate Sentinel",
        "Ascension Herald"
    )
    private val phaseNames = listOf("Trial of Arrival", "Core Trial", "Guardian Trial", "Divine Trial")

    fun phaseName(index: Int): String = phaseNames.getOrElse(index) { "Unknown Trial Phase" }

    fun phasesForFloor(floorNumber: Int, hasDivinePatron: Boolean): Int =
        if (floorNumber in 9..99 && floorNumber % 9 == 0 && hasDivinePatron) PHASES_PER_FLOOR + 1 else PHASES_PER_FLOOR

    fun phasePressure(index: Int): Float = when (index.coerceIn(0, PHASES_PER_FLOOR)) {
        0 -> 0.88f
        1 -> 1f
        2 -> 1.18f
        else -> 1.38f
    }

    fun phaseDescription(index: Int): String = when (index.coerceIn(0, PHASES_PER_FLOOR)) {
        0 -> "Cross the shifting approach, endure environmental hazards and reach the sealed arena"
        1 -> "Stabilize your inner core against the floor's unique elemental, spiritual or dao pressure"
        2 -> "Face the floor guardian in a direct battle; victory opens the next floor"
        else -> "Endure a living god's personal test of worth. Victory earns that deity's permanent blessing"
    }

    /** Different phases deliberately reward different creature builds rather than one generic power score. */
    fun phaseAptitude(creature: Creature, phase: Int): Float {
        val soldier = creature.skill.getOrElse(Job.SOLDIER) { 0f }
        val scholar = creature.skill.getOrElse(Job.SCHOLAR) { 0f }
        val mage = creature.skill.getOrElse(Job.MAGE) { 0f }
        return when (phase.coerceIn(0, PHASES_PER_FLOOR - 1)) {
            0 -> creature.maxHp * 0.10f + creature.sp.speed * 2.2f +
                if (creature.armor == 0) 0f else Items.defense(creature.armor) * 0.9f
            1 -> creature.realm * 4f + creature.stage * 2.2f + creature.talent * 8f +
                creature.qi * 0.06f + creature.mana * 0.035f + scholar * 0.06f
            else -> creature.sp.dmg * 1.3f + soldier * 0.15f + mage * 0.08f +
                if (creature.weapon == 0) 0f else Items.damage(creature.weapon) * 1.2f
        }
    }
    private val floors = List(99) { index ->
        val number = index + 1
        val arc = index / 9
        val local = index % 9
        TowerFloor(
            number = number,
            arc = arc,
            arcName = arcNames[arc],
            title = arcNames[arc] + " — " + trialNames[local],
            description = arcLore[arc] + " " + trialDescriptions[local],
            guardianName = guardianTitles[local] + " of " + arcNames[arc],
            kind = kinds[local],
            element = (arc + local) % 9,
            threat = 12f + number.toFloat().pow(1.30f) * 0.78f
        )
    }

    private fun state(world: World): TowerState = synchronized(states) {
        states.getOrPut(world) { TowerState() }
    }

    fun allFloors(): List<TowerFloor> = floors
    fun floor(number: Int): TowerFloor? = floors.getOrNull(number - 1)
    fun towers(world: World): List<TrialTower> = state(world).towers.toList()
    fun runs(world: World): List<TowerRun> = state(world).runs.toList()
    fun records(world: World): List<TowerRecord> = state(world).records.toList()

    fun activeRunCount(world: World, towerId: Int): Int =
        state(world).runs.count { it.towerId == towerId }

    fun activeCreatureIds(world: World): Set<Int> = synchronized(states) {
        states[world]?.activeCreatureIds?.toSet() ?: emptySet()
    }

    fun isChallenging(world: World, creatureId: Int): Boolean =
        activeCreatureIds(world).contains(creatureId)

    fun plant(world: World, x: Float, y: Float): Boolean {
        val halfWidth = WORLD_FOOTPRINT_WIDTH * 0.5f
        if (x < 8f || y < WORLD_FOOTPRINT_HEIGHT + 1f ||
            x >= world.w - 8f || y >= world.h - 8f) return false
        // Snap the entrance to its containing tile, then reserve exactly the
        // declared number of whole tiles. Half-open ranges avoid accidental +1 rows.
        val anchorX = kotlin.math.floor(x).toInt()
        val anchorY = kotlin.math.floor(y).toInt()
        val left = anchorX - WORLD_FOOTPRINT_WIDTH.toInt() / 2
        val rightExclusive = left + WORLD_FOOTPRINT_WIDTH.toInt()
        val top = anchorY - WORLD_FOOTPRINT_HEIGHT.toInt() + 1
        val bottomExclusive = anchorY + 1
        // Validate every occupied tile, not just the entrance tile.
        for (tileY in top until bottomExclusive) for (tileX in left until rightExclusive) {
            if (!world.inBounds(tileX, tileY)) return false
            val ground = world.tileAt(tileX, tileY)
            if (Tile.isWater(ground) || ground == Tile.LAVA) return false
        }
        val s = state(world)
        if (s.towers.size >= MAX_TOWERS) return false
        val overlap2 = OVERLAP_RADIUS * OVERLAP_RADIUS
        if (s.towers.any {
                val dx = it.x - x
                val dy = it.y - y
                dx * dx + dy * dy < overlap2
            }) return false

        val id = s.nextTowerId++
        val seed = world.seed xor (world.time.toLong() shl 16) xor (id.toLong() * -7046029254386353131L)
        val tower = TrialTower(id, x, y, seed, world.time)
        s.towers.add(tower)
        world.fxs().add(Fx(Fx.QUAKE, x, y, 2.0f, 10f, 0xFF7DDCFF.toInt()))
        world.fxs().add(Fx(Fx.RING, x, y, 1.4f, 16f, 0xFFB8F2FF.toInt()))
        world.log("The Tower of 99 Trials erupts from the earth")
        world.sound("boom")
        return true
    }

    /** Hit-test the visible building footprint, not a huge circle around its entrance. */
    fun nearest(world: World, x: Float, y: Float, radius: Float): TrialTower? {
        val r2 = radius.coerceAtLeast(0f).let { it * it }
        var best: TrialTower? = null
        var bestDistance = r2
        val halfWidth = WORLD_FOOTPRINT_WIDTH * 0.5f
        for (tower in state(world).towers) {
            val left = tower.x - halfWidth
            val right = tower.x + halfWidth
            val top = tower.y - WORLD_FOOTPRINT_HEIGHT
            val dx = when {
                x < left -> left - x
                x > right -> x - right
                else -> 0f
            }
            val dy = when {
                y < top -> top - y
                y > tower.y -> y - tower.y
                else -> 0f
            }
            val distanceSquared = dx * dx + dy * dy
            if (distanceSquared <= bestDistance) {
                bestDistance = distanceSquared
                best = tower
            }
        }
        return best
    }

    fun challengePower(creature: Creature, floor: TowerFloor): Float {
        val soldier = creature.skill.getOrElse(Job.SOLDIER) { 0f }
        val scholar = creature.skill.getOrElse(Job.SCHOLAR) { 0f }
        val mage = creature.skill.getOrElse(Job.MAGE) { 0f }
        val gear = if (creature.weapon == 0) 0f else Items.damage(creature.weapon) * 1.4f
        val base = creature.maxHp * 0.20f + creature.sp.dmg * 2.4f +
            creature.realm * 10f + creature.stage * 1.8f + creature.talent * 12f +
            creature.towerPower * 5f + soldier * 0.08f + mage * 0.10f + gear
        val affinity = if (creature.element == floor.element) creature.maxHp * 0.12f else 0f
        val specialty = when (floor.kind) {
            TowerTrialKind.BODY -> creature.maxHp * 0.10f
            TowerTrialKind.SPIRIT -> creature.talent * 10f + creature.realm * 2f
            TowerTrialKind.ELEMENTAL -> affinity
            TowerTrialKind.BEAST -> creature.sp.dmg * 2f
            TowerTrialKind.ILLUSION -> scholar * 0.12f + creature.talent * 4f
            TowerTrialKind.DAO -> creature.realm * 7f + creature.stage * 1.5f + creature.qi * 0.03f
            TowerTrialKind.SURVIVAL -> creature.maxHp * 0.08f
            TowerTrialKind.GUARDIAN -> if (creature.armor == 0) 0f else Items.defense(creature.armor) * 1.4f
            TowerTrialKind.ASCENSION -> creature.realm * 8f + creature.talent * 12f + creature.towerPower * 2f
        }
        return max(1f, base + specialty)
    }

    /** Pure, reproducible trial roll; unrelated world RNG calls cannot change this result. */
    fun resolveTrial(creature: Creature, floor: TowerFloor, seed: Long, attempt: Int, phase: Int = 0, divinePatron: DivineBeing? = null): TowerTrialOutcome {
        val phaseIndex = phase.coerceIn(0, PHASES_PER_FLOOR)
        val mixedSeed = seed xor (creature.id.toLong() * -7046029254386353131L) xor
            (floor.number.toLong() * -4658895280553007687L) xor
            (phaseIndex.toLong() * -7723592293110705685L) xor attempt.toLong()
        val rng = Random(mixedSeed)
        val phasePower = if (phaseIndex == PHASES_PER_FLOOR && divinePatron != null) GodSystems.trialAptitude(creature, divinePatron) else phaseAptitude(creature, phaseIndex)
        val margin = (challengePower(creature, floor) + phasePower) *
            (0.92f + rng.nextFloat() * 0.16f) / (floor.threat * phasePressure(phaseIndex))
        val success = margin >= 1f
        val damage = (0.14f + (1f - min(1f, margin)) * 0.44f).coerceIn(0.14f, 0.62f)
        val reward = (0.10f + floor.number * 0.0015f +
            if (floor.number % 9 == 0) 0.22f else 0f).coerceAtMost(0.8f)
        return TowerTrialOutcome(success, damage, reward, margin)
    }

    fun grantVictory(creature: Creature, floor: TowerFloor, world: World? = null, divinePatron: DivineBeing? = null) {
        val reward = (0.10f + floor.number * 0.0015f +
            if (floor.number % 9 == 0) 0.22f else 0f).coerceAtMost(0.8f)
        creature.towerPower = (creature.towerPower + reward).coerceIn(0f, MAX_TOWER_POWER)
        creature.towerWins++
        creature.towerBestFloor = max(creature.towerBestFloor, floor.number)
        if (floor.number % 9 == 0) {
            creature.talent = (creature.talent + 0.015f).coerceAtMost(1f)
            creature.qi = min(creature.maxHp * 1.5f, creature.qi + creature.maxHp * 0.08f)
        }
        creature.hp = min(creature.maxHp, creature.hp + creature.maxHp * 0.12f)
        if (world != null && divinePatron != null) {
            if (floor.number % 9 == 0) GodSystems.grantTowerBlessing(world, creature, divinePatron, floor)
            DivineInheritanceSystems.recordTowerVictory(world, creature, floor, divinePatron)
        }
    }

    fun tick(world: World, dt: Float) {
        if (dt <= 0f) return
        val s = state(world)
        for (tower in s.towers) {
            val previous = tower.riseProgress
            tower.riseProgress = (tower.riseProgress + dt / RISE_DURATION_SECONDS).coerceAtMost(1f)
            val previousMilestone = (previous * 4f).toInt()
            val nextMilestone = (tower.riseProgress * 4f).toInt()
            if (nextMilestone > previousMilestone) {
                for (milestone in (previousMilestone + 1)..nextMilestone) {
                    val radius = 7f + milestone * 5f
                    world.fxs().add(Fx(Fx.RING, tower.x, tower.y, 1.15f, radius, 0xFF8CEBFF.toInt()))
                    if (milestone == 2 || milestone == 4) {
                        world.fxs().add(Fx(Fx.QUAKE, tower.x, tower.y, 0.65f, 3f + milestone, 0xFFB8F2FF.toInt()))
                    }
                    if (milestone == 4) {
                        world.sound("bless")
                        world.log("The summit crown of the Tower of 99 Trials pierces the clouds")
                    }
                }
            }
        }

        if (s.towers.isEmpty()) return
        val byId: Map<Int, Creature> = if (s.runs.isEmpty()) emptyMap() else world.creatures.associateBy { it.id }
        var index = 0
        while (index < s.runs.size) {
            val run = s.runs[index]
            val tower = s.towers.firstOrNull { it.id == run.towerId }
            val creature = byId[run.creatureId]
            if (tower == null || creature == null || !creature.alive) {
                finishRun(world, s, tower, run, creature, ascended = false, died = creature?.alive == false)
                continue
            }
            run.elapsed += dt.coerceAtMost(FLOOR_DURATION_SECONDS)
            if (run.elapsed >= FLOOR_DURATION_SECONDS) {
                run.elapsed -= FLOOR_DURATION_SECONDS
                val challenge = floor(run.floor)
                if (challenge == null) {
                    finishRun(world, s, tower, run, creature, ascended = false, died = false)
                    continue
                }
                if (run.floor % 9 == 0 && run.divinePatronId <= 0) {
                    val assigned = GodSystems.trialPatron(world, run.floor)
                    run.divinePatronId = assigned?.id ?: -1
                    if (assigned != null) world.log(assigned.name + " has summoned a divine trial on floor " + run.floor)
                }
                val patron = if (run.divinePatronId > 0)
                    GodSystems.beings(world).firstOrNull { it.id == run.divinePatronId && it.alive } else null
                if (run.divinePatronId > 0 && patron == null) {
                    run.divinePatronId = -1
                    if (run.phase >= PHASES_PER_FLOOR) run.phase = PHASES_PER_FLOOR - 1
                }
                val phaseCount = phasesForFloor(run.floor, patron != null)
                val outcome = resolveTrial(creature, challenge, run.seed, run.attempt, run.phase, patron)
                if (outcome.success) {
                    run.phase++
                    run.attempt = 1
                    if (run.phase >= phaseCount) {
                        run.phase = 0
                        grantVictory(creature, challenge, world, patron)
                        tower.floorsCleared++
                        if (run.floor % 9 == 0) world.log(creature.name.ifBlank { creature.sp.name } + " conquered " + challenge.arcName)
                        if (run.floor >= 99) {
                            tower.ascensions++
                            world.log(creature.name.ifBlank { creature.sp.name } + " ascended the 99 floors of the tower")
                            finishRun(world, s, tower, run, creature, ascended = true, died = false)
                            continue
                        }
                        run.floor++
                        run.divinePatronId = -1
                    }
                } else {
                    world.damage(creature, creature.maxHp * outcome.damageFraction * run.attempt, null)
                    if (!creature.alive || run.attempt >= MAX_ATTEMPTS) {
                        if (creature.alive) {
                            world.damage(creature, creature.maxHp * 5f, null)
                            if (creature.alive) world.kill(creature)
                        }
                        tower.deaths++
                        world.log(creature.name.ifBlank { creature.sp.name } + " fell in the Tower of 99 Trials at floor " + run.floor)
                        finishRun(world, s, tower, run, creature, ascended = false, died = true)
                        continue
                    }
                    run.attempt++
                }
            }
            index++
        }

        s.scanClock += dt
        if (s.scanClock >= 1f) {
            s.scanClock = 0f
            for (tower in s.towers) {
                val active = s.runs.count { it.towerId == tower.id }
                val capacity = MAX_ACTIVE_PER_TOWER - active
                if (capacity <= 0) continue
                val candidates = world.creatures.asSequence()
                    .filter { it.alive && !it.inside && it.id !in s.activeCreatureIds && it.towerBestFloor < 99 }
                    .filter {
                        val dx = it.x - tower.x
                        val dy = it.y - tower.y
                        dx * dx + dy * dy <= GATE_RADIUS * GATE_RADIUS
                    }
                    .sortedBy { it.id }
                    .take(capacity)
                    .toList()
                for (creature in candidates) {
                    s.runs.add(TowerRun(tower.id, creature.id, tower.seed xor creature.id.toLong()))
                    s.activeCreatureIds.add(creature.id)
                    world.log(creature.name.ifBlank { creature.sp.name } + " entered the Tower of 99 Trials")
                }
            }
        }
    }

    private fun finishRun(
        world: World,
        state: TowerState,
        tower: TrialTower?,
        run: TowerRun,
        creature: Creature?,
        ascended: Boolean,
        died: Boolean
    ) {
        state.runs.remove(run)
        state.activeCreatureIds.remove(run.creatureId)
        if (creature != null && creature.alive && tower != null) {
            creature.hasTarget = false
            creature.chase = null
            creature.x = (tower.x + 1.5f).coerceIn(1f, world.w - 2f)
            creature.y = (tower.y + GATE_RADIUS + 1f).coerceIn(1f, world.h - 2f)
            creature.hp = min(creature.maxHp, creature.hp + creature.maxHp * 0.2f)
        }
        val name = creature?.name?.ifBlank { creature.sp.name } ?: "Unknown challenger"
        val species = creature?.sp?.name ?: "Unknown"
        state.records.add(0, TowerRecord(name, species, run.floor, ascended, died, world.year))
        while (state.records.size > 100) state.records.removeAt(state.records.lastIndex)
    }

    fun summary(world: World): String {
        val s = state(world)
        if (s.towers.isEmpty()) return "No Tower of 99 Trials has been planted in this world yet. Select the tower power in Godly Worldcraft and tap valid land."
        return buildString {
            appendLine("Tower of 99 Trials")
            appendLine("Structures: " + s.towers.size + " / " + MAX_TOWERS)
            for (tower in s.towers) {
                appendLine()
                appendLine("Tower #" + tower.id + " at " + tower.x.toInt() + ", " + tower.y.toInt())
                appendLine("Emergence: " + (tower.riseProgress * 100f).toInt() + "%")
                appendLine("Floors cleared: " + tower.floorsCleared + " / 99")
                val active = s.runs.filter { it.towerId == tower.id }
                appendLine("Active challengers: " + active.size + " / " + MAX_ACTIVE_PER_TOWER)
                for (run in active) {
                    val creature = world.creatures.firstOrNull { it.id == run.creatureId }
                    appendLine("  " + (creature?.name?.ifBlank { creature.sp.name } ?: "Unknown") +
                        " — floor " + run.floor + ", " + phaseName(run.phase) +
                        ", attempt " + run.attempt + " (" +
                        (run.elapsed / FLOOR_DURATION_SECONDS * 100f).toInt() + "%)")
                }
                appendLine("Deaths: " + tower.deaths + " • Ascensions: " + tower.ascensions)
            }
            if (s.records.isNotEmpty()) {
                appendLine()
                appendLine("Recent tower chronicle")
                for (record in s.records.take(12)) {
                    val outcome = when { record.ascended -> "ascended"; record.died -> "fell"; else -> "withdrew" }
                    appendLine(record.creatureName + " (" + record.speciesName + ") " + outcome + " at floor " + record.floor + " — year " + record.year)
                }
            }
        }
    }

    fun describe(world: World, tower: TrialTower): String {
        val s = state(world)
        val active = s.runs.filter { it.towerId == tower.id }
        return buildString {
            appendLine("The Tower of 99 Trials")
            appendLine("Eleven arcs • nine trials each • 99 floors • 99 named guardians")
            appendLine("Emergence: " + (tower.riseProgress * 100f).toInt() + "%")
            appendLine("Floors conquered by all challengers: " + tower.floorsCleared)
            appendLine("Divine arc trials: every ninth floor, sponsored by a living god")
            appendLine("Active challengers: " + active.size + " / " + MAX_ACTIVE_PER_TOWER)
            for (run in active) {
                val creature = world.creatures.firstOrNull { it.id == run.creatureId }
                val floor = floor(run.floor)
                appendLine((creature?.name?.ifBlank { creature.sp.name } ?: "Unknown") + " — floor " + run.floor + ", " + phaseName(run.phase) + " (attempt " + run.attempt + "): " + (floor?.title ?: "Unknown trial"))
                val patron = if (run.divinePatronId > 0) GodSystems.beings(world).firstOrNull { it.id == run.divinePatronId && it.alive }
                    else if (run.floor % 9 == 0) GodSystems.trialPatron(world, run.floor) else null
                if (patron != null) appendLine("    Divine patron: " + patron.name + " — " + patron.domain)
                if (floor != null) {
                    appendLine("    Guardian: " + floor.guardianName)
                    appendLine("    " + phaseDescription(run.phase) + ". " + floor.description)
                    if (patron != null) appendLine("    Divine test: " + patron.name + " judges the challenger's " + patron.domain + " mastery")
                }
            }
            appendLine("Deaths: " + tower.deaths + " • Ascensions: " + tower.ascensions)
            appendLine()
            appendLine("Each challenger receives up to three attempts per phase. Every ninth floor may add a fourth Divine Trial led by a living god; victory grants a permanent, non-stackable divine skill blessing. Exhausting attempts can mean death.")
        }
    }

    fun save(dir: File, slot: String, world: World) {
        require(slot.matches(Regex("[A-Za-z0-9_-]{1,40}"))) { "Invalid save slot name" }
        if (!dir.exists() && !dir.mkdirs()) throw java.io.IOException("Could not create save directory")
        val s = state(world)
        val tmp = File(dir, "$slot.tower.tmp")
        val dst = File(dir, "$slot.tower")
        try {
            ObjectOutputStream(tmp.outputStream().buffered()).use { it.writeObject(s) }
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

    fun load(dir: File, slot: String, world: World) {
        require(slot.matches(Regex("[A-Za-z0-9_-]{1,40}"))) { "Invalid save slot name" }
        val file = File(dir, "$slot.tower")
        val loaded = if (file.exists()) {
            try {
                ObjectInputStream(file.inputStream().buffered()).use { it.readObject() as TowerState }
            } catch (_: Exception) {
                TowerState()
            }
        } else TowerState()
        if (loaded.version != STATE_VERSION) {
            synchronized(states) { states[world] = TowerState() }
            return
        }
        loaded.activeCreatureIds.clear()
        val liveIds = world.creatures.filter { it.alive }.map { it.id }.toHashSet()
        loaded.runs.removeAll { run ->
            val missing = run.creatureId !in liveIds || loaded.towers.none { it.id == run.towerId }
            if (missing) loaded.activeCreatureIds.remove(run.creatureId)
            missing
        }
        for (run in loaded.runs) loaded.activeCreatureIds.add(run.creatureId)
        synchronized(states) { states[world] = loaded }
    }
}
