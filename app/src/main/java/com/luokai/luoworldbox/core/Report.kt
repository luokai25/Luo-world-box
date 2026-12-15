package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.Content
import com.luokai.luoworldbox.core.civ.Items
import com.luokai.luoworldbox.core.civ.knowsSpell
import com.luokai.luoworldbox.core.civ.qiNeed
import com.luokai.luoworldbox.core.civ.SkillTracks
import com.luokai.luoworldbox.core.civ.DistrictSystems
import com.luokai.luoworldbox.core.civ.TechniqueSystems
import com.luokai.luoworldbox.core.civ.ElementalReactions
import com.luokai.luoworldbox.core.civ.KnowledgeSystems
import com.luokai.luoworldbox.core.civ.TribulationSystems
import com.luokai.luoworldbox.core.civ.ResearchField
import com.luokai.luoworldbox.core.civ.FX_SCI
import com.luokai.luoworldbox.core.civ.FX_QI
import com.luokai.luoworldbox.core.civ.FX_MANA
import com.luokai.luoworldbox.core.civ.FX_INSIGHT
import com.luokai.luoworldbox.core.civ.SettlementSystems

import kotlin.math.max

/** Text reports shown in the statistics window. */
object Report {
    fun stats(w: World): String {
        var sap = 0; var mobs = 0; var infected = 0
        for (c in w.creatures) {
            if (!c.alive) continue
            if (c.sp.kind == Kind.SAPIENT) sap++ else mobs++
            if (c.infected >= 0f) infected++
        }
        var veg = 0
        for (i in 0 until w.w * w.h) if (w.tiles[i].toInt() == Tile.FOREST) veg++
        var buildings = 0
        for (v in w.villages) buildings += v.houses.size
        val a = w.age
        return buildString {
            appendLine(a.name)
            appendLine(a.blurb)
            appendLine("Year ${w.year}, ${w.monthName} — ${w.moonsLeft} moons until the next age")
            val climate = WorldClimateSystems.sampleAt(w, w.w / 2, w.h / 2)
            appendLine("Climate  ${climate.season.displayName} · ${climate.weather.displayName}")
            appendLine()
            appendLine("Sapient population  $sap")
            appendLine("Mobs                $mobs")
            appendLine("Total deaths        ${w.totalDeaths}")
            appendLine("Infected            $infected")
            appendLine("Disease cases       ${EpidemicSystems.activeCaseCount(w)}")
            appendLine("Buildings           $buildings")
            appendLine("Vegetation          $veg")
            appendLine("Kingdoms            ${w.kingdoms.size}")
            appendLine("Villages            ${w.villages.size}")
        }
    }

    fun kingdoms(w: World): String {
        if (w.kingdoms.isEmpty()) return "No kingdoms yet.\nSpawn some humans, elves, orcs or dwarves and give them time."
        return buildString {
            for (k in w.kingdoms) {
                val sp = Sp.all[k.speciesId]
                appendLine("${k.name} (${sp.name}s)  — founded year ${k.founded}")
                appendLine("  King: ${k.kingName}")
                val settlements = w.villages.filter { it.kingdomId == k.id }
                val cities = settlements.count { SettlementSystems.isCity(SettlementSystems.tier(it.era, it.buildings.size)) }
                val highestEra = settlements.maxOfOrNull { it.era } ?: 0
                val populationLimit = SettlementSystems.kingdomPopulationLimit(settlements.size, cities, highestEra)
                appendLine("  Population ${k.pop} / $populationLimit, villages ${k.villages}, cities $cities")
                val enemies = w.kingdoms.filter { it.id != k.id && w.atWar(k.id, it.id) }
                appendLine("  At war with: " + if (enemies.isEmpty()) "nobody" else enemies.joinToString { it.name })
                for (v in settlements) {
                    val tier = SettlementSystems.tier(v.era, v.buildings.size)
                    val cap = SettlementSystems.villagePopulationLimit(v.capacity, tier.populationLimit)
                    appendLine("    • ${v.name}: ${v.pop}/$cap people · ${tier.name} · ${v.houses.size} homes")
                }
                appendLine()
            }
        }
    }

