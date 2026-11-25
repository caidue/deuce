# Deuce: Visual Design

> The club is a small pixel town. Every backend component is a building or an object in that town, and every message is someone or something moving between them. Each picture maps to one real mechanism, so the scene is not just decoration.

---

## 1. Principles

1. **Honest:** every animation comes from a real event (saga step, Kafka record, REST call, Redis key, trace span). Nothing is scripted.
2. **One picture per concept:** each technology has exactly one visual metaphor, used the same way everywhere.
3. **Slow enough to follow:** real sagas finish in milliseconds, so the UI replays them with **time dilation**. The real duration is always shown next to the animation.
4. **Readable without the art:** colour is never the only carrier of meaning (icons and shapes too), and there is always a text log. Reduced-motion mode is supported.
5. **Original art:** inspired by 8-bit handhelds (Game Boy Color era). No sprites, characters, fonts or UI copied from existing games.

---

## 2. Screen layout (desktop, 16:9)

```
┌──────────────────────────────────────────────────────────────────────────────┐
│ DEUCE   [LIVE ● | REPLAY]   Scenario: Doubles split payment ▾   ▶ ❚❚ ⏩ ×200 │  top bar
├───────────────────────────────────────────────────┬──────────────────────────┤
│                                                   │  SAGA CUBE               │
│                                                   │  [3D pixel cube] + 3     │
│              CLUB WORLD (Phaser canvas)           │  toggles: SYNC/ASYNC,    │
│              320×180 base, scaled ×3–×4           │  ATOMIC/EVENTUAL,        │
│                                                   │  ORCH/CHOREO             │
│                                                   ├──────────────────────────┤
│                                                   │  SAGA STEPS (followed    │
│                                                   │  saga): ✓ hold court     │
│                                                   │  ✓ quota  ✗ pay P3       │
│                                                   │  ↺ refund P1, P2 …       │
├───────────────────────────────────────────────────┼──────────────────────────┤
│ ▼ TEXT BOX: "PAYMENT declined for P3!             │  STATS: latency bars,    │
│   REFEREE sends UNDO to BANK…"   (typewriter)     │  inconsistency window,   │
│                                                   │  orphaned holds, msgs    │
├───────────────────────────────────────────────────┴──────────────────────────┤
│ FAULTS: [PSP decline ▢] [PSP slow ▢] [Kill orchestrator] [Mud on road ▢] …   │  lab controls
└──────────────────────────────────────────────────────────────────────────────┘
```

Secondary screens (Angular routes):
- **Compare:** one stat card per saga variant, showing the book's qualitative rating next to the measured values.
- **Trace:** a pixel-style sequence diagram of one saga (services are swimlanes), synchronized with the world view.
- **Kafka post office:** a close-up of topics, partitions, offsets and consumer lag.

---

## 3. World map: what each part of the town means

| System part | In the world | Behaviour |
|---|---|---|
| `gateway` | **Club gate** with a gatekeeper | Players queue at the gate. With rate limiting active, some get turned back (red "!" bubble) |
| `booking-service` | **Clubhouse** (reception desk) | Saga entry point. Players walk in, get a ticket |
| `player-service` | **Locker room / member registry** | Quota checks appear as a stamp |
| `payment-service` | **Bank** | Coins fly in (charge) and out (refund). Simulated failures show as a "CLOSED" sign or a slow cashier |
| `saga-orchestrator` (Temporal) | **Umpire chair** with an umpire sprite | Orchestrated sagas: the umpire whistles and sends runners. Choreographed sagas: the chair is empty and buildings talk to each other directly |
| `notification-service` | **Pigeon loft** | Pigeons fly off to players |
| `weather-service` | **Weather station** (windsock, vane) | Rain overlay over the whole map, outdoor courts get puddles |
| Kafka | **Post office** with one pigeonhole per topic (partitions = slots) | Letters pile up per consumer = **consumer lag**. The mail carrier delivers from the pigeonholes to the buildings |
| Outbox + Debezium | **Outgoing-mail tray** at each building + the **mail carrier** (Debezium) | A service only drops a letter into its own tray (same DB transaction). The carrier picks it up and brings it to the post office |
| Postgres (one DB per service) | **Filing cabinet** inside each building | Flashes on write. Cabinets are never shared between buildings (database per service is visible on screen) |
| Redis | **Scoreboard** next to the courts | Shows holds with countdown timers (TTL). A hold expiring = the entry blinks and disappears. Redis restart = the board goes blank |
| Courts | 4 outdoor courts (clay / hard), 2 indoor courts in a hall | Free (empty), held (players waiting, timer on scoreboard), booked (players playing, ball moving), cancelled (net drops) |
| Network faults (Toxiproxy) | **Mud** on a path (latency), **fence** across a path (partition) | Runners slow down or bounce back |
| Crashed service | Building dark, smoke, "ZZZ" | Messages to it pile up at the door |

### Messengers: how communication looks
| Mechanism | Sprite | Meaning |
|---|---|---|
| **Sync REST call** | Blue-shirt **runner** walks directly from caller to callee and back | The caller shows a "…" bubble and **waits** (blocking is visible) |
| **Async Kafka message** | Yellow **envelope** goes to the outbox tray → mail carrier → post office → consumer | The sender keeps working (no "…" bubble) |
| **Orchestrator command** | Runner leaves from the **umpire chair** | Central control is visible |
| **Compensation** | Same messenger in **purple/magenta** with an "UNDO" arrow icon | Always paired with the step it undoes |
| **Failure** | Red **"✗"** burst at the target building | Plus a text-box line |
| **Duplicate message** | Two identical envelopes; the second one bounces off the building | Shows the idempotent consumer at work |

