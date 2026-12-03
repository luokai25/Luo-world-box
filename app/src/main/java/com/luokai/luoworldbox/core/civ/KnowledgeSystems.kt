package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Creature
import com.luokai.luoworldbox.core.Job
import com.luokai.luoworldbox.core.Village

enum class ResearchField {
    GENERAL, NATURAL, ENGINEERING, SOCIETY, MILITARY, COMMERCE, ARCANE, DAO, ECOLOGY, COSMIC,
    COMPUTATION, LIFE_SCIENCE, REALITY, DIMENSIONAL, TEMPORAL, COSMIC_ENGINEERING
}

/**
 * Derived research disciplines. No state is persisted: mastery comes from a scholar's existing
 * profession/Dao/Arcane skills and the institutions a village has actually built.
 */
object KnowledgeSystems {
    private val dao = setOf(
        "ritual", "meditation", "qi_cultivation", "theology", "sect_formation", "spirit_arrays",
        "golden_core_method", "dao_comprehension", "heavenly_tribulation", "immortal_ascension",
        "qi_sensing", "meridian_refinement", "soul_lore", "cosmic_dao", "spirit_linguistics"
    )
    private val arcane = setOf(
        "arcane_theory", "enchanting", "elemental_mastery", "ley_line_mapping", "portal_theory",
        "arcane_engineering", "mana_technology", "runic_inscription", "elemental_resonance",
        "formation_geometry", "arcane_scholarship"
    )
    private val cosmic = setOf(
        "star_magic", "interstellar_travel", "warp_theory", "antimatter", "dimensional_weaving",
        "dimensional_cartography", "cosmic_archives", "universal_synthesis"
    )
    private val military = setOf(
        "spears", "archery", "bronze_working", "iron_working", "armor_smithing", "siegecraft",
        "steel_working", "crossbows", "cavalry", "gunpowder", "plate_armor", "heavy_cavalry",
        "musketry", "artillery", "rifling", "armored_vehicles", "missiles", "plasma_weapons",
        "nuclear_fission", "chariots"
    )
    private val commerce = setOf(
        "trade", "currency", "banking", "guilds", "banking_houses", "exploration", "navigation",
        "roads", "sailing", "shipbuilding", "logistics"
    )
    private val ecology = setOf(
        "seed_banking", "crop_rotation", "animal_breeding", "ecology", "conservation", "aquaculture",
        "spirit_ecology", "natural_history", "field_botany", "biotechnology", "terraforming"
    )
    private val engineering = setOf(
        "stone_tools", "wooden_tools", "the_wheel", "masonry", "mining", "construction",
        "engineering", "architecture", "advanced_masonry", "urban_planning", "metallurgy_mastery",
        "steam_power", "factories", "electricity", "combustion_engine", "assembly_line",
        "rocketry", "robotics", "nano_fabrication", "orbital_industry", "powered_exoskeletons"
    )
    private val society = setOf(
        "language", "writing", "mathematics", "monarchy", "philosophy", "law", "literature",
        "universities", "feudalism", "humanism", "printing_press", "scientific_method",
        "medicine", "public_health", "advanced_medicine", "genetics", "artificial_intelligence", "universal_language"
    )
    private val natural = setOf(
        "fire", "gathering", "hunting", "fishing", "cooking", "domestication", "agriculture",
        "herbalism", "astronomy", "optics", "genetics", "solar_power", "fusion_research"
    )

    private val computation = setOf("autonomous_cognition", "synthetic_consciousness", "quantum_computing", "soul_computation")
    private val lifeScience = setOf("stellar_biology", "living_worldcraft")
    private val reality = setOf("reality_programming", "memory_physics", "possibility_engineering", "axiom_cartography", "law_sculpting")
    private val dimensional = setOf("dimensional_architecture", "void_mining", "world_seed_engineering")
    private val temporal = setOf("causality_engineering", "chronal_navigation")
    private val cosmicEngineering = setOf("gravity_control", "possibility_engines", "star_forging")

    fun fieldOf(techId: String): ResearchField = when {
        techId in computation -> ResearchField.COMPUTATION
        techId in lifeScience -> ResearchField.LIFE_SCIENCE
        techId in reality -> ResearchField.REALITY
        techId in dimensional -> ResearchField.DIMENSIONAL
        techId in temporal -> ResearchField.TEMPORAL
        techId in cosmicEngineering -> ResearchField.COSMIC_ENGINEERING
        techId in cosmic -> ResearchField.COSMIC
        techId in dao -> ResearchField.DAO
        techId in arcane -> ResearchField.ARCANE
        techId in military -> ResearchField.MILITARY
        techId in commerce -> ResearchField.COMMERCE
        techId in ecology -> ResearchField.ECOLOGY
        techId in engineering -> ResearchField.ENGINEERING
        techId in society -> ResearchField.SOCIETY
        techId in natural -> ResearchField.NATURAL
        else -> ResearchField.GENERAL
    }

