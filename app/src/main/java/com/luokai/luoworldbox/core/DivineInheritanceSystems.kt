package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.SkillTracks
import kotlin.math.min

/**
 * Persistent discipleship, god-specific techniques and succession eligibility.
 * Progress lives on Creature so it follows the mortal through the existing world save.
 */
object DivineInheritanceSystems {
    private const val DISCIPLE_RADIUS = 22f
    private const val MAX_DISCIPLINE = 1000f
    private val rankThresholds = floatArrayOf(10f, 35f, 80f)
    private val techniques = mapOf(
        "odin" to listOf("Rune Sight", "Fate Thread", "Allfather's Insight"),
        "thor" to listOf("Stormheart", "Thunder Step", "Mjolnir's Resolve"),
        "freya" to listOf("Lifeweave", "Valkyrie's Grace", "Vanir Ascendance"),
        "tyr" to listOf("Oathbound Guard", "Unbroken Verdict", "Law of Sacrifice"),
        "loki" to listOf("Veil Trick", "Mirror Form", "World's Deception"),
        "athena" to listOf("Battle Calculus", "Aegis Pattern", "Sovereign Strategy"),
        "ra" to listOf("Dawnfire", "Solar Renewal", "Crown of the Sun"),
        "amaterasu" to listOf("Radiant Harvest", "Harmonic Light", "Everlasting Dawn"),
        "poseidon" to listOf("Tidal Breath", "Earthshaker Pulse", "Leviathan's Domain"),
        "hades" to listOf("Soul Lantern", "Underworld Passage", "Kingdom Below"),
        "anansi" to listOf("Thread of Secrets", "Story Weaver", "Fate's Narrative"),
        "aetherion" to listOf("Star Map", "Folded Space", "Genesis Principle")
    )

    fun pledge(world: World, creature: Creature, patronId: Int): Boolean {
        if (!creature.alive || creature.inside || creature.sp.kind != Kind.SAPIENT) return false
        val patron = GodSystems.beings(world).firstOrNull {
            it.id == patronId && it.alive && it.tier == DivineTier.GOD
        } ?: return false
        val dx = creature.x - patron.x
        val dy = creature.y - patron.y
        if (dx * dx + dy * dy > DISCIPLE_RADIUS * DISCIPLE_RADIUS) return false
        if (creature.realm < 1 && creature.talent < 0.35f && creature.towerWins < 3 &&
            creature.divineBlessings == 0L) return false
        if (creature.divinePatronId > 0 && creature.divinePatronId != patronId) return false
        creature.divinePatronId = patron.id
        creature.divinePatronArchetype = patron.archetypeId
        creature.divineTrainingClock = 0f
        world.log(creature.name.ifBlank { creature.sp.name } + " entered the discipleship of " + patron.name)
        return true
    }

    fun onTowerBlessing(world: World, creature: Creature, patron: DivineBeing) {
        if (creature.divinePatronId <= 0) {
            creature.divinePatronId = patron.id
            creature.divinePatronArchetype = patron.archetypeId
        } else if (creature.divinePatronId == patron.id && creature.divinePatronArchetype.isBlank()) {
            creature.divinePatronArchetype = patron.archetypeId
        }
        if (creature.divinePatronId == patron.id) addDiscipline(world, creature, patron, 12f)
    }

    fun recordTowerVictory(world: World, creature: Creature, floor: TowerFloor, patron: DivineBeing) {
        if (!creature.alive || creature.divinePatronId != patron.id) return
        addDiscipline(world, creature, patron, 2f + floor.number * 0.18f)
    }

    fun tick(world: World, dt: Float) {
        if (dt <= 0f) return
        val patrons = GodSystems.beings(world).asSequence()
            .filter { it.alive && it.tier == DivineTier.GOD }
            .associateBy { it.id }
        val elapsed = dt.coerceAtMost(300f)
        for (creature in world.creatures) {
            if (!creature.alive || creature.divinePatronId <= 0) continue
            val patron = patrons[creature.divinePatronId]
            if (patron == null) {
                if (creature.divineSuccessor && !creature.divineAscended) {
                    GodSystems.inheritDivinity(world, creature)
                }
                continue
            }
            if (creature.divineSuccessor || creature.divineAscended) continue
            val dx = creature.x - patron.x
            val dy = creature.y - patron.y
            if (dx * dx + dy * dy > DISCIPLE_RADIUS * DISCIPLE_RADIUS) continue
            creature.divineTrainingClock += elapsed
            if (creature.divineTrainingClock < 1f) continue
            val trainingSeconds = creature.divineTrainingClock
            creature.divineTrainingClock = 0f
            val aptitude = GodSystems.trialAptitude(creature, patron).coerceIn(0f, 120f)
            val gain = trainingSeconds * (0.05f + aptitude * 0.001f)
            addDiscipline(world, creature, patron, gain)
        }
    }

