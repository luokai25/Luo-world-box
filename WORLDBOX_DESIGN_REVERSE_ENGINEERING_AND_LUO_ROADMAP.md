# WorldBox Design Reverse-Engineering & Luo World Box Improvement Roadmap

**Status:** Research baseline and implementation plan  
**Target project:** Luo World Box only  
**Reference build studied:** WorldBox Android 0.51.4 / PC 0.51.2 as listed by the official changelog (May 2026)  
**Luo baseline inspected:** `main` at `2f7ef87923847b554bc5ad960f8e8ebb79f41898` (2026-11-30)

## 1. Scope and method

This is an analysis of publicly observable game design, official developer announcements, published changelogs, public reference documentation, and Luo World Box's own source. It is not a decompilation of WorldBox or a reproduction of its proprietary source/assets. The objective is to identify design patterns and player-facing capabilities, then implement original Luo systems that fit this game's Kotlin/Android architecture.

The reference is not just its pixel-art look. It is a layered simulation in which small creature decisions accumulate into visible social, political, ecological, and historical events. The interface makes those layers inspectable and lets the player intervene.

## 2. What Luo World Box already does well

The current README and source show that Luo is already more than a basic clone or terrain toy:

- Native Android/Kotlin game with a pure-Kotlin simulation core and a custom Canvas/SurfaceView renderer.
- Procedural world templates and generation settings; sizes from 64 to 2224 tiles per side.
- A large tile world with terrain, ore, fire, vegetation recovery, weather/disaster zones, and day/night rendering.
- Creatures with age, hunger, health, breeding, hunting, fleeing, combat, infection, jobs, homes, sleep, carried resources, skills, equipment, magic, mana, and cultivation.
- Villages and kingdoms, succession, wars, buildings, jobs, resource stocks, research and technology.
- Twelve eras, 144 technologies, 105 building definitions, equipment/item generation, nine elements, 38 spells, ten cultivation realms with nine stages each, sects and tribulations.
- More than 55 god powers, world laws, seven ages, event toasts, history, population graph, minimap, three save slots and autosave.
- Original generated pixel-art creatures, buildings, terrain rendering, and custom particle/effect systems.

These are substantial foundations. The improvement strategy should connect and deepen them rather than throw them away.

## 3. WorldBox design systems identified in the public reference

### A. The world is a stack of connected simulation layers

The reference exposes more than units and kingdoms. Its documented meta layers include:
- Individual units and families
- Species/subspecies and inherited traits
- Villages/cities and kingdoms
- Clans and ruling bloodlines
- Cultures and their customs
- Languages and written knowledge
- Religions and their rites
- Armies, alliances, wars, and active plans/plots

The key design lesson is that these are not merely labels or map colours. They are entities with founders, members, traits, histories, statistics, and rules for spreading, splitting, merging, succession, and extinction.

**Luo adaptation:** introduce a small number of foundational identity entities first, with stable IDs and explicit ownership/membership rules. Do not add empty menus or decorative metadata before the simulation actually uses those identities.

### B. Decisions are visible before their consequences

The official developer explanation of Plans and Plots describes leaders creating a plan before major political actions. The plan progresses over time and can be inspected before it becomes a war, alliance, rebellion, or other event.

**Luo adaptation:** replace unexplained random diplomacy with inspectable intent records. A plan should have an initiator, target, motivation, prerequisites, progress, expected outcome, cancellation conditions, and a timestamped history entry. The player should be able to understand why a kingdom is preparing an action.

### C. Creature behaviour is composed from multiple influences

The Monolith/0.50 developer announcement describes traits, statuses, subspecies, clans, cultures, languages, religions, and items feeding into creature decision-making. The important pattern is compositional behaviour: identity and lived experience influence decisions, rather than every species following one fixed script.

**Luo adaptation:** use an original utility/priority decision model that scores candidate actions using needs, danger, personality, learned skills, culture, laws, relationships, equipment, and local conditions. Keep it deterministic under a world seed where practical, debuggable, and cheap enough for Android.

### D. Civilizations have social memory and can diverge

The public reference describes culture/language/religion spreading through contact, and splitting only after population, age, and leadership conditions are satisfied. Meta objects can also become extinct when their members and records disappear.

**Luo adaptation:** give settlements and kingdoms distinct identities that can spread through migration, trade, conquest, education, marriage, and contact. Divergence should be gradual and conditional, not random name generation. Historical records should preserve extinct identities.

### E. Politics needs structure, not just a war toggle

The official diplomacy announcement connects clans, alliances, rebellions, and wars through plans. Later official patch notes add war/alliances renown, thresholds for starting wars or alliance plots, captains, army statistics, winners/losers, and historical tracking.

**Luo adaptation:** create bilateral relations and political state with trust, fear, rivalry, grievances, treaties, strategic interests, power balance, and war exhaustion. Alliances should have members, terms, shared threats, and reasons to dissolve. Wars should have causes, fronts/targets, outcomes, and consequences.

