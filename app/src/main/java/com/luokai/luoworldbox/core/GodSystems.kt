package com.luokai.luoworldbox.core

import java.io.Serializable
import kotlin.math.max
import kotlin.math.min
import com.luokai.luoworldbox.core.civ.SkillTracks

enum class DivineTier { GOD, DEMIGOD, NEAR_DEMIGOD }

data class GodArchetype(
    val id: String, val name: String, val domain: String,
    val color: Int, val signaturePower: String, val temperament: String, val rank: Int = 3
)

class DivineBeing(
    val id: Int, var archetypeId: String, var name: String, var domain: String,
    var tier: DivineTier, var x: Float, var y: Float,
    var linkedCreatureId: Int = -1
) : Serializable {
    var hp = 1000f
    var energy = 100f
    var influence = 10f
    var worship = 0f
    var followers = 0
    var age = 0f
    var cooldown = 0f
    var duelCooldown = 0f
    var alive = true
    var color = 0xFFFFD27A.toInt()
    var temperament = "watchful"
    var divineRank = 1
    var parentGodId = -1
}

object GodSystems {
    val PANTHEON = listOf(
        GodArchetype("odin", "Odin", "Wisdom, runes and fate", 0xFFB9C7E8.toInt(), "arcane_convergence", "strategic",5),
        GodArchetype("thor", "Thor", "Thunder, storms and guardianship", 0xFFFFD166.toInt(), "storm_crown", "bold",4),
        GodArchetype("freya", "Freyja", "Love, life and battle", 0xFFFF91C8.toInt(), "verdant_bloom", "fierce",4),
        GodArchetype("tyr", "Tyr", "Oaths, justice and courage", 0xFFE8E8F0.toInt(), "divine_aegis", "honorable",4),
        GodArchetype("loki", "Loki", "Change, cunning and mischief", 0xFFB68AFF.toInt(), "time_weave", "unpredictable",4),
        GodArchetype("athena", "Athena", "Strategy, craft and knowledge", 0xFF9ED7E8.toInt(), "soul_awakening", "measured",4),
        GodArchetype("ra", "Ra", "Sun, renewal and kingship", 0xFFFFB347.toInt(), "celestial_blessing", "regal",5),
        GodArchetype("amaterasu", "Amaterasu", "Sunlight, harmony and harvest", 0xFFFFE6A0.toInt(), "genesis", "benevolent",5),
        GodArchetype("poseidon", "Poseidon", "Seas and earthquakes", 0xFF6EB9F0.toInt(), "tide_surge", "proud",5),
        GodArchetype("hades", "Hades", "Underworld, wealth and passage", 0xFF9A83B8.toInt(), "abyssal_rift", "solemn",5),
        GodArchetype("anansi", "Anansi", "Stories, secrets and cleverness", 0xFFE8A66A.toInt(), "time_weave", "playful",3),
        GodArchetype("aetherion", "Aetherion", "Stars, dimensions and creation", 0xFF8CEBFF.toInt(), "starfall", "curious",6)
    )
    private val archetypes = PANTHEON.associateBy { it.id }
    private val rivalries = setOf("loki|odin", "loki|thor", "hades|poseidon")
    private val alliances = setOf("odin|thor", "freyja|tyr", "amaterasu|ra", "athena|anansi")
    private val towerArcPatrons = listOf("odin", "thor", "freya", "loki", "poseidon", "tyr", "athena", "ra", "hades", "amaterasu", "aetherion")

    fun beings(world: World): ArrayList<DivineBeing> {
        if (world.divineEntities == null) world.divineEntities = ArrayList()
        return world.divineEntities!!
    }

    private fun nextId(world: World): Int {
        if (world.nextDivineId < 1) world.nextDivineId = 1
        return world.nextDivineId++
    }

    /** A migrating creature cannot remain a dangling world-local divine link. */
    fun onCreatureMigrated(world: World, creatureId: Int) {
        for (being in beings(world)) {
            if (being.linkedCreatureId == creatureId) being.linkedCreatureId = -1
        }
    }

    fun summon(world: World, key: String, x: Float, y: Float): DivineBeing? {
        val a = archetypes[key] ?: return null
        if (beings(world).count { it.alive && it.tier == DivineTier.GOD } >= 48) return null
        val god = DivineBeing(nextId(world), a.id, a.name, a.domain, DivineTier.GOD,
            x.coerceIn(1f, world.w - 2f), y.coerceIn(1f, world.h - 2f))
        god.divineRank = a.rank
        god.hp = 900f + a.rank * 450f
        god.influence = 10f + a.rank * 12f
        god.color = a.color
        god.temperament = a.temperament
        beings(world).add(god)
        world.fxs().add(Fx(Fx.RING, god.x, god.y, 1.5f, 9f, god.color))
        world.log("${a.name}, god of ${a.domain}, has entered the world")
        world.sound("bless")
        return god
    }

