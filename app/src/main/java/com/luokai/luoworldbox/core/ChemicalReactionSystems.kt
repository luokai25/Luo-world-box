package com.luokai.luoworldbox.core

/** Chemical species are represented by exact atom counts, not display-name strings. */
data class ChemicalSpecies(val id: String, val formula: String, val atoms: Map<Int, Int>) {
    init { require(id.isNotBlank() && formula.isNotBlank() && atoms.isNotEmpty() && atoms.values.all { it > 0 }) }
}

data class ReactionTerm(val speciesId: String, val coefficient: Int) {
    init { require(speciesId.isNotBlank() && coefficient > 0) }
}

data class ChemicalReaction(
    val id: String,
    val reactants: List<ReactionTerm>,
    val products: List<ReactionTerm>,
    val minTemperatureC: Float = -273.15f,
    val maxTemperatureC: Float = Float.MAX_VALUE,
    val requiredCatalyst: String? = null
) {
    init {
        require(id.isNotBlank() && reactants.isNotEmpty() && products.isNotEmpty())
        require(minTemperatureC <= maxTemperatureC)
    }
}

data class ReactionConditions(
    val temperatureC: Float = 20f,
    val catalysts: Set<String> = emptySet()
)

data class ReactionOutcome(
    val reactionId: String,
    val extent: Double,
    val consumed: Map<String, Double>,
    val produced: Map<String, Double>,
    val remaining: Map<String, Double>
)

/**
 * Deterministic stoichiometric reaction engine.
 * Inventory quantities are simulation moles; reactions conserve every tracked atom.
 * This is a game-scale chemistry model, not a laboratory safety or kinetics simulator.
 */
object ChemicalReactionSystems {
    private fun atoms(vararg pairs: Pair<Int, Int>) = mapOf(*pairs)

    val species: Map<String, ChemicalSpecies> = listOf(
        ChemicalSpecies("H2", "H₂", atoms(1 to 2)),
        ChemicalSpecies("O2", "O₂", atoms(8 to 2)),
        ChemicalSpecies("N2", "N₂", atoms(7 to 2)),
        ChemicalSpecies("C", "C", atoms(6 to 1)),
        ChemicalSpecies("Fe", "Fe", atoms(26 to 1)),
        ChemicalSpecies("Cl2", "Cl₂", atoms(17 to 2)),
        ChemicalSpecies("H2O", "H₂O", atoms(1 to 2, 8 to 1)),
        ChemicalSpecies("CO2", "CO₂", atoms(6 to 1, 8 to 2)),
        ChemicalSpecies("Fe2O3", "Fe₂O₃", atoms(26 to 2, 8 to 3)),
        ChemicalSpecies("CaCO3", "CaCO₃", atoms(20 to 1, 6 to 1, 8 to 3)),
        ChemicalSpecies("CaO", "CaO", atoms(20 to 1, 8 to 1)),
        ChemicalSpecies("Na", "Na", atoms(11 to 1)),
        ChemicalSpecies("HCl", "HCl", atoms(1 to 1, 17 to 1)),
        ChemicalSpecies("NaOH", "NaOH", atoms(11 to 1, 8 to 1, 1 to 1)),
        ChemicalSpecies("NaCl", "NaCl", atoms(11 to 1, 17 to 1)),
        ChemicalSpecies("H2SO4", "H₂SO₄", atoms(1 to 2, 16 to 1, 8 to 4)),
        ChemicalSpecies("SO3", "SO₃", atoms(16 to 1, 8 to 3)),
        ChemicalSpecies("CH4", "CH₄", atoms(6 to 1, 1 to 4)),
        ChemicalSpecies("NH3", "NH₃", atoms(7 to 1, 1 to 3)),
        ChemicalSpecies("SiO2", "SiO₂", atoms(14 to 1, 8 to 2))
    ).associateBy { it.id }

