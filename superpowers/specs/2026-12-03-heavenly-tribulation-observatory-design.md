# Heavenly Tribulation Variants and Observatory

**Status:** designed

## Intent
Make cultivation breakthroughs feel like distinct heavenly trials shaped by a cultivator's elemental affinity, and give civilizations a meaningful institution for studying and preparing for those trials.

## Goals
- Add nine distinct elemental tribulation variants with unique names, visual colors, damage profiles and secondary effects.
- Resolve a cultivator's variant from their existing elemental affinity; unaligned cultivators face the default lightning trial.
- Scale trial intensity with realm while keeping damage multipliers bounded.
- Add a Heavenly Tribulation Lore technology and a Tribulation Observatory building.
- Let an observatory in the cultivator's home village provide a modest, non-stacking preparation reduction.
- Add a fifteenth learned technique, Heavenly Trial Reader, gated by the new research and Dao/Arcane mastery.
- Expose the trial variants and preparation rules in the World Atlas.
- Preserve all existing saves without adding serialized fields.

## Design

### Elemental trials
Each of the nine existing elements has a fixed trial profile:
- Fire: elevated damage and accumulating burn.
- Water: lower direct damage but drains a small portion of stored qi.
- Earth: heavy strikes with a brief grounding effect.
- Wind: disruptive strikes that briefly interrupt movement.
- Lightning: a stronger direct strike with a small burn extension.
- Ice: moderate damage and a longer freeze.
- Light: reduced damage and a small restorative pulse.
- Dark: elevated damage and qi erosion.
- Nature: reduced damage and a restorative pulse.

Profiles are static data, not random status mutations. Repeated secondary effects are bounded by existing burn/freeze caps and non-negative qi.

### Intensity and preparation
- Base variant damage scales by realm using a small additive factor, then clamps to a fixed maximum.
- A Tribulation Observatory in the creature's village applies one 8% preparation reduction.
- The village lookup occurs only when a bolt lands, not every frame.
- No new Zone or Creature field is required; variant selection is derived from the creature's current element.

### Knowledge and construction
- Add `heavenly_tribulation_lore`, requiring late-game cosmic and formation knowledge.
- Add `tribulation_observatory`, a cultivation building with knowledge, mana and qi outputs.
- The existing cultivation+knowledge district rule lets it connect to archives and academies.
- Add `heavenly_trial_reader`, a fifteenth sect technique requiring the new research, realm and mastery thresholds.

### Save compatibility
- No new serialized fields are added.
- Existing Creature technique mask and Village technology extension remain unchanged.
- Existing saves can discover the new technology and building through the normal content tables.

## Constraints
- Kotlin 1.9.24, Android 8.0+, offline.
- Main branch only.
- No new runtime dependencies or paid assets.
- No per-frame village/building scans.
- Keep all damage, burn, freeze and qi effects bounded.

## Approaches considered
1. Derive trial variant from existing Creature.element and query the observatory at strike time (chosen): no save migration and no new Zone state.
2. Persist the chosen trial on Zone: unnecessary serialized state and migration.
3. Randomly select a trial every bolt: visually varied but inconsistent and difficult to prepare against.

The deterministic affinity-based variant is chosen so a cultivator's constitution matters and players can understand what they are preparing for.
