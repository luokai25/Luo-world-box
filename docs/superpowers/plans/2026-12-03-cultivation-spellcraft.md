# Cultivation Path Synergies and Advanced Spellcraft

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make learned cultivation arts combine into meaningful path synergies and deepen the spell catalogue without exceeding the existing 64-bit spell/technique ownership masks.

**Architecture:** Extend the current derived technique catalogue (no new serialized Creature fields), add explicit two-technique synergies with bounded effects, add ten late-game spells using the existing spell execution model, and implement the already-declared `ignite` spell kind so every content kind has an actual execution path.

**Tech Stack:** Kotlin, Android simulation, JUnit 4, GitHub Actions signed-APK release workflow.

## Global Constraints

- Work only on `main`; do not create secondary branches.
- Preserve Creature serialization and the current save format.
- Keep technique ownership within 64 bits and spells at or below 64.
- Keep passive and synergy bonuses capped; no unbounded combo stacking.
- Do not add new spell kinds without implementing and testing their execution route.
- Maintain existing nine-element system, terrain affinity and faction targeting.

## Task 1: Specify path synergies and spell catalogue

- [ ] Add failing tests for 22 techniques, eight two-art synergies, bounded combined bonuses, 60 spells and supported/combat spell routing.
- [ ] Run JVM tests and confirm the new contracts fail before implementation.

## Task 2: Deepen cultivation paths

- [ ] Add eight research- and realm-gated techniques without changing serialized state.
- [ ] Add eight explicit two-technique synergies for Qi, body, sword, formation, soul, tribulation and celestial paths.
- [ ] Integrate synergy bonuses into existing cultivation, combat, spell and tribulation multipliers with hard caps.
- [ ] Add tests for incomplete pairs, complete pairs, and maximum combined bonuses.

## Task 3: Expand elemental spellcraft

- [ ] Add ten advanced spells with unique IDs and valid technology gates.
- [ ] Centralize supported and combat spell-kind definitions.
- [ ] Implement the existing `ignite` spell kind and route it through combat AI.
- [ ] Ensure every spell remains within the 64-bit ownership mask and has a supported execution kind.

## Task 4: Expose and ship

- [ ] Add synergy details to the World Atlas technique report.
- [ ] Update README counts and explain the new cultivation and spellcraft systems.
- [ ] Run all JVM tests, build and verify the signed APK, then confirm release publication.
