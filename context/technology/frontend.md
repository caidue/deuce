---
type: Component
title: Frontend
description: Angular 22 lab UI with a Phaser 4 club world, driven live by lab-service (SSE) or by recorded runs.
tags: [technology, frontend, angular, phaser]
status: stable
resource: ../../frontend
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-27T00:50:00Z"
---

# Structure

| Path | Role |
|---|---|
| `src/app/app.ts` | Layout: top bar, world, side panels, text box |
| `src/app/world/club-world.ts` | Hosts the Phaser game; loaded lazily with `@defer` because Phaser is large; forwards played steps to the scene |
| `src/app/world/club-scene.ts` | The club scene: one animation per saga step (runner for Epic, envelope via Kafka for Anthology, purple undo, coins, court) |
| `src/app/lab/saga-lab.ts` | Signal store: follows the newest saga, queues its steps in the order they happened, plays one per beat (time dilation, 1.1 s), keeps the last run's result. Live (SSE) or replay |
| `src/app/lab/lab-api.ts`, `lab-types.ts` | lab-service client (`/lab/runs`, `/lab/stream` via `EventSource`) and its JSON types |
| `src/app/lab/lab-controls.ts`, `saga-cube.ts`, `saga-steps.ts`, `run-stats.ts`, `saga-comparison.ts`, `narration.ts` | Panels: scenario picker and the saga cube (three switches as axes, click a corner or flip a switch), replay; the steps menu (chronological: late telemetry is sorted in); metrics and invariants; the comparison of all eight from `GET /lab/comparison`; text box lines |
| `public/replays/` | Recorded runs (format of `GET /lab/runs/{id}`) that play without a backend; a replay shows a recorded network fault while its steps fall inside the fault's window |
| `proxy.conf.json` | Dev server proxies `/lab` to lab-service on 8107 |
| `Dockerfile`, `npm run image` | Image `deuce/frontend:0.1.0-SNAPSHOT`: the build served by `jwebserver` from the services' JRE base (ADR 0025); the cluster serves it at `http://localhost:9080` |
| `src/app/world/club-map.ts` | Tile layout (Kenney Tiny Town indices) |
| `src/app/ui/` | Menu box and typewriter text box |
| `src/app/theme/palette.ts` | Global palette, mirrored as CSS custom properties in `styles.css` |
| `public/assets/pixel/` | Placeholder CC0 assets and `CREDITS.md` |

# Rules

- Phaser renders only the world; Angular renders all panels. Both read the `SagaLab` store: panels through signals, the scene through `onPlayed`.
- Every animation comes from a reported saga step (ADR 0011); replays go through the same store as live steps.
- Base resolution 320×180, nearest-neighbour scaling, 16px tiles.
- Zoneless Angular with standalone components and signals.
- API calls use relative paths (`/lab/...`), so the UI works behind any origin that also routes the API: the dev server's proxy or the cluster's Ingress.
- Screenshots in headless Chromium: read the page now and then (for example every 500 ms) while waiting, or the screenshot shows an old frame.

See [visual metaphor](../architecture/visual-metaphor.md).
