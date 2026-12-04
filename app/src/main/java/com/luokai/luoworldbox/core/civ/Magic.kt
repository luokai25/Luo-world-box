package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.*
import com.luokai.luoworldbox.core.Kind as CKind
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Spells, mana and elemental effects. Casters can be mages, cultivators or spirit beasts. */

fun Creature.knowsSpell(s: Spell): Boolean = (spells shr s.index) and 1L != 0L
fun Creature.learnSpell(s: Spell) { spells = spells or (1L shl s.index) }

private fun World.isFriend(c: Creature, o: Creature): Boolean =
    o === c || (c.kingdomId >= 0 && o.kingdomId == c.kingdomId) || (c.sp.kind != CKind.SAPIENT && o.spId == c.spId)

fun World.civLearnSpell(c: Creature, v: Village?) {
    if (c.element < 0) return
    val cand = Content.SPELLS.filter {
        !c.knowsSpell(it) && (v == null || v.knows(it.tech)) &&
            (it.element == c.element || (c.talent > 0.7f && rnd.nextFloat() < 0.25f))
    }.sortedBy { it.mana }
    if (cand.isEmpty()) return
    if (rnd.nextFloat() < 0.5f + c.talent * 0.4f) {
        val s = cand[0]
        c.learnSpell(s)
        c.skill[SkillTracks.ARCANE_CONTROL] = min(300f, c.skill[SkillTracks.ARCANE_CONTROL] + 1f)
        if (c.sp.kind == CKind.SAPIENT && s.mana >= 40f) log("${c.name} mastered ${s.name}")
    }
}

/** Spirit beasts learn the magic of their element as they rise through the realms. */
fun World.civBeastSpells(c: Creature) {
    if (c.element < 0 || c.realm <= 0) return
    val list = Content.SPELLS.filter { it.element == c.element }.sortedBy { it.mana }
    for (i in 0 until min(list.size, c.realm)) c.learnSpell(list[i])
}

fun World.civMageWork(c: Creature, v: Village) {
    c.mana = c.maxMana
    if (v.sectId >= 0) c.sectId = v.sectId
    c.skill[SkillTracks.ARCANE_CONTROL] = min(300f, c.skill[SkillTracks.ARCANE_CONTROL] + 0.15f + DistrictSystems.insightTrainingBonus(v.effects[FX_INSIGHT]))
    studySectTechnique(c, v)
    civLearnSpell(c, v)
    civSupportCast(c)
}

private fun World.spellPower(c: Creature, s: Spell): Float {
    var p = s.power * (1f + c.skill[Job.MAGE] / 80f) *
        SkillTracks.arcanePowerMultiplier(c.skill[SkillTracks.ARCANE_CONTROL]) * sqrt(c.powerMul)
    val village = villageById(c.villageId)
    val districtMana = village?.effects?.getOrNull(FX_MANA) ?: 0f
    val districtInsight = village?.effects?.getOrNull(FX_INSIGHT) ?: 0f
    p *= DistrictSystems.spellPowerMultiplier(districtMana, districtInsight)
    p *= TechniqueSystems.spellPowerMultiplier(c)
    val k = Items.kindOf(c.tool)
    if (k.cls == 'M') p *= 1f + Items.power(c.tool) / 8f
    return p
}

private fun World.boltFx(c: Creature, tx: Float, ty: Float, s: Spell) {
    val col = 0xFF000000.toInt() or Content.ELEMENT_COLORS[s.element]
    val f = Fx(Fx.BOLT, c.x, c.y - 0.5f, 0.3f, 0.5f, col)
    f.x2 = tx; f.y2 = ty - 0.3f; f.element = s.element
    fxs().add(f)
}

private fun World.burstFx(x: Float, y: Float, r: Float, element: Int) {
    val f = Fx(Fx.BURST, x, y, 0.8f, r, 0xFF000000.toInt() or Content.ELEMENT_COLORS[element])
    f.element = element
    fxs().add(f)
}