### F. The map and interface are tools for understanding simulation

The reference's changelog documents selectable meta objects, multiple map layers, borders and hover states, favorite pins, selected-object history, graphs with tooltips/deltas, past rulers, event markers, sorting, and detailed tooltips.

**Luo adaptation:** prioritize tap-to-inspect and a consistent entity information panel. Add map overlays for kingdoms, villages, wars, armies, cultures, sects, and other systems only as those systems become real. Show the player why a statistic changed and link events to the affected entities.

### G. Ecology and world laws make the sandbox replayable

The reference combines biome-specific creatures/traits, environmental adaptation, ages, world laws, disasters, and resource interactions. Its changelog also shows careful balancing of reproduction, inherited traits, terrain movement, fire, crops, and survival.

**Luo adaptation:** make biomes matter through food availability, movement, shelter, resource distribution, species adaptation, and settlement preference. World laws should be modular rule switches with clear descriptions and safe interactions, not a few unrelated booleans.

### H. Presentation is information design

The reference uses consistent iconography, entity banners, readable zone colours, layered map overlays, contextual tooltips, graph deltas, selection feedback, and animated markers. Its patch notes show repeated polish passes on small details and mobile-specific controls.

**Luo adaptation:** preserve Luo's original pixel-art identity. Improve readability, animation timing, hit targets, visual hierarchy, entity selection feedback, map overlays, and event clarity. Do not copy WorldBox sprites, UI artwork, icons, text, or other assets.

## 4. Current Luo source observations and risks

These are source-level observations, not claims from a full device playtest:

1. `World.stepDiplomacy()` currently uses a simple proximity-based random war/peace decision. It scans village pairs for kingdom distance and does not yet expose a persistent plan/plot layer or a rich bilateral relationship model.
2. `Creature` and `Village` already hold many simulation fields, but the inspected entity model does not yet provide the complete family/culture/language/religion/clan/army/plot meta graph found in the reference.
3. `World.step()` runs creature simulation, fire, zones and nature each frame, while village/civilization/cultivation work is scheduled on slower intervals. This is a useful foundation for multi-rate simulation, but it needs profiling as systems grow.
4. `World.stepNature()` samples up to 30,000 tiles per pass. This bounds work on huge maps, but can make local changes feel uneven unless sampling and regional updates are designed carefully.
5. `World.stepDiplomacy()` performs nested kingdom/village comparisons. It should be replaced with cached kingdom summaries or spatially indexed settlement relationships before adding many kingdoms.
6. `SaveStore` uses Java object serialization inside GZIP. Its current save replacement deletes the destination before renaming the temporary file, and there is no visible explicit save-schema migration layer in the inspected file. Save safety and compatibility should be addressed before major entity additions.
7. The world supports up to 2224×2224 tiles, while creature caps are bounded. Large-world performance must be measured on real Android devices; map size alone does not prove the simulation can sustain high populations.
8. The README documents a committed hobby signing keystore and explicitly says it should be replaced with a private key before any store release. Keep that key out of future public production signing workflows.

## 5. Recommended implementation order

### Phase 0 — Protect the foundation
- Add simulation tests for world generation, population accounting, combat, village growth, technology prerequisites, cultivation, and save/load.
- Establish repeatable seeded benchmark worlds and record frame/update time, memory, population, and save size.
- Make save replacement crash-safe and add a versioned save header/migration strategy.
- Add a diagnostics mode for entity counts, update costs, spatial-query counts, and slowest systems.

### Phase 1 — Make history and identity real
- Add durable family/bloodline records and lineage/succession.
- Add kingdom relationships and settlement identity records.
- Add culture as a functional bundle of preferences affecting building, research, diplomacy, work, and warfare.
- Add language and religion only with meaningful gameplay effects and spread rules.
- Preserve founders, past rulers, extinct identities, and major turning points in a persistent chronicle.

### Phase 2 — Build diplomacy as a simulation
- Add bilateral relation records and treaty state.
- Add plans/plots with progress, costs, triggers, cancellation, and inspectable explanations.
- Add alliances with membership, shared threat evaluation, obligations, and dissolution logic.
- Give wars causes, targets, fronts, objectives, outcomes, casualties, territorial changes, and peace terms.
- Replace repeated full village-pair scans with cached kingdom summaries/spatial indexes.

### Phase 3 — Deepen creature intelligence
- Define candidate actions and score them from needs, personality, traits, learned skills, social ties, culture, law, threat, and opportunity.
- Add memory of recent events and grudges/friendships.
- Make work, family, migration, training, combat, and social behaviour compete through one explainable decision system.
- Add debug inspection showing why a creature chose its current action.

### Phase 4 — Make the world ecologically coherent
- Give each biome a data-driven profile: climate, movement cost, fertility, resources, hazards, food chains, and species compatibility.
- Add migration and settlement suitability.
- Connect weather/ages/disasters to crops, water, vegetation, disease, and population pressure.
- Expand the implemented subspecies adaptation system with multiple inherited traits, biome-specific selection pressures, and long-term ecological consequences.

