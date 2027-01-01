package com.luokai.luoworldbox.core

/** Procedural locomotion family; terrain-specific swimming/flying/climbing still uses Species traits. */
enum class SpeciesGait { WALK, HOP, CRAWL }

data class SpeciesEcologyProfile(
    val speciesKey: String,
    val movementHabitats: Set<Int> = emptySet(),
    val hazardResistance: Map<Int, Float> = emptyMap(),
    val gait: SpeciesGait = SpeciesGait.WALK,
    val cadence: Float = 1f
)

/**
 * Shared species ecology contract used by biome movement, hazard resistance and creature motion.
 * Species IDs remain owned by Sp; this registry adds behaviour without changing save encoding.
 */
object SpeciesEcologySystems {
    private val hostileMovementTiles = setOf(
        Tile.SWAMP, Tile.JUNGLE, Tile.PERMAFROST, Tile.INFERNAL,
        Tile.TUMOR, Tile.BIOMASS, Tile.CYBER, Tile.SINGULARITY
    )

    private val defaults = Sp.all.associate { it.key to SpeciesEcologyProfile(it.key) }
    private val overrides = listOf(
        SpeciesEcologyProfile("monkey", setOf(Tile.JUNGLE, Tile.FOREST, Tile.MAPLE, Tile.BIRCH), mapOf(Tile.JUNGLE to 0.25f)),
        SpeciesEcologyProfile("snake", setOf(Tile.JUNGLE, Tile.SWAMP, Tile.SINGULARITY, Tile.ARCANE_DESERT, Tile.WASTELAND),
            mapOf(Tile.JUNGLE to 0.25f, Tile.WASTELAND to 0.7f, Tile.ARCANE_DESERT to 0.7f), SpeciesGait.CRAWL, 0.82f),
        SpeciesEcologyProfile("hyena", setOf(Tile.JUNGLE, Tile.SAVANNA), mapOf(Tile.JUNGLE to 0.25f), cadence = 1.22f),
        SpeciesEcologyProfile("frog", setOf(Tile.JUNGLE, Tile.SWAMP, Tile.SINGULARITY), mapOf(Tile.SWAMP to 0.2f), SpeciesGait.HOP, 1.22f),
        SpeciesEcologyProfile("crab", setOf(Tile.SWAMP, Tile.SINGULARITY, Tile.ARCANE_DESERT, Tile.WASTELAND), mapOf(Tile.SWAMP to 0.2f), SpeciesGait.CRAWL, 0.82f),
        SpeciesEcologyProfile("crocodile", setOf(Tile.SWAMP, Tile.SINGULARITY), mapOf(Tile.SWAMP to 0.2f)),
        SpeciesEcologyProfile("penguin", setOf(Tile.PERMAFROST, Tile.SNOW), mapOf(Tile.PERMAFROST to 0.2f), cadence = 1.34f),
        SpeciesEcologyProfile("bear", setOf(Tile.PERMAFROST, Tile.SNOW, Tile.FOREST, Tile.MAPLE, Tile.BIRCH), mapOf(Tile.PERMAFROST to 0.7f), cadence = 0.72f),
        SpeciesEcologyProfile("wolf", setOf(Tile.PERMAFROST, Tile.SNOW, Tile.FOREST, Tile.MAPLE, Tile.BIRCH), mapOf(Tile.PERMAFROST to 0.7f)),
        SpeciesEcologyProfile("dragon", setOf(Tile.INFERNAL), mapOf(Tile.INFERNAL to 0.1f, Tile.SINGULARITY to 0.35f), cadence = 1.08f),
        SpeciesEcologyProfile("scorpion", setOf(Tile.INFERNAL, Tile.ARCANE_DESERT, Tile.WASTELAND, Tile.ROCKLANDS, Tile.HILLS, Tile.CRYSTAL),
            mapOf(Tile.INFERNAL to 0.6f, Tile.WASTELAND to 0.35f, Tile.ARCANE_DESERT to 0.35f), SpeciesGait.CRAWL, 0.82f),
        SpeciesEcologyProfile("zombie", hazardResistance = mapOf(Tile.CORRUPTED to 0.1f)),
        SpeciesEcologyProfile("buffalo", setOf(Tile.SAVANNA, Tile.ROCKLANDS, Tile.HILLS), cadence = 0.72f),
        SpeciesEcologyProfile("deer", setOf(Tile.SAVANNA, Tile.FOREST, Tile.MAPLE, Tile.BIRCH), cadence = 1.22f),
        SpeciesEcologyProfile("goat", setOf(Tile.SAVANNA, Tile.ROCKLANDS, Tile.HILLS)),
        SpeciesEcologyProfile("rabbit", setOf(Tile.FOREST, Tile.MAPLE, Tile.BIRCH), gait = SpeciesGait.HOP, cadence = 1.22f),
        SpeciesEcologyProfile("fox", setOf(Tile.FOREST, Tile.MAPLE, Tile.BIRCH)),
        SpeciesEcologyProfile("fairy", setOf(Tile.ENCHANTED, Tile.CELESTIAL, Tile.SPIRIT_GROVE), cadence = 1.08f),
        SpeciesEcologyProfile("unicorn", setOf(Tile.ENCHANTED, Tile.CELESTIAL, Tile.SPIRIT_GROVE), cadence = 1.08f),
        SpeciesEcologyProfile("tumor", setOf(Tile.TUMOR), mapOf(Tile.TUMOR to 0.15f)),
        SpeciesEcologyProfile("biomass", setOf(Tile.BIOMASS), mapOf(Tile.BIOMASS to 0.2f)),
        SpeciesEcologyProfile("pumpkin", setOf(Tile.PUMPKIN), mapOf(Tile.PUMPKIN to 0.25f)),
        SpeciesEcologyProfile("cyborg", setOf(Tile.CYBER), mapOf(Tile.CYBER to 0.2f)),
        SpeciesEcologyProfile("wisp", setOf(Tile.SPIRIT_GROVE), mapOf(Tile.SPIRIT_GROVE to 0.2f), cadence = 1.08f),
        SpeciesEcologyProfile("chicken", cadence = 1.34f)
    ).associateBy { it.speciesKey }

    private val profiles = defaults + overrides

    fun profile(speciesKey: String): SpeciesEcologyProfile =
        profiles[speciesKey] ?: SpeciesEcologyProfile(speciesKey)

    fun allProfiles(): List<SpeciesEcologyProfile> = profiles.values.toList()

    /** Native ground is faster; harsh unfamiliar ground slows but never blocks migration. */
    fun movementAffinity(tile: Int, speciesKey: String): Float {
        val species = profile(speciesKey)
        return when {
            tile in species.movementHabitats -> 1.12f
            tile in hostileMovementTiles -> 0.9f
            else -> 0.97f
        }
    }

    fun hazardMultiplier(tile: Int, speciesKey: String): Float =
        profile(speciesKey).hazardResistance[tile] ?: 1f
}