    fun pyramid(w: World): String {
        val male = IntArray(11)
        val female = IntArray(11)
        for (c in w.creatures) {
            if (!c.alive || c.sp.kind != Kind.SAPIENT) continue
            val b = (c.age / 10f).toInt().coerceIn(0, 10)
            if (c.male) male[b]++ else female[b]++
        }
        val top = max(1, (male.maxOrNull() ?: 1).coerceAtLeast(female.maxOrNull() ?: 1))
        return buildString {
            appendLine("Population pyramid (age)      male | female")
            for (b in 10 downTo 0) {
                val m = male[b] * 12 / top
                val f = female[b] * 12 / top
                appendLine(String.format("%3d+  %12s | %-12s  %d/%d", b * 10, "█".repeat(m), "█".repeat(f), male[b], female[b]))
            }
        }
    }

    private fun mood(w: World, c: Creature): Int {
        var m = 0.4f + 0.4f * c.hunger
        if (c.villageId >= 0) m += 0.2f
        if (c.kingdomId >= 0 && w.kingdoms.any { it.id != c.kingdomId && w.atWar(c.kingdomId, it.id) }) m -= 0.15f
        if (c.burning > 0f) m -= 0.3f
        return (m.coerceIn(0f, 1f) * 100).toInt()
    }

    fun interesting(w: World): String {
        val sap = w.creatures.filter { it.alive && it.sp.kind == Kind.SAPIENT }
        if (sap.isEmpty()) return "Nobody interesting lives here yet."
        return buildString {
            appendLine("Oldest")
            for (c in sap.sortedByDescending { it.age }.take(3)) appendLine("  ${c.name} (${c.sp.name}, age ${c.age.toInt()})")
            appendLine()
            appendLine("Happiest")
            for (c in sap.sortedByDescending { mood(w, it) }.take(3)) appendLine("  ${c.name} (${c.sp.name}, mood ${mood(w, c)})")
            appendLine()
            appendLine("Deadliest")
            for (c in sap.sortedByDescending { it.kills }.take(3)) appendLine("  ${c.name} (${c.sp.name}, kills ${c.kills})")
        }
    }

    fun full(w: World): String = stats(w) + "\n— Kingdoms —\n" + kingdoms(w) + "\n— Population —\n" + pyramid(w) + "\n— Interesting creatures —\n" + interesting(w)

