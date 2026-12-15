package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.*
import com.luokai.luoworldbox.core.Kind as CKind
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Civilization simulation: technologies, building planning and construction, jobs, crafting and equipment.
 * Everything is an extension of World so that World.kt only needs small hooks.
 */

// effect vector indexes
const val FX_SCI = 0; const val FX_FOOD = 1; const val FX_WOOD = 2; const val FX_ORE = 3; const val FX_DEF = 4
const val FX_FAITH = 5; const val FX_TRADE = 6; const val FX_QI = 7; const val FX_MANA = 8; const val FX_HAPPY = 9; const val FX_CRAFT = 10; const val FX_INSIGHT = 11

private val START_TECHS = listOf("fire", "shelter", "language", "gathering", "stone_tools", "wooden_tools")

val STYLE_OF_SPECIES = mapOf("human" to 0, "elf" to 1, "orc" to 2, "dwarf" to 3)

fun World.styleOf(v: Village): Int = STYLE_OF_SPECIES[Sp.all[v.speciesId].key] ?: 0

// ------------------------------------------------------------------ village set-up
fun World.civInit(v: Village) {
    for (id in START_TECHS) v.setTech(Content.techById[id]!!.index)
    val key = Sp.all[v.speciesId].key
    var wl = 0.5f; var sc = 0.5f; var sp = 0.5f; var me = 0.5f
    when (key) {
        "elf" -> { sp = 0.75f; sc = 0.6f; wl = 0.3f }
        "orc" -> { wl = 0.8f; me = 0.3f; sp = 0.4f }
        "dwarf" -> { sc = 0.55f; me = 0.65f; wl = 0.55f }
        else -> { me = 0.6f; sc = 0.55f }
    }
    fun j() = (rnd.nextFloat() - 0.5f) * 0.3f
    v.warlike = (wl + j()).coerceIn(0.05f, 0.95f); v.scholarly = (sc + j()).coerceIn(0.05f, 0.95f)
    v.spiritual = (sp + j()).coerceIn(0.05f, 0.95f); v.mercantile = (me + j()).coerceIn(0.05f, 0.95f)
    civRecompute(v)
}

fun World.civRecompute(v: Village) {
    java.util.Arrays.fill(v.effects, 0f)
    var cap = 0
    for (b in v.buildings) {
        val t = b.bt
        cap += t.cap
        for (i in t.fxv.indices) v.effects[i] += t.fxv[i] * (1f + 0.15f * (b.level - 1))
    }
    DistrictSystems.apply(v.buildings, v.effects)
    v.capacity = cap
    var e = 0
    for (t in Content.TECHS) if (v.knows(t.id) && t.era > e) e = t.era
    v.era = e
}

// ------------------------------------------------------------------ technology
private fun flavorWeight(v: Village, id: String): Float = KnowledgeSystems.priorityWeight(v, id)

fun World.civChooseTech(v: Village): Int {
    var best = -1
    var bestScore = -1f
    for (t in Content.TECHS) {
        if (v.knows(t.id)) continue
        var ok = true
        for (p in t.prereq) if (!v.knows(p)) { ok = false; break }
        if (!ok) continue
        val score = flavorWeight(v, t.id) * KnowledgeSystems.buildingAffinity(v, t.id) / t.cost * (0.6f + rnd.nextFloat() * 0.8f)
        if (score > bestScore) { bestScore = score; best = t.index }
    }
    return best
}

fun World.civLearn(v: Village, t: Tech, credit: Boolean) {
    if (v.knows(t.id)) return
    val oldEra = v.era
    v.setTech(t.index)
    civRecompute(v)
    if (credit && (t.index >= discovered.size || !discovered[t.index])) {
        if (t.index < discovered.size) discovered[t.index] = true
        log("${v.name} discovered ${t.name}")
    }
    if (v.era > oldEra && !eraFirst[v.era]) {
        eraFirst[v.era] = true
        log("${v.name} has entered the ${Content.ERAS[v.era].name}!")
        fxs().add(Fx(Fx.RING, v.cx, v.cy, 1.6f, 9f, 0xFF000000.toInt() or Content.ERAS[v.era].color))
        sound("bless")
    }
}

fun World.civResearch(v: Village, dt: Float) {
    val baseScience = 0.04f * v.pop * (0.6f + v.scholarly) + v.effects[FX_SCI] * 0.8f
    v.sci = baseScience * DistrictSystems.researchMultiplier(v.effects[FX_INSIGHT]) * KnowledgeSystems.institutionalResearchMultiplier(v)
    v.research += v.sci * dt
    if (v.curTech < 0) { v.curTech = civChooseTech(v); if (v.curTech < 0) return }
    val t = Content.TECHS[v.curTech]
    if (v.research >= t.cost) {
        v.research -= t.cost
        v.curTech = -1
        civLearn(v, t, true)
    }
}

/** Neighbouring villages of one kingdom slowly share what they know. */
fun World.civShare() {
    for (v in villages) {
        val other = villages.filter { it !== v && it.kingdomId == v.kingdomId }.let { l -> if (l.isEmpty()) null else l[rnd.nextInt(l.size)] } ?: continue
        if (rnd.nextFloat() > 0.35f) continue
        for (t in Content.TECHS) {
            if (!other.knows(t.id) || v.knows(t.id)) continue
            var ok = true
            for (p in t.prereq) if (!v.knows(p)) { ok = false; break }
            if (ok) { civLearn(v, t, false); break }
        }
    }
}

// ------------------------------------------------------------------ buildings
fun World.civDoor(v: Village, anchor: Int): FloatArray {
    val ax = anchor % w
    val ay = anchor / w
    var bw = 1; var bh = 1
    for (b in v.buildings) if (b.x == ax && b.y == ay) { bw = b.bt.w; bh = b.bt.h; break }
    return floatArrayOf(ax + bw / 2f, ay + bh - 0.05f)
}

fun World.buildingOf(v: Village, tile: Int): Building? {
    val tx = tile % w
    val ty = tile / w
    for (b in v.buildings) {
        val t = b.bt
        if (tx >= b.x && tx < b.x + t.w && ty >= b.y && ty < b.y + t.h) return b
    }
    return null
}

