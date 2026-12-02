package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Tile

data class ElementalReaction(
    val sourceElement: Int, val targetElement: Int, val name: String, val description: String,
    val damageMultiplier: Float, val burnSeconds: Float = 0f, val freezeSeconds: Float = 0f,
    val extinguish: Boolean = false, val casterHealRatio: Float = 0f
)

object ElementalReactions {
    val ALL = listOf(
        ElementalReaction(0,5,"Thermal Shatter","Fire fractures an ice affinity and leaves lingering heat.",1.22f,burnSeconds=1.5f),
        ElementalReaction(0,8,"Wildfire","Fire consumes a nature affinity and intensifies burning.",1.20f,burnSeconds=2f),
        ElementalReaction(1,0,"Steam Wash","Water suppresses a fire affinity and extinguishes burning.",1.12f,extinguish=true),
        ElementalReaction(4,1,"Conductive Surge","Lightning travels through a water affinity with amplified force.",1.28f),
        ElementalReaction(5,1,"Flash Freeze","Ice locks a water affinity into a brittle frozen state.",1.20f,freezeSeconds=2.2f),
        ElementalReaction(2,3,"Grounding Crush","Earth grounds wind and briefly pins the target.",1.15f,freezeSeconds=0.7f),
        ElementalReaction(3,0,"Wildfire Draft","Wind feeds a fire affinity and lengthens its burn.",1.15f,burnSeconds=2f),
        ElementalReaction(6,7,"Dawn Purge","Light overwhelms a dark affinity and restores the caster slightly.",1.25f,casterHealRatio=0.05f),
        ElementalReaction(7,6,"Eclipse Drain","Darkness drains a light affinity and returns stolen vitality.",1.20f,casterHealRatio=0.12f),
        ElementalReaction(8,2,"Rootbound Bloom","Nature binds an earth affinity and feeds the caster.",1.15f,freezeSeconds=0.8f,casterHealRatio=0.05f)
    )
    fun resolve(source: Int,target: Int): ElementalReaction? =
        if(source !in 0..8 || target !in 0..8) null else ALL.firstOrNull { it.sourceElement==source && it.targetElement==target }
    fun terrainMultiplier(element: Int,tile: Int): Float {
        val value=when(element) {
            0 -> when { tile==Tile.FOREST || tile==Tile.LAVA -> 1.12f; Tile.isWater(tile) || tile==Tile.SNOW -> 0.82f; else -> 1f }
            1 -> when { tile==Tile.LAVA || tile==Tile.WASTE -> 1.15f; Tile.isWater(tile) -> 1.05f; else -> 1f }
            2 -> if(tile==Tile.HILLS || tile==Tile.MOUNTAIN) 1.12f else 1f
            3 -> if(tile==Tile.SHALLOW || tile==Tile.SNOW) 1.08f else 1f
            4 -> if(Tile.isWater(tile)) 1.16f else 1f
            5 -> when { Tile.isWater(tile) || tile==Tile.SNOW -> 1.12f; tile==Tile.LAVA -> 0.82f; else -> 1f }
            6 -> if(tile==Tile.SPIRIT || tile==Tile.CRYSTAL) 1.12f else 1f
            7 -> if(tile==Tile.WASTE) 1.10f else 1f
            8 -> if(tile==Tile.FOREST || tile==Tile.SPIRIT || tile==Tile.GRASS) 1.12f else 1f
            else -> 1f
        }
        return value.coerceIn(0.80f,1.18f)
    }
    /** burnSeconds are additive extensions; freezeSeconds are minimum duration targets. */
    fun extendBurn(current: Float, bonus: Float): Float =
        if (bonus <= 0f) current else minOf(12f, current + bonus)

    fun extendFreeze(current: Float, bonus: Float): Float = maxOf(current, bonus)

    fun describe(): List<String> = ALL.map { r ->
        "${Content.ELEMENTS[r.sourceElement]} + ${Content.ELEMENTS[r.targetElement]} → ${r.name}: ${r.description} (×${r.damageMultiplier})"
    }
    fun terrainNotes() = listOf(
        "Fire: stronger in forests and lava; weaker over water and snow.",
        "Water: stronger against lava and waste; gains a small boost over water.",
        "Earth: stronger in hills and mountains.",
        "Wind: stronger across shallow water and snow.",
        "Lightning: conducts more strongly over water.",
        "Ice: stronger over water and snow; weaker near lava.",
        "Light: resonates with spirit and crystal terrain.",
        "Dark: resonates with waste terrain.",
        "Nature: resonates with forests, spirit ground and grassland."
    )
}