    val reactions: Map<String, ChemicalReaction> = listOf(
        ChemicalReaction("synthesize_water", listOf(ReactionTerm("H2", 2), ReactionTerm("O2", 1)),
            listOf(ReactionTerm("H2O", 2)), minTemperatureC = 100f),
        ChemicalReaction("carbon_combustion", listOf(ReactionTerm("C", 1), ReactionTerm("O2", 1)),
            listOf(ReactionTerm("CO2", 1)), minTemperatureC = 350f),
        ChemicalReaction("iron_oxidation", listOf(ReactionTerm("Fe", 4), ReactionTerm("O2", 3)),
            listOf(ReactionTerm("Fe2O3", 2)), minTemperatureC = 150f),
        ChemicalReaction("limestone_calcination", listOf(ReactionTerm("CaCO3", 1)),
            listOf(ReactionTerm("CaO", 1), ReactionTerm("CO2", 1)), minTemperatureC = 800f),
        ChemicalReaction("acid_base_neutralization", listOf(ReactionTerm("HCl", 1), ReactionTerm("NaOH", 1)),
            listOf(ReactionTerm("NaCl", 1), ReactionTerm("H2O", 1)), minTemperatureC = 0f, maxTemperatureC = 100f)
    ).associateBy { it.id }

    fun validateDefinitions(): List<String> {
        val errors = ArrayList<String>()
        for (reaction in reactions.values) {
            val balance = atomBalance(reaction)
            if (balance.values.any { it != 0 }) errors.add("unbalanced reaction: ${reaction.id}")
            for (term in reaction.reactants + reaction.products) {
                if (term.speciesId !in species) errors.add("unknown species ${term.speciesId} in ${reaction.id}")
            }
        }
        return errors
    }

    /** Positive values are atoms produced; negative values are atoms consumed. */
    fun atomBalance(reaction: ChemicalReaction): Map<Int, Int> {
        val balance = HashMap<Int, Int>()
        fun add(terms: List<ReactionTerm>, sign: Int) {
            for (term in terms) {
                val item = species[term.speciesId] ?: continue
                for ((atomicNumber, count) in item.atoms) {
                    balance[atomicNumber] = (balance[atomicNumber] ?: 0) + sign * count * term.coefficient
                }
            }
        }
        add(reaction.reactants, -1)
        add(reaction.products, 1)
        return balance.filterValues { it != 0 }
    }

    /**
     * Runs as many complete reaction extents as available reagents allow.
     * Returns null when conditions/reagents do not permit a reaction.
     */
    fun run(
        reactionId: String,
        inventory: Map<String, Double>,
        conditions: ReactionConditions = ReactionConditions()
    ): ReactionOutcome? {
        val reaction = reactions[reactionId] ?: return null
        if (!conditions.temperatureC.isFinite() ||
            conditions.temperatureC < reaction.minTemperatureC ||
            conditions.temperatureC > reaction.maxTemperatureC) return null
        val catalyst = reaction.requiredCatalyst
        if (catalyst != null && catalyst !in conditions.catalysts) return null
        if (inventory.values.any { !it.isFinite() || it < 0.0 }) return null

        var extent = Double.POSITIVE_INFINITY
        for (term in reaction.reactants) {
            val available = inventory[term.speciesId] ?: 0.0
            extent = minOf(extent, available / term.coefficient)
        }
        if (!extent.isFinite() || extent <= 1e-9) return null

        val consumed = reaction.reactants.associate { it.speciesId to it.coefficient * extent }
        val produced = reaction.products.associate { it.speciesId to it.coefficient * extent }
        val remaining = HashMap(inventory)
        for ((id, amount) in consumed) {
            val left = ((remaining[id] ?: 0.0) - amount).coerceAtLeast(0.0)
            if (left <= 1e-9) remaining.remove(id) else remaining[id] = left
        }
        for ((id, amount) in produced) remaining[id] = (remaining[id] ?: 0.0) + amount
        return ReactionOutcome(reaction.id, extent, consumed, produced, remaining)
    }
}
