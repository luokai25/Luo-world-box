# Luo World Box — Canonical Game Architecture

**Purpose:** Reorganize the existing simulation and presentation systems around one coherent god-sandbox game model. WorldBox is the public design reference for gameplay hierarchy and information design; all code, art, assets, names, and implementations remain original to Luo.

## 1. The game loop is the authority

`World` is the authoritative simulation state. `World.step(dt)` is the only normal entry point that advances gameplay. The loop is divided into five ordered phases:

1. **Living world** — spatial index, creature decisions/movement/combat/work, tower actors, and dead-entity cleanup.
2. **Environment** — fire, active zones/weather, nature, geology, biome spread, and biome spawners.
3. **World history** — age transitions and bounded population-history sampling.
4. **Civilization and meta simulation** — village growth/jobs, sapient progression, qi/cultivation, diplomacy, identity, politics, subspecies, roads, research, metallurgy, industry, medicine and epidemics.
5. **Transient presentation state** — short-lived effects age after gameplay has resolved.

This order is intentional. Creature actions can alter the environment; the environment can affect survival and settlement; civilization systems consume the resulting state; presentation reads the resolved state. Rendering and UI must never call simulation ticks.

## 2. Canonical system ownership

| Game domain | Authoritative implementation | Owns |
|---|---|---|
| World state and time | `core/World.kt`, `core/Tile.kt`, `core/Entities.kt` | Tile/entity state, time, spatial queries, simulation orchestration |
| World generation | `core/WorldGen.kt`, `core/TerrainShapeSystems.kt`, `core/WorldCreatorSystems.kt` | Seeded terrain layout, templates, initial population, generation settings |
| Biomes and ecology | `core/BiomeSystems.kt`, `core/SubspeciesSystems.kt` | Biome profiles, fauna tables, habitat suitability, spread and adaptation |
| Climate and hydrology | `core/WorldClimateSystems.kt`, `core/HydrologySystems.kt`, `core/RiverNetworkSystems.kt`, `core/SurfaceWaterSystems.kt`, `core/WindSystems.kt` | Weather/climate, shared terrain elevation, seeded river channels, live runoff/water depth, wind and environmental movement effects |
| Geology and resources | `core/GeologySystems.kt`, `core/OreDepositSystems.kt`, `core/MetallurgySystems.kt` | Terrain geology, deposits, extraction and material progression |
| Creature identity and motion | `core/Species.kt`, `core/CreatureGen.kt`, `core/CreatureMotion.kt`, `core/PhysicsSystems.kt`, `core/TransportSystems.kt` | Species data, creature appearance, animation pose, steering and transport |
| Civilization | `core/civ/*`, `core/PoliticsSystems.kt`, `core/IdentitySystems.kt`, `core/RoadSystems.kt`, `core/TradeSystems.kt` | Settlements, buildings, jobs, technology, identity, politics, infrastructure and trade |
| Magic and divine simulation | `core/GodSystems.kt`, `core/DivineSystems.kt`, `core/DivineInheritanceSystems.kt`, `core/DimensionalSystems.kt`, `core/IslandWorldSystems.kt`, `core/TowerSystems.kt` | God powers, cultivation-adjacent world effects, dimensions, islands and special structures |
| Health and hazards | `core/FireControlSystems.kt`, `core/EpidemicSystems.kt`, `core/MedicalSystems.kt`, `core/ChemicalReactionSystems.kt`, `core/WorldChemistry.kt` | Fire, disease, treatment, chemistry and reactions |
| Persistence | `core/SaveStore.kt` | Save/load and compatibility; new serialized state must be versioned/migrated |
| Terrain and world rendering | `core/TileRender.kt`, `BiomeVisualSystems.kt`, `GameView.kt` | Terrain materials, biome transitions, lighting, water presentation and world drawing |
| Gameplay interaction and panels | `GameView.kt`, `MainActivity.kt`, `LuoUITheme.kt`, `LuoUIComponents.kt`, `LuoUIControllers.kt` | Touch input, power dock, inspectors, menus, modal navigation and shared UI styling |

A system may expose read-only queries to other domains, but it must not create a second owner for the same state. For example, biome suitability belongs to `BiomeSystems`; `WorldGen` and creature logic consume it rather than maintaining separate biome rules.

## 3. WorldBox-inspired player-facing hierarchy

The world remains the primary surface. UI is organized around what the player is doing, not around the internal Kotlin file list.

### Gameplay surface
- **World canvas:** terrain, water, vegetation, buildings, creatures, effects, borders and optional map overlays.
- **Persistent time controls:** pause and speed remain reachable without changing tool categories.
- **Power dock:** category tabs and icon-first power tiles; selected tool, brush radius and live tool feedback remain clear.
- **Minimap and map layers:** separate from the main power dock; overlays have explicit legends and can be toggled without changing world state.

### Player-facing power categories
1. Terrain and world shaping
2. Life and vegetation
3. Creatures and species
4. Nature, climate and disasters
5. Destruction and chaos
6. Observation and tools
7. Civilizations and infrastructure
8. Divine, dimensional and Luo-special powers

