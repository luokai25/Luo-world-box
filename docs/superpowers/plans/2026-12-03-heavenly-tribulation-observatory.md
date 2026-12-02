# Heavenly Tribulation Variants and Observatory — Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans task by task. Keep checkboxes current.

**Goal:** Add nine affinity-specific heavenly trials, a researchable observatory, and a new sect technique that prepares cultivators for breakthroughs.

**Architecture:** Create a pure `TribulationSystems` rule table. Derive the trial from Creature.element and apply its bounded damage/status profile only when each bolt lands. Use the existing village/building data to apply an observatory preparation modifier. Extend Content, TechniqueSystems and the World Atlas without adding serialized fields.

**Tech Stack:** Kotlin 1.9.24, Android Gradle Plugin 8.5.2, JDK 17, JUnit 4.13.2.

**Spec:** `docs/superpowers/specs/2026-12-03-heavenly-tribulation-observatory-design.md`

## Global Constraints
- Main branch only; no secondary branches.
- Preserve existing saves; do not add Creature, Village, World or Zone fields.
- No new dependencies, paid assets, or runtime network calls.
- Do not perform village/building scans every frame.
- Keep damage multipliers capped, qi non-negative, and burn/freeze duration bounded.
- Keep the current technique and spell bitmasks separate.

## Review Focus
- All nine elemental affinities map to exactly one stable variant; invalid affinity maps to default lightning.
- Variant descriptions and colors are non-empty and unique.
- Realm scaling is monotonic and bounded.
- Observatory preparation reduces damage by exactly the configured amount and never stacks.
- The observatory lookup happens only on a bolt impact.
- Qi drain never makes qi negative; healing never exceeds max HP.
- Existing tribulation flow still kills on lethal damage and promotes only after surviving all bolts.
- The new technique's research/realm/skill requirements are validated.

---

### Task 1: Pure tribulation rules

**Files:**
- Create: `app/src/main/java/com/luokai/luoworldbox/core/civ/TribulationSystems.kt`
- Test: `app/src/test/java/com/luokai/luoworldbox/core/civ/TribulationSystemsTest.kt`

- [ ] Define nine affinity-specific trial profiles and a safe default.
- [ ] Implement realm scaling and the non-stacking observatory preparation multiplier.
- [ ] Test all element mappings, fallback, colors/descriptions, bounds and preparation behavior.

### Task 2: Knowledge, building and technique content

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Content.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/TechniqueSystems.kt`
- Modify: `app/src/test/java/com/luokai/luoworldbox/core/civ/TechniqueSystemsTest.kt`

- [ ] Add Heavenly Tribulation Lore and the Tribulation Observatory building.
- [ ] Add the fifteenth technique, Heavenly Trial Reader, with research and skill gates.
- [ ] Validate new technology/building/technique references and update content counts.
- [ ] Test new technique requirements and multiplier caps.

### Task 3: Simulation and visual integration

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Cultivation.kt`

- [ ] Log the selected trial when a tribulation begins.
- [ ] Use variant color for lightning effects.
- [ ] Apply realm-scaled damage and the observatory preparation modifier only on bolt impacts.
- [ ] Apply burn, freeze, qi drain and healing effects with bounded helpers.
- [ ] Preserve death and successful breakthrough behavior.

### Task 4: World Atlas and verification

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/Report.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/MainActivity.kt`
- Modify: `README.md`

- [ ] Add a heavenly-tribulation compendium with all nine variants and observatory details.
- [ ] Show actual disciple names in sect technique lineages.
- [ ] Update technology/building/technique counts and feature documentation.
- [ ] Run all JVM unit tests.
- [ ] Build and publish the signed APK.
- [ ] Confirm release commit is on main and no secondary branches exist.
