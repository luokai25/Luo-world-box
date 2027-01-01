package com.luokai.luoworldbox.core

import com.luokai.luoworldbox.core.civ.*
import java.io.Serializable
import java.util.Random
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

const val YEAR_SEC = 12f
const val MONTH_SEC = 1f
const val MOONS_PER_AGE = 600
const val STEP = 0.25f

const val DAY_SEC = 60f
private const val CELL = 8

private val MONTHS = arrayOf(
    "Monolith", "Musch", "Greguary", "Thulmin", "Orvel", "Sunreach",
    "Ashfall", "Harvend", "Duskmoon", "Frostwane", "Emberly", "Yulend"
)

private val KINGDOM_COLORS = intArrayOf(
    0xFF3B82F6.toInt(), 0xFFEF4444.toInt(), 0xFF22C55E.toInt(), 0xFFEAB308.toInt(),
    0xFFA855F7.toInt(), 0xFF06B6D4.toInt(), 0xFFF97316.toInt(), 0xFFEC4899.toInt(),
    0xFF84CC16.toInt(), 0xFF14B8A6.toInt(), 0xFFF43F5E.toInt(), 0xFF8B5CF6.toInt()
)

class World(val w: Int, val h: Int, val seed: Long) : Serializable {
    val tiles = ByteArray(w * h)
    val fire = ByteArray(w * h)
    val ore = ByteArray(w * h)
    val bld = IntArray(w * h)            // village id + 1 when a house stands here

    val creatures = ArrayList<Creature>()
    val villages = ArrayList<Village>()
    val kingdoms = ArrayList<Kingdom>()
    val zones = ArrayList<Zone>()
    val wars = HashSet<Long>()
    val laws = Laws()
    val sects = ArrayList<Sect>()
    val islands = ArrayList<SkyIsland>()
    var skyId: ShortArray? = null
    val discovered = BooleanArray(com.luokai.luoworldbox.core.civ.Content.TECHS.size)
    val eraFirst = BooleanArray(12)
    var qi: FloatArray = FloatArray(0)
    var qiMax: FloatArray = FloatArray(0)
    var qiW: Int = 0
    var nextSectId: Int = 1
    var beastsAwakened: Int = 0
    // Nullable so Java-serialized saves written before the pantheon remain readable.
    var divineEntities: ArrayList<DivineBeing>? = ArrayList()
    var nextDivineId: Int = 1
    val history = ArrayList<String>()
    val popHistory = ArrayList<Int>()
    private var lastAge = -1
    private var accPop = 0f
    @Transient private var toastList: ArrayList<String>? = null
    @Transient private var soundList: ArrayList<String>? = null
    private val burning = ArrayList<Int>()
    @Transient private var burningMembership: BooleanArray? = null
    @Transient private var movementQueue: ArrayList<Creature>? = null
    @Transient private var movementSnapshotX: FloatArray? = null
    @Transient private var movementSnapshotY: FloatArray? = null
    @Transient private var movementSnapshotAlive: BooleanArray? = null
    @Transient private var movementAdaptation: FloatArray? = null
    @Transient private var movementFlood: FloatArray? = null
    @Transient private var kindCountCache: IntArray? = null
    val rnd = Random(seed xor 0x5DEECE66DL)

    var time = 0.0
    var totalDeaths = 0
    private var nextCreatureId = 1
    private var nextVillageId = 1
    private var nextKingdomId = 1
    private var accSlow = 0f
    @Transient var night = false
    // Scale population headroom with map area rather than a low fixed ceiling.
    private val maxSapients: Int get() = (w.toLong() * h / 64L).coerceIn(1200L, 16000L).toInt()
    private val maxAnimals: Int get() = (w.toLong() * h / 90L).coerceIn(1800L, 20000L).toInt()
    private val maxMonsters: Int get() = 300
    private var accKingdom = 0f
    private var accGeology = 0f

    // renderer bookkeeping (not saved)
    @Transient var dirtyMin = 0
    @Transient var dirtyMax = -1
    @Transient private var grid: Array<ArrayList<Creature>>? = null
    @Transient private var fxList: ArrayList<Fx>? = null
    private var gw = 0
    private var gh = 0

    // ---------------------------------------------------------------- time
    val moon: Int get() = (time / MONTH_SEC).toInt()
    val year: Int get() = moon / 12 + 1
    val monthName: String get() = MONTHS[moon % 12]
    val ageIdx: Int get() = (moon / MOONS_PER_AGE) % WorldAges.ALL.size
    val age: AgeDef get() = WorldAges.ALL[ageIdx]
    val moonsLeft: Int get() = MOONS_PER_AGE - moon % MOONS_PER_AGE

    /** 0 = full daylight, 1 = deep night. A day lasts DAY_SEC seconds of simulated time. */
    fun nightLevel(): Float {
        val p = ((time % DAY_SEC) / DAY_SEC).toFloat()
        return when {
            p < 0.60f -> 0f
            p < 0.72f -> (p - 0.60f) / 0.12f
            p < 0.92f -> 1f
            else -> ((1f - p) / 0.08f).coerceIn(0f, 1f)
        }
    }

    fun skipToNextAge() {
        time = ((moon / MOONS_PER_AGE + 1) * MOONS_PER_AGE).toDouble() * MONTH_SEC
    }

    // ---------------------------------------------------------------- dirty tracking
    fun markAllDirty() { dirtyMin = 0; dirtyMax = h - 1 }
    fun dirtyRow(y: Int) {
        if (dirtyMax < dirtyMin) { dirtyMin = y; dirtyMax = y } else {
            if (y < dirtyMin) dirtyMin = y
            if (y > dirtyMax) dirtyMax = y
        }
    }
    fun clearDirty() { dirtyMin = h; dirtyMax = -1 }

    fun burningTiles(): List<Int> = burning

    fun fxs(): ArrayList<Fx> {
        var f = fxList
        if (f == null) { f = ArrayList(); fxList = f }
        return f
    }

    /** Writes an event to the world history and queues an on-screen toast. */
    fun log(msg: String) {
        history.add("Year $year, $monthName: $msg")
        if (history.size > 300) history.removeAt(0)
        var t = toastList
        if (t == null) { t = ArrayList(); toastList = t }
        if (t.size < 12) t.add(msg)
    }

    fun sound(name: String) {
        var l = soundList
        if (l == null) { l = ArrayList(); soundList = l }
        if (l.size < 8) l.add(name)
    }

    fun drainSounds(): List<String> {
        val l = soundList ?: return emptyList()
        if (l.isEmpty()) return emptyList()
        val out = ArrayList(l.distinct())
        l.clear()
        return out
    }

    fun drainToasts(): List<String> {
        val t = toastList ?: return emptyList()
        if (t.isEmpty()) return emptyList()
        val out = ArrayList(t)
        t.clear()
        return out
    }

    fun tileAt(x: Int, y: Int): Int = tiles[y * w + x].toInt()
    /** Seed-stable surface chemistry lookup; derived from terrain and tectonic geology. */
    fun chemicalSampleAt(x: Int, y: Int): WorldChemicalSample {
        if (!inBounds(x, y)) return WorldChemicalSample.EMPTY
        val tile = tileAt(x, y)
        val geology = GeologySystems.sampleAt(seed, w, h, x, y)
        return WorldChemistry.sampleAt(seed, w, h, x, y, tile, geology)
    }

    fun inBounds(x: Int, y: Int) = x in 0 until w && y in 0 until h

    fun setTile(i: Int, t: Int) {
        if (tiles[i].toInt() == t) return
        tiles[i] = t.toByte()
        RoadSystems.onTerrainChanged(this, i, t)
        val x = i % w
        val y = i / w
        if (qi.isNotEmpty()) refreshQiAt(x, y)
        if (y > 0) dirtyRow(y - 1)
        dirtyRow(y)
        if (y < h - 1) dirtyRow(y + 1)
    }

    // ---------------------------------------------------------------- spatial grid
    private fun rebuildGrid() {
        gw = w / CELL + 1
        gh = h / CELL + 1
        var g = grid
        if (g == null || g.size != gw * gh) {
            g = Array(gw * gh) { ArrayList<Creature>() }
            grid = g
        }
        for (l in g) l.clear()
        for (c in creatures) {
            if (!c.alive) continue
            val cx = (c.x.toInt() / CELL).coerceIn(0, gw - 1)
            val cy = (c.y.toInt() / CELL).coerceIn(0, gh - 1)
            g[cy * gw + cx].add(c)
        }
    }

    fun nearest(x: Float, y: Float, r: Float, self: Creature?, f: (Creature) -> Boolean): Creature? {
        val g = grid ?: return null
        val c0 = ((x - r).toInt() / CELL).coerceIn(0, gw - 1)
        val c1 = ((x + r).toInt() / CELL).coerceIn(0, gw - 1)
        val r0 = ((y - r).toInt() / CELL).coerceIn(0, gh - 1)
        val r1 = ((y + r).toInt() / CELL).coerceIn(0, gh - 1)
        var best: Creature? = null
        var bd = r * r
        for (cy in r0..r1) for (cx in c0..c1) {
            for (o in g[cy * gw + cx]) {
                if (o === self || !o.alive || o.inside) continue
                val dx = o.x - x
                val dy = o.y - y
                val d = dx * dx + dy * dy
                if (d < bd && f(o)) { bd = d; best = o }
            }
        }
        return best
    }

    fun forEachNear(x: Float, y: Float, r: Float, f: (Creature) -> Unit) {
        // grid may be stale between steps; use the creature list when the radius is large
        val r2 = r * r
        if (r > 24f || grid == null) {
            for (c in creatures) if (c.alive) {
                val dx = c.x - x; val dy = c.y - y
                if (dx * dx + dy * dy <= r2) f(c)
            }
            return
        }
        val g = grid!!
        val c0 = ((x - r).toInt() / CELL).coerceIn(0, gw - 1)
        val c1 = ((x + r).toInt() / CELL).coerceIn(0, gw - 1)
        val r0 = ((y - r).toInt() / CELL).coerceIn(0, gh - 1)
        val r1 = ((y + r).toInt() / CELL).coerceIn(0, gh - 1)
        for (cy in r0..r1) for (cx in c0..c1) {
            val cell = g[cy * gw + cx]
            for (k in 0 until cell.size) {
                val o = cell[k]
                if (!o.alive) continue
                val dx = o.x - x; val dy = o.y - y
                if (dx * dx + dy * dy <= r2) f(o)
            }
        }
    }

    fun creatureAt(x: Float, y: Float, r: Float = 2f): Creature? {
        var best: Creature? = null
        var bd = r * r
        for (c in creatures) {
            if (!c.alive || c.inside) continue
            val dx = c.x - x; val dy = c.y - y
            val d = dx * dx + dy * dy
            if (d < bd) { bd = d; best = c }
        }
        return best
    }

    // ---------------------------------------------------------------- main simulation loop
    /**
     * Advances the world in stable domain order. This is the single orchestration point for
     * gameplay systems; renderers and UI must observe state, never advance simulation systems.
     * Keep the order explicit because creature actions can create fire, damage, construction,
     * and political consequences that later phases consume in the same frame.
     */
    fun step(dt: Float) {
        time += dt
        night = nightLevel() > 0.5f
        stepLivingWorld(dt)
        stepEnvironmentalWorld(dt)
        stepWorldHistory(dt)
        stepCivilizationWorld(dt)
        stepTransientWorldEffects(dt)
    }

    /** Real-time entities and spatial indexes: creatures act before the environment resolves. */
    private fun stepLivingWorld(dt: Float) {
        rebuildGrid()
        stepCreatures(dt)
        TowerSystems.tick(this, dt)
        creatures.removeAll { !it.alive }
    }

    /** Terrain, fire, weather zones, nature, geology and biome ecology share this phase. */
    private fun stepEnvironmentalWorld(dt: Float) {
        stepFire()
        stepZones(dt)
        stepNature()
        accGeology += dt
        if (accGeology >= 24f) {
            accGeology %= 24f
            stepGeology()
        }
        if (time % 24.0 < dt.toDouble()) {
            stepBiomeSpread()
            stepBiomeSpawners()
        }
    }

    /** Slow historical sampling is separate from active simulation and never drives rendering. */
    private fun stepWorldHistory(dt: Float) {
        val ai = ageIdx
        if (lastAge < 0) lastAge = ai
        else if (ai != lastAge) { lastAge = ai; log("${WorldAges.ALL[ai].name} has begun") }
        accPop += dt
        if (accPop >= 5f) {
            accPop = 0f
            popHistory.add(population())
            if (popHistory.size > 400) popHistory.removeAt(0)
        }
    }

    /** Civilization and meta-simulation run at bounded rates, independent of render frequency. */
    private fun stepCivilizationWorld(dt: Float) {
        accSlow += dt
        if (accSlow >= 1f) {
            accSlow -= 1f
            stepVillages(1f)
            stepSapientsOnce()
            civQiTick()
            for (cr in creatures) if (cr.alive && (cr.realm > 0 || cr.talent > 0.5f)) cultTick(cr)
        }
        accKingdom += dt
        if (accKingdom >= 8f) {
            accKingdom -= 8f
            stepDiplomacy()
            civShare()
            updateSects()
            IdentitySystems.tick(this)
            PoliticsSystems.tick(this)
            SubspeciesSystems.tick(this)
            GodSystems.tick(this, 8f)
            RoadSystems.advance(this)
            ScientificDiscoverySystems.tick(this, 8f)
            MetallurgySystems.tick(this, 8f)
            IndustrialChemistrySystems.tick(this, 8f)
            MedicalSystems.tick(this, 8f)
            EpidemicSystems.tick(this, 8f)
        }
    }

    /** Visual effects are aged last; they are presentation state, not gameplay authority. */
    private fun stepTransientWorldEffects(dt: Float) {
        val effects = fxs()
        var index = 0
        while (index < effects.size) {
            val effect = effects[index]
            effect.t += dt
            if (effect.t >= effect.life) effects.removeAt(index) else index++
        }
    }

    /** Slow, local biome competition keeps ecosystems alive without scanning the whole map. */
    private fun stepBiomeSpread() {
        // The Age of Dark acts as a dormant/declining age: biome fronts stop advancing.
        if (ageIdx == 2) return
        val seasonalGrowth = WorldClimateSystems.growthMultiplier(this)
        val attempts = (w * h / 1800f * WorldAges.ALL[ageIdx].growth * seasonalGrowth).toInt().coerceIn(1, 3500)
        repeat(attempts) {
            val x = rnd.nextInt(w)
            val y = rnd.nextInt(h)
            val source = tiles[y * w + x].toInt()
            if (!BiomeSystems.isBiome(source)) return@repeat
            val nx = x + rnd.nextInt(3) - 1
            val ny = y + rnd.nextInt(3) - 1
            if (!inBounds(nx, ny)) return@repeat
            val targetIndex = ny * w + nx
            val target = tiles[targetIndex].toInt()
            val sourceStrength = BiomeSystems.growStrength(source)
            val targetStrength = BiomeSystems.growStrength(target)
            val sourceMoisture = SurfaceWaterSystems.soilMoistureAt(this, y * w + x)
            val growthChance = SurfaceWaterSystems.biomeSpreadMultiplier(source, sourceMoisture)
            if (rnd.nextFloat() <= growthChance && BiomeSystems.winsSpread(
                    source, target,
                    rnd.nextInt(sourceStrength + 1),
                    rnd.nextInt(targetStrength + 1),
                    rnd.nextFloat()
                )) setTile(targetIndex, source)
        }
    }

    private fun stepBiomeSpawners() {
        val attempts = (w * h / 1800).coerceIn(1, 2800)
        repeat(attempts) {
            val x = rnd.nextInt(w)
            val y = rnd.nextInt(h)
            val key = BiomeSystems.spawnerCreature(tileAt(x, y)) ?: return@repeat
            if (rnd.nextFloat() < 0.22f) spawnAt(key, x + 0.5f, y + 0.5f, 1)
        }
    }