    /** Cultural preference for a research field; every discipline remains viable. */
    fun priorityWeight(v: Village, techId: String): Float {
        val scholarly = v.scholarly.coerceIn(0f, 1f)
        val spiritual = v.spiritual.coerceIn(0f, 1f)
        val warlike = v.warlike.coerceIn(0f, 1f)
        val mercantile = v.mercantile.coerceIn(0f, 1f)
        val insight = v.effects.getOrElse(FX_INSIGHT) { 0f }.coerceAtLeast(0f)
        val qi = v.effects.getOrElse(FX_QI) { 0f }.coerceAtLeast(0f)
        val mana = v.effects.getOrElse(FX_MANA) { 0f }.coerceAtLeast(0f)
        val defense = v.effects.getOrElse(FX_DEF) { 0f }.coerceAtLeast(0f)
        val trade = v.effects.getOrElse(FX_TRADE) { 0f }.coerceAtLeast(0f)
        val craft = v.effects.getOrElse(FX_CRAFT) { 0f }.coerceAtLeast(0f)
        return when (fieldOf(techId)) {
            ResearchField.MILITARY -> 0.4f + warlike * 1.2f + (if (v.atWar) 0.8f else 0f) + minOf(0.2f, defense * 0.02f)
            ResearchField.DAO -> 0.4f + spiritual * 1.3f + minOf(0.3f, qi * 0.02f)
            ResearchField.ARCANE -> 0.3f + (scholarly + spiritual) * 0.7f + minOf(0.3f, mana * 0.02f)
            ResearchField.COMMERCE -> 0.4f + mercantile * 1.3f + minOf(0.3f, trade * 0.02f)
            ResearchField.ECOLOGY -> 0.45f + scholarly * 0.65f + spiritual * 0.45f + minOf(0.25f, insight * 0.015f)
            ResearchField.ENGINEERING -> 0.5f + scholarly * 0.8f + minOf(0.25f, craft * 0.02f)
            ResearchField.SOCIETY -> 0.7f + scholarly * 0.5f + minOf(0.25f, insight * 0.02f)
            ResearchField.COSMIC -> 0.35f + (scholarly + spiritual) * 0.65f + minOf(0.3f, (mana + insight) * 0.01f)
            ResearchField.NATURAL -> 0.6f + scholarly * 0.5f + spiritual * 0.25f + minOf(0.2f, insight * 0.01f)
            ResearchField.COMPUTATION -> 0.55f + scholarly * 1.0f + minOf(0.25f, insight * 0.02f)
            ResearchField.LIFE_SCIENCE -> 0.5f + scholarly * 0.7f + spiritual * 0.45f + minOf(0.25f, insight * 0.015f)
            ResearchField.REALITY -> 0.35f + (scholarly + spiritual) * 0.8f + minOf(0.35f, (mana + insight) * 0.012f)
            ResearchField.DIMENSIONAL -> 0.4f + (scholarly + spiritual) * 0.7f + minOf(0.3f, (mana + insight) * 0.01f)
            ResearchField.TEMPORAL -> 0.35f + scholarly * 0.8f + spiritual * 0.6f + minOf(0.3f, insight * 0.015f)
            ResearchField.COSMIC_ENGINEERING -> 0.5f + scholarly * 0.8f + warlike * 0.2f + minOf(0.25f, craft * 0.02f)
            ResearchField.GENERAL -> 0.7f + scholarly * 0.5f + minOf(0.25f, insight * 0.02f)
        }
    }

    private fun supportedCategories(field: ResearchField): Set<String> = when (field) {
        ResearchField.NATURAL, ResearchField.ECOLOGY -> setOf("food", "knowledge")
        ResearchField.ENGINEERING -> setOf("industry", "knowledge")
        ResearchField.SOCIETY -> setOf("knowledge", "religion")
        ResearchField.MILITARY -> setOf("military", "industry")
        ResearchField.COMMERCE -> setOf("trade", "industry")
        ResearchField.ARCANE -> setOf("magic", "knowledge")
        ResearchField.DAO -> setOf("cultivation", "religion")
        ResearchField.COSMIC -> setOf("knowledge", "magic", "cultivation")
        ResearchField.COMPUTATION -> setOf("knowledge", "industry")
        ResearchField.LIFE_SCIENCE -> setOf("food", "knowledge", "magic")
        ResearchField.REALITY -> setOf("knowledge", "magic", "cultivation")
        ResearchField.DIMENSIONAL -> setOf("industry", "knowledge", "magic")
        ResearchField.TEMPORAL -> setOf("knowledge", "cultivation")
        ResearchField.COSMIC_ENGINEERING -> setOf("industry", "military", "knowledge")
        ResearchField.GENERAL -> setOf("knowledge")
    }

