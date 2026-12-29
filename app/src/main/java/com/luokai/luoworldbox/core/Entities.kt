package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.Content
import java.io.Serializable
import java.util.Random

class Creature(
    var id: Int,
    var spId: Int,
    var x: Float,
    var y: Float,
    val male: Boolean
) : Serializable {
    val sp: Species get() = Sp.all[spId]

    var name: String = ""
    var hp: Float = Sp.all[spId].hp
    var age: Float = 0f            // years
    var lifeFactor: Float = 1f
    var hunger: Float = 0.8f       // 1 = full
    var tx: Float = 0f
    // Persistent inertial movement; zero defaults keep legacy saves stationary until AI steers them.
    var velocityX: Float = 0f
    var velocityY: Float = 0f
    var ty: Float = 0f
    var hasTarget: Boolean = false
    var think: Float = 0f
    var atkCd: Float = 0f
    var breedCd: Float = 10f
    var kingdomId: Int = -1
    var villageId: Int = -1
    var infected: Float = -1f      // seconds until turning into a zombie, -1 = healthy
    var burning: Float = 0f
    var mad: Float = 0f
    var kills: Int = 0
    var alive: Boolean = true
    var fleeing: Boolean = false
    var faceRight: Boolean = true
    // daily life of villagers
    var job: Int = 0
    var act: Int = 0
    var actTimer: Float = 0f
    var workTile: Int = -1
    var homeIdx: Int = -1
    var inside: Boolean = false
    var sleeping: Boolean = false
    var carry: Int = 0
    var carryN: Int = 1
    // 0 = on foot, 1 = early raft, 2 = sailing boat, 3 = advanced ship; old saves default to 0.
    var vesselType: Int = 0
    // civilization: skills grow from what a creature actually does
    var skill: FloatArray = FloatArray(16)
    var tool: Int = 0
    var weapon: Int = 0
    var armor: Int = 0
    var target: Int = -1             // village id to march on
    // magic
    var talent: Float = 0f
    var element: Int = -1
    var mana: Float = 0f
    var spells: Long = 0L
    // Learned sect techniques are separate from spell ownership and survive save/load.
    var cultivationTechniques: Long = 0L
    var shield: Float = 0f
    var frozen: Float = 0f
    var castCd: Float = 0f
    // cultivation
    var realm: Int = 0
    var stage: Int = 1
    var qi: Float = 0f
    var sectId: Int = -1
    var title: String = ""
    var meditating: Boolean = false
    var chase: Creature? = null
    // Permanent mastery earned by surviving trials in the Tower of 99 Trials.
    var towerPower: Float = 0f
    var towerWins: Int = 0
    var towerBestFloor: Int = 0
    // Permanent pantheon boons earned by conquering divine Tower trials.
    var divineBlessings: Long = 0L
    var divineFavor: Float = 0f
    // Persistent god-specific discipleship; Creature keeps its original serialVersionUID for old saves.
    var divinePatronId: Int = -1
    var divinePatronArchetype: String = ""
    var divineDiscipline: Float = 0f
    var divineDisciplineRank: Int = 0
    var divineTechniques: Long = 0L
    var divineTrainingClock: Float = 0f
    var divineSuccessor: Boolean = false
    var divineAscended: Boolean = false
    // Progression toward crossing the dimensional void between independent world boxes.
    var islandTravelSkill: Float = 0f
    var islandTravelCooldown: Float = 0f
    // A journey is persisted on the creature so saving mid-flight never loses the traveller.
    var islandTravelling: Boolean = false
    var islandTravelTargetId: Int = -1
    var islandTravelProgress: Float = 0f
    var islandTravelDuration: Float = 0f

    val isAdult: Boolean get() = age >= sp.adultAge
    val maxHp: Float get() = sp.hp * Math.pow(Content.REALMS[realm.coerceIn(0, 10)].powerMul.toDouble(), 0.85).toFloat() * (1f + towerPower.coerceIn(0f, 40f) * 0.025f)
    val flies: Boolean get() = sp.flies || realm >= 2
    val maxMana: Float get() = if (talent < 0.25f && realm == 0) 0f else 10f + talent * 70f + realm * 25f
    val powerMul: Float get() = Content.REALMS[realm.coerceIn(0, 10)].powerMul
    /** Deterministic body-mass estimate from species scale and life stage, in kilograms. */
    val massKg: Float get() {
        val adultBase = when (sp.kind) {
            Kind.SAPIENT -> when (sp.key) {
                "elf" -> 35f
                "orc" -> 72f
                "dwarf" -> 62f
                else -> 52f
            }
            Kind.HERBIVORE -> 24f
            Kind.CARNIVORE -> 28f
            Kind.MONSTER -> 46f
        }
        val maturity = if (sp.adultAge > 0f) (age / sp.adultAge).coerceIn(0f, 1f) else 1f
        val growth = 0.22f + 0.78f * kotlin.math.sqrt(maturity)
        return (adultBase * sp.scale * sp.scale * sp.scale * growth).coerceAtLeast(0.1f)
    }
    companion object {
        // Pinned legacy Creature UID; fields added later default safely when loading older saves.
        private const val serialVersionUID: Long = -7614730535761488645L
    }
}