    /**
     * Samples a handful of tectonic locations on a slow cadence. The plate field is derived
     * from the world seed, so no per-tile geology arrays or save migration are required.
     */
    /** Approximate elevation tiers used by the slow hydrology/erosion pass. */
    private fun terrainHeight(tile: Int): Int = when (tile) {
        Tile.DEEP -> -3
        Tile.SHALLOW -> -2
        Tile.SAND, Tile.SWAMP -> 0
        Tile.SOIL, Tile.GRASS, Tile.FOREST, Tile.FIELD, Tile.SAVANNA,
        Tile.JUNGLE, Tile.MAPLE, Tile.BIRCH, Tile.FLOWER, Tile.CLOVER -> 1
        Tile.HILLS, Tile.ROCKLANDS -> 2
        Tile.MOUNTAIN, Tile.SNOW, Tile.PERMAFROST -> 3
        Tile.LAVA, Tile.INFERNAL -> 2
        else -> 1
    }

    private fun stepGeology() {
        // Bounded hydrology work: a rotating tile budget avoids scanning huge maps every tick.
        SurfaceWaterSystems.advance(this, (w * h / 160).coerceIn(64, 1200))
        repeat(8) {
            val x = rnd.nextInt(w)
            val y = rnd.nextInt(h)
            val geology = GeologySystems.sampleAt(seed, w, h, x, y)
            val tileIndex = y * w + x
            val currentHeight = terrainHeight(tiles[tileIndex].toInt())
            var adjacentWater = 0
            var lowerNeighbors = 0
            val elevationNeighborhood = IntArray(9) { currentHeight }
            for (oy in -1..1) for (ox in -1..1) {
                if (ox == 0 && oy == 0) continue
                val nx = x + ox
                val ny = y + oy
                if (!inBounds(nx, ny)) continue
                val neighborTile = tileAt(nx, ny)
                val neighborHeight = terrainHeight(neighborTile)
                elevationNeighborhood[(oy + 1) * 3 + ox + 1] = neighborHeight
                if (Tile.isWater(neighborTile)) adjacentWater++
                if (neighborHeight < currentHeight) lowerNeighbors++
            }
            val downhillSlope = HydrologySystems.steepestSlope(elevationNeighborhood)
            val climate = WorldClimateSystems.sampleAt(this, x, y)
            val precipitation = when (climate.weather) {
                WorldWeather.RAIN -> 0.35f
                WorldWeather.STORM -> 0.72f
                WorldWeather.SNOW -> 0.12f
                else -> 0f
            }
            val snowmelt = if (climate.temperature > 0.48f &&
                (climate.season == WorldSeason.SPRING || climate.season == WorldSeason.SUMMER)) {
                when (tiles[tileIndex].toInt()) {
                    Tile.SNOW, Tile.PERMAFROST -> 0.28f
                    else -> 0f
                }
            } else 0f
            val erosion = GeologySystems.runoffPressure(
                tiles[tileIndex].toInt(), adjacentWater, lowerNeighbors,
                precipitation, snowmelt, downhillSlope
            )
            val evolved = GeologySystems.evolveTerrain(tiles[tileIndex].toInt(), geology, erosion, rnd.nextFloat())
            if (evolved != tiles[tileIndex].toInt()) {
                setTile(tileIndex, evolved)
                if (evolved == Tile.MOUNTAIN && geology.stress > 0.8f &&
                    ore[tileIndex].toInt() == 0 && rnd.nextFloat() < 0.1f) ore[tileIndex] = 1
            }

            val potential = GeologySystems.earthquakePotential(geology)
            if (potential <= 0f || rnd.nextFloat() >= potential * 0.035f) return@repeat

            val intensity = (0.45f + potential * 0.55f).coerceIn(0.45f, 1f)
            val radius = 1.8f + intensity * 2.2f
            forEachNear(x + 0.5f, y + 0.5f, radius) {
                damage(it, 5f + intensity * 13f, null)
                if (it.alive && !it.sp.flies) {
                    val dx = it.x - (x + 0.5f)
                    val dy = it.y - (y + 0.5f)
                    val distance = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
                    val falloff = (1f - distance / radius).coerceIn(0f, 1f)
                    val impulse = PhysicsSystems.radialImpulse(falloff * intensity * 0.22f, it.massKg)
                    it.velocityX += dx / distance * impulse
                    it.velocityY += dy / distance * impulse
                }
            }
            val ir = ceil(radius).toInt()
            for (oy in -ir..ir) for (ox in -ir..ir) {
                if (ox * ox + oy * oy > radius * radius) continue
                val tx = x + ox
                val ty = y + oy
                if (!inBounds(tx, ty)) continue
                val i = ty * w + tx
                removeBuildingChance(i, 0.025f + intensity * 0.12f)
                val terrain = tiles[i].toInt()
                if ((terrain == Tile.SOIL || terrain == Tile.SAND) && rnd.nextFloat() < 0.025f * intensity) {
                    setTile(i, Tile.HILLS)
                } else if (terrain == Tile.HILLS && intensity > 0.9f && rnd.nextFloat() < 0.008f) {
                    setTile(i, Tile.MOUNTAIN)
                }
            }
            fxs().add(Fx(Fx.RING, x + 0.5f, y + 0.5f, 0.7f, radius * 2f))
            sound("rumble")
            val boundaryName = when (geology.boundary) {
                PlateBoundary.CONVERGENT -> "colliding"
                PlateBoundary.DIVERGENT -> "pulling apart"
                PlateBoundary.TRANSFORM -> "sliding past"
                PlateBoundary.NONE -> "moving"
            }
            log("An earthquake shook the region where tectonic plates were $boundaryName")
        }
    }

    // ---------------------------------------------------------------- creatures
    /** Cached living counts keep repeated mass spawning from rescanning the full population. */
    private fun countKind(): IntArray {
        var counts = kindCountCache
        if (counts == null) {
            counts = IntArray(4)
            for (creature in creatures) if (creature.alive) counts[creature.sp.kind.ordinal]++
            kindCountCache = counts
        }
        return counts
    }

    fun population(): Int = creatures.count { it.alive && it.sp.kind == Kind.SAPIENT }

    /** Allocate a world-local ID for a creature arriving from another world box. */
    fun allocateTransferCreatureId(): Int {
        while (creatures.any { it.id == nextCreatureId }) nextCreatureId++
        return nextCreatureId++
    }

    fun canAcceptTransferredCreature(
        creature: Creature,
        incomingId: Int = creature.id,
        x: Float = creature.x,
        y: Float = creature.y
    ): Boolean {
        if (!creature.alive || !inBounds(x.toInt(), y.toInt())) return false
        if (creatures.any { it.id == incomingId }) return false
        val counts = countKind()
        return when (creature.sp.kind) {
            Kind.SAPIENT -> counts[0] < maxSapients
            Kind.MONSTER -> counts[3] < maxMonsters
            else -> counts[1] + counts[2] < maxAnimals
        }
    }

    /** Add a fully initialized migrant without resetting its learned traits or inventory. */
    fun addTransferredCreature(creature: Creature): Boolean {
        if (!canAcceptTransferredCreature(creature)) return false
        creatures.add(creature)
        if (creature.id >= nextCreatureId) nextCreatureId = creature.id + 1
        kindCountCache?.let { it[creature.sp.kind.ordinal]++ }
        return true
    }

    /** Remove a migrant without recording a death or destroying its living lineage. */
    fun removeTransferredCreature(creature: Creature): Boolean {
        if (!creatures.remove(creature)) return false
        kindCountCache?.let { counts ->
            val kind = creature.sp.kind.ordinal
            if (kind in counts.indices) counts[kind] = (counts[kind] - 1).coerceAtLeast(0)
        }
        for (resident in creatures) if (resident.chase === creature) resident.chase = null
        for (kingdom in kingdoms) if (kingdom.kingId == creature.id) {
            kingdom.kingId = -1
            kingdom.kingName = "-"
        }
        for (sect in sects) if (sect.masterId == creature.id) {
            sect.masterId = -1
            sect.masterName = "-"
        }
        creature.chase = null
        return true
    }

    fun spawn(sp: Species, x: Float, y: Float, adult: Boolean = true): Creature? {
        val n = countKind()
        when (sp.kind) {
            Kind.SAPIENT -> if (n[0] >= maxSapients) return null
            Kind.MONSTER -> if (n[3] >= maxMonsters) return null
            else -> if (n[1] + n[2] >= maxAnimals) return null
        }
        val xi = x.toInt(); val yi = y.toInt()
        if (!inBounds(xi, yi)) return null
        val c = Creature(nextCreatureId++, sp.id, x, y, rnd.nextBoolean())
        c.lifeFactor = 0.8f + rnd.nextFloat() * 0.4f
        c.age = if (adult) sp.adultAge + rnd.nextFloat() * min(sp.maxAge * 0.25f, 20f) else 0f
        if (sp.kind == Kind.SAPIENT) c.name = Names.make(rnd)
        c.hunger = 0.7f + rnd.nextFloat() * 0.3f
        c.breedCd = 5f + rnd.nextFloat() * 10f
        civInitCreature(c)
        creatures.add(c)
        kindCountCache?.let { it[sp.kind.ordinal]++ }
        MetaSystems.onSpawn(this, c)
        IdentitySystems.onSpawn(this, c)
        SubspeciesSystems.onSpawn(this, c)
        return c
    }

    fun canEnter(c: Creature, x: Float, y: Float): Boolean {
        if (x < 0f || y < 0f || x >= w - 0.01f || y >= h - 0.01f) return false
        if (c.flies) return true
        val t = tiles[y.toInt() * w + x.toInt()].toInt()
        val sp = c.sp
        return when (t) {
            Tile.DEEP -> TransportSystems.canNavigateDeepWater(c.flies, sp.swims, c.vesselType, availableVesselTier(c, c.x, c.y)) || SubspeciesSystems.canTraverse(this, c.id, Tile.DEEP)
            Tile.MOUNTAIN -> sp.climbs || SubspeciesSystems.canTraverse(this, c.id, Tile.MOUNTAIN)
            Tile.CRYSTAL -> SubspeciesSystems.canTraverse(this, c.id, Tile.CRYSTAL)
            Tile.LAVA -> SubspeciesSystems.canTraverse(this, c.id, Tile.LAVA)
            else -> true
        }
    }

    /** The settlement must have a working dock and the relevant researched technology. */
    private fun availableVesselTier(c: Creature, embarkX: Float = c.x, embarkY: Float = c.y): Int {
        if (c.sp.kind != Kind.SAPIENT) return 0
        val village = villageById(c.villageId) ?: return 0
        val dock = Content.buildingById["dock"] ?: return 0
        val hasDock = village.buildings.any {
            it.type == dock.index &&
                TransportSystems.canEmbarkAt(embarkX, embarkY, it.x + 0.5f, it.y + 0.5f)
        }
        return TransportSystems.vesselTier(
            hasDock = hasDock,
            boatbuilding = village.knows("boatbuilding"),
            sailing = village.knows("sailing"),
            shipbuilding = village.knows("shipbuilding")
        )
    }

    private fun terrainSlow(t: Int): Float = when (t) {
        Tile.SHALLOW -> 0.6f
        Tile.FOREST -> 0.8f
        Tile.HILLS -> 0.7f
        Tile.SNOW -> 0.75f
        Tile.MOUNTAIN -> 0.5f
        else -> 1f
    } * BiomeSystems.movementMultiplier(t)

    fun damage(c: Creature, amt: Float, by: Creature?) {
        if (!c.alive) return
        var a = amt / TechniqueSystems.defenseMultiplier(c)
        if (c.armor != 0) { val d = Items.defense(c.armor); a *= 1f - min(0.7f, d / (d + 30f)) }
        if (c.shield > 0f) { val ab = min(c.shield, a); c.shield -= ab; a -= ab }
        c.hp -= a
        if (by != null && c.hp > 0f) {
            val dx = c.x - by.x
            val dy = c.y - by.y
            val distanceSquared = dx * dx + dy * dy
            val distance = sqrt(distanceSquared).coerceAtLeast(0.001f)
            val fallbackDirection = if (c.id >= by.id) 1f else -1f
            val directionX = if (distanceSquared < 0.0001f) fallbackDirection else dx / distance
            val directionY = if (distanceSquared < 0.0001f) 0f else dy / distance
            val impulse = PhysicsSystems.impactImpulse(a, c.massKg)
            c.velocityX += directionX * impulse
            c.velocityY += directionY * impulse
            val k = c.sp.kind
            if (k == Kind.SAPIENT || k == Kind.CARNIVORE || k == Kind.MONSTER) {
                if (c.chase == null || !c.chase!!.alive) c.chase = by
            } else if (k == Kind.HERBIVORE) {
                c.fleeing = true
                c.think = 0f
            }
        }
        if (c.hp <= 0f) {
            kill(c)
            if (by != null) {
                by.kills++
                by.hunger = min(1f, by.hunger + 0.6f)
                if (by.sp.kind == Kind.SAPIENT && c.sp.kind == Kind.HERBIVORE) { by.carry = 4; by.carryN = 1 }
                by.skill[Job.SOLDIER] = min(300f, by.skill[Job.SOLDIER] + 0.5f)
            }
        }
    }

    fun kill(c: Creature) {
        if (!c.alive) return
        c.alive = false
        kindCountCache?.let { counts ->
            val kind = c.sp.kind.ordinal
            if (kind in counts.indices) counts[kind] = (counts[kind] - 1).coerceAtLeast(0)
        }
        MetaSystems.onDeath(this, c)
        totalDeaths++
        if (laws.exploding) explode(c.x, c.y, 3f, 0.3f, true, 60f)
        else if (!c.inside) { val f = fxs(); if (f.size < 80) f.add(Fx(Fx.POOF, c.x, c.y, 0.8f, 1f, c.sp.color)) }
    }


    /** Break out of a burning tile/building and seek the nearest safe patch of terrain. */
    private fun tryEvacuateFromFire(c: Creature): Boolean {
        if (c.flies) return false
        val cx = c.x.toInt().coerceIn(0, w - 1)
        val cy = c.y.toInt().coerceIn(0, h - 1)
        val current = cy * w + cx
        val activelyBurning = c.burning > 0f || fire[current].toInt() != 0

        var flameX = c.x
        var flameY = c.y
        var nearest = Float.MAX_VALUE
        for (oy in -5..5) for (ox in -5..5) {
            val x = cx + ox
            val y = cy + oy
            if (!inBounds(x, y) || fire[y * w + x].toInt() == 0) continue
            val dx = x + 0.5f - c.x
            val dy = y + 0.5f - c.y
            val d2 = dx * dx + dy * dy
            if (d2 < nearest) { nearest = d2; flameX = x + 0.5f; flameY = y + 0.5f }
        }

        val nearestFireDistance = kotlin.math.sqrt(nearest)
        if (!FireControlSystems.shouldEvacuate(activelyBurning, nearestFireDistance)) return false

        c.fleeing = true
        c.chase = null
        c.act = Act.IDLE
        c.inside = false
        c.sleeping = false
        c.think = 0.45f

        var bestX = -1
        var bestY = -1
        var bestScore = Float.MAX_VALUE
        for (step in 0 until 16) {
            val angle = step * (Math.PI.toFloat() * 2f / 16f)
            val x = (c.x + kotlin.math.cos(angle) * 5f).toInt()
            val y = (c.y + kotlin.math.sin(angle) * 5f).toInt()
            if (!inBounds(x, y)) continue
            val index = y * w + x
            val terrain = tiles[index].toInt()
            if (fire[index].toInt() != 0 ||
                !FireControlSystems.isSafeEscapeTerrain(terrain, c.sp.swims, c.flies)) continue
            val hazard = BiomeSystems.environmentalHazard(terrain)
            if (hazard > 0.15f) continue
            var nearbyFire = 0
            for (oy in -2..2) for (ox in -2..2) {
                val nx = x + ox
                val ny = y + oy
                if (inBounds(nx, ny) && fire[ny * w + nx].toInt() != 0) nearbyFire++
            }
            val dx = x + 0.5f - c.x
            val dy = y + 0.5f - c.y
            val distance = kotlin.math.sqrt(dx * dx + dy * dy)
            val score = FireControlSystems.escapeTileScore(
                nearbyFire, hazard, distance, terrain == Tile.SHALLOW
            )
            if (score < bestScore) { bestScore = score; bestX = x; bestY = y }
        }
        if (bestX >= 0) {
            setTarget(c, bestX + 0.5f, bestY + 0.5f)
        } else {
            val angle = kotlin.math.atan2(c.y - flameY, c.x - flameX)
            setTarget(c, c.x + kotlin.math.cos(angle) * 7f, c.y + kotlin.math.sin(angle) * 7f)
        }
        return true
    }

