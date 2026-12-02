# Civilization District Networks Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make compatible village buildings form districts whose bonuses influence research, specialist training, cultivation and magic.

**Architecture:** Add a pure Kotlin `DistrictSystems` calculator over existing `Building` rectangles and `BType.cat` metadata. Apply its capped bonuses during the existing `civRecompute` path, let the building planner score candidate placements with the same pair rules, and expose a derived summary in the World Atlas. No new serialized fields are introduced.

**Tech Stack:** Kotlin 1.9.24, Android Gradle Plugin 8.5.2, JDK 17, JUnit 4.13.2.

**Spec:** `docs/superpowers/specs/2026-12-03-civilization-district-networks-design.md`

## Global Constraints
- Main branch only; no secondary branches.
- Android 8.0+; offline; no runtime network permissions or paid assets.
- Preserve the original Village serialVersionUID (-1280351550988699679L); use a 64-bit overflow mask for appended technologies so 144-tech saves remain readable. Do not add serialized fields to World, Building or Creature.
- Preserve the existing one-tile building clearance and terrain validation.
- Run JVM unit tests before the signed APK release build.

## Review Focus
- Buildings separated by exactly one tile link; touching, diagonal-only and distant buildings do not link.
- Larger footprints use their full rectangle; no false links through a footprint gap.
- District bonuses remain capped in large settlements.
- Buildings with unsupported categories create no district bonus and never crash planning.
- Existing saves with 144-entry technology arrays must learn and report indexes 144–165 without array bounds failures.
- Older World.discovered arrays must not be indexed beyond their saved length.
- District bonuses must be rebuilt after loading, not only after the next building edit.

---

### Task 1: Pure district rules

**Files:**
- Create: `app/src/main/java/com/luokai/luoworldbox/core/civ/DistrictSystems.kt`
- Test: `app/src/test/java/com/luokai/luoworldbox/core/civ/DistrictSystemsTest.kt`
- Modify: `app/build.gradle.kts`

**Interfaces:**
- `DistrictSystems.apply(buildings: List<Building>, effects: FloatArray)`
- `DistrictSystems.placementScore(type: BType, x: Int, y: Int, buildings: List<Building>): Float`
- `DistrictSystems.describe(buildings: List<Building>): List<String>`

- [ ] Write tests for knowledge campus, magic-cultivation compound, industry-trade quarter, one-tile spacing, diagonal exclusion, footprint overlap, unsupported categories, capped bonuses and placement preference.
- [ ] Write legacy Village tests for 144-entry tech arrays, appended-tech serialization and the pinned serialVersionUID.
- [ ] Run `gradle --no-daemon testDebugUnitTest`; confirm the new tests fail because `DistrictSystems` is not implemented.
- [ ] Add JUnit 4 test dependency and implement the pure calculator with no world or Android dependencies.
- [ ] Re-run the targeted unit tests; require all assertions to pass.

### Task 2: Civilization and building integration

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Civ.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Content.kt` only if effect metadata requires a documented constant; otherwise leave content rows unchanged.

**Interfaces:**
- Add `FX_INSIGHT = 11` alongside the existing effect indexes.
- `civRecompute` applies `DistrictSystems.apply` after summing building effects.
- `civFindSpot` evaluates valid candidates using `DistrictSystems.placementScore`, preserving the existing fallback and clearance checks.
- `civResearch` uses a bounded Insight multiplier.

- [ ] Add the legacy technology overflow bitset to Village, keep its original serialVersionUID, and replace all direct technology-array indexing with safe Village accessors.
- [ ] Bounds-check the World.discovered array when new technologies are learned from older saves.
- [ ] Recompute every village after SaveStore.load so district effects are rebuilt.
- [ ] Add a regression test for the district calculator's effect vector and caps before integration.
- [ ] Wire district effects into `civRecompute` and district-aware site selection.
- [ ] Verify capacity, ordinary building effects, and no-district fallback remain unchanged.

### Task 3: Skills, cultivation and magic

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Cultivation.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Magic.kt`

**Interfaces:**
- Cultivator training uses local village Qi and Insight output to increase Qi and Dao Insight, with hard caps.
- Mage work grows Arcane Control; district Mana and Insight effects give bounded spell-power and mana-cost modifiers.
- Creatures outside villages retain their current baseline behavior.

- [ ] Add tests for the bounded multiplier helpers (no district, positive district, very large district).
- [ ] Apply the helpers at existing cultivation and casting action boundaries.
- [ ] Verify no-district output is mathematically identical to the current baseline.

### Task 4: World Atlas reporting and release gate

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/Report.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/MainActivity.kt`
- Modify: `.github/workflows/release.yml`

- [ ] Add a derived district report grouped by village and district family.
- [ ] Add a World Atlas entry that reports active links and their bonuses.
- [ ] Run `gradle --no-daemon testDebugUnitTest` and `gradle --no-daemon --stacktrace assembleRelease`.
- [ ] Update CI so tests run before APK build and release.
- [ ] Confirm only `main` exists and the release attaches an APK for the tested commit.
