# Deuce: Project Plan

> **Deuce** — distributed sagas on a pixel-art tennis court.
> A learning and showcase project: a tennis/padel club booking platform built from Java microservices on Kafka, Redis and Postgres. All 8 saga patterns from *Software Architecture: The Hard Parts* run on real infrastructure, and a Game Boy Color–style Angular UI shows what actually happens.

---

## 1. Goals

| Goal | How the project covers it |
|---|---|
| Software architecture | Service boundaries based on the book's granularity drivers, ADRs for every important decision, fitness functions (ArchUnit) in CI |
| Distributed systems and sagas | One flow implemented as all 8 saga variants, switchable per request, compared with real measurements |
| Redis, Kafka, Postgres | Each one solves a real problem in the domain (see §4); none is there just for show |
| DevOps | Docker Compose → local k3s → home server/VPS with Helm, Argo CD and OpenTofu; observability on OpenTelemetry and Grafana |
| AI-agent engineering | Repo built to work well with coding agents (CLAUDE.md, ADRs as context); later an SRE agent (LangChain4j + MCP) with an incident benchmark |

**Non-goals:** a monolith vs microservices comparison, event sourcing (no flow needs to replay history), production-grade auth or real payments.

### Learning rule: library or hand-written?
- **Use established libraries** for infrastructure mechanisms: transport, outbox relay, durable workflows, resilience, tracing, migrations.
- **Write by hand** (this is where the learning is): the saga steps and compensation logic, idempotency rules, domain invariants, and the code that switches between saga variants.

---

## 2. Tech stack

### Backend (Java)
| Concern | Choice | Notes |
|---|---|---|
| Language / framework | **Java 25 (LTS)**, **Quarkus 3.33 LTS** | Blocking endpoints on virtual threads (`@RunOnVirtualThread`). Dev Services start containers for tests and dev mode |
| Build | **Maven** (wrapper, 3.9), multi-module, Quarkus BOM in the root POM | One monorepo. Maven Enforcer guards the build environment and service isolation |
| Service architecture | **Hexagonal** (ports and adapters), **one use case + one command per endpoint**, **CQRS on the same database** | See §2.1, ADR-0006, ADR-0007. Enforced by ArchUnit |
| Messaging | **Apache Kafka 4.x (KRaft, no ZooKeeper)** + **Quarkus Messaging Kafka** (SmallRye Reactive Messaging) | Kafka UI: `kafbat/kafka-ui` |
| Transactional outbox | **Debezium Outbox Event Router** on Kafka Connect (CDC from Postgres) | Services only insert into an `outbox` table in the same transaction; Debezium publishes the rows to Kafka. The write side uses Debezium's Quarkus outbox extension (`debezium-quarkus-outbox`) |
| Idempotent consumer (inbox) | `processed_message` table with a unique constraint, in the small shared `libs/inbox` | Written by hand once, on purpose (ADR-0008) |
| Saga orchestration | **Temporal** (Java SDK + Quarkiverse `quarkus-temporal`) | Durable orchestrator for the orchestrated variants. Alternatives considered (ADR): Camunda 8 (licence), Axon (event-sourcing focus), hand-rolled state machine |
| Sync calls | **Quarkus REST Client** (declarative interfaces) | Lives in outbound adapters only |
| Resilience | **SmallRye Fault Tolerance** (MicroProfile) | Retry, circuit breaker, timeout, bulkhead |
| Redis | **Redis 8** + **Quarkus Redis client** | Holds with `SET NX PX`. Valkey can replace Redis without code changes |
| Database | **PostgreSQL 18**, one database and one login per service in one instance; **Flyway**; **Hibernate ORM** for the write model, plain SQL projections for the read model | `wal_level=logical` for Debezium |
| API gateway | Quarkus service with **Vert.x HTTP Proxy** | Rate limiting on Redis decided in Phase 5 (ADR) |
| Contracts | **Contract first** (ADR-0008): JSON Schema per event + AsyncAPI, OpenAPI per provider service, all in `contracts/`. Each service generates its own classes: **jsonschema2pojo** (events), **quarkus-openapi-generator** (REST clients and server interfaces) | No shared DTO jar. Schema registry (Apicurio, ADR 0016) checks compatibility since phase 5 |
| Observability | **OpenTelemetry** (`quarkus-opentelemetry`), Micrometer; **`grafana/otel-lgtm`** image for development (Grafana, Tempo, Loki, Prometheus in one container) | Traces, metrics and logs across the whole system |
| Fault injection | **Toxiproxy** (network faults) + fault flags in the simulated payment provider | |
| Testing | JUnit 6, `@QuarkusTest` + REST Assured, **Dev Services / Testcontainers** (Kafka, Postgres, Redis, Toxiproxy), Awaitility, **ArchUnit**, **Pact** (consumer-driven contract tests for messages and HTTP) | |
| Load | **Gatling** (Java DSL) for benchmarks; a small built-in scenario runner for interactive demos | |
| AI (later phase) | **Quarkus LangChain4j** with an Anthropic model + **Quarkus MCP Server** | SRE agent |