private fun World.elementHit(c: Creature, t: Creature, s: Spell, dmg: Float) {
    val tx = t.x.toInt().coerceIn(0, w - 1)
    val ty = t.y.toInt().coerceIn(0, h - 1)
    val tile = tiles[ty * w + tx].toInt()
    val reaction = ElementalReactions.resolve(s.element, t.element)
    val actualDamage = dmg * (reaction?.damageMultiplier ?: 1f) * ElementalReactions.terrainMultiplier(s.element, tile)
    damage(t, actualDamage, c)
    when (s.element) {
        0 -> { ignite(ty * w + tx); t.burning = max(t.burning, 4f) }
        4 -> {
            val other = nearest(t.x, t.y, 4f, t) { isEnemy(c, it) }
            if (other != null) { val f = Fx(Fx.BOLT, t.x, t.y - 0.4f, 0.2f, 0.4f, 0xFFF0E050.toInt()); f.x2 = other.x; f.y2 = other.y - 0.3f; f.element = 4; fxs().add(f); damage(other, actualDamage * 0.5f, c) }
        }
        5 -> t.frozen = max(t.frozen, 1.5f)
        3 -> { val dx = t.x - c.x; val dy = t.y - c.y; val d = sqrt(dx * dx + dy * dy).coerceAtLeast(0.1f); t.x = (t.x + dx / d * 1.8f).coerceIn(0.5f, w - 1.5f); t.y = (t.y + dy / d * 1.8f).coerceIn(0.5f, h - 1.5f) }
        7 -> c.hp = min(c.maxHp, c.hp + actualDamage * 0.2f)
        8 -> { t.frozen = max(t.frozen, 0.8f); c.hp = min(c.maxHp, c.hp + actualDamage * 0.1f) }
        6 -> if (t.sp.kind == CKind.MONSTER) damage(t, actualDamage * 0.3f, c)
    }
    if (reaction != null) {
        if (reaction.extinguish) t.burning = 0f
        if (reaction.burnSeconds > 0f) t.burning = ElementalReactions.extendBurn(t.burning, reaction.burnSeconds)
        if (reaction.freezeSeconds > 0f) t.frozen = ElementalReactions.extendFreeze(t.frozen, reaction.freezeSeconds)
        if (reaction.casterHealRatio > 0f) c.hp = min(c.maxHp, c.hp + actualDamage * reaction.casterHealRatio)
    }
}

