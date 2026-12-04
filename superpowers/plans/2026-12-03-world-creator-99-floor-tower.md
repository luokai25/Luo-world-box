# World Creator Studio and 99-Floor Tower Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox syntax for tracking.

**Goal:** Add direct world-authoring controls and a persistent, cinematic 99-floor creature trial tower to Luo World Box.

**Architecture:** Keep tower state in a serializable per-slot sidecar managed by TowerSystems; use Creature's pinned serial UID for additive mastery fields; call tower simulation from the existing World.step body; draw the tower in GameView; expose creator actions through MainActivity's Atlas.

**Tech Stack:** Kotlin, Android Canvas/SurfaceView, Java serialization, JUnit 4, existing GitHub Actions signed-APK workflow.

**Spec:** docs/superpowers/specs/2026-12-03-world-creator-99-floor-tower-design.md

## Global Constraints
- Work only on main; do not create or use secondary branches.
- Preserve current world saves; do not add fields or methods to World because its serialVersionUID is not pinned.
- Keep Creature serialVersionUID -7614730535761488645L unchanged.
- Keep Android API 26+, free/no-network/no-permissions policy and existing renderer.
- Tower state must be plain serializable data in an atomic sidecar; never serialize World or Creature references in tower state.
- Use deterministic per-trial RNG independent of World.rnd.
- Tower admission and active-run counts must be bounded.
- Visual animation must not alter creature/world physics or block input.
- No third-party assets or paid generation.

## Review Focus
- Existing save files without a tower sidecar load as an empty tower state.
- Missing/dead creatures during a saved active run are reconciled without crashes or orphaned inside flags.
- Tower placement at map edges, water, overlapping towers and tiny worlds is rejected safely.
- Paused simulation freezes floor progress and emergence; speed changes remain bounded.
- Legacy Creature serialization keeps its exact UID and defaults new fields to zero.

---

### Task 1: Tower domain model and deterministic floor trials

**Files:**
- Create: app/src/main/java/com/luokai/luoworldbox/core/TowerSystems.kt
- Create: app/src/test/java/com/luokai/luoworldbox/core/TowerSystemsTest.kt

**Interfaces:**
- Produces: TowerSystems.floor(number), TowerSystems.all(world), TowerSystems.plant(world,x,y), TowerSystems.tick(world,dt), TowerSystems.summary(world), TowerSystems.save(dir,slot,world), TowerSystems.load(dir,slot,world).
- Produces serializable TowerState, TrialTower, TowerRun and TowerRecord without World/Creature references.

- [ ] Write tests for 99 unique floors, 11 arcs of nine, nine trial kinds per arc, monotonic threat, deterministic resolution and bounded rewards.
- [ ] Run the focused test and confirm expected failures because TowerSystems does not exist.
- [ ] Implement the data model, seeded trial resolver, placement validation and bounded state access.
- [ ] Run focused tests and confirm they pass.

### Task 2: Sidecar persistence and Creature compatibility

**Files:**
- Modify: app/src/main/java/com/luokai/luoworldbox/core/SaveStore.kt
- Modify: app/src/main/java/com/luokai/luoworldbox/core/Entities.kt
- Modify: app/src/test/java/com/luokai/luoworldbox/core/civ/CreatureTechniqueSaveCompatibilityTest.kt
- Test: app/src/test/java/com/luokai/luoworldbox/core/TowerSaveCompatibilityTest.kt

**Interfaces:**
- Consumes: TowerSystems.save/load from Task 1.
- Produces: Creature.towerPower, Creature.towerWins, Creature.towerBestFloor; SaveStore invokes tower sidecar save/load.

- [ ] Add failing legacy Creature assertions for zero defaults and unchanged serial UID.
- [ ] Add failing sidecar round-trip and missing-sidecar tests.
- [ ] Run focused tests and verify the failures.
- [ ] Add bounded mastery fields; incorporate mastery into max HP and combat damage without changing the UID.
- [ ] Persist tower state atomically per slot and restore empty state when no sidecar exists.
- [ ] Run focused compatibility tests and confirm pass.

### Task 3: Tower simulation and creature progression

**Files:**
- Modify: app/src/main/java/com/luokai/luoworldbox/core/World.kt
- Modify: app/src/main/java/com/luokai/luoworldbox/core/TowerSystems.kt
- Modify: app/src/test/java/com/luokai/luoworldbox/core/TowerSystemsTest.kt

**Interfaces:**
- Consumes: Task 1 TowerState and Task 2 Creature mastery fields.
- Produces: automatic gate enrollment, floor-by-floor resolution, rewards, deaths, ascension records and safe reconciliation.

- [ ] Write failing tests for enrollment, floor success, failed attempts, death, ascension, active-run limits and save/load reconciliation.
- [ ] Run focused tests and verify expected failures.
- [ ] Implement TowerSystems.tick and add only a call inside the existing World.step body; do not add World fields or methods.
- [ ] Route lethal outcomes through World.damage; keep creatures hidden only while their run is active.
- [ ] Run focused and full core tests.

### Task 4: World Creator controls

**Files:**
- Create: app/src/main/java/com/luokai/luoworldbox/core/WorldCreatorSystems.kt
- Create: app/src/test/java/com/luokai/luoworldbox/core/WorldCreatorSystemsTest.kt
- Modify: app/src/main/java/com/luokai/luoworldbox/MainActivity.kt

**Interfaces:**
- Produces: WorldCreatorSystems.setAge, setCivilizationFocus and evolutionSurge.

- [ ] Write failing tests for age selection, each civilization focus and bounded creature evolution rewards.
- [ ] Run focused tests and verify expected failures.
- [ ] Implement the pure simulation controls.
- [ ] Add World Creator Studio to the Atlas with direct controls for age, civilization focus, evolution surge and links to laws/system controls.
- [ ] Run focused tests and compile the app.

### Task 5: Tower placement power and anime emergence rendering

**Files:**
- Modify: app/src/main/java/com/luokai/luoworldbox/Powers.kt
- Modify: app/src/main/java/com/luokai/luoworldbox/core/World.kt
- Modify: app/src/main/java/com/luokai/luoworldbox/GameView.kt
- Modify: app/src/main/java/com/luokai/luoworldbox/MainActivity.kt
- Modify: app/src/main/java/com/luokai/luoworldbox/core/Report.kt
- Test: app/src/test/java/com/luokai/luoworldbox/core/TowerSystemsTest.kt

**Interfaces:**
- Consumes: TowerSystems.plant/all/summary and WorldCreatorSystems.
- Produces: Tower of 99 Trials power, placement feedback, code-drawn tower, emergence animation and inspectable status.

- [ ] Add failing tests for invalid/overlapping placement and rise progress pause/bounds.
- [ ] Run focused tests and verify expected failures.
- [ ] Add a single-tap, non-brush tower placement power.
- [ ] Draw the emergence with an eased rise, cracked-earth sigil, rising foundation, 99 floor bands, nine arc rings, glowing gate, summit beam and visual-only dust.
- [ ] Add tower inspection/status and clear placement instructions.
- [ ] Run full JVM tests and signed APK workflow; verify APK artifact and release before claiming completion.

### Task 6: Documentation and final verification

**Files:**
- Modify: README.md
- Verify: all tests, Actions run and published release.

- [ ] Update feature counts and explain creator controls/tower mechanics.
- [ ] Run the full JVM test suite and read its complete result.
- [ ] Verify the signed APK build and release.
- [ ] Review the main-only branch state and inspect the final commit range.