### 2.1 Inside a service: hexagon, one use case per endpoint, CQRS

```
io.github.caidue.deuce.<service>
├── domain/                     aggregates, value objects, domain events. Plain Java only
├── application/
│   ├── command/                HoldCourtCommand (record) + HoldCourtUseCase: one pair per write endpoint
│   │   └── port/               write-side ports: BookingRepository, CourtHolds, OutboxEvents …
│   └── query/                  GetBookingQuery (record) + GetBookingQueryHandler: one pair per read endpoint
│       ├── view/               read models returned to adapters (records)
│       └── port/               read-side ports: BookingReadModel …
└── adapter/
    ├── in/                     rest/, messaging/ (Kafka), temporal/ (activities): driving adapters
    └── out/                    persistence/, redis/, messaging/, rest/: driven adapters
```

- **One endpoint → one command (or query) → one application service** with a single public `handle(...)` method. Kafka `@Incoming` methods follow the same rule.
- **Application services never call each other.** Shared behaviour goes into the domain or behind a port.
- **CQRS on one database:** commands load and save aggregates through Hibernate entities in the persistence adapter. Queries skip the domain and read views or read tables with plain SQL from the same Postgres database, so reads are strongly consistent with writes. The two sides share no classes.
- **Domain is plain Java.** The application layer may use only CDI, `@Transactional` and logging.
- All of this is checked by `DeuceArchitectureRules` (ArchUnit) in every service. `libs/test-support` contains a reference hexagon and one broken fixture per rule.

### Frontend (Angular)
| Concern | Choice |
|---|---|
| Framework | **Angular** (current version), standalone components, signals, zoneless |
| Pixel world | **Phaser** inside an Angular component, maps built in **Tiled** |
| UI panels | Custom CSS in a GBC style (bordered "menu boxes", pixel font, limited palette) |
| Charts | ECharts (`ngx-echarts`) themed with the pixel palette |
| Live data | **Server-Sent Events** from `lab-service` (one-way stream, simpler than WebSockets) |
| Replay mode | Recorded runs as static JSON, so the public demo needs no backend |

---

## 3. Domain and service boundaries

A tennis/padel club platform: courts, players, bookings, split payments, weather, tournaments and coaching.

| Service | Owns | Main technology use |
|---|---|---|
| `booking-service` | Courts, slots, bookings; **entry point for sagas** | Redis slot holds (TTL), availability cache, outbox |
| `player-service` | Players, memberships, booking quotas, ratings | Quota check and compensation in sagas |
| `payment-service` | Simulated payment provider (PSP): charges, split payments, refunds | Configurable failure rate and latency, idempotency keys |
| `saga-orchestrator` | Temporal workers for the orchestrated saga variants | Temporal |
| `notification-service` | Messages to players (simulated) | Pure Kafka consumer |
| `weather-service` | Simulated weather feed → `RainStarted` events | Kafka producer, triggers mass compensation |
| `lab-service` | Scenario runner, fault controls, telemetry collection, run recording, SSE stream to the UI | Consumes all topics, Toxiproxy API |
| `gateway` | Routing, rate limiting (Redis), admin token for the lab | Quarkus + Vert.x HTTP Proxy, no hexagon (no domain) |
| *(phase 5)* `tournament-service`, `coaching-service` | Tournaments with waitlists; coach lessons and payouts | Redis sorted sets, multi-party payouts |

