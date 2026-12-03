package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.*
import com.luokai.luoworldbox.core.Kind as CKind
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Cultivation: every creature can follow the path of qi. Qi lives in the land (mountains, ancient forests,
 * spirit veins and above all floating islands). Sapients meditate, beasts absorb it by instinct.
 * Each realm has nine stages; from Core Formation upwards a breakthrough calls down heavenly tribulation.
 */

private const val QCELL = 8

private val SECT_ADJ = arrayOf("Azure", "Crimson", "Jade", "Thunder", "Celestial", "Frost", "Verdant", "Shadow", "Golden", "Void", "Silent", "Radiant")
private val SECT_NOUN = arrayOf("Cloud", "Sword", "Lotus", "Peak", "Dragon", "Phoenix", "Mountain", "Star", "River", "Lantern", "Crane", "Tiger")
private val SECT_KIND = arrayOf("Sect", "Pavilion", "Palace", "Hall", "Order")

fun World.ensureQi() {
    if (qi.isNotEmpty()) return
    qiW = w / QCELL + 1
    val qh = h / QCELL + 1
    qiMax = FloatArray(qiW * qh)
    qi = FloatArray(qiW * qh)
    for (cy in 0 until qh) for (cx in 0 until qiW) {
        val base = qiBaseForCell(cx, cy)
        qiMax[cy * qiW + cx] = base
        qi[cy * qiW + cx] = base * 0.8f
    }
    // spirit veins: rare hot spots of energy
    val veins = max(2, w * h / 90000)
    for (k in 0 until veins) {
        val vx = rnd.nextInt(qiW); val vy = rnd.nextInt(qh)
        val r = 2 + rnd.nextInt(3)
        for (dy in -r..r) for (dx in -r..r) {
            val x = vx + dx; val y = vy + dy
            if (x < 0 || y < 0 || x >= qiW || y >= qh) continue
            val d = sqrt((dx * dx + dy * dy).toFloat())
            if (d > r) continue
            val add = 8f * (1f - d / (r + 1))
            qiMax[y * qiW + x] += add; qi[y * qiW + x] += add
        }
    }
}


private fun World.qiBaseForCell(cx: Int, cy: Int): Float {
    val x0 = min(w - 1, cx * QCELL)
    val y0 = min(h - 1, cy * QCELL)
    val x1 = min(w - 1, x0 + QCELL - 1)
    val y1 = min(h - 1, y0 + QCELL - 1)
    var total = 0f
    var count = 0
    for (y in y0..y1) for (x in x0..x1) {
        val index = y * w + x
        total += qiBaseAt(tiles[index].toInt(), cx, cy, index)
        count++
    }
    return if (count == 0) 0.3f else total / count
}

private fun World.qiBaseAt(tile: Int, cx: Int, cy: Int, index: Int): Float {
    var base = when (tile) {
        Tile.MOUNTAIN -> 3.2f; Tile.HILLS -> 2.2f; Tile.FOREST -> 1.6f; Tile.SNOW -> 1.3f; Tile.SPIRIT -> 6f
        Tile.CRYSTAL -> 9f; Tile.LAVA -> 2f; Tile.GRASS -> 0.9f; Tile.SOIL -> 0.7f; Tile.SAND -> 0.5f
        Tile.FIELD -> 0.8f; Tile.WASTE -> 0.3f; Tile.SHALLOW -> 0.4f
        Tile.SAVANNA -> 0.8f; Tile.JUNGLE -> 1.2f; Tile.SWAMP -> 0.8f; Tile.PERMAFROST -> 1.3f
        Tile.MAPLE -> 1.4f; Tile.MUSHROOM -> 1.8f; Tile.ENCHANTED -> 3.2f
        Tile.ARCANE_DESERT -> 2.4f; Tile.WASTELAND -> 0.3f; Tile.INFERNAL -> 2.6f; Tile.CORRUPTED -> 2.2f
        Tile.CELESTIAL -> 4.8f; Tile.BIRCH -> 1.5f; Tile.FLOWER -> 1.2f; Tile.CLOVER -> 1.1f
        Tile.GARLIC -> 1.0f; Tile.LEMON -> 0.9f; Tile.CANDY -> 1.0f; Tile.ROCKLANDS -> 2.5f
        Tile.PARADOX -> 3.6f; Tile.SINGULARITY -> 5.5f
        else -> 0.3f
    }
    base += BiomeSystems.qiAffinity(tile) * 1.5f
    base *= 0.6f + TileRender.hash(cx * 7, cy * 13) / 255f * 0.8f
    val sky = skyId
    if (sky != null && sky[index].toInt() != 0) base *= 4f
    return base
}

