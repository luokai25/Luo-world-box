package com.luokai.luoworldbox.core

/** Player-facing divine skill catalogue. Effects are implemented by World.applyPower. */
data class DivineSkill(
    val id: String,
    val name: String,
    val school: String,
    val rank: Int,
    val description: String,
    val color: Int
)

object DivineSystems {
    val ALL = listOf(
        DivineSkill("genesis", "Genesis", "Creation", 1, "Seed life and restore a living cradle.", 0xFF8BE7A0.toInt()),
        DivineSkill("worldheart", "Worldheart", "Creation", 2, "Awaken a local ley heart and enrich cultivators.", 0xFF58E8B0.toInt()),
        DivineSkill("verdant_bloom", "Verdant Bloom", "Nature", 1, "Restore fertile land, health and food.", 0xFF58D68D.toInt()),
        DivineSkill("celestial_blessing", "Celestial Blessing", "Celestial", 3, "Cleanse and elevate chosen life beneath celestial ground.", 0xFFFFE6A0.toInt()),
        DivineSkill("abyssal_rift", "Abyssal Rift", "Abyss", 3, "Scar the land with corruption and a hungry void.", 0xFFB17AE8.toInt()),
        DivineSkill("tide_surge", "Divine Tide", "Elemental", 2, "Call a cleansing tide across the coast.", 0xFF6EB9F0.toInt()),
        DivineSkill("mountain_ascension", "Mountain Ascension", "Elemental", 2, "Raise a new spine of mountains and highlands.", 0xFFD9E0EA.toInt()),
        DivineSkill("time_weave", "Time Weave", "Cosmic", 3, "Bend local time and awaken dormant life.", 0xFFB7A7F5.toInt()),
        DivineSkill("elemental_dominion", "Elemental Dominion", "Elemental", 3, "Unleash a clash of primal extremes.", 0xFFE9A7FF.toInt()),
        DivineSkill("starfall", "Starfall", "Cosmic", 3, "Call a constellation of falling stars to chosen ground.", 0xFFFFC878.toInt()),
        DivineSkill("storm_crown", "Storm Crown", "Elemental", 2, "Crown the region in rain and chained lightning.", 0xFF9AD7FF.toInt()),
        DivineSkill("divine_aegis", "Divine Aegis", "Protection", 2, "Shield nearby creatures and purge harmful conditions.", 0xFFBDEBFF.toInt()),
        DivineSkill("arcane_convergence", "Arcane Convergence", "Arcana", 2, "Raise crystal and enchanted ground; restore magical reserves.", 0xFFB99BFF.toInt()),
        DivineSkill("soul_awakening", "Soul Awakening", "Soul", 3, "Awaken latent magical talent in sapient life.", 0xFFFFA8D8.toInt()),
        DivineSkill("great_migration", "Great Migration", "Nature", 1, "Invite diverse herds and hunters into the region.", 0xFFB7E58A.toInt()),
        DivineSkill("tectonic_rift", "Tectonic Rift", "Elemental", 3, "Split the crust with a blazing geological scar.", 0xFFFF875F.toInt()),
        DivineSkill("age_of_miracles", "Age of Miracles", "Cosmic", 3, "Advance the world into its next great age.", 0xFFFFE7A0.toInt()),
        DivineSkill("awaken_pantheon", "Awaken Pantheon", "Pantheon", 3, "Call eight mythic gods into the living world.", 0xFFFFD27A.toInt()),
        DivineSkill("summon_odin", "Summon Odin", "Pantheon", 3, "Bring the All-Father of wisdom and runes into the world.", 0xFFB9C7E8.toInt()),
        DivineSkill("summon_thor", "Summon Thor", "Pantheon", 3, "Call the thunder guardian to walk among mortals.", 0xFFFFD166.toInt()),
        DivineSkill("summon_freya", "Summon Freyja", "Pantheon", 3, "Call the goddess of life, love and battle.", 0xFFFF91C8.toInt()),
        DivineSkill("near_demigod", "Awaken Near-Demigods", "Ascension", 2, "Elevate promising mortals toward divine existence.", 0xFF9AD7FF.toInt()),
        DivineSkill("demigod_ascension", "Ascend Demigods", "Ascension", 3, "Raise worthy near-demigods into true demigods.", 0xFFFFD27A.toInt()),
        DivineSkill("godhood_ascension", "Mortal Apotheosis", "Ascension", 3, "Raise a proven demigod into a full god after supreme trials.", 0xFFFFE6A0.toInt()),
        DivineSkill("godly_council", "Convene Divine Council", "Pantheon", 3, "Gather living gods to a shared sacred site.", 0xFFB99BFF.toInt())
    )

    private val byId = ALL.associateBy { it.id }
    fun get(id: String): DivineSkill? = byId[id]
    fun contains(id: String): Boolean = byId.containsKey(id)
    fun schools(): List<String> = ALL.map { it.school }.distinct()
}