    fun awakenPantheon(world: World, x: Float, y: Float): Int {
        var count = 0
        val chosen = PANTHEON.take(8)
        chosen.forEachIndexed { i, a ->
            val angle = i * (Math.PI.toFloat() * 2f / chosen.size)
            val radius = 4f + i % 3
            if (summon(world, a.id, x + kotlin.math.cos(angle) * radius,
                    y + kotlin.math.sin(angle) * radius) != null) count++
        }
        world.log("The first divine pantheon has awakened: $count gods now walk the world")
        return count
    }

    fun ascendNearby(world: World, x: Float, y: Float, radius: Int, tier: DivineTier): Int {
        val candidates = world.creatures.filter { c ->
            if (!c.alive || c.inside || c.sp.kind != Kind.SAPIENT || (c.realm < 1 && c.talent < 0.2f && c.towerPower < 2f && c.kills < 15)) false
            else { val dx = c.x - x; val dy = c.y - y; dx * dx + dy * dy <= (radius + 2f) * (radius + 2f) }
        }.sortedByDescending { it.realm * 10f + it.talent * 8f + it.towerPower }
        var changed = 0
        val limit = if (tier == DivineTier.NEAR_DEMIGOD) 5 else if (tier == DivineTier.GOD) 1 else 2
        for (c in candidates) {
            val old = beings(world).firstOrNull { it.alive && it.linkedCreatureId == c.id }
            if (tier == DivineTier.GOD && old == null) continue
            if (old != null) {
                if (tier == DivineTier.GOD && old.tier == DivineTier.DEMIGOD &&
                    c.realm >= 6 && c.talent >= 0.75f && c.towerWins >= 5) {
                    val aspect = mortalAspect(c.element)
                    old.tier = DivineTier.GOD
                    old.archetypeId = aspect
                    old.domain = "Mortal god of " + (archetypes[aspect]?.domain ?: "ascension")
                    old.divineRank = max(old.divineRank, 3)
                    old.hp = max(old.hp, 1300f)
                    old.color = 0xFFFFD27A.toInt()
                    old.influence += 100f
                    changed++
                    world.log("${c.name} achieved apotheosis and became a god")
                }
                if (tier == DivineTier.DEMIGOD && old.tier == DivineTier.NEAR_DEMIGOD &&
                    (c.realm >= 2 || c.talent >= 0.4f || c.towerPower >= 3f)) {
                    old.tier = DivineTier.DEMIGOD
                    old.hp = max(old.hp, 420f)
                    old.divineRank = max(old.divineRank, 2)
                    old.influence += 35f
                    c.realm = max(c.realm, 3)
                    changed++
                    world.log("${c.name} has crossed the threshold and become a demigod")
                }
                continue
            }
            val actualTier = when (tier) {
                DivineTier.GOD -> if (c.realm >= 6 && c.talent >= 0.75f && c.towerWins >= 5) DivineTier.GOD else DivineTier.DEMIGOD
                DivineTier.DEMIGOD -> if (c.realm >= 2 || c.talent >= 0.4f || c.towerPower >= 3f) DivineTier.DEMIGOD else DivineTier.NEAR_DEMIGOD
                else -> tier
            }
            val being = DivineBeing(nextId(world), "mortal_ascendant",
                c.name.ifBlank { "The Awakened" }, "Mortal-born divinity", actualTier, c.x, c.y, c.id)
            if (actualTier == DivineTier.GOD) {
                val aspect = mortalAspect(c.element)
                being.archetypeId = aspect
                being.domain = "Mortal god of " + (archetypes[aspect]?.domain ?: "ascension")
            }
            being.divineRank = when (actualTier) {
                DivineTier.GOD -> 3
                DivineTier.DEMIGOD -> 2
                else -> 1
            }
            being.hp = when (actualTier) {
                DivineTier.GOD -> 1300f
                DivineTier.DEMIGOD -> 500f
                else -> 180f
            }
            being.color = if (actualTier == DivineTier.NEAR_DEMIGOD) 0xFF9AD7FF.toInt() else 0xFFFFD27A.toInt()
            being.parentGodId = beings(world).firstOrNull { it.alive && it.tier == DivineTier.GOD && it.id == c.divinePatronId }?.id
                ?: beings(world).firstOrNull { it.alive && it.tier == DivineTier.GOD }?.id ?: -1
            beings(world).add(being)
            c.realm = max(c.realm, when (actualTier) {
                DivineTier.GOD -> 6
                DivineTier.DEMIGOD -> 3
                else -> 1
            })
            c.talent = max(c.talent, if (actualTier == DivineTier.GOD) 0.75f else 0.25f)
            changed++
            world.log("${c.name} has awakened as ${when (actualTier) { DivineTier.GOD -> "a god"; DivineTier.DEMIGOD -> "a demigod"; else -> "a near-demigod" }}")
            if (changed >= limit) break
        }
        if (changed == 0) world.log("No eligible mortal was found within the divine circle")
        return changed
    }

