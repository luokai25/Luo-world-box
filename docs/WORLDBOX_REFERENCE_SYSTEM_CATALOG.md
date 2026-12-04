# WorldBox Reference System Catalog — Applied to Luo World Box

**Purpose:** Treat WorldBox as the mature reference title and use its public design documentation to guide Luo World Box, while preserving and extending Luo's original systems.
**Project boundary:** Luo World Box only. This document does not apply to Luo Craft.
**Reference versions:** WorldBox Android/iOS 0.51.4 (May 25, 2026) and PC 0.51.2, as listed by the official changelog.
**Luo source baseline:** `main` commit `2f7ef87923847b554bc5ad960f8e8ebb79f41898`.

## Core rule

Luo World Box is not to become a stripped-down WorldBox imitation. WorldBox is the mature design reference; Luo's existing technology progression, equipment generation, magic, cultivation, sects, tribulations, sky islands, ages, world powers and simulation architecture remain first-class. New systems must connect to these original mechanics.

The right strategy is **reference-informed expansion**:
1. Learn the player-facing and simulation design from public WorldBox documentation and update history.
2. Identify the underlying gameplay purpose, not merely the visible feature.
3. Design an original Luo implementation that fits its own entities, rules, renderer, Android controls and save format.
4. Integrate the new feature with Luo's own systems.
5. Test it, profile it and preserve save compatibility.

## A. WorldBox system catalog from official documentation

### 1. Meta-object simulation
The official material treats kingdoms, cities, cultures, religions, languages, clans, subspecies, armies, alliances and families as inspectable/selectable meta objects. They can be selected from the map, displayed through map layers, favorited, inspected, and represented through borders, banners and lists. The game also offers multi-switches for viewing different meta layers.

**Design purpose:** the player can understand the world at several scales, not only individual creatures and terrain.

**Luo adaptation:** evolve existing Creature/Village/Kingdom/Sect records into a coherent inspectable world model. Add a common identity/reference pattern and selection model without forcing every system into a single inheritance hierarchy. First-class Luo meta candidates:
- Individual creature and family/lineage
- Village, kingdom and ruling dynasty
- Culture, language and faith
- Army, war, alliance and political plot
- Sect, cultivation lineage and magical tradition
- Species/subspecies and ecological population
- Era/age, region/biome and major historical event

The Luo-only additions (sects, cultivation lineages, magical traditions, technology schools and qi regions) must be treated as peers in the world model, not bolted-on side screens.

### 2. Family, dynasty and succession
Official update notes track family founders, second founders, clan chiefs, city founders, army captains and past rulers. Historical references are updated when names change. Meta objects can die and remain marked as extinct in statistics. Creature births inherit identity associations under rules designed to avoid random identity fragmentation.

**Design purpose:** history belongs to identifiable people and institutions; names, founders and succession remain meaningful over long simulations.

**Luo adaptation:** add durable lineage IDs and parent links; track founders and succession; record ruler reigns and deaths; support dynasty influence on kingdom loyalty and diplomacy. Existing creature names, kingdom rulers and village populations should feed this history. Cultivation breakthroughs and sect master succession should also become lineage events.

### 3. Culture, language, religion and identity
Official update history introduces languages, religions, cultures and subspecies, and later tuning makes identity splits dependent on ambition/inspiration, population and time. Spawned units near an existing population can inherit its culture/language/religion rather than create random new identities.

**Design purpose:** identities spread through social contact and can diverge only when the world has conditions to support a new identity.

**Luo adaptation:**
- Culture influences settlement layout, architecture, work priorities, research choices, diplomacy and warfare.
- Language influences communication/contact and later knowledge exchange.
- Faith/religion influences rituals, morale, laws, holy places and relations with other faiths.
- Subspecies/ecotypes arise from inherited variation and environmental adaptation.
- Luo-specific cultivation traditions and magical schools can cross-influence culture and faith.
- Identity formation/splitting needs minimum population, age, founder/leader motivation and a sustained divergence signal.
- Migration, trade, conquest, marriage, education and sect membership are potential spread mechanisms.
- Extinct identities remain in history; do not delete their records.

### 4. Plans, plots and diplomacy
The official Plans and Plots announcement explains that major political actions are preceded by plans. These can include wars, alliances and rebellions, and can fail or be interrupted when plotters die. The changelog also documents plots to poison kings, renown thresholds for wars/alliances, and historical war participants and outcomes.