private val BUILDABLE = setOf(Tile.GRASS, Tile.SOIL, Tile.SAND, Tile.SPIRIT, Tile.WASTE)

private fun World.footprintFree(x0: Int, y0: Int, bw: Int, bh: Int, allowRock: Boolean, v: Village): Boolean {
    for (yy in y0 - 1..y0 + bh) for (xx in x0 - 1..x0 + bw) {
        if (!inBounds(xx, yy)) return false
        val i = yy * w + xx
        val inside = xx in x0 until x0 + bw && yy in y0 until y0 + bh
        if (bld[i] != 0) return false
        if (v.site >= 0 && v.siteType >= 0) {
            val st = Content.BUILDINGS[v.siteType]
            val sx = v.site % w; val sy = v.site / w
            if (xx in sx - 1..sx + st.w && yy in sy - 1..sy + st.h) return false
        }
        if (inside) {
            val t = tiles[i].toInt()
            if (fire[i].toInt() != 0) return false
            if (!(t in BUILDABLE || (allowRock && (t == Tile.HILLS)))) return false
        }
    }
    return true
}

private fun World.defensiveStructureSpot(v: Village, bt: BType): Int {
    val isGate = bt.id == "city_gate"
    val isWall = bt.id == "palisade" || bt.id == "stone_wall"
    if (!isGate && !isWall) return -1
    // A compact, persistent perimeter grows with the settlement but does not chase
    // every new house. Leave one southern entrance for a gate instead of sealing it.
    val radius = SettlementSystems.defensivePerimeterRadius(v.radius)
    val segments = 32
    val gateAngle = Math.PI.toFloat() / 2f
    if (isGate && v.buildings.any { it.bt.id == "city_gate" }) return -1
    for (step in 0 until segments) {
        val angle = step * (2f * Math.PI.toFloat() / segments)
        val angleDelta = kotlin.math.abs(angle - gateAngle).let { minOf(it, 2f * Math.PI.toFloat() - it) }
        if (isWall && SettlementSystems.isGateApproach(angle)) continue
        if (isGate && !SettlementSystems.isGateApproach(angle)) continue
        val x = kotlin.math.round(v.cx + kotlin.math.cos(angle) * radius).toInt()
        val y = kotlin.math.round(v.cy + kotlin.math.sin(angle) * radius).toInt()
        if (!inBounds(x, y)) continue
        val index = y * w + x
        if (bld[index] != 0 || fire[index].toInt() != 0) continue
        val terrain = tiles[index].toInt()
        if (terrain !in BUILDABLE) continue
        return index
    }
    return -1
}

fun World.civFindSpot(v: Village, bt: BType): Int {
    if (bt.id == "palisade" || bt.id == "stone_wall" || bt.id == "city_gate") {
        return defensiveStructureSpot(v, bt)
    }
    val coastal = bt.arch.startsWith("dock")
    val rocky = bt.arch.startsWith("mine") || bt.id == "quarry"
    val tries = if (coastal || rocky) 120 else 40
    val organicReach = v.radius * 0.9f + 4f + v.buildings.size * 0.3f
    val reach = if (coastal || rocky) 34f else minOf(SettlementSystems.footprintLimit(v.era, v.buildings.size), organicReach)
    var fallback = -1
    var best = -1
    var bestScore = 0f
    for (k in 0 until tries) {
        val ang = rnd.nextFloat() * 6.2831855f
        val d = 2f + sqrt(rnd.nextFloat()) * reach
        val x0 = (v.cx + cos(ang) * d).toInt() - bt.w / 2
        val y0 = (v.cy + sin(ang) * d).toInt() - bt.h / 2
        if (!footprintFree(x0, y0, bt.w, bt.h, rocky, v)) continue
        if (coastal) {
            var wet = false
            for (yy in y0 - 2..y0 + bt.h + 1) for (xx in x0 - 2..x0 + bt.w + 1) if (inBounds(xx, yy) && Tile.isWater(tiles[yy * w + xx].toInt())) wet = true
            if (!wet) continue
        }
        if (rocky) {
            var rock = false
            for (yy in y0 - 2..y0 + bt.h + 1) for (xx in x0 - 2..x0 + bt.w + 1) if (inBounds(xx, yy)) { val t = tiles[yy * w + xx].toInt(); if (t == Tile.HILLS || t == Tile.MOUNTAIN) rock = true }
            if (!rock) continue
        }
        val anchor = y0 * w + x0
        if (fallback < 0) fallback = anchor
        val score = DistrictSystems.placementScore(bt, x0, y0, v.buildings)
        if (score > bestScore) { bestScore = score; best = anchor }
    }
    return if (best >= 0) best else fallback
}

private fun World.countOf(v: Village, type: Int): Int { var n = 0; for (b in v.buildings) if (b.type == type) n++; return n }

private fun maxCount(bt: BType): Int = when {
    bt.cat == "housing" -> 999
    bt.id == "palisade" || bt.id == "stone_wall" -> 31
    bt.id == "city_gate" -> 1
    bt.id == "watchtower" -> 4
    bt.id == "market_stall" || bt.id == "farm_barn" || bt.id == "lumber_camp" -> 3
    bt.cost >= 30 -> 1
    bt.cost >= 12 -> 2
    else -> 3
}

