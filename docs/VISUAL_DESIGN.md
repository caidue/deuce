# Deuce: Visual Design

> The lab shows the real system as an isometric map: every component is a solid on the floor, every saga step a packet that travels between them. Each picture maps to one real mechanism. Decided in [ADR 0026](adr/0026-isometric-system-map.md), which replaced the pixel-art club town; light and dark themes in [ADR 0027](adr/0027-light-and-dark-themes.md).

---

## 1. Principles

1. **Honest:** every animation comes from a real event: a saga step a service reported, a fault the lab injected, an answer of the gateway, a change of a tournament's board. Nothing is scripted.
2. **One picture per concept:** a REST call, a Kafka event, a compensation and a refusal each have one colour and one shape, used the same way everywhere.
3. **Slow enough to follow:** real sagas finish in milliseconds, so the UI plays one step per 1.1 s beat. The real time since the first step is always shown next to it.
4. **Clear what to do:** the page reads as three numbered steps (scenario, saga, run). Everything clickable looks pressable; information does not.
5. **Readable without colour:** icons and words carry the meaning too (✓, ✕, ↺, ◆), every step is also text, and reduced motion is respected.

---

## 2. Look

Two themes (ADR 0027). A switch in the top bar flips between them and remembers the choice; without a choice the page follows the system setting.

| Element | Light | Dark (night session) |
|---|---|---|
| Ground | Cool court white `#eaefec`, white panels, faint isometric grid on the map | Deep slate `#0a1015`, panels `#121b23`, faint blue grid |
| Lines | Ink `#14201a` outlines, 1.5–1.8 px, round joins | Light outlines like court lines, slightly transparent |
| Solids | Clear mid tones lit from the left: top light, left face mid, right face dark | Deep tones, the same lighting |
| Buttons | Ink border, hard 2 px shadow, lift on hover, sink when pressed; primary in optic yellow `#dcf23c` | Light border, soft shadow, a faint yellow glow on hover; primary in optic yellow |
| Type | System sans for text, system mono for technical labels and numbers; small uppercase mono "eyebrows" for section labels | Same |
| Switches | Segmented controls; the selected half is raised with a border | Same |
| Information | Chips and tags without shadow; numbers in mono | Same |

Every colour is a token in `styles.css`, defined for both themes. Components never use a colour of their own. The solids take theirs from `[data-solid]`.

Message colours (`styles.css`, `data-tone`):

| Kind | Colour | Shape |
|---|---|---|
| REST call | blue | packet on the floor; a hollow packet brings the answer back when the caller waits |
| Kafka event | amber | packet up a pipe, along the Kafka shelf, down a pipe; fills one record of the log |
| Compensation | violet | packet and record; ↺ in badges and the timeline |
| Refused | red | ✕ badge, red ring, red state |
| Done | green | ✓ badge, green state |
| Pivot | ink | ◆ in the timeline |

---

## 3. Layout (desktop)

```
┌─ Deuce  SAGA LAB  Eight saga patterns, live on ten microservices ── Lab · Compare · Architecture ── ● Live ┐
├───────────────┬───────────────────────────────────────────────────────────┬────────────────────────────┤
│ ① Choose a    │ DOUBLES BOOKING · SCENARIO 2 OF 8                ③ [Watch │ [This step | The saga]      │
│   scenario    │ Payment declined  COMPENSATION          recording] [Run live]│ STEP 5 OF 9   REJECTED     │
│ ○ Everyone    │ What the scenario does, in one or two lines               │ Charge Carla               │
│ ● Payment     │ ② Communication [Sync|Async]  Consistency [Atomic|Eventual] │ payment-service   +79 ms  │
│   declined    │    Coordination [Orchestrated|Choreographed]   SAGA: Epic  │ what happened              │
│ ○ …           │ ┌ legend ─────────────────────────── slow motion · LIVE ┐ │ ┌ KEY IDEA ─────────────┐  │
│               │ │  KAFKA ▢▢▢▢▢▢▢▢▢▢▢▢▢▢▢▢▢▢▢▢▢ (records)                  │ │ └───────────────────────┘  │
│ Recorded runs │ │      ┊        ┊        ┊        ┊                      │ │ WHAT CHANGED               │
│ ↻ Payment     │ │  [booking] [player] [payment] [notification]          │ │ [← Back]        [Next →]   │
│   declined ·  │ │ [players]→[gateway]   ⬡ orchestrator  ◯ temporal       │ ├────────────────────────────┤
│   Epic        │ └───────────────────────────────────────────────────────┘ │ RESULT        NOT BOOKED   │
│ ↻ …           │ ⓘ caption: faults, the rush, the outcome                  │ latency · window · steps   │
│               │ SAGA STEPS ①─②─③─④─✕─↺─↺─↺─↺  (click one to read it)     │ ☑ invariants               │
├───────────────┴───────────────────────────────────────────────────────────┴────────────────────────────┤
│ Compare the eight sagas: per scenario, median latency and inconsistency window as bars, outcomes, runs │
│ The system behind the map: the ten services, the infrastructure, the rules the code follows            │
└────────────────────────────────────────────────────────────────────────────────────────────────────────┘
```