    private fun stepCreatures(dt: Float) {
        val ageFx = age
        val towerChallengers = TowerSystems.activeCreatureIds(this)
        val n = creatures.size
        for (idx in 0 until n) {
            val c = creatures[idx]
            if (!c.alive) continue
            if (c.islandTravelCooldown > 0f) {
                c.islandTravelCooldown = (c.islandTravelCooldown - dt).coerceAtLeast(0f)
            }
            if (c.islandTravelling) continue
            if (c.id in towerChallengers) continue
            val sp = c.sp
            val ix = c.x.toInt().coerceIn(0, w - 1)
            val iy = c.y.toInt().coerceIn(0, h - 1)
            val ti = iy * w + ix
            val t = tiles[ti].toInt()

            // ageing
            if (laws.aging && sp.kind != Kind.MONSTER || (laws.aging && sp === Sp.DRAGON)) c.age += dt / YEAR_SEC
            if (!laws.immortal && c.age > sp.maxAge * c.lifeFactor * Content.REALMS[c.realm.coerceIn(0, 10)].lifeMul) { kill(c); continue }

            // hunger
            if (laws.hunger && sp !== Sp.ZOMBIE) {
                c.hunger -= dt * sp.hungerRate
                if (c.hunger <= 0f) { c.hunger = 0f; damage(c, 3f * dt, null); if (!c.alive) continue }
            }
            if (sp === Sp.ZOMBIE) { damage(c, 0.4f * dt, null); if (!c.alive) continue }

            // terrain hazards
            if (!c.flies) {
                if (t == Tile.DEEP && !sp.swims) {
                    val hazard = SubspeciesSystems.hazardMultiplier(this, c.id, t)
                    damage(c, 25f * dt * hazard, null)
                    if (!c.alive) continue
                }
                if (t == Tile.LAVA) {
                    val hazard = SubspeciesSystems.hazardMultiplier(this, c.id, t)
                    damage(c, 200f * dt * hazard, null)
                    if (!c.alive) continue
                }
                val biomeHazard = BiomeSystems.environmentalHazard(t)
                if (biomeHazard > 0f) {
                    val adaptation = SubspeciesSystems.hazardMultiplier(this, c.id, t) * BiomeSystems.hazardMultiplier(t, sp.key)
                    damage(c, sp.hp * biomeHazard * dt * adaptation, null)
                    if (!c.alive) continue
                }
                val climateHazard = WorldClimateSystems.creatureHazard(this, t, sp.key, ix, iy)
                if (climateHazard > 0f) {
                    damage(c, sp.hp * climateHazard * dt, null)
                    if (!c.alive) continue
                }
            }
            if (fire[ti].toInt() != 0 && !c.flies) c.burning = 6f
            if (c.burning > 0f) {
                c.burning -= dt
                if (t == Tile.SHALLOW || t == Tile.DEEP) c.burning = 0f
                damage(c, 5f * dt, null)
                if (!c.alive) continue
                if (Tile.isFlammable(t) || bld[ti] > 0) ignite(ti)
            }
            // Fire overrides work, combat and sleep priorities, including burning homes.
            if (tryEvacuateFromFire(c)) c.think = 0.45f

            // infection
            if (c.infected >= 0f) {
                c.infected -= dt
                if (c.infected <= 0f) {
                    val previousKind = c.sp.kind.ordinal
                    c.spId = Sp.ZOMBIE.id
                    kindCountCache?.let { counts ->
                        if (previousKind in counts.indices) counts[previousKind] = (counts[previousKind] - 1).coerceAtLeast(0)
                        counts[Kind.MONSTER.ordinal]++
                    }
                    SubspeciesSystems.onSpeciesChanged(this, c)
                    c.hp = Sp.ZOMBIE.hp
                    c.infected = -1f
                    c.kingdomId = -1
                    c.villageId = -1
                    c.chase = null
                }
            }

            if (c.mad > 0f) c.mad -= dt
            if (c.atkCd > 0f) c.atkCd -= dt
            if (c.breedCd > 0f) c.breedCd -= dt
            manaTick(c, dt)

            if (c.inside) { updateInside(c, dt); continue }
            if (sp.kind == Kind.SAPIENT) workStep(c, dt)

            c.think -= dt
            if (c.think <= 0f) {
                decide(c, ageFx)
                c.think = 0.4f + rnd.nextFloat() * 0.5f
            }
            combat(c)
            if (c.alive) {
                val queue = movementQueue ?: ArrayList<Creature>(n).also { movementQueue = it }
                queue.add(c)
            }
        }

        // AI, combat and world mutations stay serial. Only independent movement integrates
        // in parallel from an immutable position snapshot, avoiding races between targets.
        val movement = movementQueue
        if (movement != null && movement.isNotEmpty()) {
            val maxId = creatures.maxOfOrNull { it.id } ?: 0
            val denseIds = maxId <= maxOf(1024, creatures.size * 8)
            val parallel = denseIds && ParallelSimulationSystems.shouldParallelize(movement.size)
            if (parallel) {
                val required = maxId + 1
                val sx = movementSnapshotX?.takeIf { it.size >= required }
                    ?: FloatArray(required).also { movementSnapshotX = it }
                val sy = movementSnapshotY?.takeIf { it.size >= required }
                    ?: FloatArray(required).also { movementSnapshotY = it }
                val alive = movementSnapshotAlive?.takeIf { it.size >= required }
                    ?: BooleanArray(required).also { movementSnapshotAlive = it }
                val adaptation = movementAdaptation?.takeIf { it.size >= required }
                    ?: FloatArray(required).also { movementAdaptation = it }
                val flood = movementFlood?.takeIf { it.size >= required }
                    ?: FloatArray(required).also { movementFlood = it }
                java.util.Arrays.fill(alive, 0, required, false)
                for (other in creatures) {
                    val id = other.id
                    if (id in 0 until required) {
                        alive[id] = other.alive
                        sx[id] = other.x
                        sy[id] = other.y
                    }
                }
                for (creature in movement) {
                    val id = creature.id
                    val x = creature.x.toInt().coerceIn(0, w - 1)
                    val y = creature.y.toInt().coerceIn(0, h - 1)
                    val tileIndex = y * w + x
                    adaptation[id] = SubspeciesSystems.movementMultiplier(
                        this, id, tiles[tileIndex].toInt()
                    )
                    flood[id] = if (creature.flies) 1f else SurfaceWaterSystems.movementMultiplier(
                        SurfaceWaterSystems.depthAt(this, tileIndex)
                    )
                }
                ParallelSimulationSystems.forEach(movement.size, true) { index ->
                    val creature = movement[index]
                    if (creature.alive) {
                        move(creature, dt, adaptation[creature.id], flood[creature.id], sx, sy, alive)
                    }
                }
            } else {
                for (creature in movement) if (creature.alive) move(creature, dt)
            }
            movement.clear()
        }
        // Newborns appended during the AI pass begin moving on the next simulation step.
    }

    fun isEnemy(a: Creature, b: Creature): Boolean {
        val ka = a.sp.kind
        val kb = b.sp.kind
        if (a.mad > 0f) return true
        if (ka == Kind.MONSTER) return kb != Kind.MONSTER
        if (ka == Kind.CARNIVORE) {
            if (kb == Kind.HERBIVORE) return b.sp.hp <= a.sp.hp * 1.1f && b.sp !== Sp.DOG
            if (kb == Kind.SAPIENT) return a.sp.hp >= 110f
            return false
        }
        if (ka == Kind.SAPIENT) {
            if (kb == Kind.MONSTER) return true
            if (kb == Kind.SAPIENT && a.kingdomId >= 0 && b.kingdomId >= 0 && a.kingdomId != b.kingdomId) {
                return laws.wars && atWar(a.kingdomId, b.kingdomId)
            }
            if (kb == Kind.CARNIVORE) return b.sp.hp < 100f
        }
        return false
    }

    private fun decide(c: Creature, ageFx: AgeDef) {
        val sp = c.sp
        c.fleeing = false

        // keep chasing a valid target
        val ch = c.chase
        if (ch != null) {
            val dx = ch.x - c.x; val dy = ch.y - c.y
            if (!ch.alive || dx * dx + dy * dy > 20f * 20f) c.chase = null
        }

        when (sp.kind) {
            Kind.HERBIVORE -> {
                val pred = nearest(c.x, c.y, 6f, c) { it.sp.kind == Kind.CARNIVORE || it.sp.kind == Kind.MONSTER ||
                        (it.mad > 0f) }
                if (pred != null && sp !== Sp.DOG) {
                    c.fleeing = true
                    val ang = atan2(c.y - pred.y, c.x - pred.x)
                    setTarget(c, c.x + cos(ang) * 8f, c.y + sin(ang) * 8f)
                } else if (c.mad > 0f) {
                    c.chase = nearest(c.x, c.y, 8f, c) { true }
                } else {
                    graze(c)
                }
            }
            Kind.CARNIVORE, Kind.MONSTER -> {
                if (c.chase == null) {
                    val vis = sp.vision * (if (sp.kind == Kind.MONSTER) 1.3f else 1f)
                    val hungry = c.hunger < 0.85f || sp.kind == Kind.MONSTER
                    if (hungry || c.mad > 0f) c.chase = nearest(c.x, c.y, vis, c) { isEnemy(c, it) }
                }
                if (c.chase == null) wander(c, 10f)
            }
            Kind.SAPIENT -> decideSapient(c)
        }
        tryBreed(c, ageFx)
    }

    private fun graze(c: Creature) {
        val ix = c.x.toInt(); val iy = c.y.toInt()
        if (c.hunger < 0.7f) {
            val t = tileAt(ix.coerceIn(0, w - 1), iy.coerceIn(0, h - 1))
            if (BiomeSystems.isFertile(t)) {
                c.hunger = min(1f, c.hunger + 0.35f)
                if (rnd.nextFloat() < 0.25f) setTile(iy.coerceIn(0, h - 1) * w + ix.coerceIn(0, w - 1), Tile.SOIL)
                return
            }
            // look for grass nearby
            repeat(6) {
                val nx = ix + rnd.nextInt(13) - 6
                val ny = iy + rnd.nextInt(13) - 6
                if (inBounds(nx, ny) && BiomeSystems.isFertile(tileAt(nx, ny))) { setTarget(c, nx + 0.5f, ny + 0.5f); return }
            }
        }
        wander(c, 6f)
    }

    fun wander(c: Creature, radius: Float) {
        val ang = rnd.nextFloat() * 6.2831855f
        val d = 2f + rnd.nextFloat() * radius
        setTarget(c, c.x + cos(ang) * d, c.y + sin(ang) * d)
    }

    fun setTarget(c: Creature, x: Float, y: Float) {
        c.tx = x.coerceIn(0.5f, w - 1.5f)
        c.ty = y.coerceIn(0.5f, h - 1.5f)
        c.hasTarget = true
    }

    private fun decideSapient(c: Creature) {
        val sp = c.sp
        // fight / flee
        if (c.chase == null) {
            c.chase = nearest(c.x, c.y, sp.vision, c) { isEnemy(c, it) }
        }
        if (c.chase != null) {
            c.act = Act.IDLE
            if (!c.isAdult) {
                c.fleeing = true
                val e = c.chase!!
                val ang = atan2(c.y - e.y, c.x - e.x)
                setTarget(c, c.x + cos(ang) * 8f, c.y + sin(ang) * 8f)
                c.chase = null
            }
            return
        }
        val v = villageById(c.villageId)
        if (v != null) {
            if (c.act != Act.IDLE) return
            if (c.homeIdx < 0 || bld[c.homeIdx] != v.id + 1) c.homeIdx = pickHome(v, c)
            if (night || c.carry != 0 || (c.hunger < 0.45f && v.food >= 1f)) {
                if (goHome(c, v)) return
            }
            if (!c.isAdult) { wanderAround(c, v.cx, v.cy, v.radius * 0.8f); return }
            if (c.hunger < 0.45f && v.food < 1f) {
                val prey = nearest(c.x, c.y, 12f, c) { it.sp.kind == Kind.HERBIVORE && it.sp !== Sp.DOG }
                if (prey != null) { c.chase = prey; c.job = Job.HUNT; return }
                val t = tileAt(c.x.toInt().coerceIn(0, w - 1), c.y.toInt().coerceIn(0, h - 1))
                if (BiomeSystems.isFertile(t)) c.hunger = min(1f, c.hunger + 0.12f)
            }
            val job = pickJob(c, v)
            if (startJob(c, v, job) || startJob(c, v, Job.WOOD) || startJob(c, v, Job.FARM)) return
            wanderAround(c, v.cx, v.cy, v.radius * 0.9f)
            return
        }
        // homeless: eat what the land offers, then join or found a village
        if (c.hunger < 0.5f) {
            val prey = nearest(c.x, c.y, 10f, c) { it.sp.kind == Kind.HERBIVORE && it.sp !== Sp.DOG }
            if (prey != null && c.isAdult) { c.chase = prey; return }
            val t = tileAt(c.x.toInt().coerceIn(0, w - 1), c.y.toInt().coerceIn(0, h - 1))
            if (BiomeSystems.isFertile(t)) c.hunger = min(1f, c.hunger + 0.12f)
        }
        if (c.isAdult) {
            var near: Village? = null
            var bd = 45f * 45f
            for (vv in villages) {
                if (vv.speciesId != c.spId) continue
                val dx = vv.cx - c.x; val dy = vv.cy - c.y
                val d = dx * dx + dy * dy
                if (d < bd) { bd = d; near = vv }
            }
            if (near != null) {
                c.villageId = near.id
                c.kingdomId = near.kingdomId
                setTarget(c, near.cx, near.cy)
                return
            }
            val mates = nearest(c.x, c.y, 7f, c) { it.spId == c.spId && it.isAdult && it.villageId < 0 }
            val t = tileAt(c.x.toInt().coerceIn(0, w - 1), c.y.toInt().coerceIn(0, h - 1))
            if (mates != null && (t == Tile.GRASS || t == Tile.SOIL || t == Tile.SAND || t == Tile.FOREST)) {
                foundVillage(c, mates)
                return
            }
        }
        wander(c, 14f)
    }

    // ---------------------------------------------------------------- daily life of villagers
    fun wanderAround(c: Creature, cx: Float, cy: Float, r: Float) {
        val ang = rnd.nextFloat() * 6.2831855f
        val d = rnd.nextFloat() * r
        setTarget(c, cx + cos(ang) * d, cy + sin(ang) * d)
    }

    private fun pickHome(v: Village, c: Creature): Int {
        if (v.houses.isEmpty()) return -1
        val familyId = MetaSystems.person(this, c.id)?.familyId ?: -1
        var emptyHouse = -1
        for (anchor in v.houses) {
            val building = buildingOf(v, anchor) ?: continue
            val capacity = SettlementSystems.householdCapacity(building.bt.cap)
            var occupants = 0
            var sameFamily = false
            var otherFamily = false
            for (resident in creatures) {
                if (!resident.alive || resident.villageId != v.id || resident.homeIdx != anchor) continue
                occupants++
                val residentFamily = MetaSystems.person(this, resident.id)?.familyId ?: -2
                if (familyId >= 0 && residentFamily == familyId) sameFamily = true else otherFamily = true
            }
            if (occupants >= capacity || (otherFamily && familyId >= 0)) continue
            if (sameFamily) return anchor
            if (occupants == 0 && emptyHouse < 0) emptyHouse = anchor
        }
        return emptyHouse
    }

    private fun hasHouseholdRoom(v: Village, anchor: Int): Boolean {
        if (anchor < 0) return false
        val building = buildingOf(v, anchor) ?: return false
        val capacity = SettlementSystems.householdCapacity(building.bt.cap)
        var occupants = 0
        for (resident in creatures) if (resident.alive && resident.villageId == v.id && resident.homeIdx == anchor) occupants++
        return occupants < capacity
    }

    private fun pickJob(c: Creature, v: Village): Int = civPickJob(c, v)

    private fun findTile(v: Village, radius: Float, tries: Int, pred: (Int) -> Boolean): Int {
        for (k in 0 until tries) {
            val ang = rnd.nextFloat() * 6.2831855f
            val d = sqrt(rnd.nextFloat()) * radius
            val x = (v.cx + cos(ang) * d).toInt()
            val y = (v.cy + sin(ang) * d).toInt()
            if (!inBounds(x, y)) continue
            val i = y * w + x
            if (pred(i)) return i
        }
        return -1
    }