fun World.civPlan(v: Village) {
    if (v.site >= 0 || v.buildCd > 0f) return
    val crowded = v.pop + 3 > v.capacity
    val known = ArrayList<BType>()
    for (bt in Content.BUILDINGS) if (v.knows(bt.tech)) known.add(bt)
    val ranked = ArrayList<Pair<Float, BType>>()
    if (crowded) {
        val homes = known.filter { it.housing }.sortedByDescending { it.cap }
        for ((i, bt) in homes.withIndex()) ranked.add(Pair(100f - i * 5f + rnd.nextFloat(), bt))
    } else {
        for (bt in known) {
            if (bt.housing) continue
            val n = countOf(v, bt.index)
            if (n >= maxCount(bt)) continue
            if (v.pop < bt.cost / 3) continue
            var wgt = when (bt.cat) {
                "food" -> 1.0f
                "industry" -> 0.8f
                "military" -> 0.4f + v.warlike * 0.8f + (if (v.atWar) 1.2f else 0f)
                "knowledge" -> 0.6f + v.scholarly
                "religion" -> 0.4f + v.spiritual
                "trade" -> 0.5f + v.mercantile
                "cultivation" -> 0.4f + v.spiritual * 1.6f
                "magic" -> 0.3f + v.scholarly * 1.4f
                else -> 0.5f
            }
            wgt *= 1f / (1f + n)
            wgt *= (1.3f - min(1f, bt.cost / 90f))
            // Defensive planning is driven by settlement size, military pressure and
            // available technology; wall segments are deliberately built one by one.
            val palisades = countOf(v, Content.buildingById["palisade"]?.index ?: -1)
            val stoneWalls = countOf(v, Content.buildingById["stone_wall"]?.index ?: -1)
            val gates = countOf(v, Content.buildingById["city_gate"]?.index ?: -1)
            val towers = countOf(v, Content.buildingById["watchtower"]?.index ?: -1)
            when (bt.id) {
                "palisade" -> if (v.pop >= 8 && palisades < 31) wgt += 1.15f + v.warlike * 0.45f
                "stone_wall" -> if (v.pop >= 14 && stoneWalls < 31) wgt += 1.35f + v.warlike * 0.55f
                "city_gate" -> if (v.pop >= 10 && stoneWalls >= 4 && gates == 0) wgt += 2.0f
                "watchtower" -> if (v.pop >= 12 && towers < 4) wgt += 0.65f + v.warlike * 0.35f
            }
            wgt *= 0.7f + rnd.nextFloat() * 0.6f
            ranked.add(Pair(wgt, bt))
        }
        ranked.sortByDescending { it.first }
    }
    // take the best idea that actually fits somewhere
    var tries = 0
    for ((_, bt) in ranked) {
        if (tries++ >= 5) break
        val spot = civFindSpot(v, bt)
        if (spot >= 0) { v.site = spot; v.siteType = bt.index; v.siteProgress = 0; return }
    }
    v.buildCd = 5f
}

/** resource a building is raised from: 0 wood, 1 stone, 2 metal */
fun matFor(bt: BType): Int {
    val era = Content.techById[bt.tech]?.era ?: 0
    return if (era <= 3) 0 else if (era <= 7) 1 else 2
}

fun World.civPlaceNow(v: Village, bt: BType, anchor: Int): Building? {
    val x0 = anchor % w
    val y0 = anchor / w
    for (yy in y0 until y0 + bt.h) for (xx in x0 until x0 + bt.w) {
        if (!inBounds(xx, yy)) return null
        if (bld[yy * w + xx] != 0) return null
    }
    for (yy in y0 until y0 + bt.h) for (xx in x0 until x0 + bt.w) bld[yy * w + xx] = v.id + 1
    val b = Building(bt.index, x0, y0)
    v.buildings.add(b)
    if (bt.housing) v.houses.add(anchor)
    civRecompute(v)
    return b
}

fun World.civCompleteSite(v: Village) {
    val bt = Content.BUILDINGS[v.siteType]
    val anchor = v.site
    v.site = -1; v.siteType = -1; v.siteProgress = 0
    val b = civPlaceNow(v, bt, anchor) ?: return
    if (bt.cost >= 22) log("${v.name} built a ${bt.name}")
    if (bt.id == "sect_hall") civFoundSect(v)
    if (bt.housing) {
        // retire the smallest old home once there is plenty of room
        if (v.capacity > v.pop + 14) {
            val old = v.buildings.filter { it.bt.housing && it.bt.cap * 3 <= bt.cap }.minByOrNull { it.bt.cap }
            if (old != null) civDemolish(v, old)
        }
    }
    sound("pop")
}

fun World.civDemolish(v: Village, b: Building) {
    val t = b.bt
    for (yy in b.y until b.y + t.h) for (xx in b.x until b.x + t.w) if (inBounds(xx, yy)) bld[yy * w + xx] = 0
    v.buildings.remove(b)
    val anchor = b.y * w + b.x
    v.houses.remove(anchor)
    for (c in creatures) if (c.homeIdx == anchor) {
        c.homeIdx = -1
        if (c.inside) { c.inside = false; c.act = Act.IDLE; c.sleeping = false }
    }
    civRecompute(v)
}

fun World.findBuildingWith(v: Village, fx: Int): Building? {
    var pick: Building? = null
    var n = 0
    for (b in v.buildings) if (b.bt.fxv[fx] > 0f) { n++; if (rnd.nextInt(n) == 0) pick = b }
    return pick
}

// ------------------------------------------------------------------ jobs
private val AFFINITY: Map<String, Map<Int, Float>> = mapOf(
    "elf" to mapOf(Job.MAGE to 1.7f, Job.CULTIVATOR to 1.5f, Job.FARM to 1.2f, Job.SOLDIER to 0.6f),
    "orc" to mapOf(Job.SOLDIER to 1.6f, Job.MINE to 1.2f, Job.SCHOLAR to 0.6f),
    "dwarf" to mapOf(Job.MINE to 1.6f, Job.SMITH to 1.9f, Job.BUILD to 1.3f),
    "human" to mapOf(Job.MERCHANT to 1.3f, Job.SCHOLAR to 1.2f)
)

