package com.luokai.luoworldbox.core.civ

/**
 * Element-specific heavenly tribulations. Profiles are immutable rules derived from elemental
 * affinity; no new state is persisted, so older worlds and creature saves remain compatible.
 */
data class TribulationTrial(
    val element: Int,
    val name: String,
    val description: String,
    val color: Int,
    val damageMultiplier: Float,
    val burnSeconds: Float = 0f,
    val freezeSeconds: Float = 0f,
    val qiDrainFraction: Float = 0f,
    val manaDrainFraction: Float = 0f,
    val recoveryFraction: Float = 0f
)

object TribulationSystems {
    const val OBSERVATORY_DAMAGE_REDUCTION = 0.12f

    val ALL = listOf(
        TribulationTrial(0, "Flame Trial", "A living inferno tests endurance and scorches the meridians.", Content.ELEMENT_COLORS[0], 1.12f, burnSeconds = 2.8f),
        TribulationTrial(1, "Tidal Trial", "Crushing waves disrupt the breath and suppress spiritual circulation.", Content.ELEMENT_COLORS[1], 0.94f, freezeSeconds = 0.7f, qiDrainFraction = 0.025f),
        TribulationTrial(2, "Mountain Trial", "Heavenly stone pressure tests the body and defensive foundations.", Content.ELEMENT_COLORS[2], 1.16f),
        TribulationTrial(3, "Gale Trial", "Razor winds strike unpredictably, testing balance and movement.", Content.ELEMENT_COLORS[3], 0.98f),
        TribulationTrial(4, "Thunder Trial", "Condensed lightning tears through qi reserves and tribulation wards.", Content.ELEMENT_COLORS[4], 1.20f, qiDrainFraction = 0.06f),
        TribulationTrial(5, "Frost Trial", "Absolute cold arrests movement and slows the inner circulation.", Content.ELEMENT_COLORS[5], 1.02f, freezeSeconds = 1.8f, qiDrainFraction = 0.02f),
        TribulationTrial(6, "Radiant Trial", "Pure heavenly radiance burns away corruption while restoring a little vitality.", Content.ELEMENT_COLORS[6], 0.88f, recoveryFraction = 0.025f),
        TribulationTrial(7, "Abyssal Trial", "Abyssal pressure attacks the soul and drains stored mana.", Content.ELEMENT_COLORS[7], 1.10f, manaDrainFraction = 0.08f),
        TribulationTrial(8, "Verdant Trial", "Wild life-force surges through the body, testing control rather than raw endurance.", Content.ELEMENT_COLORS[8], 0.92f, recoveryFraction = 0.015f)
    )

    /** Unknown affinities safely receive the established lightning-style heavenly trial. */
    fun forElement(element: Int): TribulationTrial = ALL.getOrElse(element) { ALL[4] }

    /** Abyssal trials drain mana cumulatively; other trials restore the caster as before. */
    fun manaAfterImpact(currentMana: Float, maxMana: Float, trial: TribulationTrial): Float {
        val maximum = maxMana.coerceAtLeast(0f)
        val current = currentMana.coerceIn(0f, maximum)
        return if (trial.manaDrainFraction > 0f) {
            (current - maximum * trial.manaDrainFraction).coerceAtLeast(0f)
        } else maximum
    }

    /** Observatory protection is applied once, at impact, and never stacks. */
    fun damageMultiplier(trial: TribulationTrial, hasObservatory: Boolean): Float {
        val preparation = if (hasObservatory) 1f - OBSERVATORY_DAMAGE_REDUCTION else 1f
        return (trial.damageMultiplier * preparation).coerceIn(0.5f, 1.5f)
    }

    fun validate(): List<String> {
        val errors = ArrayList<String>()
        if (ALL.size != Content.ELEMENTS.size) errors.add("every element must have one heavenly trial")
        if (ALL.map { it.element }.toSet().size != ALL.size) errors.add("heavenly trial elements must be unique")
        for (trial in ALL) {
            if (trial.element !in Content.ELEMENTS.indices) errors.add("invalid trial element ${trial.element}")
            if (trial.name.isBlank() || trial.description.isBlank()) errors.add("trial ${trial.element} needs a name and description")
            if (trial.damageMultiplier !in 0.5f..1.5f) errors.add("trial ${trial.element} damage is out of bounds")
            if (trial.burnSeconds !in 0f..8f || trial.freezeSeconds !in 0f..8f) errors.add("trial ${trial.element} status duration is out of bounds")
            if (trial.qiDrainFraction !in 0f..0.3f || trial.manaDrainFraction !in 0f..0.3f) errors.add("trial ${trial.element} drain is out of bounds")
            if (trial.recoveryFraction !in 0f..0.05f) errors.add("trial ${trial.element} recovery is out of bounds")
        }
        return errors
    }
}
