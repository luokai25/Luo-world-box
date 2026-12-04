# World Creator Studio and the 99-Floor Ascension Tower

## Intent
Give the player direct, understandable authority over the living simulation and add one legendary, persistent tower that creatures may challenge. The tower must feel like a world event when planted and provide a meaningful risk/reward progression loop: every floor is a trial, successful creatures become stronger, and failed challengers can die permanently.

## Goals
- Add a World Creator Studio entry to the existing World Atlas.
- Expose safe, direct controls for setting any of the seven world ages, steering civilization priorities, and triggering a world-wide evolution blessing; retain existing laws, biome/terrain powers, divine powers, save tools and speed/pause controls.
- Add a placeable Tower of 99 Trials power. A single tap plants it at a valid land location.
- Create 99 ordered, individually named floors across 11 arcs, with nine different trial archetypes per arc.
- Creatures near the gate may enter, face deterministic trials, gain permanent tower mastery on victory, and die if they exhaust their attempts.
- Save tower structures, active runs and records with every save slot and autosave.
- Render an original, code-drawn anime-fantasy emergence sequence: ground sigil, cracking earth, ascending foundation, rising tiers, nine arc rings, glowing gate and summit beam. Animation must be visual-only and must not affect simulation positions or physics.
- Add inspectable tower status and history, plus focused automated tests.

## Non-goals
- No network features, paid assets, external asset dependencies or new permissions.
- No replacement of the current renderer, save format, world generation, or civilization systems.
- No new branch; all repository changes go directly to main.
- No forced camera movement or long input-blocking cutscene.

## Existing project facts and constraints
- Android game, Kotlin simulation, custom Canvas/SurfaceView renderer.
- World simulation is pure Kotlin and is Java-serialized. World has no explicit serialVersionUID, so do not add fields or methods that alter its computed serialization identity; call the new tower tick from the existing step method only.
- Creature has an explicit pinned serialVersionUID of -7614730535761488645L; additive primitive progression fields may be added with zero defaults and must be covered by legacy-save tests.
- SaveStore uses gzip Java serialization and separate sidecar files for MetaSystems, IdentitySystems, PoliticsSystems and SubspeciesSystems. Tower state must follow this established sidecar pattern rather than becoming a World field.
- Power placement is handled through Powers.kt, GameView touch input and World.applyPower.
- The existing Atlas is MainActivity's secondary control room; extend it rather than introducing a new navigation framework.
- Preserve Android API 26+ support and the existing no-network/no-permissions/free-game policy.

## Approaches considered
1. Put tower state directly on World. Rejected because World has no pinned serial UID and changing its serialized schema risks invalidating every existing save.
2. Store tower state in a new serializable per-save sidecar keyed by slot and associate live state with World instances at runtime. Selected: matches existing sidecar systems, isolates migration risk, and permits multiple worlds/save slots.
3. Store only a tower marker on the map and simulate floor progress as temporary effects. Rejected because active runs, progression, deaths and tower records must survive save/load.

## Architecture
- TowerSystems owns immutable floor definitions, tower placement, deterministic trial resolution, active runs, rewards, death records, and a weak association from World instances to TowerState.
- TowerState contains only serializable data and never a World or Creature object reference; active runs reference creatures by stable creature id.
- SaveStore writes and restores tower state in a separate atomic sidecar for each slot.
- Creature receives additive towerPower, towerWins and towerBestFloor fields. Derived max HP and combat damage incorporate a bounded mastery multiplier.
- World.step calls TowerSystems.tick from its existing method body. The tower system enrolls nearby eligible creatures, hides challengers while they are inside, resolves each floor, returns ascended survivors to the gate and records deaths.
- GameView draws towers after terrain and before creatures. The tower's riseProgress is advanced by simulation delta, but rendering uses eased visual geometry only.
- WorldCreatorSystems owns deterministic, testable controls for age selection, civilization focus and global evolution blessing.
- MainActivity adds a World Creator Studio hub, tower compendium/status and clear placement instructions.

## Gameplay defaults
- 11 named arcs × 9 trials = exactly 99 floors.
- Each arc has nine trial archetypes: Body, Spirit, Elemental, Beast, Illusion, Dao, Survival, Guardian and Ascension.
- Trial threat increases monotonically with floor and is derived from floor number, not global RNG.
- Trial rolls use a dedicated seed derived from tower seed, creature id, floor and attempt. Unrelated world RNG calls cannot change a trial result.
- A creature receives up to three attempts per floor. Failed attempts inflict escalating damage; exhausting attempts kills the creature through the existing World.damage path.
- Every victory adds bounded permanent towerPower. Arc clears add a larger reward and a small talent/qi reward. Floor 99 grants an ascension record and returns the survivor to the gate.
- The tower admits a bounded number of active challengers at once. Creatures must be alive, outside, not already in a run, and within the gate radius.
- Tower placement rejects water, out-of-bounds coordinates and overlapping towers.
- Emergence lasts about 14 simulation seconds, eases in, and never blocks player input. Pausing simulation pauses the emergence.
- Tower visuals remain legible at phone zoom levels and use procedural Canvas drawing only.

## User controls
- World Creator Studio: set any of the seven ages immediately; choose Balanced, Scholarly, Spiritual, Martial or Mercantile civilization focus for all current villages; trigger a bounded world-wide evolution blessing; open existing World Laws and system controls.
- Power bar: choose Tower of 99 Trials in the divine/worldcraft tab and tap a valid land tile to plant it.
- Inspect: tap a tower to view its emergence state, active challengers, cleared floors, deaths and recent records.
- Existing terrain/biome painting, species spawning, divine powers, laws, pause/speed, save/load and world generation remain available.

## Validation
- Unit tests for all 99 floor identities, 11×9 composition, monotonic threat, deterministic outcomes, bounded rewards, invalid placement, duplicate placement, enrollment limits, floor success/failure/death and save-sidecar round trips.
- Legacy Creature fixture test confirms the new progression fields default to zero and the pinned serial UID remains unchanged.
- WorldCreatorSystems tests cover age bounds, all civilization focus presets and bounded evolution blessing.
- Run the full JVM unit-test suite and signed release APK workflow. Do not claim the APK exists until the workflow verifies and publishes it.