    private fun startJob(c: Creature, v: Village, job: Int): Boolean = civStartJob(c, v, job)

    private fun workTime(c: Creature, v: Village): Float = civWorkTime(c, v)

    fun goHome(c: Creature, v: Village): Boolean {
        if (c.homeIdx < 0 || bld[c.homeIdx] != v.id + 1) c.homeIdx = pickHome(v, c)
        val hi = c.homeIdx
        if (hi < 0) return false
        c.act = Act.RETURN
        c.chase = null
        val dd = civDoor(v, hi); setTarget(c, dd[0], dd[1])
        return true
    }

    private fun workStep(c: Creature, dt: Float) {
        if (c.act == Act.IDLE) return
        val v = villageById(c.villageId)
        if (v == null) { c.act = Act.IDLE; return }
        if (c.chase != null) { c.act = Act.IDLE; return }
        when (c.act) {
            Act.GOTO_WORK -> {
                if (night) { if (!goHome(c, v)) c.act = Act.IDLE; return }
                if (!c.hasTarget) {
                    val dx = c.tx - c.x; val dy = c.ty - c.y
                    if (dx * dx + dy * dy < 1.2f * 1.2f) { c.act = Act.WORK; c.actTimer = workTime(c, v) }
                    else { c.act = Act.IDLE; c.think = 0.5f }
                }
            }
            Act.WORK -> {
                if (night) { if (!goHome(c, v)) c.act = Act.IDLE; return }
                c.actTimer -= dt
                if (c.actTimer <= 0f) finishWork(c, v)
            }
            Act.RETURN -> if (!c.hasTarget) {
                val dx = c.tx - c.x; val dy = c.ty - c.y
                if (dx * dx + dy * dy < 1.2f * 1.2f) enterHouse(c, v) else { c.act = Act.IDLE; c.think = 0.5f }
            }
        }
    }

    private fun finishWork(c: Creature, v: Village) { civFinishWork(c, v) }

    private fun completeHouse(v: Village) {
        val s = v.site
        if (s >= 0 && bld[s] == 0 && !Tile.isWater(tiles[s].toInt())) {
            bld[s] = v.id + 1
            v.houses.add(s)
        }
        v.site = -1
        v.siteProgress = 0
    }

    private fun enterHouse(c: Creature, v: Village) {
        civDeposit(c, v)
        if (c.hunger < 0.8f && v.food >= 1f) { v.food -= 1f; c.hunger = min(1f, c.hunger + 0.7f) }
        val hi = c.homeIdx
        if (hi >= 0) { val d = civDoor(v, hi); c.x = d[0]; c.y = d[1] - 0.35f }
        c.inside = true
        c.hasTarget = false
        c.chase = null
        c.sleeping = night
        c.actTimer = if (night) rnd.nextFloat() * 4f else 1.2f + rnd.nextFloat() * 1.8f
        c.act = Act.INSIDE
    }

    private fun exitHouse(c: Creature) {
        c.inside = false
        c.act = Act.IDLE
        c.y = (c.y + 0.55f).coerceAtMost(h - 1.5f)
        c.think = 0.1f + rnd.nextFloat() * 0.3f
    }

    private fun updateInside(c: Creature, dt: Float) {
        if (c.sleeping) {
            if (!night) { c.actTimer -= dt; if (c.actTimer <= 0f) exitHouse(c) }
        } else {
            c.actTimer -= dt
            if (c.actTimer <= 0f) exitHouse(c)
        }
    }

    /** Public so world generation can drop a ready-made tribe (with a first house) onto the map. */
    fun spawnTribe(sp: Species, x: Float, y: Float) {
        val list = ArrayList<Creature>()
        repeat(6) {
            val ang = rnd.nextFloat() * 6.2831855f
            val d = rnd.nextFloat() * 2.5f
            val c = spawn(sp, x + cos(ang) * d, y + sin(ang) * d, true)
            if (c != null) list.add(c)
        }
        if (list.size >= 2) {
            foundVillage(list[0], list[1])
            MetaSystems.pairFounders(this, list[0], list[1])
        }
    }

    private fun tryBreed(c: Creature, ageFx: AgeDef) {
        if (!laws.reproduction || c.male || !c.isAdult || c.breedCd > 0f || c.hunger < 0.35f) return
        val sp = c.sp
        if (sp === Sp.ZOMBIE || sp === Sp.DRAGON) return
        val mate = nearest(c.x, c.y, 4.5f, c) { it.spId == c.spId && it.male && it.isAdult }
        if (mate == null) return
        if (sp.kind == Kind.SAPIENT) {
            val v = villageById(c.villageId) ?: return
            val settlementLimit = SettlementSystems.populationLimit(v.era, v.buildings.size)
            if (!SettlementSystems.canGrowVillage(v.pop, v.capacity, settlementLimit)) return
            val kingdom = kingdomById(c.kingdomId)
            if (kingdom != null) {
                val ownVillages = villages.filter { it.kingdomId == kingdom.id }
                val cityCount = ownVillages.count {
                    SettlementSystems.isCity(SettlementSystems.tier(it.era, it.buildings.size))
                }
                val highestEra = ownVillages.maxOfOrNull { it.era } ?: v.era
                val kingdomLimit = SettlementSystems.kingdomPopulationLimit(ownVillages.size, cityCount, highestEra)
                if (!SettlementSystems.canGrowKingdom(kingdom.pop, kingdomLimit)) return
            }
            if (c.homeIdx < 0 || bld.getOrNull(c.homeIdx) != v.id + 1) c.homeIdx = pickHome(v, c)
            if (!hasHouseholdRoom(v, c.homeIdx)) {
                c.homeIdx = pickHome(v, c)
                if (!hasHouseholdRoom(v, c.homeIdx)) return
            }
        }
        val chance = (0.72f * ageFx.birth).coerceIn(0.1f, 0.9f)
        c.breedCd = (if (sp.kind == Kind.SAPIENT) 12f else 18f) / ageFx.birth.coerceAtLeast(0.25f)
        if (rnd.nextFloat() > chance) return
        val b = spawn(sp, c.x, c.y, false) ?: return
        b.villageId = c.villageId
        b.kingdomId = c.kingdomId
        b.homeIdx = c.homeIdx
        b.hunger = 0.9f
        b.talent = ((c.talent + mate.talent) / 2f + (rnd.nextFloat() - 0.5f) * 0.3f).coerceIn(0f, 1f)
        b.element = if (rnd.nextBoolean()) c.element else mate.element
        MetaSystems.onBirth(this, b, c, mate)
        IdentitySystems.onBirth(this, b, c, mate)
        SubspeciesSystems.onBirth(this, b, c, mate)
    }

    private fun combat(c: Creature) {
        val t = c.chase ?: return
        if (!t.alive) { c.chase = null; return }
        val dx = t.x - c.x; val dy = t.y - c.y
        val d2 = dx * dx + dy * dy
        if (c.frozen > 0f) return
        if (c.spells != 0L && c.castCd <= 0f && d2 < 11f * 11f && civCombatCast(c, t)) { c.atkCd = 0.6f; return }
        val wk = Items.kindOf(c.weapon)
        val ranged = c.weapon != 0 && wk.cls == 'R'
        val reach = if (ranged) 7f else 1.5f
        if (d2 < reach * reach && c.atkCd <= 0f) {
            val sp = c.sp
            var dmg = sp.dmg * (0.7f + rnd.nextFloat() * 0.6f) * c.powerMul * TechniqueSystems.attackMultiplier(c) * (1f + c.towerPower.coerceIn(0f, 40f) * 0.02f)
            if (c.weapon != 0) dmg += Items.damage(c.weapon) * (0.8f + rnd.nextFloat() * 0.4f) * (1f + c.skill[Job.SOLDIER] / 200f)
            c.atkCd = if (ranged) 1.1f else 0.8f
            if (ranged) {
                val col = when (wk.shape) { "bow", "crossbow", "sling" -> 0xFFC8A060.toInt(); "gun", "rifle" -> 0xFFFFE070.toInt(); else -> if (wk.id.startsWith("plasma")) 0xFFE070FF.toInt() else 0xFFFF5050.toInt() }
                val f = Fx(Fx.BOLT, c.x, c.y - 0.5f, 0.18f, 0.3f, col)
                f.x2 = t.x; f.y2 = t.y - 0.3f; f.element = -2
                fxs().add(f)
                if (wk.shape == "gun" || wk.shape == "rifle") sound("pop")
            }
            val el = Items.elementOf(c.weapon)
            if (el >= 0 && rnd.nextFloat() < 0.4f) {
                dmg *= 1.25f
                if (el == 0) { t.burning = 4f; ignite(t.y.toInt().coerceIn(0, h - 1) * w + t.x.toInt().coerceIn(0, w - 1)) }
                if (el == 5) t.frozen = max(t.frozen, 1f)
            }
            if (sp === Sp.ZOMBIE && t.sp.kind != Kind.MONSTER && t.infected < 0f && rnd.nextFloat() < 0.7f) t.infected = 10f
            if (sp === Sp.DRAGON) {
                val tx = t.x.toInt(); val ty = t.y.toInt()
                for (oy in -1..1) for (ox in -1..1) if (inBounds(tx + ox, ty + oy) && rnd.nextFloat() < 0.6f) ignite((ty + oy) * w + tx + ox)
                t.burning = 6f
            }
            damage(t, if (dmg > 0f) dmg else 1f, c)
        }
    }

    private fun move(
        c: Creature,
        dt: Float,
        adaptationMultiplier: Float? = null,
        floodMultiplier: Float? = null,
        snapshotX: FloatArray? = null,
        snapshotY: FloatArray? = null,
        snapshotAlive: BooleanArray? = null
    ) {
        val frame = dt.coerceIn(0f, 0.25f)
        if (c.frozen > 0f) {
            c.velocityX = 0f
            c.velocityY = 0f
            return
        }
        val ch = c.chase
        val chaseId = ch?.id ?: -1
        val targetAlive = if (snapshotAlive != null) {
            chaseId in snapshotAlive.indices && snapshotAlive[chaseId]
        } else ch?.alive == true
        val hasDestination = targetAlive || c.hasTarget
        val tx = if (targetAlive) snapshotX?.get(chaseId) ?: ch!!.x else c.tx
        val ty = if (targetAlive) snapshotY?.get(chaseId) ?: ch!!.y else c.ty
        val dx = tx - c.x
        val dy = ty - c.y
        val d = sqrt(dx * dx + dy * dy)
        val t = tiles[c.y.toInt().coerceIn(0, h - 1) * w + c.x.toInt().coerceIn(0, w - 1)].toInt()
        // Embark only while over water; disembark automatically on reaching land.
        if (Tile.isWater(t)) {
            if (c.vesselType == 0) c.vesselType = availableVesselTier(c, c.x, c.y)
        } else if (c.vesselType != 0) {
            c.vesselType = 0
        }
        val floodSlow = floodMultiplier ?: if (c.flies) 1f else
            SurfaceWaterSystems.movementMultiplier(SurfaceWaterSystems.depthAt(this,
                c.y.toInt().coerceIn(0, h - 1) * w + c.x.toInt().coerceIn(0, w - 1)))
        val adaptation = adaptationMultiplier ?: SubspeciesSystems.movementMultiplier(this, c.id, t)
        val roadMultiplier = RoadSystems.speedMultiplier(RoadSystems.surfaceAt(this, c.y.toInt().coerceIn(0, h - 1) * w + c.x.toInt().coerceIn(0, w - 1)))
        var speed = c.sp.speed * terrainSlow(t) * floodSlow * roadMultiplier * (1f + 0.06f * c.realm) * adaptation * BiomeSystems.speciesMovementMultiplier(t, c.sp.key)
        if (c.flies) speed = c.sp.speed * (1f + 0.06f * c.realm) * 1.2f * adaptation
        if (c.fleeing || c.burning > 0f) speed *= 1.4f
        if (c.vesselType > 0) speed *= TransportSystems.speedMultiplier(c.vesselType)
        val rangedHold = targetAlive && c.weapon != 0 &&
            Items.kindOf(c.weapon).cls == 'R' && d < 5.5f
        val magicHold = c.spells != 0L && targetAlive && d < 6f && c.mana > 8f
        val moving = hasDestination && d >= 0.3f && !rangedHold && !magicHold
        val targetSpeed = min(speed, d / max(frame, 0.001f))
        val desiredX = if (moving) dx / d * targetSpeed else 0f
        val desiredY = if (moving) dy / d * targetSpeed else 0f
        if (moving && abs(dx) > 0.02f) c.faceRight = dx > 0f

        val velocity = PhysicsSystems.steer(
            c.velocityX, c.velocityY, desiredX, desiredY, max(2.5f, speed * 5f), frame
        )
        val wind = WindSystems.sampleAt(
            this,
            c.x.toInt().coerceIn(0, w - 1),
            c.y.toInt().coerceIn(0, h - 1)
        )
        val windImpulse = PhysicsSystems.windImpulse(
            wind.x, wind.y, c.massKg, frame, if (c.flies) 1.15f else 0.32f
        )
        c.velocityX = velocity.first + windImpulse.first
        c.velocityY = velocity.second + windImpulse.second

        // Substeps prevent fast creatures and blast knockback from tunnelling through blocked tiles.
        val travel = max(abs(c.velocityX * frame), abs(c.velocityY * frame))
        val substeps = ceil(travel / 0.25f).toInt().coerceIn(1, 8)
        val subDt = frame / substeps
        repeat(substeps) {
            val nx = c.x + c.velocityX * subDt
            val ny = c.y + c.velocityY * subDt
            when {
                canEnter(c, nx, ny) -> { c.x = nx; c.y = ny }
                canEnter(c, nx, c.y) -> { c.x = nx; c.velocityY *= 0.35f }
                canEnter(c, c.x, ny) -> { c.y = ny; c.velocityX *= 0.35f }
                else -> { c.velocityX *= -0.12f; c.velocityY *= -0.12f }
            }
        }
        if (!moving && abs(c.velocityX) + abs(c.velocityY) < 0.025f) {
            c.velocityX = 0f
            c.velocityY = 0f
            if (hasDestination && d < 0.3f) c.hasTarget = false
        }
    }

    // ---------------------------------------------------------------- villages & kingdoms
    fun villageById(id: Int): Village? {
        if (id < 0) return null
        for (v in villages) if (v.id == id) return v
        return null
    }

    fun kingdomById(id: Int): Kingdom? {
        if (id < 0) return null
        for (k in kingdoms) if (k.id == id) return k
        return null
    }

    private fun foundVillage(founder: Creature, mate: Creature) {
        for (v in villages) {
            val dx = v.cx - founder.x; val dy = v.cy - founder.y
            if (dx * dx + dy * dy < 18f * 18f) return
        }
        val v = Village(nextVillageId++, Names.make(rnd, 2), founder.spId, founder.x, founder.y)
        // join a kingdom of the same species if one is close, otherwise start a new one
        var kd: Kingdom? = null
        var bd = 40f * 40f
        for (o in villages) {
            if (o.speciesId != v.speciesId) continue
            val dx = o.cx - v.cx; val dy = o.cy - v.cy
            val d = dx * dx + dy * dy
            if (d < bd) { bd = d; kd = kingdomById(o.kingdomId) }
        }
        if (kd == null) {
            kd = Kingdom(nextKingdomId++, Names.make(rnd, 2), v.speciesId,
                KINGDOM_COLORS[(nextKingdomId + rnd.nextInt(3)) % KINGDOM_COLORS.size], year)
            kd.kingId = founder.id
            kd.kingName = founder.name
            kd.capitalId = v.id
            kingdoms.add(kd)
            log("New kingdom ${kd.name} was founded")
        }
        v.kingdomId = kd.id
        villages.add(v)
        log("New village ${v.name} has been founded")
        founder.villageId = v.id; founder.kingdomId = kd.id
        mate.villageId = v.id; mate.kingdomId = kd.id
        MetaSystems.pairFounders(this, founder, mate)
        civInit(v)
        Content.buildingById["lean_to"]?.let { bt -> val sp = civFindSpot(v, bt); if (sp >= 0) civPlaceNow(v, bt, sp) }
    }