    private fun addDiscipline(world: World, creature: Creature, patron: DivineBeing, amount: Float) {
        if (amount <= 0f || creature.divinePatronId != patron.id) return
        val before = creature.divineDisciplineRank
        creature.divineDiscipline = (creature.divineDiscipline + amount).coerceAtMost(MAX_DISCIPLINE)
        val newRank = rankThresholds.count { creature.divineDiscipline >= it }
        if (newRank <= before) return
        creature.divineDisciplineRank = newRank
        val pantheonIndex = GodSystems.PANTHEON.indexOfFirst { it.id == patron.archetypeId }
        if (pantheonIndex !in 0..20) return
        for (rank in (before + 1)..newRank) {
            val bitIndex = pantheonIndex * 3 + rank - 1
            val bit = 1L shl bitIndex
            if ((creature.divineTechniques and bit) != 0L) continue
            creature.divineTechniques = creature.divineTechniques or bit
            applyTechniqueMastery(creature, patron.archetypeId, rank)
            val name = techniques[patron.archetypeId]?.getOrNull(rank - 1) ?: "Divine Technique"
            world.log(creature.name.ifBlank { creature.sp.name } + " mastered " + name + " under " + patron.name)
            world.fxs().add(Fx(Fx.RING, creature.x, creature.y, 0.9f, 2.5f + rank, patron.color))
        }
    }

    private fun applyTechniqueMastery(creature: Creature, godId: String, rank: Int) {
        val (track, amount) = when (godId) {
            "odin" -> SkillTracks.DAO_INSIGHT to 4f
            "thor" -> Job.SOLDIER to 5f
            "freya" -> SkillTracks.TRIBULATION_WILL to 4f
            "tyr" -> SkillTracks.TRIBULATION_WILL to 5f
            "loki" -> SkillTracks.ARCANE_CONTROL to 5f
            "athena" -> Job.SCHOLAR to 5f
            "ra" -> Job.MAGE to 5f
            "amaterasu" -> Job.CULTIVATOR to 5f
            "poseidon" -> Job.MAGE to 4f
            "hades" -> SkillTracks.DAO_INSIGHT to 4f
            "anansi" -> Job.SCHOLAR to 4f
            else -> SkillTracks.ARCANE_CONTROL to 5f
        }
        if (track in creature.skill.indices) {
            creature.skill[track] = min(300f, creature.skill[track] + amount * rank)
        }
        if (rank == 3) creature.talent = (creature.talent + 0.01f).coerceAtMost(1f)
    }

    fun claimSuccessorship(world: World, creature: Creature): Boolean {
        if (!creature.alive || creature.divineSuccessor || creature.divineDisciplineRank < 3 ||
            creature.divineDiscipline < rankThresholds.last() || creature.realm < 6 ||
            creature.talent < 0.75f || creature.towerWins < 20 || creature.divineFavor < 3f) return false
        val patron = GodSystems.beings(world).firstOrNull {
            it.id == creature.divinePatronId && it.alive && it.tier == DivineTier.GOD
        } ?: return false
        val alreadyChosen = world.creatures.any {
            it.alive && it.id != creature.id && it.divinePatronId == patron.id && it.divineSuccessor
        }
        if (alreadyChosen) return false
        creature.divineSuccessor = true
        world.log(patron.name + " has named " + creature.name.ifBlank { creature.sp.name } + " a divine successor")
        world.fxs().add(Fx(Fx.RING, creature.x, creature.y, 1.6f, 6f, patron.color))
        return true
    }

    fun unlockedTechniqueNames(creature: Creature): List<String> {
        val pantheonIndex = GodSystems.PANTHEON.indexOfFirst { it.id == creature.divinePatronArchetype }
        if (pantheonIndex < 0) return emptyList()
        return (0..2).filter { rank ->
            val bit = 1L shl (pantheonIndex * 3 + rank)
            (creature.divineTechniques and bit) != 0L
        }.mapNotNull { techniques[creature.divinePatronArchetype]?.getOrNull(it) }
    }

    fun summary(world: World, creature: Creature): String {
        if (creature.divinePatronId <= 0) return "No divine patron. Earn a divine blessing or cultivate your foundation to seek discipleship."
        val patron = GodSystems.beings(world).firstOrNull { it.id == creature.divinePatronId }
        val name = patron?.name ?: "Fallen patron"
        return buildString {
            append(name).append(" discipleship · rank ").append(creature.divineDisciplineRank)
            append(" · mastery ").append(creature.divineDiscipline.toInt()).append("/")
                .append(MAX_DISCIPLINE.toInt())
            val unlocked = unlockedTechniqueNames(creature)
            if (unlocked.isNotEmpty()) append("\nTechniques: ").append(unlocked.joinToString())
            if (creature.divineSuccessor) append("\nChosen successor")
        }
    }
}
