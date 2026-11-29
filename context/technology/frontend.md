---
type: Component
title: Frontend
description: Angular 22 lab UI with an isometric SVG map of the system, driven live by lab-service (SSE) or by recorded runs.
tags: [technology, frontend, angular, svg]
status: stable
resource: ../../frontend
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-29T12:00:00Z"
---

# Structure

| Path | Role |
|---|---|
| `src/app/app.ts`, `app.html`, `app.css` | The page: top bar, the lab in three columns (scenario, map, explanation), then Compare and Architecture |
| `src/app/lab/saga-lab.ts` | Signal store: the picked scenario and saga, follows the newest saga, queues its steps in the order they happened, plays one per beat (time dilation, 1.1 s), keeps the last run's result. Live (SSE) or replay. `epoch` tells the map to start over; `focused` is the step picked on the timeline |
| `src/app/lab/lab-api.ts`, `lab-types.ts` | lab-service client (`/lab/runs`, `/lab/stream` via `EventSource`) and its JSON types; scenarios with summaries and icons, the eight sagas with a summary and their trade-off, the bundled recordings |
| `src/app/lab/narration.ts` | Texts: one sentence per step, short labels, the step's tone (forward, rejected, compensation, pivot), the key idea of a step, what it changed |
| `src/app/lab/scenario-list.ts`, `run-header.ts` | Step 1 (scenario list, recorded runs) and steps 2 and 3 (the three saga switches, *Run live*, *Watch recording*) |
| `src/app/lab/step-timeline.ts`, `step-detail.ts`, `run-result.ts`, `metric-strip.ts` | The clickable timeline of steps, the panel that explains the current step (or the saga with its cube), the result with its metrics and invariants |
| `src/app/lab/saga-cube.ts`, `saga-comparison.ts`, `entry-board.ts` | The cube of the eight sagas, the comparison from `GET /lab/comparison`, a tournament's draw and waitlist |
| `src/app/stage/iso.ts` | Isometric projection, prisms over a plan outline with per-face shading, routes along the two axes with rounded bends |
| `src/app/stage/topology.ts` | Every component's place, name and colours; which take part per scenario and saga; links and Kafka routes |
| `src/app/stage/stage-state.ts` | The state shown under each component, derived from the played steps |
| `src/app/stage/system-stage.ts` | The SVG map with HTML labels over it; one animation per played step (packets via `requestAnimationFrame`, pulses via the Web Animations API) |
| `src/app/ui/` | Icons drawn on a 24 × 24 grid, the logo, the theme (`theme.ts`: the reader's choice in `localStorage` or `prefers-color-scheme`) and its switch |
| `src/styles.css` | Design tokens for the light and the dark theme (`data-theme` on `<html>`), tones by `data-tone`, the solids' faces by `data-solid`, and shared parts: panel, button, segmented control, tag |
| `public/replays/` | Recorded runs (format of `GET /lab/runs/{id}`) that play without a backend; a replay shows a recorded network fault while its steps fall inside the fault's window |
| `proxy.conf.json` | Dev server proxies `/lab` to lab-service on 8107 |
| `Dockerfile`, `npm run image` | Image `deuce/frontend:0.1.0-SNAPSHOT`: the build served by `jwebserver` from the services' JRE base (ADR 0025); the cluster serves it at `http://localhost:9080` |

# Rules

- Every animation comes from a reported saga step, a fault, a gate answer or a board change (ADR 0011); replays go through the same store as live steps.
- One colour per kind of message: REST call blue, Kafka event amber, compensation violet, refused red, done green; the pivot is a diamond (ADR 0026).
- Light and dark theme (ADR 0027): every colour is a token defined for both; a component never sets a colour of its own. `index.html` sets the theme before the first paint.
- Labels on the map are HTML over the SVG, so text keeps its size when the map scales.
- Clickable things look pressable (ink border and hard shadow, or a hover state); information does not.
- Zoneless Angular with standalone components and signals; no game engine, no icon or chart library.
- API calls use relative paths (`/lab/...`), so the UI works behind any origin that also routes the API: the dev server's proxy or the cluster's Ingress.
- Screenshots in headless Chromium: read the page now and then (for example every 500 ms) while waiting, or the screenshot shows an old frame.

See [system map](../architecture/visual-metaphor.md).