    private fun findHouseSpot(v: Village, spread: Float): Int {
        repeat(12) {
            val ang = rnd.nextFloat() * 6.2831855f
            val d = 1f + rnd.nextFloat() * (2f + spread)
            val x = (v.cx + cos(ang) * d).toInt()
            val y = (v.cy + sin(ang) * d).toInt()
            if (!inBounds(x, y)) return@repeat
            val i = y * w + x
            val t = tiles[i].toInt()
            if (bld[i] != 0 || fire[i].toInt() != 0) return@repeat
            if (t == Tile.GRASS || t == Tile.SOIL || t == Tile.SAND || t == Tile.FOREST) {
                // keep a tile of space between houses
                for (oy in -1..1) for (ox in -1..1) {
                    if (inBounds(x + ox, y + oy) && bld[(y + oy) * w + x + ox] != 0) return@repeat
                }
                return i
            }
        }
        return -1
    }

    private fun buildHouse(v: Village, spread: Float): Boolean {
        val i = findHouseSpot(v, spread)
        if (i < 0) return false
        bld[i] = v.id + 1
        v.houses.add(i)
        return true
    }

    fun removeBuilding(i: Int) {
        val b = bld[i]
        if (b > 0) {
            val v = villageById(b - 1)
            if (v != null) {
                val bd = buildingOf(v, i)
                if (bd != null) { civDemolish(v, bd); return }
            }
            bld[i] = 0
        }
    }

    /**
     * Population pressure creates daughter settlements. Migrants are selected by family
     * cluster, retain their identities and kingdom, and establish housing in a new footprint.
     */
    private fun stepSettlementExpansion(dt: Float) {
        // Cache kingdom ceilings once per expansion pass; this method runs frequently.
        val kingdomCaps = HashMap<Int, Int>()
        val kingdomPopulationRemaining = HashMap<Int, Int>()
        for (kingdom in kingdoms) {
            val ownVillages = villages.filter { it.kingdomId == kingdom.id }
            val cities = ownVillages.count {
                SettlementSystems.isCity(SettlementSystems.tier(it.era, it.buildings.size))
            }
            val highestEra = ownVillages.maxOfOrNull { it.era } ?: 0
            kingdomCaps[kingdom.id] = SettlementSystems.kingdomPopulationLimit(ownVillages.size, cities, highestEra)
            kingdomPopulationRemaining[kingdom.id] = kingdom.pop
        }

        for (v in villages.toList()) {
            if (v.expansionCd > 0f) { v.expansionCd = (v.expansionCd - dt).coerceAtLeast(0f); continue }
            if (v.buildings.isEmpty()) continue
            val tier = SettlementSystems.tier(v.era, v.buildings.size)
            val hardCap = SettlementSystems.villagePopulationLimit(v.capacity, tier.populationLimit)
            val minimumColonyAdults = SettlementSystems.minimumColonyAdults(v.capacity, tier.populationLimit)
            if (hardCap <= 0 || v.pop < minimumColonyAdults) continue
            val localLimitReached = SettlementSystems.shouldFoundColony(v.pop, v.capacity, tier.populationLimit)
            val kingdomPopulationCeiling = kingdomCaps[v.kingdomId] ?: Int.MAX_VALUE
            val kingdomAtCapacity = v.kingdomId >= 0 &&
                !SettlementSystems.canGrowKingdom(kingdomPopulationRemaining[v.kingdomId] ?: 0, kingdomPopulationCeiling)
            // A kingdom-wide cap can trigger a breakaway colony even when one village
            // has not yet filled its own housing. The migrants become a new kingdom below.
            if (!localLimitReached && !kingdomAtCapacity) continue
            val residents = creatures.filter { it.alive && it.villageId == v.id && it.spId == v.speciesId }
            val adults = residents.count { it.isAdult }
            if (adults < minimumColonyAdults) { v.expansionCd = 12f; continue }

            // Select complete family groups, including their children and elders.
            // A colony is never populated by truncating a family list at an arbitrary index.
            val familyGroups = residents.groupBy { MetaSystems.person(this, it.id)?.familyId ?: -it.id }
            val familyAdultCounts = familyGroups.mapValues { (_, members) -> members.count { it.isAdult } }
            val familyResidentCounts = familyGroups.mapValues { (_, members) -> members.size }
            val migrationLimit = hardCap.coerceAtMost(24)
            // Never let a daughter settlement take every adult from its parent.
            val adultMigrationLimit = SettlementSystems.maximumColonyMigrants(adults, migrationLimit)
            if (adultMigrationLimit < minimumColonyAdults) { v.expansionCd = 18f; continue }
            val residentMigrationLimit = (residents.size - 4).coerceAtLeast(0).coerceAtMost(migrationLimit)
            val chosenFamilies = SettlementSystems.selectMigrationFamilies(
                familyAdultCounts, familyResidentCounts,
                minimumAdults = minimumColonyAdults,
                maximumAdults = adultMigrationLimit,
                maximumResidents = residentMigrationLimit
            )
            if (chosenFamilies.isEmpty()) { v.expansionCd = 12f; continue }
            val migrants = chosenFamilies.flatMap { familyGroups[it].orEmpty() }
            if (migrants.count { it.isAdult } < minimumColonyAdults || migrants.count { it.isAdult } > adultMigrationLimit || migrants.size > residentMigrationLimit) {
                v.expansionCd = 12f
                continue
            }

            val site = findColonySite(v)
            if (site < 0) { v.expansionCd = 18f; continue }
            val colony = Village(nextVillageId++, Names.make(rnd, 2), v.speciesId,
                site % w + 0.5f, site / w + 0.5f)

            var kingdom = kingdomById(v.kingdomId)
            var foundedKingdom: Kingdom? = null
            val kingdomPopulation = if (kingdom == null) 0 else creatures.count { it.alive && it.kingdomId == kingdom!!.id }
            val kingdomVillages = if (kingdom == null) 0 else villages.count { it.kingdomId == kingdom!!.id }
            val kingdomEra = if (kingdom == null) v.era else villages.filter { it.kingdomId == kingdom!!.id }.maxOfOrNull { it.era } ?: v.era
            val cities = if (kingdom == null) 0 else villages.count {
                it.kingdomId == kingdom!!.id && SettlementSystems.isCity(SettlementSystems.tier(it.era, it.buildings.size))
            }
            val kingdomLimit = SettlementSystems.kingdomPopulationLimit(kingdomVillages, cities, kingdomEra)
            if (kingdom == null || kingdomPopulation >= kingdomLimit) {
                val parentColor = kingdom?.color ?: KINGDOM_COLORS[rnd.nextInt(KINGDOM_COLORS.size)]
                val leader = migrants.first { it.isAdult }
                val newKingdom = Kingdom(nextKingdomId++, Names.make(rnd, 2), colony.speciesId,
                    if (kingdom == null) parentColor else (parentColor and 0x00FFFFFF) or 0xFF000000.toInt(), year)
                newKingdom.kingId = leader.id
                newKingdom.kingName = leader.name
                newKingdom.capitalId = colony.id
                foundedKingdom = newKingdom
                colony.kingdomId = newKingdom.id
                kingdom = newKingdom
            } else colony.kingdomId = kingdom.id

            civInit(colony)
            for (tech in Content.TECHS) if (v.knows(tech.id)) colony.setTech(tech.index)
            civRecompute(colony)
            // Founding parties receive enough starter homes for the complete migrating families.
            val starter = Content.buildingById["lean_to"]
            if (starter != null) {
                val homesNeeded = ceil(migrants.size.toFloat() / starter.cap.coerceAtLeast(1)).toInt()
                    .coerceAtLeast(3).coerceAtMost(16)
                repeat(homesNeeded) {
                    val anchor = civFindSpot(colony, starter)
                    if (anchor >= 0) civPlaceNow(colony, starter, anchor)
                }
            }
            if (colony.capacity < migrants.size) {
                for (building in ArrayList(colony.buildings)) civDemolish(colony, building)
                v.expansionCd = 18f
                continue
            }
            foundedKingdom?.let {
                kingdoms.add(it)
                if (v.kingdomId >= 0) {
                    val remaining = kingdomPopulationRemaining[v.kingdomId] ?: 0
                    kingdomPopulationRemaining[v.kingdomId] = (remaining - migrants.size).coerceAtLeast(0)
                }
                log("${it.name} declared independence as a new kingdom")
            }
            villages.add(colony)
            if (foundedKingdom == null && v.kingdomId >= 0) {
                // A same-kingdom daughter settlement increases the kingdom's village-based ceiling.
                kingdomCaps[v.kingdomId] = (kingdomCaps[v.kingdomId] ?: kingdomLimit) + 190
            }
            for (migrant in migrants) {
                migrant.villageId = colony.id
                migrant.kingdomId = colony.kingdomId
                migrant.homeIdx = -1
                migrant.act = Act.IDLE
                migrant.workTile = -1
                migrant.target = -1
                migrant.chase = null
                migrant.hasTarget = false
                migrant.inside = false
                migrant.sleeping = false
            }
            colony.pop = migrants.size
            colony.expansionCd = 50f
            v.pop = (v.pop - migrants.size).coerceAtLeast(0)
            v.expansionCd = 50f
            log("${migrants.size} settlers left ${v.name} and founded ${colony.name}")
            sound("pop")
        }
    }

    private fun findColonySite(origin: Village): Int {
        var best = -1
        var bestScore = -Float.MAX_VALUE
        repeat(240) {
            val angle = rnd.nextFloat() * 6.2831855f
            val distance = 22f + rnd.nextFloat() * 30f
            val x = (origin.cx + cos(angle) * distance).toInt()
            val y = (origin.cy + sin(angle) * distance).toInt()
            if (!inBounds(x, y)) return@repeat
            val index = y * w + x
            val terrain = tiles[index].toInt()
            if (terrain != Tile.GRASS && terrain != Tile.SOIL && terrain != Tile.SAND && terrain != Tile.FOREST) return@repeat

            // Keep the founding center clear and leave room for a cluster of starter homes.
            for (oy in -2..2) for (ox in -2..2) {
                val sx = x + ox; val sy = y + oy
                if (!inBounds(sx, sy)) return@repeat
                val si = sy * w + sx
                if (bld[si] != 0 || fire[si].toInt() != 0 || Tile.isWater(tiles[si].toInt()) ||
                    tiles[si].toInt() == Tile.LAVA) return@repeat
            }

            for (other in villages) {
                val dx = other.cx - (x + 0.5f)
                val dy = other.cy - (y + 0.5f)
                val minimumSpacing = SettlementSystems.minimumSettlementSpacing(origin.radius, other.radius)
                if (dx * dx + dy * dy < minimumSpacing * minimumSpacing) return@repeat
            }

            // Score the surrounding catchment: fertile ground, woodland, water access,
            // and nearby stone make a stronger starting location than a random empty tile.
            var fertile = 0
            var woodland = 0
            var water = 0
            var stone = 0
            var hazards = 0
            for (oy in -5..5 step 2) for (ox in -5..5 step 2) {
                val sx = x + ox; val sy = y + oy
                if (!inBounds(sx, sy)) { hazards++; continue }
                val t = tiles[sy * w + sx].toInt()
                when {
                    t == Tile.GRASS || t == Tile.SOIL -> fertile++
                    t == Tile.FOREST -> woodland++
                    Tile.isWater(t) -> water++
                    t == Tile.HILLS || t == Tile.MOUNTAIN -> stone++
                    t == Tile.LAVA || t == Tile.DEEP || t == Tile.CRYSTAL -> hazards++
                }
                if (fire[sy * w + sx].toInt() != 0) hazards++
            }
            val score = SettlementSystems.siteSuitabilityScore(
                fertileTiles = fertile,
                woodlandTiles = woodland,
                waterTiles = water,
                stoneTiles = stone,
                hazardTiles = hazards,
                fertileCenter = terrain == Tile.GRASS || terrain == Tile.SOIL,
                variation = rnd.nextFloat() * 0.35f
            )
            if (score > bestScore) { bestScore = score; best = index }
        }
        return best
    }

    private fun stepVillages(dt: Float) {
        for (v in villages) v.pop = 0
        for (c in creatures) {
            if (!c.alive || c.villageId < 0) continue
            villageById(c.villageId)?.let { it.pop++ }
        }
        val vit = villages.iterator()
        while (vit.hasNext()) {
            val v = vit.next()
            v.fields.removeAll { tiles[it].toInt() != Tile.FIELD }
            civVillageTick(v, dt)
            // foraging early on, farms later
            val forage = if (v.knows("agriculture")) 0.12f else 0.35f
            val harvest = WorldClimateSystems.harvestMultiplier(this, v.cx.toInt(), v.cy.toInt())
            val soilYield = SurfaceWaterSystems.villageCropMultiplier(this, v.fields)
            val fertilizerYield = IndustrialChemistrySystems.cropYieldMultiplier(this, v.id, v.fields.size)
            v.food = min(v.food + (forage * v.pop + v.fields.size * 0.6f) * dt * age.growth * harvest * soilYield * fertilizerYield, 60f + v.capacity * 4f)
            v.fieldCd -= dt
            if (v.pop >= 4 && v.knows("agriculture") && v.fieldCd <= 0f && v.fields.size < v.pop / 3 + 2) {
                v.fieldCd = 5f
                repeat(8) {
                    val ang = rnd.nextFloat() * 6.2831855f
                    val d = 2.5f + rnd.nextFloat() * (v.radius * 0.8f)
                    val fx = (v.cx + cos(ang) * d).toInt()
                    val fy = (v.cy + sin(ang) * d).toInt()
                    if (!inBounds(fx, fy)) return@repeat
                    val fi = fy * w + fx
                    val ft = tiles[fi].toInt()
                    if ((ft == Tile.GRASS || ft == Tile.SOIL) && bld[fi] == 0 && fire[fi].toInt() == 0 && !v.fields.contains(fi)) {
                        setTile(fi, Tile.FIELD)
                        v.fields.add(fi)
                        return@repeat
                    }
                }
            }
            if (v.site >= 0 && (Tile.isWater(tiles[v.site].toInt()) || tiles[v.site].toInt() == Tile.LAVA || bld[v.site] != 0)) {
                v.site = -1; v.siteType = -1; v.siteProgress = 0
            }
            if (v.pop == 0) v.emptyTime += dt else v.emptyTime = 0f
            // A settlement is not deleted after a brief population dip: migration,
            // rescue, combat and seasonal hazards can temporarily leave it empty.
            // Keep its structures as a recoverable settlement for several in-game minutes.
            if (!FireControlSystems.shouldProtectEmptySettlement(v.emptyTime)) {
                for (b in ArrayList(v.buildings)) civDemolish(v, b)
                vit.remove()
            }
        }
        stepSettlementExpansion(dt)
        // conquest: an undefended village falls to enemy soldiers standing in it
        if (laws.wars && kingdoms.size > 1 && wars.isNotEmpty()) {
            for (v in villages) {
                var own = 0
                var enemy = 0
                var enemyK = -1
                forEachNear(v.cx, v.cy, v.radius) { c ->
                    if (c.sp.kind == Kind.SAPIENT && c.isAdult) {
                        if (c.kingdomId == v.kingdomId) own++
                        else if (c.kingdomId >= 0 && atWar(c.kingdomId, v.kingdomId)) { enemy++; enemyK = c.kingdomId }
                    }
                }
                if (enemy >= 3 && own == 0 && enemyK >= 0) {
                    val oldK = kingdomById(v.kingdomId)
                    val newK = kingdomById(enemyK)
                    if (newK != null) {
                        v.kingdomId = enemyK
                        for (c in creatures) if (c.alive && c.villageId == v.id) c.kingdomId = enemyK
                        log("${newK.name} captured ${v.name} from ${oldK?.name ?: "its rulers"}")
                        sound("horn")
                    }
                }
            }
        }
        // kingdoms
        val kit = kingdoms.iterator()
        while (kit.hasNext()) {
            val k = kit.next()
            var vc = 0
            var cap = -1
            for (v in villages) if (v.kingdomId == k.id) { vc++; if (cap < 0) cap = v.id }
            k.villages = vc
            if (vc == 0) {
                log("The kingdom of ${k.name} has fallen")
                wars.removeAll { (it / 100000L).toInt() == k.id || (it % 100000L).toInt() == k.id }
                kit.remove()
                continue
            }
            val capV = villageById(k.capitalId)
            if (capV == null || capV.kingdomId != k.id) k.capitalId = cap
            var pop = 0
            var oldest: Creature? = null
            var king: Creature? = null
            for (c in creatures) {
                if (!c.alive || c.kingdomId != k.id) continue
                pop++
                if (c.id == k.kingId) king = c
                if (c.isAdult && (oldest == null || c.age > oldest.age)) oldest = c
            }
            k.pop = pop
            if (king == null && oldest != null) {
                val previousRuler = k.kingName
                val formerFamilyId = MetaSystems.person(this, k.kingId)?.familyId ?: -1
                val dynasticHeir = if (formerFamilyId >= 0) {
                    creatures.asSequence()
                        .filter { it.alive && it.isAdult && it.kingdomId == k.id }
                        .filter { MetaSystems.person(this, it.id)?.familyId == formerFamilyId }
                        .maxByOrNull { it.realm * 500f + it.stage * 25f + it.kills * 8f + it.age * 0.25f + it.talent * 80f }
                } else null
                val successor = dynasticHeir ?: oldest
                k.kingId = successor.id
                k.kingName = successor.name
                if (dynasticHeir != null) {
                    log("${successor.name} inherited the crown of ${k.name} from $previousRuler")
                } else {
                    log("${successor.name} has become the new king of ${k.name}")
                }
            }
        }
    }