    /**
     * A chosen successor inherits their patron's archetype when that god dies.
     * The successor becomes a linked living god; villages that followed the fallen
     * patron transfer their faith rather than losing their lineage.
     */
    fun inheritDivinity(world: World, creature: Creature): Boolean {
        if (!creature.alive || !creature.divineSuccessor || creature.divineAscended ||
            creature.divinePatronId <= 0) return false
        val archetype = archetypes[creature.divinePatronArchetype] ?: return false
        if (beings(world).any { it.alive && it.linkedCreatureId == creature.id }) return false
        val fallenPatronId = creature.divinePatronId
        val inherited = DivineBeing(
            nextId(world), archetype.id,
            creature.name.ifBlank { archetype.name + "'s Heir" },
            "Inherited ${archetype.name} domain: ${archetype.domain}",
            DivineTier.GOD, creature.x, creature.y, creature.id
        )
        inherited.divineRank = max(3, archetype.rank - 1)
        inherited.hp = max(1300f, creature.maxHp * 5f)
        inherited.energy = 100f
        inherited.influence = 100f
        inherited.color = archetype.color
        inherited.temperament = "successor · ${archetype.temperament}"
        inherited.parentGodId = -1
        beings(world).add(inherited)
        creature.divinePatronId = inherited.id
        creature.divineAscended = true
        creature.realm = max(creature.realm, 6)
        creature.talent = max(creature.talent, 0.75f)
        for (village in world.villages) {
            if (village.patronDeityId == fallenPatronId) village.patronDeityId = inherited.id
        }
        world.fxs().add(Fx(Fx.RING, creature.x, creature.y, 2.2f, 10f, inherited.color))
        world.log("${inherited.name} inherited ${archetype.name}'s divine domain and ascended as a god")
        return true
    }

    fun trialPatron(world: World, floorNumber: Int): DivineBeing? {
        if (floorNumber !in 9..99 || floorNumber % 9 != 0) return null
        val living = beings(world).filter { it.alive && it.tier == DivineTier.GOD }
        if (living.isEmpty()) return null
        val arc = (floorNumber / 9 - 1).coerceIn(0, towerArcPatrons.lastIndex)
        return living.firstOrNull { it.archetypeId == towerArcPatrons[arc] } ?: living.sortedBy { it.id }[arc % living.size]
    }

    fun trialAptitude(creature: Creature, patron: DivineBeing): Float {
        val soldier = creature.skill.getOrElse(Job.SOLDIER) { 0f }
        val scholar = creature.skill.getOrElse(Job.SCHOLAR) { 0f }
        val mage = creature.skill.getOrElse(Job.MAGE) { 0f }
        val dao = creature.skill.getOrElse(SkillTracks.DAO_INSIGHT) { 0f }
        val arcane = creature.skill.getOrElse(SkillTracks.ARCANE_CONTROL) { 0f }
        val will = creature.skill.getOrElse(SkillTracks.TRIBULATION_WILL) { 0f }
        return when (patron.archetypeId) {
            "odin" -> dao * 0.20f + scholar * 0.12f + creature.realm * 2f
            "thor" -> soldier * 0.18f + will * 0.12f + creature.sp.dmg
            "freya" -> creature.talent * 14f + will * 0.12f + creature.mana * 0.04f
            "tyr" -> soldier * 0.12f + will * 0.20f + creature.realm * 1.5f
            "loki" -> arcane * 0.18f + dao * 0.10f + creature.talent * 8f
            "athena" -> scholar * 0.18f + arcane * 0.10f + creature.stage * 1.5f
            "ra" -> mage * 0.16f + creature.talent * 12f + creature.mana * 0.035f
            "amaterasu" -> creature.realm * 2f + dao * 0.12f + creature.talent * 10f
            "poseidon" -> creature.mana * 0.045f + mage * 0.12f + if (creature.element == 3) 12f else 0f
            "hades" -> creature.kills * 0.35f + dao * 0.14f + creature.realm * 1.5f
            "anansi" -> scholar * 0.14f + arcane * 0.12f + creature.talent * 8f
            else -> dao * 0.16f + arcane * 0.16f + creature.realm * 2.5f + creature.talent * 8f
        }
    }

