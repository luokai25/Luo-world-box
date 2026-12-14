package com.luokai.luoworldbox.core

import kotlin.math.floor

enum class WorldSeason(val displayName: String, val growth: Float, val harvest: Float) {
    SPRING("Spring", 1.18f, 1.12f),
    SUMMER("Summer", 1.04f, 1.02f),
    AUTUMN("Autumn", 0.94f, 1.16f),
    WINTER("Winter", 0.68f, 0.72f)
}

enum class ClimatePhenomenon(val displayName: String) {
    QUIET("Quiet skies"),
    AURORA("Aurora"),
    METEOR_SHOWER("Meteor shower"),
    MONSOON("Monsoon front"),
    HEATWAVE("Heatwave"),
    FROST_BLOOM("Frost bloom"),
    SPIRIT_TIDE("Spirit tide")
}

enum class WorldWeather(val displayName: String) {
    CLEAR("Clear skies"), RAIN("Rain"), STORM("Thunderstorm"),
    SNOW("Snowfall"), MIST("Spirit mist"), DROUGHT("Drought winds")
}

data class ClimateSample(
    val season: WorldSeason,
    val weather: WorldWeather,
    val temperature: Float,
    val moisture: Float
)

/**
 * Deterministic latitude-aware seasonal climate. It derives from the existing world clock and
 * seed, so old saves need no new serialized fields and reloading does not reroll the climate.
 */
object WorldClimateSystems {
    private const val WEATHER_PERIOD = 36.0
    private const val CHUNK = 32

    fun seasonAt(world: World, y: Int): WorldSeason {
        val month = world.moon % 12
        val southern = y.toFloat() / world.h > 0.5f
        val localMonth = (month + if (southern) 6 else 0) % 12
        return when ((localMonth / 3).coerceIn(0, 3)) {
            0 -> WorldSeason.SPRING
            1 -> WorldSeason.SUMMER
            2 -> WorldSeason.AUTUMN
            else -> WorldSeason.WINTER
        }
    }

    private fun temperatureAt(tile: Int, season: WorldSeason, y: Int, height: Int): Float {
        val latitude = kotlin.math.abs(y / height.toFloat() - 0.5f) * 2f
        val seasonTemp = when (season) {
            WorldSeason.SPRING -> 0.08f
            WorldSeason.SUMMER -> 0.25f
            WorldSeason.AUTUMN -> -0.02f
            WorldSeason.WINTER -> -0.25f
        }
        val biomeTemp = when (tile) {
            Tile.PERMAFROST, Tile.SNOW, Tile.DEEP, Tile.MOUNTAIN -> -0.22f
            Tile.INFERNAL, Tile.ARCANE_DESERT, Tile.SAND, Tile.SAVANNA -> 0.18f
            Tile.JUNGLE, Tile.SWAMP -> 0.12f
            else -> 0f
        }
        return (0.52f + seasonTemp - latitude * 0.16f + biomeTemp).coerceIn(0f, 1f)
    }

    private fun moistureAt(tile: Int): Float = when (tile) {
        Tile.SWAMP, Tile.JUNGLE, Tile.MUSHROOM, Tile.SPIRIT_GROVE -> 0.88f
        Tile.FOREST, Tile.MAPLE, Tile.BIRCH, Tile.FLOWER -> 0.68f
        Tile.SAND, Tile.ARCANE_DESERT, Tile.WASTELAND, Tile.INFERNAL -> 0.16f
        Tile.SAVANNA, Tile.GRASS, Tile.CLOVER -> 0.42f
        Tile.PERMAFROST, Tile.SNOW -> 0.34f
        else -> 0.5f
    }

    private fun weatherAt(
        world: World, x: Int, y: Int, season: WorldSeason, temperature: Float, moisture: Float
    ): WorldWeather {
        val epoch = floor(world.time / WEATHER_PERIOD).toInt()
        val roll = random01(world.seed, x / CHUNK, y / CHUNK, epoch)
        return when {
            temperature < 0.25f && moisture > 0.22f && roll < 0.42f -> WorldWeather.SNOW
            moisture > 0.72f && roll < 0.16f -> WorldWeather.STORM
            moisture > 0.48f && roll < 0.43f -> WorldWeather.RAIN
            season == WorldSeason.AUTUMN && roll < 0.22f -> WorldWeather.MIST
            temperature > 0.72f && moisture < 0.32f && roll < 0.34f -> WorldWeather.DROUGHT
            else -> WorldWeather.CLEAR
        }
    }