    fun creature(w: World, c: Creature): String {
        val k = w.kingdomById(c.kingdomId)
        val v = w.villageById(c.villageId)
        return buildString {
            appendLine("${c.sp.emoji} ${if (c.name.isEmpty()) c.sp.name else c.name} (${c.sp.name}, ${if (c.male) "male" else "female"})")
            appendLine("Age ${c.age.toInt()} / ~${(c.sp.maxAge * c.lifeFactor).toInt()}${if (c.isAdult) "" else "  (child)"}")
            appendLine("Health ${c.hp.toInt()} / ${c.sp.hp.toInt()}")
            if (c.sp.kind == Kind.SAPIENT) appendLine("Health status: ${EpidemicSystems.healthStatus(w, c.id)}")
            appendLine("Hunger ${((1f - c.hunger) * 100).toInt()}%")
            if (c.sp.kind == Kind.SAPIENT) {
                appendLine("Kingdom ${k?.name ?: "none"}${if (k != null && k.kingId == c.id) "  (King)" else ""}")
                appendLine("Village ${v?.name ?: "none"}")
                appendLine("Mood ${mood(w, c)}   Kills ${c.kills}")
                if (c.isAdult) appendLine("Job: ${Job.NAMES[c.job.coerceIn(0, Job.NAMES.size - 1)]}")
                appendLine("Now: " + when {
                    c.inside && c.sleeping -> "sleeping at home"
                    c.inside -> "resting at home"
                    c.chase != null -> "fighting"
                    c.act == Act.WORK -> when (c.job) {
                        Job.WOOD -> "chopping a tree"; Job.FARM -> "tending the fields"
                        Job.MINE -> "mining"; Job.BUILD -> "building a house"; else -> "working"
                    }
                    c.act == Act.GOTO_WORK -> "heading to work"
                    c.act == Act.RETURN -> if (c.carry != 0) "carrying goods home" else "going home"
                    else -> "wandering"
                })
            }
            if (c.tool != 0) appendLine("Tool: ${Items.describe(c.tool)}")
            if (c.weapon != 0) appendLine("Weapon: ${Items.describe(c.weapon)}")
            if (c.armor != 0) appendLine("Armour: ${Items.describe(c.armor)}")
            if (c.realm > 0) appendLine("Cultivation: ${Content.REALMS[c.realm.coerceIn(0, 10)].name}, stage ${c.stage}  (qi ${c.qi.toInt()}/${qiNeed(c.realm, c.stage).toInt()})")
            if (c.element >= 0 && (c.maxMana > 0f || c.spells != 0L)) {
                appendLine("Element: ${Content.ELEMENTS[c.element.coerceIn(0, 8)]}   Mana ${c.mana.toInt()}/${c.maxMana.toInt()}")
                val known = Content.SPELLS.filter { c.knowsSpell(it) }
                if (known.isNotEmpty()) appendLine("Spells: " + known.joinToString { it.name })
            }
            if (c.talent > 0.6f) appendLine("Talent: gifted (${(c.talent * 100).toInt()})")
            val divineBoons = GodSystems.PANTHEON.filterIndexed { index, _ ->
                index in 0..62 && (c.divineBlessings and (1L shl index)) != 0L
            }.map { it.name }
            if (divineBoons.isNotEmpty()) {
                appendLine("Divine blessings: " + divineBoons.joinToString())
                appendLine("Divine favor: " + c.divineFavor.toInt())
            }
            if (c.divinePatronId > 0) {
                appendLine("Divine disciple: " + (GodSystems.beings(w).firstOrNull { it.id == c.divinePatronId }?.name ?: "Unknown patron"))
                appendLine("Discipline rank: " + c.divineDisciplineRank + " · mastery " + c.divineDiscipline.toInt())
                appendLine("Divine techniques: " + DivineInheritanceSystems.unlockedTechniqueNames(c).joinToString().ifBlank { "training" })
                if (c.divineSuccessor) appendLine("Divine succession: chosen successor")
                if (c.divineAscended) appendLine("Divine ascension: inherited patron's godhood")
            }
            if (c.sectId >= 0) appendLine("Sect: ${w.sects.firstOrNull { it.id == c.sectId }?.name ?: "-"}")

            // A detailed life record is assembled from the existing persistent social sidecar.
            // Missing legacy records are shown as unavailable rather than fabricated.
            val person = MetaSystems.person(w, c.id)
            val family = person?.let { MetaSystems.family(w, it.familyId) }
            appendLine()
            appendLine("LIFE & IDENTITY")
            appendLine("Generation: ${person?.generation?.toString() ?: "Unrecorded"}")
            appendLine("Born: ${person?.bornYear?.let { "Year $it" } ?: "Unrecorded"}")
            appendLine("Family: ${family?.name ?: "Unrecorded"}")
            if (family != null) {
                val livingIds = w.creatures.asSequence().filter { it.alive }.map { it.id }.toHashSet()
                val livingFamily = MetaSystems.people(w, family.id).count { it.creatureId in livingIds }
                appendLine("Family members: $livingFamily living · ${family.births} births · ${family.deaths} deaths")
                val mother = w.creatures.firstOrNull { it.id == person?.motherId }
                val father = w.creatures.firstOrNull { it.id == person?.fatherId }
                appendLine("Mother: ${mother?.let { it.name.ifBlank { it.sp.name } } ?: if ((person?.motherId ?: -1) >= 0) "Unknown" else "Not recorded"}")
                appendLine("Father: ${father?.let { it.name.ifBlank { it.sp.name } } ?: if ((person?.fatherId ?: -1) >= 0) "Unknown" else "Not recorded"}")
            }
            val identity = IdentitySystems.person(w, c.id)
            if (identity != null) {
                val culture = IdentitySystems.group(w, identity.cultureId)
                val language = IdentitySystems.group(w, identity.languageId)
                val faith = IdentitySystems.group(w, identity.religionId)
                appendLine("Culture: ${culture?.name ?: "Unassigned"}")
                appendLine("Language: ${language?.name ?: "Unassigned"}")
                appendLine("Religion: ${faith?.name ?: "Unassigned"}")
            }
            appendLine()
            appendLine("COMBAT & SURVIVAL")
            appendLine("Kills: ${c.kills} · Shield: ${c.shield.toInt()} · Fleeing: ${if (c.fleeing) "Yes" else "No"}")
            appendLine("Status: " + when {
                c.burning > 0f -> "Burning"
                c.infected >= 0f -> "Infected"
                c.frozen > 0f -> "Frozen"
                c.sleeping -> "Sleeping"
                c.inside -> "Sheltered"
                else -> "Active"
            })
            appendLine("World position: ${c.x.toInt()}, ${c.y.toInt()}")
            if (c.towerWins > 0 || c.towerBestFloor > 0 || c.towerPower > 0f) {
                appendLine()
                appendLine("TOWER MASTERY")
                appendLine("Trials won: ${c.towerWins} · Best floor: ${c.towerBestFloor}")
                appendLine("Permanent tower power: ${"%.1f".format(c.towerPower)}")
            }
            val top = c.skill.withIndex().filter { it.index in 1..12 && it.value >= 3f }.sortedByDescending { it.value }.take(3)
            if (top.isNotEmpty()) {
                appendLine()
                appendLine("SKILLS")
                for (skill in top) appendLine("${Job.NAMES[skill.index]}: ${skill.value.toInt()}")
            }
            if (c.infected >= 0f) appendLine("Infected!")
            if (c.burning > 0f) appendLine("On fire!")
        }
    }