ADR-0002 explains these boundaries using the book's **granularity disintegrators** (reasons to split a service) and **integrators** (reasons to keep it together). Example: payment is split out because of fault tolerance and its separate change rate. Player and membership stay together because they share transactions.

---

## 4. Why each technology is needed

| Problem in the domain | Technology / pattern |
|---|---|
| Sunday 10:00, 200 players want 12 courts | Redis `SET NX PX` slot holds, Redis-backed rate limiter at the gateway |
| A hold must expire if payment never completes | Redis TTL + Temporal timer / scheduled sweep |
| Booking state changes must reach other services without losing events | Transactional outbox + Debezium → Kafka |
| Kafka delivers at least once | Idempotent consumers (inbox table), idempotency keys at the PSP |
| Doubles split payment across 4 players with a timeout | Saga with compensations (all 8 variants, §5) |
| Rain cancels 30 outdoor bookings at once | Kafka fan-out, choreographed compensation, Redis waitlist for indoor courts |
| Fast "court availability" reads | Redis cache, invalidated by booking events |
| Seeing what happened across 7 services | OpenTelemetry traces + lab telemetry topic |

---

## 5. The Saga Lab: one flow, 8 variants

**Canonical flow: doubles split-payment booking**
1. `booking-service`: hold the court slot (Redis + `PENDING` booking)
2. `player-service`: check quota/membership for all 4 players and reserve quota
3. `payment-service`: charge each of the 4 players their share (each payment can fail or time out)
4. Confirm everything, or **compensate**: refund the successful charges, release the quota, release the hold

**The three switches.** Every request carries `X-Saga-Type`, and `booking-service` picks the matching strategy (Strategy pattern):

| Dimension | Option A | Option B |
|---|---|---|
| Communication | **Sync**: REST calls | **Async**: Kafka commands and events |
| Consistency | **Atomic**: the client waits; the result is all-or-nothing when the response arrives | **Eventual**: `202 Accepted` + `PENDING`, completes later |
| Coordination | **Orchestrated**: Temporal workflow in `saga-orchestrator` | **Choreographed**: services react to each other, no central coordinator |

| # | Saga (book's name) | Comm. | Consistency | Coordination | Expected lesson |
|---|---|---|---|---|---|
| 1 | Epic | sync | atomic | orchestrated | Simple to reason about, but high latency and tightly coupled |
| 2 | Phone Tag | sync | atomic | choreographed | Long chain of calls; complicated error handling |
| 3 | Fairy Tale | sync | eventual | orchestrated | A good default trade-off |
| 4 | Time Travel | sync | eventual | choreographed | Good for simple pipelines |
| 5 | Fantasy Fiction | async | atomic | orchestrated | Async with an atomic promise gets complicated |
| 6 | Horror Story | async | atomic | choreographed | **The anti-pattern: show why it breaks** |
| 7 | Parallel | async | eventual | orchestrated | Good scalability, the orchestrator keeps control |
| 8 | Anthology | async | eventual | choreographed | Highest scalability, hardest to follow and debug |

**Measured for each run**
- Latency p50/p95/p99, throughput
- **Inconsistency window**: time from the first side effect to the final consistent state
- Orphaned holds, double charges, missed refunds (should all be 0; under faults some variants fail)
- Number of compensations, messages per saga, services each step had to know about (coupling)

**Faults you can inject**
- Payment declined or slow
- A service crashes mid-saga
- The orchestrator crashes
- A Kafka message is duplicated
- Network latency or partition (Toxiproxy)
- Redis restarts

---

## 6. Visualization (Game Boy Color style)

