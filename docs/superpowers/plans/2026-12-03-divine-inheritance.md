# Divine Inheritance Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Extend divine Tower rewards into persistent god-specific discipleship, ranked techniques, and a rare successor path.

**Architecture:** Store compact progression fields on the existing serialized Creature (whose serialVersionUID is pinned), and isolate rules in DivineInheritanceSystems. Hook Tower victories and the existing GodSystems simulation into that system; expose progression through creature inspection reports.

**Tech Stack:** Kotlin, Java serialization, existing Android/JVM unit-test setup.

**Spec:** Existing divine Tower trials and the agreed Divine Inheritance expansion.

## Global Constraints
- Modify the existing game; do not replace its architecture or UI.
- Preserve old serialized worlds by keeping Creature's existing serialVersionUID.
- Keep per-tick work linear in creatures and bounded by existing world population limits.
- Work only on main; do not create branches or pull requests.

## Review Focus
- Dead or non-sapient candidates cannot pledge.
- A distant god cannot accept a disciple.
- Training must stop when the patron is dead or too far away.
- Tower wins for a different god must not advance the disciple's discipline.
- A god can have only one living mortal successor at a time.

---

### Task 1: Persistent discipleship and ranked techniques

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/Entities.kt`
- Create: `app/src/main/java/com/luokai/luoworldbox/core/DivineInheritanceSystems.kt`
- Test: `app/src/test/java/com/luokai/luoworldbox/core/DivineInheritanceSystemsTest.kt`

**Interfaces:**
- `pledge(world, creature, patronId): Boolean`
- `tick(world, dt)`
- `recordTowerVictory(world, creature, floor, patron)`
- `claimSuccessorship(world, creature): Boolean`
- `summary(world, creature): String`

- [ ] Write tests for pledge validation, proximity training, ranked technique unlocks, matching tower progression, and unique successor eligibility.
- [ ] Run the focused JVM test and confirm it fails before implementation.
- [ ] Add backward-compatible Creature progression fields and implement the inheritance rules.
- [ ] Run focused and full JVM unit tests.
- [ ] Commit the task.

### Task 2: Connect existing systems and surface progression

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/GodSystems.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/TowerSystems.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/Report.kt`

- [ ] Advance matching disciples on Tower victories.
- [ ] Tick nearby disciples from the existing divine simulation.
- [ ] Include disciples and successor status in god and creature reports.
- [ ] Run JVM tests and release APK verification.
- [ ] Commit the integration.