**Design purpose:** politics becomes a visible process with causes and uncertainty, instead of unexplained random state changes.

**Luo adaptation:**
- Persistent relation records: trust, fear, rivalry, grievance, border tension, trade dependence, kinship, faith/cultural affinity and power balance.
- Political actors: king, heir, clan/dynasty leader, governor, general, sect master and influential citizens.
- Plans: declare war, form alliance, secede, rebel, assassinate, claim succession, demand tribute, negotiate peace, defend a border, or unite kingdoms.
- Every plan has actor, target, motive, prerequisites, cost, progress, risk, opposition, cancellation, result and log entries.
- Diplomacy should require contact/knowledge of the other polity; unknown kingdoms should not act as though fully informed.
- Renown/reputation can be replaced or complemented by Luo-specific legitimacy, military prestige, economic influence, cultural influence and spiritual authority.
- War should track objectives, fronts, armies, supply, casualties, territory, surrender, peace terms and aftermath.
- Alliance commitments should create benefits and obligations, not just shared colors.

### 5. Armies, captains and war
WorldBox exposes armies as inspectable meta objects, tracks captains, and adds army selection/overview, troop rallying and war-related statistics. War history includes sides, duration, deaths, winners and losers.

**Luo adaptation:** armies should be actual organized groups, not simply a count of warriors. A Luo army can have commander, units, composition, morale, equipment, supply, target, movement order, battle history and relationship to a kingdom/village. Existing generated weapons, armor, materials, quality, affixes, technologies and magic should affect army capability. Cultivators, mages, beasts and sects can provide special roles without making ordinary soldiers irrelevant.

### 6. Creature traits, genetics, subspecies and behaviour
Official update notes describe genes, inherited traits, multiple phenotypes, subspecies adaptation, statuses, and changes to inheritance balance. They also document biome adaptation traits that alter movement penalties, drowning behaviour, fleeing kings, and creature-specific behaviour.

**Luo adaptation:** preserve current species stats, talents, elements, equipment and cultivation. Introduce a controlled trait/genetic layer only where it produces meaningful inheritance and ecological effects. Distinguish:
- Inherited traits (genetic/lineage)
- Learned traits (skills, techniques, culture)
- Temporary statuses (burning, frozen, poisoned, inspired)
- Environmental adaptations (desert, snow, swamp, mountain, aquatic)
- Cultivation mutations and magical transformations

Traits should have clear gameplay effects and tooltip explanations. Inheritance should not copy nearly every parent trait; use bounded probability, rarity, compatibility and mutation rules.

### 7. Biomes, ecology and adaptation
WorldBox's biome tooltips explain which species spawn in each biome and which traits can be acquired there. Official notes show that adaptation affects terrain movement and settlement suitability, and that biomes can spread or change through seeds, climate/ages and environmental conditions.

**Luo adaptation:** make terrain a data-driven ecology model:
- Climate and temperature bands
- Fertility, moisture and water access
- Food sources and food-chain roles
- Movement cost and hazards
- Ore/material availability
- Shelter/building suitability
- Species spawn and survival preferences
- Cultivation qi density and elemental affinity

Connect the ecology to Luo's current terrain, ore, fire, natural regeneration, disasters and qi systems. Mountain/forest/crystal/sky-island spirit density should create distinct cultivation geography. Biome change should affect settlement economies and migration, not just tile colors.

### 8. Ages, world laws and event modifiers
WorldBox ages modify biome growth, creature stats, mood/opinion and world conditions. World laws can be reordered and customized. Its documentation shows age-specific environmental effects and configurable simulation rules.

**Luo adaptation:** preserve Luo's existing seven world ages and 12 technological eras as different concepts:
- **World ages** are global environmental/magical epochs.
- **Civilization eras** are technological progression stages.
- They may influence each other, but should not be merged.
Add data-driven age modifiers for ecology, disasters, qi, mana, magic, cultivation, technology, loyalty and migration. Make laws modular, clearly described, and validated for interactions.

### 9. Statistics, graphs and historical chronicle
WorldBox records population, births/deaths/kills, migration, money, renown, war outcomes, language conversion, past rulers and history. Graph tooltips explain deltas, avoid redundant zero lines, and support long time scales. Meta names and past names are preserved.