/** Recompute a qi cell after a god or player changes its biome; preserve its current charge ratio. */
fun World.refreshQiAt(x: Int, y: Int) {
    if (qi.isEmpty()) return
    val cx = (x / QCELL).coerceIn(0, qiW - 1)
    val cy = (y / QCELL).coerceIn(0, qi.size / qiW - 1)
    val index = cy * qiW + cx
    val oldMax = qiMax[index].coerceAtLeast(0.001f)
    val charge = (qi[index] / oldMax).coerceIn(0f, 1f)
    val nextMax = qiBaseForCell(cx, cy)
    qiMax[index] = nextMax
    qi[index] = nextMax * charge
}

fun World.qiAt(x: Float, y: Float): Float {
    if (qi.isEmpty()) ensureQi()
    val cx = (x.toInt() / QCELL).coerceIn(0, qiW - 1)
    val cy = (y.toInt() / QCELL).coerceIn(0, qi.size / qiW - 1)
    return qi[cy * qiW + cx]
}

fun World.qiMaxAt(x: Float, y: Float): Float {
    if (qi.isEmpty()) ensureQi()
    val cx = (x.toInt() / QCELL).coerceIn(0, qiW - 1)
    val cy = (y.toInt() / QCELL).coerceIn(0, qi.size / qiW - 1)
    return qiMax[cy * qiW + cx]
}

fun World.qiTake(x: Float, y: Float, amount: Float) {
    if (qi.isEmpty()) return
    val cx = (x.toInt() / QCELL).coerceIn(0, qiW - 1)
    val cy = (y.toInt() / QCELL).coerceIn(0, qi.size / qiW - 1)
    val i = cy * qiW + cx
    qi[i] = max(0f, qi[i] - amount)
}

fun World.qiAdd(x: Float, y: Float, amount: Float) {
    if (qi.isEmpty()) ensureQi()
    val cx = (x.toInt() / QCELL).coerceIn(0, qiW - 1)
    val cy = (y.toInt() / QCELL).coerceIn(0, qi.size / qiW - 1)
    val i = cy * qiW + cx
    qiMax[i] += amount; qi[i] += amount
}

/** the land breathes: spent energy flows back */
fun World.civQiTick() {
    if (qi.isEmpty()) { ensureQi(); return }
    for (i in qi.indices) qi[i] += (qiMax[i] - qi[i]) * 0.03f
}

fun qiNeed(realm: Int, stage: Int): Float = 30f * Math.pow(1.75, realm.toDouble()).toFloat() * (1f + 0.3f * (stage - 1))

private val BEAST_TITLES = arrayOf("", "Spirit ", "Spirit ", "Mystic ", "Mystic ", "Celestial ", "Celestial ", "Divine ", "Divine ", "Sovereign ", "Sovereign ")

fun World.civAwaken(c: Creature) {
    if (c.realm > 0) return
    c.realm = 1; c.stage = 1; c.qi = 0f
    if (c.sp.kind == CKind.SAPIENT) { if (c.talent > 0.6f) log("${c.name} awakened the path of cultivation") }
    else { beastsAwakened++; if (beastsAwakened <= 6 || c.talent > 0.85f) log("A ${c.sp.name.lowercase()} has awakened as a spirit beast") }
    civBeastSpells(c)
    fxs().add(Fx(Fx.RING, c.x, c.y, 1.2f, 3f, 0xFF000000.toInt() or Content.REALMS[1].color))
}

fun World.gainQi(c: Creature, amount: Float) {
    if (c.realm <= 0 || amount <= 0f) return
    c.qi += amount
    var guard = 0
    while (guard < 8) {
        guard++
        val need = qiNeed(c.realm, c.stage)
        if (c.qi < need) return
        if (c.stage < 9) {
            c.qi -= need; c.stage++
            if (c.realm >= 2 && c.sp.kind == CKind.SAPIENT && c.stage == 9) fxs().add(Fx(Fx.RING, c.x, c.y, 0.9f, 2f, 0xFF000000.toInt() or Content.REALMS[c.realm].color))
        } else {
            if (c.realm >= 10) { c.qi = 0f; return }
            if (c.realm + 1 < 3) { c.qi -= need; promote(c); } else startTribulation(c)
            return
        }
    }
}