**Views**
1. **Club view (Phaser):** a tile-map club with courts. Player sprites walk to a court when it is held, the court tile changes colour when the booking is confirmed, and players walk back away from the court on compensation. Rain shows as an overlay.
2. **Saga view:** the active saga as a pixel "route map". Each service is a building, and messages are envelopes carried along the paths: Kafka is a mail carrier, REST is a direct runner. Compensation steps are shown in red.
3. **Saga cube:** a clickable 2×2×2 cube for choosing the saga type; the current corner is highlighted.
4. **Stats panel:** GBC-style menu boxes with the metrics from §5, plus a comparison of the last runs per saga type.
5. **Lab controls:** a scenario picker, fault toggles and a load slider (needs the admin token; hidden in replay mode).

**Style rules**
- Base resolution 160×144 (or 320×288), scaled with nearest-neighbour, `image-rendering: pixelated`
- Limited palette, 4 colours per sprite, pixel font
- **Original art in this style only.** No sprites, characters, fonts or UI copied from Nintendo games.

**Data path:** services → `lab.saga-steps` topic (via the small `libs/saga-telemetry` library) and domain topics → `lab-service` → SSE → Angular. Grafana/Tempo is the deep-dive view next to it.

---

## 7. Pixel art assets (placeholders)

Only **CC0** (public domain) assets at first, so no attribution or share-alike obligations. Each asset is recorded in `frontend/public/assets/pixel/CREDITS.md` (source URL, author, licence, download date).

| Source | What to look for | Licence |
|---|---|---|
| **Kenney.nl** | Tiny Town (club buildings, ground tiles), Tiny Dungeon (characters), 1-Bit Pack, UI Pack Pixel Adventure, Kenney Fonts | CC0 |
| **OpenGameArt.org** | Filter by CC0: tennis/sports sprites, top-down characters, weather effects | Check each item |
| **itch.io** | Tag "cc0" + "pixel-art" + "top-down" / "sports" | Check each item |
| Pixel fonts | Kenney fonts (CC0), or "Press Start 2P" (SIL OFL, allowed with attribution) | |

Avoid at first: LPC (Liberated Pixel Cup; CC-BY-SA/GPL, share-alike) and anything without a clear licence.
A tennis court and ball you will probably have to draw yourself in Aseprite. That's a good small art task and makes the project more original.

---

## 8. Repository structure

```
deuce/
├── README.md                 # pitch, GIF of the UI, quick start, saga results table
├── context/                  # OKF knowledge base (domain, architecture, technology, operations)
├── CLAUDE.md                 # context for coding agents: conventions, commands, architecture map
├── docs/
│   ├── PLAN.md
│   ├── adr/                  # MADR template, 0001-record-architecture-decisions.md …
│   └── sagas/                # one page per saga variant: diagram, code pointers, measurements
├── contracts/                # source of truth: events/ (JSON Schema), asyncapi.yaml, openapi/ (one file per provider), pacts/
├── system-tests/             # black-box failure suite for the sagas against the running services (Testcontainers)
├── libs/
│   ├── inbox/                # idempotent consumer (processed_message), written by hand
│   ├── saga-telemetry/       # emits SagaStep events for the lab
│   └── test-support/         # ArchUnit rules (hexagon, CQRS, use cases) + shared test setup
├── services/
│   ├── gateway/
│   ├── booking-service/
│   ├── player-service/
│   ├── payment-service/
│   ├── saga-orchestrator/
│   ├── notification-service/
│   ├── weather-service/
│   └── lab-service/
├── frontend/                 # Angular + Phaser
│   └── src/assets/pixel/
├── load/                     # Gatling simulations
├── infra/
│   ├── compose/              # docker-compose.yml, debezium connector JSON, toxiproxy.json
│   ├── k8s/                  # Helm charts (phase 6)
│   └── tofu/                 # OpenTofu for the VPS (phase 6)
├── pom.xml                   # root POM: Quarkus BOM, plugin versions, enforcer
├── services/pom.xml          # parent of all services: common extensions, service isolation rule
└── mvnw, .mvn/               # Maven wrapper
```

Shared code and contracts follow **ADR-0008**: no shared kernel, no shared service, no shared DTO jar. Only small technical libraries are shared (allowlisted in `services/pom.xml`); contracts are schema files from which each service generates its own classes. Boundaries are enforced by Maven Enforcer, ArchUnit and one Postgres login per service.

---

## 9. Phases

Each phase ends with something working, an updated README and at least one ADR.