    private fun stepSapientsOnce() {
        // drop dead village / kingdom links
        for (c in creatures) {
            if (!c.alive) continue
            if (c.villageId >= 0 && villageById(c.villageId) == null) { c.villageId = -1; c.kingdomId = -1 }
        }
    }

    fun warKey(a: Int, b: Int): Long = min(a, b).toLong() * 100000L + max(a, b).toLong()
    fun atWar(a: Int, b: Int) = wars.contains(warKey(a, b))

    /**
     * Kingdom diplomacy is evaluated from the living world, not a flat species-based coin flip.
     * Border pressure, civic temperament and actual military investment all influence escalation.
     * The calculation deliberately uses existing saved fields so old world saves remain readable.
     */
    private fun stepDiplomacy() {
        if (kingdoms.size < 2) return

        val settlements = HashMap<Int, ArrayList<Village>>()
        for (v in villages) {
            if (v.kingdomId < 0) continue
            settlements.getOrPut(v.kingdomId) { ArrayList() }.add(v)
        }

        val hostility = HashMap<Int, Float>()
        val militarization = HashMap<Int, Float>()
        for (k in kingdoms) {
            val own = settlements[k.id] ?: continue
            var temperament = 0f
            var soldiers = 0f
            var people = 0f
            for (v in own) {
                temperament += v.warlike.coerceIn(0f, 1f)
                soldiers += (v.jobCount.getOrNull(Job.SOLDIER) ?: 0).toFloat()
                people += v.pop.coerceAtLeast(0).toFloat()
            }
            val civicTemperament = if (own.isEmpty()) 0.5f else temperament / own.size
            val culturalTemperament = IdentitySystems.kingdomWarlike(this, k.id)
            hostility[k.id] = if (culturalTemperament == null) civicTemperament else
                civicTemperament * 0.7f + culturalTemperament * 0.3f
            militarization[k.id] = (soldiers / max(1f, people)).coerceIn(0f, 0.5f)
        }

        for (i in 0 until kingdoms.size) for (j in i + 1 until kingdoms.size) {
            val a = kingdoms[i]
            val b = kingdoms[j]
            val av = settlements[a.id] ?: continue
            val bv = settlements[b.id] ?: continue
            var closeSq = Float.MAX_VALUE
            for (va in av) for (vb in bv) {
                val dx = va.cx - vb.cx
                val dy = va.cy - vb.cy
                val d = dx * dx + dy * dy
                if (d < closeSq) closeSq = d
            }
            val close = sqrt(closeSq)
            val key = warKey(a.id, b.id)
            if (wars.contains(key)) {
                val distanceRelief = if (close > 70f) 0.035f else 0f
                val exhaustionRelief = if (a.pop + b.pop < 30) 0.035f else 0f
                val peaceChance = (0.025f + distanceRelief + exhaustionRelief).coerceAtMost(0.09f)
                if (!laws.wars || rnd.nextFloat() < peaceChance) {
                    wars.remove(key)
                    log("${a.name} and ${b.name} made peace")
                }
                continue
            }
            if (PoliticsSystems.areAllied(this, a.id, b.id)) continue
            if (!laws.wars || close >= 60f) continue

            val borderPressure = ((60f - close) / 60f).coerceIn(0f, 1f)
            val culturalTension = if (a.speciesId != b.speciesId) 1f else 0f
            val temperament = ((hostility[a.id] ?: 0.5f) + (hostility[b.id] ?: 0.5f)) * 0.5f
            val armsRace = ((militarization[a.id] ?: 0f) + (militarization[b.id] ?: 0f)).coerceIn(0f, 1f)
            val declarationChance = (
                0.006f +
                borderPressure * 0.042f +
                culturalTension * 0.014f +
                temperament * 0.020f +
                armsRace * 0.012f
            ).coerceAtMost(0.085f)

            if (PoliticsSystems.hasActiveWarPlan(this, a.id, b.id)) continue
            if (rnd.nextFloat() < declarationChance) {
                val reason = when {
                    borderPressure > 0.7f && armsRace > 0.3f -> "border pressure and an arms race"
                    culturalTension > 0f -> "cultural tension at a contested frontier"
                    temperament > 0.7f -> "warlike leadership and frontier pressure"
                    else -> "rising border pressure"
                }
                PoliticsSystems.proposeWar(this, a.id, b.id, reason)
            }
        }
    }

    // ---------------------------------------------------------------- fire
    private fun burningFlags(): BooleanArray {
        val current = burningMembership
        if (current != null && current.size == fire.size) return current
        val flags = BooleanArray(fire.size)
        var write = 0
        // Rebuild and deduplicate after deserialization; the membership cache is transient.
        for (k in 0 until burning.size) {
            val index = burning[k]
            if (index in fire.indices && fire[index].toInt() != 0 && !flags[index]) {
                flags[index] = true
                burning[write++] = index
            }
        }
        while (burning.size > write) burning.removeAt(burning.lastIndex)
        burningMembership = flags
        return flags
    }

    fun ignite(i: Int) {
        if (i < 0 || i >= w * h) return
        val t = tiles[i].toInt()
        if (fire[i].toInt() != 0) return
        val flags = burningFlags()
        if (flags[i]) return
        val house = bld[i] > 0
        if (!(Tile.isFlammable(t) || house)) return
        fire[i] = (if (t == Tile.FOREST) 90 else if (house) 70 else 40).toByte()
        burning.add(i)
        flags[i] = true
        dirtyRow(i / w)
    }

    fun igniteForce(i: Int, dur: Int) {
        if (i < 0 || i >= w * h) return
        val t = tiles[i].toInt()
        if (Tile.isWater(t) || t == Tile.LAVA) return
        if (fire[i].toInt() != 0) return
        val flags = burningFlags()
        if (flags[i]) return
        fire[i] = dur.coerceIn(1, 120).toByte()
        burning.add(i)
        flags[i] = true
        dirtyRow(i / w)
    }

    private var lastFireResponseTime = 0.0

    /** Villagers organize bucket lines and smother nearby flames instead of ignoring disasters. */
    private fun stepCivilianFireResponse() {
        if (time - lastFireResponseTime < 1.0) return
        lastFireResponseTime = time
        if (burning.isEmpty()) return
        val limit = minOf(burning.size, 1600)
        for (k in 0 until limit) {
            val index = burning[k]
            if (index !in fire.indices || fire[index].toInt() == 0) continue
            val x = index % w
            val y = index / w
            var responders = 0
            var waterAccess = false
            for (oy in -5..5 step 2) for (ox in -5..5 step 2) {
                val nx = x + ox
                val ny = y + oy
                if (inBounds(nx, ny) && Tile.isWater(tileAt(nx, ny))) waterAccess = true
            }
            forEachNear(x + 0.5f, y + 0.5f, 3.2f) { c ->
                if (c.alive && !c.inside && c.sp.kind == Kind.SAPIENT && c.isAdult &&
                    c.villageId >= 0 && villageById(c.villageId) != null) {
                    responders++
                    // People caught near the fire drop what they are carrying and help.
                    if (c.burning > 0f && waterAccess) c.burning = 0f
                }
            }
            if (responders == 0) continue
            val chance = FireControlSystems.extinguishChance(responders, waterAccess)
            if (rnd.nextFloat() < chance) {
                fire[index] = 0
                dirtyRow(y)
                // A successful bucket line also cools one adjacent burning tile.
                val neighbor = when (rnd.nextInt(4)) {
                    0 -> if (x > 0) index - 1 else -1
                    1 -> if (x < w - 1) index + 1 else -1
                    2 -> if (y > 0) index - w else -1
                    else -> if (y < h - 1) index + w else -1
                }
                if (neighbor >= 0 && fire[neighbor].toInt() != 0 && rnd.nextFloat() < 0.35f) {
                    fire[neighbor] = 0
                    dirtyRow(neighbor / w)
                }
            }
        }
    }

    private fun stepFire() {
        if (burning.isEmpty()) return
        stepCivilianFireResponse()
        val flags = burningFlags()
        val n = burning.size
        val mult = age.fire
        for (k in 0 until n) {
            val i = burning[k]
            var f = fire[i].toInt() and 0xFF
            if (f == 0) continue
            f--
            val t = tiles[i].toInt()
            if (Tile.isWater(t)) f = 0
            if (laws.fireSpread && f > 0) {
                // Fire advances as a local hazard, not a world-wide chain reaction.
                // A low per-step ignition chance still allows dangerous wildfires in dry forests,
                // while giving rain, firebreaks and civilian response time to matter.
                val p = FireControlSystems.spreadChance(t, mult)
                val x = i % w; val y = i / w
                val wind = WindSystems.sampleAt(this, x, y)
                if (x > 0 && rnd.nextFloat() < p * WindSystems.fireSpreadMultiplier(wind, -1, 0)) ignite(i - 1)
                if (x < w - 1 && rnd.nextFloat() < p * WindSystems.fireSpreadMultiplier(wind, 1, 0)) ignite(i + 1)
                if (y > 0 && rnd.nextFloat() < p * WindSystems.fireSpreadMultiplier(wind, 0, -1)) ignite(i - w)
                if (y < h - 1 && rnd.nextFloat() < p * WindSystems.fireSpreadMultiplier(wind, 0, 1)) ignite(i + w)
            }
            fire[i] = f.toByte()
            dirtyRow(i / w)
            if (f == 0) {
                if (t == Tile.FOREST || t == Tile.GRASS) tiles[i] = Tile.WASTE.toByte()
                removeBuilding(i)
            }
        }
        // Compact in place. Allocating a second list every fire tick can spike
        // memory when a large world has a widespread wildfire.
        var write = 0
        for (k in 0 until burning.size) {
            val i = burning[k]
            if ((fire[i].toInt() and 0xFF) > 0) {
                burning[write] = i
                flags[i] = true
                write++
            } else {
                // Keep the membership bit set until this compaction point so
                // a later spread in the same tick cannot enqueue this tile twice.
                flags[i] = false
            }
        }
        while (burning.size > write) burning.removeAt(burning.lastIndex)
    }

    // ---------------------------------------------------------------- zones
    private fun stepZones(dt: Float) {
        var k = 0
        while (k < zones.size) {
            val z = zones[k]
            z.life -= dt
            when (z.type) {
                Zone.RAIN -> zoneTiles(z.x, z.y, z.r, max(2, (z.r * z.r * 0.25f).toInt())) { i ->
                    if (fire[i].toInt() != 0) fire[i] = 0
                    val t = tiles[i].toInt()
                    if ((t == Tile.SOIL || t == Tile.WASTE) && rnd.nextFloat() < 0.35f) setTile(i, Tile.GRASS)
                    else if (t == Tile.GRASS && rnd.nextFloat() < 0.02f) setTile(i, Tile.FOREST)
                }
                Zone.ACID -> {
                    zoneTiles(z.x, z.y, z.r, max(2, (z.r * z.r * 0.3f).toInt())) { i ->
                        val t = tiles[i].toInt()
                        if ((t == Tile.GRASS || t == Tile.FOREST) && rnd.nextFloat() < 0.4f) setTile(i, Tile.SOIL)
                        else if (t == Tile.SOIL && rnd.nextFloat() < 0.1f) setTile(i, Tile.WASTE)
                        removeBuildingChance(i, 0.2f)
                    }
                    forEachNear(z.x, z.y, z.r) { damage(it, 8f * dt, null) }
                }
                Zone.TORNADO -> {
                    z.x += z.vx * dt; z.y += z.vy * dt
                    if (rnd.nextFloat() < 0.1f) { z.vx += (rnd.nextFloat() - 0.5f) * 3f; z.vy += (rnd.nextFloat() - 0.5f) * 3f }
                    z.vx = z.vx.coerceIn(-3f, 3f); z.vy = z.vy.coerceIn(-3f, 3f)
                    if (z.x < 2f || z.x > w - 2f) z.vx = -z.vx
                    if (z.y < 2f || z.y > h - 2f) z.vy = -z.vy
                    z.x = z.x.coerceIn(1f, w - 2f); z.y = z.y.coerceIn(1f, h - 2f)
                    forEachNear(z.x, z.y, 3.5f) {
                        val dx = it.x - z.x
                        val dy = it.y - z.y
                        val distance = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
                        val falloff = (1f - distance / 3.5f).coerceIn(0f, 1f)
                        damage(it, (8f + 17f * falloff) * dt, null)
                        if (it.alive && !it.sp.flies) {
                            val wind = PhysicsSystems.vortexImpulse(
                                dx, dy, 3.5f, it.massKg, dt, 0.9f + sqrt(z.vx * z.vx + z.vy * z.vy) * 0.25f
                            )
                            it.velocityX += wind.first
                            it.velocityY += wind.second
                        }
                    }
                    zoneTiles(z.x, z.y, 3f, 12) { i ->
                        val dx = i % w + 0.5f - z.x
                        val dy = i / w + 0.5f - z.y
                        val falloff = (1f - sqrt(dx * dx + dy * dy) / 3.5f).coerceIn(0f, 1f)
                        if (tiles[i].toInt() == Tile.FOREST && rnd.nextFloat() < 0.3f) setTile(i, Tile.GRASS)
                        // Structural failure rises toward the vortex core instead of using one flat chance.
                        removeBuildingChance(i, 0.04f + falloff * 0.38f)
                    }
                }
                Zone.BLACKHOLE -> {
                    val prog = 1f - z.life / z.maxLife
                    val rad = 2f + prog * 9f
                    z.r = rad
                    forEachNear(z.x, z.y, rad * 1.8f) {
                        val dx = z.x - it.x; val dy = z.y - it.y
                        val d = sqrt(dx * dx + dy * dy)
                        if (d < rad * 0.7f) kill(it)
                        else if (d > 0.01f && !it.sp.flies) {
                            val pull = PhysicsSystems.radialPullImpulse(
                                -dx, -dy, rad * 1.8f, it.massKg, dt, 1.15f
                            )
                            it.velocityX += pull.first
                            it.velocityY += pull.second
                        }
                    }
                    val ir = ceil(rad * 0.8f).toInt()
                    for (oy in -ir..ir) for (ox in -ir..ir) {
                        if (ox * ox + oy * oy > (rad * 0.8f) * (rad * 0.8f)) continue
                        val x = z.x.toInt() + ox; val y = z.y.toInt() + oy
                        if (!inBounds(x, y)) continue
                        val i = y * w + x
                        removeBuilding(i); fire[i] = 0
                        setTile(i, Tile.DEEP)
                    }
                }
                Zone.TRIBULATION -> tribulationTick(z, dt)
                Zone.METEOR -> if (z.life <= 0f) {
                    explode(z.x, z.y, 7f, 0.5f, true, 300f)
                }
                Zone.VOLCANO -> {
                    z.r = 3.5f + 5f * (1f - z.life / z.maxLife)
                    zoneTiles(z.x, z.y, 2.5f, 3) { i -> removeBuilding(i); fire[i] = 0; setTile(i, Tile.LAVA) }
                    zoneTiles(z.x, z.y, z.r, 4) { i ->
                        val t = tiles[i].toInt()
                        if (t != Tile.LAVA) { removeBuilding(i); fire[i] = 0; setTile(i, Tile.LAVA) }
                    }
                    forEachNear(z.x, z.y, z.r) { damage(it, 40f * dt, null); it.burning = 4f }
                    if (rnd.nextFloat() < 0.08f) fxs().add(Fx(Fx.EXPLOSION, z.x + (rnd.nextFloat() - 0.5f) * z.r, z.y + (rnd.nextFloat() - 0.5f) * z.r, 0.6f, 2.5f))
                    if (z.life <= 0f) {
                        val ir = 3
                        for (oy in -ir..ir) for (ox in -ir..ir) {
                            if (ox * ox + oy * oy > 9) continue
                            val x = z.x.toInt() + ox; val y = z.y.toInt() + oy
                            if (inBounds(x, y)) setTile(y * w + x, Tile.MOUNTAIN)
                        }
                        // Cooling lava becomes dark volcanic rock; the outer ash apron becomes
                        // nutrient-rich soil, allowing the ecosystem to recover around the cone.
                        val ashRadius = 8
                        for (oy in -ashRadius..ashRadius) for (ox in -ashRadius..ashRadius) {
                            val distanceSquared = ox * ox + oy * oy
                            if (distanceSquared <= 9 || distanceSquared > ashRadius * ashRadius) continue
                            val x = z.x.toInt() + ox
                            val y = z.y.toInt() + oy
                            if (!inBounds(x, y)) continue
                            val index = y * w + x
                            if (tiles[index].toInt() == Tile.LAVA) {
                                setTile(index, if (distanceSquared < 30 && rnd.nextFloat() < 0.55f) Tile.SOIL else Tile.ROCKLANDS)
                            }
                        }
                        log("A volcano has formed, leaving fertile volcanic ash and new rock")
                    }
                }
            }
            if (z.life <= 0f) zones.removeAt(k) else k++
        }
    }

