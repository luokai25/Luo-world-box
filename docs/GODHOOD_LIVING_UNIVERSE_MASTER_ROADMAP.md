# Luo World Box — Godhood & Living Universe Master Roadmap

**Vision:** Build a coherent, persistent, emergent universe that the player can create, observe, influence and reshape as its inhabitants develop worlds of their own.
**Scope:** Luo World Box only. This roadmap extends the existing research, simulation and spatial-rendering plans; it does not replace them.
**Implementation principle:** Build the smallest complete vertical slice of each system, connect it to existing simulation, validate it, then deepen it. No decorative-only systems, duplicate subsystems or unsafe save changes.
**Status:** Roadmap established; implementation proceeds in dependency order with the spatial-world foundation as the first active workstream.

---

## 1. The five laws of the Luo universe

1. **Creation:** Worlds, life, matter, knowledge and institutions can emerge, reproduce, evolve and transform through understandable rules.
2. **Causality:** Important events have traceable causes, actors, decisions, costs and consequences.
3. **Evolution:** Species, ecosystems, individuals, cultures, civilizations, magic and technology change over generations.
4. **Interconnection:** Systems exchange effects. Climate changes food and migration; resources influence settlement and war; knowledge changes technology and cultivation; beliefs influence laws and institutions.
5. **Divine agency:** The player can observe, create, alter, bless, challenge, destroy and rewrite the rules of existence without removing the simulation's ability to run independently.

These are design laws, not five separate feature menus. Every new mechanic should strengthen at least one law and connect to at least one other system.

## 2. The target experience

A world should be able to produce an unplanned but explainable chain of history:

A floating island develops a distinctive magical ecosystem. A species adapts to its unusual energy and resources. Intelligent inhabitants discover a cultivation path, establish families and settlements, develop language and institutions, invent techniques, form a kingdom, and eventually discover travel between dimensions. Their expansion changes trade, ecology, diplomacy and the balance of power elsewhere. Their descendants may remember the origin—or lose the knowledge and rediscover it centuries later.

The player can intervene at any point, create an entirely different path, or remain an observer. The simulation must continue to make sense without constant player intervention.

## 3. Master roadmap

### Phase 0 — Spatial universe and world navigation
**Outcome:** the world is an explorable spatial scene, not merely a flat map with a camera effect.

- [x] Establish spatial camera math, yaw/pitch projection, ground unprojection and zoom anchoring.
- [x] Build elevation-aware terrain meshes, exposed cliff faces and viewport culling.
- [x] Integrate the spatial renderer with the existing world and preserve the classic top-down mode.
- [x] Render persistent floating islands with distinct visual families, undersides, shadows and atmospheric separation.
- [x] Add sky gradient, clouds, stars, day/night shading and mobile orbit/zoom gestures.
- [x] Add animated focus controls for creatures, divine beings, buildings, settlements and floating islands.
- [x] Add camera presets: strategic top-down, isometric, horizon/side view, island focus and free orbit.
- [x] Add touch orbit sensitivity levels, direct gesture interruption, top-down reset, world recenter/fit and camera-mode feedback.
- [ ] Validate every terrain surface, selection and placement at extreme yaw/pitch and zoom levels; elevated terrain picking and spatial paint/inspection are implemented, but vertical-face picking and full placement validation remain open.
- [ ] Profile frame time, memory, mesh rebuilds and touch latency on representative Android devices; retain a low-cost fallback.
- [x] Add automated projection, gesture, elevation-aware terrain-picking and camera-fit tests.
- [ ] Add render-regression tests and complete full Android CI/device validation.

**Exit criteria:** every visible spatial surface can be inspected and interacted with consistently; camera movement is predictable on touch devices; no existing top-down feature or save is broken; measured performance is acceptable on target hardware.

