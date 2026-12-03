package com.luokai.luoworldbox

import com.luokai.luoworldbox.core.Sp
import com.luokai.luoworldbox.core.Tile

enum class Tab(val title: String, val icon: String) {
    SHAPING("World Shaping", "⛰"),
    LIFE("Noosphere and Life", "🏘"),
    CREATURES("Animals, Creatures and Monsters", "🐑"),
    NATURE("Nature and Disasters", "🌪"),
    DESTRUCTION("Destruction and Chaos", "💣"),
    OTHER("Other various powers", "✨"),
    CIVIL("Civilization, Magic and Cultivation", "🏛"),
    DIVINE("Godly Worldcraft", "🌌")
}

/**
 * repeatMs: 0 = fires once per touch, otherwise fires again every repeatMs while the finger is held.
 * brush: whether the brush size applies (and the brush circle is drawn).
 */
class Power(
    val id: String,
    val name: String,
    val icon: String,
    val tab: Tab,
    val repeatMs: Int,
    val brush: Boolean,
    val inspect: Boolean = false,
    val tile: Int = -1          // >= 0: draw a terrain swatch instead of an emoji
)

object Powers {
    val ALL: List<Power> = buildList {
        // ---- World shaping
        add(Power("deep", "Deep Ocean", "🌊", Tab.SHAPING, 30, true, tile = Tile.DEEP))
        add(Power("shallow", "Ocean", "💧", Tab.SHAPING, 30, true, tile = Tile.SHALLOW))
        add(Power("sand", "Sand", "🏖", Tab.SHAPING, 30, true, tile = Tile.SAND))
        add(Power("soil", "Soil", "🟫", Tab.SHAPING, 30, true, tile = Tile.SOIL))
        add(Power("grass", "Grass", "🌱", Tab.SHAPING, 30, true, tile = Tile.GRASS))
        add(Power("forest", "Forest", "🌲", Tab.SHAPING, 30, true, tile = Tile.FOREST))
        add(Power("hills", "Hills", "⛰", Tab.SHAPING, 30, true, tile = Tile.HILLS))
        add(Power("mountain", "Mountain", "🗻", Tab.SHAPING, 30, true, tile = Tile.MOUNTAIN))
        add(Power("snow", "Snow", "❄", Tab.SHAPING, 30, true, tile = Tile.SNOW))
        add(Power("lava", "Lava", "🌋", Tab.SHAPING, 30, true, tile = Tile.LAVA))
        add(Power("savanna", "Sunfire Savanna", "🌾", Tab.SHAPING, 30, true, tile = Tile.SAVANNA))
        add(Power("jungle", "Emerald Rainforest", "🌴", Tab.SHAPING, 30, true, tile = Tile.JUNGLE))
        add(Power("swamp", "Mirefen Wetlands", "🐸", Tab.SHAPING, 30, true, tile = Tile.SWAMP))
        add(Power("permafrost", "Everfrost", "🧊", Tab.SHAPING, 30, true, tile = Tile.PERMAFROST))
        add(Power("maple", "Amberleaf Woods", "🍁", Tab.SHAPING, 30, true, tile = Tile.MAPLE))
        add(Power("mushroom", "Mycelium Wilds", "🍄", Tab.SHAPING, 30, true, tile = Tile.MUSHROOM))
        add(Power("enchanted", "Enchanted Glade", "✨", Tab.SHAPING, 30, true, tile = Tile.ENCHANTED))
        add(Power("arcane_desert", "Runesand Expanse", "🏜", Tab.SHAPING, 30, true, tile = Tile.ARCANE_DESERT))
        add(Power("wasteland", "Ashen Wastes", "☠", Tab.SHAPING, 30, true, tile = Tile.WASTELAND))
        add(Power("infernal", "Infernal Marches", "🔥", Tab.SHAPING, 30, true, tile = Tile.INFERNAL))
        add(Power("corrupted", "Blightmoor", "🕸", Tab.SHAPING, 30, true, tile = Tile.CORRUPTED))
        add(Power("celestial", "Celestial Bloom", "🌟", Tab.SHAPING, 30, true, tile = Tile.CELESTIAL))
        add(Power("birch", "Moonbirch Grove", "🌳", Tab.SHAPING, 30, true, tile = Tile.BIRCH))
        add(Power("flower", "Bloomtide Fields", "🌸", Tab.SHAPING, 30, true, tile = Tile.FLOWER))
        add(Power("clover", "Fortune Cloverlands", "🍀", Tab.SHAPING, 30, true, tile = Tile.CLOVER))
        add(Power("garlic", "Garlicwood Thicket", "🧄", Tab.SHAPING, 30, true, tile = Tile.GARLIC))
        add(Power("lemon", "Citrus Sunfields", "🍋", Tab.SHAPING, 30, true, tile = Tile.LEMON))
        add(Power("candy", "Sugarfall Expanse", "🍬", Tab.SHAPING, 30, true, tile = Tile.CANDY))
        add(Power("rocklands", "Elderstone Barrens", "🪨", Tab.SHAPING, 30, true, tile = Tile.ROCKLANDS))
        add(Power("paradox", "Paradox March", "🌀", Tab.SHAPING, 30, true, tile = Tile.PARADOX))
        add(Power("singularity", "Singularity Mire", "🕳", Tab.SHAPING, 30, true, tile = Tile.SINGULARITY))
        add(Power("tumor", "Tumor Bloom", "🧫", Tab.SHAPING, 0, true, tile = Tile.TUMOR))
        add(Power("biomass", "Biomass Mire", "🧟", Tab.SHAPING, 0, true, tile = Tile.BIOMASS))
        add(Power("pumpkin", "Harvest Haunt", "🎃", Tab.SHAPING, 0, true, tile = Tile.PUMPKIN))
        add(Power("cyber", "Cybernetic Wastes", "🤖", Tab.SHAPING, 0, true, tile = Tile.CYBER))
        add(Power("spirit_grove", "Spirit Grove", "🧿", Tab.SHAPING, 0, true, tile = Tile.SPIRIT_GROVE))
        add(Power("pickaxe", "Pickaxe", "⛏", Tab.SHAPING, 60, true))
        add(Power("sickle", "Sickle", "🌾", Tab.SHAPING, 60, true))
        add(Power("sponge", "Sponge", "🧽", Tab.SHAPING, 40, true))
        add(Power("eraser", "Eraser", "🧹", Tab.SHAPING, 60, true))

        // ---- Life / noosphere
        add(Power("inspect", "Inspect", "🔍", Tab.LIFE, 0, false, inspect = true))
        add(Power("bless", "Bless", "😇", Tab.LIFE, 200, true))
        add(Power("curse", "Curse", "😈", Tab.LIFE, 300, true))
        add(Power("friendship", "Friendship", "💞", Tab.LIFE, 400, true))
        add(Power("spite", "Spite", "💢", Tab.LIFE, 500, true))
        add(Power("madness", "Madness", "🤪", Tab.LIFE, 300, true))
        add(Power("plague", "Plague", "☣", Tab.LIFE, 300, true))

        // ---- Creatures (spawn:<species key>)
        for (s in Sp.all) {
            add(Power("spawn:${s.key}", s.name, s.emoji, Tab.CREATURES, 140, true))
        }

        // ---- Nature & disasters
        add(Power("heat", "Heat", "🌡", Tab.NATURE, 100, true))
        add(Power("cold", "Cold", "🌬", Tab.NATURE, 100, true))
        add(Power("lightning", "Lightning", "⚡", Tab.NATURE, 250, false))
        add(Power("rain", "Rain", "🌧", Tab.NATURE, 0, false))
        add(Power("tornado", "Tornado", "🌪", Tab.NATURE, 0, false))
        add(Power("fire", "Fire", "🔥", Tab.NATURE, 100, true))
        add(Power("earthquake", "Earthquake", "🏚", Tab.NATURE, 0, false))
        add(Power("volcano", "Volcano", "🌋", Tab.NATURE, 0, false))
        add(Power("meteor", "Meteor", "☄", Tab.NATURE, 400, false))
        add(Power("acid", "Acid Rain", "🧪", Tab.NATURE, 0, false))

        // ---- Destruction
        add(Power("tnt", "TNT", "🧨", Tab.DESTRUCTION, 350, false))
        add(Power("bomb", "Bomb", "💣", Tab.DESTRUCTION, 500, false))
        add(Power("atomic", "Atomic Bomb", "☢", Tab.DESTRUCTION, 0, false))
        add(Power("napalm", "Napalm", "🛢", Tab.DESTRUCTION, 400, false))
        add(Power("blackhole", "Black Hole", "⚫", Tab.DESTRUCTION, 0, false))

        // ---- Other
        add(Power("magnet", "Magnet", "🧲", Tab.OTHER, 30, true))
        add(Power("feast", "Feast", "🍄", Tab.OTHER, 200, true))
        add(Power("finger", "Divine Finger", "👆", Tab.OTHER, 200, false))

        // ---- Civilization, magic and cultivation
        add(Power("gift_tech", "Gift Knowledge", "📜", Tab.CIVIL, 0, false))
        add(Power("era_leap", "Leap of Ages", "⏩", Tab.CIVIL, 0, false))
        add(Power("divine_tool", "Divine Tool", "🔨", Tab.CIVIL, 350, true))
        add(Power("awaken", "Awaken Chi", "🧘", Tab.CIVIL, 300, true))
        add(Power("boost_realm", "Breakthrough", "🌟", Tab.CIVIL, 500, true))
        add(Power("teach_spell", "Teach Spells", "📖", Tab.CIVIL, 350, true))
        add(Power("spirit_vein", "Spirit Vein", "💠", Tab.CIVIL, 0, false))

        // ---- Godly worldcraft: creation, restoration, judgment and cosmic control
        add(Power("genesis", "Genesis", "🌱", Tab.DIVINE, 0, false))
        add(Power("worldheart", "Awaken Worldheart", "💚", Tab.DIVINE, 0, false))
        add(Power("verdant_bloom", "Verdant Bloom", "🌳", Tab.DIVINE, 0, false))
        add(Power("celestial_blessing", "Celestial Blessing", "☀", Tab.DIVINE, 0, false))
        add(Power("abyssal_rift", "Abyssal Rift", "🕳", Tab.DIVINE, 0, false))
        add(Power("tide_surge", "Divine Tide", "🌊", Tab.DIVINE, 0, false))
        add(Power("mountain_ascension", "Mountain Ascension", "🏔", Tab.DIVINE, 0, false))
        add(Power("time_weave", "Time Weave", "⌛", Tab.DIVINE, 0, false))
        add(Power("elemental_dominion", "Elemental Dominion", "🌈", Tab.DIVINE, 0, false))
        add(Power("starfall", "Starfall", "☄", Tab.DIVINE, 0, false))
        add(Power("storm_crown", "Storm Crown", "⛈", Tab.DIVINE, 0, false))
        add(Power("divine_aegis", "Divine Aegis", "🛡", Tab.DIVINE, 0, false))
        add(Power("arcane_convergence", "Arcane Convergence", "💎", Tab.DIVINE, 0, false))
        add(Power("soul_awakening", "Soul Awakening", "✨", Tab.DIVINE, 0, false))
        add(Power("great_migration", "Great Migration", "🦬", Tab.DIVINE, 0, false))
        add(Power("tectonic_rift", "Tectonic Rift", "🌋", Tab.DIVINE, 0, false))
        add(Power("age_of_miracles", "Age of Miracles", "🌠", Tab.DIVINE, 0, false))
        add(Power("awaken_pantheon", "Awaken Pantheon", "⚜", Tab.DIVINE, 0, false))
        add(Power("summon_odin", "Summon Odin", "🧙", Tab.DIVINE, 0, false))
        add(Power("summon_thor", "Summon Thor", "⚡", Tab.DIVINE, 0, false))
        add(Power("summon_freya", "Summon Freyja", "🌺", Tab.DIVINE, 0, false))
        add(Power("near_demigod", "Awaken Near-Demigods", "✨", Tab.DIVINE, 0, false))
        add(Power("demigod_ascension", "Ascend Demigods", "👑", Tab.DIVINE, 0, false))
        add(Power("godhood_ascension", "Mortal Apotheosis", "🌟", Tab.DIVINE, 0, false))
        add(Power("godly_council", "Divine Council", "🏛", Tab.DIVINE, 0, false))
        add(Power("tower_99", "Tower of 99 Trials", "🏯", Tab.CIVIL, 0, false))
    }

    fun forTab(t: Tab): List<Power> = ALL.filter { it.tab == t }
}