class Village(val id: Int, val name: String, val speciesId: Int, var cx: Float, var cy: Float) : Serializable {
    var kingdomId: Int = -1
    val houses = ArrayList<Int>()   // tile indexes
    var food: Float = 10f
    var pop: Int = 0
    var emptyTime: Float = 0f
    var buildCd: Float = 0f
    val fields = ArrayList<Int>()   // farm tiles
    var wood: Int = 6
    var ore: Int = 0
    var tech: Int = 0               // tool level, makes work faster
    var site: Int = -1              // house under construction (tile index)
    var siteProgress: Int = 0
    var siteType: Int = -1
    // Civilization knowledge stays attached to each settlement. The first array is sized
    // for the current catalogue; the legacy long and overflow array extend older saved worlds.
    val techs: BooleanArray = BooleanArray(Content.TECHS.size)
    var techsExtra: Long = 0L
    // Nullable so Java-serialized saves written before this field existed remain compatible.
    var techsBeyond: BooleanArray? = null
    var research: Float = 0f
    var curTech: Int = -1
    var stone: Int = 0
    var metal: Int = 0
    var gold: Int = 0
    var faith: Float = 0f
    // Zero is treated as unassigned for compatibility with older serialized worlds.
    var patronDeityId: Int = -1
    val buildings = ArrayList<Building>()
    val stock = ArrayList<Int>()
    var warlike: Float = 0.5f
    var scholarly: Float = 0.5f
    var spiritual: Float = 0.5f
    var mercantile: Float = 0.5f
    var sectId: Int = -1
    var era: Int = 0
    var capacity: Int = 0
    var effects: FloatArray = FloatArray(12)
    var craftCd: Float = 0f
    var sci: Float = 0f
    var jobCount: IntArray = IntArray(16)
    var atWar: Boolean = false
    var tradeCd: Float = 0f
    // Prevents repeated colony attempts while migrants establish their new settlement.
    var expansionCd: Float = 0f

    fun knows(id: String): Boolean {
        val t = Content.techById[id] ?: return false
        if (t.index < techs.size) return techs[t.index]
        val bit = t.index - techs.size
        if (bit in 0..63) return ((techsExtra ushr bit) and 1L) != 0L
        val overflowIndex = bit - 64
        val overflow = techsBeyond ?: return false
        return overflowIndex in overflow.indices && overflow[overflowIndex]
    }

    fun setTech(index: Int, known: Boolean = true) {
        if (index < 0) return
        if (index < techs.size) { techs[index] = known; return }
        val bit = index - techs.size
        if (bit in 0..63) {
            val mask = 1L shl bit
            techsExtra = if (known) techsExtra or mask else techsExtra and mask.inv()
            return
        }
        val overflowIndex = bit - 64
        if (overflowIndex < 0) return
        var overflow = techsBeyond
        if (overflow == null || overflowIndex >= overflow.size) {
            if (!known) return
            val expanded = BooleanArray(maxOf(overflowIndex + 1, overflow?.size?.times(2) ?: 16))
            overflow?.copyInto(expanded)
            techsBeyond = expanded
            overflow = expanded
        }
        overflow!![overflowIndex] = known
    }

    fun techCount(): Int {
        var n = 0
        for (b in techs) if (b) n++
        return n + java.lang.Long.bitCount(techsExtra) + (techsBeyond?.count { it } ?: 0)
    }
    companion object {
        // Pinned to the original Village class UID so saves written before the extra bitset still load.
        private const val serialVersionUID: Long = -1280351550988699679L
    }
    var fieldCd: Float = 0f
    val radius: Float get() = 5f + Math.sqrt(houses.size.toDouble()).toFloat() * 2.2f
}

class Building(val type: Int, val x: Int, val y: Int) : Serializable {
    var level: Int = 1
    val bt get() = Content.BUILDINGS[type]
}

class Sect(val id: Int, val name: String, val villageId: Int, val element: Int, val founded: Int) : Serializable {
    var masterId: Int = -1
    var masterName: String = "-"
    var members: Int = 0
}