Under 1360 px the right column moves below the map; under 900 px everything stacks.

---

## 4. The map

| Component | Shape | Place | Shown when |
|---|---|---|---|
| players | white platform | front left | always (the lab plays the client) |
| gateway | stone box | front left | always; in a rush every answer pulses it (✓ in, taken, 429) and its label counts them |
| booking-service | green box, court on top | back row | doubles and lessons |
| player-service | blue box | back row | doubles |
| payment-service | gold box | back row | doubles and lessons; lesson payees (club, coach) sit in front of it |
| notification-service | peach box | back row, right | always; outcome events reach it through Kafka |
| saga-orchestrator | lavender hexagon | front centre | orchestrated sagas |
| coaching-service | teal hexagon | same place | lessons |
| tournament-service | pink hexagon | same place | the cup |
| Temporal | lavender cylinder | beside the hexagon | orchestrated sagas and lessons; "retrying" while a link is cut |
| Postgres | blue cylinder | same place | the cup (one row lock per tournament) |
| Redis | coral cylinder | front | rush hour (rate-limit buckets) and the cup (the board) |
| weather-service | sky box | front right | rain; rain falls on booking-service's courts |
| Kafka | floating shelf with 21 record cubes | above everything | always; pipes down to the services that send or read events |
| Toxiproxy | a chip on the orchestrator-to-payment link | on the link | the two network scenarios with an orchestrated saga |

How a step travels:

| Saga | Step |
|---|---|
| Orchestrated, sync (Epic, Fairy Tale) | REST call from the orchestrator, the answer back (red when refused) |
| Orchestrated, async (Fantasy Fiction, Parallel) | command from the orchestrator through Kafka |
| Choreographed, sync (Phone Tag, Time Travel) | REST call from the service that acted last (the call chain) |
| Choreographed, async (Horror Story, Anthology) | event from the service that acted last through Kafka |
| Epic's first step | the players' request through the gateway to booking-service, handed to the orchestrator, which holds the court |
| After the rain | booking-service acts by itself; refunds follow its events, whatever saga made the booking |
| Lessons | coaching-service calls booking-service and payment-service; payouts are coins to the club and the coach |

On arrival a component lifts, a ring pulses in the step's colour, and a badge with the step's name rises above it. The step shown in the side panel keeps a dashed ring on its component. Outcome events (booked, failed, rained off, lesson booked or cancelled) go from their service through Kafka to notification-service.

Under every component its state, derived from the steps played so far (`stage-state.ts`): court held / booked / released, quota reserved / released, charged / refunded, workflow running / compensating / completed, the payees' money, the rush's tally, the cup's draw and waitlist.

---

## 5. Explaining a step

The side panel shows the current step (the latest, or the one clicked on the timeline):

- a tag for what it does to the saga: forward, rejected, compensation, pivot;
- the step, the service that did the work, the real time since the first step;
- one sentence in plain words (`narration.ts`);
- a **key idea**: the saga variant at the first step, then what the moment teaches (a rejection is a business answer, compensation is not rollback, the pivot, retriable steps, choreography, eventual consistency);
- **what changed** in the club's data.

The other tab shows the picked saga: what it does, its trade-off, and the saga cube with all eight corners to click.

---

## 6. Implementation

| Path | Role |
|---|---|
| `src/app/stage/iso.ts` | Projection, prisms over a plan outline (boxes, hexagons, cylinders) with per-face shading, routes along the two axes with rounded bends |
| `src/app/stage/topology.ts` | Places, names and colours of the components; which take part per scenario and saga; links and Kafka routes |
| `src/app/stage/stage-state.ts` | The state under each component, from the played steps |
| `src/app/stage/system-stage.ts` | The SVG map, the HTML labels over it, the packets (requestAnimationFrame) and the effects |
| `src/app/lab/*` | Store (`saga-lab.ts`), texts, scenario list, header and switches, timeline, step panel, result, comparison, entry board |
| `src/styles.css` | Tokens for both themes (colours, type, tones, solids) and shared parts (panel, button, segmented control, tag) |
| `src/app/ui/theme.ts`, `theme-toggle.ts` | The theme: the reader's choice or the system setting, and the switch in the top bar |

No game engine and no icon library: the icons are drawn on a 24 × 24 grid in `src/app/ui/icons.ts`.
