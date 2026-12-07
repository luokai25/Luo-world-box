# Luo World Box — Master Research Library, Implementation Stages & Progress Ledger

**Project:** Luo World Box / Luo Micro Verse  
**Reference title:** WorldBox — God Simulator  
**Research status:** First broad research pass completed; ongoing source discovery remains open  
**Implementation order:** Work from the final stage backwards, then complete the earlier stages in dependency order  
**Current active stage:** Stage 13 — World Genesis, Reality Engineering & Endgame  
**Last reviewed:** 2026-12-04 — community and terrain/ecology research expanded  
**Community intelligence register:** `docs/WORLDBOX_COMMUNITY_INTELLIGENCE.md`  
**Repository baseline before this roadmap:** `9ea82d099386c239047854b26507584710fcd802`

---

> **Unified product vision:** `docs/GODHOOD_LIVING_UNIVERSE_MASTER_ROADMAP.md` is the canonical Godhood & Living Universe roadmap (five laws, target experience, Phases 0–15, cross-system contracts and definition of done). This research library remains the detailed evidence and implementation reference. Keep both documents aligned; do not replace the detailed research ledger with a summary.

## 1. Mission and research rules

This is the persistent master index for research and implementation. It combines:
- Existing Luo project notes, screenshots, reverse-engineering documents, source code and tests.
- Public player communities: Reddit discussions, Steam forums, the official IdeaBox, publicly indexed Discord material, player techniques, comments and bug reports. See the separate community intelligence register.
- Public WorldBox developer announcements, changelogs and public reference documentation.
- Peer-reviewed papers and published technical research relevant to simulation, procedural worlds, ecology, cities, culture, artificial life, game AI and generated art.
- Original Luo design decisions and implementation tasks.

**Evidence labels**
- **Official:** WorldBox developer announcement, official changelog or official store page.
- **Community reference:** community-maintained wiki or player documentation. Useful for detail, but may be outdated or inaccurate.
- **Published research:** peer-reviewed journal/conference paper or scholarly publication.
- **Luo source:** behaviour confirmed in this repository's source/tests.
- **Luo proposal:** an original feature to design and implement; not a claim about WorldBox.

We study mechanics and design purposes, not proprietary source code or assets. All Luo code, art, names, UI and systems remain original. A reference feature is not considered implemented merely because a button or data entry exists: it must affect simulation, be inspectable, save correctly, and have tests.

## 2. Existing project notes reviewed

These existing documents remain authoritative and should be extended, not replaced:

| File | Coverage |
|---|---|
| `docs/REVERSE_ENGINEERING.md` | 90 reference screenshots, core screen inventory, powers, current implementation comparison |
| `docs/WORLDBOX_DESIGN_REVERSE_ENGINEERING_AND_LUO_ROADMAP.md` | Simulation layers, meta systems, AI, diplomacy, history, ecology, performance and architecture observations |
| `docs/WORLDBOX_REFERENCE_SYSTEM_CATALOG.md` | Reference system catalogue and Luo adaptation principles |
| `docs/WORLDBOX_VISUAL_UI_REFERENCE_AND_SYSTEM_EXPANSION.md` | Visual hierarchy, menus, information panels, map overlays and UI reference |
| `docs/superpowers/plans/2026-12-03-civilization-district-networks.md` | District networks and settlement specialisation |
| `docs/superpowers/plans/2026-12-03-cultivation-spellcraft.md` | Cultivation, magic and spellcraft expansion |
| `docs/superpowers/plans/2026-12-03-divine-inheritance.md` | Divine lineage, disciples and succession |
| `docs/superpowers/plans/2026-12-03-heavenly-tribulation-observatory.md` | Breakthrough trials and observatory |
| `docs/superpowers/plans/2026-12-03-knowledge-disciplines.md` | Research disciplines and institutions |
| `docs/superpowers/plans/2026-12-03-sect-techniques-elemental-reactions.md` | Sect techniques and elemental interactions |
| `docs/superpowers/plans/2026-12-03-world-creator-99-floor-tower.md` | Tower and creator progression |
| `docs/superpowers/specs/` | Detailed design specs corresponding to the above plans |

The README and source also confirm major existing foundations: the 12-era technology graph, 143 building catalogue, equipment/material/affix generation, jobs and household limits, settlement migration, district effects, 31 terrain/biome profiles, weather, divine beings, cultivation, sects, magic, 99-floor tower, Creator Studio, 4D structures and living 4D organisms. These are foundations to deepen and connect, not reasons to duplicate them.

## 3. Master staged roadmap

Stages are grouped by system dependency. The implementation order is deliberately **Stage 13 first**, as requested. After the endgame slice is implemented and validated, return to earlier dependencies in the order below.

### Stage 0 — Spatial 3D world presentation and free-orbit camera
**Goal:** the player can hold the world as a spatial scene: orbit from top-down to a low side view, inspect real terrain height and island undersides, and freely zoom/pan across a layered sky-world. This is the player's intended meaning of “3D”; it is distinct from the optional four-axis mathematical simulation.

