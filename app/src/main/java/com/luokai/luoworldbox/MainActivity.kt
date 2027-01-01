package com.luokai.luoworldbox

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.luokai.luoworldbox.core.Climate
import com.luokai.luoworldbox.core.BiomeSystems
import com.luokai.luoworldbox.core.GodSystems
import com.luokai.luoworldbox.core.WorldClimateSystems
import com.luokai.luoworldbox.core.civ.Content
import com.luokai.luoworldbox.core.civ.KnowledgeSystems
import com.luokai.luoworldbox.core.civ.ResearchField
import com.luokai.luoworldbox.core.civ.MicroVerseTechnology
import com.luokai.luoworldbox.core.civ.SkillTracks
import com.luokai.luoworldbox.core.civ.TechniqueSystems
import com.luokai.luoworldbox.core.civ.ElementalReactions
import com.luokai.luoworldbox.core.Job
import com.luokai.luoworldbox.core.Kind
import com.luokai.luoworldbox.core.Report
import com.luokai.luoworldbox.core.Sp
import com.luokai.luoworldbox.core.SaveStore
import com.luokai.luoworldbox.core.MetaSystems
import com.luokai.luoworldbox.core.IdentitySystems
import com.luokai.luoworldbox.core.PoliticsSystems
import com.luokai.luoworldbox.core.SubspeciesSystems
import com.luokai.luoworldbox.core.Tile
import com.luokai.luoworldbox.core.Template
import com.luokai.luoworldbox.core.Templates
import com.luokai.luoworldbox.core.WorldAges
import com.luokai.luoworldbox.core.CivilizationFocus
import com.luokai.luoworldbox.core.WorldCreatorSystems
import com.luokai.luoworldbox.core.TowerSystems
import com.luokai.luoworldbox.core.IslandWorldSystems
import com.luokai.luoworldbox.core.WorldMetaCatalog
import com.luokai.luoworldbox.core.WorldConfig
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity(), GameView.Host {

    private lateinit var view: GameView
    private lateinit var sfx: Sfx
    private lateinit var appUpdateManager: AppUpdateManager
    private val dialogPauseController = LuoUIControllers.WorldPauseManager()
    private val modalBackStack = LuoUIControllers.PanelManager<() -> Unit>(16)
    private val navigationDismissDialogs = java.util.WeakHashMap<AlertDialog, Boolean>()

    private val prefs by lazy { getSharedPreferences("luo", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        view = GameView(this, this)
        sfx = Sfx(this)
        view.sfx = sfx
        view.showBorders = prefs.getBoolean("borders", true)
        view.showMini = prefs.getBoolean("mini", true)
        view.minimapLayer = prefs.getInt("minimapLayer", 0).coerceIn(0, 4)
        sfx.enabled = prefs.getBoolean("sound", true)
        setContentView(view)
        enterImmersive()
        // Optional updates are checked quietly at startup and whenever connectivity returns.
        appUpdateManager = AppUpdateManager(this)
        appUpdateManager.start()

        Thread {
            val hasAutosave = SaveStore.exists(filesDir, SaveStore.AUTO)
            var loadOutOfMemory = false
            val saved = try {
                SaveStore.load(filesDir, SaveStore.AUTO)
            } catch (e: OutOfMemoryError) {
                loadOutOfMemory = true
                null
            }
            if (saved != null) {
                view.loadWorld(saved)
            } else if (hasAutosave) {
                // Never silently replace an unreadable autosave with a fresh world.
                val message = if (loadOutOfMemory)
                    "There is not enough memory to open your autosave. The save file has been preserved."
                else
                    "Your autosave could not be read. The original save file has been preserved and was not overwritten."
                runOnUiThread {
                    view.reportLoadFailure(message)
                    if (!isFinishing && !isDestroyed) {
                        AlertDialog.Builder(this)
                            .setTitle("World save could not be opened")
                            .setMessage("$message\n\nYou can retry later or create a new world. The existing autosave may be replaced when the new world is next saved.")
                            .setPositiveButton("Create a new world") { _, _ ->
                                view.newWorld(Templates.ALL[0].cfg.copyConfig())
                            }
                            .setNegativeButton("Keep saved world", null)
                            .let(::present)
                    }
                }
            } else {
                view.newWorld(Templates.ALL[0].cfg.copyConfig())
                runOnUiThread { showWelcome() }
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        enterImmersive()
        if (::view.isInitialized) view.appPaused = dialogPauseController.isOpen
        if (::appUpdateManager.isInitialized) appUpdateManager.onResume()
    }

    override fun onPause() {
        super.onPause()
        if (::view.isInitialized) {
            view.appPaused = true
            view.saveNowBlocking()
        }
    }

    override fun onDestroy() {
        if (::appUpdateManager.isInitialized) appUpdateManager.stop()
        super.onDestroy()
        if (::sfx.isInitialized) sfx.release()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersive()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!view.closePanelIfOpen()) {
            val restoreParent = modalBackStack.pop()
            if (restoreParent != null) restoreParent() else openMenu()
        }
    }

    @Suppress("DEPRECATION")
    private fun enterImmersive() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // ------------------------------------------------------------------ dialog plumbing
    private fun present(b: AlertDialog.Builder): AlertDialog {
        val d = b.create()
        dialogPauseController.opened(view.appPaused)
        view.appPaused = true
        d.setOnDismissListener {
            // Nested dialogs share one pause lease and restore the original state
            // only after the final dialog has closed.
            dialogPauseController.closed()?.let { restored -> view.appPaused = restored }
            enterImmersive()
            val dismissedForNavigation = navigationDismissDialogs.remove(d) == true
            if (!dismissedForNavigation) {
                val restoreParent = modalBackStack.pop()
                if (restoreParent != null) {
                    window.decorView.post {
                        if (!isFinishing && !isDestroyed) restoreParent()
                    }
                }
            }
        }
        d.show()
        LuoUITheme.applyDialog(d, this)
        return d
    }

    override fun showInfo(title: String, text: String) {
        runOnUiThread { view.showPanel(title, text) }
    }

    override fun confirmPower(name: String, onResult: (Boolean) -> Unit) {
        runOnUiThread {
            present(AlertDialog.Builder(this)
                .setTitle("Arm destructive power?")
                .setMessage("${name} can permanently damage terrain, buildings or living creatures. This action cannot be undone. Save a recovery copy first if you want to preserve the current world state.")
                .setPositiveButton("ARM POWER") { _, _ -> onResult(true) }
                .setNegativeButton("CANCEL") { _, _ -> onResult(false) })
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ------------------------------------------------------------------ WorldBox-inspired atlas and secondary panels
    private data class AtlasEntry(
        val title: String,
        val metric: String,
        val detail: String,
        val section: String = "",
        val action: () -> Unit
    )

    private class AtlasBannerView(
        context: Context,
        private val heading: String,
        private val caption: String
    ) : View(context) {
        private val d = context.resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(resolveSize((320 * d).toInt(), widthMeasureSpec), (88 * d).toInt())
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val radius = 12 * d
            paint.shader = LinearGradient(0f, 0f, w, h,
                intArrayOf(LuoUITheme.ELEVATED, LuoUITheme.SECONDARY, LuoUITheme.PANEL),
                null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(RectF(0f, 0f, w, h), radius, radius, paint)
            paint.shader = null

            // Original Luo pixel-landscape motif: layered hills, ruins and stars.
            val baseY = h * 0.70f
            paint.color = 0x33555E69
            canvas.drawRect(w * 0.54f, baseY, w, h, paint)
            paint.color = 0xAA14171C.toInt()
            canvas.drawRect(w * 0.67f, h * 0.58f, w, h, paint)
            paint.color = LuoUITheme.BORDER
            for (i in 0..7) {
                val x = w * 0.67f + i * 7f * d
                val y = h * (0.58f + (i % 3) * 0.045f)
                canvas.drawRect(x, y, x + 5f * d, y + 5f * d, paint)
            }
            paint.color = LuoUITheme.GOLD
            for (i in 0..5) {
                val x = w * 0.76f + i * 13f * d
                val y = h * (0.18f + (i % 2) * 0.14f)
                canvas.drawRect(x, y, x + 2f * d, y + 2f * d, paint)
            }
            paint.textAlign = Paint.Align.LEFT
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = 18f * d
            paint.color = LuoUITheme.GOLD
            canvas.drawText(heading, 14f * d, 34f * d, paint)
            paint.typeface = Typeface.DEFAULT
            paint.textSize = 10f * d
            paint.color = LuoUITheme.TEXT
            val safeCaption = if (paint.measureText(caption) > w - 28f * d) caption.take(42) + "…" else caption
            canvas.drawText(safeCaption, 14f * d, 55f * d, paint)
        }
    }

    @Suppress("UNUSED_PARAMETER")
    private fun panelSurface(color: Int = LuoUITheme.PANEL): GradientDrawable =
        LuoUITheme.surface(this, LuoUITheme.ELEVATED, 12f)

    private fun showAtlasPanel(title: String, subtitle: String, entries: List<AtlasEntry>) {
        view.showCanvasMenu(title, subtitle, entries.map {
            CanvasMenuEntry(it.title, it.metric, it.detail, it.action)
        })
    }

    /**
     * Centered, scrollable modal for top-level management menus. Object dossiers
     * continue to use the in-world side inspector; global control rooms use this.
     */
    private fun showAtlasModal(title: String, subtitle: String, entries: List<AtlasEntry>) {
        val root = LuoUIComponents.verticalContent(this, LuoUITheme.Spacing.ModalInsetDp)
        val secondaryLabels = ArrayList<TextView>()
        val intro = LuoUIComponents.label(this, subtitle, primary = false, sizeSp = 13f)
        secondaryLabels.add(intro)
        root.addView(intro)
        var dialog: AlertDialog? = null
        var currentSection = ""
        for (entry in entries) {
            if (entry.section.isNotBlank() && entry.section != currentSection) {
                currentSection = entry.section
                val heading = LuoUIComponents.label(this, currentSection, primary = false, sizeSp = 11f)
                secondaryLabels.add(heading)
                root.addView(heading, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(if (root.childCount == 1) 0 else 10)
                    bottomMargin = dp(5)
                })
            }
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                isClickable = true
                isFocusable = true
                minimumHeight = dp(LuoUITheme.Spacing.CardMinHeightDp)
                setPadding(dp(LuoUITheme.Spacing.CardPaddingDp), dp(9), dp(LuoUITheme.Spacing.CardPaddingDp), dp(9))
                background = LuoUITheme.interactiveSurface(this@MainActivity, LuoUITheme.SECONDARY, LuoUITheme.Shapes.CardRadiusDp)
                setOnClickListener {
                    // Keep this menu in the back stack while its destination opens.
                    modalBackStack.push { showAtlasModal(title, subtitle, entries) }
                    dialog?.let {
                        navigationDismissDialogs[it] = true
                        it.dismiss()
                    }
                    entry.action()
                }
            }
            card.addView(LuoUIComponents.label(this, entry.title, primary = true, sizeSp = LuoUITheme.Typography.CardTitleSp))
            val metric = LuoUIComponents.label(this, entry.metric, primary = false, sizeSp = LuoUITheme.Typography.MetadataSp)
            val detail = LuoUIComponents.label(this, entry.detail, primary = false, sizeSp = LuoUITheme.Typography.DescriptionSp)
            secondaryLabels.add(metric)
            secondaryLabels.add(detail)
            card.addView(metric)
            card.addView(detail)
            root.addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(LuoUITheme.Spacing.CardGapDp) })
        }
        val content = LuoUIComponents.scrollable(this, root)
        dialog = present(AlertDialog.Builder(this)
            .setTitle(title)
            .setView(content)
            .setNegativeButton("Close", null))
        // The dialog's generic tree pass gives all text a readable default;
        // reapply hierarchy colors for subtitles and descriptive metadata.
        secondaryLabels.forEach { LuoUITheme.styleText(it, primary = false) }
    }

    private fun showAtlasText(title: String, subtitle: String, body: String) {
        view.showPanel(title, subtitle + "\n\n" + body)
    }

    override fun openMenu() {
        runOnUiThread { showWorldAtlas() }
    }

    private fun showWorldAtlas() {
        val entries = listOf(
            AtlasEntry("📘  Player handbook", "START HERE · CONTROLS · DISCOVERY", "Learn the essential controls, understand the simulation, and find the major systems without hunting through menus", section = "WORLD CONTROL") { showWelcome() },
            AtlasEntry("🌍  World overview", "THE LIVING WORLD", "Population, ecology, age, deaths and notable inhabitants", section = "WORLD CONTROL") { showOverview() },
            AtlasEntry("🎛  Creator controls", "PRECISION · CAMERA · RECOVERY", "Focus the camera, tune inspection precision, and undo or redo safe terrain edits", section = "WORLD CONTROL") { showCreatorControls() },
            AtlasEntry("🌎  World Creator Studio", "DIRECT WORLD AUTHORITY", "Set the age, guide civilization priorities, awaken evolution and control global laws", section = "WORLD CONTROL") { showWorldCreatorStudio() },

            AtlasEntry("🌿  Biomes & ecology", "31 BIOME & TERRAIN REGIONS", "Climate-driven habitats, fertility, movement, spirit qi and environmental hazards", section = "ENVIRONMENT & GEOGRAPHY") {
                showAtlasText("Biomes & ecology", "31 regions including five special spawner and spirit biomes", BiomeSystems.summary())
            },
            AtlasEntry("🌦  Seasons & weather", "LATITUDE-AWARE CLIMATE", "Opposite hemisphere seasons, regional weather, harvest cycles and creature climate adaptation", section = "ENVIRONMENT & GEOGRAPHY") {
                view.queryGame({ w -> WorldClimateSystems.atlasSummary(w) }) {
                    showAtlasText("Seasons & weather", "A living climate system across both hemispheres", it)
                }
            },
            AtlasEntry("🌤  Sky islands & dimensions", "FLOATING WORLDS · CROSS-REALM TRAVEL", "Inspect floating islands, their linked world boxes, altitude and spatial boundaries", section = "ENVIRONMENT & GEOGRAPHY") { showSkyIslands() },
            AtlasEntry("⚖️  World laws & ages", "WORLD RULES", "Change simulation laws or inspect the seven world ages", section = "ENVIRONMENT & GEOGRAPHY") { showRulesHub() },

            AtlasEntry("👑  Kingdoms & diplomacy", "POLITICAL MAP", "Kingdom directory, rulers, borders, rivals and active wars", section = "CIVILIZATIONS & HISTORY") { showKingdoms() },
            AtlasEntry("🧭  World meta directory", "ALL LIVING & HISTORICAL ENTITIES", "One index for kingdoms, settlements, families, subspecies, identities, armies, wars, sects, sky islands, 4D structures and organisms, and divine beings", section = "CIVILIZATIONS & HISTORY") { showMetaDirectory() },
            AtlasEntry("🏘  Cities & settlements", "SETTLEMENT ATLAS", "Population, housing, resources, buildings and local research", section = "CIVILIZATIONS & HISTORY") { showCities() },
            AtlasEntry("⚔️  Wars & military", "CONFLICT RECORDS", "Active wars, kingdom forces and military population", section = "CIVILIZATIONS & HISTORY") { showWars() },
            AtlasEntry("🛡  Armies & commanders", "ORGANIZED MILITARY", "Persistent army groups, captains, soldiers, targets and battle records", section = "CIVILIZATIONS & HISTORY") { showArmies() },
            AtlasEntry("🤝  Alliances & diplomacy", "KINGDOM RELATIONSHIPS", "Treaties, trust, grievances, coalition membership and shared wars", section = "CIVILIZATIONS & HISTORY") { showAlliances() },
            AtlasEntry("📜  Political plans & plots", "INTENT BEFORE ACTION", "Inspect war preparations, progress, interruptions and political outcomes", section = "CIVILIZATIONS & HISTORY") { showPlans() },
            AtlasEntry("🗣  Cultures, languages & religions", "SHARED CIVILIZATION IDENTITY", "Identity groups spread, convert, split and shape kingdom temperament", section = "CIVILIZATIONS & HISTORY") { showIdentities() },
            AtlasEntry("👨‍👩‍👧‍👦  Families & genealogy", "BLOODLINES", "Founding houses, descendants, generations and family histories", section = "CIVILIZATIONS & HISTORY") { showFamilies() },
            AtlasEntry("🏰  Clans & chiefs", "FAMILY HOUSES", "Families gather into local clans with chiefs, influence and renown", section = "CIVILIZATIONS & HISTORY") { showClans() },
            AtlasEntry("🏛  Civilizations & knowledge", "12 ERAS · ${Content.TECHS.size} TECHNOLOGIES", "Civilization progress, research and the technology tree", section = "CIVILIZATIONS & HISTORY") { showCivilizations() },
            AtlasEntry("🧠  Research disciplines", "${ResearchField.values().size} FIELDS · ${Content.TECHS.size} TECHNOLOGIES", "Scholar mastery, specialized institutions, research affinity and knowledge branches", section = "CIVILIZATIONS & HISTORY") { showResearchDisciplines() },
            AtlasEntry("📜  World history", "CHRONICLE", "Read the events that shaped this world", section = "CIVILIZATIONS & HISTORY") { showHistory() },
            AtlasEntry("📈  Population graph", "WORLD DEMOGRAPHICS", "Follow population changes through simulation time", section = "CIVILIZATIONS & HISTORY") { showGraph() },

            AtlasEntry("⚜  Gods, demigods & pantheon", "LIVING DIVINE ROSTER", "Meet mythic gods, track worship and influence, and inspect mortal ascensions", section = "LUO'S WORLD SYSTEMS") {
                view.queryGame({ w -> GodSystems.summary(w) }) {
                    showAtlasText("Gods & demigods", "Living pantheon · divine lineage · mortal ascension", it)
                }
            },
            AtlasEntry("🏯  Tower of 99 Trials", "99 FLOORS · 11 ARCS · 3 PHASES EACH", "Plant a legendary tower where creatures risk their lives for permanent evolution", section = "LUO'S WORLD SYSTEMS") { showTowerStatus() },
            AtlasEntry("🧘  Cultivation & sects", "SPIRITUAL PROGRESSION", "Ten cultivation realms, sects, masters and strongest cultivators", section = "LUO'S WORLD SYSTEMS") { showCultivation() },
            AtlasEntry("✨  Magic & elements", "NINE ELEMENTS", "Awakened magic users, elemental affinity, mana and known spells", section = "LUO'S WORLD SYSTEMS") { showMagic() },
            AtlasEntry("📚  Knowledge archive", "LUO CONTENT DATABASE", "Browse buildings, equipment, spells, realms, species and other world content", section = "LUO'S WORLD SYSTEMS") { showKnowledgeHub() },

            AtlasEntry("🗺  Create a new world", "WORLD GENERATION", "Choose a template and tune terrain, climate and world size", section = "ARCHIVE & SETTINGS") { showTemplates() },
            AtlasEntry("💾  Save & load", "WORLD ARCHIVE", "Manage the three manual save slots", section = "ARCHIVE & SETTINGS") { showSaveHub() },
            AtlasEntry("⚙️  Settings & help", "INTERFACE", "Map layers, minimap, sound, controls and project information", section = "ARCHIVE & SETTINGS") { showSettingsHub() }
        )
        showAtlasModal("LUO WORLD ATLAS", "A living-world control room • Select a record or system to inspect", entries)
    }

    private fun showMetaDirectory() {
        view.queryGameSnapshot({ world -> WorldMetaCatalog.snapshot(world) }) { records ->
            val snapshot = records.orEmpty()
            if (snapshot.isEmpty()) {
                showAtlasText("WORLD META DIRECTORY", "Living-world records", "No meta objects have been recorded yet. Let creatures establish settlements and identities, or create the first Luo world structures.")
                return@queryGameSnapshot
            }
            val entries = snapshot.map { record ->
                val state = if (record.active) "ACTIVE" else "HISTORICAL"
                AtlasEntry(
                    record.name,
                    "${record.key.kind.label.uppercase()}  ·  $state  ·  ID ${record.key.id}",
                    record.detail,
                    section = record.key.kind.section
                ) {
                    val x = record.worldX
                    val y = record.worldY
                    if (x != null && y != null) view.focusAt(x, y)
                    showAtlasText(
                        record.name,
                        "${record.key.kind.label} · ${if (record.active) "Current" else "Historical"} record · ID ${record.key.id}",
                        record.detail
                    )
                }
            }
            showAtlasModal(
                "WORLD META DIRECTORY",
                "${snapshot.size} records across the living world · Select any record to inspect it and focus its location when available",
                entries
            )
        }
    }

    private fun showSkyIslands() {
        view.queryGame({ world ->
            val linkedWorlds = IslandWorldSystems.allWorlds(world).associate { it.first to it.second }
            if (world.islands.isEmpty()) {
                "No sky islands are currently recorded in this world. Floating regions will appear here once the world has an island record."
            } else buildString {
                appendLine("${world.islands.size} floating island${if (world.islands.size == 1) "" else "s"} recorded")
                appendLine("${linkedWorlds.size} linked island world${if (linkedWorlds.size == 1) "" else "s"} currently available")
                appendLine()
                for (island in world.islands.sortedBy { it.id }) {
                    val child = linkedWorlds[island.id]
                    appendLine("SKY ISLAND ${island.id}")
                    appendLine("Center: ${island.cx.toInt()}, ${island.cy.toInt()}  •  Radius: ${island.r.toInt()} tiles")
                    appendLine("Altitude: ${"%.1f".format(island.alt)}  •  Bounds: ${island.x0},${island.y0} → ${island.x1},${island.y1}")
                    if (child != null) appendLine("Linked world: ${child.w} × ${child.h} tiles")
                    else appendLine("Linked world: awaiting initialization")
                    appendLine()
                }
                append("Island regions are simulated as their own world boxes and remain connected to the main world through the island travel system.")
            }
        }) {
            showAtlasText("SKY ISLANDS & DIMENSIONS", "Floating regions · linked world boxes · spatial travel", it)
        }
    }

    private fun showCreatorControls() {
        val entries = listOf(
            AtlasEntry("🎯  Focus largest settlement", "CAMERA NAVIGATION", "Center the camera on the most populated settlement") {
                view.queryGame({ w -> w.villages.maxByOrNull { it.pop }?.let { "${it.cx}|${it.cy}" } ?: "" }) { raw ->
                    val p = raw.split("|")
                    val x = p.getOrNull(0)?.toFloatOrNull()
                    val y = p.getOrNull(1)?.toFloatOrNull()
                    if (x != null && y != null) view.focusAt(x, y, 9f * resources.displayMetrics.density)
                    else toast("No settlement exists yet")
                }
            },
            AtlasEntry("🌐  Center on world", "CAMERA NAVIGATION", "Return to the geometric center of the current world") {
                view.queryGame({ w -> "${w.w}|${w.h}" }) { raw ->
                    val p = raw.split("|")
                    val worldW = p.getOrNull(0)?.toFloatOrNull() ?: return@queryGame
                    val worldH = p.getOrNull(1)?.toFloatOrNull() ?: return@queryGame
                    view.focusAt(worldW / 2f, worldH / 2f)
                }
            },
            AtlasEntry("🗺  Fit entire world", "CAMERA NAVIGATION", "Frame the complete map in the current screen") { view.fitWorld() },
            AtlasEntry("⌖  Go to coordinates", "PRECISE CAMERA NAVIGATION", "Enter exact X and Y world coordinates to move the camera to a precise location") { showCoordinateNavigator() },
            AtlasEntry("＋  Zoom in", "CAMERA NAVIGATION", "Increase magnification around the current view center") { view.zoomBy(1.35f) },
            AtlasEntry("－  Zoom out", "CAMERA NAVIGATION", "Reveal more of the surrounding world") { view.zoomBy(0.74f) },
            AtlasEntry("🖌  Brush · 1 tile", "FINE WORLD EDITING", "Set the smallest terrain brush for single-tile adjustments") { view.setBrushSize(1); toast("Brush size: 1") },
            AtlasEntry("🖌  Brush · 2 tiles", "FINE WORLD EDITING", "Set a compact brush for small terrain edits") { view.setBrushSize(2); toast("Brush size: 2") },
            AtlasEntry("🖌  Brush · 3 tiles", "STANDARD WORLD EDITING", "Set a balanced brush for normal terrain shaping") { view.setBrushSize(3); toast("Brush size: 3") },
            AtlasEntry("🖌  Brush · 5 tiles", "BROAD WORLD EDITING", "Set a wider brush for regional terrain shaping") { view.setBrushSize(5); toast("Brush size: 5") },
            AtlasEntry("🖌  Brush · 8 tiles", "LARGE WORLD EDITING", "Set the largest brush for broad terrain changes") { view.setBrushSize(8); toast("Brush size: 8") },
            AtlasEntry("🔍  Tight inspection · 8 dp", "PRECISE TARGETING", "Inspect small targets in crowded areas") {
                view.setInspectionPrecision(8f); toast("Inspection precision: tight")
            },
            AtlasEntry("🔎  Balanced inspection · 18 dp", "DEFAULT TARGETING", "Use the normal selection radius") {
                view.setInspectionPrecision(18f); toast("Inspection precision: balanced")
            },
            AtlasEntry("🧭  Comfortable inspection · 30 dp", "EASIER TARGETING", "Widen the hit radius for small or distant targets") {
                view.setInspectionPrecision(30f); toast("Inspection precision: comfortable")
            },
            AtlasEntry("↶  Undo terrain stroke", "${view.undoCount} AVAILABLE · MAX 15", "Restore supported terrain strokes; tiles changed by the simulation since the stroke are safely skipped") { view.undoEdit() },
            AtlasEntry("↷  Redo terrain stroke", "${view.redoCount} AVAILABLE", "Reapply unchanged tiles from the last terrain stroke that you undid") { view.redoEdit() },
            AtlasEntry("✋  Clear selected power", "RETURN TO INSPECTION & PAN", "Stop painting without changing the world") {
                view.clearSelectedPower(); toast("Power cleared · inspection and camera mode")
            },
            AtlasEntry("🛡  Destructive power protection", "CONFIRM BEFORE ARMING", "Destructive powers now require an explicit confirmation and remind you to save first") {
                view.showPanel("CREATOR SAFETY", "Destructive powers such as bombs, black holes, earthquakes and tectonic rifts require a confirmation before they can be selected. They are not covered by terrain undo. Save a manual recovery copy before using them.\n\nTerrain undo is limited to supported terrain brushes and restores the terrain and fire state.")
            },
            AtlasEntry("💾  Save a recovery copy", "WORLD ARCHIVE", "Open a manual save slot before a major or destructive edit") { showSlots(true) }
        )
        showAtlasModal("CREATOR CONTROL SUITE", "Precise tools for shaping, navigating and safely recovering your world", entries)
    }

    private fun showCoordinateNavigator() {
        val xInput = EditText(this).apply {
            hint = "X coordinate"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setSingleLine(true)
        }
        val yInput = EditText(this).apply {
            hint = "Y coordinate"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setSingleLine(true)
        }
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, 0, pad, 0)
            addView(xInput)
            addView(yInput)
        }
        present(AlertDialog.Builder(this)
            .setTitle("GO TO WORLD COORDINATES")
            .setMessage("Enter a tile coordinate. The current zoom level will be preserved.")
            .setView(fields)
            .setPositiveButton("GO") { _, _ ->
                val x = xInput.text.toString().toFloatOrNull()
                val y = yInput.text.toString().toFloatOrNull()
                if (x == null || y == null) {
                    toast("Enter valid X and Y coordinates")
                } else {
                    view.queryGame({ w -> "${w.w}|${w.h}" }) { dimensions ->
                        val size = dimensions.split("|")
                        val worldW = size.getOrNull(0)?.toIntOrNull() ?: return@queryGame
                        val worldH = size.getOrNull(1)?.toIntOrNull() ?: return@queryGame
                        if (x < 0f || y < 0f || x >= worldW || y >= worldH) {
                            toast("Coordinates must be inside 0–${worldW - 1}, 0–${worldH - 1}")
                        } else {
                            view.focusAt(x, y)
                            toast("Camera moved to X ${x.toInt()}, Y ${y.toInt()}")
                        }
                    }
                }
            }
            .setNegativeButton("CANCEL", null))
    }

    private fun showWorldCreatorStudio() {
        showAtlasModal("WORLD CREATOR STUDIO", "Direct authority over the living world", listOf(
            AtlasEntry("⌛  Choose world age", "SEVEN WORLD AGES", "Immediately move the simulation into any age, from Hope to Wonders") { showCreatorAgePicker() },
            AtlasEntry("🏛  Civilization focus", "FIVE GLOBAL DIRECTIONS", "Guide all current settlements toward balanced, scholarly, spiritual, martial or mercantile priorities") { showCreatorFocusPicker() },
            AtlasEntry("🧬  Evolution surge", "WORLD-WIDE CREATURE BLESSING", "Awaken latent talent, assign elemental affinity to newly awakened creatures, restore qi and mana, and heal the living") { applyEvolutionSurge() },
            AtlasEntry("🌊  Spirit Tide", "REPLENISH THE LEY NETWORK", "Restore the world's qi veins and strengthen every living cultivator") { applySpiritTide() },
            AtlasEntry("⚖️  World laws", "GLOBAL SIMULATION RULES", "Control aging, hunger, reproduction, fire, wars, immortality and explosive deaths") { showLaws() },
            AtlasEntry("🏯  Tower of 99 Trials", "LEGENDARY INHERITANCE GROUND", "Inspect towers, challengers, floor progress, deaths and ascensions") { showTowerStatus() },
            AtlasEntry("✥  Relocate a creature", "TWO-TAP OBJECT MANIPULATION", "Select a living creature, then choose a safe destination. Identity and progression are preserved.") { view.beginCreatureRelocation() },
            AtlasEntry("↶  Undo creature relocation", "OBJECT RECOVERY", "Return the last relocated creature to its previous coordinates, unless it has moved since") { view.undoCreatureRelocation() },
            AtlasEntry("↷  Redo creature relocation", "OBJECT RECOVERY", "Restore the last undone relocation when the creature has not moved since") { view.redoCreatureRelocation() },
            AtlasEntry("✕  Cancel relocation", "OBJECT MANIPULATION", "Exit relocation mode without moving anything") { view.cancelCreatureRelocation() }
        ))
    }

    private fun showCreatorAgePicker() {
        showAtlasModal("CHOOSE WORLD AGE", "Select an age to reshape the world's era and civilization potential",
            WorldAges.ALL.mapIndexed { index, age ->
                AtlasEntry(age.name, "AGE ${index + 1} OF ${WorldAges.ALL.size}", age.blurb) {
                    view.postGame { w ->
                        val chosen = WorldCreatorSystems.setAge(w, index)
                        runOnUiThread { toast("World age: " + WorldAges.ALL[chosen].name) }
                    }
                }
            })
    }

    private fun showCreatorFocusPicker() {
        val labels = arrayOf("Balanced", "Scholarly", "Spiritual", "Martial", "Mercantile")
        val focuses = CivilizationFocus.values()
        showAtlasModal("CIVILIZATION FOCUS", "Choose the dominant direction for settlements across the world",
            labels.mapIndexed { index, label ->
                AtlasEntry(label, "GLOBAL CIVILIZATION POLICY", "Guide settlement priorities toward $label development") {
                    val focus = focuses[index]
                    view.postGame { w ->
                        val count = WorldCreatorSystems.setCivilizationFocus(w, focus)
                        runOnUiThread { toast(focus.name.lowercase() + " focus applied to " + count + " settlements") }
                    }
                }
            })
    }

    private fun applyEvolutionSurge() {
        view.postGame { w ->
            val count = WorldCreatorSystems.evolutionSurge(w)
            runOnUiThread { toast("Evolution surge reached " + count + " living creatures") }
        }
    }

    private fun applySpiritTide() {
        view.postGame { w ->
            val count = WorldCreatorSystems.spiritTide(w)
            runOnUiThread { toast("Spirit Tide empowered " + count + " cultivators") }
        }
    }

    private fun showTowerStatus() {
        view.queryGame({ w ->
            val arcs = TowerSystems.allFloors().filter { (it.number - 1) % 9 == 0 }
                .joinToString("\n") { it.arcName + " — floors " + it.number + "–" + (it.number + 8) }
            TowerSystems.summary(w) +
                "\n\nTHE ELEVEN ARCS\n" + arcs +
                "\n\nEach floor contains three encounters: Trial of Arrival, Core Trial and Guardian Trial. Creatures near the gate enter automatically. Victories grant permanent mastery; exhausting three attempts can mean death.\n\nTO PLANT\nChoose Tower of 99 Trials in the Civilization, Magic and Cultivation power tab, then tap open solid land. The tower rises from the ground in a 14-second emergence sequence."
        }) { showAtlasText("TOWER OF 99 TRIALS", "11 ARCS · 99 FLOORS · 297 ENCOUNTER PHASES", it) }
    }

    private fun showOverview() {
        view.queryGame({ w ->
            Report.stats(w) + "\n— Population highlights —\n" + Report.interesting(w) +
                "\n— Age distribution —\n" + Report.pyramid(w)
        }) { showAtlasText("WORLD OVERVIEW", "Current state of the simulation", it) }
    }

    private fun showKingdoms() {
        view.queryGame({ w ->
            w.kingdoms.sortedByDescending { it.pop }.joinToString("\n") { k ->
                listOf(k.id, k.name, Sp.all[k.speciesId].name, k.pop, k.villages, k.kingName, k.founded).joinToString("\t")
            }
        }) { raw ->
            val entries = raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
                val f = line.split("\t")
                if (f.size < 7) null else {
                    val id = f[0].toIntOrNull() ?: return@mapNotNull null
                    AtlasEntry("👑  ${f[1]}", "${f[2]}  •  ${f[3]} inhabitants  •  ${f[4]} settlements",
                        "Ruler: ${f[5]}  •  Founded in year ${f[6]}") { showKingdomDetails(id) }
                }
            }
            if (entries.isEmpty()) {
                showAtlasText("KINGDOMS", "Political directory", "No kingdoms have formed yet. Give sapient creatures time to establish settlements.")
            } else showAtlasPanel("KINGDOMS", "${entries.size} political entities • Select a kingdom for its full record", entries)
        }
    }

    private fun showKingdomDetails(id: Int) {
        view.queryGame({ w ->
            val k = w.kingdomById(id) ?: return@queryGame "This kingdom no longer exists."
            val enemies = w.kingdoms.filter { it.id != k.id && w.atWar(k.id, it.id) }
            buildString {
                appendLine(k.name)
                appendLine("${Sp.all[k.speciesId].name} kingdom")
                appendLine()
                appendLine("Population: ${k.pop}")
                appendLine("Settlements: ${k.villages}")
                appendLine("Founded: year ${k.founded}")
                appendLine("Ruler: ${k.kingName}")
                appendLine("Capital: ${w.villageById(k.capitalId)?.name ?: "Not established"}")
                appendLine()
                appendLine("Diplomatic status")
                appendLine(if (enemies.isEmpty()) "At peace with every known kingdom" else "At war with: " + enemies.joinToString { it.name })
                appendLine()
                appendLine("Settlements")
                for (v in w.villages.filter { it.kingdomId == k.id }.sortedByDescending { it.pop }) {
                    appendLine("• ${v.name} — ${v.pop} people, ${v.houses.size} houses, ${v.gold} gold")
                }
                val soldiers = w.creatures.count { it.alive && it.kingdomId == k.id && it.job == Job.SOLDIER }
                appendLine()
                appendLine("Military population: $soldiers soldiers")
            }
        }) { showAtlasText("KINGDOM RECORD", "Political entity • live simulation data", it) }
    }

    private fun showCities() {
        view.queryGame({ w ->
            w.villages.sortedByDescending { it.pop }.joinToString("\n") { v ->
                listOf(v.id, v.name, Sp.all[v.speciesId].name, v.pop, v.capacity, v.era,
                    w.kingdomById(v.kingdomId)?.name ?: "Independent", v.techCount()).joinToString("\t")
            }
        }) { raw ->
            val entries = raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
                val f = line.split("\t")
                if (f.size < 8) null else {
                    val id = f[0].toIntOrNull() ?: return@mapNotNull null
                    val era = f[5].toIntOrNull() ?: 0
                    AtlasEntry("🏘  ${f[1]}", "${f[3]} / ${f[4]} population capacity  •  ${f[2]}",
                        "${f[6]}  •  ${f[7]} technologies known  •  ${Content.ERAS[era.coerceIn(Content.ERAS.indices)].name}") {
                        showCityDetails(id)
                    }
                }
            }
            if (entries.isEmpty()) showAtlasText("SETTLEMENTS", "City directory", "No settlements have been founded yet.")
            else showAtlasPanel("SETTLEMENTS", "${entries.size} settlements • Select one to inspect its economy and research", entries)
        }
    }

    private fun showCityDetails(id: Int) {
        view.queryGame({ w ->
            val v = w.villageById(id) ?: return@queryGame "MISSING|This settlement no longer exists."
            val report = Report.village(w, v) + "\n\nLocal identity\nKingdom: ${w.kingdomById(v.kingdomId)?.name ?: "Independent"}\nSect: ${w.sects.firstOrNull { it.id == v.sectId }?.name ?: "None"}"
            "${v.cx}|${v.cy}|$report"
        }) { raw ->
            val fields = raw.split("|", limit = 3)
            if (fields.size < 3) {
                showAtlasText("SETTLEMENT RECORD", "Economy • population • buildings • research", raw.removePrefix("MISSING|"))
                return@queryGame
            }
            val x = fields[0].toFloatOrNull() ?: 0f
            val y = fields[1].toFloatOrNull() ?: 0f
            val report = fields[2]
            showAtlasPanel("SETTLEMENT RECORD", "Live settlement intelligence • camera tools", listOf(
                AtlasEntry("📋  Full settlement report", "ECONOMY · POPULATION · RESEARCH", "Open the complete live record for this settlement") {
                    showAtlasText("SETTLEMENT RECORD", "Economy • population • buildings • research", report)
                },
                AtlasEntry("🎯  Focus settlement", "CAMERA NAVIGATION", "Center the camera on this settlement and zoom in for inspection") {
                    view.focusAt(x, y, 9f * resources.displayMetrics.density)
                },
                AtlasEntry("🗺  Locate settlement", "CAMERA NAVIGATION", "Center the camera on this settlement without changing zoom") {
                    view.focusAt(x, y)
                }
            ))
        }
    }

    private fun showWars() {
        view.queryGame({ w ->
            val records = PoliticsSystems.wars(w)
            val active = records.filter { it.endedYear < 0 }
            val soldiers = w.creatures.count { it.alive && it.job == Job.SOLDIER }
            val mages = w.creatures.count { it.alive && it.job == Job.MAGE }
            buildString {
                appendLine("MILITARY OVERVIEW")
                appendLine("Living soldiers: $soldiers")
                appendLine("Living mages: $mages")
                appendLine("Active wars: ${active.size}")
                appendLine()
                appendLine("ACTIVE FRONTS")
                if (active.isEmpty()) appendLine("No active wars. The world is currently at peace.")
                for (war in active) {
                    val a = w.kingdomById(war.kingdomAId)
                    val b = w.kingdomById(war.kingdomBId)
                    appendLine("⚔ ${war.kingdomAName} vs ${war.kingdomBName}")
                    appendLine("   Population: ${a?.pop ?: 0} vs ${b?.pop ?: 0}")
                    appendLine("   Estimated population decline during war: ${war.populationLossA} vs ${war.populationLossB}")
                    appendLine("   Started in year ${war.startedYear}")
                }
                appendLine()
                appendLine("RECENT WAR HISTORY")
                val ended = records.filter { it.endedYear >= 0 }.take(12)
                if (ended.isEmpty()) appendLine("No completed wars have been recorded yet.")
                for (war in ended) {
                    appendLine("${war.kingdomAName} vs ${war.kingdomBName}")
                    appendLine("   ${war.result} • years ${war.startedYear}–${war.endedYear}")
                    appendLine("   Population decline: ${war.populationLossA} / ${war.populationLossB}")
                }
            }
        }) { showAtlasText("WARS & MILITARY", "Active conflicts • outcomes • historical records", it) }
    }

    private fun showArmies() {
        view.queryGame({ w ->
            val alive = w.creatures.filter { it.alive }.associateBy { it.id }
            PoliticsSystems.armies(w).joinToString("\n") { army ->
                val kingdom = w.kingdomById(army.kingdomId)
                val current = army.soldierIds.count { id -> alive[id]?.let { it.job == Job.SOLDIER && it.kingdomId == army.kingdomId } == true }
                val captain = alive[army.captainId]?.name ?: "Vacant command"
                val target = w.kingdomById(army.targetKingdomId)?.name ?: "No active target"
                listOf(army.id, army.name, kingdom?.name ?: "Fallen kingdom", army.active,
                    current, army.soldierIds.size, captain, target, army.warsParticipated, army.formedYear).joinToString("\t")
            }
        }) { raw ->
            val entries = raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
                val f = line.split("\t")
                if (f.size < 10) null else {
                    val id = f[0].toIntOrNull() ?: return@mapNotNull null
                    AtlasEntry("🛡  ${f[1]}", "${f[2]}  •  ${f[4]} active / ${f[5]} recorded soldiers",
                        "Commander: ${f[6]}  •  Target: ${f[7]}  •  Wars participated: ${f[8]}") {
                        showArmyDetails(id)
                    }
                }
            }
            if (entries.isEmpty()) showAtlasText("ARMIES", "Military organizations", "No organized armies have formed. Kingdoms need at least three soldiers to assemble a host.")
            else showAtlasPanel("ARMIES & COMMANDERS", "${entries.size} recorded military organizations", entries)
        }
    }

    private fun showArmyDetails(id: Int) {
        view.queryGame({ w ->
            val army = PoliticsSystems.army(w, id) ?: return@queryGame "This army record no longer exists."
            val kingdom = w.kingdomById(army.kingdomId)
            val captain = w.creatures.firstOrNull { it.alive && it.id == army.captainId }
            val target = w.kingdomById(army.targetKingdomId)
            val members = army.soldierIds.mapNotNull { memberId ->
                w.creatures.firstOrNull { it.alive && it.id == memberId && it.kingdomId == army.kingdomId && it.job == Job.SOLDIER }
            }
            buildString {
                appendLine(army.name)
                appendLine("Kingdom: ${kingdom?.name ?: "Fallen kingdom"}")
                appendLine("Formed: year ${army.formedYear}")
                appendLine("Status: ${if (army.active) "Active" else "Disbanded in year ${army.disbandedYear}"}")
                appendLine("Commander: ${captain?.name ?: "No living commander"}")
                appendLine("Orders: ${target?.let { "Advance against ${it.name}" } ?: "Defend / no active war target"}")
                appendLine("Wars participated: ${army.warsParticipated}")
                appendLine("Recorded soldiers: ${army.soldierIds.size}")
                appendLine()
                appendLine("CURRENT ROSTER")
                if (members.isEmpty()) appendLine("No living soldiers currently remain in this army.")
                for (member in members.take(50)) {
                    appendLine("• ${member.name}  —  ${member.realm} realm, ${member.kills} kills")
                }
                if (members.size > 50) appendLine("…and ${members.size - 50} more living soldiers")
            }
        }) { showAtlasText("ARMY RECORD", "Commander • orders • roster • history", it) }
    }

    private fun showPlans() {
        view.queryGame({ w ->
            PoliticsSystems.plans(w).joinToString("\n") { plan ->
                val actor = w.kingdomById(plan.actorId)?.name ?: "Fallen kingdom"
                val target = w.kingdomById(plan.targetId)?.name ?: "Fallen kingdom"
                listOf(plan.id, actor, target, plan.startedYear, plan.durationYears,
                    plan.status, (plan.progress * 100).toInt(), plan.reason, plan.outcome).joinToString("\t")
            }
        }) { raw ->
            val entries = raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
                val f = line.split("\t")
                if (f.size < 9) null else {
                    val id = f[0].toIntOrNull() ?: return@mapNotNull null
                    val status = when (f[5].toIntOrNull()) {
                        1 -> "Completed"
                        2 -> "Cancelled"
                        else -> "In progress"
                    }
                    AtlasEntry("📜  ${f[1]} → ${f[2]}", "$status  •  ${f[6]}% prepared",
                        "${f[7]}  •  Began year ${f[3]}  •  ${f[4]} year preparation") {
                        showPlanDetails(id)
                    }
                }
            }
            if (entries.isEmpty()) showAtlasText("POLITICAL PLANS", "Plans and plots", "No political plans are active or recorded. Border tension, military investment and cultural hostility can trigger war preparations.")
            else showAtlasPanel("POLITICAL PLANS & PLOTS", "${entries.size} active and historical plans", entries)
        }
    }

    private fun showPlanDetails(id: Int) {
        view.queryGame({ w ->
            val plan = PoliticsSystems.plan(w, id) ?: return@queryGame "This plan no longer exists."
            val actor = w.kingdomById(plan.actorId)?.name ?: "Fallen kingdom"
            val target = w.kingdomById(plan.targetId)?.name ?: "Fallen kingdom"
            val status = when (plan.status) {
                1 -> "Completed"
                2 -> "Cancelled"
                else -> "Active"
            }
            buildString {
                appendLine("War preparation")
                appendLine("$actor → $target")
                appendLine()
                appendLine("Status: $status")
                appendLine("Progress: ${(plan.progress * 100).toInt()}%")
                appendLine("Started: year ${plan.startedYear}")
                appendLine("Preparation duration: ${plan.durationYears} years")
                appendLine("Completed: ${plan.completedYear.takeIf { it >= 0 } ?: "Not completed"}")
                appendLine()
                appendLine("REASONS")
                appendLine(plan.reason)
                appendLine()
                appendLine("OUTCOME")
                appendLine(plan.outcome.ifBlank { "The plan is still being prepared." })
                appendLine()
                appendLine("Plans can be interrupted if a kingdom falls, war becomes forbidden, or the two kingdoms form an alliance.")
            }
        }) { showAtlasText("POLITICAL PLAN", "Intent • preparation • outcome", it) }
    }

    private fun showAlliances() {
        view.queryGame({ w ->
            PoliticsSystems.alliances(w).joinToString("\n") { alliance ->
                val members = alliance.memberIds.mapNotNull { w.kingdomById(it)?.name }.joinToString(", ")
                listOf(alliance.id, alliance.name, alliance.foundedYear, alliance.dissolvedYear,
                    alliance.renown, alliance.warsWon, alliance.memberIds.size, members).joinToString("\t")
            }
        }) { raw ->
            val entries = raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
                val f = line.split("\t")
                if (f.size < 8) null else {
                    val id = f[0].toIntOrNull() ?: return@mapNotNull null
                    val endYear = f[3].toIntOrNull() ?: -1
                    val status = if (endYear < 0) "Active alliance" else "Dissolved in year ${f[3]}"
                    AtlasEntry("🤝  ${f[1]}", "${f[6]} kingdoms  •  ${f[4]} renown  •  ${f[5]} wars won",
                        "$status  •  Members: ${f[7]}") { showAllianceDetails(id) }
                }
            }
            if (entries.isEmpty()) showAtlasText("ALLIANCES", "Diplomatic relationships", "No alliances have formed yet. Kingdoms build trust through years of peace; long-term peace and shared enemies can bring them together.")
            else showAtlasPanel("ALLIANCES & DIPLOMACY", "${entries.size} current and historical accords", entries)
        }
    }

    private fun showAllianceDetails(id: Int) {
        view.queryGame({ w ->
            val alliance = PoliticsSystems.alliance(w, id) ?: return@queryGame "This alliance record no longer exists."
            val members = alliance.memberIds.mapNotNull { w.kingdomById(it) }
            buildString {
                appendLine(alliance.name)
                appendLine(if (alliance.dissolvedYear < 0) "Active coalition" else "Dissolved in year ${alliance.dissolvedYear}")
                appendLine("Founded: year ${alliance.foundedYear}")
                appendLine("Renown: ${alliance.renown}")
                appendLine("Wars won: ${alliance.warsWon}")
                appendLine()
                appendLine("MEMBER KINGDOMS")
                for (kingdom in members) {
                    appendLine("• ${kingdom.name} — ${kingdom.pop} people, ${kingdom.villages} settlements")
                }
                appendLine()
                appendLine("DIPLOMATIC RELATIONSHIPS")
                for (i in members.indices) for (j in i + 1 until members.size) {
                    val relation = PoliticsSystems.relation(w, members[i].id, members[j].id)
                    if (relation != null) {
                        appendLine("${members[i].name} ↔ ${members[j].name}")
                        appendLine("  Trust ${relation.trust.toInt()}  •  Opinion ${relation.opinion.toInt()}  •  Peaceful years ${relation.peaceYears}")
                    }
                }
                appendLine()
                appendLine("Allies join one another's wars. Kingdoms in the same alliance are protected from declaring war on each other.")
            }
        }) { showAtlasText("ALLIANCE RECORD", "Members • diplomatic standing • coalition history", it) }
    }

    private fun showIdentities() {
        showAtlasPanel("IDENTITY & LINEAGE ARCHIVE", "Shared identities and species lineages evolve with settlements and their people", listOf(
            AtlasEntry("🏛  Cultures", "VALUES & CIVIC IDENTITY", "Warlike, scholarly, spiritual and mercantile traditions; conversion and cultural splits") {
                showIdentityDirectory(IdentitySystems.CULTURE, "CULTURES", "Civic values • conversions • cultural splits")
            },
            AtlasEntry("🗣  Languages", "SPEAKERS & DIFFUSION", "Shared tongues spread through nearby populations and can diverge in isolated settlements") {
                showIdentityDirectory(IdentitySystems.LANGUAGE, "LANGUAGES", "Speakers • conversion • language divergence")
            },
            AtlasEntry("⛪  Religions", "FAITH & ELEMENTAL TRADITIONS", "Faith can emerge through priesthood and spiritual settlements, with an elemental affinity") {
                showIdentityDirectory(IdentitySystems.RELIGION, "RELIGIONS", "Followers • priesthood • elemental affinity")
            },
            AtlasEntry("🧬  Subspecies & adaptations", "TERRAIN EVOLUTION", "Track habitat exposure, inherited adaptation strength, hostile-terrain traversal, survival resistance and cultivation affinity") {
                showSubspeciesDirectory()
            }
        ))
    }

    private fun showSubspeciesDirectory() {
        view.queryGame({ w ->
            val aliveIds = w.creatures.filter { it.alive }.mapTo(HashSet()) { it.id }
            SubspeciesSystems.groups(w).joinToString("\n") { group ->
                val living = SubspeciesSystems.people(w, group.id).count { it.creatureId in aliveIds }
                listOf(group.id, group.name, group.speciesId, group.terrainId, group.foundedYear,
                    group.members.size, living, group.splits, (group.adaptationStrength * 100).toInt(),
                    group.exposureYears.toInt(), group.generations, group.parentGroupId).joinToString("\t")
            }
        }) { raw ->
            val entries = raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
                val f = line.split("\t")
                if (f.size < 12) null else {
                    val id = f[0].toIntOrNull() ?: return@mapNotNull null
                    val speciesId = f[2].toIntOrNull()?.coerceIn(0, Sp.all.lastIndex) ?: 0
                    val terrainId = f[3].toIntOrNull() ?: -1
                    AtlasEntry("🧬  ${f[1]}", "${Sp.all[speciesId].name}  •  ${f[6]} living / ${f[5]} recorded",
                        "${if (terrainId >= 0) SubspeciesSystems.terrainName(terrainId) else "Unadapted"}  •  ${f[8]}% adaptation  •  ${f[7]} lineage splits") {
                        showSubspeciesDetails(id)
                    }
                }
            }
            if (entries.isEmpty()) showAtlasText("SUBSPECIES", "Terrain adaptation and lineage divergence", "Species lineages can develop terrain adaptations when large settlements remain separated by different environments.")
            else showAtlasPanel("SUBSPECIES & ADAPTATIONS", "${entries.size} recorded lineages", entries)
        }
    }

    private fun showSubspeciesDetails(id: Int) {
        view.queryGame({ w ->
            val group = SubspeciesSystems.group(w, id) ?: return@queryGame "This subspecies record no longer exists."
            val livingIds = w.creatures.filter { it.alive }.mapTo(HashSet()) { it.id }
            val living = SubspeciesSystems.people(w, id).count { it.creatureId in livingIds }
            buildString {
                appendLine(group.name)
                appendLine("Species: ${Sp.all[group.speciesId.coerceIn(0, Sp.all.lastIndex)].name}")
                appendLine("Terrain adaptation: ${if (group.terrainId >= 0) SubspeciesSystems.terrainName(group.terrainId) else "Not yet adapted"}")
                appendLine("Founded: year ${group.foundedYear}")
                appendLine("Population: $living living / ${group.members.size} recorded")
                appendLine("Lineage splits: ${group.splits}")
                appendLine("Generations since divergence: ${group.generations}")
                appendLine("Parent lineage: ${if (group.parentGroupId >= 0) SubspeciesSystems.group(w, group.parentGroupId)?.name ?: "Extinct / unavailable" else "Founding lineage"}")
                appendLine("Habitat exposure: ${group.exposureYears.toInt()} years")
                appendLine("Adaptation strength: ${(group.adaptationStrength * 100).toInt()}%")
                appendLine()
                appendLine("ADAPTIVE BENEFITS")
                if (group.terrainId >= 0) {
                    val movement = (12f * group.adaptationStrength).toInt()
                    appendLine("Movement on adapted terrain: +$movement%")
                    appendLine("Movement elsewhere: -${(2.5f * group.adaptationStrength).toInt()}%")
                    val traversalThreshold = when (group.terrainId) {
                        Tile.LAVA -> 72
                        Tile.DEEP, Tile.CRYSTAL -> 58
                        Tile.MOUNTAIN -> 52
                        else -> 101
                    }
                    if (traversalThreshold <= 100) {
                        appendLine("Special traversal: ${if (group.adaptationStrength * 100f >= traversalThreshold) "Unlocked" else "Locked"} at $traversalThreshold% adaptation")
                    }
                    val hazard = when (group.terrainId) {
                        Tile.LAVA -> 65
                        Tile.DEEP -> 55
                        Tile.SNOW -> 20
                        Tile.WASTE -> 25
                        else -> 15
                    }
                    appendLine("Matching terrain hazard resistance: up to ${(hazard * group.adaptationStrength).toInt()}%")
                    val qiAffinity = when (group.terrainId) {
                        Tile.SPIRIT, Tile.CRYSTAL -> 45
                        Tile.MOUNTAIN -> 25
                        Tile.HILLS, Tile.FOREST -> 15
                        else -> 5
                    }
                    appendLine("Local qi absorption: +${(qiAffinity * group.adaptationStrength).toInt()}%")
                } else {
                    appendLine("This lineage has not yet developed a terrain specialization.")
                }
                appendLine()
                appendLine("EVOLUTION")
                appendLine("Adaptation strengthens with each year the lineage remains established in its home habitat. Sustained exposure in a different populated habitat can produce a descendant subspecies. Offspring usually inherit their mother's lineage, with a small chance of inheriting their father's lineage when the parents belong to different subspecies.")
            }
        }) { showAtlasText("SUBSPECIES RECORD", "Species • terrain • lineage history", it) }
    }

    private fun showIdentityDirectory(kind: Int, title: String, subtitle: String) {
        view.queryGame({ w ->
            val aliveIds = w.creatures.filter { it.alive }.mapTo(HashSet()) { it.id }
            IdentitySystems.groups(w, kind).joinToString("\n") { g ->
                val living = IdentitySystems.people(w, g.id).count { p -> p.creatureId in aliveIds }
                listOf(g.id, g.name, g.speciesId, g.foundedYear, g.members.size, living,
                    g.conversions, g.splits, g.element, g.warlike, g.scholarly, g.spiritual, g.mercantile).joinToString("\t")
            }
        }) { raw ->
            val entries = raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
                val f = line.split("\t")
                if (f.size < 13) null else {
                    val id = f[0].toIntOrNull() ?: return@mapNotNull null
                    val species = f[2].toIntOrNull()?.coerceIn(0, Sp.all.lastIndex) ?: 0
                    AtlasEntry(f[1], "${f[5]} living / ${f[4]} recorded  •  ${Sp.all[species].name}",
                        "Founded year ${f[3]}  •  ${f[6]} conversions  •  ${f[7]} splits") {
                        showIdentityDetails(id, kind, title)
                    }
                }
            }
            if (entries.isEmpty()) showAtlasText(title, subtitle, "No groups have emerged yet. Cultures and languages form with sapient populations; religions can emerge as faith and priesthood develop.")
            else showAtlasPanel(title, "${entries.size} identity groups • Select one to inspect its history and members", entries)
        }
    }

    private fun showIdentityDetails(id: Int, kind: Int, title: String) {
        view.queryGame({ w ->
            val group = IdentitySystems.group(w, id) ?: return@queryGame "This identity record no longer exists."
            val members = IdentitySystems.people(w, id)
            val alive = w.creatures.filter { it.alive }.mapTo(HashSet()) { it.id }
            buildString {
                appendLine(group.name)
                appendLine(when (kind) {
                    IdentitySystems.CULTURE -> "Culture"
                    IdentitySystems.LANGUAGE -> "Language"
                    else -> "Religion"
                })
                appendLine(Sp.all[group.speciesId.coerceIn(0, Sp.all.lastIndex)].name)
                appendLine()
                appendLine("Founded: year ${group.foundedYear}")
                appendLine("Members: ${members.count { it.creatureId in alive }} living / ${members.size} recorded")
                appendLine("Conversions: ${group.conversions}")
                appendLine("Splits: ${group.splits}")
                if (kind == IdentitySystems.CULTURE) {
                    appendLine()
                    appendLine("CULTURAL VALUES")
                    appendLine("Warlike: ${(group.warlike * 100).toInt()}%")
                    appendLine("Scholarly: ${(group.scholarly * 100).toInt()}%")
                    appendLine("Spiritual: ${(group.spiritual * 100).toInt()}%")
                    appendLine("Mercantile: ${(group.mercantile * 100).toInt()}%")
                }
                if (kind == IdentitySystems.RELIGION && group.element in 0..8) {
                    appendLine()
                    appendLine("Elemental affinity: ${Content.ELEMENTS[group.element]}")
                }
                appendLine()
                appendLine("RECORDED MEMBERS")
                for (person in members.take(60)) {
                    appendLine((if (person.creatureId in alive) "• " else "† ") + person.name)
                }
                if (members.size > 60) appendLine("…and ${members.size - 60} more recorded members")
            }
        }) { showAtlasText(title, "Identity record • live members and historical totals", it) }
    }

    private fun showClans() {
        view.queryGame({ w ->
            val aliveIds = w.creatures.filter { it.alive }.mapTo(HashSet()) { it.id }
            PoliticsSystems.clans(w).joinToString("\n") { clan ->
                val kingdom = w.kingdomById(clan.kingdomId)?.name ?: "Fallen kingdom"
                val chief = w.creatures.firstOrNull { it.alive && it.id == clan.chiefId }?.name ?: "Vacant"
                val members = clan.familyIds.sumOf { familyId ->
                    MetaSystems.people(w, familyId).count { it.creatureId in aliveIds }
                }
                listOf(clan.id, clan.name, kingdom, clan.foundedYear, clan.dissolvedYear,
                    clan.familyIds.size, members, chief, (clan.influence * 100).toInt(), clan.renown).joinToString("\t")
            }
        }) { raw ->
            val entries = raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
                val f = line.split("\t")
                if (f.size < 10) null else {
                    val id = f[0].toIntOrNull() ?: return@mapNotNull null
                    val endYear = f[4].toIntOrNull() ?: -1
                    val status = if (endYear < 0) "Active clan" else "Dissolved in year $endYear"
                    AtlasEntry("🏰  ${f[1]}", "${f[2]}  •  ${f[5]} families  •  Chief: ${f[7]}",
                        "$status  •  ${f[6]} living members  •  ${f[8]}% influence  •  ${f[9]} renown") {
                        showClanDetails(id)
                    }
                }
            }
            if (entries.isEmpty()) showAtlasText("CLANS", "Family houses and chiefs", "Clans form when multiple family lines establish themselves in the same settlement. Their chief is selected from eligible adult members.")
            else showAtlasPanel("CLANS & CHIEFS", "${entries.size} current and historical clans", entries)
        }
    }

    private fun showClanDetails(id: Int) {
        view.queryGame({ w ->
            val clan = PoliticsSystems.clan(w, id) ?: return@queryGame "This clan record no longer exists."
            val kingdom = w.kingdomById(clan.kingdomId)
            val home = w.villageById(clan.homeVillageId)
            val chief = w.creatures.firstOrNull { it.alive && it.id == clan.chiefId }
            val aliveIds = w.creatures.filter { it.alive }.mapTo(HashSet()) { it.id }
            buildString {
                appendLine(clan.name)
                appendLine("Kingdom: ${kingdom?.name ?: "Fallen kingdom"}")
                appendLine("Species: ${Sp.all[clan.speciesId.coerceIn(0, Sp.all.lastIndex)].name}")
                appendLine("Home settlement: ${home?.name ?: "Lost settlement"}")
                appendLine("Founded: year ${clan.foundedYear}")
                appendLine("Status: ${if (clan.dissolvedYear < 0) "Active" else "Dissolved in year ${clan.dissolvedYear}"}")
                appendLine("Chief: ${chief?.name ?: "No living chief"}")
                appendLine("Influence: ${(clan.influence * 100).toInt()}%")
                appendLine("Renown: ${clan.renown}")
                appendLine()
                appendLine("FAMILY LINES")
                for (familyId in clan.familyIds) {
                    val family = MetaSystems.family(w, familyId) ?: continue
                    val living = MetaSystems.people(w, familyId).count { person ->
                        person.creatureId in aliveIds
                    }
                    appendLine("• ${family.name} — $living living / ${family.members.size} recorded members")
                }
                appendLine()
                appendLine("The chief is selected from eligible adult members using combat experience, cultivation, talent and age.")
            }
        }) { showAtlasText("CLAN RECORD", "Chief • family lines • influence • renown", it) }
    }

    private fun showFamilies() {
        view.queryGame({ w ->
            val aliveIds = w.creatures.filter { it.alive }.mapTo(HashSet()) { it.id }
            MetaSystems.families(w).joinToString("\n") { family ->
                val living = family.members.count { id -> id in aliveIds }
                listOf(family.id, family.name, Sp.all[family.speciesId].name, family.members.size,
                    living, family.births, family.deaths, family.foundedYear).joinToString("\t")
            }
        }) { raw ->
            val entries = raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
                val f = line.split("\t")
                if (f.size < 8) null else {
                    val id = f[0].toIntOrNull() ?: return@mapNotNull null
                    AtlasEntry("👨‍👩‍👧‍👦  ${f[1]}", "${f[2]}  •  ${f[4]} living / ${f[3]} recorded members",
                        "Founded year ${f[7]}  •  ${f[5]} births  •  ${f[6]} recorded deaths") {
                        showFamilyDetails(id)
                    }
                }
            }
            if (entries.isEmpty()) showAtlasText("FAMILIES", "Genealogy archive", "No family records exist yet. Families are founded as creatures enter the world and grow through births.")
            else showAtlasPanel("FAMILIES & GENEALOGY", "${entries.size} recorded family lines • Select a house to inspect its generations", entries)
        }
    }

    private fun showFamilyDetails(id: Int) {
        view.queryGame({ w ->
            val family = MetaSystems.family(w, id) ?: return@queryGame "This family record no longer exists."
            val members = MetaSystems.people(w, id)
            val byId = members.associateBy { it.creatureId }
            val aliveIds = w.creatures.filter { it.alive }.mapTo(HashSet()) { it.id }
            val founderA = byId[family.founderA]?.name ?: "Unknown"
            val founderB = byId[family.founderB]?.name ?: "Unknown"
            buildString {
                appendLine(family.name)
                appendLine("${Sp.all[family.speciesId].name} bloodline")
                appendLine()
                appendLine("Founded: year ${family.foundedYear}")
                appendLine("Founders: $founderA" + if (family.founderB >= 0) " and $founderB" else "")
                appendLine("Recorded members: ${members.size}")
                appendLine("Births: ${family.births}   Deaths: ${family.deaths}")
                appendLine("Living members: ${members.count { it.creatureId in aliveIds }}")
                appendLine()
                appendLine("GENERATION RECORD")
                if (members.isEmpty()) appendLine("No surviving person records.")
                for (person in members) {
                    appendLine("Generation ${person.generation}  •  ${person.name}")
                    appendLine(if (person.creatureId in aliveIds) "  Living" else "  Died in year ${person.deathYear.takeIf { it >= 0 } ?: "unknown"}")
                    if (person.motherId >= 0 || person.fatherId >= 0) {
                        val mother = MetaSystems.person(w, person.motherId)?.name ?: "Unknown"
                        val father = MetaSystems.person(w, person.fatherId)?.name ?: "Unknown"
                        appendLine("  Parents: $mother and $father")
                    }
                }
                appendLine()
                appendLine("Children inherit their mother's family line; both parents remain recorded in each person's genealogy.")
            }
        }) { showAtlasText("FAMILY CHRONICLE", "Founders • descendants • generations", it) }
    }

    private fun showKnowledgeHub() {
        showAtlasPanel("KNOWLEDGE ARCHIVE", "Explore the expanded Luo Micro Verse knowledge and invention database", listOf(
            AtlasEntry("🧠  Technology tree", "12 ERAS · ${Content.TECHS.size} TECHNOLOGIES", "Prerequisites, research and civilization progression") { showCivilizations() },
            AtlasEntry("🌌  Micro Verse invention atlas", "${MicroVerseTechnology.profiles.size} FRONTIER INVENTIONS", "Hand-authored frontier technologies, their users, applications, requirements, limits and risks") { showFrontierTechnologyCatalogue() },
            AtlasEntry("🏗  Building catalogue", "${Content.BUILDINGS.size} BUILDING DEFINITIONS", "Categories, footprints, housing capacity, research requirements and effects") { showBuildingCatalogue() },
            AtlasEntry("🏙  District networks", "LIVE CIVILIZATION SYSTEM", "Knowledge campuses, arcane academies, sect compounds, guild quarters and their research and cultivation bonuses") { showDistricts() },
            AtlasEntry("📜  Sect technique lineages", "${TechniqueSystems.ALL.size} TECHNIQUES", "Masters transmit learned arts to disciples; requirements and personal mastery shape each lineage") { showTechniqueLineages() },
            AtlasEntry("⚡  Elemental reactions", "${ElementalReactions.ALL.size} REACTIONS", "Directional elemental matchups and terrain affinity change spell outcomes") { showElementalReactions() },
            AtlasEntry("⚒  Equipment & materials", "${Content.MATS.size} MATERIALS · ${Content.KINDS.size - 1} ITEM KINDS", "Generated equipment, material tiers, qualities and affixes") { showEquipmentCatalogue() },
            AtlasEntry("✨  Spell compendium", "${Content.SPELLS.size} SPELLS · 9 ELEMENTS", "Mana costs, spell types, power and technology requirements") { showSpellCatalogue() },
            AtlasEntry("🧘  Cultivation realms", "${Content.REALMS.size} REALMS", "Life multipliers, power growth and flight progression") { showRealmCatalogue() },
            AtlasEntry("🎓  Advanced skill disciplines", "${SkillTracks.NAMES.size} SPECIALIST TRACKS", "Inspect Dao Insight, Arcane Control and Tribulation Will mastery across the living population") { showSkillCatalogue() },
            AtlasEntry("🐉  Species & creatures", "${Sp.all.size} SPECIES", "Creature classes, movement, lifespan, combat and environmental abilities") { showSpeciesCatalogue() },
            AtlasEntry("🌍  Terrain atlas", "${Tile.COLORS.size} TERRAIN TYPES", "World tile distribution, water, flammability and adapted subspecies") { showTerrainAtlas() },
        ))
    }

    private fun showResearchDisciplines() {
        view.queryGame({ w -> Report.knowledge(w) }) {
            showAtlasText("RESEARCH DISCIPLINES", "${ResearchField.values().size} disciplines • scholars • institutions • discoveries", it)
        }
    }

    private fun showFrontierTechnologyCatalogue() {
        val body = MicroVerseTechnology.profiles.joinToString("\n\n") { profile ->
            val technology = Content.techById[profile.technologyId]
            val field = KnowledgeSystems.fieldOf(profile.technologyId).name.replace('_', ' ')
            "${technology?.name ?: profile.technologyId}  •  LEVEL ${profile.level}  •  ${field}\n${profile.purpose}\nUsers: ${profile.users}\nApplications: ${profile.applications}\nRequirements: ${profile.requirements}\nLimitations: ${profile.limitations}\nRisks: ${profile.risks}\nScale: ${profile.scale}"
        }
        showAtlasText("MICRO VERSE INVENTION ATLAS", "21 authored frontier inventions • users • applications • engineering limits", body)
    }

    private fun showTechniqueLineages() {
        view.queryGame({ w -> Report.techniques(w) }) {
            showAtlasText("SECT TECHNIQUE LINEAGES", "Inherited mastery • research gates • realm requirements", it)
        }
    }

    private fun showElementalReactions() {
        showAtlasText("ELEMENTAL REACTIONS", "Nine elements • directional affinity • terrain resonance", Report.elementalReactions())
    }

    private fun showDistricts() {
        view.queryGame({ w -> Report.districts(w) }) {
            showAtlasText("CIVILIZATION DISTRICTS", "Institutions reinforce one another through one-tile neighborhood links", it)
        }
    }

    private fun showBuildingCatalogue() {
        val effects = listOf(
            's' to "Science", 'f' to "Food", 'w' to "Wood", 'o' to "Ore",
            'd' to "Defense", 'p' to "Faith", 't' to "Trade", 'q' to "Qi",
            'm' to "Mana", 'h' to "Happiness", 'c' to "Crafting", 'i' to "Insight"
        )
        val body = Content.BUILDINGS.joinToString("\n\n") { building ->
            val active = effects.mapNotNull { (key, name) ->
                val value = building.effect(key)
                if (value == 0f) null else "$name ${if (value > 0) "+" else ""}$value"
            }.joinToString(" • ")
            "${building.name}\nCategory: ${building.cat}  •  Era tech: ${Content.techById[building.tech]?.name ?: building.tech}\nFootprint: ${building.w}×${building.h}  •  Capacity: ${building.cap}  •  Cost: ${building.cost}\nEffects: ${active.ifBlank { "Structural / decorative" }}"
        }
        showAtlasText("BUILDING CATALOGUE", "${Content.BUILDINGS.size} original building definitions", body)
    }

    private fun showEquipmentCatalogue() {
        val materials = Content.MATS.joinToString("\n") {
            "• ${it.name} — tier ${it.tier}  •  resource ${it.res}  •  research: ${Content.techById[it.tech]?.name ?: it.tech}"
        }
        val kinds = Content.KINDS.drop(1).joinToString("\n") {
            "• ${it.name} — ${it.cls}  •  power ${it.power}  •  materials: ${it.mats}"
        }
        val qualities = Content.QUALITY.joinToString("  •  ")
        val affixes = Content.AFFIXES.filter { it.name.isNotBlank() }.joinToString("\n") {
            "• ${it.name} — bonus ${(it.bonus * 100).toInt()}%  •  element ${if (it.element in 0..8) Content.ELEMENTS[it.element] else "None"}"
        }
        showAtlasText("EQUIPMENT & MATERIALS", "Generated equipment database", "MATERIALS\n$materials\n\nITEM KINDS\n$kinds\n\nQUALITY TIERS\n$qualities\n\nAFFIXES\n$affixes")
    }

    private fun showSkillCatalogue() {
        view.queryGame({ w ->
            val living = w.creatures.filter { it.alive }
            val tracks = intArrayOf(SkillTracks.DAO_INSIGHT, SkillTracks.ARCANE_CONTROL, SkillTracks.TRIBULATION_WILL)
            buildString {
                appendLine("Advanced disciplines are learned through meaningful actions, not assigned at birth.")
                appendLine("Mastery ranks: Novice → Apprentice → Adept → Expert → Master → Grandmaster → Transcendent")
                for (i in SkillTracks.NAMES.indices) {
                    val index = tracks[i]
                    appendLine()
                    appendLine(SkillTracks.NAMES[i].uppercase())
                    val learners = living.filter { it.skill.size > index && it.skill[index] > 0f }
                        .sortedByDescending { it.skill[index] }
                    appendLine("Practitioners: ${learners.size}")
                    if (learners.isEmpty()) appendLine("No one has developed this discipline yet.")
                    for (creature in learners.take(8)) {
                        val value = creature.skill[index]
                        val name = creature.name.ifBlank { creature.sp.name }
                        appendLine("• $name — ${SkillTracks.rank(value)} (${value.toInt()}/300)")
                    }
                }
            }
        }) { showAtlasText("ADVANCED SKILL DISCIPLINES", "Action-earned mastery • three specialist paths", it) }
    }

    private fun showSpellCatalogue() {
        val body = Content.SPELLS.joinToString("\n\n") { spell ->
            val element = Content.ELEMENTS.getOrNull(spell.element) ?: "Unknown"
            "${spell.name}  •  $element\nType: ${spell.kind}  •  Mana: ${spell.mana}  •  Power: ${spell.power}\nResearch: ${Content.techById[spell.tech]?.name ?: spell.tech}"
        }
        showAtlasText("SPELL COMPENDIUM", "${Content.SPELLS.size} spells across nine elemental traditions", body)
    }

    private fun showRealmCatalogue() {
        val body = Content.REALMS.mapIndexed { index, realm ->
            "${index + 1}. ${realm.name}\nLife multiplier: ×${realm.lifeMul}  •  Power multiplier: ×${realm.powerMul}\nFlight: ${if (realm.flies) "Unlocked" else "Not available"}"
        }.joinToString("\n\n")
        showAtlasText("CULTIVATION REALMS", "Realm progression • lifespan • power • flight", body)
    }

    private fun showTerrainAtlas() {
        view.queryGame({ w ->
            val total = w.tiles.size.coerceAtLeast(1)
            val variants = SubspeciesSystems.groups(w)
            Tile.COLORS.indices.joinToString("\n\n") { terrain ->
                val count = w.tiles.count { it.toInt() == terrain }
                val adapted = variants.count { it.terrainId == terrain }
                val share = (count * 100f / total).toInt()
                "${SubspeciesSystems.terrainName(terrain)}\nTiles: $count  •  $share% of the world\nWater: ${if (Tile.isWater(terrain)) "Yes" else "No"}  •  Flammable: ${if (Tile.isFlammable(terrain)) "Yes" else "No"}\nAdapted subspecies: $adapted"
            }
        }) { showAtlasText("TERRAIN ATLAS", "World geography • tile distribution • ecological adaptation", it) }
    }

    private fun showSpeciesCatalogue() {
        val body = Sp.all.joinToString("\n\n") { species ->
            "${species.emoji} ${species.name}\nClass: ${species.kind}  •  Speed: ${species.speed}  •  Lifespan: ${species.maxAge} years\nAdult age: ${species.adultAge}  •  HP: ${species.hp}  •  Damage: ${species.dmg}\nMovement: ${listOfNotNull(if (species.swims) "Swims" else null, if (species.flies) "Flies" else null, if (species.climbs) "Climbs" else null).joinToString(", ").ifBlank { "Land movement" }}"
        }
        showAtlasText("SPECIES & CREATURES", "${Sp.all.size} species across four creature classes", body)
    }

    private fun showCivilizations() {
        view.queryGame({ Report.civ(it) }) { showAtlasText("CIVILIZATIONS", "Technological development across settlements", it) }
    }

    private fun showCultivation() {
        view.queryGame({ Report.cultivation(it) }) { showAtlasText("CULTIVATION & SECTS", "Qi • ten realms • spiritual organizations", it) }
    }

    private fun showMagic() {
        view.queryGame({ w ->
            val living = w.creatures.filter { it.alive }
            val gifted = living.filter { it.maxMana > 0f || it.spells != 0L }
            val byElement = gifted.filter { it.element in 0..8 }.groupBy { Content.ELEMENTS[it.element] }
            buildString {
                appendLine("Awakened magic users: ${gifted.size}")
                appendLine("Total living mana: ${gifted.sumOf { it.mana.toDouble() }.toInt()}")
                appendLine("Known spell unlocks: ${gifted.sumOf { java.lang.Long.bitCount(it.spells) }}")
                val arcaneMasters = gifted.filter { it.skill.size > SkillTracks.ARCANE_CONTROL }
                    .sortedByDescending { it.skill[SkillTracks.ARCANE_CONTROL] }.take(3)
                appendLine("Arcane control leaders: " + (arcaneMasters.joinToString { it.name.ifBlank { it.sp.name } + " (" + SkillTracks.rank(it.skill[SkillTracks.ARCANE_CONTROL]) + ")" }.ifBlank { "none yet" }))
                appendLine()
                appendLine("Elemental affinities")
                for ((element, users) in byElement.entries.sortedByDescending { it.value.size })
                    appendLine("• $element — ${users.size} beings")
                appendLine()
                appendLine("Magic is integrated with civilization research, creature talent, equipment and cultivation.")
            }
        }) { showAtlasText("MAGIC & ELEMENTS", "Nine elements • mana • spell knowledge", it) }
    }

    private fun showHistory() {
        view.queryGame({ w ->
            if (w.history.isEmpty()) "Nothing has happened yet. The chronicle will grow as civilizations rise, wars begin and ages change."
            else w.history.asReversed().joinToString("\n\n")
        }) { showAtlasText("WORLD CHRONICLE", "Recorded events • newest first", it) }
    }

    private fun showRulesHub() {
        showAtlasModal("WORLD LAWS & AGES", "The rules and eras that shape this world's evolution", listOf(
            AtlasEntry("⚖️  World laws", "SIMULATION RULES", "Aging, hunger, reproduction, fire, war, immortality and explosive creatures") { showLaws() },
            AtlasEntry("⌛  World ages", "SEVEN WORLD AGES", "Inspect the current age and the conditions of the next transition") { showAges() }
        ))
    }

    private fun showSaveHub() {
        showAtlasModal("WORLD ARCHIVE", "Preserve, restore and continue your worlds", listOf(
            AtlasEntry("💾  Save current world", "THREE MANUAL SLOTS + AUTOSAVE", "Write the current simulation to a save slot") { showSlots(true) },
            AtlasEntry("📂  Load a world", "RESTORE A SAVED WORLD", "Choose one of your existing save slots") { showSlots(false) }
        ))
    }

    private fun showSettingsHub() {
        showAtlasModal("SETTINGS & HELP", "Interface controls and project information", listOf(
            AtlasEntry("🗺  Kingdom borders", if (view.showBorders) "ON" else "OFF", "Toggle colored political borders on the world map") {
                view.showBorders = !view.showBorders
                prefs.edit().putBoolean("borders", view.showBorders).apply()
                modalBackStack.pop()
                showSettingsHub()
            },
            AtlasEntry("🔎  Minimap", if (view.showMini) "ON" else "OFF", "Toggle the minimap and world navigation") {
                view.showMini = !view.showMini
                prefs.edit().putBoolean("mini", view.showMini).apply()
                modalBackStack.pop()
                showSettingsHub()
            },
            AtlasEntry("🧭  Minimap layer", view.minimapLayerName.uppercase(), "Cycle through political borders, population heat, technology and spiritual geography") {
                view.cycleMinimapLayer()
                prefs.edit().putInt("minimapLayer", view.minimapLayer).apply()
                modalBackStack.pop()
                showSettingsHub()
            },
            AtlasEntry("🔊  Sound", if (sfx.enabled) "ON" else "OFF", "Toggle game sound effects") {
                sfx.enabled = !sfx.enabled
                prefs.edit().putBoolean("sound", sfx.enabled).apply()
                modalBackStack.pop()
                showSettingsHub()
            },
            AtlasEntry("📖  How to play", "CONTROLS & SYSTEMS", "Learn the core controls and simulation loop") { showWelcome() },
            AtlasEntry("ⓘ  About Luo World Box", "PROJECT INFORMATION", "Version and project details") { showAbout() }
        ))
    }

    private fun showWelcome() {
        val msg = "YOUR FIRST MINUTES\n" +
            "1. Explore the map first. Drag with one finger to travel; pinch with two fingers to zoom.\n" +
            "2. Select a power from the bottom bar, then tap or drag on the world to use it. The green ↶ button undoes the last supported terrain stroke. Open Creator controls to clear a selected power and return to inspection / camera mode.\n" +
            "3. In move mode, tap a creature, settlement, building or divine being to inspect its details. Tap the same spot again to cycle overlapping targets. Empty ground shows terrain type, coordinates and fire status.\n" +
            "   Creator Studio also has a two-tap creature relocation tool: select a living creature, then tap safe land. Undo/redo is available while the creature remains at the expected position.\n" +
            "4. Open the World Atlas to reach the overview, settlements, kingdoms, diplomacy, technology, ecology, gods and the Tower of 99 Trials.\n\n" +
            "UNDERSTAND THE SIMULATION\n" +
            "• The world continues evolving: creatures live and die, families grow, settlements expand, technologies are discovered, and kingdoms form relationships and wage wars.\n" +
            "• Civilizations need food, wood, stone, housing and workers. Their priorities and local conditions affect how they develop.\n" +
            "• Weather, seasons, terrain, disasters and ecology influence the living world.\n" +
            "• The simulation automatically pauses while an inspection or menu panel is open. Close the panel to continue.\n\n" +
            "YOUR CREATOR TOOLKIT\n" +
            "• World Creator Studio: change world age, civilization focus and global laws.\n" +
            "• Cities & settlements: inspect population, housing, resources, buildings and research.\n" +
            "• Kingdoms & diplomacy: follow rulers, borders, alliances, plans and wars.\n" +
            "• Tower of Trials: inspect the tower, its floors, challengers and progression.\n\n" +
            "SAVING & ACCESS\n" +
            "Your world is automatically saved when you leave. Use Save & Load in the World Atlas to manage manual slots. Everything is unlocked: no ads, purchases or paid features.\n\n" +
            "TIP: You do not need to control every creature. Shape the world, set its rules, then observe how life responds."
        view.showPanel("LUO WORLD BOX · PLAYER HANDBOOK", msg)
    }

    private fun showAbout() {
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "?" }
        val msg = "Luo World Box $ver\n\nFree for everyone: no ads, no payments, no locked features.\n\n" +
            "An independent god-sim sandbox for Android. All code and art in this app were written for this project.\n\n" +
            "github.com/luokai25/Luo-world-box"
        view.showPanel("ABOUT LUO WORLD BOX", msg)
    }

    // ------------------------------------------------------------------ graph
    private class GraphView(ctx: Context, private val data: List<Int>) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val d = ctx.resources.displayMetrics.density

        override fun onMeasure(w: Int, h: Int) {
            setMeasuredDimension(resolveSize((300 * d).toInt(), w), (220 * d).toInt())
        }

        override fun onDraw(c: Canvas) {
            val l = 36 * d; val t = 10 * d; val r = width - 10 * d; val b = height - 24 * d
            p.style = Paint.Style.STROKE; p.strokeWidth = d; p.color = LuoUITheme.BORDER
            c.drawRect(l, t, r, b, p)
            if (data.size < 2) {
                p.style = Paint.Style.FILL; p.textSize = 13 * d; p.color = LuoUITheme.MUTED
                c.drawText("Not enough data yet", l + 10 * d, (t + b) / 2, p)
                return
            }
            val top = maxOf(10, data.maxOrNull() ?: 10)
            p.style = Paint.Style.FILL; p.textSize = 11 * d; p.color = 0xFFCCCCCC.toInt()
            c.drawText("$top", 2 * d, t + 10 * d, p)
            c.drawText("0", 2 * d, b, p)
            c.drawText("time →", l, height - 6 * d, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * d; p.color = LuoUITheme.GOLD
            for (i in 1 until data.size) {
                val x0 = l + (r - l) * (i - 1) / (data.size - 1)
                val x1 = l + (r - l) * i / (data.size - 1)
                val y0 = b - (b - t) * data[i - 1] / top
                val y1 = b - (b - t) * data[i] / top
                c.drawLine(x0, y0, x1, y1, p)
            }
        }
    }

    private fun showGraph() {
        view.queryGame({ w -> w.popHistory.joinToString(",") }) { raw ->
            val data = raw.split(",").mapNotNull { it.toIntOrNull() }.takeLast(36)
            val peak = (data.maxOrNull() ?: 1).coerceAtLeast(1)
            val chart = data.mapIndexed { index, value ->
                val bars = "▰".repeat((value.toFloat() / peak * 18f).toInt().coerceIn(1, 18))
                "${(index + 1).toString().padStart(2, '0')}  $bars  $value"
            }.joinToString("\n")
            view.showPanel("POPULATION HISTORY", "Sapient population over simulation time\nPeak recorded population: $peak\n\n$chart")
        }
    }

    // ------------------------------------------------------------------ laws / ages
    private fun showLaws() {
        view.queryGame({ w ->
            val l = w.laws
            listOf(l.aging, l.hunger, l.reproduction, l.fireSpread, l.wars, l.immortal, l.exploding)
                .joinToString("") { if (it) "1" else "0" }
        }) { bits ->
            val names = arrayOf("Aging", "Hunger", "Reproduction", "Fire spreads", "Kingdoms wage wars", "Immortality", "Explosive creatures")
            val details = arrayOf(
                "Creatures age through their life stages",
                "Living creatures need food to survive",
                "Populations can grow naturally",
                "Fire can spread across the world",
                "Kingdoms can declare and fight wars",
                "Creatures do not die from old age",
                "Explosive creatures detonate when they die"
            )
            showAtlasModal("WORLD LAWS", "Tap a law to switch it. Changes apply to the live simulation.",
                names.mapIndexed { index, name ->
                    val enabled = bits.getOrNull(index) == '1'
                    AtlasEntry(name, if (enabled) "ENABLED  •  TAP TO DISABLE" else "DISABLED  •  TAP TO ENABLE", details[index]) {
                        view.postGame { w ->
                            val l = w.laws
                            when (index) {
                                0 -> l.aging = !l.aging
                                1 -> l.hunger = !l.hunger
                                2 -> l.reproduction = !l.reproduction
                                3 -> l.fireSpread = !l.fireSpread
                                4 -> l.wars = !l.wars
                                5 -> l.immortal = !l.immortal
                                6 -> l.exploding = !l.exploding
                            }
                        }
                        modalBackStack.pop()
                        showLaws()
                    }
                })
        }
    }

    private fun showAges() {
        view.queryGame({ w -> "${w.ageIdx}|${w.moonsLeft}" }) { raw ->
            val parts = raw.split("|")
            val current = parts.getOrNull(0)?.toIntOrNull() ?: 0
            val moons = parts.getOrNull(1) ?: "?"
            val entries = WorldAges.ALL.mapIndexed { index, age ->
                AtlasEntry(
                    (if (index == current) "▶  " else "") + age.name,
                    if (index == current) "CURRENT WORLD AGE" else "AGE ${index + 1}",
                    age.blurb
                ) {
                    view.postGame { w -> WorldCreatorSystems.setAge(w, index) }
                }
            } + AtlasEntry("Advance to next age", "WORLD PROGRESSION", "$moons moons remain before the natural transition") {
                view.postGame { it.skipToNextAge() }
            }
            showAtlasModal("WORLD AGES", "Current age: ${WorldAges.ALL.getOrNull(current)?.name ?: "Unknown"} · $moons moons to transition", entries)
        }
    }

    // ------------------------------------------------------------------ saves
    private fun showSlots(saving: Boolean) {
        val slots = arrayOf("slot1", "slot2", "slot3")
        val fmt = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        val entries = slots.mapIndexed { index, slot ->
            val header = SaveStore.header(filesDir, slot)
            val exists = SaveStore.exists(filesDir, slot)
            val detail = when {
                header != null -> "Year ${header.year} · ${header.pop} sapients · ${header.size}×${header.size} · ${fmt.format(Date(header.savedAt))}"
                exists -> "Unreadable archive · original save preserved"
                else -> "Empty archive slot"
            }
            AtlasEntry(
                "Slot ${index + 1}",
                when {
                    header != null && saving -> "OVERWRITE SAVED WORLD"
                    header != null -> "SAVED WORLD AVAILABLE"
                    exists -> "UNREADABLE SAVED WORLD"
                    else -> "EMPTY"
                },
                detail
            ) {
                if (saving) {
                    val saveAction = { view.saveSlot(slot) { ok -> toast(if (ok) "World saved" else "Could not save") } }
                    if (exists) {
                        val warning = if (header == null) {
                            "This archive cannot currently be read. Replacing it will overwrite the original file."
                        } else {
                            "This will replace the saved world in Slot ${index + 1}. The current live world will not be changed."
                        }
                        present(AlertDialog.Builder(this)
                            .setTitle("Overwrite saved world?")
                            .setMessage(warning)
                            .setPositiveButton("Overwrite") { _, _ -> saveAction() }
                            .setNegativeButton("Cancel", null))
                    } else {
                        saveAction()
                    }
                } else if (!exists) {
                    toast("Nothing saved in that slot")
                } else {
                    Thread {
                        val savedWorld = try {
                            SaveStore.load(filesDir, slot)
                        } catch (e: OutOfMemoryError) {
                            null
                        }
                        runOnUiThread {
                            if (savedWorld == null) {
                                toast("That saved world could not be opened. Its file was preserved.")
                            } else {
                                present(AlertDialog.Builder(this)
                                    .setTitle("Replace the current world?")
                                    .setMessage("Loading Slot ${index + 1} will replace the world currently in memory. Your current autosave is kept separately, but unsaved changes in this session will be lost.")
                                    .setPositiveButton("Load saved world") { _, _ ->
                                        modalBackStack.clear()
                                        view.loadWorld(savedWorld)
                                        toast("World loaded")
                                    }
                                    .setNegativeButton("Cancel", null))
                            }
                        }
                    }.start()
                }
            }
        }
        showAtlasModal(if (saving) "SAVE WORLD" else "LOAD WORLD",
            "Three local archive slots · Auto-save remains separate", entries)
    }

    // ------------------------------------------------------------------ new world
    private fun showTemplates() {
        val entries = Templates.ALL.mapIndexed { index, template ->
            AtlasEntry(template.name, "WORLD PRESET ${index + 1}", "Generate a world using the ${template.name} terrain, climate and starting conditions") {
                showConfig(template)
            }
        }
        showAtlasModal("CREATE A NEW WORLD", "Choose a world foundation. Detailed generation controls open next.", entries)
    }

    private fun showConfig(t: Template) {
        val cfg = t.cfg.copyConfig()
        val root = LuoUIComponents.verticalContent(this)
        fun label(value: String) = LuoUIComponents.label(this, value)
        fun seek(title: String, max: Int, get: () -> Int, set: (Int) -> Unit, show: (Int) -> String) {
            root.addView(LuoUIComponents.sliderRow(this, title, max, get(), show) { value -> set(value) })
        }
        fun sw(title: String, get: () -> Boolean, set: (Boolean) -> Unit) {
            root.addView(LuoUIComponents.toggle(this, title, get()) { value -> set(value) })
        }
        root.addView(TextView(this).apply {
            text = "Choose a size and other options. Creating a new world will replace the current one."
            textSize = 13f
            setTextColor(Color.rgb(224, 232, 223))
        })
        seek("Size", WorldConfig.SIZES.size - 1, { cfg.sizeIndex }, { cfg.sizeIndex = it },
            { "${WorldConfig.SIZE_NAMES[it]} (${WorldConfig.SIZES[it]}×${WorldConfig.SIZES[it]}) ${it + 1}/${WorldConfig.SIZES.size}" })
        sw("Populate with animals and tribes", { cfg.populate }, { cfg.populate = it })

        val skyIslandLabel = label("")
        fun updateSkyIslandLabel() {
            skyIslandLabel.text = when (cfg.skyIslands) {
                -1 -> "Sky islands: Automatic (based on world size)"
                0 -> "Sky islands: Disabled"
                else -> "Sky islands: ${cfg.skyIslands}"
            }
        }
        val skyIslandSeek = LuoUIComponents.sliderBar(this, 65, when {
            cfg.skyIslands < 0 -> 0
            cfg.skyIslands == 0 -> 1
            else -> (cfg.skyIslands + 1).coerceIn(2, 65)
        }) { progress ->
            cfg.skyIslands = when (progress) {
                0 -> -1
                1 -> 0
                else -> progress - 1
            }
            updateSkyIslandLabel()
        }.apply { contentDescription = "Sky island generation amount" }
        updateSkyIslandLabel()
        root.addView(skyIslandLabel)
        root.addView(skyIslandSeek)
        val climateBtn = LuoUIComponents.actionButton(this, "Climate") { }
        fun updClimate() { climateBtn.text = "Climate: " + cfg.climate.name.lowercase().replaceFirstChar { it.uppercase() } }
        updClimate()
        climateBtn.setOnClickListener {
            cfg.climate = Climate.values()[(cfg.climate.ordinal + 1) % Climate.values().size]
            updClimate()
        }
        root.addView(climateBtn)
        seek("Noise: Main Level", 10, { cfg.noiseMain }, { cfg.noiseMain = it }, { it.toString() })
        seek("Noise: Details", 10, { cfg.noiseDetails }, { cfg.noiseDetails = it }, { it.toString() })
        seek("Noise: Bonus", 10, { cfg.noiseBonus }, { cfg.noiseBonus = it }, { it.toString() })
        sw("Random Shapes", { cfg.randomShapes }, { cfg.randomShapes = it })
        sw("Random Biomes", { cfg.randomBiomes }, { cfg.randomBiomes = it })
        sw("Spawn Vegetation", { cfg.spawnVegetation }, { cfg.spawnVegetation = it })
        sw("Spawn Resources", { cfg.spawnResources }, { cfg.spawnResources = it })
        sw("Center Land", { cfg.centerLand }, { cfg.centerLand = it })
        sw("Center Lake", { cfg.centerLake }, { cfg.centerLake = it })
        sw("Round Edges", { cfg.roundEdges }, { cfg.roundEdges = it })
        sw("Square Edges", { cfg.squareEdges }, { cfg.squareEdges = it })
        sw("Mountain Edges", { cfg.mountainEdges }, { cfg.mountainEdges = it })
        sw("Tree Ring", { cfg.treeRing }, { cfg.treeRing = it })
        sw("Low Ground", { cfg.lowGround }, { cfg.lowGround = it })
        sw("High Ground", { cfg.highGround }, { cfg.highGround = it })
        sw("Remove Mountains", { cfg.removeMountains }, { cfg.removeMountains = it })

        val sv = LuoUIComponents.scrollable(this, root)
        var configDialog: AlertDialog? = null
        configDialog = present(AlertDialog.Builder(this)
            .setTitle("Template: ${t.name}")
            .setView(sv)
            .setPositiveButton("Review creation") { _, _ ->
                configDialog?.let { navigationDismissDialogs[it] = true }
                present(AlertDialog.Builder(this)
                    .setTitle("Create a new world?")
                    .setMessage("Creating this world will replace the world currently in memory. Your autosave remains separate, but unsaved changes in this session will be lost.")
                    .setPositiveButton("Create world") { _, _ ->
                        modalBackStack.clear()
                        view.newWorld(cfg)
                    }
                    .setNegativeButton("Cancel", null))
            }
            .setNegativeButton("Cancel", null))
    }
}
