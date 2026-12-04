# Civilization District Networks

**Status:** designed

## Intent
Turn villages from collections of individually productive buildings into planned districts. Compatible institutions placed within the existing one-tile building clearance should reinforce each other, so knowledge campuses, sect-and-arcane compounds, trade-industry quarters, food infrastructure and defensive civic blocks create visible strategic differences between civilizations.

## Goals
- Give compatible neighboring buildings deterministic district links and capped aggregate bonuses.
- Make the planner prefer compatible locations while preserving its current footprint, terrain and clearance rules.
- Feed district output into research, Dao Insight, Arcane Control, cultivation qi gain and spell efficiency/power.
- Expose active district links and their bonuses in the World Atlas.
- Keep the simulation offline, deterministic for a fixed building layout, and safe for existing saves.

## Non-goals
- No new world-generation pipeline, new building placement rules that allow overlap, multiplayer, paid assets, network access or new serialized entity fields.
- No wholesale rewrite of the technology tree, combat AI or save format.
- No new visual assets are required in this increment.

## Design
- A district link exists when two building rectangles have exactly one empty tile between them along one axis and overlap along the other axis. Diagonal-only and distant pairs do not link. This matches the current placement clearance.
- Links are category-pair rules, not arbitrary proximity bonuses: knowledge+knowledge, knowledge+magic, knowledge+cultivation, magic+cultivation, industry+trade, industry+industry, food+infra, infra+military, religion+cultivation and trade+trade.
- Each link contributes small bonuses to the existing effect vector: science, food, defense, faith, trade, qi, mana, happiness and crafting. The currently unused twelfth Village.effects slot becomes Insight; per-channel district additions are capped.
- Candidate building sites are evaluated against the same link rules. The best compatible site wins; if no candidate creates a link, the first valid site remains the fallback.
- civRecompute rebuilds ordinary building effects and district effects together. Research, cultivation and magic consume those effects at their existing action boundaries. The system does not run pairwise scans every frame.
- District summaries are derived from current buildings; no district state is serialized.
- Village technology reads/writes use the original BooleanArray for existing indexes and a Long bitset for indexes beyond a legacy save's array length. Save loading recomputes derived village effects after all sidecar data has loaded.

## Constraints
- Android native Kotlin, current Gradle/AGP/Kotlin versions and Android 8.0 minimum remain unchanged.
- Main branch only; no secondary branches.
- Existing saves remain loadable. Village preserves its original serialVersionUID and adds a 64-bit overflow mask for appended technology flags; do not add serialized fields to World, Building or Creature.
- Older World.discovered arrays are bounds-checked when appended technologies are first discovered.
- No external runtime dependencies except JUnit 4 for local JVM tests.
- Release workflow must run unit tests before building/publishing the APK.

## Approaches considered
1. Pure district calculator + existing village effects (chosen): small deterministic subsystem, reuses current building metadata and effect vector, avoids save migrations.
2. Persist explicit district objects on each village: richer identity, but adds serialized state and migration burden for a feature that can be derived cheaply.
3. Run proximity bonuses continuously in the world tick: easy to wire, but repeats O(n²) work and risks frame-time cost.

The pure derived approach is selected because district membership is entirely determined by existing building type and coordinates.
