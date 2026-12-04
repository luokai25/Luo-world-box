# Sect Technique Inheritance and Elemental Reactions

**Status:** designed

## Intent
Make cultivation lineages and elemental magic feel learned, inherited and context-sensitive. A sect should transmit real techniques from masters to disciples, while spells should react to an opponent's affinity and the terrain instead of applying identical effects everywhere.

## Goals
- Add 14 distinct cultivation/arcane techniques with prerequisites, realm requirements, skill requirements and bounded passive effects.
- Allow sect masters to teach techniques they personally know; allow qualified disciples to discover techniques through sustained practice.
- Persist learned techniques in a dedicated bitmask on Creature without changing the existing spell bitmask.
- Preserve existing Creature saves by pinning the original serialization UID and defaulting the new bitmask to zero when loading older saves.
- Add elemental matchup reactions and terrain affinity modifiers for all nine existing elements.
- Integrate technique passives into cultivation gain, tribulation survival, spell power, mana cost and combat mastery.
- Expose technique inheritance and elemental reaction compendia in the World Atlas.

## Non-goals
- No new network features, paid assets, external runtime dependencies, multiplayer, or changes to the world map format.
- No wholesale rewrite of the existing spell-casting pipeline or sect membership rules.
- No new Creature fields beyond one versioned technique bitmask; no new fields on World or Village.

## Design

### Technique memory and save compatibility
- Creature gains a 64-bit `cultivationTechniques` mask. Technique index 0–63 maps to the corresponding bit.
- The existing `spells` mask remains dedicated to spell IDs; spell and technique flags cannot collide.
- Creature's original serialVersionUID is pinned at `-7614730535761488645L`. Older saves deserialize with the new bitmask set to zero.
- The content validator asserts that technique count stays within 64 and spell IDs remain within their existing Long bitmask capacity.

### Learning and inheritance
- Each technique declares a stable ID, name, path, description, required civilization technology, minimum realm, Dao Insight requirement, Arcane Control requirement, and passive bonuses.
- A disciple can learn only when their village knows the required technology and the disciple meets the realm/skill requirements.
- A sect master can teach only techniques the master has personally learned. Teaching chance scales modestly with master Insight, village Insight output and academy buildings.
- A qualified cultivator can slowly discover an available technique through repeated meditation when no eligible master is available.
- Learning is one-time, deterministic once granted, and logged in world history. The system never grants a technique that bypasses its research prerequisite.

### Technique effects
- Qi efficiency, tribulation resistance, spell power, mana efficiency, physical attack and defense bonuses are accumulated from learned techniques.
- Each effect channel has a hard cap. No techniques means a neutral multiplier of exactly 1.0.
- Technique effects apply at existing action boundaries; no per-frame scans.

### Elemental reactions
- Reaction rules are directional pairs of the nine existing elements. Each reaction has a stable name, concise description, bounded damage multiplier and optional status/utility effect (burn, freeze, extinguish or caster healing).
- Target affinity is read from the target creature's existing element field. Unaffiliated targets receive no matchup bonus.
- Terrain modifiers use existing tile IDs (forest, water, mountain, snow, lava, spirit and crystal) and remain bounded.
- Reaction damage is calculated once and reused by secondary effects, avoiding accidental double multiplication.
- Existing base spell behavior remains intact when no reaction or terrain affinity applies.

## Constraints
- Native Kotlin, Android 8.0+, offline.
- Main branch only; no secondary branches.
- No new runtime dependencies; JUnit 4 only for local tests.
- Preserve old Creature save compatibility using the original UID.
- Keep spell IDs in the existing spell bitmask; do not repurpose its upper bits.

## Approaches considered
1. Dedicated Creature technique bitmask with a pinned UID (chosen): clean separation from spell flags, 64 techniques, no ambiguity.
2. Reuse upper bits of the spell mask: compact but creates a permanent ceiling/collision risk when the spell catalogue grows.
3. Persist a list of technique objects: flexible but heavier serialization and more save migration work.

The dedicated bitmask is chosen because technique ownership is per creature, stable, cheap to query and independent from spell ownership.