fun World.civPickJob(c: Creature, v: Village): Int {
    // finished houses need builders, and builders need materials
    if (v.site >= 0 && v.siteType >= 0) {
        val m = matFor(Content.BUILDINGS[v.siteType])
        val have = if (m == 0) v.wood else if (m == 1) v.stone else v.metal
        if (SettlementSystems.shouldAssignHousingBuilder(c.id, v.pop, v.jobCount[Job.BUILD])) return if (have >= 1) Job.BUILD else (if (m == 0) Job.WOOD else Job.MINE)
    }
    if (c.job != 0 && c.job != Job.BUILD && rnd.nextFloat() < 0.65f && jobAvailable(v, c, c.job)) return c.job
    val wts = FloatArray(13)
    // Workers respond to population-scaled reserves, so shortages redirect labor automatically.
    val foodReserve = (25 + v.pop).coerceAtMost(1200)
    val woodReserve = (10 + v.pop / 4).coerceAtMost(320)
    val stoneReserve = (10 + v.pop / 6).coerceAtMost(220)
    wts[Job.WOOD] = (if (v.wood > 200) 0.25f else 1.0f) *
        SettlementSystems.marketWorkMultiplier(v.wood, woodReserve)
    wts[Job.FARM] = if (v.fields.isNotEmpty()) {
        (if (v.food < foodReserve) 1.5f else 0.3f) *
            SettlementSystems.marketWorkMultiplier(v.food.toInt(), foodReserve)
    } else 0f
    wts[Job.MINE] = (if (v.stone > 200) 0.25f else 0.6f + (if (v.stone < 10) 0.8f else 0f)) *
        SettlementSystems.marketWorkMultiplier(v.stone, stoneReserve)
    wts[Job.HUNT] = (0.5f + (if (v.food < 10f) 1f else 0f)) *
        SettlementSystems.marketWorkMultiplier(v.food.toInt(), foodReserve)
    if (v.effects[FX_CRAFT] > 0f) wts[Job.SMITH] = 0.7f + v.warlike * 0.4f + (if (v.stock.size < 6) 0.8f else 0f)
    if (v.knows("writing")) wts[Job.SCHOLAR] = 0.4f + v.scholarly + min(2f, v.effects[FX_SCI] * 0.1f)
    if (v.knows("spears")) wts[Job.SOLDIER] = 0.2f + v.warlike * 1.5f + (if (v.atWar) 2.0f else 0f) + v.effects[FX_DEF] * 0.05f
    if (v.knows("trade") && v.effects[FX_TRADE] > 0f) wts[Job.MERCHANT] = 0.3f + v.mercantile
    if (v.knows("ritual") && v.effects[FX_FAITH] > 0f) wts[Job.PRIEST] = 0.2f + v.spiritual * 0.8f
    if (v.knows("arcane_theory") && c.talent >= 0.3f) wts[Job.MAGE] = 0.5f + c.talent * 2f + v.effects[FX_MANA] * 0.2f
    if (v.knows("meditation") && (c.talent > 0.15f || c.realm > 0)) wts[Job.CULTIVATOR] = 0.4f + c.talent * 2.5f + c.realm * 1.5f + v.spiritual
    val aff = AFFINITY[c.sp.key]
    var total = 0f
    for (j in 1..12) {
        if (wts[j] <= 0f) continue
        wts[j] *= (1f + c.skill[j] / 40f) * (aff?.get(j) ?: 1f)
        total += wts[j]
    }
    if (total <= 0f) return Job.WOOD
    var r = rnd.nextFloat() * total
    for (j in 1..12) { if (wts[j] <= 0f) continue; r -= wts[j]; if (r <= 0f) return j }
    return Job.WOOD
}

private fun World.jobAvailable(v: Village, c: Creature, job: Int): Boolean = when (job) {
    Job.FARM -> v.fields.isNotEmpty()
    Job.SMITH -> v.effects[FX_CRAFT] > 0f
    Job.SCHOLAR -> v.knows("writing")
    Job.SOLDIER -> v.knows("spears")
    Job.MERCHANT -> v.knows("trade") && v.effects[FX_TRADE] > 0f
    Job.PRIEST -> v.effects[FX_FAITH] > 0f
    Job.MAGE -> v.knows("arcane_theory") && c.talent >= 0.3f
    Job.CULTIVATOR -> v.knows("meditation")
    else -> true
}

private fun World.findNear(v: Village, radius: Float, tries: Int, pred: (Int) -> Boolean): Int {
    for (k in 0 until tries) {
        val ang = rnd.nextFloat() * 6.2831855f
        val d = sqrt(rnd.nextFloat()) * radius
        val x = (v.cx + cos(ang) * d).toInt()
        val y = (v.cy + sin(ang) * d).toInt()
        if (!inBounds(x, y)) continue
        val i = y * w + x
        if (pred(i)) return i
    }
    return -1
}