    private inline fun zoneTiles(cx: Float, cy: Float, r: Float, samples: Int, f: (Int) -> Unit) {
        repeat(samples) {
            val ang = rnd.nextFloat() * 6.2831855f
            val d = sqrt(rnd.nextFloat()) * r
            val x = (cx + cos(ang) * d).toInt()
            val y = (cy + sin(ang) * d).toInt()
            if (inBounds(x, y)) f(y * w + x)
        }
    }

    private fun removeBuildingChance(i: Int, p: Float) {
        if (bld[i] > 0 && rnd.nextFloat() < p) removeBuilding(i)
    }

    // ---------------------------------------------------------------- ambient nature
    private fun stepNature() {
        val a = age
        val wanted = max(8, w * h / 60)
        val samples = min(wanted, 30000)
        val boost = wanted.toFloat() / samples
        repeat(samples) {
            val i = rnd.nextInt(w * h)
            val t = tiles[i].toInt()
            when (t) {
                Tile.WASTE -> if (rnd.nextFloat() < 0.05f * a.growth * boost) setTile(i, Tile.SOIL)
                Tile.SOIL -> if (rnd.nextFloat() < 0.12f * a.growth * boost && neighbourIs(i, Tile.GRASS, Tile.FOREST)) setTile(i, Tile.GRASS)
                Tile.GRASS -> if (rnd.nextFloat() < 0.008f * a.growth * boost && neighbourIs(i, Tile.FOREST, -1)) setTile(i, Tile.FOREST)
                Tile.LAVA -> {
                    val x = i % w; val y = i / w
                    if (x > 0) ignite(i - 1)
                    if (x < w - 1) ignite(i + 1)
                    if (y > 0) ignite(i - w)
                    if (y < h - 1) ignite(i + w)
                    val wet = neighbourIs(i, Tile.SHALLOW, Tile.DEEP)
                    if (rnd.nextFloat() < (if (wet) 0.35f else 0.04f) * boost) setTile(i, Tile.HILLS)
                }
            }
        }
        // age specific events
        when (ageIdx) {
            3 -> if (rnd.nextFloat() < 0.012f) zones.add(Zone(Zone.RAIN, rnd.nextFloat() * w, rnd.nextFloat() * h, 9f, 18f))
            5 -> if (rnd.nextFloat() < 0.004f) randomDisaster()
            2 -> if (rnd.nextFloat() < 0.003f) {
                val x = rnd.nextInt(w); val y = rnd.nextInt(h)
                if (!Tile.isWater(tiles[y * w + x].toInt())) spawn(Sp.ZOMBIE, x + 0.5f, y + 0.5f)
            }
            6 -> if (rnd.nextFloat() < 0.02f && creatures.isNotEmpty()) {
                val c = creatures[rnd.nextInt(creatures.size)]
                if (c.alive) { c.hp = c.sp.hp; c.hunger = 1f; fxs().add(Fx(Fx.RING, c.x, c.y, 1.2f, 3f)) }
            }
        }
    }

    private fun randomDisaster() {
        val x = rnd.nextFloat() * w
        val y = rnd.nextFloat() * h
        when (rnd.nextInt(4)) {
            0 -> lightning(x, y)
            1 -> zones.add(Zone(Zone.METEOR, x, y, 1f, 1f))
            2 -> zones.add(Zone(Zone.TORNADO, x, y, 3f, 20f).also {
                it.vx = rnd.nextFloat() * 2f - 1f
                it.vy = rnd.nextFloat() * 2f - 1f
            })
            else -> {
                var volcanoX = -1
                var volcanoY = -1
                var bestPotential = 0f
                // Search a few local samples so eruptions favor active plate margins.
                repeat(16) {
                    val sx = rnd.nextInt(w)
                    val sy = rnd.nextInt(h)
                    val tectonics = GeologySystems.sampleAt(seed, w, h, sx, sy)
                    val potential = GeologySystems.volcanicPotential(tectonics)
                    if (potential > bestPotential) {
                        bestPotential = potential
                        volcanoX = sx
                        volcanoY = sy
                    }
                }
                if (bestPotential >= 0.28f) {
                    zones.add(Zone(Zone.VOLCANO, volcanoX + 0.5f, volcanoY + 0.5f, 3f, 24f))
                    log("Magma erupted along an active tectonic boundary")
                } else {
                    lightning(x, y)
                }
            }
        }
    }

    private fun neighbourIs(i: Int, a: Int, b: Int): Boolean {
        val x = i % w; val y = i / w
        if (x > 0) { val t = tiles[i - 1].toInt(); if (t == a || t == b) return true }
        if (x < w - 1) { val t = tiles[i + 1].toInt(); if (t == a || t == b) return true }
        if (y > 0) { val t = tiles[i - w].toInt(); if (t == a || t == b) return true }
        if (y < h - 1) { val t = tiles[i + w].toInt(); if (t == a || t == b) return true }
        return false
    }

    // ---------------------------------------------------------------- effects
    fun lightning(x: Float, y: Float) {
        fxs().add(Fx(Fx.LIGHTNING, x, y, 0.35f, 0f))
        sound("zap")
        val xi = x.toInt(); val yi = y.toInt()
        if (!inBounds(xi, yi)) return
        forEachNear(x, y, 1.8f) { damage(it, 80f, null); it.burning = 5f }
        for (oy in -1..1) for (ox in -1..1) {
            val nx = xi + ox; val ny = yi + oy
            if (inBounds(nx, ny) && rnd.nextFloat() < 0.6f) ignite(ny * w + nx)
        }
    }

    fun explode(cx: Float, cy: Float, r: Float, fireChance: Float, terrain: Boolean, dmg: Float) {
        fxs().add(Fx(Fx.EXPLOSION, cx, cy, 0.8f, r))
        sound("boom")
        val ir = ceil(r).toInt()
        for (dy in -ir..ir) for (dx in -ir..ir) {
            val d = sqrt((dx * dx + dy * dy).toFloat())
            if (d > r) continue
            val x = cx.toInt() + dx; val y = cy.toInt() + dy
            if (!inBounds(x, y)) continue
            val i = y * w + x
            removeBuilding(i)
            val t = tiles[i].toInt()
            if (terrain && !Tile.isWater(t)) {
                val core = d < r * 0.45f
                val nt = when (t) {
                    Tile.MOUNTAIN -> if (core) Tile.SOIL else Tile.HILLS
                    Tile.HILLS -> Tile.SOIL
                    Tile.FOREST, Tile.GRASS -> Tile.WASTE
                    Tile.SNOW -> Tile.SOIL
                    else -> t
                }
                if (r >= 8f && d < r * 0.22f) setTile(i, Tile.SHALLOW) else setTile(i, nt)
                fire[i] = 0
                if (rnd.nextFloat() < fireChance) igniteForce(i, 20 + rnd.nextInt(40))
            }
        }
        forEachNear(cx, cy, r) {
            val dx = it.x - cx; val dy = it.y - cy
            val d = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            val falloff = (1f - d / r).coerceIn(0f, 1f)
            val impulse = PhysicsSystems.radialImpulse(falloff, it.massKg)
            it.velocityX += dx / d * impulse
            it.velocityY += dy / d * impulse
            damage(it, dmg * (1f - 0.5f * d / r), null)
        }
    }

    // ---------------------------------------------------------------- powers
    private fun paint(cx: Float, cy: Float, r: Int, f: (Int, Int) -> Unit) {
        val xi = cx.toInt(); val yi = cy.toInt()
        for (dy in -r..r) for (dx in -r..r) {
            if (dx * dx + dy * dy > r * r + r) continue
            val x = xi + dx; val y = yi + dy
            if (inBounds(x, y)) f(y * w + x, tiles[y * w + x].toInt())
        }
    }

    private fun terrain(cx: Float, cy: Float, r: Int, to: Int, landOnly: Boolean, prob: Float = 1f) {
        paint(cx, cy, r) { i, t ->
            if (landOnly && Tile.isWater(t)) return@paint
            if (prob < 1f && rnd.nextFloat() > prob) return@paint
            if (to == Tile.FOREST && (t == Tile.MOUNTAIN || t == Tile.HILLS || t == Tile.LAVA)) return@paint
            if (t != to) {
                setTile(i, to)
                if (to == Tile.DEEP || to == Tile.SHALLOW || to == Tile.LAVA || to == Tile.MOUNTAIN) { removeBuilding(i); fire[i] = 0 }
                if (Tile.isWater(to)) fire[i] = 0
            }
        }
    }

    fun spawnAt(key: String, x: Float, y: Float, r: Int) {
        val sp = Sp.byKey(key) ?: return
        val ang = rnd.nextFloat() * 6.2831855f
        val d = sqrt(rnd.nextFloat()) * r
        val sx = x + cos(ang) * d
        val sy = y + sin(ang) * d
        val xi = sx.toInt(); val yi = sy.toInt()
        if (!inBounds(xi, yi)) return
        val t = tileAt(xi, yi)
        if (!sp.flies && !sp.swims && (t == Tile.DEEP || t == Tile.MOUNTAIN || t == Tile.LAVA)) return
        if (sp.swims && t == Tile.MOUNTAIN) return
        if (spawn(sp, sx, sy, true) != null) {
            sound("pop")
            val f = fxs()
            if (f.size < 60) f.add(Fx(Fx.SPAWN, sx, sy, 0.9f, 1.2f, sp.color))
        }
    }

