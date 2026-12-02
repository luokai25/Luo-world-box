# WorldBox visual UI reference and Luo World Box expansion plan

This document records the visual and secondary-screen analysis used to evolve Luo World Box. WorldBox is a reference for mature god-simulator interaction patterns; Luo's simulation, systems, names, art, and identity remain original.

## Visual references inspected

- Official WorldBox Steam announcements and screenshots: https://steamcommunity.com/app/1206560/announcements/
- Official 0.50.5 / Monolith system announcement: https://steamcommunity.com/app/1206560/announcements/
- Official families, genealogy, and graphs announcement: https://steamcommunity.com/games/1206560/announcements/detail/3890611710917417279
- Official religion design announcement: https://steamcommunity.com/games/1206560/announcements/detail/503942206557519978
- Official App Store feature/version history: https://apps.apple.com/us/app/worldbox-god-sandbox/id1450941371
- Secondary menu-art inventory: https://the-official-worldbox-wiki.fandom.com/wiki/Menu_Art

Screenshots inspected include kingdom overview, city resource/research detail, religion directory, clan statistics, world laws, knowledge archive, kingdom borders, minimap layers, and world statistics.

## Visual language to learn from

1. **Illustrated page headers:** every major directory has a distinctive horizontal banner. Luo uses original illustrated-style landscape banners and its own color language rather than extracting WorldBox artwork.
2. **Dense but readable information:** important metrics appear first; secondary detail follows in grouped sections.
3. **Entity-first navigation:** kingdoms, cities, families, armies, cultures, religions, and wars are browsable records, not buried in one enormous text report.
4. **Consistent detail pages:** identity, current status, metrics, history, members, and related entities appear in predictable sections.
5. **Map-linked inspection:** map overlays and entity lists should lead to the same underlying records.
6. **History is part of the simulation:** births, deaths, migrations, wars, succession, discoveries, and political changes should remain inspectable.
7. **Mobile constraints matter:** scrollable panels, readable touch targets, bounded lists, inexpensive map overlays, and save compatibility are mandatory.

## Secondary-page inventory

| WorldBox page/system | Luo World Box direction |
|---|---|
| Kingdom directory and kingdom detail | Existing kingdoms, rulers, settlements, wars, capital, population, dynastic succession |
| City/settlement directory and detail | Existing population, housing, food, materials, buildings, jobs, technology, stores |
| Wars | Persistent war records, participants, duration, casualties, outcome, history |
| Armies | Real army groups, captains, orders, rally points, composition and military history |
| Alliances | Persistent kingdom coalitions, membership, shared diplomacy and renown |
| Families and genealogy | Founders, parent links, generations, living/deceased members, succession |
| Clans | Political houses within kingdoms, chiefs, influence, rivalries and succession |
| Cultures | Shared civic identity, values, traits, diffusion and meaningful splits |
| Languages | Language families, speakers, conversion, isolation and historical change |
| Religions | Faith, followers, temples/rites, priesthood and links to Luo's nine elements |
| Subspecies and traits | Species variants, inherited traits, phenotype and biome adaptation |
| Plots and plans | Persistent political/religious plans with actors, progress, interruption and outcomes |
| Knowledge | Existing technologies, magic, cultivation, equipment and discoveries in a unified archive |
| Statistics and graphs | Population, deaths, births, migrations, wars, economy, research, qi, mana and deltas |
| History | Searchable, filterable chronicle with links to affected entities |
| World laws | Grouped simulation rules with clear descriptions and safe toggles |
| Ages | Seven world ages remain separate from the twelve technology eras |
| Settings and world creation | Templates, map options, performance controls, saves and interface options |

## Current Luo implementation

- The World Atlas replaces the single plain-text menu with separate system directories.
- Kingdom and settlement records use live simulation values.
- War and military overview uses current kingdom and creature state.
- Civilization, technology, cultivation, magic, history, and demographic screens expose Luo's existing systems.
- Family genealogy is stored in a versioned sidecar so the serialized World and Creature classes remain unchanged.
- Family records track founding pairs, descendants, parent links, generations, births, deaths, and living members.
- Dynastic succession prefers an eligible adult from the former ruler's family before falling back to the oldest eligible adult.
- Legacy family sidecars from the first genealogy release are migrated when loaded and rewritten in the versioned format on the next save.
- The minimap has strategic overlay modes for kingdoms, population, technology, and spiritual geography.
- Cultures and languages are persistent identities with inheritance, conversion, divergence and historical membership.
- Religions can emerge through faith and priesthood, spread through settlements, and carry an elemental affinity.
- Culture temperament feeds into kingdom diplomacy instead of remaining a display-only statistic.
- Kingdom relations track trust, opinion, grievances and peaceful years; alliances form over time and allies can join one another's wars.
- Political war-preparation plans record their reason, duration, progress, interruption and outcome before conflict begins.
- War records preserve participants, dates, outcomes and estimated population decline; organized armies track captains, soldier lineages and targets.
- Clans group related family lines by species and kingdom, with chiefs, influence, renown and succession.
- Terrain-adapted subspecies can emerge in large settlements; inherited lineages gain a small movement advantage on their adapted terrain.
- The Knowledge Archive exposes Luo's original buildings, equipment materials, spells, cultivation realms, species and god powers through dedicated catalogue pages.
- Terrain-adapted subspecies are inherited through births, can emerge in large settlements after long-term environmental separation, and gain a 6% movement advantage on their adapted tile type (with a small off-terrain penalty).
- The Terrain Atlas reports live tile distribution, water/flammability properties and the number of adapted lineages for each terrain.

## Engineering rules

- Preserve the existing Kotlin simulation and Canvas renderer; do not replace the engine to imitate another game.
- Do not display a system as implemented until it has persistent state and meaningful simulation effects.
- Do not add fields to existing Java-serialized world entities without an explicit compatibility migration.
- New long-lived meta systems should use versioned sidecar data or a deliberately migrated save schema.
- Keep map overlays bounded to settlement/region data; do not add per-frame full-population work on low-end devices.
- Keep all original Luo systems: twelve civilization eras, 144 technologies, 105 building definitions, generated equipment, nine elements, spells, cultivation, sects, sky islands, seven world ages, and god powers.
- Each system must connect to at least two other systems and produce inspectable history or statistics.
- Build and verify the APK after each coherent change. Automated compilation is not a substitute for device gameplay testing.

## Recommended implementation order

1. Expand political plans beyond war preparation to peace negotiations, succession disputes and rebellions.
2. Add map-linked meta-object selection, favorites, inspection history and quick navigation between related records.
3. Expand clan rivalries, influence contests and leadership disputes.
4. Extend subspecies from terrain movement adaptation into deeper inherited traits and ecological suitability.
5. Add richer demographic, military, cultural, religious and economic graphs with historical deltas.
6. Improve world-law categories, simulation controls and low-memory performance.
7. Run extended device gameplay tests on low-end Android hardware and tune simulation/render budgets from measurements.

The goal is not feature count alone. Every new system must make the world behave differently, create stories, and remain understandable through its interface.
