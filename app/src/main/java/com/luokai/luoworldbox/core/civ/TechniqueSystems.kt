package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Creature

data class CultivationTechnique(
    val index: Int, val id: String, val name: String, val path: String, val description: String,
    val requiredTech: String, val minRealm: Int, val minDao: Float = 0f, val minArcane: Float = 0f,
    val qiBonus: Float = 0f, val tribulationResistance: Float = 0f, val spellPowerBonus: Float = 0f,
    val manaDiscount: Float = 0f, val attackBonus: Float = 0f, val defenseBonus: Float = 0f
)

object TechniqueSystems {
    val ALL = listOf(
        CultivationTechnique(0,"rooted_foundation","Rooted Foundation","Foundation","Anchor qi in the lower dantian and stabilize the first circulation.","qi_cultivation",0,8f,qiBonus=0.05f),
        CultivationTechnique(1,"flowing_meridians","Flowing Meridians","Foundation","Open the meridians in a continuous, low-loss cycle.","meridian_refinement",1,25f,qiBonus=0.06f),
        CultivationTechnique(2,"iron_body","Iron Body Tempering","Body","Temper flesh and bone with dense spiritual energy.","advanced_masonry",1,20f,defenseBonus=0.06f),
        CultivationTechnique(3,"spirit_sense","Spirit Sense","Spirit","Read subtle mana currents before shaping a spell.","spirit_ecology",1,25f,10f,spellPowerBonus=0.05f),
        CultivationTechnique(4,"beast_bond","Beast Bond","Beast","Synchronize intent with spirit beasts and their instincts.","animal_breeding",1,30f,attackBonus=0.05f),
        CultivationTechnique(5,"sword_intent","Sword Intent","Combat","Condense will into the edge of a weapon.","metallurgy_mastery",2,45f,attackBonus=0.08f),
        CultivationTechnique(6,"soul_anchor","Soul Anchor","Soul","Bind the spirit to a stable inner point under heavenly pressure.","soul_lore",2,55f,tribulationResistance=0.07f),
        CultivationTechnique(7,"elemental_heart","Elemental Heart","Arcane","Align breath, qi and mana with an elemental current.","elemental_resonance",2,60f,25f,spellPowerBonus=0.08f,manaDiscount=0.04f),
        CultivationTechnique(8,"formation_heart","Formation Heart","Formation","Hold a formation's geometry in the mind while channeling power.","formation_geometry",3,80f,40f,spellPowerBonus=0.06f,manaDiscount=0.06f),
        CultivationTechnique(9,"void_circulation","Void Circulation","Void","Cycle qi through the empty intervals between breaths.","dimensional_weaving",4,100f,qiBonus=0.09f,tribulationResistance=0.03f),
        CultivationTechnique(10,"tribulation_tempering","Tribulation Tempering","Heavenly","Turn the shock of heavenly lightning into a stronger spiritual frame.","cosmic_dao",5,130f,tribulationResistance=0.12f),
        CultivationTechnique(11,"star_meditation","Star Meditation","Celestial","Draw distant stellar patterns into the inner sea.","cosmic_dao",5,150f,80f,spellPowerBonus=0.10f,manaDiscount=0.05f),
        CultivationTechnique(12,"dao_harmony","Dao Harmony","Universal","Reconcile body, spirit and element into a balanced whole.","cosmic_dao",6,180f,qiBonus=0.06f,spellPowerBonus=0.06f,defenseBonus=0.03f),
        CultivationTechnique(13,"heavenly_reflection","Heavenly Reflection","Heavenly","Reflect a portion of incoming heavenly force through the Dao.","cosmic_dao",7,220f,120f,tribulationResistance=0.10f,spellPowerBonus=0.05f)
    )
    fun has(c: Creature, t: CultivationTechnique) = t.index in 0..63 && ((c.cultivationTechniques ushr t.index) and 1L) != 0L
    fun learn(c: Creature, t: CultivationTechnique): Boolean {
        if (t.index !in 0..63 || has(c,t)) return false
        c.cultivationTechniques = c.cultivationTechniques or (1L shl t.index)
        return true
    }
    fun count(c: Creature) = java.lang.Long.bitCount(c.cultivationTechniques)
    fun canLearn(t: CultivationTechnique, realm: Int, dao: Float, arcane: Float, researched: Boolean) =
        researched && realm >= t.minRealm && dao >= t.minDao && arcane >= t.minArcane

    fun canTeach(master: Creature, disciple: Creature, t: CultivationTechnique, researched: Boolean): Boolean =
        has(master, t) && canLearn(
            t, disciple.realm, disciple.skill[SkillTracks.DAO_INSIGHT],
            disciple.skill[SkillTracks.ARCANE_CONTROL], researched
        )
    private inline fun sum(c: Creature, value: (CultivationTechnique) -> Float): Float {
        if (c.cultivationTechniques == 0L) return 0f
        var total = 0f
        for (t in ALL) if (has(c,t)) total += value(t)
        return total
    }
    fun qiMultiplier(c: Creature) = 1f + minOf(0.35f,sum(c){it.qiBonus})
    fun tribulationMultiplier(c: Creature) = 1f - minOf(0.35f,sum(c){it.tribulationResistance})
    fun spellPowerMultiplier(c: Creature) = 1f + minOf(0.30f,sum(c){it.spellPowerBonus})
    fun manaCostMultiplier(c: Creature) = 1f - minOf(0.25f,sum(c){it.manaDiscount})
    fun attackMultiplier(c: Creature) = 1f + minOf(0.30f,sum(c){it.attackBonus})
    fun defenseMultiplier(c: Creature) = 1f + minOf(0.30f,sum(c){it.defenseBonus})
    fun teachingChance(masterDao: Float, insight: Float) =
        (0.035f + minOf(0.05f,masterDao.coerceAtLeast(0f)*0.00017f) + minOf(0.05f,insight.coerceAtLeast(0f)*0.01f)).coerceAtMost(0.14f)
    fun discoveryChance(dao: Float, talent: Float, insight: Float) =
        (0.0015f + minOf(0.006f,dao.coerceAtLeast(0f)*0.00002f) + minOf(0.004f,talent.coerceAtLeast(0f)*0.004f) + minOf(0.006f,insight.coerceAtLeast(0f)*0.002f)).coerceAtMost(0.02f)
}
