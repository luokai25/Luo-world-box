# Knowledge Disciplines and Advanced Institutions Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Deepen civilization research into distinct disciplines, make scholarship a real learned skill, and add advanced institutions that physically improve their associated fields.

**Architecture:** Keep the existing Kotlin simulation and serialized entity shapes. Add a derived `KnowledgeSystems` layer that classifies existing and new technologies, measures institution support, and converts scholar work into bounded research and Dao/arcane mastery. Expand the existing content tables and repair the building-effect vector so knowledge institutions can grant the already-reserved insight effect. No new serialized fields.

**Tech Stack:** Kotlin, Android app module, JUnit 4, GitHub Actions signed-APK release workflow.

**Spec:** Existing civilization simulation in `Civ.kt`, `Content.kt`, `Entities.kt`, `DistrictSystems.kt`, and current research/cultivation/magic tests.

## Global Constraints

- Work only on `main`; do not create or leave secondary branches.
- Preserve the current World Box god-sandbox loop and existing simulation architecture.
- Preserve serialized `Creature` and `Village` compatibility; do not change their serialVersionUIDs or add persisted fields in this slice.
- Keep research and mastery bonuses bounded and neutral when no matching buildings or training exist.
- Keep the 208-technology ceiling implied by the 144-entry legacy array plus 64-bit extension.
- Keep building footprints within 1..3 tiles and reuse existing renderer archetypes.
- Every successful main-branch build must pass JVM tests and publish a signed APK through the existing workflow.

## Review Focus

- Old saves with a 144-entry technology array must still learn appended technology IDs; test the current compatibility fixture.
- New technology prerequisites must exist and form an acyclic graph; test all edges.
- Insight must be represented in every building effect vector and remain neutral for old buildings without an insight value.
- Specialist bonuses must not exceed the stated caps even in a settlement with every new institution.
- Scholar study must improve only the matching Dao or Arcane discipline and must not create free mastery while idle.

---

### Task 1: Add the research-discipline contract

**Files:**
- Create: `app/src/test/java/com/luokai/luoworldbox/core/civ/KnowledgeSystemsTest.kt`
- Create: `docs/superpowers/plans/2026-12-03-knowledge-disciplines.md`

- [x] Write tests for discipline classification, specialist building affinity, scholar output bounds, discipline-specific training, insight building effects, new content references, and technology graph validation.
- [x] Run the focused JVM test and confirm it fails because the new API/content is absent.
- [x] Implement the smallest `KnowledgeSystems` API satisfying the tests.
- [x] Run the focused test and full JVM suite.

### Task 2: Repair insight effects and expand institutions

**Files:**
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Content.kt`
- Modify: `app/src/test/java/com/luokai/luoworldbox/core/civ/KnowledgeSystemsTest.kt`

- [x] Extend building effect vectors from 11 to 12 entries and parse the `i` insight key at index 11.
- [x] Add eight prerequisite-linked technologies and eight matching institutions, using existing archetypes and 1..3 tile footprints.
- [x] Add cycle, capacity, duplicate-ID, and reference validation.
- [x] Run focused and full JVM tests.

### Task 3: Integrate scholar specialization into the simulation

**Files:**
- Create: `app/src/main/java/com/luokai/luoworldbox/core/civ/KnowledgeSystems.kt`
- Modify: `app/src/main/java/com/luokai/luoworldbox/core/civ/Civ.kt`

- [x] Use institution affinity when choosing the next eligible technology.
- [x] Apply bounded scholar output to scholar work sessions.
- [x] Train Arcane Control or Dao Insight only when scholars study the corresponding discipline.
- [x] Keep existing research prerequisites and village personality weights intact.
- [x] Run focused and full JVM tests.

### Task 4: Document and ship

**Files:**
- Modify: `README.md`
- Modify: `docs/superpowers/plans/2026-12-03-knowledge-disciplines.md`

- [x] Document the new research disciplines and institutions.
- [x] Mark verified plan steps complete only after CI evidence.
- [x] Review the final diff and inspect the main-branch workflow.
- [x] Confirm JVM tests, signed APK verification, and release publication.


**Verified:** GitHub Actions run #63 passed all JVM tests, signed release APK build, APK existence verification and publication as `v0.1.63`.