fun World.promote(c: Creature) {
    c.realm = min(10, c.realm + 1)
    c.stage = 1
    c.qi = 0f
    c.hp = c.maxHp
    c.mana = c.maxMana
    if (c.sp.kind != CKind.SAPIENT) c.title = BEAST_TITLES[c.realm.coerceIn(0, 10)]
    civBeastSpells(c)
    val col = 0xFF000000.toInt() or Content.REALMS[c.realm].color
    fxs().add(Fx(Fx.RING, c.x, c.y, 1.4f, 4f + c.realm, col))
    fxs().add(Fx(Fx.BURST, c.x, c.y, 1.2f, 2f + c.realm * 0.5f, col))
    sound("bless")
    if (c.realm >= 3) log("${if (c.name.isEmpty()) "A ${c.sp.name.lowercase()}" else c.name} reached the ${Content.REALMS[c.realm].name} realm")
    if (c.realm >= 10) {
        log("${if (c.name.isEmpty()) "A ${c.sp.name.lowercase()}" else c.name} ascended to immortality")
        fxs().add(Fx(Fx.LIGHTNING, c.x, c.y, 0.6f, 0f, 0xFFFFF0A0.toInt()))
        c.alive = false
    }
}

fun World.startTribulation(c: Creature) {
    for (z in zones) if (z.type == Zone.TRIBULATION && z.owner == c.id) return
    val bolts = max(3, c.realm)
    val z = Zone(Zone.TRIBULATION, c.x, c.y, 7f, bolts * 1.7f + 1.8f)
    z.owner = c.id
    z.vy = 1.8f
    zones.add(z)
    c.hasTarget = false; c.act = Act.IDLE; c.chase = null; c.think = 5f
    val trial = TribulationSystems.forElement(c.element)
    log("${if (c.name.isEmpty()) "A ${c.sp.name.lowercase()}" else c.name} faces the ${trial.name} heavenly tribulation!")
    sound("boom")
}

fun World.tribulationTick(z: Zone, dt: Float) {
    var c: Creature? = null
    for (o in creatures) if (o.id == z.owner && o.alive) { c = o; break }
    if (c == null) { z.life = 0f; return }
    z.x = c.x; z.y = c.y
    c.hasTarget = false; c.chase = null; c.think = 1f
    z.vy -= dt
    if (z.vy <= 0f && z.life > 0.6f) {
        z.vy = 1.7f
        val trial = TribulationSystems.forElement(c.element)
        val f = Fx(Fx.LIGHTNING, c.x, c.y, 0.5f, 0f, 0xFF000000.toInt() or trial.color)
        fxs().add(f)
        sound("zap")
        val village = villageById(c.villageId)
        val observatory = village?.buildings?.any { it.bt.id == "tribulation_observatory" } == true
        val dmg = c.maxHp * (0.10f + 0.012f * c.realm) / (1f + c.talent * 1.5f) *
            SkillTracks.tribulationDamageMultiplier(c.skill[SkillTracks.TRIBULATION_WILL]) *
            TechniqueSystems.tribulationMultiplier(c) * TribulationSystems.damageMultiplier(trial, observatory)
        var take = dmg
        if (c.shield > 0f) { val a = min(c.shield, take); c.shield -= a; take -= a }
        c.hp -= take
        c.mana = c.maxMana
        c.burning = max(c.burning, trial.burnSeconds)
        c.frozen = max(c.frozen, trial.freezeSeconds)
        c.qi = max(0f, c.qi - c.maxHp * trial.qiDrainFraction)
        c.mana = max(0f, c.mana - c.maxMana * trial.manaDrainFraction)
        if (c.hp <= 0f) {
            log("${if (c.name.isEmpty()) "A ${c.sp.name.lowercase()}" else c.name} was destroyed by the tribulation")
            kill(c)
            z.life = 0f
            return
        }
        c.hp = min(c.maxHp, c.hp + c.maxHp * (0.03f + trial.recoveryFraction))
    }
    if (z.life <= dt) {
        // survived every bolt
        c.qi = 0f
        c.skill[SkillTracks.TRIBULATION_WILL] = min(300f, c.skill[SkillTracks.TRIBULATION_WILL] + 2f + c.realm * 0.5f)
        promote(c)
    }
}