---

## 4. Time and density

- **Follow mode** (default for demos): one saga is followed in slow motion with **time dilation** (e.g. ×200, adjustable). The text box narrates each step, and the real time (`12 ms`) is shown next to the dilated animation.
- **Traffic mode** (under load): individual sagas can't be shown. Paths become **particle streams** (density = throughput, colour = success/compensation share), lag shows as letter piles, and the scoreboard fills up. Click any particle to switch into Follow mode for that saga.
- **Replay:** recorded runs (JSON) play back through the same pipeline: play, pause, step forward, step back, speed.

---

## 5. Panels

**Saga cube**
- A pixel-art isometric cube. Its axes are communication, consistency and coordination, and each corner is labelled with the saga name.
- Clicking a corner, or flipping one of the 3 toggles, selects the variant.
- Corners that are anti-patterns (Horror Story) get a small skull icon.

**Saga steps**
- An RPG-style menu list: `▶ HOLD COURT ✓`, `▶ CHECK QUOTA ✓`, `▶ CHARGE P3 ✗`, `↺ REFUND P1`.
- Each row shows the service icon, channel (REST/Kafka/Temporal) and duration.

**Stats**
- Metrics as **HP-style bars**: latency p95, inconsistency window, messages per saga, compensations.
- Red counters for invariant violations: orphaned holds, double charges, missed refunds. These should stay at 0 for every variant except the ones that are meant to break.

**Compare screen: stat cards**
- One card per saga variant.
- **Book rating** (coupling, complexity, responsiveness/availability, scalability, from the book's tables) next to **measured** values.
- A small "★ fits when…" note per card.

**Text box**
- Classic RPG dialog box at the bottom, typewriter text, "▼" to advance in step mode. It is also the accessible log (full history scrollable).

---

## 6. Art direction

- **Base resolution:** 320×180 (16:9, a widescreen reading of the handheld format), integer scaling ×3/×4, `image-rendering: pixelated`, no sub-pixel movement.
- **Tiles:** 16×16. Sprites: 16×16 (characters), 32×32 (buildings at minimum; buildings are composed from tiles).
- **Palette:** 4 colours per sprite (including transparent), one global palette of 24–32 colours in `frontend/src/theme/palette.ts`, shared by the Phaser scenes and the CSS variables.
- **Semantic colours:**

| Token | Use | Day palette |
|---|---|---|
| `ink` | Outlines, text | `#1b1b2f` |
| `paper` | UI boxes | `#f4ecd6` |
| `grass` / `grass-dark` | Ground | `#8fd16a` / `#4f9a3f` |
| `clay` / `hard` | Courts | `#d9733f` / `#3f7fbf` |
| `sync` | REST runners | `#3d8bd8` |
| `async` | Kafka envelopes | `#f2c94c` |
| `ok` | Success | `#3fae5a` |
| `fail` | Failure | `#d64545` |
| `undo` | Compensation | `#b24fc6` |

- **UI chrome (Angular):** "menu boxes" with a 2px ink border and 1px inner highlight, no rounded corners, pixel font at 8px base scaled ×2. Buttons look like menu entries with a `▶` cursor. Keyboard navigation works like an RPG menu (arrows + Enter).
- **Fonts:** CC0 pixel font (Kenney) or Press Start 2P (SIL OFL), listed in `assets/CREDITS.md`.
- **Night theme (later):** a darksynth palette swap (deep purple sky, neon pink/cyan court lines, synthwave sun over the club). It needs no extra art, only a second palette and a few light sprites.
- **Sound (optional, later):** chiptune blips for message sent, success and failure, plus a short loop. Off by default. A good place to bring in your own music production.

---

## 7. Technical architecture of the UI

```
services ──► Kafka (domain topics + lab.saga-steps) ──► lab-service ──SSE──► Angular
                                                         │                     │
                                                    run recorder        LabEventStore (signals)
                                                    (JSON replays)       ├─► Phaser WorldScene (director + animation queue)
                                                                         ├─► Panels (cube, steps, stats, text box)
                                                                         └─► Trace screen
```

- **One event model:** `VisualEvent { runId, sagaId, sagaType, ts, kind, from, to, channel, topic?, step?, durationMs?, summary }`. `kind` is one of: `STEP_STARTED`, `MESSAGE_SENT`, `MESSAGE_RECEIVED`, `STEP_COMPLETED`, `STEP_FAILED`, `COMPENSATION_STARTED`, `COMPENSATION_COMPLETED`, `HOLD_CREATED`, `HOLD_EXPIRED`, `FAULT_CHANGED`, `METRIC_SNAPSHOT`.
- **Director:** a Phaser-side queue that converts timestamps into animation time (dilation factor), so live and replay modes behave the same.
- **Angular only renders panels; Phaser only renders the world.** They communicate through `LabEventStore` (signals), never directly.
- **Asset pipeline:** Aseprite → PNG sprite sheets + JSON. Tiled → JSON maps. Placeholder assets from CC0 packs go into `frontend/src/assets/pixel/placeholder/`, so it's clear what still needs replacing.

---

## 8. Build order for the visuals

1. **Phase 0:** static club map from placeholder tiles, one walking sprite, the menu-box CSS, the text box.
2. **Phase 1:** clubhouse, scoreboard (Redis holds with countdown) and the outbox → mail carrier → post office path for a single booking.
3. **Phase 2:** bank, locker room, umpire chair; runners vs envelopes; compensation in purple.
4. **Phase 3:** lab controls, Follow mode with dilation, stats bars, replay.
5. **Phase 4:** saga cube, compare screen, trace screen.
6. **Later:** traffic mode, rain, night theme, sound.