**Luo adaptation:** upgrade Report and history into a queryable chronicle:
- Population and species trends
- Births, deaths, causes, migration and extinction
- Kingdom/village growth and collapse
- Research/era progression
- Resource production/consumption and trade
- War casualties, territory and outcomes
- Magic use, qi density, breakthroughs and tribulations
- Sect membership, masters and lineage
- Disasters and ecological change
- Founders, rulers, name changes, major inventions and historical events

Graphs must explain what changed and by how much. Every major event should link back to involved creatures, villages, kingdoms, sects and regions.

### 10. God powers, observation and player agency
WorldBox's tools include map layers, war/plot views, inspectable meta objects, favorite objects, selection history, multi-selection and control/possession concepts. Its later Meta Control announcement describes controlling a selected meta and restricting player orders to members of that meta, plus fog-of-war knowledge.

**Luo adaptation:** expand the god simulator's observation and intervention loop:
- Inspect and follow any creature, village, kingdom, sect or army.
- Favorite important entities and return to them.
- Toggle map overlays with readable legends.
- Multi-select entities where appropriate.
- Add optional guided control/possession of a creature or organization only if it complements Luo's god-simulator identity.
- Keep omnipotent sandbox powers available as the default experience.
- If a limited-control mode is added, make it an optional world law/mode and integrate technology, magic, cultivation and kingdom command systems.

### 11. Mobile UI and interaction polish
Official notes repeatedly improve selection borders, hover states, multi-selection, map layer switches, tooltips, touch rotation, save buttons, power-bar resizing, selection sounds, history navigation and UI preloading.

**Luo adaptation:** mobile is a primary platform. Add:
- Consistent selected-object outline and clear selection state.
- Reliable hit testing at different zoom levels.
- Inspect panel with tabs for overview, stats, inventory/equipment, relationships, history and actions.
- Contextual map layer toggles with legends.
- Power bar categories/search/favorites/recent powers.
- Undo/redo for terrain/power actions where safe.
- Visible autosave status and manual save feedback.
- Tooltips/help for laws, powers, stats and graph metrics.
- Responsive UI sizing and tested touch targets.

### 12. Performance, stability and long-term saves
The reference changelog documents performance improvements, old-save loading fixes, diplomacy errors on large maps, graph/list optimizations, sprite loading improvements, and Android-specific crash fixes. This is a reminder that a feature-rich simulator must keep scaling and compatibility under control.

**Luo adaptation:**
- Profile large maps and high entity counts on real Android devices.
- Cache kingdom summaries and avoid repeated all-pairs settlement scans.
- Use spatial indexes for proximity, armies and migration.
- Run systems at different update frequencies.
- Keep render work separate from simulation state.
- Make world generation and simulation deterministic from seeds where possible.
- Introduce explicit save schema versions and migrations.
- Use crash-safe atomic save replacement and backups.
- Add regression tests for save/load and large-world simulation.
- Keep CPU, memory, battery, and storage use bounded.

## B. Luo-only systems that must be preserved and integrated

These are existing pillars of Luo World Box, not optional leftovers:

1. **12 civilization eras and 144 technologies** — research prerequisites, discovery, era progression, technology sharing.
2. **105 building definitions** — settlement footprints, functions, production, housing, defense and crafting.
3. **Material/equipment generation** — material tiers, quality, affixes, tools, weapons, armor and generated item variety.
4. **Nine elements and spell system** — mana, learning, combat/support casting and elemental interactions.
5. **Cultivation** — ten realms × nine stages, qi capacity, breakthrough, tribulation and progression.
6. **Sects and spiritual geography** — founding, membership, masters, spirit veins, sky islands and local qi.
7. **God powers** — terrain painting, life spawning, blessing/curse, weather, disasters and destruction.
8. **Seven world ages** — retain as global world-state epochs, distinct from technological eras.
9. **Original Kotlin simulation and Canvas renderer** — evolve the architecture, do not replace it with a different engine without evidence and a migration plan.

### Integration examples