- [ ] Replace the flat-map-only presentation with a true 3D terrain/island renderer using elevation-aware meshes or a mobile-efficient equivalent.
- [ ] Implement a free-orbit camera with yaw, pitch, smooth transitions, pan and unrestricted-feeling zoom bounded by sensible performance limits.
- [ ] Add ground-plane picking that remains accurate at every camera angle; keep painting, inspection, selection and placement aligned with rendered terrain.
- [ ] Build floating islands with top surfaces, vertical cliff/rock undersides, altitude, shadows, atmospheric perspective and sky separation.
- [ ] Add sky layers, clouds, distant islands, lighting and depth cues without obscuring gameplay.
- [ ] Make every landmass independently explorable; camera focus, zoom and selection should work at any island altitude.
- [ ] Add mobile gesture mode controls, top-down reset, side-view presets, accessibility options and performance fallbacks.
- [ ] Add deterministic projection/picking tests, gesture tests, screenshot checks and device performance profiling.

### Stage 1 — Planet formation, terrain, geology and hydrology
**Goal:** every world should have coherent landforms, water systems, minerals and regional identity.

- [x] Seeded world generation and world-size/template foundation exist.
- [x] Terrain profiles, biome generation, ore deposits and dimensional terrain exist.
- [ ] Add coherent river networks, watersheds, lakes, deltas and coast transitions.
- [ ] Add elevation-aware drainage, erosion, sediment deposition and soil formation.
- [ ] Connect rainfall, groundwater, temperature, fertility and water access.
- [ ] Make mineral veins geological bodies with depth, rarity, depletion and regeneration rules.
- [ ] Improve map readability: elevation, moisture, fertility, geology and water overlays.
- [ ] Add deterministic generation tests and large-world performance benchmarks.

### Stage 2 — Ecology, food webs and evolutionary adaptation
**Goal:** biomes behave like living ecological networks rather than decorative palettes.

- [x] Biome-specific resources, vegetation, fauna and environmental hazards exist.
- [x] Climate, seasonal weather, biome spread and eight 4D life-form families exist.
- [ ] Build trophic roles: producers, herbivores, predators, scavengers, decomposers and parasites.
- [ ] Add carrying capacity, migration corridors, population pressure and local extinction.
- [ ] Model disease reservoirs, immunity, vectors, outbreaks and recovery.
- [ ] Add adaptation across generations: temperature, diet, locomotion, camouflage and resistance.
- [ ] Make ecosystem collapse and recovery emerge from food, climate, fire, disease and human activity.
- [ ] Add ecological graphs and inspectable regional food-web reports.

### Stage 3 — Individual creatures, cognition and lived experience
**Goal:** creatures have understandable needs, memory, personalities and meaningful life histories.

- [x] Health, age, hunger, combat, jobs, equipment, skills, magic and cultivation foundations exist.
- [ ] Improve action selection using needs, danger, personality, learned skills, relationships and local context.
- [ ] Add short-term memory, important-event memory and relationship memory with bounded storage.
- [ ] Add fear, grief, trust, ambition, curiosity, loyalty, pride and morale as functional state.
- [ ] Improve child/adult/elder life stages, care, teaching and mentorship.
- [ ] Add explainable decision traces so inspection can show why a creature chose an action.
- [ ] Add robust limits and profiling for large populations on Android.

### Stage 4 — Families, genetics, lineage and species identity
**Goal:** identity and inheritance create long-running stories without uncontrolled trait inflation.

- [ ] Add stable family IDs, founders, parents, children, siblings and family histories.
- [ ] Add bounded genetic inheritance, mutation, phenotype and environmental selection.
- [ ] Separate inherited traits, learned skills, temporary statuses and cultivated transformations.
- [ ] Add family bonds, kinship effects, caregiving and inheritance of possessions.
- [ ] Preserve extinct families and species in history.
- [ ] Add species/subspecies divergence and extinction conditions.

### Stage 5 — Settlements, architecture and urban growth
**Goal:** settlements grow organically, develop specialisations and visibly evolve.

- [x] Household capacity, settlement population limits, kingdom limits and family-group migration exist.
- [x] Irregular settlement boundaries, building catalogues, construction jobs and district networks exist.
- [x] Multiple sacred/legendary building archetypes and procedural building sprites exist.
- [ ] Add building construction stages, damage, repair, renovation and abandonment.
- [ ] Make architecture respond to era, culture, climate, resources, wealth, faith and defensive needs.
- [ ] Add roads, bridges, ports, walls, gates, waterworks and connected public infrastructure.
- [ ] Improve settlement placement with terrain suitability, resources, hazards, trade routes and expansion pressure.
- [ ] Add town/city functional zoning and visible urban silhouettes at zoomed-out scales.
- [ ] Make villages grow into towns/cities through infrastructure thresholds, not only population counts.
- [ ] Add settlement decline, recovery, reconstruction and archaeological ruins.

