package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Creature

data class CultivationTechnique(
    val index: Int, val id: String, val name: String, val path: String, val description: String,
    val requiredTech: String, val minRealm: Int, val minDao: Float = 0f, val minArcane: Float = 0f,
    val qiBonus: Float = 0f, val tribulationResistance: Float = 0f, val spellPowerBonus: Float = 0f,
    val manaDiscount: Float = 0f, val attackBonus: Float = 0f, val defenseBonus: Float = 0f
)

data class TechniqueSynergy(
    val id: String, val name: String, val requires: List<String>, val description: String,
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
        CultivationTechnique(13,"heavenly_reflection","Heavenly Reflection","Heavenly","Reflect a portion of incoming heavenly force through the Dao.","cosmic_dao",7,220f,120f,tribulationResistance=0.10f,spellPowerBonus=0.05f),
        CultivationTechnique(14,"flame_meridian","Flame Meridian","Elemental","Temper the meridians against the fierce pulse of living flame.","elemental_resonance",2,70f,50f,qiBonus=0.03f,spellPowerBonus=0.06f,manaDiscount=0.02f),
        CultivationTechnique(15,"tidal_heart","Tidal Heart","Elemental","Let water qi circulate through the heart meridian to steady casting and guard the body.","spirit_linguistics",2,65f,55f,spellPowerBonus=0.04f,manaDiscount=0.04f,defenseBonus=0.03f),
        CultivationTechnique(16,"thunder_pulse","Thunder Pulse","Storm","Compress lightning qi into short, decisive pulses that empower spell and weapon strikes.","ley_line_cartography",3,85f,75f,spellPowerBonus=0.07f,attackBonus=0.04f),
        CultivationTechnique(17,"verdant_vitality","Verdant Vitality","Nature","Borrow the regenerative rhythm of spirit groves to strengthen body and qi.","field_botany",2,75f,qiBonus=0.04f,defenseBonus=0.06f),
        CultivationTechnique(18,"phantom_step","Phantom Step","Void","Slip between moments of motion by aligning the body with dimensional currents.","dimensional_cartography",4,110f,100f,manaDiscount=0.04f,attackBonus=0.05f,defenseBonus=0.04f),
        CultivationTechnique(19,"soul_refinement","Soul Refinement","Soul","Polish the soul until fear and hostile heavenly pressure lose their hold.","soul_lore",3,95f,tribulationResistance=0.06f,defenseBonus=0.04f),
        CultivationTechnique(20,"formation_mastery","Formation Mastery","Formation","Hold several formation layers in one mind and route power without waste.","formation_geometry",3,105f,100f,spellPowerBonus=0.06f,manaDiscount=0.05f),
        CultivationTechnique(21,"cosmic_cycle","Cosmic Cycle","Celestial","Join stellar circulation and the Dao into a vast, measured inner cycle.","cosmic_archives",6,170f,140f,qiBonus=0.07f,tribulationResistance=0.05f,spellPowerBonus=0.07f,manaDiscount=0.05f),
        CultivationTechnique(22,"heavenly_trial_reader","Heavenly Trial Reader","Heavenly","Read the shifting signs of the nine heavenly trials and prepare the spirit before each breakthrough.","heavenly_tribulation",3,110f,35f,tribulationResistance=0.08f,defenseBonus=0.03f)
    )
    val SYNERGIES = listOf(
        TechniqueSynergy("meridian_harmony","Meridian Harmony",listOf("rooted_foundation","flowing_meridians"),"A stable foundation and open meridians circulate qi with less loss.",qiBonus=0.025f),
        TechniqueSynergy("sword_body","Sword Body",listOf("sword_intent","iron_body"),"Tempered flesh anchors the force of sword intent.",attackBonus=0.03f,defenseBonus=0.02f),
        TechniqueSynergy("formation_resonance","Formation Resonance",listOf("elemental_heart","formation_heart"),"Elemental breath and formation geometry amplify each other.",spellPowerBonus=0.04f,manaDiscount=0.02f),
        TechniqueSynergy("soul_bastion","Soul Bastion",listOf("soul_anchor","soul_refinement"),"An anchored and refined soul withstands heavenly pressure.",tribulationResistance=0.04f,defenseBonus=0.02f),
        TechniqueSynergy("void_cycle","Void Cycle",listOf("flowing_meridians","void_circulation"),"Open meridians keep the void circulation from collapsing.",qiBonus=0.03f),
        TechniqueSynergy("heavenly_mirror","Heavenly Mirror",listOf("tribulation_tempering","heavenly_reflection"),"Tempering and reflection return a portion of tribulation force.",tribulationResistance=0.05f),
        TechniqueSynergy("astral_alignment","Astral Alignment",listOf("star_meditation","cosmic_cycle"),"Stellar meditation gives the cosmic cycle a precise rhythm.",spellPowerBonus=0.04f,manaDiscount=0.02f),
        TechniqueSynergy("spirit_concord","Spirit Concord",listOf("beast_bond","verdant_vitality"),"A bonded spirit beast shares its vitality with the cultivator.",qiBonus=0.02f,defenseBonus=0.02f)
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
    private val byId = ALL.associateBy { it.id }
    private fun has(c: Creature, id: String): Boolean = byId[id]?.let { has(c, it) } ?: false
    fun synergies(c: Creature): List<TechniqueSynergy> =
        SYNERGIES.filter { synergy -> synergy.requires.all { has(c, it) } }

    private inline fun sum(c: Creature, value: (CultivationTechnique) -> Float): Float {
        if (c.cultivationTechniques == 0L) return 0f
        var total = 0f
        for (t in ALL) if (has(c,t)) total += value(t)
        return total
    }
    private inline fun synergySum(c: Creature, value: (TechniqueSynergy) -> Float): Float {
        var total = 0f
        for (synergy in SYNERGIES) if (synergy.requires.all { has(c, it) }) total += value(synergy)
        return total
    }
    fun qiMultiplier(c: Creature) = 1f + minOf(0.38f,sum(c){it.qiBonus} + synergySum(c){it.qiBonus})
    fun tribulationMultiplier(c: Creature) = 1f - minOf(0.42f,sum(c){it.tribulationResistance} + synergySum(c){it.tribulationResistance})
    fun spellPowerMultiplier(c: Creature) = 1f + minOf(0.36f,sum(c){it.spellPowerBonus} + synergySum(c){it.spellPowerBonus})
    fun manaCostMultiplier(c: Creature) = 1f - minOf(0.30f,sum(c){it.manaDiscount} + synergySum(c){it.manaDiscount})
    fun attackMultiplier(c: Creature) = 1f + minOf(0.36f,sum(c){it.attackBonus} + synergySum(c){it.attackBonus})
    fun defenseMultiplier(c: Creature) = 1f + minOf(0.36f,sum(c){it.defenseBonus} + synergySum(c){it.defenseBonus})
    fun teachingChance(masterDao: Float, insight: Float) =
        (0.035f + minOf(0.05f,masterDao.coerceAtLeast(0f)*0.00017f) + minOf(0.05f,insight.coerceAtLeast(0f)*0.01f)).coerceAtMost(0.14f)
    fun discoveryChance(dao: Float, talent: Float, insight: Float) =
        (0.0015f + minOf(0.006f,dao.coerceAtLeast(0f)*0.00002f) + minOf(0.004f,talent.coerceAtLeast(0f)*0.004f) + minOf(0.006f,insight.coerceAtLeast(0f)*0.002f)).coerceAtMost(0.02f)
}