Existing Luo-only systems (cultivation, sects, tribulations, advanced technology, sky islands, dimensional travel and the 99-floor tower) stay first-class. They are placed inside the world/power/inspector hierarchy rather than hidden in unrelated standalone menus.

### Inspectors
A selected entity should open one consistent inspector shell with an entity-specific body:
- **Creature:** identity/species, needs/status, traits/adaptation, equipment/skills, relationships and history.
- **Village/kingdom:** population, territory, buildings, economy, technology, culture/identity, diplomacy, military and history.
- **Biome/region:** climate, moisture, fertility, food web, resources, hazards, native species and changes over time.
- **Building:** function, stage/health, material, workers, owner, upgrades and production.
- **Island/dimension/sect/tower:** domain-specific details while retaining the same inspector navigation and close/back behaviour.

The inspector should show causes and consequences, not only raw numbers. Any new tab must be backed by actual simulation data and stable entity identity.

### Shared meta-object directory

`core/WorldMetaCatalog.kt` now projects existing authoritative records into a common read-only directory. Each record is addressed by `(WorldMetaKind, id)`, because numeric IDs are local to their owning system and can legitimately overlap. The directory includes kingdoms, settlements, families, terrain-adapted subspecies, cultures, languages, religions, clans, armies, wars, alliances, political plans, sects, sky islands, four-dimensional structures and organisms, and divine beings. It does not own or serialize duplicate state. Where live member or settlement positions exist, it derives a centroid for camera focus at snapshot time instead of storing a second location.

The World Atlas uses this directory for one cross-domain index. Records can open their summary and focus the camera when a meaningful world position exists. The Atlas itself is grouped by world control, environment/geography, civilizations/history, Luo systems, and archive/settings; the gameplay power dock remains the primary in-world tool hierarchy.

## 4. Integration rules for existing and future systems

- **One source of truth:** do not duplicate health, climate, biome, population, ownership, resource or identity state in UI models.
- **Explicit update rate:** frame-critical creature/environment work is separate from slower civilization/meta work. Expensive scans must be bounded, cached or spatially indexed.
- **Deterministic generation:** world creation and initial placement derive from the world seed; do not introduce global random calls into generation.
- **Save compatibility:** render-only pose/cache state is not serialized. Any new persistent entity field requires compatibility tests and a migration plan.
- **Read-only presentation:** drawing and inspectors query simulation state but do not mutate it. Player actions enter through explicit world commands/powers.
- **Cross-system effects are deliberate:** a system publishes a narrow query or command contract; callers do not reach into its private storage.
- **Performance budgets:** avoid full-world allocations from render queries; use chunk/region work, bounded sampling, cached summaries and visible-region rendering.
- **Tests follow domain boundaries:** test pure rules in the owning system, integration at the `World` boundary, seeded generation for determinism, and UI navigation separately.

## 5. Consolidation targets identified in the current source

These are integration tasks, not requests to delete the existing Luo features:

1. Replace scattered per-species `when` rules with shared species/ecology profiles used by spawn selection, movement, survival, migration and animation.
2. Make terrain generation produce coherent geographic regions first, then derive climate/biome/ecology/resource placement from those shared fields. Seeded river channels now follow the same elevation contract as live surface-water routing. Continent-scale height fields and narrow ridge spines add multi-scale relief without temporary world-sized arrays. Preserve seeded output and world templates.
3. Route climate, hydrology, soil moisture, vegetation, fire and food availability through explicit environmental contracts so the same conditions affect rendering, wildlife and settlements.
4. Keep ordinary civilization progression in the normal settlement/kingdom loop; connect cultivation, sects, advanced technology and dimensional systems through explicit extensions to identity, knowledge, economy and power rather than parallel duplicate worlds.
5. Consolidate all entity selection into one stable selection model shared by world hit-testing, minimap, inspectors, history and favorites.
6. Consolidate power metadata into one catalogue that drives category tabs, search, labels, icons, brush settings, tooltips and action routing.
7. Profile the largest world sizes and populations before raising simulation density; use chunked world work and cached regional summaries where full scans are currently performed.

## 6. Reference and IP boundary

Use official WorldBox documentation, changelogs, public gameplay footage, public community discussion and visible interaction patterns to understand player-facing behaviour. Do not decompile, extract proprietary assets, copy source code, or reproduce protected art. Build original Luo systems that satisfy the same broad gameplay purpose and preserve Luo's own mechanics.

## 7. Verification checklist

- JVM unit tests pass before APK packaging.
- Seeded generation remains deterministic for the same config/seed.
- Existing save compatibility tests pass.
- World tick order remains explicit and no renderer advances simulation.
- Latest signed APK is built, checksummed and published by the release workflow.
- Build status and published artifact are verified from GitHub Actions/Release data; never infer success from a commit alone.

### Species ecology ownership

`core/SpeciesEcologySystems.kt` is the shared profile source for native movement affinity, environmental hazard resistance and gait cadence. Biome travel and creature animation delegate to it so species behaviour does not drift between separate string-based tables.