### Stage 6 — Economy, professions, trade and logistics
**Goal:** resources move through production chains and create economic interdependence.

- [x] Resource gathering, storage, jobs, tools, village stocks and trade-related technology foundations exist.
- [ ] Add production recipes and input/output chains for food, materials, tools, weapons and advanced goods.
- [ ] Add markets, merchants, caravans, ports, trade routes and transport capacity.
- [ ] Add prices, scarcity, wealth inequality, taxation, wages and public budgets.
- [ ] Add supply chains for armies, construction, research institutions and sects.
- [ ] Add famine, surplus, shortages, embargoes and economic recovery.
- [ ] Add trade dependencies and economic leverage in diplomacy.

### Stage 7 — Cultures, languages, faiths, clans and institutions
**Goal:** civilisations develop distinct identities that spread, change and sometimes disappear.

- [ ] Add persistent culture entities with founders, traits, values, traditions and membership.
- [ ] Add languages with contact, transmission, dialects, scripts and translation.
- [ ] Add religions/faiths with beliefs, holy places, clergy, rites, schisms and pilgrimage.
- [ ] Add clans/dynasties, chiefs, heirs, legitimacy and succession history.
- [ ] Make identity spread through migration, trade, conquest, education, family and conversion.
- [ ] Make identity splits require sustained divergence, population, time and leadership conditions.
- [ ] Connect identity to architecture, names, laws, professions, research, warfare and diplomacy.
- [ ] Preserve extinct identities and their historical influence.

### Stage 8 — Kingdoms, diplomacy, armies and warfare
**Goal:** politics is causal, inspectable and strategic rather than random.

- [x] Kingdoms, rulers, wars and basic diplomacy foundations exist.
- [ ] Add bilateral relationships: trust, fear, grievances, rivalry, kinship, trade and faith affinity.
- [ ] Add persistent political plans with actor, target, motive, requirements, progress, risk and cancellation.
- [ ] Add alliances with obligations, shared threats, contributions and reasons to dissolve.
- [ ] Add armies as inspectable groups with commanders, composition, morale, supply and orders.
- [ ] Add fronts, objectives, sieges, logistics, retreats, surrender and peace terms.
- [ ] Add rebellions, succession crises, civil wars, independence and reunification.
- [ ] Add war history, participants, outcomes, casualties, territory changes and reconstruction.
- [ ] Require discovery/contact before kingdoms can make informed diplomatic decisions.

### Stage 9 — Technology, crafting, equipment, artefacts and visual progression
**Goal:** discoveries change how people live, fight, build and understand the world.

- [x] Twelve eras, a large technology graph, materials, quality tiers, affixes, jobs and item generation exist.
- [x] Legendary weapon, shield, crown, lantern, staff, soul relic and holy-object catalogue expansion exists.
- [ ] Make technology emerge from needs, resources, institutions, experimentation and knowledge exchange.
- [ ] Add invention diffusion, teaching, research competition, lost knowledge and rediscovery.
- [ ] Add item provenance, makers, owners, histories, fame and heirloom inheritance.
- [ ] Add weapon families, combat styles, armour sets, shields, siege equipment and tactical counters.
- [ ] Add artifact tiers with meaningful active/passive powers, costs, risks and attunement.
- [ ] Add relic quests, ruins, vaults, forging rituals and repair/decay.
- [ ] Add cultural and era-specific visual language to all equipment and buildings.
- [ ] Ensure every new catalogue entry is craftable, usable, balanced, rendered and tested.

### Stage 10 — Magic, cultivation, sects, divinity and holy systems
**Goal:** supernatural power has coherent rules, progression, institutions and consequences.

- [x] Elemental magic, spells, qi, cultivation realms, sects, techniques, tribulations and divine lineages exist.
- [x] Divine beings, patronage, ascension and tower-linked inheritance foundations exist.
- [ ] Deepen meridians, spiritual roots, affinities, Dao comprehension and breakthrough failure/recovery.
- [ ] Add sect territory, resources, ranks, disciples, rivalries, alliances and succession.
- [ ] Add scripture, manuals, forbidden arts, technique loss and inheritance.
- [ ] Add temples, shrines, holy sites, relic guardians, pilgrimages and divine festivals.
- [ ] Add divine politics, pantheon laws, worship competition, miracles and divine consequences.
- [ ] Add holy-object crafting, consecration, corruption, purification and compatibility.
- [ ] Connect supernatural systems to ordinary economies, warfare, ecology and diplomacy.

### Stage 11 — Ages, world laws, disasters, history and player understanding
**Goal:** the player can shape the world and understand what happened and why.