fun World.castSpell(c: Creature, s: Spell, tx: Float, ty: Float, target: Creature?): Boolean {
    val village = villageById(c.villageId)
    val districtMana = village?.effects?.getOrNull(FX_MANA) ?: 0f
    val manaCost = s.mana * SkillTracks.manaCostMultiplier(c.skill[SkillTracks.ARCANE_CONTROL]) *
        DistrictSystems.manaCostMultiplier(districtMana) * TechniqueSystems.manaCostMultiplier(c)
    if (c.mana < manaCost) return false
    c.mana -= manaCost
    c.skill[SkillTracks.ARCANE_CONTROL] = min(300f, c.skill[SkillTracks.ARCANE_CONTROL] + 0.35f)
    c.castCd = 1.1f + s.mana / 40f
    val p = spellPower(c, s)
    c.skill[Job.MAGE] = min(300f, c.skill[Job.MAGE] + 0.5f)
    when (s.kind) {
        "bolt" -> { boltFx(c, tx, ty, s); target?.let { elementHit(c, it, s, p) }; sound(if (s.element == 4) "zap" else "pop") }
        "aoe" -> {
            boltFx(c, tx, ty, s)
            val r = 2.2f + p / 30f
            burstFx(tx, ty, r, s.element)
            forEachNear(tx, ty, r) { o -> if (isEnemy(c, o)) elementHit(c, o, s, p * 0.7f) }
            if (s.element == 0) igniteForce(ty.toInt().coerceIn(0, h - 1) * w + tx.toInt().coerceIn(0, w - 1), 30)
            sound("boom")
        }
        "heal" -> {
            val ally = nearest(c.x, c.y, 9f, null) { isFriend(c, it) && it.hp < it.maxHp }
            val t = ally ?: c
            t.hp = min(t.maxHp, t.hp + p)
            fxs().add(Fx(Fx.RING, t.x, t.y, 0.9f, 2f, 0xFF000000.toInt() or Content.ELEMENT_COLORS[s.element]))
            sound("bless")
        }
        "ward" -> {
            forEachNear(c.x, c.y, 5f) { o -> if (isFriend(c, o)) o.shield = max(o.shield, p) }
            fxs().add(Fx(Fx.RING, c.x, c.y, 1.1f, 5f, 0xFF000000.toInt() or Content.ELEMENT_COLORS[s.element]))
        }
        "grow" -> {
            val cx = c.x.toInt(); val cy = c.y.toInt()
            for (dy in -6..6) for (dx in -6..6) {
                if (dx * dx + dy * dy > 40) continue
                val x = cx + dx; val y = cy + dy
                if (!inBounds(x, y)) continue
                val i = y * w + x
                val t = tiles[i].toInt()
                if ((t == Tile.SOIL || t == Tile.WASTE) && rnd.nextFloat() < 0.6f) setTile(i, Tile.GRASS)
                else if (t == Tile.GRASS && bld[i] == 0 && rnd.nextFloat() < 0.07f) setTile(i, Tile.FOREST)
            }
            fxs().add(Fx(Fx.RING, c.x, c.y, 1.0f, 6f, 0xFF5AC84A.toInt()))
        }
        "rain" -> { zones.add(Zone(Zone.RAIN, c.x, c.y, 8f, 18f)); sound("pop") }
        "ignite" -> {
            boltFx(c, tx, ty, s)
            val ix = tx.toInt().coerceIn(0, w - 1)
            val iy = ty.toInt().coerceIn(0, h - 1)
            val radius = (2.4f + p / 55f).coerceIn(2.4f, 5.5f)
            igniteForce(iy * w + ix, (32f + p * 0.4f).toInt().coerceIn(32, 100))
            burstFx(tx, ty, radius, s.element)
            forEachNear(tx, ty, radius) { o -> if (isEnemy(c, o)) elementHit(c, o, s, p * 0.55f) }
            sound("boom")
        }
        "freeze" -> { boltFx(c, tx, ty, s); target?.let { elementHit(c, it, s, p * 0.5f); it.frozen = 2f + p / 25f } }
        "quake" -> {
            fxs().add(Fx(Fx.QUAKE, tx, ty, 1.4f, 5f))
            forEachNear(tx, ty, 5f) { o -> if (isEnemy(c, o)) damage(o, p, c) }
            sound("boom")
        }
        "blink" -> {
            val dx = tx - c.x; val dy = ty - c.y
            val d = sqrt(dx * dx + dy * dy).coerceAtLeast(0.1f)
            val dist = min(d, 7f + p * 0.2f)
            fxs().add(Fx(Fx.POOF, c.x, c.y, 0.8f, 1f, 0xFF000000.toInt() or Content.ELEMENT_COLORS[s.element]))
            val nx = (c.x + dx / d * dist).coerceIn(0.5f, w - 1.5f); val ny = (c.y + dy / d * dist).coerceIn(0.5f, h - 1.5f)
            if (canEnter(c, nx, ny)) { c.x = nx; c.y = ny }
            fxs().add(Fx(Fx.POOF, c.x, c.y, 0.8f, 1f, 0xFF000000.toInt() or Content.ELEMENT_COLORS[s.element]))
        }
        "drain" -> { boltFx(c, tx, ty, s); target?.let { damage(it, p, c); c.hp = min(c.maxHp, c.hp + p * 0.5f) } }
        "summon" -> {
            val z = spawn(Sp.ZOMBIE, tx, ty, true)
            if (z != null) burstFx(tx, ty, 1.5f, 7)
        }
        else -> return false
    }
    return true
}

