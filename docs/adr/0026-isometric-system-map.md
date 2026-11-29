# 0026: An isometric system map instead of the pixel world

- Status: accepted (colours replaced by [0027](0027-light-and-dark-themes.md))
- Date: 2026-11-27

## Context

The lab UI was a Game Boy Color–style pixel town drawn with Phaser: services were buildings, the orchestrator an umpire on a chair, REST calls runners and Kafka messages envelopes (the previous docs/VISUAL_DESIGN.md). It made Deuce look like a game, and the project is meant to show architecture work to employers. The page was also hard to use: menu boxes, the typewriter text box and buttons all had the same ink frame and pixel font, so it was unclear what could be clicked.

The goal is a clean, animated, three-dimensional look, in the spirit of isometric system design explainers, and a layout where the order of things (scenario, saga, run) is obvious.

## Options

1. **Keep Phaser with cleaner art.** Still a game engine drawing a diagram, the 1.4 MB chunk, and the club metaphor (umpire, bank, post office) between the reader and the system.
2. **A 3D library such as three.js.** Real 3D, but one more download, a large bundle, and text in WebGL that is hard to keep crisp.
3. **An isometric SVG map from a small geometry module of our own,** with the labels as HTML on top. No new dependency, sharp at every size, styled with CSS, readable by screen readers.

## Decision

Option 3.

- **Look.** Warm paper, ink outlines, pastel solids lit from the left, a faint isometric floor grid. One colour per kind of message, the same everywhere: REST call blue, Kafka event amber, compensation violet, refused red, done green; the pivot is a diamond. System fonts only (a sans for text, a mono for technical labels), so nothing is downloaded.
- **The map** (`src/app/stage`). Every component has a fixed place on the floor. The scenario and the three saga switches choose which take part: the orchestrator and Temporal for the orchestrated sagas, REST links for the synchronous ones, a pipe up to Kafka for every service that sends or reads events, weather-service in the rain, Redis behind the gateway in the rush, coaching-service and the payees for lessons, tournament-service with Postgres and Redis for the cup. Kafka is a floating shelf above the services: an event rises up its producer's pipe, fills the next record of the log, and drops into its consumer. A call travels on the floor; when the caller waits (orchestration), the answer travels back. Under each component its state: court held, quota reserved, charged 18.00 €, compensating, retrying.
- **Same data as before.** Every animation still comes from a reported saga step, played one per 1.1 s beat by the `SagaLab` store; recordings play through the same path.
- **Layout.** Three columns. Left, step 1: the scenarios as a radio list and the recorded runs. Middle: the scenario's title and what it does, step 2 the saga switches as segmented controls, step 3 *Run live* and *Watch recording*; then the map, a caption, and the timeline of steps (a step can be clicked to read it again). Right: the current step explained (what happened, in which service, the idea behind it, what changed), or the saga with its cube; then the result with its numbers and the invariants. Below the lab: the comparison of all eight sagas and an overview of the architecture.
- **Clickable or not.** What can be clicked has an ink border with a hard shadow (buttons), or a hover state and a pointer (list items, switches, timeline steps, cube corners). Information has no shadow (labels, tags, numbers). Components on the map show a card on hover.
- Phaser, the Kenney placeholder art and the pixel fonts are removed.

**Found on the way:**
- Labels drawn in SVG shrink with the map, so they are HTML positioned over it. Full service names collided with the links, so the map shows short names and the hover card the full one.
- Packets are created by script, outside the template, so their styles reach past Angular's view encapsulation (`::ng-deep`).
- The timeline's entry animation, kept with `fill-mode: both`, left each step in its own stacking context, and the connector of the next step painted over its dot; `backwards` fixes it.

**Checked:**
- On the cluster (`http://localhost:9080`): Payment declined with all eight sagas, the cut and the slow payment link, rain, rush hour, the lessons, the cup, and every recording.
- Widths from 1024 to 1920 px: the right column moves below the map under 1360 px, everything stacks under 900 px.
- 41 unit tests: geometry, topology rules, the state under each component, the saga switches, the cube, the store, the texts.
- The initial bundle is 355 kB (93 kB compressed) and nothing is loaded later; the 1.4 MB Phaser chunk is gone.

## Consequences

- The UI reads as a system diagram. The tennis club stays the domain, in the texts, not in sprites.
- A new component needs a fixed place on the map and links that bend around the labels (`topology.ts`).
- System fonts look slightly different on macOS, Windows and Linux.
- ADR 0025's remark about the uncompressed Phaser chunk no longer applies; the image is unchanged.
