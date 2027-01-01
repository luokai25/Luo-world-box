# WorldBox-style gameplay interface reference and implementation

This document records the public reference research used to align Luo World Box's gameplay HUD with the interaction language of WorldBox while keeping all artwork and implementation original.

## Reference layout

- The world remains the dominant, unobstructed play surface.
- A compact bottom dock contains category tabs and a dense two-row power palette.
- The category strip uses eight groups: terrain/world shaping, life, creatures, nature/disasters, chaos/destruction, tools, civilization, and divine powers.
- Power buttons are icon-first illustrated tiles. The selected tool is identified by a clear warm-red outline and marker; its name remains in the live status line.
- Undo/redo and pause/time-speed controls remain grouped at the left of the dock.
- Brush settings and the main menu remain reachable from the upper corners; the minimap remains a separate map overlay.
- Inspection panels, modal windows, and contextual information use the same dark slate surface language as the gameplay HUD.

## Palette applied

| Role | Colour |
|---|---|
| Main dock / panel | `#17212A` |
| Raised control | `#202D37` |
| Selected / secondary surface | `#2C3B46` |
| Fine border | `#66747D` |
| Primary text | `#F3F5F6` |
| Secondary text | `#B5C0C7` |
| Active tab / selected power | `#E46A50` |
| Active edge highlight | `#FF8A68` |

## Community and official feedback considered

- The official changelog documents power-bar resizing, a ghost preview while resizing, improved selection borders, selection history, multi-unit selection UI, new meta-object power tabs, and mobile rotation support. These establish that the HUD must remain touch-friendly, adaptable, and selection-aware.
- Community feedback asks for a smaller or hideable toolbar on PC, while mobile players value the large touch targets. The design therefore keeps generous mobile hit areas but uses icon-first tiles to reduce visual density and text clipping.
- A community discussion explains that the horizontal mobile layout supports resizing the bottom power bar. The current implementation preserves its horizontal scrolling model and two-row touch geometry rather than compressing the world view with a third row.
- A player proposal recommends keeping pause and time-speed controls immediately accessible instead of burying them behind repeated tab changes. Luo keeps these controls permanently visible at the dock edge.

## Source references

- Official WorldBox changelog: https://www.superworldbox.com/changelog
- WorldBox powers catalogue and eight category groups: https://worldbox.wiki/w/Powers
- Official wiki mobile controls: https://the-official-worldbox-wiki.fandom.com/wiki/Tutorial_Bear
- UI/UX improvement proposal: https://ideabox.featureupvote.com/suggestions/257315/ui-and-ux-improvements-for-pc
- Toolbar-size discussion: https://steamcommunity.com/app/1206560/discussions/0/3195863700531163528
- Power-bar resize discussion: https://www.reddit.com/r/Worldbox/comments/rv2k42
- Gameplay HUD screenshot reference: https://www.nme.com/wp-content/uploads/2022/02/Worldbox-3-2000x1270-1.jpg
- Additional full-screen gameplay reference: https://multiplayer.net-cdn.it/thumbs/images/2022/02/01/worldbox-god-simulator_10_jpg_800x0_crop_upscale_q85.jpg

## Implementation notes

`GameView.kt` keeps the existing category selection, two-row scrolling, power activation, undo/redo, pause, speed, brush, menu, and minimap behavior. The redesign changes the HUD presentation and shared panel palette without replacing simulation logic or changing the touch target coordinates. Power tiles no longer truncate names inside 50dp buttons; they use the icon artwork at the centre of the tile, matching the reference game's compact visual-first palette.

This is an original Luo implementation inspired by the reference interaction patterns. WorldBox logos, icons, sprites, and other proprietary assets are not copied into the repository.