/** Called from combat: picks the strongest spell the caster can afford. */
fun World.civCombatCast(c: Creature, t: Creature): Boolean {
    if (c.spells == 0L || c.castCd > 0f || c.mana < 4f) return false
    var best: Spell? = null
    var bp = 0f
    for (s in Content.SPELLS) {
        if (!c.knowsSpell(s) || c.mana < s.mana) continue
        if (!SpellSystems.isCombatKind(s.kind)) continue
        val sc = s.power * (if (s.kind == "aoe") 1.1f else 1f)
        if (sc > bp) { bp = sc; best = s }
    }
    val s = best ?: return false
    return castSpell(c, s, t.x, t.y, t)
}

/** Healing, wards and growth when nothing is trying to kill the caster. */
fun World.civSupportCast(c: Creature): Boolean {
    if (c.spells == 0L || c.castCd > 0f) return false
    var hurt: Creature? = null
    if (c.hp < c.maxHp * 0.7f) hurt = c
    else hurt = nearest(c.x, c.y, 9f, c) { isFriend(c, it) && it.hp < it.maxHp * 0.6f }
    for (s in Content.SPELLS) {
        if (!c.knowsSpell(s) || c.mana < s.mana) continue
        if (s.kind == "heal" && hurt != null) return castSpell(c, s, hurt.x, hurt.y, hurt)
        if (s.kind == "grow" && c.villageId >= 0 && rnd.nextFloat() < 0.25f) return castSpell(c, s, c.x, c.y, null)
        if (s.kind == "rain" && c.villageId >= 0 && rnd.nextFloat() < 0.05f && zones.none { it.type == Zone.RAIN }) return castSpell(c, s, c.x, c.y, null)
    }
    return false
}

fun World.manaTick(c: Creature, dt: Float) {
    if (c.castCd > 0f) c.castCd -= dt
    if (c.frozen > 0f) c.frozen -= dt
    val mm = c.maxMana
    if (mm > 0f && c.mana < mm) c.mana = min(mm, c.mana + dt * (0.5f + mm * 0.012f))
    if (c.shield > 0f) c.shield = max(0f, c.shield - dt * 2f)
}

fun World.elementFor(sp: Species): Int = when (sp.key) {
    "elf" -> intArrayOf(8, 6, 3, 1)[rnd.nextInt(4)]
    "dwarf" -> intArrayOf(2, 0, 4)[rnd.nextInt(3)]
    "orc" -> intArrayOf(0, 7, 4)[rnd.nextInt(3)]
    "wolf" -> intArrayOf(7, 3, 5)[rnd.nextInt(3)]
    "fox" -> 0; "bear" -> 2; "deer" -> 8; "cat" -> 7; "goat" -> 2; "sheep" -> 6; "cow" -> 2; "pig" -> 8
    "chicken", "rabbit", "dog" -> 3
    "crab" -> 1; "zombie" -> 7
    "dragon" -> intArrayOf(0, 4)[rnd.nextInt(2)]
    else -> rnd.nextInt(9)
}

/** every new creature gets a talent for magic and cultivation and an elemental affinity */
fun World.civInitCreature(c: Creature) {
    val sp = c.sp
    var t = rnd.nextFloat(); t *= t
    if (rnd.nextFloat() < 0.04f) t = 0.7f + rnd.nextFloat() * 0.3f
    c.talent = if (sp.kind == CKind.SAPIENT) t else t * 0.9f
    c.element = elementFor(sp)
    c.mana = c.maxMana * 0.5f
    if (sp === Sp.DRAGON) { c.realm = 3; c.stage = 1 + rnd.nextInt(5); c.talent = 0.8f; c.hp = c.maxHp; civBeastSpells(c) }
}
