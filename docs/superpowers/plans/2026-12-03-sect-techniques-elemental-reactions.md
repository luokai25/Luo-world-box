# Sect Technique Inheritance and Elemental Reactions — Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans task by task. Keep checkboxes current.

**Goal:** Make sects transmit learned cultivation techniques and make elemental spells react to target affinity and terrain.

**Architecture:** Add a pure `TechniqueSystems` calculator over a new Creature bitmask, plus a pure `ElementalReactions` rule table. Integrate their bounded outputs into the existing cultivation, tribulation, spell and combat action paths. Expose both systems in the World Atlas.

**Tech Stack:** Kotlin 1.9.24, Android Gradle Plugin 8.5.2, JDK 17, JUnit 4.13.2.

**Spec:** `docs/superpowers/specs/2026-12-03-sect-techniques-elemental-reactions-design.md`

## Global Constraints
- Main branch only; no secondary branches.
- Android 8.0+; offline; no paid assets or runtime network calls.
- Keep spell ownership in Creature.spells; techniques use a separate bitmask.
- Pin Creature's original serialVersionUID (-7614730535761488645L) and verify old-save compatibility.
- Technique bonuses must be neutral when none are learned and capped when many are learned.
- Existing spell behavior must remain unchanged when no elemental reaction or terrain affinity applies.
- Unit tests must run before signed APK release.

## Review Focus
- Old Creature saves load with an empty technique bitmask and retain their existing spell flags.
- Technique indexes 0 and 63 work; index 64 is rejected safely.
- A disciple cannot learn a technique without its civilization prerequisite, realm and skill requirements.
- A master teaches only techniques they know and only to members of the same sect.
- No repeated learning, duplicate bit flags or negative multipliers.
- Elemental reactions are directional; reverse matchups are not silently treated as identical.
- Unaffiliated targets receive no elemental matchup bonus.
- Terrain multipliers are bounded and applied exactly once.
- No per-frame O(creatures × techniques) or O(buildings²) work is introduced.

---

### Task 1: Technique bitmask and pure rules

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/Entities.kt`
- Create: `app/src/main/java/com/luokai/luoworldbox/core/civ/TechniqueSystems.kt`
- Test: `app/src/test/java/com/luokai/luoworldbox/core/civ/TechniqueSystemsTest.kt`
- Test: `app/src/test/java/com/luokai/luoworldbox/core/civ/CreatureTechniqueSaveCompatibilityTest.kt`

- [ ] Add Creature.cultivationTechniques and pin its original serialization UID.
- [ ] Define 14 techniques with stable IDs, research prerequisites, realm/skill gates and bounded effects.
- [ ] Implement bitmask read/write/count helpers and passive multiplier functions.
- [ ] Implement master-to-disciple teaching and slow independent discovery.
- [ ] Test all 14 definitions, duplicate learning, bounds, multipliers, prerequisites and master eligibility.
- [ ] Test legacy Creature UID and serialization round-trip.

### Task 2: Elemental reactions

**Files:**
- Create: `app/src/main/java/com/luokai/luoworldbox/core/civ/ElementalReactions.kt`
- Test: `app/src/test/java/com/luokai/luoworldbox/core/civ/ElementalReactionsTest.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Magic.kt`

- [ ] Define directional reactions for the nine elements, including damage and optional status effects.
- [ ] Define bounded terrain affinity modifiers for existing tile types.
- [ ] Apply each reaction once inside elementHit, preserving current base elemental effects.
- [ ] Test directional matchups, neutral cases, terrain bounds and status values.

### Task 3: Simulation integration

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Cultivation.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Magic.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Civ.kt`

- [ ] Apply technique Qi multipliers during meditation and passive cultivation.
- [ ] Apply technique tribulation resistance at the damage calculation boundary.
- [ ] Apply technique spell power and mana efficiency during casting.
- [ ] Apply physical mastery bonuses only to physical attacks, not spell damage.
- [ ] Trigger technique study from meditation and mage training without adding per-frame scans.

### Task 4: World Atlas and verification

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/Report.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/MainActivity.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Content.kt` only for validation rules.

- [ ] Add a sect-technique compendium showing masters, disciples and learned lineages.
- [ ] Add an elemental-reaction compendium with matchup and terrain explanations.
- [ ] Run all JVM unit tests.
- [ ] Build and publish the signed APK.
- [ ] Confirm the release commit is on main and no secondary branches exist.