    fun grantTowerBlessing(world: World, creature: Creature, patron: DivineBeing, floor: TowerFloor): Boolean {
        val index = PANTHEON.indexOfFirst { it.id == patron.archetypeId }
        if (index !in 0..62) return false
        val bit = 1L shl index
        if ((creature.divineBlessings and bit) != 0L) return false
        creature.divineBlessings = creature.divineBlessings or bit
        creature.divineFavor = (creature.divineFavor + 1f).coerceAtMost(99f)
        creature.hp = min(creature.maxHp, creature.hp + creature.maxHp * 0.45f)
        val element = when (patron.archetypeId) {
            "odin" -> 8; "thor" -> 4; "freya" -> 7; "tyr" -> 0; "loki" -> 6; "athena" -> 1
            "ra" -> 2; "amaterasu" -> 7; "poseidon" -> 3; "hades" -> 6; "anansi" -> 1; else -> 8
        }
        when (patron.archetypeId) {
            "odin" -> { creature.skill[SkillTracks.DAO_INSIGHT] = min(300f, creature.skill[SkillTracks.DAO_INSIGHT] + 14f); creature.skill[Job.SCHOLAR] = min(300f, creature.skill[Job.SCHOLAR] + 8f) }
            "thor" -> { creature.skill[Job.SOLDIER] = min(300f, creature.skill[Job.SOLDIER] + 16f); creature.skill[SkillTracks.TRIBULATION_WILL] = min(300f, creature.skill[SkillTracks.TRIBULATION_WILL] + 8f) }
            "freya" -> { creature.talent = (creature.talent + 0.025f).coerceAtMost(1f); creature.skill[SkillTracks.TRIBULATION_WILL] = min(300f, creature.skill[SkillTracks.TRIBULATION_WILL] + 10f); creature.mana = min(creature.maxMana, creature.mana + creature.maxMana * 0.35f) }
            "tyr" -> { creature.skill[Job.SOLDIER] = min(300f, creature.skill[Job.SOLDIER] + 8f); creature.skill[SkillTracks.TRIBULATION_WILL] = min(300f, creature.skill[SkillTracks.TRIBULATION_WILL] + 16f) }
            "loki" -> { creature.skill[SkillTracks.ARCANE_CONTROL] = min(300f, creature.skill[SkillTracks.ARCANE_CONTROL] + 16f); creature.skill[SkillTracks.DAO_INSIGHT] = min(300f, creature.skill[SkillTracks.DAO_INSIGHT] + 8f) }
            "athena" -> { creature.skill[Job.SCHOLAR] = min(300f, creature.skill[Job.SCHOLAR] + 16f); creature.skill[SkillTracks.ARCANE_CONTROL] = min(300f, creature.skill[SkillTracks.ARCANE_CONTROL] + 8f) }
            "ra" -> { creature.skill[Job.MAGE] = min(300f, creature.skill[Job.MAGE] + 16f); creature.talent = (creature.talent + 0.02f).coerceAtMost(1f) }
            "amaterasu" -> { creature.skill[Job.CULTIVATOR] = min(300f, creature.skill[Job.CULTIVATOR] + 12f); creature.skill[SkillTracks.DAO_INSIGHT] = min(300f, creature.skill[SkillTracks.DAO_INSIGHT] + 10f); creature.talent = (creature.talent + 0.02f).coerceAtMost(1f) }
            "poseidon" -> { creature.skill[Job.MAGE] = min(300f, creature.skill[Job.MAGE] + 10f); creature.skill[SkillTracks.TRIBULATION_WILL] = min(300f, creature.skill[SkillTracks.TRIBULATION_WILL] + 8f) }
            "hades" -> { creature.skill[SkillTracks.DAO_INSIGHT] = min(300f, creature.skill[SkillTracks.DAO_INSIGHT] + 12f); creature.skill[Job.SOLDIER] = min(300f, creature.skill[Job.SOLDIER] + 6f) }
            "anansi" -> { creature.skill[Job.SCHOLAR] = min(300f, creature.skill[Job.SCHOLAR] + 12f); creature.skill[SkillTracks.ARCANE_CONTROL] = min(300f, creature.skill[SkillTracks.ARCANE_CONTROL] + 10f) }
            else -> { creature.skill[SkillTracks.DAO_INSIGHT] = min(300f, creature.skill[SkillTracks.DAO_INSIGHT] + 12f); creature.skill[SkillTracks.ARCANE_CONTROL] = min(300f, creature.skill[SkillTracks.ARCANE_CONTROL] + 12f) }
        }
        if (creature.element < 0) creature.element = element
        val spell = com.luokai.luoworldbox.core.civ.Content.SPELLS.firstOrNull { it.element == element }
        if (spell != null) creature.spells = creature.spells or (1L shl spell.index)
        DivineInheritanceSystems.onTowerBlessing(world, creature, patron)
        world.fxs().add(Fx(Fx.RING, creature.x, creature.y, 1.2f, 4f, patron.color))
        world.log(creature.name + " earned " + patron.name + " divine blessing on floor " + floor.number)
        return true
    }

