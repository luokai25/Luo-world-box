package com.luokai.luoworldbox.core.civ

/** Single source of truth for spell execution and combat-AI routing. */
object SpellSystems {
    val SUPPORTED_KINDS = setOf(
        "bolt", "aoe", "heal", "grow", "ward", "summon", "rain", "ignite",
        "freeze", "quake", "blink", "drain"
    )
    private val COMBAT_KINDS = setOf("bolt", "aoe", "drain", "freeze", "quake", "ignite")
    fun isSupported(kind: String): Boolean = kind in SUPPORTED_KINDS
    fun isCombatKind(kind: String): Boolean = kind in COMBAT_KINDS
}