    fun village(w: World, v: Village): String = buildString {
        val k = w.kingdomById(v.kingdomId)
        appendLine("${v.name}  (${Sp.all[v.speciesId].name}s)")
        appendLine("Kingdom: ${k?.name ?: "none"}${if (v.sectId >= 0) "   Sect: " + (w.sects.firstOrNull { it.id == v.sectId }?.name ?: "") else ""}")
        appendLine("Era: ${Content.ERAS[v.era].name}   Technologies ${v.techCount()}/${Content.TECHS.size}")
        if (v.curTech >= 0) { val t = Content.TECHS[v.curTech]; appendLine("Researching: ${t.name} (${(v.research / t.cost * 100).toInt().coerceIn(0, 100)}%)") }
        val tier = SettlementSystems.tier(v.era, v.buildings.size)
        val populationCap = SettlementSystems.villagePopulationLimit(v.capacity, tier.populationLimit)
        val colonyThreshold = SettlementSystems.colonyThreshold(v.capacity, tier.populationLimit)
        appendLine("Settlement: ${tier.name} · population ${v.pop}/$populationCap · housing ${v.capacity}")
        appendLine("Next settlement threshold: $colonyThreshold people" +
            if (v.expansionCd > 0f) " · expansion cooldown ${v.expansionCd.toInt()}s" else "")
        appendLine("Food ${v.food.toInt()}  Wood ${v.wood}  Stone ${v.stone}  Metal ${v.metal}  Gold ${v.gold}")
        appendLine("Workers: " + v.jobCount.withIndex().filter { it.index in 1..12 && it.value > 0 }.joinToString { "${Job.NAMES[it.index]} ${it.value}" })
        val groups = v.buildings.groupBy { it.bt.name }.map { "${it.key}${if (it.value.size > 1) " x${it.value.size}" else ""}" }
        appendLine("Buildings (${v.buildings.size}): " + groups.joinToString())
        if (v.site >= 0 && v.siteType >= 0) appendLine("Under construction: ${Content.BUILDINGS[v.siteType].name}")
        if (v.stock.isNotEmpty()) {
            appendLine("Stores: ${v.stock.size} items; finest: " + v.stock.sortedByDescending { Items.power(it) }.take(3).joinToString { Items.name(it) })
        }
    }

    fun civ(w: World): String {
        if (w.villages.isEmpty()) return "No civilizations yet."
        return buildString {
            val topEra = w.villages.maxOf { it.era }
            appendLine("Most advanced era in the world: ${Content.ERAS[topEra].name}")
            appendLine("Technologies discovered at least once: ${w.discovered.count { it }}/${Content.TECHS.size}")
            appendLine()
            for (kd in w.kingdoms.sortedByDescending { kk -> w.villages.filter { it.kingdomId == kk.id }.maxOfOrNull { it.techCount() } ?: 0 }) {
                val vs = w.villages.filter { it.kingdomId == kd.id }
                if (vs.isEmpty()) continue
                val era = vs.maxOf { it.era }
                appendLine("${kd.name} (${Sp.all[kd.speciesId].name}s) — ${Content.ERAS[era].name}")
                appendLine("  ${vs.size} villages, population ${kd.pop}, best village knows ${vs.maxOf { it.techCount() }} technologies")
                val best = vs.maxByOrNull { it.techCount() }!!
                appendLine("  ${best.buildings.size} buildings in ${best.name}, e.g. " + best.buildings.map { it.bt.name }.distinct().take(5).joinToString())
                appendLine()
            }
        }
    }

