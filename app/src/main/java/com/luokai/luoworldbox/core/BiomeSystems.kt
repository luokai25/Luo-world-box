package com.luokai.luoworldbox.core

/**
 * Biome ecology shared by generation, simulation and god powers.
 * Tiles remain compact integer IDs so old saves keep their exact terrain encoding.
 */
data class BiomeDef(
    val tile: Int,
    val name: String,
    val description: String,
    val fertility: Float,
    val movement: Float,
    val qi: Float,
    val hazard: Float,
    val treeKind: Int = -1,
    val rare: Boolean = false
)

object BiomeSystems {
    val ALL: List<BiomeDef> = listOf(
        BiomeDef(Tile.GRASS, "Verdant Grasslands", "Open fertile plains with abundant grazing and easy settlement.", 1.15f, 1f, 0.08f, 0f),
        BiomeDef(Tile.SAND, "Open Sand", "Bare granular ground with low fertility and easy movement.", 0.12f, 1f, 0.05f, 0f),
        BiomeDef(Tile.HILLS, "Ancient Highlands", "Rolling stone uplands with mineral deposits and elevated spirit currents.", 0.42f, 1f, 0.24f, 0f),
        BiomeDef(Tile.FOREST, "Ancient Forest", "Dense woodland rich in timber, herbs and hidden spirit paths.", 1.05f, 0.82f, 0.18f, 0f, 0),
        BiomeDef(Tile.SAVANNA, "Sunfire Savanna", "Warm golden grasslands where swift herds and great predators roam.", 0.92f, 0.96f, 0.05f, 0f),
        BiomeDef(Tile.JUNGLE, "Emerald Rainforest", "A layered green wilderness of giant trees, rare herbs and venomous life.", 1.28f, 0.72f, 0.16f, 0.0025f, 2),
        BiomeDef(Tile.SWAMP, "Mirefen Wetlands", "Flooded peatlands with medicinal fungi, toxic pools and stubborn life.", 0.9f, 0.62f, 0.2f, 0.004f),
        BiomeDef(Tile.PERMAFROST, "Everfrost", "A frozen frontier where only cold-adapted life thrives.", 0.42f, 0.68f, 0.12f, 0.002f),
        BiomeDef(Tile.MAPLE, "Amberleaf Woods", "Autumn forests whose fallen leaves enrich the soil.", 1.12f, 0.86f, 0.14f, 0f, 1),
        BiomeDef(Tile.MUSHROOM, "Mycelium Wilds", "A living fungal network that recycles death into extraordinary growth.", 1.18f, 0.76f, 0.3f, 0.001f, 2),
        BiomeDef(Tile.ENCHANTED, "Enchanted Glade", "A luminous sanctuary where plants absorb ambient magic.", 1.08f, 0.92f, 0.62f, 0f, 2),
        BiomeDef(Tile.CRYSTAL, "Prismatic Reach", "Crystal outcrops channel qi and conceal valuable mineral seams.", 0.25f, 0.5f, 0.9f, 0.001f, -1),
        BiomeDef(Tile.ARCANE_DESERT, "Runesand Expanse", "Golden dunes etched by ancient mana currents.", 0.34f, 0.74f, 0.72f, 0.002f),
        BiomeDef(Tile.WASTELAND, "Ashen Wastes", "A scarred land with poor soil, dangerous dust and buried relics.", 0.18f, 0.78f, 0.04f, 0.004f),
        BiomeDef(Tile.INFERNAL, "Infernal Marches", "Volcanic ground where fire-born creatures endure extreme heat.", 0.12f, 0.7f, 0.48f, 0.008f),
        BiomeDef(Tile.CORRUPTED, "Blightmoor", "A diseased ecosystem that twists life and slowly consumes fertile ground.", 0.22f, 0.66f, 0.55f, 0.001f),
        BiomeDef(Tile.CELESTIAL, "Celestial Bloom", "A rare sacred biome touched by the upper heavens.", 1.2f, 1.04f, 1.0f, 0f, 2, true),
        BiomeDef(Tile.BIRCH, "Moonbirch Grove", "Pale-barked woodland that shelters quiet spirits and old stories.", 1.02f, 0.88f, 0.22f, 0f, 0),
        BiomeDef(Tile.FLOWER, "Bloomtide Fields", "Flower-rich meadows that sustain pollinators and restorative herbs.", 1.22f, 0.98f, 0.2f, 0f, 2),
        BiomeDef(Tile.CLOVER, "Fortune Cloverlands", "Lucky meadows where rare herbs and precious finds emerge.", 1.15f, 1.02f, 0.32f, 0f, 2),
        BiomeDef(Tile.GARLIC, "Garlicwood Thicket", "A pungent medicinal grove that repels many parasites and curses.", 0.94f, 0.86f, 0.26f, 0f, 1),
        BiomeDef(Tile.LEMON, "Citrus Sunfields", "Bright warm orchards with acidic fruit and resilient wildlife.", 1.08f, 0.96f, 0.12f, 0f, 1),
        BiomeDef(Tile.CANDY, "Sugarfall Expanse", "A strange sugary ecosystem whose edible growth attracts unusual creatures.", 0.98f, 0.9f, 0.08f, 0.001f, 2, true),
        BiomeDef(Tile.ROCKLANDS, "Elderstone Barrens", "Ancient stone shelves with mineral veins and giant-beast nesting grounds.", 0.4f, 0.66f, 0.4f, 0.006f),
        BiomeDef(Tile.PARADOX, "Paradox March", "A fractured region where time, memory and natural cycles behave strangely.", 0.62f, 0.78f, 0.78f, 0.002f, -1, true),
        BiomeDef(Tile.SINGULARITY, "Singularity Mire", "A void-touched wetland that bends matter and draws life toward its center.", 0.5f, 0.58f, 1.0f, 0.006f, -1, true),
        BiomeDef(Tile.TUMOR, "Tumor Bloom", "A hostile living growth that seeds malignant creatures into the surrounding world.", 0.08f, 0.55f, 0.45f, 0.03f, -1, true),
        BiomeDef(Tile.BIOMASS, "Biomass Mire", "A pulsing organic mass that recycles corpses into new hostile life.", 0.16f, 0.68f, 0.38f, 0.012f, -1, true),
        BiomeDef(Tile.PUMPKIN, "Harvest Haunt", "An uncanny harvest ground where animated gourds awaken after dusk.", 0.78f, 0.9f, 0.12f, 0.002f, 2, true),
        BiomeDef(Tile.CYBER, "Cybernetic Wastes", "A machine-grown biome of metallic roots and self-repairing circuitry.", 0.12f, 0.82f, 0.88f, 0.006f, -1, true),
        BiomeDef(Tile.SPIRIT_GROVE, "Spirit Grove", "A sacred woodland where gentle wisps and celestial beasts gather.", 1.25f, 0.98f, 0.88f, 0f, 0, true)
    )

