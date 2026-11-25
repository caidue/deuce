---
type: Component
title: Frontend
description: Angular 22 application shell with a Phaser 4 scene that renders the club world.
tags: [technology, frontend, angular, phaser]
status: stable
resource: ../../frontend
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Structure

| Path | Role |
|---|---|
| `src/app/app.ts` | Layout: top bar, world, side panels, text box |
| `src/app/world/club-world.ts` | Hosts the Phaser game; loaded lazily with `@defer` because Phaser is large |
| `src/app/world/club-scene.ts` | The club scene (tiles, courts, scoreboard, animations) |
| `src/app/world/club-map.ts` | Tile layout (Kenney Tiny Town indices) |
| `src/app/ui/` | Menu box and typewriter text box |
| `src/app/theme/palette.ts` | Global palette, mirrored as CSS custom properties in `styles.css` |
| `public/assets/pixel/` | Placeholder CC0 assets and `CREDITS.md` |

# Rules

- Phaser renders only the world; Angular renders all panels. They will share state through a signal store (phase 3).
- Base resolution 320×180, nearest-neighbour scaling, 16px tiles.
- Zoneless Angular with standalone components and signals.

See [visual metaphor](../architecture/visual-metaphor.md).