    fun techTree(w: World): String {
        val v = w.villages.maxByOrNull { it.techCount() } ?: return "No villages yet."
        return buildString {
            appendLine("Technology of ${v.name} (${v.techCount()}/${Content.TECHS.size})")
            appendLine("✓ known   · not yet")
            for ((i, era) in Content.ERAS.withIndex()) {
                val list = Content.TECHS.filter { it.era == i }
                appendLine()
                appendLine("${era.name}  (${list.count { v.knows(it.id) }}/${list.size})")
                appendLine("  " + list.joinToString("  ") { (if (v.knows(it.id)) "✓" else "·") + it.name })
            }
        }
    }

    fun techniques(w: World): String = buildString {
        appendLine("Sect technique inheritance")
        val trained = w.creatures.count { it.alive && TechniqueSystems.count(it) > 0 }
        appendLine("Cultivators and mages with learned techniques: $trained")
        for (sect in w.sects.sortedByDescending { it.members }) {
            val members = w.creatures.filter { it.alive && it.sectId == sect.id }
            if (members.isEmpty()) continue
            appendLine()
            appendLine("${sect.name} — master ${sect.masterName} — ${members.size} members")
            for (technique in TechniqueSystems.ALL) {
                val holders = members.count { TechniqueSystems.has(it, technique) }
                if (holders > 0) appendLine("  ${technique.name}: $holders disciples")
            }
        }
        appendLine()
        appendLine("Technique archive")
        for (technique in TechniqueSystems.ALL) {
            appendLine("${technique.name} [${technique.path}] — realm ${technique.minRealm}+ — ${technique.requiredTech}")
            appendLine("  ${technique.description}")
        }
        appendLine("Masters teach only arts they have personally learned. Disciples must meet research, realm and skill requirements.")
        appendLine()
        appendLine("Cultivation path synergies")
        for (synergy in TechniqueSystems.SYNERGIES) {
            appendLine("${synergy.name} — ${synergy.requires.joinToString(" + ")}")
            appendLine("  ${synergy.description}")
        }
        val active = w.creatures.filter { it.alive && TechniqueSystems.synergies(it).isNotEmpty() }
        if (active.isNotEmpty()) {
            appendLine()
            appendLine("Awakened combinations")
            for (cultivator in active.take(20)) {
                appendLine("${cultivator.name}: ${TechniqueSystems.synergies(cultivator).joinToString { it.name }}")
            }
        }
    }

    fun knowledge(w: World): String = buildString {
        appendLine("Knowledge disciplines")
        appendLine("${Content.TECHS.size} technologies across ${ResearchField.values().size} research fields")
        for (field in ResearchField.values()) {
            val fieldTechs = Content.TECHS.filter { KnowledgeSystems.fieldOf(it.id) == field }
            val known = w.villages.sumOf { village -> fieldTechs.count { village.knows(it.id) } }
            appendLine()
            val levelRange = if (fieldTechs.isEmpty()) "no level entries" else "levels ${fieldTechs.minOf { it.level }}–${fieldTechs.maxOf { it.level }}"
            appendLine("${field.name.replace('_', ' ')} — ${fieldTechs.size} technologies; $levelRange; $known village discoveries")
            appendLine("  " + fieldTechs.joinToString { it.name })
        }
        appendLine()
        appendLine("Scholarship and institutions")
        for (v in w.villages.sortedByDescending { it.effects.getOrElse(FX_INSIGHT) { 0f } }.take(12)) {
            val scholars = w.creatures.count { it.alive && it.villageId == v.id && it.job == Job.SCHOLAR }
            appendLine("${v.name}: $scholars scholars • insight ${"%.2f".format(v.effects.getOrElse(FX_INSIGHT) { 0f })} • institutional research ×${"%.2f".format(KnowledgeSystems.institutionalResearchMultiplier(v))}")
        }
        appendLine()
        appendLine("A scholar gains Dao Insight or Arcane Control only while actively studying a matching research field. Matching institutions add research affinity; every bonus is capped.")
    }