- [x] Seven ages, world laws, disasters, event history, population graph and Creator Studio foundations exist.
- [x] Camera navigation, minimap, inspection, placement previews, undo/redo and save slots exist.
- [ ] Add modular world-law rules with conflict checks, presets, ordering and clear consequences.
- [ ] Add richer age transitions with environmental, social, technological and supernatural effects.
- [ ] Add event timelines, searchable histories, biographies and linked event/entity inspection.
- [ ] Add statistics and graphs for settlements, cultures, wars, economies, ecology, lineages and artifacts.
- [ ] Add map overlays and multi-layer selection for every implemented meta system.
- [ ] Improve creator selection, multi-select, object manipulation, camera, recovery and world-edit history.
- [ ] Add tutorials and contextual explanations for complex systems.
- [ ] Profile UI and simulation at large map/population sizes; preserve accessibility on phones.

### Stage 12 — Four-dimensional worlds, cosmic engineering and cross-reality travel
**Goal:** the fourth spatial axis and cosmic systems become playable simulation spaces.

- [x] Four-dimensional projections, six rotation planes, structures, gates, hypervoxels, resources and 4D life forms exist.
- [x] Versioned sidecar saves, backup recovery and compatibility tests exist.
- [ ] Add 4D habitat niches, energy/resource cycles, migrations and food webs.
- [ ] Add dimensional settlement structures and cross-slice trade/transport.
- [ ] Add safe route planning, navigation beacons, boundary stability and dimensional hazards.
- [ ] Add temporal anomalies, causal constraints and controlled historical branching.
- [ ] Add star systems, stellar ecosystems, megastructures and cosmic resource chains.
- [ ] Add cross-world diplomacy, migration and trade without breaking world isolation.
- [ ] Add performance budgets and save-size limits for persistent multi-world content.

### Stage 13 — World Genesis, Reality Engineering and the Endgame
**ACTIVE — work here first.**  
**Goal:** advanced civilisations can create, cultivate, stabilise and eventually govern new living worlds. The endgame should be a new simulation layer, not simply a bigger damage number.

- [x] World Seeds mature through distinct stages: dormant, crystallising, atmosphere, primordial, biosphere and self-sustaining.
- [ ] Seed maturation depends on 4D biome suitability, stability, energy, nearby life and environmental hazards.
- [x] Mature seeds awaken a native ecosystem and support a bounded, persistent population.
- [x] Add world-seed inspection: stage, maturity, stability, biomass, life count, hazard and next requirement.
- [ ] Add seed tending: consume matching local 4D resources to accelerate maturation and stability; later extend with energy, boundary stabilisation, compatible organisms and hazard response.
- [ ] Add stage-dependent World Seed visuals: silhouette scale, colour, growth ring, aura and maturity label.\n- [ ] Add world-scale law experiments with bounded regions, prerequisites, rollback and cascading-risk warnings.
- [ ] Add world seed export/branching rules that prevent accidental duplication of unique lineages and artifacts.
- [ ] Add reality-engineering institutions, axiom maps, world architects and endgame quests.
- [ ] Add endgame consequences: unstable laws, ecological invasions, causal fractures, dimensional collapse and recovery.
- [ ] Add a final world stewardship layer: preserve, merge, abandon or protect mature worlds.
- [ ] Validate all endgame state through sidecar versioning, save migration, deterministic simulation tests and large-world profiling.

**Current Stage 13 task:** make the persistent World Seed lifecycle usable in the existing 4D habitat. The first validated slice includes maturation, stability, biomass, ecosystem awakening, save/load compatibility and deletion cleanup. The current follow-up adds player inspection and resource-based tending. It must not generate an entire second Android world or duplicate the main world state in one step.

## 4. Progress ledger

Update this section in the same commit that completes a task. Use:
- **DONE** only after implementation, tests and CI pass.
- **IN PROGRESS** while code is being changed or awaiting validation.
- **BLOCKED** only when a real external dependency prevents progress.
- **NOT STARTED** for untouched work.