/** Returns true if the creature now has somewhere to go and something to do. */
fun World.civStartJob(c: Creature, v: Village, job: Int): Boolean {
    if (c.tool != 0 && Items.kindOf(c.tool).job != job) { if (v.stock.size < 60) v.stock.add(c.tool); c.tool = 0 }
    var tile = -1
    var sx = 0f; var sy = 0f
    var standOnTile = true
    when (job) {
        Job.WOOD -> {
            tile = findNear(v, 18f, 14) { tiles[it].toInt() == Tile.FOREST && fire[it].toInt() == 0 }
            if (tile < 0) tile = findNear(v, 34f, 22) { tiles[it].toInt() == Tile.FOREST && fire[it].toInt() == 0 }
        }
        Job.FARM -> if (v.fields.isNotEmpty()) tile = v.fields[rnd.nextInt(v.fields.size)]
        Job.MINE -> tile = findNear(v, 40f, 30) {
            val t = tiles[it].toInt()
            (t == Tile.HILLS || t == Tile.MOUNTAIN) && (ore[it].toInt() != 0 || rnd.nextFloat() < 0.25f)
        }
        Job.BUILD -> tile = v.site
        Job.HUNT -> {
            val prey = nearest(c.x, c.y, 16f, c) { it.sp.kind == CKind.HERBIVORE && it.sp !== Sp.DOG }
            if (prey != null) { c.chase = prey; c.job = Job.HUNT; return true }
            return false
        }
        Job.SMITH, Job.SCHOLAR, Job.PRIEST, Job.MAGE -> {
            val fx = when (job) { Job.SMITH -> FX_CRAFT; Job.SCHOLAR -> FX_SCI; Job.PRIEST -> FX_FAITH; else -> FX_MANA }
            val b = findBuildingWith(v, fx)
            if (b != null) {
                val a = b.y * w + b.x
                val d = civDoor(v, a)
                tile = a; sx = d[0]; sy = d[1]; standOnTile = false
            } else if (job == Job.SCHOLAR || job == Job.MAGE) {
                tile = (v.cy.toInt().coerceIn(0, h - 1)) * w + v.cx.toInt().coerceIn(0, w - 1); sx = v.cx; sy = v.cy; standOnTile = false
            } else return false
        }
        Job.CULTIVATOR -> {
            val b = findBuildingWith(v, FX_QI)
            if (b != null) {
                val d = civDoor(v, b.y * w + b.x)
                tile = b.y * w + b.x; sx = d[0]; sy = d[1]; standOnTile = false
            } else {
                // otherwise the richest patch of spirit energy nearby
                var bestQ = -1f
                for (k in 0 until 10) {
                    val ang = rnd.nextFloat() * 6.2831855f
                    val d = rnd.nextFloat() * 24f
                    val x = (v.cx + cos(ang) * d).toInt(); val y = (v.cy + sin(ang) * d).toInt()
                    if (!inBounds(x, y)) continue
                    val t = tiles[y * w + x].toInt()
                    if (t == Tile.DEEP || t == Tile.MOUNTAIN || t == Tile.LAVA || t == Tile.CRYSTAL) continue
                    val q = qiAt(x + 0.5f, y + 0.5f)
                    if (q > bestQ) { bestQ = q; tile = y * w + x }
                }
                if (tile < 0) return false
            }
        }
        Job.SOLDIER -> {
            val enemy = villages.filter { it.kingdomId != v.kingdomId && v.kingdomId >= 0 && it.kingdomId >= 0 && atWar(v.kingdomId, it.kingdomId) }
                .minByOrNull { (it.cx - c.x) * (it.cx - c.x) + (it.cy - c.y) * (it.cy - c.y) }
            if (enemy != null && c.id % 2 == 0) {
                c.job = Job.SOLDIER; c.target = enemy.id; c.workTile = enemy.cy.toInt() * w + enemy.cx.toInt()
                c.act = Act.GOTO_WORK
                setTarget(c, enemy.cx, enemy.cy)
                return true
            }
            val ang = rnd.nextFloat() * 6.2831855f
            val d = v.radius * (0.6f + rnd.nextFloat() * 0.5f)
            sx = v.cx + cos(ang) * d; sy = v.cy + sin(ang) * d
            val ti = sy.toInt().coerceIn(0, h - 1) * w + sx.toInt().coerceIn(0, w - 1)
            if (Tile.isWater(tiles[ti].toInt())) return false
            tile = ti; standOnTile = false
        }
        Job.MERCHANT -> {
            // Choose a trading partner by estimated terrain cost, not straight-line distance alone.
            // Sampling is bounded by the existing 160-tile trade radius.
            val candidates = villages.filter {
                it !== v && (it.kingdomId == v.kingdomId || v.kingdomId < 0 ||
                    it.kingdomId < 0 || !atWar(v.kingdomId, it.kingdomId)) &&
                    (it.cx - v.cx) * (it.cx - v.cx) + (it.cy - v.cy) * (it.cy - v.cy) < 160f * 160f
            }
            var dest: Village? = null
            var bestCost = Float.MAX_VALUE
            for (candidate in candidates) {
                val dx = candidate.cx - v.cx
                val dy = candidate.cy - v.cy
                val distance = sqrt(dx * dx + dy * dy)
                val steps = distance.toInt().coerceIn(1, 160)
                var rough = 0
                var hazards = 0
                var water = 0
                for (step in 1..steps) {
                    val x = (v.cx + dx * (step.toFloat() / steps)).toInt().coerceIn(0, w - 1)
                    val y = (v.cy + dy * (step.toFloat() / steps)).toInt().coerceIn(0, h - 1)
                    val terrain = tileAt(x, y)
                    if (terrain == Tile.FOREST || terrain == Tile.HILLS || terrain == Tile.MOUNTAIN ||
                        terrain == Tile.SNOW || terrain == Tile.PERMAFROST || terrain == Tile.SWAMP) rough++
                    if (terrain == Tile.LAVA || BiomeSystems.environmentalHazard(terrain) > 0f ||
                        terrain == Tile.CRYSTAL) hazards++
                    if (Tile.isWater(terrain)) water++
                }
                // Sea trade is available only when this merchant can embark at the
                // origin's coastal dock and the destination also has a dock.
                val originDockNearby = v.buildings.any { building ->
                    building.bt.id == "dock" && TransportSystems.canEmbarkAt(
                        c.x, c.y, building.x + 0.5f, building.y + 0.5f
                    )
                }
                val destinationHasDock = candidate.buildings.any { it.bt.id == "dock" }
                val canUseSeaRoute = TransportSystems.canTradeBySea(
                    originDockNearby, destinationHasDock, v.knows("boatbuilding")
                )
                val cost = SettlementSystems.tradeRouteCost(
                    distance, rough.toFloat() / steps, hazards.toFloat() / steps,
                    water.toFloat() / steps,
                    canCrossWater = c.sp.swims || c.flies || canUseSeaRoute
                ) + rnd.nextFloat() * 3f
                if (cost < bestCost) { bestCost = cost; dest = candidate }
            }
            val chosen = dest ?: return false
            c.job = Job.MERCHANT; c.target = chosen.id; c.workTile = chosen.cy.toInt() * w + chosen.cx.toInt()
            c.act = Act.GOTO_WORK
            setTarget(c, chosen.cx, chosen.cy)
            return true
        }
    }
    if (tile < 0) return false
    if (standOnTile) {
        sx = (tile % w) + 0.5f; sy = (tile / w) + 0.95f
        if (job == Job.MINE && tiles[tile].toInt() == Tile.MOUNTAIN && !c.flies && !c.sp.climbs) {
            var found = false
            val tx = tile % w; val ty = tile / w
            for (k in 0 until 4) {
                val nx = tx + (if (k == 0) 1 else if (k == 1) -1 else 0)
                val ny = ty + (if (k == 2) 1 else if (k == 3) -1 else 0)
                if (!inBounds(nx, ny)) continue
                val nt = tiles[ny * w + nx].toInt()
                if (nt != Tile.MOUNTAIN && nt != Tile.DEEP && nt != Tile.LAVA && nt != Tile.CRYSTAL) { sx = nx + 0.5f; sy = ny + 0.95f; found = true; break }
            }
            if (!found) return false
        }
    }
    c.job = job
    c.workTile = tile
    c.act = Act.GOTO_WORK
    setTarget(c, sx, sy)
    return true
}