    private val byTile = ALL.associateBy { it.tile }
    fun get(tile: Int): BiomeDef? = byTile[tile]
    fun isBiome(tile: Int): Boolean = byTile.containsKey(tile)
    fun isFertile(tile: Int): Boolean = (get(tile)?.fertility ?: 0f) >= 0.85f
    fun movementMultiplier(tile: Int): Float = get(tile)?.movement ?: 1f
    fun qiAffinity(tile: Int): Float = get(tile)?.qi ?: 0f
    fun environmentalHazard(tile: Int): Float = get(tile)?.hazard ?: 0f
    fun hazardMultiplier(tile: Int, speciesKey: String): Float = when (tile) {
        Tile.JUNGLE -> if (speciesKey in listOf("monkey", "snake", "hyena")) 0.25f else 1f
        Tile.SWAMP -> if (speciesKey in listOf("frog", "crab", "crocodile")) 0.2f else 1f
        Tile.PERMAFROST -> if (speciesKey == "penguin") 0.2f else if (speciesKey == "bear" || speciesKey == "wolf") 0.7f else 1f
        Tile.INFERNAL -> if (speciesKey == "dragon") 0.1f else if (speciesKey == "scorpion") 0.6f else 1f
        Tile.CORRUPTED -> if (speciesKey == "zombie") 0.1f else 1f
        Tile.TUMOR -> if (speciesKey == "tumor") 0.15f else 1f
        Tile.BIOMASS -> if (speciesKey == "biomass") 0.2f else 1f
        Tile.PUMPKIN -> if (speciesKey == "pumpkin") 0.25f else 1f
        Tile.CYBER -> if (speciesKey == "cyborg") 0.2f else 1f
        Tile.SPIRIT_GROVE -> if (speciesKey == "wisp") 0.2f else 1f
        Tile.SINGULARITY -> if (speciesKey == "dragon") 0.35f else 1f
        Tile.WASTELAND, Tile.ARCANE_DESERT -> if (speciesKey == "scorpion") 0.35f else if (speciesKey == "snake") 0.7f else 1f
        else -> 1f
    }
    /**
     * Species-specific terrain preference. Native habitat gives a modest travel advantage;
     * unfamiliar or hostile terrain slows travel without making migration impossible.
     * This affects movement only, never combat speed or creature health.
     */
    fun speciesMovementMultiplier(tile: Int, speciesKey: String): Float {
        val native = when (tile) {
            Tile.JUNGLE -> speciesKey in setOf("monkey", "snake", "hyena", "frog")
            Tile.SWAMP, Tile.SINGULARITY -> speciesKey in setOf("frog", "crab", "crocodile", "snake")
            Tile.PERMAFROST, Tile.SNOW -> speciesKey in setOf("penguin", "bear", "wolf")
            Tile.INFERNAL -> speciesKey in setOf("dragon", "scorpion")
            Tile.ARCANE_DESERT, Tile.WASTELAND -> speciesKey in setOf("scorpion", "snake", "crab")
            Tile.SAVANNA -> speciesKey in setOf("buffalo", "deer", "hyena", "goat")
            Tile.FOREST, Tile.MAPLE, Tile.BIRCH -> speciesKey in setOf("deer", "rabbit", "fox", "wolf", "bear", "monkey")
            Tile.ENCHANTED, Tile.CELESTIAL, Tile.SPIRIT_GROVE -> speciesKey in setOf("fairy", "unicorn", "wisp")
            Tile.ROCKLANDS, Tile.HILLS, Tile.CRYSTAL -> speciesKey in setOf("goat", "buffalo", "scorpion")
            Tile.TUMOR -> speciesKey == "tumor"
            Tile.BIOMASS -> speciesKey == "biomass"
            Tile.PUMPKIN -> speciesKey == "pumpkin"
            Tile.CYBER -> speciesKey == "cyborg"
            else -> false
        }
        val affinity = if (native) 1.12f else when (tile) {
            Tile.SWAMP, Tile.JUNGLE, Tile.PERMAFROST, Tile.INFERNAL, Tile.TUMOR,
            Tile.BIOMASS, Tile.CYBER, Tile.SINGULARITY -> 0.9f
            else -> 0.97f
        }
        return movementMultiplier(tile) * affinity
    }
    fun treeKind(tile: Int): Int = get(tile)?.treeKind ?: -1
    fun spawnerCreature(tile: Int): String? = when (tile) {
        Tile.TUMOR -> "tumor"
        Tile.BIOMASS -> "biomass"
        Tile.PUMPKIN -> "pumpkin"
        Tile.CYBER -> "cyborg"
        Tile.SPIRIT_GROVE -> "wisp"
        else -> null
    }
    fun canSpread(tile: Int): Boolean = isBiome(tile) &&
        tile != Tile.SAND && tile != Tile.HILLS &&
        tile != Tile.TUMOR && tile != Tile.BIOMASS && tile != Tile.PUMPKIN && tile != Tile.CYBER
    fun growStrength(tile: Int): Int = when (tile) {
        Tile.BIRCH, Tile.CELESTIAL, Tile.CLOVER, Tile.FLOWER, Tile.GARLIC,
        Tile.GRASS, Tile.MAPLE, Tile.PARADOX, Tile.ROCKLANDS, Tile.SINGULARITY -> 5
        else -> 6
    }