| ID | Work item | Status | Evidence / next action |
|---|---|---|---|
| R-01 | Review existing Luo WorldBox notes, specs and source inventory | DONE | Existing docs and core architecture inspected; this master index created |
| R-02 | First broad public WorldBox and academic research sweep | DONE — first pass | Official sources and 22 scholarly references; continue targeted research per stage |\n| R-03 | Public community discussions, posts, proposals and player techniques | DONE — expanded first pass | Reddit, Steam, IdeaBox and public Discord discovery; performance, ecology, trade, warfare, building and player-technique findings added 2026-12-04 |
| V3D-01 | Correct the meaning of player-facing 3D and define spatial camera architecture | DONE | User clarified the intended interaction on 2026-12-04; the 3D camera specification and projection contract are documented |
| V3D-02 | Pure free-orbit camera math: yaw, pitch, zoom, projection and ground picking | IN PROGRESS | `Camera3DState` added with deterministic unit tests; next integrate into GameView and validate gesture/render alignment |
| V3D-03 | True 3D terrain and floating-island geometry | NOT STARTED | Requires elevation mesh/terrain representation and side/underside rendering; do not mark complete from camera math alone |
| V3D-04 | Sky, atmospheric depth, shadows and multi-altitude island composition | NOT STARTED | Build after terrain geometry and camera projection are integrated |
| S13-01 | Persistent World Seed lifecycle: maturity, stability, biomass and stages | DONE | Commit `8cc3513`; JVM tests and CI run #347 passed |
| S13-02 | World Seed ecosystem awakening and bounded native life | DONE | Commit `8cc3513`; bounded Lifeweave Sylph awakening and persistence validated by CI run #347 |
| S13-03 | World Seed inspection and player-facing controls | DONE | Selected-seed status, biome hazard/resource requirements and in-game TEND SEED control; JVM tests and CI run #348 passed |
| S13-04 | Seed tending, resource budgets and hazard response | IN PROGRESS | Native-resource tending is implemented; biome hazard pressure now slows growth and gradually erodes or restores stability, with a deterministic hazard/recovery test added; CI validation pending |
| S13-05 | Stage-dependent World Seed visual evolution | IN PROGRESS | Add growth scale, stage palette, progress ring, aura and maturity label; visual code and stage-boundary test await latest CI validation |\n| S13-06 | Bounded reality-law experiments and rollback | NOT STARTED | Add only after the seed lifecycle is stable |
| S13-07 | Mature-world stewardship and endgame events | NOT STARTED | Later Stage 13 work |

### Session handoff rule

At the start of each continuation:
1. Read this file first.
2. Read the current `main` commit and latest CI result.
3. Resume the earliest unfinished task in the **active stage**, not a previously completed task.
4. Implement, test, commit and update this ledger.
5. Mark **DONE** only after the relevant CI workflow passes.
6. Do not silently skip unfinished items or reset this roadmap.

## 5. Research library