fun World.civWorkTime(c: Creature, v: Village): Float {
    val base = when (c.job) {
        Job.WOOD -> 3.5f; Job.FARM -> 4.0f; Job.MINE -> 4.5f; Job.BUILD -> 3.2f
        Job.SMITH -> 4.5f; Job.SCHOLAR -> 5f; Job.PRIEST -> 5f; Job.MAGE -> 5f
        Job.CULTIVATOR -> 7f; Job.SOLDIER -> 4f; else -> 3f
    }
    val speed = Items.speed(c.tool) * (1f + c.skill[c.job.coerceIn(0, 15)] / 120f)
    return base / speed * (0.85f + rnd.nextFloat() * 0.3f)
}

private fun World.grant(c: Creature, job: Int, amount: Float) { c.skill[job.coerceIn(0, 15)] = min(300f, c.skill[job.coerceIn(0, 15)] + amount) }

fun World.civFinishWork(c: Creature, v: Village) {
    val t = c.workTile
    val job = c.job
    c.carryN = 1
    when (job) {
        Job.WOOD -> if (t >= 0 && tiles[t].toInt() == Tile.FOREST) {
            if (rnd.nextFloat() < 0.75f) setTile(t, Tile.GRASS)
            c.carry = 1; c.carryN = Items.yield(c.tool)
        }
        Job.FARM -> if (t >= 0 && tiles[t].toInt() == Tile.FIELD) { c.carry = 2; c.carryN = Items.yield(c.tool) }
        Job.MINE -> if (t >= 0) {
            c.carry = 3; c.carryN = Items.yield(c.tool)
            // Mining now depletes real, persistent elemental deposits instead of
            // treating every ore tile as an inexhaustible generic metal source.
            val mx = t % w
            val my = t / w
            val deposits = OreDepositSystems.depositsAt(this, mx, my)
            for (deposit in deposits) {
                val extracted = OreDepositSystems.extract(
                    this, mx, my, deposit.atomicNumber,
                    (Items.yield(c.tool) * 1.5).coerceAtLeast(1.0)
                )
                MetallurgySystems.addRawOre(this, v.id, deposit.atomicNumber, extracted * deposit.grade)
            }
            if (deposits.isEmpty() && ore[t].toInt() != 0) {
                ore[t] = 0
                dirtyRow(t / w)
                v.metal += 2
            }
        }
        Job.BUILD -> if (v.site >= 0 && v.siteType >= 0) {
            val bt = Content.BUILDINGS[v.siteType]
            val m = matFor(bt)
            val have = if (m == 0) v.wood else if (m == 1) v.stone else v.metal
            if (have >= 1) {
                when (m) { 0 -> v.wood--; 1 -> v.stone--; else -> v.metal-- }
                v.siteProgress += 1 + (Items.yield(c.tool) - 1) / 2
                if (v.siteProgress >= max(2, bt.cost / 2)) civCompleteSite(v)
            }
        }
        Job.SMITH -> civCraft(v, c)
        Job.SCHOLAR -> {
            val studied = Content.TECHS.getOrNull(v.curTech)
            val multiplier = KnowledgeSystems.scholarOutputMultiplier(v, c, studied?.id ?: "")
            v.research += (1.5f + c.skill[Job.SCHOLAR] * 0.04f) *
                (1f + v.effects[FX_SCI] * 0.2f) * Items.speed(c.tool) * multiplier
            if (studied != null) KnowledgeSystems.study(c, v, studied.id)
        }
        Job.PRIEST -> {
            v.faith += 1f + v.effects[FX_FAITH] * 0.5f
            val sick = nearest(c.x, c.y, 8f, c) { it.villageId == c.villageId && it.hp < it.maxHp * 0.8f }
            if (sick != null) { sick.hp = min(sick.maxHp, sick.hp + 15f); fxs().add(Fx(Fx.RING, sick.x, sick.y, 0.7f, 1.5f, 0xFFFFE890.toInt())) }
        }
        Job.MAGE -> civMageWork(c, v)
        Job.CULTIVATOR -> civCultivateSession(c, v)
        Job.SOLDIER -> {
            if (c.target >= 0) {
                val tv = villageById(c.target)
                if (tv == null || !(v.kingdomId >= 0 && tv.kingdomId >= 0 && atWar(v.kingdomId, tv.kingdomId))) { c.target = -1 }
            }
        }
        Job.MERCHANT -> civTrade(c, v)
    }
    grant(c, job, 1f)
    c.act = Act.IDLE
    c.workTile = -1
    c.think = 0.1f
    if (c.carry != 0) goHome(c, v)
    else if (job == Job.MERCHANT && c.target >= 0) { c.target = -1 }
}

fun World.civTrade(c: Creature, v: Village) {
    val dest = villageById(c.target)
    c.target = -1
    if (dest == null) return
    val gain = 2 + (v.effects[FX_TRADE] + dest.effects[FX_TRADE]).toInt() / 2 + c.skill[Job.MERCHANT].toInt() / 20
    v.gold += gain; dest.gold += gain

    // Merchants move real crafted goods between settlements. Export only a job category
    // where the source has a surplus compared with the destination, and respect stock caps.
    if (v.stock.size < 60 && dest.stock.size < 60) {
        val outbound = TradeSystems.chooseExportIndex(
            v.stock, dest.stock, 60,
            jobOf = { Items.kindOf(it).job },
            powerOf = { Items.power(it) }
        )
        if (outbound >= 0) dest.stock.add(v.stock.removeAt(outbound))

        val inbound = TradeSystems.chooseExportIndex(
            dest.stock, v.stock, 60,
            jobOf = { Items.kindOf(it).job },
            powerOf = { Items.power(it) }
        )
        if (inbound >= 0) v.stock.add(dest.stock.removeAt(inbound))
    }

    // knowledge travels with traders
    for (t in Content.TECHS) {
        if (rnd.nextFloat() > 0.5f) break
        val from = if (dest.knows(t.id) && !v.knows(t.id)) dest else if (v.knows(t.id) && !dest.knows(t.id)) v else null
        val to = if (from === dest) v else dest
        if (from == null) continue
        var ok = true
        for (p in t.prereq) if (!to.knows(p)) { ok = false; break }
        if (ok) { civLearn(to, t, false); break }
    }
}