    /**
     * Regional phenomena are derived from the world seed, local climate and climate epoch.
     * They therefore remain stable across save/load and do not need extra serialized state.
     */
    fun phenomenonAt(world: World, x: Int, y: Int): ClimatePhenomenon {
        val cx = x.coerceIn(0, world.w - 1)
        val cy = y.coerceIn(0, world.h - 1)
        val sample = sampleAt(world, cx, cy)
        val tile = world.tileAt(cx, cy)
        val epoch = floor(world.time / WEATHER_PERIOD).toInt()
        val roll = random01(world.seed xor -3335678366873096957L, cx / CHUNK, cy / CHUNK, epoch)
        return when {
            sample.season == WorldSeason.WINTER && sample.temperature < 0.4f && roll < 0.16f ->
                ClimatePhenomenon.AURORA
            roll < 0.012f -> ClimatePhenomenon.METEOR_SHOWER
            (sample.weather == WorldWeather.RAIN || sample.weather == WorldWeather.STORM) &&
                sample.moisture > 0.65f && roll < 0.42f -> ClimatePhenomenon.MONSOON
            sample.weather == WorldWeather.DROUGHT && sample.temperature > 0.7f ->
                ClimatePhenomenon.HEATWAVE
            sample.season == WorldSeason.WINTER && sample.temperature < 0.28f &&
                sample.moisture > 0.3f && roll < 0.45f -> ClimatePhenomenon.FROST_BLOOM
            BiomeSystems.qiAffinity(tile) >= 0.55f && roll < 0.18f ->
                ClimatePhenomenon.SPIRIT_TIDE
            else -> ClimatePhenomenon.QUIET
        }
    }

    fun sampleAt(world: World, x: Int, y: Int): ClimateSample {
        val cx = x.coerceIn(0, world.w - 1)
        val cy = y.coerceIn(0, world.h - 1)
        val tile = world.tileAt(cx, cy)
        val season = seasonAt(world, cy)
        val temperature = temperatureAt(tile, season, cy, world.h)
        val moisture = moistureAt(tile)
        val weather = weatherAt(world, cx, cy, season, temperature, moisture)
        return ClimateSample(season, weather, temperature, moisture)
    }

    fun growthMultiplier(world: World): Float {
        // The map's two hemispheres have opposite seasons; use the world-equator average.
        val north = seasonAt(world, world.h / 4)
        val south = seasonAt(world, world.h * 3 / 4)
        return ((north.growth + south.growth) * 0.5f).coerceIn(0.65f, 1.2f)
    }

    fun harvestMultiplier(world: World, x: Int, y: Int): Float {
        val sample = sampleAt(world, x, y)
        val tile = world.tileAt(x.coerceIn(0, world.w - 1), y.coerceIn(0, world.h - 1))
        val tropical = tile == Tile.JUNGLE || tile == Tile.SWAMP ||
            tile == Tile.MUSHROOM || tile == Tile.INFERNAL
        val seasonal = if (tropical) 1f + (sample.season.harvest - 1f) * 0.35f else sample.season.harvest
        val weather = when (sample.weather) {
            WorldWeather.RAIN -> 1.12f
            WorldWeather.STORM -> 1.08f
            WorldWeather.DROUGHT -> 0.72f
            WorldWeather.SNOW -> 0.82f
            WorldWeather.MIST -> 1.03f
            WorldWeather.CLEAR -> 1f
        }
        val phenomenon = when (phenomenonAt(world, x, y)) {
            ClimatePhenomenon.MONSOON -> 1.05f
            ClimatePhenomenon.HEATWAVE -> 0.9f
            ClimatePhenomenon.FROST_BLOOM -> 0.95f
            ClimatePhenomenon.SPIRIT_TIDE -> 1.03f
            else -> 1f
        }
        var volcanicNeighbours = 0
        for (oy in -1..1) for (ox in -1..1) {
            if (ox == 0 && oy == 0) continue
            val nx = x + ox
            val ny = y + oy
            if (nx in 0 until world.w && ny in 0 until world.h) {
                val nearby = world.tileAt(nx, ny)
                if (nearby == Tile.ROCKLANDS || nearby == Tile.MOUNTAIN) volcanicNeighbours++
            }
        }
        val volcanicSoil = volcanicSoilMultiplier(tile, volcanicNeighbours)
        return (seasonal * weather * phenomenon * volcanicSoil).coerceIn(0.5f, 1.35f)
    }