    fun applyPower(id: String, x: Float, y: Float, r: Int) {
        when (id) {
            "awaken_pantheon" -> GodSystems.awakenPantheon(this, x, y)
            "summon_odin" -> GodSystems.summon(this, "odin", x, y)
            "summon_thor" -> GodSystems.summon(this, "thor", x, y)
            "summon_freya" -> GodSystems.summon(this, "freya", x, y)
            "near_demigod" -> GodSystems.ascendNearby(this, x, y, r, DivineTier.NEAR_DEMIGOD)
            "demigod_ascension" -> GodSystems.ascendNearby(this, x, y, r, DivineTier.DEMIGOD)
            "godhood_ascension" -> GodSystems.ascendNearby(this, x, y, r, DivineTier.GOD)
            "godly_council" -> GodSystems.council(this, x, y)
            // ---- terrain
            "deep" -> terrain(x, y, r, Tile.DEEP, false)
            "shallow" -> terrain(x, y, r, Tile.SHALLOW, false)
            "sand" -> terrain(x, y, r, Tile.SAND, false)
            "soil" -> terrain(x, y, r, Tile.SOIL, false)
            "grass" -> terrain(x, y, r, Tile.GRASS, true)
            "forest" -> terrain(x, y, r, Tile.FOREST, true, 0.5f)
            "hills" -> terrain(x, y, r, Tile.HILLS, false)
            "mountain" -> terrain(x, y, r, Tile.MOUNTAIN, false)
            "snow" -> terrain(x, y, r, Tile.SNOW, true)
            "lava" -> terrain(x, y, r, Tile.LAVA, false)
            "savanna" -> terrain(x, y, r, Tile.SAVANNA, true)
            "jungle" -> terrain(x, y, r, Tile.JUNGLE, true)
            "swamp" -> terrain(x, y, r, Tile.SWAMP, true)
            "permafrost" -> terrain(x, y, r, Tile.PERMAFROST, true)
            "maple" -> terrain(x, y, r, Tile.MAPLE, true)
            "mushroom" -> terrain(x, y, r, Tile.MUSHROOM, true)
            "enchanted" -> terrain(x, y, r, Tile.ENCHANTED, true)
            "arcane_desert" -> terrain(x, y, r, Tile.ARCANE_DESERT, true)
            "wasteland" -> terrain(x, y, r, Tile.WASTELAND, true)
            "infernal" -> terrain(x, y, r, Tile.INFERNAL, true)
            "corrupted" -> terrain(x, y, r, Tile.CORRUPTED, true)
            "celestial" -> terrain(x, y, r, Tile.CELESTIAL, true)
            "birch" -> terrain(x, y, r, Tile.BIRCH, true)
            "flower" -> terrain(x, y, r, Tile.FLOWER, true)
            "clover" -> terrain(x, y, r, Tile.CLOVER, true)
            "garlic" -> terrain(x, y, r, Tile.GARLIC, true)
            "lemon" -> terrain(x, y, r, Tile.LEMON, true)
            "candy" -> terrain(x, y, r, Tile.CANDY, true)
            "rocklands" -> terrain(x, y, r, Tile.ROCKLANDS, true)
            "paradox" -> terrain(x, y, r, Tile.PARADOX, true)
            "singularity" -> terrain(x, y, r, Tile.SINGULARITY, true)
            "tumor" -> { terrain(x, y, r, Tile.TUMOR, true); spawnAt("tumor", x, y, 1) }
            "biomass" -> { terrain(x, y, r, Tile.BIOMASS, true); spawnAt("biomass", x, y, 1) }
            "pumpkin" -> { terrain(x, y, r, Tile.PUMPKIN, true); spawnAt("pumpkin", x, y, 1) }
            "cyber" -> { terrain(x, y, r, Tile.CYBER, true); spawnAt("cyborg", x, y, 1) }
            "spirit_grove" -> {
                terrain(x, y, r, Tile.SPIRIT_GROVE, true)
                spawnAt("wisp", x, y, 1); spawnAt("fairy", x, y, 1)
            }
            "pickaxe" -> paint(x, y, r) { i, t ->
                val nt = when (t) {
                    Tile.MOUNTAIN, Tile.SNOW -> Tile.HILLS
                    Tile.HILLS, Tile.LAVA -> Tile.SOIL
                    else -> t
                }
                if (nt != t) setTile(i, nt)
            }
            "sickle" -> paint(x, y, r) { i, t -> if (t == Tile.FOREST) setTile(i, Tile.GRASS) }
            "sponge" -> paint(x, y, r) { i, t ->
                if (t == Tile.SHALLOW || t == Tile.DEEP) setTile(i, Tile.SAND)
                else if (t == Tile.LAVA) setTile(i, Tile.HILLS)
                fire[i] = 0
            }
            "eraser" -> {
                paint(x, y, r) { i, _ -> removeBuilding(i); fire[i] = 0 }
                forEachNear(x, y, r + 0.5f) { kill(it) }
            }
            // ---- life
            "bless" -> forEachNear(x, y, r + 1.5f) {
                it.hp = it.maxHp; it.hunger = 1f; it.burning = 0f; it.infected = -1f; it.mad = 0f
            }.also { fxs().add(Fx(Fx.RING, x, y, 0.9f, r + 1.5f)); sound("bless") }
            "curse" -> { forEachNear(x, y, r + 1.5f) { damage(it, it.sp.hp * 0.5f, null); it.mad = 10f }; fxs().add(Fx(Fx.CURSE, x, y, 1.0f, r + 1.5f)) }
            "friendship" -> {
                val ks = HashSet<Int>()
                forEachNear(x, y, r + 4f) { if (it.kingdomId >= 0) ks.add(it.kingdomId) }
                wars.removeAll { w2 -> ks.contains((w2 / 100000L).toInt()) || ks.contains((w2 % 100000L).toInt()) }
                forEachNear(x, y, r + 2f) { it.breedCd = 0f; it.hunger = min(1f, it.hunger + 0.3f) }
                fxs().add(Fx(Fx.RING, x, y, 0.9f, r + 3f, 0xFFFF80B0.toInt()))
            }
            "spite" -> {
                val ks = ArrayList<Int>()
                forEachNear(x, y, r + 6f) { if (it.kingdomId >= 0 && !ks.contains(it.kingdomId)) ks.add(it.kingdomId) }
                if (ks.size >= 2 && wars.add(warKey(ks[0], ks[1]))) {
                    log("${kingdomById(ks[0])?.name} declared war on ${kingdomById(ks[1])?.name}")
                }
                forEachNear(x, y, r + 2f) { it.mad = 12f }
            }
            "madness" -> forEachNear(x, y, r + 1.5f) { it.mad = 20f }
            "plague" -> forEachNear(x, y, r + 1.5f) { if (it.sp.kind != Kind.MONSTER) it.infected = 10f }
            // ---- nature
            "heat" -> paint(x, y, r) { i, t ->
                if (t == Tile.SNOW) setTile(i, Tile.SOIL)
                else if (t == Tile.SHALLOW && rnd.nextFloat() < 0.1f) setTile(i, Tile.SAND)
                else if (Tile.isFlammable(t) && rnd.nextFloat() < 0.1f) ignite(i)
            }
            "cold" -> paint(x, y, r) { i, t ->
                if ((t == Tile.GRASS || t == Tile.SOIL || t == Tile.WASTE || t == Tile.SAND) && rnd.nextFloat() < 0.6f) setTile(i, Tile.SNOW)
                else if (t == Tile.LAVA) setTile(i, Tile.HILLS)
                fire[i] = 0
            }
            "lightning" -> lightning(x, y)
            "rain" -> zones.add(Zone(Zone.RAIN, x, y, 8f, 25f))
            "tornado" -> zones.add(Zone(Zone.TORNADO, x, y, 3f, 25f).also {
                it.vx = rnd.nextFloat() * 2f - 1f; it.vy = rnd.nextFloat() * 2f - 1f
            })
            "fire" -> paint(x, y, r) { i, t ->
                if (rnd.nextFloat() < 0.7f) { if (Tile.isFlammable(t) || bld[i] > 0) ignite(i) else if (!Tile.isWater(t)) igniteForce(i, 6) }
            }.also { forEachNear(x, y, r + 0.5f) { it.burning = 5f } }
            "earthquake" -> {
                fxs().add(Fx(Fx.QUAKE, x, y, 1.6f, 8f))
                paint(x, y, 8) { i, t ->
                    if (rnd.nextFloat() < 0.5f) {
                        removeBuildingChance(i, 0.8f)
                        when (t) {
                            Tile.MOUNTAIN -> setTile(i, Tile.HILLS)
                            Tile.HILLS -> setTile(i, Tile.SOIL)
                            Tile.SOIL, Tile.GRASS, Tile.SAND -> if (rnd.nextFloat() < 0.12f) setTile(i, Tile.SHALLOW)
                        }
                    }
                }
                forEachNear(x, y, 8f) { damage(it, 20f, null) }
            }
            "meteor" -> zones.add(Zone(Zone.METEOR, x, y, 1f, 0.9f))
            "acid" -> zones.add(Zone(Zone.ACID, x, y, 6f, 14f))
            "volcano" -> { zones.add(Zone(Zone.VOLCANO, x, y, 3.5f, 16f)); sound("boom") }
            // ---- destruction
            "tnt" -> explode(x, y, 4f, 0.2f, true, 150f)
            "bomb" -> explode(x, y, 8f, 0.3f, true, 300f)
            "atomic" -> explode(x, y, 22f, 0.8f, true, 1000f)
            "napalm" -> {
                paint(x, y, 6) { i, _ -> igniteForce(i, 60 + rnd.nextInt(40)) }
                forEachNear(x, y, 6f) { it.burning = 8f }
                fxs().add(Fx(Fx.EXPLOSION, x, y, 0.8f, 6f))
            }
            "blackhole" -> zones.add(Zone(Zone.BLACKHOLE, x, y, 2f, 8f))
            // ---- other
            "gift_tech", "era_leap", "divine_tool", "awaken", "spirit_vein", "teach_spell", "boost_realm" -> civPower(id, x, y, r)
            // ---- godly worldcraft: large-scale powers with ecological consequences
            "genesis" -> {
                paint(x, y, r + 2) { i, t ->
                    if (!Tile.isWater(t) && t != Tile.MOUNTAIN && t != Tile.LAVA) {
                        setTile(i, if (rnd.nextFloat() < 0.38f) Tile.FOREST else Tile.GRASS)
                        fire[i] = 0
                    }
                }
                forEachNear(x, y, r + 4f) { it.hp = it.maxHp; it.hunger = 1f; it.burning = 0f }
                repeat(4) { spawnAt(if (it and 1 == 0) "deer" else "rabbit", x, y, r + 2) }
                fxs().add(Fx(Fx.RING, x, y, 1.2f, r + 4f, 0xFF8BE7A0.toInt()))
                log("A new cradle of life blossomed")
                sound("bless")
            }
            "worldheart" -> {
                terrain(x, y, r + 1, Tile.ENCHANTED, true)
                civPower("spirit_vein", x, y, r + 1)
                forEachNear(x, y, r + 3f) { if (it.realm > 0) it.hp = min(it.maxHp, it.hp + it.maxHp * 0.25f) }
                log("A Worldheart awakened beneath the land")
            }
            "verdant_bloom" -> {
                paint(x, y, r + 2) { i, t ->
                    if (t == Tile.SOIL || t == Tile.WASTE || t == Tile.SAVANNA || t == Tile.GRASS) {
                        setTile(i, if (rnd.nextFloat() < 0.32f) Tile.JUNGLE else Tile.GRASS)
                        fire[i] = 0
                    }
                }
                forEachNear(x, y, r + 4f) { it.hp = it.maxHp; it.hunger = min(1f, it.hunger + 0.55f); it.infected = -1f }
                fxs().add(Fx(Fx.RING, x, y, 1f, r + 4f, 0xFF58D68D.toInt()))
            }
            "celestial_blessing" -> {
                forEachNear(x, y, r + 4f) {
                    it.hp = it.maxHp; it.hunger = 1f; it.burning = 0f; it.infected = -1f; it.mad = 0f
                    if (it.sp.kind == Kind.SAPIENT) it.realm = (it.realm + 1).coerceAtMost(10)
                }
                paint(x, y, r) { i, t -> if (!Tile.isWater(t) && t != Tile.MOUNTAIN) setTile(i, Tile.CELESTIAL) }
                fxs().add(Fx(Fx.RING, x, y, 1.4f, r + 5f, 0xFFFFE6A0.toInt()))
                log("Celestial light descended upon the chosen")
            }
            "abyssal_rift" -> {
                paint(x, y, r) { i, t -> if (!Tile.isWater(t) && t != Tile.MOUNTAIN) setTile(i, Tile.CORRUPTED) }
                forEachNear(x, y, r + 3f) { damage(it, it.maxHp * 0.22f, null); it.mad = 12f }
                zones.add(Zone(Zone.BLACKHOLE, x, y, 1.8f, 6f))
                fxs().add(Fx(Fx.CURSE, x, y, 1.2f, r + 4f))
                log("An abyssal rift tore through the world")
            }
            "tide_surge" -> {
                terrain(x, y, r + 1, Tile.SHALLOW, false)
                zones.add(Zone(Zone.RAIN, x, y, r + 3f, 20f))
                forEachNear(x, y, r + 2f) { it.burning = 0f }
                log("A divine tide reshaped the coast")
            }
            "mountain_ascension" -> {
                paint(x, y, r + 1) { i, t ->
                    if (!Tile.isWater(t) && t != Tile.LAVA && rnd.nextFloat() < 0.7f) {
                        setTile(i, if (rnd.nextFloat() < 0.24f) Tile.MOUNTAIN else Tile.HILLS)
                        removeBuildingChance(i, 0.9f)
                    }
                }
                fxs().add(Fx(Fx.QUAKE, x, y, 1.4f, r + 2f))
                log("The mountains rose at a god's command")
            }
            "time_weave" -> {
                time += 90.0
                forEachNear(x, y, r + 3f) { if (it.alive) { it.breedCd = 0f; it.think = 0f } }
                fxs().add(Fx(Fx.RING, x, y, 1.1f, r + 4f, 0xFF9D8BFF.toInt()))
                log("Time folded around this place")
            }
            "elemental_dominion" -> {
                paint(x, y, r) { i, t ->
                    if (!Tile.isWater(t) && rnd.nextFloat() < 0.5f) setTile(i, if (rnd.nextBoolean()) Tile.INFERNAL else Tile.PERMAFROST)
                }
                forEachNear(x, y, r + 2f) { if (rnd.nextBoolean()) it.burning = 5f else damage(it, it.maxHp * 0.12f, null) }
                fxs().add(Fx(Fx.BURST, x, y, 1.1f, r + 3f, 0xFFE9A7FF.toInt()).also { it.element = 6 })
                log("The elements answered their sovereign")
            }

            "starfall" -> {
                repeat(5) {
                    val sx = (x + rnd.nextFloat() * (r * 2 + 1) - r).coerceIn(1f, w - 2f)
                    val sy = (y + rnd.nextFloat() * (r * 2 + 1) - r).coerceIn(1f, h - 2f)
                    zones.add(Zone(Zone.METEOR, sx, sy, 1.1f + rnd.nextFloat(), 1.15f))
                }
                fxs().add(Fx(Fx.RING, x, y, 1.2f, r + 5f, 0xFFFFC878.toInt()))
                log("A constellation answered the call of Starfall")
                sound("boom")
            }
            "storm_crown" -> {
                zones.add(Zone(Zone.RAIN, x, y, r + 5f, 28f))
                repeat(3) {
                    val sx = (x + rnd.nextFloat() * (r * 2 + 1) - r).coerceIn(1f, w - 2f)
                    val sy = (y + rnd.nextFloat() * (r * 2 + 1) - r).coerceIn(1f, h - 2f)
                    lightning(sx, sy)
                }
                fxs().add(Fx(Fx.RING, x, y, 1f, r + 4f, 0xFF9AD7FF.toInt()))
                log("The Storm Crown gathered clouds and chained lightning")
            }
            "divine_aegis" -> {
                forEachNear(x, y, r + 4f) {
                    it.shield = max(it.shield, it.maxHp * 0.75f)
                    it.burning = 0f; it.infected = -1f; it.frozen = 0f; it.mad = 0f
                    it.hp = min(it.maxHp, it.hp + it.maxHp * 0.2f)
                }
                fxs().add(Fx(Fx.RING, x, y, 1.3f, r + 5f, 0xFFBDEBFF.toInt()))
                log("A divine aegis guarded the living")
                sound("bless")
            }
            "arcane_convergence" -> {
                paint(x, y, r + 2) { i, t ->
                    if (!Tile.isWater(t) && t != Tile.MOUNTAIN && t != Tile.LAVA) {
                        setTile(i, if (rnd.nextFloat() < 0.48f) Tile.CRYSTAL else Tile.ENCHANTED)
                        fire[i] = 0
                    }
                }
                forEachNear(x, y, r + 4f) {
                    if (it.talent > 0f || it.sp.kind == Kind.SAPIENT) {
                        it.talent = (it.talent + 0.12f).coerceAtMost(1f)
                        it.mana = min(it.maxMana, it.mana + it.maxMana * 0.65f)
                        if (it.element < 0) it.element = rnd.nextInt(9)
                    }
                }
                fxs().add(Fx(Fx.BURST, x, y, 1.2f, r + 4f, 0xFFB99BFF.toInt()).also { it.element = 7 })
                log("Arcane currents converged into a crystal sanctum")
            }
            "soul_awakening" -> {
                var awakened = 0
                forEachNear(x, y, r + 4f) {
                    if (it.sp.kind == Kind.SAPIENT) {
                        val before = it.talent
                        it.talent = (it.talent + 0.18f).coerceAtMost(1f)
                        it.mana = min(it.maxMana, it.mana + 35f)
                        if (it.element < 0) it.element = rnd.nextInt(9)
                        if (before < 0.25f && it.talent >= 0.25f) awakened++
                    }
                }
                fxs().add(Fx(Fx.RING, x, y, 1.25f, r + 5f, 0xFFFFA8D8.toInt()))
                log("$awakened souls awakened to latent magic")
            }
            "great_migration" -> {
                val herds = arrayOf("deer", "rabbit", "sheep", "goat", "buffalo", "monkey", "penguin")
                val hunters = arrayOf("wolf", "fox", "hyena")
                repeat(12) { spawnAt(herds[it % herds.size], x, y, r + 3) }
                repeat(3) { spawnAt(hunters[it % hunters.size], x, y, r + 3) }
                fxs().add(Fx(Fx.RING, x, y, 1.2f, r + 5f, 0xFFB7E58A.toInt()))
                log("A great migration brought new life to the region")
            }
            "tectonic_rift" -> {
                val span = (r + 5).coerceAtMost(28)
                for (offset in -span..span) {
                    val px = (x.toInt() + offset).coerceIn(1, w - 2)
                    val py = (y.toInt() + offset / 3).coerceIn(1, h - 2)
                    val index = py * w + px
                    val old = tileAt(px, py)
                    if (!Tile.isWater(old)) {
                        setTile(index, if (abs(offset) % 5 == 0) Tile.LAVA else Tile.HILLS)
                        fire[index] = 0
                        removeBuildingChance(index, 0.9f)
                    }
                }
                forEachNear(x, y, span.toFloat()) { damage(it, it.maxHp * 0.35f, null) }
                fxs().add(Fx(Fx.QUAKE, x, y, 1.7f, span.toFloat()))
                log("A tectonic rift split the earth")
                sound("boom")
            }
            "age_of_miracles" -> {
                skipToNextAge()
                forEachNear(x, y, r + 5f) {
                    it.hp = it.maxHp; it.hunger = 1f; it.burning = 0f
                    it.infected = -1f; it.frozen = 0f; it.mad = 0f
                    it.breedCd = 0f
                }
                fxs().add(Fx(Fx.RING, x, y, 1.5f, r + 6f, 0xFFFFE7A0.toInt()))
                log("The world crossed into a new age of miracles")
                sound("bless")
            }
            "magnet" -> forEachNear(x, y, r + 5f) {
                val dx = x - it.x; val dy = y - it.y
                val d = sqrt(dx * dx + dy * dy)
                if (d > 0.4f && !it.sp.flies) { it.x += dx / d * 0.45f; it.y += dy / d * 0.45f }
                it.hasTarget = false
            }
            "feast" -> {
                forEachNear(x, y, r + 3f) { it.hunger = min(1f, it.hunger + 0.5f) }
                paint(x, y, r + 2) { i, t -> if ((t == Tile.SOIL || t == Tile.WASTE) && rnd.nextFloat() < 0.5f) setTile(i, Tile.GRASS) }
                fxs().add(Fx(Fx.RING, x, y, 0.8f, r + 3f))
            }
            "finger" -> creatureAt(x, y, 2.5f)?.let { kill(it); fxs().add(Fx(Fx.RING, it.x, it.y, 0.6f, 2f)) }
            "tower_99" -> if (!TowerSystems.plant(this, x, y)) log("The ground rejects the tower here; choose open, solid land away from other towers")
            else -> {
                if (id.startsWith("spawn:")) spawnAt(id.substring(6), x, y, r)
            }
        }
    }
}