// ------------------------------------------------------------------ crafting and equipment
private val CRAFT_ORDER = intArrayOf(Job.WOOD, Job.FARM, Job.MINE, Job.BUILD, Job.SCHOLAR, Job.SOLDIER, Job.HUNT, Job.MAGE, Job.CULTIVATOR, Job.SMITH, Job.PRIEST, Job.MERCHANT)

private fun World.canAfford(v: Village, m: Mat): Boolean = when (m.res) {
    'W' -> v.wood >= 2; 'S' -> v.stone >= 2; 'M' -> v.metal >= 2; else -> v.metal >= 5
}

private fun World.pay(v: Village, m: Mat) {
    when (m.res) { 'W' -> v.wood -= 2; 'S' -> v.stone -= 2; 'M' -> v.metal -= 2; else -> v.metal -= 5 }
}

fun World.civCraft(v: Village, smith: Creature) {
    if (v.stock.size >= 60) { var wi = 0; for (i in v.stock.indices) if (Items.power(v.stock[i]) < Items.power(v.stock[wi])) wi = i; v.stock.removeAt(wi) }
    // what is most missing? tools for the busiest trade, then arms for soldiers, then foci and pills
    var bestJob = -1
    var bestNeed = 0f
    for (j in CRAFT_ORDER) {
        val have = v.stock.count { Items.kindOf(it).job == j }
        var need = v.jobCount[j] * 1.0f - have
        if (j == Job.SOLDIER) need += v.warlike * 3f + (if (v.atWar) 4f else 0f) - have * 0.5f
        if (j == Job.HUNT) need *= 0.5f
        if (need > bestNeed) { bestNeed = need; bestJob = j }
    }
    if (bestJob < 0) bestJob = CRAFT_ORDER[rnd.nextInt(CRAFT_ORDER.size)]
    val kinds = Content.KINDS.drop(1).filter { it.job == bestJob && v.knows(it.tech) && it.cls != 'P' }
    val pills = if (bestJob == Job.CULTIVATOR && findBuildingWith(v, FX_CRAFT) != null) Content.KINDS.drop(1).filter { it.cls == 'P' && v.knows(it.tech) } else emptyList()
    val pool = if (pills.isNotEmpty() && rnd.nextFloat() < 0.6f) pills else kinds
    if (pool.isEmpty()) return
    // prefer the newest design the village knows
    val kind = pool.sortedByDescending { Content.techById[it.tech]!!.era }.let { it[min(it.size - 1, if (rnd.nextFloat() < 0.35f) 1 else 0)] }
    val mats = Items.usableMaterials(kind) { v.knows(it) }
    val mat = mats.firstOrNull { canAfford(v, it) } ?: return
    pay(v, mat)
    // Refined alloys are consumed by metalworking and materially improve crafted equipment.
    val alloy = if (mat.res == 'M') MetallurgySystems.consumeAlloyForCrafting(this, v.id) else null
    val skill = smith.skill[Job.SMITH]
    var q = (0.6f + skill / 28f + v.effects[FX_CRAFT] * 0.12f + rnd.nextFloat() * 1.5f +
        when (alloy) { "steel" -> 2.0f; "bronze" -> 1.0f; else -> 0.0f }).toInt()
    if (rnd.nextFloat() < 0.02f + skill / 4000f) q += 2
    q = q.coerceIn(0, 7)
    var affix = 0
    val chance = 0.04f + v.effects[FX_MANA] * 0.02f + q * 0.03f + (if (kind.cls == 'M' || kind.cls == 'X') 0.4f else 0f)
    if (rnd.nextFloat() < chance) {
        val maxA = min(Content.AFFIXES.size - 1, 3 + q * 3 + v.era)
        affix = 1 + rnd.nextInt(maxA)
    }
    val code = Items.make(kind.index, mat.index, q, affix)
    v.stock.add(code)
    grant(smith, Job.SMITH, 1.5f)
}

/** a villager with no tool makes a primitive one from wood, bone or stone */
fun World.civSelfTool(c: Creature, v: Village) {
    if (c.tool != 0 || c.job == 0) return
    var best: Kind? = null
    var bp = -1f
    for (k in Content.KINDS) {
        if (k.index == 0 || k.job != c.job || (k.cls != 'T' && k.cls != 'M' && k.cls != 'X') || !v.knows(k.tech)) continue
        for (id in k.mats.split(',')) {
            val m = Content.matById[id] ?: continue
            if ((m.res == 'W' || m.res == 'S') && v.knows(m.tech)) { val p = k.power * m.tier; if (p > bp) { bp = p; best = k } }
        }
    }
    val k = best ?: return
    val mat = Items.usableMaterials(k) { v.knows(it) }.filter { it.res == 'W' || it.res == 'S' }.firstOrNull() ?: return
    c.tool = Items.make(k.index, mat.index, 1, 0)
}