### Public community research\nSee [`WORLDBOX_COMMUNITY_INTELLIGENCE.md`](WORLDBOX_COMMUNITY_INTELLIGENCE.md) for the detailed source register, individual discussions, player observations, implementation adaptations and recurring monitoring checklist. This register includes Reddit, Steam, IdeaBox and public Discord discovery. Private messages and non-indexed server discussions are explicitly outside the research claim.\n\n### Official WorldBox sources
1. [WorldBox official changelog](https://www.superworldbox.com/changelog) — version history and feature changes; primary source for what shipped.
2. [WorldBox official Steam announcements](https://steamcommunity.com/app/1206560/announcements/) — developer explanations, previews and update notes.
3. [Families, Genealogy, Graphs](https://steamcommunity.com/games/1206560/announcements/detail/3890611710917417279) — family ties, living members, ancestral lines and meta-object graphs.
4. [Religions, Naps, Divine Power](https://steamcommunity.com/games/1206560/announcements/detail/503942206557519978) — religion as an observable meta-object; faith spread, traits, spells and rites.
5. [WorldBox on Steam](https://store.steampowered.com/app/1206560/WorldBox_God_Simulator/) — official feature overview and store description.
6. [Monolith Awakens / 0.50 update notes](https://steamcommunity.com/app/1206560/allnews/) — subspecies, genes, languages, religions, families, clan traits, AI and UI groundwork.
7. [ArmyBox / 0.51.0 announcement and changelog](https://www.superworldbox.com/changelog) — armies as selectable meta-objects, captains, map layers, stats and selection history.

### Community-maintained WorldBox references
These pages are useful for detailed observed mechanics but are not official source code. Some pages explicitly warn that details may be outdated; re-check version-sensitive mechanics before implementing them.

1. [Culture Development](https://the-official-worldbox-wiki.fandom.com/wiki/Culture_Development) — knowledge gain, culture levels, spread and cultural development.
2. [Culture Traits](https://the-official-worldbox-wiki.fandom.com/wiki/Culture_Traits) — traits, inheritance and culture-level effects.
3. [Plots](https://the-official-worldbox-wiki.fandom.com/wiki/Plots) — political plans, prerequisites, progress, cancellation and consequences.
4. [World Laws](https://the-official-worldbox-wiki.fandom.com/wiki/World_Laws) — modular toggles for diplomacy, populations, ecology, disasters and simulation rules.
5. [Unit Stats](https://the-official-worldbox-wiki.fandom.com/wiki/Unit_Stats) — combat and civil attributes and their documented effects.
6. [Powers](https://the-official-worldbox-wiki.fandom.com/wiki/Powers) — player interventions, map tools, resources, biomes and meta-object inspection.
7. [Buildings](https://the-official-worldbox-wiki.fandom.com/wiki/Buildings) — building categories and civilization structures.
8. [Biomes](https://the-official-worldbox-wiki.fandom.com/wiki/Biomes) — biome-specific ecology, resources and traits.

### Published research — procedural worlds, cities and settlements
1. Freiknecht, J. & Effelsberg, W. (2017), [A Survey on the Procedural Generation of Virtual Worlds](https://doi.org/10.3390/mti1040027), *Multimodal Technologies and Interaction*, 1(4), 27. Covers landscapes, vegetation, road networks, buildings, living beings and stories; stresses realism/performance trade-offs.
2. Bulbul, A. (2023), [Procedural generation of semantically plausible small-scale towns](https://www.sciencedirect.com/science/article/pii/S1524070323000012), *Graphical Models*, 126, 101170. Uses security, privacy, sustainability, social life, economy and beauty as settlement-growth principles; resident decisions and social relations drive construction.
3. Bura, S., Guérin-Pace, F., Mathian, H., Pumain, D. & Sanders, L. (1996), [Multiagent Systems and the Dynamics of a Settlement System](https://doi.org/10.1111/j.1538-4632.1996.tb00927.x), *Geographical Analysis*, 28, 161–178. Models settlement birth, growth, decline, hierarchy and functional diversification through spatial and economic interactions.

### Published research — institutions, culture and cumulative knowledge
4. Powers, S. T. (2018), [The Institutional Approach for Modeling the Evolution of Human Societies](https://doi.org/10.1162/ARTL_a_00251), *Artificial Life*, 24(1), 10–28. Models institutions as rule systems shaping economic interaction.
5. Winters, J. (2019), [Escaping optimization traps: the role of cultural adaptation and cultural exaptation in facilitating open-ended cumulative dynamics](https://www.nature.com/articles/s41599-019-0361-3), *Humanities and Social Sciences Communications*. Explains why systems need both refinement and repurposing to avoid cultural stagnation.
6. Bhoopchand et al. (2023), [Learning few-shot imitation as cultural transmission](https://www.nature.com/articles/s41467-023-42875-2), *Nature Communications*. Studies high-fidelity skill transmission between agents.
7. Czaplicka, A., Baumann, F. & Rahwan, I. (2025), [Mutual benefits of social learning and algorithmic mediation for cumulative culture](https://royalsocietypublishing.org/rsif/article/22/225/20240686/235859), *Journal of the Royal Society Interface*. Finds that social learning and mediation can complement each other, with effects depending on network density.
8. Yaman, A., Tian, S. & Lindström, B. (2026), [Semantic knowledge guides innovation and drives cultural evolution](https://www.pnas.org/doi/10.1073/pnas.2530750123), *PNAS*. Combines agent-based modelling and behavioural experiments; semantic relationships guide useful innovation and work synergistically with social learning.
9. Winters, J. (2026), [Modelling the emergence of open-ended cultural evolution](https://doi.org/10.1098/rstb.2025.0255), *Philosophical Transactions of the Royal Society B*, 381(1948), 20250255. Frames cumulative culture as interaction between techniques, artefacts, norms, knowledge and the needs/problems/goals of a society.
10. Mesoudi, A. et al. (2025), [From information free-riding to information sharing](https://royalsocietypublishing.org/rstb/article/380/1940/20240258/363307), *Philosophical Transactions of the Royal Society B*. Examines the cooperation problem behind innovation, knowledge sharing and cumulative culture.
11. Gabora, L. M. & Saberi, M. (2011), [An agent-based model of the cognitive mechanisms underlying the origins of creative cultural evolution](https://doi.org/10.1145/2069618.2069667), *Creativity and Cognition*. Studies recursive recall, imitation and chaining simple ideas into more complex cultural innovations.

### Published research — procedural content and generated art
12. Summerville, A. et al. (2018), [Procedural Content Generation via Machine Learning (PCGML)](https://doi.org/10.1109/TG.2018.2846639), *IEEE Transactions on Games*, 10(3), 257–270. Surveys machine-learning methods for functional game content and their limits.
13. Fukaya, K., Daylamani-Zad, D. & Agius, H. (2025), [Intelligent Generation of Graphical Game Assets: A Conceptual Framework and Systematic Review of the State of the Art](https://doi.org/10.1145/3708499), *ACM Computing Surveys*, 57(5), Article 118. Reviews 239 accepted papers on graphical asset generation and offers a framework for procedural/AI-generated game assets.

### Published research — hydrology, planetary formation, ecology and scalable simulation
14. Génevaux, J.-D. et al. (2013), [Terrain generation using procedural models based on hydrology](https://doi.org/10.1145/2461912.2461996), *ACM Transactions on Graphics*, 32(4), Article 143. Builds hierarchical drainage networks, watersheds and river paths as explicit terrain structures rather than painting rivers onto arbitrary noise.
15. Cordonnier, G. et al. (2016), [Large Scale Terrain Generation from Tectonic Uplift and Fluvial Erosion](https://doi.org/10.1111/cgf.12820), *Computer Graphics Forum*, 35(2), 165–175. Combines tectonic uplift and stream-power erosion to create large-scale mountain ranges, watersheds and river networks.
16. Cortial, Y. (2019), [Procedural Tectonic Planets](https://doi.org/10.1111/CGF.13614), *Computer Graphics Forum*, 38(2), 1–11. Models plate motion, subduction, collisions, ridges, mountain ranges and island arcs through controllable procedural planet generation.
17. [A Critical Evaluation of Procedural Content Generation Approaches for Digital Twins](https://doi.org/10.1155/2022/5629645) (2022), *Computational Intelligence and Neuroscience*. Reviews procedural terrain and virtual-world generation, highlighting the gap between prototype methods and validation in real environments.
18. [Physically-based analytical erosion for fast terrain generation](https://doi.org/10.1111/cgf.15033) (2024), *Computer Graphics Forum*, 43(2), e15033. Uses analytical solutions and multigrid acceleration to make tectonic/fluvial erosion more controllable without relying on thousands of simulation iterations.
19. [Stability of ecological systems: A theoretical review](https://doi.org/10.1016/j.physrep.2024.08.001) (2024), *Physics Reports*, 1088, 1–41. Reviews ecological stability concepts and how interaction-network structure affects species coexistence and persistence.
20. Mandal, S. & Tiwari, P. K. (2026), [Predator–prey interactions: How prey refuge, additional food, seasonality, and stochasticity shape ecological stability?](https://doi.org/10.1016/j.matcom.2025.11.026), *Mathematics and Computers in Simulation*, 243, 121–148. Examines prey refuges, supplementary food, seasonal forcing, stochasticity and extinction/persistence outcomes.
21. [Approximate agent-based simulation accelerated through metric-space indexing](https://doi.org/10.1016/j.jocs.2026.102864) (2026), *Journal of Computational Science*, 98, 102864. Explores metric-space indexing and reuse of similar scenarios to accelerate agent-based simulation; reported speed/accuracy trade-offs are specific to its evacuation model and must not be assumed to transfer directly to Luo.
22. [A Survey on Procedural Modelling for Virtual Worlds](https://doi.org/10.1111/cgf.12276) (2014), *Computer Graphics Forum*, 33(6), 31–50. Surveys controllable procedural methods for terrain, vegetation, rivers, roads, buildings and cities, with attention to designer interaction and creative control.

**Research translation:** terrain work should model drainage, watersheds and plate-scale structure; ecology should track interaction networks, carrying capacity, refuges and seasonal resource pulses; simulation optimisation should be benchmarked against exact outcomes and error bounds before any approximation is accepted.

### Further research to collect in later passes
- Ecological modelling: trophic networks, carrying capacity, metapopulations, disease ecology, adaptive landscapes and resilience.
- Agent cognition: utility AI, bounded rationality, memory, personality, social networks and explainable agent decisions.
- Historical dynamics: state formation, institutional change, political legitimacy, war termination, trade networks and urban hierarchy.
- Simulation engineering: multi-rate simulation, spatial indexing, deterministic replay, data-oriented design, save migration and mobile performance.
- Player experience: information visualisation, map layers, causal explanations, accessibility, creator tools and undo/recovery.
- Art/animation: procedural pixel art, silhouette readability, palette design, sprite animation and visual differentiation.

## 6. Research-to-feature translation principles

- **Emergence over scripted spectacle:** systems should create outcomes through interacting rules; authored events are reserved for rare, legible milestones.
- **Cumulative knowledge needs innovation and transmission:** invention should not be purely random, and discoveries should spread through social networks.
- **Settlements need semantic goals:** security, resources, social life, sustainability, trade and beauty should influence where and how they grow.
- **Institutions must change incentives:** laws, guilds, sects, temples, schools and governments should affect actual behaviour and resource flows.
- **Ecology must be coupled:** species, climate, food, terrain, disease and human activity should affect one another.
- **Information is gameplay:** the player needs to inspect entities, causes, plans, histories and consequences.
- **Mobile performance is a design constraint:** use bounded populations, multi-rate updates, caches, spatial indexing and profiling.
- **Persistence is a feature:** new systems need versioned save/load, migration, backup recovery and regression tests.
- **Every visual has a simulation reason:** new sprites, buildings and relics should correspond to meaningful game mechanics.

## 7. Validation checklist for every task

- [ ] Feature is connected to the intended gameplay loop.
- [ ] Existing saves remain readable; new state has migration or safe defaults.
- [ ] Deterministic tests cover core rules and edge cases.
- [ ] Catalogue references, IDs, materials, technologies and assets are valid.
- [ ] Performance is bounded for the target Android device and large worlds.
- [ ] UI makes the system understandable and usable.
- [ ] No external copyrighted game assets or copied proprietary code are introduced.
- [ ] CI passes before the ledger is marked DONE.


## 4. Spatial 3D presentation progress (Stage 0)

Clarification: the requested "4D dimension" means a touch-controlled spatial 3D view: orbit from top-down to side-on, inspect real terrain depth, see floating islands with undersides and sky above, and zoom freely. It does not mean the mathematical fourth-axis simulation. The legacy dimensional simulation remains a separate optional mechanic.

- [x] Camera mathematics: yaw, pitch, orthographic projection, ground unprojection, anchored zoom and top-down reset (Camera3DState.kt; automated tests).
- [x] Deterministic render-only terrain elevation mapping derived from existing tile IDs and world seed (SpatialTerrain.kt); no save migration.
- [x] Exposed vertical terrain-face geometry model and tests for cliffs, height differences, water level and deterministic sampling.
- [x] Camera-projected terrain mesh data for tile top quads and exposed vertical cliff quads, with geometry tests (`SpatialTerrainMesh.kt`); renderer integration remains pending.
- [x] Viewport terrain mesher with camera-ground footprint bounds, elevation margin, projected-frustum culling and back-to-front quad ordering (`SpatialTerrainViewport.kt`); live GameView drawing and input integration remain pending.
- [x] Shared legacy/spatial world-view transform adapter (`WorldViewTransform.kt`): exact legacy top-down projection plus spatial projection/picking delegation; GameView touch-to-world conversion, pan and pinch anchoring now route through one adapter with regression tests.
- [x] Shared spatial world/screen transform bridge for projected points, ground unprojection, tile picking and tile-corner projection; terrain meshing and viewport sampling reuse one transform per frame (`SpatialWorldTransform.kt`).
- [x] Verified affine overlay transform maps legacy world-layer screen coordinates exactly onto the spatial camera's ground projection, with top-down identity and yaw/pitch regression tests; live GameView uses this shared affine contract.
- [x] Platform-independent gesture controller for one-finger pan/orbit and midpoint-anchored two-finger pinch zoom, with deterministic gesture-math tests (`SpatialCameraGestureController.kt`); Android `GameView` event routing remains pending.
- [x] Render-only floating-island geometry generated from the existing persistent island identity, center, radius and altitude: deterministic irregular top silhouette, narrower lower underside and connecting side faces (`SpatialFloatingIslandMesh.kt`); live drawing, lighting and shadow integration remain pending.
- [x] Spatial scene assembler combines viewport terrain and animated floating-island meshes in the same camera space from world-seed/tile and island inputs (`SpatialWorldSceneBuilder.kt`); Android Canvas drawing remains pending.
- [x] Connect the optional spatial camera to live GameView drawing; transform the existing world overlay layers together and preserve the legacy top-down mode, painting, selection, dimensional tools and minimap.
- [x] Draw elevation-aware terrain top surfaces and visible vertical cliff faces in the live Canvas renderer using the shared spatial viewport mesh.
- [x] Draw independent floating-island top silhouettes, undersides, connecting side faces and ground shadows from the existing SkyIsland model. Add five deterministic island visual families (verdant, frost, arcane, ember and celestial) with trees, crystals, lava details or luminous landmarks. Add yaw/pitch-aware screen-space island picking using the projected world-axis ellipse, tap-to-focus camera behavior, selected-island highlighting and island inspection details.
- [x] Generate persistent sky islands deterministically from world seed and `WorldConfig.skyIslands` (automatic density, explicit counts, zero to disable, bounded placement attempts and non-overlapping locations); preserve them in the existing serialized `World.islands` collection. New-world configuration now exposes Automatic, Disabled and custom counts from 1–64. Legacy empty-island saves receive a one-time deterministic migration guarded by a per-slot sidecar marker, so intentionally disabled new saves stay island-free.
- [x] Add spatial sky gradient, deterministic drifting cloud layers with yaw/pitch parallax, night stars, a day glow and atmospheric horizon haze (`SpatialAtmosphere.kt` + GameView sky renderer); advanced volumetric lighting remains open.
- [x] Add deterministic time-of-day lighting with directional cliff-face shading and separate island top/side/underside intensities (`SpatialLighting.kt`); full dynamic shadows and volumetric light remain open.
- [x] Add mobile 3D toggle, top-down reset, world-fit recentering, one-finger orbit and two-finger anchored zoom/pan; [ ] add entity focus controls, accessibility and advanced camera presets.
- [x] Cache spatial terrain meshes while the camera, viewport and tile data remain unchanged; continue updating animated island geometry/clouds independently (`SpatialWorldSceneBuilder.kt` + GameView invalidation).
- [ ] Profile and tune on representative Android hardware; add interaction and render regression checks.

Current status: Phase 2 is IN PROGRESS. The optional spatial mode is now connected to live GameView rendering: elevated terrain tops and cliff faces are drawn from the viewport mesh, floating islands render with undersides/side walls/shadows, and existing world overlay layers share a camera matrix. Android controls provide a 3D toggle, top-down reset, one-finger orbit and two-finger anchored zoom/pan. The default legacy top-down view and minimap remain intact. Advanced volumetric lighting, entity-specific camera focus/accessibility and on-device profiling remain open; spatial terrain and island surfaces now receive basic day/night shading. static terrain mesh reuse is now cached to avoid rebuilding it every render frame. the first gradient sky, parallax cloud layers, night stars and atmospheric horizon haze are now rendered. Phases 3-5 remain NOT STARTED. Do not describe the game as already rendering a true 3D world until live rendering and device validation are complete.