    /** Each relevant institution contributes 3.5%, capped at 35%. */
    fun buildingAffinity(v: Village, techId: String): Float {
        val categories = supportedCategories(fieldOf(techId))
        val count = v.buildings.count { it.bt.cat in categories }
        return 1f + minOf(0.35f, count * 0.035f)
    }

    /** Research buildings improve the civilization's passive research, with a hard 18% cap. */
    fun institutionalResearchMultiplier(v: Village): Float {
        val institutions = v.buildings.count {
            it.bt.cat == "knowledge" || it.bt.cat == "magic" || it.bt.cat == "cultivation"
        }
        return 1f + minOf(0.18f, institutions * 0.015f)
    }

    /** Scholar skill, relevant mastery, insight and matching institutions form separate bounded layers. */
    fun scholarOutputMultiplier(v: Village, c: Creature, techId: String): Float {
        if (techId.isBlank()) return 1f
        val field = fieldOf(techId)
        val disciplineSkill = when (field) {
            ResearchField.DAO -> c.skill[SkillTracks.DAO_INSIGHT]
            ResearchField.ARCANE -> c.skill[SkillTracks.ARCANE_CONTROL]
            ResearchField.COSMIC -> (c.skill[SkillTracks.DAO_INSIGHT] + c.skill[SkillTracks.ARCANE_CONTROL]) * 0.5f
            else -> 0f
        }.coerceIn(0f, 300f)
        val scholar = c.skill[Job.SCHOLAR].coerceIn(0f, 300f)
        val insight = v.effects.getOrElse(FX_INSIGHT) { 0f }.coerceAtLeast(0f)
        val bonus = minOf(0.25f, scholar / 1200f) +
            minOf(0.17f, disciplineSkill / 1800f) +
            minOf(0.15f, insight * 0.015f) +
            (buildingAffinity(v, techId) - 1f)
        return (1f + bonus).coerceIn(1f, 1.65f)
    }

    /** A scholar gains the matching discipline only while actively researching it. */
    fun study(c: Creature, v: Village, techId: String) {
        val gain = 0.08f + minOf(0.12f, v.effects.getOrElse(FX_INSIGHT) { 0f }.coerceAtLeast(0f) * 0.002f)
        when (fieldOf(techId)) {
            ResearchField.DAO -> c.skill[SkillTracks.DAO_INSIGHT] = minOf(300f, c.skill[SkillTracks.DAO_INSIGHT] + gain)
            ResearchField.ARCANE -> c.skill[SkillTracks.ARCANE_CONTROL] = minOf(300f, c.skill[SkillTracks.ARCANE_CONTROL] + gain)
            ResearchField.COSMIC -> {
                c.skill[SkillTracks.DAO_INSIGHT] = minOf(300f, c.skill[SkillTracks.DAO_INSIGHT] + gain * 0.5f)
                c.skill[SkillTracks.ARCANE_CONTROL] = minOf(300f, c.skill[SkillTracks.ARCANE_CONTROL] + gain * 0.5f)
            }
            else -> Unit
        }
    }

    /** Detects missing prerequisites and cycles before a content graph ships. */
    fun validateTechGraph(): List<String> {
        val errors = ArrayList<String>()
        val state = HashMap<String, Int>()
        fun visit(id: String) {
            when (state[id]) {
                1 -> { errors.add("technology cycle at $id"); return }
                2 -> return
            }
            val tech = Content.techById[id]
            if (tech == null) { errors.add("missing technology $id"); return }
            state[id] = 1
            for (prerequisite in tech.prereq) {
                if (!Content.techById.containsKey(prerequisite)) errors.add("technology $id needs missing $prerequisite")
                else if (state[prerequisite] == 1) errors.add("technology cycle $id -> $prerequisite")
                else visit(prerequisite)
            }
            state[id] = 2
        }
        for (tech in Content.TECHS) visit(tech.id)
        return errors.distinct()
    }
}
