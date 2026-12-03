# Cultural Research Priorities

**Goal:** Make all ten research disciplines respond to the civilization's actual cultural strengths, rather than routing new technologies through a generic fallback weight.

**Architecture:** Keep the current Village personality fields and existing research loop. Add one bounded field-priority function to `KnowledgeSystems`, and route technology selection through it. No serialized fields or new state.

## Constraints
- Work only on `main`.
- Preserve current culture values and the existing technology prerequisite graph.
- Keep all weights positive and bounded; do not let one personality suppress all other research.
- Matching institutions remain a separate multiplier from cultural preference.
- Verify JVM tests and the signed release pipeline.

## Tasks
- [ ] Add failing tests for military, Dao/spiritual and arcane/scholarly research preferences.
- [ ] Implement field-specific priority weights for all ten research fields.
- [ ] Replace legacy four-set flavor routing with the new field system.
- [ ] Verify new technologies receive their correct cultural preference.
- [ ] Run all JVM tests and publish the signed APK.
