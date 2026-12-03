package com.luokai.luoworldbox.core

import kotlin.math.min

enum class CivilizationFocus {
    BALANCED, SCHOLARLY, SPIRITUAL, MARTIAL, MERCANTILE
}

/** Direct, bounded world-authoring actions exposed through the World Creator Studio. */
object WorldCreatorSystems {
    fun setAge(world: World, requestedIndex: Int): Int {
        val index = requestedIndex.coerceIn(WorldAges.ALL.indices)
        world.time = index.toDouble() * MOONS_PER_AGE.toDouble() * MONTH_SEC.toDouble()
        world.log("The World Creator shifted the world into " + WorldAges.ALL[index].name)
        return index
    }

    fun setCivilizationFocus(world: World, focus: CivilizationFocus): Int {
        val profile = when (focus) {
            CivilizationFocus.BALANCED -> floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f)
            CivilizationFocus.SCHOLARLY -> floatArrayOf(0.24f, 0.96f, 0.56f, 0.64f)
            CivilizationFocus.SPIRITUAL -> floatArrayOf(0.24f, 0.56f, 0.96f, 0.40f)
            CivilizationFocus.MARTIAL -> floatArrayOf(0.96f, 0.28f, 0.40f, 0.30f)
            CivilizationFocus.MERCANTILE -> floatArrayOf(0.30f, 0.66f, 0.34f, 0.96f)
        }
        for (village in world.villages) {
            village.warlike = profile[0]
            village.scholarly = profile[1]
            village.spiritual = profile[2]
            village.mercantile = profile[3]
        }
        world.log("The World Creator guided every settlement toward " + focus.name.lowercase() + " priorities")
        return world.villages.size
    }

    /** A bounded global blessing: awaken latent talent, restore reserves and heal living creatures. */
    fun evolutionSurge(world: World): Int {
        var affected = 0
        for (creature in world.creatures) {
            if (!creature.alive) continue
            creature.talent = (creature.talent + 0.04f).coerceAtMost(1f)
            if (creature.element < 0 && creature.talent >= 0.25f) {
                creature.element = Math.floorMod((world.seed xor creature.id.toLong()).toInt(), 9)
            }
            creature.hp = min(creature.maxHp, creature.hp + creature.maxHp * 0.12f)
            creature.qi = min(creature.maxHp * 1.5f, creature.qi + creature.maxHp * 0.08f)
            creature.mana = min(creature.maxMana, creature.mana + creature.maxMana * 0.12f)
            affected++
        }
        world.log("A world-wide evolution surge awakened " + affected + " living creatures")
        world.sound("bless")
        world.fxs().add(Fx(Fx.RING, world.w / 2f, world.h / 2f, 1.2f, min(world.w, world.h) * 0.28f, 0xFFB9E9FF.toInt()))
        return affected
    }
}