    /** Growth contest used by the slow world ecology tick. Equal-strength biomes spread rarely. */
    fun winsSpread(source: Int, target: Int, sourceRoll: Int, targetRoll: Int, tieRoll: Float): Boolean {
        if (!canSpread(source) || source == target || Tile.isWater(target) ||
            target == Tile.MOUNTAIN || target == Tile.LAVA || target == Tile.CRYSTAL) return false
        val a = growStrength(source)
        val b = growStrength(target)
        return if (a == b) tieRoll < 0.05f else sourceRoll > targetRoll
    }

    /**
     * Native wildlife carrying suitability. This is habitat capacity, not a hard spawn gate:
     * harsh biomes support fewer animals, while wetlands and productive woodland support more.
     * Special spawner biomes are excluded because their creatures use dedicated world behaviours.
     */
    fun wildlifeSuitability(tile: Int): Float = when (tile) {
        Tile.DEEP, Tile.SHALLOW, Tile.LAVA, Tile.MOUNTAIN, Tile.CRYSTAL -> 0f
        Tile.TUMOR, Tile.BIOMASS, Tile.PUMPKIN, Tile.CYBER -> 0f
        Tile.SWAMP, Tile.JUNGLE, Tile.FOREST, Tile.MAPLE, Tile.BIRCH, Tile.FLOWER,
        Tile.CLOVER, Tile.LEMON, Tile.ENCHANTED, Tile.CELESTIAL, Tile.SPIRIT_GROVE -> 1f
        Tile.GRASS, Tile.FIELD, Tile.MUSHROOM, Tile.SAVANNA, Tile.GARLIC, Tile.CANDY -> 0.9f
        Tile.PERMAFROST, Tile.SNOW -> 0.68f
        Tile.SAND, Tile.ARCANE_DESERT -> 0.62f
        Tile.ROCKLANDS, Tile.HILLS -> 0.58f
        Tile.WASTELAND, Tile.CORRUPTED, Tile.INFERNAL, Tile.PARADOX, Tile.SINGULARITY -> 0.38f
        Tile.SOIL -> 0.82f
        else -> 0.72f
    }