### Phase 0: Foundation
- Repo, Maven multi-module build with Quarkus, `CLAUDE.md`, ADR-0001
- Hexagonal, use case and CQRS rules as ArchUnit fitness functions
- Service boundary enforcement (ADR-0008): libs group and allowlist, ArchUnit service and library rules, one Postgres login per service
- `infra/compose`: Kafka (KRaft), Kafka UI, Postgres, Redis, Kafka Connect + Debezium, Temporal + Temporal UI, otel-lgtm, Toxiproxy
- GitHub Actions: build, test, ArchUnit, frontend lint/build
- Angular skeleton with a Phaser scene that renders a placeholder court
- Download placeholder assets and fill in `frontend/public/assets/pixel/CREDITS.md`
- **Done when:** `docker compose up` starts everything, and CI is green.

### Phase 1: Core domain, no saga yet
- `booking-service`: courts and slots, single-player booking with a Redis hold and TTL: the first real hexagon (commands, queries, read model)
- Outbox table + Debezium connector → `booking.events` topic (ADR-0009)
- `contracts/`: first event schemas (`BookingHeld`, `BookingConfirmed`, `BookingCancelled`) and AsyncAPI file; generated event classes in producer and consumer
- `libs/inbox`; `notification-service` consumes idempotently through it
- Tracing visible end to end in Grafana (request → outbox → Kafka → consumer, via the `traceparent` header)
- **Done when:** every booking event reaches Kafka through Debezium restarts and crashes, exactly once after a clean restart, and is processed exactly once by the consumer (Testcontainers tests `OutboxRelayTest`, `BookingEventsConsumerTest`).
- **Status:** done. Since 2026-11-26 Kafka Connect runs with exactly-once source support, so a crash no longer redelivers. Since 2026-11-26 the relay has its own spans (OpenTelemetry agent in the Connect image), and consumers continue from them.

### Phase 2: First two sagas (opposite corners)
- `player-service`, `payment-service` (simulated PSP with fault flags)
- Doubles split-payment booking as **Epic** (Temporal + REST) and **Anthology** (Kafka choreography) (ADR-0010)
- Saga-type switch via `X-Saga-Type`
- OpenAPI contracts for player-service, payment-service, booking-service (participant API) and saga-orchestrator; generated REST clients and server interfaces; first Pact tests (HTTP and messages)
- **Done when:** both variants pass the same suite of failure tests: no orphaned holds, no double charges (`system-tests`, `DoublesSagaSystemTest`).
- **Status:** done.

### Phase 3: Lab and visualization
- `lab-service`: scenario runner, fault toggles (Toxiproxy + PSP flags), metrics, SSE stream
- Angular: club view, saga view, stats panel
- Record runs to JSON; replay mode in the frontend
- **Done when:** you can show live, in the UI, a run where payment fails and compensation happens.
- **Status:** in progress. Done: saga telemetry (`libs/saga-telemetry`, ADR 0011), lab-service (runs, steps, invariants, metrics, SSE), the live UI (club world, steps, stats, text box) and replay of recorded runs. Network faults through Toxiproxy (orchestrator to payment: latency, cut). Pact for lab-service's calls. The UI checked in headless Chromium against the live stack (README screenshots).

### Phase 4: All 8 sagas + cube
- Implement the remaining 6 variants; saga cube UI; comparison view
- Gatling benchmark for each variant; results table in the README; one `docs/sagas/*.md` page per variant
- **Done when:** the README has a measured comparison of all 8 variants, including where Horror Story breaks.
- **Status:** in progress (ADR 0012). **Done.** All eight variants run and pass the failure suite; the README has a measured comparison (lab, median of three) including where Horror Story breaks, and a Gatling benchmark of all eight at 4 and 10 bookings per second; saga cube and comparison view in the UI; one page per variant in `docs/sagas/`. Pacts cover the call chain and the saga commands.