- Culture affects technology priorities and building style; technology unlocks new cultural institutions.
- Religion/faith interacts with morale, laws, holy sites and magical traditions.
- Sects compete/cooperate with kingdoms, influence leaders and protect spirit veins.
- Cultivation changes lifespan, combat strength and succession politics; powerful cultivators may become rulers, rebels or sect founders.
- Elemental magic interacts with biomes, disasters, buildings and army tactics.
- Equipment quality/material/affixes affect professions, trade value and military capability.
- World ages affect qi density, spell strength, crop yields, disasters and technological stability.
- Wars can destroy spirit veins, loot artifacts, displace populations and create new cultures/sects.
- Trade can spread technology, language, faith, cultivation manuals and equipment.

## C. Engineering priorities for Luo World Box

### Priority 0 — Safety and observability
- Seeded regression worlds.
- Automated tests for world generation, creature lifecycle, village economy, research, combat, magic, cultivation and save/load.
- Performance counters for simulation systems, spatial queries, rendering and memory.
- Versioned save format and crash-safe writes.

### Priority 1 — World chronicle and inspectable identity
- Persistent event records with stable IDs.
- Founders, past rulers, family/lineage, kingdom and sect history.
- Selection/favorites/history navigation.
- Entity inspector that explains relationships and current behaviour.

### Priority 2 — Political simulation
- Bilateral relations, knowledge/contact, grievances and treaties.
- Plans/plots with explicit motives and progress.
- Alliances, rebellion, succession conflicts and war objectives.
- Armies with captains, supply, morale, equipment and outcomes.

### Priority 3 — Identity and culture
- Functional culture/language/faith entities.
- Spread, conversion, divergence and extinction.
- Clan/dynasty/family links and founder tracking.
- Luo cultivation/magical schools as distinct identity systems.

### Priority 4 — Creature intelligence and ecology
- Explainable action scoring/utility AI.
- Personality, memory, social relationships and learned skills.
- Biome suitability, adaptation, migration and food chains.
- Inherited versus learned versus temporary traits.

### Priority 5 — Player interface and control
- Map layers, selection, multi-selection, favorite entities and detailed panels.
- Better stats, graphs, filters and event navigation.
- Better power organization and touch ergonomics.
- Optional limited-control/roleplay mode, without removing god powers.

### Priority 6 — Deep integration and polish
- Cross-system balancing and emergent events.
- Visual/audio feedback for discovery, construction, politics, magic and disasters.
- More original sprite/animation sets for eras, species, buildings, equipment and effects.
- Large-world stress tests and APK regression builds.

## D. Source reading list

Primary sources:
- Official WorldBox changelog: https://www.superworldbox.com/changelog
- Official Steam announcements: https://steamcommunity.com/app/1206560/announcements/
- Plans and Plots developer announcement: https://store.steampowered.com/news/posts/?enddate=1676932974&feed=steam_community_announcements
- WorldBox App Store version history: https://apps.apple.com/us/app/worldbox-god-sandbox/id1450941371

Specific official design evidence:
- Meta Control and ChessBox developer update (official announcements): https://steamcommunity.com/app/1206560/announcements/
- 0.51.0 ArmyBox update: official changelog section and announcement feed.
- 0.50.5 Monoliths have awakened: official changelog section.
- 0.21.0 MegaBox (ages, clans, plots, alliances and detailed wars): official changelog section.
- 0.51.4 SteadyBox: official changelog section.

Community-maintained secondary reference:
- Official WorldBox Wiki (Fandom): https://the-official-worldbox-wiki.fandom.com/wiki/WorldBox_Wiki

Secondary sources are useful for terminology and cross-checking, but mechanics should be verified against official patch notes or in-game observation wherever possible.

## E. Research limitations and next work

Public patch notes document many systems, but they do not reveal all proprietary algorithms, source code, hidden balancing constants or every internal state transition. The next research pass should examine individual mechanics in dedicated source-backed notes, separating:
- What official documentation explicitly confirms
- What can be observed in the game
- What is an inferred design pattern
- What Luo should implement differently

Do not claim that every WorldBox article, hidden implementation detail or internal algorithm has been reverse-engineered. The goal is a comprehensive, evolving design study based on available public material and direct comparative testing.

## F. Acceptance standard

A Luo feature is not complete merely because it appears in a menu. It must:
1. Have persistent simulation data where required.
2. Affect decisions or world outcomes.
3. Interact with at least one existing Luo system where appropriate.
4. Be inspectable and understandable to the player.
5. Produce history/statistics where meaningful.
6. Be tested, profiled and save-compatible.
7. Preserve Luo's original design identity.
