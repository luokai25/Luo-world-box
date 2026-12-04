package com.luokai.luoworldbox.core.civ

/**
 * Three specialist disciplines layered on top of the existing 13 profession skills.
 * They occupy the already-reserved Creature.skill slots 13..15, so old serialized
 * creatures keep their layout and existing saves remain readable.
 */
object SkillTracks {
    const val DAO_INSIGHT = 13
    const val ARCANE_CONTROL = 14
    const val TRIBULATION_WILL = 15

    val NAMES = arrayOf("Dao Insight", "Arcane Control", "Tribulation Will")

    fun rank(value: Float): String = when {
        value >= 240f -> "Transcendent"
        value >= 180f -> "Grandmaster"
        value >= 120f -> "Master"
        value >= 70f -> "Expert"
        value >= 30f -> "Adept"
        value >= 10f -> "Apprentice"
        else -> "Novice"
    }

    fun daoGainMultiplier(value: Float): Float = 1f + value.coerceIn(0f, 300f) / 1500f
    fun arcanePowerMultiplier(value: Float): Float = 1f + value.coerceIn(0f, 300f) / 1800f
    fun manaCostMultiplier(value: Float): Float = 1f - (value.coerceIn(0f, 300f) / 2000f).coerceAtMost(0.15f)
    fun tribulationDamageMultiplier(value: Float): Float = 1f - (value.coerceIn(0f, 300f) / 2000f).coerceAtMost(0.15f)
}