### Implemented foundation — subspecies adaptation (December 2026)

The first terrain-evolution layer is now implemented in `SubspeciesSystems.kt` and connected to creature movement, environmental hazards, cultivation, and the in-game Knowledge Archive.

- Lineage membership is inherited from parents, with maternal inheritance as the usual path and a small paternal-lineage contribution when parents differ.
- Habitat sampling includes the settlement's surrounding 5×5 terrain, so populations can respond to nearby hostile biomes before entering them.
- Divergence requires 12 consecutive years of sustained exposure in a populated alternative habitat; interrupted exposure resets the clock.
- Adaptation strength grows over time and is stored with parent lineage, generation, and exposure history.
- Mature lineages can unlock deep-water, mountain, crystal-bed, and volcanic traversal, while retaining terrain-specific hazard risk.
- Spirit, crystal, mountain, hill, and forest adaptations can improve local qi absorption, integrating evolution with Luo's cultivation system.
- The sidecar schema is versioned and migrates earlier subspecies records without adding fields to Java-serialized `World` or `Creature` objects.

This is a foundation, not the final evolution model. The next expansion should add multiple simultaneous adaptations per lineage, species-specific predispositions, visible phenotype changes, and measurable ecological selection pressure. Automated APK builds are verified; extended Android gameplay and save/load regression testing remain outstanding.

### Phase 5 — Make the world legible to the player
- Add reliable selection/highlighting for creatures, villages, kingdoms, sects, and later meta objects.
- Add contextual information panels with history, relationships, stats, and actions.
- Add map layers and filters only when the corresponding data is implemented.
- Add graph tooltips, event-to-entity navigation, favourites, and historical comparisons.
- Improve mobile touch targets and power-bar navigation without obscuring the world.

### Phase 6 — Visual and audio polish
- Expand original sprite sheets and building silhouettes by era/species.
- Improve terrain transitions, water/shore animation, shadows, weather readability, and day/night lighting.
- Add distinct but restrained audio cues for discovery, construction, diplomacy, battles, and disasters.
- Profile visual effects on low- and mid-range Android hardware.

## 6. Non-negotiable engineering rules

- Preserve the Kotlin-native Android project and the existing game identity.
- Do not import WorldBox source code, sprites, icons, UI art, sounds, text, or proprietary data.
- Do not add features as disconnected counters or decorative menus; each feature must participate in simulation, player feedback, and history.
- Keep the simulation deterministic where possible and avoid unbounded per-frame scans.
- Keep mobile memory, CPU, battery, and touch usability as first-class constraints.
- Make changes on a feature branch, build and test them, and only then propose merging to `main`.
- Never risk existing save files during schema changes.

## 7. Public reference reading list

- Official game page: https://www.superworldbox.com/
- Official changelog/version history (Android 0.51.4): https://www.superworldbox.com/changelog
- Steam store feature overview: https://store.steampowered.com/app/1206560/WorldBox/
- Official developer announcement — Alliances (Feb 9, 2023): https://store.steampowered.com/news/posts/?enddate=1675964697&feed=steam_community_announcements
- Official developer announcement — Plans and Plots (Feb 20, 2023): https://store.steampowered.com/news/posts/?enddate=1676931134&feed=steam_community_announcements
- Official developer announcement — Monolith / subspecies / meta systems (Mar 12, 2025): https://store.steampowered.com/news/posts/?enddate=1741789382&feed=steam_community_announcements
- Official Steam announcement feed, including Meta Control / ChessBox and ArmyBox: https://steamcommunity.com/app/1206560/announcements/
- Public reference wiki — Cultures: https://the-official-worldbox-wiki.fandom.com/wiki/Cultures
- Public reference wiki — Plots: https://the-official-worldbox-wiki.fandom.com/wiki/Plots
- Public reference wiki — Religions: https://the-official-worldbox-wiki.fandom.com/wiki/Religions
- Public reference wiki — World Laws: https://the-official-worldbox-wiki.fandom.com/wiki/World_Laws
- Public reference wiki — Biomes: https://the-official-worldbox-wiki.fandom.com/wiki/Category:Biomes
- Public reference wiki — Creature Traits: https://the-official-worldbox-wiki.fandom.com/wiki/Creature_Traits

## 8. First concrete engineering target

The best first gameplay target is **Kingdom Intelligence & Diplomacy v1**: persistent relations + reasons + plans + outcomes. It directly addresses the largest current simulation gap, reuses the existing kingdom/village/war structures, creates visible stories, and provides a foundation for later clans, cultures, alliances, and armies.

Before implementing it, add deterministic tests around the current war logic and profile kingdom/village counts. Then implement it as a self-contained subsystem rather than expanding the already-large `World.kt` further.