class SkyIsland(
    val id: Int, val cx: Float, val cy: Float, val r: Float, val alt: Float,
    val x0: Int, val y0: Int, val x1: Int, val y1: Int
) : Serializable {
    @Transient var dirty: Boolean = true
    fun bob(time: Double): Float = alt + (Math.sin(time * 0.55 + id * 1.7) * 0.22).toFloat()
}

class Kingdom(val id: Int, val name: String, val speciesId: Int, val color: Int, val founded: Int) : Serializable {
    var kingId: Int = -1
    var kingName: String = "-"
    var pop: Int = 0
    var villages: Int = 0
    var capitalId: Int = -1
}

/** Area effects: rain, acid, tornado, black hole and incoming meteors. */
class Zone(val type: Int, var x: Float, var y: Float, var r: Float, var life: Float) : Serializable {
    var vx: Float = 0f
    var vy: Float = 0f
    var maxLife: Float = life
    var owner: Int = -1

    companion object {
        const val RAIN = 0
        const val ACID = 1
        const val TORNADO = 2
        const val BLACKHOLE = 3
        const val METEOR = 4
        const val VOLCANO = 5
        const val TRIBULATION = 6
    }
}

/** Short-lived visual effects (never saved). */
class Fx(val type: Int, val x: Float, val y: Float, val life: Float, val r: Float, val color: Int = 0) {
    var t: Float = 0f
    var emitted: Boolean = false
    var landed: Boolean = false
    var x2: Float = 0f
    var y2: Float = 0f
    var element: Int = -1

    companion object {
        const val EXPLOSION = 0
        const val LIGHTNING = 1
        const val RING = 2
        const val SPAWN = 3
        const val POOF = 4
        const val QUAKE = 5
        const val CURSE = 6
        const val BOLT = 7
        const val BURST = 8
    }
}

object Act {
    const val IDLE = 0
    const val GOTO_WORK = 1
    const val WORK = 2
    const val RETURN = 3
    const val INSIDE = 4
}

object Job {
    const val NONE = 0
    const val WOOD = 1
    const val FARM = 2
    const val MINE = 3
    const val BUILD = 4
    const val HUNT = 5
    const val SMITH = 6
    const val SCHOLAR = 7
    const val SOLDIER = 8
    const val MERCHANT = 9
    const val PRIEST = 10
    const val MAGE = 11
    const val CULTIVATOR = 12
    val NAMES = arrayOf("none", "Woodcutter", "Farmer", "Miner", "Builder", "Hunter", "Smith", "Scholar", "Soldier", "Merchant", "Priest", "Mage", "Cultivator")
}

class Laws : Serializable {
    var aging = true
    var hunger = true
    var reproduction = true
    var fireSpread = true
    var wars = true
    var immortal = false
    var exploding = false
}

class AgeDef(
    val name: String,
    val blurb: String,
    val growth: Float,
    val fire: Float,
    val birth: Float
)

object WorldAges {
    val ALL = listOf(
        AgeDef("Age of Hope", "A calm beginning. Nature grows at its normal pace.", 1.0f, 1.0f, 1.0f),
        AgeDef("Age of Sun", "Scorching days. Fires spread faster and plants grow slower.", 0.7f, 1.7f, 1.0f),
        AgeDef("Age of Dark", "Dim skies. Growth slows and the dead sometimes rise.", 0.6f, 1.0f, 0.9f),
        AgeDef("Age of Tears", "Endless storms water the land. Plants thrive.", 1.6f, 0.4f, 1.0f),
        AgeDef("Age of Moon", "Quiet nights. Births become more frequent.", 1.0f, 1.0f, 1.5f),
        AgeDef("Age of Chaos", "The sky is restless. Disasters strike at random.", 1.0f, 1.2f, 1.0f),
        AgeDef("Age of Wonders", "Fortune smiles. Creatures are randomly blessed.", 1.2f, 0.8f, 1.2f)
    )
}

object Names {
    private val syl = arrayOf(
        "ith", "ar", "ea", "golf", "wo", "gul", "mar", "dik", "pel", "gen", "da", "ching", "bon", "ob",
        "kar", "tor", "vel", "zun", "ra", "mo", "sil", "ne", "bro", "han", "fey", "lor", "ul", "ke", "dru"
    )

    fun make(r: Random, parts: Int = 2 + r.nextInt(2)): String {
        val sb = StringBuilder()
        repeat(parts) { sb.append(syl[r.nextInt(syl.size)]) }
        return sb.toString().replaceFirstChar { it.uppercase() }
    }
}