### Phase 5: More of the domain
- Rain cancellation (weather → Kafka fan-out → mass compensation → Redis waitlist for indoor courts). **Done** (ADR 0013): `RainSystemTest` books three outdoor doubles, makes it rain, and checks that the first-booked moves indoors and the others are refunded and released (consistent again about 10 s after the rain, 5 s of it the waitlist wait). Outdoor courts cannot be held while it rains, notification-service tells the players, a lost Redis waitlist is rebuilt from the bookings, and the lab and UI play it as scenario `RAIN`.
- Rush-hour scenario (gateway rate limiting, contention on holds). **Done** (ADR 0014): the gateway routes the public paths and limits booking attempts per player in Redis (Bucket4j, 429); `RushHourSystemTest` and `RushHourSimulation` (200 players, one slot, all eight variants: exactly one winner per court, every winner confirmed). The rush exposed the Redis and Postgres pool limits, now sized.  The lab plays it as `RUSH_HOUR` (twelve groups through the gateway), and the UI shows the gate.
- Optional: tournament registration (Redis sorted-set waitlist) and coach lessons (multi-party payout). **Done.** Tournaments (ADR 0017): ratings in player-service, tournament-service ranks entries under a row lock and serves draw and waitlist from a Redis sorted set; `TournamentSystemTest` (20 members, a draw of 8, at once through the gateway). Lessons (ADR 0018): coaching-service runs the lesson saga on Temporal, confirm before charge so the charge is the pivot, payouts to coach and club retried until paid (new `POST /payouts`); `LessonSystemTest`. Both play in the lab and the UI (ADR 0019): lesson scenarios with the pivot and an unreachable coach, a cup's entry board live; saga telemetry moved to `SagaStep.v2` (free step names) so the lesson's steps needed no breaking change. Gaps closed (ADR 0020): idempotent singles hold, lesson events and notifications, recorded tournament runs. Lesson cancellation (ADR 0021): a saga with its pivot first, refund before the payout reversals; lab scenario `LESSON_CANCELLED`. Late cancellation fee (ADR 0022): within 24 hours the club keeps its court fee (partial refund, only the coach's payout reversed); `LESSON_CANCELLED_LATE`.
- Schema registry (Apicurio); Pact for all remaining contracts. Pact **done** (ADR 0015): every HTTP pair, every Kafka consumer and the telemetry stream; message providers are named `<service>-events` / `saga-orchestrator-commands`. Schema registry **done** (ADR 0016): Apicurio in compose (history in Postgres) and in CI, rule FORWARD_TRANSITIVE; a breaking edit to a versioned schema fails the build (`SchemaRegistrySystemTest`).

### Phase 6: Deployment
- Container images (Quarkus Jib extension; native builds as an experiment), Helm charts, local k3s (k3d). Images **done** (ADR 0023): `deuce/<service>:<version>` for all ten services, non-root, checked with lab runs through the gateway. Local cluster **done** (ADR 0024): k3d, Helm charts `infra/k8s/deuce-infra` and `infra/k8s/deuce`, `infra/k8s/k3d-up.sh`; every saga variant and scenario checked through the Ingress. UI in the cluster **done** (ADR 0025): `http://localhost:9080`.
- Home server (old MacBook) as staging via Argo CD; access through Cloudflare Tunnel
- Optional VPS as production with OpenTofu + cloud-init; public replay-only mode

### Phase 7: AI-agent layer
- MCP server exposing read-only tools: traces, metrics, logs, Kafka lag, saga state
- SRE agent (Quarkus LangChain4j) diagnoses injected faults and proposes fixes; a human approves before anything changes
- **Incident benchmark:** the lab's fault injector produces incidents with known causes → score accuracy, time, cost and unsafe actions; results go in the README

### Phase 8: Write-ups
- Blog posts, e.g. "I implemented all 8 sagas from *Software Architecture: The Hard Parts*. Here's what broke." and "Benchmarking an SRE agent on labelled incidents".

---

## 10. Repo name

**Recommended: `deuce`**
In tennis, deuce is the back-and-forth that continues until one side is two points ahead. That's what a saga does until it reaches a consistent state. The name is short and memorable, and the tagline makes the tennis link obvious.

Alternatives: `rally` (a sequence of exchanges, like saga steps), `tiebreak`, `love-all` (0–0, everything still consistent), `courtside`, `saga-court`.