    fun elementalReactions(): String = buildString {
        appendLine("Directional elemental reactions")
        for (line in ElementalReactions.describe()) appendLine("• $line")
        appendLine()
        appendLine("Terrain affinity")
        for (line in ElementalReactions.terrainNotes()) appendLine("• $line")
        appendLine("Reaction damage and terrain affinity are each applied once; targets without an elemental affinity receive no matchup reaction.")
    }

    fun districts(w: World): String = buildString {
        var activeVillages = 0
        appendLine("Civilization district networks")
        appendLine("Complementary institutions form links across one-tile neighborhood gaps.")
        for (v in w.villages.sortedByDescending { it.buildings.size }) {
            val links = DistrictSystems.describe(v.buildings)
            if (links.isEmpty()) continue
            activeVillages++
            val bonus = FloatArray(12)
            DistrictSystems.apply(v.buildings, bonus)
            appendLine()
            appendLine("${v.name} — ${links.size} district families")
            for (line in links) appendLine("  $line")
            appendLine("  Research +${bonus[FX_SCI]}  •  Insight +${bonus[FX_INSIGHT]}")
            appendLine("  Qi +${bonus[FX_QI]}  •  Mana +${bonus[FX_MANA]}")
        }
        if (activeVillages == 0) appendLine("No active districts yet. Research complementary institutions and let villages place them near one another.")
    }

    fun cultivation(w: World): String = buildString {
        val realms = IntArray(11)
        var beasts = 0
        for (c in w.creatures) if (c.alive && c.realm > 0) { realms[c.realm]++; if (c.sp.kind != Kind.SAPIENT) beasts++ }
        appendLine("Cultivators by realm")
        for (r in 1..10) if (realms[r] > 0) appendLine("  ${Content.REALMS[r].name}: ${realms[r]}")
        appendLine("Spirit beasts: $beasts")
        val observatories = w.villages.count { village -> village.buildings.any { it.bt.id == "tribulation_observatory" } }
        appendLine("Tribulation observatories: $observatories")
        appendLine()
        appendLine("Nine heavenly trials")
        for (trial in TribulationSystems.ALL) {
            appendLine("${trial.name} — ${trial.description}")
            appendLine("  Impact ×${"%.2f".format(trial.damageMultiplier)} • burn ${trial.burnSeconds}s • freeze ${trial.freezeSeconds}s • qi drain ${"%.0f".format(trial.qiDrainFraction * 100)}% • mana drain ${"%.0f".format(trial.manaDrainFraction * 100)}%")
        }
        appendLine("The Tribulation Observatory reduces each incoming trial impact by 12%; its protection is applied once and does not stack.")
        val dao = w.creatures.filter { it.alive && it.skill.size > SkillTracks.DAO_INSIGHT && it.skill[SkillTracks.DAO_INSIGHT] > 0f }
            .maxByOrNull { it.skill[SkillTracks.DAO_INSIGHT] }
        val will = w.creatures.filter { it.alive && it.skill.size > SkillTracks.TRIBULATION_WILL && it.skill[SkillTracks.TRIBULATION_WILL] > 0f }
            .maxByOrNull { it.skill[SkillTracks.TRIBULATION_WILL] }
        appendLine("Highest Dao Insight: " + (dao?.let { "${it.name.ifBlank { it.sp.name }} — ${SkillTracks.rank(it.skill[SkillTracks.DAO_INSIGHT])}" } ?: "none yet"))
        appendLine("Strongest Tribulation Will: " + (will?.let { "${it.name.ifBlank { it.sp.name }} — ${SkillTracks.rank(it.skill[SkillTracks.TRIBULATION_WILL])}" } ?: "none yet"))
        appendLine()
        appendLine("Sects")
        if (w.sects.isEmpty()) appendLine("  none yet — a Sect Hall needs the Sect Formation technology")
        for (s in w.sects) appendLine("  ${s.name}: ${s.members} members, master ${s.masterName}")
        appendLine()
        appendLine("Strongest cultivators")
        for (c in w.creatures.filter { it.alive && it.realm > 0 }.sortedByDescending { it.realm * 10 + it.stage }.take(8))
            appendLine("  ${c.title}${if (c.name.isEmpty()) c.sp.name else c.name}: ${Content.REALMS[c.realm].name} ${c.stage}")
    }
}
