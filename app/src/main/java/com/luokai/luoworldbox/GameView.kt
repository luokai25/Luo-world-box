package com.luokai.luoworldbox

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.luokai.luoworldbox.core.Act
import com.luokai.luoworldbox.core.Creature
import com.luokai.luoworldbox.core.Fx
import com.luokai.luoworldbox.core.Job
import com.luokai.luoworldbox.core.Sp
import com.luokai.luoworldbox.core.SurfaceWaterSystems
import com.luokai.luoworldbox.core.WorldClimateSystems
import com.luokai.luoworldbox.core.WorldWeather
import com.luokai.luoworldbox.core.civ.Content
import com.luokai.luoworldbox.core.civ.Items
import com.luokai.luoworldbox.core.civ.TechniqueSystems
import com.luokai.luoworldbox.core.civ.SkillTracks
import com.luokai.luoworldbox.core.civ.STYLE_OF_SPECIES
import com.luokai.luoworldbox.core.Kind
import com.luokai.luoworldbox.core.Report
import com.luokai.luoworldbox.core.MetaSystems
import com.luokai.luoworldbox.core.IdentitySystems
import com.luokai.luoworldbox.core.PoliticsSystems
import com.luokai.luoworldbox.core.SubspeciesSystems
import com.luokai.luoworldbox.core.DimensionalSystems
import com.luokai.luoworldbox.core.GodSystems
import com.luokai.luoworldbox.core.DivineTier
import com.luokai.luoworldbox.core.DimensionalTerrain
import com.luokai.luoworldbox.core.SaveStore
import com.luokai.luoworldbox.core.TileRender
import com.luokai.luoworldbox.core.STEP
import com.luokai.luoworldbox.core.Tile
import com.luokai.luoworldbox.core.World
import com.luokai.luoworldbox.core.Village
import com.luokai.luoworldbox.core.WorldConfig
import com.luokai.luoworldbox.core.WorldGen
import com.luo.luoworldbox.core.WorldViewTransform
import com.luo.luoworldbox.core.Camera3DGroundPoint
import com.luo.luoworldbox.core.Camera3DState
import com.luo.luoworldbox.core.SpatialCameraFit
import com.luo.luoworldbox.core.BiomeVisualSystems
import com.luo.luoworldbox.core.SpatialTerrainPicker
import com.luo.luoworldbox.core.SpatialIslandInput
import com.luo.luoworldbox.core.SpatialWorldSceneBuilder
import com.luo.luoworldbox.core.SpatialAtmosphere
import com.luo.luoworldbox.core.SpatialLighting
import com.luo.luoworldbox.core.SpatialIslandPicker
import com.luo.luoworldbox.core.SpatialIslandWorldLayout
import com.luo.luoworldbox.core.SpatialIslandWorldPlacement
import com.luokai.luoworldbox.core.IslandWorldSystems
import com.luokai.luoworldbox.core.IslandWorldTravelSystems
import android.graphics.LinearGradient
import android.graphics.Shader
import com.luokai.luoworldbox.core.TowerSystems
import com.luokai.luoworldbox.core.Zone
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class CanvasMenuEntry(
    val title: String,
    val metric: String,
    val detail: String,
    val action: () -> Unit
)

private fun buildingVariant(type: Int, x: Int, y: Int): Int {
    // Stable across frames and saves; nearby buildings receive different facade details.
    var h = type * 0x45d9f3b
    h = (h xor (x * 0x27d4eb2d)) * 0x45d9f3b
    h = (h xor (y * 0x165667b1)) * 0x45d9f3b
    return h and 0x7fffffff
}

class GameView(context: Context, private val host: Host) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    interface Host {
        fun showInfo(title: String, text: String)
        fun openMenu()
        fun confirmPower(name: String, onResult: (Boolean) -> Unit)
    }

    // ------------------------------------------------------------------ state
    @Volatile var world: World? = null
    @Volatile private var loading = true
    @Volatile private var loadingText = "Splitting atoms..."
    @Volatile private var loadRequestId = 0L
    @Volatile var appPaused = false
    @Volatile var paused = false
    @Volatile var showBorders = true
    @Volatile var showMini = true
    @Volatile var minimapLayer = 0
    val minimapLayerName: String
        get() = arrayOf("Terrain", "Kingdoms", "Population", "Technology", "Spirit network")[minimapLayer.coerceIn(0, 4)]
    fun cycleMinimapLayer() { minimapLayer = (minimapLayer + 1) % 5 }
    @Volatile var sfx: Sfx? = null
    private val sprites = SpriteBank()
    private val settlementBoundaryPath = Path()
    private val spatialPath = Path()
    private val buildingPennantPath = Path()
    private val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cachedSpatialTerrain: com.luo.luoworldbox.core.SpatialTerrainFrame? = null
    private var cachedSpatialTerrainWorld: World? = null
    private var cachedSpatialTerrainCamera: Camera3DState? = null
    private var cachedSpatialViewportWidth = 0f
    private var cachedSpatialViewportHeight = 0f
    private data class IslandTerrainCache(
        val world: World, val camera: Camera3DState,
        val viewportWidth: Float, val viewportHeight: Float,
        val maxSamples: Int,
        val frame: com.luo.luoworldbox.core.SpatialTerrainFrame
    )
    private val cachedIslandTerrains = HashMap<Int, IslandTerrainCache>()
    private val settlementBoundaryRadii = FloatArray(36)
    private val ui = Handler(Looper.getMainLooper())
    private val cmds = ConcurrentLinkedQueue<Runnable>()
    private var thread: Thread? = null
    @Volatile private var running = false

    // camera (tile units)
    @Volatile private var camX = 64f
    @Volatile private var camY = 64f
    @Volatile private var zoom = 5f
    @Volatile private var needFit = true
    @Volatile private var spatialViewEnabled = false
    @Volatile private var spatialCamera = Camera3DState(64f, 64f)
    @Volatile private var selectedSkyIslandId = -1
    @Volatile private var activeIslandWorldId = -1

    // HUD state
    // Simulation multipliers are relative to the old ×4 setting, now the normal ×1 baseline.
    private val speeds = intArrayOf(4, 8, 16, 32)
    @Volatile private var speedIdx = 0
    @Volatile private var tab = Tab.SHAPING
    private var tabIndicatorPosition = 0f
    @Volatile private var selected: Power? = null
    @Volatile private var inspectionReachDp = 18f
    private data class TileSnapshot(val tile: Byte, val fire: Byte)
    private data class TerrainEdit(val world: World, val before: Map<Int, TileSnapshot>, val after: Map<Int, TileSnapshot>)
    private val terrainUndo = java.util.ArrayDeque<TerrainEdit>()
    private val terrainRedo = java.util.ArrayDeque<TerrainEdit>()
    private var activeTerrainBefore: LinkedHashMap<Int, TileSnapshot>? = null
    private var activeTerrainTarget: World? = null
    private var activeTerrainOverflow = false
    @Volatile var undoCount = 0
        private set
    @Volatile var redoCount = 0
        private set
    private val dangerousPowerIds = setOf(
        "tnt", "bomb", "atomic", "napalm", "blackhole", "earthquake", "volcano",
        "meteor", "abyssal_rift", "starfall", "storm_crown", "tectonic_rift",
        "elemental_dominion", "time_weave", "age_of_miracles", "finger",
        "godhood_ascension", "demigod_ascension", "mountain_ascension", "tide_surge",
        "genesis", "verdant_bloom", "celestial_blessing", "arcane_convergence"
    )
    private val undoableTerrainPowers = setOf(
        "deep", "shallow", "sand", "soil", "grass", "forest", "hills", "mountain",
        "snow", "lava", "savanna", "jungle", "swamp", "permafrost", "maple",
        "mushroom", "enchanted", "arcane_desert", "wasteland", "infernal",
        "corrupted", "celestial", "birch", "flower", "clover", "garlic",
        "lemon", "candy", "rocklands", "paradox", "singularity"
    )
    private val brushSizes = intArrayOf(1, 2, 3, 5, 8)
    @Volatile private var brushIdx = 1
    @Volatile private var scrollX = 0f

    // touch state
    private val MODE_NONE = 0
    private val MODE_HUD = 1
    private val MODE_PAN = 2
    private val MODE_PAINT = 3
    private val MODE_ZOOM = 4
    private val MODE_MINI = 5
    private val MODE_DIMENSION_UI = 6
    private val MODE_DIMENSION_CREATE = 7
    private val MODE_DIMENSION_MOVE = 8
    private val MODE_DIMENSION_BLOCK = 9
    private val MODE_DIMENSION_ERASE = 10
    private val MODE_DIMENSION_ROTATE = 11
    private val MODE_DIMENSION_HARVEST = 12
    private val MODE_PANEL = 13
    private val MODE_SPATIAL_TOGGLE = 14
    private val MODE_CAMERA_TOPDOWN = 15
    private val MODE_CAMERA_FIT = 16
    @Volatile private var panelOpen = false
    @Volatile private var panelClosing = false
    @Volatile private var panelTransition = 1f
    @Volatile private var panelTitle = ""
    @Volatile private var panelBody = ""
    @Volatile private var panelSubtitle = ""
    @Volatile private var panelPortrait: Bitmap? = null
    @Volatile private var panelHealth = -1f
    @Volatile private var panelCreature: Creature? = null
    @Volatile private var panelCreatureTab = 0
    @Volatile private var panelCreaturePartnerId = -1
    @Volatile private var panelCreatureChildrenCount = 0
    @Volatile private var panelMenu = false
    @Volatile private var panelMenuEntries: List<CanvasMenuEntry> = emptyList()
    @Volatile private var panelScroll = 0f
    private data class PanelHistory(
        val title: String, val body: String, val subtitle: String,
        val portrait: Bitmap?, val health: Float, val creature: Creature?,
        val creatureTab: Int, val partnerId: Int, val childrenCount: Int,
        val menu: Boolean, val entries: List<CanvasMenuEntry>, val scroll: Float
    )
    private val panelHistory = LuoUIControllers.PanelManager<PanelHistory>(12)
    private fun rememberPanelForNavigation() {
        if (!panelOpen) return
        val previous = panelHistory.peek()
        if (previous?.title == panelTitle && previous.menu == panelMenu) return
        panelHistory.push(PanelHistory(
            panelTitle, panelBody, panelSubtitle, panelPortrait, panelHealth,
            panelCreature, panelCreatureTab, panelCreaturePartnerId,
            panelCreatureChildrenCount, panelMenu, panelMenuEntries, panelScroll
        ))
    }
    private var panelLastY = 0f
    private var panelDragged = false
    private var lastInspectionScreenX = Float.NaN
    private var lastInspectionScreenY = Float.NaN
    private var lastInspectionAtMs = 0L
    private var inspectionCycleIndex = 0
    @Volatile private var creatureRelocationArmed = false
    @Volatile private var creatureRelocationId = -1
    private data class CreatureMove(val id: Int, val fromX: Float, val fromY: Float, val toX: Float, val toY: Float)
    private val creatureMoveUndo = java.util.ArrayDeque<CreatureMove>()
    private val creatureMoveRedo = java.util.ArrayDeque<CreatureMove>()
    @Volatile private var dimensionalView = false
    @Volatile private var dimensionalCreate = false
    @Volatile private var dimensionalMove = false
    @Volatile private var dimensionalBlock = false
    @Volatile private var dimensionalErase = false
    @Volatile private var dimensionalRotate = false
    @Volatile private var dimensionalHarvest = false
    private val dimensionalRotationLock = Any()
    private var pendingRotationXW = 0f
    private var pendingRotationYW = 0f
    private var pendingRotationZW = 0f
    private var pendingRotationXY = 0f
    private var pendingRotationXZ = 0f
    private var pendingRotationYZ = 0f
    @Volatile private var selectedDimensionalId = -1
    private var dimensionalUiAction = ""
    @Volatile private var mode = MODE_NONE
    @Volatile private var paintX = 0f
    @Volatile private var paintY = 0f
    @Volatile private var firstPaint = false
    private var lastApply = 0L
    private var lastWx = 0f
    private var lastWy = 0f
    private var downX = 0f
    private var downY = 0f
    private var downT = 0L
    private var moved = false
    private var lastX = 0f
    private var lastY = 0f
    private var hudStartX = 0f
    private var hudScrollStart = 0f
    private var zMidX = 0f
    private var zMidY = 0f
    private var zDist = 1f

    // rendering
    private val dp = resources.displayMetrics.density
    @Volatile private var bitmap: Bitmap? = null
    private var bmpWorld: World? = null
    private var rowBuf = IntArray(0)
    private val fx = Effects(resources.displayMetrics.density)
    @Volatile private var frameDt = 0.016f
    private var oomRetried = false
    @Volatile var lastError: String = ""
    private val dst = RectF()
    private val rect = RectF()
    private val oval = RectF()
    private val bmpPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val mapPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val addPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val flyingSword: Int by lazy { Items.make(Content.kindById["flying_sword"]!!.index, Content.matById["spirit_iron"]!!.index, 4, 0) }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x38000000 }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dimensionalVertexBuffer = FloatArray(64)
    private val dimensionalPath = Path()
    private val dimensionalWPath = Path()
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private var frame = 0
    private var popCache = 0
    private var mobCache = 0
    private val toasts = ArrayList<String>()
    private val toastLife = ArrayList<Float>()

    init {
        holder.addCallback(this)
        isFocusable = true
    }

    // ------------------------------------------------------------------ lifecycle
    override fun surfaceCreated(h: SurfaceHolder) {
        running = true
        thread = Thread(this, "luo-game").also { it.start() }
    }

    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) {}

    override fun surfaceDestroyed(h: SurfaceHolder) {
        running = false
        try { thread?.join(1500) } catch (e: InterruptedException) { }
        thread = null
    }

    // ------------------------------------------------------------------ public API
    /** Paints the whole map into a bitmap. Runs on a loading thread so the game never freezes on huge worlds. */
    private fun buildBitmap(w: World): Bitmap {
        val bmp = Bitmap.createBitmap(w.w, w.h, Bitmap.Config.ARGB_8888)
        val chunk = max(1, (1 shl 16) / w.w) + 1
        val buf = IntArray(w.w * chunk)
        var y = 0
        while (y < w.h) {
            val n = min(chunk, w.h - y)
            for (r in 0 until n) {
                val yy = y + r
                for (x in 0 until w.w) buf[r * w.w + x] = TileRender.color(w, yy * w.w + x, x, yy, 0)
            }
            bmp.setPixels(buf, 0, w.w, 0, y, w.w, n)
            y += n
        }
        return bmp
    }

    @Synchronized
    private fun beginLoad(message: String): Long {
        loadRequestId += 1L
        loading = true
        loadingText = message
        return loadRequestId
    }

    private fun failLoad(requestId: Long, message: String) {
        if (requestId != loadRequestId) return
        loading = false
        loadingText = message
        cmds.add(Runnable {
            if (requestId != loadRequestId) return@Runnable
            toasts.add(message)
            toastLife.add(6f)
            if (toasts.size > 5) {
                toasts.removeAt(0)
                toastLife.removeAt(0)
            }
        })
        ui.post {
            if (requestId == loadRequestId) host.showInfo("World loading failed", message)
        }
    }

    private fun install(w: World, bmp: Bitmap, requestId: Long) {
        cmds.add(Runnable {
            if (requestId != loadRequestId) {
                bmp.recycle()
                return@Runnable
            }
            bitmap?.recycle()
            bitmap = bmp
            bmpWorld = w
            cachedIslandTerrains.clear()
            w.clearDirty()
            terrainUndo.clear()
            terrainRedo.clear()
            activeTerrainBefore = null
            activeTerrainTarget = null
            activeTerrainOverflow = false
            creatureMoveUndo.clear()
            creatureMoveRedo.clear()
            creatureRelocationArmed = false
            creatureRelocationId = -1
            selectedSkyIslandId = -1
            activeIslandWorldId = -1
            selectedDimensionalId = -1
            lastInspectionScreenX = Float.NaN
            lastInspectionScreenY = Float.NaN
            lastInspectionAtMs = 0L
            inspectionCycleIndex = 0
            synchronized(dimensionalRotationLock) {
                pendingRotationXW = 0f
                pendingRotationYW = 0f
                pendingRotationZW = 0f
                pendingRotationXY = 0f
                pendingRotationXZ = 0f
                pendingRotationYZ = 0f
            }
            dimensionalCreate = false
            dimensionalMove = false
            dimensionalBlock = false
            dimensionalErase = false
            dimensionalRotate = false
            dimensionalHarvest = false
            undoCount = 0
            redoCount = 0
            world = w
            needFit = true
            oomRetried = false
            paused = false
            lastError = ""
            mode = MODE_NONE
            loading = false
        })
    }

    /** Leaves the current world untouched when a saved world cannot be decoded. */
    fun reportLoadFailure(message: String) {
        val requestId = beginLoad(message)
        if (requestId == loadRequestId) {
            loading = false
            loadingText = message
        }
    }

    fun newWorld(cfg: WorldConfig, seed: Long = System.currentTimeMillis()) {
        val requestId = beginLoad("Splitting atoms...")
        Thread({
            try {
                val c = cfg.copyConfig()
                var generated: World? = null
                var painted: Bitmap? = null
                while (painted == null) {
                    if (requestId != loadRequestId) return@Thread
                    try {
                        generated = WorldGen.generate(c, seed) { progress ->
                            if (requestId == loadRequestId) loadingText = progress
                        }
                        loadingText = "Painting the world..."
                        painted = buildBitmap(generated)
                    } catch (e: OutOfMemoryError) {
                        generated = null
                        if (c.sizeIndex <= 0) {
                            failLoad(requestId, "Not enough memory to create even the smallest world. Close other apps and try again.")
                            return@Thread
                        }
                        c.sizeIndex -= 1
                        loadingText = "Not enough memory, trying a smaller world..."
                    }
                }
                if (requestId != loadRequestId) {
                    painted?.recycle()
                    return@Thread
                }
                val readyWorld = generated
                val readyBitmap = painted
                if (readyWorld == null || readyBitmap == null) {
                    failLoad(requestId, "World generation did not produce a usable world.")
                    return@Thread
                }
                install(readyWorld, readyBitmap, requestId)
            } catch (e: Exception) {
                failLoad(requestId, "World generation failed: " + (e.message ?: e.javaClass.simpleName))
            } catch (e: OutOfMemoryError) {
                failLoad(requestId, "Not enough memory to create this world. Close other apps and try a smaller world.")
            }
        }, "luo-world-generation").start()
    }

    fun loadWorld(w: World) {
        val requestId = beginLoad("Painting the world...")
        Thread({
            try {
                val painted = buildBitmap(w)
                if (requestId != loadRequestId) {
                    painted.recycle()
                    return@Thread
                }
                install(w, painted, requestId)
            } catch (e: OutOfMemoryError) {
                failLoad(requestId, "This device does not have enough memory to open this world. The save file was preserved.")
            } catch (e: Exception) {
                failLoad(requestId, "Could not render this saved world: " + (e.message ?: e.javaClass.simpleName))
            }
        }, "luo-world-loading").start()
    }

    fun postGame(fn: (World) -> Unit) {
        cmds.add(Runnable { world?.let(fn) })
    }

    private fun pauseForMemoryFailure(title: String, message: String) {
        loading = true
        paused = true
        loadingText = message
        ui.post { host.showInfo(title, message) }
    }

    /** All toast state is owned by the game thread; UI callbacks enqueue instead of racing the renderer. */
    private fun queueToast(message: String, durationSeconds: Float = 3f) {
        cmds.add(Runnable {
            toasts.add(message)
            toastLife.add(durationSeconds)
            while (toasts.size > 5) {
                toasts.removeAt(0)
                if (toastLife.isNotEmpty()) toastLife.removeAt(0)
            }
            while (toastLife.size > toasts.size) toastLife.removeAt(0)
        })
    }

    fun queryGame(fn: (World) -> String, cb: (String) -> Unit) {
        cmds.add(Runnable {
            val w = world
            val s = if (w != null) fn(w) else ""
            ui.post { cb(s) }
        })
    }

    /** Typed, read-only snapshot query for UI directories that need structured records. */
    fun <T> queryGameSnapshot(fn: (World) -> T, cb: (T?) -> Unit) {
        cmds.add(Runnable {
            val w = world
            val snapshot = if (w != null) fn(w) else null
            ui.post { cb(snapshot) }
        })
    }

    fun saveSlot(slot: String, done: (Boolean) -> Unit) {
        cmds.add(Runnable {
            val w = world
            var ok = false
            if (w != null) {
                try {
                    SaveStore.save(context.filesDir, slot, w)
                    ok = true
                } catch (e: OutOfMemoryError) {
                    pauseForMemoryFailure("Save paused", "There was not enough memory to finish saving. Your current world remains in memory.")
                } catch (e: Exception) {
                }
            }
            ui.post { done(ok) }
        })
    }

    /** Blocks briefly; used from onPause so the world is written before the process may die. */
    fun saveNowBlocking() {
        if (!running) {
            // The surface thread may already have stopped during Activity pause.
            // In that case the world is no longer being mutated, so save it on a
            // short-lived worker rather than silently skipping the autosave.
            val snapshot = world ?: return
            val latch = CountDownLatch(1)
            Thread({
                try {
                    SaveStore.save(context.filesDir, SaveStore.AUTO, snapshot)
                } catch (e: OutOfMemoryError) {
                    pauseForMemoryFailure("Autosave paused", "There was not enough memory to finish autosaving. Your current world remains in memory.")
                } catch (e: Exception) {
                } finally {
                    latch.countDown()
                }
            }, "luo-pause-save").start()
            try { latch.await(2, TimeUnit.SECONDS) } catch (e: InterruptedException) { }
            return
        }
        val latch = CountDownLatch(1)
        cmds.add(Runnable {
            try {
                world?.let { SaveStore.save(context.filesDir, SaveStore.AUTO, it) }
            } catch (e: OutOfMemoryError) {
                pauseForMemoryFailure("Autosave paused", "There was not enough memory to finish autosaving. Your current world remains in memory.")
            } catch (e: Exception) {
            } finally {
                latch.countDown()
            }
        })
        try { latch.await(2, TimeUnit.SECONDS) } catch (e: InterruptedException) { }
    }

    fun currentWorldSize(): Int = world?.w ?: 128

    /** Move the camera to a world coordinate. Coordinates are tile centers. */
    fun focusAt(x: Float, y: Float, zoomTo: Float? = null) {
        camX = x
        camY = y
        if (zoomTo != null) zoom = zoomTo.coerceIn(minZoom(), 64f)
        clampCamera()
    }

    fun zoomBy(factor: Float) {
        if (factor <= 0f) return
        zoom = (zoom * factor).coerceIn(minZoom(), 64f)
        clampCamera()
    }

    fun fitWorld() {
        val w = world ?: return
        camX = w.w / 2f
        camY = w.h / 2f
        zoom = min(width / w.w.toFloat(), (height - barH) / w.h.toFloat()) * 0.94f
        zoom = zoom.coerceIn(minZoom(), 64f)
        clampCamera()
    }

    fun setInspectionPrecision(radiusDp: Float) {
        inspectionReachDp = radiusDp.coerceIn(6f, 40f)
    }

    /** Arm a two-tap creature relocation tool: select a creature, then choose a destination. */
    fun beginCreatureRelocation() {
        selected = null
        creatureRelocationId = -1
        creatureRelocationArmed = true
        host.showInfo("CREATURE RELOCATION", "Tap a living creature to select it. Then tap safe land to move it. The creature keeps its identity, skills, inventory, relationships and history.")
    }

    fun cancelCreatureRelocation() {
        creatureRelocationArmed = false
        creatureRelocationId = -1
    }

    fun undoCreatureRelocation() {
        cmds.add(Runnable {
            val move = if (creatureMoveUndo.isEmpty()) null else creatureMoveUndo.removeLast()
            val creature = move?.let { m -> world?.creatures?.firstOrNull { it.id == m.id && it.alive } }
            if (move == null || creature == null) {
                toasts.add("No reversible creature relocation"); toastLife.add(3f)
            } else if (abs(creature.x - move.toX) > 0.75f || abs(creature.y - move.toY) > 0.75f) {
                toasts.add("Undo skipped: this creature has moved since relocation"); toastLife.add(4f)
            } else {
                creature.x = move.fromX; creature.y = move.fromY
                creature.tx = move.fromX; creature.ty = move.fromY
                creature.hasTarget = false; creature.inside = false; creature.actTimer = 0f
                creatureMoveRedo.addLast(move)
                while (creatureMoveRedo.size > 15) creatureMoveRedo.removeFirst()
                toasts.add("Creature relocation undone"); toastLife.add(3f)
            }
        })
    }

    fun redoCreatureRelocation() {
        cmds.add(Runnable {
            val move = if (creatureMoveRedo.isEmpty()) null else creatureMoveRedo.removeLast()
            val creature = move?.let { m -> world?.creatures?.firstOrNull { it.id == m.id && it.alive } }
            if (move == null || creature == null) {
                toasts.add("No reversible creature relocation to redo"); toastLife.add(3f)
            } else if (abs(creature.x - move.fromX) > 0.75f || abs(creature.y - move.fromY) > 0.75f) {
                toasts.add("Redo skipped: this creature has moved since undo"); toastLife.add(4f)
            } else {
                creature.x = move.toX; creature.y = move.toY
                creature.tx = move.toX; creature.ty = move.toY
                creature.hasTarget = false; creature.inside = false; creature.actTimer = 0f
                creatureMoveUndo.addLast(move)
                while (creatureMoveUndo.size > 15) creatureMoveUndo.removeFirst()
                toasts.add("Creature relocation restored"); toastLife.add(3f)
            }
        })
    }

    fun clearSelectedPower() { selected = null }

    private fun positionPowerPreview() {
        paintX = width * 0.5f
        paintY = (height - barH) * 0.5f
    }

    private fun openBrushSettings() {
        val activePower = selected
        val entries = ArrayList<CanvasMenuEntry>()
        for (i in brushSizes.indices) {
            val radius = brushSizes[i]
            val diameter = radius * 2 + 1
            val current = i == brushIdx
            entries.add(
                CanvasMenuEntry(
                    "$diameter × $diameter tile footprint",
                    if (current) "ACTIVE · CIRCULAR" else "CIRCULAR BRUSH",
                    "Radius $radius tiles · affects a circular area inside this $diameter × $diameter tile boundary. The live world preview updates when selected.",
                    {
                        brushIdx = i
                        queueToast("Brush footprint: $diameter × $diameter tiles")
                    }
                )
            )
        }
        if (activePower != null) {
            entries.add(
                CanvasMenuEntry(
                    "Clear selected tool",
                    "CANCEL TOOL",
                    "Return to normal inspection and camera controls",
                    { selected = null }
                )
            )
        }
        val subtitle = if (activePower == null) {
            "Choose a default brush footprint. Select a world tool to preview it on the map."
        } else if (activePower.brush) {
            val radius = brushSizes[brushIdx]
            val diameter = radius * 2 + 1
            "${activePower.name} · circular ${diameter} × ${diameter} tile footprint · radius $radius"
        } else {
            "${activePower.name} is a single-target tool. Brush size applies to brush-enabled tools."
        }
        showCanvasMenu("BRUSH SETTINGS", subtitle, entries)
    }

    fun setBrushSize(size: Int) {
        brushIdx = brushSizes.indices.minByOrNull { abs(brushSizes[it] - size) } ?: 0
    }

    fun currentBrushSize(): Int = brushSizes[brushIdx]

    fun undoEdit() {
        cmds.add(Runnable {
            val edit = if (terrainUndo.isEmpty()) null else terrainUndo.removeLast()
            val w = edit?.world
            if (edit == null || w == null) {
                toasts.add("No reversible terrain stroke"); toastLife.add(3f)
            } else {
                val restore = LinkedHashMap<Int, TileSnapshot>()
                val redoState = LinkedHashMap<Int, TileSnapshot>()
                var conflicts = 0
                for ((index, expectedAfter) in edit.after) {
                    val current = TileSnapshot(w.tiles[index], w.fire[index])
                    if (current == expectedAfter) {
                        edit.before[index]?.let { restore[index] = it }
                        redoState[index] = expectedAfter
                    } else conflicts++
                }
                if (restore.isEmpty()) {
                    toasts.add("Undo skipped: the affected world tiles have changed since this stroke")
                    toastLife.add(4f)
                } else {
                    restoreSnapshot(w, restore)
                    terrainRedo.addLast(TerrainEdit(w, restore, redoState))
                    while (terrainRedo.size > 15) terrainRedo.removeFirst()
                    val changed = restore.size
                    undoCount = terrainUndo.size; redoCount = terrainRedo.size
                    toasts.add(if (conflicts > 0) "Undid $changed tiles · skipped $conflicts changed tiles" else "Terrain stroke undone")
                    toastLife.add(4f)
                }
            }
        })
    }

    fun redoEdit() {
        cmds.add(Runnable {
            val edit = if (terrainRedo.isEmpty()) null else terrainRedo.removeLast()
            val w = edit?.world
            if (edit == null || w == null) {
                toasts.add("No terrain stroke to redo"); toastLife.add(3f)
            } else {
                val applyAfter = LinkedHashMap<Int, TileSnapshot>()
                val undoBefore = LinkedHashMap<Int, TileSnapshot>()
                var conflicts = 0
                for ((index, expectedBefore) in edit.before) {
                    val current = TileSnapshot(w.tiles[index], w.fire[index])
                    if (current == expectedBefore) {
                        edit.after[index]?.let { applyAfter[index] = it }
                        undoBefore[index] = current
                    } else conflicts++
                }
                if (applyAfter.isEmpty()) {
                    toasts.add("Redo skipped: the affected world tiles have changed since undo")
                    toastLife.add(4f)
                } else {
                    restoreSnapshot(w, applyAfter)
                    terrainUndo.addLast(TerrainEdit(w, undoBefore, applyAfter))
                    while (terrainUndo.size > 15) terrainUndo.removeFirst()
                    undoCount = terrainUndo.size; redoCount = terrainRedo.size
                    val changed = applyAfter.size
                    toasts.add(if (conflicts > 0) "Redid $changed tiles · skipped $conflicts changed tiles" else "Terrain stroke restored")
                    toastLife.add(4f)
                }
            }
        })
    }

    private fun beginTerrainEdit(power: Power) {
        if (power.id !in undoableTerrainPowers) return
        cmds.add(Runnable {
            activeTerrainBefore = LinkedHashMap()
            activeTerrainTarget = world?.let { interactionWorld(it) }
            activeTerrainOverflow = false
        })
    }

    private fun finishTerrainEdit() {
        cmds.add(Runnable {
            val w = activeTerrainTarget ?: world
            val before = activeTerrainBefore
            activeTerrainBefore = null
            activeTerrainTarget = null
            val overflow = activeTerrainOverflow
            activeTerrainOverflow = false
            if (overflow) {
                terrainUndo.clear()
                terrainRedo.clear()
                undoCount = 0
                redoCount = 0
                toasts.add("Stroke too large for safe undo; use shorter strokes")
                toastLife.add(4f)
                return@Runnable
            }
            if (w == null || before.isNullOrEmpty()) return@Runnable
            val after = snapshotFor(w, before.keys)
            val changedBefore = LinkedHashMap<Int, TileSnapshot>()
            val changedAfter = LinkedHashMap<Int, TileSnapshot>()
            for ((index, old) in before) {
                val now = after[index] ?: continue
                if (old != now) { changedBefore[index] = old; changedAfter[index] = now }
            }
            if (changedBefore.isNotEmpty()) {
                terrainUndo.addLast(TerrainEdit(w, changedBefore, changedAfter))
                while (terrainUndo.size > 15) terrainUndo.removeFirst()
                terrainRedo.clear()
                undoCount = terrainUndo.size; redoCount = 0
            }
        })
    }

    private fun captureTerrainArea(w: World, x: Float, y: Float, radius: Int) {
        val before = activeTerrainBefore ?: return
        val xi = x.toInt(); val yi = y.toInt()
        for (dy in -radius..radius) for (dx in -radius..radius) {
            if (dx * dx + dy * dy > radius * radius + radius) continue
            val tx = xi + dx; val ty = yi + dy
            if (!w.inBounds(tx, ty)) continue
            val index = ty * w.w + tx
            if (before.size >= 12000 && !before.containsKey(index)) {
                activeTerrainOverflow = true
                continue
            }
            if (!before.containsKey(index)) before[index] = TileSnapshot(w.tiles[index], w.fire[index])
        }
    }

    private fun snapshotFor(w: World, indices: Collection<Int>): Map<Int, TileSnapshot> {
        val snapshot = LinkedHashMap<Int, TileSnapshot>(indices.size)
        for (index in indices) if (index in w.tiles.indices) snapshot[index] = TileSnapshot(w.tiles[index], w.fire[index])
        return snapshot
    }

    private fun restoreSnapshot(w: World, snapshot: Map<Int, TileSnapshot>) {
        for ((index, state) in snapshot) {
            w.setTile(index, state.tile.toInt())
            w.fire[index] = state.fire
        }
    }

    /** Shared in-world Canvas panel. The simulation is frozen while it is visible. */
    fun showPanel(title: String, body: String) {
        rememberPanelForNavigation()
        panelTitle = title
        panelBody = body
        panelSubtitle = ""
        panelPortrait = null
        panelHealth = -1f
        panelCreature = null
        panelCreatureTab = 0
        panelCreaturePartnerId = -1
        panelCreatureChildrenCount = 0
        panelMenu = false
        panelMenuEntries = emptyList()
        panelScroll = 0f
        panelOpen = true
        panelClosing = false
        panelTransition = 0f
        mode = MODE_PANEL
        invalidate()
    }

    fun showCreaturePanel(
        title: String,
        body: String,
        portrait: Bitmap,
        healthRatio: Float,
        subtitle: String = "",
        creature: Creature? = null
    ) {
        rememberPanelForNavigation()
        panelTitle = title
        panelBody = body
        panelSubtitle = subtitle
        panelPortrait = portrait
        panelHealth = healthRatio.coerceIn(0f, 1f)
        panelCreature = creature
        panelCreatureTab = 0
        panelCreaturePartnerId = -1
        panelCreatureChildrenCount = 0
        val currentWorld = world?.let { interactionWorld(it) }
        if (creature != null && currentWorld != null) {
            val children = currentWorld.creatures.filter { child ->
                val record = MetaSystems.person(currentWorld, child.id)
                record != null && (record.motherId == creature.id || record.fatherId == creature.id)
            }
            panelCreatureChildrenCount = children.size
            val partnerId = MetaSystems.partner(currentWorld, creature.id)?.creatureId
                ?: children.asSequence().mapNotNull { child ->
                    val record = MetaSystems.person(currentWorld, child.id) ?: return@mapNotNull null
                    when (creature.id) {
                        record.motherId -> record.fatherId.takeIf { it >= 0 }
                        record.fatherId -> record.motherId.takeIf { it >= 0 }
                        else -> null
                    }
                }.firstOrNull()
            panelCreaturePartnerId = partnerId ?: -1
        }
        panelMenu = false
        panelMenuEntries = emptyList()
        panelScroll = 0f
        panelOpen = true
        panelClosing = false
        panelTransition = 0f
        mode = MODE_PANEL
        invalidate()
    }

    /** Opens the full creature dossier from cross-links such as family and sect records. */
    private fun openCreatureInspection(creatureId: Int) {
        val currentWorld = world ?: return
        val creature = currentWorld.creatures.firstOrNull { it.alive && it.id == creatureId } ?: return
        val portrait = sprites.creature(creature.sp, 0, creature.faceRight, creature.id)
        showCreaturePanel(
            creature.name.ifBlank { creature.sp.name },
            Report.creature(currentWorld, creature),
            portrait,
            (creature.hp / creature.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f),
            "${creature.sp.name}  •  ${if (creature.isAdult) "Adult" else "Young"}",
            creature
        )
    }

    /** Opens a navigable settlement dossier using the same paused in-world panel as creature inspection. */
    private fun openVillageInspection(villageId: Int) {
        val w = world ?: return
        val village = w.villageById(villageId) ?: return
        val kingdom = w.kingdomById(village.kingdomId)
        val tier = com.luokai.luoworldbox.core.civ.SettlementSystems.tier(village.era, village.buildings.size)
        val cap = com.luokai.luoworldbox.core.civ.SettlementSystems.villagePopulationLimit(village.capacity, tier.populationLimit)
        val knownTech = Content.TECHS.filter { village.knows(it.id) }
        val residents = w.creatures.filter { it.alive && it.villageId == village.id }
        val entries = ArrayList<CanvasMenuEntry>()
        entries += CanvasMenuEntry("Settlement overview", "${village.pop} / $cap residents · ${tier.name}",
            "Food ${village.food.toInt()} · Wood ${village.wood} · Stone ${village.stone} · Ore ${village.ore} · Metal ${village.metal} · Gold ${village.gold}") {
            showPanel(village.name, buildString {
                appendLine("SETTLEMENT PROFILE")
                appendLine("Type: ${tier.name}")
                appendLine("Species: ${Sp.all.getOrNull(village.speciesId)?.name ?: "Unknown"}")
                appendLine("Population: ${village.pop} / $cap")
                appendLine("Housing: ${village.houses.size} homes")
                appendLine("Buildings: ${village.buildings.size}")
                appendLine("Fields: ${village.fields.size}")
                appendLine("Era: ${Content.ERAS.getOrNull(village.era)?.name ?: "Unknown"}")
                appendLine("Research: ${knownTech.size} / ${Content.TECHS.size} technologies")
                appendLine("Research progress: ${(village.research * 100f).toInt()}%")
                appendLine("Current research: ${Content.TECHS.getOrNull(village.curTech)?.name ?: "None"}")
                appendLine()
                appendLine("RESOURCES")
                appendLine("Food ${village.food.toInt()} · Wood ${village.wood} · Ore ${village.ore}")
                appendLine("Stone ${village.stone} · Metal ${village.metal} · Gold ${village.gold}")
                appendLine("Faith ${village.faith.toInt()}")
                appendLine()
                appendLine("CIVIC CHARACTER")
                appendLine("Military ${(village.warlike * 100).toInt()}% · Scholarship ${(village.scholarly * 100).toInt()}%")
                appendLine("Spirituality ${(village.spiritual * 100).toInt()}% · Trade ${(village.mercantile * 100).toInt()}%")
                appendLine("Kingdom: ${kingdom?.name ?: "Independent"}")
                appendLine("Patron deity: ${GodSystems.PANTHEON.getOrNull(village.patronDeityId)?.name ?: "None"}")
                appendLine("Cultivation sect: ${w.sects.firstOrNull { it.id == village.sectId }?.name ?: "None"}")
                appendLine("Location: ${village.cx.toInt()}, ${village.cy.toInt()}")
            })
        }
        entries += CanvasMenuEntry("Residents", "${residents.size} living creatures", "Open individual creature dossiers") {
            val people = residents.sortedWith(compareByDescending<Creature> { it.isAdult }.thenBy { it.name }).take(80)
            val cards = people.map { person ->
                CanvasMenuEntry(person.name.ifBlank { person.sp.name },
                    "${person.sp.name} · age ${person.age.toInt()} · HP ${person.hp.toInt()}",
                    "${if (person.isAdult) "Adult" else "Young"} · ${if (person.male) "Male" else "Female"} · ${Job.NAMES[person.job.coerceIn(0, Job.NAMES.size - 1)]}") {
                    val portrait = sprites.creature(person.sp, 0, person.faceRight, person.id)
                    showCreaturePanel(person.name.ifBlank { person.sp.name }, Report.creature(w, person),
                        portrait, (person.hp / person.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f),
                        "${person.sp.name}  •  ${if (person.isAdult) "Adult" else "Young"}", person)
                }
            }
            showCanvasMenu("${village.name} · Residents", "${people.size} of ${residents.size} residents shown", cards)
        }
        entries += CanvasMenuEntry("Buildings", "${village.buildings.size} structures", "Inspect each structure, level, footprint and technology") {
            val cards = village.buildings.take(100).mapIndexed { index, building ->
                val type = Content.BUILDINGS.getOrNull(building.type)
                CanvasMenuEntry(type?.name ?: "Unknown structure", "Level ${building.level} · ${type?.cat ?: "Structure"}",
                    "Position ${building.x}, ${building.y} · Footprint ${type?.w ?: 1} × ${type?.h ?: 1}") {
                    val style = STYLE_OF_SPECIES[Sp.all.getOrNull(village.speciesId)?.key] ?: 0
                    val roof = kingdom?.color ?: 0xFFCC4444.toInt()
                    val portrait = sprites.building(building.type, style, roof, buildingVariant(building.type, building.x, building.y))
                    showBuildingPanel(type?.name ?: "Building", buildString {
                        appendLine("BUILDING PROFILE")
                        appendLine("Category: ${type?.cat ?: "Unknown"}")
                        appendLine("Level: ${building.level}")
                        appendLine("Footprint: ${type?.w ?: 1} × ${type?.h ?: 1} tiles")
                        appendLine("Technology: ${type?.tech ?: "Unknown"}")
                        appendLine("Construction cost: ${type?.cost ?: 0}")
                        appendLine("Housing capacity: ${type?.cap ?: 0}")
                        appendLine("Location: ${building.x}, ${building.y}")
                        appendLine()
                        appendLine("SETTLEMENT")
                        appendLine("${village.name} · ${kingdom?.name ?: "Independent"}")
                    }, portrait, "${village.name}  •  ${type?.cat ?: "Structure"}")
                }
            }
            showCanvasMenu("${village.name} · Buildings", "${cards.size} structures listed", cards)
        }
        entries += CanvasMenuEntry("Knowledge & technology", "${knownTech.size} / ${Content.TECHS.size} unlocked",
            "Era ${Content.ERAS.getOrNull(village.era)?.name ?: "Unknown"} · research ${(village.research * 100).toInt()}%") {
            val cards = Content.ERAS.mapIndexed { eraIndex, era ->
                val eraTechs = Content.TECHS.filter { it.era == eraIndex }
                val unlocked = eraTechs.count { village.knows(it.id) }
                CanvasMenuEntry(era.name, "${unlocked} / ${eraTechs.size} technologies",
                    era.blurb) {
                    val eraCards = eraTechs.map { tech ->
                        val isUnlocked = village.knows(tech.id)
                        val prerequisites = tech.prereq.mapNotNull { id -> Content.techById[id] }
                        val missing = prerequisites.filterNot { village.knows(it.id) }
                        CanvasMenuEntry(tech.name,
                            if (isUnlocked) "UNLOCKED · Level ${tech.level}" else "LOCKED · Level ${tech.level}",
                            "Cost ${tech.cost.toInt()} · ${if (missing.isEmpty()) "Prerequisites met" else "${missing.size} prerequisites missing"}") {
                            val unlocks = Content.BUILDINGS.filter { it.tech == tech.id }
                            val dependents = Content.TECHS.filter { tech.id in it.prereq }
                            val detailEntries = ArrayList<CanvasMenuEntry>()
                            detailEntries += CanvasMenuEntry("Technology profile",
                                if (isUnlocked) "Researched in this settlement" else "Not yet researched",
                                "Level ${tech.level} · Research cost ${tech.cost.toInt()}") {
                                showPanel(tech.name, buildString {
                                    appendLine("TECHNOLOGY DOSSIER")
                                    appendLine("Era: ${era.name}")
                                    appendLine("Level: ${tech.level}")
                                    appendLine("Status: ${if (isUnlocked) "Unlocked" else "Locked"}")
                                    appendLine("Research cost: ${tech.cost.toInt()}")
                                    appendLine("Settlement: ${village.name}")
                                    appendLine("Progress: ${if (village.curTech == tech.index) (village.research * 100f).toInt() else 0}%")
                                    appendLine("Prerequisites: ${tech.prereq.joinToString().ifBlank { "None" }}")
                                })
                            }
                            detailEntries += CanvasMenuEntry("Prerequisites",
                                "${prerequisites.size} required · ${missing.size} missing",
                                "Open prerequisite technologies") {
                                val prereqCards = prerequisites.map { prerequisite ->
                                    CanvasMenuEntry(prerequisite.name,
                                        if (village.knows(prerequisite.id)) "UNLOCKED" else "LOCKED",
                                        "Level ${prerequisite.level} · ${Content.ERAS.getOrNull(prerequisite.era)?.name ?: "Unknown"}") {
                                        showPanel(prerequisite.name,
                                            "PREREQUISITE TECHNOLOGY\nStatus: ${if (village.knows(prerequisite.id)) "Unlocked" else "Locked"}\nEra: ${Content.ERAS.getOrNull(prerequisite.era)?.name ?: "Unknown"}\nLevel: ${prerequisite.level}\nCost: ${prerequisite.cost.toInt()}\nPrerequisites: ${prerequisite.prereq.joinToString().ifBlank { "None" }}")
                                    }
                                }
                                showCanvasMenu("${tech.name} · Prerequisites", "${prereqCards.size} prerequisite technologies", prereqCards)
                            }
                            detailEntries += CanvasMenuEntry("Unlocked structures", "${unlocks.size} building types",
                                "Buildings that require this technology") {
                                val buildingCards = unlocks.map { building ->
                                    CanvasMenuEntry(building.name, building.cat,
                                        "Footprint ${building.w} × ${building.h} · Cost ${building.cost}") {
                                        showPanel(building.name,
                                            "UNLOCKED BUILDING\nCategory: ${building.cat}\nRequired technology: ${tech.name}\nFootprint: ${building.w} × ${building.h}\nConstruction cost: ${building.cost}\nHousing capacity: ${building.cap}\nEffects: ${building.fx}")
                                    }
                                }
                                showCanvasMenu("${tech.name} · Structures", "${buildingCards.size} unlocks", buildingCards)
                            }
                            detailEntries += CanvasMenuEntry("Next technologies", "${dependents.size} technologies depend on this",
                                "Explore the research paths this technology enables") {
                                val nextCards = dependents.map { next ->
                                    CanvasMenuEntry(next.name,
                                        if (village.knows(next.id)) "UNLOCKED" else "LOCKED",
                                        "Level ${next.level} · ${Content.ERAS.getOrNull(next.era)?.name ?: "Unknown"}") {
                                        showPanel(next.name,
                                            "FOLLOW-ON TECHNOLOGY\nStatus: ${if (village.knows(next.id)) "Unlocked" else "Locked"}\nEra: ${Content.ERAS.getOrNull(next.era)?.name ?: "Unknown"}\nLevel: ${next.level}\nPrerequisites: ${next.prereq.joinToString()}")
                                    }
                                }
                                showCanvasMenu("${tech.name} · Research paths", "${nextCards.size} follow-on technologies", nextCards)
                            }
                            showCanvasMenu(tech.name, "${era.name} · ${if (isUnlocked) "Researched" else "Awaiting research"}", detailEntries)
                        }
                    }
                    showCanvasMenu("${village.name} · ${era.name}", "${unlocked} / ${eraTechs.size} researched", eraCards)
                }
            }
            showCanvasMenu("${village.name} · Knowledge", "${knownTech.size} technologies unlocked · ${cards.size} eras", cards)
        }
        entries += CanvasMenuEntry("Kingdom & diplomacy", kingdom?.name ?: "Independent",
            if (kingdom == null) "This settlement is not part of a kingdom" else "Inspect kingdom, ruler and relations") {
            if (kingdom != null) openKingdomInspection(kingdom.id) else showPanel(village.name, "INDEPENDENT SETTLEMENT\nThis village has no kingdom allegiance.")
        }
        entries += CanvasMenuEntry("Cultivation & faith",
            w.sects.firstOrNull { it.id == village.sectId }?.name ?: "No cultivation sect",
            "Faith ${village.faith.toInt()} · Patron ${GodSystems.PANTHEON.getOrNull(village.patronDeityId)?.name ?: "None"}") {
            val sect = w.sects.firstOrNull { it.id == village.sectId }
            val members = if (sect == null) emptyList() else w.creatures.filter { it.alive && it.sectId == sect.id }
            val sectEntries = ArrayList<CanvasMenuEntry>()
            sectEntries += CanvasMenuEntry("Spiritual overview", "${village.faith.toInt()} faith",
                "Patron deity: ${GodSystems.PANTHEON.getOrNull(village.patronDeityId)?.name ?: "None"}") {
                showPanel("Spiritual life", "SPIRITUAL LIFE\nFaith: ${village.faith.toInt()}\nPatron deity: ${GodSystems.PANTHEON.getOrNull(village.patronDeityId)?.name ?: "None"}\nSect: ${sect?.name ?: "None"}")
            }
            if (sect != null) {
                sectEntries += CanvasMenuEntry("Sect profile", sect.name,
                    "${sect.members} recorded members · Founded year ${sect.founded}") {
                    showPanel(sect.name, "CULTIVATION SECT\nName: ${sect.name}\nMaster: ${sect.masterName}\nRecorded members: ${sect.members}\nLiving members: ${members.size}\nElement: ${if (sect.element >= 0) Content.ELEMENTS.getOrNull(sect.element) ?: "Unknown" else "Unaligned"}\nFounded: Year ${sect.founded}\nHome settlement: ${village.name}")
                }
                val master = w.creatures.firstOrNull { it.id == sect.masterId && it.alive }
                sectEntries += CanvasMenuEntry("Sect master", master?.let { it.name.ifBlank { it.sp.name } } ?: sect.masterName,
                    if (master == null) "No living master is currently recorded" else "Open the master's creature dossier") {
                    if (master != null) {
                        val portrait = sprites.creature(master.sp, 0, master.faceRight, master.id)
                        showCreaturePanel(master.name.ifBlank { master.sp.name }, Report.creature(w, master), portrait,
                            (master.hp / master.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f), "Sect Master", master)
                    }
                }
                sectEntries += CanvasMenuEntry("Disciples & members", "${members.size} living members",
                    "Browse members and open their cultivation dossiers") {
                    val cards = members.take(100).map { disciple ->
                        CanvasMenuEntry(disciple.name.ifBlank { disciple.sp.name },
                            "Realm ${disciple.realm} · Stage ${disciple.stage}",
                            "Qi ${disciple.qi.toInt()} · ${Content.ELEMENTS.getOrNull(disciple.element) ?: "Unaligned"}") {
                            val portrait = sprites.creature(disciple.sp, 0, disciple.faceRight, disciple.id)
                            showCreaturePanel(disciple.name.ifBlank { disciple.sp.name }, Report.creature(w, disciple), portrait,
                                (disciple.hp / disciple.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f), "Sect Disciple", disciple)
                        }
                    }
                    showCanvasMenu("${sect.name} · Disciples", "${cards.size} members shown", cards)
                }
            } else {
                sectEntries += CanvasMenuEntry("No sect founded", "Cultivation organization unavailable",
                    "This settlement has no assigned sect yet") {
                    showPanel(village.name, "NO CULTIVATION SECT\nA sect has not been founded or assigned to this settlement.")
                }
            }
            showCanvasMenu("Cultivation & faith", "${village.name} · ${members.size} sect members", sectEntries)
        }
        showCanvasMenu(village.name, "${tier.name}  ·  ${village.pop} residents  ·  ${kingdom?.name ?: "Independent"}", entries)
    }

    /** Kingdom dossier with drill-down into settlements, ruler and active diplomacy. */
    private fun openKingdomInspection(kingdomId: Int) {
        val w = world ?: return
        val kingdom = w.kingdomById(kingdomId) ?: return
        val settlements = w.villages.filter { it.kingdomId == kingdom.id }
        val residents = w.creatures.filter { it.alive && it.kingdomId == kingdom.id }
        val ruler = w.creatures.firstOrNull { it.id == kingdom.kingId }
        val wars = w.kingdoms.filter { it.id != kingdom.id && w.atWar(kingdom.id, it.id) }
        val alliance = PoliticsSystems.alliances(w).firstOrNull { it.dissolvedYear < 0 && kingdom.id in it.memberIds }
        val entries = ArrayList<CanvasMenuEntry>()
        entries += CanvasMenuEntry("Kingdom overview", "${kingdom.pop} people · ${settlements.size} settlements",
            "${Sp.all.getOrNull(kingdom.speciesId)?.name ?: "Mixed"} · founded year ${kingdom.founded}") {
            showPanel(kingdom.name, buildString {
                appendLine("KINGDOM PROFILE")
                appendLine("Species: ${Sp.all.getOrNull(kingdom.speciesId)?.name ?: "Unknown"}")
                appendLine("Founded: Year ${kingdom.founded}")
                appendLine("Population: ${kingdom.pop}")
                appendLine("Settlements: ${settlements.size}")
                appendLine("Living residents: ${residents.size}")
                appendLine("Ruler: ${ruler?.let { it.name.ifBlank { it.sp.name } } ?: kingdom.kingName}")
                appendLine("Capital: ${settlements.firstOrNull { it.id == kingdom.capitalId }?.name ?: "Not assigned"}")
                appendLine("Active wars: ${wars.size}")
                appendLine("Alliance: ${alliance?.name ?: "None"}")
            })
        }
        entries += CanvasMenuEntry("Ruler", ruler?.let { it.name.ifBlank { it.sp.name } } ?: kingdom.kingName,
            if (ruler == null) "No living ruler found" else "Open the ruler's full creature dossier") {
            if (ruler != null) {
                val portrait = sprites.creature(ruler.sp, 0, ruler.faceRight, ruler.id)
                showCreaturePanel(ruler.name.ifBlank { ruler.sp.name }, Report.creature(w, ruler), portrait,
                    (ruler.hp / ruler.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f), "${ruler.sp.name}  •  Ruler", ruler)
            } else showPanel(kingdom.name, "RULER\n${kingdom.kingName}\nNo living ruler is currently recorded.")
        }
        entries += CanvasMenuEntry("Settlements", "${settlements.size} villages and cities", "Open each settlement's full dossier") {
            val cards = settlements.map { settlement ->
                val tier = com.luokai.luoworldbox.core.civ.SettlementSystems.tier(settlement.era, settlement.buildings.size)
                CanvasMenuEntry(settlement.name, "${settlement.pop} people · ${tier.name}",
                    "${settlement.buildings.size} buildings · ${settlement.houses.size} homes") {
                    openVillageInspection(settlement.id)
                }
            }
            showCanvasMenu("${kingdom.name} · Settlements", "${cards.size} settlements", cards)
        }
        entries += CanvasMenuEntry("Population", "${residents.size} living creatures", "Browse residents and open their creature dossiers") {
            val cards = residents.take(100).map { person ->
                CanvasMenuEntry(person.name.ifBlank { person.sp.name }, "${person.sp.name} · age ${person.age.toInt()}",
                    "HP ${person.hp.toInt()} · ${if (person.male) "Male" else "Female"}") {
                    val portrait = sprites.creature(person.sp, 0, person.faceRight, person.id)
                    showCreaturePanel(person.name.ifBlank { person.sp.name }, Report.creature(w, person), portrait,
                        (person.hp / person.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f), person.sp.name, person)
                }
            }
            showCanvasMenu("${kingdom.name} · Population", "${cards.size} residents shown", cards)
        }
        entries += CanvasMenuEntry("Diplomacy & wars", "${wars.size} active enemies",
            "Alliance: ${alliance?.name ?: "None"}") {
            val cards = ArrayList<CanvasMenuEntry>()
            val allianceRecords = PoliticsSystems.alliances(w).filter { kingdom.id in it.memberIds }
            allianceRecords.forEach { pact ->
                cards += CanvasMenuEntry(pact.name, if (pact.dissolvedYear < 0) "ACTIVE ALLIANCE" else "DISSOLVED · YEAR ${pact.dissolvedYear}",
                    "${pact.memberIds.size} members · renown ${pact.renown}") {
                    val members = pact.memberIds.mapNotNull { w.kingdomById(it) }
                    showPanel(pact.name, buildString {
                        appendLine("ALLIANCE DOSSIER")
                        appendLine("Founded: Year ${pact.foundedYear}")
                        appendLine("Status: ${if (pact.dissolvedYear < 0) "Active" else "Dissolved"}")
                        appendLine("Dissolved: ${if (pact.dissolvedYear >= 0) "Year ${pact.dissolvedYear}" else "—"}")
                        appendLine("Renown: ${pact.renown}")
                        appendLine("Wars won: ${pact.warsWon}")
                        appendLine("Members (${members.size})")
                        members.forEach { appendLine("• ${it.name} · population ${it.pop}") }
                    })
                }
            }
            val warHistory = PoliticsSystems.wars(w).filter { it.kingdomAId == kingdom.id || it.kingdomBId == kingdom.id }
            warHistory.forEach { war ->
                val isA = war.kingdomAId == kingdom.id
                val opponentId = if (isA) war.kingdomBId else war.kingdomAId
                val opponent = w.kingdomById(opponentId)
                cards += CanvasMenuEntry("${opponent?.name ?: if (isA) war.kingdomBName else war.kingdomAName}",
                    if (war.endedYear < 0) "ONGOING WAR" else "${war.result.uppercase()} · YEAR ${war.endedYear}",
                    "Started year ${war.startedYear} · losses ${if (isA) war.populationLossA else war.populationLossB}") {
                    showPanel("War · ${opponent?.name ?: "Unknown"}", buildString {
                        appendLine("WAR RECORD")
                        appendLine("Opponent: ${opponent?.name ?: "Unknown kingdom"}")
                        appendLine("Started: Year ${war.startedYear}")
                        appendLine("Ended: ${if (war.endedYear >= 0) "Year ${war.endedYear}" else "Ongoing"}")
                        appendLine("Status: ${war.result}")
                        appendLine("Starting population: ${if (isA) war.startingPopulationA else war.startingPopulationB}")
                        appendLine("Opponent starting population: ${if (isA) war.startingPopulationB else war.startingPopulationA}")
                        appendLine("Population losses: ${if (isA) war.populationLossA else war.populationLossB}")
                        appendLine("Opponent losses: ${if (isA) war.populationLossB else war.populationLossA}")
                        appendLine("Winner: ${w.kingdomById(war.winnerId)?.name ?: if (war.winnerId < 0) "Undecided" else "Unknown"}")
                    })
                }
            }
            w.kingdoms.filter { it.id != kingdom.id && !w.atWar(kingdom.id, it.id) }.forEach { other ->
                val relation = PoliticsSystems.relation(w, kingdom.id, other.id)
                val opinion = relation?.opinion ?: 0f
                val trust = relation?.trust ?: 55f
                val grievance = relation?.grievance ?: 0f
                val status = when {
                    PoliticsSystems.areAllied(w, kingdom.id, other.id) -> "ALLIED"
                    opinion >= 55f -> "FRIENDLY"
                    opinion <= -35f -> "HOSTILE"
                    else -> "NEUTRAL"
                }
                cards += CanvasMenuEntry(other.name, "$status · opinion ${opinion.toInt()}",
                    "Trust ${trust.toInt()} · grievance ${grievance.toInt()}") {
                    showPanel(other.name, buildString {
                        appendLine("FOREIGN KINGDOM DOSSIER")
                        appendLine("Population: ${other.pop}")
                        appendLine("Founded: Year ${other.founded}")
                        appendLine("Ruler: ${w.creatures.firstOrNull { it.id == other.kingId }?.let { it.name.ifBlank { it.sp.name } } ?: other.kingName}")
                        appendLine("Diplomatic status: $status")
                        appendLine("Opinion: ${opinion.toInt()}")
                        appendLine("Trust: ${trust.toInt()}")
                        appendLine("Grievance: ${grievance.toInt()}")
                        appendLine("Peaceful years: ${relation?.peaceYears ?: 0}")
                        appendLine("Alliance: ${if (PoliticsSystems.areAllied(w, kingdom.id, other.id)) "Yes" else "No"}")
                    })
                }
            }
            val armies = PoliticsSystems.armies(w).filter { it.kingdomId == kingdom.id }
            armies.forEach { army ->
                cards += CanvasMenuEntry(army.name, if (army.active) "ACTIVE ARMY" else "DISBANDED · YEAR ${army.disbandedYear}",
                    "${army.soldierIds.size} soldiers · ${army.warsParticipated} wars") {
                    val captain = w.creatures.firstOrNull { it.id == army.captainId }
                    val target = w.kingdomById(army.targetKingdomId)
                    showPanel(army.name, buildString {
                        appendLine("ARMY DOSSIER")
                        appendLine("Status: ${if (army.active) "Active" else "Disbanded"}")
                        appendLine("Formed: Year ${army.formedYear}")
                        appendLine("Disbanded: ${if (army.disbandedYear >= 0) "Year ${army.disbandedYear}" else "—"}")
                        appendLine("Soldiers recorded: ${army.soldierIds.size}")
                        appendLine("Captain: ${captain?.let { it.name.ifBlank { it.sp.name } } ?: "Unknown"}")
                        appendLine("Target: ${target?.name ?: "None"}")
                        appendLine("Wars participated: ${army.warsParticipated}")
                    })
                }
            }
            showCanvasMenu("${kingdom.name} · Diplomacy", "${warHistory.count { it.endedYear < 0 }} active wars · ${allianceRecords.count { it.dissolvedYear < 0 }} alliances · ${armies.size} armies", cards)
        }
        showCanvasMenu(kingdom.name, "${settlements.size} settlements  ·  ${kingdom.pop} population", entries)
    }

    /** Full divine dossier with links to mortal avatars, divine lineage and worshippers. */
    private fun openDivineInspection(divineId: Int) {
        val w = world ?: return
        val god = GodSystems.beings(w).firstOrNull { it.id == divineId } ?: return
        val archetype = GodSystems.PANTHEON.firstOrNull { it.id == god.archetypeId }
        val avatar = w.creatures.firstOrNull { it.id == god.linkedCreatureId }
        val parent = GodSystems.beings(w).firstOrNull { it.id == god.parentGodId }
        val children = GodSystems.beings(w).filter { it.parentGodId == god.id }
        val worshippers = w.creatures.filter { it.alive && it.divinePatronId == god.id }
        val entries = ArrayList<CanvasMenuEntry>()
        entries += CanvasMenuEntry("Divine profile", "${god.tier} · Rank ${god.divineRank}",
            archetype?.domain ?: god.domain) {
            showPanel(god.name, buildString {
                appendLine("DIVINE ENTITY DOSSIER")
                appendLine("Tier: ${god.tier}")
                appendLine("Divine rank: ${god.divineRank}")
                appendLine("Domain: ${god.domain}")
                appendLine("Archetype: ${archetype?.name ?: god.archetypeId}")
                appendLine("Signature power: ${archetype?.signaturePower ?: "Unknown"}")
                appendLine("Temperament: ${god.temperament}")
                appendLine("Status: ${if (god.alive) "Alive" else "Fallen"}")
                appendLine("Age: ${god.age.toInt()}")
                appendLine("Health: ${god.hp.toInt()}")
                appendLine("Energy: ${god.energy.toInt()}")
                appendLine("Influence: ${god.influence.toInt()}")
                appendLine("Worship: ${god.worship.toInt()}")
                appendLine("Followers: ${god.followers}")
                appendLine("Cooldown: ${god.cooldown.toInt()}")
                appendLine("Duel cooldown: ${god.duelCooldown.toInt()}")
                appendLine("Location: ${god.x.toInt()}, ${god.y.toInt()}")
            })
        }
        entries += CanvasMenuEntry("Mortal avatar", avatar?.let { it.name.ifBlank { it.sp.name } } ?: "No linked avatar",
            if (avatar == null) "This divine being has no linked mortal creature" else "Open avatar's creature dossier") {
            if (avatar != null) {
                val portrait = sprites.creature(avatar.sp, 0, avatar.faceRight, avatar.id)
                showCreaturePanel(avatar.name.ifBlank { avatar.sp.name }, Report.creature(w, avatar), portrait,
                    (avatar.hp / avatar.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f), "${avatar.sp.name}  •  Divine Avatar", avatar)
            }
        }
        entries += CanvasMenuEntry("Divine lineage", parent?.name ?: "Primordial / unknown",
            "${children.size} recorded divine descendants") {
            val cards = ArrayList<CanvasMenuEntry>()
            if (parent != null) cards += CanvasMenuEntry(parent.name, "PARENT DEITY", parent.domain) {
                openDivineInspection(parent.id)
            }
            children.forEach { child ->
                cards += CanvasMenuEntry(child.name, "${child.tier} · Rank ${child.divineRank}", child.domain) {
                    openDivineInspection(child.id)
                }
            }
            if (cards.isEmpty()) cards += CanvasMenuEntry("No recorded lineage", "No parent or descendants", "Lineage records are currently empty") {
                showPanel(god.name, "DIVINE LINEAGE\nNo parent or descendants are recorded.")
            }
            showCanvasMenu("${god.name} · Divine lineage", "${children.size} descendants", cards)
        }
        entries += CanvasMenuEntry("Worshippers", "${worshippers.size} living followers",
            "Open each worshipper's full creature dossier") {
            val cards = worshippers.take(100).map { person ->
                CanvasMenuEntry(person.name.ifBlank { person.sp.name }, "${person.sp.name} · age ${person.age.toInt()}",
                    "Patron deity: ${god.name} · HP ${person.hp.toInt()} · ${if (person.alive) "Alive" else "Fallen"}") {
                    val portrait = sprites.creature(person.sp, 0, person.faceRight, person.id)
                    showCreaturePanel(person.name.ifBlank { person.sp.name }, Report.creature(w, person), portrait,
                        (person.hp / person.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f), person.sp.name, person)
                }
            }
            showCanvasMenu("${god.name} · Worshippers", "${cards.size} worshippers shown", cards)
        }
        entries += CanvasMenuEntry("Divine domain", archetype?.domain ?: god.domain,
            "Signature power: ${archetype?.signaturePower ?: "Unknown"}") {
            showPanel(god.name + " · Domain", "DIVINE DOMAIN\n${god.domain}\n\nSIGNATURE POWER\n${archetype?.signaturePower ?: "Unknown"}\n\nTEMPERAMENT\n${archetype?.temperament ?: god.temperament}\n\nDivine rank: ${god.divineRank}")
        }
        showCanvasMenu(god.name, "${god.tier}  ·  Rank ${god.divineRank}  ·  ${god.followers} followers", entries)
    }

    fun showBuildingPanel(title: String, body: String, portrait: Bitmap, subtitle: String) {
        rememberPanelForNavigation()
        panelTitle = title
        panelBody = body
        panelSubtitle = subtitle
        panelPortrait = portrait
        panelHealth = -1f
        panelCreature = null
        panelCreatureTab = 0
        panelMenu = false
        panelMenuEntries = emptyList()
        panelScroll = 0f
        panelOpen = true
        panelClosing = false
        panelTransition = 0f
        mode = MODE_PANEL
        invalidate()
    }

    fun showCanvasMenu(title: String, subtitle: String, entries: List<CanvasMenuEntry>) {
        rememberPanelForNavigation()
        panelTitle = title
        panelBody = ""
        panelSubtitle = subtitle
        panelPortrait = null
        panelHealth = -1f
        panelCreature = null
        panelCreatureTab = 0
        panelMenu = true
        panelMenuEntries = entries
        panelScroll = 0f
        panelOpen = true
        panelClosing = false
        panelTransition = 0f
        mode = MODE_PANEL
        invalidate()
    }

    private fun dismissPanelForAction() {
        // Replace the current menu with its chosen destination without consuming
        // the parent's history entry. Back can still return to that parent.
        panelOpen = false
        panelClosing = false
        panelMenu = false
        panelMenuEntries = emptyList()
        panelPortrait = null
        panelHealth = -1f
        panelCreature = null
        panelCreatureTab = 0
        panelScroll = 0f
        mode = MODE_NONE
        invalidate()
    }

    fun closePanelIfOpen(): Boolean {
        if (panelClosing) return true
        val wasOpen = panelOpen
        val previous = panelHistory.pop()
        if (previous != null) {
            panelTitle = previous.title
            panelBody = previous.body
            panelSubtitle = previous.subtitle
            panelPortrait = previous.portrait
            panelHealth = previous.health
            panelCreature = previous.creature
            panelCreatureTab = previous.creatureTab
            panelCreaturePartnerId = previous.partnerId
            panelCreatureChildrenCount = previous.childrenCount
            panelMenu = previous.menu
            panelMenuEntries = previous.entries
            panelScroll = previous.scroll
            panelOpen = true
            panelClosing = false
            panelTransition = 0f
            mode = MODE_PANEL
            invalidate()
            return true
        }
        if (!wasOpen) return false
        panelOpen = false
        panelClosing = true
        mode = MODE_NONE
        invalidate()
        return true
    }

    // ------------------------------------------------------------------ game loop
    override fun run() {
        var last = System.nanoTime()
        var acc = 0f
        var autosave = 0f
        while (running) {
            val now = System.nanoTime()
            val dt = min(0.1f, (now - last) / 1e9f)
            frameDt = dt
            last = now
            while (true) { (cmds.poll() ?: break).run() }
            if (panelOpen && !panelClosing && panelTransition < 1f) {
                panelTransition = (panelTransition + dt * 8.5f).coerceAtMost(1f)
            }
            if (panelClosing) {
                panelTransition = (panelTransition - dt * 8.5f).coerceAtLeast(0f)
                if (panelTransition <= 0f) {
                    panelClosing = false
                    panelTitle = ""
                    panelBody = ""
                    panelSubtitle = ""
                    panelPortrait = null
                    panelHealth = -1f
                    panelCreature = null
                    panelCreatureTab = 0
                    panelMenu = false
                    panelMenuEntries = emptyList()
                    panelScroll = 0f
                }
            }
            var ti = 0
            while (ti < toasts.size) {
                toastLife[ti] = toastLife[ti] - dt
                if (toastLife[ti] <= 0f) { toasts.removeAt(ti); toastLife.removeAt(ti) } else ti++
            }
            val w = world
            if (w != null && !loading) {
                handleHeld(w, now / 1_000_000L)
                if (!paused && !appPaused && !panelOpen && !panelClosing) {
                    acc += dt * speeds[speedIdx]
                    var n = 0
                    // At the new ×8 setting (32× the former base), the 100 ms frame-delta
                    // clamp can require up to 13 fixed steps. Allow 16 so the cap
                    // does not silently discard simulation time at the fastest setting.
                    while (acc >= STEP && n < 16) {
                        try {
                            w.step(STEP)
                            IslandWorldSystems.step(w, STEP, activeIslandWorldId)
                            DimensionalSystems.stepLifeForms(w, STEP)
                        } catch (e: OutOfMemoryError) {
                            pauseForMemoryFailure(
                                "Simulation paused",
                                "The simulation ran out of memory. Your current world was preserved; save or restart before continuing."
                            )
                            acc = 0f
                            break
                        } catch (e: Exception) {
                            lastError = e.toString()
                            paused = true
                            acc = 0f
                            ui.post {
                                host.showInfo(
                                    "Simulation paused",
                                    "An internal simulation error occurred. The world has been paused to prevent repeated damage. Save it before continuing."
                                )
                            }
                            break
                        }
                        acc -= STEP
                        n++
                    }
                    if (n == 16) acc = 0f
                    for (snd in w.drainSounds()) sfx?.play(snd)
                    for (t in w.drainToasts()) {
                        toasts.add(t); toastLife.add(6f)
                        if (toasts.size > 5) { toasts.removeAt(0); toastLife.removeAt(0) }
                    }
                    autosave += dt
                    if (autosave > 180f) {
                        autosave = 0f
                        try {
                            SaveStore.save(context.filesDir, SaveStore.AUTO, w)
                        } catch (e: OutOfMemoryError) {
                            pauseForMemoryFailure(
                                "Autosave paused",
                                "There was not enough memory to complete autosave. Your current world remains in memory."
                            )
                        } catch (e: Exception) {
                        }
                    }
                }
            }
            var canvas: Canvas? = null
            try {
                canvas = if (Build.VERSION.SDK_INT >= 26) holder.lockHardwareCanvas() else holder.lockCanvas()
                if (canvas != null) renderFrame(canvas)
            } catch (e: OutOfMemoryError) {
                // Never discard the live world after a renderer allocation failure.
                // Pause safely and leave the in-memory world available for onPause saving.
                pauseForMemoryFailure(
                    "Rendering paused",
                    "Rendering ran out of memory. Your current world remains in memory and has not been replaced."
                )
            } catch (e: Exception) {
                // Ignore teardown exceptions, but do not silently retry a real renderer
                // failure every frame while the Activity and surface are still active.
                if (running) {
                    lastError = e.toString()
                    loading = true
                    paused = true
                    loadingText = "Rendering paused after an internal error. Your world is still preserved."
                    ui.post {
                        host.showInfo(
                            "Rendering paused",
                            "An internal rendering error occurred. The world has been paused to prevent repeated failures."
                        )
                    }
                }
            } finally {
                if (canvas != null) try { holder.unlockCanvasAndPost(canvas) } catch (e: Exception) { }
            }
            val spent = (System.nanoTime() - now) / 1_000_000L
            if (spent < 16) try { Thread.sleep(16 - spent) } catch (e: InterruptedException) { }
        }
    }

    private fun apply(w: World, p: Power, x: Float, y: Float) {
        val r = if (p.brush) brushSizes[brushIdx] else 1
        if (p.id in undoableTerrainPowers) {
            captureTerrainArea(w, x, y, r)
        } else {
            // A later non-undoable world action invalidates earlier terrain snapshots.
            // This prevents undo from overwriting newer destruction, terrain changes or fire.
            terrainUndo.clear()
            terrainRedo.clear()
            undoCount = 0
            redoCount = 0
        }
        if (p.id.startsWith("spawn:")) {
            repeat(max(1, r)) { w.applyPower(p.id, x, y, r) }
        } else {
            w.applyPower(p.id, x, y, r)
            fx.onPower(p.id, x, y, r)
        }
    }

    private fun handleHeld(w: World, nowMs: Long) {
        val p = selected
        if (mode != MODE_PAINT || p == null) return
        val targetWorld = interactionWorld(w)
        val worldPoint = terrainPointAtScreen(paintX, paintY, targetWorld) ?: run {
            firstPaint = true
            return
        }
        val wx = worldPoint.x
        val wy = worldPoint.y
        if (firstPaint) {
            firstPaint = false
            apply(targetWorld, p, wx, wy)
            lastApply = nowMs; lastWx = wx; lastWy = wy
        } else if (p.repeatMs > 0 && nowMs - lastApply >= p.repeatMs) {
            if (p.brush) {
                val r = brushSizes[brushIdx]
                val dist = hypot(wx - lastWx, wy - lastWy)
                val stepLen = max(1f, r * 0.8f)
                // Bound work for long drags at whole-world zoom; the endpoint is
                // still applied below, so the stroke remains connected visually.
                val n = (dist / stepLen).toInt().coerceIn(0, 128)
                for (k in 1..n) {
                    val t = k / (n + 1f)
                    apply(targetWorld, p, lastWx + (wx - lastWx) * t, lastWy + (wy - lastWy) * t)
                }
            }
            apply(targetWorld, p, wx, wy)
            lastApply = nowMs; lastWx = wx; lastWy = wy
        }
    }

    // ------------------------------------------------------------------ HUD geometry
    private val btn get() = 50f * dp
    private val gap get() = 5f * dp
    private val pad get() = 8f * dp
    private val tabH get() = 42f * dp
    private val barH get() = tabH + pad + btn * 2 + gap + pad
    private val barTop get() = height - barH
    private val powerX0 get() = pad + btn * 2 + gap * 3

    private fun tabPowers(): List<Power> = Powers.forTab(tab)

    private fun maxScroll(): Float {
        val cols = (tabPowers().size + 1) / 2
        return max(0f, cols * (btn + gap) - (width - pad - powerX0))
    }

    private fun menuRect(r: RectF) { r.set(width - pad - 46 * dp, 28 * dp, width - pad, 28 * dp + 46 * dp) }
    private fun brushRect(r: RectF) { r.set(pad, 28 * dp, pad + 46 * dp, 28 * dp + 46 * dp) }

    // ------------------------------------------------------------------ shared world/screen coordinates
    /** All world-targeting input uses the same projection contract as rendering. */
    private fun interactionWorld(parent: World): World =
        if (activeIslandWorldId >= 0) IslandWorldSystems.worldFor(parent, activeIslandWorldId) ?: parent else parent

    private fun islandWorldPlacements(parent: World): List<SpatialIslandWorldPlacement> {
        val worlds = IslandWorldSystems.allWorlds(parent)
        return SpatialIslandWorldLayout.placements(
            parent.w, worlds.map { (id, islandWorld) -> Triple(id, islandWorld.w, islandWorld.h) }
        )
    }

    private fun activeIslandPlacement(parent: World): SpatialIslandWorldPlacement? =
        islandWorldPlacements(parent).firstOrNull { it.islandId == activeIslandWorldId }

    private fun worldAtScreen(screenX: Float, screenY: Float) =
        if (spatialViewEnabled) {
            val parent = world
            val placement = parent?.let { activeIslandPlacement(it) }
            val camera = if (placement != null) SpatialIslandWorldLayout.localCamera(spatialCamera, placement) else spatialCamera
            camera.unprojectGround(
                screenX, screenY, width.toFloat().coerceAtLeast(1f), height.toFloat().coerceAtLeast(1f)
            )
        } else {
            WorldViewTransform.legacy(camX, camY, zoom, width.toFloat().coerceAtLeast(1f), height.toFloat().coerceAtLeast(1f))
                .unprojectGround(screenX, screenY)
        }

    /** Resolve a screen touch against the currently active world box only. */
    private fun terrainPointAtScreen(screenX: Float, screenY: Float, target: World): Camera3DGroundPoint? {
        if (!spatialViewEnabled) return worldAtScreen(screenX, screenY)
        val parent = world
        val placement = parent?.let { activeIslandPlacement(it) }
        val camera = if (placement != null && target !== parent)
            SpatialIslandWorldLayout.localCamera(spatialCamera, placement) else spatialCamera
        val hit = SpatialTerrainPicker.pick(
            camera, target.w, target.h, target.seed,
            width.toFloat().coerceAtLeast(1f), height.toFloat().coerceAtLeast(1f),
            screenX, screenY
        ) { x, y -> target.tileAt(x, y) } ?: return null
        return Camera3DGroundPoint(hit.worldX, hit.worldY)
    }

    /** Switches into a nearby island box, or back to the main box when it is tapped. */
    private fun selectSpatialWorldAtScreen(screenX: Float, screenY: Float): Boolean {
        val parent = world ?: return false
        if (!spatialViewEnabled) return false
        if (activeIslandWorldId >= 0) {
            val mainHit = SpatialTerrainPicker.pick(
                spatialCamera, parent.w, parent.h, parent.seed,
                width.toFloat().coerceAtLeast(1f), height.toFloat().coerceAtLeast(1f),
                screenX, screenY
            ) { x, y -> parent.tileAt(x, y) }
            if (mainHit != null) {
                activeIslandWorldId = -1
                selectedSkyIslandId = -1
                spatialCamera = spatialCamera.copy(centerX = parent.w * 0.5f, centerY = parent.h * 0.5f)
                queueToast("Returned to Main World")
                return true
            }
        }
        val islandWorlds = IslandWorldSystems.allWorlds(parent).toMap()
        for (placement in islandWorldPlacements(parent).asReversed()) {
            val islandWorld = islandWorlds[placement.islandId] ?: continue
            val localCamera = SpatialIslandWorldLayout.localCamera(spatialCamera, placement)
            val hit = SpatialTerrainPicker.pick(
                localCamera, islandWorld.w, islandWorld.h, islandWorld.seed,
                width.toFloat().coerceAtLeast(1f), height.toFloat().coerceAtLeast(1f),
                screenX, screenY
            ) { x, y -> islandWorld.tileAt(x, y) } ?: continue
            // A tap on the already active box is a normal world interaction, not a re-entry.
            if (activeIslandWorldId == placement.islandId) return false
            activeIslandWorldId = placement.islandId
            selectedSkyIslandId = placement.islandId
            val center = SpatialIslandWorldLayout.globalCenter(placement)
            spatialCamera = spatialCamera.copy(
                centerX = center.first, centerY = center.second,
                zoom = spatialCamera.zoom.coerceAtLeast(2.2f).coerceAtMost(48f)
            )
            camX = spatialCamera.centerX
            camY = spatialCamera.centerY
            zoom = spatialCamera.zoom
            queueToast("Entered Island World #${placement.islandId} · tap Main World to return", 5f)
            return true
        }
        return false
    }

    private fun spatialToggleRect(out: RectF) {
        val buttonWidth = 42f * dp
        out.set(width * 0.5f - buttonWidth - 3f * dp, 28f * dp,
            width * 0.5f - 3f * dp, 28f * dp + 46f * dp)
    }

    private fun cameraTopDownRect(out: RectF) {
        val left = width * 0.5f + 3f * dp
        out.set(left, 28f * dp, left + 42f * dp, 28f * dp + 46f * dp)
    }

    private fun cameraFitRect(out: RectF) {
        val left = width * 0.5f + 51f * dp
        out.set(left, 28f * dp, left + 42f * dp, 28f * dp + 46f * dp)
    }

    private fun toggleSpatialView() {
        if (spatialViewEnabled && bitmap == null) {
            queueToast("Top-down renderer is unavailable in low-memory mode", 4f)
            return
        }
        val message = if (spatialViewEnabled) {
            val currentWorld = world
            if (currentWorld != null && (activeIslandWorldId >= 0 ||
                    spatialCamera.centerX > currentWorld.w || spatialCamera.centerY > currentWorld.h)) {
                camX = currentWorld.w * 0.5f
                camY = currentWorld.h * 0.5f
                zoom = min(width / currentWorld.w.toFloat(), (height - barH) / currentWorld.h.toFloat()) * 0.95f
                activeIslandWorldId = -1
                selectedSkyIslandId = -1
            } else {
                camX = spatialCamera.centerX
                camY = spatialCamera.centerY
                zoom = spatialCamera.zoom
            }
            spatialViewEnabled = false
            // The spatial renderer owns terrain dirtiness while active. Repaint the
            // cached flat-map bitmap once when returning to the classic renderer.
            postGame { it.markAllDirty() }
            "Top-down world view"
        } else {
            val currentWorld = world
            if (currentWorld != null) {
                val bounds = SpatialIslandWorldLayout.bounds(currentWorld.w, currentWorld.h, islandWorldPlacements(currentWorld))
                val fitZoom = SpatialCameraFit.zoomToFit(
                    bounds.width, bounds.height, 0f, 58f,
                    width.toFloat().coerceAtLeast(1f), (height - barH).toFloat().coerceAtLeast(1f)
                )
                spatialCamera = Camera3DState(bounds.width * 0.5f, bounds.height * 0.5f,
                    yawDegrees = 0f, pitchDegrees = 58f, zoom = fitZoom)
            } else {
                spatialCamera = Camera3DState(
                    camX, camY, yawDegrees = 0f, pitchDegrees = 58f,
                    zoom = zoom.coerceIn(Camera3DState.MIN_ZOOM, Camera3DState.MAX_ZOOM)
                )
            }
            spatialViewEnabled = true
            "Spatial view • drag to orbit"
        }
        queueToast(message)
    }

    private fun clampSpatialCamera() {
        val currentWorld = world ?: return
        val bounds = SpatialIslandWorldLayout.bounds(currentWorld.w, currentWorld.h, islandWorldPlacements(currentWorld))
        spatialCamera = spatialCamera.copy(
            centerX = spatialCamera.centerX.coerceIn(0f, bounds.width.toFloat()),
            centerY = spatialCamera.centerY.coerceIn(0f, bounds.height.toFloat())
        )
        camX = spatialCamera.centerX
        camY = spatialCamera.centerY
        zoom = spatialCamera.zoom
    }

    private fun fitSpatialWorld() {
        val currentWorld = world ?: return
        val yaw = if (spatialViewEnabled) spatialCamera.yawDegrees else 0f
        val pitch = if (spatialViewEnabled) spatialCamera.pitchDegrees else 58f
        val bounds = SpatialIslandWorldLayout.bounds(currentWorld.w, currentWorld.h, islandWorldPlacements(currentWorld))
        val fitZoom = SpatialCameraFit.zoomToFit(
            bounds.width, bounds.height, yaw, pitch,
            width.toFloat().coerceAtLeast(1f),
            (height - barH).toFloat().coerceAtLeast(1f)
        )
        spatialCamera = Camera3DState(
            bounds.width * 0.5f, bounds.height * 0.5f,
            yawDegrees = yaw,
            pitchDegrees = pitch,
            zoom = fitZoom
        )
        spatialViewEnabled = true
        camX = spatialCamera.centerX
        camY = spatialCamera.centerY
        zoom = spatialCamera.zoom
        queueToast("World centered")
    }

    private fun setCameraTopDown() {
        if (!spatialViewEnabled) {
            val currentWorld = world
            if (currentWorld != null) {
                val bounds = SpatialIslandWorldLayout.bounds(currentWorld.w, currentWorld.h, islandWorldPlacements(currentWorld))
                val fitZoom = SpatialCameraFit.zoomToFit(
                    bounds.width, bounds.height, spatialCamera.yawDegrees, 90f,
                    width.toFloat().coerceAtLeast(1f), (height - barH).toFloat().coerceAtLeast(1f)
                )
                spatialCamera = Camera3DState(bounds.width * 0.5f, bounds.height * 0.5f,
                    pitchDegrees = 90f, zoom = fitZoom)
            } else {
                spatialCamera = Camera3DState(
                    camX, camY, pitchDegrees = 90f,
                    zoom = zoom.coerceIn(Camera3DState.MIN_ZOOM, Camera3DState.MAX_ZOOM)
                )
            }
            spatialViewEnabled = true
        } else {
            spatialCamera = spatialCamera.topDown()
        }
        camX = spatialCamera.centerX
        camY = spatialCamera.centerY
        zoom = spatialCamera.zoom
    }

    private fun spatialCanvasMatrix(): Matrix {
        val affine = com.luo.luoworldbox.core.SpatialWorldTransform(
            spatialCamera, width.toFloat().coerceAtLeast(1f), height.toFloat().coerceAtLeast(1f)
        ).overlayTransform()
        return Matrix().apply {
            setValues(floatArrayOf(
                affine.scaleX, affine.skewX, affine.translateX,
                affine.skewY, affine.scaleY, affine.translateY,
                0f, 0f, 1f
            ))
        }
    }

    /** Atmospheric gradient, distant stars and parallax cloud layers behind the world. */
    private fun drawSpatialSky(canvas: Canvas, w: World) {
        val night = w.nightLevel().coerceIn(0f, 1f)
        val dayTop = 0xFF142B4A.toInt()
        val dayMiddle = 0xFF426D8D.toInt()
        val dayHorizon = 0xFF9AB8C3.toInt()
        val nightTop = 0xFF070D22.toInt()
        val nightMiddle = 0xFF182748.toInt()
        val nightHorizon = 0xFF46566F.toInt()
        fun blend(day: Int, dark: Int): Int {
            val inverse = 1f - night
            val a = ((day ushr 24) * inverse + (dark ushr 24) * night).toInt()
            val red = (((day shr 16) and 255) * inverse + ((dark shr 16) and 255) * night).toInt()
            val green = (((day shr 8) and 255) * inverse + ((dark shr 8) and 255) * night).toInt()
            val blue = ((day and 255) * inverse + (dark and 255) * night).toInt()
            return (a shl 24) or (red shl 16) or (green shl 8) or blue
        }
        skyPaint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            intArrayOf(blend(dayTop, nightTop), blend(dayMiddle, nightMiddle), blend(dayHorizon, nightHorizon)),
            floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), skyPaint)
        skyPaint.shader = null

        if (night > 0.45f) {
            for (star in 0 until 54) {
                val hx = TileRender.hash(star * 37 + w.seed.toInt(), star * 19 + 11)
                val hy = TileRender.hash(star * 13 + 7, star * 43 + w.seed.toInt())
                val x = (hx and 0x7FFFFFFF) % max(1, width)
                val y = (hy and 0x7FFFFFFF) % max(1, (height * 0.48f).toInt().coerceAtLeast(1))
                val twinkle = 0.58f + 0.42f * sin(w.time * 1.7 + star * 0.91).toFloat()
                val alpha = (night * (95 + star % 5 * 24) * twinkle).toInt().coerceIn(0, 210)
                fill.color = (alpha shl 24) or 0x00E8F2FF
                canvas.drawCircle(x.toFloat(), y.toFloat(), (0.6f + star % 3 * 0.35f) * dp, fill)
            }
        } else {
            addPaint.color = ((1f - night) * 34f).toInt().shl(24) or 0x00FFE7B0
            canvas.drawCircle(width * 0.78f, height * 0.19f, 58f * dp, addPaint)
            addPaint.color = ((1f - night) * 62f).toInt().shl(24) or 0x00FFF1C9
            canvas.drawCircle(width * 0.78f, height * 0.19f, 23f * dp, addPaint)
        }

        val clouds = SpatialAtmosphere.clouds(
            w.seed, w.time, width.toFloat().coerceAtLeast(1f), height.toFloat().coerceAtLeast(1f),
            spatialCamera.yawDegrees, spatialCamera.pitchDegrees
        )
        for (cloud in clouds) {
            val alpha = (cloud.alpha * (1f - night * 0.38f)).toInt().coerceIn(8, 58)
            fill.color = (alpha shl 24) or 0x00F1F6FF
            val left = cloud.x
            val top = cloud.y
            dst.set(left, top, left + cloud.width, top + cloud.height)
            canvas.drawOval(dst, fill)
            canvas.drawCircle(left + cloud.width * 0.28f, top + cloud.height * 0.28f,
                cloud.height * 0.62f, fill)
            canvas.drawCircle(left + cloud.width * 0.58f, top + cloud.height * 0.12f,
                cloud.height * 0.78f, fill)
            canvas.drawCircle(left + cloud.width * 0.78f, top + cloud.height * 0.36f,
                cloud.height * 0.56f, fill)
        }
        skyPaint.shader = LinearGradient(
            0f, height * 0.46f, 0f, height.toFloat(),
            intArrayOf(0x00000000, 0x287DA9C3, 0x4A8CB7C8),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, height * 0.46f, width.toFloat(), height.toFloat(), skyPaint)
        skyPaint.shader = null
    }

    /** Draw elevated terrain and independent sky islands in projected screen space. */
    private fun drawSpatialScene(canvas: Canvas, w: World, terrainDirty: Boolean) {
        drawSpatialSky(canvas, w)
        val camera = spatialCamera
        val viewportWidth = width.toFloat().coerceAtLeast(1f)
        val viewportHeight = height.toFloat().coerceAtLeast(1f)
        val rebuildTerrain = terrainDirty || cachedSpatialTerrain == null ||
            cachedSpatialTerrainWorld !== w || cachedSpatialTerrainCamera != camera ||
            cachedSpatialViewportWidth != viewportWidth || cachedSpatialViewportHeight != viewportHeight
        val scene = SpatialWorldSceneBuilder.build(
            worldWidth = w.w,
            worldHeight = w.h,
            worldSeed = w.seed,
            camera = camera,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
            timeSeconds = w.time,
            islands = emptyList(),
            cachedTerrain = cachedSpatialTerrain,
            rebuildTerrain = rebuildTerrain
        ) { x, y -> w.tiles[y * w.w + x].toInt() }
        cachedSpatialTerrain = scene.terrain
        cachedSpatialTerrainWorld = w
        cachedSpatialTerrainCamera = camera
        cachedSpatialViewportWidth = viewportWidth
        cachedSpatialViewportHeight = viewportHeight
        // Spatial geometry now reflects all current tile edits; do not keep rebuilding
        // the same viewport on every frame while the flat bitmap is intentionally idle.
        w.clearDirty()

        val path = spatialPath
        val lighting = SpatialLighting.sample(w.time, w.nightLevel())
        for (quad in scene.terrain.quads) {
            path.reset()
            path.moveTo(quad.a.x, quad.a.y)
            path.lineTo(quad.b.x, quad.b.y)
            path.lineTo(quad.c.x, quad.c.y)
            path.lineTo(quad.d.x, quad.d.y)
            path.close()
            val index = quad.tileY * w.w + quad.tileX
            val base = terrainMaterialColor(w, index, quad.tileX, quad.tileY, frame)
            fill.color = TileRender.scale(
                base,
                if (quad.isVerticalFace) lighting.cliffIntensity(quad.direction)
                else lighting.terrainTopIntensity
            )
            canvas.drawPath(path, fill)
            if (quad.isVerticalFace) {
                stroke.color = 0x55301810
                stroke.strokeWidth = max(0.6f * dp, 0.7f)
                canvas.drawPath(path, stroke)
            }
        }

        val transform = com.luo.luoworldbox.core.SpatialWorldTransform(
            camera, width.toFloat().coerceAtLeast(1f), height.toFloat().coerceAtLeast(1f)
        )
        // Render each island as a separate, independently simulated world box.
        val islandWorlds = IslandWorldSystems.allWorlds(w).toMap()
        val placements = SpatialIslandWorldLayout.placements(
            w.w, islandWorlds.map { (id, islandWorld) -> Triple(id, islandWorld.w, islandWorld.h) }
        )
        val visibleIslandIds = placements.mapTo(HashSet()) { it.islandId }
        cachedIslandTerrains.keys.removeAll { it !in visibleIslandIds }
        for (placement in placements) {
            val islandWorld = islandWorlds[placement.islandId] ?: continue
            val left = placement.offsetX
            val top = placement.offsetY
            val right = left + islandWorld.w
            val bottom = top + islandWorld.h
            val corners = listOf(
                transform.project(left, top, 0f), transform.project(right, top, 0f),
                transform.project(right, bottom, 0f), transform.project(left, bottom, 0f)
            )
            val minScreenX = corners.minOf { it.x }; val maxScreenX = corners.maxOf { it.x }
            val minScreenY = corners.minOf { it.y }; val maxScreenY = corners.maxOf { it.y }
            if (maxScreenX < -24f * dp || minScreenX > width + 24f * dp ||
                maxScreenY < -24f * dp || minScreenY > height + 24f * dp) continue

            // Exposed box walls give each mini-world a visible thickness and boundary.
            for (edge in 0..3) {
                val next = (edge + 1) % 4
                val a = corners[edge]; val b = corners[next]
                val lowerA = transform.project(
                    if (edge == 0 || edge == 3) left else right,
                    if (edge == 0 || edge == 1) top else bottom, -5f
                )
                val lowerB = transform.project(
                    if (next == 0 || next == 3) left else right,
                    if (next == 0 || next == 1) top else bottom, -5f
                )
                path.reset()
                path.moveTo(a.x, a.y); path.lineTo(b.x, b.y)
                path.lineTo(lowerB.x, lowerB.y); path.lineTo(lowerA.x, lowerA.y); path.close()
                fill.color = when (edge) {
                    0 -> 0xFF26384C.toInt()
                    1 -> 0xFF1C2B3C.toInt()
                    2 -> 0xFF30465A.toInt()
                    else -> 0xFF223247.toInt()
                }
                canvas.drawPath(path, fill)
                stroke.color = 0xAA0B1725.toInt()
                stroke.strokeWidth = 1.2f * dp
                canvas.drawPath(path, stroke)
            }

            val localCamera = SpatialIslandWorldLayout.localCamera(camera, placement)
            val isActiveIsland = activeIslandWorldId == placement.islandId
            // A large archipelago must not render 6,500 terrain samples for every tiny
            // remote box. Full detail is reserved for the box currently being explored.
            val sampleBudget = if (isActiveIsland) 6500 else 256
            val cachedIsland = cachedIslandTerrains[placement.islandId]
            val rebuildIslandTerrain = cachedIsland == null || cachedIsland.world !== islandWorld ||
                cachedIsland.camera != localCamera || cachedIsland.viewportWidth != viewportWidth ||
                cachedIsland.viewportHeight != viewportHeight || cachedIsland.maxSamples != sampleBudget ||
                islandWorld.dirtyMax >= islandWorld.dirtyMin
            val islandTerrain = if (rebuildIslandTerrain) {
                com.luo.luoworldbox.core.SpatialTerrainViewport.build(
                    islandWorld.w, islandWorld.h, localCamera, islandWorld.seed,
                    viewportWidth, viewportHeight, maxTerrainSamples = sampleBudget
                ) { x, y -> islandWorld.tileAt(x, y) }.also { built ->
                    cachedIslandTerrains[placement.islandId] = IslandTerrainCache(
                        islandWorld, localCamera, viewportWidth, viewportHeight, sampleBudget, built
                    )
                    islandWorld.clearDirty()
                }
            } else cachedIsland!!.frame
            val islandLighting = SpatialLighting.sample(islandWorld.time, islandWorld.nightLevel())
            for (quad in islandTerrain.quads) {
                path.reset()
                path.moveTo(quad.a.x, quad.a.y); path.lineTo(quad.b.x, quad.b.y)
                path.lineTo(quad.c.x, quad.c.y); path.lineTo(quad.d.x, quad.d.y); path.close()
                val index = quad.tileY * islandWorld.w + quad.tileX
                val base = terrainMaterialColor(islandWorld, index, quad.tileX, quad.tileY, frame)
                fill.color = TileRender.scale(
                    base,
                    if (quad.isVerticalFace) islandLighting.cliffIntensity(quad.direction)
                    else islandLighting.terrainTopIntensity
                )
                canvas.drawPath(path, fill)
                if (quad.isVerticalFace) {
                    stroke.color = 0x66301810
                    stroke.strokeWidth = max(0.55f * dp, 0.65f)
                    canvas.drawPath(path, stroke)
                }
            }

            // Render real settlement structures as small raised buildings on the box surface.
            var renderedBuildings = 0
            val buildingLimit = if (isActiveIsland) 280 else 60
            val wallPalette = intArrayOf(0xFF8A7865.toInt(), 0xFF777F89.toInt(), 0xFF9A805E.toInt(), 0xFF697C84.toInt())
            for (village in islandWorld.villages) {
                if (renderedBuildings >= buildingLimit) break
                val roofColor = islandWorld.kingdomById(village.kingdomId)?.color ?: 0xFF9E7655.toInt()
                for (building in village.buildings) {
                    if (renderedBuildings >= buildingLimit) break
                    if (!islandWorld.inBounds(building.x, building.y)) continue
                    val cx = left + building.x + 0.5f
                    val cy = top + building.y + 0.5f
                    val baseA = transform.project(cx - 0.30f, cy - 0.30f, 0.30f)
                    val baseB = transform.project(cx + 0.30f, cy - 0.30f, 0.30f)
                    val baseC = transform.project(cx + 0.30f, cy + 0.30f, 0.30f)
                    val baseD = transform.project(cx - 0.30f, cy + 0.30f, 0.30f)
                    val roofHeight = 0.9f + building.level.coerceIn(1, 8) * 0.12f
                    val roofA = transform.project(cx - 0.30f, cy - 0.30f, roofHeight)
                    val roofB = transform.project(cx + 0.30f, cy - 0.30f, roofHeight)
                    val roofC = transform.project(cx + 0.30f, cy + 0.30f, roofHeight)
                    val roofD = transform.project(cx - 0.30f, cy + 0.30f, roofHeight)
                    if (roofA.x < -12f * dp || roofA.x > width + 12f * dp ||
                        roofA.y < -12f * dp || roofA.y > height + 12f * dp) continue
                    val wall = wallPalette[Math.floorMod(building.type * 7 + building.level, wallPalette.size)]
                    path.reset()
                    path.moveTo(baseA.x, baseA.y); path.lineTo(baseB.x, baseB.y)
                    path.lineTo(roofB.x, roofB.y); path.lineTo(roofA.x, roofA.y); path.close()
                    fill.color = wall
                    canvas.drawPath(path, fill)
                    path.reset()
                    path.moveTo(baseB.x, baseB.y); path.lineTo(baseC.x, baseC.y)
                    path.lineTo(roofC.x, roofC.y); path.lineTo(roofB.x, roofB.y); path.close()
                    fill.color = TileRender.scale(wall, 0.72f)
                    canvas.drawPath(path, fill)
                    path.reset()
                    path.moveTo(roofA.x, roofA.y); path.lineTo(roofB.x, roofB.y)
                    path.lineTo(roofC.x, roofC.y); path.lineTo(roofD.x, roofD.y); path.close()
                    fill.color = roofColor
                    canvas.drawPath(path, fill)
                    stroke.color = 0xAA111820.toInt()
                    stroke.strokeWidth = 0.65f * dp
                    canvas.drawPath(path, stroke)
                    renderedBuildings++
                }
            }

            // The box is a living world: show its settlements and moving organisms,
            // not just a terrain thumbnail.
            var renderedCreatures = 0
            val creatureLimit = if (isActiveIsland) 700 else 120
            for (creature in islandWorld.creatures) {
                if (!creature.alive || creature.islandTravelling || renderedCreatures >= creatureLimit) continue
                val point = transform.project(left + creature.x, top + creature.y, 0.85f)
                if (point.x < -8f * dp || point.x > width + 8f * dp ||
                    point.y < -8f * dp || point.y > height + 8f * dp) continue
                renderedCreatures++
                val tint = when (creature.sp.kind) {
                    Kind.SAPIENT -> 0xFFFFD58A.toInt()
                    Kind.HERBIVORE -> 0xFF9DE28C.toInt()
                    Kind.CARNIVORE -> 0xFFFF8D78.toInt()
                    Kind.MONSTER -> 0xFFB99AFF.toInt()
                }
                val radius = max(1.2f * dp, camera.zoom * 0.16f).coerceAtMost(4.2f * dp)
                fill.color = 0xAA08111B.toInt()
                canvas.drawCircle(point.x + radius * 0.18f, point.y + radius * 0.3f, radius * 1.25f, fill)
                fill.color = tint
                canvas.drawCircle(point.x, point.y, radius, fill)
            }
            for (village in islandWorld.villages.take(if (isActiveIsland) 80 else 22)) {
                val center = transform.project(left + village.cx, top + village.cy, 1.4f)
                if (center.x < -12f * dp || center.x > width + 12f * dp ||
                    center.y < -12f * dp || center.y > height + 12f * dp) continue
                fill.color = 0xFFB7C8D8.toInt()
                dst.set(center.x - 2.2f * dp, center.y - 2.2f * dp,
                    center.x + 2.2f * dp, center.y + 2.2f * dp)
                canvas.drawRect(dst, fill)
                stroke.color = 0xFF24394C.toInt()
                stroke.strokeWidth = 0.8f * dp
                canvas.drawRect(dst, stroke)
            }

            path.reset()
            corners.forEachIndexed { index, point ->
                if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            path.close()
            stroke.color = if (activeIslandWorldId == placement.islandId) 0xFFFFD27A.toInt() else 0xFF8CEBFF.toInt()
            stroke.strokeWidth = if (activeIslandWorldId == placement.islandId) 3f * dp else 1.5f * dp
            canvas.drawPath(path, stroke)

            val label = transform.project(left + 4f, top + 8f, 3f)
            text.textSize = 10f * dp
            text.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
            text.color = if (activeIslandWorldId == placement.islandId) 0xFFFFD27A.toInt() else 0xFFE7F5FF.toInt()
            text.setShadowLayer(3f * dp, 0f, 1f * dp, 0xCC07111D.toInt())
            canvas.drawText("ISLAND WORLD #${placement.islandId}", label.x, label.y, text)
            text.clearShadowLayer()
        }
        drawInterworldJourneys(canvas, w, transform)
    }

    /** Draw travellers as luminous arcs between the actual independent world boxes. */
    private fun drawInterworldJourneys(
        canvas: Canvas,
        parent: World,
        transform: com.luo.luoworldbox.core.SpatialWorldTransform
    ) {
        val path = spatialPath
        val islandEntries = IslandWorldSystems.allWorlds(parent)
        val placements = islandWorldPlacements(parent).associateBy { it.islandId }
        val worlds = ArrayList<Pair<Int, World>>(islandEntries.size + 1)
        worlds.add(-1 to parent)
        worlds.addAll(islandEntries)
        val oldStyle = stroke.style
        val oldWidth = stroke.strokeWidth
        val oldColor = stroke.color
        stroke.style = Paint.Style.STROKE
        for ((sourceId, source) in worlds) {
            val sourcePlacement = placements[sourceId]
            for (creature in source.creatures) {
                if (!creature.alive || !creature.islandTravelling || creature.islandTravelDuration <= 0f) continue
                val destination = if (creature.islandTravelTargetId == -1) parent
                    else IslandWorldSystems.worldFor(parent, creature.islandTravelTargetId) ?: continue
                val destinationPlacement = if (destination === parent) null
                    else placements[creature.islandTravelTargetId] ?: continue
                val startX = (sourcePlacement?.offsetX ?: 0f) + creature.x
                val startY = (sourcePlacement?.offsetY ?: 0f) + creature.y
                val arrival = IslandWorldTravelSystems.arrivalPoint(destination, creature)
                val endX = (destinationPlacement?.offsetX ?: 0f) + arrival.first
                val endY = (destinationPlacement?.offsetY ?: 0f) + arrival.second
                val progress = (1f - creature.islandTravelProgress / creature.islandTravelDuration).coerceIn(0f, 1f)
                val start = transform.project(startX, startY, 1.2f)
                val end = transform.project(endX, endY, 1.2f)
                val control = transform.project((startX + endX) * 0.5f, (startY + endY) * 0.5f, 18f)
                path.reset()
                path.moveTo(start.x, start.y)
                path.quadTo(control.x, control.y, end.x, end.y)
                stroke.color = 0xCC67E9FF.toInt()
                stroke.strokeWidth = 2.2f * dp
                canvas.drawPath(path, stroke)
                val inverse = 1f - progress
                val px = inverse * inverse * start.x + 2f * inverse * progress * control.x + progress * progress * end.x
                val py = inverse * inverse * start.y + 2f * inverse * progress * control.y + progress * progress * end.y
                fill.color = 0xFFB9F5FF.toInt()
                canvas.drawCircle(px, py, 3.6f * dp, fill)
                fill.color = 0x6671E8FF
                canvas.drawCircle(px, py, 7.5f * dp, fill)
            }
        }
        stroke.style = oldStyle
        stroke.strokeWidth = oldWidth
        stroke.color = oldColor
    }

    // ------------------------------------------------------------------ touch
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (loading || world == null || panelClosing) return true
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (panelOpen) {
                    downX = ev.x; downY = ev.y; lastX = ev.x; lastY = ev.y
                    downT = ev.eventTime; moved = false; panelDragged = false
                    panelLastY = ev.y; mode = MODE_PANEL
                    return true
                }
                downX = ev.x; downY = ev.y; lastX = ev.x; lastY = ev.y
                downT = ev.eventTime; moved = false
                menuRect(rect)
                val mr = RectF(); miniRect(mr)
                val inMini = showMini && mr.contains(ev.x, ev.y)
                if (inMini) jumpToMini(ev.x, ev.y, mr)
                val inMenu = rect.contains(ev.x, ev.y)
                val inBrush = RectF().also { brushRect(it) }.contains(ev.x, ev.y)
                dimensionalUiAction = dimensionalActionAt(ev.x, ev.y)
                val p = selected
                mode = when {
                    dimensionalUiAction.isNotEmpty() -> MODE_DIMENSION_UI
                    inMini -> MODE_MINI
                    ev.y >= barTop -> { hudStartX = ev.x; hudScrollStart = scrollX; MODE_HUD }
                    inMenu || inBrush -> MODE_NONE
                    dimensionalView && dimensionalCreate -> MODE_DIMENSION_CREATE
                    dimensionalView && dimensionalMove && selectedDimensionalId >= 0 -> MODE_DIMENSION_MOVE
                    dimensionalView && dimensionalBlock -> MODE_DIMENSION_BLOCK
                    dimensionalView && dimensionalErase -> MODE_DIMENSION_ERASE
                    dimensionalView && dimensionalRotate -> MODE_DIMENSION_ROTATE
                    dimensionalView && dimensionalHarvest -> MODE_DIMENSION_HARVEST
                    p != null && !p.inspect -> {
                        paintX = ev.x; paintY = ev.y; firstPaint = true
                        beginTerrainEdit(p)
                        MODE_PAINT
                    }
                    else -> MODE_PAN
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (ev.pointerCount >= 2) {
                    if (mode == MODE_PAINT) finishTerrainEdit()
                    mode = MODE_ZOOM
                    firstPaint = false
                    zMidX = (ev.getX(0) + ev.getX(1)) / 2f
                    zMidY = (ev.getY(0) + ev.getY(1)) / 2f
                    zDist = max(1f, hypot(ev.getX(0) - ev.getX(1), ev.getY(0) - ev.getY(1)))
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (hypot(ev.x - downX, ev.y - downY) > 10 * dp) moved = true
                when (mode) {
                    MODE_PANEL -> {
                        val delta = panelLastY - ev.y
                        if (kotlin.math.abs(delta) > 1f) {
                            panelScroll = (panelScroll + delta).coerceAtLeast(0f)
                            panelDragged = true
                        }
                        panelLastY = ev.y
                    }
                    MODE_HUD -> {
                        if (ev.x >= powerX0 - pad || hudStartX >= powerX0 - pad) {
                            if (hudStartX >= powerX0 - pad) {
                                scrollX = (hudScrollStart - (ev.x - hudStartX)).coerceIn(0f, maxScroll())
                            }
                        }
                    }
                    MODE_PAN -> {
                        if (spatialViewEnabled) {
                            spatialCamera = spatialCamera.orbit(ev.x - lastX, ev.y - lastY)
                            camX = spatialCamera.centerX
                            camY = spatialCamera.centerY
                        } else {
                            val previousGround = worldAtScreen(lastX, lastY)
                            val currentGround = worldAtScreen(ev.x, ev.y)
                            camX -= currentGround.x - previousGround.x
                            camY -= currentGround.y - previousGround.y
                            clampCamera()
                        }
                    }
                    MODE_PAINT -> { paintX = ev.x; paintY = ev.y }
                    MODE_MINI -> { val mr = RectF(); miniRect(mr); jumpToMini(ev.x, ev.y, mr) }
                    MODE_DIMENSION_ROTATE -> {
                        val dx = (ev.x - lastX) / dp
                        val dy = (ev.y - lastY) / dp
                        synchronized(dimensionalRotationLock) {
                            pendingRotationXW += dx * 0.012f
                            pendingRotationYW += dy * 0.012f
                            pendingRotationZW += (dx - dy) * 0.006f
                            pendingRotationXY += (dx + dy) * 0.003f
                            pendingRotationXZ += dx * 0.003f
                            pendingRotationYZ += dy * 0.003f
                        }
                    }
                    MODE_ZOOM -> if (ev.pointerCount >= 2) {
                        val mx = (ev.getX(0) + ev.getX(1)) / 2f
                        val my = (ev.getY(0) + ev.getY(1)) / 2f
                        val d = max(1f, hypot(ev.getX(0) - ev.getX(1), ev.getY(0) - ev.getY(1)))
                        if (spatialViewEnabled) {
                            spatialCamera = spatialCamera
                                .panScreen(mx - zMidX, my - zMidY)
                                .zoomAt(
                                    d / zDist, mx, my,
                                    width.toFloat().coerceAtLeast(1f),
                                    height.toFloat().coerceAtLeast(1f)
                                )
                            camX = spatialCamera.centerX
                            camY = spatialCamera.centerY
                            zoom = spatialCamera.zoom
                            clampSpatialCamera()
                        } else {
                            val anchor = worldAtScreen(zMidX, zMidY)
                            zoom = (zoom * d / zDist).coerceIn(minZoom(), 64f)
                            val afterZoom = worldAtScreen(mx, my)
                            camX += anchor.x - afterZoom.x
                            camY += anchor.y - afterZoom.y
                            clampCamera()
                        }
                        zMidX = mx; zMidY = my; zDist = d
                    }
                }
                lastX = ev.x; lastY = ev.y
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (mode == MODE_ZOOM && ev.pointerCount <= 2) {
                    mode = MODE_NONE
                }
            }
            MotionEvent.ACTION_UP -> {
                val pressDuration = ev.eventTime - downT
                val tap = LuoUIControllers.InputManager.isTap(pressDuration, moved)
                val longPress = LuoUIControllers.InputManager.isLongPress(pressDuration, moved)
                when (mode) {
                    MODE_PANEL -> if (!panelDragged && tap) {
                        val pr = panelRect()
                        val close = RectF(pr.right - 52f * dp, pr.top + 12f * dp, pr.right - 12f * dp, pr.top + 52f * dp)
                        if (close.contains(ev.x, ev.y) || !pr.contains(ev.x, ev.y)) {
                            closePanelIfOpen()
                        } else if (panelCreature != null) {
                            val bodyTop = pr.top + 80f * dp
                            val railLeft = pr.left + 21f * dp
                            val railRight = pr.left + 59f * dp
                            val railIndex = ((ev.y - (bodyTop + 11f * dp)) / (39f * dp)).toInt()
                            val creature = panelCreature
                            val w = world
                            val contentTop = bodyTop + 84f * dp
                            val contentY = ev.y - contentTop + panelScroll
                            if (ev.x in railLeft..railRight && railIndex in 0..4 &&
                                ev.y in (bodyTop + 11f * dp)..(bodyTop + 206f * dp)) {
                                panelCreatureTab = railIndex
                                panelScroll = 0f
                                invalidate()
                            } else if (creature != null &&
                                ev.y in (bodyTop + 5f * dp)..(bodyTop + 39f * dp) &&
                                ev.x > pr.left + 70f * dp && ev.x < pr.right - 22f * dp) {
                                val status = buildString {
                                    appendLine("LIVE STATUS REPORT")
                                    appendLine("Health: ${creature.hp.toInt()} / ${creature.maxHp.toInt()}")
                                    appendLine("Hunger: ${(creature.hunger.coerceIn(0f, 1f) * 100).toInt()}%")
                                    appendLine("Condition: " + when {
                                        creature.burning > 0f -> "Burning"
                                        creature.infected >= 0f -> "Infected"
                                        creature.frozen > 0f -> "Frozen"
                                        creature.mad > 0f -> "Mad"
                                        else -> "Stable"
                                    })
                                    appendLine("Activity: " + when {
                                        creature.sleeping -> "Sleeping"
                                        creature.fleeing -> "Fleeing"
                                        creature.chase != null -> "In combat"
                                        creature.meditating -> "Meditating"
                                        creature.inside -> "Sheltered"
                                        else -> "Active"
                                    })
                                    appendLine("Cultivation: ${if (creature.realm > 0) Content.REALMS[creature.realm.coerceIn(0, 10)].name else "Mortal"}")
                                    appendLine(if (creature.islandTravelling) "Crossing the void: ${creature.islandTravelProgress.toInt()}s remaining" else "Dimensional travel: ${if (IslandWorldTravelSystems.canCrossVoid(creature)) "Ready" else "${(creature.islandTravelSkill * 100f).toInt()}% affinity"}")
                                    appendLine("Divine status: ${if (creature.divineBlessings != 0L || creature.divinePatronId >= 0) "Blessed" else "Unblessed"}")
                                    appendLine("Shield: ${creature.shield.toInt()}")
                                }
                                showPanel(creature.name.ifBlank { creature.sp.name } + " · Status", status)
                            } else if (creature != null &&
                                ev.y in (bodyTop + 43f * dp)..(bodyTop + 78f * dp) &&
                                ev.x > pr.left + 70f * dp && ev.x < pr.right - 22f * dp) {
                                val inventory = buildString {
                                    appendLine("INVENTORY & EQUIPMENT")
                                    appendLine("Weapon: ${if (creature.weapon != 0) Items.describe(creature.weapon) else "Empty"}")
                                    appendLine("Weapon damage: ${if (creature.weapon != 0) Items.damage(creature.weapon).toInt() else creature.sp.dmg.toInt()}")
                                    appendLine("Armour: ${if (creature.armor != 0) Items.describe(creature.armor) else "Empty"}")
                                    appendLine("Armour defence: ${if (creature.armor != 0) Items.defense(creature.armor).toInt() else 0}")
                                    appendLine("Tool: ${if (creature.tool != 0) Items.describe(creature.tool) else "None"}")
                                    appendLine("Carried goods: ${if (creature.carry != 0) Items.describe(creature.carry) else "None"}")
                                    appendLine("Quantity carried: ${creature.carryN}")
                                }
                                showPanel(creature.name.ifBlank { creature.sp.name } + " · Inventory", inventory)
                            } else if (creature != null && w != null && panelCreatureTab == 2 &&
                                contentY in 39f * dp..59f * dp &&
                                ev.x > pr.left + 66f * dp && ev.x < pr.right - 22f * dp) {
                                val village = w.villageById(creature.villageId)
                                if (village != null) openVillageInspection(village.id)
                            } else if (creature != null && w != null && panelCreatureTab == 2 &&
                                contentY in 59f * dp..79f * dp &&
                                ev.x > pr.left + 66f * dp && ev.x < pr.right - 22f * dp) {
                                val kingdom = w.kingdomById(creature.kingdomId)
                                if (kingdom != null) {
                                    val members = w.villages.filter { it.kingdomId == kingdom.id }
                                    val leader = w.creatures.firstOrNull { it.id == kingdom.kingId }?.let { it.name.ifBlank { it.sp.name } } ?: "Unknown"
                                    val details = members.joinToString("\n") { "${it.name} · ${it.pop} people · ${it.buildings.size} buildings" }
                                    openKingdomInspection(kingdom.id)
                                }
                            } else if (creature != null && w != null && panelCreatureTab == 2 &&
                                contentY in 79f * dp..99f * dp &&
                                ev.x > pr.left + 66f * dp && ev.x < pr.right - 22f * dp) {
                                val kingdom = w.kingdomById(creature.kingdomId)
                                val alliance = kingdom?.let { PoliticsSystems.alliances(w).firstOrNull { a -> a.dissolvedYear < 0 && it.id in a.memberIds } }
                                if (alliance != null) {
                                    val allies = alliance.memberIds.mapNotNull { w.kingdomById(it) }
                                    showPanel(alliance.name, "ALLIANCE\nFounded: Year ${alliance.foundedYear}\nRenown: ${alliance.renown}\nWars won: ${alliance.warsWon}\nMembers: ${allies.size}\n\n" + allies.joinToString("\n") { "${it.name} · population ${it.pop}" })
                                }
                            } else if (creature != null && w != null && panelCreatureTab == 2 &&
                                contentY in 99f * dp..159f * dp &&
                                ev.x > pr.left + 66f * dp && ev.x < pr.right - 22f * dp) {
                                val identity = IdentitySystems.person(w, creature.id)
                                val groupId = when {
                                    contentY < 119f * dp -> identity?.cultureId ?: -1
                                    contentY < 139f * dp -> identity?.languageId ?: -1
                                    else -> identity?.religionId ?: -1
                                }
                                val group = IdentitySystems.group(w, groupId)
                                if (group != null) {
                                    val members = group.members.mapNotNull { id -> w.creatures.firstOrNull { it.id == id && it.alive } }
                                    val kind = when (group.kind) {
                                        IdentitySystems.CULTURE -> "CULTURE"
                                        IdentitySystems.LANGUAGE -> "LANGUAGE"
                                        else -> "RELIGION"
                                    }
                                    val details = members.take(30).joinToString("\n") { it.name.ifBlank { it.sp.name } }
                                    showPanel(group.name, "$kind\nFounded: Year ${group.foundedYear}\nMembers: ${members.size}\nConversions: ${group.conversions}\nSplits: ${group.splits}\n\n$details")
                                }
                            } else if (creature != null && w != null && panelCreatureTab == 2 &&
                                contentY in 159f * dp..199f * dp &&
                                ev.x > pr.left + 66f * dp && ev.x < pr.right - 22f * dp) {
                                val group = SubspeciesSystems.groupForCreature(w, creature.id)
                                if (group != null) {
                                    val members = SubspeciesSystems.people(w, group.id).mapNotNull { member ->
                                        w.creatures.firstOrNull { it.id == member.creatureId && it.alive }
                                    }
                                    val parent = SubspeciesSystems.group(w, group.parentGroupId)
                                    val details = members.take(30).joinToString("\n") { it.name.ifBlank { it.sp.name } }
                                    showPanel(group.name, "SUBSPECIES\nSpecies: ${creature.sp.name}\nHabitat: ${SubspeciesSystems.terrainName(group.terrainId)}\nAdaptation: ${(group.adaptationStrength * 100f).toInt()}%\nGenerations: ${group.generations}\nExposure: ${group.exposureYears.toInt()} years\nFounded: Year ${group.foundedYear}\nParent lineage: ${parent?.name ?: "Original lineage"}\nMembers: ${members.size}\nSplits: ${group.splits}\n\n$details")
                                }
                            } else if (creature != null && w != null && panelCreatureTab == 2 &&
                                contentY in 199f * dp..219f * dp &&
                                ev.x > pr.left + 66f * dp && ev.x < pr.right - 22f * dp) {
                                val sect = w.sects.firstOrNull { it.id == creature.sectId }
                                val home = w.villages.firstOrNull { it.id == sect?.villageId }
                                val dao = creature.skill.getOrElse(SkillTracks.DAO_INSIGHT) { 0f }
                                val arcane = creature.skill.getOrElse(SkillTracks.ARCANE_CONTROL) { 0f }
                                val learned = TechniqueSystems.ALL.filter { TechniqueSystems.has(creature, it) }
                                val synergies = TechniqueSystems.synergies(creature)
                                val entries = ArrayList<CanvasMenuEntry>()
                                entries += CanvasMenuEntry("Cultivator profile",
                                    "${if (creature.realm > 0) Content.REALMS[creature.realm.coerceIn(0, 10)].name else "Mortal"} · Stage ${creature.stage}",
                                    "Qi ${creature.qi.toInt()} · Dao insight ${dao.toInt()} · Arcane control ${arcane.toInt()} · ${learned.size}/${TechniqueSystems.ALL.size} techniques") {
                                    showPanel(creature.name.ifBlank { creature.sp.name },
                                        "CULTIVATION PROFILE\nRealm: ${if (creature.realm > 0) Content.REALMS[creature.realm.coerceIn(0, 10)].name else "Mortal"}\nStage: ${creature.stage} / 9\nQi: ${creature.qi.toInt()}\nQi required: ${com.luokai.luoworldbox.core.civ.qiNeed(creature.realm.coerceAtLeast(1), creature.stage).toInt()}\nTalent: ${(creature.talent * 100).toInt()}%\nElement: ${if (creature.element >= 0) Content.ELEMENTS[creature.element.coerceIn(0, 8)] else "Unaligned"}\nDao insight: ${dao.toInt()}\nArcane control: ${arcane.toInt()}\nCultivator skill: ${creature.skill.getOrElse(Job.CULTIVATOR) { 0f }.toInt()}")
                                }
                                entries += CanvasMenuEntry("Sect affiliation", sect?.name ?: "Unaffiliated",
                                    if (sect == null) "This creature has not joined a cultivation sect" else "Founded year ${sect.founded} · ${sect.members} recorded members · ${home?.name ?: "Unknown home"}") {
                                    if (sect == null) showPanel("Sect affiliation", "No sect is recorded for this cultivator.")
                                    else {
                                        val sectMembers = w.creatures.filter { it.alive && it.sectId == sect.id }
                                        val cards = ArrayList<CanvasMenuEntry>()
                                        cards += CanvasMenuEntry("Sect master", sect.masterName, "Open the current master’s creature dossier") {
                                            w.creatures.firstOrNull { it.alive && it.id == sect.masterId }?.let { openCreatureInspection(it.id) }
                                                ?: showPanel(sect.name, "The recorded sect master is no longer living in this world.")
                                        }
                                        sectMembers.take(80).forEach { member ->
                                            cards += CanvasMenuEntry(member.name.ifBlank { member.sp.name },
                                                "${if (member.realm > 0) Content.REALMS[member.realm.coerceIn(0, 10)].name else "Mortal"} · Stage ${member.stage}",
                                                "Qi ${member.qi.toInt()} · ${if (member.id == sect.masterId) "Sect master" else "Sect member"}") {
                                                openCreatureInspection(member.id)
                                            }
                                        }
                                        showCanvasMenu(sect.name, "${sectMembers.size} living disciples and members", cards)
                                    }
                                }
                                entries += CanvasMenuEntry("Learned techniques", "${learned.size} mastered",
                                    "Open every technique, its path, effect and recorded origin") {
                                    val cards = learned.map { technique ->
                                        CanvasMenuEntry(technique.name, technique.path,
                                            "${technique.description}\n\nEffects: qi +${(technique.qiBonus * 100).toInt()}% · tribulation resistance +${(technique.tribulationResistance * 100).toInt()}% · spell power +${(technique.spellPowerBonus * 100).toInt()}% · attack +${(technique.attackBonus * 100).toInt()}% · defense +${(technique.defenseBonus * 100).toInt()}%") {
                                            showPanel(technique.name, "CULTIVATION TECHNIQUE\nPath: ${technique.path}\n${technique.description}\n\nQi bonus: ${(technique.qiBonus * 100).toInt()}%\nTribulation resistance: ${(technique.tribulationResistance * 100).toInt()}%\nSpell power: ${(technique.spellPowerBonus * 100).toInt()}%\nMana discount: ${(technique.manaDiscount * 100).toInt()}%\nAttack: ${(technique.attackBonus * 100).toInt()}%\nDefense: ${(technique.defenseBonus * 100).toInt()}")
                                        }
                                    }.toMutableList()
                                    if (cards.isEmpty()) cards += CanvasMenuEntry("No techniques learned", "Untrained", "Cultivation sessions and qualified sect teaching can unlock techniques") {
                                        showPanel("Cultivation", "No sect techniques have been learned yet.")
                                    }
                                    showCanvasMenu("Learned techniques", "${learned.size} techniques", cards)
                                }
                                entries += CanvasMenuEntry("Technique compendium", "${TechniqueSystems.ALL.size} known arts",
                                    "See learned, discoverable and currently locked techniques") {
                                    val cards = TechniqueSystems.ALL.map { technique ->
                                        val has = TechniqueSystems.has(creature, technique)
                                        val researched = home?.knows(technique.requiredTech) == true
                                        val eligible = TechniqueSystems.canLearn(technique, creature.realm, dao, arcane, researched)
                                        CanvasMenuEntry(technique.name,
                                            if (has) "MASTERED" else if (eligible) "ELIGIBLE TO DISCOVER" else "LOCKED",
                                            "${technique.path} · Requires ${technique.requiredTech}\nRealm ${technique.minRealm}+ · Dao ${technique.minDao.toInt()}+ · Arcane ${technique.minArcane.toInt()}+\n${technique.description}") {
                                            showPanel(technique.name, "TECHNIQUE RECORD\nStatus: ${if (has) "Mastered" else if (eligible) "Eligible for discovery" else "Requirements not met"}\nPath: ${technique.path}\nRequired civilization research: ${technique.requiredTech} (${if (researched) "researched" else "not researched"})\nMinimum realm: ${technique.minRealm}\nDao insight: ${technique.minDao.toInt()}\nArcane control: ${technique.minArcane.toInt()}\n\n${technique.description}\n\nA technique is learned through cultivation or qualified sect teaching; this compendium does not grant it directly.")
                                        }
                                    }
                                    showCanvasMenu("Technique compendium", "Personal mastery and requirements", cards)
                                }
                                entries += CanvasMenuEntry("Technique synergies", "${synergies.size} active",
                                    "Combinations that activate only when every required technique is mastered") {
                                    val cards = TechniqueSystems.SYNERGIES.map { synergy ->
                                        val active = synergies.any { it.id == synergy.id }
                                        CanvasMenuEntry(synergy.name, if (active) "ACTIVE" else "INACTIVE",
                                            "${synergy.description}\nRequires: ${synergy.requires.joinToString(", ")}") {
                                            showPanel(synergy.name, "TECHNIQUE SYNERGY\nStatus: ${if (active) "Active" else "Inactive"}\nRequires: ${synergy.requires.joinToString(", ")}\n\n${synergy.description}\nQi: +${(synergy.qiBonus * 100).toInt()}% · Tribulation resistance: +${(synergy.tribulationResistance * 100).toInt()}%\nSpell power: +${(synergy.spellPowerBonus * 100).toInt()}% · Mana discount: ${(synergy.manaDiscount * 100).toInt()}%\nAttack: +${(synergy.attackBonus * 100).toInt()}% · Defense: +${(synergy.defenseBonus * 100).toInt()}%")
                                        }
                                    }
                                    showCanvasMenu("Technique synergies", "${synergies.size} active combinations", cards)
                                }
                                showCanvasMenu("Cultivation path", "${learned.size} techniques · ${synergies.size} synergies", entries)
                            } else if (creature != null && w != null && panelCreatureTab == 1 &&
                                contentY in 270f * dp..310f * dp &&
                                ev.x > pr.left + 66f * dp && ev.x < pr.right - 22f * dp) {
                                val record = MetaSystems.person(w, creature.id)
                                val parentId = if (contentY < 290f * dp) record?.motherId ?: -1 else record?.fatherId ?: -1
                                val parent = w.creatures.firstOrNull { it.id == parentId }
                                if (parent != null) {
                                    val portrait = sprites.creature(parent.sp, 0, parent.faceRight, parent.id)
                                    val ageLabel = if (parent.isAdult) "Adult" else "Young"
                                    showCreaturePanel(parent.name.ifBlank { parent.sp.name }, Report.creature(w, parent),
                                        portrait, (parent.hp / parent.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f),
                                        "${parent.sp.name}  •  $ageLabel", parent)
                                }
                            } else if (creature != null && w != null && panelCreatureTab == 4 &&
                                contentY in 119f * dp..159f * dp &&
                                ev.x > pr.left + 66f * dp && ev.x < pr.right - 22f * dp) {
                                val record = MetaSystems.person(w, creature.id)
                                val parentId = if (contentY < 139f * dp) record?.motherId ?: -1 else record?.fatherId ?: -1
                                val parent = w.creatures.firstOrNull { it.id == parentId }
                                if (parent != null) {
                                    val portrait = sprites.creature(parent.sp, 0, parent.faceRight, parent.id)
                                    val ageLabel = if (parent.isAdult) "Adult" else "Young"
                                    showCreaturePanel(parent.name.ifBlank { parent.sp.name }, Report.creature(w, parent),
                                        portrait, (parent.hp / parent.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f),
                                        "${parent.sp.name}  •  $ageLabel", parent)
                                }
                            } else if (creature != null && w != null && panelCreatureTab == 4 &&
                                contentY in 39f * dp..59f * dp &&
                                ev.x > pr.left + 66f * dp && ev.x < pr.right - 22f * dp) {
                                val partner = w.creatures.firstOrNull { it.id == panelCreaturePartnerId }
                                if (partner != null) {
                                    val portrait = sprites.creature(partner.sp, 0, partner.faceRight, partner.id)
                                    val ageLabel = if (partner.isAdult) "Adult" else "Young"
                                    showCreaturePanel(partner.name.ifBlank { partner.sp.name }, Report.creature(w, partner),
                                        portrait, (partner.hp / partner.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f),
                                        "${partner.sp.name}  •  $ageLabel", partner)
                                }
                            } else if (creature != null && w != null && panelCreatureTab == 4 &&
                                contentY in 99f * dp..119f * dp &&
                                ev.x > pr.left + 66f * dp && ev.x < pr.right - 22f * dp) {
                                val person = MetaSystems.person(w, creature.id)
                                val family = person?.let { MetaSystems.family(w, it.familyId) }
                                if (family != null) {
                                    val living = w.creatures.filter { it.alive }.associateBy { it.id }
                                    val details = MetaSystems.people(w, family.id).joinToString("\n") { member ->
                                        val current = living[member.creatureId]
                                        "${member.name} · Gen ${member.generation}" + if (current == null) " · deceased" else " · ${current.sp.name}"
                                    }
                                    showPanel(family.name, "FAMILY RECORD\nFounded: Year ${family.foundedYear}\nMembers: ${family.members.size}\nBirths: ${family.births} · Deaths: ${family.deaths}\n\n$details")
                                }
                            }
                        } else if (panelMenu) {
                            val bodyTop = pr.top + 80f * dp
                            val bodyBottom = pr.bottom - 18f * dp
                            val relative = ev.y - bodyTop - 8f * dp + panelScroll
                            val step = 96f * dp
                            val index = kotlin.math.floor(relative / step).toInt()
                            val insideCard = relative >= 0f && relative - index * step <= 88f * dp &&
                                ev.x >= pr.left + 17f * dp && ev.x <= pr.right - 17f * dp &&
                                ev.y >= bodyTop && ev.y <= bodyBottom
                            if (insideCard && index in panelMenuEntries.indices) {
                                val action = panelMenuEntries[index].action
                                dismissPanelForAction()
                                action()
                            }
                        }
                    }
                    MODE_HUD -> if (tap) hudTap(ev.x, ev.y)
                    MODE_PAN -> if (tap || longPress) inspectAt(ev.x, ev.y, longPress)
                    MODE_DIMENSION_UI -> if (tap) world?.let { handleDimensionalAction(it, dimensionalUiAction) }
                    MODE_DIMENSION_CREATE -> if (tap) createDimensionalObjectAt(ev.x, ev.y)
                    MODE_DIMENSION_MOVE -> if (tap) moveSelectedDimensionalObjectTo(ev.x, ev.y)
                    MODE_DIMENSION_BLOCK -> if (tap) placeDimensionalCellAt(ev.x, ev.y)
                    MODE_DIMENSION_ERASE -> if (tap) eraseDimensionalCellAt(ev.x, ev.y)
                    MODE_DIMENSION_HARVEST -> if (tap) harvestDimensionalResourceAt(ev.x, ev.y)
                    MODE_NONE -> if (tap) {
                        menuRect(rect)
                        if (rect.contains(ev.x, ev.y)) host.openMenu()
                        brushRect(rect)
                        if (rect.contains(ev.x, ev.y)) openBrushSettings()
                    }
                }
                if (mode == MODE_PAINT) finishTerrainEdit()
                mode = MODE_NONE
                firstPaint = false
            }
            MotionEvent.ACTION_CANCEL -> {
                if (mode == MODE_PAINT) finishTerrainEdit()
                mode = MODE_NONE
                firstPaint = false
            }
        }
        return true
    }

    private fun hudTap(x: Float, y: Float) {
        // tabs
        val tabW = (width - 2 * pad) / Tab.values().size
        if (y < barTop + tabH) {
            val i = ((x - pad) / tabW).toInt()
            if (i in Tab.values().indices) {
                tab = Tab.values()[i]
                scrollX = 0f
            }
            return
        }
        val y0 = barTop + tabH + pad
        val y1 = y0 + btn + gap
        // The first column exposes both directions of terrain history.
        if (x in pad..(pad + btn)) {
            if (y in y0..(y0 + btn)) undoEdit()
            else if (y in y1..(y1 + btn)) redoEdit()
            return
        }
        val bx = pad + btn + gap
        if (x in bx..(bx + btn)) {
            if (y in y0..(y0 + btn)) paused = !paused
            else if (y in y1..(y1 + btn)) speedIdx = (speedIdx + 1) % speeds.size
            return
        }
        if (x < powerX0 - pad) return
        val list = tabPowers()
        for (i in list.indices) {
            val col = i / 2
            val row = i % 2
            val px0 = powerX0 + col * (btn + gap) - scrollX
            val py0 = if (row == 0) y0 else y1
            if (x in px0..(px0 + btn) && y in py0..(py0 + btn)) {
                val power = list[i]
                // Tapping the active power again cancels it instead of forcing the player
                // to select a different power just to return to inspection / camera mode.
                if (selected?.id == power.id) {
                    selected = null
                } else if (power.id in dangerousPowerIds) {
                    host.confirmPower(power.name) { confirmed ->
                        if (confirmed) {
                            selected = power
                            if (!power.inspect) positionPowerPreview()
                        }
                    }
                } else {
                    selected = power
                    if (!power.inspect) positionPowerPreview()
                }
                return
            }
        }
    }

    private fun inspectAt(sx: Float, sy: Float, showContextActions: Boolean = false) {
        if (selectSpatialWorldAtScreen(sx, sy)) return
        val worldPoint = worldAtScreen(sx, sy)
        val wx = worldPoint.x
        val wy = worldPoint.y
        val reach = max(0.55f, inspectionReachDp * dp / zoom)
        cmds.add(Runnable {
            val parent = world ?: return@Runnable
            val w = interactionWorld(parent)

            if (creatureRelocationArmed) {
                if (!w.inBounds(wx.toInt(), wy.toInt())) return@Runnable
                if (creatureRelocationId < 0) {
                    val target = w.creatures.asSequence()
                        .filter { it.alive }
                        .map { it to ((it.x - wx) * (it.x - wx) + (it.y - wy) * (it.y - wy)) }
                        .filter { it.second <= max(2.5f, reach * 1.8f).let { radius -> radius * radius } }
                        .minByOrNull { it.second }?.first
                    if (target == null) {
                        queueToast("No living creature found here")
                    } else {
                        creatureRelocationId = target.id
                        queueToast("Selected ${target.name.ifBlank { target.sp.name }} · tap a destination", 4f)
                    }
                } else {
                    val target = w.creatures.firstOrNull { it.id == creatureRelocationId && it.alive }
                    if (target == null) {
                        creatureRelocationId = -1
                        creatureRelocationArmed = false
                        queueToast("Selected creature is no longer available")
                    } else {
                        val tx = wx.toInt().coerceIn(0, w.w - 1)
                        val ty = wy.toInt().coerceIn(0, w.h - 1)
                        val tile = w.tiles[ty * w.w + tx].toInt()
                        val blocked = tile == Tile.DEEP || tile == Tile.SHALLOW || tile == Tile.LAVA
                        if (blocked && !target.flies) {
                            queueToast("Choose solid, safe land for this creature")
                        } else {
                            val move = CreatureMove(target.id, target.x, target.y, tx + 0.5f, ty + 0.5f)
                            target.x = move.toX
                            target.y = move.toY
                            target.tx = move.toX
                            target.ty = move.toY
                            target.hasTarget = false
                            target.inside = false
                            target.actTimer = 0f
                            creatureMoveUndo.addLast(move)
                            while (creatureMoveUndo.size > 15) creatureMoveUndo.removeFirst()
                            creatureMoveRedo.clear()
                            creatureRelocationId = -1
                            creatureRelocationArmed = false
                            queueToast("Creature relocated · undo available")
                        }
                    }
                }
                return@Runnable
            }

            if (spatialViewEnabled) {
                val hit = SpatialIslandPicker.pick(
                    w.islands.map { SpatialIslandInput(it.id, it.cx, it.cy, it.r, it.alt) },
                    spatialCamera,
                    width.toFloat().coerceAtLeast(1f),
                    height.toFloat().coerceAtLeast(1f),
                    sx, sy, w.time
                )
                if (hit != null) {
                    val island = hit.island
                    selectedSkyIslandId = island.id
                    spatialCamera = spatialCamera.copy(
                        centerX = island.centerX,
                        centerY = island.centerY,
                        zoom = (spatialCamera.zoom * 1.35f).coerceIn(Camera3DState.MIN_ZOOM, 48f)
                    )
                    camX = spatialCamera.centerX
                    camY = spatialCamera.centerY
                    zoom = spatialCamera.zoom
                    val type = when ((island.id % 5 + 5) % 5) {
                        1 -> "Frost"
                        2 -> "Arcane"
                        3 -> "Ember"
                        4 -> "Celestial"
                        else -> "Verdant"
                    }
                    ui.post {
                        host.showInfo(
                            "Sky Island #${island.id}",
                            "FLOATING LANDMASS\nType: $type\nCenter: X=${"%.1f".format(island.centerX)} Y=${"%.1f".format(island.centerY)}\nRadius: ${"%.1f".format(island.radius)} tiles\nAltitude: ${"%.1f".format(island.altitude)}\n\nCamera focused on this island."
                        )
                    }
                    return@Runnable
                }
            }
            if (!w.inBounds(wx.toInt(), wy.toInt())) return@Runnable

            if (dimensionalView) {
                val ds = DimensionalSystems.state(w)
                val cell = DimensionalSystems.nearestCell(w, wx, wy, ds.observerZ, ds.observerW, max(2f, reach * 1.8f))
                if (cell != null) {
                    ui.post { host.showInfo(cell.material, "FOUR-DIMENSIONAL HYPERVOXEL\nMaterial: ${cell.material}\nX=${cell.x} Y=${cell.y} Z=${cell.z} W=${cell.w}") }
                    return@Runnable
                }
                val item = DimensionalSystems.nearest(w, wx, wy, ds.observerZ, ds.observerW, max(2f, reach * 1.8f))
                if (item != null) {
                    selectedDimensionalId = item.id
                    val seedDetails = DimensionalSystems.describeWorldSeed(w, item.id)
                    val extra = when {
                        seedDetails != null -> "\n\n$seedDetails\n\nSelect TEND SEED to consume one matching local 4D resource cell."
                        item.form == "W-Gate" -> "\n\nSelect ENTER GATE to travel to this structure's Z/W cross-section."
                        else -> "\n\nUse MOVE, Z− / Z+ and W− / W+ to reposition this structure."
                    }
                    ui.post { host.showInfo(item.name, "FOUR-DIMENSIONAL OBJECT\nForm: ${item.form}\nX=${item.x} Y=${item.y} Z=${item.z} W=${item.w}$extra") }
                    return@Runnable
                }
            }

            // Resolve every overlapping hit, then choose the geometrically closest target.
            // This avoids the old fixed-order behavior where a distant god or settlement
            // could mask the creature/building actually underneath the user's finger.
            data class InspectionHit(val distanceSquared: Float, val priority: Int, val open: () -> Unit)
            val hits = ArrayList<InspectionHit>(8)

            val divine = GodSystems.beings(w).asSequence().filter { it.alive }
                .map { being ->
                    val dx = being.x - wx
                    val dy = being.y - wy
                    being to (dx * dx + dy * dy)
                }
                .filter { it.second <= reach * reach }
                .minByOrNull { it.second }
                ?.first
            if (divine != null) {
                val dx = divine.x - wx; val dy = divine.y - wy
                val distanceSquared = dx * dx + dy * dy
                hits.add(InspectionHit(distanceSquared, 2) {
                    ui.post { openDivineInspection(divine.id) }
                })
            }

            val creature = w.creatureAt(wx, wy, reach)
            if (creature != null) {
                val dx = creature.x - wx; val dy = creature.y - wy
                val distanceSquared = dx * dx + dy * dy
                hits.add(InspectionHit(distanceSquared, 1) {
                    val portrait = sprites.creature(creature.sp, 0, creature.faceRight, creature.id)
                    val report = Report.creature(w, creature) +
                        "\n\nVITALS\nHealth: ${creature.hp.toInt()} / ${creature.maxHp.toInt()}" +
                        "\nHunger: ${(creature.hunger.coerceIn(0f, 1f) * 100).toInt()}%" +
                        "\n\nINSPECTED LOCATION\nX: ${creature.x.toInt()}  Y: ${creature.y.toInt()}"
                    val health = if (creature.maxHp > 0f) creature.hp / creature.maxHp else 0f
                    val identity = "${creature.sp.name}  •  ${if (creature.isAdult) "Adult" else "Young"}"
                    ui.post {
                        val creatureName = creature.name.ifBlank { creature.sp.name }
                        val openDossier = {
                            showCreaturePanel(creatureName, report, portrait, health, identity, creature)
                        }
                        if (showContextActions) {
                            showCanvasMenu(
                                creatureName,
                                "CREATURE ACTIONS  ·  ${identity}",
                                listOf(
                                    CanvasMenuEntry("Open creature dossier", "DETAILS", "View identity, health, family, equipment, abilities and history") {
                                        openDossier()
                                    },
                                    CanvasMenuEntry("Relocate creature", "MOVE", "Choose a safe destination tile for this living creature") {
                                        creatureRelocationArmed = true
                                        creatureRelocationId = creature.id
                                        queueToast("Relocation armed · tap safe land to place ${creatureName}", 4f)
                                    },
                                    CanvasMenuEntry("Focus camera", "CAMERA", "Center the world view on this creature") {
                                        cmds.add(Runnable {
                                            camX = creature.x
                                            camY = creature.y
                                            clampCamera()
                                        })
                                    }
                                )
                            )
                        } else {
                            openDossier()
                        }
                    }
                })
            }

            for (v in w.villages) {
                for (building in v.buildings) {
                    val bt = building.bt
                    val left = building.x.toFloat()
                    val top = building.y.toFloat()
                    val right = left + bt.w
                    val bottom = top + bt.h
                    val nearestX = wx.coerceIn(left, right)
                    val nearestY = wy.coerceIn(top, bottom)
                    val dx = wx - nearestX
                    val dy = wy - nearestY
                    val distanceSquared = dx * dx + dy * dy
                    val tolerance = max(0.55f, reach)
                    if (distanceSquared <= tolerance * tolerance) {
                        hits.add(InspectionHit(distanceSquared, 0) {
                            val kingdom = w.kingdomById(v.kingdomId)
                            val style = STYLE_OF_SPECIES[Sp.all[v.speciesId].key] ?: 0
                            val roof = kingdom?.color ?: 0xFFCC4444.toInt()
                            val portrait = sprites.building(building.type, style, roof, buildingVariant(building.type, building.x, building.y))
                            val housing = if (bt.cap > 0) "\nHousing capacity: ${bt.cap}" else ""
                            val effects = buildList {
                                val labels = arrayOf(
                                    "Science", "Food", "Wood", "Ore", "Defense", "Faith",
                                    "Trade", "Qi", "Mana", "Happiness", "Crafting", "Insight"
                                )
                                for (index in bt.fxv.indices) {
                                    val amount = bt.fxv[index]
                                    if (amount > 0f) add("${labels[index]} +${"%.1f".format(amount)}")
                                }
                            }
                            val body = buildString {
                                appendLine("BUILDING PROFILE")
                                appendLine("Type: ${bt.name}")
                                appendLine("Category: ${bt.cat.replaceFirstChar { it.uppercase() }}")
                                appendLine("Level: ${building.level}")
                                appendLine("Footprint: ${bt.w} × ${bt.h} tiles")
                                appendLine("Technology: ${bt.tech}")
                                appendLine("Construction cost: ${bt.cost}")
                                if (housing.isNotEmpty()) appendLine(housing.trim())
                                appendLine()
                                appendLine("SETTLEMENT")
                                appendLine("Village: ${v.name}")
                                appendLine("Kingdom: ${kingdom?.name ?: "Independent"}")
                                appendLine("Population: ${v.pop} / ${v.capacity.coerceAtLeast(0)}")
                                appendLine("Era: ${Content.ERAS.getOrNull(v.era)?.name ?: "Unknown"}")
                                appendLine("Location: ${building.x}, ${building.y}")
                                appendLine()
                                appendLine("BUILDING CONTRIBUTIONS")
                                if (effects.isEmpty()) appendLine("No direct production bonus")
                                else effects.forEach { appendLine(it) }
                                appendLine()
                                appendLine("INSPECTED POINT")
                                appendLine("${wx.toInt()}, ${wy.toInt()}")
                            }
                            ui.post {
                                val subtitle = "${v.name}  •  ${bt.cat}"
                                val openDossier = { showBuildingPanel(bt.name, body, portrait, subtitle) }
                                if (showContextActions) {
                                    showCanvasMenu(
                                        bt.name,
                                        "BUILDING ACTIONS  ·  ${v.name}",
                                        listOf(
                                            CanvasMenuEntry("Open building dossier", "DETAILS", "Inspect construction, technology, capacity, settlement and production effects") {
                                                openDossier()
                                            },
                                            CanvasMenuEntry("Focus building", "CAMERA", "Center the world view on this building") {
                                                cmds.add(Runnable {
                                                    camX = building.x + bt.w / 2f
                                                    camY = building.y + bt.h / 2f
                                                    clampCamera()
                                                })
                                            },
                                            CanvasMenuEntry("Inspect settlement", "SETTLEMENT", "Open the settlement that owns this building") {
                                                openVillageInspection(v.id)
                                            }
                                        )
                                    )
                                } else {
                                    openDossier()
                                }
                            }
                        })
                    }
                }
                val dx = v.cx - wx; val dy = v.cy - wy
                val distanceSquared = dx * dx + dy * dy
                if (distanceSquared < v.radius * v.radius) {
                    hits.add(InspectionHit(distanceSquared, 3) {
                        ui.post { openVillageInspection(v.id) }
                    })
                }
            }

            val orderedHits = hits.sortedWith(compareBy<InspectionHit> { it.distanceSquared }.thenBy { it.priority })
            if (orderedHits.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val sameSpot = now - lastInspectionAtMs <= 3500L &&
                    !lastInspectionScreenX.isNaN() &&
                    hypot(sx - lastInspectionScreenX, sy - lastInspectionScreenY) <= 20f * dp
                inspectionCycleIndex = if (sameSpot) (inspectionCycleIndex + 1) % orderedHits.size else 0
                lastInspectionScreenX = sx
                lastInspectionScreenY = sy
                lastInspectionAtMs = now
                if (orderedHits.size > 1) {
                    toasts.add("Target ${inspectionCycleIndex + 1} / ${orderedHits.size} · tap again to cycle")
                    toastLife.add(2.8f)
                    if (toasts.size > 5) { toasts.removeAt(0); toastLife.removeAt(0) }
                }
                orderedHits[inspectionCycleIndex].open()
                return@Runnable
            }

            val tower = TowerSystems.nearest(w, wx, wy, max(1.5f, reach))
            if (tower != null) {
                ui.post {
                    val runs = TowerSystems.runs(w).filter { it.towerId == tower.id }
                    val records = TowerSystems.records(w)
                    val arcs = (0 until 11).map { arc ->
                        val first = arc * 9 + 1
                        val last = first + 8
                        CanvasMenuEntry("Arc ${arc + 1}: ${TowerSystems.floor(first)?.arcName ?: "Unknown"}",
                            "Floors ${first}–${last}",
                            "Nine trials in this progression arc. Tap to inspect every floor and guardian.") {
                            val floors = (first..last).mapNotNull { floorNumber ->
                                val floor = TowerSystems.floor(floorNumber) ?: return@mapNotNull null
                                CanvasMenuEntry("Floor ${floor.number}: ${floor.kind.name.replace('_', ' ')}",
                                    floor.title,
                                    "${floor.description}\n\nGuardian: ${floor.guardianName}\nElement: ${Content.ELEMENTS.getOrElse(floor.element) { "Unknown" }}\nThreat index: ${"%.1f".format(floor.threat)}") {
                                    val patron = if (floor.number % 9 == 0) GodSystems.trialPatron(w, floor.number) else null
                                    showPanel("Floor ${floor.number}", "TOWER FLOOR DOSSIER\n${floor.title}\n\nArc: ${floor.arcName}\nTrial type: ${floor.kind.name.replace('_', ' ')}\nGuardian: ${floor.guardianName}\nElement: ${Content.ELEMENTS.getOrElse(floor.element) { "Unknown" }}\nThreat index: ${"%.1f".format(floor.threat)}\n\n${floor.description}\n\nTrial sequence: ${(0 until TowerSystems.PHASES_PER_FLOOR).joinToString(" → ") { TowerSystems.phaseName(it) }}\n${if (patron != null) "Divine patron: ${patron.name} · ${patron.domain}" else if (floor.number % 9 == 0) "Divine trial: no living patron is currently available" else "No scheduled divine sponsor on this floor"}")
                                }
                            }
                            showCanvasMenu("Arc ${arc + 1}", "Nine guardians · floors ${first}–${last}", floors)
                        }
                    }
                    val entries = ArrayList<CanvasMenuEntry>()
                    entries += CanvasMenuEntry("Tower overview", "${(tower.riseProgress * 100).toInt()}% emerged",
                        "Floors conquered: ${tower.floorsCleared} · Deaths: ${tower.deaths} · Ascensions: ${tower.ascensions}") {
                        showPanel("Tower of 99 Trials", TowerSystems.describe(w, tower) +
                            "\n\nTower coordinates: ${tower.x.toInt()}, ${tower.y.toInt()}\nCreated at world year: ${tower.createdAt.toInt()}\nRecorded challengers: ${records.size}")
                    }
                    entries += CanvasMenuEntry("Eleven trial arcs", "99 floors · 99 guardians",
                        "Browse all arcs, floor rules, elemental affinities and divine gates") {
                        showCanvasMenu("Tower progression", "Eleven arcs · nine floors per arc", arcs)
                    }
                    entries += CanvasMenuEntry("Active challengers", "${runs.size} / ${TowerSystems.MAX_ACTIVE_PER_TOWER}",
                        "Inspect every creature currently attempting this tower") {
                        val cards = runs.mapNotNull { run ->
                            val challenger = w.creatures.firstOrNull { it.id == run.creatureId }
                            val floor = TowerSystems.floor(run.floor)
                            if (challenger == null) null else CanvasMenuEntry(challenger.name.ifBlank { challenger.sp.name },
                                "Floor ${run.floor} · ${TowerSystems.phaseName(run.phase)}",
                                "${floor?.title ?: "Unknown trial"} · Attempt ${run.attempt}/${TowerSystems.MAX_ATTEMPTS}") {
                                val patron = if (run.divinePatronId > 0) GodSystems.beings(w).firstOrNull { it.id == run.divinePatronId && it.alive }
                                    else if (run.floor % 9 == 0) GodSystems.trialPatron(w, run.floor) else null
                                showPanel(challenger.name.ifBlank { challenger.sp.name },
                                    "TOWER CHALLENGER\nFloor: ${run.floor} / 99\nTrial: ${floor?.title ?: "Unknown"}\nPhase: ${TowerSystems.phaseName(run.phase)}\nAttempt: ${run.attempt} / ${TowerSystems.MAX_ATTEMPTS}\nElapsed: ${"%.1f".format(run.elapsed)} seconds\nRealm: ${Content.REALMS[challenger.realm.coerceIn(0, 10)].name}\nStage: ${challenger.stage}\nTower mastery: ${challenger.towerPower}\nBest floor: ${challenger.towerBestFloor}\nDivine patron: ${patron?.name ?: "None"}")
                            }
                        }.ifEmpty { listOf(CanvasMenuEntry("No active challengers", "Tower is quiet", "A creature will appear here when it begins a trial") { }) }
                        showCanvasMenu("Active challengers", "${runs.size} active runs", cards)
                    }
                    entries += CanvasMenuEntry("Hall of records", "${records.size} recorded achievements",
                        "Review completed ascensions, deaths and highest achieved floors") {
                        val cards = records.takeLast(100).asReversed().map { record ->
                            CanvasMenuEntry(record.creatureName, "Floor ${record.floor} · Year ${record.year}",
                                "${record.speciesName} · ${if (record.ascended) "Ascended" else if (record.died) "Fallen" else "Trial ended"}") {
                                showPanel(record.creatureName, "TOWER RECORD\nSpecies: ${record.speciesName}\nHighest floor reached: ${record.floor}\nWorld year: ${record.year}\nAscended: ${if (record.ascended) "Yes" else "No"}\nFell in trial: ${if (record.died) "Yes" else "No"}")
                            }
                        }.ifEmpty { listOf(CanvasMenuEntry("No records yet", "Awaiting first challenger", "Completed attempts will be recorded here") { }) }
                        showCanvasMenu("Hall of records", "${records.size} historical records", cards)
                    }
                    showCanvasMenu("Tower of 99 Trials", "${runs.size} active · ${tower.floorsCleared} floors conquered", entries)
                }
                return@Runnable
            }

            val terrainPoint = terrainPointAtScreen(sx, sy, w)
            if (spatialViewEnabled && terrainPoint == null) return@Runnable
            val selectedPoint = terrainPoint ?: worldPoint
            val tx = selectedPoint.x.toInt().coerceIn(0, w.w - 1)
            val ty = selectedPoint.y.toInt().coerceIn(0, w.h - 1)
            val index = ty * w.w + tx
            val tileName = when (w.tiles[index].toInt()) {
                Tile.DEEP -> "Deep water"
                Tile.SHALLOW -> "Shallow water"
                Tile.SAND -> "Sand"
                Tile.SOIL -> "Soil"
                Tile.GRASS -> "Grassland"
                Tile.FOREST -> "Forest"
                Tile.HILLS -> "Hills"
                Tile.MOUNTAIN -> "Mountain"
                Tile.SNOW -> "Snow"
                Tile.LAVA -> "Lava"
                Tile.WASTE -> "Burnt ground"
                Tile.FIELD -> "Farm field"
                Tile.SPIRIT -> "Spirit grass"
                Tile.CRYSTAL -> "Qi crystal"
                Tile.SAVANNA -> "Savanna"
                Tile.JUNGLE -> "Jungle"
                Tile.SWAMP -> "Swamp"
                Tile.PERMAFROST -> "Permafrost"
                Tile.MAPLE -> "Maple woods"
                Tile.MUSHROOM -> "Mushroom biome"
                Tile.ENCHANTED -> "Enchanted glade"
                Tile.ARCANE_DESERT -> "Arcane desert"
                Tile.WASTELAND -> "Wasteland"
                Tile.INFERNAL -> "Infernal terrain"
                Tile.CORRUPTED -> "Corrupted biome"
                Tile.CELESTIAL -> "Celestial biome"
                Tile.BIRCH -> "Birch woods"
                Tile.FLOWER -> "Flower fields"
                Tile.CLOVER -> "Clover meadow"
                Tile.GARLIC -> "Garlic grove"
                Tile.LEMON -> "Lemon orchard"
                Tile.CANDY -> "Candy biome"
                Tile.ROCKLANDS -> "Rocklands"
                Tile.PARADOX -> "Paradox biome"
                Tile.SINGULARITY -> "Singularity biome"
                Tile.TUMOR -> "Tumor spawner"
                Tile.BIOMASS -> "Biomass spawner"
                Tile.PUMPKIN -> "Pumpkin spawner"
                Tile.CYBER -> "Cyber biome"
                Tile.SPIRIT_GROVE -> "Spirit grove"
                else -> "Unknown terrain"
            }
            val burning = w.fire[index].toInt() > 0
            val body = "TERRAIN TILE\nType: $tileName\nCoordinates: $tx, $ty\nFire: ${if (burning) "Burning" else "Not burning"}\nTile index: ${w.tiles[index].toInt()}\n\nTip: Use a terrain brush to reshape this tile. Supported terrain strokes can be undone."
            ui.post { host.showInfo(tileName, body) }
        })
    }

    private fun miniRect(r: RectF) {
        val sz = 84f * dp
        r.set(width - pad - sz, 28f * dp + 46f * dp + 8f * dp, width - pad, 28f * dp + 46f * dp + 8f * dp + sz)
    }

    private fun jumpToMini(x: Float, y: Float, r: RectF) {
        val w = world ?: return
        camX = ((x - r.left) / r.width() * w.w).coerceIn(0f, w.w.toFloat())
        camY = ((y - r.top) / r.height() * w.h).coerceIn(0f, w.h.toFloat())
    }

    private fun minZoom(): Float {
        val w = world ?: return 1f
        return min(width / w.w.toFloat(), height / w.h.toFloat()) * 0.6f
    }

    private fun clampCamera() {
        val w = world ?: return
        camX = camX.coerceIn(0f, w.w.toFloat())
        camY = camY.coerceIn(0f, w.h.toFloat())
    }

    // ------------------------------------------------------------------ rendering
    /** Shared material pass used by the flat map, spatial mesh and minimap bitmap. */
    private fun terrainMaterialColor(w: World, index: Int, x: Int, y: Int, frame: Int): Int {
        val tile = w.tiles[index].toInt()
        val north = if (y > 0) w.tiles[index - w.w].toInt() else tile
        val east = if (x + 1 < w.w) w.tiles[index + 1].toInt() else tile
        val south = if (y + 1 < w.h) w.tiles[index + w.w].toInt() else tile
        val west = if (x > 0) w.tiles[index - 1].toInt() else tile
        val base = TileRender.color(w, index, x, y, frame)
        val waterDepth = if (Tile.isWater(tile)) 0f else SurfaceWaterSystems.peekDepthAt(w, index)
        return BiomeVisualSystems.materialColor(
            base, tile, w.seed, x, y, north, east, south, west, waterDepth, frame
        )
    }

    private fun refreshBitmap(w: World) {
        if (bmpWorld !== w || bitmap == null) {
            bitmap?.recycle()
            bitmap = Bitmap.createBitmap(w.w, w.h, Bitmap.Config.ARGB_8888)
            bmpWorld = w
            w.markAllDirty()
        }
        if (w.dirtyMax >= w.dirtyMin) {
            val y0 = max(0, w.dirtyMin)
            val y1 = min(w.h - 1, w.dirtyMax)
            // paint in chunks of rows so a 5 million tile world never needs a second full-size array
            val chunk = max(1, 1 shl 16) / w.w + 1
            if (rowBuf.size < w.w * chunk) rowBuf = IntArray(w.w * chunk)
            var y = y0
            while (y <= y1) {
                val n = min(chunk, y1 - y + 1)
                for (r in 0 until n) {
                    val yy = y + r
                    for (x in 0 until w.w) rowBuf[r * w.w + x] = terrainMaterialColor(w, yy * w.w + x, x, yy, frame)
                }
                bitmap!!.setPixels(rowBuf, 0, w.w, 0, y, w.w, n)
                y += n
            }
            w.clearDirty()
        }
    }

    private fun renderFrame(canvas: Canvas) {
        frame++
        canvas.drawColor(0xFF0A0F1EL.toInt())
        val w = world
        if (loading || w == null) { drawLoading(canvas); return }
        if (needFit) {
            if (spatialViewEnabled) {
                // A newly loaded world may have different dimensions from the previous
                // one. Recenter and refit the 3D camera instead of reusing stale coordinates.
                val yaw = spatialCamera.yawDegrees
                val pitch = spatialCamera.pitchDegrees
                val bounds = SpatialIslandWorldLayout.bounds(w.w, w.h, islandWorldPlacements(w))
                val fitZoom = SpatialCameraFit.zoomToFit(
                    bounds.width, bounds.height, yaw, pitch,
                    width.toFloat().coerceAtLeast(1f),
                    (height - barH).toFloat().coerceAtLeast(1f)
                )
                spatialCamera = Camera3DState(bounds.width / 2f, bounds.height / 2f, yaw, pitch, fitZoom)
                camX = spatialCamera.centerX
                camY = spatialCamera.centerY
                zoom = spatialCamera.zoom
            } else {
                // Start with the whole world composed on screen, like a true
                // world-sandbox overview. Players can then zoom into any region
                // without first having to pull the camera away from a random village.
                camX = w.w / 2f
                camY = w.h / 2f
                zoom = min(width / w.w.toFloat(), (height - barH) / w.h.toFloat()) * 0.95f
                zoom = max(zoom, minZoom())
            }
            needFit = false
        }
        val terrainDirty = w.dirtyMax >= w.dirtyMin
        if (terrainDirty) cachedSpatialTerrain = null
        if (!spatialViewEnabled) {
            try {
                refreshBitmap(w)
            } catch (e: OutOfMemoryError) {
                if (!oomRetried) {
                    oomRetried = true
                    bitmap?.recycle()
                    bitmap = null
                    bmpWorld = null
                    spatialViewEnabled = true
                    spatialCamera = Camera3DState(
                        camX, camY, yawDegrees = 0f, pitchDegrees = 58f,
                        zoom = zoom.coerceIn(Camera3DState.MIN_ZOOM, Camera3DState.MAX_ZOOM)
                    )
                    cachedSpatialTerrain = null
                    ui.post {
                        host.showInfo(
                            "Low-memory rendering enabled",
                            "Your current world and progress were preserved. The game switched to the spatial renderer instead of replacing your world."
                        )
                    }
                } else {
                    pauseForMemoryFailure(
                        "Rendering paused",
                        "Rendering ran out of memory. Your current world remains in memory and has not been replaced."
                    )
                }
                return
            }
        }
        if (spatialViewEnabled) {
            spatialCamera = spatialCamera.copy(
                centerX = camX, centerY = camY,
                zoom = zoom.coerceIn(Camera3DState.MIN_ZOOM, Camera3DState.MAX_ZOOM)
            )
        }
        val s = zoom
        val shakeAmt = fx.shake
        val shx = if (shakeAmt > 0.3f) (Math.random().toFloat() - 0.5f) * shakeAmt else 0f
        val shy = if (shakeAmt > 0.3f) (Math.random().toFloat() - 0.5f) * shakeAmt else 0f
        val ox = width / 2f - camX * s + shx
        val oy = height / 2f - camY * s + shy
        dst.set(ox, oy, ox + w.w * s, oy + w.h * s)
        mapPaint.isFilterBitmap = s < 1.2f
        if (spatialViewEnabled) drawSpatialScene(canvas, w, terrainDirty)
        else canvas.drawBitmap(bitmap!!, null, dst, mapPaint)
        canvas.save()
        if (spatialViewEnabled) canvas.concat(spatialCanvasMatrix())
        val effDt = if (paused || appPaused || panelOpen || panelClosing) 0f else frameDt
        fx.begin(width, height, s, camX - width / 2f / s, camY - height / 2f / s, camX + width / 2f / s, camY + height / 2f / s)
        fx.update(w, effDt)

        stroke.color = 0x66FFFFFF; stroke.strokeWidth = 1.5f * dp
        canvas.drawRect(dst, stroke)

        val reach = if (spatialViewEnabled) hypot(width.toFloat(), height.toFloat()) /
            max(Camera3DState.MIN_ZOOM, s) * 1.35f else 0f
        val pitchReach = if (spatialViewEnabled) reach /
            kotlin.math.sin(Math.toRadians(spatialCamera.pitchDegrees.toDouble())).toFloat().coerceAtLeast(0.2f) else 0f
        val vx0 = if (spatialViewEnabled) max(0, (camX - reach).toInt() - 2) else max(0, ((-ox) / s).toInt() - 1)
        val vy0 = if (spatialViewEnabled) max(0, (camY - pitchReach).toInt() - 2) else max(0, ((-oy) / s).toInt() - 1)
        val vx1 = if (spatialViewEnabled) min(w.w - 1, (camX + reach).toInt() + 2) else min(w.w - 1, ((width - ox) / s).toInt() + 1)
        val vy1 = if (spatialViewEnabled) min(w.h - 1, (camY + pitchReach).toInt() + 2) else min(w.h - 1, ((height - oy) / s).toInt() + 1)

        // kingdom borders
        // The overview uses compact kingdom pins; settlement boundaries and names
        // expand into full outlines as the camera approaches.
        if (showBorders && s >= 0.18f) drawVillages(canvas, w, s, ox, oy)

        // Trees fade in across a zoom band instead of popping into view at one threshold.
        if (s >= 3.4f) {
            val treeAlpha = ((s - 3.4f) / 1.6f * 255f).toInt().coerceIn(0, 255)
            val previousBitmapAlpha = bmpPaint.alpha
            bmpPaint.alpha = treeAlpha
            val ts = max(7f * dp, s * 1.55f)
            for (y in vy0..vy1) for (x in vx0..vx1) {
                val i = y * w.w + x
                val biomeTile = w.tiles[i].toInt()
                val treeKind = when (biomeTile) {
                    Tile.FOREST -> when (TileRender.hash(x, y) and 3) { 0 -> 0; 3 -> 2; else -> 1 }
                    Tile.JUNGLE -> 2
                    Tile.MAPLE -> 1
                    Tile.MUSHROOM, Tile.FLOWER, Tile.CLOVER, Tile.CANDY -> 2
                    Tile.BIRCH, Tile.GARLIC, Tile.LEMON -> 1
                    Tile.ENCHANTED, Tile.CELESTIAL, Tile.SPIRIT_GROVE -> 0
                    else -> -1
                }
                if (treeKind >= 0 && w.fire[i].toInt() == 0) {
                    val cx = ox + (x + 0.5f) * s
                    val bottom = oy + (y + 1f) * s
                    if (treeAlpha >= 150 && (biomeTile == Tile.ENCHANTED || biomeTile == Tile.CELESTIAL || biomeTile == Tile.PARADOX || biomeTile == Tile.SINGULARITY || biomeTile == Tile.SPIRIT_GROVE)) {
                        addPaint.color = when (biomeTile) {
                            Tile.CELESTIAL -> 0x66FFE7A0
                            Tile.PARADOX -> 0x668D78C7
                            Tile.SINGULARITY -> 0x663B274F
                            Tile.SPIRIT_GROVE -> 0x669BE8D5
                            else -> 0x5558E8B0
                        }
                        canvas.drawCircle(cx, bottom - ts * 0.48f, ts * 0.46f, addPaint)
                    }
                    dst.set(cx - ts / 2, bottom - ts, cx + ts / 2, bottom)
                    canvas.drawBitmap(sprites.tree(treeKind), null, dst, bmpPaint)
                }
            }
            bmpPaint.alpha = previousBitmapAlpha
        }

        // Regional climate particles: deterministic, camera-clipped and independent of simulation state.
        run {
            val climate = WorldClimateSystems.sampleAt(w, camX.toInt(), camY.toInt())
            if (climate.weather != WorldWeather.CLEAR) {
                val oldStyle = stroke.style
                val oldWidth = stroke.strokeWidth
                val oldColor = stroke.color
                val phase = (w.time * 14f).toInt()
                canvas.save()
                canvas.clipRect(ox, oy, ox + w.w * s, oy + w.h * s)
                when (climate.weather) {
                    WorldWeather.RAIN, WorldWeather.STORM -> {
                        stroke.style = Paint.Style.STROKE
                        stroke.strokeWidth = max(1f, 1.1f * dp)
                        stroke.color = if (climate.weather == WorldWeather.STORM) 0xB8B6DFFF.toInt() else 0x8C9FD6FF.toInt()
                        for (i in 0 until 52) {
                            val hx = TileRender.hash(i * 31 + phase, i * 17 - phase)
                            val hy = TileRender.hash(i * 13 - phase, i * 29 + phase)
                            val px = (hx and 0x7FFFFFFF) % max(1, width)
                            val py = ((hy and 0x7FFFFFFF) + phase * 3) % max(1, height)
                            canvas.drawLine(px.toFloat(), py.toFloat(), px - 2f * dp, py + 7f * dp, stroke)
                        }
                    }
                    WorldWeather.SNOW -> {
                        stroke.style = Paint.Style.FILL
                        stroke.color = 0xDDEAF7FF.toInt()
                        for (i in 0 until 42) {
                            val hx = TileRender.hash(i * 23 + phase, i * 11)
                            val hy = TileRender.hash(i * 7, i * 19 + phase)
                            val px = (hx and 0x7FFFFFFF) % max(1, width)
                            val py = ((hy and 0x7FFFFFFF) + phase * 2) % max(1, height)
                            canvas.drawCircle(px.toFloat(), py.toFloat(), (1.1f + (i % 3) * 0.45f) * dp, stroke)
                        }
                    }
                    WorldWeather.MIST -> {
                        stroke.style = Paint.Style.FILL
                        stroke.color = 0x2698D9D0
                        for (i in 0 until 18) {
                            val hx = TileRender.hash(i * 37 + phase / 2, i * 13)
                            val hy = TileRender.hash(i * 5, i * 41 + phase / 3)
                            val px = (hx and 0x7FFFFFFF) % max(1, width)
                            val py = (hy and 0x7FFFFFFF) % max(1, height)
                            canvas.drawCircle(px.toFloat(), py.toFloat(), (5f + i % 4 * 2f) * dp, stroke)
                        }
                    }
                    WorldWeather.DROUGHT -> {
                        stroke.style = Paint.Style.STROKE
                        stroke.strokeWidth = max(1f, 1.2f * dp)
                        stroke.color = 0x66E8C58B
                        for (i in 0 until 24) {
                            val hx = TileRender.hash(i * 17 + phase, i * 43)
                            val hy = TileRender.hash(i * 29, i * 7 + phase)
                            val px = (hx and 0x7FFFFFFF) % max(1, width)
                            val py = (hy and 0x7FFFFFFF) % max(1, height)
                            canvas.drawLine(px.toFloat(), py.toFloat(), px + 8f * dp, py - 2f * dp, stroke)
                        }
                    }
                    WorldWeather.CLEAR -> Unit
                }
                canvas.restore()
                stroke.style = oldStyle
                stroke.strokeWidth = oldWidth
                stroke.color = oldColor
            }
        }

        // At regional zoom, show small kingdom-coloured building footprints. They
        // dissolve into the actual building sprites as the player zooms closer.
        if (s in 0.72f..1.7f) {
            val markerAlpha = ((1.7f - s) / 0.65f * 175f).toInt().coerceIn(0, 175)
            for (v in w.villages) {
                val kingdomColor = w.kingdomById(v.kingdomId)?.color ?: 0xFFCC4444.toInt()
                fill.color = (markerAlpha shl 24) or (kingdomColor and 0x00FFFFFF)
                for (b in v.buildings) {
                    val bt = b.bt
                    if (b.x + bt.w < vx0 || b.x > vx1 || b.y + bt.h < vy0 || b.y > vy1) continue
                    val cx = ox + (b.x + bt.w * 0.5f) * s
                    val cy = oy + (b.y + bt.h * 0.5f) * s
                    val marker = max(1f * dp, min(2.8f * dp, s * 1.6f))
                    canvas.drawRoundRect(cx - marker, cy - marker * 0.7f,
                        cx + marker, cy + marker * 0.7f, 0.8f * dp, 0.8f * dp, fill)
                }
            }
        }

        // Streets fade in through the regional zoom band, linking the map view
        // to the detailed settlement view without a sudden geometry pop.
        if (s >= 1.0f) {
            val roadAlpha = ((s - 1.0f) / 0.8f * 255f).toInt().coerceIn(0, 255)
            drawSettlementRoads(canvas, w, s, ox, oy, vx0, vy0, vx1, vy1, roadAlpha)
        }

        // Buildings of every era fade into their detailed sprites instead of popping in.
        if (s >= 1.15f) {
            val buildingAlpha = ((s - 1.15f) / 0.55f * 255f).toInt().coerceIn(0, 255)
            val previousBitmapAlpha = bmpPaint.alpha
            bmpPaint.alpha = buildingAlpha
            for (v in w.villages) {
                val style = STYLE_OF_SPECIES[Sp.all[v.speciesId].key] ?: 0
                val k = w.kingdomById(v.kingdomId)
                val roof = k?.color ?: 0xFFCC4444L.toInt()
                if (v.site >= 0 && v.siteType >= 0) {
                    val st = Content.BUILDINGS[v.siteType]
                    val sx = v.site % w.w
                    val sy = v.site / w.w
                    if (sx + st.w >= vx0 && sx <= vx1 && sy + st.h >= vy0 && sy <= vy1) {
                        dst.set(ox + sx * s, oy + sy * s, ox + (sx + st.w) * s, oy + (sy + st.h) * s)
                        canvas.drawBitmap(sprites.site(v.siteProgress), null, dst, bmpPaint)
                        if (s >= 3.0f) BuildingEvolutionRenderer.drawConstruction(canvas, dst, v.siteProgress, w.time, buildingAlpha)
                    }
                }
                for (b in v.buildings) {
                    val bt = b.bt
                    if (b.x + bt.w < vx0 || b.x > vx1 || b.y + bt.h < vy0 || b.y > vy1) continue
                    dst.set(ox + b.x * s, oy + b.y * s, ox + (b.x + bt.w) * s, oy + (b.y + bt.h) * s)
                    // A soft ground contact shadow gives large structures visual weight.
                    val shadowAlpha = (53 * buildingAlpha / 255).coerceIn(0, 53)
                    fill.color = (shadowAlpha shl 24)
                    canvas.drawRoundRect(dst.left + 1f * dp, dst.top + 2f * dp,
                        dst.right + 2f * dp, dst.bottom + 3f * dp, 2f * dp, 2f * dp, fill)
                    canvas.drawBitmap(sprites.building(b.type, style, roof, buildingVariant(b.type, b.x, b.y)), null, dst, bmpPaint)
                    if (s >= 3.5f) BuildingEvolutionRenderer.draw(canvas, b, dst, style, Content.techById[bt.tech]?.era ?: 0, w.time, buildingAlpha)

                    val arch = bt.arch
                    val night = w.nightLevel()
                    // Warm windows switch on gradually at dusk; deterministic placement avoids flicker.
                    if (s >= 3.2f && night > 0.22f &&
                        (arch.startsWith("house") || arch.startsWith("hall") || arch.startsWith("block") ||
                            arch.startsWith("tower") || arch.startsWith("manor") || arch.startsWith("cathedral") ||
                            arch.startsWith("glass") || arch.startsWith("row") || arch.startsWith("castle"))) {
                        val alpha = (night * 205f).toInt().coerceIn(0, 205)
                        fill.color = (alpha shl 24) or 0x00FFD98A
                        val windowY = dst.top + dst.height() * 0.59f
                        val count = min(4, max(1, bt.w + 1))
                        for (window in 0 until count) {
                            val wx = dst.left + dst.width() * ((window + 1f) / (count + 1f))
                            canvas.drawRoundRect(wx - 1.1f * dp, windowY - 1.3f * dp,
                                wx + 1.1f * dp, windowY + 1.3f * dp, 0.7f * dp, 0.7f * dp, fill)
                        }
                    }

                    // Homes, forges and mills breathe into the settlement skyline with slow chimney smoke.
                    if (s >= 3.5f && (arch.startsWith("house") || arch.startsWith("hut") ||
                            arch.startsWith("forge") || arch.startsWith("factory") ||
                            arch.startsWith("mill") || arch.startsWith("barn"))) {
                        for (puff in 0..2) {
                            val phase = (w.time.toFloat() * 0.24f + b.x * 0.17f + b.y * 0.11f + puff * 0.34f) % 1f
                            val px = dst.right - max(4f * dp, dst.width() * 0.22f) + sin(phase * 6.283f + puff) * 2f * dp
                            val py = dst.top + dst.height() * 0.18f - phase * (7f + puff * 2f) * dp
                            val alpha = ((1f - phase) * 42f).toInt().coerceIn(0, 42)
                            fill.color = (alpha shl 24) or 0x00D9E0E2
                            canvas.drawCircle(px, py, (1.2f + phase * 2.2f) * dp, fill)
                        }
                    }
                    if (s >= 3.5f) drawArchitectureAccents(canvas, w, b.x, b.y, arch, dst, roof)
                }
            }
            bmpPaint.alpha = previousBitmapAlpha
        }

        drawTowers(canvas, w, s, ox, oy)
        drawCreatures(canvas, w, s, ox, oy)
        drawDivineBeings(canvas, w, s, ox, oy)
        drawAtmosphericClouds(canvas, w, s, ox, oy)
        fx.drawShapes(canvas, w, ox, oy)
        drawDayNight(canvas, w, s, ox, oy)
        // The world remains in its native flat, top-down presentation.
        fx.drawParticles(canvas, ox, oy)
        canvas.restore()
        fx.drawScreen(canvas)
        drawBrush(canvas)
        drawHud(canvas, w)
        if (panelOpen || panelClosing) drawCanvasPanel(canvas)
    }

    /**
     * Draw a low-cost orthogonal street network behind buildings. The settlement center
     * acts as a civic square; roads inherit the material character of the current era.
     */
    private fun drawSettlementRoads(
        canvas: Canvas, w: World, s: Float, ox: Float, oy: Float,
        vx0: Int, vy0: Int, vx1: Int, vy1: Int, alpha: Int
    ) {
        val oldColor = stroke.color
        val oldWidth = stroke.strokeWidth
        val oldStyle = stroke.style
        stroke.style = Paint.Style.STROKE
        val roadWidth = max(1.35f * dp, s * 0.24f)
        for (v in w.villages) {
            if (v.buildings.isEmpty()) continue
            val cx = ox + v.cx * s
            val cy = oy + v.cy * s
            val material = when {
                v.era >= 9 -> 0xFF527D91.toInt()
                v.era >= 7 -> 0xFF646B70.toInt()
                v.era >= 4 -> 0xFF8A8374.toInt()
                else -> 0xFF947653.toInt()
            }
            val shadowAlpha = (102 * alpha / 255).coerceIn(0, 102)
            stroke.color = (shadowAlpha shl 24) or 0x00301F16
            stroke.strokeWidth = roadWidth + 2.2f * dp
            for (building in v.buildings) {
                val bt = building.bt
                if (building.x + bt.w < vx0 || building.x > vx1 ||
                    building.y + bt.h < vy0 || building.y > vy1) continue
                val tx = ox + (building.x + bt.w * 0.5f) * s
                val ty = oy + (building.y + bt.h * 0.5f) * s
                // Two straight street segments create legible intersections without
                // allocating Path objects or changing the simulation's terrain data.
                canvas.drawLine(cx, cy, tx, cy, stroke)
                canvas.drawLine(tx, cy, tx, ty, stroke)
            }
            val materialAlpha = (192 * alpha / 255).coerceIn(0, 192)
            stroke.color = (materialAlpha shl 24) or (material and 0x00FFFFFF)
            stroke.strokeWidth = roadWidth
            for (building in v.buildings) {
                val bt = building.bt
                if (building.x + bt.w < vx0 || building.x > vx1 ||
                    building.y + bt.h < vy0 || building.y > vy1) continue
                val tx = ox + (building.x + bt.w * 0.5f) * s
                val ty = oy + (building.y + bt.h * 0.5f) * s
                canvas.drawLine(cx, cy, tx, cy, stroke)
                canvas.drawLine(tx, cy, tx, ty, stroke)
            }
            if (s >= 3.2f) {
                stroke.color = 0x668F8877
                stroke.strokeWidth = max(0.65f * dp, roadWidth * 0.16f)
                canvas.drawCircle(cx, cy, roadWidth * 0.9f, stroke)
            }
        }
        stroke.color = oldColor
        stroke.strokeWidth = oldWidth
        stroke.style = oldStyle
    }

    /** Animated heraldry and restrained magical roof lights for major settlement landmarks. */
    private fun drawArchitectureAccents(
        canvas: Canvas, w: World, bx: Int, by: Int, arch: String, dst: RectF, kingdomColor: Int
    ) {
        val landmark = arch.startsWith("castle") || arch.startsWith("citadel") ||
            arch.startsWith("hall") || arch.startsWith("cathedral") ||
            arch.startsWith("temple") || arch.startsWith("tower") ||
            arch.startsWith("manor") || arch.startsWith("pagoda") ||
            arch.startsWith("sanctum") || arch.startsWith("observatory")
        if (!landmark || dst.top < 10f * dp) return

        val oldColor = stroke.color
        val oldWidth = stroke.strokeWidth
        val oldStyle = stroke.style
        val poleX = dst.centerX()
        val poleTop = dst.top - 9f * dp
        val poleBottom = dst.top + 1f * dp
        val wind = sin(w.time.toFloat() * 0.9f + bx * 0.31f + by * 0.17f) * 2.2f * dp
        val flagTip = poleX + 7f * dp + wind
        val flagMid = poleX + 6f * dp + wind * 0.72f
        val banner = (kingdomColor and 0x00FFFFFF) or 0xFF000000.toInt()

        fill.color = 0xFF4A4035.toInt()
        canvas.drawRect(poleX, poleTop, poleX + 1.1f * dp, poleBottom, fill)
        fill.color = banner
        canvas.drawRect(poleX + 1f * dp, poleTop + 1f * dp,
            poleX + 5f * dp + wind * 0.55f, poleTop + 4.5f * dp, fill)

        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.15f * dp
        stroke.color = banner
        canvas.drawLine(poleX + 1f * dp, poleTop + 1f * dp, flagTip, poleTop + 2.4f * dp, stroke)
        canvas.drawLine(flagTip, poleTop + 2.4f * dp, flagMid, poleTop + 5.5f * dp, stroke)
        canvas.drawLine(flagMid, poleTop + 5.5f * dp, poleX + 1f * dp, poleTop + 4.5f * dp, stroke)
        stroke.strokeWidth = 0.8f * dp
        stroke.color = 0xFFE8D08A.toInt()
        canvas.drawLine(poleX + 2f * dp, poleTop + 2.2f * dp,
            poleX + 4f * dp + wind * 0.3f, poleTop + 2.2f * dp, stroke)

        if (arch.startsWith("temple") || arch.startsWith("cathedral") ||
            arch.startsWith("sanctum") || arch.startsWith("observatory")) {
            val night = w.nightLevel().coerceIn(0f, 1f)
            if (night > 0.18f) {
                fill.color = ((night * 48f).toInt().coerceIn(0, 48) shl 24) or 0x00FFD98A
                canvas.drawCircle(dst.centerX(), dst.top + dst.height() * 0.28f,
                    (2.2f + night * 2f) * dp, fill)
            }
        }
        stroke.color = oldColor
        stroke.strokeWidth = oldWidth
        stroke.style = oldStyle
    }

    private fun drawVillages(canvas: Canvas, w: World, s: Float, ox: Float, oy: Float) {
        val count = settlementBoundaryRadii.size
        for (v in w.villages) {
            val k = w.kingdomById(v.kingdomId) ?: continue
            val cx = ox + v.cx * s
            val cy = oy + v.cy * s
            if (s < 0.55f) {
                if (cx < -12f * dp || cx > width + 12f * dp ||
                    cy < -12f * dp || cy > height + 12f * dp) continue
                fill.color = k.color
                canvas.drawCircle(cx, cy, 2.4f * dp, fill)
                stroke.style = Paint.Style.STROKE
                stroke.color = 0xDDFFFFFF.toInt()
                stroke.strokeWidth = 1.1f * dp
                canvas.drawCircle(cx, cy, 4.2f * dp, stroke)
                if (v.id == k.capitalId && s >= 0.28f) {
                    text.textSize = 9f * dp
                    text.style = Paint.Style.STROKE
                    text.strokeWidth = 2.5f * dp
                    text.color = 0xCC000000.toInt()
                    canvas.drawText(k.name, cx, cy - 7f * dp, text)
                    text.style = Paint.Style.FILL
                    text.color = k.color
                    canvas.drawText(k.name, cx, cy - 7f * dp, text)
                }
                continue
            }
            val radii = settlementBoundaryRadii
            for (i in 0 until count) {
                val angle = i * (6.2831853f / count)
                val dx = cos(angle); val dy = sin(angle)
                var extent = 2.5f
                for (building in v.buildings) {
                    val bt = building.bt
                    val bx = building.x + bt.w * 0.5f - v.cx
                    val by = building.y + bt.h * 0.5f - v.cy
                    val half = kotlin.math.sqrt((bt.w * bt.w + bt.h * bt.h).toFloat()) * 0.5f + 1.8f
                    val projection = bx * dx + by * dy
                    val lateral = kotlin.math.abs(bx * dy - by * dx)
                    if (projection > -half && lateral <= half + 2f) extent = max(extent, projection + half)
                }
                for (field in v.fields) {
                    val fx = field % w.w + 0.5f - v.cx
                    val fy = field / w.w + 0.5f - v.cy
                    val projection = fx * dx + fy * dy
                    val lateral = kotlin.math.abs(fx * dy - fy * dx)
                    if (projection > 0f && lateral < 1.5f) extent = max(extent, projection + 1.2f)
                }
                if (v.site >= 0 && v.siteType >= 0) {
                    val bt = Content.BUILDINGS[v.siteType]
                    val sx = v.site % w.w + bt.w * 0.5f - v.cx
                    val sy = v.site / w.w + bt.h * 0.5f - v.cy
                    val projection = sx * dx + sy * dy
                    if (projection > 0f && kotlin.math.abs(sx * dy - sy * dx) < 4f) extent = max(extent, projection + 3f)
                }
                radii[i] = extent.coerceAtMost(52f)
            }
            var maxRadius = 0f
            for (radius in radii) maxRadius = max(maxRadius, radius)
            val pixelRadius = maxRadius * s
            if (cx + pixelRadius < 0 || cx - pixelRadius > width ||
                cy + pixelRadius < 0 || cy - pixelRadius > height) continue
            val boundary = settlementBoundaryPath
            boundary.reset()
            for (i in 0 until count) {
                val angle = i * (6.2831853f / count)
                val px = cx + cos(angle) * radii[i] * s
                val py = cy + sin(angle) * radii[i] * s
                if (i == 0) boundary.moveTo(px, py) else boundary.lineTo(px, py)
            }
            boundary.close()
            fill.color = (k.color and 0x00FFFFFF) or 0x26000000
            canvas.drawPath(boundary, fill)
            stroke.color = (k.color and 0x00FFFFFF) or 0xB0000000.toInt()
            stroke.strokeWidth = if (s < 1f) 1.1f * dp else 2f * dp
            canvas.drawPath(boundary, stroke)
            if (v.id == k.capitalId) {
                text.textSize = if (s < 1f) 10f * dp else 13f * dp
                text.style = Paint.Style.STROKE; text.strokeWidth = 3f * dp; text.color = 0xCC000000.toInt()
                canvas.drawText(k.name, cx, cy - pixelRadius - 4 * dp, text)
                text.style = Paint.Style.FILL; text.color = k.color
                canvas.drawText(k.name, cx, cy - pixelRadius - 4 * dp, text)
            }
        }
    }

    private fun drawTowers(canvas: Canvas, w: World, s: Float, ox: Float, oy: Float) {
        for (tower in TowerSystems.towers(w)) {
            val cx = ox + tower.x * s
            val baseY = oy + tower.y * s
            // Match the normal building renderer: the tower is measured in world tiles,
            // never in screen pixels. X/Y scales preserve a compact footprint while giving
            // it genuine height relative to settlement buildings.
            val buildingW = 104f * dp
            val buildingH = 154f * dp
            val worldScaleX = (s * TowerSystems.WORLD_FOOTPRINT_WIDTH / buildingW).coerceAtLeast(0.0001f)
            val worldScaleY = (s * TowerSystems.WORLD_FOOTPRINT_HEIGHT / buildingH).coerceAtLeast(0.0001f)
            val screenHalfWidth = 80f * dp * worldScaleX
            val screenHeight = 180f * dp * worldScaleY
            if (cx < -screenHalfWidth || cx > width + screenHalfWidth ||
                baseY < -screenHeight || baseY > height + screenHeight) continue

            canvas.save()
            // Transform around the entrance/base anchor so the tower never drifts.
            canvas.translate(cx * (1f - worldScaleX), baseY * (1f - worldScaleY))
            canvas.scale(worldScaleX, worldScaleY)

            // Emergence changes visibility only; world footprint and height stay fixed.
            val reveal = tower.riseProgress.coerceIn(0f, 1f)
            val alpha = (150f + 105f * reveal).toInt().coerceIn(0, 255)
            val left = cx - buildingW * 0.5f
            val right = cx + buildingW * 0.5f
            val top = baseY - buildingH
            val stoneDark = (alpha shl 24) or 0x00201F25
            val marbleWhite = (alpha shl 24) or 0x00E9E7E2
            val marbleMid = (alpha shl 24) or 0x00B9B7B2
            val blackMarble = (alpha shl 24) or 0x003A3940
            val carvedShadow = (alpha shl 24) or 0x005B5960

            // Ruined courtyard and broad stepped foundation.
            fill.color = 0x30202028
            oval.set(left - 19f * dp, baseY - 7f * dp, right + 19f * dp, baseY + 13f * dp)
            canvas.drawOval(oval, fill)
            fill.color = stoneDark
            canvas.drawRect(left - 13f * dp, baseY - 15f * dp, right + 13f * dp, baseY + 3f * dp, fill)
            fill.color = marbleMid
            canvas.drawRect(left - 8f * dp, baseY - 20f * dp, right + 8f * dp, baseY - 13f * dp, fill)
            fill.color = blackMarble
            canvas.drawRect(left - 4f * dp, baseY - 24f * dp, right + 4f * dp, baseY - 18f * dp, fill)

            // Main rectangular marble hall: alternating black and white stone bays.
            fill.color = blackMarble
            canvas.drawRect(left, top + 25f * dp, right, baseY - 23f * dp, fill)
            val bayW = buildingW / 8f
            for (bay in 0 until 8) {
                fill.color = if (bay % 2 == 0) marbleWhite else blackMarble
                val x1 = left + bay * bayW
                canvas.drawRect(x1, top + 29f * dp, x1 + bayW + 0.6f * dp, baseY - 25f * dp, fill)
            }

            // Give the facade real architectural volume: a shaded return wall on
            // the right, a visible roof slab, and a projecting foundation cheek.
            // All of these remain inside the same world-scaled building silhouette.
            val sideFace = Path().apply {
                moveTo(right - 13f * dp, top + 31f * dp)
                lineTo(right, top + 25f * dp)
                lineTo(right, baseY - 23f * dp)
                lineTo(right - 13f * dp, baseY - 26f * dp)
                close()
            }
            fill.color = stoneDark
            canvas.drawPath(sideFace, fill)
            val sideHighlight = Path().apply {
                moveTo(right - 13f * dp, top + 31f * dp)
                lineTo(right - 8f * dp, top + 29f * dp)
                lineTo(right - 8f * dp, baseY - 25f * dp)
                lineTo(right - 13f * dp, baseY - 26f * dp)
                close()
            }
            fill.color = marbleMid
            canvas.drawPath(sideHighlight, fill)
            for (course in 1..10) {
                val y = top + 34f * dp + (buildingH - 64f * dp) * course / 11f
                stroke.color = carvedShadow
                stroke.strokeWidth = 1.2f * dp
                canvas.drawLine(right - 11f * dp, y - 1f * dp, right - 1f * dp, y - 2.5f * dp, stroke)
            }
            val roofPlane = Path().apply {
                moveTo(left - 5f * dp, top + 21f * dp)
                lineTo(right + 5f * dp, top + 21f * dp)
                lineTo(right, top + 25f * dp)
                lineTo(left, top + 25f * dp)
                close()
            }
            fill.color = marbleMid
            canvas.drawPath(roofPlane, fill)
            val foundationReturn = Path().apply {
                moveTo(right - 8f * dp, baseY - 20f * dp)
                lineTo(right - 1f * dp, baseY - 15f * dp)
                lineTo(right - 1f * dp, baseY - 8f * dp)
                lineTo(right - 8f * dp, baseY - 13f * dp)
                close()
            }
            fill.color = blackMarble
            canvas.drawPath(foundationReturn, fill)

            // Heavy marble corner pillars and carved horizontal courses.
            for (side in 0..1) {
                val px = if (side == 0) left + 7f * dp else right - 13f * dp
                fill.color = marbleWhite
                canvas.drawRect(px, top + 32f * dp, px + 6f * dp, baseY - 26f * dp, fill)
                fill.color = carvedShadow
                canvas.drawRect(px + 4.5f * dp, top + 32f * dp, px + 6f * dp, baseY - 26f * dp, fill)
                fill.color = marbleMid
                canvas.drawRect(px - 2f * dp, top + 28f * dp, px + 8f * dp, top + 34f * dp, fill)
                canvas.drawRect(px - 2f * dp, baseY - 31f * dp, px + 8f * dp, baseY - 25f * dp, fill)
            }
            fill.color = marbleWhite
            canvas.drawRect(left - 5f * dp, top + 21f * dp, right + 5f * dp, top + 31f * dp, fill)
            fill.color = blackMarble
            canvas.drawRect(left - 3f * dp, top + 31f * dp, right + 3f * dp, top + 35f * dp, fill)

            // Broken pediment, deliberately asymmetrical ruin damage.
            val pediment = Path().apply {
                moveTo(left - 5f * dp, top + 22f * dp)
                lineTo(left + 12f * dp, top + 5f * dp)
                lineTo(cx - 8f * dp, top + 11f * dp)
                lineTo(cx + 7f * dp, top - 1f * dp)
                lineTo(right + 5f * dp, top + 22f * dp)
                close()
            }
            fill.color = blackMarble
            canvas.drawPath(pediment, fill)
            val innerPediment = Path().apply {
                moveTo(left + 5f * dp, top + 20f * dp)
                lineTo(left + 17f * dp, top + 10f * dp)
                lineTo(cx - 7f * dp, top + 15f * dp)
                lineTo(cx + 7f * dp, top + 5f * dp)
                lineTo(right - 5f * dp, top + 20f * dp)
                close()
            }
            fill.color = marbleWhite
            canvas.drawPath(innerPediment, fill)

            // Deep-set entrance and alternating marble door jambs.
            fill.color = blackMarble
            canvas.drawRoundRect(cx - 16f * dp, baseY - 57f * dp, cx + 16f * dp,
                baseY - 22f * dp, 13f * dp, 13f * dp, fill)
            fill.color = marbleWhite
            canvas.drawRect(cx - 19f * dp, baseY - 28f * dp, cx - 15f * dp, baseY - 22f * dp, fill)
            canvas.drawRect(cx + 15f * dp, baseY - 28f * dp, cx + 19f * dp, baseY - 22f * dp, fill)
            fill.color = 0xFF09090D.toInt()
            canvas.drawRoundRect(cx - 10f * dp, baseY - 48f * dp, cx + 10f * dp,
                baseY - 22f * dp, 9f * dp, 9f * dp, fill)

            // Eleven arc bands preserve the visible 99-floor identity.
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 1f * dp
            for (arc in 1..11) {
                val y = baseY - 25f * dp - (buildingH - 58f * dp) * arc / 11f
                stroke.color = if (arc % 2 == 0) marbleWhite else marbleMid
                canvas.drawLine(left + 15f * dp, y, right - 15f * dp, y, stroke)
            }

            // Repeated recessed windows make the eleven structural levels legible
            // as a tall occupied building instead of a single decorated wall.
            for (floorIndex in 0 until 11) {
                val y = top + 38f * dp + floorIndex * ((buildingH - 76f * dp) / 11f)
                for (column in 0..1) {
                    val wx = if (column == 0) left + 22f * dp else right - 18f * dp
                    fill.color = blackMarble
                    canvas.drawRoundRect(wx, y, wx + 7f * dp, y + 6f * dp,
                        1.2f * dp, 1.2f * dp, fill)
                    fill.color = marbleMid
                    canvas.drawRect(wx, y, wx + 1.2f * dp, y + 6f * dp, fill)
                    fill.color = 0x664F91B8
                    canvas.drawRect(wx + 2f * dp, y + 1f * dp, wx + 5.5f * dp, y + 4.8f * dp, fill)
                }
            }

            // Engraved face plaque: 99 above the unmistakable RUINS inscription.
            fill.color = blackMarble
            canvas.drawRoundRect(cx - 29f * dp, top + 43f * dp, cx + 29f * dp,
                top + 75f * dp, 2f * dp, 2f * dp, fill)
            stroke.color = marbleMid
            stroke.strokeWidth = 1f * dp
            canvas.drawRect(cx - 29f * dp, top + 43f * dp, cx + 29f * dp, top + 75f * dp, stroke)
            text.style = Paint.Style.FILL
            text.textAlign = Paint.Align.CENTER
            text.color = marbleWhite
            text.textSize = 15f * dp
            text.typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
            canvas.drawText("99", cx, top + 57f * dp, text)
            text.textSize = 7.5f * dp
            canvas.drawText("RUINS", cx, top + 69f * dp, text)

            // Fallen marble blocks around the base make it read as an ancient ruin.
            val rubble = arrayOf(
                floatArrayOf(-57f, -8f, 12f, 8f), floatArrayOf(48f, -5f, 9f, 6f),
                floatArrayOf(-43f, 4f, 7f, 5f), floatArrayOf(34f, 6f, 13f, 5f)
            )
            for ((index, block) in rubble.withIndex()) {
                fill.color = if (index % 2 == 0) marbleMid else blackMarble
                canvas.save()
                canvas.rotate(if (index % 2 == 0) -12f else 9f,
                    cx + block[0] * dp, baseY + block[1] * dp)
                canvas.drawRect(cx + block[0] * dp, baseY + block[1] * dp,
                    cx + (block[0] + block[2]) * dp, baseY + (block[1] + block[3]) * dp, fill)
                canvas.restore()
            }

            text.color = marbleWhite
            text.textSize = 7f * dp
            text.typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
            canvas.drawText("TOWER OF 99 TRIALS", cx, baseY + 25f * dp, text)

            canvas.restore()
        }
        stroke.style = Paint.Style.STROKE
        fill.style = Paint.Style.FILL
    }

    private fun drawCreatures(canvas: Canvas, w: World, s: Float, ox: Float, oy: Float) {
        val size = max(s * 1.25f, 12f * dp).coerceAtMost(110f * dp)
        val towerChallengers = TowerSystems.activeCreatureIds(w)
        for (c in w.creatures) {
            if (!c.alive || c.inside || c.islandTravelling || c.id in towerChallengers) continue
            val cx = ox + c.x * s
            val cy = oy + c.y * s
            if (cx < -80 || cx > width + 80 || cy < -80 || cy > height + 80) continue
            val sp = c.sp
            // Distant creatures remain legible as species-coloured map pins. Their
            // animated sprites fade in smoothly between regional and close zoom.
            val spriteBlend = ((s - 1.8f) / 1.0f).coerceIn(0f, 1f)
            if (spriteBlend < 1f) {
                val markerAlpha = ((1f - spriteBlend) * 235f).toInt().coerceIn(0, 235)
                fill.color = (markerAlpha shl 24) or (sp.color and 0x00FFFFFF)
                val markerRadius = (1.6f + spriteBlend * 0.8f) * dp
                canvas.drawCircle(cx, cy, markerRadius, fill)
                if (spriteBlend <= 0f) continue
            }
            val moving = c.hasTarget || c.chase != null || hypot(c.velocityX, c.velocityY) > 0.12f
            val working = c.act == Act.WORK
            val speedUp = when {
                c.fleeing -> 16
                c.chase != null -> 14
                working -> 8
                else -> 9
            }
            val animated = moving || working
            val frame = if (animated) ((w.time * speedUp).toInt() + c.id) and 3 else 0
            val breathe = if (!animated) sin(w.time * 2.0 + c.id).toFloat() * 0.012f else 0f
            val walkBob = if (moving && (frame == 1 || frame == 3)) -size * 0.03f else 0f
            val workBob = if (working) sin(w.time * 5.0 + c.id).toFloat() * size * 0.018f else 0f
            val bob = walkBob + workBob
            val kid = if (!c.isAdult && sp.kind != Kind.MONSTER) 0.68f else 1f
            val sz = size * kid * sp.scale
            // lunge when attacking
            var lunge = 0f
            if (c.chase != null && c.atkCd > 0.5f) lunge = (c.atkCd - 0.5f) * sz * 0.5f * (if (c.faceRight) 1f else -1f)
            val fly = c.flies && !sp.flies
            val flyLift = if (sp.flies) -sz * 0.35f - sin(w.time * 4.0 + c.id).toFloat() * sz * 0.05f else if (fly) -sz * 0.55f - sin(w.time * 3.0 + c.id).toFloat() * sz * 0.04f else 0f
            val px = cx + lunge
            // Small animated-world boat silhouette, drawn beneath the passenger.
            if (c.vesselType > 0 && spriteBlend >= 0.35f) {
                fill.color = when (c.vesselType) {
                    1 -> 0xFF8A603B.toInt()
                    2 -> 0xFF79513A.toInt()
                    else -> 0xFF536C7D.toInt()
                }
                oval.set(cx - sz * 0.62f, cy + sz * 0.02f, cx + sz * 0.62f, cy + sz * 0.30f)
                canvas.drawOval(oval, fill)
                fill.color = 0xFFB9D5E2.toInt()
                oval.set(cx - sz * 0.06f, cy - sz * 0.30f, cx + sz * 0.06f, cy + sz * 0.08f)
                canvas.drawOval(oval, fill)
            }
            if (s >= 3f) {
                val shw = sz * 0.34f * (if (sp.flies) 0.7f else 1f)
                oval.set(cx - shw, cy - sz * 0.03f, cx + shw, cy + sz * 0.10f)
                canvas.drawOval(oval, shadow)
            }
            if (c.realm > 0 && s >= 3f) {
                val col = Content.REALMS[c.realm.coerceIn(0, 10)].color and 0xFFFFFF
                val pulse = 0.85f + 0.15f * sin(w.time * 3.0 + c.id).toFloat()
                addPaint.color = (min(110, 36 + c.realm * 12) shl 24) or col
                canvas.drawCircle(px, cy - sz * 0.4f + flyLift, sz * (0.42f + 0.04f * c.realm) * pulse, addPaint)
                addPaint.color = (min(160, 60 + c.realm * 14) shl 24) or col
                canvas.drawCircle(px, cy - sz * 0.4f + flyLift, sz * 0.22f * pulse, addPaint)
            }
            if (fly && sp.kind == Kind.SAPIENT && spriteBlend >= 0.8f) {
                val ssz = sz * 0.9f
                val sy0 = cy + flyLift + sz * 0.14f
                canvas.save()
                canvas.rotate(if (c.faceRight) 90f else -90f, px, sy0)
                dst.set(px - ssz / 2, sy0 - ssz / 2, px + ssz / 2, sy0 + ssz / 2)
                canvas.drawBitmap(sprites.item(flyingSword), null, dst, bmpPaint)
                canvas.restore()
            }
            dst.set(px - sz / 2, cy - sz * 0.88f + bob + flyLift - sz * breathe, px + sz / 2, cy + sz * 0.12f + bob + flyLift)
            val previousBitmapAlpha = bmpPaint.alpha
            bmpPaint.alpha = (spriteBlend * 255f).toInt().coerceIn(0, 255)
            val workLean = if (working && !moving) sin(w.time * 5.0 + c.id).toFloat() * 2.2f else 0f
            canvas.save()
            if (workLean != 0f) canvas.rotate(workLean, px, cy + flyLift)
            canvas.drawBitmap(sprites.creature(sp, frame, c.faceRight, if (sp.kind == Kind.MONSTER) 0 else c.id), null, dst, bmpPaint)
            canvas.restore()
            bmpPaint.alpha = previousBitmapAlpha
            if (sp.kind == Kind.SAPIENT && s >= 5f) {
                drawCarry(canvas, w, c, px, cy + flyLift, sz)
                drawTool(canvas, w, c, px, cy + flyLift, sz)
            }
            if (sp.kind == Kind.SAPIENT && spriteBlend >= 0.8f) {
                val k = w.kingdomById(c.kingdomId)
                if (k != null) {
                    fill.color = k.color
                    canvas.drawRect(px - sz * 0.16f, dst.top - 3 * dp, px + sz * 0.16f, dst.top, fill)
                }
            }
            if (c.burning > 0f && spriteBlend >= 0.8f) {
                fill.color = 0xFFFF7A1AL.toInt()
                canvas.drawRect(px - 2 * dp, dst.top - 6 * dp, px + 2 * dp, dst.top - 1 * dp, fill)
            }
            if (c.infected >= 0f && spriteBlend >= 0.8f) {
                fill.color = 0xFF66FF66L.toInt()
                canvas.drawCircle(px, dst.top - 4 * dp, 2.5f * dp, fill)
            }
            if (s >= 5f && c.hp < c.maxHp) {
                fill.color = 0xAA000000.toInt()
                canvas.drawRect(px - sz / 2, dst.bottom + 1, px + sz / 2, dst.bottom + 1 + 3 * dp, fill)
                fill.color = 0xFF3DDC55L.toInt()
                canvas.drawRect(px - sz / 2, dst.bottom + 1, px - sz / 2 + sz * (c.hp / c.maxHp).coerceIn(0f, 1f), dst.bottom + 1 + 3 * dp, fill)
            }
        }
    }

    private fun drawDivineBeings(canvas: Canvas, w: World, s: Float, ox: Float, oy: Float) {
        for (being in GodSystems.beings(w)) {
            if (!being.alive) continue
            val px = ox + being.x * s
            val py = oy + being.y * s
            if (px < -60f * dp || px > width + 60f * dp || py < -60f * dp || py > height + 60f * dp) continue
            val god = being.tier == DivineTier.GOD
            val radius = (if (god) 10f + being.divineRank * 0.55f else if (being.tier == DivineTier.DEMIGOD) 7f else 5f) * dp
            if (s < 2.5f) {
                fill.color = being.color
                canvas.drawCircle(px, py, if (god) 3f * dp else 2f * dp, fill)
                continue
            }
            val pulse = 1f + sin(w.time * 2.2 + being.id).toFloat() * 0.12f
            fill.color = (if (god) 0x553BBAFF else 0x443BBAFF)
            canvas.drawCircle(px, py, radius * 2.1f * pulse, fill)
            stroke.color = being.color
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = (if (god) 2.2f else 1.5f) * dp
            canvas.drawCircle(px, py, radius * pulse, stroke)
            fill.color = being.color
            canvas.drawCircle(px, py, radius * 0.42f, fill)
            if (god) {
                stroke.strokeWidth = 1.4f * dp
                canvas.drawLine(px - radius * 0.72f, py - radius * 1.25f, px, py - radius * 1.75f, stroke)
                canvas.drawLine(px, py - radius * 1.75f, px + radius * 0.72f, py - radius * 1.25f, stroke)
                canvas.drawCircle(px, py - radius * 1.75f, 1.8f * dp, fill)
            }
            stroke.style = Paint.Style.FILL
        }
    }

    private fun drawCarry(canvas: Canvas, w: World, c: Creature, cx: Float, cy: Float, sz: Float) {
        if (c.carry == 0) return
        val u = sz / 16f
        val dir = if (c.faceRight) 1f else -1f
        val sway = sin(w.time * 5.0 + c.id).toFloat() * if (c.act == Act.WORK) 0.055f else 0.025f
        val bx = cx - dir * sz * 0.2f + sway * sz
        val by = cy - sz * 0.5f + abs(sway) * sz * 0.22f
        fill.color = when (c.carry) { 1 -> 0xFF8A5A2AL.toInt(); 2 -> 0xFFE0C040L.toInt(); 3 -> 0xFF8A9AAAL.toInt(); else -> 0xFFC0443AL.toInt() }
        canvas.drawRect(bx - 2.4f * u, by - 1.4f * u, bx + 2.4f * u, by + 1.4f * u, fill)
        fill.color = 0x55FFFFFF
        canvas.drawRect(bx - 2.4f * u, by - 1.4f * u, bx + 2.4f * u, by - 0.4f * u, fill)
    }

    /** Tool in the villager's hand: axe, hoe, pickaxe, hammer, spear or sword. It swings while working. */
    private fun drawTool(canvas: Canvas, w: World, c: Creature, cx: Float, cy: Float, sz: Float) {
        val ch = c.chase
        var code = 0
        if (ch != null && c.isAdult) code = if (c.weapon != 0) c.weapon else c.tool
        else if (c.act == Act.GOTO_WORK || c.act == Act.WORK) code = c.tool
        if (code == 0) return
        val working = c.act == Act.WORK || (ch != null && c.atkCd > 0.2f)
        val ang = if (working) sin(w.time * 10.0 + c.id).toFloat() * 55f else -25f
        val dir = if (c.faceRight) 1f else -1f
        val isz = sz * 0.78f
        canvas.save()
        canvas.translate(cx + dir * sz * 0.17f, cy - sz * 0.22f)
        canvas.scale(dir, 1f)
        canvas.rotate(ang)
        dst.set(-isz * 0.5f, -isz * 0.95f, isz * 0.5f, isz * 0.05f)
        canvas.drawBitmap(sprites.item(code), null, dst, bmpPaint)
        canvas.restore()
    }

    /** Night tint, lit windows and chimney smoke for houses that have someone inside. */
    private fun drawDayNight(canvas: Canvas, w: World, s: Float, ox: Float, oy: Float) {
        val nl = w.nightLevel()
        if (nl > 0.02f && !spatialViewEnabled) {
            fill.color = ((nl * 125).toInt() shl 24) or 0x0A1236
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        }
        if (s < 4f) return
        val occ = HashSet<Int>()
        for (c in w.creatures) if (c.alive && c.inside && c.homeIdx >= 0) occ.add(c.homeIdx)
        for (v in w.villages) for (b in v.buildings) {
            val bt = b.bt
            val cx = ox + (b.x + bt.w / 2f) * s
            val bottom = oy + (b.y + bt.h) * s
            val top = oy + b.y * s
            if (cx < -60 || cx > width + 60 || bottom < -40 || top > height + 80) continue
            val busy = occ.contains(b.y * w.w + b.x)
            val industrial = bt.effect('c') > 0f || bt.arch.startsWith("factory") || bt.arch.startsWith("forge")
            if (busy && bt.housing && nl > 0.1f) {
                fill.color = ((nl * 200).toInt() shl 24) or 0xFFD060
                val wy = bottom - bt.h * s * 0.45f
                canvas.drawRect(cx - bt.w * s * 0.3f, wy, cx - bt.w * s * 0.3f + s * 0.18f, wy + s * 0.2f, fill)
                canvas.drawRect(cx + bt.w * s * 0.18f, wy, cx + bt.w * s * 0.18f + s * 0.18f, wy + s * 0.2f, fill)
            }
            if (bt.cat == "magic" || bt.cat == "cultivation") {
                val col = if (bt.cat == "magic") 0xC888FF else 0x7AF0C8
                addPaint.color = (((0.5f + 0.5f * sin(w.time * 2.0 + b.x).toFloat()) * (60 + nl * 90)).toInt() shl 24) or col
                canvas.drawCircle(cx, bottom - bt.h * s * 0.5f, bt.w * s * 0.65f, addPaint)
            }
            if ((busy && bt.housing) || industrial) {
                val n = if (industrial) 3 else 2
                for (k in 0 until n) {
                    val t = ((w.time * 0.7 + k / n.toDouble() + b.x * 0.37 + b.y * 0.11) % 1.0).toFloat()
                    val px = cx + bt.w * s * 0.28f + sin(t * 6f + b.x).toFloat() * s * 0.08f
                    val py = top + s * 0.1f - t * s * 1.1f
                    fill.color = (((1f - t) * (if (industrial) 170 else 140)).toInt() shl 24) or (if (industrial) 0x9A9A9A else 0xC8C8C8)
                    canvas.drawCircle(px, py, s * 0.1f * (0.7f + t), fill)
                }
            }
        }
    }

    private fun drawBrush(canvas: Canvas) {
        val p = selected ?: return
        if (p.inspect || panelOpen || panelClosing) return

        val target = world ?: return
        val worldPoint = terrainPointAtScreen(paintX, paintY, target) ?: return
        val wx = worldPoint.x
        val wy = worldPoint.y
        val tileX = kotlin.math.floor(wx).toInt()
        val tileY = kotlin.math.floor(wy).toInt()
        val radius = if (p.brush) brushSizes[brushIdx] else 1
        // In the normal top-down view, snap the footprint to the center of the
        // actual target tile so its edges line up with the terrain grid.
        val previewX = if (!spatialViewEnabled) width * 0.5f + (tileX + 0.5f - camX) * zoom else paintX
        val previewY = if (!spatialViewEnabled) height * 0.5f + (tileY + 0.5f - camY) * zoom else paintY

        // Brush-enabled terrain tools use a circular radius in World.paint().
        // Point tools get a one-tile target square instead.
        stroke.color = 0xFF79E7FF.toInt()
        stroke.strokeWidth = 2f * dp
        stroke.style = Paint.Style.STROKE
        val arm = max(7f * dp, min(18f * dp, zoom * 0.38f))
        val diameter = radius * 2 + 1
        val footprint = if (p.brush) {
            val radiusPx = (radius + 0.5f) * zoom
            fill.color = 0x303ACDFF
            canvas.drawCircle(previewX, previewY, radiusPx, fill)
            // Keep a visible locator at whole-world zoom without pretending the
            // affected area is larger than its true tile footprint.
            stroke.color = 0xFF79E7FF.toInt()
            stroke.strokeWidth = 2f * dp
            canvas.drawCircle(previewX, previewY, max(radiusPx, 3.5f * dp), stroke)
            "CIRCLE · $diameter × $diameter TILES"
        } else {
            val half = max(0.5f, zoom * 0.5f)
            rect.set(previewX - half, previewY - half, previewX + half, previewY + half)
            fill.color = 0x303ACDFF
            canvas.drawRect(rect, fill)
            canvas.drawRect(rect, stroke)
            "1 × 1 TILE TARGET"
        }

        // Center mark stays visible over bright and dark biomes.
        stroke.color = 0xFFFFE08A.toInt()
        stroke.strokeWidth = 2.5f * dp
        canvas.drawLine(previewX - arm, previewY, previewX + arm, previewY, stroke)
        canvas.drawLine(previewX, previewY - arm, previewX, previewY + arm, stroke)

        // A compact, readable footprint tag replaces the old free-floating
        // text, which could run off-screen at the edges of the map.
        text.style = Paint.Style.FILL
        text.color = Color.WHITE
        text.textSize = 9.5f * dp
        val label = "${p.name.uppercase()} · X $tileX Y $tileY · $footprint"
        val labelWidth = (text.measureText(label) + 14f * dp).coerceAtMost(width - 12f * dp)
        val labelLeft = (previewX + 14f * dp).coerceIn(6f * dp, width - labelWidth - 6f * dp)
        // Keep the footprint label in the playable world viewport, above the
        // bottom tool palette, even when the target is near the screen edge.
        val labelMaxTop = (barTop - 31f * dp).coerceAtLeast(8f * dp)
        val labelTop = (previewY - 34f * dp).coerceIn(8f * dp, labelMaxTop)
        roundBox(canvas, labelLeft, labelTop, labelLeft + labelWidth, labelTop + 23f * dp,
            0xDD101820.toInt(), 0xFF79E7FF.toInt())
        text.color = Color.WHITE
        val previousTextAlign = text.textAlign
        text.textAlign = Paint.Align.CENTER
        canvas.drawText(label, labelLeft + labelWidth / 2f, labelTop + 15.5f * dp, text)
        text.textAlign = previousTextAlign
    }

    // ------------------------------------------------------------------ HUD
    private fun roundBox(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, border: Int) {
        rect.set(l, t, r, b)
        fill.color = color
        canvas.drawRoundRect(rect, 6 * dp, 6 * dp, fill)
        stroke.color = border; stroke.strokeWidth = 2f * dp
        canvas.drawRoundRect(rect, 6 * dp, 6 * dp, stroke)
    }

    private fun emoji(canvas: Canvas, e: String, cx: Float, cy: Float, size: Float) {
        text.style = Paint.Style.FILL
        text.color = Color.WHITE
        text.textSize = size
        val fm = text.fontMetrics
        canvas.drawText(e, cx, cy - (fm.ascent + fm.descent) / 2f, text)
    }


    /** Small original vector emblems for the divine powers; crisp at phone HUD scale. */
    private fun divineIcon(canvas: Canvas, id: String, cx: Float, cy: Float) {
        val u = dp
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float = 2.2f) {
            stroke.color = color
            stroke.strokeWidth = width * u
            canvas.drawLine(cx + x1 * u, cy + y1 * u, cx + x2 * u, cy + y2 * u, stroke)
        }
        fun orb(x: Float, y: Float, radius: Float, color: Int) {
            fill.color = color
            canvas.drawCircle(cx + x * u, cy + y * u, radius * u, fill)
        }
        when (id) {
            "genesis" -> {
                addPaint.color = 0x5578E6A0
                canvas.drawCircle(cx, cy, 15f * u, addPaint)
                line(0f, 11f, 0f, -4f, 0xFF9BE5A5L.toInt())
                line(0f, 2f, -8f, -5f, 0xFF9BE5A5L.toInt())
                line(0f, -1f, 8f, -9f, 0xFFB6F0A8L.toInt())
                orb(-8f, -5f, 3.5f, 0xFF70C97AL.toInt()); orb(8f, -9f, 4f, 0xFFB4E77AL.toInt())
                orb(0f, -5f, 2.5f, 0xFFFFE8A0L.toInt())
            }
            "worldheart" -> {
                addPaint.color = 0x5558E8B0
                canvas.drawCircle(cx, cy, 15f * u, addPaint)
                stroke.color = 0xFF78E8C8L.toInt(); stroke.strokeWidth = 2f * u
                canvas.drawCircle(cx, cy, 11f * u, stroke)
                orb(0f, 0f, 6f, 0xFF53CFAEL.toInt())
                line(-8f, -3f, -3f, 0f, 0xFFD4FFE9L.toInt()); line(3f, 0f, 8f, 4f, 0xFFD4FFE9L.toInt())
                line(0f, -10f, 0f, -5f, 0xFFD4FFE9L.toInt()); line(0f, 5f, 0f, 10f, 0xFFD4FFE9L.toInt())
            }
            "verdant_bloom" -> {
                line(0f, 12f, 0f, -5f, 0xFF9B6B3BL.toInt(), 3f)
                line(0f, 2f, -8f, -7f, 0xFF80D66FL.toInt(), 3f)
                line(0f, -1f, 8f, -10f, 0xFF80D66FL.toInt(), 3f)
                orb(-9f, -8f, 5f, 0xFF4EAA5BL.toInt()); orb(9f, -11f, 5f, 0xFF78D56CL.toInt())
                orb(0f, -7f, 4f, 0xFFB6EA78L.toInt())
            }
            "celestial_blessing" -> {
                addPaint.color = 0x55FFE7A0
                canvas.drawCircle(cx, cy, 15f * u, addPaint)
                stroke.color = 0xFFFFE7A0L.toInt(); stroke.strokeWidth = 2f * u
                canvas.drawCircle(cx, cy, 8f * u, stroke)
                line(0f, -15f, 0f, -8f, 0xFFFFF2C8L.toInt(), 2.5f)
                line(0f, 8f, 0f, 15f, 0xFFFFF2C8L.toInt(), 2.5f)
                line(-15f, 0f, -8f, 0f, 0xFFFFF2C8L.toInt(), 2.5f)
                line(8f, 0f, 15f, 0f, 0xFFFFF2C8L.toInt(), 2.5f)
                orb(0f, 0f, 4f, 0xFFFFD36AL.toInt())
            }
            "abyssal_rift" -> {
                addPaint.color = 0x663A1C58
                canvas.drawCircle(cx, cy, 15f * u, addPaint)
                fill.color = 0xFF171022L.toInt()
                canvas.drawCircle(cx, cy, 9f * u, fill)
                stroke.color = 0xFFB17AE8L.toInt(); stroke.strokeWidth = 2f * u
                canvas.drawArc(RectF(cx - 13f * u, cy - 9f * u, cx + 13f * u, cy + 9f * u), 200f, 270f, false, stroke)
                orb(-10f, -4f, 1.6f, 0xFFE0B8FFL.toInt()); orb(9f, 5f, 1.3f, 0xFFE0B8FFL.toInt())
            }
            "tide_surge" -> {
                addPaint.color = 0x554A9DE8
                canvas.drawCircle(cx, cy, 15f * u, addPaint)
                for (row in 0..2) {
                    val yy = (row * 6 - 6) * u
                    stroke.color = intArrayOf(0xFFB8E8FFL.toInt(), 0xFF6EB9F0L.toInt(), 0xFF3E83D0L.toInt())[row]
                    stroke.strokeWidth = 2.4f * u
                    val rr = RectF(cx - 13f * u, cy + yy - 4f * u, cx - 1f * u, cy + yy + 4f * u)
                    canvas.drawArc(rr, 190f, 160f, false, stroke)
                    val rr2 = RectF(cx + 1f * u, cy + yy - 4f * u, cx + 13f * u, cy + yy + 4f * u)
                    canvas.drawArc(rr2, 190f, 160f, false, stroke)
                }
            }
            "mountain_ascension" -> {
                line(-14f, 11f, -4f, -7f, 0xFF9A9DAAL.toInt(), 2.5f)
                line(-4f, -7f, 3f, 11f, 0xFFD9E0EAL.toInt(), 2.5f)
                line(0f, 11f, 8f, -12f, 0xFFB7BEC9L.toInt(), 2.5f)
                line(8f, -12f, 15f, 11f, 0xFFE5EDF8L.toInt(), 2.5f)
                line(5f, -4f, 8f, -9f, 0xFFFFFFFFL.toInt(), 2f)
                line(8f, -9f, 11f, -4f, 0xFFFFFFFFL.toInt(), 2f)
            }
            "time_weave" -> {
                stroke.color = 0xFFB7A7F5L.toInt(); stroke.strokeWidth = 2f * u
                canvas.drawCircle(cx, cy, 12f * u, stroke)
                line(0f, 0f, 0f, -8f, 0xFFF1E8FFL.toInt(), 2.5f)
                line(0f, 0f, 7f, 4f, 0xFFF1E8FFL.toInt(), 2.5f)
                line(-8f, -13f, -12f, -9f, 0xFF9D8BFFL.toInt()); line(8f, 13f, 12f, 9f, 0xFF9D8BFFL.toInt())
                orb(0f, 0f, 2f, 0xFFFFD27AL.toInt())
            }
            "elemental_dominion" -> {
                orb(-7f, -7f, 5f, 0xFFE66A4DL.toInt())
                orb(7f, -7f, 5f, 0xFF5C9DDFL.toInt())
                orb(-7f, 7f, 5f, 0xFF68C47AL.toInt())
                orb(7f, 7f, 5f, 0xFFB77AE0L.toInt())
                orb(0f, 0f, 3f, 0xFFFFE6A0L.toInt())
            }
            "starfall" -> {
                line(-12f, -9f, 1f, 4f, 0xFFFFE6A0L.toInt(), 3f)
                line(1f, 4f, 8f, 1f, 0xFFFFC878L.toInt(), 2f)
                orb(-12f, -9f, 3f, 0xFFFFFFFF.toInt())
                orb(9f, -11f, 1.8f, 0xFFFFE6A0L.toInt())
                orb(-2f, -13f, 1.5f, 0xFFFFE6A0L.toInt())
            }
            "storm_crown" -> {
                line(-13f, 5f, -7f, -2f, 0xFF9AD7FFL.toInt())
                line(-7f, -2f, -1f, 5f, 0xFF9AD7FFL.toInt())
                line(-1f, 5f, 5f, -2f, 0xFF9AD7FFL.toInt())
                line(5f, -2f, 12f, 5f, 0xFF9AD7FFL.toInt())
                line(2f, -12f, -2f, -4f, 0xFFFFF2C8L.toInt(), 2.5f)
                line(-2f, -4f, 3f, -4f, 0xFFFFF2C8L.toInt(), 2.5f)
                line(3f, -4f, -1f, 5f, 0xFFFFF2C8L.toInt(), 2.5f)
            }
            "divine_aegis" -> {
                line(0f, -14f, 12f, -8f, 0xFFBDEBFFL.toInt(), 2.5f)
                line(12f, -8f, 9f, 7f, 0xFFBDEBFFL.toInt(), 2.5f)
                line(9f, 7f, 0f, 14f, 0xFFBDEBFFL.toInt(), 2.5f)
                line(0f, 14f, -9f, 7f, 0xFFBDEBFFL.toInt(), 2.5f)
                line(-9f, 7f, -12f, -8f, 0xFFBDEBFFL.toInt(), 2.5f)
                line(-12f, -8f, 0f, -14f, 0xFFBDEBFFL.toInt(), 2.5f)
                line(-5f, 0f, -1f, 4f, 0xFFFFFFFF.toInt())
                line(-1f, 4f, 6f, -5f, 0xFFFFFFFF.toInt())
            }
            "arcane_convergence" -> {
                line(0f, -14f, 10f, -4f, 0xFFB99BFFL.toInt())
                line(10f, -4f, 0f, 14f, 0xFFE7D9FFL.toInt())
                line(0f, 14f, -10f, -4f, 0xFFB99BFFL.toInt())
                line(-10f, -4f, 0f, -14f, 0xFFE7D9FFL.toInt())
                orb(0f, 0f, 4f, 0xFFFFFFFF.toInt())
            }
            "soul_awakening" -> {
                orb(0f, -5f, 5f, 0xFFFFD0EA.toInt())
                line(0f, 1f, 0f, 13f, 0xFFFFA8D8L.toInt(), 2.5f)
                line(0f, 5f, -9f, 12f, 0xFFFFA8D8L.toInt())
                line(0f, 5f, 9f, 12f, 0xFFFFA8D8L.toInt())
                orb(-9f, 12f, 2f, 0xFFFFE7F3.toInt()); orb(9f, 12f, 2f, 0xFFFFE7F3.toInt())
            }
            "great_migration" -> {
                line(-13f, 4f, -5f, -3f, 0xFFB7E58AL.toInt(), 2.5f)
                line(-5f, -3f, 3f, 4f, 0xFFB7E58AL.toInt(), 2.5f)
                line(3f, 4f, 12f, -5f, 0xFFB7E58AL.toInt(), 2.5f)
                orb(-5f, -3f, 2.5f, 0xFFFFFFFF.toInt()); orb(12f, -5f, 2.5f, 0xFFFFFFFF.toInt())
            }
            "tectonic_rift" -> {
                line(-12f, -12f, -4f, -2f, 0xFFFF875FL.toInt(), 3f)
                line(-4f, -2f, 3f, -7f, 0xFFFFC878L.toInt(), 3f)
                line(3f, -7f, 12f, 12f, 0xFFFF875FL.toInt(), 3f)
                line(-4f, -2f, -7f, 9f, 0xFFFFC878L.toInt(), 2f)
                line(3f, -7f, 8f, 4f, 0xFFFFC878L.toInt(), 2f)
            }
            "age_of_miracles" -> {
                stroke.color = 0xFFFFE7A0.toInt(); stroke.strokeWidth = 2f * u
                canvas.drawCircle(cx, cy, 11f * u, stroke)
                for (a in 0..7) {
                    val angle = a * (Math.PI.toFloat() / 4f)
                    line(kotlin.math.cos(angle) * 14f, kotlin.math.sin(angle) * 14f,
                        kotlin.math.cos(angle) * 17f, kotlin.math.sin(angle) * 17f, 0xFFFFE7A0L.toInt(), 1.6f)
                }
                orb(0f, 0f, 3.5f, 0xFFFFFFFF.toInt())
            }
        }
    }

    private fun drawPowerIcon(canvas: Canvas, p: Power, cx: Float, cy: Float) {
        if (p.tab == Tab.DIVINE) { divineIcon(canvas, p.id, cx, cy); return }

        if (p.id.startsWith("spawn:")) {
            val sp = com.luokai.luoworldbox.core.Sp.byKey(p.id.substring(6))
            if (sp != null) {
                val sz = 40f * dp
                dst.set(cx - sz / 2, cy - sz / 2, cx + sz / 2, cy + sz / 2)
                canvas.drawBitmap(sprites.creature(sp, 0, true, 0), null, dst, bmpPaint)
                return
            }
        }
        if (p.tile >= 0) {
            val half = 17f * dp
            val cell = half * 2 / 6
            val base = Tile.COLORS[p.tile]
            for (gy in 0 until 6) for (gx in 0 until 6) {
                val f = 0.86f + ((gx * 7 + gy * 13 + p.tile * 5) % 9) / 9f * 0.28f
                fill.color = TileRender.scale(base, f)
                canvas.drawRect(cx - half + gx * cell, cy - half + gy * cell, cx - half + (gx + 1) * cell + 0.5f, cy - half + (gy + 1) * cell + 0.5f, fill)
            }
            if (p.tile == Tile.FOREST) {
                val sz = 30f * dp
                dst.set(cx - sz / 2, cy - sz / 2 - 2 * dp, cx + sz / 2, cy + sz / 2 - 2 * dp)
                canvas.drawBitmap(sprites.tree(0), null, dst, bmpPaint)
            }
            stroke.color = 0xFF101410L.toInt(); stroke.strokeWidth = 1.5f * dp
            canvas.drawRect(cx - half, cy - half, cx + half, cy + half, stroke)
            return
        }
        emoji(canvas, p.icon, cx, cy, 26 * dp)
    }

    private fun drawMinimapSettlementBoundary(canvas: Canvas, w: World, v: Village) {
        val kingdom = w.kingdomById(v.kingdomId) ?: return
        val count = settlementBoundaryRadii.size
        val radii = settlementBoundaryRadii
        for (i in 0 until count) {
            val angle = i * (6.2831853f / count)
            val dx = cos(angle); val dy = sin(angle)
            var extent = 3.5f
            for (building in v.buildings) {
                val bt = building.bt
                val bx = building.x + bt.w * 0.5f - v.cx
                val by = building.y + bt.h * 0.5f - v.cy
                val half = kotlin.math.sqrt((bt.w * bt.w + bt.h * bt.h).toFloat()) * 0.5f + 1.8f
                val projection = bx * dx + by * dy
                val lateral = kotlin.math.abs(bx * dy - by * dx)
                if (projection > -half && lateral <= half + 2f) extent = max(extent, projection + half)
            }
            for (field in v.fields) {
                val fx = field % w.w + 0.5f - v.cx
                val fy = field / w.w + 0.5f - v.cy
                val projection = fx * dx + fy * dy
                val lateral = kotlin.math.abs(fx * dy - fy * dx)
                if (projection > 0f && lateral < 1.5f) extent = max(extent, projection + 1.2f)
            }
            if (v.site >= 0 && v.siteType >= 0) {
                val bt = Content.BUILDINGS[v.siteType]
                val sx = v.site % w.w + bt.w * 0.5f - v.cx
                val sy = v.site / w.w + bt.h * 0.5f - v.cy
                val projection = sx * dx + sy * dy
                if (projection > 0f && kotlin.math.abs(sx * dy - sy * dx) < 4f) {
                    extent = max(extent, projection + 3f)
                }
            }
            radii[i] = extent.coerceAtMost(52f)
        }

        val boundary = settlementBoundaryPath
        boundary.reset()
        for (i in 0 until count) {
            val angle = i * (6.2831853f / count)
            val mapX = (v.cx + cos(angle) * radii[i]) / w.w
            val mapY = (v.cy + sin(angle) * radii[i]) / w.h
            val px = rect.left + mapX * rect.width()
            val py = rect.top + mapY * rect.height()
            if (i == 0) boundary.moveTo(px, py) else boundary.lineTo(px, py)
        }
        boundary.close()
        fill.color = (kingdom.color and 0x00FFFFFF) or 0x30000000
        canvas.drawPath(boundary, fill)
        stroke.color = (kingdom.color and 0x00FFFFFF) or 0xE0000000.toInt()
        stroke.strokeWidth = 1.15f * dp
        canvas.drawPath(boundary, stroke)
        val x = rect.left + v.cx / w.w * rect.width()
        val y = rect.top + v.cy / w.h * rect.height()
        fill.color = kingdom.color
        canvas.drawCircle(x, y, 1.5f * dp, fill)
    }

    private fun drawMinimap(canvas: Canvas, w: World) {
        miniRect(rect)
        val bmp = bitmap ?: return
        fill.color = 0xAA0A0F1E.toInt()
        canvas.drawRect(rect.left - 3 * dp, rect.top - 3 * dp, rect.right + 3 * dp, rect.bottom + 3 * dp, fill)
        canvas.drawBitmap(bmp, null, rect, bmpPaint)

        // Optional strategic overlays, deliberately limited to settlement-scale data.
        if (minimapLayer != 0) {
            canvas.save()
            canvas.clipRect(rect)
            when (minimapLayer) {
                1 -> {
                    // Show the actual irregular settlement footprint instead of circular map pins.
                    for (v in w.villages) drawMinimapSettlementBoundary(canvas, w, v)
                }
                2 -> {
                    for (v in w.villages) {
                        val x = rect.left + v.cx / w.w * rect.width()
                        val y = rect.top + v.cy / w.h * rect.height()
                        val radius = (2.2f + Math.sqrt(v.pop.coerceAtLeast(0).toDouble()).toFloat() * 0.38f)
                            .coerceIn(2.5f, 8.5f) * dp
                        fill.color = when {
                            v.pop < 20 -> 0xFF4D9DCEL.toInt()
                            v.pop < 55 -> 0xFF63B979L.toInt()
                            v.pop < 110 -> 0xFFE5BD55L.toInt()
                            else -> 0xFFE36C53L.toInt()
                        }
                        canvas.drawCircle(x, y, radius, fill)
                    }
                }
                3 -> {
                    for (v in w.villages) {
                        val x = rect.left + v.cx / w.w * rect.width()
                        val y = rect.top + v.cy / w.h * rect.height()
                        fill.color = when (v.era.coerceIn(0, 11)) {
                            in 0..2 -> 0xFF9B9B86L.toInt()
                            in 3..5 -> 0xFF69A86BL.toInt()
                            in 6..8 -> 0xFF4F9EB7L.toInt()
                            else -> 0xFFB77AE0L.toInt()
                        }
                        canvas.drawCircle(x, y, (2.5f + v.tech * 0.35f).coerceIn(2.5f, 7f) * dp, fill)
                    }
                }
                4 -> {
                    val elementColors = intArrayOf(
                        0xFFE66A4DL.toInt(), 0xFF5C9DDFL.toInt(), 0xFF68C47AL.toInt(),
                        0xFFE8C65AL.toInt(), 0xFFB77AE0L.toInt(), 0xFF67C7C2L.toInt(),
                        0xFFE59B55L.toInt(), 0xFFB9C4D4L.toInt(), 0xFF8A75D6L.toInt()
                    )
                    for (sect in w.sects) {
                        val v = w.villageById(sect.villageId) ?: continue
                        val x = rect.left + v.cx / w.w * rect.width()
                        val y = rect.top + v.cy / w.h * rect.height()
                        stroke.color = elementColors[sect.element.coerceIn(0, elementColors.lastIndex)]
                        stroke.strokeWidth = 1.8f * dp
                        canvas.drawCircle(x, y, 5.5f * dp, stroke)
                        fill.color = stroke.color
                        canvas.drawCircle(x, y, 1.8f * dp, fill)
                    }
                    for (island in w.islands) {
                        val x = rect.left + island.cx / w.w * rect.width()
                        val y = rect.top + island.cy / w.h * rect.height()
                        stroke.color = 0xFFB77AE0L.toInt()
                        stroke.strokeWidth = 1.5f * dp
                        canvas.drawCircle(x, y, 4f * dp, stroke)
                    }
                }
            }
            canvas.restore()
            text.textAlign = Paint.Align.LEFT
            text.textSize = 8f * dp
            text.color = 0xFFFFD27AL.toInt()
            canvas.drawText(minimapLayerName.uppercase(), rect.left, rect.top - 4f * dp, text)
            text.textAlign = Paint.Align.CENTER
        }

        stroke.color = 0xCCFFFFFF.toInt(); stroke.strokeWidth = 1.5f * dp
        canvas.drawRect(rect, stroke)
        val vw = width / zoom / w.w * rect.width()
        val vh = height / zoom / w.h * rect.height()
        val vx = rect.left + (camX / w.w) * rect.width() - vw / 2
        val vy = rect.top + (camY / w.h) * rect.height() - vh / 2
        canvas.save()
        canvas.clipRect(rect)
        stroke.color = 0xFFFFD27AL.toInt()
        canvas.drawRect(vx, vy, vx + vw, vy + vh, stroke)
        canvas.restore()
    }

    private fun drawHud(canvas: Canvas, w: World) {
        if (showMini) drawMinimap(canvas, w)
        if (frame % 30 == 1) {
            var a = 0; var b = 0
            for (c in w.creatures) if (c.alive) { if (c.sp.kind == Kind.SAPIENT) a++ else b++ }
            popCache = a; mobCache = b
        }
        // status
        val climate = WorldClimateSystems.sampleAt(w, camX.toInt(), camY.toInt())
        val line1 = (if (w.nightLevel() > 0.5f) "🌙 " else "☀ ") + "${w.age.name}  •  Year ${w.year}  •  ${w.monthName}  •  ${climate.season.displayName}  •  ${w.moonsLeft} moons left"
        val sel = selected
        val line2 = "Pop $popCache   Mobs $mobCache   " + (if (sel != null) "${sel.name}" else "Move mode") +
            "   X ${camX.toInt()} Y ${camY.toInt()}" +
            (if (paused || appPaused || panelOpen || panelClosing) "   ⏸ PAUSED" else "") + "   ×${speeds[speedIdx] / 4}"
        text.textSize = 12f * dp
        val tw = max(text.measureText(line1), text.measureText(line2)) + 20 * dp
        roundBox(canvas, width / 2f - tw / 2, barTop - 46 * dp, width / 2f + tw / 2, barTop - 6 * dp, 0xAA101418.toInt(), 0x55FFFFFF)
        text.style = Paint.Style.FILL
        text.color = 0xFFE46A50.toInt()
        canvas.drawText(line1, width / 2f, barTop - 29 * dp, text)
        text.color = 0xFFF3F5F6.toInt()
        canvas.drawText(line2, width / 2f, barTop - 12 * dp, text)

        // Compact notification cards: unobtrusive, readable, and consistent with LuoUI.
        text.textAlign = Paint.Align.LEFT
        val noticeWidth = min(width * 0.68f, 340f * dp)
        val noticeHeight = 38f * dp
        for (i in 0 until min(3, toasts.size)) {
            val index = toasts.lastIndex - i
            if (index < 0) continue
            val alpha = (min(1f, toastLife[index]) * 255f).toInt().coerceIn(80, 255)
            val left = 14f * dp
            val top = 76f * dp + i * (noticeHeight + 6f * dp)
            val card = RectF(left, top, left + noticeWidth, top + noticeHeight)
            fill.color = (alpha shl 24) or 0x001C2027
            canvas.drawRoundRect(card, 9f * dp, 9f * dp, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 1f * dp
            stroke.color = (alpha shl 24) or 0x00555E69
            canvas.drawRoundRect(card, 9f * dp, 9f * dp, stroke)
            fill.color = (alpha shl 24) or 0x00C6A66B
            canvas.drawRoundRect(left + 1f * dp, top + 8f * dp, left + 3f * dp, top + noticeHeight - 8f * dp, 2f * dp, 2f * dp, fill)
            text.textSize = 11f * dp
            text.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            text.color = (alpha shl 24) or 0x00F0F1F4
            canvas.drawText(fitPanelSingleLine(toasts[index], noticeWidth - 28f * dp), left + 12f * dp, top + 23f * dp, text)
        }
        text.typeface = android.graphics.Typeface.DEFAULT
        text.textAlign = Paint.Align.CENTER

        // top buttons
        menuRect(rect)
        roundBox(canvas, rect.left, rect.top, rect.right, rect.bottom, 0xFF202D37.toInt(), 0xFF66747D.toInt())
        emoji(canvas, "☰", rect.centerX(), rect.centerY(), 24 * dp)
        brushRect(rect)
        roundBox(canvas, rect.left, rect.top, rect.right, rect.bottom, 0xFF202D37.toInt(), 0xFF66747D.toInt())
        fill.color = 0xFFE46A50.toInt()
        val brushPreview = min(18f * dp, (brushSizes[brushIdx] + 0.5f) * 2.2f * dp)
        canvas.drawCircle(rect.centerX(), rect.centerY(), brushPreview, fill)
        text.textSize = 9f * dp
        text.color = Color.WHITE
        canvas.drawText("R${brushSizes[brushIdx]}", rect.centerX(), rect.bottom - 5f * dp, text)

        // Keep the top HUD focused on world tools; no 3D/4D mode switches.
        // Dimensional editor controls are intentionally not part of the world HUD.

        // bar
        roundBox(canvas, 0f, barTop, width.toFloat(), height.toFloat() + 10 * dp, 0xFF17212AL.toInt(), 0xFF2C3B46L.toInt())
        val tabs = Tab.values()
        val tabW = (width - 2 * pad) / tabs.size
        val indicatorTarget = tab.ordinal.toFloat()
        tabIndicatorPosition += (indicatorTarget - tabIndicatorPosition) * (frameDt * 14f).coerceIn(0f, 1f)
        for (i in tabs.indices) {
            val on = tabs[i] == tab
            val left = pad + i * tabW + 2 * dp
            val right = pad + (i + 1) * tabW - 2 * dp
            val center = pad + (i + 0.5f) * tabW
            roundBox(canvas, left, barTop + 2 * dp, right, barTop + tabH,
                if (on) 0xFFB94D3E.toInt() else 0xFF202D37.toInt(),
                if (on) 0xFFFF8A68.toInt() else 0xFF53636E.toInt())
            emoji(canvas, tabs[i].icon, center, barTop + 15.5f * dp, 16f * dp)
            val shortTitle = when (tabs[i]) {
                Tab.SHAPING -> "LAND"
                Tab.LIFE -> "LIFE"
                Tab.CREATURES -> "BEAST"
                Tab.NATURE -> "NATURE"
                Tab.DESTRUCTION -> "CHAOS"
                Tab.OTHER -> "TOOLS"
                Tab.CIVIL -> "CIVIL"
                Tab.DIVINE -> "GODS"
            }
            text.textSize = (if (tabW < 42f * dp) 6.4f else 7.2f) * dp
            text.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            text.color = if (on) 0xFFF3F5F6.toInt() else 0xFFB5C0C7.toInt()
            canvas.drawText(shortTitle, center, barTop + 34f * dp, text)
        }
        text.typeface = android.graphics.Typeface.DEFAULT
        val indicatorLeft = pad + tabIndicatorPosition * tabW + 10f * dp
        fill.color = 0xFFE46A50.toInt()
        canvas.drawRoundRect(indicatorLeft, barTop + tabH - 3f * dp,
            indicatorLeft + tabW - 20f * dp, barTop + tabH - 1f * dp, 1.5f * dp, 1.5f * dp, fill)
        val y0 = barTop + tabH + pad
        val y1 = y0 + btn + gap
        // Separate undo and redo controls so terrain edits are recoverable in both directions.
        roundBox(canvas, pad, y0, pad + btn, y0 + btn,
            if (undoCount > 0) 0xFF2C3B46.toInt() else 0xFF202D37.toInt(),
            if (undoCount > 0) 0xFF80B99A.toInt() else 0xFF66747D.toInt())
        emoji(canvas, "↶", pad + btn / 2, y0 + btn / 2, 25 * dp)
        roundBox(canvas, pad, y1, pad + btn, y1 + btn,
            if (redoCount > 0) 0xFF2C3B46.toInt() else 0xFF202D37.toInt(),
            if (redoCount > 0) 0xFF80B99A.toInt() else 0xFF66747D.toInt())
        emoji(canvas, "↷", pad + btn / 2, y1 + btn / 2, 25 * dp)
        val bx = pad + btn + gap
        roundBox(canvas, bx, y0, bx + btn, y0 + btn, 0xFF202D37.toInt(), if (paused) 0xFFE46A50.toInt() else 0xFF66747D.toInt())
        emoji(canvas, if (paused) "▶" else "⏸", bx + btn / 2, y0 + btn / 2, 24 * dp)
        roundBox(canvas, bx, y1, bx + btn, y1 + btn, 0xFF202D37.toInt(), 0xFF66747D.toInt())
        emoji(canvas, "⏳", bx + btn / 2, y1 + btn / 2 - 5 * dp, 20 * dp)
        text.textSize = 11f * dp; text.color = 0xFFE46A50.toInt()
        canvas.drawText("×${speeds[speedIdx] / 4}", bx + btn / 2, y1 + btn - 6 * dp, text)

        // powers (clipped)
        canvas.save()
        canvas.clipRect(powerX0 - gap, barTop + tabH, width.toFloat(), height.toFloat())
        val list = tabPowers()
        for (i in list.indices) {
            val col = i / 2
            val row = i % 2
            val x = powerX0 + col * (btn + gap) - scrollX
            if (x > width || x + btn < powerX0 - gap) continue
            val y = if (row == 0) y0 else y1
            val on = sel?.id == list[i].id
            roundBox(canvas, x, y, x + btn, y + btn,
                if (on) 0xFF2C3B46.toInt() else 0xFF202D37.toInt(),
                if (on) 0xFFE46A50.toInt() else 0xFF66747D.toInt())
            // WorldBox-inspired power tiles: illustrated glyphs on compact raised
            // slate buttons. Names remain available in the selected-tool status line.
            fill.color = if (on) 0xFF394A55.toInt() else 0xFF263640.toInt()
            canvas.drawRoundRect(x + 2f * dp, y + 2f * dp, x + btn - 2f * dp,
                y + 5f * dp, 5f * dp, 5f * dp, fill)
            drawPowerIcon(canvas, list[i], x + btn / 2, y + btn / 2)
            if (on) {
                fill.color = 0xFFFF8A68.toInt()
                canvas.drawCircle(x + btn - 5f * dp, y + 5f * dp, 3.2f * dp, fill)
                stroke.color = 0xFFFF8A68.toInt()
                stroke.strokeWidth = 1.6f * dp
                canvas.drawRoundRect(x + 1.5f * dp, y + 1.5f * dp, x + btn - 1.5f * dp,
                    y + btn - 1.5f * dp, 7f * dp, 7f * dp, stroke)
            }
        }
        canvas.restore()
        // tab title toast
        text.textSize = 13f * dp
        text.style = Paint.Style.STROKE; text.strokeWidth = 3f * dp; text.color = 0xFF000000L.toInt()
        canvas.drawText(tab.title, width / 2f, barTop - 52 * dp, text)
        text.style = Paint.Style.FILL; text.color = 0xFFE46A50.toInt()
        canvas.drawText(tab.title, width / 2f, barTop - 52 * dp, text)
    }

    private fun dimensionalActionAt(x: Float, y: Float): String = ""

    private fun handleDimensionalAction(w: World, action: String) {
        when (action) {
            "toggle" -> {
                dimensionalView = !dimensionalView
                if (!dimensionalView) { dimensionalCreate = false; dimensionalMove = false; dimensionalBlock = false; dimensionalErase = false; dimensionalRotate = false; dimensionalHarvest = false }
            }
            "create" -> { dimensionalCreate = !dimensionalCreate; dimensionalMove = false; dimensionalBlock = false; dimensionalErase = false; dimensionalRotate = false; dimensionalHarvest = false }
            "move" -> { dimensionalMove = !dimensionalMove; dimensionalCreate = false; dimensionalBlock = false; dimensionalErase = false; dimensionalRotate = false; dimensionalHarvest = false }
            "block" -> { dimensionalBlock = !dimensionalBlock; dimensionalCreate = false; dimensionalMove = false; dimensionalErase = false; dimensionalRotate = false; dimensionalHarvest = false }
            "erase" -> { dimensionalErase = !dimensionalErase; dimensionalCreate = false; dimensionalMove = false; dimensionalBlock = false; dimensionalRotate = false; dimensionalHarvest = false }
            "rotate" -> { dimensionalRotate = !dimensionalRotate; dimensionalCreate = false; dimensionalMove = false; dimensionalBlock = false; dimensionalErase = false; dimensionalHarvest = false }
            "harvest" -> { dimensionalHarvest = !dimensionalHarvest; dimensionalCreate = false; dimensionalMove = false; dimensionalBlock = false; dimensionalErase = false; dimensionalRotate = false }
            else -> cmds.add(Runnable {
                if (world !== w) return@Runnable
                when (action) {
                    "z-minus" -> if (dimensionalMove && selectedDimensionalId >= 0)
                        DimensionalSystems.moveStructureZ(w, selectedDimensionalId, -1f)
                    else DimensionalSystems.moveObserverZ(w, -1f)
                    "z-plus" -> if (dimensionalMove && selectedDimensionalId >= 0)
                        DimensionalSystems.moveStructureZ(w, selectedDimensionalId, 1f)
                    else DimensionalSystems.moveObserverZ(w, 1f)
                    "w-minus" -> if (dimensionalMove && selectedDimensionalId >= 0)
                        DimensionalSystems.moveStructureW(w, selectedDimensionalId, -1f)
                    else DimensionalSystems.moveObserver(w, -1f)
                    "w-plus" -> if (dimensionalMove && selectedDimensionalId >= 0)
                        DimensionalSystems.moveStructureW(w, selectedDimensionalId, 1f)
                    else DimensionalSystems.moveObserver(w, 1f)
                    "delete" -> if (selectedDimensionalId >= 0 && DimensionalSystems.delete(w, selectedDimensionalId)) {
                        toasts.add("Deleted dimensional structure #" + selectedDimensionalId)
                        toastLife.add(3f)
                        selectedDimensionalId = -1
                    }
                    "enter" -> {
                        if (selectedDimensionalId >= 0 && DimensionalSystems.enterGate(w, selectedDimensionalId)) {
                            val state = DimensionalSystems.state(w)
                            toasts.add("Gate transit • Z=" + "%.1f".format(state.observerZ) + " W=" + "%.1f".format(state.observerW))
                        } else toasts.add("Select a W-Gate first")
                        toastLife.add(4f)
                    }
                    "life" -> {
                        val state = DimensionalSystems.state(w)
                        val form = DimensionalSystems.spawnLifeForm(w, camX, camY, state.observerZ, state.observerW)
                        toasts.add(if (form == null) "4D ecology population limit reached" else "Life emerged: " + form.species)
                        toastLife.add(4f)
                    }
                    "tend" -> {
                        val tended = selectedDimensionalId >= 0 && DimensionalSystems.tendWorldSeed(w, selectedDimensionalId)
                        toasts.add(if (tended) "World Seed tended · one 4D resource consumed" else "Harvest the matching local 4D resource first")
                        toastLife.add(4f)
                    }
                }
            })
        }
    }

    private fun harvestDimensionalResourceAt(sx: Float, sy: Float) {
        val target = world ?: return
        val worldPoint = worldAtScreen(sx, sy)
        val wx = worldPoint.x
        val wy = worldPoint.y
        cmds.add(Runnable {
            if (world !== target) return@Runnable
            // Dimensional state is owned by the simulation thread; read it here rather
            // than touching the per-world state map from Android's input thread.
            val state = DimensionalSystems.state(target)
            val result = DimensionalSystems.harvestResource(
                target, wx, wy, state.observerZ, state.observerW
            )
            if (result == null) toasts.add("Dimensional resource capacity reached")
            else toasts.add("Harvested " + result.cell.material + " • " + result.biome.title)
            toastLife.add(4f)
            if (toasts.size > 5) { toasts.removeAt(0); toastLife.removeAt(0) }
        })
    }

    private fun createDimensionalObjectAt(sx: Float, sy: Float) {
        val target = world ?: return
        val worldPoint = worldAtScreen(sx, sy)
        val wx = worldPoint.x
        val wy = worldPoint.y
        cmds.add(Runnable {
            if (world !== target) return@Runnable
            val item = DimensionalSystems.create(target, wx, wy, DimensionalSystems.state(target).observerZ)
            if (item == null) {
                ui.post { host.showInfo("Dimensional construction limit", "This world has reached its current limit of 2,000 authored dimensional structures.") }
            } else {
                selectedDimensionalId = item.id
                toasts.add("Created " + item.name + " at W=" + "%.1f".format(item.w))
                toastLife.add(4f)
                if (toasts.size > 5) { toasts.removeAt(0); toastLife.removeAt(0) }
            }
        })
    }

    private fun moveSelectedDimensionalObjectTo(sx: Float, sy: Float) {
        val target = world ?: return
        val worldPoint = worldAtScreen(sx, sy)
        val wx = worldPoint.x
        val wy = worldPoint.y
        val id = selectedDimensionalId
        cmds.add(Runnable {
            if (world !== target) return@Runnable
            if (DimensionalSystems.moveTo(target, id, wx, wy)) {
                toasts.add("Moved 4D structure #" + id)
                toastLife.add(3f)
                if (toasts.size > 5) { toasts.removeAt(0); toastLife.removeAt(0) }
            }
        })
    }

    private fun placeDimensionalCellAt(sx: Float, sy: Float) {
        val target = world ?: return
        val worldPoint = worldAtScreen(sx, sy)
        val wx = worldPoint.x
        val wy = worldPoint.y
        cmds.add(Runnable {
            if (world !== target) return@Runnable
            val state = DimensionalSystems.state(target)
            val cell = DimensionalSystems.placeCell(target, wx, wy, state.observerZ, state.observerW)
            if (cell == null) {
                ui.post { host.showInfo("Hypervoxel limit", "This world has reached its current limit of 10,000 authored four-dimensional cells.") }
            } else {
                toasts.add(cell.material + " placed at Z=" + cell.z + " W=" + cell.w)
                toastLife.add(2.5f)
                if (toasts.size > 5) { toasts.removeAt(0); toastLife.removeAt(0) }
            }
        })
    }

    private fun eraseDimensionalCellAt(sx: Float, sy: Float) {
        val target = world ?: return
        val worldPoint = worldAtScreen(sx, sy)
        val wx = worldPoint.x
        val wy = worldPoint.y
        cmds.add(Runnable {
            if (world !== target) return@Runnable
            val state = DimensionalSystems.state(target)
            if (DimensionalSystems.removeCell(target, wx, wy, state.observerZ, state.observerW)) {
                toasts.add("Removed hypervoxel")
                toastLife.add(2f)
                if (toasts.size > 5) { toasts.removeAt(0); toastLife.removeAt(0) }
            }
        })
    }

    private fun applyPendingDimensionalRotation(w: World) {
        var dx = 0f; var dy = 0f; var dz = 0f
        var dxy = 0f; var dxz = 0f; var dyz = 0f
        synchronized(dimensionalRotationLock) {
            dx = pendingRotationXW; dy = pendingRotationYW; dz = pendingRotationZW
            dxy = pendingRotationXY; dxz = pendingRotationXZ; dyz = pendingRotationYZ
            pendingRotationXW = 0f; pendingRotationYW = 0f; pendingRotationZW = 0f
            pendingRotationXY = 0f; pendingRotationXZ = 0f; pendingRotationYZ = 0f
        }
        if (dx != 0f || dy != 0f || dz != 0f || dxy != 0f || dxz != 0f || dyz != 0f)
            DimensionalSystems.rotateCamera(w, dx, dy, dz, dxy, dxz, dyz)
    }

    /**
     * Inspector panels use a right-side dock on landscape screens and a safe,
     * nearly full-width sheet on portrait phones. All content remains clipped
     * to this viewport, so long dossiers scroll without escaping the display.
     */
    private fun panelRect(): RectF {
        val top = max(18f * dp, height * 0.035f)
        val bottom = min(height - 18f * dp, height * 0.965f)
        val base = if (width > height) {
            val panelWidth = min(width * 0.88f, max(280f * dp, width * 0.48f))
            RectF(width - panelWidth - 12f * dp, top, width - 12f * dp, bottom)
        } else {
            RectF(width * 0.035f, max(48f * dp, height * 0.075f),
                width * 0.965f, min(height - 32f * dp, height * 0.94f))
        }
        val slide = (1f - panelTransition.coerceIn(0f, 1f)) * (base.width() + 20f * dp)
        return RectF(base.left + slide, base.top, base.right + slide, base.bottom)
    }

    private fun wrapPanelLines(body: String, maxWidth: Float): List<String> {
        text.textSize = 12.5f * dp
        val result = ArrayList<String>()
        for (raw in body.split('\n')) {
            if (raw.isEmpty()) { result.add(""); continue }
            var remaining = raw
            while (remaining.isNotEmpty()) {
                val count = text.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
                var end = count
                if (count < remaining.length) {
                    val space = remaining.lastIndexOf(' ', count - 1)
                    if (space > 0) end = space
                }
                result.add(remaining.substring(0, end).trimEnd())
                remaining = remaining.substring(end).trimStart()
            }
        }
        return result
    }

    /** Truncate header text by measured pixel width, not an arbitrary character count. */
    private fun fitPanelSingleLine(value: String, maxWidth: Float): String {
        if (value.isEmpty() || maxWidth <= 0f) return ""
        if (text.measureText(value) <= maxWidth) return value
        val ellipsis = "…"
        val prefixLimit = (maxWidth - text.measureText(ellipsis)).coerceAtLeast(0f)
        var count = text.breakText(value, true, prefixLimit, null).coerceIn(0, value.length)
        // Never leave a dangling UTF-16 high surrogate at the end of a truncated label.
        if (count > 0 && count < value.length && Character.isHighSurrogate(value[count - 1])) count--
        return value.substring(0, count).trimEnd() + ellipsis
    }


    private fun drawCreatureInspectionPanel(canvas: Canvas, p: RectF, body: RectF, c: Creature) {
        val tabIcons = arrayOf("◈", "⌛", "⚑", "✧", "♡")
        val rail = RectF(body.left + 4f * dp, body.top + 5f * dp, body.left + 42f * dp, body.bottom - 5f * dp)
        fill.color = 0xFF202D37.toInt()
        canvas.drawRoundRect(rail, 6f * dp, 6f * dp, fill)

        val statusCard = RectF(body.left + 49f * dp, body.top + 5f * dp, body.right - 5f * dp, body.top + 39f * dp)
        fill.color = 0xFF2C3B46.toInt()
        canvas.drawRoundRect(statusCard, 5f * dp, 5f * dp, fill)
        text.textAlign = Paint.Align.LEFT
        text.typeface = android.graphics.Typeface.DEFAULT_BOLD
        text.textSize = 9f * dp
        text.color = 0xFFE46A50.toInt()
        canvas.drawText("STATUSES", statusCard.left + 6f * dp, statusCard.top + 10f * dp, text)
        val healthRatio = (c.hp / c.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val statuses = listOf(
            if (healthRatio < 0.5f) "♥ Wounded" else "♥ Healthy",
            when {
                c.burning > 0f -> "🔥 Burning"
                c.infected >= 0f -> "☣ Infected"
                c.frozen > 0f -> "❄ Frozen"
                c.mad > 0f -> "☠ Mad"
                else -> "✦ Stable"
            },
            if (c.sleeping) "☾ Sleeping" else if (c.fleeing) "↗ Fleeing" else if (c.inside) "⌂ Sheltered" else "• Active",
            if (c.meditating) "✧ Meditating" else if (c.realm > 0) "✦ Cultivator" else "♙ Mortal",
            if (c.divineBlessings != 0L || c.divinePatronId >= 0) "✧ Blessed" else "◇ Unblessed"
        )
        val statusW = (statusCard.width() - 14f * dp) / statuses.size
        for (i in statuses.indices) {
            val x = statusCard.left + 7f * dp + i * statusW
            text.textSize = 8f * dp
            val alert = i == 0 && healthRatio < 0.5f || i == 1 && (c.burning > 0f || c.infected >= 0f || c.frozen > 0f || c.mad > 0f)
            text.color = if (alert) 0xFFD66B68.toInt() else 0xFF80B99A.toInt()
            canvas.drawText(fitPanelSingleLine(statuses[i], statusW - 3f * dp), x, statusCard.top + 27f * dp, text)
        }
        val inventoryCard = RectF(body.left + 49f * dp, body.top + 43f * dp, body.right - 5f * dp, body.top + 78f * dp)
        fill.color = 0xFF2C3B46.toInt()
        canvas.drawRoundRect(inventoryCard, 5f * dp, 5f * dp, fill)
        text.textSize = 8f * dp
        text.color = 0xFFE46A50.toInt()
        canvas.drawText("INVENTORY", inventoryCard.left + 6f * dp, inventoryCard.top + 10f * dp, text)
        val inventory = listOf(
            "⚔ " + if (c.weapon != 0) Items.describe(c.weapon) else "Empty",
            "🛡 " + if (c.armor != 0) Items.describe(c.armor) else "Empty",
            "⛏ " + if (c.tool != 0) Items.describe(c.tool) else "Empty",
            "🎒 " + if (c.carry != 0) Items.describe(c.carry) + " ×" + c.carryN else "Empty"
        )
        val inventoryW = (inventoryCard.width() - 14f * dp) / 4f
        for (i in inventory.indices) {
            val x = inventoryCard.left + 7f * dp + i * inventoryW
            text.textSize = 8.5f * dp
            text.color = 0xFFF3F5F6.toInt()
            canvas.drawText(fitPanelSingleLine(inventory[i], inventoryW - 4f * dp), x, inventoryCard.top + 27f * dp, text)
        }

        for (i in tabIcons.indices) {
            val top = rail.top + 6f * dp + i * 39f * dp
            val r = RectF(rail.left + 4f * dp, top, rail.right - 4f * dp, top + 33f * dp)
            fill.color = if (i == panelCreatureTab) 0xFF2C3B46.toInt() else 0xFF202D37.toInt()
            canvas.drawRoundRect(r, 5f * dp, 5f * dp, fill)
            stroke.color = if (i == panelCreatureTab) 0xFFE46A50.toInt() else 0xFF66747D.toInt()
            stroke.strokeWidth = if (i == panelCreatureTab) 1.4f * dp else 0.8f * dp
            canvas.drawRoundRect(r, 5f * dp, 5f * dp, stroke)
            text.textAlign = Paint.Align.CENTER
            text.typeface = android.graphics.Typeface.DEFAULT_BOLD
            text.textSize = 16f * dp
            text.color = if (i == panelCreatureTab) 0xFFE46A50.toInt() else 0xFFB5C0C7.toInt()
            canvas.drawText(tabIcons[i], r.centerX(), r.centerY() + 5f * dp, text)
        }
        val content = RectF(body.left + 49f * dp, body.top + 84f * dp,
            body.right - 5f * dp, body.bottom - 5f * dp)
        fill.color = 0xFF17212A.toInt()
        canvas.drawRoundRect(content, 7f * dp, 7f * dp, fill)

        // Build the selected page from live simulation records, then render it in a clipped scroll region.
        val rows = ArrayList<Triple<String, String, String>>()
        fun addSection(title: String, values: List<Pair<String, String>>) {
            rows.add(Triple(title, "", ""))
            values.forEach { rows.add(Triple("", it.first, it.second)) }
        }
        val w = world
        val village = w?.villageById(c.villageId)
        val kingdom = w?.kingdomById(c.kingdomId)
        val person = w?.let { MetaSystems.person(it, c.id) }
        val family = if (w != null && person != null) MetaSystems.family(w, person.familyId) else null
        val identity = w?.let { IdentitySystems.person(it, c.id) }
        val currentTask = when {
            c.sleeping -> "Sleeping"
            c.chase != null -> "Fighting"
            c.meditating -> "Meditating"
            c.act == Act.WORK -> when (c.job) {
                Job.WOOD -> "Chopping wood"; Job.FARM -> "Farming"; Job.MINE -> "Mining"
                Job.BUILD -> "Building"; Job.HUNT -> "Hunting"; Job.SMITH -> "Smithing"
                Job.SCHOLAR -> "Studying"; Job.SOLDIER -> "On duty"; Job.MERCHANT -> "Trading"
                Job.PRIEST -> "Praying"; Job.MAGE -> "Casting"; Job.CULTIVATOR -> "Cultivating"
                else -> "Working"
            }
            c.act == Act.GOTO_WORK -> "Going to work"
            c.act == Act.RETURN -> "Returning home"
            c.inside -> "At home"
            else -> "Wandering"
        }
        when (panelCreatureTab) {
            0 -> {
                addSection("VITALS", listOf(
                    "Health" to "${c.hp.toInt()} / ${c.maxHp.toInt()}",
                    "Age" to "${c.age.toInt()} years",
                    "Species" to c.sp.name,
                    "Sex" to if (c.male) "Male" else "Female",
                    "Hunger" to "${(c.hunger.coerceIn(0f, 1f) * 100).toInt()}%",
                    "Current task" to when {
                        c.sleeping -> "Sleeping"
                        c.chase != null -> "Fighting"
                        c.meditating -> "Meditating"
                        c.act == Act.WORK -> when (c.job) {
                            Job.WOOD -> "Chopping wood"; Job.FARM -> "Farming"; Job.MINE -> "Mining"
                            Job.BUILD -> "Building"; Job.HUNT -> "Hunting"; Job.SMITH -> "Smithing"
                            Job.SCHOLAR -> "Studying"; Job.SOLDIER -> "On duty"; Job.MERCHANT -> "Trading"
                            Job.PRIEST -> "Praying"; Job.MAGE -> "Casting"; Job.CULTIVATOR -> "Cultivating"
                            else -> "Working"
                        }
                        c.act == Act.GOTO_WORK -> "Going to work"
                        c.act == Act.RETURN -> "Returning home"
                        c.inside -> "At home"
                        else -> "Wandering"
                    }
                ))
                addSection("COMBAT & ATTRIBUTES", listOf(
                    "Kills" to c.kills.toString(),
                    "Shield" to c.shield.toInt().toString(),
                    "Attack" to (if (c.weapon != 0) Items.describe(c.weapon) else "Natural"),
                    "Tool" to (if (c.tool != 0) Items.describe(c.tool) else "None"),
                    "Armour" to (if (c.armor != 0) Items.describe(c.armor) else "None"),
                    "Position" to "${c.x.toInt()}, ${c.y.toInt()}"
                ))
                addSection("WORLD & HOME", listOf(
                    "Village" to (village?.name ?: "Wilderness"),
                    "Kingdom" to (kingdom?.name ?: "Unaligned"),
                    "Job" to (if (c.isAdult) Job.NAMES[c.job.coerceIn(0, Job.NAMES.lastIndex)] else "Growing")
                ))
            }
            1 -> {
                addSection("GENERAL INFORMATION", listOf(
                    "Birthday" to (person?.bornYear?.let { "Year $it" } ?: "Not recorded"),
                    "Task" to currentTask,
                    "Age" to "${c.age.toInt()} years",
                    "Generation" to (person?.generation?.toString() ?: "Not recorded"),
                    "Sex" to if (c.male) "Male" else "Female",
                    "Species" to c.sp.name,
                    "Family" to (family?.name ?: "Not recorded"),
                    "Family births" to (family?.births?.toString() ?: "—"),
                    "Family deaths" to (family?.deaths?.toString() ?: "—"),
                    "Mass" to "${c.massKg.toInt()} kg"
                ))
                val mother = if (w != null) w.creatures.firstOrNull { it.id == person?.motherId } else null
                val father = if (w != null) w.creatures.firstOrNull { it.id == person?.fatherId } else null
                addSection("PARENTS", listOf(
                    "Mother" to (mother?.name?.ifBlank { mother.sp.name } ?: "Not recorded"),
                    "Father" to (father?.name?.ifBlank { father.sp.name } ?: "Not recorded")
                ))
            }
            2 -> {
                addSection("METAS", listOf(
                    "Home village" to (village?.name ?: "No settlement"),
                    "Kingdom" to (kingdom?.name ?: "No kingdom"),
                    "Alliance" to (if (w != null && kingdom != null) PoliticsSystems.alliances(w).firstOrNull { it.dissolvedYear < 0 && kingdom.id in it.memberIds }?.name ?: "No alliance" else "—"),
                    "Culture" to (identity?.let { IdentitySystems.group(w!!, it.cultureId)?.name } ?: "Unassigned"),
                    "Language" to (identity?.let { IdentitySystems.group(w!!, it.languageId)?.name } ?: "Unassigned"),
                    "Religion" to (identity?.let { IdentitySystems.group(w!!, it.religionId)?.name } ?: "Unassigned"),
                    "Subspecies" to (w?.let { SubspeciesSystems.groupForCreature(it, c.id)?.name } ?: c.sp.name),
                    "Adaptation" to (w?.let { SubspeciesSystems.groupForCreature(it, c.id)?.let { group ->
                        (group.adaptationStrength * 100f).toInt().toString() + "% · " +
                            if (group.terrainId >= 0) SubspeciesSystems.terrainName(group.terrainId) else "General habitat"
                    } } ?: "Unrecorded"),
                    "Sect" to (w?.sects?.firstOrNull { it.id == c.sectId }?.name ?: "None")
                ))
                addSection("HOME VILLAGE", listOf(
                    "Population" to (village?.pop?.toString() ?: "—"),
                    "Food" to (village?.food?.toInt()?.toString() ?: "—"),
                    "Buildings" to (village?.buildings?.size?.toString() ?: "—"),
                    "Houses" to (village?.houses?.size?.toString() ?: "—"),
                    "Wood" to (village?.wood?.toString() ?: "—"),
                    "Stone" to (village?.stone?.toString() ?: "—"),
                    "Metal" to (village?.metal?.toString() ?: "—"),
                    "Gold" to (village?.gold?.toString() ?: "—"),
                    "Known technologies" to (village?.techCount()?.toString() ?: "—"),
                    "Era" to (village?.let { Content.ERAS[it.era.coerceIn(0, Content.ERAS.lastIndex)].name } ?: "—"),
                    "Housing capacity" to (village?.capacity?.toString() ?: "—"),
                    "Workers" to (village?.jobCount?.sum()?.toString() ?: "—"),
                    "Researching" to (village?.curTech?.takeIf { it in Content.TECHS.indices }?.let { Content.TECHS[it].name } ?: "Idle"),
                    "Research progress" to (village?.let { v ->
                        if (v.curTech in Content.TECHS.indices) (v.research / Content.TECHS[v.curTech].cost * 100f).toInt().coerceIn(0, 100).toString() + "%"
                        else "—"
                    } ?: "—")
                ))
            }
            3 -> {
                addSection("MAGIC & CULTIVATION", listOf(
                    "Talent" to "${(c.talent * 100).toInt()}%",
                    "Element" to (if (c.element >= 0) Content.ELEMENTS[c.element.coerceIn(0, 8)] else "None"),
                    "Mana" to "${c.mana.toInt()} / ${c.maxMana.toInt()}",
                    "Cultivation" to (if (c.realm > 0) Content.REALMS[c.realm.coerceIn(0, 10)].name else "Mortal"),
                    "Stage" to c.stage.toString(),
                    "Qi" to c.qi.toInt().toString(),
                    "Tower victories" to c.towerWins.toString(),
                    "Best tower floor" to c.towerBestFloor.toString(),
                    "Tower power" to "${"%.1f".format(c.towerPower)}",
                    "Divine favor" to c.divineFavor.toInt().toString(),
                    "Blessings" to java.lang.Long.bitCount(c.divineBlessings).toString(),
                    "Spells known" to java.lang.Long.bitCount(c.spells).toString(),
                    "Sect techniques" to java.lang.Long.bitCount(c.cultivationTechniques).toString(),
                    "Divine techniques" to java.lang.Long.bitCount(c.divineTechniques).toString(),
                    "Divine patron" to (w?.divineEntities?.firstOrNull { it.id == c.divinePatronId }?.name ?: "None"),
                    "Divine discipline" to c.divineDisciplineRank.toString(),
                    "Divine successor" to if (c.divineSuccessor) "Yes" else "No",
                    "Dimensional travel" to if (c.islandTravelling) "Crossing the void · ${c.islandTravelProgress.toInt()}s" else if (IslandWorldTravelSystems.canCrossVoid(c)) "Ready" else "${(c.islandTravelSkill * 100f).toInt()}% affinity",
                    "Ascended" to if (c.divineAscended) "Yes" else "No"
                ))
                val skills = c.skill.withIndex().filter { it.index in 1..12 && it.value > 0f }.sortedByDescending { it.value }.take(6)
                addSection("DEVELOPED SKILLS", skills.map { Job.NAMES[it.index] to it.value.toInt().toString() })
            }
            else -> {
                val partner = w?.creatures?.firstOrNull { it.id == panelCreaturePartnerId }
                val partnerStatus = when {
                    partner == null -> "No recorded partner"
                    partner.alive -> "Living"
                    else -> "Deceased"
                }
                addSection("LOVER", listOf(
                    "Lover" to (partner?.let { it.name.ifBlank { it.sp.name } } ?: "No recorded lover"),
                    "Lover species" to (partner?.sp?.name ?: "—"),
                    "Lover age" to (partner?.let { "${it.age.toInt()} years" } ?: "—"),
                    "Relationship status" to partnerStatus,
                    "Family" to (family?.name ?: "Not recorded"),
                    "Mother" to (person?.motherId?.takeIf { it >= 0 }?.let { id -> w?.creatures?.firstOrNull { it.id == id }?.let { it.name.ifBlank { it.sp.name } } } ?: "Not recorded"),
                    "Father" to (person?.fatherId?.takeIf { it >= 0 }?.let { id -> w?.creatures?.firstOrNull { it.id == id }?.let { it.name.ifBlank { it.sp.name } } } ?: "Not recorded"),
                    "Children" to panelCreatureChildrenCount.toString(),
                    "Family members" to (if (w != null && family != null) MetaSystems.people(w, family.id).size.toString() else "—")
                ))
                addSection("LOCATION", listOf(
                    "Home" to (village?.name ?: "Wilderness"),
                    "Coordinates" to "${c.x.toInt()}, ${c.y.toInt()}"
                ))
            }
        }
        val overviewTiles = if (panelCreatureTab == 0) listOf(
            "HEALTH" to "${c.hp.toInt()}/${c.maxHp.toInt()}",
            "ATTACK" to "${(c.sp.dmg + if (c.weapon != 0) Items.damage(c.weapon) else 0f).toInt()}",
            "DEFENCE" to "${(if (c.armor != 0) Items.defense(c.armor) else 0f).toInt()}",
            "KILLS" to c.kills.toString(),
            "SPEED" to String.format("%.1f", c.sp.speed),
            "VISION" to String.format("%.1f", c.sp.vision),
            "SKILLS" to c.skill.count { it > 0f }.toString(),
            "TOWER" to c.towerWins.toString(),
            "BOONS" to java.lang.Long.bitCount(c.divineBlessings).toString(),
            "AGE" to "${c.age.toInt()}y",
            "MANA" to "${c.mana.toInt()}/${c.maxMana.toInt()}",
            "SHIELD" to c.shield.toInt().toString()
        ) else emptyList()
        var totalRowsHeight = 0f
        for (row in rows) totalRowsHeight += if (row.first.isNotEmpty()) 31f * dp else 20f * dp
        val overviewOffset = if (panelCreatureTab == 0) 108f * dp else 8f * dp
        val scrollMax = max(0f, totalRowsHeight + overviewOffset - content.height() + 10f * dp)
        panelScroll = panelScroll.coerceIn(0f, scrollMax)
        canvas.save()
        canvas.clipRect(content.left, content.top, content.right, content.bottom)
        if (overviewTiles.isNotEmpty()) {
            text.textAlign = Paint.Align.LEFT
            text.typeface = android.graphics.Typeface.DEFAULT_BOLD
            text.textSize = 8f * dp
            text.color = 0xFFE46A50.toInt()
            canvas.drawText("OVERVIEW", content.left + 8f * dp, content.top + 13f * dp, text)
            val cols = 4
            val tileGap = 3f * dp
            val tileW = (content.width() - 16f * dp - tileGap * (cols - 1)) / cols
            val tileH = 24f * dp
            for (i in overviewTiles.indices) {
                val row = i / cols
                val col = i % cols
                val left = content.left + 8f * dp + col * (tileW + tileGap)
                val top = content.top + 18f * dp + row * (tileH + 3f * dp)
                val tile = RectF(left, top, left + tileW, top + tileH)
                fill.color = 0xFF2C3B46.toInt()
                canvas.drawRoundRect(tile, 4f * dp, 4f * dp, fill)
                stroke.color = 0xFF66747D.toInt()
                stroke.strokeWidth = 0.7f * dp
                canvas.drawRoundRect(tile, 4f * dp, 4f * dp, stroke)
                text.textAlign = Paint.Align.LEFT
                text.textSize = 8f * dp
                text.color = 0xFFB5C0C7.toInt()
                canvas.drawText(overviewTiles[i].first, left + 4f * dp, top + 9f * dp, text)
                text.textSize = 9f * dp
                text.color = 0xFFE46A50.toInt()
                canvas.drawText(fitPanelSingleLine(overviewTiles[i].second, tileW - 8f * dp), left + 4f * dp, top + 20f * dp, text)
            }
        }
        var y = content.top + overviewOffset - panelScroll
        for (row in rows) {
            if (row.first.isNotEmpty()) {
                val r = RectF(content.left + 5f * dp, y, content.right - 5f * dp, y + 24f * dp)
                fill.color = 0xFF2C3B46.toInt()
                canvas.drawRoundRect(r, 4f * dp, 4f * dp, fill)
                text.textAlign = Paint.Align.LEFT
                text.typeface = android.graphics.Typeface.DEFAULT_BOLD
                text.textSize = 10f * dp
                text.color = 0xFFE46A50.toInt()
                canvas.drawText(row.first, r.left + 9f * dp, r.centerY() + 3.5f * dp, text)
                y += 31f * dp
            } else {
                text.textAlign = Paint.Align.LEFT
                text.typeface = android.graphics.Typeface.DEFAULT
                text.textSize = 10.5f * dp
                text.color = 0xFFB5C0C7.toInt()
                canvas.drawText(fitPanelSingleLine(row.second, content.width() * 0.46f), content.left + 12f * dp, y + 13f * dp, text)
                text.textAlign = Paint.Align.RIGHT
                text.typeface = android.graphics.Typeface.DEFAULT_BOLD
                text.color = 0xFF80B99A.toInt()
                canvas.drawText(fitPanelSingleLine(row.third, content.width() * 0.46f), content.right - 12f * dp, y + 13f * dp, text)
                y += 20f * dp
            }
        }
        canvas.restore()
        if (scrollMax > 0f) {
            val track = RectF(content.right - 4f * dp, content.top + 5f * dp, content.right - 2f * dp, content.bottom - 5f * dp)
            fill.color = 0xFF66747D.toInt()
            canvas.drawRoundRect(track, 2f * dp, 2f * dp, fill)
            val thumbH = max(22f * dp, track.height() * content.height() / (totalRowsHeight + overviewOffset))
            val thumbTop = track.top + (track.height() - thumbH) * (panelScroll / scrollMax)
            fill.color = 0xFFE46A50.toInt()
            canvas.drawRoundRect(track.left, thumbTop, track.right, thumbTop + thumbH, 2f * dp, 2f * dp, fill)
        }
        text.textAlign = Paint.Align.CENTER
        text.typeface = android.graphics.Typeface.DEFAULT
        text.textSize = 8f * dp
        text.color = 0xFFB5C0C7.toInt()
        canvas.drawText("CREATURE RECORD  •  DRAG TO SCROLL", p.centerX(), p.bottom - 5f * dp, text)
        fill.style = Paint.Style.FILL
        stroke.style = Paint.Style.STROKE
    }

    private fun drawCanvasPanel(canvas: Canvas) {
        val p = panelRect()
        fill.style = Paint.Style.FILL
        val dimAlpha = (0xA9 * panelTransition.coerceIn(0f, 1f)).toInt()
        fill.color = (dimAlpha shl 24) or 0x0000060A
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        // Every dossier uses the same restrained graphite surface and silver outline.
        val creatureSkin = panelCreature != null || panelMenu || panelPortrait != null
        fill.color = if (creatureSkin) 0xFF17212A.toInt() else 0xFF17212A.toInt()
        canvas.drawRoundRect(p, 18f * dp, 18f * dp, fill)
        fill.color = 0xFF202D37.toInt()
        canvas.drawRoundRect(p.left + 5f * dp, p.top + 5f * dp, p.right - 5f * dp, p.bottom - 5f * dp, 14f * dp, 14f * dp, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.8f * dp
        stroke.color = 0xFF66747D.toInt()
        canvas.drawRoundRect(p, 18f * dp, 18f * dp, stroke)
        stroke.strokeWidth = 1f * dp
        stroke.color = 0xFF66747D.toInt()
        canvas.drawRoundRect(p.left + 8f * dp, p.top + 8f * dp, p.right - 8f * dp, p.bottom - 8f * dp, 12f * dp, 12f * dp, stroke)
        if (creatureSkin) {
            stroke.color = 0xFF66747D.toInt()
            stroke.strokeWidth = 1.2f * dp
            canvas.drawLine(p.left + 17f * dp, p.top + 3f * dp, p.right - 17f * dp, p.top + 3f * dp, stroke)
            canvas.drawLine(p.left + 17f * dp, p.bottom - 3f * dp, p.right - 17f * dp, p.bottom - 3f * dp, stroke)
            fill.color = 0xFF66747D.toInt()
            val corner = 7f * dp
            canvas.drawRect(p.left + 9f * dp, p.top + 9f * dp, p.left + 9f * dp + corner, p.top + 11f * dp, fill)
            canvas.drawRect(p.right - 9f * dp - corner, p.top + 9f * dp, p.right - 9f * dp, p.top + 11f * dp, fill)
            canvas.drawRect(p.left + 9f * dp, p.bottom - 11f * dp, p.left + 9f * dp + corner, p.bottom - 9f * dp, fill)
            canvas.drawRect(p.right - 9f * dp - corner, p.bottom - 11f * dp, p.right - 9f * dp, p.bottom - 9f * dp, fill)
        }

        val headerBottom = p.top + 68f * dp
        fill.color = 0xFF202D37.toInt()
        canvas.drawRoundRect(p.left + 2f * dp, p.top + 2f * dp, p.right - 2f * dp, headerBottom, 15f * dp, 15f * dp, fill)
        fill.color = if (creatureSkin) 0xFFE46A50.toInt() else 0xFFE46A50.toInt()
        canvas.drawRect(p.left + 16f * dp, headerBottom - 2f * dp, p.right - 16f * dp, headerBottom, fill)
        text.textAlign = Paint.Align.LEFT
        text.typeface = android.graphics.Typeface.DEFAULT_BOLD
        text.textSize = 9f * dp
        text.color = 0xFFB5C0C7.toInt()
        val creatureHeading = when (panelCreatureTab) {
            0 -> "MAIN INFO  /  OVERVIEW"
            1 -> "MAIN INFO  /  GENERAL INFORMATION"
            2 -> "MAIN INFO  /  METAS"
            3 -> "MAIN INFO  /  POWER"
            else -> "MAIN INFO  /  LOVER"
        }
        if (panelCreature != null) {
            text.textAlign = Paint.Align.CENTER
            text.color = 0xFFE46A50.toInt()
            canvas.drawText(creatureHeading, p.centerX(), p.top + 20f * dp, text)
            text.textAlign = Paint.Align.LEFT
        } else {
            canvas.drawText(if (panelMenu) "LUO WORLD  /  WORLD ATLAS" else "LUO WORLD  /  FIELD INSPECTION", p.left + 18f * dp, p.top + 20f * dp, text)
        }
        val portrait = panelPortrait
        val titleX = if (portrait != null) p.left + 72f * dp else p.left + 18f * dp
        if (portrait != null) {
            val portraitBox = RectF(p.left + 13f * dp, p.top + 10f * dp, p.left + 61f * dp, p.top + 58f * dp)
            fill.color = 0xFF2C3B46.toInt()
            canvas.drawRoundRect(portraitBox, 7f * dp, 7f * dp, fill)
            val portraitDst = RectF(portraitBox.left + 3f * dp, portraitBox.top + 3f * dp, portraitBox.right - 3f * dp, portraitBox.bottom - 3f * dp)
            canvas.drawBitmap(portrait, null, portraitDst, bmpPaint)
        }
        if (panelCreature != null) {
            val nameplate = RectF(titleX - 5f * dp, p.top + 27f * dp, p.right - 59f * dp, p.top + 49f * dp)
            fill.color = 0xFF2C3B46.toInt()
            canvas.drawRoundRect(nameplate, 4f * dp, 4f * dp, fill)
            stroke.color = 0xFF66747D.toInt()
            stroke.strokeWidth = 1f * dp
            canvas.drawRoundRect(nameplate, 4f * dp, 4f * dp, stroke)
            fill.color = 0xFF80B99A.toInt()
            canvas.drawRect(nameplate.left + 4f * dp, nameplate.top + 3f * dp, nameplate.left + 6f * dp, nameplate.bottom - 3f * dp, fill)
        }
        text.textSize = 18f * dp
        text.color = if (panelCreature != null) 0xFFE46A50.toInt() else 0xFFF3F5F6.toInt()
        val titleMaxWidth = (p.width() - (titleX - p.left) - 82f * dp).coerceAtLeast(1f * dp)
        val safeTitle = fitPanelSingleLine(panelTitle, titleMaxWidth)
        if (panelCreature != null) {
            text.textAlign = Paint.Align.CENTER
            canvas.drawText(safeTitle, titleX + titleMaxWidth / 2f, p.top + 45f * dp, text)
            text.textAlign = Paint.Align.LEFT
        } else {
            canvas.drawText(safeTitle, titleX, p.top + 45f * dp, text)
        }
        if (panelHealth >= 0f) {
            val bar = RectF(titleX, p.top + 51f * dp, min(p.right - 62f * dp, titleX + 126f * dp), p.top + 59f * dp)
            fill.color = 0xFF2C3B46.toInt()
            canvas.drawRoundRect(bar, 3f * dp, 3f * dp, fill)
            fill.color = 0xFF80B99A.toInt()
            canvas.drawRoundRect(bar.left, bar.top, bar.left + bar.width() * panelHealth, bar.bottom, 3f * dp, 3f * dp, fill)
        }
        if (panelSubtitle.isNotBlank()) {
            text.textSize = 8f * dp
            text.color = 0xFFB5C0C7.toInt()
            val sub = fitPanelSingleLine(panelSubtitle, p.width() - 40f * dp)
            canvas.drawText(sub, p.left + 18f * dp, p.top + 61f * dp, text)
        }

        val close = RectF(p.right - 52f * dp, p.top + 12f * dp, p.right - 12f * dp, p.top + 52f * dp)
        fill.color = if (creatureSkin) 0xFF2C3B46.toInt() else 0xFF2C3B46.toInt()
        canvas.drawRoundRect(close, 10f * dp, 10f * dp, fill)
        stroke.color = if (creatureSkin) 0xFFD66B68.toInt() else 0xFFD66B68.toInt()
        stroke.strokeWidth = 1.2f * dp
        canvas.drawRoundRect(close, 10f * dp, 10f * dp, stroke)
        canvas.drawLine(close.left + 13f * dp, close.top + 13f * dp, close.right - 13f * dp, close.bottom - 13f * dp, stroke)
        canvas.drawLine(close.right - 13f * dp, close.top + 13f * dp, close.left + 13f * dp, close.bottom - 13f * dp, stroke)

        val body = RectF(p.left + 17f * dp, headerBottom + 12f * dp, p.right - 17f * dp, p.bottom - 18f * dp)
        fill.color = 0xFF202D37.toInt()
        canvas.drawRoundRect(body, 9f * dp, 9f * dp, fill)
        val creaturePanel = panelCreature
        if (creaturePanel != null) {
            drawCreatureInspectionPanel(canvas, p, body, creaturePanel)
            fill.style = Paint.Style.FILL
            stroke.style = Paint.Style.STROKE
            return
        }
        if (panelMenu) {
            val cardHeight = 88f * dp
            val step = 96f * dp
            val total = panelMenuEntries.size * step
            val maxScroll = max(0f, total - body.height() + 8f * dp)
            panelScroll = panelScroll.coerceIn(0f, maxScroll)
            canvas.save()
            canvas.clipRect(body.left, body.top, body.right, body.bottom)
            for (i in panelMenuEntries.indices) {
                val entry = panelMenuEntries[i]
                val top = body.top + 8f * dp + i * step - panelScroll
                val bottom = top + cardHeight
                if (bottom < body.top || top > body.bottom) continue
                fill.color = 0xFF2C3B46.toInt()
                val card = RectF(body.left + 5f * dp, top, body.right - 5f * dp, bottom)
                canvas.drawRoundRect(card, 9f * dp, 9f * dp, fill)
                stroke.color = 0xFF66747D.toInt()
                stroke.strokeWidth = 1f * dp
                canvas.drawRoundRect(card, 9f * dp, 9f * dp, stroke)
                text.textAlign = Paint.Align.LEFT
                text.typeface = android.graphics.Typeface.DEFAULT_BOLD
                text.textSize = 13f * dp
                text.color = 0xFFF3F5F6.toInt()
                canvas.drawText(entry.title, card.left + 11f * dp, top + 19f * dp, text)
                text.textSize = 9f * dp
                text.color = 0xFFE46A50.toInt()
                canvas.drawText(entry.metric.take(70), card.left + 11f * dp, top + 36f * dp, text)
                text.typeface = android.graphics.Typeface.DEFAULT
                text.textSize = 10f * dp
                text.color = 0xFFB5C0C7.toInt()
                val detail = wrapPanelLines(entry.detail, card.width() - 22f * dp)
                if (detail.isNotEmpty()) canvas.drawText(detail[0], card.left + 11f * dp, top + 55f * dp, text)
                if (detail.size > 1) canvas.drawText(detail[1], card.left + 11f * dp, top + 69f * dp, text)
            }
            canvas.restore()
            if (maxScroll > 0f) {
                val track = RectF(p.right - 8f * dp, body.top + 10f * dp, p.right - 5f * dp, body.bottom - 10f * dp)
                fill.color = 0xFF2C3B46.toInt()
                canvas.drawRoundRect(track, 2f * dp, 2f * dp, fill)
                val thumbH = max(26f * dp, track.height() * body.height() / total)
                val thumbTop = track.top + (track.height() - thumbH) * (panelScroll / maxScroll)
                fill.color = 0xFFE46A50.toInt()
                canvas.drawRoundRect(track.left, thumbTop, track.right, thumbTop + thumbH, 2f * dp, 2f * dp, fill)
            }
            text.textAlign = Paint.Align.CENTER
            text.textSize = 9f * dp
            text.color = 0xFFB5C0C7.toInt()
            canvas.drawText("SELECT A SYSTEM  •  DRAG TO BROWSE", p.centerX(), p.bottom - 5f * dp, text)
            text.textAlign = Paint.Align.CENTER
            fill.style = Paint.Style.FILL
            stroke.style = Paint.Style.STROKE
            return
        }
        val lines = wrapPanelLines(panelBody, body.width() - 24f * dp)
        fun isSectionHeading(line: String): Boolean =
            line.isNotBlank() && line.length <= 34 && line == line.uppercase() && !line.contains("  ")
        fun rowHeight(line: String): Float = if (isSectionHeading(line)) 24f * dp else 19f * dp
        val totalHeight = lines.sumOf { rowHeight(it).toDouble() }.toFloat()
        val maxScroll = max(0f, totalHeight - body.height() + 12f * dp)
        panelScroll = panelScroll.coerceIn(0f, maxScroll)
        canvas.save()
        canvas.clipRect(body.left + 7f * dp, body.top + 7f * dp, body.right - 7f * dp, body.bottom - 7f * dp)
        var y = body.top + 25f * dp - panelScroll
        for (line in lines) {
            val heading = isSectionHeading(line)
            val height = rowHeight(line)
            if (y > body.top - height && y < body.bottom + height) {
                if (heading) {
                    val section = RectF(body.left + 8f * dp, y - 15f * dp,
                        body.right - 8f * dp, y + 7f * dp)
                    fill.color = 0xFF2C3B46.toInt()
                    canvas.drawRoundRect(section, 5f * dp, 5f * dp, fill)
                    fill.color = 0xFFE46A50.toInt()
                    canvas.drawRoundRect(section.left, section.top + 3f * dp,
                        section.left + 3f * dp, section.bottom - 3f * dp, 1.5f * dp, 1.5f * dp, fill)
                    text.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    text.textSize = 10.5f * dp
                    text.color = 0xFFE46A50.toInt()
                } else {
                    text.typeface = android.graphics.Typeface.DEFAULT
                    text.textSize = 12.5f * dp
                    text.color = 0xFFF3F5F6.toInt()
                }
                canvas.drawText(line, body.left + 17f * dp, y, text)
            }
            y += height
        }
        canvas.restore()
        if (maxScroll > 0f) {
            val track = RectF(p.right - 8f * dp, body.top + 10f * dp, p.right - 5f * dp, body.bottom - 10f * dp)
            fill.color = 0xFF2C3B46.toInt()
            canvas.drawRoundRect(track, 2f * dp, 2f * dp, fill)
            val thumbH = max(26f * dp, track.height() * body.height() / totalHeight)
            val thumbTop = track.top + (track.height() - thumbH) * (panelScroll / maxScroll)
            fill.color = 0xFFE46A50.toInt()
            canvas.drawRoundRect(track.left, thumbTop, track.right, thumbTop + thumbH, 2f * dp, 2f * dp, fill)
        }
        text.textAlign = Paint.Align.CENTER
        text.typeface = android.graphics.Typeface.DEFAULT
        text.textSize = 9f * dp
        text.color = 0xFFB5C0C7.toInt()
        canvas.drawText("DRAG TO SCROLL  •  TAP OUTSIDE OR X TO CLOSE", p.centerX(), p.bottom - 5f * dp, text)
        fill.style = Paint.Style.FILL
        stroke.style = Paint.Style.STROKE
    }

    private fun drawAtmosphericClouds(canvas: Canvas, w: World, s: Float, ox: Float, oy: Float) {
        val climate = WorldClimateSystems.sampleAt(w, camX.toInt(), camY.toInt())
        val storm = climate.weather == WorldWeather.STORM
        val rain = climate.weather == WorldWeather.RAIN
        val mist = climate.weather == WorldWeather.MIST
        val cloudCount = when {
            storm -> 18
            rain -> 14
            mist -> 11
            else -> 8
        }
        val phase = w.time.toFloat()
        val daylight = (1f - w.nightLevel()).coerceIn(0f, 1f)
        for (i in 0 until cloudCount) {
            val hx = TileRender.hash(i * 137 + (w.seed and 0x7FFFFFFF).toInt(), i * 71 + 19)
            val hy = TileRender.hash(i * 83 + 47, i * 193 + (w.seed ushr 32).toInt())
            val drift = phase * (0.018f + (i % 4) * 0.006f)
            val wx = (((hx and 0x7FFFFFFF) % w.w).toFloat() + drift) % w.w
            val wy = (hy and 0x7FFFFFFF) % w.h
            val cx = ox + wx * s
            val cy = oy + wy * s + sin(phase * 0.12f + i) * 3f * dp
            val radius = (5f + (i % 4) * 2.2f) * s
            if (cx < -radius * 3f || cx > width + radius * 3f || cy < -radius * 2f || cy > height + radius * 2f) continue

            val cloudStyle = (hx xor hy) and 3
            val bodyRgb = when {
                storm -> 0x00AAB7C9
                rain -> 0x00C7D5E3
                mist -> 0x00D5E8E6
                else -> 0x00F0F5FA
            }
            val alpha = when {
                storm -> 40
                rain -> 34
                mist -> 22
                cloudStyle == 0 -> 13
                else -> 19
            }
            val cloudAlpha = (alpha * (0.55f + daylight * 0.45f)).toInt().coerceIn(7, 44)

            // Broad, soft ground shadow makes cloud cover readable against the terrain.
            fill.color = if (storm) 0x30313D50 else if (rain) 0x25344458 else 0x142B3A4A
            oval.set(cx - radius * 2.15f, cy - radius * 0.02f, cx + radius * 2.15f, cy + radius * 0.58f)
            canvas.drawOval(oval, fill)

            fill.color = (cloudAlpha shl 24) or bodyRgb
            if (storm || rain) {
                // Deep cumulonimbus profile: a heavy flat base with stacked turbulent towers.
                rect.set(cx - radius * 1.95f, cy - radius * 0.05f,
                    cx + radius * 1.95f, cy + radius * 0.62f)
                canvas.drawOval(rect, fill)
                canvas.drawCircle(cx - radius * 1.05f, cy - radius * 0.12f, radius * 0.72f, fill)
                canvas.drawCircle(cx - radius * 0.38f, cy - radius * 0.48f, radius * 0.88f, fill)
                canvas.drawCircle(cx + radius * 0.48f, cy - radius * 0.42f, radius * 0.96f, fill)
                canvas.drawCircle(cx + radius * 1.18f, cy - radius * 0.08f, radius * 0.68f, fill)
                fill.color = (max(8, cloudAlpha - 10) shl 24) or 0x002F4056
                rect.set(cx - radius * 1.55f, cy + radius * 0.18f,
                    cx + radius * 1.55f, cy + radius * 0.56f)
                canvas.drawOval(rect, fill)
            } else if (mist) {
                // Mist banks are low, broad and soft rather than discrete storm towers.
                rect.set(cx - radius * 2.2f, cy - radius * 0.12f,
                    cx + radius * 2.2f, cy + radius * 0.58f)
                canvas.drawOval(rect, fill)
                canvas.drawCircle(cx - radius * 0.8f, cy, radius * 0.62f, fill)
                canvas.drawCircle(cx + radius * 0.55f, cy - radius * 0.08f, radius * 0.72f, fill)
            } else if (cloudStyle == 0) {
                // High cirrus streaks break up the fair-weather sky.
                rect.set(cx - radius * 2.5f, cy - radius * 0.06f,
                    cx + radius * 2.5f, cy + radius * 0.18f)
                canvas.drawOval(rect, fill)
                rect.set(cx - radius * 1.4f, cy - radius * 0.3f,
                    cx + radius * 1.6f, cy + radius * 0.02f)
                canvas.drawOval(rect, fill)
                canvas.drawCircle(cx - radius * 0.85f, cy - radius * 0.1f, radius * 0.25f, fill)
            } else {
                // Layered fair-weather cumulus with a sunlit crown and a shaded underside.
                rect.set(cx - radius * 1.8f, cy - radius * 0.04f,
                    cx + radius * 1.8f, cy + radius * 0.48f)
                canvas.drawOval(rect, fill)
                canvas.drawCircle(cx - radius * 0.68f, cy, radius * 0.62f, fill)
                canvas.drawCircle(cx, cy - radius * 0.28f, radius * 0.82f, fill)
                canvas.drawCircle(cx + radius * 0.72f, cy + radius * 0.02f, radius * 0.58f, fill)
                fill.color = (max(5, cloudAlpha / 2) shl 24) or 0x00FFFFFF
                rect.set(cx - radius * 0.9f, cy - radius * 0.43f,
                    cx + radius * 0.45f, cy - radius * 0.2f)
                canvas.drawOval(rect, fill)
            }
        }
        if (storm) {
            val pulse = sin(phase * 0.72f + (w.seed and 31L).toFloat())
            if (pulse > 0.94f) {
                val bx = width * (0.18f + ((w.seed ushr 4) and 63L).toFloat() / 100f)
                val by = height * 0.08f
                val ex = bx + sin(phase * 5f) * width * 0.09f
                val ey = height * 0.57f
                val path = Path()
                path.moveTo(bx, by)
                var px = bx; var py = by
                for (step in 1..7) {
                    px += (ex - bx) / 7f + sin(phase * 9f + step * 2.3f) * 11f * dp
                    py += (ey - by) / 7f
                    path.lineTo(px, py)
                }
                addPaint.color = 0x6686BFFF.toInt()
                addPaint.style = Paint.Style.STROKE
                addPaint.strokeWidth = 10f * dp
                canvas.drawPath(path, addPaint)
                stroke.color = 0xFFF0F6FF.toInt()
                stroke.strokeWidth = 2.2f * dp
                canvas.drawPath(path, stroke)
                for (branch in 0..1) {
                    val fx = bx + (ex - bx) * (0.36f + branch * 0.27f)
                    val fy = by + (ey - by) * (0.36f + branch * 0.27f)
                    val fork = Path()
                    fork.moveTo(fx, fy)
                    fork.lineTo(fx + (if (branch == 0) -1f else 1f) * 18f * dp, fy + 25f * dp)
                    fork.lineTo(fx + (if (branch == 0) -1f else 1f) * 29f * dp, fy + 44f * dp)
                    stroke.strokeWidth = 1.1f * dp
                    canvas.drawPath(fork, stroke)
                }
                fill.color = 0x16DCEBFF
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
            }
            addPaint.style = Paint.Style.FILL
        }
    }

    private fun drawDimensionalControls(canvas: Canvas, w: World) {
        val state = DimensionalSystems.state(w)
        roundBox(canvas, 62f * dp, 28f * dp, 126f * dp, 64f * dp,
            if (dimensionalView) 0xE52A5261.toInt() else 0xCC20261E.toInt(),
            if (dimensionalView) 0xFF8CEBFF.toInt() else 0xFF6A7A5A.toInt())
        text.textSize = 12f * dp
        text.color = if (dimensionalView) 0xFFFFFFFF.toInt() else 0xFFE0E0E0.toInt()
        canvas.drawText(if (dimensionalView) "4D VIEW ON" else "4D VIEW", 94f * dp, 50f * dp, text)
        if (!dimensionalView) return
        roundBox(canvas, 62f * dp, 68f * dp, 94f * dp, 100f * dp, 0xD91B2938.toInt(), 0xFF5A9DB8.toInt())
        roundBox(canvas, 94f * dp, 68f * dp, 126f * dp, 100f * dp, 0xD91B2938.toInt(), 0xFF5A9DB8.toInt())
        text.textSize = 14f * dp; text.color = 0xFFE8F8FF.toInt()
        canvas.drawText("Z−", 78f * dp, 89f * dp, text)
        canvas.drawText("Z+", 110f * dp, 89f * dp, text)
        roundBox(canvas, 62f * dp, 104f * dp, 94f * dp, 136f * dp, 0xD91B2938.toInt(), 0xFF5A9DB8.toInt())
        roundBox(canvas, 94f * dp, 104f * dp, 126f * dp, 136f * dp, 0xD91B2938.toInt(), 0xFF5A9DB8.toInt())
        text.textSize = 14f * dp
        canvas.drawText("W−", 78f * dp, 125f * dp, text)
        canvas.drawText("W+", 110f * dp, 125f * dp, text)
        roundBox(canvas, 62f * dp, 140f * dp, 126f * dp, 172f * dp,
            if (dimensionalCreate) 0xFF71502A.toInt() else 0xD927382E.toInt(),
            if (dimensionalCreate) 0xFFFFD27A.toInt() else 0xFF6B9A78.toInt())
        canvas.drawText(if (dimensionalCreate) "TAP WORLD" else "＋ CREATE", 94f * dp, 160f * dp, text)
        roundBox(canvas, 62f * dp, 176f * dp, 126f * dp, 208f * dp,
            if (dimensionalMove) 0xFF71502A.toInt() else 0xD927382E.toInt(),
            if (dimensionalMove) 0xFFFFD27A.toInt() else 0xFF6B9A78.toInt())
        canvas.drawText(if (dimensionalMove) "MOVE ACTIVE" else "↔ MOVE", 94f * dp, 196f * dp, text)
        roundBox(canvas, 62f * dp, 212f * dp, 126f * dp, 244f * dp, 0xD93B2525.toInt(), 0xFFAA6666.toInt())
        canvas.drawText("DELETE", 94f * dp, 232f * dp, text)
        roundBox(canvas, 62f * dp, 248f * dp, 126f * dp, 280f * dp,
            if (dimensionalBlock) 0xFF71502A.toInt() else 0xD927382E.toInt(),
            if (dimensionalBlock) 0xFFFFD27A.toInt() else 0xFF6B9A78.toInt())
        canvas.drawText(if (dimensionalBlock) "PAINT 4D" else "▦ BLOCK", 94f * dp, 268f * dp, text)
        roundBox(canvas, 62f * dp, 284f * dp, 126f * dp, 316f * dp,
            if (dimensionalErase) 0xFF71502A.toInt() else 0xD93B2525.toInt(),
            if (dimensionalErase) 0xFFFFD27A.toInt() else 0xFFAA6666.toInt())
        canvas.drawText(if (dimensionalErase) "ERASING" else "⌫ ERASE", 94f * dp, 304f * dp, text)
        roundBox(canvas, 62f * dp, 320f * dp, 126f * dp, 352f * dp,
            if (dimensionalRotate) 0xFF71502A.toInt() else 0xD927382E.toInt(),
            if (dimensionalRotate) 0xFFFFD27A.toInt() else 0xFF6B9A78.toInt())
        canvas.drawText(if (dimensionalRotate) "DRAG TO ROTATE" else "⟳ ROTATE", 94f * dp, 340f * dp, text)
        roundBox(canvas, 62f * dp, 356f * dp, 126f * dp, 388f * dp,
            if (dimensionalHarvest) 0xFF71502A.toInt() else 0xD927382E.toInt(),
            if (dimensionalHarvest) 0xFFFFD27A.toInt() else 0xFF6B9A78.toInt())
        canvas.drawText(if (dimensionalHarvest) "TAP TO HARVEST" else "✦ HARVEST", 94f * dp, 376f * dp, text)
        roundBox(canvas, 62f * dp, 392f * dp, 126f * dp, 424f * dp, 0xD92A3040.toInt(), 0xFF8A78C9.toInt())
        canvas.drawText("⇢ ENTER GATE", 94f * dp, 412f * dp, text)
        roundBox(canvas, 62f * dp, 460f * dp, 126f * dp, 492f * dp, 0xD927382E.toInt(), 0xFF6B9A78.toInt())
        canvas.drawText("SPAWN LIFE", 94f * dp, 480f * dp, text)
        val selectedSeed = if (selectedDimensionalId >= 0) DimensionalSystems.worldSeed(w, selectedDimensionalId) else null
        if (selectedSeed != null) {
            roundBox(canvas, 62f * dp, 428f * dp, 126f * dp, 456f * dp, 0xD9473048.toInt(), 0xFFFF9DCB.toInt())
            text.textSize = 9f * dp; text.color = 0xFFFFE7F2.toInt()
            canvas.drawText("TEND SEED", 94f * dp, 440f * dp, text)
            text.textSize = 8f * dp
            canvas.drawText(selectedSeed.stage.uppercase() + " · " + (selectedSeed.maturity * 100f).toInt() + "%", 94f * dp, 451f * dp, text)
        } else {
            text.textSize = 10f * dp; text.color = 0xFFBDEFFF.toInt()
            text.textAlign = Paint.Align.LEFT
            canvas.drawText("Z " + "%.1f".format(state.observerZ) + "  W " + "%.1f".format(state.observerW), 64f * dp, 438f * dp, text)
            val biome = DimensionalTerrain.biomeAt(w.seed, camX, camY, state.observerZ, state.observerW)
            text.textSize = 9f * dp
            text.color = 0xFFD8E7FF.toInt()
            canvas.drawText(if (kotlin.math.abs(state.observerZ) + kotlin.math.abs(state.observerW) < 0.01f) "ORIGIN WORLD SLICE" else biome.title.uppercase(), 64f * dp, 454f * dp, text)
        }
        text.textAlign = Paint.Align.CENTER
    }

    private fun drawDimensionalWorld(canvas: Canvas, w: World, ox: Float, oy: Float, s: Float) {
        applyPendingDimensionalRotation(w)
        val state = DimensionalSystems.state(w)
        val phase = w.time.toFloat() * 0.22f
        val sliceDistance = kotlin.math.hypot(state.observerZ, state.observerW)
        run {
            // Keep the origin slice visibly four-dimensional too; the five offset sheets are
            // neighbouring W cross-sections, not decorative copies of the current map.
            val fade = (0.22f + sliceDistance / 8f).coerceIn(0.22f, 1f)
            val veilAlpha = (5f + fade * 62f).toInt().coerceIn(5, 67)
            fill.color = (veilAlpha shl 24) or 0x00050B18
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
            val tileScale = s.coerceAtLeast(0.25f)
            val startX = kotlin.math.floor((-ox) / tileScale).toInt().coerceIn(0, w.w - 1)
            val endX = kotlin.math.ceil((width - ox) / tileScale).toInt().coerceIn(0, w.w - 1)
            val startY = kotlin.math.floor((-oy) / tileScale).toInt().coerceIn(0, w.h - 1)
            val endY = kotlin.math.ceil((height - oy) / tileScale).toInt().coerceIn(0, w.h - 1)
            if (startX <= endX && startY <= endY) {
                val columns = endX - startX + 1
                val rows = endY - startY + 1
                val stride = kotlin.math.ceil(kotlin.math.sqrt(columns.toDouble() * rows.toDouble() / 360.0)).toInt().coerceAtLeast(1)
                val patch = stride * s + 1f
                for (layer in -2..2) {
                    val layerW = state.observerW + layer * 3f
                    val layerAlpha = if (layer == 0) (52f + fade * 112f).toInt()
                        else (18f + fade * 22f).toInt()
                    val layerOffset = layer * 9f * dp
                    for (y in startY..endY step stride) for (x in startX..endX step stride) {
                        val biome = DimensionalTerrain.biomeAt(
                            w.seed, x + stride * 0.5f, y + stride * 0.5f, state.observerZ, layerW
                        )
                        fill.color = (layerAlpha shl 24) or (biome.color and 0x00FFFFFF)
                        val left = ox + x * s + layerOffset
                        val top = oy + y * s - layerOffset * 0.55f
                        canvas.drawRect(left, top, left + patch, top + patch, fill)
                    }
                }
            }
        }
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 0.8f * dp
        // Parallel W-slice frames make the familiar map read as one section of a larger space.
        for (layer in -2..2) {
            val offset = layer * 9f * dp
            stroke.color = if (layer == 0) 0x557FEAFF else 0x1F8CEBFF
            canvas.drawRect(ox + offset, oy - offset * 0.55f,
                ox + w.w * s + offset, oy + w.h * s - offset * 0.55f, stroke)
        }
        for (i in 0..5) {
            val x = (i + 1) * width / 7f + sin(phase + i) * 3f * dp
            stroke.color = 0x228CEBFF
            canvas.drawLine(x, 0f, x + 16f * dp, height.toFloat(), stroke)
        }

        val camera = DimensionalSystems.camera(w)
        val angle = w.time.toFloat() * 0.34f + state.observerW * 0.075f + state.observerZ * 0.045f
        var renderedStructures = 0
        for (item in state.structures) {
            if (renderedStructures >= 96) break
            val deltaW = item.w - state.observerW
            val deltaZ = item.z - state.observerZ
            val distance = kotlin.math.hypot(deltaW, deltaZ)
            val opacity = (235f / (1f + distance * 0.17f)).toInt().coerceIn(24, 235)
            val seedState = if (item.form == "World Seed") DimensionalSystems.worldSeed(w, item.id) else null
            val seedMaturity = seedState?.maturity ?: 0f
            val seedGrowthScale = if (seedState != null) 0.78f + seedMaturity * 0.52f else 1f
            val scale = item.scale * seedGrowthScale * (1f + distance.coerceAtMost(12f) * 0.025f)
            val cx = ox + item.x * s + deltaW * 11f * dp
            val cy = oy + item.y * s - deltaZ * s - deltaW * 6f * dp
            if (cx < -160f * dp || cx > width + 160f * dp || cy < -160f * dp || cy > height + 160f * dp) continue
            renderedStructures++
            val accent = when (item.form) {
                "W-Gate" -> 0xFFCF8CFF.toInt()
                "Hyper Habitat" -> 0xFF83E8B1.toInt()
                "Axiom Observatory" -> 0xFFFFD27A.toInt()
                "Dimensional Foundry" -> 0xFFFF986B.toInt()
                "Hyper Garden" -> 0xFFB5EF8C.toInt()
                "Foldspace Tower" -> 0xFF82B9FF.toInt()
                "World Seed" -> when (seedState?.stage) {
                    "Dormant" -> 0xFF8D91B8.toInt()
                    "Crystallizing" -> 0xFF88DBFF.toInt()
                    "Atmosphere" -> 0xFFB9D9FF.toInt()
                    "Primordial" -> 0xFFB5EF8C.toInt()
                    "Biosphere" -> 0xFF65E0AE.toInt()
                    "Self-sustaining" -> 0xFFFFD27A.toInt()
                    else -> 0xFFFF9DCB.toInt()
                }
                else -> 0xFF8CEBFF.toInt()
            }
            val rgb = accent and 0x00FFFFFF
            DimensionalSystems.projectVertices(angle + camera.xw + deltaW * 0.035f, angle * 0.73f + camera.yw + deltaZ * 0.025f, angle * 0.51f + camera.zw, camera.xy, camera.xz, camera.yz, dimensionalVertexBuffer)
            dimensionalPath.reset()
            dimensionalWPath.reset()
            for (i in 0 until 16) for (axis in 0..3) {
                if (i and (1 shl axis) != 0) continue
                val j = i or (1 shl axis)
                val ai = i * 4
                val bi = j * 4
                val radius = 15f * dp * scale
                val ax = cx + dimensionalVertexBuffer[ai] * radius + dimensionalVertexBuffer[ai + 3] * deltaW * 1.2f * dp
                val ay = cy + dimensionalVertexBuffer[ai + 1] * radius - dimensionalVertexBuffer[ai + 2] * radius * 0.55f
                val bx = cx + dimensionalVertexBuffer[bi] * radius + dimensionalVertexBuffer[bi + 3] * deltaW * 1.2f * dp
                val by = cy + dimensionalVertexBuffer[bi + 1] * radius - dimensionalVertexBuffer[bi + 2] * radius * 0.55f
                val path = if (axis == 3) dimensionalWPath else dimensionalPath
                path.moveTo(ax, ay)
                path.lineTo(bx, by)
            }
            stroke.color = if (selectedDimensionalId == item.id) (opacity shl 24) or 0x00FFD27A
                else ((opacity * 0.64f).toInt() shl 24) or rgb
            stroke.strokeWidth = 1.15f * dp
            canvas.drawPath(dimensionalPath, stroke)
            stroke.color = (opacity shl 24) or rgb
            stroke.strokeWidth = 2.2f * dp
            canvas.drawPath(dimensionalWPath, stroke)
            // Form-specific orbital signatures make gates, habitats and foundries readable at a glance.
            stroke.color = (min(210, opacity) shl 24) or rgb
            stroke.strokeWidth = 1.35f * dp
            rect.set(cx - 28f * dp * scale, cy - 16f * dp * scale,
                cx + 28f * dp * scale, cy + 16f * dp * scale)
            when (item.form) {
                "W-Gate" -> {
                    canvas.drawOval(rect, stroke)
                    dst.set(rect.left - 5f * dp, rect.top - 5f * dp, rect.right + 5f * dp, rect.bottom + 5f * dp)
                    canvas.drawArc(dst, angle * 57f, 235f, false, stroke)
                }
                "Hyper Habitat", "Hyper Garden" -> {
                    canvas.drawOval(rect, stroke)
                    oval.set(cx - 18f * dp, cy - 30f * dp, cx + 18f * dp, cy + 30f * dp)
                    canvas.drawOval(oval, stroke)
                }
                "Dimensional Foundry", "Foldspace Tower" -> {
                    canvas.drawLine(cx, cy - 34f * dp, cx, cy + 34f * dp, stroke)
                    canvas.drawOval(rect, stroke)
                }
                "World Seed" -> {
                    canvas.drawOval(rect, stroke)
                    val ringRadius = (7f + seedMaturity * 15f) * dp * scale
                    canvas.drawCircle(cx, cy, ringRadius, stroke)
                    val progress = rect
                    progress.set(cx - 25f * dp * scale, cy - 25f * dp * scale,
                        cx + 25f * dp * scale, cy + 25f * dp * scale)
                    stroke.strokeWidth = (1.4f + seedMaturity * 1.2f) * dp
                    canvas.drawArc(progress, -90f, seedMaturity * 360f, false, stroke)
                    stroke.strokeWidth = 1.35f * dp
                }
                else -> canvas.drawArc(rect, angle * 57f, 270f, false, stroke)
            }
            addPaint.color = (min(105, opacity / 2) shl 24) or rgb
            val glowRadius = (22f + if (seedState != null) seedMaturity * 12f else 0f) * dp * scale
            canvas.drawCircle(cx, cy, glowRadius, addPaint)
            fill.color = (opacity shl 24) or 0x00F5FBFF
            canvas.drawCircle(cx, cy, 2.4f * dp, fill)
            if (s >= 2.2f) {
                text.textSize = 9f * dp
                text.color = (opacity shl 24) or 0x00F4F5FF
                val label = if (seedState != null) item.name + " · " + (seedMaturity * 100f).toInt() + "%" else item.name
                canvas.drawText(label, cx, cy - 31f * dp, text)
            }
        }

        // Authored 4D hypervoxels occupy exact integer Z/W slices and render as small tesseracts.
        var renderedCells = 0
        val dimensionalCells = DimensionalSystems.cells(w)
        for (cellIndex in dimensionalCells.size - 1 downTo 0) {
            if (renderedCells >= 280) break
            val cell = dimensionalCells[cellIndex]
            val dz = cell.z - state.observerZ
            val dw = cell.w - state.observerW
            if (kotlin.math.abs(dz) > 12 || kotlin.math.abs(dw) > 12) continue
            val distance = kotlin.math.hypot(dz.toFloat(), dw.toFloat())
            val alpha = (225f / (1f + distance * 0.22f)).toInt().coerceIn(24, 225)
            val color = when (cell.material) {
                "Axiom Glass" -> 0xFF9CEBFF.toInt()
                "Voidsilver" -> 0xFFC9D5F2.toInt()
                "Chronal Crystal" -> 0xFFFFD27A.toInt()
                "Lifeweave" -> 0xFF8BE0A2.toInt()
                "Stellar Bone" -> 0xFFFFA5D0.toInt()
                else -> 0xFFB18CFF.toInt()
            }
            val cx = ox + (cell.x + 0.5f) * s + dw * 11f * dp
            val cy = oy + (cell.y + 0.5f) * s - dz * s - dw * 6f * dp
            if (cx < -60f * dp || cx > width + 60f * dp || cy < -60f * dp || cy > height + 60f * dp) continue
            renderedCells++
            DimensionalSystems.projectVertices(angle + camera.xw + dw * 0.035f, angle * 0.73f + camera.yw + dz * 0.025f, angle * 0.51f + camera.zw, camera.xy, camera.xz, camera.yz, dimensionalVertexBuffer)
            dimensionalPath.reset()
            for (i in 0 until 16) for (axis in 0..3) {
                if (i and (1 shl axis) != 0) continue
                val j = i or (1 shl axis)
                val ai = i * 4
                val bi = j * 4
                val radius = 7f * dp
                dimensionalPath.moveTo(cx + dimensionalVertexBuffer[ai] * radius,
                    cy + dimensionalVertexBuffer[ai + 1] * radius - dimensionalVertexBuffer[ai + 2] * radius * 0.5f)
                dimensionalPath.lineTo(cx + dimensionalVertexBuffer[bi] * radius,
                    cy + dimensionalVertexBuffer[bi + 1] * radius - dimensionalVertexBuffer[bi + 2] * radius * 0.5f)
            }
            stroke.color = (alpha shl 24) or (color and 0x00FFFFFF)
            stroke.strokeWidth = 1f * dp
            canvas.drawPath(dimensionalPath, stroke)
            addPaint.color = (min(75, alpha / 3) shl 24) or (color and 0x00FFFFFF)
            canvas.drawCircle(cx, cy, 10f * dp, addPaint)
        }

        // Render persistent organisms in the active four-dimensional cross-section.
        var renderedLife = 0
        for (life in DimensionalSystems.lifeForms(w)) {
            if (!life.alive || renderedLife >= 100) continue
            val dz = life.z - state.observerZ
            val dw = life.w - state.observerW
            if (kotlin.math.abs(dz) > 12f || kotlin.math.abs(dw) > 12f) continue
            val px = ox + life.x * s + dw * 11f * dp
            val py = oy + life.y * s - dz * s - dw * 6f * dp
            if (px < -24f * dp || px > width + 24f * dp || py < -24f * dp || py > height + 24f * dp) continue
            renderedLife++
            val tint = when (life.species) {
                "Void Ray" -> 0xFF78C7FF.toInt()
                "Chronal Moth" -> 0xFFFFD27A.toInt()
                "Stellar Carapace" -> 0xFFFFA5D0.toInt()
                "Lifeweave Sylph" -> 0xFF8BE0A2.toInt()
                "Foldspace Stalker" -> 0xFFB18CFF.toInt()
                "Gravity Koi" -> 0xFFFFB86B.toInt()
                "Memory Wisp" -> 0xFFE6A7FF.toInt()
                else -> 0xFFB9F2C7.toInt()
            }
            addPaint.color = 0x553CEBFF
            canvas.drawCircle(px, py, 8f * dp, addPaint)
            fill.color = tint
            canvas.drawCircle(px, py, (2.2f + life.health / 100f * 1.8f) * dp, fill)
            stroke.color = tint
            stroke.strokeWidth = 1.1f * dp
            canvas.drawLine(px - 5f * dp, py, px + 5f * dp, py, stroke)
            canvas.drawLine(px, py - 5f * dp, px, py + 5f * dp, stroke)
        }

        // Screen-fixed four-axis compass: X/Y map plane, Z height, W the extra spatial direction.
        val cx = width - 35f * dp
        val cy = height - barH - 38f * dp
        stroke.strokeWidth = 1.8f * dp; stroke.color = 0xFFFFD27A.toInt()
        canvas.drawLine(cx, cy, cx + 17f * dp, cy, stroke)
        canvas.drawLine(cx, cy, cx, cy - 17f * dp, stroke)
        canvas.drawLine(cx, cy, cx - 10f * dp, cy + 9f * dp, stroke)
        stroke.color = 0xFFFFA86B.toInt()
        canvas.drawLine(cx, cy, cx - 11f * dp, cy - 12f * dp, stroke)
        stroke.color = 0xFF8CEBFF.toInt()
        canvas.drawLine(cx, cy, cx + 10f * dp, cy - 11f * dp, stroke)
        text.textSize = 9f * dp; text.color = 0xFF8CEBFF.toInt()
        canvas.drawText("W", cx + 15f * dp, cy - 14f * dp, text)
        text.textAlign = Paint.Align.CENTER
    }

    private fun drawLoading(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        // stars
        fill.color = 0xFFFFFFFFL.toInt()
        for (k in 0 until 40) {
            val sx = ((k * 7919) % 1000) / 1000f * width
            val sy = ((k * 104729) % 1000) / 1000f * height
            canvas.drawRect(sx, sy, sx + 2 * dp, sy + 2 * dp, fill)
        }
        // planet
        val r = min(width, height) * 0.18f
        fill.color = 0xFF2F7BD6L.toInt()
        canvas.drawCircle(cx, cy, r, fill)
        fill.color = 0xFF4C9A2AL.toInt()
        val sh = (frame * 0.02f)
        canvas.drawCircle(cx + sin(sh) * r * 0.4f, cy - r * 0.2f, r * 0.35f, fill)
        canvas.drawCircle(cx - sin(sh) * r * 0.3f, cy + r * 0.35f, r * 0.22f, fill)
        stroke.color = 0xFF9FE8FFL.toInt(); stroke.strokeWidth = 3f * dp
        canvas.drawCircle(cx, cy, r, stroke)
        // title
        text.textSize = 38f * dp
        text.style = Paint.Style.STROKE; text.strokeWidth = 8f * dp; text.color = 0xFF3A1A08L.toInt()
        canvas.drawText("LUO WORLD BOX", cx, cy - r - 36 * dp, text)
        text.style = Paint.Style.FILL; text.color = 0xFFFFA630L.toInt()
        canvas.drawText("LUO WORLD BOX", cx, cy - r - 36 * dp, text)
        text.textSize = 16f * dp; text.color = 0xFFFFB347L.toInt()
        canvas.drawText("•$loadingText", cx, cy + r + 44 * dp, text)
        text.textSize = 13f * dp; text.color = 0xFFD8E8FFL.toInt()
        canvas.drawText("Make sure to save your world before you go!", cx, cy + r + 72 * dp, text)
    }
}