**Implementation note (2026-12-04):** the Phase 0 camera/focus slice is under review in [PR #2](https://github.com/luokai25/Luo-world-box/pull/2). It adds named views, eased focus, responsive mobile camera controls, projection-aware world fit, elevation-aware terrain picking and expanded unit tests. The latest full CI run is pending; no device performance validation is claimed.

### Phase 1 — Planet formation, terrain, geology and hydrology
**Outcome:** every region has coherent physical geography and resource distribution.

- [x] Preserve seeded generation, terrain profiles, biome generation and ore foundations.
- [ ] Generate connected river networks, watersheds, lakes, deltas, wetlands and coast transitions.
- [ ] Add elevation-aware drainage, erosion, sediment deposition, soil formation and groundwater.
- [ ] Couple rainfall, temperature, fertility, water access and seasonal cycles.
- [ ] Make mineral deposits geological bodies with depth, rarity, extraction, depletion and carefully bounded renewal.
- [ ] Expose elevation, moisture, fertility, geology, water and hazard map layers.
- [ ] Add deterministic generation tests and large-world performance benchmarks.

### Phase 2 — Living ecosystems and evolutionary nature
**Outcome:** biomes behave as coupled ecological networks, not decorative terrain categories.

- [x] Build on existing climate, weather, biome spread, vegetation, fauna and environmental hazards.
- [ ] Define producers, herbivores, predators, scavengers, decomposers, parasites and disease vectors.
- [ ] Add carrying capacity, food availability, competition, migration corridors and population pressure.
- [ ] Model disease reservoirs, transmission, immunity, outbreaks, adaptation and recovery.
- [ ] Add heritable adaptation to climate, diet, locomotion, camouflage, toxins and spiritual/magical environments.
- [ ] Make extinction, ecological collapse, succession and recovery emerge from interacting pressures.
- [ ] Provide inspectable regional ecosystem summaries and explain population changes.

### Phase 3 — Individual life, cognition and memory
**Outcome:** creatures make understandable choices and accumulate personal histories.

- [x] Retain existing health, age, hunger, combat, jobs, homes, equipment, skills, magic and cultivation.
- [ ] Introduce a bounded, explainable action-selection model using needs, danger, personality, skills, relationships, culture, laws and opportunities.
- [ ] Add short-term memory, significant-event memory and relationship memory with strict storage limits.
- [ ] Make fear, trust, grief, curiosity, ambition, loyalty, morale and attachment influence decisions.
- [ ] Deepen life stages, caregiving, teaching, mentorship and intergenerational transfer.
- [ ] Expose decision explanations in inspection UI: what the creature wants, what it considered and why it acted.
- [ ] Profile cognition costs and cap work per simulation tick.

### Phase 4 — Families, genetics, lineage and species identity
**Outcome:** biological and social inheritance create continuity across generations.

- [ ] Add stable family identities, founders, parents, children, siblings and lineage histories.
- [ ] Separate inherited traits, learned skills, temporary statuses and cultivated transformations.
- [ ] Add bounded genetic inheritance, mutation, phenotype and environmental selection.
- [ ] Model kinship, caregiving, family bonds, inheritance and lineage reputation.
- [ ] Preserve extinct families/species and their historical records.
- [ ] Make subspecies divergence and extinction depend on sustained conditions, not random labels.

### Phase 5 — Settlements, architecture and infrastructure
**Outcome:** villages and cities visibly grow, specialise, decline and recover.

- [x] Build on household limits, settlement/kingdom limits, migration, irregular boundaries, construction and district foundations.
- [ ] Add construction stages, material requirements, damage, repair, renovation, abandonment and ruins.
- [ ] Make architecture respond to culture, era, climate, resources, wealth, faith, security and available materials.
- [ ] Add roads, bridges, ports, walls, gates, canals, waterworks and public infrastructure.
- [ ] Make settlement placement consider terrain, hazards, resources, water, trade and defensibility.
- [ ] Add functional urban zoning and readable silhouettes at strategic zoom levels.
- [ ] Make settlement tier progression depend on infrastructure, services, governance and population—not population alone.
- [ ] Connect settlement health to food, sanitation, housing, employment, safety and environmental limits.

### Phase 6 — Economy, production, trade and logistics
**Outcome:** resources flow through meaningful chains and create interdependence.

- [x] Preserve gathering, storage, jobs, tools, village stocks and existing trade/technology foundations.
- [ ] Add production recipes and input/output chains for food, materials, tools, weapons and advanced goods.
- [ ] Add markets, merchants, caravans, ports, trade routes and transport capacity.
- [ ] Model scarcity, prices, wealth, taxation, wages, public budgets and inequality in a bounded way.
- [ ] Add supply requirements for armies, construction, research institutions and sects.
- [ ] Make famine, surplus, shortages, embargoes and recovery affect migration and politics.
- [ ] Let trade dependencies create diplomatic leverage and strategic vulnerabilities.

### Phase 7 — Cultures, languages, faiths and institutions
**Outcome:** civilizations develop distinct identities that influence behaviour and survive in history.

- [ ] Add persistent cultures with founders, values, traditions, traits and membership.
- [ ] Add languages, dialects, scripts, contact, transmission and translation.
- [ ] Add faiths with beliefs, sacred places, clergy, rites, schisms and pilgrimage.
- [ ] Add clans, dynasties, legitimacy, heirs and succession history.
- [ ] Spread identity through migration, trade, conquest, education, family and conversion.
- [ ] Require sustained population, time and leadership conditions for identity divergence.
- [ ] Connect identity to architecture, names, laws, professions, research, warfare and diplomacy.
- [ ] Preserve extinct cultures, languages and faiths as historical entities.

### Phase 8 — Kingdoms, diplomacy, armies and warfare
**Outcome:** political decisions have motives, plans, costs, outcomes and lasting consequences.

- [ ] Add bilateral relations: trust, fear, rivalry, grievances, treaties, interests and power balance.
- [ ] Add inspectable plans/plots with initiator, target, motivation, prerequisites, progress, cost and cancellation conditions.
- [ ] Add alliances with membership, obligations, shared threats and dissolution rules.
- [ ] Give wars causes, objectives, fronts, supply, command, outcomes, peace terms and post-war effects.
- [ ] Make rebellions, succession crises, independence movements and civil wars emerge from pressures.
- [ ] Replace expensive repeated pair scans with cached summaries and spatial indexing.
- [ ] Record political reasoning and major decisions in the world chronicle.

### Phase 9 — Knowledge, science, technology and education
**Outcome:** discoveries are earned, transmitted, contested, forgotten and rediscovered.

- [x] Preserve the existing technology graph, eras, research and knowledge foundations.
- [ ] Build disciplines with prerequisites, institutions, specialists, resources and research methods.
- [ ] Make education and mentorship transmit knowledge through families, schools, guilds, libraries and sects.
- [ ] Add invention from needs, experiments, environmental pressure, trade and cross-cultural contact.
- [ ] Add competing theories, failed experiments, breakthroughs, patents/traditions and lost knowledge.
- [ ] Connect discoveries to buildings, production, warfare, medicine, navigation, magic and cultivation.
- [ ] Show provenance: who discovered it, where, when, how it spread and what it enabled.

### Phase 10 — Cultivation, magic, spiritual ecology and supernatural laws
**Outcome:** supernatural systems have consistent rules, costs, progression and environmental effects.

- [x] Preserve existing cultivation realms/stages, spells, elements, sects, techniques, tribulations and divine foundations.
- [ ] Define energy sources, flows, affinity, density, contamination, recovery and regional spiritual ecology.
- [ ] Make techniques learnable, teachable, improvable, combinable and counterable.
- [ ] Add meaningful costs, risks, bottlenecks, injuries, backlash and recovery.
- [ ] Connect breakthroughs to preparation, insight, resources, environment and trials.
- [ ] Make sects compete/cooperate through doctrine, resources, disciples, territory and reputation.
- [ ] Make magic alter weather, terrain, organisms and institutions only through explicit rules and bounded effects.
- [ ] Preserve balance through counters, trade-offs and world-law interactions.

### Phase 11 — Dimensions, celestial systems and multiverse
**Outcome:** multiple realms are distinct environments with rules and meaningful travel.

- [ ] Define dimension identity, topology, time scale, physical laws, energy rules and entry constraints.
- [ ] Make each realm generate its own terrain, ecosystems, resources, hazards and civilizations.
- [ ] Add portals, gates, journeys, routes, costs, instability and inter-realm logistics.
- [ ] Add celestial bodies, orbital/seasonal cycles, eclipses and large-scale phenomena where performance permits.
- [ ] Connect cross-dimensional discovery to knowledge, cultivation, trade, migration and conflict.
- [ ] Keep the player's touch-controlled spatial 3D camera distinct from the game's optional mathematical 4D mechanics.

### Phase 12 — Divine agency, creation tools and universal laws
**Outcome:** the player has powerful, understandable controls over existence while the simulation remains coherent.

- [x] Preserve existing god powers, world laws, divine beings, Creator Studio and dimensional foundations.
- [ ] Organise powers by domain: creation, life, nature, matter, time, mind, civilization, magic, dimensions and cosmic forces.
- [ ] Add direct creation/editing for species, biomes, islands, settlements, artifacts, dimensions and custom rules.
- [ ] Add guardians, patrons, champions, divine lineages, worship and competing divine agendas.
- [ ] Add prophecies as conditional forecasts, not guaranteed scripts; show uncertainty and possible branches.
- [ ] Add rule editor with prerequisites, scope, conflicts, costs, preview and reversible application.
- [ ] Add safe undo, event preview and confirmation for destructive or world-wide actions.
- [ ] Let divine intervention create consequences that the simulation continues to resolve.

### Phase 13 — Living history, legends and emergent storytelling
**Outcome:** every world can tell a coherent story through records generated by actual simulation.

- [ ] Build a persistent chronicle linking events to people, families, species, settlements, kingdoms, cultures and dimensions.
- [ ] Generate biographies, dynastic histories, wars, discoveries, migrations, disasters and legendary artifacts from causal records.
- [ ] Preserve ruins, extinct identities, forgotten knowledge and historical scars.
- [ ] Make myths and beliefs diverge from historical truth over time and across cultures.
- [ ] Add timeline, event map, entity history and causal explanation views.
- [ ] Allow players to bookmark, compare and export world histories.

### Phase 14 — Presentation, observability, accessibility and creator experience
**Outcome:** complexity remains legible, navigable and enjoyable on mobile.

- [ ] Establish consistent entity inspection for creatures, families, species, settlements, kingdoms, cultures, institutions, artifacts and dimensions.
- [ ] Add contextual map layers, filters, legends, event markers, history and graph tooltips.
- [ ] Make causal explanations available for important changes and decisions.
- [ ] Improve touch target sizing, gesture discoverability, text scaling, contrast and reduced-motion options.
- [ ] Add world creator presets, rule presets, scenario setup, safe experimentation and undo/redo.
- [ ] Ensure visual effects communicate simulation state rather than obscure it.

### Phase 15 — Performance, persistence, testing and release quality
**Outcome:** the universe remains stable, reproducible and performant as complexity grows.

- [ ] Introduce versioned save headers and explicit migrations before adding persistent entity graphs.
- [ ] Make save replacement crash-safe with temporary writes, validation and recovery backups.
- [ ] Add deterministic seeded test worlds, replayable scenarios and simulation invariants.
- [ ] Use multi-rate updates, spatial indexes, bounded work queues, caching and profiling.
- [ ] Benchmark representative low-end Android devices and large worlds; define frame-time and memory budgets.
- [ ] Add regression tests for save/load, migration, entity references, simulation rules, camera, gestures and rendering.
- [ ] CI must pass before any phase is marked complete; device validation is separately recorded.
- [ ] Keep optional effects and expensive systems scalable with quality settings and graceful fallbacks.

---

## 4. Cross-system contracts

Every system must follow these shared contracts:

- **One source of truth:** do not create duplicate populations, resources, identities, camera transforms or parallel versions of existing mechanics.
- **Causal integration:** a new system must consume and produce state that other systems can meaningfully use.
- **Stable identity:** persistent entities use stable IDs; references must survive save/load and migration.
- **Bounded simulation:** define update cadence, maximum work, storage limits and large-world behaviour before implementation.
- **Determinism where practical:** seeded generation and core rules should be reproducible for debugging and tests.
- **Save safety:** no persistent model expansion without schema/version strategy, migration tests and backward-compatibility review.
- **Explainability:** major AI decisions and world changes should be inspectable with causes and consequences.
- **Player agency:** powerful actions need clear scope, preview and undo/recovery where possible.
- **Originality:** create original Luo code, art, names and UI; research design patterns, do not copy proprietary assets or source.
- **Mobile-first:** touch controls, memory, battery and sustained frame rate are first-class requirements.

## 5. Definition of done

A phase or feature is **not complete** because a class, button, catalogue entry or visual effect exists. It is complete only when:

1. The mechanic changes the actual simulation or player workflow.
2. It connects to the systems named in its design.
3. Its rules and edge cases have automated tests.
4. Its state saves and loads safely, with migration if required.
5. Its UI makes it understandable and usable.
6. It is bounded and profiled for target Android hardware.
7. Existing features and saves remain intact.
8. CI passes, and device validation is recorded separately where hardware is required.

Use status labels consistently: **NOT STARTED**, **IN PROGRESS**, **BLOCKED**, **AUTOMATED TESTS PASS**, **DEVICE VERIFIED**, **DONE**. Do not mark a task DONE from compilation alone.

## 6. Execution strategy

1. Keep the existing master research roadmap and system-specific specs as detailed references; this document is the unified product vision and dependency map.
2. Finish Phase 0's open camera, interaction, accessibility and profiling criteria first because spatial navigation is the player's window into the universe.
3. In parallel only where dependencies are clear, strengthen persistence, deterministic tests and performance safeguards before adding more persistent entities.
4. Implement one vertical slice at a time: data model → simulation rule → integration → inspection UI → save/load → tests → profiling.
5. After Phase 0, proceed through Phases 1–15 in dependency order. Revisit earlier phases when later systems reveal missing foundations.
6. Update this roadmap in the same change that materially advances a phase. Record exact files, tests, CI run and remaining limitations.
7. Preserve all working features. Prefer additive migrations and small reviewable changes over broad rewrites.
8. Never claim a build, test, APK, device check or deployment succeeded unless its actual result was observed.

## 7. Immediate active work

**Active phase: Phase 0 — Spatial universe and world navigation.**

The repository already has a substantial spatial foundation: camera projection and picking, elevation-aware terrain, floating-island geometry, scene assembly, atmosphere, lighting, mobile orbit/zoom gestures and cached terrain. The next work is to close the remaining quality gaps rather than rebuild those systems:

1. Audit all spatial touch paths at high yaw/pitch and zoom, including selection, terrain editing and island/entity focus.
2. Add named camera presets and reliable focus/recenter behaviour without breaking the classic view.
3. Add accessible gesture sensitivity and clear mode controls.
4. Add deterministic tests for camera transitions, focus, picking and gesture edge cases.
5. Profile rendering and touch responsiveness on real Android hardware; document what cannot be verified in CI.
6. Only after these checks, mark Phase 0 complete and move the main implementation focus to Phase 1/2.

**Current known status:** the spatial renderer and mobile orbit/zoom controls are integrated in the current mainline. Basic day/night terrain/island shading, sky layers and cached terrain are present. Advanced volumetric lighting, entity-specific focus/accessibility, extreme-angle interaction validation and on-device profiling remain open. Do not describe the spatial experience as fully finished until those exit criteria are verified.