    /** Fertile ash-rich soil persists beside cooled volcanic rock and mountain cones. */
    fun volcanicSoilMultiplier(tile: Int, adjacentVolcanicTiles: Int): Float =
        if (tile == Tile.SOIL && adjacentVolcanicTiles.coerceAtLeast(0) >= 2) 1.12f else 1f

    fun creatureHazard(world: World, tile: Int, speciesKey: String, x: Int, y: Int): Float {
        val coldAdapted = speciesKey == "penguin" || speciesKey == "bear" ||
            speciesKey == "wolf" || speciesKey == "dragon" || speciesKey == "wisp"
        val heatAdapted = speciesKey == "scorpion" || speciesKey == "snake" ||
            speciesKey == "dragon" || speciesKey == "buffalo"
        val coldHabitat = tile == Tile.SAVANNA || tile == Tile.JUNGLE || tile == Tile.SWAMP ||
            tile == Tile.GRASS || tile == Tile.FOREST || tile == Tile.FLOWER
        val hotHabitat = tile == Tile.SAND || tile == Tile.SAVANNA ||
            tile == Tile.ARCANE_DESERT || tile == Tile.WASTELAND
        if (!coldHabitat && !hotHabitat) return 0f

        val cx = x.coerceIn(0, world.w - 1)
        val cy = y.coerceIn(0, world.h - 1)
        val season = seasonAt(world, cy)
        val temperature = temperatureAt(tile, season, cy, world.h)
        var hazard = 0f
        if (season == WorldSeason.WINTER && !coldAdapted && coldHabitat) hazard += 0.00045f
        if (temperature > 0.78f && !heatAdapted && hotHabitat) hazard += 0.00035f
        if (hotHabitat && !heatAdapted) {
            val moisture = SurfaceWaterSystems.soilMoistureAt(world, cy * world.w + cx)
            if (moisture < 0.24f) hazard += (0.24f - moisture) * 0.0012f
        }
        if ((!heatAdapted || !coldAdapted) && (hotHabitat || coldHabitat)) {
            val weather = weatherAt(world, cx, cy, season, temperature, moistureAt(tile))
            if (weather == WorldWeather.DROUGHT && !heatAdapted) hazard += 0.0002f
            if (weather == WorldWeather.SNOW && !coldAdapted) hazard += 0.00015f
        }
        return hazard.coerceAtMost(0.001f)
    }

    fun atlasSummary(world: World, x: Int = world.w / 2, y: Int = world.h / 2): String {
        val sample = sampleAt(world, x, y)
        return buildString {
            appendLine("Local season: ${sample.season.displayName}")
            appendLine("Current weather: ${sample.weather.displayName}")
            appendLine("Regional phenomenon: ${phenomenonAt(world, x, y).displayName}")
            appendLine("Temperature index: ${(sample.temperature * 100).toInt()}/100")
            appendLine("Moisture index: ${(sample.moisture * 100).toInt()}/100")
            appendLine()
            appendLine("The northern and southern hemispheres run opposite seasons.")
            appendLine("Season and weather influence biome spread, harvest yield and creature survival.")
            appendLine("Climate is seed-stable and derived from the world clock, so it survives save/load without extra save fields.")
        }
    }

    private fun random01(seed: Long, x: Int, y: Int, epoch: Int): Float {
        var z = seed xor (x.toLong() * -7046029254386353131L) xor
            (y.toLong() * -4658895280553007687L) xor (epoch.toLong() * -7723592293110705685L)
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        z = z xor (z ushr 31)
        return ((z ushr 40) and 0xFFFFFFL).toFloat() / 16777215f
    }
}