    /** Biome-native fauna tables. Keys are stable species IDs, selected by the world's seeded RNG. */
    fun herbivores(tile: Int): List<String> = when (tile) {
        Tile.JUNGLE -> listOf("monkey", "frog", "deer")
        Tile.SAVANNA -> listOf("buffalo", "deer", "goat")
        Tile.SWAMP -> listOf("frog", "crab")
        Tile.PERMAFROST -> listOf("penguin", "deer", "goat")
        Tile.MAPLE, Tile.BIRCH -> listOf("deer", "rabbit", "sheep")
        Tile.MUSHROOM -> listOf("frog", "sheep", "rabbit")
        Tile.ENCHANTED, Tile.CELESTIAL -> listOf("fairy", "unicorn", "rabbit")
        Tile.CRYSTAL, Tile.ROCKLANDS -> listOf("goat", "buffalo")
        Tile.ARCANE_DESERT -> listOf("crab", "rabbit")
        Tile.WASTELAND, Tile.CORRUPTED -> listOf("rabbit", "crab")
        Tile.FLOWER, Tile.CLOVER -> listOf("rabbit", "deer", "fairy")
        Tile.GARLIC, Tile.LEMON -> listOf("rabbit", "chicken", "goat")
        Tile.CANDY -> listOf("rabbit", "chicken", "frog")
        Tile.PARADOX -> listOf("rabbit", "deer")
        Tile.SINGULARITY -> listOf("frog", "crab")
        Tile.SPIRIT_GROVE -> listOf("fairy", "unicorn")
        else -> listOf("sheep", "cow", "chicken", "rabbit", "deer", "goat")
    }