    fun council(world: World, x: Float, y: Float): Int {
        val gods = beings(world).filter { it.alive && it.tier == DivineTier.GOD }
        if (gods.size < 2) { world.log("A divine council requires at least two living gods"); return 0 }
        val radius = minOf(world.w, world.h) * 0.08f
        gods.forEachIndexed { i, god ->
            val angle = i * (Math.PI.toFloat() * 2f / gods.size)
            god.x = (x + kotlin.math.cos(angle) * radius).coerceIn(1f, world.w - 2f)
            god.y = (y + kotlin.math.sin(angle) * radius).coerceIn(1f, world.h - 2f)
            god.energy = min(100f, god.energy + 25f)
            god.influence = min(1000f, god.influence + 10f)
        }
        world.fxs().add(Fx(Fx.RING, x, y, 2f, radius, 0xFFB99BFF.toInt()))
        world.log("The gods have gathered in council")
        return gods.size
    }

    private fun mortalAspect(element: Int): String = when (element) {
        0 -> "tyr"
        1 -> "thor"
        2 -> "ra"
        3 -> "freya"
        4 -> "poseidon"
        5 -> "amaterasu"
        6 -> "hades"
        7 -> "athena"
        else -> "aetherion"
    }

    private fun rankTitle(rank: Int): String = when (rank) {
        1 -> "Awakened"
        2 -> "Demigod"
        3 -> "Lesser Deity"
        4 -> "God"
        5 -> "High God"
        else -> "Primordial"
    }

    fun summary(world: World): String {
        val list = beings(world)
        if (list.isEmpty()) return "No gods have awakened yet. Use Awaken Pantheon in Godly Worldcraft to call the first pantheon."
        return list.sortedWith(compareBy<DivineBeing> { it.tier.ordinal }.thenBy { it.name }).joinToString("\n\n") { b ->
            val tier = when (b.tier) {
                DivineTier.GOD -> "GOD"
                DivineTier.DEMIGOD -> "DEMIGOD"
                DivineTier.NEAR_DEMIGOD -> "NEAR-DEMIGOD"
            }
            val disciples = world.creatures.count { it.alive && it.divinePatronId == b.id }
            "$tier · ${b.name}\nDivine rank: ${b.divineRank} · ${rankTitle(b.divineRank)}\nDomain: ${b.domain}\nFollowers: ${b.followers} · Worship: ${b.worship.toInt()} · Influence: ${b.influence.toInt()}\nDisciples: $disciples\nTemperament: ${b.temperament}"
        }
    }