/** A cultivator's meditation session (a job work cycle). */
fun World.civCultivateSession(c: Creature, v: Village) {
    val local = qiAt(c.x, c.y)
    var sectBonus = 1f
    if (v.sectId >= 0) { c.sectId = v.sectId; sectBonus = 1.2f }
    var gain = (6f + c.talent * 14f) * (0.4f + local * 0.35f) * (1f + v.effects[FX_QI] * 0.12f) * sectBonus
    val terrain = tileAt(c.x.toInt().coerceIn(0, w - 1), c.y.toInt().coerceIn(0, h - 1))
    gain *= SubspeciesSystems.qiMultiplier(this, c.id, terrain)
    gain *= DistrictSystems.cultivationMultiplier(v.effects[FX_QI], v.effects[FX_INSIGHT])
    gain *= SkillTracks.daoGainMultiplier(c.skill[SkillTracks.DAO_INSIGHT])
    gain *= TechniqueSystems.qiMultiplier(c)
    gain *= (1f + Items.power(c.tool) / 14f) * 4f
    qiTake(c.x, c.y, gain * 0.05f)
    if (c.realm == 0) {
        if (rnd.nextFloat() < 0.03f + c.talent * 0.25f) civAwaken(c)
    } else gainQi(c, gain)
    c.skill[Job.CULTIVATOR] = min(300f, c.skill[Job.CULTIVATOR] + 0.5f)
    c.skill[SkillTracks.DAO_INSIGHT] = min(300f, c.skill[SkillTracks.DAO_INSIGHT] + 0.35f + c.talent * 0.1f + DistrictSystems.insightTrainingBonus(v.effects[FX_INSIGHT]))
    studySectTechnique(c, v)
}

/** once per second for every creature that is cultivating or could start */
fun World.cultTick(c: Creature) {
    val beast = c.sp.kind != CKind.SAPIENT && c.sp.kind != CKind.MONSTER
    if (c.realm == 0) {
        if (beast && c.isAdult && c.talent > 0.4f && qiMaxAt(c.x, c.y) >= 2.2f && rnd.nextFloat() < 0.006f) civAwaken(c)
        return
    }
    val local = qiAt(c.x, c.y)
    val k = if (c.sp.kind == CKind.SAPIENT) 0.15f else 0.5f
    val terrain = tileAt(c.x.toInt().coerceIn(0, w - 1), c.y.toInt().coerceIn(0, h - 1))
    val village = villageById(c.villageId)
    val districtQi = village?.effects?.getOrNull(FX_QI) ?: 0f
    val districtInsight = village?.effects?.getOrNull(FX_INSIGHT) ?: 0f
    val gain = k * (0.5f + c.talent) * (0.3f + local * 0.3f) *
        (1f + c.realm * 0.2f) * SubspeciesSystems.qiMultiplier(this, c.id, terrain) *
        DistrictSystems.cultivationMultiplier(districtQi, districtInsight) * TechniqueSystems.qiMultiplier(c)
    if (gain > 0f) { qiTake(c.x, c.y, gain * 0.05f); gainQi(c, gain) }
}

fun World.civFoundSect(v: Village) {
    if (v.sectId >= 0) return
    val name = "${SECT_ADJ[rnd.nextInt(SECT_ADJ.size)]} ${SECT_NOUN[rnd.nextInt(SECT_NOUN.size)]} ${SECT_KIND[rnd.nextInt(SECT_KIND.size)]}"
    var el = rnd.nextInt(Content.ELEMENTS.size)
    var best = -1
    for (c in creatures) if (c.alive && c.villageId == v.id && c.realm > best && c.element >= 0) { best = c.realm; el = c.element }
    val s = Sect(nextSectId++, name, v.id, el, year)
    sects.add(s)
    v.sectId = s.id
    for (c in creatures) if (c.alive && c.villageId == v.id && (c.realm > 0 || c.job == Job.CULTIVATOR)) c.sectId = s.id
    log("The $name was founded in ${v.name}")
}

fun World.updateSects() {
    val it = sects.iterator()
    for (s in sects) { s.members = 0; s.masterId = -1; s.masterName = "-" }
    var bestRealm = HashMap<Int, Int>()
    for (c in creatures) {
        if (!c.alive || c.sectId < 0) continue
        val s = sects.firstOrNull { it.id == c.sectId } ?: continue
        s.members++
        val br = bestRealm[s.id] ?: -1
        if (c.realm * 10 + c.stage > br) { bestRealm[s.id] = c.realm * 10 + c.stage; s.masterId = c.id; s.masterName = c.name }
    }
}