    fun predators(tile: Int): List<String> = when (tile) {
        Tile.JUNGLE -> listOf("snake", "hyena", "bear")
        Tile.SAVANNA -> listOf("hyena", "wolf", "bear")
        Tile.SWAMP, Tile.SINGULARITY -> listOf("crocodile", "snake", "scorpion")
        Tile.PERMAFROST -> listOf("bear", "wolf")
        Tile.MAPLE, Tile.BIRCH, Tile.FLOWER, Tile.CLOVER, Tile.LEMON -> listOf("fox", "wolf")
        Tile.MUSHROOM, Tile.CANDY, Tile.PARADOX -> listOf("snake", "fox")
        Tile.ENCHANTED, Tile.CELESTIAL -> listOf("wolf", "bear")
        Tile.CRYSTAL, Tile.ROCKLANDS -> listOf("bear", "scorpion")
        Tile.ARCANE_DESERT, Tile.WASTELAND -> listOf("scorpion", "snake")
        Tile.INFERNAL -> listOf("dragon", "scorpion")
        Tile.CORRUPTED -> listOf("zombie", "snake")
        Tile.GARLIC -> listOf("wolf", "fox")
        Tile.TUMOR -> listOf("tumor")
        Tile.BIOMASS -> listOf("biomass")
        Tile.PUMPKIN -> listOf("pumpkin")
        Tile.CYBER -> listOf("cyborg")
        Tile.SPIRIT_GROVE -> listOf("wisp")
        else -> listOf("wolf", "fox", "bear", "cat")
    }

    /** Deterministic climate classification; callers supply seeded noise, never global RNG. */
    fun classify(temp: Float, moisture: Float, rarity: Float, flora: Float): Int {
        if (rarity < 0.012f && temp in 0.32f..0.78f) return Tile.CELESTIAL
        if (rarity in 0.012f..0.018f) return Tile.PARADOX
        if (rarity in 0.018f..0.03f && moisture > 0.65f) return Tile.SINGULARITY
        if (rarity < 0.035f && temp > 0.62f && moisture < 0.42f) return Tile.INFERNAL
        if (rarity < 0.055f && moisture < 0.28f) return Tile.CORRUPTED
        if (temp < 0.17f) return Tile.PERMAFROST
        if (temp in 0.25f..0.36f && moisture in 0.5f..0.75f) return Tile.BIRCH
        if (temp in 0.18f..0.36f && moisture < 0.5f) return Tile.ROCKLANDS
        if (temp > 0.78f && moisture < 0.28f) return Tile.ARCANE_DESERT
        if (temp > 0.72f && moisture < 0.34f && rarity > 0.9f) return Tile.WASTELAND
        if (temp > 0.7f && moisture < 0.48f) return Tile.SAVANNA
        if (temp in 0.55f..0.76f && moisture in 0.55f..0.78f && flora > 0.9f) return Tile.FLOWER
        if (temp in 0.52f..0.75f && moisture in 0.7f..0.82f && rarity in 0.3f..0.7f && flora in 0.35f..0.65f) return Tile.CANDY
        if (temp > 0.68f && moisture in 0.5f..0.7f) return Tile.LEMON
        if (temp in 0.45f..0.7f && moisture in 0.4f..0.65f && rarity > 0.8f) return Tile.CLOVER
        if (temp in 0.35f..0.6f && moisture in 0.3f..0.5f && flora < 0.12f) return Tile.GARLIC
        if (moisture > 0.82f && temp > 0.48f) return if (flora < 0.42f) Tile.SWAMP else Tile.JUNGLE
        if (moisture > 0.69f && temp in 0.35f..0.72f) return if (flora < 0.48f) Tile.MUSHROOM else Tile.ENCHANTED
        if (temp in 0.34f..0.55f && moisture in 0.48f..0.72f) return Tile.MAPLE
        if (rarity < 0.085f && temp > 0.38f) return Tile.CRYSTAL
        return -1
    }

    /** Stable biome palette categories used by map rendering and power descriptions. */
    fun summary(): String = ALL.joinToString("\n") { "• ${it.name}: ${it.description}" }
}
