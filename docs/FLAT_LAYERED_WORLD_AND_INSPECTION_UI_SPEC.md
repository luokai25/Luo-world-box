# Luo World Box — Flat Layered World & Inspection UI Specification

Status: active implementation direction, replacing the experimental spatial/4D presentation.

## Non-negotiable world presentation

- Keep the existing native top-down 2D map as the default and primary view.
- Do not expose a 3D mode, orbit controls, perspective camera, or 4D/W-axis controls in the player HUD or main menu.
- Do not render the legacy 4D dimensional overlay over the normal map.
- Keep simulation systems and save data intact unless a later, explicit migration is designed. Retiring a UI is not permission to delete unrelated world systems.

## Layered-plane interaction

The world remains a 2D illustrated map. The player can move the viewing plane with a two-finger gesture:
- Horizontal movement pans across the world as it does today.
- Vertical movement shifts the viewing plane through a continuous depth/altitude range.
- The surface is the neutral/default plane and must return exactly to the existing top-down map.
- Moving below the surface reveals a distinct underground world: strata, caverns, underground water, minerals, roots, ruins and subterranean life.
- Moving above the surface reveals the cloud layer and a distinct sky realm, including floating islands and airborne locations.
- The underground and sky are real, separately inspectable layers, not a tilted 3D model or duplicated tinted copy of the surface.
- Pinch zoom remains independent and must stay anchored beneath the fingers. Two-finger pan and pinch must coexist without accidental power activation.
- Provide a small, elegant depth/altitude indicator and clear layer names; avoid a bulky mode-switch toolbar.
- Transition between layers should be smooth, with parallax, atmospheric fades, cloud occlusion and clear visual separation. The surface remains readable during transitions.
- Layer selection, panning, zooming and inspection must be performant on low-memory Android devices.

## WorldBox-inspired entity inspection

When a creature, human, building, settlement, or other entity is tapped:
- Open a polished, compact, illustrated inspection card inspired by WorldBox's information hierarchy, not copied assets.
- Creature cards prioritize portrait/sprite, name/species, age, health, status, profession, culture/kingdom, traits, equipment, skills and history.
- Building cards prioritize illustrated building identity, owner/settlement, tier, function, residents, production, condition and upgrade/research context.
- Use clear section headers, grouped metrics, readable icons, restrained borders and consistent spacing. Avoid dumping everything into one long paragraph.
- Related entities should be navigable from the card.
- Opening any inspection card pauses the simulation; closing it restores the previous pause/running state.
- Selection must work consistently in surface, underground and sky layers.

## Powers and divine abilities

- Keep exactly one player-facing Divine/Godly Worldcraft power category in the power bar.
- Do not duplicate the divine skill catalogue as a second competing menu destination.
- Keep the separate Gods & Demigods/Pantheon directory for inspecting actual gods, worship, lineage and mortal ascension; it is an entity/system directory, not another power picker.

## Implementation sequence

1. Retire the experimental 3D/4D controls, overlays and menu entry while preserving the simulation/save systems.
2. Implement a deterministic depth/altitude camera state and two-finger plane-shift gesture, preserving anchored pinch zoom and normal 2D pan.
3. Build distinct underground and sky layer renderers using world-seed-stable generation and bounded viewport work.
4. Connect layer-specific selection, terrain editing and creature/building inspection without breaking existing surface interactions.
5. Redesign entity inspection cards around entity-specific information hierarchy and pause/resume behavior.
6. Consolidate divine abilities into one power category and validate every tab and touch target.
7. Run JVM tests, Android release build, save/load compatibility checks, and device testing before declaring the work complete.

## Acceptance criteria

- The game opens directly into the existing flat top-down map.
- There is no visible 3D or 4D switch, no orbit UI, no 4D overlay and no 4D studio menu entry.
- Two-finger gestures pan the map and shift depth/altitude; pinch zoom remains smooth and anchored.
- Underground and sky layers contain distinct content and are not merely visual filters.
- Tapping people/buildings opens consistent, polished, WorldBox-inspired information cards and pauses the simulation.
- Divine powers have one obvious home.
- Existing worlds still load and retain their creatures, civilizations, buildings, gods, towers and other systems.
