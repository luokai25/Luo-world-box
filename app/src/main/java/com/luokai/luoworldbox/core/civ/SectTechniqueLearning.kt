package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Creature
import com.luokai.luoworldbox.core.World
import com.luokai.luoworldbox.core.Village

/** One attempt per meaningful cultivation/mage work session; never scans from the world frame loop. */
fun World.studySectTechnique(c: Creature, v: Village) {
    if (c.sectId < 0 || c.sectId != v.sectId) return
    val sect = sects.firstOrNull { it.id == c.sectId && it.villageId == v.id } ?: return
    val dao = c.skill[SkillTracks.DAO_INSIGHT]
    val arcane = c.skill[SkillTracks.ARCANE_CONTROL]
    val eligible = TechniqueSystems.ALL.filter { technique ->
        !TechniqueSystems.has(c, technique) &&
            TechniqueSystems.canLearn(technique, c.realm, dao, arcane, v.knows(technique.requiredTech))
    }
    if (eligible.isEmpty()) return

    val master = creatures.firstOrNull { it.alive && it.id == sect.masterId && it.sectId == sect.id }
    val inherited = if (master != null && master.id != c.id) {
        eligible.filter { TechniqueSystems.canTeach(master, c, it, v.knows(it.requiredTech)) }
    } else emptyList()
    val candidates = if (inherited.isNotEmpty()) inherited else eligible
    val insight = v.effects.getOrElse(FX_INSIGHT) { 0f }
    val chance = if (inherited.isNotEmpty() && master != null) {
        TechniqueSystems.teachingChance(master.skill[SkillTracks.DAO_INSIGHT], insight)
    } else {
        TechniqueSystems.discoveryChance(dao, c.talent, insight)
    }
    if (rnd.nextFloat() >= chance) return

    val technique = candidates[rnd.nextInt(candidates.size)]
    if (TechniqueSystems.learn(c, technique)) {
        val learner = c.name.ifBlank { c.sp.name }
        val source = if (inherited.isNotEmpty()) {
            val teacher = master?.let { it.name.ifBlank { it.sp.name } } ?: sect.masterName
            "from $teacher"
        } else "through personal meditation"
        log("$learner learned ${technique.name} $source")
    }
}
