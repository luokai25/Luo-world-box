package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Building

/**
 * Derived links between civilization buildings. District membership depends only on existing
 * building coordinates and categories, so it requires no serialized state or save migration.
 */
object DistrictSystems {
    private data class Rule(
        val first: String, val second: String, val label: String, val weight: Float,
        val science: Float = 0f, val food: Float = 0f, val ore: Float = 0f,
        val defense: Float = 0f, val faith: Float = 0f, val trade: Float = 0f,
        val qi: Float = 0f, val mana: Float = 0f, val happiness: Float = 0f,
        val crafting: Float = 0f, val insight: Float = 0f
    ) {
        fun bonus(index: Int): Float = when (index) {
            FX_SCI -> science
            FX_FOOD -> food
            FX_ORE -> ore
            FX_DEF -> defense
            FX_FAITH -> faith
            FX_TRADE -> trade
            FX_QI -> qi
            FX_MANA -> mana
            FX_HAPPY -> happiness
            FX_CRAFT -> crafting
            FX_INSIGHT -> insight
            else -> 0f
        }
    }

    private val RULES = listOf(
        Rule("knowledge", "knowledge", "Knowledge campus", 2.0f, science = 0.45f, insight = 0.20f),
        Rule("knowledge", "magic", "Arcane academy", 2.2f, science = 0.20f, mana = 0.35f, insight = 0.12f),
        Rule("cultivation", "knowledge", "Dao academy", 2.2f, science = 0.20f, qi = 0.35f, insight = 0.12f),
        Rule("cultivation", "magic", "Spirit convergence", 2.6f, qi = 0.45f, mana = 0.45f, insight = 0.16f),
        Rule("industry", "trade", "Guild quarter", 1.8f, trade = 0.35f, crafting = 0.35f),
        Rule("industry", "industry", "Industrial works", 1.2f, ore = 0.15f, crafting = 0.25f),
        Rule("food", "infra", "Provisioning district", 1.6f, food = 0.40f, happiness = 0.15f),
        Rule("infra", "military", "Bastion district", 1.8f, defense = 0.35f, happiness = 0.10f),
        Rule("cultivation", "religion", "Sacred grounds", 2.0f, faith = 0.25f, qi = 0.25f),
        Rule("trade", "trade", "Market network", 1.0f, trade = 0.20f)
    )

    private val MAX_BONUS = floatArrayOf(6f, 5f, 3f, 3f, 3f, 3f, 5f, 6f, 6f, 4f, 6f, 3f)

    private fun findRule(a: String, b: String): Rule? {
        for (rule in RULES) {
            if ((a == rule.first && b == rule.second) || (a == rule.second && b == rule.first)) return rule
        }
        return null
    }

    private fun gap(a0: Int, aSize: Int, b0: Int, bSize: Int): Int {
        val aEnd = a0 + aSize
        val bEnd = b0 + bSize
        return when {
            aEnd < b0 -> b0 - aEnd
            bEnd < a0 -> a0 - bEnd
            else -> 0
        }
    }

    /** One empty tile must separate the footprints along a shared edge; diagonal links do not count. */
    private fun adjacent(ax: Int, ay: Int, aw: Int, ah: Int, bx: Int, by: Int, bw: Int, bh: Int): Boolean {
        val dx = gap(ax, aw, bx, bw)
        val dy = gap(ay, ah, by, bh)
        return (dx == 1 && dy == 0) || (dy == 1 && dx == 0)
    }

    /** Adds capped district bonuses to an already-populated village effect vector. */
    fun apply(buildings: List<Building>, effects: FloatArray) {
        if (buildings.size < 2 || effects.isEmpty()) return
        val totals = FloatArray(MAX_BONUS.size)
        for (i in 0 until buildings.size - 1) {
            val a = buildings[i]
            for (j in i + 1 until buildings.size) {
                val b = buildings[j]
                val rule = findRule(a.bt.cat, b.bt.cat) ?: continue
                if (!adjacent(a.x, a.y, a.bt.w, a.bt.h, b.x, b.y, b.bt.w, b.bt.h)) continue
                val level = minOf(a.level, b.level).coerceIn(1, 5)
                val scale = 1f + (level - 1) * 0.08f
                for (k in totals.indices) totals[k] += rule.bonus(k) * scale
            }
        }
        val limit = minOf(effects.size, totals.size)
        for (i in 0 until limit) effects[i] += minOf(MAX_BONUS[i], totals[i])
    }

    /** Scores a proposed site against the same links used by apply(). */
    fun placementScore(type: BType, x: Int, y: Int, buildings: List<Building>): Float {
        var score = 0f
        for (building in buildings) {
            val rule = findRule(type.cat, building.bt.cat) ?: continue
            if (!adjacent(x, y, type.w, type.h, building.x, building.y, building.bt.w, building.bt.h)) continue
            score += rule.weight * (1f + (building.level - 1).coerceIn(0, 4) * 0.05f)
        }
        return score
    }

    /** Human-readable active links for the World Atlas; results are derived, never persisted. */
    fun describe(buildings: List<Building>): List<String> {
        if (buildings.size < 2) return emptyList()
        val lines = ArrayList<String>()
        for (rule in RULES) {
            var count = 0
            for (i in 0 until buildings.size - 1) {
                val a = buildings[i]
                for (j in i + 1 until buildings.size) {
                    val b = buildings[j]
                    if (findRule(a.bt.cat, b.bt.cat) !== rule) continue
                    if (adjacent(a.x, a.y, a.bt.w, a.bt.h, b.x, b.y, b.bt.w, b.bt.h)) count++
                }
            }
            if (count > 0) lines.add("${rule.label}: $count ${if (count == 1) "link" else "links"}")
        }
        return lines
    }

    fun researchMultiplier(insight: Float): Float =
        1f + minOf(0.25f, insight.coerceAtLeast(0f) * 0.025f)

    fun cultivationMultiplier(qi: Float, insight: Float): Float =
        1f + minOf(0.20f, qi.coerceAtLeast(0f) * 0.006f) +
            minOf(0.08f, insight.coerceAtLeast(0f) * 0.01f)

    fun spellPowerMultiplier(mana: Float, insight: Float): Float =
        1f + minOf(0.25f, mana.coerceAtLeast(0f) * 0.008f) +
            minOf(0.10f, insight.coerceAtLeast(0f) * 0.02f)

    fun manaCostMultiplier(mana: Float): Float =
        1f - minOf(0.15f, mana.coerceAtLeast(0f) * 0.005f)

    fun insightTrainingBonus(insight: Float): Float =
        minOf(0.15f, insight.coerceAtLeast(0f) * 0.01f)
}