    fun tick(world: World, dt: Float) {
        val all = beings(world)
        if (all.isEmpty()) { DivineInheritanceSystems.tick(world, dt); return }
        for (b in all) {
            if (!b.alive) continue
            b.age += dt / YEAR_SEC
            b.energy = min(100f, b.energy + dt * (0.08f + b.worship * 0.0004f))
            b.cooldown = max(0f, b.cooldown - dt)
            b.duelCooldown = max(0f, b.duelCooldown - dt)
            if (b.linkedCreatureId >= 0) {
                val mortal = world.creatures.firstOrNull { it.id == b.linkedCreatureId && it.alive }
                if (mortal == null) { b.alive = false; continue }
                b.x = mortal.x; b.y = mortal.y
                b.hp = max(b.hp, mortal.maxHp * when (b.tier) { DivineTier.GOD -> 5f; DivineTier.DEMIGOD -> 3f; else -> 1.8f })
            } else if (world.rnd.nextFloat() < 0.18f) {
                b.x = (b.x + (world.rnd.nextFloat() - 0.5f) * 1.44f).coerceIn(1f, world.w - 2f)
                b.y = (b.y + (world.rnd.nextFloat() - 0.5f) * 1.44f).coerceIn(1f, world.h - 2f)
            }
            val radius = if (b.tier == DivineTier.GOD) 18f + b.divineRank * 1.4f else 9f + b.divineRank
            var nearby = 0
            for (c in world.creatures) if (c.alive && c.sp.kind == Kind.SAPIENT) {
                val dx = c.x - b.x; val dy = c.y - b.y
                if (dx * dx + dy * dy <= radius * radius) nearby++
            }
            for (village in world.villages) {
                val dx = village.cx - b.x
                val dy = village.cy - b.y
                if (dx * dx + dy * dy <= radius * radius) {
                    if (village.patronDeityId <= 0 && b.tier == DivineTier.GOD) village.patronDeityId = b.id
                    if (village.patronDeityId == b.id) {
                        nearby = max(nearby, village.pop)
                        village.faith = min(10000f, village.faith + dt * (0.02f + village.pop * 0.003f))
                    }
                }
            }
            b.followers = nearby
            b.worship = min(10000f, b.worship + nearby * dt * 0.002f)
            b.influence = min(1000f, b.influence + dt * (0.02f + nearby * 0.001f))
            if (b.cooldown <= 0f && b.energy >= 18f && nearby > 0 && world.rnd.nextFloat() < 0.35f) {
                val a = archetypes[b.archetypeId]
                if (a != null && b.tier == DivineTier.GOD) {
                    world.applyPower(a.signaturePower, b.x, b.y, 2 + b.divineRank / 2)
                    b.energy -= 18f
                    b.cooldown = max(25f, 80f - b.divineRank * 8f) + world.rnd.nextFloat() * 20f
                    world.log("${b.name} intervened for $nearby followers")
                } else if (b.tier != DivineTier.GOD) {
                    world.forEachNear(b.x, b.y, 4f) {
                        if (it.sp.kind == Kind.SAPIENT && it.hp < it.maxHp * 0.45f)
                            it.hp = min(it.maxHp, it.hp + it.maxHp * 0.12f)
                    }
                    b.energy -= 12f
                    b.cooldown = 28f
                }
            }
        }
        val gods = all.filter { it.alive && it.tier == DivineTier.GOD }
        for (i in 0 until gods.size) for (j in i + 1 until gods.size) {
            val a = gods[i]
            val b = gods[j]
            val dx = a.x - b.x
            val dy = a.y - b.y
            if (dx * dx + dy * dy > 144f) continue
            val pair = listOf(a.archetypeId, b.archetypeId).sorted().joinToString("|")
            if (pair in rivalries && a.duelCooldown <= 0f && b.duelCooldown <= 0f) {
                val strikeA = 18f + a.divineRank * 8f
                val strikeB = 18f + b.divineRank * 8f
                a.hp -= strikeB
                b.hp -= strikeA
                a.energy = max(0f, a.energy - 10f)
                b.energy = max(0f, b.energy - 10f)
                a.duelCooldown = 48f
                b.duelCooldown = 48f
                if (world.fxs().size < 80) world.fxs().add(Fx(Fx.BURST, (a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f, 1.1f, 7f, 0xFFB99BFF.toInt()))
                world.log("${a.name} and ${b.name} clashed in a divine rivalry")
                if (a.hp <= 0f) { a.alive = false; world.log("${a.name} fell in the divine conflict") }
                if (b.hp <= 0f) { b.alive = false; world.log("${b.name} fell in the divine conflict") }
            } else if (pair in alliances) {
                a.energy = min(100f, a.energy + 1.5f)
                b.energy = min(100f, b.energy + 1.5f)
                a.influence = min(1000f, a.influence + 0.5f)
                b.influence = min(1000f, b.influence + 0.5f)
            }
        }
        // Resolve successor inheritance before clearing orphaned village patrons. The
        // successor system needs the fallen patron ID to transfer the village's faith.
        all.removeAll { !it.alive }
        DivineInheritanceSystems.tick(world, dt)
        val livingIds = beings(world).filter { it.alive }.map { it.id }.toHashSet()
        for (village in world.villages) {
            if (village.patronDeityId > 0 && village.patronDeityId !in livingIds) village.patronDeityId = -1
        }
    }
}