fun World.civEquip(c: Creature, v: Village) {
    civSelfTool(c, v)
    if (v.stock.isEmpty()) return
    var bestTool = -1; var tp = Items.power(c.tool)
    var bestWeapon = -1; var wp = Items.power(c.weapon)
    var bestArmor = -1; var ap = Items.power(c.armor)
    val fighter = c.job == Job.SOLDIER || c.job == Job.HUNT
    for (i in v.stock.indices) {
        val code = v.stock[i]
        val k = Items.kindOf(code)
        val p = Items.power(code)
        when (k.cls) {
            'T', 'M', 'X' -> if (k.job == c.job && p > tp) { tp = p; bestTool = i }
            'W', 'R' -> if (fighter && (k.job == Job.SOLDIER || k.job == Job.HUNT) && p > wp) { wp = p; bestWeapon = i }
            'A' -> if (c.job == Job.SOLDIER && p > ap) { ap = p; bestArmor = i }
            'P' -> if (c.job == Job.CULTIVATOR && c.realm >= 0) { /* handled below */ }
        }
    }
    val picks = intArrayOf(bestTool, bestWeapon, bestArmor)
    val codes = IntArray(3) { if (picks[it] >= 0) v.stock[picks[it]] else 0 }
    for (i in picks.filter { it >= 0 }.distinct().sortedDescending()) v.stock.removeAt(i)
    if (picks[0] >= 0) { val old = c.tool; c.tool = codes[0]; if (old != 0 && v.stock.size < 60) v.stock.add(old) }
    if (picks[1] >= 0) { val old = c.weapon; c.weapon = codes[1]; if (old != 0 && v.stock.size < 60) v.stock.add(old) }
    if (picks[2] >= 0) { val old = c.armor; c.armor = codes[2]; if (old != 0 && v.stock.size < 60) v.stock.add(old) }
    if (c.job == Job.CULTIVATOR) {
        for (i in v.stock.indices) {
            val code = v.stock[i]
            if (Items.kindOf(code).cls == 'P') { v.stock.removeAt(i); c.qi += Items.power(code) * 18f * c.powerMul; break }
        }
    }
}

fun World.civDeposit(c: Creature, v: Village) {
    val n = max(1, c.carryN)
    when (c.carry) {
        1 -> v.wood += n
        2 -> v.food += 5f * n
        3 -> { v.stone += n; if (v.knows("copper_working")) v.metal += max(1, n * 2 / 3) }
        4 -> v.food += 6f
    }
    c.carry = 0; c.carryN = 1
    civEquip(c, v)
}

/** Village level bookkeeping, once per second. */
fun World.civVillageTick(v: Village, dt: Float) {
    java.util.Arrays.fill(v.jobCount, 0)
    for (c in creatures) if (c.alive && c.villageId == v.id && c.isAdult) v.jobCount[c.job.coerceIn(0, 15)]++
    v.atWar = false
    if (v.kingdomId >= 0) for (k in kingdoms) if (k.id != v.kingdomId && atWar(v.kingdomId, k.id)) { v.atWar = true; break }
    civResearch(v, dt)
    v.food = min(v.food + (v.effects[FX_FOOD] * 0.6f) * dt, 60f + v.capacity * 4f)
    v.faith = max(0f, v.faith - 0.01f * dt)
    v.buildCd -= dt
    civPlan(v)
}


// ------------------------------------------------------------------ god powers
fun World.civGift(c: Creature) {
    val v = villageById(c.villageId) ?: villages.minByOrNull { (it.cx - c.x) * (it.cx - c.x) + (it.cy - c.y) * (it.cy - c.y) } ?: return
    val job = if (c.job != 0) c.job else Job.WOOD
    fun best(filter: (Kind) -> Boolean): Int {
        var bestCode = 0; var bp = 0f
        for (k in Content.KINDS) {
            if (k.index == 0 || !filter(k) || !v.knows(k.tech)) continue
            val m = Items.usableMaterials(k) { v.knows(it) }.firstOrNull() ?: continue
            val code = Items.make(k.index, m.index, 6, 4 + rnd.nextInt(min(14, Content.AFFIXES.size - 4)))
            val p = Items.power(code)
            if (p > bp) { bp = p; bestCode = code }
        }
        return bestCode
    }
    val tool = best { it.job == job && (it.cls == 'T' || it.cls == 'M' || it.cls == 'X') }
    if (tool != 0) c.tool = tool
    if (job == Job.SOLDIER || job == Job.HUNT) {
        val wp = best { it.cls == 'W' || it.cls == 'R' }; if (wp != 0) c.weapon = wp
        val ar = best { it.cls == 'A' }; if (ar != 0) c.armor = ar
    }
    fxs().add(Fx(Fx.RING, c.x, c.y, 1.0f, 2.5f, 0xFFFFD86A.toInt()))
}

fun World.civPower(id: String, x: Float, y: Float, r: Int): Boolean {
    when (id) {
        "gift_tech", "era_leap" -> {
            val v = villages.minByOrNull { (it.cx - x) * (it.cx - x) + (it.cy - y) * (it.cy - y) } ?: return true
            if ((v.cx - x) * (v.cx - x) + (v.cy - y) * (v.cy - y) > 45f * 45f) return true
            repeat(if (id == "gift_tech") 1 else 8) { val ti = civChooseTech(v); if (ti >= 0) civLearn(v, Content.TECHS[ti], true) }
            fxs().add(Fx(Fx.RING, v.cx, v.cy, 1.4f, 8f, 0xFFFFD86A.toInt()))
            sound("bless")
        }
        "divine_tool" -> forEachNear(x, y, r + 1.5f) { c -> if (c.sp.kind == CKind.SAPIENT && c.isAdult) civGift(c) }
        "awaken" -> forEachNear(x, y, r + 1.5f) { c ->
            c.talent = max(c.talent, 0.8f)
            if (c.realm == 0) civAwaken(c)
        }
        "spirit_vein" -> { qiAdd(x, y, 14f); fxs().add(Fx(Fx.RING, x, y, 1.6f, 7f, 0xFF7AF0C8.toInt())); sound("bless") }
        "teach_spell" -> forEachNear(x, y, r + 1.5f) { c ->
            if (c.element >= 0) {
                val list = Content.SPELLS.filter { it.element == c.element && !c.knowsSpell(it) }.sortedBy { it.mana }
                for (i in 0 until min(3, list.size)) c.learnSpell(list[i])
                if (c.maxMana > 0f) c.mana = c.maxMana
                fxs().add(Fx(Fx.RING, c.x, c.y, 0.8f, 2f, 0xFF000000.toInt() or Content.ELEMENT_COLORS[c.element]))
            }
        }
        "boost_realm" -> forEachNear(x, y, r + 1.5f) { c ->
            if (c.realm == 0) civAwaken(c) else gainQi(c, qiNeed(c.realm, c.stage) * 1.05f)
        }
        else -> return false
    }
    return true
}
